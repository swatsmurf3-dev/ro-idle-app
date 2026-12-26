package roidle.app

import org.junit.Assert.assertEquals
import org.junit.Test
import roidle.nucleo.EnMochila

/** v1.381 (juego 1.2.8): Volcán, Diluvio y Vendaval gastan 1 Gema Amarilla, no también la Azul; Área de Protección gasta las dos. */
class GemasDelSabioV381Test {
    private val campos = mapOf(285 to 5, 286 to 5, 287 to 5, 288 to 5)
    private fun con(vararg ids: Int) = ids.map { EnMochila(it, it, 3, 10, 0L, 0) }

    @Test fun `con la Gema Amarilla el Bot conserva sus tres campos`() {
        assertEquals(mapOf(288 to "Gema Azul"), Registro.sinObjetoPara(campos, con(715)))
        assertEquals(emptyMap<Int, String>(), Registro.sinObjetoPara(campos, con(715, 717)))
    }

    @Test fun `sin la Amarilla no sale ninguno`() {
        assertEquals(setOf(285, 286, 287, 288), Registro.sinObjetoPara(campos, con(717)).keys)
        assertEquals("Gema Amarilla", Registro.sinObjetoPara(campos, con(717))[285])
    }
}
