package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CasillasTest {
    /** Un .gat de [w]x[h] con paredes donde [pared] diga. */
    private fun gat(w: Int, h: Int, pared: (Int, Int) -> Boolean): ByteArray {
        val e = Escritor(14 + w * h * 20).u8('G'.code).u8('R'.code).u8('A'.code).u8('T'.code).u8(1).u8(2).u32(w.toLong()).u32(h.toLong())
        for (y in 0 until h) for (x in 0 until w) { repeat(16) { e.u8(0) }; e.u32(if (pared(x, y)) 1L else 0L) }
        return e.bytes()
    }

    // Una pared vertical en x = 20 de y = 0 a 35: hay que rodearla por arriba (y > 35).
    private val conPared = MapaDeCasillas.deGat(gat(60, 50) { x, y -> x == 20 && y <= 35 })

    @Test
    fun `lee el gat y lo guarda compacto sin perder casillas`() {
        assertEquals(60, conPared.ancho); assertEquals(50, conPared.alto)
        assertTrue(!conPared.sePisa(20, 10)); assertTrue(conPared.sePisa(20, 40)); assertTrue(conPared.sePisa(5, 5))
        val otra = assertNotNull(MapaDeCasillas.deBytes(conPared.aBytes()))
        for (y in 0 until 50) for (x in 0 until 60) assertEquals(conPared.sePisa(x, y), otra.sePisa(x, y))
        assertNull(MapaDeCasillas.deBytes(byteArrayOf(1, 2, 3)))
    }

    @Test
    fun `el camino rodea la pared y no la pisa`() {
        val c = assertNotNull(Camino.buscar(conPared, 10 to 10, 30 to 10))
        assertEquals(30 to 10, c.last())
        assertTrue(c.all { (x, y) -> conPared.sePisa(x, y) })
        assertTrue(c.any { it.second > 35 }) // pasó por arriba de la pared
        // cada casilla está junto a la anterior
        (listOf(10 to 10) + c).zipWithNext().forEach { (a, b) -> assertTrue(maxOf(kotlin.math.abs(a.first - b.first), kotlin.math.abs(a.second - b.second)) == 1) }
        // con «cerca» se detiene antes
        val cerca = assertNotNull(Camino.buscar(conPared, 10 to 10, 30 to 10, cerca = 3))
        assertTrue(cerca.size < c.size)
        // sin salida: encerrado
        val encerrado = MapaDeCasillas.deGat(gat(20, 20) { x, y -> (x == 5 || y == 5) && x <= 5 && y <= 5 })
        assertNull(Camino.buscar(encerrado, 2 to 2, 15 to 15))
    }

    private class ManosFalsas(val cas: MapaDeCasillas?) : ManosDelMandado {
        override var ahora = 0L
        override var mapaActual = "prontera"
        override var posicion: Pair<Int, Int>? = 10 to 10
        override var zeny = 1000L
        val mo = Mochila()
        val ents = ArrayList<Entidad>()
        val enviados = ArrayList<ByteArray>()
        val lineas = ArrayList<String>()
        override fun entidades() = ents
        override fun mochila() = mo
        override fun enviar(b: ByteArray) { enviados += b }
        override fun viajar(mapa: String) {}
        override fun apagarBot() {}
        var alVolver: (() -> Unit)? = null
        override fun volverACazar(mapa: String, config: org.json.JSONObject?) { alVolver?.invoke() }
        override fun linea(t: String) { lineas += t }
        override fun casillas(mapa: String) = cas
        override fun sinCasillas(mapa: String) = cas == null
    }

    @Test
    fun `el mandado camina por el mapa de casillas hasta el NPC y le habla`() {
        val tienda = Tienda("s", "Consumibles", "Mestre", "prontera", 30, 10, mapOf(501 to 15))
        val m = MandadoDeTienda(tienda, { false }, listOf(501 to 10), 500, null, null)
        val manos = ManosFalsas(conPared)
        manos.ents += Entidad(77, 6, "Mestre dos Consumíveis", 30, 10)
        var pasos = 0
        for (i in 0 until 200) {
            if (m.fase != MandadoDeTienda.Fase.VIAJAR && m.fase != MandadoDeTienda.Fase.CAMINAR) break
            manos.ahora += 1000
            val antes = manos.enviados.size
            m.tic(manos)
            if (manos.enviados.size > antes) {
                val b = manos.enviados.last()
                if (Lector(b).u16() == TiendaPaquetes.CZ_REQUEST_MOVE2) {
                    val d = TiendaPaquetes.leerPos(Lector(b, 2))
                    assertTrue(conPared.sePisa(d.first, d.second), "pisó una pared en $d")
                    val p = manos.posicion!!
                    assertTrue(maxOf(kotlin.math.abs(p.first - d.first), kotlin.math.abs(p.second - d.second)) <= 10)
                    manos.posicion = d; pasos++
                    m.alCaminar(manos, 10)
                }
            }
        }
        assertEquals(MandadoDeTienda.Fase.HABLAR_VENDER, m.fase, manos.lineas.joinToString("\n"))
        assertTrue(pasos >= 4) // rodeó la pared en varios tramos
        assertEquals(TiendaPaquetes.CZ_CONTACTNPC, Lector(manos.enviados.last()).u16())
    }

    @Test
    fun `si el servidor no confirma los pasos, acorta y luego se rinde con el dato`() {
        val tienda = Tienda("s", "Consumibles", "Mestre", "prontera", 30, 10, mapOf(501 to 15))
        val m = MandadoDeTienda(tienda, { false }, listOf(501 to 10), 500, null, null)
        val manos = ManosFalsas(conPared)
        repeat(60) { manos.ahora += 1000; m.tic(manos) }
        assertEquals(MandadoDeTienda.Fase.FALLO, m.fase)
        assertTrue(manos.lineas.any { "no me deja caminar desde 10,10" in it }, manos.lineas.joinToString("\n"))
    }

    @Test
    fun `sin paquete de resultado, saldo e inventario confirman venta y compra`() {
        val tienda = Tienda("s", "Consumibles", "Mestre", "prontera", 30, 10, mapOf(501 to 15))
        val m = MandadoDeTienda(tienda, { it.itemId == 909 }, listOf(501 to 10), 500, null, null)
        val manos = ManosFalsas(conPared)
        manos.posicion = 29 to 12
        manos.mo.poner(listOf(EnMochila(5, 909, 3, 30, 0L, 0)))
        manos.ents += Entidad(77, 6, "Mestre dos Consumíveis", 30, 10)
        manos.ahora = 1000; m.tic(manos); manos.ahora += 1000; m.tic(manos)
        assertEquals(MandadoDeTienda.Fase.HABLAR_VENDER, m.fase)
        m.alElegirTrato(manos, 77)
        m.alListaDeVenta(manos, listOf(5 to 3))
        assertEquals(TiendaPaquetes.CZ_PC_SELL_ITEMLIST, Lector(manos.enviados.last()).u16())
        manos.ahora += 1000; m.tic(manos)
        assertEquals(MandadoDeTienda.Fase.VENDER, m.fase) // aún sin cambio de zeny
        manos.zeny += 90; manos.ahora += 1000; m.tic(manos)
        assertEquals(MandadoDeTienda.Fase.VENDER, m.fase)
        manos.mo.quitar(5,30); manos.ahora += 1000; m.tic(manos)
        assertEquals(MandadoDeTienda.Fase.COMPRAR, m.fase)
        m.alElegirTrato(manos, 77)
        m.alListaDeCompra(manos, listOf(501 to 15))
        assertEquals(TiendaPaquetes.CZ_PC_PURCHASE_ITEMLIST, Lector(manos.enviados.last()).u16())
        manos.zeny -= 150; manos.ahora += 1000; m.tic(manos)
        assertEquals(MandadoDeTienda.Fase.COMPRAR, m.fase)
        manos.mo.poner(listOf(EnMochila(6,501,3,10,0,0))); manos.ahora += 1000; m.tic(manos)
        assertEquals(MandadoDeTienda.Fase.VOLVER, m.fase)
        m.tic(manos)
        assertTrue(manos.lineas.any { it.startsWith("Tienda: listo") && "compré 10" in it }, manos.lineas.joinToString("\n"))
    }

    @Test
    fun `al volver a cazar la compra ya está terminada (la vuelta es un viaje nuevo y no la suelta)`() {
        val tienda = Tienda("s", "Consumibles", "Mestre", "prontera", 30, 10, mapOf(501 to 15))
        val m = MandadoDeTienda(tienda, { false }, emptyList(), 500, "pay_fild02", null)
        val manos = ManosFalsas(conPared)
        manos.posicion = 29 to 12
        manos.mo.poner(listOf(EnMochila(5, 909, 3, 30, 0L, 0)))
        manos.ents += Entidad(77, 6, "Mestre dos Consumíveis", 30, 10)
        var terminadaAlVolver: Boolean? = null
        manos.alVolver = { terminadaAlVolver = m.terminado }
        manos.ahora = 1000; m.tic(manos); manos.ahora += 1000; m.tic(manos)
        m.alElegirTrato(manos, 77)
        m.alListaDeVenta(manos, listOf(5 to 3))   // nada que vender y nada que comprar: a VOLVER
        assertEquals(MandadoDeTienda.Fase.VOLVER, m.fase)
        manos.ahora += 1000; m.tic(manos)
        assertEquals(true, terminadaAlVolver, manos.lineas.joinToString("\n"))
        assertEquals(MandadoDeTienda.Fase.LISTO, m.fase)
    }

    @Test
    fun `lo que pide una misión se guarda y solo se vende lo que sobra`() {
        val tienda = Tienda("s", "Consumibles", "Mestre", "prontera", 30, 10, mapOf(501 to 15))
        // 50 en la mochila, la misión pide 30: se venden 20.
        val m = MandadoDeTienda(tienda, { it.itemId == 909 }, emptyList(), 500, null, null, cuantoVender = { it.cantidad - 30 })
        val manos = ManosFalsas(conPared)
        manos.posicion = 29 to 12
        manos.mo.poner(listOf(EnMochila(5, 909, 3, 50, 0L, 0)))
        manos.ents += Entidad(77, 6, "Mestre dos Consumíveis", 30, 10)
        manos.ahora = 1000; m.tic(manos); manos.ahora += 1000; m.tic(manos)
        m.alElegirTrato(manos, 77)
        m.alListaDeVenta(manos, listOf(5 to 3))
        val r = Lector(manos.enviados.last())
        assertEquals(TiendaPaquetes.CZ_PC_SELL_ITEMLIST, r.u16())
        r.u16() // largo
        assertEquals(5, r.u16())
        assertEquals(20, r.u16())
    }

    @Test
    fun `nombre de NPC en Latin-1 se lee bien`() {
        val b = byteArrayOf('M'.code.toByte(), 'i'.code.toByte(), 0xED.toByte(), 0)
        assertEquals("Mi\u00ed", Lector(byteArrayOf(0, 0) + b, 2).restoNombre())
    }

    @Test
    fun `si la tienda no vende la poción planeada, compra la mejor que sí vende y dice por qué no compra`() {
        val tienda = Tienda("s", "Consumibles", "Mestre", "prontera", 30, 10, mapOf(503 to 200))
        val nombres = mapOf(501 to "Poción Roja", 502 to "Poción Naranja", 503 to "Poción Amarilla")
        val m = MandadoDeTienda(tienda, { false }, listOf(503 to 40), 5000, null, null,
            elegirHp = { real -> CompraDePociones.hp(real, 1500, 30, 0.0, 0.0) { nombres[it] ?: "?" } },
            nombreDe = { nombres[it] ?: "objeto $it" })
        val manos = ManosFalsas(conPared)
        manos.zeny = 100_000; manos.posicion = 29 to 12
        manos.ents += Entidad(77, 6, "Mestre", 30, 10)
        manos.ahora = 1000; m.tic(manos); manos.ahora += 1000; m.tic(manos)
        m.alElegirTrato(manos, 77)
        m.alListaDeVenta(manos, emptyList())
        m.alElegirTrato(manos, 77)
        m.alListaDeCompra(manos, listOf(501 to 15, 502 to 50))
        val compra = manos.enviados.last()
        assertEquals(TiendaPaquetes.CZ_PC_PURCHASE_ITEMLIST, Lector(compra).u16())
        assertEquals(502, Lector(compra, 6).u32().toInt()) // la Naranja: cura el 10 % de 1500 HP
        assertTrue(manos.lineas.any { "no vende Poción Amarilla" in it }, manos.lineas.joinToString("\n"))
        // sin nada que se pueda comprar: dice qué vende la tienda
        val m2 = MandadoDeTienda(tienda, { false }, listOf(505 to 10), 5000, null, null, nombreDe = { nombres[it] ?: "objeto $it" })
        val manos2 = ManosFalsas(conPared); manos2.posicion = 29 to 12; manos2.ents += Entidad(77, 6, "Mestre", 30, 10)
        manos2.ahora = 1000; m2.tic(manos2); manos2.ahora += 1000; m2.tic(manos2)
        m2.alElegirTrato(manos2, 77); m2.alListaDeVenta(manos2, emptyList()); m2.alElegirTrato(manos2, 77)
        m2.alListaDeCompra(manos2, listOf(501 to 15))
        assertTrue(manos2.lineas.any { "objeto 505: la tienda no la vende" in it }, manos2.lineas.joinToString("\n"))
        assertTrue(manos2.lineas.any { "La tienda vende: Poción Roja 15 z" in it })
    }

    @Test
    fun `si al pasar a comprar no llega la lista, le habla otra vez al NPC`() {
        val tienda = Tienda("s", "Consumibles", "Mestre", "prontera", 30, 10, mapOf(501 to 15))
        val m = MandadoDeTienda(tienda, { false }, listOf(501 to 10), 500, null, null)
        val manos = ManosFalsas(conPared); manos.posicion = 29 to 12; manos.ents += Entidad(77, 6, "Mestre", 30, 10)
        manos.ahora = 1000; m.tic(manos); manos.ahora += 1000; m.tic(manos)
        m.alElegirTrato(manos, 77); m.alListaDeVenta(manos, emptyList())
        assertEquals(MandadoDeTienda.Fase.COMPRAR, m.fase)
        repeat(5) { manos.ahora += 1000; m.tic(manos) }
        assertEquals(MandadoDeTienda.Fase.HABLAR_COMPRAR, m.fase)
        assertEquals(TiendaPaquetes.CZ_CONTACTNPC, Lector(manos.enviados.last()).u16())
        m.alElegirTrato(manos, 77)
        assertEquals(MandadoDeTienda.Fase.COMPRAR, m.fase)
        repeat(10) { manos.ahora += 1000; m.tic(manos) }
        assertTrue(manos.lineas.any { "no mandó su lista de compra" in it }, manos.lineas.joinToString("\n"))
    }

    @Test
    fun `compra una pieza de equipo y se la pone o la descarta si el servidor no deja`() {
        val tienda = Tienda("s", "Armas", "Mestre", "prontera", 30, 10, mapOf(1157 to 120000))
        val descartadas = ArrayList<Int>()
        fun mandado() = MandadoDeTienda(tienda, { false }, listOf(1157 to 1), 130_000, null, null, equipar = listOf(1157 to 34), alNoPoderPonerse = { descartadas += it })
        // Caso bueno: el servidor confirma.
        val m = mandado()
        val manos = ManosFalsas(conPared); manos.zeny = 200_000; manos.posicion = 29 to 12; manos.ents += Entidad(77, 6, "Mestre", 30, 10)
        manos.ahora = 1000; m.tic(manos); manos.ahora += 1000; m.tic(manos)
        m.alElegirTrato(manos, 77); m.alListaDeVenta(manos, emptyList())
        m.alListaDeCompra(manos, listOf(1157 to 120000))
        m.alComprar(manos, 0)
        assertEquals(MandadoDeTienda.Fase.EQUIPAR, m.fase)
        manos.mo.poner(listOf(EnMochila(9, 1157, 5, 1, 0L, 0)))
        manos.ahora += 1000; m.tic(manos)
        val pedido = manos.enviados.last()
        assertEquals(TiendaPaquetes.CZ_REQ_WEAR_EQUIP, Lector(pedido).u16())
        assertEquals(9, Lector(pedido, 2).u16()); assertEquals(34L, Lector(pedido, 4).u32())
        manos.mo.puesto(9, 34)
        manos.ahora += 1000; m.tic(manos)
        assertEquals(MandadoDeTienda.Fase.VOLVER, m.fase)
        m.tic(manos)
        assertTrue(manos.lineas.any { "me puse" in it }, manos.lineas.joinToString("\n"))
        assertTrue(descartadas.isEmpty())
        // Caso malo: el servidor no la pone (otra clase): se descarta para no volver a comprarla.
        val m2 = mandado()
        val manos2 = ManosFalsas(conPared); manos2.zeny = 200_000; manos2.posicion = 29 to 12; manos2.ents += Entidad(77, 6, "Mestre", 30, 10)
        manos2.ahora = 1000; m2.tic(manos2); manos2.ahora += 1000; m2.tic(manos2)
        m2.alElegirTrato(manos2, 77); m2.alListaDeVenta(manos2, emptyList()); m2.alListaDeCompra(manos2, listOf(1157 to 120000)); m2.alComprar(manos2, 0)
        manos2.mo.poner(listOf(EnMochila(9, 1157, 5, 1, 0L, 0)))
        repeat(10) { manos2.ahora += 1000; m2.tic(manos2) }
        assertEquals(listOf(1157), descartadas)
        assertTrue(manos2.lineas.any { "no me dejó ponerme" in it })
    }

    @Test
    fun `dos accesorios iguales comprados juntos se ponen cada uno en su ranura`() {
        val tienda = Tienda("s", "Armaduras", "Mestre", "prontera", 30, 10, mapOf(2627 to 40000))
        val m = MandadoDeTienda(tienda, { false }, listOf(2627 to 2), 100_000, null, null, equipar = listOf(2627 to 128, 2627 to 8))
        val manos = ManosFalsas(conPared); manos.zeny = 200_000; manos.posicion = 29 to 12; manos.ents += Entidad(77, 6, "Mestre", 30, 10)
        manos.ahora = 1000; m.tic(manos); manos.ahora += 1000; m.tic(manos)
        m.alElegirTrato(manos, 77); m.alListaDeVenta(manos, emptyList()); m.alListaDeCompra(manos, listOf(2627 to 40000)); m.alComprar(manos, 0)
        assertEquals(MandadoDeTienda.Fase.EQUIPAR, m.fase)
        manos.mo.poner(listOf(EnMochila(11, 2627, 5, 1, 0L, 0), EnMochila(12, 2627, 5, 1, 0L, 0)))
        manos.ahora += 1000; m.tic(manos)
        val p1 = Lector(manos.enviados.last()); assertEquals(TiendaPaquetes.CZ_REQ_WEAR_EQUIP, p1.u16()); val i1 = p1.u16(); assertEquals(128L, p1.u32())
        manos.mo.puesto(i1, 128)
        manos.ahora += 1000; m.tic(manos)
        // La segunda copia también se pone (antes, al ver una ya puesta, daba las dos por hechas).
        val p2 = Lector(manos.enviados.last()); assertEquals(TiendaPaquetes.CZ_REQ_WEAR_EQUIP, p2.u16()); val i2 = p2.u16(); assertEquals(8L, p2.u32())
        assertTrue(i1 != i2)
        manos.mo.puesto(i2, 8)
        manos.ahora += 1000; m.tic(manos)
        assertEquals(MandadoDeTienda.Fase.VOLVER, m.fase)
        assertEquals(2, manos.lineas.count { "me puse Objeto" in it || "me puse" in it })
    }

    @Test
    fun `junto a la tienda le habla al NPC, no a un jugador parado ahí`() {
        val tienda = Tienda("s", "Consumibles", "Mestre", "prontera", 30, 10, mapOf(501 to 15))
        val m = MandadoDeTienda(tienda, { false }, listOf(501 to 10), 500, null, null)
        val manos = ManosFalsas(null)
        manos.posicion = 29 to 11
        manos.ents += Entidad(55, 0, "Mestre do Pvp", 30, 11) // un jugador con nombre parecido, más cerca
        manos.ents += Entidad(77, 6, "Vendedora", 31, 9)
        manos.ahora += 1000; m.tic(manos); manos.ahora += 1000; m.tic(manos)
        assertEquals(MandadoDeTienda.Fase.HABLAR_VENDER, m.fase, manos.lineas.joinToString("\n"))
        val hablar = Lector(manos.enviados.last())
        assertEquals(TiendaPaquetes.CZ_CONTACTNPC, hablar.u16())
        assertEquals(77L, hablar.u32())
    }
}
