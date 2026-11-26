package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Lo que el servidor cuenta del bot (paquete ZC_RAGIDLE_BOT). Llegan dos tipos:
 *  · `resposta`: la respuesta a un pedido (pedir, ligar, desligar, aplicar), con la config completa;
 *  · `status`: avisos cortos de lo que está haciendo (cada pocos segundos mientras caza).
 * Los campos son los del menú del bot del juego (visto el 21-nov-2026).
 */
data class SkillDelBot(
    val id: Int, val clave: String, val nombre: String, val nivel: Int, val sirveParaAtacar: Boolean,
    /** Si es de apoyo, qué tipo según el juego: «buff», «cura», «limpeza», «ressurreicao» (vacío = no es de apoyo). */
    val suporte: String = "",
    /** Si el apoyo llega al grupo (el juego deja elegir «grupo»: `alcancaGrupo` o `soGrupo`). */
    val alGrupo: Boolean = false,
    /** Solo se puede usar en otro del grupo (`soGrupo`: el juego no deja ponerla en «eu»). */
    val soloGrupo: Boolean = false,
)
data class PocionDelBot(val id: Int, val nombre: String, val hp: Boolean, val sp: Boolean, val cantidad: Int)
data class MonstruoDelBot(val especie: Int, val nombre: String, val enElMapa: Boolean)

data class EstadoBot(
    val tipo: String,
    val requestId: Int?,
    val ok: Boolean,
    val error: String?,
    val problemas: List<String>,
    val ligado: Boolean?,
    val situacion: String?,
    val estado: String?,
    val objetivo: String?,
    val mapa: String?,
    val mapaNombre: String?,
    val esCiudad: Boolean?,
    val revision: Int?,
    val config: JSONObject?,
    val skills: List<SkillDelBot>?,
    val pociones: List<PocionDelBot>?,
    val monstruos: List<MonstruoDelBot>?,
    val abatesSesion: Int?,
) {
    /** Una línea para la pantalla: «Atacando Lunático», «Buscando objetivo»… */
    fun frase(): String {
        if (ligado == false) return "Bot apagado"
        val e = when (estado) {
            null -> situacion ?: "Bot encendido"
            "atacando" -> "Atacando"
            "procurando-alvo", "procurando" -> "Buscando objetivo"
            "sem-alvo-valido" -> "Sin objetivo válido"
            "coletando" -> "Recogiendo"
            "indo-ate-alvo", "andando" -> "Yendo al objetivo"
            "controle-manual" -> "Control manual"
            "descansando" -> "Descansando"
            "morto" -> "Murió"
            else -> estado.replace('-', ' ').replaceFirstChar { it.uppercase() }
        }
        return if (objetivo != null) "$e $objetivo" else e
    }

    companion object {
        fun leer(texto: String): EstadoBot? {
            val j = try { JSONObject(texto) } catch (e: Exception) { return null }
            val status = j.optJSONObject("status")
            val ctx = j.optJSONObject("contexto")
            return EstadoBot(
                tipo = j.optString("tipo"),
                requestId = if (j.isNull("requestId")) null else j.optInt("requestId"),
                ok = j.optBoolean("ok", true),
                error = j.optString("erro").takeIf { !j.isNull("erro") && it.isNotBlank() },
                problemas = j.optJSONArray("problemas")?.let { a -> (0 until a.length()).map { problema(a.get(it)) } } ?: emptyList(),
                ligado = if (j.has("ligado")) j.optBoolean("ligado") else null,
                situacion = j.optString("situacao").ifBlank { null },
                estado = status?.optString("codigo")?.ifBlank { null },
                objetivo = status?.optJSONObject("alvo")?.optString("nome")?.ifBlank { null },
                mapa = j.optString("mapa").ifBlank { null },
                mapaNombre = ctx?.optString("rotuloDoMapa")?.ifBlank { null },
                esCiudad = if (ctx?.has("ehCidade") == true) ctx.optBoolean("ehCidade") else null,
                revision = if (j.has("revisao")) j.optInt("revisao") else null,
                config = j.optJSONObject("config"),
                skills = j.optJSONArray("skills")?.let { a ->
                    (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
                        SkillDelBot(it.optInt("skillId"), it.optString("chave"), it.optString("nome"), it.optInt("aprendido"), it.optBoolean("aceita"),
                            it.optString("suporte").takeIf { s -> s != "null" } ?: "", it.optBoolean("alcancaGrupo") || it.optBoolean("soGrupo"), it.optBoolean("soGrupo"))
                    }
                },
                pociones = j.optJSONArray("pocoes")?.let { a ->
                    (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
                        PocionDelBot(it.optInt("itemId"), it.optString("nome"), it.optBoolean("hp"), it.optBoolean("sp"), it.optInt("quantidade"))
                    }
                },
                monstruos = j.optJSONArray("monstros")?.let { a ->
                    (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
                        MonstruoDelBot(it.optInt("especie"), it.optString("nome"), it.optBoolean("noMapa", true))
                    }
                },
                abatesSesion = j.optJSONObject("diagnostico")?.optJSONObject("sessao")?.let { if (it.has("abates")) it.optInt("abates") else null },
            )
        }

        private fun problema(v: Any?): String = when (v) {
            is JSONObject -> listOf("campo", "mensagem", "motivo", "codigo").mapNotNull { k -> v.optString(k).ifBlank { null } }.joinToString(" · ").ifBlank { v.toString() }
            else -> v.toString()
        }
    }
}

