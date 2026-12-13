package roidle.app

import roidle.nucleo.EditarConfig
import roidle.nucleo.PlanDeFarmeo

/**
 * «Farmear el equipo» (v1.223): la salida que lleva el servicio de caza y lo que leen el autopiloto (quién caza solo, para lo que valen
 * sus runas de defensa) y la config de cada acompañante (su «No grupo»: «Farmar por conta própria» o «Seguir o líder»).
 */
object FarmeoDeEquipo {
    /** Los topes por día que se pueden elegir, en minutos. */
    val MINUTOS = listOf(30, 60, 120, 240)

    /** La salida de ahora (null = ninguna). */
    @Volatile var salida: PlanDeFarmeo.Salida? = null
    /** El líder ya llegó al mapa de la salida: hasta entonces todos siguen al líder. */
    @Volatile var enElMapa = false
    /** Lo que se muestra: la salida, o por qué no hay. */
    @Volatile var texto = ""
    /** Los que la app pasó a «Farmar»: vuelven a «Seguir» aunque se apague el modo. */
    private val porRestaurar: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    private fun clave(nombre: String) = nombre.trim().lowercase()

    /** Farmea su zona ahora: le pegan solo a él (para lo que valen sus runas de defensa). */
    fun cazaSolo(nombre: String): Boolean = enElMapa && PlanDeFarmeo.modoDe(nombre, salida, true) == EditarConfig.FARMAR

    /**
     * Lo que va en «No grupo» del bot de [nombre]: «farmar» si farmea en la salida y el líder ya llegó; «seguir» con el modo encendido
     * ([activo]) o si la app lo había pasado a «Farmar». Null = no se toca (lo que hayas puesto tú en el juego se respeta).
     */
    fun modoDe(nombre: String, activo: Boolean): String? {
        val m = PlanDeFarmeo.modoDe(nombre, salida, enElMapa)
        if (m == EditarConfig.FARMAR) { porRestaurar += clave(nombre); return m }
        return if (activo || clave(nombre) in porRestaurar) m else null
    }

    /** Ya quedó en «Seguir»: deja de vigilarlo. */
    fun restaurado(nombre: String) { porRestaurar -= clave(nombre) }

    /** «30 min», «1 h», «2 h»… */
    fun textoMinutos(m: Int): String = if (m < 60) "$m min" else "${m / 60} h"
}
