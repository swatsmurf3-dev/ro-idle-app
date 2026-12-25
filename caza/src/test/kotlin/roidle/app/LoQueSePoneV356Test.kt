package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.nucleo.EnMochila
import roidle.nucleo.EquipoDeBuild
import roidle.nucleo.Evento
import roidle.nucleo.Paso
import roidle.nucleo.PesosDeRunas
import roidle.nucleo.Red
import roidle.nucleo.Sesion
import roidle.nucleo.TablaDeTamanos

/**
 * v1.356 (Angel: «También se siguen poniendo y cambiando equipamiento a pesar de tener seleccionado solo build»): SandSliner cambiaba su Rosario por
 * la Correa de Matyr y al revés según el mapa. Desde la vuelta de la caza que pone lo de la mochila hasta el pedido que sale al servidor.
 */
class LoQueSePoneV356Test {
    @get:Rule val tmp = TemporaryFolder()

    private class LadoDeMentira : LadoDeLaCaza {
        override fun enCurso(texto: String): Boolean = true
        override fun avisar(id: Int, titulo: String, texto: String) {}
        override fun despierto(si: Boolean) {}
        override fun termino() {}
        override fun alReloj(tranquilo: Boolean) {}
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
    }

    /** Lo que la app le pide al servidor ponerse: el índice de la mochila y la ranura. */
    private val pedidos = ArrayList<Pair<Int, Int>>()
    private val red = object : Red {
        override fun abrir(url: String): Int = 1
        override fun enviar(conexion: Int, datos: ByteArray) {
            fun b(i: Int) = datos[i].toInt() and 0xFF
            if (b(0) or (b(1) shl 8) == 0x0998) pedidos += (b(2) or (b(3) shl 8)) to (b(4) or (b(5) shl 8))
        }
        override fun cerrar(conexion: Int) {}
    }

    private fun Any.poner(n: String, v: Any?) = javaClass.getDeclaredField(n).apply { isAccessible = true }.set(this, v)
    private fun Any.leer(n: String): Any? = javaClass.getDeclaredField(n).apply { isAccessible = true }.get(this)
    private fun Any.llamar(n: String, vararg a: Any?) = javaClass.declaredMethods.single { it.name == n }.apply { isAccessible = true }.invoke(this, *a)

    private val ROSARIO = 2608; private val CORREA = 2618
    private fun lleva(indice: Int, id: Int, puesto: Long, refino: Int = 0) = EnMochila(indice, id, 5, 1, puesto, refino)
    /** SandSliner con el Rosario y una Correa de Matyr puestos y otra en la mochila. */
    private fun sand() = Acompanante(1).apply {
        nombre = "SandSliner"; nivel = 79; claseId = 19; mapa = "gef_fild06.gat"; paso = Paso.CAZANDO
        build = Registro.datos.builds.first { it.id == "bardo-aspd" }
        mochila = listOf(lleva(1, 1918, 2, 5), lleva(2, 2103, 32, 8), lleva(3, 15031, 16), lleva(4, 2571, 4), lleva(5, 2418, 64), lleva(6, 2224, 768, 10), lleva(7, 2270, 1),
            lleva(8, ROSARIO, 8), lleva(9, CORREA, 128), lleva(10, CORREA, 0))
    }
    /** Lo que vale cada bono en dos mapas: en uno la SUE del Rosario vale lo suyo; en el otro, nada, y la AGI de la Correa más. */
    private fun enUnMapa() = PesosDeRunas.guardar("bardo-aspd", mapOf("def" to 0.25))
    private fun enOtroMapa() = PesosDeRunas.guardar("bardo-aspd", mapOf("def" to 0.25, "luk" to 0.0, "agi" to 0.8))

    @Before @After fun deCero() {
        PesosDeRunas.olvidar(); Autopiloto.fueraDeLaBuild = true; Autopiloto.progresionEquipo = true
        Registro.recienQuitadas.cargar("[]"); Autopiloto.planesEquipo = emptyMap(); Acompanantes.lista.clear()
    }

