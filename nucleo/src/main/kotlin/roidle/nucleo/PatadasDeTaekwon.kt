package roidle.nucleo

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Lo que hacen las habilidades del Taekwon y del Maestro de Taekwon sin que nadie las lance (v1.388; todo del motor del juego, medido corriéndolo con
 * el Maestro de Taekwon 99 que la wiki arma con su build oficial: `wiki/montagens.json`).
 *
 * - **Las cuatro patadas** (Torbellino, de Talón, Remolino y Contrapatada). No son golpes de la lista del Bot: con su postura encendida salen solas
 *   después de un puñetazo que entra y deja vivo al monstruo. El juego tira por cada postura en ese orden (15, 15, 15 y 20 %) y sale la primera que
 *   toque: con las cuatro, la mitad de los puñetazos (51 %) suelta una. No gastan tiempo, cada una cuesta su SP (2 al nivel 7) y sin SP no sale.
 *   Son la mayor parte de su daño: al 99 cada puñetazo quita 364 y las patadas suman 1.265 más por puñetazo.
 * - **Velocidad**: además de sumarle ATQ al puño (+10 por nivel, como una maestría), suma otro tanto a cada patada, sin que la DEF ni el elemento lo toquen.
 * - **La Ira Estelar**: con el Milagro (que se activa solo con los golpes en cosa de un minuto y dura una hora) vale contra todos: (nivel + FUE + DES +
 *   SUE) ÷ 3 al nivel 3, en %, sobre lo que pega antes de la DEF. Al 99, +87 %.
 * - **Kihop**: +2 % por nivel y por cada compañero de grupo en su mapa, hasta el 20 %.
 * - **Las Bendiciones**: con el Milagro, la Estelar vale contra cualquier monstruo y cualquier día: +1 % de EXP por nivel ([expPct]).
 * - **La Sombra**: en el nivel de clase 50, 30 milésimas menos por nivel en la suma de las tasas de su retraso ([Luchador.tasaDelRetraso]).
 *
 * Antes la app no contaba ninguna: calculaba al Maestro de Taekwon solo con el puñetazo, unas seis veces menos de lo que pega.
 */
object PatadasDeTaekwon {
    const val KIHOP = 424
    const val PROTECCION_SOLAR = 431
    const val PROTECCION_LUNAR = 432
    const val PROTECCION_ESTELAR = 433
    const val IRA_ESTELAR = 437
    const val BENDICION_ESTELAR = 440
    const val SOMBRA = 441

    /** El nivel de clase desde el que funciona la Sombra. */
    const val CLASE_DE_LA_SOMBRA = 50

    /**
     * Una patada: su habilidad, la postura que la suelta, la probabilidad al tirar por ella, su interruptor en el Bot (el bloque `taekwon` de la
     * config) y si nunca falla (la Contrapatada).
     */
    data class Una(val patada: Int, val postura: Int, val prob: Double, val interruptor: String, val noFalla: Boolean = false)

    /** Las cuatro, en el orden en que el juego tira por ellas. */
    val TODAS = listOf(
        Una(413, 412, 0.15, "tempestade"), Una(415, 414, 0.15, "queda"), Una(417, 416, 0.15, "giro"), Una(419, 418, 0.20, "contraAtaque", noFalla = true),
    )
    val PATADAS: Set<Int> = TODAS.mapTo(LinkedHashSet()) { it.patada }
    val POSTURAS: Set<Int> = TODAS.mapTo(LinkedHashSet()) { it.postura }

    /** Cómo se llama en el juego en español cada una de las notas (una prueba los compara con `nombresHabilidades` de juego.json). */
    val NOMBRES: Map<Int, String> = mapOf(413 to "Patada Torbellino", 415 to "Patada de Talón", 417 to "Patada Remolino", 419 to "Contrapatada",
        412 to "Postura Torbellino", 414 to "Postura de Patada de Talón", 416 to "Postura de Patada Remolino", 418 to "Postura de Contrapatada",
        KIHOP to "Kihop", IRA_ESTELAR to "Ira Estelar", BENDICION_ESTELAR to "Bendiciones Estelares", SOMBRA to "Sombra Solar, Lunar y Estelar",
        PROTECCION_SOLAR to "Protección Solar", PROTECCION_LUNAR to "Protección Lunar", PROTECCION_ESTELAR to "Protección Estelar")

