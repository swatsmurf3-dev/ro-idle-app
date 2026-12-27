package roidle.nucleo

/**
 * Encajar las cartas de la build (v1.185). La carta que la fase de la build pide para una ranura va en la pieza de la build que ya
 * lleva puesta ahí, si tiene un encaje libre. Encajada no sale sola (wiki: solo el Removedor de Cartas, 100.000 zeny y falla la mitad de
 * las veces). Lo que la build no pide no se encaja: lo registra el álbum.
 *
 * v1.224: en la armadura, los cascos, el escudo, la capa, el calzado y los accesorios, también en una alternativa de la build (las
 * Sandalias [1] para la Carta Eggyra, el Manteau [1] para la Raydric), si la guía de la build se queda con ella ([EquipoDeBuild.revisar] no la
 * cambia por otra). La guía cuenta esa carta al comparar las piezas, así que con la carta encajada sigue eligiendo la misma.
 *
 * v1.382 (Angel: «si la carta que llega es de su build que no la registre, que la use en el equipamiento como debe ser»): también en una pieza
 * de paso y en el arma de paso. Antes solo iba en la pieza que esta fase y todas las siguientes llevan, y si todas pedían esa carta: de las 871
 * cartas que piden las fases de las 54 builds, solo encajaba 473, y 215 que la fase pide ahora se registraban en el álbum. Dos reglas la
 * acompañan: ninguna carta que la build pida desde su nivel se registra sola ([reservadas]), y una pieza de paso con su carta se cambia como
 * cualquier otra, contando lo que vale la carta ([fija]): antes una pieza con cartas no se cambiaba nunca, y una carta en una pieza de paso la
 * dejaba puesta para siempre. La pieza que se quita se queda en la mochila con su carta (no se vende).
 */
object Encaje {
    /** Encajar [carta] (índice [cartaIndice] en la mochila) en [pieza], de la ranura [ranura]. [texto]: «Carta X en Y +4». */
    data class Plan(val carta: Int, val cartaIndice: Int, val pieza: EnMochila, val ranura: RanuraDeBuild, val texto: String)

    /**
     * A cuántos niveles de la fase siguiente (v1.382) una carta suelta que también pide esa fase se guarda para la pieza que llevará, en vez de
     * ir en la de paso: encajada no sale sola.
     */
    const val GUARDAR_NIVELES = 10
    /** Una fase que empieza a este nivel o antes llega en un par de horas (del 12 al 46, de 1 a 3 h de caza): para ella se guarda siempre. */
    const val LLEGA_PRONTO = 46

    /** La fase de [nivel] y las siguientes (en orden). */
    private fun fases(build: Build, nivel: Int): List<EquipoDeFase> {
        val actual = build.equipoEn(nivel) ?: return emptyList()
        return listOf(actual) + build.equipoCompleto.filter { it.desde > actual.desde }.sortedBy { it.desde }
    }

    /** Las fases desde la de [nivel] que piden algo en la ranura [r]. */
    private fun conRanura(build: Build, nivel: Int, r: RanuraDeBuild) = fases(build, nivel).filter { f -> f.piezas.any { it.ranura == r } }

    /** Las piezas principales (sin sus alternativas) que la fase [f] pone en [r]. */
    private fun principalesDe(f: EquipoDeFase, r: RanuraDeBuild): Set<Int> = f.piezas.filter { it.ranura == r }.map { it.item }.toSet()

    /** Las piezas (la principal y sus alternativas) que la fase [f] pone en [r]. */
    private fun piezasDe(f: EquipoDeFase, r: RanuraDeBuild): Set<Int> = f.piezas.filter { it.ranura == r }.flatMap { it.todas }.toSet()

    /** Las cartas que la fase [f] pide para [r], con repetición (dos Espora para dos Cinturones). */
    private fun cartasDe(f: EquipoDeFase, r: RanuraDeBuild): List<Int> = f.cartas.filter { it.ranura == r }.map { it.item }

    private fun huecos(id: Int, datos: DatosDelJuego): Int = datos.objeto(id)?.equipo?.huecos ?: 0

    /**
     * La pieza que la build ya no cambia en [r] desde [nivel]: la principal de esa ranura, si es la misma en esta fase y en todas las
     * siguientes que la piden (null si cambia o no hay).
     */
    fun definitiva(build: Build, nivel: Int, r: RanuraDeBuild): Int? {
        val principales = conRanura(build, nivel, r).map { f -> principalesDe(f, r) }
        if (principales.isEmpty()) return null
        return principales.reduce { a, b -> a intersect b }.singleOrNull()
    }

