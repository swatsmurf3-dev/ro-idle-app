package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.220: las Pociones Compactas cuando el peso aprieta (guía «Poções» del 2-dic). Curan lo mismo que la normal y pesan mucho
 * menos, pero cuestan de 6 a 10 veces más por HP: solo entran cuando con las normales que caben el personaje volvería a la tienda
 * en menos de 20 min de caza, completan hasta 30 min y no tocan la reserva del equipo y del refino.
 */
class PocionesCompactasTest {
    // Los precios de la plaza de Prontera y el peso como lo cuenta el servidor (×10).
    private val precios = mapOf(501 to 15, 503 to 100, 504 to 200, 545 to 150, 546 to 600, 547 to 1650)
    private val pesos = mapOf(501 to 50, 503 to 80, 504 to 100, 545 to 10, 546 to 20, 547 to 20)
    private val peso = { id: Int -> pesos[id] ?: 0 }

    private fun mezcla(normal: Int, falta: Int, porHora: Double, libre: Long, presupuesto: Long = 100_000, tope: Long = 50_000,
                       lista: Map<Int, Int> = precios) =
        CompraDePociones.conCompactas(normal, Pociones.COMPACTA.getValue(normal), falta, porHora, libre, presupuesto, tope, lista, peso)

    @Test fun `las tres compactas curan lo mismo que su normal`() {
        assertEquals(mapOf(501 to 545, 503 to 546, 504 to 547), Pociones.COMPACTA)
        for ((n, c) in Pociones.COMPACTA) assertEquals(Pociones.CURA[n], Pociones.CURA[c])
        // Y los datos del juego: la compacta pesa mucho menos y la vende la tienda de la plaza.
        val d = DatosDelJuego.delRecurso()
        for ((n, c) in Pociones.COMPACTA) assertTrue(d.objeto(c)!!.peso * 4 <= d.objeto(n)!!.peso, "$n → $c")
        val plaza = d.tiendas.first { t -> 546 in t.items && t.mapa == "prontera" }
        assertEquals(600, plaza.items[546]); assertEquals(100, plaza.items[503])
    }

    @Test fun `con lugar para las normales no compra compactas`() {
        assertNull(mezcla(503, 60, 40.0, 100_000))
        // Las normales que caben dan para 20 min de caza (13 a 40 por hora): tampoco.
        assertNull(mezcla(503, 60, 40.0, 13 * 80))
        // Sin saber cuántas bebe, sin la compacta en la tienda o si ya tiene todas las que quiere: tampoco.
        assertNull(mezcla(503, 60, 0.0, 640))
        assertNull(mezcla(503, 60, 40.0, 640, lista = precios - 546))
        assertNull(mezcla(503, 0, 40.0, 640))
    }

    @Test fun `si el peso aprieta completa hasta 30 min de caza con la mezcla mas barata`() {
        // Bebe 40 Amarillas por hora y caben 8 (12 min de caza): completa hasta 20 (30 min). 4 normales y 16 compactas pesan 640.
        val m = assertNotNull(mezcla(503, 60, 40.0, 640))
        assertEquals(4 to 16, m)
        assertTrue(m.first * 80 + m.second * 20 <= 640)
        // La Roja, a 60 por hora: caben 10 (10 min), completa hasta 30 con 25 compactas (3.825 z en vez de 150 z).
        assertEquals(5 to 25, mezcla(501, 90, 60.0, 500))
        // Si le faltan menos, solo esas.
        assertEquals(2 to 3, mezcla(503, 5, 40.0, 240))
    }

    @Test fun `las compactas no pasan su tope de zeny`() {
        // Con 6.000 z para compactas: 15 en vez de 20 (5 normales y 10 compactas).
        assertEquals(5 to 10, mezcla(503, 60, 40.0, 640, tope = 6_000))
        // Sin lugar en el tope ni para una: solo normales.
        assertNull(mezcla(503, 60, 40.0, 640, tope = 500))
        // Ni el presupuesto de la compra entera.
        assertNull(mezcla(503, 60, 40.0, 640, presupuesto = 700))
    }

    @Test fun `la compacta entra en la lista del bot justo despues de su normal`() {
        val cfg = EditarConfig.pociones(JSONObject(), "pocoesHp", listOf(503, 501, 502, 504, 513, 515), 40)
        val con = EditarConfig.conPocion(cfg, "pocoesHp", 503, 546)
        assertEquals(listOf(503, 546, 501, 502, 504, 513) to 40, EditarConfig.pocionesDe(con, "pocoesHp"))
        // Ya estaba: igual. Sin la normal: las dos primero.
        assertEquals(listOf(503, 546, 501, 502, 504, 513), EditarConfig.pocionesDe(EditarConfig.conPocion(con, "pocoesHp", 503, 546), "pocoesHp").first)
        val sinNormal = EditarConfig.pociones(JSONObject(), "pocoesHp", listOf(501), 30)
        assertEquals(listOf(503, 546, 501), EditarConfig.pocionesDe(EditarConfig.conPocion(sinNormal, "pocoesHp", 503, 546), "pocoesHp").first)
    }