    /** Las clases a las que les salen (al Vinculador de Almas no: «En esta clase… las posturas, las patadas y la Misión no funcionan aquí»). */
    private val CLASES = setOf("taekwon", "stargladiator")
    fun esSuClase(clase: String): Boolean = AjustesDelJuego.clave(clase) in CLASES

    /** Las que le salen a uno de [clase] con estos [niveles]: las que tienen su postura aprendida ([nivelDe]). */
    fun leSalen(clase: String, niveles: Map<Int, Int>): List<Una> =
        if (!esSuClase(clase)) emptyList() else TODAS.filter { nivelDe(it, niveles) > 0 }

    /**
     * El nivel de la patada [u] (0 = no le sale). La lista de habilidades que manda el Bot trae las posturas pero no las patadas (v1.391: Belraric, con
     * sus cuatro posturas y ninguna patada en ella; por eso nada de esto se encendía en el juego): las pone la sesión, con el nivel de su árbol
     * ([conPatadas]). Si todavía no se sabe, 1: es lo que pide la postura para aprenderse.
     */
    fun nivelDe(u: Una, niveles: Map<Int, Int>): Int = if ((niveles[u.postura] ?: 0) <= 0) 0 else (niveles[u.patada] ?: 0).coerceAtLeast(1)

    /** [skills], las del Bot, con las patadas que aprendió según [arbol] (el nivel de cada habilidad en su árbol) y que el Bot no manda. No van en la lista de ataques. */
    fun conPatadas(skills: List<SkillDelBot>, arbol: Map<Int, Int>): List<SkillDelBot> {
        val faltan = TODAS.map { it.patada }.filter { id -> (arbol[id] ?: 0) > 0 && skills.none { it.id == id && it.nivel > 0 } }
        if (faltan.isEmpty()) return skills
        return skills.filter { it.id !in faltan } + faltan.map { SkillDelBot(it, CLAVES.getValue(it), NOMBRES.getValue(it), arbol.getValue(it), sirveParaAtacar = false) }
    }

    private val CLAVES = mapOf(413 to "TK_STORMKICK", 415 to "TK_DOWNKICK", 417 to "TK_TURNKICK", 419 to "TK_COUNTER")

    /** Las tres Protecciones, en el orden en que le conviene tenerlas: la Estelar (velocidad de ataque), la Solar (DEF) y la Lunar (esquiva). */
    val PROTECCIONES = listOf(PROTECCION_ESTELAR, PROTECCION_SOLAR, PROTECCION_LUNAR)

    /** El SP que cuesta lanzar una Protección a su nivel: 70, 60, 50 o 40. */
    private fun spDeUnaProteccion(nv: Int): Int = if (nv <= 0) 0 else 80 - 10 * nv.coerceAtMost(4)

    /** El SP por segundo que cuesta mantener las Protecciones que lanza su Bot ([usaElBot]): duran 80 s por nivel. Al 4 casi nada (0,13); al 1, más de lo que recupera (0,88). */
    fun spDeLasProtecciones(niveles: Map<Int, Int>, usaElBot: Set<Int>): Double =
        PROTECCIONES.filter { it in usaElBot }.sumOf { id -> (niveles[id] ?: 0).coerceIn(0, 4).let { nv -> if (nv <= 0) 0.0 else spDeUnaProteccion(nv) / (80.0 * nv) } }

