package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

/**
 * Motor de combate pre-renovación (las fórmulas que usa RO Classic Idle, según su wiki: `calc.js`
 * «Fórmulas pré-renovação», tablas `elemental` y `size`). Simula cuánto tardas en matar a cada
 * monstruo con TUS números (ATK, HIT, crítico, ASPD, DEF, FLEE, HP) y cuánto daño te hace, y de ahí
 * saca abates por hora, EXP, zeny (vendiendo el botín al NPC, menos pociones) y el riesgo de morir.
 *
 * Lo que no cuenta: skills (el bot puede usarlas y matar más rápido), cartas y bonos de equipo que
 * no salen en los números que manda el servidor, y monstruos agresivos que se suman mientras peleas.
 */

/**
 * Un monstruo de la wiki (juego.json `monstruos`) con lo que la wiki no publica y el motor del juego sí (`monstruosMotor`, v1.217):
 * [intervaloMs] es el retraso real entre sus golpes, [factorEsquiva] la parte de su esquiva que cuenta, [corte] lo que queda del daño
 * que te hace y [variantes] lo que cambia en algunos mapas ([en]).
 */
data class MonstruoInfo(
    val id: Int, val nombre: String, val nombrePt: String, val nivel: Int, val hp: Int,
    val atkMin: Int, val atkMax: Int, val def: Int, val mdef: Int,
    val str: Int, val agi: Int, val vit: Int, val int: Int, val dex: Int, val luk: Int,
    val elemento: Int, val elementoNivel: Int, val tamano: Int, val raza: String,
    val exp: Int, val expClase: Int, val intervaloMs: Int, val agresivo: Boolean, val jefe: Boolean, val ataca: Boolean,
    /** (objeto, probabilidad en diezmilésimas) según la wiki. */
    val dropsWiki: List<Pair<Int, Int>>,
    /**
     * La parte de su esquiva que cuenta (v1.217; motor del juego, `fatorDeFlee`): su FLEE es (nivel + AGI) × esto. 0,8 en 227 de los 456
     * monstruos: la Dríade esquiva 100 y no 125, el Grand Peco 99 y no 124. Antes la app acertaba un 67 % donde el juego acierta un 93 %.
     */
    val factorEsquiva: Double = 1.0,
    /**
     * Lo que queda del daño que te hace (v1.217; motor del juego, `corteDeDanoDaEscadaAlta`): 0,15 en los Acidus, los Dimik y los del
     * Laboratorio 2, 0,23 en los del Laboratorio 3, 0,0227 en los de Thor; 1 en el resto. Antes la app contaba ese daño entero (hasta 44
     * veces de más) y daba por mortales esos mapas.
     */
    val corte: Double = 1.0,
    /** Lo que cambia en algunos mapas (v1.217): HP, corte y esquiva por mapa ([en]). */
    val variantes: Map<String, Variante> = emptyMap(),
    /**
     * Lo que se multiplica la chance de su botín (v1.238): 0,5 en la Guarida de los Jefes si también vive fuera de ella ([DatosDelJuego.monstruo]);
     * 1 en el resto. Solo las chances publicadas: la carta estimada (1 en 10 000) queda igual.
     */
    val factorBotin: Double = 1.0,
    /**
     * Mini jefe del juego (v1.248; juego.json `monstruos`, posición 25): más fuerte que los comunes, pero se caza (en la Guarida de los Jefes
     * solo hay de estos). [jefe] es solo el MVP, el que el bot no ataca.
     */
    val mini: Boolean = false,
) {
    /**
     * De la clase «Boss» del juego (v1.248): el MVP y el mini jefe (en el motor del juego, `classe` «Boss» los 44 mini jefes y los 37 MVP,
     * todos inmunes a los estados). Cuenta para las cartas y el equipo contra jefes o normales, la Tempestad de Nieve (no se congela) y
     * Esconjurar (no lo mata de un golpe). Antes solo el MVP: contra los mini jefes de la Guarida contaban las cartas contra normales.
     */
    val claseBoss: Boolean get() = jefe || mini

    /** El monstruo en algunos mapas: el Laboratorio 2 tiene la mitad de HP y corta el daño, la Mosca Caçadora esquiva menos en la prisión… */
    data class Variante(val hp: Int, val corte: Double, val factorEsquiva: Double)

    /** Su botín: el del Codex del servidor si llegó ([DropsDelServidor]); si no, el de la wiki. Con [factorBotin] si no es 1 (la Guarida). */
    val drops: List<Pair<Int, Int>> get() = DropsDelServidor.de(id, dropsWiki).let { l ->
        if (factorBotin == 1.0) l else l.map { (item, ch) -> item to (if (ch > 1) max(1, Math.round(ch * factorBotin).toInt()) else ch) }
    }

    /** Su HIT: nivel + DEX (motor del juego). */
    val hit: Int get() = nivel + dex

    /** Su FLEE: (nivel + AGI) × [factorEsquiva], sin decimales (motor del juego). */
    val flee: Int get() = Math.floor((nivel + agi) * Math.round(factorEsquiva * 100) / 100.0).toInt()

    /** Los ya armados por mapa (no son parte del monstruo: no cuentan en su igualdad). */
    private val enMapas: java.util.concurrent.ConcurrentHashMap<String, MonstruoInfo> by lazy { java.util.concurrent.ConcurrentHashMap() }

    /** Este monstruo tal como está en [mapa] (con o sin canal, con o sin «.gat»); él mismo si ahí no cambia o sin mapa. */
    fun en(mapa: String?): MonstruoInfo {
        if (variantes.isEmpty() || mapa.isNullOrBlank()) return this
        val base = mapa.substringBefore('@').removeSuffix(".gat")
        val v = variantes[base] ?: return this
        return enMapas.getOrPut(base) { copy(hp = max(1, v.hp), corte = v.corte, factorEsquiva = v.factorEsquiva, variantes = emptyMap()) }
    }

    companion object {
        /** El tope de la espera de un monstruo en el motor del juego (ms). */
        private const val ESPERA_MIN_MS = 100
        private const val ESPERA_MAX_MS = 8000

        /**
         * [motor]: su fila de `monstruosMotor` (animación, esquiva, corte y variantes; v1.217). Pega cada la mayor entre su espera (la de la
         * wiki) y su animación: la Dríade espera 950 y pega cada 2.520, el Acidus Dourado 168 y 1.008. Sin esa fila, como antes: la espera,
         * no menos de 300.
         */
        fun leer(id: Int, a: JSONArray, motor: JSONArray? = null): MonstruoInfo {
            val d = a.optJSONArray(24) ?: JSONArray()
            val espera = a.optInt(20, 1500)
            val intervalo = if (motor == null) max(300, espera) else max(espera.coerceIn(ESPERA_MIN_MS, ESPERA_MAX_MS), motor.optInt(0))
            fun parte(x: Double) = if (x.isNaN() || x <= 0) 1.0 else x
            val variantes = HashMap<String, Variante>()
            motor?.optJSONArray(3)?.let { vs ->
                for (i in 0 until vs.length()) {
                    val v = vs.optJSONArray(i) ?: continue
                    val mapas = v.optJSONArray(0) ?: continue
                    val x = Variante(v.optInt(1, a.optInt(3, 1)), parte(v.optDouble(2, 1.0)), parte(v.optDouble(3, 1.0)))
                    for (k in 0 until mapas.length()) variantes[mapas.getString(k)] = x
                }
            }
            return MonstruoInfo(
                id, a.optString(0), a.optString(1), a.optInt(2, 1), max(1, a.optInt(3, 1)), a.optInt(4), a.optInt(5),
                a.optInt(6), a.optInt(7), a.optInt(8, 1), a.optInt(9, 1), a.optInt(10, 1), a.optInt(11, 1), a.optInt(12, 1), a.optInt(13, 1),
                a.optInt(14), max(1, a.optInt(15, 1)), a.optInt(16, 1), a.optString(17), a.optInt(18), a.optInt(19), intervalo,
                a.optInt(21) == 1, a.optInt(22) == 1, a.optInt(23, 1) == 1,
                (0 until d.length()).mapNotNull { d.optJSONArray(it) }.map { it.getInt(0) to it.getInt(1) },
                factorEsquiva = parte(motor?.optDouble(1, 1.0) ?: 1.0), corte = parte(motor?.optDouble(2, 1.0) ?: 1.0), variantes = variantes,
                mini = a.optInt(25) == 1,
            )
        }
    }
}

/**
 * Tablas del servidor: elemento (ataque × defensa × nivel), tamaño por tipo de arma y las etapas de EXP ([etapas]: hasta qué nivel de
 * base y el % de EXP que da el juego; vacía = 100 % siempre).
 */
class TablasDeCombate(private val elem: List<List<List<Int>>>, private val tam: Map<String, List<Int>>, private val etapas: List<Pair<Int, Int>> = emptyList()) {
    fun elemento(ataque: Int, defensa: Int, nivel: Int): Int =
        elem.getOrNull((nivel - 1).coerceIn(0, max(0, elem.size - 1)))?.getOrNull(ataque)?.getOrNull(defensa) ?: 100

    fun tamano(arma: String, tamano: Int): Int = (tam[arma] ?: tam["Fist"])?.getOrNull(tamano) ?: 100

    /**
     * El % de toda la EXP que da el juego en [nivel] de base (v1.186; wiki «Os estágios de EXP», tabla `estagiosDeExp`): 300 % hasta
     * el 10, 100 % del 11 al 30, 80 % del 31 al 49 y 40 % del 50 al 99. La EXP del catálogo es «antes de bonos y penalidades» y el
     * cliente la multiplica por la penalidad de nivel y por esto; la app no lo contaba (un 2,5× de más desde el 50).
     */
    fun etapaExp(nivel: Int): Int = etapas.firstOrNull { nivel <= it.first }?.second ?: etapas.lastOrNull()?.second ?: 100

    companion object {
        val ELEMENTOS = listOf("Neutro", "Agua", "Tierra", "Fuego", "Viento", "Veneno", "Sagrado", "Sombra", "Fantasma", "No-muerto")
        val TAMANOS = listOf("Pequeño", "Mediano", "Grande")

        fun leer(o: JSONObject?): TablasDeCombate? {
            o ?: return null
            val e = o.optJSONArray("elem") ?: return null
            val elem = (0 until e.length()).map { n ->
                val t = e.getJSONArray(n)
                (0 until t.length()).map { a -> t.getJSONArray(a).let { f -> (0 until f.length()).map { f.getInt(it) } } }
            }
            val t = o.optJSONObject("tam")
            val tam = t?.keys()?.asSequence()?.associateWith { k -> t.getJSONArray(k).let { f -> (0 until f.length()).map { f.getInt(it) } } } ?: emptyMap()
            val st = o.optJSONArray("stages")
            val etapas = (0 until (st?.length() ?: 0)).mapNotNull { st!!.optJSONArray(it)?.let { f -> f.optInt(0) to f.optInt(1, 100) } }.sortedBy { it.first }
            return TablasDeCombate(elem, tam, etapas)
        }
    }
}

/**
 * Las reglas propias de RO Classic Idle, sacadas del motor de combate del juego (el de su calculadora oficial) y
 * comprobadas contra él: no son las del Ragnarok clásico y antes la app las ignoraba.
 */
object AjustesDelJuego {
    /**
     * El nombre de cada clase normalizado, una vez por nombre (v1.186): se pide en cada golpe (velocidad, golpe básico, crítico,
     * balance de cada habilidad) y antes armaba dos textos nuevos cada vez.
     */
    private val normalizadas = java.util.concurrent.ConcurrentHashMap<String, String>()
    private fun n(clase: String) = normalizadas.getOrPut(clase) { clase.replace("_", "").lowercase() }
    private val SIN_BONO = setOf("ninja", "soullinker")
    private val PATADA = setOf("taekwon", "stargladiator")

    /**
     * Milésimas que el juego le quita al retraso de cada golpe (la ventana de estado no lo muestra; motor del juego, `vy`): 10 % más
     * rápido para casi todos, 15 % para Taekwon y Gladiador Estelar y nada para Ninja y Espiritualista. v1.217: el contenido 271 no
     * tiene ningún otro bono por clase (la wiki del 28-nov decía Templario y Paladín 40 %, Monje 35 %…, el motor nunca lo aplicó y la
     * wiki de ahora ya no lo dice; el mismo juego mostraba al Cruzado 65 un golpe cada 852 ms y la app le contaba 568). El Pistolero
     * lleva el 10 % como todos.
     */
    fun bonoVelocidad(clase: String): Int = n(clase).let { if (it in PATADA) 150 else if (it in SIN_BONO) 0 else 100 }

    /*
     * El golpe básico no lleva ajuste por clase (v1.217). La v1.186 le ponía el de la wiki del 28-nov (Sacerdote ×10, Templario ×3,3,
     * Monje ×1,95, Asesino ×2,05…, y Noviço ×4,2 y Mercador ×6,3 «no começo», de la guía «Escolhendo sua classe» del 18-nov), pero el
     * motor del juego del contenido 271 tiene vacía su tabla de golpe básico por clase (`rn`, y las de vida, defensa y velocidad por
     * clase) y su calculadora da el golpe sin nada de eso: un Templario 65 pega 176 a un Guerrero Orc y la app le contaba 587.
     */

    /**
     * El retraso mínimo de la ventana de estado: ASPD 190, el tope del clásico (como acepta la lectura del servidor y los
     * buffs). Las estimaciones usaban 200 (ASPD 180) y subestimaban a quien ataca muy rápido.
     */
    const val AMOTION_MINIMA_MS = 100

    /** El lanzamiento dura el 60 % del clásico (y menos para Sacerdote, Sumo Sacerdote y Sabio). */
    fun factorLanzamiento(clase: String): Double = 0.6 * when (n(clase)) { "priest" -> 0.7; "highpriest" -> 0.8; "sage" -> 0.9; else -> 1.0 }
    /**
     * Con esta DEX el lanzamiento es instantáneo: 150, como en el clásico (motor del juego `lS`; la guía «Conjuração e DEX»: «a barra
     * fica (150 menos a sua DEX) dividido por 150»). v1.217: era 130 y cada magia salía hasta un 15 % más rápida de lo que es.
     */
    const val DEX_SIN_LANZAMIENTO = 150.0
    /** La espera tras usar una habilidad (el Sabio espera un 10 % menos). */
    fun factorEspera(clase: String): Double = if (n(clase) == "sage") 0.9 else 1.0

    /**
     * Las esperas (en segundos) que el código del motor le cambia al personaje y que sus datos no traen (v1.331; `YL` y `HS` del motor de la
     * 1.2.5): Puñalada por la Espalda, 0,3 (los datos dicen 0,5); Secuencia Frenética, 0,3 (era 1); Arrojar Kunai y Huuma Shuriken, ninguna (eran 0,25 y 2).
     */
    private val ESPERA_DEL_MOTOR = mapOf(212 to 0.3, 515 to 0.3, 524 to 0.0, 525 to 0.0)
    /** Lo mismo, solo del Lord Caballero: Golpe Expansivo, 0,2 (era 0,3). */
    private val ESPERA_DEL_LORD = mapOf(GOLPE_EXPANSIVO to 0.2)
    /** El % del SP que gasta el Lord Caballero con Golpe Expansivo y Espiral Perforante (v1.331; `fc` del motor de la 1.2.5). */
    private val SP_DEL_LORD = mapOf(GOLPE_EXPANSIVO to 70, 397 to 70)
    private const val GOLPE_EXPANSIVO = 62

    /**
     * El % de daño que el juego le pone a la habilidad [id] para [clase]: el de los datos ([deLosDatos]), salvo el del Golpe Expansivo del
     * Lord Caballero (v1.390; nota 1.2.10: de 700 % a 805 % en el nivel 10). El motor publicado con ese parche es todavía el anterior y dice
     * 140; el juego usa 161 (la descripción de la habilidad: 225,4 % en el nivel 1). Con otro número en los datos, vale el de los datos.
     */
    fun balance(id: Int, clase: String, deLosDatos: Double): Double =
        if (id == GOLPE_EXPANSIVO && deLosDatos == 140.0 && n(clase) == "lordknight") 161.0 else deLosDatos

    /** La espera de la habilidad [id] para [clase]: la de los datos ([deLosDatos], en segundos) o la que le pone el motor. */
    fun espera(id: Int, clase: String, deLosDatos: Double): Double =
        (if (n(clase) == "lordknight") ESPERA_DEL_LORD[id] else null) ?: ESPERA_DEL_MOTOR[id] ?: deLosDatos

    /** El SP de la habilidad [id] para [clase], redondeado como el motor. */
    fun sp(id: Int, clase: String, deLosDatos: Int): Int =
        SP_DEL_LORD[id]?.takeIf { n(clase) == "lordknight" && deLosDatos > 0 }?.let { Math.round(deLosDatos * it / 100.0).toInt() } ?: deLosDatos

