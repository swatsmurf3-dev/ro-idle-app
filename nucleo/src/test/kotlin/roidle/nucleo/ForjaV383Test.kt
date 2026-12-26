package roidle.nucleo

import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.383 (Angel: «revisa y corrige el refino y la purificación de materiales, que no vaya cuando tenga exactamente las cantidades para hacerlo 1 vez…
 * Agrega una opción para yo poner cuántos minerales mínimo se ocupan para ir»). Iba a la forja con 2 minerales (un intento) o a purificar con 5 brutos;
 * purificar era un viaje y refinar otro; y cada visita, de una sola pieza. Ahora va con el mínimo que eliges (10 de fábrica) y hace todo en un viaje.
 */
class ForjaV383Test {
    private val d = datos
    private val armadura = d.objetos.first { it.equipo?.grupo == "Armor" && it.equipo.refinable && it.equipo.donde == 16 }
    private val botas = d.objetos.first { it.equipo?.grupo == "Armor" && it.equipo.refinable && it.equipo.donde == 64 }

    @Before fun sinTasas() { RefinoServidor.olvidarTasas(); PlanDeRefino.minimoParaIr = 1 }
    @After fun comoEstaba() { RefinoServidor.olvidarTasas(); PlanDeRefino.minimoParaIr = 1 }

    private fun puesta(refino: Int = 0, indice: Int = 1) = EnMochila(indice, armadura.id, 5, 1, 16, refino)
    private fun botas(refino: Int = 0, indice: Int = 2) = EnMochila(indice, botas.id, 5, 1, 64, refino)
    private fun pila(indice: Int, id: Int, n: Int) = EnMochila(indice, id, 3, n, 0, 0)
    private fun reglas(m: List<EnMochila>, reserva: Long = 0, limite: (EnMochila) -> Int = { Int.MAX_VALUE }, evitar: (PlanDeRefino.Paso) -> Boolean = { false }) =
        ReglasDeForja(d, m, limite = limite, reserva = { reserva }, evitar = evitar)
    private fun porque(m: List<EnMochila>, minimo: Int = 10, zeny: Long = 1_000_000, reserva: Long = 0, conBrutos: Boolean = true) =
        assertNotNull(reglas(m, reserva).decidir(m, zeny, minimo, conBrutos)).porque

    // ── Cuándo va ──

    @Test fun `con lo justo para un intento espera a juntar el minimo`() {
        val dos = listOf(puesta(), pila(5, ELUNIUM, 2))
        assertEquals("espera a juntar 10 minerales para ir a la forja: lleva 2 (2 Elunium)", porque(dos))
        // Con el mínimo en 2, como antes.
        assertNull(porque(dos, minimo = 2))
        assertEquals("espera a juntar 10 minerales para ir a la forja: no lleva ninguno", porque(listOf(puesta())))
        assertNull(porque(listOf(puesta(), pila(5, ELUNIUM, 10))))
    }

    @Test fun `los brutos cuentan de a 5 y los de la cuenta como los comunes`() {
        assertEquals("espera a juntar 10 minerales para ir a la forja: lleva 4 (2 Elunium, 10 Elunium Bruto)", porque(listOf(puesta(), pila(5, ELUNIUM, 2), pila(6, ELUNIUM_BRUTO, 10))))
        val justo = listOf(puesta(), pila(5, ELUNIUM, 3), pila(6, ELUNIUM_DE_LA_CUENTA, 5), pila(7, ELUNIUM_BRUTO, 14))
        assertNull(porque(justo))
        // Si la última purificación no salió, los brutos no cuentan todavía (y lo dice).
        assertEquals("espera a juntar 10 minerales para ir a la forja: lleva 8 (3 Elunium, 5 Elunium de la Cuenta); 14 Elunium Bruto sin contar (la última purificación no salió)",
            porque(justo, conBrutos = false))
    }

    @Test fun `no cuentan los minerales que sus piezas no usan`() {
        assertEquals("espera a juntar 10 minerales para ir a la forja: no lleva ninguno", porque(listOf(puesta(), pila(5, ORIDECON, 40), pila(6, 1010, 40))))
    }