    /**
     * Lo suyo de un personaje ([Luchador.taekwon]): las [patadas] que le salen (con sus números), el nivel de Velocidad, el de la Ira Estelar (solo el
     * Maestro de Taekwon) y el de Kihop con cuántos [companeros] de grupo tiene en su mapa. [parte]: qué parte de las patadas que le tocan paga su SP
     * (1 = todas; la pone [MotorDeCaza.rendimiento] en cada mapa). [protecciones]: el SP por segundo de las que mantiene su Bot ([spDeLasProtecciones]);
     * solo cuenta para sus pociones de SP ([PocionesDeSp]): sin ellas las patadas se lo gastan antes de que junte para una.
     */
    data class Suyas(val patadas: List<Pair<Una, HabilidadOfensiva>>, val velocidad: Int = 0, val ira: Int = 0, val kihop: Int = 0, val companeros: Int = 0,
                     val parte: Double = 1.0, val protecciones: Double = 0.0) {
        /** La probabilidad de que un puñetazo que deja vivo al monstruo suelte cada una: la de la postura, si no salió otra antes. */
        val probabilidades: List<Double> get() {
            var queda = 1.0
            return patadas.map { (u, _) -> (queda * u.prob).also { queda *= 1 - u.prob } }
        }
        /** Y la de que suelte alguna. */
        val probabilidad: Double get() = probabilidades.sum()
    }

    /**
     * Lo de un personaje de [clase] con [niveles] y las [posturas] que su Bot tiene encendidas ([encendidas]); null si no es de estas clases o no
     * sabe nada de esto. Sin [datos] (los números de cada patada) no se cuentan las patadas. [usaElBot]: lo que lanza su Bot, por las Protecciones.
     */
    fun de(niveles: Map<Int, Int>, posturas: Set<Int>, clase: String, datos: DatosDelJuego?, usaElBot: Set<Int> = emptySet()): Suyas? {
        if (!esSuClase(clase)) return null
        fun nv(id: Int) = niveles[id] ?: 0
        val suyas = if (datos == null) emptyList() else leSalen(clase, niveles).filter { it.postura in posturas }
            .mapNotNull { u -> datos.habilidad(u.patada, nivelDe(u, niveles), NOMBRES.getValue(u.patada))?.let { u to it } }
        val s = Suyas(suyas, nv(Maestrias.CORRER), if (AjustesDelJuego.clave(clase) == "stargladiator") nv(IRA_ESTELAR).coerceIn(0, 3) else 0, nv(KIHOP),
            protecciones = spDeLasProtecciones(niveles, usaElBot))
        return s.takeIf { it.patadas.isNotEmpty() || it.ira > 0 || it.kihop > 0 }
    }

    /** Las milésimas que la Sombra quita de la suma de las tasas de su retraso (motor del juego, `Df`): 30 por nivel, en el nivel de clase 50. */
    fun tasaDeLaSombra(niveles: Map<Int, Int>, clase: String, nivelClase: Int): Int =
        if (nivelClase >= CLASE_DE_LA_SOMBRA && AjustesDelJuego.clave(clase) == "stargladiator") 30 * (niveles[SOMBRA] ?: 0).coerceIn(0, 10) else 0

    /** Lo que se dice de lo suyo en las notas de sus habilidades. */
    fun notas(s: Suyas, yo: Luchador): List<String> = listOfNotNull(
        s.patadas.takeIf { it.isNotEmpty() }?.let { l ->
            l.joinToString(", ") { (_, h) -> "${h.nombre} ${h.nivel}" } + ": ${if (l.size == 1) "sale sola" else "salen solas"} en el ${Math.round(s.probabilidad * 100)}% de los golpes que entran" },
        iraPct(s.ira, yo.nivel, yo.atributos).takeIf { it > 0 }?.let { "${NOMBRES.getValue(IRA_ESTELAR)} +$it% de daño" },
    )

    /** El % de daño de más de la Ira Estelar (motor del juego, `Af`): (nivel + FUE + DES + SUE) entre 9, 6 o 3 según su nivel, sin decimales. */
    fun iraPct(ira: Int, nivel: Int, a: Atributos): Int = if (ira <= 0) 0 else (nivel + a.str + a.dex + a.luk) / (12 - 3 * ira.coerceIn(1, 3))

