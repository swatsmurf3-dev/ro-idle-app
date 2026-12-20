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
 * Los colores del diseño «Tablero» (v1.265; antes «noche y oro», v1.201): fondo casi negro y plano, tarjetas apenas más claras, un solo
 * acento (violeta) para lo elegido y lo que se toca, el botón principal claro, y el oro solo para el zeny, el refino y los premios. El
 * estado va siempre con su color: verde bien, ámbar atención, rojo mal, gris apagado. Un segundo esquema (claro) cabría con los mismos papeles.
 */
@Immutable
data class EsquemaRo(
    val fondo: Color, val fondoBrillo: Color, val barra: Color, val bordeBarra: Color,
    val superficie: Color, val superficieAlta: Color, val hoja: Color, val deshabilitado: Color,
    val borde: Color, val bordeFuerte: Color, val divisor: Color,
    val tinta: Color, val tintaSuave: Color, val tinta2: Color, val tinta3: Color, val apagado: Color, val apagado2: Color,
    /** El acento: lo elegido (chips, pestaña, interruptor), los enlaces y los iconos de lo que se toca. */
    val acento: Color,
    /** El fondo de lo elegido (un chip, una opción) y su texto. */
    val acentoFondo: Color, val acentoTinta: Color,
    /** Un enlace en el texto («Ver 2 más», «Límites ›»). */
    val enlace: Color,
    /** El botón principal (claro) y su texto. */
    val boton: Color, val sobreBoton: Color,
    /** El oro: el zeny, el refino («+7») y los premios. [sobreOro]: el texto encima. */
    val oro: Color, val sobreOro: Color,
    val verde: Color, val rojo: Color, val azul: Color, val ambar: Color, val lila: Color, val naranja: Color,
    /** La barra de HP (un rojo más suave que el de «mal»). */
    val vida: Color,
    /** El aviso corto (toast): claro sobre el fondo oscuro. */
    val avisoFondo: Color, val avisoTinta: Color,
    /** El brillo que recorre el botón «Refinando…». */
    val oroClaro: Color,
    /** El borde del punto de estado (recorta el círculo). */
    val anilloPunto: Color,
)

object RoColores {
    val Fondo = Color(0xFF0E1016); val Barra = Color(0xFF12141B); val BordeBarra = Color(0xFF232733)
    val Superficie = Color(0xFF171A23); val SuperficieAlta = Color(0xFF1E2230)
    val Borde = Color(0xFF2A2F3D); val BordeFuerte = Color(0xFF3A4050); val Divisor = Color(0xFF252A37)
    val Tinta = Color(0xFFEEF0F6); val TintaSuave = Color(0xFFD5D9E3); val Tinta2 = Color(0xFFAEB4C3); val Tinta3 = Color(0xFF9CA3B5)
    val Apagado = Color(0xFF7C8396); val Apagado2 = Color(0xFF5F6677)
    val Acento = Color(0xFFA493FF); val AcentoFondo = Color(0xFF2A2547); val AcentoTinta = Color(0xFFE4DEFF); val Enlace = Color(0xFFB9ADFF)
    val Boton = Color(0xFFEEF0F6); val SobreBoton = Color(0xFF0E1016)
    val Oro = Color(0xFFF3C977); val SobreOro = Color(0xFF2B1D06)
    val Verde = Color(0xFF5AD58C); val Rojo = Color(0xFFF36F68); val Azul = Color(0xFF6FA8FF); val Ambar = Color(0xFFF3B54A)
    val Lila = Color(0xFFB9ADFF); val Naranja = Color(0xFFF59A5B); val Vida = Color(0xFFF0857A)
}

val EsquemaNoche = EsquemaRo(
    fondo = RoColores.Fondo, fondoBrillo = RoColores.Fondo, barra = RoColores.Barra, bordeBarra = RoColores.BordeBarra,
    superficie = RoColores.Superficie, superficieAlta = RoColores.SuperficieAlta, hoja = RoColores.Superficie, deshabilitado = RoColores.SuperficieAlta,
    borde = RoColores.Borde, bordeFuerte = RoColores.BordeFuerte, divisor = RoColores.Divisor,
    tinta = RoColores.Tinta, tintaSuave = RoColores.TintaSuave, tinta2 = RoColores.Tinta2, tinta3 = RoColores.Tinta3,
    apagado = RoColores.Apagado, apagado2 = RoColores.Apagado2,
    acento = RoColores.Acento, acentoFondo = RoColores.AcentoFondo, acentoTinta = RoColores.AcentoTinta, enlace = RoColores.Enlace,
    boton = RoColores.Boton, sobreBoton = RoColores.SobreBoton,
    oro = RoColores.Oro, sobreOro = RoColores.SobreOro,
    verde = RoColores.Verde, rojo = RoColores.Rojo, azul = RoColores.Azul, ambar = RoColores.Ambar, lila = RoColores.Lila,
    naranja = RoColores.Naranja, vida = RoColores.Vida,
    avisoFondo = Color(0xFFEEF0F6), avisoTinta = Color(0xFF0E1016),
    oroClaro = Color(0xFFFFF1C9), anilloPunto = RoColores.Superficie,
)

