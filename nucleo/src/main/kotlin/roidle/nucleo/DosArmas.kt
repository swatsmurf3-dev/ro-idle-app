package roidle.nucleo

import kotlin.math.max

/**
 * Dos armas a la vez, una en cada mano (v1.385): el Asesino y el Asesino Cruzado llevan otra daga (o espada o hacha de una mano) en el lugar del escudo.
 * La pide la build oficial «Asesino Cruzado de Dos Dagas»; antes la app solo sabía llevar una y esa build se quedaba a medias.
 *
 * Cómo es en el juego (cliente, `onEquipItem`; motor, `maoEsquerda`):
 * - La misma daga vale para las dos manos: la derecha se pide con el lugar 2 y la izquierda con el 32. Con el 32 sale el escudo, y al revés; un arma de
 *   dos manos o un katar sacan las dos.
 * - La de la izquierda solo pega con el golpe normal, no con las habilidades ([SegundaArma]).
 */
object DosArmas {
    /** El lugar de la mano izquierda (el del escudo) en la máscara del juego. */
    const val IZQUIERDA = 32
    private const val DERECHA = 2
    private val CLASES = setOf("assassin", "assassincross")
    private val TIPOS = setOf("Dagger", "1hSword", "1hAxe")

    /** Si [clase] lleva dos armas (el Asesino y el Asesino Cruzado; el Ladrón Trascendido todavía no). */
    fun puede(clase: String?): Boolean = clase != null && AjustesDelJuego.clave(clase) in CLASES

    /** Si [e] es un arma que va en cualquiera de las dos manos. */
    fun cabe(e: DatosDelJuego.Equipo?): Boolean = e != null && e.donde == DERECHA && e.armaTipo in TIPOS

    /** El arma que lleva en la mano izquierda, o null (vacía, con escudo o con un arma de dos manos). */
    fun puesta(mochila: List<EnMochila>, datos: DatosDelJuego): EnMochila? =
        mochila.firstOrNull { it.equipado && enLaIzquierda(it.puesto.toInt()) && cabe(datos.objeto(it.itemId)?.equipo) }

    internal fun enLaIzquierda(puesto: Int) = puesto and (DERECHA or IZQUIERDA) == IZQUIERDA

    /** Si la fase [f] de su build pide otra arma en la izquierda y su [clase] ya la lleva con la que tiene en la derecha: ahí no va un escudo. */
    fun enLugarDelEscudo(f: EquipoDeFase?, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego): Boolean =
        puede(clase) && f?.piezas.orEmpty().any { it.ranura == RanuraDeBuild.SEGUNDA_ARMA } &&
            mochila.any { it.equipado && it.puesto.toInt() and DERECHA != 0 && cabe(datos.objeto(it.itemId)?.equipo) }

    /**
     * [f] con la segunda de sus armas en [RanuraDeBuild.SEGUNDA_ARMA]: la wiki pone las dos en «arma». Sus cartas también vienen juntas, primero las de la
     * derecha: tantas como encajes tiene su pieza principal, y las demás son de la izquierda. Con una sola arma, como está.
     */
    fun separar(f: EquipoDeFase, objeto: (Int) -> DatosDelJuego.Objeto?): EquipoDeFase {
        val armas = f.piezas.filter { it.ranura == RanuraDeBuild.ARMA }
        if (armas.size != 2 || armas.any { !cabe(objeto(it.item)?.equipo) }) return f
        val suyas = objeto(armas[0].item)?.equipo?.huecos ?: 0
        var n = 0
        return f.copy(piezas = f.piezas.map { if (it === armas[1]) it.copy(ranura = RanuraDeBuild.SEGUNDA_ARMA) else it },
            cartas = f.cartas.map { if (it.ranura == RanuraDeBuild.ARMA && ++n > suyas) it.copy(ranura = RanuraDeBuild.SEGUNDA_ARMA) else it })
    }

    /** Lo que cuenta cada encaje, en ATQ: con su carta pega entre un 10 y un 20 % más a lo que caza. */
    private const val POR_ENCAJE = 25

