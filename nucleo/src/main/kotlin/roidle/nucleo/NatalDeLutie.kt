package roidle.nucleo

import org.json.JSONObject
import kotlin.random.Random

/**
 * La Navidad Perdida de Lutie (juego 1.2.0, del 18-dic-2026 a las 18:00 de Brasilia al 03-ene-2027; app v1.286, Angel: «Ok hazlo»).
 * Cazando (con Dormir no cuenta) avanza solo el Contrato del día, y cumplido paga Campanas de Lutie, que se gastan hasta el 10-ene en la
 * Colección de Navidad (objetos sin atributos: 12, y 15 desde la 1.2.7) y en la Tienda de Campanas (objetos de juego, con límite por cuenta). El contrato no se
 * acepta: avanza con la caza. Lo que la app hace sola es lo que el jugador tendría que tocar en la ventana del evento: «Reclamar todo» y,
 * con Campanas suficientes, gastarlas en este orden (v1.293, Angel: «compra primero el mineral»): el Oridecon y el Elunium de la Cuenta
 * de la Tienda de Campanas (5 de 100 de cada uno en el evento; mientras falte alguno, las Campanas se guardan para él), las Galletas de
 * jengibre que se vayan a comer (3 por día; [BonoDeExp.GALLETA]) y la Colección. Los boletos, las Monedas de MVP y el Sello de Runa de la
 * tienda no los compra. Nunca paga: ni el día perdido, ni el contrato extra, ni la tienda con RO Cash (`especial-cash`), ni las copias
 * (`retirar`).
 *
 * Protocolo (como `enviar$21` y `aoReceber$4` del cliente): RAGIDLE_EVENTO, el mismo paquete de los otros eventos (CZ 4096 / ZC 4097),
 * con `{v: 1, evento: "natal-2026", acao, …}`.
 * - pedidos: `estado` (con `blocos: ["colecao"]` trae también la Colección), `resgatar {pedido, alvo, dia?}` (`alvo`: `diaria`, `atrasado`,
 *   `semanal` o `extra`; `dia`, AAAAMMDD, para el de otro día y el extra) y `trocar {pedido, chave}` (un objeto de la Colección, una
 *   línea de la Tienda de Campanas o la Galleta: el mismo pedido, `obterComSinos` del cliente); `pedido` es «n» y 15 letras al azar;
 * - respuestas: `tipo: "estado"` (la fase, el saldo `sinos`, `diaria`, `semanal`, `contratoExtra`, `partes` —con `partes.loja.ligada`
 *   false la tienda entera está en pausa— y, en `r`, la respuesta al último pedido: `{pedido, ok, codigo, texto}`) y `tipo: "bloco"` con
 *   `bloco: "colecao"`: sus `itens` (`chave`, `nome`, `estado` `disponivel`/`possuido`, `precoSinos`, `abreEmMs`), `lojaDeSinos` (la
 *   Tienda de Campanas: `chave`, `itemId`, `nome`, `quantidade`, `precoSinos`, `limite`, `restantes`, `presoA`) y `loja` (la Galleta:
 *   `chave`, `itemId`, `nome`, `precoSinos`, `limiteDoDia`, `compradosHoje`, `valeAteMs`). Lo comprado llega por el correo, que la app
 *   ya retira.
 */
object NatalDeLutie {
    const val EVENTO = "natal-2026"
    /** Hasta cuándo se gastan las Campanas: el 10-ene-2027 a la medianoche de Brasilia (`nAe` del cliente: 11-ene 03:00 UTC). */
    const val CANJE_HASTA_MS = 1_799_636_400_000L
    /** Las fases en que se reclama y se canjea (`oAe` del cliente). */
    val FASES_ABIERTAS = setOf("ativo", "so-resgate")
    /** El mineral de refino de la Tienda de Campanas: el Oridecon y el Elunium de la Cuenta (y sus paquetes, y los comunes). */
    val MINERALES = setOf(984, 985, 9000124, 9000125, 9000126, 9000127, 9000128, 9000129)
    /** La receta de la Fábrica de Regalos (`eNe` del cliente) y el contador donde quedan los hechos (`uR`). */
    const val REGALO = "presente-restaurado"
    const val REGALOS = "presente"
    /** Los materiales del evento (`LL` del cliente), con su nombre en el juego. Son contadores de la cuenta, no objetos de la mochila. */
    val MATERIALES = linkedMapOf("papel" to "Papel de Regalo", "laco" to "Lazo de Regalo", "meia" to "Calcetín Agujereado", "cristal" to "Cristal Cantor")
    /** Desde qué fase del evento abre la Fábrica (`VF` del cliente). */
    const val ETAPA_DE_LA_FABRICA = 2
    private const val BRASILIA_MS = -3 * 3_600_000L
    private const val DIA_MS = 86_400_000L
    private const val LETRAS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_-"

