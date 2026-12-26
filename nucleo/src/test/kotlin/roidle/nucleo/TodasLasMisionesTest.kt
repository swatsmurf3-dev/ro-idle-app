package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.214: la revisión de todos los tipos de misión del juego (tablero, vagas por tipo, tarjetas del canal nuevo, Eden, Historia, Álbum de
 * Memorias, lo que se hace solo) para que ninguna se escape ni termine en un aviso falso.
 */
class TableroCompletoTest {
    // Mjolnir 06: Zangão (1004) suelta Mel (518); también hay Argiope (1099) y Rocker (1052).
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"mjolnir_06","rotulo":"Mjolnir 06","nivelQueAbre":1,"nivelMedio":30,"monstros":[
          {"mobId":1004,"nome":"Zangão","drops":[518]},{"mobId":1099,"nome":"Argiope","drops":[]},{"mobId":1052,"nome":"Rocker","drops":[]}]}]}""")))

    private fun tablero(vararg contratos: String, vagas: String = """{"usadas":1,"max":3}"""): ListaDeMisiones {
        val v2 = EstadoMisionesV2()
        v2.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        v2.aplicar("""{"v":1,"tipo":"quadro","faixa":"26-40","vagas":$vagas,"missoes":[${contratos.joinToString(",")}]}""")
        return LectorDeMisiones.leer(v2.comoLista())!!
    }

    private val caza = """{"id":7,"estado":"em-curso","alvoNome":"Zangão","mobId":1004,"atual":12,"total":30,"mapa":"mjolnir_06","mapaRotulo":"Mjolnir 06",
        "expBase":1500,"expClasse":900}"""

    @Test
    fun `el contrato de caza tiene su monstruo, el titulo del juego y la EXP de expBase`() {
        val m = tablero(caza).misiones.single()
        assertEquals("quadro-7", m.id); assertEquals("Cazar 30× Zangão", m.nombre)
        val o = m.objetivos.single()
        assertEquals("matar-1004", o.id); assertEquals(1004, o.monstruo); assertEquals("12/30", o.progreso()); assertEquals("mjolnir_06", o.mapa)
        assertEquals(listOf("1,500 de EXP base", "900 de EXP de clase"), m.recompensas.map { it.replace('.', ',') })
        // El piloto ataca solo al Zangão (antes, sin el monstruo, a todo el mapa).
        val p = PilotoDeMisiones().also { it.agregar("quadro-7") }
        val c = p.decidir(tablero(caza), cat, "prontera") as PasoPiloto.Cazar
        assertEquals("mjolnir_06", c.mapa); assertEquals(listOf(1099, 1052), c.ignorar)
    }

    @Test
    fun `cazar y entregar tiene las dos partes y no se queda esperando con los objetos juntos`() {
        val m = """{"id":8,"estado":"em-curso","alvoNome":"Zangão","mobId":1004,"atual":10,"total":30,"mapa":"mjolnir_06","entrega":"matar-e-entregar",
            "itens":[{"id":518,"quantidade":5,"tem":5,"nome":"Mel"}],"expBase":2000}"""
        val l = tablero(m)
        val x = l.misiones.single()
        assertEquals("Cazar 30× Zangão y entregar los objetos", x.nombre)
        assertEquals(listOf("matar-1004", "coletar-518"), x.objetivos.map { it.id })
        // Los 5 de Mel ya están; faltan 20 abates: se caza (antes solo estaba el objeto y el piloto esperaba «que el servidor la marque lista»).
        val p = PilotoDeMisiones().also { it.agregar("quadro-8") }
        val c = p.decidir(l, cat, null) as PasoPiloto.Cazar
        assertEquals("matar-1004", c.objetivo.id)
    }

    @Test
    fun `solo entrega, llevar el encargo y la forma vieja`() {
        val entrega = tablero("""{"id":9,"estado":"oferecida","acao":"aceitar","alvoNome":null,"itens":[{"id":518,"quantidade":5,"tem":2,"nome":"Mel"}],"expBase":800}""").misiones.single()
        assertEquals("Entregar 5× Mel", entrega.nombre); assertEquals(listOf("coletar-518"), entrega.objetivos.map { it.id })
        assertEquals(518, entrega.objetivos.single().itemId); assertTrue(entrega.sePuedeAceptar)
        val encargo = tablero("""{"id":10,"estado":"pronta","acao":"receber","alvoNome":null,"entrega":"toque","expBase":300}""").misiones.single()
        assertEquals("Llevar el encargo", encargo.nombre); assertTrue(encargo.objetivos.isEmpty()); assertTrue(encargo.lista)
        // La forma que leía la app antes (título y «onde») sigue igual.
        val viejo = tablero("""{"id":7,"titulo":"Hornet Hunting","estado":"em-curso","atual":3,"total":10,"onde":{"mapa":"mjolnir_06","rotulo":"Mjolnir 06"},"exp":"300 EXP"}""").misiones.single()
        assertEquals("Hornet Hunting", viejo.nombre); assertEquals("3/10", viejo.objetivos.single().progreso()); assertEquals(listOf("300 EXP"), viejo.recompensas)
    }

    @Test
    fun `el rechazo del contrato se dice y el piloto espera en vez de avisar que falta un NPC`() {
        val lleno = tablero("""{"id":11,"estado":"oferecida","alvoNome":"Rocker","mobId":1052,"total":20,"mapa":"mjolnir_06","recusa":{"motivo":"vagas","max":3}}""",
            vagas = """{"usadas":3,"max":3}""")
        val m = lleno.misiones.single()
        assertEquals("ya tienes 3 contratos en curso: recibe o abandona uno", m.rechazo); assertFalse(m.sePuedeAceptar)
        val p = PilotoDeMisiones().also { it.agregar("quadro-11") }
        val e = p.decidir(lleno, cat, null)
        assertTrue(e is PasoPiloto.Esperar, "$e"); assertTrue("contratos en curso" in (e as PasoPiloto.Esperar).texto)
        // Recarga con lo que falta, nivel, uno a la vez.
        val recarga = tablero("""{"id":12,"estado":"recarga","alvoNome":"Rocker","mobId":1052,"total":20,"faltaMs":5400000}""").misiones.single()
        assertEquals("ya la entregaste: vuelve en 1 h 30 min", recarga.rechazo)
        assertEquals("abre en el nivel 35", tablero("""{"id":13,"estado":"oferecida","alvoNome":"Rocker","total":20,"recusa":{"motivo":"nivel","nivel":35}}""").misiones.single().rechazo)
        assertTrue("un contrato a la vez" in tablero("""{"id":14,"estado":"oferecida","alvoNome":"Rocker","total":20,"recusa":{"motivo":"uma-por-vez"}}""").misiones.single().rechazo!!)
    }
}

class VagasPorTipoTest {
    private fun v2(vararg mensajes: String): ListaDeMisiones {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[],"execucao":{"maximo":3,"aceitas":["quadro-1","quadro-2","quadro-3"]}}""")
        mensajes.forEach { e.aplicar(it) }
        return LectorDeMisiones.leer(e.comoLista())!!
    }

    private val tableroLleno = """{"v":1,"tipo":"quadro","faixa":"26-40","vagas":{"usadas":3,"max":3},"missoes":[
        {"id":4,"estado":"oferecida","acao":"aceitar","alvoNome":"Rocker","mobId":1052,"total":20}]}"""
    private val eden = """{"v":1,"tipo":"eden","nivel":30,"vagas":{"usadas":0,"max":1},"graus":[{"grau":2,"estado":"disponivel","cursos":[
        {"id":"curso-2","nome":"Curso de Payon","estado":"disponivel","sugerido":true,"acao":{"acao":"aceitar"},
         "objetivos":[{"id":"o1","descricao":"Caçar 20","mob":1002,"progresso":0,"alvo":20}]}]}]}"""

    @Test
    fun `tres contratos no dejan sin vaga al Eden ni a la prueba de clase`() {
        val l = v2(tableroLleno, eden)
        assertTrue(l.sinVaga) // el total de antes: 3 de 3
        assertEquals(3 to 3, l.vagas["quadro"]); assertEquals(0 to 1, l.vagas["degrau"])
        val contrato = l.misiones.first { it.id == "quadro-4" }
        val curso = l.misiones.first { it.id == "curso-2" }
        assertTrue(l.sinVagaPara(contrato)); assertFalse(l.sinVagaPara(curso))
        val prueba = curso.copy(id = "prova-espadachim", tipo = "marco")
        assertFalse(l.sinVagaPara(prueba))
        // El piloto acepta el curso (antes: «Sin vaga para aceptar») y espera con el contrato.
        val p = PilotoDeMisiones().also { it.agregar("curso-2") }
        assertEquals(PasoPiloto.Aceptar("curso-2"), p.decidir(l, null, null))
        val q = PilotoDeMisiones().also { it.agregar("quadro-4") }
        assertTrue((q.decidir(l, null, null) as PasoPiloto.Esperar).texto.startsWith("Sin cupo para aceptar"))
        // Y el Eden de la app lo pone en la cola.
        assertEquals(listOf("curso-2"), PlanDeEden.cola(l))
    }

    @Test
    fun `las vagas de la ejecucion por tipo y sin ellas el total de antes`() {
        val l = LectorDeMisiones.leer("""{"v":1,"missoes":[{"id":"primeiros-passos","titulo":"Primeiros Passos","estado":"disponivel","objetivos":[]},
            {"id":"habilidade-codice","titulo":"O Códice","estado":"disponivel","objetivos":[]}],
            "execucao":{"maximo":3,"aceitas":["a","b","c"],"vagas":{"historia":1,"quadro":0,"degrau":0},"limites":{"historia":1,"quadro":3,"degrau":1}}}""")!!
        assertTrue(l.sinVagaPara(l.misiones[0])) // el Prólogo ocupa la vaga de la Historia
        assertFalse(l.sinVagaPara(l.misiones[1])) // las habilidades no ocupan
        // El canal viejo (sin vagas por tipo): el total, como antes.
        val viejo = LectorDeMisiones.leer("""{"v":1,"missoes":[{"id":"x","titulo":"X","estado":"disponivel","objetivos":[]}],"execucao":{"maximo":3,"aceitas":["a","b","c"]}}""")!!
        assertTrue(viejo.sinVagaPara(viejo.misiones[0]))
        assertFalse(viejo.sinVagaPara(viejo.misiones[0].copy(tipo = "jornada")))
    }
}

