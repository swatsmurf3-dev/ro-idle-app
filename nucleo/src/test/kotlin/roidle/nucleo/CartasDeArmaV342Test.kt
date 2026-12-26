package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v1.342: la carta del arma, elegida con el motor en los mapas de cada uno. */
class CartasDeArmaV342Test {
    private val d = GuiaSinMedir.datos
    private val lanza = d.builds.first { it.id == "cavaleiro-lanca" }
    private val ALABARDA = 1463
    private val TRABAJADOR = 4092
    private val HIDRA = 4035
    private val MINOROUS = 4126

    private fun arma(vararg cartas: Int, refino: Int = 4) = EnMochila(1, ALABARDA, 5, 1, 34L, refino, cartas.toList())
    private fun suelta(carta: Int, indice: Int = 20 + carta % 100) = EnMochila(indice, carta, 6, 1, 0L, 0)
    private fun caballero(arma: EnMochila, nivel: Int = 60): Luchador =
        Luchador.armar(nivel, Atributos(70, 30, 40, 5, 35, 5), 5000, mapOf("ATK" to 330L, "HIT" to 130L, "ASPD" to 700L, "DEF" to 40L), listOf(arma), d, "Knight")

    private fun elegir(bolsa: List<EnMochila>, nivel: Int = 60, build: Build = lanza) = CartasDeArma.elegir(build, nivel, caballero(bolsa.first(), nivel), bolsa, d, null,
        PlanificadorDeRuta.mapasPara(nivel, d, null)) { m, l -> MotorDeCaza.rendimiento(m, l, d, null) }

    @Test fun `las cartas de arma son las de la wiki y ninguna de jefe`() {
        assertEquals(109, d.cartasDeArma.size)
        assertTrue(listOf(TRABAJADOR, HIDRA, MINOROUS, 4004).all { it in CartasDeArma.comunes(d) })
        // La de Baphomet y la de Turtle General (MVP), no.
        assertTrue(4147 in d.cartasDeArma || 4305 in d.cartasDeArma)
        assertTrue(CartasDeArma.comunes(d).none { it == 4147 || it == 4305 })
        // Todas las que alguna build pone en el arma están.
        val deBuilds = d.builds.flatMap { b -> b.equipoCompleto.flatMap { f -> f.cartas.filter { it.ranura == RanuraDeBuild.ARMA }.map { it.item } } }.toSet()
        assertEquals(emptySet(), deBuilds - d.cartasDeArma)
    }

    @Test fun `la carta suma al arma lo que dice el juego`() {
        val yo = caballero(arma())
        val con = CartasDeArma.con(yo, listOf(arma()), arma(), TRABAJADOR, d)
        assertEquals(yo.atkStatus + 5, con.atkStatus)
        // Lo mismo que llevarla ya encajada, con lo que manda el servidor.
        assertEquals(caballero(arma(TRABAJADOR)).efectos, con.efectos)
        assertTrue(con.efectos != yo.efectos)
    }

    @Test fun `al Caballero de lanza le conviene la del Esqueleto trabajador, y la build sola encaja la Hidra de su ultima fase`() {
        val bolsa = listOf(arma(), suelta(TRABAJADOR), suelta(HIDRA))
        // Sin el motor, la de su última fase, que es la que se queda (hasta la v1.382, ninguna: no la pedían todas sus fases).
        assertEquals("Carta Hidra en Alabarda [1] +4", Encaje.siguiente(lanza, 60, bolsa, d, "Knight")?.texto)
        val e = assertNotNull(elegir(bolsa))
        assertEquals(1, e.libres)
        assertTrue(e.sirven.any { it.carta == TRABAJADOR && it.sube > 5 }, e.texto(d))
        assertEquals(e.sirven.sortedByDescending { it.sube }.map { it.carta }, e.sirven.map { it.carta })
        // Las que quedan por debajo del 60 % de la mejor que puede conseguir, fuera.
        assertTrue(e.sirven.minOf { it.sube } >= CartasDeArma.PARTE * e.sirven.filter { it.carta in e.buscar }.maxOf { it.sube } - 1e-9)
        val p = assertNotNull(CartasDeArma.siguiente(e, lanza, 60, bolsa, d, "Knight"))
        assertEquals(e.sirven.first { it.carta == TRABAJADOR || it.carta == HIDRA }.carta, p.carta)
        assertEquals(1, p.pieza.indice)
        assertTrue("Alabarda [1] +4" in p.texto && "% de EXP por hora" in p.texto, p.texto)
        // Recién fallada (un corte), espera: no encaja otra peor en su lugar, que ya no saldría.
        assertNull(CartasDeArma.siguiente(e, lanza, 60, bolsa, d, "Knight") { c, i -> c == p.carta && i == 1 })
    }

