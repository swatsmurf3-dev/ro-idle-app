package roidle.nucleo

import org.json.JSONObject

/**
 * Las «Builds de puntos» del juego («Builds de pontos» en la wiki, v1.244): cada personaje guarda hasta 5 repartos de atributos
 * («vagas»; en español del juego, «Espacio N de build de puntos»). La 1 (Principal) y la 2 son gratis; la 3, con VIP; la 4 y la 5 se compran. Trocar devuelve todos los puntos y aplica el
 * otro reparto al instante (una vaga vacía los deja todos libres); la vaga en uso se actualiza sola al aplicar puntos. Para trocar hay
 * que estar vivo, fuera de combate, con el bot apagado y a 1 min o más de la última troca. Solo cambian los 6 atributos: habilidades,
 * equipo y config del bot quedan.
 *
 * CZ_RAGIDLE_BUILDS_ACAO (4010) `{v:1, acao:"pedir"}` o `{v:1, acao:"trocar", vaga}`; ZC_RAGIDLE_BUILDS (4009) el retrato, como lo
 * lee el cliente (`lerRetrato`): `{v:1, ativa, vip, precoMinor, saldoMinor, esperaRestanteMs, vagas:[5 × {vaga, nome, tipo, ativa,
 * liberada, atributos:[FOR, AGI, VIT, INT, DES, SOR] | null}], resultado?:{acao, ok, motivo, texto, vaga, restanteMs}}`.
 */
object VagasDeAtributos {
    const val CZ = 4010
    const val ZC = 4009
    /** La vaga del apoyo: la 1 (Principal), donde estuvieron siempre sus puntos. */
    const val APOYO = 1
    /** La vaga de pelea: la 2, gratis para todos. */
    const val PELEA = 2

    data class Vaga(val vaga: Int, val nombre: String, val tipo: String, val activa: Boolean, val liberada: Boolean, val atributos: List<Int>?)
    data class Resultado(val acao: String, val ok: Boolean, val motivo: String?, val texto: String, val vaga: Int?, val restanteMs: Long?)
    data class Retrato(val activa: Int, val vip: Boolean, val esperaRestanteMs: Long, val vagas: List<Vaga>, val resultado: Resultado?) {
        fun vaga(n: Int): Vaga? = vagas.getOrNull(n - 1)
    }

    fun pedir(): ByteArray = Armar.json(CZ, """{"v":1,"acao":"pedir"}""")
    fun trocar(vaga: Int): ByteArray = Armar.json(CZ, """{"v":1,"acao":"trocar","vaga":$vaga}""")

    /** El retrato, con las mismas reglas que el cliente: null si no es válido (otra versión, no son 5 vagas, una vaga rara). */
    fun leer(texto: String): Retrato? {
        val j = try { JSONObject(texto) } catch (e: Exception) { return null }
        if (j.optInt("v", 0) != 1) return null
        val arr = j.optJSONArray("vagas") ?: return null
        if (arr.length() != 5) return null
        val vagas = (0 until 5).map { i ->
            val v = arr.optJSONObject(i) ?: return null
            if (v.optInt("vaga", -1) != i + 1 || v.opt("nome") !is String || v.optString("tipo") !in setOf("gratis", "vip", "paga")) return null
            val atr = if (v.isNull("atributos")) null else {
                val a = v.optJSONArray("atributos") ?: return null
                if (a.length() != 6) return null
                (0 until 6).map { k -> (a.opt(k) as? Number)?.takeIf { n -> n.toDouble() == n.toLong().toDouble() }?.toInt() ?: return null }
            }
            Vaga(i + 1, v.getString("nome"), v.getString("tipo"), v.optBoolean("ativa", false), v.optBoolean("liberada", false), atr)
        }
        val activa = (j.opt("ativa") as? Number)?.toInt() ?: return null
        if (activa !in 1..5) return null
        fun numero(k: String, o: JSONObject = j): Long? = (o.opt(k) as? Number)?.toLong()?.takeIf { it >= 0 }
        val r = j.optJSONObject("resultado")?.takeIf { (it.optString("acao") == "trocar" || it.optString("acao") == "comprar") && it.opt("texto") is String }?.let {
            Resultado(it.getString("acao"), it.optBoolean("ok", false), it.opt("motivo") as? String, it.getString("texto"),
                (it.opt("vaga") as? Number)?.toInt(), numero("restanteMs", it))
        }
        return Retrato(activa, j.optBoolean("vip", false), numero("esperaRestanteMs") ?: 0L, vagas, r)
    }
}

