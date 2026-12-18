package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.276: el piloto de misiones hace solo todo lo que puede ([PlanDeMisiones]): además de la Historia y los contratos nuevos, las misiones
 * de habilidad, las páginas del Álbum y, de relleno ([PilotoDeMisiones.relleno]), la Jornada de Midgard (un mapa a la vez) y los contratos
 * que el juego deja aceptar de nuevo. Lo de relleno va detrás de lo demás, cede al pase, a las cartas y al farmeo del equipo ([PilotoDeMisiones.cedeA])
 * y deja un mapa donde se muere o no avanza. Antes había que ponerlas de a una con «Hacer».
 */
class MisionesSolasV276Test {
    // Prontera 08 (nivel medio 5): Poring, Lunatic, Fabre. Mjolnir 06 (30): Zangão (suelta Mel), Rocker. Geffen 10 (abre en el 20, medio 25):
    // Orc Warrior y el Orc Hero (MVP). Glast Heim (abre en el 60): Raydric.
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"prt_fild08","rotulo":"Campo de Prontera 08","nivelQueAbre":1,"nivelMedio":5,"monstros":[
          {"mobId":1002,"nome":"Poring","drops":[909]},{"mobId":1063,"nome":"Lunatic","drops":[]},{"mobId":1007,"nome":"Fabre","drops":[]}]},
        {"mapa":"mjolnir_06","rotulo":"Mjolnir 06","nivelQueAbre":1,"nivelMedio":30,"monstros":[
          {"mobId":1004,"nome":"Zangão","drops":[518]},{"mobId":1052,"nome":"Rocker","drops":[]}]},
        {"mapa":"gef_fild10","rotulo":"Campo de Geffen 10","nivelQueAbre":20,"nivelMedio":25,"monstros":[
          {"mobId":1023,"nome":"Orc Warrior","drops":[]},{"mobId":1087,"nome":"Orc Hero","drops":[]}]},
        {"mapa":"gl_cas01","rotulo":"Glast Heim","nivelQueAbre":60,"nivelMedio":75,"monstros":[{"mobId":1163,"nome":"Raydric","drops":[]}]}]}""")))

    private fun carta(id: String, mapa: String, rotulo: String, mob: Int, nombre: String, progreso: Int, alvo: Int, estado: String = "disponivel") =
        """{"id":"$id","origem":"jornada","estado":"$estado","titulo":"$nombre","mapa":"$mapa","mapaRotulo":"$rotulo","objetivos":[{"id":"matar-$mob","progresso":$progreso,"alvo":$alvo}]}"""

    private val jp1 = carta("j-p1", "prt_fild08", "Campo de Prontera 08", 1002, "Porings do campo", 10, 60)
    private val jp2 = carta("j-p2", "prt_fild08", "Campo de Prontera 08", 1063, "Lunatics do campo", 0, 40)
    private val jp3 = carta("j-p3", "prt_fild08", "Campo de Prontera 08", 1007, "Fabres do campo", 20, 20, "pronta")
    private val jm1 = carta("j-m1", "mjolnir_06", "Mjolnir 06", 1052, "Rockers de Mjolnir", 0, 30)
    private val jm2 = carta("j-m2", "mjolnir_06", "Mjolnir 06", 1004, "Zangões de Mjolnir", 5, 25)
    private val jg1 = carta("j-g1", "gef_fild10", "Campo de Geffen 10", 1023, "Orcs de Geffen", 0, 50)
    private val jg2 = carta("j-g2", "gef_fild10", "Campo de Geffen 10", 1087, "O herói orc", 0, 1)
    private val jx = carta("j-x", "gl_cas01", "Glast Heim", 1163, "Raydrics", 0, 20)
    private val jb = carta("j-b", "prt_fild08", "Campo de Prontera 08", 1002, "Bloqueada", 0, 10, "bloqueada")
    private val jornada = listOf(jp1, jp2, jp3, jm1, jm2, jg1, jg2, jx, jb)

    private val entregado = """{"id":2,"estado":"oferecida","acao":"aceitar","alvoNome":"Rocker","mobId":1052,"total":20,"mapa":"mjolnir_06","entregue":true}"""
    private val melEntregado = """{"id":6,"estado":"oferecida","acao":"aceitar","alvoNome":null,"itens":[{"id":518,"quantidade":5,"tem":0,"nome":"Mel"}],"entregue":true}"""
    private val encargoEntregado = """{"id":3,"estado":"oferecida","acao":"aceitar","alvoNome":null,"entrega":"toque","expBase":300,"entregue":true}"""

    private fun quadro(vararg c: String, vagas: String = """{"usadas":0,"max":3}""") =
        """{"v":1,"tipo":"quadro","faixa":"26-40","vagas":$vagas,"missoes":[${c.joinToString(",")}]}"""

    private fun lista(jornada: List<String> = emptyList(), quadro: String? = null, album: String? = null, cartoes: String = ""): ListaDeMisiones {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[$cartoes],"execucao":{"maximo":3,"aceitas":[]}}""")
        if (jornada.isNotEmpty()) e.aplicar("""{"v":1,"tipo":"especiais","parte":1,"partes":1,"completo":true,"jornada":{"cartoes":[${jornada.joinToString(",")}],""" +
            """"concluidas":3,"total":200,"desbloqueada":true},"armas":[]}""")
        quadro?.let { e.aplicar(it) }
        album?.let { e.aplicar(it) }
        return LectorDeMisiones.leer(e.comoLista())!!
    }

    // Nivel 30 cazando en Prontera 08; el Orc Hero es MVP.
    private fun quien(mapa: String? = "prt_fild08", nivel: Int = 30, seguro: ((String) -> Boolean)? = null) =
        PlanDeMisiones.Quien(nivel, cat, mapaActual = mapa, seguro = seguro, esMvp = { it == 1087 })

    private val t0 = 10_000_000L

    @Test
    fun `la Jornada de un mapa a la vez, de relleno, empezando por donde caza`() {
        val l = lista(jornada)
        // Las dos que faltan en Prontera 08, donde caza (la de los Fabre ya está completa; la bloqueada no).
        assertEquals(listOf(
            PlanDeMisiones.Toma("j-p1", "la Jornada en Campo de Prontera 08: «Porings do campo»", relleno = true, mapa = "Campo de Prontera 08"),
            PlanDeMisiones.Toma("j-p2", "la Jornada en Campo de Prontera 08: «Lunatics do campo»", relleno = true, mapa = "Campo de Prontera 08")),
            PlanDeMisiones.tomar(l, null, PilotoDeMisiones(), quien(), t0))
        // En la ciudad: el mapa de más nivel que abre para el suyo y se caza sin riesgo (Mjolnir 06; Glast Heim abre en el 60).
        assertEquals(listOf("j-m1", "j-m2"), PlanDeMisiones.tomar(l, null, PilotoDeMisiones(), quien("prontera"), t0).map { it.id })
        // Con riesgo en Mjolnir (lo dice la app con el motor de caza): Geffen 10, sin el Orc Hero (es MVP: el bot no lo ataca).
        assertEquals(listOf("j-g1"), PlanDeMisiones.tomar(l, null, PilotoDeMisiones(), quien("prontera", seguro = { it != "mjolnir_06" }), t0).map { it.id })
        // Sigue con el mapa que ya tiene en la cola aunque cace en otro, y no toma más de otro mapa.
        val p = PilotoDeMisiones().also { assertTrue(it.agregarSola("j-m1", t0, relleno = true)) }
        assertEquals(listOf("j-m2"), PlanDeMisiones.tomar(l, null, p, quien(), t0).map { it.id })
        p.agregarSola("j-m2", t0, relleno = true)
        assertEquals(emptyList(), PlanDeMisiones.tomar(l, null, p, quien(), t0))
        // Sin nivel (todavía no llegó su ficha), nada.
        assertEquals(emptyList(), PlanDeMisiones.tomar(l, null, PilotoDeMisiones(), quien(nivel = 0), t0))
        // Lo que quitaste tú no vuelve.
        val q = PilotoDeMisiones().also { it.quitarPorTi("j-p1") }
        assertEquals(listOf("j-p2"), PlanDeMisiones.tomar(l, null, q, quien(), t0).map { it.id })
        // Para la pantalla: faltan 6 (sin la completa, la bloqueada ni la del MVP) en 4 mapas.
        assertEquals(6 to 4, PlanDeMisiones.jornadaPendiente(l, PilotoDeMisiones(), quien()))
    }

    @Test
    fun `en el mapa de la Jornada caza a la vez a todos los que faltan ahi`() {
        val l = lista(jornada)
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 30 }
        PlanDeMisiones.tomar(l, null, p, quien(), t0).forEach { assertTrue(p.agregarSola(it.id, t0, it.relleno)) }
        assertEquals(setOf("j-p1", "j-p2"), p.relleno.toSet())
        val c = p.decidir(l, cat, "prt_fild08", ahora = t0) as PasoPiloto.Cazar
        // El Poring (esta) y el Lunatic (la otra del mapa); el Fabre ya está completo y se ignora.
        assertEquals("j-p1", c.mision); assertEquals("prt_fild08", c.mapa); assertEquals(listOf(1007), c.ignorar)
        assertTrue(p.enRelleno); assertTrue(p.activo); assertFalse(p.ocupado)
    }

    @Test
    fun `lo de relleno va detras de lo demas y lo que entra despues pasa delante`() {
        val l = lista(jornada, quadro("""{"id":4,"estado":"oferecida","acao":"aceitar","alvoNome":"Rocker","mobId":1052,"total":20,"mapa":"mjolnir_06"}"""),
            cartoes = """{"id":"falar-com-o-guia","titulo":"Fale com o Guia","estado":"disponivel","acaoPrincipal":null,"objetivos":[]}""")
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 30 }
        assertTrue(p.agregarSola("j-p1", t0, relleno = true)); assertTrue(p.agregarSola("j-p2", t0, relleno = true))
        assertTrue(p.agregarSola("quadro-4", t0))
        assertEquals(listOf("quadro-4", "j-p1", "j-p2"), p.cola.toList())
        assertTrue(p.ocupado)
        assertEquals(PasoPiloto.Aceptar("quadro-4"), p.decidir(l, cat, "prt_fild08", ahora = t0))
        assertFalse(p.enRelleno)
        // «Hacer» en una de la Jornada: deja de ser relleno y pasa delante de las otras.
        p.agregarPorTi("j-p2")
        assertEquals(listOf("quadro-4", "j-p2", "j-p1"), p.cola.toList())
        assertFalse("j-p2" in p.relleno); assertFalse("j-p2" in p.solas)
        // Lo tuyo que solo espera (un NPC): pasados 2 min, el relleno tiene su turno sin frenar al pase.
        val r = PilotoDeMisiones().also { it.nivelPersonaje = 30 }
        r.agregarSola("j-p1", t0, relleno = true)
        r.agregarPorTi("falar-com-o-guia")
        assertEquals(listOf("falar-com-o-guia", "j-p1"), r.cola.toList())
        assertTrue(r.decidir(l, cat, "prt_fild08", ahora = t0) is PasoPiloto.Npc)
        assertTrue(r.ocupado)
        assertEquals("j-p1", (r.decidir(l, cat, "prt_fild08", ahora = t0 + PilotoDeMisiones.ESPERA_MAX + 1) as PasoPiloto.Cazar).mision)
        assertFalse(r.ocupado); assertTrue(r.activo); assertTrue(r.enRelleno)
        // Los acompañantes con el grupo (decidirCada) no hacen relleno: el mapa lo decide la principal.
        val g = PilotoDeMisiones().also { it.agregarSola("j-p1", t0, relleno = true); it.agregarSola("quadro-4", t0) }
        assertEquals(listOf("quadro-4"), g.decidirCada(l, cat, "prt_fild08", ahora = t0).map { it.first })
        assertEquals(listOf("quadro-4"), g.cola.toList()); assertTrue(g.relleno.isEmpty())
    }

    @Test
    fun `lo de relleno cede al pase, a las cartas y al farmeo del equipo`() {
        val l = lista(jornada, quadro(entregado))
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 30 }
        listOf("j-p1", "j-p2", "quadro-2").forEach { assertTrue(p.agregarSola(it, t0, relleno = true)) }
        p.cedeA = "el Pase de Batalla"
        assertEquals(PasoPiloto.Esperar("2 misiones de la Jornada y 1 contrato del Tablón esperan: primero el Pase de Batalla."),
            p.decidir(l, cat, "prt_fild08", ahora = t0))
        // Mientras cede no frena a nadie: ni al pase ni al autopiloto.
        assertFalse(p.ocupado); assertFalse(p.activo); assertTrue(p.soloEspera); assertFalse(p.enRelleno)
        // Termina el pase: vuelve a lo suyo.
        p.cedeA = null
        assertTrue(p.activo)
        assertEquals("j-p1", (p.decidir(l, cat, "prt_fild08", ahora = t0 + 1_000) as PasoPiloto.Cazar).mision)
        assertTrue(p.enRelleno); assertFalse(p.soloEspera)
        // Lo que no es relleno no cede: el pase lo espera.
        val q = PilotoDeMisiones().also { it.agregarSola("quadro-2", t0); it.cedeA = "las cartas del álbum" }
        assertEquals(PasoPiloto.Aceptar("quadro-2"), q.decidir(lista(quadro = quadro(contratoNuevo)), cat, "prt_fild08", ahora = t0))
        assertTrue(q.ocupado)
    }

    private val contratoNuevo = """{"id":2,"estado":"oferecida","acao":"aceitar","alvoNome":"Rocker","mobId":1052,"total":20,"mapa":"mjolnir_06"}"""

    @Test
    fun `donde se muere haciendo lo de relleno lo deja 6 h y sigue en otro mapa`() {
        val l = lista(jornada, quadro("""{"id":2,"estado":"em-curso","alvoNome":"Rocker","mobId":1052,"atual":3,"total":20,"mapa":"mjolnir_06"}"""))
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 30 }
        PlanDeMisiones.tomar(l, null, p, quien("prontera"), t0).forEach { p.agregarSola(it.id, t0, it.relleno) }
        // El contrato en curso no es relleno; la Jornada, en Mjolnir 06 (el de más nivel).
        assertEquals(listOf("quadro-2", "j-m1", "j-m2"), p.cola.toList())
        assertEquals(setOf("j-m1", "j-m2"), p.relleno.toSet())
        p.vetarRelleno("mjolnir_06", t0, l)
        // Sale lo de relleno de ese mapa (lo tuyo no) y el plan elige otro: Geffen 10.
        assertEquals(listOf("quadro-2"), p.cola.toList())
        assertTrue(p.rellenoVetado("mjolnir_06", t0 + 1))
        assertEquals(listOf("j-g1"), PlanDeMisiones.tomar(l, null, p, quien("prontera"), t0 + 1).map { it.id })
        // A las 6 h vuelve a contar.
        assertFalse(p.rellenoVetado("mjolnir_06", t0 + PilotoDeMisiones.RELLENO_VETO_MS))
        // Un contrato de relleno ya aceptado sigue en la cola (si no, volvería como contrato en curso), pero no se caza ahí mientras tanto.
        val r = PilotoDeMisiones().also { it.nivelPersonaje = 30; it.agregarSola("quadro-2", t0, relleno = true) }
        r.vetarRelleno("mjolnir_06", t0, l)
        assertEquals(listOf("quadro-2"), r.cola.toList())
        assertEquals(PasoPiloto.Esperar("«Cazar 20× Rocker»: Mjolnir 06 queda para más tarde (ahí no avanzaba o moriste)."),
            r.decidir(l, cat, "mjolnir_06", ahora = t0 + 1))
        assertFalse(r.activo)
    }

    @Test
    fun `si en media hora no avanza nada en ese mapa, lo deja y lo dice`() {
        val l = lista(listOf(jp1, jp2, jm1))
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 30 }
        listOf("j-p1", "j-p2").forEach { p.agregarSola(it, t0, relleno = true) }
        // De viaje no cuenta.
        assertTrue(p.decidir(l, cat, "prontera", ahora = t0) is PasoPiloto.Cazar)
        // En el mapa, sin que avance: cada 2 min (como el servicio, que mira cada 30 s).
        var t = t0
        while (t < t0 + PilotoDeMisiones.RELLENO_SIN_AVANCE_MS) {
            assertTrue(p.decidir(l, cat, "prt_fild08", ahora = t) is PasoPiloto.Cazar)
            assertTrue(p.avisos.isEmpty())
            t += 2 * 60_000L
        }
        // Avanzó (un Poring más): la cuenta empieza de nuevo.
        val l2 = lista(listOf(jp1.replace("\"progresso\":10", "\"progresso\":11"), jp2, jm1))
        assertTrue(p.decidir(l2, cat, "prt_fild08", ahora = t) is PasoPiloto.Cazar)
        val desde = t
        while (t < desde + PilotoDeMisiones.RELLENO_SIN_AVANCE_MS) {
            assertTrue(p.decidir(l2, cat, "prt_fild08", ahora = t) is PasoPiloto.Cazar)
            t += 2 * 60_000L
        }
        // Media hora sin avanzar: deja Prontera 08 y lo dice.
        assertEquals(PasoPiloto.Listo, p.decidir(l2, cat, "prt_fild08", ahora = t))
        assertEquals("30 min cazando en Campo de Prontera 08 sin que avance; dejo ese mapa 6 h y sigo con lo demás.", p.avisos.poll())
        assertTrue(p.cola.isEmpty()); assertTrue(p.rellenoVetado("prt_fild08", t + 1))
        assertEquals(listOf("j-m1"), PlanDeMisiones.tomar(l2, null, p, quien(), t + 1).map { it.id })
    }

    @Test
    fun `los contratos entregados se repiten de relleno sin Jornada ni contratos nuevos`() {
        // Sin Jornada que hacer: el de cazar vuelve; el de entregar objetos (gastaría lo tuyo) y el encargo, no.
        val l = lista(quadro = quadro(entregado, melEntregado, encargoEntregado))
        assertEquals(listOf(PlanDeMisiones.Toma("quadro-2", "el contrato «Cazar 20× Rocker» otra vez", relleno = true)),
            PlanDeMisiones.tomar(l, null, PilotoDeMisiones(), quien(), t0))
        // Con la Jornada por hacer, la Jornada primero (si no, el piloto no salía nunca del Tablón).
        val conJornada = lista(listOf(jp1), quadro(entregado))
        assertEquals(listOf("j-p1"), PlanDeMisiones.tomar(conJornada, null, PilotoDeMisiones(), quien(), t0).map { it.id })
        // Y mientras haya Jornada de relleno en la cola, tampoco.
        val p = PilotoDeMisiones().also { it.agregarSola("j-p1", t0, relleno = true) }
        assertEquals(emptyList(), PlanDeMisiones.tomar(conJornada, null, p, quien(), t0))
        // Con un contrato nuevo que solo espera una vaga (el servidor dice «vagas»), ese primero: el entregado no se repite.
        val espera = """{"id":5,"estado":"oferecida","alvoNome":"Zangão","mobId":1004,"total":30,"mapa":"mjolnir_06","recusa":{"motivo":"vagas","max":3}}"""
        val l2 = lista(quadro = quadro(entregado, espera))
        val m5 = l2.misiones.first { it.id == "quadro-5" }
        assertEquals("vagas", m5.motivo); assertFalse(m5.sePuedeAceptar); assertTrue(m5.esperaVaga(l2))
        assertTrue(PlanDeMisiones.contratoNuevo(m5, l2, quien()))
        assertEquals(emptyList(), PlanDeMisiones.tomar(l2, null, PilotoDeMisiones(), quien(), t0))
        // Sin vagas libres, nada.
        assertEquals(emptyList(), PlanDeMisiones.tomar(lista(quadro = quadro(entregado, vagas = """{"usadas":3,"max":3}""")), null, PilotoDeMisiones(), quien(), t0))
        // Si el juego ya no lo deja aceptar de nuevo, lo suelta.
        val q = PilotoDeMisiones().also { it.agregarSola("quadro-2", t0, relleno = true) }
        val enRecarga = lista(quadro = quadro("""{"id":2,"estado":"recarga","alvoNome":"Rocker","mobId":1052,"total":20,"mapa":"mjolnir_06","entregue":true,"faltaMs":60000}"""))
        assertEquals(listOf("quadro-2"), PlanDeMisiones.soltar(enRecarga, null, q))
    }

    @Test
    fun `las paginas del Album ya aceptadas las caza el piloto`() {
        val album = """{"v":1,"tipo":"album","total":18,"guardadas":0,"memorias":[
            {"id":"pagina-rasgada-1052","tipo":"pagina","estado":"achada","titulo":"O diário do mineiro","dica":"Rocker","atual":0,"total":30,"acao":"aceitar"},
            {"id":"pagina-rasgada-1004","tipo":"pagina","estado":"em-curso","titulo":"Uma carta","dica":"Zangão","atual":12,"total":30,"acao":null},
            {"id":"pagina-rasgada-1163","tipo":"pagina","estado":"em-curso","titulo":"Um mapa","dica":"Raydric","atual":0,"total":30,"acao":null}]}"""
        val l = lista(album = album)
        // La hallada la acepta lo que se hace solo ([MisionesSolas]); la del Raydric no se puede (Glast Heim abre en el 60).
        assertEquals(listOf("pagina-rasgada-1004" to "la página del Álbum «Uma carta»"),
            PlanDeMisiones.tomar(l, null, PilotoDeMisiones(), quien(), t0).map { it.id to it.texto })
        val p = PilotoDeMisiones().also { it.agregarSola("pagina-rasgada-1004", t0) }
        assertEquals("mjolnir_06", (p.decidir(l, cat, "prt_fild08", ahora = t0) as PasoPiloto.Cazar).mapa)
        assertTrue(p.ocupado)
    }

    @Test
    fun `lo que hace solo no sale para empezar`() {
        val l = lista(jornada, quadro(entregado, melEntregado, contratoNuevo.replace("\"id\":2", "\"id\":4"),
            """{"id":5,"estado":"oferecida","acao":"aceitar","alvoNome":"Rocker","mobId":1052,"total":20,"mapa":"mjolnir_06","abandonado":true}""",
            """{"id":7,"estado":"oferecida","acao":"aceitar","alvoNome":"Raydric","mobId":1163,"total":10,"mapa":"gl_cas01"}"""))
        fun solo(id: String) = PlanDeMisiones.loHaceSolo(l.misiones.first { it.id == id }, l, PilotoDeMisiones(), quien())
        // La Jornada (no la del MVP, la bloqueada ni la completa), el contrato nuevo y el entregado de cazar: los hace solo.
        assertTrue(solo("j-p1")); assertTrue(solo("j-x")); assertFalse(solo("j-g2")); assertFalse(solo("j-b")); assertFalse(solo("j-p3"))
        assertTrue(solo("quadro-4")); assertTrue(solo("quadro-2"))
        // El de entregar Mel ya entregado (gastaría lo tuyo), el abandonado y el de Glast Heim (abre en el 60): para ti, con «Hacer».
        assertFalse(solo("quadro-6")); assertFalse(solo("quadro-5")); assertFalse(solo("quadro-7"))
        // Lo que quitaste tú tampoco: vuelve con «Hacer».
        assertFalse(PlanDeMisiones.loHaceSolo(l.misiones.first { it.id == "j-p1" }, l, PilotoDeMisiones().also { it.quitarPorTi("j-p1") }, quien()))
        // La Jornada de un mapa que el catálogo no tiene, o de un monstruo que no vive en su mapa: el piloto no la toma, así que sale con «Hacer».
        val raras = lista(listOf(carta("j-z", "pay_dun00", "Caverna de Payon", 1031, "Poporings da caverna", 0, 30),
            carta("j-w", "prt_fild08", "Campo de Prontera 08", 1031, "Poporings do campo", 0, 30)))
        for (id in listOf("j-z", "j-w")) assertFalse(PlanDeMisiones.loHaceSolo(raras.misiones.first { it.id == id }, raras, PilotoDeMisiones(), quien()), id)
        assertEquals(0 to 0, PlanDeMisiones.jornadaPendiente(raras, PilotoDeMisiones(), quien()))
    }

    @Test
    fun `la Jornada bloqueada sale de la cola y las demas siguen`() {
        val p = PilotoDeMisiones().also { it.agregarSola("j-p1", t0, relleno = true) }
        assertEquals(emptyList(), PlanDeMisiones.soltar(lista(jornada), null, p))
        val bloqueada = lista(listOf(jp1.replace("\"disponivel\"", "\"bloqueada\"")))
        assertEquals(listOf("j-p1"), PlanDeMisiones.soltar(bloqueada, null, p))
        // «Detener»: la cola queda vacía, sin relleno, y no vuelve solo.
        p.limpiar()
        assertTrue(p.relleno.isEmpty()); assertNull(p.actual)
        assertEquals(emptyList(), PlanDeMisiones.tomar(lista(listOf(jp1)), null, p, quien(), t0))
    }
}
