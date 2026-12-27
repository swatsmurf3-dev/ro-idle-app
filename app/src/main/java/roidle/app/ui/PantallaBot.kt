package roidle.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/*
 * Lo automático (v1.265). El autopiloto y «Lo que hace solo» van en Ajustes; el bot del juego de cada uno, en su ficha (con una fila por
 * personaje en Ajustes que lleva ahí). Antes, las dos partes de la pestaña Bot (v1.258).
 */

/** Lo que hace el modo elegido, en una línea. */
fun textoDelModo(modo: Int): String = when (modo) {
    0 -> "No cambia mapa, pociones ni habilidades. Lo de abajo sigue con su interruptor."
    1 -> "Te propone cada cambio de mapa, pociones o habilidades en Inicio, y tú lo haces con «Hazlo»."
    else -> "Cambia de mapa, pociones y habilidades cuando conviene, y te lo cuenta en Actividad."
}

/** El orden de los interruptores (v1.258: por grupos). Uno que no esté aquí va al final. */
private val ORDEN_DE_PARTES = listOf("equipo", "armazem", "album", "codex", "culinaria", "velocidad", "montura", "pracas", "monedas", "torre", "pase", "cartas", "farmeo")

/**
 * De quién son las opciones de aquí abajo, si el grupo va en dos teléfonos (v1.386): las del que lo lleva valen en los dos; en el otro se ven, sin poder cambiarlas.
 */
@Composable
fun AvisoDeLosDos(o: OpcionesDeLosDos) {
    val c = ro
    val color = if (o.lasPoneElOtro) c.ambar else c.acento
    Row(Modifier.fillMaxWidth().background(color.al(0.1f), redondo(14f)).marco(color.al(0.4f), redondo(14f)).padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icono("smartphone", color, 17f, Modifier.padding(top = 1.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(if (o.lasPoneElOtro) "Se cambian en el otro teléfono" else "Para los dos teléfonos", letra(14f, 600, c.tinta), lineas = 1)
            Texto(o.texto, letra(12.5f, 500, c.tinta2, alto = 1.4f))
        }
    }
}

/**
 * El autopiloto: el modo del mapa, las pociones y las habilidades; dónde cazan y qué hará con el mapa; y lo que espera tu OK (en Grupo). [activo]: se cambia aquí
 * (v1.386: en un grupo en dos teléfonos, solo en el que lo lleva).
 */
@Composable
fun TarjetaAutopiloto(a: BotAppVista, cuantos: Int, control: ControlUi, nav: EstadoNav, activo: Boolean = true) {
    val c = ro
    Tarjeta(relleno = PaddingValues(14.dp), espacio = 10f) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto(if (cuantos > 1) "Mapa, pociones y habilidades de los $cuantos" else "Mapa, pociones y habilidades", letra(14.5f, 600, c.tinta),
                Modifier.weight(1f), lineas = 2)
            // Los límites (reserva de zeny, horas, mejora mínima) y el detalle de lo que propone, en el panel de siempre.
            Texto("Límites ›", letra(13f, 600, c.enlace),
                Modifier.clickable(remember { MutableInteractionSource() }, null) { nav.avanzado = Avanzado.AUTOPILOTO }.padding(vertical = 8.dp), lineas = 1)
        }
        ControlSegmentado(listOf("Apagado", "Me pregunta", "Automático"), a.modo, tam = 13f, activo = activo) { nav.aviso.mostrar(control.modoAutopiloto(it)) }
        Texto(textoDelModo(a.modo), letra(12.5f, 500, c.tinta2, alto = 1.4f))
        a.estadoMapa?.let { e ->
            Row(Modifier.fillMaxWidth().background(c.superficieAlta, redondo(12f)).padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icono("map-pin", c.verde, 15f)
                Texto(e, letra(12.5f, 500, c.tinta2, alto = 1.35f), Modifier.weight(1f).padding(vertical = 4.dp))
                Texto("Ver mapas", letra(13f, 600, c.enlace),
                    Modifier.clickable(remember { MutableInteractionSource() }, null) { nav.ir(Pestana.MAPAS) }.padding(horizontal = 8.dp, vertical = 10.dp), lineas = 1)
            }
        }
        a.comoCaza?.let { SelectorDeComoCaza(it, control, nav, activo) }
        // Lo que quiere hacer y espera tu OK está arriba de Grupo, con «Hazlo» (no se repite aquí).
        val n = a.propuestas.size
        if (n > 0) {
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).background(c.ambar.al(0.1f), redondo(12f)).clip(redondo(12f))
                .clickable(remember { MutableInteractionSource() }, null) { nav.ir(Pestana.GRUPO) }.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icono("hourglass", c.ambar, 15f)
                Texto(if (n == 1) "1 cambio espera tu OK en Inicio" else "$n cambios esperan tu OK en Inicio", letra(13f, 600, c.ambar), Modifier.weight(1f),
                    lineas = 2)
                Icono("chevron-right", c.ambar, 16f)
            }
        }
    }
}

