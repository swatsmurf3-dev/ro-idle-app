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
    @Test fun arribaDelNivelSeguroTambienYSinEquipoQuitado() {
        // Angel: «no destruye, solo puede bajar de nivel». La armadura +4 → +5 (48 % en la tabla oficial del 28-nov, puede bajar) también se planea.
        val p = PlanDeRefino.evaluar(listOf(pieza(4), mineral(2,985,2)),datos,500000,125000,false).single()
        assertEquals(4, p.paso.de); assertEquals(48.0, p.paso.chancePct)
        assertTrue("48%" in p.texto(datos) && "bajar un nivel" in p.texto(datos), p.texto(datos))
        // Lo seguro va primero.
        assertTrue(PlanDeRefino.evaluar(listOf(pieza().copy(puesto=0)),datos,500000,125000,false).isEmpty())
        // Y nunca pasa el tope del juego (+10).
        assertTrue(PlanDeRefino.evaluar(listOf(pieza(10), mineral(2,985,2)),datos,500000,125000,false).isEmpty())
    }
    @Test fun limiteElegidoYIntentoAMano() {
        // v1.201: «Refina sola hasta» en el detalle de la pieza. Con el límite en +4, la forja sola ya no la sube (ni sigue tras un intento).
        val mochila = listOf(pieza(4), mineral(2,985,2))
        assertTrue(PlanDeRefino.evaluar(mochila,datos,500000,125000,false, limite = { 4 }).isEmpty())
        assertEquals(4, PlanDeRefino.evaluar(mochila,datos,500000,125000,false, limite = { 5 }).single().paso.de)
        assertNull(PlanDeRefino.siguiente(pieza(4),16,mochila,datos,500000,125000,false, limite = { 4 }))
        assertNotNull(PlanDeRefino.siguiente(pieza(4),16,mochila,datos,500000,125000,false, limite = { 5 }))
        // «Intentar» a mano no mira el límite: el siguiente nivel de la pieza puesta; una que no está puesta, nada.
        val aMano = assertNotNull(PlanDeRefino.aMano(1,mochila,datos,500000,125000))
        assertEquals(4, aMano.paso.de); assertEquals(PlanDeRefino.Estado.LISTO, aMano.estado)
        assertNull(PlanDeRefino.aMano(1,listOf(pieza(4).copy(puesto=0), mineral(2,985,2)),datos,500000,125000))
    }
}
