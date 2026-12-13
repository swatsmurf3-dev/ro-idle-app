package roidle.nucleo

/**
 * Una runa de una pieza: las «opciones aleatorias» del juego (5 casillas por pieza en las listas de la mochila, en lo recogido y en
 * ZC_CHANGE_ITEM_OPTION; las vacías llegan con [id] 0 y no se guardan). [id]: el efecto (la tabla del cliente, la RDMOPT de rAthena);
 * [valor]; [rareza]: 0 Común … 3 Legendaria (el `param` del paquete, como lo lee el cliente en `renderRunasHTML`).
 */
data class Runa(val id: Int, val valor: Int, val rareza: Int)

/**
 * Las runas (v1.185; wiki «Runas» del 27-nov-2026): todo equipo que cae de monstruos nace con 1 a 4, el de tienda con ninguna. Cada
 * una tiene rareza (Común, Incomún, Rara, Legendaria) y, cuanto más rara, más bono (HP +10–30 en Común, +220–400 en Legendaria). La
 * app las lee, las muestra y las cuenta en lo que vale cada pieza, con las mismas unidades que [EquipoDeBuild.valor]: una pieza que
 * cayó con buenas runas le gana a la misma de tienda. Nunca las resortea (el Mestre das Runas cobra 2.000.000 de zeny por giro;
 * Angel: «que no gaste en runas»).
 */
object Runas {
    /** Los nombres de las rarezas, en el orden del `param` del paquete (el cliente: Comum, Incomum, Raro, Lendário). */
    val RAREZAS = listOf("Común", "Incomún", "Rara", "Legendaria")

    fun rareza(r: Int): String = RAREZAS[r.coerceIn(0, 3)]

    /**
     * Raras o Legendarias: la pieza se guarda si su clase (o la que sigue en su build) se la puede poner (la wiki: lo que se vende es el
     * equipo «con runas fracas»). v1.187: antes se guardaba aunque nadie de esa clase la usara (peso muerto: las runas no se pasan).
     */
    fun buenas(runas: List<Runa>?): Boolean = runas.orEmpty().any { it.rareza >= 2 }

    /**
     * Los nombres de los efectos (la tabla `ar` del cliente del juego, 28-nov-2026), en español los que la wiki dice que salen en las
     * runas y los de atributos; %d = valor. Los demás, como los escribe el cliente.
     */
    private val NOMBRES: Map<Int, String> = mapOf(
        1 to "HP máx. +%d", 2 to "SP máx. +%d", 3 to "STR +%d", 4 to "AGI +%d", 5 to "VIT +%d", 6 to "INT +%d", 7 to "DEX +%d", 8 to "LUK +%d",
        9 to "HP máx. +%d %", 10 to "SP máx. +%d %", 11 to "regeneración de HP +%d %", 12 to "recuperación de SP +%d %", 13 to "ATK +%d %",
        14 to "ATK mágico +%d %", 15 to "velocidad de ataque +%d", 16 to "velocidad de ataque +%d %", 17 to "ATK +%d", 18 to "precisión +%d",
        19 to "ATK mágico +%d", 20 to "DEF +%d", 21 to "DEF mágica +%d", 22 to "esquiva +%d", 23 to "esquiva perfecta +%d", 24 to "crítico +%d",
        25 to "menos daño neutro %d %", 26 to "menos daño de agua %d %", 27 to "menos daño de tierra %d %", 28 to "menos daño de fuego %d %",
        29 to "menos daño de viento %d %", 30 to "menos daño de veneno %d %", 31 to "menos daño sagrado %d %", 32 to "menos daño de sombra %d %",
        33 to "menos daño fantasma %d %", 34 to "menos daño maldito %d %", 35 to "menos daño de todo elemento %d %",
        147 to "más daño a monstruos normales %d %", 148 to "más daño a jefes %d %", 149 to "menos daño de monstruos normales %d %",
        150 to "menos daño de jefes %d %", 157 to "más daño a pequeños %d %", 158 to "más daño a medianos %d %", 159 to "más daño a grandes %d %",
        160 to "menos daño de pequeños %d %", 161 to "menos daño de medianos %d %", 162 to "menos daño de grandes %d %",
        163 to "sin castigo de tamaño del arma", 164 to "daño crítico +%d %", 165 to "menos daño crítico recibido %d %",
        166 to "daño físico a distancia +%d %", 167 to "menos daño físico a distancia %d %", 168 to "habilidades de curación +%d %",
        169 to "curación recibida +%d %", 170 to "conjuración −%d %", 171 to "espera tras lanzar −%d %", 172 to "costo de SP −%d %",
        185 to "indestructible en combate", 186 to "indestructible en combate",
    )

