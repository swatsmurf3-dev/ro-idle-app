package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * La Torre sem Fim (juego, 11-dic-2026; app v1.222, Angel: «4»): 50 pisos en grupo de exactamente 4, de nivel 50 o más y de 4 líneas de
 * clase distintas. Las entradas gratis van por semana desde la 1.1.18 (16-dic): **2 gratis por semana** por personaje, que vuelven el lunes
 * a las 00:00 de Brasilia (en la 1.1.16 fueron 1 por día). Lo dice la ventana en `regras.limite` ([Janela.diaria], v1.293, como el
 * cliente). Con la entrada gratis siempre se empieza en el piso 1. La app hace sola una subida por período (el día o la semana) con tus 4
 * personajes y después reclama los premios; por semana, la segunda gratis queda para ti. **Nunca paga**: ni tickets (RO Cash), ni la
 * entrada por zeny (35 millones), ni niveles de amenaza, ni saltos de piso.
 *
 * Protocolo (RAGIDLE_TORRE, CZ 4130 / ZC 4131, JSON v1; `lerMensagemDaTorre` y `pedidoDe*` del cliente):
 * - pedidos: `abrir`, `iniciar {nivel, andarInicial}` (solo el líder), `responder {aceita, pagaCom}` (con las entradas por día, con cuál
 *   paga: la app, siempre `gratis`), `sair`, `torre-resgatar-todos` y
 *   `torre-resgatar-bau {andar}` (el cliente también tiene `escolher`, `entrar` y `torre-resgatar {andar}`, que la app no usa);
 * - respuestas, por `tipo`: `janela` (la ventana: los 4, por qué no puede cada uno, el grupo, los lugares y los premios),
 *   `confirmacao` (cada uno acepta en 30 s y nadie paga hasta que aceptan todos), `corrida` (la subida en curso), `aviso`,
 *   `resumo` (el final), `fechar`, `torre-resgate` y `tv-vagas` / `tv-recusa` (los lugares de la hora pico);
 * - el viaje al Guardião da Torre (Alberta) va por RAGIDLE_CACA_ACAO (4058): `{acao:"torre", passo:"ir"}` y, al cargar el mapa (hasta
 *   30 s después), `{acao:"torre", passo:"chegou"}`.
 *
 * Adentro: quien cae se queda caído hasta que lo levanten o termine el piso (no se vuelve al punto de guardado); no hay teletransporte,
 * Asa de Mosca ni Dormir; el grupo queda trabado. Al morir el último monstruo, en 5 s el grupo sube solo. 20 min por piso (1.2.0; eran 12; si se
 * acaban, el piso empieza de nuevo: [PISO_MS]) y 1 h 30 min para toda la subida (1.2.0; antes 1 h, y antes de la 1.1.16, 4 h). Si se cae la
 * conexión, al volver aparece en el piso del grupo.
 */
object Torre {
    const val CZ = 4130
    const val ZC = 4131
    /** El nivel de amenaza gratis (los demás cobran de 15 a 100 millones de zeny por jugador y no se devuelven). */
    const val NIVEL_GRATIS = 0
    /** La entrada gratis siempre empieza en el piso 1 (saltar pisos pide ticket y zeny). */
    const val PISO_INICIAL = 1
    const val NIVEL_MINIMO = 50
    const val MIEMBROS = 4
    /** La ciudad del Guardião da Torre: ahí tienen que estar los 4. */
    const val CIUDAD = "alberta"
    /** Los hitos con premio (la primera vez, para siempre) y los pisos del Baú do Topo (cada semana). */
    val HITOS = listOf(5, 10, 15, 20, 25, 30, 35, 40, 45, 50)
    val BAUS = listOf(30, 40, 50)
    /**
     * Lo más que dura una subida (1.2.0: «a subida inteira pode durar 1h30»; antes 1 h, y antes de la 1.1.16, 4 h): no se empieza si el
     * Server Save cae antes de que termine.
     */
    const val DURACION_MAXIMA_MS = 5_400_000L
    /** Lo que dura cada piso (1.2.0: 20 min; eran 12). Si se acaba, el piso empieza de nuevo. */
    const val PISO_MS = 20 * 60_000L
    /**
     * Cuánto se queda en un mismo piso antes de salir (v1.293): dos intentos enteros y 5 min de margen, 45 min. Antes eran 30 min, que con
     * los pisos de 12 min eran dos intentos y medio; con los de 20, la app salía a mitad del segundo.
     */
    const val PISO_TRABADO_MS = 2 * PISO_MS + 5 * 60_000L
    /**
     * La ventana del Server Save en UTC, si el servidor no manda otra en `regras.serverSave`: la entrada cierra de 07:30 a 09:00 de Brasilia
     * (1.2.0, como `janela-do-server-save` del cliente; antes, desde la 1.1.17, de 08:00 a 09:00, y antes de 05:00 a 09:00).
     */
    val SERVER_SAVE = "10:30" to "12:00"
    /** Brasilia: UTC−3 todo el año (sin horario de verano desde 2019). */
    private const val BRASILIA_MS = -3 * 3_600_000L
    private const val DIA_MS = 86_400_000L

    // ── Los pedidos ─────────────────────────────────────────────────────────────────────────────

    fun abrir(): ByteArray = pedido("abrir")
    /** Siempre nivel 0 y piso 1: la subida gratis. La app no tiene otra forma de iniciar. */
    fun iniciar(): ByteArray = pedido("iniciar") { put("nivel", NIVEL_GRATIS).put("andarInicial", PISO_INICIAL) }
    /** [pagaCom]: con las entradas por día, con cuál entra (como el cliente, solo al aceptar). La app solo manda `gratis`. */
    fun responder(aceita: Boolean, pagaCom: String? = null): ByteArray = pedido("responder") {
        put("aceita", aceita); if (aceita && pagaCom != null) put("pagaCom", pagaCom)
    }
    fun sair(): ByteArray = pedido("sair")
    fun resgatarTodos(): ByteArray = pedido("torre-resgatar-todos")
    fun resgatarBau(piso: Int): ByteArray = pedido("torre-resgatar-bau") { put("andar", piso) }
    private fun pedido(acao: String, mas: JSONObject.() -> Unit = {}): ByteArray =
        Armar.json(CZ, JSONObject().put("v", 1).put("acao", acao).apply(mas).toString())
    /** El viaje al Guardião (RAGIDLE_CACA_ACAO, como el botón «Viajar» de la pestaña Instâncias): `ir` y, al cargar el mapa, `chegou`. */
    fun viaje(passo: String): ByteArray = Armar.czCacaAcao(JSONObject().put("acao", "torre").put("passo", passo).toString())

    /**
     * Del piso 1 al 25 el mapa es `1@tower` y del 26 al 50 `2@tower` (el nombre crudo, con su «@»). Como `ehAndarDaTorre` del cliente
     * (v1.322): también con lo que siga a otra «@» o con `.rsw`; antes `1@tower@…` no contaba como la Torre (se cancelaba la subida o se
     * daba por terminada adentro).
     */
    fun esMapaDeLaTorre(mapa: String): Boolean = MAPA_DE_PISO.containsMatchIn(mapa.trim())
    private val MAPA_DE_PISO = Regex("^[12]@tower(?:@|\\.gat$|\\.rsw$|$)", RegexOption.IGNORE_CASE)

    // ── Las líneas de clase («Uma classe por grupo») ─────────────────────────────────────────────

    /** Como `PPe` del cliente: cada grupo es una línea; la primera, su id (la transclase, el montado y el bebé repiten). */
    private val LINEAS: Map<Int, Int> = listOf(
        listOf(0, 4001, 4023), listOf(1, 4002, 4024), listOf(2, 4003, 4025), listOf(3, 4004, 4026), listOf(4, 4005, 4027),
        listOf(5, 4006, 4028), listOf(6, 4007, 4029), listOf(7, 13, 4008, 4014, 4030, 4036), listOf(8, 4009, 4031),
        listOf(9, 4010, 4032), listOf(10, 4011, 4033), listOf(11, 4012, 4034), listOf(12, 4013, 4035),
        listOf(14, 21, 4015, 4022, 4037, 4044), listOf(15, 4016, 4038), listOf(16, 4017, 4039), listOf(17, 4018, 4040),
        listOf(18, 4019, 4041), listOf(19, 4020, 4042), listOf(20, 4021, 4043), listOf(23, 4045), listOf(24), listOf(25),
        listOf(4046), listOf(4047, 4048), listOf(4049),
    ).flatMap { g -> g.map { it to g[0] } }.toMap()

