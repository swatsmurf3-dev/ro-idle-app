package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant

/** La Torre sin Fin (v1.222): la subida gratis de cada día (v1.249; antes de cada semana) con los 4 personajes, sin pagar nunca. */
class TorreTest {
    // ── Lo que manda el servidor ─────────────────────────────────────────────────────────────────

    private fun miembro(nombre: String, id: Long, clase: Int, nivel: Int = 60, lider: Boolean = false, gratis: Boolean = true, vararg motivos: String) =
        JSONObject().put("personagemId", id).put("nome", nombre).put("classe", "x").put("classeId", clase).put("nivel", nivel).put("lider", lider)
            .put("gratisDisponivel", gratis).put("ticketsNaMochila", 0).put("ticketsUsadosNaSemana", 0).put("andarAlcancadoNaSemana", 0)
            .put("nivelMaximoPagavel", 0).put("motivos", JSONArray(motivos.toList()))

    /** Los 4 de la prueba: Knight (7), Priest (8), Alchemist (18) y Assassin (12): 4 líneas distintas. */
    private fun cuatro(vararg motivos: String, gratis: Boolean = true) = listOf(
        miembro("Lider", 101, 7, lider = true, gratis = gratis, motivos = motivos), miembro("Cura", 102, 8, motivos = motivos),
        miembro("Alqui", 103, 18, motivos = motivos), miembro("Sombra", 104, 12, motivos = motivos))

    /** [diaria]: las reglas de la 1.1.16 (la entrada gratis, por día); si no, las de antes (por semana). El Server Save, el de la 1.1.17. */
    private fun janela(membros: List<JSONObject> = cuatro(), modo: String = "todos", grupo: List<String> = emptyList(), vagas: JSONObject? = null,
                       trilha: JSONObject? = null, repetidas: JSONArray? = null, diaria: Boolean = true): String = JSONObject().put("v", 1).put("tipo", "janela").put("modo", modo)
        .put("membros", JSONArray(membros)).put("motivosDoGrupo", JSONArray(grupo)).put("corridaEmAndamento", false)
        .put("niveis", JSONArray(listOf(JSONObject().put("nivel", 0).put("hpEAtaquePct", 0).put("bonusExpEDropPct", 0).put("taxaZeny", 0),
            JSONObject().put("nivel", 1).put("hpEAtaquePct", 25).put("bonusExpEDropPct", 4).put("taxaZeny", 50_000_000))))
        .put("andaresDePartida", JSONArray(listOf(1))).put("precoDoPulo", JSONObject().put("ateOAndar24", 5_000_000).put("doAndar25EmDiante", 10_000_000))
        .put("regras", (if (diaria) JSONObject().put("gratisPorDia", 1).put("ticketsPorDia", 2).put("zenyPorDia", 1).put("precoDaEntradaEmZeny", 35_000_000)
            else JSONObject().put("gratisPorSemana", 1).put("ticketsPorSemana", 2)).put("nivelMinimo", 50).put("grupoMaximo", 4)
            .put("serverSave", JSONObject().put("inicio", "10:30").put("fim", "12:00")))
        .apply { vagas?.let { put("vagas", it) }; trilha?.let { put("trilha", it) }
            repetidas?.let { put("umaClassePorGrupo", true).put("classesRepetidas", it) } }
        .toString()

    /** Las formas de entrar del día (1.1.16), como las manda el servidor: la gratis ([gratis] disponible, con [tasa]), el ticket y el zeny. */
    private fun opcoesDoDia(gratis: Boolean = true, tasa: Long = 0) = JSONArray()
        .put(JSONObject().put("com", "gratis").put("disponivel", gratis).put("entrada", 0).put("taxa", tasa).put("pulo", 0).put("total", tasa)
            .apply { if (!gratis) put("motivo", "usada-hoje") })
        .put(JSONObject().put("com", "ticket").put("disponivel", false).put("motivo", if (gratis) "use-a-gratis" else "sem-ticket")
            .put("entrada", 0).put("taxa", 0).put("pulo", 0).put("total", 0))
        .put(JSONObject().put("com", "zeny").put("disponivel", true).put("entrada", 35_000_000).put("taxa", 0).put("pulo", 0).put("total", 35_000_000))

    private fun confirmacao(nivel: Int = 0, andar: Int = 1, pagaCom: String? = "gratis", zeny: Long = 0, aceitaram: List<Long> = emptyList(),
                            opcoes: JSONArray? = null) =
        JSONObject().put("v", 1).put("tipo", "confirmacao").put("nivel", nivel).put("andarInicial", andar).apply { pagaCom?.let { put("pagaCom", it) } }
            .apply { opcoes?.let { put("opcoes", it) } }
            .put("zeny", zeny).put("prazoMs", 30_000).put("aceitaram", JSONArray(aceitaram))
            .put("membros", JSONArray(listOf(101L to "Lider", 102L to "Cura", 103L to "Alqui", 104L to "Sombra").map { (id, n) -> JSONObject().put("personagemId", id).put("nome", n) }))
            .toString()

    private fun trilha(record: Int, resgatados: Int = 0, ganhos: Int = 0, bauResgatados: Int = 0) = JSONObject().put("recordeVida", record).put("resgatados", resgatados)
        .put("expNoMaximo", false).put("bau", JSONObject().put("ganhos", ganhos).put("resgatados", bauResgatados).put("itens", JSONArray()))

    @Test fun leeLaVentanaComoElCliente() {
        val vagas = JSONObject().put("livres", 7).put("total", 10).put("pico", true).put("inicioPico", "22:00").put("fimPico", "2:00")
            .put("umaPorConta", true).put("contaSubiuNoPico", false)
        val j = Torre.leer(janela(cuatro("fora-do-mapa"), vagas = vagas, trilha = trilha(12, resgatados = 1, ganhos = 0)) ) as Torre.Janela
        assertEquals("todos", j.modo)
        assertEquals(listOf("Lider", "Cura", "Alqui", "Sombra"), j.miembros.map { it.nombre })
        assertTrue(j.miembros[0].lider); assertFalse(j.miembros[1].lider)
        assertTrue(j.miembros.all { it.gratis && it.motivos == listOf("fora-do-mapa") && it.nivel == 60 })
        assertEquals(listOf(7, 8, 18, 12), j.miembros.map { it.claseId })
        assertEquals("10:30" to "12:00", j.serverSave)
        // Por día (1.1.16: `gratisPorDia`) o por semana (`gratisPorSemana`); sin reglas, no se sabe.
        assertEquals(true, j.diaria)
        assertEquals(false, (Torre.leer(janela(diaria = false)) as Torre.Janela).diaria)
        assertNull((Torre.leer(JSONObject(janela()).apply { remove("regras") }.toString()) as Torre.Janela).diaria)
        assertEquals(50, j.nivelMinimo)
        assertEquals(Torre.Vagas(7, 10, true, true, false, "02:00"), j.vagas) // como `horaUtc` del cliente
        assertEquals(Torre.Trilha(12, 1, 0, 0), j.trilha)
        assertEquals(listOf(10), j.trilha!!.hitosPendientes)
        // Un modo que no conoce es «todos» (como `umDe` del cliente); las repetidas solo con «umaClassePorGrupo».
        val rep = JSONArray().put(JSONObject().put("linhaId", 7).put("personagemIds", JSONArray(listOf(101, 102))))
        val k = Torre.leer(janela(modo = "raro", repetidas = rep)) as Torre.Janela
        assertEquals("todos", k.modo)
        assertEquals(listOf(setOf(101L, 102L)), k.clasesRepetidas)
    }

