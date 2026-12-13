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
) {
    /** De dónde viene: tablero, eden, jornada, arma, taekwon o «» (misiones normales). */
    val origen: String get() = tipo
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
            armas = (o.optJSONArray("armas") ?: JSONArray()).let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.filter { it.optInt("item") > 0 }.map { it.optInt("item") to it.optString("nome", "Arma ${it.optInt("item")}") } },
            sugerido = o.optBoolean("sugerido"),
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
                        if (p.optString("id") == x.optString("id") && p.optString("estado") == "atual" && x.has("atual") && p.optInt("atual") != x.optInt("atual")) { p.put("atual", x.optInt("atual")); cambio = true }
                    }
                }
                return Resultado(cambio, false)
            }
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
        return JSONObject().put("v", 1).put("missoes", lista).put("execucao", execucao ?: JSONObject()).toString()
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
        cu.optString("recusa").takeIf { it.isNotBlank() }?.let { c.put("npc", it) }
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
        p.optString("recusa").takeIf { it.isNotBlank() && it != "null" }?.let { c.put("npc", it) }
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
     * Una misión del tablero (`quadro.missoes[]`), como `cartaoDoQuadro` del juego: estado
     * oferecida (con `acao.acao = aceitar`) | em-curso | pronta; `titulo`, `atual`/`total`, `mapa`/
     * `mapaRotulo` (o `onde`), `itens` [{id, quantidade, tem}] si es de entregar, `exp`, `expClasse`,
     * `premio`. Se acepta con `aceitar` y se entrega con `receber`, id «quadro-N».
     */
    private fun delTablero(m: JSONObject): JSONObject {
        val est = m.optString("estado")
        val id = "quadro-" + m.opt("id")
        val c = JSONObject()
        c.put("id", id)
        c.put("tipo", "tablero")
        val titulo = listOf("titulo", "nome", "rotulo").firstNotNullOfOrNull { k -> m.optString(k).takeIf { it.isNotBlank() } } ?: "Tablero ${m.opt("id")}"
        c.put("titulo", titulo)
        c.put("descricao", m.optString("descricao"))
        val acao = m.optJSONObject("acao")?.optString("acao") ?: m.optString("acao")
        c.put("estado", when (est) { "em-curso" -> "em-andamento"; "pronta" -> "em-andamento"; "oferecida" -> "disponivel"; else -> est })
        c.put("aceita", est == "em-curso" || est == "pronta")
        c.put("pronta", est == "pronta")
        c.put("executavel", est != "oferecida" || acao == "aceitar")
        c.put("repetivel", true)
        val onde = m.optJSONObject("onde")
        val mapa = m.optString("mapa").ifBlank { onde?.optString("mapa") ?: "" }.ifBlank { null }
        val mapaRotulo = m.optString("mapaRotulo").ifBlank { onde?.optString("rotulo") ?: "" }.ifBlank { null }
        val objetivos = JSONArray()
        val itens = m.optJSONArray("itens")
        if (itens != null && itens.length() > 0) {
            for (i in 0 until itens.length()) {
                val it = itens.optJSONObject(i) ?: continue
                objetivos.put(JSONObject().put("id", "coletar-" + it.optInt("id")).put("descricao", it.optString("nome", "Objeto ${it.optInt("id")}"))
                    .put("progresso", it.optLong("tem")).put("alvo", it.optLong("quantidade")).put("itemId", it.optInt("id")).put("mapa", mapa ?: JSONObject.NULL))
            }
        } else {
            objetivos.put(JSONObject().put("id", id).put("descricao", titulo)
                .put("progresso", if (m.has("atual")) m.optLong("atual") else JSONObject.NULL)
                .put("alvo", if (m.has("total")) m.optLong("total") else JSONObject.NULL)
                .put("mapa", mapa ?: JSONObject.NULL).put("mapaRotulo", mapaRotulo ?: JSONObject.NULL))
        }
        c.put("objetivos", objetivos)
        val rec = JSONArray()
        listOf("exp" to " de EXP base", "expClasse" to " de EXP de clase").forEach { (k, sufijo) ->
            if (!m.isNull(k) && m.opt(k) != null) rec.put(JSONObject().put("rotulo", m.opt(k).toString().let { v -> if (v.any { ch -> ch.isLetter() }) v else v + sufijo }))
        }
        m.optJSONObject("premio")?.let { p -> rec.put(JSONObject().put("rotulo", p.optString("nome", "Premio"))) } ?: m.optString("premio").takeIf { it.isNotBlank() && it != "null" }?.let { rec.put(JSONObject().put("rotulo", it)) }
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
) {
    val esActual: Boolean get() = estado == "atual"
}

data class Historia(val capitulo: String, val pasos: List<PasoHistoria>) {
    val actual: PasoHistoria? get() = pasos.firstOrNull { it.esActual }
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
        val atual = o.optJSONObject("atual") ?: return null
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
            )
        }
        val titulo = s(atual, "titulo") ?: atual.optInt("numero").takeIf { it > 0 }?.let { "Capítulo $it" } ?: "Historia"
        return Historia(titulo, pasos)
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
