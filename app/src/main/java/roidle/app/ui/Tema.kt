package roidle.app.ui

import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import roidle.app.R

/**
 * Los colores del estilo «noche y oro» (v1.201, el rediseño). Los nombres son los del paquete de diseño. El modo claro (pergamino
 * cálido) está decidido pero sin diseñar: [EsquemaRo] deja lugar para un segundo esquema con los mismos papeles.
 */
@Immutable
data class EsquemaRo(
    val fondo: Color, val fondoBrillo: Color, val barra: Color,
    val superficie: Color, val superficieAlta: Color, val hoja: Color, val deshabilitado: Color,
    val borde: Color, val bordeFuerte: Color, val divisor: Color,
    val tinta: Color, val tintaSuave: Color, val tinta2: Color, val tinta3: Color, val apagado: Color, val apagado2: Color,
    val oro: Color, val sobreOro: Color,
    val verde: Color, val rojo: Color, val azul: Color, val ambar: Color, val lila: Color,
    val avisoFondo: Color, val avisoTinta: Color,
    /** El brillo que recorre el botón «Refinando…». */
    val oroClaro: Color,
    /** El borde del punto de estado de los retratos (recorta el círculo). */
    val anilloPunto: Color,
)

object RoColores {
    val Fondo = Color(0xFF0A0F1E); val FondoBrillo = Color(0xFF1A2546); val Barra = Color(0xFF070B16)
    val Superficie = Color(0xFF121A2E); val SuperficieAlta = Color(0xFF18213A); val Hoja = Color(0xFF10172B); val Deshabilitado = Color(0xFF1A2238)
    val Borde = Color(0xFF26304D); val BordeFuerte = Color(0xFF2F3A5C); val Divisor = Color(0xFF1E2740)
    val Tinta = Color(0xFFF3E9D2); val TintaSuave = Color(0xFFD9CFBA); val Tinta2 = Color(0xFFB5AE9E); val Tinta3 = Color(0xFF8A8CA3)
    val Apagado = Color(0xFF5E6178); val Apagado2 = Color(0xFF4A5373)
    val Oro = Color(0xFFE8BE6A); val SobreOro = Color(0xFF2B1D06)
    val Verde = Color(0xFF7DD3A0); val Rojo = Color(0xFFEF6B63); val Azul = Color(0xFF6EA8FF); val Ambar = Color(0xFFF2A65A); val Lila = Color(0xFFC9A0FF)
}

val EsquemaNoche = EsquemaRo(
    fondo = RoColores.Fondo, fondoBrillo = RoColores.FondoBrillo, barra = RoColores.Barra,
    superficie = RoColores.Superficie, superficieAlta = RoColores.SuperficieAlta, hoja = RoColores.Hoja, deshabilitado = RoColores.Deshabilitado,
    borde = RoColores.Borde, bordeFuerte = RoColores.BordeFuerte, divisor = RoColores.Divisor,
    tinta = RoColores.Tinta, tintaSuave = RoColores.TintaSuave, tinta2 = RoColores.Tinta2, tinta3 = RoColores.Tinta3,
    apagado = RoColores.Apagado, apagado2 = RoColores.Apagado2,
    oro = RoColores.Oro, sobreOro = RoColores.SobreOro,
    verde = RoColores.Verde, rojo = RoColores.Rojo, azul = RoColores.Azul, ambar = RoColores.Ambar, lila = RoColores.Lila,
    avisoFondo = Color(0xFFF3E9D2), avisoTinta = Color(0xFF1A1405),
    oroClaro = Color(0xFFFFF1C9), anilloPunto = Color(0xFF0F1730),
)

val LocalRo = staticCompositionLocalOf { EsquemaNoche }

/** Los colores del esquema en uso: `ro.oro`, `ro.tinta`… */
val ro: EsquemaRo @Composable get() = LocalRo.current

@Composable
fun RoTheme(esquema: EsquemaRo = EsquemaNoche, contenido: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRo provides esquema, content = contenido)
}

/** Un color con transparencia, como los «+ 1F» (12 %) del diseño. */
fun Color.al(alfa: Float): Color = copy(alpha = alfa)
/** El tinte de las píldoras: el color al 12 % (hex + 1F). */
val Color.tinte: Color get() = copy(alpha = 0x1F / 255f)

// ── Letra ────────────────────────────────────────────────────────────────────────────────────────

/** Fredoka 600: cifras y títulos. */
val Fredoka = FontFamily(Font(R.font.fredoka_semibold, FontWeight.SemiBold))
/** Nunito 600 a 900: la interfaz. */
val Nunito = FontFamily(
    Font(R.font.nunito_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold),
    Font(R.font.nunito_extrabold, FontWeight.ExtraBold),
    Font(R.font.nunito_black, FontWeight.Black),
)

private val sinRecorte = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/**
 * Nunito de [tam] sp y peso [peso] (600 a 900). [alto]: interlineado en múltiplos del tamaño (null = el normal de la letra, como el
 * «normal» del diseño). [cifras]: cifras tabulares (los números que cambian). [espacio]: letter-spacing en em (los rótulos, .12).
 */
fun nunito(tam: Float, peso: Int = 800, color: Color = RoColores.Tinta, alto: Float? = null, cifras: Boolean = false, espacio: Float? = null): TextStyle =
    TextStyle(
        fontFamily = Nunito, fontWeight = FontWeight(peso), fontSize = tam.sp, color = color,
        lineHeight = alto?.let { (tam * it).sp } ?: TextUnit.Unspecified,
        lineHeightStyle = if (alto != null) sinRecorte else null,
        fontFeatureSettings = if (cifras) "tnum" else null,
        letterSpacing = espacio?.em ?: TextUnit.Unspecified,
    )

/** Fredoka 600 de [tam] sp ([alto] como en [nunito]). */
fun fredoka(tam: Float, color: Color = RoColores.Tinta, alto: Float? = null, cifras: Boolean = false): TextStyle =
    TextStyle(
        fontFamily = Fredoka, fontWeight = FontWeight.SemiBold, fontSize = tam.sp, color = color,
        lineHeight = alto?.let { (tam * it).sp } ?: TextUnit.Unspecified,
        lineHeightStyle = if (alto != null) sinRecorte else null,
        fontFeatureSettings = if (cifras) "tnum" else null,
    )

/** El rótulo en mayúsculas: Nunito 800 11 con letter-spacing .12em. */
fun rotulo(color: Color = RoColores.Oro): TextStyle = nunito(11f, 800, color, espacio = 0.12f)

/**
 * Sin movimientos que no terminan (latidos, brillos): `true` en las capturas de prueba, que si no avanzan cuadro a cuadro para siempre.
 */
val LocalQuieto = staticCompositionLocalOf { false }

/** Un valor que va y viene sin parar (el brillo del retrato, el latido del refino). Con [LocalQuieto] se queda en [quieto]. */
@Composable
fun vaivenInfinito(desde: Float, hasta: Float, spec: InfiniteRepeatableSpec<Float>, quieto: Float, etiqueta: String): Float {
    if (LocalQuieto.current) return quieto
    val t = rememberInfiniteTransition(label = etiqueta)
    val v by t.animateFloat(desde, hasta, spec, label = etiqueta)
    return v
}
