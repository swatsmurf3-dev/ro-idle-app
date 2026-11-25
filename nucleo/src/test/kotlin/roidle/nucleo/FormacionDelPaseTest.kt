package roidle.nucleo
import org.junit.Test
import kotlin.test.*

class FormacionDelPaseTest {
    @Test fun parejasConApoyoEnLider() {
        val p = assertNotNull(FormacionDelPase.parejas(listOf(
            FormacionDelPase.Persona("A",true,false), FormacionDelPase.Persona("B",true,false),
            FormacionDelPase.Persona("C",false,true), FormacionDelPase.Persona("D",true,false))))
        assertEquals(listOf("A","C"),p.a); assertEquals(listOf("B","D"),p.b)
        assertTrue(FormacionDelPase.separados(p,mapOf("A" to (1 to 1),"C" to (2 to 1),"B" to (7 to 1),"D" to (7 to 2))))
        assertFalse(FormacionDelPase.separados(p,mapOf("A" to (1 to 1),"C" to (2 to 1),"B" to (3 to 1),"D" to (3 to 2))))
    }
    @Test fun ignoraMisionesQueNoPaganYConservaFinalizadas() {
        val activa = MisionDelPase("a","Drops",1113,100,10,false,true,false,true,"")
        val noPaga = activa.copy(id="b",paga=false)
        val finalizada = activa.copy(id="c",progreso=100,concluida=true,paga=false)
        val estado = EstadoDelPase(1,10,0,100,listOf(activa,noPaga,finalizada),0,null,null)
        val muestra = assertNotNull(FormacionDelPase.muestra(mapOf("A" to estado),1113))
        assertEquals(setOf("a","c"),muestra.keys.map { it.id }.toSet())
        assertEquals(setOf("a"),FormacionDelPase.activos(muestra).map { it.id }.toSet())
    }
    @Test fun noSacrificaCreditoPorRendimientoTotal() {
        assertTrue(FormacionDelPase.mejora(mapOf("A" to 10,"B" to 10),mapOf("A" to 12,"B" to 12)))
        assertFalse(FormacionDelPase.mejora(mapOf("A" to 10,"B" to 10),mapOf("A" to 30,"B" to 0)))
        val k = FormacionDelPase.Contador("A","x",false,100)
        assertNull(FormacionDelPase.avance(mapOf(k to 20),mapOf(k to 10),setOf(k)))
        assertNull(FormacionDelPase.avance(mapOf(k to 20),emptyMap(),setOf(k)))
        assertEquals(mapOf("A" to 5),FormacionDelPase.avance(mapOf(k to 20),mapOf(k to 25),setOf(k)))
    }
}