    fun texto(r: Runa): String = (NOMBRES[r.id] ?: "efecto ${r.id}: %d").replace("%d", r.valor.toString())

    /** «HP máx. +250 (Legendaria) · DEF +3 (Rara)». */
    fun lista(runas: List<Runa>?): String = runas.orEmpty().joinToString(" · ") { "${texto(it)} (${rareza(it.rareza)})" }

    /**
     * Cada efecto como el bono de los datos del juego (las claves de `DatosDelJuego.Objeto.bonus`: «hp», «for», «def»…) para sumarlo
     * donde se suman los bonos de la pieza. Los de «menos» (conjuración, costo de SP) van en negativo, como en los datos.
     */
    private val CLAVES = mapOf(1 to "hp", 2 to "sp", 3 to "for", 4 to "agi", 5 to "vit", 6 to "int", 7 to "des", 8 to "sor",
        9 to "hp%", 10 to "sp%", 11 to "hpreg%", 12 to "spreg%", 13 to "atk%", 14 to "matk%", 15 to "aspd", 16 to "aspd%", 17 to "atk",
        18 to "hit", 19 to "matk", 20 to "def", 21 to "mdef", 22 to "flee", 23 to "esquivaPerfeita", 24 to "crit", 25 to "neutro%",
        164 to "critDano%", 166 to "distancia%", 168 to "cura%", 170 to "conjuracao%", 171 to "posConjuracao%", 172 to "custoSp%")
    private val MENOS = setOf(170, 171, 172)

    private fun aporte(r: Runa) = if (r.id in MENOS) -r.valor else r.valor

    /**
     * Lo de las runas que el servidor no muestra en los números del personaje y el motor de la app suma aparte (v1.223): la
     * Recuperação de SP, el costo de SP, la conjuración, la espera tras lanzar, el daño crítico y a distancia y la curación. Lo demás
     * (ATK, DEF, HP, SP…) ya viene en los números del servidor; al probar otra pieza lo cambia [Proyeccion.conPieza]. Antes ninguna de
     * estas contaba: una Lendária de Recuperação de SP o de Custo de SP no cambiaba nada en el cálculo.
     */
    fun efectos(runas: List<Runa>?): Efectos {
        if (runas.isNullOrEmpty()) return Efectos.NADA
        val b = bonos(runas)
        fun v(k: String) = b[k] ?: 0
        return Efectos(regenSpPct = v("spreg%"), regenHpPct = v("hpreg%"), spUsoPct = v("custoSp%"), castPct = v("conjuracao%"),
            delayPct = v("posConjuracao%"), critDanoPct = v("critDano%"), distPct = v("distancia%"), curaPct = v("cura%"))
    }

    /** La conjuración y el costo de SP de las runas: hasta −30 % entre todas las puestas (el motor del juego; nota 1.0.11). */
    const val TOPE_PCT = 30
    fun conTope(e: Efectos): Efectos = if (e.castPct >= -TOPE_PCT && e.spUsoPct >= -TOPE_PCT) e
        else e.copy(castPct = e.castPct.coerceAtLeast(-TOPE_PCT), spUsoPct = e.spUsoPct.coerceAtLeast(-TOPE_PCT))

    /** Lo que suman las runas al bono [clave] (0 si ninguna lo da). */
    fun bono(runas: List<Runa>?, clave: String): Int = runas.orEmpty().sumOf { r -> if (CLAVES[r.id] == clave) aporte(r) else 0 }

    fun bonos(runas: List<Runa>?): Map<String, Int> {
        val m = HashMap<String, Int>()
        runas.orEmpty().forEach { r -> CLAVES[r.id]?.let { k -> m[k] = (m[k] ?: 0) + aporte(r) } }
        return m
    }

