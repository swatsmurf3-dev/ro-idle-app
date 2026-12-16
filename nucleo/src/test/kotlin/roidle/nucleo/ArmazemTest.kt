package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El armazém de la Kafra (v1.207): el menú, el pedido en lote, la visita entera y lo que la sesión hace con sus paquetes. */
class ArmazemTest {
    @Test fun laOpcionDelArmazemDeLaCuentaYNuncaLaDeLaFamilia() {
        assertEquals(2, LoteDelArmazem.opcionArmazem("Salvar:Usar o Armazém:Teleporte:Curar (100z):Cancelar"))
        assertEquals(1, LoteDelArmazem.opcionArmazem("Usar o Armazém:Armazém da Família:Cancelar"))
        assertEquals(2, LoteDelArmazem.opcionArmazem("Salvar:Armazém (40 z)\u0000"))
        assertNull(LoteDelArmazem.opcionArmazem("Salvar:Teleporte:Cancelar"))
        assertNull(LoteDelArmazem.opcionArmazem("Armazém da Família:Cancelar"))
        // Dos que dicen armazém y ninguna «usar»: no se adivina.
        assertNull(LoteDelArmazem.opcionArmazem("Armazém:Armazém pessoal"))
    }

    @Test fun laRespuestaDelLoteLlegaALaSesionYNoSeSaltaComoExtension() {
        // Con la tabla de antes (hasta el 4127) el 4133 salía como «extensión» y la visita nunca veía una respuesta.
        val f = Fragmentador(TablaDeTamanos.delRecurso())
        val out = f.alimentar(Armar.json(LoteDelArmazem.ZC, """{"v":1,"tipo":"resultado","pedido":1,"feitos":2}"""))
        val p = out.single()
        assertTrue(p is Fragmento.Paquete, "llegó como $p")
        assertEquals(LoteDelArmazem.ZC, p.id)
        assertEquals(2, (LoteDelArmazem.leer(Leer.json(p)) as LoteDelArmazem.Respuesta.Resultado).feitos)
    }

    @Test fun elPedidoEnLoteComoLaVentanaDelJuego() {
        val b = LoteDelArmazem.pedir("guardar", 3, listOf(5 to 12, 9 to 1))
        val r = Lector(b)
        assertEquals(4132, r.u16()); assertEquals(b.size, r.u16())
        val j = JSONObject(String(b, 4, b.size - 4, Charsets.UTF_8))
        assertEquals(1, j.getInt("v")); assertEquals("guardar", j.getString("acao")); assertEquals(3, j.getInt("pedido"))
        assertEquals("[[5,12],[9,1]]", j.getJSONArray("itens").toString())
        assertEquals("""{"v":1,"acao":"motivos"}""", String(LoteDelArmazem.motivos(), 4, LoteDelArmazem.motivos().size - 4, Charsets.UTF_8))

        val m = LoteDelArmazem.leer("""{"v":1,"tipo":"motivos","mochila":[{"i":7,"m":"Preso ao personagem","f":"Esse item não entra."}],"armazem":[],"teto":15}""")
        assertEquals(LoteDelArmazem.Respuesta.Motivos(mapOf(7 to "Preso ao personagem"), emptyMap(), 15), m)
        val res = LoteDelArmazem.leer("""{"v":1,"tipo":"resultado","pedido":4,"feitos":2,"recusados":[{"i":9,"c":"cheio","m":"Armazém cheio","f":"Não cabe."}]}""")
        assertEquals(LoteDelArmazem.Respuesta.Resultado(4, false, 2, listOf(LoteDelArmazem.Recusa(9, "cheio", "Armazém cheio", "Não cabe."))), res)
        assertEquals(true, (LoteDelArmazem.leer("""{"v":1,"tipo":"resultado","pedido":4,"ocupado":true}""") as LoteDelArmazem.Respuesta.Resultado).ocupado)
        assertNull(LoteDelArmazem.leer("""{"v":2,"tipo":"motivos"}"""))
        assertNull(LoteDelArmazem.leer("no es json"))
    }

