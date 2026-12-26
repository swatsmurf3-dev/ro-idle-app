package roidle.nucleo

/**
 * Con qué reglas refina la forja a un personaje (v1.383): qué piezas, en qué orden, hasta dónde y con qué reserva de zeny, en un solo lugar. Con ellas se
 * decide si vale la pena ir y por dónde ([salida]), qué traer de la Kafra ([quiere]) y qué hacer en cada parada del viaje ([ViajeALaForja]).
 *
 * Angel: «que no vaya cuando tenga exactamente las cantidades para hacerlo 1 vez… Agrega una opción para yo poner cuántos minerales mínimo se ocupan para
 * ir». Antes iba con 2 minerales (un intento) o con 5 brutos.
 */
class ReglasDeForja(
    val datos: DatosDelJuego,
    /** La mochila con la que se hicieron: de ella sale qué objeto es cada pieza de [preparar]. */
    mochila: List<EnMochila>,
    /** Apoyo puro: con el mismo refino, su arma no va primero. */
    private val apoyo: Boolean = false,
    /** Las de la mochila que se refinan antes de ponérselas (índice → hasta qué refino; [EquipoDeBuild.preparacion]). */
    preparar: Map<Int, Int> = emptyMap(),
    /** Las ranuras cuya pieza puesta se va a cambiar: esa no se refina. */
    private val reemplazar: Long = 0L,
    /** Hasta qué refino se lleva cada pieza. */
    private val limite: (EnMochila) -> Int = { Int.MAX_VALUE },
    /** El refino arriesgado, primero en estas ([EquipoDeBuild.refinoPrimero]); null = todo por igual. */
    private val primero: ((Int, Long) -> Boolean)? = null,
    /** Lo que el refino no toca con ese saldo de zeny. */
    val reserva: (Long) -> Long = { 0L },
    /** Los pasos que ahora no se intentan (los que la forja no dejó hacer hace poco). */
    private val evitar: (PlanDeRefino.Paso) -> Boolean = { false },
) {
    /** Índice → (objeto, refino): si en ese índice ya hay otra cosa (se vendió, se guardó), no se toca. */
    private val porPreparar: Map<Int, Pair<Int, Int>> =
        preparar.mapNotNull { (i, hasta) -> mochila.firstOrNull { it.indice == i }?.let { i to (it.itemId to hasta) } }.toMap()

    private fun preparadas(mochila: List<EnMochila>): Map<Int, Int> =
        porPreparar.filter { (i, v) -> mochila.any { it.indice == i && it.itemId == v.first } }.mapValues { it.value.second }

    /** Todos los pasos de sus piezas, en el orden en que se hacen ([PlanDeRefino.evaluar]). */
    fun pasos(mochila: List<EnMochila>, zeny: Long): List<PlanDeRefino.Paso> =
        PlanDeRefino.evaluar(mochila, datos, zeny, reserva(zeny), apoyo, preparadas(mochila), reemplazar, limite, primero)

    /** Los materiales que usan sus piezas (los puros). */
    fun materiales(mochila: List<EnMochila>, zeny: Long): Set<Int> = pasos(mochila, zeny).map { it.paso.material }.toSet()

    /** Los que de verdad se pueden intentar: sin las piezas repetidas (la forja no sabría cuál es), las de [saltar] ni las de [evitar]. */
    fun utiles(mochila: List<EnMochila>, zeny: Long, saltar: Set<Int> = emptySet()): List<PlanDeRefino.Paso> =
        pasos(mochila, zeny).filter { it.indice !in saltar && !evitar(it) && !PlanDeRefino.repetida(it.indice, mochila) }

    /**
     * En la forja, tras cada intento: el siguiente paso de la misma [pieza] ([PlanDeRefino.siguiente]); null si hay que parar ahí. No para por otra pieza
     * que ahora no se puede refinar ([saltar], repetida o de las de [evitar]).
     */
    fun siguiente(pieza: EnMochila, ranura: Long, mochila: List<EnMochila>, zeny: Long, saltar: Set<Int> = emptySet()): PlanDeRefino.Paso? =
        PlanDeRefino.siguiente(pieza, ranura, mochila, datos, zeny, reserva(zeny), apoyo, preparadas(mochila), reemplazar, limite, primero) { q ->
            q.indice in saltar || evitar(q) || PlanDeRefino.repetida(q.indice, mochila)
        }?.takeUnless(evitar)

    /** Los intentos que haría y los minerales que gastaría (material → cuántos). */
    data class Simulado(val intentos: Int, val gasto: Map<Int, Int>)

    /**
     * Los intentos que alcanzan con esa mochila y ese zeny, hasta [hasta]: los pasos seguros suben la pieza; los arriesgados se cuentan como que la dejan
     * igual (así se ve cuántos se pagan, no cuántos salen). Con [conBrutos], después de purificar.
     */
    fun simular(mochila: List<EnMochila>, zeny: Long, hasta: Int, conBrutos: Boolean): Simulado {
        var m = if (conBrutos) purificada(mochila) else mochila
        var z = zeny
        var n = 0
        val gasto = LinkedHashMap<Int, Int>()
        while (n < hasta) {
            val p = utiles(m, z).firstOrNull { it.estado == PlanDeRefino.Estado.LISTO } ?: break
            n++; z -= p.paso.zeny
            gasto[p.paso.material] = (gasto[p.paso.material] ?: 0) + p.paso.porIntento
            m = gastar(m, p.paso.material, p.paso.porIntento)
            if (PlanDeRefino.chance(p) >= 100.0) m = m.map { if (it.indice == p.indice) it.copy(refino = p.paso.a) else it }
        }
        return Simulado(n, gasto)
    }

    /** La mochila después de pasar por el NPC Purificar Mineral. */
    private fun purificada(mochila: List<EnMochila>): List<EnMochila> {
        var m = mochila
        datos.refino?.brutos.orEmpty().forEach { (puro, bruto) ->
            val n = PlanDeRefino.cantidad(m, bruto) / PlanDeRefino.PROPORCION
            if (n > 0) m = quitar(m, bruto, n * PlanDeRefino.PROPORCION) + EnMochila(INDICE_NUEVO, puro, 3, n, 0L, 0)
        }
        return m
    }

    /** La forja gasta primero el mineral «de la Cuenta». */
    private fun gastar(mochila: List<EnMochila>, material: Int, cuantos: Int): List<EnMochila> {
        val cuenta = PlanDeRefino.deLaCuenta(material) ?: return quitar(mochila, material, cuantos)
        val deCuenta = minOf(cuantos, PlanDeRefino.cantidad(mochila, cuenta))
        return quitar(quitar(mochila, cuenta, deCuenta), material, cuantos - deCuenta)
    }

    private fun quitar(mochila: List<EnMochila>, id: Int, cuantos: Int): List<EnMochila> {
        var faltan = cuantos
        return mochila.mapNotNull { o ->
            if (faltan <= 0 || o.itemId != id || o.equipado) o
            else {
                val n = minOf(faltan, o.cantidad); faltan -= n
                if (o.cantidad > n) o.copy(cantidad = o.cantidad - n) else null
            }
        }
    }

    /** Si va a la forja. */
    data class Decision(
        /** Los minerales que cuentan (material → cuántos; 5 brutos son 1). */
        val lleva: Map<Int, Int>,
        /** Los que hay, con los que quedan en su almacén. */
        val hay: Int,
        /** Los intentos que paga, contados hasta [BASTANTES]. */
        val intentos: Int,
        /** Por qué todavía no va, en palabras; null = va. */
        val porque: String?,
        /** Lo que le falta son minerales (los puede tener en su almacén), no zeny. */
        val faltanMinerales: Boolean = false,
    ) { val minerales: Int get() = lleva.values.sum() }

    /**
     * ¿Vale la pena ir a la forja con esta [mochila]? null si no hay ninguna pieza que refinar. Va cuando:
     * - lleva al menos [minimo] minerales de los que usan sus piezas, sumados (los puros, los de la cuenta y, con [conBrutos], 1 por cada 5 brutos); los de
     *   una pieza cuyo paso no puede pagar no cuentan. Al salir de la Kafra cuentan también los que quedan en su [almacen]: si no le caben todos, va con
     *   [CARGA_DE_UN_VIAJE] o más (con un mínimo que no puede cargar no iría nunca);
     * - y el zeny, sin tocar la reserva, paga los intentos de ese mínimo (2 minerales por intento; como mucho [BASTANTES], y no más de los que alcanzan
     *   con lo que lleva): con 40 minerales y zeny para uno solo, el viaje también sería de una vez.
     */
    fun decidir(mochila: List<EnMochila>, zeny: Long, minimo: Int, conBrutos: Boolean, almacen: List<EnMochila> = emptyList()): Decision? {
        val pasos = utiles(mochila, zeny)
        if (pasos.isEmpty()) return null
        val materiales = pasos.map { it.paso.material }.toSet()
        val paga = pasos.filter { it.estado != PlanDeRefino.Estado.FALTA_ZENY }.map { it.paso.material }.toSet()
        fun cuenta(donde: List<EnMochila>, cuales: Set<Int>) = cuales.associateWith { PlanDeRefino.minerales(donde, it, datos, conBrutos) }.filterValues { it > 0 }
        val lleva = cuenta(mochila, paga)
        val hay = cuenta(mochila + delAlmacen(almacen), paga).values.sum()
        if (hay < minimo || lleva.values.sum() < minOf(minimo, CARGA_DE_UN_VIAJE)) {
            val tiene = cuenta(mochila, materiales).values.sum()
            val cuales = enLaMochila(mochila, materiales, conBrutos)
            return if (tiene >= minimo) Decision(lleva, hay, 0, "lleva $cuales, pero el zeny no le alcanza sin tocar su reserva")
                else Decision(lleva, hay, 0, "espera a juntar $minimo minerales para ir a la forja: " +
                    (if (cuales.isBlank()) "no lleva ninguno" else "lleva $tiene ($cuales)") + brutosQueEsperan(mochila, materiales, conBrutos), faltanMinerales = true)
        }
        val pide = minOf(BASTANTES, (minimo + 1) / 2).coerceAtLeast(1)
        val posibles = simular(mochila, SIN_LIMITE, pide, conBrutos).intentos
        val intentos = simular(mochila, zeny, pide, conBrutos).intentos
        if (posibles == 0) return Decision(lleva, hay, 0, "lleva ${enLaMochila(mochila, lleva.keys, conBrutos)}: de ninguno le alcanza para un intento", faltanMinerales = true)
        if (intentos < posibles) return Decision(lleva, hay, intentos, "lleva ${enLaMochila(mochila, lleva.keys, conBrutos)}, pero el zeny sin tocar su reserva " +
            "le alcanza para $intentos intento${if (intentos == 1) "" else "s"} y espera a $posibles")
        return Decision(lleva, hay, intentos, null)
    }

    /** «2 Elunium, 1 Elunium de la Cuenta, 10 Elunium Bruto»: lo que lleva de esos [materiales], como se ve en la mochila. */
    fun enLaMochila(mochila: List<EnMochila>, materiales: Set<Int>, conBrutos: Boolean = true): String = materiales.sorted().flatMap { m ->
        listOfNotNull(m, PlanDeRefino.deLaCuenta(m), datos.refino?.brutos?.get(m)?.takeIf { conBrutos })
    }.mapNotNull { id -> PlanDeRefino.cantidad(mochila, id).takeIf { it > 0 }?.let { "$it ${nombre(id)}" } }.joinToString(", ")

    /** Los brutos que no cuentan porque la última purificación no salió. */
    private fun brutosQueEsperan(mochila: List<EnMochila>, materiales: Set<Int>, conBrutos: Boolean): String {
        if (conBrutos) return ""
        val l = materiales.sorted().mapNotNull { m -> datos.refino?.brutos?.get(m) }
            .mapNotNull { id -> PlanDeRefino.cantidad(mochila, id).takeIf { it >= PlanDeRefino.PROPORCION }?.let { "$it ${nombre(id)}" } }
        return if (l.isEmpty()) "" else "; ${l.joinToString(", ")} sin contar (la última purificación no salió)"
    }

    private fun nombre(id: Int) = datos.objeto(id)?.nombre ?: "#$id"

    /**
     * Cuántos puros de cada material conviene tener al salir de la Kafra para seguir a la forja en el mismo viaje, con lo que hay en la [mochila] y en el
     * [armazem]: los que gastaría, hasta [INTENTOS_CON_KAFRA] intentos, y al menos el [minimo] (si no, no iría). Vacío si ni con las dos cosas iría a la
     * forja: esos minerales esperan en el almacén, no en la mochila.
     */
    fun quiere(mochila: List<EnMochila>, armazem: List<EnMochila>, zeny: Long, minimo: Int, conBrutos: Boolean): Map<Int, Int> {
        val juntos = mochila + delAlmacen(armazem)
        if (decidir(juntos, zeny, minimo, conBrutos)?.porque != null) return emptyMap()
        val sim = simular(juntos, zeny, INTENTOS_CON_KAFRA, conBrutos)
        val quiere = LinkedHashMap(sim.gasto)
        var falta = minimo - quiere.values.sum()
        for (m in sim.gasto.keys) {
            if (falta <= 0) break
            val mas = minOf(falta, (PlanDeRefino.minerales(juntos, m, datos, conBrutos) - quiere.getValue(m)).coerceAtLeast(0))
            quiere[m] = quiere.getValue(m) + mas; falta -= mas
        }
        return quiere
    }

    /** Lo del [armazem] que sirve en la forja: los puros comunes y los brutos (los de la cuenta no entran al almacén). */
    private fun delAlmacen(armazem: List<EnMochila>): List<EnMochila> {
        val brutos = datos.refino?.brutos.orEmpty()
        val sirven = PlanDeRefino.protegidos.filter { it < 9_000_000 }.toSet() + brutos.keys + brutos.values
        return armazem.filter { it.itemId in sirven && it.cantidad > 0 }.map { it.copy(indice = INDICE_NUEVO, puesto = 0L) }
    }

    /**
     * La [mochila] y el [armazem] como quedarían al salir de la Kafra con lo que pide el viaje ([quiere]), sin pasar de [pesoLibre]: con ellos se decide
     * si vale la pena pasar por ahí antes de la forja.
     */
    fun trasLaKafra(mochila: List<EnMochila>, armazem: List<EnMochila>, zeny: Long, minimo: Int, pesoLibre: Long, conBrutos: Boolean): Pair<List<EnMochila>, List<EnMochila>> {
        val quiere = quiere(mochila, armazem, zeny, minimo, conBrutos)
        if (quiere.isEmpty()) return mochila to armazem
        val saca = RefinoDelArmazem.retirar(mochila, armazem, quiere.keys, datos, pesoLibre, quiere, conBrutos).toMap()
        return mochila + armazem.mapNotNull { o -> saca[o.indice]?.let { o.copy(indice = INDICE_NUEVO, cantidad = it, puesto = 0L) } } to
            armazem.map { o -> o.copy(cantidad = o.cantidad - (saca[o.indice] ?: 0)) }.filter { it.cantidad > 0 }
    }

    /** Cómo sale a la forja con lo de ahora. */
    data class Salida(
        /** Pasa antes por la Kafra, que está al lado, por los minerales que guarda en su almacén. */
        val porKafra: Boolean,
        /** La mochila con la que llega a la forja. */
        val mochila: List<EnMochila>,
        val decision: Decision,
        /** Por qué todavía no va, en palabras; null = va. */
        val porque: String?,
    )

    /**
     * Si va a la forja, y por dónde (null = ninguna pieza que refinar): con lo de la [mochila] ([decidir]) o, si así llega al mínimo o hace más intentos,
     * pasando antes por la Kafra. [guardado]: lo que había en su almacén la última vez; [pesoLibre]: lo que le cabe después de guardar; [sinKafra]: por
     * qué ahora no puede pasar por ella (null = puede).
     */
    fun salida(mochila: List<EnMochila>, zeny: Long, minimo: Int, conBrutos: Boolean, guardado: List<EnMochila> = emptyList(), pesoLibre: Long = 0L,
               sinKafra: String? = null): Salida? {
        val directo = decidir(mochila, zeny, minimo, conBrutos) ?: return null
        val enElAlmacen = enLaMochila(guardado, utiles(mochila, zeny).map { it.paso.material }.toSet(), conBrutos)
        fun intentos(m: List<EnMochila>) = simular(m, zeny, INTENTOS_CON_KAFRA, conBrutos).intentos
        fun conLaKafra(peso: Long): Salida? {
            val (m, queda) = trasLaKafra(mochila, guardado, zeny, minimo, peso, conBrutos)
            val d = decidir(m, zeny, minimo, conBrutos, queda)?.takeIf { it.porque == null } ?: return null
            return Salida(true, m, d, null).takeIf { directo.porque != null || intentos(m) > intentos(mochila) }
        }
        val kafra = if (enElAlmacen.isBlank()) null else conLaKafra(pesoLibre)
        if (kafra != null && sinKafra == null) return kafra
        if (directo.porque == null || !directo.faltanMinerales || enElAlmacen.isBlank()) return Salida(false, mochila, directo, directo.porque)
        val frena = when {
            kafra != null -> sinKafra
            conLaKafra(Long.MAX_VALUE) != null -> "no le caben con lo que lleva"
            else -> null
        }
        return Salida(false, mochila, directo, "${directo.porque}; en el almacén hay $enElAlmacen" + (frena?.let { ", pero $it" } ?: ""))
    }

    companion object {
        /** Con cuántos intentos pagados el viaje ya no es «de una vez», aunque el mínimo pida más minerales. */
        const val BASTANTES = 5
        /** Para cuántos intentos trae minerales de la Kafra, si tu mínimo no pide más. */
        const val INTENTOS_CON_KAFRA = 20
        /** Con cuántos minerales de los que guarda en la Kafra ya vale el viaje, si con lo que lleva no le caben los del mínimo. */
        const val CARGA_DE_UN_VIAJE = 20
        /** El índice de lo que todavía no está en la mochila (lo purificado, lo de la Kafra): nunca es de una pieza. */
        private const val INDICE_NUEVO = -1
        /** Un saldo con el que el zeny no limita. */
        private const val SIN_LIMITE = 4_000_000_000_000L
    }
}

