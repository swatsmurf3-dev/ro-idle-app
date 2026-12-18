package roidle.nucleo

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

/** v1.276: la Navidad Perdida de Lutie (1.2.0): la app reclama las Campanas y las canjea por la Colección. */
class NatalDeLutieV276Test {
    private val ahora = Instant.parse("2026-12-20T15:00:00Z").toEpochMilli()

    private fun cuerpo(b: ByteArray): JSONObject {
        assertEquals(EventoDelJuego.CZ, (b[0].toInt() and 0xff) or ((b[1].toInt() and 0xff) shl 8))
        return JSONObject(String(b, 4, b.size - 4, Charsets.UTF_8))
    }

    private fun estado(fase: String = "ativo", sinos: Int = 0, mas: JSONObject.() -> Unit = {}): NatalDeLutie.Estado =
        NatalDeLutie.leer(JSONObject().put("v", 1).put("evento", "natal-2026").put("tipo", "estado").put("fase", fase).put("sinos", sinos)
            .apply(mas).toString()) as NatalDeLutie.Estado

    private fun coleccion(vararg itens: JSONObject) = NatalDeLutie.leer(JSONObject().put("v", 1).put("evento", "natal-2026").put("tipo", "bloco")
        .put("bloco", "colecao").put("itens", org.json.JSONArray(itens.toList())).toString()) as NatalDeLutie.Coleccion

    private fun item(chave: String, preco: Int, estado: String = "disponivel", abre: Long = 0) =
        JSONObject().put("chave", chave).put("nome", "Prueba $chave").put("estado", estado).put("precoSinos", preco).put("abreEmMs", abre)

    @Test fun `los pedidos van por RAGIDLE_EVENTO con el evento natal-2026`() {
        cuerpo(NatalDeLutie.pedirEstado()).let { assertEquals(listOf(1, "natal-2026", "estado", 3), listOf(it["v"], it["evento"], it["acao"], it.length())) }
        assertEquals("colecao", cuerpo(NatalDeLutie.pedirEstado(conColeccion = true)).getJSONArray("blocos").getString(0))
        val r = cuerpo(NatalDeLutie.reclamar(NatalDeLutie.Premio("diaria", 20261219, 30), "nABC"))
        assertEquals(listOf("resgatar", "nABC", "diaria", 20261219), listOf(r["acao"], r["pedido"], r["alvo"], r["dia"]))
        assertTrue(!cuerpo(NatalDeLutie.reclamar(NatalDeLutie.Premio("semanal", null, 5), "n1")).has("dia"))
        val t = cuerpo(NatalDeLutie.canjear("gorro-noel", "nX"))
        assertEquals(listOf("trocar", "gorro-noel", "nX"), listOf(t["acao"], t["chave"], t["pedido"]))
        val n = NatalDeLutie.nuevoPedido(Random(1))
        assertTrue(n, Regex("^n[A-Za-z0-9_-]{15}$").matches(n))
    }

    @Test fun `lee lo listo como el cliente y deja los otros eventos`() {
        val e = estado(sinos = 12) {
            put("diaria", JSONObject().put("dia", 20261220).put("estado", "pronta").put("sinosProntos", 40)
                .put("prontasDeAntes", org.json.JSONArray().put(JSONObject().put("dia", 20261218).put("sinos", 30))
                    .put(JSONObject().put("dia", 20261220).put("sinos", 40)).put(JSONObject().put("dia", 20261219).put("sinos", 0))
                    .put(JSONObject().put("dia", 20261340).put("sinos", 9))))
            put("semanal", JSONObject().put("estado", "andando").put("sinos", 100))
            put("contratoExtra", JSONObject().put("dia", 20261220).put("estado", "pronta").put("sinos", 25).put("objetivos", org.json.JSONArray()))
        }
        assertEquals(12, e.campanas)
        assertEquals(listOf("diaria:0", "extra:20261220", "diaria:20261218"), e.premios.map { it.clave })
        assertEquals(listOf(40, 25, 30), e.premios.map { it.campanas })
        assertEquals("el contrato del 18/12 (30 Campanas)", e.premios[2].texto())
        // Cerrado, nada que reclamar; otro evento (sin «evento») no es de la Navidad.
        assertTrue(estado(fase = "encerrado") { put("diaria", JSONObject().put("estado", "pronta").put("sinosProntos", 5)) }.premios.isEmpty())
        assertNull(NatalDeLutie.leer("""{"v":1,"fase":"ativo","dias":[]}"""))
    }

