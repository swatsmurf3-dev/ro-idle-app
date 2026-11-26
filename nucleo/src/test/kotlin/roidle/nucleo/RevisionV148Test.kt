package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v148: el arquero que pasó la noche sin flechas (STRILE, 293 abates en 7 h 22 min). */
class RevisionV148Test {
    private val datos = DatosDelJuego.delRecurso()
    private val arquero = Luchador.armar(25, Atributos(4, 15, 7, 1, 37, 1), 350, emptyMap(), listOf(EnMochila(1, 1701, 5, 1, 2, 0)), datos)
    private val tienda = datos.tiendas.first { t -> t.items.keys.any { it in Municion.FLECHAS.keys } && t.mapa == "prontera" }

    @Test fun `con poco zeny compra las flechas que más tiros dan y con zeny de sobra las que más hieren`() {
        val porDano = assertNotNull(Municion.elegir(tienda, "Bow", "pay_fild02", arquero, datos))
        // Con zeny de sobra para 1200 de cualquiera, lo mismo que sin presupuesto.
        assertEquals(porDano.tipo.id, Municion.elegir(tienda, "Bow", "pay_fild02", arquero, datos, presupuesto = 1_000_000, objetivo = 1200)!!.tipo.id)
        if (porDano.precio > 2) {
            // Con 300 z: 150 flechas de 2 z dan más daño en total que 50 de 6 z.
            val pobre = assertNotNull(Municion.elegir(tienda, "Bow", "pay_fild02", arquero, datos, presupuesto = 300, objetivo = 1200))
            assertTrue(pobre.precio < porDano.precio, "con poco zeny eligió ${pobre.tipo.id} a ${pobre.precio} z")
            assertTrue("no alcanza" in pobre.razon)
        }
    }

    @Test fun `el tope de gasto es el que se pide y nunca pasa del zeny`() {
        assertEquals(375, Municion.cantidad(600.0, 2, 1, 1_000, Long.MAX_VALUE, gastoMax = 750))
        assertEquals(500, Municion.cantidad(600.0, 2, 1, 1_000, Long.MAX_VALUE, gastoMax = 5_000))
        // Por omisión, un tercio (como antes).
        assertEquals(50, Municion.cantidad(600.0, 2, 1, 300, Long.MAX_VALUE))
        assertEquals(0, Municion.cantidad(600.0, 2, 1, 1_000, Long.MAX_VALUE, gastoMax = -5))
    }

    @Test fun `el gasto medido cuenta solo lo disparado mientras tenía flechas`() {
        val c = Municion.Consumo()
        assertNull(c.porHora())
        var t = 1_000_000L
        var n = 2_000
        c.observar(n, t)
        // 6 min disparando 50 cada 30 s = 100 por minuto.
        repeat(12) { t += 30_000; n -= 50; c.observar(n, t) }
        assertEquals(6_000.0, c.porHora()!!, 1.0)
        // Compró: ese tramo no se mide (ni tiempo ni flechas) y el ritmo sigue igual.
        t += 30_000; n += 1_000; c.observar(n, t)
        assertEquals(6_000.0, c.porHora()!!, 1.0)
        // Y sigue midiendo desde la compra.
        t += 30_000; n -= 25; c.observar(n, t)
        assertEquals(625 * 60.0 / 6.5, c.porHora()!!, 1.0)
        // Sin flechas, el tiempo parado no baja el ritmo.
        val vacio = Municion.Consumo()
        vacio.observar(0, 0); repeat(20) { vacio.observar(0, (it + 1) * 30_000L) }
        assertNull(vacio.porHora())
        // Tras un mandado (reiniciar), el tramo largo no se mide.
        c.reiniciar(); t += 20 * 60_000; val antes = c.porHora(); c.observar(100, t)
        assertEquals(antes, c.porHora())
    }

    @Test fun `Concentrar del arquero no pausa la Ráfaga de Flechas por el SP`() {
        val arq = JSONObject("""{"modoDeAtaque":"skills-e-basico","skills":{"geral":[{"skillId":46}]},"suporte":{"lista":[{"skillId":45,"destino":"eu","gatilho":"manter"}]}}""")
        assertTrue(!ConfigDeRol.reservarSp(arq, JSONObject(), 5, 67))
        assertEquals("skills-e-basico", EditarConfig.modo(arq))
        // Una pausa vieja se levanta aunque el SP esté bajo.
        val pausado = JSONObject("""{"modoDeAtaque":"apenas-basico","skills":{"geral":[{"skillId":46}]},"suporte":{"lista":[{"skillId":45,"destino":"eu","gatilho":"manter"}]}}""")
        assertTrue(!ConfigDeRol.reservarSp(pausado, pausado, 10, 67))
        assertEquals("skills-e-basico", EditarConfig.modo(pausado))
        // Quien se cura sola (Curar sobre sí) sí guarda SP; y el apoyo al grupo, también.
        val cura = JSONObject("""{"modoDeAtaque":"skills-e-basico","skills":{"geral":[{"skillId":156}]},"suporte":{"lista":[{"skillId":28,"destino":"eu","gatilho":"hp"}]}}""")
        assertTrue(ConfigDeRol.reservarSp(cura, JSONObject(), 0, 300))
        val grupo = JSONObject("""{"modoDeAtaque":"skills-e-basico","skills":{"geral":[{"skillId":156}]},"suporte":{"lista":[{"skillId":34,"destino":"grupo","gatilho":"manter"}]}}""")
        assertTrue(ConfigDeRol.reservarSp(grupo, JSONObject(), 0, 300))
    }

    @Test fun `las monedas de la Praça de Zeny valen lo que paga el NPC y pesan 0`() {
        // 10 Monedas de Poring (50 z), 3 Bolsas (500 z) y 2 Barras de Midgard (5.000 z); el Baú no cuenta (se abre, no se vende).
        val m = listOf(EnMochila(2, 9003000, 3, 10, 0, 0), EnMochila(3, 9003001, 3, 3, 0, 0), EnMochila(4, 9003002, 3, 2, 0, 0),
            EnMochila(5, 9003003, 2, 1, 0, 0), EnMochila(6, 920, 3, 40, 0, 0))
        assertEquals(500L + 1_500 + 10_000, Praca.valorMonedas(m, datos))
        assertTrue(Praca.MONEDAS.all { (datos.objeto(it)?.peso ?: -1) == 0 && (datos.objeto(it)?.ventaNpc ?: 0) > 0 })
        assertTrue(Praca.valorMonedas(m, datos) >= Praca.VENDER_MONEDAS_DESDE)
        assertEquals(0L, Praca.valorMonedas(listOf(EnMochila(6, 920, 3, 40, 0, 0)), datos))
    }

    @Test fun `de Arquero con arco no avisa que la build de bardo pide instrumento`() {
        val bardo = datos.builds.first { it.id == "bardo-suporte" }
        assertTrue(LecturaCombate.avisos(bardo, "Bow", false, null, 60, 67, clase = 3).none { "no coinciden" in it })
        // Ya de Bardo, sí.
        assertTrue(LecturaCombate.avisos(bardo, "Bow", false, null, 60, 67, clase = 19).any { "no coinciden" in it })
        // Sin la clase, como antes.
        assertTrue(LecturaCombate.avisos(bardo, "Bow", false, null, 60, 67).any { "no coinciden" in it })
    }
}
