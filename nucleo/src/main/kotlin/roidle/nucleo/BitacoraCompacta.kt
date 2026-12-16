package roidle.nucleo

import org.json.JSONObject

/** Solo presentación: nunca descarta eventos del registro original ni modifica el bot. */
object BitacoraCompacta {
    private val alerta = Regex("detenid|falló|falla|error|rechaz|murió|muerte|no aceptó|no dejó|desconect|perdió|sin respuesta|timeout|excepci", RegexOption.IGNORE_CASE)
    private val ruido = Regex("^Del mapa llegaron|^Abriendo wss:|^Conectado al servidor de mapa|^Entré al mapa .* Aviso|^Cambio de mapa: .* Aviso|^Guardo la config del bot\\.|^Config del bot guardada \\(revisión|^Grupo \\(juego\\): Suas preferências foram gravadas|^Tienda: el servidor mandó|^Tienda: no compro nada\\. La tienda vende:", RegexOption.IGNORE_CASE)
    private fun mensaje(linea: String) = linea.substringAfter("  ", linea)
    private fun sinPersonaje(t: String) = if (t.startsWith("[") && "] " in t) t.substringAfter("] ") else t
    fun importante(linea: String): Boolean = alerta.containsMatchIn(mensaje(linea)) && !sinPersonaje(mensaje(linea)).startsWith("Tienda: el servidor mandó")
    fun seleccionar(lineas: List<String>, max: Int = 50): List<String> {
        if (max <= 0) return emptyList()
        val utiles = lineas.filter { importante(it) || !ruido.containsMatchIn(sinPersonaje(mensaje(it))) }
        // Se conservan todas las alertas disponibles y la última copia de cada mensaje rutinario idéntico.
        val vistos = HashSet<String>()
        val unicas = utiles.asReversed().filter { importante(it) || vistos.add(mensaje(it)) }.asReversed()
        val indices = unicas.indices.filter { importante(unicas[it]) }.takeLast(minOf(15,max)).toMutableSet()
        for (i in unicas.indices.reversed()) {
            if (indices.size >= max) break
            indices.add(i)
        }
        return indices.sorted().map { unicas[it] }
    }
    fun atributos(a: Atributos?): String = a?.let { Atributos.NOMBRES_DEL_JUEGO.zip(it.lista()).joinToString(" · ") { (n,v) -> "$n $v" } } ?: "atributos no informados"
    fun configuracion(cfg: JSONObject?, skills: List<SkillDelBot>): String {
        if (cfg == null) return "Configuración no recibida"
        val nombres = skills.associate { it.id to it.nombre }
        fun nombre(id: Int) = nombres[id]?.takeIf { it.isNotBlank() } ?: "#$id"
        val ataques = linkedSetOf<Int>()
        fun leer(a: org.json.JSONArray?) { for (i in 0 until (a?.length() ?: 0)) a?.optJSONObject(i)?.optInt("skillId")?.takeIf { it > 0 }?.let { ataques.add(it) } }
        val sk = cfg.optJSONObject("skills")
        leer(sk?.optJSONArray("geral"))
        sk?.optJSONObject("porMonstro")?.let { m -> m.keys().forEach { leer(m.optJSONObject(it)?.optJSONArray("lista")) } }
        val apoyos = cfg.optJSONObject("suporte")?.optJSONArray("lista")
        val a = (0 until (apoyos?.length() ?: 0)).mapNotNull { i -> apoyos?.optJSONObject(i)?.let { x ->
            val id=x.optInt("skillId")
            if (id <= 0) null else nombre(id) + " [" + x.optString("destino","?") + (if (x.optString("gatilho") == "hp") " HP<" + x.optInt("limiar") + "%" else "") + "]"
        } }
        return "Modo: " + cfg.optString("modoDeAtaque","?") + " · postura: " + (cfg.optJSONObject("postura")?.optString("tipo") ?: "?") +
            "\nAtaques configurados: " + ataques.joinToString(", ") { nombre(it) }.ifBlank { "ninguno" } +
            "\nApoyos configurados: " + a.joinToString(", ").ifBlank { "ninguno" }
    }
}
