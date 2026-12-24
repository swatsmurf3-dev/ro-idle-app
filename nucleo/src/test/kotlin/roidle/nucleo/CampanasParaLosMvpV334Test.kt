package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.random.Random

/**
 * v1.334 (Angel: «La número 6 me interesa»): después del mineral y la Galleta, las Campanas de Lutie van a lo de las plazas y los MVP de la
 * Tienda de Campanas (los Boletos de la Plaza de EXP, las Monedas de MVP y los Boletos de la Plaza de MVP, en ese orden) antes que a la
 * Colección. Mientras quede alguno, se guardan para el que sigue; en los últimos 3 días ya no se guarda nada.
 */
class CampanasParaLosMvpV334Test {
    private val ahora = Instant.parse("2026-12-24T15:00:00Z").toEpochMilli()

    private fun cuerpo(b: ByteArray): JSONObject = JSONObject(String(b, 4, b.size - 4, Charsets.UTF_8))

    private fun estado(sinos: Int, mas: JSONObject.() -> Unit = {}): NatalDeLutie.Estado =
        NatalDeLutie.leer(JSONObject().put("v", 1).put("evento", "natal-2026").put("tipo", "estado").put("fase", "ativo").put("sinos", sinos)
            .apply(mas).toString()) as NatalDeLutie.Estado

    private fun oferta(chave: String, itemId: Int, nome: String, cantidad: Int, preco: Int, limite: Int, restantes: Int) =
        JSONObject().put("chave", chave).put("itemId", itemId).put("nome", nome).put("quantidade", cantidad).put("precoSinos", preco)
            .put("limite", limite).put("restantes", restantes).put("passaNaFamilia", true).put("presoA", "conta")

    // La Tienda de Campanas del juego (la nota de parche de la Navidad): los precios y los límites por cuenta.
    private fun oridecon(restantes: Int = 0) = oferta("oridecon-da-conta", 9000124, "Oridecon da Conta", 100, 150, 5, restantes)
    private fun elunium(restantes: Int = 0) = oferta("elunium-da-conta", 9000125, "Elunium da Conta", 100, 150, 5, restantes)
    private val selo = oferta("selo-de-runa", 9000200, "Selo de Runa", 1, 100, 5, 5)
    private fun boletoDeExp(restantes: Int = 3) = oferta("ticket-praca-exp", 9003011, "Ticket da Praça de EXP", 1, 250, 3, restantes)
    private fun moneda(restantes: Int = 2) = oferta("moeda-de-mvp", 9004000, "Moeda de MVP", 1, 675, 2, restantes)
    private fun boletoDeMvp(restantes: Int = 2) = oferta("ticket-praca-mvp", 9003012, "Ticket da Praça de MVP", 1, 350, 2, restantes)

    private fun biscoito(hoje: Int = 3) = JSONObject().put("chave", "biscoito-de-gengibre").put("itemId", 12232)
        .put("nome", "Biscoito de Gengibre").put("efeito", "+20% de EXP de base por 30 minutos").put("precoSinos", 15).put("limiteDoDia", 3)
        .put("compradosHoje", hoje).put("valeAteMs", 1_799_636_400_000L).put("presoA", "personagem")

    private fun item(chave: String, preco: Int) = JSONObject().put("chave", chave).put("nome", "Prueba $chave").put("estado", "disponivel").put("precoSinos", preco)

    private fun bloque(tienda: List<JSONObject>, galleta: JSONObject? = biscoito(), vararg itens: JSONObject = arrayOf(item("gorro", 45))) =
        NatalDeLutie.leer(JSONObject().put("v", 1).put("evento", "natal-2026").put("tipo", "bloco").put("bloco", "colecao").put("versao", 3)
            .put("itens", JSONArray(itens.toList())).put("lojaDeSinos", JSONArray(tienda))
            .apply { galleta?.let { put("loja", JSONArray().put(it)) } }.toString()) as NatalDeLutie.Coleccion

    private fun conCampanas(sinos: Int, cuando: Long = ahora, c: CampanasDeLutie = CampanasDeLutie(Random(11))) = c.also { it.alEstado(estado(sinos), cuando) }

