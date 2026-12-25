package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v1.352 (Angel: «Sí a las dos»): las salidas de «Farmear el equipo» cuentan el VIP, el objeto de botín y el Evento de Botín. */
class BotinEnElPlanV352Test {
    private val d = DatosDelJuego.delRecurso()
    private fun item(indice: Int, id: Int, cantidad: Int = 1) = EnMochila(indice, id, 2, cantidad, 0L, 0)
    private val goma = item(1, BonoDeDrop.GOMA)
    private val bendicion = item(2, BonoDeDrop.BENDICION)
    private val hora = item(3, BonoDeDrop.BONO_HORA)
    private fun cuenta(estados: Set<Int> = emptySet(), bolsa: List<EnMochila> = emptyList(), usa: Boolean = true, puesto: Int? = null,
                       pausados: Set<Int> = emptySet(), evento: Int? = null) =
        BonoDeDrop.cuenta(estados.associateWith { 0 }, bolsa, usa, puesto, pausados, evento)

    @Test fun losPropiosSeSumanYElEventoMultiplica() {
        assertEquals(BonosDeBotin(), cuenta())
        // VIP y Bendición: ×2,2; con un evento de +100 %, ×4,4 (y en un MVP, donde el evento no vale, ×2,2).
        val b = cuenta(setOf(1902, BonoDeDrop.ESTADO_EVENTO), listOf(bendicion), evento = 100)
        assertEquals(2.2, b.propio, 1e-9)
        assertEquals(4.4, b.para(jefe = false), 1e-9)
        assertEquals(2.2, b.para(jefe = true), 1e-9)
        assertEquals("VIP +20 % y Bendición de la Fortuna +100 %", b.detalle)
        // Los cuatro de la guía del juego: +135 % en cartas con el VIP a +10 %; en objetos, con el VIP a +20 %, +145 %.
        val todos = cuenta(setOf(1902, 1917, 1921), listOf(goma))
        assertEquals(2.45, todos.propio, 1e-9)
        assertEquals("VIP +20 %, Tarjeta de Botín +10 %, Twitch +15 % y Goma de mascar +100 %", todos.detalle)
        // Goma y Bendición en la mochila: entre ellas no se suman.
        assertEquals(2.0, cuenta(bolsa = listOf(goma, bendicion)).propio, 1e-9)
        assertEquals(2.0, cuenta(setOf(BonoDeDrop.ESTADO_BENDICION), listOf(goma)).propio, 1e-9)
    }

    @Test fun soloCuentaLoQueDeVerdadVaAUsar() {
        assertEquals(1.0, cuenta(bolsa = listOf(goma), usa = false).propio, "el que solo apoya no lo gasta")
        assertEquals(1.0, cuenta(bolsa = listOf(goma), pausados = setOf(BonoDeDrop.GOMA)).propio, "el juego no lo dejó usar")
        // La Bonificación de 1 hora es la de Twitch (+15 %) y se suma (v1.353): por usar o ya puesta, una sola vez.
        assertEquals(1.15, cuenta(bolsa = listOf(hora)).propio, 1e-9)
        assertEquals("Bendición de la Fortuna +100 % y Bonificación de Drop (1 hora) +15 %", cuenta(bolsa = listOf(hora, bendicion)).detalle)
        assertEquals(2.15, cuenta(setOf(BonoDeDrop.ESTADO, BonoDeDrop.ESTADO_HORA), listOf(hora)).propio, 1e-9)
        assertEquals(1.0, cuenta(bolsa = listOf(hora), usa = false).propio)
        // El evento, solo si está puesto y se oyó de cuánto es.
        assertEquals(1.0, cuenta(evento = 50).evento)
        val sinOir = cuenta(setOf(BonoDeDrop.ESTADO_EVENTO))
        assertEquals(1.0, sinOir.evento)
        assertEquals("sin el Evento de Botín, que está puesto (el juego no dijo de cuánto es)", BonosDeBotin.texto(listOf("Lanza" to sinOir)))
        assertEquals("", BonosDeBotin.texto(listOf("Lanza" to cuenta())))
        assertEquals(1.5, cuenta(setOf(BonoDeDrop.ESTADO_EVENTO), evento = 50).evento)
    }

