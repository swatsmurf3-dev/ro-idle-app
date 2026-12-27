package roidle.nucleo

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Habilidades de ataque que el motor sabe simular (pre-renovación): multiplicador de daño, golpes,
 * SP por nivel, elemento, tiempo de lanzamiento y espera. Las que no están aquí no se usan en el
 * cálculo (el bot puede tenerlas igual).
 */
data class HabilidadOfensiva(
    val id: Int,
    val nombre: String,
    val nivel: Int,
    val sp: Int,
    /** Daño físico: multiplicador sobre tu golpe normal. Mágico: golpes de MATK. */
    val multiplicador: Double,
    val magica: Boolean,
    /** Elemento del daño (índice de [TablasDeCombate.ELEMENTOS]); null = el del arma. */
    val elemento: Int?,
    /** Segundos de lanzamiento (antes de DEX) y de espera después. */
    val lanzamiento: Double,
    val espera: Double,
    /** Golpea a varios (Magnum Break, Bowling Bash): rinde más cuando vienen en grupo. */
    val area: Boolean = false,
    val hitExtra: Int = 0,
    /** Lanzamiento fijo (no lo baja la DEX). */
    val fijo: Double = 0.0,
    /** Recarga propia de la habilidad, distinta de espera global. */
    val recarga: Double = 0.0,
    /** Golpes según el tamaño del monstruo [pequeño, mediano, grande] (Perforar: 1, 2, 3); [multiplicador] es con el mediano. */
    val golpesPorTamano: List<Int>? = null,
    /** Golpes: positivo = cada uno se calcula aparte (la DEF por VIT y el refino cuentan en cada uno); negativo = un solo daño repartido en pantalla. */
    val golpes: Int = 1,
    /**
     * El % del daño final para cada clase ("*" = las demás; la clase manda). Vacío = 100 %. Desde la v1.206 es el factor que
     * la wiki «verificada» calcula con el motor del juego: el balance de la clase por el ×0,85 que el juego aplica a casi todas
     * (Disparo Duplo: Arqueiro 85, Caçador 170); para las pocas sin verificar, el balance del motor.
     */
    val ajustes: Map<String, Double> = emptyMap(),
    /** El código del juego (WZ_METEOR…): para el % que da el equipo a esta habilidad (v1.188). */
    val clave: String = "",
    /** Lo que se suma a la % de cada golpe según el blanco o tu nivel (Magnus contra Muertos vivientes y Demonios…). v1.206. */
    val sumas: SumasDeRazon? = null,
    /**
     * Lo que el juego marca en ella, sumando (v1.385; motor del juego, `flagsTempoConjuracao` y `flagsDano`): lo que NO acorta su lanzamiento
     * ([SIN_DES] la DES, [SIN_ESTADOS] las canciones y los buffs, [SIN_EQUIPO] el equipo) y si no le resta la defensa ([SIN_DEFENSA]). Seguimiento,
     * el tiro del rifle, tarda siempre lo mismo: 1,8 s al 10. La app se lo acortaba con la DES (0,6 s con 100) y le daba al rifle el triple de tiros.
     */
    val marcas: Int = 0,
) {
    companion object {
        /** Las partes de [marcas]. */
        const val SIN_DES = 1
        const val SIN_ESTADOS = 2
        const val SIN_EQUIPO = 4
        const val SIN_DEFENSA = 8
    }

    /** Si pega sin que la DEF (o la MDEF) del monstruo le quite nada: Disparo Lacerante, Pilar de Fuego, Espiral Perforante. */
    val sinDefensa: Boolean get() = marcas and SIN_DEFENSA != 0

    /** Cuánto multiplica el juego el daño final de esta habilidad para [clase] (Crux Divinum ×2 con Cruzado…). */
    fun ajuste(clase: String): Double {
        if (ajustes.isEmpty()) return 1.0
        val k = AjustesDelJuego.clave(clase)
        val pct = ajustes.entries.firstOrNull { it.key != "*" && AjustesDelJuego.clave(it.key) == k }?.value ?: ajustes["*"] ?: 100.0
        return AjustesDelJuego.balance(id, clase, pct).coerceIn(10.0, 1000.0) / 100.0
    }

    /**
     * Cuánto rinde cada golpe contra [m] siendo de nivel [nivelBase], respecto de la % de la tabla ([multiplicador] es la base,
     * sin lo que depende del blanco): Magnus pega 130 % contra el elemento Muerto viviente o la raza Demonio y 50 % contra los
     * demás (en vez de 100 %), Alma Espiritual +5 % por nivel contra Muertos vivientes, Esoterismo +1 % por nivel de base.
     */
    fun factorContra(m: MonstruoInfo, nivelBase: Int): Double {
        val s = sumas ?: return 1.0
        val g = if (golpes > 1) (golpesPorTamano?.getOrNull(m.tamano.coerceIn(0, 2))?.takeIf { it > 0 } ?: golpes) else 1
        val base = multiplicadorContra(m.tamano) / g * 100
        if (base <= 0.0) return 1.0
        return max(1.0, base + s.puntos(m, nivelBase)) / base
    }

    /** El multiplicador contra un monstruo de [tamano] (0 pequeño, 1 mediano, 2 grande). */
    fun multiplicadorContra(tamano: Int): Double {
        val g = golpesPorTamano?.takeIf { it.size == 3 && it[1] > 0 } ?: return multiplicador
        return multiplicador * g[tamano.coerceIn(0, 2)] / g[1]
    }
}

