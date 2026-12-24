package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

/**
 * v1.293 (Angel: «compra primero el mineral»): las Campanas de Lutie van primero al Oridecon y al Elunium de la Cuenta de la Tienda de
 * Campanas, después a las Galletas de jengibre que se van a comer y, con lo que sobre, a la Colección.
 */
class NatalDeLutieV293Test {
    private val ahora = Instant.parse("2026-12-20T15:00:00Z").toEpochMilli()

    private fun cuerpo(b: ByteArray): JSONObject = JSONObject(String(b, 4, b.size - 4, Charsets.UTF_8))

    private fun estado(fase: String = "ativo", sinos: Int = 0, mas: JSONObject.() -> Unit = {}): NatalDeLutie.Estado =
        NatalDeLutie.leer(JSONObject().put("v", 1).put("evento", "natal-2026").put("tipo", "estado").put("fase", fase).put("sinos", sinos)
            .apply(mas).toString()) as NatalDeLutie.Estado

    private fun oferta(chave: String, itemId: Int, nome: String, cantidad: Int, preco: Int, limite: Int, restantes: Int, presoA: String? = "conta") =
        JSONObject().put("chave", chave).put("itemId", itemId).put("nome", nome).put("quantidade", cantidad).put("precoSinos", preco)
            .put("limite", limite).put("restantes", restantes).put("passaNaFamilia", true).apply { presoA?.let { put("presoA", it) } }

    private fun oridecon(restantes: Int = 5) = oferta("oridecon-da-conta", 9000124, "Oridecon da Conta", 100, 150, 5, restantes)
    private fun elunium(restantes: Int = 5) = oferta("elunium-da-conta", 9000125, "Elunium da Conta", 100, 150, 5, restantes)
    private val selo = oferta("selo-de-runa", 9000200, "Selo de Runa", 1, 100, 5, 5)
    private val boleto = oferta("ticket-praca-exp", 9000201, "Ticket da Praça de EXP", 1, 250, 3, 3)
    private val moeda = oferta("moeda-de-mvp", 9000202, "Moeda de MVP", 1, 675, 2, 2)

    private fun biscoito(hoje: Int = 0, valeAte: Long = 1_799_636_400_000L) = JSONObject().put("chave", "biscoito-de-gengibre").put("itemId", 12232)
        .put("nome", "Biscoito de Gengibre").put("efeito", "+20% de EXP de base por 30 minutos").put("precoSinos", 15).put("limiteDoDia", 3)
        .put("compradosHoje", hoje).put("valeAteMs", valeAte).put("presoA", "personagem")

    private fun item(chave: String, preco: Int) = JSONObject().put("chave", chave).put("nome", "Prueba $chave").put("estado", "disponivel").put("precoSinos", preco)

    private fun bloque(tienda: List<JSONObject> = emptyList(), galleta: JSONObject? = null, vararg itens: JSONObject) =
        NatalDeLutie.leer(JSONObject().put("v", 1).put("evento", "natal-2026").put("tipo", "bloco").put("bloco", "colecao").put("versao", 3)
            .put("itens", JSONArray(itens.toList())).put("lojaDeSinos", JSONArray(tienda))
            .apply { galleta?.let { put("loja", JSONArray().put(it)) } }.toString()) as NatalDeLutie.Coleccion

    /** Las Campanas, con el estado abierto (sin premios por reclamar). */
    private fun conCampanas(sinos: Int, c: CampanasDeLutie = CampanasDeLutie(Random(11))) = c.also { it.alEstado(estado(sinos = sinos), ahora) }

    @Test fun leeLaTiendaYLaGalletaComoElCliente() {
        val b = bloque(listOf(oridecon(restantes = 9), elunium(), selo,
            oferta("sin-precio", 1, "Algo", 1, 0, 5, 5), oferta("sin-cantidad", 2, "Algo", 0, 10, 5, 5),
            oferta("atado-a-otro", 3, "Algo", 1, 10, 5, 5, presoA = "guilda"), oferta("sin-atar", 4, "Algo", 1, 10, 5, 5, presoA = null)),
            biscoito(hoje = 7), item("gorro", 45))
        assertEquals(listOf("oridecon-da-conta", "elunium-da-conta", "selo-de-runa"), b.tienda.map { it.chave })
        // Los restantes, nunca más que el límite (`Math.min(limite, restantes)` del cliente).
        assertEquals(NatalDeLutie.Oferta("oridecon-da-conta", 9000124, "Oridecon da Conta", 100, 150, 5, 5), b.tienda[0])
        assertEquals(listOf(true, true, false), b.tienda.map { it.esMineral })
        // Por el nombre también: un paquete de mineral que no está en la lista de números.
        assertTrue(NatalDeLutie.Oferta("x", 0, "Pack Oridecon da Conta (50)", 1, 80, 2, 2).esMineral)
        assertEquals(NatalDeLutie.Galleta("biscoito-de-gengibre", 12232, "Biscoito de Gengibre", 15, 3, 3, 1_799_636_400_000L), b.galleta)
        assertEquals(listOf("gorro"), b.objetos.map { it.chave })
        // Sin la tienda en el bloque (como en la v1.286), nada.
        val viejo = NatalDeLutie.leer("""{"v":1,"evento":"natal-2026","tipo":"bloco","bloco":"colecao","itens":[]}""") as NatalDeLutie.Coleccion
        assertTrue(viejo.tienda.isEmpty()); assertNull(viejo.galleta)
        // La pausa de la tienda (`lojaEmPausa` del cliente): solo con `partes.loja.ligada` false.
        assertTrue(estado(sinos = 5) { put("partes", JSONObject().put("loja", JSONObject().put("ligada", false))) }.tiendaEnPausa)
        assertFalse(estado(sinos = 5) { put("partes", JSONObject().put("loja", JSONObject().put("ligada", true))) }.tiendaEnPausa)
        assertFalse(estado(sinos = 5).tiendaEnPausa)
    }