    private fun comprado(p: CampanasDeLutie.Paso): String? = p.pedidos.singleOrNull()?.let { cuerpo(it).getString("chave") }

    @Test fun reconoceLoDeLasPlazasYLosMvpPorSuNumeroOPorSuNombre() {
        val t = bloque(listOf(oridecon(5), selo, boletoDeExp(), moneda(), boletoDeMvp())).tienda
        assertEquals(listOf(null, null, 0, 1, 2), t.map { it.ordenDeMvp })
        // Por el número del objeto, con otro nombre; y por el nombre, con otro número (como el mineral).
        assertEquals(0, NatalDeLutie.Oferta("x", Praca.BOLETO_DE_EXP, "Bilhete", 1, 250, 3, 3).ordenDeMvp)
        assertEquals(1, NatalDeLutie.Oferta("x", Praca.MONEDA_DE_MVP, "Ficha", 1, 675, 2, 2).ordenDeMvp)
        assertEquals(2, NatalDeLutie.Oferta("x", Praca.BOLETO_DE_MVP, "Bilhete", 1, 350, 2, 2).ordenDeMvp)
        assertEquals(listOf(0, 1, 2), listOf("Ticket da Praça de EXP", "Moeda de MVP", "Ticket da Praça de MVP").map { NatalDeLutie.Oferta("x", 1, it, 1, 10, 1, 1).ordenDeMvp })
        // El boleto de la de Zeny, el de la Torre sin Fin y el Sello de Runa no son de este orden.
        assertEquals(listOf(null, null, null), listOf("Ticket da Praça de Zeny", "Ticket da Torre sem Fim", "Selo de Runa").map { NatalDeLutie.Oferta("x", 1, it, 1, 10, 1, 1).ordenDeMvp })
    }

    @Test fun despuesDelMineralLosBoletosDeExpAntesQueLaColeccion() {
        val c = conCampanas(400)
        val tienda = listOf(oridecon(), elunium(), selo, boletoDeMvp(), moneda(), boletoDeExp())
        val p = c.alColeccion(bloque(tienda), ahora)
        val pedido = cuerpo(p.pedidos.single())
        assertEquals(listOf("trocar", "ticket-praca-exp"), listOf(pedido.getString("acao"), pedido.getString("chave")))
        assertEquals("Navidad: compro un Boleto de la Plaza de EXP por 250 Campanas en la Tienda de Campanas (tengo 400; van 1 de 3).", p.lineas.single())
        // Llega: lo dice y vuelve a mirar la tienda con el saldo nuevo.
        val r = c.alEstado(estado(150) { put("r", JSONObject().put("pedido", pedido.getString("pedido")).put("ok", true)) }, ahora + 1_000)
        assertEquals("Navidad: compré un Boleto de la Plaza de EXP; llega por el correo.", r.lineas.single())
        assertTrue(cuerpo(r.pedidos.single()).has("blocos"))
    }

    @Test fun elMineralSigueSiendoLoPrimero() {
        assertEquals("oridecon-da-conta", comprado(conCampanas(900).alColeccion(bloque(listOf(oridecon(2), boletoDeExp(), moneda(), boletoDeMvp())), ahora)))
        // Y mientras quede mineral y no alcance, las Campanas son para él: ni el boleto.
        val guarda = conCampanas(100).alColeccion(bloque(listOf(oridecon(2), oferta("ticket-praca-exp", 9003011, "Ticket da Praça de EXP", 1, 90, 3, 3))), ahora)
        assertNull(comprado(guarda))
        assertEquals("Navidad: guardo las Campanas para el mineral de la Tienda de Campanas (tengo 100; el próximo cuesta 150).", guarda.lineas.single())
    }

