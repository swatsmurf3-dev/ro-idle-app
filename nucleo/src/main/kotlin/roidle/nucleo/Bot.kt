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
    /** Si es de apoyo, qué tipo según el juego: «buff», «cura», «limpeza», «ressurreicao» o «sp» (vacío = no es de apoyo). */
    val suporte: String = "",
    /** Si el apoyo llega al grupo (el juego deja elegir «grupo»: `alcancaGrupo` o `soGrupo`). */
    val alGrupo: Boolean = false,
    /** Solo se puede usar en otro del grupo (`soGrupo`: el juego no deja ponerla en «eu»). */
    val soloGrupo: Boolean = false,
    /** Tipos de arma con los que sale (`armas`; vacío = cualquiera). Lo dice el servidor, no una tabla propia. */
    val armas: List<String> = emptyList(),
    /** Solo contra cierta clase de monstruo (`soContra`): «morto-vivo» o «impuro» (no-muertos y demonios). */
    val soloContra: String = "",
    /** Con costo (`opcional`: zeny, HP…): el bot solo la usa si su opción está encendida; la app no la enciende. */
    val opcional: String = "",
    /** Combo (`comboPede`): nace del golpe básico o después de una de estas habilidades (claves del juego). */
    val comboPide: List<String> = emptyList(),
    /** Estado que necesita activo (`pedeStatus`: Hiding, Cartboost, Explosionspirits): su habilidad va en el apoyo. */
    val pideEstado: String = "",
    /** Canción o danza (`apresentacao`): solo suena en las posturas de apoyo y con alguien del grupo cerca. */
    val cancion: Boolean = false,
    /** El juego deja elegir a quién del grupo se le da (`escolheDestinatario`): líder, ambos o miembros por nombre. */
    val eligeDestinatario: Boolean = false,
    /**
     * No sale con el arma que tiene puesta (`armaNaoServe`, nota 1.1.10: el menú avisa «Não sai com a arma vestida»). Lo calcula el
     * servidor con lo que lleva de verdad (v1.303).
     */
    val armaNoSirve: Boolean = false,
    /**
     * La opción de «Habilidades com custo» que la deja salir (`opcaoDasTransclasses`: «frenesi», «rapto», «taro»…; vacío = ninguna): la
     * habilidad solo sale con esa opción encendida en la pestaña Apoyo del bot ([HabilidadesDeCosto]; v1.303).
     */
    val opcionDeCosto: String = "",
    /** Campo del Sabio (`campoDoSabio`: «elemental» o «terreno»): en el apoyo va «contra MVP», no «mantener» (v1.303). */
    val campoDelSabio: String = "",
    /** Sigilo (`furtividade`): en el apoyo va «solo entre objetivos», no «mantener» (v1.303). */
    val sigilo: Boolean = false,
) {
    /** ¿Sale con [arma]? (sin lista del servidor, sí). */
    fun saleCon(arma: String): Boolean = armas.isEmpty() || arma in armas
    /**
     * Igual, pero si la app no sabe qué arma lleva («Unknown» o vacío) no la descarta. Si el servidor dice que no sale con la que lleva
     * puesta ([armaNoSirve]), no sale (v1.303).
     */
    fun saleConArmaConocida(arma: String): Boolean = !armaNoSirve && (arma.isBlank() || arma == "Unknown" || saleCon(arma))
}
/** Un miembro del grupo como lo ve el bot (`grupo.membros`): su id de personaje sirve para darle buffs por nombre. */
data class MiembroDelBot(val personajeId: Long, val nombre: String, val yo: Boolean, val lider: Boolean)
/**
 * Lo que le falta al bot para una habilidad (`status.faltas`: [habilidad, objeto, cantidad, nivel usado, nivel querido]):
 * sin el objeto no la usa, o la usa a un nivel menor que no lo gasta.
 */
