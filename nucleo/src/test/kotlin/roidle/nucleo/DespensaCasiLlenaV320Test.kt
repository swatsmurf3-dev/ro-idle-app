package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals

/**
 * v1.320: con la Despensa casi llena, lo que entra (menos de [Despensa.MINIMO]) no se guarda. Antes se miraba el mínimo en lo que sobra
 * de la mochila y no en lo que de verdad se guarda: con 997 de 1000 se guardaban 3, y como el homúnculo come primero de la Despensa,
 * en cada revisión (cada media hora) se volvían a pedir 2 o 3 comidas, lo que [Despensa.MINIMO] dice que no se hace.
 */
class DespensaCasiLlenaV320Test {
    private fun conGuardadas(n: Int): Despensa.Estado = Despensa.leer(JSONObject().put("v", 1).put("tem", true).put("intimidade", 456)
        .put("faixa", 4).put("horasAteLeal", 3.5).put("evoluido", false).put("leal", false).put("pedra", true)
        .put("total", n).put("teto", 1000).put("aceitas", JSONArray(listOf(537, 912, 910, 911, 9002101)))
        .put("despensa", JSONArray(listOf(JSONArray(listOf(537, n))))).put("comida", 537).put("horasDeComida", 12.0)
        .put("naMochila", 200).toString())!!

    @Test fun `con menos lugar que el minimo no se guarda`() {
        assertEquals(0, Despensa.aGuardar(conGuardadas(997), 200, 0), "entran 3: menos que el mínimo")
        assertEquals(0, Despensa.aGuardar(conGuardadas(991), 200, 0), "entran 9")
    }

    @Test fun `con lugar para el minimo o mas se guarda lo que entra`() {
        assertEquals(10, Despensa.aGuardar(conGuardadas(990), 200, 0))
        assertEquals(50, Despensa.aGuardar(conGuardadas(950), 200, 0))
        assertEquals(190, Despensa.aGuardar(conGuardadas(100), 200, 0))
    }
}
