package roidle.nucleo

/**
 * Los objetos que dan EXP (v1.264): la app los usa sola donde más EXP dan. Antes quedaban en la mochila hasta que los usaras tú, y si los
 * usabas en cualquier mapa el bono corría donde rendía menos.
 *
 * - **Manual de experiencia** (+50 % de EXP de base, 6 h) y **Manual de experiencia de clase** (+50 % de EXP de clase, 6 h). Usar otro con el
 *   bono puesto alarga el tiempo; el reloj solo corre en el juego y fuera de la ciudad.
 * - **Bonificación de EXP (1 hora)**: el mismo bono de los dos manuales (no se suma con ellos: alarga el que haya), una hora.
 * - Las **comidas de Halloween** (Pay de Calabaza, Pastel de Calabaza, Dulce de calabaza, Galleta de Murciélago): +20 % de EXP de base por
 *   30 min, una a la vez.
 * - La **Galleta de jengibre** de la Navidad (v1.293, Angel: «Sí, haz la Galleta»): +20 % de EXP de base por 30 min, una a la vez (la
 *   segunda se rechaza sin gastarse), y solo hasta el 10-ene ([GALLETA_HASTA_MS]). Llega 1 por día con el Contrato del día y la Tienda de
 *   Campanas vende 3 por día; el bot del juego no la come y su tiempo corre aunque no estés cazando, por eso se come donde más EXP da.
 *   En la mochila el juego en español la llama «Galleta bien horneada», como la galleta común (538): se reconoce por su número.
 * - **Bonificación de Daño (1 hora)**: +5 % del daño a los monstruos (más derrotas, más EXP), junto con los de EXP.
 * - Los paquetes que traen los dos manuales (de entrenamiento, de subida de nivel, completo de farmeo): se abren solo cuando toca un manual y
 *   no hay ninguno suelto.
 *
 * Dónde ([Lugar]): adentro de la Plaza de EXP (ahí va primero la Bonificación de 1 hora, que dura lo que la visita) o cazando en el mapa
 * que más EXP le da (lo elige el autopiloto; ahí va primero el manual de 6 h). La EXP de base no se pide en el tope («EXP base siguiente»
 * 0), ni la de clase en el nivel de clase máximo (esperando el cambio de clase): ahí el manual no sumaría nada.
 *
 * Los bonos que se suman con estos (el evento de EXP del servidor, el de votos, el de Twitch, el del Cofre de la ciudad) no frenan nada.
 */
object BonoDeExp {
    const val MANUAL = 9000100
    const val MANUAL_CLASE = 9000101
    const val BONO_HORA = 9000173
    const val BONO_DANO = 9000175
    val COMIDAS = listOf(12192, 11550, 22841, 11605)
    /** La Galleta de jengibre de la Navidad (v1.293). */
    const val GALLETA = 12232
    /** Los paquetes que traen los dos manuales, en el orden en que se abren (el de entrenamiento no trae pociones). */
    val PAQUETES = listOf(9000110, 9000108, 9000109)

    /** Los iconos del bono de EXP de base de los manuales (PERIOD_PLUSEXP y sus variantes). El del evento de EXP (CASH_PLUSEXP) no: se suma. */
    val ESTADOS_BASE = setOf(923, 1085, 939, 984)
    /** Los del bono de EXP de clase (CASH_PLUSONLYJOBEXP y sus variantes). */
    val ESTADOS_CLASE = setOf(312, 924, 940, 985, 636)
    /** «Comida de Halloween» (+20 % de EXP de base). */
    const val ESTADO_COMIDA = 1913
    /** «Bonificación de Daño» (+5 % del daño a los monstruos). */
    const val ESTADO_DANO = 1919
    /** «Galleta de jengibre» (+20 % de EXP de base; el 1935 del cliente). */
    const val ESTADO_GALLETA = 1935
    /** Hasta cuándo se come la Galleta: el 10-ene-2027 a la medianoche de Brasilia, como el canje de la Navidad. */
    const val GALLETA_HASTA_MS = NatalDeLutie.CANJE_HASTA_MS

