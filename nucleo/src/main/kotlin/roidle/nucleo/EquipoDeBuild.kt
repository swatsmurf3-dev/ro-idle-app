package roidle.nucleo

/**
 * El equipo de la build, ranura por ranura, para un personaje en su nivel: qué ya lleva puesto, qué tiene en la mochila
 * para ponerse, qué se compra en una tienda de la plaza de Prontera (donde la app sabe caminar hasta el NPC) y qué solo
 * cae de monstruos (queda como objetivo, con dónde cae). El arma no se decide aquí: la elige el cálculo de EXP/h del
 * director de equipo (con el tipo de arma de la build). Las cartas se muestran como objetivo; desde la v1.185 la sesión encaja
 * sola las de la build en la pieza que lleva ([Encaje]: no se pueden sacar después).
 *
 * Reglas para no empeorar nada: lo que ya es de esta fase o de una siguiente se queda; una pieza con cartas que no son de la build, o con la
 * carta que se queda en ella, no se quita ([Encaje.fija]; v1.382: con una de paso, sí, contando lo que vale); una pieza fuera de la build que
 * rinde más (defensa con refino y bonos) se queda; con arma de dos manos no hay escudo.
 */
object EquipoDeBuild {
    /**
     * [PREPARAR] (v1.184): una pieza de la build que está en la mochila y rinde menos que la puesta, pero la supera refinada con
     * pasos seguros: se refina ahí hasta [Linea.refinarA] y, al superarla, se pone (pasa a [EN_MOCHILA]). Antes se ponía a +0 y se
     * refinaba puesta: un rato con una pieza peor, y la puesta seguía recibiendo refinos aunque se iba a cambiar.
     */
    enum class Estado { PUESTO, EN_MOCHILA, COMPRAR, CAE, OTRA_FUENTE, PIDE_NIVEL, SE_QUEDA, LO_DECIDE_EL_ARMA, PREPARAR }

    /**
     * Una ranura de la fase. [objeto]: la pieza que se pondría o la que falta; [indice]: en la mochila; [tienda]/[precio]:
     * dónde se compra; [ponerEn]: la ranura exacta (accesorios: 8 o 128); [vacia]: no lleva nada ahí.
     */
    data class Linea(val ranura: RanuraDeBuild, val pieza: PiezaDeBuild, val estado: Estado, val objeto: Int, val texto: String,
                     val indice: Int? = null, val tienda: Tienda? = null, val precio: Int = 0, val ponerEn: Int = 0, val vacia: Boolean = false,
                     /** Una pieza de la mochila que no es de la build (el equipo del Eden, lo que cayó) y rinde más que lo puesto. */
                     val fueraDeBuild: Boolean = false,
                     /**
                      * El refino al que hay que llevarla antes de ponérsela para que supere a la puesta ([Estado.PREPARAR], o la que se compra
                      * para eso: no se pone al salir de la tienda). 0 = se pone tal cual.
                      */
                     val refinarA: Int = 0,
                     /**
                      * Los lugares (máscara) del conjunto entero con el que va esta pieza (v1.368; el que decide la medida del motor de caza:
                      * [ConjuntosMedidos]). Sus piezas se ponen todas o ninguna ([DeLaMochila]): a medias no da su bono y pierde lo que llevaba.
                      */
                     val conConjunto: Int = 0)

    /** De dónde sale una pieza de fuera de la build (v1.230): la plaza de Prontera, o un monstruo común de un mapa que ya abre a su nivel. */
    enum class Fuente { TIENDA, CAE }

    /**
     * Lo mejor de fuera de la build que puede conseguir para una ranura (v1.230; [revisar] con calcularFuera). [valor]: lo que rinde para
     * él, sin sus encajes (las cartas solo se encajan en las piezas de la build) y con los conjuntos que completa; [frente]: lo que supera
     * (lo puesto, o lo que la guía se pone o compra ahí, de la build con su preferencia; lo que cae, también lo de la build que cae en un
     * mapa que ya abre); [sale]: lo puesto que deja (en su ranura; un casco de arriba y medio, también el del medio); [ranuras]: las que
     * ocupa. De tienda, [tienda] y [precio]; si cae, [mapa] (donde más cae de los que ya abren) y [por100] (por cada 100 monstruos).
     */
    data class Alcanzable(val itemId: Int, val ranura: RanuraDeBuild, val fuente: Fuente, val valor: Double, val frente: Double,
                          val sale: List<EnMochila>, val ranuras: Int, val tienda: Tienda? = null, val precio: Int = 0,
                          val mapa: String? = null, val por100: Double = 0.0,
                          /**
                           * Rinde más por las runas con las que cae (v1.340; [RunasQueCaen]): sin contarlas no se buscaría. [valor] ya las lleva.
                           */
                          val porRunas: Boolean = false)

    data class Revision(val build: Build, val fase: EquipoDeFase, val lineas: List<Linea>, val cartas: List<String>,
                        /** Lo mejor de fuera de la build por ranura (v1.230; vacío si no se pidió): una por fuente y ranura. */
                        val fuera: List<Alcanzable> = emptyList(),
                        /**
                         * Lo de la fase siguiente que se compra de antemano (v1.233; [ADELANTO_NIVELES]): compras ([Estado.COMPRAR]) que van
                         * después de las de la fase de ahora ([DirectorDeEquipo.planDeLaBuild]). No cuentan en [faltan].
                         */
                        val adelanto: List<Linea> = emptyList(),
                        /** Las piezas del Edén que lleva puestas (v1.349), con el nombre del juego: de los cursos, sin refino, encajes ni runas. */
                        val delEden: List<String> = emptyList()) {
        val faltan: Int get() = lineas.count { it.estado !in setOf(Estado.PUESTO, Estado.SE_QUEDA, Estado.LO_DECIDE_EL_ARMA) }
        /**
         * «equipo completo» solo si lo es (v1.349, Angel: «algunos tienen mayormente piezas del Edén y la app dice que ya tienen su equipo
         * completo»): con piezas del Edén puestas, dice cuántas y que la tienda no tiene nada mejor. Lo que las supera cae de monstruos (lo que
         * se busca va en «Farmear el equipo»).
         */
        fun titulo(): String {
            val n = delEden.size
            return "Build ${build.nombre} · fase ${fase.nombre} (nv ${fase.desde}–${fase.hasta}): " + when {
                n > 0 && faltan == 0 -> "nada mejor por comprar, pero todavía lleva $n ${if (n == 1) "pieza" else "piezas"} del Edén " +
                    "(${delEden.joinToString(", ")}): lo que las supera no se vende, cae de monstruos o de MVP"
                n > 0 -> "${faltanEnPalabras()} y lleva $n del Edén (${delEden.joinToString(", ")})"
                faltan == 0 -> "equipo completo"
                else -> faltanEnPalabras()
            }
        }
        private fun faltanEnPalabras() = if (faltan == 1) "falta 1 pieza" else "faltan $faltan piezas"
    }

    /**
     * A cuántos niveles de la fase siguiente se empieza a comprar lo suyo (v1.233; [Revision.adelanto]): con lo que sobra después de lo de
     * la fase de ahora, para llegar con la pieza puesta y refinada en vez de esperar al nivel para comprarla y refinarla.
     */
    const val ADELANTO_NIVELES = 3

    /** Lo que se prepara en la mochila: índice → refino al que se lleva, y las ranuras cuya pieza puesta se va a cambiar. */
    data class Preparacion(val piezas: Map<Int, Int>, val reemplazar: Long)

    /**
     * De una revisión, las piezas de la mochila que se refinan antes de ponérselas ([Estado.PREPARAR]) y las ranuras que ocuparán: lo
     * puesto ahí ya no se refina (se va a cambiar; refinarlo era tirar material).
     */
    fun preparacion(r: Revision?, datos: DatosDelJuego, comprar: (Linea) -> Boolean = { false }): Preparacion {
        val l = r?.lineas.orEmpty().filter { it.estado == Estado.PREPARAR && it.indice != null && it.refinarA > 0 }
        // Lo puesto en la ranura de una compra ya decidida tampoco se refina (v1.200: antes la forja lo subía minutos antes de cambiarlo,
        // y si quedaba por encima de la nueva, a esa había que refinarla también). [comprar] dice cuáles: la app sabe si le alcanza y si
        // ya se intentó hoy (una compra que no sale no deja sin refinar lo puesto).
        val compras = (r?.lineas.orEmpty() + r?.adelanto.orEmpty()).filter { it.estado == Estado.COMPRAR && !it.vacia && comprar(it) }
        return Preparacion(l.associate { it.indice!! to it.refinarA },
            (l + compras).fold(0L) { m, x -> m or (x.ponerEn.takeIf { it != 0 } ?: datos.objeto(x.objeto)?.equipo?.donde ?: 0).toLong() })
    }

    /**
     * Dónde va primero el refino arriesgado (v1.233; [PlanDeRefino.evaluar] con `primero`), por objeto y ranura (la máscara de lo puesto):
     * - el arma del que pega ([apoyo] = false): es lo que más sube su daño;
     * - lo definitivo: la pieza que su build deja hasta el final (está en la lista de su ranura en la última fase y, con [datos], ninguna
     *   de las que esa lista pone antes se vende en Prontera: si se vende, la compra la cambia), o la de una ranura que ninguna fase desde
     *   la de ahora pide. Las Botas del Cruzado son definitivas (las Botas de Vidar de la última fase no se venden); sus Gafas de
     *   Protección no (la última fase pone antes el Yelmo, que sí).
     * Lo que se cambia en una fase siguiente va después: el nivel que suba con riesgo se pierde al cambiarla. Lo de la mochila, nunca (ahí
     * solo hay pasos seguros). Sin build con su equipo por fase, null: todo por igual.
     */
    fun refinoPrimero(build: Build?, nivel: Int, apoyo: Boolean, datos: DatosDelJuego? = null): ((Int, Long) -> Boolean)? {
        val fases = build?.equipoCompleto?.takeIf { it.isNotEmpty() } ?: return null
        val actual = build.equipoEn(nivel) ?: return null
        val ultima = fases.last()
        val desdeAhora = fases.filter { it.desde >= actual.desde }
        // El lugar del escudo es del escudo o, en las builds de dos armas, de la segunda (v1.385).
        val sinUsar = if (desdeAhora.any { f -> f.piezas.any { it.ranura == RanuraDeBuild.SEGUNDA_ARMA } }) RanuraDeBuild.ESCUDO else RanuraDeBuild.SEGUNDA_ARMA
        fun seQueda(p: PiezaDeBuild, itemId: Int): Boolean {
            val i = p.todas.indexOf(itemId)
            return i >= 0 && (datos == null || p.todas.take(i).none { tiendaEnProntera(it, datos) != null })
        }
        return { itemId, ranura ->
            when {
                ranura == 0L -> false
                ranura and 2L != 0L -> !apoyo
                else -> RanuraDeBuild.values().filter { it != RanuraDeBuild.ARMA && it != RanuraDeBuild.MUNICION && it != sinUsar && it.mascara.toLong() and ranura != 0L }
                    .any { r -> ultima.piezas.any { it.ranura == r && seQueda(it, itemId) } || desdeAhora.none { f -> f.piezas.any { it.ranura == r } } }
            }
        }
    }

    /** Lo que vale una pieza para no cambiarla por una peor: defensa (con refino) y bonos del juego, aproximados. */
    fun valor(o: DatosDelJuego.Objeto?, refino: Int = 0): Double = valorSinPesos(o, refino, null)

    private fun valorSinPesos(o: DatosDelJuego.Objeto?, refino: Int, quien: Quien?): Double {
        o ?: return 0.0
        val e = o.equipo
        return (e?.def ?: 0) + refino * 0.7 + valorDeBonos(bonosDe(o, refino, quien)) + (e?.huecos ?: 0) * 0.5
    }

    /**
     * Los bonos de una pieza, con lo que protege de los golpes neutros aunque la ficha de la wiki no lo diga (v1.349): el motor del juego le da
     * 15 % al Manto de Vali, y su ficha no trae ningún bono; la app lo valoraba solo por su DEF y no lo buscaba.
     */
    private fun bonosDe(o: DatosDelJuego.Objeto, refino: Int, quien: Quien?): Map<String, Int> {
        // Con lo que da a ese refino y a quien la lleva, si depende de eso (v1.354).
        val b = o.bonusDe(refino, quien)
        val neutro = o.efectosDe(refino, quien)?.relem?.getOrNull(0) ?: 0
        return if (neutro <= 0 || "neutro%" in b || o.equipo == null) b else b + ("neutro%" to neutro)
    }

    /**
     * Lo que valen unos bonos (las claves de los datos del juego), en las unidades de [valor]: DEF 1 = 1. Lo usan la pieza y sus runas
     * ([Runas.valor]), para que una runa de DEF +2 valga lo mismo que DEF +2 en la pieza.
     */
    fun valorDeBonos(b: Map<String, Int>): Double {
        fun v(k: String) = (b[k] ?: 0).toDouble()
        val atributos = listOf("for", "agi", "vit", "int", "des", "sor").sumOf { v(it) }
        // La regeneración de HP y SP (lo que separa las Botas Valhalla de Iniciante, Intermedias y Avanzadas, DEF 2 las tres) y
        // el daño neutro que se quita (las capas del Eden: −10 %, casi todo golpe de monstruo es neutro; la mitad de lo que
        // valdría en DEF, por prudencia). Antes no contaban y esas piezas parecían iguales o peores de lo que son.
        // v1.224: la regeneración también con las claves del motor del juego («regenSp%», «regenHp%»: la Carta Sohee, la Eggyra, el
        // Princípios da Magia); antes solo las de las Botas Valhalla («spreg%») contaban.
        return atributos + v("def") + v("hp%") * 0.5 + v("sp%") * 0.4 + v("mdef") * 0.3 +
            (v("flee") + v("hit") + v("crit") + v("atk")) * 0.3 + v("hp") / 100 + v("sp") / 20 + v("aspd%") * 0.5 +
            (v("hpreg%") + v("spreg%") + v("regenHp%") + v("regenSp%")) * 0.05 + v("neutro%") * 0.5
    }

    /**
     * Lo que vale una carta encajada (v1.224), en las unidades de [valor]: sus bonos ([valorDeBonos]) y, de lo que el motor del juego le
     * da aparte, lo que protege de los golpes: menos daño Neutro (Raydric) o de todo tamaño (Hodremlin) como «menos daño neutro»; menos
     * daño de una raza (Sapo de Thara), la cuarta parte (no todos los monstruos son de esa raza). Lo que suma contra una raza o un tamaño
     * (las cartas del arma) no cuenta aquí: el arma la elige el cálculo de EXP por hora. Nunca menos de 0: solo se encajan las cartas que
     * pide la build, y lo que dan para pegar (el ATK mágico % y el daño contra una raza de la Carta Obispo Decadente, que quita la mitad
     * del SP) esta cuenta no lo mide. Con su SP −50 % valía −20 y la guía le sacaba al Superaprendiz los Zapatos del Aprendiz [1] que la
     * build pone para esa carta: la carta no se encajaba nunca.
     */
    fun valorDeCarta(o: DatosDelJuego.Objeto?): Double = valorDeCartaSinPesos(o, null)

    private fun valorDeCartaSinPesos(o: DatosDelJuego.Objeto?, quien: Quien?): Double {
        o ?: return 0.0
        return maxOf(0.0, valorDeBonos(o.bonusDe(0, quien)) + protegeCarta(o, quien))
    }

    /** Lo que la carta protege aparte de sus bonos ([valorDeCarta]): menos daño Neutro o de todo tamaño, y la cuarta parte del de una raza. */
    private fun protegeCarta(o: DatosDelJuego.Objeto, quien: Quien?): Double {
        val e = o.efectosDe(0, quien)
        val neutro = maxOf(e?.relem?.getOrNull(0) ?: 0, e?.rtam?.minOrNull() ?: 0, e?.rtodo ?: 0)
        val raza = e?.rraza?.values?.maxOrNull() ?: 0
        // Los bonos que el motor ya trae como «neutro%» no se cuentan dos veces.
        return (if ("neutro%" in o.bonusDe(0, quien)) 0.0 else neutro * 0.5) + raza * 0.5 * 0.25
    }

    /**
     * Lo que vale una pieza para él (v1.225), con lo que vale cada bono para él ([perfil]: medido con el motor, [PesosDeRunas]), en puntos de
     * su DEF: la DEF de la pieza, su refino y sus encajes valen lo que un punto de DEF para él ([PerfilDeRunas.unidad]: lo de siempre para
     * quien recibe los golpes, la cuarta parte para los demás); cada bono, lo medido ([valorDeBonos]); el refino de un arma, el ATK y el MATQ que da (v1.337).
     * Sin pesos medidos, lo de siempre ([valor]). Antes un atributo valía 1, como un punto de DEF, para todos: al Cazador de DEX la Carta
     * Zerom (DEX +3) en el Cinturón [1] le valía lo mismo que el Rosario (SOR +2 y DEF mágica +5) y se quedaba con los dos Rosarios.
     */
    fun valor(o: DatosDelJuego.Objeto?, refino: Int, perfil: PerfilDeRunas?): Double {
        if (perfil?.pesos == null) return valorSinPesos(o, refino, perfil?.quien)
        o ?: return 0.0
        val e = o.equipo
        val u = perfil.unidad
        val refinado = if (e != null && e.donde and 2 != 0)
            refino * (Luchador.refinoArma(e.nivel) * perfil.peso("atk") + Luchador.matkPorRefino(e.armaTipo, e.nivel) * perfil.peso("matk")) else refino * 0.7 * u
        return ((e?.def ?: 0) + (e?.huecos ?: 0) * 0.5) * u + refinado + valorDeBonos(bonosDe(o, refino, perfil.quien), perfil)
    }

    /** [valorDeBonos] con lo que vale cada bono para él ([PerfilDeRunas.peso]; v1.225); sin pesos medidos, lo de siempre. */
    fun valorDeBonos(b: Map<String, Int>, perfil: PerfilDeRunas?): Double =
        if (perfil?.pesos == null) valorDeBonos(b) else b.entries.sumOf { (k, v) -> v * perfil.peso(k) }

    /** [valorDeCarta] con lo que vale cada bono para él (v1.225): lo que protege, en puntos de su DEF. Sin pesos medidos, lo de siempre. */
    fun valorDeCarta(o: DatosDelJuego.Objeto?, perfil: PerfilDeRunas?): Double {
        if (perfil?.pesos == null) return valorDeCartaSinPesos(o, perfil?.quien)
        o ?: return 0.0
        return maxOf(0.0, valorDeBonos(o.bonusDe(0, perfil.quien), perfil) + protegeCarta(o, perfil.quien) * perfil.unidad)
    }

    /**
     * Lo que vale la preferencia de la build entre sus piezas de una ranura (v1.224): la principal suma esto y la última nada (las de en
     * medio, en proporción); como un punto de DEF. Decide entre dos que rinden casi igual (la Maçã de Guilherme Tell, DES +3, y el
     * Turbante, DEF 3) sin pasar por encima de una que rinde claramente más (las Botas de Vidar, que la build pone detrás de las Botas).
     */
    const val PREFERENCIA = 1.0

    /**
     * Las cartas de la build que tiene sin encajar, por ranura (v1.224), con repetición (dos Espora para dos Cinturones): tantas como pide la fase
     * de ahora o la última ([aqui]; v1.382). En los accesorios, que son dos, menos las que ya llevan los puestos. Una pieza con encaje libre las
     * recibe ([Encaje.EnRanura.recibe]): con ellas se compara.
     */
    private fun cartasParaEncajar(build: Build, mochila: List<EnMochila>, aqui: (RanuraDeBuild) -> Encaje.EnRanura): Map<RanuraDeBuild, List<Int>> {
        val deLaBuild = build.equipoCompleto.flatMap { f -> f.cartas }
        val sueltas = mochila.filter { !it.equipado && it.cantidad > 0 && deLaBuild.any { c -> c.item == it.itemId } }.groupBy { it.itemId }
            .mapValues { (_, l) -> l.sumOf { it.cantidad } }
        if (sueltas.isEmpty()) return emptyMap()
        return deLaBuild.filter { it.item in sueltas }.map { it.ranura }.distinct().associateWith { r ->
            val e = aqui(r)
            val puestas = if (r != RanuraDeBuild.ACCESORIO) emptyList() else mochila.filter { it.equipado && it.puesto.toInt() and r.mascara != 0 }.flatMap { it.cartasPuestas }
            (e.ahora + e.finales).distinct().filter { it in sueltas }.flatMap { c ->
                val pide = maxOf(e.ahora.count { it == c }, e.finales.count { it == c })
                List(minOf(sueltas.getValue(c), (pide - puestas.count { it == c }).coerceAtLeast(0))) { c }
            }
        }.filterValues { it.isNotEmpty() }
    }

    /**
     * Con qué se valora cada bono para quien sigue [build] a [nivel]: lo medido con el motor ([Runas.perfilDe]) o [dado]. Sin saber quién es, el de
     * esa clase con los atributos que la build pide a su nivel (v1.354).
     */
    private fun perfilPara(build: Build, nivel: Int, clase: String?, datos: DatosDelJuego, dado: PerfilDeRunas? = null): PerfilDeRunas =
        (dado ?: Runas.perfilDe(build, datos)).let { p ->
            if (p.quien != null || clase == null) p else p.copy(quien = Quien(clase, nivel, 0, build.fase(nivel)?.objetivo ?: Atributos(1, 1, 1, 1, 1, 1))) }

    /** Lo que vale cada carta encajada para quien sigue [build] ([valorDeCarta]), como la cuenta la guía: con eso se elige cuál va primero (v1.382). */
    fun valorDeCartas(build: Build, nivel: Int, clase: String?, datos: DatosDelJuego): (Int) -> Double {
        val perfil = perfilPara(build, nivel, clase, datos)
        val valen = HashMap<Int, Double>()
        return { id -> valen.getOrPut(id) { valorDeCarta(datos.objeto(id), perfil) } }
    }