    /** Si [o] es del evento de Navidad (`corpoValido$1` del cliente, sin mirar la fase). */
    fun esDelNatal(o: JSONObject): Boolean = o.optInt("v") == 1 && o.optString("evento") == EVENTO

    /** El número de un pedido, como `novoPedido$2` del cliente. */
    fun nuevoPedido(azar: Random = Random.Default): String = "n" + (1..15).map { LETRAS[azar.nextInt(64)] }.joinToString("")

    fun pedirEstado(conColeccion: Boolean = false): ByteArray =
        pedido(JSONObject().put("acao", "estado").apply { if (conColeccion) put("blocos", org.json.JSONArray().put("colecao")) })

    /** El estado con la receta de la Fábrica de Regalos. */
    fun pedirFabrica(): ByteArray = pedido(JSONObject().put("acao", "estado").put("blocos", org.json.JSONArray().put("fabrica")))

    /** Fabricar [cantidad] Regalos Restaurados (`fabricar` del cliente): gasta solo materiales del evento. */
    fun fabricar(cantidad: Int, pedido: String): ByteArray =
        pedido(JSONObject().put("acao", "fabricar").put("pedido", pedido).put("chave", REGALO).put("quantidade", cantidad))

    fun reclamar(premio: Premio, pedido: String): ByteArray =
        pedido(JSONObject().put("acao", "resgatar").put("pedido", pedido).put("alvo", premio.alvo).apply { premio.dia?.let { put("dia", it) } })

    fun canjear(chave: String, pedido: String): ByteArray = pedido(JSONObject().put("acao", "trocar").put("pedido", pedido).put("chave", chave))

    private fun pedido(o: JSONObject): ByteArray {
        val p = JSONObject().put("v", 1).put("evento", EVENTO)
        o.keys().forEach { p.put(it, o.get(it)) }
        return Armar.json(EventoDelJuego.CZ, p.toString())
    }

    /**
     * Un premio listo para reclamar: [alvo] `diaria`, `semanal`, `extra` o `atrasado` (un día perdido recuperado gratis cazando, 1.2.3); [dia]
     * (AAAAMMDD) para el de otro día, el extra y el atrasado.
     */
    data class Premio(val alvo: String, val dia: Int?, val campanas: Int) {
        val clave get() = "$alvo:${dia ?: 0}"
        fun texto(): String = when (alvo) {
            "semanal" -> "el contrato de la semana"
            "extra" -> "el contrato extra"
            "atrasado" -> "el día recuperado ${(dia ?: 0) % 100}/${(dia ?: 0) / 100 % 100}"
            else -> if (dia == null) "el Contrato del día" else "el contrato del ${dia % 100}/${dia / 100 % 100}"
        } + if (campanas > 0) " ($campanas Campanas)" else ""
    }

    /** La respuesta a un pedido (`r`). */
    data class Respuesta(val pedido: String, val ok: Boolean, val codigo: String, val texto: String)

    /** Un objeto de la Colección. */
    data class Objeto(val chave: String, val nombre: String, val estado: String, val precio: Int, val abreEnMs: Long) {
        val disponible get() = estado == "disponivel" && precio > 0
    }

    /**
     * Una línea de la Tienda de Campanas (`lojaDeSinosDaColecao` del cliente): [cantidad] de [itemId] por [precio] Campanas; quedan
     * [restantes] de las [limite] del evento.
     */
    data class Oferta(val chave: String, val itemId: Int, val nombre: String, val cantidad: Int, val precio: Int, val limite: Int, val restantes: Int) {
        /** El Oridecon o el Elunium (de la Cuenta): lo primero que se compra (v1.293). */
        val esMineral get() = itemId in MINERALES || sinAcentos(nombre).let { "oridecon" in it || "elunium" in it }
        /**
         * Lo de las plazas y los MVP (v1.334), en el orden en que se compra después del mineral y la Galleta: 0, el Boleto de la Plaza de
         * EXP; 1, la Moneda de MVP; 2, el Boleto de la Plaza de MVP. null = otra cosa (el Sello de Runa no se compra).
         */
        val ordenDeMvp: Int? get() = sinAcentos(nombre).let { n ->
            when {
                itemId == Praca.BOLETO_DE_EXP || "praca de exp" in n -> 0
                itemId == Praca.MONEDA_DE_MVP || "moeda de mvp" in n -> 1
                itemId == Praca.BOLETO_DE_MVP || "praca de mvp" in n -> 2
                else -> null
            }
        }
    }

