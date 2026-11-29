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

    /** Las runas de las 5 casillas (índice, valor y rareza: `short, short, char`) de [r]; las vacías (índice 0) no se guardan. */
    fun leer(r: Lector): List<Runa> = List(5) {
        val id = r.u16().let { if (it >= 0x8000) it - 0x10000 else it }
        val v = r.u16().let { if (it >= 0x8000) it - 0x10000 else it }
        Runa(id, v, r.u8())
    }.filter { it.id > 0 }
}
