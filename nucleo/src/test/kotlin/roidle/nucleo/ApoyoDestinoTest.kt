package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A quién se da cada apoyo lo decide el juego (como el cliente): un destino inválido hacía rechazar la config entera. */
class ApoyoDestinoTest {
    private fun sacerdote(habilidades: Map<Int, Int>, juego: Map<Int, Pair<String, Boolean>>, soloGrupo: Set<Int> = emptySet()) =
        PerfilDeCombate("Cura", 8, 60, Atributos(1, 20, 30, 80, 30, 1), 2000, "Mace", habilidades, juego, soloGrupo = soloGrupo)

    @Test fun siElJuegoNoLaDejaIrAlGrupoVaAlPersonaje() {
        // Angelus: la tabla propia dice «grupo», pero el juego la anuncia sin grupo.
        val p = sacerdote(mapOf(33 to 10, 28 to 10), mapOf(33 to ("buff" to false), 28 to ("cura" to true)))
        val l = ConfigDeRol.apoyos(p, Rol.APOYO, enGrupo = true, hayTanque = false).associateBy { it.getInt("skillId") }
        assertEquals("eu", l[33]!!.getString("destino"))
        assertEquals("grupo", l[28]!!.getString("destino"))
        // Si el juego no dice nada de la habilidad, manda la tabla propia (como antes).
        val sinDatos = sacerdote(mapOf(33 to 10), emptyMap())
        assertEquals("grupo", ConfigDeRol.apoyos(sinDatos, Rol.APOYO, true, false).single().getString("destino"))
    }

    @Test fun laQueSoloVaAOtroDelGrupoNoSePoneSinGrupo() {
        val p = sacerdote(mapOf(67 to 3), mapOf(67 to ("buff" to true)), soloGrupo = setOf(67))
        assertEquals("grupo", ConfigDeRol.apoyos(p, Rol.APOYO, enGrupo = true, hayTanque = false).single().getString("destino"))
        assertTrue(ConfigDeRol.apoyos(p, Rol.APOYO_ATAQUE, enGrupo = false, hayTanque = false).none { it.getInt("skillId") == 67 })
    }

    @Test fun leeSoGrupoDelBot() {
        val e = EstadoBot.leer("""{"tipo":"status","skills":[{"skillId":67,"nome":"Suffragium","aprendido":3,"suporte":"buff","soGrupo":true},
            {"skillId":28,"nome":"Curar","aprendido":10,"suporte":"cura","alcancaGrupo":true},{"skillId":33,"nome":"Angelus","aprendido":5,"suporte":"buff"}]}""")!!
        val s = e.skills!!.associateBy { it.id }
        assertTrue(s[67]!!.soloGrupo && s[67]!!.alGrupo)
        assertTrue(!s[28]!!.soloGrupo && s[28]!!.alGrupo)
        assertFalse(s[33]!!.alGrupo)
    }

    @Test fun unDestinoRechazadoSeCambiaAlPersonajeEnVezDeBloquearTodo() {
        val c = JSONObject("""{"modoDeAtaque":"skills-e-basico","skills":{"geral":[{"skillId":5}]},
            "suporte":{"lista":[{"skillId":33,"destino":"grupo","gatilho":"manter"},{"skillId":28,"destino":"grupo","gatilho":"hp","limiar":70}]}}""")
        val r = RechazosConfig()
        assertEquals(listOf(33), r.aprender(c, listOf("suporte.lista[0] · destino não permitido para esta habilidade")))
        val n = r.limpiar(c)
        val l = n.getJSONObject("suporte").getJSONArray("lista")
        assertEquals(2, l.length())
        assertEquals("eu", l.getJSONObject(0).getString("destino"))
        assertEquals("grupo", l.getJSONObject(1).getString("destino"))
        assertEquals(listOf(5), EditarConfig.skillsDe(n))
        // Lo ya aprendido no se vuelve a contar; un error de nivel sigue sin quitar la habilidad.
        assertEquals(emptyList(), r.aprender(c, listOf("suporte.lista[0] · destino não permitido para esta habilidade")))
        assertEquals(emptyList(), r.aprender(c, listOf("suporte.lista[1] · nível inválido")))
    }
}
