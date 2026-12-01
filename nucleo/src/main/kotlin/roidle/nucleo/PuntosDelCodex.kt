package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Los puntos del Codex (v1.182). Cada personaje gana puntos (6 por entrada cumplida, 2 por nivel base desde el 20, los desafíos del día
 * y de la semana) y los gasta en atributos permanentes (Ataque físico, Defensa física, HP máximo…), cada uno hasta el nivel del tope
 * (20); cada nivel cuesta más que el anterior (1, 2, 4, 6, 8…: 436 puntos para llegar al 20). El Codex no se reinicia.
 *
 * Lo que manda el servidor, como lo lee el cliente 2.0.0-20261125: el retrato (ZC 4067, `v: 2`, pedido con CZ 4068 {acao: pedir,
 * aberta: true, porCampo: true, base: null}) trae `pontos.disponiveis`, `tetoDeNivel` y `eixos` (`eixo`, `nivel`, `custoDoProximo`
 * —null en el tope—, `recusa` —null si se puede subir ahora, «sem-ponto» o «eixo-no-teto»— y `porNivel` en centésimas de %; Acierto y
 * Esquiva en centésimas de punto, ~1 % cada punto). Los cambios llegan en parciales (`v: 3`, `de`/`rev`, `campos`); uno fuera de orden
 * se resuelve pidiendo el retrato otra vez. Un nivel se compra con CZ 4068 {acao: gastar, eixo}; el servidor contesta con el eje un
 * nivel más arriba, o lo rechaza (`avisoDeMarcacao` o `recusa`, o un retrato sin el nivel nuevo). Al terminar, {acao: fechar}.
 */
object PuntosDelCodex {
    /** Un atributo del Codex: su clave del servidor, nivel, costo del siguiente (null en el tope), por qué no se puede subir y cuánto da. */
    data class Eje(val eje: String, val nivel: Int, val costo: Int?, val recusa: String?, val porNivel: Int, val unidad: String?)
    data class Estado(val rev: Int?, val disponibles: Int, val ejes: List<Eje>, val tope: Int)

    private val NOMBRES = mapOf(
        "ataque" to "Ataque físico", "ataqueMagico" to "Ataque mágico", "defesa" to "Defensa física", "defesaMagica" to "Defensa mágica",
        "regenHp" to "Recuperación de HP", "regenSp" to "Recuperación de SP", "hpMax" to "HP máximo", "spMax" to "SP máximo",
        "aspd" to "Velocidad de ataque", "recarga" to "Reducción de recarga", "esquiva" to "Esquiva", "acerto" to "Acierto",
    )
    fun nombre(eje: String): String = NOMBRES[eje] ?: eje

    fun esRetrato(j: JSONObject): Boolean = j.optInt("v") == 2
    fun esParcial(j: JSONObject): Boolean = j.optInt("v") == 3

    private fun JSONObject.entero(k: String): Int? = if (!has(k) || isNull(k)) null else (opt(k) as? Number)?.toInt()
    private fun JSONObject.texto(k: String): String? = if (!has(k) || isNull(k)) null else optString(k).trim().takeIf { it.isNotEmpty() }

    private fun leerEjes(a: JSONArray): List<Eje> = (0 until a.length()).mapNotNull { i ->
        val o = a.optJSONObject(i) ?: return@mapNotNull null
        val eje = o.texto("eixo") ?: return@mapNotNull null
        Eje(eje, o.entero("nivel") ?: 0, o.entero("custoDoProximo"), o.texto("recusa"), o.entero("porNivel") ?: 0, o.texto("unidade"))
    }

    /** Lee un retrato (`v: 2`); null si no lo es o no trae puntos y atributos. */
    fun leer(j: JSONObject): Estado? {
        if (!esRetrato(j)) return null
        val ejes = j.optJSONArray("eixos") ?: return null
        val pontos = j.optJSONObject("pontos") ?: return null
        return Estado(j.entero("rev"), (pontos.entero("disponiveis") ?: 0).coerceAtLeast(0), leerEjes(ejes), j.entero("tetoDeNivel") ?: 0)
    }