    /**
     * El % de EXP de más de sus Bendiciones (texto del juego): 1 por nivel de la Estelar, que con el Milagro «vale contra cualquier monstruo, en cualquier
     * día», como la Ira. La Solar y la Lunar solo cuentan en su día, contra el suyo y si son mayores.
     */
    fun expPct(niveles: Map<Int, Int>, clase: String): Int =
        if (AjustesDelJuego.clave(clase) == "stargladiator") (niveles[BENDICION_ESTELAR] ?: 0).coerceIn(0, 5) else 0

    /** El % de daño de más de Kihop (motor del juego, `Vg`): 2 por nivel y por compañero de grupo en su mapa, hasta 20. */
    fun kihopPct(kihop: Int, companeros: Int): Int = min(20, 2 * kihop.coerceAtLeast(0) * companeros.coerceAtLeast(0))

    /** [yo] con [n] compañeros de grupo en su mapa, para Kihop. Quien no lo tiene queda igual. */
    fun conCompaneros(yo: Luchador, n: Int): Luchador =
        yo.taekwon?.takeIf { it.kihop > 0 && it.companeros != n }?.let { yo.copy(taekwon = it.copy(companeros = n)) } ?: yo

    /** Lo que multiplican la Ira y Kihop a lo que pega [yo] antes de la DEF (1 = nada). */
    fun fuerza(yo: Luchador): Double {
        val s = yo.taekwon ?: return 1.0
        return (1 + iraPct(s.ira, yo.nivel, yo.atributos) / 100.0) * (1 + kihopPct(s.kihop, s.companeros) / 100.0)
    }

    /** Lo que quita la patada [h] cuando entra, con lo medido en el juego ([AjusteMedido]). */
    fun dano(yo: Luchador, h: HabilidadOfensiva, m: MonstruoInfo, t: TablasDeCombate): Double = danoSinMedir(yo, h, m, t) * (yo.habExtra[h.id] ?: 1.0)

    /**
     * Lo que quita la patada [h] cuando entra (motor del juego; medido, sale al 1 %): el golpe con su %, más 10 por nivel de Velocidad sin arma,
     * después de la DEF y del elemento, y todo por el balance de la clase (×2).
     */
    fun danoSinMedir(yo: Luchador, h: HabilidadOfensiva, m: MonstruoInfo, t: TablasDeCombate): Double {
        val golpe = MotorDeCaza.golpe(yo, m, t, h.multiplicadorContra(m.tamano) * h.factorContra(m, yo.nivel) * yo.efectos.habMult(h.clave), h.elemento ?: yo.elementoAtaque)
        val aparte = if (yo.armaTipo == "Fist" && golpe > 0) 10 * (yo.taekwon?.velocidad ?: 0) else 0
        return (golpe + aparte) * h.ajuste(yo.clase)
    }

    /** Una pelea con las patadas: cuántos puñetazos tienen que entrar ([golpes]), cuántas patadas salen y el SP que gastan. */
    data class EnPelea(val golpes: Double, val patadas: Double, val sp: Double)

    /**
     * La pelea de [yo] con [m] si cada puñetazo que entra le quita [porGolpe] (los críticos y lo medido, ya dentro) y acierta con [acierto] (0 a 1).
     * Null si no le sale ninguna: entonces la cuenta es la de siempre.
     */
    fun pelea(yo: Luchador, m: MonstruoInfo, t: TablasDeCombate, porGolpe: Double, acierto: Double): EnPelea? {
        val s = yo.taekwon?.takeIf { it.patadas.isNotEmpty() && it.parte > 0 } ?: return null
        if (porGolpe <= 0.01) return null
        val salen = s.probabilidades.map { it * s.parte }
        val entra = DoubleArray(salen.size) { i -> salen[i] * if (s.patadas[i].first.noFalla) 1.0 else acierto }
        val valen = DoubleArray(salen.size) { i -> dano(yo, s.patadas[i].second, m, t) / porGolpe }
        val (golpes, vivos) = punetazos(m.hp / porGolpe, entra, valen)
        val sp = s.patadas.indices.sumOf { i -> salen[i] * EstrategiaDeHabilidades.spDe(yo, s.patadas[i].second) }
        return EnPelea(golpes, vivos * salen.sum(), vivos * sp)
    }

