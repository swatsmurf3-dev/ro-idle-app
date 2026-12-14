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
        // v1.238: con la wiki de diciembre el Mineral de Oridecon también cae del PecoPeco y del Porcellio (0,5 %; casi todos los monstruos
        // sueltan los dos minerales). Sin el Lobo del Desierto sigue cayendo de los otros dos; sin los tres (evitados), nada.
        val sin = Recomendador.materialesPorHora("moc_fild02", 500.0, datos, setOf(1106))
        assertTrue((sin[756] ?: 0.0) > 0, sin.toString())
        val sinNinguno = Recomendador.materialesPorHora("moc_fild02", 500.0, datos, setOf(1106, 1019, 1619))
        assertTrue((sinNinguno[756] ?: 0.0) == 0.0, sinNinguno.toString())
    }
}