    /**
     * Aplica un parcial (`v: 3`) sobre [e]: lo que trae en `campos` (atributos, puntos, tope) reemplaza. Null si llega fuera de orden
     * (`de` no es la revisión de [e]): hay que pedir el retrato entero, como hace el cliente.
     */
    fun aplicar(e: Estado, j: JSONObject): Estado? {
        if (!esParcial(j)) return e
        val de = j.entero("de")
        if (de != null && de != e.rev) return null
        val c = j.optJSONObject("campos")
        val ejes = c?.optJSONArray("eixos")?.let { leerEjes(it) } ?: e.ejes
        val disponibles = c?.optJSONObject("pontos")?.entero("disponiveis") ?: e.disponibles
        val tope = c?.entero("tetoDeNivel") ?: e.tope
        return Estado(j.entero("rev") ?: e.rev, disponibles.coerceAtLeast(0), ejes, tope)
    }

    /** Si el mensaje dice que el servidor no aceptó el gasto, el motivo (como el cliente: `avisoDeMarcacao` o `recusa`). */
    fun rechazo(j: JSONObject): String? = j.texto("avisoDeMarcacao") ?: j.optJSONObject("campos")?.texto("avisoDeMarcacao") ?: j.texto("recusa")

    /** Las clases que pegan con magia (la línea del Mago y la del Acólito salvo el Monje, y el Soul Linker), con sus trascendidas. */
    private val CLASES_MAGICAS = setOf(2, 9, 16, 4, 8, 4049, 4003, 4010, 4017, 4005, 4009)
    fun claseMagica(claseId: Int?): Boolean = claseId in CLASES_MAGICAS

    private val FISICO = mapOf("ataque" to 1.0, "aspd" to 0.8, "hpMax" to 0.35, "defesa" to 0.35, "recarga" to 0.25, "esquiva" to 0.2,
        "acerto" to 0.15, "defesaMagica" to 0.15, "spMax" to 0.1, "regenHp" to 0.03, "regenSp" to 0.03)
    private val MAGIA = mapOf("ataqueMagico" to 1.0, "recarga" to 0.5, "spMax" to 0.35, "hpMax" to 0.35, "defesaMagica" to 0.3, "defesa" to 0.3,
        "esquiva" to 0.15, "regenSp" to 0.08, "aspd" to 0.05, "regenHp" to 0.03)
    private val TANQUE = mapOf("hpMax" to 1.0, "defesa" to 1.0, "defesaMagica" to 0.5, "esquiva" to 0.4, "ataque" to 0.35, "aspd" to 0.3,
        "acerto" to 0.15, "recarga" to 0.15, "spMax" to 0.1, "regenHp" to 0.08, "regenSp" to 0.02)
    private val APOYO = mapOf("spMax" to 0.8, "hpMax" to 0.8, "defesa" to 0.6, "defesaMagica" to 0.5, "recarga" to 0.5, "esquiva" to 0.3,
        "regenSp" to 0.15, "ataqueMagico" to 0.1, "regenHp" to 0.05)

    /**
     * Cuánto vale cada 1 % (o cada punto de Acierto o Esquiva) de cada atributo para un personaje con este [rol]. El ataque es daño
     * (multiplica el daño hecho); la velocidad de ataque, casi lo mismo para el que pega; la defensa y el HP, lo que aguanta. Lo que no
     * le sirve (el ataque mágico para el que pega con armas) vale 0 y nunca recibe puntos.
     */
    fun pesos(rol: Rol?, magico: Boolean): Map<String, Double> {
        fun mezcla(a: Map<String, Double>, b: Map<String, Double>) = (a.keys + b.keys).associateWith { ((a[it] ?: 0.0) + (b[it] ?: 0.0)) / 2 }
        return when (rol) {
            Rol.TANQUE -> TANQUE
            Rol.CUERPO, Rol.DISTANCIA -> FISICO
            Rol.MAGO -> MAGIA
            Rol.APOYO -> APOYO
            Rol.APOYO_ATAQUE -> mezcla(APOYO, if (magico) MAGIA else FISICO)
            null -> if (magico) MAGIA else FISICO
        }
    }