    /** La recarga propia de cada habilidad dura el 80 %. */
    const val FACTOR_RECARGA = 0.8
    /** Lo mínimo entre dos acciones además del retraso del golpe (ms). */
    const val ACCION_MINIMA_MS = 100
    /**
     * El crítico del golpe básico (no de las habilidades) del Algoz pega el 115 % (motor del juego, `percentualDoCriticoDoBasico`); las
     * demás clases, 100 %. v1.217: la rama del Ladrón ya no pega ×1,5 en el crítico (el motor del juego lo dejó en 1).
     */
    fun criticoBasicoMult(clase: String): Double = if (n(clase) == "assassincross") 1.15 else 1.0
    /** El Aprendiz pega el doble. */
    fun danoMult(clase: String): Double = if (n(clase) == "novice") 2.0 else 1.0
    /** Para buscar la clase en el balance de una habilidad. */
    fun clave(clase: String): String = n(clase)

    /** Las clases transcendidas y montadas que [SeguirBuild.CLASES] no trae (ids del juego). */
    private val OTRAS = mapOf(
        13 to "Knight", 21 to "Crusader", 4001 to "Novice_High", 4002 to "Swordman_High", 4003 to "Mage_High", 4004 to "Archer_High",
        4005 to "Acolyte_High", 4006 to "Merchant_High", 4007 to "Thief_High", 4008 to "Lord_Knight", 4009 to "High_Priest",
        4010 to "High_Wizard", 4011 to "Whitesmith", 4012 to "Sniper", 4013 to "Assassin_Cross", 4014 to "Lord_Knight", 4015 to "Paladin",
        4016 to "Champion", 4017 to "Professor", 4018 to "Stalker", 4019 to "Creator", 4020 to "Clown", 4021 to "Gypsy", 4022 to "Paladin",
    )
    /**
     * El nombre de la clase [id] como lo usa el juego en sus tablas ("" si no se sabe): las trascendidas con el suyo (Lord_Knight,
     * High_Priest…), que el balance distingue, aunque [SeguirBuild.CLASES] las nombre por su clase base desde la v1.185.
     */
    fun clase(id: Int?): String = id?.let { Trascendidas.CLASES[it] ?: SeguirBuild.CLASES[it] ?: OTRAS[it] } ?: ""
}

