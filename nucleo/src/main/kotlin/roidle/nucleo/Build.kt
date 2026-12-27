package roidle.nucleo

import org.json.JSONObject

/**
 * Una build de la wiki (herramientas/armar-juego.py → juego.json `builds`): el objetivo de atributos
 * al FIN de cada rango de nivel y las habilidades en el orden en que se suben.
 */
data class Build(
    val id: String,
    val nombre: String,
    val camino: List<String>,
    val resumen: String,
    val fases: List<Fase>,
    val habilidades: List<HabilidadDeBuild>,
    /** Equipo recomendado por fase (inicio, provisorio, final de tienda, «sueño» de drop). */
    val equipo: List<FaseDeEquipo> = emptyList(),
    /** Cartas recomendadas: (carta, ranura, por qué). */
    val cartas: List<CartaDeBuild> = emptyList(),
    val cuidados: List<String> = emptyList(),
    val porque: List<String> = emptyList(),
    /**
     * El equipo completo por fase y ranura (arma, cascos, armadura, escudo, capa, calzado, accesorios y sus cartas), de la
     * build oficial del juego de su clase y estilo ([buildOficial]); el arma, la de esta build si es de otro tipo.
     */
    val equipoCompleto: List<EquipoDeFase> = emptyList(),
    val buildOficial: String? = null,
    /** Calculada con el motor de combate del juego (herramientas/builds-calculadas.py): trae su propio orden por etapas. */
    val calculada: Boolean = false,
    /** Niveles parciales que se suben antes de la lista (id, nivel), en orden. */
    val etapas: List<Pair<Int, Int>> = emptyList(),
    /** Lo que calculó el motor, en palabras («Nv 70 · Raydric · …»). */
    val calculos: List<String> = emptyList(),
    /**
     * Lo que sigue después del renacimiento (v1.239, herramientas/builds-trascendidas.py): atributos con los 52 puntos de más y
     * habilidades del Aprendiz T, la 1ª clase T y la 2ª trascendida, con el mismo camino y el mismo equipo que esta. Null si la
     * build no la trae: un trascendido sigue la de su clase base, como antes.
     */
    val trascendida: Build? = null,
    /**
     * Lo que la wiki del juego dice de esta build, si es una de las oficiales (v1.385; [BuildsOficiales.builds]). Null en las de la app, que están
     * medidas con el motor de combate ([TiersDeBuilds]); las oficiales no se miden: van como las da el juego.
     */
    val guiaOficial: GuiaOficial? = null,
) {
    /** Si es una de las builds oficiales del juego (v1.385). */
    val oficial: Boolean get() = guiaOficial != null

    /**
     * Si es una oficial que empieza en el renacimiento (v1.385: «Asesino Cruzado de Dos Dagas»): hasta entonces sigue otra oficial de su clase, la de
     * [guiaOficial].
     */
    val empiezaAlRenacer: Boolean get() = guiaOficial != null && guiaOficial.id != id

    /**
     * La build que vale para la clase [job] del juego: la parte trascendida si el personaje ya renació (Aprendiz T, la 1ª clase T o
     * la 2ª trascendida) y la build la trae; si no, ella misma.
     */
    fun paraClase(job: Int?): Build = trascendida?.takeIf { job != null && job in Trascendidas.CLASES } ?: this

    /** La fase del equipo completo para [nivel] (si se pasó de todas, la última). */
    fun equipoEn(nivel: Int): EquipoDeFase? = equipoCompleto.firstOrNull { nivel in it.desde..it.hasta }
        ?: equipoCompleto.lastOrNull { nivel > it.hasta } ?: equipoCompleto.firstOrNull()

    data class FaseDeEquipo(val nombre: String, val objetos: List<Int>, val porque: String)
    data class CartaDeBuild(val id: Int, val ranura: String, val porque: String)
    data class Fase(val desde: Int, val hasta: Int, val objetivo: Atributos)
    data class HabilidadDeBuild(val id: Int, val nivel: Int, val nombre: String, val codigo: String)

    /** La fase de [nivel]: la que lo contiene; si se pasó de todas, la última. */
    fun fase(nivel: Int): Fase? = fases.firstOrNull { nivel in it.desde..it.hasta } ?: fases.lastOrNull { nivel > it.hasta } ?: fases.firstOrNull()

    /**
     * Con cada habilidad nombrada como en el juego en español ([nombres], por id: `nombresHabilidades` de juego.json, de la traducción
     * del propio juego; v1.240), también las de su parte [trascendida]. Las que no están quedan con el nombre de la build.
     */
    fun conNombresOficiales(nombres: Map<Int, String>): Build {
        if (nombres.isEmpty()) return this
        val hs = habilidades.map { h -> nombres[h.id]?.takeIf { it != h.nombre }?.let { h.copy(nombre = it) } ?: h }
        val t = trascendida?.conNombresOficiales(nombres)
        return if (hs == habilidades && t === trascendida) this else copy(habilidades = hs, trascendida = t)
    }

    companion object {
        fun leer(o: JSONObject): Build {
            val fases = o.getJSONArray("fases").let { a ->
                (0 until a.length()).map { i ->
                    val f = a.getJSONArray(i)
                    Fase(f.getInt(0), f.getInt(1), Atributos(f.getInt(2), f.getInt(3), f.getInt(4), f.getInt(5), f.getInt(6), f.getInt(7)))
                }
            }
            val hab = o.getJSONArray("skills").let { a ->
                (0 until a.length()).map { i -> a.getJSONArray(i).let { HabilidadDeBuild(it.getInt(0), it.getInt(1), it.optString(2), it.optString(3)) } }
            }
            val camino = o.getJSONArray("caminho").let { a -> (0 until a.length()).map { a.getString(it) } }
            val equipo = o.optJSONArray("equip")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONArray(it) }.map { f ->
                FaseDeEquipo(f.optString(0), f.optJSONArray(1)?.let { x -> (0 until x.length()).map { x.getInt(it) } } ?: emptyList(), f.optString(2)) } } ?: emptyList()
            val cartas = o.optJSONArray("cartas")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONArray(it) }.map { CartaDeBuild(it.optInt(0), it.optString(1), it.optString(2)) } } ?: emptyList()
            fun textos(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
            return Build(o.getString("id"), o.optString("nome"), camino, o.optString("resumo"), fases, hab, equipo, cartas, textos("cuidados"), textos("porque"))
        }

        /**
         * Una build calculada (formato de herramientas/builds-calculadas.py): fases [desde, hasta, STR…LUK], habilidades
         * [id, nivel, nombre, código], etapas [id, nivel], equipo por fase con sus piezas por ranura y cartas, y los cálculos.
         */
        fun leerCalculada(o: JSONObject): Build {
            fun lista(k: String) = o.optJSONArray(k) ?: org.json.JSONArray()
            val fases = lista("fases").let { a -> (0 until a.length()).map { i -> a.getJSONArray(i).let { f ->
                Fase(f.getInt(0), f.getInt(1), Atributos(f.getInt(2), f.getInt(3), f.getInt(4), f.getInt(5), f.getInt(6), f.getInt(7))) } } }
            val hab = lista("habilidades").let { a -> (0 until a.length()).map { i -> a.getJSONArray(i).let { HabilidadDeBuild(it.getInt(0), it.getInt(1), it.optString(2), it.optString(3)) } } }
            val etapas = lista("etapas").let { a -> (0 until a.length()).map { i -> a.getJSONArray(i).let { it.getInt(0) to it.getInt(1) } } }
            val equipo = lista("equipo").let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { f ->
                val piezas = (f.optJSONArray("piezas") ?: org.json.JSONArray()).let { p -> (0 until p.length()).mapNotNull { p.optJSONArray(it) }.mapNotNull { x ->
                    val r = RanuraDeBuild.de(x.optString(0)) ?: return@mapNotNull null
                    PiezaDeBuild(r, x.getInt(1), x.optJSONArray(2)?.let { al -> (0 until al.length()).map { al.getInt(it) } } ?: emptyList(), x.optString(3))
                } }
                val cartas = (f.optJSONArray("cartas") ?: org.json.JSONArray()).let { c -> (0 until c.length()).mapNotNull { c.optJSONArray(it) }.mapNotNull { x ->
                    RanuraDeBuild.de(x.optString(0))?.let { r -> CartaDeRanura(r, x.getInt(1), x.optString(2)) }
                } }
                EquipoDeFase(f.optString("nombre"), f.optInt("desde", 1), f.optInt("hasta", 99), piezas, cartas)
            } }
            fun textos(k: String) = lista(k).let { a -> (0 until a.length()).map { a.optString(it) } }
            val guia = porFase(equipo)
            val cartas = cartasDe(equipo)
            val camino = lista("camino").let { a -> (0 until a.length()).map { a.getString(it) } }
            return Build(o.getString("id"), o.optString("nombre"), camino, o.optString("resumen"), fases, hab, guia, cartas, textos("cuidados"), textos("porque"),
                equipoCompleto = equipo, calculada = true, etapas = etapas, calculos = textos("calculos"))
        }

        /** Lo de siempre (las piezas por fase, para lo que todavía las lee así): todas las de cada fase de [equipo], el arma primero. */
        fun porFase(equipo: List<EquipoDeFase>): List<FaseDeEquipo> = equipo.map { f ->
            FaseDeEquipo("${f.desde}–${f.hasta}: ${f.nombre.lowercase()}", f.piezas.sortedBy { if (it.ranura == RanuraDeBuild.ARMA) 0 else 1 }.flatMap { it.todas }.distinct(), "") }

        /** Las cartas de [equipo], una vez cada una en su ranura. */
        fun cartasDe(equipo: List<EquipoDeFase>): List<CartaDeBuild> =
            equipo.flatMap { f -> f.cartas.map { CartaDeBuild(it.item, it.ranura.nombre, it.porque) } }.distinctBy { it.id to it.ranura }

        /**
         * La parte trascendida de [base] (formato de herramientas/builds-trascendidas.py: el de las calculadas sin equipo). Se queda
         * con el camino de la base (el cambio de clase le suma el renacimiento con [Trascendidas.camino], y el equipo mira la clase
         * base) y con su equipo y cartas; trae sus fases, habilidades con etapas, textos y cálculos.
         */
        fun leerTrascendida(o: JSONObject, base: Build): Build {
            val t = leerCalculada(o)
            return base.copy(nombre = t.nombre.ifBlank { base.nombre }, resumen = t.resumen, fases = t.fases, habilidades = t.habilidades,
                cuidados = t.cuidados, porque = t.porque, calculada = true, etapas = t.etapas, calculos = t.calculos, trascendida = null)
        }
    }
}

