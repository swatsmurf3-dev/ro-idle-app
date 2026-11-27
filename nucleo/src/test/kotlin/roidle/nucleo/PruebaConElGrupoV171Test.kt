package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.171: el grupo caza junto la prueba de clase de un acompañante, como sus cursos del Eden. La app la pone en el piloto de la
 * principal como «grupo:ranura:prueba» (tipo «prueba-grupo») con el mapa que abre para todos; el acompañante la acepta y la
 * entrega él, y en el grupo también ataca y sigue curando.
 */
class PruebaConElGrupoV171Test {
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[{"mapa":"pay_fild04","rotulo":"Payon 04","nivelQueAbre":1,"nivelMedio":15,
        "monstros":[{"mobId":1031,"nome":"Poporing","drops":[]},{"mobId":1002,"nome":"Poring","drops":[]}]},
        {"mapa":"pay_fild09","rotulo":"Payon 09","nivelQueAbre":40,"nivelMedio":45,"monstros":[{"mobId":1031,"nome":"Poporing","drops":[]}]}]}""")))

    private fun prueba(objetivo: Objetivo) = Mision("grupo:2:prova-acolito", "Prova de Vocação (de SWATSKN)", "", "prueba-grupo", "em-andamento",
        true, false, true, false, 0, "", null, listOf(objetivo), emptyList())

    @Test fun `la prueba del acompañante se caza en el mapa que trae, ignorando a los demás`() {
        val m = prueba(Objetivo("o1", "Caçar 10 Poporing", 3, 10, "pay_fild04", "Payon 04", null, mob = 1031))
        val p = PilotoDeMisiones(); p.agregar(m.id); p.nivelPersonaje = 50
        val c = p.decidir(ListaDeMisiones(listOf(m), 1, 1), cat, null) as PasoPiloto.Cazar
        assertEquals("pay_fild04", c.mapa); assertEquals(listOf(1002), c.ignorar); assertEquals(m.id, c.mision)
    }

    @Test fun `sin un mapa que abra para todo el grupo espera, no la manda a uno que solo abre para la principal`() {
        val m = prueba(Objetivo("o1", "Caçar 10 Poporing", 0, 10, null, null, null, mob = 1031))
        val p = PilotoDeMisiones(); p.agregar(m.id); p.nivelPersonaje = 50
        val paso = p.decidir(ListaDeMisiones(listOf(m), 1, 1), cat, null)
        assertTrue(paso is PasoPiloto.Esperar, paso.toString())
        assertTrue("todo el grupo" in (paso as PasoPiloto.Esperar).texto, paso.texto)
    }

    @Test fun `cuando queda lista sale de la cola de la principal enseguida (la entrega el acompañante)`() {
        val p = PilotoDeMisiones(); p.agregar("grupo:2:prova-acolito")
        p.decidir(ListaDeMisiones(emptyList(), 1, 0), cat, null)
        assertFalse("grupo:2:prova-acolito" in p.cola, "una del grupo no espera el minuto de una lista a medias")
    }

    @Test fun `con el grupo cazando su prueba el de apoyo también ataca y sigue curando al grupo`() {
        val base = JSONObject("""{"postura":{"tipo":"ranged-buff"},"modoDeAtaque":"apenas-basico","skills":{"geral":[],"porMonstro":{}},"suporte":{"lista":[]}}""")
        val acolito = PerfilDeCombate("Apoyo", 4, 40, Atributos(10, 20, 20, 60, 30, 1), 2500, "Mace", mapOf(28 to 10, 34 to 5),
            apoyosDelJuego = mapOf(28 to ("cura" to true), 34 to ("buff" to true)))
        val c = ConfigDeRol.aplicar(base, acolito, Rol.APOYO_ATAQUE, true, false, null, false)
        assertEquals("ranged-buff-ataque", c.getJSONObject("postura").getString("tipo"))
        val lista = c.getJSONObject("suporte").getJSONArray("lista")
        val cura = (0 until lista.length()).map { lista.getJSONObject(it) }.first { it.getInt("skillId") == 28 }
        assertEquals("grupo", cura.getString("destino"), "la cura sigue yendo al grupo")
    }
}
