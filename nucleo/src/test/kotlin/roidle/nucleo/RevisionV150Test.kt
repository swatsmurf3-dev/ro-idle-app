package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v1.150: lo que encontraron cuatro revisiones del comercio, los ítems y las praças. */
class RevisionV150Test {
    private val datos = DatosDelJuego.delRecurso()

    /** Manos de prueba: el reloj se mueve a mano y se anota a dónde lo mandan a cazar. */
    private class Manos(var t: Long = 1_000_000L) : ManosDelMandado {
        val vueltas = ArrayList<String>()
        var encendidos = 0
        override val ahora get() = t
        override val mapaActual = "prontera"
        override val posicion: Pair<Int, Int>? = null
        override val zeny = 0L
        override fun entidades(): Collection<Entidad> = emptyList()
        override fun mochila() = Mochila()
        override fun enviar(b: ByteArray) {}
        override fun viajar(mapa: String) {}
        override fun apagarBot() {}
        override fun volverACazar(mapa: String, config: JSONObject?) { vueltas += mapa }
        override fun linea(t: String) {}
        override fun encenderBot() { encendidos++ }
    }

    private val exp = Praca("exp", "Praça de EXP", null, 30, 60, false, 30 * 60_000L, 0, null)

    /** Una visita a la de EXP que quedó en la fila (llena). */
    private fun enFila(m: Manos): MandadoDePraca {
        val v = MandadoDePraca(exp, "pay_fild02@c1")
        v.tic(m, botLigado = false)          // pausa y pide «ir»
        v.mapaCambiado(m, "prontera")        // llegó a la Guardiã: «chegou»
        v.fila(m, 3)                         // llena: quedó en la fila y vuelve a cazar
        assertEquals(MandadoDePraca.Fase.FILA, v.fase)
        return v
    }

    @Test fun `en la fila, si el servidor la mete sola, la visita sigue como adentro y termina al salir`() {
        val m = Manos()
        val v = enFila(m)
        assertTrue(v.terminado)
        v.entroDesdeLaFila(m, "praca_exp_2")
        assertEquals(MandadoDePraca.Fase.DENTRO, v.fase)
        assertTrue(!v.terminado, "adentro cuenta como mandado: el grupo no la saca")
        assertTrue(m.encendidos >= 1, "enciende el bot adentro")
        m.t += 20 * 60_000; v.alAbate(); v.mapaCambiado(m, "prontera")
        assertEquals(MandadoDePraca.Fase.LISTO, v.fase)
        assertEquals(MandadoDePraca.Resultado.BIEN, v.resultado)
        // Fuera de la fila no hace nada.
        val otra = MandadoDePraca(exp, "pay_fild02")
        otra.entroDesdeLaFila(m, "praca_exp_2")
        assertEquals(MandadoDePraca.Fase.PAUSAR, otra.fase)
    }

    @Test fun `sin munición adentro sale a comprar, y el vigía distingue «dejó de cazar» de «no sirve»`() {
        val m = Manos()
        val v = enFila(m); v.entroDesdeLaFila(m, "praca_exp_2")
        v.sinMunicion(m)
        assertEquals(MandadoDePraca.Resultado.SIN_MUNICION, v.resultado)
        assertEquals("pay_fild02@c1", m.vueltas.last())
        // Cazó y paró 3 min: SE_DETUVO (vuelve pronto), no NO_CAZA (horas de espera).
        val w = enFila(m); w.entroDesdeLaFila(m, "praca_exp_2")
        repeat(5) { m.t += 20_000; w.alAbate(); w.tic(m, botLigado = true) }
        // Si ya cazó, 3 min sentado (recuperando SP) no lo sacan; 5 sí.
        m.t += 181_000; w.tic(m, botLigado = true)
        assertEquals(MandadoDePraca.Fase.DENTRO, w.fase)
        m.t += 120_000; w.tic(m, botLigado = true)
        assertEquals(MandadoDePraca.Resultado.SE_DETUVO, w.resultado)
        // Nunca cazó: NO_CAZA, como antes.
        val z = enFila(m); z.entroDesdeLaFila(m, "praca_exp_2")
        m.t += 181_000; z.tic(m, botLigado = true)
        assertEquals(MandadoDePraca.Resultado.NO_CAZA, z.resultado)
        // Mientras caza, el reloj se reinicia con cada abate: 10 min cazando no lo sacan.
        val y = enFila(m); y.entroDesdeLaFila(m, "praca_exp_2")
        repeat(30) { m.t += 20_000; y.alAbate(); y.tic(m, botLigado = true) }
        assertEquals(MandadoDePraca.Fase.DENTRO, y.fase)
    }