    /**
     * Cómo se comparan las piezas de la build entre sí (v1.224), para la guía ([revisar]) y para lo que se farmea ([paraFarmear]): lo que
     * rinde la pieza (con refino y runas), lo de sus cartas encajadas, lo de las cartas de la build que recibiría en sus encajes libres y la
     * preferencia de la build ([PREFERENCIA]).
     */
    private class Valoracion(val build: Build, val fase: EquipoDeFase, val nivel: Int, val mochila: List<EnMochila>, val datos: DatosDelJuego,
                             libresDadas: Map<RanuraDeBuild, List<Int>>? = null,
                             /** Lo que vale cada bono y cada runa para él; null = lo medido para su build ([Runas.perfilDe]). */
                             perfilDado: PerfilDeRunas? = null,
                             /** Su clase (v1.229): lo que suman los conjuntos según la clase ([Conjunto.para]). */
                             val clase: String? = null) {
        // Con lo que vale cada runa para él, medido con el motor si ya se midió (v1.223; [PesosDeRunas]); y cada bono de sus piezas y sus
        // cartas (v1.225). El mismo en las copias ([sinLasDe]): si se mide otra vez mientras tanto, la revisión no mezcla dos medidas.
        // Sin saber quién es, el de esa clase con los atributos que la build pide a su nivel (v1.354).
        val perfil = perfilPara(build, nivel, clase, datos, perfilDado)
        /** Un punto de DEF para él (v1.225; [PerfilDeRunas.unidad]): lo que valen la preferencia de la build y un encaje vacío. */
        private val unidad = perfil.unidad
        /** Lo que vale [o] a +[refino] (sin runas ni cartas) para él ([valor]). */
        fun vale(o: DatosDelJuego.Objeto?, refino: Int = 0) = valor(o, refino, perfil)
        /** Lo que protege [id] y [vale] no mira (v1.357; [protegeAparte]), para él. */
        fun aparte(id: Int) = protegeAparte(datos.objeto(id), perfil.quien) * unidad
        private val cartas = HashMap<Int, Double>()
        /** Lo que vale para él la carta [id] encajada ([valorDeCarta]). */
        fun carta(id: Int): Double = cartas.getOrPut(id) { valorDeCarta(datos.objeto(id), perfil) }
        private val ranuras = HashMap<RanuraDeBuild, Encaje.EnRanura>()
        /**
         * Qué cartas de la build van en cada pieza de [r] ([Encaje.EnRanura]; v1.382), lo mismo que se encaja. Con la fase que se compara: la
         * siguiente, si es la que se mira de antemano.
         */
        fun enRanura(r: RanuraDeBuild): Encaje.EnRanura = ranuras.getOrPut(r) { Encaje.EnRanura(build, maxOf(nivel, fase.desde), r, mochila, datos) }
        val cartasLibres = libresDadas ?: cartasParaEncajar(build, mochila, ::enRanura)
        /** Si [o], puesta, ya no se cambia por las cartas que lleva (v1.382; [Encaje.fija]). */
        fun fija(o: EnMochila): Boolean = Encaje.fija(build, nivel, o, datos)
        fun runasDe(o: EnMochila) = Runas.valor(o.runas, perfil)
        /** Lo que vale [o] con su refino, sus runas y lo que pone en los conjuntos (v1.229; [conjunto]). */
        fun valorDe(o: EnMochila) = vale(datos.objeto(o.itemId), o.refino) + runasDe(o) + conjunto(o)
        /**
         * Lo que tiene para los conjuntos (v1.229): lo puesto con sus cartas y las piezas de la mochila que ya puede ponerse (su nivel y su
         * clase; las cartas sueltas no: se encajan solo las de la build). Un conjunto cuenta si tiene todas sus piezas así: la Bênção de Odin
         * de la mochila vale su conjunto con las Botas de Vidar y el Manteau de Vali puestos, y el Manteau de Vali puesto lo vale mientras la
         * Bênção espera en la mochila (no se cambia por el Manteau de la tienda en la misma revisión en que se pone la Bênção).
         */
        val disponibles: Map<Int, Int> = HashMap<Int, Int>().also { m ->
            for (o in mochila) {
                if (o.cantidad <= 0) continue
                if (!o.equipado) {
                    if (o.itemId !in datos.piezasDeConjuntos) continue
                    val e = datos.objeto(o.itemId)?.equipo ?: continue
                    if (e.nivelMinimo > nivel || !DirectorDeEquipo.claseValida(e, clase, nivel)) continue
                }
                m[o.itemId] = (m[o.itemId] ?: 0) + 1
                if (o.equipado) for (c in o.cartasPuestas) m[c] = (m[c] ?: 0) + 1
            }
        }
        private val valorDeConjunto = HashMap<Conjunto, Double>()
        /** Lo que vale para él lo que suma [c] ([Conjuntos.valor], con su clase). */
        fun valorDeConjunto(c: Conjunto): Double = valorDeConjunto.getOrPut(c) { Conjuntos.valor(c.para(clase), perfil) }
        /** Los conjuntos de [itemId] (o de sus [cartas]) que se completan con lo que tiene ([disponibles]) más esa pieza. */
        fun conjuntosCon(itemId: Int, cartas: List<Int> = emptyList()): List<Conjunto> {
            if (!Conjuntos.esParte(itemId, cartas, datos)) return emptyList()
            val con = HashMap(disponibles)
            con[itemId] = maxOf(con[itemId] ?: 0, 1)
            for (c in cartas) con[c] = maxOf(con[c] ?: 0, 1)
            return (datos.conjuntosDe(itemId) + cartas.flatMap { datos.conjuntosDe(it) }).distinct().filter { it.completo(con) }
        }
        private val conjuntosDe = HashMap<Pair<Int, List<Int>>, Double>()
        /**
         * Lo que pone [o] en los conjuntos del juego (v1.229; [Conjuntos]), para él ([Conjuntos.valor]): lo que suman los conjuntos de los que
         * es parte y que se completan con lo que tiene ([conjuntosCon]). Así la pieza que completa un conjunto le gana a una que rinde un poco
         * más sola, y la que es parte de uno no se cambia por un punto.
         */
        fun conjunto(o: EnMochila): Double = conjuntoDeNueva(o.itemId, o.cartasPuestas)
        /** [conjunto] de una pieza que no tiene (de la tienda o que cae), sin cartas. */
        fun conjuntoDeNueva(itemId: Int, cartas: List<Int> = emptyList()): Double {
            if (!Conjuntos.esParte(itemId, cartas, datos)) return 0.0
            return conjuntosDe.getOrPut(itemId to cartas) { conjuntosCon(itemId, cartas).sumOf { valorDeConjunto(it) } }
        }
        /** Lo de las cartas ya encajadas en [o]. */
        fun cartasDe(o: EnMochila) = o.cartasPuestas.sumOf { carta(it) }
        private fun libres(itemId: Int, encajadas: Int) = ((datos.objeto(itemId)?.equipo?.huecos ?: 0) - encajadas).coerceAtLeast(0)
        /** Las cartas de la build que [itemId], que ya lleva [encajadas], recibiría en la ranura [r], en el orden en que se encajan. */
        fun cartasQueRecibe(itemId: Int, r: RanuraDeBuild, encajadas: List<Int> = emptyList()): List<Int> {
            val sueltas = cartasLibres[r].orEmpty()
            if (sueltas.isEmpty() || libres(itemId, encajadas.size) == 0) return emptyList()
            return enRanura(r).recibe(itemId, encajadas, sueltas) { carta(it) }
        }
        /** Lo que suman las cartas de la build que [itemId] recibiría en la ranura [r]. */
        fun recibe(itemId: Int, r: RanuraDeBuild, encajadas: List<Int> = emptyList()): Double = cartasQueRecibe(itemId, r, encajadas).sumOf { carta(it) }
        /** Si lleva o recibiría una carta de la build en [r]. */
        fun conCarta(itemId: Int, r: RanuraDeBuild, encajadas: List<Int> = emptyList()) = encajadas.isNotEmpty() || cartasQueRecibe(itemId, r).isNotEmpty()
        /**
         * Si conviene otra copia de [puesta] para una carta suelta de la build (v1.382): la puesta está llena con cartas de paso (el Manteau [1] con la
         * Carta Cóndor) y acaba de caer la que se queda (la Raydric), que no cabe en ella.
         */
        fun pideOtraCopia(puesta: EnMochila, r: RanuraDeBuild): Boolean = puesta.cartasPuestas.isNotEmpty() && !fija(puesta) &&
            libres(puesta.itemId, puesta.cartasPuestas.size) == 0 && recibe(puesta.itemId, r) > cartasDe(puesta) + 0.01
        /**
         * La preferencia de la build por [itemId] entre las piezas de [pieza] (0 si no está: la de otra fase). Una pieza con encaje que no
         * lleva carta no la tiene si la fase pide una carta para esa ranura: la build la pone primero por la carta («Solidéu [1] para la
         * Carta Salgueiro Ancião; si no, el de la plaza»).
         */
        fun preferencia(pieza: PiezaDeBuild, itemId: Int, carta: Boolean): Double {
            val i = pieza.todas.indexOf(itemId)
            val n = pieza.todas.size
            if (i < 0 || n <= 1) return 0.0
            if (!carta && libres(itemId, 0) > 0 && fase.cartas.any { it.ranura == pieza.ranura }) return 0.0
            return PREFERENCIA * unidad * (n - 1 - i) / (n - 1)
        }
        /** Lo que rinde [o] en la ranura de [r]: la pieza, sus cartas y las de la build que recibiría. */
        fun puntaje(o: EnMochila, r: RanuraDeBuild) = valorDe(o) + cartasDe(o) + recibe(o.itemId, r, o.cartasPuestas)
        /** [puntaje] con la preferencia de la build entre las de [pieza]. */
        fun efectivo(o: EnMochila, pieza: PiezaDeBuild) =
            puntaje(o, pieza.ranura) + preferencia(pieza, o.itemId, conCarta(o.itemId, pieza.ranura, o.cartasPuestas))
        /** Una que no tiene (de tienda o que cae), a +0 y sin runas, con las cartas que recibiría y la preferencia. */
        fun efectivoNueva(itemId: Int, pieza: PiezaDeBuild) =
            vale(datos.objeto(itemId)) + recibe(itemId, pieza.ranura) + preferencia(pieza, itemId, conCarta(itemId, pieza.ranura)) +
                conjuntoDeNueva(itemId)
        /** Lo que suman sus encajes vacíos en [valor] (medio punto cada uno): sin carta que ponerles, no se farmea por ellos. */
        fun huecosVacios(itemId: Int, encajadas: List<Int>, r: RanuraDeBuild) =
            if (conCarta(itemId, r, encajadas)) 0.0 else libres(itemId, encajadas.size) * 0.5 * unidad
        /** Los accesorios que pide esta fase, de todas sus piezas de accesorio. */
        private val accesoriosDeLaFase = fase.piezas.filter { it.ranura == RanuraDeBuild.ACCESORIO }.flatMap { it.todas }.toSet()
        /**
         * Las piezas de la build ([deLaBuild]: las de esta fase o de una siguiente) que pueden ir en el lugar de [pieza]. Un accesorio, solo
         * las de su lista y las de una fase siguiente que esta fase no pide: con dos accesorios de listas distintas (el Broche [1] solo, y
         * el Broche o el Rosario), el Broche que cayó va en lugar del Rosario y no del Broche [1], ni el Rosario en lugar del Broche [1].
         */
        fun lasDe(pieza: PiezaDeBuild, deLaBuild: Set<Int>): Set<Int> =
            if (pieza.ranura != RanuraDeBuild.ACCESORIO) deLaBuild else pieza.todas.toSet() + (deLaBuild - accesoriosDeLaFase)
        /** Si [id] tiene encajes libres que esperan una carta de la fase para esa ranura que no tiene ([conCarta]): la build lo pone por la carta. */
        private fun esperaCarta(pieza: PiezaDeBuild, id: Int, encajadas: List<Int>) =
            encajadas.isEmpty() && libres(id, 0) > 0 && fase.cartas.any { it.ranura == pieza.ranura } && !conCarta(id, pieza.ranura)
        /**
         * El orden en que se compran las piezas de [pieza] (v1.224): el de la build, con la de encaje que espera una carta que no tiene al
         * final, como su [preferencia] («Cinturón [1]: barato y con ranura, ponle una carta»): sin la carta se compra el Rosario, que rinde
         * más; con la carta, el Cinturón [1] vuelve a su lugar. [puesta]: la que lleva puesta, con sus cartas.
         */
        fun ordenDeCompra(pieza: PiezaDeBuild, puesta: EnMochila? = null): List<Int> =
            pieza.todas.sortedBy { id -> if (esperaCarta(pieza, id, if (id == puesta?.itemId) puesta.cartasPuestas else emptyList())) 1 else 0 }
        /**
         * Las piezas de [pieza] que van antes que [puesta] (de la build) en [ordenDeCompra]: las que la guía compraría para cambiarla. Si
         * [puesta] es de una fase siguiente (no está en la lista de esta fase), todas las de esta fase. Y, si [puesta] no tiene cartas, las de
         * después que reciben ahora una carta de la build que ya tiene (v1.225): el Cazador de DEX pone primero el Rosario y después el
         * Cinturón [1], que con la Carta Zerom (DEX +3) le rinde más; lo tenía que encontrar en la mochila. Se compra solo si rinde más de
         * verdad, con el orden de la build ([comprariaPara]): con la cuenta fija, el Rosario se queda. También si las cartas de [puesta] son de paso
         * ([fija]; v1.382), y otra copia de ella para la carta que ya no le cabe ([pideOtraCopia]).
         */
        fun antesQue(pieza: PiezaDeBuild, puesta: EnMochila): List<Int> {
            val o = ordenDeCompra(pieza, puesta)
            val i = o.indexOf(puesta.itemId)
            if (i < 0) return o
            return o.take(i) + (if (pideOtraCopia(puesta, pieza.ranura)) listOf(puesta.itemId) else emptyList()) +
                (if (!fija(puesta)) o.drop(i + 1).filter { conCarta(it, pieza.ranura) } else emptyList())
        }
        /**
         * Si conviene comprar [id] para cambiar [puesta] (de la build) en el lugar de [pieza] (v1.224), a +0 y sin runas, frente a la puesta
         * con lo suyo y su preferencia ([efectivo]: la del Cinturón [1] que recibe la Carta Espora que ya tiene; ninguna si es de una fase
         * siguiente o si espera una carta que no tiene). La preferencia de la nueva cuenta solo si recibe ahora una carta de la build que ya
         * tiene y la puesta, sin cartas, es de la lista de esta fase (el Cinturón [1] con la Carta Zerom frente al Rosario): sin eso el zeny se
         * gasta solo si rinde más de verdad. Antes contaba siempre y el Caballero compraba al 46 el Manteau (64.000 z), primero en la lista,
         * para cambiar el Manteau [1] que farmeó y rinde igual mientras espera la Carta Raydric (con la carta, vuelve el Manteau [1]).
         * [sale]: lo que saca de otras ranuras.
         */
        fun comprariaPara(pieza: PiezaDeBuild, id: Int, puesta: EnMochila, sale: Double = 0.0): Boolean {
            val r = pieza.ranura
            val suya = if (puesta.cartasPuestas.isEmpty() && puesta.itemId in pieza.todas && conCarta(id, r)) preferencia(pieza, id, true) else 0.0
            return vale(datos.objeto(id)) + recibe(id, r) + conjuntoDeNueva(id) - sale + suya > efectivo(puesta, pieza) + 0.01
        }
        /**
         * La misma valoración sin las cartas de accesorio que se llevan [otros] (v1.224): accesorios puestos que se quedan y las reciben, o
         * los que la guía ya eligió para otro lugar, en ese orden. Con dos Cinturones [1] y una sola Carta Espora, la Espora es de uno: el
         * otro se compara sin ella (y no se compra otro Cinturón [1] por una carta que ya tiene dueño).
         */
        fun sinLasDe(otros: List<EnMochila>): Valoracion {
            val quedan = cartasLibres[RanuraDeBuild.ACCESORIO].orEmpty().toMutableList()
            if (quedan.isEmpty() || otros.isEmpty()) return this
            for (o in otros) enRanura(RanuraDeBuild.ACCESORIO).recibe(o.itemId, o.cartasPuestas, quedan.toList()) { carta(it) }.forEach { quedan.remove(it) }
            return Valoracion(build, fase, nivel, mochila, datos, cartasLibres + (RanuraDeBuild.ACCESORIO to quedan.toList()), perfil, clase)
        }
        /**
         * Para comparar lo del lugar de [ya] (null: una ranura de accesorio libre o con uno de fuera de la build) entre los accesorios
         * puestos [accesorios] (v1.224): las cartas se las llevan primero los que las reciben, como las encaja [Encaje] (el que la build
         * pone antes en su lista, [Encaje.EnRanura.primero]; con empate, el orden de la mochila); si [ya] las recibe, solo las de los que van antes
         * que él.
         */
        fun paraElLugarDe(ya: EnMochila?, accesorios: List<EnMochila>): Valoracion {
            val receptores = accesorios.filter { cartasQueRecibe(it.itemId, RanuraDeBuild.ACCESORIO, it.cartasPuestas).isNotEmpty() }
                .sortedWith(enRanura(RanuraDeBuild.ACCESORIO).primero)
            val antes = if (ya != null && receptores.any { it.indice == ya.indice }) receptores.takeWhile { it.indice != ya.indice }
                else receptores.filter { it.indice != ya?.indice }
            return sinLasDe(antes)
        }
    }

    /**
     * Lo que vale esa pieza de la mochila: la pieza con su refino y sus runas (v1.185). [perfil]: cómo pega la build (con magia, a
     * distancia; [Runas.perfil]), para las runas que solo le sirven a uno.
     */
    fun valorDe(o: EnMochila, datos: DatosDelJuego, perfil: Pair<Boolean, Boolean> = false to false): Double =
        valor(datos.objeto(o.itemId), o.refino) + Runas.valor(o.runas, perfil.first, perfil.second)

    /**
     * [valorDe] con lo que vale cada runa para él, medido con el motor si ya se midió (v1.223; [PesosDeRunas]); y cada bono de la pieza
     * (v1.225; [valor]).
     */
    fun valorDe(o: EnMochila, datos: DatosDelJuego, perfil: PerfilDeRunas): Double =
        valor(datos.objeto(o.itemId), o.refino, perfil) + Runas.valor(o.runas, perfil)

    /** El nombre con sus ranuras para cartas («Abrigo [1]»): hay piezas con el mismo nombre con y sin ranura. */
    fun nombreConRanuras(o: DatosDelJuego.Objeto?, id: Int = 0): String =
        (o?.nombre ?: "objeto $id") + (o?.equipo?.huecos?.takeIf { it > 0 }?.let { " [$it]" } ?: "")

    private val NOMBRES_DE_BONOS = mapOf("for" to "FUE", "agi" to "AGI", "vit" to "VIT", "int" to "INT", "des" to "DES", "sor" to "SUE",
        "mdef" to "MDEF", "def" to "DEF", "hp" to "HP", "sp" to "SP", "hp%" to "HP %", "sp%" to "SP %", "flee" to "esquiva",
        "hit" to "precisión", "crit" to "crítico", "atk" to "ATQ", "matk" to "MATQ", "matk%" to "MATQ %", "aspd%" to "velocidad de ataque %",
        "hpreg%" to "regeneración de HP %", "spreg%" to "regeneración de SP %", "neutro%" to "menos daño neutro %",
        "esquivaPerfeita" to "esquiva perfecta", "cura%" to "curación %", "regenSp%" to "regeneración de SP %", "regenHp%" to "regeneración de HP %",
        "reducaoDistancia%" to "menos daño a distancia %", "aspd" to "velocidad de ataque", "conjuracao%" to "tiempo de lanzamiento %",
        "custoSp%" to "costo de SP %")

    /** El nombre de un bono para la pantalla («des» → «DES», como en el juego en español). */
    fun nombreDeBono(k: String): String = NOMBRES_DE_BONOS[k] ?: k

    /** Los bonos en palabras («DES +2 · SUE +2»), para la pantalla. */
    fun bonosTexto(o: DatosDelJuego.Objeto?): String {
        val b = o?.bonus ?: return ""
        return b.entries.joinToString(" · ") { (k, v) -> "${nombreDeBono(k)} ${if (v > 0) "+" else ""}$v" }
    }

    private fun dondeCae(o: DatosDelJuego.Objeto, nivel: Int, datos: DatosDelJuego): String? {
        // Lo que solo sueltan los MVP no se farmea (v1.227; [deMvp]).
        if (!datos.caeDeComunes(o.id)) return null
        val c = o.dondeCae.filter { !it.legendario && it.por100 > 0 }
        val abierto = c.filter { (datos.mapas[it.mapa]?.abre ?: Int.MAX_VALUE) <= nivel }.maxByOrNull { it.por100 }
        val cualquiera = abierto ?: c.minByOrNull { datos.mapas[it.mapa]?.abre ?: Int.MAX_VALUE }
        cualquiera ?: return null
        val mapa = datos.mapas[cualquiera.mapa]
        return "cae en ${mapa?.nombre ?: cualquiera.mapa}" + (mapa?.abre?.takeIf { it > nivel }?.let { " (abre en el nivel $it)" } ?: "") +
            " · ~%.2f por cada 100 monstruos".format(cualquiera.por100)
    }

    /**
     * «solo cae de MVP (Ifrit, Obispo Decadente): no se farmea» (v1.227): el bot no ataca a los jefes, y la guía decía «cae en el Volcán
     * de Thor (F3)» como si se pudiera farmear. Null si cae de algún monstruo común o de ninguno.
     */
    private fun deMvp(o: DatosDelJuego.Objeto, datos: DatosDelJuego): String? =
        datos.quienesLoSueltan(o.id).takeIf { l -> l.isNotEmpty() && l.all { it.jefe } }
            ?.let { l -> "solo cae de MVP (${l.joinToString(", ") { it.nombre }}): no se farmea" }

    /** Una tienda de la plaza de Prontera que la vende (la app solo camina hasta NPCs con coordenadas en ese mapa). */
    fun tiendaEnProntera(id: Int, datos: DatosDelJuego): Pair<Tienda, Int>? =
        datos.tiendas.filter { it.mapa == "prontera" && it.npc.isNotBlank() && it.x > 0 && it.y > 0 }
            .mapNotNull { t -> t.items[id]?.takeIf { it > 0 }?.let { t to it } }.minByOrNull { it.second }

    /**
     * «Solo la build» (v1.356; la opción de «Comprar y refinar equipo», la fija la app): también manda en lo que se pone de la mochila. Lo de fuera
     * de la build solo entra en un lugar vacío, y lo del Edén además en lugar de otra cosa de fuera; nunca le quita el lugar a una pieza de la build.
     * Hasta la v1.355 solo frenaba lo que se compra y se farmea: SandSliner cambiaba el Rosario de su build por la Correa de Matyr, que no es de
     * ella, y vuelta, según lo que valía cada bono en el mapa de ese momento. Lo que ya lleva puesto se queda hasta que una de la build rinda igual o más.
     */
    @Volatile var soloLaBuild = false

    /** Las piezas que [build] pide desde la fase de [nivel] en adelante, de cualquier ranura (v1.356). */
    fun deAhoraEnAdelante(build: Build?, nivel: Int): Set<Int> {
        val fase = build?.equipoEn(nivel) ?: return emptySet()
        return build.equipoCompleto.filter { it.desde >= fase.desde }.flatMap { f -> f.piezas.flatMap { it.todas } }.toSet()
    }

