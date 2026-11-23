package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BuffsTest {
    private fun l(agi: Int = 30, dex: Int = 30, str: Int = 50, arma: String = "1hSword", vit: Int = 30) = Luchador(
        nivel = 50, atributos = Atributos(str, agi, vit, 10, dex, 10), hpMax = 3000, atkStatus = 100, atkArma = 100, atkRefino = 0,
        armaTipo = arma, armaNivel = 2, defEquipo = 20, defVit = vit, hit = 80, flee = 80, criticoPct = 4.0, amotionMs = 500,
        aDistancia = false, fuente = "servidor")

    @Test fun bendicionYAgilidadDelSacerdoteAlCaballero() {
        val sacerdote = Buffs.Persona("Cura", l(), mapOf(34 to Buffs.Dado(10, true), 29 to Buffs.Dado(10, true), 73 to Buffs.Dado(10, true)), emptyMap(), false)
        val caballero = Buffs.Persona("Tanque", l(), emptyMap(), emptyMap(), true)
        val r = Buffs.deGrupo(listOf(sacerdote, caballero))
        val t = r.getValue("Tanque")
        assertEquals(60, t.atributos.str); assertEquals(42, t.atributos.agi); assertEquals(40, t.atributos.dex)
        assertEquals(90, t.hit); assertEquals(92, t.flee)
        assertTrue(t.amotionMs < 500); assertTrue(t.atkStatus > 100); assertTrue(t.curaExtraSeg > 0)
        // El sacerdote no se suma de nuevo lo que ya se da a sí mismo.
        assertEquals(l().atributos, r.getValue("Cura").atributos)
    }

    @Test fun noCuentaDosVecesUnBuffYaPuesto() {
        val yo = l(str = 60) // el servidor ya muestra STR con Bendición 10 puesta
        val r = Buffs.propios(yo, mapOf(34 to Buffs.Dado(10, true)), mapOf(10 to 10))
        assertEquals(60, r.atributos.str)
    }

    @Test fun quitaElBuffQueNadieMantiene() {
        val yo = l(str = 60)
        val r = Buffs.propios(yo, emptyMap(), mapOf(10 to 10))
        assertEquals(50, r.atributos.str); assertEquals(20, r.atributos.dex)
    }

    @Test fun adrenalinaDelHerreroSoloConHachaOMaza() {
        val herrero = Buffs.Persona("Herrero", l(arma = "1hAxe"), mapOf(111 to Buffs.Dado(5, true), 113 to Buffs.Dado(5, true)), emptyMap(), false)
        val maza = Buffs.Persona("Monje", l(arma = "Mace"), emptyMap(), emptyMap(), false)
        val espada = Buffs.Persona("Espada", l(), emptyMap(), emptyMap(), false)
        val r = Buffs.deGrupo(listOf(herrero, maza, espada))
        assertEquals(400, r.getValue("Monje").amotionMs); assertEquals(500, r.getValue("Espada").amotionMs)
        assertEquals(1.05, r.getValue("Espada").multDano, 1e-9)
    }

    @Test fun queDaLeeLaListaDeApoyo() {
        val cfg = org.json.JSONObject("""{"suporte":{"lista":[{"skillId":34,"destino":"grupo"},{"skillId":73,"destino":"eu"}]}}""")
        val d = Buffs.queDa(cfg, mapOf(34 to 10, 73 to 5))
        assertEquals(Buffs.Dado(10, true), d[34]); assertEquals(Buffs.Dado(5, false), d[73])
    }
}