    /** La Galleta de jengibre de la tienda (`biscoitoDaLoja` del cliente): [hoy] de las [limite] de hoy ya compradas; se come hasta [valeHastaMs]. */
    data class Galleta(val chave: String, val itemId: Int, val nombre: String, val precio: Int, val limite: Int, val hoy: Int, val valeHastaMs: Long)

    sealed interface Mensaje

    data class Estado(val fase: String, val campanas: Int?, val premios: List<Premio>, val respuesta: Respuesta?,
                      /** `partes.loja.ligada` false (`lojaEmPausa` del cliente): no se compra nada, ni en la Colección. */
                      val tiendaEnPausa: Boolean = false,
                      /** Los materiales y los Regalos Restaurados de la cuenta (`materiais`), y la fase del evento, de 1 a 4 (`etapa`). */
                      val materiales: Map<String, Int> = emptyMap(), val etapa: Int = 1,
                      /** La versión de la receta de la Fábrica (`versoes.fabrica`); null = el servidor no la ofrece. */
                      val versionDeLaFabrica: String? = null) : Mensaje {
        val abierto get() = fase in FASES_ABIERTAS
        /** La Fábrica solo trabaja con el evento activo (con `so-resgate` está cerrada) y desde su fase. */
        val fabricaAbierta get() = fase == "ativo" && etapa >= ETAPA_DE_LA_FABRICA && versionDeLaFabrica != null
    }

    /** La receta de la Fábrica (`receitaDoBloco` del cliente): lo que gasta y da cada una, y cuántas deja hacer el servidor. */
    data class Fabrica(val costo: Map<String, Int>, val da: Int, val maximo: Int) : Mensaje {
        /** Cuántas salen con [tengo] (`vistaDaFabrica` del cliente). */
        fun alcanza(tengo: Map<String, Int>): Int = minOf(maximo, costo.minOf { (k, n) -> (tengo[k] ?: 0) / n }).coerceAtLeast(0)
    }

    data class Coleccion(val objetos: List<Objeto>, val tienda: List<Oferta> = emptyList(), val galleta: Galleta? = null) : Mensaje

    /** Cuándo empieza el día siguiente en Brasilia (el límite de la Galleta vuelve a medianoche, como el Contrato del día). */
    fun mananaMs(ahora: Long): Long = (Math.floorDiv(ahora + BRASILIA_MS, DIA_MS) + 1) * DIA_MS - BRASILIA_MS

    /** El JSON de RAGIDLE_EVENTO si es del evento de Navidad; null si es de otro evento o no se entiende. */
    fun leer(t: String): Mensaje? = try { leer(JSONObject(t)) } catch (e: Exception) { null }

