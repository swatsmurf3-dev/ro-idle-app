package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.257: en el viaje del grupo a la tienda (la salida «arriesgada» de la v1.255), el que no puede terminar su compra (el NPC no abre la
 * tienda, se tarda demasiado) ya no vuelve solo: espera a los que siguen comprando y vuelven juntos, como al terminar bien (como mucho
 * 90 s). Antes volvía apenas fallaba y, si no era el tanque, cazaba sin él en el mapa del mini jefe. La compra queda como fallida.
 */
class CompraFallidaEnGrupoV257Test {
    private val tienda = Tienda("shop-11", "Maestro de los Consumibles", "Mestre dos Consumíveis", "prontera", 156, 195, mapOf(501 to 15))

    private fun entidad(gid: Long, nombre: String, x: Int, y: Int): ByteArray {
        val e = Escritor(104).u8(6).u32(gid).u32(0)
        repeat(59 - 9) { e.u8(0) }
        TiendaPaquetes.escribirPos(e, x, y)
        e.u8(0).u8(0).u8(0).u16(0).u16(0).u32(0).u32(0).u8(0).u16(0).cadena(nombre, 24)
        return ServidorFalso.variable(TiendaPaquetes.ZC_NOTIFY_STANDENTRY11, e.bytes())
    }

    private class Viaje(val s: Sesion, val m: MandadoDeTienda, val red: RedFalsa, val ev: List<Evento>, val pasar: (Long) -> Unit,
                        val llega: (ByteArray) -> Unit) {
        /** Pasa [ms] con el servidor mandando algo cada 10 s, como el juego (sin nada, a los 35 s la sesión reconecta y corta la compra). */
        fun esperar(ms: Long) { var falta = ms; while (falta > 0) { val tramo = minOf(10_000L, falta); llega(ServidorFalso.parametro(20, 1000)); pasar(tramo); falta -= tramo } }
        fun lineas(): List<String> = ev.filterIsInstance<Evento.Linea>().map { it.texto }
        /** A dónde pidió ir la última vez (la vuelta a cazar empieza pidiendo los monstruos del mapa). */
        fun ultimoViaje(): String = Lector(red.enviados.map { it.second }
            .last { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR || Lector(it).u16() == Id.CZ_RAGIDLE_PEDIR_MONSTROS }, 2).cadena(16)
    }

    /** Una sesión cazando en pay_fild04 que va a la tienda, llega al NPC y le habla; el NPC no abre la tienda. */
    private fun alNpc(esperarA: (() -> String?)?): Viaje {
        val red = RedFalsa(); val ev = ArrayList<Evento>(); var reloj = 1_000_000L
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        val pasar: (Long) -> Unit = { ms -> val fin = reloj + ms; while (reloj < fin) { reloj += 1000; s.tic(reloj) } }
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), reloj); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Redingo", 25, 1, "pay_fild04")), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "pay_fild04.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3(), ServidorFalso.parametro(20, 1000))
        llega(EquipoTest.normal(5, 909, 30), EquipoTest.normal(6, 4006, 1), EquipoTest.normal(7, 501, 2))

        val m = MandadoDeTienda(tienda, venderEsto = { it.itemId == 909 }, comprar = listOf(501 to 40), topeDeGasto = 500, volverA = "pay_fild04", configAlVolver = null)
        m.esperarA = esperarA
        assertTrue(s.irDeCompras(m))
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 180), entidad(110, "Mestre dos Consumíveis", 156, 195))
        pasar(3000)
        llega(ServidorFalso.fijo(TiendaPaquetes.ZC_STOPMOVE, Escritor(8).u32(2000001).u16(155).u16(191).bytes()))
        pasar(1000)
        assertTrue(s.comprandoEnTienda)
        return Viaje(s, m, red, ev, pasar) { llega(it) }
    }

    @Test
    fun `en el viaje del grupo el que no pudo comprar espera a los demas y vuelve con ellos`() {
        var spacingComprando = true
        val v = alNpc { if (spacingComprando) "Spacing" else null }
        v.pasar(8_000)
        assertTrue("Tienda: no pude terminar (el NPC no abrió la tienda); vuelvo con el grupo." in v.lineas(), v.lineas().toString())
        // No vuelve: espera en la tienda, sin contar como que sigue comprando (los demás no lo esperan a él).
        assertTrue(v.s.enMandado)
        assertFalse(v.s.comprandoEnTienda)
        assertEquals("prontera", v.ultimoViaje())
        assertEquals(1, v.lineas().count { it == "Tienda: espero a Spacing para volver juntos a cazar." })
        assertTrue(v.lineas().none { it.startsWith("Tienda: listo") })
        // Spacing terminó: vuelven juntos, y la compra queda como fallida.
        spacingComprando = false
        v.pasar(1_000)
        assertFalse(v.s.enMandado)
        assertTrue(v.ultimoViaje().startsWith("pay_fild04"))
        assertTrue("Tienda: ya terminaron todos; vuelvo a cazar." in v.lineas())
        assertEquals(MandadoDeTienda.Fase.FALLO, v.m.fase)
    }

    @Test
    fun `tampoco espera mas de 90 s`() {
        val v = alNpc { "Spacing" }
        v.pasar(8_000)
        v.esperar(80_000)
        assertTrue(v.s.enMandado)
        assertEquals("prontera", v.ultimoViaje())
        v.esperar(15_000)
        assertFalse(v.s.enMandado)
        assertTrue(v.ultimoViaje().startsWith("pay_fild04"))
        assertTrue("Tienda: esperé 90 s a Spacing; vuelvo a cazar." in v.lineas())
        assertEquals(MandadoDeTienda.Fase.FALLO, v.m.fase)
    }

    @Test
    fun `fuera del viaje del grupo vuelve apenas falla, como antes`() {
        val v = alNpc(null)
        v.pasar(8_000)
        assertTrue("Tienda: no pude terminar (el NPC no abrió la tienda). Vuelvo a cazar." in v.lineas())
        assertFalse(v.s.enMandado)
        assertTrue(v.ultimoViaje().startsWith("pay_fild04"))
        assertEquals(MandadoDeTienda.Fase.FALLO, v.m.fase)
    }
}
