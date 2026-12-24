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
 *
 * Quién puede tomar cada una lo dice el juego dos veces, y las dos cuentan: la lista del motor (abajo; la ficha del objeto dice lo mismo: la de
 * Despertar, «Não pode ser usada por Noviço/Sacerdote, Bardos e Odaliscas», así que el Monje sí; la Berserk nombra también al Monje) y, desde la
 * v1.345, el servidor, que de cada una de la mochila dice si a ese personaje le sirve ([SegunElJuego]).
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
    /** Al menos esto entre una y otra: si algo corta el efecto, no se gasta una detrás de otra. Morir no lo corta desde la nota 1.1.19. */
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
        /** Las que quedan sin las que el juego dice que no le sirven (v1.345); null = ninguna. */
        fun sin(ids: Set<Int>): Eleccion? = if (sirven.none { it.id in ids }) this else copy(sirven = sirven.filter { it.id !in ids }).takeIf { it.sirven.isNotEmpty() }
    }

    /**
     * Lo que dijo el juego de las que lleva un personaje ([EstadoBot.buffs]; v1.345): manda sobre la lista de clases. La que su clase no usa no se
     * compra, no se toma y se vende; la de un nivel que no tiene, hasta que suba.
     */
    class SegunElJuego {
        private data class Dicho(val sirve: Boolean, val motivo: String?, val clase: Int?, val nivel: Int)
        private val dicho = java.util.concurrent.ConcurrentHashMap<Int, Dicho>()

        /** Llegó el estado del bot de un personaje de esa [clase] y [nivel]: lo que cambió, a [linea]. */
        fun alEstado(buffs: List<BuffDelBot>, clase: Int?, nivel: Int, linea: (String) -> Unit) {
            for (b in buffs) {
                val p = de(b.itemId) ?: continue
                val antes = dicho.put(p.id, Dicho(b.sirve, b.motivo, clase, nivel))
                if (antes != null && antes.sirve == b.sirve && antes.motivo == b.motivo && antes.clase == clase) continue
                linea("Velocidad: el juego " + when {
                    b.sirve -> "confirma que puedo tomar la ${p.nombre}."
                    b.motivo == POR_NIVEL -> "dice que con mi nivel ($nivel) todavía no puedo tomar la ${p.nombre}: la dejo hasta subir."
                    else -> "dice que no puedo tomar la ${p.nombre}${if (b.motivo == POR_CLASE) " (mi clase no la usa)" else ""}: no la compro más y vendo las que me quedan."
                })
            }
        }

        /** Las que el juego dijo que no le sirven a uno de esa [clase] y [nivel] (lo del nivel, mientras no suba). */
        fun noSirven(clase: Int?, nivel: Int): Set<Int> =
            dicho.filterValues { !it.sirve && it.clase == clase && (it.motivo != POR_NIVEL || nivel <= it.nivel) }.keys.toSet()

        /** true = el juego dijo que le sirve; false = que no; null = todavía no la vio en su mochila. */
        fun sirve(id: Int, clase: Int?): Boolean? = dicho[id]?.takeIf { it.clase == clase }?.sirve
    }
    private const val POR_CLASE = "classe"
    private const val POR_NIVEL = "nivel"

    /**
     * Las que le convienen a [l] y la que más deja. [medir]: lo que rinde ese luchador en su mapa ([MotorDeCaza.rendimiento]); [precio]: lo que
     * cuesta en la tienda (null = no la vende); [expPorZeny]: lo que vale el zeny en su plan ([PlanALargoPlazo]); [noSirven]: las que el juego
     * dijo que no le sirven ([SegunElJuego]). Null = ninguna paga lo que cuesta.
     */
    fun elegir(l: Luchador, clase: String, expPorZeny: Double?, precio: (Int) -> Int?, noSirven: Set<Int> = emptySet(), medir: (Luchador) -> Rendimiento?): Eleccion? {
        val candidatas = TODAS.filter { it.id !in noSirven && puede(it, clase, l.nivel) }.mapNotNull { p -> precio(p.id)?.takeIf { it > 0 }?.let { p to it * POR_HORA } }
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

    /**
     * Para el informe (v1.345): la que toma, cuántas lleva de las que le convienen, si tiene una puesta y lo que el juego dijo de las que le vio
     * ([dijo], [SegunElJuego.sirve]). Vacío si no toma ninguna y el juego no dijo que alguna no le sirve.
     */
    fun resumen(e: Eleccion?, bolsa: List<EnMochila>, estados: Set<Int>, dijo: (Int) -> Boolean?): String {
        val no = TODAS.filter { dijo(it.id) == false }.map { it.nombre }
        val partes = ArrayList<String>()
        if (e != null) {
            partes += e.texto
            partes += cuantas(e, bolsa).let { if (it == 0) "no lleva" else "lleva $it" }
            partes += puesta(estados).let { if (it == 0) "ninguna puesta" else "puesta (+$it % de velocidad de ataque)" }
            if (dijo(e.comprar.id) == true) partes += "el juego confirma que la puede tomar"
        }
        if (no.isNotEmpty()) partes += "el juego dice que no puede tomar: ${no.joinToString(", ")}"
        return partes.joinToString(" · ")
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