/** Tus números de combate. [fuente]: «servidor» si vienen del juego, «estimado» si se calcularon. */
data class Luchador(
    val nivel: Int,
    val atributos: Atributos,
    val hpMax: Int,
    val atkStatus: Int,
    val atkArma: Int,
    val atkRefino: Int,
    val armaTipo: String,
    val armaNivel: Int,
    val defEquipo: Int,
    val defVit: Int,
    val hit: Int,
    val flee: Int,
    val criticoPct: Double,
    val amotionMs: Int,
    val aDistancia: Boolean,
    val fuente: String,
    val matkMin: Int = 0,
    val matkMax: Int = 0,
    /** ATK de maestrías (Maestría en Espada, Pericia en Armamento…): se suma después de la DEF del monstruo. */
    val atkMaestria: Int = 0,
    /** Multiplicador de daño de buffs (Fuerza Violenta: +5 % por nivel). */
    val multDano: Double = 1.0,
    /** Manejo Perfecto: pega al 100 % a todos los tamaños. */
    val sinCastigoDeTamano: Boolean = false,
    /** Probabilidad de golpe doble (Ataque Doble con daga). */
    val dobleGolpe: Double = 0.0,
    /** HP por segundo extra (Recuperación de HP). */
    val curaExtraSeg: Double = 0.0,
    /** Qué habilidades se tuvieron en cuenta (para mostrarlo). */
    val notasHabilidades: List<String> = emptyList(),
    /** Recuperación de SP multiplicada (Magnificat: ×2). */
    val regenSpMult: Double = 1.0,
    /** Golpes que bloquea (Guardia automática con escudo). */
    val bloqueo: Double = 0.0,
    /** Tu clase (nombre del juego en inglés: Knight, Assassin_Cross…); vacío = sin dato. De ella salen los ajustes del juego. */
    val clase: String = "",
    /** ATK de la flecha o bala puesta (solo cuenta con arco y armas de fuego; el juego no la muestra en tu ATK). */
    val atkMunicion: Int = 0,
    /**
     * Elemento del golpe normal y de las habilidades «con el elemento del arma»: el de la flecha o bala puesta (0 = neutro). Antes
     * todo salía neutro: con el Proyectil de Plata (sagrado) contra la Pesadilla (fantasma 3) el cálculo daba casi 0 de daño y
     * decía que Rajada Certeira no ahorraba tiempo, aunque en el juego hacía 9 veces un disparo normal.
     */
    val elementoAtaque: Int = 0,
    /** La parte de [atkMaestria] que depende del tipo de arma (para probar otra arma sin arrastrarla). */
    val atkMaestriaArma: Int = 0,
    /** Niveles de las pasivas que dependen del arma (maestrías, Ataque Doble): para recalcularlas con otra arma. */
    val nivelesPasivos: Map<Int, Int> = emptyMap(),
    /**
     * Los tipos de arma con los que pega un 30 % más rápido por un buff que su bot usa (Rapidez a Dos Manos con espada de dos manos,
     * Adrenalina con hacha o maza): para probar otra arma con o sin ese buff.
     */
    val aceleraCon: Set<String> = emptySet(),
    /**
     * El % de velocidad de ataque que ya le dan otros del grupo de habilidades que no se suman (Adrenalina del grupo, Crepúsculo Sangrento,
     * los espíritus del Caballero y del Herrero: vale la mayor, como en el juego; [Actuaciones.acelerar]). v1.188.
     */
    val aceleraPct: Int = 0,
    /** Con katar, el golpe de la otra mano: 1 % + 2 % por nivel de Ataque Doble del daño de cada golpe básico (v1.186; wiki de la habilidad). */
    val katarExtra: Double = 0.0,
    /**
     * Golpe Trifecta Furiosa (MO_TRIPLEATTACK) a su nivel (v1.303): es pasiva, sale en lugar del golpe normal con [probTriple] y no da
     * crítico (motor del juego). Antes la medida la usaba como una habilidad que se lanza una y otra vez. Null = no la tiene.
     */
    val tripleAtaque: HabilidadOfensiva? = null,
    /** La probabilidad de [tripleAtaque] en cada golpe normal: 70 % el Monje, 80 % el Maestro y 30 % los demás (motor del juego, `qL`). */
    val probTriple: Double = 0.0,
    /** Nivel de Aumentar Recuperación de SP: +6 SP y +0,4 % del SP máximo por nivel cada 10 s quieto (v1.186). */
    val nivelRecuperarSp: Int = 0,
    /** Nivel de Drenaje de Almas (Gran Hechicero, v1.374): el SP que devuelve lo que mata con magia de un solo objetivo ([EstrategiaDeHabilidades.spDeDrenaje]). */
    val nivelDrenaje: Int = 0,
    /**
     * Lo que suman las piezas puestas y sus cartas según el motor del juego (v1.188): el % contra raza, tamaño, elemento y clase del
     * monstruo, el de la magia contra raza, el de cada habilidad, el daño crítico y a distancia, las reducciones y la EXP extra.
     */
    val efectos: Efectos = Efectos.NADA,
    /**
     * La parte de [efectos] que da el Álbum de Cartas de la cuenta (v1.190): no depende de lo puesto, así que se conserva al probar
     * otra pieza ([Proyeccion.conPieza]).
     */
    val album: Efectos = Efectos.NADA,
    /** El golpe básico y lo que te quitan los golpes de los monstruos, corregidos con lo que se ve en el juego (v1.193; [AjusteMedido]). */
    val basicoMedido: Double = 1.0,
    val recibidoMedido: Double = 1.0,
    /** % que cambia el tiempo de lanzamiento y la espera tras lanzar (Poema de Bragi; v1.188). Negativo = más rápido. */
    val lanzamientoPct: Int = 0,
    val esperaPct: Int = 0,
    /** % que cambia el SP que gastan sus habilidades (Dança Cigana) y su SP máximo (v1.188). */
    val spUsoPct: Int = 0,
    val spMaxPct: Int = 0,
    /** % de EXP de más de los monstruos que mata (Banquete de Njord; v1.188). */
    val expPct: Int = 0,
    /** Los monstruos sin la DEF que les da la VIT (Ritmo Caótico; v1.188). */
    val sinDefVitMonstruo: Boolean = false,
    /** Lo que cambian los espíritus del Espiritualista en una habilidad (por id): daño, SP, espera, y SP fijo (v1.188). */
    val habExtra: Map<Int, Double> = emptyMap(),
    val habSp: Map<Int, Double> = emptyMap(),
    val habEspera: Map<Int, Double> = emptyMap(),
    val habSpFijo: Map<Int, Int> = emptyMap(),
    /**
     * Niveles de Flagelo do Mal (contra no muertos y demonios) y de Ódio às Feras del Caçador (contra insectos y bestias): suman después de
     * la DEF del monstruo (v1.217; motor del juego). Antes no se contaban: el Sacerdote 60 contra un Zombi pegaba 60 menos por golpe.
     */
    val nivelFlagelo: Int = 0,
    val nivelOdioFeras: Int = 0,
    /**
     * Nivel de Investigación de Armamento (v1.313; motor del juego, `qt`): la probabilidad de acertar sale ×(1 + 2 % por nivel) antes del
     * tope. Sus +2 de HIT por nivel ya vienen en el HIT del servidor (`Pc`).
     */
    val nivelInvestigacion: Int = 0,
    /** El [hit] es el del servidor (v1.313): ya trae lo que suman las pasivas (la Investigación de Armamento), y no se suma otra vez. */
    val hitDelServidor: Boolean = false,
    /** % de más que curan sus pociones por habilidades: +10 por nivel de Aumentar Recuperação de HP, +5 por nivel de Aprender Poções (v1.217). */
    val curaPocionPct: Int = 0,
    /** % de más que dan sus pociones de SP por habilidades: +10 por nivel de Aumentar Recuperación de SP, +5 por nivel de Aprender Pociones (v1.380). */
    val spPocionPct: Int = 0,
    /**
     * El SP máximo que suma o quita la pieza que se prueba ponerse (v1.223; [Proyeccion.conPieza]): el SP del servidor ya trae lo puesto.
     * El % va en [spMaxPct]. Antes una pieza o una runa de SP no cambiaba nada en el cálculo.
     */
    val spMaxExtra: Int = 0,
    /**
     * Montado en el Peco Peco (v1.240; el ícono de estado 27 del juego, «Riding»): la Maestría en Lanza da 5 por nivel en vez de 4, con lanza
     * al mediano le pega como al grande ([medioComoGrande]) y Blandir Lanza solo sale así (motor del juego). null = no se sabe (un personaje
     * armado desde cero): sin esos bonos, y Blandir Lanza cuenta como antes.
     */
    val montado: Boolean? = null,
    /**
     * Lo que la montura suma a la tasa del retraso de cada golpe, en milésimas (v1.243; motor del juego, `bc`): montado en el Peco Peco,
     * +500 − 100 por nivel de Maestría de Caballería (sin ella el golpe tarda un 50 % más; con el nivel 5, igual que a pie). Lo pone
     * [Maestrias.aplicar], que sabe los niveles. El retraso del servidor ya lo trae; sirve para sumar bien lo demás ([tasaDelRetraso]).
     */
    val tasaMontura: Int = 0,
    /**
     * El % que quita del retraso la poción de velocidad que lleva puesta (v1.341; [PocionesDeVelocidad]): se suma con el equipo y con la Rapidez
     * en [tasaDelRetraso]. El retraso del servidor ya lo trae.
     */
    val pocionVelocidadPct: Int = 0,
    /** Sus atributos sin lo del equipo ni los buffs y su nivel de clase (v1.354; [quien]). Null y 0: no se saben. */
    val atributosBase: Atributos? = null,
    val nivelClase: Int = 0,
    /** El arma de su mano izquierda (v1.385; solo el Asesino y el Asesino Cruzado): pega también en cada golpe normal. Null: no lleva. */
    val segundaArma: SegundaArma? = null,
    /**
     * Lo del Taekwon y del Maestro de Taekwon que sale solo (v1.388; [PatadasDeTaekwon]): las patadas de sus posturas, la Ira Estelar y Kihop. Null en las
     * demás clases.
     */
    val taekwon: PatadasDeTaekwon.Suyas? = null,
    /**
     * Lo que la Sombra Solar, Lunar y Estelar quita de la suma de las tasas de su retraso, en milésimas (v1.388): 30 por nivel, en el nivel de clase
     * 50. El retraso del servidor ya lo trae, como con la montura ([tasaMontura]).
     */
    val tasaSombra: Int = 0,
) {
    /** Quién es, para los efectos que dependen de eso ([GuionDeEfectos]). */
    val quien: Quien get() = Quien(clase, nivel, nivelClase, atributosBase ?: atributos)

    /** Montado con lanza: al mediano le pega como al grande (v1.240; motor del juego, `medioComoGrande`, status.cpp:4238-4244). */
    val medioComoGrande: Boolean get() = montado == true && (armaTipo == "1hSpear" || armaTipo == "2hSpear")

    /**
     * El % del mayor de los buffs de velocidad que no se suman con un arma de [tipo] (v1.243): la Rapidez o la Adrenalina de su bot (30 %,
     * [aceleraCon]) o lo que le da el grupo ([aceleraPct]).
     */
    fun aceleracionCon(tipo: String): Int = if (tipo in aceleraCon) max(30, aceleraPct) else aceleraPct

    /**
     * La suma de las tasas de su retraso, en milésimas (v1.243; motor del juego, `e3`): 1000, más la montura ([tasaMontura]), menos la Sombra
     * del Maestro de Taekwon ([tasaSombra]) y 10
     * por cada % de velocidad del equipo, de la poción ([pocionVelocidadPct]) y del mayor de los buffs de velocidad ([aceleracionCon]). El
     * juego las suma y multiplica una sola vez: retraso = (la base de la clase con el arma − lo de AGI y DES) × esta suma / 1000.
     */
    val tasaDelRetraso: Int get() = (1000 + tasaMontura - tasaSombra - 10 * efectos.aspdPct - 10 * pocionVelocidadPct - 10 * aceleracionCon(armaTipo)).coerceAtLeast(1)

    /**
     * El retraso si la suma de las tasas cambia [delta] milésimas (−300: la Rapidez) y la base, [escala] veces (otra arma), como lo suma el
     * juego (v1.243). Antes se multiplicaba por 0,7: montado sin Maestría de Caballería la Rapidez acortaba el golpe un 30 % y en el juego
     * es un 20 % (1500 → 1200 milésimas).
     */
    fun retrasoConTasa(delta: Int, escala: Double = 1.0): Int {
        val d = tasaDelRetraso
        return max(AjustesDelJuego.AMOTION_MINIMA_MS, (amotionMs * escala * max(0, d + delta) / d).toInt())
    }

    /**
     * Cuánto se multiplica su recuperación natural de SP: Magnificat ([regenSpMult]) por la Recuperação de SP del equipo, sus cartas y sus
     * runas (v1.223; el motor del juego, `bSPrecovRate`). Antes la del equipo no contaba: una runa Lendária de +50 % no cambiaba nada.
     */
    val multRegenSp: Double get() = regenSpMult * (1 + efectos.regenSpPct / 100.0).coerceAtLeast(0.0)

    /** El SP máximo con lo que suma lo que se prueba ponerse ([spMaxExtra]); 0 (sin dato) se queda en 0. */
    fun spCon(spMax: Int): Int = if (spMax > 0) (spMax + spMaxExtra).coerceAtLeast(1) else spMax
    /**
     * Cuánto curan sus pociones de HP respecto de lo que dice cada una: 100 % + 2 % por punto de VIT + lo de sus habilidades
     * ([curaPocionPct]), como el motor del juego (v1.217; antes solo la VIT).
     */
    val multPocion: Double get() = Pociones.bono(atributos.vit, curaPocionPct)
    /** Lo mismo con sus pociones de SP (v1.380): 100 % + 2 % por punto de INT + lo de sus habilidades ([spPocionPct]). */
    val multPocionSp: Double get() = Pociones.bono(atributos.int, spPocionPct)

    /**
     * El retraso real de cada golpe: el de la ventana de estado ([amotionMs]) menos el bono del juego
     * ([AjustesDelJuego.bonoVelocidad]); nunca por debajo de ASPD 195. v1.243: el bono va en la misma suma que las demás tasas
     * ([tasaDelRetraso]; motor del juego, `iC`): con la Rapidez, 600 de 700 milésimas y no el 90 % de 700.
     */
    val amotionGolpeMs: Int get() = tasaDelRetraso.let { d ->
        max(50, (amotionMs.toLong() * max(0, d - AjustesDelJuego.bonoVelocidad(clase)) / d).toInt())
    }
    /** Segundos entre golpes: 2 × el retraso real del golpe. */
    val intervaloSeg: Double get() = 2.0 * amotionGolpeMs / 1000.0
    /** Segundos que tarda una acción (un golpe o una habilidad sin espera) antes de poder usar una habilidad. */
    val accionSeg: Double get() = (max(amotionGolpeMs, AjustesDelJuego.ACCION_MINIMA_MS) + AjustesDelJuego.ACCION_MINIMA_MS) / 1000.0
    val aspd: Int get() = (200 - amotionMs / 10).coerceIn(0, 199)

    /** El refino del arma (sale del ATK de refino: cada refino da 2, 3, 5 o 7 según el nivel del arma). */
    val refinoDelArma: Int get() = refinoArma(armaNivel).let { if (it <= 0) 0 else (atkRefino / it).coerceIn(0, 10) }

    /**
     * Lo que suma en promedio el sobre-refino a la base de cada golpe (v1.186; wiki: «Base do golpe … + um valor sorteado do
     * sobre-refino», tabla de refino `bonusAleatorio`): pasado el +7, +6, +5 o +4 (según el nivel del arma; ya no es el refino seguro, que
     * en este juego es +4 para todo), cada nivel sube el tope del sorteo 3, 5, 8 o 13 según
     * el nivel del arma (+7 en un arma de nivel 4: entre 1 y 39, unos 20 de ATK que la % de la habilidad también multiplica).
     */
    val sobreRefinoProm: Double get() = topeSobreRefino(armaNivel, refinoDelArma).let { if (it <= 0) 0.0 else (1 + it) / 2.0 }

    /**
     * Con el arma puesta de +[de] a +[a] (v1.337): su ATQ de refino y su MATQ ([matkDeRefino]), con el MATQ % de lo puesto por encima, como el
     * motor del juego.
     */
    fun conRefinoDelArma(de: Int, a: Int): Luchador {
        val (minAntes, maxAntes) = matkDeRefino(armaTipo, armaNivel, de)
        val (minAhora, maxAhora) = matkDeRefino(armaTipo, armaNivel, a)
        fun mas(v: Int, d: Int) = if (v <= 0) v else max(0, v + d * (100 + efectos.matkPct) / 100)
        return copy(atkRefino = max(0, atkRefino + (a - de) * refinoArma(armaNivel)),
            matkMin = mas(matkMin, minAhora - minAntes), matkMax = mas(matkMax, maxAhora - maxAntes))
    }

    companion object {
        val DISTANCIA = setOf("Bow", "Revolver", "Rifle", "Gatling", "Shotgun", "Grenade", "Musical", "Whip")
        /** Las que gastan munición en cada golpe normal (el instrumento y el látigo solo en sus habilidades). */
        val CON_MUNICION = setOf("Bow", "Revolver", "Rifle", "Gatling", "Shotgun", "Grenade")

        /** Retraso base aproximado por tipo de arma (para estimar ASPD cuando el servidor no lo dijo). */
        val AMOTION_BASE = mapOf(
            "Fist" to 500, "Dagger" to 650, "1hSword" to 700, "2hSword" to 750, "1hSpear" to 750, "2hSpear" to 800,
            "1hAxe" to 800, "2hAxe" to 850, "Mace" to 700, "2hMace" to 750, "Staff" to 650, "2hStaff" to 700, "Bow" to 700,
            "Knuckle" to 600, "Katar" to 650, "Book" to 650, "Musical" to 700, "Whip" to 700,
            "Revolver" to 700, "Rifle" to 750, "Gatling" to 700, "Shotgun" to 1500, "Grenade" to 1500, "Huuma" to 750,
        )

        // El retraso base de cada clase con cada tipo de arma, tal cual la tabla del juego (job_aspd del motor,
        // pre-renovación). Las clases con la misma tabla la comparten (el Paladín usa la del Caballero, etc.).
        private val NOVICIO = mapOf("1hAxe" to 800, "1hSword" to 700, "2hMace" to 700, "2hStaff" to 650, "Dagger" to 650, "Fist" to 500, "Mace" to 700, "Staff" to 650)
        private val ACOLITO = mapOf("2hMace" to 600, "2hStaff" to 600, "Fist" to 400, "Mace" to 600, "Staff" to 600)
        private val ARQUERO = mapOf("Bow" to 700, "Dagger" to 600, "Fist" to 400)
        private val PISTOLERO = mapOf("Fist" to 500, "Gatling" to 700, "Grenade" to 1500, "Revolver" to 700, "Rifle" to 750, "Shotgun" to 1500)
        private val MAGO = mapOf("2hStaff" to 700, "Dagger" to 600, "Fist" to 500, "Staff" to 700)
        private val MERCADER = mapOf("1hAxe" to 700, "1hSword" to 700, "2hAxe" to 750, "2hMace" to 700, "Dagger" to 600, "Fist" to 400, "Mace" to 700)
        private val NINJA = mapOf("Dagger" to 500, "Fist" to 400, "Huuma" to 750)
        private val ESPADACHIN = mapOf("1hAxe" to 700, "1hSpear" to 650, "1hSword" to 550, "2hAxe" to 750, "2hMace" to 700, "2hSpear" to 700, "2hSword" to 600, "Dagger" to 500, "Fist" to 400, "Mace" to 650)
        private val TAEKWON = mapOf("Fist" to 400)
        private val LADRON = mapOf("1hAxe" to 800, "1hSword" to 650, "Bow" to 800, "Dagger" to 500, "Fist" to 400)
        private val ALQUIMISTA = mapOf("1hAxe" to 675, "1hSword" to 575, "2hAxe" to 700, "2hMace" to 650, "Dagger" to 550, "Fist" to 400, "Mace" to 650)
        private val ASESINO = mapOf("1hAxe" to 800, "1hSword" to 650, "Dagger" to 500, "Fist" to 400, "Katar" to 500)
        private val BARDO = mapOf("Bow" to 650, "Dagger" to 550, "Fist" to 400, "Musical" to 575)
        private val HERRERO = mapOf("1hAxe" to 650, "1hSword" to 650, "2hAxe" to 650, "2hMace" to 675, "Dagger" to 600, "Fist" to 400, "Mace" to 675)
        private val CABALLERO = mapOf("1hAxe" to 700, "1hSpear" to 600, "1hSword" to 500, "2hAxe" to 700, "2hMace" to 700, "2hSpear" to 600, "2hSword" to 550, "Dagger" to 500, "Fist" to 400, "Mace" to 650)
        private val ODALISCA = mapOf("Bow" to 650, "Dagger" to 550, "Fist" to 400, "Whip" to 575)
        private val CAZADOR = mapOf("Bow" to 600, "Dagger" to 600, "Fist" to 400)
        private val MONJE = mapOf("2hMace" to 575, "2hStaff" to 575, "Fist" to 400, "Knuckle" to 475, "Mace" to 575, "Staff" to 575)
        private val SACERDOTE = mapOf("2hMace" to 600, "2hStaff" to 600, "Book" to 600, "Fist" to 400, "Mace" to 600, "Staff" to 600)
        private val PICARO = mapOf("1hSword" to 550, "Bow" to 650, "Dagger" to 500, "Fist" to 400)
        private val SABIO = mapOf("2hStaff" to 625, "Book" to 550, "Dagger" to 525, "Fist" to 450, "Staff" to 625)
        private val HECHICERO = mapOf("2hStaff" to 625, "Dagger" to 575, "Fist" to 500, "Staff" to 625)
        private val GLADIADOR = mapOf("Book" to 500, "Fist" to 400)
        private val AMOTION_POR_CLASE: Map<String, Map<String, Int>> = mapOf(
            "novice" to NOVICIO, "supernovice" to NOVICIO, "novicehigh" to NOVICIO,
            "acolyte" to ACOLITO, "acolytehigh" to ACOLITO, "archer" to ARQUERO, "archerhigh" to ARQUERO,
            "gunslinger" to PISTOLERO, "mage" to MAGO, "magehigh" to MAGO, "merchant" to MERCADER, "merchanthigh" to MERCADER,
            "ninja" to NINJA, "swordman" to ESPADACHIN, "swordmanhigh" to ESPADACHIN, "taekwon" to TAEKWON,
            "thief" to LADRON, "thiefhigh" to LADRON, "alchemist" to ALQUIMISTA, "creator" to ALQUIMISTA,
            "assassin" to ASESINO, "assassincross" to ASESINO, "bard" to BARDO, "clown" to BARDO,
            "blacksmith" to HERRERO, "whitesmith" to HERRERO,
            "knight" to CABALLERO, "lordknight" to CABALLERO, "crusader" to CABALLERO, "paladin" to CABALLERO,
            "dancer" to ODALISCA, "gypsy" to ODALISCA, "hunter" to CAZADOR, "sniper" to CAZADOR,
            "monk" to MONJE, "champion" to MONJE, "priest" to SACERDOTE, "highpriest" to SACERDOTE,
            "rogue" to PICARO, "stalker" to PICARO, "sage" to SABIO, "professor" to SABIO,
            "wizard" to HECHICERO, "highwizard" to HECHICERO, "soullinker" to HECHICERO, "stargladiator" to GLADIADOR,
        )

        /**
         * El retraso base con que el juego arranca la cuenta de tu velocidad: depende de tu clase y del tipo de arma
         * (un Cruzado con espada de una mano parte de 500; la tabla genérica decía 700). Sin clase conocida, la genérica.
         */
        fun amotionBase(clase: String, tipo: String): Int =
            AMOTION_POR_CLASE[AjustesDelJuego.clave(clase).removePrefix("baby")]?.get(tipo) ?: AMOTION_BASE[tipo] ?: 700

        /**
         * El retraso base con el arma de [tipo] y otra en la mano izquierda ([otra]; v1.385): la suma de las dos al 52 % con dos dagas, al 60 % con las
         * demás (motor del juego, `p1`). Sin otra, [amotionBase].
         */
        fun amotionBase(clase: String, tipo: String, otra: SegundaArma?): Int = if (otra == null) amotionBase(clase, tipo)
            else (amotionBase(clase, tipo) + amotionBase(clase, otra.tipo)) * (if (tipo == "Dagger" && otra.tipo == "Dagger") 52 else 60) / 100

        /** Lo que suma el nivel de base al HIT y a la esquiva: nivel × 1,35 sin decimales (motor del juego). */
        fun nivelPorEsquiva(nivel: Int): Int = nivel * 135 / 100

        /** El % de crítico por la LUK (y [equipo], en %): (10 + LUK × 10 / 3 sin decimales) / 10, como el motor del juego. */
        fun criticoEstimado(luk: Int, equipo: Double = 0.0): Double = (10 + luk * 10 / 3) / 10.0 + equipo

        /** ATK que da cada refino del arma (pre-renovación, por nivel de arma). */
        fun refinoArma(nivel: Int): Int = when (nivel) { 1 -> 2; 2 -> 3; 3 -> 5; 4 -> 7; else -> 0 }

        /** El tope del sorteo del sobre-refino de un arma de [nivel] a +[refino] ([sobreRefinoProm]); 0 si todavía no tiene. */
        fun topeSobreRefino(nivel: Int, refino: Int): Int {
            val (seguro, porNivel) = when (nivel) { 1 -> 7 to 3; 2 -> 6 to 5; 3 -> 5 to 8; 4 -> 4 to 13; else -> return 0 }
            return (refino - seguro).coerceAtLeast(0) * porNivel
        }

        /** El MATQ fijo que da cada refino de un arma de [tipo] (v1.337): lo mismo que de ATQ; el arco, nada (motor del juego, `matkDoRefino`). */
        fun matkPorRefino(tipo: String, nivel: Int): Int = if (tipo == "Bow") 0 else refinoArma(nivel)

        /**
         * El MATQ mínimo y máximo que suma el refino del arma (v1.337; motor del juego): el fijo de cada nivel ([matkPorRefino]) y, con
         * sobre-refino, 1 al mínimo y su tope menos 1 al máximo. Va antes del MATQ %. Un bastón de nivel 3 a +10: entre 51 y 89.
         */
        fun matkDeRefino(tipo: String, nivel: Int, refino: Int): Pair<Int, Int> {
            val fijo = refino.coerceAtLeast(0) * matkPorRefino(tipo, nivel)
            val sobre = topeSobreRefino(nivel, refino)
            return if (sobre <= 0) fijo to fijo else fijo + 1 to fijo + sobre - 1
        }

        /** [matkDeRefino], el promedio. */
        fun matkDeRefinoProm(e: DatosDelJuego.Equipo?, refino: Int): Double =
            if (e == null || e.grupo != "Weapon") 0.0 else matkDeRefino(e.armaTipo, e.nivel, refino).let { (it.first + it.second) / 2.0 }

        /**
         * Arma los números: usa lo que mandó el servidor ([servidor]: ATK, ATK refino, DEF, DEF VIT,
         * HIT, FLEE, Crítico, ASPD — nombres de [Textos.parametro]) y estima lo que falte con tus
         * atributos, nivel y el equipo puesto.
         */
        /**
         * [sumarEquipo] (v1.188): para un personaje proyectado (la ruta, el análisis de builds), suma también lo fijo del equipo y sus
         * cartas (atributos, ATK, MATK, HIT, FLEE, crítico, velocidad, DEF y HP); el de un personaje conectado ya viene en los números
         * del servidor. Lo que el juego aplica al pegar (el % contra raza, tamaño, elemento…) va siempre.
         */
        /** El MATK con lo del equipo (proyectado): el fijo, el del refino del arma (v1.337) y luego el %. */
        private fun matkConEquipo(base: Int, ef: Efectos, refino: Int, sumar: Boolean): Int = if (!sumar) base else (base + ef.matk + refino) * (100 + ef.matkPct) / 100

        fun armar(nivel: Int, atr0: Atributos, hpMax0: Int, servidor: Map<String, Long>, equipo: List<EnMochila>, datos: DatosDelJuego, clase: String = "",
                  sumarEquipo: Boolean = false, base: Atributos? = null, nivelClase: Int = 0): Luchador {
            // [base]: sus atributos sin lo del equipo, si [atr0] ya lo trae (los del servidor).
            val ef = Efectos.de(equipo, datos, clase, Quien(clase, nivel, nivelClase, base ?: atr0))
            val atr = if (sumarEquipo) ef.atributos.let { b -> Atributos(atr0.str + b.str, atr0.agi + b.agi, atr0.vit + b.vit, atr0.int + b.int, atr0.dex + b.dex, atr0.luk + b.luk) } else atr0
            val hpMax = if (sumarEquipo) (hpMax0 + ef.hp) * (100 + ef.hpPct) / 100 else hpMax0
            val arma = equipo.firstOrNull { it.equipado && it.puesto and 0x02L != 0L }
            val infoArma = arma?.let { datos.objeto(it.itemId)?.equipo }
            val tipo = infoArma?.armaTipo?.ifBlank { null } ?: if (arma != null) "Unknown" else "Fist"
            val wlv = infoArma?.nivel ?: 0
            val distancia = tipo in DISTANCIA
            val s = atr
            val atkStatusEst = (if (distancia) s.dex + (s.dex / 10) * (s.dex / 10) + s.str / 5 + s.luk / 5
                else s.str + (s.str / 10) * (s.str / 10) + s.dex / 5 + s.luk / 5) + if (sumarEquipo) ef.atk else 0
            val refinoEst = (arma?.refino ?: 0) * refinoArma(wlv)
            val (matkRefMin, matkRefMax) = matkDeRefino(tipo, wlv, arma?.refino ?: 0)
            val armaEst = infoArma?.atk ?: 0
            // DEF del equipo: cada pieza puesta (que no sea arma) más ~0,7 por refino de armadura.
            var defEst = 0.0
            equipo.filter { it.equipado && it.puesto and 0x02L == 0L }.forEach { o ->
                val e = datos.objeto(o.itemId)?.equipo ?: return@forEach
                defEst += e.def + if (e.grupo == "Armor") o.refino * 0.7 else 0.0
            }
            // El arma de la mano izquierda (v1.385; [SegundaArma]): el servidor la cuenta en los dos números de su ATQ (motor del juego, `oT`), y no es de
            // la derecha.
            val otra = SegundaArma.de(equipo, datos, clase)
            val amotionSinEquipo = amotionBase(clase, tipo, otra).let { b -> max(AjustesDelJuego.AMOTION_MINIMA_MS, b - b * (4 * s.agi + s.dex) / 1000) }
            // La velocidad del equipo (proyectado): el % acorta el golpe y cada punto fijo de ASPD son 10 ms menos (pre-renovación).
            val amotionEst = if (sumarEquipo && (ef.aspdPct != 0 || ef.aspd != 0))
                max(AjustesDelJuego.AMOTION_MINIMA_MS, amotionSinEquipo * (100 - ef.aspdPct) / 100 - 10 * ef.aspd) else amotionSinEquipo
            if (sumarEquipo) defEst += ef.def

            fun sv(n: String) = servidor[n]?.toInt()
            val atk2 = sv("ATK arma")?.let { max(0, it - (otra?.atkRefino ?: 0)) }
            val delServidor = sv("ATK") != null && sv("HIT") != null && sv("ASPD") != null
            // El servidor manda a la izquierda el ATK de tus atributos MÁS el del arma, y a la derecha solo el refino, igual
            // que la calculadora del juego. Visto en vivo: el Cruzado 65 llega con 276 a la izquierda, que son 116 de
            // atributos + 160 de su espada. (La v131 lo dio vuelta por leer mal el diagnóstico, que ya mostraba la suma
            // separada: dejaba 276 como ATK fijo y el arma en 0, y el golpe salía un 20 % de más.) Hay que separar el arma
            // porque solo ella varía de golpe a golpe y sufre el castigo de tamaño.
            // Por si acaso llegara al revés (izquierda sin arma), se comprueba: quitada el arma tiene que quedar algo
            // parecido al ATK que dan tus atributos.
            val izquierda = sv("ATK")?.let { max(0, it - (otra?.atk ?: 0)) }
            val conArma = izquierda != null && izquierda - armaEst >= atkStatusEst * 0.6
            return Luchador(
                nivel = nivel, atributos = atr, hpMax = max(1, hpMax),
                atkStatus = when { izquierda == null -> atkStatusEst; conArma -> izquierda - armaEst; else -> izquierda },
                atkArma = when { izquierda == null || conArma -> armaEst; else -> atk2?.let { max(0, it - refinoEst) } ?: armaEst },
                atkRefino = if (conArma) atk2 ?: refinoEst else refinoEst,
                armaTipo = tipo, armaNivel = wlv,
                defEquipo = sv("DEF") ?: Math.round(defEst).toInt(),
                defVit = sv("DEF VIT") ?: s.vit,
                // Sin lo del servidor, como el motor del juego (v1.217): el nivel cuenta ×1,35 en el HIT y en la esquiva (la guía «Como
                // funciona o dano»: «nível de base × 1,35, sem a parte quebrada»); antes la app sumaba el nivel tal cual (20 a 30 de menos
                // a partir del 60) y la ruta veía fallar golpes que entran. El crítico, 1 % + 1 % cada 3 de LUK sin decimales, el doble
                // con katar.
                hit = sv("HIT") ?: (nivelPorEsquiva(nivel) + s.dex + if (sumarEquipo) ef.hit else 0),
                hitDelServidor = sv("HIT") != null,
                flee = sv("FLEE") ?: (nivelPorEsquiva(nivel) + s.agi + if (sumarEquipo) ef.flee else 0),
                criticoPct = sv("Crítico")?.toDouble() ?: (criticoEstimado(s.luk, if (sumarEquipo) ef.crit else 0.0) * if (tipo == "Katar") 2 else 1),
                amotionMs = sv("ASPD")?.takeIf { it in 100..2000 } ?: amotionEst,
                aDistancia = distancia,
                fuente = (if (delServidor) "servidor" else "estimado") + if (arma != null && datos.armaEsReferencia(arma.itemId)) " · arma de referencia" else "",
                matkMin = sv("MATK mín") ?: matkConEquipo(s.int + (s.int / 7) * (s.int / 7), ef, matkRefMin, sumarEquipo),
                matkMax = sv("MATK máx") ?: matkConEquipo(s.int + (s.int / 5) * (s.int / 5), ef, matkRefMax, sumarEquipo),
                clase = clase,
                atkMunicion = if (tipo in CON_MUNICION) Municion.familia(tipo)?.let { f -> Municion.puesta(equipo, f.keys)?.let { f[it.itemId]?.atk } } ?: 0 else 0,
                // El de la flecha o bala; si no, el que da el arma (v1.188: Cruz Divina, sagrada; antes todo arma salía neutra).
                elementoAtaque = (if (tipo in CON_MUNICION) Municion.familia(tipo)?.let { f -> Municion.puesta(equipo, f.keys)?.let { f[it.itemId]?.elemento } } else null)
                    ?.takeIf { it != 0 } ?: SegundaArma.elementoDeLaDerecha(otra, equipo, datos, ef) ?: 0,
                sinCastigoDeTamano = ef.sinTam,
                efectos = ef,
                atributosBase = base ?: atr0, nivelClase = nivelClase, segundaArma = otra,
            )
        }
    }
}

