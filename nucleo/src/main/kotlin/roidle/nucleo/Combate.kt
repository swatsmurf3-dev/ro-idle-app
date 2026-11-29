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

/** Un monstruo de la wiki (juego.json `monstruos`). */
data class MonstruoInfo(
    val id: Int, val nombre: String, val nombrePt: String, val nivel: Int, val hp: Int,
    val atkMin: Int, val atkMax: Int, val def: Int, val mdef: Int,
    val str: Int, val agi: Int, val vit: Int, val int: Int, val dex: Int, val luk: Int,
    val elemento: Int, val elementoNivel: Int, val tamano: Int, val raza: String,
    val exp: Int, val expClase: Int, val intervaloMs: Int, val agresivo: Boolean, val jefe: Boolean, val ataca: Boolean,
    /** (objeto, probabilidad en diezmilésimas) según la wiki. */
    val dropsWiki: List<Pair<Int, Int>>,
) {
    /** Su botín: el del Codex del servidor si llegó ([DropsDelServidor]); si no, el de la wiki. */
    val drops: List<Pair<Int, Int>> get() = DropsDelServidor.de(id, dropsWiki)

    companion object {
        fun leer(id: Int, a: JSONArray): MonstruoInfo {
            val d = a.optJSONArray(24) ?: JSONArray()
            return MonstruoInfo(
                id, a.optString(0), a.optString(1), a.optInt(2, 1), max(1, a.optInt(3, 1)), a.optInt(4), a.optInt(5),
                a.optInt(6), a.optInt(7), a.optInt(8, 1), a.optInt(9, 1), a.optInt(10, 1), a.optInt(11, 1), a.optInt(12, 1), a.optInt(13, 1),
                a.optInt(14), max(1, a.optInt(15, 1)), a.optInt(16, 1), a.optString(17), a.optInt(18), a.optInt(19), max(300, a.optInt(20, 1500)),
                a.optInt(21) == 1, a.optInt(22) == 1, a.optInt(23, 1) == 1,
                (0 until d.length()).mapNotNull { d.optJSONArray(it) }.map { it.getInt(0) to it.getInt(1) },
            )
        }
    }
}

/** Tablas del servidor: elemento (ataque × defensa × nivel) y tamaño por tipo de arma. */
class TablasDeCombate(private val elem: List<List<List<Int>>>, private val tam: Map<String, List<Int>>) {
    fun elemento(ataque: Int, defensa: Int, nivel: Int): Int =
        elem.getOrNull((nivel - 1).coerceIn(0, max(0, elem.size - 1)))?.getOrNull(ataque)?.getOrNull(defensa) ?: 100

    fun tamano(arma: String, tamano: Int): Int = (tam[arma] ?: tam["Fist"])?.getOrNull(tamano) ?: 100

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
            return TablasDeCombate(elem, tam)
        }
    }
}

/**
 * Las reglas propias de RO Classic Idle, sacadas del motor de combate del juego (el de su calculadora oficial) y
 * comprobadas contra él: no son las del Ragnarok clásico y antes la app las ignoraba.
 */
object AjustesDelJuego {
    private fun n(clase: String) = clase.replace("_", "").lowercase()
    private val SIN_BONO = setOf("gunslinger", "ninja", "soullinker")
    private val PATADA = setOf("taekwon", "stargladiator")
    private val LADRONES = setOf("thief", "thiefhigh", "babythief", "assassin", "assassincross", "babyassassin", "rogue", "stalker", "babyrogue")

    /**
     * Milésimas que el juego le quita al retraso de cada golpe (la ventana de estado no lo muestra): 10 % más rápido
     * para casi todos, 30 % para Taekwon y Gladiador Estelar, nada para Pistolero, Ninja y Espiritualista.
     */
    fun bonoVelocidad(clase: String): Int = n(clase).let { if (it in PATADA) 300 else if (it in SIN_BONO) 0 else 100 }

    /**
     * El retraso mínimo de la ventana de estado: ASPD 190, el tope del clásico (como acepta la lectura del servidor y los
     * buffs). Las estimaciones usaban 200 (ASPD 180) y subestimaban a quien ataca muy rápido.
     */
    const val AMOTION_MINIMA_MS = 100

