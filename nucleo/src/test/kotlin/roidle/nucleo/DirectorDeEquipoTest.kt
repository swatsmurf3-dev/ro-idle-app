package roidle.nucleo
import org.junit.Test
import kotlin.test.*

class DirectorDeEquipoTest {
    private val d = DatosDelJuego.delRecurso()
    @Test fun esperaSoloCincoMinutosSinConfirmacion() {
        val solicitud = DirectorDeEquipo.Solicitud(2305, 4, 16, 1000L)
        assertTrue(solicitud.vigente(300_999L))
        assertFalse(solicitud.vigente(301_000L))
    }

    @Test fun confirmaLaInstanciaYLaRanuraSolicitadas() {
        val solicitud = DirectorDeEquipo.Solicitud(2305, 4, 16, 1000L)
        val pieza = EnMochila(4, 2305, 4, 1, 16, 0)
        assertFalse(solicitud.puestaEn(listOf(pieza.copy(puesto = 0), pieza.copy(indice = 8))))
        assertFalse(solicitud.puestaEn(listOf(pieza.copy(puesto = 32), pieza.copy(itemId = 2306))))
        assertTrue(solicitud.puestaEn(listOf(pieza)))
        val compra = solicitud.copy(indice = null)
        assertFalse(compra.puestaEn(listOf(pieza.copy(indice = 9, puesto = 0))))
        assertTrue(compra.puestaEn(listOf(pieza.copy(indice = 9))))
    }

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
    @Test fun protegeRefinoCartasYReferencias() {
        val o = d.objeto(2305)!!
        val viejo = EnMochila(1,2306,4,1,16,0)
        assertTrue(DirectorDeEquipo.reemplazoSeguro(o,listOf(viejo),d))
        assertFalse(DirectorDeEquipo.reemplazoSeguro(o,listOf(viejo.copy(refino=1)),d))
        assertFalse(DirectorDeEquipo.reemplazoSeguro(o,listOf(viejo.copy(cartas=listOf(4001))),d))
        assertFalse(DirectorDeEquipo.reemplazoSeguro(o,listOf(viejo.copy(itemId=999999)),d))
    }
    @Test fun invalidaPlanAlCambiarEquipo() {
        val mo = listOf(EnMochila(1,2305,4,1,16,0))
        val a = DirectorDeEquipo.firma("A",50,"Priest",null,"gef_fild10",mo)
        assertNotEquals(a,DirectorDeEquipo.firma("A",51,"Priest",null,"gef_fild10",mo))
        assertNotEquals(a,DirectorDeEquipo.firma("A",50,"Priest",null,"gef_fild10",mo.map { it.copy(refino=1) }))
    }
}