    @Test fun `el bardo pasa del arco al instrumento de su build (de dos manos a una)`() {
        val bardo = datos.builds.first { it.id == "bardo-suporte" }
        val arco = EnMochila(2, 1701, 5, 1, 34, 0)
        val guitarra = datos.objeto(1907)!!
        // Sin el cambio de la build, no (la regla de siempre); con él, sí.
        assertTrue(!DirectorDeEquipo.reemplazoSeguro(guitarra, listOf(arco), datos))
        assertTrue(DirectorDeEquipo.reemplazoSeguro(guitarra, listOf(arco), datos, cambioDeBuild = true))
        // Un arma con carta puesta no se saca nunca.
        assertTrue(!DirectorDeEquipo.reemplazoSeguro(guitarra, listOf(arco.copy(cartas = listOf(4001))), datos, cambioDeBuild = true))
        val mochila = listOf(arco)
        val yo = Luchador.armar(50, Atributos(1, 18, 10, 21, 58, 1), 900, emptyMap(), mochila, datos)
        assertEquals("Bow", yo.armaTipo)
        val r = assertNotNull(EquipoDeBuild.revisar(bardo, 50, "Bard", mochila, datos))
        val plan = assertNotNull(DirectorDeEquipo.armaDeLaFase("STRILE", "f", r, yo, "Bard", mochila, datos, 1_000_000, 100_000))
        assertEquals("Musical", plan.objeto.equipo?.armaTipo)
        assertTrue(plan.cambioDeBuild && plan.deLaBuild && plan.tienda != null, plan.razon)
        // De Arquero todavía no puede usar instrumento: nada.
        val rArq = assertNotNull(EquipoDeBuild.revisar(bardo, 50, "Archer", mochila, datos))
        assertNull(DirectorDeEquipo.armaDeLaFase("STRILE", "f", rArq, yo, "Archer", mochila, datos, 1_000_000, 100_000))
        // Ya intentado hoy: pasa a la siguiente alternativa (o a nada), no repite la misma.
        val otra = DirectorDeEquipo.armaDeLaFase("STRILE", "f", r, yo, "Bard", mochila, datos, 1_000_000, 100_000, intentadas = setOf(plan.objeto.id.toString()))
        assertTrue(otra == null || otra.objeto.id != plan.objeto.id)
        // Con la guitarra en la mochila, ponérsela (gratis).
        val conGuitarra = mochila + EnMochila(3, 1907, 5, 1, 0, 0)
        val r2 = assertNotNull(EquipoDeBuild.revisar(bardo, 50, "Bard", conGuitarra, datos))
        assertEquals(3, DirectorDeEquipo.armaDeLaFase("STRILE", "f", r2, yo, "Bard", conGuitarra, datos, 1_000_000, 100_000)?.indice)
    }

    @Test fun `dos accesorios iguales de la build van juntos, y lo ya intentado se salta`() {
        // El Cazador del 20 al 32: Rosario o Cinturón [1] en los dos accesorios.
        val cazador = datos.builds.first { it.id == "cacador-dex" }
        val r = assertNotNull(EquipoDeBuild.revisar(cazador, 25, "Archer", listOf(EnMochila(2, 1701, 5, 1, 34, 0)), datos))
        val rosarios = r.lineas.filter { it.objeto == 2608 && it.estado == EquipoDeBuild.Estado.COMPRAR }
        assertEquals(2, rosarios.size, r.lineas.joinToString { "${it.ranura}:${it.objeto}:${it.estado}" })
        val plan = assertNotNull(DirectorDeEquipo.planDeLaBuild("STRILE", "f", r, 10_000_000, 100_000, datos))
        val piezas = listOf(plan.objeto.id) + plan.lote.map { it.objeto.id }
        assertEquals(2, piezas.count { it == 2608 }, plan.razon)
        val sinUno = assertNotNull(DirectorDeEquipo.planDeLaBuild("STRILE", "f", r, 10_000_000, 100_000, datos,
            intentadas = setOf(DirectorDeEquipo.claveDeIntento(2608, rosarios.first().ponerEn))))
        assertEquals(1, (listOf(sinUno.objeto.id) + sinUno.lote.map { it.objeto.id }).count { it == 2608 })
        assertEquals("2627:8", DirectorDeEquipo.claveDeIntento(2627, 8))
        assertEquals("1907", DirectorDeEquipo.claveDeIntento(1907, 0))
    }

