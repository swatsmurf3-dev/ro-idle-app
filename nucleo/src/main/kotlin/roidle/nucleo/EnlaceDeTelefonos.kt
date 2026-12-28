package roidle.nucleo

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.Deflater
import java.util.zip.Inflater
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * El enlace por wifi entre las dos apps de un grupo en dos teléfonos (v1.385; Angel: «poner un código en las dos app para que se sincronicen entre ellas … me
 * refiero a que el piloto se sincronicen», y los dos están en el mismo wifi). Se hablan directo, sin ningún servidor en medio:
 *
 * - Se buscan en la red local con un aviso corto (UDP, a todos y, si el wifi no lo pasa, a cada dirección) que solo entiende quien tiene el mismo código
 *   ([CodigoDelGrupo]). El que lleva el grupo ([lleva]) espera; el que se une lo encuentra y se conecta (TCP).
 * - Antes de decirse nada, cada uno prueba que tiene el código, sin mandarlo. Todo lo demás va cifrado (AES-GCM) con claves de esa vez. Nunca viajan las
 *   cuentas del juego ni sus contraseñas: solo lo que hace falta para decidir la caza ([CuentaCompartida]).
 * - Cada [LATIDO_MS] se mandan algo; en [SIN_NADA_MS] sin nada, se dio por cortado y se vuelven a buscar.
 *
 * Con [privada] (v1.394, [RedPrivada]; Angel: «Puedes agregarle un tipo vpn», «Para los dos teléfonos») se buscan a la vez por la red privada de los dos,
 * como Tailscale: así se encuentran aunque uno esté fuera de casa. Vale lo mismo: el código, las pruebas y el cifrado.
 *
 * Si no se encuentran (uno fuera de casa y sin red privada, un wifi de invitados que separa a los teléfonos), el grupo sigue por turnos ([EntreTelefonos]).
 * [alRecibir] y [alCambiar] se llaman desde los hilos del enlace. [prisa]: en las pruebas, cuántas veces más seguido se buscan.
 */
