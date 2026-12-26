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
    /** El monstruo cuando viene aparte del id (objetivos del Eden: `mob`). */
    val mob: Int? = null,
) {
    val completo: Boolean get() = actual != null && total != null && total > 0 && actual >= total
    fun progreso(): String = if (actual != null && total != null) "$actual/$total" else ""
    /** «matar-1002» → 1002: el monstruo que hay que derrotar. */
    val monstruo: Int? get() = mob ?: Regex("""^matar-(\d+)$""").find(id)?.groupValues?.get(1)?.toIntOrNull()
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
    /** Al recibir, una de estas armas (id de objeto, nombre) a elegir (misiones del Eden y de arma). */
    val armas: List<Pair<Int, String>> = emptyList(),
    /** Un curso del Eden que el servidor sugiere para su nivel (`sugerido`). */
    val sugerido: Boolean = false,
    /**
     * Por qué el servidor no deja aceptarla ahora, en palabras (`recusa` de la tarjeta, del contrato del tablero, del curso del Eden o de
     * la prueba: sin vaga, nivel, recarga, uno a la vez…); null si no dice nada (v1.214). Antes eso salía como «se hace hablando con un
     * NPC» y avisaba en el teléfono que faltaba algo dentro del juego.
     */
    val rechazo: String? = null,
    /**
     * Un contrato del tablero que abandonaste (`abandonado`, o con el progreso guardado: `guardado`), v1.275: el juego solo lo vuelve a
     * dar con «Retomar» («Upar com o Quadro» no lo toma) y el piloto tampoco lo toma solo ([PlanDeMisiones]).
     */
    val abandonada: Boolean = false,
    /**
     * Un contrato del Tablón que ya entregaste (`entregue`: «Entregado», con el botón «Aceptar de nuevo»), v1.275: «Subir con el Tablón»
     * no lo vuelve a tomar hasta la renovación de las 04:00 (hora de Brasilia) y el piloto tampoco lo toma solo ([PlanDeMisiones]); con
     * «Hacer», sí.
     */
    val entregada: Boolean = false,
    /**
     * El motivo del rechazo tal como lo manda el servidor (v1.276, `recusa.motivo`: «vagas», «uma-por-vez», «nivel», «recarga»…); null sin
     * rechazo o si no lo dice. Con él se sabe que un contrato solo espera una vaga ([esperaVaga]).
     */
    val motivo: String? = null,
) {
    /** Solo falta una vaga para aceptarla (v1.276): el servidor dice que no hay o la lista lo sabe por las vagas. */
    fun esperaVaga(l: ListaDeMisiones): Boolean = !aceptada && !lista && estado == "disponivel" &&
        (motivo in MOTIVOS_DE_VAGA || (sePuedeAceptar && l.sinVagaPara(this)))

    companion object {
        /** Los motivos del servidor que solo dicen que falta una vaga (v1.276). */
        val MOTIVOS_DE_VAGA = setOf("vagas", "vaga", "limiteAceitas", "uma-por-vez")
    }

    /** De dónde viene: tablero, eden, jornada, arma, taekwon o «» (misiones normales). */
    val origen: String get() = tipo
    val grupo: String get() = when {
        aceptada && lista -> "Listas para entregar"
        aceptada -> "En curso"
        estado == "concluida" && !repetible -> "Terminadas"
        estado == "bloqueada" -> "Bloqueadas"
        else -> "Disponibles"
    }

    /** Como `podeIniciarMissao` del juego (sin contar el límite de aceptadas, que se mira aparte) y sin un rechazo del servidor. */
    val sePuedeAceptar: Boolean get() = ejecutable && !aceptada && esperaSeg <= 0 && rechazo == null &&
        (estado == "disponivel" || estado == "em-andamento" || (estado == "concluida" && repetible))

    /** El primer objetivo sin cumplir que dice en qué mapa se hace (`destinoDeCaca` del juego). */
    val destino: Objetivo? get() = if (lista) null else objetivos.firstOrNull { !it.completo && !it.mapa.isNullOrBlank() }
}