/**
 * Lo que la wiki del juego suma a la % de cada golpe de una habilidad (en puntos de %, antes del factor de la clase) según el blanco
 * o tu nivel (juego.json, 9º dato de cada nivel): [impuro] contra el elemento Muerto viviente o la raza Demonio y [puro] contra
 * los demás (Magnus +30 / −50), [muertoVivo] contra el elemento Muerto viviente (Alma Espiritual +5 por nivel), [porNivelBase]
 * por cada nivel de base (Esoterismo +1) y [porTamano] por tamaño [pequeño, mediano, grande] (Estin +10 por nivel y la mitad a los demás). v1.206.
 */
data class SumasDeRazon(val impuro: Int? = null, val puro: Int? = null, val muertoVivo: Int = 0, val porNivelBase: Double = 0.0, val porTamano: List<Int>? = null) {
    fun puntos(m: MonstruoInfo, nivelBase: Int): Double {
        val muertoViviente = m.elemento == ELEMENTO_MUERTO_VIVO
        var p = 0.0
        if (impuro != null || puro != null) p += if (muertoViviente || m.raza == "Demon") (impuro ?: 0) else (puro ?: 0)
        if (muertoViviente) p += muertoVivo
        p += porNivelBase * nivelBase
        porTamano?.getOrNull(m.tamano.coerceIn(0, 2))?.let { p += it }
        return p
    }

    companion object {
        /** El índice del elemento Muerto viviente en las tablas del juego. */
        const val ELEMENTO_MUERTO_VIVO = 9

        fun leer(o: org.json.JSONObject?): SumasDeRazon? {
            if (o == null || o.length() == 0) return null
            return SumasDeRazon(
                o.takeIf { it.has("impuro") }?.optInt("impuro"), o.takeIf { it.has("puro") }?.optInt("puro"), o.optInt("mv"), o.optDouble("base", 0.0),
                o.optJSONArray("tam")?.let { t -> (0 until t.length()).map { t.optInt(it) } }?.takeIf { it.size == 3 },
            )
        }
    }
}

/** Una habilidad de ataque de la wiki (juego.json `habilidades`): números por nivel con los ajustes del servidor. */
class HabilidadWiki(val id: Int, val nombre: String, val clave: String, val magica: Boolean, val area: Boolean, val elemento: Int?, val niveles: List<IntArray>, val multiplicadores: List<Double>,
    val golpesPorTamano: List<Int>? = null, val ajustes: Map<String, Double> = emptyMap(), val sumas: List<SumasDeRazon?> = emptyList(),
    /** Lo que el juego marca en ella ([HabilidadOfensiva.marcas]). */
    val marcas: Int = 0) {
    fun en(nivel: Int): HabilidadOfensiva? {
        if (niveles.isEmpty()) return null
        val i = (nivel - 1).coerceIn(0, niveles.lastIndex)
        val n = niveles[i]
        // n = [sp, golpes, lanzamiento ms, fijo ms, espera ms, recarga ms, hit extra]
        // El catálogo antiguo interpretó porcentajes con separador de miles (1.000%) como 1%.
        // Reparar solo los valores anómalos conocidos; conservar los ajustes normales del servidor.
        val original = multiplicadores[i]
        val corregido = if (original in 0.009..0.013 && clave in setOf("GS_TRACKING", "GS_RAPIDSHOWER", "GS_FULLBUSTER")) original * 1000.0 else original
        // La Luz Divina se lanza en 1 s base para el jugador (motor del juego, `cC`; la wiki: «Conjuração de 1 s, que no jogo sai em 0,6 s
        // com 0 de DES»); la tabla trae los 2 s del clásico (v1.217).
        val lanzaMs = if (clave == "AL_HOLYLIGHT") min(n[2], 1000) else n[2]
        return HabilidadOfensiva(id, nombre, nivel, n[0], corregido, magica, elemento,
            lanzaMs / 1000.0, n[4] / 1000.0, area, n[6], n[3] / 1000.0, n[5] / 1000.0, golpesPorTamano, n[1].takeIf { it != 0 } ?: 1, ajustes, clave,
            sumas.getOrNull(i), marcas)
    }

    companion object {
        fun leer(id: Int, a: org.json.JSONArray): HabilidadWiki {
            val niv = a.optJSONArray(5) ?: org.json.JSONArray()
            val filas = (0 until niv.length()).mapNotNull { niv.optJSONArray(it) }
            return HabilidadWiki(
                id, a.optString(0), a.optString(1), a.optString(2) == "M", a.optInt(3) == 1, a.optInt(4, -1).takeIf { it >= 0 },
                filas.map { f -> intArrayOf(f.optInt(0), f.optInt(2), f.optInt(3), f.optInt(4), f.optInt(5), f.optInt(6), f.optInt(7)) },
                filas.map { it.optDouble(1, 1.0) },
                a.optJSONArray(6)?.let { g -> (0 until g.length()).map { g.optInt(it, 1) } }?.takeIf { it.size == 3 },
                a.optJSONObject(7)?.let { o -> o.keys().asSequence().associateWith { k -> o.optDouble(k, 100.0) } } ?: emptyMap(),
                filas.map { SumasDeRazon.leer(it.optJSONObject(8)) },
                a.optInt(8, 0),
            )
        }
    }
}

