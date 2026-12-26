package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.234: «Próximas mejoras» en el panel «Progresión». Lo que compra la guía (también de antemano), el siguiente refino de cada pieza
 * puesta y lo de fuera de la build, con lo que rinde para él, lo que cuesta y cuándo; lo que más rinde por zeny primero y lo que cae al
 * final.
 */
class ProximasMejorasV234Test {
    private val d = DatosDelJuego.delRecurso()
    private val crux = d.builds.first { it.id == "templario-crux" }

    private companion object {
        const val TSURUGI = 1119; const val BROQUEL = 2103; const val GAFAS = 2224; const val COTA = 2314; const val SOBREPELIZ = 2503
        const val BOTAS = 2405; const val ESCUDO = 2105; const val ARMADURA_METALICA = 2316; const val MANTEAU = 2505; const val ELUNIUM = 985
        const val ORIDECON = 984
    }

    private var i = 1
    private fun puesta(id: Int, donde: Long, refino: Int = 0) = EnMochila(i++, id, if (donde == 2L) 4 else 5, 1, donde, refino)
    private fun suelta(id: Int, cantidad: Int) = EnMochila(i++, id, 3, cantidad, 0L, 0)

    /**
     * Redingo a nivel 44 (fase Espadachín II; el Cruzado, desde el 47), sin accesorios: le faltan los dos Rosarios de su fase. La Cota de
     * Malla y las Botas, a +4; [elunium]: el Elunium y el Oridecon que tiene.
     */
    private fun redingo(elunium: Int) = listOf(puesta(TSURUGI, 2), puesta(BROQUEL, 32), puesta(GAFAS, 768), puesta(COTA, 16, 4),
        puesta(SOBREPELIZ, 4), puesta(BOTAS, 64, 4)) + (if (elunium > 0) listOf(suelta(ELUNIUM, elunium), suelta(ORIDECON, elunium)) else emptyList())

    private fun mejoras(mochila: List<EnMochila>, zeny: Long, zenyPorHora: Double? = null): List<EquipoDeBuild.Mejora> {
        val r = assertNotNull(EquipoDeBuild.revisar(crux, 44, "Crusader", mochila, d))
        val reserva = DirectorDeEquipo.reservaReal(zeny, 50_000)
        val primero = EquipoDeBuild.refinoPrimero(crux, 44, false, d)
        val pasos = PlanDeRefino.evaluar(mochila, d, zeny, reserva, false, primero = primero)
        return EquipoDeBuild.proximasMejoras(r, 44, "Crusader", mochila, d, zeny, 50_000, pasos, zenyPorHora = zenyPorHora)
    }

    @Test fun `junta compras y refinos con lo que rinden, lo que cuestan y cuando`() {
        val m = mejoras(redingo(10), 600_000)
        val textos = m.map { it.texto }
        // Las compras: los Rosarios de su fase y lo de antemano, en lugar de lo puesto. La Armadura de placas (la Metálica) a +0 no le
        // gana a la Cota de malla +4: no se compra de antemano.
        assertEquals(2, textos.count { it == "Rosario" }, textos.toString())
        assertTrue("Escudo en lugar de Broquel, de antemano" in textos && "Manto en lugar de Bufanda, de antemano" in textos, textos.toString())
        assertTrue(textos.none { it.startsWith("Armadura de placas") }, textos.toString())
        // Los refinos: el siguiente nivel de cada pieza puesta (la Tsurugi a +1, seguro; las Botas a +5, arriesgado).
        val tsurugi = m.single { it.texto.startsWith("Tsurugi") }
        assertEquals("Tsurugi [1] → +1 (refino, seguro)", tsurugi.texto)
        val botas = m.single { it.texto.startsWith("Botas +4") }
        assertTrue(botas.texto.matches(Regex("Botas \\+4 → \\+5 \\(refino, \\d+ %\\)")), botas.texto)
        // Con 600.000 z y el material, todo alcanza ya.
        assertTrue(m.all { it.ya && it.cuando == "ya" && it.gana > 0 && it.costo > 0 }, m.toString())
        // La que más rinde por zeny primero.
        assertEquals(m.sortedByDescending { it.relacion }, m)
        // Lo arriesgado cuenta lo que pierde si falla: rinde menos por zeny que el mismo nivel seguro.
        assertTrue(tsurugi.relacion > botas.relacion)
        assertTrue(botas.resumen().startsWith("Botas +4 → +5 (refino, ") && " z · ya" in botas.resumen(), botas.resumen())
    }

    @Test fun `dice lo que falta para comprar y para refinar`() {
        // Con 100.000 z: el Escudo (112.000 z) pide 186.667 z (el viaje gasta hasta el 60 % del saldo); a 20.000 z por hora, 4,3 h.
        val m = mejoras(redingo(0), 100_000, zenyPorHora = 20_000.0)
        val escudo = m.single { it.texto.startsWith("Escudo") }
        assertEquals("faltan 86,667 z (~4,3 h cazando)", escudo.cuando)
        assertTrue(!escudo.ya)
        // Sin Elunium, el refino de la armadura espera el material.
        val cota = m.single { it.texto.startsWith("Cota de malla +4") }
        assertTrue(cota.cuando.matches(Regex("falta Elunium \\(tiene 0 de \\d+\\)")), cota.cuando)
        // El Rosario (30.000 z) sí alcanza: pide 50.000 z.
        assertTrue(m.first { it.texto == "Rosario" }.ya)
    }

    /** v1.383: la forja va con el mínimo de minerales que elegiste; con menos, el paso que ya alcanza no sale como «ya». */
    @Test fun `con menos minerales que el minimo el refino espera a juntarlos`() {
        PlanDeRefino.minimoParaIr = 10
        try {
            val refinos = mejoras(redingo(4), 600_000).filter { "(refino" in it.texto }
            assertTrue(refinos.isNotEmpty())
            // 4 Elunium y 4 Oridecon.
            for (m in refinos) assertEquals("al juntar 10 minerales para ir a la forja (en la mochila, 8)" to false, m.cuando to m.ya, m.texto)
            assertTrue(mejoras(redingo(5), 600_000).filter { "(refino" in it.texto }.all { it.ya && it.cuando == "ya" }, "5 y 5 son 10")
        } finally { PlanDeRefino.minimoParaIr = 1 }
    }

    @Test fun `sin nada que comprar ni refinar no hay mejoras`() {
        // Todo a +10 y lo de su fase completo: la revisión no pide nada y la forja no tiene pasos.
        val todo = listOf(puesta(TSURUGI, 2, 10), puesta(BROQUEL, 32, 10), puesta(GAFAS, 768, 10), puesta(COTA, 16, 10), puesta(SOBREPELIZ, 4, 10),
            puesta(BOTAS, 64, 10), puesta(2608, 8), puesta(2608, 128))
        val r = assertNotNull(EquipoDeBuild.revisar(crux, 40, "Crusader", todo, d))
        val pasos = PlanDeRefino.evaluar(todo, d, 600_000, 150_000, false)
        assertTrue(pasos.isEmpty(), pasos.toString())
        assertEquals(emptyList(), EquipoDeBuild.proximasMejoras(r, 40, "Crusader", todo, d, 600_000, 50_000, pasos))
    }
}