    @Test fun loQueNoValeNoSeLee() {
        assertNull(Torre.leer("no es json"))
        assertNull(Torre.leer("""{"v":2,"tipo":"janela"}"""))
        assertNull(Torre.leer("""{"v":1}"""))
        assertNull(Torre.leer("""{"v":1,"tipo":"escolha","faltas":[]}"""))
        assertNull(Torre.leer("""{"v":1,"tipo":"aviso","texto":"   "}"""))
        // La corrida sin fase es solo el conteo de vivos.
        assertNull(Torre.leer("""{"v":1,"tipo":"corrida","vivos":3}"""))
        assertEquals(Torre.Fechar, Torre.leer("""{"v":1,"tipo":"fechar"}"""))
        assertEquals(Torre.Aviso("A subida não começou."), Torre.leer("""{"v":1,"tipo":"aviso","texto":" A subida não começou. "}"""))
        assertEquals(Torre.BauGanado(30), Torre.leer("""{"v":1,"tipo":"torre-bau-ganho","andar":30,"itens":[]}"""))
        assertNull(Torre.leer("""{"v":1,"tipo":"torre-bau-ganho","andar":31,"itens":[]}"""))
        val c = Torre.leer("""{"v":1,"tipo":"corrida","fase":"rara","andar":"7","nivelDeAmeaca":0,"vivos":3,"total":4,"membros":[{"nome":"Cura","estado":"caido"},{"nome":"Lider","estado":"???"}]}""") as Torre.Corrida
        assertEquals("andar", c.fase); assertEquals(7, c.piso); assertEquals(mapOf("Cura" to "caido", "Lider" to "vivo"), c.estados)
        val r = Torre.leer("""{"v":1,"tipo":"torre-resgate","ok":false,"entregues":[{"andar":5,"itens":[]},{"andar":30,"bau":true,"itens":[]}],"faltaram":[10,{"andar":40,"bau":true}],"motivo":"mochila-cheia","espacosQueFaltam":3}""") as Torre.Rescate
        assertEquals(listOf(5), r.entregados); assertEquals(listOf(30), r.baus); assertEquals(listOf(10), r.faltaron)
        assertEquals("mochila-cheia", r.motivo); assertEquals(3, r.espaciosQueFaltan)
    }

    @Test fun losPedidosComoElCliente() {
        fun cuerpo(b: ByteArray): JSONObject { assertEquals(Torre.CZ, Lector(b).u16()); return JSONObject(String(b, 4, b.size - 4, Charsets.UTF_8)) }
        assertEquals("""{"v":1,"acao":"abrir"}""", cuerpo(Torre.abrir()).let { JSONObject().put("v", it.getInt("v")).put("acao", it.getString("acao")).toString() })
        cuerpo(Torre.iniciar()).let { assertEquals("iniciar", it.getString("acao")); assertEquals(0, it.getInt("nivel")); assertEquals(1, it.getInt("andarInicial")); assertEquals(1, it.getInt("v")) }
        cuerpo(Torre.responder(true)).let { assertEquals("responder", it.getString("acao")); assertTrue(it.getBoolean("aceita")); assertFalse(it.has("pagaCom")) }
        cuerpo(Torre.responder(false)).let { assertFalse(it.getBoolean("aceita")) }
        // Por día, como el cliente: al aceptar dice con cuál entra (al rechazar, no).
        cuerpo(Torre.responder(true, "gratis")).let { assertTrue(it.getBoolean("aceita")); assertEquals("gratis", it.getString("pagaCom")) }
        cuerpo(Torre.responder(false, "gratis")).let { assertFalse(it.getBoolean("aceita")); assertFalse(it.has("pagaCom")) }
        assertEquals("sair", cuerpo(Torre.sair()).getString("acao"))
        assertEquals("torre-resgatar-todos", cuerpo(Torre.resgatarTodos()).getString("acao"))
        cuerpo(Torre.resgatarBau(40)).let { assertEquals("torre-resgatar-bau", it.getString("acao")); assertEquals(40, it.getInt("andar")) }
        val v = Torre.viaje("ir")
        assertEquals(Id.CZ_RAGIDLE_CACA_ACAO, Lector(v).u16())
        JSONObject(String(v, 4, v.size - 4, Charsets.UTF_8)).let { assertEquals("torre", it.getString("acao")); assertEquals("ir", it.getString("passo")) }
    }

    @Test fun lasLineasDeClaseComoElCliente() {
        // La transclase y el montado repiten (Cavaleiro, Lorde, Cavaleiro montado); el bebé también.
        assertEquals(Torre.linea(7), Torre.linea(4008)); assertEquals(Torre.linea(7), Torre.linea(13)); assertEquals(Torre.linea(7), Torre.linea(4030))
        // Las dos 2ª clases de una 1ª no (Cavaleiro y Templário), ni Bardo y Odalisca, ni Aprendiz y Super Aprendiz.
        assertTrue(Torre.linea(7) != Torre.linea(14)); assertTrue(Torre.linea(19) != Torre.linea(20)); assertTrue(Torre.linea(0) != Torre.linea(23))
        // Una 1ª clase es ella misma; lo que no está en la tabla, también; lo negativo no es clase.
        assertEquals(1, Torre.linea(1)); assertEquals(4999, Torre.linea(4999)); assertNull(Torre.linea(-1)); assertNull(Torre.linea(null))
    }

