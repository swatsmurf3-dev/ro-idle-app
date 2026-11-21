package roidle.app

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
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * El WebSocket hacia el puente del juego. Todo lo que llega se pasa al hilo de la sesión ([hilo]),
 * para que la sesión nunca se llame desde dos hilos a la vez.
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

    private val sockets = ConcurrentHashMap<Int, WebSocket>()
    private val siguiente = AtomicInteger(1)

    override fun abrir(url: String): Int {
        val id = siguiente.getAndIncrement()
        val pedido = Request.Builder()
            .url(url)
            // El puente atiende al juego que vive en esta página.
            .header("Origin", "https://play.roclassicidle.com.br")
            .header("User-Agent", "RoIdleApp/${BuildConfigLite.version} (Android)")
            .build()
        val ws = cliente.newWebSocket(pedido, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                hilo.execute { alAbrir(id) }
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val datos = bytes.toByteArray()
                hilo.execute { alRecibir(id, datos) }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val datos = text.toByteArray(Charsets.ISO_8859_1)
                hilo.execute { alRecibir(id, datos) }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                sockets.remove(id)
                hilo.execute { alCerrar(id, code, reason) }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                sockets.remove(id)
                val http = response?.let { " · HTTP ${it.code}" } ?: ""
                hilo.execute { alCerrar(id, -1, (t.message ?: t.javaClass.simpleName) + http) }
            }
        })
        sockets[id] = ws
        return id
    }

    override fun enviar(conexion: Int, datos: ByteArray) {
        sockets[conexion]?.send(datos.toByteString())
    }

    override fun cerrar(conexion: Int) {
        sockets.remove(conexion)?.close(1000, null)
    }

    fun texto(url: String): String {
        val pedido = Request.Builder().url(url).header("User-Agent", "RoIdleApp/${BuildConfigLite.version} (Android)").build()
        cliente.newCall(pedido).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
            return r.body?.string() ?: ""
        }
    }

    /** Un archivo binario (los mapas de casillas del juego). */
    fun bytes(url: String): ByteArray {
        val pedido = Request.Builder().url(url).header("User-Agent", "RoIdleApp/${BuildConfigLite.version} (Android)").build()
        cliente.newCall(pedido).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
            return r.body?.bytes() ?: ByteArray(0)
        }
    }
}
