package roidle.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Las pestañas (v1.265, «Tablero»): cuatro abajo (Inicio, Mapas, Actividad y Ajustes). GRUPO es la de inicio: todos de un vistazo (v1.369: se
 * llama «Inicio»; con varios grupos y cuentas solas, «Grupo» ya no decía lo que es). PERSONAJE es la ficha de uno (se abre tocándolo en Inicio
 * o en la barra del grupo, v1.270) y en la barra de abajo va bajo «Inicio». Antes eran cinco (Bot y Registro aparte) y las cuentas se abrían
 * con la rueda de arriba: lo de Bot y las cuentas están ahora en Ajustes, y el bot del juego de cada uno, en su ficha.
 */
enum class Pestana(val texto: String, val icono: String) {
    GRUPO("Inicio", "house"), PERSONAJE("Ficha", "user"), MAPAS("Mapas", "map"), ACTIVIDAD("Actividad", "list"), AJUSTES("Ajustes", "sliders-horizontal")
}

/** Lo que se mira en Actividad (v1.369): los hallazgos (lo de entrada) o el registro de todo lo que pasó. */
enum class VistaActividad(val texto: String) { HALLAZGOS("Hallazgos"), REGISTRO("Registro") }

/**
 * Las partes de la ficha de un personaje (v1.270, «Foco»): en una cuadrícula, cada una con su dato, y la elegida abierta debajo
 * ([EstadoNav.seccion]; sigue elegida al pasar a otro personaje, para comparar lo mismo). [corto]: su nombre en la cuadrícula. HOY es lo
 * que hace ahora con lo de hoy (antes «Ahora»). En la v1.265 iban todas una debajo de otra, plegables, y la ficha se hacía muy larga.
 */
enum class Seccion(val texto: String, val corto: String, val icono: String) {
    HOY("Hoy", "Hoy", "hourglass"), MISIONES("Misiones", "Misiones", "scroll-text"), EQUIPO("Equipo", "Equipo", "shield"),
    PASE("Pase de Batalla", "Pase", "ticket"), BUILD("Build", "Build", "trophy"), HABILIDADES("Habilidades", "Habilidades", "zap"),
    MOCHILA("Mochila", "Mochila", "backpack"), COMBATE("Daño", "Daño", "activity"), BOT("Bot del juego", "Bot", "bot"),
    /** Lo que hace solo, elegido para cada uno (v1.281). */
    SOLO("Lo que hace solo", "Hace solo", "sliders-horizontal")
}

/** Cómo se mira el tablero de Grupo (v1.265): una fila por personaje con lo de esa lente. */
enum class Lente(val texto: String) { ESTADO("Estado"), MISIONES("Misiones"), DANO("Daño"), NIVELES("Niveles"), EQUIPO("Equipo") }

/** El aviso corto (toast): se oculta solo a los 2,2 s. */
@Stable
class EstadoAviso {
    var texto by mutableStateOf<String?>(null)
        private set
    var vez by mutableIntStateOf(0)
        private set
    fun mostrar(t: String?) { if (t.isNullOrBlank()) return; texto = t; vez++ }
    fun ocultar() { texto = null }
}