    /** La línea de [clase] como la cuenta la Torre (`linhaDaClasse` del cliente); null si no es una clase. */
    fun linea(clase: Int?): Int? = if (clase == null || clase < 0) null else LINEAS[clase] ?: clase

    // ── La hora ─────────────────────────────────────────────────────────────────────────────────

    /** La semana de la entrada gratis, si va por semana: cambia el lunes a las 00:00 de Brasilia (el 1-ene-1970 fue jueves). */
    fun semana(ahoraMs: Long): Long = Math.floorDiv(Math.floorDiv(ahoraMs + BRASILIA_MS, DIA_MS) + 3, 7L)

    /** El día de la entrada gratis (1.1.16): cambia a las 00:00 de Brasilia. */
    fun dia(ahoraMs: Long): Long = Math.floorDiv(ahoraMs + BRASILIA_MS, DIA_MS)

    /**
     * El período de la entrada gratis: el día ([dia]) o, si va por semana, la semana ([semana]). No se confunden: el día va por los 20.000 y
     * la semana por los 3.000 (la app guarda el último hecho sin decir cuál era).
     */
    fun periodo(ahoraMs: Long, diaria: Boolean): Long = if (diaria) dia(ahoraMs) else semana(ahoraMs)

    /** «de hoy» o «de esta semana». */
    fun delPeriodo(diaria: Boolean): String = if (diaria) "de hoy" else "de esta semana"

    /** Cuándo vuelve la entrada gratis. */
    fun vuelve(diaria: Boolean): String = if (diaria) "a medianoche" else "el lunes"

    /** Minutos desde las 00:00 de «HH:MM» (`horaUtc` del cliente); null si no vale. */
    fun minutos(hhmm: String?): Int? {
        val m = Regex("^(\\d{1,2}):(\\d{2})$").find(hhmm?.trim() ?: return null) ?: return null
        val h = m.groupValues[1].toInt(); val mi = m.groupValues[2].toInt()
        return if (h > 23 || mi > 59) null else h * 60 + mi
    }

    private fun hora(min: Int): String = Math.floorMod(min, 1440).let { "%02d:%02d".format(it / 60, it % 60) }

    /** «HH:MM» como `horaUtc` del cliente («2:00» → «02:00»); null si no vale. */
    private fun horaUtc(hhmm: String?): String? = minutos(hhmm)?.let { hora(it) }

    /**
     * Por qué no se empieza a esta hora (null = se puede). En la ventana del Server Save ([SERVER_SAVE], o la que mande el servidor) no se
     * entra, y una subida dura hasta 1 h 30 min: tampoco se empieza en ese rato de antes (07:30–09:00 de Brasilia: no se empieza de 06:00 a
     * 09:00).
     */
    fun motivoDeHora(ahoraMs: Long, serverSave: Pair<String, String>? = null): String? {
        val ini = minutos(serverSave?.first) ?: minutos(SERVER_SAVE.first)!!
        val fin = minutos(serverSave?.second) ?: minutos(SERVER_SAVE.second)!!
        val desde = Math.floorMod(ini - (DURACION_MAXIMA_MS / 60_000L).toInt(), 1440)
        val ahora = Math.floorMod(Math.floorDiv(ahoraMs, 60_000L), 1440L).toInt()
        val dentro = if (desde <= fin) ahora in desde until fin else ahora >= desde || ahora < fin
        if (!dentro) return null
        val brasilia = -180
        return "de ${hora(desde + brasilia)} a ${hora(fin + brasilia)} (Brasilia) no empiezo la Torre: a las ${hora(ini + brasilia)} se cierra " +
            "la entrada por el Server Save y una subida dura hasta ${horasYMinutos(DURACION_MAXIMA_MS)}"
    }

    /** «1 h», «1 h 30 min» o «45 min». */
    fun horasYMinutos(ms: Long): String {
        val min = ms / 60_000L; val h = min / 60; val m = min % 60
        return when { h == 0L -> "$m min"; m == 0L -> "$h h"; else -> "$h h $m min" }
    }

    // ── Lo que contesta el servidor ─────────────────────────────────────────────────────────────

    sealed interface Mensaje

    data class Miembro(
        val personajeId: Long, val nombre: String, val claseId: Int?, val nivel: Int, val lider: Boolean,
        /** Le queda la entrada gratis de hoy (o de esta semana, si van por semana). */
        val gratis: Boolean,
        /** El piso más alto que alcanzó hoy (o esta semana). */
        val pisoDeLaSemana: Int,
        /** Por qué no puede entrar (`fora-do-mapa`, `offline`, `nivel-baixo`, `sem-entrada`…); vacío = puede. */
        val motivos: List<String>,
    )

    data class Vagas(val libres: Int, val total: Int, val pico: Boolean, val unaPorCuenta: Boolean, val cuentaSubioEnElPico: Boolean, val finDelPico: String?)

    /** Los premios: [recordeVida] (el piso más alto de siempre) y lo reclamado, en máscaras de bits sobre [HITOS] y [BAUS]. */
    data class Trilha(val recordeVida: Int, val resgatados: Int, val bauGanados: Int, val bauResgatados: Int) {
        /** Los hitos alcanzados sin reclamar (`degrausPendentes` del cliente). */
        val hitosPendientes: List<Int> get() = HITOS.filterIndexed { i, h -> resgatados and (1 shl i) == 0 && recordeVida >= h }
        /** Los Baús do Topo de esta semana ganados sin reclamar (`bausPendentes` del cliente). */
        val bausPendientes: List<Int> get() = BAUS.filterIndexed { i, _ -> bauResgatados and (1 shl i) == 0 && bauGanados and (1 shl i) != 0 }
    }

    data class Janela(
        /** `desligada`, `admins` («Em teste: só administradores») o `todos`. */
        val modo: String,
        val miembros: List<Miembro>,
        val motivosDelGrupo: List<String>,
        val corridaEnCurso: Boolean,
        val pisoDeLaCorrida: Int?,
        val vagas: Vagas?,
        /** La ventana del Server Save (UTC, «HH:MM») si el servidor la mandó. */
        val serverSave: Pair<String, String>?,
        val nivelMinimo: Int?,
        /** Los personajes de una misma línea, según el servidor (cada grupo, sus `personagemId`). */
        val clasesRepetidas: List<Set<Long>>,
        val trilha: Trilha?,
        /**
         * Si las entradas gratis son por día o por semana. Como `definirOPeriodoDaTorre` del cliente (v1.293): `regras.limite` «semana» es
         * por semana (la 1.1.18) y otro, por día. Sin `limite`, `gratisPorDia` (la 1.1.16) es por día y `gratisPorSemana` (antes), por
         * semana; null si el servidor no lo dice.
         */
        val diaria: Boolean? = null,
    ) : Mensaje

    data class Confirmacion(
        val nivel: Int, val pisoInicial: Int,
        /** Lo que dice el servidor, crudo: `gratis`, `ticket` o, por día, `zeny` (null si no vino o, por día, si todavía no se eligió). */
        val pagaCon: String?,
        /** La tasa que paga cada uno (la del nivel de amenaza): con nivel 0, nada. */
        val zeny: Long, val plazoMs: Long, val aceptaron: Set<Long>, val miembros: List<Pair<Long, String>>,
        /** Con las entradas por día (1.1.16): trae con qué puede entrar cada uno ([opciones]) y se acepta diciendo con cuál. */
        val diaria: Boolean = false,
        val opciones: List<Opcion> = emptyList(),
    ) : Mensaje

    /** Una forma de entrar del día (`lerOpcaoDeEntrada` del cliente): [com] `gratis`, `ticket` o `zeny`; [total], lo que cuesta en zeny. */
    data class Opcion(val com: String, val disponible: Boolean, val total: Long)

