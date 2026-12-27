package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.nucleo.DirectorDeEquipo
import roidle.nucleo.EnMochila
import roidle.nucleo.Evento
import roidle.nucleo.Paso
import roidle.nucleo.Red
import roidle.nucleo.Sesion
import roidle.nucleo.TablaDeTamanos

/**
 * La segunda daga (v1.385; la build oficial «Asesino Cruzado de Dos Dagas»), desde la vuelta de la caza que pone lo de la mochila hasta el pedido que sale al
 * servidor: va a la mano izquierda (el lugar 32), y la que ya lleva en la derecha, aunque sea igual, no cuenta como esa.
 */
class SegundaDagaV385Test {
    @get:Rule val tmp = TemporaryFolder()

    private class LadoDeMentira : LadoDeLaCaza {
        override fun enCurso(texto: String): Boolean = true
        override fun avisar(id: Int, titulo: String, texto: String) {}
        override fun despierto(si: Boolean) {}
        override fun termino() {}
        override fun alReloj(tranquilo: Boolean) {}
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
    }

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

    private val GLADIUS = 1219; private val ESCUDO = 2101
    private fun lleva(indice: Int, id: Int, puesto: Long) = EnMochila(indice, id, 5, 1, puesto, 0)
    private fun draus() = Acompanante(1).apply {
        nombre = "Draus"; nivel = 60; claseId = 4013; mapa = "gef_fild06.gat"; paso = Paso.CAZANDO
        build = Registro.datos.oficiales.first { it.id == "Assassin_Cross/duas-adagas" }.paraClase(4013)
        mochila = listOf(lleva(1, GLADIUS, 2), lleva(2, ESCUDO, 32), lleva(3, GLADIUS, 0))
    }

    @Before @After fun deCero() {
        Autopiloto.progresionEquipo = true; Registro.recienQuitadas.cargar("[]"); Autopiloto.planesEquipo = emptyMap(); Acompanantes.lista.clear()
    }

    private val caza by lazy { Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira()) }
    private val sesion by lazy { Sesion(red, TablaDeTamanos.delRecurso()) {}.apply {
        poner("paso", Paso.CAZANDO); poner("conectada", true); poner("conexion", 1); poner("ahora", 200_000L); poner("redConfiableDesde", 1L) } }

    /** Una vuelta de la app (la de cada 8 s): lo que pide ponerse, sin olvidar lo que ya intentó. */
    private fun vuelta(a: Acompanante): List<Pair<Int, Int>> {
        (caza.leer("mochilaRevisadaEn") as HashMap<*, *>).clear(); pedidos.clear()
        caza.llamar("ponerseDeLaMochila", sesion, a)
        return pedidos.toList()
    }

    @Test fun `se pone la segunda en la mano izquierda, y no la repite si el servidor no contesta`() {
        val a = draus()
        assertEquals(listOf(3 to 32), vuelta(a))
        // Todavía sin poner: la igual que lleva en la derecha no es esa, así que espera los 2 minutos en vez de pedirla cada 8 segundos.
        assertEquals(emptyList<Pair<Int, Int>>(), vuelta(a))
        @Suppress("UNCHECKED_CAST") val intentos = caza.leer("intentosDePonerse") as HashMap<String, Pair<Int, Long>>
        assertEquals(setOf("Draus:$GLADIUS:32"), intentos.keys)
        // Puesta (y el escudo, fuera): deja de contar como intento y no vuelve a cambiar nada.
        a.mochila = listOf(lleva(1, GLADIUS, 2), lleva(2, ESCUDO, 0), lleva(3, GLADIUS, 32))
        assertEquals(emptyList<Pair<Int, Int>>(), vuelta(a))
        assertTrue(intentos.isEmpty())
    }

    @Test fun `la clave de cada intento lleva su mano`() {
        fun lugar(id: Int, donde: Int) = DirectorDeEquipo.lugarDeIntento(Registro.datos.objeto(id)?.equipo, donde)
        // La daga: la derecha, sin lugar; la izquierda, el suyo. Un escudo va siempre ahí: sin lugar, como lo da la guía. Los accesorios, como antes.
        assertEquals(listOf(0, 32, 0, 8, 128), listOf(lugar(GLADIUS, 2), lugar(GLADIUS, 32), lugar(ESCUDO, 32), lugar(2608, 8), lugar(2608, 128)))
        assertEquals(listOf("$GLADIUS", "$GLADIUS:32"), listOf(DirectorDeEquipo.claveDeIntento(GLADIUS, 0), DirectorDeEquipo.claveDeIntento(GLADIUS, 32)))
    }
}