    /**
     * Las piezas de [r] que la build no deja atrás desde [nivel] (v1.224): las que están en la lista de esta fase y en la de todas las
     * siguientes que piden esa ranura, sea la principal o una alternativa. Vacío si ninguna fase la pide.
     */
    fun definitivas(build: Build, nivel: Int, r: RanuraDeBuild): Set<Int> {
        val listas = conRanura(build, nivel, r).map { f -> piezasDe(f, r) }
        if (listas.isEmpty()) return emptySet()
        return listas.reduce { a, b -> a intersect b }
    }

    /**
     * Qué cartas de la build van en cada pieza de una ranura a su nivel (v1.382). La misma cuenta para lo que se encaja ([siguiente]) y para la
     * guía, que compara las piezas con las cartas que recibirían ([EquipoDeBuild.revisar]).
     *
     * - En una pieza que la build ya no deja ([seQueda]): primero las de su última fase (ya, si la fase de ahora también las pide o si le suman
     *   algo; las del arma, siempre: lo que suman contra una raza no se mide aquí) y después las de la fase de ahora, si a la fase le queda más de
     *   [EquipoDeBuild.ADELANTO_NIVELES] niveles. Si después cae la de la última fase, va en otra copia de la pieza.
     * - En una de paso (de la lista de la fase, pero no de las que siguen): las de la fase de ahora ([dePaso]).
     * - En una que no es de la build, o que es de una fase siguiente que después la cambia: ninguna.
     */
    class EnRanura(build: Build, private val nivel: Int, val r: RanuraDeBuild, private val mochila: List<EnMochila>, private val datos: DatosDelJuego) {
        private val actual = build.equipoEn(nivel)
        private val fases = conRanura(build, nivel, r)
        private val esArma = r == RanuraDeBuild.ARMA || r == RanuraDeBuild.SEGUNDA_ARMA
        /**
         * Las que cada fase no deja. Las armas, solo las principales: entre las alternativas elige el Director, por lo que rinden en su mapa. La de la mano
         * izquierda (v1.385) va por el orden de la build, como las demás piezas.
         */
        private val listas = fases.map { if (r == RanuraDeBuild.ARMA) principalesDe(it, r) else piezasDe(it, r) }
        private val siguientes = fases.filter { actual != null && it.desde > actual.desde }
        /** Las piezas de la fase de ahora. */
        val lista: Set<Int> = actual?.let { piezasDe(it, r) }.orEmpty()
        /** Las cartas que pide la fase de ahora. */
        val ahora: List<Int> = actual?.let { cartasDe(it, r) }.orEmpty()
        /** Las de la última fase que pide la ranura: las que se quedan. */
        val finales: List<Int> = fases.lastOrNull()?.let { cartasDe(it, r) }.orEmpty()
        /** Si la fase termina enseguida y otra la sigue: una carta que solo sirve en esta ya no se gasta. */
        private val porTerminar = actual != null && siguientes.isNotEmpty() && actual.hasta - nivel <= EquipoDeBuild.ADELANTO_NIVELES

        /** Si la build ya no deja [id]: desde la primera fase que la lleva (la de ahora o una siguiente), la llevan todas. */
        fun seQueda(id: Int): Boolean = listas.indexOfFirst { id in it }.let { i -> i >= 0 && listas.drop(i).all { id in it } }

        /**
         * En qué orden reciben las cartas las piezas puestas (los dos accesorios): primero las que la build ya no deja; entre ellas, la que pone
         * antes en su lista ([orden]); con empate, la primera de la mochila.
         */
        val primero: Comparator<EnMochila> = compareBy({ if (seQueda(it.itemId)) 0 else 1 }, { actual?.let { f -> orden(f, r, it.itemId) } ?: Int.MAX_VALUE })

        /** La fase siguiente que pide la carta [c] en una pieza con encaje que no es [id], o null. */
        private fun faseQueLaGuarda(id: Int, c: Int): EquipoDeFase? =
            siguientes.firstOrNull { f -> c in cartasDe(f, r) && id !in piezasDe(f, r) && piezasDe(f, r).any { huecos(it, datos) > 0 } }