    /**
     * Cuántos puñetazos tienen que entrar en promedio para tumbar a uno que aguanta [vida] puñetazos, y cuántos de ellos lo dejan vivo (los que pueden
     * soltar una patada). Después de cada uno que lo deja vivo entra la patada i con probabilidad [p] y le quita lo de [r] puñetazos.
     *
     * Se cuenta desde el final: E(v) = 1 + (1 − Σp)·E(v − 1) + Σ pᵢ·E(v − 1 − rᵢ), con E = 1 si le queda un puñetazo o menos. Mientras cualquier patada
     * lo termina hay fórmula exacta; más arriba, de puñetazo en puñetazo (lo que cae entre dos cuentas, repartido: contra la cuenta exacta se separa menos
     * de un 1 % en promedio). Sin patadas da lo de siempre: [vida] sin fracciones, porque el último golpe sobra.
     */
    internal fun punetazos(vida: Double, p: DoubleArray, r: DoubleArray): Pair<Double, Double> {
        if (vida <= 1.0) return 1.0 to 0.0
        val q = min(1.0, p.sum())
        if (q <= 0.0) return ceil(vida).let { it to it - 1 }
        val rapida = 1 + r.min()
        fun suma(n: Int) = if (n <= 0) 0.0 else (1 - (1 - q).pow(n)) / q
        // Con mucha vida cada puñetazo de más vale lo mismo que el anterior: se cuenta hasta [LARGA] y el resto va en proporción.
        val resto = max(0.0, vida - LARGA)
        val v = vida - ceil(resto)
        val pasos = ceil(v).toInt()
        val primero = v - (pasos - 1)
        val golpes = DoubleArray(pasos)
        val vivos = DoubleArray(pasos)
        fun mira(x: Double, donde: DoubleArray, corta: Int): Double {
            if (x <= 0.0) return 0.0
            if (x <= rapida) return suma(ceil(x - 1e-9).toInt() - corta)
            val i = floor(x - primero).toInt().coerceIn(0, pasos - 2)
            val w = (x - primero - i).coerceIn(0.0, 1.0)
            return (1 - w) * donde[i] + w * donde[i + 1]
        }
        for (j in 0 until pasos) {
            val x = primero + j
            if (x <= rapida) { golpes[j] = suma(j + 1); vivos[j] = suma(j); continue }
            var g = 1 + (1 - q) * golpes[j - 1]
            var a = 1 + (1 - q) * vivos[j - 1]
            for (i in p.indices) if (p[i] > 0) { g += p[i] * mira(x - 1 - r[i], golpes, 0); a += p[i] * mira(x - 1 - r[i], vivos, 1) }
            golpes[j] = g; vivos[j] = a
        }
        val porCadaUno = 1 + p.indices.sumOf { p[it] * r[it] }
        val mas = ceil(resto) / porCadaUno
        return golpes.last() + mas to vivos.last() + mas
    }

    /** Hasta cuántos puñetazos de vida se cuenta uno por uno ([punetazos]). */
    private const val LARGA = 120.0

    /** El SP de las patadas en un mapa: [spPorHora], lo que gastan; [alcanza], la parte de las que le tocan que paga su SP (1 = todas). */
    data class Gasto(val spPorHora: Double, val alcanza: Double)

    /**
     * La parte de las patadas que paga el SP (0 a 1): la que gasta lo mismo que se recupera. [falta] dice cuánto SP por segundo le falta con cada parte
     * (negativo: le sobra) y crece con ella.
     */
    internal fun parteQuePaga(falta: (Double) -> Double): Double {
        var b = 1.0
        var fb = falta(b)
        if (fb <= 0) return 1.0
        var a = 0.0
        var fa = falta(a)
        if (fa >= 0) return 0.0
        val poco = 1e-3 * (fb - fa)
        var x = 0.5
        var lado = 0
        repeat(12) {
            x = (a * fb - b * fa) / (fb - fa)
            val f = falta(x)
            if (abs(f) < poco) return x
            if (f > 0) { b = x; fb = f; if (lado > 0) fa /= 2; lado = 1 } else { a = x; fa = f; if (lado < 0) fb /= 2; lado = -1 }
        }
        return x
    }

