package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MisionesTest {
    // Recortado de lo que mandó el servidor el 21-nov-2026, más una aceptada y una lista (inventadas con el mismo formato).
    private val lista = """{"v":1,"missoes":[
      {"id":"primeiros-passos","tipo":"principal","titulo":"Primeiros Passos","descricao":"O Guia da Academia ensina o básico.","dificuldade":"F","estado":"concluida","requisito":null,"executavel":true,"repetivel":false,"cooldownS":0,"aceita":false,"pronta":false,"npc":"Guia da Academia",
       "objetivos":[{"id":"matar-1002","descricao":"Caçar 25 Poring","progresso":25,"alvo":25,"mapa":"prt_fild08","mapaRotulo":"Campo de Prontera"}],
       "recompensas":[{"tipo":"expBase","quantidade":120,"itemId":null,"habilidade":null,"rotulo":"120 de EXP de base"},{"tipo":"item","quantidade":5,"itemId":501,"habilidade":null,"rotulo":"5x Poção Vermelha"}],"classes":null},
      {"id":"geleia","tipo":"principal","titulo":"Jellopy para a Academia","estado":"em-andamento","executavel":true,"repetivel":false,"cooldownS":0,"aceita":true,"pronta":false,
       "objetivos":[{"id":"coletar-909","descricao":"Coletar 8 Jellopy","progresso":3,"alvo":8,"mapa":"prt_fild08","mapaRotulo":"Campo de Prontera","itemId":909,"nomeDoItem":"Jellopy"}],"recompensas":[]},
      {"id":"lista","titulo":"Pronta","estado":"em-andamento","aceita":true,"pronta":true,"objetivos":[{"id":"matar-1063","descricao":"Caçar 5 Lunático","progresso":5,"alvo":5,"mapa":"prt_fild08"}],"recompensas":[]},
      {"id":"troca-de-classe","titulo":"Troca de Classe","estado":"disponivel","executavel":false,"aceita":false,"pronta":false,"objetivos":[{"id":"escolher-classe","descricao":"Fale com um Mestre","progresso":0,"alvo":1}],"recompensas":[]},
      {"id":"nova","titulo":"Nova","estado":"disponivel","executavel":true,"aceita":false,"pronta":false,"cooldownS":0,"objetivos":[],"recompensas":[]}
    ],"execucao":{"maximo":3,"aceitas":["geleia","lista"]}}"""

    @Test
    fun `lee el formato real del servidor`() {
        val l = assertNotNull(LectorDeMisiones.leer(lista))
        assertEquals(3, l.maximoAceptadas); assertEquals(2, l.aceptadas); assertFalse(l.sinVaga)
        val m = l.misiones.associateBy { it.id }
        with(m.getValue("primeiros-passos")) {
            assertEquals("Primeiros Passos", nombre)
            assertEquals("Terminadas", grupo)
            assertEquals(listOf("120 de EXP de base", "5x Poção Vermelha"), recompensas)
            assertEquals(1002, objetivos[0].monstruo)
            assertTrue(objetivos[0].completo)
        }
        with(m.getValue("geleia")) {
            assertEquals("En curso", grupo)
            assertEquals("3/8", objetivos[0].progreso())
            assertEquals(909, objetivos[0].itemId)
            assertEquals("prt_fild08", destino!!.mapa)
        }
        assertEquals("Listas para entregar", m.getValue("lista").grupo)
        assertNull(m.getValue("lista").destino)
        assertFalse(m.getValue("troca-de-classe").sePuedeAceptar) // executavel false: se hace con el NPC
        assertTrue(m.getValue("nova").sePuedeAceptar)
        assertFalse(m.getValue("primeiros-passos").sePuedeAceptar) // concluida y no repetible
    }

    @Test
    fun `un aviso parcial no reemplaza la lista`() {
        assertNull(LectorDeMisiones.leer("""{"v":3,"parcial":"progresso"}"""))
        assertNull(LectorDeMisiones.leer("no es json"))
    }

    @Test
    fun `ir a cazar un objetivo ataca solo al monstruo o a los que sueltan el objeto`() {
        val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[{"mapa":"prt_fild08","rotulo":"Campo","regiao":"Prontera","nivelQueAbre":1,"nivelMedio":2,"nivelMinimo":1,"nivelMaximo":3,
            "monstros":[{"mobId":1002,"nome":"Poring","drops":[909]},{"mobId":1063,"nome":"Lunático","drops":[705]},{"mobId":1113,"nome":"Drops","drops":[909]}],"expMedia":[3,2]}]}""")))
        val l = LectorDeMisiones.leer(lista)!!.misiones.associateBy { it.id }
        val (a1, i1) = LectorDeMisiones.aQuienAtacar(l.getValue("lista").objetivos[0], cat)
        assertEquals(listOf("Lunático"), a1.map { it.nombre }); assertEquals(listOf("Poring", "Drops"), i1.map { it.nombre })
        val (a2, i2) = LectorDeMisiones.aQuienAtacar(l.getValue("geleia").objetivos[0], cat)
        assertEquals(listOf("Poring", "Drops"), a2.map { it.nombre }); assertEquals(listOf("Lunático"), i2.map { it.nombre })
    }

    @Test
    fun `las acciones de misión van como en el juego`() {
        val b = Armar.czMision("iniciar", "nova")
        val r = Lector(b)
        assertEquals(4075, r.u16()); assertEquals(b.size, r.u16())
        val j = JSONObject(r.resto())
        assertEquals("iniciar", j.getString("acao")); assertEquals("nova", j.getString("id"))
        assertEquals(2, Armar.czPedirMisiones().size)
    }
}

class MisionesV2Test {
    private val parte1 = """{"v":1,"tipo":"estado","rev":7,"parte":1,"partes":2,"cartoes":[
      {"id":"caca-deserto","titulo":"Caça no Deserto","estado":"em-andamento","objetivos":[
        {"id":"matar-1009","descricao":"Caçar 10 Condor","progresso":0,"alvo":10,"mapa":"moc_fild07"},
        {"id":"matar-1166","descricao":"Caçar 10 Baby Desert Wolf","progresso":3,"alvo":10,"mapa":"moc_fild07"}]}]}"""
    private val parte2 = """{"v":1,"tipo":"estado","rev":7,"parte":2,"partes":2,"cartoes":[
      {"id":"nova","titulo":"Nova","estado":"disponivel","objetivos":[]}],"execucao":{"maximo":3,"aceitas":["caca-deserto"]}}"""

    @Test
    fun `arma el estado en partes y aplica el progreso`() {
        val e = EstadoMisionesV2()
        assertFalse(e.aplicar(parte1).cambio); assertFalse(e.listo)
        assertTrue(e.aplicar(parte2).cambio); assertTrue(e.listo)
        var l = LectorDeMisiones.leer(e.comoLista())!!.misiones.associateBy { it.id }
        assertEquals("En curso", l.getValue("caca-deserto").grupo)
        assertEquals("3/10", l.getValue("caca-deserto").objetivos[1].progreso())
        assertEquals("moc_fild07", l.getValue("caca-deserto").destino!!.mapa)
        assertTrue(l.getValue("nova").sePuedeAceptar)
        assertTrue(e.aplicar("""{"v":1,"tipo":"delta","de":7,"rev":8,"progresso":{"caca-deserto":[2,5]}}""").cambio)
        l = LectorDeMisiones.leer(e.comoLista())!!.misiones.associateBy { it.id }
        assertEquals("5/10", l.getValue("caca-deserto").objetivos[1].progreso())
        // un delta de otra revisión pide el estado de nuevo
        assertTrue(e.aplicar("""{"v":1,"tipo":"delta","de":3,"rev":4}""").pedirDeNuevo)
    }

    @Test
    fun `una parte fuera de orden pide el estado de nuevo`() {
        assertTrue(EstadoMisionesV2().aplicar(parte2).pedirDeNuevo)
    }
}

class BuildTest {
    private val datos = DatosDelJuego.delRecurso()
    private val tyr = BuildsDePrueba.deLaComunidad("cavaleiro-tyr")

    @Test
    fun `trae el catalogo ampliado con sus fases y habilidades`() {
        // v1.254: + la pareja de Percepción Mental (bardo-njord y odalisca-njord); v1.262: + la de daño (bardo-tambor y odalisca-tambor);
        // v1.263: − la del Ensemble (bardo-ensemble y odalisca-ensemble), que la de daño reemplaza.
        assertEquals(54, datos.builds.size)
        assertEquals(datos.builds.size, datos.builds.map { it.id }.toSet().size)
        assertEquals(listOf("Novice", "Swordman", "Knight"), tyr.camino)
        assertEquals(1, tyr.fase(5)!!.desde)
        assertEquals(11, tyr.fase(20)!!.desde)
        assertEquals(tyr.fases.last(), tyr.fase(150)) // pasado el último rango, la última fase
        assertEquals("NV_BASIC", tyr.habilidades.first().codigo)
        assertEquals(1, tyr.habilidades.first().id)
    }

    @Test
    fun `cada build trae su equipo por fase y sus cartas`() {
        assertTrue(datos.builds.all { it.equipo.isNotEmpty() && it.cartas.isNotEmpty() })
        assertEquals(1116, tyr.equipo.first().objetos[1]) // Katana
        assertTrue(tyr.cartas.any { it.id == 4133 }) // Raydric
        assertTrue(tyr.equipo.flatMap { it.objetos }.all { datos.objeto(it) != null })
    }

    @Test
    fun `el costo de cada punto es el pre-renovación`() {
        assertEquals(2, SeguirBuild.costo(1)); assertEquals(2, SeguirBuild.costo(10))
        assertEquals(3, SeguirBuild.costo(11)); assertEquals(11, SeguirBuild.costo(98))
    }

    @Test
    fun `sube el atributo que más le falta en proporción`() {
        // Nv 20 → fase 11–40 del Tyr: STR 42, AGI 10, VIT 25, INT 1, DEX 25, LUK 1 (o lo que diga la wiki)
        val obj = tyr.fase(20)!!.objetivo
        val actual = Atributos(obj.str, 1, obj.vit, 1, 1, 1) // le falta DEX y AGI
        val i = SeguirBuild.siguienteAtributo(tyr, 20, actual, 5)
        assertEquals("DEX", Atributos.NOMBRES[i!!].takeIf { obj.dex > 1 } ?: "DEX")
        // Ya llegó a lo de esta fase: sigue con lo que pide la siguiente (v1.185; antes guardaba los puntos hasta el nivel de esa fase).
        val siguiente = tyr.fases.first { it.desde > tyr.fase(20)!!.desde }.objetivo.lista()
        val adelanta = SeguirBuild.siguienteAtributo(tyr, 20, obj, 50)
        kotlin.test.assertNotNull(adelanta); kotlin.test.assertTrue(obj.lista()[adelanta] < siguiente[adelanta])
        // Con todas las fases cumplidas (v1.200), lo que sobra va a los atributos de la última fase en proporción a su objetivo (antes se
        // guardaban para siempre: los 52 de más de la transclase); los que la build deja en 1 no se tocan.
        val ultima = tyr.fases.maxByOrNull { it.desde }!!.objetivo
        val todo = Atributos(maxOf(obj.str, ultima.str), maxOf(obj.agi, ultima.agi), maxOf(obj.vit, ultima.vit), maxOf(obj.int, ultima.int), maxOf(obj.dex, ultima.dex), maxOf(obj.luk, ultima.luk))
        kotlin.test.assertTrue(SeguirBuild.buildCumplida(tyr, 20, todo))
        kotlin.test.assertFalse(SeguirBuild.buildCumplida(tyr, 20, actual))
        val sobra = SeguirBuild.siguienteAtributo(tyr, 20, todo, 50)
        kotlin.test.assertNotNull(sobra)
        val u = ultima.lista(); val t = todo.lista()
        kotlin.test.assertTrue(u[sobra] > 1 && t[sobra] < 99)
        val proporcion = (0 until 6).filter { u[it] > 1 && t[it] < 99 }.minOf { t[it].toDouble() / u[it] }
        assertEquals(proporcion, t[sobra].toDouble() / u[sobra], 1e-9)
        // Con todo en 99, nada.
        assertNull(SeguirBuild.siguienteAtributo(tyr, 20, Atributos(99, 99, 99, 99, 99, 99), 50))
        assertNull(SeguirBuild.siguienteAtributo(tyr, 20, actual, 1)) // 1 punto no alcanza (cuesta 2)
    }

    @Test
    fun `sube la primera habilidad de la build que esté en el árbol y le falte nivel`() {
        val niveles = mapOf(1 to 9, 2 to 0, 3 to 0, 5 to 0) // Básicas ya en 9
        assertEquals(2, SeguirBuild.siguienteHabilidad(tyr, niveles)!!.id)
        assertEquals(3, SeguirBuild.siguienteHabilidad(tyr, niveles, saltar = setOf(2))!!.id)
        assertEquals(1, SeguirBuild.siguienteHabilidad(tyr, mapOf(1 to 3))!!.id)
        assertNull(SeguirBuild.siguienteHabilidad(tyr, mapOf(1 to 9))) // las demás aún no están en su árbol
    }

    @Test
    fun `filtra las builds por la clase actual`() {
        val espadachin = SeguirBuild.buildsPara(datos.builds, "Swordman")
        assertTrue(espadachin.all { "Swordman" in it.camino })
        assertTrue(espadachin.any { it.id == "cavaleiro-tyr" })
        assertEquals(datos.builds.size, SeguirBuild.buildsPara(datos.builds, "Novice").size)
    }

    @Test
    fun `los paquetes de subir puntos miden lo que el cliente`() {
        val a = Armar.czSubirAtributo(4)
        assertEquals(5, a.size); val r = Lector(a)
        assertEquals(0x00bb, r.u16()); assertEquals(17, r.u16()); assertEquals(1, r.u8())
        val h = Armar.czSubirHabilidad(5)
        assertEquals(4, h.size); assertEquals(0x0112, Lector(h).u16())
    }
}

class PilotoTest {
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[{"mapa":"prt_fild08","rotulo":"Campo","regiao":"Prontera","nivelQueAbre":1,"nivelMedio":2,"nivelMinimo":1,"nivelMaximo":3,
        "monstros":[{"mobId":1002,"nome":"Poring","drops":[909]},{"mobId":1063,"nome":"Lunático","drops":[705]},{"mobId":1113,"nome":"Drops","drops":[909]}],"expMedia":[3,2]}]}""")))

    private fun lista(estado: String, aceita: Boolean, pronta: Boolean, progreso: Int, extra: String = "") = LectorDeMisiones.leer("""{"v":1,"missoes":[
        {"id":"geleia","titulo":"Jellopy","estado":"$estado","executavel":true,"aceita":$aceita,"pronta":$pronta,"repetivel":false,
         "objetivos":[{"id":"matar-1063","descricao":"Cazar 5 Lunático","progresso":$progreso,"alvo":5,"mapa":"prt_fild08"},
                      {"id":"coletar-909","descricao":"Juntar 8 Jellopy","progresso":0,"alvo":8,"mapa":"prt_fild08","itemId":909}],"recompensas":[]}
        $extra],"execucao":{"maximo":3,"aceitas":[]}}""")!!

    @Test
    fun `acepta, caza objetivo por objetivo y entrega`() {
        val p = PilotoDeMisiones(); p.agregar("geleia")
        assertEquals(PasoPiloto.Aceptar("geleia"), p.decidir(lista("disponivel", false, false, 0), cat, "prontera"))
        val c1 = p.decidir(lista("em-andamento", true, false, 2), cat, "prontera") as PasoPiloto.Cazar
        assertEquals("prt_fild08", c1.mapa); assertEquals(listOf(1002, 1113), c1.ignorar) // solo Lunático
        val c2 = p.decidir(lista("em-andamento", true, false, 5), cat, "prt_fild08") as PasoPiloto.Cazar
        assertEquals(909, c2.itemId); assertEquals(listOf(1063), c2.ignorar) // los que sueltan Jellopy
        assertEquals(PasoPiloto.Entregar("geleia"), p.decidir(lista("em-andamento", true, true, 5), cat, "prt_fild08"))
        assertEquals(PasoPiloto.Listo, p.decidir(lista("concluida", false, false, 5), cat, "prt_fild08"))
        assertTrue(p.cola.isEmpty())
    }

    @Test
    fun `las de NPC, sin vaga o bloqueadas avisan en vez de actuar`() {
        val p = PilotoDeMisiones(); p.agregar("clase")
        val npc = lista("disponivel", false, false, 0, """,{"id":"clase","titulo":"Cambio de Clase","estado":"disponivel","executavel":false,"aceita":false,"pronta":false,"objetivos":[{"id":"escolher-classe","descricao":"Habla con un maestro","progresso":0,"alvo":1}],"recompensas":[]}""")
        assertTrue(p.decidir(npc, cat, null) is PasoPiloto.Npc)
        p.pausado = true
        assertTrue(p.decidir(npc, cat, null) is PasoPiloto.Esperar)
        p.pausado = false; p.limpiar()
        assertEquals(PasoPiloto.Listo, p.decidir(npc, cat, null))
    }

    @Test
    fun `una de NPC que solo espera deja pasar a la siguiente y luego deja de frenar`() {
        val p = PilotoDeMisiones(); p.agregar("clase"); p.agregar("geleia")
        val l = lista("disponivel", false, false, 0, """,{"id":"clase","titulo":"Cambio de Clase","estado":"disponivel","executavel":false,"aceita":false,"pronta":false,"objetivos":[{"id":"escolher-classe","descricao":"Habla con un maestro","progresso":0,"alvo":1}],"recompensas":[]}""")
        var t = 1_000_000L
        assertTrue(p.decidir(l, cat, null, ahora = t) is PasoPiloto.Npc)
        assertTrue(p.activo) // los primeros 2 min sí frena (puede ser un instante)
        t += PilotoDeMisiones.ESPERA_MAX
        // Pasados 2 min, la de NPC va al final y la siguiente avanza.
        assertEquals(PasoPiloto.Aceptar("geleia"), p.decidir(l, cat, null, ahora = t))
        assertEquals(listOf("geleia", "clase"), p.cola.toList())
        assertTrue(p.activo)
        // Si solo queda la de NPC, el piloto deja de frenar al pase y al autopiloto.
        p.quitar("geleia")
        t += PilotoDeMisiones.ESPERA_MAX
        assertTrue(p.decidir(l, cat, null, ahora = t) is PasoPiloto.Npc)
        assertTrue(p.soloEspera); assertTrue(!p.activo)
    }

    @Test
    fun `tras dos rechazos del servidor deja de insistir un rato`() {
        val p = PilotoDeMisiones(); p.agregar("geleia")
        val l = lista("disponivel", false, false, 0)
        var t = 1_000_000L
        assertEquals(PasoPiloto.Aceptar("geleia"), p.decidir(l, cat, null, ahora = t))
        p.rechazada("geleia", "nivel", t)
        assertEquals(PasoPiloto.Aceptar("geleia"), p.decidir(l, cat, null, ahora = t))
        p.rechazada("geleia", "nivel", t)
        val e = p.decidir(l, cat, null, ahora = t) as PasoPiloto.Esperar
        assertTrue("no deja aceptar" in e.texto && "nivel" in e.texto, e.texto)
        // Pasado el rato, lo vuelve a intentar.
        t += PilotoDeMisiones.RECHAZOS_MS + 1
        assertEquals(PasoPiloto.Aceptar("geleia"), p.decidir(l, cat, null, ahora = t))
    }

    @Test
    fun `sin el mapa en el catálogo no toca lo que ignoras`() {
        val p = PilotoDeMisiones(); p.agregar("geleia")
        val l = LectorDeMisiones.leer("""{"v":1,"missoes":[{"id":"geleia","titulo":"Lejos","estado":"em-andamento","executavel":true,"aceita":true,"pronta":false,"repetivel":false,
            "objetivos":[{"id":"matar-1002","descricao":"Cazar 5 Poring","progresso":0,"alvo":5,"mapa":"mapa_desconocido"}],"recompensas":[]}],"execucao":{"maximo":3,"aceitas":[]}}""")!!
        val c = p.decidir(l, cat, null) as PasoPiloto.Cazar
        assertEquals("mapa_desconocido", c.mapa)
        assertEquals(null, c.ignorar)
    }

    @Test
    fun `una misión que ya no existe se salta tras esperar un minuto por si la lista llegó a medias`() {
        val p = PilotoDeMisiones(); p.agregar("no-existe"); p.agregar("geleia")
        var t = 1_000_000L
        // v1.168: tras un viaje la lista llega por partes; una que falta no se quita enseguida.
        assertTrue(p.decidir(lista("disponivel", false, false, 0), cat, null, ahora = t) is PasoPiloto.Esperar)
        assertEquals(listOf("no-existe", "geleia"), p.cola.toList())
        t += PilotoDeMisiones.FALTA_MAX
        assertEquals(PasoPiloto.Aceptar("geleia"), p.decidir(lista("disponivel", false, false, 0), cat, null, ahora = t))
        assertEquals(listOf("geleia"), p.cola)
    }

    @Test
    fun `una lista a medias no vacía la cola del piloto (v1_168)`() {
        val p = PilotoDeMisiones(); p.agregar("geleia")
        val t = 1_000_000L
        assertEquals(PasoPiloto.Aceptar("geleia"), p.decidir(lista("disponivel", false, false, 0), cat, null, ahora = t))
        // La lista del canal viejo (sin las del canal nuevo) llega al cambiar de servidor de mapa.
        val vacia = LectorDeMisiones.leer("""{"v":1,"fioNovo":1,"missoes":[]}""")!!
        assertTrue(p.decidir(vacia, cat, null, ahora = t + 1_000) is PasoPiloto.Esperar)
        assertEquals(listOf("geleia"), p.cola.toList())
        // Vuelve la completa: sigue donde iba, sin perderla.
        assertEquals(PasoPiloto.Aceptar("geleia"), p.decidir(lista("disponivel", false, false, 0), cat, null, ahora = t + 5_000))
        assertEquals(listOf("geleia"), p.cola.toList())
    }

    @Test
    fun `una entregada que deja de venir sale enseguida, sin esperar`() {
        val p = PilotoDeMisiones(); p.agregar("geleia"); p.agregar("otra")
        val t = 1_000_000L
        assertEquals(PasoPiloto.Entregar("geleia"), p.decidir(lista("em-andamento", true, true, 5), cat, null, ahora = t))
        // El servidor la quita de la lista al entregarla (el tablero, la Jornada): la siguiente avanza ya.
        val sinElla = LectorDeMisiones.leer("""{"v":1,"missoes":[{"id":"otra","titulo":"Otra","estado":"disponivel","executavel":true,"aceita":false,"pronta":false,"objetivos":[],"recompensas":[]}],"execucao":{"maximo":3,"aceitas":[]}}""")!!
        assertEquals(PasoPiloto.Aceptar("otra"), p.decidir(sinElla, cat, null, ahora = t + 1_000))
        assertEquals(listOf("otra"), p.cola.toList())
    }

    @Test
    fun `el curso de un acompañante que ya quedó listo sale enseguida`() {
        val p = PilotoDeMisiones(); p.agregar("grupo:0:curso"); p.agregar("geleia")
        // Ya no viene entre los cursos del grupo (lo entrega el acompañante): no se espera.
        assertEquals(PasoPiloto.Aceptar("geleia"), p.decidir(lista("disponivel", false, false, 0), cat, null, ahora = 1_000_000L))
        assertEquals(listOf("geleia"), p.cola.toList())
    }

    private val historiaJson = """{"v":1,"tipo":"historia","capitulos":[{"numero":1}],"vaga":{},"atual":{"numero":1,"titulo":"O Chamado","passos":[
        {"numero":1,"id":"c1","tipo":"cena","titulo":"Fale com o Guia","estado":"atual","acao":"ver-cena","cena":{"id":"cena-1","vista":false}},
        {"numero":2,"id":"m1","tipo":"cacar","titulo":"Caçar Porings","estado":"a-seguir","mapa":"prt_fild08","atual":0,"total":10}]}}"""

    @Test
    fun `la historia abre la escena, la cierra si no pregunta y elige la primera opcion si pregunta`() {
        val v2 = EstadoMisionesV2()
        v2.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        assertTrue(v2.aplicar(historiaJson).cambio)
        val h = assertNotNull(v2.historia())
        assertEquals("c1", h.actual!!.id)
        val p = PilotoDeMisiones(); p.agregar(PilotoDeMisiones.HISTORIA)
        val l = LectorDeMisiones.leer(v2.comoLista())!!
        assertEquals(PasoPiloto.PedirEscena("cena-1"), p.decidir(l, cat, null, h, v2.escena()))
        v2.aplicar("""{"v":1,"tipo":"cena","id":"cena-1","npc":{"nome":"Guia"},"falas":[{"texto":"Olá"}]}""")
        assertEquals(PasoPiloto.CerrarEscena("cena-1"), p.decidir(l, cat, null, h, v2.escena()))
        v2.aplicar("""{"v":1,"tipo":"cena","id":"cena-1","npc":{"nome":"Guia"},"falas":[{"texto":"Escolha"}],"escolha":{"pergunta":"Qual caminho?","opcoes":[{"id":"a","rotulo":"Floresta"},{"id":"b","rotulo":"Deserto"}]}}""")
        // v1.215: el piloto elige solo (la primera opción: el servidor no dice qué da cada una); antes esperaba al jugador.
        assertEquals(PasoPiloto.Escoger("cena-1", "a", "Floresta", "Qual caminho?"), p.decidir(l, cat, null, h, v2.escena()))
    }

    @Test
    fun `un paso de cazar de la historia va a su mapa y uno de aceptar se acepta`() {
        val cazar = LectorDeHistoria.historia(JSONObject(historiaJson.replace("\"estado\":\"atual\",\"acao\":\"ver-cena\"", "\"estado\":\"feito\"").replace("\"estado\":\"a-seguir\"", "\"estado\":\"atual\"")))!!
        val p = PilotoDeMisiones(); p.agregar(PilotoDeMisiones.HISTORIA)
        val l = LectorDeMisiones.leer("""{"v":1,"missoes":[]}""")!!
        val c = p.decidir(l, cat, null, cazar, null) as PasoPiloto.Cazar
        assertEquals("prt_fild08", c.mapa)
        val aceptar = LectorDeHistoria.historia(JSONObject(historiaJson.replace("\"acao\":\"ver-cena\"", "\"acao\":\"aceitar\"").replace("\"tipo\":\"cena\"", "\"tipo\":\"missao\"")))!!
        assertEquals("aceitar", (p.decidir(l, cat, null, aceptar, null) as PasoPiloto.AccionHistoria).acao)
        // Todos los pasos hechos sin el capítulo cerrado: el servidor todavía no abrió el siguiente; se espera en la cola (v1.214).
        val todoHecho = historiaJson.replace("\"atual\",", "\"feito\",").replace("\"a-seguir\"", "\"feito\"")
        val sinSiguiente = LectorDeHistoria.historia(JSONObject(todoHecho))!!
        assertTrue((p.decidir(l, cat, null, sinSiguiente, null) as PasoPiloto.Esperar).texto.contains("capítulo terminado"))
        val fin = LectorDeHistoria.historia(JSONObject(todoHecho.replace("[{\"numero\":1}]", "[{\"numero\":1,\"estado\":\"concluido\"}]")))!!
        assertEquals(PasoPiloto.Listo, p.decidir(l, cat, null, fin, null))
    }
}

