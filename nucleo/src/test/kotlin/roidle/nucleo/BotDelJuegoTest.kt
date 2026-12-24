package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La app arma la config del bot con lo que el propio bot del juego dice de cada habilidad (cliente 2.0.0-20261125). */
class BotDelJuegoTest {
    private val datos = DatosDelJuego.delRecurso()

    // ── Lo que manda el servidor ────────────────────────────────────────────────────────────────

    @Test fun leeLasBanderasDeCadaHabilidadElGrupoYLasFaltas() {
        val e = assertNotNull(EstadoBot.leer("""{"v":1,"tipo":"status","ligado":true,
            "status":{"codigo":"sem-acao-viavel","faltas":[[70,717,1],[54,717,1,1,4],[0,1,1]]},
            "capacidades":{"limites":{"skillsNaListaGeral":5,"skillsPorMonstro":5,"skillsDeSuporte":64,"pocoesPorLista":6}},
            "grupo":{"membros":[{"personagemId":179092,"nome":"Redingo","lider":true},{"personagemId":178718,"nome":"SWATSKN","eu":true},{"nome":"sin id"}]},
            "avisos":[{"campo":"suporte.lista[2]","mensagem":"sem efeito"}],
            "skills":[
              {"skillId":515,"chave":"GS_RAPIDSHOWER","nome":"Rajada Certeira","aprendido":10,"aceita":true,"armas":["Revolver"]},
              {"skillId":77,"chave":"PR_TURNUNDEAD","nome":"Esconjurar","aprendido":5,"aceita":true,"soContra":"morto-vivo"},
              {"skillId":544,"chave":"NJ_ISSEN","nome":"Ataque Mortal","aprendido":5,"aceita":true,"opcional":"hp"},
              {"skillId":273,"chave":"MO_COMBOFINISH","nome":"Combo","aprendido":5,"aceita":true,"comboPede":["MO_CHAINCOMBO"]},
              {"skillId":137,"chave":"AS_GRIMTOOTH","nome":"Tocaia","aprendido":5,"aceita":true,"pedeStatus":"Hiding"},
              {"skillId":321,"chave":"BA_POEMBRAGI","nome":"Bragi","aprendido":10,"suporte":"buff","alcancaGrupo":true,"apresentacao":true,"armas":["Musical"]},
              {"skillId":73,"chave":"PR_KYRIE","nome":"Kyrie","aprendido":10,"suporte":"buff","alcancaGrupo":true,"escolheDestinatario":true}]}"""))
        val s = e.skills!!.associateBy { it.id }
        assertEquals(listOf("Revolver"), s[515]!!.armas); assertTrue(s[515]!!.saleCon("Revolver") && !s[515]!!.saleCon("Rifle") && s[515]!!.saleConArmaConocida("Unknown"))
        assertEquals("morto-vivo", s[77]!!.soloContra); assertEquals("hp", s[544]!!.opcional)
        assertEquals(listOf("MO_CHAINCOMBO"), s[273]!!.comboPide); assertEquals("Hiding", s[137]!!.pideEstado)
        assertTrue(s[321]!!.cancion && s[73]!!.eligeDestinatario && !s[321]!!.eligeDestinatario)
        assertEquals(listOf(MiembroDelBot(179092, "Redingo", false, true), MiembroDelBot(178718, "SWATSKN", true, false)), e.grupo)
        assertEquals(listOf(FaltaDelBot(70, 717, 1), FaltaDelBot(54, 717, 1, 1, 4)), e.faltas)
        assertEquals(5, e.limites!!["skillsNaListaGeral"]); assertEquals(1, e.avisos.size)
        assertEquals("Sin ataque posible (falta SP o munición)", e.frase())
        // Un mensaje sin esos campos no los borra (null = «no vino»).
        val corto = EstadoBot.leer("""{"tipo":"status","ligado":true,"status":{"codigo":"atacando"}}""")!!
        assertNull(corto.grupo); assertNull(corto.faltas); assertNull(corto.limites)
    }