    @Test fun `con el zeny para uno o dos intentos tampoco va`() {
        val m = listOf(puesta(4), botas(4), pila(5, ELUNIUM, 40))
        // Cada intento, 2.000 z: sobre la reserva alcanza para 2.
        assertEquals("lleva 40 Elunium, pero el zeny sin tocar su reserva le alcanza para 2 intentos y espera a 5", porque(m, zeny = 55_000, reserva = 50_000))
        assertNull(porque(m, zeny = 60_000, reserva = 50_000))
        // Ni para uno.
        assertEquals("lleva 40 Elunium, pero el zeny no le alcanza sin tocar su reserva", porque(m, zeny = 51_000, reserva = 50_000))
        // Con el mínimo en 2, un intento pagado basta (como antes).
        assertNull(porque(m, minimo = 2, zeny = 52_500, reserva = 50_000))
    }

    @Test fun `si solo le queda un paso por hacer va por ese`() {
        val m = listOf(puesta(3), pila(5, ELUNIUM, 12))
        assertNull(assertNotNull(reglas(m, limite = { 4 }).decidir(m, 1_000_000, 10, true)).porque)
        // Y si no le queda ninguno, no hay nada que decidir.
        assertNull(reglas(m, limite = { 3 }).decidir(m, 1_000_000, 10, true))
    }

    @Test fun `ni la pieza repetida ni la que se intento hace poco cuentan para ir`() {
        val repetida = listOf(puesta(), puesta(indice = 9).copy(puesto = 0), pila(5, ELUNIUM, 40))
        assertNull(reglas(repetida).decidir(repetida, 1_000_000, 10, true))
        assertTrue(PlanDeRefino.repetida(1, repetida))
        val m = listOf(puesta(), pila(5, ELUNIUM, 40))
        assertNull(reglas(m, evitar = { it.itemId == armadura.id }).decidir(m, 1_000_000, 10, true))
    }

    @Test fun `el equipo que se compra para refinarlo cuenta con la forja solo si va a ir`() {
        val m = listOf(pila(5, ELUNIUM, 4), pila(6, ELUNIUM_BRUTO, 10))
        val necesita = mapOf(ELUNIUM to 4)
        assertTrue(PlanDeRefino.alcanza(m, necesita, d))
        PlanDeRefino.minimoParaIr = 10
        assertFalse(PlanDeRefino.alcanza(m, necesita, d), "4 y 10 brutos son 6: la pieza se quedaría en la mochila esperando")
        assertTrue(PlanDeRefino.alcanza(m + pila(7, ELUNIUM_DE_LA_CUENTA, 4), necesita, d))
        // Con un mínimo mayor, los demás esperan en el almacén: en la mochila nunca hay más de 10.
        PlanDeRefino.minimoParaIr = 40
        assertTrue(PlanDeRefino.alcanza(m + pila(7, ELUNIUM_DE_LA_CUENTA, 4), necesita, d)); assertFalse(PlanDeRefino.alcanza(m, necesita, d))
        assertTrue(PlanDeRefino.alcanza(emptyList(), emptyMap(), d), "sin nada que refinar no hace falta ningún mineral")
    }

    // ── Lo que trae de la Kafra ──