    private class Manos : ManosDelMandado {
        override var ahora = 1_000L
        override var mapaActual = "pay_fild04"
        override var posicion: Pair<Int, Int>? = 161 to 193
        override val zeny = 50_000L
        val bolsa = Mochila()
        val enviados = ArrayList<ByteArray>()
        var regreso: String? = null
        var apagados = 0
        val lineas = ArrayList<String>()
        // El refinador está a 3 casillas de la Kafra de la plaza: nunca se le habla a él.
        val gente = arrayListOf(Entidad(123L, 6, "Hollgrehenn", 163, 193), Entidad(77L, 6, "Funcionária Kafra", 160, 192))
        override fun entidades() = gente
        override fun mochila() = bolsa
        override fun enviar(b: ByteArray) { enviados += b }
        override fun viajar(mapa: String) { mapaActual = mapa }
        override fun apagarBot() { apagados++ }
        override fun volverACazar(mapa: String, config: JSONObject?) { regreso = mapa }
        override fun linea(t: String) { lineas += t }
        fun ids() = enviados.map { Lector(it).u16() }
        fun lotes() = enviados.filter { Lector(it).u16() == 4132 }.map { JSONObject(String(it, 4, it.size - 4, Charsets.UTF_8)) }
    }

    /** Hasta el armazém abierto con los motivos pedidos. */
    private fun abrir(m: Manos, a: MandadoDeArmazem, armazem: () -> List<EnMochila> = { emptyList() }) {
        a.tic(m, true, armazem)
        assertEquals(1, m.apagados)
        a.tic(m, false, armazem)                       // bot apagado: viaja
        assertEquals("prontera", m.mapaActual)
        a.tic(m, false, armazem)                       // llegó: busca a la Kafra
        a.tic(m, false, armazem)                       // está a 1 casilla: le habla
        assertEquals(MandadoDeArmazem.Fase.MENU, a.fase)
        val hablar = m.enviados.last { Lector(it).u16() == TiendaPaquetes.CZ_CONTACTNPC }
        assertEquals(77L, Lector(hablar).also { it.u16() }.u32())
        a.siguiente(m, 77L)
        assertEquals(185, m.ids().last())
        a.menu(m, 77L, "Salvar:Usar o Armazém:Teleporte:Cancelar")
        val eleccion = Lector(m.enviados.last()); assertEquals(184, eleccion.u16()); assertEquals(77L, eleccion.u32()); assertEquals(2, eleccion.u8())
        assertEquals(MandadoDeArmazem.Fase.ABRIR, a.fase)
        a.abierto(m, 10, 600)
        assertEquals(MandadoDeArmazem.Fase.MOTIVOS, a.fase)
        assertEquals("motivos", m.lotes().last().getString("acao"))
    }

    @Test fun guardaEnPedazosSinLoQueNoEntraRetiraYVuelveACazar() {
        val m = Manos()
        m.bolsa.poner(listOf(EnMochila(2, 985, 3, 30, 0, 0), EnMochila(3, 7005, 3, 40, 0, 0), EnMochila(4, 2302, 4, 1, 0, 0),
            EnMochila(5, 909, 3, 10, 0, 0), EnMochila(9, 9000124, 3, 5, 0, 0)))
        val enElArmazem = listOf(EnMochila(1, 984, 3, 50, 0, 0))
        val a = MandadoDeArmazem("pay_fild04",
            guardarDe = { mo -> mo.filter { it.itemId != 985 }.map { it.indice to it.cantidad } + (2 to 20) },
            retirarDe = { _, arm -> arm.filter { it.itemId == 984 }.map { it.indice to 10 } },
            nombreDe = { if (it == 909) "Jellopy" else "objeto $it" })
        abrir(m, a) { enElArmazem }
        // El índice 9 (de la cuenta) no entra: no se pide. De a 2 por pedido (lo que dijo el servidor).
        a.respuesta(m, LoteDelArmazem.Respuesta.Motivos(mapOf(9 to "Preso ao personagem"), emptyMap(), 2))
        assertEquals(MandadoDeArmazem.Fase.GUARDAR, a.fase)
        val p1 = m.lotes().last()
        assertEquals("guardar", p1.getString("acao")); assertEquals("[[3,40],[4,1]]", p1.getJSONArray("itens").toString())
        // Una respuesta de otro pedido no cuenta.
        a.respuesta(m, LoteDelArmazem.Respuesta.Resultado(p1.getInt("pedido") + 7, false, 2, emptyList()))
        assertEquals(p1.getInt("pedido"), m.lotes().last().getInt("pedido"))
        a.respuesta(m, LoteDelArmazem.Respuesta.Resultado(p1.getInt("pedido"), false, 2, emptyList()))
        val p2 = m.lotes().last()
        assertEquals("[[5,10],[2,20]]", p2.getJSONArray("itens").toString())
        a.respuesta(m, LoteDelArmazem.Respuesta.Resultado(p2.getInt("pedido"), false, 1, listOf(LoteDelArmazem.Recusa(5, "", "Travado", ""))))
        // Retira del armazém con su índice.
        assertEquals(MandadoDeArmazem.Fase.RETIRAR, a.fase)
        val p3 = m.lotes().last()
        assertEquals("retirar", p3.getString("acao")); assertEquals("[[1,10]]", p3.getJSONArray("itens").toString())
        a.respuesta(m, LoteDelArmazem.Respuesta.Resultado(p3.getInt("pedido"), false, 1, emptyList()))
        // Cierra el armazém y el diálogo; al cerrarse, vuelve a cazar.
        assertEquals(MandadoDeArmazem.Fase.CERRAR, a.fase)
        assertTrue(Id.CZ_CLOSE_STORE in m.ids())
        assertNull(m.regreso)
        a.cerradoElArmazem(m)
        assertTrue(a.terminado); assertEquals("pay_fild04", m.regreso)
        // Ya cerrado, sigue diciendo que se abrió: lo visto adentro vale para la próxima visita.
        assertTrue(a.abrio)
        assertEquals(3, a.guardados); assertEquals(1, a.retirados)
        assertEquals(listOf("Jellopy: Travado"), a.recusados)
        assertTrue(m.lineas.last().startsWith("Almacén: listo (guardé 3; retiré 1; no pudieron: Jellopy: Travado)"), m.lineas.last())
        // v1.211: lo que el servidor no deja guardar (por sus motivos y por su respuesta), para que la app no vuelva por eso.
        assertEquals(setOf(9000124, 909), a.noGuardables)
    }

