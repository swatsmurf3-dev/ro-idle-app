package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/** Lo que trae la app de la wiki (herramientas/armar-juego.py → juego.json). */
class DatosDelJuego(
    val mapas: Map<String, InfoMapa>,
    val objetos: List<Objeto>,
    val builds: List<Build> = emptyList(),
    val refino: TablaDeRefino? = null,
    val monstruos: Map<Int, MonstruoInfo> = emptyMap(),
    val combate: TablasDeCombate? = null,
    val traductor: Traductor? = null,
    val habilidadesWiki: Map<Int, HabilidadWiki> = emptyMap(),
    val tiendas: List<Tienda> = emptyList(),
    /** Materiales para mejorar equipo: Uniforme del Eden, forja del herrero y refino. */
    val materialesMejora: Set<Int> = emptySet(),
    /** Lo que pide juntar alguna misión de la wiki (pruebas, habilidades, Eden). */
    val paraMisiones: Set<Int> = emptySet(),
    /** EXP para pasar del nivel base i al i+1 (índice = nivel). */
    val expBase: List<Long> = emptyList(),
    /** Puntos de atributo que da cada nivel (índice = nivel; el 1 son los iniciales). */
    val puntosPorNivel: List<Int> = emptyList(),
    /** Habilidades pasivas según el motor del juego: funcionan siempre, no se configuran en el bot. */
    val pasivas: Set<Int> = emptySet(),
    /** El cambio a cada clase (Mestre, nivel, prueba), de la enciclopedia del juego; por id de clase (Swordman, Knight…). */
    val clases: Map<String, ClaseDelJuego> = emptyMap(),
    /**
     * La EXP de cada nivel de base de la transclase (v1.188; tabla oficial de la wiki, curvaDeExp.transclasse): desde el 50 pide 4
     * veces la curva original. Antes la app usaba la normal también con los renacidos (la ruta y la EXP medida salían mal).
     */
    val expBaseTrans: List<Long> = emptyList(),
    /** Las recetas de la Culinária (v1.209; herramientas/wiki-oficial.py, de la wiki del juego). */
    val recetas: List<Culinaria.Receta> = emptyList(),
    /** Los conjuntos del juego (v1.229; los «combos» de su motor): con todas sus piezas o cartas puestas suman algo más ([Conjuntos]). */
    val conjuntos: List<Conjunto> = emptyList(),
    /** Las cartas que encajan en un arma (v1.342; herramientas/wiki-oficial.py, «encaixaEm» de la wiki; [CartasDeArma]). */
    val cartasDeArma: Set<Int> = emptySet(),
    /**
     * Las builds oficiales del juego (v1.385; [BuildsOficiales.builds]), aparte de [builds], las que hizo la app: se eligen y se siguen igual, pero no están
     * medidas (sin tier, y la app no las elige sola).
     */
    val oficiales: List<Build> = emptyList(),
) {
    /** La build de id [id], de la app o de las oficiales (v1.385); null si no está. */
    fun build(id: String?): Build? = if (id == null) null else builds.firstOrNull { it.id == id } ?: oficiales.firstOrNull { it.id == id }

    /** Todas las que se pueden elegir: las de la app y las oficiales (v1.385). */
    val todasLasBuilds: List<Build> get() = builds + oficiales

    /** Las piezas y cartas que son parte de algún conjunto (para no buscar conjuntos donde no hay). */
    val piezasDeConjuntos: Set<Int> by lazy { conjuntos.flatMap { it.piezas }.toSet() }

    /** Los conjuntos de los que [id] es parte. */
    fun conjuntosDe(id: Int): List<Conjunto> = if (id !in piezasDeConjuntos) emptyList() else conjuntos.filter { id in it.piezas }

    /** La curva de EXP de base de un personaje normal o trascendido ([trans]); la normal si no está la trascendida. */
    fun curvaDe(trans: Boolean): List<Long> = if (trans && expBaseTrans.isNotEmpty()) expBaseTrans else expBase

    /** La mejor probabilidad por abate (0–1) de que caiga [id], entre todos los monstruos; null si no cae. */
    fun mejorProbabilidad(id: Int): Double? = probabilidades()[id]

    /** La mejor probabilidad de cada objeto (con el botín del servidor si llegó; se rehace cuando cambia). */
    @Volatile private var cacheProb: Pair<Int, Map<Int, Double>>? = null
    private fun probabilidades(): Map<Int, Double> {
        cacheProb?.takeIf { it.first == DropsDelServidor.version }?.let { return it.second }
        val m = HashMap<Int, Double>()
        monstruos.values.forEach { mo -> mo.drops.forEach { (item, ch) -> val p = chancePorAbate(item, ch, mo.jefe) / 10000.0; if (p > (m[item] ?: 0.0)) m[item] = p } }
        cacheProb = DropsDelServidor.version to m
        return m
    }

    /**
     * Los monstruos que sueltan [item] en los mapas donde cae (v1.227), primero los comunes: el bot no ataca a los jefes (los MVP;
     * [MotorDeCaza.rendimiento]), y lo que solo sueltan ellos no se farmea. El Anillo Espiritual solo cae del Ifrit y del Obispo Decadente.
     */
    fun quienesLoSueltan(item: Int): List<MonstruoInfo> = objeto(item)?.dondeCae.orEmpty().filter { !it.legendario && it.por100 > 0 }
        .flatMap { dc -> mapas[dc.mapa]?.spawn.orEmpty().mapNotNull { (mob, _) -> monstruos[mob] } }.distinctBy { it.id }
        .filter { m -> m.drops.any { it.first == item && it.second > 0 } }.sortedBy { it.jefe }

    /** Si [item] cae de algún monstruo que no es jefe (v1.227; [quienesLoSueltan]). */
    fun caeDeComunes(item: Int): Boolean = quienesLoSueltan(item).any { !it.jefe }

    /**
     * La probabilidad por abate, en diezmilésimas, de que caiga [item] con la [chance] de los datos (v1.223). La carta de un monstruo
     * común viene con 1 (la tasa estimada, o el 0,5 de la wiki redondeado a 1) y cae al 0,5: 1 de cada 20 000, como en el Álbum. Antes
     * las horas de farmeo del Asesor, la meta «Objeto» y el «uno cada…» de la guía la contaban el doble.
     */
    fun chancePorAbate(item: Int, chance: Int, jefe: Boolean = false): Double =
        if (chance == 1 && !jefe && objeto(item)?.tipo == "Carta") PilotoDeCartas.TASA_CARTA_COMUN else chance.toDouble()

    /** Ids de equipo y cartas que recomienda alguna build. */
    // Con las cartas del equipo por fase (v1.185): una que se va a encajar no se vende aunque el álbum ya la tenga.
    val objetosDeBuilds: Set<Int> by lazy { builds.flatMap { b -> b.equipo.flatMap { it.objetos } + b.cartas.map { it.id } + b.equipoCompleto.flatMap { f -> f.piezas.flatMap { it.todas } + f.cartas.map { it.item } } }.toSet() }

    /**
     * El monstruo [id] tal como está en [mapa] (v1.217): algunos cambian de HP, de corte de daño o de esquiva según el mapa (el
     * Laboratorio 2 tiene la mitad de HP; [MonstruoInfo.en]). Sin mapa, el de siempre.
     */
    fun monstruo(id: Int, mapa: String?): MonstruoInfo? {
        val m = monstruos[id]?.en(mapa) ?: return null
        val f = factorBotin(mapa, id)
        if (f == 1.0) return m
        return enGuarida.getOrPut("$id@${mapaBase(mapa!!)}") { m.copy(factorBotin = f) }
    }

    /** Los monstruos con el botín de la Guarida ya armados ([monstruo]). */
    private val enGuarida = java.util.concurrent.ConcurrentHashMap<String, MonstruoInfo>()

    /**
     * Los monstruos que viven en algún mapa fuera de la Guarida de los Jefes (v1.238). En la Guarida todo cae con la mitad de la chance
     * («soltam itens com metade da chance», texto del juego): la wiki ya da a la mitad el botín de los que solo viven ahí (el Yelmo de Goibne
     * del Pesar de Thanatos, 10 %), pero no el de los que también viven en otro mapa (el Papel, la Mosca Cazadora, el Shinobi).
     */
    private val fueraDeLaGuarida: Set<Int> by lazy { mapas.values.filter { !it.guarida }.flatMap { m -> m.spawn.map { it.first } }.toSet() }

    /** Los que solo viven en la Guarida de los Jefes (v1.238): su botín ya viene a la mitad en la wiki ([DropsDelServidor.poner]). */
    val soloEnLaGuarida: Set<Int> by lazy { mapas.values.filter { it.guarida }.flatMap { m -> m.spawn.map { it.first } }.toSet() - fueraDeLaGuarida }

    /** Lo que se multiplica la chance del botín de [mob] en [mapa] (v1.238): [FACTOR_GUARIDA] en la Guarida si también vive fuera; si no, 1. */
    fun factorBotin(mapa: String?, mob: Int): Double {
        if (mapa.isNullOrBlank()) return 1.0
        val info = mapas[mapa] ?: mapas[mapaBase(mapa)] ?: return 1.0
        return if (info.guarida && mob in fueraDeLaGuarida) FACTOR_GUARIDA else 1.0
    }

    private fun mapaBase(mapa: String) = mapa.substringBefore('@').removeSuffix(".gat")

    /** Una habilidad de ataque a [nivel]: con los números de la wiki; si no está, la tabla fija. */
    fun habilidad(id: Int, nivel: Int, nombre: String, clave: String = ""): HabilidadOfensiva? =
        habilidadesWiki[id]?.en(nivel)?.copy(nombre = nombre.ifBlank { habilidadesWiki[id]!!.nombre }) ?: TablaHabilidades.de(id, nivel, nombre, clave)

    /** Arma o armadura: grupo de refino (Weapon/Armor), nivel de arma (1–4) y si se refina. */
    data class Equipo(
        val grupo: String, val nivel: Int, val refinable: Boolean, val atk: Int = 0, val def: Int = 0, val armaTipo: String = "",
        /** Dónde va (máscara del juego: 2 mano derecha, 32 izquierda/escudo, 256/512/1 cabeza, 16 cuerpo, 4 capa, 64 calzado, 8/128 accesorio). */
        val donde: Int = 0,
        /** Clases que lo pueden usar (nombres del juego en inglés: Swordman, Knight…); vacío = sin dato. */
        val clases: List<String> = emptyList(),
        val huecos: Int = 0,
        val nivelMinimo: Int = 0,
        /** "M", "F" o "" (ambos). */
        val genero: String = "",
        /**
         * Solo para las clases trascendidas (v1.346; en el motor del juego, `classes: ["Upper"]`): la Malla Mejorada, lo de Valquiria, las
         * piezas de Diabolus… (90). Una clase normal no se la puede poner hasta renacer, aunque su trabajo esté en [clases].
         */
        val soloTrascendidas: Boolean = false,
        /** Al revés: las trascendidas no pueden (`classes` sin «Upper»). El juego no trae ninguna todavía. */
        val soloNormales: Boolean = false,
    )

    /** [spawn]: (monstruo, cuántos) según la wiki. */
    data class InfoMapa(val nombre: String, val hpPromedio: Int, val zenyPor100: Int, val abre: Int?, val spawn: List<Pair<Int, Int>> = emptyList(),
                        /** Casillas pisables del mapa (de su .gat; v1.188): para saber cuántos monstruos quedan cerca de una habilidad de área. 0 = sin dato. */
                        val pisables: Int = 0,
                        /**
                         * Lo que tarda en volver cada monstruo después de caer, en segundos, cuando es largo (v1.238; wiki del juego, `respawnSeg` y
                         * `respawnAteSeg`): 900 en la Guarida de los Jefes (de 10 a 20 min; [MotorDeCaza.conReaparicion]). 0 = el de siempre (40 a 60 s).
                         */
                        val reaparicionSeg: Int = 0,
                        /** La Guarida de los Jefes (v1.238; el «covil» de la wiki): ahí el botín cae con la mitad de la chance ([factorBotin]). */
                        val guarida: Boolean = false)
    /** [estimado]: carta; el juego no publica su tasa y se usa la de la guía (0,005 % por abate, [PilotoDeCartas.TASA_CARTA_COMUN]; v1.223). */
    data class DondeCae(val mapa: String, val por100: Double, val partePct: Double, val legendario: Boolean, val estimado: Boolean = false)
    data class Objeto(val id: Int, val nombre: String, val nombrePt: String, val tipo: String,
        /** Dónde cae según la wiki; [dondeCae] es lo que se usa (rehecho con el Codex del servidor si llegó). */
        val dondeCaeWiki: List<DondeCae>, val ventaNpc: Int = 0,
        val equipo: Equipo? = null, val tiendas: List<String> = emptyList(), val precioCompra: Int = 0,
        /** Peso como lo cuenta el servidor (×10). */
        val peso: Int = 0,
        /** Lo que suma puesto, como lo da el juego: {"des": 2}, {"sor": 2, "mdef": 5}… (vacío = solo su ATK/DEF). */
        val bonus: Map<String, Int> = emptyMap(),
        /** Lo que suma puesto según el motor del juego (v1.188; [Efectos]): % contra raza, tamaño, elemento, reducciones…; null = nada. */
        val efectos: Efectos? = null,
        /**
         * Si lo que suma depende del refino, de los atributos, del nivel o de la clase (v1.354): cómo se calcula. [bonus] y [efectos] llevan
         * entonces lo que da seguro, a +0 y a cualquiera; lo de verdad, con [efectosDe] y [bonusDe].
         */
        val guion: GuionDeEfectos? = null,
    ) {
        /** Lo que suma con ese refino (en una carta, el de la pieza donde va) a [quien]. */
        fun efectosDe(refino: Int, quien: Quien?): Efectos? =
            if (guion == null) efectos else guion.efectos(GuionDeEfectos.Contexto(refino, quien, if (equipo?.grupo == "Weapon") equipo.armaTipo else ""))

        /** [bonus] con ese refino y para [quien]. */
        fun bonusDe(refino: Int, quien: Quien?): Map<String, Int> = if (guion == null) bonus else efectosDe(refino, quien)?.let(Conjuntos::bonos) ?: bonus

        val claveBusqueda: String = sinAcentos("$nombre $nombrePt")
        val dondeCae: List<DondeCae> get() = DropsDelServidor.dondeCaeDe(id, dondeCaeWiki)
    }

    private val porId: Map<Int, Objeto> by lazy { objetos.associateBy { it.id } }
    /** El catálogo del servidor siempre tiene precedencia. La referencia externa solo identifica. */
    fun objeto(id: Int): Objeto? = porId[id] ?: ArmasReferencia.objetos[id]
    fun armaEsReferencia(id: Int): Boolean = id !in porId && id in ArmasReferencia.objetos
    val armasReconocidas: Int get() = objetos.count { it.equipo?.grupo == "Weapon" } +
        ArmasReferencia.objetos.keys.count { it !in porId }
    val armasDeReferencia: Int get() = ArmasReferencia.objetos.keys.count { it !in porId }

    /** Lo que deja cada objeto vendido al NPC en [mapa], por cada 100 monstruos, de más a menos. */
    fun ventaPorMapa(mapa: String): List<Pair<Objeto, Double>> = porMapa()[mapa].orEmpty()

    @Volatile private var cacheVenta: Pair<Int, Map<String, List<Pair<Objeto, Double>>>>? = null
    private fun porMapa(): Map<String, List<Pair<Objeto, Double>>> {
        cacheVenta?.takeIf { it.first == DropsDelServidor.version }?.let { return it.second }
        val m = HashMap<String, ArrayList<Pair<Objeto, Double>>>()
        objetos.filter { it.ventaNpc > 0 }.forEach { o ->
            o.dondeCae.filter { !it.legendario && it.por100 > 0 }.forEach { m.getOrPut(it.mapa) { ArrayList() } += o to it.por100 * o.ventaNpc }
        }
        val r = m.mapValues { (_, l) -> l.sortedByDescending { it.second } }
        cacheVenta = DropsDelServidor.version to r
        return r
    }

    fun buscar(texto: String, max: Int = 12): List<Objeto> {
        val t = sinAcentos(texto).trim()
        if (t.length < 2) return emptyList()
        val partes = t.split(Regex("\\s+"))
        return objetos.asSequence()
            .filter { o -> o.dondeCae.isNotEmpty() && partes.all { o.claveBusqueda.contains(it) } }
            .sortedWith(compareBy({ !sinAcentos(it.nombre).startsWith(t) && !sinAcentos(it.nombrePt).startsWith(t) }, { it.nombre.length }))
            .take(max).toList()
    }

    companion object {
        /** La chance del botín en la Guarida de los Jefes (v1.238): «soltam itens com metade da chance» (texto del juego). */
        const val FACTOR_GUARIDA = 0.5

        fun delRecurso(): DatosDelJuego {
            val texto = DatosDelJuego::class.java.getResourceAsStream("/roidle/nucleo/juego.json")?.bufferedReader()?.readText()
                ?: error("No viene juego.json dentro de la app")
            return desdeTexto(texto)
        }

        fun desdeTexto(texto: String): DatosDelJuego {
            val j = JSONObject(texto)
            // Las tablas de cada clase del motor del juego (v1.188): bono por nivel de clase, EXP de clase, HP y SP base.
            j.optJSONObject("clasesMotor")?.let { ClasesDelMotor.tabla = ClasesDelMotor.leerTodas(it) }
            val mapas = HashMap<String, InfoMapa>()
            j.optJSONObject("mapas")?.let { m ->
                m.keys().forEach { k ->
                    val o = m.getJSONObject(k)
                    val sp = o.optJSONArray("sp")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONArray(it) }.map { it.getInt(0) to it.getInt(1) } } ?: emptyList()
                    mapas[k] = InfoMapa(o.optString("n", k), o.optInt("hp"), o.optInt("zn"), if (o.isNull("ab")) null else o.optInt("ab"), sp, o.optInt("pc"),
                        o.optInt("rs"), o.optInt("cv") == 1)
                }
            }
            val objs = ArrayList<Objeto>()
            val a = j.optJSONArray("objetos") ?: JSONArray()
            for (i in 0 until a.length()) {
                val o = a.getJSONArray(i)
                val donde = o.optJSONArray(4)?.let { d ->
                    // La de las cartas (estimada) viene con 1 en 10 000: va con la del Álbum (v1.223).
                    (0 until d.length()).map { x -> d.getJSONArray(x).let { DondeCae(it.getString(0), it.optDouble(1) * (if (it.optInt(3) == 2) PilotoDeCartas.TASA_CARTA_COMUN else 1.0),
                        it.optDouble(2), it.optInt(3) == 1, it.optInt(3) == 2) } }
                } ?: emptyList()
                val equipo = o.optJSONArray(6)?.let { e -> Equipo(e.getString(0), e.optInt(1, 1), e.optInt(2) == 1, e.optInt(3), e.optInt(4), e.optString(5),
                    e.optInt(6), e.optJSONArray(7)?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList(), e.optInt(8), e.optInt(9), e.optString(10),
                    soloTrascendidas = e.optInt(11) == 1, soloNormales = e.optInt(11) == 2) }
                val tiendas = o.optJSONArray(7)?.let { t -> (0 until t.length()).map { t.getString(it) } } ?: emptyList()
                val bonus = o.optJSONObject(10)?.let { b -> b.keys().asSequence().associateWith { k -> b.optInt(k) }.filterValues { it != 0 } } ?: emptyMap()
                // Lo que depende del refino, de los atributos… (v1.354): aquí, lo seguro (a +0 y sin saber de quién).
                val guion = GuionDeEfectos.leer(o.optJSONObject(11)?.optString("s"))
                val seguro = guion?.efectos(GuionDeEfectos.Contexto(0, null, equipo?.armaTipo.orEmpty()))
                objs += Objeto(o.getInt(0), o.optString(1), o.optString(2), o.optString(3), donde, o.optInt(5, 0), equipo, tiendas, o.optInt(8, 0), o.optInt(9, 0),
                    seguro?.let(Conjuntos::bonos) ?: bonus, if (guion != null) seguro?.takeIf { !it.vacio } else Efectos.leer(o.optJSONObject(11)), guion)
            }
            // Las armas del Eden (la Guitarra I entre ellas) vienen en juego.json desde la v1.172 (herramientas/eden-del-motor.py).
            val builds = j.optJSONArray("builds")?.let { b -> (0 until b.length()).map { Build.leer(b.getJSONObject(it)) } } ?: emptyList()
            // Con lo que la wiki no publica y el motor del juego sí (v1.217): el retraso real de sus golpes, su esquiva, el corte de su daño
            // y lo que cambia en algunos mapas.
            val monMotor = j.optJSONObject("monstruosMotor")
            val mons = j.optJSONObject("monstruos")?.let { m -> m.keys().asSequence().associate { k -> k.toInt() to MonstruoInfo.leer(k.toInt(), m.getJSONArray(k), monMotor?.optJSONArray(k)) } } ?: emptyMap()
            val habs = j.optJSONObject("habilidades")?.let { m -> m.keys().asSequence().associate { k -> k.toInt() to HabilidadWiki.leer(k.toInt(), m.getJSONArray(k)) } } ?: emptyMap()
            // Cada build de la app con el equipo completo (por fase y ranura) de la build oficial del juego de su clase.
            val oficiales = BuildsOficiales.leer(j.optJSONArray("buildsOficiales"))
            val porIdObj = objs.associateBy { it.id }
            // Y las calculadas con el motor del juego (reemplazan a las de su mismo id; las nuevas se agregan): ya traen su equipo.
            // Sin lo que nadie de su camino puede ponerse (v1.346: el Manto del Hechicero, el Yelmo del Herrero…), antes y después de completarlas.
            val objetoDe = { id: Int -> porIdObj[id] ?: ArmasReferencia.objetos[id] }
            val conCalculadas = BuildsCalculadas.aplicar(BuildsClases.ampliar(BuildsPistolero.ampliar(builds)), j.optJSONArray("buildsCalculadas"))
                .map { DirectorDeEquipo.sinLoAjeno(it, objetoDe) }
            // Y con lo que mide mejor con el motor en cada ranura, delante (v1.350).
            val completas = EquipoMedido.aplicar(BuildsOficiales.completar(conCalculadas, oficiales, objetoDe), EquipoMedido.leer(j.optJSONObject("equipoMedido")))
                .map { DirectorDeEquipo.sinLoAjeno(it, objetoDe) }
            // Y lo que sigue después del renacimiento (v1.239), ya con el equipo de la base, que la parte trascendida hereda.
            // Las habilidades de cada build y de su parte trascendida, con el nombre que les da el juego en español (v1.240).
            val nombresHab = j.optJSONObject("nombresHabilidades")?.let { m -> m.keys().asSequence().mapNotNull { k -> k.toIntOrNull()?.let { it to m.optString(k) } }
                .filter { it.second.isNotBlank() }.toMap() } ?: emptyMap()
            // Y sus textos (nombre, por qué, cuidados, equipo, cálculos), con los nombres de habilidades y clases del juego (v1.242).
            val clases = ClaseDelJuego.leerTodas(j.optJSONArray("clases"))
            val nombres = NombresDelJuego(nombresHab, clases.values.associate { it.job to it.nombreEs }) { mons[it]?.nombre }
            val todas = nombres.corregir(BuildsTrascendidas.aplicar(completas, j.optJSONArray("buildsTrascendidas")).map { it.conNombresOficiales(nombresHab) })
            // Y las oficiales enteras (v1.385), con el nombre de cada habilidad en el juego en español. Sus textos ya vienen con los nombres del juego
            // (herramientas/oficiales-es.json, a mano): BuildsOficialesV385Test lo comprueba, y no se corrigen cada vez que abre la app.
            val oficialesEnteras = BuildsOficiales.builds(j.optJSONArray("buildsOficiales"), nombresHab).map { b ->
                DirectorDeEquipo.sinLoAjeno(b, objetoDe).let { x -> x.trascendida?.let { t -> x.copy(trascendida = DirectorDeEquipo.sinLoAjeno(t, objetoDe)) } ?: x }
                    .let { x -> BuildsOficiales.conDosArmas(x, objetoDe) }
            }
            return DatosDelJuego(mapas, objs, todas, TablaDeRefino.leer(j.optJSONObject("refino")), mons, TablasDeCombate.leer(j.optJSONObject("combate")), Traductor.leer(j.optJSONObject("traduccion")), habs,
                j.optJSONArray("tiendas")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { Tienda.leer(it) } } ?: emptyList(),
                j.optJSONArray("materialesMejora")?.let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() } ?: emptySet(),
                j.optJSONArray("paraMisiones")?.let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() } ?: emptySet(),
                j.optJSONArray("expBase")?.let { a -> (0 until a.length()).map { a.getLong(it) } } ?: emptyList(),
                j.optJSONArray("puntosPorNivel")?.let { a -> (0 until a.length()).map { a.getInt(it) } } ?: emptyList(),
                j.optJSONArray("pasivas")?.let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() } ?: emptySet(),
                clases,
                j.optJSONArray("expBaseTrans")?.let { a -> (0 until a.length()).map { a.getLong(it) } } ?: emptyList(),
                Culinaria.leer(j.optJSONArray("culinaria")),
                Conjuntos.leer(j.optJSONArray("conjuntos")),
                j.optJSONArray("cartasDeArma")?.let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() } ?: emptySet(),
                oficialesEnteras)
        }
    }
}