class EnlaceDeTelefonos(
    private val codigo: CodigoDelGrupo.Leido,
    val lleva: Boolean,
    private val saludo: () -> JSONObject,
    private val red: RedLocal = RedDelEquipo,
    private val puertos: List<Int> = PUERTOS,
    private val reloj: () -> Long = { System.nanoTime() / 1_000_000L },
    private val prisa: Int = 1,
    private val privada: RedPrivada? = null,
    private val alCambiar: () -> Unit = {},
    private val alRecibir: (JSONObject) -> Unit,
) : Closeable {
    enum class Estado {
        /** Este teléfono no está en ningún wifi (ni en una red privada). */
        SIN_RED,
        BUSCA,
        ENLAZADO,
    }

    @Volatile var estado = Estado.BUSCA
        private set
    /** Desde cuándo está así (del [reloj]). */
    @Volatile var desde = reloj()
        private set
    /** Cuándo se vio en el wifi a otro teléfono con el mismo código y el mismo papel: los dos lo llevan, o los dos se unen. */
    @Volatile private var mismoPapelEn = VIEJO
    /** Los dos teléfonos están puestos igual (los dos lo llevan, o los dos se unen): así no se enlazan. */
    val mismoPapel: Boolean get() = estado != Estado.ENLAZADO && reloj() - mismoPapelEn < 90_000
    /** Están enlazados por la red privada y no por el wifi (v1.394). */
    val porPrivada: Boolean get() = conexion?.porPrivada == true

    private val yo = SecureRandom().nextLong()
    private val claves by lazy { ClavesDelEnlace.de(codigo) }
    @Volatile private var cerrado = false
    private val udps = java.util.concurrent.CopyOnWriteArrayList<DatagramSocket>()
    /** En cuáles de sus redes está este teléfono: el wifi, la privada. Hasta mirarlo, en las dos. */
    private val presentes = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<RedLocal, Boolean>()).apply { add(red); privada?.let { add(it) } }
    @Volatile private var servidor: ServerSocket? = null
    @Volatile private var conexion: Conexion? = null
    /** Dónde estaba el otro la última vez: ahí se lo busca primero. */
    @Volatile private var ultimaDireccion: InetAddress? = null
    @Volatile private var ultimoPuerto = 0
    @Volatile private var conectando = false
    private val esperando = AtomicInteger()
    private val hilos = java.util.concurrent.CopyOnWriteArrayList<Thread>()

    /** En qué puerto espera el que lo lleva (0 = todavía no, o este se une). */
    internal val puertoDeEspera: Int get() = servidor?.localPort ?: 0

    /** Empieza a buscar al otro (o a esperarlo), hasta [close]. */
    fun empezar(): EnlaceDeTelefonos {
        hilo("enlace-busca") { buscarSiempre(red) }
        privada?.let { p -> hilo("enlace-privada") { buscarSiempre(p) } }
        if (lleva) hilo("enlace-espera") { atenderSiempre() }
        return this
    }

    /** Le manda [o] al otro, detrás de lo que ya espera; false si ahora no están enlazados. */
    fun mandar(o: JSONObject): Boolean = conexion?.let { it.cola.offer(o) } ?: false

    /** Deja el enlace: el otro se entera al cortarse la conexión. */
    override fun close() {
        cerrado = true
        conexion?.cerrar()
        runCatching { servidor?.close() }
        udps.forEach { runCatching { it.close() } }
        hilos.forEach { it.interrupt() }
        runCatching { red.buscando(false) }
    }

    private fun hilo(nombre: String, hace: () -> Unit) {
        val h = Thread({ try { hace() } catch (_: Exception) {} finally { hilos.remove(Thread.currentThread()) } }, nombre)
        h.isDaemon = true
        hilos += h
        h.start()
    }

    private fun cambiar(a: Estado) {
        if (a == estado) return
        estado = a; desde = reloj()
        if (!cerrado) alCambiar()
    }

    // ── Buscarse ──────────────────────────────────────────────────────────────�

    /**
     * Los avisos: mientras no están enlazados, el que se une pregunta cada 5 segundos (desde los dos minutos, cada 15) y el que lo lleva dice que está cada
     * 10, por si a uno de los dos el teléfono no le deja pasar lo que va a todos. Al cambiar de wifi se empieza de nuevo.
     */
    private fun buscarSiempre(red: RedLocal) {
        while (!cerrado) {
            val hay = red.hay
            hayRed(red, hay)
            if (!hay) { Thread.sleep(5_000L / prisa); continue }
            var s: DatagramSocket? = null
            try {
                s = abrirUdp()
                udps += s
                if (cerrado) return
                red.preparar(s)
                red.buscando(conexion == null)
                avisarYEscuchar(s, red, red.difusion())
            } catch (e: InterruptedException) { throw e } catch (e: Exception) {
                // Sin wifi un momento, sin permiso… lo que sea: se vuelve a probar.
                if (!cerrado) Thread.sleep(3_000)
            } finally { s?.let { udps -= it; it.close() } }
        }
    }

    /** Si este teléfono está en esa red. Sin red es no estar en ninguna: las dos búsquedas lo miran, de a una. */
    @Synchronized private fun hayRed(red: RedLocal, hay: Boolean) {
        if (hay) presentes += red else presentes -= red
        if (conexion == null) cambiar(if (presentes.isEmpty()) Estado.SIN_RED else Estado.BUSCA)
    }

    /** Por cuál de las dos se le habla a [d]. */
    private fun redDe(d: InetAddress): RedLocal = privada?.takeIf { it.esSuya(d) } ?: red

    private fun abrirUdp(): DatagramSocket {
        // Un puerto conocido, para que le llegue lo del otro; si están ocupados, cualquiera: igual pregunta y le contestan a ese.
        for (p in puertos + 0) try { return DatagramSocket(p).apply { broadcast = true; soTimeout = 1_000 / prisa } } catch (_: IOException) {}
        throw IOException("sin puertos libres")
    }

    private fun avisarYEscuchar(s: DatagramSocket, red: RedLocal, redes: List<InetAddress>) {
        val empieza = reloj()
        var toca = empieza
        var barrido = empieza + 6_000 / prisa
        var miraLaRed = empieza + 10_000 / prisa
        var enlazado = conexion != null
        val caja = DatagramPacket(ByteArray(128), 128)
        while (!cerrado) {
            val ahora = reloj()
            if (ahora >= miraLaRed) {
                miraLaRed = ahora + 10_000 / prisa
                if (!red.hay || red.difusion() != redes) return
            }
            val sigue = conexion != null
            if (sigue != enlazado) {
                enlazado = sigue; red.buscando(!sigue); toca = ahora; barrido = ahora + 6_000 / prisa
                s.soTimeout = (if (sigue) 5_000 else 1_000) / prisa
            }
            if (!sigue && ahora >= toca) {
                toca = ahora + when { lleva -> 10_000L; ahora - desde < 120_000 -> 5_000L; else -> 15_000L } / prisa
                // Al que se une, la dirección de la última vez: es lo más rápido después de un corte.
                val ultima = ultimaDireccion?.takeIf { redDe(it) === red }
                if (!lleva) ultima?.takeIf { ultimoPuerto > 0 }?.let { conectarA(it, ultimoPuerto) }
                avisar(s, redes + listOfNotNull(ultima))
            }
            if (!sigue && !lleva && ahora >= barrido) {
                barrido = ahora + if (ahora - desde < 180_000) 60_000 else 300_000
                avisar(s, red.vecinas(), pausa = true)
            }
            caja.length = caja.data.size
            try { s.receive(caja) } catch (_: SocketTimeoutException) { continue }
            alOir(s, red, caja)
        }
    }

    private fun avisar(s: DatagramSocket, a: List<InetAddress>, pausa: Boolean = false) {
        val b = Aviso(lleva, puertoDeEspera, yo).aBytes(claves)
        for ((i, d) in a.distinct().withIndex()) for (p in puertos) {
            if (cerrado) return
            // Una dirección a la que no se puede mandar no corta a las demás.
            try { s.send(DatagramPacket(b, b.size, d, p)) } catch (_: Exception) {}
            if (pausa && p == puertos.last() && i % 16 == 15) Thread.sleep(20)
        }
    }

    private fun alOir(s: DatagramSocket, red: RedLocal, caja: DatagramPacket) {
        // Los avisos van a los dos puertos: lo que llega por la red privada lo contesta su búsqueda. Desde la del wifi, la respuesta saldría por el wifi.
        if (red !== privada && redDe(caja.address) !== red) return
        val a = Aviso.leer(caja.data, caja.length, claves) ?: return
        if (a.quien == yo) return
        if (a.lleva == lleva) { val nuevo = !mismoPapel; mismoPapelEn = reloj(); if (nuevo && mismoPapel) alCambiar(); return }
        if (lleva) {
            if (!libre(a.quien)) return
            ultimaDireccion = caja.address
            val b = Aviso(true, puertoDeEspera.takeIf { it > 0 } ?: return, yo).aBytes(claves)
            try { s.send(DatagramPacket(b, b.size, caja.address, caja.port)) } catch (_: Exception) {}
        } else if (a.puerto > 0) conectarA(caja.address, a.puerto)
    }

    // ── Conectarse ──────────────────────────────────────────────────────────────�

    /** El que se une: a la dirección donde contestó el que lo lleva, de a un intento. */
    @Synchronized private fun conectarA(d: InetAddress, puerto: Int) {
        if (cerrado || conectando || conexion != null) return
        conectando = true
        hilo("enlace") {
            val s = Socket()
            try {
                redDe(d).preparar(s)
                try { s.connect(InetSocketAddress(d, puerto), 4_000) } catch (e: IOException) {
                    // Ahí ya no está (salió de casa, volvió en otro puerto): si se insistiera con esa dirección, mientras se la espera no se atiende a la buena.
                    if (d == ultimaDireccion) ultimoPuerto = 0
                    throw e
                }
                val (canal, otro) = Saludo.delQueSeUne(s, claves, yo)
                ultimaDireccion = d; ultimoPuerto = puerto
                Conexion(s, canal, otro).hablar()
            } finally { conectando = false; runCatching { s.close() } }
        }
    }

    /** El que lo lleva: espera a que el otro se conecte. */
    private fun atenderSiempre() {
        while (!cerrado) {
            try {
                ServerSocket(0).use { ss ->
                    servidor = ss
                    if (cerrado) return
                    while (!cerrado) {
                        val s = ss.accept()
                        // Nadie más que el otro teléfono tiene por qué conectarse: con muchos a medias, no se atiende a más.
                        if (esperando.incrementAndGet() > 4) { esperando.decrementAndGet(); runCatching { s.close() }; continue }
                        hilo("enlace") { try { atender(s) } finally { runCatching { s.close() } } }
                    }
                }
            } catch (e: InterruptedException) { throw e } catch (e: Exception) {
                if (!cerrado) Thread.sleep(3_000)
            } finally { servidor = null }
        }
    }

    /** Uno a la vez: con el otro teléfono ya enlazado, un tercero con el mismo código no lo saca. */
    private fun libre(quien: Long): Boolean = conexion.let { it == null || it.otro == quien || reloj() - it.ultimo > 2 * LATIDO_MS }

    private fun atender(s: Socket) {
        var contado = true
        try {
            val (canal, otro) = Saludo.delQueLoLleva(s, claves, yo, ::libre)
            contado = false; esperando.decrementAndGet()
            Conexion(s, canal, otro).hablar()
        } finally { if (contado) esperando.decrementAndGet() }
    }

    /** Los dos ya saben que el otro tiene el código. [ultimo]: cuándo llegó algo por última vez. */
    private inner class Conexion(private val socket: Socket, private val canal: CanalCifrado, val otro: Long) {
        val cola = LinkedBlockingQueue<JSONObject>()
        @Volatile var ultimo = reloj()
        @Volatile private var viva = true
        val porPrivada = socket.inetAddress?.let { privada?.esSuya(it) } == true

        /** Lee lo del otro hasta que se corte. */
        fun hablar() {
            socket.tcpNoDelay = true
            socket.soTimeout = SIN_NADA_MS.toInt()
            cola += saludo()
            synchronized(this@EnlaceDeTelefonos) {
                if (cerrado) return cerrar()
                // La del mismo teléfono que quedó a medias al cortarse el wifi: vale la nueva.
                conexion?.cerrar()
                conexion = this
            }
            hilo("enlace-manda") { mandarSiempre() }
            cambiar(Estado.ENLAZADO)
            try {
                while (viva && !cerrado) {
                    val o = canal.recibir()
                    ultimo = reloj()
                    if (o.optString("t") != LATIDO) alRecibir(o)
                }
            } finally {
                cerrar()
                val era = synchronized(this@EnlaceDeTelefonos) { (conexion === this).also { if (it) conexion = null } }
                if (era) cambiar(Estado.BUSCA)
            }
        }

        private fun mandarSiempre() {
            try {
                while (viva && !cerrado) canal.mandar(cola.poll(LATIDO_MS, TimeUnit.MILLISECONDS) ?: JSONObject().put("t", LATIDO))
            } finally { cerrar() }
        }

        fun cerrar() { viva = false; runCatching { socket.close() } }
    }

    companion object {
        /** Los puertos donde se buscan (UDP): el primero libre; los demás, por si otra app usa ese. */
        val PUERTOS = listOf(47_485, 47_486)
        const val LATIDO_MS = 5_000L
        const val SIN_NADA_MS = 20_000L
        private const val LATIDO = "latido"
        private const val VIEJO = Long.MIN_VALUE / 2
    }
}