/**
 * «Cómo caza el grupo» (v1.375): en grupo o «Farmear por mi cuenta», una vez para todo lo que caza. Debajo, cómo van ahora y lo que rinde el grupo de
 * cada forma, para elegir; tocar el título dice qué hace cada una.
 */
@Composable
private fun SelectorDeComoCaza(g: ComoCazaVista, control: ControlUi, nav: EstadoNav, activo: Boolean) {
    val c = ro
    var ayuda by rememberSaveable { mutableStateOf(false) }
    Separador()
    Row(Modifier.clickable(remember { MutableInteractionSource() }, null) { ayuda = !ayuda }, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Texto("Cómo caza el grupo", letra(14.5f, 600, c.tinta), lineas = 1)
        Icono("circle-help", if (ayuda) c.acento else c.apagado, 14f)
    }
    // Con la letra del teléfono en grande, «Farmear por mi cuenta» pasa a dos líneas en vez de cortarse.
    ControlSegmentado(roidle.nucleo.ComoCazaElGrupo.NOMBRES, if (g.porSuCuenta) 1 else 0, tam = 13f, lineas = 2, activo = activo) { nav.aviso.mostrar(control.comoCazaElGrupo(it)) }
    if (g.ahora.isNotBlank()) Texto(g.ahora, letra(12.5f, 500, c.tinta2, alto = 1.4f))
    if (g.comparacion.isNotBlank()) Texto(g.comparacion, letra(12.5f, 500, c.tinta3, alto = 1.4f))
    AnimatedVisibility(ayuda && g.explicacion.isNotBlank(), enter = fadeIn(tween(250)) + expandVertically(tween(300)),
        exit = fadeOut(tween(150)) + shrinkVertically(tween(200))) {
        Texto(g.explicacion, letra(12.5f, 500, c.tinta2, alto = 1.4f), Modifier.fillMaxWidth().background(c.superficieAlta, redondo(12f)).padding(12.dp))
    }
}

/** «Lo que hace solo · 8 de 10», con «Encender todo» (o «Apagar todo») a la derecha, si se cambia aquí ([activo]). */
@Composable
fun RotuloDeLoQueHaceSolo(a: BotAppVista, control: ControlUi, nav: EstadoNav, activo: Boolean = true) {
    val deTodo = a.partes.filter { it.enTodo }
    val encendidos = deTodo.count { it.encendida }
    RotuloDeSeccion("Lo que hace solo · $encendidos de ${deTodo.size}", enlace = if (!activo) null else if (a.todo) "Apagar todo" else "Encender todo") {
        nav.aviso.mostrar(control.todoAutomatico(!a.todo))
    }
}

/** Los interruptores de lo que la app hace sola, en una lista: cada uno con lo último que hizo (o por qué espera) y lo que se elige debajo. [activo]: se cambian aquí. */
@Composable
fun ListaDeLoQueHaceSolo(a: BotAppVista, control: ControlUi, nav: EstadoNav, activo: Boolean = true) {
    val orden = a.partes.sortedBy { p -> ORDEN_DE_PARTES.indexOf(p.clave).let { if (it < 0) Int.MAX_VALUE else it } }
    TarjetaLista {
        orden.forEachIndexed { i, t ->
            if (i > 0) Separador()
            FilaDeParte(t, control, nav, activo)
        }
    }
}

/**
 * Un interruptor: su nombre, lo último que hizo (o «Apagado») y el interruptor. Tocar el nombre abre qué hace; debajo, sus opciones y su
 * detalle («Farmear el equipo»).
 */