    /**
     * [zeny] y [reserva]: para saber si el refino automático podrá subir una pieza (null = no se sabe, se supone que sí);
     * [refinoPosible] = false cuando no hay viajes a la forja (el refino automático apagado; desde la v1.173 las misiones y el pase
     * ya no los frenan). [perfil]: lo que vale cada bono y cada runa para él (v1.225; el Director lo pasa recién medido); null = lo
     * medido para su build ([Runas.perfilDe]), o lo de siempre si no se midió.
     */
    fun revisar(build: Build?, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego,
                zeny: Long? = null, reserva: Long = 0, refinoPosible: Boolean = true, perfil: PerfilDeRunas? = null,
                /**
                 * «Lo que rinda más» (v1.230; el interruptor «Comprar y refinar equipo»): lo de fuera de la build que se vende en la plaza de
                 * Prontera y rinde claramente más que lo que la build le da en esa ranura se compra ([Revision.fuera]). false = solo la build.
                 */
                fueraDeLaBuild: Boolean = false,
                /** Calcular lo mejor de fuera de la build ([Revision.fuera]) aunque no se compre (la pantalla y lo que se farmea). */
                calcularFuera: Boolean = fueraDeLaBuild,
                /**
                 * La prueba con el motor de lo de fuera de la build que se compraría (v1.230; [DirectorDeEquipo.evaluar]: que la EXP por hora
                 * en su mapa no baje ni suba el riesgo). La que no pasa no se compra y la guía sigue con lo de la build. null = sin prueba.
                 */
                probarFuera: ((Alcanzable) -> Boolean)? = null,
                /** «Solo la build» (v1.356; [EquipoDeBuild.soloLaBuild]): lo de fuera de la mochila solo llena un lugar vacío. */
                soloLaBuild: Boolean = EquipoDeBuild.soloLaBuild,
                /**
                 * Lo que sube cada conjunto entero de su build según el motor de caza (v1.368; [ConjuntosMedidos]; el Director lo pasa recién
                 * medido). null = lo último medido para su build, su clase y su nivel; lo suyo, si se reconoce por lo que lleva ([ConjuntosMedidos.de]).
                 */
                conjuntos: ConjuntosMedidos.Medidos? = null): Revision? {
        build ?: return null
        val fase = build.equipoEn(nivel) ?: return null
        val siguientes = build.equipoCompleto.filter { it.desde >= fase.desde }
        val puestos = mochila.filter { it.equipado }
        // Con un arma de dos manos no va escudo; y con dos dagas (v1.385; [DosArmas]) su lugar es de la segunda.
        val dosManos = puestos.any { it.puesto and 34L == 34L } || DosArmas.enLugarDelEscudo(fase, clase, mochila, datos)
        val usados = HashSet<Int>()
        fun deEstaFaseOSiguiente(r: RanuraDeBuild): Set<Int> = siguientes.flatMap { f -> f.piezas.filter { it.ranura == r }.flatMap { it.todas } }.toSet()
        fun nombre(id: Int) = nombreConRanuras(datos.objeto(id), id)
        // Con sus runas (v1.185): la pieza que cayó con buenas runas le gana a la misma de tienda (que no trae).
        // Con lo que vale cada runa para él, medido con el motor si ya se midió (v1.223; [PesosDeRunas]).
        // Entre piezas de la build, con sus cartas y la preferencia de la build (v1.224; [Valoracion]).
        // Con lo que vale cada bono para él, medido con el motor si ya se midió (v1.225; [valor]).
        val v = Valoracion(build, fase, nivel, mochila, datos, perfilDado = perfil, clase = clase)
        fun runasDe(o: EnMochila) = v.runasDe(o)
        fun valorDe(o: EnMochila) = v.valorDe(o)
        // Las ranuras con una pieza de la build o con cartas que no se cambian ([Encaje.fija]): una pieza de varias ranuras (un casco de arriba y
        // medio) no las pisa.
        val enLaBuild = deAhoraEnAdelante(build, nivel)
        val protegidas = puestos.filter { it.itemId in enLaBuild || v.fija(it) }.fold(0) { m, o -> m or o.puesto.toInt() }
        /** Lo que sube cada conjunto entero según el motor de caza (v1.368): lo de esta revisión o lo último guardado para su build. */
        val medidos = conjuntos ?: ConjuntosMedidos.de(build.id, clase, nivel, mochila)
        /** Los conjuntos que la build pide enteros y que puede llevar ([candidatos]): una sola vez para la guía y para [enteros]. */
        val deLaBuildEnteros by lazy { candidatos(build, fase, nivel, clase, mochila, datos, ::deEstaFaseOSiguiente) { o, r -> v.puntaje(o, r) } }
        /** Los conjuntos de la build que convienen enteros (v1.364; [conjuntosEnteros]): sus piezas son objetivos aunque solas rindan menos. */
        val enteros by lazy { conjuntosEnteros(v, mochila, datos, nivel, clase, ::deEstaFaseOSiguiente, medidos, deLaBuildEnteros) }
        /**
         * Lo que rinde una pieza puesta en su ranura (v1.224): con sus cartas y con las de la build que recibiría (la que la build deja puesta
         * recibe su carta: el Solideo [1] con la Sauce Anciano que tiene vale eso, no solo el Solideo). Así se compara con lo de la mochila.
         */
        fun rindePuesta(o: EnMochila): Double {
            val r = RanuraDeBuild.values().firstOrNull { it.mascara and o.puesto.toInt() != 0 } ?: return valorDe(o) + v.cartasDe(o)
            return v.puntaje(o, r)
        }

        /**
         * La mejor pieza de la mochila para la ranura [mascara] que no es de la build (el equipo del Eden, lo que cayó): de su clase
         * y nivel, sin usar ya, que no pisa otra ranura protegida y que rinde más que [puesta] (con la ranura vacía, que rinda
         * algo). Null si ninguna. Antes, con una build, solo se miraban sus piezas: el equipo del Eden se quedaba en la mochila.
         */
        fun mejorDeLaMochila(mascara: Int, puesta: EnMochila?, excluir: Set<Int>): EnMochila? {
            /** Lo que rinde todo lo que saca de su lugar (un casco de arriba y medio saca los dos): con eso se compara. */
            fun loQueSaca(donde: Int) = puestos.filter { it.puesto.toInt() and donde != 0 }.sumOf { rindePuesta(it) }
            return mochila.filter { o -> !o.equipado && o.cantidad > 0 && o.indice !in usados && o.itemId !in excluir &&
                    // Las piezas de la build (de cualquier ranura) las maneja la build; y una con cartas, puesta, ya no se cambia.
                    o.itemId !in enLaBuild && o.cartas.none { it > 0 } }
                .filter { o ->
                    val e = datos.objeto(o.itemId)?.equipo ?: return@filter false
                    e.donde and mascara != 0 && e.donde and 2 == 0 && e.donde and (protegidas and mascara.inv()) == 0 &&
                        e.nivelMinimo <= nivel && DirectorDeEquipo.claseValida(e, clase, nivel)
                }
                .filter { o -> valorDe(o) > loQueSaca(datos.objeto(o.itemId)!!.equipo!!.donde) + 0.01 }
                // «Solo la build» (v1.356): en un lugar vacío; la del Edén (el curso siguiente), también por otra de fuera de la build.
                .filter { o -> !soloLaBuild || puestos.filter { it.puesto.toInt() and datos.objeto(o.itemId)!!.equipo!!.donde != 0 }.let { salen ->
                    salen.isEmpty() || DirectorDeEquipo.esDelEden(datos.objeto(o.itemId)) && salen.none { it.itemId in enLaBuild } } }
                .maxByOrNull { valorDe(it) }
                ?.takeIf { puesta == null || valorDe(it) > rindePuesta(puesta) + 0.01 }
        }

        /**
         * El nivel al que [itemId] (ahora a +[desde]) rinde más que [meta] refinándolo con pasos seguros (100 %), con el material
         * que ya tiene y el zeny que el refino automático se permite gastar (lo que sobra sobre la reserva, hasta un cuarto del
         * saldo). Null si no llega, o si ahora no hay viajes a la forja ([refinoPosible] = false): entonces se pone lo que rinde
         * más ya. Lo usan las tres decisiones (dejar la puesta, ponerse la de la mochila, comprarla) para que no se contradigan.
         */
        fun nivelParaSuperar(itemId: Int, desde: Int, meta: Double, runas: Double = 0.0, pieza: EnMochila? = null): Int? {
            if (!refinoPosible) return null
            // Con otra igual en la mochila (mismas cartas y, v1.189, mismas runas) el refino automático no sabe cuál subir y no la
            // refina (Sesion.porQueNoRefina): no llega. Dos copias con runas distintas sí se distinguen.
            if (mochila.count { it.itemId == itemId && it.cartas.none { c -> c > 0 } && (pieza == null || it.runas == pieza.runas) } > 1) return null
            val o = datos.objeto(itemId) ?: return null
            val e = o.equipo ?: return null
            val tabla = datos.refino ?: return null
            val material = HashMap<Int, Int>()
            var costo = 0L
            var nivelR = desde
            var pasos = 0
            while (v.vale(o, nivelR) + runas <= meta + 0.01) {
                // Seguro también para el servidor: si su ficha dijo menos de 100 % (o que la pieza no se refina), no se cuenta con ese paso,
                // igual que el plan de refino (v1.200: antes la revisión la marcaba «para preparar» y la forja nunca la refinaba; quedaba atascada
                // y la puesta tampoco se refinaba).
                // Con lo que cobra de verdad el servidor si ya lo dijo, como el plan de refino (v1.200).
                val p = tabla.siguiente(e, nivelR)?.let { RefinoServidor.conCostoVisto(itemId, it) }
                    ?.takeIf { it.esSeguro && (RefinoServidor.tasaVista(itemId, nivelR) ?: 10000) >= 10000 } ?: return null
                material[p.material] = (material[p.material] ?: 0) + p.porIntento
                costo += maxOf(0, p.zeny)
                nivelR = maxOf(nivelR + 1, p.a)
                if (++pasos > 20) return null
            }
            if (zeny != null && costo > minOf((zeny - reserva).coerceAtLeast(0), zeny.coerceAtLeast(0) / 4)) return null
            return nivelR.takeIf { PlanDeRefino.alcanza(mochila, material, datos) }
        }

        /** Si [puesta] llega a rendir más que [meta] refinándola ([nivelParaSuperar]); con sus cartas y las que recibiría (v1.224). */
        fun llegaRefinando(puesta: EnMochila, meta: Double): Boolean =
            nivelParaSuperar(puesta.itemId, puesta.refino, meta, rindePuesta(puesta) - v.vale(datos.objeto(puesta.itemId), puesta.refino), puesta) != null

        /**
         * Si [pieza], de la mochila, llega a +[hasta] con pasos seguros (v1.368; con las condiciones de [nivelParaSuperar]: viajes a la forja, que el
         * refino automático sepa cuál es, el material que ya tiene y el zeny que se permite gastar).
         */
        fun llegaA(pieza: EnMochila, hasta: Int): Boolean {
            if (!refinoPosible) return false
            if (mochila.count { it.itemId == pieza.itemId && it.cartas.none { c -> c > 0 } && it.runas == pieza.runas } > 1) return false
            val e = datos.objeto(pieza.itemId)?.equipo ?: return false
            val tabla = datos.refino ?: return false
            val material = HashMap<Int, Int>()
            var costo = 0L
            var n = pieza.refino
            var pasos = 0
            while (n < hasta) {
                val p = tabla.siguiente(e, n)?.let { RefinoServidor.conCostoVisto(pieza.itemId, it) }
                    ?.takeIf { it.esSeguro && (RefinoServidor.tasaVista(pieza.itemId, n) ?: 10000) >= 10000 } ?: return false
                material[p.material] = (material[p.material] ?: 0) + p.porIntento
                costo += maxOf(0, p.zeny)
                n = maxOf(n + 1, p.a)
                if (++pasos > 20) return false
            }
            if (zeny != null && costo > minOf((zeny - reserva).coerceAtLeast(0), zeny.coerceAtLeast(0) / 4)) return false
            return PlanDeRefino.alcanza(mochila, material, datos)
        }

        /** « (runas: HP máx. +250 (Legendaria))» si las trae: para que se vea por qué rinde más. */
        fun conRunas(o: EnMochila) = if (o.runas.isEmpty()) "" else " (runas: ${Runas.lista(o.runas)})"

        fun lineaDeLaMochila(pieza: PiezaDeBuild, o: EnMochila, puesta: EnMochila?): Linea =
            Linea(pieza.ranura, pieza, Estado.EN_MOCHILA, o.itemId,
                "${nombre(o.itemId)}${if (o.refino > 0) " +${o.refino}" else ""}${conRunas(o)}: la tienes en la mochila y rinde más que " +
                    (puesta?.let { nombre(it.itemId) + (if (it.refino > 0) " +${it.refino}" else "") } ?: "nada (ranura vacía)") + "; me la pongo (no es de la build).",
                indice = o.indice, vacia = puesta == null, fueraDeBuild = true)

        /**
         * Otra copia de [puesta] (la misma pieza) en la mochila que rinde más, por sus runas o su refino (v1.189). Las runas no se
         * pasan de una pieza a otra: la copia que cayó con mejores runas es la que conviene llevar (y refinar). Antes, con la pieza de
         * la build ya puesta, la otra copia se quedaba en la mochila aunque trajera una Legendaria. La otra, sin cartas; la puesta, sin cartas o con
         * cartas de paso ([Encaje.fija]; v1.382): entonces cuenta lo que valen y las que recibiría la otra (el segundo Manteau [1], para la Carta
         * Raydric que cayó, frente al que lleva la Cóndor). [accesorio]: se pone en la ranura de [puesta] (8 o 128).
         */
        fun mejorCopia(puesta: EnMochila, accesorio: Boolean = false): EnMochila? {
            if (v.fija(puesta)) return null
            val e = datos.objeto(puesta.itemId)?.equipo ?: return null
            if (e.nivelMinimo > nivel || !DirectorDeEquipo.claseValida(e, clase, nivel)) return null
            fun rinde(o: EnMochila) = if (puesta.cartasPuestas.isEmpty()) valorDe(o) else valorDe(o) + v.cartasDe(o) +
                (RanuraDeBuild.values().firstOrNull { it.mascara and puesta.puesto.toInt() != 0 }?.let { r -> v.recibe(o.itemId, r, o.cartasPuestas) } ?: 0.0)
            // Lo que saca de su lugar (un casco de arriba y medio saca los dos); el accesorio, solo el que reemplaza.
            val sale = if (accesorio) rinde(puesta) else puestos.filter { it.puesto.toInt() and e.donde != 0 }.sumOf { rinde(it) }
            return mochila.filter { o -> !o.equipado && o.cantidad > 0 && o.itemId == puesta.itemId && o.indice !in usados && o.cartas.none { it > 0 } }
                .filter { rinde(it) > sale + 0.01 }
                .maxByOrNull { rinde(it) }
        }

        fun lineaDeMejorCopia(pieza: PiezaDeBuild, o: EnMochila, puesta: EnMochila, ponerEn: Int = 0): Linea =
            Linea(pieza.ranura, pieza, Estado.EN_MOCHILA, o.itemId,
                "${nombre(o.itemId)}${if (o.refino > 0) " +${o.refino}" else ""}${conRunas(o)}: otra igual a la puesta" +
                    "${if (puesta.refino > 0) " (+${puesta.refino})" else ""}${conRunas(puesta)}, que " +
                    (v.cartasQueRecibe(o.itemId, pieza.ranura).takeIf { puesta.cartasPuestas.isNotEmpty() && it.isNotEmpty() }
                        ?.let { l -> "con la ${l.distinct().joinToString(" y la ") { c -> datos.objeto(c)?.nombre ?: "carta $c" }} que tienes para encajarle " } ?: "") +
                    "rinde más; me la pongo y la otra queda en la mochila${if (puesta.cartasPuestas.isNotEmpty()) ", con sus cartas" else ""}.",
                indice = o.indice, ponerEn = ponerEn)

        /** Una pieza de la mochila que puede reemplazar a [puesta]: lo que rinde, con la preferencia de la build, y lo que saca de otras ranuras. */
        class Otra(val o: EnMochila, val puntaje: Double, val efectivo: Double)

        /**
         * Otra pieza de la build (de esta fase o de una siguiente que ya se puede poner) en la mochila que conviene más que [puesta], también
         * de la build, en la ranura de [pieza] (v1.224): la que cayó farmeando (las Botas de Vidar sobre las Botas), la que recibe la carta
         * que ya tiene (el Solideo [1] con la Carta Sauce Anciano sobre el Solideo), la que la build pone antes si rinden casi igual (la Maçã
         * de Guilherme Tell sobre el Turbante). Antes la de la build puesta no se cambiaba nunca por otra de la build: lo que caía se quedaba
         * en la mochila. Se compara con [Valoracion.efectivo] (con la preferencia de la build); si [puesta] tiene cartas, la otra tiene que
         * superarla sin contar su propia preferencia (encajadas no salen: no se dejan por el orden de la lista; las Botas de Vidar sí pasan a
         * los Zapatos [1] con la Carta Sohee, como dice la build). [ponerEn]: la ranura exacta de un accesorio. La pieza y el refino al que se
         * lleva antes en la mochila (0 = se pone ya; solo fuera de los accesorios, como [conseguir]), o null.
         */
        fun otraDeLaBuild(pieza: PiezaDeBuild, puesta: EnMochila, ponerEn: Int = 0, va: Valoracion = v): Pair<Otra, Int>? {
            val r = pieza.ranura
            val accesorio = r == RanuraDeBuild.ACCESORIO
            val m = if (accesorio && ponerEn != 0) ponerEn else r.mascara
            val deLaBuild = va.lasDe(pieza, deEstaFaseOSiguiente(r))
            val conCartasPuesta = puesta.cartas.any { it > 0 }
            // Con cartas, o de una fase siguiente (no está en la lista de esta fase: la build la quiere después), la otra tiene que rendir
            // más sin contar su propia preferencia: no se deja por el orden de la lista de ahora (v1.224: la Cota de Malla [1] que farmeó al
            // 12 no se cambia al 35 por la Cota de Malla, que rinde igual).
            val sinPreferencia = conCartasPuesta || puesta.itemId !in pieza.todas
            val meta = va.efectivo(puesta, pieza)
            // Lo que protegen las demás ranuras (no las de la puesta, que sale).
            val otrasProtegidas = protegidas and puesta.puesto.toInt().inv()
            val candidatas = mochila.filter { o -> !o.equipado && o.cantidad > 0 && o.indice !in usados && o.itemId in deLaBuild &&
                    // Otra igual sin cartas: la ve [mejorCopia] (sus runas o su refino).
                    !(o.itemId == puesta.itemId && o.cartas.none { it > 0 }) }
                .mapNotNull { o ->
                    val e = datos.objeto(o.itemId)?.equipo ?: return@mapNotNull null
                    if (e.donde and m == 0 || e.donde and 2 != 0 || (!accesorio && e.donde and otrasProtegidas != 0)) return@mapNotNull null
                    if (e.nivelMinimo > nivel || !DirectorDeEquipo.claseValida(e, clase, nivel)) return@mapNotNull null
                    // Lo que saca de las otras ranuras (un casco de arriba y medio también saca el del medio); el accesorio, solo la puesta.
                    val sale = if (accesorio) 0.0 else puestos.filter { it.indice != puesta.indice && it.puesto.toInt() and e.donde != 0 }.sumOf { rindePuesta(it) }
                    Otra(o, va.puntaje(o, r) - sale, va.efectivo(o, pieza) - sale)
                }
            fun gana(c: Otra) = if (sinPreferencia) c.puntaje else c.efectivo
            candidatas.filter { gana(it) > meta + 0.01 }.maxByOrNull { it.efectivo }?.let { return it to 0 }
            if (accesorio) return null
            // Una que rinde más que la puesta al mismo refino (sin contar los encajes vacíos de ninguna de las dos: no se refina una pieza para
            // ganar por medio punto de un encaje sin carta, ni por la preferencia) y la supera refinándola con pasos seguros (v1.184).
            val puestaSinHuecos = va.puntaje(puesta, r) - va.huecosVacios(puesta.itemId, puesta.cartasPuestas, r)
            for (c in candidatas.sortedByDescending { it.efectivo }) {
                val obj = datos.objeto(c.o.itemId) ?: continue
                val extra = c.puntaje - va.vale(obj, c.o.refino)
                if (va.vale(obj, puesta.refino) + extra - va.huecosVacios(c.o.itemId, c.o.cartasPuestas, r) <= puestaSinHuecos + 0.01) continue
                val a = nivelParaSuperar(c.o.itemId, c.o.refino, meta, gana(c) - va.vale(obj, c.o.refino), c.o) ?: continue
                return c to a
            }
            return null
        }

        /**
         * Una pieza de la build que se vende en la plaza de Prontera y conviene más que [puesta], también de la build, que lleva puesta en la
         * ranura de [pieza] (v1.224): las Botas cuando lleva los Zapatos que la fase todavía acepta detrás. Antes la de la build puesta se
         * quedaba hasta que una fase la dejaba fuera de la lista (el Caballero llevaba los Zapatos del 30 al 45 aunque la fase pide Botas).
         * Solo si rinde más de verdad, a +0 y sin runas frente a la puesta con las suyas ([Valoracion.comprariaPara]). Solo una que no tiene (la de la mochila la ve [otraDeLaBuild]) y solo de las que esta fase pone antes que la
         * puesta ([Valoracion.antesQue]): lo que se compra lo decide la build, como en [conseguir]. Al 20, la fase del Inicio pide Sandalias
         * o Zapatos (las Botas de 36.000 z, desde el 30); el Monje del 10 al 26 lleva el Sombrero barato y el Solideo, que rinde más, recién
         * desde el 27; el Cinturón [1] sin su carta no se cambia por el Rosario que la build pone detrás: espera la carta. La pieza, la
         * tienda y el precio, o null.
         */
        fun compraDeLaBuild(pieza: PiezaDeBuild, puesta: EnMochila, ponerEn: Int = 0, va: Valoracion = v): Triple<Int, Tienda, Int>? {
            val r = pieza.ranura
            val accesorio = r == RanuraDeBuild.ACCESORIO
            val m = if (accesorio && ponerEn != 0) ponerEn else r.mascara
            val otrasProtegidas = protegidas and puesta.puesto.toInt().inv()
            return va.antesQue(pieza, puesta).mapNotNull { id ->
                if (mochila.any { it.itemId == id && it.cantidad > 0 && !it.equipado }) return@mapNotNull null
                val e = datos.objeto(id)?.equipo ?: return@mapNotNull null
                if (e.donde and m == 0 || e.donde and 2 != 0 || (!accesorio && e.donde and otrasProtegidas != 0)) return@mapNotNull null
                if (e.nivelMinimo > nivel || !DirectorDeEquipo.claseValida(e, clase, nivel)) return@mapNotNull null
                val (t, precio) = tiendaEnProntera(id, datos) ?: return@mapNotNull null
                val sale = if (accesorio) 0.0 else puestos.filter { it.indice != puesta.indice && it.puesto.toInt() and e.donde != 0 }.sumOf { rindePuesta(it) }
                // Solo si rinde más de verdad ([Valoracion.comprariaPara]): no se gastan 108.000 z en el Manto Sagrado para cambiar el Manto
                // Sagrado [1] que rinde igual (la build lo pone desde el 46), ni 64.000 z en el Manteau mientras el Manteau [1] espera su carta.
                if (!va.comprariaPara(pieza, id, puesta, sale)) null else Triple(id, t, precio) to va.efectivoNueva(id, pieza) - sale
            }.maxByOrNull { it.second }?.first
        }

        /** La línea de [compraDeLaBuild]. */
        fun lineaDeCompra(pieza: PiezaDeBuild, c: Triple<Int, Tienda, Int>, puesta: EnMochila, ponerEn: Int = 0): Linea {
            val (id, t, precio) = c
            val otra = "${nombre(puesta.itemId)}${if (puesta.refino > 0) " +${puesta.refino}" else ""}"
            // Otra copia de la puesta, para la carta que ya no le cabe (v1.382; [Valoracion.pideOtraCopia]).
            if (id == puesta.itemId) return Linea(pieza.ranura, pieza, Estado.COMPRAR, id, "${nombre(id)}: compro otra en ${t.nombre} por ${"%,d".format(precio)} z " +
                "para la ${v.cartasQueRecibe(id, pieza.ranura).distinct().joinToString(" y la ") { x -> datos.objeto(x)?.nombre ?: "carta $x" }} que ya tienes: a la que llevas " +
                "no le queda ranura (se queda en la mochila con sus cartas).", tienda = t, precio = precio, ponerEn = ponerEn)
            return Linea(pieza.ranura, pieza, Estado.COMPRAR, id, "${nombre(id)}: se compra en ${t.nombre} por ${"%,d".format(precio)} z; conviene más que " +
                "$otra (las dos son de la build)" + (if (puesta.cartas.any { it > 0 }) "; sus cartas se quedan en ella, en la mochila" else "") + ".",
                tienda = t, precio = precio, ponerEn = ponerEn)
        }

        /** La línea de [otraDeLaBuild]: ponerse [c] en lugar de [puesta] ([refinarA] > 0: refinarla antes en la mochila). */
        fun lineaDeOtra(pieza: PiezaDeBuild, c: Otra, puesta: EnMochila, refinarA: Int = 0, ponerEn: Int = 0, va: Valoracion = v): Linea {
            val o = c.o
            val cartas = va.cartasQueRecibe(o.itemId, pieza.ranura, o.cartasPuestas).distinct().mapNotNull { datos.objeto(it)?.nombre }
            val porque = when {
                cartas.isNotEmpty() -> "con la ${cartas.joinToString(" y la ")} que tienes para encajarle rinde más"
                c.puntaje > va.puntaje(puesta, pieza.ranura) + 0.01 -> "rinde más"
                else -> "rinden casi igual y la build la pone antes"
            }
            val esta = "${nombre(o.itemId)}${if (o.refino > 0) " +${o.refino}" else ""}${conRunas(o)}"
            val otra = "${nombre(puesta.itemId)}${if (puesta.refino > 0) " +${puesta.refino}" else ""}"
            val quedan = if (puesta.cartas.any { it > 0 }) " (sus cartas se quedan en ella, en la mochila)" else ""
            return if (refinarA > 0) Linea(pieza.ranura, pieza, Estado.PREPARAR, o.itemId,
                    "$esta: la tienes en la mochila; la refino ahí a +$refinarA (pasos seguros, con el material que ya tiene) y, cuando supere a $otra, " +
                        "me la pongo (las dos son de la build)$quedan.", indice = o.indice, ponerEn = ponerEn, refinarA = refinarA)
                else Linea(pieza.ranura, pieza, Estado.EN_MOCHILA, o.itemId, "$esta: la tienes en la mochila y, frente a $otra (las dos son de la build), $porque; " +
                    "me la pongo$quedan.", indice = o.indice, ponerEn = ponerEn)
        }

        /** La mejor forma de conseguir [pieza] para la ranura [mascara]: en la mochila, en tienda, o lo que falta. */
        fun conseguir(pieza: PiezaDeBuild, mascara: Int, vacia: Boolean, ponerEn: Int, puesta: EnMochila?, va: Valoracion = v): Linea {
            var pideNivel: Int? = null
            val validas = pieza.todas.filter { id ->
                val e = datos.objeto(id)?.equipo ?: return@filter false
                if (e.donde and mascara == 0) return@filter false
                if (e.nivelMinimo > nivel) { pideNivel = minOf(pideNivel ?: Int.MAX_VALUE, e.nivelMinimo); return@filter false }
                DirectorDeEquipo.claseValida(e, clase, nivel)
            }
            // Lo que rinde la puesta, también con las cartas que lleva (v1.382: la de paso de otra fase, que ya no la deja fija).
            val valePuesta = puesta?.let { valorDe(it) + va.cartasDe(it) } ?: 0.0
            // No cambiar por algo que rinde menos que lo puesto (una pieza fuera de la build pero mejor, con refino o bonos).
            // La de tienda no trae runas; la puesta, con las suyas.
            // Con las cartas de la build que recibiría (v1.224: el Cinturón [1] con la Espora que ya tiene).
            fun mejorQueLoPuesto(id: Int) = puesta == null ||
                va.vale(datos.objeto(id)) + va.recibe(id, pieza.ranura) + va.conjuntoDeNueva(id) + 0.01 >= valePuesta
            /**
             * Una de la tienda que rinde menos que lo puesto a +0 (el equipo del Eden: no se refina ni tiene ranuras) pero que
             * lo supera refinada con pasos seguros (100 %), con el material ya en la mochila: el nivel al que hay que llevarla.
             * Se compra, se pone y el refino automático la sube. Con las mismas condiciones que [llegaRefinando] (viajes a la
             * forja ahora y zeny): antes no las miraba y pedía comprarla con misiones en curso.
             */
            fun refinoParaSuperar(id: Int): Int? {
                puesta ?: return null
                return nivelParaSuperar(id, 0, valePuesta, va.recibe(id, pieza.ranura) + va.conjuntoDeNueva(id))?.takeIf { it > 0 }
            }
            // También las de una fase siguiente que ya se pueden poner (v1.224: las Botas de Vidar que cayeron al 66, de la fase final). Un
            // accesorio, no las de la lista del otro accesorio ([Valoracion.lasDe]).
            val despues = va.lasDe(pieza, deEstaFaseOSiguiente(pieza.ranura)).filter { id -> id !in pieza.todas && datos.objeto(id)?.equipo?.let { e ->
                e.donde and mascara != 0 && e.donde and 2 == 0 && e.nivelMinimo <= nivel && DirectorDeEquipo.claseValida(e, clase, nivel) } == true }
            // La que más rinde de las que tiene, con sus cartas y la preferencia de la build (v1.224: antes, la primera de la lista; con lo
            // que se farmea puede tener varias, como las Botas y las Botas de Vidar).
            val propias = (validas + despues).mapNotNull { id -> mochila.filter { it.itemId == id && !it.equipado && it.cantidad > 0 && it.indice !in usados }
                .maxByOrNull { va.puntaje(it, pieza.ranura) } }.sortedByDescending { va.efectivo(it, pieza) }
            for (propia in propias) {
                val id = propia.itemId
                val metaPuesta = puesta?.let { valePuesta }
                // Con las cartas que lleva y las de la build que recibiría (v1.224).
                val rinde = va.puntaje(propia, pieza.ranura)
                if (metaPuesta != null && rinde + 0.01 < metaPuesta) {
                    // Rinde menos que lo puesto (el equipo del Eden que se puso con misiones, una pieza ya refinada): se refina en la
                    // mochila hasta superarla y entonces se pone (v1.184; antes se ponía a +0 y se refinaba puesta). Si el refino no la
                    // sube por encima, lo puesto se queda (y no se compra otra igual: ya la tiene).
                    val a = nivelParaSuperar(id, propia.refino, metaPuesta, rinde - va.vale(datos.objeto(id), propia.refino), propia) ?: continue
                    usados += propia.indice
                    return Linea(pieza.ranura, pieza, Estado.PREPARAR, id, "${nombre(id)}${if (propia.refino > 0) " +${propia.refino}" else ""}: la tienes en la mochila; " +
                        "la refino ahí a +$a (pasos seguros, con el material que ya tiene) y, cuando supere a ${nombre(puesta.itemId)}" +
                        "${if (puesta.refino > 0) " +${puesta.refino}" else ""}, me la pongo.",
                        indice = propia.indice, ponerEn = ponerEn, vacia = vacia, refinarA = a)
                }
                usados += propia.indice
                return Linea(pieza.ranura, pieza, Estado.EN_MOCHILA, id, "${nombre(id)}${if (propia.refino > 0) " +${propia.refino}" else ""}${conRunas(propia)}: la tienes en la mochila; me la pongo.",
                    indice = propia.indice, ponerEn = ponerEn, vacia = vacia)
            }
            // En el orden de compra (v1.224: la de encaje que espera su carta, al final; [Valoracion.ordenDeCompra]).
            for (id in va.ordenDeCompra(pieza).filter { it in validas }) {
                // Ya tiene una (en la mochila, sin poner): no se compra otra igual. Antes, con el equipo del Eden puesto, pedía
                // comprarla de nuevo y el viaje entero (todas las piezas de la tienda) se rechazaba por «ya la tiene».
                if (mochila.any { it.itemId == id && !it.equipado && it.cantidad > 0 && it.indice !in usados }) continue
                val refinarA = if (mejorQueLoPuesto(id)) 0 else refinoParaSuperar(id) ?: continue
                val (t, precio) = tiendaEnProntera(id, datos) ?: continue
                return Linea(pieza.ranura, pieza, Estado.COMPRAR, id, "${nombre(id)}: se compra en ${t.nombre} por ${"%,d".format(precio)} z" +
                    (if (refinarA > 0) " y se refina a +$refinarA en la mochila (pasos seguros, con el material que ya tiene); al superar a ${nombre(puesta!!.itemId)}, me la pongo." else "."),
                    tienda = t, precio = precio, ponerEn = ponerEn, vacia = vacia, refinarA = refinarA)
            }
            if (puesta != null && validas.isNotEmpty() && validas.none { mejorQueLoPuesto(it) }) {
                // La de un conjunto de la build que conviene entero (v1.364; [conjuntosEnteros]): sola rinde menos que lo puesto, pero es un
                // objetivo. Antes decía «se queda» y el conjunto no se empezaba nunca.
                for (id in validas) {
                    val e = enteros.firstOrNull { x -> x.porFarmear.any { it.first == id } } ?: continue
                    val cae = datos.objeto(id)?.let { dondeCae(it, nivel, datos) } ?: continue
                    // Medido con el motor de caza (v1.368): cuánto sube entero.
                    val sube = e.medida?.let { m -> "; ${if (e.conjuntos.size > 1) "enteros" else "entero"} ${ConjuntosMedidos.sube(e.sube, m.grupo, e.conjuntos.size > 1)} " +
                        "frente ${e.frente}, medido con el motor de caza" }.orEmpty()
                    return Linea(pieza.ranura, pieza, Estado.CAE, id, "${nombre(id)}: $cae (objetivo: ${e.deConjunto} " +
                        "${e.conjuntos.joinToString(" y ") { c -> "${Conjuntos.nombre(c, datos)}, ${Conjuntos.texto(c.para(clase), datos)}" }}; tienes ${e.tiene} de " +
                        "${e.piezas}$sube). Sola rinde menos que ${nombre(puesta.itemId)}, que se queda hasta tenerlo entero.", vacia = vacia)
                }
                // La que cae y, refinada con pasos seguros, le gana a la puesta, que no se refina (v1.365; [refinoDeLaNueva]): es un objetivo.
                // Antes se comparaba a +0 y decía «se queda».
                if (noSeRefina(puesta.itemId, datos)) for (id in validas) {
                    if (tiendaEnProntera(id, datos) != null) continue
                    val a = refinoDeLaNueva(id, puesta, datos).takeIf { it > 0 } ?: continue
                    if (va.vale(datos.objeto(id), a) + va.recibe(id, pieza.ranura) + va.conjuntoDeNueva(id) <= valePuesta + 0.01) continue
                    // Ya cayó y espera en la mochila: no llegó a prepararse ([nivelParaSuperar]: sin el material, sin zeny o sin viaje a la forja).
                    val suya = mochila.firstOrNull { it.itemId == id && !it.equipado && it.cantidad > 0 }
                    if (suya != null) return Linea(pieza.ranura, pieza, Estado.SE_QUEDA, puesta.itemId, "${nombre(puesta.itemId)}: se queda hasta refinar " +
                        "${nombre(id)}, que ya tienes en la mochila, a +$a con pasos seguros (${loQuePide(id, suya.refino, a, datos)}): entonces me la pongo.")
                    if (!datos.caeDeComunes(id)) continue
                    val cae = datos.objeto(id)?.let { dondeCae(it, nivel, datos) } ?: continue
                    return Linea(pieza.ranura, pieza, Estado.CAE, id, "${nombre(id)}: $cae (objetivo: a +$a, con pasos seguros, rinde más que " +
                        "${nombre(puesta.itemId)}, que no se refina).", vacia = vacia)
                }
                return Linea(pieza.ranura, pieza, Estado.SE_QUEDA, puesta.itemId, "${nombre(puesta.itemId)}: se queda (rinde igual o más que ${nombre(pieza.item)}).")
            }
            val meta = validas.firstOrNull() ?: pieza.item
            val o = datos.objeto(meta)
            if (validas.isEmpty() && pideNivel != null)
                return Linea(pieza.ranura, pieza, Estado.PIDE_NIVEL, pieza.item, "${nombre(pieza.item)}: se usa desde el nivel $pideNivel.", vacia = vacia)
            val cae = o?.let { dondeCae(it, nivel, datos) }
            return if (cae != null) Linea(pieza.ranura, pieza, Estado.CAE, meta, "${nombre(meta)}: $cae (objetivo; no se vende en la plaza de Prontera).", vacia = vacia)
            else Linea(pieza.ranura, pieza, Estado.OTRA_FUENTE, meta,
                "${nombre(meta)}: " + (o?.let { deMvp(it, datos) } ?: if (o?.tiendas?.isNotEmpty() == true) "se vende fuera de la plaza de Prontera (${o.tiendas.first()})"
                    else "sale de misiones o cajas") + " (objetivo).", vacia = vacia)
        }

        /**
         * Lo que decide un conjunto entero de la build en sus lugares (v1.368, Angel: «Si mide los conjuntos»), por ranura: la pieza y su línea (null
         * = ese lugar lo ocupa la pieza de otra ranura, un casco de arriba y medio). Con todas sus piezas en su poder manda la medida del motor de
         * caza ([ConjuntosMedidos]) y no la cuenta pieza por pieza, que no armaba el conjunto (cada pieza sola perdía con la puesta) o lo desarmaba.
         * De los que se deciden juntos ([gruposDeConjuntos]), con lo medido con las mismas copias que tiene ahora ([ConjuntosMedidos.Medidos.exacta]):
         * - El que más sube con sus piezas tal como están, si sube [ConjuntosMedidos.PARA_PONER] o más frente a lo que lleva: se lo pone entero
         *   (las que ya lleva se quedan y las de la mochila entran todas: [Linea.conConjunto]).
         * - Si no, el que lleva entero se queda mientras no rinda [ConjuntosMedidos.PARA_DEJAR] menos que lo de fuera que tiene en la mochila.
         * - Si no, el que subiría eso con sus piezas a su refino seguro: las de la mochila que les falta refino se refinan ahí antes
         *   ([Estado.PREPARAR]); sin el material, lo puesto se queda y dice lo que pide.
         * Sin medir con lo que tiene ahora (los primeros minutos después de abrir la app, o le acaba de caer o de refinar una pieza), el que lleva
         * entero se queda: no se desarma por una cuenta que la medida va a corregir (y lo que la app quita no vuelve en un día: [RecienQuitadas]).
         * Los demás lugares, y el conjunto que no se mide (el del que solo apoya, el de accesorios), como siempre.
         */
        val delConjunto = HashMap<RanuraDeBuild, Pair<Int, (PiezaDeBuild) -> Linea>?>()
        run {
            val medibles = deLaBuildEnteros.filter { it.seMide }
            fun conRefino(o: EnMochila) = nombre(o.itemId) + (if (o.refino > 0) " +${o.refino}" else "")
            for (g in gruposDeConjuntos(medibles)) {
                val completos = g.filter { it.completo }
                if (completos.isEmpty()) continue
                fun decide(p: PiezaDeConjunto, linea: (PiezaDeBuild) -> Linea) {
                    for (r in RanuraDeBuild.values().filter { it.mascara and p.donde != 0 }) delConjunto[r] = if (r == p.ranura) p.id to linea else null
                }
                fun entero(c: Candidato) = "${if (c.union) "los conjuntos" else "el conjunto"} ${c.nombre(datos)} ${if (c.union) "enteros" else "entero"}"
                /** Las piezas de [c] que ya lleva se quedan puestas (o entra su copia de la mochila con más refino: es la misma pieza). */
                fun dejar(c: Candidato, porque: String) {
                    for (p in c.piezas) {
                        val o = p.suya!!
                        if (!o.equipado) continue
                        decide(p) { pieza ->
                            mejorCopia(o)?.let { copia -> usados += copia.indice; lineaDeMejorCopia(pieza, copia, o) }
                                ?: Linea(pieza.ranura, pieza, Estado.PUESTO, o.itemId, "${conRefino(o)}: puesta ($porque).", conConjunto = c.lugares)
                        }
                    }
                }
                /** El que lleva entero (de los dos que comparten una pieza, los dos). */
                val puesto = completos.filter { c -> c.piezas.all { it.suya!!.equipado } }.maxByOrNull { it.piezas.size }
                /** Lo medido con las mismas copias que tiene ahora. */
                fun medida(c: Candidato) = medidos?.exacta(c.clave, c.copias())
                val actual = g.firstNotNullOfOrNull { medida(it)?.actual }
                if (actual == null) {
                    // Sin medir con lo que tiene ahora (los primeros minutos, o le acaba de caer o de refinar una pieza): el que lleva entero se queda
                    // hasta que se mida. El que nunca se mide (el que solo apoya) sigue con lo que vale cada bono.
                    if (puesto != null && (medidos == null || g.any { medidos.ultima(it.clave) != null }))
                        dejar(puesto, "va con ${entero(puesto)}, que pide su build")
                    continue
                }
                // El que más sube con sus piezas tal como están.
                val mejor = completos.mapNotNull { c -> medida(c)?.let { m -> m.comoEsta?.let { Triple(c, m, it) } } }.maxByOrNull { it.third }
                if (mejor != null && mejor.first !== puesto && mejor.third - actual >= ConjuntosMedidos.PARA_PONER) {
                    val (c, m, ya) = mejor
                    val porque = "${entero(c)} ${ConjuntosMedidos.sube(ya - actual, m.grupo, c.union)} frente a lo que llevas, medido con el motor de caza"
                    dejar(c, "va con ${entero(c)}")
                    for (p in c.piezas) {
                        val o = p.suya!!
                        if (o.equipado) continue
                        usados += o.indice
                        val vacia = puestos.none { it.puesto.toInt() and p.donde != 0 }
                        decide(p) { pieza -> Linea(pieza.ranura, pieza, Estado.EN_MOCHILA, o.itemId, "${conRefino(o)}${conRunas(o)}: la tienes en la mochila; " +
                            "me la pongo: $porque.", indice = o.indice, vacia = vacia, conConjunto = c.lugares) }
                    }
                    continue
                }
                if (puesto != null && actual > ConjuntosMedidos.PARA_DEJAR) {
                    dejar(puesto, "va con ${entero(puesto)}, que es como más le rinde según el motor de caza")
                    continue
                }
                // Entero rendiría, pero a alguna de la mochila le falta refino: se refina ahí (pasos seguros) y, cuando lleguen, se pone el conjunto.
                val (c, m) = completos.mapNotNull { c -> medida(c)?.takeIf { it.refinado - actual >= ConjuntosMedidos.PARA_PONER }?.let { c to it } }
                    .maxByOrNull { it.second.refinado } ?: continue
                val asi = "${entero(c)}: con sus piezas a su refino seguro ${ConjuntosMedidos.sube(m.refinado - actual, m.grupo, c.union)} (medido con el motor de caza)"
                for (p in c.piezas) {
                    val o = p.suya!!
                    val hasta = m.refinos[p.id] ?: 0
                    val ocupa = puestos.firstOrNull { it.puesto.toInt() and p.donde != 0 }
                    // La puesta sube con el refino de siempre; en un lugar vacío, la guía se la pone ya.
                    if (o.equipado || o.refino >= hasta || ocupa == null) continue
                    if (llegaA(o, hasta)) {
                        usados += o.indice
                        decide(p) { pieza -> Linea(pieza.ranura, pieza, Estado.PREPARAR, o.itemId, "${conRefino(o)}: la tienes en la mochila; la refino ahí " +
                            "a +$hasta (pasos seguros, con el material que ya tiene) para ponerme $asi.", indice = o.indice, refinarA = hasta) }
                    } else decide(p) { pieza -> Linea(pieza.ranura, pieza, Estado.SE_QUEDA, ocupa.itemId, "${conRefino(ocupa)}: se queda hasta refinar " +
                        "${nombre(o.itemId)}, que ya tienes en la mochila, a +$hasta con pasos seguros (${loQuePide(o.itemId, o.refino, hasta, datos)}), " +
                        "para ponerme $asi.") }
                }
            }
        }

        val lineas = ArrayList<Linea>()
        /** Lo que la guía decidió para cada lugar de accesorio (8 o 128; v1.340). */
        val deCadaLugar = HashMap<Int, Linea>()
        for (pieza in fase.piezas) {
            when (pieza.ranura) {
                RanuraDeBuild.ARMA, RanuraDeBuild.MUNICION -> {
                    val lleva = puestos.firstOrNull { it.puesto.toInt() and pieza.ranura.mascara != 0 }
                    fun atk(id: Int, refino: Int) = datos.objeto(id)?.equipo?.let { e -> e.atk + refino * Luchador.refinoArma(e.nivel) }
                    // Con el arma del Eden puesta, las dos cuentas a la vista (la del Eden no se compra; la de la build sí se refina).
                    val delEden = pieza.ranura == RanuraDeBuild.ARMA && lleva != null && DirectorDeEquipo.esDelEden(datos.objeto(lleva.itemId))
                    lineas += Linea(pieza.ranura, pieza, if (lleva != null && lleva.itemId in pieza.todas) Estado.PUESTO else Estado.LO_DECIDE_EL_ARMA, pieza.item,
                        if (lleva != null && lleva.itemId in pieza.todas) "${nombre(lleva.itemId)}: puesta."
                        else "${nombre(pieza.item)}: la elige el cálculo de armas (EXP por hora con el tipo de arma de la build)" +
                            (lleva?.let { l -> "; ahora: ${nombre(l.itemId)}" + (if (l.refino > 0) " +${l.refino}" else "") +
                                (if (delEden) " (del Eden, ATQ ${atk(l.itemId, l.refino) ?: "?"}; la de la build, ATQ ${atk(pieza.item, 0) ?: "?"} a +0)" else "") } ?: "") + ".")
                }
                RanuraDeBuild.ACCESORIO -> Unit
                RanuraDeBuild.SEGUNDA_ARMA -> lineas += DosArmas.linea(pieza, build, fase, nivel, clase, mochila, datos, usados, v::fija) { dondeCae(it, nivel, datos) }
                else -> {
                    if (pieza.ranura == RanuraDeBuild.ESCUDO && dosManos) {
                        lineas += Linea(pieza.ranura, pieza, Estado.SE_QUEDA, pieza.item, "${nombre(pieza.item)}: con arma de dos manos no va escudo.")
                        continue
                    }
                    // El lugar que decide un conjunto entero medido con el motor de caza (v1.368; [delConjunto]).
                    if (pieza.ranura in delConjunto) {
                        delConjunto[pieza.ranura]?.let { (_, linea) -> lineas += linea(pieza) }
                        continue
                    }
                    val m = pieza.ranura.mascara
                    val puesta = puestos.firstOrNull { it.puesto.toInt() and m != 0 }
                    val deLaBuild = deEstaFaseOSiguiente(pieza.ranura)
                    val enBuild = puesta != null && puesta.itemId in deLaBuild
                    // Con cartas que no se dejan (v1.382; [Encaje.fija]): las que ninguna build pide ahí, o la carta que se queda en su pieza. Con una
                    // carta de paso se cambia como cualquier otra, contando lo que vale la carta.
                    val fija = puesta != null && v.fija(puesta)
                    // Lo de la mochila que no es de la build y rinde más que lo puesto (gratis y ya). No si lo puesto se queda por sus cartas, ni si
                    // la pieza de la build que tiene en la mochila rinde igual o más, ni si la de la build puesta lo supera refinándola
                    // con pasos seguros y el material que ya tiene (el refino automático la sube).
                    val fuera = if (fija) null else mejorDeLaMochila(m, puesta, pieza.todas.toSet())
                    // Las de la build que tiene en la mochila y ya se puede poner, de esta fase o de una siguiente (v1.224), con las cartas que
                    // recibirían: si alguna rinde igual o más que la de fuera, va esa.
                    val deLaBuildEnMochila = mochila.filter { o -> !o.equipado && o.cantidad > 0 && o.itemId in deLaBuild && o.indice !in usados &&
                        datos.objeto(o.itemId)?.equipo?.let { e -> e.donde and m != 0 && e.donde and 2 == 0 && e.nivelMinimo <= nivel &&
                            DirectorDeEquipo.claseValida(e, clase, nivel) } == true }
                        .maxOfOrNull { v.puntaje(it, pieza.ranura) }
                    // La de la build puesta y otra igual en la mochila que rinde más (sus runas o su refino): v1.189.
                    val copia = if (enBuild) mejorCopia(puesta!!) else null
                    // La de la build puesta y otra de la build en la mochila que conviene más (v1.224): la que cayó, la que recibe su carta.
                    val otra = if (enBuild) otraDeLaBuild(pieza, puesta!!) else null
                    val otraYa = otra?.takeIf { it.second == 0 }?.first
                    // La de la build puesta y otra de la build de la tienda que conviene más (v1.224): la que la fase pone antes.
                    val compra = if (enBuild && otra == null && copia == null) compraDeLaBuild(pieza, puesta!!) else null
                    // Con «Solo la build» (v1.356), en un lugar vacío va la de la build aunque la de fuera rinda más.
                    val ponerFuera = fuera != null && (deLaBuildEnMochila == null || !(soloLaBuild && puesta == null) && valorDe(fuera) > deLaBuildEnMochila + 0.01) &&
                        (copia == null || valorDe(fuera) > valorDe(copia) + 0.01) && !(enBuild && llegaRefinando(puesta!!, valorDe(fuera)))
                    lineas += when {
                        ponerFuera -> { usados += fuera!!.indice; lineaDeLaMochila(pieza, fuera, puesta) }
                        otraYa != null && (copia == null || otraYa.efectivo > v.efectivo(copia, pieza) + 0.01) ->
                            { usados += otraYa.o.indice; lineaDeOtra(pieza, otraYa, puesta!!) }
                        copia != null -> { usados += copia.indice; lineaDeMejorCopia(pieza, copia, puesta!!) }
                        otra != null -> { usados += otra.first.o.indice; lineaDeOtra(pieza, otra.first, puesta!!, refinarA = otra.second) }
                        enBuild && compra != null -> lineaDeCompra(pieza, compra, puesta!!)
                        enBuild -> {
                            // La puesta es de la build, pero para ese lugar se busca la pieza de un conjunto medido con el motor de caza (v1.368): queda
                            // dicho, para que el panel no diga solo «puesta» mientras la lista de farmeo busca otra.
                            val busca = enteros.firstNotNullOfOrNull { e -> e.medida?.let { med -> e.porFarmear.firstOrNull { it.second == pieza.ranura }?.let { Triple(e, med, it.first) } } }
                            Linea(pieza.ranura, pieza, Estado.PUESTO, puesta!!.itemId, "${nombre(puesta.itemId)}${if (puesta.refino > 0) " +${puesta.refino}" else ""}: puesta" +
                                (busca?.let { (e, med, id) -> "; se queda hasta tener ${if (e.conjuntos.size > 1) "enteros los conjuntos" else "entero el conjunto"} " +
                                    "${e.conjuntos.joinToString(" y ") { c -> Conjuntos.nombre(c, datos) }}, que ${ConjuntosMedidos.sube(e.sube, med.grupo, e.conjuntos.size > 1)} " +
                                    "frente ${e.frente} (medido con el motor de caza; para este lugar busca ${nombre(id)})" } ?: "") + ".")
                        }
                        fija ->
                            Linea(pieza.ranura, pieza, Estado.SE_QUEDA, puesta!!.itemId, "${nombre(puesta.itemId)}: se queda (tiene cartas).")
                        else -> conseguir(pieza, m, puesta == null, 0, puesta)
                    }
                }
            }
        }
        // Las ranuras que la fase de la build no pide (un casco del medio, la capa…): lo mejor de la mochila si rinde más que lo
        // puesto (el equipo del Eden casi siempre trae alguna).
        val cubiertas = fase.piezas.map { it.ranura }.toSet()
        for (r in listOf(RanuraDeBuild.ARMADURA, RanuraDeBuild.CALZADO, RanuraDeBuild.CAPA, RanuraDeBuild.ARRIBA, RanuraDeBuild.MEDIO, RanuraDeBuild.ABAJO, RanuraDeBuild.ESCUDO)) {
            if (r in cubiertas || (r == RanuraDeBuild.ESCUDO && dosManos)) continue
            // El de un conjunto entero que una fase siguiente pide ahí (v1.368; [delConjunto]).
            if (r in delConjunto) {
                delConjunto[r]?.let { (id, linea) -> lineas += linea(PiezaDeBuild(r, id, emptyList(), "del conjunto que pide su build")) }
                continue
            }
            val puesta = puestos.firstOrNull { it.puesto.toInt() and r.mascara != 0 }
            // Lo que ocupa esta ranura es de la build (unas Gafas de arriba y medio) o tiene cartas que no se dejan ([Encaje.fija]): no se toca
            // desde aquí; solo, si es de la build, por otra igual de la mochila que rinda más (v1.189: sus runas o su refino).
            if (puesta != null && v.fija(puesta)) continue
            if (puesta != null && puesta.itemId in enLaBuild) {
                mejorCopia(puesta)?.let { c -> usados += c.indice; lineas += lineaDeMejorCopia(PiezaDeBuild(r, c.itemId, emptyList(), "de la build"), c, puesta) }
                continue
            }
            val o = mejorDeLaMochila(r.mascara, puesta, emptySet()) ?: continue
            usados += o.indice
            lineas += lineaDeLaMochila(PiezaDeBuild(r, o.itemId, emptyList(), "fuera de la build"), o, puesta)
        }
        // Accesorios: dos ranuras (8 y 128). Lo que ya es de la build se queda; lo que falta va a una ranura libre o en lugar
        // de un accesorio que no es de la build (que no se quede por sus cartas y que rinda menos).
        val piezasAcc = fase.piezas.filter { it.ranura == RanuraDeBuild.ACCESORIO }
        if (piezasAcc.isNotEmpty()) {
            val enBuild = deEstaFaseOSiguiente(RanuraDeBuild.ACCESORIO)
            val accesorios = puestos.filter { it.puesto.toInt() and 136 != 0 }.toMutableList()
            // Las cartas de accesorio, repartidas entre los dos lugares como las encaja [Encaje] (v1.224; [Valoracion.paraElLugarDe]).
            val accesoriosPuestos = accesorios.toList()
            val pendientes = ArrayList<PiezaDeBuild>()
            val vaciasAcc = listOf(RanuraDeBuild.ACCESORIO_1, RanuraDeBuild.ACCESORIO_2).count { r -> accesorios.none { it.puesto.toInt() and r != 0 } }
            val parejas = emparejar(piezasAcc, accesorios, enBuild, siguientes, accesoriosSueltos(mochila, datos, nivel, clase), vaciasAcc).toMutableList()
            // Lo que la guía ya eligió para los otros lugares (comprar o ponerse de la mochila): las cartas que recibe tienen dueño. Las compras
            // van en un viaje: con dos lugares y una sola Carta Zerom, no se compran dos Cinturones [1] contando la misma carta.
            val elegidos = ArrayList<EnMochila>()
            // Los accesorios de la build puestos que la guía cambia en su lugar: quedan libres para otro lugar (v1.224).
            val liberados = ArrayList<EnMochila>()
            fun elegido(l: Linea): Linea {
                when (l.estado) {
                    Estado.COMPRAR -> elegidos += EnMochila(-1 - elegidos.size, l.objeto, 5, 1, 0L, 0)
                    Estado.EN_MOCHILA, Estado.PREPARAR -> mochila.firstOrNull { it.indice == l.indice }?.let { elegidos += it }
                    else -> Unit
                }
                return l
            }
            /**
             * Lo que [p] gana gratis en el lugar de su accesorio [ya] (otro de la build o una copia mejor de la mochila, como abajo), sin contar
             * [sin] (lo que ya tomó el otro lugar, con su carta): la pieza de la mochila y cuánto más rinde que la puesta, o null.
             */
            fun gratis(p: PiezaDeBuild, ya: EnMochila, sin: EnMochila?): Pair<EnMochila, Double>? {
                val va = v.paraElLugarDe(ya, accesoriosPuestos).sinLasDe(listOfNotNull(sin))
                val nuevo = sin != null && usados.add(sin.indice)
                try {
                    val copia = mejorCopia(ya, accesorio = true)
                    val otro = otraDeLaBuild(p, ya, ya.puesto.toInt() and 136, va)?.first
                    val antes = va.efectivo(ya, p)
                    return when {
                        otro != null && (copia == null || otro.efectivo > va.efectivo(copia, p) + 0.01) -> otro.o to otro.efectivo - antes
                        copia != null -> copia to va.efectivo(copia, p) - antes
                        else -> null
                    }
                } finally {
                    if (nuevo) usados.remove(sin!!.indice)
                }
            }
            fun gratis(i: Int, sin: EnMochila?) = gratis(piezasAcc[i], parejas[i]!!, sin)
            var emparejados = piezasAcc.indices.filter { parejas[it] != null }
            fun total(primero: Int, segundo: Int): Double {
                val toma = gratis(primero, null)
                return (toma?.second ?: 0.0) + (gratis(segundo, toma?.first)?.second ?: 0.0)
            }
            /** Lo que rinden [i1] e [i2] puestos, cada uno en el lugar de la pieza donde rinde más (con las cartas que reciben). */
            fun puestosAsi(i1: EnMochila, i2: EnMochila): Double {
                val (pa, pb) = piezasAcc
                val juntos = listOf(i1, i2)
                fun ef(i: EnMochila, p: PiezaDeBuild) = v.paraElLugarDe(i, juntos).efectivo(i, p)
                return maxOf(ef(i1, pa) + ef(i2, pb), ef(i2, pa) + ef(i1, pb))
            }
            if (piezasAcc.size == 2 && emparejados.size == 2) {
                // Un accesorio de las dos listas ([w]) puesto en el lugar de una pieza y, en el otro, uno que solo es de la otra ([x], sin
                // cartas): si la mochila tiene algo de la lista de la primera que supera a [x] pero no a [w], [w] pasa a ser de la otra pieza y
                // lo de la mochila va en lugar de [x] (v1.224). El Ninja al 72 con el Anillo Elemental Menor (de las dos listas) y el Broche
                // (AGI +2) puestos, y el Broche [1] con la Carta Kukre en la mochila: se pone el Broche [1] en lugar del Broche (SP +10 más) y
                // la carta se encaja; antes se quedaba todo como estaba. Solo si lo que queda puesto rinde más (no por el orden de las listas).
                val ordenAntes = if (total(1, 0) > total(0, 1) + 0.01) listOf(1, 0) else listOf(0, 1)
                val tomaAntes = gratis(ordenAntes[0], null)
                val segundaAntes = gratis(ordenAntes[1], tomaAntes?.first)
                val quedan = MutableList(2) { parejas[it]!! }
                tomaAntes?.let { quedan[ordenAntes[0]] = it.first }; segundaAntes?.let { quedan[ordenAntes[1]] = it.first }
                var mejor = puestosAsi(quedan[0], quedan[1])
                var cruce: Int? = null
                for (a in 0..1) {
                    val b = 1 - a
                    val w = parejas[a]!!; val x = parejas[b]!!
                    if (w.itemId !in piezasAcc[b].todas || x.cartas.any { it > 0 }) continue
                    // Lo mejor de la mochila para la pieza [a] en lugar de [x] (que no es de su lista), como lo pondría [conseguir].
                    val vx = v.paraElLugarDe(x, accesoriosPuestos)
                    val suyas = vx.lasDe(piezasAcc[a], enBuild)
                    val nueva = mochila.filter { o -> !o.equipado && o.cantidad > 0 && o.indice !in usados && o.itemId in suyas &&
                            datos.objeto(o.itemId)?.equipo?.let { e -> e.donde and 136 != 0 && e.donde and 2 == 0 && e.nivelMinimo <= nivel &&
                                DirectorDeEquipo.claseValida(e, clase, nivel) } == true }
                        .filter { vx.puntaje(it, RanuraDeBuild.ACCESORIO) + 0.01 >= valorDe(x) }
                        .maxByOrNull { vx.efectivo(it, piezasAcc[a]) } ?: continue
                    val queda = gratis(piezasAcc[b], w, nueva)?.first ?: w
                    val asi = puestosAsi(queda, nueva)
                    if (asi > mejor + 0.01) { mejor = asi; cruce = a }
                }
                cruce?.let { a ->
                    val b = 1 - a
                    accesorios += parejas[b]!!
                    parejas[b] = parejas[a]
                    parejas[a] = null
                    emparejados = listOf(b)
                }
            }
            // Con los dos lugares emparejados, primero el que más gana con lo de la mochila que les sirve a los dos (v1.224): el Ninja con el
            // Broche [1] y la Carta Kukre en uno, el Broche en el otro y un Anillo Elemental Menor en la mochila (de las dos listas) se lo ponía
            // en lugar del Broche [1] (el primero) y la carta quedaba en la mochila; así va en lugar del Broche, que rinde menos.
            val orden = if (emparejados.size != 2) emparejados
                else if (total(emparejados[1], emparejados[0]) > total(emparejados[0], emparejados[1]) + 0.01) emparejados.reversed() else emparejados
            val deLosEmparejados = HashMap<Int, Linea>()
            for (i in orden) {
                val p = piezasAcc[i]
                val ya = parejas[i]!!
                val lugar = ya.puesto.toInt() and 136
                val va = v.paraElLugarDe(ya, accesoriosPuestos).sinLasDe(elegidos)
                // Otro igual en la mochila que rinde más (sus runas o su refino): va en la misma ranura (v1.189).
                val copia = mejorCopia(ya, accesorio = true)
                // Otro de la build que conviene más (v1.224: el Anillo Espiritual que cayó, en lugar de un Rosario): en la misma ranura.
                val otro = otraDeLaBuild(p, ya, lugar, va)?.first
                val compra = if (otro == null && copia == null) compraDeLaBuild(p, ya, lugar, va) else null
                val l = elegido(when {
                    otro != null && (copia == null || otro.efectivo > va.efectivo(copia, p) + 0.01) ->
                        { usados += otro.o.indice; lineaDeOtra(p, otro, ya, ponerEn = lugar, va = va) }
                    copia != null -> { usados += copia.indice; lineaDeMejorCopia(p, copia, ya, ponerEn = lugar) }
                    compra != null -> lineaDeCompra(p, compra, ya, ponerEn = lugar)
                    else -> Linea(RanuraDeBuild.ACCESORIO, p, Estado.PUESTO, ya.itemId, "${nombre(ya.itemId)}: puesto.")
                })
                if (l.estado == Estado.EN_MOCHILA || l.estado == Estado.COMPRAR) liberados += ya
                deLosEmparejados[i] = l
                deCadaLugar[lugar] = l
            }
            // Las líneas, en el orden de la fase.
            piezasAcc.forEachIndexed { i, p -> deLosEmparejados[i]?.let { lineas += it } ?: run { pendientes += p } }
            /**
             * [l], o, si compra para el lugar de [p], esperar el accesorio de la build que otro lugar deja y le sirve a [p] ([liberados]) si rinde
             * lo mismo o más que lo que compraría: va a este lugar al cambiarlo en el suyo. Las compras van en un viaje: el Herrero al 28, con los
             * Guantes puestos, la Carta Tarou y una ranura libre, compraba un Cinturón [1] para cambiar los Guantes (por la carta) y otro para la
             * libre; los Guantes pasaban a la libre y el segundo Cinturón [1] (40.000 z) quedaba en la mochila.
             */
            fun oLiberado(p: PiezaDeBuild, l: Linea, va: Valoracion): Linea {
                if (l.estado != Estado.COMPRAR) return l
                val compra = va.vale(datos.objeto(l.objeto)) + va.recibe(l.objeto, RanuraDeBuild.ACCESORIO)
                val libre = liberados.filter { it.itemId in va.lasDe(p, enBuild) && va.puntaje(it, RanuraDeBuild.ACCESORIO) + 0.01 >= compra }
                    .maxByOrNull { va.puntaje(it, RanuraDeBuild.ACCESORIO) } ?: return l
                liberados.remove(libre)
                return Linea(RanuraDeBuild.ACCESORIO, p, Estado.SE_QUEDA, libre.itemId, "${nombre(libre.itemId)}: pasa a este lugar cuando lo cambie en el " +
                    "suyo; no compro ${nombre(l.objeto)}.", ponerEn = l.ponerEn, vacia = l.vacia)
            }
            val ocupadas = puestos.filter { it.puesto.toInt() and 136 != 0 }.fold(0) { m, a -> m or (a.puesto.toInt() and 136) }
            val libres = listOf(RanuraDeBuild.ACCESORIO_2, RanuraDeBuild.ACCESORIO_1).filter { ocupadas and it == 0 }.toMutableList()
            for (p in porLoQueRinden(pendientes, v.paraElLugarDe(null, accesoriosPuestos), mochila, datos, nivel, clase, enBuild)) {
                val lugar = libres.removeFirstOrNull()
                if (lugar != null) {
                    val va = v.paraElLugarDe(null, accesoriosPuestos).sinLasDe(elegidos)
                    lineas += elegido(oLiberado(p, conseguir(p, 136, true, lugar, null, va), va)).also { deCadaLugar[lugar] = it }; continue
                }
                // Sin ranura libre: en lugar de uno que no es de la build, que no se quede por sus cartas y que rinda menos.
                val cambiable = accesorios.filter { !v.fija(it) }.minByOrNull { valorDe(it) + v.cartasDe(it) }
                if (cambiable == null) {
                    lineas += Linea(RanuraDeBuild.ACCESORIO, p, Estado.SE_QUEDA, p.item, "${nombre(p.item)}: tus dos accesorios se quedan (tienen cartas).")
                    continue
                }
                accesorios.remove(cambiable)
                val va = v.paraElLugarDe(cambiable, accesoriosPuestos).sinLasDe(elegidos)
                val lugarDeEse = cambiable.puesto.toInt() and 136
                lineas += elegido(oLiberado(p, conseguir(p, 136, false, lugarDeEse, cambiable, va), va)).also { deCadaLugar[lugarDeEse] = it }
            }
        }
        // Los accesorios de la mochila que no son de la build (v1.340), como en las demás ranuras ([mejorDeLaMochila]): el que cayó con buenas
        // runas va en el lugar que menos rinde, si rinde más que lo puesto y que lo que la guía se pondría ahí de la mochila. Antes se quedaba
        // en la mochila (y se vendía) aunque la ranura estuviera vacía. Lo que la guía compraría para ese lugar espera a la próxima revisión:
        // se compra si rinde más que el que se puso. Lo puesto que se queda por sus cartas no se cambia ([Encaje.fija]).
        val accPuestos = puestos.filter { it.puesto.toInt() and 136 != 0 }
        fun rindeEnElLugar(lugar: Int): Double {
            val puesta = accPuestos.firstOrNull { it.puesto.toInt() and lugar != 0 }
            val suya = deCadaLugar[lugar]?.takeIf { it.estado == Estado.EN_MOCHILA }?.let { l -> mochila.firstOrNull { it.indice == l.indice } }
            return listOfNotNull(puesta, suya).maxOfOrNull { v.paraElLugarDe(puesta, accPuestos).puntaje(it, RanuraDeBuild.ACCESORIO) } ?: 0.0
        }
        for (lugar in listOf(RanuraDeBuild.ACCESORIO_2, RanuraDeBuild.ACCESORIO_1).sortedBy { rindeEnElLugar(it) }) {
            val puesta = accPuestos.firstOrNull { it.puesto.toInt() and lugar != 0 }
            if (puesta != null && (v.fija(puesta) || puesta.puesto.toInt() and 136 == 136)) continue
            // Con «Solo la build» (v1.356), solo en un lugar vacío donde la guía no se pone nada suyo.
            if (soloLaBuild && (puesta != null || deCadaLugar[lugar]?.estado == Estado.EN_MOCHILA)) continue
            val o = accesoriosSueltos(mochila, datos, nivel, clase).filter { it.indice !in usados && it.itemId !in enLaBuild && it.cartas.none { c -> c > 0 } &&
                    datos.objeto(it.itemId)!!.equipo!!.donde and lugar != 0 }
                .maxByOrNull { valorDe(it) } ?: continue
            if (valorDe(o) <= rindeEnElLugar(lugar) + 0.01) continue
            val antes = deCadaLugar[lugar]
            if (antes?.estado == Estado.EN_MOCHILA) antes.indice?.let { usados -= it }
            usados += o.indice
            val l = lineaDeLaMochila(antes?.pieza ?: PiezaDeBuild(RanuraDeBuild.ACCESORIO, o.itemId, emptyList(), "fuera de la build"), o, puesta).copy(ponerEn = lugar)
            val i = lineas.indexOfFirst { it === antes }
            if (i >= 0) lineas[i] = l else lineas += l
            deCadaLugar[lugar] = l
        }
        val fuera = if (calcularFuera) mejorFuera(build, fase, nivel, clase, mochila, datos, v, lineas, deCadaLugar, protegidas, dosManos, ::rindePuesta) { puesta, meta ->
            puesta.itemId in enLaBuild && llegaRefinando(puesta, meta) } else emptyList()
        var compradasFuera = 0
        if (fueraDeLaBuild) for (a in fuera.filter { it.fuente == Fuente.TIENDA }) {
            // Lo gratis primero: si la guía ya se pone algo de la mochila (o lo prepara) en una de sus ranuras, la compra espera a la próxima
            // revisión (si lo de fuera sigue rindiendo más que eso). Una compra de la build en su lugar se cambia por esta: rinde claramente más.
            // Dos de fuera que se pisan (un casco de arriba y medio y uno del medio), solo la primera.
            if (a.ranuras and compradasFuera != 0) continue
            val suyas = lineas.filter { it.ranura.mascara and a.ranuras != 0 }
            if (suyas.any { it.estado == Estado.EN_MOCHILA || it.estado == Estado.PREPARAR }) continue
            if (probarFuera != null && !probarFuera(a)) continue
            compradasFuera = compradasFuera or a.ranuras
            val pieza = fase.piezas.firstOrNull { it.ranura == a.ranura } ?: PiezaDeBuild(a.ranura, a.itemId, emptyList(), "fuera de la build")
            val queSale = a.sale.joinToString(" y ") { nombre(it.itemId) + (if (it.refino > 0) " +${it.refino}" else "") }.ifBlank { "nada (ranura vacía)" }
            val bonos = bonosTexto(datos.objeto(a.itemId)).takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            val linea = Linea(a.ranura, pieza, Estado.COMPRAR, a.itemId, "${nombre(a.itemId)}$bonos: se compra en ${a.tienda!!.nombre} por " +
                "${"%,d".format(a.precio)} z; no es de la build, pero rinde claramente más que $queSale (que queda en la mochila).",
                tienda = a.tienda, precio = a.precio, vacia = a.sale.isEmpty(), fueraDeBuild = true)
            val i = lineas.indexOfFirst { it in suyas }
            lineas.removeAll(suyas)
            if (i >= 0) lineas.add(minOf(i, lineas.size), linea) else lineas += linea
        }
        // Lo de la fase siguiente, de antemano (v1.233): a [ADELANTO_NIVELES] niveles o menos, lo que esa fase pone en una ranura que la de
        // ahora ya resolvió (puesto o se queda) y se compra en la plaza, con las reglas de siempre: que ya se lo pueda poner y rinda más que
        // lo puesto (o lo supere refinada con pasos seguros), con la preferencia de esa fase. Al tenerla, la guía se la pone o la prepara en la
        // mochila. Sin las armas (las elige el cálculo de armas) ni los accesorios; tampoco lo que cambiaría otra ranura (un casco de arriba
        // y medio): eso, al llegar a la fase.
        val adelanto = ArrayList<Linea>()
        val proxima = build.equipoCompleto.firstOrNull { it.desde > fase.hasta }
        if (proxima != null && proxima.desde - nivel in 1..ADELANTO_NIVELES) {
            val vp = Valoracion(build, proxima, nivel, mochila, datos, perfilDado = perfil, clase = clase)
            for (pieza in proxima.piezas) {
                if (pieza.ranura in setOf(RanuraDeBuild.ARMA, RanuraDeBuild.SEGUNDA_ARMA, RanuraDeBuild.MUNICION, RanuraDeBuild.ACCESORIO)) continue
                if (pieza.ranura == RanuraDeBuild.ESCUDO && dosManos) continue
                val m = pieza.ranura.mascara
                if (lineas.any { it.ranura.mascara and m != 0 && it.estado !in setOf(Estado.PUESTO, Estado.SE_QUEDA) }) continue
                if (adelanto.any { datos.objeto(it.objeto)?.equipo?.donde?.and(m) != 0 }) continue
                val puesta = puestos.firstOrNull { it.puesto.toInt() and m != 0 }
                if (puesta != null && (v.fija(puesta) || puesta.puesto.toInt() and m.inv() != 0)) continue
                val otros = puestos.filter { it !== puesta }.fold(0) { a, o -> a or o.puesto.toInt() }
                val antes = HashSet(usados)
                val l = if (puesta != null && puesta.itemId in pieza.todas) compraDeLaBuild(pieza, puesta, 0, vp)?.let { lineaDeCompra(pieza, it, puesta) }
                    else conseguir(pieza, m, puesta == null, 0, puesta, vp).takeIf { it.estado == Estado.COMPRAR && !it.fueraDeBuild }
                val donde = l?.let { datos.objeto(it.objeto)?.equipo?.donde } ?: 0
                // Que rinda más de verdad que lo puesto (no se gasta en una igual); la que lo supera refinada, la guía la prepara en la mochila.
                val igual = l != null && puesta != null && l.refinarA == 0 && v.puntaje(EnMochila(-1, l.objeto, 5, 1, 0L, 0), pieza.ranura) <= rindePuesta(puesta) + 0.01
                if (l == null || igual || donde and m.inv() and otros != 0 || donde and 2 != 0) { usados.clear(); usados.addAll(antes); continue }
                adelanto += l.copy(texto = "De antemano, para la fase ${proxima.nombre} (desde el nivel ${proxima.desde}): ${l.texto}")
            }
        }
        val tengo = mochila.groupBy { it.itemId }
        val cartas = fase.cartas.map { c ->
            val n = datos.objeto(c.item)?.nombre ?: "carta ${c.item}"
            val puesta = puestos.any { c.item in it.cartas }
            val enMochila = tengo[c.item]?.sumOf { it.cantidad } ?: 0
            val donde = datos.objeto(c.item)?.let { dondeCae(it, nivel, datos) ?: deMvp(it, datos) }
            "${c.ranura.nombre}: $n — " + when {
                puesta -> "ya está puesta."
                // v1.185: la encaja sola la sesión ([Encaje]) en la pieza de la build, puesta y con encaje libre; si espera, por qué (v1.382).
                enMochila > 0 -> "la tienes ($enMochila); " + (Encaje.porQueEspera(build, nivel, c.item, mochila, datos, { v.carta(it) }) { r ->
                    lineas.any { it.ranura == r && (it.estado == Estado.EN_MOCHILA || it.estado == Estado.PREPARAR || it.estado == Estado.COMPRAR && !it.vacia) } }
                    ?: "la encajo sola en la pieza que llevas") + "."
                donde != null -> "$donde."
                else -> "sin dónde cae conocido."
            } + (if (c.porque.isNotBlank()) " ${c.porque}" else "")
        }
        val delEden = mochila.filter { it.equipado }.mapNotNull { datos.objeto(it.itemId) }.filter { DirectorDeEquipo.esDelEden(it) }.map { it.nombre }.distinct()
        return Revision(build, fase, lineas, cartas, fuera, adelanto, delEden)
    }

