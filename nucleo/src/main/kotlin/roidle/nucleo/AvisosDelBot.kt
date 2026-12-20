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

    /**
     * Por qué [sk], puesta en la config, no va a salir (null = nada lo impide, según lo que dice el servidor). En el orden del menú del
     * juego (`avisoQueNaoSai`): el arma, la opción de costo, el combo y el estado que pide; después lo que la app sabe de más.
     */
    fun noSale(sk: SkillDelBot, config: JSONObject, skills: List<SkillDelBot>, arma: String, otrosEnGrupo: Int): String? {
        // v1.303: lo que el servidor calcula con el arma que lleva de verdad (nota 1.1.10: «Não sai com a arma vestida»).
        if (sk.armaNoSirve) return "no sale con el arma equipada"
        if (!sk.saleConArmaConocida(arma)) return "pide ${sk.armas.joinToString(" o ")} y lleva $arma"
        // v1.303: las «Habilidades con costo» solo salen con su opción encendida en la pestaña Apoyo del bot.
        if (HabilidadesDeCosto.apagada(sk.id, sk, HabilidadesDeCosto.encendidas(config))) return HabilidadesDeCosto.AVISO
        val porId = skills.associateBy { it.id }
        fun claves(a: org.json.JSONArray?) = (0 until (a?.length() ?: 0)).mapNotNull { a!!.optJSONObject(it)?.optInt("skillId") }.mapNotNull { porId[it]?.clave }.toSet()
        if (sk.comboPide.isNotEmpty()) {
            if (config.optString("modoDeAtaque") == "apenas-skills") return "nace del golpe básico: en «Solo habilidades» el bot no la usa"
            // Cada lista donde está tiene que tener también el eslabón anterior (v1.303: antes solo se miraba la general, y la app pone
            // los combos también en las listas de cada monstruo).
            val skillsCfg = config.optJSONObject("skills")
            val geral = claves(skillsCfg?.optJSONArray("geral"))
            val listas = listOf(geral) + (skillsCfg?.optJSONObject("porMonstro")?.let { por ->
                por.keys().asSequence().mapNotNull { k -> por.optJSONObject(k) }.map { o ->
                    claves(o.optJSONArray("lista")) + (if (o.optBoolean("herdar", true)) geral else emptySet())
                }.toList()
            } ?: emptyList())
            val conElla = listas.filter { sk.clave in it }.ifEmpty { listOf(geral) }
            if ("MO_TRIPLEATTACK" !in sk.comboPide && conElla.any { l -> sk.comboPide.none { it in l } })
                return "solo sale después de ${sk.comboPide.joinToString(" o ") { c -> skills.firstOrNull { it.clave == c }?.nombre?.let(Recogidas::comoEnElJuego) ?: c }}: tiene que estar en la lista"
        }
        ESTADOS[sk.pideEstado]?.let { clave ->
            if (clave !in claves(config.optJSONObject("suporte")?.optJSONArray("lista")))
                return "pide ${skills.firstOrNull { it.clave == clave }?.nombre?.let(Recogidas::comoEnElJuego) ?: sk.pideEstado} en el apoyo"
        }
        if (sk.cancion) {
            val postura = config.optJSONObject("postura")?.optString("tipo").orEmpty()
            if (postura !in POSTURAS_DE_APOYO) return "solo suena en las posturas «apoyo y ataque» y «solo apoyo»"
            if (otrosEnGrupo == 0) return "solo suena con alguien del grupo cerca (quien toca recibe solo el 10 % del efecto; entero con el Espíritu de los Artistas)"
        }
        if (sk.opcional.isNotBlank()) return "tiene costo: solo sale si enciendes su opción en el bot del juego"
        return null
    }

    /**
     * La que rinde menos que otra que aprendió (`avisoDeQuemRendeMenos` del menú del juego): Acción Triple → Secuencia Frenética, con lo
     * que dice el menú en su traducción al español.
     */
    private val RINDE_MENOS = mapOf("GS_TRIPLEACTION" to ("GS_RAPIDSHOWER" to
        "hace menos daño que la Secuencia Frenética y le quita el turno: usa solo la Secuencia Frenética"))

    /** Si [sk] rinde menos que otra que aprendió y le quita el turno (v1.303; nota 1.1.10 del juego, «O Ataque Triplo sai do kit»). */
    fun rindeMenos(sk: SkillDelBot, skills: List<SkillDelBot>): String? {
        val (mejor, aviso) = RINDE_MENOS[sk.clave] ?: return null
        return aviso.takeIf { skills.any { it.clave == mejor && it.nivel > 0 } }
    }

    /** Los avisos de todas las habilidades puestas en [config] (ataque y apoyo): «Nombre: motivo», con el nombre del juego en español. */
    fun deLaConfig(config: JSONObject, skills: List<SkillDelBot>, arma: String, otrosEnGrupo: Int): List<String> {
        val porId = skills.associateBy { it.id }
        val apoyo = config.optJSONObject("suporte")?.optJSONArray("lista")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.takeIf { o -> o.optBoolean("ativa", true) }?.optInt("skillId") } } ?: emptyList()
        val ataques = LecturaCombate.ataques(config)
        return (ataques.toList() + apoyo).distinct().mapNotNull { id ->
            val sk = porId[id] ?: return@mapNotNull null
            (noSale(sk, config, skills, arma, otrosEnGrupo) ?: rindeMenos(sk, skills)?.takeIf { id in ataques })?.let { "${Recogidas.comoEnElJuego(sk.nombre).ifBlank { "#$id" }}: $it" }
        }
    }
}