class TarjetasDelCanalNuevoTest {
    private fun tarjetas(vararg c: String): Map<String, Mision> {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[${c.joinToString(",")}],"execucao":{"maximo":3,"aceitas":[]}}""")
        return LectorDeMisiones.leer(e.comoLista())!!.misiones.associateBy { it.id }
    }

    @Test
    fun `acaoPrincipal dice si se acepta y la recusa por que no`() {
        val l = tarjetas(
            """{"id":"geleia-para-a-academia","titulo":"Geleia","estado":"disponivel","acaoPrincipal":{"acao":"iniciar","rotulo":"Aceitar"},"objetivos":[]}""",
            """{"id":"caca-repetida","titulo":"Caça","estado":"disponivel","acaoPrincipal":null,"recusa":"Em recarga: 150 s","objetivos":[]}""",
            """{"id":"so-npc","titulo":"Fale com o Guia","estado":"disponivel","acaoPrincipal":null,"objetivos":[]}""",
            """{"id":"bloq","titulo":"Futura","estado":"bloqueada","acaoPrincipal":null,"recusa":"requer nivel 40","objetivos":[]}""",
            """{"id":"sem-vaga","titulo":"Outra","estado":"disponivel","acaoPrincipal":null,"recusa":"vaga","objetivos":[]}""")
        assertTrue(l.getValue("geleia-para-a-academia").sePuedeAceptar); assertNull(l.getValue("geleia-para-a-academia").rechazo)
        val rep = l.getValue("caca-repetida")
        assertEquals(150, rep.esperaSeg); assertEquals("vuelve en 3 min", rep.rechazo); assertFalse(rep.sePuedeAceptar)
        assertFalse(l.getValue("so-npc").ejecutable); assertNull(l.getValue("so-npc").rechazo)
        assertEquals("abre en el nivel 40", l.getValue("bloq").rechazo)
        // El piloto: espera con el motivo; solo la que de verdad no se acepta desde la ventana avisa del NPC.
        val lista = ListaDeMisiones(l.values.toList(), 3, 0)
        fun paso(id: String) = PilotoDeMisiones().also { it.agregar(id) }.decidir(lista, null, null)
        assertEquals(PasoPiloto.Aceptar("geleia-para-a-academia"), paso("geleia-para-a-academia"))
        assertTrue((paso("caca-repetida") as PasoPiloto.Esperar).texto.contains("vuelve en 3 min"))
        assertTrue(paso("so-npc") is PasoPiloto.Npc)
        assertEquals("«Futura» está bloqueada todavía: abre en el nivel 40.", (paso("bloq") as PasoPiloto.Esperar).texto)
        assertTrue((paso("sem-vaga") as PasoPiloto.Esperar).texto.contains("no hay espacio libre"))
        // Sin el campo (el canal viejo o un servidor que no lo manda), como antes.
        assertTrue(tarjetas("""{"id":"nova","titulo":"Nova","estado":"disponivel","objetivos":[]}""").getValue("nova").sePuedeAceptar)
    }

    @Test
    fun `el rechazo de un curso del Eden y de una prueba ya no es un aviso de NPC`() {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        e.aplicar("""{"v":1,"tipo":"eden","nivel":20,"graus":[{"grau":1,"estado":"disponivel","cursos":[
            {"id":"curso-a","nome":"Curso A","estado":"disponivel","recusa":"Receba ou abandone o curso em andamento","objetivos":[{"id":"o","mob":1002,"progresso":0,"alvo":10}]},
            {"id":"curso-b","nome":"Curso B","estado":"em-andamento","recusa":"qualquer coisa","objetivos":[{"id":"o","mob":1002,"progresso":0,"alvo":10}]}]}]}""")
        e.aplicar("""{"v":1,"tipo":"marco","provas":[{"id":"prova-x","titulo":"Prova X","estado":"disponivel","recusa":"Nível 10 necessário","objetivos":[]}]}""")
        val l = LectorDeMisiones.leer(e.comoLista())!!
        val a = l.misiones.first { it.id == "curso-a" }
        assertEquals("Receba ou abandone o curso em andamento", a.rechazo); assertNull(a.npc)
        assertNull(l.misiones.first { it.id == "curso-b" }.rechazo)
        assertEquals("Nível 10 necessário", l.misiones.first { it.id == "prova-x" }.rechazo)
        val p = PilotoDeMisiones().also { it.agregar("curso-a") }
        assertTrue(p.decidir(l, null, null) is PasoPiloto.Esperar)
    }

    @Test
    fun `los motivos del servidor en palabras`() {
        assertTrue("contratos del Tablón" in Textos.rechazo("vagas"))
        assertTrue("ya está en curso" in Textos.rechazo("ja-aceita"))
        assertTrue("a la vez" in Textos.rechazo("uma-por-vez"))
        assertTrue("vuelve en 2 min" in Textos.rechazo("Em recarga: 90 s"))
        assertEquals("un motivo cualquiera", Textos.rechazo("un motivo cualquiera"))
    }

    @Test
    fun `un objetivo de subir de nivel espera cazando en vez de avisar que falta algo dentro del juego`() {
        val l = LectorDeMisiones.leer("""{"v":1,"missoes":[{"id":"cronica-1-5","titulo":"Mais forte","estado":"em-andamento","aceita":true,"pronta":false,
            "objetivos":[{"id":"nivel","descricao":"Chegue ao nível 20","progresso":15,"alvo":20}],"recompensas":[]}],"execucao":{"maximo":3,"aceitas":["cronica-1-5"]}}""")!!
        val e = PilotoDeMisiones().also { it.agregar("cronica-1-5") }.decidir(l, null, null)
        assertTrue(e is PasoPiloto.Esperar, "$e"); assertTrue("subiendo de nivel" in (e as PasoPiloto.Esperar).texto)
    }
}

class HistoriaQueSigueTest {
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"pay_fild04","rotulo":"Payon 04","nivelQueAbre":1,"nivelMedio":20,"monstros":[
          {"mobId":1031,"nome":"Poporing","drops":[]},{"mobId":1002,"nome":"Poring","drops":[]},{"mobId":1063,"nome":"Lunatic","drops":[]}]}]}""")))

    private fun historia(json: String): Pair<EstadoMisionesV2, Historia?> {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        e.aplicar(json)
        return e to e.historia()
    }

    private val capitulos = """"capitulos":[{"numero":0,"estado":"concluido"},{"numero":1,"estado":"concluido"},{"numero":2,"estado":"bloqueado","motivo":"nivel","nivelMin":26}]"""

    @Test
    fun `con el capitulo terminado espera el siguiente y no se quita de la cola`() {
        val (_, h) = historia("""{"v":1,"tipo":"historia",$capitulos,"atual":null,"proximo":{"capitulo":2,"nivel":26},"vaga":{}}""")
        assertNotNull(h); assertNull(h.actual); assertEquals(26, h.proximoNivel); assertFalse(h.terminada)
        assertEquals("El capítulo 2 abre en el nivel 26.", h.espera)
        val p = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA); it.nivelPersonaje = 20 }
        val e = p.decidir(ListaDeMisiones(emptyList(), null, 0), cat, null, h) as PasoPiloto.Esperar
        assertEquals("Historia: el capítulo 2 abre en el nivel 26; sigo cuando llegues.", e.texto)
        assertTrue(PilotoDeMisiones.HISTORIA in p.cola)
        // Todos los pasos hechos y el servidor todavía no dice el siguiente: también espera.
        val (_, h2) = historia("""{"v":1,"tipo":"historia",$capitulos,"atual":{"capitulo":1,"titulo":"Capítulo 1","passos":[{"numero":1,"id":"c1-p1","tipo":"cena","estado":"feito"}]},"vaga":{}}""")
        assertNull(h2!!.actual); assertFalse(h2.terminada)
        assertTrue(p.decidir(ListaDeMisiones(emptyList(), null, 0), cat, null, h2) is PasoPiloto.Esperar)
        assertTrue(PilotoDeMisiones.HISTORIA in p.cola)
    }

    @Test
    fun `al final de las Cronicas se quita y parada por el estilo pasa a Aventura completa`() {
        val fin = """"capitulos":[{"numero":5,"estado":"concluido"},{"numero":6,"estado":"concluido"}]"""
        val (_, h) = historia("""{"v":1,"tipo":"historia",$fin,"atual":null,"proximo":null,"vaga":{}}""")
        assertTrue(h!!.terminada); assertEquals("Llegaste al fin de las Crónicas de Midgard.", h.espera)
        val p = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA) }
        assertEquals(PasoPiloto.Listo, p.decidir(ListaDeMisiones(emptyList(), null, 0), cat, null, h))
        assertFalse(PilotoDeMisiones.HISTORIA in p.cola)
        val (_, parada) = historia("""{"v":1,"tipo":"historia",$capitulos,"pausada":true,"atual":{"capitulo":1,"passos":[{"numero":2,"id":"c1-p2","tipo":"cacar","estado":"atual","mapa":"pay_fild04","atual":0,"total":10}]},"vaga":{}}""")
        val q = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA) }
        // v1.215: se pasa a «Aventura completa» (antes solo lo decía y esperaba a que lo cambiaras tú).
        assertEquals(PasoPiloto.EstiloAventura, q.decidir(ListaDeMisiones(emptyList(), null, 0), cat, null, parada, ahora = 1_000_000L))
    }

    @Test
    fun `las partes del paso dicen a quien cazar y el delta las actualiza`() {
        val (e, h) = historia("""{"v":1,"tipo":"historia",$capitulos,"atual":{"capitulo":1,"titulo":"A praga de Payon","passos":[
            {"numero":2,"id":"c1-p2","tipo":"cacar","titulo":"Limpe o campo","estado":"atual","mapa":"pay_fild04","atual":5,"total":20,
             "partes":[{"rotulo":"Poring","atual":10,"total":10},{"rotulo":"Lunatic","atual":0,"total":10}]}]},"vaga":{}}""")
        assertEquals(listOf("Poring" to true, "Lunatic" to false), h!!.actual!!.partes.map { it.rotulo to it.completa })
        val p = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA) }
        val c = p.decidir(ListaDeMisiones(emptyList(), null, 0), cat, null, h) as PasoPiloto.Cazar
        // Falta el Lunatic: ese, no los Poring ya hechos ni el Poporing (el título no nombra a nadie).
        assertEquals(listOf(1031, 1002), c.ignorar)
        assertTrue(e.aplicar("""{"v":1,"tipo":"historia-delta","passos":[{"id":"c1-p2","atual":8,"partes":[10,3]}]}""").cambio)
        assertEquals(listOf(10, 3), e.historia()!!.actual!!.partes.map { it.actual })
        assertEquals(8, e.historia()!!.actual!!.actual)
    }
}

