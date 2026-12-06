package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** v1.192: el daño de cada habilidad corregido con lo que se ve en el juego. */
class AjusteMedidoTest {
    private val d = DatosDelJuego.delRecurso()
    private val yo = Luchador.armar(55, Atributos(60, 40, 40, 1, 40, 10), 4000, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 0x02, 4)), d, "Knight", sumarEquipo = true)
    private val bash = d.habilidad(5, 10, "Golpe")!!
    private val mapa = d.mapas.keys.first { m -> d.mapas[m]!!.spawn.any { (id, _) -> d.monstruos[id]?.jefe == false } }

    private fun obs(dano: Long, impactos: Long, id: Int = 5, enMapa: String = mapa, sentido: String = "propio") = JSONObject().put("filas", JSONArray().put(
        JSONObject().put("mapa", enMapa).put("id", id).put("sentido", sentido).put("dano", dano).put("impactos", impactos)))
    private fun observado(dano: Long, impactos: Long, id: Int = 5, enMapa: String = mapa) = AjusteMedido.totales(obs(dano, impactos, id, enMapa), mapa)

    private fun calculado(): Double = AjusteMedido.factores(yo, listOf(bash), observado(1_000_000, 1000), mapa, d).single().calculado

    /** Con muestra suficiente el factor sigue a lo medido, acotado y acercado a 1. */
    @Test fun sigueLoMedido() {
        val c = calculado()
        val f = AjusteMedido.factores(yo, listOf(bash), observado((2 * c * 1000).toLong(), 1000), mapa, d).single()
        assertTrue(f.factor in 1.9..2.0, f.toString())
        val poco = AjusteMedido.factores(yo, listOf(bash), observado((2 * c * 30).toLong(), 30), mapa, d).single()
        assertTrue(poco.factor in 1.2..1.4, poco.toString())
        assertEquals(AjusteMedido.MAXIMO, AjusteMedido.factores(yo, listOf(bash), observado((10 * c * 1000).toLong(), 1000), mapa, d).single().factor)
    }

    /** Sin muestra, en otro mapa o de otra habilidad no ajusta. */
    @Test fun sinMuestraNoAjusta() {
        assertTrue(AjusteMedido.factores(yo, listOf(bash), observado(5000, 10), mapa, d).isEmpty())
        assertTrue(AjusteMedido.factores(yo, listOf(bash), observado(500_000, 1000, enMapa = "otro_mapa"), mapa, d).isEmpty())
        assertTrue(AjusteMedido.factores(yo, listOf(bash), observado(500_000, 1000, id = 7), mapa, d).isEmpty())
    }

    /** El golpe básico y el daño recibido también se miden, y la ventana empieza de nuevo al cambiar el filtro. */
    @Test fun basicoRecibidoYVentanas() {
        val med = MedidorDeCombate()
        val nombre = { id: Int -> "#$id" }
        // La primera lectura abre la ventana: todavía nada.
        assertTrue(!med.actualizar(yo, listOf(bash), obs(0, 0, 0, sentido = "ataque básico recibido"), mapa, d, emptySet(), nombre))
        val f = AjusteMedido.factores(yo, emptyList(), AjusteMedido.totales(obs(1_000_000, 1000, 0, sentido = "ataque básico propio"), mapa), mapa, d).single()
        assertEquals(AjusteMedido.BASICO, f.skill)
        assertTrue(med.actualizar(yo, emptyList(), obs((f.calculado * 1.5 * 500).toLong(), 500, 0, sentido = "ataque básico propio"), mapa, d, emptySet(), nombre))
        assertTrue(med.factores.getValue(AjusteMedido.BASICO) in 1.4..1.5)
        // Otro filtro: ventana nueva (lo aprendido se queda).
        assertTrue(!med.actualizar(yo, emptyList(), obs(1, 1000, 0, sentido = "ataque básico propio"), mapa, d, setOf(1002), nombre))
        assertTrue(med.factores.containsKey(AjusteMedido.BASICO))
        val conBasico = AjusteMedido.aplicar(yo, med.factores)
        assertTrue(conBasico.basicoMedido > 1.0)
        // Se guarda y se lee.
        val otro = MedidorDeCombate().also { it.desdeTexto(med.aTexto()) }
        assertEquals(med.factores, otro.factores)
    }

    /** v1.199: los lanzamientos que se cortan (otro mató al monstruo durante la carga) bajan el daño por lanzamiento. */
    @Test fun lanzamientosCortados() {
        val c = calculado()
        val filas = JSONArray()
            .put(JSONObject().put("mapa", mapa).put("id", 5).put("sentido", "propio").put("inicios", 2000))
            .put(JSONObject().put("mapa", mapa).put("id", 5).put("sentido", "propio").put("dano", (c * 1000).toLong()).put("impactos", 1000))
        val f = AjusteMedido.factores(yo, listOf(bash), AjusteMedido.totales(JSONObject().put("filas", filas), mapa), mapa, d).single()
        assertEquals(0.5, f.llegan, 1e-9)
        assertTrue(f.factor in 0.5..0.6, f.toString())
    }

    /** El factor multiplica el daño de la habilidad en los cálculos. */
    @Test fun multiplicaElDano() {
        val p = MotorDeCaza.pelea(yo, d.monstruos.values.first { !it.jefe }, d.combate!!, 1.0, 100) { 0 }
        val antes = EstrategiaDeHabilidades.danoPorUso(yo, p, bash, d.combate!!)
        val despues = EstrategiaDeHabilidades.danoPorUso(AjusteMedido.aplicar(yo, mapOf(5 to 1.5)), p, bash, d.combate!!)
        assertEquals(antes * 1.5, despues, 1e-6)
    }
}
