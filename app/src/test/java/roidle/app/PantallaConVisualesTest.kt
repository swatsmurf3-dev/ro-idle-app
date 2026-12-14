package roidle.app

import android.os.Looper
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import roidle.app.ui.EstadoNav
import roidle.app.ui.LocalQuieto
import roidle.app.ui.RoApp
import roidle.app.ui.RoTheme
import roidle.nucleo.EnMochila
import roidle.nucleo.Paso
import java.time.Duration

/**
 * v1.202: con una pieza visual puesta (ranuras 1024 en adelante: el Aura del Alfa, el Espíritu Olímpico…) la pantalla nueva no se
 * armaba (`RANURAS.first` no encontraba su ranura) y se quedaba con lo primero que vio al entrar: HP 0/0, sin zeny, sin peso y sin
 * equipo, aunque el grupo cazaba. Ahora se arma con los datos y las visuales no ocupan una ranura de las de siempre.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w396dp-h812dp-xhdpi")
class PantallaConVisualesTest {

    @Suppress("UNCHECKED_CAST")
    private fun parametros(): MutableMap<String, Long> =
        Registro::class.java.getDeclaredField("parametros").apply { isAccessible = true }.get(null) as MutableMap<String, Long>

    @Suppress("UNCHECKED_CAST")
    private fun lineas(): MutableCollection<String> =
        Registro::class.java.getDeclaredField("lineas").apply { isAccessible = true }.get(null) as MutableCollection<String>

    private fun limpiar() {
        synchronized(Registro) { lineas().clear() }
        Registro.activo = false
        Registro.paso = Paso.DETENIDO
        Registro.nombrePersonaje = ""
        Registro.clase = null
        Registro.mochila = emptyList()
        Registro.config = null
        synchronized(Registro) { parametros().clear() }
        Autopiloto.mapaFijado = null
    }

    private var abierta: ActivityController<MainActivity>? = null

    @Before fun antes() = limpiar()

    @After fun despues() {
        abierta?.let { runCatching { it.pause().stop().destroy() } }
        abierta = null
        shadowOf(Looper.getMainLooper()).idle()
        limpiar()
    }

    private fun esperar(ms: Long = 1200) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    private fun abrir(): MainActivity {
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val ctl = Robolectric.buildActivity(MainActivity::class.java).create()
        val act = ctl.get()
        act.setContent { CompositionLocalProvider(LocalQuieto provides true) { RoTheme { RoApp(act.controlador, EstadoNav()) } } }
        ctl.start().postCreate(null).resume().visible()
        abierta = ctl
        esperar()
        return act
    }

    private fun erroresDePantalla() = Registro.bitacora(400).lines().filter { "Pantalla:" in it }

    /** Como KnightSkuner: lanza de dos manos, cinco piezas de las de siempre y dos visuales puestas. */
    private fun simularPrincipalConVisuales() {
        Registro.activo = true
        Registro.paso = Paso.CAZANDO
        Registro.nombrePersonaje = "KnightSkuner"
        Registro.clase = 7
        synchronized(Registro) {
            parametros().putAll(mapOf("HP" to 8155L, "HP máximo" to 9277L, "SP" to 578L, "SP máximo" to 578L, "Nivel base" to 86L,
                "Nivel de clase" to 50L, "Zeny" to 12_813_302L, "Peso" to 1200L, "Peso máximo" to 2500L))
        }
        Registro.mochila = listOf(
            EnMochila(1, 1484, 4, 1, 0x22L, 5),       // Pilar +5 (dos manos)
            EnMochila(2, 2311, 4, 1, 0x10L, 4),       // Abrigo de Piel +4
            EnMochila(3, 2560, 4, 1, 0x4L, 5),        // Manto del Grupo del Edén I +5
            EnMochila(4, 2270, 4, 1, 0x1L, 0),        // Hoja romántica (cabeza abajo)
            EnMochila(5, 2601, 4, 1, 0x8L, 0),        // Anillo
            EnMochila(6, 9002002, 4, 1, 0x2000L, 0),  // Aura del Alfa (visual)
            EnMochila(7, 9000309, 4, 1, 0x800L, 0),   // Espíritu olímpico (visual)
            EnMochila(8, 504, 0, 300, 0L, 0),         // Poción Blanca
        )
    }

    @Test
    fun conVisualesPuestasLaPantallaMuestraLosDatos() {
        simularPrincipalConVisuales()
        val act = abrir()
        act.controlador.refrescarYa()
        esperar()
        assertEquals(emptyList<String>(), erroresDePantalla())
        val p = act.controlador.vista.personajes.single()
        assertEquals(8155L, p.hp)
        assertEquals(9277L, p.hpMax)
        assertEquals(12_813_302L, p.resumen.zeny)
        assertEquals(48, p.resumen.pesoPct)
        val equipo = p.equipo.associateBy { it.ranura }
        assertEquals("Pilar", equipo["Arma"]?.nombre)  // v1.240: los nombres oficiales del juego en español
        assertEquals(5, equipo["Arma"]?.refino)
        assertEquals("Abrigo de Piel", equipo["Cuerpo"]?.nombre)
        assertEquals("Hoja romántica", equipo["Boca"]?.nombre)
        assertNotNull(equipo["Capa"])
        // Las visuales no ocupan una ranura de las de siempre.
        assertTrue(p.equipo.none { it.nombre == "Aura del Alfa" || it.nombre == "Espíritu olímpico" })
    }

    @Test
    fun unaPiezaDeRanuraDesconocidaNoOcupaFila() {
        // Una ranura que nadie conoce (ni de las de siempre ni visual): con la v1.201 también tiraba la vista entera.
        simularPrincipalConVisuales()
        Registro.mochila = Registro.mochila + EnMochila(9, 1201, 4, 1, 0x40000000L, 0)
        val act = abrir()
        act.controlador.refrescarYa()
        esperar()
        assertEquals(emptyList<String>(), erroresDePantalla())
        val p = act.controlador.vista.personajes.single()
        assertEquals(8155L, p.hp)
        assertEquals(12_813_302L, p.resumen.zeny)
        assertEquals("Pilar", p.equipo.associateBy { it.ranura }["Arma"]?.nombre)
    }

    /** Una mochila que falla al recorrerla: un error cualquiera en lo que se arma con ella (el equipo, la mochila, el resumen…). */
    private class MochilaQueFalla(private val n: Int) : AbstractList<EnMochila>() {
        override val size: Int get() = n
        override fun get(index: Int): EnMochila = throw IllegalStateException("mochila rota")
    }

    @Test
    fun siUnaParteFallaLoDemasSeVe() {
        simularPrincipalConVisuales()
        Registro.mochila = MochilaQueFalla(3)
        val act = abrir()
        act.controlador.refrescarYa()
        esperar()
        act.controlador.refrescarYa()
        esperar()
        val p = act.controlador.vista.personajes.single()
        // Lo que no depende de la mochila se sigue viendo.
        assertEquals(8155L, p.hp)
        assertEquals(9277L, p.hpMax)
        assertEquals(12_813_302L, p.resumen.zeny)
        assertEquals(48, p.resumen.pesoPct)
        assertTrue(p.equipo.isEmpty())
        val errores = erroresDePantalla()
        assertTrue(errores.toString(), errores.none { "no pude armar la vista" in it })
        // Cada parte que falla se anota una sola vez, aunque la vista se rearme…
        assertEquals(errores.toString(), 1, errores.count { "no pude mostrar el equipo de KnightSkuner" in it })
        // Con dónde saltó (archivo y línea), para leerlo en un diagnóstico copiado.
        assertTrue(errores.toString(), errores.any { "no pude mostrar el equipo de KnightSkuner" in it && ".kt:" in it })
        // …y el aviso se ve en el Registro de la pantalla.
        assertTrue(act.controlador.vista.registro.any { "no pude mostrar el equipo de KnightSkuner" in it.texto })
    }
}