    fun leer(o: JSONObject): Mensaje? {
        if (!esDelNatal(o)) return null
        return when (o.optString("tipo")) {
            "bloco" -> when (o.optString("bloco")) {
                "colecao" -> Coleccion(objetos(o), tienda(o), galleta(o))
                "fabrica" -> fabrica(o)
                else -> null
            }
            "estado" -> {
                val fase = o.optString("fase").ifEmpty { "ativo" }
                val r = o.optJSONObject("r")?.let { Respuesta(it.optString("pedido"), it.optBoolean("ok"), it.optString("codigo"), it.optString("texto")) }
                Estado(fase, if (o.has("sinos") && !o.isNull("sinos")) o.optInt("sinos") else null, if (fase in FASES_ABIERTAS) premios(o) else emptyList(), r,
                    tiendaEnPausa = o.optJSONObject("partes")?.optJSONObject("loja")?.opt("ligada") == false,
                    materiales = o.optJSONObject("materiais")?.let { m -> (MATERIALES.keys + REGALOS).associateWith { sinDecimales(m.opt(it)) } } ?: emptyMap(),
                    etapa = entero(o.opt("etapa")).coerceIn(1, 4),
                    versionDeLaFabrica = o.optJSONObject("versoes")?.opt("fabrica")?.takeIf { it != JSONObject.NULL }?.toString())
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

    /** `inteiro$18` del cliente: un número (o un texto con número) redondeado, nunca menos de 0. */
    private fun entero(v: Any?): Int {
        val d = when (v) { is Number -> v.toDouble(); is String -> v.trim().toDoubleOrNull() ?: 0.0; is Boolean -> if (v) 1.0 else 0.0; else -> 0.0 }
        return if (d.isFinite()) Math.round(d).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt() else 0
    }

    /** `inteiroOuZero` del cliente: como [entero], pero sin redondear hacia arriba (medio material no es uno). */
    private fun sinDecimales(v: Any?): Int {
        val d = when (v) { is Number -> v.toDouble(); is String -> v.trim().toDoubleOrNull() ?: 0.0; else -> 0.0 }
        return if (d.isFinite() && d > 0) Math.floor(d).coerceAtMost(Int.MAX_VALUE.toDouble()).toInt() else 0
    }

    /** Null si no trae la receta del regalo o pide algo que no es un material del evento: ahí el cliente tampoco deja fabricar. */
    private fun fabrica(o: JSONObject): Fabrica? {
        val a = o.optJSONArray("receitas") ?: return null
        val x = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.firstOrNull { it.optString("chave") == REGALO } ?: return null
        val c = x.optJSONObject("custo") ?: return null
        val costo = c.keys().asSequence().associateWith { sinDecimales(c.opt(it)) }
        val da = sinDecimales(x.optJSONObject("produz")?.opt(REGALOS))
        return if (costo.isEmpty() || da == 0 || costo.any { (k, n) -> k !in MATERIALES || n == 0 }) null
        else Fabrica(costo, da, sinDecimales(x.opt("maximo")))
    }

    private fun texto(v: Any?): String? = (v as? String)?.takeIf { it.isNotBlank() }

    /** `vinculoDoPresoA` del cliente: a quién queda atado (null = no se sabe y la línea no se muestra). */
    private fun vinculo(presoA: Any?): String? = (presoA as? String)?.takeIf { it == "personagem" || it == "conta" }

    /** La Tienda de Campanas, como `lojaDeSinosDaColecao` del cliente (sin precio, límite, cantidad o a quién queda atado, no va). */
    private fun tienda(o: JSONObject): List<Oferta> {
        val a = o.optJSONArray("lojaDeSinos") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val x = a.optJSONObject(i) ?: return@mapNotNull null
            val chave = texto(x.opt("chave")) ?: return@mapNotNull null
            val nome = texto(x.opt("nome")) ?: return@mapNotNull null
            val precio = entero(x.opt("precoSinos")); val limite = entero(x.opt("limite")); val cantidad = entero(x.opt("quantidade"))
            if (precio <= 0 || limite <= 0 || cantidad <= 0 || vinculo(x.opt("presoA")) == null) null
            else Oferta(chave, entero(x.opt("itemId")), nome, cantidad, precio, limite, minOf(limite, entero(x.opt("restantes"))))
        }
    }

    /** La Galleta, como `biscoitoDaLoja` del cliente: la primera de `loja` con clave, nombre, precio y límite del día. */
    private fun galleta(o: JSONObject): Galleta? {
        val a = o.optJSONArray("loja") ?: return null
        val x = (0 until a.length()).mapNotNull { a.optJSONObject(it) }.firstOrNull {
            texto(it.opt("chave")) != null && texto(it.opt("nome")) != null && entero(it.opt("precoSinos")) > 0 && entero(it.opt("limiteDoDia")) > 0
        } ?: return null
        // Atada a otro que no sea el personaje o la cuenta: el cliente no la vende (`compraDoBiscoito`).
        if (x.has("presoA") && texto(x.opt("presoA")) != null && vinculo(x.opt("presoA")) == null) return null
        val limite = entero(x.opt("limiteDoDia"))
        return Galleta(x.getString("chave"), entero(x.opt("itemId")), x.getString("nome"), entero(x.opt("precoSinos")), limite,
            minOf(limite, entero(x.opt("compradosHoje"))), (x.opt("valeAteMs") as? Number)?.toLong() ?: 0L)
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

    /**
     * Lo listo para reclamar (`todosOsPremiosProntos` del cliente): el de hoy, el semanal, el extra, los de días pasados y (1.2.3,
     * `atrasadosDoRetrato`) los días perdidos que la caza ya recuperó gratis (`atrasados.dias` con `estado: "pronta"`), del más nuevo al
     * más viejo y, el mismo día, primero el contrato de ese día.
     */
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
        }
        val hoy = diaria?.optInt("dia")
        val dias = o.optJSONObject("atrasados")?.optJSONArray("dias")
        val vistosAtrasados = HashSet<Int>()
        val atrasados = (0 until (dias?.length() ?: 0)).mapNotNull { dias?.optJSONObject(it) }.mapNotNull { d ->
            val dia = d.optInt("dia"); val campanas = maxOf(0, Math.round(d.optDouble("sinos", 0.0)).toInt())
            if (!diaValido(dia) || !vistosAtrasados.add(dia) || d.optString("estado") != "pronta" || campanas <= 0 || dia == hoy) null
            else Premio("atrasado", dia, campanas)
        }
        return l + (deAntes + atrasados).sortedWith(compareByDescending<Premio> { it.dia }.thenBy { if (it.alvo == "diaria") 0 else 1 })
    }
}

/**
 * Cuándo pedir el estado de la Navidad, qué reclamar y en qué gastar las Campanas. El estado se pide cada 30 min; lo listo se reclama
 * todo junto (sin repetir un premio en 2 min); con Campanas, se pide la Colección (cada 30 min o si cambió el saldo), que trae también la
 * Tienda de Campanas, y se compra una cosa a la vez hasta el [NatalDeLutie.CANJE_HASTA_MS], en este orden (v1.293):
 * 1. el mineral de la Tienda de Campanas (el Oridecon y el Elunium de la Cuenta), el que más quede por comprar; mientras quede alguno y
 *    no alcancen las Campanas, se guardan para él (no si el servidor lo rechazó por otra cosa que el saldo: no traba lo demás);
 * 2. la Galleta de jengibre, si se va a comer: la EXP de base todavía sube, hay menos de [GALLETAS_DE_RESERVA] en la mochila y todavía se
 *    come (hasta el 10-ene); 3 por día;
 * 3. lo de las plazas y los MVP (v1.334, Angel: «La número 6 me interesa»): los Boletos de la Plaza de EXP, después las Monedas de MVP
 *    y después los Boletos de la Plaza de MVP ([NatalDeLutie.Oferta.ordenDeMvp]); mientras quede alguno y no alcancen las Campanas, se
 *    guardan para el que sigue (la Galleta se sigue comprando). El Sello de Runa no se compra;
 * 4. el objeto más barato de la Colección (lo de antes de la v1.293).
 * En los últimos [ULTIMOS_DIAS_MS] ya no se guarda nada (no van a llegar más Campanas): de cada paso, lo que alcance.
 * Con la tienda en pausa no se compra nada. Lo rechazado se deja: lo que ya es suyo, no se vende o llegó a su límite del evento, para
 * siempre; la Galleta que llegó a las de hoy, hasta la medianoche de Brasilia; lo trabado o en pausa, 6 h; sin Campanas, hasta que cambie
 * el saldo; lo demás (el correo lleno…), 30 min.
 *
 * La Fábrica de Regalos (v1.326, Angel: «haz lo del Taller»): con el evento activo y desde la fase 2, pide la receta y hace todos los
 * Regalos Restaurados que alcancen, un pedido a la vez. Gasta solo materiales del evento, que no sirven para otra cosa; los regalos cuentan
 * para la meta de la semana y, desde el 25-dic, para el Árbol de Lutie.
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
    private var tiendaEnPausa = false
    private val reclamados = HashMap<String, Long>()
    /** Un pedido sin respuesta: [que], «premio» o la clave del objeto; [tienda], de la Tienda de Campanas o la Galleta (se compra). */
    private class Pedido(val que: String, val nombre: String, val tienda: Boolean = false, val galleta: Boolean = false)
    /** Lo pedido y sin respuesta, por número de pedido. */
    private val enCurso = HashMap<String, Pedido>()
    private var canjeEnCursoDesde = NUNCA
    /** Los objetos rechazados: clave → hasta cuándo no se intentan ([Long.MAX_VALUE], nunca; [HASTA_QUE_CAMBIE], hasta otro saldo). */
    private val rechazados = HashMap<String, Long>()
    private val rechazadosConSaldo = HashMap<String, Int?>()
    /** El saldo con que se dijo que se guardan las Campanas (para el mineral o lo de los MVP; para decirlo una vez por saldo). */
    private var guardandoCon: Int? = null

