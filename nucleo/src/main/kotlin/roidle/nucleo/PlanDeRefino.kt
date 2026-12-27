package roidle.nucleo

/**
 * Planificación local del refino: todo lo puesto hasta +10, por igual (lo pidió el usuario: «todo a +10 es el objetivo»).
 * No envía paquetes, no desequipa ni gasta recursos. Cada paso se evalúa individualmente, no como un gasto acumulado.
 */
object PlanDeRefino {
    val protegidos = setOf(756, 757, 984, 985, 1010, 1011, 9000124, 9000125)
    /** Cuántos minerales brutos hacen uno puro en el NPC Purificar Mineral. */
    const val PROPORCION = 5
    /**
     * El Oridecon y el Elunium «de la Cuenta» (los del RO Shop) valen igual en la forja, y el servidor los gasta primero
     * (guía del refino del juego).
     */
    private val DE_LA_CUENTA = mapOf(984 to 9000124, 985 to 9000125)
    /** El material de la cuenta que reemplaza a [material] (null si no tiene). */
    fun deLaCuenta(material: Int): Int? = DE_LA_CUENTA[material]
    data class Purificacion(val oridecon: Int, val elunium: Int, val sobraOridecon: Int, val sobraElunium: Int) {
        fun texto(): String = "Purificar Mineral: purificar todo gratis; +$oridecon Oridecon, +$elunium Elunium; sobran $sobraOridecon y $sobraElunium brutos"
    }
    enum class Estado { LISTO, PURIFICAR, FALTA_MATERIAL, FALTA_ZENY }
    data class Paso(val indice: Int, val itemId: Int, val ranura: Long, val paso: TablaDeRefino.Paso,
        val puros: Int, val brutos: Int, val brutoId: Int?, val estado: Estado) {
        fun texto(datos: DatosDelJuego): String {
            val nombre = datos.objeto(itemId)?.nombre ?: "#$itemId"
            val material = datos.objeto(paso.material)?.nombre ?: "#${paso.material}"
            val situacion = when (estado) {
                Estado.LISTO -> "material y presupuesto disponibles"
                Estado.PURIFICAR -> "primero el NPC Purificar Mineral"
                Estado.FALTA_MATERIAL -> "faltan materiales"
                Estado.FALTA_ZENY -> "reserva de zeny protegida"
            }
            val chance = RefinoServidor.tasaVista(itemId, paso.de)?.let { it / 100.0 } ?: paso.chancePct
            val riesgo = if (chance >= 100.0) "100%" else "%.0f%%".format(chance) +
                (if (paso.bajaPct > 0) " (si falla, ${"%.0f".format(paso.bajaPct)}% de bajar un nivel)" else "")
            val enMochila = if (ranura == 0L) " (en la mochila, antes de ponérsela)" else ""
            return "Refino $nombre +${paso.de} → +${paso.a}$enMochila: ${paso.porIntento} × $material ($puros puros, $brutos brutos), ${paso.zeny} z · $riesgo · $situacion"
        }
    }
    internal fun cantidad(mochila: List<EnMochila>, id: Int): Int =
        mochila.filter { it.itemId == id && !it.equipado }.sumOf { it.cantidad.coerceAtLeast(0) }
    /** Lo que hay para pagar un paso con [material]: el común más el de la cuenta. */
    internal fun puros(mochila: List<EnMochila>, material: Int): Int =
        cantidad(mochila, material) + (deLaCuenta(material)?.let { cantidad(mochila, it) } ?: 0)

    /**
     * Cuántos minerales de [material] lleva para la forja (v1.383): los puros, los de la cuenta y, con [conBrutos], 1 por cada 5 brutos (los que da
     * el NPC Purificar Mineral).
     */
    fun minerales(mochila: List<EnMochila>, material: Int, datos: DatosDelJuego, conBrutos: Boolean = true): Int =
        puros(mochila, material) + (if (conBrutos) datos.refino?.brutos?.get(material)?.let { cantidad(mochila, it) } ?: 0 else 0) / PROPORCION

