package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Una praça (plaza) del juego, como la manda el catálogo (`pracas`, igual que `lerPracas` del cliente): EXP (más EXP en tu
 * piso, sin botín, los monstruos no atacan), Zeny (solo zeny y el tesouro del día) o MVP. El tiempo es por cuenta y por
 * día; solo corre adentro. [motivo] null = puedes entrar ahora (si no: «nivel», «sem-saldo», «pedir-bilhete»,
 * «ja-dentro-com-outro», «teto», «sem-chefes»…).
 */
data class Praca(
    val id: String,
    val nombre: String,
    val nivelMinimo: Int?,
    val minutosFree: Int?,
    val minutosVip: Int?,
    val vip: Boolean,
    val restanteMs: Long?,
    val bilhetes: Int,
    val motivo: String?,
    val faixas: List<Faixa> = emptyList(),
    /** Zeny: lo que ya juntaste hoy y el tope del día. */
    val tesouro: Pair<Long, Long>? = null,
) {
    /** Un piso de la Praça de EXP (I a IV), con su nivel y si está abierto para ti. */
    data class Faixa(val romano: String, val nivelMinimo: Int?, val aberta: Boolean, val bonusPct: Int?)

    /** Se puede entrar sin gastar nada (nunca con ticket: se compran con dinero real). */
    val libre: Boolean get() = motivo == null

    /** El piso que le toca: el más alto abierto para su nivel. */
    val piso: Faixa? get() = faixas.lastOrNull { it.aberta }

    /** En palabras, para la pantalla. */
    fun texto(): String {
        val tiempo = restanteMs?.takeIf { it > 0 }?.let { " · quedan ${it / 60_000} min hoy" }.orEmpty()
        val extra = when (id) {
            "exp" -> piso?.let { " · piso ${it.romano}" + (it.bonusPct?.let { b -> " (+$b % EXP)" } ?: "") }.orEmpty()
            "zeny" -> tesouro?.let { (v, t) -> " · tesouro %,d de %,d z".format(v, t) }.orEmpty()
            else -> ""
        }
        return "$nombre: " + (if (libre) "libre" else motivoTexto(motivo)) + tiempo + extra
    }

    companion object {
        val IDS = listOf("exp", "zeny", "mvp")
        private val NOMBRES = mapOf("exp" to "Praça de EXP", "zeny" to "Praça de Zeny", "mvp" to "Praça de MVP")

        fun motivoTexto(m: String?): String = when (m) {
            null -> "libre"
            "nivel" -> "tu nivel todavía no la abre"
            "sem-saldo" -> "se acabó el tiempo de hoy"
            "pedir-bilhete" -> "se acabó el tiempo de hoy (solo con ticket)"
            "ja-dentro-com-outro" -> "otro personaje de la cuenta está adentro"
            "teto" -> "el tesouro de hoy ya se juntó"
            "sem-chefes" -> "sin jefes ahora"
            else -> m
        }

        private fun natural(o: JSONObject, k: String): Long? =
            if (!o.has(k) || o.isNull(k)) null else o.optDouble(k, Double.NaN).takeIf { it.isFinite() && it >= 0 }?.toLong()

        /** Como `lerPracas` del cliente: ids conocidos, sin repetidos; null si no vino la lista. */
        fun leer(a: JSONArray?): List<Praca>? {
            a ?: return null
            val vistos = HashSet<String>()
            val out = ArrayList<Praca>()
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id !in IDS || !vistos.add(id)) continue
                val faixas = if (id != "exp") emptyList() else o.optJSONArray("faixas")?.let { f ->
                    (0 until f.length()).mapNotNull { f.optJSONObject(it) }.map { x ->
                        Faixa(x.optString("romano"), natural(x, "nivelMinimo")?.toInt(), x.optBoolean("aberta", false), natural(x, "bonusPct")?.toInt())
                    }.filter { it.romano.isNotBlank() }
                } ?: emptyList()
                val tesouro = if (id != "zeny") null else o.optJSONObject("tesouro")?.let { t ->
                    val v = natural(t, "valor"); val teto = natural(t, "teto")
                    if (v != null && teto != null) v to teto else null
                }
                out += Praca(id, o.optString("nome").ifBlank { NOMBRES[id] ?: id }, natural(o, "nivelMinimo")?.toInt(),
                    natural(o, "minutosFree")?.toInt(), natural(o, "minutosVip")?.toInt(), o.optBoolean("vip", false),
                    natural(o, "restanteMs"), natural(o, "bilhetes")?.toInt() ?: 0,
                    o.optString("motivo").takeIf { o.has("motivo") && !o.isNull("motivo") && it.isNotBlank() }, faixas, tesouro)
            }
            return out.ifEmpty { null }
        }

        /** El pedido del botón «Viajar» de la pestaña Praças (CZ_RAGIDLE_CACA_ACAO): «ir» y, ya en el mapa, «chegou». */
        fun pedido(praca: String, passo: String): String = JSONObject().put("acao", "praca").put("praca", praca).put("passo", passo).toString()

        /**
         * Qué opción del menú de la Guardiã elegir (1, 2…; null = ninguna sirve). Nunca una que gaste ticket. [romano]: el
         * piso de EXP; [mortosVivos]: la variante con mortos-vivos (la línea del Acólito, que hiere con Curar).
         */
        fun opcion(opciones: List<String>, praca: String, romano: String?, mortosVivos: Boolean): Int? {
            val ops = opciones.map { sinAcentos(it).lowercase().trim() }
            fun conTicket(o: String) = "ticket" in o || "bilhete" in o
            fun cual(p: (String) -> Boolean): Int? = ops.indexOfFirst { !conTicket(it) && p(it) }.takeIf { it >= 0 }?.plus(1)
            if (praca == "zeny") {
                if (mortosVivos) cual { "zeny" in it && "mortos" in it }?.let { return it }
                cual { "zeny" in it && "mortos" !in it }?.let { return it }
            }
            if (praca == "exp") {
                if (mortosVivos) cual { "exp" in it && "mortos" in it }?.let { return it }
                romano?.lowercase()?.let { r -> cual { "exp" in it && Regex("(^|\\s)$r$").containsMatchIn(it) }?.let { return it } }
                // Un solo «Praça de EXP» sin piso.
                ops.withIndex().filter { (_, o) -> "exp" in o && "mortos" !in o && !conTicket(o) }.singleOrNull()?.let { return it.index + 1 }
            }
            // La conversación ya es de esta praça («é só confirmar»): una sola confirmación genérica («Entrar», «Sim»…).
            val genericas = ops.withIndex().filter { (_, o) -> !conTicket(o) && "mortos" !in o &&
                (o in setOf("entrar", "sim", "confirmar", "ok", "vamos", "pode ser") || o.startsWith("entrar") || o.startsWith("sim,") || o.startsWith("quero entrar")) }
            return genericas.singleOrNull()?.index?.plus(1)
        }

        /** La opción para no entrar («Agora não», «Cancelar»…); null = ninguna (se cierra la conversación). */
        fun opcionSalir(opciones: List<String>): Int? {
            val ops = opciones.map { sinAcentos(it).lowercase().trim() }
            return ops.indexOfFirst { it.startsWith("agora nao") || it == "cancelar" || it == "nao" || it.startsWith("sair") || it == "voltar" }
                .takeIf { it >= 0 }?.plus(1)
        }

        fun sinAcentos(s: String): String = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    }
}

