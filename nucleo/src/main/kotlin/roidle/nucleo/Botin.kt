package roidle.nucleo

/**
 * Lo recogido en la sesión y cuánto vale vendido al NPC (precio de la wiki, ya con las reglas del
 * juego). No cuenta habilidades que suben el precio (Superfaturar del Mercador) ni lo que se usa.
 */
class Botin {
    // Lo escribe el hilo de las sesiones y lo lee la pantalla al repintar: todo con el candado (antes, recoger un objeto
    // nuevo mientras la pantalla lo recorría cerraba la app con ConcurrentModificationException).
    private val cantidades = LinkedHashMap<Int, Long>()

    @Synchronized fun agregar(itemId: Int, cantidad: Int) {
        cantidades[itemId] = (cantidades[itemId] ?: 0) + cantidad
    }

    @Synchronized fun vaciar() = cantidades.clear()

    /** Cuántos lleva recogidos de [ids] (v1.371: para ver si a quien tiene la recogida apagada le sigue llegando lo de los monstruos). */
    @Synchronized fun de(ids: Set<Int>): Long = cantidades.entries.sumOf { (id, n) -> if (id in ids) n else 0L }

    val vacio: Boolean @Synchronized get() = cantidades.isEmpty()
    val objetos: Long @Synchronized get() = cantidades.values.sum()

    data class Linea(val itemId: Int, val nombre: String, val cantidad: Long, val precio: Int, val total: Long)

    /** Ordenado por lo que más vale. */
    @Synchronized fun lineas(datos: DatosDelJuego): List<Linea> = cantidades.map { (id, n) ->
        val o = datos.objeto(id)
        val precio = o?.ventaNpc ?: 0
        Linea(id, o?.nombre ?: "Objeto $id", n, precio, precio * n)
    }.sortedWith(compareByDescending<Linea> { it.total }.thenByDescending { it.cantidad })

    fun zeny(datos: DatosDelJuego): Long = lineas(datos).sumOf { it.total }
}
