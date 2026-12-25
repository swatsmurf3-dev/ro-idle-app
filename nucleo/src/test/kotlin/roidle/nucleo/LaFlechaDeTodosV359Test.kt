package roidle.nucleo

import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.359: buscando a un solo monstruo, la munición depende de a quiénes se pelea. Desde la v1.357 la app miraba solo la mejor contra el que busca: con
 * la Flecha de Fuego, por el Draco, GrinSluner no puede con los Aqua Elemental, los ignoraba, y la misión del pase se quedaba sin un mapa seguro.
 * Ahora también mira la que llevaría peleando con todos ([Ignorados.Juicio.peleando]) y se queda con la que más mata sin riesgo.
 */
class LaFlechaDeTodosV359Test {
    private val d = DatosDelJuego.delRecurso()
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private val doble = listOfNotNull(d.habilidad(46, 10, ""))
    private var n = 0
    private fun p(id: Int, donde: Int, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde.toLong(), refino)

    /** GrinSluner solo, con su arco del Edén III y la Flecha sagrada. */
    private val puesto = listOf(p(18106, 34), p(15031, 16), p(2517, 4), p(2418, 64, 4), p(5124, 256), p(2262, 1), p(2610, 8), p(2613, 128), p(1772, 0x8000, 0, 5000))
    private val grin = CazaEnGrupo.Miembro("GrinSluner",
        Luchador.armar(94, Atributos(1, 73, 30, 14, 93, 36), 7102, emptyMap(), puesto, d, "Hunter", sumarEquipo = true, nivelClase = 50),
        habilidades = doble, spMax = 581, pocion = pocion, mochila = puesto, zeny = 5_000_000L)

    /** Lo que decide buscando solo a [mob] en [mapa]. */
    private fun buscando(mob: Int, mapa: String) = Ignorados.juzgar(d.mapas.getValue(mapa).spawn.map { it.first }.toSet() - mob, mapa, listOf(grin), d)
    private fun nombres(l: List<MonstruoInfo>) = l.map { it.nombre }.sorted()
    private fun rinde(mapa: String, ignorar: Set<Int>) =
        MotorDeCaza.rendimiento(mapa, grin.en(mapa, d, ignorar).yo, d, null, ignorar, pocion, 1.0, null, doble, 581)?.let { it.abatesHora to it.riesgo }
    private fun mapaPara(mob: Int) = assertNotNull(PilotoDelPase.mapaPara(mob, 94, d, null, { m, l -> Ignorados.proteger(l, m, listOf(grin), d) }, ::rinde))

    @Before @After fun sinLoJuzgado() = Ignorados.olvidar()

    @Test fun `buscando al Draco pelea también con los que le pegan, y tiene su mapa seguro`() {
        // Con la mejor contra el Draco no puede con los Aqua Elemental: ignorados se le juntan, y el mapa es arriesgado.
        val j = buscando(2013, "nyd_dun01")
        assertEquals(listOf("Aqua Elemental"), nombres(j.peligrosos))
        assertEquals(Riesgo.ARRIESGADO, rinde("nyd_dun01", j.ignorar.toSet())?.second)
        // Con la que llevaría peleando con todos, los vence.
        val conTodos = assertNotNull(j.peleando)
        assertEquals(listOf("Aqua Elemental", "Dark Pinguicula"), nombres(conTodos.defender))
        assertEquals(emptyList(), conTodos.peligrosos)

        val m = mapaPara(2013)
        assertEquals("nyd_dun01", m.mapa)
        assertEquals(emptyList(), m.ignorar)
        assertEquals(Riesgo.POCIONES, m.riesgo)
        // Lo que va al registro es lo que hace ahí.
        assertEquals(conTodos.firma, m.juicio?.firma)
    }

    @Test fun `si las dos valen, la que más mata del que busca`() {
        // Por el Driller, con la mejor contra él mata el doble aunque los Minorous le peguen: las pociones alcanzan.
        val j = buscando(1380, "moc_pryd05")
        val conTodos = assertNotNull(j.peleando)
        val m = mapaPara(1380)
        assertEquals("moc_pryd05", m.mapa)
        assertEquals(j.ignorar.sorted(), m.ignorar)
        assertEquals(listOf("Minorous"), nombres(m.juicio!!.peligrosos))
        val (porHora, riesgo) = rinde("moc_pryd05", conTodos.ignorar.toSet())!!
        assertTrue(riesgo.orden <= Riesgo.POCIONES.orden)
        assertTrue(m.abatesHora > 1.5 * porHora * PilotoDelPase.parteDe(1380, "moc_pryd05", conTodos.ignorar.toSet(), d))
    }

    @Test fun `si la flecha contra todos no hiere al que busca, solo la mejor contra él`() {
        // Contra los Uzhas llevaría la de viento, que al Geographer (de tierra) no le hace nada: la misión no avanzaría.
        val j = buscando(1368, "yuno_fild08")
        assertEquals(listOf("Uzhas"), nombres(j.peligrosos))
        assertNull(j.peleando)
    }

    @Test fun `si con la flecha contra todos también queda alguno peligroso, solo la mejor contra el que busca`() {
        // Por el Apocalypse, con la sagrada deja al False Angel; con la sombría dejaría al Mini Demon, y el mapa pasaría de arriesgado a mortal.
        val j = buscando(1365, "gefenia01")
        assertEquals(listOf("False Angel"), nombres(j.peligrosos))
        assertEquals(listOf("Flame Skull", "Mini Demon"), nombres(j.defender))
        assertNull(j.peleando)
    }
}
