package roidle.nucleo

/**
 * La recogida dirigida (v1.371; Angel, 25-dic, con lo que le contestó el asistente del juego): con «Bolsa común» lo de cada baja va por turnos
 * a uno del grupo, y el turno salta al que está muerto, en otro mapa o canal, o con la recogida apagada. Buscando una pieza, recogen solo los
 * que la buscan ([PlanDeFarmeo.quienesRecogen]): lo que mata cualquiera del grupo les toca a ellos, y a los demás se les apaga la recogida.
 *
 * El asistente avisa que puede equivocarse, así que la app lo mide ([Vigia]): lo que le llega a cada uno, con la recogida apagada o encendida.
 * Lo medido no vuelve a encender la recogida de nadie (v1.372; Angel, 26-dic: «no desactivan la opción de recoger ítems a quien no le
 * corresponde»): solo dice entre cuántos se cuentan las piezas ([PlanDeFarmeo.saltaElTurno]) y sale en el registro y en el informe. En la
 * v1.371, con 10 objetos recibidos todos volvían a recoger y no se probaba más.
 *
 * Lo mismo con lo que pide juntar una misión (Angel, 26-dic: «Aplica la misma regla para misiones en grupo y para cuando uno tenga que hacer
 * sus misiones del eden»): mientras el grupo caza el objeto de la misión o del curso del Eden de uno, recogen solo los que lo juntan
 * ([paraJuntar]); cada uno en su zona, [PilotoDelPase.enZonas].
 */
object RecogidaDirigida {
    /** Lo que se espera desde que la recogida quedó como está (o desde que llegó al mapa) antes de contar: lo que ya venía en camino no cuenta. */
    const val GRACIA_MS = 60_000L
    /** Lo que se mide antes de decir nada. */
    const val VENTANA_MS = 3 * 60_000L
    /** Con menos objetos que estos para el que más recibe de los que recogen, no cae lo bastante para decir nada. */
    const val UMBRAL = 10L

    /**
     * Si [nombre] deja la recogida encendida. Siempre, menos en una salida a buscar piezas ([enLaSalida]: con su grupo, en el mapa de la
     * salida) con la bolsa común ([botinComun]) donde recogen solo otros ([recogen]; vacío = todos).
     */
    fun enciende(nombre: String, recogen: Set<String>?, enLaSalida: Boolean, botinComun: Boolean): Boolean =
        !enLaSalida || !botinComun || PlanDeFarmeo.recoge(nombre, recogen)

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
     * juntan ([juntan]) y el que se quedó sin zeny ([PlanDeFarmeo.ZENY_PARA_CEDER]). [grupo]: el nombre y el zeny de cada uno de los
     * que cazan juntos. Vacío = nada que cambiar: recogen todos.
     */
    fun paraJuntar(itemId: Int, dueno: String, misiones: Map<String, List<Mision>>, grupo: List<Pair<String, Long?>>): Set<String> {
        // Solo cuentan los del grupo: una misión de quien caza aparte no cambia quién recoge aquí.
        val buscan = (juntan(itemId, misiones) + dueno).filter { b -> b.isNotBlank() && grupo.any { it.first.trim().equals(b.trim(), ignoreCase = true) } }
        return PlanDeFarmeo.recogenDe(grupo, buscan)
    }

    /** Lo que le llegó a [quien] (v1.372): [objetos] de los monstruos del mapa en [ms], con la recogida [apagada] o encendida. */
    data class Medida(val quien: String, val apagada: Boolean, val objetos: Long, val ms: Long) {
        val minutos: Long get() = ms / 60_000L
        /** Objetos por minuto. */
        val ritmo: Double get() = if (ms <= 0) 0.0 else objetos * 60_000.0 / ms
        fun texto(): String = "$quien (${if (apagada) "apagada" else "recoge"}): $objetos en $minutos min"
    }

    /** Lo que dicen las medidas del [Vigia]. */
    enum class Veredicto { SALTA, NO_SALTA }

