package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.362 (la revisión de errores, el combate): lo medido de lo que pega ([AjusteMedido]) sale de los golpes a los monstruos que el bot ataca, y al
 * que no hiere no lo ataca: busca otro (v1.356, [MotorDeCaza.hiere]). Lo calculado contaba también a esos, con daño 0: en la Mazmorra de la mina
 * (F1), con un arma neutra, la Nuvem Tóxica (Fantasma 3) es 30 de cada 110, y el factor del golpe básico subía aunque pegara justo lo calculado.
 */
class LoQueNoHiereV362Test {
    private val d = DatosDelJuego.delRecurso()
    private val t = d.combate!!
    /** Un Caballero 55 con una Katana +4 (neutra). */
    private val yo = Luchador.armar(55, Atributos(60, 40, 40, 1, 40, 10), 4000, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 0x02, 4)), d, "Knight", sumarEquipo = true)
    private val bash = d.habilidad(5, 10, "Golpe Fulminante")!!
    private val mapa = "ein_dun01"
    private fun medido(dano: Long, impactos: Long, id: Int, sentido: String) = AjusteMedido.totales(JSONObject().put("filas", JSONArray().put(
        JSONObject().put("mapa", mapa).put("id", id).put("sentido", sentido).put("dano", dano).put("impactos", impactos))), mapa)
    private val spawn = d.mapas.getValue(mapa).spawn.mapNotNull { (id, n) -> d.monstruo(id, mapa)?.takeIf { !it.jefe }?.let { it to n } }
    private val hiere = spawn.filter { (m, _) -> MotorDeCaza.hiere(yo, m, listOf(bash), 0, t) }

    /** Lo que pega de media a los que ataca: lo que se ve en el juego si pega lo calculado. */
    private fun real(dano: (Pelea) -> Double): Double {
        val total = hiere.sumOf { it.second }.toDouble()
        return hiere.sumOf { (m, n) -> dano(MotorDeCaza.pelea(yo, m, t, 1.0, 100) { 0 }) * n / total }
    }

    @Test fun `en ese mapa hay uno al que no hiere`() {
        val no = (spawn - hiere.toSet()).map { it.first.id }
        assertTrue(1620 in no && hiere.isNotEmpty(), "$no")
    }

    @Test fun `el golpe basico se compara solo con los que ataca`() {
        val r = real { it.danoPorGolpe }
        val f = AjusteMedido.factores(yo, emptyList(), medido((r * 1000).toLong(), 1000, 0, "ataque básico propio"), mapa, d).single()
        assertEquals(r, f.calculado, r * 1e-9)
        assertEquals(1.0, f.factor, 0.01)
    }

    @Test fun `y lo de las habilidades igual`() {
        val r = real { EstrategiaDeHabilidades.danoPorUso(yo, it, bash, t) }
        val f = AjusteMedido.factores(yo, listOf(bash), medido((r * 1000).toLong(), 1000, 5, "propio"), mapa, d).single()
        assertEquals(r, f.calculado, r * 1e-9)
        assertEquals(1.0, f.factor, 0.01)
    }

    /** El medidor pasa su SP máximo: con él sabe qué habilidades puede usar contra cada uno. */
    @Test fun `el medidor tambien`() {
        val r = real { it.danoPorGolpe }
        val med = MedidorDeCombate()
        val nombre = { id: Int -> "#$id" }
        fun obs(dano: Long, impactos: Long) = JSONObject().put("filas", JSONArray().put(JSONObject().put("mapa", mapa).put("id", 0)
            .put("sentido", "ataque básico propio").put("dano", dano).put("impactos", impactos)))
        assertTrue(!med.actualizar(yo, emptyList(), obs(0, 0), mapa, d, emptySet(), nombre, spMax = 300))
        assertTrue(med.actualizar(yo, emptyList(), obs((r * 1000).toLong(), 1000), mapa, d, emptySet(), nombre, spMax = 300))
        assertEquals(1.0, med.factores.getValue(AjusteMedido.BASICO), 0.01)
    }
}
