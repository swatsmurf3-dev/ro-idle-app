package roidle.nucleo

/**
 * Los mapas que una búsqueda deja por un tiempo (v1.360): donde murió alguien o adonde no se llegó. La salida a farmear el equipo del grupo del
 * autopiloto los dejaba hasta que se cambiara el interruptor o se reiniciara la app: con una muerte en el único mapa donde cae una pieza, esa
 * pieza ya no se buscaba más (Angel: «dejan de conseguir el equipo tras cierto tiempo»). Ahora vuelven a contar a las [HORAS] horas, como los
 * que deja quien lleva lo suyo: para volver hace falta, igual, que la cuenta del riesgo lo dé por bueno.
 */
class MapasDejados(private val porMs: Long = HORAS * 60 * 60_000L) {
    private val hasta = HashMap<String, Long>()

    @Synchronized fun dejar(mapa: String, ahora: Long) { hasta[mapa] = ahora + porMs }

    /** Los que siguen dejados en [ahora]. */
    @Synchronized fun vigentes(ahora: Long): Set<String> {
        hasta.values.removeAll { it <= ahora }
        return hasta.keys.toSet()
    }

    @Synchronized fun olvidar() = hasta.clear()

    companion object {
        const val HORAS = 6L
    }
}
