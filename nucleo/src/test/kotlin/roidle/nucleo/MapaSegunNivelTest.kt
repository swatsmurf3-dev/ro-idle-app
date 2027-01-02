package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapaSegunNivelTest {
    private val d = DatosDelJuego.delRecurso()
    private fun o(mapa: String, exp: Double) = MapaSegunNivel.Opcion(mapa, mapa, exp)

    @Test fun `hay mapas para un cazador de nivel 40`() {
        val build = d.builds.first { it.camino.last() == "Hunter" && it.equipoCompleto.isNotEmpty() }
        val r = MapaSegunNivel.opciones(build, 40, d)
        println(r.take(3))
        assertTrue(r.isNotEmpty())
    }

    @Test fun `con el equipo real cambia lo que calcula`() {
        val build = d.builds.first { it.camino.last() == "Hunter" && it.equipoCompleto.isNotEmpty() }
        val ideal = BuildsQueVanJuntas.armar(build, 40, d)
        val flojo = BuildsQueVanJuntas.Real(ideal.clase, 30, Atributos(1, 1, 1, 1, 1, 1), ideal.niveles, ideal.equipo.take(1))
        val x = BuildsQueVanJuntas.armarReal(build, 40, d, flojo)
        assertEquals(1, x.equipo.size)
        assertTrue(x.yo.hpMax <= ideal.yo.hpMax)
        val mejor = MapaSegunNivel.opciones(build, 40, d, flojo).firstOrNull()?.expHora ?: 0.0
        assertTrue(mejor < MapaSegunNivel.opciones(build, 40, d).first().expHora)
    }

    @Test fun `no cambia de mapa por poca mejora`() {
        assertNull(MapaSegunNivel.elegir(listOf(o("a", 105.0), o("b", 100.0)), "b"))
        assertEquals("a", MapaSegunNivel.elegir(listOf(o("a", 120.0), o("b", 100.0)), "b")?.mapa)
        assertEquals("a", MapaSegunNivel.elegir(listOf(o("a", 120.0)), "otro")?.mapa)
    }
}
