package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Los tres objetos que suben el botín en las salidas de «Farmear el equipo» (v1.351): de a uno, porque entre ellos no se suman. */
class BonoDeDropV351Test {
    private fun item(indice: Int, id: Int, cantidad: Int = 1) = EnMochila(indice, id, 2, cantidad, 0L, 0)
    private val hora = item(5, BonoDeDrop.BONO_HORA)
    private val goma = item(6, BonoDeDrop.GOMA)
    private val bendicion = item(7, BonoDeDrop.BENDICION)

    @Test fun laBendicionSeUsaSolaYDeUltima() {
        val bolsa = listOf(bendicion, goma, hora)
        assertEquals("primero la de 1 hora", hora, BonoDeDrop.queUsar(bolsa, emptySet(), quiere = true))
        assertEquals("después la Goma", goma, BonoDeDrop.queUsar(listOf(bendicion, goma), emptySet(), quiere = true))
        assertEquals("la de cash, al final", bendicion, BonoDeDrop.queUsar(listOf(bendicion), emptySet(), quiere = true))
        assertNull("sin salida en su mapa, ninguna", BonoDeDrop.queUsar(bolsa, emptySet(), quiere = false))
    }

    @Test fun conUnBonoPuestoNoGastaOtroPeroElEventoNoFrena() {
        val bolsa = listOf(hora, goma, bendicion)
        // La Bendición tiene su propio estado (1084): antes la app no lo conocía y gastaba la Goma encima, que solo alarga el tiempo.
        for (e in listOf(252, 1084)) assertNull("con el estado $e no se gasta otro", BonoDeDrop.queUsar(bolsa, setOf(e), quiere = true))
        // El Evento de Botín, el VIP, los votos y la Twitch se juntan con él: no lo frenan.
        assertEquals(hora, BonoDeDrop.queUsar(bolsa, setOf(BonoDeDrop.ESTADO_EVENTO, 1902, 1917, 1921), quiere = true))
    }

    @Test fun alAcabarseUnoSigueConElOtroYDiceQueHayEvento() {
        val u = BonoDeDrop.Uso()
        val lineas = ArrayList<String>()
        val usados = ArrayList<Int>()
        fun tic(t: Long, bolsa: List<EnMochila>, activos: Set<Int>, quiere: Boolean = true) =
            u.tic(t, quiere, bolsa, activos, { usados += it.itemId; true }) { lineas += it }
        assertTrue(tic(0, listOf(goma, bendicion), setOf(BonoDeDrop.ESTADO_EVENTO)))
        assertFalse(tic(2_000, listOf(bendicion), setOf(BonoDeDrop.ESTADO_EVENTO, BonoDeDrop.ESTADO)))
        assertTrue(lineas.last(), "Goma de mascar: bono de botín puesto" in lineas.last() && "Evento de Botín del servidor lo multiplica" in lineas.last())
        assertFalse("con el bono puesto espera", tic(60_000, listOf(bendicion), setOf(BonoDeDrop.ESTADO)))
        assertTrue("se acabó: la siguiente", tic(3_700_000, listOf(bendicion), emptySet()))
        assertFalse(tic(3_702_000, emptyList(), setOf(BonoDeDrop.ESTADO_BENDICION)))
        assertTrue(lineas.last(), "Bendición de la Fortuna: bono de botín puesto" in lineas.last() && "Evento" !in lineas.last())
        assertEquals(listOf(BonoDeDrop.GOMA, BonoDeDrop.BENDICION), usados)
        assertEquals(2, u.usadas)
    }

    @Test fun siSeGastaYNoSeVeElBonoNoGastaLasDemas() {
        val u = BonoDeDrop.Uso()
        val usados = ArrayList<Int>()
        fun tic(t: Long, bolsa: List<EnMochila>) = u.tic(t, true, bolsa, emptySet(), { usados += it.itemId; true }) { }
        assertTrue(tic(0, listOf(hora, bendicion)))
        assertFalse(tic(16_000, listOf(bendicion)))
        assertFalse("la Bendición no se gasta a ciegas", tic(20_000, listOf(bendicion)))
        assertEquals(listOf(BonoDeDrop.BONO_HORA), usados)
        assertTrue(tic(16_000 + BonoDeDrop.PAUSA_MS + 1, listOf(bendicion)))
    }

