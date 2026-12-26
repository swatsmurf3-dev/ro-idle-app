package roidle.app

import android.os.Looper
import android.widget.LinearLayout
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
import androidx.compose.ui.semantics.getOrNull
import roidle.app.ui.Avanzado
import roidle.app.ui.EstadoCreacion
import roidle.app.ui.NuevoPersonajeVista
import roidle.app.ui.NumeroDeParte
import roidle.app.ui.EstadoNav
import roidle.app.ui.LocalQuieto
import roidle.app.ui.MetaMapa
import roidle.app.ui.OpcionesDeParte
import roidle.app.ui.Pestana
import roidle.app.ui.RoApp
import roidle.app.ui.RoTheme
import roidle.app.ui.FuenteCaza
import roidle.app.ui.PilotoMision
import roidle.app.ui.Seccion
import roidle.app.ui.Lente
import roidle.app.ui.TipoObjetivo
import roidle.app.ui.CreacionVista
import roidle.app.ui.CredencialVista
import roidle.app.ui.EstadoCuentaNueva
import roidle.nucleo.Cuenta
import roidle.nucleo.CrearPersonaje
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

    /** La EXP ganada de la principal desde que conectó (la pone el servicio con lo que manda el juego). */
    private fun ponerExpGanada(v: Double) = Registro::class.java.getDeclaredField("expGanada").apply { isAccessible = true }.setDouble(null, v)

    private fun limpiar() {
        Registro.activo = false
        Registro.paso = Paso.DETENIDO
        Registro.nombrePersonaje = ""
        Registro.clase = null
        Registro.mochila = emptyList()
        Registro.config = null
        synchronized(Registro) { parametros().clear() }
        Autopiloto.mapaFijado = null
        Autopiloto.calculadoEn = 0L
        Autopiloto.acciones = emptyList()
        Autopiloto.pospuestas.clear()
        Registro.olvidarUltimas()
        Registro.objetoBuscado = null
        Registro.mapaActual = ""
        Autopiloto.modo = Autopiloto.Modo.AUTO
        Autopiloto.progresionEquipo = true
        Registro.misiones = null
        Registro.pase = null
        Registro.piloto.limpiar()
        Registro.pilotoMision = null
        Registro.pilotoTexto = ""
        Registro.hallazgos.vaciar()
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

    /**
     * Los nodos de la pantalla (v1.301), como los ve el lector de pantalla: para tocar, escribir y pulsar «Listo» como el jugador, sin la
     * biblioteca de pruebas de Compose. Las hojas van después de la pantalla de abajo: [ultimo] da el de la hoja abierta.
     */
    private fun nodos(act: MainActivity): List<androidx.compose.ui.semantics.SemanticsNode> {
        fun raiz(v: android.view.View): androidx.compose.ui.platform.ViewRootForTest? = when (v) {
            is androidx.compose.ui.platform.ViewRootForTest -> v
            is android.view.ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { raiz(v.getChildAt(it)) }
            else -> null
        }
        val todos = ArrayList<androidx.compose.ui.semantics.SemanticsNode>()
        fun recorrer(n: androidx.compose.ui.semantics.SemanticsNode) { todos += n; n.children.forEach { recorrer(it) } }
        raiz(act.window.decorView)?.let { recorrer(it.semanticsOwner.rootSemanticsNode) }
        return todos
    }

    private fun descripcion(n: androidx.compose.ui.semantics.SemanticsNode) =
        n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription).orEmpty().joinToString(" ")

    private fun textos(n: androidx.compose.ui.semantics.SemanticsNode) =
        n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text).orEmpty().joinToString(" ") { it.text }

    /** El último nodo (el de la hoja abierta, si hay una) que cumple [que]. */
    private fun ultimo(act: MainActivity, que: (androidx.compose.ui.semantics.SemanticsNode) -> Boolean) =
        nodos(act).lastOrNull(que) ?: error("No está en la pantalla: " + nodos(act).map { descripcion(it) + "|" + textos(it) }.filter { it != "|" })

    /** Toca el último nodo tocable que cumple [que]. */
    private fun tocar(act: MainActivity, que: (androidx.compose.ui.semantics.SemanticsNode) -> Boolean) {
        val n = ultimo(act) { it.config.contains(androidx.compose.ui.semantics.SemanticsActions.OnClick) && que(it) }
        n.config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action!!.invoke()
        esperar(700)
    }

    /** Escribe [texto] en el campo descrito como [campo] (lo reemplaza). */
    private fun escribir(act: MainActivity, campo: String, texto: String) {
        val n = ultimo(act) { it.config.contains(androidx.compose.ui.semantics.SemanticsActions.SetText) && descripcion(it) == campo }
        n.config[androidx.compose.ui.semantics.SemanticsActions.SetText].action!!.invoke(androidx.compose.ui.text.AnnotatedString(texto))
        esperar(300)
    }

    /** «Listo» en el teclado, en el campo descrito como [campo]. */
    private fun listo(act: MainActivity, campo: String) {
        val n = ultimo(act) { it.config.contains(androidx.compose.ui.semantics.SemanticsActions.OnImeAction) && descripcion(it) == campo }
        n.config[androidx.compose.ui.semantics.SemanticsActions.OnImeAction].action!!.invoke()
        esperar(700)
    }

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
        // Once interruptores (v1.204; v1.207, el del armazém; v1.209, el de la Culinária; v1.222, el de la Torre; v1.223, el de farmear el
        // equipo; v1.275, el de las misiones solas; v1.279, el del Peco Peco): el mapa y las pociones van con el modo, ya no con un interruptor
        // que era el mismo modo.
        // v1.335: el de las Monedas de MVP. v1.341: el de las pociones de velocidad.
        assertEquals(listOf("equipo", "armazem", "culinaria", "velocidad", "montura", "album", "codex", "pracas", "monedas", "torre", "misiones", "pase", "cartas", "farmeo"), v.botApp.partes.map { it.clave })
        assertTrue(v.botApp.partes.all { it.explicacion.isNotBlank() })
        capturar(act, "20-real-conectar")
        assertEquals(emptyList<String>(), erroresDePantalla())
    }

    /**
     * Crear personaje en la pantalla de inicio (v1.256), con la app de verdad y sin red: lo que revisa antes de entrar a la cuenta (la
     * cuenta y el nombre, con los textos del juego) y que conectada no entra. «Crear cuenta» (v1.259): [crearCuentaConDatosInventados].
     */
    @Test
    fun crearPersonajeRevisaAntesDeEntrar() {
        val (act, nav) = abrir()
        val c = act.controlador
        val nuevo = NuevoPersonajeVista("Nyx_Arcana", femenino = true, peinado = 7, color = 3)
        assertEquals("Escribe arriba el usuario y la contraseña de la cuenta.", c.crearPersonaje("", "", nuevo))
        assertEquals("El nombre no puede tener espacios.", c.crearPersonaje("angel", "secreta", nuevo.copy(nombre = "Nyx Arcana")))
        assertEquals("El nombre no puede tener espacios.", c.revisarNombre("Nyx Arcana"))
        assertEquals("Nombre demasiado largo: las letras con tilde ocupan más espacio.", c.revisarNombre("ñ".repeat(12)))
        assertNull(c.revisarNombre("  Nyx_Arcana "))
        assertEquals(EstadoCreacion.NADA, c.creacion.estado)

        nav.crearPersonaje = true
        esperar()
        capturar(act, "20b-real-crear-personaje")
        assertEquals(emptyList<String>(), erroresDePantalla())

        // Conectada no entra a la cuenta: sacaría del juego a quien esté en ella.
        Registro.activo = true
        assertEquals("Desconecta primero: para crearlo, la app entra a la cuenta.", c.crearPersonaje("angel", "secreta", nuevo))
        assertEquals(EstadoCreacion.NADA, c.creacion.estado)
    }

    /** Sin principal, acompañantes ni cuentas hechas por la app (las preferencias cifradas quedan abiertas entre pruebas). */
    private fun limpiarCuentas() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        (0 until roidle.nucleo.TusGrupos.CUENTAS).forEach { Credenciales.borrarCuenta(ctx, it) }
        Credenciales.guardarCuentasNuevas(ctx, emptyList())
        Credenciales.guardarCuentaNuevaActual(ctx, 0L)
        Credenciales.guardarCorreoPropio(ctx, "")
        // Tus grupos como con la app recién instalada (v1.292): todas en el Grupo 1, sin nombre y con las reglas de siempre.
        Preferencias.guardarReparto(ctx, roidle.nucleo.TusGrupos.Reparto())
        Preferencias.guardarDeTodosLosGrupos(ctx, "", null)
    }

    /**
     * «Crear cuenta» con datos inventados (v1.259), con la app de verdad y sin red: inventa los datos y los guarda, pide tu correo (el
     * juego pide uno de verdad) y lo recuerda para la próxima, los revisa como la página del juego, abre la página con esa cuenta, sigue sola cuando vuelve creada (crea el personaje sin salir a la red), ofrece
     * otro nombre si el suyo estaba ocupado y la pone en uso: de principal si no hay ninguna (y conecta), si no de acompañante. Y la
     * lista de las creadas, con sus datos para copiar.
     */
    @Test
    fun crearCuentaConDatosInventados() {
        val pedidos = ArrayList<Pair<String, roidle.nucleo.NuevoPersonaje>>()
        var avisar: ((CreacionVista) -> Unit)? = null
        val antes = FlujoDeCuentaNueva.crearEnElJuego
        FlujoDeCuentaNueva.crearEnElJuego = { usuario, _, nuevo, alCambiar ->
            pedidos += usuario to nuevo
            avisar = alCambiar
            alCambiar(CreacionVista(EstadoCreacion.CREANDO, "Entrando a la cuenta", nuevo.nombre, usuario = usuario))
            val cancelar: () -> Unit = {}
            cancelar
        }
        try {
            limpiarCuentas()
            val (act, nav) = abrir()
            val c = act.controlador
            assertNull(c.cuentaNueva)
            assertEquals("Primero toca «Generar datos».", c.crearCuenta())

            // Inventa los datos (el nombre, con el sexo del personaje) y los guarda en el teléfono. El correo no: falta el tuyo.
            assertNull(c.generarCuenta(femenino = true))
            val v = c.cuentaNueva!!
            assertEquals(EstadoCuentaNueva.BORRADOR, v.estado)
            assertTrue(v.femenino)
            assertEquals("", v.correo)
            assertEquals("Escribe tu correo: el juego pide uno de verdad.", c.revisarCuentaNueva(v))
            assertEquals("Escribe tu correo: el juego pide uno de verdad.", c.crearCuenta())
            assertTrue(v.telefono.startsWith("+1 (") && "555-01" in v.telefono)
            assertEquals("Va a ser tu primera cuenta en la app: al terminar, entra a cazar con ella.", v.destino)
            assertEquals(v.usuario, Credenciales.cuentasNuevas(act).single().usuario)

            // Un correo de los reservados para ejemplos no recibe mensajes: el juego lo rechaza, y la app no lo recuerda.
            c.cambiarCuentaNueva(c.cuentaNueva!!.copy(correo = "alguien@example.com"))
            assertEquals("Ese correo no recibe mensajes. Revisa la dirección o usa otro correo.", c.revisarCuentaNueva(c.cuentaNueva!!))
            assertEquals("", Credenciales.correoPropio(act))
            // El tuyo se guarda con la cuenta y queda para las próximas.
            c.cambiarCuentaNueva(c.cuentaNueva!!.copy(correo = "jugador.de.prueba@gmail.com"))
            assertNull(c.revisarCuentaNueva(c.cuentaNueva!!))
            assertEquals("jugador.de.prueba@gmail.com", Credenciales.correoPropio(act))

            // Lo escrito a mano se guarda y se revisa como en la página (que en español pide el + del país).
            c.cambiarCuentaNueva(c.cuentaNueva!!.copy(telefono = "(11) 91234-5678"))
            assertEquals("(11) 91234-5678", Credenciales.cuentasNuevas(act).single().telefono)
            assertEquals("Escribe el teléfono con el código de país, ej.: +54 9 11 1234-5678.", c.revisarCuentaNueva(c.cuentaNueva!!))
            assertEquals("Escribe el teléfono con el código de país, ej.: +54 9 11 1234-5678.", c.crearCuenta())

            // «Generar otros datos» reemplaza el borrador (sigue habiendo uno solo) y deja tu correo.
            assertNull(c.generarCuenta(false))
            val v2 = c.cuentaNueva!!
            assertNotEquals(v.id, v2.id)
            assertEquals("jugador.de.prueba@gmail.com", v2.correo)
            assertNull(c.revisarCuentaNueva(v2))
            assertEquals(listOf(v2.usuario), Credenciales.cuentasNuevas(act).map { it.usuario })

            nav.crearCuenta = true
            esperar()
            capturar(act, "25-real-crear-cuenta")
            assertEquals(emptyList<String>(), erroresDePantalla())

            // «Crear la cuenta en el juego» abre la página con esa cuenta.
            assertNull(c.crearCuenta())
            val intento = shadowOf(act).nextStartedActivity
            assertEquals(CrearCuentaActivity::class.java.name, intento.component?.className)
            assertEquals(v2.id, intento.getLongExtra(CrearCuentaActivity.EXTRA_ID, 0L))

            // La página la da por creada (como CrearCuentaActivity al ver «Cuenta creada»), con la contraseña que cambiaste allí.
            val mandada = Credenciales.cuentasNuevas(act).single()
            val enLaPagina = org.json.JSONObject().put("usuario", mandada.usuario).put("senha", "OtraClave99").put("sexo", "1")
            Credenciales.cambiarCuentaNueva(act, CrearCuentaActivity.hecha(mandada, enLaPagina, null, 1_765_900_000_000L))

            // Al volver a la app sigue sola: crea el personaje en esa cuenta (aunque la app ya estuviera conectada con otras).
            abierta!!.pause().resume()
            esperar(300)
            assertEquals(EstadoCuentaNueva.CREANDO_PERSONAJE, c.cuentaNueva!!.estado)
            assertEquals("Entrando a la cuenta", c.cuentaNueva!!.paso)
            assertEquals(mandada.usuario, pedidos.single().first)
            assertEquals(CrearPersonaje.normalizar(mandada.personaje), pedidos.single().second.nombre)
            assertEquals(CrearPersonaje.MASCULINO, pedidos.single().second.sexo)
            capturar(act, "25b-real-crear-cuenta-personaje")

            // El nombre estaba ocupado: lo dice y, con «Probar con otro nombre», inventa otro y vuelve a intentar.
            avisar!!(CreacionVista(EstadoCreacion.FALLO, motivo = CrearPersonaje.EN_USO))
            esperar(300)
            assertEquals(EstadoCuentaNueva.SIN_PERSONAJE, c.cuentaNueva!!.estado)
            assertTrue(c.cuentaNueva!!.nombreEnUso)
            assertEquals("El personaje no se creó: Este nombre ya está en uso.", c.cuentaNueva!!.aviso)
            assertNull(c.crearPersonajeDeCuentaNueva(c.cuentaNueva!!.id, otroNombre = true))
            esperar(300)
            assertEquals(2, pedidos.size)
            assertNotEquals(pedidos[0].second.nombre, pedidos[1].second.nombre)

            // Creado: no había ninguna, así que queda en el primer lugar (con la contraseña de la página) y entra a cazar.
            avisar!!(CreacionVista(EstadoCreacion.LISTO, nombre = pedidos[1].second.nombre, ranura = 0))
            esperar(300)
            assertEquals(EstadoCuentaNueva.LISTA, c.cuentaNueva!!.estado)
            assertEquals("Quedó en la app y ya entra a cazar.", c.cuentaNueva!!.destino)
            assertEquals(Cuenta(mandada.usuario, "OtraClave99", pedidos[1].second.nombre), Credenciales.leer(act))
            assertTrue(Registro.activo)

            // La segunda, con la primera ya puesta: queda en el lugar libre, en el grupo de la primera (el grupo se arma).
            assertNull(c.generarCuenta(false))
            assertEquals("Al terminar, va a la app en Grupo 1 y se conecta con las demás.", c.cuentaNueva!!.destino)
            assertNull(c.crearCuenta())
            val otra = Credenciales.cuentasNuevas(act).first { it.creada == 0L }
            Credenciales.cambiarCuentaNueva(act, CrearCuentaActivity.hecha(otra, null, otra.usuario, 1_765_990_000_000L))
            abierta!!.pause().resume()
            esperar(300)
            avisar!!(CreacionVista(EstadoCreacion.LISTO, nombre = CrearPersonaje.normalizar(otra.personaje), ranura = 0))
            esperar(300)
            assertEquals("Quedó en la app, en Grupo 1 con ${pedidos[1].second.nombre}: entra al conectar.", c.cuentaNueva!!.destino)
            assertEquals(Cuenta(otra.usuario, otra.contrasena, CrearPersonaje.normalizar(otra.personaje)), Credenciales.leerAcompanante(act, 0))
            assertTrue(Preferencias.grupo(act).activo)

            // La lista de las creadas, la más nueva primero, con dónde está cada una; «Copiar todo» lleva todo.
            assertEquals(listOf(otra.usuario to "En la app · Grupo 1", mandada.usuario to "En la app · Grupo 1"), c.cuentasCreadas.map { it.usuario to it.donde })
            assertEquals("Copiados el usuario, la contraseña y los demás datos de ${otra.usuario}.", c.copiarCuentaCreada(c.cuentasCreadas[0].id))
            val pp = act.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val copiado = pp.primaryClip!!.getItemAt(0).text.toString()
            assertTrue(copiado, "Contraseña: ${otra.contrasena}" in copiado && "Correo: ${otra.correo}" in copiado)

            // Cerrar lo terminado: la próxima vez «Crear cuenta» empieza con datos nuevos.
            c.cerrarCuentaNueva()
            assertNull(c.cuentaNueva)
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            FlujoDeCuentaNueva.crearEnElJuego = antes
            limpiarCuentas()
        }
    }

    /**
     * Si el teléfono cerró la app mientras estabas en la página (v1.259), se pierde cuál se mandó: al volver sigue sola con la elegida si
     * se creó hace poco y le falta el personaje, una sola vez (si falla, no vuelve a probar sola cada vez que abres la app). Una creada
     * hace días no se toca sola.
     */
    @Test
    fun laCuentaSigueSolaSiLaAppSeCerroEnLaPagina() {
        val pedidos = ArrayList<String>()
        var avisar: ((CreacionVista) -> Unit)? = null
        val antes = FlujoDeCuentaNueva.crearEnElJuego
        FlujoDeCuentaNueva.crearEnElJuego = { usuario, _, _, alCambiar ->
            pedidos += usuario
            avisar = alCambiar
            val cancelar: () -> Unit = {}
            cancelar
        }
        try {
            limpiarCuentas()
            val ctx = org.robolectric.RuntimeEnvironment.getApplication()
            val manejador = android.os.Handler(Looper.getMainLooper())
            fun flujo() = FlujoDeCuentaNueva(ctx, manejador, conectar = { null }, abrirPagina = {})
            val ahora = System.currentTimeMillis()
            val dia = 86_400_000L

            val vieja = roidle.nucleo.CuentasNuevas.generar(kotlin.random.Random(3), false, ahora - 2 * dia)
                .let { CrearCuentaActivity.hecha(it, null, null, ahora - dia) }
            Credenciales.cambiarCuentaNueva(ctx, vieja)
            Credenciales.guardarCuentaNuevaActual(ctx, vieja.generada)
            flujo().alVolver()
            esperar(100)
            assertEquals(emptyList<String>(), pedidos)

            val nueva = roidle.nucleo.CuentasNuevas.generar(kotlin.random.Random(4), true, ahora - 120_000L)
                .let { CrearCuentaActivity.hecha(it, null, null, ahora - 30_000L) }
            Credenciales.cambiarCuentaNueva(ctx, nueva)
            Credenciales.guardarCuentaNuevaActual(ctx, nueva.generada)
            val f = flujo()
            f.alVolver()
            esperar(100)
            assertEquals(listOf(nueva.usuario), pedidos)
            assertEquals(EstadoCuentaNueva.CREANDO_PERSONAJE, f.vista!!.estado)
            val fila = f.creadas.first { it.id == nueva.generada }
            assertEquals("Creando su personaje" to true, fila.donde to fila.creando)

            avisar!!(CreacionVista(EstadoCreacion.FALLO, motivo = "Sin conexión."))
            esperar(100)
            f.alVolver()
            esperar(100)
            assertEquals(1, pedidos.size)
            assertEquals(EstadoCuentaNueva.SIN_PERSONAJE, f.vista!!.estado)
            assertEquals("El personaje no se creó: Sin conexión.", f.vista!!.aviso)
            assertEquals("Falta su personaje" to false, f.creadas.first { it.id == nueva.generada }.let { it.donde to it.creando })
        } finally {
            FlujoDeCuentaNueva.crearEnElJuego = antes
            limpiarCuentas()
        }
    }

    /**
     * Mientras crea el personaje de una cuenta (v1.260): se puede cancelar y crear otra cuenta; la otra espera su turno y sigue sola
     * al cancelar la primera. Antes, con el personaje sin crear, la tarjeta no dejaba empezar otra cuenta.
     */
    @Test
    fun mientrasCreaElPersonajeSePuedeCancelarYCrearOtraCuenta() {
        val pedidos = ArrayList<String>()
        val avisos = HashMap<String, (CreacionVista) -> Unit>()
        val cortadas = ArrayList<String>()
        val antes = FlujoDeCuentaNueva.crearEnElJuego
        FlujoDeCuentaNueva.crearEnElJuego = { usuario, _, _, alCambiar ->
            pedidos += usuario
            avisos[usuario] = alCambiar
            val cancelar: () -> Unit = { cortadas += usuario }
            cancelar
        }
        try {
            limpiarCuentas()
            val ctx = org.robolectric.RuntimeEnvironment.getApplication()
            val manejador = android.os.Handler(Looper.getMainLooper())
            val ahora = System.currentTimeMillis()
            val correo = "jugador.de.prueba@gmail.com"

            // La primera, recién creada en la página: la app crea su personaje.
            val a = roidle.nucleo.CuentasNuevas.generar(kotlin.random.Random(21), false, ahora - 120_000L, correo)
                .let { CrearCuentaActivity.hecha(it, null, null, ahora - 30_000L) }
            Credenciales.cambiarCuentaNueva(ctx, a)
            Credenciales.guardarCuentaNuevaActual(ctx, a.generada)
            val f = FlujoDeCuentaNueva(ctx, manejador, conectar = { null }, abrirPagina = {})
            f.alVolver()
            esperar(100)
            assertEquals(listOf(a.usuario), pedidos)
            avisos[a.usuario]!!(CreacionVista(EstadoCreacion.CREANDO, "Pidiendo al juego que cree a ${a.personaje} (espacio 1 de 9)"))
            esperar(100)
            assertEquals("Pidiendo al juego que cree a ${a.personaje} (espacio 1 de 9)", f.vista!!.paso)

            // «Crear otra cuenta» mientras tanto: la de antes sigue creándose.
            assertNull(f.generar(true))
            assertEquals(EstadoCuentaNueva.BORRADOR, f.vista!!.estado)
            assertEquals(correo, f.vista!!.correo)
            assertEquals("Creando su personaje", f.creadas.first { it.id == a.generada }.donde)
            assertNull(f.crear())
            val b0 = Credenciales.cuentasNuevas(ctx).first { it.generada == f.vista!!.id }
            Credenciales.cambiarCuentaNueva(ctx, CrearCuentaActivity.hecha(b0, null, null, System.currentTimeMillis()))
            f.alVolver()
            esperar(100)
            // Espera su turno: no se cortó la primera.
            assertEquals(listOf(a.usuario), pedidos)
            assertEquals(emptyList<String>(), cortadas)
            assertEquals(EstadoCuentaNueva.SIN_PERSONAJE, f.vista!!.estado)
            assertEquals("Su personaje va después del que se está creando en la otra cuenta: sigue solo.", f.vista!!.aviso)
            assertEquals("Su personaje va después", f.creadas.first { it.id == b0.generada }.donde)

            // Pedirlo a mano también la deja en espera; la que se está creando no se pide dos veces.
            assertEquals("Va después del personaje que se está creando en la otra cuenta.", f.crearPersonajeDe(b0.generada, otroNombre = false))
            assertNull(f.crearPersonajeDe(a.generada, otroNombre = false))
            assertEquals(listOf(a.usuario), pedidos)

            // «Cancelar» la primera: queda sin personaje y sigue la segunda.
            f.cancelarCreacion()
            esperar(100)
            assertEquals(listOf(a.usuario), cortadas)
            assertEquals(listOf(a.usuario, b0.usuario), pedidos)
            assertEquals("Falta su personaje", f.creadas.first { it.id == a.generada }.donde)
            assertEquals("Creando su personaje", f.creadas.first { it.id == b0.generada }.donde)

            // Lo que avisa la cortada ya no cambia nada; la segunda termina bien.
            avisos[a.usuario]!!(CreacionVista(EstadoCreacion.LISTO, nombre = a.personaje, ranura = 0))
            avisos[b0.usuario]!!(CreacionVista(EstadoCreacion.LISTO, nombre = b0.personaje, ranura = 0, yaEstaba = true))
            esperar(100)
            assertEquals("Falta su personaje", f.creadas.first { it.id == a.generada }.donde)
            assertEquals(b0.personaje, f.creadas.first { it.id == b0.generada }.personaje)
            assertEquals("En la app · Grupo 1", f.creadas.first { it.id == b0.generada }.donde)
        } finally {
            FlujoDeCuentaNueva.crearEnElJuego = antes
            limpiarCuentas()
        }
    }

    /**
     * La página de registro dentro de la app (v1.259): cuando el juego la acepta con pase de entrada, la página quiere ir al juego
     * (play…/#entrada=usuario.pase). La app no va: guarda la cuenta como creada, con el usuario que dijo el juego, y vuelve.
     */
    @Test
    fun laPaginaDeRegistroGuardaLaCuentaCreada() {
        limpiarCuentas()
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val c = roidle.nucleo.CuentasNuevas.generar(kotlin.random.Random(5), false, 1_765_000_000_000L)
        Credenciales.cambiarCuentaNueva(ctx, c)
        val intento = android.content.Intent(ctx, CrearCuentaActivity::class.java).putExtra(CrearCuentaActivity.EXTRA_ID, c.generada)
        val ctl = Robolectric.buildActivity(CrearCuentaActivity::class.java, intento).setup()
        val pagina = ctl.get()
        try {
            val raiz = pagina.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0) as LinearLayout
            val web = raiz.getChildAt(2) as android.webkit.WebView
            assertEquals(CrearCuentaActivity.URL_ES, shadowOf(web).lastLoadedUrl)
            // La página lleva la contraseña inventada: sin capturas de pantalla, y nada de los archivos del teléfono (v1.267).
            assertTrue((pagina.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0)
            assertFalse(web.settings.allowFileAccess)
            assertFalse(web.settings.allowContentAccess)
            val cliente = shadowOf(web).webViewClient
            fun pedido(url: String) = object : android.webkit.WebResourceRequest {
                override fun getUrl() = android.net.Uri.parse(url)
                override fun isForMainFrame() = true
                override fun isRedirect() = false
                override fun hasGesture() = false
                override fun getMethod() = "GET"
                override fun getRequestHeaders() = emptyMap<String, String>()
            }
            // Lo de la página del juego se queda en la página.
            assertFalse(cliente.shouldOverrideUrlLoading(web, pedido("https://roclassicidle.com.br/es#cadastro")))
            assertEquals(0L, Credenciales.cuentasNuevas(ctx).single().creada)
            // El pase, como lo arma la página (probado con su código: el pase lleva letras, números, - y _).
            val pase = { url: String -> CrearCuentaActivity.usuarioDelPase(android.net.Uri.parse(url)) }
            assertEquals("tomas_san4513", pase("https://play.roclassicidle.com.br/#entrada=tomas_san4513.AbCdEfGhIjKlMnOpQrSt-_"))
            assertNull(pase("https://play.roclassicidle.com.br/"))
            assertNull(pase("https://play.roclassicidle.com.br/#entrada="))
            assertNull(pase("https://otra.com.br/#entrada=tomas_san4513.AbCdEfGhIjKlMnOpQrSt-_"))
            // El pase de entrada: la cuenta quedó creada.
            assertTrue(cliente.shouldOverrideUrlLoading(web, pedido("https://play.roclassicidle.com.br/#entrada=${c.usuario}.AbCdEfGhIjKlMnOpQrSt-_")))
            val creada = Credenciales.cuentasNuevas(ctx).single()
            assertTrue(creada.creada > 0L)
            assertEquals(c.usuario, creada.usuario)
            assertEquals(c.contrasena, creada.contrasena)
            esperar(1500)
            assertTrue(pagina.isFinishing)
        } finally {
            runCatching { ctl.pause().stop().destroy() }
            limpiarCuentas()
        }
    }

    /**
     * «Ver en vivo» (v1.348): en la ficha de un personaje conectado, debajo de sus mandos. Un toque con la caza sin andar dice que no hay
     * nada que mirar y no abre nada (con la caza andando pregunta y abre la pantalla del juego, que no suelta al personaje).
     */
    @Test
    fun verEnVivoEnLaFicha() {
        simularPrincipal()
        val (act, nav) = abrir()
        val ctl = act.controlador
        ctl.refrescarYa()
        esperar()
        val p = ctl.vista.personajes.first()
        assertTrue(p.conectado)
        nav.verPersonaje(p.clave); esperar(600)
        val mando = ultimo(act) { descripcion(it).startsWith("Ver en vivo:") }
        assertEquals("Ver en vivo: Mira el juego sin soltarlo. Toca para ver el juego de Prueba mientras la app lo sigue llevando", descripcion(mando))
        // Sigue estando «Lo juega: La app» (jugar a mano es otra cosa: ahí la app lo suelta).
        assertEquals("Lo juega: La app. Toca para jugarlo a mano", descripcion(ultimo(act) { descripcion(it).startsWith("Lo juega:") }))
        capturar(act, "47-real-ver-en-vivo")
        tocar(act) { descripcion(it).startsWith("Ver en vivo:") }
        assertEquals("La app no tiene conectado a Prueba ahora: no hay nada que mirar.", org.robolectric.shadows.ShadowToast.getTextOfLatestToast())
        assertNull(shadowOf(act).nextStartedActivity)
        assertNull(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog())
        assertFalse(EnVivoActivity.hayAbierta())
        assertEquals(emptyList<String>(), erroresDePantalla())
    }

    /**
     * Las misiones con cada objetivo (v1.250): lo que caza, cuánto lleva y dónde, si la hace el piloto, el premio, la lista para entregar
     * y, arriba de Grupo, lo que hace el grupo ahora (sin repetir el texto del piloto, que es el del objetivo).
     */
    @Test
    fun misionesConSusObjetivosYElPiloto() {
        simularPrincipal()
        Registro.misiones = roidle.nucleo.ListaDeMisiones(listOf(
            roidle.nucleo.Mision("contrato-lobo", "Contrato del tablero: Wolf", "", "tablero", "em-andamento", aceptada = true, lista = false,
                ejecutable = true, repetible = false, esperaSeg = 0, dificultad = "", npc = null,
                objetivos = listOf(roidle.nucleo.Objetivo("matar-1013", "Cazar 50 Wolf", 34, 50, "pay_fild08", "Bosque de Payon", null)),
                recompensas = listOf("4.500 z", "1.800 EXP base")),
            roidle.nucleo.Mision("jellopy", "Entregar 20 Jellopy", "", "tablero", "em-andamento", aceptada = true, lista = true, ejecutable = true,
                repetible = false, esperaSeg = 0, dificultad = "", npc = null,
                objetivos = listOf(roidle.nucleo.Objetivo("item-909", "Juntar 20 Jellopy", 20, 20, null, null, 909)), recompensas = listOf("2.000 z")),
        ), null, 2)
        Registro.piloto.agregar("contrato-lobo")
        Registro.pilotoMision = "contrato-lobo"
        Registro.pilotoTexto = "«Contrato del tablero: Wolf»: Cazar 50 Wolf 34/50 · Bosque de Payon"
        val (act, nav) = abrir()
        val ctl = act.controlador
        ctl.refrescarYa()
        esperar()
        val p = ctl.vista.personajes.first()
        // La del piloto primero, con lo que caza, cuánto lleva, dónde y el premio; después la lista para entregar.
        val m = p.misiones.first()
        assertEquals("contrato-lobo", m.id)
        assertEquals("Tablón", m.tipo) // v1.275: el nombre del juego en español
        assertEquals(PilotoMision.HACIENDO, m.piloto)
        val o = m.objetivos.single()
        assertEquals(TipoObjetivo.CAZAR, o.tipo)
        assertEquals(34L, o.actual)
        assertEquals(50L, o.total)
        assertEquals("Bosque de Payon", o.mapa)
        assertEquals("4.500 z · 1.800 EXP base", m.recompensa)
        val lista = p.misiones[1]
        assertTrue(lista.lista && lista.entregable)
        assertEquals(TipoObjetivo.JUNTAR, lista.objetivos.single().tipo)
        assertTrue(lista.objetivos.single().completo)
        // Arriba de Grupo: la misión del piloto, de quién es, dónde y su objetivo.
        val a = ctl.vista.ahora
        assertNotNull(a)
        assertEquals(FuenteCaza.MISION, a!!.fuente)
        assertEquals("Contrato del tablero: Wolf", a.titulo)
        assertEquals("Prueba", a.de)
        assertEquals("Bosque de Payon", a.mapa)
        assertNull(a.detalle)
        assertEquals("Cazar 50 Wolf", a.objetivos.single().texto)
        capturar(act, "21-real-grupo-ahora")
        nav.lente = Lente.MISIONES; esperar(600)
        capturar(act, "21-real-grupo-misiones")
        nav.verPersonaje(p.clave, Seccion.MISIONES); esperar(600)
        capturar(act, "21-real-misiones")
        assertEquals(emptyList<String>(), erroresDePantalla())
    }

    /**
     * Mapas (v1.257): «Ahora» dice dónde cazan y por qué (el autopiloto, su modo, lo fijaste, buscando un objeto), «Fijar aquí» los deja
     * en el mapa (el autopiloto no los mueve) hasta «Soltar el mapa», y la frase del puesto del mapa de ahora en la lista.
     */
    @Test
    fun mapasAhoraFijarYSoltar() {
        simularPrincipal()
        Registro.mapaActual = "pay_fild01"
        val (act, nav) = abrir()
        val ctl = act.controlador
        ctl.refrescarYa()
        esperar()
        var a = ctl.ahoraMapa(null)
        assertNotNull(a)
        assertEquals("Bosque de Payon", a!!.nombre)
        assertEquals("AHORA · LO ELIGE EL AUTOPILOTO", a.porQue)
        assertEquals("El autopiloto todavía no calcula (unos 2 minutos al entrar).", a.siguiente)
        assertFalse(a.fijado)
        Autopiloto.modo = Autopiloto.Modo.CONFIRMAR
        assertEquals("AHORA · EL AUTOPILOTO TE PREGUNTA", ctl.ahoraMapa(null)?.porQue)
        nav.ir(Pestana.MAPAS); esperar()
        capturar(act, "23-real-mapas-ahora")

        // Fijar el mapa donde están: no viaja, queda fijado y lo dicen «Ahora», el autopiloto y Grupo.
        val aqui = roidle.app.ui.FilaMapa("pay_fild01", "Bosque de Payon", "1,24 M", 1.0, roidle.app.ui.Riesgo.SEGURO, null, true)
        assertEquals("Fijado: se quedan en Bosque de Payon hasta que lo sueltes.", ctl.fijarMapa(null, aqui))
        assertEquals("pay_fild01", Autopiloto.mapaFijado)
        a = ctl.ahoraMapa(null)
        assertEquals("AHORA · LO FIJASTE", a?.porQue)
        assertTrue(a!!.fijado)
        assertEquals("Se quedan aquí hasta que lo sueltes: el autopiloto no los mueve.", a.siguiente)
        Autopiloto.calculadoEn = 1L
        assertEquals("Mapa: se queda en Bosque de Payon (lo fijaste en Mapas) hasta que elijas otro o lo sueltes.", Autopiloto.textoMapa())
        ctl.refrescarYa(); esperar()
        assertEquals(FuenteCaza.FIJADO, ctl.vista.ahora?.fuente)
        esperar()
        capturar(act, "23-real-mapas-fijado")
        // Buscando un objeto (el «Cazar aquí» del buscador) también está fijado, pero dice por qué.
        Registro.objetoBuscado = 909
        assertEquals("AHORA · BUSCANDO UN OBJETO", ctl.ahoraMapa(null)?.porQue)
        ctl.refrescarYa(); esperar()
        assertEquals(FuenteCaza.OBJETO, ctl.vista.ahora?.fuente)

        // Soltar: el autopiloto vuelve a elegir (aquí, «Me pregunta»: lo propone con «Hazlo»).
        assertEquals("Soltado Bosque de Payon: el autopiloto te propone el mapa con «Hazlo».", ctl.soltarMapa())
        assertNull(Autopiloto.mapaFijado)
        assertNull(Registro.objetoBuscado)
        assertEquals("AHORA · EL AUTOPILOTO TE PREGUNTA", ctl.ahoraMapa(null)?.porQue)
        assertNull("sin nada fijado no hay qué soltar", ctl.soltarMapa())

        // Fijar otro mapa viaja; sin el servicio de caza no se puede y no queda fijado.
        val otro = roidle.app.ui.FilaMapa("prt_fild08", "Campo de Prontera", "980 k", 0.8, roidle.app.ui.Riesgo.SEGURO, null, false)
        assertEquals("No está conectada.", ctl.fijarMapa(null, otro))
        assertNull(Autopiloto.mapaFijado)

        // El puesto del mapa de ahora en la lista.
        fun lista(vararg l: Pair<String, Double>) = roidle.app.ui.VistaMapas("", "", l.map { (id, v) ->
            roidle.app.ui.FilaMapa(id, id, "", v, roidle.app.ui.Riesgo.SEGURO, null, id == "aqui") })
        assertEquals(true to "Es el mejor de los 2 para EXP.", roidle.app.ui.posicionEnElRanking(lista("aqui" to 10.0, "b" to 5.0), MetaMapa.EXP))
        assertEquals(false to "Es el 2.º de 2 para zeny: b rinde un 25\u00A0% más.",
            roidle.app.ui.posicionEnElRanking(lista("b" to 10.0, "aqui" to 8.0), MetaMapa.ZENY))
        assertEquals(false to "El único que sirve para materiales a su nivel es b.",
            roidle.app.ui.posicionEnElRanking(lista("b" to 10.0), MetaMapa.MEJORA))
        assertEquals(false to "No está entre los 2 mejores para EXP: el primero es b.",
            roidle.app.ui.posicionEnElRanking(lista("b" to 10.0, "c" to 9.0), MetaMapa.EXP))
        assertNull(roidle.app.ui.posicionEnElRanking(lista("aqui" to 1.0), MetaMapa.OBJETO))
        assertEquals(emptyList<String>(), erroresDePantalla())
    }

    /**
     * «Ahora» en Mapas (v1.266): la EXP por hora del mapa es la de los que cazan en él. Quien está en otro (la Plaza de EXP, la tienda) no
     * suma la suya; antes sumaba la de todos los que cazaban, estuvieran donde estuvieran.
     */
    @Test
    fun ahoraSumaLaExpDeLosQueEstanEnElMapa() {
        simularPrincipal()
        Registro.mapaActual = "pay_fild01"
        val haceUnaHora = System.currentTimeMillis() - 3_600_000L
        Registro.conectadoDesde = haceUnaHora
        ponerExpGanada(400_000.0)
        fun acompanante(ranura: Int, nombre: String, mapa: String, exp: Double) = Acompanante(ranura).apply {
            this.nombre = nombre; this.mapa = mapa; paso = Paso.CAZANDO; conectadoDesde = haceUnaHora; expGanada = exp
        }
        val conmigo = acompanante(0, "Conmigo", "pay_fild01", 300_000.0)
        val enLaPlaza = acompanante(1, "EnLaPlaza", "rockrdg2", 5_000_000.0)
        Acompanantes.lista.addAll(listOf(conmigo, enLaPlaza))
        try {
            val (act, _) = abrir()
            val ctl = act.controlador
            ctl.refrescarYa(); esperar()
            val aqui = listOf(PersonajePrincipal(act), PersonajeAcompanante(conmigo)).map { it.expHora() }
            assertTrue("lo ganado de verdad (una hora conectados)", aqui.all { it?.second == true })
            val a = ctl.ahoraMapa(null)
            assertNotNull(a)
            assertEquals(ControladorUi.compacto(aqui.sumOf { it!!.first }) to "EXP/h", a!!.cifras.first { it.second == "EXP/h" })
            assertTrue(a.medido)
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            Acompanantes.lista.clear()
            Registro.conectadoDesde = 0L
            ponerExpGanada(0.0)
        }
    }

    /**
     * v1.294: otro de tus grupos caza lo del pase de todas (Angel: «Se supone que la app es para que todo se automatice»; hasta la v1.292 esperaba
     * mientras iban con su líder). La ficha de la líder y la de la que la sigue dicen «Por el pase del grupo en …», en el pase de la que la sigue
     * sale el monstruo que caza su grupo («El grupo caza …», no «Caza … para su pase») y en Mapas, «AHORA · POR EL PASE DEL GRUPO». Lo de una sola
     * sigue como antes («Por su pase»).
     */
    @Test
    fun otroGrupoCazaElPaseDeTodas() {
        simularPrincipal()
        val pase = roidle.nucleo.EstadoDelPase(1, 50, 0, 1000,
            listOf(roidle.nucleo.MisionDelPase("v1", "x", 1002, 20, 5, false, true, false, true, "")), 0, null, null)
        fun cuenta(ranura: Int, nombre: String) = Acompanante(ranura).apply {
            this.nombre = nombre; mapa = "pay_fild01"; paso = Paso.CAZANDO; independiente = true; numeroDeGrupo = 2; this.pase = pase
        }
        val lumen = cuenta(1, "Lumen").apply {
            lideraGrupo = true; mapaDeSuObjetivo = "pay_fild01"; tipoDeSuObjetivo = "PASE"; mobDeSuObjetivo = 1002; objetivoDelGrupo = true
        }
        val vesper = cuenta(0, "Vesper").apply { sigueA = 1 }
        Acompanantes.lista.addAll(listOf(lumen, vesper))
        try {
            val (act, _) = abrir()
            val ctl = act.controlador
            ctl.refrescarYa(); esperar()
            fun ficha(n: String) = ctl.vista.personajes.first { it.nombre == n }
            val enElMapa = ficha("Lumen").frase
            assertTrue(enElMapa, enElMapa.startsWith("Por el pase del grupo en "))
            assertEquals(enElMapa, ficha("Vesper").frase)
            assertEquals("Poring", ficha("Vesper").pase?.cazando)
            assertFalse("lo caza su grupo", ficha("Vesper").pase!!.solo)
            assertFalse(ficha("Lumen").pase!!.solo)
            assertEquals("AHORA · POR EL PASE DEL GRUPO", ctl.ahoraMapa(ficha("Lumen").clave)?.porQue)
            assertEquals("AHORA · POR EL PASE DEL GRUPO", ctl.ahoraMapa(ficha("Vesper").clave)?.porQue)
            // La que la sigue en otro mapa (fue a la tienda): no.
            vesper.mapa = "payon"
            ctl.refrescarYa(); esperar()
            assertFalse(ficha("Vesper").frase.startsWith("Por el pase del grupo"))
            // Lo de ella sola, como antes; a la que la sigue no le toca.
            vesper.mapa = "pay_fild01"; lumen.objetivoDelGrupo = false
            ctl.refrescarYa(); esperar()
            assertTrue(ficha("Lumen").frase, ficha("Lumen").frase.startsWith("Por su pase en "))
            assertTrue(ficha("Lumen").pase!!.solo)
            assertNull(ficha("Vesper").pase?.cazando)
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            Acompanantes.lista.clear()
        }
    }

    /**
     * v1.306 (Angel: «Si entro a una cuenta manualmente del grupo 2, se disuelve el grupo»): la que sigue a la líder del grupo 2 que juegas a mano
     * sigue en su grupo, y su ficha lo dice («Grupo 2 · sigue a Alondra, que juegas a mano»), no «por ahora sola». Sin la líder en la app por otra
     * cosa, como antes.
     */
    @Test
    fun laQueSigueALaLiderAManoSigueEnSuGrupo() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        limpiarCuentas()
        simularPrincipal()
        listOf("Cardo", "Duna", "Alondra", "Brisa").forEachIndexed { lugar, n -> Credenciales.guardarCuenta(ctx, lugar, roidle.nucleo.Cuenta(n.lowercase(), "secreta", n)) }
        // Cardo y Duna en el Grupo 1; Alondra (la líder, a mano) y Brisa en el Grupo 2.
        Preferencias.guardarReparto(ctx, roidle.nucleo.TusGrupos.Reparto(listOf(1, 1, 2, 2, 0, 0)))
        val brisa = Acompanante(2).apply {
            nombre = "Brisa"; mapa = "pay_fild01"; paso = Paso.CAZANDO; independiente = true; numeroDeGrupo = 2; liderAMano = "Alondra"
        }
        Acompanantes.lista.add(brisa)
        try {
            val (act, _) = abrir()
            val ctl = act.controlador
            ctl.refrescarYa(); esperar()
            fun papel() = ctl.vista.personajes.first { it.nombre == "Brisa" }.papel
            assertEquals("Grupo 2 · sigue a Alondra, que juegas a mano", papel())
            assertFalse(brisa.eligeSuMapa)
            assertTrue(brisa.enOtroGrupo)
            // Alondra no está en la app por otra cosa (no la juegas a mano): juega sola hasta que vuelva, como antes.
            brisa.liderAMano = null
            ctl.refrescarYa(); esperar()
            assertEquals("Grupo 2 · sigue a Alondra · por ahora sola: Alondra no está cazando", papel())
            assertTrue(brisa.eligeSuMapa)
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            Acompanantes.lista.clear()
            limpiarCuentas()
        }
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
        // v1.250: se abre en Grupo (todos de un vistazo), con cada parte; la ficha de cada uno se abre desde ahí.
        assertEquals(Pestana.GRUPO, nav.pestana)
        capturar(act, "21-real-grupo")
        // v1.265: cada lente del tablero (estado, misiones, daño, niveles, equipo).
        Lente.entries.forEach { l -> nav.lente = l; esperar(500) }
        nav.lente = Lente.ESTADO
        nav.verPersonaje(p.clave); esperar(600)
        assertEquals(Pestana.PERSONAJE, nav.pestana)
        capturar(act, "21-real-personaje")

        // Cada parte de la ficha (v1.270: una abierta a la vez, elegida en su cuadrícula) y cada pestaña.
        Seccion.entries.forEach { s -> nav.seccion = s; esperar(500) }
        capturar(act, "21-real-ficha-abierta")
        nav.seccion = Seccion.EQUIPO; esperar(500)
        capturar(act, "21-real-equipo")
        nav.detalle = equipo["Arma"]?.clave; esperar()
        capturar(act, "21-real-detalle-arma")
        nav.detalle = null; esperar(600)
        listOf(Pestana.MAPAS, Pestana.ACTIVIDAD, Pestana.AJUSTES).forEach { t ->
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

    /**
     * «Cómo caza el grupo» (v1.375; Angel, 26-dic: «un interruptor para todo que pueda elegir entre grupo o farmear por su cuenta»): arriba, en el
     * Autopiloto, una sola vez para todo lo que caza el grupo. Sin un grupo armado no se muestra.
     */
    @Test
    fun comoCazaElGrupoUnaVezParaTodo() {
        val (act, nav) = abrir()
        val ctl = act.controlador
        try {
            assertNull("sin un grupo armado no hay qué elegir", ctl.vista.botApp.comoCaza)
            Credenciales.guardarCuenta(act, 0, roidle.nucleo.Cuenta("u0", "c", "Arkan")); Credenciales.guardarCuenta(act, 1, roidle.nucleo.Cuenta("u1", "c", "Bruma"))
            Preferencias.guardarReparto(act, roidle.nucleo.TusGrupos.Reparto(listOf(1, 1, 0, 0, 0, 0)))
            ctl.refrescarYa()
            ctl.vista.botApp.comoCaza!!.let {
                assertFalse("en grupo, como siempre", it.porSuCuenta)
                assertEquals("sin conectar no hay nada que decir", "" to "", it.ahora to it.comparacion)
                assertEquals(LoQueHaceLaApp.EXPLICA_COMO_CAZA, it.explicacion)
            }
            // Tocar la que ya está puesta no hace nada; la otra se guarda y se ve.
            assertEquals("El grupo ya caza en grupo.", ctl.comoCazaElGrupo(0))
            ctl.comoCazaElGrupo(1)!!.let { assertTrue(it, it.startsWith("Farmear por mi cuenta, en todo lo que caza el grupo: ") && "cada uno caza su zona, siempre" in it) }
            assertTrue(Preferencias.porSuCuenta(act) && Preferencias.porSuCuentaCache)
            assertTrue(ctl.vista.botApp.comoCaza!!.porSuCuenta)
            assertEquals("El grupo ya caza con «Farmear por mi cuenta».", ctl.comoCazaElGrupo(1))
            // Cazando: cómo van ahora y lo que rinde de cada forma, para elegir.
            Registro.activo = true
            FarmeoDeEquipo.comoCazan = "en Biolaboratorio (2), cada uno en su zona: Bruma (≈ 1.357 monstruos por hora entre todos; juntos, ≈ 1.084)"
            Autopiloto.formasDeCazar = roidle.nucleo.ComoCazaElGrupo.Comparacion(roidle.nucleo.ComoCazaElGrupo.Forma("spl_fild02", 4_920_000.0, 784.0),
                roidle.nucleo.ComoCazaElGrupo.Forma("lhz_dun02", 4_020_000.0, 1357.0, setOf("Bruma")))
            ctl.refrescarYa()
            ctl.vista.botApp.comoCaza!!.let {
                assertEquals("Ahora, en Biolaboratorio (2), cada uno en su zona: Bruma (≈ 1.357 monstruos por hora entre todos; juntos, ≈ 1.084).", it.ahora)
                assertTrue(it.comparacion, it.comparacion.startsWith("En grupo: ≈ 4,92 M de EXP y 784 monstruos por hora") && "Por su cuenta: ≈ 4,02 M de EXP y 1.357 monstruos por hora" in it.comparacion)
            }
            // En la pantalla, en la tarjeta del Autopiloto, con sus dos nombres.
            nav.ir(Pestana.AJUSTES); esperar()
            val textos = nodos(act).flatMap { n -> n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text).orEmpty().map { it.text } }
            for (t in listOf("Cómo caza el grupo") + roidle.nucleo.ComoCazaElGrupo.NOMBRES) assertTrue("$t: $textos", t in textos)
            // Con otro grupo tuyo armado, de cuál se habla.
            Credenciales.guardarCuenta(act, 2, roidle.nucleo.Cuenta("u2", "c", "Lumen")); Credenciales.guardarCuenta(act, 3, roidle.nucleo.Cuenta("u3", "c", "Vesper"))
            Preferencias.guardarReparto(act, roidle.nucleo.TusGrupos.Reparto(listOf(1, 1, 2, 2, 0, 0)))
            ctl.refrescarYa()
            ctl.vista.botApp.comoCaza!!.explicacion.let { assertTrue(it, it.endsWith(" Vale para el grupo que lleva el autopiloto (Grupo 1); tus otros grupos van juntos.")) }
            assertTrue(ctl.comoCazaElGrupo(0)!!.startsWith("En grupo: "))
            assertFalse(Preferencias.porSuCuenta(act))
            assertEquals("", ctl.vista.botApp.comoCaza!!.ahora)
        } finally {
            Registro.activo = false; FarmeoDeEquipo.comoCazan = ""; Autopiloto.formasDeCazar = null; Preferencias.porSuCuentaCache = false
            (0..3).forEach { Credenciales.borrarCuenta(act, it) }
        }
    }

    /**
     * Bot › Lo que hace la app (v1.204): cada interruptor manda solo en lo suyo y el modo solo en el mapa, las pociones y las
     * habilidades. Antes el modo fuera de «Automático» frenaba el equipo aunque su interruptor siguiera encendido, y había otra copia
     * de todo en la rueda › Ajustes del autopiloto.
     */
    @Test
    fun cadaInterruptorMandaSoloEnLoSuyo() {
        val (act, _) = abrir()
        val ctl = act.controlador
        fun parte(clave: String) = ctl.vista.botApp.partes.first { it.clave == clave }.encendida
        // Cambiar el modo no toca los interruptores.
        ctl.modoAutopiloto(1)
        assertEquals(Autopiloto.Modo.CONFIRMAR, Autopiloto.modo)
        assertEquals(1, ctl.vista.botApp.modo)
        assertTrue(Autopiloto.progresionEquipo)
        assertTrue(parte("equipo"))
        // Un interruptor se apaga y se enciende con cualquier modo, se guarda y el modo sigue donde estaba.
        assertNotNull(ctl.parteAutomatica("equipo", false))
        assertFalse(Autopiloto.progresionEquipo)
        assertFalse(parte("equipo"))
        assertEquals(Autopiloto.Modo.CONFIRMAR, Autopiloto.modo)
        Autopiloto.progresionEquipo = true
        Preferencias.cargarAutopiloto(act)
        assertFalse("El equipo apagado no quedó guardado", Autopiloto.progresionEquipo)
        assertEquals(Autopiloto.Modo.CONFIRMAR, Autopiloto.modo)
        assertNotNull(ctl.parteAutomatica("pracas", false))
        assertFalse(Preferencias.usarPracas(act))
        // Las misiones solas (v1.275): encendidas de entrada; se apagan y se guarda.
        assertTrue(parte("misiones"))
        assertTrue(ctl.parteAutomatica("misiones", false)!!.contains("lo que elegiste tú sigue"))
        assertFalse(Preferencias.misionesSolas(act))
        assertFalse(parte("misiones"))
        // La Torre (v1.222): encendida de entrada; se apaga y se guarda.
        assertTrue(parte("torre"))
        assertNotNull(ctl.parteAutomatica("torre", false))
        assertFalse(Preferencias.usarTorre(act))
        assertFalse(parte("torre"))
        ctl.parteAutomatica("album", false)
        assertFalse(Preferencias.albumAutomatico(act))
        // El armazém (v1.207): encendido de entrada, se apaga solo y se guarda.
        assertTrue(parte("armazem"))
        assertNotNull(ctl.parteAutomatica("armazem", false))
        assertFalse(Preferencias.armazemAutomatico(act))
        assertFalse(parte("armazem"))
        // La Culinária (v1.209): encendida de entrada (las reglas de venta guardan lo de la cocina); se apaga, se guarda y las reglas
        // vuelven a mirar como antes.
        assertTrue(parte("culinaria"))
        assertTrue(Registro.culinariaActiva)
        assertNotNull(ctl.parteAutomatica("culinaria", false))
        assertFalse(Preferencias.culinariaAutomatica(act))
        assertFalse(Registro.culinariaActiva)
        assertFalse(parte("culinaria"))
        ctl.parteAutomatica("culinaria", true)
        assertTrue(Preferencias.culinariaAutomatica(act) && Registro.culinariaActiva)
        ctl.modoAutopiloto(0)
        ctl.parteAutomatica("equipo", true)
        assertTrue(Autopiloto.progresionEquipo)
        assertEquals(Autopiloto.Modo.APAGADO, Autopiloto.modo)
        // v1.375: cómo caza el grupo se elige una vez para todo ([comoCazaElGrupoUnaVezParaTodo]), no en cada interruptor.
        for (clave in listOf("pase", "misiones", "cartas", "farmeo")) {
            assertEquals(clave, emptyList<OpcionesDeParte>(), ctl.vista.botApp.partes.first { it.clave == clave }.opciones)
            assertNull(clave, ctl.opcionAutomatica(clave, 0, 1))
        }
        // Apagar el pase con el farmeo de cartas encendido lo avisa (el grupo puede seguir cazando un solo monstruo).
        ctl.parteAutomatica("cartas", true)
        assertTrue(ctl.parteAutomatica("pase", false)!!.contains("cartas"))
        // «Todo automático»: el modo en Automático y todo encendido; apagado, «Me pregunta» y todo apagado.
        ctl.todoAutomatico(true)
        assertTrue(ctl.vista.botApp.todo)
        assertEquals(Autopiloto.Modo.AUTO, Autopiloto.modo)
        // Menos «Farmear el equipo» (v1.223): apagado de fábrica y aparte (cuesta EXP). Se enciende solo; debajo va lo que dejó la última salida.
        assertFalse(parte("farmeo"))
        assertFalse(Preferencias.farmearEquipo(act))
        FarmeoDeEquipo.ultimoInforme = "Monte Mjolnir (60 min en el mapa): no cayó ninguna de las piezas que buscaba · EXP del grupo: +1,20 M."
        ctl.parteAutomatica("farmeo", true)!!.let { assertTrue(it, "sin límite de tiempo" in it && "el pase y las cartas esperan" in it) }
        assertTrue(Preferencias.farmearEquipo(act) && parte("farmeo"))
        ctl.vista.botApp.partes.first { it.clave == "farmeo" }.detalle.let { assertTrue(it, it.contains("Última salida: Monte Mjolnir (60 min en el mapa)")) }
        FarmeoDeEquipo.ultimoInforme = ""
        assertTrue(ctl.vista.botApp.todo) // no cuenta para «Todo automático»
        ctl.parteAutomatica("farmeo", false)
        assertFalse(Preferencias.farmearEquipo(act))
        // «Todo apagado» sí lo apaga.
        ctl.parteAutomatica("farmeo", true)
        ctl.todoAutomatico(false)
        assertFalse(Preferencias.farmearEquipo(act))
        assertEquals(1, ctl.vista.botApp.modo)
        assertTrue(ctl.vista.botApp.partes.none { it.encendida })
        assertFalse(Preferencias.paseActivo(act) || Preferencias.farmearCartas(act) || Preferencias.codexAutomatico(act) || Preferencias.armazemAutomatico(act) ||
            Preferencias.culinariaAutomatica(act) || Registro.culinariaActiva)
        // La rueda › Autopiloto ya no tiene el modo ni los interruptores: solo los límites, lo que propone y el camino a Bot.
        val (_, col) = act.crearPanel(Avanzado.AUTOPILOTO)
        val textos = ArrayList<String>()
        fun juntar(v: android.view.View) {
            if (v is android.widget.TextView) textos += v.text.toString()
            if (v is android.view.ViewGroup) (0 until v.childCount).forEach { juntar(v.getChildAt(it)) }
        }
        juntar(col)
        assertTrue(textos.any { "LÍMITES" in it })
        val deAntes = setOf("CADA COSA POR SEPARADO", "Progresión de equipo", "Álbum de cartas", "Praças de EXP y Zeny", "Me pregunta", "Todo automático")
        assertEquals(emptyList<String>(), textos.filter { it.trim() in deAntes })
        assertEquals(emptyList<String>(), erroresDePantalla())
    }

    /**
     * «Mínimo de minerales para ir a la forja» (v1.383; Angel: «Agrega una opción para yo poner cuántos minerales mínimo se ocupan para ir»), en
     * «Comprar y refinar equipo»: con − y + de 5 en 5, o escribiéndolo. Se guarda y la forja lo usa desde su próxima vuelta.
     */
    @Test
    fun elMinimoDeMineralesSeEligeEnLaPantalla() {
        val (act, nav) = abrir()
        val ctl = act.controlador
        val campo = LoQueHaceLaApp.MINIMO_DE_MINERALES
        fun numero() = ctl.vista.botApp.partes.first { it.clave == "equipo" }.numero!!
        fun signo(s: String) = tocar(act) { textos(it) == s }
        fun enElCampo() = ultimo(act) { descripcion(it) == campo }.config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text
        try {
            assertEquals("el de fábrica", 10, Autopiloto.minMinerales)
            assertEquals(NumeroDeParte(campo, 10, 2, 100, "Para 5 intentos de Elunium u Oridecon. 5 brutos cuentan como 1."), numero())
            assertEquals(listOf("equipo"), ctl.vista.botApp.partes.filter { it.numero != null }.map { it.clave })
            simularPrincipal(); ctl.refrescarYa()
            nav.ir(Pestana.AJUSTES); esperar()
            assertEquals("10", enElCampo())
            signo("+"); assertEquals(15, Autopiloto.minMinerales); assertEquals("15", enElCampo())
            signo("−"); signo("−"); signo("−"); assertEquals("el menor es para un intento", 2, Autopiloto.minMinerales)
            assertEquals("Para 1 intento de Elunium u Oridecon. 5 brutos cuentan como 1.", numero().ayuda)
            // Escrito: vale desde que es un número de los suyos; lo que no, no se guarda y al terminar vuelve el que vale.
            escribir(act, campo, "36"); assertEquals(36, Autopiloto.minMinerales)
            escribir(act, campo, ""); assertEquals("", enElCampo()); assertEquals(36, Autopiloto.minMinerales)
            escribir(act, campo, "1"); assertEquals(36, Autopiloto.minMinerales)
            listo(act, campo); assertEquals("36", enElCampo())
            escribir(act, campo, "40 z"); assertEquals(40, Autopiloto.minMinerales)
            escribir(act, campo, "950"); listo(act, campo); assertEquals(100, Autopiloto.minMinerales); assertEquals("100", enElCampo())
            escribir(act, campo, "38"); signo("+"); assertEquals("40", enElCampo())
            // Queda guardado.
            Autopiloto.minMinerales = 7
            Preferencias.cargarAutopiloto(act); assertEquals(40, Autopiloto.minMinerales)
            // Con «Comprar y refinar equipo» apagado no hay forja: no se muestra.
            ctl.parteAutomatica("equipo", false); esperar()
            assertTrue(nodos(act).none { descripcion(it) == campo })
            // Otro interruptor no tiene número que cambiar.
            ctl.numeroAutomatico("armazem", 100); assertEquals(40, Autopiloto.minMinerales)
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            Autopiloto.minMinerales = roidle.nucleo.PlanDeRefino.MINIMO_DE_FABRICA; Autopiloto.progresionEquipo = true; Preferencias.guardarAutopiloto(act)
        }
    }

    /**
     * Bot (v1.258): cada interruptor dice lo último que hizo y de quién (aunque la línea ya se fue de las 400 del registro); lo que espera
     * tu «Hazlo» sale en Bot según el modo; «Ahora no» lo esconde 1 h; «Hazlo» sin el servicio lo dice; y la tarjeta del modo dice dónde
     * cazan y qué hará el autopiloto con el mapa.
     */
    @Test
    fun botLoUltimoYLoQuePropone() {
        // De qué interruptor es cada línea, de quién y sin su prefijo.
        assertEquals(Triple("culinaria", "Bruma", "Como Ensalada de Fuerza."), Registro.automatismoDe("[Bruma] Cocina: como Ensalada de Fuerza."))
        assertEquals(Triple("armazem", "Lumen", "Voy a la Kafra de Prontera."), Registro.automatismoDe("Almacén [Lumen]: voy a la Kafra de Prontera."))
        assertEquals(Triple("pracas", null, "Plaza de EXP: adentro (prt_fild08)."), Registro.automatismoDe("Plaza de EXP: adentro (prt_fild08)."))
        assertEquals(Triple("torre", null, "Es la subida gratis de hoy."), Registro.automatismoDe("Torre sin Fin: es la subida gratis de hoy."))
        assertEquals(Triple("equipo", "Prueba", "Voy a refinar Espada +4."), Registro.automatismoDe("Forja [Prueba]: voy a refinar Espada +4."))
        assertEquals(Triple("equipo", "Bruma", "Purifiqué e hice 7 intentos en 3 piezas (5 logrados) en un solo viaje; no quedan minerales para otro intento."),
            Registro.automatismoDe("[Bruma] Forja: purifiqué e hice 7 intentos en 3 piezas (5 logrados) en un solo viaje; no quedan minerales para otro intento."))
        assertEquals(Triple("equipo", null, "Encajé Carta Poring en Espada."), Registro.automatismoDe("Cartas: encajé Carta Poring en Espada."))
        assertEquals(Triple("cartas", "Vesper", "Farmeo Carta Poring de Poring."), Registro.automatismoDe("[Vesper] Cartas: farmeo Carta Poring de Poring."))
        assertEquals(Triple("farmeo", "Bruma", "Salgo a Monte Mjolnir."), Registro.automatismoDe("[Bruma] Equipo: salgo a Monte Mjolnir."))
        // Quien juega por su cuenta (v1.274): lo suyo cae en el interruptor de cada cosa.
        assertEquals(Triple("cartas", "Ana", "Busca Carta Drops de Drops en Campo de Rachel (12) (una cada 17.3 h) (por su cuenta)."),
            Registro.automatismoDe("[Ana] Cartas: busca Carta Drops de Drops en Campo de Rachel (12) (una cada 17.3 h) (por su cuenta)."))
        assertEquals(Triple("cartas", "Ana", "Dejo Drops: ya tiene Carta Drops."), Registro.automatismoDe("[Ana] Cartas: dejo Drops: ya tiene Carta Drops."))
        assertEquals(Triple("farmeo", "Ana", "Busca Sandalias [1] (una cada 19 min) en Monte Mjolnir (01) (por su cuenta)."),
            Registro.automatismoDe("[Ana] Equipo: busca Sandalias [1] (una cada 19 min) en Monte Mjolnir (01) (por su cuenta)."))
        assertEquals(Triple("pase", "Ana", "Caza Poring en Prado de Prontera · 3/10 (por su cuenta)."),
            Registro.automatismoDe("[Ana] Pase: caza Poring en Prado de Prontera · 3/10 (por su cuenta)."))
        assertEquals("codex", Registro.automatismoDe("Codex: subo FUE a Nv 3.")?.first)
        assertEquals("pase", Registro.automatismoDe("Pase: hago las misiones de cazar del pase de batalla con el grupo.")?.first)
        assertEquals("album", Registro.automatismoDe("[Lumen] Álbum de Cartas: registré Carta Poring.")?.first)
        assertEquals(Triple("misiones", "Bruma", "El contrato «Cazar 30× Zangão» va a su piloto de misiones."),
            Registro.automatismoDe("[Bruma] Misiones solas: el contrato «Cazar 30× Zangão» va a su piloto de misiones."))
        // El Peco Peco (v1.279).
        assertEquals(Triple("montura", "Arkan", "Me subo (con Maestría de Caballería 5 pega igual de rápido, carga 1.000 más y camina más rápido)."),
            Registro.automatismoDe("[Arkan] Peco Peco: me subo (con Maestría de Caballería 5 pega igual de rápido, carga 1.000 más y camina más rápido)."))
        // Lo que no es de ningún interruptor (el diagnóstico del pase, el botín del Codex, el autopiloto) no cuenta.
        listOf("Pase canal: ensayo voluntario con Bruma", "Pase verificación [Bruma]: nada", "Codex del servidor: botín de 3 monstruos.",
            "Autopiloto: no pude calcular.", "[Bruma] Su bot avisa: sin flechas.", "Cocina:").forEach { assertNull(it, Registro.automatismoDe(it)) }

        simularPrincipal()
        Registro.mapaActual = "pay_fild01"
        val (act, nav) = abrir()
        val ctl = act.controlador
        fun ultimo(clave: String) = ctl.vista.botApp.partes.first { it.clave == clave }.ultimo
        ctl.parteAutomatica("codex", true)
        ctl.parteAutomatica("culinaria", true)
        ctl.parteAutomatica("album", true)
        assertEquals("Encendido · todavía nada en esta sesión", ultimo("codex"))
        Registro.anotar("[Bruma] Cocina: como Ensalada de Fuerza.")
        Registro.anotar("Álbum de Cartas: registré Carta Poring.")
        // 450 líneas más: la de la Cocina se va del registro, pero el interruptor la sigue diciendo.
        repeat(450) { Registro.anotar("Combate: vuelta $it") }
        assertTrue(Registro.bitacora(400).lines().none { "Ensalada" in it })
        ctl.refrescarYa()
        assertEquals("Hace un momento · Bruma: Como Ensalada de Fuerza.", ultimo("culinaria"))
        assertEquals("Hace un momento · Prueba: Registré Carta Poring.", ultimo("album"))
        ctl.parteAutomatica("codex", false)
        assertEquals("Apagado", ultimo("codex"))

        // Lo que espera tu «Hazlo»: con «Me pregunta», todo; con «Automático», solo las compras y los farmeos (lo demás lo hace solo).
        val mapa = Autopiloto.Accion.Mapa("prt_fild08", false, "Mapa: Campo de Prontera — rinde 18 % más")
        val rol = Autopiloto.Accion.Rol(null, null, true, true, "Roles: Prueba = atacante (caza sola)")
        Autopiloto.acciones = listOf(rol, mapa)
        Autopiloto.calculadoEn = System.currentTimeMillis()
        ctl.modoAutopiloto(1)
        assertEquals(listOf("Roles y habilidades", "Cambiar de mapa"), ctl.vista.botApp.propuestas.map { it.titulo })
        assertEquals("Campo de Prontera — rinde 18 % más", ctl.vista.botApp.propuestas[1].texto)
        assertEquals("Prueba = atacante (caza sola)", ctl.vista.botApp.propuestas[0].texto)
        assertEquals("Caza en Bosque de Payon. Conviene Campo de Prontera: el autopiloto espera tu OK en Inicio.", ctl.vista.botApp.estadoMapa)
        // En Mapas se sigue diciendo dónde está la propuesta.
        assertEquals("Conviene Campo de Prontera: el autopiloto espera tu OK en Inicio.", ctl.ahoraMapa(null)?.siguiente)
        nav.ir(Pestana.GRUPO); esperar()
        capturar(act, "24-real-grupo-propuestas")
        nav.ir(Pestana.AJUSTES); esperar()
        capturar(act, "24-real-ajustes-modo")
        ctl.modoAutopiloto(2)
        assertEquals(emptyList<String>(), ctl.vista.botApp.propuestas.map { it.titulo })
        ctl.modoAutopiloto(1)
        // «Ahora no»: no la vuelve a proponer en 1 h (y la tarjeta del modo lo dice).
        assertEquals("Lo dejo: no te lo vuelvo a proponer en 1 h.", ctl.posponerPropuesta(mapa.clave))
        assertEquals(listOf("Roles y habilidades"), ctl.vista.botApp.propuestas.map { it.titulo })
        assertTrue(Autopiloto.pospuesta(mapa.clave))
        assertFalse(Autopiloto.pospuesta(mapa.clave, System.currentTimeMillis() + Autopiloto.POSPONER_MS + 1))
        assertEquals("Caza en Bosque de Payon. Conviene Campo de Prontera; lo dejaste para más tarde.", ctl.vista.botApp.estadoMapa)
        // «Hazlo» sin el servicio lo dice; una que ya no está, también.
        assertEquals("Conéctate primero.", ctl.hacerPropuesta(rol.clave))
        assertEquals("Ya no hace falta: el autopiloto lo volvió a calcular.", ctl.hacerPropuesta("m:otro"))
        // Sin cazar, la tarjeta del modo no dice dónde.
        Registro.paso = Paso.DETENIDO
        ctl.refrescarYa()
        assertNull(ctl.vista.botApp.estadoMapa)
        // Bot del juego: en la ficha de cada uno (v1.265), abierto y sin errores.
        nav.verPersonaje(ctl.vista.personajes.first().clave, Seccion.BOT); esperar(800)
        assertEquals(emptyList<String>(), erroresDePantalla())
    }

    private fun vistas(v: android.view.View): List<android.view.View> =
        if (v is android.view.ViewGroup) listOf(v) + (0 until v.childCount).flatMap { vistas(v.getChildAt(it)) } else listOf(v)

    /**
     * Copiar y pegar las cuentas (v1.261), con la app de verdad. Cada dato con un toque (la contraseña, marcada como sensible). Todas en
     * lista y en tabla: la principal, las acompañantes, las creadas y la de un perfil, una por usuario, con los datos del registro de
     * las creadas y sin el borrador. Lo copiado vuelve igual. «Pegar» en «Agregar cuenta» pone, una tras otra, las de lo copiado que
     * todavía no están en la app.
     */
    /**
     * Cuentas y grupos (v1.292, Ajustes; Angel: «No trates a la primer cuenta como cuenta principal. Se deberá poder hacer más de un grupo, por si
     * decido ir en 2 grupos diferentes y poder seleccionar a qué grupo pertenece cada uno»), con la app de verdad y sin el servicio: cada cuenta
     * guardada con su grupo (aunque no esté conectada), dos grupos con su líder, su nombre y sus reglas, «Solo apoyo», una sola, una apagada y
     * el título de Inicio. Ninguna es «la principal».
     */
    @Test
    fun cuentasYGruposEnAjustes() {
        limpiarCuentas()
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        try {
            listOf("Arkan", "Bruma", "Vesper", "Lumen").forEachIndexed { l, n -> Credenciales.guardarCuenta(ctx, l, Cuenta("${n.lowercase()}_pay", "x$l", n)) }
            val (act, nav) = abrir()
            val c = act.controlador
            fun grupos() = c.also { it.refrescarYa() }.vista.grupos!!
            fun queHace(nombre: String) = grupos().cuentas.first { it.nombre == nombre }.queHace

            // Recién guardadas: todas en el Grupo 1, que lleva la primera.
            val g = grupos()
            assertEquals(listOf("Arkan", "Bruma", "Vesper", "Lumen"), g.cuentas.map { it.nombre })
            assertEquals(listOf(1, 1, 1, 1), g.cuentas.map { it.grupo })
            assertEquals(listOf(true, false, false, false), g.cuentas.map { it.lider })
            assertEquals("Lidera Grupo 1 · elige el mapa", g.cuentas[0].queHace)
            assertEquals("Grupo 1 · sigue a Arkan", g.cuentas[1].queHace)
            assertEquals("Guardada", g.cuentas[1].detalle)
            assertEquals(listOf(false, true, true, true), g.cuentas.map { it.puedeApoyar })
            assertEquals("1 grupo de 4", g.resumen)
            assertEquals(listOf(1), g.grupos.map { it.numero })
            assertTrue(g.grupos[0].armado)
            assertEquals("Arkan", g.grupos[0].lider)
            assertEquals("Tu grupo", roidle.app.ui.tituloDelGrupo(c.vista))
            assertFalse(g.cuentas.any { "rincipal" in it.queHace || "compañ" in it.queHace })

            // Lumen al Grupo 2: sola en él hasta que llegue otra (con una no se arma).
            assertEquals("Lumen va en Grupo 2. Con una sola cuenta no se arma: juega sola hasta que pongas otra.", c.grupoDeCuenta(3, 2))
            assertEquals("En Grupo 2, sola: agrega otra cuenta para armarlo", queHace("Lumen"))
            assertFalse(grupos().grupos.first { it.numero == 2 }.armado)
            assertEquals("Tus cuentas", roidle.app.ui.tituloDelGrupo(c.vista))
            // Vesper también: el Grupo 2 se arma y lo lleva su primera cuenta; después, Lumen.
            assertEquals("Vesper va en Grupo 2 y lo lleva: elige el mapa y arma el grupo en el juego.", c.grupoDeCuenta(2, 2))
            assertEquals("2 grupos", grupos().resumen)
            assertEquals("Lumen lleva Grupo 2: elige el mapa y arma el grupo; las demás la siguen.", c.liderDeGrupo(3))
            assertNull(c.liderDeGrupo(3))
            assertEquals(listOf("Arkan", "Bruma", "Lumen", "Vesper"), grupos().cuentas.map { it.nombre })
            assertEquals("Grupo 2 · sigue a Lumen", queHace("Vesper"))
            assertEquals("Tus grupos", roidle.app.ui.tituloDelGrupo(c.vista))
            assertEquals(listOf("Arkan", "Lumen"), grupos().grupos.map { it.lider })

            // El nombre de cada grupo: limpio, cortado como el juego y guardado; el mismo otra vez no hace nada.
            assertEquals("Guardado: el grupo se va a llamar «Los de Payon» al conectar.", c.nombreDeGrupo(2, "  Los   de Payon "))
            assertEquals("Los de Payon", Preferencias.reparto(ctx).grupo(2).nombre)
            assertEquals("", Preferencias.reparto(ctx).grupo(1).nombre)
            assertNull(c.nombreDeGrupo(2, "Los de Payon"))
            assertEquals("Los de Payon", grupos().titulo(2))
            assertEquals("Los de Payon · sigue a Lumen", queHace("Vesper"))
            c.nombreDeGrupo(2, "x".repeat(40))
            assertEquals(23, Preferencias.reparto(ctx).grupo(2).nombre.length)
            assertEquals("Guardado: el grupo se va a llamar como su líder al conectar.", c.nombreDeGrupo(2, "   "))
            assertEquals("", Preferencias.reparto(ctx).grupo(2).nombre)

            // Las reglas, de cada grupo.
            assertEquals("EXP para quien mata: su líder se lo pide al juego.", c.reglaDeGrupo(2, 0, false))
            assertFalse(Preferencias.reparto(ctx).grupo(2).expRepartida)
            assertTrue(Preferencias.reparto(ctx).grupo(1).expRepartida)
            assertEquals("Sin bolsa común: cada una se queda con lo que suelta el monstruo que mata.", c.reglaDeGrupo(2, 1, false))
            assertFalse(Preferencias.reparto(ctx).grupo(2).botinComun)
            assertNull(c.reglaDeGrupo(2, 1, false))
            // La cuenta del lugar 0 lleva el Grupo 1: lo que lee la app por dentro es lo suyo.
            assertTrue(Preferencias.grupo(ctx).expRepartida && Preferencias.grupo(ctx).botinComun && Preferencias.grupo(ctx).activo)

            // Solo apoyo: para las que siguen a su líder; al hacerla líder, vuelve a cazar.
            assertEquals("Bruma va solo de apoyo: usa habilidades de apoyo y se queda atrás.", c.soloApoyo(1, true))
            assertTrue(Credenciales.soloApoyoDelLugar(ctx, 1))
            assertEquals("«Solo apoyo» es para las que siguen al líder de su grupo.", c.soloApoyo(3, true))
            assertEquals("Bruma lleva Grupo 1: elige el mapa y arma el grupo; las demás la siguen. Ya no va solo de apoyo: el líder caza.", c.liderDeGrupo(1))
            assertFalse(Credenciales.soloApoyoDelLugar(ctx, 1))

            // Sola y apagada: el Grupo 1 se deshace (Arkan queda sola en él).
            assertEquals("Bruma juega sola: elige su mapa y hace sus misiones. Arkan queda sola en Grupo 1: juega sola hasta que pongas otra.",
                c.grupoDeCuenta(1, roidle.app.ui.TusGruposVista.SOLA))
            assertEquals("1 grupo de 2 · 2 solas", grupos().resumen)
            assertEquals("Arkan no se conecta.", c.grupoDeCuenta(0, roidle.app.ui.TusGruposVista.APAGADA))
            assertEquals("1 grupo de 2 · 1 sola · 1 apagada", grupos().resumen)
            assertEquals(listOf("Lumen", "Vesper", "Bruma", "Arkan"), grupos().cuentas.map { it.nombre })
            assertEquals("Apagada", grupos().cuentas.last().detalle)
            c.grupoDeCuenta(1, roidle.app.ui.TusGruposVista.APAGADA)
            assertEquals("Vesper no se conecta. Lumen queda sola en Grupo 2: juega sola hasta que pongas otra.",
                c.grupoDeCuenta(2, roidle.app.ui.TusGruposVista.APAGADA))
            assertEquals("Deja al menos una cuenta encendida: si no, no se conecta ninguna.", c.grupoDeCuenta(3, roidle.app.ui.TusGruposVista.APAGADA))
            assertEquals(2, Preferencias.reparto(ctx).lugar(3))

            // En Ajustes y en la hoja de la pantalla de inicio, con una cuenta abierta: se arma sin errores.
            c.grupoDeCuenta(0, 1); c.grupoDeCuenta(1, 1)
            nav.ir(Pestana.AJUSTES); nav.cuentaAbierta = "l2"; esperar(600)
            nav.cuentas = true; esperar(600)
            nav.cuentas = false; nav.cuentaAbierta = null; esperar()
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            limpiarCuentas()
        }
    }

    /**
     * Crear y renombrar grupos como el jugador (v1.301; Angel: «si quiero más grupos ni siquiera puedo cambiarles el nombre del grupo», «el grupo 2
     * y 3 no puede renombrarse»): en Ajustes › Cuentas y grupos, «Crear grupo» con su nombre y sus cuentas, «Editar» para cambiarle el nombre
     * (con «Guardar» o con «Listo» en el teclado), el Grupo 3 creado vacío y con nombre, «Quitar grupo», y la hoja de una cuenta (sigue a su
     * cuenta; «¿Dónde juega?» vale con un toque).
     */
    @Test
    fun crearYRenombrarGrupos() {
        limpiarCuentas()
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        try {
            listOf("Arkan", "Bruma", "Vesper", "Lumen").forEachIndexed { l, n -> Credenciales.guardarCuenta(ctx, l, Cuenta("${n.lowercase()}_pay", "x$l", n)) }
            val (act, nav) = abrir()
            val c = act.controlador
            fun reparto() = Preferencias.reparto(ctx)
            val cuatro = listOf(0, 1, 2, 3)
            // Sin conectar, Cuentas y grupos está en la hoja de cuentas de la pantalla de conectar (conectada, en Ajustes: la misma lista).
            nav.cuentas = true; c.refrescarYa(); esperar()
            assertEquals(2, c.vista.grupos!!.nuevo)

            // «Crear grupo»: el nombre arriba, Vesper y Lumen, y que lo lleve Lumen.
            tocar(act) { textos(it) == "Crear grupo" }
            assertEquals(roidle.app.ui.EstadoNav.GRUPO_NUEVO, nav.grupoAbierto)
            escribir(act, "Nombre del grupo", "  Los   de Geffen ")
            tocar(act) { descripcion(it).startsWith("Vesper:") }
            tocar(act) { descripcion(it).startsWith("Lumen:") }
            tocar(act) { descripcion(it) == "Que lo lleve Lumen" }
            tocar(act) { descripcion(it) == "Crear el grupo" }
            assertNull(nav.grupoAbierto)
            assertEquals("Los de Geffen", reparto().grupo(2).nombre)
            assertEquals(listOf(2, 3), reparto().miembros(2, cuatro))
            assertEquals(3, reparto().lider(2, cuatro))
            assertEquals(listOf(0, 1), reparto().miembros(1, cuatro))
            c.refrescarYa(); esperar()
            assertEquals(listOf("Grupo 1", "Los de Geffen"), c.vista.grupos!!.grupos.map { it.titulo })

            // Cambiarle el nombre al Grupo 2: «Editar», escribir y «Listo» en el teclado.
            tocar(act) { descripcion(it) == "Editar Los de Geffen" }
            assertEquals(2, nav.grupoAbierto)
            escribir(act, "Nombre del grupo", "Los Magos")
            listo(act, "Nombre del grupo")
            assertNull(nav.grupoAbierto)
            assertEquals("Los Magos", reparto().grupo(2).nombre)
            assertEquals(listOf(2, 3), reparto().miembros(2, cuatro))
            // Y al Grupo 1 (el que lleva Arkan), con «Guardar».
            c.refrescarYa(); esperar()
            tocar(act) { descripcion(it) == "Editar Grupo 1" }
            escribir(act, "Nombre del grupo", "Los de Payon")
            tocar(act) { descripcion(it) == "Guardar el grupo" }
            assertEquals("Los de Payon", reparto().grupo(1).nombre)

            // El Grupo 3, vacío y con nombre; después se renombra y se quita.
            c.refrescarYa(); esperar()
            tocar(act) { textos(it) == "Crear grupo" }
            escribir(act, "Nombre del grupo", "Tercero")
            tocar(act) { descripcion(it) == "Crear el grupo" }
            assertEquals("Tercero", reparto().grupo(3).nombre)
            assertEquals(listOf(1, 2, 3), reparto().existentes(cuatro))
            assertTrue(reparto().miembros(3, cuatro).isEmpty())
            c.refrescarYa(); esperar()
            assertNull(c.vista.grupos!!.nuevo)
            assertTrue(nodos(act).none { textos(it) == "Crear grupo" })
            tocar(act) { descripcion(it) == "Editar Tercero" }
            escribir(act, "Nombre del grupo", "Los Terceros")
            tocar(act) { descripcion(it) == "Guardar el grupo" }
            assertEquals("Los Terceros", reparto().grupo(3).nombre)
            c.refrescarYa(); esperar()
            tocar(act) { descripcion(it) == "Editar Los Terceros" }
            tocar(act) { textos(it) == "Quitar grupo" }
            tocar(act) { textos(it) == "Sí, quitarlo" }
            assertEquals(listOf(1, 2), reparto().existentes(cuatro))
            assertEquals("", reparto().grupo(3).nombre)

            // La hoja de una cuenta: sigue a su cuenta («l1» → «u:…») y «¿Dónde juega?» vale con un toque.
            c.refrescarYa(); esperar()
            nav.cuentaAbierta = "l1"; esperar(700)
            assertEquals("u:bruma_pay|bruma", nav.cuentaAbierta)
            tocar(act) { descripcion(it).startsWith("Sola:") }
            assertEquals(roidle.nucleo.TusGrupos.SOLA, reparto().lugar(1))
            tocar(act) { descripcion(it).startsWith("Los Magos:") }
            assertEquals(2, reparto().lugar(1))
            nav.cuentaAbierta = null; esperar(700)
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            limpiarCuentas()
        }
    }

    /** Lo que dice la app al crear, editar y quitar un grupo (v1.301), con el controlador de verdad. */
    @Test
    fun guardarYQuitarGrupos() {
        limpiarCuentas()
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        try {
            listOf("Arkan", "Bruma", "Vesper", "Lumen").forEachIndexed { l, n -> Credenciales.guardarCuenta(ctx, l, Cuenta("${n.lowercase()}_pay", "x$l", n)) }
            val (act, _) = abrir()
            val c = act.controlador
            val cuatro = listOf(0, 1, 2, 3)
            assertEquals("Creé Los de Geffen con Vesper y Lumen. Lo lleva Lumen: elige el mapa y las demás la siguen.",
                c.guardarGrupo(null, roidle.app.ui.GrupoEditado("Los de Geffen", setOf(2, 3), 3)))
            assertEquals("Sin cambios en Los de Geffen.", c.guardarGrupo(2, roidle.app.ui.GrupoEditado("Los de Geffen", setOf(2, 3), 3)))
            assertEquals("Guardé Los Magos. En el juego se va a llamar «Los Magos» al conectar.",
                c.guardarGrupo(2, roidle.app.ui.GrupoEditado("Los Magos", setOf(2, 3), 3)))
            assertEquals("Guardé Grupo 2. En el juego se va a llamar como su líder al conectar.",
                c.guardarGrupo(2, roidle.app.ui.GrupoEditado("", setOf(2, 3), 3)))
            // Vesper sale (juega sola) y entra Bruma, que deja el Grupo 1: ahí queda Arkan sola.
            assertEquals("Guardé Grupo 2. Lo lleva Lumen: elige el mapa y las demás la siguen. Vesper juega sola.",
                c.guardarGrupo(2, roidle.app.ui.GrupoEditado("", setOf(1, 3), 3)))
            assertEquals(roidle.nucleo.TusGrupos.SOLA, Preferencias.reparto(ctx).lugar(2))
            assertEquals(listOf(0), Preferencias.reparto(ctx).miembros(1, cuatro))
            assertEquals("Creé Grupo 3. Elige 2 cuentas o más para armarlo en el juego.", c.guardarGrupo(null, roidle.app.ui.GrupoEditado("", emptySet(), null)))
            assertEquals("Ya tienes 3 grupos: quita uno para crear otro, o cambia las cuentas de los que tienes.",
                c.guardarGrupo(null, roidle.app.ui.GrupoEditado("Otro", emptySet(), null)))
            assertEquals("Quité Grupo 3.", c.quitarGrupo(3))
            assertNull(c.quitarGrupo(3))
            assertEquals("Quité Grupo 2. Bruma y Lumen juegan solas.", c.quitarGrupo(2))
            assertEquals(listOf(1), Preferencias.reparto(ctx).existentes(cuatro))
        } finally {
            limpiarCuentas()
        }
    }

    /**
     * La hoja de un grupo sigue a sus cuentas aunque la app las cambie de lugar con la hoja abierta (v1.311): al reconectar, la que lleva el
     * primero de tus grupos pasa al lugar 0. Antes la hoja guardaba con los lugares de antes: aquí metía a Arkan en el grupo, como su líder, y
     * Lumen se iba a jugar sola.
     */
    @Test
    fun laHojaDelGrupoSigueASusCuentasAunqueCambienDeLugar() {
        limpiarCuentas()
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        try {
            listOf("Arkan", "Bruma", "Vesper", "Lumen").forEachIndexed { l, n -> Credenciales.guardarCuenta(ctx, l, Cuenta("${n.lowercase()}_pay", "x$l", n)) }
            val (act, nav) = abrir()
            val c = act.controlador
            fun reparto() = Preferencias.reparto(ctx)
            val cuatro = listOf(0, 1, 2, 3)
            // Los de Geffen: Vesper y Lumen, y lo lleva Lumen.
            c.guardarGrupo(null, roidle.app.ui.GrupoEditado("Los de Geffen", setOf(2, 3), 3))
            nav.cuentas = true; c.refrescarYa(); esperar()
            tocar(act) { descripcion(it) == "Editar Los de Geffen" }
            assertEquals(2, nav.grupoAbierto)
            // Con la hoja abierta, Lumen pasa al lugar 0 y Arkan al 3, como al reconectar (Caza.ponerConductoraEnSuLugar).
            Credenciales.intercambiar(ctx, 0, 3)
            Preferencias.guardarReparto(ctx, roidle.nucleo.TusGrupos.intercambiar(reparto(), 0, 3))
            c.refrescarYa(); esperar()
            assertEquals("Lumen", Credenciales.cuenta(ctx, 0).personaje)
            assertEquals(listOf(0, 2), reparto().miembros(2, cuatro))
            // Otro nombre y «Guardar»: siguen Lumen (ahora en el lugar 0, su líder) y Vesper; Arkan, en el Grupo 1.
            escribir(act, "Nombre del grupo", "Los Magos")
            tocar(act) { descripcion(it) == "Guardar el grupo" }
            assertNull(nav.grupoAbierto)
            assertEquals("Los Magos", reparto().grupo(2).nombre)
            assertEquals(listOf(0, 2), reparto().miembros(2, cuatro))
            assertEquals(0, reparto().lider(2, cuatro))
            assertEquals(1, reparto().lugar(3))
            assertEquals(listOf(1, 3), reparto().miembros(1, cuatro))
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            limpiarCuentas()
        }
    }

    /**
     * «Que lo lleve» solo en la hoja de una cuenta que no lleva ya su grupo (v1.311): sola en el Grupo 2 lo lleva aunque no esté armado, y el
     * botón salía y no hacía nada.
     */
    @Test
    fun queLoLleveSoloSiNoLoLlevaYa() {
        limpiarCuentas()
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        try {
            listOf("Arkan", "Bruma", "Vesper").forEachIndexed { l, n -> Credenciales.guardarCuenta(ctx, l, Cuenta("${n.lowercase()}_pay", "x$l", n)) }
            val (act, nav) = abrir()
            val c = act.controlador
            // Vesper, sola en el Grupo 2: ya lo lleva.
            c.grupoDeCuenta(2, 2)
            nav.cuentas = true; c.refrescarYa(); esperar()
            nav.cuentaAbierta = "l2"; esperar(700)
            assertTrue(nodos(act).any { descripcion(it) == "Editar Grupo 2" })
            assertTrue(nodos(act).none { descripcion(it) == "Que lleve Grupo 2" })
            // Bruma, en el Grupo 1 que lleva Arkan: sí sale.
            nav.cuentaAbierta = "l1"; esperar(700)
            assertTrue(nodos(act).any { descripcion(it) == "Que lleve Grupo 1" })
            nav.cuentaAbierta = null; esperar(700)
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            limpiarCuentas()
        }
    }

    /**
     * Quitar una cuenta y agregar otra (v1.311): la nueva cae en el lugar libre y entra a tu primer grupo, pero no lo lleva. Antes el lugar libre
     * seguía en su grupo y de líder elegido: la nueva llevaba el grupo (y la app, con el autopiloto completo) sin que la eligieras.
     */
    @Test
    fun laCuentaQueAgregasDondeQuitasteOtraNoLlevaElGrupo() {
        limpiarCuentas()
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        try {
            listOf("Arkan", "Bruma", "Vesper").forEachIndexed { l, n -> Credenciales.guardarCuenta(ctx, l, Cuenta("${n.lowercase()}_pay", "x$l", n)) }
            val tres = listOf(0, 1, 2)
            // Vesper lleva el Grupo 1 (elegida). La quitas: su lugar queda libre, fuera del grupo y sin líder elegido.
            Preferencias.guardarReparto(ctx, Preferencias.reparto(ctx).conLider(2))
            assertEquals(2, Preferencias.reparto(ctx).lider(1, tres))
            TusCuentas.quitar(ctx, 2)
            assertEquals(listOf(0, 1), Credenciales.lugaresGuardados(ctx))
            assertEquals(roidle.nucleo.TusGrupos.SOLA, Preferencias.reparto(ctx).lugar(2))
            assertEquals(-1, Preferencias.reparto(ctx).grupo(1).lider)
            // Agregas a Lumen: cae en el lugar 2, juega con las tuyas y el grupo lo sigue llevando Arkan.
            assertEquals(2 to true, TusCuentas.guardarOAgregar(ctx, Cuenta("lumen_pay", "x3", "Lumen")))
            assertEquals(tres, Preferencias.reparto(ctx).miembros(1, tres))
            assertEquals(0, Preferencias.reparto(ctx).lider(1, tres))
            assertEquals(0, roidle.nucleo.TusGrupos.conductora(Preferencias.reparto(ctx), tres))
            // Lo que quedó guardado así de antes (la cuenta borrada sin tocar los grupos): al agregar otra, el lugar libre tampoco trae el líder.
            Preferencias.guardarReparto(ctx, Preferencias.reparto(ctx).conLider(2))
            Credenciales.borrarCuenta(ctx, 2)
            assertEquals(2 to true, TusCuentas.guardarOAgregar(ctx, Cuenta("selene_pay", "x4", "Selene")))
            assertEquals(tres, Preferencias.reparto(ctx).miembros(1, tres))
            assertEquals(0, Preferencias.reparto(ctx).lider(1, tres))
        } finally {
            limpiarCuentas()
        }
    }

    /**
     * La Torre sin Fin la sube cualquiera de tus grupos que tenga 4 (v1.294): el aviso de debajo del interruptor mira todos los grupos. Hasta
     * la v1.294 solo miraba el primero, y un Grupo 2 de 4, que sí sube, salía como «Grupo 1 tiene 2». Con tres grupos los nombra a todos.
     */
    @Test
    fun laTorreMiraTodosLosGrupos() {
        limpiarCuentas()
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        try {
            Preferencias.guardarUsarTorre(ctx, true)
            listOf("Arkan", "Bruma", "Vesper", "Lumen", "Rion", "Sela").forEachIndexed { l, n -> Credenciales.guardarCuenta(ctx, l, Cuenta("${n.lowercase()}_pay", "x$l", n)) }
            val (act, _) = abrir()
            val c = act.controlador
            fun torre() = c.also { it.refrescarYa() }.vista.botApp.partes.first { it.clave == "torre" }.ultimo

            // Las seis en el Grupo 1: no es de 4.
            assertEquals("Encendido · Grupo 1 tiene 6: la Torre pide un grupo de exactamente 4", torre())
            // Cuatro al Grupo 2: ese la sube.
            (2..5).forEach { c.grupoDeCuenta(it, 2) }
            assertEquals("Encendido · empieza al conectar", torre())
            // Una de vuelta al Grupo 1: ninguno tiene 4.
            c.grupoDeCuenta(5, 1)
            assertEquals("Encendido · Grupo 1 tiene 3 y Grupo 2 tiene 3: la Torre pide un grupo de exactamente 4", torre())
            // Tres grupos de 2, uno con su nombre.
            c.nombreDeGrupo(2, "Los de Payon")
            c.grupoDeCuenta(4, 3); c.grupoDeCuenta(5, 3)
            assertEquals("Encendido · Grupo 1 tiene 2, Los de Payon tiene 2 y Grupo 3 tiene 2: la Torre pide un grupo de exactamente 4", torre())
            // Sin grupo armado.
            (0..5).forEach { c.grupoDeCuenta(it, roidle.app.ui.TusGruposVista.SOLA) }
            assertEquals("Encendido · todas juegan solas: la Torre pide un grupo de 4 (ármalo en Ajustes › Cuentas y grupos)", torre())
        } finally {
            limpiarCuentas()
        }
    }

    /**
     * v1.298 (Angel: «Lleva los tiers a la pestaña de builds de la app»): los tiers de la guía en la app de verdad. Elegir build y la ficha
     * del personaje llevan los de cada build; la Guía de builds las agrupa de SSS a F por la columna elegida (Sola, En pareja, En grupo),
     * cada una con sus tres tiers, y en la ficha de una build dice por qué está ahí.
     */
    @Test
    fun losTiersDeLasBuilds() {
        limpiarCuentas()
        simularPrincipal()
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val t = roidle.nucleo.TiersDeBuilds.tabla!!
        Preferencias.guardarBuild(ctx, "Prueba", null); Autopiloto.build = null
        try {
            val (act, nav) = abrir()
            val c = act.controlador
            // Elegir build: cada una de su clase con los tiers de la guía.
            val opciones = c.builds("p").filter { it.id != null }
            assertTrue(opciones.isNotEmpty())
            opciones.forEach { o ->
                val x = t[o.id]!!
                assertEquals(o.id, listOf(x.sola.tier, x.pareja.tier, x.grupo.tier), o.tiers!!.let { listOf(it.sola, it.enPareja, it.enGrupo) })
                // v1.300: «≈» en los que cambian más de un tier con otros supuestos.
                assertEquals(o.id, (0..2).map { x.firme(it) }, o.tiers!!.firmes)
            }
            // La ficha: la build que sigue, con sus tiers y con quién va mejor en pareja.
            val id = opciones.first().id!!
            c.elegirBuild("p", id); c.refrescarYa(); esperar()
            val b = c.vista.personajes.first { it.clave == "p" }.build!!
            assertEquals(t[id]!!.grupo.tier, b.tiers!!.enGrupo)
            assertNotNull(b.tiers!!.pareja)
            assertFalse("sin lo de entre paréntesis", b.tiers!!.pareja!!.endsWith(")"))
            nav.ir(Pestana.PERSONAJE); nav.seccion = Seccion.BUILD; esperar()
            capturar(act, "23-real-ficha-build-tiers")

            // La Guía de builds: de SSS a F por la columna elegida, cada una con sus tres tiers.
            fun textos(v: android.view.View): List<String> = when (v) {
                is android.widget.TextView -> listOf(v.text.toString())
                is android.view.ViewGroup -> (0 until v.childCount).flatMap { textos(v.getChildAt(it)) }
                else -> emptyList()
            }
            fun buscar(v: android.view.View, que: (android.view.View) -> Boolean): android.view.View? = if (que(v)) v
                else (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { buscar(g.getChildAt(it), que) } }
            val nombres = Registro.datos.builds.associate { it.nombre to it.id }
            fun primera(l: List<String>) = nombres.getValue(l.first { it in nombres })
            var col = act.crearPanel(Avanzado.BUILDS).second
            var l = textos(col)
            assertTrue(l.contains("Sola") && l.contains("En pareja") && l.contains("En grupo") && l.contains("Combos"))
            assertEquals("el «≈» de cada build que depende de los supuestos", t.builds.values.sumOf { b -> (0..2).count { !b.firme(it) } }, l.count { it == "≈" })
            assertEquals("el primer tier, SSS", "SSS", l.first { it in setOf("SSS", "SS", "S", "A", "B", "C", "D", "F") })
            assertEquals("la primera, la más rápida sola", t.builds.values.maxBy { it.sola.puntos }.id, primera(l))
            assertEquals("cada build una vez", Registro.datos.builds.size, l.count { it in nombres })
            assertTrue(l.contains("SOLA") && l.contains("PAREJA") && l.contains("GRUPO"))
            assertEquals("las que no arma a cada nivel, sin tier", Registro.datos.builds.any { t[it.id] == null }, l.any { it.startsWith("SIN TIER") })
            nav.avanzado = Avanzado.BUILDS; esperar()
            capturar(act, "23-real-guia-tiers")
            nav.avanzado = null; esperar(300)
            // En grupo: primero la que más suma a los grupos.
            buscar(col) { it.contentDescription == "En grupo" }!!.performClick(); esperar()
            col = act.crearPanel(Avanzado.BUILDS).second
            l = textos(col)
            assertEquals(t.builds.values.maxBy { it.grupo.puntos }.id, primera(l))
            nav.avanzado = Avanzado.BUILDS; esperar()
            capturar(act, "23-real-guia-tiers-grupo")
            nav.avanzado = null; esperar(300)
            // La ficha de una build: sus tiers y por qué.
            val nombre = Registro.datos.builds.first { it.id == primera(l) }.nombre
            buscar(col) { v -> v.isClickable && v is android.view.ViewGroup && textos(v).firstOrNull() == nombre }!!.performClick(); esperar()
            col = act.crearPanel(Avanzado.BUILDS).second
            l = textos(col)
            assertTrue(l.contains("TIERS · DEL 10 AL 99, EN LA MITAD DE LOS MAPAS DE SU NIVEL DONDE MEJOR LE VA"))
            // v1.300: con otros supuestos, si es firme o depende, y el tier con cada variante.
            val x = t.builds.getValue(primera(l))
            assertTrue(l.contains("CON OTROS SUPUESTOS"))
            listOf("Sola", "En pareja", "En grupo").forEachIndexed { i, que ->
                val linea = l.single { it.startsWith("$que: firme") || it.startsWith("$que: ≈ depende") }
                assertEquals(linea, x.firme(i), linea.startsWith("$que: firme"))
                t.variantes.forEach { v -> assertTrue("$linea: $v", linea.contains(v, ignoreCase = true)) }
            }
            assertTrue(l.any { it.startsWith("Sola: ") && it.contains(" h hasta el 99") })
            assertTrue(l.any { it.startsWith("En pareja: mejor con ") })
            assertTrue(l.any { it.startsWith("En grupo: los mejores grupos de 3, 4 y 5") && it.contains("más rápido") })
            assertTrue(l.any { it.startsWith("Mejor grupo de 5 con ella: ") && it.contains("esta") })
            nav.avanzado = Avanzado.BUILDS; esperar()
            capturar(act, "23-real-guia-tiers-detalle")
            nav.avanzado = null; esperar(300)
            // Las mejores combinaciones (v1.300; Angel: «entrégame las mejores combinaciones»): parejas y grupos de 3, 4 y 5.
            buscar(col) { v -> v is android.widget.TextView && v.text.toString() == "‹ Todas las builds" }?.performClick()
                ?: buscar(col) { v -> v.isClickable && v is android.view.ViewGroup && textos(v).firstOrNull() == "‹ Todas las builds" }!!.performClick()
            esperar()
            col = act.crearPanel(Avanzado.BUILDS).second
            buscar(col) { it.contentDescription == "Combos" }!!.performClick(); esperar()
            col = act.crearPanel(Avanzado.BUILDS).second
            l = textos(col)
            assertTrue(l.contains("PAREJAS") && l.contains("GRUPOS DE 3") && l.contains("GRUPOS DE 4") && l.contains("GRUPOS DE 5"))
            assertTrue("sin la lista de builds", l.none { it in nombres })
            val corto = { id: String -> Registro.datos.builds.first { it.id == id }.nombre.replace(Regex("\\s*\\([^()]*\\)\\s*$"), "").trim() }
            val mejorPareja = t.parejas.first()
            assertTrue(l.contains(mejorPareja.grupo.builds.joinToString(" + ") { corto(it) }))
            assertEquals(10 + 3 * 5, l.count { it.contains(" H HASTA EL 99 · ") })
            assertEquals(t.parejas.take(10).count { !it.firme } + t.grupos.values.sumOf { g -> g.take(5).count { !it.firme } },
                l.count { it.contains("≈ DEPENDE DE LOS SUPUESTOS") })
            nav.avanzado = Avanzado.BUILDS; esperar()
            capturar(act, "23-real-guia-combinaciones")
            nav.avanzado = null; esperar(300)
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            Preferencias.guardarBuild(ctx, "Prueba", null); Autopiloto.build = null
        }
    }

    /**
     * v1.295: «Builds que van juntas» con la app de verdad (Angel: «que se complementen para todo»). La principal (Espadachín) y Lumen
     * (Acólita) en el Grupo 1, y Vesper sin conectar: primero «calculando», después una build de su clase para cada una, sin contar a
     * Vesper; «Usar estas builds» pone la de la principal. v1.296 (Angel: «si selecciono la build de uno, en el otro personaje me aparezcan
     * las mejores para hacer su combinación»): con la build de la principal elegida, «Elegir build» de Lumen ordena las suyas por cómo van
     * con ella, con su tier; la tarjeta deja fija la que elegiste («La elegiste tú») aunque sea otra. Sola en su grupo, no sale.
     */
    @Test
    fun buildsQueVanJuntasDelGrupo() {
        limpiarCuentas()
        simularPrincipal()
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        listOf("Prueba", "Lumen", "Vesper").forEachIndexed { l, n -> Credenciales.guardarCuenta(ctx, l, Cuenta("${n.lowercase()}_pay", "x$l", n)) }
        Acompanantes.lista.add(Acompanante(0).apply { nombre = "Lumen"; claseId = 4; mapa = "pay_fild01"; paso = Paso.CAZANDO })
        // La principal sin build (Autopiloto.build queda de otras pruebas).
        Preferencias.guardarBuild(ctx, "Prueba", null); Autopiloto.build = null
        try {
            val (act, nav) = abrir()
            val c = act.controlador
            c.refrescarYa(); esperar()
            fun <T> hasta(leer: () -> T?, listo: (T) -> Boolean): T {
                var v = leer()!!
                repeat(240) { if (!listo(v)) { Thread.sleep(250); esperar(50); v = leer()!! } }
                assertTrue("no terminó de calcular", listo(v))
                return v
            }
            // Nadie más de su grupo sigue build: Lumen no tiene con qué combinar.
            val sola = c.buildsConSuGrupo("a0")!!
            assertEquals("", sola.con)
            assertEquals(listOf("Prueba", "Vesper"), sola.sinContar)

            var v = c.buildsQueVanJuntas(1)!!
            assertTrue("se calcula aparte", v.calculando)
            v = hasta({ c.buildsQueVanJuntas(1) }) { !it.calculando }
            assertEquals(listOf("Prueba", "Lumen"), v.filas.map { it.nombre })
            assertEquals(listOf("Vesper"), v.faltan)
            fun camino(id: String) = Registro.datos.builds.first { it.id == id }.camino
            assertTrue(v.filas[0].sugeridaId, "Swordman" in camino(v.filas[0].sugeridaId))
            assertTrue(v.filas[1].sugeridaId, "Acolyte" in camino(v.filas[1].sugeridaId))
            assertNull("Lumen no sigue ninguna", v.filas[1].ahora)
            assertTrue(v.filas[1].cambia)
            assertFalse(v.filas.any { it.fija })
            assertEquals("sin fijas es lo mejor para sus clases", "SSS", v.tier)
            assertNull(v.sinFijar)
            assertTrue(v.resumen, v.resumen.contains("de los mapas de su nivel"))

            nav.ir(Pestana.AJUSTES); esperar()
            assertEquals(emptyList<String>(), erroresDePantalla())

            val dicho = c.usarBuildsQueVanJuntas(1).orEmpty()
            assertTrue(dicho, dicho.startsWith("Prueba sigue «"))
            assertEquals(v.filas[0].sugeridaId, Preferencias.build(ctx, "Prueba"))

            // Con la build de la principal elegida, las de Lumen salen ordenadas por cómo van con ella.
            val conElla = hasta({ c.buildsConSuGrupo("a0") }) { !it.calculando }
            assertTrue(conElla.con, conElla.con.startsWith("Prueba ("))
            val acolito = roidle.nucleo.SeguirBuild.buildsPara(Registro.datos.builds, "Acolyte").map { it.id }.toSet()
            assertEquals(acolito, conElla.opciones.keys)
            val primera = conElla.opciones.entries.first { it.value.orden == 0 }
            assertEquals("SSS", primera.value.tier)
            assertEquals("La que mejor va con su grupo", primera.value.texto)
            assertEquals(conElla.opciones.size, conElla.opciones.values.map { it.orden }.toSet().size)
            assertTrue(conElla.opciones.values.all { it.tier in setOf("SSS", "SS", "S", "A", "B", "C", "D", "F") })

            // Otra build elegida a mano para la principal: la tarjeta la deja y elige la de Lumen para ir con ella.
            val otra = roidle.nucleo.SeguirBuild.buildsPara(Registro.datos.builds, "Swordman").first { it.id != v.filas[0].sugeridaId }
            c.elegirBuild("p", otra.id)
            v = hasta({ c.buildsQueVanJuntas(1) }) { !it.calculando && it.filas.firstOrNull()?.sugeridaId == otra.id }
            assertTrue(v.filas[0].fija)
            assertFalse(v.filas[0].cambia)
            assertTrue(v.filas[1].sugeridaId, "Acolyte" in camino(v.filas[1].sugeridaId))
            assertNotNull(v.tier)
            val ordenLumen = hasta({ c.buildsConSuGrupo("a0") }) { !it.calculando && it.con.contains(otra.paraClase(1).nombre) }
            assertEquals(v.filas[1].sugeridaId, ordenLumen.opciones.entries.first { it.value.orden == 0 }.key)
            nav.ir(Pestana.AJUSTES); esperar()
            assertEquals(emptyList<String>(), erroresDePantalla())

            // Sola en su grupo: no hay con quién juntarla.
            c.grupoDeCuenta(1, roidle.app.ui.TusGruposVista.SOLA); c.grupoDeCuenta(2, roidle.app.ui.TusGruposVista.SOLA)
            assertNull(c.buildsQueVanJuntas(1))
            assertNull(c.buildsConSuGrupo("p"))
        } finally {
            Acompanantes.lista.clear()
            limpiarCuentas()
        }
    }

    @Test
    fun copiarYPegarLasCuentas() {
        limpiarCuentas()
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val ahora = System.currentTimeMillis()
        val correo = "jugador.de.prueba@gmail.com"
        try {
            // Un perfil guardado con una cuenta que hoy no está en uso.
            Credenciales.guardar(ctx, Cuenta("tomas_san4513", "K7mPq2xRt9Lb", ""))
            Credenciales.guardarAcompanante(ctx, 0, Cuenta("noche_sol3307", "Np5Lq8Rt2Wx", "Selene"))
            assertNotNull(Credenciales.guardarPerfil(ctx, "Noche"))
            // Las cuentas de hoy, en los lugares 1, 2 (creada con la app) y 4. Otra creada sin personaje y un borrador.
            val creada = roidle.nucleo.CuentasNuevas.generar(kotlin.random.Random(5), true, ahora - 3_600_000L, correo)
                .let { CrearCuentaActivity.hecha(it, null, null, ahora - 3_000_000L) }.copy(conPersonaje = true)
            val sinPersonaje = roidle.nucleo.CuentasNuevas.generar(kotlin.random.Random(6), false, ahora - 1_800_000L, correo)
                .let { CrearCuentaActivity.hecha(it, null, null, ahora - 1_700_000L) }
            val borrador = roidle.nucleo.CuentasNuevas.generar(kotlin.random.Random(7), false, ahora - 60_000L, correo)
            Credenciales.guardarCuentasNuevas(ctx, listOf(creada, sinPersonaje, borrador))
            Credenciales.guardarAcompanante(ctx, 0, Cuenta(creada.usuario, creada.contrasena, ""))
            Credenciales.guardarAcompanante(ctx, 2, Cuenta("lucia_mor2231", "0042", "2"))

            val (act, _) = abrir()
            val ctl = act.controlador
            val cm = act.getSystemService(android.content.ClipboardManager::class.java)
            fun copiado() = cm.primaryClip!!.getItemAt(0).text.toString()
            fun sensible() = cm.primaryClip!!.description.extras?.getBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE) == true

            // Cada dato con un toque: la contraseña va marcada como sensible; el usuario, no.
            assertEquals("Copiada la contraseña de tomas_san4513.", ctl.copiarDato("K7mPq2xRt9Lb", "Copiada la contraseña de tomas_san4513.", sensible = true))
            assertEquals("K7mPq2xRt9Lb", copiado())
            assertTrue(sensible())
            ctl.copiarDato("tomas_san4513", "Copiado el usuario tomas_san4513.")
            assertEquals("tomas_san4513", copiado())
            assertFalse(sensible())

            // Cuántas y cuáles (el borrador no es una cuenta todavía; la primera del perfil es la de hoy).
            assertEquals("5 cuentas: 3 en la app y 2 sin usar", ctl.resumenDeCuentas())

            // Todas en lista: en orden, una por usuario, con los datos del registro de las creadas.
            assertEquals("Copiadas tus 5 cuentas en lista: pégalas en tus notas.", ctl.copiarCuentas(tabla = false))
            assertTrue(sensible())
            val lista = copiado()
            assertTrue(lista, lista.startsWith("RO Idle · 5 cuentas · copiadas el "))
            val bloques = lista.split("\n\n").drop(1)
            // Desde la v1.377, primero su personaje (si se sabe) y debajo dónde la usa la app.
            assertEquals(listOf("1. Cuenta 1 · Grupo 1", "2. ${creada.personaje}\nCuenta 2 · Grupo 1", "3. Cuenta 4 · Grupo 1", "4. Falta su personaje",
                "5. Selene\nEn el perfil «Noche»"), bloques.map { it.substringBefore("\nUsuario: ") })
            assertTrue(bloques[0], "Usuario: tomas_san4513\nContraseña: K7mPq2xRt9Lb\nPersonaje: (el primero de la cuenta)" in bloques[0])
            assertTrue(bloques[1], ("Usuario: ${creada.usuario}\nContraseña: ${creada.contrasena}\nPersonaje: ${creada.personaje}\nCorreo: $correo\n" +
                "Nombre: ${creada.nombre}\nTeléfono: ${creada.telefono}\nCreada con la app: ") in bloques[1])
            assertTrue(bloques[2], "Usuario: lucia_mor2231\nContraseña: 0042\nPersonaje: 2" in bloques[2])
            assertTrue(bloques[3], "Usuario: ${sinPersonaje.usuario}\nContraseña: ${sinPersonaje.contrasena}\nPersonaje: (todavía sin crear)" in bloques[3])
            assertTrue(bloques[4], "Usuario: noche_sol3307\nContraseña: Np5Lq8Rt2Wx\nPersonaje: Selene" in bloques[4])
            assertFalse(lista, borrador.usuario in lista)

            // En tabla: los títulos y una fila por cuenta, cada dato en su columna (lo que la hoja cambiaría, con apóstrofo).
            assertEquals("Copiadas tus 5 cuentas en tabla: pégalas en una hoja de cálculo (cada dato va en su columna).", ctl.copiarCuentas(tabla = true))
            assertTrue(sensible())
            val tabla = copiado().split('\n')
            assertEquals(roidle.nucleo.ListaDeCuentas.COLUMNAS.joinToString("\t"), tabla[0])
            assertEquals(6, tabla.size)
            assertEquals("lucia_mor2231\t'0042\t'2\t\t\tCuenta 4 · Grupo 1\t\t\t\t", tabla[3])

            // Lo copiado, de vuelta: la lista y la tabla dan las mismas cuentas.
            CuentasEnTexto.copiar(act, lista, sensible = true)
            val deLaLista = ctl.cuentasCopiadas()
            assertEquals(listOf("tomas_san4513", creada.usuario, "lucia_mor2231", sinPersonaje.usuario, "noche_sol3307"), deLaLista.map { it.usuario })
            assertEquals(CredencialVista("lucia_mor2231", "0042", "2"), deLaLista[2])
            assertEquals(CredencialVista(sinPersonaje.usuario, sinPersonaje.contrasena, ""), deLaLista[3])
            assertEquals(deLaLista, ctl.leerCuentas(tabla.joinToString("\n")))

            // Lo guardado de cada uno, para verlo y copiarlo en Cuentas.
            assertEquals(CredencialVista("tomas_san4513", "K7mPq2xRt9Lb", ""), ctl.credencialesDe("p"))
            assertEquals(CredencialVista("lucia_mor2231", "0042", "2"), ctl.credencialesDe("a2"))
            // Por su lugar (v1.292: Cuentas y grupos), también sin conectar.
            assertEquals(CredencialVista("lucia_mor2231", "0042", "2"), ctl.credencialesDe("l3"))
            assertNull(ctl.credencialesDe("a1"))
            assertNull(ctl.credencialesDe("l2"))
            assertNull(ctl.credencialesDe("x"))

            // «Agregar cuenta» › «Pegar»: pone, una tras otra, las de lo copiado que todavía no están en la app.
            CuentasEnTexto.copiar(act, "tomas_san4513:K7mPq2xRt9Lb\nnueva_uno1234:Abc12345\nnueva_dos5678:Xyz98765", sensible = true)
            assertNull(ctl.agregarCuenta())
            esperar(300)
            val dialogo = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()!!
            val todas = vistas(dialogo.window!!.decorView)
            val campos = todas.filterIsInstance<android.widget.EditText>()
            fun textos() = todas.filterIsInstance<android.widget.TextView>().filter { it !is android.widget.EditText && it.isShown }.map { it.text.toString() }
            assertEquals(3, campos.size)
            dialogo.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).performClick()
            assertEquals(listOf("nueva_uno1234", "Abc12345", ""), campos.map { it.text.toString() })
            assertTrue(textos().toString(), "Pegada la 1 de 2 de lo copiado: nueva_uno1234. Toca «Pegar» otra vez para la siguiente." in textos())
            dialogo.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).performClick()
            assertEquals(listOf("nueva_dos5678", "Xyz98765", ""), campos.map { it.text.toString() })
            dialogo.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick()
            esperar(300)
            // En el primer lugar libre (el 3) y en tu grupo.
            val agregada = Credenciales.cuenta(ctx, 2)
            assertEquals("nueva_dos5678" to "Xyz98765", agregada.usuario to agregada.contrasena)
            assertEquals(1, Preferencias.reparto(ctx).lugar(2))

            // Sin cuentas nuevas en lo copiado, lo dice.
            CuentasEnTexto.copiar(act, "hola, nos vemos mañana", sensible = false)
            assertNull(ctl.agregarCuenta())
            esperar(300)
            val otro = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()!!
            otro.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).performClick()
            val dice = vistas(otro.window!!.decorView).filterIsInstance<android.widget.TextView>().map { it.text.toString() }
            assertTrue(dice.toString(), dice.any { it.startsWith("No encontré en lo copiado una cuenta que no esté ya en la app") })
            otro.dismiss()
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            Credenciales.borrarPerfil(ctx, "Noche")
            limpiarCuentas()
        }
    }

    /**
     * Seguridad (v1.267), con la app de verdad. Lo que el juego dijo de las cuentas queda guardado (lo último primero, las últimas 20) y
     * se avisa en el teléfono una vez cada 6 h por cuenta y por tipo; sale en Ajustes › Seguridad y en el informe (sin contraseñas), y
     * «Borrar la lista» la vacía. La llave de GitHub: qué tipo es, qué puede y cuándo vence. Con una contraseña a la vista (una cuenta
     * abierta en Cuentas), el teléfono no deja capturar la pantalla; al cerrarla, sí.
     */
    @Test
    fun seguridadDeLasCuentas() {
        limpiarCuentas()
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        fun empezarDeCero() {
            ctx.getSharedPreferences("seguridad", android.content.Context.MODE_PRIVATE).edit().clear().commit()
            Seguridad.olvidar()
        }
        empezarDeCero()
        val ahora = 1_800_000_000_000L
        val cada = Seguridad.CADA
        fun alerta(t: roidle.nucleo.TipoDeAlerta, codigo: Int, cuando: Long, quien: String = "Selene", hasta: String = "") =
            Seguridad.anotar(ctx, roidle.nucleo.Evento.AlertaDeCuenta(t, codigo, hasta), quien, cuando)
        try {
            Credenciales.guardar(ctx, Cuenta("tomas_san4513", "K7mPq2xRt9Lb", "Selene"))

            // Otro entró con la cuenta: se avisa. Lo mismo enseguida, no (queda en la lista igual); a las 6 h, otra vez.
            val primero = alerta(roidle.nucleo.TipoDeAlerta.OTRO_LUGAR, 2, ahora)
            assertEquals("Alguien entró con Selene desde otro lugar", primero?.first)
            assertTrue(primero!!.second, "«Olvidé mi contraseña»" in primero.second)
            assertNull(alerta(roidle.nucleo.TipoDeAlerta.OTRO_LUGAR, 2, ahora + 60_000L))
            assertNotNull(alerta(roidle.nucleo.TipoDeAlerta.OTRO_LUGAR, 2, ahora + cada))
            // Otro tipo u otra cuenta, aparte.
            assertNotNull(alerta(roidle.nucleo.TipoDeAlerta.CONTRASENA, 1, ahora + cada + 1))
            assertNotNull(alerta(roidle.nucleo.TipoDeAlerta.SUSPENDIDA, 6, ahora + cada + 2, quien = "lu•••31", hasta = "2026-12-24 10:00:00"))
            // Queda guardada, también al volver a abrir la app.
            Seguridad.olvidar()
            val guardadas = Seguridad.alertas(ctx)
            assertEquals(listOf("SUSPENDIDA", "CONTRASENA", "OTRO_LUGAR", "OTRO_LUGAR", "OTRO_LUGAR"), guardadas.map { it.tipo.name })
            assertEquals("2026-12-24 10:00:00", guardadas[0].hasta)
            // El Registro no la anota por su cuenta (la anota el servicio, con quién es).
            val bitacora = Registro.bitacora(50)
            Registro.aplicar(roidle.nucleo.Evento.AlertaDeCuenta(roidle.nucleo.TipoDeAlerta.CONTRASENA, 1))
            assertEquals(bitacora, Registro.bitacora(50))

            simularPrincipal()
            Registro.nombrePersonaje = "Selene"
            val (act, nav) = abrir()
            val ctl = act.controlador
            ctl.refrescarYa()
            val s = ctl.vista.seguridad
            assertEquals(Credenciales.cifradas(ctx), s.cifradas)
            assertEquals(Seguridad.depurable(ctx), s.depurable)
            assertEquals(listOf("El juego suspendió la cuenta de lu•••31", "La contraseña de Selene ya no sirve", "Alguien entró con Selene desde otro lugar"),
                s.alertas.take(3).map { it.titulo })
            assertTrue(s.alertas[0].consejo, s.alertas[0].consejo.startsWith("Hasta el 2026-12-24 10:00:00. "))
            assertTrue(s.alertas.all { it.grave })
            assertNull(s.llave)
            // El informe lo dice en una línea, sin contraseñas.
            val informe = Registro.todo()
            val linea = informe.lines().first { it.startsWith("Seguridad: ") }
            assertTrue(linea, "5 alerta(s), la última: El juego suspendió la cuenta de lu•••31" in linea)
            assertTrue(linea, "sin llave de GitHub" in linea)
            assertFalse(informe, "K7mPq2xRt9Lb" in informe)

            // En Ajustes: la sección se arma sin errores. Con la contraseña de una cuenta a la vista, sin capturas; al cerrarla, con.
            nav.ir(Pestana.AJUSTES); esperar()
            assertEquals(emptyList<String>(), erroresDePantalla())
            fun bloqueadas() = (act.window.attributes.flags and android.view.WindowManager.LayoutParams.FLAG_SECURE) != 0
            assertFalse(bloqueadas())
            nav.cuentaAbierta = "l0"; esperar(600)
            assertTrue(bloqueadas())
            nav.cuentaAbierta = null; esperar(600)
            assertFalse(bloqueadas())
            // Dos a la vista: al cerrar una, la otra sigue tapada.
            roidle.app.ui.CapturasBloqueadas.sumar(act.window)
            roidle.app.ui.CapturasBloqueadas.sumar(act.window)
            roidle.app.ui.CapturasBloqueadas.restar(act.window)
            assertTrue(bloqueadas())
            roidle.app.ui.CapturasBloqueadas.restar(act.window)
            assertFalse(bloqueadas())

            // La llave de GitHub: una clásica puede cambiar todos tus repositorios (y con GitHub dice cuáles permisos tiene de más).
            val clasica = "ghp_" + "a1".repeat(18)
            Credenciales.guardarLlaveGitHub(ctx, clasica); Seguridad.olvidarLlave()
            ctl.refrescarYa()
            assertTrue(ctl.vista.seguridad.llave!!, ctl.vista.seguridad.llave!!.startsWith("Clásica: deja leer y cambiar todos tus repositorios."))
            assertTrue(ctl.vista.seguridad.llaveConAviso)
            Seguridad.llaveRevisada(ctx, clasica, "repo, read:org", null)
            ctl.refrescarYa()
            val conPermisos = ctl.vista.seguridad.llave!!
            assertTrue(conPermisos, conPermisos.startsWith("Clásica con «repo»:") && "read:org" !in conPermisos)
            // Una fine-grained: lo revisado era de la otra llave; hasta revisarla no se sabe cuándo vence. Con vencimiento, sin aviso.
            val fina = "github_pat_" + "b2".repeat(20)
            Credenciales.guardarLlaveGitHub(ctx, fina); Seguridad.olvidarLlave()
            ctl.refrescarYa()
            assertEquals("De un solo repositorio (fine-grained) · se revisa la próxima vez que busque versiones.", ctl.vista.seguridad.llave)
            Seguridad.llaveRevisada(ctx, fina, null, "2027-03-01 12:00:00 UTC")
            ctl.refrescarYa()
            assertEquals("De un solo repositorio (fine-grained) · vence el 2027-03-01.", ctl.vista.seguridad.llave)
            assertFalse(ctl.vista.seguridad.llaveConAviso)
            assertTrue(Registro.seguridad, "llave fine-grained (vence el 2027-03-01)" in Registro.seguridad)
            // Sin vencimiento: lo avisa.
            Seguridad.llaveRevisada(ctx, fina, null, null)
            ctl.refrescarYa()
            assertTrue(ctl.vista.seguridad.llaveConAviso)

            // «Borrar la lista»: vacía; lo mismo no vuelve a sonar antes de tiempo por eso.
            assertEquals("Lista borrada. Si el juego vuelve a avisar algo de tus cuentas, aparece aquí.", ctl.borrarAlertas())
            assertTrue(ctl.vista.seguridad.alertas.isEmpty())
            assertNull(alerta(roidle.nucleo.TipoDeAlerta.CONTRASENA, 1, ahora + cada + 100))
            // Las últimas 20.
            repeat(25) { alerta(roidle.nucleo.TipoDeAlerta.ADMINISTRADOR, 15, ahora + 2 * cada + it) }
            assertEquals(Seguridad.MAX, Seguridad.alertas(ctx).size)
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            Credenciales.guardarLlaveGitHub(ctx, "")
            empezarDeCero()
            limpiarCuentas()
        }
    }

    /**
     * Las cuentas no pasan a otro teléfono (v1.267). Desde Android 12, «allowBackup="false"» no frena el paso de los datos a un teléfono
     * nuevo: las cuentas, cifradas con una llave que no viaja, llegarían sin poder leerse y la app las guardaría sin cifrar desde ahí.
     */
    @Test
    fun lasCuentasNoPasanAOtroTelefono() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val excluidos = HashMap<String, MutableList<String>>()
        val x = ctx.resources.getXml(R.xml.reglas_de_copia)
        var seccion = ""
        while (x.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (x.eventType != org.xmlpull.v1.XmlPullParser.START_TAG) continue
            when (x.name) {
                "cloud-backup", "device-transfer" -> seccion = x.name
                "exclude" -> excluidos.getOrPut(seccion) { ArrayList() } += x.getAttributeValue(null, "domain") + ":" + x.getAttributeValue(null, "path")
            }
        }
        val esperados = listOf("sharedpref:cuenta.xml", "sharedpref:cuenta_simple.xml", "root:app_webview")
        assertEquals(esperados, excluidos["device-transfer"])
        assertEquals(esperados, excluidos["cloud-backup"])
        val manifiesto = java.io.File("src/main/AndroidManifest.xml").readText()
        assertTrue("android:dataExtractionRules=\"@xml/reglas_de_copia\"" in manifiesto)
        assertTrue("android:allowBackup=\"false\"" in manifiesto)
    }

    /** Cuentas › Actualizaciones (v1.204) sin la llave de GitHub: lo dice, no busca nada y la pide. */
    @Test
    fun actualizacionesSinLlave() {
        val (act, _) = abrir()
        val ctl = act.controlador
        val u = ctl.vista.actualizacion
        assertFalse(u.conLlave)
        assertTrue(u.sola)
        assertTrue(u.estado, "llave" in u.estado)
        assertEquals(null, u.nueva)
        assertEquals("No hay una versión nueva: toca «Buscar ahora».", ctl.instalarActualizacion())
        // Buscar sin llave abre el diálogo para ponerla.
        assertEquals(null, ctl.buscarActualizacion())
        esperar(300)
        val dialogo = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()
        assertNotNull(dialogo)
        assertTrue(dialogo!!.isShowing)
        dialogo.dismiss()
        assertNotNull(ctl.actualizarSola(false))
        assertFalse(Preferencias.actualizarSola(act))
        assertFalse(ctl.vista.actualizacion.sola)
        Preferencias.guardarActualizarSola(act, true)
        assertEquals(emptyList<String>(), erroresDePantalla())
    }

    /**
     * Lo que hace solo, elegido para cada uno (v1.281, Angel: «Aunque la principal esté en la app, necesito poder seleccionar entre cada uno que
     * haga automáticamente»): en la ficha de la principal, «Hace solo» con cada interruptor de Ajustes menos la Torre; apagar uno se guarda por
     * su nombre, se ve en su ficha y debajo del interruptor de Ajustes («Apagado en la ficha de Prueba»); encenderlo lo devuelve.
     */
    @Test
    fun loQueHaceSoloSeEligePorPersonaje() {
        simularPrincipal()
        val (act, nav) = abrir()
        val ctl = act.controlador
        try {
            ctl.refrescarYa()
            val p = ctl.vista.personajes.first()
            assertEquals(roidle.nucleo.LoQueHaceCadaUno.PARTES.map { it.clave }, p.haceSolo.map { it.clave })
            assertTrue(p.haceSolo.none { it.clave == "torre" })
            assertTrue(p.haceSolo.all { it.propio })
            nav.verPersonaje(p.clave, Seccion.SOLO); esperar(800)
            capturar(act, "21-real-hace-solo")

            val aviso = ctl.haceSoloDe(p.clave, "pracas", false)
            assertEquals("Prueba: no hace fila en las plazas; si ya está adentro, termina su tiempo. Los demás siguen igual.", aviso)
            assertEquals(setOf("pracas"), Preferencias.apagadasDe(act, "prueba"))
            assertFalse(Preferencias.haceSolo(act, "pracas", "Prueba"))
            assertTrue(Preferencias.haceSolo(act, "pracas", "Bruma"))
            ctl.refrescarYa()
            val v = ctl.vista
            assertFalse(v.personajes.first().haceSolo.first { it.clave == "pracas" }.propio)
            assertTrue(v.botApp.partes.first { it.clave == "pracas" }.ultimo.endsWith(" · Apagado en la ficha de Prueba"))
            assertFalse(" · Apagado en la ficha" in v.botApp.partes.first { it.clave == "armazem" }.ultimo)
            esperar(600)
            capturar(act, "21-real-hace-solo-apagado")

            // Lo de Ajustes manda: apagado ahí, encenderlo en su ficha no basta (y lo dice).
            ctl.parteAutomatica("album", false)
            ctl.refrescarYa()
            assertFalse(ctl.vista.personajes.first().haceSolo.first { it.clave == "album" }.general)
            assertTrue(ctl.haceSoloDe(p.clave, "album", true)!!.contains("En Ajustes › Lo que hace solo sigue apagado"))
            ctl.parteAutomatica("album", true)

            // La Torre no se elige por personaje; una clave que ya no está, tampoco.
            assertNull(ctl.haceSoloDe(p.clave, "torre", false))
            assertEquals("Ya no está en la lista: vuelve a abrir su ficha.", ctl.haceSoloDe("a9", "pase", false))

            assertEquals("Prueba vuelve a «Usar las plazas de EXP y Zeny».", ctl.haceSoloDe(p.clave, "pracas", true))
            assertEquals(emptySet<String>(), Preferencias.apagadasDe(act, "Prueba"))
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            roidle.nucleo.LoQueHaceCadaUno.PARTES.forEach { Preferencias.guardarDeCadaUno(act, "Prueba", it.clave, true) }
        }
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
        // Con una carta que pierde su bono desde +6 (v1.337), sola llega a +5; el tope se guarda si lo eliges, y +5 vuelve a «sin límite».
        val conCarta = Registro.mochila
        Registro.mochila = conCarta.map { if (it.indice == arma.indice) it.copy(cartas = listOf(4150)) else it }
        ctl.refrescarYa()
        fun forja() = ctl.vista.personajes.first().equipo.first { it.ranura == "Arma" }.forja!!
        assertEquals(5, forja().limite)
        assertTrue(forja().avisoCarta!!.startsWith("Desde +6, la "))
        ctl.cambiarLimite("p", arma, forja().tope)
        assertEquals(forja().tope, Preferencias.limiteRefino(act, "Prueba", 1101))
        ctl.cambiarLimite("p", arma, 5)
        assertEquals(null, Preferencias.limiteRefino(act, "Prueba", 1101))
        assertEquals(5, forja().limite)
        Registro.mochila = conCarta
        ctl.refrescarYa()
        assertEquals(null, forja().avisoCarta)
        // Las builds de su clase y «No seguir build» al final.
        val builds = ctl.builds("p")
        assertTrue(builds.size > 1)
        assertEquals(null, builds.last().id)
        // Buscar objetos y lo que le falta.
        assertTrue(ctl.buscarObjetos("Orid").any { it.id == 984 })
        ctl.faltantes()
        assertEquals(emptyList<String>(), erroresDePantalla())
    }

    /**
     * v1.369 (Angel: «en la ventana principal saber qué y qué hace cada grupo en específico, no solo lo de 1 grupo»): Inicio lleva una tarjeta por
     * grupo con lo que hace. La cuenta del autopiloto, la misión de su piloto; el otro grupo, que lleva Lumen, el pase de las dos (con cuánto lleva
     * cada una). Hasta la v1.368 solo salía lo del primero, y del otro, el mapa.
     */
    @Test
    fun inicioDiceLoQueHaceCadaGrupo() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        limpiarCuentas()
        simularPrincipal()
        // Prueba, sola en el Grupo 1; Vesper y Lumen (su líder) en el Grupo 2.
        listOf("Prueba", "Vesper", "Lumen").forEachIndexed { lugar, n -> Credenciales.guardarCuenta(ctx, lugar, roidle.nucleo.Cuenta(n.lowercase(), "secreta", n)) }
        Preferencias.guardarReparto(ctx, roidle.nucleo.TusGrupos.Reparto(listOf(1, 2, 2, 0, 0, 0)))
        Registro.misiones = roidle.nucleo.ListaDeMisiones(listOf(
            roidle.nucleo.Mision("contrato-lobo", "Contrato del tablero: Wolf", "", "tablero", "em-andamento", aceptada = true, lista = false,
                ejecutable = true, repetible = false, esperaSeg = 0, dificultad = "", npc = null,
                objetivos = listOf(roidle.nucleo.Objetivo("matar-1013", "Cazar 50 Wolf", 34, 50, "pay_fild08", "Bosque de Payon", null)),
                recompensas = listOf("4.500 z")),
        ), null, 2)
        Registro.piloto.agregar("contrato-lobo")
        Registro.pilotoMision = "contrato-lobo"
        Registro.pilotoTexto = "«Contrato del tablero: Wolf»: Cazar 50 Wolf 34/50 · Bosque de Payon"
        val pase = roidle.nucleo.EstadoDelPase(1, 50, 0, 1000,
            listOf(roidle.nucleo.MisionDelPase("v1", "x", 1002, 20, 5, false, true, false, true, "")), 0, null, null)
        fun cuenta(ranura: Int, nombre: String) = Acompanante(ranura).apply {
            this.nombre = nombre; mapa = "pay_fild01"; paso = Paso.CAZANDO; independiente = true; numeroDeGrupo = 2; this.pase = pase
        }
        val lumen = cuenta(1, "Lumen").apply {
            lideraGrupo = true; mapaDeSuObjetivo = "pay_fild01"; tipoDeSuObjetivo = "PASE"; mobDeSuObjetivo = 1002; objetivoDelGrupo = true
        }
        val vesper = cuenta(0, "Vesper").apply { sigueA = 1 }
        Acompanantes.lista.addAll(listOf(lumen, vesper))
        try {
            val (act, nav) = abrir()
            val ctl = act.controlador
            ctl.refrescarYa(); esperar()
            val v = ctl.vista
            fun clave(n: String) = v.personajes.first { it.nombre == n }.clave
            // Lo de cada una que lleva algo: la del autopiloto y la líder del otro grupo; la que la sigue, no (va en la tarjeta de su líder).
            assertEquals(setOf(clave("Prueba"), clave("Lumen")), v.ahoras.keys)
            assertEquals(v.ahora, v.ahoras[clave("Prueba")])
            assertEquals(FuenteCaza.MISION, v.ahoras.getValue(clave("Prueba")).fuente)
            val deLumen = v.ahoras.getValue(clave("Lumen"))
            assertEquals(FuenteCaza.PASE, deLumen.fuente)
            assertEquals("Poring", deLumen.titulo)
            assertEquals(listOf(5L to 20L, 5L to 20L), deLumen.objetivos.map { it.actual to it.total })
            assertTrue(deLumen.objetivos.toString(), deLumen.objetivos.any { it.texto.startsWith("Lumen: ") } && deLumen.objetivos.any { it.texto.startsWith("Vesper: ") })
            // Las tarjetas: cada una con lo suyo, y Vesper con su líder.
            val tarjetas = roidle.app.ui.unidadesDe(v)
            val deLaPrincipal = tarjetas.single { u -> u.personajes.any { it.nombre == "Prueba" } }
            assertEquals("Contrato del tablero: Wolf", deLaPrincipal.ahora?.titulo)
            val delGrupo2 = tarjetas.single { u -> u.personajes.any { it.nombre == "Lumen" } }
            assertEquals(setOf("Vesper", "Lumen"), delGrupo2.personajes.map { it.nombre }.toSet())
            assertFalse(delGrupo2.sola)
            assertEquals(deLumen, delGrupo2.ahora)
            capturar(act, "22-real-inicio-cada-grupo")
            nav.lente = Lente.MISIONES; esperar(600)
            capturar(act, "22-real-inicio-cada-grupo-misiones")
            // Con la líder parada, su tarjeta no dice lo que cazaba.
            lumen.paso = Paso.DETENIDO
            ctl.refrescarYa(); esperar()
            assertEquals(setOf(clave("Prueba")), ctl.vista.ahoras.keys)
            assertNull(roidle.app.ui.unidadesDe(ctl.vista).single { u -> u.personajes.any { it.nombre == "Vesper" } }.ahora)
            assertEquals(emptyList<String>(), erroresDePantalla())
        } finally {
            Acompanantes.lista.clear()
            limpiarCuentas()
        }
    }

    /**
     * v1.369 (Angel: «saber perfectamente si cayó un equipo o objeto raro o útil al personaje»): lo que recogen queda en los hallazgos, aparte de
     * las líneas de Actividad. La vista dice de quién es, qué se hizo con él y por qué; la pieza que se puso, «Lo lleva puesto»; los que no viste
     * van marcados en Inicio y en la pestaña, y al abrir la lista se dan por vistos.
     */
    @Test
    fun losHallazgosEnInicioYEnActividad() {
        simularPrincipal()
        Registro.mapaActual = "pay_fild01"
        val legendaria = listOf(roidle.nucleo.Runa(1, 300, 3))
        // Una carta que le falta, una pieza con runa Legendaria que guarda, una que vende, la que se puso (la Espada que lleva) y basura (no se anota).
        Registro.anotarHallazgo(4001, 1, emptyList(), "Prueba", "pay_fild01") { _, _ -> "falta en su álbum" }
        Registro.anotarHallazgo(2104, 1, legendaria, "Prueba", "pay_fild01") { _, _ -> "la tienda no la compra (runa Legendaria o 4 runas)" }
        Registro.anotarHallazgo(2301, 1, emptyList(), "Lumen", "prt_fild08") { _, _ -> null }
        Registro.anotarHallazgo(1101, 1, emptyList(), "Prueba", "pay_fild01") { _, _ -> null }
        Registro.anotarHallazgo(909, 30, emptyList(), "Prueba", "pay_fild01") { _, _ -> null }
        val (act, nav) = abrir()
        val ctl = act.controlador
        ctl.refrescarYa(); esperar()
        val hs = ctl.vista.hallazgos
        assertEquals(4, hs.size)
        fun de(id: Int) = ctl.vista.hallazgos.first { it.itemId == id }
        assertTrue(hs.all { it.nuevo && it.hoy })
        with(de(4001)) {
            assertEquals(roidle.app.ui.TipoHallazgo.CARTA, tipo)
            assertEquals(roidle.app.ui.DestinoHallazgo.LE_SIRVE, destino)
            assertEquals("Falta en su álbum", nota)
            assertEquals("Prueba", quien)
            assertEquals("Bosque de Payon", mapa)
            assertTrue(destacado)
        }
        with(de(2104)) {
            assertEquals(roidle.app.ui.TipoHallazgo.EQUIPO, tipo)
            assertEquals(roidle.app.ui.DestinoHallazgo.GUARDA, destino)
            assertEquals("Trae runa Legendaria", nota)
            assertEquals(listOf(3), runas.map { it.rareza })
            assertTrue(nombre, nombre.endsWith("[1]"))
            assertTrue(destacado)
        }
        with(de(2301)) {
            assertEquals(roidle.app.ui.DestinoHallazgo.VENDE, destino)
            assertEquals("Lumen", quien)
            assertFalse(destacado)
        }
        // La que recogió y lleva puesta: se la puso porque rendía más.
        with(de(1101)) {
            assertEquals(roidle.app.ui.DestinoHallazgo.PUESTO, destino)
            assertEquals("Rinde más que la que llevaba", nota)
            assertTrue(destacado)
        }
        capturar(act, "22-real-inicio-hallazgos")
        // Al abrir la lista se dan por vistos (y la marca queda guardada con ellos).
        nav.verHallazgos(); esperar()
        assertEquals(Pestana.ACTIVIDAD, nav.pestana)
        assertTrue(ctl.vista.hallazgos.none { it.nuevo })
        assertEquals(0, Registro.hallazgos.nuevos())
        capturar(act, "22-real-hallazgos")
        // Lo que cae después vuelve a ser nuevo.
        Thread.sleep(5)
        nav.ir(Pestana.GRUPO); esperar(600)
        Registro.anotarHallazgo(4002, 1, emptyList(), "Prueba", "pay_fild01") { _, _ -> "es para su arma" }
        ctl.refrescarYa(); esperar()
        assertEquals(listOf(4002), ctl.vista.hallazgos.filter { it.nuevo }.map { it.itemId })
        assertEquals(emptyList<String>(), erroresDePantalla())
    }
}
