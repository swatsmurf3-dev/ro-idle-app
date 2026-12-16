package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.211: lo que el juego deja esperando en el correo (los premios de los cupones que la app canjea, el kit, los minerales de la
 * Kafra, lo que no cupo) y la Presença del día, que nadie recogía.
 */
class RecogidasTest {
    private fun cuerpo(p: ByteArray) = String(p, 4, p.size - 4, Charsets.UTF_8)
    /** El mismo JSON, sin importar el orden de las claves (org.json no lo guarda). */
    private fun mismoJson(esperado: String, p: ByteArray) =
        assertTrue(org.json.JSONObject(esperado).similar(org.json.JSONObject(cuerpo(p))), "esperaba $esperado y fue ${cuerpo(p)}")

    @Test fun `los pedidos son los de la ventana del correo y la de la Presença`() {
        val r = Recogidas.retirarElCorreo()
        assertEquals(4054, Lector(r).u16())
        assertEquals(r.size, Lector(r).let { it.u16(); it.u16() })
        assertEquals("""{"acao":"coletar-todos"}""", cuerpo(r))
        assertEquals(4063, Lector(Recogidas.pedirPresenca()).u16())
        assertEquals("""{"acao":"pedir"}""", cuerpo(Recogidas.pedirPresenca()))
        assertEquals("""{"acao":"recolher"}""", cuerpo(Recogidas.recogerPresenca()))
    }

    @Test fun `lee lo que retiró del correo y lo que quedó, con el motivo`() {
        val r = Recogidas.leerRetiro("""{"acao":"coletar-todos","coletadas":3,"zenyTotal":150000,"mantidas":[{"titulo":"Kit","motivo":"peso"},{"titulo":"Cupom NATAL","motivo":"peso"},{"titulo":"Aviso","motivo":""}]}""")!!
        assertEquals(3, r.cartas)
        assertEquals(150_000L, r.zeny)
        assertTrue(r.porPeso)
        val t = r.texto()
        assertTrue(t.startsWith("retiré lo de 3 cartas (150,000 zeny)"), t)
        assertTrue("2 quedaron por el peso: Kit, Cupón NATAL" in t && "1 quedó: Aviso" in t, t) // como en el juego en español (v1.252)
        assertEquals("no había nada que retirar.", Recogidas.leerRetiro("""{"acao":"coletar-todos","coletadas":0}""")!!.texto())
        // Otra acción del correo (apagar) o algo que no se entiende: nada.
        assertNull(Recogidas.leerRetiro("""{"acao":"apagar-todas","apagadas":2}"""))
        assertNull(Recogidas.leerRetiro("no es json"))
    }

    @Test fun `lee el estado de la Presença y lo que dio`() {
        val p = Recogidas.leerPresenca("""{"v":1,"podeRecolher":true,"diaDeHoje":11,"recolhidos":10,"dias":[]}""")!!
        assertTrue(p.puedeRecoger)
        assertEquals(11, p.dia)
        assertNull(p.recogido)
        val r = Recogidas.leerPresenca("""{"v":1,"podeRecolher":false,"diaDeHoje":11,"recolhido":{"dia":11,"destino":"correio","itens":[{"itemId":12208,"quantidade":2,"nome":"Manual de Combate"}]}}""")!!
        assertEquals("día 11: 2× Manual de Combate", r.recogido)
        assertTrue(r.alCorreo)
        assertEquals("ja-recebeu-hoje", Recogidas.leerPresenca("""{"v":1,"podeRecolher":false,"recusa":"ja-recebeu-hoje"}""")!!.recusa)
        assertNull(Recogidas.leerPresenca("""{"v":2,"podeRecolher":true}"""))
        assertEquals("no cabe en la mochila y el correo está lleno", Recogidas.recusaPresenca("sem-espaco"))
    }

