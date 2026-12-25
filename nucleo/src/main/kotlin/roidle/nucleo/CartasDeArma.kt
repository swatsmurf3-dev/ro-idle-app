package roidle.nucleo

/**
 * La carta del arma, elegida con el motor (v1.342). La app encajaba en el arma solo la carta que nombra la build, y solo si la piden esta fase
 * y todas las siguientes: el Caballero de lanza lleva la Alabarda [1] del 46 al 99, pero su build pide el Esqueleto Trabajador hasta el 70 y la
 * Hidra desde el 71, así que no encajaba ninguna de las dos y la ranura quedaba vacía. Y una carta ya registrada en el álbum no se volvía a
 * buscar para el arma.
 *
 * Aquí se prueba cada carta de arma común en los mapas donde más EXP saca y se ordenan por lo que suben ([elegir]). Se encaja la que tenga si
 * llega a [PARTE] de la mejor que puede conseguir: encajada no sale, y una floja le cerraría el lugar a la buena. Solo en el arma que la build
 * ya no cambia ([Encaje.definitiva]) y que la guía no va a cambiar por otra. La que le falta entra en el farmeo de cartas y vale por
 * [PESO] del álbum ([PilotoDeCartas.vale]).
 *
 * Con «Solo la build» sigue lo de antes ([Encaje.siguiente]).
 */
object CartasDeArma {
    /** Lo mínimo que tiene que subir (en %) para encajarla. */
    const val MINIMO = 2.0
    /** La parte de lo que sube la mejor que puede conseguir a la que tiene que llegar para encajarla. */
    const val PARTE = 0.6
    /** Lo que vale una carta para el arma al elegir qué farmear, en cartas del álbum. */
    const val PESO = 5.0
    /** En cuántos de sus mejores mapas se prueba: con pocos, la elegida depende de los monstruos que toquen (y encajada no sale). */
    const val MAPAS = 12

    data class Opcion(val carta: Int, val sube: Double)

    /**
     * Lo elegido para un arma puesta. [puestas]: las cartas que tenía al calcularlo (con otras, se calcula de nuevo); [sirven]: las que se
     * encajan, de la que más sube a la que menos; [buscar]: las de [sirven] que caen en un mapa que ya le abre.
     */
    data class Eleccion(val arma: Int, val puestas: List<Int>, val libres: Int, val sirven: List<Opcion>, val buscar: Set<Int>) {
        val cartas: Set<Int> = sirven.map { it.carta }.toSet()
        fun texto(datos: DatosDelJuego): String = sirven.take(3).joinToString(", ") { "${datos.objeto(it.carta)?.nombre ?: "carta ${it.carta}"} (+${Math.round(it.sube)} %)" }
    }

    private val comunesDe = java.util.WeakHashMap<DatosDelJuego, Set<Int>>()
    /** Las cartas de arma que suelta algún monstruo que no es jefe: las de MVP y mini jefe no se gastan solas. */
    @Synchronized fun comunes(datos: DatosDelJuego): Set<Int> = comunesDe.getOrPut(datos) {
        val caen = datos.monstruos.values.filter { !it.jefe }.flatMap { m -> m.drops.map { it.first } }.toSet()
        datos.cartasDeArma.filter { it in caen && datos.objeto(it)?.let { o -> o.efectos != null || o.guion != null } == true }.toSet()
    }

    /** El arma puesta en la que se encaja: la que la build ya no cambia desde [nivel], con un encaje libre. Null si no hay. */
    fun arma(build: Build?, nivel: Int, mochila: List<EnMochila>, datos: DatosDelJuego): EnMochila? {
        val id = Encaje.definitiva(build ?: return null, nivel, RanuraDeBuild.ARMA) ?: return null
        return mochila.firstOrNull { it.equipado && it.cantidad == 1 && it.itemId == id && it.puesto.toInt() and 2 != 0 }?.takeIf { libres(it, datos) > 0 }
    }

