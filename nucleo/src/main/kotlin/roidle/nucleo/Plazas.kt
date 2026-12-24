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
    /** MVP: los jefes de esta semana (`chefes` del catálogo, como los lee `lerPracas` del cliente), con su nombre del juego. */
    val jefes: List<String> = emptyList(),
) {
    /** Un piso de la Praça de EXP (I a IV), con su nivel y si está abierto para ti. */
    data class Faixa(val romano: String, val nivelMinimo: Int?, val aberta: Boolean, val bonusPct: Int?)

    /** Se puede entrar sin gastar nada. Con un boleto, [conBoleto]. */
    val libre: Boolean get() = motivo == null

    /**
     * Se acabó el tiempo de hoy y tiene un boleto para entrar (v1.334; `pedir-bilhete` del cliente: «o NPC Praças EXP, Zeny e MVP oferece
     * usar um (soma 30 minutos)»).
     */
    val conBoleto: Boolean get() = motivo == "pedir-bilhete" && bilhetes > 0

    /** El piso que le toca: el más alto abierto para su nivel. */
    val piso: Faixa? get() = faixas.lastOrNull { it.aberta }

    /** En palabras, para la pantalla. */
    fun texto(): String {
        val tiempo = restanteMs?.takeIf { it > 0 }?.let { " · quedan ${it / 60_000} min hoy" }.orEmpty()
        val boletos = if (bilhetes > 0) " · $bilhetes ${if (bilhetes == 1) "boleto" else "boletos"}" else ""
        val extra = when (id) {
            "exp" -> piso?.let { " · piso ${it.romano}" + (it.bonusPct?.let { b -> " (+$b % EXP)" } ?: "") }.orEmpty()
            "zeny" -> tesouro?.let { (v, t) -> " · tesoro %,d de %,d z".format(v, t) }.orEmpty()
            "mvp" -> if (jefes.isEmpty()) "" else " · esta semana: " + jefes.joinToString(", ") { Recogidas.comoEnElJuego(it) }
            else -> ""
        }
        val estado = when {
            libre -> "libre"
            motivo == "nivel" && nivelMinimo != null -> "abre en el nivel $nivelMinimo"
            else -> motivoTexto(motivo)
        }
        return "$nombre: $estado$tiempo$boletos$extra"
    }

    companion object {
        val IDS = listOf("exp", "zeny", "mvp")
        private val NOMBRES = mapOf("exp" to "Plaza de EXP", "zeny" to "Plaza de Zeny", "mvp" to "Plaza de MVP")
        /** El Boleto de la Plaza de EXP y el de la Plaza de MVP (30 min cada uno) y la Moneda de MVP (un MVP para uno solo, en Prontera). */
        const val BOLETO_DE_EXP = 9003011
        const val BOLETO_DE_MVP = 9003012
        const val MONEDA_DE_MVP = 9004000
        /**
         * Cuántas visitas con boleto hace la app por personaje y por día (v1.334): las que deja el juego (su nota de parche: «Tickets das
         * Praças por personagem: 2 Tickets de EXP e 2 de Zeny por dia, separados, em cada personagem»). Los minutos del boleto no vencen.
         */
        const val VISITAS_CON_BOLETO_POR_DIA = 2

        /** El nombre como lo muestra el juego en español (v1.252; su catálogo: «Praça de EXP» → «Plaza de EXP»); sin nombre, [NOMBRES]. */
        private fun nombreEs(nome: String, id: String): String =
            nome.takeIf { it.isNotBlank() }?.let { CatalogoOficial.compartido?.traducir(it) ?: it } ?: NOMBRES[id] ?: id

        fun motivoTexto(m: String?): String = when (m) {
            null -> "libre"
            "nivel" -> "tu nivel todavía no la abre"
            "sem-saldo" -> "se acabó el tiempo de hoy"
            "pedir-bilhete" -> "se acabó el tiempo de hoy (solo con boleto)"
            "ja-dentro-com-outro" -> "otro personaje de la cuenta está adentro"
            "teto" -> "el tesoro de hoy ya se juntó"
            "sem-chefes" -> "sin jefes ahora"
            else -> m
        }

        private fun natural(o: JSONObject, k: String): Long? =
            if (!o.has(k) || o.isNull(k)) null else o.optDouble(k, Double.NaN).takeIf { it.isFinite() && it >= 0 }?.toLong()

        /**
         * Lo que suelta la Praça de Zeny: Moneda de Poring (50 z), Bolsa de Monedas de Poring (500 z) y Barra de Midgard
         * (5.000 z). La wiki del juego: «servem só para vender ao NPC». Pesan 0, así que nunca llenan la mochila y la
         * tienda normal (al 70 %) no iba a venderlas: STRILE pasó la noche con 38.750 z en monedas y 0 zeny para flechas.
         * El Baú Secreto do Rei Poring (9003003) no va aquí: se abre, no se vende (el NPC no da nada por él).
         */
        val MONEDAS = setOf(9003000, 9003001, 9003002)
        /** El Baú Secreto do Rei Poring: «Use para abrir e ganhar zeny» (la app lo abre; el NPC paga 0). */
        const val BAUL = 9003003

        /**
         * Los mapas de ciudad del juego (mapas.json del cliente, tipo «cidade»): una ciudad nunca es una praça. v1.305: con las 8 ciudades
         * que el juego abrió el 26-nov (nota 1.0.7: Rachel, Veins, Umbala, Brasilis, Amatsu, Louyang, Ayothaya y Kunlun, con los servicios de
         * Prontera; el renacimiento puede caer en ellas), Moscovia, Lutie y sus interiores: faltaban 18 y una llegada a Kunlun durante la
         * visita a la praça contaba como haber entrado.
         */
        val CIUDADES = setOf("alberta", "alberta_in", "aldebaran", "aldeba_in", "alde_alche", "amatsu", "ayo_in01", "ayothaya", "brasilis",
            "cmd_in01", "comodo", "einbech", "einbroch", "ein_in01", "geffen", "geffen_in", "gef_tower", "gonryun", "hugel", "hu_in01",
            "in_moc_16", "in_orcs01", "in_rogue", "izlude", "izlude_in", "job_duncer", "lhz_in02", "lhz_in03", "lighthalzen", "louyang",
            "moc_prydb1", "moc_ruins", "monk_in", "morocc", "morocc_in", "moscovia", "mosk_in", "payon", "payon_in01", "payon_in02", "payon_in03",
            "prontera", "prt_cas", "prt_church", "prt_in", "que_ng", "rachel", "um_in", "umbala", "veins", "xmas", "xmas_in", "yuno",
            "yuno_in02", "yuno_in03")

        /** Lo que el NPC daría por las monedas de la praça que lleva en [mochila]. */
        fun valorMonedas(mochila: List<EnMochila>, datos: DatosDelJuego): Long =
            mochila.filter { it.itemId in MONEDAS && !it.equipado && it.cantidad > 0 }.sumOf { (datos.objeto(it.itemId)?.ventaNpc ?: 0).toLong() * it.cantidad }

        /** Desde cuánto en monedas vale el viaje a venderlas (una visita da hasta 100.000 z). */
        const val VENDER_MONEDAS_DESDE = 5_000L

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
                out += Praca(id, nombreEs(o.optString("nome"), id), natural(o, "nivelMinimo")?.toInt(),
                    natural(o, "minutosFree")?.toInt(), natural(o, "minutosVip")?.toInt(), o.optBoolean("vip", false),
                    natural(o, "restanteMs"), natural(o, "bilhetes")?.toInt() ?: 0,
                    o.optString("motivo").takeIf { o.has("motivo") && !o.isNull("motivo") && it.isNotBlank() }, faixas, tesouro,
                    if (id != "mvp") emptyList() else o.optJSONArray("chefes")?.let { c -> (0 until c.length()).mapNotNull { (c.opt(it) as? String)?.takeIf { n -> n.isNotBlank() } } } ?: emptyList())
            }
            return out.ifEmpty { null }
        }

        /** El pedido del botón «Viajar» de la pestaña Praças (CZ_RAGIDLE_CACA_ACAO): «ir» y, ya en el mapa, «chegou». */
        fun pedido(praca: String, passo: String): String = JSONObject().put("acao", "praca").put("praca", praca).put("passo", passo).toString()

        /**
         * Qué opción del menú de la Guardiã elegir (1, 2…; null = ninguna sirve). Nunca una que gaste ticket. [romano]: el
         * piso de EXP; [mortosVivos]: la variante con mortos-vivos (la línea del Acólito, que hiere con Curar).
         * [conversa]: lo que dijo la Guardiã desde «chegou»; [primerMenu]: es el primer menú de la visita. Una confirmación
         * genérica («Sim», «Entrar», «OK»…) solo vale en el primer menú y si la Guardiã no habló de tickets: en el juego,
         * cuando se acaba el tiempo y tienes ticket, ella ofrece usarlo, y un «Sim» ahí lo gastaría.
         */
        fun opcion(opciones: List<String>, praca: String, romano: String?, mortosVivos: Boolean, conversa: String = "", primerMenu: Boolean = true): Int? {
            if (tiempoAcabado(conversa)) return null
            // Sin los códigos de color del juego («^2E7D32»): el menú real es «Praça III · ^2E7D32+50% de EXP (sua)».
            val ops = opciones.map { sinAcentos(it).replace(Regex("\\^[0-9a-fA-F]{6}"), "").lowercase().trim() }
            fun conTicket(o: String) = "ticket" in o || "bilhete" in o
            fun cual(p: (String) -> Boolean): Int? = ops.indexOfFirst { !conTicket(it) && p(it) }.takeIf { it >= 0 }?.plus(1)
            if (praca == "zeny") {
                if (mortosVivos) cual { "zeny" in it && "mortos" in it }?.let { return it }
                cual { "zeny" in it && "mortos" !in it }?.let { return it }
            }
            if (praca == "exp") {
                if (mortosVivos) {
                    cual { "exp" in it && "mortos" in it }?.let { return it }
                    // En el primer menú sin la de mortos-vivos, el apoyo puro no entra a la común (Curar no hiere ahí: salía a
                    // los 3 min «sin cazar» y esperaba horas). En el menú de pisos que sigue a elegirla, sí elige su piso.
                    if (primerMenu) return null
                }
                // La Guardiã marca tu piso con «(sua)»; si no, el piso que te toca («Praça III …», en cualquier lugar del texto).
                cual { "(sua)" in it && "mortos" !in it && ("exp" in it || "praca" in it) }?.let { return it }
                romano?.lowercase()?.let { r -> cual { "mortos" !in it && ("exp" in it || "praca" in it) && Regex("(^|\\s)$r(\\s|$|·|,)").containsMatchIn(it) }?.let { return it } }
                // Un solo «Praça de EXP» sin piso.
                ops.withIndex().filter { (_, o) -> "exp" in o && "mortos" !in o && !conTicket(o) }.singleOrNull()?.let { return it.index + 1 }
            }
            // La conversación ya es de esta praça («é só confirmar»): una sola confirmación genérica («Entrar», «Sim»…), solo en
            // el primer menú y sin que la Guardiã haya hablado de tickets. Nunca una que hable de la fila («Sim, sair da fila»).
            if (!primerMenu || falaDeTicket(conversa)) return null
            val genericas = ops.withIndex().filter { (_, o) -> !conTicket(o) && "mortos" !in o && "fila" !in o && "sair" !in o &&
                (o in setOf("entrar", "sim", "confirmar", "ok", "vamos", "pode ser") || o.startsWith("entrar") || o.startsWith("sim,") || o.startsWith("quero entrar")) }
            return genericas.singleOrNull()?.index?.plus(1)
        }

        /**
         * La opción que usa un boleto (v1.334; 1, 2…; null = ninguna, o más de una y no se sabe cuál). La conversación la escribe el
         * servidor y la app no la conoce de antemano: vale la única opción que habla del boleto («ticket», «bilhete») y no es la de no
         * usarlo, comprarlo ni salir (con una por piso, la de [romano]); o, si ninguna lo nombra, un «Sim» o «Usar» solo cuando la Guardiana
         * preguntó por usar uno ([conversa]) sin hablar de comprar. Solo se pregunta cuando la visita es con boleto ([MandadoDePraca]).
         */
        fun opcionDeBoleto(opciones: List<String>, conversa: String = "", romano: String? = null): Int? {
            val ops = opciones.map { sinAcentos(it).replace(Regex("\\^[0-9a-fA-F]{6}"), "").lowercase().trim() }
            val no = Regex("(^|[^a-z])(nao|sem|cancelar|sair|voltar|depois|comprar|loja|cash)([^a-z]|$)")
            ops.withIndex().filter { (_, o) -> ("ticket" in o || "bilhete" in o) && !no.containsMatchIn(o) }.let { claras ->
                if (claras.size == 1) return claras[0].index + 1
                if (claras.size > 1) {
                    // Una por piso: la suya («(sua)») o la del piso que le toca. Si no se sabe cuál, ninguna.
                    claras.singleOrNull { "(sua)" in it.value }?.let { return it.index + 1 }
                    romano?.lowercase()?.let { r -> claras.singleOrNull { Regex("(^|\\s)$r(\\s|$|·|,)").containsMatchIn(it.value) }?.let { return it.index + 1 } }
                    return null
                }
            }
            // Ninguna opción nombra el boleto: un «Sim» o «Usar» solo, y solo si la Guardiana preguntó por usar uno. Nunca si habló de
            // comprar, de la tienda o de RO Cash: ese «Sim» podría pagar.
            val t = sinAcentos(conversa).lowercase()
            if (!falaDeTicket(t) || listOf("comprar", "cash", "loja", "rops", "pix").any { it in t } ||
                listOf("usar", "gastar", "consumir", "utilizar").none { it in t }) return null
            return ops.withIndex().filter { (_, o) -> o in setOf("sim", "usar", "confirmar", "ok") || o.startsWith("sim,") || o.startsWith("usar ") }
                .singleOrNull()?.index?.plus(1)
        }

        /** ¿La Guardiã habló de tickets? Entonces ningún «Sim» genérico (podría ser «¿usar un ticket?»). */
        fun falaDeTicket(conversa: String): Boolean = sinAcentos(conversa).lowercase().let { "ticket" in it || "bilhete" in it }

        /** ¿Dijo que se acabó el tiempo de hoy? Entonces no se elige nada: entrar sería con boleto ([opcionDeBoleto], si la visita es con uno). */
        fun tiempoAcabado(conversa: String): Boolean = sinAcentos(conversa).lowercase().let { t ->
            listOf("tempo de hoje acabou", "seu tempo acabou", "tempo acabou", "tempo esgotou", "tempo de hoje terminou", "sem tempo hoje").any { it in t }
        }

        /**
         * La opción para no entrar («Agora não», «Cancelar»…); null = ninguna (se cancela la conversación, 255). Nunca una que
         * hable de la fila: «Sair da fila» soltaría el lugar.
         */
        fun opcionSalir(opciones: List<String>): Int? {
            val ops = opciones.map { sinAcentos(it).lowercase().trim() }
            return ops.indexOfFirst { "fila" !in it && (it.startsWith("agora nao") || it == "cancelar" || it == "nao" || it == "sair" || it == "voltar") }
                .takeIf { it >= 0 }?.plus(1)
        }

        fun sinAcentos(s: String): String = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    }
}

