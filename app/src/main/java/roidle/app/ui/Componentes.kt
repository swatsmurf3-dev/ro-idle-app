package roidle.app.ui

import android.graphics.Paint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity

// ── Curvas del diseño ───────────────────────────────────────────────────────────────────────────

/** Barras: cubic-bezier(.3, 1.2, .4, 1), 0,7 s. */
val CurvaBarra = CubicBezierEasing(0.3f, 1.2f, 0.4f, 1f)
/** Hojas: cubic-bezier(.2, 1, .3, 1). */
val CurvaHoja = CubicBezierEasing(0.2f, 1f, 0.3f, 1f)
/** Con rebote: cubic-bezier(.3, 1.6, .5, 1). */
val CurvaRebote = CubicBezierEasing(0.3f, 1.6f, 0.5f, 1f)
/** El interruptor: cubic-bezier(.3, 1.5, .5, 1). */
val CurvaInterruptor = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)

// ── Texto ───────────────────────────────────────────────────────────────────────────────────────

@Composable
fun Texto(texto: String, estilo: TextStyle, modifier: Modifier = Modifier, lineas: Int = Int.MAX_VALUE, alinear: TextAlign? = null,
          corte: TextOverflow = TextOverflow.Ellipsis) {
    BasicText(texto, modifier.altoDeLinea(estilo, lineas), if (alinear != null) estilo.copy(textAlign = alinear) else estilo, maxLines = lineas,
        overflow = corte, softWrap = lineas != 1)
}

@Composable
fun Texto(texto: AnnotatedString, estilo: TextStyle, modifier: Modifier = Modifier, lineas: Int = Int.MAX_VALUE, alinear: TextAlign? = null) {
    BasicText(texto, modifier.altoDeLinea(estilo, lineas), if (alinear != null) estilo.copy(textAlign = alinear) else estilo, maxLines = lineas,
        overflow = TextOverflow.Ellipsis, softWrap = lineas != 1)
}

/**
 * Una sola línea con interlineado propio mide eso, como el line-height del diseño, aunque la letra sea más alta (Fredoka 32/1.05 o
 * 34/1): la letra va centrada y sin recortar. Android no siempre achica la línea por debajo del alto de la letra.
 */
@Composable
private fun Modifier.altoDeLinea(estilo: TextStyle, lineas: Int): Modifier {
    if (lineas != 1 || !estilo.lineHeight.isSp) return this
    val alto = with(LocalDensity.current) { estilo.lineHeight.toDp() }
    return this.height(alto).wrapContentHeight(Alignment.CenterVertically, unbounded = true)
}

/** «+7 Mandoble» con el «+7» en dorado (sin refino, solo el nombre). */
fun conRefino(refino: Int, nombre: String, oro: Color): AnnotatedString = buildAnnotatedString {
    if (refino > 0) { withStyle(SpanStyle(color = oro)) { append("+$refino") }; append(" ") }
    append(nombre)
}

/** Miles con punto, como en el juego: 1.204.330. */
fun miles(v: Long): String {
    val s = kotlin.math.abs(v).toString()
    val sb = StringBuilder()
    s.forEachIndexed { i, ch -> if (i > 0 && (s.length - i) % 3 == 0) sb.append('.'); sb.append(ch) }
    return (if (v < 0) "−" else "") + sb
}

// ── Formas y sombras ────────────────────────────────────────────────────────────────────────────

fun redondo(r: Float): Shape = RoundedCornerShape(r.dp)
val Pildora: Shape = RoundedCornerShape(999.dp)

/**
 * Sombra de color como el box-shadow del diseño: [desenfoque] en dp, desplazada [dy] y con [extension] (spread). Se dibuja la forma
 * con el color de [fondo] (que la tapa) y la sombra alrededor.
 */
fun Modifier.sombra(color: Color, desenfoque: Dp, dy: Dp = 0.dp, radio: Dp = 0.dp, extension: Dp = 0.dp, fondo: Color = Color.Black,
                    circulo: Boolean = false): Modifier = this.drawBehind {
    val ext = extension.toPx()
    drawIntoCanvas { c ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = fondo.toArgb()
            setShadowLayer(desenfoque.toPx() / 2f, 0f, dy.toPx(), color.toArgb())
        }
        if (circulo) c.nativeCanvas.drawCircle(size.width / 2, size.height / 2, size.minDimension / 2 + ext, p)
        else c.nativeCanvas.drawRoundRect(-ext, -ext, size.width + ext, size.height + ext, radio.toPx() + ext, radio.toPx() + ext, p)
    }
}

/**
 * El borde del diseño (CSS): ocupa lugar, así que el contenido queda [ancho] más adentro y lo que mide el contenido más el relleno crece
 * 2 × [ancho]. Con `.border()` solo, cada tarjeta o botón con borde quedaba 2 dp más chico que en el diseño.
 */