/**
 * Lo que la wiki del juego dice de una de sus builds oficiales (v1.385; juego.json › buildsOficiales, de herramientas/equipo-de-builds.py, traducido):
 * para mostrarla en la guía. Los atributos, las habilidades en el orden en que las aprende la app y el equipo van en la [Build], como en las demás.
 * [id] y [nombre], los suyos en la wiki; [recomendada], la que el juego recomienda de su clase; [papel], para qué sirve; [atributos], el porqué de los
 * atributos. [cambiaEn] (v1.388): el nivel de clase en que deja su primera clase, si no es en cuanto el juego la deja (el 40).
 */
data class GuiaOficial(val id: String, val nombre: String, val clase: String, val recomendada: Boolean, val dificultad: String, val costo: String,
                       val papel: List<String>, val aFavor: List<String>, val enContra: List<String>, val atributos: String, val fases: List<FaseOficial>,
                       val cambiaEn: Int? = null) {
    /** Un tramo de la build (Inicio, Medio, Final): qué se busca y qué habilidades se suben, con su porqué. */
    data class FaseOficial(val nombre: String, val desde: Int, val hasta: Int, val clase: String, val objetivo: String, val habilidades: List<PasoOficial>)

    /** Una habilidad de la wiki y hasta qué nivel; [mision]: si se aprende con una misión, el nivel base y el de clase que pide. */
    data class PasoOficial(val id: Int, val nivel: Int, val porque: String, val mision: Pair<Int, Int>?)

    /** Por qué se sube [habilidad] hasta [nivel], según la wiki: lo que dice de ese paso o, si la app llega ahí por partes, del siguiente. */
    fun porque(habilidad: Int, nivel: Int): String {
        val pasos = fases.flatMap { it.habilidades }.filter { it.id == habilidad }
        return (pasos.firstOrNull { it.nivel >= nivel } ?: pasos.lastOrNull())?.porque.orEmpty()
    }

    /** El nivel base y el de clase con que se aprende [habilidad] en su misión; null si se sube con puntos. */
    fun mision(habilidad: Int): Pair<Int, Int>? = fases.firstNotNullOfOrNull { f -> f.habilidades.firstOrNull { it.id == habilidad }?.mision }
}