        /**
         * Si la carta [c], que pide la fase de ahora, va en [id], una pieza de paso.
         * - A la fase le quedan [EquipoDeBuild.ADELANTO_NIVELES] niveles o menos: no, aunque sobre una copia: espera a ver qué pieza lleva después, o
         *   va al álbum.
         * - La pide una fase siguiente para otra pieza con encaje: con otra copia de la carta para esa pieza, sí; con una sola, espera si esa fase
         *   empieza en [GUARDAR_NIVELES] niveles (o antes de [LLEGA_PRONTO]) o si ya tiene esa pieza con el encaje libre. Si no, sí: una carta
         *   común cae una vez cada 20.000 monstruos, pero hasta esa fase le faltan muchas horas.
         * - Las demás (solo la pide esta fase, o una siguiente para esta pieza o para una sin encajes): sí.
         */
        private fun dePaso(id: Int, c: Int): Boolean {
            if (porTerminar) return false
            val f = faseQueLaGuarda(id, c) ?: return true
            val suyas = piezasDe(f, r)
            val yaTiene = mochila.filter { it.itemId in suyas }.sumOf { o -> o.cartasPuestas.count { it == c } }
            val sueltas = mochila.filter { it.itemId == c && !it.equipado }.sumOf { it.cantidad }
            if (sueltas > cartasDe(f, r).count { it == c } - yaTiene) return true
            return f.desde > LLEGA_PRONTO && f.desde - nivel > GUARDAR_NIVELES &&
                mochila.none { it.itemId in suyas && it.itemId != id && it.cantidad > 0 && huecos(it.itemId, datos) > it.cartasPuestas.size }
        }

        /** Para qué fase se guarda la carta [c] en vez de ir en [id] ([dePaso]), o null. */
        fun seGuardaPara(id: Int, c: Int): EquipoDeFase? = if (c in ahora && id in lista && !seQueda(id) && !dePaso(id, c)) faseQueLaGuarda(id, c) else null

        /**
         * Las cartas de [sueltas] (con repetición) que recibe [id], que ya lleva [encajadas], en el orden en que se encajan: entre las que tocan,
         * la que más [vale]; con empate, y en el arma, como las pone la build.
         */
        fun recibe(id: Int, encajadas: List<Int>, sueltas: List<Int>, vale: (Int) -> Double): List<Int> {
            val libres = huecos(id, datos) - encajadas.size
            if (libres <= 0 || sueltas.isEmpty()) return emptyList()
            val van = ArrayList<Int>()
            fun tomar(piden: List<Int>, sirve: (Int) -> Boolean) {
                for (c in piden.distinct().filter { it in sueltas && sirve(it) }.sortedByDescending { if (esArma) 0.0 else vale(it) }) {
                    val ya = van.count { it == c }
                    val n = minOf(libres - van.size, piden.count { it == c } - encajadas.count { it == c } - ya, sueltas.count { it == c } - ya)
                    repeat(n.coerceAtLeast(0)) { van += c }
                }
            }
            if (seQueda(id)) {
                tomar(finales) { it in ahora || esArma || vale(it) > 0 }
                if (!porTerminar) tomar(ahora) { true }
            } else if (id in lista) tomar(ahora) { dePaso(id, it) }
            return van
        }
    }

    /**
     * Cuántas de cada carta se guardan para el equipo en vez de registrarlas en el álbum (registrar gasta la carta). v1.382: ninguna que la build
     * pida desde su nivel se registra, aunque todavía no tenga la pieza: las que pide cada fase para cada ranura, menos las que ya lleva en una
     * pieza de esa fase (en la de ahora, también lo que lleva puesto ahí); si las piezas de esa fase no llevan cartas, en cualquiera. De todas las
     * fases, la que más necesita. La que sobra (otra copia) y la que ya no pide ninguna fase, sí se registran. Antes, solo las de la última fase.
     */
    fun reservadas(build: Build?, nivel: Int, mochila: List<EnMochila>, datos: DatosDelJuego?): Map<Int, Int> {
        val ahora = build?.equipoEn(nivel) ?: return emptyMap()
        val guarda = HashMap<Int, Int>()
        val conCartas = mochila.filter { it.cantidad > 0 && it.cartasPuestas.isNotEmpty() }
        for (r in RanuraDeBuild.values()) {
            val faltan = HashMap<Int, Int>()
            conRanura(build, nivel, r).forEach { f ->
                val piezas = piezasDe(f, r)
                val esLaDeAhora = f.desde == ahora.desde
                val caben = datos == null || piezas.any { huecos(it, datos) > 0 }
                // Con una daga en cada mano (v1.385), la misma pieza vale para las dos: la que lleva en una no cuenta para la otra.
                val suyas = conCartas.filter { o -> !caben || (o.itemId in piezas && !enLaOtraMano(o, r)) || (esLaDeAhora && o.puesto.toInt() and r.mascara != 0) }
                cartasDe(f, r).groupingBy { it }.eachCount().forEach { (c, n) ->
                    faltan[c] = maxOf(faltan[c] ?: 0, n - suyas.sumOf { o -> o.cartasPuestas.count { it == c } })
                }
            }
            faltan.forEach { (c, n) -> if (n > 0) guarda[c] = (guarda[c] ?: 0) + n }
        }
        return guarda
    }

