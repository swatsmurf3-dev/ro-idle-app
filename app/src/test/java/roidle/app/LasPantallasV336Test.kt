package roidle.app

import android.app.Activity
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import roidle.app.ui.Avanzado
import roidle.app.ui.CombateVista
import roidle.app.ui.ControlDemo
import roidle.app.ui.ControlUi
import roidle.app.ui.EstadoNav
import roidle.app.ui.Lente
import roidle.app.ui.LocalQuieto
import roidle.app.ui.MetaMapa
import roidle.app.ui.MisionVista
import roidle.app.ui.Pestana
import roidle.app.ui.RoApp
import roidle.app.ui.RoTheme
import roidle.app.ui.Seccion
import roidle.app.ui.VistaMapas
import roidle.nucleo.Cuenta
import roidle.nucleo.DatosDelJuego
import roidle.nucleo.Paso
import java.time.Duration

/**
 * v1.336, la revisión de errores del área 18 (las pantallas): lo que dicen la ficha, el bot, las misiones, Mapas, la hoja de la cuenta,
 * el cupón y «Ir a Ajustes», contra lo que hacen la app y el juego.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w396dp-h812dp-xhdpi")
class LasPantallasV336Test {

    private val ctx get() = RuntimeEnvironment.getApplication()
    private var abierta: ActivityController<out Activity>? = null

    private fun limpiarCuentas() {
        (0 until roidle.nucleo.TusGrupos.CUENTAS).forEach { Credenciales.borrarCuenta(ctx, it) }
        Credenciales.perfiles(ctx).forEach { Credenciales.borrarPerfil(ctx, it.nombre) }
        Credenciales.guardarCuentasNuevas(ctx, emptyList())
        Credenciales.guardarCuentaNuevaActual(ctx, 0L)
        Preferencias.guardarReparto(ctx, roidle.nucleo.TusGrupos.Reparto())
    }

    private fun limpiar() {
        Registro.activo = false
        Registro.paso = Paso.DETENIDO
        limpiarCuentas()
    }

    @Before fun antes() { limpiar() }

    @After fun despues() {
        abierta?.let { runCatching { it.pause().stop().destroy() } }
        abierta = null
        shadowOf(Looper.getMainLooper()).idle()
        limpiar()
    }

    private fun esperar(ms: Long = 1200) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    /** La app de verdad (su controlador), sin conectar. */
    private fun abrir(): Pair<MainActivity, EstadoNav> {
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

    /** Las pantallas con [control] (el de las capturas, con lo que cambie cada prueba). */
    private fun abrirCon(control: ControlUi, nav: EstadoNav): Activity {
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val ctl = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val act = ctl.get()
        act.setContent { CompositionLocalProvider(LocalQuieto provides true) { RoTheme { RoApp(control, nav) } } }
        abierta = ctl
        esperar(1500)
        return act
    }

    private fun nodos(act: Activity): List<SemanticsNode> {
        fun raiz(v: android.view.View): androidx.compose.ui.platform.ViewRootForTest? = when (v) {
            is androidx.compose.ui.platform.ViewRootForTest -> v
            is android.view.ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { raiz(v.getChildAt(it)) }
            else -> null
        }
        val todos = ArrayList<SemanticsNode>()
        fun recorrer(n: SemanticsNode) { todos += n; n.children.forEach { recorrer(it) } }
        raiz(act.window.decorView)?.let { recorrer(it.semanticsOwner.rootSemanticsNode) }
        return todos
    }

    private fun descripcion(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString(" ")
    private fun textos(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString(" ") { it.text }
    private fun escrito(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.EditableText)?.text
    private fun tocable(n: SemanticsNode) = n.config.contains(SemanticsActions.OnClick)

    /** Todo lo que se lee en la pantalla (descripciones y textos). */
    private fun pantalla(act: Activity) = nodos(act).flatMap { listOf(descripcion(it), textos(it)) }.filter { it.isNotBlank() }

    private fun tocarNodo(n: SemanticsNode) { n.config[SemanticsActions.OnClick].action!!.invoke(); esperar(700) }

    // ── El bot del juego en la ficha ─────────────────────────────────────────────────────────────

    /** La ficha de Arkan con su bot en el modo [modo] (0 solo básico, 1 habilidades y básico, 2 solo habilidades). */
    private fun celdaDelBot(modo: Int, conHabilidades: Boolean): String {
        val control = ControlDemo()
        control.vista = control.vista.copy(personajes = control.vista.personajes.map { p ->
            if (p.clave != "p") p else p.copy(botJuego = p.botJuego!!.copy(modoAtaque = modo, cambiado = false,
                skills = if (conHabilidades) p.botJuego!!.skills else emptyList()))
        })
        val nav = EstadoNav().apply { verPersonaje("p") }
        val act = abrirCon(control, nav)
        val celda = pantalla(act).first { it.startsWith("Bot del juego:") }
        abierta?.let { runCatching { it.pause().stop().destroy() } }
        abierta = null
        shadowOf(Looper.getMainLooper()).idle()
        return celda
    }

    @Test fun `con «Solo habilidades» y la rotacion vacia, la ficha dice que el bot no ataca`() {
        // Antes: «solo básico». En el juego, en «Solo habilidades» el bot no usa el ataque básico: sin habilidades, no ataca.
        assertEquals("Bot del juego: no ataca", celdaDelBot(2, conHabilidades = false))
        assertEquals("Bot del juego: solo básico", celdaDelBot(1, conHabilidades = false))
        assertEquals("Bot del juego: solo básico", celdaDelBot(0, conHabilidades = true))
        val conHabilidades = celdaDelBot(2, conHabilidades = true)
        assertTrue(conHabilidades, conHabilidades.matches(Regex("Bot del juego: (1 habilidad|\\d+ habilidades)")))
    }

    // ── El refino en la ayuda ────────────────────────────────────────────────────────────────────

    @Test fun `la ayuda de comprar y refinar dice hasta donde es seguro como la tabla del juego`() {
        val r = Registro.datos.refino!!
        // En este juego todas las armas (nivel 1 a 4) son seguras hasta +4, como la armadura: el +5 sale con el 48 %.
        for (nivel in 1..4) {
            val arma = DatosDelJuego.Equipo("Weapon", nivel, true)
            assertTrue("arma de nivel $nivel, +4", r.siguiente(arma, 3)!!.esSeguro)
            assertFalse("arma de nivel $nivel, +5", r.siguiente(arma, 4)!!.esSeguro)
        }
        assertFalse(r.siguiente(DatosDelJuego.Equipo("Armor", 1, true), 4)!!.esSeguro)
        val t = LoQueHaceLaApp.EXPLICA_EQUIPO
        // Antes: «arriba de +4 en armadura o de +7/+6/+5/+4 en arma puede fallar» (las del Ragnarok de siempre, no las de este juego).
        assertFalse(t, "+7/+6/+5/+4" in t)
        assertTrue(t, "arriba de +4 puede fallar y bajar un nivel" in t)
    }

    // ── Farmear el equipo ────────────────────────────────────────────────────────────────────────

    @Test fun `«Cada uno en su zona» nombra la opcion del juego en espanol`() {
        val (act, _) = abrir()
        val t = act.controlador.opcionAutomatica("farmeo", 0, 1)!!
        act.controlador.opcionAutomatica("farmeo", 0, 0)
        // Antes: «Farmar por conta própria», en portugués.
        assertFalse(t, "conta própria" in t)
        assertTrue(t, "«Farmear por mi cuenta»" in t)
    }

    // ── Las misiones ─────────────────────────────────────────────────────────────────────────────

    /** Arkan con solo una Jornada completa: la paga el juego solo (no se entrega). */
    private fun conJornadaCompleta(): ControlDemo {
        val control = ControlDemo()
        val jornada = MisionVista("j1", "Jornada de Midgard", "Jornada", 1, 1, lista = true, entregable = false,
            nota = "Completa: el juego la paga solo.")
        control.vista = control.vista.copy(personajes = control.vista.personajes.map { p ->
            if (p.clave == "p") p.copy(misiones = listOf(jornada)) else p.copy(misiones = emptyList())
        })
        return control
    }

    @Test fun `la Jornada completa no sale como lista para entregar`() {
        val act = abrirCon(conJornadaCompleta(), EstadoNav().apply { verPersonaje("p", Seccion.MISIONES) })
        val ficha = pantalla(act)
        // Antes: la cabecera decía «1 lista para entregar» y la fila no tenía «Entregar» (la celda ya decía «1 en curso»).
        assertTrue(ficha.toString(), ficha.any { it.startsWith("Misiones: 1 en curso") })
        assertFalse(ficha.toString(), ficha.any { "lista para entregar" in it })
        abierta?.let { runCatching { it.pause().stop().destroy() } }
        abierta = null
        shadowOf(Looper.getMainLooper()).idle()
        val grupo = pantalla(abrirCon(conJornadaCompleta(), EstadoNav().apply { lente = Lente.MISIONES }))
        // En la lente Misiones de Grupo: antes, «1 misión · 1 lista».
        assertTrue(grupo.toString(), grupo.any { "1 misión" in it })
        assertFalse(grupo.toString(), grupo.any { "1 misión · 1 lista" in it })
    }

    // ── La hoja de la cuenta ─────────────────────────────────────────────────────────────────────

    @Test fun `la hoja de la cuenta muestra y copia la contrasena nueva despues de cambiarla`() {
        Credenciales.guardarCuenta(ctx, 0, Cuenta("bruma_pay", "vieja111", "Bruma"))
        Credenciales.guardarCuenta(ctx, 1, Cuenta("cleo_pay", "otra2222", "Cleo"))
        val (act, nav) = abrir()
        nav.cuentas = true; nav.cuentaAbierta = "l0"
        esperar()
        assertTrue(pantalla(act).toString(), pantalla(act).any { "vieja111" in it })
        // Lo que hace «Cambiar datos» al guardar (MainActivity.dialogoCuenta): la misma cuenta y el mismo personaje, otra contraseña.
        Credenciales.guardarCuenta(act, 0, Cuenta("bruma_pay", "nueva333", "Bruma"))
        act.controlador.refrescarYa()
        esperar()
        // Antes: seguía la vieja (y «Copiar» copiaba la vieja) hasta cerrar y volver a abrir la hoja.
        assertTrue(pantalla(act).toString(), pantalla(act).any { "nueva333" in it })
        assertFalse(pantalla(act).any { "vieja111" in it })
    }

    // ── El cupón ─────────────────────────────────────────────────────────────────────────────────

    @Test fun `el cupon que no se canjea sigue escrito`() {
        val (act, nav) = abrir()
        nav.cuentas = true
        esperar()
        val campo = nodos(act).last { it.config.contains(SemanticsActions.SetText) && "Escribe el código" in textos(it) }
        campo.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString("NAVIDAD2026"))
        esperar(300)
        tocarNodo(nodos(act).last { tocable(it) && textos(it) == "Canjear" })
        assertEquals("Conéctate primero.", nav.aviso.texto)
        // Antes: el código se borraba igual, aunque no se canjeó (sin conectar, siempre).
        assertTrue(nodos(act).map { escrito(it) }.toString(), nodos(act).any { escrito(it) == "NAVIDAD2026" })
    }

    // ── «Ir a Ajustes» ───────────────────────────────────────────────────────────────────────────

    @Test fun `sin conectar, el panel del autopiloto no manda a Ajustes`() {
        val nav = EstadoNav().apply { cuentas = true; avanzado = Avanzado.AUTOPILOTO }
        val act = abrirCon(ControlDemo(activa = false), nav)
        // Antes: «Ir a Ajustes» cerraba las hojas y dejaba la app en Ajustes para cuando conectes; sin conectar no hay Ajustes.
        nodos(act).filter { tocable(it) && textos(it) == "Ir a Ajustes" }.forEach { tocarNodo(it) }
        assertEquals(Pestana.GRUPO, nav.pestana)
        assertEquals(Avanzado.AUTOPILOTO, nav.avanzado)
        assertTrue(pantalla(act).toString(), pantalla(act).any { "Ajustes › Lo que hace solo, al conectar." in it })
    }

    @Test fun `conectada, el panel del autopiloto sigue llevando a Ajustes`() {
        val nav = EstadoNav().apply { pestana = Pestana.AJUSTES; avanzado = Avanzado.AUTOPILOTO }
        val act = abrirCon(ControlDemo(), nav)
        tocarNodo(nodos(act).last { tocable(it) && textos(it) == "Ir a Ajustes" })
        assertEquals(Pestana.AJUSTES, nav.pestana)
        assertEquals(null, nav.avanzado)
    }

    // ── El resumen de tus cuentas ────────────────────────────────────────────────────────────────

    @Test fun `el resumen de tus cuentas cambia al borrar un perfil`() {
        Credenciales.guardarCuenta(ctx, 0, Cuenta("ana_pay", "clave111", "Ana"))
        Credenciales.guardarCuenta(ctx, 1, Cuenta("cleo_pay", "clave222", "Cleo"))
        assertNotNull(Credenciales.guardarPerfil(ctx, "Viejo"))
        Credenciales.borrarCuenta(ctx, 1)
        val (act, nav) = abrir()
        nav.cuentas = true
        esperar()
        assertTrue(pantalla(act).toString(), pantalla(act).any { "2 cuentas: 1 en la app y 1 sin usar" in it })
        Credenciales.borrarPerfil(act, "Viejo")
        act.controlador.refrescarYa()
        esperar()
        // Antes: seguía «2 cuentas…» (la del perfil borrado) aunque «Como lista» ya copiaba una.
        assertTrue(pantalla(act).toString(), pantalla(act).any { it == "1 cuenta en la app" || "1 cuenta en la app" in it })
    }

    // ── Mapas: lo medido aquí ────────────────────────────────────────────────────────────────────

    /** Vesper (juega sola, en otro mapa) murió 3 veces en 50 min; el grupo de Arkan, 1 vez en 25 min (la de Bruma). */
    private fun conVesperMuerta(): ControlDemo {
        val control = ControlDemo()
        control.vista = control.vista.copy(personajes = control.vista.personajes.map { p ->
            if (p.clave == "a1") p.copy(combate = CombateVista(true, muertes = 3, minutos = 50)) else p
        })
        return control
    }

    @Test fun `«Medido aqui» cuenta las muertes de los que cazan ahi y no las de quien juega sola en otro mapa`() {
        val act = abrirCon(conVesperMuerta(), EstadoNav().apply { pestana = Pestana.MAPAS })
        val textos = pantalla(act)
        // Antes: «Medido aquí: 4 muertes en 50 min.» (las de todos los personajes de la app).
        assertTrue(textos.toString(), textos.any { "Medido aquí: 1 muerte en 25 min." in it })
        assertFalse(textos.toString(), textos.any { "4 muertes" in it })
    }

    // ── Mapas: para quién, en «Buscar» ───────────────────────────────────────────────────────────

    /** Cada uno caza por su lado (sin grupo): Mapas ofrece elegir para quién. */
    private fun cadaUnoPorSuLado(): ControlUi {
        val base = ControlDemo()
        return object : ControlUi by base {
            override fun mapas(clave: String?, meta: MetaMapa): VistaMapas =
                base.mapas(clave, meta).copy(paraQuien = "Para ${base.vista.personajes.firstOrNull { it.clave == clave }?.nombre ?: "Arkan"}", grupo = false)
        }
    }

    private fun chipsDeVesper(act: Activity) = nodos(act).count { tocable(it) && textos(it) == "Vesper" }

    @Test fun `en «Buscar», cada uno sigue con su chip al volver a Mapas`() {
        val nav = EstadoNav().apply { pestana = Pestana.MAPAS }
        val act = abrirCon(cadaUnoPorSuLado(), nav)
        val conChips = chipsDeVesper(act)
        nav.meta = MetaMapa.OBJETO
        esperar()
        assertEquals(conChips, chipsDeVesper(act))
        nav.ir(Pestana.GRUPO)
        esperar()
        nav.ir(Pestana.MAPAS)
        esperar()
        // Antes: al volver a la pestaña ya en «Buscar», se olvidaba que cada uno caza por su lado y no había chips para elegir.
        assertEquals(conChips, chipsDeVesper(act))
    }
}
