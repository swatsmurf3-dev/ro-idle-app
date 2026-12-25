package roidle.nucleo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.362 (la revisión de errores, lo nuevo de `main`): desde la v1.354, los bonos de una pieza con guion ([GuionDeEfectos]) salen de sus
 * efectos ([Conjuntos.bonos]), y ahí faltaba la esquiva perfecta (`bFlee2` en el motor, [Efectos.fleeP]; «esquivaPerfeita» en los bonos).
 * El combate la contaba; al valorar la pieza (qué ponerse, qué guardar) y en su texto, no. La Carta Kavach Icarus la había perdido (la wiki
 * le da «esquivaPerfeita» 1), y la del Manto de las Valquirias, la Carta Rosa silvestre y la Carta Calentador, que depende de la clase,
 * nunca contó.
 */
class LaEsquivaPerfectaV362Test {
    private val d = DatosDelJuego.delRecurso()
    private val a = Atributos(60, 80, 30, 10, 70, 20)
    private fun objeto(id: Int) = assertNotNull(d.objeto(id))
    private fun quien(clase: String) = Quien(clase, 90, 50, a)

    @Test fun `la Carta Kavach Icarus guarda su esquiva perfecta`() {
        val kavach = objeto(4351)
        assertEquals(1, kavach.bonus["esquivaPerfeita"])
        assertEquals(20, kavach.bonus["flee"])
        // Con la pieza a +5 o más, solo Esquiva +10 (su guion).
        assertNull(kavach.bonusDe(5, quien("Assassin"))["esquivaPerfeita"])
        assertTrue("esquiva perfecta +1" in Conjuntos.texto(kavach.efectos!!), Conjuntos.texto(kavach.efectos!!))
    }

    @Test fun `el Manto de las Valquirias da esquiva perfecta a las clases que dice su guion, con su refino`() {
        val manto = objeto(2524)
        assertEquals(5, manto.bonusDe(0, quien("Hunter"))["esquivaPerfeita"])
        assertEquals(13, manto.bonusDe(4, quien("Hunter"))["esquivaPerfeita"])
        assertEquals(9, manto.bonusDe(2, quien("High_Priest"))["esquivaPerfeita"])
        assertNull(manto.bonusDe(4, quien("Knight"))["esquivaPerfeita"])
    }

    @Test fun `las cartas que la dan segun la clase`() {
        assertEquals(5, objeto(4257).bonusDe(0, quien("Assassin"))["esquivaPerfeita"])
        assertNull(objeto(4257).bonusDe(0, quien("Knight"))["esquivaPerfeita"])
        assertEquals(3, objeto(4331).bonusDe(0, quien("Knight"))["esquivaPerfeita"])
        assertNull(objeto(4331).bonusDe(0, quien("Assassin"))["esquivaPerfeita"])
    }

    /** Con sus pesos (los medidos o, si falta uno, el fijo: [Runas.pesoFijo]), la esquiva perfecta vale al elegir. */
    @Test fun `al valorar la carta cuenta para quien la recibe`() {
        fun vale(id: Int, clase: String) = EquipoDeBuild.valorDeCarta(objeto(id), PerfilDeRunas(pesos = mapOf("def" to 1.0), quien = quien(clase)))
        // La Carta Rosa silvestre: AGI +1 a todos; esquiva perfecta +5 a la línea del Ladrón (5 × 0,5).
        assertEquals(2.5, vale(4257, "Assassin") - vale(4257, "Knight"), 1e-9)
    }
}