fun sinAcentos(s: String): String =
    java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

/**
 * Elige mapas para un objetivo, entre los que tu nivel ya abre. Usa el catálogo del servidor (nivel
 * que abre, EXP promedio, tabla de EXP por diferencia de nivel, jugadores en el mapa) y lo que trae
 * la app de la wiki (HP promedio, zeny por 100 monstruos, dónde cae cada objeto).
 *
 * No sabe tu build ni tu equipo: ordena por lo que rinde cada golpe (EXP o zeny frente al HP de los
 * monstruos) y castiga los mapas con monstruos muy por encima de tu nivel.
 */
object Recomendador {
    /** MEJORA: materiales para mejorar equipo (refino, Eden, forja: Elunium, Oridecon, sus minerales, piedras elementales…). */
    enum class Meta { EXP, ZENY, OBJETO, MEJORA }

    /** Materiales de mejora: los del juego (refino, Eden, forja) y los de refino «enriquecidos» y de alto nivel. */
    fun materialesMejora(datos: DatosDelJuego): Set<Int> = datos.materialesMejora + setOf(756, 757, 984, 985, 1010, 1011, 7619, 7620, 6223, 6224)

    /**
     * Cuántos de cada material de mejora caen por hora en [mapa] con [abates] por hora: por monstruo, su parte de los abates
     * (cuántos hay de él, sin los que se evitan ni jefes) × la probabilidad de cada material (en la Guarida, a la mitad; v1.238).
     */
    fun materialesPorHora(mapa: String, abates: Double, datos: DatosDelJuego, evitar: Set<Int> = emptySet()): Map<Int, Double> {
        val spawn = datos.mapas[mapa]?.spawn.orEmpty().mapNotNull { (id, n) -> datos.monstruo(id, mapa)?.takeIf { !it.jefe && id !in evitar }?.let { it to n } }
        val total = spawn.sumOf { it.second }.toDouble()
        if (total <= 0 || abates <= 0) return emptyMap()
        val mats = materialesMejora(datos)
        val out = HashMap<Int, Double>()
        for ((m, n) in spawn) for ((item, ch) in m.drops) if (item in mats && ch > 0) out[item] = (out[item] ?: 0.0) + abates * n / total * ch / 10000.0
        return out
    }