/** Una poción para el cálculo: cuánto cura en promedio y cuánto cuesta comprarla. */
data class Pocion(val id: Int, val nombre: String, val curaProm: Int, val precio: Int)

object Pociones {
    /**
     * HP promedio que cura cada poción (pre-renovación), antes del bono de VIT: el medio entre lo mínimo y lo máximo del motor del juego
     * (`consumiveis`). Las condensadas curan igual y pesan menos. v1.313: la Hierba Blanca cura 75 a 115 (95; la app decía 145), la
     * Amarilla 38 a 58 (48; decía 45) y la Manzana, la Banana, la Zanahoria y la Papa, 19 (decía 21).
     */
    val CURA = mapOf(501 to 55, 502 to 125, 503 to 205, 504 to 365, 545 to 55, 546 to 205, 547 to 365, 507 to 23, 508 to 48, 509 to 95,
        512 to 19, 513 to 19, 515 to 19, 516 to 19, 9000120 to 55, 9000112 to 365)
    /**
     * La Compacta de cada poción de HP (v1.220; guía «Poções» del 2-dic): cura lo mismo y pesa mucho menos (Roja 1 en vez de 5,
     * Amarilla 2 en vez de 8, Blanca 2 en vez de 10), y cuesta más (150, 600 y 1.650 z en la plaza de Prontera). La Naranja no tiene.
     */
    val COMPACTA = mapOf(501 to 545, 503 to 546, 504 to 547)

    /**
     * Lo que multiplica la cura de una poción de HP: (100 + 2 × VIT + [extraPct]) % (el bono de poción del motor del juego). Con la VIT
     * negativa (por equipo o carta) la poción solo pierde el bono del atributo (1.1.17: antes el bot del juego se trababa).
     */
    fun bono(vit: Int, extraPct: Int = 0): Double = (100 + 2 * max(0, vit) + extraPct) / 100.0

    /** SP promedio que devuelve cada poción de SP, antes del bono de INT y de sus habilidades ([Luchador.multPocionSp]). */
    val SP = mapOf(505 to 50, 533 to 20, 9000111 to 50)

    /**
     * El SP que de verdad le da la poción [id] a [l] (v1.380; motor del juego): la Poción Azul, 50 de promedio, le da 85 a un Espadachín con 35 de
     * INT y 153 a un Mago con 53 y Aumentar Recuperación de SP al 10. La app contaba 50 para todos.
     */
    fun spQueDa(id: Int, l: Luchador): Int = ((SP[id] ?: 0) * l.multPocionSp + 1e-9).toInt()

    /** Lo que debe curar una poción para quien tiene [maximo] de HP (o SP): entre el 12 % y el 40 %, y al menos [minimoExtra]. */
    fun rango(maximo: Int, minimoExtra: Double = 0.0): ClosedFloatingPointRange<Double> {
        val min = maxOf(maximo * 0.12, minimoExtra)
        return min..maxOf(min, maximo * 0.40)
    }

    /**
     * Las pociones en el orden en que el bot debe tomarlas (toma la primera que tenga): primero las del tamaño justo para
     * su [maximo] (la más cercana a un cuarto), luego las más grandes (mejor que quedarse corto) y al final las chicas.
     * [cura]: cuánto cura cada una ya con su bono (VIT).
     */
    fun ordenar(ids: List<Int>, maximo: Int, cura: (Int) -> Double, minimoExtra: Double = 0.0, precio: (Int) -> Int? = { null }): List<Int> {
        if (maximo <= 0) return ids
        val r = rango(maximo, minimoExtra)
        val ideal = maxOf(maximo * 0.25, r.start)
        // Las del tamaño justo: la de más vida por zeny primero (igual que al comprar); sin precio, la más cercana a un cuarto.
        return ids.sortedWith(compareBy<Int>({ val c = cura(it); if (c in r) 0 else if (c > r.endInclusive) 1 else 2 },
            { val c = cura(it); if (c in r) (precio(it)?.let { p -> p / maxOf(1.0, c) } ?: (1e6 + kotlin.math.abs(c - ideal))) else if (c < r.start) -c else c }))
    }

    /** ¿Es muy chica para quien tiene [maximo] (cura menos de la mitad de lo mínimo)? */
    fun muyChica(curaConBono: Double, maximo: Int): Boolean = maximo > 0 && curaConBono < rango(maximo).start * 0.5

    /** La primera poción de HP de la config que se sepa cuánto cura; si ninguna, Poción Roja. */
    fun de(ids: List<Int>, datos: DatosDelJuego): Pocion {
        val id = ids.firstOrNull { it in CURA } ?: 501
        val o = datos.objeto(id)
        val precio = if (id >= 9_000_000) 0 else (o?.precioCompra?.takeIf { it > 0 } ?: 50)
        return Pocion(id, o?.nombre ?: "Poción Roja", CURA.getValue(id), precio)
    }
}

/** Cómo te va contra un monstruo. */
data class Pelea(
    val monstruo: MonstruoInfo,
    val aciertoPct: Double,
    val danoPorGolpe: Double,
    val golpes: Double,
    val segundos: Double,
    val danoRecibido: Double,
    val teAciertaPct: Double,
    val exp: Double,
    val expClase: Double,
    val zeny: Double,
    /**
     * Lo que en promedio te hacen además los agresivos que se suman a esta pelea (HP por pelea). [danoRecibido] es solo lo del
     * monstruo que matas; esto lo pone [MotorDeCaza.rendimiento] con la probabilidad de que se sume uno y, desde la v1.271, lo que te
     * quitan mientras tanto los agresivos ignorados que tienes encima ([Rendimiento.ignoradosEncima]).
     */
    val extraAgresivos: Double = 0.0,
    /**
     * Los golpes normales de cada pelea y los usos de la habilidad (v1.304), para contar la munición ([Municion.tirosHora]). Sin
     * habilidad, [golpes]. Con ella, [MotorDeCaza.rendimiento] pone lo que de verdad hace: el Cazador mata con 1 o 2 Disparos Dobles
     * lo que a golpe normal pedía 7, y la app contaba 7 flechas por monstruo (6.325 por hora contra unas 1.000).
     */
    val basicos: Double = golpes,
    val usos: Double = 0.0,
    /** El SP que gastan en esta pelea las patadas del Taekwon que salen solas (v1.388; [PatadasDeTaekwon]). */
    val spPatadas: Double = 0.0,
)

/**
 * Una lista que se arma la primera vez que se lee (las notas de [Rendimiento]: v1.186). Para quien la lee es una lista común (igual,
 * con su tamaño, sus elementos y su texto).
 */
class NotasPerezosas(armar: () -> List<String>) : AbstractList<String>() {
    private val lista: List<String> by lazy(LazyThreadSafetyMode.PUBLICATION, armar)
    override val size: Int get() = lista.size
    override fun get(index: Int): String = lista[index]
}

data class Rendimiento(
    val mapa: String,
    val abatesHora: Double,
    val segPorAbate: Double,
    val expHora: Double,
    val expClaseHora: Double,
    val zenyBrutoHora: Double,
    val pocionesHora: Double,
    val costoPocionesHora: Double,
    val objetoHora: Double,
    val riesgo: Riesgo,
    val peleas: List<Pelea>,
    val objetivos: Int,
    /** Lo que vale al NPC lo que cae y se guarda (no se vende): equipo, cartas, refino, valioso o raro. */
    val guardadoHora: Double = 0.0,
    val notas: List<String>,
    /** Básico o con habilidades, y por qué (null si no se sabían tus habilidades). */
    val estrategia: Estrategia? = null,
    /** Monstruos que caen por pelea: más de 1 con una habilidad de área (v1.188). */
    val abatesPorPelea: Double = 1.0,
    /** De [segPorAbate], lo que se espera a que vuelvan los monstruos (v1.238; la Guarida de los Jefes, [MotorDeCaza.conReaparicion]). */
    val segEspera: Double = 0.0,
    /**
     * Para medir el reparto de la Guarida (v1.243; [MemoriaDeMapas.medirReparto]): los abates por hora sin esperar a que vuelvan, los que
     * vuelven por hora si cazaras solo ([ofertaSolo]; 0 donde vuelven enseguida) y los jugadores más del canal con que se contó.
     */
    val abatesSinEspera: Double = 0.0,
    val ofertaSolo: Double = 0.0,
    val otrosEnElCanal: Int = 0,
    /**
     * Aguantas cada pelea (v1.248): según el cálculo ([Aguante.Nivel.AGUANTA] en todas, con las pociones del ayudante del juego) o porque
     * ya cazaste aquí [MemoriaDeMapas.HORAS_SIN_MORIR] o más sin morir (lo medido manda, v1.247). Si el riesgo es «arriesgado», es solo
     * por lo que gastas ([pocionesHora] de más de 400), no porque una pelea te pueda dejar sin vida.
     */
    val aguanta: Boolean = true,
    /**
     * Los agresivos que el bot ignora y se te juntan (v1.271, [Ignorados.pila]): te pegan todo el rato, en la pelea y entre una y otra.
     * Vacía si no ignoras a ninguno que te ataque.
     */
    val ignoradosEncima: Ignorados.Pila = Ignorados.Pila.VACIA,
    /** El SP que gastan aquí las patadas del Taekwon y qué parte de ellas paga (v1.388). Null: no le sale ninguna. */
    val patadas: PatadasDeTaekwon.Gasto? = null,
) {
    val zenyHora: Double get() = zenyBrutoHora - costoPocionesHora

    /** «Arriesgado» solo por las pociones (v1.248): aguantas cada pelea, pero gastas más de 400 por hora. */
    val arriesgadoPorPociones: Boolean get() = riesgo == Riesgo.ARRIESGADO && aguanta
}

enum class Riesgo(val texto: String, val orden: Int) {
    SEGURO("seguro: te curas solo", 0),
    POCIONES("con pociones", 1),
    ARRIESGADO("arriesgado", 2),
    MORTAL("te puede matar", 3),
}

/**
 * Cuánto botín cabe antes de ir a vender (peso como lo cuenta el servidor, ×10) y cuánto tarda cada viaje. [pesoMax] (el mismo
 * ×10; 0 = no se sabe) sirve para el peso: con el 70 % o más no se regenera HP.
 */
data class Viajes(val pesoLibre: Double, val segundosPorViaje: Double = 150.0, val pesoMax: Double = 0.0) {
    /**
     * Parte del tiempo cazando en que se regenera HP: con menos del 70 % de peso (wiki: «a partir de 70% do peso o HP e o SP param de
     * recuperar sozinhos»). Como el bot vende al 70 %, es siempre, salvo que lo que no se vende ya llegue al 70 %. v1.186: antes la app
     * cortaba en el 50 % y contaba pociones de más.
     */
    val conRegen: Double get() {
        if (pesoMax <= 0) return 1.0
        // La app manda al menos 1 de espacio libre ([Registro.viajesDe]): 1 o menos es que lo que no vende ya llega al 70 %.
        if (pesoLibre <= 1.0) return 0.0
        val tope = pesoMax * 0.7
        val base = max(0.0, tope - pesoLibre)
        return if (base >= pesoMax * LIMITE_REGEN) 0.0 else 1.0
    }

    companion object {
        /** Con este peso (parte del máximo) o más el juego deja de regenerar HP y SP. */
        const val LIMITE_REGEN = 0.7
    }
}

/**
 * La gente con la que compites por los monstruos: la del canal al que entra la app, no la de todo el mapa, que es lo que da el
 * catálogo. Desde la v1.366 la app entra al canal con más gente de los que no están llenos ([Canales]: ahí el juego pone más
 * monstruos), salvo donde los monstruos tardan en volver (la Guarida de los Jefes), que sigue entrando al más vacío.
 */
object Competencia {
    /**
     * Parte de la gente del mapa que hay en el canal más vacío cuando aún no se ha visto ninguno: en los canales que el juego
     * mostró al viajar, 9 de 44, 6 de 47, 12 de 55, 5 de 15 y 2 de 5.
     */
    const val PARTE_INICIAL = 0.2
    /**
     * Parte de la gente del mapa que hay en el canal con más gente de los que no están llenos, cuando aún no se ha visto ninguno
     * (v1.366): en los canales que el juego mostró al viajar, 19 de 44, 10 de 15 y 3 de 5.
     */
    const val PARTE_CON_MAS_GENTE = 0.5
    /** Con cuántos jugadores un canal está lleno (wiki del juego, «Canais»: «Um canal com 30 jogadores está lotado»). */
    const val LLENO = 30

