package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CuponTest {
    @Test
    fun `canjea el cupón como la ventana del juego y lee el veredicto`() {
        val red = RedFalsa(); val ev = ArrayList<Evento>()
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), 1_000_000); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Spacing", 25, 1, "prontera")), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "prontera.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertNotNull(s.canjearCupon("ab")) // muy corto
        assertEquals(null, s.canjearCupon("ro-idle 2026"))
        val p = red.enviados.map { it.second }.last { Lector(it).u16() == 4100 }
        val t = String(p, 4, p.size - 4)
        assertTrue("\"acao\":\"resgatar\"" in t && "\"codigo\":\"ROIDLE2026\"" in t, t)
        val pedido = org.json.JSONObject(t).getString("pedido")
        llega(ServidorFalso.variable(4101, """{"v":1,"disponivel":true,"veredito":{"pedido":"$pedido","ok":true,"texto":"Cupom resgatado!","premio":{"rotulo":"10x Poção Laranja"}}}""".toByteArray()))
        val c = ev.filterIsInstance<Evento.Cupon>().single()
        assertTrue(c.ok); assertEquals("ROIDLE2026", c.codigo); assertTrue("10x Poção Laranja" in c.texto)
    }
}
