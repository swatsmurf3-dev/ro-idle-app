package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.236: el equipo según el mapa. La pieza de la mochila (con su refino, sus cartas y sus runas) que en el mapa donde caza rinde más
 * que lo puesto, medida con el motor: se la pone, se recuerda para ese mapa (la revisión no se la quita mientras siga ahí) y no se vende
 * mientras quepa en el peso.
 */
class EquipoDelMapaV236Test {
    private val d = DatosDelJuego.delRecurso()
    private var i = 700
    private fun puesta(id: Int, donde: Long, refino: Int = 0, cartas: List<Int> = emptyList()) = EnMochila(i++, id, 5, 1, donde, refino, cartas)
    private fun suelta(id: Int, refino: Int = 0, cartas: List<Int> = emptyList()) = EnMochila(i++, id, 5, 1, 0, refino, cartas)

    private val TSURUGI = 1119; private val ESCUDO = 2105; private val ESCUDO_1 = 2106; private val YELMO = 2228; private val COTA = 2314
    private val COTA_1 = 2315; private val MANTEAU = 2505; private val BOTAS = 2405; private val ROSARIO = 2608
    private val BROQUEL = 2103; private val VEMBRASA = 2101
    private val SAPO_DE_THARA = 4058; private val PUPA = 4003; private val PECOPECO = 4031

    private fun deCruzado() = listOf(puesta(TSURUGI, 2), puesta(ESCUDO, 32), puesta(YELMO, 256), puesta(COTA, 16), puesta(MANTEAU, 4),
        puesta(BOTAS, 64), puesta(ROSARIO, 8), puesta(ROSARIO, 128))

    private fun cruzado(equipo: List<EnMochila>, nivel: Int = 40) =
        Luchador.armar(nivel, Atributos(40, 20, 30, 10, 30, 5), 2600, emptyMap(), equipo, d, "Crusader")

    @Test fun `la pieza propia se proyecta con su refino y sus cartas, y lo de las cartas que salen se va`() {
        val equipo = deCruzado()
        val yo = cruzado(equipo)
        // La Cota de Malla [1] +4 con la Carta Pupa (HP +700): 700 de HP más que la misma pieza de tienda, y la DEF de su refino.
        val cota = suelta(COTA_1, refino = 4, cartas = listOf(PUPA, 0, 0, 0))
        val deTienda = assertNotNull(Proyeccion.conPieza(yo, equipo + cota, d.objeto(COTA_1)!!, d))
        val propia = assertNotNull(Proyeccion.conPiezaPropia(yo, equipo + cota, cota, d))
        assertEquals(deTienda.hpMax + 700, propia.hpMax)
        assertEquals(deTienda.defEquipo + 2, propia.defEquipo)
        // Puesta con la Carta PecoPeco (HP +10 %): al cambiarla por la Cota [1] sin cartas, ese 10 % se va.
        val conPeco = equipo.map { if (it.itemId == COTA) it.copy(itemId = COTA_1, cartas = listOf(PECOPECO, 0, 0, 0)) else it }
        val yo2 = cruzado(conPeco)
        val sinNada = suelta(COTA_1)
        val r = assertNotNull(Proyeccion.conPiezaPropia(yo2, conPeco + sinNada, sinNada, d))
        assertTrue(kotlin.math.abs((yo2.hpMax * 100.0 / 110).toInt() - r.hpMax) <= 1, "${yo2.hpMax} → ${r.hpMax}")
        // Las cartas que se aplican al recibir (el Sapo de Thara) van en sus efectos; las del Escudo que sale, ya no.
        val thara = suelta(ESCUDO_1, cartas = listOf(SAPO_DE_THARA, 0, 0, 0))
        val conThara = assertNotNull(Proyeccion.conPiezaPropia(yo, equipo + thara, thara, d))
        assertEquals(30, conThara.efectos.rraza["Demihuman"])
        // Un accesorio en la ranura que se pide.
        val rosario = suelta(ROSARIO)
        assertNotNull(Proyeccion.conPiezaPropia(yo, equipo + rosario, rosario, d, donde = 8))
        // Las armas no (las elige el cálculo de armas).
        assertNull(Proyeccion.conPiezaPropia(yo, equipo + suelta(TSURUGI), suelta(TSURUGI), d))
    }

