package roidle.nucleo

import org.json.JSONObject
import kotlin.random.Random

/**
 * La Navidad Perdida de Lutie (juego 1.2.0, del 18-dic-2026 a las 18:00 de Brasilia al 03-ene-2027; app v1.276, Angel: «Ok hazlo»).
 * Cazando (con Dormir no cuenta) avanza solo el Contrato del día, y cumplido paga Campanas de Lutie, que se canjean por los objetos de la
 * Colección hasta el 10-ene. El contrato no se acepta: avanza con la caza. Lo que la app hace sola es lo que el jugador tendría que
 * tocar en la ventana del evento: «Reclamar todo» y, con Campanas suficientes, canjear un objeto de la Colección. Nunca paga: ni el día
 * perdido, ni el contrato extra, ni la tienda con RO Cash (`especial-cash`), ni las copias (`retirar`).
 *
 * Protocolo (como `enviar$21` y `aoReceber$4` del cliente): RAGIDLE_EVENTO, el mismo paquete de los otros eventos (CZ 4096 / ZC 4097),
 * con `{v: 1, evento: "natal-2026", acao, …}`.
 * - pedidos: `estado` (con `blocos: ["colecao"]` trae también la Colección), `resgatar {pedido, alvo, dia?}` (`alvo`: `diaria`,
 *   `semanal` o `extra`; `dia`, AAAAMMDD, para el de otro día y el extra) y `trocar {pedido, chave}` (un objeto de la Colección);
 *   `pedido` es «n» y 15 letras al azar;
 * - respuestas: `tipo: "estado"` (la fase, el saldo `sinos`, `diaria`, `semanal`, `contratoExtra` y, en `r`, la respuesta al último
 *   pedido: `{pedido, ok, codigo, texto}`) y `tipo: "bloco"` con `bloco: "colecao"` (sus `itens`: `chave`, `nome`, `estado`
 *   `disponivel`/`possuido`, `precoSinos`, `abreEmMs`). Lo canjeado llega por el correo, que la app ya retira.
 */
object NatalDeLutie {
    const val EVENTO = "natal-2026"
    /** Hasta cuándo se gastan las Campanas: el 10-ene-2027 a la medianoche de Brasilia (`nAe` del cliente: 11-ene 03:00 UTC). */
    const val CANJE_HASTA_MS = 1_799_636_400_000L
    /** Las fases en que se reclama y se canjea (`oAe` del cliente). */
    val FASES_ABIERTAS = setOf("ativo", "so-resgate")
    private const val LETRAS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_-"

    /** Si [o] es del evento de Navidad (`corpoValido$1` del cliente, sin mirar la fase). */
    fun esDelNatal(o: JSONObject): Boolean = o.optInt("v") == 1 && o.optString("evento") == EVENTO

    /** El número de un pedido, como `novoPedido$2` del cliente. */
    fun nuevoPedido(azar: Random = Random.Default): String = "n" + (1..15).map { LETRAS[azar.nextInt(64)] }.joinToString("")

    fun pedirEstado(conColeccion: Boolean = false): ByteArray =
        pedido(JSONObject().put("acao", "estado").apply { if (conColeccion) put("blocos", org.json.JSONArray().put("colecao")) })

    fun reclamar(premio: Premio, pedido: String): ByteArray =
        pedido(JSONObject().put("acao", "resgatar").put("pedido", pedido).put("alvo", premio.alvo).apply { premio.dia?.let { put("dia", it) } })

    fun canjear(chave: String, pedido: String): ByteArray = pedido(JSONObject().put("acao", "trocar").put("pedido", pedido).put("chave", chave))

    private fun pedido(o: JSONObject): ByteArray {
        val p = JSONObject().put("v", 1).put("evento", EVENTO)
        o.keys().forEach { p.put(it, o.get(it)) }
        return Armar.json(EventoDelJuego.CZ, p.toString())
    }

