package roidle.app

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowChoreographer
import roidle.app.ui.EstadoNav
import roidle.app.ui.LocalQuieto
import roidle.app.ui.RoApp
import roidle.app.ui.RoTheme
import roidle.nucleo.Cuenta
import roidle.nucleo.Paso
import roidle.nucleo.Personaje
import roidle.nucleo.TusGrupos
import java.time.Duration

/** Lo que comparten las pruebas de un grupo en dos teléfonos con la app de verdad y sin conectarla (v1.385 y v1.386): abrirla, leerla, tocarla y sus cuatro cuentas. */
abstract class DosTelefonosEnLaApp {
    protected val ctx get() = RuntimeEnvironment.getApplication()
    private var abierta: ActivityController<MainActivity>? = null

    protected open fun deCero() {
        Registro.activo = false; Registro.paso = Paso.DETENIDO; Registro.nombrePersonaje = ""; Registro.clase = null; Registro.mapaActual = ""; Registro.grupo = null
        ConOtroTelefono.olvidar()
        Acompanantes.lista.clear()
        Registro.olvidarUltimas()
        (0 until TusGrupos.CUENTAS).forEach { Credenciales.borrarCuenta(ctx, it) }
        Credenciales.anotarPersonajes(ctx) { roidle.nucleo.PersonajesVistos() }
        Preferencias.guardarReparto(ctx, TusGrupos.Reparto())
    }

    @Before fun antes() = deCero()

    /** Cierra la pantalla y vacía la cola antes de la siguiente (como [AppRealTest]). */
    @After fun despues() {
        abierta?.let { runCatching { it.pause().stop().destroy() } }
        abierta = null
        shadowOf(Looper.getMainLooper()).idle()
        deCero()
    }

    protected fun esperar(ms: Long = 1200) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    protected fun abrir(): Pair<MainActivity, EstadoNav> {
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val ctl = Robolectric.buildActivity(MainActivity::class.java).create()
        val act = ctl.get()
        val nav = EstadoNav()
        act.setContent { CompositionLocalProvider(LocalQuieto provides true) { RoTheme { RoApp(act.controlador, nav) } } }
        ctl.start().postCreate(null).resume().visible()
        abierta = ctl
        esperar()
        return act to nav
    }

    protected fun nodos(act: MainActivity, unidos: Boolean = true): List<SemanticsNode> {
        fun raiz(v: View): ViewRootForTest? = when (v) {
            is ViewRootForTest -> v
            is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { raiz(v.getChildAt(it)) }
            else -> null
        }
        val todos = ArrayList<SemanticsNode>()
        fun recorrer(n: SemanticsNode) { todos += n; n.children.forEach { recorrer(it) } }
        raiz(act.window.decorView)?.semanticsOwner?.let { recorrer(if (unidos) it.rootSemanticsNode else it.unmergedRootSemanticsNode) }
        return todos
    }
    protected fun suTexto(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString(" ") { it.text }
    protected fun suDescripcion(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString(" ")
    protected fun textos(act: MainActivity) = nodos(act, unidos = false).map { suTexto(it) }.filter { it.isNotEmpty() }
    protected fun tocar(act: MainActivity, que: String) {
        val n = nodos(act).lastOrNull { it.config.contains(SemanticsActions.OnClick) && (suTexto(it) == que || suDescripcion(it) == que) }
            ?: error("No está «$que»: ${textos(act)}")
        n.config[SemanticsActions.OnClick].action!!.invoke(); esperar(700)
    }
    protected fun apagado(act: MainActivity, boton: String) =
        nodos(act).last { it.config.contains(SemanticsActions.OnClick) && suTexto(it) == boton }.config.contains(SemanticsProperties.Disabled)
    protected fun escribir(act: MainActivity, campo: String, texto: String) {
        nodos(act).last { it.config.contains(SemanticsActions.SetText) && suDescripcion(it) == campo }.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(texto))
        esperar(300)
    }

    /** Las cuatro cuentas, en los dos teléfonos: Arkan, Bruma, Lumen y Vesper. */
    protected fun cuatro() = listOf("Arkan" to 7, "Bruma" to 8, "Lumen" to 11, "Vesper" to 24).forEachIndexed { i, (nombre, clase) ->
        Credenciales.guardarCuenta(ctx, i, Cuenta("cuenta$i", "x$i", nombre))
        Credenciales.anotarPersonajes(ctx) { it.conLista("cuenta$i", listOf(Personaje(100L + i, 0, nombre, clase, 70 + i, 40, 0, "prontera", 1, 1, 1, 1, 1, 1)), entera = true) }
    }

    protected fun reparto() = Preferencias.reparto(ctx)
    protected fun sinErrores() {
        assertEquals(emptyList<String>(), Registro.bitacora(400).lines().filter { "Pantalla:" in it })
        // La contraseña del grupo no va al registro (se comparte en los informes).
        assertFalse("la contraseña del grupo no va al registro", "482913" in Registro.bitacora(400))
    }
}
