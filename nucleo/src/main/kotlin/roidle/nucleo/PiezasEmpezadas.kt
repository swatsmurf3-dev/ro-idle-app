package roidle.nucleo

/**
 * Las piezas a medio repartir de «Farmear el equipo» (v1.353; Angel: «si está buscando por ejemplo el manto de vali para GrinSluner y su grupo, si solo le
 * cae a 1 deja de buscarlo para el otro y pasa a buscar otro item»). La salida suma las piezas útiles por hora de todos: cuando la que
 * buscaban dos le cae a uno, la suma del mapa baja a la mitad, otro mapa le gana ([PlanDeFarmeo.CAMBIO]) o ese deja de llegar al mínimo, y
 * el otro se quedaba sin la suya.
 *
 * Aquí queda qué buscaba cada uno en la última elección ([elegida]). Si a uno le cayó y a otro que buscaba la misma todavía no, la del otro queda empezada
 * ([revisar]) y [PlanDeFarmeo.evaluar] la termina antes de ir por otra cosa. Vale para tus grupos a la vez: cada uno está en uno solo.
 */
class PiezasEmpezadas {
    /** La pieza [itemId] de [quien] (en minúsculas, para comparar nombres). */
    data class Una(val quien: String, val itemId: Int)

    private var buscadas: Set<Una> = emptySet()
    private var empezadas: Set<Una> = emptySet()

    /**
     * Antes de elegir otra vez: lo empezado para los de [integrantes]. Sale de la lista lo que ya le cayó a su dueño y entra lo que buscaban varios y ya
     * tiene alguno. [nueva]: cada pieza que queda empezada ahora, a quién le cayó y a quiénes les falta (para el registro).
     */
    @Synchronized fun revisar(integrantes: List<PlanDeFarmeo.Integrante>, nueva: (itemId: Int, tienen: List<String>, faltan: List<String>) -> Unit = { _, _, _ -> }): Set<Una> {
        fun tiene(i: PlanDeFarmeo.Integrante, item: Int) = i.mochila.any { it.itemId == item && it.cantidad > 0 }
        val deEllos = integrantes.map { clave(it.nombre) }.toSet()
        for ((item, l) in buscadas.filter { it.quien in deEllos }.groupBy { it.itemId }) {
            val (tienen, faltan) = integrantes.filter { i -> l.any { it.quien == clave(i.nombre) } }.partition { tiene(it, item) }
            if (tienen.isEmpty()) continue
            buscadas = buscadas - tienen.map { Una(clave(it.nombre), item) }.toSet()
            val nuevas = faltan.filter { Una(clave(it.nombre), item) !in empezadas }
            if (nuevas.isEmpty()) continue
            empezadas = empezadas + nuevas.map { Una(clave(it.nombre), item) }
            nueva(item, tienen.map { it.nombre }, nuevas.map { it.nombre })
        }
        empezadas = empezadas.filterNot { u -> integrantes.any { clave(it.nombre) == u.quien && tiene(it, u.itemId) } }.toSet()
        return empezadas.filter { it.quien in deEllos }.toSet()
    }

    /** Lo que busca ahora el grupo de [integrantes] ([piezas], las de la salida elegida): reemplaza lo que buscaban ellos. */
    @Synchronized fun elegida(integrantes: List<String>, piezas: List<PlanDeFarmeo.Pieza>) {
        val deEllos = integrantes.map { clave(it) }.toSet()
        buscadas = buscadas.filter { it.quien !in deEllos }.toSet() + piezas.map { Una(clave(it.quien), it.itemId) }
    }

    /** Para guardarlo: la app se reinicia (se actualiza sola) y lo empezado sigue. */
    @Synchronized fun guardar(): String = listOf(buscadas, empezadas).joinToString("\n") { l -> l.joinToString("\t") { "${it.itemId}:${it.quien}" } }

    @Synchronized fun cargar(texto: String?) {
        val partes = texto.orEmpty().split('\n').map { l ->
            l.split('\t').mapNotNull { t -> t.substringBefore(':').toIntOrNull()?.let { Una(t.substringAfter(':', ""), it) } }.filter { it.quien.isNotBlank() }.toSet()
        }
        buscadas = partes.getOrNull(0).orEmpty(); empezadas = partes.getOrNull(1).orEmpty()
    }

    companion object {
        fun clave(quien: String) = quien.trim().lowercase()
    }
}