/** Dónde está el usuario: personaje elegido, pestaña, lente, la parte abierta de la ficha, mapas y hojas abiertas. */
@Stable
class EstadoNav {
    var elegido by mutableStateOf<String?>(null)
    var pestana by mutableStateOf(Pestana.GRUPO)
    /** La lente del tablero de Grupo (v1.265). */
    var lente by mutableStateOf(Lente.ESTADO)
    /** «Ver N más» en «Necesita tu atención» (v1.265). */
    var verTodaAtencion by mutableStateOf(false)
    /** Lo de «Necesita tu atención» que ya miraste en esta sesión (v1.265: la diferencia de niveles; vuelve si cambia). */
    var vistos by mutableStateOf<Set<String>>(emptySet())
    /** La parte abierta de la ficha (v1.270: una a la vez, Misiones de entrada; sigue al pasar a otro personaje). */
    var seccion by mutableStateOf(Seccion.MISIONES)
    /** La parte de la ficha a la que hay que bajar al abrirla (desde Ajustes › Bot del juego o un aviso). */
    var enfocar by mutableStateOf<Seccion?>(null)
    /** Actividad (v1.265): de quién (su nombre; null = de todos) y de qué tipo (0 = todo). */
    var quienActividad by mutableStateOf<String?>(null)
    var tipoActividad by mutableIntStateOf(0)
    /** Actividad (v1.369): lo que se mira y el filtro de los hallazgos ([FILTROS_DE_HALLAZGOS]; 0 = todos). */
    var vistaActividad by mutableStateOf(VistaActividad.HALLAZGOS)
    var filtroHallazgos by mutableIntStateOf(0)
    var meta by mutableStateOf(MetaMapa.EXP)
    var mapaAbierto by mutableIntStateOf(-1)
    var busqueda by mutableStateOf("")
    var objeto by mutableStateOf<ObjetoBuscable?>(null)
    var objetoAbierto by mutableIntStateOf(0)
    /** La fila del equipo abierta en la hoja de detalle. */
    var detalle by mutableStateOf<String?>(null)
    /** Las cuentas en una hoja (desde la pantalla de conectar, cuando todavía no hay pestañas). */
    var cuentas by mutableStateOf(false)
    /**
     * «Cuenta o personaje nuevo» (v1.393; antes, dos formularios abiertos en medio de la pantalla de inicio): el paso abierto, a pantalla completa
     * ([HojaDeCrear]); null = cerrado.
     */
    var crear by mutableStateOf<PasoDeCrear?>(null)
    /** La cuenta donde va el personaje nuevo; null = en una cuenta nueva. */
    var crearEn by mutableStateOf<CredencialVista?>(null)
    /** El personaje que se está eligiendo para [crearEn] (el de una cuenta nueva va guardado con ella). */
    var personajeNuevo by mutableStateOf(NuevoPersonajeVista("", false, 1, 0))
    /** Cambiar una cuenta por otra (v1.393): la que sale o la que entra; null = cerrado. */
    var cambio by mutableStateOf<CambioDeCuenta?>(null)
    /** La cuenta creada abierta en «Cuentas creadas con la app» (su id; 0 = ninguna). */
    var cuentaCreadaAbierta by mutableLongStateOf(0L)
    /**
     * La cuenta abierta en su hoja (v1.301; antes se desplegaba dentro de la lista de Cuentas y grupos): «l3», la del lugar 3. Dónde juega,
     * si lleva su grupo, «Solo apoyo», sus datos para copiar, su ficha, cambiar sus datos y quitarla.
     */
    var cuentaAbierta by mutableStateOf<String?>(null)
    /** El grupo abierto en su hoja (v1.301): su número (1 a 3) o [GRUPO_NUEVO] para crear uno; null = ninguna. */
    var grupoAbierto by mutableStateOf<Int?>(null)
    /** La cuenta (su lugar) que viene marcada en el grupo nuevo, cuando se crea desde su hoja («Grupo nuevo» en «¿Dónde juega?»). */
    var nuevoCon by mutableStateOf<Int?>(null)
    /** «Unirme con un código» abierto (v1.385): entrar al grupo del otro teléfono. */
    var uniendome by mutableStateOf(false)
    /** Las cuentas de lo copiado, para elegir cuál va a los campos de la pantalla de inicio (v1.261; vacía = no se elige). */
    var copiadas by mutableStateOf<List<CredencialVista>>(emptyList())
    var avanzado by mutableStateOf<Avanzado?>(null)
    /** La Guía de builds (v1.385): lo que se mira en ella. */
    val guia = EstadoGuia()
    /** «Elegir build» abierto (v1.385: también desde la Guía de builds y sin conectar): el lugar de la cuenta; null = cerrado. */
    var elegirBuildDe by mutableStateOf<Int?>(null)
    val aviso = EstadoAviso()
    /** Hasta dónde bajaste en la pestaña (vuelve arriba al cambiar de pestaña). */
    val scroll = androidx.compose.foundation.ScrollState(0)

    fun ir(p: Pestana) { pestana = p }

    /** Abre «Cuenta o personaje nuevo» (v1.393): donde quedó, si se está creando algo o le falta el personaje; si no, en el primer paso. */
    fun abrirCrear(control: ControlUi) {
        crear = when {
            crearEn != null && control.creacion.estado != EstadoCreacion.NADA -> PasoDeCrear.PERSONAJE
            control.cuentaNueva.let { it != null && it.estado != EstadoCuentaNueva.BORRADOR } -> { crearEn = null; PasoDeCrear.CUENTA }
            else -> PasoDeCrear.DONDE
        }
    }