    @Test fun primeroElMineralElQueMasQuedePorComprar() {
        val c = conCampanas(400)
        val p = c.alColeccion(bloque(listOf(selo, moeda, oridecon(), elunium()), biscoito(), item("gorro", 45)), ahora)
        val pedido = cuerpo(p.pedidos.single())
        assertEquals(listOf("trocar", "oridecon-da-conta"), listOf(pedido.getString("acao"), pedido.getString("chave")))
        assertEquals("Navidad: compro 100 Oridecon de la Cuenta por 150 Campanas en la Tienda de Campanas (tengo 400; van 1 de 5).", p.lineas.single())
        // Llega: lo dice y vuelve a mirar la Colección con el saldo nuevo.
        val r = c.alEstado(estado(sinos = 250) { put("r", JSONObject().put("pedido", pedido.getString("pedido")).put("ok", true)) }, ahora + 1_000)
        assertEquals("Navidad: compré 100 Oridecon de la Cuenta; llega por el correo.", r.lineas.single())
        assertTrue(cuerpo(r.pedidos.single()).has("blocos"))
        // Ahora queda más Elunium que Oridecon: el Elunium.
        val e = c.alColeccion(bloque(listOf(selo, moeda, oridecon(restantes = 4), elunium()), biscoito(), item("gorro", 45)), ahora + 2_000)
        assertEquals("elunium-da-conta", cuerpo(e.pedidos.single()).getString("chave"))
        assertEquals("Navidad: compro 100 Elunium de la Cuenta por 150 Campanas en la Tienda de Campanas (tengo 250; van 1 de 5).", e.lineas.single())
    }

    @Test fun sinCampanasParaElMineralLasGuarda() {
        val c = conCampanas(100)
        val b = bloque(listOf(oridecon(restantes = 2)), biscoito(), item("gorro", 45))
        val p = c.alColeccion(b, ahora)
        assertTrue("ni la Galleta ni la Colección", p.pedidos.isEmpty())
        assertEquals("Navidad: guardo las Campanas para el mineral de la Tienda de Campanas (tengo 100; el próximo cuesta 150).", p.lineas.single())
        // Lo dice una vez por saldo.
        assertTrue(c.alColeccion(b, ahora + 60_000).lineas.isEmpty())
        c.alEstado(estado(sinos = 130), ahora + 120_000)
        assertEquals(1, c.alColeccion(b, ahora + 130_000).lineas.size)
    }

    @Test fun sinMineralLaGalletaQueSeComeYDespuesLaColeccion() {
        val agotado = listOf(oridecon(restantes = 0), elunium(restantes = 0), selo)
        val c = conCampanas(60)
        val p = c.alColeccion(bloque(agotado, biscoito(hoje = 1), item("gorro", 45)), ahora, galletas = 0, comeGalletas = true)
        assertEquals("biscoito-de-gengibre", cuerpo(p.pedidos.single()).getString("chave"))
        assertEquals("Navidad: compro una Galleta de jengibre por 15 Campanas en la Tienda de Campanas (tengo 60; hoy van 2 de 3).", p.lineas.single())
        // Con las 3 de hoy compradas, la Colección.
        val col = conCampanas(60).alColeccion(bloque(agotado, biscoito(hoje = 3), item("gorro", 45)), ahora)
        assertEquals("Navidad: canjeo Prueba gorro por 45 Campanas (tengo 60).", col.lineas.single())
        // Con 3 sin comer en la mochila, o en el tope de la EXP de base, tampoco.
        assertEquals("gorro", cuerpo(conCampanas(60).alColeccion(bloque(agotado, biscoito(), item("gorro", 45)), ahora, galletas = 3).pedidos.single()).getString("chave"))
        assertEquals("gorro", cuerpo(conCampanas(60).alColeccion(bloque(agotado, biscoito(), item("gorro", 45)), ahora, comeGalletas = false).pedidos.single()).getString("chave"))
        // Ni la que ya no se come (`valeAteMs` pasado).
        assertEquals("gorro", cuerpo(conCampanas(60).alColeccion(bloque(agotado, biscoito(valeAte = ahora), item("gorro", 45)), ahora).pedidos.single()).getString("chave"))
    }

