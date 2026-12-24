package roidle.nucleo

import kotlin.math.abs

/**
 * Las pociones de velocidad de ataque (v1.341): la Poción de Concentración, la Poción para Despertar y la Poción Berserk. Las vende la
 * tienda de pociones de la plaza de Prontera y la app no las compraba ni las usaba: con ellas se pega un 6 a un 22 % más por hora.
 *
 * Del motor del juego (`buffsDeItem`, `reducaoDaTaxaDeAspd`): quitan 100, 150 y 200 milésimas de la suma de las tasas del retraso
 * ([Luchador.tasaDelRetraso]), desde el nivel 1, 40 y 85, cada una para sus clases (una trascendida, como su clase base). Se suman con la
 * Rapidez, la Adrenalina y el equipo; entre ellas vale solo la más fuerte, y el servidor rechaza una más débil sin gastarla.
 *
 * Cuál usa cada uno lo dice el cálculo en su mapa ([elegir]): lo que sube la EXP y el zeny por hora, menos lo que cuesta la poción. A quien
 * lanza magia no le sirven (su lanzamiento no depende de la velocidad de ataque) y a quien solo apoya no se las compra.
 */
object PocionesDeVelocidad {
    /** [pct]: el % que quita del retraso; [estado]: su icono en el juego (ATTHASTE_POTION1 a 3). */
    data class Pocion(val id: Int, val pct: Int, val nivel: Int, val estado: Int, val nombre: String, val clases: Set<String>?)

    private val DESPERTAR = setOf("Novice", "SuperNovice", "Swordman", "Mage", "Archer", "Merchant", "Thief", "Knight", "Wizard", "Blacksmith",
        "Hunter", "Assassin", "Crusader", "Monk", "Sage", "Rogue", "Alchemist", "Gunslinger", "Ninja", "Taekwon", "StarGladiator", "SoulLinker")
    private val BERSERK = setOf("Swordman", "Mage", "Merchant", "Knight", "Wizard", "Blacksmith", "Crusader", "Rogue", "Alchemist", "Gunslinger",
        "Taekwon", "StarGladiator", "SoulLinker")

    /** De la más fuerte a la más débil. */
    val TODAS = listOf(
        Pocion(657, 20, 85, 39, "Poción Berserk", BERSERK),
        Pocion(656, 15, 40, 38, "Poción para Despertar", DESPERTAR),
        Pocion(645, 10, 1, 37, "Poción de Concentración", null),
    )
    val IDS: Set<Int> = TODAS.map { it.id }.toSet()
    /** La que no se acaba (ATTHASTE_INFINITY, de otros objetos): con ella puesta no se usa ninguna. */
    private const val ESTADO_INFINITA = 40

    /** Cuánto dura cada una: media hora. */
    const val POR_HORA = 2
    /** Cuántas se llevan: 4 h de caza. */
    const val TANDA = 8
    /** Lo que tiene que subir lo que gana por hora, ya pagada la poción, para usarla (1 %). */
    const val MEJORA_MINIMA = 0.01
    /** Del zeny que queda por encima de la reserva, la parte que se puede ir en pociones de velocidad en un viaje. */
    const val PARTE_DEL_ZENY = 0.2
    /** Cuánto se espera para ir a la tienda solo por ellas después del último viaje. */
    const val PAUSA_DEL_VIAJE_MS = 2 * 60 * 60_000L

    /** Tras usar una, cuánto se espera a ver su icono; si no se vio, cuánto no se intenta (la segunda vez seguida, más). */
    const val CONFIRMAR_MS = 15_000L
    const val PAUSA_MS = 30 * 60_000L
    const val PAUSA_LARGA_MS = 6 * 60 * 60_000L
    /** Al menos esto entre una y otra: al morir se pierde el efecto, y no se gasta una por muerte. */
    const val ENTRE_UNA_Y_OTRA_MS = 10 * 60_000L

    fun de(id: Int): Pocion? = TODAS.firstOrNull { it.id == id }

