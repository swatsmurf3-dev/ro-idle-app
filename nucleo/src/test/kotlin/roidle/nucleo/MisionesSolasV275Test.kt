package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.275: lo que el piloto de misiones toma solo ([PlanDeMisiones]: el Prólogo, la Historia, los contratos del tablero y las misiones de
 * habilidad) sin pisar lo que elegiste tú (el estilo «Só itens», lo que quitaste de la cola).
 */
class PlanDeMisionesV275Test {
    // Mjolnir 06 abre en el 1: Zangão (1004) suelta Mel (518), Rocker (1052). Glast Heim abre en el 60: Raydric (1163).
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"mjolnir_06","rotulo":"Mjolnir 06","nivelQueAbre":1,"nivelMedio":30,"monstros":[
          {"mobId":1004,"nome":"Zangão","drops":[518]},{"mobId":1052,"nome":"Rocker","drops":[]}]},
        {"mapa":"gl_cas01","rotulo":"Glast Heim","nivelQueAbre":60,"nivelMedio":75,"monstros":[{"mobId":1163,"nome":"Raydric","drops":[7000]}]}]}""")))

    private val capitulos = """"capitulos":[{"numero":1,"estado":"em-andamento"}]"""
    private fun historia(pausada: Boolean = false) = """{"v":1,"tipo":"historia",$capitulos,"pausada":$pausada,"atual":{"capitulo":1,"titulo":"O Chamado",
        "passos":[{"numero":1,"id":"c1-p1","tipo":"cacar","titulo":"Limpe o campo","estado":"atual","mapa":"mjolnir_06","atual":0,"total":10}]},"vaga":{}}"""

    private val prologo = """{"id":"primeiros-passos","titulo":"Primeiros Passos","estado":"concluida","acaoPrincipal":null,"objetivos":[]},
        {"id":"geleia-para-a-academia","titulo":"Geleia para a Academia","estado":"disponivel","acaoPrincipal":{"acao":"aceitar"},
         "objetivos":[{"id":"coletar-909","descricao":"Entregar 10 Jellopy","progresso":0,"alvo":10,"itemId":909}]}"""
    private val habilidades = """{"id":"habilidade-raydric","titulo":"Lição do Raydric","estado":"disponivel","acaoPrincipal":{"acao":"aceitar"},
         "objetivos":[{"id":"matar-1163","descricao":"Caçar 10 Raydric","progresso":0,"alvo":10}]},
        {"id":"habilidade-zangao","titulo":"Lição do Zangão","estado":"disponivel","acaoPrincipal":{"acao":"aceitar"},
         "objetivos":[{"id":"matar-1004","descricao":"Caçar 10 Zangão","progresso":0,"alvo":10}]}"""
    private val contratos = listOf(
        """{"id":1,"estado":"em-curso","alvoNome":"Zangão","mobId":1004,"atual":12,"total":30,"mapa":"mjolnir_06"}""",
        """{"id":2,"estado":"oferecida","acao":"aceitar","alvoNome":"Rocker","mobId":1052,"total":20,"mapa":"mjolnir_06"}""",
        """{"id":3,"estado":"oferecida","acao":"aceitar","alvoNome":null,"entrega":"toque","expBase":300}""",
        """{"id":4,"estado":"oferecida","acao":"aceitar","alvoNome":"Raydric","mobId":1163,"total":10,"mapa":"gl_cas01"}""",
        """{"id":5,"estado":"oferecida","acao":"aceitar","alvoNome":"Rocker","mobId":1052,"total":20,"mapa":"mjolnir_06","abandonado":true,"guardado":7}""",
        """{"id":6,"estado":"oferecida","acao":"aceitar","alvoNome":null,"itens":[{"id":518,"quantidade":5,"tem":0,"nome":"Mel"}]}""")

    private fun estado(cartoes: String, quadro: String? = null, historia: String? = null): Pair<ListaDeMisiones, Historia?> {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[$cartoes],"execucao":{"maximo":3,"aceitas":[]}}""")
        quadro?.let { e.aplicar(it) }
        historia?.let { e.aplicar(it) }
        return LectorDeMisiones.leer(e.comoLista())!! to e.historia()
    }

    private fun quadro(vararg c: String, vagas: String = """{"usadas":1,"max":3}""", extra: String = "") =
        """{"v":1,"tipo":"quadro","faixa":"26-40","vagas":$vagas$extra,"missoes":[${c.joinToString(",")}]}"""

    // Nivel 30, caza en Mjolnir 06 y lleva los 10 Jellopy del Prólogo.
    private val quien = PlanDeMisiones.Quien(nivel = 30, catalogo = cat, enMochila = { if (it == 909) 10 else 0 }, mapaActual = "mjolnir_06")

    @Test
    fun `toma el Prologo, la Historia, los contratos que puede hacer y las misiones de habilidad`() {
        val (l, h) = estado("$prologo,$habilidades", quadro(*contratos.toTypedArray()), historia())
        val p = PilotoDeMisiones()
        val t = PlanDeMisiones.tomar(l, h, p, quien)
        assertEquals(listOf(
            "geleia-para-a-academia" to "el Prólogo: «Geleia para a Academia»",
            PilotoDeMisiones.HISTORIA to "la Historia: «Limpe o campo»",
            "quadro-1" to "el contrato en curso «Cazar 30× Zangão»",
            // Las dos vagas libres (1 de 3 en uso): primero el que se entrega ya, después el del mapa donde caza; el de Mel ya no entra.
            // El del Raydric no: Glast Heim abre en el 60. El abandonado tampoco (el juego solo lo da con «Retomar»).
            "quadro-3" to "el contrato «Llevar el encargo»",
            "quadro-2" to "el contrato «Cazar 20× Rocker»",
            // La del Raydric no (Glast Heim): la siguiente que se puede hacer.
            "habilidade-zangao" to "la misión de habilidad «Lição do Zangão»"), t.map { it.id to it.texto })
        assertTrue(l.misiones.first { it.id == "quadro-5" }.abandonada)
        assertFalse(l.misiones.first { it.id == "quadro-2" }.abandonada)
        t.forEach { assertTrue(p.agregarSola(it.id)) }
        assertEquals(t.map { it.id }.toSet(), p.solas.toSet())
        // Con todo en la cola no toma nada más: las vagas libres ya las ocupan los dos que va a aceptar, y la del Raydric no se puede hacer.
        assertEquals(emptyList(), PlanDeMisiones.tomar(l, h, p, quien))
        // Sin los Jellopy (ni tienda ni mapa donde caigan) el Prólogo queda para ti.
        assertTrue(PlanDeMisiones.tomar(l, h, PilotoDeMisiones(), PlanDeMisiones.Quien(30, cat, mapaActual = "mjolnir_06")).none { it.id == "geleia-para-a-academia" })
    }

    @Test
    fun `con el estilo So itens no toma la Historia ni el Prologo y lo que tomo solo sale sin cambiar el estilo`() {
        val (l, h) = estado(prologo, historia = historia(pausada = true))
        assertTrue(h!!.pausada)
        assertEquals(emptyList(), PlanDeMisiones.tomar(l, h, PilotoDeMisiones(), quien).map { it.id })
        // La tomó solo antes de que pasaras a «Só itens»: sale de la cola (antes de cazar) y el piloto no pide «Aventura completa».
        val p = PilotoDeMisiones().also { it.agregarSola(PilotoDeMisiones.HISTORIA) }
        assertEquals(listOf(PilotoDeMisiones.HISTORIA), PlanDeMisiones.soltar(l, h, p))
        assertEquals(PasoPiloto.Listo, p.decidir(l, cat, null, h, ahora = 1_000_000L))
        assertFalse(PilotoDeMisiones.HISTORIA in p.cola)
        // La que pones tú con «Hacer la Historia» sí cambia el estilo, como antes (v1.215).
        val q = PilotoDeMisiones().also { it.agregarPorTi(PilotoDeMisiones.HISTORIA) }
        assertEquals(emptyList(), PlanDeMisiones.soltar(l, h, q))
        assertEquals(PasoPiloto.EstiloAventura, q.decidir(l, cat, null, h, ahora = 1_000_000L))
    }

    @Test
    fun `un rechazo por el estilo no la hace entrar y salir de la cola`() {
        val (l, _) = estado(prologo)
        val p = PilotoDeMisiones()
        val t = 1_000_000L
        assertTrue(p.agregarSola("geleia-para-a-academia", t))
        p.rechazada("geleia-para-a-academia", Textos.rechazo("pausada"), t + 1)
        // La tomó solo: sale de la cola sin pasar tus misiones a «Aventura completa».
        assertEquals(PasoPiloto.Listo, p.decidir(l, cat, null, ahora = t + 2))
        assertFalse(p.agregarSola("geleia-para-a-academia", t + 60_000))
        // Pasado el rato (volviste a «Aventura completa»), entra y la acepta.
        assertTrue(p.agregarSola("geleia-para-a-academia", t + PilotoDeMisiones.RECHAZOS_MS + 10))
        assertEquals(PasoPiloto.Aceptar("geleia-para-a-academia"), p.decidir(l, cat, null, ahora = t + PilotoDeMisiones.RECHAZOS_MS + 20))
    }

    @Test
    fun `lo que quitas tu no vuelve solo y lo que pides tu deja de ser de las solas`() {
        val (l, h) = estado("", quadro(contratos[1]), historia())
        val p = PilotoDeMisiones()
        PlanDeMisiones.tomar(l, h, p, quien).forEach { p.agregarSola(it.id) }
        assertEquals(listOf(PilotoDeMisiones.HISTORIA, "quadro-2"), p.cola.toList())
        p.quitarPorTi("quadro-2")
        assertEquals(emptyList(), PlanDeMisiones.tomar(l, h, p, quien))
        assertFalse(p.agregarSola("quadro-2"))
        // «Hacer» con lo que tomó solo: ahora es tuyo (si el estilo no la deja, la pasa a «Aventura completa»).
        p.agregarPorTi(PilotoDeMisiones.HISTORIA)
        assertFalse(PilotoDeMisiones.HISTORIA in p.solas)
        // «Hacer» con lo que quitaste: vuelve.
        p.agregarPorTi("quadro-2")
        assertEquals(listOf(PilotoDeMisiones.HISTORIA, "quadro-2"), p.cola.toList()); assertFalse("quadro-2" in p.solas)
        // «Detener»: la cola queda vacía y nada vuelve solo.
        p.limpiar()
        assertTrue(p.cola.isEmpty())
        assertEquals(emptyList(), PlanDeMisiones.tomar(l, h, p, quien))
    }

    @Test
    fun `suelta lo que ya no puede aceptar y sigue con lo aceptado`() {
        val (l, _) = estado("", quadro(contratos[1], contratos[5]))
        val p = PilotoDeMisiones()
        PlanDeMisiones.tomar(l, null, p, quien).forEach { p.agregarSola(it.id) }
        assertEquals(listOf("quadro-2", "quadro-6"), p.cola.toList())
        // Aceptaste otros en el juego: el de Rocker sigue (aceptado) y el de Mel ya no tiene vaga.
        val (l2, _) = estado("", quadro("""{"id":2,"estado":"em-curso","alvoNome":"Rocker","mobId":1052,"atual":0,"total":20,"mapa":"mjolnir_06"}""",
            """{"id":6,"estado":"oferecida","alvoNome":null,"itens":[{"id":518,"quantidade":5,"tem":0,"nome":"Mel"}],"recusa":{"motivo":"vagas","max":3}}""",
            vagas = """{"usadas":3,"max":3}"""))
        assertEquals(listOf("quadro-6"), PlanDeMisiones.soltar(l2, null, p))
        // Lo que pusiste tú no lo suelta: el piloto dice por qué espera.
        val q = PilotoDeMisiones().also { it.agregarPorTi("quadro-6") }
        assertEquals(emptyList(), PlanDeMisiones.soltar(l2, null, q))
    }

    @Test
    fun `un contrato entregado sale de la cola y vuelve de relleno`() {
        // El juego lo devuelve «Entregado» («Aceptar de nuevo»). En la v1.275 no se repetía solo (había que ponerlo con «Hacer»); desde la
        // v1.276 vuelve de relleno: detrás de todo lo demás, sin contratos nuevos ni Jornada que hacer y con su mapa sin riesgo.
        val entregado = """{"id":2,"estado":"oferecida","acao":"aceitar","alvoNome":"Rocker","mobId":1052,"total":20,"mapa":"mjolnir_06","entregue":true}"""
        val libres = """{"usadas":0,"max":3}"""
        val (l, _) = estado("", quadro(entregado, vagas = libres))
        val m = l.misiones.single()
        assertTrue(m.entregada); assertTrue(m.sePuedeAceptar); assertFalse(m.abandonada)
        assertEquals(listOf(PlanDeMisiones.Toma("quadro-2", "el contrato «Cazar 20× Rocker» otra vez", relleno = true)),
            PlanDeMisiones.tomar(l, null, PilotoDeMisiones(), quien))
        // Abandonado y entregado: cuenta como abandonado (el juego muestra «Retomar»).
        assertTrue(estado("", quadro(entregado.replace("}", ",\"abandonado\":true}"), vagas = libres)).first.misiones.single().let { it.abandonada && !it.entregada })
        // Lo tomó solo, lo aceptó, lo cazó y lo entregó: vuelve «Entregado» y sale de la cola (antes lo aceptaba otra vez en la misma vuelta).
        val (oferta, _) = estado("", quadro(contratos[1], vagas = libres))
        val pronto = estado("", quadro("""{"id":2,"estado":"pronta","acao":"receber","alvoNome":"Rocker","mobId":1052,"atual":20,"total":20,"mapa":"mjolnir_06"}""")).first
        val p = PilotoDeMisiones()
        assertTrue(p.agregarSola("quadro-2"))
        assertEquals(PasoPiloto.Aceptar("quadro-2"), p.decidir(oferta, cat, "mjolnir_06", ahora = 1_000L))
        assertEquals(PasoPiloto.Entregar("quadro-2"), p.decidir(pronto, cat, "mjolnir_06", ahora = 2_000L))
        // El plan no lo suelta (diría «ya no se puede aceptar»): lo saca el piloto, que sabe que lo entregó.
        assertEquals(emptyList(), PlanDeMisiones.soltar(l, null, p))
        assertEquals(PasoPiloto.Listo, p.decidir(l, cat, "mjolnir_06", ahora = 3_000L))
        assertFalse("quadro-2" in p.cola)
        // Y el plan lo vuelve a poner, de relleno: lo acepta, lo caza, lo entrega y sale otra vez, mientras el juego lo deje aceptar.
        val t = PlanDeMisiones.tomar(l, null, p, quien).single()
        assertTrue(t.relleno)
        assertTrue(p.agregarSola(t.id, 4_000L, t.relleno))
        assertEquals(PasoPiloto.Aceptar("quadro-2"), p.decidir(l, cat, "mjolnir_06", ahora = 5_000L))
        assertEquals(PasoPiloto.Entregar("quadro-2"), p.decidir(pronto, cat, "mjolnir_06", ahora = 6_000L))
        assertEquals(PasoPiloto.Listo, p.decidir(l, cat, "mjolnir_06", ahora = 7_000L))
        assertFalse("quadro-2" in p.cola); assertFalse("quadro-2" in p.relleno)
        // El que elegiste tú se hace una vez: «Hacer» es aceptar, cazar y entregar.
        val q = PilotoDeMisiones().also { it.agregarPorTi("quadro-2") }
        assertEquals(PasoPiloto.Aceptar("quadro-2"), q.decidir(oferta, cat, "mjolnir_06", ahora = 8_000L))
        assertEquals(PasoPiloto.Entregar("quadro-2"), q.decidir(pronto, cat, "mjolnir_06", ahora = 9_000L))
        assertEquals(PasoPiloto.Listo, q.decidir(l, cat, "mjolnir_06", ahora = 10_000L))
        // Con «Hacer» en el ya entregado, como «Aceptar de nuevo» del juego: lo acepta.
        val r = PilotoDeMisiones().also { it.agregarPorTi("quadro-2") }
        assertEquals(PasoPiloto.Aceptar("quadro-2"), r.decidir(l, cat, "mjolnir_06", ahora = 11_000L))
        // Lo tomó solo como contrato nuevo y lo entregaste tú en el juego antes de que lo aceptara: sale (el plan lo vuelve a poner de relleno).
        val u = PilotoDeMisiones().also { it.agregarSola("quadro-2") }
        assertEquals(PasoPiloto.Listo, u.decidir(l, cat, "mjolnir_06", ahora = 12_000L))
        // En un mapa con riesgo para su nivel (el nivel medio pasa el suyo), no.
        assertEquals(emptyList(), PlanDeMisiones.tomar(l, null, PilotoDeMisiones(), PlanDeMisiones.Quien(20, cat, mapaActual = "mjolnir_06")))
    }

    @Test
    fun `las misiones de habilidad que puede hacer, todas`() {
        // v1.276: todas las que puede hacer (no ocupan vaga) y el piloto las hace de a una, en orden; en la v1.275 se tomaba una sola.
        val (l, _) = estado(habilidades)
        val p = PilotoDeMisiones()
        PlanDeMisiones.tomar(l, null, p, quien).forEach { p.agregarSola(it.id) }
        // Con nivel 30, la del Raydric no: Glast Heim abre en el 60.
        assertEquals(listOf("habilidade-zangao"), p.cola.toList())
        // Con nivel 60, las dos: primero la que está en curso (la aceptaste en el juego).
        val aceptada = l.copy(misiones = l.misiones.map { if (it.id == "habilidade-zangao") it.copy(aceptada = true, estado = "em-andamento") else it })
        assertEquals(listOf("habilidade-zangao" to "la misión de habilidad en curso «Lição do Zangão»", "habilidade-raydric" to "la misión de habilidad «Lição do Raydric»"),
            PlanDeMisiones.tomar(aceptada, null, PilotoDeMisiones(), PlanDeMisiones.Quien(60, cat)).map { it.id to it.texto })
        // La del Raydric entra detrás de la del Zangão, y el piloto sigue con la del Zangão hasta entregarla.
        PlanDeMisiones.tomar(aceptada, null, p, PlanDeMisiones.Quien(60, cat)).forEach { p.agregarSola(it.id) }
        assertEquals(listOf("habilidade-zangao", "habilidade-raydric"), p.cola.toList())
        assertEquals("habilidade-zangao", (p.decidir(aceptada, cat, "mjolnir_06", ahora = 1_000L) as PasoPiloto.Cazar).mision)
    }

    @Test
    fun `en las faixas de un contrato a la vez toma uno solo`() {
        val (l, _) = estado("", quadro(contratos[1], contratos[2], vagas = """{"usadas":0,"max":3}""", extra = ""","simultaneidade":"uma""""))
        assertEquals(0 to 1, l.vagas["quadro"])
        assertEquals(listOf("quadro-3"), PlanDeMisiones.tomar(l, null, PilotoDeMisiones(), quien).map { it.id })
    }

    @Test
    fun `lo que pide entregar lo tiene, lo vende una tienda o cae en un mapa abierto`() {
        val geleia = estado(prologo).first.misiones.first { it.id == "geleia-para-a-academia" }
        assertFalse(PlanDeMisiones.factible(geleia, PlanDeMisiones.Quien(30, cat)))
        assertTrue(PlanDeMisiones.factible(geleia, PlanDeMisiones.Quien(30, cat, enArmazem = { if (it == 909) 10 else 0 })))
        val tienda = Tienda("t", "Tienda", "Vendedor", "prontera", 0, 0, mapOf(909 to 6))
        assertTrue(PlanDeMisiones.factible(geleia, PlanDeMisiones.Quien(30, cat, tiendas = listOf(tienda))))
        // La Mel la suelta el Zangão de Mjolnir 06; el 7000, solo el Raydric de Glast Heim (abre en el 60).
        val mel = estado("", quadro(contratos[5])).first.misiones.single()
        assertTrue(PlanDeMisiones.factible(mel, PlanDeMisiones.Quien(30, cat)))
        val raro = mel.copy(objetivos = listOf(mel.objetivos.single().copy(itemId = 7000, id = "coletar-7000")))
        assertFalse(PlanDeMisiones.factible(raro, PlanDeMisiones.Quien(30, cat)))
        assertTrue(PlanDeMisiones.factible(raro, PlanDeMisiones.Quien(60, cat)))
        // Sin objetivos, solo el encargo del tablero: de otra no se sabe qué pide.
        assertFalse(PlanDeMisiones.factible(geleia.copy(objetivos = emptyList()), PlanDeMisiones.Quien(30, cat)))
        assertTrue(PlanDeMisiones.factible(mel.copy(objetivos = emptyList()), PlanDeMisiones.Quien(30, cat)))
        // Subir de nivel se cumple cazando; hablar con alguien, no.
        val nivel = mel.copy(objetivos = listOf(Objetivo("nivel", "Chegue ao nível 40", 30, 40, null, null, null)))
        assertTrue(PlanDeMisiones.factible(nivel, PlanDeMisiones.Quien(30, cat)))
        assertFalse(PlanDeMisiones.factible(nivel.copy(objetivos = listOf(Objetivo("falar", "Fale com o Guia", 0, 1, null, null, null))), PlanDeMisiones.Quien(30, cat)))
    }
}

/** v1.275: la Jornada de Midgard no se acepta ni se recibe (el juego no tiene cómo): se caza en su mapa y el juego la paga sola. */
class JornadaSinAceptarV275Test {
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"prt_fild08","rotulo":"Campo de Prontera 08","nivelQueAbre":1,"nivelMedio":5,"monstros":[
          {"mobId":1002,"nome":"Poring","drops":[909]},{"mobId":1063,"nome":"Lunatic","drops":[]}]},
        {"mapa":"gl_cas01","rotulo":"Glast Heim","nivelQueAbre":60,"nivelMedio":75,"monstros":[{"mobId":1163,"nome":"Raydric","drops":[]}]}]}""")))

    private fun lista(vararg cartas: String): ListaDeMisiones {
        val m = EstadoMisionesV2()
        m.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        m.aplicar("""{"v":1,"tipo":"especiais","parte":1,"partes":1,"completo":true,"jornada":{"cartoes":[${cartas.joinToString(",")}],"concluidas":3,"total":200,"desbloqueada":true},"armas":[]}""")
        return LectorDeMisiones.leer(m.comoLista())!!
    }

    private fun carta(id: String, mapa: String, rotulo: String, progreso: Int, alvo: Int, estado: String = "disponivel", mob: Int = 1002) =
        """{"id":"$id","origem":"jornada","estado":"$estado","titulo":"Caçar $alvo","mapa":"$mapa","mapaRotulo":"$rotulo","objetivos":[{"id":"matar-$mob","progresso":$progreso,"alvo":$alvo}]}"""

    @Test
    fun `se caza en su mapa sin aceptarla y completa sale de la cola sin entregarla`() {
        val l = lista(carta("j1", "prt_fild08", "Campo de Prontera 08", 10, 60), carta("j2", "prt_fild08", "Campo de Prontera 08", 30, 30, "pronta"))
        val j1 = l.misiones.first { it.id == "j1" }
        assertEquals("jornada", j1.origen); assertFalse(j1.aceptada)
        val p = PilotoDeMisiones().also { it.agregar("j2"); it.agregar("j1"); it.nivelPersonaje = 20 }
        // Antes: «Entregar» la completa (el servidor lo rechazaba) y «Aceptar» la otra (el juego no tiene cómo). Ahora la completa sale
        // y la otra se caza directo: solo el Poring.
        val c = p.decidir(l, cat, null) as PasoPiloto.Cazar
        assertEquals("j1", c.mision); assertEquals("prt_fild08", c.mapa); assertEquals(listOf(1063), c.ignorar)
        assertEquals(listOf("j1"), p.cola.toList())
        // Lo que se hace solo ya no la recibe.
        assertTrue(MisionesSolas.pendientes(l).none { it.second.origen == "jornada" })
        // Y el piloto la toma solo, de relleno (v1.276; en la v1.275 se ponía con «Hacer»): la completa no.
        assertEquals(listOf(PlanDeMisiones.Toma("j1", "la Jornada en Campo de Prontera 08: «Caçar 60»", relleno = true, mapa = "Campo de Prontera 08")),
            PlanDeMisiones.tomar(l, null, PilotoDeMisiones(), PlanDeMisiones.Quien(20, cat)))
    }

    @Test
    fun `bloqueada o con su mapa cerrado espera`() {
        val b = lista(carta("j3", "prt_fild08", "Campo de Prontera 08", 0, 60, "bloqueada"))
        val e = PilotoDeMisiones().also { it.agregar("j3") }.decidir(b, cat, null) as PasoPiloto.Esperar
        assertTrue("se abre cuando eliges una profesión" in e.texto, e.texto)
        // Solo cuentan los que caces en su mapa: no se busca otro donde viva el Raydric.
        val g = lista(carta("j4", "gl_cas01", "Glast Heim", 0, 20, mob = 1163))
        val e2 = PilotoDeMisiones().also { it.agregar("j4"); it.nivelPersonaje = 30 }.decidir(g, cat, null) as PasoPiloto.Esperar
        assertEquals("«Caçar 20»: Glast Heim abre en el nivel 60; solo cuentan los que caces ahí.", e2.texto)
    }
}