    @Test fun `el correo se retira 5 s después del sobre, no más de una vez cada 2 min, y otra vez a la hora si quedan cartas`() {
        val b = Buzon()
        assertFalse(b.toca(1_000_000))
        b.alSobre(true, 1_000_000)
        assertFalse(b.toca(1_003_000))
        assertTrue(b.toca(1_005_000))
        b.pedido(1_005_000)
        // Sin respuesta: no se repite en seguida.
        assertFalse(b.toca(1_030_000))
        b.alRetirar(Recogidas.Retiro(1, 0, emptyList()), 1_006_000)
        // El sobre que llega con el retiro es su eco, no una carta nueva.
        b.alSobre(true, 1_007_000)
        assertFalse(b.toca(1_200_000))
        // Sigue habiendo cartas sin leer: se vuelve a probar a la hora.
        assertTrue(b.toca(1_006_000 + Buzon.REINTENTO_MS))
        // Una carta nueva (un cupón): se retira enseguida, respetando los 2 min entre pedidos.
        val c = Buzon()
        c.alSobre(true, 2_000_000)
        c.pedido(2_005_000)
        c.alRetirar(Recogidas.Retiro(1, 0, emptyList()), 2_006_000)
        c.alSobre(true, 2_060_000)
        assertFalse(c.toca(2_066_000))
        assertTrue(c.toca(2_125_000))
        // Sin cartas no hay nada que hacer.
        c.alSobre(false, 2_130_000)
        assertFalse(c.toca(9_000_000))
    }

    @Test fun `la Presença se pide al entrar y cada 3 h y se recoge una vez cuando se puede`() {
        val p = Presencia()
        assertTrue(p.tocaPedir(1_000_000))
        p.pedida(1_000_000)
        assertFalse(p.tocaPedir(1_000_000 + Presencia.CADA_MS - 1))
        assertTrue(p.tocaPedir(1_000_000 + Presencia.CADA_MS))
        val puede = Recogidas.Presenca(true, 11, null, false, null)
        assertTrue(p.alEstado(puede, 1_001_000))
        p.recogida(1_001_000)
        // El mismo estado repetido antes de la respuesta no la vuelve a pedir.
        assertFalse(p.alEstado(puede, 1_002_000))
        assertFalse(p.alEstado(Recogidas.Presenca(false, 11, "día 11: 1× Poção", false, null), 1_003_000))
        assertEquals("Asistencia: recogí el día 11: 1× Poção.", p.ultimo)
        p.alEstado(Recogidas.Presenca(false, 11, null, false, "ja-recebeu-hoje"), 1_004_000)
        assertEquals("Asistencia: ya recogí el premio de hoy.", p.ultimo)
    }

    private val eventoActivo = """{"v":1,"fase":"ativo","moedas":40,
        "dias":[{"dia":2,"hoje":false,"diarias":[{"id":"d2a","titulo":"Abata 50 Porings","progresso":50,"meta":50,"resgatada":false}],"bau":{"pronto":false,"resgatado":false}},
                {"dia":3,"hoje":true,"diarias":[{"id":"d3a","progresso":50,"meta":50,"resgatada":true},{"id":"d3b","progresso":10,"meta":50,"resgatada":false}],"bau":{"pronto":true,"resgatado":false}}],
        "semanal":{"semanas":[{"semana":1,"atual":true,"missoes":[{"id":"s1a","titulo":"1000 abates","progresso":1000,"meta":1000,"resgatada":false}],"bau":{"pronto":false,"resgatado":false}}]}}"""

    @Test fun `del evento activo recoge las misiones cumplidas y los baúles listos, con el día solo si no es hoy`() {
        val e = EventoDelJuego.leer(eventoActivo)!!
        assertEquals("ativo", e.fase)
        assertEquals(listOf("diaria:2:d2a", "bau:3", "semanal:1:s1a"), e.paraRecoger.map { it.clave })
        mismoJson("""{"v":1,"acao":"resgatar","alvo":"diaria","id":"d2a","dia":2}""", e.paraRecoger[0].pedido)
        mismoJson("""{"v":1,"acao":"resgatar","alvo":"bau"}""", e.paraRecoger[1].pedido)
        mismoJson("""{"v":1,"acao":"resgatar","alvo":"semanal","id":"s1a"}""", e.paraRecoger[2].pedido)
        assertEquals(EventoDelJuego.CZ, Lector(e.paraRecoger[0].pedido).u16())
        assertEquals("la misión «Abata 50 Porings» del día 2", e.paraRecoger[0].texto)
        // Solo con la tienda abierta, o con otro formato: nada que recoger.
        assertTrue(EventoDelJuego.leer(eventoActivo.replace("\"ativo\"", "\"so-loja\""))!!.paraRecoger.isEmpty())
        assertNull(EventoDelJuego.leer("""{"v":2,"fase":"ativo"}"""))
        mismoJson("""{"v":1,"acao":"estado"}""", EventoDelJuego.pedirEstado())
    }