object TablaHabilidades {
    fun de(id: Int, nivel: Int, nombre: String, clave: String = ""): HabilidadOfensiva? {
        val lv = nivel.coerceIn(1, 10)
        val codigo = clave.ifBlank { null } ?: CLAVES[id]
        fun h(mult: Double, sp: Int, magica: Boolean = false, elem: Int? = null, lanz: Double = 0.0, esp: Double = 0.0, area: Boolean = false, hit: Int = 0) =
            HabilidadOfensiva(id, nombre, lv, sp, mult, magica, elem, lanz, esp, area, hit, clave = codigo.orEmpty())
        return when (codigo) {
            "SM_BASH" -> h(1 + 0.3 * lv, if (lv <= 5) 8 else 15, hit = 5 * lv)
            "SM_MAGNUM" -> h(1 + 0.2 * lv, 30, elem = 3, esp = 2.0, area = true, hit = 10 * lv)
            "AC_DOUBLE" -> h(2 * (1 + 0.1 * lv), 12)
            "AC_SHOWER" -> h(0.75 + 0.05 * lv, 15, area = true)
            "MC_MAMMONITE" -> h(1 + 0.5 * lv, 5)
            "TF_POISON" -> h(1.0, 12, elem = 5)
            "KN_PIERCE" -> h(2 * (1 + 0.1 * lv), 7, hit = 5 * lv)
            "KN_BOWLINGBASH" -> h(1 + 0.4 * lv, 13 + lv, esp = 0.7, area = true)
            "KN_BRANDISHSPEAR" -> h(1 + 0.2 * lv, 12, esp = 1.0, area = true)
            "AS_SONICBLOW" -> h(3 + 0.5 * lv, 14 + 2 * lv, esp = 2.0)
            "AS_GRIMTOOTH" -> h(1 + 0.2 * lv, 3, area = true)
            "HT_BLITZBEAT" -> null
            "CR_SHIELDCHARGE" -> h(1 + 0.2 * lv, 10)
            "CR_HOLYCROSS" -> h(2 * (1 + 0.35 * lv), 10 + lv, elem = 6)
            "MO_FINGEROFFENSIVE" -> h(1 + 0.5 * lv, 10, lanz = 1.0, esp = 0.5)
            "BS_HAMMERFALL" -> null
            "MG_COLDBOLT" -> h(lv.toDouble(), 10 + 2 * lv, magica = true, elem = 1, lanz = 0.7 * lv, esp = 0.8 + 0.2 * lv)
            "MG_FIREBOLT" -> h(lv.toDouble(), 10 + 2 * lv, magica = true, elem = 3, lanz = 0.7 * lv, esp = 0.8 + 0.2 * lv)
            "MG_LIGHTNINGBOLT" -> h(lv.toDouble(), 10 + 2 * lv, magica = true, elem = 4, lanz = 0.7 * lv, esp = 0.8 + 0.2 * lv)
            "MG_SOULSTRIKE" -> h(((lv + 1) / 2).toDouble(), 10 + 2 * ((lv + 1) / 2), magica = true, elem = 8, lanz = 0.5, esp = 1.2)
            "MG_NAPALMBEAT" -> h(0.8 + 0.1 * lv, 9 + lv, magica = true, elem = 8, lanz = 1.0, esp = 1.0, area = true)
            "MG_FIREBALL" -> h(0.7 + 0.1 * lv, 25, magica = true, elem = 3, lanz = 1.5, esp = 1.5, area = true)
            "WZ_EARTHSPIKE", "SA_EARTHSPIKE" -> h(lv.toDouble(), 10 + 2 * lv, magica = true, elem = 2, lanz = 0.7 * lv, esp = 0.8 + 0.2 * lv)
            "WZ_JUPITEL" -> h((lv + 2).toDouble(), 15 + 2 * lv, magica = true, elem = 4, lanz = 2.0 + 0.5 * lv, esp = 0.5)
            "AL_HOLYLIGHT" -> h(1.25, 15, magica = true, elem = 6, lanz = 2.0, esp = 0.5)
            else -> null
        }
    }

    /** Ids del juego → clave (por si el bot no manda la clave). */
    private val CLAVES = mapOf(
        5 to "SM_BASH", 7 to "SM_MAGNUM", 46 to "AC_DOUBLE", 47 to "AC_SHOWER", 42 to "MC_MAMMONITE", 52 to "TF_POISON",
        56 to "KN_PIERCE", 62 to "KN_BOWLINGBASH", 57 to "KN_BRANDISHSPEAR", 136 to "AS_SONICBLOW", 137 to "AS_GRIMTOOTH",
        250 to "CR_SHIELDCHARGE", 253 to "CR_HOLYCROSS", 267 to "MO_FINGEROFFENSIVE",
        14 to "MG_COLDBOLT", 19 to "MG_FIREBOLT", 20 to "MG_LIGHTNINGBOLT", 13 to "MG_SOULSTRIKE", 11 to "MG_NAPALMBEAT", 17 to "MG_FIREBALL",
        90 to "WZ_EARTHSPIKE", 84 to "WZ_JUPITEL", 156 to "AL_HOLYLIGHT",
    )
}

/** Lo que el motor decide sobre las habilidades en un mapa. */
data class Estrategia(
    val usarHabilidades: Boolean,
    val habilidad: HabilidadOfensiva?,
    val razon: String,
    /** Segundos promedio para matar con solo ataque básico y con la estrategia elegida. */
    val segBasico: Double,
    val segConEstrategia: Double,
    val spPorHora: Double,
    /** Qué parte de los usos puede pagar tu SP (1 = todos): con menos, la compra de pociones de SP. */
    val alcanzaSp: Double,
    /**
     * Monstruos que caen por cada pelea (v1.188): 1 con una habilidad de un objetivo; con una de área, 1 + los que alcanza en las peleas
     * en que la usa (el bot la usa solo con 2 o más juntos).
     */
    val objetivos: Double = 1.0,
    /** Cuántos te pegan a la vez en una pelea de área (para la peor pelea; hasta 3). */
    val atacantesEnArea: Double = 1.0,
    /**
     * La parte de las peleas en que la usa (v1.188): lo que alcanza su SP y, con una de área, solo las peleas con 2 o más juntos. Antes eso
     * iba en [alcanzaSp] y la compra de SP lo leía como «tu SP no alcanza».
     */
    val uso: Double = alcanzaSp,
    /** Con una de área, los que caen en una pelea en que la usa (1 + los que alcanza); 1 con las de un objetivo. */
    val enArea: Double = 1.0,
)

