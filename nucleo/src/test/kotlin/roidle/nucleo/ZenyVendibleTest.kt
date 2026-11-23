package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ZenyVendibleTest {
    private val datos = DatosDelJuego.delRecurso()
    private val yo = Luchador.armar(45, Atributos(45, 1, 34, 15, 29, 1), 2000, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 34, 0)), datos)

    @Test fun loQueSeGuardaNoCuentaComoZeny() {
        try {
            MotorDeCaza.seVende = null
            val todo = assertNotNull(MotorDeCaza.rendimiento("moc_fild02", yo, datos, null, corregir = false))
            assertEquals(0.0, todo.guardadoHora, 1e-9)
            // Como la app por defecto: el equipo se guarda.
            MotorDeCaza.seVende = { id -> datos.objeto(id)?.equipo == null }
            val vendible = assertNotNull(MotorDeCaza.rendimiento("moc_fild02", yo, datos, null, corregir = false))
            println("moc_fild02: todo ${todo.zenyBrutoHora.toInt()} z/h · vendible ${vendible.zenyBrutoHora.toInt()} · guardado ${vendible.guardadoHora.toInt()}")
            assertTrue(vendible.zenyBrutoHora < todo.zenyBrutoHora)
            assertEquals(todo.zenyBrutoHora, vendible.zenyBrutoHora + vendible.guardadoHora, todo.zenyBrutoHora * 0.001)
        } finally { MotorDeCaza.seVende = null }
    }
}
