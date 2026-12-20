package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.303 (Angel: «revisa que el bot y la aplicación detecten y usen todas las habilidades correctamente»): las habilidades como las usa
 * el bot del juego (cliente 2.0.0-20261219115506: su menú, `avisoQueNaoSai`, `adicionarSuporte`, las «Habilidades com custo»; motor 281:
 * el Combo Triplo y los combos).
 */
class HabilidadesDelBotV303Test {
    private val d = DatosDelJuego.delRecurso()
    private val t = d.combate!!

    private fun sk(id: Int, clave: String, nivel: Int = 5, ataca: Boolean = true, combo: List<String> = emptyList(), estado: String = "",
                   suporte: String = "", alGrupo: Boolean = false, soloGrupo: Boolean = false, opcion: String = "", campo: String = "",
                   sigilo: Boolean = false, armaNoSirve: Boolean = false) =
        SkillDelBot(id, clave, clave, nivel, ataca, suporte, alGrupo || soloGrupo, soloGrupo, comboPide = combo, pideEstado = estado,
            armaNoSirve = armaNoSirve, opcionDeCosto = opcion, campoDelSabio = campo, sigilo = sigilo)

    /** Un perfil como lo arma el autopiloto con la lista del servidor y las opciones de costo de su config. */
    private fun perfil(skills: List<SkillDelBot>, arma: String = "Knuckle", costos: Set<String> = HabilidadesDeCosto.DE_FABRICA, claseId: Int = 15) =
        PerfilDeCombate("Prueba", claseId, 90, Atributos(80, 60, 30, 20, 40, 1), 6000, arma, skills.associate { it.id to it.nivel },
            skills.filter { it.suporte.isNotBlank() }.associate { it.id to (it.suporte to it.alGrupo) }, skills.associate { it.id to it.nombre },
            ataquesDelJuego = skills.filter { it.sirveParaAtacar }.map { it.id }.toSet(), soloGrupo = skills.filter { it.soloGrupo }.map { it.id }.toSet(),
            delJuego = skills.associateBy { it.id }, costosEncendidos = costos)

    private fun ids(a: JSONArray?) = (0 until (a?.length() ?: 0)).map { a!!.getJSONObject(it).getInt("skillId") }
    private fun entrada(l: List<JSONObject>, id: Int) = l.firstOrNull { it.getInt("skillId") == id }

    // ── Lo que manda el servidor ────────────────────────────────────────────────────────────────

    @Test fun leeElArmaQueNoSirveLaOpcionDeCostoElCampoDelSabioYElSigilo() {
        val e = assertNotNull(EstadoBot.leer("""{"v":1,"tipo":"status","ligado":true,"skills":[
            {"skillId":502,"chave":"GS_TRIPLEACTION","nome":"Ataque Triplo","aprendido":1,"aceita":true,"armaNaoServe":true},
            {"skillId":219,"chave":"RG_INTIMIDATE","nome":"Rapto","aprendido":5,"aceita":true,"opcaoDasTransclasses":"rapto"},
            {"skillId":285,"chave":"SA_VOLCANO","nome":"Vulcão","aprendido":5,"suporte":"buff","campoDoSabio":"elemental"},
            {"skillId":389,"chave":"ST_CHASEWALK","nome":"Espreitar","aprendido":5,"suporte":"buff","furtividade":true,"opcaoDasTransclasses":"espreitar"},
            {"skillId":28,"chave":"AL_HEAL","nome":"Curar","aprendido":10,"suporte":"cura","alcancaGrupo":true,"opcaoDasTransclasses":null}]}"""))
        val s = e.skills!!.associateBy { it.id }
        assertTrue(s[502]!!.armaNoSirve && !s[502]!!.saleConArmaConocida("Revolver") && !s[502]!!.saleConArmaConocida("Unknown"))
        assertEquals("rapto", s[219]!!.opcionDeCosto)
        assertEquals("elemental", s[285]!!.campoDelSabio)
        assertTrue(s[389]!!.sigilo && s[389]!!.opcionDeCosto == "espreitar")
        assertEquals("", s[28]!!.opcionDeCosto)
        assertFalse(s[28]!!.armaNoSirve || s[28]!!.sigilo)
    }

