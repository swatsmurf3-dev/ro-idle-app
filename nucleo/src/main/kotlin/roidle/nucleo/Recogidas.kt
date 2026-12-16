package roidle.nucleo

import org.json.JSONObject

/**
 * Lo que el juego deja esperando a que alguien lo recoja (v1.211).
 *
 * **El correo.** Ahí llega lo de los cupones (la app los canjea en todas las cuentas, y el juego dice «os itens e o zeny chegam pelo
 * correio»), el kit de bienvenida, los dos minerales que manda la Kafra al cambiar de clase, lo que no cupo en la mochila (la Presença,
 * el botín de un MVP) y el zeny que devuelven el Cofre, la Sala de MVP o la Torre. Nada de eso se usa mientras no se retira. El juego
 * avisa con el sobre de la barra (ZC_RODEX_ICON, 0x09e7: 1 = hay cartas sin leer) y la ventana del correo lo retira todo con «Coletar
 * todos» (RAGIDLE_CORREIO_ACAO 4054 {acao: coletar-todos}). El servidor contesta (RAGIDLE_CORREIO 4055) cuántas cartas retiró, cuánto
 * zeny y cuáles quedaron y por qué: por el peso o por el tope de zeny.
 *
 * **La Presença.** En los meses con evento de presença, cada día se recoge un premio («Todo jogador recebe — basta recolher»). La
 * ventana pide el estado (RAGIDLE_PRESENCA_ACAO 4063 {acao: pedir}) y recoge el del día ({acao: recolher}); el servidor manda el estado
 * (RAGIDLE_PRESENCA 4062, versión 1): si se puede recoger, qué día es y, al recoger, lo que dio y si fue a la mochila o al correo.
 */
object Recogidas {
    const val ZC_SOBRE_DEL_CORREO = 0x09e7
    const val CZ_CORREIO_ACAO = 4054
    const val ZC_CORREIO = 4055
    const val ZC_PRESENCA = 4062
    const val CZ_PRESENCA_ACAO = 4063

    fun retirarElCorreo(): ByteArray = Armar.json(CZ_CORREIO_ACAO, JSONObject().put("acao", "coletar-todos").toString())
    fun pedirPresenca(): ByteArray = Armar.json(CZ_PRESENCA_ACAO, JSONObject().put("acao", "pedir").toString())
    fun recogerPresenca(): ByteArray = Armar.json(CZ_PRESENCA_ACAO, JSONObject().put("acao", "recolher").toString())

    /** Una carta que quedó en el correo: su título y el motivo («peso», «zeny» o vacío). */
    data class Quedo(val titulo: String, val motivo: String)

    /** La respuesta a «Coletar todos». */
    data class Retiro(val cartas: Int, val zeny: Long, val quedaron: List<Quedo>) {
        /** Quedó algo por el peso: hasta que baje, volver a pedir no trae nada. */
        val porPeso get() = quedaron.any { it.motivo == "peso" }

        fun texto(): String {
            val retiradas = when (cartas) {
                0 -> "no había nada que retirar"
                1 -> "retiré lo de 1 carta"
                else -> "retiré lo de $cartas cartas"
            } + if (zeny > 0) " (${"%,d".format(zeny)} zeny)" else ""
            if (quedaron.isEmpty()) return "$retiradas."
            val grupos = quedaron.groupBy { it.motivo }.entries.joinToString("; ") { (motivo, cartas) ->
                val cuantas = if (cartas.size == 1) "1 quedó" else "${cartas.size} quedaron"
                val porque = when (motivo) { "peso" -> " por el peso"; "zeny" -> " por el tope de zeny"; else -> "" }
                "$cuantas$porque: " + cartas.joinToString(", ") { it.titulo.ifBlank { "sin título" } }
            }
            return "$retiradas; $grupos."
        }
    }

    /** La respuesta de RAGIDLE_CORREIO a «coletar-todos»; null si es otra acción o no se entiende. */
    fun leerRetiro(t: String): Retiro? = try {
        val o = JSONObject(t)
        if (o.optString("acao") != "coletar-todos") null
        else {
            val m = o.optJSONArray("mantidas")
            val quedaron = (0 until (m?.length() ?: 0)).mapNotNull { i ->
                m?.optJSONObject(i)?.let { Quedo(comoEnElJuego(it.optString("titulo").trim()), it.optString("motivo").trim()) }
            }
            Retiro(maxOf(0, o.optInt("coletadas")), maxOf(0L, o.optLong("zenyTotal")), quedaron)
        }
    } catch (e: Exception) { null }

