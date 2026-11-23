package roidle.nucleo

import org.junit.Test
import kotlin.test.assertTrue

class MaterialesMejoraTest {
    private val datos = DatosDelJuego.delRecurso()

    @Test fun cuentaLosMaterialesPorHora() {
        // Lobo del Desierto suelta Mineral de Oridecon (756): en moc_fild02 debe salir.
        val m = Recomendador.materialesPorHora("moc_fild02", 500.0, datos)
        assertTrue((m[756] ?: 0.0) > 0, m.toString())
        assertTrue(m.keys.all { it in Recomendador.materialesMejora(datos) })
        // Sin el Lobo del Desierto (evitado) no hay Oridecon.
        val sin = Recomendador.materialesPorHora("moc_fild02", 500.0, datos, setOf(1106))
        assertTrue((sin[756] ?: 0.0) == 0.0)
    }
}