@Composable
private fun FilaDeParte(t: ParteAutomatica, control: ControlUi, nav: EstadoNav, activo: Boolean) {
    val c = ro
    var ayuda by rememberSaveable(t.clave) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).clickable(remember { MutableInteractionSource() }, null) { ayuda = !ayuda },
                verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Texto(t.texto, letra(14.5f, 600, if (t.encendida) c.tinta else c.tintaSuave), Modifier.weight(1f, fill = false), lineas = 2)
                    if (t.explicacion.isNotBlank()) Icono("circle-help", if (ayuda) c.acento else c.apagado, 14f)
                }
                if (t.ultimo.isNotBlank()) Texto(t.ultimo, letra(12.5f, 500, if (t.encendida) c.tinta2 else c.tinta3, alto = 1.35f), lineas = 3)
            }
            Interruptor(t.encendida, Modifier.semantics { contentDescription = t.texto }, activo) { nav.aviso.mostrar(control.parteAutomatica(t.clave, it)) }
        }
        AnimatedVisibility(ayuda && t.explicacion.isNotBlank(), enter = fadeIn(tween(250)) + expandVertically(tween(300)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(200))) {
            Texto(t.explicacion, letra(12.5f, 500, c.tinta2, alto = 1.4f),
                Modifier.fillMaxWidth().background(c.superficieAlta, redondo(12f)).padding(12.dp))
        }
        // Lo que se elige del interruptor encendido (v1.230: «Comprar y refinar equipo»).
        if (t.encendida) t.opciones.forEachIndexed { fila, o ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (o.titulo.isNotBlank()) Texto(o.titulo, letra(12f, 600, c.tinta3), Modifier.padding(start = 2.dp), lineas = 1)
                ControlSegmentado(o.textos, o.elegida, tam = 12.5f, activo = activo) { nav.aviso.mostrar(control.opcionAutomatica(t.clave, fila, it)) }
            }
        }
        if (t.encendida) t.numero?.let { n ->
            // Donde no se cambia, solo el número: un campo que no guarda lo que se escribe engaña.
            if (activo) NumeroDelInterruptor(n) { control.numeroAutomatico(t.clave, it) }
            else Texto("${n.titulo}: ${n.valor}", letra(12.5f, 600, c.tinta3), Modifier.padding(start = 2.dp), lineas = 2)
        }
        // Lo que haría si lo enciendes, la salida de ahora y lo que dejó la última (v1.226: «Farmear el equipo»).
        if (t.detalle.isNotBlank()) Texto(t.detalle, letra(12.5f, 500, c.tinta3, alto = 1.35f))
    }
}

/**
 * Un número de un interruptor (v1.383, «Mínimo de minerales para ir a la forja»): − y + van de 5 en 5, y tocando el número se escribe. Vale desde que se
 * puede leer un número entre los suyos; lo que no (vacío, menos del mínimo) no se guarda, y al salir del campo vuelve el que vale.
 */
@Composable
private fun NumeroDelInterruptor(n: NumeroDeParte, alCambiar: (Int) -> Unit) {
    val c = ro
    val foco = LocalFocusManager.current
    var escrito by remember { mutableStateOf<String?>(null) }
    fun poner(v: Int) { escrito = null; foco.clearFocus(); if (v != n.valor) alCambiar(v) }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Texto(n.titulo, letra(12f, 600, c.tinta3), Modifier.padding(start = 2.dp), lineas = 2)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BotonPaso("−", n.valor > n.minimo) { poner(n.vecino(n.valor, sube = false)) }
                Box(Modifier.width(62.dp).height(46.dp).background(c.fondo, redondo(12f)).marco(c.borde, redondo(12f)), contentAlignment = Alignment.Center) {
                    CampoDeTexto(escrito ?: n.valor.toString(), n.minimo.toString(), Modifier.fillMaxWidth().semantics { contentDescription = n.titulo }
                        .onFocusChanged { if (!it.isFocused) escrito = null }, cifra(20f, c.tinta).copy(textAlign = TextAlign.Center),
                        teclado = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done), alListo = { escrito = null; foco.clearFocus() }) { t ->
                        val cifras = t.filter { it.isDigit() }.take(3)
                        escrito = cifras
                        cifras.toIntOrNull()?.takeIf { it >= n.minimo }?.coerceAtMost(n.maximo)?.let { if (it != n.valor) alCambiar(it) }
                    }
                }
                BotonPaso("+", n.valor < n.maximo) { poner(n.vecino(n.valor, sube = true)) }
            }
            if (n.ayuda.isNotBlank()) Texto(n.ayuda, letra(12.5f, 500, c.tinta2, alto = 1.35f), Modifier.weight(1f))
        }
    }
}