/**
 * La red local donde se buscan los dos teléfonos ([EnlaceDeTelefonos]). En el celular, la app le suma lo de Android (que vaya por el wifi y que deje pasar lo
 * que va a todos); en las pruebas es una de mentira.
 */
interface RedLocal {
    /** La dirección «para todos» de cada red local (el wifi, el punto de acceso del teléfono). Vacío: no está en ninguna. */
    fun difusion(): List<InetAddress>
    /** Este teléfono está en una de esas redes. */
    val hay: Boolean get() = difusion().isNotEmpty()
    /** Las demás direcciones de esas redes, para preguntar una por una donde el wifi no pasa lo que va a todos. */
    fun vecinas(): List<InetAddress>
    fun preparar(s: DatagramSocket) {}
    fun preparar(s: Socket) {}
    /** Mientras los dos se buscan. */
    fun buscando(si: Boolean) {}
}

/** Las redes locales de este equipo, por sus direcciones: las privadas (192.168…, 10…, 172.16…) con dirección de difusión, sin la red móvil ni una VPN. */
object RedDelEquipo : RedLocal {
    private class Red(val mia: Inet4Address, val todos: InetAddress, val prefijo: Int)

    /** Las de la red móvil y los túneles no son la casa: ahí no se busca a nadie. */
    private val AJENAS = listOf("rmnet", "ccmni", "seth", "wwan", "epdg", "pdp", "ppp", "tun", "tap", "ipsec", "clat", "v4-", "dummy", "docker", "veth", "br-")