    data class Sugerencia(
        val mapa: String,
        val nombre: String,
        val puntaje: Double,
        val valor: String,
        val detalle: String,
        val dificultad: String,
        val jugadores: Int,
        /** Con tus números de combate: la simulación completa (abates, EXP, zeny, riesgo). */
        val rendimiento: Rendimiento? = null,
        /** Con tu grupo conectado: lo que rinde el grupo cazando junto (EXP de cada uno, riesgo del tanque). */
        val grupo: CazaEnGrupo.Resultado? = null,
        /** MEJORA: materiales por hora (objeto, cuántos) de más a menos valor, y lo que valen al NPC por hora. */
        val materiales: List<Pair<Int, Double>> = emptyList(),
        val valorMateriales: Double = 0.0,
    ) {
        /** Para no morir: sin simulación, por nivel; con ella, por el daño que recibes (en grupo, el del tanque). */
        val sinRiesgo: Boolean get() = (grupo?.riesgo ?: rendimiento?.riesgo)?.let { it.orden <= Riesgo.POCIONES.orden } ?: (dificultad == "muy fácil" || dificultad == "parejo")
    }

    fun dificultad(nivelMedio: Double, nivel: Int): String {
        val d = nivelMedio - nivel
        return when {
            d <= -10 -> "muy fácil"
            d <= 3 -> "parejo"
            d <= 6 -> "exigente"
            else -> "difícil"
        }
    }

