package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.291: la app cambia sola cada 20 Fragmentos de Catalizador de Runa por 1 Catalizador (el doble clic del juego). */
class FragmentosDeCatalizadorV291Test {
    private fun frag(n: Int, indice: Int = 5) = EnMochila(indice, FragmentosDeCatalizador.FRAGMENTO, 2, n, 0L, 0)
    private fun cat(n: Int) = EnMochila(9, FragmentosDeCatalizador.CATALIZADOR, 3, n, 0L, 0)

    @Test fun `solo con 20 o mas entre todos`() {
        assertNull(FragmentosDeCatalizador.queUsar(listOf(frag(19))))
        assertEquals(5, FragmentosDeCatalizador.queUsar(listOf(frag(20)))!!.indice)
        assertEquals(5, FragmentosDeCatalizador.queUsar(listOf(frag(12), frag(8, indice = 6)))!!.indice)
        assertNull(FragmentosDeCatalizador.queUsar(listOf(cat(3))))
    }

    @Test fun `usa uno, ve el cambio y sigue con los que alcanzan`() {
        val c = FragmentosDeCatalizador.Cambio(); val lineas = ArrayList<String>(); val usados = ArrayList<Int>()
        val usar: (EnMochila) -> Boolean = { usados += it.indice; true }
        assertTrue(c.tic(0, listOf(frag(45)), usar) { lineas += it })
        // Mientras espera la respuesta, no usa otro.
        assertFalse(c.tic(1_000, listOf(frag(45)), usar) { lineas += it })
        assertEquals(listOf(5), usados)
        // Llegó: 25 fragmentos y 1 Catalizador.
        assertFalse(c.tic(2_000, listOf(frag(25), cat(1)), usar) { lineas += it })
        assertEquals(listOf("Fragmentos de Catalizador: cambié 20 por 1 Catalizador de Runa (tengo 1; quedan 25 fragmentos)."), lineas)
        // Con 25 todavía alcanza: el siguiente.
        assertTrue(c.tic(3_000, listOf(frag(25), cat(1)), usar) { lineas += it })
        c.tic(4_000, listOf(frag(5), cat(2)), usar) { lineas += it }
        assertEquals(2, c.cambiados)
        // Con 5, no.
        assertFalse(c.tic(5_000, listOf(frag(5), cat(2)), usar) { lineas += it })
        assertEquals(listOf(5, 5), usados)
    }

    @Test fun `si el juego no los cambia espera 30 min`() {
        val c = FragmentosDeCatalizador.Cambio(); val lineas = ArrayList<String>(); var usos = 0
        val usar: (EnMochila) -> Boolean = { usos++; true }
        c.tic(0, listOf(frag(20)), usar) { lineas += it }
        c.tic(16_000, listOf(frag(20)), usar) { lineas += it }
        assertEquals(listOf("Fragmentos de Catalizador: el juego no los cambió; lo intento otra vez en 30 min."), lineas)
        assertFalse(c.tic(20 * 60_000L, listOf(frag(20)), usar) { lineas += it })
        assertTrue(c.tic(16_000 + 30 * 60_000L, listOf(frag(20)), usar) { lineas += it })
        assertEquals(2, usos)
    }

    @Test fun `si no se pudo mandar no queda esperando`() {
        val c = FragmentosDeCatalizador.Cambio()
        assertFalse(c.tic(0, listOf(frag(20)), { false }) {})
        assertTrue(c.tic(1_000, listOf(frag(20)), { true }) {})
    }
}
