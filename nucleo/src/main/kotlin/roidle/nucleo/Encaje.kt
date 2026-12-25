package roidle.nucleo

/**
 * Encajar las cartas de la build (v1.185). La carta que la fase de la build pide para una ranura va en la pieza de la build que ya
 * lleva puesta ahí, solo si es la definitiva (la misma en esta fase y en todas las siguientes que piden esa ranura) y tiene un
 * encaje libre. Encajada no sale sola (wiki: solo el Removedor de Cartas, 100.000 zeny y falla la mitad de las veces): por eso nunca
 * en una pieza de paso. Lo que la build no pide no se encaja: lo registra el álbum.
 *
 * v1.224: en la armadura, los cascos, el escudo, la capa, el calzado y los accesorios, también en una alternativa de la build (las
 * Sandalias [1] para la Carta Eggyra, el Manteau [1] para la Raydric), si está en la lista de esta fase y de todas las siguientes que
 * piden esa ranura ([definitivas]) y la guía de la build se queda con ella ([EquipoDeBuild.revisar] no la cambia por otra). La guía
 * cuenta esa carta al comparar las piezas, así que con la carta encajada sigue eligiendo la misma. El arma y la munición, como antes:
 * solo la principal.
 */
object Encaje {
    /** Encajar [carta] (índice [cartaIndice] en la mochila) en [pieza], de la ranura [ranura]. [texto]: «Carta X en Y +4». */
    data class Plan(val carta: Int, val cartaIndice: Int, val pieza: EnMochila, val ranura: RanuraDeBuild, val texto: String)

    /** La fase de [nivel] y las siguientes (en orden). */
    private fun fases(build: Build, nivel: Int): List<EquipoDeFase> {
        val actual = build.equipoEn(nivel) ?: return emptyList()
        return listOf(actual) + build.equipoCompleto.filter { it.desde > actual.desde }.sortedBy { it.desde }
    }

    /** Las fases desde la de [nivel] que piden algo en la ranura [r]. */
    private fun conRanura(build: Build, nivel: Int, r: RanuraDeBuild) = fases(build, nivel).filter { f -> f.piezas.any { it.ranura == r } }

    /**
     * La pieza que la build ya no cambia en [r] desde [nivel]: la principal de esa ranura, si es la misma en esta fase y en todas las
     * siguientes que la piden (null si cambia o no hay). Solo la principal: una carta en una alternativa (o en el arma de paso) la
     * dejaría puesta para siempre (una pieza con cartas no se cambia).
     */
    fun definitiva(build: Build, nivel: Int, r: RanuraDeBuild): Int? {
        val principales = conRanura(build, nivel, r).map { f -> f.piezas.filter { it.ranura == r }.map { it.item }.toSet() }
        if (principales.isEmpty()) return null
        return principales.reduce { a, b -> a intersect b }.singleOrNull()
    }

    /**
     * Las piezas de [r] que la build no deja atrás desde [nivel] (v1.224): las que están en la lista de esta fase y en la de todas las
     * siguientes que piden esa ranura, sea la principal o una alternativa. Vacío si ninguna fase la pide.
     */
    fun definitivas(build: Build, nivel: Int, r: RanuraDeBuild): Set<Int> {
        val listas = conRanura(build, nivel, r).map { f -> f.piezas.filter { it.ranura == r }.flatMap { it.todas }.toSet() }
        if (listas.isEmpty()) return emptySet()
        return listas.reduce { a, b -> a intersect b }
    }

    /**
     * Cuántas de [carta] van en la pieza de [r] desde [nivel]: las que piden esta fase y todas las siguientes que piden esa ranura (la
     * menor cuenta). Si una fase siguiente pide otra carta en lugar de esta, 0: encajada no sale y la de después ya no cabría (la
     * Sobrepeliz de la odalisca lleva Condor del 25 al 45 y Raydric desde el 46).
     */
    fun cuantas(build: Build, nivel: Int, r: RanuraDeBuild, carta: Int): Int =
        conRanura(build, nivel, r).minOfOrNull { f -> f.cartas.count { it.ranura == r && it.item == carta } } ?: 0

    /**
     * Cuántas de cada carta guarda la build para encajar: las de su configuración final (la última fase que pide cada ranura), menos las
     * ya encajadas en lo puesto. Esas no se registran en el álbum (registrar gasta la carta); las de una fase de paso que después se
     * cambian, sí. [sinArma] (v1.342): sin las del arma, que elige el motor ([CartasDeArma.reservadas]).
     */
    fun reservadas(build: Build?, nivel: Int, mochila: List<EnMochila>, sinArma: Boolean = false): Map<Int, Int> {
        build ?: return emptyMap()
        val pide = HashMap<Int, Int>()
        for (r in RanuraDeBuild.values()) {
            if (sinArma && r == RanuraDeBuild.ARMA) continue
            val ultima = conRanura(build, nivel, r).lastOrNull() ?: continue
            ultima.cartas.filter { it.ranura == r }.groupingBy { it.item }.eachCount().forEach { (id, n) -> pide[id] = (pide[id] ?: 0) + n }
        }
        val puestas = mochila.filter { it.equipado }.flatMap { it.cartasPuestas }.groupingBy { it }.eachCount()
        return pide.mapValues { (id, n) -> n - (puestas[id] ?: 0) }.filterValues { it > 0 }
    }