    /** El lanzamiento dura el 60 % del clásico (y menos para Sacerdote, Sumo Sacerdote y Sabio). */
    fun factorLanzamiento(clase: String): Double = 0.6 * when (n(clase)) { "priest" -> 0.7; "highpriest" -> 0.8; "sage" -> 0.9; else -> 1.0 }
    /** Con esta DEX el lanzamiento es instantáneo (150 en el clásico). */
    const val DEX_SIN_LANZAMIENTO = 130.0
    /** La espera tras usar una habilidad (el Sabio espera un 10 % menos). */
    fun factorEspera(clase: String): Double = if (n(clase) == "sage") 0.9 else 1.0
    /** La recarga propia de cada habilidad dura el 80 %. */
    const val FACTOR_RECARGA = 0.8
    /** Lo mínimo entre dos acciones además del retraso del golpe (ms). */
    const val ACCION_MINIMA_MS = 100
    /** El crítico de la rama del Ladrón pega ×1,5. */
    fun criticoMult(clase: String): Double = if (n(clase) in LADRONES) 1.5 else 1.0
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
) {
    /**
     * El retraso real de cada golpe: el de la ventana de estado ([amotionMs]) menos el bono del juego
     * ([AjustesDelJuego.bonoVelocidad]); nunca por debajo de ASPD 195.
     */
    val amotionGolpeMs: Int get() = max(50, amotionMs * (1000 - AjustesDelJuego.bonoVelocidad(clase)) / 1000)
    /** Segundos entre golpes: 2 × el retraso real del golpe. */
    val intervaloSeg: Double get() = 2.0 * amotionGolpeMs / 1000.0
    /** Segundos que tarda una acción (un golpe o una habilidad sin espera) antes de poder usar una habilidad. */
    val accionSeg: Double get() = (max(amotionGolpeMs, AjustesDelJuego.ACCION_MINIMA_MS) + AjustesDelJuego.ACCION_MINIMA_MS) / 1000.0
    val aspd: Int get() = (200 - amotionMs / 10).coerceIn(0, 199)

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
            AMOTION_POR_CLASE[clase.replace("_", "").lowercase().removePrefix("baby")]?.get(tipo) ?: AMOTION_BASE[tipo] ?: 700

        /** ATK que da cada refino del arma (pre-renovación, por nivel de arma). */
        fun refinoArma(nivel: Int): Int = when (nivel) { 1 -> 2; 2 -> 3; 3 -> 5; 4 -> 7; else -> 0 }

        /**
         * Arma los números: usa lo que mandó el servidor ([servidor]: ATK, ATK refino, DEF, DEF VIT,
         * HIT, FLEE, Crítico, ASPD — nombres de [Textos.parametro]) y estima lo que falte con tus
         * atributos, nivel y el equipo puesto.
         */
        fun armar(nivel: Int, atr: Atributos, hpMax: Int, servidor: Map<String, Long>, equipo: List<EnMochila>, datos: DatosDelJuego, clase: String = ""): Luchador {
            val arma = equipo.firstOrNull { it.equipado && it.puesto and 0x02L != 0L }
            val infoArma = arma?.let { datos.objeto(it.itemId)?.equipo }
            val tipo = infoArma?.armaTipo?.ifBlank { null } ?: if (arma != null) "Unknown" else "Fist"
            val wlv = infoArma?.nivel ?: 0
            val distancia = tipo in DISTANCIA
            val s = atr
            val atkStatusEst = if (distancia) s.dex + (s.dex / 10) * (s.dex / 10) + s.str / 5 + s.luk / 5
                else s.str + (s.str / 10) * (s.str / 10) + s.dex / 5 + s.luk / 5
            val refinoEst = (arma?.refino ?: 0) * refinoArma(wlv)
            val armaEst = infoArma?.atk ?: 0
            // DEF del equipo: cada pieza puesta (que no sea arma) más ~0,7 por refino de armadura.
            var defEst = 0.0
            equipo.filter { it.equipado && it.puesto and 0x02L == 0L }.forEach { o ->
                val e = datos.objeto(o.itemId)?.equipo ?: return@forEach
                defEst += e.def + if (e.grupo == "Armor") o.refino * 0.7 else 0.0
            }
            val amotionEst = amotionBase(clase, tipo).let { b -> max(AjustesDelJuego.AMOTION_MINIMA_MS, b - b * (4 * s.agi + s.dex) / 1000) }

            fun sv(n: String) = servidor[n]?.toInt()
            val atk2 = sv("ATK arma")
            val delServidor = sv("ATK") != null && sv("HIT") != null && sv("ASPD") != null
            // El servidor manda a la izquierda el ATK de tus atributos MÁS el del arma, y a la derecha solo el refino, igual
            // que la calculadora del juego. Visto en vivo: el Cruzado 65 llega con 276 a la izquierda, que son 116 de
            // atributos + 160 de su espada. (La v131 lo dio vuelta por leer mal el diagnóstico, que ya mostraba la suma
            // separada: dejaba 276 como ATK fijo y el arma en 0, y el golpe salía un 20 % de más.) Hay que separar el arma
            // porque solo ella varía de golpe a golpe y sufre el castigo de tamaño.
            // Por si acaso llegara al revés (izquierda sin arma), se comprueba: quitada el arma tiene que quedar algo
            // parecido al ATK que dan tus atributos.
            val izquierda = sv("ATK")
            val conArma = izquierda != null && izquierda - armaEst >= atkStatusEst * 0.6
            return Luchador(
                nivel = nivel, atributos = atr, hpMax = max(1, hpMax),
                atkStatus = when { izquierda == null -> atkStatusEst; conArma -> izquierda - armaEst; else -> izquierda },
                atkArma = when { izquierda == null || conArma -> armaEst; else -> atk2?.let { max(0, it - refinoEst) } ?: armaEst },
                atkRefino = if (conArma) atk2 ?: refinoEst else refinoEst,
                armaTipo = tipo, armaNivel = wlv,
                defEquipo = sv("DEF") ?: Math.round(defEst).toInt(),
                defVit = sv("DEF VIT") ?: s.vit,
                hit = sv("HIT") ?: (nivel + s.dex),
                flee = sv("FLEE") ?: (nivel + s.agi),
                criticoPct = sv("Crítico")?.toDouble() ?: (1 + s.luk * 0.3),
                amotionMs = sv("ASPD")?.takeIf { it in 100..2000 } ?: amotionEst,
                aDistancia = distancia,
                fuente = (if (delServidor) "servidor" else "estimado") + if (arma != null && datos.armaEsReferencia(arma.itemId)) " · arma de referencia" else "",
                matkMin = sv("MATK mín") ?: (s.int + (s.int / 7) * (s.int / 7)),
                matkMax = sv("MATK máx") ?: (s.int + (s.int / 5) * (s.int / 5)),
                clase = clase,
                atkMunicion = if (tipo in CON_MUNICION) Municion.familia(tipo)?.let { f -> Municion.puesta(equipo, f.keys)?.let { f[it.itemId]?.atk } } ?: 0 else 0,
                elementoAtaque = if (tipo in CON_MUNICION) Municion.familia(tipo)?.let { f -> Municion.puesta(equipo, f.keys)?.let { f[it.itemId]?.elemento } } ?: 0 else 0,
            )
        }
    }
}