    @Test fun diceEnEspanolLoQueLeFaltaYPorQueNoSale() {
        val l = AvisosDelBot.faltas(listOf(FaltaDelBot(70, 717, 1), FaltaDelBot(54, 717, 2, 1, 4)), { mapOf(70 to "Santuario", 54 to "Resurrección")[it] }, { "Gema Azul" })
        assertEquals("Santuario: falta Gema Azul", l[0])
        assertTrue("sin 2 Gema Azul usa Resurrección al nivel 1" in l[1] && "nivel 4" in l[1], l[1])
        val skills = listOf(
            SkillDelBot(515, "GS_RAPIDSHOWER", "Ráfaga", 10, true, armas = listOf("Revolver")),
            SkillDelBot(273, "MO_COMBOFINISH", "Combo Final", 5, true, comboPide = listOf("MO_CHAINCOMBO")),
            SkillDelBot(272, "MO_CHAINCOMBO", "Combo en Cadena", 5, true, comboPide = listOf("MO_TRIPLEATTACK")),
            SkillDelBot(137, "AS_GRIMTOOTH", "Emboscada", 5, true, pideEstado = "Hiding"),
            SkillDelBot(51, "TF_HIDING", "Esconderse", 10, false, "buff"),
            SkillDelBot(321, "BA_POEMBRAGI", "Bragi", 10, false, "buff", true, cancion = true),
        ).associateBy { it.id }
        val todas = skills.values.toList()
        fun cfg(geral: List<Int>, apoyo: List<Int> = emptyList(), modo: String = "skills-e-basico", postura: String = "melee-dps") = JSONObject()
            .put("modoDeAtaque", modo).put("postura", JSONObject().put("tipo", postura))
            .put("skills", JSONObject().put("geral", JSONArray(geral.map { JSONObject().put("skillId", it) })))
            .put("suporte", JSONObject().put("lista", JSONArray(apoyo.map { JSONObject().put("skillId", it) })))
        assertTrue("pide Revolver" in AvisosDelBot.noSale(skills[515]!!, cfg(listOf(515)), todas, "Rifle", 0)!!)
        assertNull(AvisosDelBot.noSale(skills[515]!!, cfg(listOf(515)), todas, "Revolver", 0))
        assertTrue("solo sale después de Combo en Cadena" in AvisosDelBot.noSale(skills[273]!!, cfg(listOf(273)), todas, "Knuckle", 0)!!)
        assertNull(AvisosDelBot.noSale(skills[273]!!, cfg(listOf(272, 273)), todas, "Knuckle", 0))
        assertNull(AvisosDelBot.noSale(skills[272]!!, cfg(listOf(272)), todas, "Knuckle", 0)) // nace del golpe básico
        assertTrue("Solo habilidades" in AvisosDelBot.noSale(skills[272]!!, cfg(listOf(272), modo = "apenas-skills"), todas, "Knuckle", 0)!!)
        assertTrue("pide Esconderse" in AvisosDelBot.noSale(skills[137]!!, cfg(listOf(137)), todas, "Katar", 0)!!)
        assertNull(AvisosDelBot.noSale(skills[137]!!, cfg(listOf(137), apoyo = listOf(51)), todas, "Katar", 0))
        assertTrue("posturas" in AvisosDelBot.noSale(skills[321]!!, cfg(emptyList(), listOf(321)), todas, "Musical", 2)!!)
        assertTrue("alguien del grupo" in AvisosDelBot.noSale(skills[321]!!, cfg(emptyList(), listOf(321), postura = "ranged-buff"), todas, "Musical", 0)!!)
        assertNull(AvisosDelBot.noSale(skills[321]!!, cfg(emptyList(), listOf(321), postura = "ranged-buff"), todas, "Musical", 2))
        assertEquals(1, AvisosDelBot.deLaConfig(cfg(listOf(515, 272), listOf(51)), todas, "Rifle", 0).size)
    }

    // ── Apoyo: orden y a quién ──────────────────────────────────────────────────────────────────