    /**
     * La próxima carta que conviene encajar, o null. [evitar] (carta, índice de la pieza): se intentó hace poco y falló. Solo en una pieza
     * puesta con encaje libre, y solo tantas como pida la build de aquí en adelante ([cuantas]). Qué pieza: con [clase] (v1.224), una de
     * las [definitivas] que la guía de la build deja puesta (con [zeny], [reserva] y [refinoPosible], como la guía que la pone: si la va a
     * cambiar por otra de la mochila o a preparar otra para cambiarla, no se encaja); el arma y la munición, y sin [clase], solo la
     * principal ([definitiva]). Tampoco si la guía va a comprar otra mejor para esa ranura: con la duda, la carta espera.
     */
    fun siguiente(build: Build?, nivel: Int, mochila: List<EnMochila>, datos: DatosDelJuego, clase: String? = null, zeny: Long? = null,
                  reserva: Long = 0, refinoPosible: Boolean = true, evitar: (Int, Int) -> Boolean = { _, _ -> false }): Plan? {
        build ?: return null
        val fase = build.equipoEn(nivel) ?: return null
        // Lo que la guía cambiaría (solo si hace falta: casi siempre no hay carta que encajar).
        val cambios by lazy {
            EquipoDeBuild.revisar(build, nivel, clase, mochila, datos, zeny, reserva, refinoPosible)?.lineas.orEmpty()
                .filter { it.estado == EquipoDeBuild.Estado.EN_MOCHILA || it.estado == EquipoDeBuild.Estado.PREPARAR ||
                    (it.estado == EquipoDeBuild.Estado.COMPRAR && !it.vacia) }
                .fold(0L) { m, l -> m or (l.ponerEn.takeIf { it != 0 } ?: datos.objeto(l.objeto)?.equipo?.donde ?: 0).toLong() }
        }
        for (c in fase.cartas.distinctBy { it.item to it.ranura }) {
            val carta = mochila.firstOrNull { it.itemId == c.item && !it.equipado && it.cantidad > 0 } ?: continue
            val conGuia = clase != null && c.ranura != RanuraDeBuild.ARMA && c.ranura != RanuraDeBuild.MUNICION
            val validas = if (conGuia) definitivas(build, nivel, c.ranura) else setOfNotNull(definitiva(build, nivel, c.ranura))
            if (validas.isEmpty()) continue
            val pide = cuantas(build, nivel, c.ranura, c.item)
            if (pide <= 0) continue
            // Con cartas distintas para la misma ranura (los dos accesorios del Superaprendiz de magia: Siroma y Diablillo), cada una va en
            // un solo accesorio: se cuentan las puestas en los dos (v1.318). Antes, cada pieza por su lado: una segunda Siroma iba al otro y
            // la Diablillo ya no cabía. Con una sola carta para los dos («Carta Zerom en cada Cinturón»), una en cada pieza, como antes.
            if (fase.cartas.filter { it.ranura == c.ranura }.map { it.item }.distinct().size > 1 &&
                mochila.filter { it.equipado && it.puesto.toInt() and c.ranura.mascara != 0 }.sumOf { o -> o.cartasPuestas.count { it == c.item } } >= pide) continue
            val pieza = mochila.filter { o -> o.equipado && o.cantidad == 1 && o.puesto.toInt() and c.ranura.mascara != 0 && o.itemId in validas }
                .sortedBy { orden(fase, c.ranura, it.itemId) }
                .firstOrNull { o ->
                    val huecos = datos.objeto(o.itemId)?.equipo?.huecos ?: 0
                    o.cartasPuestas.size < huecos && o.cartasPuestas.count { it == c.item } < pide && !evitar(c.item, o.indice) &&
                        (!conGuia || cambios and o.puesto == 0L)
                } ?: continue
            val texto = "${datos.objeto(c.item)?.nombre ?: "carta ${c.item}"} en ${EquipoDeBuild.nombreConRanuras(datos.objeto(pieza.itemId), pieza.itemId)}" +
                (if (pieza.refino > 0) " +${pieza.refino}" else "")
            return Plan(c.item, carta.indice, pieza, c.ranura, texto)
        }
        return null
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