    /**
     * Lo mejor de fuera de la build para cada ranura que no es de arma ni de accesorio (v1.230; [Alcanzable]): la pieza que se vende en la
     * plaza de Prontera o cae de un monstruo común en un mapa que ya abre a su nivel, que se puede poner ya (clase y nivel), que no tiene (lo
     * de la mochila lo pone la guía si rinde más) y que no pisa una ranura protegida ([protegidas]: con una pieza de la build o que se queda por sus
     * cartas; la suya sí, si no se queda). Tiene que superar por un margen ([margenFuera]) lo que la build le da en esas ranuras: lo puesto o lo
     * que la guía se pone o compra ([lineas]), con la preferencia de la build; la que cae, también lo de la build que cae en un mapa que ya
     * abre. Así la build desempata: lo de fuera entra solo si rinde claramente más. Y no la de la build puesta que la supera refinándola con
     * pasos seguros ([llega]: la guía la refina). Una por fuente y ranura, la que más gana; lo que cae, solo si gana más que lo que se
     * compraría.
     *
     * v1.340: todo lo que cae trae runas. Si con las de una pieza del medio ([RunasQueCaen]) rinde claramente más, también se busca
     * ([Alcanzable.porRunas]), aunque la pieza sola no: la que más da por monstruo (lo que gana por lo que cae), una por ranura. Solo en las
     * ranuras que la fase no pide (el casco de abajo) y en los accesorios, que antes no se miraban; en las demás, la pieza de la build, que
     * es la que recibe el refino y la carta. De la plaza, los accesorios siguen sin comprarse (no traen runas, y sus dos lugares van con la
     * build).
     */
    private fun mejorFuera(build: Build, fase: EquipoDeFase, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego,
                           v: Valoracion, lineas: List<Linea>, deCadaLugar: Map<Int, Linea>, protegidas: Int, dosManos: Boolean,
                           rindePuesta: (EnMochila) -> Double,
                           llega: (EnMochila, Double) -> Boolean): List<Alcanzable> {
        // Solo con lo que vale cada bono para él medido con el motor (o los pesos del que apoya): con los de siempre un punto de STR vale lo
        // mismo para todos y al Pistolero le salía el Sombrero de Magni (STR +2).
        if (v.perfil.pesos == null) return emptyList()
        val u = v.perfil.unidad
        val puestos = mochila.filter { it.equipado }
        val ranuras = listOf(RanuraDeBuild.ARMADURA, RanuraDeBuild.CALZADO, RanuraDeBuild.CAPA, RanuraDeBuild.ARRIBA, RanuraDeBuild.MEDIO,
            RanuraDeBuild.ABAJO, RanuraDeBuild.ESCUDO).filter { it != RanuraDeBuild.ESCUDO || !dosManos }
        val siguientes = build.equipoCompleto.filter { it.desde >= fase.desde }
        fun deEstaFaseOSiguiente(r: RanuraDeBuild): Set<Int> = siguientes.flatMap { f -> f.piezas.filter { it.ranura == r }.flatMap { it.todas } }.toSet()
        val todaLaBuild = build.equipoCompleto.flatMap { f -> f.piezas.flatMap { it.todas } }.toSet()
        val tiene = mochila.filter { it.cantidad > 0 }.map { it.itemId }.toSet()
        fun equipable(e: DatosDelJuego.Equipo) = e.nivelMinimo <= nivel && DirectorDeEquipo.claseValida(e, clase, nivel)
        /** Donde más cae de un monstruo común (no de un MVP: el bot no los ataca), de los mapas que ya abren a su nivel; null si no cae así. */
        fun dondeMas(o: DatosDelJuego.Objeto): DatosDelJuego.DondeCae? =
            o.dondeCae.filter { !it.legendario && it.por100 >= MINIMO_POR100_FUERA && (datos.mapas[it.mapa]?.abre ?: Int.MAX_VALUE) <= nivel }
                .sortedByDescending { it.por100 }
                .firstOrNull { dc -> datos.mapas[dc.mapa]?.spawn.orEmpty().any { (mob, _) ->
                    datos.monstruos[mob]?.let { m -> !m.jefe && m.drops.any { it.first == o.id && it.second > 0 } } == true } }
        /** Lo que rinde para él una de fuera de la build: sin sus encajes (no se le encajan cartas) y con los conjuntos que completa. */
        fun rindeFuera(o: DatosDelJuego.Objeto) = v.vale(o) - (o.equipo?.huecos ?: 0) * 0.5 * u + v.conjuntoDeNueva(o.id)
        /** Lo que la build le da en [r]: lo que la guía se pone o compra ahí, o lo puesto; la de la build, con su preferencia. */
        fun deLaBuild(r: RanuraDeBuild, l: Linea? = lineas.lastOrNull { it.ranura == r }, m: Int = r.mascara): Double {
            val pieza = if (r == RanuraDeBuild.ACCESORIO) l?.pieza?.takeIf { it in fase.piezas } else fase.piezas.firstOrNull { it.ranura == r }
            fun conPreferencia(o: EnMochila) = if (pieza != null && o.itemId in pieza.todas) v.efectivo(o, pieza) else rindePuesta(o)
            val guia = when (l?.estado) {
                Estado.EN_MOCHILA, Estado.PREPARAR -> mochila.firstOrNull { it.indice == l.indice }?.let { conPreferencia(it) }
                Estado.COMPRAR -> if (pieza != null && !l.fueraDeBuild) v.efectivoNueva(l.objeto, pieza) else null
                else -> null
            }
            val puesta = puestos.firstOrNull { it.puesto.toInt() and m != 0 }?.let { conPreferencia(it) } ?: 0.0
            return maxOf(guia ?: 0.0, puesta)
        }
        /** Lo mejor de la build que cae en un mapa que ya abre para [r] (y no tiene): se farmea primero. */
        fun deLaBuildQueCae(r: RanuraDeBuild): Double {
            val pieza = fase.piezas.firstOrNull { it.ranura == r }
            return deEstaFaseOSiguiente(r).mapNotNull { id ->
                val o = datos.objeto(id) ?: return@mapNotNull null
                val e = o.equipo ?: return@mapNotNull null
                if (id in tiene || e.donde and r.mascara == 0 || !equipable(e) || dondeMas(o) == null) return@mapNotNull null
                (if (pieza != null) v.efectivoNueva(id, pieza) else v.vale(o)) - v.huecosVacios(id, emptyList(), r)
            }.maxOrNull() ?: 0.0
        }
        val base = ranuras.associateWith { deLaBuild(it) }
        val conCartas = puestos.filter { v.fija(it) }.fold(0) { m, o -> m or o.puesto.toInt() }
        val mejores = HashMap<Pair<RanuraDeBuild, Fuente>, Pair<Alcanzable, Double>>()
        // Por sus runas (v1.340): la mejor de cada ranura, con lo que da por cada 100 monstruos.
        val porSusRunas = HashMap<RanuraDeBuild, Pair<Alcanzable, Double>>()
        val runas = RunasQueCaen.tipicas(v.perfil)
        fun anotarPorRunas(o: DatosDelJuego.Objeto, r: RanuraDeBuild, frente: Double, sale: List<EnMochila>, ocupa: Int, cae: DatosDelJuego.DondeCae) {
            val valor = rindeFuera(o) + runas
            // En una ranura vacía cualquier cosa suma: basta con que se note.
            val gana = valor - frente
            if (runas <= 0 || gana <= (if (frente <= 0.0) MARGEN_VACIA else margenFuera(frente, u))) return
            if (sale.size == 1 && llega(sale.single(), valor)) return
            val porMonstruo = gana * cae.por100
            if ((porSusRunas[r]?.second ?: 0.0) >= porMonstruo) return
            porSusRunas[r] = Alcanzable(o.id, r, Fuente.CAE, valor, frente, sale, ocupa, mapa = cae.mapa, por100 = cae.por100, porRunas = true) to porMonstruo
        }
        // El lugar de accesorio que menos rinde (de los que no se quedan por sus cartas): ahí iría.
        val lugarAcc = listOf(RanuraDeBuild.ACCESORIO_2, RanuraDeBuild.ACCESORIO_1).filter { it and conCartas == 0 }
            .map { it to deLaBuild(RanuraDeBuild.ACCESORIO, deCadaLugar[it], it) }.minByOrNull { it.second }
        for (o in datos.objetos) {
            val e = o.equipo ?: continue
            if (e.donde and 136 != 0 && e.donde and 136.inv() == 0) {
                val (lugar, frente) = lugarAcc ?: continue
                // Otro igual al que ya lleva sí: son dos lugares, y cada uno que cae trae otras runas.
                if (e.donde and lugar == 0 || o.id in todaLaBuild || !equipable(e)) continue
                val cae = dondeMas(o) ?: continue
                anotarPorRunas(o, RanuraDeBuild.ACCESORIO, frente, puestos.filter { it.puesto.toInt() and lugar != 0 }, lugar, cae)
                continue
            }
            if (e.donde == 0 || e.donde and (2 or 136 or 32768) != 0 || o.id in todaLaBuild || o.id in tiene || !equipable(e)) continue
            val cubre = ranuras.filter { it.mascara and e.donde != 0 }
            val r = cubre.firstOrNull() ?: continue
            // Un escudo con arma de dos manos no (ya no está en [ranuras]); nada que pise una ranura con cartas, ni otra con una de la build.
            if (e.donde and 32 != 0 && dosManos) continue
            if (e.donde and conCartas != 0 || e.donde and (protegidas and r.mascara.inv()) != 0) continue
            val tienda = tiendaEnProntera(o.id, datos)
            val cae = if (tienda == null) dondeMas(o) else null
            if (tienda == null && cae == null) continue
            val frente = cubre.sumOf { base[it] ?: 0.0 } + (if (cae != null) maxOf(0.0, deLaBuildQueCae(r) - (base[r] ?: 0.0)) else 0.0)
            val valor = rindeFuera(o)
            val sale = puestos.filter { it.puesto.toInt() and e.donde != 0 }
            if (valor <= frente + margenFuera(frente, u)) {
                // En una ranura que la build pide, la suya: es la que recibe el refino y la carta.
                if (cae != null && fase.piezas.none { it.ranura in cubre }) anotarPorRunas(o, r, frente, sale, e.donde, cae)
                continue
            }
            // La de la build puesta que la supera refinándola con pasos seguros: la guía la refina (y lo de fuera, puesto, se vendería).
            if (sale.size == 1 && llega(sale.single(), valor - (frente - (base[r] ?: 0.0)))) continue
            val fuente = if (tienda != null) Fuente.TIENDA else Fuente.CAE
            val a = Alcanzable(o.id, r, fuente, valor, frente, sale, e.donde, tienda?.first, tienda?.second ?: 0, cae?.mapa, cae?.por100 ?: 0.0)
            val gana = valor - frente
            val k = r to fuente
            if ((mejores[k]?.second ?: Double.NEGATIVE_INFINITY) < gana) mejores[k] = a to gana
        }
        return ranuras.flatMap { r ->
            val tienda = mejores[r to Fuente.TIENDA]
            val cae = mejores[r to Fuente.CAE]?.takeIf { c -> tienda == null || c.second > tienda.second + 0.01 }
            // La que se busca por sus runas, además: cae más seguido (o la otra no hay).
            listOfNotNull(tienda?.first, cae?.first, porSusRunas[r]?.first)
        } + listOfNotNull(porSusRunas[RanuraDeBuild.ACCESORIO]?.first)
    }