data class ListaDeMisiones(
    val misiones: List<Mision>, val maximoAceptadas: Int?, val aceptadas: Int,
    /**
     * Las vagas de cada tipo (v1.214, `execucao.vagas` y `limites` del canal nuevo, con las del tablero y las del Eden): «historia»,
     * «quadro» y «degrau» → (en uso, máximo). Vacío = no se sabe: se mira el total de aceptadas contra [maximoAceptadas], como antes.
     */
    val vagas: Map<String, Pair<Int, Int>> = emptyMap(),
) {
    val sinVaga: Boolean get() = maximoAceptadas != null && aceptadas >= maximoAceptadas

    /**
     * Si no hay vaga para aceptar [m] (v1.214). Cada tipo tiene las suyas (1 paso de la Historia, 3 contratos del tablero, 1 curso del
     * Eden) y la troca de clase, las habilidades, la Jornada, Taekwon, los eventos, las armas y las páginas del Álbum no ocupan ninguna.
     * Antes se contaba el total de aceptadas contra un máximo: tres contratos del tablero dejaban «sin vaga» a un curso del Eden o a una
     * prueba de clase, y el piloto se quedaba esperando una vaga que no hacía falta.
     */
    fun sinVagaPara(m: Mision): Boolean {
        val r = ranura(m) ?: return false
        if (vagas.isEmpty()) return sinVaga
        val (usadas, max) = vagas[r] ?: return false
        return max > 0 && usadas >= max
    }

    companion object {
        /** Las misiones del Prólogo: ocupan la vaga de la Historia (como `localDoCartao` del juego). */
        val PROLOGO = setOf("primeiros-passos", "geleia-para-a-academia", "tecido-de-emergencia", "chapeu-de-palha", "casco-para-o-braco", "presilha-da-kafra")
        /** Las que no ocupan vaga (y las del grupo, que acepta su dueño). */
        private val SIN_VAGA = setOf("marco", "jornada", "taekwon", "arma", "evento", "album", "eden-grupo", "prueba-grupo", MisionesDelGrupo.HISTORIA, MisionesDelGrupo.MISION)

        /**
         * La vaga que ocupa [m]: «historia», «quadro» o «degrau»; «» si no se sabe (una tarjeta del juego que no es del Prólogo: la troca
         * de clase y las habilidades no ocupan, y si el servidor dice otra cosa, lo dice en su `recusa`); null si no ocupa ninguna.
         */
        fun ranura(m: Mision): String? = when {
            m.tipo == "tablero" -> "quadro"
            m.tipo == "eden" -> "degrau"
            m.tipo in SIN_VAGA -> null
            m.id in PROLOGO -> "historia"
            m.id.startsWith("habilidade-") -> null
            else -> ""
        }
    }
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
        // Las vagas por tipo (`vagas` en uso, `limites` el máximo), como `contadorDeVaga` del juego.
        val vagas = HashMap<String, Pair<Int, Int>>()
        val usadas = ex?.optJSONObject("vagas"); val limites = ex?.optJSONObject("limites")
        if (usadas != null && limites != null) for (k in listOf("historia", "quadro", "degrau")) {
            val u = n(usadas, k) ?: continue; val l = n(limites, k) ?: continue
            if (u >= 0 && l > 0) vagas[k] = u.toInt() to l.toInt()
        }
        return ListaDeMisiones(misiones, maximo, aceptadas, vagas)
    }

    /**
     * El motivo del servidor para no dejar aceptar (`recusa`), en palabras (v1.214): un texto de la tarjeta («Em recarga: 120 s»,
     * «requer nivel 40», un motivo) o el objeto de un contrato del tablero ({motivo: nivel|ja-aceita|recarga|uma-por-vez|vagas, nivel,
     * minutos, max}, como `recusaEmTexto` del juego). Null si no hay.
     */
    fun rechazo(r: Any?): String? = when (r) {
        is JSONObject -> {
            val motivo = r.optString("motivo")
            when {
                motivo == "nivel" && r.optInt("nivel", 0) > 0 -> "abre en el nivel ${r.optInt("nivel")}"
                motivo == "recarga" && r.optInt("minutos", 0) > 0 -> "ya la entregaste: vuelve en ${tiempo(r.optInt("minutos"))}"
                motivo == "vagas" && r.optInt("max", 0) > 0 -> "ya tienes ${r.optInt("max")} contratos en curso: recibe o abandona uno"
                motivo.isNotBlank() -> Textos.rechazo(motivo)
                else -> s(r, "texto")
            }
        }
        is String -> r.trim().takeIf { it.isNotEmpty() && it != "null" }?.let { t ->
            recargaSeg(t)?.let { "vuelve en ${tiempo((it + 59) / 60)}" }
                ?: Regex("""^requer\s+n[ií]vel\s+(\d+)""", RegexOption.IGNORE_CASE).find(t)?.let { "abre en el nivel ${it.groupValues[1]}" }
                ?: Textos.rechazo(t)
        }
        else -> null
    }

    /** «Em recarga: 120 s» (el texto de recarga de una tarjeta, `recargaEscrita` del juego) → 120; null si no es eso. */
    fun recargaSeg(t: String?): Int? = t?.let { Regex("""^Em recarga:\s*(\d+)\s*s$""").find(it.trim())?.groupValues?.get(1)?.toIntOrNull() }

    private fun tiempo(min: Int): String = if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"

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
                    mob = n(x, "mob")?.toInt()?.takeIf { it > 0 },
                    itemId = n(x, "itemId")?.toInt() ?: Regex("""^coletar-(\d+)$""").find(x.optString("id"))?.groupValues?.get(1)?.toIntOrNull(),
                )
            }
        }
        val recompensas = (o.optJSONArray("recompensas") ?: JSONArray()).let { a ->
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { r ->
                s(r, "rotulo") ?: listOfNotNull(n(r, "quantidade")?.toString(), s(r, "tipo")).joinToString(" ")
            }
        }
        val estado = (s(o, "estado") ?: "").lowercase()
        // Las tarjetas del canal nuevo dicen qué se puede hacer (`acaoPrincipal`, el botón del juego): con «aceitar» o «iniciar» se acepta;
        // si no, su `recusa` dice por qué (sin vaga, recarga, nivel). Una disponible sin ninguna de las dos no se acepta desde la ventana
        // (se empieza hablando con un NPC). Sin el campo (el canal viejo), como antes.
        val accion = o.optJSONObject("acaoPrincipal")?.let { s(it, "acao") }
        val aceptable = accion == "aceitar" || accion == "iniciar"
        val rechazo = if (aceptable) null else rechazo(o.opt("recusa"))
        val sinAccion = o.has("acaoPrincipal") && estado == "disponivel" && !aceptable && rechazo == null
        return Mision(
            id = o.optString("id"),
            nombre = s(o, "titulo") ?: s(o, "nome") ?: o.optString("id"),
            descripcion = s(o, "descricao") ?: "",
            tipo = s(o, "tipo") ?: "",
            estado = estado,
            aceptada = o.optBoolean("aceita"),
            lista = o.optBoolean("pronta"),
            ejecutable = o.optBoolean("executavel", true) && !sinAccion,
            repetible = o.optBoolean("repetivel"),
            esperaSeg = o.optInt("cooldownS", 0).takeIf { it > 0 } ?: (if (aceptable) null else recargaSeg(o.opt("recusa") as? String)) ?: 0,
            dificultad = s(o, "dificuldade") ?: "",
            npc = s(o, "npc"),
            objetivos = objetivos,
            recompensas = recompensas,
            armas = (o.optJSONArray("armas") ?: JSONArray()).let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.filter { it.optInt("item") > 0 }.map { it.optInt("item") to it.optString("nome", "Arma ${it.optInt("item")}") } },
            sugerido = o.optBoolean("sugerido"),
            // Lo que ya está en curso o lista no se acepta: su `recusa` no importa.
            rechazo = rechazo.takeIf { !o.optBoolean("aceita") && !o.optBoolean("pronta") },
            abandonada = o.optBoolean("abandonada"),
            entregada = o.optBoolean("entregada"),
            motivo = if (aceptable || o.optBoolean("aceita") || o.optBoolean("pronta")) null else motivoDe(o.opt("recusa")),
        )
    }

    /** El motivo del rechazo como lo manda el servidor (v1.276): `recusa.motivo`, o la recusa misma si es una palabra («vagas»). */
    private fun motivoDe(r: Any?): String? = when (r) {
        is JSONObject -> r.optString("motivo").takeIf { !r.isNull("motivo") && it.isNotBlank() }
        is String -> r.trim().takeIf { Regex("""^[A-Za-z-]+$""").matches(it) }
        else -> null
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
            else -> {
                // «Cazar 20 Rocker», «Hornet Hunting»: el monstruo va en el texto. Palabra completa, sin acentos.
                val t = " " + sinAcentos(objetivo.texto).replace(Regex("[^a-z0-9]+"), " ") + " "
                val nombrados = mapa.monstruos.filter { m ->
                    val n = sinAcentos(m.nombre).replace(Regex("[^a-z0-9]+"), " ").trim()
                    n.length >= 3 && " $n " in t
                }
                if (nombrados.isNotEmpty()) mapa.monstruos.partition { it in nombrados } else mapa.monstruos to emptyList()
            }
        }
    }
}

/**
 * El «canal nuevo» de misiones (ZC_RAGIDLE_MISSOES_V2, 4111), como `aplicarMensagemDoFioNovo` del
 * cliente: `{v:1, tipo:"estado", rev, parte, partes, cartoes:[…], execucao}` en partes, luego
 * `{tipo:"delta", de, rev, cartoes, tirar, progresso:{id:[n,…]}, execucao}`. Cada tarjeta tiene la
 * misma forma que una misión del canal viejo. También guarda el tablero (`tipo:"quadro"`).
 * Se pide con CZ 4105 `{v:1}` y las acciones van en CZ 4110 `{v:1, acao, id}` (aceitar, receber, abandonar).
 */
class EstadoMisionesV2 {
    data class Resultado(val cambio: Boolean, val pedirDeNuevo: Boolean)

