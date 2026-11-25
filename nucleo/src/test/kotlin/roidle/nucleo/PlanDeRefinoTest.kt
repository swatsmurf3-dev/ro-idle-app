package roidle.nucleo

import org.junit.Test
import kotlin.test.*

class PlanDeRefinoTest {
    private val datos = DatosDelJuego.delRecurso()
    private val armadura = datos.objetos.first { it.equipo?.grupo == "Armor" && it.equipo.refinable && it.equipo.donde == 16 }
    private fun pieza(refino: Int = 0) = EnMochila(1, armadura.id, 4, 1, 16, refino)
    private fun mineral(indice: Int, id: Int, cantidad: Int) = EnMochila(indice, id, 3, cantidad, 0, 0)

    @Test fun purificacionGratisYRestos() {
        val p = assertNotNull(PlanDeRefino.purificar(listOf(mineral(2,756,13), mineral(3,757,13))))
        assertEquals(2,p.oridecon); assertEquals(2,p.elunium)
        assertEquals(3,p.sobraOridecon); assertEquals(3,p.sobraElunium)
        assertNull(PlanDeRefino.purificar(listOf(mineral(2,756,4))))
    }
    @Test fun materialDobleYReserva() {
        fun estado(vararg extras: EnMochila, saldo: Long = 443701, reserva: Long = 110925) =
            PlanDeRefino.evaluar(listOf(pieza()) + extras.toList(), datos, saldo, reserva, false).single().estado
        assertEquals(PlanDeRefino.Estado.PURIFICAR, estado(mineral(2,757,13)))
        assertEquals(PlanDeRefino.Estado.FALTA_MATERIAL, estado(mineral(2,757,9)))
        assertEquals(PlanDeRefino.Estado.LISTO, estado(mineral(2,985,2)))
        assertEquals(PlanDeRefino.Estado.FALTA_ZENY, estado(mineral(2,985,2), saldo=3000, reserva=2500))
    }
    @Test fun excluyeRiesgoYEquipoQuitado() {
        assertTrue(PlanDeRefino.evaluar(listOf(pieza(4)),datos,500000,125000,false).isEmpty())
        assertTrue(PlanDeRefino.evaluar(listOf(pieza().copy(puesto=0)),datos,500000,125000,false).isEmpty())
    }
}