/**
 * El daño en área (v1.188). El bot usa una habilidad de área solo con 2 o más monstruos juntos («Os golpes em área do padrão só saem
 * com 2 ou mais monstros lutando com você»; con la vida al 70 % o más cuentan también los que están junto al objetivo), nunca te atacan
 * más de 3 a la vez, y cada uso le pega a todos los que alcanza. Los que alcanza: los agresivos que ya te atacan (el modelo de agresivos
 * del motor) más los que hay alrededor según la densidad del mapa (monstruos del mapa entre sus casillas pisables, del .gat) por las
 * casillas del área (la tabla de áreas del motor del juego; si no está, la de la wiki).
 */
object DanoEnArea {
    /** El lado del área de cada habilidad en casillas (la tabla `aneis` del motor del juego, 29-nov-2026), por id y nivel. */
    private val ANEIS: Map<Int, List<Int>> = mapOf(
        21 to List(10) { 5 }, 47 to List(10) { 5 }, 70 to List(10) { 7 }, 79 to List(10) { 9 }, 83 to List(10) { 13 },
        85 to List(10) { 13 }, 89 to List(10) { 11 }, 91 to List(5) { 5 }, 110 to List(5) { 5 }, 229 to List(5) { 3 },
        521 to List(10) { 3 }, 536 to List(5) { 5 }, 538 to listOf(3, 3, 3, 5, 5, 5, 7, 7, 7, 9),
    )
    /** La wiki de las que el motor no publica: el radio (el lado es 2·radio + 1). */
    private val RADIO_WIKI = mapOf(7 to 2, 17 to 2, 57 to 2, 62 to 1, 81 to 7, 137 to 1, 153 to 1, 214 to 1, 273 to 2, 413 to 2, 417 to 1,
        516 to 3, 520 to 4, 525 to 1, 527 to 3, 1006 to 1)
    /** El Ataque Espiritual reparte el daño entre los que alcanza (no pega más); el Último Dragón es de área solo con el espíritu del Monge. */
    private val REPARTE = setOf(11)

    /** Casillas que cubre [h] (el Crux Magnum, una cruz de hasta 4 casillas alrededor: 17). */
    fun casillas(h: HabilidadOfensiva): Int {
        if (h.id == 254) return 17
        val lado = ANEIS[h.id]?.let { it.getOrNull(h.nivel - 1) ?: it.last() } ?: RADIO_WIKI[h.id]?.let { 2 * it + 1 } ?: 3
        return lado * lado
    }

    /** ¿Cuenta como de área para [yo]? */
    fun deArea(yo: Luchador, h: HabilidadOfensiva): Boolean = h.area && h.id !in REPARTE && (h.id != 273 || yo.habSpFijo.containsKey(273))

    /**
     * Cuántos otros monstruos alcanza en promedio un uso de [h] en [mapa]: los agresivos que se suman ([pSuma]) y los vecinos por la
     * densidad del mapa; hasta 3 (con más, el bot ya no los junta).
     */
    fun otros(h: HabilidadOfensiva, mapa: String, datos: DatosDelJuego, pSuma: Double): Double {
        val info = datos.mapas[mapa] ?: return 0.0
        val total = info.spawn.sumOf { it.second }
        val vecinos = if (info.pisables > 0 && total > 1) (total - 1) * casillas(h).toDouble() / info.pisables else 0.0
        return (pSuma + vecinos).coerceIn(0.0, 3.0)
    }
}

/**
 * Las habilidades de suelo pegan varias oleadas al mismo blanco en cada lanzamiento (motor del juego, `ondasPorUso`, y la unidad de
 * cada una: duración e intervalo; v1.217). Antes la app contaba una sola: la Ventisca salía casi 8 veces más floja, la Lluvia de
 * Meteoros hasta 7, Magnus 2 a 3, la Barrera de Fuego 5 a 14 y la Ira de Thor 4, y el bot no las elegía donde rinden.
 */
object Oleadas {
    /**
     * Magnus relanzado en cuanto se puede (una luz cada 3 s mientras dura, 4 s + 1 por nivel; la nueva corta a la anterior): las luces
     * que le llegan al blanco por uso, del motor del juego con el bot relanzándola (sola, 2 a 5).
     */
    private val MAGNUS = doubleArrayOf(2.0, 2.0, 2.3, 2.3, 2.3, 2.5, 2.5, 2.5, 3.0, 3.0)

    /** Las oleadas de [h] que le llegan en promedio a [m] por lanzamiento (1 = las que no son de suelo). */
    fun por(h: HabilidadOfensiva, m: MonstruoInfo?): Double = when (h.clave) {
        // 10 nevadas en 4,6 s; cada 3 golpes congela (no a jefes, mini jefes incluidos (v1.248), ni a no muertos) y la siguiente le pega el
        // 25 % (Agua contra congelado).
        "WZ_STORMGUST" -> if (m == null || m.claseBoss || m.elemento == SumasDeRazon.ELEMENTO_MUERTO_VIVO) 10.0 else 7.75
        "WZ_VERMILION" -> 4.0                                  // 4 truenos, uno cada 1,25 s
        "WZ_METEOR" -> 2.0 + h.nivel.coerceIn(1, 10) / 2       // los meteoros: 2 en el 1, 7 en el 10
        "MG_FIREWALL" -> h.nivel.coerceIn(1, 10) + 4.0         // los golpes de cada celda: 5 en el 1, 14 en el 10
        "PR_MAGNUS" -> MAGNUS[(h.nivel - 1).coerceIn(0, 9)]
        "CR_GRANDCROSS" -> 5.7                                 // la cruz alcanza al blanco unas 6 veces en 0,95 s
        "AM_DEMONSTRATION" -> duracion(h)                      // la bomba quema una vez por segundo mientras dura
        else -> 1.0
    }