    private fun redes(): List<Red> = try {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { n -> n.isUp && !n.isLoopback && !n.isPointToPoint && AJENAS.none { n.name.startsWith(it) } }
            .flatMap { it.interfaceAddresses }
            .mapNotNull { a -> (a.address as? Inet4Address)?.takeIf { it.isSiteLocalAddress }?.let { mia -> a.broadcast?.let { Red(mia, it, a.networkPrefixLength.toInt()) } } }
    } catch (e: IOException) { emptyList() }

    override fun difusion(): List<InetAddress> = redes().map { it.todos }.distinct().sortedBy { it.hostAddress }

    /** Las 254 que comparten los tres primeros números: también en una red más grande, donde los teléfonos de una casa suelen quedar cerca. */
    override fun vecinas(): List<InetAddress> = redes().filter { it.prefijo >= 16 }.take(2).flatMap { vecinasDe(it.mia) }

    internal fun vecinasDe(mia: Inet4Address): List<InetAddress> {
        val b = mia.address
        return (1..254).filter { it != (b[3].toInt() and 0xFF) }.map { InetAddress.getByAddress(byteArrayOf(b[0], b[1], b[2], it.toByte())) }
    }
}

/**
 * La red privada de los dos teléfonos (v1.394; Angel: «Puedes agregarle un tipo vpn», «Para los dos teléfonos»): una app como Tailscale puesta en los dos los
 * junta aunque estén en casas distintas o con datos. La app no la arma ni la enciende: la usa si está. Por ella van solo las dos apps ([EnlaceDeTelefonos]);
 * la conexión con el juego sigue como siempre.
 *
 * Ahí no hay «para todos» ni vecinos que probar: hay que saber la dirección del otro. Se aprende sola la primera vez que se enlazan (en el mismo wifi, por
 * ejemplo), llega con el código copiado ([CodigoDelGrupo.paraCopiar]) o se escribe. Con que la sepa uno de los dos alcanza.
 *
 * [enLaVpn]: las direcciones que la VPN del celular le da a este teléfono, si hay una que lleve lo de la app. [leer] y [guardar]: la del otro teléfono.
 * [entiende]: en las pruebas, para que valga también la de esta máquina.
 */