    /** Un premio listo para reclamar: [alvo] `diaria`, `semanal` o `extra`; [dia] (AAAAMMDD) para el de otro día y el extra. */
    data class Premio(val alvo: String, val dia: Int?, val campanas: Int) {
        val clave get() = "$alvo:${dia ?: 0}"
        fun texto(): String = when (alvo) {
            "semanal" -> "el contrato de la semana"
            "extra" -> "el contrato extra"
            else -> if (dia == null) "el Contrato del día" else "el contrato del ${dia % 100}/${dia / 100 % 100}"
        } + if (campanas > 0) " ($campanas Campanas)" else ""
    }

    /** La respuesta a un pedido (`r`). */
    data class Respuesta(val pedido: String, val ok: Boolean, val codigo: String, val texto: String)

    /** Un objeto de la Colección. */
    data class Objeto(val chave: String, val nombre: String, val estado: String, val precio: Int, val abreEnMs: Long) {
        val disponible get() = estado == "disponivel" && precio > 0
    }

    sealed interface Mensaje

    data class Estado(val fase: String, val campanas: Int?, val premios: List<Premio>, val respuesta: Respuesta?) : Mensaje {
        val abierto get() = fase in FASES_ABIERTAS
    }

    data class Coleccion(val objetos: List<Objeto>) : Mensaje

    /** El JSON de RAGIDLE_EVENTO si es del evento de Navidad; null si es de otro evento o no se entiende. */
    fun leer(t: String): Mensaje? = try { leer(JSONObject(t)) } catch (e: Exception) { null }

    fun leer(o: JSONObject): Mensaje? {
        if (!esDelNatal(o)) return null
        return when (o.optString("tipo")) {
            "bloco" -> if (o.optString("bloco") != "colecao") null else Coleccion(objetos(o))
            "estado" -> {
                val fase = o.optString("fase").ifEmpty { "ativo" }
                val r = o.optJSONObject("r")?.let { Respuesta(it.optString("pedido"), it.optBoolean("ok"), it.optString("codigo"), it.optString("texto")) }
                Estado(fase, if (o.has("sinos") && !o.isNull("sinos")) o.optInt("sinos") else null, if (fase in FASES_ABIERTAS) premios(o) else emptyList(), r)
            }
            else -> null
        }
    }

    private fun objetos(o: JSONObject): List<Objeto> {
        val a = o.optJSONArray("itens") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val it = a.optJSONObject(i) ?: return@mapNotNull null
            val chave = it.optString("chave"); val nome = it.optString("nome")
            if (chave.isEmpty() || nome.isBlank()) null
            else Objeto(chave, nome, it.optString("estado"), Math.round(it.optDouble("precoSinos", 0.0)).toInt(), it.optLong("abreEmMs", 0L))
        }
    }

    private fun diaValido(d: Int): Boolean = try {
        d in 19700101..99991231 && java.time.LocalDate.of(d / 10000, d / 100 % 100, d % 100).let { true }
    } catch (e: Exception) { false }

    /** Las Campanas del contrato de hoy (`sinosDoResgateDeHoje` del cliente): `sinosProntos` o, si no viene, las de sus partes listas. */
    private fun campanasDeHoy(d: JSONObject): Int {
        if (d.has("sinosProntos") && !d.isNull("sinosProntos")) return maxOf(0, Math.round(d.optDouble("sinosProntos", 0.0)).toInt())
        val partes = d.optJSONArray("partes")
        if (partes != null) return (0 until partes.length()).mapNotNull { partes.optJSONObject(it) }
            .filter { it.optString("estado") == "pronta" }.sumOf { Math.round(it.optDouble("sinos", 0.0)).toInt() }
        return Math.round(d.optDouble("sinos", 0.0)).toInt()
    }

    /** Lo listo para reclamar (`todosOsPremiosProntos` del cliente): el de hoy, el semanal, el extra y los de días pasados. */
    private fun premios(o: JSONObject): List<Premio> {
        val l = ArrayList<Premio>()
        val diaria = o.optJSONObject("diaria")
        if (diaria?.optString("estado") == "pronta") l += Premio("diaria", null, campanasDeHoy(diaria))
        o.optJSONObject("semanal")?.takeIf { it.optString("estado") == "pronta" }?.let { l += Premio("semanal", null, Math.round(it.optDouble("sinos", 0.0)).toInt()) }
        o.optJSONObject("contratoExtra")?.takeIf { it.optString("estado") == "pronta" && it.optJSONArray("objetivos") != null && diaValido(it.optInt("dia")) }
            ?.let { l += Premio("extra", it.optInt("dia"), maxOf(0, Math.round(it.optDouble("sinos", 0.0)).toInt())) }
        val vistos = HashSet<Int>().apply { diaria?.optInt("dia")?.let { add(it) } }
        val antes = diaria?.optJSONArray("prontasDeAntes")
        val deAntes = (0 until (antes?.length() ?: 0)).mapNotNull { antes?.optJSONObject(it) }.mapNotNull { p ->
            val dia = p.optInt("dia"); val campanas = Math.round(p.optDouble("sinos", 0.0)).toInt()
            if (!diaValido(dia) || campanas <= 0 || !vistos.add(dia)) null else Premio("diaria", dia, campanas)
        }.sortedByDescending { it.dia }
        return l + deAntes
    }
}