/**
 * La praça de EXP en grupo (v1.178; Angel eligió «mantenerlos juntos»: «se supone que se deben ayudar entre sí para no dejarlos
 * atrás»). Adentro cada uno caza solo y el de apoyo casi no gana (KnightFire 687 mil EXP por hora ahí, el acólito unos 44 mil): ahí se
 * abría la brecha que lo dejaba fuera del reparto de EXP del grupo (más de 15 niveles). Dentro del reparto, el reparto parejo sube rápido
 * al de abajo (necesita mucha menos EXP por nivel).
 */
object PracaDeExpEnGrupo {
    /** Desde esta diferencia con el de menor nivel del grupo, la praça de EXP espera (la de Zeny no cambia). */
    const val DIFERENCIA = 10

    /** Por qué quien tiene [nivelPropio] no entra a la de EXP (null = puede): va [DIFERENCIA] o más arriba del menor de [delGrupo]. */
    fun motivo(nivelPropio: Int, delGrupo: List<Int>): String? {
        val menor = delGrupo.filter { it > 0 }.minOrNull() ?: return null
        val dif = nivelPropio - menor
        return if (nivelPropio > 0 && dif >= DIFERENCIA) "voy $dif niveles arriba del de menor nivel del grupo (Nv $menor)" else null
    }
}

