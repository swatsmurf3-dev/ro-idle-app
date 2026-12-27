package roidle.app.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration

/**
 * Las capturas de verificación del rediseño (v1.201): cada pantalla con los datos de ejemplo del paquete de diseño, para compararla
 * con sus capturas (`capturas/01…15`). Se guardan en `app/build/capturas/`. Correr con `gradle :app:testDebugUnitTest --tests '*CapturasTest*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w396dp-h812dp-xhdpi")
class CapturasTest {

    private var abierta: ActivityController<ComponentActivity>? = null

    /**
     * Cierra la pantalla y deja pasar sus cuadros antes de la captura siguiente (v1.369), como `AppRealTest`: si al terminar queda un cuadro de
     * Compose pedido (lo pide también lo que un controlador de una prueba anterior termina de calcular en su hilo), Robolectric lo descarta con
     * la cola y las animaciones de las pruebas siguientes no avanzan: lo que entra con [Entrada] se queda transparente y la captura sale vacía,
     * con la prueba en verde. Pasó una vez con todas las pruebas de la app juntas.
     */
    @After fun despues() {
        abierta?.let { runCatching { it.pause().stop().destroy() } }
        abierta = null
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
    }

    /** [bajar]: dp que la pantalla está desplazada en la captura del diseño (para compararlas iguales). */
    private fun capturar(nombre: String, control: ControlUi = ControlDemo(), bajar: Int = 0, despues: ((EstadoNav) -> Unit)? = null,
                         preparar: (EstadoNav) -> Unit = {}) {
        // Cuadros de 16 ms (Robolectric usa 1 ms) y sin latidos ni brillos sin fin: si no, cada espera avanza miles de cuadros.
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        val act = Robolectric.buildActivity(ComponentActivity::class.java).setup().also { abierta = it }.get()
        val nav = EstadoNav().also(preparar)
        act.setContent { CompositionLocalProvider(LocalQuieto provides true) { RoTheme { RoApp(control, nav) } } }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1500))
        if (despues != null) {
            despues(nav)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1500))
        }
        if (bajar > 0) {
            nav.scroll.dispatchRawDelta(bajar * act.resources.displayMetrics.density)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500))
        }
        act.window.decorView.captureRoboImage("build/capturas/$nombre.png")
    }

    /** Bruma por su cuenta (v1.270), con el grupo de los otros tres. */
    private fun conBruma(propuesto: String? = null, fijado: String? = null) = ControlDemo().apply {
        vista = vista.copy(personajes = vista.personajes.map { if (it.clave == "a0") Demo.brumaPorSuCuenta(it, propuesto, fijado) else it })
    }

    /** Todas solas (v1.270; v1.292, sin grupos armados): cada una en su mapa y con su piloto. */
    private fun cadaUno() = ControlDemo().apply {
        val g = Demo.tusGrupos()
        val solas = g.copy(cuentas = g.cuentas.map { it.copy(grupo = TusGruposVista.SOLA, lider = false, queHace = "Juega sola: su mapa, sus misiones",
            soloApoyo = false, puedeApoyar = false) }, grupos = emptyList(), resumen = "Cada una sola")
        // Cada una con lo suyo (v1.369): Arkan con su misión, Bruma con la de su piloto, Lumen por EXP; Vesper, parada.
        val deBruma = AhoraVista(FuenteCaza.MISION, "Contrato del Tablón: Zombie", null, "Bruma", "Cueva de Payon 1", Riesgo.SEGURO,
            listOf(ObjetivoVista("Cazar 30 Zombie", TipoObjetivo.CAZAR, 12, 30, "Cueva de Payon 1", falta = "≈ 14 min")))
        val deLumen = AhoraVista(FuenteCaza.EXP, "Campos de Geffen 03", "Caza en Campos de Geffen 03: ≈ 420 k EXP y 18 k z por hora.", null, "Campos de Geffen 03",
            Riesgo.POCIONES)
        vista = vista.copy(grupos = solas, ahora = Demo.ahoraDeArkan, ahoras = mapOf("p" to Demo.ahoraDeArkan, "a0" to deBruma, "a2" to deLumen),
            personajes = vista.personajes.map { p ->
            val sola = p.copy(grupo = TusGruposVista.SOLA, lider = false, papel = "Juega sola: su mapa, sus misiones")
            when (p.clave) {
                "a0" -> Demo.brumaPorSuCuenta(sola)
                "a2" -> sola.copy(estado = EstadoPj.CAZANDO, frase = "Caza sola en Campos de Geffen 03", expHora = "420 k", expHoraValor = 420_000.0,
                    resumen = p.resumen.copy(mapa = "Campos de Geffen 03", riesgo = Riesgo.POCIONES),
                    porSuCuenta = PorSuCuentaVista(independiente = true, mapa = "Caza en Campos de Geffen 03: ≈ 420 k EXP y 18 k z por hora."))
                else -> sola.copy(porSuCuenta = PorSuCuentaVista(independiente = true))
            }
        })
    }

    /**
     * Dos grupos (v1.292): Arkan lleva «Los de Payon» con Bruma; Lumen lleva el Grupo 2 con Vesper en Cueva de Payon 1 (Vesper se quedó sin
     * balas en la ciudad: el Grupo 2 la espera).
     */
    private fun dosGrupos() = ControlDemo().apply {
        vista = vista.copy(grupos = Demo.tusGrupos(dosGrupos = true), ahoras = mapOf("p" to Demo.ahoraDeArkan, "a2" to Demo.ahoraDeLumen),
            botApp = vista.botApp.copy(estadoMapa = "Arkan y Bruma cazan en Bosque de Payon. El autopiloto se queda aquí: sumando EXP y zeny, " +
                "ningún otro rinde un 15\u00A0% más."),
            personajes = vista.personajes.map { p ->
            when (p.clave) {
                "a2" -> p.copy(grupo = 2, lider = true, papel = "Lidera Grupo 2 · elige el mapa", estado = EstadoPj.CAZANDO, frase = "Lleva su grupo en Cueva de Payon 1",
                    expHora = "820 k", expHoraValor = 820_000.0, expCalculada = true, resumen = p.resumen.copy(mapa = "Cueva de Payon 1"),
                    combate = p.combate?.copy(ahora = "Atacando Zombie"),
                    porSuCuenta = PorSuCuentaVista(independiente = true, mapa = "Caza en Cueva de Payon 1: ≈ 1,6 M EXP y 61 k z por hora entre las 2 del grupo."))
                "a1" -> p.copy(grupo = 2, papel = "Grupo 2 · sigue a Lumen", porSuCuenta = PorSuCuentaVista(independiente = true))
                else -> p
            }
        })
    }

    /** Seis personajes (v1.270): seis cuentas (lo más que se puede); la barra del grupo se desliza. */
    private fun seis() = ControlDemo().apply {
        val ps = vista.personajes
        val nyx = ps[1].copy(clave = "a3", ranura = 3, lugar = 4, nombre = "Nyx", claseNombre = "Mago", icono = "wand-sparkles", hp = 1900, hpMax = 2400)
        // Con lo de Lumen (un acompañante con el grupo), pero cazando como Arkan y con su piloto andando: un Arquero no cura.
        val selwyn = ps[3].copy(clave = "a4", ranura = 4, lugar = 5, nombre = "Selwyn", claseNombre = "Arquero", icono = "crosshair", estado = EstadoPj.CAZANDO,
            frase = "Cazando en Bosque de Payon", hp = 2600, hpMax = 3100, combate = ps[0].combate, piloto = PilotoVista(enCola = 1))
        vista = vista.copy(personajes = ps + nyx + selwyn)
    }

    // v1.265: Grupo es la pestaña de inicio: lo que necesita tu atención, el tablero de los 4 (con sus lentes) y lo que hacen ahora.
    @Test fun grupoResumen() = capturar("00-grupo-resumen")
    @Test @Config(qualifiers = "w396dp-h2000dp-xhdpi") fun grupoResumenAlto() = capturar("00a-grupo-resumen-alto")
    @Test @Config(qualifiers = "w396dp-h2600dp-xhdpi") fun grupoMisiones() = capturar("00b-grupo-misiones") { it.lente = Lente.MISIONES }
    @Test fun grupoNiveles() = capturar("00c-grupo-niveles") { it.lente = Lente.NIVELES }
    @Test fun grupoDano() = capturar("00d-grupo-dano") { it.lente = Lente.DANO }
    @Test fun grupoEquipo() = capturar("00e-grupo-equipo") { it.lente = Lente.EQUIPO }
    @Test fun grupoAtencionEntera() = capturar("00f-grupo-atencion-entera") { it.verTodaAtencion = true }
    // v1.266: los primeros 10 min cazando, la EXP calculada (≈): en grupo, la parte de cada uno (la misma con la EXP repartida, también la
    // del que solo apoya); quien está sola en la Plaza de EXP, «midiendo» (antes «sin EXP»).
    @Test @Config(qualifiers = "w396dp-h1300dp-xhdpi") fun grupoExpCalculada() = capturar("00g-grupo-exp-calculada", ControlDemo().apply {
        vista = vista.copy(personajes = vista.personajes.map { p ->
            if (p.clave == "a1") p.copy(estado = EstadoPj.CAZANDO, frase = "En la Plaza de EXP", aviso = null, expHora = "—", expHoraValor = null,
                expMidiendo = true)
            else p.copy(expHora = "165 k", expHoraValor = 165_000.0, expCalculada = true)
        })
    })
    // v1.270 «Foco»: la barra del grupo fija arriba; la ficha con lo que lleva, sus mandos (cómo juega, su piloto, quién lo juega), su mapa
    // y sus partes en una cuadrícula (una abierta a la vez).
    @Test fun personajeResumen() = capturar("01-personaje-resumen") { it.pestana = Pestana.PERSONAJE }
    @Test @Config(qualifiers = "w396dp-h2400dp-xhdpi") fun personajeEntero() = capturar("01a-personaje-entero") { it.pestana = Pestana.PERSONAJE }
    @Test fun personajeConAviso() = capturar("02-personaje-con-aviso") { it.pestana = Pestana.PERSONAJE; it.elegido = "a1" }
    @Test fun personajeApoyo() = capturar("02b-personaje-apoyo") { it.pestana = Pestana.PERSONAJE; it.elegido = "a2" }
    // v1.270: sin balas pero yendo a comprarlas sola: en ámbar, sin aviso ni nada que hacer (solo pide algo si no puede comprarlas).
    @Test fun personajeVaAComprar() = capturar("02c-personaje-va-a-comprar", ControlDemo().apply {
        vista = vista.copy(personajes = vista.personajes.map { p ->
            if (p.clave != "a1") p else p.copy(estado = EstadoPj.PAUSA, frase = "Sin balas: va a comprar", aviso = null,
                resumen = p.resumen.copy(zeny = 18_400))
        })
    }) { it.pestana = Pestana.PERSONAJE; it.elegido = "a1" }
    // v1.270: Bruma por su cuenta (con su piloto cazando lo suyo), con el mapa que le conviene («Ir»), con el que le fijaste («Soltar») y
    // Lumen jugado a mano.
    @Test @Config(qualifiers = "w396dp-h1300dp-xhdpi") fun personajePorSuCuenta() =
        capturar("01b-personaje-por-su-cuenta", conBruma()) { it.pestana = Pestana.PERSONAJE; it.elegido = "a0" }
    @Test fun personajeMapaPropuesto() =
        capturar("01c-personaje-mapa-propuesto", conBruma(propuesto = "Campos de Geffen 03")) { it.pestana = Pestana.PERSONAJE; it.elegido = "a0" }
    @Test fun personajeMapaFijado() =
        capturar("01d-personaje-mapa-fijado", conBruma(fijado = "Cueva de Orcos")) { it.pestana = Pestana.PERSONAJE; it.elegido = "a0" }
    @Test fun personajeAMano() = capturar("01e-personaje-a-mano", ControlDemo().apply {
        vista = vista.copy(personajes = vista.personajes.map { p ->
            if (p.clave != "a2") p else p.copy(aMano = true, conectado = false, estado = EstadoPj.PAUSA, frase = "Lo juegas a mano",
                aviso = AvisoPj("Lo juegas a mano. La app no lo toca hasta que vuelvas.", "Volver al automático", AccionAviso.VOLVER_AL_AUTOMATICO),
                porSuCuenta = null, piloto = null, combate = null)
        }, aMano = listOf(AManoVista("Lumen", 2)))
    }) { it.pestana = Pestana.PERSONAJE; it.elegido = "a2" }
    // v1.270: «Cada uno por su cuenta» (sin grupo): cada uno en su mapa; con 6 personajes la barra se desliza (con el elegido a la vista).
    @Test @Config(qualifiers = "w396dp-h2300dp-xhdpi") fun grupoCadaUno() = capturar("00h-grupo-cada-uno", cadaUno())
    @Test fun grupoSeis() = capturar("00i-grupo-seis", seis())
    // v1.292: dos grupos en Inicio (cada uno con su título, su mapa y su EXP) y en Ajustes › Cuentas y grupos, con una cuenta abierta.
    @Test @Config(qualifiers = "w396dp-h2300dp-xhdpi") fun grupoDosGrupos() = capturar("00j-grupo-dos-grupos", dosGrupos())
    // v1.369: lo que hace cada grupo en su tarjeta (también en la lente Misiones) y los hallazgos ya vistos (sin el borde verde).
    @Test @Config(qualifiers = "w396dp-h3000dp-xhdpi") fun inicioDosGruposMisiones() = capturar("00l-inicio-dos-grupos-misiones", dosGrupos()) {
        it.lente = Lente.MISIONES
    }
    @Test fun inicioDosGruposPrimeraPantalla() = capturar("00m-inicio-dos-grupos-primera-pantalla", dosGrupos())
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun inicioHallazgosVistos() = capturar("00n-inicio-hallazgos-vistos", ControlDemo().apply {
        vista = vista.copy(hallazgos = vista.hallazgos.map { it.copy(nuevo = false) })
    })
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun inicioSinNadaUtil() = capturar("00o-inicio-sin-nada-util", ControlDemo().apply {
        vista = vista.copy(hallazgos = vista.hallazgos.filter { !it.destacado })
    })
    @Test @Config(qualifiers = "w396dp-h3000dp-xhdpi") fun ajustesCuentasYGrupos() =
        capturar("11e-ajustes-cuentas-y-grupos", dosGrupos()) { it.pestana = Pestana.AJUSTES }
    // v1.301: la hoja de una cuenta (dónde juega, que lo lleve, editar su grupo, sus datos), la de un grupo (su nombre arriba, sus cuentas, quién lo
    // lleva y sus reglas) y «Grupo nuevo» desde la hoja de una cuenta (con ella marcada).
    @Test fun cuentaAbierta() = capturar("11h-cuenta-abierta", dosGrupos()) { it.pestana = Pestana.AJUSTES; it.cuentaAbierta = "l3" }
    @Test fun editarGrupo() = capturar("11i-editar-grupo", dosGrupos()) { it.pestana = Pestana.AJUSTES; it.grupoAbierto = 2 }
    @Test fun grupoNuevo() = capturar("11j-grupo-nuevo", dosGrupos()) {
        it.pestana = Pestana.AJUSTES; it.nuevoCon = 2; it.grupoAbierto = EstadoNav.GRUPO_NUEVO
    }
    // v1.385: un grupo en dos teléfonos: su tarjeta (con el código sin conectar, por turnos y sincronizado), su hoja, «Unirme con un código» e Inicio.
    private fun enDosTelefonos(lleva: Boolean = true, estado: Int = 2) = ControlDemo().apply {
        val t = Demo.enDosTelefonos(lleva, estado)
        vista = vista.copy(grupos = t, personajes = vista.personajes.filter { it.lugar < 2 })
    }
    @Test @Config(qualifiers = "w396dp-h1300dp-xhdpi") fun dosTelefonosCodigo() =
        capturar("11k-dos-telefonos-codigo", enDosTelefonos(estado = 0)) { it.pestana = Pestana.AJUSTES }
    @Test @Config(qualifiers = "w396dp-h1300dp-xhdpi") fun dosTelefonosPorTurnos() =
        capturar("11l-dos-telefonos-por-turnos", enDosTelefonos(lleva = false, estado = 1)) { it.pestana = Pestana.AJUSTES }
    @Test @Config(qualifiers = "w396dp-h1300dp-xhdpi") fun dosTelefonosSincronizados() =
        capturar("11m-dos-telefonos-sincronizados", enDosTelefonos()) { it.pestana = Pestana.AJUSTES }
    @Test fun dosTelefonosEditar() = capturar("11n-dos-telefonos-editar", enDosTelefonos(estado = 0)) { it.pestana = Pestana.AJUSTES; it.grupoAbierto = 1 }
    @Test fun dosTelefonosEditarElQueSeUnio() = capturar("11o-dos-telefonos-editar-el-que-se-unio", enDosTelefonos(lleva = false)) {
        it.pestana = Pestana.AJUSTES; it.grupoAbierto = 1
    }
    @Test fun unirmeConUnCodigo() = capturar("11p-unirme-con-un-codigo", dosGrupos()) { it.pestana = Pestana.AJUSTES; it.uniendome = true }
    @Test @Config(qualifiers = "w396dp-h1300dp-xhdpi") fun inicioEnDosTelefonos() = capturar("00p-inicio-en-dos-telefonos", enDosTelefonos(lleva = false))
    // v1.386: en el que lleva el grupo, también los del otro teléfono: Inicio, su ficha, sus interruptores y las opciones de los dos; en el otro, las opciones apagadas.
    private fun losCuatro(cortado: Boolean = false) = enDosTelefonos().apply {
        vista = Demo.conLosDeAlla(vista, cortado).copy(opcionesDeLosDos = OpcionesDeLosDos(false, "Valen en los dos teléfonos: también para Vesper y Lumen."))
    }
    private val vesper = "ta1"
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun inicioDeLosCuatro() = capturar("00q-inicio-de-los-cuatro", losCuatro())
    @Test @Config(qualifiers = "w396dp-h1700dp-xhdpi") fun inicioDeLosCuatroMisiones() = capturar("00r-inicio-de-los-cuatro-misiones", losCuatro()) { it.lente = Lente.MISIONES }
    @Test @Config(qualifiers = "w396dp-h1700dp-xhdpi") fun inicioDeLosCuatroDano() = capturar("00s-inicio-de-los-cuatro-dano", losCuatro()) { it.lente = Lente.DANO }
    @Test @Config(qualifiers = "w396dp-h1300dp-xhdpi") fun delOtroTelefono() = capturar("01h-personaje-del-otro-telefono", losCuatro()) { it.pestana = Pestana.PERSONAJE; it.elegido = vesper }
    @Test @Config(qualifiers = "w396dp-h900dp-xhdpi") fun delOtroTelefonoSinWifi() =
        capturar("01i-personaje-del-otro-telefono-sin-wifi", losCuatro(cortado = true)) { it.pestana = Pestana.PERSONAJE; it.elegido = vesper }
    @Test @Config(qualifiers = "w396dp-h1700dp-xhdpi") fun haceSoloDelOtroTelefono() =
        capturar("12d-hace-solo-del-otro-telefono", losCuatro()) { it.pestana = Pestana.PERSONAJE; it.elegido = vesper; it.seccion = Seccion.SOLO }
    @Test @Config(qualifiers = "w396dp-h4200dp-xhdpi") fun ajustesDeLosDos() = capturar("11q-ajustes-de-los-dos-telefonos", losCuatro()) { it.pestana = Pestana.AJUSTES }
    @Test @Config(qualifiers = "w396dp-h4200dp-xhdpi") fun ajustesQuePoneElOtro() = capturar("11r-ajustes-que-pone-el-otro", enDosTelefonos(lleva = false).apply {
        vista = vista.copy(opcionesDeLosDos = OpcionesDeLosDos(true,
            "Mandan las del teléfono que lleva el grupo: cámbialas ahí y valen en los dos. Las de este vuelven cuando dejen de ir juntos."))
    }) { it.pestana = Pestana.AJUSTES }
    @Test fun personajeDeOtroGrupo() = capturar("01g-personaje-de-otro-grupo", dosGrupos()) { it.pestana = Pestana.PERSONAJE; it.elegido = "a1" }
    @Test fun personajeSextoDeSeis() = capturar("01f-personaje-sexto-de-seis", seis()) { it.pestana = Pestana.PERSONAJE; it.elegido = "a4" }
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun equipo() =
        capturar("03-equipo") { it.pestana = Pestana.PERSONAJE; it.seccion = Seccion.EQUIPO }
    @Test fun detalleRefino() = capturar("04-detalle-refino", despues = { it.detalle = "p|2" }) {
        it.pestana = Pestana.PERSONAJE; it.seccion = Seccion.EQUIPO
    }
    @Test fun detalleMejorOpcion() = capturar("05-detalle-mejor-opcion", despues = { it.detalle = "p|3" }) {
        it.pestana = Pestana.PERSONAJE; it.seccion = Seccion.EQUIPO
    }
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun build() =
        capturar("06-build") { it.pestana = Pestana.PERSONAJE; it.seccion = Seccion.BUILD }
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun habilidades() =
        capturar("06b-habilidades") { it.pestana = Pestana.PERSONAJE; it.seccion = Seccion.HABILIDADES }
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun mochila() =
        capturar("06c-mochila") { it.pestana = Pestana.PERSONAJE; it.seccion = Seccion.MOCHILA }
    @Test @Config(qualifiers = "w396dp-h1800dp-xhdpi") fun dano() =
        capturar("06d-dano") { it.pestana = Pestana.PERSONAJE; it.seccion = Seccion.COMBATE }
    @Test @Config(qualifiers = "w396dp-h1800dp-xhdpi") fun pase() =
        capturar("06e-pase") { it.pestana = Pestana.PERSONAJE; it.seccion = Seccion.PASE }
    @Test @Config(qualifiers = "w396dp-h1800dp-xhdpi") fun misiones() =
        capturar("07-misiones") { it.pestana = Pestana.PERSONAJE; it.seccion = Seccion.MISIONES }
    // Entero (el bajar solo hasta la parte pedida espera con delay, que en Robolectric no avanza con el reloj de la prueba).
    @Test @Config(qualifiers = "w396dp-h3300dp-xhdpi") fun botDelJuego() =
        capturar("12-bot-del-juego-alto") { it.verPersonaje("p", Seccion.BOT) }
    // v1.281: lo que hace solo, elegido para cada uno (Arkan con las plazas apagadas en su ficha y el Codex apagado en Ajustes).
    @Test @Config(qualifiers = "w396dp-h2000dp-xhdpi") fun haceSolo() =
        capturar("12b-hace-solo") { it.verPersonaje("p", Seccion.SOLO) }
    // Y al apagar uno en la ficha de Bruma (el aviso y el interruptor).
    @Test @Config(qualifiers = "w396dp-h2000dp-xhdpi") fun haceSoloApagar() {
        val control = ControlDemo()
        capturar("12c-hace-solo-apagado", control, despues = { control.haceSoloDe("a0", "cartas", false) }) { it.verPersonaje("a0", Seccion.SOLO) }
        org.junit.Assert.assertFalse(control.vista.personajes.first { it.clave == "a0" }.haceSolo.first { it.clave == "cartas" }.propio)
    }
    @Test fun mapasExp() = capturar("08-mapas-exp") { it.pestana = Pestana.MAPAS }
    // v1.257: «Ahora» arriba, cada mapa con sus niveles y monstruos y, abierto, lo que rinde, cada uno, los monstruos y el riesgo.
    @Test @Config(qualifiers = "w396dp-h2200dp-xhdpi") fun mapasExpEntero() = capturar("08a-mapas-exp-entero") { it.pestana = Pestana.MAPAS }
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun mapasSegundoAbierto() = capturar("08b-mapas-otro-abierto") {
        it.pestana = Pestana.MAPAS; it.mapaAbierto = 1
    }
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun mapasFijado() =
        capturar("08c-mapas-fijado", ControlDemo().apply { mapaFijado = true }) { it.pestana = Pestana.MAPAS }
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun mapasMateriales() = capturar("08d-mapas-materiales") {
        it.pestana = Pestana.MAPAS; it.meta = MetaMapa.MEJORA
    }
    @Test fun mapasObjetoLeFalta() = capturar("09-mapas-objeto-le-falta") { it.pestana = Pestana.MAPAS; it.meta = MetaMapa.OBJETO }
    @Test fun mapasObjetoRanking() = capturar("10-mapas-objeto-ranking") {
        it.pestana = Pestana.MAPAS; it.meta = MetaMapa.OBJETO; it.objeto = ObjetoBuscable(984, "Oridecon", TipoObjeto.REFINO)
    }
    @Test fun mapasBusqueda() = capturar("10b-mapas-busqueda") { it.pestana = Pestana.MAPAS; it.meta = MetaMapa.OBJETO; it.busqueda = "car" }
    // v1.265: Ajustes junta el autopiloto, lo que hace solo, el bot del juego de cada uno, las cuentas, los perfiles y la app.
    @Test fun ajustes() = capturar("11-ajustes") { it.pestana = Pestana.AJUSTES }
    @Test @Config(qualifiers = "w396dp-h5300dp-xhdpi") fun ajustesEnteros() = capturar("11b-ajustes-enteros") { it.pestana = Pestana.AJUSTES }
    // v1.282: Tu grupo con todas solas (v1.292: Cuentas y grupos, con cada una en «Solas»).
    @Test @Config(qualifiers = "w396dp-h5300dp-xhdpi") fun ajustesTuGrupoCadaUno() = capturar("11d-ajustes-tu-grupo-cada-uno", cadaUno()) { it.pestana = Pestana.AJUSTES }
    // v1.267: Ajustes › Seguridad con lo que el juego dijo de las cuentas, las cuentas sin cifrar (el almacén de llaves falla) y una llave
    // clásica de GitHub.
    @Test @Config(qualifiers = "w396dp-h5300dp-xhdpi") fun ajustesSeguridad() = capturar("11c-ajustes-seguridad", ControlDemo().apply {
        val consejo = { t: roidle.nucleo.TipoDeAlerta -> roidle.nucleo.AlertasDeCuenta.consejo(t) }
        vista = vista.copy(seguridad = SeguridadVista(cifradas = false, depurable = true,
            llave = roidle.nucleo.LlaveDeGitHub.estado("ghp_" + "a1".repeat(18), "repo, read:org", null, true).texto(), llaveConAviso = true,
            alertas = listOf(
                AlertaVista("Alguien entró con Selene desde otro lugar", consejo(roidle.nucleo.TipoDeAlerta.OTRO_LUGAR), "17/12 21:04", true),
                AlertaVista("La contraseña de Bruno ya no sirve", consejo(roidle.nucleo.TipoDeAlerta.CONTRASENA), "17/12 08:30", true),
                AlertaVista("Un administrador del juego desconectó a Lía", consejo(roidle.nucleo.TipoDeAlerta.ADMINISTRADOR), "16/12 22:15", false),
            )))
    }) { it.pestana = Pestana.AJUSTES }
    // v1.265: Actividad (lo de hoy, de quién y de qué tipo) en lugar de Registro.
    // v1.369: Actividad se abre en Hallazgos (lo que cayó que vale la pena); el registro de todo lo que pasó, en su parte.
    @Test fun actividad() = capturar("13-actividad") { it.pestana = Pestana.ACTIVIDAD; it.vistaActividad = VistaActividad.REGISTRO }
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun hallazgos() = capturar("13d-hallazgos") { it.pestana = Pestana.ACTIVIDAD }
    @Test fun hallazgosUtiles() = capturar("13e-hallazgos-utiles") { it.pestana = Pestana.ACTIVIDAD; it.filtroHallazgos = 1 }
    @Test fun hallazgosDeUno() = capturar("13f-hallazgos-de-uno") { it.pestana = Pestana.ACTIVIDAD; it.quienActividad = "Bruma" }
    @Test fun hallazgosVacio() = capturar("13g-hallazgos-vacio", ControlDemo().apply { vista = vista.copy(hallazgos = emptyList()) }) {
        it.pestana = Pestana.ACTIVIDAD
    }
    @Test fun actividadDeUno() = capturar("13b-actividad-de-uno") {
        it.pestana = Pestana.ACTIVIDAD; it.vistaActividad = VistaActividad.REGISTRO; it.quienActividad = "Arkan"
    }
    @Test fun actividadAvisos() = capturar("13c-actividad-avisos") {
        it.pestana = Pestana.ACTIVIDAD; it.vistaActividad = VistaActividad.REGISTRO; it.tipoActividad = 1
    }
    @Test fun cuentas() = capturar("14-cuentas") { it.cuentas = true }
    // v1.261: una cuenta abierta (su usuario, su contraseña y su personaje se copian con un toque) y «Guardar tus cuentas».
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun cuentasCopiar() = capturar("14b-cuentas-copiar") { it.cuentas = true; it.cuentaAbierta = "l0" }
    @Test fun pausa() = capturar("15-pausa", ControlDemo(pausados = true))
    @Test fun pausaPersonaje() = capturar("15b-pausa-personaje", ControlDemo(pausados = true)) { it.pestana = Pestana.PERSONAJE }
    @Test fun pausaActividad() = capturar("15c-pausa-actividad", ControlDemo(pausados = true)) { it.pestana = Pestana.ACTIVIDAD }
    @Test fun conectar() = capturar("16-conectar", ControlDemo(activa = false))
    // v1.256: crear cuenta y personaje en la pantalla de inicio.
    @Test @Config(qualifiers = "w396dp-h1700dp-xhdpi") fun crearPersonaje() =
        capturar("16b-crear-personaje", ControlDemo(activa = false, creacion = CreacionVista())) { it.personajeNuevo = NuevoPersonajeVista("Nyx_Arcana", false, 1, 0); it.crearEn = CredencialVista("arkan@gremio", "secreto", "Arkan"); it.crear = PasoDeCrear.PERSONAJE }
    @Test @Config(qualifiers = "w396dp-h1700dp-xhdpi") fun crearPersonajeNombreMalo() =
        capturar("16c-crear-personaje-nombre-malo", ControlDemo(activa = false, creacion = CreacionVista())) { it.personajeNuevo = NuevoPersonajeVista("Nyx Arcana", false, 1, 0); it.crearEn = CredencialVista("arkan@gremio", "secreto", "Arkan"); it.crear = PasoDeCrear.PERSONAJE }
    @Test @Config(qualifiers = "w396dp-h1700dp-xhdpi") fun creandoPersonaje() = capturar("16d-creando-personaje",
        ControlDemo(activa = false, creacion = CreacionVista(EstadoCreacion.CREANDO, "Entrando a la cuenta", "Nyx_Arcana", usuario = "arkan@gremio"))) { it.crearEn = CredencialVista("arkan@gremio", "secreto", "Arkan"); it.crear = PasoDeCrear.PERSONAJE }
    @Test @Config(qualifiers = "w396dp-h1700dp-xhdpi") fun personajeCreado() = capturar("16e-personaje-creado",
        ControlDemo(activa = false, creacion = CreacionVista(EstadoCreacion.LISTO, nombre = "Nyx_Arcana", ranura = 2, usuario = "arkan@gremio"))) { it.crearEn = CredencialVista("arkan@gremio", "secreto", "Arkan"); it.crear = PasoDeCrear.PERSONAJE }
    @Test @Config(qualifiers = "w396dp-h1700dp-xhdpi") fun personajeNoCreado() = capturar("16f-personaje-no-creado",
        ControlDemo(activa = false, creacion = CreacionVista(EstadoCreacion.FALLO, nombre = "Nyx_Arcana", motivo = "Este nombre ya está en uso.", usuario = "arkan@gremio"))) { it.crearEn = CredencialVista("arkan@gremio", "secreto", "Arkan"); it.crear = PasoDeCrear.PERSONAJE }
    // v1.259: crear cuenta con datos inventados; la página del juego se abre ya rellenada y la app sigue sola.
    @Test @Config(qualifiers = "w396dp-h2300dp-xhdpi") fun crearCuenta() =
        capturar("16g-crear-cuenta", ControlDemo(activa = false, cuentaNueva = Demo.cuentaNueva())) { it.crear = PasoDeCrear.CUENTA }
    @Test @Config(qualifiers = "w396dp-h2300dp-xhdpi") fun crearCuentaSinCorreo() =
        capturar("16g2-crear-cuenta-sin-correo", ControlDemo(activa = false, cuentaNueva = Demo.cuentaNueva(correo = ""))) { it.crear = PasoDeCrear.CUENTA }
    @Test @Config(qualifiers = "w396dp-h2300dp-xhdpi") fun crearCuentaRechazada() = capturar("16h-crear-cuenta-rechazada",
        ControlDemo(activa = false, cuentaNueva = Demo.cuentaNueva(aviso = "Este usuario ya existe."))) { it.crear = PasoDeCrear.CUENTA }
    // v1.260: el paso que dice la sesión, «Cancelar» y «Crear otra cuenta» mientras crea el personaje.
    @Test @Config(qualifiers = "w396dp-h1400dp-xhdpi") fun crearCuentaPersonaje() = capturar("16i-crear-cuenta-personaje",
        ControlDemo(activa = false, cuentaNueva = Demo.cuentaNueva(estado = EstadoCuentaNueva.CREANDO_PERSONAJE,
            paso = "Reintento en 5 s (2.º intento de 3): el servidor no contestó en 45 s (paso: personajes)"))) { it.crear = PasoDeCrear.CUENTA }
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun crearCuentaSinPersonaje() = capturar("16j-crear-cuenta-sin-personaje",
        ControlDemo(activa = false, cuentaNueva = Demo.cuentaNueva(estado = EstadoCuentaNueva.SIN_PERSONAJE,
            aviso = "El personaje no se creó: Este nombre ya está en uso.", nombreEnUso = true))) { it.crear = PasoDeCrear.CUENTA }
    @Test @Config(qualifiers = "w396dp-h2000dp-xhdpi") fun crearCuentaLista() = capturar("16k-crear-cuenta-lista",
        ControlDemo(activa = false, cuentaNueva = Demo.cuentaNueva(estado = EstadoCuentaNueva.LISTA,
            destino = "Quedó como tu acompañante 2 y ya se está conectando con tu grupo."), cuentasCreadas = Demo.cuentasCreadas())) {
        it.crear = PasoDeCrear.CUENTA
    }
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun cuentasCreadas() = capturar("16l-cuentas-creadas",
        ControlDemo(activa = false, cuentasCreadas = Demo.cuentasCreadas())) { it.cuentaCreadaAbierta = 2L }
    // v1.393: los pasos de «Cuenta o personaje nuevo» y cambiar una cuenta por otra.
    private fun conSinUsar(activa: Boolean = true) = ControlDemo(activa = activa, cuentasCreadas = Demo.cuentasCreadas(), cuentaNueva = Demo.cuentaNueva()).apply {
        vista = vista.copy(grupos = Demo.tusGrupos(), sinUsar = listOf(CuentaSinUsarVista("noche_pay", QuienVista("Selene", "Gran Hechicero · Nv 91", "wand-sparkles"), borrable = true),
            CuentaSinUsarVista("lucia_gar4120", QuienVista("Selwyn", "Principiante · Nv 1"), "creada con la app")))
    }
    @Test @Config(qualifiers = "w396dp-h1300dp-xhdpi") fun crearDonde() = capturar("16n-crear-donde", conSinUsar(activa = false)) { it.crear = PasoDeCrear.DONDE }
    @Test @Config(qualifiers = "w396dp-h1000dp-xhdpi") fun crearElPersonaje() = capturar("16o-crear-el-personaje", conSinUsar(activa = false)) { it.crear = PasoDeCrear.PERSONAJE }
    @Test @Config(qualifiers = "w396dp-h1500dp-xhdpi") fun conectarConSinUsar() = capturar("16p-conectar-con-sin-usar", conSinUsar(activa = false))
    @Test @Config(qualifiers = "w396dp-h2000dp-xhdpi") fun cuentasSinUsar() = capturar("14e-cuentas-sin-usar", conSinUsar()) { it.cuentas = true }
    @Test @Config(qualifiers = "w396dp-h1100dp-xhdpi") fun cambiarPorOtra() = capturar("14f-cambiar-por-otra", conSinUsar(), despues = { nav ->
        nav.cambio = CambioDeCuenta(sale = Demo.tusGrupos().cuentas[1].id)
    }) { it.cuentas = true }
    // v1.261: «Pegar» con varias cuentas en lo copiado: se elige cuál va a los campos.
    @Test @Config(qualifiers = "w396dp-h1100dp-xhdpi") fun pegarElegir() = capturar("16m-pegar-elegir", ControlDemo(activa = false)) {
        it.copiadas = listOf(CredencialVista("mateo_roc2291", "Bv9dLq3Wn7Kc", "Kaelion"), CredencialVista("diego_sil883", "Pn4xKf8Vt2Ms"),
            CredencialVista("lucia_gar4120", "Hq7mT2wkRz9b", "Selwyn"))
    }
    // v1.295: «Builds que van juntas» en la tarjeta del grupo (calculando y lista; v1.296: con una fija, su tier y lo que daría cambiarla).
    // v1.296: «Elegir build» ordenada por cómo va cada una con su grupo, con su tier (y mientras se calcula).
    @Test @Config(qualifiers = "w396dp-h3000dp-xhdpi") fun ajustesBuildsQueVanJuntas() =
        capturar("11f-ajustes-builds-que-van-juntas", ControlDemo().apply { juntas = mapOf(1 to Demo.buildsJuntas()) }) { it.pestana = Pestana.AJUSTES }
    @Test @Config(qualifiers = "w396dp-h3000dp-xhdpi") fun ajustesBuildsQueVanJuntasCalculando() =
        capturar("11g-ajustes-builds-que-van-juntas-calculando", ControlDemo().apply { juntas = mapOf(1 to Demo.buildsJuntas(calculando = true)) }) {
            it.pestana = Pestana.AJUSTES
        }
    @Test fun buildsConSuGrupo() = capturar("17b-elegir-build-con-su-grupo", ControlDemo().apply { conSuGrupo = mapOf("p" to Demo.conSuGrupo()) },
        despues = { it.elegirBuildDe = 0 }) {
        it.pestana = Pestana.PERSONAJE; it.seccion = Seccion.BUILD
    }
    @Test fun buildsConSuGrupoCalculando() = capturar("17c-elegir-build-con-su-grupo-calculando",
        ControlDemo().apply { conSuGrupo = mapOf("p" to Demo.conSuGrupo(calculando = true)) }, despues = { it.elegirBuildDe = 0 }) {
        it.pestana = Pestana.PERSONAJE; it.seccion = Seccion.BUILD
    }
    @Test fun builds() = capturar("17-elegir-build", despues = { it.elegirBuildDe = 0 }) {
        it.pestana = Pestana.PERSONAJE; it.seccion = Seccion.BUILD
    }
    // v1.385: la Guía de builds (Ajustes), con las builds de verdad: la de cada personaje arriba y, por separado, las hechas para él y las oficiales.
    @Test @Config(qualifiers = "w396dp-h3400dp-xhdpi") fun guiaDeBuilds() = capturar("24-guia-de-builds") { it.avanzado = Avanzado.BUILDS }
    @Test @Config(qualifiers = "w396dp-h3400dp-xhdpi") fun guiaOficiales() =
        capturar("24b-guia-oficiales") { it.avanzado = Avanzado.BUILDS; it.guia.lista = EstadoGuia.OFICIALES }
    @Test @Config(qualifiers = "w396dp-h2400dp-xhdpi") fun guiaCombos() =
        capturar("24c-guia-combos") { it.avanzado = Avanzado.BUILDS; it.guia.orden = EstadoGuia.COMBOS }
    @Test @Config(qualifiers = "w396dp-h1700dp-xhdpi") fun guiaOficialQueEs() = capturar("24d-guia-oficial-que-es") { it.verBuild("Crusader/fe") }
    @Test @Config(qualifiers = "w396dp-h2200dp-xhdpi") fun guiaOficialPuntos() = capturar("24e-guia-oficial-puntos") { it.verBuild("Sniper/arco"); it.guia.parte = 1 }
    @Test @Config(qualifiers = "w396dp-h2600dp-xhdpi") fun guiaOficialEquipo() = capturar("24f-guia-oficial-equipo") {
        it.verBuild("Assassin_Cross/duas-adagas"); it.guia.parte = 2; it.guia.fase = 46
    }
    @Test @Config(qualifiers = "w396dp-h3000dp-xhdpi") fun guiaHechaParaTi() = capturar("24g-guia-hecha-para-ti") { it.verBuild("justiceiro-rifle-crit") }
    @Test @Config(qualifiers = "w396dp-h1600dp-xhdpi") fun elegirSinConectar() = capturar("24h-elegir-build-paladin", despues = { it.elegirBuildDe = 4 }) { it.avanzado = Avanzado.BUILDS }
    @Test @Config(qualifiers = "w396dp-h900dp-xhdpi") fun elegirPrincipiante() = capturar("24i-elegir-build-principiante", despues = { it.elegirBuildDe = 5 }) {
        it.avanzado = Avanzado.BUILDS
    }
    @Test fun guiaEnElTelefono() = capturar("24j-guia-en-el-telefono") { it.avanzado = Avanzado.BUILDS }
}