    /**
     * Lo que la guía hace con la mano izquierda ([pieza], de la fase [fase]). El arma de la derecha la elige el motor ([DirectorDeEquipo]); la de la izquierda
     * va por el orden de la build, como la ponen en el juego:
     * - Espera a tener en la derecha un arma que la deje (con un katar no hay lugar), y no saca un escudo que se queda por sus cartas ([fija]).
     * - De la mochila, la que la build pone antes. La que va mejor en la derecha se le deja al cálculo de armas, que la prueba primero ahí.
     * - Si no tiene, la primera de la lista que se vende en la plaza (otra igual a la de la derecha también vale).
     * - La puesta se cambia por una que la build ponga antes y que no pegue menos, contando su refino y sus encajes.
     */
    internal fun linea(pieza: PiezaDeBuild, build: Build, fase: EquipoDeFase, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego,
                       usados: MutableSet<Int>, fija: (EnMochila) -> Boolean, dondeCae: (DatosDelJuego.Objeto) -> String?): EquipoDeBuild.Linea {
        fun nombre(id: Int) = EquipoDeBuild.nombreConRanuras(datos.objeto(id), id)
        fun conRefino(o: EnMochila) = nombre(o.itemId) + (if (o.refino > 0) " +${o.refino}" else "")
        fun linea(estado: EquipoDeBuild.Estado, objeto: Int, texto: String, indice: Int? = null, vacia: Boolean = false, tienda: Pair<Tienda, Int>? = null) =
            EquipoDeBuild.Linea(RanuraDeBuild.SEGUNDA_ARMA, pieza, estado, objeto, texto, indice = indice, tienda = tienda?.first, precio = tienda?.second ?: 0,
                ponerEn = if (indice != null || tienda != null) IZQUIERDA else 0, vacia = vacia)
        val espera = EquipoDeBuild.Estado.SE_QUEDA
        if (!puede(clase)) return linea(espera, pieza.item, "${nombre(pieza.item)}: va en la mano izquierda cuando seas Asesino Cruzado (tu clase de ahora lleva un arma sola).")
        val puestas = mochila.filter { it.equipado }
        val derecha = puestas.firstOrNull { it.puesto.toInt() and DERECHA != 0 }
        if (derecha == null || !cabe(datos.objeto(derecha.itemId)?.equipo)) return linea(espera, pieza.item,
            "${nombre(pieza.item)}: va en la mano izquierda cuando lleves una daga en la derecha" + (derecha?.let { " (ahora: ${conRefino(it)})" } ?: "") + ".")
        val ocupa = puestas.firstOrNull { enLaIzquierda(it.puesto.toInt()) }
        val izquierda = ocupa?.takeIf { cabe(datos.objeto(it.itemId)?.equipo) }
        if (ocupa != null && fija(ocupa)) return linea(if (ocupa.itemId in pieza.todas) EquipoDeBuild.Estado.PUESTO else espera, ocupa.itemId,
            "${conRefino(ocupa)}: ${if (izquierda != null) "puesta en la mano izquierda, con sus cartas" else "se queda en la mano izquierda (tiene cartas)"}.")

        // Las de esta fase, en su orden, y detrás las de las siguientes (una que ya cayó).
        val lista = (pieza.todas + build.equipoCompleto.filter { it.desde > fase.desde }.flatMap { f -> f.piezas.filter { it.ranura == pieza.ranura }.flatMap { it.todas } })
            .distinct().filter { id -> datos.objeto(id)?.equipo.let { e -> cabe(e) && DirectorDeEquipo.algunaVez(e!!, clase) } }
        val yaPuede = lista.filter { (datos.objeto(it)?.equipo?.nivelMinimo ?: 0) <= nivel }
        fun lugar(id: Int) = lista.indexOf(id).let { if (it < 0) lista.size else it }
        fun fuerza(id: Int, refino: Int = 0) = datos.objeto(id)?.equipo?.let { it.atk + refino * Luchador.refinoArma(it.nivel) + POR_ENCAJE * it.huecos } ?: 0
        fun fuerza(o: EnMochila) = fuerza(o.itemId, o.refino)
        /** Si [id] a +[refino] le gana a la que lleva en la izquierda: con las cartas de la puesta contadas, que no salen de ella. */
        fun leGana(id: Int, refino: Int, cartas: Int): Boolean {
            val o = izquierda ?: return true
            val pierde = POR_ENCAJE * max(0, o.cartasPuestas.size - cartas)
            return if (id == o.itemId) refino > o.refino && pierde == 0 else lugar(id) < lugar(o.itemId) && fuerza(id, refino) >= fuerza(o) + pierde
        }
        val deLaDerecha = fase.piezas.firstOrNull { it.ranura == RanuraDeBuild.ARMA }?.todas.orEmpty()
        fun lugarEnLaDerecha(id: Int) = deLaDerecha.indexOf(id).let { if (it < 0) deLaDerecha.size else it }
        /** La que conviene más en la derecha: la build la pone ahí antes que la que lleva (o es igual y pega más) y no pierde cartas con el cambio. */
        fun paraLaDerecha(o: EnMochila) = o.cartasPuestas.size >= derecha.cartasPuestas.size &&
            (lugarEnLaDerecha(o.itemId) - lugarEnLaDerecha(derecha.itemId)).let { if (it == 0) fuerza(o) > fuerza(derecha) else it < 0 }
        val propias = mochila.filter { !it.equipado && it.cantidad > 0 && it.indice !in usados && it.itemId in yaPuede && leGana(it.itemId, it.refino, it.cartasPuestas.size) }
            .sortedWith(compareBy({ lugar(it.itemId) }, { -fuerza(it) }, { -it.cartasPuestas.size }))
        fun deLaMochila(o: EnMochila): EquipoDeBuild.Linea {
            usados += o.indice
            return linea(EquipoDeBuild.Estado.EN_MOCHILA, o.itemId, "${conRefino(o)}: la tienes en la mochila; me la pongo en la mano izquierda" +
                (ocupa?.let { " en lugar de ${conRefino(it)}" } ?: "") + ".", indice = o.indice, vacia = ocupa == null)
        }
        propias.firstOrNull { !paraLaDerecha(it) }?.let { return deLaMochila(it) }
        val compra = yaPuede.firstNotNullOfOrNull { id -> if (!leGana(id, 0, 0)) null else EquipoDeBuild.tiendaEnProntera(id, datos)?.let { id to it } }
        if (compra != null) {
            val (id, t) = compra
            return linea(EquipoDeBuild.Estado.COMPRAR, id, "${nombre(id)}: se compra${if (id == derecha.itemId) " otra" else ""} en ${t.first.nombre} por " +
                "${"%,d".format(t.second)} z, para la mano izquierda.", vacia = ocupa == null, tienda = t)
        }
        // No se vende ninguna: la que tenga, aunque pegue más que la de la derecha (peor es la mano vacía).
        if (izquierda == null) propias.firstOrNull()?.let { return deLaMochila(it) }
        val busca = yaPuede.firstOrNull { id -> leGana(id, 0, 0) && datos.caeDeComunes(id) }
        val cae = busca?.let { datos.objeto(it) }?.let(dondeCae)
        if (izquierda != null) return linea(if (izquierda.itemId in pieza.todas) EquipoDeBuild.Estado.PUESTO else espera, izquierda.itemId,
            "${conRefino(izquierda)}: puesta en la mano izquierda${if (cae != null) " (la build pone antes ${nombre(busca)}, que $cae)" else ""}.")
        if (cae != null) return linea(EquipoDeBuild.Estado.CAE, busca, "${nombre(busca)}: $cae (objetivo, para la mano izquierda).", vacia = ocupa == null)
        val pideNivel = lista.mapNotNull { datos.objeto(it)?.equipo?.nivelMinimo }.filter { it > nivel }.minOrNull()
        return if (yaPuede.isEmpty() && pideNivel != null) linea(EquipoDeBuild.Estado.PIDE_NIVEL, pieza.item, "${nombre(pieza.item)}: se usa desde el nivel $pideNivel.", vacia = ocupa == null)
            else linea(EquipoDeBuild.Estado.OTRA_FUENTE, pieza.item, "${nombre(pieza.item)}: no se vende en la plaza de Prontera ni cae de monstruos comunes (objetivo, para la mano izquierda).", vacia = ocupa == null)
    }

