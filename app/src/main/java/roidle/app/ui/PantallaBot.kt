package roidle.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Bot: lo que hace la app (para todos) y el bot del juego del personaje elegido. Desde la v1.204 es el único lugar con el modo y los
 * interruptores de la app: la rueda › Más ajustes ya no tiene copias (se contradecían a la vista y parecía que había que apagar todo dos
 * veces).
 */
@Composable
fun PantallaBot(v: VistaApp, p: VistaPersonaje?, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val a = v.botApp
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TituloOrnamental("Lo que hace la app")
        // La tarjeta maestra: «Todo automático» (el modo en Automático y todo encendido).
        Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(c.superficieAlta, c.superficie)), redondo(18f))
            .marco(c.oro.al(0.35f), redondo(18f)).padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto("● " + if (a.todo) "Encendido" else "Personalizado", nunito(12f, 800, if (a.todo) c.verde else c.ambar), lineas = 1)
                Texto("Todo automático", fredoka(21f, c.tinta), lineas = 1)
            }
            Interruptor(a.todo) { nav.aviso.mostrar(control.todoAutomatico(it)) }
        }
        // El modo solo decide el mapa, las pociones y las habilidades: cada interruptor de abajo manda en lo suyo.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RotuloDeGrupo("Mapa, pociones y habilidades")
            ControlSegmentado(listOf("Apagado", "Me pregunta", "Automático"), a.modo, tam = 13f, pesoInactivo = 800) {
                nav.aviso.mostrar(control.modoAutopiloto(it))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Texto(textoDelModo(a.modo), nunito(12.5f, 700, c.tinta3, alto = 1.35f), Modifier.weight(1f))
                // «Me pregunta» deja lo que propone con «Hazlo»; los límites (reserva de zeny, horas, mejora mínima), en el mismo panel.
                Texto(if (a.modo == 1) "Lo que propone ›" else "Límites ›", nunito(12.5f, 800, c.oro),
                    Modifier.clickable(remember { MutableInteractionSource() }, null) { nav.avanzado = Avanzado.AUTOPILOTO }, lineas = 1)
            }
        }
        TarjetaLista {
            a.partes.forEach { t ->
                FilaInterruptor(t.texto, t.encendida) { nav.aviso.mostrar(control.parteAutomatica(t.clave, it)) }
                // Lo que se elige del interruptor encendido (v1.223: «Farmear el equipo», en grupo o cada uno solo, y el tope del día; v1.226:
                // también apagado, para ver con ellas lo que haría antes de encenderlo).
                if (t.encendida || t.opcionesApagado) t.opciones.forEachIndexed { fila, o ->
                    ControlSegmentado(o.textos, o.elegida, Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp), tam = 12.5f) {
                        nav.aviso.mostrar(control.opcionAutomatica(t.clave, fila, it))
                    }
                }
                // Lo que haría si lo enciendes, la salida de ahora y lo que dejó la última (v1.226: «Farmear el equipo»).
                if (t.detalle.isNotBlank()) Texto(t.detalle, nunito(12f, 700, c.tinta3, alto = 1.35f), Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp))
                Separador()
            }
        }
        QueHaceCadaUno(a)
        if (p != null) BotDelJuego(p, control, nav)
    }
}

/** Lo que hace el modo elegido, en una línea. */
fun textoDelModo(modo: Int): String = when (modo) {
    0 -> "No cambia mapa, pociones ni habilidades. Lo de abajo sigue con su interruptor."
    1 -> "Te propone cada cambio de mapa, pociones o habilidades y tú lo haces con «Hazlo»."
    else -> "Cambia de mapa, pociones y habilidades cuando conviene."
}

/** «¿Qué hace cada uno?»: el modo y cada interruptor explicados, plegado para que la pestaña quede limpia. */
@Composable
private fun QueHaceCadaUno(a: BotAppVista) {
    val c = ro
    val textos = listOfNotNull(a.explicacionModo.takeIf { it.isNotBlank() }?.let { "Mapa, pociones y habilidades" to it }) +
        a.partes.filter { it.explicacion.isNotBlank() }.map { it.texto to it.explicacion }
    if (textos.isEmpty()) return
    var abierto by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(c.superficie, redondo(18f)).marco(c.borde, redondo(18f))) {
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(remember { MutableInteractionSource() }, null) { abierto = !abierto }
            .padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Texto("¿Qué hace cada uno?", nunito(14.5f, 700, c.tinta), Modifier.weight(1f))
            Icono(if (abierto) "chevron-up" else "chevron-down", c.tinta3, 18f)
        }
        AnimatedVisibility(abierto, enter = fadeIn(tween(250)) + expandVertically(tween(300)), exit = fadeOut(tween(150)) + shrinkVertically(tween(200))) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Separador()
                textos.forEach { (titulo, texto) ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Texto(titulo, nunito(13f, 800, c.tinta), lineas = 1)
                        Texto(texto, nunito(12.5f, 700, c.tinta3, alto = 1.4f))
                    }
                }
                Texto("Los cursos del Eden y el cambio de clase siempre van solos (el cambio de clase, con la build que elijas tú).",
                    nunito(12f, 700, c.apagado, alto = 1.4f))
            }
        }
    }
}