    /** Si [o] es un arma puesta en la otra mano que la de [r] (v1.385). */
    private fun enLaOtraMano(o: EnMochila, r: RanuraDeBuild): Boolean = when (r) {
        RanuraDeBuild.ARMA -> o.puesto and 34L == 32L
        RanuraDeBuild.SEGUNDA_ARMA -> o.puesto and 2L != 0L
        else -> false
    }

    private val pedidasDe = java.util.WeakHashMap<DatosDelJuego, HashMap<String, Map<RanuraDeBuild, Set<Int>>>>()
    /**
     * Las cartas que la app encaja en cada ranura: las que pide alguna build de la app o una oficial de la clase de [build] (v1.385: quien siguió una
     * oficial y cambia a una de la app no se queda para siempre con la pieza por la carta que le encajó la app).
     */
    @Synchronized private fun pedidas(datos: DatosDelJuego, build: Build): Map<RanuraDeBuild, Set<Int>> {
        val clase = build.camino.lastOrNull().orEmpty()
        return pedidasDe.getOrPut(datos) { HashMap() }.getOrPut(clase) {
            (datos.builds + datos.oficiales.filter { it.camino.lastOrNull() == clase }).flatMap { listOfNotNull(it, it.trascendida) }.flatMap { it.equipoCompleto }
                .flatMap { it.cartas }.groupBy({ it.ranura }, { it.item }).mapValues { (_, l) -> l.toSet() }
        }
    }

    /**
     * Si la pieza [o] ya no se cambia por las cartas que lleva (v1.382; sin cartas, siempre se puede cambiar):
     * - con una carta que ninguna build pide para esa ranura: la encajaste tú;
     * - la que la build ya no deja ([definitivas]) con una carta de su última fase, y el arma definitiva con cualquiera (la elige el motor,
     *   [CartasDeArma]).
     * Las demás se cambian como cualquier otra, contando lo que valen sus cartas: una pieza de paso con su carta no frena a la siguiente. Sin
     * build, ninguna con cartas se cambia, como antes.
     */
    fun fija(build: Build?, nivel: Int, o: EnMochila, datos: DatosDelJuego): Boolean {
        val cartas = o.cartasPuestas
        if (cartas.isEmpty()) return false
        build ?: return true
        val donde = if (o.puesto != 0L) o.puesto.toInt() else datos.objeto(o.itemId)?.equipo?.donde ?: 0
        val suyas = RanuraDeBuild.values().filter { it.mascara and donde != 0 }
        val r = suyas.firstOrNull() ?: return true
        // La segunda arma va en el lugar del escudo: acepta las cartas de las armas.
        val esArma = r == RanuraDeBuild.ARMA || (datos.objeto(o.itemId)?.equipo?.donde ?: 0) and RanuraDeBuild.ARMA.mascara != 0
        val ranuras = if (esArma) suyas + RanuraDeBuild.ARMA + RanuraDeBuild.SEGUNDA_ARMA else suyas
        val conocidas = ranuras.flatMap { x -> pedidas(datos, build)[x].orEmpty() + build.equipoCompleto.flatMap { cartasDe(it, x) } }.toSet()
        if (cartas.any { it !in conocidas }) return true
        if (r == RanuraDeBuild.ARMA) return definitiva(build, nivel, r) == o.itemId
        return suyas.any { x -> o.itemId in definitivas(build, nivel, x) &&
            conRanura(build, nivel, x).lastOrNull()?.let { cartasDe(it, x) }.orEmpty().any { it in cartas } }
    }

    /**
     * Lo que la guía de la build cambiaría (las ranuras, en la máscara del juego): lo que va a ponerse de la mochila, a comprar para cambiar lo
     * puesto o a preparar en la forja. Ahí no se encaja: la carta espera a la pieza que llega.
     */
    internal fun porCambiar(build: Build, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego, zeny: Long?, reserva: Long,
                            refinoPosible: Boolean): Long =
        EquipoDeBuild.revisar(build, nivel, clase, mochila, datos, zeny, reserva, refinoPosible)?.lineas.orEmpty()
            .filter { it.estado == EquipoDeBuild.Estado.EN_MOCHILA || it.estado == EquipoDeBuild.Estado.PREPARAR ||
                (it.estado == EquipoDeBuild.Estado.COMPRAR && !it.vacia) }
            .fold(0L) { m, l -> m or (l.ponerEn.takeIf { it != 0 } ?: datos.objeto(l.objeto)?.equipo?.donde ?: 0).toLong() }