    var listo = false
        private set
    private var rev = 0
    private val tarjetas = LinkedHashMap<String, JSONObject>()
    private var execucao: JSONObject? = null
    private var quadro: JSONObject? = null
    private var edenJson: JSONObject? = null
    /** Especiales: Jornada de Midgard (por id), misiones de arma y la de Taekwon. */
    private val jornada = LinkedHashMap<String, JSONObject>()
    private var armasEsp = JSONArray()
    private var taekwon: JSONObject? = null
    private var especialesArmando: ArrayList<JSONObject>? = null
    private var especialesPartes = 0; private var especialesEsperando = 0; private var especialesCompleto = false
    private var especialesQuitar = JSONArray()
    /** Ids que van por el canal nuevo además de las tarjetas: cursos del Eden, Jornada y armas. */
    private val idsV2 = HashSet<String>()
    private var historiaJson: JSONObject? = null
    private var cenaJson: JSONObject? = null
    /** El Marco de Classe (`tipo:"marco"`): la troca de clase y sus pruebas. */
    private var marcoJson: JSONObject? = null
    /** El Álbum de Memorias (`tipo:"album"`, v1.214): las páginas rasgadas son mini-misiones sin vaga. */
    private var albumJson: JSONObject? = null

    /** El Marco de Classe tal como llegó (null si el servidor todavía no lo mandó). */
    fun marco(): MarcoDeClase? = MarcoDeClase.leer(marcoJson)

    /** Si [id] es una prueba de clase del Marco (sus acciones van por el canal nuevo aunque el estado no haya llegado). */
    fun esPrueba(id: String): Boolean = marco()?.prueba(id) != null

    fun historia(): Historia? = LectorDeHistoria.historia(historiaJson)
    fun escena(): Escena? = LectorDeHistoria.escena(cenaJson)
    fun olvidarEscena() { cenaJson = null }
    private var armando: LinkedHashMap<String, JSONObject>? = null
    private var armandoRev = -1; private var armandoPartes = 0; private var esperando = 0

    fun reiniciar() {
        listo = false; rev = 0; tarjetas.clear(); execucao = null; quadro = null; armando = null; historiaJson = null; cenaJson = null
        edenJson = null; jornada.clear(); armasEsp = JSONArray(); taekwon = null; especialesArmando = null; idsV2.clear(); marcoJson = null
        albumJson = null
    }

    /**
     * Otro servidor de mapa (viaje o reconexión): el cliente se vuelve a declarar y el servidor manda todo de nuevo, por
     * partes (primero las tarjetas, después el Eden, el tablero, la historia y las pruebas). Mientras llega, se queda lo que
     * ya se sabía: con [reiniciar] la lista salía a medias (sin el Eden ni el tablero ni las pruebas) y el piloto quitaba de
     * su cola todo lo que no venía. Los deltas no se aplican hasta que llegue el estado nuevo ([listo] en false).
     */
    fun nuevoServidor() {
        listo = false; armando = null; especialesArmando = null
    }

    /** Si [id] es del canal nuevo (tarjeta o misión del tablero «quadro-N»): sus acciones van por CZ 4110. */
    fun tiene(id: String) = tarjetas.containsKey(id) || id.startsWith("quadro-") || id in idsV2

    /** Rechazos del servidor (`tipo:"recusa"`, {id, motivo}) que aún no se mostraron. */
    val rechazos = ArrayList<Pair<String, String>>()

