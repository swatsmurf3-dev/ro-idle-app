package roidle.nucleo

import kotlin.math.ceil

/**
 * Las pociones de velocidad de ataque (v1.317): la Poción de Concentración (645), la Poción para Despertar (656) y la Poción Berserk (657).
 * La tienda de pociones de la plaza de Prontera las vende (800, 1.500 y 3.000 z) y el bot del juego las bebe solo si están en su lista de
 * buffs de objeto (`consumiveis.buffs`). La app no las compraba nunca.
 *
 * El motor del juego (`buffsDeItem` de sus datos; `s0` en su código) resta la poción aparte de la Rapidez, la Adrenalina y los demás buffs de
 * velocidad: 100, 150 o 200 milésimas de la tasa del retraso de cada golpe, un 10, un 15 o un 20 % menos de retraso a pie y sin otros
 * buffs. Se suma con ellos. Dos pociones no: vale la más fuerte, y el juego no deja beber una más débil encima («Poções», en la wiki).
 *
 * Con el motor de la app ([MotorDeCaza.rendimiento]) se mide lo que gana cada una en el mapa donde caza, contra lo que cuesta: dura 30 min,
 * así que son 2 por hora. Se compra la que más deja, y solo si la EXP de más vale al menos [MARGEN] veces su precio. El zeny vale lo que
 * dice su plan a largo plazo ([PlanALargoPlazo]), como al elegir mapa ([BonoDeExp.valorDelMapa]). Quien pega con magia no gana nada.
 */
object PocionesDeVelocidad {
    /**
     * Una poción: su objeto, cuánto resta de la tasa del retraso ([tasa], milésimas), el nivel que pide, las clases que la beben (con el
     * nombre del motor) y su ícono de estado (ATTHASTE_POTION1 a 3 de la tabla del cliente).
     */
    data class Pocion(val id: Int, val tasa: Int, val nivelMinimo: Int, val clases: Set<String>, val estado: Int)

    private val TODAS_LAS_CLASES = setOf("Novice", "SuperNovice", "Swordman", "Mage", "Archer", "Acolyte", "Merchant", "Thief", "Knight",
        "Priest", "Wizard", "Blacksmith", "Hunter", "Assassin", "Crusader", "Monk", "Sage", "Rogue", "Alchemist", "BardDancer", "Gunslinger",
        "Ninja", "Taekwon", "StarGladiator", "SoulLinker")

    /** Las tres, de la más débil a la más fuerte, como las da el motor del juego (`buffsDeItem`). */
    val TODAS = listOf(
        Pocion(645, 100, 1, TODAS_LAS_CLASES, 37),
        Pocion(656, 150, 40, setOf("Novice", "SuperNovice", "Swordman", "Mage", "Archer", "Merchant", "Thief", "Knight", "Wizard", "Blacksmith",
            "Hunter", "Assassin", "Crusader", "Monk", "Sage", "Rogue", "Alchemist", "Gunslinger", "Ninja", "Taekwon", "StarGladiator", "SoulLinker"), 38),
        Pocion(657, 200, 85, setOf("Swordman", "Mage", "Merchant", "Knight", "Wizard", "Blacksmith", "Crusader", "Rogue", "Alchemist",
            "Gunslinger", "Taekwon", "StarGladiator", "SoulLinker"), 39),
    )

    val IDS: Set<Int> = TODAS.map { it.id }.toSet()

    /** Cuánto dura cada una, en minutos (`sc_start SC_ATTHASTE_POTION1..3, 1800000`). */
    const val DURA_MIN = 30

    /** Lo que se compra de una vez: para 4 horas de caza. */
    const val HORAS_DE_COMPRA = 4

    /** La EXP de más tiene que valer al menos esto por su precio: el cálculo no es exacto y la poción se paga seguro. */
    const val MARGEN = 1.5

    /** Como mucho esta parte del zeny que sobra de la reserva se gasta en ellas en un viaje. */
    const val PARTE_DEL_ZENY = 0.1

    fun de(id: Int): Pocion? = TODAS.firstOrNull { it.id == id }

    /** La que tiene puesta según sus íconos de estado (la más fuerte: la débil no suma), en milésimas; 0 si ninguna. */
    fun activa(estados: Collection<Int>): Int = TODAS.filter { it.estado in estados }.maxOfOrNull { it.tasa } ?: 0

    /** El nombre del motor de la clase de la app («Lord_Knight» → «Knight», «Bard» → «BardDancer», «Star_Gladiator» → «StarGladiator»). */
    fun claseDelMotor(clase: String): String {
        val b = Trascendidas.base(clase)
        if (b == "Bard" || b == "Dancer") return "BardDancer"
        val sin = b.replace("_", "")
        return TODAS_LAS_CLASES.firstOrNull { it.equals(sin, ignoreCase = true) } ?: sin
    }

    /** Si [clase] (como la nombra la app) con [nivel] la puede beber. */
    fun puede(p: Pocion, nivel: Int, clase: String): Boolean = nivel >= p.nivelMinimo && claseDelMotor(clase) in p.clases

