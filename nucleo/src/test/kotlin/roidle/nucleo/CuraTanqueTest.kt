package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CuraTanqueTest {
    @Test fun conTanqueSeCuraAntes() {
        assertEquals(80, ConfigDeRol.limiarDeCura(Rol.APOYO, true)); assertEquals(70, ConfigDeRol.limiarDeCura(Rol.APOYO_ATAQUE, true))
        assertEquals(50, ConfigDeRol.limiarDeCura(Rol.APOYO_ATAQUE, false))
    }

    @Test fun elTanqueBebeAl50ConTodasLasDeSuMochila() {
        val c = org.json.JSONObject("""{"sobrevivencia":{"pocoesHp":{"auto":true,"itens":[501],"abaixoDe":30}}}""")
        val r = ConfigDeRol.pociones(c, Rol.TANQUE, true, listOf(502, 501, 909))!!
        assertEquals(listOf(501, 502) to 50, EditarConfig.pocionesDe(r, "pocoesHp"))
        assertNull(ConfigDeRol.pociones(r, Rol.TANQUE, true, listOf(502, 501)))
    }

    @Test fun sinPocionesNoToca() { assertNull(ConfigDeRol.pociones(org.json.JSONObject(), Rol.TANQUE, true, listOf(909))) }
}

class SacerdoteEnGrupoTest {
    private fun p(n: String, clase: Int, a: Atributos, hab: Map<Int, Int> = emptyMap()) = PerfilDeCombate(n, clase, 40, a, 2000, "Mace", hab)

    @Test fun elSacerdoteDeBatallaEnGrupoSoloApoya() {
        val cura = p("Cura", 8, Atributos(70, 30, 30, 30, 40, 1), mapOf(28 to 10))
        val tanque = p("Tanque", 1, Atributos(40, 10, 70, 1, 20, 1))
        val r = DecisorDeRoles.asignar(listOf(tanque, cura))
        assertEquals(Rol.APOYO, r["Cura"]!!.rol)
        val cfg = ConfigDeRol.aplicar(org.json.JSONObject(), cura, Rol.APOYO, enGrupo = true, hayTanque = true, plan = null, mapaConNoMuertos = false)
        assertEquals("ranged-buff", cfg.getJSONObject("postura").getString("tipo"))
        val curar = (0 until cfg.getJSONObject("suporte").getJSONArray("lista").length()).map { cfg.getJSONObject("suporte").getJSONArray("lista").getJSONObject(it) }.first { it.getInt("skillId") == 28 }
        assertEquals("grupo", curar.getString("destino")); assertEquals(80, curar.getInt("limiar"))
    }

    @Test fun dosSacerdotesUnoPega() {
        val a = p("A", 8, Atributos(70, 30, 30, 30, 40, 1), mapOf(28 to 10)); val b = p("B", 8, Atributos(10, 30, 30, 80, 40, 1), mapOf(28 to 10))
        val r = DecisorDeRoles.asignar(listOf(a, b))
        assertEquals(1, r.values.count { it.rol == Rol.APOYO_ATAQUE })
    }
}