    /** «Atrás» en «Cuenta o personaje nuevo»: el paso de antes; en el primero (o con algo ya mandado al juego), lo cierra. */
    fun atrasEnCrear(control: ControlUi) {
        crear = when (crear) {
            PasoDeCrear.CUENTA -> if (control.cuentaNueva?.estado == EstadoCuentaNueva.BORRADOR) PasoDeCrear.PERSONAJE else null
            PasoDeCrear.PERSONAJE -> when {
                crearEn == null || control.creacion.estado == EstadoCreacion.NADA -> PasoDeCrear.DONDE
                control.creacion.estado == EstadoCreacion.FALLO -> { control.olvidarCreacion(); PasoDeCrear.PERSONAJE }
                else -> null
            }
            else -> null
        }
    }

    /** Pone en la app la cuenta sin usar [usuario] (v1.393): en un lugar libre o, si están los seis, se elige por cuál se cambia. */
    fun usarCuenta(v: VistaApp, control: ControlUi, usuario: String) {
        if ((v.grupos?.cuentas?.size ?: 0) >= roidle.nucleo.TusGrupos.CUENTAS) { cuentaAbierta = null; cambio = CambioDeCuenta(entra = usuario) }
        else aviso.mostrar(control.usarGuardada(usuario))
    }
    /** La ficha de [clave] (desde Grupo, la barra del grupo, Ajustes o un aviso); con [s], esa parte abierta y a la vista. */
    fun verPersonaje(clave: String, s: Seccion? = null) {
        elegido = clave; detalle = null
        if (s != null) { seccion = s; enfocar = s }
        pestana = Pestana.PERSONAJE
    }
    /** Actividad › Hallazgos, de todos (desde Inicio). */
    fun verHallazgos() { quienActividad = null; filtroHallazgos = 0; vistaActividad = VistaActividad.HALLAZGOS; pestana = Pestana.ACTIVIDAD }
    /** Actividad › Registro: todo lo que pasó, de [quien] (null = de todos). */
    fun verRegistro(quien: String? = null) { quienActividad = quien; tipoActividad = 0; vistaActividad = VistaActividad.REGISTRO; pestana = Pestana.ACTIVIDAD }
    /** La build [id] abierta en la Guía de builds (v1.385); «Atrás» vuelve a donde estabas: a sus listas, si ya estabas en la guía. */
    fun verBuild(id: String) { guia.abrir(id, deLasListas = avanzado == Avanzado.BUILDS); avanzado = Avanzado.BUILDS }
    /** «Atrás» en un panel de Ajustes: de una build de la guía a sus listas (si se abrió desde ellas); si no, lo cierra. */
    fun atrasEnAvanzado() { if (avanzado == Avanzado.BUILDS && guia.build != null && guia.deLasListas) guia.cerrar() else cerrarAvanzado() }
    fun cerrarAvanzado() { avanzado = null; guia.cerrar() }
    /** Mapas › Buscar con [o] ya elegido (desde «Buscar dónde cae…»). */
    fun buscarObjeto(o: ObjetoBuscable) { detalle = null; meta = MetaMapa.OBJETO; objeto = o; busqueda = ""; objetoAbierto = 0; pestana = Pestana.MAPAS }

    companion object {
        /** [grupoAbierto] para crear un grupo (v1.301). */
        const val GRUPO_NUEVO = 0
    }
}