    /**
     * [yo] con la poción [p] puesta: el retraso con la tasa nueva, como lo suma el juego ([Luchador.retrasoConTasa]). Con una igual o más
     * fuerte ya puesta, [yo] tal cual (la más débil no suma).
     */
    fun con(yo: Luchador, p: Pocion): Luchador {
        val extra = p.tasa - yo.pocionVelocidad
        if (extra <= 0) return yo
        return yo.copy(amotionMs = yo.retrasoConTasa(-extra), pocionVelocidad = p.tasa)
    }

    /** [yo] sin la poción que tenga puesta. */
    fun sin(yo: Luchador): Luchador =
        if (yo.pocionVelocidad <= 0) yo else yo.copy(amotionMs = yo.retrasoConTasa(yo.pocionVelocidad), pocionVelocidad = 0)

    /**
     * La poción puesta según [estados] en el luchador recién armado ([Luchador.armar]): la tasa siempre; el retraso, solo si se estimó (el del
     * servidor y el de la ficha ya la traen).
     */
    fun aplicar(yo: Luchador, estados: Collection<Int>): Luchador {
        val tasa = activa(estados)
        if (tasa <= 0) return yo
        val yaLaTrae = yo.fuente.startsWith("servidor") || FichaDelJuego.FUENTE in yo.fuente
        return if (yaLaTrae) yo.copy(pocionVelocidad = tasa) else con(yo, TODAS.first { it.tasa == tasa })
    }

    /** Lo que vale la poción elegida y por qué. */
    data class Eleccion(
        val pocion: Pocion,
        /** EXP por hora sin poción y con ella. */
        val expSin: Double,
        val expCon: Double,
        /** Lo que cuesta por hora (2 por hora). */
        val zenyHora: Double,
        /** Lo que deja por hora, en las unidades de [BonoDeExp.valorDelMapa] (EXP con plan; zeny sin él). */
        val neto: Double,
        /** Cuánto más rápido ataca, en %. */
        val rapidezPct: Double,
    )

    /** Cuántas por hora (dura [DURA_MIN]). */
    val porHora: Double get() = 60.0 / DURA_MIN

    /**
     * La que más deja de las que puede beber ([nivel], [clase]) y vende la tienda ([precio]), o null si ninguna vale la pena. [rendir] da
     * su caza en el mapa donde está con un luchador ([MotorDeCaza.rendimiento]); [yo], como está ahora (con la poción que tenga puesta, que
     * se quita para comparar). [expPorZeny]: lo que vale el zeny en su plan (null, sin plan).
     */
    fun elegir(yo: Luchador, nivel: Int, clase: String, precio: (Int) -> Int?, expPorZeny: Double?, rendir: (Luchador) -> Rendimiento?): Eleccion? {
        val base = sin(yo)
        val r0 = rendir(base) ?: return null
        fun valor(r: Rendimiento, costo: Double) = BonoDeExp.valorDelMapa(r.zenyHora - costo, r.expHora, 0.0, 0.0, false, expPorZeny)
        val v0 = valor(r0, 0.0)
        return TODAS.filter { puede(it, nivel, clase) }.mapNotNull { p ->
            val z = precio(p.id)?.takeIf { it > 0 } ?: return@mapNotNull null
            val r = rendir(con(base, p)) ?: return@mapNotNull null
            if (r.expHora <= r0.expHora) return@mapNotNull null
            val costo = z * porHora
            val bruto = valor(r, 0.0) - v0
            val enUnidades = valor(r, 0.0) - valor(r, costo)
            if (bruto < MARGEN * enUnidades) return@mapNotNull null
            val conP = con(base, p)
            Eleccion(p, r0.expHora, r.expHora, costo, bruto - enUnidades, (base.intervaloSeg / conP.intervaloSeg - 1) * 100)
        }.maxByOrNull { it.neto }
    }

    /**
     * La compra para [HORAS_DE_COMPRA] horas de [e] con [tengo] en la mochila: no más de [PARTE_DEL_ZENY] de lo que sobra de la [reserva]
     * de [zeny]. null si ya tiene para 1 hora o más, o si no alcanza para 2.
     */
    fun compra(e: Eleccion, precio: Int, tengo: Int, zeny: Long, reserva: Long, nombre: (Int) -> String): CompraDePociones.Compra? {
        if (precio <= 0 || tengo >= porHora) return null
        val quiero = ceil(HORAS_DE_COMPRA * porHora).toInt()
        val alcanzan = (((zeny - reserva).coerceAtLeast(0) * PARTE_DEL_ZENY) / precio).toLong().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val n = minOf(quiero - tengo, alcanzan)
        if (n < 2) return null
        return CompraDePociones.Compra(e.pocion.id, tengo + n, "${nombre(e.pocion.id)}: ataca un %.0f%% más rápido y gana %s EXP/h (de %s a %s) por %s z/h"
            .format(e.rapidezPct, miles(e.expCon - e.expSin), miles(e.expSin), miles(e.expCon), miles(e.zenyHora)), porHora)
    }

    private fun miles(x: Double): String = "%,d".format(x.toLong()).replace(',', '.')
}