    /** La Fábrica de Regalos: la receta y su versión, cuándo se pidió, lo que hay para gastar y desde cuándo se puede volver a fabricar. */
    private var receta: NatalDeLutie.Fabrica? = null
    private var versionDeLaReceta: String? = null
    private var versionPedida: String? = null
    private var recetaPedidaEn = NUNCA
    private var materiales: Map<String, Int> = emptyMap()
    private var fabricaAbierta = false
    private var fabricaNoAntes = NUNCA

    fun tocaPedir(ahora: Long) = ahora - estadoPedidoEn >= CADA_MS
    fun pedido(ahora: Long) { estadoPedidoEn = ahora }

    /** Lo que se manda al llegar el estado, y lo que se dice en el registro. */
    data class Paso(val pedidos: List<ByteArray>, val lineas: List<String>)

    fun alEstado(e: NatalDeLutie.Estado, ahora: Long): Paso {
        val pedidos = ArrayList<ByteArray>(); val lineas = ArrayList<String>()
        abierto = e.abierto
        tiendaEnPausa = e.tiendaEnPausa
        materiales = e.materiales
        fabricaAbierta = e.fabricaAbierta
        e.respuesta?.let { r -> enCurso.remove(r.pedido)?.let { p -> alResponder(p, r, ahora, lineas) } }
        if (e.campanas != null) campanas = e.campanas
        if (!e.abierto) return Paso(pedidos, lineas)
        reclamados.entries.removeAll { ahora - it.value > REPETIR_MS }
        val ahoraSi = e.premios.filter { it.clave !in reclamados }
        ahoraSi.forEach { p ->
            reclamados[p.clave] = ahora
            val n = NatalDeLutie.nuevoPedido(azar)
            enCurso[n] = Pedido("premio", p.texto())
            pedidos += NatalDeLutie.reclamar(p, n)
        }
        if (ahoraSi.isNotEmpty()) lineas += "Navidad: reclamo ${ahoraSi.joinToString(", ") { it.texto() }}.".also { ultimo = it }
        // Con Campanas, la Colección y la tienda (cada 30 min o con otro saldo), mientras se puedan gastar y la tienda no esté en pausa.
        val c = campanas ?: 0
        if (ahoraSi.isEmpty() && c > 0 && !tiendaEnPausa && ahora < NatalDeLutie.CANJE_HASTA_MS && ahora - canjeEnCursoDesde > SOLTURA_MS &&
            (campanasDeLaColeccion != c || ahora - coleccionPedidaEn >= CADA_MS) && ahora - coleccionPedidaEn >= SOLTURA_MS) {
            coleccionPedidaEn = ahora
            pedidos += NatalDeLutie.pedirEstado(conColeccion = true)
        }
        // La Fábrica: la receta (si es otra versión, o si no llegó, cada 30 min) y, con ella, lo que alcance.
        if (fabricaAbierta && e.versionDeLaFabrica != versionDeLaReceta) {
            receta = null
            if (versionPedida != e.versionDeLaFabrica || ahora - recetaPedidaEn >= CADA_MS) {
                versionPedida = e.versionDeLaFabrica; recetaPedidaEn = ahora
                pedidos += NatalDeLutie.pedirFabrica()
            }
        } else fabricar(ahora).let { pedidos += it.pedidos; lineas += it.lineas }
        return Paso(pedidos, lineas)
    }

