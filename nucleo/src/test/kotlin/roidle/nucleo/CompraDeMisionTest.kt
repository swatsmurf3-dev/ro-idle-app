package roidle.nucleo

import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.213: lo que una misión pide entregar y vende un NPC se compra solo (antes: «hazlo dentro del juego», o se cazaba para siempre un
 * objeto que cae al 0,4 % y la tienda vende por 1.000 z).
 */
class CompraDeMisionTest {
    private val probAntes = PilotoDeMisiones.probabilidadDeDrop

    @After fun devolver() { PilotoDeMisiones.probabilidadDeDrop = probAntes }

    // Campo 08: Poring suelta Jellopy (909) y Hierba Verde (511). Cristal Azul (991) cae en Izlude 01 (abre en 10) y Geffen 09 (abre en 40).
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"prt_fild08","rotulo":"Campo 08","nivelQueAbre":1,"nivelMedio":3,"monstros":[{"mobId":1002,"nome":"Poring","drops":[909,511]},{"mobId":1063,"nome":"Lunático","drops":[705]}]},
        {"mapa":"iz_dun01","rotulo":"Izlude 01","nivelQueAbre":10,"nivelMedio":25,"monstros":[{"mobId":1066,"nome":"Vadon","drops":[991]},{"mobId":1067,"nome":"Cornutus","drops":[]}]},
        {"mapa":"gef_fild09","rotulo":"Geffen 09","nivelQueAbre":40,"nivelMedio":45,"monstros":[{"mobId":1099,"nome":"Argiope","drops":[991]}]}]}""")))

    private val materiales = Tienda("shop-19", "Maestro de Materiales (plaza de Prontera)", "Mestre de Materiais", "prontera", 168, 209,
        mapOf(991 to 1000, 717 to 600, 715 to 600))
    private val mascotas = Tienda("shop-20", "Tratador de Mascotas (plaza de Prontera)", "Tratador de Pets", "prontera", 169, 205, mapOf(511 to 10))

    /** Una misión aceptada con [objetivos] (JSON de cada uno). */
    private fun mision(vararg objetivos: String, id: String = "gemas") = LectorDeMisiones.leer("""{"v":1,"missoes":[
        {"id":"$id","titulo":"Encargo","estado":"em-andamento","executavel":true,"aceita":true,"pronta":false,"repetivel":false,
         "objetivos":[${objetivos.joinToString(",")}],"recompensas":[]}],"execucao":{"maximo":3,"aceitas":["$id"]}}""")!!

    private fun piloto(zeny: Long? = 50_000, mochila: Map<Int, Int> = emptyMap(), id: String = "gemas") = PilotoDeMisiones().also { p ->
        p.agregar(id); p.tiendas = listOf(materiales, mascotas); p.zenyLibre = zeny; p.enMochila = { mochila[it] ?: 0 }; p.nivelPersonaje = 30
    }

    private val gemaAzul = """{"id":"coletar-717","descricao":"Entregar 2 Gema Azul","progresso":0,"alvo":2,"itemId":717}"""
    private val cristal = """{"id":"coletar-991","descricao":"Entregar 3 Cristal Azul","progresso":0,"alvo":3,"itemId":991,"mapa":"iz_dun01"}"""

    @Test
    fun `lo que no cae en ningún mapa y vende una tienda se compra en vez del aviso de NPC`() {
        val c = piloto().decidir(mision(gemaAzul), cat, "prt_fild08") as PasoPiloto.Comprar
        assertEquals("gemas", c.mision); assertEquals(materiales, c.tienda)
        assertEquals(listOf(717 to 2), c.compras.map { it.itemId to it.cantidad }); assertEquals(600, c.compras[0].precio)
        assertEquals(2, c.compras[0].hasta); assertEquals(1200L, c.gasto)
        // Sin tiendas (como antes de la v1.213), la misma misión salía como «hazlo dentro del juego».
        val sin = PilotoDeMisiones().also { it.agregar("gemas") }
        assertTrue(sin.decidir(mision(gemaAzul), cat, "prt_fild08") is PasoPiloto.Npc)
    }

    @Test
    fun `un objeto raro se compra en vez de cazarlo para siempre y uno que cae seguido se caza`() {
        // 3 Cristales Azules al 0,4 %: 750 abates. La tienda los vende a 1.000 z.
        PilotoDeMisiones.probabilidadDeDrop = { mob, item -> if (mob == 1066 && item == 991) 0.004 else 0.5 }
        val c = piloto().decidir(mision(cristal), cat, "prt_fild08") as PasoPiloto.Comprar
        assertEquals(listOf(991 to 3), c.compras.map { it.itemId to it.cantidad })
        // Al 50 %, 6 abates: se caza en su mapa.
        PilotoDeMisiones.probabilidadDeDrop = { _, _ -> 0.5 }
        assertEquals("iz_dun01", (piloto().decidir(mision(cristal), cat, "prt_fild08") as PasoPiloto.Cazar).mapa)
        // Sin saber la probabilidad, con el mapa que trae la misión se caza (como antes).
        PilotoDeMisiones.probabilidadDeDrop = null
        assertEquals("iz_dun01", (piloto().decidir(mision(cristal), cat, "prt_fild08") as PasoPiloto.Cazar).mapa)
        // 10 Hierbas Verdes al 20 %: 50 abates; la tienda las vende a 10 z.
        PilotoDeMisiones.probabilidadDeDrop = { _, _ -> 0.2 }
        val hierba = """{"id":"coletar-511","descricao":"Entregar 10 Hierba Verde","progresso":0,"alvo":10,"itemId":511,"mapa":"prt_fild08"}"""
        val h = piloto().decidir(mision(hierba), cat, "prt_fild08") as PasoPiloto.Comprar
        assertEquals(mascotas, h.tienda); assertEquals(100L, h.gasto)
    }

    @Test
    fun `lo de la misma tienda va en un viaje y hasta donde alcanza el zeny`() {
        PilotoDeMisiones.probabilidadDeDrop = { _, _ -> 0.004 }
        val l = mision(cristal, gemaAzul)
        val todo = piloto(zeny = 4_300).decidir(l, cat, "prt_fild08") as PasoPiloto.Comprar
        assertEquals(listOf(991 to 3, 717 to 2), todo.compras.map { it.itemId to it.cantidad })
        // Con 3.500 z: los 3 cristales (3.000) y ninguna gema (600 c/u ya no entra).
        val parte = piloto(zeny = 3_500).decidir(l, cat, "prt_fild08") as PasoPiloto.Comprar
        assertEquals(listOf(991 to 3), parte.compras.map { it.itemId to it.cantidad })
        // Con 2.100 z: 2 cristales (la gema no entra con lo que queda).
        val dos = piloto(zeny = 2_100).decidir(l, cat, "prt_fild08") as PasoPiloto.Comprar
        assertEquals(listOf(991 to 2), dos.compras.map { it.itemId to it.cantidad })
    }

    @Test
    fun `sin zeny para lo que no se caza espera juntando, y lo que se caza se caza`() {
        val e = piloto(zeny = 100).decidir(mision(gemaAzul), cat, "prt_fild08") as PasoPiloto.Esperar
        assertTrue("junto zeny" in e.texto && "Maestro de Materiales" in e.texto, e.texto)
        val sinDato = piloto(zeny = null).decidir(mision(gemaAzul), cat, "prt_fild08") as PasoPiloto.Esperar
        assertTrue("no sé cuánto zeny" in sinDato.texto, sinDato.texto)
        // El cristal sí cae (aunque al 0,4 %): sin zeny para comprarlo, se caza en su mapa como antes.
        PilotoDeMisiones.probabilidadDeDrop = { _, _ -> 0.004 }
        assertEquals("iz_dun01", (piloto(zeny = 500).decidir(mision(cristal), cat, "prt_fild08") as PasoPiloto.Cazar).mapa)
    }

    @Test
    fun `lo que ya está en la mochila cuenta y no se compra ni se sale a cazar`() {
        // Recién comprado: la mochila tiene las 2 gemas y la lista del servidor todavía dice 0/2.
        val p = piloto(mochila = mapOf(717 to 2))
        val e = p.decidir(mision(gemaAzul), cat, "prt_fild08") as PasoPiloto.Esperar
        assertTrue("objetivos cumplidos" in e.texto, e.texto)
        // Con 1 en la mochila, compra la que falta (hasta tener 2).
        val c = piloto(mochila = mapOf(717 to 1)).decidir(mision(gemaAzul), cat, "prt_fild08") as PasoPiloto.Comprar
        assertEquals(1, c.compras[0].cantidad); assertEquals(2, c.compras[0].hasta)
        // Con el Jellopy ya juntado en la mochila (8/8), el piloto pasa al objetivo siguiente aunque el servidor diga 3/8.
        val jellopy = """{"id":"coletar-909","descricao":"Juntar 8 Jellopy","progresso":3,"alvo":8,"itemId":909,"mapa":"prt_fild08"}"""
        val lunatico = """{"id":"matar-1063","descricao":"Cazar 5 Lunático","progresso":0,"alvo":5,"mapa":"prt_fild08"}"""
        val sig = piloto(mochila = mapOf(909 to 8)).decidir(mision(jellopy, lunatico), cat, "prt_fild08") as PasoPiloto.Cazar
        assertEquals("matar-1063", sig.objetivo.id)
    }

    @Test
    fun `una compra que no suma se reintenta una vez y después se deja un rato`() {
        val p = piloto()
        val l = mision(gemaAzul)
        var t = 1_000_000L
        val c1 = p.decidir(l, cat, "prt_fild08", ahora = t) as PasoPiloto.Comprar
        p.compraPedida(c1, t)
        // En curso: sigue siendo la misma compra.
        assertTrue(p.decidir(l, cat, "prt_fild08", ahora = t + 60_000) is PasoPiloto.Comprar)
        // Pasó el tiempo y la mochila no sumó: primer fallo; se intenta otra vez.
        t += PilotoDeMisiones.COMPRA_ESPERA_MS + 1
        val c2 = p.decidir(l, cat, "prt_fild08", ahora = t) as PasoPiloto.Comprar
        p.compraPedida(c2, t)
        // Segundo fallo: se deja (no hay dónde cazarla: espera, sin el aviso de NPC).
        t += PilotoDeMisiones.COMPRA_ESPERA_MS + 1
        val e = p.decidir(l, cat, "prt_fild08", ahora = t) as PasoPiloto.Esperar
        assertTrue("no pude comprar" in e.texto, e.texto)
        // Pasado el rato, lo vuelve a intentar.
        t += PilotoDeMisiones.COMPRAS_FALLIDAS_MS + 1
        assertTrue(p.decidir(l, cat, "prt_fild08", ahora = t) is PasoPiloto.Comprar)
    }

    @Test
    fun `una compra que sí sumó no cuenta como fallida`() {
        val mochila = HashMap<Int, Int>()
        val p = piloto().also { it.enMochila = { id -> mochila[id] ?: 0 } }
        val dos = mision("""{"id":"coletar-717","descricao":"Entregar 4 Gema Azul","progresso":0,"alvo":4,"itemId":717}""")
        var t = 1_000_000L
        val c = p.decidir(dos, cat, null, ahora = t) as PasoPiloto.Comprar
        p.compraPedida(c, t)
        // El NPC solo tenía para 2 (o el peso): la mochila sumó 2 y faltan otras 2; no es un fallo.
        mochila[717] = 2
        t += PilotoDeMisiones.COMPRA_ESPERA_MS + 1
        val otra = p.decidir(dos, cat, null, ahora = t) as PasoPiloto.Comprar
        assertEquals(2, otra.compras[0].cantidad)
        p.compraPedida(otra, t)
        t += PilotoDeMisiones.COMPRA_ESPERA_MS + 1
        // Un fallo (el segundo viaje no sumó) todavía deja intentar.
        assertTrue(p.decidir(dos, cat, null, ahora = t) is PasoPiloto.Comprar)
    }

    @Test
    fun `si la misma salida se repite sin sumar, cuenta como fallida aunque no haya pasado el tiempo`() {
        val p = piloto()
        val l = mision(gemaAzul)
        val t = 1_000_000L
        val c = p.decidir(l, cat, null, ahora = t) as PasoPiloto.Comprar
        p.compraPedida(c, t)
        p.compraPedida(c, t + 1_000) // salió otra vez y la mochila sigue igual: fallo 1
        p.compraPedida(c, t + 2_000) // fallo 2
        assertTrue(p.decidir(l, cat, null, ahora = t + 2_000 + PilotoDeMisiones.COMPRA_ESPERA_MS + 1) is PasoPiloto.Esperar)
    }

    @Test
    fun `el objetivo con el mapa de la ciudad de la tienda se compra, no se caza en la ciudad`() {
        val enCiudad = """{"id":"coletar-511","descricao":"Compre 5 Erva Verde","progresso":0,"alvo":5,"itemId":511,"mapa":"prontera"}"""
        val c = piloto().decidir(mision(enCiudad), cat, "prt_fild08") as PasoPiloto.Comprar
        assertEquals(mascotas, c.tienda); assertEquals(5, c.compras.single().cantidad)
        // Sin zeny: se junta donde cae (Campo 08), nunca «a cazar» a Prontera.
        PilotoDeMisiones.probabilidadDeDrop = { _, _ -> 0.2 }
        val caza = piloto(zeny = 0).decidir(mision(enCiudad), cat, "prt_fild08") as PasoPiloto.Cazar
        assertEquals("prt_fild08", caza.mapa)
    }

    @Test
    fun `lo que nadie vende ni cae, o cae en mapas que todavía no abren, lo dice claro`() {
        val nada = """{"id":"coletar-7777","descricao":"Entregar 1 Pluma Rara","progresso":0,"alvo":1,"itemId":7777}"""
        val n = piloto().decidir(mision(nada), cat, null) as PasoPiloto.Npc
        assertTrue("no lo vende ninguna tienda" in n.texto, n.texto)
        // El cristal, sin tienda y con nivel 5: solo cae en mapas que abren desde el 10.
        val p = PilotoDeMisiones().also { it.agregar("gemas"); it.nivelPersonaje = 5 }
        val sinMapa = """{"id":"coletar-991","descricao":"Entregar 3 Cristal Azul","progresso":0,"alvo":3,"itemId":991}"""
        val e = p.decidir(mision(sinMapa), cat, null) as PasoPiloto.Esperar
        assertTrue("desde el nivel 10" in e.texto, e.texto)
        // Un objetivo que no es de cazar ni de comprar sigue siendo de dentro del juego.
        val hablar = """{"id":"falar-npc","descricao":"Fale com o Guarda","progresso":0,"alvo":1}"""
        assertTrue("ni comprar" in (piloto().decidir(mision(hablar), cat, null) as PasoPiloto.Npc).texto)
    }

    @Test
    fun `las del tablero de entregar objetos también se compran`() {
        val v2 = EstadoMisionesV2()
        v2.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        v2.aplicar("""{"v":1,"tipo":"quadro","vagas":{},"missoes":[{"id":9,"titulo":"Encomenda de Gemas","estado":"em-curso",
            "itens":[{"id":717,"nome":"Gema Azul","quantidade":2,"tem":0},{"id":715,"nome":"Gema Amarela","quantidade":1,"tem":1}]}]}""")
        val l = LectorDeMisiones.leer(v2.comoLista())!!
        val c = piloto(id = "quadro-9").decidir(l, cat, null) as PasoPiloto.Comprar
        assertEquals(listOf(717 to 2), c.compras.map { it.itemId to it.cantidad }) // la amarilla ya está
    }

    @Test
    fun `un paso de achar item de la historia no se compra, uno de entregar sí`() {
        PilotoDeMisiones.probabilidadDeDrop = { _, _ -> 0.004 }
        fun historia(tipo: String) = LectorDeHistoria.historia(JSONObject("""{"atual":{"numero":3,"passos":[
            {"numero":4,"id":"cronica-3-4","tipo":"$tipo","titulo":"Cristais","estado":"atual","atual":0,"total":3,"mapa":"iz_dun01"}]}}"""))
        val l = mision(cristal, id = "cronica-3-4")
        val p = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA); it.tiendas = listOf(materiales); it.zenyLibre = 50_000; it.enMochila = { 5 } }
        // «obter» cuenta lo que cae después de aceptar: ni se compra ni cuenta lo que ya había en la mochila.
        val caza = p.decidir(l, cat, null, historia("obter"), null) as PasoPiloto.Cazar
        assertEquals("iz_dun01", caza.mapa)
        // «missao» (entregar) cuenta la mochila: con 5 ya están los 3; sin ellos, se compran.
        assertTrue(p.decidir(l, cat, null, historia("missao"), null) is PasoPiloto.Esperar)
        p.enMochila = { 0 }
        assertTrue(p.decidir(l, cat, null, historia("missao"), null) is PasoPiloto.Comprar)
    }

    @Test
    fun `de varias tiendas que lo venden, la de la plaza de Prontera`() {
        val iglesia = Tienda("shop-3", "Monja de la Iglesia", "Monja", "prt_church", 108, 124, mapOf(2608 to 15000))
        val armero = Tienda("shop-1", "Armaria de Prontera", "Armaria", "prt_in", 172, 132, mapOf(2608 to 14000))
        val plaza = Tienda("shop-17", "Maestro de las Armaduras (plaza)", "Mestre", "prontera", 162, 215, mapOf(2608 to 15000))
        assertEquals(plaza, PilotoDeMisiones.tiendaPara(listOf(iglesia, armero, plaza), 2608)!!.first)
        assertEquals(armero, PilotoDeMisiones.tiendaPara(listOf(iglesia, armero), 2608)!!.first) // las de adentro: la más barata
        assertEquals(null, PilotoDeMisiones.tiendaPara(listOf(iglesia), 909))
    }

    @Test
    fun `un acompañante del grupo no compra desde el piloto de la principal`() {
        val l = LectorDeMisiones.leer("""{"v":1,"missoes":[{"id":"grupo:0:prova","titulo":"Prova","tipo":"prueba-grupo","estado":"em-andamento","executavel":true,
            "aceita":true,"pronta":false,"objetivos":[$gemaAzul],"recompensas":[]}],"execucao":{"maximo":3,"aceitas":[]}}""")!!
        assertEquals("prueba-grupo", l.misiones.single().tipo)
        // La compra la hace el acompañante con su propio piloto (su prueba de clase); el de la principal no sale a comprar por él.
        val p = piloto(id = "grupo:0:prova")
        assertFalse(p.decidir(l, cat, null) is PasoPiloto.Comprar)
    }

    @Test
    fun `las tiendas de la app salen de la wiki oficial (v1_213)`() {
        val d = DatosDelJuego.delRecurso()
        // Garleta, Scell y Zargonio se venden en la plaza de Prontera (antes la app no lo sabía y los mandaba a cazar).
        for (item in listOf(910, 911, 912)) assertNotNull(PilotoDeMisiones.tiendaPara(d.tiendas, item), "objeto $item")
        assertEquals("prontera", PilotoDeMisiones.tiendaPara(d.tiendas, 991)!!.first.mapa)
        assertEquals(1000, PilotoDeMisiones.tiendaPara(d.tiendas, 991)!!.second)
        assertTrue(d.tiendas.any { it.mapa == "comodo" && 579 in it.items }) // Ingredientes, en Comodo
        assertEquals(d.tiendas.size, d.tiendas.map { it.id }.toSet().size)
    }
}

/** v1.213: la recusa de un paso de la Historia en palabras, y el mapa que todavía no abre. */
class HistoriaRecusaTest {
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[{"mapa":"gef_fild09","rotulo":"Geffen 09","nivelQueAbre":45,"nivelMedio":45,
        "monstros":[{"mobId":1099,"nome":"Argiope","drops":[]}]}]}""")))
    private val vacia = LectorDeMisiones.leer("""{"v":1,"missoes":[]}""")!!

    @Test
    fun `la recusa del servidor se lee como texto y no como JSON`() {
        val h = LectorDeHistoria.historia(JSONObject("""{"atual":{"numero":2,"passos":[
            {"numero":1,"id":"p1","tipo":"missao","titulo":"O Mensageiro","estado":"atual","acao":"aceitar","recusa":{"motivo":"nivel","nivel":40}}]}}"""))!!
        assertEquals("abre en el nivel 40", h.actual!!.recusa)
        val p = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA) }
        val e = p.decidir(vacia, cat, null, h, null) as PasoPiloto.Esperar
        assertEquals("Historia: «O Mensageiro»: abre en el nivel 40.", e.texto)
        assertEquals("primero termina el paso anterior (anterior)", LectorDeHistoria.recusa(JSONObject("""{"motivo":"anterior"}""")))
        assertEquals("texto del servidor", LectorDeHistoria.recusa("texto del servidor"))
        assertEquals(null, LectorDeHistoria.recusa(JSONObject.NULL))
    }

    @Test
    fun `un paso cuyo mapa todavía no abre espera en vez de intentar el viaje`() {
        val h = LectorDeHistoria.historia(JSONObject("""{"atual":{"numero":5,"passos":[
            {"numero":2,"id":"p2","tipo":"cacar","titulo":"Argiopes","estado":"atual","atual":0,"total":20,"mapa":"gef_fild09","mapaRotulo":"Campo de Geffen 09",
             "recusaDaViagem":{"motivo":"nivel-do-mapa","nivel":45}}]}}"""))!!
        assertEquals("Campo de Geffen 09 abre en el nivel 45", h.actual!!.recusaViaje)
        val p = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA) }
        val e = p.decidir(vacia, cat, null, h, null) as PasoPiloto.Esperar
        assertTrue("abre en el nivel 45" in e.texto, e.texto)
        // Sin la recusa del viaje, se caza en su mapa como siempre.
        val sin = LectorDeHistoria.historia(JSONObject("""{"atual":{"numero":5,"passos":[
            {"numero":2,"id":"p2","tipo":"cacar","titulo":"Argiopes","estado":"atual","atual":0,"total":20,"mapa":"gef_fild09"}]}}"""))!!
        assertEquals("gef_fild09", (p.decidir(vacia, cat, null, sin, null) as PasoPiloto.Cazar).mapa)
        assertEquals("Juno abre en el nivel 60", LectorDeHistoria.recusaDelViaje(JSONObject("""{"texto":"Juno abre en el nivel 60"}"""), null))
    }
}
