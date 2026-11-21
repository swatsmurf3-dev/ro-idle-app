package roidle.nucleo

/**
 * Lo recogido en la sesión y cuánto vale vendido al NPC (precio de la wiki, ya con las reglas del
 * juego). No cuenta habilidades que suben el precio (Superfaturar del Mercador) ni lo que se usa.
 */
class Botin {
    private val cantidades = LinkedHashMap<Int, Long>()

    fun agregar(itemId: Int, cantidad: Int) {
        cantidades[itemId] = (cantidades[itemId] ?: 0) + cantidad
    }

    fun vaciar() = cantidades.clear()

    val vacio: Boolean get() = cantidades.isEmpty()
    val objetos: Long get() = cantidades.values.sum()

    data class Linea(val itemId: Int, val nombre: String, val cantidad: Long, val precio: Int, val total: Long)

    /** Ordenado por lo que más vale. */
    fun lineas(datos: DatosDelJuego): List<Linea> = cantidades.map { (id, n) ->
        val o = datos.objeto(id)
        val precio = o?.ventaNpc ?: 0
        Linea(id, o?.nombre ?: "Objeto $id", n, precio, precio * n)
    }.sortedWith(compareByDescending<Linea> { it.total }.thenByDescending { it.cantidad })

    fun zeny(datos: DatosDelJuego): Long = lineas(datos).sumOf { it.total }
}