/** El rótulo de un grupo de controles (Cuentas, Crear cuenta). */
@Composable
fun RotuloDeGrupo(texto: String, modifier: Modifier = Modifier) {
    Texto(texto, letra(12.5f, 600, ro.tinta2), modifier.padding(horizontal = 4.dp), lineas = 1)
}

/** Una fila de alto 54 con el texto y el interruptor. */
@Composable
fun FilaInterruptor(texto: String, encendido: Boolean, alto: Float = 54f, alCambiar: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = alto.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Texto(texto, letra(14.5f, 500, ro.tinta), Modifier.weight(1f))
        Interruptor(encendido, alCambiar = alCambiar)
    }
}

// ── Bot del juego ───────────────────────────────────────────────────────────────────────────────

/** Los modos de ataque del bot del juego, con su nombre en el juego y lo que hace cada uno (el orden de [BotJuegoVista.modoAtaque]). */
private val MODOS_DE_ATAQUE = listOf(
    Triple("Solo ataque básico", "solo básico", "No usa habilidades: no gasta SP."),
    Triple("Habilidades y ataque básico", "habilidades y básico", "Usa las habilidades de la rotación mientras tenga SP; sin SP, el ataque básico."),
    Triple("Solo habilidades", "solo habilidades", "Solo las habilidades de la rotación: sin SP (o sin ninguna en la rotación) no ataca."),
)

/** «habilidades y básico» (el modo de ataque, corto). */
fun modoDelBot(b: BotJuegoVista): String = MODOS_DE_ATAQUE.getOrNull(b.modoAtaque)?.second ?: "—"

/**
 * El bot del juego de uno en una línea (el resumen de su parte en la ficha): cómo ataca, cuándo bebe, cuántas habilidades usa y si tiene
 * cambios sin guardar.
 */
fun resumenDelBot(b: BotJuegoVista?, conectado: Boolean): String {
    if (b == null) return if (conectado) "Su config llega del juego al conectar" else "Sin conectar"
    // «Sin guardar» delante: al final de la línea quedaba cortado («1 ha…»). Las habilidades se ven al abrirlo.
    return listOfNotNull(
        if (b.cambiado) "Sin guardar" else null,
        modoDelBot(b),
        "bebe bajo ${b.umbralHp} %",
    ).joinToString(" · ").replaceFirstChar { it.uppercase() }
}

/** «Sus 4 patadas salen solas» (las del Taekwon, v1.391). */
private fun patadasDelBot(b: BotJuegoVista): String = if (b.salenSolas == 1) "Su patada sale sola" else "Sus ${b.salenSolas} patadas salen solas"

/** Lo que hace su bot, para la fila de Ajustes: las habilidades de la rotación y la poción con su umbral. */
fun detalleDelBot(p: VistaPersonaje): String {
    val b = p.botJuego ?: return if (p.conectado) "Su config llega del juego al conectar." else "Sin conectar."
    val habilidades = b.skills.map { it.nombre }.let { s ->
        when (s.size) { 0 -> if (b.salenSolas > 0) patadasDelBot(b) else "Sin habilidades"; 1 -> s[0]; 2 -> "${s[0]} y ${s[1]}"; else -> "${s[0]}, ${s[1]} y ${s.size - 2} más" }
    }
    val pocion = b.pocionesHp.firstOrNull { it.elegida }?.nombre ?: p.resumen.pocion?.nombre
    return listOfNotNull(habilidades, (pocion ?: "HP") + " bajo ${b.umbralHp} %", if (b.cambiado) "cambios sin guardar" else null).joinToString(" · ")
}

/** El bot de cada uno en Ajustes: una fila por personaje que lleva a su ficha, a la parte «Bot del juego». */
@Composable
fun FilasBotDelJuego(v: VistaApp, nav: EstadoNav) {
    val c = ro
    TarjetaLista {
        v.todos.forEachIndexed { i, p ->
            if (i > 0) Separador()
            val color = when {
                !p.conectado -> c.apagado
                p.botJuego?.cambiado == true -> c.ambar
                else -> colorDeEstado(p.estado, c)
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).filaTocable { nav.verPersonaje(p.clave, Seccion.BOT) }
                .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Inicial(p.nombre.take(1).uppercase(), color, 30f)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Texto(p.nombre, letra(14.5f, 600, c.tinta), lineas = 1)
                        if (p.deAlla) MarcaDelOtroTelefono(Modifier.padding(start = 5.dp))
                        p.botJuego?.let { Texto(" · ${modoDelBot(it)}", letra(13f, 500, c.tinta2), Modifier.weight(1f, fill = false), lineas = 1) }
                    }
                    Texto(detalleDelBot(p), letra(12.5f, 500, if (p.botJuego?.cambiado == true) c.ambar else c.tinta3, alto = 1.3f), lineas = 2)
                }
                Icono("chevron-right", c.tinta3, 16f)
            }
        }
    }
}