    @Test fun `de la Kafra trae para seguir a la forja, primero el puro`() {
        val m = listOf(puesta(4), pila(5, ELUNIUM, 3))
        val r = reglas(m)
        // 41 en el almacén y 3 en la mochila: para 20 intentos quiere 40.
        assertEquals(mapOf(ELUNIUM to 40), r.quiere(m, listOf(pila(1, ELUNIUM, 41)), 10_000_000, 10, true))
        assertEquals(listOf(1 to 37), RefinoDelArmazem.retirar(m, listOf(pila(1, ELUNIUM, 41)), setOf(ELUNIUM), d, Long.MAX_VALUE, mapOf(ELUNIUM to 40)))
        // Con 4 puros y 60 brutos guardados: 3 + 4 + 12 = 19 minerales, para 9 intentos; los puros y los brutos que completan 18.
        val guardado = listOf(pila(1, ELUNIUM, 4), pila(2, ELUNIUM_BRUTO, 60))
        assertEquals(mapOf(ELUNIUM to 18), r.quiere(m, guardado, 10_000_000, 10, true))
        assertEquals(listOf(1 to 4, 2 to 55), RefinoDelArmazem.retirar(m, guardado, setOf(ELUNIUM), d, Long.MAX_VALUE, mapOf(ELUNIUM to 18)))
        // Sin poder purificar, los brutos se quedan: 7 puros. Si va con 6, los de 3 intentos; si va con 10, nada, porque no iría.
        assertEquals(mapOf(ELUNIUM to 6), r.quiere(m, guardado, 10_000_000, 6, false))
        assertEquals(listOf(1 to 4), RefinoDelArmazem.retirar(m, guardado, setOf(ELUNIUM), d, Long.MAX_VALUE, mapOf(ELUNIUM to 6), conBrutos = false))
        assertTrue(r.quiere(m, guardado, 10_000_000, 10, false).isEmpty())
        // Y si con lo de los dos lados no refina nada, nada.
        assertTrue(r.quiere(m, listOf(pila(1, ORIDECON, 50)), 0, 10, true).isEmpty())
    }

    @Test fun `con lo de la Kafra se decide si vale la pena pasar por ella`() {
        val m = listOf(puesta(4), pila(5, ELUNIUM, 3)); val r = reglas(m); val guardado = listOf(pila(1, ELUNIUM, 30))
        assertNotNull(r.decidir(m, 1_000_000, 10, true)!!.porque)
        val (despues, queda) = r.trasLaKafra(m, guardado, 1_000_000, 10, Long.MAX_VALUE, true)
        // 3 y 30 son 33: para 16 intentos, 32.
        assertEquals(32 to 1, PlanDeRefino.minerales(despues, ELUNIUM, d) to PlanDeRefino.minerales(queda, ELUNIUM, d))
        assertNull(r.decidir(despues, 1_000_000, 10, true, queda)!!.porque)
        // Con lugar para el peso de 4, no llega al mínimo.
        val (poco, casiTodo) = r.trasLaKafra(m, guardado, 1_000_000, 10, 4L * d.objeto(ELUNIUM)!!.peso, true)
        assertEquals(7 to 26, PlanDeRefino.minerales(poco, ELUNIUM, d) to PlanDeRefino.minerales(casiTodo, ELUNIUM, d))
        assertNotNull(r.decidir(poco, 1_000_000, 10, true, casiTodo)!!.porque)
    }

    @Test fun `con un minimo que no puede cargar va con los que le caben, si son para varios intentos`() {
        val m = listOf(puesta(4), pila(5, ELUNIUM, 5)); val guardado = listOf(pila(1, ELUNIUM, 120)); val peso = d.objeto(ELUNIUM)!!.peso.toLong()
        fun sale(caben: Int) = assertNotNull(reglas(m).salida(m, 10_000_000, 100, true, guardado, caben * peso, null))
        // Le caben todos: lleva los 100 del mínimo.
        sale(200).let { assertTrue(it.porKafra); assertEquals(100 to 125, it.decision.minerales to it.decision.hay) }
        // Le caben 21: va con 26 de los 125. Al salir de la Kafra se decide igual, con lo que queda en el almacén.
        sale(21).let { assertTrue(it.porKafra); assertNull(it.porque); assertEquals(26 to 125, it.decision.minerales to it.decision.hay) }
        val lleva = listOf(puesta(4), pila(5, ELUNIUM, 26))
        assertTrue(ViajeALaForja(reglas(m), 100).siguiente(lleva, 10_000_000, 0, listOf(pila(1, ELUNIUM, 99))) is ViajeALaForja.Que.Refinar)
        assertEquals("espera a juntar 100 minerales para ir a la forja: lleva 26 (26 Elunium)",
            (ViajeALaForja(reglas(m), 100).siguiente(lleva, 10_000_000, 0) as ViajeALaForja.Que.Volver).motivo)
        // Le caben 10: con 15 todavía no.
        assertEquals("espera a juntar 100 minerales para ir a la forja: lleva 5 (5 Elunium); en el almacén hay 120 Elunium, pero no le caben con lo que lleva", sale(10).porque)
    }

