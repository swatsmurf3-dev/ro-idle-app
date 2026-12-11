package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TiendaTest {
    private val tienda = Tienda("shop-11", "Maestro de los Consumibles", "Mestre dos Consumíveis", "prontera", 156, 195, mapOf(501 to 15))

    private fun entidad(gid: Long, nombre: String, x: Int, y: Int): ByteArray {
        val e = Escritor(104).u8(6).u32(gid).u32(0)
        repeat(59 - 9) { e.u8(0) }
        TiendaPaquetes.escribirPos(e, x, y)
        e.u8(0).u8(0).u8(0).u16(0).u16(0).u32(0).u32(0).u8(0).u16(0).cadena(nombre, 24)
        return ServidorFalso.variable(TiendaPaquetes.ZC_NOTIFY_STANDENTRY11, e.bytes())
    }

    @Test
    fun `lee posición y nombre de un NPC del mapa`() {
        val f = Fragmentador(TablaDeTamanos.delRecurso()).alimentar(entidad(110, "Mestre dos Consumíveis", 156, 195)).single() as Fragmento.Paquete
        val e = TiendaPaquetes.entidad(f)
        assertEquals(Entidad(110, 6, "Mestre dos Consumíveis", 156, 195), e)
        val r = Lector(TiendaPaquetes.mover(150, 190), 2)
        assertEquals(150 to 190, TiendaPaquetes.leerPos(r))
    }

    @Test
    fun `viaja, camina, vende lo permitido, compra pociones y vuelve a cazar`() {
        val red = RedFalsa(); val ev = ArrayList<Evento>(); var reloj = 1_000_000L
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; s.tic(reloj) } }
        // entrar al mapa de caza
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), reloj); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Spacing", 25, 1, "pay_fild04")), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "pay_fild04.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3(), ServidorFalso.parametro(20, 1000))
        llega(EquipoTest.normal(5, 909, 30), EquipoTest.normal(6, 4006, 1), EquipoTest.normal(7, 501, 2))

        val m = MandadoDeTienda(tienda, venderEsto = { it.itemId == 909 }, comprar = listOf(501 to 40), topeDeGasto = 500, volverA = "pay_fild04", configAlVolver = null)
        assertTrue(s.irDeCompras(m))
        assertTrue(s.enMandado)
        // v1.200: con un mandado en curso no empieza otro y lo dice (antes no avisaba y la compra de equipo quedaba «en curso» para siempre).
        kotlin.test.assertFalse(s.irDeCompras(MandadoDeTienda(tienda, venderEsto = { false }, comprar = emptyList(), topeDeGasto = 0, volverA = null, configAlVolver = null)))
        val viaje = red.enviados.map { it.second }.last { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }
        assertEquals("prontera", Lector(viaje, 2).cadena(16))
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 180), entidad(110, "Mestre dos Consumíveis", 156, 195))
        pasar(3000)
        val mov = red.enviados.map { it.second }.last { Lector(it).u16() == TiendaPaquetes.CZ_REQUEST_MOVE2 }
        val destino = TiendaPaquetes.leerPos(Lector(mov, 2))
        assertTrue(destino.second > 180) // hacia el NPC
        // el servidor confirma el paso y lo deja al lado del NPC
        llega(ServidorFalso.fijo(TiendaPaquetes.ZC_STOPMOVE, Escritor(8).u32(2000001).u16(155).u16(191).bytes()))
        pasar(1000)
        assertEquals(TiendaPaquetes.CZ_CONTACTNPC, Lector(red.ultimoEnviado()).u16())
        llega(ServidorFalso.fijo(TiendaPaquetes.ZC_SELECT_DEALTYPE, Escritor(4).u32(110).bytes()))
        assertEquals(1, Lector(red.ultimoEnviado(), 6).u8()) // vender
        llega(ServidorFalso.variable(TiendaPaquetes.ZC_PC_SELL_ITEMLIST, Escritor(30).u16(5).u32(3).u32(3).u16(6).u32(10).u32(10).u16(7).u32(7).u32(7).bytes()))
        val venta = red.ultimoEnviado()
        assertEquals(TiendaPaquetes.CZ_PC_SELL_ITEMLIST, Lector(venta).u16()); assertEquals(8, venta.size) // solo el Jellopy
        assertEquals(5, Lector(venta, 4).u16()); assertEquals(30, Lector(venta, 6).u16())
        // La misma lista retransmitida no debe volver a vender.
        val ventas = red.enviados.count { Lector(it.second).u16() == TiendaPaquetes.CZ_PC_SELL_ITEMLIST }
        llega(ServidorFalso.variable(TiendaPaquetes.ZC_PC_SELL_ITEMLIST, Escritor(10).u16(5).u32(3).u32(3).bytes()))
        assertEquals(ventas,red.enviados.count { Lector(it.second).u16() == TiendaPaquetes.CZ_PC_SELL_ITEMLIST })
        llega(ServidorFalso.fijo(TiendaPaquetes.ZC_PC_SELL_RESULT, Escritor(1).u8(0).bytes()))
        // como el cliente: pasa a comprar en la misma tienda, sin volver a hablarle
        assertEquals(TiendaPaquetes.CZ_ACK_SELECT_DEALTYPE, Lector(red.ultimoEnviado()).u16())
        assertEquals(0, Lector(red.ultimoEnviado(), 6).u8()) // comprar
        // la lista nueva (0x0b77, 19 bytes por objeto)
        llega(ServidorFalso.variable(TiendaPaquetes.ZC_PC_PURCHASE_ITEMLIST2, Escritor(19).u32(501).u32(15).u32(15).u8(0).u16(0).u32(0).bytes()))
        val compra = red.ultimoEnviado()
        assertEquals(TiendaPaquetes.CZ_PC_PURCHASE_ITEMLIST, Lector(compra).u16())
        assertEquals(33, Lector(compra, 4).u16()) // 500 z de tope / 15 = 33 (quiere 38)
        llega(ServidorFalso.fijo(TiendaPaquetes.ZC_PC_PURCHASE_RESULT, Escritor(1).u8(0).bytes()))
        pasar(1000)
        assertTrue(!s.enMandado)
        val vuelta = red.enviados.map { it.second }.last { Lector(it).u16() == Id.CZ_RAGIDLE_PEDIR_MONSTROS || Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }
        assertTrue(Lector(vuelta, 2).cadena(16).startsWith("pay_fild04"))
        assertTrue(ev.filterIsInstance<Evento.Linea>().any { it.texto.startsWith("Tienda: listo") })
    }
}

