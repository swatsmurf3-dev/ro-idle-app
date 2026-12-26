package roidle.app

import android.os.Looper
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import roidle.app.ui.AManoVista
import roidle.app.ui.AccionAviso
import roidle.app.ui.EstadoNav
import roidle.app.ui.FilaMapa
import roidle.app.ui.FilaObjetoMapa
import roidle.app.ui.FuenteCaza
import roidle.app.ui.LocalQuieto
import roidle.app.ui.MetaMapa
import roidle.app.ui.ObjetoBuscable
import roidle.app.ui.Riesgo
import roidle.app.ui.RoApp
import roidle.app.ui.RoTheme
import roidle.app.ui.TipoObjeto
import roidle.nucleo.Atributos
import roidle.nucleo.Catalogo
import roidle.nucleo.EnMochila
import roidle.nucleo.MapaDelCatalogo
import roidle.nucleo.MonstruoDelMapa
import roidle.nucleo.Paso
import roidle.nucleo.PlanDeFarmeo
import java.time.Duration

/**
 * v1.332, la revisión de errores del área 16 (el registro y la pantalla): lo que dicen la tarjeta del personaje, la fila del equipo,
 * «Ahora» y Mapas, y lo que queda si la orden de viajar no llega a la caza.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w396dp-h812dp-xhdpi")
class LaPantallaV332Test {

    @Suppress("UNCHECKED_CAST")
    private fun parametros(): MutableMap<String, Long> =
        Registro::class.java.getDeclaredField("parametros").apply { isAccessible = true }.get(null) as MutableMap<String, Long>

    private fun ponerExpGanada(v: Double) = Registro::class.java.getDeclaredField("expGanada").apply { isAccessible = true }.setDouble(null, v)

    private var catalogoAntes: Catalogo? = null

    private fun limpiar() {
        Registro.activo = false
        Registro.paso = Paso.DETENIDO
        Registro.nombrePersonaje = ""
        Registro.clase = null
        Registro.mochila = emptyList()
        Registro.config = null
        Registro.atributos = null
        Registro.mapaActual = ""
        Registro.conectadoDesde = 0L
        ponerExpGanada(0.0)
        synchronized(Registro) { parametros().clear() }
        Registro.cambioDeClase.clear()
        Registro.objetoBuscado = null
        Registro.paseObjetivo = null
        Registro.objetivoDeCarta = false
        Registro.misiones = null
        Registro.piloto.limpiar()
        Registro.pilotoMision = null
        Registro.pilotoTexto = ""
        FarmeoDeEquipo.salida = null
        Autopiloto.mapaFijado = null
        Autopiloto.build = null
        Autopiloto.estadoMapa = null
        Autopiloto.calculadoEn = 0L
        Acompanantes.lista.clear()
    }

    private var abierta: ActivityController<MainActivity>? = null

    @Before fun antes() { catalogoAntes = Registro.catalogo; limpiar() }

    @After fun despues() {
        abierta?.let { runCatching { it.pause().stop().destroy() } }
        abierta = null
        shadowOf(Looper.getMainLooper()).idle()
        limpiar()
        Registro.catalogo = catalogoAntes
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

    /** Una Maga 40 cazando en el Bosque de Payon con el Báculo de Arco (MATQ +15 %, INT +3). */
    private fun simularPrincipal(conNivel: Boolean = true) {
        Registro.activo = true
        Registro.paso = Paso.CAZANDO
        Registro.nombrePersonaje = "Prueba"
        Registro.clase = 2
        Registro.mapaActual = "pay_fild01"
        if (conNivel) synchronized(Registro) {
            parametros().putAll(mapOf("HP" to 900L, "HP máximo" to 1000L, "SP" to 300L, "SP máximo" to 300L, "Nivel base" to 40L,
                "Nivel de clase" to 30L, "Zeny" to 10_000L))
        }
        Registro.mochila = listOf(EnMochila(1, 1610, 4, 1, 0x2L, 0), EnMochila(2, 501, 0, 50, 0L, 0))
    }

    private fun nombreDelMapa(id: String) = Registro.datos.mapas[id]!!.nombre

    @Test fun `la tarjeta de la que tiene build y puede cambiar de clase pide que la confirmes`() {
        simularPrincipal()
        val act = abrir()
        Autopiloto.build = Registro.datos.builds.first()
        Registro.cambioDeClase["prueba"] =
            "Ya puede ser Hechicero: confirma su build en BOT (el cambio de clase es definitivo y solo sigue la que elijas tú)."
        act.controlador.refrescarYa(); esperar()
        val aviso = act.controlador.vista.personajes.single().aviso
        // Antes: «Prueba no tiene build: elige una para que reparta sus puntos.», y tiene build.
        assertEquals("Prueba ya puede ser Hechicero: confirma su build en BOT (el cambio de clase es definitivo y solo sigue la que elijas tú).",
            aviso?.texto)
        assertEquals("Elegir build", aviso?.boton)
        assertEquals(AccionAviso.ELEGIR_BUILD, aviso?.accion)
    }

    @Test fun `la fila del arma dice sus bonos con los nombres del juego`() {
        simularPrincipal()
        val act = abrir()
        act.controlador.refrescarYa(); esperar()
        val arma = act.controlador.vista.personajes.single().equipo.single { it.ranura == "Arma" }
        assertEquals("Báculo de Arco", arma.nombre)
        // Antes: «MATK% +15 · INT +3» (la clave de los datos en mayúsculas).
        assertTrue(arma.datos.orEmpty(), arma.datos.orEmpty().endsWith("MATQ % +15 · INT +3"))
    }

    @Test fun `con un mapa fijado, «Ahora» dice ese mapa y no el de ahora`() {
        simularPrincipal()
        val act = abrir()
        Autopiloto.mapaFijado = "prt_fild08"
        act.controlador.refrescarYa(); esperar()
        val ahora = act.controlador.vista.ahora
        assertNotNull(ahora)
        ahora!!
        val fijado = nombreDelMapa("prt_fild08")
        // De camino al mapa que fijaste, todavía en el Bosque de Payon: antes decía «Se quedan en Bosque de Payon…».
        assertEquals(FuenteCaza.FIJADO, ahora.fuente)
        assertEquals(fijado.replaceFirstChar { it.uppercase() }, ahora.titulo)
        assertEquals("Se quedan en $fijado hasta que lo sueltes en Mapas, elijas otro o pongas todo en automático.", ahora.detalle)
        assertEquals(nombreDelMapa("pay_fild01"), ahora.mapa)
    }

    @Test fun `en la salida a farmear el equipo, Mapas no dice que cazan el monstruo del pase`() {
        simularPrincipal()
        val act = abrir()
        Registro.paseObjetivo = 1063
        FarmeoDeEquipo.salida = PlanDeFarmeo.Salida("pay_fild01", PlanDeFarmeo.Modo.SOLO, emptyList(), setOf("Prueba"), emptyMap(), emptyList(),
            100.0, roidle.nucleo.Riesgo.SEGURO, 1063)
        assertEquals("Se quedan mientras buscan las piezas de «Farmear el equipo».", act.controlador.ahoraMapa(null)?.siguiente)
        FarmeoDeEquipo.salida = null
        assertEquals("Se quedan mientras cazan el monstruo del pase.", act.controlador.ahoraMapa(null)?.siguiente)
    }

    @Test fun `si la orden de viajar no llega a la caza, el mapa fijado queda como estaba`() {
        simularPrincipal()
        val act = abrir()
        Registro.catalogo = Catalogo(emptyList(), 0, emptyList(), emptyMap(), null, null)
        val ctl = act.controlador
        val otro = FilaMapa("prt_fild08", nombreDelMapa("prt_fild08"), "980 k", 0.8, Riesgo.SEGURO, null, false)
        // «Cazar aquí» del buscador de objetos: antes quedaba fijado en el otro mapa, «buscando» la Jellopy, sin que nadie fuera.
        Autopiloto.mapaFijado = "pay_fild01"
        assertEquals("No está conectada.", ctl.cazarObjeto(null, ObjetoBuscable(909, "Jellopy", TipoObjeto.MATERIAL),
            FilaObjetoMapa("prt_fild08", nombreDelMapa("prt_fild08"), 1.0, Riesgo.SEGURO, "Poring")))
        assertEquals("pay_fild01", Autopiloto.mapaFijado)
        assertNull(Registro.objetoBuscado)
        // «Fijar» y «Ir a cazar» otro mapa: antes soltaban el que tenías (y lo que buscabas).
        Registro.objetoBuscado = 909
        assertEquals("No está conectada.", ctl.fijarMapa(null, otro))
        assertEquals("pay_fild01", Autopiloto.mapaFijado)
        assertEquals(909, Registro.objetoBuscado)
        assertEquals("No está conectada.", ctl.irACazar(null, otro))
        assertEquals("pay_fild01", Autopiloto.mapaFijado)
        assertEquals(909, Registro.objetoBuscado)
    }

    @Test fun `la cuenta que juegas a mano sin su nombre es la del lugar 2`() {
        simularPrincipal()
        val act = abrir()
        Preferencias.guardarAMano(act.almacenes, Preferencias.AMano("", setOf(0)))
        act.controlador.refrescarYa(); esperar()
        // La primera acompañante es la del lugar 2, como en tus grupos: antes, «Cuenta 1», como la principal.
        assertEquals(listOf(AManoVista("Cuenta 2", 0)), act.controlador.vista.aMano)
        Preferencias.guardarAMano(act.almacenes, Preferencias.AMano("", emptySet()))
    }

    @Test fun `«Ahora» suma la EXP de los que cazan con la principal y no la de las que juegan por su cuenta`() {
        simularPrincipal()
        val act = abrir()
        Registro.conectadoDesde = System.currentTimeMillis() - 3_600_000L
        ponerExpGanada(100_000.0)
        // Bea juega por su cuenta en otro mapa: lo que gana ella no es del grupo de la principal.
        Acompanantes.lista += Acompanante(0).apply {
            nombre = "Bea"; paso = Paso.CAZANDO; mapa = "prt_fild08"; independiente = true
            conectadoDesde = System.currentTimeMillis() - 3_600_000L; expGanada = 50_000.0
        }
        act.controlador.refrescarYa(); esperar()
        assertEquals("El grupo gana 100 k de EXP por hora aquí.", act.controlador.vista.ahora?.detalle)
    }

    @Test fun `lo que Mapas calcula para otra cuenta no cambia lo de la principal`() {
        // La principal sin sus números (no se calcula lo suyo) y Bea, que juega por su cuenta en el mismo mapa: Espadachina 30.
        simularPrincipal(conNivel = false)
        val act = abrir()
        Registro.catalogo = Catalogo(listOf(MapaDelCatalogo("pay_fild01", nombreDelMapa("pay_fild01"), "Payon", 0, 1, 20.0, 30,
            listOf(MonstruoDelMapa(1063, "Lunatic", emptyList())), 100.0, 80.0, false)), -20, (-20..20).map { 100 }, emptyMap(), 30, null)
        val bea = Acompanante(0).apply {
            nombre = "Bea"; paso = Paso.CAZANDO; botLigado = true; mapa = "pay_fild01"; independiente = true
            nivel = 30L; claseId = 1; hpMax = 1500L; atributos = Atributos(40, 30, 20, 1, 30, 1)
            mochila = listOf(EnMochila(1, 1101, 4, 1, 0x2L, 4))
        }
        Acompanantes.lista += bea
        val ctl = act.controlador
        assertNull("sin calcular nada, la principal no tiene zeny/h", ctl.ahoraMapa(null)?.cifras?.firstOrNull { it.second == "zeny/h" })
        ctl.mapas("a0", MetaMapa.ZENY)
        val hasta = System.currentTimeMillis() + 60_000
        while (ctl.mapas("a0", MetaMapa.ZENY).filas.none { it.id == "pay_fild01" } && System.currentTimeMillis() < hasta) {
            Thread.sleep(100); shadowOf(Looper.getMainLooper()).idle()
        }
        assertTrue("Mapas calculó el Bosque de Payon para Bea", ctl.mapas("a0", MetaMapa.ZENY).filas.any { it.id == "pay_fild01" })
        // Antes lo calculado para Bea se guardaba solo por mapa: «Ahora» de la principal mostraba el zeny/h de Bea (e «Ir a cazar» o «Fijar»
        // le ponían su modo de ataque).
        assertNull(ctl.ahoraMapa(null)?.cifras?.firstOrNull { it.second == "zeny/h" })
        assertFalse(ctl.ahoraMapa("a0")?.cifras.orEmpty().none { it.second == "zeny/h" })
    }
}