/** El rótulo de un grupo de controles: 800 12 #B5AE9E con 4 de margen. */
@Composable
fun RotuloDeGrupo(texto: String, modifier: Modifier = Modifier) {
    Texto(texto, nunito(12f, 800, ro.tinta2), modifier.padding(horizontal = 4.dp), lineas = 1)
}

/** Una fila de alto 54 con el texto y el interruptor. */
@Composable
fun FilaInterruptor(texto: String, encendido: Boolean, alto: Float = 54f, alCambiar: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = alto.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Texto(texto, nunito(14.5f, 700, ro.tinta), Modifier.weight(1f))
        Interruptor(encendido, alCambiar = alCambiar)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BotDelJuego(p: VistaPersonaje, control: ControlUi, nav: EstadoNav) {
    val c = ro
    TituloOrnamental("Bot del juego · ${p.nombre}", 24f, Modifier.padding(top = 10.dp))
    val b = p.botJuego
    if (b == null) {
        Vacio(if (p.conectado) "Su config llega del juego al conectar." else "Conéctalo para ver su bot del juego.")
        return
    }
    fun editar(cambio: CambioBot) { nav.aviso.mostrar(control.editarBotJuego(p.clave, cambio)) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RotuloDeGrupo("Modo de ataque")
        ControlSegmentado(listOf("Básico", "Skills + básico", "Solo skills"), b.modoAtaque, tam = 13f, pesoInactivo = 800) { editar(CambioBot.Ataque(it)) }
    }
    Tarjeta(radio = 18f, relleno = PaddingValues(14.dp), espacio = 10f) {
        UmbralDePocion("Poción de HP", c.rojo, b.umbralHp) { editar(CambioBot.Umbral(false, it)) }
        UmbralDePocion("Poción de SP", c.azul, b.umbralSp, Modifier.padding(top = 4.dp)) { editar(CambioBot.Umbral(true, it)) }
    }
    var agregando by rememberSaveable(p.clave) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RotuloDeGrupo("Skills en rotación")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0 until 5) {
                val s = b.skills.getOrNull(i)
                val forma = redondo(12f)
                // min-height 70 + relleno 4 + borde 1, como en el diseño.
                Column(Modifier.weight(1f).heightIn(min = 80.dp).background(c.superficie, forma)
                    .marco(if (s != null) c.oro else c.bordeFuerte, forma)
                    .presionable(0.95f) { if (s != null) editar(CambioBot.QuitarSkill(s.id)) else agregando = !agregando }
                    .padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
                    if (s != null) {
                        Texto(s.nombre, nunito(10.5f, 800, c.tinta, alto = 1.15f), alinear = TextAlign.Center, lineas = 3)
                        Texto("Nv ${s.nivel}", nunito(10.5f, 700, c.tinta3), lineas = 1)
                    } else Texto("+", fredoka(20f, c.apagado2), lineas = 1)
                }
            }
        }
        AnimatedVisibility(agregando, enter = fadeIn(tween(250)) + expandVertically(tween(300)), exit = fadeOut(tween(150)) + shrinkVertically(tween(200))) {
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (b.disponibles.isEmpty()) Vacio("No sabe más skills de ataque que el bot pueda usar.")
                else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    b.disponibles.forEach { s ->
                        FichaElegible("+ ${s.nombre} ${s.nivel}", false, c.oro) {
                            if (b.skills.size >= 5) nav.aviso.mostrar("Caben 5 skills. Toca una para quitarla.")
                            else editar(CambioBot.PonerSkill(s.id))
                        }
                    }
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).background(c.superficie, redondo(18f)).marco(c.borde, redondo(18f))
        .padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Texto("Recoger botín del suelo", nunito(14.5f, 700, c.tinta), Modifier.weight(1f))
        Interruptor(b.recoger) { editar(CambioBot.Recoger(it)) }
    }
    if (b.cambiado) Texto("● Cambios sin guardar", nunito(12f, 800, c.ambar), Modifier.padding(horizontal = 4.dp), lineas = 1)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BotonOro("Guardar en el juego", Modifier.weight(2f), alto = 52f, tam = 14.5f) { nav.aviso.mostrar(control.guardarBotJuego(p.clave)) }
        Box(Modifier.weight(1f).heightIn(min = 52.dp).presionable { nav.aviso.mostrar(control.deshacerBotJuego(p.clave)) }
            .marco(c.bordeFuerte, redondo(14f)), contentAlignment = Alignment.Center) {
            Texto("Deshacer", nunito(14f, 800, c.tinta), lineas = 1)
        }
    }
    MasDelBot(p, b, control, nav, ::editar)
}