class RedPrivada(
    private val enLaVpn: () -> List<InetAddress>,
    private val leer: () -> String,
    private val guardar: (String) -> Unit,
    private val entiende: (String) -> InetAddress? = { direccion(it) },
) : RedLocal {
    /**
     * La de este teléfono, para dársela al otro. Solo si es de las de Tailscale ([deTailscale]): la que da una VPN de las que cambian de país no le sirve a
     * nadie.
     */
    val mia: String? get() = enLaVpn().firstOrNull { deTailscale(it) }?.hostAddress
    /** La del otro teléfono; vacía si no se sabe. */
    val delOtro: String get() = leer()

    /** Hay por dónde encontrarse: una como Tailscale o, con cualquier otra VPN, si se escribió la dirección del otro. */
    override val hay: Boolean get() = enLaVpn().let { v -> v.any { deTailscale(it) } || v.isNotEmpty() && entiende(delOtro) != null }
    override fun difusion(): List<InetAddress> = listOfNotNull(entiende(delOtro))
    override fun vecinas(): List<InetAddress> = emptyList()

    /** A [d] se llega por esta red y no por el wifi. */
    fun esSuya(d: InetAddress): Boolean = deTailscale(d) || d == entiende(delOtro)

    /** El otro teléfono dijo la suya, ya enlazados. Devuelve si es nueva. */
    fun aprender(texto: String): Boolean {
        val d = direccion(texto)?.takeIf { deTailscale(it) }?.hostAddress ?: return false
        if (d == delOtro) return false
        guardar(d)
        return true
    }

    companion object {
        private val CUATRO = Regex("(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})")
        private val SUELTA = Regex("(?<![\\d.])" + CUATRO.pattern + "(?![\\d.])")

        /** Las que reparte Tailscale: de 100.64.0.0 a 100.127.255.255. */
        fun deTailscale(d: InetAddress): Boolean = d.address.let { it.size == 4 && it[0].toInt() == 100 && (it[1].toInt() and 0xC0) == 64 }

        /**
         * La dirección que dice [texto], si es de una red privada; null si no. Una de internet no vale: el aviso con que se buscan saldría a la calle, y con él se
         * puede probar la contraseña del grupo.
         */
        fun direccion(texto: String): InetAddress? {
            val n = CUATRO.matchEntire(texto.trim())?.groupValues?.drop(1)?.map { it.toInt() } ?: return null
            if (n.any { it > 255 }) return null
            return InetAddress.getByAddress(ByteArray(4) { n[it].toByte() }).takeIf { it.isSiteLocalAddress || deTailscale(it) }
        }

        /** La dirección de Tailscale que venga en lo pegado con el código, en un renglón que no es el del código; null si no trae. */
        fun enTexto(texto: String): String? = texto.lineSequence().filter { CodigoDelGrupo.SEPARADOR !in it }
            .flatMap { SUELTA.findAll(it).map { m -> m.value } }.firstNotNullOfOrNull { t -> direccion(t)?.takeIf { deTailscale(it) }?.hostAddress }
    }
}