    @Test fun `con los Cobolds se pone el Escudo con el Sapo de Thara, y en un campo sin humanoides no`() {
        val thara = suelta(ESCUDO_1, cartas = listOf(SAPO_DE_THARA, 0, 0, 0))
        val mochila = deCruzado() + thara
        val yo = cruzado(mochila)
        val candidatas = EquipoDelMapa.candidatas(mochila, d, "Crusader", yo.nivel)
        assertEquals(listOf(thara), candidatas)
        val pocion = Pociones.de(listOf(501), d)
        val e = assertNotNull(EquipoDelMapa.elegir(yo, mochila, d, null, "gef_fild12", emptySet(), pocion, 1.0, null, 0, recibeGolpes = true,
            candidatas = candidatas))
        assertEquals(thara, e.pieza)
        assertEquals(32, e.donde)
        assertEquals(listOf(ESCUDO), e.salen.map { it.itemId })
        assertTrue(e.despues.riesgo.orden < e.antes.riesgo.orden || e.pocionesPct <= -EquipoDelMapa.MENOS_POCIONES_PCT, e.texto(d))
        assertTrue(e.texto(d).startsWith("Escudo [1] con la Carta Sapo de Thara en lugar de Escudo"), e.texto(d))
        // Con la ranura en pausa (la cambió hace poco en este mapa), no.
        assertNull(EquipoDelMapa.elegir(yo, mochila, d, null, "gef_fild12", emptySet(), pocion, 1.0, null, 0, true, candidatas, bloqueadas = 32))
        // En el Campo de Prontera (Lunáticos, Pupas, Porings: ningún humanoide) rinde igual: se queda lo de la build.
        assertNull(EquipoDelMapa.elegir(yo, mochila, d, null, "prt_fild08", emptySet(), pocion, 1.0, null, 0, true, candidatas))
        // Ni la rota, ni la que su clase o su nivel no pueden usar, ni lo que pide dos piezas iguales a la vez.
        assertTrue(EquipoDelMapa.candidatas(deCruzado() + thara.copy(danada = true), d, "Crusader", 40).isEmpty())
        assertTrue(EquipoDelMapa.candidatas(mochila, d, "Mage", 40).isEmpty())
        assertTrue(EquipoDelMapa.candidatas(deCruzado() + suelta(2316), d, "Crusader", 39).isEmpty())
        // Como mucho 10 por vuelta, primero las que tienen cartas.
        val muchas = deCruzado() + List(12) { suelta(ROSARIO) } + thara
        assertEquals(EquipoDelMapa.MAXIMO_CANDIDATAS, EquipoDelMapa.candidatas(muchas, d, "Crusader", 40).size)
        assertEquals(thara, EquipoDelMapa.candidatas(muchas, d, "Crusader", 40).first())
    }