/**
 * El bot del juego de un personaje (v1.265, dentro de su ficha; antes Bot › Bot del juego): cómo ataca, cuándo bebe, la rotación de
 * habilidades, el botín y los monstruos que ignora. Los cambios quedan en un borrador hasta «Guardar en el juego».
 */
@Composable
fun EditorBotDelJuego(p: VistaPersonaje, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val b = p.botJuego
    if (b == null) {
        Texto(if (p.conectado) "Su config llega del juego al conectar." else "Conéctalo para ver su bot del juego.", letra(13f, 500, c.tinta3),
            Modifier.padding(vertical = 8.dp))
        return
    }
    fun editar(cambio: CambioBot) { nav.aviso.mostrar(control.editarBotJuego(p.clave, cambio)) }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("El bot que trae el juego. Los cambios valen al tocar «Guardar en el juego».", letra(12.5f, 500, c.tinta3, alto = 1.35f),
                Modifier.weight(1f))
            if (b.cambiado) PildoraTexto("Sin guardar", c.ambar)
        }
        ParteDelBot("Cómo ataca", "swords") {
            MODOS_DE_ATAQUE.forEachIndexed { i, (nombre, _, explica) ->
                OpcionDeModo(nombre, explica, i == b.modoAtaque) { editar(CambioBot.Ataque(i)) }
            }
        }
        Separador()
        ParteDelBot("Pociones", "flask-conical") {
            val pocion = p.resumen.pocion
            UmbralDePocion("Poción de HP", c.vida, b.umbralHp,
                pocion?.let { "${it.nombre} ×${it.cantidad}" + (it.dura?.takeIf { d -> d.isNotBlank() }?.let { d -> " · alcanza para $d" } ?: "") }
                    ?: b.pocionesHp.firstOrNull { it.elegida }?.let { "${it.nombre} ×${it.cantidad}" } ?: "No lleva pociones de HP.") {
                editar(CambioBot.Umbral(false, it))
            }
            UmbralDePocion("Poción de SP", c.azul, b.umbralSp,
                b.pocionesSp.firstOrNull { it.elegida }?.let { "${it.nombre} ×${it.cantidad}" }
                    ?: if (b.pocionesSp.isEmpty()) "No lleva pociones de SP." else "Elige abajo cuál bebe.", Modifier.padding(top = 4.dp)) {
                editar(CambioBot.Umbral(true, it))
            }
            ElegirPociones("Cuáles bebe de HP", b.pocionesHp, c.vida) { editar(CambioBot.Pocion(false, it)) }
            ElegirPociones("Cuáles bebe de SP", b.pocionesSp, c.azul) { editar(CambioBot.Pocion(true, it)) }
        }
        Separador()
        ParteDelBot("Habilidades en rotación · ${b.skills.size} de 5", "zap") { Rotacion(p, b, nav, ::editar) }
        Separador()
        ParteDelBot("Botín y monstruos", "backpack") { BotinYMonstruos(b, ::editar) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonPrincipal("Guardar en el juego", Modifier.weight(2f), alto = 48f, tam = 14f) { nav.aviso.mostrar(control.guardarBotJuego(p.clave)) }
            BotonSecundario("Deshacer", Modifier.weight(1f), alto = 46f) { nav.aviso.mostrar(control.deshacerBotJuego(p.clave)) }
        }
        if (b.hayOriginal) {
            BotonSecundario("Volver a la config de la primera conexión", Modifier.fillMaxWidth(), alto = 44f, icono = "rotate-ccw") {
                nav.aviso.mostrar(control.volverAConfigOriginal(p.clave))
            }
        }
    }
}