/**
 * Un acompañante y su praça con el pase de batalla cazando (v1.173, lo pidió Angel: «uno a la vez»). Antes ninguno iba y, como el
 * pase casi nunca para, sus praças se perdían cada día (30 min de la de EXP con +50 % y la de Zeny, hasta 100 mil).
 */
object PracaDuranteElPase {
    /**
     * Por qué [quien] no va ahora a su praça con el pase cazando (null = puede ir): cuando el monstruo del pase es de su misión
     * ([necesitanElMonstruo], como los nombra el pase; null = todavía no se sabe) o cuando otro acompañante ya está en la suya o en su
     * fila ([otroEnSuPraca]): de a uno, y los demás siguen con el pase. El de apoyo puro, además, no se va mientras la principal caza
     * (esa regla es de siempre y la revisa la visita). En una salida «arriesgada» solo por las pociones ([enSalidaArriesgada], v1.255),
     * nadie del grupo del líder se va: sin el tanque o sin las curas los demás no aguantan en el mapa del mini jefe (la salida dura lo
     * que su tope del día; la praça se hace después).
     */
    fun motivo(quien: String, necesitanElMonstruo: Set<String>?, otroEnSuPraca: Boolean, enSalidaArriesgada: Boolean = false): String? = when {
        enSalidaArriesgada -> SALIDA_ARRIESGADA
        necesitanElMonstruo == null -> "el pase todavía no dice para quién es el monstruo"
        necesitanElMonstruo.any { it.equals(quien, ignoreCase = true) } -> "el pase está cazando un monstruo de mi misión"
        otroEnSuPraca -> "otro acompañante está en su plaza (durante el pase, de a uno)"
        else -> null
    }