    @Test fun lasOpcionesDeCostoVienenComoEnElJuego() {
        // De fábrica (`JH`): los espíritus y Kaizel encendidos; Berserk, Martirio, Preservar, Sigilo, Gospel… apagados.
        assertEquals(setOf("espiritos", "kaizel"), HabilidadesDeCosto.encendidas(null))
        assertEquals(setOf("espiritos", "kaizel"), HabilidadesDeCosto.encendidas(JSONObject()))
        // Lo de la config manda; solo vale `true` (como `transclasseLiberada`: `=== true`).
        val c = JSONObject().put("transclasses", JSONObject().put("rapto", true).put("kaizel", false).put("taro", "true").put("frenesi", 1))
        assertEquals(setOf("espiritos", "rapto"), HabilidadesDeCosto.encendidas(c))
        // Por clave y, sin ella, por id; lo que no es de costo, siempre.
        assertEquals("rapto", HabilidadesDeCosto.opcionDe(219, null))
        assertEquals("calor", HabilidadesDeCosto.opcionDe(429, sk(429, "SG_MOON_WARM")))
        assertEquals("espiritos", HabilidadesDeCosto.opcionDe(447, null))
        assertNull(HabilidadesDeCosto.opcionDe(28, sk(28, "AL_HEAL")))
        assertTrue(HabilidadesDeCosto.apagada(219, null, HabilidadesDeCosto.DE_FABRICA))
        assertFalse(HabilidadesDeCosto.apagada(219, null, setOf("rapto")))
        assertFalse(HabilidadesDeCosto.apagada(462, null, HabilidadesDeCosto.DE_FABRICA)) // Kaizel, de fábrica
        assertTrue(HabilidadesDeCosto.liberada("AL_HEAL", emptySet()))
        // El aviso del menú, solo en las de golpe (`zPe`) con su opción apagada.
        assertTrue(HabilidadesDeCosto.golpeSinOpcion(sk(489, "CG_TAROTCARD", opcion = "taro"), HabilidadesDeCosto.DE_FABRICA))
        assertFalse(HabilidadesDeCosto.golpeSinOpcion(sk(359, "LK_BERSERK", opcion = "frenesi"), HabilidadesDeCosto.DE_FABRICA))
    }

    // ── Ataque: lo que no sale no se pone ──────────────────────────────────────────────────────

    @Test fun unaDeCostoConSuOpcionApagadaNoVaEnLasListasDeAtaque() {
        val intimidacion = HabilidadOfensiva(219, "Intimidación", 5, 25, 2.0, false, null, 0.0, 0.5, clave = "RG_INTIMIDATE")
        val skills = listOf(sk(219, "RG_INTIMIDATE", opcion = "rapto"))
        val apagada = perfil(skills, "Dagger")
        assertFalse(HabilidadesPorMonstruo.permitida(intimidacion, "Dagger", apagada))
        assertEquals(HabilidadesDeCosto.AVISO, HabilidadesPorMonstruo.porQueNo(intimidacion, "Dagger", apagada))
        assertTrue(HabilidadesPorMonstruo.permitida(intimidacion, "Dagger", perfil(skills, "Dagger", HabilidadesDeCosto.DE_FABRICA + "rapto")))
        // Sin la lista del servidor también: la tabla del juego sabe que Intimidación es de costo.
        assertFalse(HabilidadesPorMonstruo.permitida(intimidacion, "Dagger", perfil(emptyList(), "Dagger").copy(habilidades = mapOf(219 to 5))))
    }

    @Test fun conElArmaQueNoSirveNoSaleYSeDiceComoEnElJuego() {
        val triple = HabilidadOfensiva(502, "Acción Triple", 1, 20, 1.5, false, null, 0.0, 0.5, clave = "GS_TRIPLEACTION")
        val p = perfil(listOf(sk(500, "GS_GLITTERING", 5, ataca = false), sk(502, "GS_TRIPLEACTION", 1, armaNoSirve = true)), "Revolver", claseId = 24)
        assertFalse(HabilidadesPorMonstruo.permitida(triple, "Revolver", p))
        assertEquals("no sale con el arma equipada", HabilidadesPorMonstruo.porQueNo(triple, "Revolver", p))
        val cfg = JSONObject().put("modoDeAtaque", "skills-e-basico").put("skills", JSONObject().put("geral", JSONArray().put(JSONObject().put("skillId", 502))))
        assertEquals("no sale con el arma equipada", AvisosDelBot.noSale(p.delJuego.getValue(502), cfg, p.delJuego.values.toList(), "Revolver", 0))
    }

