package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.359: a quién ignora el bot buscando a un solo monstruo ([Ignorados.juzgar]), con la flecha que llevaría peleando también con los agresivos del
 * mapa. Desde la v1.357 miraba solo la mejor contra el que busca: con la Flecha de Fuego, por el Draco, GrinSluner no puede con los Aqua Elemental, los
 * ignoraba, y la misión del pase se quedaba sin un mapa seguro.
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

    @Test fun `buscando al Draco pelea también con los que le pegan, y tiene su mapa seguro`() {
        val draco = 2013
        // Con la mejor contra el Draco no puede con los Aqua Elemental: así salía ignorado, y el mapa, «arriesgado».
        val conLaDelDraco = grin.en("nyd_dun01", d, d.mapas.getValue("nyd_dun01").spawn.map { it.first }.toSet() - draco)
        val aqua = d.monstruo(2016, "nyd_dun01")!!
        assertTrue(!Ignorados.vence(conLaDelDraco, aqua, d.combate!!, d) && Ignorados.vence(grin, aqua, d.combate!!, d))

        val j = buscando(draco, "nyd_dun01")
        assertEquals(listOf("Aqua Elemental", "Dark Pinguicula"), nombres(j.defender))
        assertEquals(emptyList(), j.peligrosos)
        assertEquals(emptyList(), j.ignorar)
        Ignorados.olvidar()
        val mapa = PilotoDelPase.mapaPara(draco, 94, d, null, { m, l -> Ignorados.proteger(l, m, listOf(grin), d).ignorar.toSet() }) { m, ignorar ->
            MotorDeCaza.rendimiento(m, grin.en(m, d, ignorar).yo, d, null, ignorar, pocion, 1.0, null, doble, 581)?.let { it.abatesHora to it.riesgo }
        }
        assertEquals("nyd_dun01", assertNotNull(mapa).mapa)
    }

    @Test fun `si la flecha contra todos no hiere al que busca, sigue con la mejor contra él`() {
        // Contra los Uzhas llevaría la de viento, que al Geographer (de tierra) no le hace nada: la misión no avanzaría.
        val j = buscando(1368, "yuno_fild08")
        assertEquals(listOf("Uzhas"), nombres(j.peligrosos))
        assertTrue(j.peligrosos.single().id in j.ignorar)
    }

    @Test fun `si con la flecha contra todos también queda alguno peligroso, sigue con la mejor contra el que busca`() {
        // Por el Apocalypse, con la sagrada deja al False Angel; con la sombría dejaría al Mini Demon, y el mapa pasaría de arriesgado a mortal.
        val j = buscando(1365, "gefenia01")
        assertEquals(listOf("False Angel"), nombres(j.peligrosos))
        assertEquals(listOf("Flame Skull", "Mini Demon"), nombres(j.defender))
    }
}