    private fun castigo(nivelMedio: Double, nivel: Int): Double {
        val d = nivelMedio - nivel
        return when {
            d <= 3 -> 1.0
            d <= 6 -> 0.6
            else -> 0.2
        }
    }

    private fun castigoPorGente(jugadores: Int): Double = when {
        jugadores >= 300 -> 0.75
        jugadores >= 100 -> 0.9
        else -> 1.0
    }

    /** Cuánto pesa el riesgo en el orden: lo mortal casi nunca se propone. */
    private fun pesoRiesgo(r: Riesgo) = when (r) { Riesgo.SEGURO -> 1.0; Riesgo.POCIONES -> 0.95; Riesgo.ARRIESGADO -> 0.35; Riesgo.MORTAL -> 0.02 }

    private fun miles(v: Double) = "%,.0f".format(v)

    /**
     * Con [yo] (tus números de combate), simula cada mapa abierto con [MotorDeCaza] y ordena por lo que
     * rinde por hora; sin ellos, usa la estimación por nivel de antes.
     */
    fun sugerir(
        meta: Meta, nivel: Int, catalogo: Catalogo, datos: DatosDelJuego, objetoId: Int? = null, max: Int = 10,
        yo: Luchador? = null, pocion: Pocion? = null, calibracion: Double = 1.0,
        habilidades: List<HabilidadOfensiva>? = null, spMax: Int = 0,
        /** Tu grupo conectado (tú primero): si viene, los mapas se ordenan por lo que rinde el grupo junto. */
        grupo: List<CazaEnGrupo.Miembro>? = null, expRepartida: Boolean = true,
        /** Los monstruos que ignoras en BOT: el bot no los ataca, no cuentan. */
        evitarBase: Set<Int> = emptySet(),
        /** El nivel del que menos tiene en tu grupo ([AccesoDelGrupo.nivel]): no se proponen mapas que abran por encima. */
        nivelDeAcceso: Int = nivel,
        /** Su mochila y su zeny (v1.357): con ellos, en cada mapa cuenta con la munición que la app le pondría ahí ([ArmaQueCae.conSuMunicion]). */
        mochila: List<EnMochila>? = null, zeny: Long? = null,
    ): List<Sugerencia> {
        val tope = minOf(nivel, nivelDeAcceso)
        if (yo != null && datos.combate != null && datos.monstruos.isNotEmpty()) {
            val l = simular(meta, nivel, catalogo, datos, objetoId, yo, pocion ?: Pociones.de(emptyList(), datos), calibracion, habilidades, spMax, grupo?.takeIf { it.size > 1 }, expRepartida, evitarBase, tope,
                mochila, zeny)
            if (l.isNotEmpty()) return l.take(max)
        }
        val abiertos = catalogo.mapas.filter { it.nivelQueAbre <= tope && it.monstruos.isNotEmpty() && !it.region.startsWith("Covil") }
        val lista = when (meta) {
            Meta.EXP, Meta.ZENY -> abiertos.mapNotNull { m ->
                val info = datos.mapas[m.id] ?: return@mapNotNull null
                val hp = info.hpPromedio.takeIf { it > 0 } ?: return@mapNotNull null
                val gente = catalogo.jugadores[m.id] ?: 0
                val tasa = catalogo.tasaExp(Math.round(m.nivelMedio - nivel).toInt())
                // Con la etapa de EXP de su nivel, como el motor (v1.186).
                val etapa = datos.combate?.etapaExp(nivel) ?: 100
                val expReal = m.expBase * tasa / 100.0 * etapa / 100.0
                val base = if (meta == Meta.EXP) expReal / hp else (info.zenyPor100 / 100.0) / hp
                if (base <= 0) return@mapNotNull null
                Sugerencia(
                    mapa = m.id, nombre = m.nombre,
                    puntaje = base * castigo(m.nivelMedio, nivel) * castigoPorGente(gente),
                    valor = if (meta == Meta.EXP) "${fmt(expReal)} EXP por monstruo" else "≈ ${fmt(info.zenyPor100.toDouble())} z por 100 monstruos (vendiendo el botín al NPC)",
                    detalle = "Monstruos Nv ${m.nivelMin}–${m.nivelMax} · HP prom. $hp · " + if (meta == Meta.EXP) "recibes el ${tasa * etapa / 100}% de su EXP (por la diferencia de nivel y la etapa de tu nivel)"
                        else "más deja: " + datos.ventaPorMapa(m.id).take(3).joinToString(", ") { (o, z) -> "${o.nombre} ${fmt(z)} z" }.ifEmpty { "—" },
                    dificultad = dificultad(m.nivelMedio, nivel), jugadores = gente,
                )
            }
            Meta.MEJORA -> emptyList() // sin tus números no se puede simular cuántos abates por hora
            Meta.OBJETO -> {
                val obj = datos.objetos.firstOrNull { it.id == objetoId } ?: return emptyList()
                obj.dondeCae.mapNotNull { dc ->
                    val m = catalogo.mapa(dc.mapa) ?: return@mapNotNull null
                    if (m.nivelQueAbre > tope) return@mapNotNull null
                    val gente = catalogo.jugadores[m.id] ?: 0
                    val base = if (dc.legendario) dc.partePct / 1000.0 else dc.por100
                    Sugerencia(
                        mapa = m.id, nombre = m.nombre,
                        puntaje = base * castigo(m.nivelMedio, nivel) * castigoPorGente(gente),
                        valor = if (dc.legendario) "${fmt(dc.partePct)}% del mapa lo suelta (legendario)" else if (dc.estimado) "carta: ~1 de cada ${fmt(100 / dc.por100.coerceAtLeast(0.0001))} monstruos (tasa estimada)" else "${fmt(dc.por100)} por cada 100 monstruos",
                        detalle = "Monstruos Nv ${m.nivelMin}–${m.nivelMax} · abre en Nv ${m.nivelQueAbre}",
                        dificultad = dificultad(m.nivelMedio, nivel), jugadores = gente,
                    )
                }
            }
        }
        return lista.sortedByDescending { it.puntaje }.take(max)
    }

