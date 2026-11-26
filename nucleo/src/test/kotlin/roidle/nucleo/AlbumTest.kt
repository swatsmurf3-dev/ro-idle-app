package roidle.nucleo

import org.junit.Test
import kotlin.test.*

/** El Álbum de Cartas (25-nov-2026), con los paquetes como los manda el servidor al cliente 2.0.0-20261125. */
class AlbumTest {
    private val catalogo1 = """{"v":1,"tipo":"catalogo","versao":"c7","de":2,"parte":1,"cartas":[
        {"id":4001,"nome":"Carta Poring","raridade":"comum","bonus":{"tipo":"hp","valor":50}},
        {"id":4005,"nome":"Carta Esqueleto Arqueiro","raridade":"comum","bonus":{"tipo":"danoDistancia","valor":2}}]}"""
    private val catalogo2 = """{"v":1,"tipo":"catalogo","versao":"c7","de":2,"parte":2,"cartas":[
        {"id":4121,"nome":"Carta Freeoni","raridade":"minichefe","bonus":{"tipo":"atk","valor":5}},
        {"id":4147,"nome":"Carta Baphomet","raridade":"mvp","bonus":{"tipo":"danoRaca:demi-humano","valor":3}}]}"""
    private val estado = """{"v":1,"tipo":"estado","catalogo":"c7","total":414,"registradas":{"4001":{"em":"2026-11-25","por":"Redingo"}},
        "naMochila":{"4005":1},"bloqueadasNaMochila":{"4033":"travada"},"bonus":[{"tipo":"hp","valor":50,"cartas":1}],
        "marcos":[{"cartas":1,"estado":"disponivel","premio":{"nome":"Caixa","tipo":"item"}},{"cartas":50,"estado":"bloqueado","premio":{"nome":"Colecionador de Cartas","tipo":"titulo"}}]}"""

    private fun carta(indice: Int, id: Int, cantidad: Int = 1, puesto: Long = 0) = EnMochila(indice, id, 6, cantidad, puesto, 0)

    @Test fun leeLoQueMandaElServidorYEligeSoloComunesQueFaltan() {
        val a = AlbumDeCartas()
        assertEquals("oi", a.recibir("""{"v":1,"tipo":"oi","catalogo":"c7","registradas":[4001]}"""))
        assertTrue(a.disponible); assertTrue(a.faltaCatalogo)
        assertEquals("catalogo-parcial", a.recibir(catalogo1))
        assertEquals("catalogo", a.recibir(catalogo2))
        assertFalse(a.faltaCatalogo)
        assertEquals(4, a.catalogo.size)
        // Sin el estado de la cuenta todavía no se registra nada.
        val mochila = listOf(carta(1, 4001), carta(2, 4005, 2), carta(3, 4147), carta(4, 4121), carta(5, 4033), carta(6, 501, 30))
        assertTrue(a.paraRegistrar(mochila).isEmpty())
        assertEquals("estado", a.recibir(estado))
        // Poring ya está, Freeoni (mini jefe) y Baphomet (MVP) no se gastan solas, la 4033 está trabada y la poción no es carta.
        assertEquals(listOf(4005), a.paraRegistrar(mochila))
        assertEquals(setOf(4121, 4147), a.rarasEnMochila(mochila).map { it.id }.toSet())
        // Una carta encajada en una pieza no está suelta en la mochila.
        assertTrue(a.paraRegistrar(listOf(carta(7, 4005, puesto = 16))).isEmpty())
        assertEquals(listOf(1), a.hitosParaReclamar())
        assertTrue("1/414" in a.resumen() && "HP máx. +50" in a.resumen(), a.resumen())
    }

    @Test fun elResultadoSumaLasRegistradasYElHitoReclamado() {
        val a = AlbumDeCartas()
        a.recibir(catalogo1); a.recibir(catalogo2); a.recibir(estado)
        assertEquals("resultado", a.recibir("""{"v":1,"tipo":"resultado","acao":"registrarVarias","pedido":"rv-1","ok":true,"registradas":[4005],"recusas":[]}"""))
        assertTrue(4005 in a.registradas)
        assertTrue(a.paraRegistrar(listOf(carta(2, 4005))).isEmpty())
        a.recibir("""{"v":1,"tipo":"resultado","acao":"resgatar","pedido":"m-1","ok":true,"marco":1,"premio":{"nome":"Caixa","tipo":"item"}}""")
        assertTrue(a.hitosParaReclamar().isEmpty())
        assertNull(a.recibir("""{"v":2,"tipo":"oi"}"""))
        assertNull(a.recibir("no es json"))
    }

    @Test fun losPedidosSonComoLosDelCliente() {
        val o = org.json.JSONObject(AlbumDeCartas.pedido("registrarVarias") { put("itemIds", org.json.JSONArray(listOf(4005))); put("pedido", "rv-x-1") })
        assertEquals(1, o.getInt("v")); assertEquals("registrarVarias", o.getString("acao"))
        assertEquals(4005, o.getJSONArray("itemIds").getInt(0))
        val b = Armar.json(Id.CZ_RAGIDLE_ALBUM, AlbumDeCartas.pedido("abrir"))
        assertEquals(4122, Lector(b).u16())
        assertEquals(b.size, Lector(b, 2).u16())
        assertEquals("Daño contra demi-humano", AlbumDeCartas.nombreDelBono("danoRaca:demi-humano"))
    }
}