/**
 * Una ranura de equipo como la nombran las builds del juego, con su máscara (la del paquete para ponerse algo: 1 casco de
 * abajo, 2 arma, 4 capa, 8 y 128 accesorios, 16 armadura, 32 escudo, 64 calzado, 256 casco de arriba, 512 del medio).
 *
 * [SEGUNDA_ARMA] (v1.385; [DosArmas]) es el mismo lugar que el escudo: la otra daga del Asesino. Solo la piden las builds de dos armas. Va la última a
 * propósito: quien busca de qué ranura es algo que ocupa el 32 encuentra antes el escudo.
 */
enum class RanuraDeBuild(val clave: String, val mascara: Int, val nombre: String) {
    ARMA("arma", 2, "Arma"), MUNICION("municao", 32768, "Munición"),
    ARRIBA("topo", 256, "Casco de arriba"), MEDIO("meio", 512, "Casco del medio"), ABAJO("baixo", 1, "Casco de abajo"),
    ARMADURA("armadura", 16, "Armadura"), ESCUDO("escudo", 32, "Escudo"), CAPA("capa", 4, "Capa"),
    CALZADO("calcado", 64, "Calzado"), ACCESORIO("acessorio", 136, "Accesorio"),
    SEGUNDA_ARMA("segunda", 32, "Arma de la mano izquierda");

