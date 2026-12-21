package roidle.nucleo

import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.assertEquals

/**
 * v1.317: la cola del piloto de misiones la cambian la pantalla («Hacer», «Quitar», «Detener») y el servicio, cada uno desde su hilo.
 * Poner algo detrás de lo que no es relleno calculaba el lugar y después insertaba: si en el medio el otro hilo quitaba algo, `add` se
 * caía con IndexOutOfBounds. En la pantalla eso cerraba la app; en el servicio, la misión que pasaba al final de su parte (ya sacada de
 * la cola para moverla) no volvía a entrar. Las pruebas meten al otro hilo justo en ese momento.
 */
class ColaEntreHilosV317Test {
    /** La cola donde el otro hilo quita [quita] justo antes de la primera inserción con lugar, como cuando cae entre el cálculo y el `add`. */
    private class ColaQueCambia(vararg ids: String, private val quita: String) : CopyOnWriteArrayList<String>(ids.toList()) {
        private var hecho = false
        override fun add(index: Int, element: String) {
            if (!hecho) { hecho = true; remove(quita) }
            super.add(index, element)
        }
    }

    private fun conCola(p: PilotoDeMisiones, cola: CopyOnWriteArrayList<String>) =
        PilotoDeMisiones::class.java.getDeclaredField("cola").apply { isAccessible = true }.set(p, cola)

    @Test
    fun `agregar no se cae si la pantalla quita algo en el medio`() {
        val p = PilotoDeMisiones()
        conCola(p, ColaQueCambia("a", "b", quita = "a"))
        p.agregar("c")
        assertEquals(listOf("b", "c"), p.cola.toList())
    }

    @Test
    fun `la mision que pasa al final de su parte no se pierde`() {
        val p = PilotoDeMisiones()
        conCola(p, ColaQueCambia("a", "b", "c", quita = "b"))
        PilotoDeMisiones::class.java.getDeclaredMethod("alFinalDeSuParte", String::class.java).apply { isAccessible = true }.invoke(p, "a")
        assertEquals(listOf("c", "a"), p.cola.toList())
    }

    @Test
    fun `sin nadie en el medio el orden es el de siempre`() {
        val p = PilotoDeMisiones()
        p.agregarSola("jornada-1", relleno = true)
        p.agregar("a"); p.agregar("b")
        // Lo nuevo va detrás de lo que no es relleno y delante de lo de relleno.
        assertEquals(listOf("a", "b", "jornada-1"), p.cola.toList())
        PilotoDeMisiones::class.java.getDeclaredMethod("alFinalDeSuParte", String::class.java).apply { isAccessible = true }.invoke(p, "a")
        assertEquals(listOf("b", "a", "jornada-1"), p.cola.toList())
    }
}