    /** Por qué nadie del grupo del líder va a su praça en una salida arriesgada (v1.255). */
    const val SALIDA_ARRIESGADA = "en la salida arriesgada nadie del grupo del líder se va"
}

/**
 * Una visita a una praça, como la haría el jugador con el botón «Viajar»: pausa el bot, pide ir (la Guardiã de la ciudad
 * guardada), al llegar avisa «chegou» (se abre la conversación de esa praça), elige entrar (el piso que le toca; con ticket
 * solo si la visita es [conBoleto]), y adentro enciende el bot hasta que el servidor lo saque (se acabó el tiempo de hoy o el
 * tesouro). Al salir vuelve a cazar a [regreso]. Si la praça está llena (la de EXP tiene fila), vuelve a cazar y espera su turno.
 *
 * Con boleto (v1.334, Angel: «La número 6 me interesa»): se acabó el tiempo de hoy y el personaje tiene un boleto ya pagado (los de la
 * Tienda de Campanas). La Guardiana ofrece usarlo y la app elige esa opción, una sola vez por visita; después sigue como cualquier
 * visita. Si la Guardiana no lo ofrece, no entra.
 */
class MandadoDePraca(
    val praca: Praca,
    /** A dónde vuelve a cazar al salir (con su canal si se sabe). */
    val regreso: String,
    /** La variante con mortos-vivos (línea del Acólito con Curar). */
    private val mortosVivos: Boolean = false,
    /** La config para adentro (p. ej. curar como ataque en la de mortos-vivos); null = la de siempre. */
    private val configAdentro: JSONObject? = null,
    /** La config con la que vuelve a cazar (la de antes de entrar); null = la que tenga. Si se cae la conexión adentro, la sesión vuelve con esta. */
    val configAlVolver: JSONObject? = null,
    /** El piso pedido (el turno de la fila es de un piso); null = el más alto abierto para su nivel. */
    private val romanoPedido: String? = null,
    /** La visita gasta un boleto (v1.334): se acabó el tiempo de hoy y tiene uno. */
    val conBoleto: Boolean = false,
) {
    enum class Fase { PAUSAR, IR, CHEGOU, CONVERSA, ENTRAR, DENTRO, FILA, LISTO }
    /** Cómo terminó: decide cuándo se vuelve a intentar (llena, un corte o tu pausa: pronto; si no sirve para el bot: horas). */
    /**
     * [SIN_MUNICION]: se le acabó adentro y salió a comprar (el tiempo de hoy solo corre adentro: vuelve enseguida).
     * [SE_DETUVO]: cazaba y dejó de cazar (no es que la praça no sirva: se reintenta pronto).
     * [SIN_VARIANTE]: el apoyo puro pidió la de mortos-vivos y la Guardiã no la ofrece (se reintenta mañana).
     */
    /** [GRUPO] (v1.244): salió de la de EXP al quedar [PracaDeExpEnGrupo.DIFERENCIA] niveles arriba del de menor nivel del grupo. */
    enum class Resultado { BIEN, LLENA, CORTE, PAUSA, MUERTE, NO_ENTRO, NO_CAZA, SIN_MUNICION, SE_DETUVO, SIN_VARIANTE, GRUPO }
    var fase = Fase.PAUSAR
        private set
    val terminado: Boolean get() = fase == Fase.LISTO || fase == Fase.FILA
    /** El mapa de la praça (se sabe al entrar). */
    var mapaPraca: String? = null
        private set
    /** Por qué terminó (para la pantalla y para no insistir); null mientras sigue o si salió bien. */
    var fallo: String? = null
        private set
    var resultado: Resultado? = null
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
    /** Todo lo que dijo la Guardiã en esta visita (para no aceptar nunca una oferta de ticket con un «Sim»). */
    private val conversa = StringBuilder()
    private var encendidos = 0
    private var ultimoEncender = 0L
    private var cerradoEn = 0L
    /** Desde cuándo se cuentan los 3 min sin abates (al entrar o al volver a encenderlo tras tu pausa) y cuántos había. */
    private var relojAbates = 0L
    private var abatesAlReloj = 0
    private var pausadoDesde = 0L
    private var murio = false
    /** Ya cazó algo adentro (para distinguir «la praça no sirve» de «dejó de cazar»). */
    private var cazo = false
    /** En esta visita ya se eligió usar un boleto (v1.334): no se elige otro, y los 30 min quedan en la cuenta aunque después no entre. */
    var boletoUsado = false
        private set
    /** La visita era con boleto y la Guardiana no ofreció usarlo (v1.334): hoy no se vuelve a intentar con boleto (diría lo mismo). */
    var boletoSinOferta = false
        private set

    private fun pasar(m: ManosDelMandado, f: Fase) { fase = f; desde = m.ahora }
    private val conversando: Boolean get() = fase == Fase.CHEGOU || fase == Fase.CONVERSA || fase == Fase.ENTRAR

    private fun terminar(m: ManosDelMandado, motivo: String?, r: Resultado, volver: Boolean = true) {
        if (fase == Fase.LISTO) return
        fallo = motivo
        val lleno = listOf("lotada", "ocupadas", "cheia").any { it in ((motivo ?: "") + " " + ultimoTexto).lowercase() }
        resultado = if (r == Resultado.NO_ENTRO && lleno) Resultado.LLENA else r
        if (npc != 0L && fase in setOf(Fase.CONVERSA, Fase.ENTRAR)) m.enviar(TiendaPaquetes.cerrarDialogo(npc))
        fase = Fase.LISTO
        m.linea(if (motivo == null) "${praca.nombre}: listo; vuelvo a cazar a ${Lugar.base(regreso)}." else "${praca.nombre}: $motivo. Vuelvo a cazar a ${Lugar.base(regreso)}.")
        if (volver) m.volverACazar(regreso, configAlVolver)
    }

    /** Se cortó la conexión: el servidor la saca de la praça; la sesión retoma la vuelta a cazar (con [configAlVolver]). */
    fun interrumpir() { if (fase != Fase.LISTO && fase != Fase.FILA) { fallo = "se cortó la conexión"; resultado = Resultado.CORTE; fase = Fase.LISTO } }

    /** Murió adentro (los monstruos de la praça casi no atacan, pero por si acaso): al salir se dice así, no «se acabó el tiempo». */
    fun alMorir() { if (fase == Fase.DENTRO) murio = true }

    /**
     * Se le acabó la munición adentro: el bot del juego se queda parado («falta flecha») y el tiempo de hoy corre. Sale (el
     * tiempo solo cuenta adentro), compra y vuelve. Adentro no se compra: la praça es un mandado.
     */
    fun sinMunicion(m: ManosDelMandado) {
        if (fase != Fase.DENTRO) return
        terminar(m, "se me acabó la munición adentro: salgo a comprar y vuelvo (el tiempo de hoy solo corre adentro)", Resultado.SIN_MUNICION)
    }

    /**
     * En grupo, adentro de la de EXP quedó [PracaDeExpEnGrupo.DIFERENCIA] o más arriba del de menor nivel (v1.244; antes solo se miraba al
     * entrar, y adentro se subían 5 o 10 niveles de una): sale y vuelve a cazar. El tiempo de hoy solo corre adentro: lo que queda se usa
     * cuando el de abajo lo alcance.
     */
    fun porElGrupo(m: ManosDelMandado, motivo: String) {
        if (fase != Fase.DENTRO || praca.id != "exp") return
        terminar(m, "$motivo: salgo para no dejarlo fuera del reparto de EXP (lo que me queda de hoy lo uso cuando me alcance)", Resultado.GRUPO)
    }

    /**
     * En la fila, el servidor la metió solo al abrir una vaga («Quando abrir uma vaga, você entra sozinho»): sigue como
     * adentro, con su config de adentro y la de volver. Antes la app no se enteraba: al acompañante el grupo lo sacaba al
     * segundo para llevarlo con el líder, y la principal cazaba con la config de afuera.
     */
    fun entroDesdeLaFila(m: ManosDelMandado, mapa: String) {
        if (fase != Fase.FILA) return
        m.linea("${praca.nombre}: se abrió un lugar y el servidor me metió desde la fila ($mapa).")
        enFila = null
        entrar(m, mapa)
    }

    /** [pausado]: lo apagaste tú (adentro no se cuenta como que el bot no enciende). */
    fun tic(m: ManosDelMandado, botLigado: Boolean?, pausado: Boolean = false) {
        if (terminado) return
        if (desde < 0) {
            desde = m.ahora
            m.linea("${praca.nombre}: pauso el bot y voy con la Guardiana de la Plaza${if (conBoleto) " con un boleto" else ""} (${praca.texto()}).")
            m.apagarBot()
        }
        val edad = m.ahora - desde
        when (fase) {
            Fase.PAUSAR -> if (botLigado == false || edad > 8_000) {
                mapaDeLaGuardia = null
                pasar(m, Fase.IR)
                m.enviar(Armar.czCacaAcao(Praca.pedido(praca.id, "ir")))
            }
            Fase.IR -> if (edad > 30_000) terminar(m, "la Guardiana no me llevó (sin cambio de mapa en 30 s)", Resultado.NO_ENTRO)
            Fase.CHEGOU, Fase.CONVERSA -> {
                // Cerró la conversación sin elegir: si no llegó una fila en 3 s, no se entró.
                val dijo = if (ultimoTexto.isNotBlank()) " («${ultimoTexto.take(140)}»)" else ""
                if (cerradoEn > 0 && m.ahora - cerradoEn > 3_000) {
                    terminar(m, (if (boletoUsado) "usé el boleto y la Guardiana cerró la conversación sin llevarme adentro: sus 30 min quedan para la próxima visita"
                        else "la Guardiana cerró la conversación sin entrar") + dijo, Resultado.NO_ENTRO)
                    return
                }
                if (edad > 25_000) terminar(m, (if (boletoUsado) "usé el boleto y la Guardiana no me llevó adentro: sus 30 min quedan para la próxima visita"
                    else "la conversación de la plaza no se abrió") + dijo, Resultado.NO_ENTRO)
            }
            Fase.ENTRAR -> if (edad > 25_000) terminar(m, "elegí entrar pero no me llevó adentro" + (if (ultimoTexto.isNotBlank()) " («${ultimoTexto.take(140)}»)" else ""), Resultado.NO_ENTRO)
            Fase.DENTRO -> {
                if (pausado) {
                    // Lo apagaste tú: no cuenta como que el bot no enciende. Adentro el tiempo de hoy corre: si sigue apagado
                    // 2 min, se sale (lo que queda se usa otro rato).
                    if (pausadoDesde == 0L) { pausadoDesde = m.ahora; m.linea("${praca.nombre}: apagaste el bot adentro; si sigue apagado 2 min, salgo para no gastar el tiempo de hoy.") }
                    if (m.ahora - pausadoDesde > 120_000) terminar(m, "apagaste el bot adentro; salgo para no gastar el tiempo de hoy", Resultado.PAUSA)
                    return
                }
                if (pausadoDesde != 0L) { pausadoDesde = 0L; relojAbates = m.ahora; abatesAlReloj = abates; encendidos = 0; ultimoEncender = 0L }
                // Cada abate reinicia el reloj: antes solo contaba hasta el primero, y uno que dejaba de cazar a mitad de la
                // visita (sin munición, sin SP) se quedaba parado hasta que el servidor lo sacaba.
                if (abates > 0 && abates != abatesAlReloj) { abatesAlReloj = abates; relojAbates = m.ahora; cazo = true }
                // Encendió bien: la cuenta vuelve a cero (si el servidor lo apaga dos veces en la visita, a la tercera ya no sale
                // como «no caza solo ahí»).
                if (botLigado == true && encendidos > 0 && m.ahora - ultimoEncender > 5_000) encendidos = 0
                // El bot adentro: se enciende (hasta 3 veces); si no prende, la praça no sirve para el bot.
                if (botLigado != true && m.ahora - ultimoEncender > 12_000) {
                    if (encendidos >= 3) { terminar(m, "el bot no enciende adentro (no caza solo ahí)", Resultado.NO_CAZA); return }
                    encendidos++; ultimoEncender = m.ahora
                    m.encenderBot()
                }
                // Tres minutos sin un abate: si nunca cazó, la praça no sirve para su bot (p. ej. apoyo puro sin ataques); si cazaba
                // y paró, algo le falta ahora: sale para no gastar el tiempo de hoy y vuelve pronto.
                // Si ya cazó, 5 min (sentarse a recuperar SP puede tardar); si nunca cazó, 3.
                if (abates == abatesAlReloj && m.ahora - relojAbates > (if (cazo) 300_000 else 180_000)) {
                    if (cazo) terminar(m, "dejé de cazar adentro (5 min sin derrotar ninguno tras $abates monstruos); salgo para no gastar el tiempo de hoy", Resultado.SE_DETUVO)
                    else terminar(m, "3 min adentro sin cazar nada; salgo para no gastar el tiempo de hoy", Resultado.NO_CAZA)
                }
            }
            Fase.FILA, Fase.LISTO -> Unit
        }
    }

    private fun entrar(m: ManosDelMandado, mapa: String) {
        mapaPraca = mapa; adentroDesde = m.ahora; abates = 0; relojAbates = m.ahora; abatesAlReloj = 0; cazo = false
        pasar(m, Fase.DENTRO)
        m.linea("${praca.nombre}: adentro ($mapa). Enciendo el bot; salgo cuando el servidor termine mi tiempo de hoy.")
        configAdentro?.let { m.guardarConfig(it) }
        encendidos = 1; ultimoEncender = m.ahora
        m.encenderBot()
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
            // Adentro: tras elegir en el menú, o directo si el servidor la lleva sin preguntar (si no, a los 25 s salía). Solo si el
            // mapa nuevo puede ser la praça: ni de caza, ni una ciudad, ni su mapa de vuelta. Antes contaba cualquiera: si el servidor
            // la devolvía a cazar (la praça llena), la visita quedaba «adentro» en un mapa de caza y, como los abates seguían
            // llegando, nunca salía sola y la dejaba ocupada en el mandado por horas.
            // Un mapa «praca…» (como praca_exp01, el que se ve en el juego) es la praça siempre: la app responde «de caza» a lo que
            // todavía no conoce (antes de que llegue el catálogo), y sin esto una visita de verdad terminaba como «no entró».
            Fase.CHEGOU, Fase.CONVERSA, Fase.ENTRAR -> if (mapa != mapaDeLaGuardia) {
                if (Lugar.base(mapa).startsWith("praca") ||
                    m.esMapaDeCaza(mapa) != true && Lugar.base(mapa) !in Praca.CIUDADES && Lugar.base(mapa) != Lugar.base(regreso)) entrar(m, mapa)
                else terminar(m, "el servidor me llevó a $mapa y no a la plaza" + (if (ultimoTexto.isNotBlank()) " («${ultimoTexto.take(140)}»)" else ""), Resultado.NO_ENTRO)
            }
            Fase.DENTRO -> if (mapa != mapaPraca) {
                val min = (m.ahora - adentroDesde) / 60_000
                if (murio) terminar(m, "morí adentro (el servidor me llevó a $mapa tras $min min y $abates monstruos)", Resultado.MUERTE)
                else {
                    m.linea("${praca.nombre}: el servidor me sacó a $mapa tras $min min y $abates monstruos (se acabó el tiempo de hoy o el tesoro).")
                    terminar(m, null, Resultado.BIEN)
                }
            }
            else -> Unit
        }
    }

    fun alAbate() { if (fase == Fase.DENTRO) abates++ }

    fun dialogo(m: ManosDelMandado, gid: Long, texto: String) {
        if (!conversando) return
        npc = gid
        if (texto.isNotBlank()) {
            ultimoTexto = texto.trim()
            conversa.append(' ').append(ultimoTexto)
            if (conversa.length > 4_000) conversa.delete(0, conversa.length - 4_000)
            m.linea("${praca.nombre} — Guardiana: «${ultimoTexto.take(200)}»")
        }
        if (fase == Fase.CHEGOU) pasar(m, Fase.CONVERSA)
    }

    /** «Siguiente» del diálogo: se avanza (hasta 6 veces; no gasta nada). */
    fun siguiente(m: ManosDelMandado, gid: Long) {
        if (!conversando) return
        npc = gid
        if (fase == Fase.CHEGOU) pasar(m, Fase.CONVERSA)
        if (siguientes >= 6) return
        siguientes++
        m.enviar(Escritor(6).u16(185).u32(gid).bytes())
    }

    fun menu(m: ManosDelMandado, gid: Long, texto: String) {
        if (!conversando) return
        npc = gid
        val opciones = texto.trimEnd('\u0000').split(':').map { it.trim() }.filter { it.isNotEmpty() }
        // Con boleto (v1.334): la Guardiana ofrece usarlo y se elige esa opción, una vez por visita. Lo dicho hasta aquí (se acabó el
        // tiempo, la oferta) queda contestado: el menú que siga (el piso) se elige como en cualquier visita, sin otro boleto.
        if (conBoleto && !boletoUsado) Praca.opcionDeBoleto(opciones, conversa.toString(), romanoPedido ?: praca.piso?.romano)?.takeIf { it <= 254 }?.let { i ->
            m.linea("${praca.nombre}: uso un boleto (30 min más): elijo «${opciones[i - 1]}».")
            boletoUsado = true
            conversa.setLength(0)
            cerradoEn = 0L
            m.enviar(Escritor(7).u16(184).u32(gid).u8(i).bytes())
            pasar(m, Fase.CONVERSA)
            return
        }
        val dicho = conversa.toString()
        if (Praca.tiempoAcabado(dicho)) {
            // Se acabó su tiempo de hoy: entrar sería con boleto. Sin uno para esta visita (o si la Guardiana no ofrece usarlo), se cancela
            // sin elegir nada.
            m.enviar(Escritor(7).u16(184).u32(gid).u8(Praca.opcionSalir(opciones) ?: 255).bytes())
            boletoSinOferta = conBoleto
            terminar(m, if (conBoleto) "la Guardiana dice que se acabó el tiempo de hoy y no encuentro la opción para usar el boleto (opciones: ${opciones.joinToString(" / ")})"
                else "la Guardiana dice que se acabó el tiempo de hoy; sin boleto no entro («${ultimoTexto.take(140)}»)", Resultado.NO_ENTRO)
            return
        }
        val i = Praca.opcion(opciones, praca.id, romanoPedido ?: praca.piso?.romano, mortosVivos, dicho, primerMenu = !elegida)
        if (i == null || i > 254) {
            val salir = Praca.opcionSalir(opciones)
            m.enviar(Escritor(7).u16(184).u32(gid).u8(salir ?: 255).bytes())
            if (mortosVivos && praca.id == "exp" && !elegida && opciones.none { "mortos" in Praca.sinAcentos(it).lowercase() })
                terminar(m, "la Guardiana no ofrece la de no muertos (un apoyo puro no caza en la común: Curar no hiere ahí); pruebo la de Zeny y esta mañana", Resultado.SIN_VARIANTE)
            else terminar(m, "el menú de la Guardiana no tiene una opción segura para entrar${if (boletoUsado) "" else " sin boleto"} (opciones: ${opciones.joinToString(" / ")})", Resultado.NO_ENTRO)
            return
        }
        m.linea("${praca.nombre}: elijo «${opciones[i - 1]}».")
        elegida = true
        m.enviar(Escritor(7).u16(184).u32(gid).u8(i).bytes())
        // Puede venir otro menú (el piso tras elegir mortos-vivos): se sigue en la conversación hasta cambiar de mapa.
        pasar(m, Fase.ENTRAR)
    }

    fun cerrado(m: ManosDelMandado, gid: Long) {
        if (!conversando) return
        m.enviar(TiendaPaquetes.cerrarDialogo(gid))
        if (fase != Fase.ENTRAR) cerradoEn = m.ahora
    }

    /**
     * ZC_RAGIDLE_FILA_DA_PRACA (4124) con `posicao`: la Praça de EXP está llena y quedó en la fila. Solo cuenta cuando llega
     * en la conversación de la de EXP (el servidor la repite cada vez que avanza la fila: ya en fila solo se anota el lugar;
     * antes cada aviso volvía a mandarla a cazar a su mapa viejo, aunque ya la hubieran movido). En fila vuelve a cazar: el
     * tiempo no corre mientras espera y se puede estar en cualquier mapa (conectado).
     */
    fun fila(m: ManosDelMandado, posicion: Int?) {
        if (posicion == null) return
        if (fase == Fase.FILA) { enFila = posicion; return }
        if (praca.id != "exp" || !conversando) return
        enFila = posicion
        if (npc != 0L) m.enviar(TiendaPaquetes.cerrarDialogo(npc))
        m.linea("${praca.nombre}: está llena; quedé en la fila (lugar $posicion). Vuelvo a cazar y entro cuando me toque.")
        fase = Fase.FILA
        m.volverACazar(regreso, configAlVolver)
    }

    companion object {
        /** La línea del Acólito (Acólito, Sacerdote, Monje y sus versiones): la Guardiã le ofrece las de mortos-vivos. */
        fun lineaAcolito(claseId: Int?): Boolean = claseId in setOf(4, 8, 15, 4005, 4009, 4016, 4027, 4031, 4038)
        /** El piso en romano (el turno de la fila llega con su número). */
        fun romano(faixa: Int): String? = mapOf(1 to "I", 2 to "II", 3 to "III", 4 to "IV")[faixa]
    }
}