/** Una poción para el cálculo: cuánto cura en promedio y cuánto cuesta comprarla. */
data class Pocion(val id: Int, val nombre: String, val curaProm: Int, val precio: Int)

object Pociones {
    /** HP promedio que cura cada poción (pre-renovación), antes del bono de VIT. Las condensadas curan igual y pesan menos. */
    val CURA = mapOf(501 to 55, 502 to 125, 503 to 205, 504 to 365, 545 to 55, 546 to 205, 547 to 365, 507 to 23, 508 to 45, 509 to 145,
        512 to 21, 513 to 21, 515 to 21, 516 to 21, 9000120 to 55, 9000112 to 365)
    /** SP promedio que devuelve cada poción de SP. */
    val SP = mapOf(505 to 50, 533 to 20, 9000111 to 50)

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
     * monstruo que matas; esto lo pone [MotorDeCaza.rendimiento] con la probabilidad de que se sume uno.
     */
    val extraAgresivos: Double = 0.0,
)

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
) {
    val zenyHora: Double get() = zenyBrutoHora - costoPocionesHora
}

enum class Riesgo(val texto: String, val orden: Int) {
    SEGURO("seguro: te curas solo", 0),
    POCIONES("con pociones", 1),
    ARRIESGADO("arriesgado", 2),
    MORTAL("te puede matar", 3),
}