    /** Llegó la receta de la Fábrica de Regalos. */
    fun alFabrica(f: NatalDeLutie.Fabrica, ahora: Long): Paso {
        receta = f; versionDeLaReceta = versionPedida
        return fabricar(ahora)
    }

    private fun fabricar(ahora: Long): Paso {
        val nada = Paso(emptyList(), emptyList())
        val f = receta ?: return nada
        if (!fabricaAbierta || ahora < fabricaNoAntes) return nada
        val n = f.alcanza(materiales)
        if (n <= 0) return nada
        // Hasta que conteste (o 10 s, como el cliente) no se manda otro: el saldo de materiales todavía es el de antes.
        fabricaNoAntes = ahora + SOLTURA_MS
        val pedido = NatalDeLutie.nuevoPedido(azar)
        val que = regalos(n * f.da)
        enCurso[pedido] = Pedido(FABRICA, que)
        val gasto = NatalDeLutie.MATERIALES.filterKeys { it in f.costo }.map { (k, nombre) -> "${f.costo.getValue(k) * n} $nombre" }.joinToString(", ")
        val linea = "Navidad: fabrico $que en la Fábrica de Regalos ($gasto)."
        ultimo = linea
        return Paso(listOf(NatalDeLutie.fabricar(n, pedido)), listOf(linea))
    }

    private fun regalos(n: Int) = if (n == 1) "1 Regalo Restaurado" else "$n Regalos Restaurados"