    data class Corrida(
        /** `andar`, `subindo`, `recomecando`, `vitoria` o `fim`. */
        val fase: String, val piso: Int, val nivel: Int, val vivos: Int, val total: Int,
        val restanteDelPisoMs: Long, val restanteDeLaSubidaMs: Long,
        /** Cada uno: `vivo`, `caido` o `fora`. */
        val estados: Map<String, String>,
    ) : Mensaje

    data class Resumen(
        /** `vitoria`, `tempo`, `abandono` o `queda`. */
        val motivo: String, val pisoMaximo: Int, val duracionMs: Long, val mvps: Int, val titulos: List<String>, val record: Boolean,
    ) : Mensaje

    data class Rescate(
        /** [entregados]: los hitos que entregó; [baus]: los Baús do Topo; [faltaron]: los hitos que quedaron. */
        val ok: Boolean, val entregados: List<Int>, val baus: List<Int>, val faltaron: List<Int>,
        /** `mochila-cheia`, `nao-liberado`, `ja-resgatado` o `fechada`. */
        val motivo: String?, val espaciosQueFaltan: Int, val trilha: Trilha?,
    ) : Mensaje

    data class Aviso(val texto: String) : Mensaje
    data class BauGanado(val piso: Int) : Mensaje
    /** `tv-recusa`: no hay lugar (`cheia`) o la cuenta ya empezó una en la hora pico (`conta`). */
    data class Recusa(val motivo: String) : Mensaje
    object Fechar : Mensaje

    /** El mensaje del servidor (`lerMensagemDaTorre`): null si no vale o no le importa a la app (`escolha`, `tv-vagas`, `tg-*`). */
    fun leer(texto: String): Mensaje? {
        val o = try { JSONObject(texto) } catch (e: Exception) { return null }
        if (o.opt("v") != 1 || o.opt("tipo") !is String) return null
        return when (o.getString("tipo")) {
            "janela" -> leerJanela(o)
            "confirmacao" -> leerConfirmacion(o)
            // Sin `fase` es solo el conteo de vivos (`corrida-vivos`): no hace falta.
            "corrida" -> if (!o.has("fase") && o.has("vivos")) null else leerCorrida(o)
            "aviso" -> o.optString("texto").trim().takeIf { it.isNotEmpty() && !o.isNull("texto") }?.let { Aviso(it) }
            "torre-bau-ganho" -> entero(o.opt("andar")).takeIf { it in BAUS }?.let { BauGanado(it) }
            "resumo" -> leerResumen(o)
            "fechar" -> Fechar
            "torre-resgate" -> leerRescate(o)
            "tv-recusa" -> Recusa(o.optString("motivo").trim())
            else -> null
        }
    }

    /** `inteiro$5` del cliente: un número (o texto con número), sin decimales, nunca menos de [min]. */
    private fun entero(v: Any?, min: Int = 0): Int {
        val d = when (v) { is Number -> v.toDouble(); is String -> v.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull() ?: Double.NaN; else -> Double.NaN }
        return if (d.isFinite()) maxOf(min.toDouble(), Math.floor(d)).coerceAtMost(Int.MAX_VALUE.toDouble()).toInt() else min
    }

    private fun largo(v: Any?, min: Long = 0): Long {
        val d = when (v) { is Number -> v.toDouble(); is String -> v.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull() ?: Double.NaN; else -> Double.NaN }
        return if (d.isFinite()) maxOf(min.toDouble(), Math.floor(d)).coerceAtMost(Long.MAX_VALUE.toDouble()).toLong() else min
    }

    /** `inteiroOuNulo` del cliente. */
    private fun enteroONulo(v: Any?, min: Int = 0): Int? {
        if (v == null || v == JSONObject.NULL || v == "") return null
        val d = when (v) { is Number -> v.toDouble(); is String -> v.trim().toDoubleOrNull() ?: Double.NaN; else -> Double.NaN }
        return if (d.isFinite()) maxOf(min.toDouble(), Math.floor(d)).coerceAtMost(Int.MAX_VALUE.toDouble()).toInt() else null
    }

    private fun lista(a: Any?): List<Any?> = (a as? JSONArray)?.let { x -> (0 until x.length()).map { x.opt(it) } } ?: emptyList()

    /** `codigos` del cliente: textos no vacíos, sin repetir. */
    private fun codigos(a: Any?): List<String> = lista(a).filterIsInstance<String>().filter { it.isNotEmpty() }.distinct()

    private fun leerMiembro(o: JSONObject): Miembro = Miembro(
        personajeId = largo(o.opt("personagemId")), nombre = o.optString("nome").takeUnless { o.isNull("nome") } ?: "",
        claseId = enteroONulo(o.opt("classeId"), -1), nivel = entero(o.opt("nivel")), lider = o.opt("lider") == true,
        gratis = o.opt("gratisDisponivel") == true, pisoDeLaSemana = entero(o.opt("andarAlcancadoNaSemana")), motivos = codigos(o.opt("motivos")),
    )

    private fun leerTrilha(v: Any?): Trilha? {
        val o = v as? JSONObject ?: return null
        val bau = o.optJSONObject("bau")
        return Trilha(entero(o.opt("recordeVida")), entero(o.opt("resgatados")) and ((1 shl HITOS.size) - 1),
            bau?.let { entero(it.opt("ganhos")) and 7 } ?: 0, bau?.let { entero(it.opt("resgatados")) and 7 } ?: 0)
    }

    private fun leerVagas(v: Any?): Vagas? {
        val o = v as? JSONObject ?: return null
        val total = enteroONulo(o.opt("total")) ?: return null
        if (total < 1) return null
        val libres = enteroONulo(o.opt("livres")) ?: return null
        val pico = o.opt("pico") == true
        val una = pico && o.opt("umaPorConta") == true
        return Vagas(minOf(libres, total), total, pico, una, una && o.opt("contaSubiuNoPico") == true, horaUtc(o.opt("fimPico") as? String))
    }

    private fun leerJanela(o: JSONObject): Janela {
        val regras = o.optJSONObject("regras")
        val save = regras?.optJSONObject("serverSave")?.let { s ->
            val ini = horaUtc(s.opt("inicio") as? String); val fin = horaUtc(s.opt("fim") as? String)
            if (ini != null && fin != null && ini != fin) ini to fin else null
        }
        val repetidas = if (o.opt("umaClassePorGrupo") == true) lista(o.opt("classesRepetidas")).mapNotNull { r ->
            val x = r as? JSONObject ?: return@mapNotNull null
            if (x.opt("linhaId") !is Int) return@mapNotNull null
            lista(x.opt("personagemIds")).mapNotNull { (it as? Number)?.toLong() }.toSet().takeIf { it.size >= 2 }
        } else emptyList()
        return Janela(
            modo = o.optString("modo").takeIf { it in setOf("desligada", "admins", "todos") } ?: "todos",
            miembros = lista(o.opt("membros")).filterIsInstance<JSONObject>().map { leerMiembro(it) },
            motivosDelGrupo = codigos(o.opt("motivosDoGrupo")),
            corridaEnCurso = o.opt("corridaEmAndamento") == true,
            pisoDeLaCorrida = enteroONulo(o.opt("andarDaCorrida"), 1),
            vagas = leerVagas(o.opt("vagas")),
            serverSave = save,
            nivelMinimo = (regras?.opt("nivelMinimo") as? Number)?.toDouble()?.takeIf { it.isFinite() && it >= 1 }?.let { Math.floor(it).toInt() },
            clasesRepetidas = repetidas,
            trilha = leerTrilha(o.opt("trilha")),
            diaria = regras?.let { r -> diaria(r) },
        )
    }

    /**
     * Por día o por semana ([Janela.diaria]). El cliente decide solo con `limite` (sin él, por día); la app, sin `limite`, mira además los
     * campos de la 1.1.16 (`gratisPorDia`) y los de antes (`gratisPorSemana`). Hasta la v1.292 la app no leía `limite`: si el servidor
     * manda `gratisPorDia` con `limite: "semana"`, decía «del día» y al día siguiente subía con la segunda gratis de la semana.
     */
    private fun diaria(r: JSONObject): Boolean? {
        val limite = (r.opt("limite") as? String)?.trim().orEmpty()
        return when {
            limite == "semana" -> false
            limite.isNotEmpty() -> true
            positivo(r.opt("gratisPorDia")) -> true
            positivo(r.opt("gratisPorSemana")) -> false
            else -> null
        }
    }