    /**
     * Segundos que la unidad de [h] se queda en el suelo sin que se pueda poner otra encima (0 = las demás). La Demostración dura
     * 40 s en el 1 y 5 más por nivel, pega cada 1 s y no se repite en la misma celda: el bot la pone una vez por monstruo y mientras
     * arde le pega con el arma (motor del juego: 391 por segundo de la bomba y 40 del arma de un Alquimista 60 contra un Guerrero Orc).
     */
    fun duracion(h: HabilidadOfensiva): Double = when (h.clave) {
        "AM_DEMONSTRATION" -> 35.0 + 5 * h.nivel.coerceIn(1, 5)
        else -> 0.0
    }

    /** Segundos entre una oleada y la siguiente (lo que tarda en caer la que termina al monstruo). */
    fun cada(h: HabilidadOfensiva): Double = when (h.clave) {
        "WZ_STORMGUST" -> 0.45
        "WZ_VERMILION" -> 1.25
        "WZ_METEOR" -> 1.0
        "MG_FIREWALL" -> 0.02
        "PR_MAGNUS" -> 3.0
        "CR_GRANDCROSS" -> 0.17
        "AM_DEMONSTRATION" -> 1.0
        else -> 0.0
    }
}

object EstrategiaDeHabilidades {
    /**
     * Compatibilidad clásica de armas de fuego: solo se recomienda lo que puede usar el arma equipada. v1.240: Blandir Lanza, solo montado en
     * el Peco Peco (motor del juego, `Requires.State: Riding`); si no se sabe ([Luchador.montado] null), cuenta como antes.
     */
    fun compatible(yo: Luchador, h: HabilidadOfensiva): Boolean =
        ReglasHabilidades.compatibleArma(h.id, yo.armaTipo) && !(h.id == Maestrias.BRANDIR_LANZA && yo.montado == false)

    /** Restricciones adicionales para la selección automática; no niega capacidades manuales del juego. */
    fun utilizable(yo: Luchador, h: HabilidadOfensiva, spMax: Int): Boolean =
        compatible(yo, h) && ReglasHabilidades.ataqueSimulable(h.id) && spDe(yo, h) <= spMax &&
            (h.id == 77 || !h.magica || yo.matkMax > 0)

    /**
     * El SP que gasta de verdad un uso de [h]: con lo que cambian las canciones (Dança Cigana), el equipo y los espíritus (v1.188;
     * los combos del Monje con su espíritu cuestan 2).
     */
    fun spDe(yo: Luchador, h: HabilidadOfensiva): Double {
        yo.habSpFijo[h.id]?.let { return it.toDouble() }
        val pct = (100 + yo.spUsoPct + yo.efectos.spUsoPct).coerceAtLeast(0) / 100.0
        return AjustesDelJuego.sp(h.id, yo.clase, h.sp) * pct * (yo.habSp[h.id] ?: 1.0)
    }

    /** Cómo se reparte el tiempo al usar una habilidad una y otra vez: [basicos] golpes normales caben en cada [ciclo]. */
    data class Ritmo(val lanzamiento: Double, val ciclo: Double, val basicos: Int)

    /**
     * El ritmo real de una habilidad en este juego (medido con su motor, coincide al centésimo): el lanzamiento es el
     * 60 % del clásico y se anula con DEX 150; después hay que esperar lo que diga la habilidad (o al menos lo que
     * tarda una acción), y mientras espera el bot NO se queda quieto: mete golpes normales cada vez que su ataque está
     * listo, desde que termina de lanzar, siempre que la acción de ese golpe acabe antes de que la habilidad vuelva a estar
     * lista. El ciclo es lo que tarda la habilidad en estar lista otra vez: el golpe normal no lo alarga (v1.217, motor del
     * juego `simularSustentado`; antes la app esperaba a que terminara el último golpe y las Lanzas de Fuego 10 del Bruxo
     * salían cada 3,98 s, no cada 3,56 s, y Lâminas Destruidoras cada 1,67 s, no 1,5).
     * Golpe Fulminante: 0,53 s por uso. Lanzas de Fuego 10 del Bruxo 85: 3,56 s con 4 golpes en medio.
     */
    fun ritmo(yo: Luchador, h: HabilidadOfensiva): Ritmo {
        // v1.188: el % del lanzamiento y de la espera que dan las canciones (Poema de Bragi) y el equipo; los espíritus, la espera de su habilidad.
        // v1.385: lo que a esta habilidad no se lo acorta ([HabilidadOfensiva.marcas]: Seguimiento, ni la DES ni las canciones).
        fun acorta(que: Int) = h.marcas and que == 0
        val lanzaPct = (100 + (if (acorta(HabilidadOfensiva.SIN_ESTADOS)) yo.lanzamientoPct else 0) +
            (if (acorta(HabilidadOfensiva.SIN_EQUIPO)) yo.efectos.castPct else 0)).coerceAtLeast(0) / 100.0
        val porDes = if (acorta(HabilidadOfensiva.SIN_DES)) max(0.0, 1 - yo.atributos.dex / AjustesDelJuego.DEX_SIN_LANZAMIENTO) else 1.0
        val esperaPct = (100 + yo.esperaPct + yo.efectos.delayPct).coerceAtLeast(0) / 100.0 * (yo.habEspera[h.id] ?: 1.0)
        val lanza = h.lanzamiento * porDes * AjustesDelJuego.factorLanzamiento(yo.clase) * lanzaPct + h.fijo
        val accion = yo.accionSeg
        // Una unidad que no se repite en la misma celda (la Demostración) no se vuelve a poner mientras arde (v1.217).
        val lista = max(max(lanza + AjustesDelJuego.espera(h.id, yo.clase, h.espera) * AjustesDelJuego.factorEspera(yo.clase) * esperaPct, h.recarga * AjustesDelJuego.FACTOR_RECARGA), max(accion, lanza + Oleadas.duracion(h)))
        val i = max(0.05, yo.intervaloSeg)
        // El primer golpe normal, al cumplirse el intervalo del ataque y no antes de terminar de lanzar.
        val margen = min(accion, i)
        val primero = max(i, lanza)
        val n = if (primero + margen > lista + 1e-6) 0 else floor((lista + 1e-6 - margen - primero) / i).toInt() + 1
        return Ritmo(lanza, lista, n)
    }