    @Test fun `la compacta sale de la lista del bot cuando ya no la lleva`() {
        val cfg = EditarConfig.pociones(JSONObject(), "pocoesHp", listOf(503, 546, 501), 50)
        // Con compactas en la mochila se queda (después de la normal, que cuesta menos).
        val con = ConfigDeRol.pociones(cfg, Rol.TANQUE, true, listOf(503, 546), 1500, 30, { precios[it] })
        assertTrue(con == null || 546 in EditarConfig.pocionesDe(con, "pocoesHp").first)
        // Sin ninguna, sale; las normales se quedan aunque no las lleve.
        val sin = assertNotNull(ConfigDeRol.pociones(cfg, Rol.TANQUE, true, listOf(503), 1500, 30, { precios[it] }))
        val items = EditarConfig.pocionesDe(sin, "pocoesHp").first
        assertTrue(546 !in items && 503 in items && 501 in items, items.toString())
    }

    // ── En la tienda ─────────────────────────────────────────────────────────────────────────────────────────────────────

    private class Manos(override var zeny: Long) : ManosDelMandado {
        override var ahora = 0L
        override var mapaActual = "prontera"
        override var posicion: Pair<Int, Int>? = 29 to 12
        val mo = Mochila()
        val ents = arrayListOf(Entidad(77, 6, "Mestre dos Consumíveis", 30, 10))
        val enviados = ArrayList<ByteArray>()
        val lineas = ArrayList<String>()
        var config: JSONObject? = null
        override fun entidades() = ents
        override fun mochila() = mo
        override fun enviar(b: ByteArray) { enviados += b }
        override fun viajar(mapa: String) {}
        override fun apagarBot() {}
        override fun volverACazar(mapa: String, config: JSONObject?) { this.config = config }
        override fun linea(t: String) { lineas += t }
    }

    private val nombres = mapOf(503 to "Poción Amarilla", 546 to "Poción Amarilla Compacta")

    /** Va a la tienda con 64 de peso libre (8 Amarillas) y bebe 40 por hora; devuelve lo que compró y la config con la que vuelve. */
    private fun comprar(zeny: Long, reserva: Long?): Triple<Map<Int, Int>, JSONObject?, List<String>> {
        val tienda = Tienda("s", "Consumibles", "Mestre", "prontera", 30, 10, mapOf(503 to 100, 546 to 600))
        val cfg = EditarConfig.pociones(JSONObject(), "pocoesHp", listOf(503, 501, 502, 504, 513, 515), 40)
        val m = MandadoDeTienda(tienda, { false }, listOf(503 to 60), maxOf(500L, zeny / 2), "pay_fild02", cfg, peso, 640,
            elegirHp = { CompraDePociones.Compra(503, 60, "", porHora = 40.0) }, nombreDe = { nombres[it] ?: "objeto $it" },
            reservaZeny = zeny / 10, reservaCompactas = reserva)
        val manos = Manos(zeny)
        manos.ahora = 1000; m.tic(manos); manos.ahora += 1000; m.tic(manos)
        m.alElegirTrato(manos, 77); m.alListaDeVenta(manos, emptyList())
        m.alElegirTrato(manos, 77); m.alListaDeCompra(manos, listOf(503 to 100, 546 to 600))
        val r = Lector(manos.enviados.last())
        assertEquals(TiendaPaquetes.CZ_PC_PURCHASE_ITEMLIST, r.u16(), manos.lineas.joinToString("\n"))
        val n = (r.u16() - 4) / 6
        val compra = (0 until n).associate { val cant = r.u16(); r.u32().toInt() to cant }
        m.alComprar(manos, 0); manos.ahora += 1000; m.tic(manos)
        return Triple(compra, manos.config, manos.lineas)
    }

    @Test fun `en la tienda completa con compactas y el bot las bebe`() {
        val (compra, cfg, lineas) = comprar(200_000, 50_000)
        assertEquals(mapOf(503 to 4, 546 to 16), compra, lineas.joinToString("\n"))
        assertTrue(lineas.any { "completo con 16 × Poción Amarilla Compacta" in it && "pesa 2.0 en vez de 8.0" in it }, lineas.joinToString("\n"))
        assertEquals(listOf(503, 546, 501, 502, 504, 513), EditarConfig.pocionesDe(assertNotNull(cfg), "pocoesHp").first)
    }

    @Test fun `sin la reserva para compactas compra solo normales, como antes`() {
        val (compra, cfg, _) = comprar(200_000, null)
        assertEquals(mapOf(503 to 8), compra)
        assertEquals(listOf(503, 501, 502, 504, 513, 515), EditarConfig.pocionesDe(assertNotNull(cfg), "pocoesHp").first)
    }

    @Test fun `las compactas no tocan la reserva del equipo y del refino`() {
        // 55.000 z con 50.000 de reserva: 5.000 z para compactas, 8 (y 6 normales) en vez de 16.
        assertEquals(mapOf(503 to 6, 546 to 8), comprar(55_000, 50_000).first)
        // Sin zeny sobre la reserva: solo normales.
        assertEquals(mapOf(503 to 8), comprar(50_000, 50_000).first)
    }
}