    /** Desde la v1.334 los boletos y la Moneda de MVP sí se compran (después del mineral y la Galleta): `CampanasParaLosMvpV334Test`. */
    @Test fun elSelloNoSeCompra() {
        val c = conCampanas(2_000)
        assertTrue(c.alColeccion(bloque(listOf(oridecon(restantes = 0), elunium(restantes = 0), selo), biscoito(hoje = 3)), ahora).pedidos.isEmpty())
        assertEquals("ticket-praca-exp", cuerpo(conCampanas(2_000).alColeccion(bloque(listOf(oridecon(restantes = 0), selo, moeda, boleto), biscoito(hoje = 3)), ahora).pedidos.single()).getString("chave"))
    }

    @Test fun laGalletaDeHoyAgotadaVuelveManana() {
        val c = conCampanas(100)
        val b = bloque(emptyList(), biscoito(), item("gorro", 45))
        val pedido = cuerpo(c.alColeccion(b, ahora).pedidos.single()).getString("pedido")
        val r = c.alEstado(estado(sinos = 100) { put("r", JSONObject().put("pedido", pedido).put("ok", false).put("codigo", "teto")) }, ahora + 1_000)
        assertEquals("Navidad: no pude comprar Galleta de jengibre (ya compré las de hoy).", r.lineas.single())
        // Hasta la medianoche de Brasilia, la Colección; después, otra vez la Galleta.
        assertEquals("gorro", cuerpo(c.alColeccion(b, ahora + 2_000).pedidos.single()).getString("chave"))
        val manana = NatalDeLutie.mananaMs(ahora)
        assertEquals(Instant.parse("2026-12-21T03:00:00Z").toEpochMilli(), manana)
        assertEquals("biscoito-de-gengibre", cuerpo(c.alColeccion(b, manana + 60_000).pedidos.single()).getString("chave"))
    }

    @Test fun elMineralQueLlegoAlLimiteNoSeVuelveAPedir() {
        val c = conCampanas(400)
        val b = bloque(listOf(oridecon(), elunium(restantes = 4)), null, item("gorro", 45))
        val pedido = cuerpo(c.alColeccion(b, ahora).pedidos.single()).getString("pedido")
        val r = c.alEstado(estado(sinos = 400) { put("r", JSONObject().put("pedido", pedido).put("ok", false).put("codigo", "teto")) }, ahora + 1_000)
        assertEquals("Navidad: no pude comprar 100 Oridecon de la Cuenta (ya compré todas las del evento).", r.lineas.single())
        assertEquals("elunium-da-conta", cuerpo(c.alColeccion(b, ahora + 2_000).pedidos.single()).getString("chave"))
    }

    @Test fun unMineralRechazadoPorOtraCosaNoTrabaLoDemas() {
        val c = conCampanas(400)
        val b = bloque(listOf(oridecon(restantes = 1)), null, item("gorro", 45))
        val pedido = cuerpo(c.alColeccion(b, ahora).pedidos.single()).getString("pedido")
        c.alEstado(estado(sinos = 400) { put("r", JSONObject().put("pedido", pedido).put("ok", false).put("codigo", "correio-cheio")) }, ahora + 1_000)
        assertEquals("gorro", cuerpo(c.alColeccion(b, ahora + 2_000).pedidos.single()).getString("chave"))
        // Pasados los 30 min, otra vez el mineral.
        c.alEstado(estado(sinos = 400), ahora + 3_000)
        assertEquals("oridecon-da-conta", cuerpo(c.alColeccion(b, ahora + CampanasDeLutie.CADA_MS + 5_000).pedidos.single()).getString("chave"))
    }

    @Test fun conLaTiendaEnPausaNoCompraNada() {
        val c = CampanasDeLutie(Random(2))
        val pausa = c.alEstado(estado(sinos = 500) { put("partes", JSONObject().put("loja", JSONObject().put("ligada", false))) }, ahora)
        assertTrue("ni pide la Colección", pausa.pedidos.isEmpty())
        assertTrue(c.alColeccion(bloque(listOf(oridecon()), biscoito(), item("gorro", 45)), ahora + 1_000).pedidos.isEmpty())
        // Vuelve la tienda: pide la Colección y compra el mineral.
        val vuelve = c.alEstado(estado(sinos = 500), ahora + 2_000)
        assertTrue(cuerpo(vuelve.pedidos.single()).has("blocos"))
        assertEquals("oridecon-da-conta", cuerpo(c.alColeccion(bloque(listOf(oridecon()), biscoito(), item("gorro", 45)), ahora + 3_000).pedidos.single()).getString("chave"))
    }
}
