package roidle.caza

import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Las piezas de la caza fuera del celular (v1.308): el reloj y la pantalla que no hay. En el celular las pone la app (`AppRoIdle`). */
class PlataformaTest {
    @Test fun `el reloj avanza y no vuelve atrás`() {
        val a = Plataforma.ahora()
        Thread.sleep(30)
        val b = Plataforma.ahora()
        assertTrue(b - a >= 25, "pasaron ${b - a} ms")
        assertTrue((1..1000).map { Plataforma.ahora() }.zipWithNext().all { (x, y) -> y >= x })
    }

    @Test fun `sin pantalla, lo que se le manda corre después, de a uno y en orden, en su hilo`() {
        val p = SinPantalla
        val orden = Collections.synchronizedList(ArrayList<String>())
        val hilos = Collections.synchronizedList(ArrayList<String>())
        val listo = CountDownLatch(3)
        val desde = System.nanoTime()
        var tardo = 0L
        p.despues(60) {
            tardo = (System.nanoTime() - desde) / 1_000_000
            orden += "segundo"; hilos += Thread.currentThread().name; listo.countDown()
        }
        p.despues(0) { orden += "primero"; hilos += Thread.currentThread().name; listo.countDown() }
        p.despues(120) { orden += "tercero"; hilos += Thread.currentThread().name; listo.countDown() }
        assertTrue(listo.await(5, TimeUnit.SECONDS))
        assertEquals(listOf("primero", "segundo", "tercero"), orden)
        assertTrue(tardo >= 55, "corrió a los $tardo ms")
        assertEquals(setOf("pantalla"), hilos.toSet())
    }

    @Test fun `sin pantalla nunca se está en su hilo, ni en el suyo - ahí se puede esperar lo lento`() {
        assertFalse(SinPantalla.enSuHilo())
        val adentro = CountDownLatch(1)
        var dijo = true
        SinPantalla.despues(0) { dijo = SinPantalla.enSuHilo(); adentro.countDown() }
        assertTrue(adentro.await(5, TimeUnit.SECONDS))
        assertFalse(dijo)
    }

    @Test fun `una falla en el hilo de la pantalla va a quien atiende las fallas - y el hilo sigue`() {
        // En el celular cerraría la app; el programa del servidor la anota y se cierra para que el sistema lo vuelva a arrancar (v1.311).
        val antes = Thread.getDefaultUncaughtExceptionHandler()
        val fallas = LinkedBlockingQueue<String>()
        Thread.setDefaultUncaughtExceptionHandler { hilo, e -> fallas.add("${hilo.name}: ${e.message}") }
        try {
            SinPantalla.despues(0) { error("se rompió") }
            assertEquals("pantalla: se rompió", fallas.poll(5, TimeUnit.SECONDS))
            val sigue = CountDownLatch(1)
            SinPantalla.despues(0) { sigue.countDown() }
            assertTrue(sigue.await(5, TimeUnit.SECONDS))
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(antes)
        }
    }

    @Test fun `por omisión, la del servidor - sin prioridad de fondo que poner`() {
        assertEquals(SinPantalla, Plataforma.pantalla)
        Plataforma.deFondo()
    }
}
