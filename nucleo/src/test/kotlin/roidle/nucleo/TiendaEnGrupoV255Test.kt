package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.255: en una salida «arriesgada» solo por las pociones el grupo del líder va junto a la tienda y vuelve junto. Cada uno, al terminar de
 * vender y comprar, espera junto al NPC a los que siguen comprando (como mucho 90 s); antes el tanque iba solo y los demás seguían cazando
 * sin él en el mapa del mini jefe. Y mientras dura, nadie del grupo del líder se va a su Plaza de EXP.
 */
class TiendaEnGrupoV255Test {
    private val tienda = Tienda("shop-11", "Maestro de los Consumibles", "Mestre dos Consumíveis", "prontera", 156, 195, mapOf(501 to 15))

    private fun entidad(gid: Long, nombre: String, x: Int, y: Int): ByteArray {
        val e = Escritor(104).u8(6).u32(gid).u32(0)
        repeat(59 - 9) { e.u8(0) }
        TiendaPaquetes.escribirPos(e, x, y)
        e.u8(0).u8(0).u8(0).u16(0).u16(0).u32(0).u32(0).u8(0).u16(0).cadena(nombre, 24)
        return ServidorFalso.variable(TiendaPaquetes.ZC_NOTIFY_STANDENTRY11, e.bytes())
    }

    /** Una sesión cazando en pay_fild04 que va a la tienda, vende el Jellopy y compra Pociones Rojas, hasta el resultado de la compra. */
    private class Compra(val s: Sesion, val red: RedFalsa, val ev: List<Evento>, val pasar: (Long) -> Unit, val llega: (ByteArray) -> Unit) {
        /** Pasa [ms] con el servidor mandando algo cada 10 s, como el juego (sin nada, a los 35 s la sesión reconecta y corta la compra). */
        fun esperar(ms: Long) { var falta = ms; while (falta > 0) { val tramo = minOf(10_000L, falta); llega(ServidorFalso.parametro(20, 1000)); pasar(tramo); falta -= tramo } }
        fun lineas(): List<String> = ev.filterIsInstance<Evento.Linea>().map { it.texto }
        /** A dónde pidió ir la última vez (la vuelta a cazar empieza pidiendo los monstruos del mapa, como en [TiendaTest]). */
        fun ultimoViaje(): String = Lector(red.enviados.map { it.second }
            .last { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR || Lector(it).u16() == Id.CZ_RAGIDLE_PEDIR_MONSTROS }, 2).cadena(16)
    }