    /** Lo que se dice de sus golpes: cuántos sueltan una patada y cuántas paga su SP. */
    fun texto(s: Suyas, gasto: Gasto?): String =
        "Golpe normal: ${if (s.patadas.size == 1) "su patada sale sola" else "sus ${s.patadas.size} patadas salen solas"} en el ${Math.round(s.probabilidad * 100)}% de los golpes que entran" +
            when {
                gasto == null || gasto.alcanza >= 0.995 -> "."
                else -> "; su SP paga ${if (gasto.alcanza < 0.01) "muy pocas" else "el ${Math.round(gasto.alcanza * 100)}%"} de ellas."
            }

    // ── Lo de su Bot ────────────────────────────────────────────────────────────────────────────

    /** El interruptor de la Cólera: el Bot corre y para para tener FUE +10 (con Velocidad 7 o más). */
    const val COLERA = "corridaDaColera"
    /** El nivel de Velocidad que pide la Cólera. */
    const val VELOCIDAD_DE_LA_COLERA = 7

    /** El bloque `taekwon` de la config, de fábrica, como lo tiene el menú del juego (`kV`; cliente 2.0.0): sin el bloque, o sin un campo, vale esto. */
    private val DE_FABRICA: Map<String, Any> = linkedMapOf("tempestade" to true, "queda" to true, "giro" to true, "contraAtaque" to true, "vento" to "automatico",
        "ventoFixo" to 1, "ventoPor" to "mapa", "missaoAutomatica" to false, "preferirAlvoDaMissao" to true, "voadoraNaCambalhota" to true, "voadoraSoPerto" to false,
        COLERA to true)

    /** Lo que el Bot graba solo en cada mapa con la Percepción y la Oposición Solar, Lunar y Estelar: su habilidad, el nivel que pide y su opción en `transclasses`. */
    private val ASTROS = listOf("Sol", "Lua", "Estrela").flatMapIndexed { i, a -> listOf(Triple(427, i + 1, "percepcao$a"), Triple(434, i + 1, "oposicao$a")) }

    /** Las posturas que el Bot tiene encendidas en [config] (de fábrica, todas): el bloque `taekwon`, como lo lee el juego (`lerTaekwon`). */
    fun encendidas(config: JSONObject?): Set<Int> {
        val b = config?.optJSONObject("taekwon") ?: return POSTURAS
        return TODAS.filter { enciende(b, it.interruptor) }.mapTo(LinkedHashSet()) { it.postura }
    }

    /** Las patadas que le salen a uno de [clase] con su Bot como está en [config] (v1.391): su postura aprendida y encendida, y sin «Solo ataque básico», donde el Bot no usa habilidades. */
    fun salenCon(config: JSONObject?, clase: String, niveles: Map<Int, Int>): List<Una> {
        if (config == null || EditarConfig.modo(config) == "apenas-basico") return emptyList()
        return encendidas(config).let { e -> leSalen(clase, niveles).filter { it.postura in e } }
    }

    /**
     * Las que trabajan solas sin estar en ninguna lista del Bot (v1.391; en la ficha salían «Sin uso»): las posturas de las patadas que le salen
     * ([salenCon]), Velocidad (le sube el golpe sin lanzarla) y la Percepción y la Oposición, que el Bot graba en cada mapa.
     */
    fun solas(config: JSONObject?, clase: String, niveles: Map<Int, Int>): Set<Int> {
        if (!esSuClase(clase)) return emptySet()
        val t = config?.optJSONObject("transclasses")
        return salenCon(config, clase, niveles).mapTo(LinkedHashSet()) { it.postura }.also { l ->
            l += Maestrias.CORRER
            if (config != null) ASTROS.filter { (id, nivel, opcion) -> (niveles[id] ?: 0) >= nivel && t?.opt(opcion) != false }.forEach { l += it.first }
        }
    }