fun Modifier.marco(color: Color, forma: Shape, ancho: Dp = 1.dp): Modifier = this.border(ancho, color, forma).padding(ancho)

/** Un anillo sólido alrededor (el «0 0 0 N color» del diseño). */
fun Modifier.anillo(color: Color, ancho: Dp, circulo: Boolean = true, radio: Dp = 0.dp): Modifier = this.drawBehind {
    val a = ancho.toPx()
    if (circulo) drawCircle(color, radius = size.minDimension / 2 + a)
    else drawRoundRect(color, topLeft = androidx.compose.ui.geometry.Offset(-a, -a),
        size = androidx.compose.ui.geometry.Size(size.width + 2 * a, size.height + 2 * a), cornerRadius = CornerRadius(radio.toPx() + a))
}

// ── Toques ──────────────────────────────────────────────────────────────────────────────────────

/** Tocable sin onda, que se achica a [escala] mientras lo presionas (el «style-active: scale(.97)» del diseño). */
@Composable
fun Modifier.presionable(escala: Float = 0.97f, activo: Boolean = true, alTocar: () -> Unit): Modifier {
    val fuente = remember { MutableInteractionSource() }
    val presionado by fuente.collectIsPressedAsState()
    val s by animateFloatAsState(if (presionado && activo) escala else 1f, tween(150), label = "presion")
    return this.graphicsLayer { scaleX = s; scaleY = s }.clickable(fuente, null, enabled = activo, onClick = alTocar)
}

/** Una fila tocable que se aclara mientras la presionas (el «style-active: background #18213A»). */
@Composable
fun Modifier.filaTocable(fondo: Color = Color.Transparent, alTocar: () -> Unit): Modifier {
    val fuente = remember { MutableInteractionSource() }
    val presionado by fuente.collectIsPressedAsState()
    val c by animateColorAsState(if (presionado) ro.superficieAlta else fondo, tween(200), label = "fila")
    return this.background(c).clickable(fuente, null, onClick = alTocar)
}

// ── Piezas ──────────────────────────────────────────────────────────────────────────────────────

/** El rombo de 7×7 del límite automático del refino. */
@Composable
fun Rombo(color: Color = ro.oro, tam: Float = 7f, modifier: Modifier = Modifier) {
    Box(modifier.size(tam.dp).rotate(45f).background(color))
}

/**
 * El título de una pantalla o de una hoja (v1.265, «Tablero»: solo el título en Space Grotesk, sin el rombo ni la raya de antes) y, a la
 * derecha, un dato o una acción. [tam]: el del diseño de antes (32 el nombre, 28 las pantallas, 24 las subsecciones), un poco más chico.
 */
@Composable
fun TituloOrnamental(texto: String, tam: Float = 28f, modifier: Modifier = Modifier, derecha: (@Composable RowScope.() -> Unit)? = null) {
    val c = ro
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Texto(texto, cifra(tam * 0.82f, c.tinta, alto = 1.1f, peso = 700), Modifier.weight(1f), lineas = 1, corte = TextOverflow.Ellipsis)
        derecha?.invoke(this)
    }
}

/** Una tarjeta: fondo, borde de 1 y radio. [contenido] va en una columna con [relleno] y [espacio]. */
@Composable
fun Tarjeta(modifier: Modifier = Modifier, radio: Float = 16f, borde: Color = ro.borde, fondo: Color = ro.superficie, degradado: Boolean = false,
            relleno: PaddingValues = PaddingValues(16.dp), espacio: Float = 0f, contenido: @Composable ColumnScope.() -> Unit) {
    val forma = redondo(radio.coerceAtMost(16f))
    // v1.265: plana (el degradado de antes ya no va: [degradado] queda por las llamadas).
    val fondoM = Modifier.background(fondo, forma)
    Column(modifier.then(fondoM).marco(borde, forma).clip(forma).padding(relleno), verticalArrangement = Arrangement.spacedBy(espacio.dp), content = contenido)
}

/** Una tarjeta-lista (radio 18): las filas van una debajo de otra con un separador. */
@Composable
fun TarjetaLista(modifier: Modifier = Modifier, radio: Float = 16f, borde: Color = ro.borde, contenido: @Composable ColumnScope.() -> Unit) {
    val forma = redondo(radio.coerceAtMost(16f))
    Column(modifier.fillMaxWidth().background(ro.superficie, forma).marco(borde, forma).clip(forma), content = contenido)
}

/** El separador de 1 dp de las filas (va debajo de cada una, como el border-bottom del diseño). */
@Composable
fun Separador() { Box(Modifier.fillMaxWidth().height(1.dp).background(ro.divisor)) }