/** Una parte del bot del juego: su icono y su título, y lo de adentro. */
@Composable
private fun ParteDelBot(titulo: String, icono: String, contenido: @Composable ColumnScope.() -> Unit) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono(icono, c.acento, 15f)
            Texto(titulo, letra(14f, 600, c.tinta), Modifier.weight(1f), lineas = 1)
        }
        contenido()
    }
}

/** Un modo de ataque: el círculo, su nombre en el juego y lo que hace. */
@Composable
private fun OpcionDeModo(nombre: String, explica: String, elegido: Boolean, alTocar: () -> Unit) {
    val c = ro
    val forma = redondo(12f)
    val borde by animateColorAsState(if (elegido) c.acento else c.borde, tween(200), label = "modoBorde")
    Row(Modifier.fillMaxWidth().background(if (elegido) c.acentoFondo else Color.Transparent, forma).marco(borde, forma)
        .presionable(0.98f, alTocar = alTocar).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.padding(top = 2.dp).size(18.dp).marco(if (elegido) c.acento else c.bordeFuerte, CircleShape), contentAlignment = Alignment.Center) {
            if (elegido) Box(Modifier.size(10.dp).background(c.acento, CircleShape))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(nombre, letra(13.5f, 600, if (elegido) c.tinta else c.tinta2), lineas = 1)
            Texto(explica, letra(12f, 500, c.tinta3, alto = 1.3f))
        }
    }
}

/** «Poción de HP · bebe bajo 50 %», los 20 segmentos que se tocan (cada uno, 5 %) y cuál lleva. */
@Composable
private fun UmbralDePocion(titulo: String, color: Color, umbral: Int, detalle: String, modifier: Modifier = Modifier, alCambiar: (Int) -> Unit) {
    val c = ro
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Texto(titulo, letra(13f, 600, color), Modifier.weight(1f), lineas = 1)
            Texto("bebe bajo $umbral %", letra(13f, 600, c.tinta), lineas = 1)
        }
        val lleno = umbral / 5 - 1
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (j in 0 until 20) {
                val fondo by animateColorAsState(if (j <= lleno) color else c.borde, tween(200), label = "seg")
                Box(Modifier.weight(1f).height(24.dp).background(fondo, redondo(3f))
                    .clickable(remember { MutableInteractionSource() }, null) { alCambiar((j + 1) * 5) })
            }
        }
        Texto(detalle, letra(12f, 500, c.tinta3), lineas = 1)
    }
}