    @Test fun `sale directo, o por la Kafra si asi llega al minimo o hace mas intentos`() {
        val guardado = listOf(pila(1, ELUNIUM, 30))
        fun sale(m: List<EnMochila>, almacen: List<EnMochila> = guardado, peso: Long = 100_000, sinKafra: String? = null, minimo: Int = 10) =
            reglas(m).salida(m, 1_000_000, minimo, true, almacen, peso, sinKafra)
        assertNull(sale(listOf(pila(5, ELUNIUM, 40))), "sin ninguna pieza que refinar no hay nada que decidir")
        // Con 4 en la mochila y 30 en el almacén, los trae de paso.
        val pocos = listOf(puesta(4), pila(5, ELUNIUM, 4))
        assertNotNull(sale(pocos)).let { assertTrue(it.porKafra); assertNull(it.porque); assertEquals(34, it.decision.minerales); assertEquals(34, PlanDeRefino.minerales(it.mochila, ELUNIUM, d)) }
        // Si no puede pasar por ella o no le caben, espera y dice por qué.
        val espera = "espera a juntar 10 minerales para ir a la forja: lleva 4 (4 Elunium)"
        assertEquals("$espera; en el almacén hay 30 Elunium, pero a la Kafra puede volver en 25 min", sale(pocos, sinKafra = "a la Kafra puede volver en 25 min")!!.porque)
        assertEquals("$espera; en el almacén hay 30 Elunium, pero no le caben con lo que lleva", sale(pocos, peso = 0)!!.porque)
        assertEquals(espera, sale(pocos, emptyList())!!.porque)
        // Tampoco con lo de los dos lados: lo que hay en cada uno.
        assertEquals("espera a juntar 40 minerales para ir a la forja: lleva 4 (4 Elunium); en el almacén hay 30 Elunium", sale(pocos, minimo = 40)!!.porque)
        // Con 12 ya alcanza: por la Kafra, que trae para más; directo si ahora no puede pasar por ella o si no hace falta.
        val bastan = listOf(puesta(4), pila(5, ELUNIUM, 12))
        assertTrue(sale(bastan)!!.porKafra)
        assertNotNull(sale(bastan, sinKafra = "apagaste su bot")).let { assertFalse(it.porKafra); assertNull(it.porque); assertEquals(bastan, it.mochila) }
        assertFalse(sale(listOf(puesta(4), pila(5, ELUNIUM, 40)))!!.porKafra, "con 40 ya lleva para los intentos de un viaje")
    }

    @Test fun `si ni con lo del almacen junta el minimo, de la Kafra no saca nada para la forja`() {
        val m = listOf(puesta(4), pila(5, ELUNIUM, 4)); val r = reglas(m)
        fun quiere(guardados: Int, minimo: Int, zeny: Long = 10_000_000) = r.quiere(m, listOf(pila(1, ELUNIUM, guardados)), zeny, minimo, true)
        assertEquals(emptyMap(), quiere(50, 60)); assertEquals(mapOf(ELUNIUM to 60), quiere(56, 60))
        // Tampoco si el zeny no le alcanza.
        assertEquals(emptyMap(), quiere(56, 60, 100))
    }

