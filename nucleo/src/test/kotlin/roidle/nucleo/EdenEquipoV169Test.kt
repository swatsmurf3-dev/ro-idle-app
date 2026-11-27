package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.169: el equipo del Eden de un curso más alto se pone. Las Botas Valhalla de Iniciante, Intermedias y Avanzadas son DEF 2 las
 * tres y solo cambia la regeneración de HP y SP; la app no la leía, las veía iguales y nunca se ponía las de un curso más alto.
 */
class EdenEquipoV169Test {
    private val datos = DatosDelJuego.delRecurso()
    private val tyr = datos.builds.first { it.id == "cavaleiro-tyr" }

    private fun ponerse(nivel: Int, mochila: List<EnMochila>) =
        DeLaMochila.siguiente(tyr, nivel, "Swordman", mochila, datos, 1_000_000, 250_000, false, null, "") { _, _ -> false }

    @Test fun `el catalogo trae la regeneracion, los atributos y el dano neutro del equipo del Eden`() {
        assertEquals(mapOf("hpreg%" to 12, "spreg%" to 4), datos.objeto(2457)!!.bonus)
        assertEquals(10, datos.objeto(2560)!!.bonus["neutro%"])
        val armadura = datos.objeto(15031)!!.bonus
        assertTrue(armadura["for"] == 1 && armadura["int"] == 1 && armadura["des"] == 1, armadura.toString())
        assertTrue("regeneración de HP" in EquipoDeBuild.bonosTexto(datos.objeto(2458)), EquipoDeBuild.bonosTexto(datos.objeto(2458)))
    }

    @Test fun `las botas de un curso mas alto rinden mas que las de antes`() {
        val v = listOf(2456, 2457, 2458, 2473).map { EquipoDeBuild.valor(datos.objeto(it)) }
        assertTrue(v.zipWithNext().all { (a, b) -> b > a + 0.01 }, v.toString())
    }

    @Test fun `con las de Iniciante puestas se pone las Botas Intermedias, y las Avanzadas cuando le da el nivel`() {
        val mochila = listOf(EnMochila(1, 2456, 5, 1, 64L, 0), EnMochila(2, 2457, 5, 1, 0L, 0), EnMochila(3, 2458, 5, 1, 0L, 0))
        // Nivel 20: las Intermedias piden 26.
        assertNull(ponerse(20, mochila))
        // Nivel 30: las Intermedias (las Avanzadas piden 40).
        assertEquals(2457, assertNotNull(ponerse(30, mochila)).objeto)
        // Nivel 45: las Avanzadas.
        assertEquals(2458, assertNotNull(ponerse(45, mochila)).objeto)
    }

    @Test fun `el uniforme Avanzado reemplaza al Intermedio desde el nivel 40`() {
        val mochila = listOf(EnMochila(1, 15010, 5, 1, 16L, 0), EnMochila(2, 15011, 5, 1, 0L, 0), EnMochila(3, 15009, 5, 1, 0L, 0))
        assertNull(ponerse(35, mochila))
        assertEquals(15011, assertNotNull(ponerse(40, mochila)).objeto)
    }

    @Test fun `la Capa Valhalla reemplaza a la capa de la tienda`() {
        val capa = tyr.equipoEn(20)!!.piezas.first { it.ranura == RanuraDeBuild.CAPA }.item
        val mochila = listOf(EnMochila(1, capa, 5, 1, 4L, 0), EnMochila(2, 2560, 5, 1, 0L, 0))
        assertEquals(2560, assertNotNull(ponerse(20, mochila)).objeto)
    }
}