/** Las pociones de la mochila que el bot puede beber: tocar una la pone o la saca. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ElegirPociones(titulo: String, lista: List<PocionElegible>, color: Color, alTocar: (Int) -> Unit) {
    if (lista.isEmpty()) return
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Texto(titulo, letra(12f, 600, c.tinta3), lineas = 1)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            lista.forEach { po -> FichaElegible("${po.nombre} ×${po.cantidad}", po.elegida, color) { alTocar(po.id) } }
        }
    }
}

/** Las habilidades de la rotación, numeradas, con ✕ para sacarlas; y las que sabe para agregar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Rotacion(p: VistaPersonaje, b: BotJuegoVista, nav: EstadoNav, editar: (CambioBot) -> Unit) {
    val c = ro
    val soloPatadas = b.skills.isEmpty() && b.salenSolas > 0
    if (soloPatadas) Texto(patadasDelBot(b) + " de los golpes, con su postura encendida: no van en la rotación." +
        (if (b.patadasContadas.isNotEmpty()) " Las que contó el juego: ${b.patadasContadas}." else ""), letra(12.5f, 500, c.tinta2, alto = 1.35f))
    else if (b.skills.isEmpty()) Texto("Ninguna habilidad en la rotación: el bot usa solo el ataque básico (o no ataca en «Solo habilidades»).",
        letra(12.5f, 500, c.tinta3, alto = 1.35f))
    b.skills.forEachIndexed { i, s ->
        Row(Modifier.fillMaxWidth().background(c.superficieAlta, redondo(12f)).padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Texto("${i + 1}", cifra(15f, c.acento, cifras = true), lineas = 1)
            Column(Modifier.weight(1f)) {
                Texto(s.nombre, letra(13.5f, 600, c.tinta), lineas = 1)
                Texto("Nv ${s.nivel}", letra(12f, 500, c.tinta3), lineas = 1)
            }
            Box(Modifier.size(44.dp).presionable(0.9f) { editar(CambioBot.QuitarSkill(s.id)) }, contentAlignment = Alignment.Center) {
                Icono("x", c.tinta3, 16f, descripcion = "Quitar de rotación")
            }
        }
    }
    var agregando by rememberSaveable(p.clave) { mutableStateOf(false) }
    when {
        b.skills.size >= 5 -> Texto("Caben 5: quita una para poner otra.", letra(12f, 500, c.tinta3), lineas = 1)
        b.disponibles.isEmpty() && soloPatadas -> Unit
        b.disponibles.isEmpty() -> Texto("No sabe más habilidades de ataque que el bot pueda usar.", letra(12f, 500, c.tinta3, alto = 1.3f))
        else -> {
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).marco(if (agregando) c.acento else c.bordeFuerte, redondo(12f))
                .presionable(0.98f) { agregando = !agregando }, verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                Icono(if (agregando) "chevron-up" else "plus", c.enlace, 15f)
                Texto("Poner en rotación (${b.disponibles.size} más que sabe)", letra(13f, 600, c.enlace), lineas = 1)
            }
            AnimatedVisibility(agregando, enter = fadeIn(tween(250)) + expandVertically(tween(300)), exit = fadeOut(tween(150)) + shrinkVertically(tween(200))) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    b.disponibles.forEach { s ->
                        FichaElegible("+ ${s.nombre} ${s.nivel}", false, c.acento) {
                            if (b.skills.size >= 5) nav.aviso.mostrar("Caben 5 habilidades. Quita una para poner otra.") else editar(CambioBot.PonerSkill(s.id))
                        }
                    }
                }
            }
        }
    }
}

/** Recoger objetos del suelo, el radio de recogida y los monstruos que el bot ignora en el mapa donde está. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BotinYMonstruos(b: BotJuegoVista, editar: (CambioBot) -> Unit) {
    val c = ro
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Texto("Recoger objetos del suelo", letra(13.5f, 500, c.tinta), Modifier.weight(1f), lineas = 1)
        Interruptor(b.recoger) { editar(CambioBot.Recoger(it)) }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Texto("Radio de recogida", letra(13.5f, 500, c.tinta), lineas = 1)
            Texto("en celdas, alrededor del personaje", letra(12f, 500, c.tinta3), lineas = 1)
        }
        BotonChico("−", b.radio > 1) { editar(CambioBot.Radio(b.radio - 1)) }
        Texto("${b.radio}", cifra(18f, c.tinta, cifras = true), Modifier.width(26.dp), lineas = 1, alinear = TextAlign.Center)
        BotonChico("+", b.radio < 20) { editar(CambioBot.Radio(b.radio + 1)) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Texto(if (b.mapa.isBlank()) "Monstruos ignorados en este mapa" else "Monstruos ignorados en ${b.mapa}", letra(13.5f, 500, c.tinta), lineas = 2)
        if (b.monstruos.isEmpty()) Texto("Aparecen cuando está en un mapa de caza.", letra(12f, 500, c.tinta3))
        else {
            Texto("Toca uno para que el bot no lo ataque; otra vez, para que vuelva a atacarlo.", letra(12f, 500, c.tinta3, alto = 1.3f))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                b.monstruos.forEach { m -> FichaElegible(if (m.evitado) "✕ ${m.nombre}" else m.nombre, m.evitado, c.rojo) { editar(CambioBot.Evitar(m.especie)) } }
            }
        }
    }
}

/** Una ficha que se marca (pociones, monstruos, habilidades para agregar). */
@Composable
private fun FichaElegible(texto: String, elegida: Boolean, color: Color, alTocar: () -> Unit) {
    val c = ro
    val borde by animateColorAsState(if (elegida) color else c.bordeFuerte, tween(200), label = "ficha")
    Box(Modifier.heightIn(min = 40.dp).presionable(0.95f, alTocar = alTocar).background(if (elegida) color.tinte else Color.Transparent, Pildora)
        .marco(borde, Pildora).padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Texto(texto, letra(13f, 600, if (elegida) color else c.tinta2), lineas = 1)
    }
}

@Composable
private fun BotonChico(signo: String, activo: Boolean, alTocar: () -> Unit) {
    val c = ro
    Box(Modifier.size(42.dp).presionable(0.92f, activo, alTocar).marco(c.bordeFuerte, redondo(10f)), contentAlignment = Alignment.Center) {
        Texto(signo, cifra(18f, if (activo) c.tinta else c.apagado2), lineas = 1)
    }
}