    fun aplicar(texto: String): Resultado {
        val j = try { JSONObject(texto) } catch (e: Exception) { return Resultado(false, false) }
        if (j.optInt("v") != 1) return Resultado(false, false)
        when (j.optString("tipo")) {
            "estado" -> {
                val parte = j.optInt("parte", 1); val partes = j.optInt("partes", 1); val r = j.optInt("rev", 0)
                if (parte == 1) { armando = LinkedHashMap(); armandoRev = r; armandoPartes = partes; esperando = 1 }
                val a = armando
                if (a == null || armandoRev != r || armandoPartes != partes || esperando != parte) { armando = null; return Resultado(false, true) }
                j.optJSONArray("cartoes")?.let { c -> for (i in 0 until c.length()) c.optJSONObject(i)?.takeIf { valida(it) }?.let { a[it.getString("id")] = it } }
                esperando++
                if (parte < partes) return Resultado(false, false)
                tarjetas.clear(); tarjetas.putAll(a); armando = null
                rev = r; j.optJSONObject("execucao")?.let { execucao = it }
                listo = true
                return Resultado(true, false)
            }
            "delta" -> {
                if (!listo || j.optInt("de", -1) != rev) return Resultado(false, true)
                j.optJSONArray("cartoes")?.let { c -> for (i in 0 until c.length()) c.optJSONObject(i)?.takeIf { valida(it) }?.let { tarjetas[it.getString("id")] = it } }
                j.optJSONArray("tirar")?.let { t -> for (i in 0 until t.length()) tarjetas.remove(t.optString(i)) }
                j.optJSONObject("progresso")?.let { p ->
                    p.keys().forEach { id ->
                        val t = tarjetas[id] ?: return@forEach
                        val n = p.optJSONArray(id) ?: return@forEach
                        val obj = t.optJSONArray("objetivos") ?: return@forEach
                        for (i in 0 until minOf(n.length(), obj.length())) if (!n.isNull(i)) obj.optJSONObject(i)?.put("progresso", n.optLong(i))
                    }
                }
                if (j.has("rev")) rev = j.optInt("rev", rev)
                j.optJSONObject("execucao")?.let { execucao = it }
                return Resultado(true, false)
            }
            "historia" -> { if (j.optJSONArray("capitulos") == null) return Resultado(false, false); historiaJson = j; return Resultado(true, false) }
            "historia-delta" -> {
                val passos = historiaJson?.optJSONObject("atual")?.optJSONArray("passos") ?: return Resultado(false, false)
                val d = j.optJSONArray("passos") ?: return Resultado(false, false)
                var cambio = false
                for (i in 0 until d.length()) {
                    val x = d.optJSONObject(i) ?: continue
                    for (k in 0 until passos.length()) {
                        val p = passos.optJSONObject(k) ?: continue
                        if (p.optString("id") != x.optString("id") || p.optString("estado") != "atual") continue
                        if (x.has("atual") && p.optInt("atual") != x.optInt("atual")) { p.put("atual", x.optInt("atual")); cambio = true }
                        // Las partes del paso (v1.214, como `historiaComDelta` del juego): un número por parte, en orden.
                        val np = x.optJSONArray("partes"); val pp = p.optJSONArray("partes")
                        if (np != null && pp != null && np.length() == pp.length()) for (q in 0 until np.length()) {
                            val parte = pp.optJSONObject(q) ?: continue
                            if (!np.isNull(q) && parte.optInt("atual") != np.optInt(q)) { parte.put("atual", np.optInt(q)); cambio = true }
                        }
                    }
                }
                return Resultado(cambio, false)
            }
            "album" -> { if (j.optJSONArray("memorias") == null) return Resultado(false, false); albumJson = j; return Resultado(true, false) }
            "cena" -> { if (j.optString("id").isBlank() || j.optJSONArray("falas") == null) return Resultado(false, false); cenaJson = j; return Resultado(true, false) }
            "eden" -> { if (j.optJSONArray("graus") == null) return Resultado(false, false); edenJson = j; return Resultado(true, false) }
            "eden-delta" -> {
                val curso = j.optString("curso"); val pasos = j.optJSONArray("passos") ?: return Resultado(false, false)
                val prog = HashMap<String, Long>(); for (i in 0 until pasos.length()) pasos.optJSONObject(i)?.let { prog[it.optString("id")] = it.optLong("progresso") }
                var cambio = false
                // Un objetivo que se acaba de cumplir: se pide el Eden completo enseguida. El siguiente objetivo (o que el curso
                // quedó «pronta») llega con él; sin pedirlo, el piloto creía que no quedaba nada y esperaba la siguiente vuelta.
                var cumplido = false
                val graus = edenJson?.optJSONArray("graus") ?: return Resultado(false, false)
                for (g in 0 until graus.length()) { val cs = graus.optJSONObject(g)?.optJSONArray("cursos") ?: continue
                    for (c in 0 until cs.length()) { val cu = cs.optJSONObject(c) ?: continue; if (cu.optString("id") != curso) continue
                        val ob = cu.optJSONArray("objetivos") ?: continue
                        for (o in 0 until ob.length()) ob.optJSONObject(o)?.let { x -> prog[x.optString("id")]?.let { v -> if (x.optLong("progresso") != v) {
                            val alvo = x.optLong("alvo", 0L)
                            if (alvo > 0 && x.optLong("progresso") < alvo && v >= alvo) cumplido = true
                            x.put("progresso", v); cambio = true } } } } }
                return Resultado(cambio, cumplido)
            }
            "especiais" -> {
                val jo = j.optJSONObject("jornada") ?: return Resultado(false, false)
                val parte = j.optInt("parte", 1); val partes = j.optInt("partes", 1)
                if (parte == 1) { especialesArmando = ArrayList(); especialesPartes = partes; especialesEsperando = 1; especialesCompleto = j.optBoolean("completo"); especialesQuitar = jo.optJSONArray("removidas") ?: JSONArray() }
                val arm = especialesArmando
                if (arm == null || especialesPartes != partes || especialesEsperando != parte) { especialesArmando = null; return Resultado(false, true) }
                jo.optJSONArray("cartoes")?.let { c -> for (i in 0 until c.length()) c.optJSONObject(i)?.takeIf { it.optString("id").isNotBlank() }?.let { arm += it } }
                especialesEsperando++
                if (parte < partes) return Resultado(false, false)
                if (especialesCompleto) jornada.clear()
                for (i in 0 until especialesQuitar.length()) jornada.remove(especialesQuitar.optString(i))
                arm.forEach { jornada[it.optString("id")] = it }
                especialesArmando = null
                armasEsp = j.optJSONArray("armas") ?: JSONArray()
                taekwon = j.optJSONObject("taekwon")
                return Resultado(true, false)
            }
            "especiais-delta" -> {
                val d = j.optJSONArray("jornada") ?: return Resultado(false, false)
                var cambio = false
                for (i in 0 until d.length()) { val x = d.optJSONObject(i) ?: continue
                    val o = jornada[x.optString("id")]?.optJSONArray("objetivos")?.optJSONObject(0) ?: continue
                    if (o.optLong("progresso") != x.optLong("atual")) { o.put("progresso", x.optLong("atual")); cambio = true } }
                return Resultado(cambio, false)
            }
            "recusa" -> { rechazos += j.optString("id") to j.optString("motivo"); return Resultado(true, false) }
            "marco" -> { if (j.optJSONArray("provas") == null) return Resultado(false, false); marcoJson = j; return Resultado(true, false) }
            "quadro" -> { if (j.optJSONArray("missoes") == null) return Resultado(false, false); quadro = j; return Resultado(true, false) }
            "quadro-delta" -> {
                val q = quadro ?: return Resultado(false, false)
                val mq = q.optJSONArray("missoes") ?: return Resultado(false, false)
                val d = j.optJSONArray("missoes") ?: return Resultado(false, false)
                val atual = HashMap<Long, Long>()
                for (i in 0 until d.length()) d.optJSONObject(i)?.let { if (it.has("id") && it.has("atual")) atual[it.optLong("id")] = it.optLong("atual") }
                var cambio = false
                for (i in 0 until mq.length()) mq.optJSONObject(i)?.let { m -> atual[m.optLong("id")]?.let { if (m.optLong("atual") != it) { m.put("atual", it); cambio = true } } }
                return Resultado(cambio, false)
            }
        }
        return Resultado(false, false)
    }

    private fun valida(o: JSONObject) = o.optString("id").isNotEmpty() && o.optJSONArray("objetivos") != null