/**
 * La vaga de pelea del apoyo puro (v1.244; Angel: «el sacerdote no hace nada de daño y tarda demasiado en matar, aún en la plaza de
 * exp»). Con los atributos de apoyo (INT y VIT) el acólito casi no mata: medido con el motor del juego, con la Maza para principiantes,
 * unos 14 mil EXP por hora a nivel 20 contra 58 mil con FUE y DES; a nivel 25, 28 mil contra 153 mil; a nivel 32, 25 mil contra 139
 * mil. Cuando caza sola (fuera del reparto de EXP del grupo, o en su praça) pasa a la vaga 2 con [build]; con el grupo, a la 1 con la
 * suya. Trocar es gratis: lo pide el juego, no la Hipnotizadora.
 */
object VagaDePelea {
    /** Las clases que la usan: el Acólito y el Sacerdote, y sus transclases (el apoyo de la línea del Acólito). */
    val CLASES = setOf(4, 8, 4005, 4009)

    /**
     * Los atributos de la vaga de pelea: FUE primero, después DES y AGI (lo que más mata con una maza; medido con el motor del juego contra
     * la build de batalla del sacerdote, entre 20 y 45 % más EXP por hora del nivel 15 al 50). INT y SUE en 1: así se reconoce la vaga.
     * Desde el 56, la build de batalla del sacerdote.
     */
    val build: Build = Build(
        id = "vaga-de-pelea-acolito",
        nombre = "Acólito — Pelea para alcanzar al grupo (espacio 2 de las builds de puntos)",
        camino = listOf("Novice", "Acolyte", "Priest"),
        resumen = "Los atributos del espacio 2 del apoyo puro para cazar sola: FUE, DES y AGI.",
        fases = listOf(
            Build.Fase(1, 25, Atributos(40, 1, 1, 1, 20, 1)),
            Build.Fase(26, 40, Atributos(50, 12, 1, 1, 30, 1)),
            Build.Fase(41, 55, Atributos(60, 30, 10, 1, 35, 1)),
            Build.Fase(56, 70, Atributos(70, 53, 25, 1, 30, 1)),
            Build.Fase(71, 85, Atributos(85, 63, 30, 1, 38, 1)),
            Build.Fase(86, 99, Atributos(95, 78, 35, 1, 45, 1)),
        ),
        habilidades = emptyList(),
    )

    /**
     * La vaga que quiere quien es de [clase] (null = la app no toca sus vagas): el apoyo puro ([apoyoPuro]) de la línea del Acólito, la de
     * pelea cuando caza sola ([sola]) y la de apoyo con el grupo.
     */
    fun quiere(clase: Int?, apoyoPuro: Boolean, sola: Boolean): Int? = when {
        clase == null || clase !in CLASES || !apoyoPuro -> null
        sola -> VagasDeAtributos.PELEA
        else -> VagasDeAtributos.APOYO
    }