    /**
     * Lo que se concluye (v1.372): con qué medidas. [texto] es lo que va al registro. En los dos casos la recogida queda apagada a quien no
     * busca nada ahí.
     */
    data class Conclusion(val veredicto: Veredicto, val apagada: Medida, val recoge: Medida) {
        fun texto(): String = if (veredicto == Veredicto.SALTA)
            "comprobado: con la recogida apagada a ${apagada.quien} le llegaron ${apagada.objetos} objetos de los monstruos en ${apagada.minutos} min, y a " +
                "${recoge.quien}, que recoge, ${recoge.objetos} en ${recoge.minutos} min. El juego salta su turno de la Bolsa común: lo del grupo va a quien recoge."
        else "${apagada.quien} tiene la recogida apagada y le siguieron llegando objetos de los monstruos (${apagada.objetos} en ${apagada.minutos} min; a " +
            "${recoge.quien}, que recoge, ${recoge.objetos} en ${recoge.minutos} min): el juego no salta su turno de la Bolsa común como dijo su asistente. " +
            "Su recogida queda apagada igual (lo que le llega no depende de ella) y las piezas se cuentan repartidas entre todos, como antes."
    }

    /** «GrinSluner (recoge): 142 en 4 min · MordeSlime (apagada): 0 en 4 min» (v1.372), o vacío si todavía no hay nada medido. */
    fun textoDe(medidas: List<Medida>): String = medidas.sortedWith(compareBy({ it.apagada }, { it.quien })).joinToString(" · ") { it.texto() }

    /**
     * Mide lo que le llega a cada uno en una salida con la recogida dirigida (v1.372): a los que la tienen apagada y a los que recogen, cada
     * uno en su mapa y desde que su recogida quedó como está. En la v1.371 solo miraba a los de la recogida apagada, desde la primera vez que
     * la vio así: con 10 objetos daba el aviso, sin compararlo con nadie.
     */
    class Vigia {
        private class Uno(val quien: String, val mapa: String, val apagada: Boolean, val desde: Long) {
            var base: Long? = null; var baseEn = 0L; var ultimos = 0L; var vistoEn = 0L
            fun medida() = base?.let { Medida(quien, apagada, ultimos - it, vistoEn - baseEn) }
        }
        private val vistos = HashMap<String, Uno>()

        private fun clave(quien: String) = quien.trim().lowercase()

        /**
         * [quien] está en [mapa], en una salida donde no recogen todos, con la recogida [apagada] en su bot o encendida, y lleva [recogidos]
         * objetos de los monstruos de ese mapa en la sesión ([Botin.de]). Al cambiar de mapa o de recogida se mide de nuevo; pasada la
         * [GRACIA_MS], lo que lleva es el punto de partida.
         */
        @Synchronized fun mirar(quien: String, mapa: String, apagada: Boolean, recogidos: Long, ahora: Long) {
            val k = clave(quien)
            val u = vistos[k]?.takeIf { it.mapa == mapa && it.apagada == apagada } ?: Uno(quien.trim(), mapa, apagada, ahora).also { vistos[k] = it }
            if (ahora - u.desde < GRACIA_MS) return
            val base = u.base
            // El punto de partida; o la cuenta de la sesión volvió a empezar (otra conexión): se mide desde ahí.
            if (base == null || recogidos < base) { u.base = recogidos; u.baseEn = ahora }
            u.ultimos = recogidos; u.vistoEn = ahora
        }

        /** [quien] ya no está en una salida así (terminó, cambió de mapa, recogen todos): lo suyo no se compara más. */
        @Synchronized fun dejar(quien: String) { vistos.remove(clave(quien)) }

        @Synchronized fun olvidar() = vistos.clear()

        /** Lo medido hasta ahora a cada uno. */
        @Synchronized fun medidas(): List<Medida> = vistos.values.mapNotNull { it.medida() }

        /**
         * Lo que dicen las medidas de al menos [VENTANA_MS], o null si todavía no se puede decir: al que más recibe de los que recogen le
         * llegaron [UMBRAL] objetos o más, y a uno con la recogida apagada le llega a un ritmo parecido (un tercio o más: el juego no salta
         * su turno) o a ninguno le llega casi nada (menos de un décimo: sí lo salta). Entre medio no se dice nada.
         */
        @Synchronized fun concluir(): Conclusion? {
            val medidas = medidas().filter { it.ms >= VENTANA_MS }
            val recoge = medidas.filter { !it.apagada }.maxByOrNull { it.ritmo }?.takeIf { it.objetos >= UMBRAL } ?: return null
            val apagadas = medidas.filter { it.apagada }.ifEmpty { return null }
            val mas = apagadas.maxByOrNull { it.ritmo }!!
            return when {
                mas.objetos >= UMBRAL && mas.ritmo >= recoge.ritmo / 3 -> Conclusion(Veredicto.NO_SALTA, mas, recoge)
                mas.ritmo <= recoge.ritmo / 10 -> Conclusion(Veredicto.SALTA, mas, recoge)
                else -> null
            }
        }
    }
}