/**
 * Cuánto botín cabe antes de ir a vender (peso como lo cuenta el servidor, ×10) y cuánto tarda cada viaje. [pesoMax] (el mismo
 * ×10; 0 = no se sabe) sirve para el peso: con el 50 % o más no se regenera HP.
 */
data class Viajes(val pesoLibre: Double, val segundosPorViaje: Double = 150.0, val pesoMax: Double = 0.0) {
    /**
     * Parte del tiempo cazando con menos del 50 % de peso, que es cuando se regenera HP: el peso sube parejo desde lo que queda
     * al vender (lo que no se vende) hasta el 70 %, cuando va a vender. 1 si no se sabe el peso máximo; 0 si lo que no se vende
     * ya pasa de la mitad.
     */
    val conRegen: Double get() {
        if (pesoMax <= 0) return 1.0
        val tope = pesoMax * 0.7
        val mitad = pesoMax * 0.5
        val base = max(0.0, tope - pesoLibre)
        if (base >= mitad) return 0.0
        return ((mitad - base) / max(1.0, tope - base)).coerceIn(0.0, 1.0)
    }
}

/**
 * La gente con la que compites por los monstruos: la del canal al que entra la app (el más vacío de los que no están llenos), no
 * la de todo el mapa, que es lo que da el catálogo.
 */
object Competencia {
    /**
     * Parte de la gente del mapa que hay en el canal más vacío cuando aún no se ha visto ninguno: en los canales que el juego
     * mostró al viajar, 9 de 44, 6 de 47, 12 de 55, 5 de 15 y 2 de 5.
     */
    const val PARTE_INICIAL = 0.2