    @Test fun losAvisosDicenLaOpcionDeCostoYLaAccionTripleQueRindeMenos() {
        // Los nombres, como los manda el servidor (en portugués).
        val skills = listOf(sk(489, "CG_TAROTCARD", 1, opcion = "taro"), sk(502, "GS_TRIPLEACTION", 1).copy(nombre = "Ataque Triplo"),
            sk(515, "GS_RAPIDSHOWER", 10).copy(nombre = "Rajada Certeira"))
        fun cfg(geral: List<Int>, taro: Boolean = false) = JSONObject().put("modoDeAtaque", "skills-e-basico")
            .put("skills", JSONObject().put("geral", JSONArray(geral.map { JSONObject().put("skillId", it) })))
            .put("transclasses", JSONObject().put("taro", taro))
        assertEquals(HabilidadesDeCosto.AVISO, AvisosDelBot.noSale(skills[0], cfg(listOf(489)), skills, "Musical", 0))
        assertNull(AvisosDelBot.noSale(skills[0], cfg(listOf(489), taro = true), skills, "Musical", 0))
        // La Acción Triple con la Secuencia Frenética aprendida (nota 1.1.10): el aviso del menú del juego, en español, y la habilidad
        // con su nombre del juego en español.
        val avisos = AvisosDelBot.deLaConfig(cfg(listOf(502, 515)), skills, "Revolver", 0)
        assertEquals(listOf("Acción Triple: hace menos daño que la Secuencia Frenética y le quita el turno: usa solo la Secuencia Frenética"), avisos)
        assertNull(AvisosDelBot.rindeMenos(skills[1], skills.filter { it.id != 515 }))
    }

    @Test fun unComboEnLaListaDeUnMonstruoSaleSiEsaListaTieneElEslabonAnterior() {
        val skills = listOf(sk(272, "MO_CHAINCOMBO", combo = listOf("MO_TRIPLEATTACK")), sk(273, "MO_COMBOFINISH", combo = listOf("MO_CHAINCOMBO")))
        fun lista(vararg id: Int) = JSONArray(id.map { JSONObject().put("skillId", it) })
        fun cfg(geral: JSONArray, propia: JSONArray, herdar: Boolean = false) = JSONObject().put("modoDeAtaque", "skills-e-basico")
            .put("skills", JSONObject().put("geral", geral).put("porMonstro", JSONObject().put("1002", JSONObject().put("herdar", herdar).put("lista", propia))))
        assertNull(AvisosDelBot.noSale(skills[1], cfg(lista(), lista(272, 273)), skills, "Knuckle", 0))
        assertTrue("solo sale después" in AvisosDelBot.noSale(skills[1], cfg(lista(272), lista(273)), skills, "Knuckle", 0)!!)
        // Si la lista del monstruo hereda la general, vale el eslabón de la general.
        assertNull(AvisosDelBot.noSale(skills[1], cfg(lista(272), lista(273), herdar = true), skills, "Knuckle", 0))
    }

    // ── Combos: detrás del eslabón anterior, como el kit del juego ──────────────────────────────

    private val monje = listOf(
        sk(263, "MO_TRIPLEATTACK", 10, ataca = false),
        sk(272, "MO_CHAINCOMBO", combo = listOf("MO_TRIPLEATTACK")),
        sk(273, "MO_COMBOFINISH", combo = listOf("MO_CHAINCOMBO")),
        sk(371, "CH_TIGERFIST", combo = listOf("MO_COMBOFINISH")),
        sk(372, "CH_CHAINCRUSH", 10, combo = listOf("MO_COMBOFINISH", "CH_TIGERFIST")),
        sk(271, "MO_EXTREMITYFIST", combo = listOf("MO_COMBOFINISH"), estado = "Explosionspirits"),
    )

    private fun planConCuadruple(): HabilidadesPorMonstruo.Plan {
        val cuadruple = d.habilidad(272, 5, "Golpe Furioso Cuádruple")!!
        return HabilidadesPorMonstruo.Plan(mapOf(1002 to cuadruple, 1113 to null), 30.0, "", listOf(cuadruple))
    }

