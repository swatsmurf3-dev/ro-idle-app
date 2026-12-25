package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.356 (Angel, con la v307: «el manto de vali ya le cayó a GrinSluner desde hace rato y siguen cazando buscando ese item»): la salida se vuelve a
 * elegir en cuanto le cae a su dueño una de las piezas que busca, no a los 15 minutos.
 */
class PiezasBuscadasV356Test {
    private val d = DatosDelJuego.delRecurso()
    private val MANTO = 2517
    private val CORREA = 2618
    private val yo = Luchador.armar(93, Atributos(1, 73, 28, 14, 92, 36), 6882, emptyMap(), emptyList(), d, "Hunter")
    private var n = 0
    private fun lleva(id: Int, puesto: Long = 0L) = EnMochila(++n, id, 5, 1, puesto, 0)
    private fun quien(nombre: String, vararg m: EnMochila) = PlanDeFarmeo.Integrante(nombre, yo, "Hunter", null, m.toList())
    private fun pieza(quien: String, id: Int) = PlanDeFarmeo.Pieza(quien, id, d.objeto(id)!!.nombre)

    @Test fun `en cuanto le cae a su dueno`() {
        val antes = listOf(quien("GrinSluner", lleva(2571, 4)), quien("MordeSlime", lleva(MANTO, 4)))
        val b = PiezasBuscadas(listOf(pieza("GrinSluner", MANTO)), antes)
        val ahora = antes.associate { it.nombre to it.mochila }.toMutableMap()
        assertTrue(b.cayeron { ahora[it] }.isEmpty(), "todavía no cayó: MordeSlime ya lo tenía")
        // Le toca a quien no la buscaba: sigue.
        ahora["MordeSlime"] = ahora.getValue("MordeSlime") + lleva(MANTO)
        assertTrue(b.cayeron { ahora[it] }.isEmpty())
        // Le cae al suyo: en la mochila o ya puesta.
        ahora["GrinSluner"] = ahora.getValue("GrinSluner") + lleva(MANTO)
        assertEquals("Manto de Vali ya le cayó a GrinSluner: elijo qué buscar ahora.", PiezasBuscadas.texto(b.cayeron { ahora[it] }))
        ahora["GrinSluner"] = listOf(lleva(MANTO, 4))
        assertEquals(1, b.cayeron { ahora[it] }.size)
    }

    @Test fun `el segundo accesorio cuenta aunque ya tenga uno`() {
        val draus = quien("Draus", lleva(CORREA, 8))
        val b = PiezasBuscadas(listOf(pieza("Draus", CORREA)), listOf(draus))
        assertTrue(b.cayeron { draus.mochila }.isEmpty())
        assertEquals(1, b.cayeron { draus.mochila + lleva(CORREA) }.size)
    }

    @Test fun `sin su mochila no se sabe`() {
        val b = PiezasBuscadas(listOf(pieza("GrinSluner", MANTO), pieza("Otro", MANTO)), listOf(quien("GrinSluner")))
        assertTrue(b.cayeron { null }.isEmpty())
        assertTrue(b.cayeron { emptyList() }.isEmpty())
        // Elegida mientras entraba (la mochila sin llegar): al llegar con la pieza, se elige otra vez y sale de la lista.
        assertEquals(listOf("GrinSluner"), b.cayeron { listOf(lleva(MANTO, 4)) }.map { it.quien })
    }
}
