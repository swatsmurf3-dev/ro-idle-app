package roidle.nucleo

/**
 * Devolver lo que ignorabas (v1.324): el pase, el equipo, las cartas y el piloto de misiones ponen su propia lista de monstruos ignorados para
 * cazar solo al suyo y, al terminar, vuelve la tuya. La tuya se guarda aparte hasta que el servidor la tenga puesta: antes se borraba al
 * pedírsela y, si en ese momento empezaba otra caza (del pase a una carta, del equipo al pase), la de la caza anterior quedaba guardada como si
 * fuera la tuya. Cuándo pedirla, cuándo esperar y cuándo ya se puede olvidar.
 */
class DevolverIgnorados {
    enum class Que {
        /** Pedirle al servidor que la ponga. */
        PEDIR,
        /** Ya se pidió: falta que conteste. */
        ESPERAR,
        /** Está puesta: ya no hace falta la copia. */
        LISTO,
        /** Después de pedirla quedó otra lista (la cambiaste tú o el autopiloto eligió para otro mapa): vale esa. */
        CAMBIARON,
        /** Se pidió [VECES] veces y el servidor sigue con la de la caza. */
        NO_QUEDO,
    }

    private var pedida: Set<Int>? = null
    private var habia: Set<Int> = emptySet()
    private var pedidaEn = 0L
    private var veces = 0

    /** Si ya se pidió y falta que el servidor la ponga. */
    val esperando: Boolean get() = pedida != null

    /** Empieza otra caza (o ya no hay nada que devolver): la próxima vez se pide de nuevo. */
    fun olvidar() { pedida = null; habia = emptySet(); pedidaEn = 0L; veces = 0 }

    /** Qué hacer para que vuelva [antes] (lo tuyo) cuando el servidor tiene [tiene]. Con LISTO, CAMBIARON o NO_QUEDO ya no se espera nada. */
    fun decidir(antes: Collection<Int>, tiene: Collection<Int>, ahora: Long): Que {
        val tuya = antes.toSet()
        val hay = tiene.toSet()
        if (hay == tuya) { olvidar(); return Que.LISTO }
        if (pedida != tuya) { pedida = tuya; habia = hay; pedidaEn = ahora; veces = 1; return Que.PEDIR }
        if (ahora - pedidaEn < ESPERA_MS) return Que.ESPERAR
        if (hay != habia) { olvidar(); return Que.CAMBIARON }
        if (veces >= VECES) { olvidar(); return Que.NO_QUEDO }
        veces++; pedidaEn = ahora
        return Que.PEDIR
    }

    companion object {
        /** Lo que se espera la respuesta del servidor antes de volver a pedirla. */
        const val ESPERA_MS = 15_000L
        /** Cuántas veces se pide. */
        const val VECES = 3
    }
}
