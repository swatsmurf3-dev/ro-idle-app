package roidle.nucleo

import org.json.JSONObject

/** Metadata archivada de la wiki, no prueba de ejecución. El servidor actual tiene prioridad. */
class ConocimientoHabilidades private constructor(val fuente: String, val skills: Map<Int, Ficha>, private val arboles: JSONObject) {
    data class Ficha(val codigo: String, val nombre: String, val max: Int, val estado: String)
    data class Requisito(val id: Int, val nivel: Int)
    fun requisitos(clase: Int?, id: Int): List<Requisito> {
        val a = clase?.let { arboles.optJSONObject(it.toString()) }?.optJSONObject(id.toString())?.optJSONArray("requisitos") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i -> a.optJSONArray(i)?.let { r -> Requisito(r.optInt(0), r.optInt(1)) } }.filter { it.id > 0 && it.nivel > 0 }
    }
    fun faltantes(clase: Int?, id: Int, niveles: Map<Int, Int>): List<Requisito> =
        requisitos(clase, id).filter { (niveles[it.id] ?: 0) < it.nivel }

    companion object {
        val local: ConocimientoHabilidades by lazy {
            val t = ConocimientoHabilidades::class.java.getResourceAsStream("/roidle/nucleo/conocimiento.json")?.bufferedReader()?.use { it.readText() }
            leer(t)
        }
        fun leer(t: String?): ConocimientoHabilidades {
            val j = try { if (t.isNullOrBlank()) JSONObject() else JSONObject(t) } catch (_: Exception) { JSONObject() }
            val obj = j.optJSONObject("skills") ?: JSONObject()
            val fichas = obj.keys().asSequence().mapNotNull { k ->
                val id = k.toIntOrNull() ?: return@mapNotNull null
                val f = obj.optJSONObject(k) ?: return@mapNotNull null
                id to Ficha(f.optString("codigo"), f.optString("nombre"), f.optInt("max"), f.optString("estado", "desconocido"))
            }.toMap()
            return ConocimientoHabilidades(j.optString("fuente", "catálogo de respaldo"), fichas, j.optJSONObject("clases") ?: JSONObject())
        }
    }
}