class CompraDePocionesTest {
    private val t = Tienda("s", "Consumibles", "Mestre", "prontera", 156, 195, mapOf(501 to 15, 502 to 50, 503 to 200, 504 to 600, 505 to 50))
    private val nombre = { id: Int -> "P$id" }

    @Test
    fun `con poco HP la roja es la más barata por punto`() {
        val c = CompraDePociones.hp(t, 463, 17, hpPorHora = 0.0, danoPorSeg = 10.0, nombre = nombre)!!
        assertEquals(501, c.id); assertEquals(30, c.cantidad)
    }

    @Test
    fun `con mucho HP y daño fuerte compra una que cure más`() {
        val c = CompraDePociones.hp(t, 3000, 40, hpPorHora = 6000.0, danoPorSeg = 80.0, nombre = nombre)!!
        assertTrue(c.id == 503 || c.id == 504, "eligió ${c.id}")
        assertTrue(c.cantidad in 30..300)
    }

    @Test
    fun `repone SP incluso con habilidades pausadas`() {
        val c = org.json.JSONObject("""{"modoDeAtaque":"apenas-basico","skills":{"geral":[{"skillId":5}]}}""")
        assertTrue(CompraDePociones.faltaSp(c,false,0L,459,emptyList()))
        assertTrue(!CompraDePociones.faltaSp(c,false,400L,459,emptyList()))
        assertTrue(!CompraDePociones.faltaSp(c,false,0L,459,listOf(EnMochila(1,505,0,10,0,0))))
        assertTrue(!CompraDePociones.faltaSp(org.json.JSONObject(),false,0L,459,emptyList()))
        assertTrue(!CompraDePociones.faltaSp(c,false,500L,459,emptyList()))
        assertEquals(505,CompraDePociones.spReserva(t,459,nombre)!!.id)
        assertTrue(CompraDePociones.spReserva(t,459,nombre)!!.cantidad in 10..60)
        assertEquals(100L,DirectorDeEquipo.reservaOperativa(1000))
    }

    @Test
    fun `compra azules si usa habilidades y el SP no alcanza`() {
        val e = Estrategia(true, TablaHabilidades.de(5, 10, "Golpe", "SM_BASH"), "", 4.0, 3.0, 300.0, 0.25)
        val c = CompraDePociones.sp(t, e, nombre)!!
        assertEquals(505, c.id); assertTrue(c.cantidad > 0)
        assertEquals(null, CompraDePociones.sp(t, e.copy(usarHabilidades = false), nombre))
    }
}

class MuerteTest {
    @Test
    fun `al morir pide volver a la ciudad y, al revivir, vuelve a cazar donde convenga`() {
        val red = RedFalsa(); val ev = ArrayList<Evento>(); var reloj = 1_000_000L
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; s.tic(reloj); llega(ServidorFalso.parametro(20, 1000)) } }
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), reloj); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Spacing", 25, 1, "pay_dun00")), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "pay_dun00.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3(), ServidorFalso.parametro(5, 900))
        s.destinoTrasMorir = { m -> if (m == "pay_dun00") "pay_fild04" else null }
        // v1.212: y la app da la config para el mapa nuevo (p. ej. sin los ignorados del mapa que deja).
        var configPedidaPara: String? = null
        s.configTrasMorir = { d -> configPedidaPara = d; null }
        llega(ServidorFalso.parametro(5, 0))
        assertTrue(ev.any { it is Evento.Muerte && it.mapa == "pay_dun00" })
        pasar(10_000)
        assertTrue(red.enviados.any { Lector(it.second).u16() == 0x00b2 && Lector(it.second, 2).u8() == 0 }, "no pidió volver al punto de guardado")
        // Revive en la ciudad.
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 150), ServidorFalso.parametro(5, 900))
        pasar(8_000)
        val pedido = red.enviados.map { it.second }.last { Lector(it).u16() == Id.CZ_RAGIDLE_PEDIR_MONSTROS || Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }
        assertTrue(Lector(pedido, 2).cadena(16).startsWith("pay_fild04"), Lector(pedido, 2).cadena(16))
        assertTrue(ev.filterIsInstance<Evento.Linea>().any { "elijo uno más seguro" in it.texto })
        assertEquals("pay_fild04", configPedidaPara)
    }
}