    /** Todo junto con la forma del canal viejo, para leerlo con [LectorDeMisiones]. */
    fun comoLista(): String {
        val aceitas = execucao?.optJSONArray("aceitas")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() } ?: emptySet()
        val lista = JSONArray()
        tarjetas.values.forEach { t ->
            val c = JSONObject(t.toString())
            val est = c.optString("estado")
            if (!c.has("aceita")) c.put("aceita", c.optString("id") in aceitas || est == "em-andamento" || est == "pronta")
            if (!c.has("pronta")) c.put("pronta", est == "pronta")
            lista.put(c)
        }
        // Eden: cada curso, como misión (aceptar/recibir por el canal nuevo, id del curso).
        edenJson?.optJSONArray("graus")?.let { gs ->
            for (g in 0 until gs.length()) {
                val gr = gs.optJSONObject(g) ?: continue
                val cs = gr.optJSONArray("cursos") ?: continue
                for (c in 0 until cs.length()) cs.optJSONObject(c)?.let { lista.put(delEden(it, gr.optInt("grau"))) }
            }
        }
        // Las pruebas de clase del Marco: como misiones del canal nuevo (el piloto solo hace la que le pongan en su cola).
        marcoJson?.optJSONArray("provas")?.let { pr -> for (i in 0 until pr.length()) pr.optJSONObject(i)?.takeIf { it.optString("id").isNotBlank() }?.let { lista.put(delMarco(it)) } }
        // Especiales: Jornada de Midgard y misiones de arma (canal nuevo); Taekwon va por el viejo.
        jornada.values.forEach { lista.put(especial(it, "jornada", true)) }
        for (i in 0 until armasEsp.length()) armasEsp.optJSONObject(i)?.let { lista.put(especial(it, "arma", true)) }
        taekwon?.let { lista.put(especial(it, "taekwon", false)) }
        quadro?.optJSONArray("missoes")?.let { mq ->
            for (i in 0 until mq.length()) {
                val m = mq.optJSONObject(i) ?: continue
                lista.put(delTablero(m))
            }
        }
        // Las páginas rasgadas del Álbum de Memorias (v1.214): mini-misiones sin vaga, por el canal nuevo.
        albumJson?.optJSONArray("memorias")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { p -> delAlbum(p)?.let { lista.put(it) } } }
        return JSONObject().put("v", 1).put("missoes", lista).put("execucao", execucionConVagas()).toString()
    }

    /**
     * La `execucao` con las vagas del tablero y del Eden encima (v1.214, como `vagasDoFio` del juego): el tablero manda las suyas
     * (`vagas: {usadas, max}`, «quadro») y el Eden también («degrau»); la `execucao` puede traer las tres o ninguna.
     */
    private fun execucionConVagas(): JSONObject {
        val ex = JSONObject((execucao ?: JSONObject()).toString())
        fun sobrepor(k: String, v: JSONObject?) {
            v ?: return
            if (!v.has("usadas") || !v.has("max") || v.optInt("max") <= 0) return
            val usadas = ex.optJSONObject("vagas") ?: JSONObject().also { ex.put("vagas", it) }
            val limites = ex.optJSONObject("limites") ?: JSONObject().also { ex.put("limites", it) }
            usadas.put(k, v.optInt("usadas")); limites.put(k, v.optInt("max"))
        }
        sobrepor("quadro", quadro?.optJSONObject("vagas"))
        sobrepor("degrau", edenJson?.optJSONObject("vagas"))
        // Las faixas de un contrato a la vez (`simultaneidade: "uma"`, como `vagaDaFaixa` del juego; v1.275): una sola vaga, aunque el
        // tablero diga 3. Si no, el piloto ponía tres en su cola y el servidor rechazaba los otros dos («uno a la vez»).
        quadro?.takeIf { it.optString("simultaneidade") == "uma" }?.let { q -> vagaDeLaFaixa(q, ex) }
        return ex
    }

    /**
     * La vaga de una faixa de un contrato a la vez (v1.317, como `vagaDaFaixa` del juego: «Uma missão por vez nesta faixa · até {max} no
     * total»). La ocupan solo los contratos de esta faixa en curso o listos; los que siguen de la faixa anterior (`faixaDeOrigem`) cuentan
     * para el total del tablero, no para ella. Antes se contaba el total contra 1: al subir de faixa con un contrato de la anterior en curso,
     * el piloto no tomaba ninguno nuevo y la ficha decía «sin vaga» hasta entregarlo (si era uno que el piloto no hace, para siempre).
     */
    private fun vagaDeLaFaixa(q: JSONObject, ex: JSONObject) {
        // Sin las vagas del tablero, como el juego: 0 de 3.
        val total = q.optJSONObject("vagas")?.takeIf { it.opt("usadas") is Number && it.opt("max") is Number }
        val usadasTotal = total?.optInt("usadas") ?: 0
        val maxTotal = total?.optInt("max") ?: 3
        val mq = q.optJSONArray("missoes")
        val enLaFaixa = (0 until (mq?.length() ?: 0)).mapNotNull { mq?.optJSONObject(it) }.count { m ->
            (m.optString("estado") == "em-curso" || m.optString("estado") == "pronta") && m.opt("faixaDeOrigem") !is String
        }
        val usadas = ex.optJSONObject("vagas") ?: JSONObject().also { ex.put("vagas", it) }
        val limites = ex.optJSONObject("limites") ?: JSONObject().also { ex.put("limites", it) }
        usadas.put("quadro", if (enLaFaixa >= 1 || usadasTotal >= maxTotal) 1 else 0); limites.put("quadro", 1)
    }

    /**
     * Una página rasgada del Álbum de Memorias (v1.214): `{id: "pagina-rasgada-<monstruo>", tipo: "pagina", estado: oculta|achada|
     * em-curso|pronta|guardada, titulo, dica (el monstruo), atual, total, acao: aceitar|receber, premio: {expBase, expClasse, zeny}}`.
     * Cae a veces cazando a los monstruos de las Crónicas y abre una mini-misión sin vaga: cazar más de esa especie (solo cuenta lo
     * cazado después de aceptarla). Las ocultas (todavía no cayó), las ya guardadas y las memorias de capítulo no son misiones.
     */
    private fun delAlbum(p: JSONObject): JSONObject? {
        if (p.optString("tipo") != "pagina") return null
        val id = p.optString("id").takeIf { it.isNotBlank() } ?: return null
        val est = p.optString("estado")
        if (est != "achada" && est != "em-curso" && est != "pronta") return null
        idsV2 += id
        val mob = Regex("""(\d+)$""").find(id)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }
        val dica = p.optString("dica").takeIf { !p.isNull("dica") && it.isNotBlank() }
        val acao = p.optString("acao").takeIf { !p.isNull("acao") && it.isNotBlank() }
        val c = JSONObject().put("id", id).put("tipo", "album")
            .put("titulo", p.optString("titulo").takeIf { !p.isNull("titulo") && it.isNotBlank() } ?: "Página rasgada")
            .put("descricao", "Álbum de Memorias · página rasgada")
            .put("estado", if (est == "achada") "disponivel" else "em-andamento")
            .put("aceita", est != "achada").put("pronta", est == "pronta")
            .put("executavel", est != "achada" || acao == "aceitar").put("repetivel", false)
        val ob = JSONArray()
        val total = p.optLong("total", 0L)
        if (total > 0) ob.put(JSONObject().put("id", mob?.let { "matar-$it" } ?: id).put("descricao", "Cazar $total ${dica ?: "de esa especie"}")
            .put("progresso", p.optLong("atual", 0L)).put("alvo", total).also { o -> mob?.let { o.put("mob", it) } })
        c.put("objetivos", ob)
        val rec = JSONArray()
        p.optJSONObject("premio")?.let { pr ->
            listOf("expBase" to " de EXP base", "expClasse" to " de EXP de clase", "zeny" to " zeny").forEach { (k, sufijo) ->
                pr.optLong(k, 0L).takeIf { it > 0 }?.let { rec.put(JSONObject().put("rotulo", "%,d".format(it) + sufijo)) }
            }
        }
        c.put("recompensas", rec)
        return c
    }

    /**
     * Un curso del Eden: `{id, nome, faixa, sugerido, estado: disponivel|em-andamento|pronta|concluida|
     * bloqueada, objetivos:[{id, descricao, onde, mob, mapa, mapaRotulo, semMapa, progresso, alvo}],
     * acao:{acao: aceitar|receber}, armas:[{item, nome}], premio:{titulo, pecas, extra}, recusa}`.
     */
    private fun delEden(cu: JSONObject, grado: Int): JSONObject {
        val id = cu.optString("id"); idsV2 += id
        val est = cu.optString("estado")
        val acao = cu.optJSONObject("acao")?.optString("acao")
        val c = JSONObject().put("id", id).put("tipo", "eden")
            .put("titulo", cu.optString("nome", id)).put("descricao", listOfNotNull(cu.optString("faixa").ifBlank { null }, "Eden · conjunto $grado").joinToString(" · "))
            .put("estado", when (est) { "em-andamento", "pronta" -> "em-andamento"; "bloqueada" -> "bloqueada"; else -> est })
            .put("aceita", est == "em-andamento" || est == "pronta").put("pronta", est == "pronta")
            .put("executavel", est != "disponivel" || acao == "aceitar").put("repetivel", false)
            .put("sugerido", cu.optBoolean("sugerido"))
        // Por qué no se puede aceptar (v1.214: antes iba como «npc» y el piloto avisaba «hazlo dentro del juego»).
        if (est == "bloqueada" || (est == "disponivel" && acao != "aceitar"))
            cu.optString("recusa").takeIf { !cu.isNull("recusa") && it.isNotBlank() }?.let { c.put("recusa", it) }
        c.put("objetivos", cu.optJSONArray("objetivos") ?: JSONArray())
        val rec = JSONArray()
        cu.optJSONObject("premio")?.let { p -> listOfNotNull(p.optString("titulo").ifBlank { null }, p.optString("extra").ifBlank { null }).forEach { rec.put(JSONObject().put("rotulo", it)) } }
        c.put("recompensas", rec)
        cu.optJSONArray("armas")?.let { c.put("armas", it) }
        return c
    }

    /**
     * Una prueba del Marco de Classe: `{id, titulo, tipo: vocacao|especializacao, estado: disponivel|em-andamento|pronta|
     * concluida|bloqueada, acao:{acao: aceitar|receber}, objetivos:[{descricao, mob, mapa, progresso, alvo…}], recusa,
     * levaAoMestre}`. Se acepta y se entrega con su id por el canal nuevo (al entregarla, el servidor lleva al Mestre).
     */
    private fun delMarco(p: JSONObject): JSONObject {
        val id = p.optString("id"); idsV2 += id
        val est = p.optString("estado")
        val acao = p.optJSONObject("acao")?.optString("acao")
        val c = JSONObject().put("id", id).put("tipo", "marco")
            .put("titulo", p.optString("titulo", id)).put("descricao", if (p.optString("tipo") == "especializacao") "Prova de Especialização" else "Prova de Vocação")
            .put("estado", when (est) { "em-andamento", "pronta" -> "em-andamento"; else -> est })
            .put("aceita", est == "em-andamento" || est == "pronta").put("pronta", est == "pronta")
            .put("executavel", est != "disponivel" || acao == "aceitar").put("repetivel", false)
        if (est == "bloqueada" || (est == "disponivel" && acao != "aceitar"))
            p.optString("recusa").takeIf { !p.isNull("recusa") && it.isNotBlank() && it != "null" }?.let { c.put("recusa", it) }
        val ob = JSONArray()
        p.optJSONArray("objetivos")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { o ->
            val x = JSONObject(o.toString())
            // Por si el objeto o el monstruo vienen con otro nombre de campo.
            if (!x.has("itemId")) listOf("item", "itemID", "idItem").firstOrNull { k -> x.optInt(k, 0) > 0 }?.let { k -> x.put("itemId", x.optInt(k)) }
            if (!x.has("mob")) listOf("mobId", "monstro", "monstroId").firstOrNull { k -> x.optInt(k, 0) > 0 }?.let { k -> x.put("mob", x.optInt(k)) }
            ob.put(x)
        } }
        c.put("objetivos", ob)
        c.put("recompensas", JSONArray())
        // Si la prueba deja elegir un arma de recompensa, se elige como en el Eden (por la build).
        p.optJSONArray("armas")?.let { c.put("armas", it) }
        return c
    }

    /** Una tarjeta de los especiales: ya trae forma de misión; se marca su origen. */
    private fun especial(o: JSONObject, origen: String, canalNuevo: Boolean): JSONObject {
        val c = JSONObject(o.toString())
        if (canalNuevo) idsV2 += c.optString("id")
        c.put("tipo", origen)
        val est = c.optString("estado")
        if (!c.has("aceita")) c.put("aceita", est == "em-andamento" || est == "pronta")
        if (!c.has("pronta")) c.put("pronta", est == "pronta")
        if (!c.has("objetivos")) c.put("objetivos", JSONArray())
        // El mapa viene en la tarjeta (como la lee el cliente, `cartaoDoServidor`): pasa a los objetivos que no lo traen (v1.185:
        // la Jornada en la elección de mapa lo necesita).
        // Solo en la Jornada y la de Taekwon: el cliente usa ese mapa como el de caza solo en esas dos (no en las misiones de arma).
        val mapa = c.optString("mapa").takeIf { it.isNotBlank() && (origen == "jornada" || origen == "taekwon") }
        if (mapa != null) c.optJSONArray("objetivos")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { x ->
            if (x.optString("mapa").isBlank()) { x.put("mapa", mapa); c.optString("mapaRotulo").takeIf { it.isNotBlank() }?.let { x.put("mapaRotulo", it) } } } }
        return c
    }

    /**
     * Un contrato del tablero (`quadro.missoes[]`), como `missaoDaTela` y `cartaoDoQuadro` del juego: `{id, estado: oferecida|em-curso|
     * pronta|recarga|em-breve, acao: aceitar|receber, alvoNome, mobId, atual, total, mapa, mapaRotulo, entrega: matar-e-entregar|toque,
     * itens: [{id, quantidade, tem, nome}], expBase, expClasse, premio: {id, quantidade}, recusa: {motivo, nivel, minutos, max}, faltaMs}`.
     * Se acepta con `aceitar` y se entrega con `receber`, id «quadro-N». También lee la forma vieja (`titulo`, `onde`, `exp`, `acao` objeto).
     *
     * v1.214: el contrato de caza tiene su monstruo (`mobId`: se ataca solo a ése, antes a todo el mapa); el de «cazar y entregar» tiene
     * las dos partes, los abates y los objetos (antes solo los objetos: con los objetos juntos y los abates sin terminar, el piloto se
     * quedaba «esperando que el servidor la marque lista»); el título es el del juego («Cazar 30× Zangão»), no «Tablero 7».
     */
    private fun delTablero(m: JSONObject): JSONObject {
        val est = m.optString("estado")
        val n = m.opt("id")
        val id = "quadro-$n"
        fun texto(k: String) = m.optString(k).takeIf { !m.isNull(k) && it.isNotBlank() }
        fun largo(k: String) = if (m.has(k) && !m.isNull(k)) m.optLong(k) else null
        val alvo = texto("alvoNome")
        val mob = m.optInt("mobId", 0).takeIf { it > 0 }
        val entrega = texto("entrega")
        val itens = (m.optJSONArray("itens") ?: JSONArray()).let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.filter { it.optInt("id") > 0 } }
        val total = largo("total")
        val atual = largo("atual")
        fun nombreDe(it: JSONObject) = it.optString("nome").takeIf { n -> !it.isNull("nome") && n.isNotBlank() } ?: "Objeto ${it.optInt("id")}"
        // Como `tituloDe` del juego: el contrato no trae título (la forma vieja sí).
        val titulo = listOf("titulo", "nome", "rotulo").firstNotNullOfOrNull { texto(it) } ?: when {
            alvo != null -> "Cazar ${total ?: "?"}× $alvo" + if (entrega == "matar-e-entregar") " y entregar los objetos" else ""
            entrega == "toque" -> "Llevar el encargo"
            itens.size == 1 -> "Entregar ${itens[0].optLong("quantidade")}× ${nombreDe(itens[0])}"
            itens.isNotEmpty() -> "Entregar los objetos"
            else -> "Tablón $n"
        }
        val c = JSONObject().put("id", id).put("tipo", "tablero").put("titulo", titulo).put("descricao", m.optString("descricao"))
        val acao = m.optJSONObject("acao")?.optString("acao") ?: m.optString("acao")
        val tomada = est == "em-curso" || est == "pronta"
        c.put("estado", when (est) { "em-curso", "pronta" -> "em-andamento"; "oferecida" -> "disponivel"; else -> est })
        c.put("aceita", tomada)
        c.put("pronta", est == "pronta")
        c.put("executavel", est != "oferecida" || acao == "aceitar")
        c.put("repetivel", true)
        // Lo abandonaste (v1.275, como `historiaDaOferta` del juego: «Abandonado» y el botón «Retomar»): el piloto no lo toma solo.
        val abandonado = est == "oferecida" && (m.optBoolean("abandonado") || m.optInt("guardado", 0) > 0)
        if (abandonado) c.put("abandonada", true)
        // Ya lo entregaste (v1.275, «Entregado» del juego): se puede aceptar de nuevo ahora, pero «Subir con el Tablón» no lo toma hasta la
        // renovación de las 04:00 y el piloto tampoco solo (si no, repetía el mismo contrato sin fin y el pase o las cartas no tenían turno).
        if (est == "oferecida" && !abandonado && m.optBoolean("entregue")) c.put("entregada", true)
        // Por qué no se puede aceptar: la `recusa` del contrato; en recarga, cuánto falta; «em-breve», que todavía no llega.
        if (!tomada && acao != "aceitar") {
            val r = m.opt("recusa").takeIf { !m.isNull("recusa") }
            val falta = largo("faltaMs")?.takeIf { it > 0 }
            when {
                r != null -> c.put("recusa", r)
                est == "recarga" -> c.put("recusa", if (falta != null) JSONObject().put("motivo", "recarga").put("minutos", ((falta + 59_999) / 60_000).toInt()) else "ya lo entregaste; vuelve más tarde")
                est == "em-breve" -> c.put("recusa", "llega en una actualización del juego")
            }
        }
        val onde = m.optJSONObject("onde")
        val mapa = texto("mapa") ?: onde?.optString("mapa")?.takeIf { it.isNotBlank() }
        val mapaRotulo = texto("mapaRotulo") ?: onde?.optString("rotulo")?.takeIf { it.isNotBlank() }
        val objetivos = JSONArray()
        // Solo entrega: sin monstruo y con objetos (los que ya tienes o juntas donde caen); «llevar el encargo» no tiene nada que hacer.
        val soloEntrega = alvo == null && mob == null && entrega != "toque" && itens.isNotEmpty()
        if (!soloEntrega && entrega != "toque") {
            objetivos.put(JSONObject().put("id", mob?.let { "matar-$it" } ?: id).put("descricao", alvo?.let { "Cazar ${total ?: "?"}× $it" } ?: titulo)
                .put("progresso", atual ?: JSONObject.NULL).put("alvo", total ?: JSONObject.NULL)
                .put("mapa", mapa ?: JSONObject.NULL).put("mapaRotulo", mapaRotulo ?: JSONObject.NULL).also { o -> mob?.let { o.put("mob", it) } })
        }
        for (it in itens) {
            objetivos.put(JSONObject().put("id", "coletar-" + it.optInt("id")).put("descricao", nombreDe(it))
                .put("progresso", it.optLong("tem")).put("alvo", it.optLong("quantidade")).put("itemId", it.optInt("id"))
                .put("mapa", mapa ?: JSONObject.NULL).put("mapaRotulo", mapaRotulo ?: JSONObject.NULL))
        }
        c.put("objetivos", objetivos)
        val rec = JSONArray()
        listOf("expBase" to " de EXP base", "exp" to " de EXP base", "expClasse" to " de EXP de clase").forEach { (k, sufijo) ->
            if (k == "exp" && m.has("expBase")) return@forEach
            val v = m.opt(k)?.takeIf { !m.isNull(k) }?.toString()?.takeIf { it.isNotBlank() && it != "0" } ?: return@forEach
            rec.put(JSONObject().put("rotulo", if (v.any { ch -> ch.isLetter() }) v else (v.toLongOrNull()?.let { "%,d".format(it) } ?: v) + sufijo))
        }
        m.optJSONObject("premio")?.let { p ->
            val q = p.optLong("quantidade", 1L)
            val nombre = p.optString("nome").takeIf { !p.isNull("nome") && it.isNotBlank() } ?: p.optInt("id").takeIf { it > 0 }?.let { "objeto $it" } ?: "Premio"
            rec.put(JSONObject().put("rotulo", if (q > 1) "${q}x $nombre" else nombre))
        } ?: m.optString("premio").takeIf { it.isNotBlank() && it != "null" }?.let { rec.put(JSONObject().put("rotulo", it)) }
        c.put("recompensas", rec)
        return c
    }
}

