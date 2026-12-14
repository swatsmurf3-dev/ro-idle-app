package roidle.nucleo

import org.json.JSONArray

/**
 * Las partes trascendidas de las builds (v1.239, juego.json › buildsTrascendidas, de herramientas/builds-trascendidas.py): lo que
 * sigue cada build después del renacimiento, calculado con el motor de combate del juego. Cada una va con el id de su build base y
 * la 2ª trascendida a la que llega («clase»); se engancha en [Build.trascendida] solo si esa clase es la trascendida de la última
 * clase de la base (Lord_Knight → Knight). Las que no encajan, o cuya base no está, se ignoran.
 */
object BuildsTrascendidas {
    fun aplicar(builds: List<Build>, a: JSONArray?): List<Build> {
        a ?: return builds
        val porId = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.associateBy { it.optString("id") }
        if (porId.isEmpty()) return builds
        return builds.map { b ->
            val o = porId[b.id] ?: return@map b
            val clase = o.optString("clase")
            if (clase.isBlank() || clase !in Trascendidas.CLASES.values || Trascendidas.base(clase) != b.camino.lastOrNull()) return@map b
            try { b.copy(trascendida = Build.leerTrascendida(o, b)) } catch (e: Exception) { b }
        }
    }
}