    @Test fun laSemanaCambiaElLunesALasCeroDeBrasilia() {
        val domingo = Instant.parse("2026-12-14T02:59:00Z").toEpochMilli() // domingo 13, 23:59 en Brasilia
        val lunes = Instant.parse("2026-12-14T03:00:00Z").toEpochMilli()   // lunes 14, 00:00 en Brasilia
        assertEquals(Torre.semana(domingo) + 1, Torre.semana(lunes))
        assertEquals(Torre.semana(lunes), Torre.semana(Instant.parse("2026-12-21T02:59:00Z").toEpochMilli()))
        assertEquals(Torre.semana(lunes) + 1, Torre.semana(Instant.parse("2026-12-21T03:00:00Z").toEpochMilli()))
    }

    @Test fun elDiaCambiaALasCeroDeBrasilia() {
        val antes = Instant.parse("2026-12-16T02:59:00Z").toEpochMilli() // martes 15, 23:59 en Brasilia
        val despues = Instant.parse("2026-12-16T03:00:00Z").toEpochMilli() // miércoles 16, 00:00 en Brasilia
        assertEquals(Torre.dia(antes) + 1, Torre.dia(despues))
        assertEquals(Torre.dia(despues), Torre.periodo(despues, diaria = true))
        assertEquals(Torre.semana(despues), Torre.periodo(despues, diaria = false))
        // El día y la semana no se confunden (la app guarda el último hecho sin decir cuál era).
        assertTrue(Torre.dia(despues) > 10_000 && Torre.semana(despues) < 10_000)
        assertEquals("de hoy", Torre.delPeriodo(true)); assertEquals("de esta semana", Torre.delPeriodo(false))
    }

    @Test fun losFinalesDeLaSubida() {
        assertEquals("llegamos al piso 50", Torre.motivoDelFinal("vitoria"))
        assertEquals("se acabó el tiempo de la subida", Torre.motivoDelFinal("tempo"))
        // 1.1.16: los fallos seguidos en un piso que no avanza, el líder que la termina y el grupo que se va.
        assertEquals("los fallos terminaron la subida", Torre.motivoDelFinal("falhas"))
        assertEquals("el líder terminó la subida", Torre.motivoDelFinal("encerrada"))
        assertEquals("el grupo dejó la torre", Torre.motivoDelFinal("abandono"))
        assertEquals("salimos", Torre.motivoDelFinal("otro"))
        // Como `umDe` del cliente: los de la 1.1.16 se leen; uno que no conoce es «abandono».
        fun leido(m: String) = (Torre.leer("""{"v":1,"tipo":"resumo","motivo":"$m","andarMaximo":3,"duracaoMs":60000}""") as Torre.Resumen).motivo
        assertEquals(listOf("falhas", "encerrada", "queda", "abandono"), listOf("falhas", "encerrada", "queda", "otro").map { leido(it) })
    }

    @Test fun noSeEmpiezaEnLaHoraAntesDelServerSave() {
        // 1.2.0: la entrada cierra de 07:30 a 09:00 de Brasilia (10:30 a 12:00 UTC) y la subida dura hasta 1 h 30 min.
        fun a(hhmm: String) = Instant.parse("2026-12-14T$hhmm:00Z").toEpochMilli()
        assertNull(Torre.motivoDeHora(a("08:59")))
        assertEquals("de 06:00 a 09:00 (Brasilia) no empiezo la Torre: a las 07:30 se cierra la entrada por el Server Save y una subida dura hasta 1 h 30 min",
            Torre.motivoDeHora(a("09:00")))
        assertNotNull(Torre.motivoDeHora(a("11:59")))
        assertNull(Torre.motivoDeHora(a("12:00")))
        // De madrugada ya se puede (antes no se empezaba de 01:00 a 09:00 de Brasilia).
        assertNull(Torre.motivoDeHora(a("05:00")))
        // Con la ventana que mande el servidor (también si cruza la medianoche).
        assertNotNull(Torre.motivoDeHora(a("07:30"), "09:00" to "13:00")); assertNull(Torre.motivoDeHora(a("07:29"), "09:00" to "13:00"))
        assertNotNull(Torre.motivoDeHora(a("00:00"), "01:00" to "02:00")); assertNull(Torre.motivoDeHora(a("23:29"), "01:00" to "02:00"))
    }

    private val tarde = Instant.parse("2026-12-14T15:00:00Z").toEpochMilli()
    private val mios = listOf("Lider", "Cura", "Alqui", "Sombra")
    private fun motivo(texto: String, lejos: Boolean = true, lider: String = "Lider", ahora: Long = tarde) =
        Torre.motivoParaNoSubir(Torre.leer(texto) as Torre.Janela, lider, mios, ahora, lejos)

