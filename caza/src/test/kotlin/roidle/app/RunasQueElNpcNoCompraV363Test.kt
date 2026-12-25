package roidle.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import roidle.nucleo.AlbumDeCartas
import roidle.nucleo.EnMochila
import roidle.nucleo.Runa

/** v1.363 (juego 1.2.7): la pieza con runa Legendaria o 4 runas que nadie usa no cuenta como venta; va al almacén. */
class RunasQueElNpcNoCompraV363Test {
    private val build = Registro.datos.builds.first { it.id == "justiceiro-rifle-crit" }
    private val album = AlbumDeCartas().apply { recibir("""{"v":1,"tipo":"oi","registradas":[4001]}""") }
    /** Rayo Rojo, un revólver: su build de rifle no lo pide. */
    private val suelta = EnMochila(5, 13102, 5, 1, 0L, 0, runas = listOf(Runa(3, 5, 3)))
    private val protegida = suelta.copy(protegidaDelNpc = true)

    private fun vende(o: EnMochila) = Registro.sePuedeVender(o, JSONObject(), null, album, listOf("Mage"), listOf(o), build)
    private fun alAlmacen(o: EnMochila) = Registro.paraElArmazem(o, JSONObject(), null, album, listOf("Mage"), listOf(o), build, emptySet())

    @Test fun `la protegida no se cuenta como venta y va al almacen`() {
        assertFalse(vende(protegida))
        assertEquals(0L, Registro.valorVendible(listOf(protegida)) { vende(it) })
        assertEquals(1, alAlmacen(protegida))
    }

    @Test fun `con la proteccion apagada se vende como antes`() {
        assertTrue(vende(suelta))
        assertEquals(0, alAlmacen(suelta))
    }
}