    /** Lo que vale un interruptor del bloque `taekwon` [b]: lo suyo o, si no viene, lo de fábrica; con el campo viejo `posturas`, lo que dice ese. */
    private fun enciende(b: JSONObject, interruptor: String): Boolean {
        if (b.has("posturas") && b.opt("posturas") != "manual" && TODAS.any { it.interruptor == interruptor }) return interruptor != "giro" || b.opt("posturas") != "bando"
        return b.optBoolean(interruptor, DE_FABRICA[interruptor] == true)
    }

    /**
     * Enciende en [c] lo que su build necesita y está apagado (la build del juego: «en el Bot, deja encendidos los cuatro interruptores de patada»): las
     * patadas que ya aprendió con su postura, la Cólera con Velocidad 7 o más y que la Percepción y la Oposición sigan al mapa de caza. De fábrica todo
     * viene encendido: solo toca lo que alguien apagó, y escribe el bloque entero, como el menú del juego (`comCampo`).
     */
    fun encender(c: JSONObject, p: PerfilDeCombate) {
        val niveles = p.habilidades
        val quiere = p.patadas.map { it.interruptor } + listOfNotNull(COLERA.takeIf { (niveles[Maestrias.CORRER] ?: 0) >= VELOCIDAD_DE_LA_COLERA })
        c.optJSONObject("taekwon")?.takeIf { b -> quiere.any { !enciende(b, it) } }?.let { b ->
            val n = JSONObject()
            for ((k, v) in DE_FABRICA) n.put(k, if (TODAS.any { it.interruptor == k }) enciende(b, k) else b.opt(k)?.takeIf { it != JSONObject.NULL } ?: v)
            quiere.forEach { n.put(it, true) }
            c.put("taekwon", n)
        }
        c.optJSONObject("transclasses")?.let { t -> ASTROS.forEach { (id, nivel, opcion) -> if ((niveles[id] ?: 0) >= nivel && t.opt(opcion) == false) t.put(opcion, true) } }
    }

    /** Lo que decide de esto la config [c], para comparar dos ([ConfigDeRol.diferencias]): cada interruptor con lo que vale (sin el bloque, lo de fábrica). */
    fun enLaConfig(c: JSONObject): List<Boolean> = (c.optJSONObject("taekwon") ?: JSONObject()).let { b -> (TODAS.map { it.interruptor } + COLERA).map { enciende(b, it) } } +
        ASTROS.map { (_, _, opcion) -> c.optJSONObject("transclasses")?.opt(opcion) != false }

    /**
     * Desde qué % de SP tiene que tomar sus pociones de SP el Bot de [p] con la config [c]: 30, o lo que cueste la más cara de las que mantiene si es más.
     * Las patadas gastan de a 2 y sin parar: por debajo de los 40 a 70 de una Protección, el SP nunca volvería a juntarse para ella. 0 = no suelta patadas.
     */
    fun tomaPociones(c: JSONObject, p: PerfilDeCombate, spMax: Int): Int {
        if (p.patadas.isEmpty()) return 0
        val lista = c.optJSONObject("suporte")?.optJSONArray("lista")
        val caro = (0 until (lista?.length() ?: 0)).mapNotNull { lista!!.optJSONObject(it) }.filter { it.optString("gatilho") == "manter" && it.optBoolean("ativa", true) }
            .maxOfOrNull { o -> o.optInt("skillId").let { id -> p.delJuego[id]?.sp?.takeIf { it > 0 } ?: if (id in PROTECCIONES) spDeUnaProteccion(p.habilidades[id] ?: 0) else 0 } } ?: 0
        return if (spMax <= 0) 30 else max(30, ceil(100.0 * caro / spMax / 5 - 1e-9).toInt() * 5).coerceAtMost(90)
    }
}