/**
 * Una visita a una praça, como la haría el jugador con el botón «Viajar»: pausa el bot, pide ir (la Guardiã de la ciudad
 * guardada), al llegar avisa «chegou» (se abre la conversación de esa praça), elige entrar (el piso que le toca; nunca
 * con ticket), y adentro enciende el bot hasta que el servidor lo saque (se acabó el tiempo de hoy o el tesouro). Al salir
 * vuelve a cazar a [regreso]. Si la praça está llena (la de EXP tiene fila), vuelve a cazar y espera su turno.
 */
class MandadoDePraca(
    val praca: Praca,
    /** A dónde vuelve a cazar al salir (con su canal). */
    val regreso: String,
    /** La variante con mortos-vivos (línea del Acólito con Curar). */
    private val mortosVivos: Boolean = false,
    /** La config para adentro (p. ej. curar como ataque en la de mortos-vivos); null = la de siempre. */
    private val configAdentro: JSONObject? = null,
    /** La config con la que vuelve a cazar (la de antes de entrar); null = la que tenga. */
    private val configAlVolver: JSONObject? = null,
) {
    enum class Fase { PAUSAR, IR, CHEGOU, CONVERSA, ENTRAR, DENTRO, FILA, LISTO }
    var fase = Fase.PAUSAR
        private set
    val terminado: Boolean get() = fase == Fase.LISTO || fase == Fase.FILA
    /** El mapa de la praça (se sabe al entrar). */
    var mapaPraca: String? = null
        private set
    /** Por qué terminó (para la pantalla y para no insistir); null mientras sigue o si salió bien. */
    var fallo: String? = null
        private set
    /** Si la praça estaba llena y quedó en fila (piso de EXP): se avisa su turno con 4124. */
    var enFila: Int? = null
        private set
    /** Cuánto estuvo adentro y cuántos abates hizo (para el registro). */
    var abates = 0
        private set
    var adentroDesde = 0L
        private set

    private var desde = -1L
    private var mapaDeLaGuardia: String? = null
    private var npc = 0L
    private var siguientes = 0
    private var elegida = false
    private var ultimoTexto = ""
    private var encendidos = 0
    private var ultimoEncender = 0L
    private var cerradoEn = 0L

    private fun pasar(m: ManosDelMandado, f: Fase) { fase = f; desde = m.ahora }

    private fun terminar(m: ManosDelMandado, motivo: String?, volver: Boolean = true) {
        if (fase == Fase.LISTO) return
        fallo = motivo
        if (npc != 0L && fase in setOf(Fase.CONVERSA, Fase.ENTRAR)) m.enviar(TiendaPaquetes.cerrarDialogo(npc))
        fase = Fase.LISTO
        m.linea(if (motivo == null) "${praca.nombre}: listo; vuelvo a cazar a ${Lugar.base(regreso)}." else "${praca.nombre}: $motivo. Vuelvo a cazar a ${Lugar.base(regreso)}.")
        if (volver) m.volverACazar(regreso, configAlVolver)
    }

    /** Se cortó la conexión: el servidor la saca de la praça; la sesión retoma la vuelta a cazar. */
    fun interrumpir() { if (fase != Fase.LISTO && fase != Fase.FILA) { fallo = "se cortó la conexión"; fase = Fase.LISTO } }

    fun tic(m: ManosDelMandado, botLigado: Boolean?) {
        if (terminado) return
        if (desde < 0) {
            desde = m.ahora
            m.linea("${praca.nombre}: pauso el bot y voy con la Guardiã de la praça (${praca.texto()}).")
            m.apagarBot()
        }
        val edad = m.ahora - desde
        when (fase) {
            Fase.PAUSAR -> if (botLigado == false || edad > 8_000) {
                mapaDeLaGuardia = null
                pasar(m, Fase.IR)
                m.enviar(Armar.czCacaAcao(Praca.pedido(praca.id, "ir")))
            }
            Fase.IR -> if (edad > 30_000) terminar(m, "la Guardiã no me llevó (sin cambio de mapa en 30 s)")
            Fase.CHEGOU, Fase.CONVERSA -> {
                // Cerró la conversación sin elegir: si no llegó una fila en 3 s, no se entró.
                if (cerradoEn > 0 && m.ahora - cerradoEn > 3_000) {
                    terminar(m, "la Guardiã cerró la conversación sin entrar" + (if (ultimoTexto.isNotBlank()) " («${ultimoTexto.take(140)}»)" else ""))
                    return
                }
                if (edad > 25_000) terminar(m, "la conversación de la praça no se abrió" + (if (ultimoTexto.isNotBlank()) " («${ultimoTexto.take(140)}»)" else ""))
            }
            Fase.ENTRAR -> if (edad > 25_000) terminar(m, "elegí entrar pero no me llevó adentro" + (if (ultimoTexto.isNotBlank()) " («${ultimoTexto.take(140)}»)" else ""))
            Fase.DENTRO -> {
                // El bot adentro: se enciende (hasta 3 veces); si no prende, la praça no sirve para el bot.
                if (botLigado != true && m.ahora - ultimoEncender > 12_000) {
                    if (encendidos >= 3) { terminar(m, "el bot no enciende adentro (no caza solo ahí)"); return }
                    encendidos++; ultimoEncender = m.ahora
                    m.encenderBot()
                }
                // Tres minutos sin un solo abate: no está cazando (p. ej. apoyo puro sin ataques): se sale y no se gasta el tiempo.
                if (abates == 0 && m.ahora - adentroDesde > 180_000) terminar(m, "3 min adentro sin cazar nada; salgo para no gastar el tiempo de hoy")
            }
            Fase.FILA, Fase.LISTO -> Unit
        }
    }

    /** Cambió el mapa (entró uno nuevo, en el mismo o en otro servidor). */
    fun mapaCambiado(m: ManosDelMandado, mapa: String) {
        when (fase) {
            Fase.IR -> {
                // Llegó a la Guardiã: «chegou» abre la conversación de esta praça (el cliente lo manda al cargar el mapa).
                mapaDeLaGuardia = mapa
                pasar(m, Fase.CHEGOU)
                m.enviar(Armar.czCacaAcao(Praca.pedido(praca.id, "chegou")))
            }
            Fase.ENTRAR -> if (mapa != mapaDeLaGuardia) {
                mapaPraca = mapa; adentroDesde = m.ahora; abates = 0
                pasar(m, Fase.DENTRO)
                m.linea("${praca.nombre}: adentro ($mapa). Enciendo el bot; salgo cuando el servidor termine mi tiempo de hoy.")
                configAdentro?.let { m.guardarConfig(it) }
                encendidos = 1; ultimoEncender = m.ahora
                m.encenderBot()
            }
            Fase.DENTRO -> if (mapa != mapaPraca) {
                val min = (m.ahora - adentroDesde) / 60_000
                m.linea("${praca.nombre}: el servidor me sacó a $mapa tras $min min y $abates abates (se acabó el tiempo de hoy o el tesouro).")
                terminar(m, null)
            }
            else -> Unit
        }
    }

    fun alAbate() { if (fase == Fase.DENTRO) abates++ }

    fun dialogo(m: ManosDelMandado, gid: Long, texto: String) {
        if (fase != Fase.CHEGOU && fase != Fase.CONVERSA && fase != Fase.ENTRAR) return
        npc = gid
        if (texto.isNotBlank()) { ultimoTexto = texto.trim(); m.linea("${praca.nombre} — Guardiã: «${ultimoTexto.take(200)}»") }
        if (fase == Fase.CHEGOU) pasar(m, Fase.CONVERSA)
    }

    /** «Siguiente» del diálogo: se avanza (hasta 6 veces; no gasta nada). */
    fun siguiente(m: ManosDelMandado, gid: Long) {
        if (fase != Fase.CHEGOU && fase != Fase.CONVERSA && fase != Fase.ENTRAR) return
        npc = gid
        if (fase == Fase.CHEGOU) pasar(m, Fase.CONVERSA)
        if (siguientes >= 6) return
        siguientes++
        m.enviar(Escritor(6).u16(185).u32(gid).bytes())
    }

    fun menu(m: ManosDelMandado, gid: Long, texto: String) {
        if (fase != Fase.CHEGOU && fase != Fase.CONVERSA && fase != Fase.ENTRAR) return
        npc = gid
        val opciones = texto.trimEnd('\u0000').split(':').map { it.trim() }.filter { it.isNotEmpty() }
        val i = Praca.opcion(opciones, praca.id, praca.piso?.romano, mortosVivos)
        if (i == null || i > 254) {
            val salir = Praca.opcionSalir(opciones)
            m.enviar(Escritor(7).u16(184).u32(gid).u8(salir ?: 255).bytes())
            terminar(m, "el menú de la Guardiã no tiene una opción para entrar sin ticket (opciones: ${opciones.joinToString(" / ")})")
            return
        }
        m.linea("${praca.nombre}: elijo «${opciones[i - 1]}».")
        elegida = true
        m.enviar(Escritor(7).u16(184).u32(gid).u8(i).bytes())
        // Puede venir otro menú (el piso tras elegir mortos-vivos): se sigue en la conversación hasta cambiar de mapa.
        pasar(m, Fase.ENTRAR)
    }

    fun cerrado(m: ManosDelMandado, gid: Long) {
        if (fase != Fase.CHEGOU && fase != Fase.CONVERSA && fase != Fase.ENTRAR) return
        m.enviar(TiendaPaquetes.cerrarDialogo(gid))
        if (fase != Fase.ENTRAR) cerradoEn = m.ahora
    }

    /**
     * ZC_RAGIDLE_FILA_DA_PRACA (4124): la Praça de EXP está llena y quedó en la fila (`posicao`), le tocó (`vez`, hay que
     * hablar con la Guardiã antes de `prazoMs`) o salió de la fila (`fora`). En fila vuelve a cazar: el tiempo no corre
     * mientras espera y se puede estar en cualquier mapa (conectado).
     */
    fun fila(m: ManosDelMandado, posicion: Int?) {
        if (posicion == null || fase == Fase.LISTO || fase == Fase.DENTRO) return
        enFila = posicion
        if (npc != 0L) m.enviar(TiendaPaquetes.cerrarDialogo(npc))
        m.linea("${praca.nombre}: está llena; quedé en la fila (lugar $posicion). Vuelvo a cazar y entro cuando me toque.")
        fase = Fase.FILA
        m.volverACazar(regreso, configAlVolver)
    }

    companion object {
        /** La línea del Acólito (Acólito, Sacerdote, Monje y sus versiones): la Guardiã le ofrece las de mortos-vivos. */
        fun lineaAcolito(claseId: Int?): Boolean = claseId in setOf(4, 8, 15, 4005, 4009, 4016, 4027, 4031, 4038)
    }
}