    /** El mínimo de fábrica: con 10 de Elunium u Oridecon son 5 intentos. Se puede elegir entre 2 (uno solo, como antes) y 100 (los de un viaje entero). */
    const val MINIMO_DE_FABRICA = 10
    val MINIMOS = 2..100
    /**
     * El mínimo de minerales para ir a la forja que eligió el jugador (v1.383; lo pone la app, [ReglasDeForja.decidir]). El equipo que se compra o se
     * guarda para refinarlo cuenta con la forja solo si con lo que lleva va a ir ([alcanza]). Sin la app, 1: con lo justo.
     */
    @Volatile var minimoParaIr = 1

    /**
     * Si alcanza el material para [necesita] (material → cantidad): el común, el de la cuenta y los brutos que purifica el NPC Purificar Minério (antes,
     * Dietrich). Y si con eso va a la forja (v1.383, [minimoParaIr]): antes compraba una pieza para refinarla con 2 Elunium y ahora quedaría en la
     * mochila hasta juntar los demás. Con un mínimo mayor que lo que se deja en la mochila ([RefinoDelArmazem.DEJAR]), los demás esperan en el almacén.
     */
    fun alcanza(mochila: List<EnMochila>, necesita: Map<Int, Int>, datos: DatosDelJuego): Boolean =
        necesita.all { (m, n) -> minerales(mochila, m, datos) >= n } &&
            (necesita.isEmpty() || necesita.keys.sumOf { minerales(mochila, it, datos) } >= minOf(minimoParaIr, RefinoDelArmazem.DEJAR))

    /**
     * Si lleva otra igual a la pieza [indice] (mismo objeto, cartas y runas) y la forja no sabría cuál de las dos refinar si se reconecta a mitad. Las
     * runas también la distinguen (v1.189).
     */
    fun repetida(indice: Int, mochila: List<EnMochila>): Boolean {
        val p = mochila.firstOrNull { it.indice == indice } ?: return false
        return mochila.count { it.itemId == p.itemId && it.cartasPuestas == p.cartasPuestas && it.runas == p.runas } != 1
    }

    fun purificar(mochila: List<EnMochila>): Purificacion? {
        val o = cantidad(mochila, 756)
        val e = cantidad(mochila, 757)
        if (o < PROPORCION && e < PROPORCION) return null
        return Purificacion(o / PROPORCION, e / PROPORCION, o % PROPORCION, e % PROPORCION)
    }

    /**
     * Lo que se puede gastar en un paso: lo que sobra sobre la reserva, y nunca más de un cuarto del saldo. Igual para todos: el
     * objetivo es todo a +10 por igual (antes el de apoyo, el 10 % y hasta 25 000).
     */
    private fun presupuesto(zeny: Long, reserva: Long): Long {
        val saldo = zeny.coerceAtLeast(0)
        return minOf((saldo - reserva.coerceAtLeast(0)).coerceAtLeast(0), saldo / 4)
    }

    /** La probabilidad del paso: la del servidor si ya la dio (su ficha manda sobre la guía), si no la de la guía. */
    internal fun chance(p: Paso): Double = RefinoServidor.tasaVista(p.itemId, p.paso.de)?.div(100.0) ?: p.paso.chancePct
    /** Seguro: 100 % (por la del servidor si ya la dio). */
    private fun seguro(p: Paso): Boolean = chance(p) >= 100.0

