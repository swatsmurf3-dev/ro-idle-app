package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.337: el bot pelea como calcula la app. La app ya contaba con que el golpe en área sale con 2 o más enemigos, pero la lista que le
 * mandaba al bot no llevaba esa condición; le lanzaba la habilidad al nivel aprendido al que cae con menos, y guardaba el SP para los
 * apoyos con una pausa propia que llegaba tarde. Ahora escribe en la config lo que el bot del juego ya ofrece: «Inimigos em luta com
 * você» (guía «Configuração do Bot»), «Nível fixo» y «Guardar SP para os buffs» (nota 1.0.7).
 */
class ElBotPeleaComoCalculaV337Test {
    private val datos = DatosDelJuego.delRecurso()
    private val t = datos.combate!!
    private val espadachin = Luchador.armar(45, Atributos(60, 30, 40, 1, 25, 1), 3000, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 34, 0)), datos)
    private val mago = Luchador.armar(50, Atributos(1, 1, 10, 80, 50, 1), 1500, emptyMap(), emptyList(), datos)
    private val golpe = datos.habilidad(5, 10, "Golpe Fulminante")!!
    private val impacto = datos.habilidad(7, 10, "Impacto Explosivo")!!
    private val lanzas = datos.habilidad(19, 10, "Lanzas de Fuego")!!
    private val perfilEspadachin = PerfilDeCombate("Espadachin", 1, 45, espadachin.atributos, 3000, espadachin.armaTipo, mapOf(5 to 10, 7 to 10))
    private val perfilMago = PerfilDeCombate("Mago", 2, 50, mago.atributos, 1500, mago.armaTipo, mapOf(19 to 10))

    private fun planEspadachin(mapa: String, sp: Int) = assertNotNull(HabilidadesPorMonstruo.elegir(mapa, espadachin, datos, null, emptySet(), listOf(golpe, impacto), sp))
    private fun configEspadachin(plan: HabilidadesPorMonstruo.Plan, base: JSONObject = JSONObject()) =
        ConfigDeRol.aplicar(base, perfilEspadachin, Rol.CUERPO, false, false, plan, false)
    private fun lista(c: JSONObject, mob: Int) = c.getJSONObject("skills").getJSONObject("porMonstro").getJSONObject(mob.toString()).getJSONArray("lista")
        .let { l -> (0 until l.length()).map { l.getJSONObject(it) } }
    private fun condiciones(c: JSONObject, id: Int): JSONObject? = c.getJSONObject("skills").optJSONObject("porSkill")?.optJSONObject(id.toString())?.optJSONObject("condicoes")
    private fun pelea(yo: Luchador, mapa: String, mob: Int) =
        MotorDeCaza.rendimiento(mapa, yo, datos, null, emptySet(), Pociones.de(emptyList(), datos), 1.0, corregir = false)!!.peleas.first { it.monstruo.id == mob }

    // ── El nivel que basta ───────────────────────────────────────────────────────────────────────────────────────────────

    @Test fun elMagoLeLanzaAlPoringLasLanzasDelNivelQueBasta() {
        val plan = assertNotNull(HabilidadesPorMonstruo.elegir("pay_fild04", mago, datos, null, emptySet(), listOf(lanzas), 600))
        val contraElPoring = assertNotNull(plan.porMonstruo[1002], plan.razon)
        assertEquals(19, contraElPoring.id)
        assertTrue(contraElPoring.nivel < 10, plan.razon)
        // Mata igual de rápido (antes, con el lanzamiento del nivel 10) y gasta menos.
        val p = pelea(mago, "pay_fild04", 1002)
        val entero = EstrategiaDeHabilidades.peleaCon(mago, p, lanzas, t)
        val menor = EstrategiaDeHabilidades.peleaCon(mago, p, contraElPoring, t)
        assertTrue(menor.segundos <= entero.segundos && menor.sp < entero.sp, "$menor contra $entero")
        assertTrue("de 10" in plan.razon, plan.razon)
        // En la lista del Poring va el nivel fijo, como lo guarda el bot del juego.
        val c = ConfigDeRol.aplicar(JSONObject(), perfilMago, Rol.MAGO, false, false, plan, false)
        assertEquals(contraElPoring.nivel, lista(c, 1002).single().getInt("nivel"))
        // La lista general (los que no están en el plan) sigue con el nivel aprendido.
        assertEquals("aprendido", c.getJSONObject("skills").getJSONArray("geral").getJSONObject(0).getString("nivel"))
    }

    @Test fun elNivelMenorMataEnLosMismosUsosAunConUnQuintoMasDeVida() {
        for (mapa in listOf("pay_fild04", "pay_dun00", "gef_fild10", "orcsdun01", "iz_dun00", "anthell01")) {
            val plan = assertNotNull(HabilidadesPorMonstruo.elegir(mapa, mago, datos, null, emptySet(), listOf(lanzas), 600))
            for ((mob, h) in plan.porMonstruo) {
                if (h == null || h.nivel >= 10) continue
                val p = pelea(mago, mapa, mob)
                val duro = p.copy(monstruo = p.monstruo.copy(hp = kotlin.math.ceil(p.monstruo.hp * HabilidadesPorMonstruo.MARGEN_DE_NIVEL).toInt()))
                val entero = EstrategiaDeHabilidades.peleaCon(mago, p, lanzas, t)
                assertTrue(EstrategiaDeHabilidades.peleaCon(mago, duro, h, t).usos <= entero.usos, "$mapa ${p.monstruo.nombre}: nivel ${h.nivel}")
                assertTrue(EstrategiaDeHabilidades.peleaCon(mago, p, h, t).segundos <= entero.segundos + 1e-6, "$mapa ${p.monstruo.nombre}: nivel ${h.nivel}")
            }
        }
    }

    @Test fun aIgualGastoSeQuedaConElNivelMasAlto() {
        // El Golpe Fulminante gasta 8 de SP del 1 al 5 y 15 del 6 al 10: contra la Hidra basta con el de 8, y de esos, el 5.
        val plan = planEspadachin("iz_dun00", 2000)
        val contraLaHidra = assertNotNull(plan.porMonstruo[1068], plan.razon)
        assertEquals(5, contraLaHidra.id)
        assertEquals(5, contraLaHidra.nivel, plan.razon)
        assertEquals(8, contraLaHidra.sp)
        assertEquals(5, lista(configEspadachin(plan), 1068).single().getInt("nivel"))
        // Contra los que no, el aprendido.
        val entero = plan.porMonstruo.entries.first { it.value?.id == 5 && it.value?.nivel == 10 }.key
        assertEquals("aprendido", lista(configEspadachin(plan), entero).first { it.getInt("skillId") == 5 }.getString("nivel"))
    }

    @Test fun laQueGastaLoMismoEnTodosLosNivelesNoSeToca() {
        // El Impacto Explosivo gasta 30 de SP en todos sus niveles: bajarlo no ahorra nada.
        val p = pelea(espadachin, "pay_fild04", 1002)
        assertEquals(10, HabilidadesPorMonstruo.nivelQueBasta(espadachin, p, impacto, datos, t).nivel)
    }

    // ── La de área, con 2 o más ──────────────────────────────────────────────────────────────────────────────────────────

    @Test fun elGolpeEnAreaSaleSoloConDosOMasEnemigos() {
        val plan = planEspadachin("pay_dun00", 150)
        assertEquals(mapOf(1015 to 5), plan.porMonstruo.filterValues { it != null }.mapValues { it.value!!.id }, plan.razon)
        assertEquals(setOf(1015), plan.enArea.keys, plan.razon)
        assertEquals(7, plan.enArea.getValue(1015).id)
        assertTrue("con 2 o más enemigos, Impacto Explosivo" in plan.razon, plan.razon)
        val c = configEspadachin(plan)
        // En la lista del Zombi: primero la de área y después la de a solas.
        assertEquals(listOf(7, 5), lista(c, 1015).map { it.getInt("skillId") })
        // La de área, con 2 o más peleando con él; la de a solas, con 1 (la de área la acompaña en todas sus listas).
        assertEquals(2, assertNotNull(condiciones(c, 7)).getInt("inimigosMin"))
        assertFalse(condiciones(c, 7)!!.has("inimigosMax"))
        assertEquals(1, assertNotNull(condiciones(c, 5)).getInt("inimigosMax"))
        assertFalse(condiciones(c, 5)!!.has("inimigosMin"))
        // La regla nueva nace como las del juego: encendida y contra todos.
        val regla = c.getJSONObject("skills").getJSONObject("porSkill").getJSONObject("7")
        assertTrue(regla.getBoolean("ativa") && regla.isNull("especies"))
        // En la general va también, para que la de a solas no quede sola contra 2 o más.
        val geral = c.getJSONObject("skills").getJSONArray("geral").let { g -> (0 until g.length()).map { g.getJSONObject(it).getInt("skillId") } }
        assertTrue(geral.containsAll(listOf(5, 7)), geral.toString())
        assertEquals("skills-e-basico", EditarConfig.modo(c))
        // No compiten (cada una sale en su momento): el bot no tiene que «preferir la que más daña», que dejaría la de área de lado.
        assertFalse(c.getBoolean("preferirMaisDano"))
    }

    @Test fun dondeTodosCaenAGolpesLaDeAreaIgualSaleCuandoSeJuntan() {
        // En el Campo de Payon caen en 1 o 2 golpes: a solas, golpe normal; con 2 o más encima, el Impacto Explosivo los tumba juntos.
        val plan = planEspadachin("pay_fild04", 150)
        assertTrue(plan.porMonstruo.values.all { it == null }, plan.razon)
        assertTrue(plan.enArea.isNotEmpty() && plan.enArea.values.all { it.id == 7 }, plan.razon)
        val c = configEspadachin(plan, JSONObject("""{"modoDeAtaque":"apenas-basico"}"""))
        assertEquals("skills-e-basico", EditarConfig.modo(c))
        val mob = plan.enArea.keys.first()
        assertEquals(listOf(7), lista(c, mob).map { it.getInt("skillId") })
        assertEquals(2, condiciones(c, 7)!!.getInt("inimigosMin"))
    }

    @Test fun laDeASolasNoSeQuedaSinSalirDondeLaDeAreaNoConviene() {
        // En el Desierto de Sograt el Impacto Explosivo conviene contra el Porcellio y no contra el Lobo del Desierto: el Golpe Fulminante,
        // que va contra los dos, no puede llevar «solo con 1» (contra dos Lobos se quedaría a golpes).
        val plan = planEspadachin("moc_fild02", 2000)
        assertTrue(plan.porMonstruo.values.all { it?.id == 5 }, plan.razon)
        assertTrue(plan.enArea.isNotEmpty() && plan.enArea.size < plan.porMonstruo.size, plan.razon)
        val c = configEspadachin(plan)
        assertEquals(2, condiciones(c, 7)!!.getInt("inimigosMin"))
        assertNull(condiciones(c, 5))
        val con = plan.enArea.keys.first()
        val sin = plan.porMonstruo.keys.first { it !in plan.enArea }
        assertEquals(listOf(7, 5), lista(c, con).map { it.getInt("skillId") })
        assertEquals(listOf(5), lista(c, sin).map { it.getInt("skillId") })
    }

    @Test fun laQueElPlanUsaASolasNoLlevaLaCondicionDeOtroMapa() {
        // En el Hormiguero el Impacto Explosivo (Fuego) es el que más rinde a solas contra las hormigas (Tierra): no es «la de área».
        val plan = planEspadachin("anthell01", 2000)
        assertTrue(plan.porMonstruo.values.any { it?.id == 7 }, plan.razon)
        assertTrue(plan.enArea.isEmpty(), plan.razon)
        // Venía de un mapa donde iba «con 2 o más» (y el Golpe Fulminante «con 1»): con eso aquí no saldrían. Lo tuyo (la vida del objetivo) se queda.
        val base = JSONObject("""{"skills":{"porSkill":{"7":{"ativa":true,"especies":null,"condicoes":{"inimigosMin":2,"hpAlvoMin":50}},"5":{"ativa":true,"especies":null,"condicoes":{"inimigosMax":1}}}}}""")
        val c = configEspadachin(plan, base)
        assertFalse(condiciones(c, 7)!!.has("inimigosMin"))
        assertEquals(50, condiciones(c, 7)!!.getInt("hpAlvoMin"))
        assertNull(condiciones(c, 5))
        // Y lo ve como un cambio que hay que guardar.
        assertTrue(ConfigDeRol.diferencias(base, c).any { it.startsWith("ataques con condición") })
    }

    @Test fun siYaLaTeniasConTresOMasSeQuedaConLoTuyo() {
        val plan = planEspadachin("pay_dun00", 150)
        val base = JSONObject("""{"skills":{"porSkill":{"7":{"ativa":true,"especies":null,"condicoes":{"inimigosMin":3}}}}}""")
        assertEquals(3, condiciones(configEspadachin(plan, base), 7)!!.getInt("inimigosMin"))
    }

    @Test fun conElSpJustoLaDeAreaNoLeQuitaElSpALaQueMasRinde() {
        // En la Alcantarilla 2, con 150 de SP todo se va en el Golpe Fulminante contra la Espora; con SP de sobra, además la de área.
        assertTrue(planEspadachin("prt_sewb2", 150).enArea.isEmpty())
        assertTrue(planEspadachin("prt_sewb2", 2000).enArea.isNotEmpty())
    }

    // ── Lo que se compara para volver a guardar ──────────────────────────────────────────────────────────────────────────

    @Test fun elNivelLasCondicionesYElSpGuardadoCuentanAlComparar() {
        val plan = planEspadachin("pay_dun00", 150)
        val c = configEspadachin(plan)
        // Lo que devuelve el servidor con lo mismo (otro orden de campos, campos de más) no es distinto.
        val delServidor = JSONObject(c.toString()).put("revisao", 7)
        assertFalse(ConfigDeRol.distinta(delServidor, c))
        // Sin la condición, sí.
        val sinCondicion = JSONObject(c.toString()).also { it.getJSONObject("skills").getJSONObject("porSkill").getJSONObject("7").remove("condicoes") }
        assertTrue(ConfigDeRol.diferencias(sinCondicion, c).single().startsWith("ataques con condición"), ConfigDeRol.diferencias(sinCondicion, c).toString())
        // Con otro nivel en la lista de un monstruo, también.
        val otroNivel = JSONObject(c.toString()).also { it.getJSONObject("skills").getJSONObject("porMonstro").getJSONObject("1015").getJSONArray("lista").getJSONObject(1).put("nivel", 3) }
        assertTrue(ConfigDeRol.diferencias(otroNivel, c).single().startsWith("ataques por monstruo"), ConfigDeRol.diferencias(otroNivel, c).toString())
        // Y con «Guardar SP» encendido o no, o con otro %.
        val guarda = JSONObject(c.toString()).put("guardarSp", JSONObject().put("ligado", true).put("porcento", 30))
        assertTrue(ConfigDeRol.diferencias(c, guarda).single().startsWith("guardar SP"))
        assertTrue(ConfigDeRol.distinta(guarda, JSONObject(guarda.toString()).put("guardarSp", JSONObject().put("ligado", true).put("porcento", 60))))
        // Apagado es lo mismo que no tenerlo.
        assertFalse(ConfigDeRol.distinta(c, JSONObject(c.toString()).put("guardarSp", JSONObject().put("ligado", false).put("porcento", 30))))
    }

    // ── Guardar SP para los apoyos ───────────────────────────────────────────────────────────────────────────────────────

    private val ataca = """"modoDeAtaque":"skills-e-basico","skills":{"geral":[{"skillId":156,"nivel":"aprendido"}],"porMonstro":{}}"""
    private val cura = """{"skillId":28,"destino":"eu","gatilho":"hp","limiar":60}"""
    private val buffPropio = """{"skillId":45,"destino":"eu","gatilho":"manter"}"""
    private val buffAlGrupo = """{"skillId":34,"destino":"grupo","gatilho":"manter"}"""

    @Test fun quienAtacaYCuraGuardaSpEnElBotDelJuego() {
        for (apoyo in listOf(cura, buffAlGrupo)) {
            val c = ConfigDeRol.guardarSp(JSONObject("""{$ataca,"suporte":{"lista":[$apoyo]}}"""), Rol.APOYO_ATAQUE)
            assertTrue(ConfigDeRol.guardaSp(c), apoyo)
            assertEquals(ConfigDeRol.GUARDAR_SP_PCT, c.getJSONObject("guardarSp").getInt("porcento"))
        }
        // Curar como ataque también es para qué guardar.
        assertTrue(ConfigDeRol.guardaSp(ConfigDeRol.guardarSp(JSONObject("""{"curaComoAtaque":true,"suporte":{"lista":[]}}"""), Rol.APOYO_ATAQUE)))
    }

    @Test fun quienSoloAtacaOSoloApoyaNoGuarda() {
        // Un buff propio de quien pega (Concentrar del arquero) no vale frenar sus ataques.
        assertFalse(ConfigDeRol.guardarSp(JSONObject("""{$ataca,"suporte":{"lista":[$buffPropio]}}"""), Rol.DISTANCIA).has("guardarSp"))
        // El apoyo puro no ataca: no hay ataques que frenar.
        assertFalse(ConfigDeRol.guardarSp(JSONObject("""{$ataca,"suporte":{"lista":[$cura]}}"""), Rol.APOYO).has("guardarSp"))
        // Sin ataques en las listas, tampoco.
        assertFalse(ConfigDeRol.guardarSp(JSONObject("""{"skills":{"geral":[],"porMonstro":{}},"suporte":{"lista":[$cura]}}"""), Rol.APOYO_ATAQUE).has("guardarSp"))
    }

    @Test fun siYaLoTeniasSeQuedaConTuPorcentajeYNuncaSeApaga() {
        val tuyo = JSONObject("""{$ataca,"suporte":{"lista":[$cura]},"guardarSp":{"ligado":true,"porcento":60}}""")
        assertEquals(60, ConfigDeRol.guardarSp(tuyo, Rol.APOYO_ATAQUE).getJSONObject("guardarSp").getInt("porcento"))
        val apagado = JSONObject("""{$ataca,"suporte":{"lista":[$cura]},"guardarSp":{"ligado":false,"porcento":45}}""")
        val c = ConfigDeRol.guardarSp(apagado, Rol.APOYO_ATAQUE)
        assertTrue(ConfigDeRol.guardaSp(c))
        assertEquals(45, c.getJSONObject("guardarSp").getInt("porcento"))
        // Quien ya no tiene para qué guardar se queda como estaba: la app no lo apaga.
        val soloAtaca = JSONObject("""{$ataca,"suporte":{"lista":[$buffPropio]},"guardarSp":{"ligado":true,"porcento":30}}""")
        assertTrue(ConfigDeRol.guardaSp(ConfigDeRol.guardarSp(soloAtaca, Rol.DISTANCIA)))
    }

    @Test fun conGuardarSpEnElServidorLaAppYaNoPausaLosAtaques() {
        val quiere = { JSONObject("""{$ataca,"suporte":{"lista":[$cura]},"guardarSp":{"ligado":true,"porcento":30}}""") }
        // El servidor ya lo tiene: con el SP al 10 % la app no cambia el modo (lo frena el bot del juego, al instante).
        val conEl = quiere()
        assertFalse(ConfigDeRol.reservarSp(conEl, quiere(), 10, 100))
        assertEquals("skills-e-basico", EditarConfig.modo(conEl))
        // Todavía no lo tiene (o no lo conserva): la pausa de la app sigue, como antes.
        val sinEl = quiere()
        assertTrue(ConfigDeRol.reservarSp(sinEl, JSONObject("""{$ataca,"suporte":{"lista":[$cura]}}"""), 10, 100))
        assertEquals("apenas-basico", EditarConfig.modo(sinEl))
        // Con curar como ataque, la pausa se queda (no se sabe si el servidor la cuenta como ataque).
        val curando = quiere().put("curaComoAtaque", true)
        assertTrue(ConfigDeRol.reservarSp(curando, quiere().put("curaComoAtaque", true), 10, 100))
        assertFalse(curando.getBoolean("curaComoAtaque"))
    }

    // ── Si el servidor no acepta una regla ───────────────────────────────────────────────────────────────────────────────

    @Test fun siElServidorRechazaUnaReglaSeQuitaEsaYSeGuardaLoDemas() {
        val c = JSONObject("""{"guardarSp":{"ligado":true,"porcento":30},"skills":{"geral":[{"skillId":5,"nivel":"aprendido"}],
            "porMonstro":{"1002":{"herdar":false,"lista":[{"skillId":7,"nivel":"aprendido"},{"skillId":5,"nivel":3}]}},
            "porSkill":{"7":{"ativa":true,"especies":null,"condicoes":{"inimigosMin":2,"hpAlvoMin":50}},"5":{"ativa":true,"especies":null,"condicoes":{"inimigosMax":1}}}}}""")
        // Un problema de otra cosa no quita nada.
        val nada = RechazosConfig()
        assertTrue(nada.aprenderReglas(listOf("suporte.lista[0] · A habilidade de suporte não pode ser usada", "justiceiro.panico · esperava verdadeiro ou falso")).isEmpty())
        assertEquals(c.toString(), nada.limpiar(c).toString())
        // Las condiciones.
        val r = RechazosConfig()
        assertEquals(listOf(RechazosConfig.CONDICIONES), r.aprenderReglas(listOf("skills.porSkill.7.condicoes.inimigosMin · valor inválido")))
        assertTrue(r.aprenderReglas(listOf("skills.porSkill.5.condicoes.inimigosMax · valor inválido")).isEmpty(), "la misma regla no se aprende dos veces")
        val sinCondiciones = r.limpiar(c)
        val porSkill = sinCondiciones.getJSONObject("skills").getJSONObject("porSkill")
        assertEquals("""{"hpAlvoMin":50}""", porSkill.getJSONObject("7").getJSONObject("condicoes").toString())
        assertFalse(porSkill.getJSONObject("5").has("condicoes"))
        assertTrue(ConfigDeRol.guardaSp(sinCondiciones), "lo que no rechazó se queda")
        // El golpe de área que salía solo con 2 o más se va de la lista del monstruo: sin su condición saldría siempre.
        val listaSin = sinCondiciones.getJSONObject("skills").getJSONObject("porMonstro").getJSONObject("1002").getJSONArray("lista")
        assertEquals(1, listaSin.length())
        assertEquals(5, listaSin.getJSONObject(0).getInt("skillId")); assertEquals(3, listaSin.getJSONObject(0).getInt("nivel"))
        // «Guardar SP» y el nivel fijo.
        assertEquals(listOf(RechazosConfig.GUARDAR_SP, RechazosConfig.NIVEL_FIJO),
            r.aprenderReglas(listOf("guardarSp.porcento · fora da faixa", "skills.porMonstro.1002.lista[1].nivel · nível inválido")))
        val limpia = r.limpiar(c)
        assertFalse(ConfigDeRol.guardaSp(limpia))
        assertEquals("aprendido", limpia.getJSONObject("skills").getJSONObject("porMonstro").getJSONObject("1002").getJSONArray("lista").getJSONObject(0).getString("nivel"))
        assertEquals(setOf(RechazosConfig.CONDICIONES, RechazosConfig.GUARDAR_SP, RechazosConfig.NIVEL_FIJO), r.reglasRechazadas)
        // La original no se toca.
        assertTrue(ConfigDeRol.guardaSp(c))
    }

    @Test fun siElServidorGuardaLaConfigSinUnaReglaNoSePideMas() {
        val enviada = JSONObject("""{"guardarSp":{"ligado":true,"porcento":30},"skills":{"geral":[{"skillId":5,"nivel":"aprendido"}],
            "porMonstro":{"1002":{"herdar":false,"lista":[{"skillId":7,"nivel":"aprendido"},{"skillId":5,"nivel":3}]},
                "1015":{"herdar":false,"lista":[{"skillId":7,"nivel":"aprendido"}]}},
            "porSkill":{"7":{"ativa":true,"especies":null,"condicoes":{"inimigosMin":2}},"5":{"ativa":true,"especies":null,"condicoes":{"inimigosMax":1}}}}}""")
        // La guardó igual: nada que aprender.
        val r = RechazosConfig()
        assertTrue(r.aprenderLoQueNoGuardo(enviada, JSONObject(enviada.toString())).isEmpty())
        // La guardó sin las condiciones (lo demás, igual): no se piden más.
        val sinCondiciones = JSONObject(enviada.toString()).apply { getJSONObject("skills").put("porSkill", JSONObject()) }
        assertEquals(listOf(RechazosConfig.CONDICIONES), r.aprenderLoQueNoGuardo(enviada, sinCondiciones))
        assertTrue(r.aprenderLoQueNoGuardo(enviada, sinCondiciones).isEmpty(), "una sola vez")
        val limpia = r.limpiar(enviada)
        val por = limpia.getJSONObject("skills").getJSONObject("porMonstro")
        // Donde acompañaba a otra, el golpe de área se va; donde era la única de la lista, se queda (ahí el plan la eligió a solas).
        assertEquals(listOf(5), por.getJSONObject("1002").getJSONArray("lista").let { l -> (0 until l.length()).map { l.getJSONObject(it).getInt("skillId") } })
        assertEquals(listOf(7), por.getJSONObject("1015").getJSONArray("lista").let { l -> (0 until l.length()).map { l.getJSONObject(it).getInt("skillId") } })
        assertFalse(limpia.getJSONObject("skills").getJSONObject("porSkill").getJSONObject("7").has("condicoes"))
        // Sin «Guardar SP» y con el nivel aprendido en vez del fijo.
        val sinLasOtras = JSONObject(enviada.toString()).apply {
            remove("guardarSp")
            getJSONObject("skills").getJSONObject("porMonstro").getJSONObject("1002").getJSONArray("lista").getJSONObject(1).put("nivel", "aprendido")
        }
        assertEquals(listOf(RechazosConfig.GUARDAR_SP, RechazosConfig.NIVEL_FIJO), RechazosConfig().aprenderLoQueNoGuardo(enviada, sinLasOtras))
        // Lo que no llevaba no se aprende aunque no esté en la guardada.
        assertTrue(RechazosConfig().aprenderLoQueNoGuardo(JSONObject("""{"skills":{"geral":[]}}"""), JSONObject("{}")).isEmpty())
    }

    // ── En la sesión ──────────────────────────────────────────────────────────────────────────────

    private class EnSesion {
        val red = RedFalsa()
        val lineas = ArrayList<String>()
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { e -> if (e is Evento.Linea) lineas += e.texto }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        /** Las configs que la sesión mandó guardar ({acao: aplicar}), con su requestId. */
        fun guardados(): List<JSONObject> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_BOT_ACAO }
            .map { JSONObject(Lector(it, 4).resto()) }.filter { it.optString("verbo") == "aplicar" }
        fun contesta(pedido: JSONObject, config: JSONObject, revision: Int) = llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, JSONObject().put("v", 1).put("tipo", "resposta")
            .put("requestId", pedido.getInt("requestId")).put("ok", true).put("erro", JSONObject.NULL).put("problemas", org.json.JSONArray())
            .put("revisao", revision).put("ligado", true).put("config", config).toString()))
        init {
            s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), 1_000_000); s.alAbrir(red.ultima)
            llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
            llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
            llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Spacing", 45, 1, "prontera")), ServidorFalso.estadoDelPin(0, 2000001))
            llega(ServidorFalso.mapaAsignado(150001, "prontera.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
            llega(ServidorFalso.entradaAceptada3())
            // El estado del bot que la sesión pide al entrar: la revisión con que se guarda.
            llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"resposta","requestId":1,"ok":true,"erro":null,"problemas":[],"revisao":3,"ligado":true,"config":{"v":1,"cacar":true}}"""))
        }
    }

    private val conReglas = """{"v":1,"cacar":true,"guardarSp":{"ligado":true,"porcento":30},"skills":{"geral":[{"skillId":5,"nivel":"aprendido"}],
        "porMonstro":{"1015":{"herdar":false,"lista":[{"skillId":7,"nivel":"aprendido"},{"skillId":5,"nivel":"aprendido"}]}},
        "porSkill":{"7":{"ativa":true,"especies":null,"condicoes":{"inimigosMin":2}},"5":{"ativa":true,"especies":null,"condicoes":{"inimigosMax":1}}}}}"""

    @Test fun siElServidorLaGuardaTalCualLaSesionNoTocaNada() {
        val a = EnSesion()
        a.s.guardarConfig(JSONObject(conReglas))
        val pedido = a.guardados().single()
        a.contesta(pedido, pedido.getJSONObject("config"), 4)
        assertEquals(1, a.guardados().size)
        assertTrue(a.lineas.none { "la guardó sin" in it }, a.lineas.joinToString("\n"))
    }

    @Test fun siElServidorLaGuardaSinLasCondicionesLaSesionSacaElGolpeDeAreaDeLaLista() {
        val a = EnSesion()
        a.s.guardarConfig(JSONObject(conReglas))
        val pedido = a.guardados().single()
        // El servidor contesta que la guardó, pero sin las condiciones: el Impacto Explosivo saldría siempre.
        val guardada = JSONObject(pedido.getJSONObject("config").toString()).apply { getJSONObject("skills").put("porSkill", JSONObject()) }
        a.contesta(pedido, guardada, 4)
        assertTrue(a.lineas.any { "el servidor la guardó sin ${RechazosConfig.CONDICIONES}" in it }, a.lineas.joinToString("\n"))
        // Vuelve a guardar: el Zombie queda solo con el Golpe Fulminante; «Guardar SP», que sí guardó, sigue.
        val otra = a.guardados().also { assertEquals(2, it.size) }.last().getJSONObject("config")
        assertEquals(listOf(5), lista(otra, 1015).map { it.getInt("skillId") })
        assertNull(condiciones(otra, 7)); assertNull(condiciones(otra, 5))
        assertTrue(ConfigDeRol.guardaSp(otra))
        // Y no entra en un ciclo: con la segunda guardada tal cual, nada más.
        a.contesta(a.guardados().last(), otra, 5)
        assertEquals(2, a.guardados().size)
        // Una config posterior con condiciones sale ya sin ellas.
        a.s.guardarConfig(JSONObject(conReglas).put("cacar", false))
        assertEquals(listOf(5), lista(a.guardados().last().getJSONObject("config"), 1015).map { it.getInt("skillId") })
    }
}
