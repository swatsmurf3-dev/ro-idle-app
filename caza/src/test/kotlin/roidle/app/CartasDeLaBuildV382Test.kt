package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import roidle.nucleo.ArmaQueCae
import roidle.nucleo.DirectorDeEquipo
import roidle.nucleo.EnMochila
import roidle.nucleo.Evento

/**
 * v1.382 (Angel: «si la carta que llega es de su build que no la registre, que la use en el equipamiento como debe ser»): lo que la app le dice a la
 * sesión (si el Director le va a cambiar el arma, la carta del arma espera: encajada no sale) y lo que enseña el informe de la carta que tiene suelta.
 */
class CartasDeLaBuildV382Test {
    private val d = Registro.datos
    private val alabarda = 1463; private val sandalias = 2402; private val matyr = 4097
    private fun plan(objeto: Int, vararg lote: Int) = DirectorDeEquipo.Plan("Bruma", "f", d.objeto(objeto)!!, null, null, 1_000, 0.0, 0L, null, "",
        lote = lote.map { DirectorDeEquipo.Compra(d.objeto(it)!!, 500, 0) })

    @Before @After fun deCero() { Autopiloto.planesEquipo = emptyMap(); Registro.mochila = emptyList(); Acompanantes.lista.clear() }

    @Test fun `el arma por cambiar es la que dice su plan, y mientras se calcula tambien`() {
        assertTrue("sin calcular todavía", Autopiloto.armaPorCambiar("Bruma"))
        fun con(i: DirectorDeEquipo.Informe): Boolean { Autopiloto.planesEquipo = mapOf("Bruma" to i); return Autopiloto.armaPorCambiar("Bruma") }
        assertFalse("sin plan", con(DirectorDeEquipo.Informe(null, emptyList())))
        assertFalse("un calzado", con(DirectorDeEquipo.Informe(plan(sandalias), emptyList())))
        assertTrue("un arma", con(DirectorDeEquipo.Informe(plan(alabarda), emptyList())))
        assertTrue("un arma en el mismo viaje", con(DirectorDeEquipo.Informe(plan(sandalias, alabarda), emptyList())))
        assertTrue("un arma que se refina en la mochila", con(DirectorDeEquipo.Informe(null, emptyList(), armaPorPreparar = ArmaQueCae.PorPreparar(3, alabarda, 7, 12.0))))
        // Cada uno con el suyo.
        assertTrue(Autopiloto.armaPorCambiar("Vesper"))
    }

    @Test fun `el informe dice primero la carta que tiene suelta y que espera`() {
        val b = d.builds.first { it.id == "cacador-dex" }
        val a = Acompanante(0).apply {
            nombre = "Bruma"; build = b; claseId = 11
            aplicar(Evento.Parametro("Nivel base", 50))
            mochila = listOf(EnMochila(1, 2401, 5, 1, 64L, 0), EnMochila(2, matyr, 6, 1, 0L, 0))
        }
        val linea = Registro.progresion(PersonajeAcompanante(a)).first { it.first == "Cartas" }.second
        assertTrue(linea, "Carta Matyr" in linea && "la tienes" in linea)
        assertTrue(linea, "espera a que lleve" in linea || "Sandalias [1]" in linea)
        // Con la pieza puesta, dice dónde va.
        a.mochila = listOf(EnMochila(1, sandalias, 5, 1, 64L, 0), EnMochila(2, matyr, 6, 1, 0L, 0))
        val con = Registro.progresion(PersonajeAcompanante(a)).first { it.first == "Cartas" }.second
        assertTrue(con, "Carta Matyr" in con && "la encajo sola" in con)
        assertEquals("no se registra: es de su build", emptySet<Int>(), setOf(matyr) - roidle.nucleo.Encaje.reservadas(b, 50, a.mochila, d).keys)
    }
}
