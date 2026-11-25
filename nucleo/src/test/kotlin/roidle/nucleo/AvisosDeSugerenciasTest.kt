package roidle.nucleo

import kotlin.test.Test
import kotlin.test.assertEquals

class AvisosDeSugerenciasTest {
    @Test
    fun `cada sugerencia recibe aviso y puede volver si deja de estar vigente`() {
        val avisos = AvisosDeSugerencias()
        val mostradas = mutableListOf<String>()
        fun revisar(vararg acciones: String) =
            avisos.avisarSiguiente(acciones.toList(), { it }, mostradas::add)

        revisar("rol", "mapa")
        revisar("rol", "mapa")
        revisar("rol", "mapa")
        revisar("mapa")
        revisar("rol", "mapa")
        assertEquals(listOf("rol", "mapa", "rol"), mostradas)
    }

    @Test
    fun `un aviso sin entregar se puede reintentar`() {
        val avisos = AvisosDeSugerencias()
        val intentos = mutableListOf<String>()
        repeat(3) { ciclo ->
            avisos.avisarSiguiente(listOf("rol", "mapa"), { it }) {
                intentos.add(it)
                ciclo > 0
            }
        }
        assertEquals(listOf("rol", "rol", "mapa"), intentos)
    }
}
