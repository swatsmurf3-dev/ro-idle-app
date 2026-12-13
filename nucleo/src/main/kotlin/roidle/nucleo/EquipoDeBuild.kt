package roidle.nucleo

/**
 * El equipo de la build, ranura por ranura, para un personaje en su nivel: qué ya lleva puesto, qué tiene en la mochila
 * para ponerse, qué se compra en una tienda de la plaza de Prontera (donde la app sabe caminar hasta el NPC) y qué solo
 * cae de monstruos (queda como objetivo, con dónde cae). El arma no se decide aquí: la elige el cálculo de EXP/h del
 * director de equipo (con el tipo de arma de la build). Las cartas se muestran como objetivo; desde la v1.185 la sesión encaja
 * sola las de la fase en la pieza definitiva de la build ([Encaje]: no se pueden sacar después).
 *
 * Reglas para no empeorar nada: lo que ya es de esta fase o de una siguiente se queda; una pieza con cartas no se quita;
 * una pieza fuera de la build que rinde más (defensa con refino y bonos) se queda; con arma de dos manos no hay escudo.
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
                     val refinarA: Int = 0)

    data class Revision(val build: Build, val fase: EquipoDeFase, val lineas: List<Linea>, val cartas: List<String>) {
        val faltan: Int get() = lineas.count { it.estado !in setOf(Estado.PUESTO, Estado.SE_QUEDA, Estado.LO_DECIDE_EL_ARMA) }
        fun titulo(): String = "Build ${build.nombre} · fase ${fase.nombre} (nv ${fase.desde}–${fase.hasta}): " +
            if (faltan == 0) "equipo completo" else "faltan $faltan piezas"
    }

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
        val compras = r?.lineas.orEmpty().filter { it.estado == Estado.COMPRAR && !it.vacia && comprar(it) }
        return Preparacion(l.associate { it.indice!! to it.refinarA },
            (l + compras).fold(0L) { m, x -> m or (x.ponerEn.takeIf { it != 0 } ?: datos.objeto(x.objeto)?.equipo?.donde ?: 0).toLong() })
    }

    /** Lo que vale una pieza para no cambiarla por una peor: defensa (con refino) y bonos del juego, aproximados. */
    fun valor(o: DatosDelJuego.Objeto?, refino: Int = 0): Double {
        o ?: return 0.0
        val e = o.equipo
        return (e?.def ?: 0) + refino * 0.7 + valorDeBonos(o.bonus) + (e?.huecos ?: 0) * 0.5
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
        return atributos + v("def") + v("hp%") * 0.5 + v("sp%") * 0.4 + v("mdef") * 0.3 +
            (v("flee") + v("hit") + v("crit") + v("atk")) * 0.3 + v("hp") / 100 + v("sp") / 20 + v("aspd%") * 0.5 +
            (v("hpreg%") + v("spreg%")) * 0.05 + v("neutro%") * 0.5
    }

    /**
     * Lo que vale esa pieza de la mochila: la pieza con su refino y sus runas (v1.185). [perfil]: cómo pega la build (con magia, a
     * distancia; [Runas.perfil]), para las runas que solo le sirven a uno.
     */
    fun valorDe(o: EnMochila, datos: DatosDelJuego, perfil: Pair<Boolean, Boolean> = false to false): Double =
        valor(datos.objeto(o.itemId), o.refino) + Runas.valor(o.runas, perfil.first, perfil.second)

    /** [valorDe] con lo que vale cada runa para él, medido con el motor si ya se midió (v1.223; [PesosDeRunas]). */
    fun valorDe(o: EnMochila, datos: DatosDelJuego, perfil: PerfilDeRunas): Double =
        valor(datos.objeto(o.itemId), o.refino) + Runas.valor(o.runas, perfil)

    /** El nombre con sus ranuras para cartas («Abrigo [1]»): hay piezas con el mismo nombre con y sin ranura. */
    fun nombreConRanuras(o: DatosDelJuego.Objeto?, id: Int = 0): String =
        (o?.nombre ?: "objeto $id") + (o?.equipo?.huecos?.takeIf { it > 0 }?.let { " [$it]" } ?: "")

    private val NOMBRES_DE_BONOS = mapOf("for" to "STR", "agi" to "AGI", "vit" to "VIT", "int" to "INT", "des" to "DEX", "sor" to "LUK",
        "mdef" to "DEF mágica", "def" to "DEF", "hp" to "HP", "sp" to "SP", "hp%" to "HP %", "sp%" to "SP %", "flee" to "esquiva",
        "hit" to "precisión", "crit" to "crítico", "atk" to "ATK", "matk" to "ATK mágico", "matk%" to "ATK mágico %", "aspd%" to "velocidad de ataque %",
        "hpreg%" to "regeneración de HP %", "spreg%" to "regeneración de SP %", "neutro%" to "menos daño neutro %",
        "esquivaPerfeita" to "esquiva perfecta", "cura%" to "curación %", "regenSp%" to "regeneración de SP %", "regenHp%" to "regeneración de HP %",
        "reducaoDistancia%" to "menos daño a distancia %", "aspd" to "velocidad de ataque", "conjuracao%" to "tiempo de lanzamiento %",
        "custoSp%" to "costo de SP %")

    /** El nombre de un bono para la pantalla («des» → «DEX»). */
    fun nombreDeBono(k: String): String = NOMBRES_DE_BONOS[k] ?: k

    /** Los bonos en palabras («DES +2 · SOR +2»), para la pantalla. */
    fun bonosTexto(o: DatosDelJuego.Objeto?): String {
        val b = o?.bonus ?: return ""
        return b.entries.joinToString(" · ") { (k, v) -> "${nombreDeBono(k)} ${if (v > 0) "+" else ""}$v" }
    }

    private fun dondeCae(o: DatosDelJuego.Objeto, nivel: Int, datos: DatosDelJuego): String? {
        val c = o.dondeCae.filter { !it.legendario && it.por100 > 0 }
        val abierto = c.filter { (datos.mapas[it.mapa]?.abre ?: Int.MAX_VALUE) <= nivel }.maxByOrNull { it.por100 }
        val cualquiera = abierto ?: c.minByOrNull { datos.mapas[it.mapa]?.abre ?: Int.MAX_VALUE }
        cualquiera ?: return null
        val mapa = datos.mapas[cualquiera.mapa]
        return "cae en ${mapa?.nombre ?: cualquiera.mapa}" + (mapa?.abre?.takeIf { it > nivel }?.let { " (abre en el nivel $it)" } ?: "") +
            " · ~%.2f por cada 100 monstruos".format(cualquiera.por100)
    }

    /** Una tienda de la plaza de Prontera que la vende (la app solo camina hasta NPCs con coordenadas en ese mapa). */
    fun tiendaEnProntera(id: Int, datos: DatosDelJuego): Pair<Tienda, Int>? =
        datos.tiendas.filter { it.mapa == "prontera" && it.npc.isNotBlank() && it.x > 0 && it.y > 0 }
            .mapNotNull { t -> t.items[id]?.takeIf { it > 0 }?.let { t to it } }.minByOrNull { it.second }

    /**
     * [zeny] y [reserva]: para saber si el refino automático podrá subir una pieza (null = no se sabe, se supone que sí);
     * [refinoPosible] = false cuando no hay viajes a la forja (el refino automático apagado; desde la v1.173 las misiones y el pase
     * ya no los frenan).
     */
    fun revisar(build: Build?, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego,
                zeny: Long? = null, reserva: Long = 0, refinoPosible: Boolean = true): Revision? {
        build ?: return null
        val fase = build.equipoEn(nivel) ?: return null
        val siguientes = build.equipoCompleto.filter { it.desde >= fase.desde }
        val puestos = mochila.filter { it.equipado }
        val dosManos = puestos.any { it.puesto and 34L == 34L }
        val usados = HashSet<Int>()
        fun deEstaFaseOSiguiente(r: RanuraDeBuild): Set<Int> = siguientes.flatMap { f -> f.piezas.filter { it.ranura == r }.flatMap { it.todas } }.toSet()
        fun nombre(id: Int) = nombreConRanuras(datos.objeto(id), id)
        // Con sus runas (v1.185): la pieza que cayó con buenas runas le gana a la misma de tienda (que no trae).
        // Con lo que vale cada runa para él, medido con el motor si ya se midió (v1.223; [PesosDeRunas]).
        val perfil = Runas.perfilDe(build, datos)
        fun runasDe(o: EnMochila) = Runas.valor(o.runas, perfil)
        fun valorDe(o: EnMochila) = valor(datos.objeto(o.itemId), o.refino) + runasDe(o)
        // Las ranuras con una pieza de la build o con cartas: una pieza de varias ranuras (un casco de arriba y medio) no las pisa.
        val enLaBuild = RanuraDeBuild.values().flatMap { deEstaFaseOSiguiente(it) }.toSet()
        val protegidas = puestos.filter { it.itemId in enLaBuild || it.cartas.any { c -> c > 0 } }.fold(0) { m, o -> m or o.puesto.toInt() }

        /**
         * La mejor pieza de la mochila para la ranura [mascara] que no es de la build (el equipo del Eden, lo que cayó): de su clase
         * y nivel, sin usar ya, que no pisa otra ranura protegida y que rinde más que [puesta] (con la ranura vacía, que rinda
         * algo). Null si ninguna. Antes, con una build, solo se miraban sus piezas: el equipo del Eden se quedaba en la mochila.
         */
        fun mejorDeLaMochila(mascara: Int, puesta: EnMochila?, excluir: Set<Int>): EnMochila? {
            /** Lo que rinde todo lo que saca de su lugar (un casco de arriba y medio saca los dos): con eso se compara. */
            fun loQueSaca(donde: Int) = puestos.filter { it.puesto.toInt() and donde != 0 }.sumOf { valorDe(it) }
            return mochila.filter { o -> !o.equipado && o.cantidad > 0 && o.indice !in usados && o.itemId !in excluir &&
                    // Las piezas de la build (de cualquier ranura) las maneja la build; y una con cartas, puesta, ya no se cambia.
                    o.itemId !in enLaBuild && o.cartas.none { it > 0 } }
                .filter { o ->
                    val e = datos.objeto(o.itemId)?.equipo ?: return@filter false
                    e.donde and mascara != 0 && e.donde and 2 == 0 && e.donde and (protegidas and mascara.inv()) == 0 &&
                        e.nivelMinimo <= nivel && DirectorDeEquipo.claseValida(e, clase, nivel)
                }
                .filter { o -> valorDe(o) > loQueSaca(datos.objeto(o.itemId)!!.equipo!!.donde) + 0.01 }
                .maxByOrNull { valorDe(it) }
                ?.takeIf { puesta == null || valorDe(it) > valorDe(puesta) + 0.01 }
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
            while (valor(o, nivelR) + runas <= meta + 0.01) {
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

        /** Si [puesta] llega a rendir más que [meta] refinándola ([nivelParaSuperar]). */
        fun llegaRefinando(puesta: EnMochila, meta: Double): Boolean = nivelParaSuperar(puesta.itemId, puesta.refino, meta, runasDe(puesta), puesta) != null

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
         * la build ya puesta, la otra copia se quedaba en la mochila aunque trajera una Legendaria. Sin cartas en ninguna de las dos
         * (encajadas no salen); [accesorio]: se pone en la ranura de [puesta] (8 o 128).
         */
        fun mejorCopia(puesta: EnMochila, accesorio: Boolean = false): EnMochila? {
            if (puesta.cartas.any { it > 0 }) return null
            val e = datos.objeto(puesta.itemId)?.equipo ?: return null
            if (e.nivelMinimo > nivel || !DirectorDeEquipo.claseValida(e, clase, nivel)) return null
            // Lo que saca de su lugar (un casco de arriba y medio saca los dos); el accesorio, solo el que reemplaza.
            val sale = if (accesorio) valorDe(puesta) else puestos.filter { it.puesto.toInt() and e.donde != 0 }.sumOf { valorDe(it) }
            return mochila.filter { o -> !o.equipado && o.cantidad > 0 && o.itemId == puesta.itemId && o.indice !in usados && o.cartas.none { it > 0 } }
                .filter { valorDe(it) > sale + 0.01 }
                .maxByOrNull { valorDe(it) }
        }

        fun lineaDeMejorCopia(pieza: PiezaDeBuild, o: EnMochila, puesta: EnMochila, ponerEn: Int = 0): Linea =
            Linea(pieza.ranura, pieza, Estado.EN_MOCHILA, o.itemId,
                "${nombre(o.itemId)}${if (o.refino > 0) " +${o.refino}" else ""}${conRunas(o)}: otra igual a la puesta" +
                    "${if (puesta.refino > 0) " (+${puesta.refino})" else ""}${conRunas(puesta)}, que rinde más; me la pongo y la otra queda en la mochila.",
                indice = o.indice, ponerEn = ponerEn)

        /** La mejor forma de conseguir [pieza] para la ranura [mascara]: en la mochila, en tienda, o lo que falta. */
        fun conseguir(pieza: PiezaDeBuild, mascara: Int, vacia: Boolean, ponerEn: Int, puesta: EnMochila?): Linea {
            var pideNivel: Int? = null
            val validas = pieza.todas.filter { id ->
                val e = datos.objeto(id)?.equipo ?: return@filter false
                if (e.donde and mascara == 0) return@filter false
                if (e.nivelMinimo > nivel) { pideNivel = minOf(pideNivel ?: Int.MAX_VALUE, e.nivelMinimo); return@filter false }
                DirectorDeEquipo.claseValida(e, clase, nivel)
            }
            // No cambiar por algo que rinde menos que lo puesto (una pieza fuera de la build pero mejor, con refino o bonos).
            // La de tienda no trae runas; la puesta, con las suyas.
            fun mejorQueLoPuesto(id: Int) = puesta == null || valor(datos.objeto(id)) + 0.01 >= valorDe(puesta)
            /**
             * Una de la tienda que rinde menos que lo puesto a +0 (el equipo del Eden: no se refina ni tiene ranuras) pero que
             * lo supera refinada con pasos seguros (100 %), con el material ya en la mochila: el nivel al que hay que llevarla.
             * Se compra, se pone y el refino automático la sube. Con las mismas condiciones que [llegaRefinando] (viajes a la
             * forja ahora y zeny): antes no las miraba y pedía comprarla con misiones en curso.
             */
            fun refinoParaSuperar(id: Int): Int? {
                puesta ?: return null
                return nivelParaSuperar(id, 0, valorDe(puesta))?.takeIf { it > 0 }
            }
            for (id in validas) {
                val propia = mochila.filter { it.itemId == id && !it.equipado && it.cantidad > 0 && it.indice !in usados }.maxByOrNull { valorDe(it) } ?: continue
                val metaPuesta = puesta?.let { valorDe(it) }
                if (metaPuesta != null && valorDe(propia) + 0.01 < metaPuesta) {
                    // Rinde menos que lo puesto (el equipo del Eden que se puso con misiones, una pieza ya refinada): se refina en la
                    // mochila hasta superarla y entonces se pone (v1.184; antes se ponía a +0 y se refinaba puesta). Si el refino no la
                    // sube por encima, lo puesto se queda (y no se compra otra igual: ya la tiene).
                    val a = nivelParaSuperar(id, propia.refino, metaPuesta, runasDe(propia), propia) ?: continue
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
            for (id in validas) {
                // Ya tiene una (en la mochila, sin poner): no se compra otra igual. Antes, con el equipo del Eden puesto, pedía
                // comprarla de nuevo y el viaje entero (todas las piezas de la tienda) se rechazaba por «ya la tiene».
                if (mochila.any { it.itemId == id && !it.equipado && it.cantidad > 0 && it.indice !in usados }) continue
                val refinarA = if (mejorQueLoPuesto(id)) 0 else refinoParaSuperar(id) ?: continue
                val (t, precio) = tiendaEnProntera(id, datos) ?: continue
                return Linea(pieza.ranura, pieza, Estado.COMPRAR, id, "${nombre(id)}: se compra en ${t.nombre} por ${"%,d".format(precio)} z" +
                    (if (refinarA > 0) " y se refina a +$refinarA en la mochila (pasos seguros, con el material que ya tiene); al superar a ${nombre(puesta!!.itemId)}, me la pongo." else "."),
                    tienda = t, precio = precio, ponerEn = ponerEn, vacia = vacia, refinarA = refinarA)
            }
            if (puesta != null && validas.isNotEmpty() && validas.none { mejorQueLoPuesto(it) })
                return Linea(pieza.ranura, pieza, Estado.SE_QUEDA, puesta.itemId, "${nombre(puesta.itemId)}: se queda (rinde igual o más que ${nombre(pieza.item)}).")
            val meta = validas.firstOrNull() ?: pieza.item
            val o = datos.objeto(meta)
            if (validas.isEmpty() && pideNivel != null)
                return Linea(pieza.ranura, pieza, Estado.PIDE_NIVEL, pieza.item, "${nombre(pieza.item)}: se usa desde el nivel $pideNivel.", vacia = vacia)
            val cae = o?.let { dondeCae(it, nivel, datos) }
            return if (cae != null) Linea(pieza.ranura, pieza, Estado.CAE, meta, "${nombre(meta)}: $cae (objetivo; no se vende en la plaza de Prontera).", vacia = vacia)
            else Linea(pieza.ranura, pieza, Estado.OTRA_FUENTE, meta,
                "${nombre(meta)}: " + (if (o?.tiendas?.isNotEmpty() == true) "se vende fuera de la plaza de Prontera (${o.tiendas.first()})" else "sale de misiones o cajas") + " (objetivo).", vacia = vacia)
        }

        val lineas = ArrayList<Linea>()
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
                                (if (delEden) " (del Eden, ATK ${atk(l.itemId, l.refino) ?: "?"}; la de la build, ATK ${atk(pieza.item, 0) ?: "?"} a +0)" else "") } ?: "") + ".")
                }
                RanuraDeBuild.ACCESORIO -> Unit
                else -> {
                    if (pieza.ranura == RanuraDeBuild.ESCUDO && dosManos) {
                        lineas += Linea(pieza.ranura, pieza, Estado.SE_QUEDA, pieza.item, "${nombre(pieza.item)}: con arma de dos manos no va escudo.")
                        continue
                    }
                    val m = pieza.ranura.mascara
                    val puesta = puestos.firstOrNull { it.puesto.toInt() and m != 0 }
                    val enBuild = puesta != null && puesta.itemId in deEstaFaseOSiguiente(pieza.ranura)
                    val conCartas = puesta != null && puesta.cartas.any { it > 0 }
                    // Lo de la mochila que no es de la build y rinde más que lo puesto (gratis y ya). No si lo puesto tiene cartas, ni si
                    // la pieza de la build que tiene en la mochila rinde igual o más, ni si la de la build puesta lo supera refinándola
                    // con pasos seguros y el material que ya tiene (el refino automático la sube).
                    val fuera = if (conCartas) null else mejorDeLaMochila(m, puesta, pieza.todas.toSet())
                    val deLaBuildEnMochila = mochila.filter { o -> !o.equipado && o.cantidad > 0 && o.itemId in pieza.todas && o.indice !in usados &&
                        datos.objeto(o.itemId)?.equipo?.let { e -> e.donde and m != 0 && e.nivelMinimo <= nivel && DirectorDeEquipo.claseValida(e, clase, nivel) } == true }
                        .maxOfOrNull { valorDe(it) }
                    // La de la build puesta y otra igual en la mochila que rinde más (sus runas o su refino): v1.189.
                    val copia = if (enBuild && !conCartas) mejorCopia(puesta!!) else null
                    val ponerFuera = fuera != null && (deLaBuildEnMochila == null || valorDe(fuera) > deLaBuildEnMochila + 0.01) &&
                        (copia == null || valorDe(fuera) > valorDe(copia) + 0.01) && !(enBuild && llegaRefinando(puesta!!, valorDe(fuera)))
                    lineas += when {
                        ponerFuera -> { usados += fuera!!.indice; lineaDeLaMochila(pieza, fuera, puesta) }
                        copia != null -> { usados += copia.indice; lineaDeMejorCopia(pieza, copia, puesta!!) }
                        enBuild ->
                            Linea(pieza.ranura, pieza, Estado.PUESTO, puesta!!.itemId, "${nombre(puesta.itemId)}${if (puesta.refino > 0) " +${puesta.refino}" else ""}: puesta.")
                        conCartas ->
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
            val puesta = puestos.firstOrNull { it.puesto.toInt() and r.mascara != 0 }
            // Lo que ocupa esta ranura es de la build (unas Gafas de arriba y medio) o tiene cartas: no se toca desde aquí; solo, si es
            // de la build, por otra igual de la mochila que rinda más (v1.189: sus runas o su refino).
            if (puesta != null && puesta.itemId in enLaBuild && puesta.cartas.none { it > 0 }) {
                mejorCopia(puesta)?.let { c -> usados += c.indice; lineas += lineaDeMejorCopia(PiezaDeBuild(r, c.itemId, emptyList(), "de la build"), c, puesta) }
                continue
            }
            if (puesta != null && puesta.cartas.any { it > 0 }) continue
            val o = mejorDeLaMochila(r.mascara, puesta, emptySet()) ?: continue
            usados += o.indice
            lineas += lineaDeLaMochila(PiezaDeBuild(r, o.itemId, emptyList(), "fuera de la build"), o, puesta)
        }
        // Accesorios: dos ranuras (8 y 128). Lo que ya es de la build se queda; lo que falta va a una ranura libre o en lugar
        // de un accesorio que no es de la build (sin cartas y que rinda menos).
        val piezasAcc = fase.piezas.filter { it.ranura == RanuraDeBuild.ACCESORIO }
        if (piezasAcc.isNotEmpty()) {
            val enBuild = deEstaFaseOSiguiente(RanuraDeBuild.ACCESORIO)
            val accesorios = puestos.filter { it.puesto.toInt() and 136 != 0 }.toMutableList()
            val pendientes = ArrayList<PiezaDeBuild>()
            for (p in piezasAcc) {
                val ya = accesorios.firstOrNull { it.itemId in p.todas } ?: accesorios.firstOrNull { it.itemId in enBuild }
                if (ya != null) {
                    accesorios.remove(ya)
                    // Otro igual en la mochila que rinde más (sus runas o su refino): va en la misma ranura (v1.189).
                    val copia = mejorCopia(ya, accesorio = true)
                    lineas += if (copia != null) { usados += copia.indice; lineaDeMejorCopia(p, copia, ya, ponerEn = ya.puesto.toInt() and 136) }
                        else Linea(RanuraDeBuild.ACCESORIO, p, Estado.PUESTO, ya.itemId, "${nombre(ya.itemId)}: puesto.")
                } else pendientes += p
            }
            val ocupadas = puestos.filter { it.puesto.toInt() and 136 != 0 }.fold(0) { m, a -> m or (a.puesto.toInt() and 136) }
            val libres = listOf(RanuraDeBuild.ACCESORIO_2, RanuraDeBuild.ACCESORIO_1).filter { ocupadas and it == 0 }.toMutableList()
            for (p in pendientes) {
                val lugar = libres.removeFirstOrNull()
                if (lugar != null) { lineas += conseguir(p, 136, true, lugar, null); continue }
                // Sin ranura libre: en lugar de uno que no es de la build, sin cartas y que rinda menos.
                val cambiable = accesorios.filter { it.cartas.none { c -> c > 0 } }.minByOrNull { valorDe(it) }
                if (cambiable == null) {
                    lineas += Linea(RanuraDeBuild.ACCESORIO, p, Estado.SE_QUEDA, p.item, "${nombre(p.item)}: tus dos accesorios se quedan (tienen cartas).")
                    continue
                }
                accesorios.remove(cambiable)
                lineas += conseguir(p, 136, false, cambiable.puesto.toInt() and 136, cambiable)
            }
        }
        val tengo = mochila.groupBy { it.itemId }
        val cartas = fase.cartas.map { c ->
            val n = datos.objeto(c.item)?.nombre ?: "carta ${c.item}"
            val puesta = puestos.any { c.item in it.cartas }
            val enMochila = tengo[c.item]?.sumOf { it.cantidad } ?: 0
            val donde = datos.objeto(c.item)?.let { dondeCae(it, nivel, datos) }
            "${c.ranura.nombre}: $n — " + when {
                puesta -> "ya está puesta."
                // v1.185: la encaja sola la sesión ([Encaje]) en la pieza definitiva de la build, puesta y con encaje libre.
                enMochila > 0 -> "la tienes ($enMochila); la encajo sola cuando la pieza definitiva de la build esté puesta con encaje libre (encajada no sale)."
                donde != null -> "$donde."
                else -> "sin dónde cae conocido."
            } + (if (c.porque.isNotBlank()) " ${c.porque}" else "")
        }
        return Revision(build, fase, lineas, cartas)
    }
}
