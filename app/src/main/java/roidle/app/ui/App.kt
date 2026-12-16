package roidle.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Las pestañas. GRUPO es la de inicio (v1.250): todos de un vistazo. PERSONAJE es la ficha de uno (se abre tocándolo en Grupo o en los
 * retratos de arriba) y en la barra de abajo va bajo «Grupo».
 */
enum class Pestana(val texto: String, val icono: String) {
    GRUPO("Grupo", "users"), PERSONAJE("Personaje", "shield"), MAPAS("Mapas", "map"), BOT("Bot", "bot"), REGISTRO("Registro", "scroll-text")
}

enum class Seccion(val texto: String) { RESUMEN("Resumen"), EQUIPO("Equipo"), BUILD("Build"), HABILIDADES("Habilidades"), MOCHILA("Mochila"), MISIONES("Misiones") }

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

/** Dónde está el usuario: personaje elegido, pestaña, sección, mapas y hojas abiertas. */
@Stable
class EstadoNav {
    var elegido by mutableStateOf<String?>(null)
    var pestana by mutableStateOf(Pestana.GRUPO)
    var seccion by mutableStateOf(Seccion.RESUMEN)
    /** La parte de Grupo (Resumen, Misiones, Combate). */
    var seccionGrupo by mutableStateOf(SeccionGrupo.RESUMEN)
    /** La parte de Bot (v1.258): 0 Lo que hace la app · 1 Bot del juego. */
    var seccionBot by mutableIntStateOf(0)
    /** Grupo › Misiones de uno solo (su clave); null = de todos. */
    var filtroMisiones by mutableStateOf<String?>(null)
    var meta by mutableStateOf(MetaMapa.EXP)
    var mapaAbierto by mutableIntStateOf(0)
    var busqueda by mutableStateOf("")
    var objeto by mutableStateOf<ObjetoBuscable?>(null)
    var objetoAbierto by mutableIntStateOf(0)
    /** La fila del equipo abierta en la hoja de detalle. */
    var detalle by mutableStateOf<String?>(null)
    var cuentas by mutableStateOf(false)
    /** «Crear personaje» abierto en la pantalla de conectar (v1.256). */
    var crearPersonaje by mutableStateOf(false)
    /** «Crear cuenta» abierto en la pantalla de conectar (v1.259). */
    var crearCuenta by mutableStateOf(false)
    /** La cuenta creada abierta en «Cuentas creadas con la app» (su id; 0 = ninguna). */
    var cuentaCreadaAbierta by mutableLongStateOf(0L)
    /** La cuenta abierta en Cuentas, con su usuario y su contraseña para copiar (su clave: «p», «a0»…; v1.261). */
    var cuentaAbierta by mutableStateOf<String?>(null)
    /** Las cuentas de lo copiado, para elegir cuál va a los campos de la pantalla de inicio (v1.261; vacía = no se elige). */
    var copiadas by mutableStateOf<List<CredencialVista>>(emptyList())
    var avanzado by mutableStateOf<Avanzado?>(null)
    var elegirBuild by mutableStateOf(false)
    val aviso = EstadoAviso()
    /** Hasta dónde bajaste en la pestaña (vuelve arriba al cambiar de pestaña). */
    val scroll = androidx.compose.foundation.ScrollState(0)

    fun ir(p: Pestana) { pestana = p }
    /** La ficha de [clave] (desde Grupo o un retrato), en [s] si se dice. */
    fun verPersonaje(clave: String, s: Seccion? = null) { elegido = clave; detalle = null; if (s != null) seccion = s; pestana = Pestana.PERSONAJE }
    /** Mapas › Objeto con [o] ya elegido (desde «Buscar dónde cae…»). */
    fun buscarObjeto(o: ObjetoBuscable) { detalle = null; meta = MetaMapa.OBJETO; objeto = o; busqueda = ""; objetoAbierto = 0; pestana = Pestana.MAPAS }
}