    @Test fun elOrdenBoletosDeExpMonedasYBoletosDeMvp() {
        // Con todo por comprar y Campanas de sobra, los Boletos de la Plaza de EXP.
        assertEquals("ticket-praca-exp", comprado(conCampanas(2_000).alColeccion(bloque(listOf(boletoDeMvp(), moneda(), boletoDeExp(1))), ahora)))
        // Sin boletos de EXP por comprar, la Moneda de MVP.
        val m = conCampanas(700).alColeccion(bloque(listOf(boletoDeMvp(), moneda(), boletoDeExp(0))), ahora)
        assertEquals("moeda-de-mvp", comprado(m))
        assertEquals("Navidad: compro una Moneda de MVP por 675 Campanas en la Tienda de Campanas (tengo 700; van 1 de 2).", m.lineas.single())
        // Con las dos Monedas compradas, el Boleto de la Plaza de MVP.
        val b = conCampanas(700).alColeccion(bloque(listOf(boletoDeMvp(1), moneda(0), boletoDeExp(0))), ahora)
        assertEquals("ticket-praca-mvp", comprado(b))
        assertEquals("Navidad: compro un Boleto de la Plaza de MVP por 350 Campanas en la Tienda de Campanas (tengo 700; van 2 de 2).", b.lineas.single())
        // Con todo comprado, la Colección, como antes.
        val col = conCampanas(700).alColeccion(bloque(listOf(boletoDeMvp(0), moneda(0), boletoDeExp(0), selo)), ahora)
        assertEquals("Navidad: canjeo Prueba gorro por 45 Campanas (tengo 700).", col.lineas.single())
    }

    @Test fun siNoAlcanzaParaElQueSigueLasGuarda() {
        // Toca la Moneda (675) y hay 400: ni el Boleto de la Plaza de MVP (350), que va después, ni el gorro de la Colección.
        val c = conCampanas(400)
        val b = bloque(listOf(boletoDeMvp(), moneda(), boletoDeExp(0), selo))
        val p = c.alColeccion(b, ahora)
        assertNull(comprado(p))
        assertEquals("Navidad: guardo las Campanas para la Moneda de MVP de la Tienda de Campanas (tengo 400; cuesta 675).", p.lineas.single())
        // Lo dice una vez por saldo.
        assertTrue(c.alColeccion(b, ahora + 60_000).lineas.isEmpty())
        c.alEstado(estado(575), ahora + 120_000)
        assertEquals("Navidad: guardo las Campanas para la Moneda de MVP de la Tienda de Campanas (tengo 575; cuesta 675).", c.alColeccion(b, ahora + 130_000).lineas.single())
        // Con el saldo que alcanza, la compra.
        c.alEstado(estado(750), ahora + 240_000)
        assertEquals("moeda-de-mvp", comprado(c.alColeccion(b, ahora + 250_000)))
        // El boleto que sigue: «el».
        assertEquals("Navidad: guardo las Campanas para el Boleto de la Plaza de EXP de la Tienda de Campanas (tengo 100; cuesta 250).",
            conCampanas(100).alColeccion(bloque(listOf(boletoDeExp(), moneda())), ahora).lineas.single())
    }

    @Test fun laGalletaQueSeComeSeSigueComprandoMientrasGuarda() {
        val p = conCampanas(400).alColeccion(bloque(listOf(moneda(), boletoDeExp(0)), biscoito(hoje = 1)), ahora, galletas = 0, comeGalletas = true)
        assertEquals("biscoito-de-gengibre", comprado(p))
    }

    @Test fun elSelloDeRunaNoSeCompra() {
        val p = conCampanas(2_000).alColeccion(bloque(listOf(selo), biscoito(), *emptyArray()), ahora)
        assertTrue(p.pedidos.isEmpty())
        assertTrue(p.lineas.isEmpty())
    }

    @Test fun elQueLlegoASuLimiteNoSeVuelveAPedirYNoTrabaLoDemas() {
        val c = conCampanas(2_000)
        val b = bloque(listOf(boletoDeExp(), moneda(), boletoDeMvp()))
        val pedido = cuerpo(c.alColeccion(b, ahora).pedidos.single()).getString("pedido")
        val r = c.alEstado(estado(2_000) { put("r", JSONObject().put("pedido", pedido).put("ok", false).put("codigo", "teto")) }, ahora + 1_000)
        assertEquals("Navidad: no pude comprar un Boleto de la Plaza de EXP (ya compré todas las del evento).", r.lineas.single())
        assertEquals("moeda-de-mvp", comprado(c.alColeccion(b, ahora + 2_000)))
    }