    /**
     * La próxima carta que conviene encajar, o null. [evitar] (carta, índice de la pieza): se intentó hace poco y falló. Solo en una pieza
     * puesta con encaje libre, las que le tocan a esa pieza ([EnRanura.recibe]). Qué pieza: con [clase] (v1.224), una de la build que la guía deja
     * puesta (con [zeny], [reserva] y [refinoPosible], como la guía que la pone: si la va a cambiar por otra de la mochila, a comprar otra mejor o
     * a preparar otra para cambiarla, la carta espera); sin [clase], solo la principal de su fase. [armaPorCambiar] (v1.382): el Director va a
     * cambiarle el arma, así que en el arma no se encaja.
     */
    fun siguiente(build: Build?, nivel: Int, mochila: List<EnMochila>, datos: DatosDelJuego, clase: String? = null, zeny: Long? = null,
                  reserva: Long = 0, refinoPosible: Boolean = true, armaPorCambiar: Boolean = false, evitar: (Int, Int) -> Boolean = { _, _ -> false }): Plan? {
        build ?: return null
        val fase = build.equipoEn(nivel) ?: return null
        // Lo que la guía cambiaría (solo si hace falta: casi siempre no hay carta que encajar).
        val cambios by lazy { if (clase == null) 0L else porCambiar(build, nivel, clase, mochila, datos, zeny, reserva, refinoPosible) }
        val vale by lazy { EquipoDeBuild.valorDeCartas(build, nivel, clase, datos) }
        for (r in (fase.cartas.map { it.ranura } + RanuraDeBuild.values()).distinct()) {
            if (r == RanuraDeBuild.MUNICION || (r == RanuraDeBuild.ARMA && armaPorCambiar)) continue
            val aqui = EnRanura(build, nivel, r, mochila, datos)
            val sueltas = (aqui.ahora + aqui.finales).distinct().flatMap { c ->
                List(mochila.filter { it.itemId == c && !it.equipado }.sumOf { it.cantidad }) { c } }
            if (sueltas.isEmpty()) continue
            val principales = principalesDe(fase, r)
            for (pieza in mochila.filter { o -> o.equipado && o.cantidad == 1 && o.puesto.toInt() and r.mascara != 0 &&
                    (clase != null || o.itemId in principales) }.sortedWith(aqui.primero)) {
                val c = aqui.recibe(pieza.itemId, pieza.cartasPuestas, sueltas) { vale(it) }.firstOrNull { !evitar(it, pieza.indice) } ?: continue
                if (cambios and pieza.puesto != 0L) continue
                val carta = mochila.first { it.itemId == c && !it.equipado && it.cantidad > 0 }
                val texto = "${datos.objeto(c)?.nombre ?: "carta $c"} en ${EquipoDeBuild.nombreConRanuras(datos.objeto(pieza.itemId), pieza.itemId)}" +
                    (if (pieza.refino > 0) " +${pieza.refino}" else "")
                return Plan(c, carta.indice, pieza, r, texto)
            }
        }
        return null
    }