    /** Cuántos habrá en el canal más vacío de un mapa con [totalMapa] jugadores, con [parte] (la aprendida o la inicial). */
    fun enCanal(totalMapa: Int, parte: Double = PARTE_INICIAL): Int {
        if (totalMapa <= 0) return 0
        val estimado = Math.round(totalMapa * parte.coerceIn(0.01, 1.0)).toInt()
        // Con muy poca gente casi siempre hay un solo canal o uno con casi todos: no menos de 2 (ni más que el mapa).
        return max(min(totalMapa, 2), estimado).coerceAtMost(totalMapa)
    }

    /**
     * Cuántos habrá en el canal con más gente que no esté lleno de un mapa con [totalMapa] jugadores (v1.366), con [parte] (la
     * aprendida o la inicial): no más que el mapa ni que un canal que aún no se llenó ([LLENO] − 1).
     */
    fun conMasGente(totalMapa: Int, parte: Double = PARTE_CON_MAS_GENTE): Int {
        if (totalMapa <= 0) return 0
        val estimado = Math.round(totalMapa * parte.coerceIn(0.01, 1.0)).toInt()
        return max(min(totalMapa, 2), estimado).coerceAtMost(min(totalMapa, LLENO - 1))
    }
}

object MotorDeCaza {
    /**
     * Lo aprendido cazando (la pone la app): corrige el ritmo de abates por mapa y la EXP, el botín y las
     * pociones con lo medido. Null = el cálculo puro.
     */
    @Volatile var correccion: MemoriaDeMapas? = null
    /**
     * Cuánta gente hay en el mapa según la app (el canal al que fue, o el catálogo): la misma cuenta con la que se guardan
     * las medidas en [correccion]. Si la medida y la consulta usaran cuentas distintas, el ajuste por jugador las torcía.
     */
    @Volatile var jugadoresDe: ((String) -> Int)? = null
    /**
     * Los viajes a vender: con esto, la EXP y el zeny por hora descuentan el tiempo de ir y volver, y la regeneración cuenta solo
     * el tiempo bajo el 70 % de peso.
     */
    @Volatile var viajes: Viajes? = null
    /**
     * ¿Se vende este objeto al NPC? (lo pone la app con tus reglas de venta: el equipo, las cartas, el refino, lo valioso
     * o raro se guardan). El zeny por hora cuenta solo lo que se vende; lo guardado va aparte. Null = todo se vende.
     */
    @Volatile var seVende: ((Int) -> Boolean)? = null
    /**
     * La versión de tus reglas de venta (la pone la app; sube cada vez que cambian tus reglas o lo que las mueve: la config, las
     * misiones, la clase, la build, el álbum). Va en lo guardado: [seVende] es siempre la misma función y sus respuestas cambian.
     */
    @Volatile var versionVenta: (() -> Int)? = null

    /** Segundos fijos entre abates: buscar al siguiente, caminar y recoger (antes de la calibración). */
    const val BUSQUEDA_BASE = 1.5

    /** Los Elite: 1 de cada 100 monstruos, con el triple de vida, de EXP y de botín (wiki «Monstro Elite»). */
    const val PROB_ELITE = 0.01
    const val VIDA_ELITE = 3.0
    /** Lo que suben en promedio la pelea, la EXP y el botín de cada abate por los Elite (1 % × 3 + 99 % × 1). */
    const val ELITE_PROMEDIO = 1 + PROB_ELITE * (VIDA_ELITE - 1)

    /**
     * Los abates por hora donde los monstruos tardan en volver (v1.238; la Guarida de los Jefes: «Eles voltam de 10 a 20 minutos depois de
     * caídos», texto del juego, y [DatosDelJuego.InfoMapa.reaparicionSeg]). Cada uno de los [monstruos] que se atacan cae como mucho una vez
     * cada [reaparicionSeg] más lo que tarda su abate, así que no pasan de monstruos × 3600 / (reaparición + segundos por abate): en la
     * Guarida I, con sus 28 y 15 min, unos 110 por hora aunque cada uno caiga en 10 s (antes la app contaba 360). Con [reaparicionSeg] 0 (el
     * respawn de siempre, de 40 a 60 s, que ya va en la búsqueda), [abatesHora] tal cual.
     *
     * v1.240: los que vuelven son para todos los que cazan en el canal. Con [otros] jugadores más (los del canal sin ti ni tu grupo:
     * [otrosEnElCanal]), a ti (o a tu grupo) te toca uno de cada 1 + [otros]: en la Guarida I con 3 más, unos 28 por hora en vez de 110.
     * Con todos esperando a que vuelvan, cada uno se lleva más o menos lo mismo aunque mate más lento (está esperando, no peleando).
     */
    fun conReaparicion(abatesHora: Double, reaparicionSeg: Int, monstruos: Double, otros: Int = 0): Double =
        conReaparicion(abatesHora, reaparicionSeg, monstruos, otros.toDouble())

    /**
     * Como el de arriba con [otros] contados por lo que se lleva cada uno (v1.243): 3 jugadores que se llevan la mitad que tú cuentan
     * como 1,5 ([MemoriaDeMapas.reparto]).
     */
    fun conReaparicion(abatesHora: Double, reaparicionSeg: Int, monstruos: Double, otros: Double): Double =
        if (reaparicionSeg <= 0 || monstruos <= 0 || abatesHora <= 0 || !abatesHora.isFinite()) abatesHora
        else min(abatesHora, monstruos * 3600.0 / (reaparicionSeg + 3600.0 / abatesHora) / (1 + otros.coerceAtLeast(0.0)))

    /**
     * Con cuántos compites en [mapa]: los del canal según la app ([jugadoresDe]: el canal al que fue, sin ti ni tu grupo; lo que la app
     * pone siempre) o, sin ella (pruebas y herramientas), la parte del total del mapa que suele tener el canal más vacío
     * ([Competencia.enCanal]). Alarga la búsqueda y, donde los monstruos tardan en volver, reparte los que vuelven ([conReaparicion]).
     */
    fun otrosEnElCanal(mapa: String, catalogo: Catalogo?): Int =
        jugadoresDe?.invoke(mapa) ?: Competencia.enCanal(catalogo?.jugadores?.get(mapa) ?: 0)

    private fun clamp(v: Double, a: Double, b: Double) = min(b, max(a, v))

    /**
     * Defensa por VIT promedio de un jugador cuando le pegan (motor del juego, `hf`): 3 × VIT / 10 + VIT / 2 (sin decimales) más un azar
     * entre 0 y VIT² / 150 − 3 × VIT / 10 − 1. v1.217: la app usaba otra cuenta y con VIT 49 te quitaba 30 en vez de 38,5.
     */
    fun defensaVit(vit: Int): Double = defensaVitPartes(vit).let { (fijo, azar) -> fijo + azar / 2.0 }

    /** La defensa por VIT de un jugador en dos partes: lo fijo (3 × VIT / 10 + VIT / 2) y el tope de lo que se suma al azar (desde 0). */
    fun defensaVitPartes(vit: Int): Pair<Int, Int> {
        val a = max(0, vit)
        val fijo = 3 * a / 10
        return (fijo + a / 2) to max(0, a * a / 150 - fijo - 1)
    }

    /**
     * HP por segundo que recuperas cazando: lo natural solo el tiempo bajo el 70 % de peso ([Viajes.conRegen]; con más peso el juego no
     * regenera) y lo que te curan (sacerdote, recuperación), que no depende del peso. Lo natural, como el motor del juego (v1.217): VIT/5
     * + HPmáx/200 (al menos 1), sin decimales, cada 6 s; antes sumaba 1 de más y los decimales (entre un 5 y un 40 % de más).
     */
    fun regenSeg(yo: Luchador, v: Viajes? = viajes): Double = regenNatural(yo) * (v?.conRegen ?: 1.0) + yo.curaExtraSeg

    /** La regeneración natural de HP por segundo (sin peso ni curas). */
    fun regenNatural(yo: Luchador): Double = (max(0, yo.atributos.vit) / 5 + max(1, yo.hpMax / 200)) / 6.0

    /** Daño por segundo que te hace [m] mientras te ataca (con lo que te acierta, tu DEF y tu bloqueo). */
    fun dpsContra(yo: Luchador, m: MonstruoInfo): Double {
        if (!m.ataca) return 0.0
        return teAcierta(yo, m) * golpeSuyo(yo, m) / (max(100, m.intervaloMs) / 1000.0)
    }

    /**
     * La probabilidad de que [m] te acierte un golpe normal: 80 + su HIT − tu FLEE (entre 5 y 100 %), menos tu esquiva perfecta (1 + LUK/10 %:
     * el juego la mira antes; v1.217) y tu bloqueo.
     */
    fun teAcierta(yo: Luchador, m: MonstruoInfo): Double =
        clamp(80.0 + m.hit - yo.flee, 5.0, 100.0) / 100.0 * (1 - esquivaPerfecta(yo)) * (1 - yo.bloqueo)

    /** La esquiva perfecta de [yo] contra golpes normales: (LUK + 10) por mil (motor del juego). */
    fun esquivaPerfecta(yo: Luchador): Double = clamp((yo.atributos.luk + 10 + 10 * yo.efectos.fleeP) / 1000.0, 0.0, 1.0)

    /**
     * Lo que te quita un golpe normal de [m] que entra: su ATK (al azar entre el mínimo y el máximo − 1), menos tu DEF (en %, hasta 100) y tu
     * defensa por VIT, por lo que te reducen tus cartas y por su corte ([MonstruoInfo.corte]: los de la «escada alta» pegan el 15 % o menos;
     * v1.217), con lo medido en el juego ([Luchador.recibidoMedido], v1.193).
     */
    fun golpeSuyo(yo: Luchador, m: MonstruoInfo): Double {
        val atk = if (m.atkMax > m.atkMin) (m.atkMin + m.atkMax - 1) / 2.0 else m.atkMin.toDouble()
        val tras = max(1.0, (atk * (100 - yo.defEquipo.coerceIn(0, 100)) / 100.0 - defensaVit(yo.defVit)) * yo.efectos.reduccion(m))
        return max(1.0, tras * m.corte) * yo.recibidoMedido
    }

    /**
     * Los agresivos de un mapa (los que te atacan solos al pasar cerca, sin jefes) con cuántos hay de cada uno, y la probabilidad
     * de que uno se sume a una pelea: más probable con más agresivos entre todos y con el mapa más lleno (hasta 45 %).
     */
    data class Agresivos(val lista: List<Pair<MonstruoInfo, Int>>, val pSuma: Double) {
        val cuantos: Int get() = lista.sumOf { it.second }
    }

    fun agresivos(mapa: String, datos: DatosDelJuego): Agresivos {
        val info = datos.mapas[mapa] ?: return Agresivos(emptyList(), 0.0)
        val todos = info.spawn.mapNotNull { (id, n) -> datos.monstruo(id, mapa)?.let { it to n } }.filter { !it.first.jefe }
        val ag = todos.filter { it.first.agresivo && it.first.ataca }
        val nTotal = todos.sumOf { it.second }.coerceAtLeast(1)
        val p = min(0.45, ag.sumOf { it.second } / nTotal.toDouble() * min(1.0, nTotal / 60.0) * 0.5)
        return Agresivos(ag, p)
    }

    /**
     * Defensa por VIT promedio de un MONSTRUO: VIT + al azar entre 0 y (VIT/20)² − 1. No es la del jugador: antes la
     * app usaba aquella y el golpe salía de un 10 a un 35 % más alto que en el juego.
     */
    /**
     * Lo que pega tu arma contra el tamaño de [m] (1 = entero): la tabla del juego por tipo de arma, sin castigo con Manejo Perfecto o una
     * carta que lo quite. Montado en el Peco Peco con lanza, al mediano como al grande (v1.240; motor del juego, `medioComoGrande`): +33 %.
     */
    fun castigoDeTamano(yo: Luchador, m: MonstruoInfo, t: TablasDeCombate): Double =
        if (yo.sinCastigoDeTamano) 1.0 else t.tamano(yo.armaTipo, if (yo.medioComoGrande && m.tamano == 1) 2 else m.tamano) / 100.0

    fun defensaVitMonstruo(vit: Int): Double = vit + max(0, (vit / 20) * (vit / 20) - 1) / 2.0

    /**
     * El daño promedio de UN golpe tuyo que entra y no es crítico, con [razon] (1 = golpe normal; una habilidad, su %
     * por golpe) y [elemento] del ataque: la % va antes de la DEF; el refino y la maestría, después y sin multiplicar. [sinDefensa] (v1.385): una
     * habilidad a la que la DEF no le quita nada ([HabilidadOfensiva.sinDefensa]).
     */
    fun golpe(yo: Luchador, m: MonstruoInfo, t: TablasDeCombate, razon: Double = 1.0, elemento: Int = yo.elementoAtaque, sinDefensa: Boolean = false): Double {
        val tamano = castigoDeTamano(yo, m, t)
        var wMax = yo.atkArma.toDouble()
        var wMin = if (wMax <= 0) 0.0 else min(wMax, yo.atributos.dex * (80.0 + yo.armaNivel * 20) / 100.0)
        var municion = 0.0
        if (yo.armaTipo in Luchador.CON_MUNICION) {
            // Con arco y armas de fuego el mínimo del arma es mínimo × máximo / 100 (un arma floja varía mucho) y cada
            // golpe suma al azar entre 0 y el ATK de la munición − 1.
            wMin = wMin * wMax / 100.0
            if (wMin > wMax) wMax = wMin
            municion = max(0, yo.atkMunicion - 1) / 2.0
        }
        val base = yo.atkStatus + ((wMin + wMax) / 2 + municion) * tamano + yo.sobreRefinoProm
        val elem = t.elemento(elemento, m.elemento, m.elementoNivel) / 100.0
        // La Fuerza Violenta suma a la % de la habilidad (800 % + 25 % = 825 %), no la multiplica (v1.186; wiki, «% da skill»): en el
        // golpe normal da lo mismo, en una habilidad de 1.000 % antes contaba ×1,25 y en el juego es ×1,025.
        val razonTotal = razon + (yo.multDano - 1)
        // Lo que ignora de la DEF del monstruo (cartas y armas que ignoran la de una raza o clase; v1.188).
        val ignora = if (sinDefensa) 1.0 else yo.efectos.ignoraDef(m)
        val defPct = m.def.coerceIn(0, 99) * (1 - ignora)
        val defVit = if (yo.sinDefVitMonstruo) 0.0 else defensaVitMonstruo(m.vit) * (1 - ignora)
        // Las cartas y el equipo (v1.188): al final, multiplican todo, refino incluido. La Ira Estelar y Kihop (v1.388), antes de la DEF.
        return (max(1.0, base * razonTotal * PatadasDeTaekwon.fuerza(yo) * (100 - defPct) / 100.0 - defVit + yo.atkRefino) + yo.atkMaestria + contraRaza(yo, m)) *
            elem * AjustesDelJuego.danoMult(yo.clase) * yo.efectos.multFisico(m, yo.aDistancia)
    }

    /**
     * Un Terror Ácido con [razon] (su % por el nivel): (ATQ de los atributos + el del arma por el tamaño − la VIT del monstruo) × la %,
     * sin la DEF ni la defensa por VIT, sin refino ni maestrías, y no falla (v1.217; motor del juego y wiki de la habilidad: «a VIT do
     * alvo sai do ATQ antes da %», «O ATQ do refino e o das perícias de arma não somam»). Antes salía como un golpe normal con su %: el
     * Alquimista 60 de la prueba le sacaba 986 a un Guerrero Orc y el juego, 552.
     */
    /**
     * Un golpe de la Gran Cruz (Crux Magnum) con [razon] (su % por el nivel): (ATQ tras la DEF y la defensa por VIT + el refino + MATQ tras
     * la DEF mágica y la de INT y VIT) × la %, con la tabla de elementos dos veces; sin crítico, sin maestrías y sin cartas (v1.217; motor
     * del juego y su wiki: «a tabela de elementos multiplica duas vezes», «as perícias de arma não somam»).
     */
    fun granCruz(yo: Luchador, m: MonstruoInfo, t: TablasDeCombate, razon: Double, elemento: Int): Double {
        val tamano = castigoDeTamano(yo, m, t)
        val wMax = yo.atkArma.toDouble()
        val wMin = if (wMax <= 0) 0.0 else min(wMax, yo.atributos.dex * (80.0 + yo.armaNivel * 20) / 100.0)
        val atk = yo.atkStatus + (wMin + wMax) / 2 * tamano + yo.sobreRefinoProm
        val fisico = atk * (100 - m.def.coerceIn(0, 99)) / 100.0 - defensaVitMonstruo(m.vit) + yo.atkRefino
        val magico = (yo.matkMin + yo.matkMax) / 2.0 * (100 - yo.efectos.mdefDe(m)) / 100.0 - (m.int + m.vit / 2)
        val elem = t.elemento(elemento, m.elemento, m.elementoNivel) / 100.0
        // Cada vez que pasa por la tabla, sin bajar de 0 (v1.313; motor del juego, `vo`): el Sagrado contra un sagrado 2 a 4 (−25 % a
        // −100 %) da 0 la primera vez y la Gran Cruz no le hace nada. Antes los dos negativos se multiplicaban y salía daño positivo.
        val una = max(0.0, max(1.0, fisico + magico) * razon * elem)
        return max(0.0, una * elem)
    }

