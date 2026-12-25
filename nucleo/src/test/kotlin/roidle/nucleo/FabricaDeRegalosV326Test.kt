package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

/** v1.326 (Angel: «haz lo del Taller»): la Fábrica de Regalos de la Navidad, como `receitaDoBloco` y `fabricarAgora` del cliente. */
class FabricaDeRegalosV326Test {
    private val ahora = Instant.parse("2026-12-23T15:00:00Z").toEpochMilli()

    private fun cuerpo(b: ByteArray) = JSONObject(String(b, 4, b.size - 4, Charsets.UTF_8))
    private fun acciones(p: CampanasDeLutie.Paso) = p.pedidos.map { cuerpo(it).getString("acao") }

    private fun estado(papel: Int = 0, laco: Int = 0, meia: Int = 0, cristal: Int = 0, presente: Int = 0, fase: String = "ativo", etapa: Int = 2,
                       version: Any? = 1, mas: JSONObject.() -> Unit = {}): NatalDeLutie.Estado =
        NatalDeLutie.leer(JSONObject().put("v", 1).put("evento", "natal-2026").put("tipo", "estado").put("fase", fase).put("etapa", etapa).put("sinos", 0)
            .put("materiais", JSONObject().put("papel", papel).put("laco", laco).put("meia", meia).put("cristal", cristal).put("presente", presente))
            .put("versoes", JSONObject().put("colecao", 4).put("fabrica", version ?: JSONObject.NULL)).apply(mas).toString()) as NatalDeLutie.Estado

    private fun bloque(custo: JSONObject = JSONObject().put("papel", 3).put("laco", 2).put("cristal", 2).put("meia", 1), da: Int = 1, maximo: Int = 50) =
        NatalDeLutie.leer(JSONObject().put("v", 1).put("evento", "natal-2026").put("tipo", "bloco").put("bloco", "fabrica").put("versao", 1)
            .put("receitas", JSONArray().put(JSONObject().put("chave", "presente-restaurado").put("custo", custo)
                .put("produz", JSONObject().put("presente", da)).put("maximo", maximo))).toString()) as NatalDeLutie.Fabrica?

    private fun respuesta(pedido: String, ok: Boolean, codigo: String = ""): JSONObject.() -> Unit =
        { put("r", JSONObject().put("pedido", pedido).put("ok", ok).put("codigo", codigo)) }

    @Test fun `pide la receta una vez y fabrica todo lo que alcanza`() {
        val c = CampanasDeLutie(Random(1))
        val e = estado(papel = 13, laco = 8, meia = 5, cristal = 9)
        val p = c.alEstado(e, ahora)
        assertEquals("fabrica", cuerpo(p.pedidos.single()).getJSONArray("blocos").getString(0))
        assertTrue("no la pide dos veces mientras espera", c.alEstado(e, ahora + 60_000).pedidos.isEmpty())
        val f = c.alFabrica(bloque()!!, ahora + 61_000)
        val o = cuerpo(f.pedidos.single())
        assertEquals(listOf("natal-2026", "fabricar", "presente-restaurado", 4), listOf(o["evento"], o["acao"], o["chave"], o["quantidade"]))
        assertTrue(Regex("^n[A-Za-z0-9_-]{15}$").matches(o.getString("pedido")))
        assertEquals("Navidad: fabrico 4 Regalos Restaurados en la Fábrica de Regalos (12 Papel de Regalo, 8 Lazo de Regalo, 4 Calcetín Agujereado, 8 Cristal Cantor).",
            f.lineas.single())
        // Con el pedido en el aire no manda otro.
        assertTrue(c.alEstado(e, ahora + 62_000).pedidos.isEmpty())
        val r = c.alEstado(estado(papel = 1, meia = 1, cristal = 1, presente = 4, mas = respuesta(o.getString("pedido"), true)), ahora + 63_000)
        assertEquals("Navidad: fabriqué 4 Regalos Restaurados (la cuenta tiene 4).", r.lineas.single())
        assertTrue(r.pedidos.isEmpty())
        // Más tarde junta para otro: ya tiene la receta.
        val otro = c.alEstado(estado(papel = 3, laco = 2, meia = 1, cristal = 2), ahora + 1_900_000)
        assertEquals(1, cuerpo(otro.pedidos.single()).getInt("quantidade"))
        assertTrue(otro.lineas.single().startsWith("Navidad: fabrico 1 Regalo Restaurado en"))
    }

    @Test fun `no pasa del maximo del servidor ni fabrica si falta un material`() {
        assertEquals(2, bloque(maximo = 2)!!.alcanza(mapOf("papel" to 99, "laco" to 99, "meia" to 99, "cristal" to 99)))
        assertEquals(0, bloque(maximo = 0)!!.alcanza(mapOf("papel" to 99, "laco" to 99, "meia" to 99, "cristal" to 99)))
        assertEquals(0, bloque()!!.alcanza(mapOf("papel" to 99, "laco" to 99, "cristal" to 99)))
    }

    @Test fun `con la Fabrica cerrada no pide ni fabrica nada`() {
        for (e in listOf(estado(9, 9, 9, 9, etapa = 1), estado(9, 9, 9, 9, version = null), estado(9, 9, 9, 9, fase = "so-resgate"), estado(9, 9, 9, 9, fase = "encerrado")))
            assertEquals(emptyList<String>(), acciones(CampanasDeLutie(Random(2)).alEstado(e, ahora)))
        // Se cerró con la receta ya leída (el evento terminó).
        val c = CampanasDeLutie(Random(2))
        c.alEstado(estado(), ahora); c.alFabrica(bloque()!!, ahora)
        assertEquals(emptyList<String>(), acciones(c.alEstado(estado(9, 9, 9, 9, fase = "so-resgate"), ahora + 60_000)))
    }

    @Test fun `una receta que no entiende no se usa`() {
        assertNull(bloque(custo = JSONObject().put("papel", 1).put("zeny", 5000)))
        assertNull(bloque(custo = JSONObject()))
        assertNull(bloque(da = 0))
    }

    @Test fun `si el servidor no quiere espera, y con otra version pide la receta de nuevo`() {
        val c = CampanasDeLutie(Random(3))
        val e = estado(9, 9, 9, 9)
        c.alEstado(e, ahora)
        val n = cuerpo(c.alFabrica(bloque()!!, ahora).pedidos.single()).getString("pedido")
        val r = c.alEstado(estado(9, 9, 9, 9, mas = respuesta(n, false, "parte-desligada")), ahora + 1_000)
        assertEquals("Navidad: no pude fabricar 3 Regalos Restaurados (la Fábrica está en pausa).", r.lineas.single())
        assertTrue(c.alEstado(e, ahora + 3 * 3_600_000L).pedidos.isEmpty())
        assertEquals(listOf("fabricar"), acciones(c.alEstado(e, ahora + 6 * 3_600_000L + 1_000)))
        assertEquals(listOf("estado"), acciones(c.alEstado(estado(9, 9, 9, 9, version = 2), ahora + 7 * 3_600_000L)))
    }
}