/** La app entera: la pestaña, la barra de abajo, las hojas y el aviso. */
@Composable
fun RoApp(control: ControlUi, nav: EstadoNav = remember { EstadoNav() }) {
    val v = control.vista
    val c = ro
    // Lo terminado de «Cuenta o personaje nuevo» se olvida al cerrarlo (cuando ya bajó la hoja); lo que se está creando sigue (v1.393).
    LaunchedEffect(nav.crear == null) {
        if (nav.crear != null) return@LaunchedEffect
        delay(400)
        control.cerrarCuentaNueva()
        val e = control.creacion.estado
        if (e == EstadoCreacion.LISTO) nav.personajeNuevo = NuevoPersonajeVista("", false, 1, 0)
        if (e == EstadoCreacion.LISTO || e == EstadoCreacion.FALLO) control.olvidarCreacion()
        if (control.creacion.estado == EstadoCreacion.NADA) nav.crearEn = null
    }
    if (!v.activa && v.personajes.isEmpty()) {
        BackHandler(enabled = nav.cuentas || nav.avanzado != null || nav.cuentaAbierta != null || nav.grupoAbierto != null || nav.uniendome || nav.elegirBuildDe != null ||
            nav.crear != null || nav.cambio != null) {
            when {
                nav.crear != null -> nav.atrasEnCrear(control)
                nav.cambio != null -> nav.cambio = null
                nav.elegirBuildDe != null -> nav.elegirBuildDe = null
                nav.uniendome -> nav.uniendome = false
                nav.cuentaAbierta != null -> nav.cuentaAbierta = null
                nav.grupoAbierto != null -> nav.grupoAbierto = null
                nav.avanzado != null -> nav.atrasEnAvanzado()
                else -> nav.cuentas = false
            }
        }
        Box(Modifier.fillMaxSize().background(c.fondo)) {
            PantallaConectar(control, nav)
            HojaCompleta(nav.cuentas) { PantallaCuentas(v, control, nav) }
            HojaCompleta(nav.avanzado != null) { nav.avanzado?.let { HojaAvanzada(it, control, nav) } }
            HojasDeCuentasYGrupos(v, control, nav)
            HojaDeElegirBuild(control, nav)
            HojaCompleta(nav.crear != null) { HojaDeCrear(v, control, nav) }
            CapaAviso(nav.aviso)
        }
        return
    }
    val elegido = v.todos.firstOrNull { it.clave == nav.elegido } ?: v.personajes.firstOrNull()
    // Lo que contesta el otro teléfono del grupo a lo que se tocó en la ficha de uno de los suyos (v1.386): llega un momento después.
    val tardio = control.avisoTardio
    val yaDicho = remember { tardio?.numero }
    LaunchedEffect(tardio?.numero) { if (tardio != null && tardio.numero != yaDicho) nav.aviso.mostrar(tardio.texto) }
    val scroll = nav.scroll
    LaunchedEffect(nav.pestana) { scroll.scrollTo(0) }
    BackHandler(enabled = nav.detalle != null || nav.cuentas || nav.avanzado != null || nav.elegirBuildDe != null || nav.cuentaAbierta != null ||
        nav.grupoAbierto != null || nav.uniendome || nav.crear != null || nav.cambio != null || nav.pestana != Pestana.GRUPO) {
        when {
            nav.crear != null -> nav.atrasEnCrear(control)
            nav.cambio != null -> nav.cambio = null
            nav.elegirBuildDe != null -> nav.elegirBuildDe = null
            nav.uniendome -> nav.uniendome = false
            nav.cuentaAbierta != null -> nav.cuentaAbierta = null
            nav.grupoAbierto != null -> nav.grupoAbierto = null
            nav.avanzado != null -> nav.atrasEnAvanzado()
            nav.detalle != null -> nav.detalle = null
            nav.cuentas -> nav.cuentas = false
            else -> nav.pestana = Pestana.GRUPO
        }
    }
    val atencion = cosasDeAtencion(v, nav.vistos).size
    // Los hallazgos útiles que no viste (v1.369): en la pestaña Actividad, hasta que abras la lista.
    val hallazgosNuevos = if (nav.pestana == Pestana.ACTIVIDAD && nav.vistaActividad == VistaActividad.HALLAZGOS) 0 else v.hallazgos.count { it.nuevo && it.destacado }
    // La barra del grupo (v1.270): fija arriba en Grupo y en la ficha, con más de un personaje.
    val barraDelGrupo = v.todos.size > 1 && (nav.pestana == Pestana.GRUPO || nav.pestana == Pestana.PERSONAJE)
    Box(Modifier.fillMaxSize().background(c.fondo)) {
        Column(Modifier.fillMaxSize()) {
            if (barraDelGrupo) BarraDelGrupo(v, nav)
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll)) {
                // En Grupo la banda va debajo del nombre del grupo (la dibuja Grupo); en las demás, arriba de todo.
                AnimatedVisibility(v.pausados && nav.pestana != Pestana.GRUPO, enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 4 },
                    exit = fadeOut(tween(200))) {
                    BandaPausa(cuantosPausaste(v), Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) { nav.aviso.mostrar(control.pausarTodo(false)) }
                }
                Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp)) {
                    Entrada(nav.pestana) {
                        when (nav.pestana) {
                            Pestana.GRUPO -> if (v.personajes.isNotEmpty()) PantallaGrupo(v, control, nav) else SinPersonajes()
                            Pestana.PERSONAJE -> if (elegido != null) PantallaPersonaje(v, elegido, control, nav) else SinPersonajes()
                            // Los mapas se calculan con los de aquí: el del otro teléfono caza donde su grupo.
                            Pestana.MAPAS -> PantallaMapas(v, elegido?.takeIf { !it.deAlla } ?: v.personajes.firstOrNull(), control, nav)
                            Pestana.ACTIVIDAD -> PantallaActividad(v, control, nav)
                            Pestana.AJUSTES -> PantallaAjustes(v, control, nav)
                        }
                    }
                }
                Spacer(Modifier.height(72.dp))
            }
        }
        BarraInferior(nav.pestana, atencion, hallazgosNuevos, Modifier.align(Alignment.BottomCenter)) { nav.ir(it) }
        // La hoja de detalle del objeto (tapa la barra de abajo).
        val fila = elegido?.equipo?.firstOrNull { it.clave == nav.detalle }
        HojaInferior(abierta = nav.detalle != null && fila != null, alCerrar = { nav.detalle = null }) {
            if (fila != null) HojaObjeto(elegido, fila, control, nav)
        }
        HojaCompleta(nav.cuentas) { PantallaCuentas(v, control, nav) }
        HojaCompleta(nav.avanzado != null) { nav.avanzado?.let { HojaAvanzada(it, control, nav) } }
        HojasDeCuentasYGrupos(v, control, nav)
        HojaDeElegirBuild(control, nav)
        HojaCompleta(nav.crear != null) { HojaDeCrear(v, control, nav) }
        CapaAviso(nav.aviso)
    }
}