    @Test fun `reclama todo una vez y despues canjea el objeto mas barato que alcanza`() {
        val c = CampanasDeLutie(Random(7))
        val e = estado(sinos = 50) { put("diaria", JSONObject().put("estado", "pronta").put("sinosProntos", 40)); put("semanal", JSONObject().put("estado", "pronta").put("sinos", 60)) }
        val p = c.alEstado(e, ahora)
        assertEquals(listOf("diaria", "semanal"), p.pedidos.map { cuerpo(it).getString("alvo") })
        assertEquals(listOf("Navidad: reclamo el Contrato del día (40 Campanas), el contrato de la semana (60 Campanas)."), p.lineas)
        // El mismo estado otra vez, antes de 2 min: no repite; pide la Colección (tiene Campanas).
        val otra = c.alEstado(e, ahora + 1_000)
        assertEquals(listOf("estado"), otra.pedidos.map { cuerpo(it).getString("acao") })
        assertTrue(cuerpo(otra.pedidos[0]).has("blocos"))
        // De la Colección: el más barato disponible que alcanza (ni el suyo, ni el caro, ni el trabado).
        val col = coleccion(item("capa", 80), item("gorro", 45), item("aura", 30, estado = "possuido"), item("cachecol", 20, abre = ahora + 3_600_000), item("xale", 10).put("precoSinos", 0))
        val canje = c.alColeccion(col, ahora + 2_000)
        assertEquals("gorro", cuerpo(canje.pedidos.single()).getString("chave"))
        assertEquals("Navidad: canjeo Prueba gorro por 45 Campanas (tengo 50).", canje.lineas.single())
        // Un canje a la vez: hasta la respuesta (o 10 s) no hay otro.
        assertTrue(c.alColeccion(col, ahora + 3_000).pedidos.isEmpty())
    }

    @Test fun `con la respuesta del canje sigue, y lo rechazado se deja`() {
        val c = CampanasDeLutie(Random(3))
        c.alEstado(estado(sinos = 100), ahora)
        val col = coleccion(item("gorro", 45), item("capa", 60))
        val pedido = cuerpo(c.alColeccion(col, ahora).pedidos.single()).getString("pedido")
        // «Ya es tuyo»: ese no vuelve; sigue con el otro.
        val r = c.alEstado(estado(sinos = 100) { put("r", JSONObject().put("pedido", pedido).put("ok", false).put("codigo", "ja-tem")) }, ahora + 1_000)
        assertEquals(listOf("Navidad: no pude canjear Prueba gorro (ya es tuyo)."), r.lineas)
        assertEquals("capa", cuerpo(c.alColeccion(col, ahora + 2_000).pedidos.single()).getString("chave"))
    }

    @Test fun `el canje hecho avisa y vuelve a mirar la Coleccion con el saldo nuevo`() {
        val c = CampanasDeLutie(Random(5))
        c.alEstado(estado(sinos = 50), ahora)
        val pedido = cuerpo(c.alColeccion(coleccion(item("gorro", 45)), ahora).pedidos.single()).getString("pedido")
        val r = c.alEstado(estado(sinos = 5) { put("r", JSONObject().put("pedido", pedido).put("ok", true)) }, ahora + 1_000)
        assertEquals("Navidad: Prueba gorro es tuyo; llega por el correo.", r.lineas.single())
        assertTrue(cuerpo(r.pedidos.single()).has("blocos"))
        // Con 5 Campanas no alcanza para nada.
        assertTrue(c.alColeccion(coleccion(item("gorro", 45, estado = "possuido"), item("capa", 60)), ahora + 2_000).pedidos.isEmpty())
    }

    @Test fun `sin Campanas, cerrado o pasado el 10 de enero no canjea`() {
        val sin = CampanasDeLutie()
        assertTrue(sin.alEstado(estado(sinos = 0), ahora).pedidos.isEmpty())
        val cerrado = CampanasDeLutie()
        assertTrue(cerrado.alEstado(estado(fase = "encerrado", sinos = 90), ahora).pedidos.isEmpty())
        assertTrue(cerrado.alColeccion(coleccion(item("gorro", 45)), ahora).pedidos.isEmpty())
        val tarde = CampanasDeLutie()
        val despues = Instant.parse("2027-01-11T03:00:00Z").toEpochMilli()
        assertTrue(tarde.alEstado(estado(fase = "so-resgate", sinos = 90), despues).pedidos.isEmpty())
        assertTrue(tarde.alColeccion(coleccion(item("gorro", 45)), despues).pedidos.isEmpty())
        // Pero hasta el 10 de enero, con «so-resgate», todavía reclama.
        val ultimo = CampanasDeLutie()
        assertEquals(1, ultimo.alEstado(estado(fase = "so-resgate") { put("semanal", JSONObject().put("estado", "pronta").put("sinos", 10)) },
            Instant.parse("2027-01-05T12:00:00Z").toEpochMilli()).pedidos.size)
    }
}
