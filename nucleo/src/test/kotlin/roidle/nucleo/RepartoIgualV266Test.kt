package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.266: con la EXP repartida, todos los que dividen reciben la misma parte, sea cual sea su nivel (el juego, en la ventana del grupo:
 * «Todos no grupo recebem a mesma parte da XP»). Antes el cálculo del grupo le contaba a cada uno su nivel contra el del monstruo: el
 * Sacerdote con 3 niveles menos (más cerca del nivel de los monstruos) salía con más EXP que los que pegaban.
 */
class RepartoIgualV266Test {
    private val datos = DatosDelJuego.delRecurso()
    private val cazador = Luchador.armar(54, Atributos(52, 10, 30, 1, 30, 1), 2155, emptyMap(),
        listOf(EnMochila(1, 1116, 5, 1, 34, 0), EnMochila(2, 2307, 4, 1, 16, 0)), datos)
    private val bailarina = Luchador.armar(54, Atributos(50, 30, 15, 1, 25, 1), 1885, emptyMap(),
        listOf(EnMochila(1, 1354, 5, 1, 34, 0), EnMochila(2, 2307, 4, 1, 16, 0)), datos)
    private val sacerdote = Luchador.armar(51, Atributos(1, 1, 37, 58, 24, 1), 1460, emptyMap(), listOf(EnMochila(1, 1501, 5, 1, 2, 0)), datos)

    /** La tabla de la diferencia de nivel que manda el servidor: con los monstruos más abajo que tú, cada vez menos EXP. */
    private val catalogo = Catalogo(emptyList(), -20, (-20..20).map { d -> when { d >= -2 -> 100; d >= -5 -> 90; d >= -8 -> 80; else -> 70 } },
        emptyMap(), null, null)

    @Test fun `con la EXP repartida los tres reciben la misma parte aunque el Sacerdote tenga menos nivel`() {
        // Baba Yaga (49), Ermitaño Salvaje (46) y Viento de la Colina (45): a los de 54 les dan menos que al de 51.
        val soloCazador = assertNotNull(MotorDeCaza.rendimiento("mosk_dun03", cazador, datos, catalogo)).peleas.associate { it.monstruo.id to it.exp }
        val soloSacerdote = assertNotNull(MotorDeCaza.rendimiento("mosk_dun03", sacerdote, datos, catalogo)).peleas.associate { it.monstruo.id to it.exp }
        assertTrue(soloCazador.all { (id, e) -> e < soloSacerdote.getValue(id) }, "$soloCazador contra $soloSacerdote")

        val g = assertNotNull(CazaEnGrupo.rendimiento("mosk_dun03", listOf(CazaEnGrupo.Miembro("Kasiion", cazador, tanque = true),
            CazaEnGrupo.Miembro("Zorroion", bailarina), CazaEnGrupo.Miembro("Kaeveel", sacerdote, ataca = false)), datos, catalogo, true))
        assertTrue(g.repartida)
        assertEquals(setOf("Kasiion", "Zorroion", "Kaeveel"), g.expHora.keys)
        val parte = g.expHora.getValue("Kasiion")
        assertTrue(parte > 0)
        for ((n, e) in g.expHora) assertEquals(parte, e, 1e-6, n)
    }

    @Test fun `sin la EXP repartida cada uno sigue con lo suyo y el que solo apoya no gana`() {
        val g = assertNotNull(CazaEnGrupo.rendimiento("mosk_dun03", listOf(CazaEnGrupo.Miembro("Kasiion", cazador, tanque = true),
            CazaEnGrupo.Miembro("Zorroion", bailarina), CazaEnGrupo.Miembro("Kaeveel", sacerdote, ataca = false)), datos, catalogo, false))
        assertTrue(!g.repartida)
        assertEquals(0.0, g.expHora.getValue("Kaeveel"), 1e-9)
        assertTrue(g.expHora.getValue("Kasiion") > 0 && g.expHora.getValue("Zorroion") > 0)
    }
}