    /** Segundos entre un uso y el siguiente. */
    fun tiempoUso(yo: Luchador, h: HabilidadOfensiva): Double = ritmo(yo, h).ciclo

    /** SP que regeneras por segundo de pie (pre-renovación: 1 + SPmáx/100 + INT/6 cada 8 s, cada parte sin decimales, como en el juego). */
    fun regenSp(spMax: Int, int: Int): Double = (1 + spMax / 100 + int / 6) / 8.0

    /**
     * SP por segundo de Aumentar Recuperación de SP mientras está quieto (peleando): 6 + 0,4 % del SP máximo por nivel cada 10 s
     * (v1.186; wiki de la habilidad). Un Bruxo con 700 de SP y la habilidad en 10 recupera 8,8 SP/s así, cuatro veces lo natural.
     */
    fun regenSpHabilidad(nivel: Int, spMax: Int): Double = if (nivel <= 0) 0.0 else nivel * (6 + spMax * 0.004) / 10.0

    /**
     * El SP que devuelve Drenaje de Almas al matar a [m] con [h] (v1.374; motor y wiki del juego): el nivel del monstruo × (95 + 15 por
     * nivel) %, solo con magia de un solo objetivo (las de suelo y las de área no cuentan). Al 10, con un monstruo de nivel 80, 196 SP:
     * lo que cuestan seis Lanzas al 10. El SP máximo de más (+2 % por nivel) ya viene en el que manda el servidor.
     */
    fun spDeDrenaje(yo: Luchador, h: HabilidadOfensiva, m: MonstruoInfo): Double =
        if (yo.nivelDrenaje <= 0 || !h.magica || DanoEnArea.deArea(yo, h) || Oleadas.por(h, m) > 1) 0.0
        else m.nivel * (95 + 15 * yo.nivelDrenaje) / 100.0

    /** Segundos que tarda una pelea si cada golpe es [h] (mientras alcance el SP), y el SP que gasta. */
    fun pelea(yo: Luchador, p: Pelea, h: HabilidadOfensiva, t: TablasDeCombate): Pair<Double, Double> = peleaCon(yo, p, h, t).let { it.segundos to it.sp }

    /**
     * Una pelea con [h] (v1.304): sus segundos y su SP, y además cuántas veces se usa la habilidad y cuántos golpes normales mete el bot
     * entre un uso y el siguiente, para contar la munición ([Municion.tirosHora]). Sin poder usarla, todo infinito y ningún golpe.
     */
    data class ConHabilidad(val segundos: Double, val sp: Double, val usos: Double, val basicos: Double)

    fun peleaCon(yo: Luchador, p: Pelea, h: HabilidadOfensiva, t: TablasDeCombate): ConHabilidad {
        val m = p.monstruo
        val nunca = ConHabilidad(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, 0.0)
        if (!compatible(yo, h) || !ReglasHabilidades.ataqueSimulable(h.id) || !ReglasHabilidades.objetivoValido(h.id, m)) return nunca
        val ritmo = ritmo(yo, h)
        val sp = spDe(yo, h)
        if (h.id == 77) {
            val usos = ReglasHabilidades.usosEsconjurar(yo, m, h.nivel, t)
            return ConHabilidad(usos * ritmo.ciclo, usos * sp, usos, 0.0)
        }
        val porUso = danoPorUso(yo, p, h, t)
        if (porUso <= 0.0) return nunca
        // En cada ciclo entran además los golpes normales que el bot mete mientras la habilidad espera.
        val porCiclo = porUso + ritmo.basicos * p.danoPorGolpe
        val usos = ceil(m.hp / porCiclo)
        // El último uso no espera: solo cuenta su lanzamiento (y al menos lo que un golpe normal, como en el cálculo del básico); si
        // pega en oleadas, hasta la que lo termina (v1.217).
        val oleadas = Oleadas.por(h, m)
        val faltan = if (oleadas > 1) ceil((m.hp - (usos - 1) * porCiclo).coerceAtLeast(1.0) / (porUso / oleadas)).coerceIn(1.0, ceil(oleadas)) else 1.0
        val ultimo = min(ritmo.ciclo, max(ritmo.lanzamiento + (faltan - 1) * Oleadas.cada(h), yo.intervaloSeg))
        // Lo que devuelve Drenaje de Almas al caer se descuenta de lo que cuesta la pelea (v1.374): nunca menos de nada.
        return ConHabilidad((usos - 1) * ritmo.ciclo + ultimo, max(0.0, usos * sp - spDeDrenaje(yo, h, m)), usos, (usos - 1) * ritmo.basicos)
    }

    /** El daño promedio de un uso de [h] contra el monstruo de [p], ya con la probabilidad de acertar y el balance de tu clase. */
    fun danoPorUso(yo: Luchador, p: Pelea, h: HabilidadOfensiva, t: TablasDeCombate): Double = danoPorUsoBase(yo, p, h, t) * (yo.habExtra[h.id] ?: 1.0)

