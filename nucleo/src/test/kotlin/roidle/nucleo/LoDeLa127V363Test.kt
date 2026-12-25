package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v1.363 (juego 1.2.7): las piezas con runas que el NPC ya no compra y los monstruos a los que el bot «solo contraataca». */
class LoDeLa127V363Test {
    private fun runas(vararg rarezas: Int) = rarezas.map { Runa(3, 1, it) }

    private fun mochila() = Mochila().apply {
        poner(listOf(EnMochila(2, 2301, 5, 1, 0, 0, runas = runas(3)), EnMochila(3, 2301, 5, 1, 0, 0, runas = runas(0, 0, 0, 0)),
            EnMochila(4, 2301, 5, 1, 0, 0, runas = runas(2, 1, 0)), EnMochila(5, 2301, 5, 1, 0, 0)))
        recogido(6, 2301, 1, 5, 0, runas = runas(0, 3))
    }

    private fun Mochila.protegidas() = todo().filter { it.protegidaDelNpc }.map { it.indice }

    private fun travas(regras: String) = """{"v":1,"travados":[],"protegidos":[909]$regras}"""

    @Test fun `con runa legendaria o cuatro runas la pieza queda protegida hasta que el jugador apaga la proteccion`() {
        val m = mochila()
        assertEquals(listOf(2, 3, 6), m.protegidas())
        assertTrue(m.reglasDeRuna(Runas.proteccionesDe(travas(""","regrasDeRuna":["quatro"]"""))!!))
        assertEquals(listOf(3), m.protegidas())
        assertFalse(m.reglasDeRuna(setOf("quatro")), "sin cambios no se avisa")
        assertTrue(m.reglasDeRuna(Runas.proteccionesDe(travas(""","regrasDeRuna":[]"""))!!))
        assertEquals(emptyList(), m.protegidas())
        assertTrue(m.reglasDeRuna(Runas.PROTECCIONES))
        assertEquals(listOf(2, 3, 6), m.protegidas())
    }

    @Test fun `un paquete que no habla de runas no cambia las protecciones`() {
        assertNull(Runas.proteccionesDe(travas("")))
        assertNull(Runas.proteccionesDe("""{"v":1,"tipo":"recompra","regrasDeRuna":[]}"""))
        assertNull(Runas.proteccionesDe("no es json"))
    }

    @Test fun `solo contraataca vale para los que siguen ignorados`() {
        val c = JSONObject().put("especiesVetadas", JSONArray(listOf(1002, 1063))).put("especiesSoRevide", JSONArray(listOf(1002, 1063)))
        val una = EditarConfig.evitar(c, listOf(1063, 1113))
        assertEquals("[1063]", una.getJSONArray("especiesSoRevide").toString())
        assertEquals(listOf(1063, 1113), EditarConfig.evitadosDe(una))
        assertFalse(EditarConfig.evitar(c, emptyList()).has("especiesSoRevide"))
        assertFalse(EditarConfig.evitar(JSONObject(), listOf(1002)).has("especiesSoRevide"))
        assertEquals(2, c.getJSONArray("especiesSoRevide").length(), "la de antes no se toca")
    }
}