    @Test fun detrasDelGolpeFuriosoCuadrupleVanElRemateFuriosoYElComboDemoledor() {
        val c = ConfigDeRol.aplicar(JSONObject(), perfil(monje), Rol.CUERPO, false, false, planConCuadruple(), false)
        val sk = c.getJSONObject("skills")
        // Como el kit del Maestro del juego (nota 1.0.12): Cuádruple → Remate → Demoledor; nunca el Puño Supremo de Asura.
        assertEquals(listOf(272, 273, 372), ids(sk.getJSONArray("geral")))
        assertEquals(listOf(272, 273, 372), ids(sk.getJSONObject("porMonstro").getJSONObject("1002").getJSONArray("lista")))
        assertEquals(emptyList(), ids(sk.getJSONObject("porMonstro").getJSONObject("1113").getJSONArray("lista")))
        // Sin el Combo Demoledor, el Puño Glaciar.
        val sinDemoledor = ConfigDeRol.aplicar(JSONObject(), perfil(monje.filter { it.id != 372 }), Rol.CUERPO, false, false, planConCuadruple(), false)
        assertEquals(listOf(272, 273, 371), ids(sinDemoledor.getJSONObject("skills").getJSONArray("geral")))
        // El Remate Furioso apagado en el bot («Por habilidad»): la cadena se corta ahí.
        val base = JSONObject().put("skills", JSONObject().put("porSkill", JSONObject().put("273", JSONObject().put("ativa", false))))
        val apagado = ConfigDeRol.aplicar(base, perfil(monje), Rol.CUERPO, false, false, planConCuadruple(), false)
        assertEquals(listOf(272), ids(apagado.getJSONObject("skills").getJSONArray("geral")))
        // Con la lista general de 2, solo cabe el Remate.
        val corta = ConfigDeRol.aplicar(JSONObject(), perfil(monje), Rol.CUERPO, false, false, planConCuadruple(), false, topeGeneral = 2)
        assertEquals(listOf(272, 273), ids(corta.getJSONObject("skills").getJSONArray("geral")))
        assertNull(ConfigDeRol.siguienteCombo("MO_COMBOFINISH", perfil(monje.filter { it.id !in setOf(371, 372) })))
    }

    // ── Acción Triple y Secuencia Frenética (nota 1.1.10) ──────────────────────────────────────

    @Test fun conLaSecuenciaFreneticaLaAppNoMeteLaAccionTriple() {
        val pistolero = listOf(sk(500, "GS_GLITTERING", 5, ataca = false), sk(502, "GS_TRIPLEACTION", 1))
        val p = perfil(pistolero, "Revolver", claseId = 24)
        assertTrue(ConfigDeRol.tripleNativo(p, Rol.DISTANCIA))
        val conSecuencia = perfil(pistolero + sk(515, "GS_RAPIDSHOWER", 10), "Revolver", claseId = 24)
        assertFalse(ConfigDeRol.tripleNativo(conSecuencia, Rol.DISTANCIA))
        val secuencia = d.habilidad(515, 10, "Secuencia Frenética")!!
        val plan = HabilidadesPorMonstruo.Plan(mapOf(1002 to secuencia), 30.0, "", listOf(secuencia))
        val base = JSONObject().put("skills", JSONObject().put("geral", JSONArray().put(JSONObject().put("skillId", 502))))
        val c = ConfigDeRol.aplicar(base, conSecuencia, Rol.DISTANCIA, false, false, plan, false)
        assertEquals(listOf(515), ids(c.getJSONObject("skills").getJSONArray("geral")))
        assertEquals(listOf(515), ids(c.getJSONObject("skills").getJSONObject("porMonstro").getJSONObject("1002").getJSONArray("lista")))
    }

    // ── Apoyo: como lo agrega el menú del juego ─────────────────────────────────────────────────