    @Test fun siElJuegoNoDejaUsarUnoPruebaElSiguiente() {
        val u = BonoDeDrop.Uso()
        val usados = ArrayList<Int>()
        val bolsa = listOf(hora, goma)
        fun tic(t: Long) = u.tic(t, true, bolsa, emptySet(), { usados += it.itemId; true }) { }
        assertTrue(tic(0)); assertFalse(tic(16_000))
        assertTrue("el que no se gastó espera; sigue la Goma", tic(20_000))
        assertEquals(listOf(BonoDeDrop.BONO_HORA, BonoDeDrop.GOMA), usados)
    }

    @Test fun noEmpiezaUnoConLaSalidaPorTerminar() {
        assertFalse(BonoDeDrop.alcanza(0))
        assertFalse(BonoDeDrop.alcanza(9 * 60_000L))
        assertTrue(BonoDeDrop.alcanza(10 * 60_000L))
        // Con el tope más corto que se puede elegir (30 min) alcanza al empezar.
        assertTrue(BonoDeDrop.alcanza(30 * 60_000L))
    }
}

/** El botín de quien farmea su zona es suyo (v1.351, Angel: «revisa también si usando la opción de farmear por su cuenta comparten también loot»). */
class BotinEnSuZonaV351Test {
    private val datos = DatosDelJuego.delRecurso()
    private val sigue = org.json.JSONObject("""{"modoNoGrupo":"seguir","coleta":{"ligada":true,"raio":15}}""")
    private val farmea = EditarConfig.modoNoGrupo(sigue, farmar = true)

    @Test fun elQueFarmeaSuZonaNoIgnoraLoQueLeCae() {
        val mapa = "gef_fild05"
        assertEquals("sin bolsa común y con el líder, se lo deja a él", ConfigDeRol.botinDelMapa(mapa, datos),
            ConfigDeRol.botinQueDeja(sigue, comun = false, conSuGrupo = true, mapa, datos))
        assertTrue(ConfigDeRol.botinDelMapa(mapa, datos).isNotEmpty())
        assertEquals("en su zona, todo es suyo", emptySet<Int>(), ConfigDeRol.botinQueDeja(farmea, comun = false, conSuGrupo = true, mapa, datos))
        assertEquals("con bolsa común nadie ignora nada", emptySet<Int>(), ConfigDeRol.botinQueDeja(sigue, comun = true, conSuGrupo = true, mapa, datos))
        assertEquals("aparte del grupo, tampoco", emptySet<Int>(), ConfigDeRol.botinQueDeja(sigue, comun = false, conSuGrupo = false, mapa, datos))
        // Lo que ya ignoraba de cuando seguía al líder se quita al pasar a su zona.
        val antes = ConfigDeRol.ignorarAlRecoger(farmea, ConfigDeRol.botinDelMapa(mapa, datos))!!
        assertEquals(0, ConfigDeRol.ignorarAlRecoger(antes, emptySet())!!.getJSONObject("coleta").getJSONArray("ignorar").length())
    }

    @Test fun enLaSalidaElJuegoPasaAQuienLoRecogeYDespuesVuelveATuRegla() {
        val m = { n: String, l: Boolean -> MiembroDeGrupo(n, "pay_dun00", true, true, l, l, 1, 70) }
        fun estado(itens: Int) = EstadoDeGrupo(true, true, listOf(m("Lider", true), m("Arquera", false)), 1, itens)
        val tuRegla = ConfigDeGrupo(true, "Lider", setOf("Lider", "Arquera"), expRepartida = true, botinComun = true)
        val c = CoordinadorDeGrupo(tuRegla)
        fun reglas(t: Long, itens: Int) = c.tic(t, "Lider", "pay_dun00", estado(itens), false).filterIsInstance<CoordinadorDeGrupo.Accion.ReglaBotin>().map { it.comun }
        assertEquals("con tu regla puesta no pide nada", emptyList<Boolean>(), reglas(100_000, 1))
        // Empieza la salida «Cada uno en su zona»: lo que hace [Sesion.configEfectiva].
        c.config = tuRegla.copy(botinComun = false)
        assertEquals("para quien lo recoge, ya", listOf(false), reglas(102_000, 1))
        assertEquals("el juego lo confirmó", emptyList<Boolean>(), reglas(170_000, 0))
        c.config = tuRegla
        assertEquals("al terminar, tu bolsa común", listOf(true), reglas(172_000, 0))
    }
}
