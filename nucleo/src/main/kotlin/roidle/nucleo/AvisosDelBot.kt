package roidle.nucleo

import org.json.JSONObject

/**
 * Lo que el propio bot del juego avisa de sus habilidades, en español: qué objeto le falta (`status.faltas`) y por qué
 * una habilidad puesta en sus listas no va a salir (los mismos avisos que pinta el menú del bot en el navegador).
 */
object AvisosDelBot {
    /** Como `linhasDasFaltas` del cliente. */
    fun faltas(l: List<FaltaDelBot>, skill: (Int) -> String?, item: (Int) -> String?): List<String> = l.map { f ->
        val s = skill(f.skillId)?.ifBlank { null } ?: "#${f.skillId}"
        val objeto = f.itemId.takeIf { it > 0 }?.let(item)?.ifBlank { null } ?: "el objeto"
        val cuanto = if (f.cantidad > 1) "${f.cantidad} $objeto" else objeto
        if (f.nivelUsado != null && f.nivelQuerido != null) "sin $cuanto usa $s al nivel ${f.nivelUsado} (que no lo gasta); con $objeto vuelve al nivel ${f.nivelQuerido}"
        else "$s: falta $cuanto"
    }

    private val ESTADOS = mapOf("Hiding" to "TF_HIDING", "Cartboost" to "WS_CARTBOOST", "Explosionspirits" to "MO_EXPLOSIONSPIRITS")
    private val POSTURAS_DE_APOYO = setOf("ranged-buff-ataque", "ranged-buff")

    /** Por qué [sk], puesta en la config, no va a salir (null = nada lo impide, según lo que dice el servidor). */
    fun noSale(sk: SkillDelBot, config: JSONObject, skills: List<SkillDelBot>, arma: String, otrosEnGrupo: Int): String? {
        if (!sk.saleConArmaConocida(arma)) return "pide ${sk.armas.joinToString(" o ")} y lleva $arma"
        val porId = skills.associateBy { it.id }
        fun claves(a: org.json.JSONArray?) = (0 until (a?.length() ?: 0)).mapNotNull { a!!.optJSONObject(it)?.optInt("skillId") }.mapNotNull { porId[it]?.clave }.toSet()
        if (sk.comboPide.isNotEmpty()) {
            if (config.optString("modoDeAtaque") == "apenas-skills") return "nace del golpe básico: en «Solo habilidades» el bot no la usa"
            val enLista = claves(config.optJSONObject("skills")?.optJSONArray("geral"))
            if ("MO_TRIPLEATTACK" !in sk.comboPide && sk.comboPide.none { it in enLista })
                return "solo sale después de ${sk.comboPide.joinToString(" o ") { c -> skills.firstOrNull { it.clave == c }?.nombre ?: c }}: tiene que estar en la lista"
        }
        ESTADOS[sk.pideEstado]?.let { clave ->
            if (clave !in claves(config.optJSONObject("suporte")?.optJSONArray("lista")))
                return "pide ${skills.firstOrNull { it.clave == clave }?.nombre ?: sk.pideEstado} en el apoyo"
        }
        if (sk.cancion) {
            val postura = config.optJSONObject("postura")?.optString("tipo").orEmpty()
            if (postura !in POSTURAS_DE_APOYO) return "solo suena en las posturas «apoyo y ataque» y «solo apoyo»"
            if (otrosEnGrupo == 0) return "solo suena con alguien del grupo cerca (quien toca recibe solo el 10 % del efecto; entero con el Espíritu de los Artistas)"
        }
        if (sk.opcional.isNotBlank()) return "tiene costo: solo sale si enciendes su opción en el bot del juego"
        return null
    }

    /** Los avisos de todas las habilidades puestas en [config] (ataque y apoyo): «Nombre: motivo». */
    fun deLaConfig(config: JSONObject, skills: List<SkillDelBot>, arma: String, otrosEnGrupo: Int): List<String> {
        val porId = skills.associateBy { it.id }
        val apoyo = config.optJSONObject("suporte")?.optJSONArray("lista")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.takeIf { o -> o.optBoolean("ativa", true) }?.optInt("skillId") } } ?: emptyList()
        return (LecturaCombate.ataques(config).toList() + apoyo).distinct().mapNotNull { id ->
            val sk = porId[id] ?: return@mapNotNull null
            noSale(sk, config, skills, arma, otrosEnGrupo)?.let { "${sk.nombre.ifBlank { "#$id" }}: $it" }
        }
    }
}