class AlbumDeMemoriasTest {
    private val album = """{"v":1,"tipo":"album","total":18,"guardadas":2,"memorias":[
        {"id":"memoria-1","tipo":"capitulo","estado":"guardada","titulo":"Memória 1","capitulo":1},
        {"id":"pagina-rasgada-1052","tipo":"pagina","estado":"achada","titulo":"O diário do mineiro","dica":"Rocker","atual":0,"total":30,"acao":"aceitar",
         "premio":{"expBase":5000,"expClasse":3000,"zeny":2000},"capitulo":1},
        {"id":"pagina-rasgada-1066","tipo":"pagina","estado":"em-curso","titulo":"Uma carta","dica":"Vadon","atual":12,"total":30,"acao":null,"premio":{"expBase":5000}},
        {"id":"pagina-rasgada-1132","tipo":"pagina","estado":"pronta","titulo":"Um mapa","dica":"Khalitzburg","atual":30,"total":30,"acao":"receber","premio":{"expBase":9000}},
        {"id":"pagina-rasgada-1163","tipo":"pagina","estado":"oculta","titulo":null,"dica":"Raydric","atual":0,"total":30,"acao":null},
        {"id":"pagina-rasgada-1188","tipo":"pagina","estado":"guardada","titulo":"Antiga","dica":"Bongun","atual":30,"total":30,"acao":null}]}"""