    /**
     * El siguiente paso de [pieza] si va en [ranura] (puesta o recién quitada para la forja; 0 = la que se prepara en la mochila antes
     * de ponérsela); null si no hay. Toda pieza puesta que se refina, hasta +10: también el arma del de apoyo (antes no; el objetivo
     * es todo a +10 por igual).
     */
    private fun pasoDe(pieza: EnMochila, ranura: Long, mochila: List<EnMochila>, datos: DatosDelJuego, presupuesto: Long): Paso? {
        val tabla = datos.refino ?: return null
        if (pieza.cantidad != 1 || datos.armaEsReferencia(pieza.itemId)) return null
        val equipo = datos.objeto(pieza.itemId)?.equipo ?: return null
        // La daga de la mano izquierda va en el lugar del escudo (v1.385; [DosArmas]): la forja se la quita y se la vuelve a poner ahí.
        val enSuLugar = ranura == 0L || equipo.donde.toLong() == ranura || (ranura == DosArmas.IZQUIERDA.toLong() && DosArmas.cabe(equipo))
        if (equipo.grupo !in setOf("Armor", "Weapon") || !enSuLugar) return null
        // Con lo que cobra de verdad el servidor si ya lo dijo (v1.200).
        val p = tabla.siguiente(equipo, pieza.refino)?.let { RefinoServidor.conCostoVisto(pieza.itemId, it) } ?: return null
        // Por encima del nivel seguro también (Angel: «no destruye, solo puede bajar de nivel»), hasta el tope del juego.
        // La probabilidad que vale es la del servidor si ya la dio (su ficha manda sobre la guía); nunca 0 %.
        if (p.zeny < 0 || p.porIntento <= 0) return null
        if ((RefinoServidor.tasaVista(pieza.itemId, pieza.refino) ?: 1) <= 0 || p.chancePct <= 0.0) return null
        val brutoId = tabla.brutos[p.material]
        val puros = puros(mochila, p.material)
        val brutos = brutoId?.let { cantidad(mochila, it) } ?: 0
        val estado = when {
            p.zeny > presupuesto -> Estado.FALTA_ZENY
            puros >= p.porIntento -> Estado.LISTO
            puros.toLong() + brutos / PROPORCION >= p.porIntento -> Estado.PURIFICAR
            else -> Estado.FALTA_MATERIAL
        }
        return Paso(pieza.indice, pieza.itemId, ranura, p, puros, brutos, brutoId, estado)
    }

    /**
     * Los pasos de todo lo puesto, en el orden en que se hacen: todo a +10. Primero lo que se puede hacer; de eso, los pasos seguros
     * (100 %) antes que los arriesgados; de los arriesgados, con [primero] (v1.233), los del arma y lo definitivo antes que los de lo que
     * se va a cambiar; y entre ellos, la pieza de menor refino primero (antes, la de más probabilidad: una pieza podía llevarse todos los
     * intentos mientras otra se quedaba atrás). Con igual refino, el arma primero para el que pega ([apoyo] = false).
     */
    fun evaluar(mochila: List<EnMochila>, datos: DatosDelJuego, zeny: Long, reserva: Long, apoyo: Boolean,
                /** Las de la mochila que se preparan (índice → refino al que se llevan), con pasos seguros (v1.184). */
                preparar: Map<Int, Int> = emptyMap(),
                /** Las ranuras cuya pieza puesta se va a cambiar por una preparada: esa ya no se refina. */
                reemplazar: Long = 0L,
                /** Hasta qué refino se lleva cada pieza puesta (v1.201: el límite que eliges en su detalle; sin él, hasta el tope). */
                limite: (EnMochila) -> Int = { Int.MAX_VALUE },
                /**
                 * El refino arriesgado primero en estas (v1.233; [EquipoDeBuild.refinoPrimero]: el arma del que pega y lo definitivo de su
                 * build), por objeto y ranura. null = todo por igual, como antes.
                 */
                primero: ((Int, Long) -> Boolean)? = null): List<Paso> {
        val tope = presupuesto(zeny, reserva)
        val puestas = mochila.mapNotNull { pieza ->
            if (!pieza.equipado || (reemplazar != 0L && pieza.puesto and reemplazar != 0L) || pieza.refino >= limite(pieza)) null
            else pasoDe(pieza, pieza.puesto, mochila, datos, tope) }
        val enMochila = preparar.mapNotNull { (indice, hasta) ->
            mochila.firstOrNull { it.indice == indice && !it.equipado }?.takeIf { it.refino < hasta }
                ?.let { pasoDe(it, 0L, mochila, datos, tope) }?.takeIf { seguro(it) } }
        return (puestas + enMochila)
            .sortedWith(compareBy<Paso>({ it.estado.ordinal }, { if (seguro(it)) 0 else 1 }, { rango(it, primero) }, { it.paso.de }, { -chance(it) },
                { if (!apoyo && it.ranura and 2L != 0L) 0 else 1 }, { it.paso.zeny }, { it.indice }))
    }