    /**
     * Lo que valen las runas de una pieza, en las unidades de [EquipoDeBuild.valor] (DEF 1 = 1). Los bonos que esa cuenta ya pesa,
     * con el mismo peso (una runa de DEF +2 vale lo que DEF +2 en la pieza); y los que no pesa, según cómo pega el personaje: ATK
     * mágico, conjuración, espera tras lanzar y costo de SP para el que caza con magia ([magia]); ATK %, daño crítico, velocidad y
     * (con arma a distancia, [distancia]) el daño a distancia para el que pega con el arma. La curación y la esquiva perfecta, para
     * todos. Una Legendaria de DEF (+10 a 15) vale como diez o más refinos: una pieza así no se cambia por otra refinada.
     */
    fun valor(runas: List<Runa>?, magia: Boolean = false, distancia: Boolean = false): Double {
        if (runas.isNullOrEmpty()) return 0.0
        val b = bonos(runas)
        fun v(k: String) = (b[k] ?: 0).toDouble()
        val comun = EquipoDeBuild.valorDeBonos(b) + v("cura%") * 0.1 + v("esquivaPerfeita") * 0.5
        return comun + if (magia) v("matk%") * 0.6 + v("matk") * 0.15 - v("conjuracao%") * 0.4 - v("posConjuracao%") * 0.3 - v("custoSp%") * 0.2
            else v("atk%") * 0.5 + v("critDano%") * 0.2 + v("aspd") + (if (distancia) v("distancia%") * 0.5 else 0.0) - v("custoSp%") * 0.1 -
                v("conjuracao%") * 0.05
    }

    /** Cómo pega la build (para [valor]): con magia (bastón o libro) y con arma a distancia, según las armas de su equipo. */
    fun perfil(build: Build?, datos: DatosDelJuego): Pair<Boolean, Boolean> {
        val tipos = build?.equipoCompleto.orEmpty().flatMap { f -> f.piezas.filter { it.ranura == RanuraDeBuild.ARMA }.flatMap { it.todas } }
            .mapNotNull { datos.objeto(it)?.equipo?.armaTipo }.toSet()
        return tipos.any { it in ArmaDeRecompensa.MAGIA } to tipos.any { it in Luchador.DISTANCIA }
    }

    /** El perfil de la build con lo que valen sus runas medido con el motor, si ya se midió ([PesosDeRunas]; v1.223). */
    fun perfilDe(build: Build?, datos: DatosDelJuego): PerfilDeRunas =
        perfil(build, datos).let { (magia, distancia) -> PerfilDeRunas(magia, distancia, PesosDeRunas.de(build?.id)) }

    /** La clave del bono de un efecto («spreg%» para la Recuperação de SP); null si la app no lo suma. */
    fun claveDe(id: Int): String? = CLAVES[id]

    /**
     * La clave con que se mide un bono que los datos del juego escriben de dos formas (v1.225): la recuperación de SP y de HP y el daño
     * crítico de las piezas y cartas («regenSp%», «regenHp%», «danoCritico%») son los de las runas («spreg%», «hpreg%», «critDano%»).
     */
    fun alias(clave: String): String = when (clave) {
        "regenSp%" -> "spreg%"
        "regenHp%" -> "hpreg%"
        "danoCritico%" -> "critDano%"
        else -> clave
    }

    /**
     * Lo que vale un punto de [clave] sin medir (v1.225), en las unidades de [EquipoDeBuild.valor] (DEF 1 = 1): los pesos fijos de [valor]
     * según cómo pega ([magia], [distancia]); los de [EquipoDeBuild.valorDeBonos] para lo demás. Una runa vale con estos pesos lo mismo que
     * con [valor] (lo comprueba RunasConMotorTest).
     */
    fun pesoFijo(clave: String, magia: Boolean, distancia: Boolean): Double = when (val k = alias(clave)) {
        "cura%" -> 0.1
        "esquivaPerfeita" -> 0.5
        "matk%" -> if (magia) 0.6 else 0.0
        "matk" -> if (magia) 0.15 else 0.0
        "posConjuracao%" -> if (magia) -0.3 else 0.0
        "conjuracao%" -> if (magia) -0.4 else -0.05
        "custoSp%" -> if (magia) -0.2 else -0.1
        "atk%" -> if (magia) 0.0 else 0.5
        "critDano%" -> if (magia) 0.0 else 0.2
        "aspd" -> if (magia) 0.0 else 1.0
        "distancia%" -> if (!magia && distancia) 0.5 else 0.0
        else -> EquipoDeBuild.valorDeBonos(mapOf(k to 1))
    }