/**
 * Un viaje entero a la forja (v1.383), sin volver al mapa entre una cosa y otra: si pasa por la Kafra, primero ella (la visita la lleva la sesión); después
 * purifica una vez, si lleva brutos de lo que usa, y refina pieza tras pieza, en el orden de siempre, hasta que no le alcancen los minerales o el zeny.
 * Antes purificar era un viaje y refinar otro, y cada visita era de una sola pieza: con dos piezas iguales de refino hacía un intento, volvía al mapa y a
 * los 10 min iba por la otra. Aquí solo se decide; los mandados los lleva la [Sesion].
 */
class ViajeALaForja(
    val reglas: ReglasDeForja,
    /** El mínimo de minerales para ir: se mira otra vez al llegar (en la Kafra puede haber menos de lo que se vio la última vez). */
    val minimo: Int,
    /** ¿Puede purificar en este viaje? ([EsperaDePurificacion]) */
    val purifica: Boolean = true,
    /** Dónde está el NPC Refino en la plaza de Prontera (el de purificar está al lado). */
    val refinador: Pair<Int, Int> = 163 to 193,
    /** Va a la Kafra por otra cosa (la mochila pesada) y a la forja solo si le alcanza: si no, no dice nada. */
    private val dePaso: Boolean = false,
) {
    sealed class Que {
        object Purificar : Que()
        data class Refinar(val paso: PlanDeRefino.Paso) : Que()
        /** Se terminó: a cazar. */
        data class Volver(val motivo: String) : Que()
    }

    /** Los intentos del viaje y cuántos subieron la pieza. */
    var intentos = 0
        private set
    var logrados = 0
        private set
    /** Si purificó: null = todavía no se intentó en este viaje. */
    var purifico: Boolean? = null
        private set
    /** Los pasos (objeto, de qué refino) que la forja no dejó ni intentar: la app espera un rato antes de volver por ellos. */
    val sinIntentar = LinkedHashSet<Pair<Int, Int>>()
    var terminado = false
        private set
    var motivo = ""
        private set

    private val piezas = LinkedHashSet<Int>()
    private val saltadas = HashSet<Int>()
    /** Las que la forja dijo que estaban a otro refino: con la mochila corregida se intentan una vez más. */
    private val corregidas = HashSet<Int>()
    private var empezo = -1L
    private var sinAbrir = 0
    private var sinPonerse = false

    /** En la Kafra, con el [almacen] abierto: cuántos puros de cada material conviene llevar ([ReglasDeForja.quiere]). */
    fun quiere(mochila: List<EnMochila>, almacen: List<EnMochila>, zeny: Long): Map<Int, Int> = reglas.quiere(mochila, almacen, zeny, minimo, purifica)

    /** Lo que toca ahora, con la [mochila] y el [zeny] de este momento. [almacen]: al salir de la Kafra, lo que queda en él. */
    fun siguiente(mochila: List<EnMochila>, zeny: Long, ahora: Long, almacen: List<EnMochila> = emptyList()): Que {
        if (empezo < 0) {
            val d = reglas.decidir(mochila, zeny, minimo, purifica, almacen) ?: return Que.Volver("no hay ninguna pieza que refinar")
            d.porque?.let { return Que.Volver(it) }
            empezo = ahora
        }
        if (sinPonerse) return Que.Volver("no pudo volver a ponerse la pieza")
        if (sinAbrir >= VECES_SIN_ABRIR) { sinLlegar(mochila, zeny); return Que.Volver("la forja no se abrió") }
        if (ahora - empezo >= TIEMPO_MAX_MS) return Que.Volver("lleva ${TIEMPO_MAX_MS / 60_000} min en la forja y lo demás queda para el próximo viaje")
        if (intentos >= INTENTOS_MAX) return Que.Volver("lo demás queda para el próximo viaje")
        val pasos = reglas.utiles(mochila, zeny, saltadas)
        if (purifica && purifico == null && pasos.any { it.brutos >= PlanDeRefino.PROPORCION }) return Que.Purificar
        pasos.firstOrNull { it.estado == PlanDeRefino.Estado.LISTO }?.let { return Que.Refinar(it) }
        return Que.Volver(when {
            pasos.isEmpty() -> "no queda ninguna pieza que refinar"
            pasos.any { it.estado == PlanDeRefino.Estado.FALTA_ZENY && it.puros >= it.paso.porIntento } -> "el zeny ya no alcanza sin tocar su reserva"
            pasos.any { it.estado == PlanDeRefino.Estado.PURIFICAR } -> "no pude purificar los minerales brutos"
            else -> "no quedan minerales para otro intento"
        })
    }

    /** En la forja, el siguiente paso de la misma pieza (la de [paso]); null = pasa a otra o termina. */
    fun siguienteDe(paso: PlanDeRefino.Paso, pieza: EnMochila, mochila: List<EnMochila>, zeny: Long): PlanDeRefino.Paso? =
        reglas.siguiente(pieza, paso.ranura, mochila, zeny, saltadas)

    /** Terminó la visita al refinador con una pieza. */
    fun termino(r: MandadoDeRefino) {
        intentos += r.intentos; logrados += r.subidos
        val pieza = r.actual.indice
        if (r.abrio) sinAbrir = 0 else sinAbrir++
        when {
            r.intentos > 0 -> piezas += pieza
            !r.abrio || (r.corregida && corregidas.add(pieza)) -> Unit
            else -> { saltadas += pieza; sinIntentar += r.actual.itemId to r.actual.paso.de }
        }
        if (r.sinPonerse) sinPonerse = true
    }

    fun termino(p: MandadoDePurificacion) { purifico = p.purifico }

    /** No llegó a la forja o no se abrió: con las demás piezas pasaría lo mismo, así que ninguna manda otro viaje hasta dentro de un rato. */
    fun sinLlegar(mochila: List<EnMochila>, zeny: Long) {
        reglas.utiles(mochila, zeny).filter { it.estado == PlanDeRefino.Estado.LISTO || it.estado == PlanDeRefino.Estado.PURIFICAR }
            .forEach { sinIntentar += it.itemId to it.paso.de }
    }

    fun terminar(motivo: String) { if (!terminado) { terminado = true; this.motivo = motivo } }

    /** «purifiqué e hice 7 intentos en 3 piezas (5 logrados) en un solo viaje; no quedan minerales para otro intento»; null si no hay nada que decir. */
    fun resumen(): String? {
        val hizo = listOfNotNull("purifiqué".takeIf { purifico == true },
            ("hice $intentos intento${if (intentos == 1) "" else "s"} en ${piezas.size} pieza${if (piezas.size == 1) "" else "s"} " +
                "($logrados logrado${if (logrados == 1) "" else "s"})").takeIf { intentos > 0 })
        if (hizo.isEmpty()) return motivo.takeUnless { dePaso || it.isBlank() }
        return hizo.joinToString(" e ") + " en un solo viaje; $motivo"
    }

    companion object {
        /** Lo que dura un viaje en la forja, como mucho: lo demás, en el siguiente. */
        const val TIEMPO_MAX_MS = 6 * 60_000L
        const val INTENTOS_MAX = 60
        /** Si la forja no se abre dos veces seguidas, no se insiste. */
        const val VECES_SIN_ABRIR = 2
    }
}
