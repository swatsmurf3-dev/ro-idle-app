package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.172: el objetivo del refino es todo lo puesto a +10, por igual. Antes el arma del de apoyo no se refinaba, su presupuesto era
 * menor (10 %, hasta 25 000) y el orden iba por probabilidad: una pieza podía llevarse los intentos arriesgados mientras otra se
 * quedaba atrás.
 */
class RefinoPorIgualTest {
    private val d = DatosDelJuego.delRecurso()
    private val armadura = d.objetos.first { it.equipo?.grupo == "Armor" && it.equipo.refinable && it.equipo.donde == 16 }
    private val arma3 = d.objeto(1907)!! // Guitarra: arma de nivel 3, refinable
    private val arma4 = d.objetos.first { it.equipo?.grupo == "Weapon" && it.equipo.nivel == 4 && it.equipo.refinable && it.equipo.donde == 2 }
    private val elunium = EnMochila(20, 985, 3, 20, 0, 0)
    private val oridecon = EnMochila(21, 984, 3, 20, 0, 0)

    @Test fun `el arma del de apoyo tambien se refina`() {
        val mochila = listOf(EnMochila(1, arma3.id, 4, 1, 2, 0), oridecon)
        val pasos = PlanDeRefino.evaluar(mochila, d, 200_000, 0, apoyo = true)
        assertEquals(PlanDeRefino.Estado.LISTO, pasos.single { it.itemId == arma3.id }.estado)
    }

    @Test fun `el de apoyo tiene el mismo presupuesto que los demas`() {
        // Un paso de arma de nivel 4 cuesta 20 000: con 100 000 de saldo alcanza (un cuarto). Antes, al de apoyo, solo el 10 %.
        val mochila = listOf(EnMochila(1, arma4.id, 4, 1, 2, 0), oridecon)
        assertEquals(PlanDeRefino.Estado.LISTO, PlanDeRefino.evaluar(mochila, d, 100_000, 0, apoyo = true).single().estado)
        assertEquals(PlanDeRefino.Estado.LISTO, PlanDeRefino.evaluar(mochila, d, 100_000, 0, apoyo = false).single().estado)
    }

    @Test fun `primero los pasos seguros y despues la pieza de menor refino`() {
        // Armadura a +5 (a +6: 40 %) y arma de nivel 3 a +4 (a +5: seguro): primero el seguro.
        val a = listOf(EnMochila(1, armadura.id, 4, 1, 16, 5), EnMochila(2, arma3.id, 4, 1, 2, 4), elunium, oridecon)
        assertEquals(arma3.id, PlanDeRefino.evaluar(a, d, 1_000_000, 0, false).first().itemId)
        // Armadura a +5 (a +6: 40 %) y el arma a +6 (a +7: 50 %): la que más abajo está, aunque el arma tenga más probabilidad.
        val b = listOf(EnMochila(1, armadura.id, 4, 1, 16, 5), EnMochila(2, arma3.id, 4, 1, 2, 6), elunium, oridecon)
        assertEquals(armadura.id, PlanDeRefino.evaluar(b, d, 1_000_000, 0, false).first().itemId)
    }

    @Test fun `en la forja un paso arriesgado no sigue si otra pieza quedo mas abajo`() {
        // El arma, quitada en la forja, a +6 (a +7: 50 %); la armadura puesta a +5 con su paso listo: se para (la próxima visita, la armadura).
        val arriesgado = EnMochila(2, arma3.id, 4, 1, 0, 6)
        val conArmadura = listOf(EnMochila(1, armadura.id, 4, 1, 16, 5), arriesgado, elunium, oridecon)
        assertNull(PlanDeRefino.siguiente(arriesgado, 2L, conArmadura, d, 1_000_000, 0, false))
        // Con la armadura igual o más arriba, sigue con el arma.
        val armaduraArriba = listOf(EnMochila(1, armadura.id, 4, 1, 16, 7), arriesgado, elunium, oridecon)
        assertNotNull(PlanDeRefino.siguiente(arriesgado, 2L, armaduraArriba, d, 1_000_000, 0, false))
        // Un paso seguro sigue siempre (el arma a +3 → +4), aunque otra pieza esté más abajo.
        val seguro = EnMochila(2, arma3.id, 4, 1, 0, 3)
        val armaduraAbajo = listOf(EnMochila(1, armadura.id, 4, 1, 16, 0), seguro, elunium, oridecon)
        val p = assertNotNull(PlanDeRefino.siguiente(seguro, 2L, armaduraAbajo, d, 1_000_000, 0, false))
        assertTrue(p.paso.esSeguro)
    }
}