/**
 * Cuándo pedir el estado de la Navidad, qué reclamar y qué canjear. El estado se pide cada 30 min; lo listo se reclama todo junto (sin
 * repetir un premio en 2 min); con Campanas, se pide la Colección (cada 30 min o si cambió el saldo) y se canjea un objeto a la vez, el
 * más barato que alcance, hasta el [NatalDeLutie.CANJE_HASTA_MS]. Un objeto rechazado se deja: el que ya es suyo o no se canjea, para
 * siempre; el trabado, hasta que abra; sin Campanas, hasta que cambie el saldo; lo demás (el correo lleno…), 30 min.
 */
class CampanasDeLutie(private val azar: Random = Random.Default) {
    /** Lo último que hizo, en palabras (para el diagnóstico, que lo lee desde otro hilo). */
    @Volatile var ultimo: String? = null
        private set
    private var estadoPedidoEn = NUNCA
    private var coleccionPedidaEn = NUNCA
    private var campanas: Int? = null
    private var campanasDeLaColeccion: Int? = null
    private var abierto = false
    private val reclamados = HashMap<String, Long>()
    /** Lo pedido y sin respuesta: número del pedido → qué era («premio» o la clave del objeto). */
    private val enCurso = HashMap<String, Pair<String, String>>()
    private var canjeEnCursoDesde = NUNCA
    /** Los objetos rechazados: clave → hasta cuándo no se intentan ([Long.MAX_VALUE], nunca; [HASTA_QUE_CAMBIE], hasta otro saldo). */
    private val rechazados = HashMap<String, Long>()
    private val rechazadosConSaldo = HashMap<String, Int?>()

    fun tocaPedir(ahora: Long) = ahora - estadoPedidoEn >= CADA_MS
    fun pedido(ahora: Long) { estadoPedidoEn = ahora }

    /** Lo que se manda al llegar el estado, y lo que se dice en el registro. */
    data class Paso(val pedidos: List<ByteArray>, val lineas: List<String>)

    fun alEstado(e: NatalDeLutie.Estado, ahora: Long): Paso {
        val pedidos = ArrayList<ByteArray>(); val lineas = ArrayList<String>()
        abierto = e.abierto
        e.respuesta?.let { r -> enCurso.remove(r.pedido)?.let { (que, nombre) -> alResponder(que, nombre, r, ahora, lineas) } }
        if (e.campanas != null) campanas = e.campanas
        if (!e.abierto) return Paso(pedidos, lineas)
        reclamados.entries.removeAll { ahora - it.value > REPETIR_MS }
        val ahoraSi = e.premios.filter { it.clave !in reclamados }
        ahoraSi.forEach { p ->
            reclamados[p.clave] = ahora
            val n = NatalDeLutie.nuevoPedido(azar)
            enCurso[n] = "premio" to p.texto()
            pedidos += NatalDeLutie.reclamar(p, n)
        }
        if (ahoraSi.isNotEmpty()) lineas += "Navidad: reclamo ${ahoraSi.joinToString(", ") { it.texto() }}.".also { ultimo = it }
        // Con Campanas, la Colección (cada 30 min o con otro saldo), mientras se puedan gastar.
        val c = campanas ?: 0
        if (ahoraSi.isEmpty() && c > 0 && ahora < NatalDeLutie.CANJE_HASTA_MS && ahora - canjeEnCursoDesde > SOLTURA_MS &&
            (campanasDeLaColeccion != c || ahora - coleccionPedidaEn >= CADA_MS) && ahora - coleccionPedidaEn >= SOLTURA_MS) {
            coleccionPedidaEn = ahora
            pedidos += NatalDeLutie.pedirEstado(conColeccion = true)
        }
        return Paso(pedidos, lineas)
    }

