package roidle.nucleo

import org.json.JSONArray

/**
 * Las builds calculadas con el motor de combate del juego para cada clase (juego.json › buildsCalculadas, de
 * herramientas/builds-calculadas.py): atributos por fase que caben en los puntos de cada nivel, habilidades en orden con
 * sus etapas, equipo completo por fase y ranura con cartas, y los números del motor. Una con el mismo id que una de la app
 * la reemplaza (quien la seguía sigue con la nueva); las demás se agregan junto a las de su clase.
 */
object BuildsCalculadas {
    fun aplicar(builds: List<Build>, a: JSONArray?): List<Build> {
        a ?: return builds
        val nuevas = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o -> try { Build.leerCalculada(o) } catch (e: Exception) { null } }
        if (nuevas.isEmpty()) return builds
        val porId = nuevas.associateBy { it.id }
        val salida = builds.map { porId[it.id] ?: it }.toMutableList()
        for (n in nuevas.filter { b -> builds.none { it.id == b.id } }) {
            // Junto a las de su misma clase final (si no hay, al final).
            val i = salida.indexOfLast { it.camino.lastOrNull() == n.camino.lastOrNull() }
            if (i >= 0) salida.add(i + 1, n) else salida += n
        }
        return salida
    }
}