    @Test fun ocupadoRepiteElMismoPedazoYNuncaRepiteUnoSinRespuesta() {
        val m = Manos()
        m.bolsa.poner(listOf(EnMochila(3, 7005, 3, 40, 0, 0)))
        val a = MandadoDeArmazem("pay_fild04", guardarDe = { mo -> mo.map { it.indice to it.cantidad } })
        abrir(m, a)
        a.respuesta(m, LoteDelArmazem.Respuesta.Motivos(emptyMap(), emptyMap(), 20))
        val pedido = m.lotes().last().getInt("pedido")
        a.respuesta(m, LoteDelArmazem.Respuesta.Resultado(pedido, true, 0, emptyList()))
        val antes = m.lotes().size
        m.ahora += 200; a.tic(m, false) { emptyList() }
        assertEquals(antes, m.lotes().size)
        m.ahora += 300; a.tic(m, false) { emptyList() }
        assertEquals(antes + 1, m.lotes().size)
        assertEquals("[[3,40]]", m.lotes().last().getJSONArray("itens").toString())
        // Este no responde: a los 10 s cierra sin repetirlo.
        m.ahora += 10_001; a.tic(m, false) { emptyList() }
        assertTrue(a.terminado)
        assertEquals(antes + 1, m.lotes().size)
        assertTrue(Id.CZ_CLOSE_STORE in m.ids())
        assertEquals("pay_fild04", m.regreso)
        assertTrue("no lo repito" in a.motivo)
    }

    @Test fun sinOpcionDeArmazemONadaQueGuardarNoAbreNiGuarda() {
        val m = Manos()
        val a = MandadoDeArmazem("pay_fild04", guardarDe = { emptyList() })
        a.tic(m, true) { emptyList() }; a.tic(m, false) { emptyList() }; a.tic(m, false) { emptyList() }; a.tic(m, false) { emptyList() }
        a.menu(m, 77L, "Salvar:Teleporte:Cancelar")
        assertTrue(a.terminado); assertFalse(a.abrio)
        assertTrue(Id.CZ_CLOSE_STORE !in m.ids())
        // Sin la opción del armazém no elige nada: cancela el menú (255) como el cliente, no lo cierra (v1.211).
        assertEquals(TiendaPaquetes.CZ_CHOOSE_MENU, m.ids().last())
        assertEquals(255, m.enviados.last()[6].toInt() and 0xff)
        assertTrue(TiendaPaquetes.CZ_CLOSE_DIALOG !in m.ids())

        // Abre, pero no hay nada que guardar ni retirar: cierra enseguida.
        val m2 = Manos()
        val b = MandadoDeArmazem("pay_fild04", guardarDe = { emptyList() })
        abrir(m2, b)
        b.respuesta(m2, LoteDelArmazem.Respuesta.Motivos(emptyMap(), emptyMap(), 20))
        assertEquals(MandadoDeArmazem.Fase.CERRAR, b.fase)
        assertEquals(1, m2.lotes().size)
        m2.ahora += 5_001; b.tic(m2, false) { emptyList() }
        assertTrue(b.terminado); assertEquals("pay_fild04", m2.regreso)
    }