    /**
     * Lo que valen las runas con los pesos de [perfil]: los medidos con el motor para ese personaje ([PesosDeRunas], v1.223); un efecto
     * que no se midió, con los fijos de siempre en puntos de su DEF ([PerfilDeRunas.peso], v1.225). Sin medir todavía, los fijos ([valor]).
     */
    fun valor(runas: List<Runa>?, perfil: PerfilDeRunas): Double {
        if (runas.isNullOrEmpty()) return 0.0
        if (perfil.pesos == null) return valor(runas, perfil.magia, perfil.distancia)
        return runas.sumOf { r -> CLAVES[r.id]?.let { aporte(r) * perfil.peso(it) } ?: 0.0 }
    }

    /** Las runas de las 5 casillas (índice, valor y rareza: `short, short, char`) de [r]; las vacías (índice 0) no se guardan. */
    fun leer(r: Lector): List<Runa> = List(5) {
        val id = r.u16().let { if (it >= 0x8000) it - 0x10000 else it }
        val v = r.u16().let { if (it >= 0x8000) it - 0x10000 else it }
        Runa(id, v, r.u8())
    }.filter { it.id > 0 }
}

/**
 * Cómo valora un personaje las runas y, desde la v1.225, los bonos de sus piezas y cartas ([EquipoDeBuild.valor]): si pega con magia o a
 * distancia y, si ya se midieron, lo que vale cada efecto y cada atributo ([PesosDeRunas]).
 */
data class PerfilDeRunas(val magia: Boolean = false, val distancia: Boolean = false, val pesos: Map<String, Double>? = null) {
    /**
     * Lo que vale para él un punto de DEF (v1.225): la unidad de [EquipoDeBuild.valor] con sus pesos. Sin medir, 1; medido, el de la Defesa:
     * lo de siempre para quien recibe los golpes y la cuarta parte para los demás ([PesosDeRunas.SIN_GOLPES]). La DEF de la pieza, su
     * refino, sus encajes y la preferencia de la build valen eso, como la runa de Defesa.
     */
    val unidad: Double get() = pesos?.get("def") ?: 1.0

    /** Lo que vale un punto de [clave]: el medido o, sin medir, el fijo ([Runas.pesoFijo]) en puntos de su DEF ([unidad]). */
    fun peso(clave: String): Double = Runas.alias(clave).let { k -> pesos?.get(k) ?: (Runas.pesoFijo(k, magia, distancia) * unidad) }
}

/**
 * Lo que vale cada efecto de runa para un personaje, medido con el motor de la app (v1.223; FARMEO_DE_EQUIPO, sección 9.3): cuánto
 * sube su EXP por hora, en su mapa y con sus habilidades y su SP, una Lendária de cada efecto (el valor del medio de la wiki). Un 1 % de
 * EXP por hora vale 1, como un punto de DEF en [EquipoDeBuild.valor]. La Defesa, la Esquiva y el HP casi no cambian la EXP: valen lo de
 * siempre para quien recibe los golpes (el tanque, o el que caza solo) y la cuarta parte para los demás. Antes los pesos eran fijos y
 * ponían la Defesa primero: una Lendária de Defesa valía 12 y una de Recuperação de SP, 2,5; para KnightSkuner el motor dice que la de
 * Defesa no le sube nada y la de SP, un 5 %. Así la app se podía quedar con la copia equivocada y vender la buena.
 */
