package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.caza.Pantalla
import roidle.caza.Plataforma
import roidle.caza.SinPantalla
import roidle.nucleo.Cuenta
import roidle.nucleo.Evento
import roidle.nucleo.TusGrupos
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * v1.324: cambiar tus cuentas o tus grupos con la app conectada. La caza entera, sin salir de este equipo: las conexiones al juego llegan a un
 * intermediario mudo ([Mudo]) que las cuenta y no las pasa. Cambiar quién lleva el primer grupo vuelve a conectar (antes se detenía todo), los datos nuevos de quien lo lleva también, y la
 * cuenta que pones donde quitaste una que jugabas a mano se conecta.
 */
class CambiarTusCuentasV324Test {
    @get:Rule val tmp = TemporaryFolder()

    private class Lado : LadoDeLaCaza {
        val pedido: MutableList<String> = java.util.Collections.synchronizedList(ArrayList())
        override fun enCurso(texto: String) = true
        override fun avisar(id: Int, titulo: String, texto: String) { pedido += "aviso: $titulo" }
        override fun despierto(si: Boolean) { pedido += if (si) "despierto" else "dormir" }
        override fun termino() { pedido += "terminó" }
        override fun alReloj(tranquilo: Boolean) { }
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
    }

    /** Recibe las conexiones al puente del juego, las cuenta y no contesta: nada llega al juego. */
    private class Mudo : AutoCloseable {
        private val puerta = ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"))
        private val abiertos = java.util.concurrent.CopyOnWriteArrayList<Socket>()
        val conexiones = LinkedBlockingQueue<String>()
        val puerto: Int get() = puerta.localPort
        init {
            Thread({
                try { while (true) { val s = puerta.accept(); abiertos += s; conexiones += s.getInputStream().bufferedReader().readLine().orEmpty() } } catch (e: IOException) { }
            }, "mudo").apply { isDaemon = true }.start()
        }
        override fun close() { puerta.close(); abiertos.forEach { it.close() } }
    }

    /** Sin salida a internet: el puente del juego va al [Mudo]; lo demás (la versión del juego), a un puerto cerrado. */
    private class SinInternet(val mudo: Int) : ProxySelector() {
        override fun select(uri: URI?): List<Proxy> =
            listOf(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", if (uri?.host == "ws.roclassicidle.com.br") mudo else 1)))
        override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) { }
    }

    private val mudo = Mudo()
    private val conexiones get() = mudo.conexiones
    /** Lo que la caza deja para dentro de 4 s (volver a conectar): la prueba lo corre cuando quiere. */
    private val alRato = LinkedBlockingQueue<() -> Unit>()
    private val proxyDeAntes: ProxySelector? = ProxySelector.getDefault()
    private val lado = Lado()
    private lateinit var alm: AlmacenesEnArchivos
    private lateinit var caza: Caza

    @Before fun abrir() {
        ProxySelector.setDefault(SinInternet(mudo.puerto))
        Plataforma.pantalla = object : Pantalla {
            override fun enSuHilo() = false
            override fun despues(ms: Long, accion: () -> Unit) { if (ms == 4_000L) alRato += accion else SinPantalla.despues(ms, accion) }
        }
        alm = AlmacenesEnArchivos(tmp.root)
        caza = Caza(alm, lado)
    }

    @After fun cerrar() {
        caza.alCerrar("Terminó la prueba.")
        Plataforma.pantalla = SinPantalla
        ProxySelector.setDefault(proxyDeAntes)
        mudo.close()
        Registro.activo = false
    }

    private fun conectar(cuantas: Int) {
        caza.arrancarSiNoAnda(null)
        esperarConexiones(cuantas)
    }

    private fun esperarConexiones(cuantas: Int) = repeat(cuantas) { assertNotNull("se conecta la ${it + 1} de $cuantas", conexiones.poll(10, TimeUnit.SECONDS)) }

    private fun esperar(que: String, f: () -> Boolean) {
        val hasta = System.nanoTime() + 10_000_000_000L
        while (!f()) { assertTrue(que, System.nanoTime() < hasta); Thread.sleep(20) }
    }

    /** La app espera 4 s y vuelve a conectar, sin haberse detenido. */
    private fun vuelveAConectar(cuantas: Int) {
        val sigue = alRato.poll(10, TimeUnit.SECONDS)
        assertNotNull("tiene que quedar pendiente volver a conectar; el lado: ${lado.pedido}", sigue)
        assertFalse("no se detiene: ${lado.pedido}", "terminó" in lado.pedido)
        assertTrue(Registro.activo)
        assertTrue(Caza.hayCaza)
        conexiones.clear()
        sigue!!()
        esperarConexiones(cuantas)
        assertTrue(caza.andando)
        assertFalse("terminó" in lado.pedido)
    }

    /** Tus cuentas en los primeros lugares, todas en tu primer grupo; lo lleva la primera. */
    private fun cuentas(vararg nombres: String) {
        nombres.forEachIndexed { l, n -> Credenciales.guardarCuenta(alm, l, Cuenta(n.lowercase(), "clave", n)) }
        Preferencias.guardarReparto(alm, TusGrupos.Reparto().conLider(0))
    }

