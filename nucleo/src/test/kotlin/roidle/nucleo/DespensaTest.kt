package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * La Despensa del homúnculo (v1.221): el estado como lo lee el cliente, el anuncio en el estado de las habilidades, cuánto guardar y
 * sacar, y la vuelta de la sesión (anuncio → abrir → sacar lo de las misiones → guardar lo que sobra → cerrar).
 */
class DespensaTest {
    private fun estado(
        tem: Boolean = true, comida: Int? = 537, despensa: List<Pair<Int, Int>> = emptyList(), total: Int = despensa.sumOf { it.second },
        teto: Int = 1000, naMochila: Int? = 200, horasDeComida: Double? = 12.0, horasAteLeal: Any? = 3.5,
        resultado: Triple<String, Boolean, String>? = null,
    ): String {
        val o = JSONObject().put("v", 1).put("tem", tem).put("intimidade", 456).put("faixa", 4)
            .put("horasAteLeal", horasAteLeal ?: JSONObject.NULL).put("evoluido", false).put("leal", false).put("pedra", true)
            .put("total", total).put("teto", teto)
            .put("aceitas", JSONArray(listOf(537, 912, 910, 911, 9002101)))
            .put("despensa", JSONArray(despensa.map { JSONArray(listOf(it.first, it.second)) }))
        comida?.let { o.put("comida", it) }
        horasDeComida?.let { o.put("horasDeComida", it) }
        naMochila?.let { o.put("naMochila", it) }
        resultado?.let { (a, ok, t) -> o.put("resultado", JSONObject().put("acao", a).put("ok", ok).put("texto", t)) }
        return o.toString()
    }

    @Test fun leeElEstadoComoElCliente() {
        val e = Despensa.leer(estado(despensa = listOf(537 to 120, 910 to 30)))!!
        assertTrue(e.tem); assertEquals(456, e.intimidad); assertEquals("Neutro", e.nombreFranja)
        assertEquals(3.5, e.horasHastaLeal); assertFalse(e.yaLeal)
        assertEquals(537, e.comida); assertEquals(200, e.enMochila); assertEquals(12.0, e.horasDeComida)
        assertEquals(mapOf(537 to 120, 910 to 30), e.guardado)
        assertEquals(150, e.total); assertEquals(1000, e.tope); assertEquals(850, e.libre)
        assertEquals(listOf(537, 912, 910, 911, 9002101), e.aceptadas)
        assertNull(e.resultado)
        assertEquals("intimidad 456/1000 (Neutro), Leal en ~3,5 h de juego, comida para ~12 h, para evolucionar le falta ser Leal", Despensa.panel(e))
        // Sin la piedra, con su nombre en el juego en español (v1.330: «la Pedra do Sábio»).
        assertEquals("intimidad 456/1000 (Neutro), Leal en ~3,5 h de juego, comida para ~12 h, para evolucionar le falta ser Leal y la Piedra de Sabio " +
            "en la mochila", Despensa.panel(e.copy(piedra = false)))
        // Ya Leal: horasAteLeal viene en null.
        val leal = Despensa.leer(estado(horasAteLeal = null))!!
        assertTrue(leal.yaLeal); assertNull(leal.horasHastaLeal)
        // Sin homúnculo: la Despensa igual se lee, sin los datos del homúnculo.
        val sin = Despensa.leer(estado(tem = false, despensa = listOf(537 to 5)))!!
        assertFalse(sin.tem); assertNull(sin.comida); assertNull(sin.intimidad); assertEquals(mapOf(537 to 5), sin.guardado)
        assertEquals("sin homúnculo ahora", Despensa.panel(sin))
        // El resultado de guardar o sacar.
        val r = Despensa.leer(estado(resultado = Triple("depositar", true, "Guardou 150 Ração para Bichinho.")))!!.resultado!!
        assertEquals(Despensa.Resultado("depositar", true, "Guardou 150 Ração para Bichinho."), r)
        // Un resultado de otra acción o sin texto no vale (como `lerDespensa`).
        assertNull(Despensa.leer(estado(resultado = Triple("comer", true, "ok")))!!.resultado)
        assertNull(Despensa.leer(estado(resultado = Triple("retirar", true, "")))!!.resultado)
    }