    /** El estado de la Presença. [recogido]: lo que dio la última recogida, ya en palabras; [recusa]: por qué no se pudo. */
    data class Presenca(val puedeRecoger: Boolean, val dia: Int, val recogido: String?, val alCorreo: Boolean, val recusa: String?)

    fun leerPresenca(t: String): Presenca? = try {
        val o = JSONObject(t)
        if (o.optInt("v") != 1) null
        else {
            val r = o.optJSONObject("recolhido")
            val itens = r?.optJSONArray("itens")
            val dio = (0 until (itens?.length() ?: 0)).mapNotNull { i ->
                itens?.optJSONObject(i)?.let { x ->
                    val nombre = x.optString("nome").ifBlank { x.optString("item") }.trim()
                    if (nombre.isEmpty()) null else "${x.optInt("quantidade", 1)}× ${comoEnElJuego(nombre)}"
                }
            }
            Presenca(
                puedeRecoger = o.optBoolean("podeRecolher"),
                dia = o.optInt("diaDeHoje"),
                recogido = r?.let { "día ${it.optInt("dia")}: " + dio.joinToString(", ").ifEmpty { "sin detalle" } },
                alCorreo = r?.optString("destino") == "correio",
                recusa = o.optString("recusa").trim().ifEmpty { null },
            )
        }
    } catch (e: Exception) { null }

    /**
     * Un texto del servidor (el título de una carta, un objeto, una misión) como lo ve quien juega en español (v1.252): con el catálogo
     * del juego; lo que el juego deja en portugués, tal cual.
     */
    fun comoEnElJuego(t: String): String = if (t.isBlank()) t else CatalogoOficial.compartido?.traducir(t) ?: t

    /** El rechazo de la Presença en palabras (los textos de la ventana del juego). */
    fun recusaPresenca(codigo: String): String = when (codigo) {
        "ja-recebeu-hoje" -> "ya recogí el premio de hoy"
        "periodo-esgotado" -> "ya recogí todos los días de este mes"
        "sem-espaco" -> "no cabe en la mochila y el correo está lleno"
        else -> "el juego no lo dejó ($codigo)"
    }
}

/**
 * Cuándo retirar el correo. El sobre del juego llega al entrar y cada vez que llega una carta; la app retira 5 s después (para no
 * mezclarse con lo que llega al entrar al mapa) y no más de una vez cada 2 min. Si después del retiro siguen quedando cartas sin leer
 * (una carta sin nada, o algo que no cupo), vuelve a probar a la hora, o antes si llega una carta nueva.
 */
class Buzon {
    /** El sobre del juego: hay cartas sin leer. */
    var hayCartas = false
        private set
    /** Lo último que se retiró, en palabras (para el diagnóstico, que lo lee desde otro hilo). */
    @Volatile var ultimo: String? = null
        private set
    private var avisoEn = NUNCA
    private var pedidoEn = NUNCA
    private var retiradoEn = NUNCA
    private var esperando = false

    fun alSobre(hay: Boolean, ahora: Long) {
        // El sobre que llega justo después de un retiro es el eco de ese retiro, no una carta nueva.
        if (hay && ahora - maxOf(pedidoEn, retiradoEn) > ECO_MS) avisoEn = ahora
        hayCartas = hay
    }

    /** Toca mandar «Coletar todos». */
    fun toca(ahora: Long): Boolean {
        if (!hayCartas) return false
        if (esperando && ahora - pedidoEn < SIN_RESPUESTA_MS) return false
        if (ahora - pedidoEn < ENTRE_PEDIDOS_MS) return false
        if (avisoEn > maxOf(retiradoEn, pedidoEn)) return ahora - avisoEn >= DEMORA_MS
        return ahora - maxOf(retiradoEn, pedidoEn) >= REINTENTO_MS
    }

    fun pedido(ahora: Long) { pedidoEn = ahora; esperando = true }

