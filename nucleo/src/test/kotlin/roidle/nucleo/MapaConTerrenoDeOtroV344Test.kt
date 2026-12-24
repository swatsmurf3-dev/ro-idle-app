package roidle.nucleo

import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.344 (Angel, con el informe de la 1.300: «el personaje se queda viajando»): el pase mandaba a GrinSluner y MordeSlime a Carretera Nogg (2,
 * Profundidades), mag_dun02_p, un mapa aparte armado con el terreno de Carretera Nogg (2), mag_dun02. Al entrar, el servidor dice
 * «mag_dun02.gat» (el terreno que hay que cargar) y la app esperaba «mag_dun02_p»: 60 s «viajando» con el bot apagado, otra vez a viajar, y de la
 * tienda volvían a mag_dun02.
 */
class MapaConTerrenoDeOtroV344Test {
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun enviados(id: Int) = red.enviados.map { it.second }.filter { Lector(it).u16() == id }
    private fun viajes(): List<String> = enviados(Id.CZ_RAGIDLE_VIAJAR).map { Lector(it, 2).cadena(16) }
    private fun catalogosPedidos() = enviados(Lector(Armar.czPedirCatalogo()).u16()).size
    /** Dónde cree la app que está (lo que ven el piloto, el pase y el grupo). */
    private fun aqui() = eventos.filterIsInstance<Evento.MapaActual>().last().mapa
    private fun llegadas(mapa: String) = eventos.filterIsInstance<Evento.Linea>().count { it.texto.startsWith("Llegué a $mapa.") }
    private fun catalogo(actual: String) = ServidorFalso.json(Id.ZC_RAGIDLE_CATALOGO, """{"parte":1,"partes":1,"fixo":"x","mapaAtual":"$actual","mapas":[
        {"mapa":"mag_dun01"},{"mapa":"mag_dun02"},{"mapa":"mag_dun02_p"},{"mapa":"gl_chyard"},{"mapa":"gl_chyard_"},{"mapa":"yuno_fild06"}]}""")
    private fun grupo(yo: String, lider: String) = ServidorFalso.json(GrupoPaquetes.ZC_RAGIDLE_GRUPO, """{"eu":{"souLider":false},"grupo":{"exp":1,
        "itens":1,"chamaAoViajar":true,"membros":[{"nome":"GrinSluner","mapa":"$lider","online":true,"vivo":true,"ehLider":true,"accountId":7,"nivel":91},
        {"nome":"MordeSlime","mapa":"$yo","online":true,"vivo":true,"souEu":true,"accountId":8,"nivel":90}]}}""")

    /** Entra al juego en [mapa] y queda cazando, con el catálogo que manda el servidor al entrar. */
    private fun entra(mapa: String = "mag_dun01", real: String = mapa) {
        sesion.esMapaDeCaza = { it.substringBefore('@') !in setOf("prontera", "yuno") }
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        elige(mapa)
        llega(catalogo(real))
    }

