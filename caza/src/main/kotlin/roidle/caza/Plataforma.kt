package roidle.caza

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Lo que la caza le pide al lado donde corre, aparte de lo guardado ([Almacenes]) (v1.308, fase 11.1 del plan): el reloj, el hilo de la
 * pantalla y la prioridad de los hilos de fondo. En el celular lo pone la app al arrancar, con lo de Android (`AppRoIdle`); en el servidor
 * y en las pruebas de la caza quedan los de aquí.
 */
object Plataforma {
    /**
     * Milisegundos de un reloj que no salta (no es la hora): para medir cuánto pasó. En el celular, desde que se prendió, contando lo que
     * estuvo dormido (`SystemClock.elapsedRealtime()`); en el servidor, el de la JVM (en Linux, desde que arrancó la máquina).
     */
    @Volatile var reloj: () -> Long = { System.nanoTime() / 1_000_000L }

    /** El hilo de la pantalla: en el celular, el principal de Android; en el servidor no hay pantalla ([SinPantalla]). */
    @Volatile var pantalla: Pantalla = SinPantalla

    /** Le baja la prioridad al hilo de ahora (el del autopiloto): en el celular, la de fondo de Android; en el servidor, nada. */
    @Volatile var deFondo: () -> Unit = {}

    /** Lo que marca [reloj] ahora. */
    fun ahora(): Long = reloj()
}

/** El hilo de la pantalla (v1.308). */
interface Pantalla {
    /** Si el hilo de ahora es el de la pantalla: ahí no se espera nada lento (Android cierra la app si la pantalla se traba). */
    fun enSuHilo(): Boolean

    /** Hace [accion] en el hilo de la pantalla dentro de [ms] milisegundos. */
    fun despues(ms: Long, accion: () -> Unit)
}

/**
 * Sin pantalla (el servidor y las pruebas de la caza): lo que se le manda corre en un hilo aparte, de a uno y en orden, y nunca se está en
 * el hilo de la pantalla (se puede esperar lo lento).
 */
object SinPantalla : Pantalla {
    private val hilo by lazy {
        Executors.newSingleThreadScheduledExecutor { tarea -> Thread(tarea, "pantalla").apply { isDaemon = true } }
    }

    override fun enSuHilo(): Boolean = false

    override fun despues(ms: Long, accion: () -> Unit) {
        hilo.schedule({
            // Una falla aquí, en el celular, cierra la app (es su hilo de la pantalla). Aquí va a quien atiende las fallas que nadie atrapó
            // (el programa del servidor la anota y se cierra, y el sistema lo vuelve a arrancar, v1.311), en vez de perderse sin que nadie
            // se entere. Sin nadie que las atienda (las pruebas), sale por la consola.
            try { accion() } catch (e: Throwable) { Thread.currentThread().let { it.uncaughtExceptionHandler.uncaughtException(it, e) } }
        }, ms, TimeUnit.MILLISECONDS)
    }
}