class TableroTest {
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[{"mapa":"mjolnir_06","rotulo":"Mjolnir 06","nivelQueAbre":1,"nivelMedio":20,
        "monstros":[{"mobId":1004,"nome":"Hornet","drops":[]},{"mobId":1054,"nome":"Argiope","drops":[1042]}]},
        {"mapa":"prt_fild04","rotulo":"Campo 04","nivelQueAbre":1,"nivelMedio":10,"monstros":[{"mobId":1052,"nome":"Rocker","drops":[940]},{"mobId":1002,"nome":"Poring","drops":[909]}]}]}""")))

    @Test
    fun `las del tablero se pueden aceptar, se cazan en su mapa y se entregan`() {
        val v2 = EstadoMisionesV2()
        v2.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        v2.aplicar("""{"v":1,"tipo":"quadro","vagas":{},"missoes":[{"id":7,"titulo":"Hornet Hunting","estado":"oferecida","acao":{"acao":"aceitar"},"onde":{"mapa":"mjolnir_06","rotulo":"Mjolnir 06"},"exp":"300 EXP"}]}""")
        var m = LectorDeMisiones.leer(v2.comoLista())!!.misiones.single()
        assertEquals("quadro-7", m.id); assertTrue(m.sePuedeAceptar); assertTrue(v2.tiene("quadro-7"))
        v2.aplicar("""{"v":1,"tipo":"quadro","vagas":{},"missoes":[{"id":7,"titulo":"Hornet Hunting","estado":"em-curso","atual":3,"total":10,"mapa":"mjolnir_06"}]}""")
        val l = LectorDeMisiones.leer(v2.comoLista())!!
        m = l.misiones.single(); assertTrue(m.aceptada)
        val p = PilotoDeMisiones(); p.agregar("quadro-7")
        val c = p.decidir(l, cat, null) as PasoPiloto.Cazar
        assertEquals("mjolnir_06", c.mapa); assertEquals(listOf(1054), c.ignorar) // solo Hornet, por el título
        v2.aplicar("""{"v":1,"tipo":"quadro","vagas":{},"missoes":[{"id":7,"titulo":"Hornet Hunting","estado":"pronta","atual":10,"total":10}]}""")
        assertEquals(PasoPiloto.Entregar("quadro-7"), p.decidir(LectorDeMisiones.leer(v2.comoLista())!!, cat, null))
    }

    @Test
    fun `cazar un monstruo nombrado en el texto ataca solo a ese`() {
        val (a, i) = LectorDeMisiones.aQuienAtacar(Objetivo("p1", "Cazar 20 Rocker", 0, 20, "prt_fild04", null, null), cat)
        assertEquals(listOf("Rocker"), a.map { it.nombre }); assertEquals(listOf("Poring"), i.map { it.nombre })
    }

    @Test
    fun `entregar un objeto sin mapa busca dónde cae`() {
        val l = LectorDeMisiones.leer("""{"v":1,"missoes":[{"id":"x","titulo":"Patas","estado":"em-andamento","aceita":true,"executavel":true,
            "objetivos":[{"id":"coletar-940","descricao":"Juntar 10 Pata de Saltamontes","progresso":0,"alvo":10,"itemId":940}],"recompensas":[]}]}""")!!
        val p = PilotoDeMisiones(); p.agregar("x")
        val c = p.decidir(l, cat, null) as PasoPiloto.Cazar
        assertEquals("prt_fild04", c.mapa); assertEquals(940, c.itemId); assertEquals(listOf(1002), c.ignorar)
    }
}

class EdenYEspecialesTest {
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[{"mapa":"pay_fild04","rotulo":"Payon 04","nivelQueAbre":1,"nivelMedio":15,
        "monstros":[{"mobId":1031,"nome":"Poporing","drops":[]},{"mobId":1002,"nome":"Poring","drops":[]}]}]}""")))

    private fun v2(): EstadoMisionesV2 = EstadoMisionesV2().also { it.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""") }

    @Test
    fun `los cursos del Eden se aceptan, cazan su monstruo y piden elegir el arma`() {
        val e = v2()
        e.aplicar("""{"v":1,"tipo":"eden","nivel":20,"vagas":{"usadas":0,"max":1},"graus":[{"grau":1,"estado":"disponivel","cursos":[
            {"id":"eden-1-a","nome":"Armas do Eden I","estado":"disponivel","acao":{"acao":"aceitar"},
             "objetivos":[{"id":"o1","descricao":"Caçar 30 Poporing","mob":1031,"mapa":"pay_fild04","progresso":0,"alvo":30}],
             "armas":[{"item":13400,"nome":"Espada do Eden"},{"item":1306,"nome":"Lança do Eden"}],"premio":{"titulo":"Arma do Eden"}}]}]}""")
        var m = LectorDeMisiones.leer(e.comoLista())!!.misiones.single()
        assertEquals("eden", m.origen); assertTrue(m.sePuedeAceptar); assertTrue(e.tiene("eden-1-a")); assertEquals(2, m.armas.size)
        val p = PilotoDeMisiones(); p.agregar("eden-1-a")
        assertEquals(PasoPiloto.Aceptar("eden-1-a"), p.decidir(LectorDeMisiones.leer(e.comoLista())!!, cat, null))
        e.aplicar("""{"v":1,"tipo":"eden","graus":[{"grau":1,"cursos":[{"id":"eden-1-a","nome":"Armas do Eden I","estado":"em-andamento",
             "objetivos":[{"id":"o1","descricao":"Caçar 30 Poporing","mob":1031,"mapa":"pay_fild04","progresso":4,"alvo":30}],"armas":[{"item":13400,"nome":"Espada do Eden"},{"item":1306,"nome":"Lança do Eden"}]}]}]}""")
        e.aplicar("""{"v":1,"tipo":"eden-delta","curso":"eden-1-a","passos":[{"id":"o1","progresso":12}]}""")
        val l = LectorDeMisiones.leer(e.comoLista())!!
        assertEquals("12/30", l.misiones.single().objetivos[0].progreso())
        val c = p.decidir(l, cat, null) as PasoPiloto.Cazar
        assertEquals(listOf(1002), c.ignorar) // solo Poporing
        e.aplicar("""{"v":1,"tipo":"eden","graus":[{"grau":1,"cursos":[{"id":"eden-1-a","nome":"Armas do Eden I","estado":"pronta","acao":{"acao":"receber"},
             "objetivos":[],"armas":[{"item":13400,"nome":"Espada do Eden"},{"item":1306,"nome":"Lança do Eden"}]}]}]}""")
        assertTrue(p.decidir(LectorDeMisiones.leer(e.comoLista())!!, cat, null) is PasoPiloto.ElegirArma)
    }

    @Test
    fun `la Jornada y las misiones de arma entran como misiones`() {
        val e = v2()
        e.aplicar("""{"v":1,"tipo":"especiais","completo":true,"jornada":{"cartoes":[{"id":"jornada-poring","origem":"jornada","titulo":"Jornada: Poring","estado":"em-andamento",
            "objetivos":[{"id":"matar-1002","descricao":"Caçar 50 Poring","progresso":5,"alvo":50,"mapa":"pay_fild04"}]}],"concluidas":0,"total":100},
            "armas":[{"id":"arma-espada","origem":"arma","titulo":"Espada Lendária","estado":"disponivel","objetivos":[]}],"taekwon":null}""")
        val l = LectorDeMisiones.leer(e.comoLista())!!.misiones.associateBy { it.id }
        assertEquals("jornada", l.getValue("jornada-poring").origen); assertEquals("En curso", l.getValue("jornada-poring").grupo)
        assertEquals("arma", l.getValue("arma-espada").origen)
        e.aplicar("""{"v":1,"tipo":"especiais-delta","jornada":[{"id":"jornada-poring","atual":9}]}""")
        assertEquals("9/50", LectorDeMisiones.leer(e.comoLista())!!.misiones.first { it.id == "jornada-poring" }.objetivos[0].progreso())
    }
}