/** Una píldora con el texto del color y el fondo al 12 %. */
@Composable
fun PildoraTexto(texto: String, color: Color, modifier: Modifier = Modifier, tam: Float = 11.5f, fondo: Color = color.tinte,
                 relleno: PaddingValues = PaddingValues(horizontal = 9.dp, vertical = 4.dp), anchoMin: Dp = 0.dp) {
    Box(modifier.background(fondo, Pildora).then(if (anchoMin > 0.dp) Modifier.widthIn(min = anchoMin) else Modifier).padding(relleno),
        contentAlignment = Alignment.Center) {
        Texto(texto, letra(tam, 600, color), lineas = 1, alinear = TextAlign.Center)
    }
}

/** Un chip de filtro o de lente (Estado · Misiones · …): elegido, violeta; si no, la tarjeta con su borde. */
@Composable
fun Chip(texto: String, activo: Boolean, modifier: Modifier = Modifier, relleno: PaddingValues = PaddingValues(horizontal = 15.dp, vertical = 10.dp),
         alTocar: () -> Unit) {
    val c = ro
    val fondo by animateColorAsState(if (activo) c.acentoFondo else c.superficie, tween(250), label = "chipFondo")
    val borde by animateColorAsState(if (activo) c.acento else c.borde, tween(250), label = "chipBorde")
    val tinta by animateColorAsState(if (activo) c.acentoTinta else c.tintaSuave, tween(250), label = "chipTinta")
    Box(modifier.heightIn(min = 40.dp).background(fondo, Pildora).marco(borde, Pildora).clip(Pildora)
        .clickable(remember { MutableInteractionSource() }, null, onClick = alTocar).padding(relleno), contentAlignment = Alignment.Center) {
        Texto(texto, letra(13.5f, if (activo) 600 else 500, tinta), lineas = 1)
    }
}

/** Lo que ahora no se cambia aquí: más suave y dicho así por TalkBack. Tocarlo sigue diciendo por qué. */
fun Modifier.activo(si: Boolean): Modifier = if (si) this else this.alpha(0.45f).semantics { disabled() }

/** El control segmentado (EXP · Zeny · Objeto · Mejora; Apagado · Me pregunta · Automático…). [activo]: se cambia aquí ([Modifier.activo]). */
@Composable
fun ControlSegmentado(opciones: List<String>, elegida: Int, modifier: Modifier = Modifier, tam: Float = 13.5f, pesoInactivo: Int = 500, lineas: Int = 1,
                      activo: Boolean = true, alElegir: (Int) -> Unit) {
    val c = ro
    Row(modifier.activo(activo).fillMaxWidth().background(c.superficie, redondo(14f)).marco(c.borde, redondo(14f)).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        opciones.forEachIndexed { i, t ->
            val activa = i == elegida
            val fondo by animateColorAsState(if (activa) c.acentoFondo else Color.Transparent, tween(250), label = "segFondo")
            val tinta by animateColorAsState(if (activa) c.acentoTinta else c.tinta2, tween(250), label = "segTinta")
            Box(Modifier.weight(1f).heightIn(min = 42.dp).background(fondo, redondo(11f)).clip(redondo(11f))
                .clickable(remember { MutableInteractionSource() }, null) { alElegir(i) }, contentAlignment = Alignment.Center) {
                Texto(t, letra(tam, if (activa) 600 else pesoInactivo, tinta), lineas = lineas, alinear = TextAlign.Center)
            }
        }
    }
}

/** El interruptor: carril de 50×30 y perilla de 24 que se desplaza 20 con rebote. [activo]: se cambia aquí ([Modifier.activo]). */
@Composable
fun Interruptor(encendido: Boolean, modifier: Modifier = Modifier, activo: Boolean = true, alCambiar: (Boolean) -> Unit) {
    val c = ro
    val fondo by animateColorAsState(if (encendido) c.acento else c.borde, tween(250), label = "intFondo")
    val perilla by animateColorAsState(if (encendido) c.fondo else c.tinta3, tween(250), label = "intPerilla")
    val x by animateDpAsState(if (encendido) 20.dp else 0.dp, tween(300, easing = CurvaInterruptor), label = "intX")
    Box(modifier.activo(activo).size(50.dp, 30.dp).background(fondo, redondo(15f)).clip(redondo(15f))
        .clickable(remember { MutableInteractionSource() }, null) { alCambiar(!encendido) }.padding(3.dp)) {
        Box(Modifier.offset(x = x).size(24.dp).background(perilla, CircleShape))
    }
}