    @Test fun cuandoSeSubeYCuandoNo() {
        // De lejos no importa que no estén en Alberta; ya en Alberta, se espera a que lleguen.
        assertNull(motivo(janela(cuatro("fora-do-mapa"))))
        motivo(janela(cuatro("fora-do-mapa")), lejos = false)!!.let { assertTrue(it.esperar); assertEquals("Lider no está en Alberta", it.texto) }
        assertNull(motivo(janela(), lejos = false))
        // Sin la entrada gratis: el día está hecho (no se usa ticket ni zeny); si va por semana, la semana.
        motivo(janela(cuatro(gratis = false)))!!.let { assertTrue(it.periodoHecho); assertFalse(it.esperar); assertEquals("Lider ya usó la entrada gratis de hoy (vuelve a medianoche)", it.texto) }
        motivo(janela(cuatro(gratis = false), diaria = false))!!.let { assertTrue(it.periodoHecho); assertEquals("Lider ya usó la entrada gratis de esta semana (vuelve el lunes)", it.texto) }
        // Lo dice el servidor de un miembro: «limite-do-dia» también deja el día hecho.
        motivo(janela(cuatro().toMutableList().also { it[1] = miembro("Cura", 102, 8, motivos = arrayOf("limite-do-dia")) }))!!.let {
            assertTrue(it.periodoHecho); assertEquals("Cura ya usó las entradas de hoy", it.texto)
        }
        // Desconectado: de él quizá no se sabe; no cuenta como día hecho.
        val desconectado = cuatro().toMutableList().also { it[2] = miembro("Alqui", 103, 18, gratis = false, motivos = arrayOf("offline")) }
        motivo(janela(desconectado))!!.let { assertFalse(it.periodoHecho); assertEquals("Alqui está desconectado", it.texto) }
        // El líder tiene que ser el de la app; los 4, tuyos; exactamente 4.
        assertEquals("el líder del grupo es Lider y no Cura (solo el líder inicia)", motivo(janela(), lider = "Cura")!!.texto)
        assertEquals("Extraño no es uno de tus personajes de la app",
            motivo(janela(cuatro().toMutableList().also { it[3] = miembro("Extraño", 105, 12) }))!!.texto)
        assertEquals("el grupo tiene 3 (la Torre pide exactamente 4)", motivo(janela(cuatro().take(3)))!!.texto)
        // Nivel, línea de clase (la del servidor o la de la tabla), modo, lugares y hora.
        assertEquals("Sombra tiene nivel 49 (la Torre pide 50)", motivo(janela(cuatro().toMutableList().also { it[3] = miembro("Sombra", 104, 12, nivel = 49) }))!!.texto)
        assertEquals("Lider y Sombra son de la misma línea de clase (en la Torre cuenta como la misma)",
            motivo(janela(cuatro().toMutableList().also { it[3] = miembro("Sombra", 104, 4008) }))!!.texto)
        assertEquals("Lider y Cura son de la misma línea de clase (en la Torre cuenta como la misma)",
            motivo(janela(repetidas = JSONArray().put(JSONObject().put("linhaId", 7).put("personagemIds", JSONArray(listOf(101, 102))))))!!.texto)
        assertEquals("la Torre está en prueba (solo para administradores)", motivo(janela(modo = "admins"))!!.texto)
        assertEquals("la Torre está cerrada", motivo(janela(modo = "desligada"))!!.texto)
        assertEquals("no hay lugares libres en la Torre ahora (hora pico hasta las 02:00 UTC)",
            motivo(janela(vagas = JSONObject().put("livres", 0).put("total", 10).put("pico", true).put("fimPico", "02:00")))!!.texto)
        assertEquals("en la hora pico cada cuenta empieza una sola subida y esta ya empezó una",
            motivo(janela(vagas = JSONObject().put("livres", 3).put("total", 10).put("pico", true).put("umaPorConta", true).put("contaSubiuNoPico", true)))!!.texto)
        assertTrue(motivo(janela(), ahora = Instant.parse("2026-12-14T10:30:00Z").toEpochMilli())!!.texto.startsWith("de 06:00 a 09:00 (Brasilia)"))
        // Los del grupo: el de la confirmación en curso se espera; «solo el líder inicia» no cuenta (el líder se revisa aparte).
        motivo(janela(grupo = listOf("confirmacao-em-andamento")), lejos = false)!!.let { assertTrue(it.esperar) }
        assertNull(motivo(janela(grupo = listOf("so-o-lider-inicia"))))
        assertEquals("de 07:30 a 09:00 (Brasilia) no se entra, por el Server Save", motivo(janela(grupo = listOf("janela-do-server-save")))!!.texto)
        // Un motivo que el servidor ponga a alguien también para (p. ej. le falta zeny: algo cobraría).
        assertEquals("Cura le falta zeny para la tasa", motivo(janela(cuatro().toMutableList().also { it[1] = miembro("Cura", 102, 8, motivos = arrayOf("sem-zeny")) }))!!.texto)
    }

    @Test fun soloSeAceptaLaConfirmacionGratis() {
        fun c(t: String) = Torre.leer(t) as Torre.Confirmacion
        assertTrue(Torre.confirmacionSegura(c(confirmacao())))
        assertTrue(Torre.confirmacionSegura(c(confirmacao(pagaCom = null))))
        assertFalse(Torre.confirmacionSegura(c(confirmacao(pagaCom = "ticket"))))
        assertFalse(Torre.confirmacionSegura(c(confirmacao(pagaCom = "cash"))))
        assertFalse(Torre.confirmacionSegura(c(confirmacao(zeny = 50_000_000))))
        assertFalse(Torre.confirmacionSegura(c(confirmacao(nivel = 1))))
        assertFalse(Torre.confirmacionSegura(c(confirmacao(andar = 25))))
        // Por día (1.1.16): la gratis, disponible y sin costo, entre las opciones (sin elegir todavía o elegida).
        assertTrue(c(confirmacao(opcoes = opcoesDoDia())).let { it.diaria && it.opciones.size == 3 })
        assertTrue(Torre.confirmacionSegura(c(confirmacao(pagaCom = null, opcoes = opcoesDoDia()))))
        assertTrue(Torre.confirmacionSegura(c(confirmacao(opcoes = opcoesDoDia()))))
        // Sin la gratis (ya se usó: quedan el ticket o el zeny), con tasa, o elegida otra: no.
        assertFalse(Torre.confirmacionSegura(c(confirmacao(pagaCom = null, opcoes = opcoesDoDia(gratis = false)))))
        assertFalse(Torre.confirmacionSegura(c(confirmacao(pagaCom = null, opcoes = opcoesDoDia(tasa = 50_000_000)))))
        assertFalse(Torre.confirmacionSegura(c(confirmacao(pagaCom = "zeny", opcoes = opcoesDoDia()))))
        assertFalse(Torre.confirmacionSegura(c(confirmacao(pagaCom = null, opcoes = JSONArray()))))
    }

    @Test fun losPremiosQueQuedanPorReclamar() {
        val t = Torre.Trilha(recordeVida = 32, resgatados = 0b11, bauGanados = 0b001, bauResgatados = 0)
        assertEquals(listOf(15, 20, 25, 30), t.hitosPendientes)
        assertEquals(listOf(30), t.bausPendientes)
        assertEquals(emptyList<Int>(), t.copy(bauResgatados = 1).bausPendientes)
        assertEquals(emptyList<Int>(), Torre.Trilha(4, 0, 0, 0).hitosPendientes)
    }