    @Test fun losDeCostoSoloVanAlApoyoConSuOpcionEncendida() {
        val skills = listOf(
            sk(369, "PA_GOSPEL", 10, ataca = false, suporte = "buff", opcion = "gospel"),
            sk(359, "LK_BERSERK", 1, ataca = false, suporte = "buff", opcion = "frenesi"),
            sk(462, "SL_KAIZEL", 7, ataca = false, suporte = "buff", alGrupo = true, opcion = "kaizel"),
            sk(389, "ST_CHASEWALK", 5, ataca = false, suporte = "buff", opcion = "espreitar", sigilo = true),
            sk(475, "ST_PRESERVE", 1, ataca = false, suporte = "buff", opcion = "preservar"),
        )
        val deFabrica = ConfigDeRol.apoyos(perfil(skills, "1hSword"), Rol.CUERPO, false, false)
        // De fábrica solo Kaizel: Gospel, Berserk, Sigilo y Preservar vienen apagados en el bot del juego.
        assertEquals(listOf(462), deFabrica.map { it.getInt("skillId") })
        val todas = ConfigDeRol.apoyos(perfil(skills, "1hSword", setOf("gospel", "frenesi", "kaizel", "espreitar", "preservar")), Rol.CUERPO, false, false)
        assertEquals(setOf(369, 359, 462, 389, 475), todas.map { it.getInt("skillId") }.toSet())
        // Berserk y Sigilo no los pone la app sola (NO_AUTOMATICOS), pero con su opción encendida los quieres: van como en el menú.
        assertEquals("manter", entrada(todas, 359)!!.getString("gatilho"))
        assertEquals("entre-alvos", entrada(todas, 389)!!.getString("gatilho"))
    }

    @Test fun losCamposDelSabioVanContraMvpYElIntercambioDeSpSoloEnGrupo() {
        val skills = listOf(
            sk(285, "SA_VOLCANO", 5, ataca = false, suporte = "buff", campo = "elemental"),
            sk(288, "SA_LANDPROTECTOR", 5, ataca = false, suporte = "buff", campo = "terreno"),
            sk(374, "PF_SOULCHANGE", 1, ataca = false, suporte = "sp", soloGrupo = true),
            sk(34, "AL_BLESSING", 10, ataca = false, suporte = "buff", alGrupo = true),
        )
        val p = perfil(skills, "Book", claseId = 16)
        val solo = ConfigDeRol.apoyos(p, Rol.MAGO, false, false)
        assertEquals("contra-mvp", entrada(solo, 285)!!.getString("gatilho"))
        assertEquals("contra-mvp", entrada(solo, 288)!!.getString("gatilho"))
        assertEquals("manter", entrada(solo, 34)!!.getString("gatilho"))
        assertNull(entrada(solo, 374), "el intercambio de SP es solo en el grupo")
        val grupo = ConfigDeRol.apoyos(p, Rol.MAGO, true, false)
        val sp = entrada(grupo, 374)!!
        assertEquals("sp", sp.getString("gatilho")); assertEquals("grupo", sp.getString("destino"))
        assertEquals(30, sp.getInt("limiar")); assertEquals(80, sp.getInt("meuSpAcima"))
        assertTrue("intercambio de SP: el aliado bajo el 30% y tu SP sobre el 80%" in ConfigDeRol.resumenApoyo(grupo, p))
        assertTrue("(contra MVP)" in ConfigDeRol.resumenApoyo(solo, p))
    }