    /**
     * Si quien es de [clase] es el apoyo del grupo, para elegir su espacio y su plaza (v1.290): lo elegiste tú («Solo apoyo», [soloApoyo]),
     * su papel de ahora es «solo apoyo» ([rolApoyo]) o es de la línea del Acólito sin una build de daño ([buildId]): con el grupo, el reparto
     * de papeles le da «solo apoyo» ([DecisorDeRoles.soloApoyaEnGrupo]). Lo último no cambia cuando caza sola ni con la principal en su
     * plaza, donde su papel de ahora es el de quien caza sola («apoyo y ataque»). Antes, sin «Solo apoyo», con ese papel no pasaba al espacio
     * de pelea o, si ya estaba, al minuto volvía al de apoyo, y entraba a su plaza con sus atributos de apoyo. Sin build (todavía no se sabe,
     * o «No seguir build»), lo dice su papel, como antes: si no, una build de daño que tarda en llegar la cambiaba de espacio unos segundos.
     */
    fun esApoyo(clase: Int?, buildId: String?, soloApoyo: Boolean, rolApoyo: Boolean): Boolean =
        soloApoyo || rolApoyo ||
            (clase != null && clase in CLASES && buildId != null && DecisorDeRoles.soloApoyaEnGrupo(SeguirBuild.CLASES[clase], buildId))

    /** Por qué caza sola (v1.290): lo que dice al pasar al espacio de pelea. */
    enum class Sola(val porque: String) {
        /** Fuera del reparto de EXP por el nivel ([ApoyoAtrasado]). */
        ATRASADA("cazo sola para alcanzar al grupo"),
        /** El mapa del grupo no le abre. */
        MAPA_CERRADO("cazo sola mientras el mapa del grupo no me abre"),
        /** Juega por su cuenta (v1.269). */
        POR_SU_CUENTA("juego por mi cuenta"),
    }

    /** Lo que dice al pasar a [vaga] (la de [quiere]) cazando sola por [sola] (null = con el grupo); "" sin espacio. */
    fun porQue(vaga: Int?, sola: Sola?): String = when (vaga) {
        VagasDeAtributos.PELEA -> "${(sola ?: Sola.ATRASADA).porque}: con FUE y DES mato mucho más que con INT"
        VagasDeAtributos.APOYO -> "con el grupo, con mis atributos de apoyo"
        else -> ""
    }

    /**
     * Si [v] sirve de vaga de pelea: vacía o con un reparto de pelea (INT y SUE en 1). Una con otros puntos es tuya: no se usa (ni se le
     * reparten puntos).
     */
    fun sirve(v: VagasDeAtributos.Vaga?): Boolean = v != null && v.liberada && (v.atributos == null || (v.atributos[3] <= 1 && v.atributos[5] <= 1))

    /**
     * Si la app puede manejar las vagas de este personaje: está en la 1 o en la 2 y la 2 sirve de vaga de pelea. Con otra vaga en uso (la 3,
     * la 4 o la 5, las tuyas) o con tus puntos guardados en la 2, no se tocan.
     */
    fun puedeManejar(r: VagasDeAtributos.Retrato): Boolean =
        r.activa in setOf(VagasDeAtributos.APOYO, VagasDeAtributos.PELEA) && sirve(r.vaga(VagasDeAtributos.PELEA))
}

/**
 * Pasar a otra vaga de atributos (v1.244): pausa el bot, pide la troca y vuelve a cazar (o, con [despues], sigue con otra cosa: la
 * praça entra ya con la vaga de pelea). El juego pide estar fuera de combate: con «combate» en la respuesta, espera 3 s y pide de
 * nuevo (hasta 3 veces). Los puntos libres de la vaga nueva los reparte la build de la sesión al volver a cazar.
 */