    /** La que la build pone antes en la mano izquierda y solo cae, si no tiene otra copia que la de la derecha: un objetivo para farmear (null = ninguna). */
    fun porFarmear(build: Build, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego, fija: (EnMochila) -> Boolean): Int? {
        val fase = build.equipoEn(nivel) ?: return null
        if (!enLugarDelEscudo(fase, clase, mochila, datos)) return null
        val pieza = fase.piezas.first { it.ranura == RanuraDeBuild.SEGUNDA_ARMA }
        val ocupa = mochila.firstOrNull { it.equipado && enLaIzquierda(it.puesto.toInt()) }
        if (ocupa != null && fija(ocupa)) return null
        val id = pieza.item
        val e = datos.objeto(id)?.equipo ?: return null
        val tiene = mochila.filterNot { it.equipado && it.puesto.toInt() and DERECHA != 0 }.any { it.itemId == id && it.cantidad > 0 }
        return id.takeIf { cabe(e) && !tiene && e.nivelMinimo <= nivel && DirectorDeEquipo.claseValida(e, clase, nivel) &&
            EquipoDeBuild.tiendaEnProntera(id, datos) == null && datos.caeDeComunes(id) }
    }
}

/**
 * El arma de la mano izquierda en las cuentas del combate (v1.385; motor del juego, `jH` y `Ml`). Con dos armas, cada golpe normal son dos: el de la derecha al
 * 50 % + 10 por nivel de Maestría de Mano Derecha y el de la izquierda al 30 % (50 el Asesino Cruzado) + 10 por nivel de Maestría de Mano Izquierda. El de la
 * izquierda lleva el ATQ, el refino, la maestría, el castigo de tamaño y el elemento de su arma. Lo que suma % contra una raza, un tamaño o un elemento, venga
 * de la carta que venga (también de las de la izquierda), sube solo el de la derecha. El Doble Ataque dobla solo el de la derecha, y las habilidades no usan
 * la izquierda. Medido contra el motor: ×0,97 a ×1,01 (`DosArmasV385Test`).
 */