    @Test fun `de los eventos recoge hasta 4 por vez y no repite lo mismo antes de 2 min`() {
        val r = RecogidaDeEventos()
        assertTrue(r.tocaPedir(1_000_000))
        r.pedido(1_000_000)
        assertFalse(r.tocaPedir(1_000_000 + RecogidaDeEventos.CADA_MS - 1))
        val e = EventoDelJuego.leer(eventoActivo)!!
        assertEquals(3, r.alEstado(e, 1_000_000).size)
        assertTrue(r.ultimo!!.startsWith("Evento: recojo la misión «Abata 50 Porings» del día 2, el cofre del día 3"), r.ultimo)
        assertTrue(r.alEstado(e, 1_060_000).isEmpty())
        assertEquals(3, r.alEstado(e, 1_000_000 + RecogidaDeEventos.REPETIR_MS + 1).size)
        val muchas = EventoDelJuego.Estado("ativo", (1..6).map { EventoDelJuego.ParaRecoger("k$it", "t$it", ByteArray(0)) })
        assertEquals(4, RecogidaDeEventos().alEstado(muchas, 1).size)
    }

    // ── En la sesión ─────────────────────────────────────────────────────────────────────────────

    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun pasar(segundos: Int) = repeat(segundos) { reloj += 1000; sesion.tic(reloj); llega(ServidorFalso.pingLive()) }
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().map { it.texto }
    private fun enviados(id: Int): List<String> = red.enviados.map { it.second }.filter { it.size >= 4 && Lector(it).u16() == id }.map { cuerpo(it) }