    @Test fun loQueNoValeNoSeLee() {
        assertNull(Despensa.leer("no es json"))
        assertNull(Despensa.leer(JSONObject(estado()).put("v", 2).toString()))
        assertNull(Despensa.leer(JSONObject(estado()).put("tem", 1).toString()))
        assertNull(Despensa.leer(JSONObject(estado()).put("total", -1).toString()))
        assertNull(Despensa.leer(JSONObject(estado()).put("teto", 2.5).toString()))
        assertNull(Despensa.leer(JSONObject(estado()).apply { remove("teto") }.toString()))
        // Pares raros de la Despensa y aceitas repetidas o malas: se saltan.
        val o = JSONObject(estado()).put("despensa", JSONArray("[[537,3],[0,4],[910,-1],[911],\"x\",[912,2]]"))
            .put("aceitas", JSONArray("[537,537,-3,\"910\",910]"))
        val e = Despensa.leer(o.toString())!!
        assertEquals(mapOf(537 to 3, 912 to 2), e.guardado)
        assertEquals(listOf(537, 910), e.aceptadas)
    }

    @Test fun losPedidosComoLaVentanaDelJuego() {
        fun cuerpo(b: ByteArray?): JSONObject {
            assertNotNull(b)
            assertEquals(Despensa.CZ, Lector(b).u16())
            return JSONObject(String(b, 4, b.size - 4, Charsets.UTF_8))
        }
        val abrir = cuerpo(Despensa.pedir("abrir"))
        assertEquals(1, abrir.getInt("v")); assertEquals("abrir", abrir.getString("acao")); assertEquals(2, abrir.length())
        val guardar = cuerpo(Despensa.pedir("depositar", 537, 150))
        assertEquals("depositar", guardar.getString("acao")); assertEquals(537, guardar.getInt("itemId")); assertEquals(150, guardar.getInt("quantidade"))
        assertEquals(537, cuerpo(Despensa.pedir("comer", 537)).getInt("itemId"))
        // Sin id o sin cantidad, o una acción que no existe: nada.
        assertNull(Despensa.pedir("depositar", 537, 0))
        assertNull(Despensa.pedir("retirar", null, 5))
        assertNull(Despensa.pedir("vender", 537, 5))
        // El pedido del estado de las habilidades: 2 bytes, sin cuerpo.
        val h = Despensa.pedirHabilidades()
        assertEquals(2, h.size); assertEquals(Despensa.CZ_PEDIR_HABILIDADES, Lector(h).u16())
    }

    @Test fun guardaLaComidaQueSobraYDejaLaDeLasMisiones() {
        val e = Despensa.leer(estado(despensa = listOf(537 to 100)))!!
        // 200 en la mochila: quedan 10.
        assertEquals(190, Despensa.aGuardar(e, 200, 0))
        // Una misión pide 50: quedan 60.
        assertEquals(140, Despensa.aGuardar(e, 200, 50))
        // Solo lo que entra (1000 − 950 = 50).
        assertEquals(50, Despensa.aGuardar(Despensa.leer(estado(despensa = listOf(537 to 950)))!!, 200, 0))
        // Poco para guardar (menos de 10 de sobra), Despensa llena, sin homúnculo o con una comida que no admite: nada.
        assertEquals(0, Despensa.aGuardar(e, 19, 0))
        assertEquals(10, Despensa.aGuardar(e, 20, 0))
        assertEquals(0, Despensa.aGuardar(Despensa.leer(estado(despensa = listOf(537 to 1000)))!!, 200, 0))
        assertEquals(0, Despensa.aGuardar(Despensa.leer(estado(tem = false))!!, 200, 0))
        assertEquals(0, Despensa.aGuardar(Despensa.leer(estado(comida = 12345))!!, 200, 0))
    }

    @Test fun sacaLoQuePidenLasMisiones() {
        val e = Despensa.leer(estado(despensa = listOf(537 to 100, 910 to 50, 911 to 5)))!!
        val bolsa = mapOf(910 to 10, 911 to 0)
        // La misión pide 30 Garletas (hay 10 en la mochila: saca 20) y 20 Scell (hay 5 guardados: saca los 5).
        val pide = mapOf(910 to 30L, 911 to 20L)
        assertEquals(listOf(910 to 20, 911 to 5), Despensa.aRetirar(e, { bolsa[it] ?: 0 }, { pide[it] ?: 0L }))
        // Sin misiones, nada.
        assertTrue(Despensa.aRetirar(e, { bolsa[it] ?: 0 }, { 0L }).isEmpty())
    }

