package roidle.servidor

import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.ByteString
import okio.ByteString.Companion.toByteString
import roidle.nucleo.Escritor
import roidle.nucleo.Id
import roidle.nucleo.Lector
import roidle.nucleo.ServidorFalso
import roidle.nucleo.TablaDeTamanos
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * El juego de mentira (v1.312), en esta máquina: contesta como el de verdad lo justo para que tus cuentas entren y cacen (la config y la
 * versión del juego, la entrada con la cuenta, los personajes y el mapa, un monstruo derrotado cada segundo y el latido) y anota lo que hace
 * cada una. [desviar] lleva ahí las direcciones del juego de verdad (`RedOkHttp.desvio`): las pruebas nunca llegan al juego.
 */
class JuegoDeMentira : AutoCloseable {
    /** El único personaje de una cuenta del juego de mentira. */
    private class Personaje(val usuario: String, val nombre: String, val clase: Int, val aid: Long, val gid: Long)

    private val porUsuario = ConcurrentHashMap<String, Personaje>()
    private val porAid = ConcurrentHashMap<Long, Personaje>()
    private val enElMapa = ConcurrentHashMap<String, WebSocket>()
    private val reloj = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "juego de mentira").apply { isDaemon = true } }
    private val monstruos = AtomicLong(110_000_000L)

    /** Lo que pasó, en orden: «entra ana_lopez1234», «caza Wynlavain», «se despide Wynlavain» (pidió salir), «sale Wynlavain» (cerró). */
    val sucesos = CopyOnWriteArrayList<String>()

    /** Lo que se le pidió y no es del juego (direcciones o caminos que el juego no tiene). */
    val desconocidos = CopyOnWriteArrayList<String>()

    /** Cuántos de cada paquete le mandaron las cuentas (por su número). */
    val porPaquete = ConcurrentHashMap<Int, AtomicLong>()

    private val servidor = MockWebServer().apply { dispatcher = Atender(); start() }

    val puerto: Int get() = servidor.port

    /** Crea la cuenta [usuario] con su personaje [nombre] (de la clase [clase] del juego). */
    fun cuenta(usuario: String, nombre: String, clase: Int = 7) {
        val n = porUsuario.size.toLong()
        val p = Personaje(usuario, nombre, clase, 2_000_001L + n, 150_001L + n)
        porUsuario[usuario.lowercase()] = p
        porAid[p.aid] = p
    }

    /** Las direcciones del juego de verdad, a este; anota las demás (que el desvío no deja salir). */
    fun desviar(url: String): String = DesvioAlJuegoDeMentira.desviar(url, puerto).also { if (it == url) desconocidos += url }

    /** Cuántos personajes están cazando ahora. */
    fun cazando(): Int = enElMapa.size

    /** Lo que pasó con [nombre] (sin su nombre): «caza», «se despide», «sale»… */
    fun de(nombre: String): List<String> = sucesos.filter { it.endsWith(" $nombre") }.map { it.removeSuffix(" $nombre") }

    /** El juego echa a [nombre] del mapa, con el [codigo] de `SC_NOTIFY_BAN` (15: lo desconectó un administrador). */
    fun echar(nombre: String, codigo: Int) {
        val ws = enElMapa[nombre] ?: error("$nombre no está en el mapa")
        ws.send(ServidorFalso.expulsion(codigo).toByteString())
    }

    /** Espera hasta [ms] a que pase [que]. */
    fun esperar(ms: Long, que: () -> Boolean): Boolean {
        val hasta = System.nanoTime() + ms * 1_000_000
        while (!que()) {
            if (System.nanoTime() > hasta) return false
            Thread.sleep(50)
        }
        return true
    }

    override fun close() {
        reloj.shutdownNow()
        servidor.shutdown()
    }

    private inner class Atender : Dispatcher() {
        override fun dispatch(request: RecordedRequest): MockResponse {
            val camino = request.path ?: ""
            return when {
                camino == "/Config.local.js" -> MockResponse().setBody(CONFIG)
                camino == "/versao-do-cliente.json" -> MockResponse().setBody("""{"login":55}""")
                // Sin los mapas de casillas: caminan a ciegas, como cuando no se pueden bajar.
                camino.startsWith("/data/") && camino.endsWith(".gat") -> MockResponse().setResponseCode(404)
                camino == "/127.0.0.1:6900" -> MockResponse().withWebSocketUpgrade(Cuenta())
                camino == "/127.0.0.1:6121" -> MockResponse().withWebSocketUpgrade(Personajes())
                camino == "/127.0.0.1:5121" -> MockResponse().withWebSocketUpgrade(Mapa())
                else -> { desconocidos += camino; MockResponse().setResponseCode(404) }
            }
        }
    }

    /** Una conexión con el juego: lo que manda la cuenta, un paquete por mensaje, como lo manda la app. */
    private abstract inner class Conexion : WebSocketListener() {
        abstract fun llega(ws: WebSocket, id: Int, r: Lector)

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            val d = bytes.toByteArray()
            if (d.size >= 2) Lector(d).let { r ->
                val id = r.u16()
                porPaquete.computeIfAbsent(id) { AtomicLong() }.incrementAndGet()
                llega(webSocket, id, r)
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, null)
        }

        fun mandar(ws: WebSocket, vararg paquetes: ByteArray) {
            ws.send(paquetes.fold(ByteArray(0)) { a, b -> a + b }.toByteString())
        }
    }

    /** La entrada a la cuenta (6900). */
    private inner class Cuenta : Conexion() {
        override fun llega(ws: WebSocket, id: Int, r: Lector) {
            if (id != Id.CA_LOGIN) return
            r.u32()
            val usuario = r.cadena(24)
            val p = porUsuario[usuario.lowercase()]
            if (p == null) {
                sucesos += "no conoce $usuario"
                mandar(ws, ServidorFalso.rechazo(0))
                return
            }
            sucesos += "entra ${p.usuario}"
            mandar(ws, ServidorFalso.loginAceptado3(p.aid, CLAVE, 1, "127.0.0.1", 6121))
        }
    }

    /** Los personajes de la cuenta (6121). */
    private inner class Personajes : Conexion() {
        @Volatile private var yo: Personaje? = null

        override fun llega(ws: WebSocket, id: Int, r: Lector) {
            when (id) {
                Id.CH_ENTER -> {
                    val p = porAid[r.u32()] ?: return
                    yo = p
                    // Como el de verdad: primero el número de la cuenta, suelto.
                    mandar(ws, Escritor(4).u32(p.aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
                }
                Id.CH_CHARLIST_REQ -> yo?.let { p ->
                    mandar(ws, ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(p.gid, 0, p.nombre, 60, p.clase, "prontera")),
                        ServidorFalso.estadoDelPin(0, p.aid))
                }
                Id.CH_SELECT_CHAR -> yo?.let { p -> mandar(ws, ServidorFalso.mapaAsignado(p.gid, "prontera.gat", "127.0.0.1", 5121)) }
            }
        }
    }

    /** El mapa (5121): ahí caza, con un monstruo derrotado cada segundo y el latido cada 10 s. */
    private inner class Mapa : Conexion() {
        @Volatile private var yo: Personaje? = null
        @Volatile private var cazar: ScheduledFuture<*>? = null

        override fun llega(ws: WebSocket, id: Int, r: Lector) {
            when (id) {
                Id.CZ_ENTER2 -> {
                    val p = porAid[r.u32()] ?: return
                    yo = p
                    enElMapa[p.nombre] = ws
                    mandar(ws, ServidorFalso.entradaAceptada3())
                    sucesos += "caza ${p.nombre}"
                    var vez = 0
                    cazar = reloj.scheduleAtFixedRate({
                        vez++
                        mandar(ws, ServidorFalso.abate(monstruos.incrementAndGet(), PORING))
                        if (vez % 10 == 0) mandar(ws, ServidorFalso.pingLive())
                    }, 1, 1, TimeUnit.SECONDS)
                }
                Id.CZ_REQ_DISCONNECT -> yo?.let { sucesos += "se despide ${it.nombre}" }
            }
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            termina(webSocket, "sale")
            super.onClosing(webSocket, code, reason)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = termina(webSocket, "se corta")

        private fun termina(ws: WebSocket, como: String) {
            cazar?.cancel(false)
            val p = yo ?: return
            yo = null
            enElMapa.remove(p.nombre, ws)
            sucesos += "$como ${p.nombre}"
        }
    }

    companion object {
        private const val CLAVE = 99L
        private const val PORING = 1002L

        /** La config del juego, como la publica (`Config.local.js`), con lo que la app lee de ella. */
        private val CONFIG = """
            window.ROConfigLocal = {
                remoteClient: 'https://assets.roclassicidle.com.br/',
                servers: [{
                    address: '127.0.0.1', port: 6900, packetver: ${TablaDeTamanos.PACKETVER}, version: 55, langtype: 12,
                    socketProxy: 'wss://ws.roclassicidle.com.br', remoteClient: 'https://assets.roclassicidle.com.br/'
                }]
            };
        """.trimIndent()
    }
}