/**
 * La Historia del juego (canal nuevo, `tipo:"historia"`): capítulos con pasos. Cada paso
 * `{numero, id, tipo: cena|missao|cacar|obter, titulo, estado: atual|a-seguir|feito, acao: ver-cena|
 * aceitar|receber|null, atual, total, mapa, mapaRotulo, cena:{id, vista}, recusa}`. Una escena
 * (`tipo:"cena"`) son diálogos del servidor: se piden con `historia-cena` y se cierran con
 * `historia-cena-vista`; si trae `escolha` (una pregunta con opciones) la elige el jugador.
 */
data class PasoHistoria(
    val id: String, val numero: Int, val tipo: String, val titulo: String, val estado: String, val acao: String?,
    val actual: Int?, val total: Int?, val mapa: String?, val mapaNombre: String?, val cenaId: String?, val cenaVista: Boolean, val recusa: String?,
    /** Por qué no se puede viajar al mapa del paso (`recusaDaViagem`: el mapa abre en un nivel más alto), en palabras; null si se puede. */
    val recusaViaje: String? = null,
    /** Las partes del paso (v1.214, `partes: [{rotulo, atual, total}]`): cazar a varios monstruos, cada uno con su cuenta. */
    val partes: List<ParteDelPaso> = emptyList(),
) {
    val esActual: Boolean get() = estado == "atual"
}

