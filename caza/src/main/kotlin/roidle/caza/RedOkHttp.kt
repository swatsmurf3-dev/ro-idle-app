package roidle.caza

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import roidle.nucleo.Red
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * El WebSocket hacia el puente del juego. Todo lo que llega se pasa al hilo de la sesión ([hilo]),
 * para que la sesión nunca se llame desde dos hilos a la vez. Sin Android desde siempre: en la caza desde la v1.307, para el celular y
 * el servidor.
 */
class RedOkHttp(
    private val hilo: Executor,
    private val alAbrir: (Int) -> Unit,
    private val alRecibir: (Int, ByteArray) -> Unit,
    private val alCerrar: (Int, Int, String) -> Unit,
) : Red {
    private val cliente = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // el latido lo lleva la sesión
        .build()

    /**
     * Para leer archivos del juego (versión, puente, mapas): con tiempo límite. Se llama desde el hilo de las sesiones,
     * y una respuesta que nunca llega no puede dejarlas paradas a todas.
     */
    private val clienteArchivos = cliente.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()

    /** Los mapas de casillas (archivos grandes, en su propio hilo): sin tope total, pero sin quedarse esperando para siempre. */
    private val clienteBinario = cliente.newBuilder().readTimeout(20, TimeUnit.SECONDS).build()

    /**
     * Pasa un aviso del socket al hilo de la sesión. Al detener todo, ese hilo ya se apagó y el aviso del cierre llega
     * después: se descarta (si la excepción saliera del hilo de OkHttp, Android cerraría la app entera).
     */
    private fun pasar(accion: () -> Unit) {
        try { hilo.execute(accion) } catch (e: RejectedExecutionException) { }
    }

    private val sockets = ConcurrentHashMap<Int, WebSocket>()
    private val siguiente = AtomicInteger(1)

    override fun abrir(url: String): Int {
        val id = siguiente.getAndIncrement()
        val pedido = Request.Builder()
            .url(destino(url))
            // El puente atiende al juego que vive en esta página.
            .header("Origin", "https://play.roclassicidle.com.br")
            .header("User-Agent", BuildConfigLite.agente)
            .build()
        val ws = cliente.newWebSocket(pedido, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                pasar { alAbrir(id) }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val datos = bytes.toByteArray()
                pasar { alRecibir(id, datos) }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val datos = text.toByteArray(Charsets.ISO_8859_1)
                pasar { alRecibir(id, datos) }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                sockets.remove(id)
                cerrandose.remove(webSocket)
                pasar { alCerrar(id, code, reason) }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                sockets.remove(id)
                cerrandose.remove(webSocket)
                val http = response?.let { " · HTTP ${it.code}" } ?: ""
                pasar { alCerrar(id, -1, (t.message ?: t.javaClass.simpleName) + http) }
            }
        })
        sockets[id] = ws
        return id
    }

    override fun enviar(conexion: Int, datos: ByteArray) {
        sockets[conexion]?.send(datos.toByteString())
    }

    override fun cerrar(conexion: Int) {
        val ws = sockets.remove(conexion) ?: return
        cerrandose += ws
        // false: ya se estaba cerrando (lo cerró el juego) o ya se cortó; no hay nada que esperar.
        if (!ws.close(1000, null)) cerrandose -= ws
    }

    fun texto(url: String): String {
        val pedido = Request.Builder().url(destino(url)).header("User-Agent", BuildConfigLite.agente).build()
        clienteArchivos.newCall(pedido).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
            return r.body?.string() ?: ""
        }
    }

    /** Un archivo binario (los mapas de casillas del juego). */
    fun bytes(url: String): ByteArray {
        val pedido = Request.Builder().url(destino(url)).header("User-Agent", BuildConfigLite.agente).build()
        clienteBinario.newCall(pedido).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
            return r.body?.bytes() ?: ByteArray(0)
        }
    }

    companion object {
        /**
         * A dónde va de verdad cada dirección (v1.312). Solo lo cambian las pruebas, para jugar contra el juego de mentira, y solo puede
         * llevar a la propia máquina (127.0.0.1 o localhost): ni por error sale una contraseña hacia otro lado. En el celular y en el
         * servidor es null, y todo va al juego. La contraseña sigue yendo solo a un puente cifrado del juego: eso lo mira la sesión en la
         * config (`PuenteDelJuego`), antes de llegar aquí.
         */
        @Volatile var desvio: ((String) -> String)? = null

        /** [url], o adonde la lleva el [desvio] de las pruebas. */
        fun destino(url: String): String {
            val d = desvio ?: return url
            val nueva = d(url)
            val host = nueva.replaceFirst(Regex("^ws", RegexOption.IGNORE_CASE), "http").toHttpUrlOrNull()?.host
            require(host == "127.0.0.1" || host == "localhost") { "El desvío de las pruebas solo lleva a la propia máquina, no a $nueva." }
            return nueva
        }

        /** Las conexiones que cerró la app y el juego todavía no contestó (v1.311). */
        private val cerrandose: MutableSet<WebSocket> = ConcurrentHashMap.newKeySet()

        /**
         * Espera, como mucho [ms], a que el juego conteste el cierre de las conexiones que cerró la app: entonces ya le llegó lo último que
         * se le mandó antes (que la cuenta sale del juego, para que la suelte ya). El programa del servidor lo espera antes de salir
         * (v1.311); el celular no espera. true si ya no queda ninguna por contestar.
         */
        fun esperarCierres(ms: Long): Boolean {
            val hasta = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(ms)
            while (cerrandose.isNotEmpty()) {
                if (System.nanoTime() >= hasta) return false
                try { Thread.sleep(20) } catch (e: InterruptedException) { return false }
            }
            return true
        }
    }
}