    @Test fun loQueRevisaLaAppAntesDePreguntar() {
        fun m(nombre: String, yo: Boolean = false, lider: Boolean = false, online: Boolean = true) = MiembroDeGrupo(nombre, "prt_fild08", online, true, lider, yo, 0, 60, 0, 0)
        val g = EstadoDeGrupo(true, true, listOf(m("Lider", yo = true, lider = true), m("Cura"), m("Alqui"), m("Sombra")), null, null)
        val yo = Torre.Personaje("Lider", 60, 7)
        val app = mapOf("cura" to Torre.Personaje("Cura", 55, 4009), "alqui" to Torre.Personaje("Alqui", 70, 18), "sombra" to Torre.Personaje("Sombra", 50, 12))
        assertNull(Torre.motivoLocal(g, yo) { app[it.lowercase()] })
        assertEquals("Sombra no está cazando en la app ahora (o tiene apagada la Torre)", Torre.motivoLocal(g, yo) { app[it.lowercase()]?.takeIf { p -> p.nombre != "Sombra" } })
        assertEquals("Cura tiene nivel 49 (la Torre pide 50)", Torre.motivoLocal(g, yo) { app[it.lowercase()]?.let { p -> if (p.nombre == "Cura") p.copy(nivel = 49) else p } })
        assertEquals("Lider y Alqui son de la misma línea de clase (en la Torre cuenta como la misma)",
            Torre.motivoLocal(g, yo) { app[it.lowercase()]?.let { p -> if (p.nombre == "Alqui") p.copy(clase = 4008) else p } })
        assertEquals("el grupo tiene 3 (la Torre pide exactamente 4)", Torre.motivoLocal(g.copy(miembros = g.miembros.take(3)), yo) { app[it.lowercase()] })
        assertEquals("Alqui está desconectado", Torre.motivoLocal(g.copy(miembros = g.miembros.map { if (it.nombre == "Alqui") it.copy(online = false) else it }), yo) { app[it.lowercase()] })
        assertEquals("solo el líder del grupo (Cura) inicia la subida",
            Torre.motivoLocal(g.copy(miembros = g.miembros.map { it.copy(lider = it.nombre == "Cura") }), yo) { app[it.lowercase()] })
        assertEquals("no está en un grupo", Torre.motivoLocal(null, yo) { null })
        assertTrue(Torre.esMapaDeLaTorre("1@tower")); assertTrue(Torre.esMapaDeLaTorre("2@tower.gat")); assertFalse(Torre.esMapaDeLaTorre("alberta")); assertFalse(Torre.esMapaDeLaTorre("tower"))
    }

    // ── Las 4 sesiones ───────────────────────────────────────────────────────────────────────────

    private var reloj = tarde

