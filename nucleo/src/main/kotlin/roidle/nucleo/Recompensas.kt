package roidle.nucleo

/**
 * El arma de recompensa que conviene a la build (cursos del Eden y misiones de arma, que dejan elegir entre varias). La mayoría
 * de las armas del Eden no vienen en el catálogo de la app, pero su nombre dice el tipo («Guitarra I do Grupo Éden», «Dicionário I
 * do Grupo Éden», «Revólver Valhalla Iniciante»).
 */
object ArmaDeRecompensa {
    /** Primera palabra (portugués o español, sin acentos) → tipo de arma como en los datos del juego. El orden importa. */
    private val PALABRAS = listOf(
        "lanca granadas" to "Grenade", "lanza granadas" to "Grenade", "granada" to "Grenade",
        "adaga" to "Dagger", "daga" to "Dagger", "faca" to "Dagger", "cuchillo" to "Dagger", "punhal" to "Dagger",
        "sabre" to "1hSword", "espada" to "1hSword", "montante" to "2hSword", "katana" to "2hSword",
        "lanca" to "1hSpear", "lanza" to "1hSpear", "pique" to "2hSpear", "alabarda" to "2hSpear",
        "machado" to "1hAxe", "hacha" to "1hAxe",
        "maca" to "Mace", "maza" to "Mace", "martelo" to "Mace", "martillo" to "Mace",
        "cajado" to "Staff", "baston" to "Staff", "basto" to "Staff", "vara" to "Staff", "varinha" to "Staff", "cetro" to "Staff",
        "arco" to "Bow",
        "garra" to "Knuckle", "soqueira" to "Knuckle", "punho" to "Knuckle", "nudillo" to "Knuckle",
        "guitarra" to "Musical", "violao" to "Musical", "alaude" to "Musical", "lira" to "Musical", "violin" to "Musical", "laud" to "Musical", "instrumento" to "Musical",
        "chicote" to "Whip", "latigo" to "Whip",
        "dicionario" to "Book", "diccionario" to "Book", "livro" to "Book", "libro" to "Book",
        "katar" to "Katar",
        "revolver" to "Revolver", "pistola" to "Revolver",
        "rifle" to "Rifle",
        "metralhadora" to "Gatling", "ametralladora" to "Gatling", "gatling" to "Gatling",
        "espingarda" to "Shotgun", "escopeta" to "Shotgun",
        "huuma" to "Huuma", "fuuma" to "Huuma", "shuriken" to "Huuma",
    )

    /** El tipo de arma por su nombre (null si no se reconoce). «De duas mãos» / «de dos manos» lo hace de dos manos. */
    fun tipoPorNombre(nombre: String): String? {
        val n = sinAcentos(nombre).replace(Regex("[^a-z0-9]+"), " ").trim()
        val base = PALABRAS.firstOrNull { (p, _) -> n == p || n.startsWith("$p ") }?.second ?: return null
        val dos = "duas maos" in n || "dos manos" in n
        return if (dos && base.startsWith("1h")) "2h" + base.drop(2) else base
    }

    /** El tipo de [id] (del catálogo si lo trae; si no, por su nombre). */
    fun tipo(id: Int, nombre: String, datos: DatosDelJuego): String? =
        datos.objeto(id)?.equipo?.armaTipo?.takeIf { it.isNotBlank() } ?: tipoPorNombre(nombre)

    /** La familia de un tipo: espada, lanza, hacha y bastón de una o dos manos son la misma. */
    private fun familia(t: String) = t.removePrefix("1h").removePrefix("2h")

    /**
     * Cuál elegir de [armas] (id, nombre) para [build] a nivel [nivel]: la del tipo de arma de su build en la fase que le toca
     * (y si no, en las siguientes); primero el tipo exacto y luego la misma familia (una espada de una mano para una build de
     * dos). Entre iguales, la de más ATK según el catálogo. Si ninguna es del tipo de la build, la que pueda usar [clases] (su
     * clase y las de su build) con más ATK; si ninguna, la de más ATK. Nunca se queda esperando a que elijas tú (null solo sin armas).
     */
    fun elegir(armas: List<Pair<Int, String>>, build: Build?, nivel: Int, datos: DatosDelJuego, clases: List<String> = emptyList()): Int? {
        if (armas.isEmpty()) return null
        if (armas.size == 1) return armas[0].first
        val conTipo = armas.map { (id, n) -> Triple(id, tipo(id, n, datos), datos.objeto(id)?.equipo?.atk ?: 0) }
        if (build != null) {
            val tipos = build.equipoCompleto.sortedBy { it.desde }.filter { it.hasta >= nivel }
                .mapNotNull { f -> f.piezas.firstOrNull { it.ranura == RanuraDeBuild.ARMA }?.let { p -> datos.objeto(p.item)?.equipo?.armaTipo?.takeIf { it.isNotBlank() } } }
                .distinct()
            for (t in tipos) conTipo.filter { it.second == t }.maxByOrNull { it.third }?.let { return it.first }
            for (t in tipos) conTipo.filter { it.second != null && familia(it.second!!) == familia(t) }.maxByOrNull { it.third }?.let { return it.first }
        }
        val usables = conTipo.filter { (id, _, _) -> datos.objeto(id)?.equipo?.let { e -> clases.any { c -> DirectorDeEquipo.claseValida(e, c, 99) } } == true }
        return (usables.ifEmpty { conTipo }).maxByOrNull { it.third }?.first ?: armas.first().first
    }

    /** Las clases que cuentan para el arma: la de ahora y las del camino de la build. */
    fun clases(claseActual: String?, build: Build?): List<String> = (listOfNotNull(claseActual) + (build?.camino ?: emptyList())).distinct()
}

/**
 * Los cursos del Eden que la app hace sola: los listos para entregar, los que ya están en curso y, si no hay ninguno en curso, el
 * primero que el servidor sugiere para su nivel (`sugerido`). Los que no se pueden cazar (sin mapa ni monstruo ni objeto) no.
 */
object PlanDeEden {
    private fun cazable(m: Mision) = m.destino != null || m.objetivos.any { !it.completo && (it.itemId != null || it.monstruo != null) }

    fun cola(lista: ListaDeMisiones): List<String> {
        val eden = lista.misiones.filter { it.origen == "eden" }
        val listos = eden.filter { it.lista }.map { it.id }
        val enCurso = eden.filter { it.aceptada && !it.lista && cazable(it) }.map { it.id }
        val nuevo = if (enCurso.isEmpty() && !lista.sinVaga) eden.firstOrNull { it.sugerido && it.sePuedeAceptar && cazable(it) }?.id else null
        return listos + enCurso + listOfNotNull(nuevo)
    }
}
