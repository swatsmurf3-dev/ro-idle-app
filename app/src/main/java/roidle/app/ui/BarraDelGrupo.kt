package roidle.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first

/** Hasta cuántos marcos (con «Todos») caben a lo ancho; con más, la barra se desliza (v1.270). */
private const val MARCOS_A_LO_ANCHO = 5
/** El ancho de cada marco cuando la barra se desliza (el de «Todos» y el de cada personaje), el espacio entre ellos y el borde. */
private const val ANCHO_TODOS = 56
private const val ANCHO_MARCO = 64
private const val ENTRE_MARCOS = 4
private const val BORDE = 10

/**
 * La barra del grupo (v1.270, «Foco»), fija arriba en Grupo y en la ficha, como la ventana del grupo del juego: «Todos» (el tablero) y
 * cada personaje con el color de su estado en el retrato, su HP debajo, un punto si algo espera tu atención (rojo parado, ámbar un aviso,
 * verde misiones para entregar) y, con varios grupos o cuentas solas (v1.292), el número de su grupo o la marca de «sola». Un toque abre su ficha en la
 * parte que estabas mirando (para comparar lo mismo de uno y de otro); «Todos» vuelve al tablero. Antes, para pasar de uno a otro había
 * que subir hasta los botones de arriba de la ficha o volver a Grupo.
 */
@Composable
fun BarraDelGrupo(v: VistaApp, nav: EstadoNav, modifier: Modifier = Modifier) {
    val c = ro
    val enGrupo = nav.pestana == Pestana.GRUPO
    val elegido = if (enGrupo) null else (v.todos.firstOrNull { it.clave == nav.elegido } ?: v.personajes.firstOrNull())?.clave
    val desliza = v.todos.size + 1 > MARCOS_A_LO_ANCHO
    val scroll = rememberScrollState()
    val densidad = LocalDensity.current
    // Deslizándose, el elegido (también desde el tablero o un aviso) queda a la vista, al medio si se puede.
    LaunchedEffect(elegido, desliza) {
        val i = v.todos.indexOfFirst { it.clave == elegido }
        if (!desliza || i < 0) return@LaunchedEffect
        // Al abrir, hasta que la barra se mida no se sabe su ancho.
        val ancho = snapshotFlow { scroll.viewportSize }.first { it > 0 }
        val centro = with(densidad) { (BORDE + ANCHO_TODOS + ENTRE_MARCOS + (ANCHO_MARCO + ENTRE_MARCOS) * i + ANCHO_MARCO / 2).dp.roundToPx() }
        scroll.animateScrollTo((centro - ancho / 2).coerceIn(0, scroll.maxValue))
    }
    Column(modifier.fillMaxWidth().background(c.fondo)) {
        Row(Modifier.fillMaxWidth().then(if (desliza) Modifier.horizontalScroll(scroll) else Modifier)
            .padding(start = BORDE.dp, end = BORDE.dp, top = 6.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(ENTRE_MARCOS.dp)) {
            val tam = if (desliza) Modifier.width(ANCHO_MARCO.dp) else Modifier.weight(1f)
            MarcoDeTodos(cosasDeAtencion(v, nav.vistos).size, enGrupo, if (desliza) Modifier.width(ANCHO_TODOS.dp) else Modifier.weight(0.85f)) {
                nav.ir(Pestana.GRUPO)
            }
            val varias = seccionesDe(v).size > 1
            v.todos.forEach { p ->
                MarcoDePersonaje(v, p, p.clave == elegido, varias, tam) {
                    nav.detalle = null
                    nav.verPersonaje(p.clave)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.bordeBarra))
    }
}

/** «Todos»: el tablero de Grupo, con cuántas cosas esperan tu atención. */
@Composable
private fun MarcoDeTodos(atencion: Int, elegido: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = ro
    MarcoBase(elegido, if (atencion > 0) "Todos: $atencion cosas esperan tu atención" else "Todos", modifier, alTocar) {
        Box {
            Box(Modifier.size(32.dp).background(c.superficieAlta, CircleShape), contentAlignment = Alignment.Center) {
                Icono("users", if (elegido) c.acentoTinta else c.tinta2, 17f)
            }
            if (atencion > 0) {
                Box(Modifier.align(Alignment.TopEnd).offset(x = 7.dp, y = (-4).dp).heightIn(min = 16.dp).width(if (atencion > 9) 22.dp else 16.dp)
                    .background(c.ambar, CircleShape), contentAlignment = Alignment.Center) {
                    Texto(if (atencion > 9) "9+" else atencion.toString(), cifra(10.5f, c.sobreOro, peso = 700), lineas = 1)
                }
            }
        }
        Texto("Todos", letra(12f, if (elegido) 700 else 600, if (elegido) c.tinta else c.tintaSuave), lineas = 1, alinear = TextAlign.Center)
        // Lo que lleva la barra de los demás (para que «Todos» quede a la misma altura).
        Box(Modifier.height(3.dp))
    }
}

/**
 * Un personaje: su retrato con el color de su estado, el punto de atención, su nombre y su HP; con [varias] partes (grupos o cuentas solas),
 * el número de su grupo o la marca de «sola»; y el que juega en el otro teléfono (v1.386), un teléfono.
 */
@Composable
private fun MarcoDePersonaje(v: VistaApp, p: VistaPersonaje, elegido: Boolean, varias: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = ro
    val pausado = v.enPausa(p)
    val color = when {
        !p.conectado -> c.apagado
        pausado -> c.ambar
        else -> colorDeEstado(p.estado, c)
    }
    val punto = colorDeAtencion(v, p, c)
    // Con varias partes, de qué grupo es (su número) o si juega sola (con todas en un grupo, o todas solas, no hace falta).
    val marca = if (!varias) null else if (p.grupo > 0) p.grupo.toString() else ""
    val dondeVa = when {
        marca == null -> null
        p.grupo > 0 -> "en " + (v.grupos?.titulo(p.grupo) ?: "Grupo ${p.grupo}")
        else -> "juega sola"
    }
    val estado = listOfNotNull(textoDeEstado(p, pausado), dondeVa, if (p.deAlla) "en el otro teléfono" else null, if (punto != null) "espera tu atención" else null)
    // El aro del punto y de la marca, del fondo del marco: en el elegido, violeta (con el de la barra quedaba un aro oscuro).
    val aro = if (elegido) c.acentoFondo else c.fondo
    MarcoBase(elegido, "${p.nombre}: ${estado.joinToString(", ")}", modifier, alTocar) {
        Box {
            Retrato(p.icono, color, 32f)
            if (punto != null) {
                Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp).size(11.dp).background(aro, CircleShape).padding(2.dp)
                    .background(punto, CircleShape))
            }
            if (marca != null || p.deAlla) {
                Box(Modifier.align(Alignment.BottomEnd).offset(x = 5.dp, y = 3.dp).size(16.dp).background(aro, CircleShape).padding(1.5.dp)
                    .background(if (elegido) c.acento.al(0.3f) else c.acentoFondo, CircleShape), contentAlignment = Alignment.Center) {
                    if (p.deAlla) Icono("smartphone", c.acentoTinta, 9.5f, trazo = 2.6f)
                    else if (marca.isNullOrEmpty()) Icono("user", c.acentoTinta, 9.5f, trazo = 2.8f)
                    else Texto(marca, cifra(9.5f, c.acentoTinta, peso = 700), lineas = 1)
                }
            }
        }
        Texto(p.nombre, letra(12f, if (elegido) 700 else 600, if (elegido) c.tinta else c.tintaSuave), lineas = 1, alinear = TextAlign.Center)
        Barra(fraccion(p.hp, p.hpMax), Modifier.padding(horizontal = 6.dp), alto = 3f, radio = 2f, color = if (p.conectado) c.vida else c.apagado2,
            carril = c.divisor, redondoRelleno = false)
    }
}