    /** `positivoOuNulo` del cliente, como sí o no: un número mayor que 0. */
    private fun positivo(v: Any?): Boolean = (v as? Number)?.toDouble()?.let { it.isFinite() && it > 0 } == true

    private fun leerConfirmacion(o: JSONObject): Confirmacion = Confirmacion(
        nivel = entero(o.opt("nivel")), pisoInicial = entero(o.opt("andarInicial"), 1),
        pagaCon = (o.opt("pagaCom") as? String),
        zeny = largo(o.opt("zeny")), plazoMs = largo(o.opt("prazoMs")),
        aceptaron = lista(o.opt("aceitaram")).mapNotNull { v -> (v as? Number)?.toDouble()?.takeIf { it.isFinite() }?.let { maxOf(0.0, Math.floor(it)).toLong() } }.toSet(),
        miembros = lista(o.opt("membros")).filterIsInstance<JSONObject>().map { largo(it.opt("personagemId")) to (it.optString("nome").takeUnless { _ -> it.isNull("nome") } ?: "") },
        // Por día, con las opciones (`entradaDoDiaDaConfirmacao` del cliente): sin repetir, la primera de cada una.
        diaria = o.opt("opcoes") is JSONArray,
        opciones = lista(o.opt("opcoes")).filterIsInstance<JSONObject>().mapNotNull { x ->
            val com = x.opt("com") as? String ?: return@mapNotNull null
            if (com !in setOf("gratis", "ticket", "zeny")) return@mapNotNull null
            val total = enteroONulo(x.opt("total"))?.toLong() ?: (largo(x.opt("entrada")) + largo(x.opt("taxa")) + largo(x.opt("pulo")))
            Opcion(com, x.opt("disponivel") == true, total)
        }.distinctBy { it.com },
    )

    private fun leerCorrida(o: JSONObject): Corrida = Corrida(
        fase = o.optString("fase").takeIf { it in setOf("andar", "subindo", "recomecando", "vitoria", "fim") } ?: "andar",
        piso = entero(o.opt("andar"), 1), nivel = entero(o.opt("nivelDeAmeaca")), vivos = entero(o.opt("vivos")), total = entero(o.opt("total")),
        restanteDelPisoMs = largo(o.opt("restanteDoAndarMs")), restanteDeLaSubidaMs = largo(o.opt("restanteDaTentativaMs")),
        estados = lista(o.opt("membros")).filterIsInstance<JSONObject>().associate { m ->
            (m.optString("nome")) to (m.optString("estado").takeIf { it in setOf("vivo", "caido", "fora") } ?: "vivo")
        },
    )

    private fun leerResumen(o: JSONObject): Resumen = Resumen(
        // Como `umDe` del cliente (1.1.16 sumó `falhas` y `encerrada`); otro, `abandono`.
        motivo = o.optString("motivo").takeIf { it in setOf("vitoria", "tempo", "abandono", "queda", "falhas", "encerrada") } ?: "abandono",
        pisoMaximo = entero(o.opt("andarMaximo")), duracionMs = largo(o.opt("duracaoMs")), mvps = entero(o.opt("mvpsMortos")),
        titulos = lista(o.opt("titulosGanhos")).filterIsInstance<String>().map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        record = o.opt("recordePessoal") == true,
    )

    private fun leerRescate(o: JSONObject): Rescate {
        fun piso(v: Any?): Int = entero(if (v is JSONObject) v.opt("andar") else v)
        fun esBau(v: Any?): Boolean = v is JSONObject && v.opt("bau") == true
        val entregues = lista(o.opt("entregues")).filterIsInstance<JSONObject>()
        return Rescate(
            ok = o.opt("ok") == true,
            entregados = entregues.filter { !esBau(it) }.map { piso(it) }.filter { it in HITOS },
            baus = entregues.filter { esBau(it) }.map { piso(it) }.filter { it in BAUS },
            faltaron = lista(o.opt("faltaram")).filter { !esBau(it) }.map { piso(it) }.filter { it in HITOS },
            motivo = o.optString("motivo").takeIf { it in setOf("mochila-cheia", "nao-liberado", "ja-resgatado", "fechada") },
            espaciosQueFaltan = entero(o.opt("espacosQueFaltam")),
            trilha = leerTrilha(o.opt("trilha")),
        )
    }

    // ── Si se sube ──────────────────────────────────────────────────────────────────────────────

    /**
     * Por qué no se sube. [esperar]: puede cambiar en un rato (alguien todavía no llegó a Alberta, otra confirmación en curso);
     * [periodoHecho]: alguien ya usó su entrada gratis (hasta mañana, o el lunes si van por semana, no hay otra).
     */
    data class Motivo(val texto: String, val esperar: Boolean = false, val periodoHecho: Boolean = false)

    private val MOTIVOS_DEL_GRUPO = mapOf(
        "torre-desligada" to "la Torre está cerrada",
        "sem-grupo" to "no hay grupo",
        "grupo-nao-tem-4" to "el grupo no tiene exactamente 4",
        "corrida-em-andamento" to "el grupo ya tiene una subida en curso",
        "confirmacao-em-andamento" to "hay una confirmación en curso",
    )

    private val MOTIVOS_DEL_MIEMBRO = mapOf(
        "fora-do-mapa" to "no está en Alberta",
        "offline" to "está desconectado",
        "nivel-baixo" to "no llega al nivel 50",
        "sem-zeny" to "le falta zeny para la tasa",
        "em-outra-corrida" to "está en otra subida",
        "classe-repetida" to "su línea de clase ya está en el grupo",
    )

    /** Los motivos de un miembro que dicen que ya no le queda la entrada gratis (hasta mañana, o el lunes). */
    private val SIN_ENTRADA = setOf("sem-entrada", "limite-do-dia")

    fun textoDelMotivo(codigo: String, diaria: Boolean = true): String = when (codigo) {
        "sem-entrada" -> "ya usó la entrada gratis ${delPeriodo(diaria)}"
        "limite-do-dia", "limite-de-tickets" -> "ya usó las entradas ${delPeriodo(diaria)}"
        "nao-alcancou-o-andar" -> "no alcanzó ese piso " + if (diaria) "hoy" else "esta semana"
        else -> MOTIVOS_DEL_MIEMBRO[codigo] ?: "no puede entrar ahora («$codigo»)"
    }

    /** «de 07:30 a 09:00 (Brasilia) no se entra, por el Server Save», con la ventana de [j] o la de siempre. */
    private fun textoDelServerSave(j: Janela): String {
        val (ini, fin) = j.serverSave ?: SERVER_SAVE
        val brasilia = -180
        return "de ${hora(minutos(ini)!! + brasilia)} a ${hora(minutos(fin)!! + brasilia)} (Brasilia) no se entra, por el Server Save"
    }