/** Lo que sale del código para el enlace ([EnlaceDeTelefonos]): el código mismo nunca viaja. */
internal class ClavesDelEnlace private constructor(private val maestra: ByteArray) {
    private val buscar = de("buscar")
    private val probar = de("probar")

    /** Una clave para [para] (de esta conexión, con lo que puso al azar cada uno). */
    fun de(para: String, vararg azar: ByteArray): ByteArray = hmac(maestra, para.toByteArray(), *azar)
    /** La firma de un aviso: 16 bytes. */
    fun firmaDeAviso(b: ByteArray): ByteArray = hmac(buscar, b).copyOf(16)
    fun prueba(vararg b: ByteArray): ByteArray = hmac(probar, *b)

    companion object {
        /** Hecha a propósito lenta (una décima de segundo en un teléfono): probar un código tras otro cuesta. */
        private const val VUELTAS = 60_000

        fun de(c: CodigoDelGrupo.Leido): ClavesDelEnlace =
            ClavesDelEnlace(pbkdf2(c.contrasena.toByteArray(), ("ro-idle:enlace:1:" + NombreDelGrupo.limpio(c.nombre).lowercase()).toByteArray(), VUELTAS))

        fun hmac(clave: ByteArray, vararg b: ByteArray): ByteArray =
            Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(clave, "HmacSHA256")); b.forEach { update(it) }; doFinal() }

        /** PBKDF2 con HMAC-SHA256, 32 bytes (un bloque): escrito aquí para que dé lo mismo en Android y en la JVM con una «ñ» en la contraseña. */
        fun pbkdf2(clave: ByteArray, sal: ByteArray, vueltas: Int): ByteArray {
            val m = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(clave, "HmacSHA256")) }
            m.update(sal)
            var u = m.doFinal(byteArrayOf(0, 0, 0, 1))
            val r = u.copyOf()
            repeat(vueltas - 1) {
                u = m.doFinal(u)
                for (i in r.indices) r[i] = (r[i].toInt() xor u[i].toInt()).toByte()
            }
            return r
        }
    }
}

