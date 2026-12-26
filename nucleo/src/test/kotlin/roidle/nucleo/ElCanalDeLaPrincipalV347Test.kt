package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.347: la principal que lleva su grupo también revisa su canal cada 15 min (v1.176: «la principal (o el líder)» elige el canal y
 * el grupo la sigue). Desde la v1.292 la caza le pasa el grupo con el líder vacío, que en la sesión quiere decir «yo»
 * ([Sesion.configEfectiva]); la revisión del canal lo leía tal cual y la tomaba por alguien que sigue a otro líder: con el grupo armado
 * no se cambiaba nunca, aunque su canal se llenara. Desde la v1.366 se va al canal con más gente (ahí el juego pone más monstruos), no
 * al más vacío: el caso es al revés, pero lo que se prueba es lo mismo (la principal con su grupo revisa su canal y el grupo la sigue).
 */
class ElCanalDeLaPrincipalV347Test {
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
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun viajes(): List<String> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }.map { Lector(it, 2).cadena(16) }
    private fun pedidosDeCanales(): Int = red.enviados.map { it.second }.count { Lector(it).u16() == Id.CZ_RAGIDLE_PEDIR_MONSTROS }
    private fun canales(json: String) = ServidorFalso.json(Id.ZC_RAGIDLE_MONSTROS, """{"v":3,"canaisDe":"prt_fild01","canais":$json}""")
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

    /** Cazando en prt_fild01, canal 1, con [grupo] y la conexión estable. */
    private fun cazandoEnElCanal1(grupo: ConfigDeGrupo) {
        sesion.revisarCanales = true
        sesion.esMapaDeCaza = { it.startsWith("prt_fild") }
        sesion.configDeGrupo = grupo
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj); login()
        sesion.viajarYCazar("prt_fild01@c1")
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        vivo(70_000)
    }

    @Test fun `la principal con su grupo armado revisa su canal y el grupo viene con ella`() {
        // Como se lo pasa la caza a la principal (Preferencias.grupo): el grupo armado, con el líder vacío (= ella).
        cazandoEnElCanal1(ConfigDeGrupo(true, "", setOf("Angelito", "Compa")))
        assertTrue(hastaQuePregunte(16 * 60_000), "a los 15 min pregunta por los canales de su mapa\n" + lineas())
        // Ella sola en el 1 y 9 en el 2 (v1.366: el de más gente).
        llega(canales("""[{"n":1,"jogadores":1},{"n":2,"jogadores":9}]"""))
        assertEquals("prt_fild01@c2", viajes().last(), lineas())
        assertTrue("me cambio al 2, el de más gente: donde hay más jugadores el juego pone más monstruos (el grupo viene conmigo)." in lineas(), lineas())
    }

    @Test fun `la que sigue a otro lider sigue sin revisar su canal`() {
        cazandoEnElCanal1(ConfigDeGrupo(true, "Jefe", setOf("Jefe", "Angelito")))
        val antes = pedidosDeCanales()
        vivo(16 * 60_000)
        assertEquals(antes, pedidosDeCanales(), "va al canal del líder")
    }
}