    /**
     * ¿Tiene esa arma con un encaje libre, puesta o guardada (cambió de arma para un mapa, o se la quitó para encajar)? Con una puesta, manda
     * esa (v1.347): con la puesta llena, una copia de repuesto en la mochila no es la guardada por ahora. Antes la contaba, nadie calculaba
     * nada (en la puesta no hay en qué encajar) y la sesión guardaba del álbum todas las cartas de arma esperando el cálculo.
     */
    fun tiene(build: Build?, nivel: Int, mochila: List<EnMochila>, datos: DatosDelJuego): Boolean {
        val id = Encaje.definitiva(build ?: return false, nivel, RanuraDeBuild.ARMA) ?: return false
        val copias = mochila.filter { it.itemId == id && it.cantidad == 1 }
        copias.firstOrNull { it.equipado && it.puesto.toInt() and 2 != 0 }?.let { return libres(it, datos) > 0 }
        return copias.any { libres(it, datos) > 0 }
    }

    /** Sin poder calcularlo: ninguna, y siguen las de la build. */
    fun ninguna(arma: EnMochila, datos: DatosDelJuego) = Eleccion(arma.itemId, arma.cartasPuestas.sorted(), libres(arma, datos), emptyList(), emptySet())

    private fun libres(arma: EnMochila, datos: DatosDelJuego): Int = (datos.objeto(arma.itemId)?.equipo?.huecos ?: 0) - arma.cartasPuestas.size

    /** [yo] con la carta [carta] encajada en su [arma]: lo que suma a sus números y, al pegar, el % contra cada raza, tamaño o elemento. */
    fun con(yo: Luchador, equipado: List<EnMochila>, arma: EnMochila, carta: Int, datos: DatosDelJuego, spMax: Int = 0): Luchador {
        val ef = datos.objeto(carta)?.efectosDe(arma.refino, yo.quien) ?: return yo
        val nuevo = equipado.map { if (it.indice == arma.indice && it.itemId == arma.itemId) it.copy(cartas = it.cartasPuestas + carta) else it }
        val todos = Efectos.de(nuevo, datos, yo.clase, yo.quien)
        return Proyeccion.conEstadisticas(yo, ef, 1, spMax).copy(efectos = todos + yo.album, sinCastigoDeTamano = yo.sinCastigoDeTamano || todos.sinTam,
            elementoAtaque = if (ef.elemAtk != null) ef.elemAtk else yo.elementoAtaque)
    }

    /**
     * Las cartas que le convienen a [yo] en su arma. [mapas]: los de su nivel; [medir]: lo que rinde un luchador en un mapa. Null si no lleva el
     * arma definitiva o si no tiene un encaje libre; sin ninguna que sirva (o sin mapa donde medir), [Eleccion.sirven] va vacía.
     */
    fun elegir(build: Build?, nivel: Int, yo: Luchador, mochila: List<EnMochila>, datos: DatosDelJuego, catalogo: Catalogo?, mapas: List<String>,
               spMax: Int = 0, medir: (String, Luchador) -> Rendimiento?): Eleccion? {
        val arma = arma(build, nivel, mochila, datos) ?: return null
        val mejores = mapas.mapNotNull { m -> medir(m, yo)?.takeIf { it.expHora > 0 && it.riesgo.orden <= Riesgo.POCIONES.orden }?.let { m to it.expHora } }
            .sortedByDescending { it.second }.take(MAPAS)
        if (mejores.isEmpty()) return ninguna(arma, datos)
        val equipado = mochila.filter { it.equipado }
        val comunes = comunes(datos)
        val suben = comunes.mapNotNull { c ->
            val l = con(yo, equipado, arma, c, datos, spMax)
            val sube = mejores.sumOf { (m, base) -> ((medir(m, l)?.expHora ?: base) / base - 1) * 100 } / mejores.size
            if (sube >= MINIMO) Opcion(c, sube) else null
        }.sortedWith(compareByDescending<Opcion> { it.sube }.thenBy { it.carta })
        val seConsiguen = PilotoDeCartas.candidatos(mapOf("" to suben.map { it.carta }.toSet()), nivel, datos, catalogo, emptySet()).map { it.carta }.toSet()
        val mejor = suben.firstOrNull { it.carta in seConsiguen }?.sube ?: MINIMO
        val sirven = suben.filter { it.sube >= mejor * PARTE }
        return Eleccion(arma.itemId, arma.cartasPuestas.sorted(), libres(arma, datos), sirven, sirven.map { it.carta }.toSet() intersect seConsiguen)
    }