/** «Aquí estoy» (UDP): si es el que lleva el grupo, en qué [puerto] espera. Firmado con el código: el de otra gente no se entiende. */
internal data class Aviso(val lleva: Boolean, val puerto: Int, val quien: Long) {
    fun aBytes(k: ClavesDelEnlace): ByteArray {
        val b = ByteBuffer.allocate(LARGO - 16).put(MARCA).put(if (lleva) 1 else 0).putShort(puerto.toShort()).putLong(quien).putLong(SecureRandom().nextLong()).array()
        return b + k.firmaDeAviso(b)
    }

    companion object {
        val MARCA = byteArrayOf('R'.code.toByte(), 'O'.code.toByte(), 'I'.code.toByte(), 1)
        private const val LARGO = 4 + 1 + 2 + 8 + 8 + 16

        fun leer(b: ByteArray, largo: Int, k: ClavesDelEnlace): Aviso? {
            if (largo != LARGO || !b.copyOf(4).contentEquals(MARCA)) return null
            if (!MessageDigest.isEqual(k.firmaDeAviso(b.copyOf(LARGO - 16)), b.copyOfRange(LARGO - 16, LARGO))) return null
            val l = ByteBuffer.wrap(b, 4, LARGO - 4)
            return Aviso(l.get().toInt() == 1, l.short.toInt() and 0xFFFF, l.long)
        }
    }
}

/**
 * Al conectarse, cada uno prueba que tiene el código sin mandarlo: pone algo al azar y el otro lo devuelve firmado. De ahí salen las claves de esa conexión, una
 * por lado: lo grabado de otra vez no sirve.
 */
internal object Saludo {
    private const val AZAR = 16
    private const val PRUEBA = 32
    private const val ESPERA_MS = 6_000

    private fun azar() = ByteArray(AZAR).also { SecureRandom().nextBytes(it) }
    private fun bytes(n: Long) = ByteBuffer.allocate(8).putLong(n).array()

    /** El que se une. Devuelve por dónde hablar y quién es el otro. */
    fun delQueSeUne(s: Socket, k: ClavesDelEnlace, yo: Long): Pair<CanalCifrado, Long> {
        s.soTimeout = ESPERA_MS
        val sale = DataOutputStream(s.getOutputStream()); val entra = DataInputStream(s.getInputStream())
        val mio = azar()
        sale.write(Aviso.MARCA + bytes(yo) + mio); sale.flush()
        val libre = entra.readByte()
        val otro = entra.readLong()
        val suyo = ByteArray(AZAR).also { entra.readFully(it) }
        val prueba = ByteArray(PRUEBA).also { entra.readFully(it) }
        val todo = arrayOf(byteArrayOf(libre), bytes(yo), mio, bytes(otro), suyo)
        if (!MessageDigest.isEqual(prueba, k.prueba("lleva".toByteArray(), *todo))) throw IOException("el otro no tiene el código")
        if (libre.toInt() != 1) throw IOException("el otro ya está enlazado")
        sale.write(k.prueba("une".toByteArray(), *todo)); sale.flush()
        return CanalCifrado(s.getInputStream(), s.getOutputStream(), k.de("une-lleva", mio, suyo), k.de("lleva-une", mio, suyo)) to otro
    }

