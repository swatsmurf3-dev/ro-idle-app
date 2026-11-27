package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** v1.167 · Ponerse lo de la mochila en el momento, en paralelo con las misiones (sin esperar la vuelta del autopiloto). */
class DeLaMochilaTest {
    private val datos = DatosDelJuego.delRecurso()
    private val tyr = datos.builds.first { it.id == "cavaleiro-tyr" }
    private val nada: (Int, Int) -> Boolean = { _, _ -> false }

    @Test
    fun `el equipo del Eden de la mochila se pone ya, de uno en uno`() {
        val m = listOf(EnMochila(1, 2301, 5, 1, 16L, 0), EnMochila(2, 15009, 5, 1, 0L, 0), EnMochila(3, 2456, 5, 1, 0L, 0))
        val p = assertNotNull(DeLaMochila.siguiente(tyr, 20, "Swordman", m, datos, 10_000, 0, false, null, "", nada))
        assertEquals(15009, p.objeto); assertEquals(2, p.indice); assertEquals(16, p.donde)
        // Lo recién intentado no se repite: sigue con la otra pieza.
        val q = assertNotNull(DeLaMochila.siguiente(tyr, 20, "Swordman", m, datos, 10_000, 0, false, null, "") { id, _ -> id == 15009 })
        assertEquals(2456, q.objeto); assertEquals(64, q.donde)
    }

    @Test
    fun `el arma que ya eligió el autopiloto se pone aunque haya cambiado de mapa`() {
        val dic = datos.objeto(1583)!!
        val m = listOf(EnMochila(7, 1583, 4, 1, 0L, 0))
        val firma = DirectorDeEquipo.firma("Sabio", 60, "Sage", null, "", m)
        val plan = DirectorDeEquipo.Plan("Sabio", "con-otro-mapa", dic, 7, null, 0, 10.0, 0, null, "rinde más", firmaSinMapa = firma)
        val p = assertNotNull(DeLaMochila.siguiente(null, 60, "Sage", m, datos, 10_000, 0, true, plan, firma, nada))
        assertEquals(1583, p.objeto); assertEquals(7, p.indice); assertEquals(2, p.donde)
        // Si cambió lo que lleva puesto (otra firma), ese plan ya no vale.
        assertNull(DeLaMochila.siguiente(null, 60, "Sage", m, datos, 10_000, 0, true, plan, "otra", nada))
        // Las piezas de la build no salen del plan (las ve la revisión de la build).
        assertNull(DeLaMochila.siguiente(null, 60, "Sage", m, datos, 10_000, 0, true, plan.copy(deLaBuild = true), firma, nada))
    }
}
