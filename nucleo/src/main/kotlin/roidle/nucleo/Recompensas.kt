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

    /** Los tipos de arma de magia: entre dos de estos manda el ATK mágico (y la INT), no el ATK. */
    val MAGIA = setOf("Staff", "2hStaff", "Book")

    /** Los tipos de arma de [fases] en su orden: todas las armas que acepta cada fase (la principal y sus alternativas). */
    private fun tiposDe(fases: List<EquipoDeFase>, datos: DatosDelJuego): List<String> =
        fases.flatMap { f -> f.piezas.filter { it.ranura == RanuraDeBuild.ARMA }.flatMap { it.todas } }
            .mapNotNull { datos.objeto(it)?.equipo?.armaTipo?.takeIf { t -> t.isNotBlank() } }.distinct()

    /**
     * Cuál elegir de [armas] (id, nombre) para [build] a nivel [nivel], en este orden:
     * 1. el tipo de arma de la fase que le toca (cualquiera de las armas que acepta: antes solo miraba la principal) y, si no hay,
     *    el de las fases siguientes; primero el tipo exacto y luego la misma familia (una espada de una mano para una build de dos);
     * 2. el tipo del arma que lleva puesta (de [mochila]): se la puede poner y sus habilidades siguen sirviendo;
     * 3. el de las fases de antes, de la más cercana (el arco para un bardo cuando el premio no trae instrumento);
     * 4. una que puedan usar [clases] (su clase y las de su build, con su género);
     * 5. cualquiera.
     * En los pasos 1 a 3 no entra una que sus clases no pueden usar (la guitarra, que es de bardo, para una odalisca). Entre las
     * del mismo paso, la que más rinde: ATK, o ATK mágico e INT si es de magia (bastón, libro). Nunca se queda esperando a que
     * elijas tú (null solo sin armas).
     */
    fun elegir(armas: List<Pair<Int, String>>, build: Build?, nivel: Int, datos: DatosDelJuego, clases: List<String> = emptyList(),
               mochila: List<EnMochila> = emptyList()): Int? {
        if (armas.isEmpty()) return null
        if (armas.size == 1) return armas[0].first
        class Opcion(val id: Int, val tipo: String?, val e: DatosDelJuego.Equipo?, val bonus: Map<String, Int>)
        val ops = armas.map { (id, n) -> datos.objeto(id).let { o -> Opcion(id, tipo(id, n, datos), o?.equipo, o?.bonus ?: emptyMap()) } }
        // Sin clases conocidas no se descarta ninguna; sin datos del arma, se supone que sí la puede usar.
        fun puede(o: Opcion): Boolean = clases.isEmpty() || o.e.let { e -> e == null || clases.any { c -> DirectorDeEquipo.claseValida(e, c, 99) } }
        fun valor(o: Opcion): Double {
            val atk = (o.e?.atk ?: 0).toDouble()
            val magia = (o.bonus["matk"] ?: 0) + (o.bonus["int"] ?: 0) * 5.0
            return if (o.tipo in MAGIA) magia + atk * 0.1 else atk + magia * 0.1
        }
        fun mejor(cond: (Opcion) -> Boolean): Int? = ops.filter { puede(it) && cond(it) }.maxByOrNull { valor(it) }?.id
        val fases = build?.equipoCompleto.orEmpty().sortedBy { it.desde }
        val desdeAhora = tiposDe(fases.filter { it.hasta >= nivel }, datos)
        val deAntes = tiposDe(fases.filter { it.hasta < nivel }.reversed(), datos)
        val puesta = mochila.firstOrNull { it.equipado && it.puesto and 2L != 0L }?.let { datos.objeto(it.itemId)?.equipo?.armaTipo?.ifBlank { null } }
        for (t in desdeAhora) mejor { it.tipo == t }?.let { return it }
        for (t in desdeAhora) mejor { it.tipo != null && familia(it.tipo) == familia(t) }?.let { return it }
        if (puesta != null) mejor { it.tipo == puesta }?.let { return it }
        for (t in deAntes) mejor { it.tipo == t }?.let { return it }
        mejor { it.e != null }?.let { return it }
        return ops.maxByOrNull { valor(it) }?.id ?: armas.first().first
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
        // Con uno aceptado y sin entregar no se acepta otro, aunque ya no le quede nada que cazar (cumplió todo y falta que el servidor
        // lo marque listo): antes se aceptaba otro en ese rato.
        val ocupado = eden.any { it.aceptada && !it.lista }
        // La vaga del Eden (v1.214: antes, el total de aceptadas; tres contratos del tablero dejaban al Eden sin curso).
        val nuevo = if (!ocupado) eden.firstOrNull { it.sugerido && it.sePuedeAceptar && cazable(it) && !lista.sinVagaPara(it) }?.id else null
        return listos + enCurso + listOfNotNull(nuevo)
    }
}