    /** El arma puesta de [e], si sigue como cuando se calculó (la misma, con las mismas cartas). */
    fun vigente(e: Eleccion?, mochila: List<EnMochila>): EnMochila? =
        if (e == null) null else mochila.firstOrNull { it.equipado && it.itemId == e.arma && it.puesto.toInt() and 2 != 0 && it.cartasPuestas.sorted() == e.puestas }

    /** Las que tiene en la mochila para encajar, de la mejor a la peor. */
    private fun enMano(e: Eleccion, mochila: List<EnMochila>): List<EnMochila> =
        e.sirven.mapNotNull { o -> mochila.firstOrNull { it.itemId == o.carta && !it.equipado && it.cantidad > 0 } }

    /**
     * La próxima carta que encajar en el arma, o null. Como [Encaje.siguiente] con las demás piezas: no si la guía va a cambiar el arma por otra
     * de la mochila, a comprarla o a preparar otra. Si la mejor de la mochila acaba de fallar ([evitar]), espera: no encaja otra en su lugar.
     */
    fun siguiente(e: Eleccion?, build: Build?, nivel: Int, mochila: List<EnMochila>, datos: DatosDelJuego, clase: String?, zeny: Long? = null,
                  reserva: Long = 0, refinoPosible: Boolean = true, evitar: (Int, Int) -> Boolean = { _, _ -> false }): Encaje.Plan? {
        if (e == null || build == null) return null
        val arma = vigente(e, mochila) ?: return null
        if (libres(arma, datos) <= 0 || Encaje.definitiva(build, nivel, RanuraDeBuild.ARMA) != arma.itemId) return null
        val carta = enMano(e, mochila).firstOrNull()?.takeIf { !evitar(it.itemId, arma.indice) } ?: return null
        val cambia = EquipoDeBuild.revisar(build, nivel, clase, mochila, datos, zeny, reserva, refinoPosible)?.lineas.orEmpty().any { l ->
            (l.estado == EquipoDeBuild.Estado.EN_MOCHILA || l.estado == EquipoDeBuild.Estado.PREPARAR || (l.estado == EquipoDeBuild.Estado.COMPRAR && !l.vacia)) &&
                (l.ponerEn.takeIf { it != 0 } ?: datos.objeto(l.objeto)?.equipo?.donde ?: 0) and 2 != 0
        }
        if (cambia) return null
        val sube = e.sirven.first { it.carta == carta.itemId }.sube
        val texto = "${datos.objeto(carta.itemId)?.nombre ?: "carta ${carta.itemId}"} en ${EquipoDeBuild.nombreConRanuras(datos.objeto(arma.itemId), arma.itemId)}" +
            (if (arma.refino > 0) " +${arma.refino}" else "") + " (+${Math.round(sube)} % de EXP por hora en sus mapas)"
        return Encaje.Plan(carta.itemId, carta.indice, arma, RanuraDeBuild.ARMA, texto)
    }

    /** Las que guarda para el arma en vez de registrarlas en el álbum: las que va a encajar, una por encaje libre. */
    fun reservadas(e: Eleccion?, mochila: List<EnMochila>): Map<Int, Int> {
        if (e == null || vigente(e, mochila) == null) return emptyMap()
        val r = LinkedHashMap<Int, Int>()
        var faltan = e.libres
        for (o in enMano(e, mochila)) {
            val n = minOf(faltan, mochila.filter { it.itemId == o.itemId && !it.equipado }.sumOf { it.cantidad })
            if (n <= 0) break
            r[o.itemId] = n; faltan -= n
        }
        return r
    }

    /** Las que busca al farmear cartas: las que caen en sus mapas, si le queda un encaje sin carta en la mochila para él. */
    fun quiere(e: Eleccion?, mochila: List<EnMochila>): Set<Int> =
        if (e == null || vigente(e, mochila) == null || reservadas(e, mochila).values.sum() >= e.libres) emptySet() else e.buscar
}