    /**
     * Por qué el grupo no sube ahora (null = puede), con la ventana [j] que vio [lider]. [nombres]: los 4 de la app, con el líder.
     * [lejos]: todavía no fueron a Alberta (no cuenta que estén fuera del mapa). Exige todo lo de la subida gratis: la Torre abierta
     * a todos, exactamente esos 4 en el grupo y [lider] de líder, a cada uno su entrada gratis, nivel 50, 4 líneas de clase, lugar libre y
     * la hora ([motivoDeHora]). Cualquier motivo que el servidor ponga a un miembro (salvo estar lejos) también para. [diaria]: si la
     * entrada gratis es por día (lo que diga la ventana; si no dice, lo último que se supo).
     */
    fun motivoParaNoSubir(j: Janela, lider: String, nombres: Collection<String>, ahoraMs: Long, lejos: Boolean,
                          diaria: Boolean = j.diaria ?: SubidaDeTorre.diaria): Motivo? {
        when (j.modo) {
            "desligada" -> return Motivo("la Torre está cerrada")
            "admins" -> return Motivo("la Torre está en prueba (solo para administradores)")
        }
        if (j.corridaEnCurso) return Motivo("el grupo ya tiene una subida en curso" + (j.pisoDeLaCorrida?.let { " (piso $it)" } ?: ""))
        // Como el botón del cliente: «so-o-lider-inicia» no cuenta (el líder se revisa aquí).
        j.motivosDelGrupo.filter { it != "so-o-lider-inicia" }.firstOrNull()?.let { c ->
            return Motivo(when (c) {
                "torre-desligada" -> "la Torre está cerrada"
                "janela-do-server-save" -> textoDelServerSave(j)
                else -> MOTIVOS_DEL_GRUPO[c] ?: "el grupo no puede entrar ahora («$c»)"
            }, esperar = c == "confirmacao-em-andamento")
        }
        if (j.miembros.size != MIEMBROS) return Motivo("el grupo tiene ${j.miembros.size} (la Torre pide exactamente $MIEMBROS)")
        val mios = nombres.map { it.trim().lowercase() }.toSet()
        j.miembros.firstOrNull { it.nombre.trim().lowercase() !in mios }?.let { return Motivo("${it.nombre} no es uno de tus personajes de la app") }
        val jefe = j.miembros.firstOrNull { it.lider }
        if (jefe == null || !jefe.nombre.equals(lider.trim(), ignoreCase = true))
            return Motivo("el líder del grupo es ${jefe?.nombre ?: "otro"} y no $lider (solo el líder inicia)")
        // Desconectado primero: de quien no está, el servidor quizá no sabe si le queda la entrada (no se da la semana por hecha).
        j.miembros.firstOrNull { "offline" in it.motivos }?.let { return Motivo("${it.nombre} está desconectado", esperar = !lejos) }
        j.miembros.filter { !it.gratis }.takeIf { it.isNotEmpty() }?.let { l ->
            return Motivo(l.joinToString(" y ") { it.nombre } + (if (l.size == 1) " ya usó" else " ya usaron") +
                " la entrada gratis ${delPeriodo(diaria)} (vuelve ${vuelve(diaria)})", periodoHecho = true)
        }
        val minimo = maxOf(j.nivelMinimo ?: NIVEL_MINIMO, NIVEL_MINIMO)
        j.miembros.firstOrNull { it.nivel < minimo }?.let { return Motivo("${it.nombre} tiene nivel ${it.nivel} (la Torre pide $minimo)") }
        for (mi in j.miembros) {
            val quedan = mi.motivos.filter { !(lejos && it == "fora-do-mapa") }
            val c = quedan.firstOrNull() ?: continue
            return Motivo("${mi.nombre} ${textoDelMotivo(c, diaria)}", esperar = !lejos && quedan.all { it == "fora-do-mapa" }, periodoHecho = c in SIN_ENTRADA)
        }
        j.clasesRepetidas.firstOrNull()?.let { ids ->
            val quienes = j.miembros.filter { it.personajeId in ids }.joinToString(" y ") { it.nombre }.ifBlank { "dos del grupo" }
            return Motivo("$quienes son de la misma línea de clase (en la Torre cuenta como la misma)")
        }
        // Sin los que no se sabe su clase, como `repeticoesDoGrupo` del cliente (v1.322): antes contaban todos como una misma línea.
        j.miembros.filter { linea(it.claseId) != null }.groupBy { linea(it.claseId) }.values.firstOrNull { it.size >= 2 }?.let { l ->
            return Motivo(l.joinToString(" y ") { it.nombre } + " son de la misma línea de clase (en la Torre cuenta como la misma)")
        }
        j.vagas?.let { v ->
            if (v.libres <= 0) return Motivo("no hay lugares libres en la Torre ahora" + (if (v.pico && v.finDelPico != null) " (hora pico hasta las ${v.finDelPico} UTC)" else ""))
            if (v.pico && v.unaPorCuenta && v.cuentaSubioEnElPico) return Motivo("en la hora pico cada cuenta empieza una sola subida y esta ya empezó una")
        }
        motivoDeHora(ahoraMs, j.serverSave)?.let { return Motivo(it) }
        return null
    }

    /**
     * La confirmación que se acepta: nivel 0, desde el piso 1, con la entrada gratis y sin zeny. `pagaCom` llega `gratis` o `ticket`
     * (el cliente muestra «gratis» con cualquier cosa que no sea `ticket`; la app, por las dudas, solo con `gratis` o sin el campo).
     * Por día (1.1.16, [Confirmacion.diaria]), además, la gratis tiene que estar entre las opciones, disponible y sin costo (el cliente
     * la marca sola cuando está; la app acepta con ella: [responder] con `gratis`). Cualquier otra se rechaza.
     */
    fun confirmacionSegura(c: Confirmacion): Boolean {
        if (c.nivel != NIVEL_GRATIS || c.pisoInicial != PISO_INICIAL || c.zeny != 0L || (c.pagaCon != null && c.pagaCon != "gratis")) return false
        if (!c.diaria) return true
        val gratis = c.opciones.firstOrNull { it.com == "gratis" } ?: return false
        return gratis.disponible && gratis.total == 0L
    }

    /** Lo que se sabe de un personaje de la app antes de preguntar al juego: su nivel y su clase. */
    data class Personaje(val nombre: String, val nivel: Int, val clase: Int)

    /**
     * Antes de preguntar al juego (y de viajar): el grupo del juego con exactamente 4, todos conectados, [yo] de líder, y los otros 3
     * también en la app con la Torre encendida y libres ([deLaApp]), con nivel 50 o más y de 4 líneas de clase distintas. null = se pregunta.
     */
    fun motivoLocal(grupo: EstadoDeGrupo?, yo: Personaje, deLaApp: (String) -> Personaje?): String? {
        val g = grupo?.takeIf { it.enGrupo } ?: return "no está en un grupo"
        if (g.miembros.size != MIEMBROS) return "el grupo tiene ${g.miembros.size} (la Torre pide exactamente $MIEMBROS)"
        if (g.lider?.yo != true) return "solo el líder del grupo (${g.lider?.nombre ?: "?"}) inicia la subida"
        val todos = g.miembros.map { m ->
            if (!m.online) return "${m.nombre} está desconectado"
            (if (m.yo) yo else deLaApp(m.nombre)) ?: return "${m.nombre} no está cazando en la app ahora (o tiene apagada la Torre)"
        }
        todos.firstOrNull { it.nivel < NIVEL_MINIMO }?.let { return "${it.nombre} tiene nivel ${it.nivel} (la Torre pide $NIVEL_MINIMO)" }
        todos.filter { linea(it.clase) != null }.groupBy { linea(it.clase) }.values.firstOrNull { it.size >= 2 }?.let { l ->
            return l.joinToString(" y ") { it.nombre } + " son de la misma línea de clase (en la Torre cuenta como la misma)"
        }
        return null
    }

    fun duracion(ms: Long): String = (ms / 1000).let { s -> "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) }

    fun motivoDelFinal(m: String): String = when (m) {
        "vitoria" -> "llegamos al piso 50"
        "tempo" -> "se acabó el tiempo de la subida"
        "queda" -> "cayó el grupo"
        // 1.1.16: un piso que no avanza (90 s sin bajarle vida a los monstruos) recomienza; los fallos seguidos terminan la subida.
        "falhas" -> "los fallos terminaron la subida"
        "encerrada" -> "el líder terminó la subida"
        "abandono" -> "el grupo dejó la torre"
        else -> "salimos"
    }
}

/**
 * Lo que se dicen las sesiones de tus personajes para subir juntas (como [CoordinadorDeGrupo]; todas viven en el mismo proceso): quién
 * está libre para ir ahora y el plan de la subida que armó el líder. Cada sesión revisa el plan en su tic y, si la incluye, va.
 */
object SubidaDeTorre {
    /** Un plan: [lider] inicia y los demás de [nombres] (en minúsculas, con el líder) aceptan. */
    class Plan(val id: Long, val lider: String, nombres: Collection<String>, val desde: Long) {
        val nombres: Set<String> = nombres.map { it.trim().lowercase() }.toSet()
        /** Por qué se canceló (lo escribe el líder): los demás vuelven a cazar. */
        @Volatile var cancelado: String? = null
        /** Los que no pueden ir y por qué: el líder no los espera. */
        val noVan = ConcurrentHashMap<String, String>()
        fun incluye(nombre: String) = nombre.trim().lowercase() in nombres
        fun esLider(nombre: String) = nombre.trim().equals(lider.trim(), ignoreCase = true)
        fun cancelar(motivo: String) { if (cancelado == null) cancelado = motivo }
    }