    @Test fun `la Kafra guarda lo que sobra menos lo que se lleva a la forja en ese viaje`() {
        val m = listOf(puesta(4), pila(5, ELUNIUM, 40), pila(6, ELUNIUM_BRUTO, 70))
        fun sobra(i: Int, quiere: Map<Int, Int> = emptyMap(), con: List<EnMochila> = m) = RefinoDelArmazem.sobrante(con.first { it.indice == i }, con, setOf(ELUNIUM), d, quiere)
        // Como siempre: quedan 10 y 10 de su bruto, también con un mínimo mayor (lo que está en el almacén cuenta igual para ir).
        assertEquals(30 to 60, sobra(5) to sobra(6))
        PlanDeRefino.minimoParaIr = 50
        assertEquals(30 to 60, sobra(5) to sobra(6))
        // Si sigue a la forja, se queda lo que va a gastar: 36 puros, o los 2 que lleva y los brutos que completan 16.
        assertEquals(4, sobra(5, mapOf(ELUNIUM to 36)))
        val pocos = listOf(puesta(4), pila(5, ELUNIUM, 2), pila(6, ELUNIUM_BRUTO, 90))
        assertEquals(80, sobra(6, con = pocos)); assertEquals(20, sobra(6, mapOf(ELUNIUM to 16), pocos))
    }

    // ── El viaje entero, en la sesión ──

    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private var leidos = 0
    private lateinit var srv: ServidorDeForjaFalso

    private fun llega(vararg p: ByteArray) = sesion.alRecibir(red.ultima, p.fold(ByteArray(0)) { a, b -> a + b })
    private fun atender() { while (leidos < red.enviados.size) { val (c, b) = red.enviados[leidos++]; if (c == red.ultima) srv.contesta(b).forEach { llega(it) } } }
    private fun pasar(ms: Long) {
        val fin = reloj + ms
        while (reloj < fin) {
            reloj += 1000
            if (reloj % 10_000 == 0L) llega(ServidorFalso.pingLive())
            // Lo de tarde, un segundo después: cuando la sesión ya vio los minerales y terminó con ese NPC.
            val tarde = srv.quienesTarde()
            sesion.tic(reloj); atender()
            tarde.forEach { llega(srv.despedida(it)) }; atender()
        }
    }
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().map { it.texto }
    private fun hasta(max: Long = 240_000, que: () -> Boolean) { val fin = reloj + max; while (!que() && reloj < fin) pasar(1000); assertTrue(que(), lineas().takeLast(40).joinToString("\n")) }

    /** Un Espadachín cazando en pay_fild04 con la armadura y las botas puestas, conectado hace más de 1 min. */
    private fun entrar(armaduraA: Int = 0, botasA: Int = 0, zeny: Long = 1_000_000) {
        srv = ServidorDeForjaFalso("pay_fild04", zeny)
        srv.mochila += ServidorDeForjaFalso.Pieza(1, armadura.id, 1, 16, armaduraA, true)
        srv.mochila += ServidorDeForjaFalso.Pieza(2, botas.id, 1, 64, botasA, true)
    }