    @Test fun elAnuncioEnElEstadoDeLasHabilidades() {
        val a = Despensa.Anuncio()
        assertEquals(true, a.recibir("""{"v":5,"classe":"Alchemist","skills":[],"despensaDoHomunculo":1}"""))
        assertEquals(false, a.recibir("""{"v":5,"classe":"Alchemist","skills":[]}"""))
        // Otra versión, un parcial o algo que no es JSON: no dice nada.
        assertNull(a.recibir("""{"v":4,"despensaDoHomunculo":1}"""))
        assertNull(a.recibir("""{"v":5,"parcial":true,"despensaDoHomunculo":1}"""))
        assertNull(a.recibir("x"))
        // En pedazos, como `juntarPedaco` del cliente.
        val entero = """{"v":5,"classe":"Creator","skills":[{"id":1}],"despensaDoHomunculo":1}"""
        fun pedazo(id: String, i: Int, de: Int, t: String) = JSONObject().put("pedaco", JSONObject().put("id", id).put("i", i).put("de", de)).put("texto", t).toString()
        val partes = listOf(entero.substring(0, 25), entero.substring(25, 50), entero.substring(50))
        assertNull(a.recibir(pedazo("p1", 0, 3, partes[0])))
        assertNull(a.recibir(pedazo("p1", 1, 3, partes[1])))
        assertEquals(true, a.recibir(pedazo("p1", 2, 3, partes[2])))
        // Un pedazo fuera de orden corta la secuencia.
        assertNull(a.recibir(pedazo("p2", 0, 3, partes[0])))
        assertNull(a.recibir(pedazo("p2", 2, 3, partes[2])))
        assertNull(a.recibir(pedazo("p2", 1, 3, partes[1])))
        // Y una nueva empieza de cero.
        assertNull(a.recibir(pedazo("p3", 0, 2, entero.substring(0, 30))))
        assertEquals(true, a.recibir(pedazo("p3", 1, 2, entero.substring(30))))
    }

    @Test fun lasHorasComoElCliente() {
        assertEquals("12", Despensa.horasEnTexto(12.0))
        assertEquals("3,5", Despensa.horasEnTexto(3.46))
        assertEquals("0", Despensa.horasEnTexto(-1.0))
    }

    // ── La sesión ────────────────────────────────────────────────────────────────────────────────

    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun pedidos(): List<JSONObject> = red.enviados.map { it.second }.filter { Lector(it).u16() == Despensa.CZ }
        .map { JSONObject(String(it, 4, it.size - 4, Charsets.UTF_8)) }
    private fun acciones(): List<String> = pedidos().map { it.getString("acao") }
    private fun pedidosDeHabilidades(): Int = red.enviados.count { Lector(it.second).u16() == Despensa.CZ_PEDIR_HABILIDADES }
    private fun lineas(): List<String> = eventos.filterIsInstance<Evento.Linea>().map { it.texto }
    private fun despensa(texto: String) = llega(ServidorFalso.json(Despensa.ZC, texto))
    private fun habilidades(texto: String) = llega(ServidorFalso.json(Despensa.ZC_HABILIDADES, texto))

    private fun entrar(clase: Int) {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Alquimia", 60, clase, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
        assertEquals(clase, sesion.claseActual)
    }