    @Test fun `con una sola carta para los accesorios no se compran dos Cinturones en el mismo viaje`() {
        // v1.224. El Bardo del 25 al 45: Cinturón [1] o Guantes, y Cinturón [1] o Rosario, con una Carta Zerom para los accesorios.
        val bardo = datos.builds.first { it.id == "bardo-suporte" }
        fun compras(mochila: List<EnMochila>) = assertNotNull(EquipoDeBuild.revisar(bardo, 30, "Archer", mochila, datos)).lineas
            .filter { it.ranura == RanuraDeBuild.ACCESORIO && it.estado == EquipoDeBuild.Estado.COMPRAR }.map { it.objeto }.sorted()
        val arco = EnMochila(2, 1701, 5, 1, 34, 0)
        // Sin la carta: el Cinturón [1] donde el otro es de los que caen (los Guantes) y el Rosario, que rinde más, en el otro lugar.
        assertEquals(listOf(2608, 2627), compras(listOf(arco)))
        // Con la carta: un Cinturón [1] la recibe; el otro lugar, el Rosario (antes, dos Cinturones [1] contando la misma carta).
        assertEquals(listOf(2608, 2627), compras(listOf(arco, EnMochila(3, 4064, 6, 1, 0, 0))))
        // El Templario del 27 al 46 con dos Rosarios puestos y una Carta Louva-a-Dios: un solo Cinturón [1] (antes, cada lugar veía la
        // carta libre y compraba uno: 40.000 z de más en el mismo viaje).
        val templario = datos.builds.first { it.id == "templario-crux" }
        val dosRosarios = listOf(EnMochila(4, 2608, 5, 1, 8, 0), EnMochila(5, 2608, 5, 1, 128, 0), EnMochila(3, 4079, 6, 1, 0, 0))
        val r = assertNotNull(EquipoDeBuild.revisar(templario, 30, "Swordman", dosRosarios, datos)).lineas.filter { it.ranura == RanuraDeBuild.ACCESORIO }
        assertEquals(listOf(2627), r.filter { it.estado == EquipoDeBuild.Estado.COMPRAR }.map { it.objeto }, r.joinToString { "${it.objeto}:${it.estado}" })
    }

    @Test fun `la munición de la cuenta y la que cae se reconoce, pesa 1 y sin munición la compra usa todo el peso`() {
        assertTrue(9000136 in Municion.BALAS && 9000137 in Municion.BALAS && 13202 in Municion.BALAS)
        assertTrue(1765 in Municion.FLECHAS && Municion.FLECHAS.getValue(1765).atk == 50)
        assertEquals(1, Municion.PESO)
        // Juego.json con los pesos del motor: flecha y bala 1, Garleta y Scell 1.
        for (id in listOf(1750, 1752, 13200, 910, 911)) assertEquals(1, datos.objeto(id)?.peso, "peso de $id")
        // 400 de peso libre: con un cuarto (lo de siempre), 100; sin munición, todo.
        assertEquals(100, Municion.cantidad(6_000.0, 2, 1, 1_000_000, 400))
        assertEquals(400, Municion.cantidad(6_000.0, 2, 1, 1_000_000, 400, partePeso = 1))
        assertEquals(setOf(316, 324, 394), Municion.HABILIDADES_CON_FLECHA)
    }

    @Test fun `un viaje nuevo suelta la compra sin volver a cazar`() {
        val tienda = datos.tiendas.first { it.mapa == "prontera" && 501 in it.items }
        val m = Manos()
        val compra = MandadoDeTienda(tienda, { false }, listOf(501 to 10), 500, "pay_fild02", null)
        compra.tic(m)
        compra.abandonar(m, "viajo a prt_fild08")
        assertTrue(compra.terminado)
        assertTrue(m.vueltas.isEmpty(), "abandonada no vuelve al mapa viejo")
        // (Que al volver ya esté terminada lo prueba CasillasTest, que llega de verdad a VOLVER.)
    }

    @Test fun `adentro, si el servidor apaga el bot varias veces, no sale como «no caza solo ahí» tras cazar`() {
        val m = Manos()
        val v = enFila(m); v.entroDesdeLaFila(m, "praca_exp_2")
        // Cada 4 min: un rato encendido cazando y una vez apagado (5 veces en la visita).
        repeat(5) {
            repeat(6) { m.t += 20_000; v.alAbate(); v.tic(m, botLigado = true) }
            m.t += 13_000; v.tic(m, botLigado = false)
        }
        assertEquals(MandadoDePraca.Fase.DENTRO, v.fase, "sigue adentro: ${v.fallo}")
    }

    @Test fun `al cambiar de arma se olvida lo medido con la otra`() {
        val c = Municion.Consumo()
        var t = 0L; var n = 5_000
        c.observar(n, t); repeat(20) { t += 30_000; n -= 60; c.observar(n, t) }
        assertTrue((c.porHora() ?: 0.0) > 5_000)
        c.olvidar()
        assertNull(c.porHora())
        // Con instrumento: 1 flecha cada 30 s = 120/h.
        c.observar(n, t); repeat(20) { t += 30_000; n -= 1; c.observar(n, t) }
        assertEquals(120.0, c.porHora()!!, 1.0)
    }

    @Test fun `una ciudad nunca se toma por la praça`() {
        assertTrue("prontera" in Praca.CIUDADES && "payon" in Praca.CIUDADES && "prt_in" in Praca.CIUDADES)
        assertTrue("pay_fild02" !in Praca.CIUDADES)
    }

    @Test fun `la Blanca de la Cuenta cura y las monedas y el baú de la praça se conocen`() {
        assertEquals(365, Pociones.CURA[9000112])
        assertEquals(55, Pociones.CURA[9000120])
        assertEquals(9003003, Praca.BAUL)
        assertTrue(Praca.BAUL !in Praca.MONEDAS)
    }
}
