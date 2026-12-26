package roidle.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import roidle.nucleo.AlbumDeCartas
import roidle.nucleo.EnMochila
import roidle.nucleo.PesosDeRunas
import roidle.nucleo.Runa

/**
 * v1.373 (Angel: «haz que guarde las piezas para cuando renazca»): la pieza solo para trascendidas que le rendirá más que lo que lleva no se
 * vende ni va al almacén, antes de renacer y después, hasta que llegue a su nivel.
 */
class ParaRenacerV373Test {
    private val build = Registro.datos.builds.first { it.id == "cacador-dex" }
    private val album = AlbumDeCartas().apply { recibir("""{"v":1,"tipo":"oi","registradas":[4001]}""") }
    private val uniforme = EnMochila(1, 15031, 5, 1, 16L, 0)
    private val malla = EnMochila(2, 2390, 5, 1, 0L, 0, runas = listOf(Runa(12, 54, 3), Runa(17, 1, 0)))
    private val sinRunas = EnMochila(3, 2390, 5, 1, 0L, 0)
    private val mochila = listOf(uniforme, malla, sinRunas)

    /** Lo medido para GrinSluner en su captura (`QuienSePoneQueV346Test`). */
    @Before fun medido() = PesosDeRunas.guardar(build.id, mapOf("def" to PesosDeRunas.SIN_GOLPES, "spreg%" to 0.3, "atk" to 0.2))
    @After fun olvidar() = PesosDeRunas.olvidar()

    private fun motivo(o: EnMochila, claseId: Int = 11, de: List<EnMochila>? = mochila, renacido: Boolean = false) =
        Registro.motivoParaGuardar(o, JSONObject(), null, album, Registro.clasesParaVenta(claseId, build), de, build, renacido = renacido)

    @Test fun `la Malla Mejorada de GrinSluner no se vende, y dice por que`() {
        assertEquals("para cuando sea Francotirador", motivo(malla))
        assertNull("la peor de las dos se vende", motivo(sinRunas))
        // Se queda en la mochila: al renacer se la pone de ahí.
        assertEquals(0, Registro.paraElArmazem(malla, JSONObject(), null, album, Registro.clasesParaVenta(11, build), mochila, build, emptySet()))
    }

    @Test fun `ya renacido la guarda hasta llegar a su nivel`() {
        val nadaPuesto = listOf(uniforme.copy(puesto = 0), malla)
        for (job in listOf(4001, 4004, 4012)) assertEquals("clase $job", "para cuando llegue al nivel 75", motivo(malla, job, nadaPuesto, renacido = true))
    }

    @Test fun `con una mejor puesta, vuelve a venderse`() {
        assertNull(motivo(malla, 4012, listOf(malla.copy(indice = 1, puesto = 16L, refino = 7), malla), renacido = true))
    }

    @Test fun `el acompanante tambien la guarda`() {
        val a = Acompanante(0).apply { nombre = "Grin"; claseId = 11; mochila = this@ParaRenacerV373Test.mochila; build = this@ParaRenacerV373Test.build }
        assertEquals("para cuando sea Francotirador", a.motivoParaGuardar(malla))
        assertFalse(a.sePuedeVender(malla)); assertTrue(a.sePuedeVender(sinRunas))
        a.claseId = 4012
        assertEquals("para cuando llegue al nivel 75", a.motivoParaGuardar(malla))
    }
}
