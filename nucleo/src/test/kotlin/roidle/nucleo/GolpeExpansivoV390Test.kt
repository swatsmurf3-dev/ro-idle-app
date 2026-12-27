package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals

/** v1.390 (juego 1.2.10): el Golpe Expansivo del Lord Caballero pega 805 % por golpe en el nivel 10 (era 700 %). */
class GolpeExpansivoV390Test {
    private val d = DatosDelJuego.delRecurso()
    private fun porGolpe(nivel: Int, clase: String) = d.habilidad(62, nivel, clase)!!.let { it.multiplicador / it.golpes * it.ajuste(clase) * 100 }

    @Test fun `el del Lord Caballero, como lo dice el juego`() {
        assertEquals(805.0, porGolpe(10, "Lord_Knight"), 1e-6)
        assertEquals(225.4, porGolpe(1, "Lord_Knight"), 1e-6)
    }

    @Test fun `el del Caballero y las demas habilidades no cambian`() {
        assertEquals(875.0, porGolpe(10, "Knight"), 1e-6)
        assertEquals(150.0, AjustesDelJuego.balance(397, "Lord_Knight", 150.0))
    }

    @Test fun `cuando los datos traigan el numero nuevo vale el de los datos`() {
        assertEquals(170.0, AjustesDelJuego.balance(62, "Lord_Knight", 170.0))
        assertEquals(161.0, AjustesDelJuego.balance(62, "Lord_Knight", 161.0))
    }
}