    /** La clase como la escribe la lista del juego: la base de las trascendidas y sin guiones (Star_Gladiator → StarGladiator). */
    private fun comoEnLaLista(clase: String): String = when (val c = Trascendidas.base(clase)) {
        "Bard", "Dancer" -> "BardDancer"
        "Supernovice", "Super_Novice" -> "SuperNovice"
        else -> c.replace("_", "")
    }

    /** Si [clase] la puede tomar a ese nivel. Sin saber su clase, solo la que toman todas. */
    fun puede(p: Pocion, clase: String, nivel: Int): Boolean = nivel >= p.nivel && (p.clases == null || comoEnLaLista(clase) in p.clases)

    /** El % de la más fuerte que tiene puesta (0 = ninguna), por sus iconos. */
    fun puesta(estados: Set<Int>): Int = TODAS.firstOrNull { it.estado in estados }?.pct ?: if (ESTADO_INFINITA in estados) TODAS.first().pct else 0

    /** [l] con la de [pct] en lugar de la que lleve: cambia su retraso en la suma de las tasas, como el juego. */
    fun con(l: Luchador, pct: Int): Luchador =
        if (pct == l.pocionVelocidadPct) l else l.copy(amotionMs = l.retrasoConTasa(-10 * (pct - l.pocionVelocidadPct)), pocionVelocidadPct = pct)

    /** [l], con lo que lleva puesto según sus iconos ([estados]): el retraso del servidor ya la trae (solo se anota); el estimado, no. */
    fun conLaPuesta(l: Luchador, estados: Set<Int>): Luchador = puesta(estados).let { pct ->
        when {
            pct == 0 -> l
            l.fuente.startsWith("servidor") -> l.copy(pocionVelocidadPct = pct)
            else -> con(l, pct)
        }
    }

    /** Lo elegido para un personaje en su mapa. [sirven]: las que le convienen, de la más fuerte a la más débil. */
    data class Eleccion(val comprar: Pocion, val sirven: List<Pocion>, val expPct: Double, val costoHora: Int) {
        /** «Poción Berserk (+14 % de EXP por hora, 6.000 z por hora)». */
        val texto: String get() = "${comprar.nombre} (+${Math.round(expPct)} % de EXP por hora, ${"%,d".format(costoHora).replace(',', '.')} z por hora)"
    }

    /**
     * Las que le convienen a [l] y la que más deja. [medir]: lo que rinde ese luchador en su mapa ([MotorDeCaza.rendimiento]); [precio]: lo que
     * cuesta en la tienda (null = no la vende); [expPorZeny]: lo que vale el zeny en su plan ([PlanALargoPlazo]). Null = ninguna paga lo que
     * cuesta.
     */
    fun elegir(l: Luchador, clase: String, expPorZeny: Double?, precio: (Int) -> Int?, medir: (Luchador) -> Rendimiento?): Eleccion? {
        val candidatas = TODAS.filter { puede(it, clase, l.nivel) }.mapNotNull { p -> precio(p.id)?.takeIf { it > 0 }?.let { p to it * POR_HORA } }
        if (candidatas.isEmpty()) return null
        fun vale(r: Rendimiento, costo: Int) = BonoDeExp.valorDelMapa(r.zenyHora - costo, r.expHora, 0.0, 0.0, false, expPorZeny)
        val sin = medir(con(l, 0)) ?: return null
        if (sin.abatesHora <= 0) return null
        val base = vale(sin, 0)
        val buenas = candidatas.mapNotNull { (p, costo) ->
            val r = medir(con(l, p.pct)) ?: return@mapNotNull null
            val gana = vale(r, costo) - base
            if (gana <= abs(base) * MEJORA_MINIMA) null
            else Triple(gana, p, if (sin.expHora > 0) (r.expHora / sin.expHora - 1) * 100 else (r.abatesHora / sin.abatesHora - 1) * 100) to costo
        }
        val (mejor, costo) = buenas.maxByOrNull { it.first.first } ?: return null
        return Eleccion(mejor.second, buenas.map { it.first.second }.sortedByDescending { it.pct }, mejor.third, costo)
    }