/**
 * Cambios a la config del bot, sobre la que mandó el servidor. Cada función devuelve una copia: la
 * original queda para «volver a la config anterior».
 */
object EditarConfig {
    fun copiar(c: JSONObject): JSONObject = JSONObject(c.toString())

    /** `apenas-basico`, `skills-e-basico` o `apenas-skills` (los tres modos del menú del juego). */
    fun modoDeAtaque(c: JSONObject, modo: String): JSONObject = copiar(c).put("modoDeAtaque", modo)

    fun pociones(c: JSONObject, cual: String, items: List<Int>, abajoDe: Int): JSONObject {
        val n = copiar(c)
        val sob = n.optJSONObject("sobrevivencia") ?: JSONObject()
        val lista = sob.optJSONObject(cual) ?: JSONObject().put("auto", true)
        lista.put("itens", JSONArray(items.take(6))).put("abaixoDe", abajoDe.coerceIn(0, 100))
        sob.put(cual, lista)
        return n.put("sobrevivencia", sob)
    }

    fun recoger(c: JSONObject, ligada: Boolean, radio: Int): JSONObject {
        val n = copiar(c)
        val col = n.optJSONObject("coleta") ?: JSONObject().put("ignorar", JSONArray())
        col.put("ligada", ligada).put("raio", radio.coerceIn(1, 20))
        return n.put("coleta", col)
    }

    /** Hasta 5 skills de ataque, en orden, «al nivel aprendido» (como las agrega el menú del juego). */
    fun skills(c: JSONObject, ids: List<Int>): JSONObject {
        val n = copiar(c)
        val sk = n.optJSONObject("skills") ?: JSONObject().put("porSkill", JSONObject()).put("porMonstro", JSONObject())
        sk.put("geral", JSONArray(ids.distinct().take(5).map { JSONObject().put("skillId", it).put("nivel", "aprendido") }))
        return n.put("skills", sk)
    }

    fun evitar(c: JSONObject, especies: List<Int>): JSONObject = copiar(c).put("especiesVetadas", JSONArray(especies.distinct()))

    fun cazar(c: JSONObject, si: Boolean): JSONObject = copiar(c).put("cacar", si)

    // Lecturas para la pantalla
    fun modo(c: JSONObject): String = c.optString("modoDeAtaque", "skills-e-basico")
    fun pocionesDe(c: JSONObject, cual: String): Pair<List<Int>, Int> {
        val l = c.optJSONObject("sobrevivencia")?.optJSONObject(cual)
        val items = l?.optJSONArray("itens")?.let { a -> (0 until a.length()).map { a.optInt(it) } } ?: emptyList()
        return items to (l?.optInt("abaixoDe", 50) ?: 50)
    }
    fun recogerDe(c: JSONObject): Pair<Boolean, Int> = c.optJSONObject("coleta").let { (it?.optBoolean("ligada", true) ?: true) to (it?.optInt("raio", 20) ?: 20) }
    fun skillsDe(c: JSONObject): List<Int> = c.optJSONObject("skills")?.optJSONArray("geral")?.let { a ->
        (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optInt("skillId") }
    } ?: emptyList()
    fun evitadosDe(c: JSONObject): List<Int> = c.optJSONArray("especiesVetadas")?.let { a -> (0 until a.length()).map { a.optInt(it) } } ?: emptyList()
}

/** Aprendizaje por sesión: solo elimina la entrada exacta que rechazó el servidor. */
class RechazosConfig {
    private val apoyos = linkedSetOf<Int>()
    /** Apoyos cuyo destino «grupo» rechazó el servidor: van al propio personaje («eu»). */
    private val soloEu = linkedSetOf<Int>()
    private var ultima: String? = null
    fun limpiar(c: JSONObject): JSONObject {
        val n = EditarConfig.copiar(c)
        val sup = n.optJSONObject("suporte") ?: return n
        val a = sup.optJSONArray("lista") ?: return n
        sup.put("lista", JSONArray().apply { for (i in 0 until a.length()) {
            val o = a.opt(i)
            if (o is JSONObject && o.optInt("skillId") in apoyos) continue
            if (o is JSONObject && o.optInt("skillId") in soloEu && o.optString("destino") == "grupo") { o.put("destino", "eu"); o.remove("destinatarios") }
            put(o)
        } })
        return n
    }
    fun aprender(c: JSONObject, problemas: List<String>): List<Int> {
        val a = c.optJSONObject("suporte")?.optJSONArray("lista") ?: return emptyList()
        val nuevos = ArrayList<Int>()
        for (problema in problemas) {
            val i = Regex("""(?:^|\s)suporte\.lista\[(\d+)]""").find(problema)?.groupValues?.get(1)?.toIntOrNull() ?: continue
            val o = a.optJSONObject(i) ?: continue
            val id = o.optInt("skillId")
            // Un destino rechazado no es rechazar la habilidad: si iba al grupo, se manda al propio personaje.
            if (problema.contains("destin", true) && o.optString("destino") == "grupo") { if (id > 0 && soloEu.add(id)) nuevos += id; continue }
            // No interpretar un error de nivel como rechazo de la habilidad completa.
            if (!problema.contains("habilidade", true) || !problema.contains("suporte", true) || !problema.contains("não pode", true)) continue
            if (id > 0 && apoyos.add(id)) nuevos += id
        }
        return nuevos
    }
    fun rechazada(c: JSONObject) { ultima = c.toString() }
    fun bloqueada(c: JSONObject) = ultima == c.toString()
    fun aceptada() { ultima = null }
}