/** En una línea, cómo están las praças de un personaje (para BOT y el diagnóstico). */
object ResumenDePracas {
    fun texto(pracas: List<Praca>?, activa: MandadoDePraca?, fila: Pair<Int, Int>?, ahora: Long): String {
        activa?.takeIf { it.fase == MandadoDePraca.Fase.DENTRO }?.let { v ->
            return "adentro de la ${v.praca.nombre} (${(ahora - v.adentroDesde) / 60_000} min, ${v.abates} abates)"
        }
        activa?.takeIf { !it.terminado }?.let { v -> return "yendo a la ${v.praca.nombre} (${v.fase.name.lowercase()})" }
        fila?.let { (piso, lugar) -> return "en la fila de la Praça de EXP ${mapOf(1 to "I", 2 to "II", 3 to "III", 4 to "IV")[piso] ?: ""}: lugar $lugar (entra cuando le toque)" }
        val l = pracas ?: return "el servidor aún no mandó las praças (llegan con el catálogo de mapas)"
        val ultima = activa?.takeIf { it.terminado }?.let { v -> " · última: ${v.praca.nombre}" + (v.fallo?.let { " — $it" } ?: if (v.abates > 0) " (${v.abates} abates)" else "") }.orEmpty()
        return l.filter { it.id != "mvp" }.joinToString(" · ") { it.texto() } + ultima
    }
}
