package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RolesTest {
    private val datos = DatosDelJuego.delRecurso()
    @Test fun reservaSpConHisteresisYApoyoIntacto() {
        val previo = JSONObject("""{"modoDeAtaque":"skills-e-basico"}""")
        val deseado = JSONObject("""{"modoDeAtaque":"skills-e-basico","suporte":{"lista":[{"skillId":249}]}}""")
        assertTrue(ConfigDeRol.reservarSp(deseado, previo, 0, 459))
        assertEquals("apenas-basico", EditarConfig.modo(deseado))
        assertEquals(249, deseado.getJSONObject("suporte").getJSONArray("lista").getJSONObject(0).getInt("skillId"))
        val otro = EditarConfig.modoDeAtaque(deseado, "skills-e-basico")
        assertTrue(ConfigDeRol.reservarSp(otro, deseado, 150, 459))
        val listo = EditarConfig.modoDeAtaque(deseado, "skills-e-basico")
        assertTrue(!ConfigDeRol.reservarSp(listo, deseado, 220, 459))
    }
    @Test fun quienSoloAtacaNoPausaSusAtaquesPorElSp() {
        // Un pistolero con Rastrear el Objetivo y sin apoyos: con el SP en 0 sigue en «skills-e-basico» (el bot del juego
        // golpea normal mientras recupera); antes quedaba hasta 5 min a golpes con el SP lleno.
        val c = JSONObject("""{"modoDeAtaque":"skills-e-basico","skills":{"geral":[{"skillId":512}]}}""")
        assertTrue(!ConfigDeRol.reservarSp(c, JSONObject(), 0, 114))
        assertEquals("skills-e-basico", EditarConfig.modo(c))
        // Y una pausa vieja se levanta aunque el SP esté bajo (no hay apoyos para los que guardarlo).
        val pausado = JSONObject("""{"modoDeAtaque":"apenas-basico","skills":{"geral":[{"skillId":512}]}}""")
        assertTrue(!ConfigDeRol.reservarSp(pausado, pausado, 10, 114))
        assertEquals("skills-e-basico", EditarConfig.modo(pausado))
        // Salvo que el plan haya decidido golpes (reanudar = false).
        val porPlan = JSONObject("""{"modoDeAtaque":"apenas-basico","skills":{"geral":[{"skillId":512}]}}""")
        assertTrue(!ConfigDeRol.reservarSp(porPlan, porPlan, 100, 114, reanudar = false))
        assertEquals("apenas-basico", EditarConfig.modo(porPlan))
    }
    @Test fun pocionesSpSiguenDisponiblesConAtaquesEnPausa() {
        val c = JSONObject("""{"modoDeAtaque":"skills-e-basico","skills":{"geral":[{"skillId":502}]},"curaComoAtaque":true}""")
        assertTrue(ConfigDeRol.reservarSp(c, JSONObject(), 0, 459))
        assertTrue(!c.getBoolean("curaComoAtaque"))
        assertTrue(LecturaCombate.ataques(c).isEmpty())
        assertEquals(setOf(502), LecturaCombate.ataques(c, incluirPausados = true))
        val con = ConfigDeRol.pocionesSp(c, Rol.DISTANCIA, listOf(505), 459)!!
        assertEquals(listOf(505), EditarConfig.pocionesDe(con, "pocoesSp").first)
    }
    @Test fun aprendeRechazoSinBorrarAtaquesNiOtrosApoyos() {
        val c = JSONObject("""{"modoDeAtaque":"skills-e-basico","skills":{"geral":[{"skillId":502}]},"suporte":{"lista":[{"skillId":506},{"skillId":34}]}}""")
        val r = RechazosConfig()
        assertEquals(listOf(506), r.aprender(c, listOf("suporte.lista[0] · habilidade não pode entrar no suporte automático")))
        val n = r.limpiar(c)
        assertEquals(34, n.getJSONObject("suporte").getJSONArray("lista").getJSONObject(0).getInt("skillId"))
        assertEquals(listOf(502), EditarConfig.skillsDe(n))
        assertEquals(emptyList(), r.aprender(c, listOf("suporte.lista[0] · nível inválido")))
        r.rechazada(c); assertTrue(r.bloqueada(c)); assertTrue(!r.bloqueada(n))
    }
    private fun perfil(n: String, clase: Int, a: Atributos, hp: Int = 2000, arma: String = "2hSword", hab: Map<Int, Int> = emptyMap(), nivel: Int = 60) =
        PerfilDeCombate(n, clase, nivel, a, hp, arma, hab)

    @Test
    fun `detecta el papel por clase, atributos y arma`() {
        assertEquals(Rol.TANQUE, DecisorDeRoles.rolNatural(perfil("t", 14, Atributos(40, 10, 70, 10, 30, 1))).first)       // Cruzado de VIT
        assertEquals(Rol.CUERPO, DecisorDeRoles.rolNatural(perfil("k", 7, Atributos(80, 30, 30, 1, 40, 1))).first)         // Caballero de STR
        assertEquals(Rol.APOYO, DecisorDeRoles.rolNatural(perfil("p", 8, Atributos(1, 20, 30, 80, 30, 1), arma = "Mace", hab = mapOf(28 to 10))).first)
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.rolNatural(perfil("bp", 8, Atributos(70, 30, 30, 30, 40, 1), arma = "Mace", hab = mapOf(28 to 10))).first)
        assertEquals(Rol.MAGO, DecisorDeRoles.rolNatural(perfil("m", 9, Atributos(1, 1, 30, 90, 60, 1), arma = "Staff")).first)
        assertEquals(Rol.DISTANCIA, DecisorDeRoles.rolNatural(perfil("h", 11, Atributos(10, 40, 20, 10, 90, 1), arma = "Bow")).first)
        assertEquals(Rol.DISTANCIA, DecisorDeRoles.rolNatural(perfil("r", 17, Atributos(10, 40, 20, 10, 80, 1), arma = "Bow")).first)
    }

    @Test
    fun `en grupo hay un solo tanque, el que más aguanta, y solo nadie es apoyo puro`() {
        val kn = perfil("Spacing", 7, Atributos(60, 10, 40, 1, 40, 1), hp = 3500)
        val bs = perfil("Herrero", 10, Atributos(70, 50, 20, 1, 40, 1), hp = 2200, arma = "2hAxe")
        val pr = perfil("Cura", 8, Atributos(1, 20, 30, 80, 30, 1), arma = "Mace", hab = mapOf(28 to 10))
        val tres = DecisorDeRoles.asignar(listOf(kn, bs, pr))
        assertEquals(Rol.TANQUE, tres["Spacing"]!!.rol)
        assertEquals(Rol.CUERPO, tres["Herrero"]!!.rol)
        assertEquals(Rol.APOYO, tres["Cura"]!!.rol)
        assertEquals(1, tres.values.count { it.rol == Rol.TANQUE })
        // Un ladrón frágil con un sacerdote: no se vuelve tanque (no aguanta más que el sacerdote).
        val ladron = perfil("Relekr", 6, Atributos(16, 22, 5, 1, 11, 1), hp = 210, arma = "Dagger", nivel = 17)
        val acolito = perfil("SWATSKN", 4, Atributos(1, 10, 20, 40, 20, 1), hp = 300, arma = "Mace", hab = mapOf(28 to 10), nivel = 18)
        assertEquals(Rol.CUERPO, DecisorDeRoles.asignar(listOf(ladron, acolito))["Relekr"]!!.rol)
        // Dos que pegan cuerpo a cuerpo, sin nadie a quien proteger: ninguno se vuelve tanque.
        val dos = DecisorDeRoles.asignar(listOf(kn, bs))
        assertTrue(dos.values.none { it.rol == Rol.TANQUE })
        // Solo el sacerdote: apoya y ataca.
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.asignar(listOf(pr))["Cura"]!!.rol)
        // Dos tanques naturales: queda uno.
        val cr1 = perfil("C1", 14, Atributos(40, 10, 80, 10, 30, 1), hp = 5000); val cr2 = perfil("C2", 14, Atributos(40, 10, 70, 10, 30, 1), hp = 4000)
        val dosT = DecisorDeRoles.asignar(listOf(cr1, cr2, pr))
        assertEquals(Rol.TANQUE, dosT["C1"]!!.rol); assertEquals(Rol.CUERPO, dosT["C2"]!!.rol)
    }

    @Test
    fun `elige la habilidad contra cada monstruo y reparte el SP donde más ahorra`() {
        val yo = Luchador.armar(49, Atributos(52, 10, 30, 1, 30, 1), 1518, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 34, 0)), datos)
        val bash = datos.habilidad(5, 10, "Golpe Fulminante")!!
        val magnum = datos.habilidad(7, 10, "Explosión Mágnum")!!
        val mucho = assertNotNull(HabilidadesPorMonstruo.elegir("pay_dun00", yo, datos, null, emptySet(), listOf(bash, magnum), spMax = 2000))
        val poco = assertNotNull(HabilidadesPorMonstruo.elegir("pay_dun00", yo, datos, null, emptySet(), listOf(bash, magnum), spMax = 60))
        println("SP alto: ${mucho.razon}\nSP bajo: ${poco.razon}")
        assertTrue(mucho.porMonstruo.values.count { it != null } >= poco.porMonstruo.values.count { it != null })
        assertTrue(mucho.ahorroPct >= poco.ahorroPct)
        assertTrue(mucho.porMonstruo.isNotEmpty())
    }

    @Test
    fun `la config de rol pone postura, apoyo y habilidad por monstruo sin borrar lo tuyo`() {
        val base = JSONObject("""{"modoDeAtaque":"skills-e-basico","postura":{"tipo":"melee-dps"},"skills":{"geral":[],"porSkill":{},"porMonstro":{}},"suporte":{"lista":[{"skillId":999,"destino":"eu","gatilho":"manter"}]}}""")
        val pr = perfil("Cura", 8, Atributos(1, 20, 30, 80, 30, 1), arma = "Mace", hab = mapOf(28 to 10, 34 to 10, 54 to 4, 73 to 5))
        val plan = HabilidadesPorMonstruo.Plan(mapOf(1015 to datos.habilidad(156, 1, "Luz Divina"), 1031 to null), 20.0, "")
        val c = ConfigDeRol.aplicar(base, pr, Rol.APOYO, enGrupo = true, hayTanque = true, plan = plan, mapaConNoMuertos = true)
        assertEquals("ranged-buff", c.getJSONObject("postura").getString("tipo"))
        val lista = c.getJSONObject("suporte").getJSONArray("lista")
        val porId = (0 until lista.length()).associate { lista.getJSONObject(it).getInt("skillId") to lista.getJSONObject(it) }
        assertTrue(999 in porId) // lo que pusiste se queda
        assertEquals("hp", porId[28]!!.getString("gatilho")); assertEquals(80, porId[28]!!.getInt("limiar")); assertEquals("grupo", porId[28]!!.getString("destino"))
        // El juego no acepta destinatarios «todos»: el grupo va solo en el destino.
        assertTrue(porId.values.none { it.has("destinatarios") })
        assertEquals("morto", porId[54]!!.getString("gatilho"))
        assertTrue(73 in porId) // Kyrie al grupo porque hay tanque
        // El apoyo puro nunca ataca: sin curar como ataque y sin lista de ataque.
        assertTrue(!c.getBoolean("curaComoAtaque"))
        assertEquals(0, c.getJSONObject("skills").getJSONObject("porMonstro").length())
        assertEquals(0, c.getJSONObject("skills").getJSONArray("geral").length())
        // El de apoyo y ataque sí usa la habilidad por monstruo y cura como ataque contra no-muertos.
        val ataque = ConfigDeRol.aplicar(base, pr, Rol.APOYO_ATAQUE, enGrupo = true, hayTanque = true, plan = plan, mapaConNoMuertos = true)
        assertTrue(ataque.getBoolean("curaComoAtaque"))
        val pm = ataque.getJSONObject("skills").getJSONObject("porMonstro")
        assertEquals(156, pm.getJSONObject("1015").getJSONArray("lista").getJSONObject(0).getInt("skillId"))
        assertEquals(0, pm.getJSONObject("1031").getJSONArray("lista").length())
        assertTrue(ConfigDeRol.distinta(base, c))
        assertTrue(!ConfigDeRol.distinta(JSONObject(c.toString()), c))
        // Solo, sin grupo: nada de resucitar, y las curas en uno mismo.
        val solo = ConfigDeRol.aplicar(base, pr, Rol.APOYO_ATAQUE, enGrupo = false, hayTanque = false, plan = null, mapaConNoMuertos = false)
        val l2 = solo.getJSONObject("suporte").getJSONArray("lista")
        val ids2 = (0 until l2.length()).map { l2.getJSONObject(it) }
        assertTrue(ids2.none { it.getInt("skillId") == 54 })
        assertEquals("eu", ids2.first { it.getInt("skillId") == 28 }.getString("destino"))
    }

    @Test
    fun `usa lo que dice el juego de cada habilidad de apoyo aunque no esté en la tabla propia`() {
        val base = JSONObject("""{"postura":{"tipo":"melee-dps"},"skills":{"geral":[],"porMonstro":{}},"suporte":{"lista":[]}}""")
        val pr = PerfilDeCombate("Cura", 8, 60, Atributos(1, 20, 30, 80, 30, 1), 2000, "Mace", mapOf(28 to 10, 9999 to 3, 34 to 10),
            apoyosDelJuego = mapOf(9999 to ("cura" to true), 34 to ("buff" to true)), nombres = mapOf(9999 to "Cura Nueva", 28 to "Curar", 34 to "Bendición"))
        val l = ConfigDeRol.apoyos(pr, Rol.APOYO, enGrupo = true, hayTanque = false)
        val porId = l.associateBy { it.getInt("skillId") }
        assertEquals("hp", porId[9999]!!.getString("gatilho")); assertEquals("grupo", porId[9999]!!.getString("destino"))
        assertTrue(28 in porId && 34 in porId)
        assertTrue(ConfigDeRol.resumenApoyo(l, pr).contains("Cura Nueva → grupo al 70% de HP"))
        val c = ConfigDeRol.aplicar(base, pr, Rol.APOYO, true, false, null, false)
        assertEquals("ranged-buff", c.getJSONObject("postura").getString("tipo"))
        assertEquals(3, c.getJSONObject("suporte").getJSONArray("lista").length())
    }

    @Test
    fun `encender caza es un cambio de configuracion`() {
        val a = JSONObject("""{"cacar":false,"postura":{"tipo":"ranged-buff-ataque"}}""")
        val b = EditarConfig.cazar(a,true)
        assertTrue(ConfigDeRol.distinta(a,b))
        assertTrue(!ConfigDeRol.distinta(b,JSONObject(b.toString())))
    }

    @Test
    fun `cambiar los monstruos ignorados cuenta como config distinta`() {
        val a = JSONObject("""{"especiesVetadas":[1002],"postura":{"tipo":"tank"}}""")
        val b = EditarConfig.evitar(a, listOf(1002, 1031))
        assertTrue(ConfigDeRol.distinta(a, b))
        assertTrue(!ConfigDeRol.distinta(b, EditarConfig.evitar(a, listOf(1031, 1002))))
    }

    @Test
    fun `pistolero usa monedas del bot nativo sin fingir DPS ni borrar ataques`() {
        val p = PerfilDeCombate("Stravline", null, 53, Atributos(1,50,1,5,59,1), 1587, "Revolver",
            mapOf(500 to 4,502 to 1,506 to 1,509 to 10,510 to 10,511 to 10),
            ataquesDelJuego = setOf(502))
        val plan = HabilidadesPorMonstruo.Plan(mapOf(1008 to null), 0.0, "golpe normal")
        val cfg = ConfigDeRol.aplicar(JSONObject(), p, Rol.DISTANCIA, true, true, plan, false)
        val skills = cfg.getJSONObject("skills")
        val monedas=cfg.getJSONObject("justiceiro")
        assertTrue(monedas.getBoolean("caraOuCoroa"))
        assertEquals(4,monedas.getInt("moedasMinimas"))
        assertTrue(!monedas.getBoolean("aumentarPrecisao"))
        val bajo=ConfigDeRol.aplicar(JSONObject(),p.copy(habilidades=p.habilidades+(500 to 2)),Rol.DISTANCIA,true,true,plan,false)
        assertTrue(!bajo.getJSONObject("justiceiro").getBoolean("caraOuCoroa"))
        assertTrue(502 !in LecturaCombate.ataques(bajo))
        assertEquals("skills-e-basico", cfg.getString("modoDeAtaque"))
        assertEquals(502, skills.getJSONArray("geral").getJSONObject(0).getInt("skillId"))
        val mob = skills.getJSONObject("porMonstro").getJSONObject("1008")
        assertEquals(false, mob.getBoolean("herdar"))
        assertEquals(502, mob.getJSONArray("lista").getJSONObject(0).getInt("skillId"))
        val apoyo = cfg.getJSONObject("suporte").getJSONArray("lista")
        assertEquals(0, apoyo.length())
        // Reproduce v109: incluso una entrada residual o anunciada como buff no debe invalidar toda la config.
        val vieja = JSONObject("""{"suporte":{"lista":[{"skillId":506},{"skillId":500}]}}""")
        val anunciado = p.copy(apoyosDelJuego = mapOf(500 to ("buff" to false), 506 to ("buff" to false)))
        val reparada = ConfigDeRol.aplicar(vieja, anunciado, Rol.DISTANCIA, true, true, plan, false)
        assertEquals(0, reparada.getJSONObject("suporte").getJSONArray("lista").length())
        assertEquals(502, reparada.getJSONObject("skills").getJSONArray("geral").getJSONObject(0).getInt("skillId"))
        assertEquals("skills-e-basico", reparada.getString("modoDeAtaque"))
        assertTrue(!ReglasHabilidades.ataqueSimulable(502))
        assertTrue(!ConfigDeRol.distinta(cfg, ConfigDeRol.aplicar(cfg,p,Rol.DISTANCIA,true,true,plan,false)))
        for (no in listOf(p.copy(ataquesDelJuego = emptySet()), p.copy(armaTipo = "Bow"), p.copy(habilidades = mapOf(502 to 1)))) {
            val c = ConfigDeRol.aplicar(JSONObject(), no, Rol.DISTANCIA, true, true, plan, false)
            assertEquals("apenas-basico", c.getString("modoDeAtaque"))
            assertEquals(0, c.getJSONObject("skills").getJSONArray("geral").length())
        }
        val puro = ConfigDeRol.aplicar(JSONObject(), p, Rol.APOYO, true, true, plan, false)
        assertEquals("apenas-basico", puro.getString("modoDeAtaque"))
    }
}