object PesosDeRunas {
    /** Las que se prueban: una Lendária de cada efecto que sale en el juego (los 13 de su motor), con el valor del medio de la wiki. */
    val PRUEBA = listOf(Runa(1, 310, 3), Runa(2, 80, 3), Runa(17, 16, 3), Runa(20, 12, 3), Runa(18, 12, 3), Runa(22, 12, 3), Runa(24, 8, 3),
        Runa(14, 9, 3), Runa(12, 50, 3), Runa(10, 11, 3), Runa(172, 9, 3), Runa(170, 9, 3), Runa(16, 4, 3))
    /** Las que protegen: casi no cambian la EXP, pero bajan el riesgo de quien recibe los golpes. */
    val DEFENSIVAS = setOf("def", "flee", "hp", "mdef")
    /** Lo que vale la defensa para quien no recibe los golpes (en el grupo, detrás del tanque). */
    const val SIN_GOLPES = 0.25
    /** Los atributos (v1.225): lo que vale un punto de cada uno para las piezas y cartas que los dan ([EquipoDeBuild.valor]), medido como las runas. */
    val ATRIBUTOS = listOf("for", "agi", "vit", "int", "des", "sor")
    /**
     * Con cuántos puntos de más se mide cada atributo: el promedio de lo que da un punto con cada uno. El motor cuenta los golpes enteros
     * para matar (y el SP de a tics), así que con una sola medida el resultado salta: al Caballero de nivel 50 de la prueba, +5 de FUE no le
     * quitan ningún golpe (0 por punto) y +10 le quitan uno (0,75 por punto). Con el promedio, lo que vale un punto mientras sube de nivel y
     * los escalones se mueven (0,52).
     */
    val PUNTOS = listOf(5, 10, 20, 30)
    /**
     * Lo que protege cada atributo, como la defensa ([defensa]): la VIT da HP y defensa (1 por punto, lo de siempre); la AGI, esquiva (0,3
     * por punto, como la esquiva). Para quien recibe los golpes, al menos eso; para los demás, la cuarta parte.
     */
    private val PROTEGE = mapOf("vit" to 1.0, "agi" to 0.3)
    /** Con lo mismo puesto y en el mismo mapa, se vuelve a medir cada media hora (el motor aprende de lo medido cazando). */
    const val VIGENCIA_MS = 30 * 60_000L

    private val porBuild = java.util.concurrent.ConcurrentHashMap<String, Map<String, Double>>()
    private val porNombre = java.util.concurrent.ConcurrentHashMap<String, Triple<String, Long, Map<String, Double>>>()

    /** Los últimos pesos medidos para [build] (dos con la misma build comparten los del último que se midió). */
    fun de(build: String?): Map<String, Double>? = build?.let { porBuild[it] }
    fun guardar(build: String?, pesos: Map<String, Double>) { if (build != null) porBuild[build] = pesos }
    fun olvidar() { porBuild.clear(); porNombre.clear() }
    /** Los últimos pesos medidos de cada uno (para la pantalla). */
    fun medidos(): Map<String, Map<String, Double>> = porNombre.entries.associate { it.key to it.value.third }.toSortedMap()

    /** Lo de siempre de una clave que protege, según quién recibe los golpes. */
    private fun defensa(clave: String, recibeGolpes: Boolean) = EquipoDeBuild.valorDeBonos(mapOf(clave to 1)) * (if (recibeGolpes) 1.0 else SIN_GOLPES)

    /** Lo que protege el atributo [clave] ([PROTEGE]), según quién recibe los golpes. */
    private fun protege(clave: String, recibeGolpes: Boolean) = (PROTEGE[clave] ?: 0.0) * (if (recibeGolpes) 1.0 else SIN_GOLPES)

    /**
     * El que solo apoya: el motor no mide sus curas ni sus bendiciones (en el grupo no pega). Pesos fijos que suben lo que le sostiene el SP
     * (estimados: Recuperação de SP, SP, Custo de SP y Conjuração, para curar más y más rápido). Los atributos (v1.225), con las mismas
     * cuentas: un punto de INT es un 1 % más de SP (0,4, como el SP %), de su recuperación (0,1) y de lo que cura (0,1); uno de DEX, un
     * 0,7 % menos de conjuración (0,25); la FUE y la SOR casi nada; la VIT y la AGI, lo que protegen ([PROTEGE]). Antes cada atributo valía
     * 1, como un punto de DEF: al Sacerdote de apoyo le valía más el Rosario (SOR +2 y DEF mágica +5) que el Cinturón [1] con la Carta
     * Espora (VIT +2) que pone su build.
     */
    fun deApoyo(magia: Boolean, recibeGolpes: Boolean): Map<String, Double> = mapOf(
        "spreg%" to 0.1, "sp" to 0.05, "sp%" to 0.4, "custoSp%" to -0.4, "conjuracao%" to -0.4, "matk%" to (if (magia) 0.6 else 0.1),
        "atk" to 0.05, "hit" to 0.05, "crit" to 0.05, "aspd%" to 0.1,
        "int" to 0.6, "des" to 0.25, "for" to 0.05, "sor" to 0.05, "vit" to protege("vit", recibeGolpes), "agi" to protege("agi", recibeGolpes)) +
        DEFENSIVAS.associateWith { defensa(it, recibeGolpes) }