    companion object {
        fun de(clave: String): RanuraDeBuild? = values().firstOrNull { it.clave == clave }
        /** Las dos ranuras de accesorio. */
        const val ACCESORIO_1 = 8
        const val ACCESORIO_2 = 128
    }
}

/** Una pieza de la build en una ranura: la principal y, si no se consigue, sus alternativas (en ese orden). */
data class PiezaDeBuild(val ranura: RanuraDeBuild, val item: Int, val alternativas: List<Int>, val porque: String) {
    val todas: List<Int> get() = listOf(item) + alternativas
}

data class CartaDeRanura(val ranura: RanuraDeBuild, val item: Int, val porque: String)

/** El equipo de una fase de la build (niveles [desde]..[hasta]). */
data class EquipoDeFase(val nombre: String, val desde: Int, val hasta: Int, val piezas: List<PiezaDeBuild>, val cartas: List<CartaDeRanura>)

/** FUE, AGI, VIT, INT, DES, SUE (en ese orden, como los ids 13 a 18 del juego). */
data class Atributos(val str: Int, val agi: Int, val vit: Int, val int: Int, val dex: Int, val luk: Int) {
    fun lista(): List<Int> = listOf(str, agi, vit, int, dex, luk)
    fun con(indice: Int, valor: Int): Atributos {
        val l = lista().toMutableList(); l[indice] = valor
        return Atributos(l[0], l[1], l[2], l[3], l[4], l[5])
    }

    companion object {
        /** Las claves de cada atributo entre la sesión y la app (el parámetro «STR extra»); en pantalla van [NOMBRES_DEL_JUEGO]. */
        val NOMBRES = listOf("STR", "AGI", "VIT", "INT", "DEX", "LUK")
        /** Como los abrevia el juego en español (v1.251; su catálogo: FOR → FUE, DEX → DES, SOR → SUE): lo que ve quien juega. */
        val NOMBRES_DEL_JUEGO = listOf("FUE", "AGI", "VIT", "INT", "DES", "SUE")
        /** Las claves de cada atributo en los bonos de los datos del juego, en el mismo orden. */
        val CLAVES = listOf("for", "agi", "vit", "int", "des", "sor")

        /** [n] puntos de un solo atributo, por su clave en los bonos («des» para la DEX; v1.225). Ninguno si la clave no es de atributo. */
        fun de(clave: String, n: Int): Atributos = Atributos(0, 0, 0, 0, 0, 0).let { a -> CLAVES.indexOf(clave).let { i -> if (i < 0) a else a.con(i, n) } }
    }
}

/**
 * Decide qué subir con los puntos libres para seguir una build. Lógica pura: la sesión le pasa lo que
 * el servidor dijo (atributos, puntos, habilidades) y manda lo que esto devuelve, de a uno.
 */
object SeguirBuild {
    /** Costo pre-renovación de subir un atributo de [actual] a actual+1. */
    fun costo(actual: Int): Int = (actual - 1) / 10 + 2

