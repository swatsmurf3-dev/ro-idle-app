package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.347: con el arma final puesta y llena, una copia de repuesto de la misma arma en la mochila ya no deja «calculando» la carta del
 * arma (v1.342). [CartasDeArma.tiene] contaba cualquier copia con un encaje libre: la caza no calculaba nada (el arma puesta no tiene en
 * qué encajar) y la sesión, que esperaba el cálculo, guardaba del álbum todas las cartas de arma mientras la copia siguiera en la mochila.
 */
class LaCopiaDelArmaV347Test {
    /** Las piezas de la guía, sin lo medido (v1.350): su arma final es la Alabarda. */
    private val d = GuiaSinMedir.datos
    private val lanza = d.builds.first { it.id == "cavaleiro-lanca" }
    private val ALABARDA = 1463
    private val TRABAJADOR = 4092
    /** Carta Drops: de arma, la sueltan monstruos comunes, y la build de lanza no la pide (pide Esqueleto trabajador, Minorous y Raydric). */
    private val DROPS = 4004
    private val PORING = 4001

    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun registradas(): Set<Int> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_ALBUM }.map { org.json.JSONObject(Lector(it, 4).resto()) }
        .filter { it.getString("acao") == "registrarVarias" }.flatMap { r -> r.getJSONArray("itemIds").let { a -> (0 until a.length()).map { a.getInt(it) } } }.toSet()

    /** La lista del equipo como la manda el servidor (ZC_SPLIT_ITEMLIST_EQUIP2), con sus cartas: dónde va y dónde está puesta (0, guardada). */
    private fun equipo(vararg piezas: Pieza): ByteArray {
        val e = Escritor(1 + 68 * piezas.size).u8(0)
        for (p in piezas) {
            e.u16(p.indice).u32(p.item.toLong()).u8(5).u32(p.donde).u32(p.puesta)
            repeat(4) { i -> e.u32(p.cartas.getOrElse(i) { 0 }.toLong()) }
            e.u32(0).u16(0).u16(0).u8(0).crudo(ByteArray(25)).u8(p.refino).u8(0).u8(1)
        }
        return ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_EQUIP2, e.bytes())
    }
    private data class Pieza(val indice: Int, val item: Int, val donde: Long, val puesta: Long, val refino: Int, val cartas: List<Int> = emptyList())

    @Test fun `tiene cuenta la puesta, y una copia de repuesto solo si no hay ninguna puesta`() {
        val llena = EnMochila(1, ALABARDA, 5, 1, 0x22L, 4, listOf(TRABAJADOR))
        val repuesto = EnMochila(2, ALABARDA, 5, 1, 0L, 0)
        assertNull(CartasDeArma.arma(lanza, 60, listOf(llena, repuesto), d), "en la puesta no hay en qué encajar")
        assertFalse(CartasDeArma.tiene(lanza, 60, listOf(llena, repuesto), d), "ni nada que esperar por la copia de la mochila")
        // Puesta con su encaje libre: sí.
        assertTrue(CartasDeArma.tiene(lanza, 60, listOf(EnMochila(1, ALABARDA, 5, 1, 0x22L, 4), repuesto), d))
        // Guardada por ahora (se la quitó para encajar, o lleva otra arma para un mapa): sí.
        assertTrue(CartasDeArma.tiene(lanza, 60, listOf(EnMochila(1, ALABARDA, 5, 1, 0L, 4)), d))
    }

    @Test fun `con el arma puesta llena y otra en la mochila, las cartas de arma van al album`() {
        sesion.armaConMotor = { true }
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Lanza", 60, 7, "gef_fild10")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "gef_fild10", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        sesion.datosDelJuego = d
        sesion.encajarCartas = { true }
        sesion.seguirBuild(lanza)
        llega(ServidorFalso.entradaAceptada3())
        llega(ServidorFalso.estado(0, Atributos(70, 30, 40, 5, 35, 5)), ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":true}"""))
        // La Alabarda [1] puesta, con la del Esqueleto trabajador (llena), y otra Alabarda sin cartas en la mochila.
        llega(equipo(Pieza(2, ALABARDA, 0x22L, 0x22L, 4, listOf(TRABAJADOR)), Pieza(3, ALABARDA, 0x22L, 0L, 0)),
            EquipoTest.normal(10, DROPS, 1), EquipoTest.normal(11, PORING, 1))
        fun carta(id: Int) = """{"id":$id,"nome":"Carta $id","raridade":"comum","bonus":{"tipo":"atk","valor":1}}"""
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"oi","catalogo":"c7","registradas":[]}"""),
            ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"catalogo","versao":"c7","de":1,"parte":1,"cartas":[${listOf(DROPS, PORING).joinToString(",") { carta(it) }}]}"""),
            ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"estado","catalogo":"c7","total":414,"registradas":{},"naMochila":{},"bonus":[],"marcos":[]}"""))
        assertTrue(DROPS in d.cartasDeArma)
        assertFalse(DROPS in Encaje.reservadas(lanza, 60, sesion.mochila.todo()), "la build no la pide")
        vivo(60_000)
        assertTrue(PORING in registradas(), registradas().toString())
        assertTrue(DROPS in registradas(), "antes esperaba un cálculo que no iba a llegar: ${registradas()}")
    }
}