    private fun elige(mapa: String) {
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "MordeSlime", 90, 8, mapa)), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "$mapa.gat", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    /** El servidor la pasa a otro servidor de mapa y dice [terreno]. */
    private fun cambiaDeServidor(terreno: String) {
        llega(ServidorFalso.cambioDeServidor("$terreno.gat", "127.0.0.1", 5122))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
    }

    /** En Profundidades, confirmado por el catálogo. */
    private fun enProfundidades() {
        entra()
        sesion.viajarYCazar("mag_dun02_p@c2")
        llega(ServidorFalso.cambioDeMapa("mag_dun02.gat"))
        llega(catalogo("mag_dun02_p@c2"))
        assertEquals("mag_dun02_p", aqui(), lineas())
    }

    @Test
    fun `el viaje a Profundidades llega aunque el servidor diga el terreno`() {
        entra()
        sesion.viajarYCazar("mag_dun02_p", JSONObject("""{"monstros":{"ignorar":[1]}}"""))
        pasar(6_000) // «El servidor no dijo cuánta gente hay por canal»: viaja sin elegir, como en el informe
        assertEquals(listOf("mag_dun02_p"), viajes())
        cambiaDeServidor("mag_dun02")
        assertTrue("Llegué a mag_dun02_p. Guardo la config y luego enciendo el bot." in lineas(), lineas())
        assertTrue("Cambio de mapa a otro servidor: mag_dun02.gat (es mag_dun02_p, que usa ese terreno)." in lineas(), lineas())
        assertEquals("mag_dun02_p", aqui())
        assertFalse(sesion.viajando)
        llega(catalogo("mag_dun02_p"))
        // Antes: a los 60 s «No llegué a mag_dun02_p» y otra vez a viajar.
        vivo(120_000)
        assertFalse("No llegué" in lineas(), lineas())
        assertEquals("mag_dun02_p", aqui())
        assertEquals(listOf("mag_dun02_p"), viajes())
        // De la tienda (o de donde sea) vuelve ahí, no a mag_dun02.
        assertEquals("mag_dun02_p", Lugar.base(sesion.mapaParaVolver))
    }

    @Test
    fun `sin cambiar de servidor tambien y lo confirma con el catalogo`() {
        entra()
        val antes = catalogosPedidos()
        sesion.viajarYCazar("mag_dun02_p@c2")
        llega(ServidorFalso.cambioDeMapa("mag_dun02.gat"))
        assertEquals("mag_dun02_p", aqui(), lineas())
        assertEquals("mag_dun02_p@c2", sesion.mapaConCanal)
        // El nombre no alcanza para saberlo: le pide el catálogo, que trae el de verdad.
        assertEquals(antes + 1, catalogosPedidos())
        llega(catalogo("mag_dun02_p@c2"))
        assertEquals(1, llegadas("mag_dun02_p"), lineas())
        assertFalse("El juego dice" in lineas(), lineas())
        // Los teletransportes adentro del mapa no lo sacan de ahí ni piden nada más.
        repeat(5) { llega(ServidorFalso.cambioDeMapa("mag_dun02.gat", 40 + it, 60)); assertEquals("mag_dun02_p", aqui()) }
        assertEquals(antes + 1, catalogosPedidos())
        assertEquals("mag_dun02_p@c2", sesion.mapaConCanal)
    }

    @Test
    fun `el que sigue al lider se queda con el`() {
        entra()
        sesion.configDeGrupo = ConfigDeGrupo(true, "GrinSluner", setOf("GrinSluner", "MordeSlime"))
        llega(grupo(yo = "mag_dun01@c1", lider = "mag_dun02_p@c2"))
        vivo(30_000)
        val idas = enviados(Lector(GrupoPaquetes.irAlLider()).u16()).size
        assertTrue(idas >= 1, lineas())
        cambiaDeServidor("mag_dun02")
        llega(catalogo("mag_dun02_p@c2"), grupo(yo = "mag_dun02_p@c2", lider = "mag_dun02_p@c2"))
        assertEquals("mag_dun02_p", aqui(), lineas())
        assertEquals("mag_dun02_p@c2", sesion.mapaConCanal)
        // Antes: «No llegué a mag_dun02_p en 60 s» y otra vez con el líder.
        repeat(18) { vivo(10_000); llega(grupo(yo = "mag_dun02_p@c2", lider = "mag_dun02_p@c2")) }
        assertFalse("No llegué" in lineas(), lineas())
        assertEquals(idas, enviados(Lector(GrupoPaquetes.irAlLider()).u16()).size, lineas())
        assertEquals(emptyList(), viajes())
        assertFalse(sesion.viajando)
    }

    @Test
    fun `al reconectar sigue en Profundidades`() {
        enProfundidades()
        sesion.alCerrar(red.ultima, 1006, "se cortó")
        var t = 0
        while (sesion.paso != Paso.CUENTA && t++ < 120) pasar(1_000)
        assertEquals(Paso.CUENTA, sesion.paso, lineas())
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        elige("mag_dun02")
        assertEquals("mag_dun02_p", aqui(), lineas())
        assertEquals("mag_dun02_p", Lugar.base(sesion.mapaParaVolver))
    }

    @Test
    fun `al abrir la app en Profundidades lo dice el catalogo`() {
        entra(mapa = "mag_dun02", real = "mag_dun02_p@c2")
        assertEquals("mag_dun02_p", aqui(), lineas())
        assertTrue("El juego dice que estoy en mag_dun02_p, no en mag_dun02." in lineas(), lineas())
        // Ya está ahí: el pase no la hace viajar.
        sesion.viajarYCazar("mag_dun02_p")
        assertEquals(emptyList(), viajes())
        assertTrue("Ya estoy en mag_dun02_p" in lineas(), lineas())
    }

    @Test
    fun `de Profundidades al normal y al reves`() {
        enProfundidades()
        sesion.viajarYCazar("mag_dun02@c1")
        assertEquals("mag_dun02@c1", viajes().last())
        llega(ServidorFalso.cambioDeMapa("mag_dun02.gat"))
        assertEquals("mag_dun02", aqui(), lineas())
        assertEquals(1, llegadas("mag_dun02"), lineas())
        llega(catalogo("mag_dun02"))
        assertEquals("mag_dun02", aqui(), lineas())
        // Esperando cuánta gente hay por canal, un teletransporte adentro del normal no es la llegada a Profundidades.
        sesion.viajarYCazar("mag_dun02_p")
        llega(ServidorFalso.cambioDeMapa("mag_dun02.gat", 80, 90))
        assertEquals("mag_dun02", aqui(), lineas())
        assertTrue(sesion.viajando)
        pasar(6_000)
        llega(ServidorFalso.cambioDeMapa("mag_dun02.gat", 20, 30))
        assertEquals("mag_dun02_p", aqui(), lineas())
        assertFalse(sesion.viajando)
    }

    @Test
    fun `si el juego la dejo en el otro mapa cuenta como viaje que no llego`() {
        entra()
        repeat(3) { i ->
            sesion.viajarYCazar("mag_dun02_p@c2")
            llega(ServidorFalso.cambioDeMapa("mag_dun02.gat"))
            llega(catalogo("mag_dun02@c2"))
            assertEquals("mag_dun02", aqui(), lineas())
            assertEquals(if (i == 2) setOf("mag_dun02_p") else emptySet(), sesion.mapasSinViaje(), lineas())
        }
        assertTrue("El juego dice que estoy en mag_dun02, no en mag_dun02_p." in lineas(), lineas())
        assertTrue("El viaje a mag_dun02_p no llegó 3 veces seguidas" in lineas(), lineas())
        // Un catálogo que venía de antes (el del viaje anterior) se corrige con el siguiente y no deja cuenta.
        vivo(31 * 60_000L)
        sesion.viajarYCazar("mag_dun02_p@c2")
        llega(ServidorFalso.cambioDeMapa("mag_dun02.gat"))
        llega(catalogo("mag_dun02@c2"))
        llega(catalogo("mag_dun02_p@c2"))
        assertEquals("mag_dun02_p", aqui(), lineas())
        assertEquals(emptySet(), sesion.mapasSinViaje())
    }

    @Test
    fun `una ciudad o la Guarida de los Jefes III no son el mapa que pidio`() {
        entra()
        // La dejó en la ciudad: «yuno_fild06» no es «yuno» con otro nombre.
        sesion.viajarYCazar("yuno_fild06@c1")
        llega(ServidorFalso.cambioDeMapa("yuno.gat"))
        assertEquals("yuno", aqui()); assertTrue(sesion.viajando)
        // «gl_chyard_» tiene su propio terreno.
        sesion.viajarYCazar("gl_chyard_@c1")
        llega(ServidorFalso.cambioDeMapa("gl_chyard.gat"))
        assertEquals("gl_chyard", aqui()); assertTrue(sesion.viajando)
        llega(ServidorFalso.cambioDeMapa("gl_chyard_.gat"))
        assertEquals("gl_chyard_", aqui()); assertFalse(sesion.viajando)
        // Y el catálogo no cambia el nombre de una ciudad, una plaza o la Torre.
        llega(ServidorFalso.cambioDeMapa("prontera.gat"), catalogo("mag_dun02_p"))
        assertEquals("prontera", aqui(), lineas())
    }

    @Test
    fun `se camina con las casillas del terreno`() {
        enProfundidades()
        val pedidas = ArrayList<String>()
        sesion.fuenteDeCasillas = object : FuenteDeCasillas {
            override fun casillas(mapa: String): MapaDeCasillas? { pedidas += mapa; return null }
            override fun fallo(mapa: String) = false
        }
        sesion.botApagadoParaLaPrueba()
        assertEquals("esperando mapa transitable", sesion.cazarManualPase("mag_dun02_p@c2", 1061))
        assertEquals(listOf("mag_dun02"), pedidas)
    }

    /** El bot tiene que estar apagado para el combate a mano del pase. */
    private fun Sesion.botApagadoParaLaPrueba() {
        alRecibir(red.ultima, ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"tipo":"status","ligado":false,"statusRevision":1}"""))
    }
}
