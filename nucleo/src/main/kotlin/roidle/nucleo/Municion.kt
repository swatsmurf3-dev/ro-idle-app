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
    // Las de elemento (v1.313; motor del juego: ATK 20): la Bala de Fuego, la Relámpago (viento), la de hielo (agua), la Venenosa y la
    // cegadora (sombra). Las vende la plaza de Prontera; sin ellas en la lista la app no las elegía aunque hirieran más, y la que tuviera
    // puesta se contaba neutra y sin ATK.
    val BALAS = listOf(Tipo(13200, 0, 10), Tipo(13201, 6, 15), Tipo(13202, 0, 30), Tipo(9000136, 0, 10), Tipo(9000137, 6, 15),
        Tipo(13228, 3, 20), Tipo(13229, 4, 20), Tipo(13230, 1, 20), Tipo(13231, 5, 20), Tipo(13232, 7, 20)).associateBy { it.id }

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
     * cada monstruo, promediado por cuántos hay. 0 si no hiere a ninguno. Con [puesto] (lo que lleva), también lo que suma el conjunto de su
     * arma con esa munición (v1.349; [conjunto]): el Arco de Arquero orco con la Flecha de acero pega un 50 % más a distancia.
     */
    fun puntaje(t: Tipo, mapa: String, yo: Luchador, datos: DatosDelJuego, evitar: Set<Int> = emptySet(), puesto: List<EnMochila>? = null): Double {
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
        return if (peso <= 0) 0.0 else suma / peso * conjunto(t.id, yo, puesto, datos)
    }

    /**
     * Por cuánto multiplica el golpe la munición [id] con lo puesto (v1.349): el % a distancia de los conjuntos que completa (el Arco de Arquero
     * orco con la Flecha de acero, +50 %; el Arco de cazador con la Flecha de Caza, +20 %), sobre el que ya tiene sin ella. 1 si no completa
     * ninguno. Antes la app elegía la flecha solo por su ATQ y su elemento, y ninguno de esos arcos llegaba a rendir lo suyo.
     */
    fun conjunto(id: Int, yo: Luchador, puesto: List<EnMochila>?, datos: DatosDelJuego): Double {
        if (puesto == null || id !in datos.piezasDeConjuntos) return 1.0
        val lleva = puesto.filter { it.equipado }
        val sin = lleva.filter { it.puesto and RANURA.toLong() == 0L }
        fun dist(l: List<EnMochila>) = Conjuntos.efectos(l, datos, yo.clase).distPct
        val base = 100.0 + yo.efectos.distPct - dist(lleva) + dist(sin)
        return if (base <= 0) 1.0 else (base + dist(sin + deLaRanura(id)) - dist(sin)) / base
    }

    /** La munición [id] puesta en su ranura. */
    fun deLaRanura(id: Int) = EnMochila(-1, id, 10, 1, RANURA.toLong(), 0)

    /** Lo más que cuesta una munición barata: las caras solo si no hay otra o si completan un conjunto con lo puesto ([elegir]). */
    const val BARATA = 8

    /** Las cargas (lo que quiere comprar) que tiene que poder pagar para una cara que completa un conjunto (v1.349): la Flecha de Caza, 20 z. */
    const val CARGAS_DE_LA_CARA = 10

    /** Lo que se supone que quiere llevar de munición cuando todavía no se sabe cuánta gasta: unas dos horas de caza. */
    const val CARGA_TIPICA = 3000

    /** Con lo que lleva pegando menos que esta parte de la mejor, la app va a comprar la mejor (como en la revisión de la munición). */
    const val CAMBIA_POR_DEBAJO = 0.8

    /**
     * La munición que la app le pondría en [mapa] con el arma de [puesto] (v1.349), para medir un arma con la suya: la que más hiere con el
     * conjunto que hace ([puntaje]) de las que tendría de verdad (una barata de la tienda, una cara que hace conjunto si su [zeny] la paga de
     * sobra, con las cuentas de [elegir] y [CARGA_TIPICA], o una de la que lleva bastante). null si se queda con la de ahora: no usa munición,
     * ya lleva esa o la que lleva no pega menos que [CAMBIA_POR_DEBAJO] de la mejor.
     */
    fun laDelMapa(yo: Luchador, puesto: List<EnMochila>, mochila: List<EnMochila>, mapa: String, datos: DatosDelJuego, evitar: Set<Int> = emptySet(),
                  zeny: Long? = null): Tipo? {
        if (yo.armaTipo !in Luchador.CON_MUNICION) return null
        val fam = familia(yo.armaTipo) ?: return null
        val tienda = tienda(yo.armaTipo, datos)
        fun laTendria(t: Tipo): Boolean {
            if (quedan(mochila, setOf(t.id)) >= CARGA_TIPICA / 3) return true
            val precio = tienda?.items?.get(t.id)?.takeIf { it > 0 } ?: return false
            return precio <= BARATA || conjunto(t.id, yo, puesto, datos) > 1.0 && (zeny ?: 0L) / 3 / precio / CARGAS_DE_LA_CARA >= CARGA_TIPICA
        }
        fun puntos(t: Tipo) = puntaje(t, mapa, yo, datos, evitar, puesto)
        val (mejor, suyo) = fam.values.filter { laTendria(it) }.map { it to puntos(it) }.filter { it.second > 0 }.maxByOrNull { it.second } ?: return null
        val ahora = puesta(puesto, fam.keys)?.let { fam[it.itemId] }
        return mejor.takeIf { ahora == null || ahora.id != it.id && puntos(ahora) < suyo * CAMBIA_POR_DEBAJO }
    }

    data class Eleccion(val tipo: Tipo, val precio: Int, val puntaje: Double, val razon: String)

    /**
     * La munición que conviene comprar en [tienda] para [mapa]: la que más hiere entre las baratas (hasta 8 z; las caras
     * solo si no hay otra). Null si la tienda no vende la de su arma.
     * Con [presupuesto] y [objetivo] (cuántas quiere): la que más daño compra en total. Si alcanza para [objetivo] de
     * cualquiera, es la que más hiere; si no, una de 6 z que hiere 40 % más da menos tiros que tres de 2 z.
     * Con [puesto], cuenta el conjunto de su arma con cada munición ([conjunto], v1.349), y una cara que lo completa entra si el presupuesto
     * alcanza para [CARGAS_DE_LA_CARA] veces [objetivo].
     */
    fun elegir(tienda: Tienda, armaTipo: String, mapa: String, yo: Luchador, datos: DatosDelJuego, evitar: Set<Int> = emptySet(),
               presupuesto: Long? = null, objetivo: Int = 0, puesto: List<EnMochila>? = null): Eleccion? {
        val fam = familia(armaTipo) ?: return null
        val venta = fam.values.mapNotNull { t -> tienda.items[t.id]?.takeIf { it > 0 }?.let { p -> Triple(t, p, puntaje(t, mapa, yo, datos, evitar, puesto)) } }
            .filter { it.third > 0.0 }
        if (venta.isEmpty()) return null
        // La cara que completa un conjunto con su arma, si le sobra para pagarla (v1.349).
        fun vale(t: Triple<Tipo, Int, Double>) = presupuesto != null && objetivo > 0 && presupuesto / t.second / CARGAS_DE_LA_CARA >= objetivo &&
            conjunto(t.first.id, yo, puesto, datos) > 1.0
        val puntos = venta.filter { it.second <= BARATA || vale(it) }.ifEmpty { venta }
        val porDano = puntos.maxWith(compareBy<Triple<Tipo, Int, Double>>({ it.third }, { -it.second }))
        val mejor = if (presupuesto == null || objetivo <= 0) porDano
        else puntos.maxWith(compareBy<Triple<Tipo, Int, Double>>({ it.third * minOf(objetivo.toLong(), maxOf(0L, presupuesto) / it.second) }, { it.third }, { -it.second }))
        if (mejor !== porDano) return Eleccion(mejor.first, mejor.second, mejor.third,
            "con ${maxOf(0L, presupuesto ?: 0L)} z no alcanza para $objetivo de las que más hieren (${porDano.second} z): estas dan más tiros")
        val neutra = puntos.filter { it.first.elemento == 0 }.maxByOrNull { it.third }
        val razon = if (neutra != null && mejor.first.elemento != 0 && neutra.third > 0)
            "hiere ${"%.0f".format((mejor.third / neutra.third - 1) * 100)}% más que una neutra a los monstruos de aquí"
        else if (conjunto(mejor.first.id, yo, puesto, datos) > 1.0) "la que más hiere aquí: hace conjunto con su arma"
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

    /**
     * La munición que gasta cada uso de una habilidad (motor del juego: `requisitos.quantidadeMunicao`): 1 flecha el Disparo Doble, la
     * Lluvia de Flechas y el Ataque Musical, 5 balas la Secuencia Frenética, 10 el Desperado; la Explosión Total, según el nivel. 0 las
     * que no gastan munición (las trampas gastan Trampa, no flechas).
     */
    fun porUso(h: HabilidadOfensiva): Int = when (h.clave.ifBlank { CLAVE_POR_ID[h.id].orEmpty() }) {
        "AC_DOUBLE", "AC_SHOWER", "AC_CHARGEARROW", "BA_MUSICALSTRIKE", "DC_THROWARROW", "SN_SHARPSHOOTING", "CG_ARROWVULCAN",
        "GS_TRIPLEACTION", "GS_BULLSEYE", "GS_CRACKER", "GS_TRACKING", "GS_DISARM", "GS_PIERCINGSHOT", "GS_DUST", "GS_GROUNDDRIFT",
        "NJ_SYURIKEN", "NJ_KUNAI", "AS_VENOMKNIFE" -> 1
        "GS_RAPIDSHOWER", "GS_SPREADATTACK" -> 5
        "GS_DESPERADO" -> 10
        "GS_FULLBUSTER" -> listOf(2, 2, 4, 4, 6, 6, 8, 8, 10, 10).getOrElse(h.nivel.coerceAtLeast(1) - 1) { 10 }
        else -> 0
    }

    private val CLAVE_POR_ID = mapOf(
        46 to "AC_DOUBLE", 47 to "AC_SHOWER", 148 to "AC_CHARGEARROW", 316 to "BA_MUSICALSTRIKE", 324 to "DC_THROWARROW",
        382 to "SN_SHARPSHOOTING", 394 to "CG_ARROWVULCAN", 502 to "GS_TRIPLEACTION", 503 to "GS_BULLSEYE", 512 to "GS_TRACKING",
        513 to "GS_DISARM", 514 to "GS_PIERCINGSHOT", 515 to "GS_RAPIDSHOWER", 516 to "GS_DESPERADO", 518 to "GS_DUST",
        519 to "GS_FULLBUSTER", 520 to "GS_SPREADATTACK", 521 to "GS_GROUNDDRIFT", 523 to "NJ_SYURIKEN", 524 to "NJ_KUNAI",
        1004 to "AS_VENOMKNIFE",
    )

    /** Con instrumento o látigo el golpe normal no gasta flecha: solo las habilidades que la piden. */
    private val SIN_GASTO_BASICO = setOf("Musical", "Whip")

    /**
     * Tiros por hora en [r] con [armaTipo] (v1.304): por cada pelea, un tiro por golpe normal ([Pelea.basicos]; con instrumento o
     * látigo, ninguno) y lo que pide cada uso de la habilidad ([Pelea.usos] × [porUso]); por las peleas por hora (una de área mata a
     * varios: [Rendimiento.abatesPorPelea]). Antes eran los golpes normales que pedía cada monstruo SIN la habilidad por los monstruos
     * por hora CON ella: el Cazador mata con 1 o 2 Disparos Dobles lo que a golpe normal pedía 7, y la app contaba 6.325 flechas por hora
     * contra unas 1.000; el Bardo, 5.205 contra unos 1.100 Ataques Musicales.
     */
    fun tirosHora(r: Rendimiento?, armaTipo: String = "Bow"): Double {
        r ?: return 0.0
        if (r.peleas.isEmpty()) return 0.0
        val h = r.estrategia?.takeIf { it.usarHabilidades }?.habilidad
        val porUsoH = h?.let { porUso(it) } ?: 0
        val gastaBasico = armaTipo !in SIN_GASTO_BASICO
        val porPelea = r.peleas.sumOf { (if (gastaBasico) it.basicos else 0.0) + it.usos * porUsoH } / r.peleas.size
        return r.abatesHora / r.abatesPorPelea.coerceAtLeast(1.0) * (if (gastaBasico) max(1.0, porPelea) else porPelea)
    }
}
