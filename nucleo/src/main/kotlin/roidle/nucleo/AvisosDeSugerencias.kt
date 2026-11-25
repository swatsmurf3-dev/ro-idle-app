package roidle.nucleo

/** Recuerda qué sugerencias vigentes ya recibieron un aviso durante esta sesión. */
class AvisosDeSugerencias {
    private val avisadas = mutableSetOf<String>()

    fun <T> avisarSiguiente(acciones: List<T>, clave: (T) -> String, mostrar: (T) -> Boolean) {
        avisadas.retainAll(acciones.map(clave).toSet())
        val siguiente = acciones.firstOrNull { clave(it) !in avisadas } ?: return
        if (mostrar(siguiente)) avisadas.add(clave(siguiente))
    }
}