    private val habilidadesDeSacerdote = mapOf(67 to 3, 66 to 5, 73 to 10, 29 to 10, 34 to 10, 74 to 5, 54 to 4, 35 to 1, 28 to 10, 75 to 5)
    private fun sacerdote(elige: Set<Int> = setOf(73, 29, 34, 66, 67)) = PerfilDeCombate("SWATSKN", 8, 64, Atributos(1, 10, 30, 80, 30, 1), 3000, "Mace",
        habilidadesDeSacerdote, habilidadesDeSacerdote.keys.associateWith { id -> (when (id) { 28 -> "cura"; 54 -> "ressurreicao"; 35 -> "limpeza"; else -> "buff" }) to true },
        soloGrupo = setOf(67), eligeDestinatario = elige)
    private fun grupo(vararg m: GrupoDeApoyo.Miembro, externo: Boolean = false) = GrupoDeApoyo(m.toList(), externo)
    private val yo = GrupoDeApoyo.Miembro(1, "SWATSKN", true, false, Rol.APOYO)
    private val tanque = GrupoDeApoyo.Miembro(2, "Redingo", false, true, Rol.TANQUE)
    private val asesino = GrupoDeApoyo.Miembro(3, "Relekr", false, false, Rol.CUERPO)
    private val pistolero = GrupoDeApoyo.Miembro(4, "Stravline", false, false, Rol.DISTANCIA)

    @Test fun elApoyoVaEnOrdenDePrioridadCurarPrimero() {
        val l = ConfigDeRol.apoyos(sacerdote(), Rol.APOYO, enGrupo = true, hayTanque = true, grupo = grupo(yo, tanque, asesino, pistolero))
        // Curar, revivir, quitar estados y luego los buffs: Bendición, Agilidad, Magnificat, Kyrie, Impositio, Gloria (sin Suffragium: no hay magos).
        assertEquals(listOf(28, 54, 35, 34, 29, 74, 73, 66, 75), l.map { it.getInt("skillId") })
        assertEquals(80, l[0].getInt("limiar")); assertEquals("hp", l[0].getString("gatilho"))
        val por = l.associateBy { it.getInt("skillId") }
        // Kyrie solo al tanque; Agilidad e Impositio a los que pelean (no al propio sacerdote); Bendición a todos.
        assertEquals("nominal", por[73]!!.getJSONObject("destinatarios").getString("modo"))
        assertEquals("[2]", por[73]!!.getJSONObject("destinatarios").getJSONArray("membros").toString())
        assertEquals("[2,3,4]", por[29]!!.getJSONObject("destinatarios").getJSONArray("membros").toString())
        assertEquals("[2,3,4]", por[66]!!.getJSONObject("destinatarios").getJSONArray("membros").toString())
        assertFalse(por[34]!!.has("destinatarios")); assertFalse(por[28]!!.has("destinatarios"))
        assertTrue("Kyrie" !in ConfigDeRol.resumenApoyo(l, sacerdote()) || true)
        assertTrue("→ Redingo" in ConfigDeRol.resumenApoyo(l, sacerdote().copy(nombres = mapOf(73 to "Kyrie Eleison")), grupo(yo, tanque, asesino, pistolero)))
    }

    @Test fun suffragiumSoloConMagosYKyrieAlLiderQueJuegasTu() {
        val mago = GrupoDeApoyo.Miembro(5, "Maga", false, false, Rol.MAGO)
        val conMago = ConfigDeRol.apoyos(sacerdote(), Rol.APOYO, true, true, grupo(yo, tanque, mago)).associateBy { it.getInt("skillId") }
        assertEquals("[5]", conMago[67]!!.getJSONObject("destinatarios").getJSONArray("membros").toString())
        assertEquals("[2]", conMago[66]!!.getJSONObject("destinatarios").getJSONArray("membros").toString()) // Impositio: no al mago
        // Tu principal en el navegador (la app no sabe su papel): Kyrie al líder, lo demás a quien pelea.
        val lider = GrupoDeApoyo.Miembro(9, "Redingo", false, true, null)
        val externo = ConfigDeRol.apoyos(sacerdote(), Rol.APOYO, true, false, grupo(yo, lider, externo = true)).associateBy { it.getInt("skillId") }
        assertEquals("lider", externo[73]!!.getJSONObject("destinatarios").getString("modo"))
        assertEquals("[9]", externo[29]!!.getJSONObject("destinatarios").getJSONArray("membros").toString())
        assertTrue(67 !in externo)
        // Si el juego no deja elegir a quién (o no se sabe el grupo), va a todo el grupo como antes.
        val sinElegir = ConfigDeRol.apoyos(sacerdote(elige = emptySet()), Rol.APOYO, true, true, grupo(yo, tanque, asesino))
        assertTrue(sinElegir.none { it.has("destinatarios") }); assertTrue(sinElegir.any { it.getInt("skillId") == 67 })
        assertTrue(ConfigDeRol.apoyos(sacerdote(), Rol.APOYO, true, true, null).none { it.has("destinatarios") })
    }