    fun terrorAcido(yo: Luchador, m: MonstruoInfo, t: TablasDeCombate, razon: Double, elemento: Int = yo.elementoAtaque): Double {
        val tamano = castigoDeTamano(yo, m, t)
        val wMax = yo.atkArma.toDouble()
        val wMin = if (wMax <= 0) 0.0 else min(wMax, yo.atributos.dex * (80.0 + yo.armaNivel * 20) / 100.0)
        // El sobre-refino va en la base, como en el golpe normal, y el % de las cartas y el equipo de quien ataca (contra raza, tamaño,
        // elemento…) no cuenta: la habilidad lo ignora (`IgnoreAtkCard`). v1.313, motor del juego (`Q1` y `lO`).
        val base = yo.atkStatus + (wMin + wMax) / 2 * tamano + yo.sobreRefinoProm - m.vit
        val elem = t.elemento(elemento, m.elemento, m.elementoNivel) / 100.0
        return max(1.0, base * (razon + (yo.multDano - 1))) * elem * AjustesDelJuego.danoMult(yo.clase)
    }

    /**
     * Lo que suman Flagelo do Mal y Ódio às Feras contra [m] (después de la DEF, como las maestrías; motor del juego, v1.217): el Flagelo
     * nivel × (nivel de base / 20 + 3) sin decimales contra no muertos (por elemento) y demonios; Ódio às Feras 4 por nivel contra insectos
     * y bestias.
     */
    fun contraRaza(yo: Luchador, m: MonstruoInfo): Int {
        val flagelo = if (yo.nivelFlagelo > 0 && (m.elemento == 9 || m.raza == "Demon")) (yo.nivelFlagelo * (yo.nivel / 20.0 + 3)).toInt() else 0
        val feras = if (yo.nivelOdioFeras > 0 && (m.raza == "Insect" || m.raza == "Brute")) 4 * yo.nivelOdioFeras else 0
        return flagelo + feras
    }

    /**
     * ¿Hiere [yo] a [m]? (v1.356) Con el golpe normal (el elemento de su arma o de la flecha puesta) o con alguna de [habilidades] que pueda usar. Al
     * que no hiere, el bot del juego no lo ataca («Este monstro é imune ao ataque que você tem agora. O Bot procura outro alvo»; con arco, «Nenhuma
     * flecha da mochila fere este monstro. O Bot procura outro alvo»): la Flecha sagrada contra uno Sagrado, la de fuego contra uno de Fuego.
     */
    fun hiere(yo: Luchador, m: MonstruoInfo, habilidades: List<HabilidadOfensiva>?, spMax: Int, t: TablasDeCombate): Boolean {
        if (t.elemento(yo.elementoAtaque, m.elemento, m.elementoNivel) > 0) return true
        if (habilidades.isNullOrEmpty()) return false
        val p = pelea(yo, m, t, 1.0, 100) { 0 }
        val sp = yo.spCon(spMax).let { if (yo.spMaxPct != 0) it * (100 + yo.spMaxPct) / 100 else it }
        return p.danoPorGolpe > 0 || habilidades.any { h -> EstrategiaDeHabilidades.utilizable(yo, h, sp) && EstrategiaDeHabilidades.pelea(yo, p, h, t).first.isFinite() }
    }

    /**
     * El golpe normal crítico de [yo] a [m], sin lo medido: pega con el arma al máximo y se salta la DEF; el del Asesino Cruzado, el 115 % (v1.217: la rama del
     * Ladrón ya no pega ×1,5 en el crítico, motor del juego).
     */
    private fun golpeCritico(yo: Luchador, m: MonstruoInfo, t: TablasDeCombate): Double {
        val tamano = castigoDeTamano(yo, m, t)
        val elem = t.elemento(yo.elementoAtaque, m.elemento, m.elementoNivel) / 100.0
        return (max(1.0, (yo.atkStatus + (yo.atkArma.toDouble() + yo.atkMunicion) * tamano + yo.sobreRefinoProm) * yo.multDano * PatadasDeTaekwon.fuerza(yo) + yo.atkRefino) + yo.atkMaestria + contraRaza(yo, m)) *
            elem * AjustesDelJuego.criticoBasicoMult(yo.clase) * AjustesDelJuego.danoMult(yo.clase) *
            yo.efectos.multFisico(m, yo.aDistancia) * (1 + yo.efectos.critDanoPct / 100.0)
    }

    fun pelea(yo: Luchador, m: MonstruoInfo, t: TablasDeCombate, expFactor: Double, expTasa: Int, venta: (Int) -> Int): Pelea {
        // Pre-renovación: los buffs multiplican el ATK; la DEF resta; refino y maestría se suman después.
        // Con katar, el golpe de la otra mano, y lo medido del golpe básico: van en el golpe normal y en el crítico, no en las
        // habilidades (v1.186).
        // Con dos armas (v1.385; [SegundaArma]), cada mano pega su parte con lo suyo.
        val zurda = yo.segundaArma?.enLaMano(yo)
        val basico = (1 + yo.katarExtra) * yo.basicoMedido * (yo.segundaArma?.parteDerecha(yo) ?: 1.0)
        val deLaZurda = if (zurda == null) 0.0 else yo.segundaArma!!.parteIzquierda(yo) * yo.basicoMedido
        val conLaZurda = if (zurda == null) 0.0 else golpe(zurda, m, t) * deLaZurda
        val conLaDerecha = golpe(yo, m, t) * basico
        val normalUno = conLaDerecha + conLaZurda
        val critico = golpeCritico(yo, m, t) * basico + (if (zurda == null) 0.0 else golpeCritico(zurda, m, t) * deLaZurda)
        val pCrit = clamp((yo.criticoPct + (yo.efectos.critRaza[m.raza] ?: 0) - m.luk * 0.2) / 100.0, 0.0, 1.0)
        // El juego deja acertar al 100 % (con HIT ≥ esquiva del monstruo + 20); antes la app lo cortaba en 95 %. La esquiva del monstruo es
        // la del motor del juego ([MonstruoInfo.flee]: ×0,8 en casi la mitad; v1.217).
        // Con la Investigación de Armamento, ×(1 + 2 % por nivel) antes del tope (v1.313; motor del juego, `Ga` y `qt`).
        fun acierto(extra: Int): Double {
            val crudo = 80.0 + yo.hit - m.flee + extra
            return clamp(crudo + (crudo * 2 * yo.nivelInvestigacion / 100).toInt(), 5.0, 100.0) / 100.0
        }
        val pAcierto = acierto(0)
        // Doble Ataque con daga y Acción en Cadena (v1.313; motor del juego, `Bc` y `OI`): se tiran antes que el crítico y, si salen, son un
        // golpe doble que no puede ser crítico; el del Doble Ataque acierta más (`Fc`). Antes el crítico iba primero y el doble solo
        // salía en los golpes que no eran críticos.
        val pDoble = yo.dobleGolpe.coerceIn(0.0, 1.0)
        val pAciertoDoble = if (yo.armaTipo == "Dagger") acierto(Maestrias.aciertoDelDoble(yo.nivelesPasivos, yo.clase)) else pAcierto
        val sencillo = pCrit * critico + (1 - pCrit) * pAcierto * normalUno
        val entraSencillo = pCrit + (1 - pCrit) * pAcierto
        // Golpe Trifecta Furiosa (v1.303; motor del juego): con su probabilidad sale en lugar del golpe normal (sin crítico, un solo daño
        // en tres números) y no tarda más que el golpe normal.
        val triple = yo.tripleAtaque?.takeIf { yo.probTriple > 0 }
        val pTriple = if (triple != null) yo.probTriple.coerceIn(0.0, 1.0) else 0.0
        val golpeTriple = triple?.let { h ->
            golpe(yo, m, t, h.multiplicadorContra(m.tamano) * h.factorContra(m, yo.nivel) * yo.efectos.habMult(h.clave), h.elemento ?: yo.elementoAtaque) * h.ajuste(yo.clase)
        } ?: 0.0
        // El de Acción en Cadena lleva su balance, un 10 % más (v1.385; nota 1.1.10: «o tiro duplo que sai por ela agora leva os 10% a mais»).
        val dosGolpes = 2 * conLaDerecha * (if (yo.armaTipo in Maestrias.CON_CADENA) Maestrias.MULT_CADENA else 1.0) + conLaZurda
        val porGolpe = (1 - pTriple) * ((1 - pDoble) * sencillo + pDoble * pAciertoDoble * dosGolpes) + pTriple * pAcierto * golpeTriple
        // Golpes que tienen que entrar (sin fracciones: el último sobra) entre la probabilidad de que entre uno.
        val pEntra = (1 - pTriple) * ((1 - pDoble) * entraSencillo + pDoble * pAciertoDoble) + pTriple * pAcierto
        val danoQueEntra = porGolpe / max(0.0001, pEntra)
        // Con las patadas del Taekwon (v1.388), que salen solas de los golpes que entran, hacen falta menos.
        val conPatadas = PatadasDeTaekwon.pelea(yo, m, t, danoQueEntra, pAcierto)
        val golpes = (conPatadas?.golpes ?: Math.ceil(m.hp / max(0.01, danoQueEntra))) / max(0.0001, pEntra)
        val segundos = golpes * yo.intervaloSeg
        // Lo que te hace mientras lo matas (a distancia, ~1 golpe tuyo antes de que llegue).
        val teAcierta = teAcierta(yo, m)
        val golpeSuyo = golpeSuyo(yo, m)
        val expuesto = if (yo.aDistancia) max(0.0, segundos - yo.intervaloSeg) else segundos
        val recibido = if (m.ataca) teAcierta * golpeSuyo * expuesto / (m.intervaloMs / 1000.0) else 0.0
        val zeny = m.drops.sumOf { (item, ch) -> ch / 10000.0 * venta(item) }
        // La EXP extra por raza del equipo (Carta Am Mut…; v1.188).
        val expExtra = yo.efectos.expMult(m) * (1 + yo.expPct / 100.0)
        return Pelea(m, pAcierto * 100, porGolpe, golpes, segundos, recibido, teAcierta * 100,
            m.exp * expFactor * expTasa / 100.0 * expExtra, m.expClase * expFactor * expTasa / 100.0 * expExtra, zeny, spPatadas = conPatadas?.sp ?: 0.0)
    }

    /**
     * Un pedido de [rendimiento] con todo lo que lo cambia (para no calcularlo dos veces): v1.186. Los datos, el catálogo, lo aprendido
     * y la regla de venta van por identidad (no son data class: su equals es el de Any), lo demás por valor.
     */
    private data class Pedido(val mapa: String, val yo: Luchador, val datos: DatosDelJuego, val evitar: Set<Int>, val pocion: Pocion, val calibracion: Double,
                              val objetoId: Int?, val habilidades: List<HabilidadOfensiva>?, val spMax: Int, val corregir: Boolean, val viajes: Viajes?,
                              val catalogo: Catalogo?, val correccion: MemoriaDeMapas?, val versionCorreccion: Int, val vende: ((Int) -> Boolean)?,
                              val versionVenta: Int, val jugadores: Int?, val drops: Int, val saltarInmunes: Boolean, val spExtraHora: Double)

    /** Cuánto vale un cálculo guardado (con el reloj que no salta si cambia la hora del teléfono). */
    private const val VIGENCIA_NS = 60_000_000_000L

