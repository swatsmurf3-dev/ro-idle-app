package roidle.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.353: la salida de «Farmear el equipo» se vuelve a elegir al minuto si llegó alguien que no contó. Solo cuenta quien está en el mapa del líder
 * en ese momento: con la v306 recién actualizada contó solo el Monje, y el Bardo se quedaba 15 min sin su bono y sin que se buscaran sus piezas.
 */
class QuienCuentaEnLaSalidaV353Test {
    private val min = 60_000L

    @Test fun `se elige cada 15 minutos, o al minuto si llegó otro`() {
        assertTrue("la primera vez", FarmeoDeEquipo.tocaElegir(System.currentTimeMillis(), emptySet()) { emptySet() })
        assertTrue(FarmeoDeEquipo.tocaElegir(15 * min, setOf("bardo")) { setOf("bardo") })
        assertFalse("los mismos", FarmeoDeEquipo.tocaElegir(14 * min, setOf("bardo", "cazador")) { setOf("bardo", "cazador") })
        assertFalse("uno se fue a la tienda: sigue contando", FarmeoDeEquipo.tocaElegir(14 * min, setOf("bardo", "cazador")) { setOf("bardo") })
        assertTrue("llegó el que faltaba", FarmeoDeEquipo.tocaElegir(1 * min, setOf("cazador")) { setOf("bardo", "cazador") })
        assertTrue("no había contado nadie", FarmeoDeEquipo.tocaElegir(2 * min, emptySet()) { setOf("bardo") })
    }

    @Test fun `antes del minuto ni se mira quién está`() {
        var miradas = 0
        assertFalse(FarmeoDeEquipo.tocaElegir(59_000, emptySet()) { miradas++; setOf("bardo") })
        assertEquals(0, miradas)
    }
}