    /**
     * Por qué la carta [c] de su build, suelta en la mochila, todavía no va en una pieza (v1.382), para el registro y la guía: «espera a que lleve
     * Botas [1]». Null si va a encajarse en lo que lleva, o si su build no la pide de su nivel en adelante. [vale]: lo que vale cada carta para él;
     * [cambia]: si la guía va a cambiar lo que lleva en esa ranura.
     */
    fun porQueEspera(build: Build?, nivel: Int, c: Int, mochila: List<EnMochila>, datos: DatosDelJuego, vale: (Int) -> Double,
                     cambia: (RanuraDeBuild) -> Boolean = { false }): String? {
        val actual = build?.equipoEn(nivel) ?: return null
        fun nombre(id: Int) = EquipoDeBuild.nombreConRanuras(datos.objeto(id), id)
        val laPiden = RanuraDeBuild.values().map { r -> r to conRanura(build, nivel, r).filter { c in cartasDe(it, r) } }.filter { it.second.isNotEmpty() }
        // Las dos dagas piden cartas iguales (v1.385): si la de la derecha ya la tiene y la otra la recibe, no espera.
        val deLaIzquierda = laPiden.firstOrNull { it.first == RanuraDeBuild.SEGUNDA_ARMA && laPiden.size > 1 }?.let { (r, _) ->
            val aqui = EnRanura(build, nivel, r, mochila, datos)
            val sueltas = (aqui.ahora + aqui.finales).distinct().flatMap { x -> List(mochila.filter { it.itemId == x && !it.equipado }.sumOf { it.cantidad }) { x } }
            mochila.any { it.equipado && it.puesto and 34L == 32L && c in aqui.recibe(it.itemId, it.cartasPuestas, sueltas, vale) } && !cambia(r)
        } ?: false
        if (deLaIzquierda) return null
        val (r, piden) = laPiden.firstOrNull { (r, _) -> c in cartasDe(actual, r) } ?: laPiden.firstOrNull() ?: return null
        val aqui = EnRanura(build, nivel, r, mochila, datos)
        val puestas = mochila.filter { it.equipado && it.puesto.toInt() and r.mascara != 0 }.sortedWith(aqui.primero)
        val sueltas = (aqui.ahora + aqui.finales).distinct().flatMap { x -> List(mochila.filter { it.itemId == x && !it.equipado }.sumOf { it.cantidad }) { x } }
        val reciben = puestas.associateWith { aqui.recibe(it.itemId, it.cartasPuestas, sueltas, vale) }
        if (reciben.values.any { c in it }) return if (cambia(r)) "la guarda: la guía va a cambiar lo que lleva ahí" else null
        puestas.firstNotNullOfOrNull { p -> aqui.seGuardaPara(p.itemId, c)?.takeIf { huecos(p.itemId, datos) > p.cartasPuestas.size } }?.let { f ->
            val para = piezasDe(f, r).filter { huecos(it, datos) > 0 }
            return "la guarda para ${para.take(2).joinToString(" o ") { nombre(it) }}, de su build desde el nivel ${f.desde} (una carta encajada no sale sola)"
        }
        val desde = piden.first().desde
        val cuando = if (desde > actual.desde) "su build la pide desde el nivel $desde" else null
        val conEncaje = piden.flatMap { f -> f.piezas.filter { it.ranura == r }.flatMap { it.todas } }.distinct().filter { huecos(it, datos) > 0 }
        if (conEncaje.isEmpty()) return "ninguna de las piezas de su build para ese lugar (${r.nombre.lowercase()}) lleva cartas: si quieres, regístrala tú en el Álbum de Cartas"
        fun cartas(l: List<Int>) = l.distinct().joinToString(" y ") { datos.objeto(it)?.nombre ?: "carta $it" }
        val llena = puestas.firstOrNull { it.itemId in conEncaje && huecos(it.itemId, datos) <= it.cartasPuestas.size }
        val conHueco = puestas.any { it.itemId in conEncaje && huecos(it.itemId, datos) > it.cartasPuestas.size }
        val conOtra = reciben.entries.firstOrNull { (p, l) -> p.itemId in conEncaje && l.isNotEmpty() && l.size == huecos(p.itemId, datos) - p.cartasPuestas.size }
        return when {
            conOtra != null -> listOfNotNull(cuando, "en ${nombre(conOtra.key.itemId)} va ${cartas(conOtra.value)}").joinToString("; ")
            conHueco && cuando != null -> cuando
            conHueco && piden.any { f -> f.desde > actual.desde && piezasDe(f, r).any { huecos(it, datos) > 0 } } -> "la guarda para la etapa siguiente de su build"
            conHueco -> "a esta etapa de su build le quedan pocos niveles (termina al ${actual.hasta}) y en la siguiente no va en ninguna pieza"
            llena != null -> listOfNotNull(cuando, "${nombre(llena.itemId)} ya lleva ${cartas(llena.cartasPuestas)}").joinToString("; ")
            else -> listOfNotNull(cuando, "espera a que lleve ${conEncaje.take(3).joinToString(" o ") { nombre(it) }}").joinToString("; ")
        }
    }

    /**
     * En qué orden reciben las cartas las piezas puestas de [r] (v1.224; los dos accesorios): primero la que la build pone antes en su
     * lista de [fase] (la que ya no cambia); con empate, la primera de la mochila. Lo mismo cuenta la guía ([EquipoDeBuild.revisar]). Antes,
     * solo el orden de la mochila: el Superaprendiz al 75 con el Cinturón [1] (la alternativa del Brazalete de Aprendiz [1]) antes que el
     * Broche [1] y una sola carta compraba el Brazalete para recibirla, y la carta se encajaba después en el Broche [1].
     */
    fun orden(fase: EquipoDeFase, r: RanuraDeBuild, id: Int): Int =
        fase.piezas.filter { it.ranura == r }.map { it.todas.indexOf(id) }.filter { it >= 0 }.minOrNull() ?: Int.MAX_VALUE