    fun alColeccion(col: NatalDeLutie.Coleccion, ahora: Long): Paso {
        val c = campanas ?: return Paso(emptyList(), emptyList())
        campanasDeLaColeccion = c
        if (!abierto || ahora >= NatalDeLutie.CANJE_HASTA_MS || ahora - canjeEnCursoDesde <= SOLTURA_MS) return Paso(emptyList(), emptyList())
        rechazados.entries.removeAll { (k, hasta) -> if (hasta == HASTA_QUE_CAMBIE) rechazadosConSaldo[k] != c else ahora >= hasta }
        val o = col.objetos.filter { it.disponible && it.precio <= c && it.chave !in rechazados && (it.abreEnMs <= 0 || it.abreEnMs <= ahora) }
            .minByOrNull { it.precio } ?: return Paso(emptyList(), emptyList())
        canjeEnCursoDesde = ahora
        val n = NatalDeLutie.nuevoPedido(azar)
        val nombre = Recogidas.comoEnElJuego(o.nombre)
        enCurso[n] = o.chave to nombre
        val linea = "Navidad: canjeo $nombre por ${o.precio} Campanas (tengo $c)."
        ultimo = linea
        return Paso(listOf(NatalDeLutie.canjear(o.chave, n)), listOf(linea))
    }

    private fun alResponder(que: String, nombre: String, r: NatalDeLutie.Respuesta, ahora: Long, lineas: MutableList<String>) {
        if (que == "premio") {
            if (!r.ok) lineas += "Navidad: no pude reclamar $nombre${porque(r)}."
            return
        }
        canjeEnCursoDesde = NUNCA
        if (r.ok) {
            lineas += "Navidad: $nombre es tuyo; llega por el correo.".also { ultimo = it }
            coleccionPedidaEn = NUNCA
            return
        }
        when (r.codigo) {
            "ja-tem", "parte-desligada", "teto" -> rechazados[que] = Long.MAX_VALUE
            "bloqueado" -> rechazados[que] = ahora + 6 * 3_600_000L
            "sem-sinos" -> { rechazados[que] = HASTA_QUE_CAMBIE; rechazadosConSaldo[que] = campanas }
            else -> rechazados[que] = ahora + CADA_MS
        }
        lineas += "Navidad: no pude canjear $nombre${porque(r)}.".also { ultimo = it }
    }

    private fun porque(r: NatalDeLutie.Respuesta): String {
        val t = when (r.codigo) {
            "ja-tem" -> "ya es tuyo"
            "bloqueado" -> "todavía está trabado"
            "sem-sinos" -> "faltan Campanas"
            "correio-cheio" -> "el correo está lleno"
            "ocupado" -> "el servidor está ocupado"
            else -> Recogidas.comoEnElJuego(r.texto).ifBlank { r.codigo }
        }
        return if (t.isBlank()) "" else " ($t)"
    }

    companion object {
        private const val NUNCA = Long.MIN_VALUE / 4
        private const val HASTA_QUE_CAMBIE = Long.MIN_VALUE
        const val CADA_MS = 30 * 60_000L
        const val REPETIR_MS = 120_000L
        /** Lo que espera una respuesta antes de volver a intentar (`Zje` y `gMe` del cliente: 10 s). */
        const val SOLTURA_MS = 10_000L
    }
}
