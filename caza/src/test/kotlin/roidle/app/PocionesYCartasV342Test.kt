package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.nucleo.CartasDeArma
import roidle.nucleo.EnMochila
import roidle.nucleo.PocionesDeVelocidad

/**
 * v1.341 y v1.342: el interruptor de las pociones de velocidad de ataque, cuántas compra, cuándo va por ellas, y que ni esas pociones ni las
 * cartas elegidas para el arma se vendan.
 */
class PocionesYCartasV342Test {
    @get:Rule val tmp = TemporaryFolder()
    private val concentracion = 645
    private val despertar = 656
    private val trabajador = 4092
    private val hidra = 4035
    private fun pocion(id: Int) = PocionesDeVelocidad.TODAS.first { it.id == id }
    private fun suelto(id: Int, n: Int = 1) = EnMochila(5, id, 6, n, 0L, 0)

    @Before @After fun deCero() {
        Registro.velocidades.clear(); Registro.cartasDeArma.clear(); Registro.mochila = emptyList(); Acompanantes.lista.clear()
        Autopiloto.reserva = 0
    }

    @Test fun `las pociones de velocidad vienen encendidas, se apagan para todos o para uno y queda guardado`() {
        val c = AlmacenesEnArchivos(tmp.root)
        assertTrue("velocidad" in LoQueHaceLaApp.CLAVES)
        assertTrue(LoQueHaceLaApp.encendida(c, "velocidad"))
        assertTrue(Preferencias.haceSolo(c, "velocidad", "Eva"))
        LoQueHaceLaApp.cambiar(c, "velocidad", false)
        val otraVez = AlmacenesEnArchivos(tmp.root)
        assertFalse(Preferencias.velocidadAutomatica(otraVez))
        assertFalse(Preferencias.haceSolo(otraVez, "velocidad", "Eva"))
        assertTrue(LoQueHaceLaApp.encendida(otraVez, "culinaria"))
    }

    @Test fun `compra una tanda con lo que sobra de la reserva y va por ellas solo si no le queda ninguna`() {
        val tienda = Registro.datos.tiendas.first { despertar in it.items && 501 in it.items }
        val precio = tienda.items[despertar]!!
        assertNull(Registro.compraDeVelocidad("Eva", tienda, 5_000_000, emptyList()))
        Registro.velocidades["eva"] = PocionesDeVelocidad.Eleccion(pocion(despertar), listOf(pocion(despertar), pocion(concentracion)), 12.0, precio * 2)
        assertEquals(despertar to PocionesDeVelocidad.TANDA, Registro.compraDeVelocidad("Eva", tienda, 5_000_000, emptyList()))
        // Pobre: ninguna.
        assertNull(Registro.compraDeVelocidad("Eva", tienda, precio.toLong(), emptyList()))
        // Otro personaje, no.
        assertNull(Registro.compraDeVelocidad("Ana", tienda, 5_000_000, emptyList()))
        val bolsa = listOf(suelto(501, 50))
        assertTrue(Registro.faltaVelocidad("Eva", 5_000_000, bolsa, emptySet()))
        assertFalse("ya tiene", Registro.faltaVelocidad("Eva", 5_000_000, bolsa + suelto(concentracion), emptySet()))
        assertFalse("con una puesta", Registro.faltaVelocidad("Eva", 5_000_000, bolsa, setOf(pocion(despertar).estado)))
        assertFalse("sin zeny", Registro.faltaVelocidad("Eva", 1_000, bolsa, emptySet()))
        assertFalse("sin leer su mochila", Registro.faltaVelocidad("Eva", 5_000_000, emptyList(), emptySet()))
    }

    @Test fun `no vende las pociones que toma ni las cartas para su arma`() {
        val a = Acompanante(0).apply { nombre = "Eva"; mochila = listOf(suelto(despertar, 3), suelto(trabajador)) }
        assertTrue("sin elección, la de velocidad se vende como antes", a.sePuedeVender(suelto(despertar, 3)))
        Registro.velocidades["eva"] = PocionesDeVelocidad.Eleccion(pocion(despertar), listOf(pocion(despertar)), 12.0, 3000)
        Registro.cartasDeArma["eva"] = CartasDeArma.Eleccion(1463, emptyList(), 1, listOf(CartasDeArma.Opcion(trabajador, 11.0)), setOf(trabajador))
        assertEquals("la toma para pegar más rápido", a.motivoParaGuardar(suelto(despertar, 3)))
        assertTrue("la que no toma, sí se vende", a.sePuedeVender(suelto(concentracion, 3)))
        assertEquals(setOf(despertar, trabajador), Registro.paraEl("Eva"))
        assertEquals(emptySet<Int>(), Registro.paraEl("Ana"))
        assertEquals(0, a.paraElArmazem(suelto(trabajador), emptySet()))
        assertFalse(a.sePuedeVender(suelto(trabajador)))
    }

    // v1.345: el juego dice de cada una que lleva si su clase la puede tomar.
    @Test fun `la que el juego dice que no puede tomar no la compra mas ni va por ella, y la vende`() {
        val tienda = Registro.datos.tiendas.first { despertar in it.items && 501 in it.items }
        val a = Acompanante(0).apply { nombre = "Eva"; mochila = listOf(suelto(despertar, 3)) }
        Registro.velocidades["eva"] = PocionesDeVelocidad.Eleccion(pocion(despertar), listOf(pocion(despertar), pocion(concentracion)), 12.0, 3000)
        assertFalse("otra que no toma", Registro.quitarVelocidadQueNoPuede("Eva", setOf(657)))
        assertFalse(Registro.quitarVelocidadQueNoPuede("Eva", emptySet()))
        assertEquals(despertar to PocionesDeVelocidad.TANDA, Registro.compraDeVelocidad("Eva", tienda, 5_000_000, emptyList()))
        assertFalse(a.sePuedeVender(suelto(despertar, 3)))
        assertTrue(Registro.quitarVelocidadQueNoPuede("Eva", setOf(despertar)))
        assertNull(Registro.compraDeVelocidad("Eva", tienda, 5_000_000, emptyList()))
        assertFalse(Registro.faltaVelocidad("Eva", 5_000_000, listOf(suelto(501, 50)), emptySet()))
        assertTrue(a.sePuedeVender(suelto(despertar, 3)))
    }

    @Test fun `las lineas van a su automatismo`() {
        assertEquals(Triple("velocidad", "Draus", "El juego confirma que puedo tomar la Poción para Despertar."),
            Registro.automatismoDe("[Draus] Velocidad: el juego confirma que puedo tomar la Poción para Despertar."))
        assertEquals(Triple("velocidad", "Eva", "Poción Berserk puesta (+20 % de velocidad de ataque; me quedan 1)."),
            Registro.automatismoDe("[Eva] Velocidad: Poción Berserk puesta (+20 % de velocidad de ataque; me quedan 1)."))
        val l = Registro.automatismoDe("[Eva] Cartas: para su Alabarda [1], las que más le suman a la EXP por hora en sus mapas son Carta Hidra (+7 %).")!!
        assertEquals("equipo" to "Eva", l.first to l.second)
        assertTrue(l.third, l.third.startsWith("Para su Alabarda [1]"))
        assertEquals("cartas", Registro.automatismoDe("[Eva] Cartas: busca Carta Poring de Poring en prt_fild08.")?.first)
        assertTrue("La del arma que ya no va a cambiar la elige el motor" in LoQueHaceLaApp.EXPLICA_EQUIPO)
    }
}