/** La app entera: cabecera con los retratos, la pestaña, la barra de abajo, las hojas y el aviso. */
@Composable
fun RoApp(control: ControlUi, nav: EstadoNav = remember { EstadoNav() }) {
    val v = control.vista
    val c = ro
    if (!v.activa && v.personajes.isEmpty()) {
        BackHandler(enabled = nav.cuentas || nav.avanzado != null) { if (nav.avanzado != null) nav.avanzado = null else nav.cuentas = false }
        Box(Modifier.fillMaxSize().background(c.fondo)) {
            PantallaConectar(control, nav)
            HojaCompleta(nav.cuentas) { PantallaCuentas(v, control, nav) }
            HojaCompleta(nav.avanzado != null) { nav.avanzado?.let { HojaAvanzada(it, control, nav) } }
            CapaAviso(nav.aviso)
        }
        return
    }
    val elegido = v.personajes.firstOrNull { it.clave == nav.elegido } ?: v.personajes.firstOrNull()
    val scroll = nav.scroll
    LaunchedEffect(nav.pestana, nav.cuentas) { scroll.scrollTo(0) }
    BackHandler(enabled = nav.detalle != null || nav.cuentas || nav.avanzado != null || nav.elegirBuild || nav.pestana != Pestana.GRUPO) {
        when {
            nav.avanzado != null -> nav.avanzado = null
            nav.detalle != null -> nav.detalle = null
            nav.elegirBuild -> nav.elegirBuild = false
            nav.cuentas -> nav.cuentas = false
            else -> nav.pestana = Pestana.GRUPO
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(c.fondo)) {
        val altoVista = maxHeight
        val dens = LocalDensity.current
        Column(Modifier.fillMaxSize().verticalScroll(scroll).drawBehind {
            // radial-gradient(130% 42% at 50% 0%, #1A2546 0%, #0A0F1E 60%): una elipse arriba al centro.
            val rx = size.width * 1.3f
            val ry = with(dens) { altoVista.toPx() } * 0.42f
            scale(1f, ry / rx, pivot = Offset(size.width / 2, 0f)) {
                drawCircle(Brush.radialGradient(0f to c.fondoBrillo, 0.6f to c.fondo, center = Offset(size.width / 2, 0f), radius = rx),
                    radius = rx, center = Offset(size.width / 2, 0f))
            }
        }) {
            // En Grupo no hay uno elegido: el retrato abre su ficha. En Mapas y Bot solo lo elige (lo de esa pestaña pasa a ser de él).
            val soloElige = nav.pestana == Pestana.MAPAS || nav.pestana == Pestana.BOT
            Cabecera(v, elegido?.clave?.takeIf { nav.pestana != Pestana.GRUPO && nav.pestana != Pestana.REGISTRO },
                alElegir = { if (soloElige) { nav.elegido = it; nav.detalle = null } else nav.verPersonaje(it) }, alAbrirCuentas = { nav.cuentas = true })
            AnimatedVisibility(v.pausados, enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 4 }, exit = fadeOut(tween(200))) {
                BandaPausa { nav.aviso.mostrar(control.pausarTodo(false)) }
            }
            Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 20.dp)) {
                Entrada(nav.pestana) {
                    when (nav.pestana) {
                        Pestana.GRUPO -> if (v.personajes.isNotEmpty()) PantallaGrupo(v, control, nav) else SinPersonajes()
                        Pestana.PERSONAJE -> if (elegido != null) PantallaPersonaje(elegido, v.pausados, control, nav) else SinPersonajes()
                        Pestana.MAPAS -> PantallaMapas(elegido, control, nav)
                        Pestana.BOT -> PantallaBot(v, elegido, control, nav)
                        Pestana.REGISTRO -> PantallaRegistro(v, control, nav)
                    }
                }
            }
            Spacer(Modifier.height(72.dp))
        }
        BarraInferior(nav.pestana, v.pausados, Modifier.align(Alignment.BottomCenter), alIr = { nav.ir(it) },
            alPausar = { nav.aviso.mostrar(control.pausarTodo(!v.pausados)) })
        // La hoja de detalle del objeto (tapa la barra de abajo).
        val fila = elegido?.equipo?.firstOrNull { it.clave == nav.detalle }
        HojaInferior(abierta = nav.detalle != null && fila != null, alCerrar = { nav.detalle = null }) {
            if (fila != null) HojaObjeto(elegido, fila, control, nav)
        }
        HojaInferior(abierta = nav.elegirBuild && elegido != null, alCerrar = { nav.elegirBuild = false }) {
            if (elegido != null) HojaBuilds(elegido, control, nav)
        }
        HojaCompleta(nav.cuentas) { PantallaCuentas(v, control, nav) }
        HojaCompleta(nav.avanzado != null) { nav.avanzado?.let { HojaAvanzada(it, control, nav) } }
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
    Texto("Conectando…", nunito(14f, 700, ro.tinta3), Modifier.padding(vertical = 24.dp))
}

// ── Cabecera ─────────────────────────────────────────────────────────────────────────────────

