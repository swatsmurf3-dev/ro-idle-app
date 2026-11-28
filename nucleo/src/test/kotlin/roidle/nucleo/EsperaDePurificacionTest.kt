package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals

/** v1.181: la purificación con Dietrich se reintenta en 1 h (antes, 24 h pasara lo que pasara). */
class EsperaDePurificacionTest {
    private fun m(id: Int, n: Int) = EnMochila(1, id, 6, n, 0, 0)

    @Test fun `cuenta solo los brutos de Oridecon y Elunium`() {
        assertEquals(16, EsperaDePurificacion.brutos(listOf(m(756, 11), m(757, 5), m(984, 1), m(985, 3))))
        assertEquals(0, EsperaDePurificacion.brutos(emptyList()))
    }

    @Test fun `un intento que no purifico espera 1 h y tres seguidos 24 h`() {
        // Nunca intentado: sin cuenta, 1 h.
        assertEquals(0, EsperaDePurificacion.seguidos(16, -1, 0))
        assertEquals(EsperaDePurificacion.CORTA, EsperaDePurificacion.espera(0))
        // Los mismos brutos (o más, de lo que cayó cazando): el intento anterior no purificó y la cuenta sigue.
        assertEquals(2, EsperaDePurificacion.seguidos(16, 16, 2))
        assertEquals(2, EsperaDePurificacion.seguidos(19, 16, 2))
        assertEquals(EsperaDePurificacion.CORTA, EsperaDePurificacion.espera(2))
        assertEquals(EsperaDePurificacion.LARGA, EsperaDePurificacion.espera(3))
        // Menos brutos: purificó; vuelve a 1 h.
        assertEquals(0, EsperaDePurificacion.seguidos(1, 16, 3))
    }
}