    private fun danoPorUsoBase(yo: Luchador, p: Pelea, h: HabilidadOfensiva, t: TablasDeCombate): Double {
        val m = p.monstruo
        val porUso: Double
        if (h.clave == GRAN_CRUZ) {
            // v1.217: híbrida, con el Sagrado dos veces y sin el factor de clase de la wiki (×2,5), que con el elemento una sola vez daba
            // casi lo mismo contra un Guerrero Orc pero la mitad contra los no muertos (donde más se usa).
            porUso = MotorDeCaza.granCruz(yo, m, t, h.multiplicador * h.factorContra(m, yo.nivel) * yo.efectos.habMult(h.clave), h.elemento ?: 6) * GRAN_CRUZ_MEDIDO
        } else if (h.magica) {
            val matk = (yo.matkMin + yo.matkMax) / 2.0
            val elem = (h.elemento?.let { t.elemento(it, m.elemento, m.elementoNivel) } ?: 100) / 100.0
            // Por golpe, como el juego (wiki, «cadeia mágica»): MATK × la % del golpe, luego la MDEF en % y luego INT + VIT/2 del
            // monstruo. v1.186: antes la % se aplicaba después de la defensa (bien solo para las lanzas, de 100 % por golpe); la Luz
            // Divina (200 % en un golpe) salía un 18 a 30 % más baja.
            val golpes = if (h.golpes > 1) h.golpes else 1
            // v1.206: con lo que la wiki suma según el blanco o tu nivel (Magnus 130 % contra Muertos vivientes y Demonios, 50 % contra los demás).
            val razonGolpe = h.multiplicador / golpes * h.factorContra(m, yo.nivel)
            // v1.188: el % del equipo en esta habilidad multiplica la % del golpe (antes de la MDEF) y las cartas de magia contra raza, al final.
            // v1.385: el Pilar de Fuego no lo para la MDEF (motor del juego, `IgnoreDefense`).
            val mdef = if (h.sinDefensa) 0.0 else yo.efectos.mdefDe(m)
            val resta = if (h.sinDefensa) 0 else m.int + m.vit / 2
            porUso = golpes * max(1.0, matk * razonGolpe * yo.efectos.habMult(h.clave) * (100 - mdef) / 100.0 - resta) * elem *
                h.ajuste(yo.clase) * yo.efectos.multMagico(m)
        } else if (h.clave == TERROR_ACIDO) {
            // v1.217 (motor del juego y wiki de la habilidad): (ATQ − VIT del monstruo) × la %, sin DEF, sin refino ni maestrías y sin fallar.
            val total = h.multiplicadorContra(m.tamano) * h.factorContra(m, yo.nivel)
            porUso = MotorDeCaza.terrorAcido(yo, m, t, total * yo.efectos.habMult(h.clave), h.elemento ?: yo.elementoAtaque) * h.ajuste(yo.clase)
        } else if (h.id in PatadasDeTaekwon.PATADAS) {
            // Las patadas del Taekwon llevan lo de Velocidad, y la Contrapatada nunca falla (v1.388).
            porUso = PatadasDeTaekwon.danoSinMedir(yo, h, m, t) * (if (PatadasDeTaekwon.TODAS.any { it.patada == h.id && it.noFalla }) 1.0 else min(1.0, p.aciertoPct / 100))
        } else {
            // La % de la habilidad va antes de la DEF; el refino y la maestría se suman una vez por golpe, sin multiplicar.
            val total = h.multiplicadorContra(m.tamano) * h.factorContra(m, yo.nivel)
            val g = if (h.golpes > 1) (h.golpesPorTamano?.getOrNull(m.tamano.coerceIn(0, 2))?.takeIf { it > 0 } ?: h.golpes) else 1
            val acierto = min(1.0, p.aciertoPct / 100 + h.hitExtra / 100.0)
            // Sin elemento propio, el del arma: con arco o arma de fuego, el de la flecha o bala puesta (antes siempre neutro).
            porUso = g * MotorDeCaza.golpe(yo, m, t, total / g * yo.efectos.habMult(h.clave), h.elemento ?: yo.elementoAtaque, h.sinDefensa) * h.ajuste(yo.clase) * acierto
        }
        // Las de suelo pegan varias oleadas al mismo blanco en cada uso (v1.217).
        return porUso * Oleadas.por(h, m)
    }

    private const val TERROR_ACIDO = "AM_ACIDTERROR"
    private const val GRAN_CRUZ = "CR_GRANDCROSS"
    /** Lo que el motor del juego da de más sobre la fórmula de la Gran Cruz (medido en 17 monstruos: 1,09 en los neutros, 1,03 a 1,05 en los no muertos). */
    private const val GRAN_CRUZ_MEDIDO = 1.07

