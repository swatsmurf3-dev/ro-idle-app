package roidle.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import roidle.nucleo.Cuenta
import roidle.nucleo.TusGrupos

/** v1.324: quitar una cuenta que jugabas a mano también olvida que la jugabas a mano: la que pones en su lugar se conecta. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CuentaQuitadaV324Test {
    private val contexto: Context = ApplicationProvider.getApplicationContext()

    private fun limpiar() {
        (0 until TusGrupos.CUENTAS).forEach { Credenciales.borrarCuenta(contexto, it); Preferencias.olvidarAManoDelLugar(contexto, it) }
        Preferencias.guardarReparto(contexto, TusGrupos.Reparto())
    }

    @After fun alTerminar() = limpiar()

    @Test fun `quitar una que juegas a mano la olvida - y la nueva en su lugar tampoco queda a mano`() {
        limpiar()
        listOf("Ana", "Bea", "Caro").forEachIndexed { l, n -> Credenciales.guardarCuenta(contexto, l, Cuenta(n.lowercase(), "clave", n)) }
        Preferencias.guardarAMano(contexto, Preferencias.AMano("Ana", setOf(0, 1)))
        Preferencias.guardarNombreAMano(contexto, 0, "Bea")
        // Quitas a Bea: Ana y Caro siguen a mano.
        TusCuentas.quitar(contexto, 1)
        assertEquals(Preferencias.AMano("Ana", setOf(1)), Preferencias.aMano(contexto))
        assertEquals("", Preferencias.nombreAMano(contexto, 0))
        // Y a Ana, la del lugar 0.
        TusCuentas.quitar(contexto, 0)
        assertEquals(Preferencias.AMano("", setOf(1)), Preferencias.aMano(contexto))
        // Lo que quedó así de antes (quitada sin olvidarla): al poner otra en ese lugar, tampoco queda a mano.
        Preferencias.guardarAMano(contexto, Preferencias.AMano("Ana", setOf(0, 1)))
        assertEquals(0 to true, TusCuentas.guardarOAgregar(contexto, Cuenta("dora", "clave", "Dora")))
        assertEquals(1 to true, TusCuentas.guardarOAgregar(contexto, Cuenta("eva", "clave", "Eva")))
        assertEquals(Preferencias.AMano("", setOf(1)), Preferencias.aMano(contexto))
        // Cambiar los datos de una que ya está no la saca de «a mano».
        assertEquals(2 to false, TusCuentas.guardarOAgregar(contexto, Cuenta("caro", "clave nueva", "Caro")))
        assertTrue(1 in Preferencias.aMano(contexto).acompanantes)
    }
}
