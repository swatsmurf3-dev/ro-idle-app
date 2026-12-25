package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.347: lo forjado no lleva cartas (v1.318, [EnMochila.firmada]: las cuatro palabras son la firma del herrero, no cartas) en lo que
 * agregó la v1.337. El informe del equipo puesto ([EquipoPuesto]) leía esas palabras como cartas («Cuchillo +5 [carta 255, Manto del
 * Grupo del Edén I, carta 19145, carta 2]»), y [CartasQuePierden] frenaba en +5 o +4 el arma forjada por alguien cuyo número caía en
 * el de una de sus cartas, con un aviso de una carta que no tiene.
 */
class LoForjadoSinCartasV347Test {
    private val d = DatosDelJuego.delRecurso()
    private val cuchillo = 1201

    @Test fun `el informe del equipo no lee la firma de lo forjado como cartas`() {
        // Forjada con dos estrellas (2560) por el personaje 150001 (19145 + 2 × 65536), como en FirmaDeLaForjaV318Test.
        val forjada = EnMochila(1, cuchillo, 5, 1, 0x02L, 5, listOf(255, 2560, 19145, 2))
        assertTrue(forjada.firmada)
        val t = EquipoPuesto.texto(listOf(forjada), d)
        assertTrue("${d.objeto(cuchillo)!!.nombre} +5" in t, t)
        assertFalse("Manto del Grupo del Edén" in t, t)
        assertFalse("carta" in t, t)
        // El cliente no le muestra huecos: tampoco «encajes libres».
        assertFalse("encaje" in t, t)
    }

    @Test fun `el arma forjada no se frena por una carta que no tiene`() {
        // Forjada por el personaje 135222 (4150 + 2 × 65536): la tercera palabra es 4150, el id de la Carta Cabra.
        val forjada = EnMochila(2, cuchillo, 5, 1, 0x02L, 5, listOf(255, 0, 4150, 2))
        assertTrue(forjada.firmada)
        assertNull(CartasQuePierden.de(forjada))
        assertEquals(Int.MAX_VALUE, CartasQuePierden.limite(forjada))
        assertNull(CartasQuePierden.aviso(forjada, d))
        assertFalse("Cabra" in EquipoPuesto.texto(listOf(forjada), d))
        // Con la carta de verdad, sí: la conserva entera hasta +5.
        val conCarta = EnMochila(3, cuchillo, 5, 1, 0x02L, 5, listOf(4150, 0, 0, 0))
        assertEquals(5, CartasQuePierden.limite(conCarta))
        assertTrue(CartasQuePierden.aviso(conCarta, d)!!.startsWith("desde +6"), CartasQuePierden.aviso(conCarta, d))
    }
}
