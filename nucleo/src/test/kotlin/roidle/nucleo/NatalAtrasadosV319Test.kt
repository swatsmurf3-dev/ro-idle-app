package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

/**
 * v1.319 (juego 1.2.3): después de cerrar el contrato de hoy, la caza recupera gratis los días perdidos de la Navidad (hasta 4), y se
 * reclaman con `alvo: "atrasado"` y su día (`atrasadosDoRetrato` y `camposDoPremio` del cliente).
 */
class NatalAtrasadosV319Test {
    private val ahora = Instant.parse("2026-12-22T15:00:00Z").toEpochMilli()

    private fun cuerpo(b: ByteArray) = JSONObject(String(b, 4, b.size - 4, Charsets.UTF_8))

    private fun estado(mas: JSONObject.() -> Unit): NatalDeLutie.Estado =
        NatalDeLutie.leer(JSONObject().put("v", 1).put("evento", "natal-2026").put("tipo", "estado").put("fase", "ativo").put("sinos", 0)
            .apply(mas).toString()) as NatalDeLutie.Estado

    private fun dia(d: Int, estado: String, sinos: Int) = JSONObject().put("dia", d).put("estado", estado).put("sinos", sinos)

    @Test fun `los dias recuperados listos se reclaman como atrasados, del mas nuevo al mas viejo`() {
        val e = estado {
            put("diaria", JSONObject().put("dia", 20261222).put("estado", "resgatada")
                .put("prontasDeAntes", JSONArray().put(JSONObject().put("dia", 20261219).put("sinos", 350))))
            put("atrasados", JSONObject().put("recuperados", 2).put("gratisMax", 4).put("dias", JSONArray()
                .put(dia(20261218, "pronta", 350))
                .put(dia(20261219, "pronta", 175))     // el mismo día que uno sin reclamar: primero el contrato de ese día
                .put(dia(20261220, "andando", 350))    // todavía cazando: no
                .put(dia(20261221, "pronta", 0))       // sin Campanas: no
                .put(dia(20261218, "pronta", 350))     // repetido: una vez
                .put(dia(20261222, "pronta", 350))     // hoy no es atrasado
                .put(dia(20261340, "pronta", 350))))   // día que no existe
        }
        assertEquals(listOf("diaria:20261219", "atrasado:20261219", "atrasado:20261218"), e.premios.map { it.clave })
        assertEquals("el día recuperado 18/12 (350 Campanas)", e.premios.last().texto())
    }

    @Test fun `el pedido lleva alvo atrasado y el dia`() {
        val c = CampanasDeLutie(Random(4))
        val p = c.alEstado(estado {
            put("diaria", JSONObject().put("dia", 20261222).put("estado", "resgatada"))
            put("atrasados", JSONObject().put("dias", JSONArray().put(dia(20261218, "pronta", 350))))
        }, ahora)
        val r = cuerpo(p.pedidos.single())
        assertEquals(listOf("resgatar", "atrasado", 20261218), listOf(r["acao"], r["alvo"], r["dia"]))
        assertTrue(p.lineas.single().startsWith("Navidad: reclamo el día recuperado 18/12 (350 Campanas)"))
    }
}