    /**
     * Elige: solo ataque básico si los monstruos caen en 1–2 golpes o si ninguna habilidad ahorra al
     * menos el 3 % del tiempo con el SP que regeneras (el SP sin usar se pierde); si no, la que más ahorra.
     */
    fun elegir(yo: Luchador, peleas: List<Pair<Pelea, Double>>, habilidades: List<HabilidadOfensiva>, t: TablasDeCombate, spMax: Int, busquedaSeg: Double,
               /** El SP por segundo que además le dan sus pociones de SP (v1.380; [PocionesDeSp]). */
               spExtraSeg: Double = 0.0,
               /** Cuántos otros monstruos alcanza cada habilidad de área (v1.188; [DanoEnArea.otros]); 0 = ninguno. */
               area: (HabilidadOfensiva) -> Double = { 0.0 }): Estrategia {
        val total = peleas.sumOf { it.second }.coerceAtLeast(0.0001)
        val segBasico = peleas.sumOf { it.first.segundos * it.second } / total
        val golpes = peleas.sumOf { it.first.golpes * it.second } / total
        val disponibles = habilidades.filter { utilizable(yo, it, spMax) }
        // Con una de área que alcanza a otros, conviene aunque caigan rápido (mata a varios por uso).
        val hayArea = disponibles.any { DanoEnArea.deArea(yo, it) && area(it) >= 0.05 }
        if (golpes <= 2.2 && !hayArea) return Estrategia(false, null, "Caen en ${"%.1f".format(golpes)} golpes: con ataque básico basta y no gastas SP.", segBasico, segBasico, 0.0, 1.0)
        if (disponibles.isEmpty()) return Estrategia(false, null, "No tienes habilidades de ataque que el motor sepa simular.", segBasico, segBasico, 0.0, 1.0)
        val regen = regenSp(spMax, yo.atributos.int) * yo.multRegenSp + spExtraSeg
        // La Recuperación de SP solo quieto: mientras pelea, no mientras busca al siguiente (v1.186).
        val regenQuieto = regenSpHabilidad(yo.nivelRecuperarSp, spMax)
        var mejor: Estrategia? = null
        var mejorPuntaje = segBasico + busquedaSeg
        for (h in disponibles) {
            val lambda = if (DanoEnArea.deArea(yo, h)) area(h) else 0.0
            // Área (v1.188): con λ otros alrededor (en promedio), la parte de las peleas con 2 o más es 1 − e^−λ y en esas caen 1 + λ/(1 − e^−λ).
            val p2 = if (lambda > 0) 1 - Math.exp(-lambda) else 0.0
            val enArea = if (p2 > 0) 1 + lambda / p2 else 1.0
            val porMonstruo = peleas.map { (p, w) ->
                val uso = pelea(yo, p, h, t)
                // Con área se usa aunque mate igual de rápido a uno (mata a varios); si no, solo si es más rápida que el golpe normal.
                val sirve = uso.first.isFinite() && uso.second.isFinite() && (uso.first < p.segundos || (p2 > 0 && uso.first < p.segundos * enArea))
                Triple(p, w, if (sirve) uso else p.segundos to 0.0)
            }
            val segSkill = porMonstruo.sumOf { it.third.first * it.second } / total
            val spPorAbate = porMonstruo.sumOf { it.third.second * it.second } / total
            if (p2 <= 0 && segSkill >= segBasico) continue
            if (p2 > 0 && spPorAbate <= 0.0) continue
            // Lo que el SP alcanza a pagar, en equilibrio: si una parte «a» de las peleas usa la habilidad, se gasta a·SP por
            // abate y se regenera durante a·pelea con habilidad + (1−a)·pelea a golpes + búsqueda (lo natural) y solo durante las
            // peleas (la Recuperación de SP, quieto). Igualando:
            // a = ((regen + quieto)·básico + regen·búsqueda) / (SP + (regen + quieto)·(básico − habilidad)). (Antes se contaba solo
            // el ciclo con habilidad, más corto, y salía menos SP del que de verdad alcanza.)
            val peleando = regen + regenQuieto
            // De área solo se usa en la parte p2 de las peleas: el SP y el tiempo que cuesta, en esa parte.
            val spUso = if (p2 > 0) p2 * spPorAbate else spPorAbate
            val segUso = if (p2 > 0) p2 * segSkill + (1 - p2) * segBasico else segSkill
            val alcanza = if (spUso <= 0.0) 1.0
                else ((peleando * segBasico + regen * busquedaSeg) / (spUso + peleando * max(0.0, segBasico - segUso))).coerceIn(0.0, 1.0)
            val uso = if (p2 > 0) p2 * alcanza else alcanza
            val segEfectivo = uso * segSkill + (1 - uso) * segBasico
            val objetivos = 1 + uso * (enArea - 1)
            // Lo que cuesta cada abate con la búsqueda: con área, cada pelea (y su búsqueda) da [objetivos] abates.
            val puntaje = (segEfectivo + busquedaSeg) / objetivos
            val ahorro = (segBasico + busquedaSeg - puntaje) / (segBasico + busquedaSeg)
            val spHora = uso * spPorAbate * 3600 / puntaje.coerceAtLeast(0.01) / objetivos
            // El SP que regeneras se pierde si no lo usas: cualquier ahorro de 3 % o más ya vale la pena.
            val e = Estrategia(ahorro >= 0.03, h, "", segBasico, segEfectivo, spHora, alcanza, objetivos, if (p2 > 0) min(3.0, enArea) else 1.0,
                uso = uso, enArea = enArea)
            if (mejor == null || puntaje < mejorPuntaje) { mejor = e; mejorPuntaje = puntaje }
        }
        val m = mejor ?: return Estrategia(false, null, "Tus habilidades no matan más rápido que el golpe normal aquí.", segBasico, segBasico, 0.0, 1.0)
        val ahorro = ((segBasico + busquedaSeg - mejorPuntaje) / (segBasico + busquedaSeg) * 100).toInt()
        val deArea = m.objetivos > 1.0001
        return if (m.usarHabilidades) m.copy(razon = "${m.habilidad!!.nombre} Nv ${m.habilidad.nivel} " +
                (if (deArea) "(de área: ~%.1f monstruos por pelea) ".format(m.objetivos) else "") + "mata un $ahorro% más rápido" +
                if (deArea) ": la usa con 2 o más juntos (el ${(m.uso * 100).toInt()}% de las peleas)." else
                if (m.alcanzaSp < 1) ": la usa cuando tiene SP (alcanza para el ${(m.alcanzaSp * 100).toInt()}% de los monstruos) y si no, golpe normal." else "; tu SP se recupera entre peleas.")
            else m.copy(usarHabilidades = false, segConEstrategia = m.segBasico, spPorHora = 0.0, objetivos = 1.0, atacantesEnArea = 1.0,
                razon = "Ataque básico: ${m.habilidad!!.nombre} ahorraría menos del 3% (tu SP no alcanza para más).")
    }
}
