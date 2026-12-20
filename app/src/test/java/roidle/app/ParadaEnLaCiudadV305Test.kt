package roidle.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v1.305: Draus (Monje 59) se quedó en Kunlun con el bot apagado: el piloto lo mandaba cada 90 s a un mapa que abre en el nivel 60 y
 * el autopiloto no lo movía. Parada en una ciudad (el bot apagado sin que lo apagaras tú, sin una vuelta pendiente ni un mapa que
 * fijaste), el cambio de mapa del autopiloto va ya, sin los 30 min entre cambios.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ParadaEnLaCiudadV305Test {
    private val red = object : roidle.nucleo.Red {
        override fun abrir(url: String) = 1
        override fun enviar(conexion: Int, datos: ByteArray) {}
        override fun cerrar(conexion: Int) {}
    }
    private val sesion = roidle.nucleo.Sesion(red, roidle.nucleo.TablaDeTamanos.delRecurso()) {}
    private var catalogoAntes: roidle.nucleo.Catalogo? = null

    // Sin el catálogo del servidor: un mapa que no está en los datos no se sabe si es de caza.
    @Before fun preparar() { catalogoAntes = Registro.catalogo; Registro.catalogo = null }

    @After fun limpiar() {
        Registro.mapaActual = ""; Registro.bot = null; Registro.catalogo = catalogoAntes
        Autopiloto.mapaFijado = null; sesion.pausadoPorTi = false
    }

    /** El estado del bot como lo manda el juego: encendido o no, en [mapa] y, si viene, lo que dice el juego de si es una ciudad. */
    private fun bot(ligado: Boolean, mapa: String, ciudad: Boolean? = null): roidle.nucleo.EstadoBot =
        roidle.nucleo.EstadoBot.leer(JSONObject().put("tipo", "status").put("ligado", ligado).put("mapa", mapa)
            .apply { if (ciudad != null) put("contexto", JSONObject().put("ehCidade", ciudad)) }.toString())!!

    @Test fun enKunlunConElBotApagadoElCambioDeMapaVaYa() {
        Registro.mapaActual = "gonryun@c1"; Registro.bot = bot(false, "gonryun")
        assertTrue(Autopiloto.paradaEnCiudad(sesion))
    }

    @Test fun conElBotEncendidoOEnUnMapaDeCazaNo() {
        Registro.mapaActual = "gonryun@c1"; Registro.bot = bot(true, "gonryun")
        assertFalse(Autopiloto.paradaEnCiudad(sesion))
        Registro.mapaActual = "gon_dun01@c1"; Registro.bot = bot(false, "gon_dun01")
        assertFalse("en un mapa de caza el bot lo enciende la sesión", Autopiloto.paradaEnCiudad(sesion))
    }

    @Test fun loQueApagasteTuYElMapaQueFijasteSeRespetan() {
        Registro.mapaActual = "gonryun@c1"; Registro.bot = bot(false, "gonryun")
        sesion.pausadoPorTi = true
        assertFalse(Autopiloto.paradaEnCiudad(sesion))
        sesion.pausadoPorTi = false
        Autopiloto.mapaFijado = "gon_dun01"
        assertFalse(Autopiloto.paradaEnCiudad(sesion))
    }

    @Test fun unaCiudadQueLaAppNoConoceLaDiceElJuego() {
        Registro.mapaActual = "ciudad_nueva@c1"; Registro.bot = bot(false, "ciudad_nueva")
        assertFalse(Autopiloto.paradaEnCiudad(sesion))
        Registro.bot = bot(false, "ciudad_nueva", ciudad = true)
        assertTrue(Autopiloto.paradaEnCiudad(sesion))
        // Lo que dice el juego es del mapa donde está el bot: lo de otro mapa no cuenta.
        Registro.bot = bot(false, "otra_ciudad", ciudad = true)
        assertFalse(Autopiloto.paradaEnCiudad(sesion))
    }
}