    private fun conectar() {
        sesion.iniciar(Cuenta("cuenta_M", "secreta", ""), ConfigServidor(), reloj)
        aceptarHastaElMapa()
        leidos = red.enviados.size
        llega(srv.listas(), ServidorFalso.parametro(20, srv.zeny), ServidorFalso.parametro(5, 900), ServidorFalso.parametro(6, 1000),
            ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":true}"""))
        pasar(70_000)
        assertNull(sesion.porQueNoVaALaForja())
    }

    private fun aceptarHastaElMapa() {
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Escudo", 40, 1, srv.mapa)), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, srv.mapa + ".gat", "127.0.0.1", 5121)); sesion.alAbrir(red.ultima)
        sesion.datosDelJuego = d
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    private fun viaje(minimo: Int = 10, purifica: Boolean = true, dePaso: Boolean = false) =
        ViajeALaForja(reglas(sesion.mochila.todo()), minimo, purifica, dePaso = dePaso)
    private fun deVuelta() = srv.mapa == "pay_fild04" && srv.bot && !sesion.enMandado
    private fun puestas() = srv.mochila.filter { it.equipo }.map { Triple(it.itemId, it.puesto, it.refino) }

    @Test fun `purifica y refina las dos piezas en un solo viaje`() {
        entrar()
        srv.mochila += listOf(ServidorDeForjaFalso.Pieza(5, ELUNIUM, 6), ServidorDeForjaFalso.Pieza(6, ELUNIUM_BRUTO, 52))
        conectar()
        assertTrue(sesion.irALaForja(viaje()))
        hasta { deVuelta() }
        // 6 y 10 que salen de los brutos: 8 intentos, todos seguros; las dos quedan a +4.
        assertEquals(listOf("Purificar", "Refino", "Refino"), srv.visitas)
        assertEquals(listOf("prontera", "pay_fild04"), srv.viajes, "un viaje de ida y uno de vuelta")
        assertEquals(8, srv.intentos.size)
        assertEquals(listOf(Triple(armadura.id, 16L, 4), Triple(botas.id, 64L, 4)), puestas())
        assertEquals(0 to 2, srv.suelto(ELUNIUM) to srv.suelto(ELUNIUM_BRUTO))
        assertEquals(emptyList(), srv.ignorados, "con el diálogo anterior cerrado")
        assertTrue("Forja: purifiqué e hice 8 intentos en 2 piezas (8 logrados) en un solo viaje; no quedan minerales para otro intento." in lineas(), lineas().joinToString("\n"))
        // Los resultados, una sola vez.
        assertEquals(true, sesion.tomarResultadoDePurificacion())
        val v = assertNotNull(sesion.tomarViajeALaForja()); assertNull(sesion.tomarViajeALaForja())
        assertEquals(8 to 8, v.intentos to v.logrados); assertTrue(v.sinIntentar.isEmpty())
    }

    @Test fun `con el purificador despidiendose tarde igual le habla al refinador`() {
        // Los minerales llegan antes que su despedida: la visita ya terminó y se va con el refinador. Sin contestarle, el juego no deja hablarle a otro.
        entrar()
        srv.mochila += listOf(ServidorDeForjaFalso.Pieza(5, ELUNIUM, 6), ServidorDeForjaFalso.Pieza(6, ELUNIUM_BRUTO, 20))
        srv.despedidaTarde = true
        conectar()
        assertTrue(sesion.irALaForja(viaje())); hasta { deVuelta() }
        assertEquals(emptyList(), srv.ignorados); assertEquals(5, srv.intentos.size)
        assertEquals(listOf("prontera", "pay_fild04"), srv.viajes)
    }

    @Test fun `el refino por igual pasa de una pieza a otra sin volver al mapa`() {
        // Antes: con las dos a +4, un intento a una y vuelta al mapa; a los 10 min, uno a la otra.
        entrar(4, 4)
        srv.mochila += ServidorDeForjaFalso.Pieza(5, ELUNIUM, 12)
        srv.suerte = { de -> if (srv.intentos.size % 3 == 1) de - 1 else de + 1 }
        conectar()
        assertTrue(sesion.irALaForja(viaje()))
        hasta { deVuelta() }
        assertEquals(6, srv.intentos.size); assertEquals(0, srv.suelto(ELUNIUM))
        assertEquals(setOf(armadura.id, botas.id), srv.intentos.map { it.first }.toSet())
        assertEquals(listOf("prontera", "pay_fild04"), srv.viajes)
        assertTrue(srv.visitas.size > 1 && srv.visitas.all { it == "Refino" }, srv.visitas.toString())
        assertTrue(puestas().all { it.second != 0L })
    }

    @Test fun `pasa por la Kafra, trae los minerales y sigue a la forja`() {
        entrar(4, 5)
        srv.mochila += listOf(ServidorDeForjaFalso.Pieza(5, ELUNIUM, 2), ServidorDeForjaFalso.Pieza(8, 909, 30))
        srv.almacen += listOf(ServidorDeForjaFalso.Pieza(1, ELUNIUM, 9), ServidorDeForjaFalso.Pieza(2, ELUNIUM_BRUTO, 25))
        conectar()
        assertFalse(sesion.irALaForja(viaje()), "con 2 no va")
        val r = reglas(sesion.mochila.todo())
        val guardado = srv.almacen.map { pila(it.indice, it.itemId, it.cantidad) }
        val quiere = r.quiere(sesion.mochila.todo(), guardado, srv.zeny, 10, true)
        assertEquals(mapOf(ELUNIUM to 16), quiere)
        val m = MandadoDeArmazem("pay_fild04", guardarDe = { mo -> mo.filter { it.itemId == 909 }.map { it.indice to it.cantidad } },
            retirarDe = { mo, arm -> RefinoDelArmazem.retirar(mo, arm, quiere.keys, d, Long.MAX_VALUE, quiere) })
        assertTrue(sesion.iniciarArmazem(m, viaje()))
        hasta { deVuelta() }
        assertEquals("Kafra" to "Purificar", srv.visitas[0] to srv.visitas[1])
        assertEquals(listOf("prontera", "pay_fild04"), srv.viajes)
        assertEquals(30 to 0, srv.guardado(909) to srv.guardado(ELUNIUM))
        assertEquals(8, srv.intentos.size); assertEquals(emptyList(), srv.ignorados)
        assertTrue(assertNotNull(sesion.tomarResultadoDelArmazem()).abrio)
    }

    @Test fun `si en la Kafra hay menos de lo que se vio vuelve sin ir a la forja y lo dice`() {
        entrar()
        srv.mochila += ServidorDeForjaFalso.Pieza(5, ELUNIUM, 2); srv.almacen += ServidorDeForjaFalso.Pieza(1, ELUNIUM, 3)
        conectar()
        fun visita(dePaso: Boolean) = sesion.iniciarArmazem(MandadoDeArmazem("pay_fild04", guardarDe = { emptyList() },
            retirarDe = { mo, arm -> RefinoDelArmazem.retirar(mo, arm, setOf(ELUNIUM), d, Long.MAX_VALUE) }), viaje(dePaso = dePaso))
        assertTrue(visita(false)); hasta { deVuelta() }
        assertEquals(listOf("Kafra"), srv.visitas); assertEquals(0, srv.intentos.size); assertEquals(5, srv.suelto(ELUNIUM))
        val dice = "Forja: espera a juntar 10 minerales para ir a la forja: lleva 5 (5 Elunium)."
        assertEquals(1, lineas().count { it == dice }, lineas().joinToString("\n"))
        // La que fue por el peso de la mochila no dice nada.
        pasar(5_000); assertTrue(visita(true)); hasta { deVuelta() }
        assertEquals(1, lineas().count { it.startsWith("Forja: ") })
    }

    @Test fun `si purificar no sale refina con los puros que tiene`() {
        entrar()
        srv.mochila += listOf(ServidorDeForjaFalso.Pieza(5, ELUNIUM, 8), ServidorDeForjaFalso.Pieza(6, ELUNIUM_BRUTO, 10))
        srv.purifica = false
        conectar()
        assertTrue(sesion.irALaForja(viaje())); hasta { deVuelta() }
        assertEquals(4, srv.intentos.size); assertEquals(10, srv.suelto(ELUNIUM_BRUTO))
        assertEquals(1, srv.visitas.count { it == "Purificar" }, "no insiste en el mismo viaje")
        assertEquals(false, sesion.tomarResultadoDePurificacion())
        assertTrue(lineas().any { it.startsWith("Forja: hice 4 intentos en 1 pieza (4 logrados) en un solo viaje; ") }, lineas().joinToString("\n"))
    }

    @Test fun `si la forja no se abre prueba dos veces y espera por todas las piezas`() {
        entrar(4, 4)
        srv.mochila += ServidorDeForjaFalso.Pieza(5, ELUNIUM, 20); srv.forjaAbre = false
        conectar()
        assertTrue(sesion.irALaForja(viaje())); hasta { deVuelta() }
        assertEquals(listOf("Refino", "Refino"), srv.visitas); assertEquals(0, srv.intentos.size)
        val v = assertNotNull(sesion.tomarViajeALaForja())
        assertEquals("la forja no se abrió", v.motivo)
        assertEquals(setOf(armadura.id to 4, botas.id to 4), v.sinIntentar.toSet())
    }

    @Test fun `si no llega a Prontera sigue cazando y espera por todas las piezas`() {
        entrar(4, 4)
        srv.mochila += ServidorDeForjaFalso.Pieza(5, ELUNIUM, 20); srv.dejaIr = false
        conectar()
        assertTrue(sesion.irALaForja(viaje())); hasta { deVuelta() }
        assertEquals(emptyList(), srv.visitas)
        val v = assertNotNull(sesion.tomarViajeALaForja())
        assertEquals("no llegó a Prontera", v.motivo)
        assertEquals(setOf(armadura.id to 4, botas.id to 4), v.sinIntentar.toSet())
        assertTrue("Forja: no llegó a Prontera." in lineas(), lineas().takeLast(12).joinToString("\n"))
    }

    @Test fun `mientras dura el viaje se sabe, y si la detienes no queda a medias`() {
        entrar(4, 4)
        srv.mochila += ServidorDeForjaFalso.Pieza(5, ELUNIUM, 20)
        conectar()
        assertFalse(sesion.enViajeALaForja)
        assertTrue(sesion.irALaForja(viaje())); assertTrue(sesion.enViajeALaForja)
        hasta { deVuelta() }
        assertFalse(sesion.enViajeALaForja); assertNotNull(sesion.tomarViajeALaForja())
        // Otro, y se detiene en mitad: al volver a conectarla no sigue ni cuenta nada de ese viaje.
        srv.mochila += ServidorDeForjaFalso.Pieza(20, ELUNIUM, 20); llega(srv.listas()); pasar(5_000)
        assertTrue(sesion.irALaForja(viaje())); hasta { srv.mapa == "prontera" }
        assertTrue(sesion.enViajeALaForja)
        sesion.detener()
        assertFalse(sesion.enViajeALaForja); assertNull(sesion.tomarViajeALaForja())
    }

    @Test fun `si se corta la conexion se pone la pieza y vuelve a cazar sin seguir el viaje`() {
        entrar(4, 4)
        srv.mochila += ServidorDeForjaFalso.Pieza(5, ELUNIUM, 40)
        conectar()
        assertTrue(sesion.irALaForja(viaje()))
        hasta { srv.intentos.size == 1 }
        val hechos = srv.intentos.size; val abiertas = red.abiertas.size
        // Se corta en mitad del viaje; el servidor la deja en Prontera, con la pieza como haya quedado.
        srv.cortada()
        sesion.alCerrar(red.ultima, 1006, "se cayó la red")
        assertTrue(lineas().any { it.startsWith("Forja: hice ") && it.endsWith("en un solo viaje; se cortó la conexión.") }, lineas().takeLast(12).joinToString("\n"))
        while (red.abiertas.size == abiertas) { reloj += 1000; sesion.tic(reloj) }
        aceptarHastaElMapa(); leidos = red.enviados.size
        llega(srv.listas(), ServidorFalso.parametro(20, srv.zeny), ServidorFalso.parametro(5, 900), ServidorFalso.parametro(6, 1000),
            ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":false}"""))
        hasta { deVuelta() }
        assertTrue(puestas().all { it.second != 0L }, puestas().toString())
        assertEquals(hechos, srv.intentos.size, "no siguió refinando en la otra conexión")
        assertNotNull(sesion.tomarViajeALaForja())
    }

    @Test fun `un viaje largo se parte y lo demas queda para el siguiente`() {
        val m = listOf(puesta(4), pila(5, ELUNIUM, 40)); val v = ViajeALaForja(reglas(m), 10)
        assertTrue(v.siguiente(m, 1_000_000, 0) is ViajeALaForja.Que.Refinar)
        assertTrue(v.siguiente(m, 1_000_000, ViajeALaForja.TIEMPO_MAX_MS - 1) is ViajeALaForja.Que.Refinar)
        assertEquals("lleva 6 min en la forja y lo demás queda para el próximo viaje", (v.siguiente(m, 1_000_000, ViajeALaForja.TIEMPO_MAX_MS) as ViajeALaForja.Que.Volver).motivo)
    }

    private companion object {
        const val ORIDECON = 984; const val ELUNIUM = 985; const val ELUNIUM_BRUTO = 757; const val ELUNIUM_DE_LA_CUENTA = 9000125
        val datos by lazy { DatosDelJuego.delRecurso() }
    }
}