    @Test fun loQueEligesEnElMenuDelJuegoSeQueda() {
        val skills = listOf(
            sk(285, "SA_VOLCANO", 5, ataca = false, suporte = "buff", campo = "elemental"),
            sk(389, "ST_CHASEWALK", 5, ataca = false, suporte = "buff", opcion = "espreitar", sigilo = true),
            sk(374, "PF_SOULCHANGE", 1, ataca = false, suporte = "sp", soloGrupo = true),
        )
        val p = perfil(skills, "Book", setOf("espreitar"), claseId = 16)
        val antes = JSONArray()
            .put(JSONObject().put("skillId", 285).put("nivel", "aprendido").put("destino", "eu").put("gatilho", "parado-lutando").put("elementoCerto", true))
            .put(JSONObject().put("skillId", 389).put("nivel", "aprendido").put("destino", "eu").put("gatilho", "manter").put("semprePedir", true))
            .put(JSONObject().put("skillId", 374).put("nivel", "aprendido").put("destino", "grupo").put("gatilho", "sp").put("limiar", 45).put("meuSpAcima", 60))
        val c = ConfigDeRol.aplicar(JSONObject().put("suporte", JSONObject().put("lista", antes)), p, Rol.MAGO, true, false, null, false)
        val l = c.getJSONObject("suporte").getJSONArray("lista").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }
        assertEquals("parado-lutando", entrada(l, 285)!!.getString("gatilho")); assertTrue(entrada(l, 285)!!.getBoolean("elementoCerto"))
        assertEquals("manter", entrada(l, 389)!!.getString("gatilho")); assertTrue(entrada(l, 389)!!.getBoolean("semprePedir"))
        assertEquals(45, entrada(l, 374)!!.getInt("limiar")); assertEquals(60, entrada(l, 374)!!.getInt("meuSpAcima"))
        // Una sola vez cada una (la de antes no queda repetida al final).
        assertEquals(3, l.size)
    }

    // ── La medida: el Golpe Trifecta Furiosa es pasivo ──────────────────────────────────────────

    @Test fun elGolpeTrifectaFuriosaSaleEnLugarDelGolpeNormal() {
        assertEquals(0.70, Maestrias.probTriple("Monk"), 1e-9)
        assertEquals(0.80, Maestrias.probTriple("Champion"), 1e-9)
        assertEquals(0.30, Maestrias.probTriple("Assassin"), 1e-9)
        val base = Luchador.armar(80, Atributos(80, 60, 30, 1, 40, 1), 6000, emptyMap(), emptyList(), d, "Monk")
        val monje = Maestrias.aplicar(base, mapOf(Maestrias.TRIPLE to 10), emptySet(), d)
        val ta = assertNotNull(monje.tripleAtaque)
        assertEquals(0.70, monje.probTriple, 1e-9)
        assertTrue(monje.notasHabilidades.any { "Golpe Trifecta Furiosa Nv 10 en el 70% de los golpes normales" in it }, monje.notasHabilidades.toString())
        // Sin datos no se cuenta (como antes).
        assertNull(Maestrias.aplicar(base, mapOf(Maestrias.TRIPLE to 10), emptySet()).tripleAtaque)
        val m = d.monstruos.getValue(1101) // Bafomé Jr.: muchos golpes
        val sin = MotorDeCaza.pelea(base, m, t, 1.0, 100) { 0 }
        val con = MotorDeCaza.pelea(monje, m, t, 1.0, 100) { 0 }
        val pAcierto = sin.aciertoPct / 100
        val golpeTriple = MotorDeCaza.golpe(monje, m, t, ta.multiplicadorContra(m.tamano) * ta.factorContra(m, 80)) * ta.ajuste("Monk")
        assertEquals(0.30 * sin.danoPorGolpe + 0.70 * pAcierto * golpeTriple, con.danoPorGolpe, con.danoPorGolpe * 1e-9)
        assertTrue(con.danoPorGolpe > 3 * sin.danoPorGolpe, "${con.danoPorGolpe} contra ${sin.danoPorGolpe}")
        assertTrue(sin.golpes > 5 && con.segundos < sin.segundos / 2, "${con.segundos} s contra ${sin.segundos} s (${sin.golpes} golpes)")
    }

    @Test fun laMedidaNoLanzaLoQueNoEsUnGolpe() {
        // Golpe Trifecta Furiosa (pasivo), Revelación (solo a los escondidos), Puño Supremo de Asura, los combos que no nacen del golpe
        // normal y Asalto (pide estar escondido).
        for (id in listOf(263, 24, 271, 273, 371, 372, 214)) assertFalse(ReglasHabilidades.ataqueSimulable(id), "#$id")
        assertTrue(ReglasHabilidades.ataqueSimulable(272), "el Golpe Furioso Cuádruple nace del golpe normal")
        // El Monje Combo de las builds: el Golpe Trifecta Furiosa va en su golpe normal y no como ataque.
        val a = BuildsQueVanJuntas.armar(d.builds.first { it.id == "monge-combo" }, 80, d)
        assertNotNull(a.yo.tripleAtaque)
        val usables = a.habilidades.filter { EstrategiaDeHabilidades.utilizable(a.yo, it, a.sp) }.map { it.id }
        assertFalse(263 in usables || 24 in usables, usables.toString())
    }
}