data class ParteDelPaso(val rotulo: String, val actual: Int, val total: Int) {
    val completa: Boolean get() = total > 0 && actual >= total
}

/**
 * [proximoCapitulo] y [proximoNivel]: sin capítulo en curso, el que sigue y el nivel en que abre (`proximo`). [pausada]: la Historia
 * está parada porque las misiones del juego están en el estilo «Só itens». [terminada]: ya no queda nada («Você chegou ao fim das
 * Crônicas de Midgard»). v1.214: antes, sin capítulo en curso no había Historia (el piloto decía «esperando la historia del servidor»)
 * y, con el capítulo terminado, el piloto la quitaba de su cola y el siguiente capítulo no se hacía.
 */
data class Historia(
    val capitulo: String, val pasos: List<PasoHistoria>,
    val proximoCapitulo: Int? = null, val proximoNivel: Int? = null, val pausada: Boolean = false, val terminada: Boolean = false,
) {
    val actual: PasoHistoria? get() = pasos.firstOrNull { it.esActual }

    /** Por qué no hay nada que hacer ahora, en palabras (para la pantalla y el piloto); null si hay un paso. */
    val espera: String? get() = when {
        terminada -> "Llegaste al fin de las Crónicas de Midgard."
        pausada -> "La Historia está parada: tus misiones están en el estilo «Solo objetos» del juego. Vuelve a «Aventura completa» para seguirla."
        actual != null -> null
        proximoNivel != null -> "El capítulo ${proximoCapitulo ?: "siguiente"} abre en el nivel $proximoNivel."
        else -> "Capítulo terminado: espera el siguiente."
    }
}