    @Test
    fun `las paginas rasgadas son misiones sin vaga del canal nuevo`() {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[],"execucao":{"maximo":3,"aceitas":["a","b","c"]}}""")
        assertTrue(e.aplicar(album).cambio)
        val l = LectorDeMisiones.leer(e.comoLista())!!
        val paginas = l.misiones.filter { it.origen == "album" }.associateBy { it.id }
        assertEquals(setOf("pagina-rasgada-1052", "pagina-rasgada-1066", "pagina-rasgada-1132"), paginas.keys)
        val achada = paginas.getValue("pagina-rasgada-1052")
        assertTrue(achada.sePuedeAceptar); assertFalse(l.sinVagaPara(achada)) // 3 de 3 aceptadas y la página igual entra
        assertEquals(1052, achada.objetivos.single().monstruo); assertEquals("Cazar 30 Rocker", achada.objetivos.single().texto)
        assertEquals(listOf("5,000 de EXP base", "3,000 de EXP de clase", "2,000 zeny"), achada.recompensas.map { it.replace('.', ',') })
        assertEquals("12/30", paginas.getValue("pagina-rasgada-1066").objetivos.single().progreso())
        assertTrue(paginas.getValue("pagina-rasgada-1132").lista)
        assertTrue(e.tiene("pagina-rasgada-1052"))
        // En la cola del piloto: la hallada la acepta; la que está en curso la caza donde vive su monstruo.
        val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[{"mapa":"prt_fild05","rotulo":"Campo 05","nivelQueAbre":1,"nivelMedio":10,
            "monstros":[{"mobId":1052,"nome":"Rocker","drops":[]},{"mobId":1002,"nome":"Poring","drops":[]}]},
            {"mapa":"cmd_fild01","rotulo":"Costa 01","nivelQueAbre":1,"nivelMedio":20,
            "monstros":[{"mobId":1066,"nome":"Vadon","drops":[]},{"mobId":1002,"nome":"Poring","drops":[]}]}]}""")))
        assertEquals(PasoPiloto.Aceptar("pagina-rasgada-1052"), PilotoDeMisiones().also { it.agregar("pagina-rasgada-1052") }.decidir(l, cat, null))
        val c = PilotoDeMisiones().also { it.agregar("pagina-rasgada-1066") }.decidir(l, cat, null) as PasoPiloto.Cazar
        assertEquals("cmd_fild01", c.mapa); assertEquals(listOf(1002), c.ignorar)
    }

    @Test
    fun `lo que se hace solo recibe lo listo y acepta las paginas sin tocar lo del piloto`() {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        e.aplicar(album)
        e.aplicar("""{"v":1,"tipo":"quadro","faixa":"26-40","vagas":{"usadas":2,"max":3},"missoes":[
            {"id":5,"estado":"pronta","acao":"receber","alvoNome":"Rocker","mobId":1052,"atual":20,"total":20},
            {"id":6,"estado":"em-curso","alvoNome":"Rocker","mobId":1052,"atual":3,"total":20}]}""")
        e.aplicar("""{"v":1,"tipo":"especiais","completo":true,"jornada":{"cartoes":[{"id":"jornada-poring","origem":"jornada","titulo":"Jornada: Poring","estado":"pronta",
            "objetivos":[{"descricao":"Cace 50","progresso":50,"alvo":50}]}]},"armas":[]}""")
        val l = LectorDeMisiones.leer(e.comoLista())!!
        val solas = MisionesSolas.pendientes(l)
        // La Jornada lista no (v1.275): la paga el juego solo; el servidor rechazaba «receber».
        assertEquals(listOf("receber" to "pagina-rasgada-1132", "receber" to "quadro-5", "aceitar" to "pagina-rasgada-1052").sortedBy { it.second },
            solas.map { it.first to it.second.id }.sortedBy { it.second })
        assertTrue(solas.takeWhile { it.first == "receber" }.size == 2) // primero lo que paga
        // Lo que está en la cola del piloto lo hace el piloto.
        assertFalse(MisionesSolas.pendientes(l, listOf("quadro-5")).any { it.second.id == "quadro-5" })
        assertEquals("Tablón: recibo el contrato «Cazar 20× Rocker».", MisionesSolas.texto("receber", l.misiones.first { it.id == "quadro-5" }))
    }
}
