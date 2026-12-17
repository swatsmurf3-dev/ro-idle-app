package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.264: los datos del motor del contenido 276 (la 1.1.18 del juego, 16-dic-2026). Los MVP de los mapas de caza tienen 1 millón de vida como
 * mínimo y los que ya pasaban de eso, un 20 % más; el Heirozoist, nuevo, vive en el Campo de Niflheim 1; el Pescado podrido (624) y la Lupa
 * (611) caen de 4 monstruos más.
 */
class Motor276V264Test {
    private val datos = DatosDelJuego.delRecurso()
    private fun mob(id: Int) = datos.monstruos.getValue(id)

    @Test fun `los MVP tienen 1 millon de vida como minimo`() {
        assertEquals(1_000_000, mob(1038).hp)   // Osiris: antes 623.100
        assertEquals(1_000_000, mob(1150).hp)   // Moonlight Flower: antes 180.000
        assertEquals(1_000_000, mob(1373).hp)   // Lord of the Dead: antes 905.074
        // Los que ya pasaban del millón, un 20 % más.
        assertEquals(1_202_400, mob(1039).hp)   // Baphomet: antes 1.002.000
        assertEquals(13_860_000, mob(1832).hp)  // Ifrit: antes 11.550.000
    }

    @Test fun `el Heirozoist vive en el Campo de Niflheim 1`() {
        assertEquals("Heirozoist", mob(1510).nombre)
        assertEquals(51, mob(1510).nivel)
        val nif = datos.mapas.getValue("nif_fild01")
        assertTrue(nif.spawn.contains(1510 to 10), "${nif.spawn}")
    }

    @Test fun `el Pescado podrido y la Lupa caen de mas monstruos`() {
        assertTrue(mob(1064).dropsWiki.any { it.first == 624 })   // Megalodon
        assertTrue(mob(1261).dropsWiki.any { it.first == 624 })   // Wild Rose
        assertTrue(mob(1191).dropsWiki.any { it.first == 611 })   // Mimic
        assertTrue(mob(1193).dropsWiki.any { it.first == 611 })   // Alarm
        assertTrue(datos.objeto(624)!!.dondeCaeWiki.isNotEmpty())
    }
}
