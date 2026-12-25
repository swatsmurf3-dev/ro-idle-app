package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * El equipo de cada build medido con el motor del juego (v1.350, Angel: «que las builds y el equipamiento sean los indicados, calcula todos los
 * efectos, efectos de conjuntos»; `herramientas/equipo-medido/`, en juego.json `equipoMedido`). Cada pieza que su clase puede ponerse y se
 * consigue (tienda o monstruos comunes de un mapa abierto a ese nivel) se prueba con todo lo demás puesto, con sus efectos y los conjuntos que
 * completa: cuánto pega y cuánto aguanta contra los monstruos de los mapas donde más caza esa build. Lo que mide mejor va primero en su ranura;
 * lo que decía la guía queda detrás, como alternativa: lo que se vende se sigue comprando mientras cae lo otro.
 */
object EquipoMedido {
    /** Las piezas de una ranura para la fase de [nivel], de la mejor a la peor, y por qué ([porque], con lo medido). */
    data class Pieza(val nivel: Int, val ranura: RanuraDeBuild, val objetos: List<Int>, val porque: String)

    /** {"build": [[nivel, "ranura", [ids], "por qué"], …]} (la ranura, con su clave del juego; dos de «acessorio» = una por accesorio). */
    fun leer(o: JSONObject?): Map<String, List<Pieza>> {
        o ?: return emptyMap()
        return o.keys().asSequence().associateWith { id ->
            val a = o.optJSONArray(id) ?: JSONArray()
            (0 until a.length()).mapNotNull { i ->
                val p = a.optJSONArray(i) ?: return@mapNotNull null
                val ids = p.optJSONArray(2)?.let { x -> (0 until x.length()).map { x.optInt(it) }.filter { it > 0 } }.orEmpty()
                val r = RanuraDeBuild.de(p.optString(1)) ?: return@mapNotNull null
                if (ids.isEmpty()) null else Pieza(p.optInt(0), r, ids, p.optString(3))
            }
        }.filterValues { it.isNotEmpty() }
    }

    /** Cada build con lo medido delante en las ranuras que lo tienen. */
    fun aplicar(builds: List<Build>, medido: Map<String, List<Pieza>>): List<Build> =
        if (medido.isEmpty()) builds else builds.map { b -> medido[b.id]?.let { aplicar(b, it) } ?: b }

    private fun aplicar(b: Build, medido: List<Pieza>): Build {
        val porFase = medido.groupBy { p -> b.equipoCompleto.indexOfFirst { p.nivel in it.desde..it.hasta } }
        return b.copy(equipoCompleto = b.equipoCompleto.mapIndexed { i, f -> porFase[i]?.let { conLoMedido(f, it) } ?: f })
    }

    private fun conLoMedido(f: EquipoDeFase, medido: List<Pieza>): EquipoDeFase {
        val quedan = medido.groupBy { it.ranura }.mapValues { it.value.toMutableList() }
        val piezas = f.piezas.map { p ->
            val m = quedan[p.ranura]?.removeFirstOrNull() ?: return@map p
            val ids = (m.objetos + p.todas).distinct()
            PiezaDeBuild(p.ranura, ids.first(), ids.drop(1), m.porque.ifBlank { p.porque })
        }
        // Una ranura que la guía dejaba vacía (el casco del medio, el de abajo).
        val nuevas = quedan.values.flatten().map { m -> PiezaDeBuild(m.ranura, m.objetos.first(), m.objetos.drop(1).distinct(), m.porque) }
        return f.copy(piezas = piezas + nuevas)
    }
}
