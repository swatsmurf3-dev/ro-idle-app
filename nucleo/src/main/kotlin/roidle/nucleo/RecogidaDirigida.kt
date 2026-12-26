package roidle.nucleo

/**
 * La recogida dirigida (v1.371; Angel, 25-dic, con lo que le contestó el asistente del juego): con «Bolsa común» lo de cada baja va por turnos
 * a uno del grupo, y el turno salta al que está muerto, en otro mapa o canal, o con la recogida apagada. Buscando una pieza, recogen solo los
 * que la buscan ([PlanDeFarmeo.quienesRecogen]): lo que mata cualquiera del grupo les toca a ellos.
 *
 * El asistente avisa que puede equivocarse, así que la app lo comprueba ([Vigia]): si a uno con la recogida apagada le siguen llegando los
 * objetos de los monstruos del mapa, el juego no salta su turno; se deja de dirigir ([PlanDeFarmeo.recogidaDirige]) y todos vuelven a recoger.
 *
 * Lo mismo con lo que pide juntar una misión (Angel, 26-dic: «Aplica la misma regla para misiones en grupo y para cuando uno tenga que hacer
 * sus misiones del eden»): mientras el grupo caza el objeto de la misión o del curso del Eden de uno, recogen solo los que lo juntan
 * ([paraJuntar]); cada uno en su zona, [PilotoDelPase.enZonas].
 */
object RecogidaDirigida {
    /** Lo que se espera desde que la recogida quedó apagada antes de contar: lo que ya venía en camino no cuenta. */
    const val GRACIA_MS = 60_000L
    /** Con estos objetos de los monstruos del mapa recibidos con la recogida apagada, el juego no salta su turno. */
    const val UMBRAL = 10L

    /**
     * Si [nombre] deja la recogida encendida. Siempre, menos en una salida a buscar piezas ([enLaSalida]: con su grupo, en el mapa de la
     * salida) con la bolsa común ([botinComun]) donde recogen solo otros ([recogen]; vacío = todos).
     */
    fun enciende(nombre: String, recogen: Set<String>?, enLaSalida: Boolean, botinComun: Boolean): Boolean =
        !PlanDeFarmeo.recogidaDirige || !enLaSalida || !botinComun || PlanDeFarmeo.recoge(nombre, recogen)

    /**
     * Lo que el grupo junta ahora para una misión (v1.371): el objeto [itemId], en [mapa], para «[mision]» de [de]; con la bolsa común lo
     * recogen solo [recogen] (vacío = todos, como siempre).
     */
    data class Junta(val mision: String, val de: String, val mapa: String, val itemId: Int, val recogen: Set<String>)

    /**
     * Los que juntan [itemId] para una misión (v1.371): la tienen aceptada, sin entregar, y le falta ese objeto. [misiones]: las de cada uno,
     * por su nombre (sus cursos del Eden van ahí, como misiones).
     */
    fun juntan(itemId: Int, misiones: Map<String, List<Mision>>): Set<String> =
        misiones.filter { (_, l) -> l.any { m -> m.aceptada && !m.lista && m.objetivos.any { it.itemId == itemId && !it.completo } } }.keys

    /**
     * Quiénes recogen mientras el grupo junta [itemId] para la misión de [dueno] con la «Bolsa común» (v1.371): él, los demás que también lo
     * juntan ([juntan]) y los que no pueden ceder lo suyo ([PlanDeFarmeo.ZENY_PARA_CEDER]). [grupo]: el nombre y el zeny de cada uno de los
     * que cazan juntos. Vacío = nada que cambiar: recogen todos, o apagar la recogida no dirige el botín ([PlanDeFarmeo.recogidaDirige]).
     */
    fun paraJuntar(itemId: Int, dueno: String, misiones: Map<String, List<Mision>>, grupo: List<Pair<String, Long?>>): Set<String> {
        // Solo cuentan los del grupo: una misión de quien caza aparte no cambia quién recoge aquí.
        val buscan = (juntan(itemId, misiones) + dueno).filter { b -> b.isNotBlank() && grupo.any { it.first.trim().equals(b.trim(), ignoreCase = true) } }
        return PlanDeFarmeo.recogenDe(grupo, buscan)
    }

    /** Lo que vio el [Vigia]: a [quien] le llegaron [objetos] de los monstruos del mapa en [minutos] min con la recogida apagada. */
    data class Aviso(val quien: String, val objetos: Long, val minutos: Long) {
        fun texto(): String = "$quien tiene la recogida apagada y le siguieron llegando objetos de los monstruos ($objetos en $minutos min): " +
            "el juego no salta su turno de la Bolsa común como dijo su asistente. Todos vuelven a recoger y el botín se reparte entre todos, como antes."
    }

    /** Mira si a los que tienen la recogida apagada les sigue llegando lo de los monstruos del mapa. */
    class Vigia {
        private class Uno(val desde: Long, var base: Long?)
        private val apagadas = HashMap<String, Uno>()

        /**
         * [apagada]: la recogida de [quien] ya está apagada en su bot (por la app, en una salida); [recogidos]: cuántos objetos de los
         * monstruos del mapa lleva recogidos en la sesión ([Botin.de]). El [Aviso] cuando, pasada la [GRACIA_MS], le llegaron [UMBRAL] o más.
         */
        @Synchronized fun mirar(quien: String, apagada: Boolean, recogidos: Long, ahora: Long): Aviso? {
            val k = quien.trim().lowercase()
            if (!apagada) { apagadas.remove(k); return null }
            val u = apagadas.getOrPut(k) { Uno(ahora, null) }
            if (ahora - u.desde < GRACIA_MS) return null
            val base = u.base ?: recogidos.also { u.base = it }
            // La cuenta de la sesión volvió a empezar (otra conexión): se mide desde ahí.
            if (recogidos < base) { u.base = recogidos; return null }
            return if (recogidos - base >= UMBRAL) Aviso(quien, recogidos - base, (ahora - u.desde) / 60_000L) else null
        }

        @Synchronized fun olvidar() = apagadas.clear()
    }
}
