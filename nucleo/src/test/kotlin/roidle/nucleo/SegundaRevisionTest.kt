package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SegundaRevisionTest {
    private val datos = DatosDelJuego.delRecurso()
    private val kn = Luchador.armar(49, Atributos(52, 10, 30, 1, 30, 1), 1518, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 34, 0), EnMochila(2, 2307, 4, 1, 16, 0)), datos)
    private val pr = Luchador.armar(45, Atributos(5, 10, 20, 60, 30, 1), 1400, emptyMap(), listOf(EnMochila(1, 1501, 5, 1, 2, 0)), datos)

    @Test fun elQueSoloApoyaNoSumaDano() {
        val conPegada = assertNotNull(CazaEnGrupo.rendimiento("pay_dun00", listOf(CazaEnGrupo.Miembro("T", kn, true), CazaEnGrupo.Miembro("P", pr, ataca = true)), datos, null, true))
        val soloApoyo = assertNotNull(CazaEnGrupo.rendimiento("pay_dun00", listOf(CazaEnGrupo.Miembro("T", kn, true), CazaEnGrupo.Miembro("P", pr, ataca = false)), datos, null, true))
        val solo = MotorDeCaza.rendimiento("pay_dun00", kn, datos, null)!!
        assertTrue(soloApoyo.abatesHora < conPegada.abatesHora)
        assertEquals(solo.abatesHora, soloApoyo.abatesHora, solo.abatesHora * 0.02)
        assertTrue(soloApoyo.expHora["P"]!! > 0) // con EXP repartida también gana
    }

    @Test fun lasCurasDelSacerdoteBajanElRiesgoDelTanque() {
        val cura = Buffs.curaPorSegundo(pr, 10, 300)
        assertTrue(cura > 5, "cura $cura")
        val gente = listOf(
            Buffs.Persona("T", kn, emptyMap(), emptyMap(), tanque = true),
            Buffs.Persona("P", pr, mapOf(Buffs.CURAR to Buffs.Dado(10, true)), emptyMap(), tanque = false, spMax = 300))
        val r = Buffs.deGrupo(gente)
        assertTrue(r.getValue("T").curaExtraSeg > kn.curaExtraSeg)
        assertEquals(pr.curaExtraSeg, r.getValue("P").curaExtraSeg, 1e-9)
    }

    @Test fun sinNadieQuePegueNoHayCalculo() {
        assertEquals(null, CazaEnGrupo.rendimiento("pay_dun00", listOf(CazaEnGrupo.Miembro("P", pr, ataca = false)), datos, null, true))
    }
}
