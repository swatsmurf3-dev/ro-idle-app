package roidle.app

/**
 * Las cuentas de los dos teléfonos de un grupo se manejan desde el que lo lleva (v1.386, [roidle.nucleo.MandoDelGrupo]): lo que la pantalla necesita saber de eso. Lo
 * pone la caza cada segundo ([Sincronia]).
 */
object MandoEntreTelefonos {
    /** Qué tiene del otro teléfono el que lleva el grupo. */
    enum class Alla {
        /** Nada: el grupo no va en dos teléfonos, lo lleva el otro, o todavía no se encuentran. */
        NADA,
        /** El otro tiene una app de antes, que no sabe de esto: hay que actualizarla. */
        APP_DE_ANTES,
        /** Se cortó hace poco: se ve lo último que contó, y no se le puede pedir nada. */
        CORTADO,
        /** Sus personajes se ven y se cambian desde aquí. */
        LISTO,
    }

    /** La app está a la vista en este teléfono (lo pone la pantalla): si lleva el grupo, el otro le va contando cómo están los suyos. */
    @Volatile var aLaVista = false
    @Volatile var alla = Alla.NADA
        private set
    /** Las opciones generales de este teléfono las pone el otro, que lleva el grupo ([AjustesDelGrupo]). */
    @Volatile var loPoneElOtro = false
        private set

    /** Lo de este segundo; devuelve si cambió. */
    fun ver(deAlla: Alla, puestas: Boolean): Boolean {
        val cambio = deAlla != alla || puestas != loPoneElOtro
        alla = deAlla; loPoneElOtro = puestas
        return cambio
    }

    fun olvidar() { ver(Alla.NADA, false) }
}
