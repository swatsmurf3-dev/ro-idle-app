package roidle.nucleo

/**
 * Planificación local de refinamientos garantizados. No envía paquetes, no desequipa
 * ni gasta recursos. Cada alternativa se evalúa individualmente, no como un gasto acumulado.
 */
object PlanDeRefino {
    val protegidos = setOf(756, 757, 984, 985, 1010, 1011, 9000124, 9000125)
    private const val PROPORCION = 5
    /**
     * El Oridecon y el Elunium «de la Cuenta» (los del RO Shop) valen igual en la forja, y el servidor los gasta primero
     * (guía del refino del juego).
     */
    private val DE_LA_CUENTA = mapOf(984 to 9000124, 985 to 9000125)
    /** El material de la cuenta que reemplaza a [material] (null si no tiene). */
    fun deLaCuenta(material: Int): Int? = DE_LA_CUENTA[material]
    data class Purificacion(val oridecon: Int, val elunium: Int, val sobraOridecon: Int, val sobraElunium: Int) {
        fun texto(): String = "Dietrich: purificar todo gratis; +$oridecon Oridecon, +$elunium Elunium; sobran $sobraOridecon y $sobraElunium brutos"
    }
    enum class Estado { LISTO, PURIFICAR, FALTA_MATERIAL, FALTA_ZENY }
    data class Paso(val indice: Int, val itemId: Int, val ranura: Long, val paso: TablaDeRefino.Paso,
        val puros: Int, val brutos: Int, val brutoId: Int?, val estado: Estado) {
        fun texto(datos: DatosDelJuego): String {
            val nombre = datos.objeto(itemId)?.nombre ?: "#$itemId"
            val material = datos.objeto(paso.material)?.nombre ?: "#${paso.material}"
            val situacion = when (estado) {
                Estado.LISTO -> "material y presupuesto disponibles"
                Estado.PURIFICAR -> "primero Dietrich"
                Estado.FALTA_MATERIAL -> "faltan materiales"
                Estado.FALTA_ZENY -> "reserva de zeny protegida"
            }
            val chance = RefinoServidor.tasaVista(itemId, paso.de)?.let { it / 100.0 } ?: paso.chancePct
            val riesgo = if (chance >= 100.0) "100%" else "%.0f%%".format(chance) +
                (if (paso.bajaPct > 0) " (si falla, ${"%.0f".format(paso.bajaPct)}% de bajar un nivel)" else "")
            return "Refino $nombre +${paso.de} → +${paso.a}: ${paso.porIntento} × $material ($puros puros, $brutos brutos), ${paso.zeny} z · $riesgo · $situacion"
        }
    }
    private fun cantidad(mochila: List<EnMochila>, id: Int): Int =
        mochila.filter { it.itemId == id && !it.equipado }.sumOf { it.cantidad.coerceAtLeast(0) }
    /** Lo que hay para pagar un paso con [material]: el común más el de la cuenta. */
    private fun puros(mochila: List<EnMochila>, material: Int): Int =
        cantidad(mochila, material) + (deLaCuenta(material)?.let { cantidad(mochila, it) } ?: 0)

    /** Si alcanza el material para [necesita] (material → cantidad): el común, el de la cuenta y los brutos que Dietrich purifica. */
    fun alcanza(mochila: List<EnMochila>, necesita: Map<Int, Int>, datos: DatosDelJuego): Boolean {
        val brutos = datos.refino?.brutos ?: emptyMap()
        return necesita.all { (m, n) -> puros(mochila, m) + (brutos[m]?.let { cantidad(mochila, it) } ?: 0) / PROPORCION >= n }
    }

    fun purificar(mochila: List<EnMochila>): Purificacion? {
        val o = cantidad(mochila, 756)
        val e = cantidad(mochila, 757)
        if (o < PROPORCION && e < PROPORCION) return null
        return Purificacion(o / PROPORCION, e / PROPORCION, o % PROPORCION, e % PROPORCION)
    }

    /** Lo que se puede gastar en un paso: lo que sobra sobre la reserva, y nunca más de un cuarto del saldo (apoyo: 10 %, hasta 25 000). */
    private fun presupuesto(zeny: Long, reserva: Long, apoyo: Boolean): Long {
        val saldo = zeny.coerceAtLeast(0)
        return minOf((saldo - reserva.coerceAtLeast(0)).coerceAtLeast(0), if (apoyo) minOf(saldo / 10, 25_000L) else saldo / 4)
    }

    /** El siguiente paso garantizado de [pieza] si va en [ranura] (puesta o recién quitada para la forja); null si no hay. */
    private fun pasoDe(pieza: EnMochila, ranura: Long, mochila: List<EnMochila>, datos: DatosDelJuego, presupuesto: Long, apoyo: Boolean): Paso? {
        val tabla = datos.refino ?: return null
        if (pieza.cantidad != 1 || datos.armaEsReferencia(pieza.itemId)) return null
        val equipo = datos.objeto(pieza.itemId)?.equipo ?: return null
        if (equipo.grupo !in setOf("Armor", "Weapon") || equipo.donde.toLong() != ranura) return null
        if (apoyo && equipo.grupo == "Weapon") return null
        val p = tabla.siguiente(equipo, pieza.refino) ?: return null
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

    fun evaluar(mochila: List<EnMochila>, datos: DatosDelJuego, zeny: Long, reserva: Long, apoyo: Boolean): List<Paso> {
        val tope = presupuesto(zeny, reserva, apoyo)
        return mochila.mapNotNull { pieza -> if (!pieza.equipado) null else pasoDe(pieza, pieza.puesto, mochila, datos, tope, apoyo) }
            // Primero lo que se puede hacer, después lo más probable (los pasos seguros antes que los arriesgados) y el arma.
            .sortedWith(compareBy<Paso>({ it.estado.ordinal }, { -(RefinoServidor.tasaVista(it.itemId, it.paso.de)?.div(100.0) ?: it.paso.chancePct) },
                { if (!apoyo && it.ranura and 2L != 0L) 0 else 1 }, { it.paso.zeny }, { it.indice }))
    }

    /**
     * En la forja, tras cada intento (logrado o no): el siguiente paso de la misma pieza (quitada, va en [ranura]) si
     * alcanzan el material y el zeny que quedan; null si hay que parar ahí.
     */
    fun siguiente(pieza: EnMochila, ranura: Long, mochila: List<EnMochila>, datos: DatosDelJuego, zeny: Long, reserva: Long, apoyo: Boolean): Paso? =
        pasoDe(pieza, ranura, mochila, datos, presupuesto(zeny, reserva, apoyo), apoyo)?.takeIf { it.estado == Estado.LISTO }
}
