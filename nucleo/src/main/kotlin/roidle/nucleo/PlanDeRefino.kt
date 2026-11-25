package roidle.nucleo

/**
 * Planificación local de refinamientos garantizados. No envía paquetes, no desequipa
 * ni gasta recursos. Cada alternativa se evalúa individualmente, no como un gasto acumulado.
 */
object PlanDeRefino {
    val protegidos = setOf(756, 757, 984, 985, 1010, 1011)
    private const val PROPORCION = 5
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
            return "Refino $nombre +${paso.de} → +${paso.a}: ${paso.porIntento} × $material ($puros puros, $brutos brutos), ${paso.zeny} z · 100% · $situacion"
        }
    }
    private fun cantidad(mochila: List<EnMochila>, id: Int): Int =
        mochila.filter { it.itemId == id && !it.equipado }.sumOf { it.cantidad.coerceAtLeast(0) }

    fun purificar(mochila: List<EnMochila>): Purificacion? {
        val o = cantidad(mochila, 756)
        val e = cantidad(mochila, 757)
        if (o < PROPORCION && e < PROPORCION) return null
        return Purificacion(o / PROPORCION, e / PROPORCION, o % PROPORCION, e % PROPORCION)
    }

    fun evaluar(mochila: List<EnMochila>, datos: DatosDelJuego, zeny: Long, reserva: Long, apoyo: Boolean): List<Paso> {
        val tabla = datos.refino ?: return emptyList()
        val saldo = zeny.coerceAtLeast(0)
        val presupuesto = minOf((saldo - reserva.coerceAtLeast(0)).coerceAtLeast(0),
            if (apoyo) minOf(saldo / 10, 25_000L) else saldo / 4)
        return mochila.mapNotNull { pieza ->
            if (!pieza.equipado || pieza.cantidad != 1 || datos.armaEsReferencia(pieza.itemId)) return@mapNotNull null
            val equipo = datos.objeto(pieza.itemId)?.equipo ?: return@mapNotNull null
            if (equipo.grupo !in setOf("Armor", "Weapon") || equipo.donde.toLong() != pieza.puesto) return@mapNotNull null
            if (apoyo && equipo.grupo == "Weapon") return@mapNotNull null
            val p = tabla.siguiente(equipo, pieza.refino) ?: return@mapNotNull null
            if (!p.esSeguro || p.chancePct != 100.0 || p.bajaPct != 0.0 || p.zeny < 0 || p.porIntento <= 0) return@mapNotNull null
            val brutoId = tabla.brutos[p.material]
            val puros = cantidad(mochila, p.material)
            val brutos = brutoId?.let { cantidad(mochila, it) } ?: 0
            val estado = when {
                p.zeny > presupuesto -> Estado.FALTA_ZENY
                puros >= p.porIntento -> Estado.LISTO
                puros.toLong() + brutos / PROPORCION >= p.porIntento -> Estado.PURIFICAR
                else -> Estado.FALTA_MATERIAL
            }
            Paso(pieza.indice, pieza.itemId, pieza.puesto, p, puros, brutos, brutoId, estado)
        }.sortedWith(compareBy<Paso>({ it.estado.ordinal }, { if (!apoyo && it.ranura and 2L != 0L) 0 else 1 },
            { it.paso.zeny }, { it.indice }))
    }
}