    @Test fun rechazadoPorOtraCosaSigueConElSiguienteYVuelveALos30Min() {
        val c = conCampanas(2_000)
        val b = bloque(listOf(boletoDeExp(), moneda(), boletoDeMvp()))
        val pedido = cuerpo(c.alColeccion(b, ahora).pedidos.single()).getString("pedido")
        c.alEstado(estado(2_000) { put("r", JSONObject().put("pedido", pedido).put("ok", false).put("codigo", "correio-cheio")) }, ahora + 1_000)
        assertEquals("moeda-de-mvp", comprado(c.alColeccion(b, ahora + 2_000)))
        val otra = conCampanas(2_000)
        val p2 = cuerpo(otra.alColeccion(b, ahora).pedidos.single()).getString("pedido")
        otra.alEstado(estado(2_000) { put("r", JSONObject().put("pedido", p2).put("ok", false).put("codigo", "correio-cheio")) }, ahora + 1_000)
        otra.alEstado(estado(2_000), ahora + 3_000)
        assertEquals("ticket-praca-exp", comprado(otra.alColeccion(b, ahora + CampanasDeLutie.CADA_MS + 5_000)))
    }

    @Test fun elServidorDiceQueFaltanCampanasYLasGuardaHastaOtroSaldo() {
        val c = conCampanas(300)
        val b = bloque(listOf(boletoDeExp(), boletoDeMvp()))
        val pedido = cuerpo(c.alColeccion(b, ahora).pedidos.single()).getString("pedido")
        c.alEstado(estado(300) { put("r", JSONObject().put("pedido", pedido).put("ok", false).put("codigo", "sem-sinos")) }, ahora + 1_000)
        // Con el mismo saldo no lo vuelve a pedir ni pasa a la Colección: guarda.
        val p = c.alColeccion(b, ahora + 20_000)
        assertNull(comprado(p))
        assertEquals("Navidad: guardo las Campanas para el Boleto de la Plaza de EXP de la Tienda de Campanas (tengo 300; cuesta 250).", p.lineas.single())
        // Con otro saldo, de nuevo.
        c.alEstado(estado(475), ahora + 60_000)
        assertEquals("ticket-praca-exp", comprado(c.alColeccion(b, ahora + 80_000)))
    }

    @Test fun enLosUltimosDiasYaNoGuardaCompraLoQueAlcance() {
        val casiAlFinal = NatalDeLutie.CANJE_HASTA_MS - 2 * 86_400_000L
        // Toca la Moneda y no alcanza: el Boleto de la Plaza de MVP, que sí.
        assertEquals("ticket-praca-mvp", comprado(conCampanas(400, casiAlFinal).alColeccion(bloque(listOf(boletoDeMvp(), moneda(), boletoDeExp(0))), casiAlFinal)))
        // No alcanza para ninguno: la Colección.
        assertEquals("gorro", comprado(conCampanas(100, casiAlFinal).alColeccion(bloque(listOf(boletoDeMvp(), moneda(), boletoDeExp())), casiAlFinal)))
        // El mineral tampoco se espera ya: con 100 no alcanza (150) y va lo demás.
        assertEquals("gorro", comprado(conCampanas(100, casiAlFinal).alColeccion(bloque(listOf(oridecon(2))), casiAlFinal)))
        // Antes de esos días, con lo mismo, guarda.
        val antes = NatalDeLutie.CANJE_HASTA_MS - CampanasDeLutie.ULTIMOS_DIAS_MS - 60_000
        assertNull(comprado(conCampanas(400, antes).alColeccion(bloque(listOf(boletoDeMvp(), moneda(), boletoDeExp(0))), antes)))
        // Lo que alcanza se sigue comprando en su orden.
        assertEquals("ticket-praca-exp", comprado(conCampanas(900, casiAlFinal).alColeccion(bloque(listOf(boletoDeMvp(), moneda(), boletoDeExp())), casiAlFinal)))
    }
}