    fun alRetirar(r: Recogidas.Retiro, ahora: Long) {
        esperando = false
        retiradoEn = ahora
        ultimo = r.texto()
    }

    /** Al cambiar de servidor de mapa: el sobre vuelve a llegar al entrar. */
    fun alReconectar() { hayCartas = false; esperando = false }

    companion object {
        private const val NUNCA = Long.MIN_VALUE / 4
        const val DEMORA_MS = 5_000L
        const val ENTRE_PEDIDOS_MS = 120_000L
        const val SIN_RESPUESTA_MS = 60_000L
        const val REINTENTO_MS = 3_600_000L
        const val ECO_MS = 15_000L
    }
}

/**
 * Cuándo pedir y recoger la Presença: se pide el estado al entrar y cada 3 h (los días cambian con la sesión abierta); si se puede
 * recoger, se recoge una vez (y no de nuevo antes de 10 min, por si el estado tarda en llegar). Sin evento de presença el servidor no
 * manda nada o manda que no se puede recoger.
 */
class Presencia {
    /** Lo último de la Presença, en palabras (para el diagnóstico, que lo lee desde otro hilo). */
    @Volatile var ultimo: String? = null
        private set
    private var pedidaEn = NUNCA
    private var recogidaEn = NUNCA
    private var puede = false

    fun tocaPedir(ahora: Long) = ahora - pedidaEn >= CADA_MS
    fun pedida(ahora: Long) { pedidaEn = ahora }

    /** Llegó el estado: devuelve si toca recogerla ya. */
    fun alEstado(p: Recogidas.Presenca, ahora: Long): Boolean {
        puede = p.puedeRecoger
        p.recogido?.let { ultimo = "Asistencia: recogí el $it" + if (p.alCorreo) " (no cupo en la mochila: fue al correo)." else "." }
        if (p.recusa != null && !p.puedeRecoger) ultimo = "Asistencia: ${Recogidas.recusaPresenca(p.recusa)}."
        return puede && ahora - recogidaEn >= REPETIR_MS
    }

    fun recogida(ahora: Long) { recogidaEn = ahora; puede = false }

    companion object {
        private const val NUNCA = Long.MIN_VALUE / 4
        const val CADA_MS = 3 * 3_600_000L
        const val REPETIR_MS = 600_000L
    }
}

/**
 * Los eventos con fecha del juego (v1.211): RAGIDLE_EVENTO (CZ 4096 y ZC 4097, JSON con v: 1). Mientras un evento está «ativo», sus
 * misiones del día y de la semana, cumplidas, y sus baúles listos pagan monedas del evento, pero solo si alguien toca «Resgatar» en la
 * ventana del evento. Como el cliente: el día (o la semana) se manda solo si no es el de hoy (o la actual).
 */
object EventoDelJuego {
    const val CZ = 4096
    const val ZC = 4097

    fun pedirEstado(): ByteArray = pedido(JSONObject().put("acao", "estado"))

    private fun pedido(o: JSONObject): ByteArray {
        val conVersion = JSONObject().put("v", 1)
        o.keys().forEach { conVersion.put(it, o.get(it)) }
        return Armar.json(CZ, conVersion.toString())
    }

    /** Algo listo para recoger: [clave] lo distingue (para no pedirlo dos veces), [texto] lo dice y [pedido] lo recoge. */
    data class ParaRecoger(val clave: String, val texto: String, val pedido: ByteArray)

    /** El estado de un evento: su fase («ativo», «so-loja»…) y lo que hay para recoger (nada fuera de «ativo»). */
    data class Estado(val fase: String, val paraRecoger: List<ParaRecoger>)

    private fun cumplida(m: JSONObject) = !m.optBoolean("resgatada") && m.optDouble("progresso", 0.0) >= m.optDouble("meta", Double.MAX_VALUE)
    private fun listo(b: JSONObject?) = b != null && b.optBoolean("pronto") && !b.optBoolean("resgatado")