    /**
     * El turno de un paso arriesgado (v1.233): 0 en el arma y lo definitivo ([primero]), 1 en lo que se va a cambiar. Los seguros, todos 0
     * (salen siempre y cuestan poco). Sin [primero], todo 0: todo por igual.
     */
    private fun rango(p: Paso, primero: ((Int, Long) -> Boolean)?): Int =
        if (primero == null || seguro(p) || primero(p.itemId, p.ranura)) 0 else 1

    /**
     * Un intento a mano (v1.201, «Intentar» en el detalle de la pieza): el siguiente nivel de la pieza puesta [indice], sin mirar el orden de
     * las demás ni el límite automático. El zeny: lo que sobra sobre [reserva], como mucho un cuarto del saldo (igual que la forja sola).
     */
    fun aMano(indice: Int, mochila: List<EnMochila>, datos: DatosDelJuego, zeny: Long, reserva: Long): Paso? {
        val pieza = mochila.firstOrNull { it.indice == indice && it.equipado } ?: return null
        return pasoDe(pieza, pieza.puesto, mochila, datos, presupuesto(zeny, reserva))
    }

    /**
     * En la forja, tras cada intento (logrado o no): el siguiente paso de la misma pieza (quitada, va en [ranura]) si alcanzan el
     * material y el zeny que quedan; null si hay que parar ahí. Por igual: un paso arriesgado no sigue si otra pieza puesta quedó
     * más abajo y tiene su paso listo (la siguiente visita empieza por ella); los seguros, sí (salen siempre).
     */
    fun siguiente(pieza: EnMochila, ranura: Long, mochila: List<EnMochila>, datos: DatosDelJuego, zeny: Long, reserva: Long, apoyo: Boolean,
                  preparar: Map<Int, Int> = emptyMap(), reemplazar: Long = 0L, limite: (EnMochila) -> Int = { Int.MAX_VALUE },
                  primero: ((Int, Long) -> Boolean)? = null,
                  /** Los pasos de otras piezas que ahora no se pueden hacer (v1.383): por ellos no se para. */
                  sinTurno: (Paso) -> Boolean = { false }): Paso? {
        // La que se prepara en la mochila: solo pasos seguros y hasta el refino que la hace superar a la puesta (después, puesta, sigue).
        if (ranura == 0L) {
            val hasta = preparar[pieza.indice] ?: return null
            if (pieza.refino >= hasta) return null
            return pasoDe(pieza, 0L, mochila, datos, presupuesto(zeny, reserva))?.takeIf { it.estado == Estado.LISTO && seguro(it) }
        }
        if (pieza.refino >= limite(pieza)) return null
        val p = pasoDe(pieza, ranura, mochila, datos, presupuesto(zeny, reserva))?.takeIf { it.estado == Estado.LISTO } ?: return null
        // Con [primero] (v1.233), tampoco si otra con más turno (el arma, lo definitivo) tiene su paso listo.
        val turno = rango(p, primero)
        if (!seguro(p) && evaluar(mochila, datos, zeny, reserva, apoyo, preparar, reemplazar, limite, primero).any { q ->
                val t = rango(q, primero)
                q.indice != pieza.indice && q.estado == Estado.LISTO && (t < turno || (t == turno && q.paso.de < p.paso.de)) && !sinTurno(q) }) return null
        return p
    }
}

/**
 * Las cartas que pierden su bono, o la mitad, al pasar de un refino la pieza que las lleva (v1.337; los scripts del motor del juego:
 * «if (getrefine()<6) { bonus bDef,2; bonus bMdef,5; }» es la Carta Cabra). La forja que refina sola se para antes: un paso arriesgado no
 * se paga para perder la carta. Si para esa pieza elegiste tú hasta dónde refinar, manda lo tuyo; y «Intentar» a mano no lo mira.
 */
object CartasQuePierden {
    /** Carta → el último refino con su bono entero. */
    private val HASTA = mapOf(
        // Sin nada desde +6: Cabra (DEF +2 y MDEF +5), Arclouze (DEF +2 y MDEF +3), Horca (MDEF +5), Kapha (MDEF +8) y Megalith (MDEF +7).
        4150 to 5, 4240 to 5, 4278 to 5, 4287 to 5, 4200 to 5,
        // La mitad desde +5: Acidus Dorado (HP y SP +8 %), Ácido azul (SP +80) y Kavach Icarus (FLEE +20).
        4378 to 4, 4379 to 4, 4351 to 4,
    )