    /** Cuántas lleva de las que le sirven. */
    fun cuantas(e: Eleccion?, bolsa: List<EnMochila>): Int = e?.sirven.orEmpty().sumOf { p -> bolsa.filter { it.itemId == p.id }.sumOf { it.cantidad } }

    /**
     * Cuántas tener en la mochila al salir de la tienda (0 = no comprar): [TANDA], sin pasar de la [PARTE_DEL_ZENY] de [libre] (su zeny menos la
     * reserva del equipo y del refino). Con las que ya lleva de otra que le sirve se cuenta como si fueran de esta.
     */
    fun cuantoTener(e: Eleccion?, precio: Int?, libre: Long, bolsa: List<EnMochila>): Int {
        if (e == null || precio == null || precio <= 0 || libre <= 0) return 0
        val tiene = bolsa.filter { it.itemId == e.comprar.id }.sumOf { it.cantidad }
        val otras = cuantas(e, bolsa) - tiene
        val faltan = minOf((TANDA - tiene - otras).toLong(), (libre * PARTE_DEL_ZENY).toLong() / precio).toInt()
        return if (faltan <= 0) 0 else tiene + faltan
    }

    /**
     * El uso en una sesión, tic a tic: con el bot cazando y ninguna puesta (o una más débil que la de la mochila), toma la más fuerte de las que
     * le sirven y espera a ver su icono. Si no aparece, no la intenta en un rato: así no se gastan todas seguidas.
     */
    class Uso {
        private var esperando: Pocion? = null
        private var usadaEn = Long.MIN_VALUE / 2
        private var antes = 0
        private val pausas = HashMap<Int, Long>()
        private val fallos = HashMap<Int, Int>()
        /** Las que pusieron su efecto desde que se abrió la sesión. */
        var usadas = 0
            private set

        fun tic(ahora: Long, eleccion: Eleccion?, puede: Boolean, bolsa: List<EnMochila>, activos: Set<Int>, usar: (EnMochila) -> Boolean, linea: (String) -> Unit): Boolean {
            fun tengo(id: Int) = bolsa.filter { it.itemId == id }.sumOf { it.cantidad }
            esperando?.let { p ->
                if (p.estado in activos) {
                    esperando = null; usadas++; fallos -= p.id
                    val quedan = tengo(p.id)
                    linea("Velocidad: ${p.nombre} puesta (+${p.pct} % de velocidad de ataque; ${if (quedan == 0) "era la única" else "me quedan $quedan"}).")
                } else if (ahora - usadaEn > CONFIRMAR_MS) {
                    esperando = null
                    val n = (fallos[p.id] ?: 0) + 1
                    fallos[p.id] = n
                    pausas[p.id] = ahora + if (n >= 2) PAUSA_LARGA_MS else PAUSA_MS
                    val cuando = if (n >= 2) "en 6 h" else "en 30 min"
                    linea(if (tengo(p.id) < antes) "Velocidad: ${p.nombre} se gastó y no vi su efecto; no uso otra $cuando."
                        else "Velocidad: el juego no usó la ${p.nombre}; la intento otra vez $cuando.")
                }
                return false
            }
            if (!puede || eleccion == null || ahora - usadaEn < ENTRE_UNA_Y_OTRA_MS) return false
            val ya = puesta(activos)
            val o = eleccion.sirven.filter { it.pct > ya && (pausas[it.id] ?: 0L) <= ahora }
                .firstNotNullOfOrNull { p -> bolsa.firstOrNull { it.itemId == p.id && it.cantidad > 0 } } ?: return false
            if (!usar(o)) return false
            esperando = de(o.itemId); usadaEn = ahora; antes = tengo(o.itemId)
            return true
        }
    }
}