    @Test fun leeDeCuantoEsElEventoEnElAnuncioDelServidor() {
        val alcance = "de chance de drop nos itens e cartas dos monstros (menos caixas, baús e MVPs)"
        assertEquals(50, EventoDeBotin.leer("[Equipe] Evento de Drop! +50% $alcance por 24 horas, em todos os canais. Bom farm!"))
        assertEquals(100, EventoDeBotin.leer("Evento de Drop ativo: +100% $alcance. Vale em todos os canais. Termina em 3 h."))
        assertEquals(30, EventoDeBotin.leer("[Equipe] Evento de Drop! +30% de drop de itens comuns e equipamentos por 2 horas, em todos os canais. Bom farm!"))
        assertEquals(50, EventoDeBotin.leer("Evento de Botín activo: +50% de probabilidad de botín en los objetos y cartas de los monstruos."))
        // El de EXP, el de reaparición y lo demás que sale en el chat, no.
        assertNull(EventoDeBotin.leer("Evento de EXP! +100% de EXP em todos os monstros por 2 horas, em todos os canais."))
        assertNull(EventoDeBotin.leer("Cartão de Drop ativo · +10% de drop"))
        assertNull(EventoDeBotin.leer("Evento de Drop"))
        assertFalse(141 in EventoDeBotin.PAQUETES, "lo que escriben los demás jugadores no cuenta")
        // Dentro del paquete, con su cabecera y el texto en UTF-8.
        val antes = EventoDeBotin.porcentaje
        try {
            EventoDeBotin.porcentaje = null
            val paquete = byteArrayOf(0x9a.toByte(), 0, 0, 0) + "[Equipe] Evento de Drop ativo: +50% $alcance.".toByteArray() + 0
            assertTrue(EventoDeBotin.recibir(paquete))
            assertEquals(50, EventoDeBotin.porcentaje)
            assertFalse(EventoDeBotin.recibir(paquete), "el mismo % no se repite en el registro")
        } finally { EventoDeBotin.porcentaje = antes }
    }

    @Test fun laSesionSabeQueObjetoPusoElBono() {
        val u = BonoDeDrop.Uso()
        fun tic(t: Long, bolsa: List<EnMochila>, activos: Set<Int>) = u.tic(t, true, bolsa, activos, { true }) { }
        tic(1_000, listOf(bendicion), emptySet())
        assertNull(u.puesto)
        tic(3_000, emptyList(), setOf(BonoDeDrop.ESTADO))
        assertEquals(BonoDeDrop.BENDICION, u.puesto)
        tic(4_000_000, emptyList(), emptySet())
        assertNull(u.puesto, "se acabó")
        // El que el juego no deja usar queda en pausa, también para el plan.
        tic(5_000_000, listOf(goma), emptySet()); tic(5_020_000, listOf(goma), emptySet())
        assertEquals(setOf(BonoDeDrop.GOMA), u.pausados(5_030_000))
        assertEquals(emptySet(), u.pausados(5_020_000 + BonoDeDrop.PAUSA_MS + 1))
    }