/** Lo de una pestaña nueva entra con opacidad 0 → 1 y translateY de 10 a 0 en 0,35 s. */
@Composable
fun Entrada(clave: Any, duracion: Int = 350, contenido: @Composable () -> Unit) {
    androidx.compose.runtime.key(clave) {
        val a = remember { Animatable(0f) }
        LaunchedEffect(Unit) { a.animateTo(1f, tween(duracion, easing = FastOutSlowInEasing)) }
        Box(Modifier.graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 10.dp.toPx() }) { contenido() }
    }
}

@Composable
private fun SinPersonajes() {
    Texto("Conectando…", letra(14f, 500, ro.tinta3), Modifier.padding(vertical = 24.dp))
}

/** El título de una pestaña (21 en Space Grotesk 700, alto 44) y, a la derecha, una acción. */
@Composable
fun TituloDePestana(texto: String, modifier: Modifier = Modifier, derecha: (@Composable RowScope.() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Texto(texto, cifra(21f, ro.tinta, peso = 700), Modifier.weight(1f), lineas = 1)
        derecha?.invoke(this)
    }
}

/** El rótulo de una sección (MAYÚSCULAS, 12, gris) con un enlace opcional a la derecha. */
@Composable
fun RotuloDeSeccion(texto: String, modifier: Modifier = Modifier, enlace: String? = null, color: Color = ro.tinta2, alTocar: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = 36.dp).padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Texto(texto.uppercase(), letra(12f, 700, color, espacio = 0.08f), Modifier.weight(1f), lineas = 1)
        if (enlace != null && alTocar != null) {
            Texto(enlace, letra(13f, 600, ro.enlace), Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = alTocar)
                .padding(vertical = 10.dp, horizontal = 2.dp), lineas = 1)
        }
    }
}

/** El color del estado: verde cazando, azul apoyando, rojo detenido, ámbar en pausa. */
fun colorDeEstado(e: EstadoPj, c: EsquemaRo): Color = when (e) {
    EstadoPj.CAZANDO -> c.verde
    EstadoPj.DETENIDO -> c.rojo
    EstadoPj.APOYANDO -> c.azul
    EstadoPj.PAUSA -> c.ambar
}

/** El retrato redondo de un personaje: el icono de su clase con un borde del color de su estado. */
@Composable
fun Retrato(icono: String, color: Color, tam: Float = 40f, modifier: Modifier = Modifier) {
    val c = ro
    Box(modifier.size(tam.dp).background(c.superficieAlta, CircleShape).marco(color, CircleShape, 2.dp), contentAlignment = Alignment.Center) {
        Icono(icono, c.tintaSuave, tam * 0.47f)
    }
}

