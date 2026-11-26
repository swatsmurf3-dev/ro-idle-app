package roidle.nucleo

import org.junit.Test
import kotlin.test.*

class RefinoServidorTest {
    @Test fun listaBinariaDelCliente() {
        val b = Escritor(16).u16(2722).u16(16).u16(7).u8(0).u32(985L).u8(100).u32(2000L).bytes()
        val l = assertNotNull(RefinoServidor.lista(Fragmento.Paquete(2722,b)))
        assertEquals(7,l.indice)
        assertEquals(listOf(RefinoServidor.Material(985L,100,2000L)),l.materiales)
        assertNull(RefinoServidor.lista(Fragmento.Paquete(2722,b.copyOf(15))))
    }
    @Test fun fichaYAutorizacionConservadora() {
        val d = DatosDelJuego.delRecurso()
        val o = d.objetos.first { it.equipo?.grupo == "Armor" && it.equipo.refinable && it.equipo.donde == 16 }
        val puesta = EnMochila(7,o.id,4,1,16,0)
        val minerales = EnMochila(8,985,3,2,0,0)
        val p = PlanDeRefino.evaluar(listOf(puesta,minerales),d,10000,5000,false).single()
        val json = """{"v":1,"indice":7,"itemId":${o.id},"refino":0,"motivo":"pode","zeny":10000,"degrau":{"materialId":985,"materialPrecisa":2,"materialTem":2,"preco":2000,"taxa":10000,"niveisPerdidosNaFalha":0,"chanceDeRegredir":0}}"""
        val f = assertNotNull(RefinoServidor.leer(json))
        val pieza = puesta.copy(puesto=0)
        val mo = listOf(pieza,minerales)
        assertNull(RefinoServidor.impedimento(f,p,pieza,mo,10000,5000))
        assertNotNull(RefinoServidor.impedimento(f,p,puesta,mo,10000,5000))
        assertNotNull(RefinoServidor.impedimento(f.copy(tasa=9999),p,pieza,mo,10000,5000))
        assertNotNull(RefinoServidor.impedimento(f.copy(precio=2001),p,pieza,mo,10000,5000))
        assertNotNull(RefinoServidor.impedimento(f.copy(indice=8),p,pieza,mo,10000,5000))
        assertNotNull(RefinoServidor.impedimento(f,p,pieza,mo,6000,5000))
        assertNotNull(RefinoServidor.impedimento(f,p,pieza,listOf(pieza),10000,5000))
        assertNull(RefinoServidor.leer("{}"))
    }
    @Test fun siElServidorNoGarantizaElPasoNoSeArriesgaNiSeVuelveAPlanear() {
        val d = DatosDelJuego.delRecurso()
        try {
            // El Branch (rifle nivel 1): la guía dice 100 % de +4 a +5; si el servidor da 48 %, manda el servidor.
            val branch = EnMochila(5, 13150, 5, 1, 34, 4)
            val fracon = EnMochila(6, 1010, 3, 3, 0, 0)
            val p = PlanDeRefino.evaluar(listOf(branch, fracon), d, 100_000, 25_000, false).single { it.itemId == 13150 }
            assertEquals(PlanDeRefino.Estado.LISTO, p.estado)
            val f = assertNotNull(RefinoServidor.leer("""{"v":1,"indice":5,"itemId":13150,"refino":4,"motivo":"pode","zeny":100000,"degrau":{"materialId":1010,"materialPrecisa":1,"materialTem":3,"preco":50,"taxa":4800,"niveisPerdidosNaFalha":0,"chanceDeRegredir":0}}"""))
            val motivo = assertNotNull(RefinoServidor.impedimento(f, p, branch.copy(puesto = 0), listOf(branch.copy(puesto = 0), fracon), 100_000, 25_000))
            assertTrue("48 %" in motivo, motivo)
            RefinoServidor.anotarTasa(f)
            assertTrue(PlanDeRefino.evaluar(listOf(branch, fracon), d, 100_000, 25_000, false).none { it.itemId == 13150 })
        } finally { RefinoServidor.olvidarTasas() }
    }
}
