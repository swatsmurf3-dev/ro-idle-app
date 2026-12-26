package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** v1.181: la purificación que no salió se reintenta en 1 h (antes, 24 h pasara lo que pasara). v1.383: la que salió no hace esperar a la siguiente. */
class EsperaDePurificacionTest {
    private val hora = 60 * 60_000L

    @Test fun `si la anterior purifico o nunca fue, purifica en el viaje que toque`() {
        assertEquals(0L, EsperaDePurificacion.espera(0))
        assertTrue(EsperaDePurificacion.puede(0, 0))
    }

    @Test fun `un intento que no purifico espera 1 h y tres seguidos 24 h`() {
        for (fallidos in 1..2) {
            assertEquals(EsperaDePurificacion.CORTA, EsperaDePurificacion.espera(fallidos))
            assertFalse(EsperaDePurificacion.puede(hora - 1, fallidos)); assertTrue(EsperaDePurificacion.puede(hora, fallidos))
        }
        assertEquals(EsperaDePurificacion.LARGA, EsperaDePurificacion.espera(3))
        assertFalse(EsperaDePurificacion.puede(23 * hora, 3)); assertTrue(EsperaDePurificacion.puede(24 * hora, 3))
    }
}
