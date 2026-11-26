package roidle.nucleo
import org.junit.Test
import kotlin.test.*

class DirectorDeEquipoTest {
    private val d = DatosDelJuego.delRecurso()
    @Test fun reservaPorCuenta() {
        assertEquals(50_000L,DirectorDeEquipo.reservaReal(75_000,50_000))
        assertEquals(125_000L,DirectorDeEquipo.reservaReal(500_000,50_000))
    }
    @Test fun claseGeneroYDatosDesconocidos() {
        val e = DatosDelJuego.Equipo("Weapon",3,true,atk=125,armaTipo="Musical",donde=2,clases=listOf("BardDancer"),nivelMinimo=60,genero="M")
        assertTrue(DirectorDeEquipo.claseValida(e,"Bard",60))
        assertFalse(DirectorDeEquipo.claseValida(e,"Dancer",60))
        assertFalse(DirectorDeEquipo.claseValida(e,"Bard",59))
        assertFalse(DirectorDeEquipo.claseValida(e.copy(clases=emptyList()),"Bard",99))
    }
    @Test fun protegeCartasYReferenciasYReemplazaRefinadasConCalculo() {
        val o = d.objeto(2305)!!
        val viejo = EnMochila(1,2306,4,1,16,0)
        assertTrue(DirectorDeEquipo.reemplazoSeguro(o,listOf(viejo),d))
        // Refinada: se puede reemplazar (la proyección descuenta el refino y la vieja se guarda).
        assertTrue(DirectorDeEquipo.reemplazoSeguro(o,listOf(viejo.copy(refino=1)),d))
        assertFalse(DirectorDeEquipo.reemplazoSeguro(o,listOf(viejo.copy(cartas=listOf(4001))),d))
        assertFalse(DirectorDeEquipo.reemplazoSeguro(o,listOf(viejo.copy(itemId=999999)),d))
        val actual = viejo.copy(itemId=o.id,refino=1)
        val mejor = actual.copy(indice=2,puesto=0,refino=2)
        assertTrue(DirectorDeEquipo.reemplazoSeguro(o,listOf(actual,mejor),d,2))
        assertFalse(DirectorDeEquipo.reemplazoSeguro(o,listOf(actual,mejor.copy(refino=1)),d,2))
    }
    @Test fun invalidaPlanAlCambiarEquipo() {
        val mo = listOf(EnMochila(1,2305,4,1,16,0))
        val a = DirectorDeEquipo.firma("A",50,"Priest",null,"gef_fild10",mo)
        assertNotEquals(a,DirectorDeEquipo.firma("A",51,"Priest",null,"gef_fild10",mo))
        assertNotEquals(a,DirectorDeEquipo.firma("A",50,"Priest",null,"gef_fild10",mo.map { it.copy(refino=1) }))
    }
}