/** El marco de la barra: fondo violeta si está elegido; [descripcion], lo que lee TalkBack. */
@Composable
private fun MarcoBase(elegido: Boolean, descripcion: String, modifier: Modifier, alTocar: () -> Unit, contenido: @Composable () -> Unit) {
    val c = ro
    val forma = redondo(12f)
    Column(modifier.heightIn(min = 66.dp).background(if (elegido) c.acentoFondo else Color.Transparent, forma)
        .marco(if (elegido) c.acento.al(0.7f) else Color.Transparent, forma).clip(forma)
        .clickable(remember { MutableInteractionSource() }, null, onClick = alTocar)
        .semantics { contentDescription = descripcion }
        .padding(horizontal = 3.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        contenido()
    }
}

/** El punto de atención de [p] en la barra (rojo parado con aviso, ámbar un aviso, verde misiones para entregar; null nada). */
fun colorDeAtencion(v: VistaApp, p: VistaPersonaje, c: EsquemaRo): Color? = when {
    v.lePausaste(p) -> null
    p.aviso != null && p.estado == EstadoPj.DETENIDO -> c.rojo
    p.aviso != null -> c.ambar
    p.misiones.any { it.lista && it.entregable } -> c.verde
    else -> null
}

/** «cazando», «apoyando», «parado», «en pausa», «sin conectar» o «a mano» (para TalkBack). */
private fun textoDeEstado(p: VistaPersonaje, pausado: Boolean): String = when {
    p.aMano -> "lo juegas a mano"
    !p.conectado -> "sin conectar"
    pausado -> "en pausa"
    p.estado == EstadoPj.CAZANDO -> "cazando"
    p.estado == EstadoPj.APOYANDO -> "apoyando"
    p.estado == EstadoPj.DETENIDO -> "parado"
    else -> "en pausa"
}
