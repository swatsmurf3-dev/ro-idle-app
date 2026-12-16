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
import roidle.app.ui.Avanzado
import roidle.app.ui.EstadoCreacion
import roidle.app.ui.NuevoPersonajeVista
import roidle.app.ui.EstadoNav
import roidle.app.ui.LocalQuieto
import roidle.app.ui.MetaMapa
import roidle.app.ui.Pestana
import roidle.app.ui.RoApp
import roidle.app.ui.RoTheme
import roidle.app.ui.FuenteCaza
import roidle.app.ui.PilotoMision
import roidle.app.ui.Seccion
import roidle.app.ui.SeccionGrupo
import roidle.app.ui.TipoObjetivo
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
        // Diez interruptores (v1.204; v1.207, el del armazém; v1.209, el de la Culinária; v1.222, el de la Torre; v1.223, el de farmear el
        // equipo): el mapa y las pociones van con el modo, ya no con un interruptor que era el mismo modo.
        assertEquals(listOf("equipo", "armazem", "culinaria", "album", "codex", "pracas", "torre", "pase", "cartas", "farmeo"), v.botApp.partes.map { it.clave })
        assertTrue(v.botApp.partes.all { it.explicacion.isNotBlank() })
        capturar(act, "20-real-conectar")
        assertEquals(emptyList<String>(), erroresDePantalla())
    }

    /**
     * Crear cuenta y personaje en la pantalla de inicio (v1.252), con la app de verdad y sin red: lo que «Crear personaje» revisa antes
     * de entrar a la cuenta (la cuenta y el nombre, con los textos del juego), que conectada no entra, y que «Crear cuenta» abre la
     * página del juego dentro de la app.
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

        assertNull(c.crearCuenta())
        assertEquals(CrearCuentaActivity::class.java.name, shadowOf(act).nextStartedActivity.component?.className)

        nav.crearPersonaje = true
        esperar()
        capturar(act, "20b-real-crear-personaje")
        assertEquals(emptyList<String>(), erroresDePantalla())

        // Conectada no entra a la cuenta: sacaría del juego a quien esté en ella.
        Registro.activo = true
        assertEquals("Desconecta primero: para crearlo, la app entra a la cuenta.", c.crearPersonaje("angel", "secreta", nuevo))
        assertEquals(EstadoCreacion.NADA, c.creacion.estado)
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
        assertEquals("Tablero", m.tipo)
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
        nav.seccionGrupo = SeccionGrupo.MISIONES; esperar(600)
        capturar(act, "21-real-grupo-misiones")
        nav.verPersonaje(p.clave, Seccion.MISIONES); esperar(600)
        capturar(act, "21-real-misiones")
        assertEquals(emptyList<String>(), erroresDePantalla())
    }

    /**
     * Mapas (v1.253): «Ahora» dice dónde cazan y por qué (el autopiloto, su modo, lo fijaste, buscando un objeto), «Fijar aquí» los deja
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
        SeccionGrupo.entries.forEach { s -> nav.seccionGrupo = s; esperar(500) }
        nav.seccionGrupo = SeccionGrupo.RESUMEN
        nav.verPersonaje(p.clave); esperar(600)
        assertEquals(Pestana.PERSONAJE, nav.pestana)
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
        // Apagar el pase con el farmeo de cartas encendido lo avisa (el grupo puede seguir cazando un solo monstruo).
        ctl.parteAutomatica("cartas", true)
        assertTrue(ctl.parteAutomatica("pase", false)!!.contains("cartas"))
        // «Todo automático»: el modo en Automático y todo encendido; apagado, «Me pregunta» y todo apagado.
        ctl.todoAutomatico(true)
        assertTrue(ctl.vista.botApp.todo)
        assertEquals(Autopiloto.Modo.AUTO, Autopiloto.modo)
        // Menos «Farmear el equipo» (v1.223): apagado de fábrica y aparte (cuesta EXP). Se enciende solo, con sus opciones.
        assertFalse(parte("farmeo"))
        assertFalse(Preferencias.farmearEquipo(act))
        // v1.226: sus opciones se ven también apagado (para elegirlas viendo la vista previa) y debajo va lo que dejó la última salida.
        assertTrue(ctl.vista.botApp.partes.first { it.clave == "farmeo" }.opcionesApagado)
        FarmeoDeEquipo.ultimoInforme = "Monte Mjolnir (60 min en el mapa): no cayó ninguna de las piezas que buscaba · EXP del grupo: +1,20 M."
        assertNotNull(ctl.parteAutomatica("farmeo", true))
        assertTrue(Preferencias.farmearEquipo(act) && parte("farmeo"))
        ctl.vista.botApp.partes.first { it.clave == "farmeo" }.detalle.let { assertTrue(it, it.contains("Última salida: Monte Mjolnir (60 min en el mapa)")) }
        FarmeoDeEquipo.ultimoInforme = ""
        assertEquals(listOf(0, 1), ctl.vista.botApp.partes.first { it.clave == "farmeo" }.opciones.map { it.elegida }) // en grupo · 1 h
        assertTrue(ctl.opcionAutomatica("farmeo", 0, 1)!!.contains("Sacerdote"))
        assertTrue(Preferencias.farmeoSolo(act))
        ctl.opcionAutomatica("farmeo", 1, 2)
        assertEquals(120, Preferencias.farmeoMinutos(act))
        assertEquals(listOf(1, 2), ctl.vista.botApp.partes.first { it.clave == "farmeo" }.opciones.map { it.elegida })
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
     * Bot (v1.254): cada interruptor dice lo último que hizo y de quién (aunque la línea ya se fue de las 400 del registro); lo que espera
     * tu «Hazlo» sale en Bot según el modo; «Ahora no» lo esconde 1 h; «Hazlo» sin el servicio lo dice; y la tarjeta del modo dice dónde
     * cazan y qué hará el autopiloto con el mapa.
     */
    @Test
    fun botLoUltimoYLoQuePropone() {
        // De qué interruptor es cada línea, de quién y sin su prefijo.
        assertEquals(Triple("culinaria", "Bruma", "Como Ensalada de Fuerza."), Registro.automatismoDe("[Bruma] Culinária: como Ensalada de Fuerza."))
        assertEquals(Triple("armazem", "Lumen", "Voy a la Kafra de Prontera."), Registro.automatismoDe("Armazém [Lumen]: voy a la Kafra de Prontera."))
        assertEquals(Triple("pracas", null, "Praça de EXP: adentro (prt_fild08)."), Registro.automatismoDe("Praça de EXP: adentro (prt_fild08)."))
        assertEquals(Triple("torre", null, "Es la subida gratis de hoy."), Registro.automatismoDe("Torre sem Fim: es la subida gratis de hoy."))
        assertEquals(Triple("equipo", "Prueba", "Voy a refinar Espada +4."), Registro.automatismoDe("Forja [Prueba]: voy a refinar Espada +4."))
        assertEquals(Triple("equipo", null, "Encajé Carta Poring en Espada."), Registro.automatismoDe("Cartas: encajé Carta Poring en Espada."))
        assertEquals(Triple("cartas", "Vesper", "Farmeo Carta Poring de Poring."), Registro.automatismoDe("[Vesper] Cartas: farmeo Carta Poring de Poring."))
        assertEquals(Triple("farmeo", "Bruma", "Salgo a Monte Mjolnir."), Registro.automatismoDe("[Bruma] Equipo: salgo a Monte Mjolnir."))
        assertEquals("codex", Registro.automatismoDe("Codex: subo FUE a Nv 3.")?.first)
        assertEquals("pase", Registro.automatismoDe("Pase: hago las misiones de cazar del pase de batalla con el grupo.")?.first)
        assertEquals("album", Registro.automatismoDe("[Lumen] Álbum de Cartas: registré Carta Poring.")?.first)
        // Lo que no es de ningún interruptor (el diagnóstico del pase, el botín del Codex, el autopiloto) no cuenta.
        listOf("Pase canal: ensayo voluntario con Bruma", "Pase verificación [Bruma]: nada", "Codex del servidor: botín de 3 monstruos.",
            "Autopiloto: no pude calcular.", "[Bruma] Su bot avisa: sin flechas.", "Culinária:").forEach { assertNull(it, Registro.automatismoDe(it)) }

        simularPrincipal()
        Registro.mapaActual = "pay_fild01"
        val (act, nav) = abrir()
        val ctl = act.controlador
        fun ultimo(clave: String) = ctl.vista.botApp.partes.first { it.clave == clave }.ultimo
        ctl.parteAutomatica("codex", true)
        ctl.parteAutomatica("culinaria", true)
        ctl.parteAutomatica("album", true)
        assertEquals("Encendido · todavía nada en esta sesión", ultimo("codex"))
        Registro.anotar("[Bruma] Culinária: como Ensalada de Fuerza.")
        Registro.anotar("Álbum de Cartas: registré Carta Poring.")
        // 450 líneas más: la de la Culinária se va del registro, pero el interruptor la sigue diciendo.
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
        assertEquals("Caza en Bosque de Payon. Conviene Campo de Prontera: espera tu OK aquí abajo.", ctl.vista.botApp.estadoMapa)
        // En Mapas se sigue diciendo dónde está la propuesta.
        assertEquals("Conviene Campo de Prontera: el autopiloto espera tu OK en Bot.", ctl.ahoraMapa(null)?.siguiente)
        nav.ir(Pestana.BOT); esperar()
        capturar(act, "24-real-bot-propuestas")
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
        // Bot del juego: la otra parte se elige y se ve sin errores.
        nav.seccionBot = 1; esperar()
        assertEquals(emptyList<String>(), erroresDePantalla())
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