    /** Cuántos habrá en el canal más vacío de un mapa con [totalMapa] jugadores, con [parte] (la aprendida o la inicial). */
    fun enCanal(totalMapa: Int, parte: Double = PARTE_INICIAL): Int {
        if (totalMapa <= 0) return 0
        val estimado = Math.round(totalMapa * parte.coerceIn(0.01, 1.0)).toInt()
        // Con muy poca gente casi siempre hay un solo canal o uno con casi todos: no menos de 2 (ni más que el mapa).
        return max(min(totalMapa, 2), estimado).coerceAtMost(totalMapa)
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
     * el tiempo bajo el 50 % de peso.
     */
    @Volatile var viajes: Viajes? = null
    /**
     * ¿Se vende este objeto al NPC? (lo pone la app con tus reglas de venta: el equipo, las cartas, el refino, lo valioso
     * o raro se guardan). El zeny por hora cuenta solo lo que se vende; lo guardado va aparte. Null = todo se vende.
     */
    @Volatile var seVende: ((Int) -> Boolean)? = null

    /** Segundos fijos entre abates: buscar al siguiente, caminar y recoger (antes de la calibración). */
    const val BUSQUEDA_BASE = 1.5

    private fun clamp(v: Double, a: Double, b: Double) = min(b, max(a, v))

    /** Defensa por VIT promedio de un jugador (pre-renovación): VIT/2 + la mitad de VIT·(VIT−15)/150 si es positivo. */
    fun defensaVit(vit: Int): Double = vit / 2.0 + max(0.0, vit * (vit - 15) / 150.0) / 2.0

    /**
     * HP por segundo que recuperas cazando: lo natural (1 + HPmáx/200 + VIT/5 cada 6 s) solo el tiempo bajo el 50 % de peso
     * ([Viajes.conRegen]; con más peso el juego no regenera) y lo que te curan (sacerdote, recuperación), que no depende del peso.
     */
    fun regenSeg(yo: Luchador, v: Viajes? = viajes): Double =
        (1 + yo.hpMax / 200.0 + yo.atributos.vit / 5.0) / 6.0 * (v?.conRegen ?: 1.0) + yo.curaExtraSeg

    /** Daño por segundo que te hace [m] mientras te ataca (con lo que te acierta, tu DEF y tu bloqueo). */
    fun dpsContra(yo: Luchador, m: MonstruoInfo): Double {
        if (!m.ataca) return 0.0
        val teAcierta = clamp(80.0 + m.nivel + m.dex - yo.flee, 5.0, 100.0) / 100.0 * (1 - yo.bloqueo)
        val golpeSuyo = max(1.0, (m.atkMin + m.atkMax) / 2.0 * (100 - yo.defEquipo.coerceIn(0, 99)) / 100.0 - defensaVit(yo.defVit))
        return teAcierta * golpeSuyo / (max(100, m.intervaloMs) / 1000.0)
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
        val todos = info.spawn.mapNotNull { (id, n) -> datos.monstruos[id]?.let { it to n } }.filter { !it.first.jefe }
        val ag = todos.filter { it.first.agresivo && it.first.ataca }
        val nTotal = todos.sumOf { it.second }.coerceAtLeast(1)
        val p = min(0.45, ag.sumOf { it.second } / nTotal.toDouble() * min(1.0, nTotal / 60.0) * 0.5)
        return Agresivos(ag, p)
    }

    /**
     * Defensa por VIT promedio de un MONSTRUO: VIT + al azar entre 0 y (VIT/20)² − 1. No es la del jugador: antes la
     * app usaba aquella y el golpe salía de un 10 a un 35 % más alto que en el juego.
     */
    fun defensaVitMonstruo(vit: Int): Double = vit + max(0, (vit / 20) * (vit / 20) - 1) / 2.0

    /**
     * El daño promedio de UN golpe tuyo que entra y no es crítico, con [razon] (1 = golpe normal; una habilidad, su %
     * por golpe) y [elemento] del ataque: la % va antes de la DEF; el refino y la maestría, después y sin multiplicar.
     */
    fun golpe(yo: Luchador, m: MonstruoInfo, t: TablasDeCombate, razon: Double = 1.0, elemento: Int = yo.elementoAtaque): Double {
        val tamano = if (yo.sinCastigoDeTamano) 1.0 else t.tamano(yo.armaTipo, m.tamano) / 100.0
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
        val base = yo.atkStatus + ((wMin + wMax) / 2 + municion) * tamano
        val elem = t.elemento(elemento, m.elemento, m.elementoNivel) / 100.0
        return (max(1.0, base * razon * yo.multDano * (100 - m.def.coerceIn(0, 99)) / 100.0 - defensaVitMonstruo(m.vit) + yo.atkRefino) + yo.atkMaestria) *
            elem * AjustesDelJuego.danoMult(yo.clase)
    }

    fun pelea(yo: Luchador, m: MonstruoInfo, t: TablasDeCombate, expFactor: Double, expTasa: Int, venta: (Int) -> Int): Pelea {
        val tamano = if (yo.sinCastigoDeTamano) 1.0 else t.tamano(yo.armaTipo, m.tamano) / 100.0
        val elem = t.elemento(yo.elementoAtaque, m.elemento, m.elementoNivel) / 100.0
        val wMax = yo.atkArma.toDouble()
        // Pre-renovación: los buffs multiplican el ATK; la DEF resta; refino y maestría se suman después.
        val normalUno = golpe(yo, m, t)
        // Ataque Doble: un golpe normal sale dos veces con esa probabilidad.
        val normal = normalUno * (1 + yo.dobleGolpe)
        // El crítico pega con el arma al máximo y se salta la DEF (y la rama del Ladrón, ×1,5).
        val critico = (max(1.0, (yo.atkStatus + (wMax + yo.atkMunicion) * tamano) * yo.multDano + yo.atkRefino) + yo.atkMaestria) * elem *
            AjustesDelJuego.criticoMult(yo.clase) * AjustesDelJuego.danoMult(yo.clase)
        val pCrit = clamp((yo.criticoPct - m.luk * 0.2) / 100.0, 0.0, 1.0)
        // El juego deja acertar al 100 % (con HIT ≥ esquiva del monstruo + 20); antes la app lo cortaba en 95 %.
        val pAcierto = clamp(80.0 + yo.hit - (m.nivel + m.agi), 5.0, 100.0) / 100.0
        val porGolpe = pCrit * critico + (1 - pCrit) * pAcierto * normal
        // Golpes que tienen que entrar (sin fracciones: el último sobra) entre la probabilidad de que entre uno.
        val pEntra = pCrit + (1 - pCrit) * pAcierto
        val danoQueEntra = (pCrit * critico + (1 - pCrit) * pAcierto * normal) / max(0.0001, pEntra)
        val golpes = Math.ceil(m.hp / max(0.01, danoQueEntra)) / max(0.0001, pEntra)
        val segundos = golpes * yo.intervaloSeg
        // Lo que te hace mientras lo matas (a distancia, ~1 golpe tuyo antes de que llegue).
        val teAcierta = clamp(80.0 + m.nivel + m.dex - yo.flee, 5.0, 100.0) / 100.0 * (1 - yo.bloqueo)
        val golpeSuyo = max(1.0, (m.atkMin + m.atkMax) / 2.0 * (100 - yo.defEquipo.coerceIn(0, 99)) / 100.0 - defensaVit(yo.defVit))
        val expuesto = if (yo.aDistancia) max(0.0, segundos - yo.intervaloSeg) else segundos
        val recibido = if (m.ataca) teAcierta * golpeSuyo * expuesto / (m.intervaloMs / 1000.0) else 0.0
        val zeny = m.drops.sumOf { (item, ch) -> ch / 10000.0 * venta(item) }
        return Pelea(m, pAcierto * 100, porGolpe, golpes, segundos, recibido, teAcierta * 100,
            m.exp * expFactor * expTasa / 100.0, m.expClase * expFactor * expTasa / 100.0, zeny)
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
        /** false = sin lo aprendido ni los viajes (para medir contra el cálculo puro). El peso sí cuenta siempre (regeneración). */
        corregir: Boolean = true,
        /**
         * Los viajes y el peso de ESTE personaje (la principal por omisión). Un acompañante pasa los suyos (o null): antes usaba el
         * peso de la principal y calculaba su regeneración y sus pociones con una mochila que no era la suya.
         */
        viajesPropios: Viajes? = viajes,
    ): Rendimiento? {
        val t = datos.combate ?: return null
        val info = datos.mapas[mapa] ?: return null
        val spawn = info.spawn.mapNotNull { (id, n) -> datos.monstruos[id]?.let { it to n } }.filter { !it.first.jefe }
        if (spawn.isEmpty()) return null
        val objetivos = spawn.filter { it.first.id !in evitar }
        if (objetivos.isEmpty()) return null
        val notas = ArrayList<String>()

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
        var peleas = objetivos.map { (m, _) ->
            val tasa = catalogo?.tasaExp(m.nivel - yo.nivel) ?: 100
            pelea(yo, m, t, factor, tasa, venta).let { p -> if (factorClase != factor) p.copy(expClase = m.expClase * factorClase * tasa / 100.0) else p }
        }
        val pesos = objetivos.map { it.second.toDouble() }
        val total = pesos.sum()

        // Tiempo entre abates: menos monstruos que atacar = más camino; más gente = más competencia. La gente es la del canal al
        // que entra la app (el más vacío): la que vio al elegir canal o, si no, la parte del total del mapa que suele tocar.
        val gente = jugadoresDe?.invoke(mapa) ?: Competencia.enCanal(catalogo?.jugadores?.get(mapa) ?: 0)
        val busqueda = (BUSQUEDA_BASE + 90.0 / total) * (1 + gente / 150.0)

        // Habilidades: ¿conviene usarlas aquí o basta el golpe normal? Si conviene, las peleas se acortan.
        val estrategia = habilidades?.let { hs -> EstrategiaDeHabilidades.elegir(yo, peleas.zip(pesos), hs, t, spMax, busqueda) }
        if (estrategia != null && estrategia.usarHabilidades && estrategia.habilidad != null) {
            val h = estrategia.habilidad
            peleas = peleas.map { p ->
                val (seg, _) = EstrategiaDeHabilidades.pelea(yo, p, h, t)
                val nuevo = estrategia.alcanzaSp * min(seg, p.segundos) + (1 - estrategia.alcanzaSp) * p.segundos
                p.copy(segundos = nuevo, danoRecibido = p.danoRecibido * (nuevo / max(0.01, p.segundos)))
            }
        }
        val ciclo = peleas.indices.sumOf { (peleas[it].segundos + busqueda) * pesos[it] } / total * calibracion
        val abatesHora = 3600.0 / ciclo
        fun prom(f: (Pelea) -> Double) = peleas.indices.sumOf { f(peleas[it]) * pesos[it] } / total

        // Agresivos: mientras matas a uno, a veces se suma otro (el mismo modelo del simulador de riesgo). En promedio suma
        // lo que pega un agresivo cualquiera (por cuántos hay) durante la pelea.
        val ag = agresivos(mapa, datos)
        val nAg = ag.cuantos.coerceAtLeast(1)
        val dpsAg = ag.lista.map { (m, n) -> Triple(m, n, dpsContra(yo, m)) }
        val dpsAgProm = dpsAg.sumOf { it.third * it.second } / nAg
        fun expuesto(p: Pelea) = if (yo.aDistancia) max(0.0, p.segundos - yo.intervaloSeg) else p.segundos
        peleas = peleas.map { p -> p.copy(extraAgresivos = ag.pSuma * dpsAgProm * expuesto(p)) }

        // HP: lo que pierdes por abate (el monstruo y los agresivos que se suman) contra lo que regeneras (1 + HPmáx/200 + VIT/5
        // cada 6 s, solo bajo el 50 % de peso) y lo que te curan.
        val regen = regenSeg(yo, viajesPropios)
        val pierde = prom { it.danoRecibido + it.extraAgresivos } - regen * ciclo
        val cura = pocion.curaProm * (1 + yo.atributos.vit * 0.02)
        val pocionesHora = max(0.0, pierde) / cura * abatesHora
        // La peor pelea: la del monstruo que más pega y, si pasa al menos una vez por hora, esa misma pelea con el agresivo que
        // más pega encima (antes solo contaba al que matas, y un mapa con agresivos salía más seguro de lo que es).
        var peor = peleas.maxOf { it.danoRecibido }
        var peorConQuien: String? = null
        for (i in peleas.indices) for ((m, n, dps) in dpsAg) {
            val vecesHora = abatesHora * pesos[i] / total * ag.pSuma * n / nAg
            val dano = peleas[i].danoRecibido + dps * expuesto(peleas[i])
            if (vecesHora >= 1.0 && dano > peor) { peor = dano; peorConQuien = "${peleas[i].monstruo.nombre} + ${m.nombre}" }
        }
        val riesgo = when {
            peor >= yo.hpMax * 0.9 -> Riesgo.MORTAL
            peor >= yo.hpMax * 0.45 || pocionesHora > 400 -> Riesgo.ARRIESGADO
            pocionesHora > 0.5 -> Riesgo.POCIONES
            else -> Riesgo.SEGURO
        }
        peleas.filter { it.segundos > 60 }.takeIf { it.isNotEmpty() }?.let { l ->
            notas += "Tardas más de 1 min en matar a: " + l.joinToString(", ") { it.monstruo.nombre } + "."
        }
        peleas.filter { it.danoRecibido >= yo.hpMax * 0.45 }.sortedByDescending { it.danoRecibido }.take(3).takeIf { it.isNotEmpty() }?.let { l ->
            notas += "Pegan fuerte: " + l.joinToString(", ") { "${it.monstruo.nombre} (~${it.danoRecibido.toInt()} HP por pelea)" } + "."
        }
        val agresivosEvitados = spawn.filter { it.first.id in evitar && it.first.agresivo && it.first.ataca }
        if (agresivosEvitados.isNotEmpty()) notas += "Ojo: " + agresivosEvitados.joinToString(", ") { it.first.nombre } + " son agresivos y te atacan aunque el bot no los busque."
        val extraProm = prom { it.extraAgresivos }
        if (ag.pSuma >= 0.03 && extraProm >= yo.hpMax * 0.01)
            notas += "Agresivos: en ~%.0f%% de las peleas se te suma otro; cuenta ~%,.0f HP más por pelea en promedio".format(ag.pSuma * 100, extraProm) +
                (peorConQuien?.let { " (lo peor: $it, ~%,.0f HP)".format(peor) } ?: "") + "."
        // La peor pelea es con un agresivo encima: se dice aunque en promedio sumen poco (si no, el riesgo subía sin explicación).
        else if (peorConQuien != null)
            notas += "Agresivos: a veces se te suma uno; lo peor: $peorConQuien (~%,.0f HP en una pelea), y eso sube el riesgo.".format(peor)
        // Solo donde cambia algo (aquí gasta pociones): si no, la misma nota salía en todos los mapas.
        viajesPropios?.conRegen?.takeIf { it < 0.9 && pocionesHora >= 1 }?.let { f ->
            notas += if (f <= 0.0) "Con lo que carga ya pasa del 50 % de peso: no regenera HP (solo pociones y curas)."
                else "Arriba del 50 %% de peso no regenera HP: cuenta la regeneración solo el ~%.0f%% del tiempo (hasta que vende al 70 %%).".format(f * 100)
        }

        // Lo aprendido de este mapa (y de todos): ritmo, EXP, botín y pociones reales contra el cálculo.
        var fAbates = 1.0; var fExp = 1.0; var fBotin = 1.0; var fPociones = 1.0
        val mem = if (corregir) correccion else null
        if (mem != null) {
            val c = mem.creencia(mapa, jugadoresDe?.invoke(mapa) ?: gente, calibracion)
            if (c.muestras > 0) fAbates = (c.ratio * calibracion).coerceIn(0.3, 3.0)
            val (e, ne) = mem.factor(mapa, MemoriaDeMapas.Medida.EXP); fExp = e
            val (b, nb) = mem.factor(mapa, MemoriaDeMapas.Medida.BOTIN); fBotin = b
            val (p, np) = mem.factor(mapa, MemoriaDeMapas.Medida.POCIONES); fPociones = p
            val partes = ArrayList<String>()
            if (c.muestras > 0) partes += "ritmo ×%.2f (%d)".format(fAbates, c.muestras)
            if (ne > 0) partes += "EXP ×%.2f".format(fExp)
            if (nb > 0) partes += "botín ×%.2f".format(fBotin)
            if (np > 0) partes += "pociones ×%.2f".format(fPociones)
            if (partes.isNotEmpty()) notas += "Corregido con lo medido cazando: " + partes.joinToString(", ") + "."
        }
        var abates = abatesHora * fAbates
        // Viajes a vender: cada cuánto se llena la mochila con el botín y lo que tarda ir y volver.
        var fViaje = 1.0
        val v = if (corregir) viajesPropios else null
        if (v != null && v.pesoLibre > 0) {
            val pesoPorAbate = peleas.indices.sumOf { i -> pesos[i] * peleas[i].monstruo.drops.sumOf { (item, ch) -> ch / 10000.0 * (datos.objeto(item)?.peso ?: 0) } } / total
            val pesoHora = pesoPorAbate * abates
            if (pesoHora > 0) {
                val horasLlena = v.pesoLibre / pesoHora
                fViaje = horasLlena / (horasLlena + v.segundosPorViaje / 3600.0)
                if (fViaje < 0.995) notas += "Va a vender cada ${if (horasLlena >= 1) "%.1f h".format(horasLlena) else "%.0f min".format(horasLlena * 60)} (~%.0f min por viaje): −%.0f%% de tiempo cazando.".format(v.segundosPorViaje / 60, (1 - fViaje) * 100)
            }
        }
        abates *= fViaje
        // Lo aprendido de pociones se mide con medio frasco de más en los dos lados ((real + 0,5) / (calculado + 0,5)): se
        // aplica igual. Multiplicado tal cual, un mapa donde el cálculo daba casi cero seguía en casi cero aunque se gastaran.
        val pocionesH = max(0.0, (pocionesHora + 0.5) * fPociones - 0.5) * fViaje
        val objetoHora = objetoId?.let { id ->
            peleas.indices.sumOf { i -> pesos[i] * (peleas[i].monstruo.drops.firstOrNull { it.first == id }?.second ?: 0) / 10000.0 } / total * abates
        } ?: 0.0
        return Rendimiento(
            mapa = mapa, abatesHora = abates, segPorAbate = 3600.0 / abates,
            expHora = prom { it.exp } * fExp * abates, expClaseHora = prom { it.expClase } * fExp * abates,
            zenyBrutoHora = prom { it.zeny } * fBotin * abates,
            guardadoHora = prom { guardadoDe(it.monstruo) } * fBotin * abates,
            pocionesHora = pocionesH, costoPocionesHora = pocionesH * pocion.precio,
            objetoHora = objetoHora, riesgo = riesgo, peleas = peleas.sortedByDescending { it.monstruo.nivel },
            objetivos = objetivos.size, notas = notas, estrategia = estrategia,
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