    @Test fun `lo elegido se recuerda por mapa, la revision no lo quita ahi y la forja no lo refina`() {
        val thara = suelta(ESCUDO_1, cartas = listOf(SAPO_DE_THARA, 0, 0, 0))
        val antes = deCruzado() + thara
        val yo = cruzado(antes)
        val e = assertNotNull(EquipoDelMapa.elegir(yo, antes, d, null, "gef_fild12", emptySet(), Pociones.de(listOf(501), d), 1.0, null, 0, true,
            EquipoDelMapa.candidatas(antes, d, "Crusader", 40)))
        val m = EquipoDelMapa.Memoria()
        val t0 = 1_000_000_000_000L
        m.anotar("Redingo", e, t0, puesta = true)
        // Ya puesto: el Escudo de la build vuelve a la mochila.
        val despues = antes.map { when (it.indice) { thara.indice -> it.copy(puesto = 32); e.salen.single().indice -> it.copy(puesto = 0); else -> it } }
        assertEquals(32, m.fijas("redingo", "gef_fild12", despues))
        assertEquals(0, m.fijas("Redingo", "prt_fild08", despues))
        assertEquals(32, m.enPausa("Redingo", "gef_fild12", t0 + 60_000))
        assertEquals(0, m.enPausa("Redingo", "gef_fild12", t0 + EquipoDelMapa.PAUSA_MS))
        // Volver a guardarla para ese mapa (desde otro) no borra cuándo se la puso ahí: sigue la pausa.
        m.anotar("Redingo", e, t0 + 120_000, puesta = false)
        assertEquals(t0, m.de("Redingo").single().elegida)
        assertEquals(t0 + 120_000, m.de("Redingo").single().usada)
        assertEquals(32, m.enPausa("Redingo", "gef_fild12", t0 + 180_000))
        // La revisión de la build se pone lo de la mochila que rinde más (el Broquel de la build en lugar de la Vembrasa), pero no en una
        // ranura fija por el mapa; en las demás, sí.
        val build = d.builds.first { it.id == "templario-crux" }
        val conVembrasa = deCruzado().map { if (it.itemId == ESCUDO) it.copy(itemId = VEMBRASA) else it } + suelta(BROQUEL)
        assertEquals(BROQUEL, DeLaMochila.siguiente(build, 40, "Crusader", conVembrasa, d, 0, 0, false, null, "", { _, _ -> false })?.objeto)
        assertNull(DeLaMochila.siguiente(build, 40, "Crusader", conVembrasa, d, 0, 0, false, null, "", fijas = 32) { _, _ -> false })
        assertEquals(BROQUEL, DeLaMochila.siguiente(build, 40, "Crusader", conVembrasa, d, 0, 0, false, null, "", fijas = 256) { _, _ -> false }?.objeto)
        // La forja no refina lo puesto por el mapa que no es de la build; el Escudo [1] del Cruzado sí lo es (su última fase lo pide).
        val deLaBuild = build.equipoCompleto.flatMap { f -> f.piezas.flatMap { it.todas } }.toSet()
        assertTrue(ESCUDO_1 in deLaBuild)
        assertEquals(0L, m.sinRefinar("Redingo", despues, deLaBuild))
        assertEquals(32L, m.sinRefinar("Redingo", despues, deLaBuild - ESCUDO_1))
        // Se guarda mientras quepa en el 10 % del peso (el Escudo [1] pesa 130: con 1.200 de peso máximo, no).
        assertEquals(emptySet(), m.guardar("Redingo", antes, d, 12_000, t0))
        assertEquals(setOf(ESCUDO_1), m.guardar("Redingo", antes, d, 30_000, t0))
        assertEquals(emptySet(), m.guardar("Redingo", antes, d, null, t0))
        // Puesto no hace falta guardarlo (lo puesto no se vende).
        assertEquals(emptySet(), m.guardar("Redingo", despues, d, 30_000, t0))
        // Se usa y se olvida a los 7 días sin usarlo; se guarda y se carga.
        assertTrue(m.usar("Redingo", "gef_fild12", despues, t0 + 3_600_000))
        val copia = EquipoDelMapa.Memoria().apply { cargar(m.aTexto()) }
        assertEquals(m.de("Redingo"), copia.de("Redingo"))
        val texto = assertNotNull(copia.texto("Redingo", d, despues))
        assertTrue(texto.startsWith("en Alrededores de Geffen (12): Escudo [1] con la Carta Sapo de Thara en lugar de Escudo"), texto)
        copia.anotar("Redingo", e.copy(mapa = "prt_fild11"), t0 + 9 * 86_400_000L, puesta = false)
        assertEquals(listOf("prt_fild11"), copia.de("Redingo").map { it.mapa })
        assertTrue(copia.texto("Redingo", d, despues)!!.endsWith("se guarda para cuando cace ahí"))
    }

    @Test fun `los mapas donde mas caza`() {
        val p = ProgresoDiario()
        fun foto(t: Long, mapa: String) = ProgresoDiario.Foto(t, true, mapa, "eq", false, t / 1000.0, (t / 60_000).toInt(), 0, 10)
        var t = 1_000_000L
        p.anotar("Redingo", "2026-12-13", foto(t, "gef_fild12"))
        repeat(300) { t += 15_000; p.anotar("Redingo", "2026-12-13", foto(t, "gef_fild12")) }
        p.anotar("Redingo", "2026-12-13", foto(t + 15_000, "prt_fild08"))
        t += 15_000
        repeat(100) { t += 15_000; p.anotar("Redingo", "2026-12-14", foto(t, "prt_fild08")) }
        assertEquals(listOf("gef_fild12"), p.mapasFrecuentes("Redingo"))
        assertEquals(listOf("gef_fild12", "prt_fild08"), p.mapasFrecuentes("redingo", minimoS = 600.0))
        assertEquals(emptyList(), p.mapasFrecuentes("Stravline"))
    }
}