    // Los demás iconos de los bonos de EXP de base (v1.296; el cliente del juego, los que guarda su «Análise de caçada» y la descripción
    // de cada icono): el VIP (+30 % de base y de clase, wiki «VIP e Loja»), el Cartão de EXP del voto (+25 % de base y de clase por 2 h,
    // wiki «Eventos»), el de la Twitch (+10 % de base y de clase), el del Cofre de la ciudad (+5 % a +50 % de base, un icono por bono), el
    // evento de EXP del servidor (CASH_PLUSEXP: sin el %) y la bendición de ver una live oficial (sin el %).
    /** «VIP» (+30 % de EXP de base y de clase). */
    const val ESTADO_VIP = 1902
    const val VIP_PCT = 30
    /** «Bônus de EXP por votos» (+25 %). */
    const val ESTADO_VOTO = 1916
    /** «Bônus de EXP da Twitch» (+10 %). */
    const val ESTADO_TWITCH = 1920
    /** El evento de EXP del servidor (CASH_PLUSEXP): el juego no dice cuánto da. */
    const val ESTADO_EVENTO = 250
    /** «Viewer Blessing»: la bendición por ver una live oficial (la de EXP, sin el %). */
    const val ESTADO_LIVE = 1923
    /** Los iconos del Cofre de la ciudad por su bono de EXP de base en %. */
    val ESTADOS_COFRE = mapOf(5 to 1924, 10 to 1925, 15 to 1926, 20 to 1927, 25 to 1928, 30 to 1929, 35 to 1930, 40 to 1931, 50 to 1932)
    /** Lo más que suman los bonos de EXP (wiki «Cofre da Cidade»: el tope corta solo la parte del Cofre). */
    const val TOPE_PCT = 150

    /**
     * Lo que queda de la EXP de base que se gana con los bonos [activos] (sus iconos) sin los temporales (v1.296), para lo que la app aprende
     * de cada mapa ([MemoriaDeMapas.Medida.EXP]): el manual (+50 %), la comida de Halloween y la Galleta (+20 % cada una), el Cartão del voto
     * (+25 %), la Twitch (+10 %) y el Cofre (lo que deja el tope de +150 %). Los bonos de EXP del juego se suman: con el VIP (+30 %, que sí
     * se queda: dura el mes) y el manual, 130 / 180. Null si hay uno que no se sabe cuánto da (el evento de EXP del servidor, la live): esa EXP
     * no sirve para medir. Antes la EXP medida traía los bonos: el mapa donde se usó el manual quedaba un 50 % mejor por horas, y el
     * autopiloto lo seguía eligiendo.
     */
    fun sinTemporales(activos: Set<Int>): Double? {
        if (ESTADO_EVENTO in activos || ESTADO_LIVE in activos) return null
        val fijo = if (ESTADO_VIP in activos) VIP_PCT else 0
        var temporal = 0
        if (activos.any { it in ESTADOS_BASE }) temporal += 50
        if (ESTADO_COMIDA in activos) temporal += 20
        if (ESTADO_GALLETA in activos) temporal += 20
        if (ESTADO_VOTO in activos) temporal += 25
        if (ESTADO_TWITCH in activos) temporal += 10
        val cofre = ESTADOS_COFRE.filterValues { it in activos }.keys.maxOrNull() ?: 0
        temporal += cofre.coerceAtMost((TOPE_PCT - fijo - temporal).coerceAtLeast(0))
        return (100.0 + fijo) / (100.0 + fijo + temporal)
    }

