package roidle.nucleo
import org.junit.Test
import kotlin.test.*
class MandadoDePurificacionTest {
    @Test fun menuExactoYConversion(){
        assertEquals(3,MandadoDePurificacion.opcionPurificar("Fazer Oridecon:Fazer Elunium:Purificar tudo:Cancelar"))
        assertNull(MandadoDePurificacion.opcionPurificar("Fazer Oridecon:Cancelar"))
        assertNull(MandadoDePurificacion.opcionPurificar("Purificar tudo:Purificar tudo"))
        assertEquals(listOf(3,4,12,22),MandadoDePurificacion.esperado(listOf(13,14,10,20)))
    }
}