    @Test fun `en un arma de paso, sin encajes libres o con otra arma puesta, ninguna`() {
        // El Tsurugi [1] de la fase 30 se cambia después.
        val tsurugi = d.builds.first { it.id == "cavaleiro-lanca" }.equipoEn(35)!!.piezas.first { it.ranura == RanuraDeBuild.ARMA }.item
        assertNull(CartasDeArma.arma(lanza, 35, listOf(EnMochila(1, tsurugi, 5, 1, 2L, 4)), d))
        assertNull(CartasDeArma.arma(lanza, 60, listOf(arma(TRABAJADOR)), d))
        assertNotNull(CartasDeArma.arma(lanza, 60, listOf(arma()), d))
        assertNull(CartasDeArma.arma(null, 60, listOf(arma()), d))
        // Guardada por ahora: no se encaja, pero sus cartas se guardan ([CartasDeArma.tiene]); llena, no.
        val guardada = listOf(arma().copy(puesto = 0L))
        assertNull(CartasDeArma.arma(lanza, 60, guardada, d))
        assertTrue(CartasDeArma.tiene(lanza, 60, guardada, d))
        assertTrue(!CartasDeArma.tiene(lanza, 60, listOf(arma(TRABAJADOR)), d) && !CartasDeArma.tiene(lanza, 60, emptyList(), d))
        // Lo calculado con el arma vacía no vale cuando ya tiene una carta, ni con otra arma.
        val e = CartasDeArma.Eleccion(ALABARDA, emptyList(), 1, listOf(CartasDeArma.Opcion(TRABAJADOR, 11.0)), setOf(TRABAJADOR))
        assertNull(CartasDeArma.siguiente(e, lanza, 60, listOf(arma(HIDRA), suelta(TRABAJADOR)), d, "Knight"))
        assertNull(CartasDeArma.siguiente(e, lanza, 60, listOf(EnMochila(1, tsurugi, 5, 1, 2L, 4), suelta(TRABAJADOR)), d, "Knight"))
        assertEquals(emptyMap(), CartasDeArma.reservadas(e, listOf(arma(HIDRA), suelta(TRABAJADOR))))
    }

    @Test fun `guarda para el arma una por encaje y busca solo mientras no la tenga`() {
        val e = CartasDeArma.Eleccion(ALABARDA, emptyList(), 1, listOf(CartasDeArma.Opcion(TRABAJADOR, 11.0), CartasDeArma.Opcion(HIDRA, 7.0)), setOf(TRABAJADOR))
        assertEquals(setOf(TRABAJADOR), CartasDeArma.quiere(e, listOf(arma())))
        // Con la Hidra en la mochila ya tiene una para el encaje: la guarda y no busca otra. La Minorous, al álbum.
        val bolsa = listOf(arma(), suelta(HIDRA), suelta(MINOROUS))
        assertEquals(mapOf(HIDRA to 1), CartasDeArma.reservadas(e, bolsa))
        assertEquals(emptySet(), CartasDeArma.quiere(e, bolsa))
        // Con las dos, la mejor.
        assertEquals(mapOf(TRABAJADOR to 1), CartasDeArma.reservadas(e, bolsa + suelta(TRABAJADOR)))
        // Las que nombra su build se guardan igual (v1.382): no se registran aunque el motor prefiera otra.
        val final = listOf(arma(), suelta(HIDRA), suelta(MINOROUS))
        assertTrue(Encaje.reservadas(lanza, 75, final, d).keys.containsAll(listOf(HIDRA, MINOROUS)))
    }

    @Test fun `al farmear, la del arma vale por cinco del album aunque ya este registrada`() {
        val paraSuArma = mapOf(TRABAJADOR to CartasDeBuild.Una(TRABAJADOR, CartasDeBuild.Etapa.YA, ALABARDA, deArma = true))
        val c = PilotoDeCartas.candidatos(mapOf("Ana" to setOf(TRABAJADOR, 4004), "Eva" to setOf(4004)), 60, d, null, emptySet()) { if (it == "Ana") paraSuArma else emptyMap() }
        val deArma = c.single { it.carta == TRABAJADOR }
        val delAlbum = c.single { it.carta == 4004 }
        assertEquals(setOf("Ana") to emptySet<String>(), deArma.usos.keys to delAlbum.usos.keys)
        assertEquals(PilotoDeCartas.rinde(deArma, 500.0, 2) * 5, PilotoDeCartas.vale(deArma, 500.0, 2), 1e-12)
        assertEquals(PilotoDeCartas.rinde(delAlbum, 500.0, 2), PilotoDeCartas.vale(delAlbum, 500.0, 2), 1e-12)
        // Con lo mismo por hora para todos los monstruos, busca la del arma, y dice cada cuánto cae de verdad.
        val simular = { _: String, _: Set<Int> -> 500.0 to Riesgo.SEGURO }
        val quiere = setOf(TRABAJADOR, 4004, 4001)
        val o = assertNotNull(CazaPorSuCuenta.elegir("Ana", 60, d, null, null, quiere, null, paraSuEquipo = { paraSuArma }, simular = simular).objetivo)
        assertEquals(TRABAJADOR, o.carta)
        assertTrue("es para su arma" in o.texto, o.texto)
        assertEquals(PilotoDeCartas.rinde(deArma, 500.0, 1), o.rinde, 1e-12)
    }