/** Una inicial (o un icono) en un círculo con el borde de [color]: «Necesita tu atención», Actividad y el bot de cada uno. */
@Composable
fun Inicial(texto: String, color: Color, tam: Float = 30f, icono: String? = null) {
    val c = ro
    Box(Modifier.size(tam.dp).background(c.superficieAlta, CircleShape).marco(color, CircleShape, 2.dp), contentAlignment = Alignment.Center) {
        if (icono != null) Icono(icono, c.tinta, tam * 0.5f)
        else Texto(texto, cifra(tam * 0.42f, c.tinta, peso = 700), lineas = 1)
    }
}

/** A cuántos pausaste: los de aquí van todos a la vez y los del otro teléfono (v1.386), cada uno. */
fun cuantosPausaste(v: VistaApp): Int = v.personajes.size + v.deAlla.count { it.pausado }

/** Al lado del nombre de uno que juega en el otro teléfono del grupo (v1.386). */
@Composable
fun MarcaDelOtroTelefono(modifier: Modifier = Modifier, tam: Float = 13f) = Icono("smartphone", ro.tinta3, tam, modifier, descripcion = "En el otro teléfono")

/** «Pausaste a los 4. Siguen conectados.» con «Reanudar». */
@Composable
fun BandaPausa(cuantos: Int, modifier: Modifier = Modifier, alReanudar: () -> Unit) {
    val c = ro
    Row(modifier.fillMaxWidth().background(c.ambar.al(0.12f), redondo(14f)).marco(c.ambar.al(0.4f), redondo(14f)).padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Texto(if (cuantos > 1) "Pausaste a los $cuantos. Siguen conectados." else "Está en pausa. Sigue conectado.", letra(13.5f, 600, c.ambar),
            Modifier.weight(1f))
        Box(Modifier.heightIn(min = 40.dp).presionable(alTocar = alReanudar).background(c.ambar, redondo(10f)).padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center) {
            Texto("Reanudar", letra(13.5f, 700, c.sobreOro), lineas = 1)
        }
    }
}

// ── Barra de abajo ───────────────────────────────────────────────────────────────────────────

/** Las cuatro pestañas (v1.265): la de Inicio lleva cuántas cosas esperan tu atención y la de Actividad, cuántos hallazgos útiles no viste (v1.369). */
@Composable
private fun BarraInferior(pestana: Pestana, atencion: Int, hallazgos: Int, modifier: Modifier, alIr: (Pestana) -> Unit) {
    val c = ro
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.bordeBarra))
        Row(Modifier.fillMaxWidth().height(64.dp).background(c.barra), verticalAlignment = Alignment.CenterVertically) {
            PestanaBarra(Pestana.GRUPO, pestana, atencion, alIr)
            PestanaBarra(Pestana.MAPAS, pestana, 0, alIr)
            PestanaBarra(Pestana.ACTIVIDAD, pestana, hallazgos, alIr, c.verde)
            PestanaBarra(Pestana.AJUSTES, pestana, 0, alIr)
        }
    }
}

@Composable
private fun RowScope.PestanaBarra(p: Pestana, actual: Pestana, numero: Int, alIr: (Pestana) -> Unit, colorNumero: Color = ro.ambar) {
    val c = ro
    // La ficha de un personaje va bajo «Inicio».
    val activa = p == actual || (p == Pestana.GRUPO && actual == Pestana.PERSONAJE)
    val icono by animateColorAsState(if (activa) c.enlace else c.tinta3, tween(250), label = "pestanaIcono")
    val texto by animateColorAsState(if (activa) c.tinta else c.tinta3, tween(250), label = "pestanaTexto")
    Column(Modifier.weight(1f).fillMaxSize().clickable(remember { MutableInteractionSource() }, null) { alIr(p) },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
        Box {
            Icono(p.icono, icono, 22f, descripcion = null)
            if (numero > 0) {
                Box(Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-5).dp).heightIn(min = 17.dp).widthIn(min = 17.dp)
                    .background(colorNumero, CircleShape).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                    Texto(if (numero > 9) "9+" else numero.toString(), cifra(10.5f, c.sobreOro, peso = 700), lineas = 1)
                }
            }
        }
        Texto(p.texto, letra(11.5f, if (activa) 600 else 500, texto), lineas = 1)
    }
}

