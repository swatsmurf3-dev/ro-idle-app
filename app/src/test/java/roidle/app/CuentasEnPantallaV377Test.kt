package roidle.app

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowChoreographer
import com.github.takahirom.roborazzi.captureRoboImage
import roidle.app.ui.Avanzado
import roidle.app.ui.CredencialVista
import roidle.app.ui.EstadoNav
import roidle.app.ui.LocalQuieto
import roidle.app.ui.QuienVista
import roidle.app.ui.RoApp
import roidle.app.ui.RoTheme
import roidle.app.ui.TusGruposVista
import roidle.nucleo.Cuenta
import roidle.nucleo.Paso
import roidle.nucleo.Personaje
import roidle.nucleo.TusGrupos
import java.time.Duration

/**
 * v1.377 (Angel, 26-dic: «que al guardar los grupos o cuentas etc aparezcan mejor por qué personaje es su nivel y clase, se me hace más sencillo»), con la
 * app de verdad y sin conectarla: cada cuenta guardada se ve por su personaje, su clase y su nivel de la última vez que entró, en la pantalla de conectar,
 * en Cuentas y grupos, en los perfiles y en lo que se copia y se pega. La que todavía no entró, como antes: su nombre escrito o su usuario.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w396dp-h1700dp-xhdpi")
class CuentasEnPantallaV377Test {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private var abierta: ActivityController<MainActivity>? = null

    private fun deCero() {
        Registro.activo = false; Registro.paso = Paso.DETENIDO; Registro.nombrePersonaje = ""; Registro.clase = null; Registro.mapaActual = ""
        Acompanantes.lista.clear()
        Registro.olvidarUltimas()
        (0 until TusGrupos.CUENTAS).forEach { Credenciales.borrarCuenta(ctx, it) }
        Credenciales.perfiles(ctx).forEach { Credenciales.borrarPerfil(ctx, it.nombre) }
        Credenciales.guardarCuentasNuevas(ctx, emptyList()); Credenciales.guardarCuentaNuevaActual(ctx, 0L)
        Credenciales.anotarPersonajes(ctx) { roidle.nucleo.PersonajesVistos() }
        Preferencias.guardarReparto(ctx, TusGrupos.Reparto()); Preferencias.guardarDeTodosLosGrupos(ctx, "", null)
    }

    @Before fun antes() = deCero()

    /** Cierra la pantalla y vacía la cola antes de la siguiente (como [AppRealTest]). */
    @After fun despues() {
        abierta?.let { runCatching { it.pause().stop().destroy() } }
        abierta = null
        shadowOf(Looper.getMainLooper()).idle()
        deCero()
    }

    private fun esperar(ms: Long = 1200) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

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

    private fun capturar(act: MainActivity, nombre: String) = act.window.decorView.captureRoboImage("build/capturas/$nombre.png")

    private fun vistas(v: View): List<View> = if (v is ViewGroup) listOf(v) + (0 until v.childCount).flatMap { vistas(v.getChildAt(it)) } else listOf(v)

    /** Los textos de la pantalla (de Compose), en su orden. */
    private fun textos(act: MainActivity): List<String> {
        fun raiz(v: View): ViewRootForTest? = when (v) {
            is ViewRootForTest -> v
            is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { raiz(v.getChildAt(it)) }
            else -> null
        }
        val todos = ArrayList<String>()
        fun recorrer(n: SemanticsNode) { n.config.getOrNull(SemanticsProperties.Text)?.forEach { todos += it.text }; n.children.forEach { recorrer(it) } }
        raiz(act.window.decorView)?.let { recorrer(it.semanticsOwner.unmergedRootSemanticsNode) }
        return todos
    }

    /** Los textos de un panel de antes (de vistas de Android) o de un diálogo. */
    private fun deVistas(v: View) = vistas(v).filterIsInstance<TextView>().filter { it !is EditText && it.isShown }.map { it.text.toString() }

    private fun dialogo() = ShadowAlertDialog.getLatestAlertDialog()!!
    private fun mensaje() = shadowOf(dialogo()).message.toString()

    private fun pj(ranura: Int, nombre: String, clase: Int, nivel: Int) = Personaje(100L + ranura, ranura, nombre, clase, nivel, 40, 0, "prontera", 1, 1, 1, 1, 1, 1)

    /** Lo que el juego mostró la última vez que entró la cuenta [usuario]. */
    private fun entro(usuario: String, vararg p: Personaje) = Credenciales.anotarPersonajes(ctx) { it.conLista(usuario, p.toList(), entera = true) }

    /** Cuatro cuentas: Arkan por su nombre, Bruma en blanco (el primero), Lumen por su espacio y una que todavía no entró. */
    private fun cuatro() {
        Credenciales.guardarCuenta(ctx, 0, Cuenta("arkan_pay", "x0", "Arkan"))
        Credenciales.guardarCuenta(ctx, 1, Cuenta("bruma_pay", "x1", ""))
        Credenciales.guardarCuenta(ctx, 2, Cuenta("lumen_pay", "x2", "1"))
        Credenciales.guardarCuenta(ctx, 3, Cuenta("nueva_pay", "x3", ""))
        entro("arkan_pay", pj(0, "Otro", 1, 12), pj(1, "Arkan", 7, 78))
        entro("bruma_pay", pj(2, "Noche", 6, 9), pj(0, "Bruma", 8, 74))
        entro("lumen_pay", pj(0, "Vesper", 24, 40), pj(1, "Lumen", 11, 61))
    }

    private fun sinErrores() = assertEquals(emptyList<String>(), Registro.bitacora(400).lines().filter { "Pantalla:" in it })

    @Test
    fun cuentasYGruposSinConectar() {
        cuatro()
        val (act, nav) = abrir()
        val c = act.controlador
        fun cuentas() = c.also { it.refrescarYa() }.vista.grupos!!.cuentas
        fun cada() = cuentas().map { listOf(it.nombre, it.detalle, it.icono) }

        assertEquals(listOf(listOf("Arkan", "Caballero · Nv 78", "sword"), listOf("Bruma", "Sacerdote · Nv 74", "cross"), listOf("Lumen", "Cazador · Nv 61", "target"),
            listOf("nueva_pay", "Guardada", "user")), cada())
        assertEquals("Grupo 1 · sigue a Arkan", cuentas()[1].queHace)
        assertEquals(QuienVista("Arkan", "Caballero · Nv 78", "sword", lider = true), cuentas()[0].renglon)
        assertEquals(QuienVista("nueva_pay"), cuentas()[3].renglon)

        // La pantalla de conectar: cada una en su renglón, con quien lleva el grupo primero.
        val alConectar = textos(act)
        assertEquals(listOf("Grupo 1", "Arkan · Caballero · Nv 78", "Bruma · Sacerdote · Nv 74", "Lumen · Cazador · Nv 61", "nueva_pay"),
            alConectar.dropWhile { it != "Grupo 1" }.take(5))
        capturar(act, "26-real-conectar-con-cuentas")

        // Una sola y otra apagada: también con su clase y su nivel.
        c.grupoDeCuenta(1, TusGruposVista.SOLA); c.grupoDeCuenta(2, TusGruposVista.APAGADA)
        assertEquals(listOf("Arkan", "nueva_pay", "Bruma", "Lumen"), cuentas().map { it.nombre })
        assertEquals(listOf("Caballero · Nv 78", "Guardada", "Sacerdote · Nv 74", "Cazador · Nv 61"), cuentas().map { it.detalle })
        esperar(300)
        val otraVez = textos(act)
        assertEquals(listOf("Sola", "Bruma · Sacerdote · Nv 74", "Apagada", "Lumen · Cazador · Nv 61", "No se conecta"), otraVez.dropWhile { it != "Sola" }.take(5))

        // Con la app conectada y ella no: lo que se sabe, y que no está. La apagada, sin decirlo (ya está en «No se conectan»).
        Registro.activo = true
        assertEquals(listOf("Caballero · Nv 78", "Sin conectar", "Sacerdote · Nv 74 · sin conectar", "Cazador · Nv 61"),
            cuentas().map { it.detalle }.toMutableList().also { it[0] = it[0].removeSuffix(" · sin conectar") })
        Registro.activo = false

        // La hoja de una cuenta: dónde juega, con las otras de cada grupo una por renglón; y la del grupo, con sus casillas.
        c.grupoDeCuenta(1, 1); c.grupoDeCuenta(2, 1)
        nav.cuentas = true; nav.cuentaAbierta = "l1"; esperar()
        val hoja = textos(act).let { l -> l.drop(l.indexOf("¿DÓNDE JUEGA?")) }
        assertEquals(listOf("Grupo 1", "Arkan · Caballero · Nv 78", "Lumen · Cazador · Nv 61", "nueva_pay"), hoja.drop(1).take(4))
        capturar(act, "26b-real-cuenta-abierta")
        nav.cuentaAbierta = null; nav.grupoAbierto = 1; esperar()
        val delGrupo = textos(act).let { l -> l.drop(l.indexOf("SUS CUENTAS")) }
        assertTrue(delGrupo.toString(), delGrupo.containsAll(listOf("Caballero · Nv 78 · En este grupo · lo lleva", "Sacerdote · Nv 74 · En este grupo", "Guardada · En este grupo")))
        capturar(act, "26c-real-editar-grupo")
        // «Builds que van juntas» necesita que estén conectadas; no dice que no sabe su clase, que está ahí arriba.
        nav.grupoAbierto = null; esperar(600)
        val juntas = textos(act).let { l -> l.drop(l.indexOf("Builds que van juntas")) }
        assertEquals(listOf("Conecta 2 cuentas del grupo o más para ver qué builds les van juntas.", "Crear grupo"), juntas.drop(1).take(2))
        sinErrores()
    }

    @Test
    fun mientrasEntraSeVePorSuPersonaje() {
        cuatro()
        Registro.activo = true; Registro.paso = Paso.CUENTA
        Acompanantes.lista += Acompanante(0).apply { paso = Paso.PERSONAJES }
        Acompanantes.lista += Acompanante(2).apply { paso = Paso.CUENTA }
        val (act, _) = abrir()
        fun quienes() = act.controlador.also { it.refrescarYa() }.vista.personajes.map { listOf(it.nombre, it.claseNombre, it.nivelBase, it.icono) }
        // Antes, «Cuenta 1», «Cuenta 2» y «Cuenta 4» sin clase ni nivel. La que nunca entró, igual que antes: su usuario no se muestra en Inicio.
        assertEquals(listOf(listOf("Arkan", "Caballero", 78, "sword"), listOf("Bruma", "Sacerdote", 74, "cross"), listOf("Cuenta 4", "", null, "user")), quienes())
        // Llega su ficha: manda lo de ahora (subió de nivel jugando a mano), y mientras no llega el nivel, el que se sabía.
        val a = Acompanantes.de(0)!!
        a.nombre = "Bruma"; a.claseId = 4009; a.paso = Paso.CAZANDO
        assertEquals(listOf("Bruma", "Sumo Sacerdote", 74, "cross"), quienes()[1])
        a.aplicar(roidle.nucleo.Evento.Parametro("Nivel base", 76L))
        assertEquals(listOf("Bruma", "Sumo Sacerdote", 76, "cross"), quienes()[1])
        // Es otra (cambiaste las cuentas de lugar y todavía sigue la de antes): no le pone la clase ni el nivel de la que está guardada ahí.
        val b = Acompanantes.de(2)!!
        entro("nueva_pay", pj(0, "Selene", 9, 88))
        b.nombre = "Kaelion"
        assertEquals(listOf("Kaelion", "", null, "user"), quienes()[2])
        b.nombre = ""
        assertEquals(listOf("Selene", "Hechicero", 88, "wand-sparkles"), quienes()[2])
        sinErrores()
    }

    @Test
    fun losPerfilesPorPersonaje() {
        cuatro()
        Preferencias.guardarReparto(ctx, TusGrupos.Reparto(listOf(1, 1, TusGrupos.SOLA, TusGrupos.APAGADA, 1, 1),
            listOf(TusGrupos.Grupo(1, "Los de Payon", lider = 1))))
        assertNotNull(Credenciales.guardarPerfil(ctx, "Farmeo"))
        val (act, nav) = abrir()
        val c = act.controlador
        val farmeo = listOf(QuienVista("Bruma", "Sacerdote · Nv 74", "cross", lider = true, titulo = "Los de Payon"), QuienVista("Arkan", "Caballero · Nv 78", "sword"),
            QuienVista("Lumen", "Cazador · Nv 61", "target", titulo = "Sola"), QuienVista("nueva_pay", titulo = "No se conecta"))
        c.vista.perfiles.single().let { p ->
            assertEquals("1 grupo de 2 · 1 sola · 1 apagada", p.detalle)
            assertEquals(farmeo, p.cuentas)
            assertTrue(p.enUso)
        }
        // El equipo de ahora cambia; el del perfil sigue diciendo quiénes son.
        listOf(1, 2, 3).forEach { Credenciales.borrarCuenta(ctx, it) }
        c.refrescarYa()
        assertEquals(farmeo, c.vista.perfiles.single().cuentas)
        assertFalse(c.vista.perfiles.single().enUso)
        nav.cuentas = true; esperar()
        val enPantalla = textos(act).let { l -> l.drop(l.indexOf("Farmeo")) }
        assertEquals(listOf("Farmeo", "1 grupo de 2 · 1 sola · 1 apagada", "Cargar", "Los de Payon", "Bruma · Sacerdote · Nv 74", "Arkan · Caballero · Nv 78", "Sola",
            "Lumen · Cazador · Nv 61", "No se conecta", "nueva_pay"), enPantalla.take(10))
        capturar(act, "26d-real-perfiles")

        // «Cargar»: el diálogo dice quiénes entran, y a quiénes reemplazan si no están guardados.
        assertNull(c.cargarPerfil("Farmeo")); esperar(300)
        assertEquals("1 grupo de 2 · 1 sola · 1 apagada:\nLos de Payon\n•  Bruma · Sacerdote · Nv 74 · lleva el grupo\n•  Arkan · Caballero · Nv 78\nSola\n•  Lumen · Cazador · Nv 61\n" +
            "No se conecta\n•  nueva_pay\n\nSus cuentas y sus grupos toman el lugar de los de ahora.\n\nOjo: el equipo de ahora no está guardado en ningún perfil. " +
            "Guárdalo antes si lo vas a querer:\nLos de Payon\n•  Arkan · Caballero · Nv 78", mensaje())
        assertFalse("las contraseñas, nunca", "x0" in mensaje() || "x1" in mensaje())
        dialogo().dismiss()

        // «Guardar y editar perfiles»: el equipo de ahora y cada perfil, por renglones.
        nav.cuentas = false; nav.avanzado = Avanzado.PERFILES; esperar()
        val panel = deVistas(act.window.decorView)
        assertTrue(panel.toString(), panel.containsAll(listOf("Los de Payon\n•  Arkan · Caballero · Nv 78", "Farmeo", "1 grupo de 2 · 1 sola · 1 apagada",
            "Los de Payon\n•  Bruma · Sacerdote · Nv 74 · lleva el grupo\n•  Arkan · Caballero · Nv 78\nSola\n•  Lumen · Cazador · Nv 61\nNo se conecta\n•  nueva_pay")))
        capturar(act, "26e-real-panel-de-perfiles")
        nav.avanzado = null; esperar(300)
        sinErrores()
    }

    @Test
    fun lasQueSeCopianYSePegan() {
        cuatro()
        // Otra en un perfil (no está en la app), una creada con la app sin usar y otra sin personaje.
        val actual = (0..3).map { Credenciales.cuenta(ctx, it) }
        Credenciales.guardarCuenta(ctx, 4, Cuenta("noche_pay", "x4", "Selene")); entro("noche_pay", pj(0, "Selene", 4010, 91))
        assertNotNull(Credenciales.guardarPerfil(ctx, "Noche")); Credenciales.borrarCuenta(ctx, 4)
        assertEquals(actual, (0..3).map { Credenciales.cuenta(ctx, it) })
        fun creada(n: Int, conPersonaje: Boolean) = roidle.nucleo.CuentasNuevas.generar(kotlin.random.Random(n), true, 1_765_900_000_000L + n, "a@b.co")
            .copy(creada = 1_765_900_100_000L + n, conPersonaje = conPersonaje)
        val lista = creada(5, true); val sinPersonaje = creada(6, false)
        Credenciales.guardarCuentasNuevas(ctx, listOf(lista, sinPersonaje))
        Credenciales.anotarPersonajes(ctx) { it.conCreado(lista.usuario, lista.personaje, 0) }

        val (act, nav) = abrir()
        val c = act.controlador
        assertEquals("7 cuentas: 4 en la app y 3 sin usar", c.resumenDeCuentas())
        assertEquals(listOf(QuienVista("Arkan", "Caballero · Nv 78", "sword"), QuienVista("Bruma", "Sacerdote · Nv 74", "cross"), QuienVista("Lumen", "Cazador · Nv 61", "target"),
            QuienVista("nueva_pay"), QuienVista(lista.personaje, "Principiante · Nv 1 · sin usar"), QuienVista(sinPersonaje.usuario, "falta su personaje"),
            QuienVista("Selene", "Gran Hechicero · Nv 91 · en el perfil «Noche»", "wand-sparkles")), c.cuentasParaCopiar())
        nav.cuentas = true; esperar()
        val tarjeta = textos(act).let { l -> l.drop(l.indexOf("7 cuentas: 4 en la app y 3 sin usar")) }
        assertEquals(listOf("Arkan · Caballero · Nv 78", "Bruma · Sacerdote · Nv 74", "Lumen · Cazador · Nv 61", "nueva_pay", "${lista.personaje} · Principiante · Nv 1 · sin usar",
            "${sinPersonaje.usuario} · falta su personaje", "Selene · Gran Hechicero · Nv 91 · en el perfil «Noche»", "Como lista"), tarjeta.drop(2).take(8))
        capturar(act, "26f-real-guardar-cuentas")
        nav.cuentas = false; esperar(300)

        // Lo copiado: el personaje de verdad (no «el primero» ni su espacio), su clase y su nivel; y de vuelta, las mismas cuentas.
        c.copiarCuentas(tabla = false)
        val bloques = CuentasEnTexto.copiado(act).split("\n\n").drop(1)
        assertEquals(listOf("1. Arkan · Caballero · Nv 78\nCuenta 1 · Grupo 1\nUsuario: arkan_pay\nContraseña: x0\nPersonaje: Arkan",
            "2. Bruma · Sacerdote · Nv 74\nCuenta 2 · Grupo 1\nUsuario: bruma_pay\nContraseña: x1\nPersonaje: Bruma",
            "3. Lumen · Cazador · Nv 61\nCuenta 3 · Grupo 1\nUsuario: lumen_pay\nContraseña: x2\nPersonaje: Lumen",
            "4. Cuenta 4 · Grupo 1\nUsuario: nueva_pay\nContraseña: x3\nPersonaje: (el primero de la cuenta)"), bloques.take(4))
        assertEquals(listOf(CredencialVista("arkan_pay", "x0", "Arkan"), CredencialVista("bruma_pay", "x1", "Bruma"), CredencialVista("lumen_pay", "x2", "Lumen"),
            CredencialVista("nueva_pay", "x3", "")), c.cuentasCopiadas().take(4))
        c.copiarCuentas(tabla = true)
        assertEquals("arkan_pay\tx0\tArkan\tCaballero\t78\tCuenta 1 · Grupo 1\t\t\t\t", CuentasEnTexto.copiado(act).split('\n')[1])

        // «Pegar» con varias: se elige por su personaje (con su usuario debajo); la que no se sabe, por su usuario.
        nav.copiadas = listOf(CredencialVista("bruma_pay", "x1", ""), CredencialVista("ajena_pay", "zz", "3"), CredencialVista("otra_pay", "zz"), CredencialVista("cuarta_pay", "zz", "Kaelion"))
        nav.crearPersonaje = true; esperar()
        val paraElegir = textos(act).let { l -> l.drop(l.indexOf("En lo copiado hay 4 cuentas: ¿cuál pongo?") + 1) }
        assertEquals(listOf("Bruma", "Sacerdote · Nv 74 · bruma_pay", "ajena_pay", "El personaje del espacio 3", "otra_pay", "El primer personaje de la cuenta", "Kaelion", "cuarta_pay"),
            paraElegir.take(8))
        sinErrores()
    }

    @Test
    fun conMuchasSeVenLasPrimeras() {
        cuatro()
        // Seis en la app y otras seis en un perfil: se ven ocho y cuántas más hay (al copiar van las doce).
        (4..5).forEach { Credenciales.guardarCuenta(ctx, it, Cuenta("c$it", "x", "Hoy$it")) }
        val hoy = (0..5).map { Credenciales.cuenta(ctx, it) }
        (0..5).forEach { Credenciales.guardarCuenta(ctx, it, Cuenta("p$it", "x", "Ayer$it")) }
        assertNotNull(Credenciales.guardarPerfil(ctx, "Ayer"))
        hoy.forEachIndexed { l, x -> Credenciales.guardarCuenta(ctx, l, x) }
        val (act, nav) = abrir()
        assertEquals(12, act.controlador.cuentasParaCopiar().size)
        nav.cuentas = true; esperar()
        val tarjeta = textos(act).let { l -> l.drop(l.indexOf("12 cuentas: 6 en la app y 6 sin usar") + 2) }
        assertEquals(listOf("Hoy4", "Hoy5", "Ayer0 · en el perfil «Ayer»", "Ayer1 · en el perfil «Ayer»", "y 4 más", "Como lista"), tarjeta.drop(4).take(6))
        sinErrores()
    }

    @Test
    fun losDialogosPorPersonaje() {
        cuatro()
        val (act, _) = abrir()
        val c = act.controlador
        // «Líder en navegador»: qué cuentas conecta la app, cada una con su clase, su nivel y dónde juega.
        assertNull(c.conectarConLiderEnNavegador()); esperar(300)
        val opciones = dialogo().listView.adapter.let { a -> (0 until a.count).map { a.getItem(it).toString() } }
        assertEquals(listOf("Arkan · Caballero · Nv 78 · Grupo 1", "Bruma · Sacerdote · Nv 74 · Grupo 1", "Lumen · Cazador · Nv 61 · Grupo 1", "nueva_pay · Grupo 1"), opciones)
        dialogo().dismiss()
        // «Cambiar datos» y «Quitar de la app», por su personaje aunque «Personaje» esté en blanco.
        assertNull(c.cambiarCuenta(1)); esperar(300)
        assertEquals("Cambiar Bruma", shadowOf(dialogo()).title.toString())
        dialogo().dismiss()
        assertNull(c.quitarCuenta(2)); esperar(300)
        assertEquals("Quitar a Lumen", shadowOf(dialogo()).title.toString())
        dialogo().dismiss()
        // «Agregar cuenta» › «Pegar»: la que ya se conoce de un perfil o de antes, por su personaje.
        entro("vieja_pay", pj(0, "Selene", 9, 88))
        CuentasEnTexto.copiar(act, "vieja_pay:Clave9876", sensible = true)
        assertNull(c.agregarCuenta()); esperar(300)
        val d = dialogo()
        d.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).performClick()
        val dice = deVistas(d.window!!.decorView)
        assertTrue(dice.toString(), "Pegada de lo copiado: Selene (Hechicero Nv 88)." in dice)
        d.dismiss()
        sinErrores()
    }
}