class MandadoDeVaga(val vaga: Int, regreso: String, val porque: String,
                    /** Al terminar bien: lo que sigue (true = se encargó, no se vuelve a cazar aquí). */
                    private val despues: (() -> Boolean)? = null) {
    enum class Fase { PAUSAR, TROCAR, LISTO }
    /** Adónde vuelve a cazar al terminar: el mapa de antes o el de un viaje pedido durante el cambio ([viajarAlTerminar]). */
    var regreso: String = regreso
        private set
    /** La config con que vuelve a cazar (la del viaje pedido durante el cambio). */
    var configAlVolver: JSONObject? = null
        private set
    /** Sigue con otra cosa al terminar bien (entrar a la praça): un viaje pedido durante el cambio no se toma. */
    val conDespues: Boolean get() = despues != null

    /**
     * Un viaje pedido durante el cambio (v1.246: tu botón, el piloto, el líder del grupo): se hace al terminar, en vez de volver al mapa
     * de antes. Antes el viaje salía ya: la llegada encendía el bot, el juego no dejaba cambiar («en combate») y, al terminar, volvía al
     * mapa viejo (deshacía tu viaje). True si el destino es otro que el que ya tenía.
     */
    fun viajarAlTerminar(mapa: String, config: JSONObject?): Boolean {
        val otro = mapa != regreso
        regreso = mapa; configAlVolver = config
        return otro
    }
    var fase = Fase.PAUSAR
        private set
    val terminado: Boolean get() = fase == Fase.LISTO
    var ok = false
        private set
    /** Por qué no se pudo (el texto del juego, si lo dio). */
    var fallo: String? = null
        private set
    /** La espera que pidió el juego antes de otra troca (ms), si la dio. */
    var restanteMs: Long? = null
        private set
    private var desde = -1L
    private var pedidoEn = -1L
    private var intentos = 0

    fun tic(m: ManosDelMandado, botLigado: Boolean?) {
        if (terminado) return
        if (desde < 0) {
            desde = m.ahora
            m.linea("Builds de puntos: paso al espacio $vaga ($porque); pauso el bot para cambiar.")
            m.apagarBot()
        }
        when (fase) {
            // Con el bot apagado y 3 s sin pelear (o a los 12 s igual: el juego dirá si todavía está en combate).
            Fase.PAUSAR -> if ((botLigado == false && m.ahora - desde >= 3_000) || m.ahora - desde > 12_000) {
                fase = Fase.TROCAR; pedidoEn = m.ahora; intentos++
                m.enviar(VagasDeAtributos.trocar(vaga))
            }
            Fase.TROCAR -> if (m.ahora - pedidoEn > 10_000) terminar(m, false, "el juego no contestó la troca en 10 s", null)
            Fase.LISTO -> Unit
        }
    }

    /** El retrato que llegó: si trae el resultado de la troca, termina (o reintenta si todavía estaba en combate). */
    fun respuesta(m: ManosDelMandado, r: VagasDeAtributos.Retrato) {
        if (fase != Fase.TROCAR) return
        val res = r.resultado?.takeIf { it.acao == "trocar" } ?: return
        if (res.ok && r.activa == vaga) { terminar(m, true, null, null); return }
        val texto = res.texto.ifBlank { res.motivo ?: "el juego no dejó trocar" }
        if (!res.ok && "combate" in ((res.motivo ?: "") + " " + res.texto).lowercase() && intentos < 3) {
            m.linea("Builds de puntos: el juego dice «$texto»; espero 3 s y pido de nuevo.")
            fase = Fase.PAUSAR; desde = m.ahora
            return
        }
        terminar(m, false, texto, res.restanteMs)
    }

    /** Se cortó la conexión: termina sin cambiar (no cuenta como un rechazo del juego; la sesión retoma la caza al volver). */
    var cortado = false
        private set
    fun interrumpir(motivo: String) { if (!terminado) { fase = Fase.LISTO; fallo = motivo; cortado = true } }

    private fun terminar(m: ManosDelMandado, ok: Boolean, motivo: String?, restante: Long?) {
        fase = Fase.LISTO; this.ok = ok; fallo = motivo; restanteMs = restante
        m.linea(if (ok) "Builds de puntos: ya estoy en el espacio $vaga ($porque)." else "Builds de puntos: no pude pasar al espacio $vaga ($motivo).")
        if (ok && despues?.invoke() == true) return
        m.volverACazar(regreso, configAlVolver)
    }
}
