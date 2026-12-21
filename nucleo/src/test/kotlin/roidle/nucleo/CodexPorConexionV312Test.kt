package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals

/**
 * v1.312: la principal pide el botín del Codex una vez por conexión, como dice [Sesion.quiereCodex]. La sesión sigue de una conexión
 * a otra, y antes lo pedía una sola vez en toda su vida: tras una reconexión (el Server Save de cada día, por ejemplo) se quedaba con
 * las probabilidades de antes, y tres pedidos sin respuesta la dejaban sin pedirlo nunca más.
 */
class CodexPorConexionV312Test {
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun volverALaWiki() = DropsDelServidor.limpiar()

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    /** Mantiene viva la conexión de mapa [ms] (un latido del servidor cada 10 s). */
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }

    private fun login() {
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Spacing", 25, 1, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera.gat", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    /** Tras una caída: espera el reintento y vuelve a entrar hasta el mapa. */
    private fun reentrar() {
        pasar(Sesion.ESPERAS[0] + 1_000)
        assertEquals(Paso.CUENTA, sesion.paso)
        login()
    }

    /** Los pedidos del botín ({acao: especies}) en la conexión [conexion] (todas si es null). */
    private fun pedidosDelBotin(conexion: Int? = null) = red.enviados.filter { conexion == null || it.first == conexion }.map { it.second }
        .filter { Lector(it).u16() == 4068 }.count { JSONObject(String(it, 4, it.size - 4)).optString("acao") == "especies" }

    private fun pagina(parte: Int, partes: Int, mob: Int) = ServidorFalso.variable(4067, JSONObject()
        .put("v", 4).put("tipo", "especies").put("versao", "x").put("parte", parte).put("partes", partes)
        .put("especies", JSONArray().put(JSONObject().put("mobId", mob).put("nome", "m$mob")
            .put("drops", JSONArray().put(JSONObject().put("itemId", 909).put("chance", 7000).put("raro", false)))))
        .toString().toByteArray())

    @Test fun `tras reconectar vuelve a pedir el botín del Codex`() {
        sesion.quiereCodex = true
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        login()
        pasar(16_000)
        assertEquals(1, pedidosDelBotin())
        llega(pagina(1, 2, 1002), pagina(2, 2, 1113))
        assertEquals(1, eventos.filterIsInstance<Evento.Codex>().size)
        vivo(120_000)
        assertEquals(1, pedidosDelBotin()) // en la misma conexión, una vez

        sesion.alCerrar(red.ultima, 1006, "")
        reentrar()
        pasar(16_000)
        // Antes no lo volvía a pedir: ya lo tenía de la conexión anterior.
        assertEquals(1, pedidosDelBotin(red.ultima))
        llega(pagina(1, 2, 1002), pagina(2, 2, 1113))
        assertEquals(2, eventos.filterIsInstance<Evento.Codex>().size)
    }

    @Test fun `tres pedidos sin respuesta no lo dejan sin pedir en la conexión siguiente`() {
        sesion.quiereCodex = true
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        login()
        // El Codex no contesta: pide a los 15 s y dos veces más, un minuto después de cada una (esas abren el Codex, piden y lo
        // cierran). Después ya no insiste en esta conexión.
        vivo(300_000)
        assertEquals(3, pedidosDelBotin())
        vivo(300_000)
        assertEquals(3, pedidosDelBotin())

        sesion.alCerrar(red.ultima, 1006, "")
        reentrar()
        pasar(16_000)
        // Antes, sin pedidos para siempre: los tres intentos valían para toda la vida de la sesión.
        assertEquals(1, pedidosDelBotin(red.ultima))
    }
}
