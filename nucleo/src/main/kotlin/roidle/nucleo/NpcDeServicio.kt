package roidle.nucleo

/**
 * Los NPC de servicio que la app busca por su nombre (v1.218). Desde el 07-dic (juego 1.1.7, «NPCs das cidades — Balão com nome») el
 * servidor los llama por lo que hacen, el mismo texto del globo que el juego dibuja encima: el refinador de Prontera pasó de
 * «Hollgrehenn» a «Refino» y el purificador de «Dietrich» a «Purificar Minério». La app buscaba los nombres de antes: llegaba a la
 * plaza, no lo veía y a los 45 s volvía a cazar sin refinar ni purificar. Se aceptan los dos nombres (sin mirar mayúsculas ni tildes)
 * y, si se ve más de uno, el más cercano a donde suele estar.
 */
object NpcDeServicio {
    /** El refinador: el nombre de ahora, el de antes y el que usa la búsqueda de la wiki del juego. */
    val REFINO = listOf("Refino", "Hollgrehenn", "Ferreiro de Refino")
    /** El purificador de minerales brutos. */
    val PURIFICAR = listOf("Purificar Minério", "Dietrich")

    /** ¿Es uno de [nombres]? Sin mirar mayúsculas, tildes ni espacios de los bordes. */
    fun es(e: Entidad, nombres: List<String>): Boolean {
        val n = sinAcentos(e.nombre).trim()
        return e.esNpc && nombres.any { sinAcentos(it).trim() == n }
    }

    /** El NPC con uno de [nombres] más cercano a ([x], [y]); null si no se ve ninguno. */
    fun buscar(entidades: Collection<Entidad>, nombres: List<String>, x: Int, y: Int): Entidad? =
        entidades.filter { es(it, nombres) }.minByOrNull { maxOf(kotlin.math.abs(it.x - x), kotlin.math.abs(it.y - y)) }
}