    /** La carta de [pieza] que primero pierde y hasta qué refino la conserva entera; null si no lleva ninguna o ya la perdió. */
    fun de(pieza: EnMochila): Pair<Int, Int>? =
        pieza.cartasPuestas.mapNotNull { c -> HASTA[c]?.takeIf { it >= pieza.refino }?.let { c to it } }.minByOrNull { it.second }

    /** Hasta qué refino lleva sola la forja [pieza] por sus cartas; sin ninguna de estas, sin límite. */
    fun limite(pieza: EnMochila): Int = de(pieza)?.second ?: Int.MAX_VALUE

    /** «desde +6, la Carta Cabra pierde su bono»; null si no lleva ninguna de estas o ya la perdió. */
    fun aviso(pieza: EnMochila, datos: DatosDelJuego): String? = de(pieza)?.let { (carta, hasta) ->
        "desde +${hasta + 1}, la ${datos.objeto(carta)?.nombre ?: "carta $carta"} " + if (hasta == 4) "da la mitad o menos" else "pierde su bono"
    }
}

/**
 * Cuándo se vuelve a intentar purificar con el NPC Purificar Minério (Dietrich hasta el 07-dic; v1.181). Antes, una vez cada 24 h pasara lo que pasara: si la visita fallaba
 * (no llegó, no vio al NPC, el menú no salió), el refino que esperaba ese mineral quedaba un día entero sin hacerse (la Lanza +4
 * de KnightSkuner, toda la noche con 11 Oridecon brutos). Desde entonces, en 1 h; tras 3 intentos seguidos que no purificaron, en 24 h. v1.383: solo
 * espera el que falló; si el anterior purificó, purifica en el viaje siguiente.
 */
object EsperaDePurificacion {
    const val CORTA = 60 * 60_000L
    const val LARGA = 24 * 60 * 60_000L
    const val SEGUIDOS_PARA_LARGA = 3

    /** Cuánto esperar desde el último intento, según los [fallidos] seguidos que no purificaron. */
    fun espera(fallidos: Int): Long = if (fallidos <= 0) 0L else if (fallidos >= SEGUIDOS_PARA_LARGA) LARGA else CORTA

    /** ¿Puede purificar, si el último intento fue hace [desdeElUltimo] y van [fallidos] seguidos que no purificaron? */
    fun puede(desdeElUltimo: Long, fallidos: Int): Boolean = desdeElUltimo >= espera(fallidos)
}

/**
 * El historial de la forja de un personaje (v1.185): los últimos intentos (objeto, de qué nivel, a cuál, si salió), para el
 * diagnóstico. Se ve si el refino arriesgado gasta en subir y bajar.
 */
class HistorialDeForja(private val tope: Int = 30) {
    data class Intento(val en: Long, val itemId: Int, val de: Int, val a: Int, val logrado: Boolean)
    private val intentos = ArrayDeque<Intento>()

    @Synchronized fun anotar(en: Long, itemId: Int, de: Int, a: Int, logrado: Boolean) {
        intentos.addLast(Intento(en, itemId, de, a, logrado))
        while (intentos.size > tope) intentos.removeFirst()
    }

    @Synchronized fun todos(): List<Intento> = intentos.toList()

    /** «12 intentos: 10 logrados, 2 fallidos (bajó 1 nivel) · último: Botas +5 → +6» (vacío si no hubo). */
    @Synchronized fun resumen(nombre: (Int) -> String): String {
        if (intentos.isEmpty()) return ""
        val fallidos = intentos.filter { !it.logrado }
        val bajo = fallidos.sumOf { (it.de - it.a).coerceAtLeast(0) }
        val u = intentos.last()
        return "${intentos.size} intento${if (intentos.size > 1) "s" else ""}: ${intentos.size - fallidos.size} logrados, ${fallidos.size} fallidos" +
            (if (bajo > 0) " (bajó $bajo nivel${if (bajo > 1) "es" else ""})" else "") +
            " · último: ${nombre(u.itemId)} +${u.de} → +${u.a}${if (u.logrado) "" else " (falló)"}"
    }
}