    // Nivel 70: al Caballero y al Cruzado les faltan las Sandalias con ranura de su build (como en PlanDeFarmeoTest).
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4)
    private fun build(id: String, clase: String) = Build(id, id, listOf(clase), "", emptyList(), emptyList(), equipoCompleto = listOf(
        EquipoDeFase("prueba", 60, 80, listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, 2402, emptyList(), "")), emptyList())))
    private val eqK = listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L), pieza(3, 2505, 0x04L))
    private val eqC = listOf(pieza(1, 1119, 0x02L), pieza(2, 2105, 0x20L), pieza(3, 2316, 0x10L), pieza(4, 2505, 0x04L))
    private fun integrantes(k: BonosDeBotin = BonosDeBotin(), c: BonosDeBotin = BonosDeBotin()) = listOf(
        PlanDeFarmeo.Integrante("Lanza", Luchador.armar(70, Atributos(79, 9, 48, 1, 31, 1), HpDeClase.estimar("Knight", 70, 48).toInt(), emptyMap(), eqK, d,
            "Knight"), "Knight", build("k", "Knight"), eqK, lider = true, habilidades = listOf(56 to 10, 57 to 10, 5 to 10).mapNotNull { (id, n) ->
            d.habilidad(id, n, "") }, spMax = SpDeClase.estimar("Knight", 70, 1).toInt(), pocion = pocion, farmarPorConta = true, botin = k),
        PlanDeFarmeo.Integrante("Escudo", Luchador.armar(70, Atributos(58, 7, 71, 9, 29, 1), HpDeClase.estimar("Crusader", 70, 71).toInt(), emptyMap(), eqC, d,
            "Crusader"), "Crusader", build("c", "Crusader"), eqC, tanque = true, habilidades = listOf(253 to 10, 5 to 10).mapNotNull { (id, n) ->
            d.habilidad(id, n, "") }, spMax = SpDeClase.estimar("Crusader", 70, 9).toInt(), pocion = pocion, farmarPorConta = true, botin = c),
    )
    private fun grupo(l: List<PlanDeFarmeo.Integrante>) = l.map { i ->
        CazaEnGrupo.Miembro(i.nombre, i.yo, tanque = i.tanque, habilidades = i.habilidades, spMax = i.spMax)
    }
    private fun de(s: PlanDeFarmeo.Salida, q: String) = s.aportes.filter { it.pieza.quien == q }.sumOf { it.porHora }
    private fun listas(l: List<PlanDeFarmeo.Integrante>) = l.associate { it.nombre to PlanDeFarmeo.piezas(it, d) }

    @Test fun enGrupoCaeMasSegunQuienPega() {
        val vip = BonosDeBotin(2.2, 1.5, "VIP +20 % y Goma de mascar +100 %")
        val sin = integrantes(); val con = integrantes(k = vip, c = BonosDeBotin(1.0, 1.5))
        fun s(l: List<PlanDeFarmeo.Integrante>, comun: Boolean) = assertNotNull(PlanDeFarmeo.juntos("mjolnir_01", l, listas(l), grupo(l), comun, d, null, true, 1.0))
        // «Quien recoge, gana»: a cada uno, lo suyo.
        assertEquals(de(s(sin, false), "Lanza") * 3.3, de(s(con, false), "Lanza"), 1e-9)
        assertEquals(de(s(sin, false), "Escudo") * 1.5, de(s(con, false), "Escudo"), 1e-9)
        // «Bolsa común»: lo que cae sube con el promedio de los que pegan (×1,6) y el evento, y se reparte igual.
        assertEquals(de(s(sin, true), "Escudo") * 1.6 * 1.5, de(s(con, true), "Escudo"), 1e-9)
        val t = s(con, true).texto(d)
        assertTrue(t.endsWith(" · contando Lanza: VIP +20 % y Goma de mascar +100 %; Evento de Botín +50 %"), t)
        assertFalse("contando" in s(sin, true).texto(d))
    }

    @Test fun enSuZonaCadaUnoConLoSuyo() {
        val sin = integrantes(); val con = integrantes(c = BonosDeBotin(2.0, 1.0, "Goma de mascar +100 %"))
        fun s(l: List<PlanDeFarmeo.Integrante>) = assertNotNull(PlanDeFarmeo.enSuZona("mjolnir_01", l, listas(l), grupo(l), d, null, true, 1.0))
        assertEquals(setOf("Escudo"), s(con).farmean)
        assertEquals(de(s(sin), "Escudo") * 2, de(s(con), "Escudo"), 1e-9)
        assertEquals(de(s(sin), "Lanza"), de(s(con), "Lanza"), 1e-9)
    }
}