    /** Lo que tiene que sumar con sus runas una pieza para una ranura vacía (v1.340): sin nada puesto, no hace falta el margen entero. */
    private const val MARGEN_VACIA = 0.2

    /**
     * Lo que tiene que caer, por cada 100 monstruos del mapa, una pieza de fuera de la build para buscarla (v1.230): con menos (la Sapatilha de
     * Cristal, 0,01) no cae casi nunca y solo ocuparía la lista.
     */
    const val MINIMO_POR100_FUERA = 0.05

    /**
     * Lo que una pieza de fuera de la build tiene que rendir de más para entrar (v1.230): un punto de su DEF ([PerfilDeRunas.unidad]) o el
     * 10 % de lo que reemplaza, lo que sea más. Con eso la build desempata: lo que rinde casi igual no se compra ni se farmea.
     */
    fun margenFuera(frente: Double, unidad: Double): Double = maxOf(unidad, 0.1 * frente)

    /** «Calzado: Zapatos de Fricco (AGI +2) · cae en Thanatos (2), ~0,20 por cada 100 monstruos · rinde más que Botas (puesta)» (v1.230). */
    fun textoFuera(a: Alcanzable, datos: DatosDelJuego): String {
        val o = datos.objeto(a.itemId)
        val bonos = bonosTexto(o).takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
        val fuente = when (a.fuente) {
            Fuente.TIENDA -> "se vende en ${a.tienda?.nombre ?: "la plaza de Prontera"} por ${"%,d".format(a.precio)} z"
            Fuente.CAE -> "cae en ${a.mapa?.let { datos.mapas[it]?.nombre ?: it } ?: "?"}, ~%.2f por cada 100 monstruos".format(a.por100)
        }
        val frente = a.sale.joinToString(" y ") { nombreConRanuras(datos.objeto(it.itemId), it.itemId) + (if (it.refino > 0) " +${it.refino}" else "") }
            .ifBlank { null }?.let { "rinde más que $it (puesta)" } ?: "la ranura está vacía"
        return "${a.ranura.nombre}: ${nombreConRanuras(o, a.itemId)}$bonos · $fuente · $frente" + (if (a.porRunas) " · por las runas con las que cae" else "")
    }