@Composable
private fun Cabecera(v: VistaApp, elegido: String?, alElegir: (String) -> Unit, alAbrirCuentas: () -> Unit) {
    val c = ro
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val caben = v.personajes.size * 74 <= maxWidth.value
            val fila = if (caben) Modifier.fillMaxWidth() else Modifier.horizontalScroll(rememberScrollState())
            Row(fila, horizontalArrangement = if (caben) Arrangement.SpaceBetween else Arrangement.spacedBy(2.dp)) {
                v.personajes.forEach { p ->
                    Retrato(p, p.clave == elegido, if (v.pausados && p.conectado) EstadoPj.PAUSA else p.estado) { alElegir(p.clave) }
                }
            }
        }
        Box(Modifier.padding(top = 10.dp).size(46.dp).presionable(0.92f, alTocar = alAbrirCuentas).background(c.superficie, redondo(14f))
            .marco(c.borde, redondo(14f)), contentAlignment = Alignment.Center) {
            Icono("settings", c.tinta2, 20f, descripcion = "Cuentas")
        }
    }
}

fun colorDeEstado(e: EstadoPj, c: EsquemaRo): Color = when (e) {
    EstadoPj.CAZANDO -> c.verde
    EstadoPj.DETENIDO -> c.rojo
    EstadoPj.APOYANDO -> c.azul
    EstadoPj.PAUSA -> c.ambar
}

@Composable
private fun Retrato(p: VistaPersonaje, activo: Boolean, estado: EstadoPj, alTocar: () -> Unit) {
    val c = ro
    val escala by animateFloatAsState(if (activo) 1.06f else 1f, tween(350, easing = CurvaRebote), label = "retrato")
    val borde by animateColorAsState(if (activo) c.oro else c.borde, tween(300), label = "retratoBorde")
    val nombre by animateColorAsState(if (activo) c.tinta else c.tinta3, tween(300), label = "retratoNombre")
    val t = vaivenInfinito(0f, 1f, infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), 0.5f, "brillo")
    Column(Modifier.width(74.dp).padding(top = 4.dp).clickable(remember { MutableInteractionSource() }, null, onClick = alTocar),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val ancho = if (activo) 2.dp else 1.dp
        Box(Modifier.size(58.dp).scale(escala)
            .then(if (activo) Modifier
                .sombra(c.oro.al(0.16f + 0.16f * t), (22 + 8 * t).dp, 6.dp, circulo = true, fondo = c.superficie)
                .anillo(c.oro.al(0.14f + 0.08f * t), (4 + 2 * t).dp) else Modifier)) {
            Box(Modifier.matchParentSize().background(c.superficie, CircleShape).border(ancho, borde, CircleShape), contentAlignment = Alignment.Center) {
                Icono(p.icono, if (activo) c.oro else c.tinta3, 26f)
            }
            // El punto va encima del borde (right 0 / bottom 2 desde adentro del borde, como el position:absolute del diseño).
            Box(Modifier.align(Alignment.BottomEnd).padding(end = ancho, bottom = ancho + 2.dp).size(13.dp).anillo(c.anilloPunto, 3.dp)
                .background(colorDeEstado(estado, c), CircleShape))
        }
        Texto(p.nombre, nunito(13f, 800, nombre), lineas = 1, alinear = TextAlign.Center)
    }
}

@Composable
private fun BandaPausa(alReanudar: () -> Unit) {
    val c = ro
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth().background(c.ambar.al(0.12f), redondo(14f))
        .marco(c.ambar.al(0.4f), redondo(14f)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Texto("Pausaste a todos. Siguen conectados.", nunito(14f, 800, c.ambar), Modifier.weight(1f))
        Box(Modifier.presionable(alTocar = alReanudar).background(c.ambar, redondo(10f)).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Texto("Reanudar", nunito(13f, 800, c.sobreOro), lineas = 1)
        }
    }
}

// ── Barra de abajo ───────────────────────────────────────────────────────────────────────────

@Composable
private fun BarraInferior(pestana: Pestana, pausados: Boolean, modifier: Modifier, alIr: (Pestana) -> Unit, alPausar: () -> Unit) {
    val c = ro
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.divisor))
        Row(Modifier.fillMaxWidth().background(c.barra).padding(start = 6.dp, end = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
            PestanaBarra(Pestana.GRUPO, pestana, alIr)
            PestanaBarra(Pestana.MAPAS, pestana, alIr)
            BotonPausa(pausados, alPausar)
            PestanaBarra(Pestana.BOT, pestana, alIr)
            PestanaBarra(Pestana.REGISTRO, pestana, alIr)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.PestanaBarra(p: Pestana, actual: Pestana, alIr: (Pestana) -> Unit) {
    val c = ro
    // La ficha de un personaje va bajo «Grupo».
    val activa = p == actual || (p == Pestana.GRUPO && actual == Pestana.PERSONAJE)
    val color by animateColorAsState(if (activa) c.oro else c.tinta3, tween(250), label = "pestana")
    val barra by animateColorAsState(if (activa) c.oro else Color.Transparent, tween(250), label = "pestanaBarra")
    Column(Modifier.weight(1f).heightIn(min = 56.dp).clickable(remember { MutableInteractionSource() }, null) { alIr(p) }.padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(26.dp, 3.dp).background(barra, RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)))
        Icono(p.icono, color, 22f, Modifier.padding(top = 5.dp))
        Texto(p.texto, nunito(11.5f, if (activa) 800 else 700, color), lineas = 1)
    }
}