data class FaltaDelBot(val skillId: Int, val itemId: Int, val cantidad: Int, val nivelUsado: Int? = null, val nivelQuerido: Int? = null)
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
    /** El grupo según el bot (null = no vino en este mensaje). */
    val grupo: List<MiembroDelBot>? = null,
    /** Lo que le falta para sus habilidades (null = no vino; vacío = no falta nada). */
    val faltas: List<FaltaDelBot>? = null,
    /** Avisos del servidor al guardar una config que sí aceptó. */
    val avisos: List<String> = emptyList(),
    /** Topes del servidor (`capacidades.limites`): skillsNaListaGeral, skillsPorMonstro, skillsDeSuporte, pocoesPorLista. */
    val limites: Map<String, Int>? = null,
    /**
     * `capacidades.farmarPorConta` (nota 1.1.6): el servidor ofrece «Farmar por conta própria» en el grupo (`modoNoGrupo`). Null = no vino
     * el campo (el cliente del juego esconde el selector).
     */
    val farmarPorConta: Boolean? = null,
    /**
     * `consumiveis.asa.vip` del mensaje (v1.228; no es la config): la cuenta tiene VIP y el bot usa la Asa de Mosca sola
     * ([EditarConfig.asaAutomatica]). Sin VIP, el menú del juego dice «Só funciona com VIP». Null = no vino el campo.
     */
    val asaVip: Boolean? = null,
) {
    /** Una línea para la pantalla: «Atacando Lunático», «Buscando objetivo»… */
    fun frase(): String {
        if (ligado == false) return "Bot apagado"
        val e = when (estado) {
            null -> situacion ?: "Bot encendido"
            "atacando" -> "Atacando"
            "procurando-alvo", "procurando" -> "Buscando objetivo"
            "sem-alvo-valido" -> "Sin objetivo válido"
            "sem-acao-viavel" -> "Sin ataque posible (falta SP o munición)"
            "sem-sp-para-habilidade" -> "Sin SP para la habilidad"
            "habilidade-em-recarga" -> "Habilidad en recarga"
            "alvo-imune" -> "Objetivo inmune a su ataque"
            "sem-municao-compativel" -> "Sin munición que hiera al objetivo"
            "curando" -> "Curando"
            "mantendo-buffs" -> "Renovando buffs"
            "apoiando" -> "Apoyando al grupo"
            "seguindo-lider" -> "Siguiendo al líder"
            "patrulhando" -> "Recorriendo el mapa"
            "recuperando-hp" -> "Tomando poción de HP"
            "recuperando-sp" -> "Tomando poción de SP"
            "caca-desligada" -> "Caza apagada en la config"
            "alvo-inalcancavel" -> "Objetivo fuera de alcance"
            "mapa-sem-bot" -> "Ciudad: aquí no hay bot"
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
                    fun textos(o: JSONObject, k: String) = o.optJSONArray(k)?.let { l -> (0 until l.length()).map { i -> l.optString(i) }.filter { t -> t.isNotBlank() && t != "null" } } ?: emptyList()
                    fun texto(o: JSONObject, k: String) = o.optString(k).takeIf { t -> t != "null" && !o.isNull(k) } ?: ""
                    (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
                        SkillDelBot(it.optInt("skillId"), it.optString("chave"), it.optString("nome"), it.optInt("aprendido"), it.optBoolean("aceita"),
                            it.optString("suporte").takeIf { s -> s != "null" } ?: "", it.optBoolean("alcancaGrupo") || it.optBoolean("soGrupo"), it.optBoolean("soGrupo"),
                            textos(it, "armas"), texto(it, "soContra"), texto(it, "opcional"), textos(it, "comboPede"), texto(it, "pedeStatus"),
                            it.optBoolean("apresentacao"), it.optBoolean("escolheDestinatario"), it.optBoolean("armaNaoServe"),
                            texto(it, "opcaoDasTransclasses"), texto(it, "campoDoSabio"), it.optBoolean("furtividade"))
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
                grupo = j.optJSONObject("grupo")?.let { g ->
                    val a = g.optJSONArray("membros") ?: JSONArray()
                    (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { m ->
                        val id = m.optLong("personagemId", 0).takeIf { it > 0 } ?: return@mapNotNull null
                        MiembroDelBot(id, m.optString("nome").takeIf { it != "null" } ?: "", m.optBoolean("eu"), m.optBoolean("lider"))
                    }
                },
                faltas = status?.optJSONArray("faltas")?.let { a ->
                    (0 until a.length()).mapNotNull { a.optJSONArray(it) }.mapNotNull { f ->
                        val skill = f.optInt(0, 0).takeIf { it > 0 } ?: return@mapNotNull null
                        val usado = f.optInt(3, 0); val querido = f.optInt(4, 0)
                        FaltaDelBot(skill, f.optInt(1, 0), f.optInt(2, 0), usado.takeIf { f.length() >= 5 && it in 1 until querido }, querido.takeIf { f.length() >= 5 && usado in 1 until it })
                    }
                },
                avisos = j.optJSONArray("avisos")?.let { a -> (0 until a.length()).map { problema(a.get(it)) }.filter { it.isNotBlank() } } ?: emptyList(),
                limites = j.optJSONObject("capacidades")?.optJSONObject("limites")?.let { l -> l.keys().asSequence().filter { k -> l.opt(k) is Number }.associateWith { k -> l.optInt(k) } },
                farmarPorConta = j.optJSONObject("capacidades")?.takeIf { it.has("farmarPorConta") }?.optBoolean("farmarPorConta"),
                asaVip = j.optJSONObject("consumiveis")?.optJSONObject("asa")?.takeIf { it.has("vip") }?.optBoolean("vip"),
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

    /**
     * [compacta] justo después de [normal] en la lista [cual] (v1.220): el bot toma solo las 6 primeras y bebe la primera que tenga,
     * así que la Compacta comprada entra en la lista y se bebe cuando se acaba la normal (que pesa más). Sin [normal], las dos al
     * principio.
     */
    fun conPocion(c: JSONObject, cual: String, normal: Int, compacta: Int): JSONObject {
        val (act, abajoDe) = pocionesDe(c, cual)
        val i = act.indexOf(normal)
        val nueva = if (i < 0) listOf(normal, compacta) + act else act.take(i + 1) + compacta + act.drop(i + 1)
        return pociones(c, cual, nueva.distinct(), abajoDe)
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

    /**
     * «No grupo» (pestaña Postura del bot, nota 1.1.6): [farmar] = «Farmar por conta própria» (caza una zona del mapa solo suya, en el canal
     * del líder, y la EXP del grupo sigue repartida); si no, «Seguir o líder», la de fábrica. El juego la vuelve a «Seguir» cada vez que
     * el personaje entra a un grupo.
     */
    fun modoNoGrupo(c: JSONObject, farmar: Boolean): JSONObject = copiar(c).put("modoNoGrupo", if (farmar) FARMAR else SEGUIR)

    /** Lo que tiene puesto: sin el campo vale «seguir». */
    fun modoNoGrupoDe(c: JSONObject): String = c.optString("modoNoGrupo").ifBlank { SEGUIR }

    const val SEGUIR = "seguir"
    const val FARMAR = "farmar"

    /**
     * La Asa de Mosca automática del bot (v1.228): los gatillos encendidos, como los lee el menú del juego (`consumiveis.asa` de la config).
     * Con `ligada` apagada (o sin el campo, de fábrica), ninguno vale, aunque traigan número. [sinMonstruoSeg]: sin monstruos tantos
     * segundos (de fábrica, 10); [rodeadoPor]: con tantos monstruos alrededor; [vidaBajo]: con la vida bajo ese %; [alVerMvp]: al ver un MVP.
     * El bot la usa sola solo con VIP ([EstadoBot.asaVip]).
     */
    data class AsaAutomatica(val sinMonstruoSeg: Int = 0, val rodeadoPor: Int = 0, val vidaBajo: Int = 0, val alVerMvp: Boolean = false) {
        val encendida: Boolean get() = sinMonstruoSeg > 0 || rodeadoPor > 0 || vidaBajo > 0 || alVerMvp

        /** «sin monstruos 10 s, rodeado por 3, vida bajo 30 %, al ver un MVP» (solo los encendidos). */
        fun texto(): String = listOfNotNull(
            sinMonstruoSeg.takeIf { it > 0 }?.let { "sin monstruos $it s" }, rodeadoPor.takeIf { it > 0 }?.let { "rodeado por $it" },
            vidaBajo.takeIf { it > 0 }?.let { "vida bajo $it %" }, "al ver un MVP".takeIf { alVerMvp },
        ).joinToString(", ")
    }

    fun asaAutomatica(c: JSONObject): AsaAutomatica {
        val a = c.optJSONObject("consumiveis")?.optJSONObject("asa") ?: return AsaAutomatica()
        if (!a.optBoolean("ligada", false)) return AsaAutomatica()
        // Como `lerConsumiveis` del cliente: sin el campo, lo de fábrica (10 s sin monstruos; lo demás, 0).
        fun n(k: String, fabrica: Int = 0) = (if (a.opt(k) is Number) a.optInt(k) else fabrica).coerceAtLeast(0)
        return AsaAutomatica(n("semAlvoPorSegundos", 10), n("cercadoPor"), n("hpAbaixoDe"), a.optBoolean("aoVerMvp", false))
    }

    /**
     * «Copiar caçada do líder» (pestaña Caçada del bot, nota 1.1.3; v1.228): con el líder en el mapa, el bot ataca la lista del líder y no la
     * suya. Apagada de fábrica.
     */
    fun copiaLaCazaDelLider(c: JSONObject): Boolean = c.optBoolean("copiarCacaDoLider", false)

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
    /** Ataques que el jugador apagó en «Por habilidad» del bot (`skills.porSkill[id].ativa = false`): el bot los salta. */
    fun skillsApagadas(c: JSONObject): Set<Int> = c.optJSONObject("skills")?.optJSONObject("porSkill")?.let { ps ->
        ps.keys().asSequence().filter { k -> ps.optJSONObject(k)?.let { it.has("ativa") && !it.optBoolean("ativa", true) } == true }.mapNotNull { it.toIntOrNull() }.toSet()
    } ?: emptySet()

    fun evitadosDe(c: JSONObject): List<Int> = c.optJSONArray("especiesVetadas")?.let { a -> (0 until a.length()).map { a.optInt(it) } } ?: emptyList()
}

/** Aprendizaje por sesión: solo elimina la entrada exacta que rechazó el servidor. */
class RechazosConfig {
    private val apoyos = linkedSetOf<Int>()
    /** Apoyos cuyo destino «grupo» rechazó el servidor: van al propio personaje («eu»). */
    private val soloEu = linkedSetOf<Int>()
    private var ultima: String? = null
    /**
     * Las reglas del ataque que el servidor no aceptó (v1.337): [CONDICIONES], [GUARDAR_SP] o [NIVEL_FIJO]. La app las escribe como el
     * cliente del juego, pero si el servidor rechaza la config por una de ellas no se queda con la config vieja: esa regla no se manda
     * más en esta sesión y lo demás se guarda.
     */
    private val reglas = linkedSetOf<String>()
    val reglasRechazadas: Set<String> get() = reglas.toSet()

    fun aprenderReglas(problemas: List<String>): List<String> {
        val nuevas = ArrayList<String>()
        for (problema in problemas) {
            val regla = when {
                problema.contains("condicoes", true) || problema.contains("inimigos", true) -> CONDICIONES
                problema.contains("guardarSp", true) -> GUARDAR_SP
                Regex("""skills\.(geral|porMonstro).*n[ií]vel""", RegexOption.IGNORE_CASE).containsMatchIn(problema) -> NIVEL_FIJO
                else -> null
            } ?: continue
            if (reglas.add(regla)) nuevas += regla
        }
        return nuevas
    }

    /**
     * Lo que el servidor guardó sin que nadie lo rechazara (v1.337): si la config [enviada] llevaba una de las reglas del ataque y la
     * [guardada] volvió sin ninguna, esa regla tampoco sirve en este servidor. Se aprende igual que un rechazo: sin la condición, el
     * golpe de área saldría siempre.
     */
    fun aprenderLoQueNoGuardo(enviada: JSONObject, guardada: JSONObject): List<String> {
        fun condiciones(c: JSONObject) = c.optJSONObject("skills")?.optJSONObject("porSkill")?.let { ps -> ps.keys().asSequence().any { k ->
            ps.optJSONObject(k)?.optJSONObject("condicoes")?.let { it.has(ConfigDeRol.ENEMIGOS_MIN) || it.has(ConfigDeRol.ENEMIGOS_MAX) } == true } } == true
        fun nivelFijo(c: JSONObject) = c.optJSONObject("skills")?.optJSONObject("porMonstro")?.let { por -> por.keys().asSequence().any { k ->
            por.optJSONObject(k)?.optJSONArray("lista")?.let { l -> (0 until l.length()).any { l.optJSONObject(it)?.opt("nivel") is Number } } == true } } == true
        val nuevas = ArrayList<String>()
        if (condiciones(enviada) && !condiciones(guardada) && reglas.add(CONDICIONES)) nuevas += CONDICIONES
        if (ConfigDeRol.guardaSp(enviada) && !ConfigDeRol.guardaSp(guardada) && reglas.add(GUARDAR_SP)) nuevas += GUARDAR_SP
        if (nivelFijo(enviada) && !nivelFijo(guardada) && reglas.add(NIVEL_FIJO)) nuevas += NIVEL_FIJO
        return nuevas
    }

    private fun sinReglasRechazadas(n: JSONObject): JSONObject {
        val skills = n.optJSONObject("skills")
        if (CONDICIONES in reglas) skills?.optJSONObject("porSkill")?.let { ps ->
            // Las que salían solo con 2 o más enemigos (los golpes de área que acompañan a otra): sin la condición saldrían siempre, así
            // que se quitan de las listas por monstruo donde hay otra habilidad.
            val deArea = ps.keys().asSequence().filter { k -> (ps.optJSONObject(k)?.optJSONObject("condicoes")?.optInt(ConfigDeRol.ENEMIGOS_MIN, 0) ?: 0) >= 2 }
                .mapNotNull { it.toIntOrNull() }.toSet()
            ps.keys().asSequence().toList().forEach { k -> ps.optJSONObject(k)?.let { regla ->
                regla.optJSONObject("condicoes")?.let { cond ->
                    cond.remove(ConfigDeRol.ENEMIGOS_MIN); cond.remove(ConfigDeRol.ENEMIGOS_MAX)
                    if (cond.length() == 0) regla.remove("condicoes")
                }
            } }
            if (deArea.isNotEmpty()) skills.optJSONObject("porMonstro")?.let { por ->
                por.keys().asSequence().toList().forEach { k -> por.optJSONObject(k)?.let { m ->
                    val l = m.optJSONArray("lista") ?: return@let
                    val queda = (0 until l.length()).map { l.opt(it) }.filter { (it as? JSONObject)?.optInt("skillId") !in deArea }
                    if (queda.isNotEmpty() && queda.size < l.length()) m.put("lista", JSONArray(queda))
                } }
            }
        }
        if (GUARDAR_SP in reglas) n.optJSONObject("guardarSp")?.put("ligado", false)
        if (NIVEL_FIJO in reglas) skills?.optJSONObject("porMonstro")?.let { por ->
            por.keys().asSequence().toList().forEach { k -> por.optJSONObject(k)?.optJSONArray("lista")?.let { l ->
                for (i in 0 until l.length()) l.optJSONObject(i)?.takeIf { it.opt("nivel") is Number }?.put("nivel", "aprendido")
            } }
        }
        return n
    }

    fun limpiar(c: JSONObject): JSONObject {
        val n = sinReglasRechazadas(EditarConfig.copiar(c))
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

    companion object {
        const val CONDICIONES = "con cuántos enemigos sale cada habilidad"
        const val GUARDAR_SP = "«Guardar SP» para los apoyos"
        const val NIVEL_FIJO = "el nivel fijo de las habilidades"
    }
}
