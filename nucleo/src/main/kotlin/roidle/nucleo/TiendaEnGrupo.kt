package roidle.nucleo

/**
 * El viaje del grupo a la tienda en una salida «arriesgada» solo por las pociones (v1.255). Contra un mini jefe el grupo aguanta porque el
 * tanque se lleva los golpes y repone pociones a tiempo ([PlanDeFarmeo.Salida.gasto]); si él, o cualquiera del grupo del líder, necesita la
 * tienda, van todos a la misma y vuelven juntos: cada uno, al terminar de vender y comprar, espera junto al NPC a los que siguen comprando
 * ([MandadoDeTienda.esperarA]). Antes el tanque iba solo (cada ~10 min, unos 2,5 min) y los demás seguían cazando sin él en el mapa del mini
 * jefe; una muerte ahí termina la salida. Los que farmean solos en su zona ([PlanDeFarmeo.Modo.SOLO]) van por su cuenta, como antes.
 */
class TiendaEnGrupo {
    private val van = LinkedHashMap<String, () -> Boolean>()

    /** [quien] va en este viaje; [sigueComprando]: si todavía no terminó de vender y comprar ([Sesion.comprandoEnTienda]). */
    fun sumar(quien: String, sigueComprando: () -> Boolean) { van[quien] = sigueComprando }

    /** Los que van, en el orden en que salieron. */
    val quienes: List<String> get() = van.keys.toList()

    /** A quién espera [yo] para volver a cazar: el primero de los demás que sigue comprando (null = a nadie). */
    fun aQuienEspera(yo: String): String? = van.entries.firstOrNull { (q, sigue) -> !q.equals(yo, ignoreCase = true) && sigue() }?.key

    companion object {
        /** Lo más que se espera a los demás para volver, desde que se terminó de comprar (la compra entera tiene 90 s por paso). */
        const val ESPERA_MAX_MS = 90_000L

        /** Si con [salida] el grupo del líder va junto a la tienda: «arriesgada» solo por las pociones y con el líder en su mapa. */
        fun vanJuntos(salida: PlanDeFarmeo.Salida?, enElMapa: Boolean): Boolean = enElMapa && salida?.gasto != null

        /** Si [quien] caza con el líder en [salida]: los que farmean solos en su zona van a la tienda por su cuenta. */
        fun conElLider(salida: PlanDeFarmeo.Salida, quien: String): Boolean = salida.farmean.none { it.trim().equals(quien.trim(), ignoreCase = true) }

        /**
         * Lo que se anota al salir, con [porQue] si lo pidió otro del grupo: «Equipo: Redingo necesita tienda (le quedan 12 pociones); en la
         * salida arriesgada va todo el grupo a la tienda y vuelve junto (nadie se queda en Santuario de Odín (3) sin Redingo).»
         */
        fun texto(salida: PlanDeFarmeo.Salida, datos: DatosDelJuego, porQue: String? = null): String {
            val tanque = salida.gasto?.quien?.takeIf { it.isNotBlank() } ?: "el tanque"
            return "Equipo: " + (porQue?.let { "$it; " } ?: "") + "en la salida arriesgada va todo el grupo a la tienda y vuelve junto (nadie se " +
                "queda en ${datos.mapas[salida.mapa]?.nombre ?: salida.mapa} sin $tanque)."
        }
    }
}