    private fun cazandoCon(nombre: String) {
        val aid = 2000101L; val gid = 150101L
        sesion.iniciar(Cuenta("cuenta", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, nombre, 89, 1, "in_sphinx5")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "in_sphinx5", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    @Test fun `la sesión retira el correo cuando el juego avisa que hay cartas, con la conexión ya estable`() {
        cazandoCon("CorreoA")
        llega(ServidorFalso.fijo(Recogidas.ZC_SOBRE_DEL_CORREO, byteArrayOf(1)))
        pasar(30)
        assertTrue(enviados(Recogidas.CZ_CORREIO_ACAO).isEmpty(), "antes de los 60 s de conexión estable no se pide")
        pasar(35)
        assertEquals(listOf("""{"acao":"coletar-todos"}"""), enviados(Recogidas.CZ_CORREIO_ACAO))
        llega(ServidorFalso.json(Recogidas.ZC_CORREIO, """{"acao":"coletar-todos","coletadas":2,"zenyTotal":50000,"mantidas":[]}"""))
        assertTrue(lineas().any { it.contains("Correo: retiré lo de 2 cartas (50,000 zeny).") }, lineas().toString())
        assertEquals(listOf("Correo: retiré lo de 2 cartas (50,000 zeny)."), sesion.recogidas)
        // El eco del sobre después del retiro no pide otra vez.
        llega(ServidorFalso.fijo(Recogidas.ZC_SOBRE_DEL_CORREO, byteArrayOf(1)))
        pasar(200)
        assertEquals(1, enviados(Recogidas.CZ_CORREIO_ACAO).size)
    }

    @Test fun `con el 70 % de peso o más el correo espera a que baje`() {
        cazandoCon("CorreoB")
        llega(ServidorFalso.fijo(Recogidas.ZC_SOBRE_DEL_CORREO, byteArrayOf(1)))
        llega(Escritor(8).u16(Id.ZC_PAR_CHANGE).u16(25).u32(10_000L).bytes(), Escritor(8).u16(Id.ZC_PAR_CHANGE).u16(24).u32(7_500L).bytes())
        pasar(70)
        assertTrue(enviados(Recogidas.CZ_CORREIO_ACAO).isEmpty(), "al 75 % de peso no se retira")
        llega(Escritor(8).u16(Id.ZC_PAR_CHANGE).u16(24).u32(4_000L).bytes())
        pasar(1)
        assertEquals(listOf("""{"acao":"coletar-todos"}"""), enviados(Recogidas.CZ_CORREIO_ACAO))
    }

    @Test fun `la sesión pide la Presença y recoge el premio del día cuando se puede`() {
        cazandoCon("PresencaA")
        pasar(65)
        assertTrue(enviados(Recogidas.CZ_PRESENCA_ACAO).isEmpty(), "la Presença va después del correo (90 s de conexión estable)")
        pasar(30)
        assertEquals(listOf("""{"acao":"pedir"}"""), enviados(Recogidas.CZ_PRESENCA_ACAO))
        llega(ServidorFalso.json(Recogidas.ZC_PRESENCA, """{"v":1,"podeRecolher":true,"diaDeHoje":11}"""))
        assertEquals(listOf("""{"acao":"pedir"}""", """{"acao":"recolher"}"""), enviados(Recogidas.CZ_PRESENCA_ACAO))
        llega(ServidorFalso.json(Recogidas.ZC_PRESENCA, """{"v":1,"podeRecolher":false,"diaDeHoje":11,"recolhido":{"dia":11,"destino":"mochila","itens":[{"quantidade":3,"nome":"Poção Laranja"}]}}"""))
        assertTrue(lineas().any { it.contains("Asistencia: recogí el día 11: 3× Poción Naranja.") }, lineas().toString())
        assertEquals(2, enviados(Recogidas.CZ_PRESENCA_ACAO).size)
    }

    @Test fun `la sesión recoge los premios liberados del pase, aunque no siga sus misiones`() {
        cazandoCon("PaseA")
        pasar(6)
        assertTrue(enviados(TemporadaDelServidor.CZ_ACAO).isEmpty(), "sin seguir el pase, no se pide al entrar")
        pasar(180)
        // Con el pase apagado en la app, el estado se pide igual (desde los 3 min y cada 30 min) para recoger los premios.
        assertTrue(enviados(TemporadaDelServidor.CZ_ACAO).any { "\"pedir\"" in it }, enviados(TemporadaDelServidor.CZ_ACAO).toString())
        val estado = """{"v":2,"rev":7,"passe":{"nivel":4,"niveis":30,"xpNoNivel":10,"xpPorNivel":1000,"premios":[{"nivel":3,"trilha":"gratis","situacao":"AVAILABLE"},{"nivel":4,"trilha":"gratis","situacao":"AVAILABLE"},{"nivel":4,"trilha":"vip","situacao":"LOCKED"}]}}"""
        llega(ServidorFalso.json(4027, estado))
        assertEquals(1, enviados(TemporadaDelServidor.CZ_ACAO).count { "\"resgatar-todos\"" in it && "\"base\":7" in it }, enviados(TemporadaDelServidor.CZ_ACAO).toString())
        assertTrue(lineas().any { "2 premios liberados; los recojo" in it }, lineas().toString())
        // La respuesta se anota una vez; el mismo estado repetido no pide otra vez antes de 10 min.
        llega(ServidorFalso.json(4027, estado.replace("\"rev\":7", "\"rev\":8").replace("}]}}", "}]},\"resultado\":{\"acao\":\"resgatar-todos\",\"ok\":true,\"texto\":\"2 prêmios resgatados\"}}")))
        llega(ServidorFalso.json(4027, estado))
        assertEquals(1, lineas().count { "recogí los premios liberados (2 prêmios resgatados)" in it }, lineas().toString())
        assertEquals(1, enviados(TemporadaDelServidor.CZ_ACAO).count { "\"resgatar-todos\"" in it })
    }

    @Test fun `la sesión pide el estado del evento y recoge lo cumplido`() {
        cazandoCon("EventoA")
        pasar(95)
        assertTrue(enviados(EventoDelJuego.CZ).isEmpty(), "los eventos van después de la Presença (120 s de conexión estable)")
        pasar(30)
        assertEquals(1, enviados(EventoDelJuego.CZ).size)
        assertTrue(org.json.JSONObject(enviados(EventoDelJuego.CZ).single()).similar(org.json.JSONObject("""{"v":1,"acao":"estado"}""")))
        llega(ServidorFalso.json(EventoDelJuego.ZC, eventoActivo))
        assertEquals(4, enviados(EventoDelJuego.CZ).size, enviados(EventoDelJuego.CZ).toString())
        assertTrue(lineas().any { it.contains("Evento: recojo la misión «Abata 50 Porings» del día 2") }, lineas().toString())
        assertTrue(sesion.recogidas.any { it.startsWith("Evento: recojo") })
    }
}
