package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * v1.280: la principal va a sus plazas con el piloto de misiones activo (Angel: «Sí, deja que la principal vaya a sus plazas»). Antes, con
 * «Hacer las misiones solas», el piloto casi siempre tenía algo y ella no entraba nunca. Solo una prueba de cambio de clase va primero.
 */
class PlazaConElPilotoV280Test {
    @Test fun conElPilotoCazandoUnaMisionVaALaPlaza() {
        assertNull(LoDeCadaUno.pilotoYLaPlaza(activo = true, prueba = null))
    }

    @Test fun sinPilotoVaALaPlaza() {
        assertNull(LoDeCadaUno.pilotoYLaPlaza(activo = false, prueba = null))
        // Una prueba en la cola con el piloto en pausa o esperando no la frena.
        assertNull(LoDeCadaUno.pilotoYLaPlaza(activo = false, prueba = ""))
        assertNull(LoDeCadaUno.pilotoYLaPlaza(activo = false, prueba = "Ana"))
    }

    @Test fun suPruebaDeCambioDeClaseVaPrimero() {
        assertEquals("el piloto de misiones caza tu prueba de cambio de clase (va primero)", LoDeCadaUno.pilotoYLaPlaza(activo = true, prueba = ""))
    }

    @Test fun laPruebaDeUnoDelGrupoVaPrimero() {
        assertEquals("el piloto de misiones caza con el grupo la prueba de cambio de clase de Ana (va primero)",
            LoDeCadaUno.pilotoYLaPlaza(activo = true, prueba = "Ana"))
    }
}