val LocalRo = staticCompositionLocalOf { EsquemaNoche }

/** Los colores del esquema en uso: `ro.acento`, `ro.tinta`… */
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

/** Inter 400 a 700: el texto de la interfaz (v1.265; antes Nunito). */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)
/** Space Grotesk 500 a 700: las cifras y los títulos (v1.265; antes Fredoka). */
val SpaceGrotesk = FontFamily(
    Font(R.font.space_grotesk_medium, FontWeight.Medium),
    Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
    Font(R.font.space_grotesk_bold, FontWeight.Bold),
)

private val sinRecorte = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/**
 * Inter de [tam] sp y peso [peso] (400 a 700). [alto]: interlineado en múltiplos del tamaño (null = el normal de la letra). [cifras]:
 * cifras tabulares (los números que cambian). [espacio]: letter-spacing en em (los rótulos).
 */
fun letra(tam: Float, peso: Int = 600, color: Color = RoColores.Tinta, alto: Float? = null, cifras: Boolean = false, espacio: Float? = null): TextStyle =
    TextStyle(
        fontFamily = Inter, fontWeight = FontWeight(peso.coerceIn(400, 700)), fontSize = tam.sp, color = color,
        lineHeight = alto?.let { (tam * it).sp } ?: TextUnit.Unspecified,
        lineHeightStyle = if (alto != null) sinRecorte else null,
        fontFeatureSettings = if (cifras) "tnum" else null,
        letterSpacing = espacio?.em ?: TextUnit.Unspecified,
    )

/** Space Grotesk de [tam] sp ([alto] y [cifras] como en [letra]; [peso] de 500 a 700): las cifras grandes y los títulos. */
fun cifra(tam: Float, color: Color = RoColores.Tinta, alto: Float? = null, cifras: Boolean = false, peso: Int = 600): TextStyle =
    TextStyle(
        fontFamily = SpaceGrotesk, fontWeight = FontWeight(peso.coerceIn(500, 700)), fontSize = tam.sp, color = color,
        lineHeight = alto?.let { (tam * it).sp } ?: TextUnit.Unspecified,
        lineHeightStyle = if (alto != null) sinRecorte else null,
        fontFeatureSettings = if (cifras) "tnum" else null,
        letterSpacing = (-0.01f).em,
    )

/** El rótulo de una sección, en mayúsculas: Inter 600 11,5 con letter-spacing .08em, gris por omisión. */
fun rotulo(color: Color = RoColores.Tinta3): TextStyle = letra(11.5f, 600, color, espacio = 0.08f)

/**
 * Sin movimientos que no terminan (latidos, brillos): `true` en las capturas de prueba, que si no avanzan cuadro a cuadro para siempre.
 */
val LocalQuieto = staticCompositionLocalOf { false }

/** Un valor que va y viene sin parar (el latido del estado, el brillo del refino). Con [LocalQuieto] se queda en [quieto]. */
@Composable
fun vaivenInfinito(desde: Float, hasta: Float, spec: InfiniteRepeatableSpec<Float>, quieto: Float, etiqueta: String): Float {
    if (LocalQuieto.current) return quieto
    val t = rememberInfiniteTransition(label = etiqueta)
    val v by t.animateFloat(desde, hasta, spec, label = etiqueta)
    return v
}

/** El color de una tier (v1.296, SSS a F): verde las de arriba (SSS, SS, S), ámbar A y B, naranja C y D, rojo F. */
fun colorDeTier(tier: String, c: EsquemaRo): Color = when (tier) {
    "SSS", "SS", "S" -> c.verde
    "A", "B" -> c.ambar
    "C", "D" -> c.naranja
    else -> c.rojo
}