data class Escena(
    val id: String, val npc: String, val falas: List<String>, val pregunta: String?, val opciones: List<Pair<String, String>>, val elegida: String?, val vista: Boolean,
) {
    val pideEleccion: Boolean get() = opciones.isNotEmpty() && elegida == null
}

object LectorDeHistoria {
    private fun s(o: JSONObject, k: String): String? = o.optString(k).takeIf { !o.isNull(k) && it.isNotBlank() }

    /**
     * La `recusa` de un paso en palabras (v1.213): el servidor la manda como objeto ({motivo: nivel|vaga|anterior|pausada, nivel}) y
     * antes quedaba el JSON tal cual («Historia: {"motivo":"nivel","nivel":40}»). Un texto queda como viene.
     */
    fun recusa(r: Any?): String? = when (r) {
        is JSONObject -> {
            val motivo = r.optString("motivo")
            val nivel = r.optInt("nivel", 0)
            when {
                motivo == "nivel" && nivel > 0 -> "abre en el nivel $nivel"
                motivo.isNotBlank() -> Textos.rechazo(motivo)
                else -> s(r, "texto")
            }
        }
        is String -> r.takeIf { it.isNotBlank() && it != "null" }
        else -> null
    }

    /** `recusaDaViagem` en palabras: {motivo: "nivel-do-mapa", nivel} → «[mapa] abre en el nivel N»; {texto} → el texto. */
    fun recusaDelViaje(r: Any?, mapa: String?): String? {
        if (r !is JSONObject) return (r as? String)?.takeIf { it.isNotBlank() && it != "null" }
        s(r, "texto")?.let { return it }
        val nivel = r.optInt("nivel", 0)
        return if (nivel > 0) "${mapa ?: "el mapa"} abre en el nivel $nivel" else r.optString("motivo").takeIf { it.isNotBlank() }?.let { "no se puede viajar al mapa ($it)" }
    }

    fun historia(o: JSONObject?): Historia? {
        o ?: return null
        val atual = o.optJSONObject("atual")
        val caps = o.optJSONArray("capitulos")
        val proximo = o.optJSONObject("proximo")
        val pausada = o.optBoolean("pausada")
        // Sin capítulo en curso: el siguiente y su nivel, o el fin (como `montarHistoriaDasCronicas` del juego: sin `atual` ni `proximo`
        // y el último capítulo concluido).
        if (atual == null) {
            val ultimo = caps?.optJSONObject(caps.length() - 1)
            val terminada = proximo == null && ultimo?.optString("estado") == "concluido"
            if (proximo == null && !terminada && !pausada) return null
            val cap = proximo?.optInt("capitulo", 0)?.takeIf { it > 0 }
            return Historia(cap?.let { "Capítulo $it" } ?: ultimo?.let { s(it, "titulo") } ?: "Historia", emptyList(),
                proximoCapitulo = cap, proximoNivel = proximo?.optInt("nivel", 0)?.takeIf { it > 0 }, pausada = pausada, terminada = terminada)
        }
        val a = atual.optJSONArray("passos") ?: return null
        val pasos = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { p ->
            val cena = p.optJSONObject("cena")
            PasoHistoria(
                id = p.optString("id"), numero = p.optInt("numero"), tipo = p.optString("tipo"),
                titulo = s(p, "titulo") ?: s(p, "rotulo") ?: p.optString("id"), estado = p.optString("estado"),
                acao = s(p, "acao"), actual = if (p.has("atual") && !p.isNull("atual")) p.optInt("atual") else null,
                total = if (p.has("total") && !p.isNull("total")) p.optInt("total") else null,
                mapa = s(p, "mapa"), mapaNombre = s(p, "mapaRotulo"), cenaId = cena?.let { s(it, "id") }, cenaVista = cena?.optBoolean("vista") == true,
                recusa = recusa(p.opt("recusa")),
                recusaViaje = recusaDelViaje(p.opt("recusaDaViagem"), s(p, "mapaRotulo") ?: s(p, "mapa")),
                partes = p.optJSONArray("partes")?.let { pa -> (0 until pa.length()).mapNotNull { pa.optJSONObject(it) }
                    .filter { it.optInt("total", 0) > 0 }.map { ParteDelPaso(s(it, "rotulo") ?: "", it.optInt("atual", 0), it.optInt("total")) } } ?: emptyList(),
            )
        }
        val numero = atual.optInt("capitulo", 0).takeIf { it > 0 } ?: atual.optInt("numero", 0).takeIf { it > 0 }
        val titulo = s(atual, "titulo") ?: numero?.let { "Capítulo $it" } ?: "Historia"
        // El capítulo con todos sus pasos hechos: lo que sigue (si el servidor ya lo dice) o el fin.
        val hecho = pasos.isNotEmpty() && pasos.none { it.esActual || it.estado == "a-seguir" }
        val terminada = hecho && proximo == null && caps?.optJSONObject(caps.length() - 1)?.optString("estado") == "concluido"
        return Historia(titulo, pasos, proximoCapitulo = proximo?.optInt("capitulo", 0)?.takeIf { it > 0 },
            proximoNivel = proximo?.optInt("nivel", 0)?.takeIf { it > 0 }, pausada = pausada, terminada = terminada)
    }

    fun escena(o: JSONObject?): Escena? {
        o ?: return null
        val id = s(o, "id") ?: return null
        val falas = o.optJSONArray("falas")?.let { a ->
            (0 until a.length()).map { i -> a.optJSONObject(i)?.let { f -> s(f, "texto") ?: s(f, "fala") ?: f.toString() } ?: a.optString(i) }
        } ?: emptyList()
        val npc = o.optJSONObject("npc")?.let { s(it, "nome") ?: s(it, "titulo") } ?: s(o, "npc") ?: ""
        val esc = o.optJSONObject("escolha")
        val opciones = esc?.optJSONArray("opcoes")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { it.optString("id") to (s(it, "rotulo") ?: it.optString("id")) } } ?: emptyList()
        return Escena(id, npc, falas, esc?.let { s(it, "pergunta") }, opciones, esc?.let { s(it, "feita") }, o.optBoolean("vista"))
    }
}