    /**
     * Una mejora que viene (v1.234; «Próximas mejoras» en el panel «Progresión»):
     * - [texto]: qué, y en lugar de qué;
     * - [gana]: lo que rinde de más para él, en las unidades de [valor] (con lo medido con el motor, 1 ≈ 1 % de EXP por hora; la defensa,
     *   lo que vale para él);
     * - [costo]: el zeny; en el refino, lo que cuesta un nivel en promedio (los intentos que se esperan y lo de recuperar cada nivel que
     *   baja, v1.337; el material, a lo que paga el NPC por él);
     * - [cuando]: «ya» o lo que falta; [ya]: alcanza con lo que tiene;
     * - [relacion]: lo que rinde por cada 10.000 z (en el refino arriesgado, con lo que cuesta recuperar lo que baja si falla); 0 en lo que
     *   cae (no cuesta zeny).
     */
    data class Mejora(val texto: String, val gana: Double, val costo: Long, val cuando: String, val ya: Boolean, val relacion: Double) {
        fun resumen(): String = "$texto: +${unDecimal(gana)}" + (if (costo > 0) " por ${"%,d".format(costo)} z" else "") +
            (if (cuando.isNotBlank()) " · $cuando" else "")
    }

    /** 0,4 o 12 (una cifra decimal con coma, como las horas). */
    fun unDecimal(x: Double): String = Despensa.horasEnTexto(x)

    /**
     * Las próximas mejoras de su equipo (v1.234), de la que más rinde por zeny a la que menos:
     * - lo que compra la guía ([Revision.lineas] y [Revision.adelanto]) y lo que pide nivel y se vende en la plaza (sin las armas: las
     *   elige el cálculo de armas);
     * - el siguiente nivel de refino de cada pieza puesta ([refinos]: los pasos de [PlanDeRefino.evaluar], como los ve la forja);
     * - con [conFuera] («Lo que rinda más»), lo de fuera de la build ([Revision.fuera]).
     * Lo que cae (de la build o de fuera), al final, por lo que rinde. [zeny] null: no se sabe cuándo alcanza. [reservaMinima]: la de
     * «Límites» (el viaje a la tienda gasta hasta el 60 % del saldo sin bajar de la reserva, la mayor entre esa y el 25 % del saldo; la
     * forja, hasta un cuarto). [zenyPorHora]: para decir en cuánto se junta lo que falta.
     */
    fun proximasMejoras(r: Revision, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego, zeny: Long?,
                        reservaMinima: Long, refinos: List<PlanDeRefino.Paso>, conFuera: Boolean = false, zenyPorHora: Double? = null,
                        perfil: PerfilDeRunas? = null): List<Mejora> {
        val v = Valoracion(r.build, r.fase, nivel, mochila, datos, perfilDado = perfil, clase = clase)
        val puestos = mochila.filter { it.equipado }
        fun nombre(id: Int) = nombreConRanuras(datos.objeto(id), id)
        fun conRefino(o: EnMochila) = nombre(o.itemId) + (if (o.refino > 0) " +${o.refino}" else "")
        fun rinde(o: EnMochila): Double = RanuraDeBuild.values().firstOrNull { it.mascara and o.puesto.toInt() != 0 }?.let { v.puntaje(o, it) }
            ?: (v.valorDe(o) + v.cartasDe(o))
        val reserva = reservaMinima.coerceAtLeast(0)
        fun cuando(necesita: Long): Pair<String, Boolean> {
            val z = zeny ?: return "" to false
            val falta = necesita - z
            if (falta <= 0) return "ya" to true
            val horas = zenyPorHora?.takeIf { it > 0 }?.let { " (~${Despensa.horasEnTexto(falta / it)} h cazando)" } ?: ""
            return "faltan ${"%,d".format(falta)} z$horas" to false
        }
        // El viaje a la tienda: el precio sin pasar del 60 % del saldo ni bajar de la reserva.
        fun paraComprar(precio: Long) = cuando(maxOf((precio * 10 + 5) / 6, precio + reserva))
        val mejoras = ArrayList<Mejora>()
        val vistas = HashSet<Int>()
        for (l in r.lineas + r.adelanto) {
            if (l.ranura == RanuraDeBuild.ARMA || l.ranura == RanuraDeBuild.MUNICION) continue
            if (l.estado != Estado.COMPRAR && l.estado != Estado.PIDE_NIVEL) continue
            val o = datos.objeto(l.objeto) ?: continue
            val e = o.equipo ?: continue
            if (l.estado == Estado.PIDE_NIVEL && e.nivelMinimo <= nivel) continue
            val precio = (if (l.estado == Estado.COMPRAR) l.precio else tiendaEnProntera(l.objeto, datos)?.second ?: 0).toLong()
            if (precio <= 0) continue
            val m = if (l.ponerEn != 0) l.ponerEn else e.donde
            val salen = if (l.vacia) emptyList() else puestos.filter { it.puesto.toInt() and m != 0 }
            val gana = v.vale(o, l.refinarA) + v.recibe(l.objeto, l.ranura) + v.conjuntoDeNueva(l.objeto) - salen.sumOf { rinde(it) }
            if (gana <= 0.01) continue
            val (cuando, ya) = if (l.estado == Estado.PIDE_NIVEL) "al nivel ${e.nivelMinimo}" to false else paraComprar(precio)
            val texto = nombre(l.objeto) + (if (salen.isEmpty()) "" else " en lugar de ${salen.joinToString(" y ") { conRefino(it) }}") +
                (if (l in r.adelanto) ", de antemano" else "") + (if (l.fueraDeBuild) ", fuera de la build" else "")
            mejoras += Mejora(texto, gana, precio, cuando, ya, gana * 10_000.0 / precio)
            vistas += l.objeto
        }
        if (conFuera) for (a in r.fuera) {
            if (a.itemId in vistas) continue
            val gana = a.valor - a.frente
            if (gana <= 0.01) continue
            val texto = nombre(a.itemId) + (a.sale.joinToString(" y ") { conRefino(it) }.ifBlank { null }?.let { " en lugar de $it" } ?: "") +
                ", fuera de la build" + (if (a.porRunas) ", por las runas con las que cae" else "")
            mejoras += when (a.fuente) {
                Fuente.TIENDA -> paraComprar(a.precio.toLong()).let { (cuando, ya) ->
                    Mejora(texto, gana, a.precio.toLong(), cuando, ya, if (a.precio > 0) gana * 10_000.0 / a.precio else 0.0) }
                Fuente.CAE -> Mejora(texto, gana, 0, "cae en ${a.mapa?.let { datos.mapas[it]?.nombre ?: it } ?: "?"} " +
                    "(~${"%.2f".format(a.por100)} por cada 100 monstruos)", false, 0.0)
            }
            vistas += a.itemId
        }
        // Lo de la build que cae: lo que rinde frente a lo puesto en su ranura.
        for (l in r.lineas) {
            if (l.estado != Estado.CAE || l.ranura == RanuraDeBuild.ARMA || l.objeto in vistas) continue
            val o = datos.objeto(l.objeto) ?: continue
            val m = if (l.ponerEn != 0) l.ponerEn else o.equipo?.donde ?: continue
            val salen = if (l.vacia) emptyList() else puestos.filter { it.puesto.toInt() and m != 0 }
            val gana = v.vale(o) + v.recibe(l.objeto, l.ranura) + v.conjuntoDeNueva(l.objeto) - salen.sumOf { rinde(it) }
            if (gana <= 0.01) continue
            mejoras += Mejora(nombre(l.objeto) + (if (salen.isEmpty()) "" else " en lugar de ${salen.joinToString(" y ") { conRefino(it) }}"), gana, 0,
                l.texto.substringAfter(": ").substringBefore(" (objetivo"), false, 0.0)
            vistas += l.objeto
        }
        // La forja va con el mínimo de minerales que elegiste (v1.383): con menos, el paso que ya alcanza también espera.
        val minerales = refinos.filter { it.estado != PlanDeRefino.Estado.FALTA_ZENY }.map { it.paso.material }.toSet().sumOf { PlanDeRefino.minerales(mochila, it, datos) }
        val espera = "al juntar ${PlanDeRefino.minimoParaIr} minerales para ir a la forja (en la mochila, $minerales)".takeIf { minerales < PlanDeRefino.minimoParaIr }
        // El siguiente nivel de cada pieza puesta: la forja, hasta un cuarto del saldo sin bajar de la reserva.
        for (p in refinos) {
            if (p.ranura == 0L) continue
            val pieza = puestos.firstOrNull { it.indice == p.indice } ?: continue
            val o = datos.objeto(p.itemId) ?: continue
            val g = v.vale(o, p.paso.a) - v.vale(o, p.paso.de)
            if (g <= 0.001) continue
            val chance = ((RefinoServidor.tasaVista(p.itemId, p.paso.de)?.div(100.0)) ?: p.paso.chancePct).coerceIn(1.0, 100.0) / 100.0
            val material = datos.objeto(p.paso.material)
            // Lo que se espera gastar, con lo que cuesta recuperar cada nivel que baja (v1.337; [TablaDeRefino.esperado]).
            val venta = material?.ventaNpc ?: 0
            val gasto = o.equipo?.let { datos.refino?.esperado(it, p.itemId, p.paso.de) }?.let { it.zeny + it.material * venta }
                ?: ((p.paso.zeny.toLong() + p.paso.porIntento.toLong() * venta) / chance)
            val (cuando, ya) = when (p.estado) {
                PlanDeRefino.Estado.LISTO -> (espera ?: "ya") to (espera == null)
                PlanDeRefino.Estado.PURIFICAR -> (espera ?: "al purificar los minerales") to false
                PlanDeRefino.Estado.FALTA_MATERIAL -> "falta ${material?.nombre ?: "material"} (tiene ${p.puros} de ${p.paso.porIntento})" to false
                PlanDeRefino.Estado.FALTA_ZENY -> cuando(maxOf(p.paso.zeny.toLong() * 4, p.paso.zeny + reserva)).let { (c, _) -> c.ifBlank { "falta zeny" } to false }
            }
            val probabilidad = if (chance >= 1.0) "seguro" else "${Math.round(chance * 100)} %"
            mejoras += Mejora("${conRefino(pieza)} → +${p.paso.a} (refino, $probabilidad)", g, Math.round(gasto), cuando, ya,
                if (gasto > 0) g * 10_000.0 / gasto else 0.0)
        }
        return mejoras.sortedWith(compareBy({ if (it.costo <= 0) 1 else 0 }, { -it.relacion }, { -it.gana }))
    }

    /**
     * Las piezas de accesorio sin accesorio de la build puesto ([pendientes]) en el orden en que toman las ranuras libres (v1.224): primero la
     * que más rinde con lo que tiene o se vende en la plaza de Prontera. Las que quedan van en lugar de un accesorio de fuera de la build, si
     * lo superan. Antes la primera de la fase tomaba la ranura libre: el Bardo al 28 (una ranura libre y el Broche [1] del inicio) compraba en
     * el mismo viaje el Cinturón [1] para la libre (40.000 z: sin la Carta Zerom rinde 0,5) y un Rosario para el lugar del Broche [1]; el
     * Rosario iba a la libre y el Cinturón [1], que rinde menos que el Broche [1], quedaba en la mochila. Así, el Rosario va a la libre y el
     * Broche [1] se queda hasta que caigan los Guantes o llegue la carta. Lo usan la guía y lo que se farmea.
     */
    private fun porLoQueRinden(pendientes: List<PiezaDeBuild>, va: Valoracion, mochila: List<EnMochila>, datos: DatosDelJuego, nivel: Int,
                               clase: String?, deLaBuild: Set<Int>): List<PiezaDeBuild> {
        if (pendientes.size < 2) return pendientes
        val r = RanuraDeBuild.ACCESORIO
        fun equipable(id: Int) = datos.objeto(id)?.equipo?.let { e ->
            e.donde and 136 != 0 && e.nivelMinimo <= nivel && DirectorDeEquipo.claseValida(e, clase, nivel) } == true
        fun mejor(p: PiezaDeBuild): Double {
            val suyas = va.lasDe(p, deLaBuild)
            val propias = mochila.filter { o -> !o.equipado && o.cantidad > 0 && o.itemId in suyas && equipable(o.itemId) }.map { va.puntaje(it, r) }
            val tienda = p.todas.filter { equipable(it) && tiendaEnProntera(it, datos) != null }.map { va.vale(datos.objeto(it)) + va.recibe(it, r) }
            return (propias + tienda).maxOrNull() ?: 0.0
        }
        return pendientes.sortedByDescending { mejor(it) }
    }

    /** Los accesorios de la mochila (sin poner) que se puede poner ya (v1.225; [emparejar]). */
    private fun accesoriosSueltos(mochila: List<EnMochila>, datos: DatosDelJuego, nivel: Int, clase: String?): List<EnMochila> =
        mochila.filter { o -> !o.equipado && o.cantidad > 0 && datos.objeto(o.itemId)?.equipo?.let { e ->
            e.donde and 136 != 0 && e.donde and 2 == 0 && e.nivelMinimo <= nivel && DirectorDeEquipo.claseValida(e, clase, nivel) } == true }

    /**
     * Qué accesorio puesto le toca a cada pieza de accesorio de la fase ([piezas], en orden), para la guía y para lo que se farmea (v1.224):
     * primero las más piezas posibles con uno de su lista; después, las que quedan, con otro de la build ([deLaBuild]: de una fase
     * siguiente), el que viene de su línea: la pieza de [siguientes] que lo pide comparte más de su lista. Saca de [accesorios] los que
     * empareja (los que quedan son de fuera de la build). Antes se emparejaba de a una y la primera podía tomar el de la otra:
     * - con unos Guantes de una fase siguiente y un Rosario puestos, el Broche [1] se quedaba con el Rosario, y la pieza del Broche o el
     *   Rosario, con los Guantes, que cambiaba comprando otro Rosario;
     * - el Alquimista al 28 con el Brinco (la fase del 46 lo pone con el Anillo) y una ranura libre: el Brinco iba al lugar del Broche [1] o
     *   el Cinturón [1] y la libre, al del Anillo o el Cinturón [1]: compraba un Cinturón [1] teniendo el Broche [1] en la mochila.
     * [sueltos]: los accesorios de la mochila que se puede poner, y [libres], las ranuras de accesorio vacías (v1.225): con empate, la pieza
     * que queda sin pareja y va a una ranura vacía es la que se llena con uno de ellos.
     */
    private fun emparejar(piezas: List<PiezaDeBuild>, accesorios: MutableList<EnMochila>, deLaBuild: Set<Int>, siguientes: List<EquipoDeFase>,
                          sueltos: List<EnMochila> = emptyList(), libres: Int = 0): List<EnMochila?> {
        // Las más piezas posibles con uno de su lista; después, las más que van a una ranura vacía y se llenan con lo de la mochila (v1.225:
        // el Ninja al 72 con el Anillo Elemental Menor, de las dos listas, puesto, la otra ranura vacía y el Broche [1] en la mochila: el
        // Anillo era de la primera pieza, la del Broche [1], y la vacía esperaba un Broche que cayera; el Broche [1] no se ponía y se farmeaba
        // el Broche. Sin ranura vacía, la que queda sin pareja va en lugar de uno de fuera de la build solo si rinde más: eso no cambia); y entre
        // esas, cada uno donde la lista lo pone antes; con empate, la primera pieza con el primer accesorio, como antes. No depende de en qué
        // lugar (8 o 128) esté cada uno: antes la primera pieza tomaba el primero de su lista y el Caballero al 34 con el Cinturón [1] y el
        // Rosario (las dos listas llevan el Cinturón [1]; el Rosario, solo la primera) compraba otro Rosario o no según cuál estuviera a la
        // izquierda.
        /** Cuántas de las piezas sin pareja de [l] (desde la pieza [i]) se llenan cada una con uno distinto de [sueltos], hasta [libres]. */
        fun conLaMochila(i: Int, l: List<EnMochila?>): Int {
            if (libres <= 0 || sueltos.isEmpty()) return 0
            val tomados = HashSet<Int>()
            return l.withIndex().count { (j, a) -> a == null &&
                sueltos.firstOrNull { it.indice !in tomados && it.itemId in piezas[i + j].todas }?.also { tomados += it.indice } != null }
                .coerceAtMost(libres)
        }
        fun asignar(i: Int, quedan: List<EnMochila>): List<EnMochila?> {
            if (i == piezas.size) return emptyList()
            val opciones = quedan.filter { it.itemId in piezas[i].todas } + listOf(null)
            return opciones.map { a -> listOf(a) + asignar(i + 1, if (a == null) quedan else quedan - a) }
                .maxWithOrNull(compareBy<List<EnMochila?>> { l -> l.count { it != null } }
                    .thenBy { l -> conLaMochila(i, l) }
                    .thenByDescending { l -> l.withIndex().sumOf { (j, a) -> a?.let { piezas[i + j].todas.indexOf(it.itemId) } ?: 0 } })!!
        }
        val parejas = asignar(0, accesorios.toList()).toMutableList()
        parejas.forEach { a -> if (a != null) accesorios.remove(a) }
        fun afinidad(p: PiezaDeBuild, id: Int) = siguientes.flatMap { f -> f.piezas.filter { it.ranura == RanuraDeBuild.ACCESORIO && id in it.todas } }
            .maxOfOrNull { q -> q.todas.count { it in p.todas } } ?: 0
        while (true) {
            val sinPareja = piezas.indices.filter { parejas[it] == null }
            val deOtra = accesorios.filter { it.itemId in deLaBuild }
            if (sinPareja.isEmpty() || deOtra.isEmpty()) break
            // La de más afinidad; con empate, la primera pieza y el primer accesorio, como antes.
            val (i, a) = sinPareja.flatMap { i -> deOtra.map { a -> i to a } }.maxWithOrNull(compareBy<Pair<Int, EnMochila>> { (i, a) -> afinidad(piezas[i], a.itemId) }
                .thenByDescending { it.first }.thenByDescending { deOtra.indexOf(it.second) })!!
            parejas[i] = a
            accesorios.remove(a)
        }
        return parejas
    }

