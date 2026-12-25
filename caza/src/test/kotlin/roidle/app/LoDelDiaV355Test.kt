package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import roidle.nucleo.EstadoBot
import roidle.nucleo.Paso
import roidle.nucleo.PlanDeFarmeo
import roidle.nucleo.Riesgo

/**
 * v1.355: con «Farmear el equipo» encendido (sin límite de tiempo desde la v1.352) el día se quedaba en «0 min cazando» para todos, también para
 * quien juega en otro grupo, y la verificación del pase miraba la salida como si fuera una misión.
 */
class LoDelDiaV355Test {
    private val salida = PlanDeFarmeo.Salida("kh_dun02", PlanDeFarmeo.Modo.GRUPO, emptyList(), emptySet(), emptyMap(), emptyList(), 100.0, Riesgo.SEGURO, 1735)
    private val encendido = EstadoBot.leer("""{"tipo":"resposta","ok":true,"ligado":true}""")!!

    @Before @After fun deCero() {
        Registro.paso = Paso.DETENIDO; Registro.bot = null; Registro.mapaActual = ""; Registro.nombrePersonaje = ""
        Registro.paseObjetivo = null; Registro.objetivoDeCarta = false; FarmeoDeEquipo.salida = null
        Registro.progreso.cargar(null); Acompanantes.lista.clear()
    }

    private fun acompanante(ranura: Int, n: String) = Acompanante(ranura).apply { nombre = n; paso = Paso.CAZANDO; botLigado = true; mapa = "kh_dun02" }
        .also { Acompanantes.lista += it }

    @Test fun `el dia cuenta lo que cazan en una salida del equipo`() {
        Registro.nombrePersonaje = "Eva"; Registro.paso = Paso.CAZANDO; Registro.bot = encendido; Registro.mapaActual = "kh_dun02"
        val a = acompanante(1, "Lumen")
        Registro.paseObjetivo = 1735; FarmeoDeEquipo.salida = salida
        Registro.anotarProgreso()
        a.expGanada = 4_000.0
        Thread.sleep(30)
        assertTrue(Registro.anotarProgreso())
        assertTrue(Registro.progreso.delDia("Eva", Registro.hoy()).segundos > 0)
        assertEquals(4_000.0, Registro.progreso.delDia("Lumen", Registro.hoy()).exp, 0.0)
        assertTrue(Registro.progreso.aTexto(), "\"o\":true" in Registro.progreso.aTexto())
    }

    @Test fun `quien juega aparte mira su objetivo, no el del grupo del autopiloto`() {
        val conElGrupo = acompanante(1, "Lumen")
        val lider = acompanante(2, "Nila").apply { independiente = true; lideraGrupo = true }
        val sigue = acompanante(3, "Sol").apply { independiente = true; sigueA = 2 }
        Registro.paseObjetivo = 1735
        assertTrue(Registro.cazaPorObjetivo() && Registro.cazaPorObjetivo(conElGrupo))
        assertFalse(Registro.cazaPorObjetivo(lider) || Registro.cazaPorObjetivo(sigue))
        Registro.paseObjetivo = null; lider.mapaDeSuObjetivo = "kh_dun02"
        assertFalse(Registro.cazaPorObjetivo() || Registro.cazaPorObjetivo(conElGrupo))
        assertTrue(Registro.cazaPorObjetivo(lider) && Registro.cazaPorObjetivo(sigue))
    }

    @Test fun `una carta o una pieza no son una mision del pase`() {
        Registro.paseObjetivo = 1735
        assertEquals(1735, Registro.objetivoDelPase())
        FarmeoDeEquipo.salida = salida
        assertNull(Registro.objetivoDelPase())
        FarmeoDeEquipo.salida = null; Registro.objetivoDeCarta = true
        assertNull(Registro.objetivoDelPase())
    }
}
