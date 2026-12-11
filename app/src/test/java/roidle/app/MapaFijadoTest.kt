package roidle.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import roidle.nucleo.EditarConfig
import roidle.nucleo.EleccionDeMapa
import roidle.nucleo.MemoriaDeMapas

/**
 * v1.212: el mapa que elegiste para cazar un objeto («Cazar aquí») se suelta al morir seguido ahí, y con él los monstruos que se
 * ignoraban en ese mapa. Antes seguía «fijado» (la pantalla decía que se quedaba ahí y el autopiloto no lo movía más) y en el mapa
 * nuevo el bot seguía ignorando a los monstruos del otro.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MapaFijadoTest {
    private val red = object : roidle.nucleo.Red {
        override fun abrir(url: String) = 1
        override fun enviar(conexion: Int, datos: ByteArray) {}
        override fun cerrar(conexion: Int) {}
    }
    private val sesion = roidle.nucleo.Sesion(red, roidle.nucleo.TablaDeTamanos.delRecurso()) {}

    @After fun limpiar() {
        Autopiloto.mapaFijado = null; Registro.objetoBuscado = null; Registro.config = null
        Autopiloto.memoria = MemoriaDeMapas(); Autopiloto.decisionMapa = null; Autopiloto.modo = Autopiloto.Modo.AUTO
        Autopiloto.configTrasMorir()
    }

    /** Murió dos veces seguidas en [mapa] y el cálculo de mapas tiene uno más seguro (prt_fild08). */
    private fun murioSeguidoEn(mapa: String) {
        Autopiloto.modo = Autopiloto.Modo.AUTO
        Registro.grupoMiembro = false
        Autopiloto.memoria = MemoriaDeMapas().apply { murio(mapa); murio(mapa) }
        Autopiloto.decisionMapa = EleccionDeMapa.Decision(mapa, false, "",
            listOf(EleccionDeMapa.Opcion("prt_fild08", 10.0, MemoriaDeMapas.Creencia(1.0, 0.1, 3), 0, 0.0)))
        // Lo que se ignoraba para buscar el objeto en el mapa fijado.
        Registro.config = JSONObject().put("especiesVetadas", JSONArray(listOf(1002, 1113)))
    }

    @Test fun morirSeguidoEnElMapaFijadoLoSueltaConSusIgnorados() {
        murioSeguidoEn("pay_fild08")
        Autopiloto.mapaFijado = "pay_fild08"; Registro.objetoBuscado = 909
        assertEquals("prt_fild08", Autopiloto.destinoTrasMorir("pay_fild08", sesion))
        assertNull(Autopiloto.mapaFijado)
        assertNull(Registro.objetoBuscado)
        val cfg = Autopiloto.configTrasMorir()
        assertNotNull(cfg)
        assertEquals(emptyList<Int>(), EditarConfig.evitadosDe(cfg!!))
        // Se entrega una sola vez (la pide la sesión al revivir).
        assertNull(Autopiloto.configTrasMorir())
    }

    @Test fun sinMapaFijadoLosIgnoradosSonTuyosYSeQuedan() {
        murioSeguidoEn("pay_fild08")
        assertEquals("prt_fild08", Autopiloto.destinoTrasMorir("pay_fild08", sesion))
        assertNull("sin config nueva: vuelve con la de ahora", Autopiloto.configTrasMorir())
    }

    @Test fun laSesionVuelveAlMapaSeguroConLaConfigSinLosIgnorados() {
        murioSeguidoEn("pay_fild08")
        Autopiloto.mapaFijado = "pay_fild08"
        sesion.destinoTrasMorir = { m -> Autopiloto.destinoTrasMorir(m, sesion) }
        sesion.configTrasMorir = { Autopiloto.configTrasMorir() }
        assertEquals("prt_fild08", sesion.destinoTrasMorir?.invoke("pay_fild08"))
        assertEquals(emptyList<Int>(), sesion.configTrasMorir?.invoke("prt_fild08")?.let { EditarConfig.evitadosDe(it) })
    }
}
