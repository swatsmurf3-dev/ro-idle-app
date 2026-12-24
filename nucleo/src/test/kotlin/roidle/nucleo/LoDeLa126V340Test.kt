package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** v1.340 (juego 1.2.6): lo que el menú del bot trae nuevo no se pierde al escribir la app la configuración, y Estin contra cualquier tamaño. */
class LoDeLa126V340Test {
    private fun perfil() = PerfilDeCombate("Prueba", 8, 90, Atributos(1, 30, 40, 80, 60, 1), 6000, "Mace", mapOf(28 to 3),
        mapOf(28 to ("cura" to true)), mapOf(28 to "Curar"),
        delJuego = mapOf(28 to SkillDelBot(28, "AL_HEAL", "Curar", 3, false, "cura", true, false)))

    private fun conAntes(cambio: (JSONObject) -> Unit): JSONObject {
        val p = perfil()
        val primera = ConfigDeRol.aplicar(JSONObject(), p, Rol.APOYO, false, false, null, false)
        curar(primera).let(cambio)
        primera.put("skills", (primera.optJSONObject("skills") ?: JSONObject()).put("porSkill", JSONObject().put("28",
            JSONObject().put("condicoes", JSONObject().put("racas", JSONArray().put("morto-vivo"))))))
        return ConfigDeRol.aplicar(primera, p, Rol.APOYO, false, false, null, false)
    }

    private fun curar(c: JSONObject): JSONObject = assertNotNull(c.getJSONObject("suporte").getJSONArray("lista").let { a ->
        (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.getInt("skillId") == 28 && it.getString("gatilho") == "hp" } })

    @Test fun `Alternar golpe y Curar se queda si lo marcaste y la app no lo marca sola`() {
        assertTrue(curar(conAntes { it.put("intercalarGolpe", true) }).getBoolean("intercalarGolpe"))
        assertFalse(curar(conAntes { }).has("intercalarGolpe"))
    }

    @Test fun `las condiciones por habilidad se quedan`() {
        val c = conAntes { }
        assertEquals("morto-vivo", c.getJSONObject("skills").getJSONObject("porSkill").getJSONObject("28").getJSONObject("condicoes")
            .getJSONArray("racas").getString(0))
    }

    @Test fun `Estin pega a los medianos y grandes como Estun`() {
        val estin = assertNotNull(DatosDelJuego.delRecurso().habilidad(467, 7, "Soul_Linker"))
        assertEquals(listOf(70, 35, 35), assertNotNull(estin.sumas).porTamano)
    }
}