    /**
     * El índice del atributo a subir (0 = STR … 5 = LUK), o null si no hay nada que subir con [puntos].
     * Elige el que más le falta en proporción a su objetivo, entre los que alcanzan los puntos.
     */
    fun siguienteAtributo(build: Build, nivel: Int, actuales: Atributos, puntos: Int, saltar: Set<Int> = emptySet()): Int? {
        val act = actuales.lista()
        // La fase de ahora y, si ya está cumplida, las siguientes en orden (v1.185): antes los puntos se quedaban sin usar hasta que el
        // nivel entraba en la fase siguiente (KnightSkuner con 1 libre, Redingo «guardo 4 puntos»). Si en la fase que toca falta algo
        // que cuesta más de lo que tiene, se guardan para eso (no se adelanta otra fase).
        val actual = build.fase(nivel) ?: return null
        val fases = listOf(actual) + build.fases.filter { it.desde > actual.desde }.sortedBy { it.desde }
        for (f in fases) {
            val obj = f.objetivo.lista()
            // Si la fase está cumplida se decide sin [saltar] (lo que el servidor no dejó subir hace un momento): si lo único que falta
            // es eso, se espera en esta fase en vez de gastar los puntos en la siguiente.
            val faltanTodos = (0 until 6).filter { act[it] < obj[it] && act[it] < 99 }
            if (faltanTodos.isEmpty()) continue
            val faltan = faltanTodos.filter { it !in saltar }
            return faltan.filter { costo(act[it]) <= puntos }.maxByOrNull { (obj[it] - act[it]).toDouble() / obj[it].coerceAtLeast(1) }
        }
        // Todas las fases cumplidas (v1.200): lo que sobra (la transclase da 52 puntos más que la clase normal) va a los atributos que
        // pide la última fase, en proporción a su objetivo y hasta 99: sube el que menos lleva respecto a lo que pide. Antes se
        // guardaban para siempre. Los que la build deja en 1 no se tocan.
        val obj = fases.last().objetivo.lista()
        return (0 until 6).filter { obj[it] > 1 && act[it] < 99 && it !in saltar && costo(act[it]) <= puntos }
            .minWithOrNull(compareBy<Int> { act[it].toDouble() / obj[it] }.thenByDescending { obj[it] })
    }

    /** Si [actuales] ya tiene todo lo que piden la fase de [nivel] y las siguientes (lo que sube desde ahí es lo que sobra). */
    fun buildCumplida(build: Build, nivel: Int, actuales: Atributos): Boolean {
        val act = actuales.lista()
        val actual = build.fase(nivel) ?: return false
        return (listOf(actual) + build.fases.filter { it.desde > actual.desde }).all { f ->
            val obj = f.objetivo.lista(); (0 until 6).all { act[it] >= obj[it] || act[it] >= 99 }
        }
    }

    /**
     * La próxima habilidad de la build a subir: la primera, en el orden de la build, que esté en el
     * árbol del personaje ([niveles]: id → nivel actual, solo las que el servidor dice que existen) y
     * no haya llegado a su nivel. [saltar]: las que el servidor no dejó subir en esta sesión.
     */
    fun siguienteHabilidad(build: Build, niveles: Map<Int, Int>, saltar: Set<Int> = emptySet()): Build.HabilidadDeBuild? {
        // En pistola, desbloquear ataques útiles antes de maximizar todas las pasivas.
        // Son etapas, no puntos adicionales: el árbol y los rechazos del servidor siguen mandando.
        val porId = build.habilidades.associateBy { it.id }
        val orden = etapasDe(build).mapNotNull { (id, meta) -> porId[id]?.let { it.copy(nivel = minOf(meta, it.nivel)) } } + build.habilidades
        return orden.firstOrNull { h -> h.id !in saltar && niveles.containsKey(h.id) && (niveles[h.id] ?: 0) < h.nivel }
    }

    /**
     * Los niveles parciales que se suben antes de la lista de habilidades. Las calculadas y las oficiales (v1.385) traen los suyos (los viejos del mismo
     * id eran para otra lista de habilidades).
     */
    private fun etapasDe(build: Build): List<Pair<Int, Int>> =
        if (build.calculada || build.oficial) build.etapas else BuildsPistolero.etapas(build.id).ifEmpty { BuildsClases.etapas(build.id) }

