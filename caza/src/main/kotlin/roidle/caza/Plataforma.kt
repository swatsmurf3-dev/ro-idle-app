package roidle.caza

import roidle.nucleo.MandoDelGrupo
import roidle.nucleo.RedLocal
import roidle.nucleo.RedPrivada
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

    /**
     * El wifi por donde se encuentran los dos teléfonos de un grupo (v1.385, [roidle.nucleo.EnlaceDeTelefonos]): en el celular, el suyo aunque también tenga
     * datos (`RedDelWifi`); en el servidor y en las pruebas de la caza no hay (null) y los dos lados van por turnos.
     */
    @Volatile var redLocal: RedLocal? = null

    /** La red privada (Tailscale…) por donde se encuentran si no están en el mismo wifi (v1.394). La pone la app; en el servidor y en las pruebas, null. */
    @Volatile var redPrivada: RedPrivada? = null

    /**
     * Lo que la app sabe hacer con los personajes de los dos teléfonos de un grupo (v1.386, [roidle.nucleo.MandoDelGrupo]): lo pone la app; en el servidor y en
     * las pruebas de la caza no hay (null): ahí no se ven ni se cambian desde el otro.
     */
    @Volatile var mando: MandoDeLaApp? = null

    /** Lo que marca [reloj] ahora. */
    fun ahora(): Long = reloj()
}

/**
 * Los personajes de un grupo en dos teléfonos, como los muestra y los maneja la app (v1.386, [roidle.nucleo.MandoDelGrupo]). La caza lleva y trae; armar una ficha,
 * leerla y hacer lo que se toca en ella es de la app.
 */
interface MandoDeLaApp {
    // En el teléfono que sigue al otro.

    /** Las fichas de los de aquí, para el otro teléfono. [listas] se llama una vez, desde el hilo de la pantalla. */
    fun fichas(listas: (List<MandoDelGrupo.Ficha>) -> Unit)
    /** Hace [p] como si se tocara aquí, y lo contesta (dos veces si tarda: [MandoDelGrupo.Respuesta.sigue]). */
    fun hacer(p: MandoDelGrupo.Pedido, contesta: (MandoDelGrupo.Respuesta) -> Unit)
    /** Ya no las miran: lo que se tenía para armarlas se puede soltar. */
    fun yaNoMiran()

    // En el que lleva el grupo.

    /** Llegaron las [fichas] de los del otro teléfono; vacío, ya no hay ninguna. Desde el hilo del enlace o el de la caza. */
    fun llegaron(fichas: List<MandoDelGrupo.Ficha>)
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
        hilo.schedule({ accion() }, ms, TimeUnit.MILLISECONDS)
    }
}
