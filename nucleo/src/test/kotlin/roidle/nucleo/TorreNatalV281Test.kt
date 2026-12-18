package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/** v1.281 (nota de parche 1.2.0, 18-dic-2026): la Torre sin Fin da 20 min por piso, 1 h 30 min por subida y cierra la entrada a las 07:30. */
class TorreNatalV281Test {
    private fun utc(hhmm: String) = Instant.parse("2026-12-18T$hhmm:00Z").toEpochMilli()

    @Test fun `la subida dura hasta 1 h 30 min y la entrada cierra a las 07 30 de Brasilia`() {
        assertEquals(5_400_000L, Torre.DURACION_MAXIMA_MS)
        assertEquals("10:30" to "12:00", Torre.SERVER_SAVE)
        assertEquals("1 h 30 min", Torre.horasYMinutos(Torre.DURACION_MAXIMA_MS))
        assertEquals("1 h", Torre.horasYMinutos(3_600_000L)); assertEquals("20 min", Torre.horasYMinutos(1_200_000L))
    }

    @Test fun `no empieza desde 1 h 30 min antes del cierre hasta que termina el Server Save`() {
        // 05:59 de Brasilia: la subida termina a las 07:29, antes del cierre.
        assertNull(Torre.motivoDeHora(utc("08:59")))
        // 06:00 de Brasilia: ya no le da el tiempo.
        assertNotNull(Torre.motivoDeHora(utc("09:00")))
        // 07:45 de Brasilia: la entrada está cerrada (antes de la 1.2.0 se podía).
        assertNotNull(Torre.motivoDeHora(utc("10:45")))
        assertNull(Torre.motivoDeHora(utc("12:00")))
    }
}
