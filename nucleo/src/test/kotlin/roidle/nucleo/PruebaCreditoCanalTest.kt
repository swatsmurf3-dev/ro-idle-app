package roidle.nucleo
import org.junit.Test
import kotlin.test.*
class PruebaCreditoCanalTest {
    private fun pase(n: Int) = EstadoDelPase(1,10,0,100,listOf(MisionDelPase("a","Drops",1113,100,n,false,true,false,true,"")),0,null,null)
    @Test fun distingueCreditoRemoto() {
        val p = PruebaCreditoCanal(1113)
        p.pase("A",pase(10),0)
        repeat(12) { p.abate(1113,false) }
        p.pase("A",pase(20),60000)
        assertTrue(p.resultado(60000)!!.startsWith("crédito entre canales observado"))
    }
    @Test fun negativoNoDefinitivoYContaminacion() {
        val p = PruebaCreditoCanal(1113)
        p.pase("A",pase(10),0)
        repeat(10) { p.abate(1113,false) }
        p.pase("A",pase(10),60000)
        assertTrue(p.resultado(60000)!!.startsWith("no se observó"))
        p.abate(1113,true)
        assertTrue(p.resultado(60000)!!.startsWith("no concluyente"))
    }
}