/**
 * Las visitas a la Plaza de EXP con boleto (v1.334, Angel: «La número 6 me interesa»): cuándo toca una y cuántas van hoy por personaje. Los
 * boletos son los que el personaje ya tiene (los de la Tienda de Campanas llegan por el correo): la app nunca compra uno con dinero real.
 */
class VisitasConBoleto {
    /** Por personaje: la medianoche de Brasilia en que termina su día y cuántas visitas con boleto van. */
    private val porPersonaje = HashMap<String, Pair<Long, Int>>()

    fun hoy(nombre: String, ahora: Long): Int = porPersonaje[nombre.lowercase()]?.takeIf { it.first == NatalDeLutie.mananaMs(ahora) }?.second ?: 0

    fun anotar(nombre: String, ahora: Long) { porPersonaje[nombre.lowercase()] = NatalDeLutie.mananaMs(ahora) to hoy(nombre, ahora) + 1 }

    /** La Guardiana no ofreció usar el boleto ([MandadoDePraca.boletoSinOferta]): hoy ya no se intenta otra con boleto. */
    fun noMasHoy(nombre: String, ahora: Long) { porPersonaje[nombre.lowercase()] = NatalDeLutie.mananaMs(ahora) to Praca.VISITAS_CON_BOLETO_POR_DIA }