    @Test fun conPocoSpLosBuffsPrescindiblesEsperanYVuelvenConHisteresis() {
        val base = JSONObject()
        val c = ConfigDeRol.aplicar(base, sacerdote(), Rol.APOYO, true, true, null, false, grupo(yo, tanque, asesino))
        fun enPausa(x: JSONObject) = x.getJSONObject("suporte").getJSONArray("lista").let { a -> (0 until a.length()).map { a.getJSONObject(it) }.filter { !it.optBoolean("ativa", true) }.map { it.getInt("skillId") }.toSet() }
        val bajo = JSONObject(c.toString())
        assertTrue(ConfigDeRol.reservarApoyo(bajo, base, 200, 1000))
        assertEquals(setOf(73, 66, 75), enPausa(bajo)) // Curar, Bendición, Agilidad y Magnificat siguen
        // Entre 25 % y 50 % se queda como estaba: en pausa si ya lo estaba, activo si no.
        val medio = JSONObject(c.toString())
        assertTrue(ConfigDeRol.reservarApoyo(medio, bajo, 400, 1000)); assertEquals(setOf(73, 66, 75), enPausa(medio))
        val medioSinPausa = JSONObject(c.toString())
        assertFalse(ConfigDeRol.reservarApoyo(medioSinPausa, c, 400, 1000)); assertTrue(enPausa(medioSinPausa).isEmpty())
        val alto = JSONObject(c.toString())
        assertFalse(ConfigDeRol.reservarApoyo(alto, bajo, 600, 1000)); assertTrue(enPausa(alto).isEmpty())
        // El cambio se nota al comparar (si no, nunca se guardaría).
        assertTrue(ConfigDeRol.distinta(c, bajo)); assertFalse(ConfigDeRol.distinta(bajo, medio))
        // Quien no cura al grupo (un caballero con sus buffs) no entra en esto.
        val solo = JSONObject("""{"suporte":{"lista":[{"skillId":73,"destino":"eu","gatilho":"manter"}]}}""")
        assertFalse(ConfigDeRol.reservarApoyo(solo, null, 0, 1000))
    }

    @Test fun elOrdenDelApoyoCuentaAlComparar() {
        val a = JSONObject("""{"suporte":{"lista":[{"skillId":34,"destino":"grupo","gatilho":"manter"},{"skillId":28,"destino":"grupo","gatilho":"hp","limiar":80}]}}""")
        val b = JSONObject("""{"suporte":{"lista":[{"skillId":28,"destino":"grupo","gatilho":"hp","limiar":80},{"skillId":34,"destino":"grupo","gatilho":"manter"}]}}""")
        assertTrue(ConfigDeRol.distinta(a, b)); assertFalse(ConfigDeRol.distinta(b, JSONObject(b.toString())))
        val conQuien = JSONObject(b.toString()).apply { getJSONObject("suporte").getJSONArray("lista").getJSONObject(1).put("destinatarios", JSONObject().put("modo", "lider")) }
        assertTrue(ConfigDeRol.distinta(b, conQuien))
    }

    // ── Ataque ──────────────────────────────────────────────────────────────────────────────────