/** Una barra con carril: el relleno ([color] o [degradado]) cambia de largo en 0,7 s con rebote. */
@Composable
fun Barra(fraccion: Float, modifier: Modifier = Modifier, alto: Float = 10f, radio: Float = alto / 2f, color: Color = ro.acento,
          degradado: List<Color>? = null, carril: Color = ro.borde, duracion: Int = 700, curva: androidx.compose.animation.core.Easing = CurvaBarra,
          redondoRelleno: Boolean = true) {
    val f by animateFloatAsState(fraccion.coerceIn(0f, 1f), tween(duracion, easing = curva), label = "barra")
    val forma = redondo(radio)
    Box(modifier.fillMaxWidth().height(alto.dp).background(carril, forma).clip(forma)) {
        val rell = Modifier.fillMaxHeight().fillMaxWidth(f.coerceIn(0f, 1.05f).coerceAtMost(1f))
        val fondo = if (degradado != null) Modifier.background(Brush.horizontalGradient(degradado), if (redondoRelleno) forma else redondo(0f))
            else Modifier.background(color, if (redondoRelleno) forma else redondo(0f))
        Box(rell.then(fondo))
    }
}

// ── Botones ─────────────────────────────────────────────────────────────────────────────────────

/** El botón principal (v1.265: claro con el texto oscuro; antes dorado): la acción que se espera («Hazlo», «Entregar», «Ir a cazar aquí»). */
@Composable
fun BotonPrincipal(texto: String, modifier: Modifier = Modifier, alto: Float = 48f, radio: Float = 12f, tam: Float = 14.5f, activo: Boolean = true,
                   alTocar: () -> Unit) {
    val c = ro
    Box(modifier.heightIn(min = alto.dp).presionable(activo = activo, alTocar = alTocar).background(if (activo) c.boton else c.deshabilitado, redondo(radio))
        .padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Texto(texto, letra(tam, 600, if (activo) c.sobreBoton else c.tinta3), lineas = 1, alinear = TextAlign.Center)
    }
}

/** El botón secundario: borde #2F3A5C y texto claro. */
@Composable
fun BotonSecundario(texto: String, modifier: Modifier = Modifier, alto: Float = 0f, radio: Float = 12f, tam: Float = 13f,
                    relleno: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp), icono: String? = null, alTocar: () -> Unit) {
    val c = ro
    Row(modifier.then(if (alto > 0) Modifier.heightIn(min = (alto + 2).dp) else Modifier).presionable(alTocar = alTocar)
        .marco(c.bordeFuerte, redondo(radio)).padding(relleno),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
        if (icono != null) Icono(icono, c.tinta, 16f)
        Texto(texto, letra(tam, 600, c.tinta), lineas = 1)
    }
}

/** El botón delineado (dorado por omisión; rojo para «Desconectar a todos»). */
@Composable
fun BotonDelineado(texto: String, modifier: Modifier = Modifier, color: Color = ro.acento, borde: Color = color.al(0.6f), alto: Float = 48f,
                   radio: Float = 14f, tam: Float = 15f, alTocar: () -> Unit) {
    Box(modifier.heightIn(min = (alto + 2).dp).presionable(alTocar = alTocar).marco(borde, redondo(radio)).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center) {
        Texto(texto, letra(tam, 600, color), lineas = 2, alinear = TextAlign.Center)
    }
}

/** Un botón cuadrado de 44×44 (46 con el borde, como en el diseño) con un icono (cerrar, quitar). */
@Composable
fun BotonIcono(icono: String, modifier: Modifier = Modifier, borde: Color = ro.borde, color: Color = ro.tinta2, tam: Float = 20f, fondo: Color = Color.Transparent,
               descripcion: String? = null, alTocar: () -> Unit) {
    Box(modifier.size(46.dp).presionable(0.92f, alTocar = alTocar).background(fondo, redondo(14f)).marco(borde, redondo(14f)),
        contentAlignment = Alignment.Center) {
        Icono(icono, color, tam, descripcion = descripcion)
    }
}

/** Un hueco de [dp]. */
@Composable fun Hueco(dp: Float) { Spacer(Modifier.size(dp.dp)) }

/** Una caja que ocupa el ancho y centra su contenido. */
@Composable
fun Centrado(modifier: Modifier = Modifier, contenido: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center, content = contenido)
}

/** Los tiers de una build (v1.298): «Sola S · En pareja SS · En grupo SSS», cada tier en su color (los de la guía). */
@Composable
fun FilaDeTiers(t: TiersVista, modifier: Modifier = Modifier) {
    val c = ro
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("Sola" to t.sola, "En pareja" to t.enPareja, "En grupo" to t.enGrupo).forEachIndexed { i, (que, tier) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Texto(que, letra(11.5f, 500, c.tinta3), lineas = 1)
                PildoraTexto(tier, colorDeTier(tier, c), tam = 11f, relleno = PaddingValues(horizontal = 7.dp, vertical = 2.dp))
                // v1.300: con otros supuestos (el riesgo, el refino) cambia más de un tier.
                if (t.firmes.getOrElse(i) { true } == false) Texto("≈", letra(12f, 700, c.tinta3), lineas = 1)
            }
        }
    }
}