@Composable
private fun BotonPausa(pausados: Boolean, alTocar: () -> Unit) {
    val c = ro
    val fondo by animateColorAsState(if (pausados) c.ambar else c.oro, tween(300), label = "pausa")
    val fuente = remember { MutableInteractionSource() }
    val presionado by fuente.collectIsPressedAsState()
    val s by animateFloatAsState(if (presionado) 0.92f else 1f, tween(200), label = "pausaPresion")
    Column(Modifier.width(88.dp).clickable(fuente, null, onClick = alTocar).padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier
            .layout { m, k -> val p = m.measure(k); layout(p.width, p.height - 28.dp.roundToPx()) { p.place(0, -28.dp.roundToPx()) } }
            .graphicsLayer { scaleX = s; scaleY = s }
            .sombra(c.oro.al(0.32f), 26.dp, 8.dp, circulo = true, fondo = fondo)
            .anillo(c.barra, 5.dp)
            .size(60.dp).background(fondo, CircleShape), contentAlignment = Alignment.Center) {
            Icono(if (pausados) "play" else "pause", c.sobreOro, 26f, descripcion = if (pausados) "Reanudar" else "Pausar todo")
        }
        Texto(if (pausados) "Reanudar" else "Pausar todo", nunito(11f, 800, fondo), lineas = 1)
    }
}

// ── Aviso y hojas ────────────────────────────────────────────────────────────────────────────

@Composable
fun CapaAviso(estado: EstadoAviso) {
    val c = ro
    val texto = estado.texto
    val dens = LocalDensity.current
    LaunchedEffect(estado.vez) { if (estado.texto != null) { delay(2200); estado.ocultar() } }
    Box(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, bottom = 92.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(texto != null, enter = fadeIn(tween(300)) + slideInVertically(tween(300, easing = CurvaRebote)) { with(dens) { 12.dp.roundToPx() } },
            exit = fadeOut(tween(200))) {
            var ultimo by remember { mutableStateOf("") }
            if (texto != null) ultimo = texto
            Box(Modifier.widthIn(max = 320.dp).sombra(Color.Black.al(0.4f), 30.dp, 10.dp, 14.dp, fondo = c.avisoFondo)
                .background(c.avisoFondo, redondo(14f)).padding(horizontal = 16.dp, vertical = 11.dp)) {
                Texto(ultimo, nunito(13.5f, 800, c.avisoTinta, alto = 1.35f), alinear = TextAlign.Center)
            }
        }
    }
}

/**
 * La hoja desde abajo: velo rgba(3,6,14,.68) que aparece en 0,25 s y hoja que sube en 0,45 s. Se cierra con el asa, el velo o
 * atrás del sistema (la X la pone cada contenido).
 */
@Composable
fun HojaInferior(abierta: Boolean, alCerrar: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) {
    val c = ro
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(abierta, enter = fadeIn(tween(250)), exit = fadeOut(tween(200))) {
            Box(Modifier.fillMaxSize().background(Color(0xAD03060E)).clickable(remember { MutableInteractionSource() }, null, onClick = alCerrar))
        }
        AnimatedVisibility(abierta, modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(450, easing = CurvaHoja)) { it }, exit = slideOutVertically(tween(300)) { it }) {
            val forma = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
            Column(Modifier.fillMaxWidth().heightIn(max = 690.dp)
                .sombra(Color.Black.al(0.55f), 60.dp, (-24).dp, 26.dp, fondo = c.hoja)
                .background(c.hoja, forma).clip(forma).drawBehind {
                    // El borde de arriba (1 dp dorado al 40 %).
                    drawRect(c.oro.al(0.4f), size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx()))
                }
                .clickable(remember { MutableInteractionSource() }, null) { }
                .verticalScroll(rememberScrollState())) {
                // Borde de arriba (1) + relleno de la hoja (10) + relleno del asa (2).
                Box(Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, null, onClick = alCerrar).padding(top = 13.dp, bottom = 2.dp),
                    contentAlignment = Alignment.Center) {
                    Box(Modifier.size(40.dp, 5.dp).background(c.bordeFuerte, redondo(3f)))
                }
                contenido()
            }
        }
    }
}

/** La hoja a pantalla completa (Cuentas): sube en 0,4 s sobre el fondo. */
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