    /** CZ_REQ_ITEMCOMPOSITION_LIST: qué piezas aceptan la carta del índice [carta] (como al tocar la carta en la mochila). */
    fun pedirLista(carta: Int): ByteArray = Escritor(4).u16(CZ_LISTA).u16(carta).bytes()
    /** CZ_REQ_ITEMCOMPOSITION: encajar la carta [carta] en la pieza [pieza] (índices de la mochila). */
    fun encajar(carta: Int, pieza: Int): ByteArray = Escritor(6).u16(CZ_ENCAJAR).u16(carta).u16(pieza).bytes()

    const val CZ_LISTA = 0x017a
    const val ZC_LISTA = 0x017b
    const val CZ_ENCAJAR = 0x017c
    const val ZC_ENCAJADA = 0x017d

    /** ZC_ITEMCOMPOSITION_LIST: los índices de las piezas que aceptan la carta. */
    fun leerLista(p: Fragmento.Paquete): List<Int> {
        val r = p.lector(variable = true)
        return List(r.restante / 2) { r.u16() }
    }

    /** ZC_ACK_ITEMCOMPOSITION: (pieza, carta, resultado); 0 = encajada. */
    fun leerResultado(p: Fragmento.Paquete): Triple<Int, Int, Int> {
        val r = p.lector(variable = false)
        return Triple(r.u16(), r.u16(), r.u8())
    }
}

/**
 * Encajar una carta ([Encaje.Plan]) sin moverse ni apagar el bot, como ponerse algo de la mochila. El servidor no encaja en una
 * pieza puesta (el cliente solo ofrece las de la mochila): se quita, se pide la lista de piezas que aceptan la carta (la que se
 * planeó tiene que estar), se encaja y se vuelve a poner. Cada paso espera la respuesta del servidor (10 s); si algo falla, la
 * pieza se vuelve a poner y [fallo] dice por qué (la sesión no lo repite enseguida).
 */
class MandadoDeCarta(val plan: Encaje.Plan) {
    enum class Fase { QUITAR, LISTA, ENCAJAR, PONER, LISTO }
    var fase = Fase.QUITAR
        private set
    val terminado get() = fase == Fase.LISTO
    var encajada = false
        private set
    /** Por qué no se encajó (null si se encajó o sigue). */
    var fallo: String? = null
        private set
    private var desde = -1L
    private var pedido = false
    /** Ya se pidió encajar (para tomar una confirmación tardía). */
    private var pedidoEncaje = false
    private var pedidosPoner = 0
    private var ultimoPoner = -1L
    /** Dónde la llevaba puesta (para volver a ponerla ahí). */
    private val ranura = plan.pieza.puesto
    /** Lo cortó la conexión o una muerte (no un rechazo del servidor): la sesión lo reintenta pronto. v1.200. */
    var cortado = false
        private set
    /** El índice de la pieza: al reconectar puede cambiar (se busca de nuevo, ver [pieza]). */
    private var indice = plan.pieza.indice

    /**
     * La pieza: por su índice si sigue ahí; si no (tras reconectar el índice cambia), la única igual por objeto, runas y cartas (con la nueva
     * si ya se encajó), como el refino (v1.200: antes no la encontraba, o se ponía otra copia sin la carta).
     */
    private fun pieza(m: ManosDelMandado): EnMochila? {
        val bolsa = m.mochila()
        val antes = plan.pieza.cartasPuestas.sorted()
        val despues = (plan.pieza.cartasPuestas + plan.carta).sorted()
        fun con(o: EnMochila, cartas: List<Int>) = o.itemId == plan.pieza.itemId && o.runas == plan.pieza.runas && o.cartasPuestas.sorted() == cartas
        // Las cartas que puede tener: con la nueva si se encajó; si no se sabe (se cortó antes de la respuesta), las de antes o con la nueva.
        val posibles = if (encajada) listOf(despues) else listOf(antes, despues)
        bolsa.objeto(indice)?.takeIf { o -> posibles.any { con(o, it) } }?.let { return it }
        // En otro índice: la única igual, primero con la carta nueva (el servidor pudo encajarla sin que llegara la respuesta).
        for (cartas in posibles.reversed()) bolsa.todo().singleOrNull { con(it, cartas) }?.let { indice = it.indice; return it }
        return null
    }
    private fun pasar(m: ManosDelMandado, f: Fase) { fase = f; desde = m.ahora; pedido = false }
    private fun fallar(m: ManosDelMandado, motivo: String) {
        fallo = motivo
        m.linea("Cartas: no encajé ${plan.texto}: $motivo.")
        pasar(m, Fase.PONER)
    }