/** «Poción de HP · bebe bajo 50 %» y los 20 segmentos que se tocan (cada uno, 5 %). */
@Composable
private fun UmbralDePocion(titulo: String, color: Color, umbral: Int, modifier: Modifier = Modifier, alCambiar: (Int) -> Unit) {
    val c = ro
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Texto(titulo, nunito(13f, 800, color), Modifier.weight(1f), lineas = 1)
            Texto("bebe bajo $umbral %", nunito(13f, 800, c.tinta), lineas = 1)
        }
        val lleno = umbral / 5 - 1
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (j in 0 until 20) {
                val fondo by animateColorAsState(if (j <= lleno) color else c.borde, tween(200), label = "seg")
                Box(Modifier.weight(1f).height(22.dp).background(fondo, redondo(3f))
                    .clickable(remember { MutableInteractionSource() }, null) { alCambiar((j + 1) * 5) })
            }
        }
    }
}

/** Una ficha que se marca (pociones, monstruos, skills para agregar). */
@Composable
private fun FichaElegible(texto: String, elegida: Boolean, color: Color, alTocar: () -> Unit) {
    val c = ro
    val borde by animateColorAsState(if (elegida) color else c.bordeFuerte, tween(200), label = "ficha")
    Box(Modifier.presionable(0.95f, alTocar = alTocar).background(if (elegida) color.tinte else Color.Transparent, Pildora)
        .marco(borde, Pildora).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Texto(texto, nunito(12.5f, 800, if (elegida) color else c.tinta2), lineas = 1)
    }
}

/**
 * Lo fino del bot del juego, plegado para que la pestaña quede limpia: qué pociones bebe, el radio de recogida, los monstruos que evita
 * y volver a la config de la primera conexión.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MasDelBot(p: VistaPersonaje, b: BotJuegoVista, control: ControlUi, nav: EstadoNav, editar: (CambioBot) -> Unit) {
    val c = ro
    var abierto by rememberSaveable(p.clave) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(c.superficie, redondo(18f)).marco(c.borde, redondo(18f))) {
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(remember { MutableInteractionSource() }, null) { abierto = !abierto }
            .padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Texto("Más ajustes del bot", nunito(14.5f, 700, c.tinta), Modifier.weight(1f))
            Icono(if (abierto) "chevron-up" else "chevron-down", c.tinta3, 18f)
        }
        AnimatedVisibility(abierto, enter = fadeIn(tween(250)) + expandVertically(tween(300)), exit = fadeOut(tween(150)) + shrinkVertically(tween(200))) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Separador()
                listOf(Triple("Pociones de HP", b.pocionesHp, false), Triple("Pociones de SP", b.pocionesSp, true)).forEach { (titulo, lista, sp) ->
                    Texto(titulo, nunito(12f, 800, c.tinta2), lineas = 1)
                    if (lista.isEmpty()) Texto("No tiene en la mochila.", nunito(13f, 700, c.tinta3))
                    else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        lista.forEach { po -> FichaElegible("${po.nombre} ×${po.cantidad}", po.elegida, if (sp) c.azul else c.rojo) { editar(CambioBot.Pocion(sp, po.id)) } }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto("Radio para recoger", nunito(12f, 800, c.tinta2), Modifier.weight(1f), lineas = 1)
                    BotonChico("−", b.radio > 1) { editar(CambioBot.Radio(b.radio - 1)) }
                    Texto("${b.radio}", fredoka(18f, c.tinta, cifras = true), lineas = 1)
                    BotonChico("+", b.radio < 20) { editar(CambioBot.Radio(b.radio + 1)) }
                }
                Texto(if (b.mapa.isBlank()) "Evitar en este mapa" else "Evitar en ${b.mapa}", nunito(12f, 800, c.tinta2), lineas = 1)
                if (b.monstruos.isEmpty()) Texto("Aparecen cuando está en un mapa de caza.", nunito(13f, 700, c.tinta3))
                else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    b.monstruos.forEach { m -> FichaElegible(m.nombre, m.evitado, c.rojo) { editar(CambioBot.Evitar(m.especie)) } }
                }
                if (b.hayOriginal) {
                    BotonSecundario("Volver a la config de la primera conexión", Modifier.fillMaxWidth().padding(top = 4.dp), alto = 44f) {
                        nav.aviso.mostrar(control.volverAConfigOriginal(p.clave))
                    }
                }
            }
        }
    }
}

@Composable
private fun BotonChico(signo: String, activo: Boolean, alTocar: () -> Unit) {
    val c = ro
    Box(Modifier.size(38.dp).presionable(0.92f, activo, alTocar).marco(c.bordeFuerte, redondo(10f)), contentAlignment = Alignment.Center) {
        Texto(signo, fredoka(18f, if (activo) c.tinta else c.apagado2), lineas = 1)
    }
}
