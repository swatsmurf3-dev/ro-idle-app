package roidle.nucleo

import kotlin.math.max

/**
 * Munición para quien la usa (pre-renovación): flechas con arco (Arquero, Cazador, y Bardo o Bailarina si usan
 * arco), balas con revólver, rifle, metralladora o escopeta, y esferas con lanzagranadas.
 *
 * El bot del juego no compra munición, y cambiar de flecha según el elemento del monstruo es de VIP (sin VIP pelea
 * con la que tiene puesta e ignora al monstruo que no hiere). Por eso la app elige la munición que más hiere a los
 * monstruos del mapa (elemento contra elemento, con la tabla del juego), la compra cuando se acaba y se la pone.
 */
object Municion {
    /** Lo que se le pone en la ranura de munición (EQP_AMMO). */
    const val RANURA = 0x8000

    /** Una munición: elemento (0 neutro, 1 agua, 2 tierra, 3 fuego, 4 viento, 5 veneno, 6 sagrado, 7 sombra, 8 fantasma) y ATK. */
    data class Tipo(val id: Int, val elemento: Int, val atk: Int)

    // El ATK es el de los datos del motor del juego (contenido v236): la Flecha de Caza da 35 (no 50), la Bala 10
    // (no 25), las esferas 50 (no 10), y las flechas de estado (Congelante, Venenosa) solo 1.
    // Con las que caen de monstruos o da la cuenta (motor del juego): sin ellas la app no las veía, compraba otras y les
    // ponía encima las compradas (el Pistolero recibe 1.000 Balas de la Cuenta y 500 de Plata de la Cuenta al cambiar de clase).
    val FLECHAS = listOf(
        Tipo(1750, 0, 25), Tipo(1770, 0, 30), Tipo(1753, 0, 40), Tipo(1774, 0, 35), Tipo(1765, 0, 50), Tipo(1764, 0, 10),
        Tipo(1751, 6, 30), Tipo(1772, 6, 50), Tipo(1752, 3, 30), Tipo(1754, 1, 30), Tipo(1759, 1, 1),
        Tipo(1755, 4, 30), Tipo(1756, 2, 30), Tipo(1757, 8, 30), Tipo(1762, 5, 30), Tipo(1763, 5, 1), Tipo(1767, 7, 30),
        Tipo(1758, 0, 1), Tipo(1760, 0, 1), Tipo(1761, 0, 1), Tipo(1768, 0, 1), Tipo(1769, 0, 1),
    ).associateBy { it.id }
    val BALAS = listOf(Tipo(13200, 0, 10), Tipo(13201, 6, 15), Tipo(13202, 0, 30), Tipo(9000136, 0, 10), Tipo(9000137, 6, 15)).associateBy { it.id }

    /** Toda la munición pesa 1 (0,1) en el motor del juego; los datos de la wiki decían 2 o 5 y la compra salía a la mitad. */
    const val PESO = 1

    /** Las habilidades que gastan flecha con instrumento o látigo (con ellos el golpe normal no gasta): Flecha Melódica, Lanzar Flecha y Vulcão de Flechas. */
    val HABILIDADES_CON_FLECHA = setOf(316, 324, 394)
    val ESFERAS = listOf(Tipo(13203, 3, 50), Tipo(13204, 4, 50), Tipo(13205, 5, 50), Tipo(13206, 7, 50), Tipo(13207, 1, 50)).associateBy { it.id }

    private val ARMAS_DE_FUEGO = setOf("Revolver", "Rifle", "Gatling", "Shotgun")

    /** Qué munición usa con [armaTipo] (null = ninguna). */
    fun familia(armaTipo: String): Map<Int, Tipo>? = when (armaTipo) {
        "Bow", "Musical", "Whip" -> FLECHAS
        in ARMAS_DE_FUEGO -> BALAS
        "Grenade" -> ESFERAS
        else -> null
    }

