package roidle.app

import android.os.Looper
import android.widget.LinearLayout
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import roidle.app.ui.Avanzado
import roidle.app.ui.EstadoNav
import roidle.app.ui.LocalQuieto
import roidle.app.ui.MetaMapa
import roidle.app.ui.Pestana
import roidle.app.ui.RoApp
import roidle.app.ui.RoTheme
import roidle.app.ui.Seccion
import roidle.nucleo.EnMochila
import roidle.nucleo.Paso
import java.time.Duration

/**
 * La app de verdad (v1.201): MainActivity con [ControladorUi] y el Registro, sin el servidor. Abre la pantalla de conectar; con una
 * principal simulada (pocos datos, como recién entrada) recorre las pestañas, las secciones, Cuentas y cada panel de «Más ajustes», y
 * prueba órdenes que sin el servicio solo deben contestar. Las capturas quedan en `app/build/capturas/2x-real-*.png`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w396dp-h812dp-xhdpi")
class AppRealTest {

    @Suppress("UNCHECKED_CAST")
    private fun parametros(): MutableMap<String, Long> =
        Registro::class.java.getDeclaredField("parametros").apply { isAccessible = true }.get(null) as MutableMap<String, Long>

    private fun limpiar() {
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

    /**
     * Cierra la pantalla y vacía la cola antes de la prueba siguiente: si quedara un aviso de Compose pendiente, Robolectric lo
     * descarta al limpiar la cola y el despachador de Compose (uno por proceso) queda trabado; la prueba siguiente ya no repinta.
     */
    @After fun despues() {
        abierta?.let { runCatching { it.pause().stop().destroy() } }
        abierta = null
        shadowOf(Looper.getMainLooper()).idle()
        limpiar()
    }

    private fun esperar(ms: Long = 1200) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    private fun abrir(): Pair<MainActivity, EstadoNav> {
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        // El contenido se reemplaza antes de mostrarla: con los latidos y brillos sin fin, Robolectric no termina de «mostrarla»
        // (en el teléfono los mueve el refresco de la pantalla). Lo de onCreate (Hud, preferencias, el adaptador) corre igual.
        val ctl = Robolectric.buildActivity(MainActivity::class.java).create()
        val act = ctl.get()
        val nav = EstadoNav()
        act.setContent { CompositionLocalProvider(LocalQuieto provides true) { RoTheme { RoApp(act.controlador, nav) } } }
        ctl.start().postCreate(null).resume().visible()
        abierta = ctl
        esperar()
        return act to nav
    }

    private fun capturar(act: MainActivity, nombre: String) = act.window.decorView.captureRoboImage("build/capturas/$nombre.png")

    /** Lo que la pantalla anotó como error al armarse (no debería haber nada). */
    private fun erroresDePantalla() = Registro.bitacora(400).lines().filter { "Pantalla:" in it }

    /** Una principal recién entrada: nombre, clase, vida, zeny, peso, niveles y una mochila chica con algo puesto. */
    private fun simularPrincipal() {
        Registro.activo = true
        Registro.paso = Paso.CAZANDO
        Registro.nombrePersonaje = "Prueba"
        Registro.clase = 1
        synchronized(Registro) {
            parametros().putAll(mapOf("HP" to 3420L, "HP máximo" to 4100L, "SP" to 180L, "SP máximo" to 260L, "Nivel base" to 58L, "Nivel de clase" to 42L,
                "Zeny" to 1_204_330L, "Peso" to 480L, "Peso máximo" to 1000L, "EXP base" to 640_000L, "EXP base siguiente" to 1_000_000L,
                "EXP de clase" to 48_000L, "EXP de clase siguiente" to 100_000L))
        }
        Registro.mochila = listOf(
            EnMochila(1, 1101, 5, 1, 0x2L, 4),      // Espada +4 (puesta)
            EnMochila(2, 2301, 4, 1, 0x10L, 0),     // Camisa de Algodón (puesta)
            EnMochila(3, 2403, 4, 1, 0x40L, 2),     // Zapatos +2 (puestos)
            EnMochila(4, 501, 0, 142, 0L, 0),       // Poción Roja
            EnMochila(5, 984, 3, 3, 0L, 0),         // Oridecon
            EnMochila(6, 4001, 6, 1, 0L, 0),        // Carta Poring
            EnMochila(7, 909, 3, 40, 0L, 0),        // Jellopy
        )
    }

    @Test
    fun sinConexionMuestraConectar() {
        val (act, _) = abrir()
        val v = act.controlador.vista
        assertFalse(v.activa)
        assertTrue(v.personajes.isEmpty())
        assertEquals(7, v.botApp.partes.size)
        capturar(act, "20-real-conectar")
        assertEquals(emptyList<String>(), erroresDePantalla())
    }

    @Test
    fun principalSimuladaRecorreTodo() {
        simularPrincipal()
        val (act, nav) = abrir()
        val ctl = act.controlador
        ctl.refrescarYa()
        esperar()
        val v = ctl.vista
        assertTrue(v.activa)
        assertEquals(1, v.personajes.size)
        val p = v.personajes.first()
        assertEquals("p", p.clave)
        assertEquals("Prueba", p.nombre)
        assertEquals(58, p.nivelBase)
        assertEquals(64, p.basePct)
        assertEquals(48, p.clasePct)
        assertEquals(3420L, p.hp)
        assertEquals(48, p.resumen.pesoPct)
        assertEquals(1_204_330L, p.resumen.zeny)
        // El equipo: las tres piezas puestas, cada una en su ranura y con su refino; la mochila sin lo puesto.
        val equipo = p.equipo.associateBy { it.ranura }
        assertEquals("Espada", equipo["Arma"]?.nombre)
        assertEquals(4, equipo["Arma"]?.refino)
        assertNotNull(equipo["Arma"]?.forja)
        assertEquals("Camisa de Algodón", equipo["Cuerpo"]?.nombre)
        assertEquals(2, equipo["Calzado"]?.refino)
        assertEquals(listOf("Carta Poring", "Oridecon"), p.mochila.take(2).map { it.nombre })
        assertTrue(p.mochila.none { it.nombre == "Espada" })
        capturar(act, "21-real-personaje")

        // Cada sección del personaje y cada pestaña.
        Seccion.entries.forEach { s -> nav.seccion = s; esperar(500) }
        nav.seccion = Seccion.EQUIPO; esperar(500)
        capturar(act, "21-real-equipo")
        nav.detalle = equipo["Arma"]?.clave; esperar()
        capturar(act, "21-real-detalle-arma")
        nav.detalle = null; esperar(600)
        listOf(Pestana.MAPAS, Pestana.BOT, Pestana.REGISTRO).forEach { t ->
            nav.ir(t); esperar()
            capturar(act, "21-real-${t.name.lowercase()}")
        }
        nav.meta = MetaMapa.OBJETO; nav.ir(Pestana.MAPAS); esperar()
        nav.ir(Pestana.PERSONAJE); esperar(600)

        // Cuentas y cada panel de «Más ajustes» (los de antes, dentro de la hoja).
        nav.cuentas = true; esperar()
        capturar(act, "22-real-cuentas")
        Avanzado.entries.forEach { a ->
            nav.avanzado = a; esperar()
            capturar(act, "22-real-${a.name.lowercase()}")
            nav.avanzado = null; esperar(600)
        }
        // Los mismos paneles armados a mano: no quedan vacíos.
        Avanzado.entries.forEach { a ->
            val (_, col) = act.crearPanel(a)
            assertTrue("El panel ${a.name} quedó vacío", (col as LinearLayout).childCount > 0)
        }
        assertEquals(emptyList<String>(), erroresDePantalla())
    }

    @Test
    fun ordenesSinServicioSoloContestan() {
        simularPrincipal()
        val (act, _) = abrir()
        val ctl = act.controlador
        ctl.refrescarYa()
        val p = ctl.vista.personajes.first()
        val arma = p.equipo.first { it.ranura == "Arma" }
        // Sin el servicio de caza nada se manda: cada orden contesta con una frase corta.
        assertEquals("No pude: espera a que entren al mapa.", ctl.pausarTodo(true))
        assertNotNull(ctl.intentarRefino("p", arma) { })
        assertNotNull(ctl.irACazar("p", roidle.app.ui.FilaMapa("prt_fild08", "Campos de Prontera", "1 k", 1.0, roidle.app.ui.Riesgo.SEGURO, null, false)))
        assertNotNull(ctl.copiarRegistro())
        assertNotNull(ctl.canjearCupon("AB"))
        // El límite de refino se guarda por personaje y pieza; el tope vuelve a «sin límite».
        ctl.cambiarLimite("p", arma, 6)
        assertEquals(6, Preferencias.limiteRefino(act, "Prueba", 1101))
        assertEquals(6, ctl.vista.personajes.first().equipo.first { it.ranura == "Arma" }.forja?.limite)
        ctl.cambiarLimite("p", arma, arma.forja!!.tope)
        assertEquals(null, Preferencias.limiteRefino(act, "Prueba", 1101))
        // Las builds de su clase y «No seguir build» al final.
        val builds = ctl.builds("p")
        assertTrue(builds.size > 1)
        assertEquals(null, builds.last().id)
        // Buscar objetos y lo que le falta.
        assertTrue(ctl.buscarObjetos("Orid").any { it.id == 984 })
        ctl.faltantes()
        assertEquals(emptyList<String>(), erroresDePantalla())
    }
}