    private inner class Pj(val nombre: String, val clase: Int, val aid: Long, val gid: Long) {
        val red = RedFalsa()
        val eventos = ArrayList<Evento>()
        val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
        fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
        fun torre(texto: String) = llega(ServidorFalso.json(Torre.ZC, texto))
        private fun json(id: Int): List<JSONObject> = red.enviados.map { it.second }.filter { Lector(it).u16() == id }.map { JSONObject(String(it, 4, it.size - 4, Charsets.UTF_8)) }
        fun pedidos(): List<JSONObject> = json(Torre.CZ)
        fun acciones(): List<String> = pedidos().map { it.getString("acao") }
        fun viajes(): List<String> = json(Id.CZ_RAGIDLE_CACA_ACAO).filter { it.optString("acao") == "torre" }.map { it.getString("passo") }
        fun bot(): List<String> = json(Id.CZ_RAGIDLE_BOT_ACAO).map { it.getString("verbo") }
        fun configsGuardadas(): List<JSONObject> = json(Id.CZ_RAGIDLE_BOT_ACAO).filter { it.getString("verbo") == "aplicar" }.map { it.getJSONObject("config") }
        fun lineas(): List<String> = eventos.filterIsInstance<Evento.Linea>().map { it.texto }
        fun entrar(mapa: String = "prt_fild08") {
            sesion.iniciar(Cuenta("cuenta_$nombre", "secreta", ""), ConfigServidor(), reloj)
            sesion.alAbrir(red.ultima)
            llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
            sesion.alAbrir(red.ultima)
            llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
            llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, nombre, 60, clase, mapa)), ServidorFalso.estadoDelPin(0, aid))
            llega(ServidorFalso.mapaAsignado(gid, mapa, "127.0.0.1", 5121))
            sesion.alAbrir(red.ultima)
            llega(ServidorFalso.entradaAceptada3())
            assertEquals(Paso.CAZANDO, sesion.paso)
            sesion.torreAutomatica = true
        }
    }

    private val lider = Pj("Lider", 7, 3000001, 101)
    private val cura = Pj("Cura", 8, 3000002, 102)
    private val alqui = Pj("Alqui", 18, 3000003, 103)
    private val sombra = Pj("Sombra", 12, 3000004, 104)
    /** Como el reloj de la app: primero los acompañantes y al final la principal (el líder). */
    private val todos = listOf(cura, alqui, sombra, lider)

    @Before fun limpiarAntes() { SubidaDeTorre.olvidar() }
    @After fun limpiar() { SubidaDeTorre.olvidar(); CoordinadorDeGrupo.entrada = null }

    private fun pasar(ms: Long, quienes: List<Pj> = todos) {
        val fin = reloj + ms
        while (reloj < fin) {
            reloj += 1000
            if ((reloj / 1000) % 10 == 0L) quienes.forEach { it.llega(ServidorFalso.pingLive()) }
            quienes.forEach { it.sesion.tic(reloj) }
        }
    }

    private fun grupoDelLider() {
        lider.sesion.configDeGrupo = ConfigDeGrupo(true, "Lider", setOf("Lider", "Cura", "Alqui", "Sombra"))
        lider.llega(ServidorFalso.json(GrupoPaquetes.ZC_RAGIDLE_GRUPO, """{"eu":{"souLider":true},"grupo":{"exp":1,"itens":1,"chamaAoViajar":true,"membros":[
            {"nome":"Lider","mapa":"prt_fild08","online":true,"vivo":true,"ehLider":true,"souEu":true,"nivel":60},
            {"nome":"Cura","mapa":"prt_fild08","online":true,"vivo":true,"nivel":60},
            {"nome":"Alqui","mapa":"prt_fild08","online":true,"vivo":true,"nivel":60},
            {"nome":"Sombra","mapa":"prt_fild08","online":true,"vivo":true,"nivel":60}]}}"""))
    }

    @Test fun losCuatroSubenGratisYVuelvenACazar() {
        todos.forEach { it.entrar() }
        grupoDelLider()
        // Cura caza ignorando dos especies: adentro no (un monstruo ignorado dejaría el piso sin terminar); al volver, otra vez.
        cura.llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"status","ligado":true,"config":{"v":1,"cacar":true,"especiesVetadas":[1063,1002],"coleta":{"ligada":true,"raio":20,"ignorar":[]}}}"""))
        // Con la conexión asentada, los 4 se anotan libres y el líder pregunta por la ventana desde donde caza.
        pasar(70_000)
        assertEquals(listOf("abrir"), lider.acciones())
        assertTrue(listOf(cura, alqui, sombra).all { it.acciones().isEmpty() })
        // De lejos los 4 están «fora-do-mapa», con la entrada gratis: van.
        lider.torre(janela(cuatro("fora-do-mapa")))
        assertTrue(lider.lineas().any { it.startsWith("Torre sin Fin: los 4 tienen la entrada gratis de hoy; vamos a Alberta") })
        assertTrue(lider.lineas().contains("Torre sin Fin: es la subida gratis del día; pauso el bot y voy con el Guardián de la Torre (Alberta)."))
        assertNotNull(SubidaDeTorre.plan)
        // Cada uno pausa el bot y, a los 8 s, pide el viaje con el Guardião.
        pasar(10_000)
        todos.forEach { p -> assertEquals(p.nombre, listOf("ir"), p.viajes()); assertTrue(p.nombre, "desligar" in p.bot()); assertTrue(p.sesion.enMandado) }
        assertEquals("yendo a la Torre sin Fin", cura.sesion.ocupacion())
        // Llegan a Alberta: avisan «chegou»; el líder abre la ventana.
        todos.forEach { it.llega(ServidorFalso.cambioDeMapa("alberta.gat")) }
        todos.forEach { assertEquals(listOf("ir", "chegou"), it.viajes()) }
        assertEquals(listOf("abrir", "abrir"), lider.acciones())
        // Falta uno: espera (y la vuelve a abrir cada 15 s).
        lider.torre(janela(cuatro().toMutableList().also { it[3] = miembro("Sombra", 104, 12, motivos = arrayOf("fora-do-mapa")) }))
        assertTrue(lider.lineas().contains("Torre: espero: Sombra no está en Alberta."))
        pasar(15_000)
        assertEquals(listOf("abrir", "abrir", "abrir"), lider.acciones())
        // Están los 4: inicia con nivel 0 desde el piso 1.
        lider.torre(janela())
        assertEquals("iniciar", lider.acciones().last())
        lider.pedidos().last().let { assertEquals(0, it.getInt("nivel")); assertEquals(1, it.getInt("andarInicial")) }
        // La confirmación del día: cada uno acepta una vez, con la entrada gratis.
        todos.forEach { it.torre(confirmacao(pagaCom = null, opcoes = opcoesDoDia())) }
        todos.forEach { p -> assertEquals(p.nombre, 1, p.pedidos().count { it.getString("acao") == "responder" && it.getBoolean("aceita") && it.optString("pagaCom") == "gratis" }) }
        todos.forEach { it.torre(confirmacao(aceitaram = listOf(101, 102), opcoes = opcoesDoDia())) }
        todos.forEach { p -> assertEquals(1, p.pedidos().count { it.getString("acao") == "responder" }) }
        // Adentro: el bot encendido; el viaje y el grupo, quietos.
        todos.forEach { it.llega(ServidorFalso.cambioDeMapa("1@tower.gat")) }
        todos.forEach { p -> assertTrue(p.nombre, p.sesion.torreActiva!!.adentro); assertEquals("ligar", p.bot().last()); assertEquals("en la Torre sin Fin", p.sesion.ocupacion()) }
        cura.configsGuardadas().single().let { assertEquals(0, it.getJSONArray("especiesVetadas").length()); assertTrue(it.getBoolean("cacar")) }
        assertTrue(listOf(lider, alqui, sombra).all { it.configsGuardadas().isEmpty() })
        lider.sesion.viajarYCazar("prt_fild01")
        assertTrue(lider.lineas().last().startsWith("No viajo a prt_fild01: estoy en la Torre sin Fin"))
        // El líder cae: no pide volver al punto de guardado.
        lider.llega(ServidorFalso.parametro(5, 0))
        pasar(60_000)
        assertTrue(lider.red.enviados.none { Lector(it.second).u16() == 0x00b2 })
        assertTrue(lider.lineas().contains("Caí en la Torre: espero a que me levanten o termine el piso (ahí no se vuelve al punto de guardado)."))
        // Termina el piso: el servidor lo levanta y suben.
        lider.llega(ServidorFalso.parametro(5, 3000))
        todos.forEach { it.torre("""{"v":1,"tipo":"corrida","fase":"andar","andar":2,"nivelDeAmeaca":0,"vivos":4,"total":4,"restanteDoAndarMs":720000,"restanteDaTentativaMs":3000000,"membros":[]}""") }
        assertTrue(lider.lineas().contains("Torre: piso 2 (vivos 4/4)."))
        pasar(5_000)
        assertFalse(lider.sesion.muerto)
        // El final: el resumen y la salida a Alberta; reclama los hitos alcanzados.
        todos.forEach { it.torre("""{"v":1,"tipo":"resumo","motivo":"tempo","andarMaximo":12,"nivelDeAmeaca":0,"duracaoMs":3600000,"mvpsMortos":2,"titulosGanhos":["Recruta da Torre"],"recordePessoal":true}""") }
        assertTrue(lider.lineas().contains("Torre: terminó la subida (se acabó el tiempo de la subida): piso 12 en 1:00:00, 2 MVP, ¡récord personal!; títulos: Recruta da Torre."))
        todos.forEach { it.llega(ServidorFalso.cambioDeMapa("alberta.gat")) }
        todos.forEach { assertEquals("abrir", it.acciones().last()) }
        todos.forEach { it.torre(janela(trilha = trilha(12))) }
        todos.forEach { assertEquals("torre-resgatar-todos", it.acciones().last()) }
        todos.forEach { it.torre("""{"v":1,"tipo":"torre-resgate","ok":true,"entregues":[{"andar":5,"itens":[]},{"andar":10,"itens":[]}],"faltaram":[],"trilha":${trilha(12, resgatados = 3)}}""") }
        todos.forEach { p ->
            assertTrue(p.lineas().contains("Torre: reclamé los premios de los pisos 5, 10."))
            assertTrue(p.sesion.torreActiva!!.terminado)
            assertEquals(MandadoDeTorre.Resultado.SUBIO, p.sesion.torreActiva!!.resultado)
            assertTrue(p.nombre, p.sesion.viajando) // vuelve a cazar a prt_fild08
        }
        // El día quedó hecho: en las horas siguientes el líder no vuelve a preguntar.
        pasar(2_000)
        assertEquals(Torre.dia(reloj), SubidaDeTorre.periodoHecho)
        val pedidosAntes = lider.pedidos().size
        todos.forEach { it.llega(ServidorFalso.cambioDeMapa("prt_fild08.gat")) }
        pasar(15_000)
        assertEquals(listOf(1063, 1002), cura.configsGuardadas().last().getJSONArray("especiesVetadas").let { a -> (0 until a.length()).map { a.getInt(it) } })
        pasar(3 * 3_600_000L)
        assertEquals(pedidosAntes, lider.pedidos().size)
        assertEquals("la subida de hoy ya está hecha (piso 12)", lider.sesion.resumenTorre())
        // Al día siguiente (el hecho queda atrás), a la hora vuelve a preguntar: otra subida gratis.
        SubidaDeTorre.periodoHecho = Torre.dia(reloj) - 1
        pasar(3_600_000L)
        assertEquals(pedidosAntes + 1, lider.pedidos().size)
        assertEquals("abrir", lider.acciones().last())
    }

    @Test fun laSubidaQuePasaLaMedianocheCuentaParaElDiaEnQueEmpezo() {
        // 23:40 de Brasilia: la subida termina al día siguiente; la entrada que usó es la del día en que empezó.
        reloj = Instant.parse("2026-12-16T02:40:00Z").toEpochMilli()
        todos.forEach { it.entrar() }
        grupoDelLider()
        pasar(70_000)
        lider.torre(janela(cuatro("fora-do-mapa")))
        pasar(10_000)
        todos.forEach { it.llega(ServidorFalso.cambioDeMapa("alberta.gat")) }
        lider.torre(janela())
        assertEquals("iniciar", lider.acciones().last())
        todos.forEach { it.torre(confirmacao(pagaCom = null, opcoes = opcoesDoDia())) }
        todos.forEach { it.llega(ServidorFalso.cambioDeMapa("1@tower.gat")) }
        val empezo = reloj
        todos.forEach { it.torre("""{"v":1,"tipo":"corrida","fase":"andar","andar":2,"nivelDeAmeaca":0,"vivos":4,"total":4,"restanteDoAndarMs":720000,"restanteDaTentativaMs":3500000,"membros":[]}""") }
        pasar(25 * 60_000L)
        assertEquals(Torre.dia(empezo) + 1, Torre.dia(reloj))
        todos.forEach { it.torre("""{"v":1,"tipo":"resumo","motivo":"falhas","andarMaximo":4,"nivelDeAmeaca":0,"duracaoMs":1500000,"mvpsMortos":0,"titulosGanhos":[],"recordePessoal":false}""") }
        assertTrue(lider.lineas().contains("Torre: terminó la subida (los fallos terminaron la subida): piso 4 en 0:25:00."))
        todos.forEach { it.llega(ServidorFalso.cambioDeMapa("alberta.gat")) }
        todos.forEach { it.torre(janela(trilha = trilha(4))) }
        pasar(20_000)
        todos.forEach { p -> assertTrue(p.nombre, p.sesion.torreActiva!!.terminado) }
        // Hecho el día en que empezó; el de hoy sigue libre: a la hora siguiente el líder vuelve a preguntar.
        assertEquals(Torre.dia(empezo), SubidaDeTorre.periodoHecho)
        assertFalse(SubidaDeTorre.hecho(reloj))
        val pedidosAntes = lider.pedidos().size
        todos.forEach { it.llega(ServidorFalso.cambioDeMapa("prt_fild08.gat")) }
        pasar(3_600_000L)
        assertEquals(pedidosAntes + 1, lider.pedidos().size)
        assertEquals("abrir", lider.acciones().last())
    }

    @Test fun laConfirmacionQueCobraSeRechazaYTodosVuelven() {
        todos.forEach { it.entrar() }
        grupoDelLider()
        pasar(70_000)
        lider.torre(janela(cuatro("fora-do-mapa")))
        pasar(10_000)
        todos.forEach { it.llega(ServidorFalso.cambioDeMapa("alberta.gat")) }
        lider.torre(janela())
        // Una confirmación con nivel 1 (50 millones por jugador): se rechaza y nadie acepta.
        cura.torre(confirmacao(nivel = 1, zeny = 50_000_000))
        assertEquals(listOf(false), cura.pedidos().filter { it.getString("acao") == "responder" }.map { it.getBoolean("aceita") })
        assertTrue(cura.sesion.torreActiva!!.terminado)
        assertTrue(cura.lineas().any { it.startsWith("Torre: la confirmación no era la gratis (nivel 1, piso 1, gratis, 50000000 z): la rechacé") })
        // Los demás ven el plan cancelado y vuelven a cazar.
        pasar(2_000)
        listOf(alqui, sombra).forEach { p -> assertTrue(p.sesion.torreActiva!!.terminado); assertTrue(p.lineas().any { it.startsWith("Torre: el líder no la inició (la confirmación no era la gratis)") }) }
        // Una con ticket, tampoco; ni una del día sin la gratis (pagaría el ticket o los 35 millones).
        lider.torre(confirmacao(pagaCom = "ticket"))
        alqui.torre(confirmacao(pagaCom = null, opcoes = opcoesDoDia(gratis = false)))
        listOf(lider, alqui).forEach { p -> assertTrue(p.nombre, p.pedidos().none { it.getString("acao") == "responder" && it.getBoolean("aceita") }) }
    }

    @Test fun sinLaEntradaGratisNoVaHastaElLunesSiVaPorSemana() {
        todos.forEach { it.entrar() }
        grupoDelLider()
        pasar(70_000)
        lider.torre(janela(cuatro("fora-do-mapa").toMutableList().also { it[1] = miembro("Cura", 102, 8, gratis = false, motivos = arrayOf("fora-do-mapa", "sem-entrada")) }, diaria = false))
        assertNull(SubidaDeTorre.plan)
        assertFalse(SubidaDeTorre.diaria)
        assertTrue(lider.lineas().contains("Torre sin Fin: Cura ya usó la entrada gratis de esta semana (vuelve el lunes); hasta el lunes no subo."))
        assertEquals(Torre.semana(reloj), SubidaDeTorre.periodoHecho)
        pasar(5 * 3_600_000L)
        assertEquals(listOf("abrir"), lider.acciones())
        // Otra semana (la hecha queda atrás): a la hora siguiente vuelve a preguntar.
        SubidaDeTorre.periodoHecho = Torre.semana(reloj) - 1
        pasar(3_600_000L)
        assertEquals(listOf("abrir", "abrir"), lider.acciones())
    }

    @Test fun porSemanaSubeUnaVezAunqueSeReinicieLaApp() {
        // v1.293: la app se reinició (hasta ver la ventana cuenta por día) y esta semana ya subieron. La ventana dice «por semana» con
        // `limite` (los 4 todavía tienen la segunda gratis): no vuelven; la segunda queda para ti.
        SubidaDeTorre.periodoHecho = Torre.semana(reloj)
        todos.forEach { it.entrar() }
        grupoDelLider()
        pasar(70_000)
        assertEquals(listOf("abrir"), lider.acciones())
        lider.torre(JSONObject(janela(cuatro("fora-do-mapa"))).apply { getJSONObject("regras").put("gratisPorDia", 2).put("limite", "semana") }.toString())
        assertFalse(SubidaDeTorre.diaria)
        assertNull(SubidaDeTorre.plan)
        assertTrue(todos.all { it.viajes().isEmpty() })
        assertEquals("la subida de esta semana ya está hecha", lider.sesion.resumenTorre())
        pasar(3 * 3_600_000L)
        assertEquals(listOf("abrir"), lider.acciones())
    }

    @Test fun sinLaEntradaGratisDeHoyNoVaHastaManana() {
        todos.forEach { it.entrar() }
        grupoDelLider()
        pasar(70_000)
        lider.torre(janela(cuatro("fora-do-mapa").toMutableList().also { it[1] = miembro("Cura", 102, 8, gratis = false, motivos = arrayOf("fora-do-mapa", "sem-entrada")) }))
        assertNull(SubidaDeTorre.plan)
        assertTrue(SubidaDeTorre.diaria)
        assertTrue(lider.lineas().contains("Torre sin Fin: Cura ya usó la entrada gratis de hoy (vuelve a medianoche); hasta mañana no subo."))
        assertEquals(Torre.dia(reloj), SubidaDeTorre.periodoHecho)
        assertEquals("la subida de hoy ya está hecha", lider.sesion.resumenTorre())
        pasar(2 * 3_600_000L)
        assertEquals(listOf("abrir"), lider.acciones())
        // Otro día: a la hora siguiente vuelve a preguntar.
        SubidaDeTorre.periodoHecho = Torre.dia(reloj) - 1
        pasar(3_600_000L)
        assertEquals(listOf("abrir", "abrir"), lider.acciones())
    }

    @Test fun fueraDeHoraOSinLosCuatroNoPregunta() {
        reloj = Instant.parse("2026-12-14T11:58:00Z").toEpochMilli() // 08:58 en Brasilia
        todos.forEach { it.entrar() }
        grupoDelLider()
        pasar(70_000)
        assertTrue(lider.acciones().isEmpty())
        assertTrue(lider.lineas().any { it.startsWith("Torre sin Fin: no subo ahora: de 06:00 a 09:00 (Brasilia) no empiezo la Torre") })
        // Una hora después ya se puede, pero uno apagó la Torre: tampoco (ni viaja nadie).
        sombra.sesion.torreAutomatica = false
        pasar(3_700_000L)
        assertTrue(lider.acciones().isEmpty())
        assertTrue(lider.lineas().contains("Torre sin Fin: no subo ahora: Sombra no está cazando en la app ahora (o tiene apagada la Torre)."))
        assertTrue(todos.all { it.viajes().isEmpty() })
    }

    @Test fun alApagarlaQuienVaDeCaminoVuelveACazar() {
        todos.forEach { it.entrar() }
        grupoDelLider()
        pasar(70_000)
        lider.torre(janela(cuatro("fora-do-mapa")))
        pasar(10_000)
        todos.forEach { assertEquals(listOf("ir"), it.viajes()) }
        // La apagas (la app la apaga en todas las sesiones a la vez): cada uno deja el viaje y vuelve a su mapa.
        todos.forEach { it.sesion.torreAutomatica = false }
        pasar(2_000)
        todos.forEach { p ->
            assertTrue(p.nombre, p.sesion.torreActiva!!.terminado)
            assertTrue(p.lineas().joinToString("\n"), p.lineas().contains("Torre: apagaste la Torre. Vuelvo a cazar a prt_fild08."))
            assertFalse(p.sesion.enMandado)
        }
        // Al encenderla, el líder revisa enseguida (no espera las 6 h de un intento fallido).
        todos.forEach { it.llega(ServidorFalso.cambioDeMapa("prt_fild08.gat")) }
        todos.forEach { it.sesion.torreAutomatica = true }
        pasar(5_000)
        assertEquals(listOf("abrir", "abrir"), lider.acciones())
    }

    @Test fun siSeReconectaAdentroSigueEnLaTorre() {
        // Entra directo a la Torre (se cayó la conexión a mitad de la subida): la sigue, sin pedir volver al punto de guardado si cae.
        cura.entrar(mapa = "1@tower")
        assertTrue(cura.sesion.torreActiva!!.adentro)
        assertTrue(cura.lineas().any { it.startsWith("Torre: sigo en la Torre (me reconecté o se reinició la app)") })
        cura.llega(ServidorFalso.parametro(5, 0))
        pasar(60_000, listOf(cura))
        assertTrue(cura.red.enviados.none { Lector(it.second).u16() == 0x00b2 })
        // Terminó afuera: mira los premios (nada pendiente) y vuelve.
        cura.llega(ServidorFalso.parametro(5, 3000))
        cura.llega(ServidorFalso.cambioDeMapa("alberta.gat"))
        cura.torre(janela(trilha = trilha(3)))
        assertTrue(cura.sesion.torreActiva!!.terminado)
    }

    @Test fun siUnoNoPuedeIrElLiderCancela() {
        todos.forEach { it.entrar() }
        grupoDelLider()
        pasar(70_000)
        // Sombra cae justo cuando el líder arma la subida: los otros 3 van a Alberta y, al minuto, Sombra avisa que no puede y el líder
        // la cancela (no los tiene esperando los 3 min).
        lider.torre(janela(cuatro("fora-do-mapa")))
        sombra.llega(ServidorFalso.parametro(5, 0))
        pasar(10_000)
        listOf(lider, cura, alqui).forEach { it.llega(ServidorFalso.cambioDeMapa("alberta.gat")) }
        assertTrue(sombra.viajes().isEmpty())
        pasar(55_000)
        assertTrue(sombra.lineas().joinToString("\n"), sombra.lineas().contains("Torre sin Fin: no puedo ir con el grupo ahora (muerta)."))
        assertTrue(lider.sesion.torreActiva!!.terminado)
        assertTrue(lider.lineas().any { it.startsWith("Torre: Sombra no puede venir (") })
        pasar(2_000)
        listOf(cura, alqui).forEach { p -> assertTrue(p.sesion.torreActiva!!.terminado) }
        assertEquals(MandadoDeTorre.Resultado.NO_SUBIO, lider.sesion.torreActiva!!.resultado)
    }
}
