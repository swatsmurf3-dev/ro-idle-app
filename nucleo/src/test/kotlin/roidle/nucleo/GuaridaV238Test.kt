package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.238: la Guarida de los Jefes («Covil dos Chefes: só mini-chefes, 2 de cada. Eles voltam de 10 a 20 minutos depois de caídos e soltam
 * itens com metade da chance», texto del juego) y el botín, la población y «dónde cae» de la wiki de diciembre.
 */
class GuaridaV238Test {
    private val d = DatosDelJuego.delRecurso()

    @After fun volverALaWiki() = DropsDelServidor.limpiar()

    private fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4, emptyList())
    private val knight = Luchador.armar(94, Atributos(99, 30, 70, 1, 50, 1), HpDeClase.estimar("Knight", 94, 70).toInt(), emptyMap(),
        listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L), pieza(3, 2505, 0x04L)), d, "Knight")

    /** En la Guarida I, solo la Creamy, el Mastering, el Eclipse y la Libélula (2 de cada uno: 8). */
    private val guaridaI = "pay_d03_i"
    private val soloCuatro = d.mapas.getValue(guaridaI).spawn.map { it.first }.toSet() - setOf(1018, 1090, 1093, 1091)

    @Test fun `los mapas de la Guarida traen su reaparicion y su marca`() {
        for (m in listOf("pay_d03_i", "gef_d01_i", "gl_chyard_", "moc_fild22b")) {
            val i = d.mapas.getValue(m)
            assertTrue(i.guarida, m)
            assertEquals(900, i.reaparicionSeg, m)
            assertTrue(i.spawn.all { (_, n) -> n <= 2 }, m)
        }
        val campo = d.mapas.getValue("prt_fild08")
        assertFalse(campo.guarida)
        assertEquals(0, campo.reaparicionSeg)
    }

    @Test fun `no se matan mas de los que vuelven`() {
        // 28 monstruos que vuelven a los 15 min: aunque cada uno caiga en 10 s (360 por hora), no más de 28 × 3600 / 910.
        assertEquals(28 * 3600.0 / 910, MotorDeCaza.conReaparicion(360.0, 900, 28.0), 1e-9)
        // Si se tarda más en matarlos que lo que tardan en volver, nada cambia.
        assertEquals(50.0, MotorDeCaza.conReaparicion(50.0, 900, 28.0), 1e-9)
        // Sin reaparición larga (el respawn de siempre ya va en la búsqueda), tal cual.
        assertEquals(360.0, MotorDeCaza.conReaparicion(360.0, 0, 28.0), 1e-9)
    }

    @Test fun `el motor cuenta la espera de la Guarida`() {
        val r = assertNotNull(MotorDeCaza.rendimiento(guaridaI, knight, d, null, soloCuatro, corregir = false))
        assertEquals(4, r.objetivos)
        println("Guarida I, Caballero 94 contra 8 monstruos: %.1f abates por hora (sin la espera, %.1f); %.0f s de espera por abate".format(
            r.abatesHora, 3600.0 / (r.segPorAbate - r.segEspera), r.segEspera))
        // 8 monstruos: como mucho 8 × 3600 / 900 = 32 por hora (antes, unos 240: cada uno cae en segundos).
        assertTrue(r.abatesHora < 32.0 && r.abatesHora > 8 * 3600.0 / 960, r.abatesHora.toString())
        assertTrue(r.segEspera > 60, r.segEspera.toString())
        assertTrue(r.notas.any { "tardan ~15 min en volver" in it }, r.notas.toString())
        // En el campo de siempre, sin espera.
        val campo = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", knight, d, null, corregir = false))
        assertEquals(0.0, campo.segEspera, 1e-9)
        assertTrue(campo.notas.none { "en volver" in it })
        // En grupo, lo mismo: dos no matan más de los que vuelven.
        val dos = listOf(CazaEnGrupo.Miembro("A", knight, tanque = true), CazaEnGrupo.Miembro("B", knight))
        val g = assertNotNull(CazaEnGrupo.rendimiento(guaridaI, dos, d, null, expRepartida = true, evitar = soloCuatro))
        assertTrue(g.abatesHora < 32.0 && g.abatesHora > 8 * 3600.0 / 960, g.abatesHora.toString())
    }

    @Test fun `en la Guarida cae la mitad de lo que sueltan los que tambien viven fuera`() {
        // El Papel vive en el Calabozo de Einbroch 2 (100) y en la Guarida II (2): ahí, la mitad.
        val fuera = assertNotNull(d.monstruo(1375, "ein_dun02")).drops.toMap()
        val dentro = assertNotNull(d.monstruo(1375, "gef_d01_i@3")).drops.toMap()
        assertEquals(4947, fuera[7111]); assertEquals(2474, dentro[7111])
        assertEquals(50, fuera[756]); assertEquals(25, dentro[756])
        assertEquals(1, dentro[4172]) // la carta (estimada) no cambia
        assertEquals(0.5, d.factorBotin("gef_d01_i", 1375))
        assertEquals(1.0, d.factorBotin("ein_dun02", 1375))
        // El Pesar de Thanatos solo vive en la Guarida III: la wiki ya da su botín a la mitad (el Yelmo de Goibne, 10 %), no se toca.
        assertTrue(1707 in d.soloEnLaGuarida && 1375 !in d.soloEnLaGuarida)
        assertEquals(1.0, d.factorBotin("gl_chyard_", 1707))
        assertEquals(1000, assertNotNull(d.monstruo(1707, "gl_chyard_")).drops.toMap()[5128])
        // El plan de farmeo y los materiales por hora también la cuentan.
        assertEquals(PlanDeFarmeo.chance(1375, 7111, d, "ein_dun02") / 2, PlanDeFarmeo.chance(1375, 7111, d, "gef_d01_i"), 1.0)
        // El Mineral de Oridecon en la Guarida II: a la mitad el de los 15 que también viven fuera; el de los 4 que solo viven ahí, como viene.
        val mats = Recomendador.materialesPorHora("gef_d01_i", 100.0, d)
        val sp = d.mapas.getValue("gef_d01_i").spawn.filter { (id, _) -> d.monstruos[id]?.jefe == false }
        val total = sp.sumOf { it.second }.toDouble()
        fun oridecon(factor: (Int) -> Double) = sp.sumOf { (id, n) -> 100.0 * n / total * (d.monstruos.getValue(id).drops.toMap()[756] ?: 0) * factor(id) / 10000.0 }
        val conMitad = oridecon { id -> if (id in d.soloEnLaGuarida) 1.0 else 0.5 }
        assertEquals(conMitad, mats[756] ?: 0.0, conMitad * 0.02)
        assertTrue(conMitad < oridecon { 1.0 } * 0.6, "$conMitad contra ${oridecon { 1.0 }}")
    }

    @Test fun `el Codex con las chances enteras de los que solo viven en la Guarida queda a la mitad`() {
        // Como las fichas de ítem del servidor (el Yelmo de Goibne, 20 %): la Guarida es el único lugar donde caen, a la mitad.
        val enteras = d.soloEnLaGuarida.associateWith { id ->
            d.monstruos.getValue(id).dropsWiki.map { (item, ch) -> DropsDelServidor.Drop(item, if (ch > 1) ch * 2 else 0, ch <= 1) }
        }
        DropsDelServidor.poner(enteras, d)
        assertEquals(1000, d.monstruos.getValue(1707).drops.toMap()[5128])
        assertEquals(0.3333, assertNotNull(d.objeto(5128)).dondeCae.first { it.mapa == "gl_chyard_" }.por100, 1e-4)
        // Guardado en el teléfono y vuelto a cargar: ya a la mitad, no se toca otra vez.
        DropsDelServidor.poner(DropsDelServidor.desdeTexto(DropsDelServidor.aTexto()), d)
        assertEquals(1000, d.monstruos.getValue(1707).drops.toMap()[5128])
        // Si el Codex ya las da a la mitad (como la wiki), quedan igual.
        val mitad = d.soloEnLaGuarida.associateWith { id ->
            d.monstruos.getValue(id).dropsWiki.map { (item, ch) -> DropsDelServidor.Drop(item, if (ch > 1) ch else 0, ch <= 1) }
        }
        DropsDelServidor.poner(mitad, d)
        assertEquals(1000, d.monstruos.getValue(1707).drops.toMap()[5128])
    }

    @Test fun `el botin la poblacion y donde cae de la wiki de diciembre`() {
        // El Poring: la Faca con 2/3 de la chance (equipo, parche 1.0.10: 3 % → 2 %) y los minerales (0,5 % cada uno).
        val poring = d.monstruos.getValue(1002).dropsWiki.toMap()
        assertEquals(200, poring[1202]); assertEquals(50, poring[756]); assertEquals(50, poring[757])
        // La Libélula (solo en la Guarida I): el Broche [1], 30 % (90 % × 2/3 × 1/2).
        assertEquals(3000, d.monstruos.getValue(1091).dropsWiki.toMap()[2607])
        // La Guarida IV con la Valkyrie (2) y el Morroc herido (1); el Calabozo de Einbroch 2 con 100 Papeles.
        val iv = d.mapas.getValue("moc_fild22b").spawn.toMap()
        assertEquals(2, iv[1765]); assertEquals(1, iv[1917])
        assertEquals(100, d.mapas.getValue("ein_dun02").spawn.toMap()[1375])
        // «Dónde cae» de todos los objetos: el Velo de Morpheu (la Aliza, en kh_dun02) y el Anillo (la Isilla, en ra_san01) no lo tenían.
        assertTrue(assertNotNull(d.objeto(2518)).dondeCae.any { it.mapa == "kh_dun02" })
        assertTrue(assertNotNull(d.objeto(2601)).dondeCae.any { it.mapa == "ra_san01" })
        // El Yelmo de Goibne: 10 % del Pesar de Thanatos, 2 de los 60 de la Guarida III.
        assertEquals(100.0 * 2 / 60 * 0.1, assertNotNull(d.objeto(5128)).dondeCae.single().por100, 1e-4)
    }
}