    /**
     * Llegó la Colección (con la Tienda de Campanas): compra lo primero del orden que alcance. [galletas]: las Galletas de jengibre sin comer
     * en la mochila; [comeGalletas]: la EXP de base todavía sube (en el tope, la Galleta no suma nada).
     */
    fun alColeccion(col: NatalDeLutie.Coleccion, ahora: Long, galletas: Int = 0, comeGalletas: Boolean = true): Paso {
        val c = campanas ?: return Paso(emptyList(), emptyList())
        campanasDeLaColeccion = c
        if (!abierto || tiendaEnPausa || ahora >= NatalDeLutie.CANJE_HASTA_MS || ahora - canjeEnCursoDesde <= SOLTURA_MS) return Paso(emptyList(), emptyList())
        rechazados.entries.removeAll { (k, hasta) -> if (hasta == HASTA_QUE_CAMBIE) rechazadosConSaldo[k] != c else ahora >= hasta }
        // 1. El mineral (Angel: «compra primero el mineral»): el que más quede por comprar; si no alcanza, las Campanas se guardan para él.
        // Una línea rechazada por otra cosa que el saldo (el correo lleno, la pausa…) no frena lo demás mientras espera.
        // En los últimos días ya no se guarda (v1.334): no llegan más Campanas y las que sobren se pierden el 10-ene.
        val seGuarda = ahora < NatalDeLutie.CANJE_HASTA_MS - ULTIMOS_DIAS_MS
        val minerales = col.tienda.filter { it.esMineral && it.restantes > 0 && rechazados[it.chave].let { r -> r == null || r == HASTA_QUE_CAMBIE } }
        minerales.filter { it.precio <= c && it.chave !in rechazados }.maxByOrNull { it.restantes }?.let { o ->
            val nombre = (if (o.cantidad > 1) "${o.cantidad} " else "") + Recogidas.comoEnElJuego(o.nombre)
            return comprar(o.chave, Pedido(o.chave, nombre, tienda = true), ahora,
                "Navidad: compro $nombre por ${o.precio} Campanas en la Tienda de Campanas (tengo $c; van ${o.limite - o.restantes + 1} de ${o.limite}).")
        }
        if (minerales.isNotEmpty() && seGuarda) {
            val proximo = minerales.minOf { it.precio }
            if (guardandoCon == c) return Paso(emptyList(), emptyList())
            guardandoCon = c
            val linea = "Navidad: guardo las Campanas para el mineral de la Tienda de Campanas (tengo $c; el próximo cuesta $proximo)."
            ultimo = linea
            return Paso(emptyList(), listOf(linea))
        }
        // 2. La Galleta de jengibre, si se va a comer.
        col.galleta?.takeIf { g ->
            comeGalletas && galletas < GALLETAS_DE_RESERVA && g.hoy < g.limite && g.precio <= c && g.chave !in rechazados &&
                ahora < minOf(BonoDeExp.GALLETA_HASTA_MS, g.valeHastaMs.takeIf { it > 0 } ?: Long.MAX_VALUE)
        }?.let { g ->
            val nombre = if (g.itemId == BonoDeExp.GALLETA) BonoDeExp.nombre(BonoDeExp.GALLETA) else Recogidas.comoEnElJuego(g.nombre)
            return comprar(g.chave, Pedido(g.chave, nombre, tienda = true, galleta = true), ahora,
                "Navidad: compro una $nombre por ${g.precio} Campanas en la Tienda de Campanas (tengo $c; hoy van ${g.hoy + 1} de ${g.limite}).")
        }
        // 3. Lo de las plazas y los MVP (v1.334): los Boletos de la Plaza de EXP, las Monedas de MVP y los Boletos de la Plaza de MVP, en ese
        // orden; si para el que sigue no alcanza, las Campanas se guardan para él (en los últimos días, el primero que alcance).
        val deMvp = col.tienda.filter { it.ordenDeMvp != null && !it.esMineral && it.restantes > 0 && rechazados[it.chave].let { r -> r == null || r == HASTA_QUE_CAMBIE } }
            .sortedBy { it.ordenDeMvp }
        (if (seGuarda) deMvp.firstOrNull() else deMvp.firstOrNull { it.precio <= c && it.chave !in rechazados })?.let { o ->
            val suyo = Recogidas.comoEnElJuego(o.nombre)
            if (o.precio <= c && o.chave !in rechazados) {
                val nombre = if (o.cantidad > 1) "${o.cantidad} $suyo" else (if (o.ordenDeMvp == 1) "una " else "un ") + suyo
                return comprar(o.chave, Pedido(o.chave, nombre, tienda = true), ahora,
                    "Navidad: compro $nombre por ${o.precio} Campanas en la Tienda de Campanas (tengo $c; van ${o.limite - o.restantes + 1} de ${o.limite}).")
            }
            if (guardandoCon == c) return Paso(emptyList(), emptyList())
            guardandoCon = c
            val linea = "Navidad: guardo las Campanas para ${if (o.ordenDeMvp == 1) "la" else "el"} $suyo de la Tienda de Campanas (tengo $c; cuesta ${o.precio})."
            ultimo = linea
            return Paso(emptyList(), listOf(linea))
        }
        // 4. La Colección: el más barato que alcance.
        val o = col.objetos.filter { it.disponible && it.precio <= c && it.chave !in rechazados && (it.abreEnMs <= 0 || it.abreEnMs <= ahora) }
            .minByOrNull { it.precio } ?: return Paso(emptyList(), emptyList())
        val nombre = Recogidas.comoEnElJuego(o.nombre)
        return comprar(o.chave, Pedido(o.chave, nombre), ahora, "Navidad: canjeo $nombre por ${o.precio} Campanas (tengo $c).")
    }