    @Test fun unAlquimistaSacaLoDeLasMisionesGuardaLoQueSobraYCierra() {
        entrar(18)
        sesion.mochila.poner(listOf(EnMochila(7, 537, 0, 200, 0, 0), EnMochila(8, 910, 3, 10, 0, 0)))
        sesion.paraMisiones = { if (it == 910) 30L else 0L }
        // Con la conexión recién hecha no pide nada; ya estable, el estado de las habilidades (una vez).
        vivo(30_000)
        assertEquals(0, pedidosDeHabilidades())
        vivo(40_000)
        assertEquals(1, pedidosDeHabilidades())
        assertTrue(pedidos().isEmpty())
        // Llega en dos pedazos, con el anuncio: abre la Despensa.
        val entero = """{"v":5,"classe":"Alchemist","skills":[],"despensaDoHomunculo":1}"""
        habilidades(JSONObject().put("pedaco", JSONObject().put("id", 7).put("i", 0).put("de", 2)).put("texto", entero.substring(0, 20)).toString())
        habilidades(JSONObject().put("pedaco", JSONObject().put("id", 7).put("i", 1).put("de", 2)).put("texto", entero.substring(20)).toString())
        pasar(1000)
        assertEquals(listOf("abrir"), acciones())
        // El estado: 50 Garletas guardadas y una misión que pide 30 (hay 10 en la mochila): primero saca 20.
        despensa(estado(despensa = listOf(910 to 50)))
        assertTrue(lineas().any { it.startsWith("Homúnculo: intimidad 456/1000 (Neutro)") && it.endsWith("Despensa 50/1000.") }, lineas().joinToString("\n"))
        assertEquals(listOf("abrir", "retirar"), acciones())
        assertEquals(910, pedidos().last().getInt("itemId")); assertEquals(20, pedidos().last().getInt("quantidade"))
        // Uno a la vez: mientras no contesta, no pide otra cosa.
        pasar(3000)
        assertEquals(2, pedidos().size)
        despensa(estado(despensa = listOf(910 to 30), resultado = Triple("retirar", true, "Retirou 20 Garleta.")))
        // Después guarda la comida que sobra: de 200 deja 10.
        assertEquals(listOf("abrir", "retirar", "depositar"), acciones())
        assertEquals(537, pedidos().last().getInt("itemId")); assertEquals(190, pedidos().last().getInt("quantidade"))
        despensa(estado(despensa = listOf(910 to 30, 537 to 190), resultado = Triple("depositar", true, "Guardou 190 Ração para Bichinho.")))
        // Y cierra la ventana: aunque la mochila todavía no se enteró, no vuelve a guardar en la misma vuelta.
        assertEquals(listOf("abrir", "retirar", "depositar", "fechar"), acciones())
        assertTrue(lineas().any { it.startsWith("Despensa del homúnculo: guardé 190 ") && it.endsWith("Ahora tiene 220/1000.") })
        assertTrue(lineas().any { it.startsWith("Despensa del homúnculo: saqué 20 ") })
        assertEquals(220, sesion.despensa?.total)
        // Una novedad que llega sola (el homúnculo comió) no abre nada.
        despensa(estado(despensa = listOf(910 to 30, 537 to 189)))
        assertEquals(4, pedidos().size)
        // A los 30 min, otra vuelta (el anuncio ya se sabe en este servidor).
        vivo(30 * 60_000L)
        assertEquals(1, pedidosDeHabilidades())
        assertEquals("abrir", acciones().last())
    }

    @Test fun sinAnuncioNoLaAbreYSinRespuestaCierra() {
        entrar(4019)
        sesion.mochila.poner(listOf(EnMochila(7, 912, 3, 300, 0, 0)))
        vivo(70_000)
        assertEquals(1, pedidosDeHabilidades())
        // El estado entero sin la Despensa: no la abre en este servidor de mapa.
        habilidades("""{"v":5,"classe":"Creator","skills":[]}""")
        vivo(60 * 60_000L)
        assertTrue(pedidos().isEmpty())
        assertEquals(1, pedidosDeHabilidades())
        // Otro servidor de mapa: lo vuelve a preguntar en la vuelta siguiente (cada 30 min); ahora sí la ofrece.
        llega(ServidorFalso.cambioDeServidor("pay_fild01.gat", "127.0.0.1", 5122))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        vivo(70_000)
        assertEquals(1, pedidosDeHabilidades())
        vivo(30 * 60_000L)
        assertEquals(2, pedidosDeHabilidades())
        habilidades("""{"v":5,"classe":"Creator","skills":[],"despensaDoHomunculo":1}""")
        pasar(1000)
        assertEquals(listOf("abrir"), acciones())
        // El servidor no contesta en 10 s: cierra y avisa.
        pasar(11_000)
        assertEquals(listOf("abrir", "fechar"), acciones())
        assertTrue(lineas().any { it == "Despensa del homúnculo: el servidor no contestó; vuelvo a mirar en 30 min." })
    }

    @Test fun conPocaComidaAvisaYCierra() {
        entrar(18)
        sesion.mochila.poner(listOf(EnMochila(7, 537, 0, 4, 0, 0)))
        vivo(70_000)
        habilidades("""{"v":5,"skills":[],"despensaDoHomunculo":1}""")
        pasar(1000)
        despensa(estado(despensa = listOf(537 to 2), naMochila = 4, horasDeComida = 1.2))
        // Nada que guardar (4 en la mochila): avisa que queda poca comida y cierra.
        assertEquals(listOf("abrir", "fechar"), acciones())
        assertTrue(lineas().any { it.startsWith("Homúnculo: le queda comida para ~1,2 h (") && "2 en la Despensa, 4 en la mochila" in it }, lineas().joinToString("\n"))
    }

    @Test fun otraClaseNoPideNada() {
        entrar(7)
        vivo(40 * 60_000L)
        assertEquals(0, pedidosDeHabilidades())
        assertTrue(pedidos().isEmpty())
    }
}