    /** Tras usar uno, cuánto se espera a ver su bono puesto. */
    const val CONFIRMAR_MS = 15_000L
    /** Si no se vio el bono, cuánto no se intenta otra vez ese objeto. */
    const val PAUSA_MS = 30 * 60_000L
    /** La segunda vez seguida sin ver el bono de un objeto (p. ej. una comida fuera de su evento), ese objeto se deja esto. */
    const val PAUSA_LARGA_MS = 6 * 60 * 60_000L

    /** Donde más EXP da: adentro de la Plaza de EXP, o cazando en el mapa que más EXP le da (el que eligió el autopiloto). */
    enum class Lugar { PLAZA, MAPA }

    /** Los nombres como en el juego en español. */
    val NOMBRES = mapOf(MANUAL to "Manual de experiencia", MANUAL_CLASE to "Manual de experiencia de clase", BONO_HORA to "Bonificación de EXP (1 hora)",
        BONO_DANO to "Bonificación de Daño (1 hora)", 12192 to "Pay de Calabaza", 11550 to "Pastel de Calabaza", 22841 to "Dulce de calabaza",
        11605 to "Galleta de Murciélago", GALLETA to "Galleta de jengibre", 9000110 to "Paquete de entrenamiento", 9000108 to "Paquete de subida de nivel", 9000109 to "Paquete completo de farmeo")

    fun nombre(item: Int): String = NOMBRES[item] ?: "objeto $item"

    /** La EXP de base todavía sube: «EXP base siguiente» del servidor mayor que 0 (0 = en el tope); sin el dato, por debajo del nivel 99. */
    fun baseSirve(siguiente: Long?, nivel: Int?): Boolean = siguiente?.let { it > 0 } ?: ((nivel ?: 0) in 1 until 99)

    /** La EXP de clase todavía sube: «EXP de clase siguiente» mayor que 0 (0 = nivel de clase máximo, esperando el cambio); sin el dato, no. */
    fun claseSirve(siguiente: Long?): Boolean = siguiente?.let { it > 0 } ?: false

    /** Los estados que pone [item]: con uno de ellos (que no estaba antes) quedó puesto. */
    fun estadosDe(item: Int): Set<Int> = when (item) {
        MANUAL -> ESTADOS_BASE
        MANUAL_CLASE -> ESTADOS_CLASE
        BONO_HORA -> ESTADOS_BASE + ESTADOS_CLASE
        BONO_DANO -> setOf(ESTADO_DANO)
        in COMIDAS -> setOf(ESTADO_COMIDA)
        GALLETA -> setOf(ESTADO_GALLETA)
        else -> emptySet()
    }

    /** Lo que da [item], en palabras. */
    fun efecto(item: Int): String = when (item) {
        MANUAL -> "+50 % de EXP de base por 6 h"
        MANUAL_CLASE -> "+50 % de EXP de clase por 6 h"
        BONO_HORA -> "+50 % de EXP de base y de clase por 1 h"
        BONO_DANO -> "+5 % de daño a los monstruos por 1 h"
        in COMIDAS, GALLETA -> "+20 % de EXP de base por 30 min"
        else -> "trae los dos manuales de experiencia"
    }

    private fun suelto(bolsa: List<EnMochila>, item: Int): EnMochila? = bolsa.firstOrNull { it.itemId == item && it.cantidad > 0 && it.puesto == 0L }