    /**
     * Lo ya calculado (v1.186): una vuelta del autopiloto pide muchas veces lo mismo (el mapa de ahora para cada arma, cada poción del
     * riesgo, los mismos mapas en la ruta de cada uno). Se guardan los últimos [GUARDADOS] por un minuto; [nuevaVuelta] los olvida.
     */
    private val guardados = object : LinkedHashMap<Pedido, Pair<Long, Rendimiento?>>(256, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<Pedido, Pair<Long, Rendimiento?>>?) = size > GUARDADOS
    }
    private const val GUARDADOS = 800
    /** Cuántas veces se usó lo guardado y cuántas se calculó (para medir). */
    @Volatile var aciertosGuardados = 0L
        private set
    @Volatile var calculados = 0L
        private set

    /**
     * Al empezar cada vuelta del autopiloto: suelta lo que ya venció (todo lo que cambia el cálculo va en el pedido, así que lo vigente
     * sigue valiendo; la revisión de 45 s tras una config lo reutiliza).
     */
    fun nuevaVuelta(ahora: Long = System.nanoTime()) = synchronized(guardados) {
        val it = guardados.values.iterator()
        while (it.hasNext()) if (ahora - it.next().first >= VIGENCIA_NS) it.remove()
    }

    /** Olvida todo lo calculado. */
    fun olvidarCalculos() = synchronized(guardados) { guardados.clear() }

    /**
     * Cuánto dura la pelea que no alcanza, para la nota (v1.248): en minutos desde los 2 min y, si no termina (casi no le haces daño, como
     * a un Fantasma sin arma de elemento), dicho así. Antes salía «una pelea de ~8742000 s».
     */
    fun duracionQueNoAlcanza(seg: Double): String = when {
        !seg.isFinite() || seg >= 3600 -> "casi no le haces daño y la pelea no termina, así que no alcanza."
        seg >= 120 -> "en una pelea de ~%.0f min no alcanza.".format(seg / 60)
        else -> "en una pelea de ~%.0f s no alcanza.".format(seg)
    }

    /** Lo de [aparte] en este hilo (null = se guarda con lo de siempre): los últimos [APARTE] (una ruta de grupo reutiliza los recientes). */
    private val apartado = ThreadLocal<LinkedHashMap<Pedido, Rendimiento?>?>()
    private const val APARTE = 400

    /**
     * Lo que calcula [f] se guarda aparte y se suelta al terminar (v1.186): para las rutas, que calculan miles de niveles y equipos que
     * no se repiten fuera de ellas y desplazaban de lo guardado lo que la vuelta siguiente sí reutiliza. Lo ya guardado sí se usa.
     */
    fun <T> aparte(f: () -> T): T {
        if (apartado.get() != null) return f()
        apartado.set(object : LinkedHashMap<Pedido, Rendimiento?>(256, 0.75f, true) {
            override fun removeEldestEntry(e: MutableMap.MutableEntry<Pedido, Rendimiento?>?) = size > APARTE
        })
        try { return f() } finally { apartado.remove() }
    }

    /**
     * El rendimiento en [mapa]: el bot ataca a los que no están en [evitar] (ni jefes), en proporción
     * a cuántos hay en el mapa. [calibracion] estira o encoge el tiempo entre abates según lo que se
     * midió de verdad cazando (1 = sin medir). [objetoId]: cuántos de ese objeto por hora.
     */
    fun rendimiento(
        mapa: String, yo: Luchador, datos: DatosDelJuego, catalogo: Catalogo?,
        evitar: Set<Int> = emptySet(), pocion: Pocion = Pociones.de(emptyList(), datos),
        calibracion: Double = 1.0, objetoId: Int? = null,
        habilidades: List<HabilidadOfensiva>? = null, spMax: Int = 0,
        corregir: Boolean = true,
        viajesPropios: Viajes? = viajes,
        /** Saltarse, como el bot, a los que no puede herir (v1.356, [hiere]). false: el grupo ([CazaEnGrupo]), que mira si los hiere otro. */
        saltarInmunes: Boolean = true,
        /** El SP por hora que además le dan sus pociones de SP (v1.380; [PocionesDeSp]). 0: solo lo que recupera, como siempre. */
        spExtraHora: Double = 0.0,
    ): Rendimiento? {
        val mem = correccion
        val pedido = Pedido(mapa, yo, datos, evitar, pocion, calibracion, objetoId, habilidades, spMax, corregir, viajesPropios, catalogo,
            mem, mem?.version ?: 0, seVende, versionVenta?.invoke() ?: 0, jugadoresDe?.invoke(mapa), DropsDelServidor.version, saltarInmunes, spExtraHora)
        val ahora = System.nanoTime()
        synchronized(guardados) { guardados[pedido]?.takeIf { ahora - it.first < VIGENCIA_NS }?.let { aciertosGuardados++; return it.second } }
        val local = apartado.get()
        if (local != null && local.containsKey(pedido)) { synchronized(guardados) { aciertosGuardados++ }; return local[pedido] }
        val r = calcular(mapa, yo, datos, catalogo, evitar, pocion, calibracion, objetoId, habilidades, spMax, corregir, viajesPropios, saltarInmunes, spExtraHora = spExtraHora)
        if (local != null) { local[pedido] = r; synchronized(guardados) { calculados++ } }
        else synchronized(guardados) { calculados++; guardados[pedido] = ahora to r }
        return r
    }

    private fun calcular(
        mapa: String, yo: Luchador, datos: DatosDelJuego, catalogo: Catalogo?,
        evitar: Set<Int> = emptySet(), pocion: Pocion = Pociones.de(emptyList(), datos),
        calibracion: Double = 1.0, objetoId: Int? = null,
        habilidades: List<HabilidadOfensiva>? = null, spMax: Int = 0,
        /** false = sin lo aprendido ni los viajes (para medir contra el cálculo puro). El peso sí cuenta siempre (regeneración). */
        corregir: Boolean = true,
        /**
         * Los viajes y el peso de ESTE personaje (la principal por omisión). Un acompañante pasa los suyos (o null): antes usaba el
         * peso de la principal y calculaba su regeneración y sus pociones con una mochila que no era la suya.
         */
        viajesPropios: Viajes? = viajes,
        saltarInmunes: Boolean = true,
        /** Los que se saltó por no poder herirlos (para la nota); ya van en [evitar]. */
        inmunes: List<MonstruoInfo> = emptyList(),
        spExtraHora: Double = 0.0,
    ): Rendimiento? {
        val t = datos.combate ?: return null
        val info = datos.mapas[mapa] ?: return null
        // Cada monstruo como está en este mapa (v1.217: algunos cambian de HP, corte o esquiva según el mapa).
        val spawn = info.spawn.mapNotNull { (id, n) -> datos.monstruo(id, mapa)?.let { it to n } }.filter { !it.first.jefe }
        if (spawn.isEmpty()) return null
        val objetivos = spawn.filter { it.first.id !in evitar }
        if (objetivos.isEmpty()) return null
        // El bot no se queda con uno al que no hiere: busca otro (v1.356, [hiere]). El agresivo le pega igual, como los que ignora ([Ignorados.pila]).
        // Antes la pelea con él no terminaba nunca y contaba como las demás: el mapa entero salía en 0,1 monstruos por hora con cualquier arma, y lo
        // único que cambiaba la cuenta era la velocidad de ataque (GrinSluner cambió el Arco del Edén III, ATQ 140, por un Arco +5, ATQ 15, con un 2 %
        // de velocidad en una runa). Si no hiere a ninguno, sigue la cuenta de antes: casi nada.
        if (saltarInmunes && habilidades != null) {
            val nada = objetivos.filter { !hiere(yo, it.first, habilidades, spMax, t) }.map { it.first }
            if (nada.isNotEmpty() && nada.size < objetivos.size)
                return calcular(mapa, yo, datos, catalogo, evitar + nada.map { it.id }, pocion, calibracion, objetoId, habilidades, spMax, corregir, viajesPropios, false, nada, spExtraHora)
        }

        // EXP: la de la wiki escalada a lo que dice el catálogo del servidor para ese mapa.
        val mc = catalogo?.mapa(mapa)
        val wikiProm = spawn.sumOf { it.first.exp.toDouble() * it.second } / spawn.sumOf { it.second }
        val factor = if (mc != null && mc.expBase > 0 && wikiProm > 0) clamp(mc.expBase / wikiProm, 0.05, 50.0) else 1.0
        val factorClase = run {
            val w = spawn.sumOf { it.first.expClase.toDouble() * it.second } / spawn.sumOf { it.second }
            if (mc != null && mc.expClase > 0 && w > 0) clamp(mc.expClase / w, 0.05, 50.0) else factor
        }
        // Solo lo que de verdad se vende (con tus reglas); lo que se guarda se cuenta aparte.
        val vende = seVende
        val venta: (Int) -> Int = { id -> if (vende == null || vende(id)) datos.objeto(id)?.ventaNpc ?: 0 else 0 }
        val guardadoDe: (MonstruoInfo) -> Double = { m -> if (vende == null) 0.0 else m.drops.sumOf { (item, ch) -> if (vende(item)) 0.0 else ch / 10000.0 * (datos.objeto(item)?.ventaNpc ?: 0) } }
        // La etapa de EXP de su nivel (v1.186): toda la EXP que da el juego se multiplica por ella.
        val etapa = t.etapaExp(yo.nivel) / 100.0
        fun peleasDe(l: Luchador) = objetivos.map { (m, _) ->
            val tasa = catalogo?.tasaExp(m.nivel - yo.nivel) ?: 100
            // La de clase con su factor y con lo mismo de más que la de base (v1.313): antes, si el catálogo traía la EXP de clase del mapa, se
            // perdía lo que suman la Percepción Mental y las cartas de EXP por raza.
            pelea(l, m, t, factor * etapa, tasa, venta).let { p -> if (factorClase != factor) p.copy(expClase = p.expClase * factorClase / factor) else p }
        }
        var peleas = peleasDe(yo)
        val pesos = objetivos.map { it.second.toDouble() }
        val total = pesos.sum()

        // Tiempo entre abates: menos monstruos que atacar = más camino; más gente = más competencia. La gente es la del canal al
        // que entra la app: la que vio al elegir canal o, si no, la parte del total del mapa que suele tocar. Con más gente el juego
        // pone más monstruos (v1.366: por eso la app entra al canal con más gente), pero no dice cuántos: lo que de verdad rinde cada
        // mapa con su gente lo corrige lo medido ([correccion]).
        val gente = otrosEnElCanal(mapa, catalogo)
        val busqueda = (BUSQUEDA_BASE + 90.0 / total) * (1 + gente / 150.0)

        // Los agresivos del mapa (el modelo de abajo): también cuentan para el daño en área.
        val ag = agresivos(mapa, datos)
        // Habilidades: ¿conviene usarlas aquí o basta el golpe normal? Si conviene, las peleas se acortan.
        // El SP máximo con la Dança Cigana del grupo (v1.188).
        // Con lo que suma la pieza que se prueba ponerse (v1.223): su SP fijo y su % ([Luchador.spMaxExtra], [Luchador.spMaxPct]).
        val spConCanciones = yo.spCon(spMax).let { if (yo.spMaxPct != 0) it * (100 + yo.spMaxPct) / 100 else it }
        // Las patadas del Taekwon salen solas mientras tenga SP (v1.388): si las que le tocan piden más del que recupera (y le dan sus pociones),
        // solo sale la parte que paga, la que gasta lo mismo que entra entre pelea y pelea.
        val patadas = yo.taekwon?.takeIf { it.patadas.isNotEmpty() }?.let { suyas ->
            val entra = EstrategiaDeHabilidades.regenSp(spConCanciones, yo.atributos.int) * yo.multRegenSp + spExtraHora / 3600
            fun prom(l: List<Pelea>, f: (Pelea) -> Double) = l.indices.sumOf { f(l[it]) * pesos[it] } / total
            fun con(parte: Double) = if (parte >= 1.0) peleas else peleasDe(yo.copy(taekwon = suyas.copy(parte = parte)))
            val parte = PatadasDeTaekwon.parteQuePaga { a -> con(a).let { l -> prom(l) { it.spPatadas } - entra * (prom(l) { it.segundos } + busqueda) } }
            peleas = con(parte)
            PatadasDeTaekwon.Gasto(prom(peleas) { it.spPatadas } * 3600 / (prom(peleas) { it.segundos } + busqueda), parte)
        }
        // Las de área (v1.188): cuántos otros alcanza cada uso aquí (los agresivos que se suman y los vecinos por la densidad del mapa).
        val estrategia = habilidades?.let { hs -> EstrategiaDeHabilidades.elegir(yo, peleas.zip(pesos), hs, t, spConCanciones, busqueda, spExtraHora / 3600) { h -> DanoEnArea.otros(h, mapa, datos, ag.pSuma) } }
            // Con patadas no le falta ninguna habilidad de ataque: lo suyo son los golpes que las sueltan (v1.388).
            ?.let { e -> if (patadas != null && !e.usarHabilidades) e.copy(razon = PatadasDeTaekwon.texto(yo.taekwon!!, patadas)) else e }
        if (estrategia != null && estrategia.usarHabilidades && estrategia.habilidad != null) {
            val h = estrategia.habilidad
            peleas = peleas.map { p ->
                val con = EstrategiaDeHabilidades.peleaCon(yo, p, h, t)
                val seg = con.segundos; val sp = con.sp
                // La misma regla que al elegirla: una de área se usa aunque con uno tarde más que el golpe normal (mata a varios); antes
                // aquí se tomaba el tiempo del golpe normal y, dividido entre los que caen, la pelea salía más corta de lo que es.
                val sirve = seg.isFinite() && sp.isFinite() && (seg < p.segundos || (estrategia.enArea > 1.0 && seg < p.segundos * estrategia.enArea))
                val conHabilidad = if (sirve) seg else p.segundos
                val nuevo = estrategia.uso * conHabilidad + (1 - estrategia.uso) * p.segundos
                // Los golpes normales y los usos de la habilidad (v1.304): para la munición. Donde no sirve (un fantasma que el Disparo
                // Doble no hiere), solo golpes normales: sus usos son infinitos y 0 × ∞ daba NaN.
                p.copy(segundos = nuevo, danoRecibido = p.danoRecibido * (nuevo / max(0.01, p.segundos)),
                    basicos = if (sirve) estrategia.uso * con.basicos + (1 - estrategia.uso) * p.golpes else p.golpes,
                    usos = if (sirve) estrategia.uso * con.usos else 0.0)
            }
        }
        // Los Elite (1 de cada 100, con el triple de vida, de EXP y de botín; wiki «Monstro Elite»): en promedio cada abate tarda, recibe,
        // da y suelta un 2 % más (v1.186; se aplica abajo, en la misma copia de los agresivos). La pelea con uno, aparte, entra en la peor.
        // Con una de área, cada pelea (y su búsqueda) da varios abates (v1.188).
        val porPelea = if (estrategia != null && estrategia.usarHabilidades) estrategia.objetivos.coerceAtLeast(1.0) else 1.0
        val ciclo = peleas.indices.sumOf { (peleas[it].segundos * ELITE_PROMEDIO + busqueda) * pesos[it] } / total * calibracion / porPelea
        // En la Guarida de los Jefes vuelven de 10 a 20 min después de caer (v1.238): no se matan más de los que vuelven, y con otros
        // cazando en el canal se reparten (v1.240). El tiempo de un abate al siguiente lleva esa espera (y en ella también se regenera).
        // v1.243: cada uno de los demás, por lo que se lleva según lo medido en esta Guarida ([MemoriaDeMapas.reparto]); sin medidas,
        // lo mismo que tú.
        val reparto = if (corregir && info.reaparicionSeg > 0 && gente > 0) correccion?.reparto(mapa) else null
        val competidores = gente * (reparto?.valor ?: 1.0)
        val abatesHora = conReaparicion(3600.0 / ciclo, info.reaparicionSeg, total, competidores)
        val segPorAbate = 3600.0 / abatesHora
        fun prom(f: (Pelea) -> Double) = peleas.indices.sumOf { f(peleas[it]) * pesos[it] } / total

        // Agresivos: mientras matas a uno, a veces se suma otro (el mismo modelo del simulador de riesgo). En promedio suma
        // lo que pega un agresivo cualquiera (por cuántos hay) durante la pelea. Solo los que el bot mata (v1.271): uno que ignora no se
        // suma a una pelea y se va, se queda encima (abajo, la pila).
        val nAg = ag.cuantos.coerceAtLeast(1)
        val dpsAg = ag.lista.filter { it.first.id !in evitar }.map { (m, n) -> Triple(m, n, dpsContra(yo, m)) }
        val dpsAgProm = dpsAg.sumOf { it.third * it.second } / nAg
        fun expuesto(p: Pelea) = if (yo.aDistancia) max(0.0, p.segundos - yo.intervaloSeg) else p.segundos
        // Los agresivos que el bot ignora (v1.271, [Ignorados.pila]): nadie los mata, así que no se van; se te juntan (hasta 3, los que más
        // pegan) y te pegan todo el rato, en la pelea y entre una y otra. Antes contaban como uno que a veces se suma a una pelea y se va, y
        // donde se ignoraba a muchos agresivos (una misión, el pase, una carta) el mapa salía más seguro de lo que es.
        val pila = Ignorados.pila(spawn, evitar, yo)
        // Cada pelea queda como la de un monstruo normal (la usan el plan de habilidades, la munición, el grupo y la simulación); los Elite
        // van solo en los totales (el ciclo arriba; la EXP, el botín, el peso y el HP abajo).
        val extraSuma = peleas.map { p -> ag.pSuma * dpsAgProm * expuesto(p) }
        peleas = peleas.mapIndexed { i, p -> p.copy(extraAgresivos = extraSuma[i] + pila.dps * p.segundos) }

        // HP: lo que pierdes por abate (el monstruo, los agresivos que se suman y los ignorados que tienes encima todo el rato) contra lo que
        // regeneras (1 + HPmáx/200 + VIT/5 cada 6 s, solo bajo el 70 % de peso) y lo que te curan.
        val regen = regenSeg(yo, viajesPropios)
        val extraProm = peleas.indices.sumOf { extraSuma[it] * pesos[it] } / total
        val pierde = (prom { it.danoRecibido } + extraProm) * ELITE_PROMEDIO + (pila.dps - regen) * segPorAbate
        // Lo que cura cada poción con su VIT y sus habilidades (v1.217: Aumentar Recuperação de HP y Aprender Poções también suman).
        val cura = pocion.curaProm * yo.multPocion
        val pocionesHora = max(0.0, pierde) / cura * abatesHora
        // Cada pelea, como la juega el ayudante automático del juego (v1.247, [Aguante]): la vida baja con lo que te quitan por segundo
        // menos lo que recuperas (solo y lo que te curan) y, bajo el 50 %, toma un trago cada 0,8 s. Te puede matar si las pociones no
        // alcanzan y la pelea dura lo bastante, o si un golpe se lleva lo que queda en lo más bajo. Antes se comparaba todo lo que te
        // quitan en la pelea con tu vida, sin pociones ni curas: una pelea larga contra uno que pega poco salía mortal.
        // Se miran la pelea con cada monstruo, esa misma con el agresivo que se suma (si pasa al menos una vez por hora: antes solo
        // contaba al que matas y un mapa con agresivos salía más seguro de lo que es) y la de su Elite (el triple de vida, v1.186).
        // En una pelea de área te pegan varios a la vez (hasta 3; v1.188). Si la caza gasta pociones, la vida se queda en el límite:
        // cada pelea empieza ahí.
        val atacantes = if (porPelea > 1.0) estrategia?.atacantesEnArea ?: 1.0 else 1.0
        val hpMaxD = yo.hpMax.toDouble()
        val empiezaLlena = pierde <= 0
        fun aguanta(dps: Double, seg: Double, golpe: Double) = Aguante.pelea(hpMaxD, dps, seg, golpe, regen, cura, Aguante.UMBRAL, empiezaLlena)
        fun peorQue(a: Aguante.Resultado, b: Aguante.Resultado?) = b == null || a.nivel > b.nivel || (a.nivel == b.nivel && a.vidaMinima < b.vidaMinima)
        // Con los ignorados encima en cada pelea (v1.271): lo suyo se suma a lo del monstruo.
        val dpsDe = peleas.map { dpsContra(yo, it.monstruo) * atacantes + pila.dps }
        // El peor golpe es uno solo, el del que más pega: lo que llegan a sumar los demás en el mismo rato ya va en lo que te quitan por
        // segundo (la vida más baja es la del límite menos lo que entra entre trago y trago).
        val golpeDe = peleas.map { max(Aguante.golpeMax(yo, it.monstruo), pila.golpe) }
        fun quienGolpea(i: Int) = if (pila.golpe > Aguante.golpeMax(yo, peleas[i].monstruo)) pila.quienPegaMas?.nombre ?: peleas[i].monstruo.nombre else peleas[i].monstruo.nombre
        var peorAguante: Aguante.Resultado? = null
        var peorDe: Pelea? = null
        var golpeQuien: String? = null
        for (i in peleas.indices) aguanta(dpsDe[i], expuesto(peleas[i]), golpeDe[i]).let { a ->
            if (peorQue(a, peorAguante)) { peorAguante = a; peorDe = peleas[i]; golpeQuien = quienGolpea(i) }
        }
        val sinAgregados = peorAguante
        var peor = peleas.maxOf { it.danoRecibido } * atacantes
        var peorConQuien: String? = null
        for (i in peleas.indices) for ((m, n, dps) in dpsAg) {
            val vecesHora = abatesHora * pesos[i] / total * ag.pSuma * n / nAg
            if (vecesHora < 1.0) continue
            val golpeAg = Aguante.golpeMax(yo, m)
            val a = aguanta(dpsDe[i] + dps, expuesto(peleas[i]), max(golpeDe[i], golpeAg))
            if (peorQue(a, peorAguante) && (sinAgregados == null || a.nivel > sinAgregados.nivel)) {
                peorAguante = a; peorDe = peleas[i]
                golpeQuien = if (golpeAg > golpeDe[i]) m.nombre else quienGolpea(i)
                peor = (dpsDe[i] + dps) * expuesto(peleas[i]); peorConQuien = "${peleas[i].monstruo.nombre} + ${m.nombre}"
            }
        }
        val conAgresivos = peorAguante
        var peorElite = 0.0
        var eliteDe: String? = null
        for (i in peleas.indices) {
            if (abatesHora * pesos[i] / total * PROB_ELITE < 1.0) continue
            val a = aguanta(dpsDe[i], expuesto(peleas[i]) * VIDA_ELITE, golpeDe[i])
            if (peorQue(a, peorAguante) && (conAgresivos == null || a.nivel > conAgresivos.nivel)) {
                peorAguante = a; peorDe = peleas[i]; golpeQuien = quienGolpea(i)
                peorElite = dpsDe[i] * expuesto(peleas[i]) * VIDA_ELITE; eliteDe = peleas[i].monstruo.nombre
            }
        }
        // Los ignorados también pegan entre pelea y pelea (v1.271): una hora solo con ellos encima, desde el límite. Si lo que quitan pasa
        // de lo que curan las pociones, te matan aunque cada pelea sea corta.
        var pilaSola = false
        if (!pila.vacia) {
            val a = Aguante.pelea(hpMaxD, pila.dps, 3600.0, pila.golpe, regen, cura, Aguante.UMBRAL, false)
            val antes = peorAguante
            if (antes == null || a.nivel > antes.nivel) { peorAguante = a; pilaSola = true; golpeQuien = pila.quienPegaMas?.nombre }
        }
        val aguante = peorAguante
        val riesgoCalculado = when {
            aguante?.nivel == Aguante.Nivel.CAE -> Riesgo.MORTAL
            aguante?.nivel == Aguante.Nivel.JUSTO || pocionesHora > 400 -> Riesgo.ARRIESGADO
            pocionesHora > 0.5 -> Riesgo.POCIONES
            else -> Riesgo.SEGURO
        }
        val eliteSube = eliteDe != null

        // Lo aprendido de este mapa (y de todos): ritmo, EXP, botín y pociones reales contra el cálculo.
        var fAbates = 1.0; var fExp = 1.0; var fBotin = 1.0; var fPociones = 1.0
        var muestras = 0; var nExp = 0; var nBotin = 0; var nPociones = 0
        val mem = if (corregir) correccion else null
        if (mem != null) {
            val c = mem.creencia(mapa, gente, calibracion)
            muestras = c.muestras
            if (c.muestras > 0) fAbates = (c.ratio * calibracion).coerceIn(0.3, 3.0)
            mem.factor(mapa, MemoriaDeMapas.Medida.EXP).let { (e, n) -> fExp = e; nExp = n }
            mem.factor(mapa, MemoriaDeMapas.Medida.BOTIN).let { (b, n) -> fBotin = b; nBotin = n }
            mem.factor(mapa, MemoriaDeMapas.Medida.POCIONES).let { (p, n) -> fPociones = p; nPociones = n }
        }
        // Lo medido manda sobre el cálculo (v1.247): donde ya cazaste una hora o más sin morir, no te puede matar; queda en arriesgado.
        val horasSinMorir = mem?.horasSinMorir(mapa) ?: 0.0
        val riesgo = if (riesgoCalculado == Riesgo.MORTAL && horasSinMorir >= MemoriaDeMapas.HORAS_SIN_MORIR) Riesgo.ARRIESGADO else riesgoCalculado
        var abates = abatesHora * fAbates
        // Lo aprendido no pasa de los que vuelven (v1.243): en la Guarida, un ritmo medido de más (con menos gente, o antes del reparto)
        // daba más abates de los que hay.
        if (info.reaparicionSeg > 0) abates = min(abates, conReaparicion(3600.0 / ciclo * fAbates, info.reaparicionSeg, total, competidores))
        // Viajes a vender: cada cuánto se llena la mochila con el botín y lo que tarda ir y volver.
        var fViaje = 1.0
        var horasLlena = 0.0
        val v = if (corregir) viajesPropios else null
        if (v != null && v.pesoLibre > 0) {
            val pesoPorAbate = peleas.indices.sumOf { i -> pesos[i] * peleas[i].monstruo.drops.sumOf { (item, ch) -> ch / 10000.0 * (datos.objeto(item)?.peso ?: 0) } } / total * ELITE_PROMEDIO
            val pesoHora = pesoPorAbate * abates
            if (pesoHora > 0) {
                horasLlena = v.pesoLibre / pesoHora
                fViaje = horasLlena / (horasLlena + v.segundosPorViaje / 3600.0)
            }
        }
        abates *= fViaje

        // Las notas se arman solo si alguien las lee (v1.186): casi ningún cálculo se muestra (la ruta, el grupo, cada arma y cada
        // poción calculan miles) y darles formato era una buena parte de lo que tardaba cada uno.
        val peleasNotas = peleas
        val peorNota = peor
        val peorConQuienNota = peorConQuien
        val peorEliteNota = peorElite
        val aguanteNota = aguante
        val aguanteDe = peorDe
        val golpeQuienNota = golpeQuien
        val fAb = fAbates; val fEx = fExp; val fBo = fBotin; val fPo = fPociones; val fVi = fViaje; val hLlena = horasLlena
        val sinEspera = 3600.0 / ciclo
        val conEspera = abatesHora
        val repartoNota = reparto
        val pilaNota = pila
        val pilaSolaNota = pilaSola
        val notas = NotasPerezosas {
            val notas = ArrayList<String>()
            if (conEspera < sinEspera * 0.99)
                notas += "Aquí los monstruos tardan ~%.0f min en volver después de caer: como mucho ~%.0f monstruos por hora (sin esa espera serían ~%.0f).".format(
                    info.reaparicionSeg / 60.0, conEspera, sinEspera) +
                    (if (gente > 0) " Con $gente jugador${if (gente == 1) "" else "es"} más en tu canal, te toca " + (repartoNota?.let { r ->
                        "~%.0f%% de los que vuelven: lo medido aquí, cada uno se lleva ~%.0f%% de lo que tú (%d medida%s).".format(
                            100 / (1 + gente * r.valor), r.valor * 100, r.muestras, if (r.muestras == 1) "" else "s")
                    } ?: "uno de cada ${gente + 1} de los que vuelven.") else "")
            peleasNotas.filter { it.segundos > 60 }.takeIf { it.isNotEmpty() }?.let { l ->
                notas += "Tardas más de 1 min en matar a: " + l.joinToString(", ") { it.monstruo.nombre } + "."
            }
            peleasNotas.filter { it.danoRecibido >= yo.hpMax * 0.45 }.sortedByDescending { it.danoRecibido }.take(3).takeIf { it.isNotEmpty() }?.let { l ->
                notas += "Pegan fuerte: " + l.joinToString(", ") { "${it.monstruo.nombre} (~${it.danoRecibido.toInt()} HP por pelea)" } + "."
            }
            // Los que no puede herir con lo que lleva (v1.356): el bot no los ataca.
            if (inmunes.isNotEmpty()) notas += "No le haces daño a ${Ignorados.nombres(inmunes)} con lo que llevas: el bot busca otro."
            // Los que ignora y te atacan igual (v1.271): cuántos se te juntan, lo que te quitan todo el rato y la peor pelea con ellos encima.
            val agresivosEvitados = spawn.filter { it.first.id in evitar && it.first.agresivo && it.first.ataca }.map { it.first }
            if (agresivosEvitados.isNotEmpty() && !pilaNota.vacia) {
                val uno = agresivosEvitados.distinctBy { it.nombre }.size == 1
                val peorConPila = peleasNotas.maxByOrNull { (dpsContra(yo, it.monstruo) * atacantes + pilaNota.dps) * expuesto(it) }
                notas += "Agresivos: el bot ignora a ${Ignorados.nombres(agresivosEvitados)}, que te ${if (uno) "ataca" else "atacan"} igual y no se " +
                    "${if (uno) "va" else "van"}: se te juntan (${pilaNota.texto()}) y te quitan ~%,.1f HP por segundo todo el rato (recuperas ~%,.1f solo)".format(pilaNota.dps, regen) +
                    (peorConPila?.let { p -> "; lo peor: una pelea con ${p.monstruo.nombre} y ellos encima, ~%,.0f HP".format((dpsContra(yo, p.monstruo) * atacantes + pilaNota.dps) * expuesto(p)) } ?: "") + "."
            }
            if (ag.pSuma >= 0.03 && extraProm >= yo.hpMax * 0.01)
                notas += "Agresivos: en ~%.0f%% de las peleas se te suma otro; cuenta ~%,.0f HP más por pelea en promedio".format(ag.pSuma * 100, extraProm) +
                    (peorConQuienNota?.let { " (lo peor: $it, ~%,.0f HP)".format(peorNota) } ?: "") + "."
            // La peor pelea es con un agresivo encima: se dice aunque en promedio sumen poco (si no, el riesgo subía sin explicación).
            else if (peorConQuienNota != null)
                notas += "Agresivos: a veces se te suma uno; lo peor: $peorConQuienNota (~%,.0f HP en una pelea), y eso sube el riesgo.".format(peorNota)
            if (eliteSube) notas += "Elite: 1 de cada 100 ${eliteDe} tiene el triple de vida; esa pelea te puede quitar ~%,.0f HP y sube el riesgo.".format(peorEliteNota)
            // Por qué te puede matar (o es arriesgado), con las pociones del ayudante del juego (v1.247).
            val a = aguanteNota; val p = aguanteDe
            if (a != null && pilaSolaNota && a.nivel != Aguante.Nivel.AGUANTA) {
                val quienes = pilaNota.texto() + " que ignoras"
                notas += (if (a.nivel != Aguante.Nivel.CAE) "Arriesgado: " else if (riesgo != riesgoCalculado) "Según el cálculo te puede matar: " else "Te puede matar: ") + when (a.motivo) {
                    Aguante.Motivo.GOLPE -> "${golpeQuienNota ?: quienes} pega hasta ~%,.0f de un golpe y, con $quienes encima, te quedan ~%,.0f HP en lo más bajo.".format(a.golpe, a.vidaMinima)
                    else -> "con $quienes encima te quitan ~%,.0f HP por segundo y ${pocion.nombre} (un trago cada 0,8 s bajo el %d %% de vida) cura ~%,.0f por segundo".format(
                        a.dps, Aguante.UMBRAL, a.curaPociones) + (if (a.nivel == Aguante.Nivel.CAE) ": no alcanza." else ": alcanza apenas.")
                }
            } else if (a != null && p != null && a.nivel != Aguante.Nivel.AGUANTA) {
                val quien = peorConQuienNota ?: (if (pilaNota.vacia) p.monstruo.nombre else "${p.monstruo.nombre} con ${pilaNota.texto()} encima")
                notas += (if (a.nivel != Aguante.Nivel.CAE) "Arriesgado: " else if (riesgo != riesgoCalculado) "Según el cálculo te puede matar: " else "Te puede matar: ") + when (a.motivo) {
                    Aguante.Motivo.GOLPE -> "${golpeQuienNota ?: quien} pega hasta ~%,.0f de un golpe y en lo más bajo de la pelea${if (peorConQuienNota != null) " (con $peorConQuienNota)" else ""} te quedan ~%,.0f HP.".format(
                        a.golpe, a.vidaMinima)
                    else -> "contra $quien te quitan ~%,.0f HP por segundo y ${pocion.nombre} (un trago cada 0,8 s bajo el %d %% de vida) cura ~%,.0f por segundo".format(
                        a.dps, Aguante.UMBRAL, a.curaPociones) + (if (a.nivel == Aguante.Nivel.CAE) ": " + duracionQueNoAlcanza(expuesto(p) * (if (eliteDe != null) VIDA_ELITE else 1.0))
                        else ": alcanza apenas.")
                }
            }
            // Arriesgado solo por lo que gasta (v1.247): antes no se decía por qué.
            if (riesgo == Riesgo.ARRIESGADO && (aguanteNota == null || aguanteNota.nivel == Aguante.Nivel.AGUANTA))
                notas += "Arriesgado: aguantas cada pelea, pero gastas ~%,.0f ${pocion.nombre} por hora (más de 400).".format(pocionesHora)
            if (riesgo != riesgoCalculado)
                notas += "Lo medido: ya cazaste aquí ~%.1f h sin morir; queda en «${riesgo.texto}» aunque el cálculo diga «${riesgoCalculado.texto}».".format(horasSinMorir)
            // Solo donde cambia algo (aquí gasta pociones): si no, la misma nota salía en todos los mapas.
            viajesPropios?.conRegen?.takeIf { it < 0.9 && pocionesHora >= 1 }?.let { f ->
                notas += if (f <= 0.0) "Con lo que carga ya llega al 70 % de peso: no regenera HP (solo pociones y curas)."
                    else "Con el 70 %% de peso o más no regenera HP: cuenta la regeneración solo el ~%.0f%% del tiempo.".format(f * 100)
            }
            if (mem != null) {
                val partes = ArrayList<String>()
                if (muestras > 0) partes += "ritmo ×%.2f (%d)".format(fAb, muestras)
                if (nExp > 0) partes += "EXP ×%.2f".format(fEx)
                if (nBotin > 0) partes += "botín ×%.2f".format(fBo)
                if (nPociones > 0) partes += "pociones ×%.2f".format(fPo)
                if (partes.isNotEmpty()) notas += "Corregido con lo medido cazando: " + partes.joinToString(", ") + "."
            }
            if (v != null && fVi < 0.995)
                notas += "Va a vender cada ${if (hLlena >= 1) "%.1f h".format(hLlena) else "%.0f min".format(hLlena * 60)} (~%.0f min por viaje): −%.0f%% de tiempo cazando.".format(v.segundosPorViaje / 60, (1 - fVi) * 100)
            notas
        }
        // Lo aprendido de pociones se mide con medio frasco de más en los dos lados ((real + 0,5) / (calculado + 0,5)): se
        // aplica igual. Multiplicado tal cual, un mapa donde el cálculo daba casi cero seguía en casi cero aunque se gastaran.
        val pocionesH = max(0.0, (pocionesHora + 0.5) * fPociones - 0.5) * fViaje
        val objetoHora = objetoId?.let { id ->
            peleas.indices.sumOf { i -> pesos[i] * datos.chancePorAbate(id, peleas[i].monstruo.drops.firstOrNull { it.first == id }?.second ?: 0, peleas[i].monstruo.jefe) / 10000.0 } / total * abates * ELITE_PROMEDIO
        } ?: 0.0
        return Rendimiento(
            mapa = mapa, abatesHora = abates, segPorAbate = 3600.0 / abates,
            expHora = prom { it.exp } * ELITE_PROMEDIO * fExp * abates, expClaseHora = prom { it.expClase } * ELITE_PROMEDIO * fExp * abates,
            zenyBrutoHora = prom { it.zeny } * ELITE_PROMEDIO * fBotin * abates,
            guardadoHora = prom { guardadoDe(it.monstruo) } * ELITE_PROMEDIO * fBotin * abates,
            pocionesHora = pocionesH, costoPocionesHora = pocionesH * pocion.precio,
            objetoHora = objetoHora, riesgo = riesgo, peleas = peleas.sortedByDescending { it.monstruo.nivel },
            objetivos = objetivos.size, notas = notas, estrategia = estrategia, abatesPorPelea = porPelea,
            segEspera = 3600.0 / abates * (1 - abatesHora / sinEspera),
            abatesSinEspera = sinEspera, ofertaSolo = if (info.reaparicionSeg > 0) conReaparicion(sinEspera, info.reaparicionSeg, total, 0) else 0.0,
            otrosEnElCanal = gente,
            aguanta = aguante == null || aguante.nivel == Aguante.Nivel.AGUANTA || horasSinMorir >= MemoriaDeMapas.HORAS_SIN_MORIR,
            ignoradosEncima = pila, patadas = patadas,
        )
    }

    /**
     * Calibración con lo que pasó de verdad: [segReales] por abate medidos frente a los [segCalculados].
     * Se mezcla con la anterior para no saltar por una mala racha. Queda entre 0,5 y 3.
     */
    fun calibrar(anterior: Double, segReales: Double, segCalculados: Double): Double {
        if (segReales <= 0 || segCalculados <= 0) return anterior
        val nueva = clamp(anterior * segReales / segCalculados, 0.5, 3.0)
        return clamp(anterior * 0.6 + nueva * 0.4, 0.5, 3.0)
    }
}
