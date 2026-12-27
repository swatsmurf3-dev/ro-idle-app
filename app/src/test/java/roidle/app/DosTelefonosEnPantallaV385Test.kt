package roidle.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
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
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowNetwork
import org.robolectric.shadows.ShadowNetworkCapabilities
import roidle.app.ui.EstadoNav
import roidle.app.ui.GrupoEditado
import roidle.app.ui.LocalQuieto
import roidle.app.ui.Pestana
import roidle.app.ui.QuienVista
import roidle.app.ui.RoApp
import roidle.app.ui.RoTheme
import roidle.caza.Plataforma
import roidle.nucleo.Cuenta
import roidle.nucleo.DecisionCompartida
import roidle.nucleo.EntreTelefonos
import roidle.nucleo.EstadoDeGrupo
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.Paso
import roidle.nucleo.Personaje
import roidle.nucleo.QueLeToca
import roidle.nucleo.TusGrupos
import roidle.nucleo.TusGrupos.OtroTelefono
import java.net.DatagramSocket
import java.net.Socket
import java.time.Duration

/**
 * v1.385 (Angel: «conectar un grupo en 2 teléfonos diferente», «poner un código en las dos app para que se sincronicen entre ellas»), con la app de verdad y sin
 * conectarla: el grupo se reparte en su hoja, el otro teléfono se une con el código, la tarjeta dice quién lo lleva y cómo va, y la contraseña no sale en el
 * registro. Y el wifi del celular, con que se encuentran.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w396dp-h1900dp-xhdpi")
class DosTelefonosEnPantallaV385Test {
    private val ctx get() = RuntimeEnvironment.getApplication()
    private var abierta: ActivityController<MainActivity>? = null

    private fun deCero() {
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

    private fun nodos(act: MainActivity, unidos: Boolean = true): List<SemanticsNode> {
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
    private fun suTexto(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString(" ") { it.text }
    private fun suDescripcion(n: SemanticsNode) = n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().joinToString(" ")
    private fun textos(act: MainActivity) = nodos(act, unidos = false).map { suTexto(it) }.filter { it.isNotEmpty() }
    private fun tocar(act: MainActivity, que: String) {
        val n = nodos(act).lastOrNull { it.config.contains(SemanticsActions.OnClick) && (suTexto(it) == que || suDescripcion(it) == que) }
            ?: error("No está «$que»: ${textos(act)}")
        n.config[SemanticsActions.OnClick].action!!.invoke(); esperar(700)
    }
    private fun apagado(act: MainActivity, boton: String) =
        nodos(act).last { it.config.contains(SemanticsActions.OnClick) && suTexto(it) == boton }.config.contains(SemanticsProperties.Disabled)
    private fun escribir(act: MainActivity, campo: String, texto: String) {
        nodos(act).last { it.config.contains(SemanticsActions.SetText) && suDescripcion(it) == campo }.config[SemanticsActions.SetText].action!!.invoke(AnnotatedString(texto))
        esperar(300)
    }

    /** Las cuatro cuentas, en los dos teléfonos: Arkan, Bruma, Lumen y Vesper. */
    private fun cuatro() = listOf("Arkan" to 7, "Bruma" to 8, "Lumen" to 11, "Vesper" to 24).forEachIndexed { i, (nombre, clase) ->
        Credenciales.guardarCuenta(ctx, i, Cuenta("cuenta$i", "x$i", nombre))
        Credenciales.anotarPersonajes(ctx) { it.conLista("cuenta$i", listOf(Personaje(100L + i, 0, nombre, clase, 70 + i, 40, 0, "prontera", 1, 1, 1, 1, 1, 1)), entera = true) }
    }

    private fun reparto() = Preferencias.reparto(ctx)
    private fun sinErrores() {
        assertEquals(emptyList<String>(), Registro.bitacora(400).lines().filter { "Pantalla:" in it })
        // La contraseña del grupo no va al registro (se comparte en los informes).
        assertFalse("la contraseña del grupo no va al registro", "482913" in Registro.bitacora(400))
    }

    private fun otro(nombre: String, lider: Boolean = false, clase: Int = 11) = MiembroDeGrupo(nombre, "pay_fild01", true, true, lider, false, clase = clase, nivel = 72)

    @Test
    fun unoLoReparteYSaleSuCodigo() {
        cuatro()
        val (act, nav) = abrir()
        val c = act.controlador
        // Desde la hoja: se enciende, sin nombre toma el de quien lo lleva, y se desmarcan las que juegan en el otro.
        nav.cuentas = true; nav.grupoAbierto = 1; esperar()
        assertFalse(textos(act).toString(), "Su código, para el otro teléfono" in textos(act))
        nodos(act, unidos = false).let { l -> l.drop(l.indexOfLast { suTexto(it) == "Parte del grupo en otro teléfono" }).first { it.config.contains(SemanticsActions.OnClick) } }
            .config[SemanticsActions.OnClick].action!!.invoke()
        esperar(500)
        assertTrue(textos(act).toString(), "Su código, para el otro teléfono" in textos(act))
        escribir(act, "Contraseña del grupo", "48#29 13")
        assertTrue("el # separa el nombre de la contraseña: en ella no va", "Los de Arkan#4829 13" in textos(act))
        escribir(act, "Contraseña del grupo", "482913")
        assertTrue(textos(act).toString(), "Los de Arkan#482913" in textos(act))
        escribir(act, "Nombre del grupo", "Los Pibes")
        assertTrue(textos(act).toString(), "Los Pibes#482913" in textos(act))
        nav.grupoAbierto = null; esperar(500)

        assertEquals("Guardé Los Pibes. En el otro teléfono, toca «Unirme con un código» y pon Los Pibes#482913. Lumen y Vesper no se conectan aquí: van en el otro teléfono. " +
            "En el juego se va a llamar «Los Pibes» al conectar.",
            c.guardarGrupo(1, GrupoEditado("Los Pibes", setOf(0, 1), 0, true, true, OtroTelefono.LLEVA, "482913")))
        assertEquals(listOf(1, 1, TusGrupos.APAGADA, TusGrupos.APAGADA), reparto().lugares.take(4))
        reparto().grupo(1).let { assertEquals(OtroTelefono.LLEVA, it.otroTelefono); assertEquals("Los Pibes#482913", it.codigo) }
        // Su tarjeta: el código y qué hacer con él.
        esperar(500)
        val tarjeta = textos(act).let { t -> t.drop(t.indexOf("En dos teléfonos")) }
        assertEquals(listOf("En dos teléfonos", "Lo lleva este", "Los Pibes#482913", "Copiar", "En el otro teléfono, en Cuentas y grupos, toca «Unirme con un código» y pon este."), tarjeta.take(5))
        tocar(act, "Copiar el código del grupo")
        assertEquals("Los Pibes#482913", CuentasEnTexto.copiado(act))
        assertEquals("Los Pibes#482913", c.codigoCopiado())
        // La misma contraseña y las mismas cuentas: nada que guardar. Con otra, el código cambia.
        assertEquals("Sin cambios en Los Pibes.", c.guardarGrupo(1, GrupoEditado("Los Pibes", setOf(0, 1), 0, true, true, OtroTelefono.LLEVA, "482913")))
        assertEquals("Guardé Los Pibes. En el otro teléfono, toca «Unirme con un código» y pon Los Pibes#555111.",
            c.guardarGrupo(1, GrupoEditado("Los Pibes", setOf(0, 1), 0, true, true, OtroTelefono.LLEVA, "555111")))
        // Sin cuentas aquí no se conecta ninguna.
        assertEquals("Deja al menos una cuenta encendida: si no, no se conecta ninguna.",
            c.guardarGrupo(1, GrupoEditado("Los Pibes", emptySet(), null, true, true, OtroTelefono.LLEVA, "555111")))
        // De vuelta en uno solo: las cuatro aquí.
        assertEquals("Guardé Los Pibes. Lo lleva Arkan: elige el mapa y las demás la siguen. Ya no va en dos teléfonos.",
            c.guardarGrupo(1, GrupoEditado("Los Pibes", setOf(0, 1, 2, 3), 0, true, true)))
        assertNull(reparto().grupo(1).codigo)
        assertEquals(listOf(1, 1, 1, 1), reparto().lugares.take(4))
        esperar(500)
        assertFalse("En dos teléfonos" in textos(act))
        sinErrores()
    }

    @Test
    fun elOtroSeUneConElCodigo() {
        cuatro()
        val (act, nav) = abrir()
        val c = act.controlador
        nav.cuentas = true; esperar()
        tocar(act, "Unirme con un código")
        assertTrue(nav.uniendome)
        assertTrue(textos(act).toString(), textos(act).containsAll(listOf("CÓDIGO DEL GRUPO", "LAS QUE JUEGAN EN ESTE TELÉFONO", "4 de 4", "Unirme al grupo")))
        // Sin código o con uno al que le falta algo, no hace nada.
        assertTrue(apagado(act, "Unirme al grupo"))
        escribir(act, "Código del grupo", "Los Pibes")
        assertTrue(textos(act).toString(), textos(act).any { it.startsWith("Le falta algo") })
        assertEquals("Ese no es el código de un grupo: es su nombre, un # y su contraseña, como lo muestra el otro teléfono.", c.unirseConCodigo("Los Pibes", setOf(2)))
        assertEquals("Marca al menos una cuenta para este teléfono.", c.unirseConCodigo("Los Pibes#482913", emptySet()))
        // Pegado de un chat, con más renglones: solo el código.
        CuentasEnTexto.copiar(act, "Pon este:\nLos Pibes#482913\ngracias", sensible = false)
        tocar(act, "Pegar")
        assertTrue(textos(act).toString(), "Es el grupo «Los Pibes»." in textos(act))
        nodos(act).filter { it.config.contains(SemanticsActions.OnClick) && (suTexto(it) + suDescripcion(it)).let { t -> "Arkan" in t || "Bruma" in t } }.takeLast(2)
            .forEach { it.config[SemanticsActions.OnClick].action!!.invoke(); esperar(300) }
        assertTrue(textos(act).toString(), "2 de 4" in textos(act))
        assertTrue(textos(act).toString(), textos(act).any { it.endsWith("Arkan, Bruma no se conectan aquí.") })
        assertFalse(apagado(act, "Unirme al grupo"))
        tocar(act, "Unirme al grupo")
        assertFalse(nav.uniendome)
        assertEquals(listOf(TusGrupos.APAGADA, TusGrupos.APAGADA, 1, 1), reparto().lugares.take(4))
        reparto().grupo(1).let { assertEquals(OtroTelefono.SE_UNE, it.otroTelefono); assertEquals("Los Pibes#482913", it.codigo) }
        assertEquals("Ya están unidas a «Los Pibes».", c.unirseConCodigo("los pibes#482913".replace("los pibes", "Los Pibes"), setOf(2, 3)))

        // Su tarjeta: lo lleva el otro; aquí nadie es el líder, y una va delante.
        val g = c.also { it.refrescarYa() }.vista.grupos!!
        assertEquals(listOf(false, false), g.cuentas.filter { it.grupo == 1 }.map { it.lider })
        assertEquals("Los Pibes · sigue al otro teléfono", g.cuentas.first { it.nombre == "Lumen" }.queHace)
        assertFalse(g.grupos.single().dosTelefonos!!.lleva)
        val tarjeta = textos(act).let { t -> t.drop(t.indexOf("En dos teléfonos")) }
        assertEquals(listOf("En dos teléfonos", "Lo lleva el otro", "Al conectar, las de aquí entran a ese grupo y siguen a su líder."), tarjeta.take(3))
        assertFalse("el código es para el otro: aquí ya está puesto", "Copiar" in tarjeta)
        // Su hoja: el nombre y las reglas son los de allá.
        nav.grupoAbierto = 1; esperar()
        val hoja = textos(act)
        assertTrue(hoja.toString(), hoja.containsAll(listOf("Se unió con el código del otro teléfono", "Poner otro código", "QUIÉN VA DELANTE AQUÍ")))
        assertFalse(hoja.toString(), "NOMBRE DEL GRUPO" in hoja || "SUS REGLAS" in hoja)
        tocar(act, "Guardar")
        assertEquals("guardar sin tocar nada no lo cambia", OtroTelefono.SE_UNE, reparto().grupo(1).otroTelefono)
        nav.grupoAbierto = 1; esperar(); tocar(act, "Poner otro código")
        assertTrue(nav.uniendome); assertNull(nav.grupoAbierto)
        nav.uniendome = false; esperar(400)
        // La que va delante se cambia en la hoja de la cuenta.
        nav.cuentaAbierta = "l3"; esperar()
        tocar(act, "Que vaya delante en Los Pibes")
        assertEquals(3, reparto().lider(1, listOf(0, 1, 2, 3)))
        sinErrores()
    }

    @Test
    fun conectadaDiceConQuienYComoVa() {
        cuatro()
        Preferencias.guardarReparto(ctx, reparto().conEdicion(1, "Los Pibes", listOf(0, 1), 0, true, true, listOf(0, 1, 2, 3), OtroTelefono.LLEVA, "482913"))
        val (act, nav) = abrir()
        val c = act.controlador
        nav.pestana = Pestana.AJUSTES
        Registro.activo = true; Registro.paso = Paso.CAZANDO; Registro.nombrePersonaje = "Arkan"; Registro.mapaActual = "pay_fild01"
        val alla = listOf(otro("Vesper", clase = 24), otro("Lumen"))
        Registro.grupo = EstadoDeGrupo(true, true, listOf(MiembroDeGrupo("Arkan", "pay_fild01", true, true, true, true), MiembroDeGrupo("Bruma", "pay_fild01", true, true, false, false)) + alla,
            1, 1, nombre = "Los Pibes")
        fun d() = c.also { it.refrescarYa() }.vista.grupos!!.grupos.first().dosTelefonos!!

        // Conectando, sin saber todavía nada del otro: el código.
        assertEquals(emptyList<QuienVista>(), d().alla); assertFalse(d().juntos)
        // Por turnos: quiénes están y qué falta para sincronizarse.
        ConOtroTelefono.ver(QueLeToca.TODO, "Arkan", alla, EntreTelefonos.Nota("Con Vesper y Lumen, del otro teléfono."), 1L)
        ConOtroTelefono.enlace = Sincronia.Vista(Sincronia.Estado.NO_APARECE, 1L)
        assertEquals(listOf(QuienVista("Vesper", "Pistolero · Nv 72", "crosshair"), QuienVista("Lumen", "Cazador · Nv 72", "target")), d().alla)
        assertEquals(listOf(false, true), d().notas.map { it.problema })
        esperar(500)
        assertTrue(textos(act).toString(), textos(act).containsAll(listOf("Por turnos", "Los Pibes#482913", "En el otro teléfono", "Con Vesper y Lumen, del otro teléfono.")))
        // Sincronizados: sin el código, que ya hizo lo suyo.
        ConOtroTelefono.enlace = Sincronia.Vista(Sincronia.Estado.JUNTOS, 2L)
        assertTrue(d().juntos); assertEquals(1, d().notas.size)
        esperar(500)
        assertTrue(textos(act).toString(), "Sincronizados" in textos(act))
        assertFalse(textos(act).toString(), "Los Pibes#482913" in textos(act))
        // En Inicio, con quién va y que la EXP es la de las de aquí.
        nav.pestana = Pestana.GRUPO; esperar(800)
        assertTrue(textos(act).toString(), "Con Vesper y Lumen, del otro teléfono." in textos(act))
        sinErrores()
    }

    @Test
    fun siLoLlevaElOtroInicioDiceLoQueEligio() {
        cuatro()
        Preferencias.guardarReparto(ctx, reparto().conEdicion(1, "Los Pibes", listOf(0, 1), 0, true, true, listOf(0, 1, 2, 3), OtroTelefono.SE_UNE, "482913"))
        val (act, _) = abrir()
        val c = act.controlador
        Registro.activo = true; Registro.paso = Paso.CAZANDO; Registro.nombrePersonaje = "Arkan"; Registro.mapaActual = "pay_fild01"
        val alla = listOf(otro("Lumen", lider = true), otro("Vesper", clase = 24))
        Registro.grupo = EstadoDeGrupo(true, false, alla + MiembroDeGrupo("Arkan", "pay_fild01", true, true, false, true), 1, 1, nombre = "Los Pibes")
        ConOtroTelefono.ver(QueLeToca.SEGUIR, "Lumen", alla, EntreTelefonos.Nota("Con Lumen y Vesper, del otro teléfono."), 1L)
        ConOtroTelefono.enlace = Sincronia.Vista(Sincronia.Estado.JUNTOS, 2L)
        ConOtroTelefono.contar(true, emptyList(), DecisionCompartida(texto = "busca equipo en Bosque de Payon", mapa = "pay_fild01"), setOf("Arkan", "Bruma"))
        val v = c.also { it.refrescarYa() }.vista
        assertEquals("Lumen", v.grupos!!.grupos.first().lider)
        assertEquals(roidle.app.ui.FuenteCaza.EQUIPO, v.ahora?.fuente)
        assertTrue(v.ahora.toString(), v.ahora!!.detalle.orEmpty().contains("Lumen"))
        assertEquals("la que lleva el grupo está en el otro teléfono", emptyList<String>(), v.grupos!!.cuentas.filter { it.lider }.map { it.nombre })
        sinErrores()
    }

    @Test
    fun conUnoRepartidoElOtroGrupoNoSeReparte() {
        cuatro()
        val r = reparto().conEdicion(1, "Los Pibes", listOf(0, 1), 0, true, true, listOf(0, 1, 2, 3), OtroTelefono.LLEVA, "482913").conLugar(2, 2).conLugar(3, 2)
        Preferencias.guardarReparto(ctx, r)
        val (act, nav) = abrir()
        nav.cuentas = true; nav.grupoAbierto = 2; esperar()
        val hoja = textos(act)
        assertTrue(hoja.toString(), "«Los Pibes» ya va en dos teléfonos: se puede con un grupo a la vez." in hoja)
        assertFalse(hoja.toString(), "Parte del grupo en otro teléfono" in hoja)
        tocar(act, "Guardar")
        assertEquals(OtroTelefono.LLEVA, reparto().grupo(1).otroTelefono); assertEquals(OtroTelefono.NO, reparto().grupo(2).otroTelefono)
        sinErrores()
    }

    // ── El wifi del celular ──────────────────────────────────────────────────────────────────

    private val redes get() = ctx.getSystemService(ConnectivityManager::class.java)
    private fun con(vararg por: Int) = ShadowNetworkCapabilities.newInstance().also { n -> por.forEach { shadowOf(n).addTransportType(it) } }

    @Test
    @Suppress("DEPRECATION")
    fun elWifiSeUsaAunqueElCelularSalgaPorLosDatos() {
        val red = RedDelWifi(ctx)
        val datos = redes.activeNetwork!!
        redes.allNetworks.filter { it != datos }.forEach { shadowOf(redes).removeNetwork(it) }
        shadowOf(redes).setNetworkCapabilities(datos, con(NetworkCapabilities.TRANSPORT_WIFI))
        assertNull("todo va ya por el wifi", red.wifiAparte())
        shadowOf(redes).setNetworkCapabilities(datos, con(NetworkCapabilities.TRANSPORT_CELLULAR))
        assertNull("no está en un wifi", red.wifiAparte())
        // Un wifi sin internet: el celular saca todo por los datos, y para hablar con el otro hay que decirle que por el wifi.
        val wifi = ShadowNetwork.newInstance(77)
        shadowOf(redes).addNetwork(wifi, null)
        shadowOf(redes).setNetworkCapabilities(wifi, con(NetworkCapabilities.TRANSPORT_WIFI))
        assertEquals(wifi, red.wifiAparte())
        DatagramSocket().use { red.preparar(it); assertTrue(shadowOf(wifi).isSocketBound(it)) }
        Socket().use { red.preparar(it); assertTrue(shadowOf(wifi).isSocketBound(it)) }
        shadowOf(redes).setNetworkCapabilities(wifi, con(NetworkCapabilities.TRANSPORT_WIFI, NetworkCapabilities.TRANSPORT_VPN))
        assertNull("una VPN no es el wifi de la casa", red.wifiAparte())
        // Y sin nada de eso, sus conexiones siguen como siempre.
        DatagramSocket().use { red.preparar(it); assertFalse(shadowOf(wifi).isSocketBound(it)) }
    }

    @Test
    fun mientrasBuscaPideQueLeDejenPasarLoDeTodos() {
        val red = RedDelWifi(ctx)
        val wifi = shadowOf(ctx.getSystemService(Context.WIFI_SERVICE) as WifiManager)
        val antes = wifi.activeLockCount
        red.buscando(false)
        red.buscando(true); red.buscando(true)
        assertEquals(antes + 1, wifi.activeLockCount)
        red.buscando(false)
        assertEquals("al encontrarlo lo suelta: gasta batería", antes, wifi.activeLockCount)
        red.buscando(false)
        assertNotNull("la app lo pone al abrirse", Plataforma.redLocal)
    }
}
