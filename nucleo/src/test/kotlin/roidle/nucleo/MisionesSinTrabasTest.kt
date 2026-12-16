package roidle.nucleo

import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.215: lo que todavía paraba una misión y esperaba al jugador ahora lo hace el piloto. Elige solo en las escenas de la Historia
 * (Angel: «La 1»), pasa las misiones a «Aventura completa» si el estilo «Só itens» para la Historia o el Prólogo, y saca del armazém
 * lo que una misión pide entregar y ya está guardado. Las pruebas de clase que da el Mestre quedan para el cambio de clase de la app.
 */
class EscenasYEstiloTest {
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"pay_fild04","rotulo":"Payon 04","nivelQueAbre":1,"nivelMedio":20,"monstros":[{"mobId":1002,"nome":"Poring","drops":[909]}]}]}""")))

    private val vacia = ListaDeMisiones(emptyList(), null, 0)
    private val capitulos = """"capitulos":[{"numero":1,"estado":"em-andamento"}]"""

    private fun conEscena(): Pair<EstadoMisionesV2, Historia> {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        e.aplicar("""{"v":1,"tipo":"historia",$capitulos,"atual":{"capitulo":1,"titulo":"O Chamado","passos":[
            {"numero":7,"id":"c1-p7","tipo":"cena","titulo":"Uma escolha","estado":"atual","acao":"ver-cena","cena":{"id":"c1-escolha","vista":false}}]},"vaga":{}}""")
        e.aplicar("""{"v":1,"tipo":"cena","id":"c1-escolha","npc":{"nome":"Guia"},"falas":[{"texto":"E agora?"}],
            "escolha":{"pergunta":"Quem você ajuda?","opcoes":[{"id":"guarda","rotulo":"A guarda de Payon"},{"id":"vila","rotulo":"Os aldeões"}]}}""")
        return e to e.historia()!!
    }

    @Test
    fun `la escena que pregunta se contesta sola con la primera opcion`() {
        val (e, h) = conEscena()
        val p = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA) }
        val r = p.decidir(vacia, cat, null, h, e.escena(), ahora = 1_000_000L)
        assertEquals(PasoPiloto.Escoger("c1-escolha", "guarda", "A guarda de Payon", "Quem você ajuda?"), r)
        // Ya no es una espera: la Historia no pasa al final de la cola ni deja de frenar al bot a los 2 min.
        val tarde = p.decidir(vacia, cat, null, h, e.escena(), ahora = 1_000_000L + 5 * 60_000L)
        assertTrue(tarde is PasoPiloto.Escoger, "$tarde"); assertFalse(p.soloEspera)
    }

    @Test
    fun `una opcion que el servidor no toma se deja de mandar tras tres intentos`() {
        val (e, h) = conEscena()
        val p = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA) }
        val t = 1_000_000L
        repeat(PilotoDeMisiones.ESCOGER_MAX) { p.escogida("c1-escolha", t + it * 20_000L) }
        val r = p.decidir(vacia, cat, null, h, e.escena(), ahora = t + 70_000L)
        assertTrue(r is PasoPiloto.Esperar && "A guarda de Payon" in r.texto && "Misiones" in r.texto, "$r")
        // Sin la escena cargada tampoco se vuelve a pedir (el servicio la daba por vista sin opción tras dos pedidos).
        assertTrue(p.decidir(vacia, cat, null, h, null, ahora = t + 70_000L) is PasoPiloto.Esperar)
        // Pasado el rato, se vuelve a intentar.
        assertTrue(p.decidir(vacia, cat, null, h, e.escena(), ahora = t + 70_000L + PilotoDeMisiones.ESCOGER_VENTANA) is PasoPiloto.Escoger)
    }

    @Test
    fun `la Historia parada por el estilo pasa a Aventura completa, espera al servidor y no insiste para siempre`() {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        e.aplicar("""{"v":1,"tipo":"historia",$capitulos,"pausada":true,"atual":{"capitulo":1,"passos":[
            {"numero":2,"id":"c1-p2","tipo":"cacar","titulo":"Limpe o campo","estado":"atual","mapa":"pay_fild04","atual":0,"total":10}]},"vaga":{}}""")
        val h = e.historia()!!
        assertTrue(h.pausada)
        val p = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA) }
        var t = 1_000_000L
        assertEquals(PasoPiloto.EstiloAventura, p.decidir(vacia, cat, null, h, ahora = t))
        p.estiloPedido(t)
        // Recién pedido: espera a que el servidor lo aplique.
        val espera = p.decidir(vacia, cat, null, h, ahora = t + 30_000L)
        assertTrue(espera is PasoPiloto.Esperar && "Aventura completa" in espera.texto, "$espera")
        // Sigue parada pasado el rato: lo vuelve a pedir; a la tercera sin efecto, deja de insistir y lo dice.
        t += PilotoDeMisiones.ESTILO_ESPERA
        assertEquals(PasoPiloto.EstiloAventura, p.decidir(vacia, cat, null, h, ahora = t)); p.estiloPedido(t)
        t += PilotoDeMisiones.ESTILO_ESPERA
        assertEquals(PasoPiloto.EstiloAventura, p.decidir(vacia, cat, null, h, ahora = t)); p.estiloPedido(t)
        t += PilotoDeMisiones.ESTILO_ESPERA
        val basta = p.decidir(vacia, cat, null, h, ahora = t)
        assertTrue(basta is PasoPiloto.Esperar && "cámbialo" in basta.texto, "$basta")
        // Ya en «Aventura completa», el paso de cazar va a su mapa.
        e.aplicar("""{"v":1,"tipo":"historia",$capitulos,"pausada":false,"atual":{"capitulo":1,"passos":[
            {"numero":2,"id":"c1-p2","tipo":"cacar","titulo":"Limpe o campo","estado":"atual","mapa":"pay_fild04","atual":0,"total":10}]},"vaga":{}}""")
        assertEquals("pay_fild04", (p.decidir(vacia, cat, null, e.historia(), ahora = t) as PasoPiloto.Cazar).mapa)
    }

    @Test
    fun `un paso de la Historia con la recusa pausada tambien cambia el estilo`() {
        val h = LectorDeHistoria.historia(JSONObject("""{"v":1,"tipo":"historia",$capitulos,"atual":{"capitulo":1,"passos":[
            {"numero":3,"id":"c1-p3","tipo":"missao","titulo":"Entregue o pacote","estado":"atual","acao":"aceitar","recusa":{"motivo":"pausada"}}]},"vaga":{}}"""))
        val p = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA) }
        assertEquals(PasoPiloto.EstiloAventura, p.decidir(vacia, cat, null, h, ahora = 1_000_000L))
    }

    private fun prologo(recusa: String? = null) = LectorDeMisiones.leer("""{"v":1,"missoes":[
        {"id":"geleia-para-a-academia","titulo":"Geleia para a Academia","estado":"disponivel","aceita":false,"pronta":false,
         "acaoPrincipal":${if (recusa == null) "{\"acao\":\"aceitar\"}" else "null"},${recusa?.let { "\"recusa\":\"$it\"," } ?: ""}
         "objetivos":[{"id":"coletar-909","descricao":"Entregar 10 Jellopy","progresso":0,"alvo":10,"itemId":909}],"recompensas":[]}],
        "execucao":{"maximo":3,"aceitas":[]}}""")!!

    @Test
    fun `el Prologo rechazado por el estilo pasa a Aventura completa y despues se acepta enseguida`() {
        val p = PilotoDeMisiones().also { it.agregar("geleia-para-a-academia") }
        val t = 1_000_000L
        // El servidor rechaza aceptarla dos veces por el estilo: antes esperaba 10 min con «el servidor no deja aceptar».
        repeat(2) { p.rechazada("geleia-para-a-academia", Textos.rechazo("pausada"), t + it) }
        assertEquals(PasoPiloto.EstiloAventura, p.decidir(prologo(), cat, null, ahora = t + 10))
        p.estiloPedido(t + 10)
        // El rechazo por el estilo se olvida: se acepta ya, sin esperar los 10 min.
        assertEquals(PasoPiloto.Aceptar("geleia-para-a-academia"), p.decidir(prologo(), cat, null, ahora = t + 20))
        // La tarjeta misma con la recusa del estilo (en texto, como la manda el servidor) también.
        val q = PilotoDeMisiones().also { it.agregar("geleia-para-a-academia") }
        assertEquals(PasoPiloto.EstiloAventura, q.decidir(prologo("A História está parada no estilo Só itens. Volte à Aventura completa para continuar."), cat, null, ahora = t))
        // Otro rechazo (sin vaga) no toca el estilo.
        val r = PilotoDeMisiones().also { it.agregar("geleia-para-a-academia") }
        assertTrue(r.decidir(prologo("vaga"), cat, null, ahora = t) is PasoPiloto.Esperar)
    }
}

class PruebasDeClaseYNpcTest {
    @Test
    fun `una prueba de clase que da el Mestre no se manda a hablar con un NPC`() {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        e.aplicar("""{"v":1,"tipo":"marco","troca":null,"provas":[{"id":"prova-espadachim","titulo":"Prova do Espadachim","tipo":"vocacao",
            "estado":"disponivel","acao":null,"objetivos":[],"levaAoMestre":true}]}""")
        val l = LectorDeMisiones.leer(e.comoLista())!!
        val m = l.misiones.first { it.id == "prova-espadachim" }
        assertFalse(m.ejecutable); assertEquals("marco", m.tipo)
        val r = PilotoDeMisiones().also { it.agregar("prova-espadachim") }.decidir(l, null, null, ahora = 1_000_000L)
        assertTrue(r is PasoPiloto.Esperar && "Maestro de la clase" in r.texto, "$r")
    }

    @Test
    fun `la tarjeta de la troca de clase tambien queda para el cambio de clase de la app`() {
        val l = LectorDeMisiones.leer("""{"v":1,"missoes":[{"id":"troca-de-classe","titulo":"Troca de Classe","estado":"disponivel","executavel":false,
            "aceita":false,"pronta":false,"objetivos":[],"recompensas":[]}]}""")!!
        val r = PilotoDeMisiones().also { it.agregar("troca-de-classe") }.decidir(l, null, null, ahora = 1_000_000L)
        assertTrue(r is PasoPiloto.Esperar && "Maestro de la clase" in r.texto, "$r")
    }

    @Test
    fun `una mision que se empieza con un NPC lo nombra y dice que despues la sigue sola`() {
        val l = LectorDeMisiones.leer("""{"v":1,"missoes":[{"id":"o-codice","titulo":"O Códice da Ressonância","estado":"disponivel","executavel":false,
            "aceita":false,"pronta":false,"npc":"Arquivista Selene","objetivos":[],"recompensas":[]}]}""")!!
        val r = PilotoDeMisiones().also { it.agregar("o-codice") }.decidir(l, null, null, ahora = 1_000_000L)
        assertTrue(r is PasoPiloto.Npc && "«Arquivista Selene»" in r.texto && "sigue solo" in r.texto, "$r")
    }
}

class RetiroDelArmazemTest {
    private val probAntes = PilotoDeMisiones.probabilidadDeDrop
    // Sin la probabilidad del botín: lo que cae en el mapa de la misión se caza (como en el juego sin el motor cargado).
    @Before fun sinProbabilidad() { PilotoDeMisiones.probabilidadDeDrop = null }
    @After fun devolver() { PilotoDeMisiones.probabilidadDeDrop = probAntes }

    // Campo 08: Poring suelta Jellopy (909). La Gema Azul (717) no cae en ningún mapa; la vende el Maestro de Materiales. La Pluma (916)
    // no cae ni se vende.
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"prt_fild08","rotulo":"Campo 08","nivelQueAbre":1,"nivelMedio":3,"monstros":[{"mobId":1002,"nome":"Poring","drops":[909]}]}]}""")))
    private val materiales = Tienda("shop-19", "Maestro de Materiales (plaza de Prontera)", "Mestre de Materiais", "prontera", 168, 209, mapOf(717 to 600))

    private fun mision(vararg objetivos: String) = LectorDeMisiones.leer("""{"v":1,"missoes":[
        {"id":"encargo","titulo":"Encargo","estado":"em-andamento","executavel":true,"aceita":true,"pronta":false,"repetivel":false,
         "objetivos":[${objetivos.joinToString(",")}],"recompensas":[]}],"execucao":{"maximo":3,"aceitas":["encargo"]}}""")!!

    private val gema = """{"id":"coletar-717","descricao":"Entregar 2 Gema Azul","progresso":0,"alvo":2,"itemId":717}"""
    private val pluma = """{"id":"coletar-916","descricao":"Entregar 5 Plumas","progresso":0,"alvo":5,"itemId":916}"""
    private val jellopy = """{"id":"coletar-909","descricao":"Entregar 3 Jellopy","progresso":0,"alvo":3,"itemId":909,"mapa":"prt_fild08"}"""

    private fun piloto(armazem: Map<Int, Int>?, mochila: MutableMap<Int, Int> = mutableMapOf()) = PilotoDeMisiones().also { p ->
        p.agregar("encargo"); p.tiendas = listOf(materiales); p.zenyLibre = 50_000; p.nivelPersonaje = 30
        p.enMochila = { mochila[it] ?: 0 }; p.enArmazem = armazem?.let { a -> { id: Int -> a[id] ?: 0 } }
    }

    @Test
    fun `lo que no cae ni se vende y esta en el armazem se saca de ahi en vez del aviso de NPC`() {
        val r = piloto(mapOf(916 to 3)).decidir(mision(pluma), cat, "prt_fild08", ahora = 1_000_000L)
        // Hay 3 de los 5: se sacan los 3 (los otros 2 los dirá el piloto después).
        assertEquals(PasoPiloto.Retirar("encargo", listOf(RetiroDeMision(916, 3, 0, (mision(pluma).misiones[0].objetivos[0])))), r)
        // Sin saber qué hay en el armazém (o sin nada), como antes: hay que conseguirlo dentro del juego.
        val sin = piloto(null).decidir(mision(pluma), cat, "prt_fild08", ahora = 1_000_000L)
        assertTrue(sin is PasoPiloto.Npc && "almacén" in sin.texto, "$sin")
    }

    @Test
    fun `lo guardado va antes que comprarlo y lo que se caza facil se caza`() {
        val r = piloto(mapOf(717 to 10, 909 to 50)).decidir(mision(gema, jellopy), cat, "prt_fild08", ahora = 1_000_000L) as PasoPiloto.Retirar
        // La gema (no cae en ningún mapa): del armazém, gratis, no de la tienda. El Jellopy cae en el mapa de la misión: se caza.
        assertEquals(listOf(717 to 2), r.retiros.map { it.itemId to it.cantidad })
        val c = piloto(mapOf(909 to 50)).decidir(mision(jellopy), cat, "prt_fild08", ahora = 1_000_000L)
        assertTrue(c is PasoPiloto.Cazar, "$c")
    }

    @Test
    fun `si la visita no suma nada dos veces se compra y si suma se sigue con la mision`() {
        val mochila = mutableMapOf<Int, Int>()
        val p = piloto(mapOf(717 to 10), mochila)
        var t = 1_000_000L
        val r = p.decidir(mision(gema), cat, "prt_fild08", ahora = t) as PasoPiloto.Retirar
        p.retiroPedido(r, t)
        // Mientras dura la visita, sigue siendo la misma (el servicio no la repite).
        assertTrue(p.decidir(mision(gema), cat, "prt_fild08", ahora = t + 60_000L) is PasoPiloto.Retirar)
        // No sumó (lo del armazém era viejo): cuenta como fallida; a la segunda, se compra en la tienda.
        t += PilotoDeMisiones.RETIRO_ESPERA_MS + 1
        val r2 = p.decidir(mision(gema), cat, "prt_fild08", ahora = t) as PasoPiloto.Retirar
        p.retiroPedido(r2, t)
        t += PilotoDeMisiones.RETIRO_ESPERA_MS + 1
        val compra = p.decidir(mision(gema), cat, "prt_fild08", ahora = t)
        assertTrue(compra is PasoPiloto.Comprar && compra.tienda == materiales, "$compra")
        // Otra misión con lo mismo, y la visita sí trae la gema: con lo que pide en la mochila, no se vuelve al armazém.
        val q = piloto(mapOf(717 to 10), mochila)
        val r3 = q.decidir(mision(gema), cat, "prt_fild08", ahora = t) as PasoPiloto.Retirar
        q.retiroPedido(r3, t)
        mochila[717] = 2
        val luego = q.decidir(mision(gema), cat, "prt_fild08", ahora = t + 90_000L)
        assertTrue(luego is PasoPiloto.Esperar && "objetivos cumplidos" in luego.texto, "$luego")
    }
}