    // ── La sesión ──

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
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().map { it.texto }.filter { it.startsWith("Cartas:") }
    /** Las cartas (su índice) por las que preguntó en qué pieza encajan. */
    private fun encajadas() = red.enviados.map { it.second }.filter { it.size >= 2 && Lector(it).u16() == Encaje.CZ_LISTA }.map { Lector(it, 2).u16() }.distinct()
    private fun quitadas() = red.enviados.map { it.second }.filter { it.size >= 4 && Lector(it).u16() == 171 }.map { Lector(it, 2).u16() }
    private fun registradas(): Set<Int> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_ALBUM }.map { org.json.JSONObject(Lector(it, 4).resto()) }
        .filter { it.getString("acao") == "registrarVarias" }.flatMap { r -> r.getJSONArray("itemIds").let { a -> (0 until a.length()).map { a.getInt(it) } } }.toSet()

    /** Un Caballero de nivel 60 con la Alabarda [1] puesta, y en la mochila la del Esqueleto trabajador, la Hidra y la de Poring. */
    private fun entrar() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Lanza", 60, 7, "gef_fild10")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "gef_fild10", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        sesion.datosDelJuego = d
        sesion.encajarCartas = { true }
        sesion.seguirBuild(lanza)
        llega(ServidorFalso.entradaAceptada3())
        llega(ServidorFalso.estado(0, Atributos(70, 30, 40, 5, 35, 5)), ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":true}"""))
        llega(EquipoTest.equip2(Triple(2, ALABARDA, 0x22L to 4)), EquipoTest.normal(9, TRABAJADOR, 1), EquipoTest.normal(10, HIDRA, 1), EquipoTest.normal(11, 4001, 1))
        fun carta(id: Int) = """{"id":$id,"nome":"Carta $id","raridade":"comum","bonus":{"tipo":"atk","valor":1}}"""
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"oi","catalogo":"c7","registradas":[]}"""),
            ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"catalogo","versao":"c7","de":1,"parte":1,"cartas":[${listOf(TRABAJADOR, HIDRA, 4001).joinToString(",") { carta(it) }}]}"""),
            ServidorFalso.json(Id.ZC_RAGIDLE_ALBUM, """{"v":1,"tipo":"estado","catalogo":"c7","total":414,"registradas":{},"naMochila":{},"bonus":[],"marcos":[]}"""))
    }

    @Test fun `mientras se calcula no encaja ni registra ninguna de arma, y con lo elegido encaja la mejor`() {
        sesion.armaConMotor = { true }
        entrar()
        vivo(60_000)
        assertEquals(emptyList(), encajadas())
        assertEquals(setOf(4001), registradas(), "la de Poring, al álbum; las de arma esperan")
        sesion.cartasDeArma = CartasDeArma.Eleccion(ALABARDA, emptyList(), 1, listOf(CartasDeArma.Opcion(TRABAJADOR, 11.0), CartasDeArma.Opcion(HIDRA, 7.0)), setOf(TRABAJADOR))
        var espera = 0
        while (quitadas().isEmpty() && espera++ < 40) pasar(1_000)
        assertEquals(listOf(2), quitadas(), "se quita la Alabarda para encajar")
        llega(ServidorFalso.fijo(Id.ZC_REQ_TAKEOFF_EQUIP_ACK2, Escritor(5).u16(2).u16(0x22).u8(0).bytes()))
        pasar(3_000)
        assertEquals(listOf(9), encajadas())
        assertTrue(lineas().any { "Alabarda [1] +4 (+11 % de EXP por hora en sus mapas) (el arma ya no cambia; encajada no sale sola)." in it }, lineas().toString())
        // Con el arma quitada para encajarla, la carta tampoco va al álbum.
        assertTrue(TRABAJADOR !in registradas(), registradas().toString())
    }

    @Test fun `sin ninguna que le sirva, o con Solo la build, sigue lo de la build`() {
        sesion.armaConMotor = { true }
        entrar()
        sesion.cartasDeArma = CartasDeArma.Eleccion(ALABARDA, emptyList(), 1, emptyList(), emptySet())
        vivo(60_000)
        // La de su build, la Hidra de su última fase (v1.382); de las suyas no registra ninguna.
        assertEquals(listOf(2), quitadas().distinct(), "se quita la Alabarda para encajarla")
        assertTrue(lineas().any { "encajo Carta Hidra en Alabarda [1] +4 (la build la pide" in it }, lineas().toString())
        assertEquals(setOf(4001), registradas())
    }
}