    /** El orden en que la app aprende las habilidades de [build]: cada paso (habilidad, hasta qué nivel), sin repetir lo ya alcanzado. */
    fun ordenDeAprendizaje(build: Build): List<Pair<Build.HabilidadDeBuild, Int>> {
        val porId = build.habilidades.associateBy { it.id }
        val pasos = etapasDe(build).mapNotNull { (id, nv) -> porId[id]?.let { it to minOf(nv, it.nivel) } } + build.habilidades.map { it to it.nivel }
        val niveles = HashMap<Int, Int>()
        return pasos.filter { (h, nv) -> nv > (niveles[h.id] ?: 0) && run { niveles[h.id] = nv; true } }
    }

    /**
     * La build de su clase que más se parece a cómo tiene repartidos los atributos ahora (coseno entre
     * sus puntos invertidos y el objetivo de la build en su nivel). Null si ninguna build pasa por su clase.
     */
    fun mejorPara(builds: List<Build>, clase: String?, nivel: Int, atributos: Atributos?): Build? {
        clase ?: return null
        val suyas = builds.filter { clase in it.camino }.ifEmpty { return null }
        val a = atributos?.lista()?.map { (it - 1).coerceAtLeast(0).toDouble() } ?: return suyas.first()
        if (a.sum() <= 0) return suyas.first()
        fun coseno(x: List<Double>, y: List<Double>): Double {
            val p = x.zip(y).sumOf { it.first * it.second }
            val n = Math.sqrt(x.sumOf { it * it }) * Math.sqrt(y.sumOf { it * it })
            return if (n == 0.0) 0.0 else p / n
        }
        return suyas.maxBy { b -> b.fase(nivel)?.objetivo?.lista()?.map { (it - 1).coerceAtLeast(0).toDouble() }?.let { coseno(a, it) } ?: -1.0 }
    }

    /** Una build que se quitó de la app: [nombre], el que tenía, y [por], el id de la que sigue en su lugar quien la tenía guardada. */
    data class Quitada(val nombre: String, val por: String)

    /**
     * Las builds que se quitaron (v1.263, Angel: «Si», a quitar las del Ensemble y pasar a la de Tambor Ensordecedor a quien las
     * siga): la pareja del Ensemble tocaba el mismo Tambor Ensordecedor 5 que la de daño (v1.262), pero sin Poema de Bragi ni Beso de
     * Diosa 10 y con Fraseo Armónico (solo suma con armas de nivel 4), Canción de Cuna y Acorde Potente. Los primeros pasos son
     * iguales (Manzanas de Idun o Servicio para Ti 10 y el dúo); lo que ya aprendió después no se reinicia.
     */
    val QUITADAS = mapOf(
        "bardo-ensemble" to Quitada("Bardo — Ensemble (dúos)", "bardo-tambor"),
        "odalisca-ensemble" to Quitada("Bailarina — Ensemble (dúos)", "odalisca-tambor"),
    )

    /** El id de build que vale hoy para [id] guardado: el de la que la reemplaza si se quitó, si no el mismo. */
    fun idVigente(id: String): String = QUITADAS[id]?.por ?: id

    /** Las builds que sirven para la clase actual (su camino pasa por ella). */
    fun buildsPara(builds: List<Build>, clase: String?): List<Build> =
        if (clase == null) builds else builds.filter { clase in it.camino }.ifEmpty { builds }

    /**
     * Ids de clase del juego → nombre en inglés, como en las builds de la wiki. Las trascendidas (v1.185, renacimiento) van con el de
     * su clase base (Lorde → Caballero, Aprendiz T → Aprendiz): usan su equipo, sus tablas y su build; el Caballero y el Templario
     * montados (13, 21), con el suyo. La clase real (para el cambio de clase) la da [Trascendidas.nombre].
     */
    val CLASES = mapOf(
        0 to "Novice", 1 to "Swordman", 2 to "Mage", 3 to "Archer", 4 to "Acolyte", 5 to "Merchant", 6 to "Thief",
        7 to "Knight", 8 to "Priest", 9 to "Wizard", 10 to "Blacksmith", 11 to "Hunter", 12 to "Assassin",
        14 to "Crusader", 15 to "Monk", 16 to "Sage", 17 to "Rogue", 18 to "Alchemist", 19 to "Bard", 20 to "Dancer",
        23 to "Supernovice", 24 to "Gunslinger", 25 to "Ninja", 4046 to "Taekwon", 4047 to "Star_Gladiator", 4049 to "Soul_Linker",
        13 to "Knight", 21 to "Crusader",
    ) + Trascendidas.CLASES.mapValues { (_, c) -> Trascendidas.base(c) }
}
