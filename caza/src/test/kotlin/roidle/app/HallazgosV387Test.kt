package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import roidle.nucleo.Atributos
import roidle.nucleo.CodigoDelGrupo
import roidle.nucleo.CuentaCompartida
import roidle.nucleo.DecisionCompartida
import roidle.nucleo.Evento
import roidle.nucleo.Hallazgos
import roidle.nucleo.RedLocal
import roidle.nucleo.Runa
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * v1.387 (Angel: «me estoy dando cuenta que en los hallazgos después de un tiempo deja de refrescarse o actualizarse»): lo que recogen sale siempre, aunque la lista
 * esté llena de lo que les sirve, y con el grupo en dos teléfonos, el que lo lleva ve también lo que recogen los del otro.
 */
class HallazgosV387Test {
    private val broquel = 2103
    private val jellopy = 909
    private object Casa : RedLocal {
        override fun difusion(): List<InetAddress> = listOf(InetAddress.getByName("127.0.0.1"))
        override fun vecinas(): List<InetAddress> = emptyList()
    }
    private val abiertos = ArrayList<Sincronia>()

    @Before @After fun deCero() {
        abiertos.forEach { it.olvidar() }; abiertos.clear()
        Registro.hallazgos.vaciar(); Registro.hallazgosDeAlla = emptyList(); Registro.recogidos.vaciar(); Registro.alHallazgo = null; Registro.nombrePersonaje = ""; Registro.mochila = emptyList()
        Registro.objetoBuscado = null; Acompanantes.lista.clear()
    }

    private fun recoge(a: Acompanante, item: Int, runa: Int? = null) = a.aplicar(Evento.Recogido(item, 1, listOfNotNull(runa?.let { Runa(1, it, 0) })))

    @Test fun `con la lista llena de lo que les sirve, lo que cae sigue saliendo`() {
        val o = Registro.datos.objeto(broquel)!!
        val hace = System.currentTimeMillis() - 48 * 3_600_000L
        repeat(Hallazgos.TOPE) { i ->
            Registro.hallazgos.anotar(Hallazgos.de(o, 1, listOf(Runa(1, i + 1, 0)), null, "es de su build", false, "Eva", "pay_fild01", hace + i * 60_000L)!!)
        }
        val a = Acompanante(0).apply { nombre = "Eva"; mapa = "prt_fild08" }
        for (i in 1..5) {
            recoge(a, broquel, runa = i)
            val h = Registro.hallazgos.recientes().first()
            assertEquals("La pieza $i no salió", listOf(Runa(1, i, 0)), h.runas); assertEquals("prt_fild08", h.mapa); assertFalse("Va a la tienda", h.destacado)
        }
        assertEquals(5, Registro.hallazgos.recientes().count { it.mapa == "prt_fild08" })
    }

    @Test fun `el informe dice si la lista esta al dia`() {
        fun linea() = Registro.todo().lines().single { it.startsWith("Hallazgos: ") }
        assertTrue(linea(), linea().startsWith("Hallazgos: ninguno guardado"))
        val a = Acompanante(0).apply { nombre = "Nadia"; mapa = "pay_fild01" }; Acompanantes.lista += a
        repeat(4) { recoge(a, jellopy) }; recoge(a, broquel, runa = 7)
        assertTrue(linea(), "1 guardados (0 útiles), el último hace 0 min · recogido en la última hora: Nadia 5 (1 hallazgos)" in linea())
        Registro.hallazgosDeAlla = Registro.hallazgos.recientes()
        assertTrue(linea(), linea().endsWith(" · del otro teléfono, 1"))
        // Si algo falla al mirar lo que cayó, el registro lo dice una vez y el informe, cuántas van.
        repeat(2) { Registro.anotarHallazgo(broquel, 1, emptyList(), "Nadia", "pay_fild01") { _, _ -> error("sin mochila") } }
        assertTrue(linea(), Regex("no pude anotar \\d+ \\(IllegalStateException: sin mochila\\)").containsMatchIn(linea()))
    }

    // ── Con el grupo en dos teléfonos ──

    @Test fun `el que lleva el grupo ve lo que recogen los del otro telefono mientras tiene la app a la vista`() {
        val puertos = List(2) { DatagramSocket(0) }.map { s -> s.localPort.also { s.close() } }
        val codigo = CodigoDelGrupo.Leido("Los Pibes", "445566")
        fun cuenta(q: String) = CuentaCompartida(q, CuentaCompartida.Numeros(0, 15, 80, 5000, Atributos(1, 1, 1, 1, 1, 1)))
        val suyos = Hallazgos(); val o = Registro.datos.objeto(broquel)!!
        fun cae(runa: Int) { suyos.anotar(Hallazgos.de(o, 1, listOf(Runa(1, runa, 0)), null, null, false, "Lumen", "pay_fild01", System.currentTimeMillis())!!) }
        var aLaVista = false; val suyosLlegaron = ArrayList<List<Hallazgos.Hallazgo>>()
        // El que lleva el grupo, con lo de siempre (el Registro); el otro, con los suyos aparte.
        val lider = Sincronia({ Casa }, puertos, 10, { null }, { aLaVista }) { "1.387" }.also { abiertos += it }
        val otro = Sincronia({ Casa }, puertos, 10, { null }, { false }, { suyos }, { suyosLlegaron += it }) { "1.387" }.also { abiertos += it }
        var ahora = 1_000_000L
        fun pasa() {
            ahora += 1000
            lider.tic(codigo, true, ahora, { listOf(cuenta("Arkan")) }) { DecisionCompartida() }
            otro.tic(codigo, false, ahora, { listOf(cuenta("Lumen")) }) { null }
        }
        fun hasta(que: String, listo: () -> Boolean) {
            val fin = System.currentTimeMillis() + 10_000
            while (!listo()) { if (System.currentTimeMillis() > fin) error("no pasó: $que"); pasa(); Thread.sleep(15) }
        }
        cae(1); cae(2)
        hasta("van juntos") { lider.quien != null && otro.quien != null }
        repeat(20) { pasa(); Thread.sleep(5) }
        assertTrue("Con la app cerrada no viaja nada", Registro.hallazgosDeAlla.isEmpty())
        aLaVista = true
        hasta("se ven") { Registro.hallazgosDeAlla.size == 2 }
        assertEquals(suyos.recientes(), Registro.hallazgosDeAlla)
        cae(3); hasta("el nuevo") { Registro.hallazgosDeAlla.size == 3 }
        assertEquals(listOf(Runa(1, 3, 0)), Registro.hallazgosDeAlla.first().runas)
        // Los de este no se mezclan con los del otro ni se guardan con ellos, y al otro no le llega nada.
        assertEquals(0, Registro.hallazgos.cuantos); assertTrue(suyosLlegaron.isEmpty())
        // Se corta el wifi: son cosas que ya cayeron, se siguen viendo. Al dejar de ir en dos teléfonos, no.
        otro.olvidar()
        hasta("se cortó") { ahora += Sincronia.AGUANTA_MS; lider.tic(codigo, true, ahora, { listOf(cuenta("Arkan")) }) { DecisionCompartida() }; otro.olvidar(); lider.quien == null }
        assertEquals(3, Registro.hallazgosDeAlla.size)
        lider.olvidar(); assertTrue(Registro.hallazgosDeAlla.isEmpty())
    }
}