    /**
     * Lo que conviene usar ahora en [lugar] (null = no está donde más EXP da: nada), el primero que falte con uno en la mochila: el bono de
     * EXP de base (en la plaza la Bonificación de 1 hora, en el mapa el manual de 6 h; si no hay manual suelto, se abre un paquete), el de
     * clase, la comida de Halloween, la Galleta de jengibre (hasta el [GALLETA_HASTA_MS]) y la Bonificación de Daño. [baseSirve] /
     * [claseSirve]: la EXP de base o de clase todavía sube. [pausados]: los objetos que no se intentan ahora (no se vio su bono).
     */
    fun queUsar(bolsa: List<EnMochila>, activos: Set<Int>, lugar: Lugar?, baseSirve: Boolean, claseSirve: Boolean, pausados: Set<Int> = emptySet(),
                ahora: Long = System.currentTimeMillis()): EnMochila? {
        lugar ?: return null
        if (!baseSirve && !claseSirve) return null
        fun uno(id: Int) = if (id in pausados) null else suelto(bolsa, id)
        fun paquete() = PAQUETES.firstNotNullOfOrNull { uno(it) }
        val baseFalta = baseSirve && activos.none { it in ESTADOS_BASE }
        val claseFalta = claseSirve && activos.none { it in ESTADOS_CLASE }
        if (baseFalta) {
            val orden = if (lugar == Lugar.PLAZA) listOf(BONO_HORA, MANUAL) else listOf(MANUAL, BONO_HORA)
            orden.firstNotNullOfOrNull { uno(it) }?.let { return it }
            // Sin uno suelto (ni pausado: si se pausó, el paquete no lo arregla), se abre un paquete que trae los dos manuales.
            if (MANUAL !in pausados && suelto(bolsa, MANUAL) == null) paquete()?.let { return it }
        }
        if (claseFalta) {
            uno(MANUAL_CLASE)?.let { return it }
            if (MANUAL_CLASE !in pausados && suelto(bolsa, MANUAL_CLASE) == null) paquete()?.let { return it }
        }
        if (baseSirve && ESTADO_COMIDA !in activos) COMIDAS.firstNotNullOfOrNull { uno(it) }?.let { return it }
        if (baseSirve && ESTADO_GALLETA !in activos && ahora < GALLETA_HASTA_MS) uno(GALLETA)?.let { return it }
        if (ESTADO_DANO !in activos) uno(BONO_DANO)?.let { return it }
        return null
    }

    /**
     * Le conviene cazar donde más EXP da (v1.264, para el autopiloto): tiene un bono de EXP puesto que todavía suma, o un objeto de EXP
     * (o un paquete con los manuales) que usaría ahí. La Bonificación de Daño sola no cuenta.
     */
    fun quiereMasExp(bolsa: List<EnMochila>, activos: Set<Int>, baseSirve: Boolean, claseSirve: Boolean, ahora: Long = System.currentTimeMillis()): Boolean {
        if (baseSirve && (activos.any { it in ESTADOS_BASE } || ESTADO_COMIDA in activos || ESTADO_GALLETA in activos)) return true
        if (claseSirve && activos.any { it in ESTADOS_CLASE }) return true
        val o = queUsar(bolsa, activos, Lugar.MAPA, baseSirve, claseSirve, ahora = ahora) ?: return false
        return o.itemId != BONO_DANO
    }

    /**
     * Lo que vale un mapa para elegirlo (v1.264): lo de siempre es el zeny más la décima parte de la EXP (con la [jornada] y el [farmeo] de
     * la build, en EXP); [porExp] (alguien del grupo tiene un bono de EXP para aprovechar: [quiereMasExp]), la EXP con la Jornada, y el
     * zeny solo para desempatar. Así el autopiloto lleva al mapa que más EXP da, y ahí se usan.
     */
    fun valorDelMapa(zenyHora: Double, expHora: Double, jornada: Double, farmeo: Double, porExp: Boolean): Double =
        if (porExp) expHora + jornada + zenyHora * 0.01 else zenyHora + (expHora + jornada + farmeo) * 0.1

    /**
     * Con el plan a largo plazo (v1.272; [PlanALargoPlazo]): el zeny vale [expPorZeny] EXP, lo que adelanta la ruta al 99 lo que se compra
     * con él ([PlanALargoPlazo.Precio.expPorZeny]), y nunca menos que para desempatar. En EXP: la del mapa, la Jornada, el farmeo de la build
     * y el zeny a ese precio. Sin plan (null: nivel 99, sin ruta o sin datos) o con [porExp], lo de siempre.
     */
    fun valorDelMapa(zenyHora: Double, expHora: Double, jornada: Double, farmeo: Double, porExp: Boolean, expPorZeny: Double?): Double =
        if (porExp || expPorZeny == null || !expPorZeny.isFinite()) valorDelMapa(zenyHora, expHora, jornada, farmeo, porExp)
        else expHora + jornada + farmeo + zenyHora * expPorZeny.coerceAtLeast(PlanALargoPlazo.EXP_POR_ZENY_MIN)

