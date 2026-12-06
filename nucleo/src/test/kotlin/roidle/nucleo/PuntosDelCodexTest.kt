package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v1.182: los puntos del Codex se gastan solos en los atributos que sirven al papel de cada personaje. */
class PuntosDelCodexTest {
    /** Lo que cuesta cada nivel según la guía del juego (1, 2, 4… 436 en total para el 20). */
    private val costos = listOf(1, 2, 4, 6, 8, 10, 12, 14, 16, 18, 21, 24, 27, 30, 33, 36, 39, 42, 45, 48)

    private fun eje(eje: String, nivel: Int, porNivel: Int, recusa: String? = null) = JSONObject().put("eixo", eje).put("nivel", nivel)
        .put("custoDoProximo", if (nivel >= 20) JSONObject.NULL else costos[nivel]).put("recusa", recusa ?: JSONObject.NULL).put("porNivel", porNivel)

    private fun retrato(rev: Int, disponibles: Int, vararg ejes: JSONObject) = JSONObject().put("v", 2).put("rev", rev).put("tetoDeNivel", 20)
        .put("pontos", JSONObject().put("disponiveis", disponibles).put("ganhos", 50).put("gastos", 10)).put("eixos", JSONArray(ejes.toList()))

    @Test fun `lee el retrato y aplica los parciales en orden`() {
        val e = assertNotNull(PuntosDelCodex.leer(retrato(5, 7, eje("ataque", 2, 50), eje("aspd", 0, 25), eje("hpMax", 20, 50, "eixo-no-teto"))))
        assertEquals(5, e.rev); assertEquals(7, e.disponibles); assertEquals(20, e.tope)
        assertEquals(listOf("ataque", "aspd", "hpMax"), e.ejes.map { it.eje })
        assertEquals(4, e.ejes[0].costo); assertNull(e.ejes[2].costo); assertEquals("eixo-no-teto", e.ejes[2].recusa)
        // Un parcial en orden reemplaza lo que trae en «campos».
        val p = JSONObject().put("v", 3).put("de", 5).put("rev", 6)
            .put("campos", JSONObject().put("eixos", JSONArray(listOf(eje("ataque", 3, 50)))).put("pontos", JSONObject().put("disponiveis", 3)))
        val e2 = assertNotNull(PuntosDelCodex.aplicar(e, p))
        assertEquals(6, e2.rev); assertEquals(3, e2.disponibles); assertEquals(3, e2.ejes.single().nivel)
        // Uno sin «campos» (otras cosas del Codex) solo mueve la revisión.
        assertEquals(e.ejes, assertNotNull(PuntosDelCodex.aplicar(e, JSONObject().put("v", 3).put("de", 5).put("rev", 9))).ejes)
        // Fuera de orden: hay que pedir el retrato.
        assertNull(PuntosDelCodex.aplicar(e, JSONObject().put("v", 3).put("de", 4).put("rev", 5)))
        // Lo que no es retrato no se lee como tal (las páginas de especies son v: 4).
        assertNull(PuntosDelCodex.leer(JSONObject().put("v", 4).put("tipo", "especies")))
    }

    @Test fun `elige por papel lo que mas da por punto y guarda si no alcanza`() {
        val e = assertNotNull(PuntosDelCodex.leer(retrato(1, 7, eje("ataque", 2, 50), eje("aspd", 0, 25), eje("ataqueMagico", 0, 50),
            eje("hpMax", 20, 50, "eixo-no-teto"))))
        // El que pega con armas: Velocidad de ataque Nv 1 (0,25 % × 0,8 por 1 punto) antes que Ataque físico Nv 3 (0,5 % por 4 puntos);
        // el ataque mágico no le sirve, y el HP máximo está en el tope.
        assertEquals("aspd", PuntosDelCodex.siguiente(e, PuntosDelCodex.pesos(Rol.CUERPO, false))?.eje)
        // El mago: Ataque mágico.
        assertEquals("ataqueMagico", PuntosDelCodex.siguiente(e, PuntosDelCodex.pesos(Rol.MAGO, true))?.eje)
        // Sin puntos para el mejor, se guardan (no compra otro que rinde menos).
        val solo = assertNotNull(PuntosDelCodex.leer(retrato(1, 3, eje("ataque", 2, 50), eje("hpMax", 0, 50))))
        assertNull(PuntosDelCodex.siguiente(solo, mapOf("ataque" to 1.0, "hpMax" to 0.01)))
        // Si el servidor dice que no hay puntos para ese, tampoco.
        val sinPunto = assertNotNull(PuntosDelCodex.leer(retrato(1, 9, eje("ataque", 2, 50, "sem-ponto"))))
        assertNull(PuntosDelCodex.siguiente(sinPunto, PuntosDelCodex.pesos(Rol.CUERPO, false)))
        // v1.190: el mejor trabado por otra regla (no por puntos) no guarda los puntos para siempre: se compra el siguiente.
        val trabado = assertNotNull(PuntosDelCodex.leer(retrato(1, 11, eje("aspd", 0, 25, "nivel-do-personagem"), eje("ataque", 2, 50))))
        assertEquals("ataque", PuntosDelCodex.siguiente(trabado, PuntosDelCodex.pesos(Rol.CUERPO, false))?.eje)
        // El apoyo y ataque de la línea del Acólito mezcla apoyo con magia; el Monje, con armas.
        assertTrue(PuntosDelCodex.claseMagica(8) && !PuntosDelCodex.claseMagica(15))
        assertTrue((PuntosDelCodex.pesos(Rol.APOYO_ATAQUE, true)["ataqueMagico"] ?: 0.0) > 0.0)
        assertEquals(0.0, PuntosDelCodex.pesos(Rol.APOYO_ATAQUE, false)["ataqueMagico"] ?: 0.0, 0.11)
    }

    @Test fun `con los puntos de un rato reparte entre los atributos de su papel`() {
        // 120 puntos para el que pega con armas, gastados como lo haría la sesión, con los costos de la guía.
        val niveles = HashMap<String, Int>()
        val porNivel = mapOf("ataque" to 50, "ataqueMagico" to 50, "defesa" to 50, "defesaMagica" to 50, "regenHp" to 300, "regenSp" to 300,
            "hpMax" to 50, "spMax" to 100, "aspd" to 25)
        var puntos = 120
        val pesos = PuntosDelCodex.pesos(Rol.CUERPO, false)
        while (true) {
            val e = PuntosDelCodex.Estado(1, puntos, porNivel.map { (k, v) -> val n = niveles[k] ?: 0
                PuntosDelCodex.Eje(k, n, if (n >= 20) null else costos[n], if (n >= 20) "eixo-no-teto" else null, v, null) }, 20)
            val x = PuntosDelCodex.siguiente(e, pesos) ?: break
            puntos -= x.costo!!; niveles[x.eje] = x.nivel + 1
        }
        // Ataque físico va adelante, varios atributos útiles reciben puntos y el ataque mágico ninguno; no sobran más de los que guarda.
        assertEquals(niveles.maxByOrNull { it.value }?.key, "ataque")
        assertTrue(niveles.filterValues { it > 0 }.size >= 4, "reparte: $niveles")
        assertEquals(0, niveles["ataqueMagico"] ?: 0)
        assertTrue(puntos in 0..20, "sobran $puntos: $niveles")
    }
}