    /**
     * El Acierto y la Esquiva con sus números de verdad contra los monstruos de su mapa (v1.185). Acierto: si el golpe ya entra casi
     * siempre, no da nada; si falla, cada punto (~1 % de acierto) vale como 1/acierto % de daño (lo que vale el ataque dividido por la
     * probabilidad de acertar). Esquiva: cada punto quita ~1 % de los golpes solo contra los monstruos que pueden fallarle (ni los que
     * le aciertan siempre ni los que ya casi nunca): su peso, en la proporción de los que pegan con esa chance. Los que pegan con magia
     * aciertan siempre: su Acierto sigue en 0. Sin monstruos conocidos, los pesos de su papel.
     */
    fun conAciertoYEsquiva(pesos: Map<String, Double>, yo: Luchador?, monstruos: List<Pair<MonstruoInfo, Int>>): Map<String, Double> {
        // Los que caza (sin jefes), por cuántos hay de cada uno.
        val caza = monstruos.filter { !it.first.jefe && it.second > 0 }
        val total = caza.sumOf { it.second }.toDouble()
        if (yo == null || total <= 0) return pesos
        val m = pesos.toMutableMap()
        if ("acerto" in pesos) {
            // Cada monstruo: si su acierto crudo está entre el 5 % y el 100 %, un punto más vale 100/crudo % de daño; fuera de eso
            // (ya acierta siempre, o en el piso del 5 %) no cambia nada.
            val vale = caza.sumOf { (mo, n) -> val crudo = 80.0 + yo.hit - (mo.nivel + mo.agi); (if (crudo >= 5.0 && crudo < 100.0) 100.0 / crudo else 0.0) * n } / total
            m["acerto"] = (pesos["ataque"] ?: 0.0) * vale
        }
        val pegan = caza.filter { it.first.ataca }
        val nPegan = pegan.sumOf { it.second }.toDouble()
        if ("esquiva" in pesos && nPegan > 0) {
            // Un punto de esquiva quita un golpe de cada 100 solo si su acierto crudo está entre más del 5 % y el 100 % (incluido).
            val cambia = pegan.filter { (mo, _) -> val crudo = 80.0 + mo.nivel + mo.dex - yo.flee; crudo > 5.0 && crudo <= 100.0 }.sumOf { it.second }
            m["esquiva"] = (pesos["esquiva"] ?: 0.0) * cambia / nPegan
        }
        return m
    }

    /** Lo que da el siguiente nivel de [x] por punto que cuesta, con estos [pesos] (0 si no le sirve o ya está en el tope). */
    fun rinde(x: Eje, pesos: Map<String, Double>): Double {
        val costo = x.costo ?: return 0.0
        if (costo <= 0 || x.recusa == "eixo-no-teto") return 0.0
        return (pesos[x.eje] ?: 0.0) * (if (x.porNivel > 0) x.porNivel / 100.0 else 1.0) / costo
    }

    /**
     * El siguiente nivel a comprar: el que más da por punto entre los que no están en el tope. Si no alcanzan los puntos para ese, se
     * guardan (null): comprar otro más barato que rinde menos gastaría los puntos del mejor. Como cada nivel cuesta más, así se reparten
     * entre los atributos de su papel en vez de subir uno solo al 20.
     */
    fun siguiente(e: Estado, pesos: Map<String, Double>): Eje? {
        // Sin los que el servidor rechaza por otra cosa que los puntos (v1.190): si el mejor estaba trabado por su nivel u otra regla,
        // se guardaban todos los puntos para él y no se gastaba ninguno (INTERDIK con 11 libres).
        val mejor = e.ejes.filter { rinde(it, pesos) > 0 && (e.tope <= 0 || it.nivel < e.tope) && (it.recusa == null || faltanPuntos(it.recusa)) }
            .maxWithOrNull(compareBy<Eje> { rinde(it, pesos) }.thenBy { -(it.costo ?: 0) }) ?: return null
        val costo = mejor.costo ?: return null
        return mejor.takeIf { costo <= e.disponibles && it.recusa == null }
    }

    /** El rechazo es solo por no tener los puntos (se esperan); cualquier otro traba el eje. */
    private fun faltanPuntos(recusa: String): Boolean = recusa.contains("ponto", true) || recusa.contains("saldo", true) || recusa.contains("insuficiente", true)

    /** En una línea, para la pantalla: los puntos libres y los atributos que ya tienen nivel. */
    fun resumen(e: Estado): String {
        val con = e.ejes.filter { it.nivel > 0 }.sortedByDescending { it.nivel }
        return "${e.disponibles} punto${if (e.disponibles == 1) "" else "s"} libre${if (e.disponibles == 1) "" else "s"}" +
            (if (con.isEmpty()) " · ningún atributo subido" else " · " + con.joinToString(" · ") { "${nombre(it.eje)} Nv ${it.nivel}" })
    }
}