// ── Aviso y hojas ────────────────────────────────────────────────────────────────────────────

@Composable
fun CapaAviso(estado: EstadoAviso) {
    val c = ro
    val texto = estado.texto
    val dens = LocalDensity.current
    LaunchedEffect(estado.vez) { if (estado.texto != null) { delay(2200); estado.ocultar() } }
    Box(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, bottom = 84.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(texto != null, enter = fadeIn(tween(300)) + slideInVertically(tween(300, easing = CurvaRebote)) { with(dens) { 12.dp.roundToPx() } },
            exit = fadeOut(tween(200))) {
            var ultimo by remember { mutableStateOf("") }
            if (texto != null) ultimo = texto
            Box(Modifier.widthIn(max = 340.dp).sombra(Color.Black.al(0.4f), 30.dp, 10.dp, 14.dp, fondo = c.avisoFondo)
                .background(c.avisoFondo, redondo(14f)).padding(horizontal = 16.dp, vertical = 11.dp)) {
                Texto(ultimo, letra(13.5f, 600, c.avisoTinta, alto = 1.35f), alinear = TextAlign.Center)
            }
        }
    }
}

/**
 * La hoja desde abajo: velo que aparece en 0,25 s y hoja que sube en 0,45 s. Se cierra con el asa, el velo o atrás del sistema (la X la
 * pone cada contenido).
 */
@Composable
fun HojaInferior(abierta: Boolean, alCerrar: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) {
    val c = ro
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(abierta, enter = fadeIn(tween(250)), exit = fadeOut(tween(200))) {
            Box(Modifier.fillMaxSize().background(Color(0xB3050609)).clickable(remember { MutableInteractionSource() }, null, onClick = alCerrar))
        }
        AnimatedVisibility(abierta, modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(450, easing = CurvaHoja)) { it }, exit = slideOutVertically(tween(300)) { it }) {
            val forma = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
            Column(Modifier.fillMaxWidth().heightIn(max = 690.dp)
                .sombra(Color.Black.al(0.55f), 60.dp, (-24).dp, 22.dp, fondo = c.hoja)
                .background(c.hoja, forma).clip(forma).drawBehind {
                    // El borde de arriba (1 dp).
                    drawRect(c.bordeFuerte, size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
                }
                .clickable(remember { MutableInteractionSource() }, null) { }
                .verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, null, onClick = alCerrar).padding(top = 13.dp, bottom = 2.dp),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.size(40.dp, 5.dp).background(c.bordeFuerte, redondo(3f)))
                }
                contenido()
            }
        }
    }
}

/** La hoja a pantalla completa (las cuentas desde la pantalla de conectar, los paneles de «Más ajustes»): sube en 0,4 s sobre el fondo. */
@Composable
fun HojaCompleta(abierta: Boolean, contenido: @Composable () -> Unit) {
    AnimatedVisibility(abierta, enter = slideInVertically(tween(400, easing = CurvaHoja)) { it }, exit = slideOutVertically(tween(300)) { it }) {
        Box(Modifier.fillMaxSize().background(ro.fondo).clickable(remember { MutableInteractionSource() }, null) { }) { contenido() }
    }
}

/** El contenido de una hoja (padding 10/18/24 y gap 16, debajo del asa: el asa ya puso el relleno de arriba, aquí va el gap). */
@Composable
fun CuerpoDeHoja(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = contenido)
}

/** El brillo que recorre un botón (Refinando…): degradado oro → claro → oro, 1 s lineal. */
@Composable
fun brilloQueRecorre(activo: Boolean): Brush? {
    if (!activo) return null
    val c = ro
    val x = vaivenInfinito(1f, 0f, infiniteRepeatable(tween(1000, easing = LinearEasing)), 0.5f, "forja")
    return object : androidx.compose.ui.graphics.ShaderBrush() {
        override fun createShader(size: androidx.compose.ui.geometry.Size): androidx.compose.ui.graphics.Shader {
            val ancho = size.width * 3f
            val inicio = -(ancho - size.width) * (1f - x)
            return androidx.compose.ui.graphics.LinearGradientShader(Offset(inicio, 0f), Offset(inicio + ancho, 0f),
                listOf(c.oro, c.oro, c.oroClaro, c.oro, c.oro), listOf(0f, 0.38f, 0.5f, 0.62f, 1f))
        }
    }
}
