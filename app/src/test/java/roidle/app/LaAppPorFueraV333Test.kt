package roidle.app

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.buffer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import roidle.app.ui.CreacionVista
import roidle.app.ui.EstadoCreacion
import roidle.app.ui.EstadoNav
import roidle.app.ui.LocalQuieto
import roidle.app.ui.RoApp
import roidle.app.ui.RoTheme
import roidle.nucleo.Cuenta
import roidle.nucleo.EstadoMisionesV2
import roidle.nucleo.LectorDeMisiones
import roidle.nucleo.NuevoPersonaje
import roidle.nucleo.Paso
import java.io.File
import java.time.Duration
import java.util.concurrent.atomic.AtomicInteger

/**
 * v1.333, la revisión de errores del área 17 (la app por fuera): la actualización y la página de crear cuenta, los nombres del juego en la
 * Guía de builds, en la ficha de cada acompañante y en las misiones, y lo que el registro dice de tus cuentas.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w396dp-h812dp-xhdpi")
class LaAppPorFueraV333Test {

    private val ctx get() = RuntimeEnvironment.getApplication()
    private var abierta: ActivityController<MainActivity>? = null

    private fun limpiar() {
        Registro.activo = false
        Registro.paso = Paso.DETENIDO
        Registro.nombrePersonaje = ""
        Registro.clase = null
        Registro.misiones = null
        Acompanantes.lista.clear()
    }

    private fun limpiarCuentas() {
        (0 until roidle.nucleo.TusGrupos.CUENTAS).forEach { Credenciales.borrarCuenta(ctx, it) }
        Credenciales.guardarCuentasNuevas(ctx, emptyList())
        Credenciales.guardarCuentaNuevaActual(ctx, 0L)
        Preferencias.guardarReparto(ctx, roidle.nucleo.TusGrupos.Reparto())
    }

    @Before fun antes() { limpiar() }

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

    private fun textos(v: View): List<String> = when (v) {
        is TextView -> listOf(v.text.toString())
        is ViewGroup -> (0 until v.childCount).flatMap { textos(v.getChildAt(it)) }
        else -> emptyList()
    }

    private fun poner(act: MainActivity, campo: String, valor: Any?) =
        MainActivity::class.java.getDeclaredField(campo).apply { isAccessible = true }.set(act, valor)

    @Test fun `mientras creas una cuenta en la página del juego, la app no se instala sola encima`() {
        val base = Actualizador.pantallasVisibles
        abrir()
        assertEquals(base + 1, Actualizador.pantallasVisibles)
        val pagina = Robolectric.buildActivity(CrearCuentaActivity::class.java, Intent(ctx, CrearCuentaActivity::class.java)).setup()
        abierta!!.pause().stop()
        // La principal se detuvo y la página está a la vista: antes no se contaba (0 pantallas) y se instalaba la versión nueva ya bajada.
        assertEquals(base + 1, Actualizador.pantallasVisibles)
        pagina.pause().stop().destroy()
        assertEquals(base, Actualizador.pantallasVisibles)
        abierta!!.destroy(); abierta = null
    }

    @Test fun `la guía de builds dice las clases y los puntos de habilidad como el juego`() {
        val act = abrir()
        val lista = textos(act.crearPanel(Avanzado.BUILDS).second)
        // Antes: «NOVICE › SWORDMAN › KNIGHT · …», las claves de los datos.
        assertTrue(lista.joinToString("\n"), lista.any { it.startsWith("PRINCIPIANTE › ESPADACHÍN › CABALLERO") })
        assertTrue(lista.none { "NOVICE" in it || "SWORDMAN" in it })
        // Una abierta, con su parte trascendida: «PRINCIPIANTE T. › ESPADACHÍN T. › LORD CABALLERO» (antes, «NOVICE_HIGH › …»).
        val b = Registro.datos.builds.first { it.trascendida != null && it.camino.lastOrNull() == "Knight" &&
            (it.calculada || roidle.nucleo.BuildsClases.puntos(it.id) != null) }
        poner(act, "buildAbierta", b.id); poner(act, "verTrascendida", true)
        val abiertaTxt = textos(act.crearPanel(Avanzado.BUILDS).second)
        assertTrue(abiertaTxt.joinToString("\n"), abiertaTxt.any { it == "PRINCIPIANTE T. › ESPADACHÍN T. › LORD CABALLERO" })
        assertTrue(abiertaTxt.joinToString("\n"), abiertaTxt.any { it.endsWith("PUNTOS DE HABILIDAD") })
        assertTrue(abiertaTxt.none { "_HIGH" in it || "PUNTOS JOB" in it })
    }

    @Test fun `la ficha de la acompañante dice su postura y su modo de ataque como el juego`() {
        val act = abrir()
        Acompanantes.lista += Acompanante(0).apply {
            nombre = "Bea"
            config = JSONObject().put("postura", JSONObject().put("tipo", "ranged-buff-ataque")).put("modoDeAtaque", "skills-e-basico")
        }
        val lista = textos(act.crearPanel(Avanzado.GRUPO).second)
        // Antes: «Postura: ranged-buff-ataque · Ataque: skills-e-basico».
        assertTrue(lista.joinToString("\n"), lista.any { it.startsWith("Postura: Apoyo y ataque · Ataque: Habilidades y ataque básico\n") })
    }

    @Test fun `las misiones sin cupo lo dicen como el juego`() {
        val act = abrir()
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[],"execucao":{"maximo":3,"aceitas":["quadro-1","quadro-2","quadro-3"]}}""")
        e.aplicar("""{"v":1,"tipo":"quadro","faixa":"26-40","vagas":{"usadas":3,"max":3},"missoes":[
            {"id":4,"estado":"oferecida","acao":"aceitar","alvoNome":"Rocker","mobId":1052,"total":20}]}""")
        val l = LectorDeMisiones.leer(e.comoLista())!!
        val contrato = l.misiones.first { it.id == "quadro-4" }
        Registro.misiones = l.copy(misiones = l.misiones + contrato.copy(id = "album-1", nombre = "Página rasgada", tipo = "album"))
        poner(act, "grupoMisiones", 1)
        val lista = textos(act.crearPanel(Avanzado.MISIONES).second)
        // Antes: «SIN VAGA…» y «ÁLBUM DE MEMORIAS · SIN VAGA», en portugués.
        assertTrue(lista.joinToString("\n"), lista.any { it == "SIN CUPO: ENTREGA O ABANDONA OTRA DE SU TIPO PARA ACEPTARLA" })
        assertTrue(lista.joinToString("\n"), lista.any { it == "ÁLBUM DE MEMORIAS · NO OCUPA CUPO" })
        assertTrue(lista.none { "VAGA" in it })
    }

    @Suppress("UNCHECKED_CAST")
    private fun mapasFijadosDeLaCaza() =
        Caza::class.java.getDeclaredField("mapasFijados").apply { isAccessible = true }.get(null) as MutableMap<Int, String>

    @Test fun `soltar el mapa de una acompañante sin que llegue la orden no borra el que fijaste`() {
        val act = abrir()
        // La app conectada y la caza ya cerrada (se está deteniendo): la orden no llega.
        Registro.activo = true
        Acompanantes.lista += Acompanante(0).apply {
            nombre = "Bea"; paso = Paso.CAZANDO; independiente = true; mapaFijado = "prt_fild08"
        }
        Credenciales.guardarMapaFijado(ctx, 0, "prt_fild08")
        mapasFijadosDeLaCaza()[0] = "prt_fild08"
        try {
            assertEquals("No está conectado.", act.controlador.soltarMapa("a0"))
            // Antes se borraba lo guardado igual: al conectar ya no iba al Campo de Prontera.
            assertEquals("prt_fild08", Credenciales.mapaFijado(ctx, 0))
            assertEquals("prt_fild08", Caza.mapaFijadoDe(0))
        } finally {
            Credenciales.guardarMapaFijado(ctx, 0, null)
            mapasFijadosDeLaCaza().clear()
        }
    }

    /** GitHub, sin red: una versión nueva cuyo APK se corta a la mitad (llegan 5 bytes de 10). Cuenta las bajadas. */
    private fun githubQueSeCorta(bajadas: AtomicInteger): OkHttpClient = OkHttpClient.Builder().addInterceptor { cadena ->
        val pedido = cadena.request()
        val r = Response.Builder().request(pedido).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        if ("/releases/assets/" in pedido.url.toString()) {
            bajadas.incrementAndGet()
            val fuente = object : okio.ForwardingSource(okio.Buffer().write(ByteArray(5))) {
                var leidas = 0
                override fun read(sink: okio.Buffer, byteCount: Long): Long {
                    if (leidas++ > 0) throw java.io.IOException("se cortó")
                    return super.read(sink, byteCount)
                }
            }
            r.body(fuente.buffer().asResponseBody("application/octet-stream".toMediaType(), 10)).build()
        } else r.body(("""[{"tag_name":"v999999","draft":false,"prerelease":false,"assets":[""" +
            """{"id":7,"name":"ro-idle-v999999.apk","size":10,"state":"uploaded"}]}]""").toResponseBody("application/json".toMediaType())).build()
    }.build()

    private fun esperarAlActualizador() {
        val hasta = System.currentTimeMillis() + 20_000
        while (Actualizador.ocupada && System.currentTimeMillis() < hasta) Thread.sleep(20)
        assertFalse("el actualizador terminó", Actualizador.ocupada)
    }

    @Test fun `la versión nueva que no se termina de bajar espera cada vez el doble y no deja lo bajado a medias`() {
        val antes = Actualizador.red
        val bajadas = AtomicInteger()
        Actualizador.red = githubQueSeCorta(bajadas)
        try {
            Actualizador.guardarLlave(ctx, "llave-de-prueba")
            esperarAlActualizador()
            assertEquals(1, bajadas.get())
            assertTrue(Actualizador.estado, Actualizador.estado.endsWith("vuelvo a probar en 30 min."))
            // Antes quedaba el .parcial hasta la próxima.
            val carpeta = File(ctx.cacheDir, "actualizacion")
            assertTrue(carpeta.listFiles().orEmpty().joinToString { it.name }, carpeta.listFiles().orEmpty().none { it.name.endsWith(".parcial") })
            Actualizador.buscar(ctx, aMano = true)
            esperarAlActualizador()
            assertEquals(2, bajadas.get())
            // Antes, 30 min otra vez: los fallos seguidos volvían a cero al llegar la lista, antes de bajar.
            assertTrue(Actualizador.estado, Actualizador.estado.endsWith("vuelvo a probar en 60 min."))
        } finally {
            Actualizador.red = antes
            Actualizador.guardarLlave(ctx, "")
            // Como al abrir la app: lo demás de las pruebas no ve nada de esta.
            for ((campo, valor) in listOf("nueva" to null, "estado" to "", "fallosSeguidos" to 0, "buscadoEn" to 0L, "hayLlave" to null))
                Actualizador::class.java.getDeclaredField(campo).apply { isAccessible = true }.set(null, valor)
        }
    }

    /** El personaje se crea sin red: lo que diría el juego se manda con [avisarCreacion]. */
    private var avisarCreacion: ((CreacionVista) -> Unit)? = null
    private fun crearSinRed(): (String, String, NuevoPersonaje, (CreacionVista) -> Unit) -> (() -> Unit) =
        { _, _, _, alCambiar -> avisarCreacion = alCambiar; val cancelar: () -> Unit = {}; cancelar }
    private fun flujoSinRed() = FlujoDeCuentaNueva(ctx, Handler(Looper.getMainLooper()), conectar = { null }, abrirPagina = {})

    @Test fun `el registro de «Crear cuenta» tapa el usuario de las otras cuentas`() {
        limpiarCuentas()
        // La del lugar 0 sin el nombre de su personaje: en la pantalla se la nombra por su usuario.
        Credenciales.guardarCuenta(ctx, 0, Cuenta("juan_ro", "clave1", ""))
        val antes = FlujoDeCuentaNueva.crearEnElJuego
        FlujoDeCuentaNueva.crearEnElJuego = crearSinRed()
        try {
            val ahora = System.currentTimeMillis()
            val nueva = roidle.nucleo.CuentasNuevas.generar(kotlin.random.Random(4), true, ahora - 120_000L)
                .let { CrearCuentaActivity.hecha(it, null, null, ahora - 30_000L) }
            Credenciales.cambiarCuentaNueva(ctx, nueva)
            Credenciales.guardarCuentaNuevaActual(ctx, nueva.generada)
            flujoSinRed().alVolver()
            esperar(100)
            avisarCreacion!!(CreacionVista(EstadoCreacion.LISTO, nombre = "Nueva"))
            esperar(100)
            val linea = Registro.lineasCon("ya tiene a", 1).single()
            // Antes: «… en Grupo 1 con juan_ro…», en el registro que se pega en el chat.
            assertFalse(linea, "juan_ro" in linea)
            assertTrue(linea, roidle.nucleo.Tapar.usuario("juan_ro") in linea)
        } finally {
            FlujoDeCuentaNueva.crearEnElJuego = antes
            limpiarCuentas()
        }
    }
}
