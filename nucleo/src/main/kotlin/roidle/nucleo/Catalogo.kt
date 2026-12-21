package roidle.nucleo

import org.json.JSONObject

/**
 * El catálogo de caza del servidor (ZC_RAGIDLE_CATALOGO), que llega en varias partes (`parte` de
 * `partes`, con la misma `fixo`). Trae los mapas con su nivel, monstruos y EXP promedio, la tabla
 * de EXP por diferencia de nivel y cuántos jugadores hay en cada mapa.
 */
data class MonstruoDelMapa(val id: Int, val nombre: String, val drops: List<Int>)

data class MapaDelCatalogo(
    val id: String,
    val nombre: String,
    val region: String,
    val nivelQueAbre: Int,
    val nivelMin: Int,
    val nivelMedio: Double,
    val nivelMax: Int,
    val monstruos: List<MonstruoDelMapa>,
    val expBase: Double,
    val expClase: Double,
    val tieneMvp: Boolean,
)

class Catalogo(
    val mapas: List<MapaDelCatalogo>,
    /** Por cada diferencia (nivel del monstruo − el tuyo), desde [expDesde], el % de EXP que recibes. */
    val expDesde: Int,
    val expTasas: List<Int>,
    val jugadores: Map<String, Int>,
    val nivel: Int?,
    val mapaActual: String?,
    /** Las praças (EXP, Zeny, MVP) con el tiempo de hoy y si se puede entrar; null si el servidor no las mandó. */
    val pracas: List<Praca>? = null,
    /** Lo que el servidor midió de la caza de este personaje en cada mapa (v1.316); null si no vino. */
    val medida: CazaMedida? = null,
) {
    fun tasaExp(diferencia: Int): Int {
        if (expTasas.isEmpty()) return 100
        val i = (diferencia - expDesde).coerceIn(0, expTasas.lastIndex)
        return expTasas[i]
    }

    /** Los mapas por id (el primero de cada id, como la búsqueda de antes): v1.186, antes cada consulta recorría la lista entera. */
    private val porId: Map<String, MapaDelCatalogo> = HashMap<String, MapaDelCatalogo>(mapas.size * 2).also { m -> for (x in mapas) m.putIfAbsent(x.id, x) }

    fun mapa(id: String): MapaDelCatalogo? = porId[id]
}

/** Junta las partes del catálogo; cuando están todas, arma el [Catalogo]. */
class ArmadorDeCatalogo {
    private var fixo: String? = null
    private val partes = sortedMapOf<Int, JSONObject>()
    private var total = 0

    /** Devuelve el catálogo completo cuando llegó la última parte; si no, null. */
    fun agregar(texto: String): Catalogo? {
        val j = try { JSONObject(texto) } catch (e: Exception) { return null }
        val f = j.optString("fixo")
        val parte = j.optInt("parte", 1)
        // Como el cliente del juego: la parte 1 empieza un catálogo nuevo y el completo ya no guarda sus partes. Antes, con la
        // misma `fixo`, las del catálogo anterior seguían ahí y la parte 1 de una actualización ya «completaba» uno mezclado con
        // las viejas 2..N (sus mapas y su gente por mapa, de antes).
        if (f != fixo || parte == 1) { fixo = f; partes.clear() }
        total = j.optInt("partes", 1)
        partes[parte] = j
        if (partes.size < total) return null
        return armar(partes.values.toList()).also { partes.clear() }
    }

    companion object {
        fun armar(partes: List<JSONObject>): Catalogo {
            val mapas = ArrayList<MapaDelCatalogo>()
            var desde = 0
            var tasas = emptyList<Int>()
            val jugadores = HashMap<String, Int>()
            var nivel: Int? = null
            var actual: String? = null
            var pracas: List<Praca>? = null
            var bloqueMedida: JSONObject? = null
            for (j in partes) {
                j.optJSONObject("cacaMedida")?.let { bloqueMedida = it }
                Praca.leer(j.optJSONArray("pracas"))?.let { pracas = it }
                j.optJSONObject("taxaDeExpPorDiferenca")?.let { t ->
                    desde = t.optInt("de")
                    tasas = t.optJSONArray("taxas")?.let { a -> (0 until a.length()).map { a.optInt(it) } } ?: tasas
                }
                j.optJSONObject("jogadoresPorMapa")?.let { m -> m.keys().forEach { k -> jugadores[k] = m.optInt(k) } }
                if (j.has("nivel")) nivel = j.optInt("nivel")
                j.optString("mapaAtual").ifBlank { null }?.let { actual = it }
                val lista = j.optJSONArray("mapas") ?: continue
                for (i in 0 until lista.length()) {
                    val m = lista.optJSONObject(i) ?: continue
                    val mons = m.optJSONArray("monstros")?.let { a ->
                        (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { mo ->
                            MonstruoDelMapa(mo.optInt("mobId"), mo.optString("nome"),
                                mo.optJSONArray("drops")?.let { d -> (0 until d.length()).map { d.optInt(it) } } ?: emptyList())
                        }
                    } ?: emptyList()
                    val exp = m.optJSONArray("expMedia")
                    mapas += MapaDelCatalogo(
                        id = m.optString("mapa"), nombre = m.optString("rotulo"), region = m.optString("regiao"),
                        nivelQueAbre = m.optInt("nivelQueAbre"), nivelMin = m.optInt("nivelMinimo"),
                        nivelMedio = m.optDouble("nivelMedio", 0.0), nivelMax = m.optInt("nivelMaximo"),
                        monstruos = mons, expBase = exp?.optDouble(0, 0.0) ?: 0.0, expClase = exp?.optDouble(1, 0.0) ?: 0.0,
                        tieneMvp = !m.isNull("mvp") && m.optJSONObject("mvp") != null,
                    )
                }
            }
            // El sello de cada mapa va en el orden de todos los mapas de las partes, como los junta el cliente (antes de quitar repetidos).
            val medida = CazaMedida.leer(bloqueMedida, mapas.map { it.id })
            return Catalogo(mapas.distinctBy { it.id }, desde, tasas, jugadores, nivel, actual, pracas, medida)
        }
    }
}