    fun tic(m: ManosDelMandado) {
        if (terminado) return
        if (desde < 0) desde = m.ahora
        val edad = m.ahora - desde
        when (fase) {
            Fase.QUITAR -> {
                val o = pieza(m) ?: run { fallar(m, "la pieza ya no está"); return }
                if (!o.equipado) { pasar(m, Fase.LISTA); pedido = true; m.enviar(Encaje.pedirLista(plan.cartaIndice)); return }
                if (!pedido) { pedido = true; m.enviar(Escritor(4).u16(171).u16(o.indice).bytes()) }
                else if (edad > 10_000) fallar(m, "el servidor no confirmó quitar la pieza")
            }
            Fase.LISTA -> if (edad > 10_000) fallar(m, "el servidor no mandó qué piezas aceptan la carta")
            Fase.ENCAJAR -> if (edad > 10_000) fallar(m, "el servidor no contestó al encajarla")
            Fase.PONER -> {
                val o = pieza(m)
                // Ya puesta (o no estaba puesta): listo. Si no se ve (al cambiar de servidor de mapa la mochila se vacía hasta que llega la
                // lista), se espera hasta los 15 s en vez de darla por puesta.
                if (o != null && (o.equipado || ranura == 0L)) { fase = Fase.LISTO; return }
                // Con la mochila todavía vacía (recién reconectado o al cambiar de servidor), se espera a que llegue, hasta 60 s (v1.200).
                if (o == null && m.mochila().todo().isEmpty() && edad <= 60_000) return
                if (o == null) { if (edad > 15_000) { m.linea("Cartas: no encontré la pieza para volver a ponérmela (${plan.texto}); la revisión del equipo la pone."); fase = Fase.LISTO }; return }
                if (pedidosPoner < 3 && (ultimoPoner < 0 || m.ahora - ultimoPoner >= 4000)) {
                    pedidosPoner++; ultimoPoner = m.ahora; m.enviar(TiendaPaquetes.ponerse(o.indice, ranura.toInt()))
                }
                if (edad > 15_000) { m.linea("Cartas: no pude volver a ponerme la pieza (${plan.texto}); la revisión del equipo la vuelve a poner."); fase = Fase.LISTO }
            }
            Fase.LISTO -> Unit
        }
    }

    /** ZC_ITEMCOMPOSITION_LIST: las piezas que aceptan la carta. */
    fun lista(m: ManosDelMandado, indices: List<Int>) {
        if (fase != Fase.LISTA) return
        if (plan.pieza.indice !in indices) { fallar(m, "el servidor no la acepta en esa pieza (ofrece ${indices.size})"); return }
        pasar(m, Fase.ENCAJAR); pedido = true; pedidoEncaje = true
        m.enviar(Encaje.encajar(plan.cartaIndice, plan.pieza.indice))
    }

    /**
     * ZC_ACK_ITEMCOMPOSITION. Como el cliente: con 0, la carta sale de la mochila y ocupa el primer encaje libre de la pieza. Una
     * confirmación que llega tarde (ya se rindió y volvía a ponerse la pieza) también se toma, una vez: el servidor ya gastó la carta.
     */
    fun resultado(m: ManosDelMandado, pieza: Int, carta: Int, r: Int) {
        if (pieza != plan.pieza.indice || carta != plan.cartaIndice || encajada) return
        if (fase != Fase.ENCAJAR && !(r == 0 && pedidoEncaje)) return
        if (r != 0) { fallar(m, "el servidor no la encajó (resultado $r)"); return }
        encajada = true; fallo = null
        m.mochila().quitar(carta, 1)
        m.mochila().cartaEncajada(pieza, plan.carta)
        m.linea("Cartas: encajé ${plan.texto}.")
        if (fase == Fase.ENCAJAR) pasar(m, Fase.PONER)
    }

    /**
     * Se cortó la conexión a mitad: lo que queda es volver a ponerse la pieza (si se había quitado). Al reconectar llega la mochila y
     * [tic] la pone.
     */
    fun interrumpir(m: ManosDelMandado) {
        if (terminado) return
        if (fase != Fase.PONER) fallo = fallo ?: "se cortó la conexión"
        cortado = true
        // El tiempo para volver a ponérsela cuenta desde el primer paso después de reconectar o revivir (v1.200: contaba desde el corte y,
        // con una reconexión de más de 15 s, se rendía sin pedir ponérsela).
        fase = Fase.PONER; desde = -1; pedido = false; pedidosPoner = 0; ultimoPoner = -1
    }
}
