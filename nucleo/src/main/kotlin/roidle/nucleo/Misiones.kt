package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Las misiones que manda el servidor (ZC_RAGIDLE_MISSOES: `{v:1, missoes:[…], execucao, …}`).
 * Todavía no se vio el formato real con el servidor abierto: este lector es tolerante y busca los
 * campos con los nombres que usa el cliente del juego (`nome`/`titulo`, `estado`, `objetivos` con
 * `atual`/`total`, `recompensas`, `origem`). Lo que no reconoce no lo inventa.
 */
data class Objetivo(val texto: String, val actual: Long?, val total: Long?) {
    val completo: Boolean get() = actual != null && total != null && total > 0 && actual >= total
    fun progreso(): String = if (actual != null && total != null) "$actual/$total" else ""
}

data class Mision(
    val id: String,
    val nombre: String,
    val estado: String,
    val origen: String,
    val dificultad: String,
    val objetivos: List<Objetivo>,
    val recompensas: List<String>,
) {
    val grupo: String get() = when {
        estado.contains("conclu") || estado.contains("finaliz") || estado == "entregue" -> "Terminadas"
        estado.contains("aceit") || estado.contains("andamento") || estado == "ativa" -> "En curso"
        estado.contains("pronta") || estado.contains("completa") || estado.contains("resgat") -> "Listas para entregar"
        estado.contains("bloque") -> "Bloqueadas"
        else -> "Disponibles"
    }
}

object LectorDeMisiones {
    /** Null si el texto no trae la lista completa (avisos parciales de progreso, rastreador…). */
    fun leer(texto: String): List<Mision>? {
        val j = try { JSONObject(texto) } catch (e: Exception) { return null }
        val lista = j.optJSONArray("missoes") ?: j.optJSONArray("missions") ?: return null
        return (0 until lista.length()).mapNotNull { lista.optJSONObject(it) }.map { leerMision(it) }
    }

    private fun texto(o: JSONObject, vararg claves: String): String? {
        for (k in claves) {
            val v = o.opt(k)
            if (v is String && v.isNotBlank()) return v
            if (v is JSONObject) v.optString("nome").ifBlank { v.optString("texto") }.ifBlank { null }?.let { return it }
        }
        return null
    }

    private fun numero(o: JSONObject, vararg claves: String): Long? {
        for (k in claves) {
            val v = o.opt(k)
            if (v is Number) return v.toLong()
            if (v is String) v.toLongOrNull()?.let { return it }
        }
        return null
    }

    private fun leerMision(o: JSONObject): Mision {
        val objetivos = (o.optJSONArray("objetivos") ?: o.optJSONArray("objectives") ?: JSONArray()).let { a ->
            (0 until a.length()).map { i ->
                when (val x = a.get(i)) {
                    is JSONObject -> Objetivo(
                        texto = listOfNotNull(
                            texto(x, "nome", "texto", "descricao", "monstro", "alvoNome", "item", "itemNome", "rotulo"),
                            texto(x, "mapaRotulo", "rotuloDoMapa", "mapa")?.let { "en $it" },
                        ).joinToString(" ").ifBlank { x.optString("tipo", "Objetivo") },
                        actual = numero(x, "atual", "progresso", "abates", "feito", "quantidadeAtual", "tem"),
                        total = numero(x, "total", "meta", "quantidade", "necessario", "alvo", "precisa"),
                    )
                    else -> Objetivo(x.toString(), null, null)
                }
            }
        }
        val recompensas = (o.optJSONArray("recompensas") ?: JSONArray()).let { a ->
            (0 until a.length()).map { i ->
                when (val x = a.get(i)) {
                    is JSONObject -> listOfNotNull(numero(x, "quantidade", "valor", "qtd")?.let { "$it×" }, texto(x, "nome", "item", "tipo", "rotulo")).joinToString(" ").ifBlank { x.toString() }
                    else -> x.toString()
                }
            }
        }
        val expRec = listOfNotNull(numero(o, "expBase")?.let { "$it EXP base" }, numero(o, "expClasse")?.let { "$it EXP de clase" }, numero(o, "zeny")?.let { "$it z" })
        return Mision(
            id = o.opt("id")?.toString() ?: "",
            nombre = texto(o, "nome", "titulo", "title") ?: (o.opt("id")?.toString() ?: "Misión"),
            estado = (texto(o, "estado", "status") ?: "").lowercase(),
            origen = texto(o, "origem", "tipo") ?: "",
            dificultad = texto(o, "dificuldade") ?: "",
            objetivos = objetivos,
            recompensas = recompensas + expRec,
        )
    }
}