    private class Libre(val p: Torre.Personaje, val en: Long)
    private val libres = ConcurrentHashMap<String, Libre>()
    @Volatile var plan: Plan? = null
        private set
    private val ids = java.util.concurrent.atomic.AtomicLong()

    /**
     * Si la entrada gratis es por día (1.1.16) o por semana (1.1.18): lo último que dijo la ventana de la Torre ([Torre.Janela.diaria]);
     * hasta que lo diga, por día, como el cliente sin `limite`.
     */
    @Volatile var diaria: Boolean = true
    /**
     * El período ([Torre.periodo]: el día, o la semana) ya hecho: subieron o el juego dijo que no queda entrada gratis. La app lo guarda y lo
     * vuelve a poner.
     */
    @Volatile var periodoHecho: Long = Long.MIN_VALUE
    /** La app guarda el período hecho (para no volver a ir a Alberta tras reiniciarse). */
    @Volatile var alHacerElPeriodo: ((Long) -> Unit)? = null

    fun hacerElPeriodo(periodo: Long) { if (periodoHecho != periodo) { periodoHecho = periodo; alHacerElPeriodo?.invoke(periodo) } }

    /** El período de ahora, por día o por semana según [diaria]. */
    fun periodo(ahora: Long): Long = Torre.periodo(ahora, diaria)

    /** Ya subieron (o no queda entrada gratis) en el período de ahora. */
    fun hecho(ahora: Long): Boolean = periodoHecho == periodo(ahora)

    /** Cazando y sin mandado, con la Torre encendida: puede ir (se anota en cada tic; vale 2 min). */
    fun anotar(p: Torre.Personaje, ahora: Long) { if (p.nombre.isNotBlank()) libres[p.nombre.trim().lowercase()] = Libre(p, ahora) }
    fun quitar(nombre: String) { libres.remove(nombre.trim().lowercase()) }
    fun libre(nombre: String, ahora: Long): Torre.Personaje? = libres[nombre.trim().lowercase()]?.takeIf { ahora - it.en in 0..120_000 }?.p

    fun planear(lider: String, nombres: Collection<String>, ahora: Long): Plan = Plan(ids.incrementAndGet(), lider, nombres, ahora).also { plan = it }

