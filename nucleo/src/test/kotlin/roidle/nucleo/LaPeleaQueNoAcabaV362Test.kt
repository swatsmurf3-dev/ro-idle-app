package roidle.nucleo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.362 (la revisión de errores, el combate): en una pelea con habilidad, cada ciclo es la habilidad y los golpes normales de su espera
 * ([EstrategiaDeHabilidades.peleaCon]). Con un golpe normal de un elemento que cura al monstruo (el motor del juego no lo corta en 0: la Sombra
 * contra un No-muerto), el ciclo puede quitarle menos que nada: no lo mata nunca. Antes los usos y los segundos salían negativos, y la pelea, la
 * más rápida.
 */
class LaPeleaQueNoAcabaV362Test {
    private val d = DatosDelJuego.delRecurso()
    private val t = d.combate!!
    private val yo = Luchador.armar(55, Atributos(60, 40, 40, 1, 40, 10), 4000, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 0x02, 4)), d, "Knight", sumarEquipo = true)
    private val magnum = d.habilidad(7, 1, "Impacto Explosivo")!!
    private val p = MotorDeCaza.pelea(yo, d.monstruos.getValue(1002), t, 1.0, 100) { 0 }

    @Test fun `con golpes que lo curan mas de lo que le quita, no acaba`() {
        assertTrue(EstrategiaDeHabilidades.ritmo(yo, magnum).basicos > 0)
        val porUso = EstrategiaDeHabilidades.danoPorUso(yo, p, magnum, t)
        assertTrue(porUso > 0)
        val cura = p.copy(danoPorGolpe = -porUso * 10)
        val c = EstrategiaDeHabilidades.peleaCon(yo, cura, magnum, t)
        assertEquals(Double.POSITIVE_INFINITY, c.segundos)
        assertEquals(Double.POSITIVE_INFINITY, c.usos)
        assertTrue(!EstrategiaDeHabilidades.pelea(yo, cura, magnum, t).first.isFinite())
    }

    @Test fun `la de siempre no cambia`() {
        val c = EstrategiaDeHabilidades.peleaCon(yo, p, magnum, t)
        assertTrue(c.segundos.isFinite() && c.segundos > 0 && c.usos >= 1)
    }
}
