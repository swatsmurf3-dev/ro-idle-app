package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.312, como el cliente del juego: el lugar vencido en la fila de entrada (el lugar 0) vuelve a entrar, y el límite de 4 cuentas por
 * persona (código 106) se dice y no se reintenta. Y el diagnóstico cuenta solo los guardados de la config de la última hora.
 */
class ReconexionV312Test {
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    /** Mantiene viva la conexión de mapa [ms] (un latido del servidor cada 10 s). */
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun ultimaOrden(): JSONObject? = red.enviados.map { it.second }.lastOrNull { Lector(it).u16() == Id.CZ_RAGIDLE_BOT_ACAO }
        ?.let { JSONObject(Lector(it, 4).resto()) }
    private fun respuesta(id: Int, revision: Int) = ServidorFalso.json(Id.ZC_RAGIDLE_BOT,
        """{"v":1,"tipo":"resposta","requestId":$id,"ok":true,"erro":null,"problemas":[],"revisao":$revision,"ligado":false,"config":{"v":1,"cacar":true}}""")

    private fun entrar() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 0, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    @Test fun `si vence el lugar en la fila de entrada vuelve a entrar`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        val fila = red.ultima
        llega(ServidorFalso.fila(37, 120, 300))
        assertEquals(Paso.FILA, sesion.paso)
        // El juego manda el lugar 0 cuando el lugar venció (su cliente cierra y dice «Tu lugar en la fila venció. Entra de nuevo…»).
        llega(ServidorFalso.fila(0, 120, 0))
        // Antes se quedaba en la fila, «lugar 0 de 120», con la conexión abierta y sin vigía que la sacara.
        assertEquals(Paso.ESPERANDO, sesion.paso)
        assertTrue("Tu lugar en la fila de entrada venció; vuelvo a entrar para volver a la fila." in lineas(), lineas())
        assertTrue(fila in red.cerradas)
        pasar(Sesion.ESPERAS[0] + 1_000)
        assertEquals(Paso.CUENTA, sesion.paso)
        assertTrue(red.ultima != fila)
        sesion.alAbrir(red.ultima)
        assertEquals(listOf(Id.CA_LOGIN), red.idsEnviados())
    }

    @Test fun `el límite de 4 cuentas por persona se dice como en el juego y no se reintenta`() {
        entrar()
        llega(ServidorFalso.expulsion(106))
        assertEquals(Paso.DETENIDO, sesion.paso)
        // Antes: «motivo sin descripción (código 106)».
        assertEquals("El servidor cerró la sesión: se alcanzó el límite de 4 cuentas por persona, en la misma red o el mismo dispositivo " +
            "y contando las que duermen (código 106).", eventos.filterIsInstance<Evento.Detenida>().single().motivo)
        val abiertas = red.abiertas.size
        pasar(180_000)
        // Como el cliente: no vuelve a intentar (entraría otra vez sobre el límite).
        assertEquals(Paso.DETENIDO, sesion.paso)
        assertEquals(abiertas, red.abiertas.size)
    }

    @Test fun `el diagnóstico cuenta solo los guardados de la config de la última hora`() {
        entrar()
        llega(respuesta(1, 4))
        fun guardar(campo: String) {
            sesion.guardarConfig(JSONObject().put("v", 1).put("cacar", true).put(campo, true))
            val o = ultimaOrden()!!
            assertEquals("aplicar", o.getString("verbo"))
            llega(respuesta(o.getInt("requestId"), o.getInt("baseRevision") + 1))
        }
        assertEquals("sin guardados en la última hora", sesion.resumenGuardadosDeConfig)
        guardar("a")
        assertEquals("1 guardado en la última hora", sesion.resumenGuardadosDeConfig)
        vivo(30 * 60_000L)
        guardar("b")
        assertTrue(sesion.resumenGuardadosDeConfig.startsWith("2 guardados en la última hora"), sesion.resumenGuardadosDeConfig)
        vivo(31 * 60_000L)
        // El primero ya tiene más de una hora.
        assertTrue(sesion.resumenGuardadosDeConfig.startsWith("1 guardado en la última hora"), sesion.resumenGuardadosDeConfig)
        vivo(30 * 60_000L)
        // Antes seguía diciendo «2 guardados en la última hora»: la cola se recortaba solo al guardar otra.
        assertEquals("sin guardados en la última hora", sesion.resumenGuardadosDeConfig)
    }
}