    /**
     * La Plaza de EXP de [pracas], si [nombre] puede entrar ahora con un boleto: se acabó su tiempo de hoy y tiene uno ([Praca.conBoleto]),
     * puede ir a la de EXP ([puedeLaDeExp]: las reglas de siempre, el grupo y el apoyo puro), no está esperando por una visita que salió mal
     * ([esperaHasta]) y hoy van menos de [Praca.VISITAS_CON_BOLETO_POR_DIA]. La de Zeny y la de MVP, no.
     */
    fun plaza(pracas: List<Praca>, nombre: String, puedeLaDeExp: Boolean, ahora: Long, esperaHasta: Long): Praca? =
        pracas.firstOrNull { it.id == "exp" }?.takeIf { puedeLaDeExp && it.conBoleto && ahora >= esperaHasta && hoy(nombre, ahora) < Praca.VISITAS_CON_BOLETO_POR_DIA }
}

/** En una línea, cómo están las praças de un personaje (para BOT y el diagnóstico). */
object ResumenDePracas {
    /** [monedas] (v1.334): las Monedas de MVP de su mochila. */
    fun texto(pracas: List<Praca>?, activa: MandadoDePraca?, fila: Pair<Int, Int>?, ahora: Long, monedas: Int = 0): String {
        activa?.takeIf { it.fase == MandadoDePraca.Fase.DENTRO }?.let { v ->
            return "adentro de la ${v.praca.nombre} (${(ahora - v.adentroDesde) / 60_000} min, ${v.abates} monstruos)"
        }
        activa?.takeIf { !it.terminado }?.let { v -> return "yendo a la ${v.praca.nombre} (${v.fase.name.lowercase()})" }
        fila?.let { (piso, lugar) -> return "en la fila de la Plaza de EXP ${mapOf(1 to "I", 2 to "II", 3 to "III", 4 to "IV")[piso] ?: ""}: lugar $lugar (entra cuando le toque)" }
        val l = pracas ?: return "el servidor aún no mandó las plazas (llegan con el catálogo de mapas)"
        val ultima = activa?.takeIf { it.terminado }?.let { v -> " · última: ${v.praca.nombre}" + (v.fallo?.let { " — $it" } ?: if (v.abates > 0) " (${v.abates} monstruos)" else "") }.orEmpty()
        // La de MVP (v1.334), solo cuando tiene con qué entrar (tiempo o boletos): la app todavía no va; el diagnóstico la trae siempre ([mvp]).
        return l.filter { it.id != "mvp" || it.libre || it.bilhetes > 0 }.joinToString(" · ") { it.texto() } +
            (if (monedas > 0) " · " + monedasDeMvp(monedas) else "") + ultima
    }

    private fun monedasDeMvp(n: Int) = "$n ${if (n == 1) "Moneda" else "Monedas"} de MVP"

    /**
     * Lo de los MVP de un personaje, para el diagnóstico (v1.334): la Plaza de MVP (su nivel, sus boletos y los jefes de la semana) y sus
     * Monedas de MVP. Desde la v1.335 la app las usa sola ([SalaDeMvp]); a la Plaza de MVP todavía no entra. "" = el servidor no mandó la
     * plaza y no tiene Monedas.
     */
    fun mvp(pracas: List<Praca>?, monedas: Int): String = listOfNotNull(pracas?.firstOrNull { it.id == "mvp" }?.texto(),
        if (monedas > 0) monedasDeMvp(monedas) + " (se usan en Prontera, cada una para un MVP a solas; la app elige el más fácil de la semana, desde el nivel 70)" else null).joinToString(" · ")
}
