package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.nucleo.EnMochila

/** v1.337: el equipo puesto de cada personaje en el informe que se comparte, y hasta dónde refina sola según lo que elegiste y sus cartas. */
class RefinoYEquipoV337Test {
    @get:Rule val tmp = TemporaryFolder()
    private val cabra = 4150
    private val cota = EnMochila(3, 2314, 5, 1, 16L, 5, listOf(cabra))

    @Before @After fun deCero() { Registro.mochila = emptyList(); Acompanantes.lista.clear() }

    private fun nombre(id: Int) = Registro.datos.objeto(id)!!.nombre

    @Test fun `el informe trae el equipo de la principal y de cada acompanante`() {
        assertFalse("Equipo puesto" in Registro.todo())
        Registro.mochila = listOf(EnMochila(1, 1119, 4, 1, 2L, 7), cota, EnMochila(4, 985, 3, 6, 0L, 0))
        Acompanantes.lista += Acompanante(0).apply { nombre = "Lumen"; mochila = listOf(EnMochila(1, 1907, 4, 1, 2L, 8)) }
        for (detallado in listOf(false, true)) {
            val lineas = Registro.todo(detallado).lines()
            val l = lineas.filter { it.startsWith("Equipo puesto · ") }
            assertEquals(lineas.toString(), 2, l.size)
            assertTrue(l[0], "Arma: ${nombre(1119)} +7 [1 encaje libre]" in l[0] && "Armadura: ${nombre(2314)} +5 [${nombre(cabra)}] (desde +6, la ${nombre(cabra)} pierde su bono)" in l[0])
            assertTrue(l[0], "el refino suma ATQ +35" in l[0])
            assertTrue(l[1], l[1].startsWith("Equipo puesto · Arma: ${nombre(1907)} +8 · vacío: Escudo, Armadura"))
            // Cada una, en su cuenta.
            assertTrue(lineas.indexOf(l[0]) < lineas.indexOfFirst { "Lumen" in it && it.startsWith("──") } && lineas.indexOfFirst { "Lumen" in it && it.startsWith("──") } < lineas.indexOf(l[1]))
        }
    }

    @Test fun `la carta pone el limite si no elegiste tu, y lo que elegiste manda`() {
        val c = AlmacenesEnArchivos(tmp.root)
        assertEquals(5, Preferencias.hastaQueRefino(c, "Eva", cota))
        assertEquals(Int.MAX_VALUE, Preferencias.hastaQueRefino(c, "Eva", cota.copy(cartas = emptyList())))
        Preferencias.guardarLimiteRefino(c, "Eva", cota.itemId, 10)
        assertEquals(10, Preferencias.hastaQueRefino(c, "Eva", cota))
        Preferencias.guardarLimiteRefino(c, "Eva", cota.itemId, 4)
        assertEquals(4, Preferencias.hastaQueRefino(c, "Eva", cota))
        // Solo para ese personaje.
        assertEquals(5, Preferencias.hastaQueRefino(c, "Ana", cota))
    }
}