    /**
     * Mide los pesos de [yo] en [mapa] (null si el motor no da EXP ahí): por cada runa de [PRUEBA], lo que sube su EXP por hora (en %)
     * dividido por lo que suma la runa. En el grupo, entre los [atacantes]: lo que mata él es su parte de lo que mata el grupo (cazando
     * solo, una Lendária de Recuperação de SP le sube a KnightSkuner un 20 %; al grupo de cuatro, un 5 %). Lo que protege, al menos lo de
     * siempre ([defensa]). Nunca negativo. Y cada atributo (v1.225; [ATRIBUTOS]): el promedio con cada cantidad de [PUNTOS] de más, con lo
     * que sale de ellos ([Proyeccion.conAtributos]); la VIT y la AGI, al menos lo que protegen ([PROTEGE]).
     */
    fun medir(yo: Luchador, mapa: String, datos: DatosDelJuego, cat: Catalogo?, evitar: Set<Int>, pocion: Pocion, calibracion: Double,
              habilidades: List<HabilidadOfensiva>?, spMax: Int, recibeGolpes: Boolean, atacantes: Int = 1): Map<String, Double>? {
        val base = MotorDeCaza.rendimiento(mapa, yo, datos, cat, evitar, pocion, calibracion, null, habilidades, spMax)?.expHora ?: return null
        if (base <= 0) return null
        val out = HashMap<String, Double>()
        fun porPunto(con: Luchador, puntos: Int): Double? {
            val exp = MotorDeCaza.rendimiento(mapa, con, datos, cat, evitar, pocion, calibracion, null, habilidades, spMax)?.expHora ?: return null
            return kotlin.math.max(0.0, (exp / base - 1) * 100) / atacantes.coerceAtLeast(1) / puntos
        }
        for (r in PRUEBA) {
            val k = Runas.claveDe(r.id) ?: continue
            val aporte = Runas.bono(listOf(r), k).takeIf { it != 0 } ?: continue
            val p = porPunto(Proyeccion.conRunas(yo, listOf(r), datos), aporte) ?: continue
            out[k] = if (k in DEFENSIVAS) kotlin.math.max(p, defensa(k, recibeGolpes)) else p
        }
        for (k in ATRIBUTOS) {
            val p = PUNTOS.mapNotNull { n -> porPunto(Proyeccion.conAtributos(yo, Atributos.de(k, n), spMax), n) }.takeIf { it.isNotEmpty() }?.average() ?: continue
            out[k] = kotlin.math.max(p, protege(k, recibeGolpes))
        }
        return out
    }

    /** [medir] para [nombre], guardado mientras no cambie [clave] (lo puesto, el mapa, el SP…) y por [VIGENCIA_MS]. */
    fun medirGuardado(nombre: String, clave: String, ahora: Long = System.currentTimeMillis(), medir: () -> Map<String, Double>?): Map<String, Double>? {
        porNombre[nombre]?.takeIf { it.first == clave && ahora - it.second < VIGENCIA_MS }?.let { return it.third }
        val p = medir() ?: return porNombre[nombre]?.third
        porNombre[nombre] = Triple(clave, ahora, p)
        return p
    }

    /**
     * «DEX 1,20 · AGI 0,45 · VIT 0,25 …»: lo que vale un punto de cada atributo (v1.225), del que más al que menos; los que no valen nada
     * no se nombran.
     */
    fun textoAtributos(pesos: Map<String, Double>): String = ATRIBUTOS.mapNotNull { k -> pesos[k]?.takeIf { it >= 0.005 }?.let { k to it } }
        .sortedByDescending { it.second }.joinToString(" · ") { (k, v) -> "${EquipoDeBuild.nombreDeBono(k)} ${"%.2f".format(v)}" }

    /** «Recuperação de SP +50 %: 5,0 · SP máx. +80: 3,3 …»: lo que vale cada Lendária de prueba, de la que más a la que menos. */
    fun texto(pesos: Map<String, Double>): String = PRUEBA.mapNotNull { r ->
        val k = Runas.claveDe(r.id) ?: return@mapNotNull null
        val v = Runas.bono(listOf(r), k) * (pesos[k] ?: return@mapNotNull null)
        Triple(Runas.texto(r), v, k)
    }.filter { it.second >= 0.05 }.sortedByDescending { it.second }.joinToString(" · ") { "${it.first}: ${"%.1f".format(it.second)}" }
}
