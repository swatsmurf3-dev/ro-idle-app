package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.176: cazando, cada 15 min mira los canales de su mapa y se cambia si otro le conviene bastante más (el grupo sigue al líder).
 * Antes solo elegía al entrar al mapa. Desde la v1.366 le conviene el de más gente (ahí el juego pone más monstruos; antes, el de
 * menos): lo de «más o menos gente» está en [CanalConMasGenteV366Test]; aquí, cuándo pregunta y quién.
 */
class CanalPeriodicoTest {
    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    /** Mantiene viva la conexión de mapa [ms] (un latido del servidor cada 10 s). */
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun viajes(): List<String> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }.map { Lector(it, 2).cadena(16) }
    private fun pedidosDeCanales(): Int = red.enviados.map { it.second }.count { Lector(it).u16() == Id.CZ_RAGIDLE_PEDIR_MONSTROS }
    private fun canales(json: String) = ServidorFalso.json(Id.ZC_RAGIDLE_MONSTROS, """{"v":3,"canaisDe":"prt_fild01","canais":$json}""")
    /** Deja pasar el tiempo (con latidos) hasta que pregunte por los canales, como mucho [maxMs]; true si preguntó. */
    private fun hastaQuePregunte(maxMs: Long): Boolean {
        val antes = pedidosDeCanales(); var t = 0L
        while (t < maxMs) { llega(ServidorFalso.pingLive()); pasar(10_000); t += 10_000; if (pedidosDeCanales() > antes) return true }
        return false
    }

    private fun login() {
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

    /** Cazando en prt_fild01, canal 1, con la conexión estable. */
    private fun cazandoEnElCanal1() {
        sesion.revisarCanales = true
        sesion.esMapaDeCaza = { it.startsWith("prt_fild") }
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj); login()
        sesion.viajarYCazar("prt_fild01@c1")
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        vivo(70_000)
    }

    @Test fun `a los 15 min mira los canales y se cambia si en otro hay bastante mas gente`() {
        cazandoEnElCanal1()
        val antes = pedidosDeCanales()
        vivo(10 * 60_000)
        assertEquals(antes, pedidosDeCanales(), "antes de los 15 min no pregunta")
        assertTrue(hastaQuePregunte(6 * 60_000), "a los 15 min pregunta")
        // En el 1 hay 2 (ella y uno más); en el 2, 9; el 3 está lleno.
        llega(canales("""[{"n":1,"jogadores":2},{"n":2,"jogadores":9},{"n":3,"jogadores":30,"lotado":true}]"""))
        assertEquals("prt_fild01@c2", viajes().last(), lineas())
        assertTrue("me cambio al 2" in lineas(), lineas())
    }

    @Test fun `con poca diferencia se queda`() {
        cazandoEnElCanal1()
        val viajesAntes = viajes().size
        assertTrue(hastaQuePregunte(16 * 60_000))
        // En el 1 hay 3 (ella y 2 más); en el 2, 3: solo 1 de diferencia.
        llega(canales("""[{"n":1,"jogadores":3},{"n":2,"jogadores":3}]"""))
        assertEquals(viajesAntes, viajes().size, lineas())
        // Lo que vio en su canal queda como con cuántos compite: los 2 que no son ella.
        assertEquals(2, eventos.filterIsInstance<Evento.Canal>().last().jugadores)
    }

    @Test fun `el que sigue al lider no revisa, salvo en su prueba de clase sola`() {
        cazandoEnElCanal1()
        sesion.configDeGrupo = ConfigDeGrupo(true, "Jefe", setOf("Jefe", "Angelito"))
        val antes = pedidosDeCanales()
        vivo(16 * 60_000)
        assertEquals(antes, pedidosDeCanales(), "va al canal del líder")
        // En su prueba de clase sola no sigue al líder: elige su canal.
        sesion.noSeguirAlLider = true
        assertTrue(hastaQuePregunte(16 * 60_000))
    }

    @Test fun `con el bot apagado por ti no se mueve`() {
        cazandoEnElCanal1()
        sesion.pausadoPorTi = true
        val antes = pedidosDeCanales()
        vivo(16 * 60_000)
        assertEquals(antes, pedidosDeCanales())
    }
}
