package roidle.nucleo
import org.junit.Test
import kotlin.test.*

class VerificadorDelPaseTest {
    private fun pase(n: Int, id: String = "a") = EstadoDelPase(1,10,0,100,
        listOf(MisionDelPase(id,"Drops",1113,100,n,n==100,true,false,true,"")),0,null,null)
    @Test fun distingueBajasYCreditoCompartido() {
        val v = VerificadorDelPase(1113,"ra_fild12@c1",0)
        v.pase("A","ra_fild12@c1",pase(10),1000)
        v.pase("B","ra_fild12@c1",pase(20),1000)
        v.abate("A","ra_fild12@c1",1113,2000)
        v.abate("A","ra_fild12@c2",1008,2000)
        v.pase("B","ra_fild12@c1",pase(21),3000)
        val a = v.informe("A",3000,true,true,true,false)
        val b = v.informe("B",3000,true,true,true,true)
        assertEquals(1,a.correctos); assertEquals(0,a.otros); assertEquals(0,a.avance)
        assertEquals(0,b.correctos); assertEquals(1,b.avance); assertEquals("progreso confirmado",b.estadoCredito)
        v.abate("A","ra_fild12@c1",1008,4000)
        assertEquals("baja ajena al objetivo detectada",v.informe("A",4000,true,true,true,false).estadoCaza)
    }
    @Test fun noInventaCreditoConLecturaViejaOReinicio() {
        val v = VerificadorDelPase(1113,"m@c1",0)
        v.pase("A","m@c1",pase(10),0)
        v.pase("A","m@c1",pase(12),60000)
        assertEquals(2,v.informe("A",60000,true,true,true,false).avance)
        assertEquals("sin lectura reciente del pase",v.informe("A",160000,true,true,true,false).estadoCredito)
        v.pase("A","m@c1",pase(1),170000)
        assertEquals(0,v.informe("A",170000,true,true,true,false).avance)
        assertEquals("fuera del mapa/canal",v.informe("A",170000,false,true,true,false).estadoCaza)
    }
}