    /** Para las pruebas. */
    fun olvidar() { libres.clear(); plan = null; periodoHecho = Long.MIN_VALUE; alHacerElPeriodo = null; diaria = true }
}

/**
 * La subida de un personaje (v1.222). [lider] la inicia; los demás aceptan. Como el jugador: pausa el bot, viaja con el Guardião da
 * Torre (Alberta) y avisa que llegó; el líder abre la ventana hasta ver a los 4 listos y la inicia con nivel 0 desde el piso 1; cada uno
 * acepta solo si la confirmación dice gratis y 0 zeny. Adentro caza el bot del juego (el grupo sube solo al limpiar el piso) y, si cae,
 * espera (la sesión no pide volver al punto de guardado). Al salir reclama los premios (hitos y Baú do Topo) y vuelve a cazar a [regreso].
 * [yaAdentro]: la sesión la encontró en la Torre sin mandado (se reconectó, o la app se reinició a mitad de la subida).
 */
class MandadoDeTorre(
    val lider: Boolean,
    private val nombre: String,
    private val personajeId: Long,
    val plan: SubidaDeTorre.Plan?,
    /** A dónde vuelve a cazar al terminar (con su canal si se sabe); vacío = lo elige la app. */
    val regreso: String,
    /** La config para adentro (sin especies vetadas: un monstruo ignorado dejaría el piso sin terminar); null = la de siempre. */
    private val configAdentro: JSONObject? = null,
    /** La config con la que vuelve a cazar (la de antes de entrar); null = la que tenga. */
    val configAlVolver: JSONObject? = null,
    yaAdentro: Boolean = false,
) {
    enum class Fase { PAUSAR, IR, ESPERAR, CONFIRMAR, DENTRO, RESGATAR, LISTO }
    /** [SUBIO]: entró (aunque no pasara del piso 1); [SIN_ENTRADA]: alguien ya no tenía la entrada gratis; [CORTE]: se cayó la conexión antes de entrar. */
    enum class Resultado { SUBIO, NO_SUBIO, SIN_ENTRADA, CORTE }

    var fase = if (yaAdentro) Fase.DENTRO else Fase.PAUSAR
        private set
    val terminado: Boolean get() = fase == Fase.LISTO
    /** Adentro de la Torre: no se vuelve al punto de guardado al caer, no se viaja y el grupo no se toca. */
    val adentro: Boolean get() = fase == Fase.DENTRO
    var resultado: Resultado? = if (yaAdentro) Resultado.SUBIO else null
        private set
    /** Por qué terminó sin subir (null mientras sigue o si subió). */
    var fallo: String? = null
        private set
    var piso = 0
        private set
    var pisoMaximo = 0
        private set
    var adentroDesde = 0L
        private set
    var resumen: Torre.Resumen? = null
        private set
    /**
     * Cuándo empezó la subida (cuándo se usó la entrada): por el resumen del servidor (su duración) o, si no llegó, al entrar; 0 = no
     * entró. Una subida que empieza a las 23:30 de Brasilia termina al día siguiente, y la entrada que usó es la del día en que empezó.
     */
    val inicioDeLaSubida: Long get() = resumen?.takeIf { it.duracionMs > 0 && resumenEn > 0 }?.let { resumenEn - it.duracionMs } ?: adentroDesde

    private var desde = -1L
    private val adoptada = yaAdentro
    private var abiertaEn = 0L
    private var ultimoMotivo: String? = null
    private var respondida = false
    private var confirmarHasta = 0L
    private var fecharEn = 0L
    private var ultimoEncender = 0L
    private var pisoDesde = 0L
    private var abateEn = 0L
    private var resumenEn = 0L
    private var salidaPedidaEn = 0L
    /** Cuándo se acaba la subida, según la última corrida del servidor (`restanteDaTentativaMs`); 0 = no se sabe. */
    private var finDeLaSubida = 0L
    // Reclamar los premios: lo que ya se pidió (no se repite) y el pedido que espera respuesta.
    private var trilha: Torre.Trilha? = null
    private val pedidos = HashSet<String>()
    private var esperandoDesde = 0L
    private var premios = 0

    private fun pasar(m: ManosDelMandado, f: Fase) { fase = f; desde = m.ahora }

    private fun terminar(m: ManosDelMandado, motivo: String?, r: Resultado, volver: Boolean = true) {
        if (fase == Fase.LISTO) return
        if (resultado != Resultado.SUBIO) { fallo = motivo; resultado = r }
        fase = Fase.LISTO
        if (lider && r != Resultado.SUBIO && motivo != null) plan?.cancelar(motivo)
        val vuelta = if (regreso.isBlank()) "la app elige dónde cazar" else "vuelvo a cazar a ${Lugar.base(regreso)}"
        m.linea(if (motivo == null) "Torre: listo; $vuelta." else "Torre: $motivo. ${vuelta.replaceFirstChar { it.uppercase() }}.")
        if (volver && regreso.isNotBlank()) m.volverACazar(regreso, configAlVolver)
    }

    /**
     * Se cortó la conexión. Adentro no se hace nada: al volver aparece en el piso del grupo (o afuera, si la subida terminó). Antes de
     * entrar se deja (la sesión retoma la vuelta a cazar); con los premios a medias, quedan para la próxima.
     */
    fun interrumpir() {
        when (fase) {
            Fase.DENTRO, Fase.LISTO -> Unit
            Fase.RESGATAR -> fase = Fase.LISTO
            else -> { fallo = "se cortó la conexión antes de entrar"; resultado = Resultado.CORTE; fase = Fase.LISTO; if (lider) plan?.cancelar("se cortó la conexión del líder") }
        }
    }

    /** Apagaste la Torre: antes de entrar, se deja (el líder la cancela y los demás vuelven a cazar); adentro se termina la subida. */
    fun apagar(m: ManosDelMandado) {
        if (fase in setOf(Fase.PAUSAR, Fase.IR, Fase.ESPERAR, Fase.CONFIRMAR)) terminar(m, "apagaste la Torre", Resultado.NO_SUBIO)
    }

    fun tic(m: ManosDelMandado, botLigado: Boolean?, muerto: Boolean = false, pausado: Boolean = false) {
        if (terminado) return
        if (desde < 0) {
            desde = m.ahora
            if (adoptada) { entrar(m, null, "sigo en la Torre (me reconecté o se reinició la app)") }
            else {
                val cual = if (SubidaDeTorre.diaria) "del día" else "de la semana"
                m.linea(if (lider) "Torre sin Fin: es la subida gratis $cual; pauso el bot y voy con el Guardián de la Torre (Alberta)."
                    else "Torre sin Fin: el líder arma la subida gratis $cual; pauso el bot y voy con el Guardián de la Torre (Alberta).")
                m.apagarBot()
            }
        }
        // Antes de entrar: el líder la canceló (los demás vuelven a cazar) o alguien avisó que no puede venir (el líder no lo espera).
        if (fase in setOf(Fase.PAUSAR, Fase.IR, Fase.ESPERAR, Fase.CONFIRMAR)) {
            if (!lider) plan?.cancelado?.let { terminar(m, "el líder no la inició ($it)", Resultado.NO_SUBIO); return }
            else plan?.noVan?.entries?.firstOrNull()?.let { (quien, porque) -> terminar(m, "$quien no puede venir ($porque)", Resultado.NO_SUBIO); return }
        }
        val edad = m.ahora - desde
        when (fase) {
            Fase.PAUSAR -> if (botLigado == false || edad > 8_000) { pasar(m, Fase.IR); m.enviar(Torre.viaje("ir")) }
            Fase.IR -> if (edad > 30_000) {
                // Ya estaba en Alberta y el viaje no recargó el mapa: se sigue igual.
                if (Lugar.base(m.mapaActual) == Torre.CIUDAD) llegue(m)
                else terminar(m, "el Guardián de la Torre no me llevó a Alberta (sin cambio de mapa en 30 s)", Resultado.NO_SUBIO)
            }
            Fase.ESPERAR -> if (lider) {
                // La ventana cada 15 s hasta que estén los 4 (la respuesta decide).
                if (m.ahora - abiertaEn >= 15_000) { abiertaEn = m.ahora; m.enviar(Torre.abrir()) }
                if (edad > 180_000) terminar(m, "en 3 min no estuvimos los 4 listos en Alberta" + (ultimoMotivo?.let { " ($it)" } ?: ""), Resultado.NO_SUBIO)
            } else if (edad > 240_000) terminar(m, "el líder no inició la subida en 4 min", Resultado.NO_SUBIO)
            Fase.CONFIRMAR -> {
                if (fecharEn > 0 && m.ahora - fecharEn > 15_000) { terminar(m, "la confirmación se cerró y no entramos (alguien no aceptó a tiempo)", Resultado.NO_SUBIO); return }
                if (m.ahora > confirmarHasta) terminar(m, "la subida no empezó" + (if (lider && !respondida) " (no llegó la confirmación)" else " (alguien no aceptó a tiempo)"), Resultado.NO_SUBIO)
            }
            Fase.DENTRO -> {
                // El bot adentro (sube solo al limpiar el piso): encendido mientras esté vivo; no a la fuerza si lo apagaste tú.
                if (!pausado && !muerto && botLigado != true && m.ahora - ultimoEncender > 30_000) { ultimoEncender = m.ahora; m.encenderBot() }
                when {
                    salidaPedidaEn > 0 -> if (m.ahora - salidaPedidaEn > 120_000) { salidaPedidaEn = m.ahora; m.enviar(Torre.sair()) }
                    // Terminó (`resumo`) y sigue adentro: tras el piso 50 hay 60 s para salir.
                    resumenEn > 0 && m.ahora - resumenEn > 70_000 -> salir(m, "terminó la subida")
                    // Dos intentos enteros en el mismo piso (20 min cada uno; si se acaba el tiempo, el piso empieza de nuevo): no lo pasa;
                    // se sale para volver a cazar (v1.293; antes, 30 min). Si el servidor no manda los pisos, un piso entero sin un abate.
                    piso > 0 && m.ahora - pisoDesde > Torre.PISO_TRABADO_MS ->
                        salir(m, "llevo ${Torre.PISO_TRABADO_MS / 60_000} min sin pasar el piso $piso (dos intentos de ${Torre.PISO_MS / 60_000} min)")
                    piso == 0 && m.ahora - maxOf(adentroDesde, abateEn) > Torre.PISO_MS -> salir(m, "llevo ${Torre.PISO_MS / 60_000} min sin cazar nada adentro")
                    // El tiempo de la subida: lo que dijo el servidor en la última corrida o, si no lo dijo, el de las reglas (1 h 30 min).
                    adentroDesde > 0 && m.ahora > (if (finDeLaSubida > 0) finDeLaSubida else adentroDesde + Torre.DURACION_MAXIMA_MS) + 10 * 60_000L ->
                        salir(m, "pasó el tiempo de la subida")
                }
            }
            Fase.RESGATAR -> if (m.ahora - esperandoDesde > 15_000) {
                terminar(m, if (premios > 0) null else if (trilha == null) "no pude ver los premios (la ventana no contestó); quedan para la próxima" else "el servidor no contestó al reclamar; quedan para la próxima", Resultado.SUBIO)
            }
            Fase.LISTO -> Unit
        }
    }

    private fun salir(m: ManosDelMandado, porque: String) {
        m.linea("Torre: $porque; salgo de la Torre.")
        salidaPedidaEn = m.ahora
        m.enviar(Torre.sair())
    }

    private fun llegue(m: ManosDelMandado) {
        pasar(m, Fase.ESPERAR)
        m.enviar(Torre.viaje("chegou"))
        if (lider) { abiertaEn = m.ahora; m.enviar(Torre.abrir()); m.linea("Torre: llegué a Alberta; espero a los otros 3 para iniciar.") }
        else m.linea("Torre: llegué a Alberta; espero a que el líder inicie.")
    }

    private fun entrar(m: ManosDelMandado, mapa: String?, como: String = "¡adentro!") {
        pasar(m, Fase.DENTRO)
        resultado = Resultado.SUBIO
        adentroDesde = m.ahora; pisoDesde = m.ahora
        m.linea("Torre: $como" + (mapa?.let { " ($it)" } ?: "") + ". Enciendo el bot: sube solo al limpiar cada piso. Si caigo, espero a que me levanten o termine el piso " +
            "(ahí no se vuelve al punto de guardado).")
        configAdentro?.let { m.guardarConfig(it) }
        ultimoEncender = m.ahora
        m.encenderBot()
    }

    /** Cambió el mapa ([mapa] crudo, con su «@»: `1@tower`). */
    fun mapaCambiado(m: ManosDelMandado, mapa: String) {
        val enTorre = Torre.esMapaDeLaTorre(mapa)
        when (fase) {
            Fase.IR -> if (enTorre) entrar(m, mapa) else llegue(m)
            Fase.PAUSAR -> if (enTorre) entrar(m, mapa)
            Fase.ESPERAR, Fase.CONFIRMAR -> when {
                enTorre -> entrar(m, mapa)
                Lugar.base(mapa) != Torre.CIUDAD -> terminar(m, "me llevaron a ${Lugar.base(mapa)} antes de entrar", Resultado.NO_SUBIO)
            }
            Fase.DENTRO -> if (enTorre) { if (salidaPedidaEn == 0L) ultimoEncender = 0L } else {
                val min = (m.ahora - adentroDesde) / 60_000
                m.linea("Torre: salí de la Torre (a ${Lugar.base(mapa)}) tras $min min" + (if (pisoMaximo > 0) "; llegué al piso $pisoMaximo." else "."))
                pasar(m, Fase.RESGATAR)
                esperandoDesde = m.ahora
                m.enviar(Torre.abrir())
            }
            else -> Unit
        }
    }

    /** Un abate propio (adentro cuenta como que la subida avanza, aunque el servidor no mande los pisos). */
    fun alAbate(ahora: Long) { if (fase == Fase.DENTRO) abateEn = ahora }

    fun recibir(m: ManosDelMandado, msg: Torre.Mensaje) {
        if (terminado) return
        when (msg) {
            is Torre.Janela -> janela(m, msg)
            is Torre.Confirmacion -> confirmacion(m, msg)
            is Torre.Corrida -> corrida(m, msg)
            is Torre.Resumen -> {
                resumen = msg; resumenEn = m.ahora
                if (msg.pisoMaximo > pisoMaximo) pisoMaximo = msg.pisoMaximo
                m.linea("Torre: terminó la subida (${Torre.motivoDelFinal(msg.motivo)}): piso ${msg.pisoMaximo} en ${Torre.duracion(msg.duracionMs)}" +
                    (if (msg.mvps > 0) ", ${msg.mvps} MVP" else "") + (if (msg.record) ", ¡récord personal!" else "") +
                    (if (msg.titulos.isNotEmpty()) "; títulos: ${msg.titulos.joinToString()}" else "") + ".")
            }
            is Torre.Rescate -> rescate(m, msg)
            is Torre.Aviso -> {
                m.linea("Torre (aviso del juego): «${msg.texto.take(200)}»")
                if (fase == Fase.CONFIRMAR && Praca.sinAcentos(msg.texto).lowercase().contains("nao comecou"))
                    terminar(m, "la subida no empezó («${msg.texto.take(140)}»)", Resultado.NO_SUBIO)
            }
            is Torre.BauGanado -> m.linea("Torre: gané el Cofre de la Cumbre del piso ${msg.piso} (lo reclamo al salir; si no, llega por correo el lunes).")
            is Torre.Recusa -> if (fase == Fase.ESPERAR || fase == Fase.CONFIRMAR)
                terminar(m, if (msg.motivo == "conta") "en la hora pico esta cuenta ya empezó una subida" else "no hay lugar en la Torre ahora (${msg.motivo.ifBlank { "llena" }})", Resultado.NO_SUBIO)
            Torre.Fechar -> if (fase == Fase.CONFIRMAR && fecharEn == 0L) fecharEn = m.ahora
        }
    }

    private fun janela(m: ManosDelMandado, j: Torre.Janela) {
        when (fase) {
            Fase.ESPERAR -> if (lider) {
                val nombres = plan?.nombres ?: return
                // Con el período que dijo esta ventana (v1.293), la subida ya estaba hecha: por semana, la segunda gratis queda para ti.
                if (SubidaDeTorre.hecho(m.ahora)) {
                    val d = SubidaDeTorre.diaria
                    terminar(m, "la subida ${Torre.delPeriodo(d)} ya está hecha" + (if (d) "" else "; la segunda gratis queda para ti"), Resultado.SIN_ENTRADA)
                    return
                }
                val mot = Torre.motivoParaNoSubir(j, nombre, nombres, m.ahora, lejos = false)
                when {
                    mot == null -> {
                        m.linea("Torre: estamos los 4 en Alberta con la entrada gratis; inicio la subida (nivel de amenaza 0, sin pagar nada, desde el piso 1).")
                        pasar(m, Fase.CONFIRMAR)
                        confirmarHasta = m.ahora + 20_000
                        m.enviar(Torre.iniciar())
                    }
                    mot.esperar -> if (mot.texto != ultimoMotivo) { ultimoMotivo = mot.texto; m.linea("Torre: espero: ${mot.texto}.") }
                    else -> terminar(m, mot.texto, if (mot.periodoHecho) Resultado.SIN_ENTRADA else Resultado.NO_SUBIO)
                }
            }
            Fase.RESGATAR -> { j.trilha?.let { trilha = it }; siguientePremio(m) }
            else -> Unit
        }
    }

    private fun confirmacion(m: ManosDelMandado, c: Torre.Confirmacion) {
        if (fase != Fase.ESPERAR && fase != Fase.CONFIRMAR) return
        if (!Torre.confirmacionSegura(c)) {
            m.enviar(Torre.responder(false))
            terminar(m, "la confirmación no era la gratis (nivel ${c.nivel}, piso ${c.pisoInicial}, ${c.pagaCon ?: "?"}, ${c.zeny} z): la rechacé", Resultado.NO_SUBIO)
            plan?.cancelar("la confirmación no era la gratis")
            return
        }
        if (fase == Fase.ESPERAR || confirmarHasta == 0L || !respondida) {
            if (fase == Fase.ESPERAR) pasar(m, Fase.CONFIRMAR)
            confirmarHasta = maxOf(confirmarHasta, m.ahora + maxOf(c.plazoMs, 30_000L) + 30_000L)
        }
        val yo = c.miembros.firstOrNull { (id, n) -> (personajeId > 0 && id == personajeId) || n.equals(nombre, ignoreCase = true) }?.first
        if (respondida || (yo != null && yo in c.aceptaron)) return
        respondida = true
        m.linea("Torre: acepto la subida (nivel 0, entrada gratis, sin zeny, desde el piso 1).")
        // Por día, diciendo que entra con la gratis (como el cliente, que la marca sola); por semana, como siempre.
        m.enviar(Torre.responder(true, if (c.diaria) "gratis" else null))
    }

    private fun corrida(m: ManosDelMandado, c: Torre.Corrida) {
        if (fase != Fase.DENTRO) return
        if (c.restanteDeLaSubidaMs > 0) finDeLaSubida = m.ahora + c.restanteDeLaSubidaMs
        if (c.piso != piso) {
            piso = c.piso; pisoDesde = m.ahora
            if (c.piso > pisoMaximo) pisoMaximo = c.piso
            m.linea("Torre: piso ${c.piso}" + (if (c.total > 0) " (vivos ${c.vivos}/${c.total})" else "") + ".")
        }
    }

    private fun rescate(m: ManosDelMandado, r: Torre.Rescate) {
        if (fase != Fase.RESGATAR) return
        r.trilha?.let { trilha = it }
        if (r.entregados.isNotEmpty()) { premios += r.entregados.size; m.linea("Torre: reclamé los premios de los pisos ${r.entregados.joinToString()}.") }
        if (r.baus.isNotEmpty()) { premios += r.baus.size; m.linea("Torre: reclamé el Cofre de la Cumbre del piso ${r.baus.joinToString()}.") }
        when (r.motivo) {
            "mochila-cheia" -> { terminar(m, "no hay lugar en la mochila para los premios (faltan ${r.espaciosQueFaltan} espacios); quedan para la próxima (el Cofre de la Cumbre llega por correo el lunes)", Resultado.SUBIO); return }
            "fechada" -> { terminar(m, "la ventana de la Torre se cerró; los premios quedan para la próxima", Resultado.SUBIO); return }
            null -> if (r.ok && r.entregados.isEmpty() && r.baus.isEmpty()) premios++
        }
        siguientePremio(m)
    }

    /** El siguiente premio por reclamar, de a uno: primero los hitos (todos juntos) y después cada Baú do Topo. */
    private fun siguientePremio(m: ManosDelMandado) {
        val t = trilha ?: return
        esperandoDesde = m.ahora
        if (t.hitosPendientes.isNotEmpty() && pedidos.add("hitos")) {
            m.linea("Torre: reclamo los premios de los pisos ${t.hitosPendientes.joinToString()}.")
            m.enviar(Torre.resgatarTodos()); return
        }
        t.bausPendientes.firstOrNull { pedidos.add("bau$it") }?.let { piso ->
            m.linea("Torre: reclamo el Cofre de la Cumbre del piso $piso.")
            m.enviar(Torre.resgatarBau(piso)); return
        }
        terminar(m, null, Resultado.SUBIO)
    }
}