    /** El que lo lleva. [libre]: si atiende a ese teléfono (con otro ya enlazado, no). */
    fun delQueLoLleva(s: Socket, k: ClavesDelEnlace, yo: Long, libre: (Long) -> Boolean): Pair<CanalCifrado, Long> {
        s.soTimeout = ESPERA_MS
        val sale = DataOutputStream(s.getOutputStream()); val entra = DataInputStream(s.getInputStream())
        val marca = ByteArray(4).also { entra.readFully(it) }
        if (!marca.contentEquals(Aviso.MARCA)) throw IOException("no es la app")
        val otro = entra.readLong()
        val suyo = ByteArray(AZAR).also { entra.readFully(it) }
        val si = otro != yo && libre(otro)
        val mio = azar()
        val todo = arrayOf(byteArrayOf(if (si) 1 else 0), bytes(otro), suyo, bytes(yo), mio)
        sale.write(todo[0] + todo[3] + mio + k.prueba("lleva".toByteArray(), *todo)); sale.flush()
        if (!si) throw IOException("ya hay otro enlazado")
        val prueba = ByteArray(PRUEBA).also { entra.readFully(it) }
        if (!MessageDigest.isEqual(prueba, k.prueba("une".toByteArray(), *todo))) throw IOException("el otro no tiene el código")
        return CanalCifrado(s.getInputStream(), s.getOutputStream(), k.de("lleva-une", suyo, mio), k.de("une-lleva", suyo, mio)) to otro
    }
}

/**
 * Por donde se mandan los mensajes ya enlazados: cada uno, un JSON comprimido y cifrado con AES-GCM. El número de mensaje va en el cifrado: uno repetido, de
 * otra vez o cambiado en el camino no se abre y se corta la conexión.
 */
internal class CanalCifrado(entrada: InputStream, salida: OutputStream, claveSale: ByteArray, claveEntra: ByteArray) {
    private val entra = DataInputStream(entrada.buffered())
    private val sale = DataOutputStream(salida.buffered())
    private val kSale = SecretKeySpec(claveSale, "AES")
    private val kEntra = SecretKeySpec(claveEntra, "AES")
    private var nSale = 0L
    private var nEntra = 0L

    fun mandar(o: JSONObject) {
        val c = cifrador(Cipher.ENCRYPT_MODE, kSale, nSale++).doFinal(comprimir(o.toString().toByteArray()))
        if (c.size > MAX) throw IOException("mensaje muy grande")
        sale.writeInt(c.size); sale.write(c); sale.flush()
    }

    fun recibir(): JSONObject {
        val n = entra.readInt()
        if (n !in 17..MAX) throw IOException("mensaje de $n bytes")
        val c = ByteArray(n).also { entra.readFully(it) }
        val t = String(expandir(cifrador(Cipher.DECRYPT_MODE, kEntra, nEntra++).doFinal(c)))
        return try { JSONObject(t) } catch (e: org.json.JSONException) { throw IOException("mensaje que no se entiende") }
    }

    private fun cifrador(modo: Int, k: SecretKeySpec, n: Long) =
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(modo, k, GCMParameterSpec(128, ByteBuffer.allocate(12).putInt(0).putLong(n).array())) }

    companion object {
        /** Lo más grande que se manda de una vez: una mochila entera pesa unos 5 KB. */
        const val MAX = 4 * 1024 * 1024
        private const val MAX_ABIERTO = 32 * 1024 * 1024

        fun comprimir(b: ByteArray): ByteArray {
            val d = Deflater(Deflater.BEST_SPEED)
            try {
                d.setInput(b); d.finish()
                val r = ByteArrayOutputStream(b.size / 3 + 64); val caja = ByteArray(8_192)
                while (!d.finished()) r.write(caja, 0, d.deflate(caja))
                return r.toByteArray()
            } finally { d.end() }
        }

        fun expandir(b: ByteArray): ByteArray {
            val i = Inflater()
            try {
                i.setInput(b)
                val r = ByteArrayOutputStream(b.size * 4); val caja = ByteArray(8_192)
                while (!i.finished()) {
                    val n = i.inflate(caja)
                    if (n == 0 && (i.needsInput() || i.needsDictionary()) || r.size() > MAX_ABIERTO) throw IOException("mensaje a medias")
                    r.write(caja, 0, n)
                }
                return r.toByteArray()
            } catch (e: java.util.zip.DataFormatException) { throw IOException("mensaje que no se entiende") } finally { i.end() }
        }
    }
}