    /**
     * Una pieza que conviene farmear (v1.224): su ranura y por qué («con la Carta Raydric que ya tienes rinde más que Manteau (puesta)»). [mejora]
     * (v1.357): cuánto más vale para él que lo mejor que ya lleva, tiene o puede comprar para ese lugar, sin el orden de la build ni los encajes
     * vacíos ([Valoracion]: 1 es un 1 % más de EXP por hora del grupo o un punto de DEF de quien recibe los golpes), con lo que protege y esa
     * cuenta no mira ([protegeAparte]). Null si no se sabe: el arma, o una pieza que pega más de una manera que la cuenta no mide ([pegaAparte]).
     */
    data class Objetivo(val itemId: Int, val ranura: RanuraDeBuild, val razon: String, val mejora: Double? = null)

    /**
     * Lo que protege una pieza y su cuenta ([valor]) no mira (v1.357), en sus mismos puntos: menos daño de una raza (el Ojo de Dullahan), de un
     * tamaño, de un elemento que no es el Neutro (la Bandana de Fantasma) o a distancia (las Hombreras de Goibne), a la cuarta parte de lo que
     * vale contra el Neutro, como las cartas ([protegeCarta]): no todos los monstruos pegan así.
     */
    private fun protegeAparte(o: DatosDelJuego.Objeto?, quien: Quien?): Double {
        val e = o?.efectosDe(0, quien) ?: return 0.0
        fun parte(l: Collection<Int>) = if (l.isEmpty()) 0.0 else (l.sum() * 0.25).coerceAtMost(maxOf(0, l.max()).toDouble())
        return (parte(e.rraza.values) + parte(e.rtam) + parte(e.relem.drop(1)) + e.rdist * 0.25 + e.rtodo) * 0.5
    }

    /** Si una pieza pega más de una manera que su cuenta ([valor]) no mide (v1.357): contra una raza o un tamaño, o en una habilidad. */
    private fun pegaAparte(o: DatosDelJuego.Objeto?, quien: Quien?): Boolean = o?.efectosDe(0, quien)?.let { e ->
        listOf(e.raza, e.cls, e.mraza, e.hab, e.critRaza, e.mob, e.grupo, e.ignDefRaza, e.ignDefCls, e.ignMdefRaza, e.ignMdefCls).any { it.isNotEmpty() } ||
            e.ignDefTodo.isNotEmpty() || e.tam.any { it != 0 } || e.elem.any { it != 0 } || e.sinTam || e.elemAtk != null } == true

    /**
     * Un conjunto de la build que conviene entero (v1.364; [conjuntosEnteros]), o dos que comparten una pieza y van juntos (v1.368; [conjuntos]).
     * [porFarmear]: las piezas que le faltan y caen, con su ranura; [tiene]: cuántas de sus [piezas] ya tiene. Contado con lo que vale cada bono:
     * [gana], lo que suman sus piezas frente a las que cambian (puede ser negativo), y [suma], lo que suma el conjunto completo. Medido con el motor
     * de caza (v1.368; [medida]): [sube], lo que sube lo que rinde la caza (en %) frente [frente] («a lo que llevas», «al que ya tienes entero»).
     */
    private class Entero(val conjuntos: List<Conjunto>, val porFarmear: List<Pair<Int, RanuraDeBuild>>, val gana: Double, val suma: Double, val tiene: Int,
                         val piezas: Int, val medida: ConjuntosMedidos.Medida? = null, val sube: Double = 0.0, val frente: String = "",
                         /** Con qué se guarda lo que se midió de él ([Candidato.clave]); null si va por los pesos. */
                         val clave: List<Int>? = null) {
        val deConjunto: String get() = if (conjuntos.size > 1) "es de los conjuntos" else "es del conjunto"
    }

    /**
     * Una pieza de un conjunto que la build pide entero ([Candidato]): su lugar ([ranura] y [donde], la máscara), la copia que ya tiene ([suya]: la
     * puesta o, si no, la de más refino de la mochila; null si le falta), lo puesto que saldría de su lugar ([ocupan]; vacío si ya la lleva) y si
     * hay que salir a buscarla ([porFarmear]: no la tiene y no se vende en la plaza).
     */
    internal class PiezaDeConjunto(val id: Int, val ranura: RanuraDeBuild, val donde: Int, val suya: EnMochila?, val ocupan: List<EnMochila>,
                                   val porFarmear: Boolean)

    /**
     * Un conjunto que la build pide entero y que este personaje puede llevar (v1.364; [candidatos]). Desde la v1.368 también dos que comparten una
     * pieza y caben juntos ([union]: el del Broquel de piedra y el del Calzado de Fricco, con la misma Bendición de Odín): [conjuntos] son los dos
     * y [piezas], las de ambos.
     */
    internal class Candidato(val conjuntos: List<Conjunto>, val piezas: List<PiezaDeConjunto>) {
        /** Con qué se guarda lo que se midió de él ([ConjuntosMedidos]): sus piezas. */
        val clave: List<Int> = piezas.map { it.id }.sorted()
        val union: Boolean get() = conjuntos.size > 1
        val porFarmear: List<Pair<Int, RanuraDeBuild>> get() = piezas.filter { it.porFarmear }.map { it.id to it.ranura }
        /** Si ya tiene todas sus piezas, puestas o en la mochila. */
        val completo: Boolean get() = piezas.all { it.suya != null }
        /**
         * Los que se miden con el motor de caza (v1.368; [ConjuntosMedidos]): los de armadura, escudo, capa, calzado y cascos. El que lleva un
         * accesorio (van de a dos, y cuál sale depende del otro), el arma o la munición (los elige el cálculo de armas) sigue con lo que vale cada bono.
         */
        val seMide: Boolean get() = piezas.none { it.ranura == RanuraDeBuild.ACCESORIO || it.ranura == RanuraDeBuild.ARMA || it.ranura == RanuraDeBuild.MUNICION }
        /**
         * Las copias que tiene de sus piezas, con su refino: lo medido vale mientras sean las mismas ([ConjuntosMedidos.Medidos.exacta]); con otra
         * (le cayó una, refinó una) hay que medir de nuevo.
         */
        fun copias(): Map<Int, Int> = piezas.mapNotNull { p -> p.suya?.let { p.id to it.refino } }.toMap()
        /** Todos sus lugares (máscara). */
        val lugares: Int get() = piezas.fold(0) { a, p -> a or p.donde }
        fun nombre(datos: DatosDelJuego): String = conjuntos.joinToString(" y ") { Conjuntos.nombre(it, datos) }
    }

    /**
     * Los conjuntos que la build pide enteros y que este personaje puede llevar (v1.364; desde la v1.368, aparte de la cuenta: los usan
     * [conjuntosEnteros], la guía y la medida con el motor de caza). Un conjunto cuenta si cada una de sus piezas es la primera de su ranura en la
     * build de ahora en adelante (el que la build pide, no uno que se arma con sus alternativas), las que no lleva puestas ya se las puede poner (su
     * nivel y su clase) y las tiene, caen de un monstruo que no es MVP o se venden en la plaza. El arma no: la elige el cálculo de EXP por hora. Lo
     * puesto que no es de la build y se queda por sus cartas ([Encaje.fija]) no se cambia. [puntaje]: lo que rinde un accesorio puesto (sale el que
     * menos).
     */
    internal fun candidatos(build: Build, fase: EquipoDeFase, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego,
                            deLaBuildEn: (RanuraDeBuild) -> Set<Int>, puntaje: (EnMochila, RanuraDeBuild) -> Double): List<Candidato> {
        val puestos = mochila.filter { it.equipado }
        val primeras = build.equipoCompleto.filter { it.desde >= fase.desde }.flatMap { f -> f.piezas.map { it.item } }.toSet()
        val sale = ArrayList<Candidato>()
        for (c in datos.conjuntos) {
            val ids = c.piezas.distinct()
            if (ids.size < 2 || ids.size != c.piezas.size || ids.any { it !in primeras }) continue
            val salen = HashSet<EnMochila>()
            var accesoriosLibres = 2 - puestos.count { it.puesto and 136L != 0L }
            val piezas = ArrayList<PiezaDeConjunto>()
            var sirve = true
            for (id in ids) {
                // La que ya lleva puesta, en el lugar donde la lleva.
                val puesta = puestos.firstOrNull { it.itemId == id }
                if (puesta != null) {
                    val r = RanuraDeBuild.values().firstOrNull { it.mascara and puesta.puesto.toInt() != 0 } ?: RanuraDeBuild.ARMA
                    piezas += PiezaDeConjunto(id, r, puesta.puesto.toInt(), puesta, emptyList(), false)
                    continue
                }
                val e = datos.objeto(id)?.equipo
                val r = e?.let { RanuraDeBuild.values().firstOrNull { x -> x.mascara != 0 && x.mascara and it.donde != 0 && x != RanuraDeBuild.ARMA } }
                if (e == null || r == null || e.donde and 2 != 0 || e.nivelMinimo > nivel || !DirectorDeEquipo.claseValida(e, clase, nivel)) { sirve = false; break }
                val suya = mochila.filter { it.itemId == id && !it.equipado && it.cantidad > 0 }.maxByOrNull { it.refino }
                if (suya == null && !datos.caeDeComunes(id) && tiendaEnProntera(id, datos) == null) { sirve = false; break }
                // La que cambia: en un accesorio, un lugar libre o el de fuera del conjunto que menos rinde y no se queda por sus cartas.
                val ocupan = if (r != RanuraDeBuild.ACCESORIO) puestos.filter { it.puesto.toInt() and e.donde != 0 && it !in salen }
                    else if (accesoriosLibres > 0) { accesoriosLibres--; emptyList() }
                    else listOfNotNull(puestos.filter { it.puesto and 136L != 0L && it !in salen && it.itemId !in ids && !Encaje.fija(build, nivel, it, datos) }
                        .minByOrNull { puntaje(it, r) } ?: run { sirve = false; null })
                if (!sirve || ocupan.any { x -> x.itemId !in deLaBuildEn(r) && Encaje.fija(build, nivel, x, datos) }) { sirve = false; break }
                salen += ocupan
                piezas += PiezaDeConjunto(id, r, e.donde, suya, ocupan, suya == null && tiendaEnProntera(id, datos) == null)
            }
            if (sirve) sale += Candidato(listOf(c), piezas)
        }
        // Dos que comparten una pieza y caben juntos (v1.368): también los dos a la vez, con las piezas de ambos.
        val unicos = sale.toList()
        for (i in unicos.indices) for (j in i + 1 until unicos.size) {
            val a = unicos[i]; val b = unicos[j]
            if (!a.seMide || !b.seMide) continue
            val deA = a.piezas.map { it.id }.toSet()
            val soloDeB = b.piezas.filter { it.id !in deA }
            if (soloDeB.size == b.piezas.size || soloDeB.isEmpty() || soloDeB.any { pb -> a.piezas.any { pa -> pa.donde and pb.donde != 0 } }) continue
            sale += Candidato(a.conjuntos + b.conjuntos, a.piezas + soloDeB)
        }
        return sale
    }

    /**
     * Los candidatos que se deciden juntos (v1.368): los que comparten una pieza o un lugar (dos conjuntos con la misma armadura, o dos que
     * piden la capa). De cada grupo se lleva uno solo (o los dos que caben juntos: [Candidato.union]).
     */
    internal fun gruposDeConjuntos(candidatos: List<Candidato>): List<List<Candidato>> {
        val grupos = ArrayList<MutableList<Candidato>>()
        fun chocan(a: Candidato, b: Candidato) = a.piezas.any { pa -> b.piezas.any { pb -> pa.id == pb.id || pa.donde and pb.donde != 0 } }
        for (c in candidatos) {
            val suyos = grupos.filter { g -> g.any { chocan(it, c) } }
            if (suyos.isEmpty()) { grupos += mutableListOf(c); continue }
            val primero = suyos.first()
            for (otro in suyos.drop(1)) { primero += otro; grupos.remove(otro) }
            primero += c
        }
        return grupos
    }

    /**
     * Los candidatos de un grupo ([gruposDeConjuntos]) para medir, con lo de fuera de ellos que llevaría en el lugar de cada pieza suya que ya lleva
     * puesta ([otras]): lo que más le vale de su mochila (nada, si no tiene otra para ese lugar).
     */
    internal class PorMedir(val candidatos: List<Candidato>, val otras: List<EnMochila>)

    /**
     * Para medir con el motor de caza los conjuntos de la build (v1.368; [ConjuntosMedidos]): los que este personaje puede llevar enteros
     * ([candidatos], [Candidato.seMide]), por grupos de los que se deciden juntos ([gruposDeConjuntos]).
     */
    internal fun conjuntosPorMedir(build: Build, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego,
                                   perfil: PerfilDeRunas? = null): List<PorMedir> {
        val fase = build.equipoEn(nivel) ?: return emptyList()
        val v = Valoracion(build, fase, nivel, mochila, datos, perfilDado = perfil, clase = clase)
        val siguientes = build.equipoCompleto.filter { it.desde >= fase.desde }
        fun deEstaFaseOSiguiente(r: RanuraDeBuild): Set<Int> = siguientes.flatMap { f -> f.piezas.filter { it.ranura == r }.flatMap { it.todas } }.toSet()
        val medibles = candidatos(build, fase, nivel, clase, mochila, datos, ::deEstaFaseOSiguiente) { o, r -> v.puntaje(o, r) }.filter { it.seMide }
        return gruposDeConjuntos(medibles).map { g ->
            val suyas = g.flatMap { c -> c.piezas.map { it.id } }.toSet()
            val tomadas = HashSet<Int>()
            PorMedir(g, g.flatMap { it.piezas }.filter { it.suya?.equipado == true }.distinctBy { it.id }.mapNotNull { p ->
                mochila.filter { o -> !o.equipado && o.cantidad > 0 && !o.danada && o.indice !in tomadas && o.itemId !in suyas && datos.objeto(o.itemId)?.equipo?.let { e ->
                        e.donde and p.donde != 0 && e.donde and p.donde.inv() == 0 && e.donde and 2 == 0 && e.nivelMinimo <= nivel &&
                            DirectorDeEquipo.claseValida(e, clase, nivel) } == true }
                    .maxByOrNull { v.puntaje(it, p.ranura) }?.also { tomadas += it.indice }
            })
        }
    }

    /**
     * La pieza que le falta a [c] y que todavía no puede salir a buscar (v1.368): el primer mapa donde cae de un monstruo común abre después de
     * su nivel. Con ese mapa y el nivel en que abre; null si ya puede buscarlas todas. El conjunto se busca igual (las demás se van juntando, como
     * desde la v1.364); esto es para decirlo: a Draus (79) la Bendición de Odín le cae en el Santuario de Odín (3), que abre en el 89.
     */
    internal fun todaviaNoCae(c: Candidato, nivel: Int, datos: DatosDelJuego): Triple<Int, String, Int>? =
        c.porFarmear.mapNotNull { (id, _) ->
            // Un mapa del que no se sabe cuándo abre cuenta como abierto.
            datos.objeto(id)?.dondeCae?.filter { !it.legendario && it.por100 > 0 }
                ?.map { cae -> datos.mapas[cae.mapa].let { m -> (m?.abre ?: 0) to (m?.nombre ?: cae.mapa) } }?.minByOrNull { it.first }
                ?.takeIf { it.first > nivel }?.let { Triple(id, it.second, it.first) }
        }.maxByOrNull { it.third }

    /**
     * Lo que se busca de los conjuntos medidos con el motor de caza (v1.368; por [Candidato.clave]). [claves]: los que se salen a buscar ahora; el
     * [DirectorDeEquipo] los guarda con lo medido ([ConjuntosMedidos.Medida.buscado]) para que la vez siguiente lo que ya se busca no se suelte por
     * una medida que baja un poco. [masAdelante]: los que tienen una pieza que todavía no puede salir a buscar ([todaviaNoCae]: «Bendición de
     * Odín cae en Santuario de Odín (3), que abre en el nivel 89»), para el diagnóstico.
     */
    internal class LoQueBusca(val claves: Set<List<Int>>, val masAdelante: Map<List<Int>, String>)

    internal fun conjuntosQueBusca(build: Build?, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego,
                                   medidos: ConjuntosMedidos.Medidos, perfil: PerfilDeRunas? = null): LoQueBusca {
        val nada = LoQueBusca(emptySet(), emptyMap())
        build ?: return nada
        val fase = build.equipoEn(nivel) ?: return nada
        val v = Valoracion(build, fase, nivel, mochila, datos, perfilDado = perfil, clase = clase)
        val siguientes = build.equipoCompleto.filter { it.desde >= fase.desde }
        fun deEstaFaseOSiguiente(r: RanuraDeBuild): Set<Int> = siguientes.flatMap { f -> f.piezas.filter { it.ranura == r }.flatMap { it.todas } }.toSet()
        val todos = candidatos(build, fase, nivel, clase, mochila, datos, ::deEstaFaseOSiguiente) { o, r -> v.puntaje(o, r) }
        return LoQueBusca(conjuntosEnteros(v, mochila, datos, nivel, clase, ::deEstaFaseOSiguiente, medidos, todos).mapNotNull { it.clave }.toSet(),
            todos.filter { it.seMide }.mapNotNull { c -> todaviaNoCae(c, nivel, datos)?.let { (id, mapa, abre) ->
                c.clave to "${datos.objeto(id)?.nombre ?: "objeto $id"} cae en $mapa, que abre en el nivel $abre" } }.toMap())
    }

    /** Si [id] es equipo que no se refina (el del Edén): frente a él, la pieza nueva cuenta ya refinada ([refinoDeLaNueva]). */
    internal fun noSeRefina(id: Int, datos: DatosDelJuego): Boolean = datos.objeto(id)?.equipo?.refinable == false