    fun leer(t: String): Estado? = try {
        val o = JSONObject(t)
        if (o.optInt("v") != 1) null
        else {
            val fase = o.optString("fase")
            val l = ArrayList<ParaRecoger>()
            if (fase == "ativo") {
                val dias = o.optJSONArray("dias")
                for (i in 0 until (dias?.length() ?: 0)) {
                    val d = dias?.optJSONObject(i) ?: continue
                    val dia = d.optInt("dia")
                    val hoy = d.optBoolean("hoje")
                    val diarias = d.optJSONArray("diarias")
                    for (j in 0 until (diarias?.length() ?: 0)) {
                        val m = diarias?.optJSONObject(j) ?: continue
                        val id = m.optString("id")
                        if (id.isEmpty() || !cumplida(m)) continue
                        val p = JSONObject().put("acao", "resgatar").put("alvo", "diaria").put("id", id)
                        if (!hoy) p.put("dia", dia)
                        l += ParaRecoger("diaria:$dia:$id", "la misión «${Recogidas.comoEnElJuego(m.optString("titulo").ifBlank { m.optString("descricao").ifBlank { id } })}» del día $dia", pedido(p))
                    }
                    if (listo(d.optJSONObject("bau"))) {
                        val p = JSONObject().put("acao", "resgatar").put("alvo", "bau")
                        if (!hoy) p.put("dia", dia)
                        l += ParaRecoger("bau:$dia", "el cofre del día $dia", pedido(p))
                    }
                }
                val semanas = o.optJSONObject("semanal")?.optJSONArray("semanas")
                for (i in 0 until (semanas?.length() ?: 0)) {
                    val s = semanas?.optJSONObject(i) ?: continue
                    val semana = s.optInt("semana")
                    val actual = s.optBoolean("atual")
                    val misiones = s.optJSONArray("missoes")
                    for (j in 0 until (misiones?.length() ?: 0)) {
                        val m = misiones?.optJSONObject(j) ?: continue
                        val id = m.optString("id")
                        if (id.isEmpty() || !cumplida(m)) continue
                        val p = JSONObject().put("acao", "resgatar").put("alvo", "semanal").put("id", id)
                        if (!actual) p.put("semana", semana)
                        l += ParaRecoger("semanal:$semana:$id", "la misión «${Recogidas.comoEnElJuego(m.optString("titulo").ifBlank { m.optString("descricao").ifBlank { id } })}» de la semana $semana", pedido(p))
                    }
                    if (listo(s.optJSONObject("bau"))) {
                        val p = JSONObject().put("acao", "resgatar").put("alvo", "bau-semanal")
                        if (!actual) p.put("semana", semana)
                        l += ParaRecoger("bau-semanal:$semana", "el cofre de la semana $semana", pedido(p))
                    }
                }
            }
            Estado(fase, l)
        }
    } catch (e: Exception) { null }
}

/**
 * Cuándo pedir el estado del evento y qué recoger: se pide al entrar y cada 30 min; de lo que llega, hasta 4 pedidos por vez, y
 * nunca el mismo dos veces en 2 min (el estado nuevo llega con cada recogida: el baúl del día se abre después de sus misiones).
 */
class RecogidaDeEventos {
    /** Lo último que se pidió recoger, en palabras (para el diagnóstico, que lo lee desde otro hilo). */
    @Volatile var ultimo: String? = null
        private set
    private var pedidoEn = NUNCA
    private val pedidas = HashMap<String, Long>()

    fun tocaPedir(ahora: Long) = ahora - pedidoEn >= CADA_MS
    fun pedido(ahora: Long) { pedidoEn = ahora }

    /** Lo que toca recoger ahora de [e]. */
    fun alEstado(e: EventoDelJuego.Estado, ahora: Long): List<EventoDelJuego.ParaRecoger> {
        pedidas.entries.removeAll { ahora - it.value > REPETIR_MS }
        val ahoraSi = e.paraRecoger.filter { it.clave !in pedidas }.take(POR_VEZ)
        ahoraSi.forEach { pedidas[it.clave] = ahora }
        if (ahoraSi.isNotEmpty()) ultimo = "Evento: recojo " + ahoraSi.joinToString(", ") { it.texto } + "."
        return ahoraSi
    }

    companion object {
        private const val NUNCA = Long.MIN_VALUE / 4
        const val CADA_MS = 30 * 60_000L
        const val REPETIR_MS = 120_000L
        const val POR_VEZ = 4
    }
}