    private fun comprar(esperarA: (() -> String?)?): Compra {
        val red = RedFalsa(); val ev = ArrayList<Evento>(); var reloj = 1_000_000L
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        val pasar: (Long) -> Unit = { ms -> val fin = reloj + ms; while (reloj < fin) { reloj += 1000; s.tic(reloj) } }
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), reloj); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Spacing", 25, 1, "pay_fild04")), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "pay_fild04.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3(), ServidorFalso.parametro(20, 1000))
        llega(EquipoTest.normal(5, 909, 30), EquipoTest.normal(6, 4006, 1), EquipoTest.normal(7, 501, 2))

        val m = MandadoDeTienda(tienda, venderEsto = { it.itemId == 909 }, comprar = listOf(501 to 40), topeDeGasto = 500, volverA = "pay_fild04", configAlVolver = null)
        m.esperarA = esperarA
        assertTrue(s.irDeCompras(m))
        assertTrue(s.comprandoEnTienda)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 180), entidad(110, "Mestre dos Consumíveis", 156, 195))
        pasar(3000)
        llega(ServidorFalso.fijo(TiendaPaquetes.ZC_STOPMOVE, Escritor(8).u32(2000001).u16(155).u16(191).bytes()))
        pasar(1000)
        llega(ServidorFalso.fijo(TiendaPaquetes.ZC_SELECT_DEALTYPE, Escritor(4).u32(110).bytes()))
        llega(ServidorFalso.variable(TiendaPaquetes.ZC_PC_SELL_ITEMLIST, Escritor(30).u16(5).u32(3).u32(3).u16(6).u32(10).u32(10).u16(7).u32(7).u32(7).bytes()))
        llega(ServidorFalso.fijo(TiendaPaquetes.ZC_PC_SELL_RESULT, Escritor(1).u8(0).bytes()))
        llega(ServidorFalso.variable(TiendaPaquetes.ZC_PC_PURCHASE_ITEMLIST2, Escritor(19).u32(501).u32(15).u32(15).u8(0).u16(0).u32(0).bytes()))
        assertTrue(s.comprandoEnTienda)
        llega(ServidorFalso.fijo(TiendaPaquetes.ZC_PC_PURCHASE_RESULT, Escritor(1).u8(0).bytes()))
        return Compra(s, red, ev, pasar) { llega(it) }
    }

    @Test
    fun `al terminar de comprar espera a los que siguen comprando y vuelve junto con ellos`() {
        var redingoComprando = true
        val c = comprar { if (redingoComprando) "Redingo" else null }
        c.pasar(5_000)
        // Terminó lo suyo, pero no vuelve: espera en la tienda, con la compra en curso y sin pedir el viaje de vuelta.
        assertTrue(c.s.enMandado)
        assertFalse(c.s.comprandoEnTienda)
        assertEquals("prontera", c.ultimoViaje())
        assertTrue(c.lineas().any { it.startsWith("Tienda: listo") })
        assertEquals(1, c.lineas().count { it == "Tienda: espero a Redingo para volver juntos a cazar." })
        // Redingo terminó: vuelven todos.
        redingoComprando = false
        c.pasar(1_000)
        assertFalse(c.s.enMandado)
        assertTrue(c.ultimoViaje().startsWith("pay_fild04"))
        assertTrue("Tienda: ya terminaron todos; vuelvo a cazar." in c.lineas())
        // El trato con el NPC se cerró una sola vez.
        assertEquals(1, c.red.enviados.count { Lector(it.second).u16() == Lector(TiendaPaquetes.cerrarTrato()).u16() })
    }

    @Test
    fun `no espera mas de 90 s`() {
        val c = comprar { "Redingo" }
        c.esperar(80_000)
        assertTrue(c.s.enMandado)
        assertEquals("prontera", c.ultimoViaje())
        c.esperar(15_000)
        assertFalse(c.s.enMandado)
        assertTrue(c.ultimoViaje().startsWith("pay_fild04"))
        assertTrue("Tienda: esperé 90 s a Redingo; vuelvo a cazar." in c.lineas())
    }

    @Test
    fun `sin nadie a quien esperar vuelve como siempre`() {
        val c = comprar(null)
        c.pasar(1_000)
        assertFalse(c.s.enMandado)
        assertTrue(c.ultimoViaje().startsWith("pay_fild04"))
        assertTrue(c.lineas().none { it.startsWith("Tienda: espero") || it.contains("vuelvo a cazar.") && it.startsWith("Tienda: ya") })
    }

    @Test
    fun `el viaje del grupo dice a quien esperar`() {
        val comprando = mutableMapOf("Spacing" to true, "Redingo" to true, "Lumen" to false)
        val v = TiendaEnGrupo()
        comprando.keys.forEach { q -> v.sumar(q) { comprando.getValue(q) } }
        assertEquals(listOf("Spacing", "Redingo", "Lumen"), v.quienes)
        // Nadie se espera a sí mismo (sin importar mayúsculas); el primero de los demás que sigue comprando.
        assertEquals("Redingo", v.aQuienEspera("spacing"))
        assertEquals("Spacing", v.aQuienEspera("Redingo"))
        assertEquals("Spacing", v.aQuienEspera("Lumen"))
        comprando["Spacing"] = false
        assertNull(v.aQuienEspera("Redingo"))
        assertEquals("Redingo", v.aQuienEspera("Lumen"))
        comprando["Redingo"] = false
        assertNull(v.aQuienEspera("Lumen"))
    }

    @Test
    fun `en la salida arriesgada nadie del grupo del lider se va a su plaza`() {
        // Aunque el monstruo no sea de su misión y nadie más esté en su plaza (fuera de la salida arriesgada, podría ir).
        assertNull(PracaDuranteElPase.motivo("Redingo", setOf("Lumen"), otroEnSuPraca = false))
        assertEquals("en la salida arriesgada nadie del grupo del líder se va",
            PracaDuranteElPase.motivo("Redingo", setOf("Lumen"), otroEnSuPraca = false, enSalidaArriesgada = true))
        assertEquals(PracaDuranteElPase.SALIDA_ARRIESGADA, PracaDuranteElPase.motivo("Redingo", null, otroEnSuPraca = true, enSalidaArriesgada = true))
    }

    @Test
    fun `van juntos solo en la salida arriesgada y los que farmean en su zona van por su cuenta`() {
        val d = DatosDelJuego.delRecurso()
        val mapa = d.mapas.keys.first()
        val gasto = PlanDeFarmeo.Gasto("Redingo", 1_394.0, "Poción Blanca", 278_800.0)
        fun salida(g: PlanDeFarmeo.Gasto?, modo: PlanDeFarmeo.Modo = PlanDeFarmeo.Modo.GRUPO, farmean: Set<String> = emptySet()) =
            PlanDeFarmeo.Salida(mapa, modo, emptyList(), farmean, emptyMap(), emptyList(), 100.0,
                if (g != null) Riesgo.ARRIESGADO else Riesgo.POCIONES, 1002, emptyMap(), gasto = g)
        assertTrue(TiendaEnGrupo.vanJuntos(salida(gasto), enElMapa = true))
        // Sin el gasto de pociones («con pociones» o menos), cada uno va por su cuenta, como antes; y hasta que el líder llega al mapa, también.
        assertFalse(TiendaEnGrupo.vanJuntos(salida(null), enElMapa = true))
        assertFalse(TiendaEnGrupo.vanJuntos(salida(gasto), enElMapa = false))
        assertFalse(TiendaEnGrupo.vanJuntos(null, enElMapa = true))
        val solo = salida(gasto, PlanDeFarmeo.Modo.SOLO, setOf("Lumen"))
        assertFalse(TiendaEnGrupo.conElLider(solo, "lumen "))
        assertTrue(TiendaEnGrupo.conElLider(solo, "Redingo"))
        assertTrue(TiendaEnGrupo.conElLider(salida(gasto), "Lumen"))
        val nombre = d.mapas[mapa]?.nombre ?: mapa
        assertEquals("Equipo: Redingo necesita tienda (le quedan 12 pociones); en la salida arriesgada va todo el grupo a la tienda y vuelve junto " +
            "(nadie se queda en $nombre sin Redingo).", TiendaEnGrupo.texto(salida(gasto), d, "Redingo necesita tienda (le quedan 12 pociones)"))
        assertEquals("Equipo: en la salida arriesgada va todo el grupo a la tienda y vuelve junto (nadie se queda en $nombre sin el tanque).",
            TiendaEnGrupo.texto(salida(gasto.copy(quien = "")), d))
    }
}
