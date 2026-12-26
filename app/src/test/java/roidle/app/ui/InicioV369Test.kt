package roidle.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.369 · Inicio y los hallazgos (Angel: «en la ventana principal saber qué y qué hace cada grupo en específico, no solo lo de 1 grupo» y «saber
 * perfectamente si cayó un equipo o objeto raro o útil al personaje»): cómo se reparten tus cuentas en las tarjetas de Inicio, de dónde sale lo que
 * hace cada una, y los filtros y las cuentas de los hallazgos.
 */
class InicioV369Test {
    private val vista = Demo.vista()

    /** Un grupo y una sola: dos tarjetas, la del grupo con lo que hace (lo de su líder) y la de la que juega sola, sin nada (está parada). */
    @Test
    fun unaTarjetaPorGrupoYPorCuentaSola() {
        val us = unidadesDe(vista)
        assertEquals(listOf(listOf("Arkan", "Bruma", "Lumen"), listOf("Vesper")), us.map { u -> u.personajes.map { it.nombre } })
        assertFalse(us[0].sola)
        assertEquals(Demo.ahoraDeArkan, us[0].ahora)
        assertTrue(us[1].sola)
        assertEquals("Sola", us[1].titulo)
        assertNull(us[1].ahora)
    }

    /** Dos grupos: cada tarjeta con lo de quien la lleva; las que juegan solas, una tarjeta cada una (cada una va a su mapa). */
    @Test
    fun cadaTarjetaConLoDeQuienLaLleva() {
        val dos = vista.copy(ahoras = mapOf("p" to Demo.ahoraDeArkan, "a2" to Demo.ahoraDeLumen), personajes = vista.personajes.map { p ->
            when (p.clave) {
                "a2" -> p.copy(grupo = 2, lider = true)
                "a1" -> p.copy(grupo = 2)
                else -> p
            }
        })
        val us = unidadesDe(dos)
        assertEquals(listOf(listOf("Arkan", "Bruma"), listOf("Vesper", "Lumen")), us.map { u -> u.personajes.map { it.nombre } })
        assertEquals(listOf(Demo.ahoraDeArkan, Demo.ahoraDeLumen), us.map { it.ahora })
        val solas = vista.copy(ahoras = mapOf("a0" to Demo.ahoraDeLumen), personajes = vista.personajes.map { it.copy(grupo = TusGruposVista.SOLA) })
        val cadaUna = unidadesDe(solas)
        assertEquals(4, cadaUna.size)
        assertTrue(cadaUna.all { it.sola && it.personajes.size == 1 })
        assertEquals(listOf(null, Demo.ahoraDeLumen, null, null), cadaUna.map { it.ahora })
    }

    /** Sin lo de cada una (una vista de antes), lo del autopiloto va a la tarjeta donde está su cuenta, y no a las demás. */
    @Test
    fun sinLoDeCadaUnaLoDelAutopilotoVaConSuCuenta() {
        val us = unidadesDe(vista.copy(ahoras = emptyMap()))
        assertEquals(Demo.ahoraDeArkan, us[0].ahora)
        assertNull(us[1].ahora)
        // Con lo de cada una, lo del autopiloto no se repite en otra tarjeta.
        assertNull(unidadesDe(vista.copy(ahoras = mapOf("a1" to Demo.ahoraDeLumen)))[0].ahora)
    }

    /** Los filtros: «Útiles» son los destacados (le sirve, lo lleva puesto o trae runa Legendaria); los demás, por tipo. */
    @Test
    fun losFiltrosDeLosHallazgos() {
        val hs = Demo.hallazgos
        fun con(f: Int) = hs.filter { pasaFiltroDeHallazgos(f, it) }.map { it.clave }
        assertEquals(hs.map { it.clave }, con(0))
        assertEquals(listOf("h1", "h2", "h5"), con(1))
        assertEquals(listOf("h2", "h4", "h5", "h7"), con(2))
        assertEquals(listOf("h1", "h6"), con(3))
        assertEquals(listOf("h3"), con(4))
        assertEquals(FILTROS_DE_HALLAZGOS.size, 5)
    }

    @Test
    fun cuantosDeCadaTipo() {
        assertEquals("4 de equipo · 2 cartas · 1 objeto raro", cuentaDeHallazgos(Demo.hallazgos))
        assertEquals("1 carta", cuentaDeHallazgos(Demo.hallazgos.filter { it.clave == "h1" }))
        assertEquals("", cuentaDeHallazgos(emptyList()))
        assertEquals(listOf("h1", "h2", "h3", "h4", "h5"), Demo.hallazgos.filter { it.hoy }.map { it.clave })
    }

    /** Lo que se abre desde Inicio: los hallazgos de todos, o el registro (de uno o de todos), sin los filtros de la vez anterior. */
    @Test
    fun deInicioAActividad() {
        val nav = EstadoNav()
        assertEquals(VistaActividad.HALLAZGOS, nav.vistaActividad)
        nav.quienActividad = "Bruma"; nav.filtroHallazgos = 3; nav.tipoActividad = 2
        nav.verRegistro("Vesper")
        assertEquals(Triple(Pestana.ACTIVIDAD, VistaActividad.REGISTRO, "Vesper"), Triple(nav.pestana, nav.vistaActividad, nav.quienActividad))
        assertEquals(0, nav.tipoActividad)
        nav.verHallazgos()
        assertEquals(Triple(Pestana.ACTIVIDAD, VistaActividad.HALLAZGOS, null), Triple(nav.pestana, nav.vistaActividad, nav.quienActividad))
        assertEquals(0, nav.filtroHallazgos)
        assertEquals("Inicio", Pestana.GRUPO.texto)
    }
}