    /**
     * La tienda donde la app compra la munición de [armaTipo]: la de la plaza de Prontera (al aire libre) si la vende; si no, otra al aire
     * libre y, por último, una de adentro; entre ellas, la que vende más de su familia. Null si ninguna la vende.
     */
    fun tienda(armaTipo: String, datos: DatosDelJuego): Tienda? {
        val ids = familia(armaTipo)?.keys ?: return null
        return datos.tiendas.filter { t -> t.items.keys.any { it in ids } }
            .minByOrNull { (if (it.mapa == "prontera") 0 else if (!it.mapa.contains("_in")) 1 else 2) * 100 - it.items.keys.count { k -> k in ids } }
    }

    fun nombreFamilia(armaTipo: String) = when (armaTipo) { "Bow", "Musical", "Whip" -> "flechas"; "Grenade" -> "esferas"; else -> "balas" }

    /** Cuánta munición de [ids] lleva (puesta y en la mochila). */
    fun quedan(mochila: List<EnMochila>, ids: Collection<Int>): Int =
        mochila.filter { it.itemId in ids && it.cantidad > 0 }.sumOf { it.cantidad.toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    /** La munición que tiene puesta (de [ids]). */
    fun puesta(mochila: List<EnMochila>, ids: Collection<Int>): EnMochila? = mochila.firstOrNull { it.itemId in ids && it.equipado && it.cantidad > 0 }

    /** Inventario primero: conservar la equipada si empata; descartar pilas vacías y munición inútil. */
    fun mejorDisponible(mochila: List<EnMochila>, ids: Collection<Int>, puntaje: (Int) -> Double): EnMochila? =
        mochila.asSequence().filter { it.itemId in ids && it.cantidad > 0 && puntaje(it.itemId) > 0.0 }
            .maxWithOrNull(compareBy<EnMochila>({ puntaje(it.itemId) }, { it.equipado }, { it.cantidad }))

    /**
     * Qué tan bien hiere [t] a los monstruos de [mapa]: ATK total (el tuyo más el de la munición) por el elemento contra
     * cada monstruo, promediado por cuántos hay. 0 si no hiere a ninguno.
     */
    fun puntaje(t: Tipo, mapa: String, yo: Luchador, datos: DatosDelJuego, evitar: Set<Int> = emptySet()): Double {
        val tablas = datos.combate ?: return 1.0
        val spawn = datos.mapas[mapa]?.spawn ?: return 1.0
        var suma = 0.0; var peso = 0.0
        for ((id, n) in spawn) {
            if (id in evitar) continue
            val m = datos.monstruos[id] ?: continue
            if (m.jefe) continue
            suma += n * (yo.atkStatus + yo.atkArma + t.atk) * tablas.elemento(t.elemento, m.elemento, m.elementoNivel) / 100.0
            peso += n
        }
        return if (peso <= 0) 0.0 else suma / peso
    }

    data class Eleccion(val tipo: Tipo, val precio: Int, val puntaje: Double, val razon: String)

    /**
     * La munición que conviene comprar en [tienda] para [mapa]: la que más hiere entre las baratas (hasta 8 z; las caras
     * solo si no hay otra). Null si la tienda no vende la de su arma.
     * Con [presupuesto] y [objetivo] (cuántas quiere): la que más daño compra en total. Si alcanza para [objetivo] de
     * cualquiera, es la que más hiere; si no, una de 6 z que hiere 40 % más da menos tiros que tres de 2 z.
     */
    fun elegir(tienda: Tienda, armaTipo: String, mapa: String, yo: Luchador, datos: DatosDelJuego, evitar: Set<Int> = emptySet(),
               presupuesto: Long? = null, objetivo: Int = 0): Eleccion? {
        val fam = familia(armaTipo) ?: return null
        val venta = fam.values.mapNotNull { t -> tienda.items[t.id]?.takeIf { it > 0 }?.let { p -> Triple(t, p, puntaje(t, mapa, yo, datos, evitar)) } }
            .filter { it.third > 0.0 }
        if (venta.isEmpty()) return null
        val puntos = venta.filter { it.second <= 8 }.ifEmpty { venta }
        val porDano = puntos.maxWith(compareBy<Triple<Tipo, Int, Double>>({ it.third }, { -it.second }))
        val mejor = if (presupuesto == null || objetivo <= 0) porDano
        else puntos.maxWith(compareBy<Triple<Tipo, Int, Double>>({ it.third * minOf(objetivo.toLong(), maxOf(0L, presupuesto) / it.second) }, { it.third }, { -it.second }))
        if (mejor !== porDano) return Eleccion(mejor.first, mejor.second, mejor.third,
            "con ${maxOf(0L, presupuesto ?: 0L)} z no alcanza para $objetivo de las que más hieren (${porDano.second} z): estas dan más tiros")
        val neutra = puntos.filter { it.first.elemento == 0 }.maxByOrNull { it.third }
        val razon = if (neutra != null && mejor.first.elemento != 0 && neutra.third > 0)
            "hiere ${"%.0f".format((mejor.third / neutra.third - 1) * 100)}% más que una neutra a los monstruos de aquí"
        else if (neutra != null && neutra.third <= 0.0 && mejor.third > 0) "aquí la neutra no hiere"
        else "la que más hiere aquí"
        return Eleccion(mejor.first, mejor.second, mejor.third, razon)
    }

    /**
     * Cuánta comprar: lo de [horas] de caza (un tiro por golpe), mínimo 100, sin gastar más de [gastoMax] (un tercio del
     * zeny si no se dice otra cosa) ni pasar del peso libre que quede para el botín (un cuarto).
     */
    fun cantidad(tirosHora: Double, precio: Int, pesoUno: Int, zeny: Long, pesoLibre: Long, horas: Double = 2.0, gastoMax: Long = zeny / 3, partePeso: Int = 4): Int {
        if (precio <= 0 || pesoUno < 0 || zeny <= 0 || !tirosHora.isFinite() || tirosHora < 0 || !horas.isFinite() || horas <= 0) return 0
        var n = max(100.0, tirosHora * horas).toLong().coerceAtMost(Int.MAX_VALUE.toLong())
        n = minOf(n, minOf(gastoMax, zeny).coerceAtLeast(0) / precio)
        if (pesoUno > 0 && pesoLibre < Long.MAX_VALUE) n = minOf(n, max(0L, pesoLibre) / partePeso.coerceAtLeast(1) / pesoUno)
        return max(0L, n).toInt()
    }

    /**
     * Lo que gasta de verdad: la cuenta de la mochila entre revisiones mientras tiene con qué disparar (las compras y lo que
     * recoge no cuentan). El cálculo de [tirosHora] sale del simulador y puede quedarse corto varias veces: un arquero con
     * ASPD 145 suelta más de 1 flecha por segundo mientras pelea, y comprar «2 horas» con el ritmo simulado alcanzaba minutos.
     */
    class Consumo {
        private var cuenta = -1
        private var desde = 0L
        private var gastadas = 0.0
        private var ms = 0.0

        /** Sin revisar (mandado, viaje, muerta): el tramo que sigue no se mide con el de antes. */
        fun reiniciar() { cuenta = -1 }

        /** Cambió el arma (arco → instrumento, rifle → lanzagranadas): lo medido con la otra no vale. */
        fun olvidar() { cuenta = -1; gastadas = 0.0; ms = 0.0 }

        fun observar(n: Int, ahoraMs: Long) {
            val dt = (ahoraMs - desde).toDouble()
            // Solo el tiempo en que tenía con qué disparar; un tramo largo (más de 15 min sin revisar) no se mide.
            if (cuenta > 0 && dt > 0 && dt <= 15 * 60_000.0 && n <= cuenta) { gastadas += cuenta - n; ms += dt }
            // Lo de hace más de una hora pesa la mitad (cambia de mapa, de arma, de ASPD).
            if (ms > 3_600_000.0) { gastadas /= 2; ms /= 2 }
            cuenta = n; desde = ahoraMs
        }

        /** Tiros por hora medidos; null con menos de 5 min de muestra. */
        fun porHora(): Double? = if (ms < 5 * 60_000.0) null else gastadas * 3_600_000.0 / ms
    }

    /** Tiros por hora en [r] (golpes por abate × abates por hora). */
    fun tirosHora(r: Rendimiento?): Double {
        r ?: return 0.0
        val total = r.peleas.size.coerceAtLeast(1)
        val golpes = r.peleas.sumOf { it.golpes } / total
        return r.abatesHora * max(1.0, golpes)
    }
}