    @Test fun laSesionLlevaElArmazemAparteDeLaMochila() {
        val red = RedFalsa(); val ev = ArrayList<Evento>()
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), 1_000_000); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Spacing", 25, 1, "prontera")), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "prontera.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        fun normal(tipo: Int, vararg o: Triple<Int, Int, Int>): ByteArray {
            val e = Escritor(1 + 34 * o.size).u8(tipo)
            o.forEach { (i, id, n) -> e.u16(i).u32(id.toLong()).u8(3).u16(n).u32(0).u32(0).u32(0).u32(0).u32(0).u32(0).u8(0) }
            return ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_NORMAL, e.bytes())
        }
        llega(normal(0, Triple(2, 985, 30), Triple(3, 909, 10)))
        assertEquals(30, s.mochila.cantidad(985))
        // Se abre el armazém: su lista (invType 2) no entra a la mochila.
        llega(ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_SET, Escritor(25).u8(2).cadena("Armazém", 24).bytes()),
            normal(2, Triple(1, 984, 50), Triple(2, 985, 5)),
            ServidorFalso.fijo(Id.ZC_NOTIFY_STOREITEM_COUNTINFO, Escritor(4).u16(2).u16(600).bytes()))
        assertEquals(30, s.mochila.cantidad(985)); assertEquals(0, s.mochila.cantidad(984))
        assertTrue(s.armazem.abierto)
        assertEquals(mapOf(984 to 50, 985 to 5), s.armazem.resumen())
        // Entra lo guardado (0x0b44) y sale lo retirado (0x00f6).
        val entra = Escritor(56).u16(2).u32(20).u32(985).u8(3).u8(1).u8(0)
        repeat(4) { entra.u32(0) }; repeat(5) { entra.u16(0).u16(0).u8(0) }; entra.u8(0).u8(0)
        llega(ServidorFalso.fijo(Id.ZC_ADD_ITEM_TO_STORE4, entra.bytes()),
            ServidorFalso.fijo(Id.ZC_DELETE_ITEM_FROM_STORE, Escritor(6).u16(1).u32(10).bytes()))
        assertEquals(mapOf(984 to 40, 985 to 25), s.armazem.resumen())
        // v1.211: con el armazém abierto el conteo vuelve a llegar al guardar en un lugar nuevo (0x0b44 y luego 0x00f2) y al vaciar uno
        // (0x00f2 antes del 0x00f6), como en rAthena. Antes cada conteo vaciaba la copia de la app.
        val nueva = Escritor(56).u16(3).u32(1).u32(2301).u8(4).u8(1).u8(0)
        repeat(4) { nueva.u32(0) }; repeat(5) { nueva.u16(0).u16(0).u8(0) }; nueva.u8(0).u8(0)
        llega(ServidorFalso.fijo(Id.ZC_ADD_ITEM_TO_STORE4, nueva.bytes()),
            ServidorFalso.fijo(Id.ZC_NOTIFY_STOREITEM_COUNTINFO, Escritor(4).u16(3).u16(600).bytes()))
        assertEquals(mapOf(984 to 40, 985 to 25, 2301 to 1), s.armazem.resumen())
        llega(ServidorFalso.fijo(Id.ZC_NOTIFY_STOREITEM_COUNTINFO, Escritor(4).u16(2).u16(600).bytes()),
            ServidorFalso.fijo(Id.ZC_DELETE_ITEM_FROM_STORE, Escritor(6).u16(1).u32(40).bytes()))
        assertEquals(mapOf(985 to 25, 2301 to 1), s.armazem.resumen())
        assertEquals(2, s.armazem.ocupados)
        llega(ServidorFalso.fijo(Id.ZC_CLOSE_STORE, ByteArray(0)))
        assertFalse(s.armazem.abierto)
        assertNotNull(s.armazem.vistoEn.takeIf { it > 0 })
        // Al abrirlo otra vez llega la lista entera: esa manda.
        llega(ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_SET, Escritor(25).u8(2).cadena("Armazém", 24).bytes()),
            normal(2, Triple(2, 985, 25)),
            ServidorFalso.fijo(Id.ZC_NOTIFY_STOREITEM_COUNTINFO, Escritor(4).u16(1).u16(600).bytes()))
        assertEquals(mapOf(985 to 25), s.armazem.resumen())
    }

    // ── El refino entre la mochila y el armazém ──────────────────────────────────────────────────

    private val datos by lazy { DatosDelJuego.delRecurso() }
    private val armadura by lazy { datos.objetos.first { it.equipo?.grupo == "Armor" && it.equipo.refinable && it.equipo.donde == 16 } }
    private fun puesta(refino: Int = 4) = EnMochila(1, armadura.id, 4, 1, 16, refino)
    private fun pila(indice: Int, id: Int, cantidad: Int) = EnMochila(indice, id, 3, cantidad, 0, 0)

    @Test fun laForjaUsaElMaterialDelSiguientePasoDeLoPuesto() {
        assertEquals(setOf(985), RefinoDelArmazem.enUso(listOf(puesta(4)), datos))
        // En el tope del juego, con su límite alcanzado o sin ponérsela, no usa nada.
        assertTrue(RefinoDelArmazem.enUso(listOf(puesta(10)), datos).isEmpty())
        assertTrue(RefinoDelArmazem.enUso(listOf(puesta(4)), datos) { 4 }.isEmpty())
        assertTrue(RefinoDelArmazem.enUso(listOf(puesta(4).copy(puesto = 0)), datos).isEmpty())
    }

    @Test fun enLaMochilaQuedanDiezDeLoQueUsaLaForjaYLoDemasVaAlArmazem() {
        val mochila = listOf(puesta(), pila(2, 985, 7), pila(5, 985, 8), pila(6, 757, 23), pila(7, 984, 4), pila(8, 756, 6))
        val usa = setOf(985)
        fun sobra(indice: Int, m: List<EnMochila> = mochila) = RefinoDelArmazem.sobrante(m.first { it.indice == indice }, m, usa, datos)
        // Elunium: 15 en dos pilas; quedan 10 (los 7 de la primera y 3 de la segunda).
        assertEquals(0, sobra(2)); assertEquals(5, sobra(5))
        // Su mineral bruto: quedan 10 para Dietrich.
        assertEquals(13, sobra(6))
        // Lo que la forja no usa (el Oridecon y su mineral, con la armadura puesta), entero.
        assertEquals(4, sobra(7)); assertEquals(6, sobra(8))
        // El Elunium de la cuenta cuenta en lo que se deja (la forja lo gasta primero).
        val conCuenta = mochila + pila(9, 9000125, 4)
        assertEquals(1, sobra(2, conCuenta)); assertEquals(8, sobra(5, conCuenta))
    }

    @Test fun retiraLoQueLeFaltaALaForjaPrimeroElPuroYSinPasarDelPeso() {
        val armazem = listOf(pila(1, 985, 5), pila(4, 757, 40), pila(7, 984, 20))
        val mochila = listOf(puesta(), pila(2, 985, 3))
        // 3 + 5 puros no llegan a 10: también 10 brutos (Dietrich los purifica). El Oridecon no lo usa: se queda.
        assertEquals(listOf(1 to 5, 4 to 10), RefinoDelArmazem.retirar(mochila, armazem, setOf(985), datos, Long.MAX_VALUE))
        // Con lugar para 7 (pesan 20 cada uno): los 5 puros y 2 brutos.
        assertEquals(listOf(1 to 5, 4 to 2), RefinoDelArmazem.retirar(mochila, armazem, setOf(985), datos, 200L * 7))
        // Con 10 en la mochila, nada.
        assertTrue(RefinoDelArmazem.retirar(listOf(puesta(), pila(2, 985, 12)), armazem, setOf(985), datos, Long.MAX_VALUE).isEmpty())
        // Lo que vio en la última visita dice si vale la pena volver por lo que falta.
        assertTrue(RefinoDelArmazem.tieneLoQueFalta(mapOf(757 to 40), setOf(985), datos))
        assertFalse(RefinoDelArmazem.tieneLoQueFalta(mapOf(984 to 20), setOf(985), datos))
    }
}
