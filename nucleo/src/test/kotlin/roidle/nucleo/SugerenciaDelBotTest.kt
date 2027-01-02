package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SugerenciaDelBotTest {
    private val d = DatosDelJuego.delRecurso()

    @Test fun `las habilidades de ataque son de la build`() {
        val build = d.builds.first { it.camino.last() == "Hunter" && it.equipoCompleto.isNotEmpty() }
        val h = SugerenciaDelBot.habilidadesDeAtaque(build, 40, d)
        assertTrue(h.isNotEmpty())
        assertTrue(build.habilidades.map { it.id }.containsAll(h))
    }

    @Test fun `propone monstruos del mapa que elige`() {
        val build = d.builds.first { it.camino.last() == "Hunter" && it.equipoCompleto.isNotEmpty() }
        val mapa = MapaSegunNivel.opciones(build, 40, d).first().mapa
        val p = SugerenciaDelBot.para(build, 40, mapa, d)!!
        println(p)
        assertTrue(p.cazar.isNotEmpty())
        assertTrue(p.riesgo.orden <= Riesgo.POCIONES.orden)
        assertEquals(mapa, SugerenciaDelBot.mapaDe(p.cazar + p.evitar, 40, mapa, d))
    }
}