    private fun cuantos(bolsa: List<EnMochila>, item: Int) = bolsa.filter { it.itemId == item }.sumOf { it.cantidad }

    /**
     * El uso en una sesión, tic a tic (la sesión lo llama cazando, con la conexión estable). Usa uno y espera a ver su bono puesto (un
     * paquete: que se abra); si en [CONFIRMAR_MS] no aparece, ese objeto no se intenta en [PAUSA_MS] (la segunda vez seguida,
     * [PAUSA_LARGA_MS]): así no se gastan todos seguidos.
     */
    class Uso {
        /** El que se usó y espera su bono (null = ninguno), cuándo, cuántos había y los estados de antes. */
        private var esperando: Int? = null
        private var usadoEn = 0L
        private var antes = 0
        private var activosAntes: Set<Int> = emptySet()
        /** Hasta cuándo no se intenta cada objeto, y cuántas veces seguidas no se vio su bono. */
        private val pausas = HashMap<Int, Long>()
        private val fallos = HashMap<Int, Int>()
        /** Los que pusieron su bono (o los paquetes abiertos) desde que se abrió la sesión. */
        var usados = 0
            private set

        fun tic(ahora: Long, lugar: Lugar?, donde: String, baseSirve: Boolean, claseSirve: Boolean, bolsa: List<EnMochila>, activos: Set<Int>,
                usar: (EnMochila) -> Boolean, linea: (String) -> Unit): Boolean {
            val e = esperando
            if (e != null) {
                val paquete = e in PAQUETES
                val puesto = if (paquete) cuantos(bolsa, e) < antes else activos.any { it in estadosDe(e) && it !in activosAntes }
                when {
                    puesto -> {
                        esperando = null; usados++; fallos -= e
                        linea(if (paquete) "${nombre(e)}: abierto; uso sus manuales donde más EXP dan." else "${nombre(e)}: bono puesto (${efecto(e)}).")
                    }
                    ahora - usadoEn > CONFIRMAR_MS -> {
                        esperando = null
                        val n = (fallos[e] ?: 0) + 1
                        fallos[e] = n
                        val pausa = if (n >= 2) PAUSA_LARGA_MS else PAUSA_MS
                        pausas[e] = ahora + pausa
                        val cuando = if (n >= 2) "en 6 h" else "en 30 min"
                        linea(when {
                            paquete -> "${nombre(e)}: el juego no lo abrió; lo intento otra vez $cuando."
                            cuantos(bolsa, e) < antes -> "${nombre(e)}: se gastó y no vi su bono; no uso otro $cuando."
                            else -> "${nombre(e)}: el juego no lo usó; lo intento otra vez $cuando."
                        })
                    }
                }
                return false
            }
            val pausados = pausas.filterValues { it > ahora }.keys
            val o = queUsar(bolsa, activos, lugar, baseSirve, claseSirve, pausados, ahora) ?: return false
            if (!usar(o)) return false
            esperando = o.itemId; usadoEn = ahora; antes = cuantos(bolsa, o.itemId); activosAntes = activos.toSet()
            val quedan = if (antes - 1 <= 0) "era el único" else "me quedan ${antes - 1}"
            linea(if (o.itemId in PAQUETES) "${nombre(o.itemId)}: lo abro para sacar los manuales de experiencia (los uso $donde)."
                else "${nombre(o.itemId)}: lo uso $donde (${efecto(o.itemId)}; $quedan).")
            return true
        }
    }
}