data class SegundaArma(val tipo: String, val nivel: Int, val atk: Int, val refino: Int, val elemento: Int = 0) {
    /** Lo que suma su refino, después de la DEF. */
    val atkRefino: Int get() = refino * Luchador.refinoArma(nivel)

    fun parteDerecha(yo: Luchador): Double = 0.5 + 0.1 * (yo.nivelesPasivos[Maestrias.MANO_DERECHA] ?: 0)
    fun parteIzquierda(yo: Luchador): Double =
        (if (AjustesDelJuego.clave(yo.clase) == "assassincross") 0.5 else 0.3) + 0.1 * (yo.nivelesPasivos[Maestrias.MANO_IZQUIERDA] ?: 0)

    /** [yo] como pega con ella. */
    fun enLaMano(yo: Luchador): Luchador = yo.copy(atkArma = atk, atkRefino = atkRefino, armaTipo = tipo, armaNivel = nivel, elementoAtaque = elemento,
        atkMaestria = yo.atkMaestria - yo.atkMaestriaArma + Maestrias.atkDeArma(tipo, yo.nivelesPasivos, yo.clase), efectos = yo.efectos.sinContraQuien(), segundaArma = null)

    companion object {
        /** La que lleva [equipo], si su [clase] pega con las dos y en la derecha tiene una que la deja. */
        fun de(equipo: List<EnMochila>, datos: DatosDelJuego, clase: String): SegundaArma? {
            if (!DosArmas.puede(clase) || equipo.none { it.equipado && it.puesto.toInt() and 2 != 0 && DosArmas.cabe(datos.objeto(it.itemId)?.equipo) }) return null
            val o = DosArmas.puesta(equipo, datos) ?: return null
            val e = datos.objeto(o.itemId)?.equipo?.takeIf { it.atk > 0 } ?: return null
            return SegundaArma(e.armaTipo, e.nivel, e.atk, o.refino, elementoDe(o, datos) ?: 0)
        }

        /** El elemento con que pega la derecha: el de los efectos de lo puesto ([ef]), sin el que solo da el arma de la izquierda. */
        fun elementoDeLaDerecha(otra: SegundaArma?, equipo: List<EnMochila>, datos: DatosDelJuego, ef: Efectos): Int? =
            if (otra == null || otra.elemento == 0) ef.elemAtk
            else equipo.filter { it.equipado && it.puesto and Municion.RANURA.toLong() == 0L && !DosArmas.enLaIzquierda(it.puesto.toInt()) }.firstNotNullOfOrNull { elementoDe(it, datos) }

        /** El elemento que da al arma [o] ella misma o una carta suya (null = ninguno). */
        fun elementoDe(o: EnMochila, datos: DatosDelJuego): Int? =
            (listOf(o.itemId) + o.cartasPuestas).firstNotNullOfOrNull { datos.objeto(it)?.efectosDe(o.refino, null)?.elemAtk }
    }
}