    /** «pide 8 Elunium y 8,000 z»: lo que piden los pasos de +[desde] a +[hasta] de [id], para decir qué le falta a la que espera en la mochila (v1.365). */
    internal fun loQuePide(id: Int, desde: Int, hasta: Int, datos: DatosDelJuego): String {
        val e = datos.objeto(id)?.equipo
        val tabla = datos.refino
        val material = LinkedHashMap<Int, Int>()
        var zeny = 0L
        var n = desde
        while (e != null && tabla != null && n < hasta) {
            val p = tabla.siguiente(e, n)?.let { RefinoServidor.conCostoVisto(id, it) } ?: break
            material[p.material] = (material[p.material] ?: 0) + p.porIntento
            zeny += maxOf(0, p.zeny)
            n = maxOf(n + 1, p.a)
        }
        val partes = material.map { (m, c) -> "$c ${datos.objeto(m)?.nombre ?: "#$m"}" } + listOfNotNull(zeny.takeIf { it > 0 }?.let { "${"%,d".format(it)} z" })
        return if (partes.isEmpty()) "con el material de la forja" else "pide ${partes.joinToString(" y ")}"
    }

    /**
     * El refino con que cuenta [id], una pieza que todavía no tiene, frente a la que cambia (v1.365, Angel: «¿calculaste cómo rinden los conjuntos
     * también ya refinados?»): el de la que cambia, hasta donde la nueva sube sin riesgo ([ArmaQueCae.refinoSeguro]: las dos se refinan igual); y
     * frente a una que no se refina (el equipo del Edén), hasta ahí mismo. La nueva sí se refina —cuando cae, la guía la refina en la mochila con
     * pasos seguros hasta que le gana a la puesta ([Estado.PREPARAR])— y contada a +0 quedaba siempre debajo del Uniforme del Edén: ni se buscaba.
     */
    internal fun refinoDeLaNueva(id: Int, cambia: EnMochila?, datos: DatosDelJuego): Int {
        cambia ?: return 0
        if (cambia.refino <= 0 && !noSeRefina(cambia.itemId, datos)) return 0
        val seguro = datos.objeto(id)?.equipo?.let { ArmaQueCae.refinoSeguro(it, id, datos) } ?: return 0
        return if (noSeRefina(cambia.itemId, datos)) seguro else minOf(cambia.refino, seguro)
    }

    /**
     * Los conjuntos de la build que convienen enteros (v1.364, Angel: «hay equipos que dan stats específicos con sets completos»). Una a una,
     * las piezas de un conjunto pueden no ganarle a lo que lleva (la Armadura de Goibne sola rinde menos que el Uniforme del Edén) y así el
     * conjunto no se empezaba nunca: la pieza suelta no se buscaba y la guía decía «se queda». Un conjunto cuenta aquí si la build lo pide y lo
     * puede llevar ([candidatos]), le falta alguna pieza que cae y entero rinde más que lo que lleva en esos lugares.
     *
     * Cuánto rinde entero (v1.368, Angel: «Si mide los conjuntos»): si ya se midió con el motor de caza ([medidos]; [ConjuntosMedidos]), lo que
     * sube la EXP por hora cazando con su grupo, con las piezas a su refino seguro, frente a lo que lleva o al que ya tiene entero. De los que
     * se deciden juntos ([gruposDeConjuntos]) se busca uno: el que más sube; los dos que comparten una pieza, solo si juntos suben
     * [ConjuntosMedidos.PARA_PONER] más que el mejor de los dos (son más piezas que buscar). Se sale a buscarlo desde
     * [ConjuntosMedidos.PARA_BUSCAR]; el que ya se venía buscando ([ConjuntosMedidos.Medida.buscado]) o con alguna de sus piezas ya en la mochila,
     * desde [ConjuntosMedidos.PARA_PONER], y no se cambia por otro que no suba eso de más (lo empezado se termina aunque la medida baje un poco).
     * La medida también dice que no: el que no llega no se busca aunque los pesos lo quieran.
     *
     * Sin medir (el que solo apoya, el de accesorios, o los primeros minutos), con lo que vale cada bono: cada pieza frente a la que cambia (con el
     * refino de la puesta hasta donde la nueva sube sin riesgo, como [Objetivo.mejora]) más lo que suma el conjunto. Esa cuenta se quedaba corta:
     * a GrinSluner el conjunto de la Bendición de Odín le sube la EXP del grupo un 10 % y por los pesos salía peor que su Manto de Vali +5 y sus
     * Botas de Vidar +5, así que no lo buscaba.
     */
    private fun conjuntosEnteros(v: Valoracion, mochila: List<EnMochila>, datos: DatosDelJuego, nivel: Int, clase: String?,
                                 deLaBuildEn: (RanuraDeBuild) -> Set<Int>, medidos: ConjuntosMedidos.Medidos?,
                                 /** Los [candidatos], si ya se calcularon (la guía los usa también). */
                                 yaCalculados: List<Candidato>? = null): List<Entero> {
        val sale = ArrayList<Entero>()
        val todos = yaCalculados ?: candidatos(v.build, v.fase, nivel, clase, mochila, datos, deLaBuildEn) { o, r -> v.puntaje(o, r) }
        // Medidos con el motor de caza (v1.368): manda la medida, también para decir que no.
        val porMedida = HashSet<Candidato>()
        if (medidos != null) for (g in gruposDeConjuntos(todos.filter { it.seMide })) {
            fun medida(c: Candidato) = medidos.ultima(c.clave, c.copias())
            val actual = g.firstNotNullOfOrNull { medida(it)?.actual } ?: continue
            porMedida += g
            // Lo que ya puede llevar entero: lo puesto, o el que tiene completo (a su refino seguro: la guía lo refina en la mochila).
            val completo = g.filter { it.completo }.mapNotNull { c -> medida(c)?.refinado }.maxOrNull()
            val disponible = maxOf(actual, completo ?: actual)
            val porBuscar = g.filter { it.porFarmear.isNotEmpty() && medida(it) != null }
            fun rinde(c: Candidato) = medida(c)!!.refinado
            val mejor = porBuscar.maxByOrNull { rinde(it) } ?: continue
            /** Si sube lo bastante: lo empezado (ya se busca, o ya tiene una de sus piezas en la mochila) se termina aunque la medida baje un poco. */
            fun alcanza(c: Candidato): Boolean {
                val empezado = medida(c)!!.buscado || c.piezas.any { it.suya?.equipado == false }
                return rinde(c) - disponible >= if (empezado) ConjuntosMedidos.PARA_PONER else ConjuntosMedidos.PARA_BUSCAR
            }
            // Los dos que comparten una pieza, solo si juntos suben bastante más que el mejor de los dos.
            val nuevo = if (!mejor.union) mejor else porBuscar.filter { !it.union && mejor.clave.containsAll(it.clave) }.maxByOrNull { rinde(it) }
                ?.takeIf { rinde(mejor) - rinde(it) < ConjuntosMedidos.PARA_PONER } ?: mejor
            // El que ya se venía buscando sigue mientras otro no suba bastante más: la medida se mueve con el nivel (de un nivel a otro, los dos de
            // Draus juntos pasan de subir un 4 % más que el mejor de los dos a subir lo mismo) y no se cambia de conjunto a medio buscar por eso.
            val elegido = porBuscar.firstOrNull { medida(it)!!.buscado }?.takeIf { alcanza(it) && rinde(nuevo) - rinde(it) < ConjuntosMedidos.PARA_PONER }
                ?: nuevo.takeIf { alcanza(it) } ?: continue
            val m = medida(elegido)!!
            sale += Entero(elegido.conjuntos, elegido.porFarmear, 0.0, 0.0, elegido.piezas.count { it.suya != null }, elegido.piezas.size, m, m.refinado - disponible,
                if (completo != null && completo > actual) "al que ya tienes entero" else "a lo que llevas", elegido.clave)
        }
        for (cand in todos) {
            if (cand.union || cand in porMedida) continue
            val c = cand.conjuntos.single()
            val faltan = c.faltan(v.disponibles)
            if (faltan.isEmpty()) continue
            val porFarmear = cand.porFarmear
            if (porFarmear.isEmpty()) continue
            val tiene = c.piezas.size - faltan.distinct().size
            val suma = v.valorDeConjunto(c).takeIf { it > 0 } ?: continue
            var gana = 0.0
            for (p in cand.piezas) {
                val suya = p.suya
                if (suya?.equipado == true) continue
                val o = datos.objeto(p.id)
                val r = p.ranura
                fun real(x: EnMochila) = v.puntaje(x, r) - v.huecosVacios(x.itemId, x.cartasPuestas, r) + v.aparte(x.itemId)
                val antes = p.ocupan.sumOf { real(it) }
                gana += if (suya != null) real(suya) - v.conjunto(suya) - antes
                    else if (pegaAparte(o, v.perfil.quien)) 0.0
                    else {
                        // A +0 frente a una puesta a +4 saldría peor de lo que queda: la nueva, con el refino de la que cambia hasta donde sube sin
                        // riesgo; y frente a una que no se refina (el Uniforme del Edén), hasta ahí mismo (v1.365; [refinoDeLaNueva]).
                        val refino = refinoDeLaNueva(p.id, p.ocupan.singleOrNull(), datos)
                        v.vale(o, refino) + v.recibe(p.id, r) - v.huecosVacios(p.id, emptyList(), r) + v.aparte(p.id) - antes
                    }
            }
            if (gana + suma <= 0.01) continue
            sale += Entero(cand.conjuntos, porFarmear, gana, suma, tiene, c.piezas.size)
        }
        return sale
    }

    /**
     * Lo que conviene farmear para la build de un personaje en [nivel] (v1.224; antes solo lo que la guía marcaba «cae», que casi nunca
     * salía: la guía compra la alternativa de la plaza y la pieza que cae quedaba fuera). Por cada ranura de la fase, las piezas de la build
     * (de esta fase o de una siguiente que ya se puede poner) que no tiene, que no se venden en la plaza de Prontera, que caen de algún
     * monstruo y que la guía se pondría si cayeran ([revisar]): rinden más que lo mejor que ya lleva, tiene o puede comprar para esa
     * ranura, con las cartas de la build que ya tiene para encajarles y con la preferencia de la build entre sus piezas (frente a una pieza
     * de fuera de la build o a una de la build con cartas, sin esa preferencia, como la guía). Sus encajes vacíos no cuentan: no se farmea
     * un encaje sin carta. Una ranura con una pieza de fuera de la build que se queda por sus cartas no se toca (la guía la deja). El arma, solo la
     * principal de la fase y solo para quien no simula su arma ([apoyo] o una build de magia): la del que pega la elige el cálculo de EXP
     * por hora (con las cartas que no se modelan).
     */
    fun paraFarmear(build: Build?, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego, apoyo: Boolean = false,
                    /** Lo que vale cada bono y cada runa para él (v1.225), como en [revisar]. */
                    perfil: PerfilDeRunas? = null,
                    /**
                     * «Lo que rinda más» (v1.230): también lo de fuera de la build que cae de un monstruo común en un mapa que ya abre y rinde
                     * claramente más que lo que la build le da en esa ranura ([Revision.fuera]; se lo pone la guía cuando cae).
                     */
                    fueraDeLaBuild: Boolean = false,
                    /** «Solo la build» (v1.356; [EquipoDeBuild.soloLaBuild]): nada de fuera, ni para completar un conjunto. */
                    soloLaBuild: Boolean = EquipoDeBuild.soloLaBuild,
                    /** Lo que sube cada conjunto entero según el motor de caza (v1.368), como en [revisar]. */
                    conjuntos: ConjuntosMedidos.Medidos? = null): List<Objetivo> {
        build ?: return emptyList()
        val fase = build.equipoEn(nivel) ?: return emptyList()
        val v = Valoracion(build, fase, nivel, mochila, datos, perfilDado = perfil, clase = clase)
        val siguientes = build.equipoCompleto.filter { it.desde >= fase.desde }
        fun deEstaFaseOSiguiente(r: RanuraDeBuild): Set<Int> = siguientes.flatMap { f -> f.piezas.filter { it.ranura == r }.flatMap { it.todas } }.toSet()
        val enLaBuild = deAhoraEnAdelante(build, nivel)
        fun nombre(id: Int) = nombreConRanuras(datos.objeto(id), id)
        fun conRefino(o: EnMochila) = nombre(o.itemId) + (if (o.refino > 0) " +${o.refino}" else "")
        val puestos = mochila.filter { it.equipado }
        val dosManos = puestos.any { it.puesto and 34L == 34L } || DosArmas.enLugarDelEscudo(fase, clase, mochila, datos)
        fun equipable(id: Int, m: Int) = datos.objeto(id)?.equipo?.let { e ->
            e.donde and m != 0 && e.donde and 2 == 0 && e.nivelMinimo <= nivel && DirectorDeEquipo.claseValida(e, clase, nivel) } == true
        // De un monstruo común (v1.227): lo que solo sueltan los MVP no se farmea (el bot no los ataca) y salía en «Por farmear».
        fun cae(id: Int) = datos.caeDeComunes(id)
        val salida = ArrayList<Objetivo>()

        /**
         * Una opción que ya tiene para la ranura: lo que vale sin sus encajes vacíos, si se le gana con la preferencia de la build, qué es y lo que
         * vale de verdad a su [refino] ([real], v1.357: sin esa preferencia y con lo que protege aparte).
         */
        class Opcion(val vale: Double, val conPreferencia: Boolean, val que: String, val real: Double, val refino: Int = 0,
                     /** Falso si es equipo que no se refina (el del Edén; v1.365): frente a ella la nueva cuenta con su refino seguro. */
                     val seRefina: Boolean = true)
        /** El refino con que cuenta la pieza nueva frente a [op] ([refinoDeLaNueva], v1.365); [seguro]: hasta dónde sube sin riesgo. */
        fun refinoFrenteA(op: Opcion, seguro: Int) = if (!op.seRefina) seguro else minOf(op.refino, seguro)
        fun seguroDe(id: Int) = datos.objeto(id)?.equipo?.let { ArmaQueCae.refinoSeguro(it, id, datos) } ?: 0

        /**
         * Lo que mejora [id], que a +0 vale [nueva], frente a lo que ya tiene ([contra]; [Objetivo.mejora], v1.357): cada una con el refino de la que
         * cambia, hasta el que se le sube sin riesgo (la nueva también se refina: a +0 frente a una capa del Edén a +4 salía peor de lo que queda).
         * Frente a una que no se refina (el Uniforme del Edén), la nueva cuenta con su refino seguro (v1.365; [refinoDeLaNueva]).
         */
        fun mejora(id: Int, nueva: Double, contra: List<Opcion>, va: Valoracion): Double? {
            val o = datos.objeto(id)
            if (pegaAparte(o, va.perfil.quien)) return null
            val seguro = if (contra.none { it.refino > 0 || !it.seRefina }) 0 else seguroDe(id)
            val vale = nueva + va.aparte(id)
            return contra.minOfOrNull { vale + va.vale(o, refinoFrenteA(it, seguro)) - va.vale(o) - it.real } ?: vale
        }

        /**
         * Las que caen y mejoran la ranura de [pieza] ocupada por [ocupa] ([m]: su máscara; el accesorio, cualquiera de las dos). [unaBasta]:
         * con una que ya tenga no se farmea otra (fuera de los accesorios, que van de a dos).
         */
        fun evaluar(pieza: PiezaDeBuild, ocupa: EnMochila?, m: Int, unaBasta: Boolean, va: Valoracion = v) {
            val r = pieza.ranura
            val todaLaBuild = deEstaFaseOSiguiente(r)
            // Las que la guía pondría en este lugar (un accesorio: las de su lista; [Valoracion.lasDe]).
            val deLaBuild = va.lasDe(pieza, todaLaBuild)
            val conCartas = ocupa != null && ocupa.cartas.any { it > 0 }
            // Lo puesto que no es de la build y se queda por sus cartas ([Encaje.fija]) no se cambia (la guía lo deja): ahí no hay nada que farmear.
            if (ocupa != null && ocupa.itemId !in todaLaBuild && va.fija(ocupa)) return
            // Lo que ya tiene y lo que compraría, como lo ve la guía (con sus encajes vacíos: la guía los cuenta).
            val opciones = ArrayList<Opcion>()
            fun real(o: EnMochila) = va.puntaje(o, r) - va.huecosVacios(o.itemId, o.cartasPuestas, r) + va.aparte(o.itemId)
            if (ocupa != null) opciones += if (ocupa.itemId !in todaLaBuild)
                    Opcion(va.puntaje(ocupa, r), false, "${conRefino(ocupa)} (puesta)", real(ocupa), ocupa.refino, !noSeRefina(ocupa.itemId, datos))
                // La de la build con cartas o de una fase siguiente solo se cambia por una que rinda más sin contar su propia preferencia (como
                // la guía: [otraDeLaBuild]).
                else Opcion(va.efectivo(ocupa, pieza), !conCartas && ocupa.itemId in pieza.todas, "${conRefino(ocupa)} (puesta)", real(ocupa), ocupa.refino,
                    !noSeRefina(ocupa.itemId, datos))
            for (o in mochila) {
                if (o.equipado || o.cantidad <= 0 || !equipable(o.itemId, m)) continue
                if (o.itemId in deLaBuild) opciones += Opcion(va.efectivo(o, pieza), true, "${conRefino(o)} (en la mochila)", real(o), o.refino, !noSeRefina(o.itemId, datos))
                // Con «Solo la build» (v1.356), la de fuera que la guía no se pondría no cuenta.
                else if (o.itemId !in todaLaBuild && o.cartas.none { it > 0 } && (!soloLaBuild || ocupa == null ||
                        ocupa.itemId !in todaLaBuild && DirectorDeEquipo.esDelEden(datos.objeto(o.itemId))))
                    opciones += Opcion(va.puntaje(o, r), false, "${conRefino(o)} (en la mochila)", real(o), o.refino, !noSeRefina(o.itemId, datos))
            }
            // Lo que la guía compraría para este lugar, como [revisar]: con una de la build puesta, las que van antes en el orden de compra
            // ([compraDeLaBuild]); vacío o con una de fuera de la build, la primera en ese orden que se vende y rinde al menos lo puesto
            // ([conseguir]). Lo que no compraría no frena el farmeo: la que cae se la pondría igual.
            val compraria = if (ocupa != null && ocupa.itemId in todaLaBuild) va.antesQue(pieza, ocupa).filter { va.comprariaPara(pieza, it, ocupa) }
                else va.ordenDeCompra(pieza).filter { id -> equipable(id, m) && tiendaEnProntera(id, datos) != null &&
                    (ocupa == null || va.vale(datos.objeto(id)) + va.recibe(id, r) + va.conjuntoDeNueva(id) + 0.01 >= va.valorDe(ocupa) + va.cartasDe(ocupa)) }.take(1)
            for (id in compraria) if (equipable(id, m)) tiendaEnProntera(id, datos)?.let { (t, _) ->
                opciones += Opcion(va.efectivoNueva(id, pieza), true, "${nombre(id)} (se compra en ${t.nombre})",
                    va.efectivoNueva(id, pieza) - va.preferencia(pieza, id, va.conCarta(id, r)) - va.huecosVacios(id, emptyList(), r) + va.aparte(id))
            }
            for (id in deLaBuild) {
                if (!equipable(id, m) || tiendaEnProntera(id, datos) != null || !cae(id)) continue
                // Con la puesta llena de cartas de paso y otra carta suelta que se queda, sí se busca otra copia (v1.382; [Valoracion.pideOtraCopia]).
                if (unaBasta && mochila.any { it.itemId == id && it.cantidad > 0 && !(it.indice == ocupa?.indice && va.pideOtraCopia(it, r)) }) continue
                val huecos = va.huecosVacios(id, emptyList(), r)
                val conPreferencia = va.efectivoNueva(id, pieza) - huecos
                val sinPreferencia = conPreferencia - va.preferencia(pieza, id, va.conCarta(id, r))
                // Frente a una que no se refina (el equipo del Edén), con su refino seguro (v1.365; [refinoDeLaNueva]): cuando cae, la guía la
                // refina en la mochila hasta que le gana. A +0 no le ganaba nunca y no se buscaba.
                val seguro = if (opciones.any { !it.seRefina }) seguroDe(id) else 0
                val porRefino = if (seguro > 0) va.vale(datos.objeto(id), seguro) - va.vale(datos.objeto(id)) else 0.0
                fun leGana(op: Opcion, refinada: Boolean) =
                    (if (op.conPreferencia) conPreferencia else sinPreferencia) + (if (refinada && !op.seRefina) porRefino else 0.0) > op.vale + 0.01
                if (opciones.any { !leGana(it, true) }) continue
                val cartas = va.cartasQueRecibe(id, r).distinct().mapNotNull { datos.objeto(it)?.nombre }
                val frente = opciones.maxByOrNull { it.vale }?.let { "rinde más que ${it.que}" } ?: "la ranura está vacía"
                val refinada = opciones.firstOrNull { !leGana(it, false) }?.let { "a +$seguro (pasos seguros) rinde más que ${it.que}, que no se refina" }
                // El conjunto que completa (v1.229): «completa el conjunto Bênção de Odin + Botas de Vidar + Manteau de Vali (VIT +5 · …)».
                val conjunto = va.conjuntosCon(id).takeIf { va.conjuntoDeNueva(id) > 0.01 }?.firstOrNull()
                    ?.let { c -> "completa el conjunto ${Conjuntos.nombre(c, datos)} (${Conjuntos.texto(c.para(clase), datos)}); " } ?: ""
                salida += Objetivo(id, r, conjunto + (if (cartas.isNotEmpty()) "con la ${cartas.joinToString(" y la ")} que ya tienes, " else "") + (refinada ?: frente),
                    mejora(id, sinPreferencia, opciones, va))
            }
        }

        for (pieza in fase.piezas) {
            val r = pieza.ranura
            if (r == RanuraDeBuild.ARMA || r == RanuraDeBuild.SEGUNDA_ARMA || r == RanuraDeBuild.MUNICION || r == RanuraDeBuild.ACCESORIO) continue
            if (r == RanuraDeBuild.ESCUDO && dosManos) continue
            evaluar(pieza, puestos.firstOrNull { it.puesto.toInt() and r.mascara != 0 }, r.mascara, unaBasta = true)
        }
        // Los accesorios, emparejados como la guía: cada pieza con un accesorio de la build puesto; las demás, con una ranura libre o con el
        // accesorio de fuera de la build que menos rinde y no se queda por sus cartas (el que la guía cambiaría).
        val piezasAcc = fase.piezas.filter { it.ranura == RanuraDeBuild.ACCESORIO }
        if (piezasAcc.isNotEmpty()) {
            val deLaBuildAcc = deEstaFaseOSiguiente(RanuraDeBuild.ACCESORIO)
            val accesorios = puestos.filter { it.puesto.toInt() and 136 != 0 }.toMutableList()
            // Las cartas de accesorio, repartidas entre los dos lugares como en la guía ([Valoracion.paraElLugarDe]).
            val accesoriosPuestos = accesorios.toList()
            val ocupadas = accesorios.fold(0) { m, a -> m or (a.puesto.toInt() and 136) }
            var libres = listOf(RanuraDeBuild.ACCESORIO_1, RanuraDeBuild.ACCESORIO_2).count { ocupadas and it == 0 }
            val sueltas = ArrayList<PiezaDeBuild>()
            for ((p, ya) in piezasAcc.zip(emparejar(piezasAcc, accesorios, deLaBuildAcc, siguientes, accesoriosSueltos(mochila, datos, nivel, clase), libres))) {
                if (ya != null) evaluar(p, ya, 136, unaBasta = false, v.paraElLugarDe(ya, accesoriosPuestos)) else sueltas += p
            }
            for (p in porLoQueRinden(sueltas, v.paraElLugarDe(null, accesoriosPuestos), mochila, datos, nivel, clase, deLaBuildAcc)) {
                if (libres > 0) { libres--; evaluar(p, null, 136, unaBasta = false, v.paraElLugarDe(null, accesoriosPuestos)); continue }
                val cambiable = accesorios.filter { !v.fija(it) }.minByOrNull { v.puntaje(it, RanuraDeBuild.ACCESORIO) } ?: continue
                accesorios.remove(cambiable)
                evaluar(p, cambiable, 136, unaBasta = false, v.paraElLugarDe(cambiable, accesoriosPuestos))
            }
        }
        // El arma: la principal de la fase, si es de las que solo caen, para el que apoya o pega con magia (el cálculo de EXP no simula su
        // arma) y lleva otra de la lista de la fase (que no se quede por sus cartas) o ninguna. [DirectorDeEquipo.armaPrincipal] se la pone cuando cae.
        val arma = fase.piezas.firstOrNull { it.ranura == RanuraDeBuild.ARMA }
        if (arma != null && (apoyo || Runas.perfil(build, datos).first)) {
            val id = arma.item
            val e = datos.objeto(id)?.equipo
            val lleva = puestos.firstOrNull { it.puesto and 2L != 0L }
            val detras = lleva == null || (arma.todas.indexOf(lleva.itemId) > 0 && !v.fija(lleva))
            if (e != null && detras && mochila.none { it.itemId == id && it.cantidad > 0 } && tiendaEnProntera(id, datos) == null && cae(id) &&
                e.nivelMinimo <= nivel && DirectorDeEquipo.claseValida(e, clase, nivel))
                salida += Objetivo(id, RanuraDeBuild.ARMA, "la principal del arma de la build" + (lleva?.let { "; ahora lleva ${conRefino(it)}, que la build pone detrás" } ?: ""))
        }
        // La daga de la mano izquierda que la build pone antes, si solo cae (v1.385; [DosArmas]): la guía se la pone cuando cae.
        DosArmas.porFarmear(build, nivel, clase, mochila, datos, v::fija)?.let { id ->
            salida += Objetivo(id, RanuraDeBuild.SEGUNDA_ARMA, "la que su build pone antes en la mano izquierda") }
        // Las piezas de fuera de la build que completan un conjunto con lo que ya tiene (v1.229): la Bênção de Odin cuando ya tiene las Botas
        // de Vidar y el Manteau de Vali. Solo si es la única que falta, cae de un monstruo común, la puede poner ya y, con el conjunto, rinde
        // más que lo que lleva en su lugar (lo que se queda por sus cartas no se cambia). El arma no: la elige el cálculo de EXP por hora.
        for (c in datos.conjuntos) {
            val id = c.faltan(v.disponibles).singleOrNull() ?: continue
            if (salida.any { it.itemId == id }) continue
            // «Solo la build» (v1.356): la de fuera no se la pondría.
            if (soloLaBuild && id !in enLaBuild) continue
            val e = datos.objeto(id)?.equipo ?: continue
            if (e.donde and 2 != 0 || !equipable(id, e.donde) || !cae(id)) continue
            val r = RanuraDeBuild.values().firstOrNull { it.mascara != 0 && it.mascara and e.donde != 0 && it != RanuraDeBuild.ARMA } ?: continue
            val enSuLugar = puestos.filter { it.puesto.toInt() and e.donde != 0 }
            val ocupa = if (r == RanuraDeBuild.ACCESORIO) enSuLugar.takeIf { it.size >= 2 }?.filter { !v.fija(it) }
                    ?.minByOrNull { v.puntaje(it, r) } ?: if (enSuLugar.size >= 2) continue else null
                else enSuLugar.firstOrNull()
            if (ocupa != null && v.fija(ocupa)) continue
            val nueva = v.vale(datos.objeto(id)) + v.conjuntoDeNueva(id)
            val antes = ocupa?.let { v.puntaje(it, r) } ?: 0.0
            // Frente a una que no se refina, con su refino seguro (v1.365; [refinoDeLaNueva]).
            val seguro = if (ocupa != null && noSeRefina(ocupa.itemId, datos)) refinoDeLaNueva(id, ocupa, datos) else 0
            val porRefino = if (seguro > 0) v.vale(datos.objeto(id), seguro) - v.vale(datos.objeto(id)) else 0.0
            if (nueva + porRefino <= antes + 0.01) continue
            salida += Objetivo(id, r, "completa el conjunto ${Conjuntos.nombre(c, datos)} (${Conjuntos.texto(c.para(clase), datos)}) con lo que ya " +
                "tienes; " + (ocupa?.let { if (nueva <= antes + 0.01) "a +$seguro (pasos seguros) rinde más que ${conRefino(it)} (puesta), que no se refina"
                    else "rinde más que ${conRefino(it)} (puesta)" } ?: "la ranura está vacía"),
                mejora(id, nueva, listOfNotNull(ocupa?.let { Opcion(antes, false, "", antes + v.aparte(it.itemId), it.refino, !noSeRefina(it.itemId, datos)) }), v))
        }
        // Lo de fuera de la build que cae y rinde claramente más que lo que la build le da (v1.230): la guía se lo pone cuando cae
        // ([revisar]: lo de la mochila que rinde más que lo puesto).
        if (fueraDeLaBuild) revisar(build, nivel, clase, mochila, datos, perfil = perfil, calcularFuera = true, conjuntos = conjuntos)?.fuera.orEmpty()
            .filter { it.fuente == Fuente.CAE && salida.none { o -> o.itemId == it.itemId } }.forEach { a ->
                val frente = a.sale.joinToString(" y ") { conRefino(it) }.ifBlank { null }?.let { "rinde más que $it (puesta)" } ?: "la ranura está vacía"
                val bonos = bonosTexto(datos.objeto(a.itemId)).takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                salida += Objetivo(a.itemId, a.ranura, "fuera de la build$bonos${if (a.porRunas) ", por las runas con las que cae" else ""}: $frente",
                    mejora(a.itemId, a.valor, listOf(Opcion(a.frente, false, "", a.frente + a.sale.sumOf { v.aparte(it.itemId) })), v))
            }
        // El conjunto entero de la build (v1.364; [conjuntosEnteros]): se buscan todas las que le faltan, cada una con su parte.
        val delConjunto = HashMap<Int, Double>()
        val enteros = conjuntosEnteros(v, mochila, datos, nivel, clase, ::deEstaFaseOSiguiente, conjuntos ?: ConjuntosMedidos.de(build.id, clase, nivel, mochila))
        for (e in enteros) {
            val nombre = e.conjuntos.joinToString(" y ") { c -> "${Conjuntos.nombre(c, datos)} (${Conjuntos.texto(c.para(clase), datos)})" }
            val tiene = if (e.tiene > 0) " (ya tienes ${e.tiene} de ${e.piezas})" else ""
            for ((id, r) in e.porFarmear) {
                // Medido con el motor de caza (v1.368; [ConjuntosMedidos]): lo que sube entero, repartido entre las que faltan. Va en lugar de lo que
                // valía la pieza suelta, que ya está en esa medida.
                if (e.medida != null) {
                    salida.removeAll { it.itemId == id }
                    salida += Objetivo(id, r, "${e.deConjunto} $nombre: ${ConjuntosMedidos.razon(e.medida, e.sube, e.conjuntos.size > 1, e.frente)}$tiene",
                        e.sube / e.porFarmear.size)
                    continue
                }
                // La que ya se buscaba por sí sola suma su parte de lo del conjunto; la que no, entra con su parte de todo.
                if (salida.any { it.itemId == id }) delConjunto.merge(id, e.suma / e.porFarmear.size, Double::plus)
                else salida += Objetivo(id, r, "es del conjunto $nombre: entero rinde más que lo que llevas en esos lugares$tiene", (e.gana + e.suma) / e.porFarmear.size)
            }
        }
        // Las que son de un conjunto al que le faltan varias, todas de las que busca (las Botas de Vidar y el Manto de Vali), valen también su parte de
        // lo que sumará completo (v1.357): una a una, la primera no lo completa.
        val busca = salida.map { it.itemId }.toSet()
        for (c in datos.conjuntos) {
            if (enteros.any { c in it.conjuntos }) continue
            val faltan = c.faltan(v.disponibles).distinct()
            if (faltan.size < 2 || faltan.any { it !in busca }) continue
            val vale = v.valorDeConjunto(c).takeIf { it > 0 } ?: continue
            faltan.forEach { delConjunto.merge(it, vale / faltan.size, Double::plus) }
        }
        return salida.distinctBy { it.itemId }.map { o -> delConjunto[o.itemId]?.let { mas -> o.copy(mejora = o.mejora?.plus(mas)) } ?: o }
    }
}