    private val almacenes by lazy { AlmacenesEnArchivos(tmp.root) }
    private val caza by lazy { Caza(almacenes, LadoDeMentira()) }
    private val sesion by lazy { Sesion(red, TablaDeTamanos.delRecurso()) {}.apply {
        poner("paso", Paso.CAZANDO); poner("conectada", true); poner("conexion", 1); poner("ahora", 200_000L); poner("redConfiableDesde", 1L) } }

    /** Una vuelta de la app (la de cada 8 s): lo que pide ponerse, ya puesto como contestaría el servidor; null = nada. */
    private fun vuelta(a: Acompanante): Int? {
        (caza.leer("mochilaRevisadaEn") as HashMap<*, *>).clear(); (caza.leer("intentosDePonerse") as HashMap<*, *>).clear()
        pedidos.clear()
        caza.llamar("ponerseDeLaMochila", sesion, a)
        val (i, donde) = pedidos.singleOrNull() ?: return null.also { assertTrue(pedidos.isEmpty()) }
        val id = a.mochila.first { it.indice == i }.itemId
        a.mochila = a.mochila.map { o -> if (o.indice == i) o.copy(puesto = donde.toLong()) else if (o.puesto.toInt() and donde != 0) o.copy(puesto = 0) else o }
        return id
    }

    @Test fun `la opcion manda tambien en lo que se pone`() {
        Autopiloto.fueraDeLaBuild = false
        assertTrue(EquipoDeBuild.soloLaBuild)
        Autopiloto.fueraDeLaBuild = true
        assertFalse(EquipoDeBuild.soloLaBuild)
        // Y al cargar lo guardado.
        Autopiloto.fueraDeLaBuild = false; Preferencias.guardarAutopiloto(almacenes); Autopiloto.fueraDeLaBuild = true
        Preferencias.cargarAutopiloto(almacenes)
        assertTrue(EquipoDeBuild.soloLaBuild)
    }

    @Test fun `con Solo la build el Rosario se queda puesto`() {
        val a = sand()
        Autopiloto.fueraDeLaBuild = false
        enOtroMapa(); assertNull(vuelta(a))
        enUnMapa(); assertNull(vuelta(a))
        assertEquals(8L, a.mochila.first { it.itemId == ROSARIO }.puesto)
        // Con «Lo que rinda más», entra la Correa.
        Autopiloto.fueraDeLaBuild = true
        enOtroMapa(); assertEquals(CORREA, vuelta(a))
    }

    @Test fun `lo que quito no vuelve en 24 horas`() {
        val a = sand()
        enOtroMapa(); assertEquals(CORREA, vuelta(a))
        // En el mapa siguiente el Rosario rinde más: antes volvía, y en el otro la Correa, toda la noche.
        enUnMapa(); assertNull(vuelta(a))
        val rosario = a.mochila.first { it.itemId == ROSARIO }
        val hasta = Registro.quitadaHasta("SandSliner", rosario, a.mochila, a.build, 79)
        assertTrue("$hasta", hasta != null && hasta - System.currentTimeMillis() in 23 * 3_600_000L..24 * 3_600_000L)
        // Se guarda con el historial y sigue al volver a abrir la app.
        caza.llamar("guardarHistorial")
        val guardado = almacenes.guardado("historial-combate").getString("quitadas", null)
        assertEquals(Registro.recienQuitadas.aTexto(), guardado)
        // Pasadas las 24 horas, vuelve; y si le queda un lugar vacío, en el momento.
        Registro.recienQuitadas.cargar(guardado!!.replace(Regex("\"e\":(\\d+)")) { "\"e\":${it.groupValues[1].toLong() - 25 * 3_600_000L}" })
        assertEquals(ROSARIO, vuelta(a))
        Registro.recienQuitadas.cargar(guardado)
        val b = sand().apply { mochila = mochila.map { if (it.itemId == CORREA) it.copy(puesto = 0) else it }.map { if (it.itemId == ROSARIO) it.copy(puesto = 0) else it } }
        assertEquals(ROSARIO, vuelta(b))
    }
}
