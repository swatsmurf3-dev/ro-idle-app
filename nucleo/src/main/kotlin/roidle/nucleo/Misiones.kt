package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Las misiones que manda el servidor (ZC_RAGIDLE_MISSOES), con el formato visto el 21-nov-2026:
 * `{v:1, missoes:[{id, tipo, titulo, descricao, dificuldade, estado, executavel, repetivel, cooldownS,
 * aceita, pronta, npc, objetivos:[{id, descricao, progresso, alvo, mapa, mapaRotulo, itemId,
 * nomeDoItem, caiDe}], recompensas:[{tipo, quantidade, itemId, rotulo}], classes}], execucao:{maximo, aceitas}}`.
 * Las acciones van en CZ_RAGIDLE_MISSAO_ACAO `{acao, id}`: iniciar, finalizar, abandonar (como la
 * ventana de misiones del juego).
 */
data class Objetivo(
    val id: String,
    val texto: String,
    val actual: Long?,
    val total: Long?,
    val mapa: String?,
    val mapaNombre: String?,
    val itemId: Int?,
) {
    val completo: Boolean get() = actual != null && total != null && total > 0 && actual >= total
    fun progreso(): String = if (actual != null && total != null) "$actual/$total" else ""
    /** «matar-1002» → 1002: el monstruo que hay que derrotar. */
    val monstruo: Int? get() = Regex("""^matar-(\d+)$""").find(id)?.groupValues?.get(1)?.toIntOrNull()
}

data class Mision(
    val id: String,
    val nombre: String,
    val descripcion: String,
    val tipo: String,
    val estado: String,
    val aceptada: Boolean,
    val lista: Boolean,
    val ejecutable: Boolean,
    val repetible: Boolean,
    val esperaSeg: Int,
    val dificultad: String,
    val npc: String?,
    val objetivos: List<Objetivo>,
    val recompensas: List<String>,
) {
    val grupo: String get() = when {
        aceptada && lista -> "Listas para entregar"
        aceptada -> "En curso"
        estado == "concluida" && !repetible -> "Terminadas"
        estado == "bloqueada" -> "Bloqueadas"
        else -> "Disponibles"
    }

    /** Como `podeIniciarMissao` del juego (sin contar el límite de aceptadas, que se mira aparte). */
    val sePuedeAceptar: Boolean get() = ejecutable && !aceptada && esperaSeg <= 0 &&
        (estado == "disponivel" || estado == "em-andamento" || (estado == "concluida" && repetible))

    /** El primer objetivo sin cumplir que dice en qué mapa se hace (`destinoDeCaca` del juego). */
    val destino: Objetivo? get() = if (lista) null else objetivos.firstOrNull { !it.completo && !it.mapa.isNullOrBlank() }
}

data class ListaDeMisiones(val misiones: List<Mision>, val maximoAceptadas: Int?, val aceptadas: Int) {
    val sinVaga: Boolean get() = maximoAceptadas != null && aceptadas >= maximoAceptadas
}

object LectorDeMisiones {
    /** Null si el texto no trae la lista completa (avisos parciales de progreso, rastreador…). */
    fun leer(texto: String): ListaDeMisiones? {
        val j = try { JSONObject(texto) } catch (e: Exception) { return null }
        val lista = j.optJSONArray("missoes") ?: return null
        val misiones = (0 until lista.length()).mapNotNull { lista.optJSONObject(it) }.map { leerMision(it) }
        val ex = j.optJSONObject("execucao")
        val maximo = ex?.optInt("maximo", 0)?.takeIf { it > 0 }
        val aceptadas = ex?.optJSONArray("aceitas")?.length() ?: misiones.count { it.aceptada }
        return ListaDeMisiones(misiones, maximo, aceptadas)
    }

    private fun s(o: JSONObject, k: String): String? = o.optString(k).takeIf { !o.isNull(k) && it.isNotBlank() }

    private fun n(o: JSONObject, k: String): Long? = when (val v = o.opt(k)) {
        is Number -> v.toLong()
        is String -> v.toLongOrNull()
        else -> null
    }

    private fun leerMision(o: JSONObject): Mision {
        val objetivos = (o.optJSONArray("objetivos") ?: JSONArray()).let { a ->
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { x ->
                Objetivo(
                    id = x.optString("id"),
                    texto = s(x, "descricao") ?: s(x, "nomeDoItem") ?: x.optString("id", "Objetivo"),
                    actual = n(x, "progresso"),
                    total = n(x, "alvo"),
                    mapa = s(x, "mapa"),
                    mapaNombre = s(x, "mapaRotulo"),
                    itemId = n(x, "itemId")?.toInt() ?: Regex("""^coletar-(\d+)$""").find(x.optString("id"))?.groupValues?.get(1)?.toIntOrNull(),
                )
            }
        }
        val recompensas = (o.optJSONArray("recompensas") ?: JSONArray()).let { a ->
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { r ->
                s(r, "rotulo") ?: listOfNotNull(n(r, "quantidade")?.toString(), s(r, "tipo")).joinToString(" ")
            }
        }
        return Mision(
            id = o.optString("id"),
            nombre = s(o, "titulo") ?: s(o, "nome") ?: o.optString("id"),
            descripcion = s(o, "descricao") ?: "",
            tipo = s(o, "tipo") ?: "",
            estado = (s(o, "estado") ?: "").lowercase(),
            aceptada = o.optBoolean("aceita"),
            lista = o.optBoolean("pronta"),
            ejecutable = o.optBoolean("executavel", true),
            repetible = o.optBoolean("repetivel"),
            esperaSeg = o.optInt("cooldownS", 0),
            dificultad = s(o, "dificuldade") ?: "",
            npc = s(o, "npc"),
            objetivos = objetivos,
            recompensas = recompensas,
        )
    }

    /**
     * Para «ir a cazar» un objetivo en su mapa: qué monstruos atacar (los del objetivo; si es juntar
     * un objeto, los que lo sueltan según el catálogo) y cuáles ignorar.
     */
    fun aQuienAtacar(objetivo: Objetivo, catalogo: Catalogo?): Pair<List<MonstruoDelMapa>, List<MonstruoDelMapa>> {
        val mapa = catalogo?.mapa(objetivo.mapa ?: return emptyList<MonstruoDelMapa>() to emptyList()) ?: return emptyList<MonstruoDelMapa>() to emptyList()
        val mob = objetivo.monstruo
        val item = objetivo.itemId
        return when {
            mob != null -> mapa.monstruos.partition { it.id == mob }
            item != null -> mapa.monstruos.partition { item in it.drops }
            else -> mapa.monstruos to emptyList()
        }
    }
}