    /** Los materiales de más a menos valor por hora (cuántos × precio al NPC). */
    private fun ordenarMateriales(m: Map<Int, Double>, datos: DatosDelJuego): List<Pair<Int, Double>> =
        m.entries.sortedByDescending { it.value * (datos.objeto(it.key)?.ventaNpc ?: 0) }.map { it.key to it.value }

    private fun textoMateriales(m: Map<Int, Double>, datos: DatosDelJuego): String {
        val l = ordenarMateriales(m, datos)
        val valor = m.entries.sumOf { (id, n) -> n * (datos.objeto(id)?.ventaNpc ?: 0) }
        return "≈ ${miles(valor)} z/h en materiales de mejora: " + l.take(4).joinToString(" · ") { (id, n) -> "${datos.objeto(id)?.nombre ?: "#$id"} ${if (n >= 10) miles(n) else "%.1f".format(n)}/h" }
    }

    private fun simular(meta: Meta, nivel: Int, catalogo: Catalogo, datos: DatosDelJuego, objetoId: Int?, yo: Luchador, pocion: Pocion, calibracion: Double,
                        habilidades: List<HabilidadOfensiva>?, spMax: Int, grupo: List<CazaEnGrupo.Miembro>? = null, expRepartida: Boolean = true,
                        evitarBase: Set<Int> = emptySet(), tope: Int = nivel, mochila: List<EnMochila>? = null, zeny: Long? = null): List<Sugerencia> {
        val abiertos = catalogo.mapas.filter { it.nivelQueAbre <= tope && it.monstruos.isNotEmpty() && !it.region.startsWith("Covil") }
        return abiertos.mapNotNull { m ->
            val info = datos.mapas[m.id] ?: return@mapNotNull null
            val evitar = if (meta == Meta.OBJETO && objetoId != null) {
                val sueltan = info.spawn.map { it.first }.filter { id -> datos.monstruos[id]?.drops?.any { it.first == objetoId } == true }.toSet() +
                    m.monstruos.filter { objetoId in it.drops }.map { it.id }
                if (sueltan.isEmpty()) return@mapNotNull null
                info.spawn.map { it.first }.filter { it !in sueltan }.toSet()
            } else evitarBase
            val ahi = mochila?.let { ArmaQueCae.conSuMunicion(yo, it, it, m.id, datos, evitar, zeny).first } ?: yo
            val r = MotorDeCaza.rendimiento(m.id, ahi, datos, catalogo, evitar, pocion, calibracion, objetoId, habilidades, spMax) ?: return@mapNotNull null
            // En grupo: lo que rinde el grupo junto (EXP total con el bono de reparto, botín de todos, riesgo del tanque).
            val g = grupo?.let { CazaEnGrupo.rendimiento(m.id, it, datos, catalogo, expRepartida, calibracion, evitar) }
            if (grupo != null && g != null) {
                val objetoG = if (r.abatesHora > 0) r.objetoHora * g.abatesHora / r.abatesHora else 0.0
                val matsG = if (meta == Meta.MEJORA) materialesPorHora(m.id, g.abatesHora, datos, evitar) else emptyMap()
                val valorMatsG = matsG.entries.sumOf { (id, n) -> n * (datos.objeto(id)?.ventaNpc ?: 0) }
                val baseG = when (meta) { Meta.EXP -> g.expHora.values.sum(); Meta.ZENY -> g.zenyHoraGrupo; Meta.OBJETO -> objetoG; Meta.MEJORA -> valorMatsG }
                if (baseG <= 0) return@mapNotNull null
                val cada = g.expHora.entries.joinToString(" · ") { "${it.key} ${miles(it.value)}" }
                val valorG = when (meta) {
                    Meta.EXP -> "Grupo de ${grupo.size}: ≈ ${miles(baseG)} EXP/h entre todos" + (if (g.repartida) " (repartida con bono)" else " (por daño)") + " · $cada"
                    Meta.ZENY -> "Grupo de ${grupo.size}: ≈ ${miles(baseG)} z/h vendiendo al NPC entre todos" +
                        (if (g.guardadoHoraGrupo >= 1) " (+ ${miles(g.guardadoHoraGrupo)} z/h en lo que guardas)" else "") + " · EXP: $cada"
                    Meta.OBJETO -> "Grupo de ${grupo.size}: ≈ ${fmt(objetoG)} por hora" + if (objetoG > 0) " (uno cada ${tiempo(3600 / objetoG)})" else ""
                    Meta.MEJORA -> "Grupo de ${grupo.size}: " + textoMateriales(matsG, datos)
                }
                return@mapNotNull Sugerencia(
                    mapa = m.id, nombre = info.nombre.ifBlank { m.nombre }, puntaje = baseG * pesoRiesgo(g.riesgo),
                    valor = valorG, detalle = "${miles(g.abatesHora)} monstruos/h en grupo · Monstruos Nv ${m.nivelMin}–${m.nivelMax}",
                    dificultad = g.riesgo.texto + " (para el tanque)", jugadores = catalogo.jugadores[m.id] ?: 0, rendimiento = r, grupo = g,
                    materiales = ordenarMateriales(matsG, datos), valorMateriales = valorMatsG,
                )
            }
            val mats = if (meta == Meta.MEJORA) materialesPorHora(m.id, r.abatesHora, datos, evitar) else emptyMap()
            val valorMats = mats.entries.sumOf { (id, n) -> n * (datos.objeto(id)?.ventaNpc ?: 0) }
            val base = when (meta) { Meta.EXP -> r.expHora; Meta.ZENY -> r.zenyHora; Meta.OBJETO -> r.objetoHora; Meta.MEJORA -> valorMats }
            if (base <= 0) return@mapNotNull null
            val valor = when (meta) {
                Meta.EXP -> "≈ ${miles(r.expHora)} EXP/h · ${miles(r.expClaseHora)} de clase"
                Meta.ZENY -> "≈ ${miles(r.zenyHora)} z/h vendiendo al NPC" + (if (r.costoPocionesHora >= 1) " (ya restadas ${miles(r.costoPocionesHora)} z de pociones)" else "") +
                    (if (r.guardadoHora >= 1) " · + ${miles(r.guardadoHora)} z/h en lo que guardas (equipo, cartas, refino, valioso)" else "")
                Meta.OBJETO -> "≈ ${fmt(r.objetoHora)} por hora" + if (r.objetoHora > 0) " (uno cada ${tiempo(3600 / r.objetoHora)})" else ""
                Meta.MEJORA -> textoMateriales(mats, datos)
            }
            val detalle = buildString {
                append("${miles(r.abatesHora)} monstruos/h · ${fmt(r.segPorAbate)} s por monstruo")
                if (meta != Meta.ZENY) append(" · ${miles(r.zenyHora)} z/h")
                if (meta != Meta.EXP) append(" · ${miles(r.expHora)} EXP/h")
                append(" · Monstruos Nv ${m.nivelMin}–${m.nivelMax}")
            }
            Sugerencia(
                mapa = m.id, nombre = info.nombre.ifBlank { m.nombre },
                puntaje = base * pesoRiesgo(r.riesgo),
                valor = valor, detalle = detalle,
                dificultad = r.riesgo.texto + if (r.pocionesHora >= 1) " (~${miles(r.pocionesHora)} ${pocion.nombre}/h)" else "",
                jugadores = catalogo.jugadores[m.id] ?: 0, rendimiento = r,
                materiales = ordenarMateriales(mats, datos), valorMateriales = valorMats,
            )
        }.sortedByDescending { it.puntaje }
    }

    private fun tiempo(seg: Double): String = when {
        seg < 90 -> "${seg.toInt()} s"
        seg < 5400 -> "${(seg / 60).toInt()} min"
        else -> "%.1f h".format(seg / 3600)
    }

    /**
     * Para buscar un objeto en un mapa: qué monstruos de ese mapa lo sueltan (atacar) y cuáles no
     * (ignorar), según el catálogo del servidor.
     */
    fun quienLoSuelta(catalogo: Catalogo, mapa: String, objetoId: Int): Pair<List<MonstruoDelMapa>, List<MonstruoDelMapa>> {
        val m = catalogo.mapa(mapa) ?: return emptyList<MonstruoDelMapa>() to emptyList()
        return m.monstruos.partition { objetoId in it.drops }
    }

    private fun fmt(v: Double): String = if (v >= 100) "%,.0f".format(v) else if (v >= 1) "%.1f".format(v) else "%.2f".format(v)
}
