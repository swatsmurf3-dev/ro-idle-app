package roidle.nucleo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.362 (la revisión de errores, lo nuevo de `main`): el arma que la app le quitó hace poco para ponerle otra no vuelve en 24 horas, salvo que en
 * el mapa de ahora rinda mucho más ([RecienQuitadas], v1.356). El cálculo de EXP la frenaba, pero volvía por el otro camino, el del arma de la mochila
 * que «rinde igual o más en todo» que la puesta ([DirectorDeEquipo.armaSinPerder]): ese compara solo el ATQ y los bonos, no lo que da contra una raza,
 * un elemento o una habilidad. Volvía con su mejora de 0,1 y sin pasar por la media de sus mapas: con el Arco de Arquero orco puesto, el Arco del
 * Edén III, que el cálculo no le ponía, se lo ponía justo por estar recién quitado.
 */
class LaArmaQuitadaV362Test {
    private val d = DatosDelJuego.delRecurso()
    private var n = 0
    private fun p(id: Int, donde: Int, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde.toLong(), refino)
    private val EDEN_ARCO = 18106; private val ARCO_DE_CAZADOR = 1718; private val ORCO = 1734
    private val cazador = d.builds.first { it.id == "cacador-dex" }
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private val doble = listOf(d.habilidad(46, 10, "Disparo Doble")!!)
    /** GrinSluner (Cazador 93) con [armas] y su Flecha sagrada puesta. */
    private fun grin(vararg armas: EnMochila) = armas.toList() + listOf(p(15031, 16), p(2517, 4), p(2418, 64, 4), p(5124, 256), p(2243, 512), p(2262, 1),
        p(2610, 8), p(2613, 128), p(1772, 32768, cantidad = 3300))
    private fun cazadorCon(m: List<EnMochila>) = Luchador.armar(93, Atributos(1, 73, 28, 14, 92, 36), 6882, emptyMap(), m, d, "Hunter", sumarEquipo = true, nivelClase = 50)
    private fun plan(m: List<EnMochila>, mapa: String, quitada: (EnMochila) -> Boolean = { false }) =
        DirectorDeEquipo.evaluar("GrinSluner", cazadorCon(m), "Hunter", cazador, false, mapa, m, d, null, 330_000, 100_000, 10.0, 5, emptySet(), pocion, 1.0,
            doble, 676, recienQuitada = quitada).plan
    private val suNivel = BuildsQueVanJuntas.mapasDelNivel(93, d)
    private val delEden: (EnMochila) -> Boolean = { it.itemId == EDEN_ARCO }

    @Test fun `el arma recien quitada no vuelve por rendir igual o mas en todo`() {
        val m = grin(p(ARCO_DE_CAZADOR, 34), p(EDEN_ARCO, 0))
        // Donde el Arco del Edén III rinde algo más que el Arco de cazador, pero no mucho más.
        val algoMas = suNivel.filter { x -> plan(m, x)?.let { it.objeto.id == EDEN_ARCO && it.mejora < ArmaQueCae.MUCHO_AQUI } == true }
        assertTrue(algoMas.size >= 3, "$algoMas")
        for (x in algoMas) {
            val q = plan(m, x, delEden)
            assertTrue(q?.objeto?.id != EDEN_ARCO, "$x: ${q?.razon}")
        }
    }

    @Test fun `ni la que el calculo no pondria`() {
        val m = grin(p(ORCO, 34), p(EDEN_ARCO, 0))
        val noLaPone = suNivel.filter { x -> plan(m, x)?.objeto?.id != EDEN_ARCO }
        assertTrue(noLaPone.size >= 3, "$noLaPone")
        for (x in noLaPone) {
            val q = plan(m, x, delEden)
            assertTrue(q?.objeto?.id != EDEN_ARCO, "$x: ${q?.razon}")
        }
    }

    @Test fun `donde rinde mucho mas, vuelve`() {
        val m = grin(p(ORCO, 34), p(EDEN_ARCO, 0))
        val mucho = suNivel.filter { x -> plan(m, x)?.let { it.objeto.id == EDEN_ARCO && it.mejora >= ArmaQueCae.MUCHO_AQUI } == true }
        assertTrue(mucho.isNotEmpty())
        for (x in mucho) assertEquals(EDEN_ARCO, plan(m, x, delEden)?.objeto?.id, x)
    }
}
