package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.170: el acompañante de apoyo hace su prueba de cambio de clase solo, con un papel que ataca. En el grupo un Acólito o
 * Sacerdote (o uno marcado «solo apoyo») solo cura y da buffs: con esa config iba a su prueba y nunca mataba a los de la prueba.
 */
class PruebaDelApoyoV170Test {
    /** Acólito de apoyo (INT alta y Curar), como SWATSKN. */
    private fun acolito(soloApoyo: Boolean) = PerfilDeCombate("Apoyo", 4, 40, Atributos(10, 20, 20, 60, 30, 1), 2500, "Mace", mapOf(28 to 10, 34 to 5),
        soloApoyo = soloApoyo)
    private val companero = PerfilDeCombate("Pega", 7, 40, Atributos(70, 30, 40, 1, 40, 1), 4000, "2hSword", emptyMap())

    @Test fun `en el grupo solo apoya, y en su prueba (solo y sin la marca) ataca`() {
        // En el grupo: solo apoyo (con o sin la marca).
        assertEquals(Rol.APOYO, DecisorDeRoles.asignar(listOf(companero, acolito(soloApoyo = false))).getValue("Apoyo").rol)
        assertEquals(Rol.APOYO, DecisorDeRoles.asignar(listOf(companero, acolito(soloApoyo = true))).getValue("Apoyo").rol)
        // Marcado «solo apoyo», ni solo ataca: por eso en su prueba la app lo calcula sin la marca.
        assertEquals(Rol.APOYO, DecisorDeRoles.asignar(listOf(acolito(soloApoyo = true))).getValue("Apoyo").rol)
        // En su prueba: solo y sin la marca, apoya y ataca.
        val r = DecisorDeRoles.asignar(listOf(acolito(soloApoyo = false))).getValue("Apoyo")
        assertEquals(Rol.APOYO_ATAQUE, r.rol, r.razon)
    }

    @Test fun `con el papel de su prueba su bot ataca y se cura a si mismo`() {
        val base = JSONObject("""{"postura":{"tipo":"ranged-buff"},"modoDeAtaque":"apenas-basico","skills":{"geral":[],"porMonstro":{}},"suporte":{"lista":[]}}""")
        val p = acolito(soloApoyo = false).copy(apoyosDelJuego = mapOf(28 to ("cura" to true), 34 to ("buff" to true)))
        val c = ConfigDeRol.aplicar(base, p, Rol.APOYO_ATAQUE, false, false, null, false)
        // Postura de apoyo y ataque (la de solo apoyo no ataca nunca).
        assertEquals("ranged-buff-ataque", c.getJSONObject("postura").getString("tipo"))
        val cura = (0 until c.getJSONObject("suporte").getJSONArray("lista").length()).map { c.getJSONObject("suporte").getJSONArray("lista").getJSONObject(it) }
            .first { it.getInt("skillId") == 28 }
        assertEquals("eu", cura.getString("destino"))
        // Con solo apoyo, en cambio, no ataca.
        val apoyo = ConfigDeRol.aplicar(base, p, Rol.APOYO, true, false, null, false)
        assertTrue(apoyo.getJSONObject("postura").getString("tipo") == "ranged-buff" && EditarConfig.modo(apoyo) == "apenas-basico")
    }
}
