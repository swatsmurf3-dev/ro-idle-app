package roidle.caza

import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.ByteString
import org.junit.After
import org.junit.Test
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * La conexión con el juego, fuera de Android (v1.307): lo mismo que en el celular contra un servidor de mentira. Lo que llega pasa por el
 * hilo de la sesión, y el juego ve el Origin y el User-Agent de siempre.
 */
class RedOkHttpTest {
    private val servidor = MockWebServer()
    private val hilo = Executors.newSingleThreadExecutor { r -> Thread(r, "sesion") }
    private val avisos = LinkedBlockingQueue<String>()

    @After fun cerrar() {
        RedOkHttp.desvio = null
        hilo.shutdownNow()
        servidor.shutdown()
    }

    private fun aviso(): String = avisos.poll(5, TimeUnit.SECONDS) ?: error("no llegó nada")

    // Los puentes de mentira van aparte: una clase dentro de una prueba con tildes en el nombre no se puede guardar en todos los discos.

    /** El puente del juego de mentira: devuelve lo que le llega y cierra cuando se le pide. */
    private fun eco() = object : WebSocketListener() {
        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            webSocket.send(bytes)
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(code, null)
        }
    }

    /** Uno que manda algo apenas se abre. */
    private fun saluda() = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            webSocket.send(ByteString.of(1))
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(code, null)
        }
    }

    /** Uno que anota lo que le llega y contesta el cierre, enseguida o a los [demoraMs] (un juego lento). */
    private class Anota(val demoraMs: Long = 0L) : WebSocketListener() {
        val llego = LinkedBlockingQueue<String>()

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            llego.add("mensaje ${bytes.toByteArray().toList()}")
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            llego.add("cierre $code")
            if (demoraMs == 0L) webSocket.close(code, null)
            else Thread({ Thread.sleep(demoraMs); webSocket.close(code, null) }, "juego-lento").start()
        }
    }

    private fun red() = RedOkHttp(
        hilo = hilo,
        alAbrir = { id -> avisos.add("abrió $id en ${Thread.currentThread().name}") },
        alRecibir = { id, datos -> avisos.add("recibió $id: ${datos.toList()} en ${Thread.currentThread().name}") },
        alCerrar = { id, codigo, _ -> avisos.add("cerró $id con $codigo") },
    )

    @Test fun `abre, manda, recibe y cierra - y todo llega en el hilo de la sesión`() {
        servidor.enqueue(MockResponse().withWebSocketUpgrade(eco()))
        val r = red()
        val id = r.abrir(servidor.url("/").toString().replaceFirst("http", "ws"))
        assertEquals("abrió $id en sesion", aviso())
        r.enviar(id, byteArrayOf(0x7d, 0x00, 1))
        assertEquals("recibió $id: [125, 0, 1] en sesion", aviso())
        r.cerrar(id)
        // Una conexión cerrada no manda nada.
        r.enviar(id, byteArrayOf(1))
        val pedido = servidor.takeRequest(5, TimeUnit.SECONDS)!!
        assertEquals("https://play.roclassicidle.com.br", pedido.getHeader("Origin"))
        assertEquals(BuildConfigLite.agente, pedido.getHeader("User-Agent"))
        assertTrue(BuildConfigLite.agente.startsWith("RoIdleApp/") && BuildConfigLite.agente.endsWith(" (Android)"))
    }

    @Test fun `una conexión que no abre avisa el cierre con -1`() {
        servidor.enqueue(MockResponse().setResponseCode(503))
        val r = red()
        val id = r.abrir(servidor.url("/").toString().replaceFirst("http", "ws"))
        assertEquals("cerró $id con -1", aviso())
    }

    @Test fun `lee los archivos del juego como texto o binario, y un error es un error`() {
        servidor.enqueue(MockResponse().setBody("{\"versao\":\"1.2.2\"}"))
        servidor.enqueue(MockResponse().setBody(okio.Buffer().write(byteArrayOf(1, 2, 3))))
        servidor.enqueue(MockResponse().setResponseCode(404))
        val r = red()
        assertEquals("{\"versao\":\"1.2.2\"}", r.texto(servidor.url("/versao.json").toString()))
        assertEquals(listOf<Byte>(1, 2, 3), r.bytes(servidor.url("/mapa.gat").toString()).toList())
        assertFailsWith<IllegalStateException> { r.texto(servidor.url("/no-esta").toString()) }
        assertEquals(BuildConfigLite.agente, servidor.takeRequest().getHeader("User-Agent"))
    }

    @Test fun `con el hilo de la sesión apagado, lo que llega se descarta sin error`() {
        servidor.enqueue(MockResponse().withWebSocketUpgrade(saluda()))
        val apagado = Executors.newSingleThreadExecutor().also { it.shutdown() }
        val r = RedOkHttp(apagado, alAbrir = { avisos.add("abrió") }, alRecibir = { _, _ -> avisos.add("recibió") }, alCerrar = { _, _, _ -> })
        val id = r.abrir(servidor.url("/").toString().replaceFirst("http", "ws"))
        servidor.takeRequest(5, TimeUnit.SECONDS)
        Thread.sleep(300)
        r.cerrar(id)
        assertTrue(avisos.isEmpty())
    }

    @Test fun `al cerrar, lo último que se mandó llega antes que el cierre - y se puede esperar a que el juego conteste`() {
        // v1.311: el programa del servidor, antes de salir, espera que el juego sepa que cada cuenta sale (así la suelta ya).
        val juego = Anota()
        servidor.enqueue(MockResponse().withWebSocketUpgrade(juego))
        val r = red()
        val id = r.abrir(servidor.url("/").toString().replaceFirst("http", "ws"))
        assertEquals("abrió $id en sesion", aviso())
        r.enviar(id, byteArrayOf(0x7d, 0x02))
        r.cerrar(id)
        assertTrue(RedOkHttp.esperarCierres(5_000))
        assertEquals(listOf("mensaje [125, 2]", "cierre 1000"), listOf(juego.llego.poll(), juego.llego.poll()))
    }

    @Test fun `un juego que tarda en contestar el cierre - se lo espera solo lo que se dice`() {
        val juego = Anota(demoraMs = 1_500L)
        servidor.enqueue(MockResponse().withWebSocketUpgrade(juego))
        val r = red()
        val id = r.abrir(servidor.url("/").toString().replaceFirst("http", "ws"))
        assertEquals("abrió $id en sesion", aviso())
        r.cerrar(id)
        assertEquals("cierre 1000", juego.llego.poll(5, TimeUnit.SECONDS))
        val desde = System.nanoTime()
        assertFalse(RedOkHttp.esperarCierres(300))
        assertTrue((System.nanoTime() - desde) / 1_000_000 >= 250)
        // Cuando contesta, ya no queda nada que esperar (y las pruebas que siguen no esperan por ella).
        assertTrue(RedOkHttp.esperarCierres(5_000))
    }

    @Test fun `cerrar dos veces, o una conexión que no está, no deja nada que esperar`() {
        servidor.enqueue(MockResponse().withWebSocketUpgrade(eco()))
        val r = red()
        val id = r.abrir(servidor.url("/").toString().replaceFirst("http", "ws"))
        assertEquals("abrió $id en sesion", aviso())
        r.cerrar(id)
        r.cerrar(id)
        r.cerrar(999)
        assertTrue(RedOkHttp.esperarCierres(5_000))
    }

    @Test fun `con el desvío de las pruebas, las direcciones del juego van al de mentira`() {
        // v1.312: así el servidor caza contra un juego de mentira en la propia máquina.
        val local = servidor.url("/").toString().trimEnd('/')
        RedOkHttp.desvio = { it.replace(Regex("^https://[^/]+"), local).replace(Regex("^wss://[^/]+"), local.replaceFirst("http", "ws")) }
        servidor.enqueue(MockResponse().setBody("{\"login\":55}"))
        servidor.enqueue(MockResponse().withWebSocketUpgrade(eco()))
        val r = red()
        assertEquals("{\"login\":55}", r.texto("https://play.roclassicidle.com.br/versao-do-cliente.json"))
        assertEquals("/versao-do-cliente.json", servidor.takeRequest(5, TimeUnit.SECONDS)!!.path)
        val id = r.abrir("wss://ws.roclassicidle.com.br/127.0.0.1:6900")
        assertEquals("abrió $id en sesion", aviso())
        assertEquals("/127.0.0.1:6900", servidor.takeRequest(5, TimeUnit.SECONDS)!!.path)
        r.cerrar(id)
        assertTrue(RedOkHttp.esperarCierres(5_000))
    }

    @Test fun `el desvío solo lleva a la propia máquina - hacia otro lado no sale nada`() {
        for (otro in listOf("https://otro.example.com/x", "http://127.0.0.1@otro.example.com/x", "ws://10.0.0.5:80/x")) {
            RedOkHttp.desvio = { otro }
            assertFailsWith<IllegalArgumentException> { RedOkHttp.destino("https://play.roclassicidle.com.br/Config.local.js") }
            assertFailsWith<IllegalArgumentException> { red().texto("https://play.roclassicidle.com.br/Config.local.js") }
        }
        RedOkHttp.desvio = null
        assertEquals("wss://ws.roclassicidle.com.br/127.0.0.1:6900", RedOkHttp.destino("wss://ws.roclassicidle.com.br/127.0.0.1:6900"))
        assertEquals(0, servidor.requestCount)
    }
}