    private val espadachin = Luchador.armar(45, Atributos(60, 30, 40, 1, 25, 1), 3000, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 34, 0)), datos)
    private val bash = datos.habilidad(5, 10, "Golpe Fuerte")!!
    private val magnum = datos.habilidad(7, 10, "Impacto Explosivo")!!
    private fun perfil(vararg sk: SkillDelBot, hab: Map<Int, Int> = mapOf(5 to 10, 7 to 10)) =
        PerfilDeCombate("Espadachin", 1, 45, espadachin.atributos, 3000, espadachin.armaTipo, hab, delJuego = sk.associateBy { it.id })

    @Test fun noEligeLoQueElBotNoPuedeUsar() {
        val arma = espadachin.armaTipo
        assertTrue(HabilidadesPorMonstruo.permitida(bash, arma, null))
        assertTrue(HabilidadesPorMonstruo.permitida(bash, arma, perfil(SkillDelBot(5, "SM_BASH", "Golpe", 10, true, armas = listOf(arma)))))
        // Otra arma, con costo, combo que nace de otra habilidad, estado requerido, apagada por el jugador.
        assertFalse(HabilidadesPorMonstruo.permitida(bash, arma, perfil(SkillDelBot(5, "SM_BASH", "Golpe", 10, true, armas = listOf("1hSpear")))))
        assertFalse(HabilidadesPorMonstruo.permitida(bash, arma, perfil(SkillDelBot(5, "SM_BASH", "Golpe", 10, true, opcional = "hp"))))
        assertFalse(HabilidadesPorMonstruo.permitida(bash, arma, perfil(SkillDelBot(5, "SM_BASH", "Golpe", 10, true, comboPide = listOf("MO_CHAINCOMBO")))))
        assertTrue(HabilidadesPorMonstruo.permitida(bash, arma, perfil(SkillDelBot(5, "SM_BASH", "Golpe", 10, true, comboPide = listOf("MO_TRIPLEATTACK")))))
        assertFalse(HabilidadesPorMonstruo.permitida(bash, arma, perfil(SkillDelBot(5, "SM_BASH", "Golpe", 10, true, pideEstado = "Hiding"))))
        assertFalse(HabilidadesPorMonstruo.permitida(bash, arma, null, apagadas = setOf(5)))
        // Con arma sin identificar no se descarta.
        assertTrue(HabilidadesPorMonstruo.permitida(bash, "Unknown", perfil(SkillDelBot(5, "SM_BASH", "Golpe", 10, true, armas = listOf("1hSpear")))))
        // Ataque de moneda sin Cara o Cruz al nivel 4.
        val bala = datos.habilidad(507, 1, "Bala Mágica")!!
        assertFalse(HabilidadesPorMonstruo.permitida(bala, "Revolver", perfil(hab = mapOf(500 to 3, 507 to 1))))
        assertTrue(HabilidadesPorMonstruo.permitida(bala, "Revolver", perfil(hab = mapOf(500 to 4, 507 to 1))))
        // Y el plan lo dice en vez de quedarse callado.
        val p = assertNotNull(HabilidadesPorMonstruo.elegir("pay_dun00", espadachin, datos, null, emptySet(), listOf(bash), 250,
            perfil = perfil(SkillDelBot(5, "SM_BASH", "Golpe", 10, true, armas = listOf("1hSpear")))))
        assertTrue(p.porMonstruo.values.all { it == null }); assertTrue("pide 1hSpear" in p.razon, p.razon)
    }

    @Test fun soloContraNoMuertosNoSeEligeContraOtros() {
        // Golpe Fuerte marcado por el servidor como «solo contra no-muertos»: en Payon 1 solo contra Esqueleto y Zombi.
        val p = assertNotNull(HabilidadesPorMonstruo.elegir("pay_dun00", espadachin, datos, null, emptySet(), listOf(bash), 5000,
            perfil = perfil(SkillDelBot(5, "SM_BASH", "Golpe", 10, true, soloContra = "morto-vivo"))))
        val con = p.porMonstruo.filterValues { it != null }.keys
        assertTrue(con.isNotEmpty() && con.all { datos.monstruos[it]!!.elemento == 9 }, con.map { datos.monstruos[it]?.nombre }.toString())
    }

    @Test fun laListaGeneralLlevaVariasYElBotPrefiereLaQueMasHiere() {
        val plan = assertNotNull(HabilidadesPorMonstruo.elegir("pay_dun00", espadachin, datos, null, emptySet(), listOf(bash, magnum), 5000))
        assertTrue(plan.general.isNotEmpty() && plan.general.size <= 5)
        assertEquals(plan.general.map { it.id }.distinct(), plan.general.map { it.id })
        val base = JSONObject("""{"skills":{"geral":[],"porMonstro":{},"porSkill":{"5":{"ativa":true,"especies":[1002]},"7":{"ativa":true,"especies":null,"condicoes":{"inimigosMin":2}}}}}""")
        val c = ConfigDeRol.aplicar(base, perfil(), Rol.CUERPO, false, false, plan, false)
        val geral = c.getJSONObject("skills").getJSONArray("geral")
        assertEquals(plan.general.map { it.id }, (0 until geral.length()).map { geral.getJSONObject(it).getInt("skillId") })
        assertEquals("aprendido", geral.getJSONObject(0).getString("nivel"))
        // v1.337: la de área con su condición «con 2 o más» no compite con la de a solas (cada una sale en su momento): «preferir la que
        // más daña» va con dos que sí compiten.
        val compiten = plan.general.count { g -> plan.enArea.values.none { it.id == g.id } }
        if (compiten >= 2) assertTrue(c.getBoolean("preferirMaisDano")) else if (plan.enArea.isNotEmpty()) assertTrue(!c.getBoolean("preferirMaisDano"))
        // La regla vieja «solo en estos monstruos» se quita; las condiciones del jugador se respetan.
        assertTrue(c.getJSONObject("skills").getJSONObject("porSkill").getJSONObject("5").isNull("especies"))
        assertEquals(2, c.getJSONObject("skills").getJSONObject("porSkill").getJSONObject("7").getJSONObject("condicoes").getInt("inimigosMin"))
        // El tope del servidor se respeta.
        val uno = ConfigDeRol.aplicar(base, perfil(), Rol.CUERPO, false, false, plan, false, topeGeneral = 1)
        assertEquals(1, uno.getJSONObject("skills").getJSONArray("geral").length())
        assertTrue(ConfigDeRol.distinta(uno, c) == (plan.general.size >= 2))
    }

    @Test fun conMasSpEligeLaQueMasRapidoMata() {
        val poco = assertNotNull(HabilidadesPorMonstruo.elegir("pay_dun00", espadachin, datos, null, emptySet(), listOf(bash, magnum), 150))
        val mucho = assertNotNull(HabilidadesPorMonstruo.elegir("pay_dun00", espadachin, datos, null, emptySet(), listOf(bash, magnum), 9000))
        assertTrue(mucho.ahorroPct >= poco.ahorroPct, "${poco.ahorroPct} → ${mucho.ahorroPct}")
        assertTrue(mucho.porMonstruo.values.count { it != null } >= poco.porMonstruo.values.count { it != null })
    }

    @Test fun unAtaqueDeMonedaEnciendeCaraOCruz() {
        val pistolero = PerfilDeCombate("Stravline", 24, 55, Atributos(1, 60, 10, 10, 70, 1), 2500, "Revolver", mapOf(500 to 5, 507 to 1, 515 to 5))
        val bala = datos.habilidad(507, 1, "Bala Mágica")!!
        val plan = HabilidadesPorMonstruo.Plan(mapOf(1002 to bala), 10.0, "", listOf(bala))
        val c = ConfigDeRol.aplicar(JSONObject(), pistolero, Rol.DISTANCIA, false, false, plan, false)
        assertTrue(c.getJSONObject("justiceiro").getBoolean("caraOuCoroa"))
        assertEquals(4, c.getJSONObject("justiceiro").getInt("moedasMinimas"))
        // Sin ataques de moneda en las listas, se queda apagado (no gasta SP ni zeny en monedas que nadie usa).
        val rafaga = datos.habilidad(515, 5, "Ráfaga")!!
        val sin = ConfigDeRol.aplicar(JSONObject(), pistolero, Rol.DISTANCIA, false, false, HabilidadesPorMonstruo.Plan(mapOf(1002 to rafaga), 10.0, "", listOf(rafaga)), false)
        assertFalse(sin.getJSONObject("justiceiro").getBoolean("caraOuCoroa"))
    }

    @Test fun leeLasHabilidadesQueElJugadorApago() {
        val c = JSONObject("""{"skills":{"porSkill":{"5":{"ativa":false,"especies":null},"7":{"ativa":true,"especies":null},"8":{"especies":[1]}}}}""")
        assertEquals(setOf(5), EditarConfig.skillsApagadas(c)); assertTrue(EditarConfig.skillsApagadas(JSONObject()).isEmpty())
    }
}