    private fun comprar(chave: String, p: Pedido, ahora: Long, linea: String): Paso {
        canjeEnCursoDesde = ahora
        guardandoCon = null
        val n = NatalDeLutie.nuevoPedido(azar)
        enCurso[n] = p
        ultimo = linea
        return Paso(listOf(NatalDeLutie.canjear(chave, n)), listOf(linea))
    }

    private fun alResponder(p: Pedido, r: NatalDeLutie.Respuesta, ahora: Long, lineas: MutableList<String>) {
        if (p.que == "premio") {
            if (!r.ok) lineas += "Navidad: no pude reclamar ${p.nombre}${porque(r, p)}."
            return
        }
        if (p.que == FABRICA) {
            // El estado que trae la respuesta ya tiene los materiales gastados; aun así, el siguiente espera al otro estado.
            fabricaNoAntes = ahora + if (r.ok) SOLTURA_MS else if (r.codigo == "parte-desligada") 6 * 3_600_000L else CADA_MS
            lineas += (if (r.ok) "Navidad: fabriqué ${p.nombre} (la cuenta tiene ${materiales[NatalDeLutie.REGALOS] ?: 0})."
                else "Navidad: no pude fabricar ${p.nombre}${porque(r, p)}.").also { ultimo = it }
            return
        }
        canjeEnCursoDesde = NUNCA
        if (r.ok) {
            lineas += (if (p.tienda) "Navidad: compré ${p.nombre}; llega por el correo." else "Navidad: ${p.nombre} es tuyo; llega por el correo.").also { ultimo = it }
            coleccionPedidaEn = NUNCA
            return
        }
        when (r.codigo) {
            // La Galleta que llegó a las de hoy vuelve a medianoche; lo demás que llegó a su límite (el del evento), nunca.
            "teto" -> rechazados[p.que] = if (p.galleta) NatalDeLutie.mananaMs(ahora) else Long.MAX_VALUE
            "ja-tem" -> rechazados[p.que] = Long.MAX_VALUE
            // La tienda en pausa (v1.293; antes, nunca): se vuelve a mirar en 6 h, como lo trabado.
            "bloqueado", "parte-desligada" -> rechazados[p.que] = ahora + 6 * 3_600_000L
            "sem-sinos" -> { rechazados[p.que] = HASTA_QUE_CAMBIE; rechazadosConSaldo[p.que] = campanas }
            else -> rechazados[p.que] = ahora + CADA_MS
        }
        lineas += "Navidad: no pude ${if (p.tienda) "comprar" else "canjear"} ${p.nombre}${porque(r, p)}.".also { ultimo = it }
    }

    private fun porque(r: NatalDeLutie.Respuesta, p: Pedido): String {
        val t = when (r.codigo) {
            "ja-tem" -> "ya es tuyo"
            "bloqueado" -> "todavía está trabado"
            "sem-sinos" -> "faltan Campanas"
            "correio-cheio" -> "el correo está lleno"
            "ocupado" -> "el servidor está ocupado"
            "parte-desligada" -> if (p.que == FABRICA) "la Fábrica está en pausa" else "la tienda está en pausa"
            "teto" -> if (p.galleta) "ya compré las de hoy" else if (p.tienda) "ya compré todas las del evento" else Recogidas.comoEnElJuego(r.texto).ifBlank { r.codigo }
            else -> Recogidas.comoEnElJuego(r.texto).ifBlank { r.codigo }
        }
        return if (t.isBlank()) "" else " ($t)"
    }

    companion object {
        private const val NUNCA = Long.MIN_VALUE / 4
        private const val HASTA_QUE_CAMBIE = Long.MIN_VALUE
        /** El [Pedido.que] de la Fábrica (ninguna clave de la Colección se llama así). */
        private const val FABRICA = "fábrica"
        const val CADA_MS = 30 * 60_000L
        const val REPETIR_MS = 120_000L
        /** Lo que espera una respuesta antes de volver a intentar (`Zje` y `gMe` del cliente: 10 s). */
        const val SOLTURA_MS = 10_000L
        /** Con estas Galletas sin comer en la mochila no se compran más (v1.293): las de un día de la tienda. */
        const val GALLETAS_DE_RESERVA = 3
        /** Los últimos días antes del [NatalDeLutie.CANJE_HASTA_MS] (v1.334): ya no se guardan Campanas para lo que no alcanza. */
        const val ULTIMOS_DIAS_MS = 3 * 86_400_000L
    }
}