    @Test fun `cambiar quien lleva tu primer grupo vuelve a conectar con la nueva en su lugar`() {
        cuentas("Ana", "Bea")
        conectar(2)
        Preferencias.guardarReparto(alm, Preferencias.reparto(alm).conLider(1))
        caza.reacomodar()
        vuelveAConectar(2)
        assertEquals("Bea", Credenciales.leer(alm).personaje)
        assertEquals("Ana", Credenciales.cuenta(alm, 1).personaje)
        assertEquals(0, Preferencias.reparto(alm).lider(1, listOf(0, 1)))
    }

    @Test fun `«Detener» mientras espera para volver a conectar lo deja detenido`() {
        cuentas("Ana", "Bea")
        conectar(2)
        Preferencias.guardarReparto(alm, Preferencias.reparto(alm).conLider(1))
        caza.reacomodar()
        val sigue = alRato.poll(10, TimeUnit.SECONDS)
        assertNotNull(sigue)
        caza.detenerPorTi()
        sigue!!()
        assertFalse(caza.andando)
        assertFalse(Registro.activo)
    }

    @Test fun `los datos nuevos de quien lleva el grupo la vuelven a conectar - los mismos, no`() {
        cuentas("Ana")
        conectar(1)
        Credenciales.guardarCuenta(alm, 0, Cuenta("ana", "clave", "Ana"))
        caza.reacomodar()
        assertNull(alRato.poll(1, TimeUnit.SECONDS))
        // Con la contraseña nueva sigue con sus misiones; con otro personaje de la cuenta, no: eran del de antes.
        Registro.piloto.agregar("mision-de-ana")
        Credenciales.guardarCuenta(alm, 0, Cuenta("ana", "clave nueva", "Ana"))
        caza.reacomodar()
        vuelveAConectar(1)
        assertEquals(listOf("mision-de-ana"), Registro.piloto.cola.toList())
        Credenciales.guardarCuenta(alm, 0, Cuenta("ana", "clave nueva", "Anita"))
        caza.reacomodar()
        vuelveAConectar(1)
        assertTrue(Registro.piloto.cola.isEmpty())
    }

    @Test fun `quitar la única cuenta la desconecta`() {
        cuentas("Ana")
        conectar(1)
        Credenciales.borrarCuenta(alm, 0)
        caza.reacomodar()
        esperar("se detiene") { "terminó" in lado.pedido }
        assertFalse(Registro.activo)
        assertEquals("No queda ninguna cuenta para conectar.", Registro.motivoDeParada)
    }

    @Test fun `quitar a la que lleva el grupo con otra a mano sigue con las demás, sin tocar la que juegas`() {
        cuentas("Ana", "Bea", "Caro")
        conectar(3)
        assertTrue(Caza.soltarAcompanante(0))
        esperar("Bea queda a mano") { 0 in Caza.aMano(alm).acompanantes }
        Credenciales.borrarCuenta(alm, 0)
        Preferencias.guardarReparto(alm, Preferencias.reparto(alm).sinCuenta(0))
        caza.reacomodar()
        vuelveAConectar(1)
        assertEquals("Caro", Credenciales.leer(alm).personaje)
        assertEquals("Bea", Credenciales.cuenta(alm, 1).personaje)
        assertEquals(setOf(0), Caza.aMano(alm).acompanantes)
        assertNull("Bea la juegas tú: la app no entra con ella", conexiones.poll(1, TimeUnit.SECONDS))
    }

    @Test fun `la cuenta que pones donde quitaste una que jugabas a mano se conecta`() {
        cuentas("Ana", "Bea")
        conectar(2)
        assertTrue(Caza.soltarAcompanante(0))
        esperar("Bea queda a mano") { 0 in Caza.aMano(alm).acompanantes }
        assertEquals("Bea", Preferencias.nombreAMano(alm, 0))
        // La quitas (lo que hace «Quitar») y agregas a Caro en su lugar.
        Credenciales.borrarCuenta(alm, 1)
        Preferencias.olvidarAManoDelLugar(alm, 1)
        caza.reacomodar()
        esperar("ya no hay ninguna a mano") { Caza.aMano(alm).nadie }
        assertEquals("", Preferencias.nombreAMano(alm, 0))
        conexiones.clear()
        Credenciales.guardarCuenta(alm, 1, Cuenta("caro", "clave", "Caro"))
        caza.reacomodar()
        esperarConexiones(1)
        assertNotNull(Acompanantes.de(0))
        assertFalse("terminó" in lado.pedido)
    }

    @Test fun `quitar a la que lleva el grupo mientras la juegas a mano - las demás siguen con la app`() {
        cuentas("Ana", "Bea")
        conectar(2)
        Caza::class.java.getDeclaredField("nombrePrincipal").apply { isAccessible = true }.set(caza, "Ana")
        assertTrue(Caza.soltarPrincipal())
        esperar("Ana queda a mano") { Caza.aMano(alm).principal == "Ana" }
        assertFalse("terminó" in lado.pedido)
        Credenciales.borrarCuenta(alm, 0)
        Preferencias.guardarReparto(alm, Preferencias.reparto(alm).sinCuenta(0))
        Preferencias.olvidarAManoDelLugar(alm, 0)
        caza.reacomodar()
        vuelveAConectar(1)
        assertEquals("Bea", Credenciales.leer(alm).personaje)
        assertTrue(Caza.aMano(alm).nadie)
        assertNull(Caza.ranurasIndividuales)
    }
}
