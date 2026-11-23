package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MunicionTest {
    private val datos = DatosDelJuego.delRecurso()
    private val arquero = Luchador.armar(40, Atributos(10, 40, 10, 1, 50, 10), 900, emptyMap(), listOf(EnMochila(1, 1701, 5, 1, 2, 0)), datos)
    private val tienda = datos.tiendas.first { t -> t.items.keys.any { it in Municion.FLECHAS.keys } && t.mapa == "prontera" }

    @Test fun conArcoUsaFlechasYSinArcoNada() {
        assertEquals(Municion.FLECHAS, Municion.familia("Bow"))
        assertEquals(Municion.BALAS, Municion.familia("Rifle"))
        assertNull(Municion.familia("Musical"))
        assertNull(Municion.familia("Whip"))
    }

    @Test fun contraNoMuertosEligeSagradaOFuego() {
        val e = assertNotNull(Municion.elegir(tienda, "Bow", "pay_dun00", arquero, datos))
        val neutra = Municion.puntaje(Municion.FLECHAS.getValue(1750), "pay_dun00", arquero, datos)
        println("pay_dun00: ${e.tipo.id} ${e.razon}")
        assertTrue(e.puntaje >= neutra)
        assertTrue(e.precio <= 8)
    }

    @Test fun cantidadConTopes() {
        assertEquals(1200, Municion.cantidad(600.0, 2, 1, 1_000_000, Long.MAX_VALUE))
        assertEquals(100, Municion.cantidad(10.0, 2, 1, 1_000_000, Long.MAX_VALUE))
        assertEquals(50, Municion.cantidad(600.0, 2, 1, 300, Long.MAX_VALUE))
        assertEquals(25, Municion.cantidad(600.0, 2, 1, 1_000_000, 100))
    }

    @Test fun cuentaYPuesta() {
        val m = listOf(EnMochila(5, 1750, 10, 300, Municion.RANURA.toLong(), 0), EnMochila(6, 1752, 10, 100, 0, 0))
        assertEquals(400, Municion.quedan(m, Municion.FLECHAS.keys))
        assertEquals(1750, Municion.puesta(m, Municion.FLECHAS.keys)!!.itemId)
    }
}
