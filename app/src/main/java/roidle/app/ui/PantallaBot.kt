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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Bot (v1.258): dos partes. «Lo que hace la app»: el autopiloto (el modo, dónde cazan y qué hará con el mapa), lo que espera tu «Hazlo» y
 * los interruptores en grupos, cada uno con lo último que hizo. «Bot del juego»: el bot del servidor de cada personaje, los 4 de un
 * vistazo y el elegido por secciones (cómo ataca, pociones, habilidades, botín y monstruos). Desde la v1.204 es el único lugar con el modo
 * y los interruptores de la app.
 */
@Composable
fun PantallaBot(v: VistaApp, p: VistaPersonaje?, control: ControlUi, nav: EstadoNav) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TituloOrnamental("Automático")
        ControlSegmentado(listOf("Lo que hace la app", "Bot del juego"), nav.seccionBot, tam = 13f, pesoInactivo = 800) { nav.seccionBot = it }
        Entrada(nav.seccionBot, 300) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (nav.seccionBot == 0) LoQueHaceLaApp(v.botApp, control, nav) else BotDelJuego(v, p, control, nav)
            }
        }
    }
}

/** Lo que hace el modo elegido, en una línea. */
fun textoDelModo(modo: Int): String = when (modo) {
    0 -> "No cambia mapa, pociones ni habilidades. Lo de abajo sigue con su interruptor."
    1 -> "Te propone cada cambio de mapa, pociones o habilidades y tú lo haces con «Hazlo»."
    else -> "Cambia de mapa, pociones y habilidades cuando conviene."
}

/** Los interruptores en grupos (v1.258), con su icono. Uno que no esté aquí va a «Más». */
private val GRUPOS_DE_PARTES = listOf(
    "Equipo y mochila" to listOf("equipo", "armazem", "album", "codex"),
    "Comida y contenido del juego" to listOf("culinaria", "pracas", "torre", "pase"),
    "Farmeo" to listOf("cartas", "farmeo"),
)
private val ICONOS_DE_PARTES = mapOf("equipo" to "hammer", "armazem" to "package", "album" to "gem", "codex" to "book-open",
    "culinaria" to "flask-conical", "pracas" to "store", "torre" to "trophy", "pase" to "ticket", "cartas" to "target", "farmeo" to "shield")

// ── Lo que hace la app ──────────────────────────────────────────────────────────────────────────

@Composable
private fun LoQueHaceLaApp(a: BotAppVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    // El autopiloto: el modo, dónde cazan y qué hará con el mapa.
    Tarjeta(radio = 18f, borde = c.oro.al(0.35f), degradado = true, relleno = PaddingValues(14.dp), espacio = 10f) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("MAPA, POCIONES Y HABILIDADES", rotulo(c.oro), Modifier.weight(1f), lineas = 1)
            // Los límites (reserva de zeny, horas, mejora mínima) y el detalle de lo que propone, en el panel de siempre.
            Texto("Límites ›", nunito(12.5f, 800, c.oro),
                Modifier.clickable(remember { MutableInteractionSource() }, null) { nav.avanzado = Avanzado.AUTOPILOTO }.padding(vertical = 4.dp), lineas = 1)
        }
        ControlSegmentado(listOf("Apagado", "Me pregunta", "Automático"), a.modo, tam = 13f, pesoInactivo = 800) {
            nav.aviso.mostrar(control.modoAutopiloto(it))
        }
        Texto(textoDelModo(a.modo), nunito(12.5f, 700, c.tinta3, alto = 1.35f))
        a.estadoMapa?.let { e ->
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icono("map-pin", c.verde, 15f, Modifier.padding(top = 2.dp))
                Texto(e, nunito(12.5f, 700, c.tinta2, alto = 1.35f), Modifier.weight(1f))
            }
        }
    }
    // Lo que quiere hacer y espera tu OK, con «Hazlo» aquí mismo (antes solo en Límites › Lo que propone).
    a.propuestas.forEach { pr -> TarjetaPropuesta(pr, control, nav) }
    // Cuántos interruptores están encendidos y el atajo de todos a la vez (antes, la tarjeta «Todo automático»).
    val deTodo = a.partes.filter { it.enTodo }
    val encendidos = deTodo.count { it.encendida }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val texto = when {
            a.todo -> "● Todo automático"
            encendidos == deTodo.size -> "● Todo encendido · el modo no está en Automático"
            else -> "● $encendidos de ${deTodo.size} encendidos"
        }
        Texto(texto, nunito(12.5f, 800, if (a.todo) c.verde else c.ambar), Modifier.weight(1f), lineas = 2)
        BotonSecundario(if (a.todo) "Apagar todo" else "Encender todo", relleno = PaddingValues(horizontal = 12.dp, vertical = 7.dp), tam = 12.5f) {
            nav.aviso.mostrar(control.todoAutomatico(!a.todo))
        }
    }
    val porClave = a.partes.associateBy { it.clave }
    val agrupadas = GRUPOS_DE_PARTES.flatMap { it.second }.toSet()
    (GRUPOS_DE_PARTES.map { (t, claves) -> t to claves.mapNotNull { porClave[it] } } + ("Más" to a.partes.filter { it.clave !in agrupadas }))
        .filter { it.second.isNotEmpty() }
        .forEach { (titulo, partes) ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RotuloDeGrupo(titulo)
                TarjetaLista {
                    partes.forEachIndexed { i, t ->
                        FilaDeParte(t, control, nav)
                        if (i < partes.lastIndex) Separador()
                    }
                }
            }
        }
    Texto("Los cursos del Eden y el cambio de clase siempre van solos (el cambio de clase, con la build que elijas tú).",
        nunito(12f, 700, c.apagado, alto = 1.4f), Modifier.padding(horizontal = 4.dp))
}

/** Algo que el autopiloto quiere hacer y espera tu OK: «Hazlo» o «Ahora no» (no lo vuelve a proponer en 1 h). */
@Composable
private fun TarjetaPropuesta(pr: PropuestaVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Tarjeta(radio = 16f, borde = c.ambar.al(0.45f), relleno = PaddingValues(14.dp), espacio = 8f) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono("hourglass", c.ambar, 15f)
            Texto("ESPERA TU OK", rotulo(c.ambar), Modifier.weight(1f), lineas = 1)
        }
        Texto(pr.titulo, nunito(14.5f, 800, c.tinta), lineas = 2)
        Texto(pr.texto, nunito(13f, 700, c.tinta2, alto = 1.35f), lineas = 6)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BotonOro("Hazlo", Modifier.weight(1f), alto = 40f, radio = 11f, tam = 13.5f) { nav.aviso.mostrar(control.hacerPropuesta(pr.clave)) }
            BotonSecundario("Ahora no", Modifier.weight(1f), alto = 38f) { nav.aviso.mostrar(control.posponerPropuesta(pr.clave)) }
        }
    }
}

/**
 * Un interruptor con su icono, lo último que hizo (o «Apagado») y el interruptor. Tocar el título abre qué hace; debajo, sus opciones y
 * su detalle («Farmear el equipo»).
 */
@Composable
private fun FilaDeParte(t: ParteAutomatica, control: ControlUi, nav: EstadoNav) {
    val c = ro
    var ayuda by rememberSaveable(t.clave) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val fondo by animateColorAsState(if (t.encendida) c.oro.tinte else c.superficieAlta, tween(250), label = "parteFondo")
            Box(Modifier.size(34.dp).background(fondo, CircleShape), contentAlignment = Alignment.Center) {
                Icono(ICONOS_DE_PARTES[t.clave] ?: "settings", if (t.encendida) c.oro else c.tinta3, 17f)
            }
            Column(Modifier.weight(1f).clickable(remember { MutableInteractionSource() }, null) { ayuda = !ayuda },
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Texto(t.texto, nunito(14f, 800, c.tinta), Modifier.weight(1f, fill = false), lineas = 2)
                    if (t.explicacion.isNotBlank()) Icono("circle-help", if (ayuda) c.oro else c.apagado, 14f)
                }
                if (t.ultimo.isNotBlank()) Texto(t.ultimo, nunito(12f, 700, if (t.encendida) c.tinta2 else c.tinta3, alto = 1.3f), lineas = 2)
            }
            Interruptor(t.encendida) { nav.aviso.mostrar(control.parteAutomatica(t.clave, it)) }
        }
        AnimatedVisibility(ayuda && t.explicacion.isNotBlank(), enter = fadeIn(tween(250)) + expandVertically(tween(300)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(200))) {
            Texto(t.explicacion, nunito(12.5f, 700, c.tinta3, alto = 1.4f),
                Modifier.fillMaxWidth().background(c.superficieAlta, redondo(12f)).padding(12.dp))
        }
        // Lo que se elige del interruptor encendido (v1.223: «Farmear el equipo», en grupo o cada uno en su zona, y el tope del día;
        // v1.226: también apagado, para ver con ellas lo que haría antes de encenderlo).
        if (t.encendida || t.opcionesApagado) t.opciones.forEachIndexed { fila, o ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (o.titulo.isNotBlank()) Texto(o.titulo, nunito(11.5f, 800, c.tinta3), Modifier.padding(start = 2.dp), lineas = 1)
                ControlSegmentado(o.textos, o.elegida, tam = 12.5f) { nav.aviso.mostrar(control.opcionAutomatica(t.clave, fila, it)) }
            }
        }
        // Lo que haría si lo enciendes, la salida de ahora y lo que dejó la última (v1.226: «Farmear el equipo»).
        if (t.detalle.isNotBlank()) Texto(t.detalle, nunito(12f, 700, c.tinta3, alto = 1.35f))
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

// ── Bot del juego ───────────────────────────────────────────────────────────────────────────────

/** Los modos de ataque del bot del juego, con su nombre en el juego y lo que hace cada uno (el orden de [BotJuegoVista.modoAtaque]). */
private val MODOS_DE_ATAQUE = listOf(
    Triple("Solo ataque básico", "Solo básico", "No usa habilidades: no gasta SP."),
    Triple("Habilidades y ataque básico", "Habilidades y básico", "Usa las habilidades de la rotación mientras tenga SP; sin SP, el ataque básico."),
    Triple("Solo habilidades", "Solo habilidades", "Solo las habilidades de la rotación: sin SP (o sin ninguna en la rotación) no ataca."),
)

@Composable
private fun BotDelJuego(v: VistaApp, p: VistaPersonaje?, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Texto("El bot que trae el juego, el de cada personaje: cómo ataca, cuándo bebe y qué recoge. Los cambios se guardan en el juego con «Guardar».",
        nunito(12.5f, 700, c.tinta3, alto = 1.35f), Modifier.padding(horizontal = 4.dp))
    // Los de la cuenta de un vistazo, 2 por fila: tocar uno lo elige (como su retrato de arriba).
    if (v.personajes.size > 1) v.personajes.chunked(2).forEach { fila ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            fila.forEach { x -> TarjetaBotDe(x, x.clave == p?.clave, Modifier.weight(1f)) { nav.elegido = x.clave; nav.detalle = null } }
            if (fila.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    if (p == null) { Vacio("Conéctate para ver el bot de cada uno."); return }
    val b = p.botJuego
    TituloOrnamental(p.nombre, 22f, Modifier.padding(top = 6.dp)) {
        if (b?.cambiado == true) PildoraTexto("Cambios sin guardar", c.ambar)
    }
    if (b == null) {
        Vacio(if (p.conectado) "Su config llega del juego al conectar." else "Conéctalo para ver su bot del juego.")
        return
    }
    fun editar(cambio: CambioBot) { nav.aviso.mostrar(control.editarBotJuego(p.clave, cambio)) }
    SeccionBot("Cómo ataca", "swords") {
        MODOS_DE_ATAQUE.forEachIndexed { i, (nombre, _, explica) ->
            OpcionDeModo(nombre, explica, i == b.modoAtaque) { editar(CambioBot.Ataque(i)) }
        }
    }
    SeccionBot("Pociones", "flask-conical") {
        val pocion = p.resumen.pocion
        UmbralDePocion("Poción de HP", c.rojo, b.umbralHp,
            pocion?.let { "${it.nombre} ×${it.cantidad}" + (it.dura?.takeIf { d -> d.isNotBlank() }?.let { d -> " · alcanza para $d" } ?: "") }
                ?: b.pocionesHp.firstOrNull { it.elegida }?.let { "${it.nombre} ×${it.cantidad}" } ?: "No lleva pociones de HP.") {
            editar(CambioBot.Umbral(false, it))
        }
        UmbralDePocion("Poción de SP", c.azul, b.umbralSp,
            b.pocionesSp.firstOrNull { it.elegida }?.let { "${it.nombre} ×${it.cantidad}" }
                ?: if (b.pocionesSp.isEmpty()) "No lleva pociones de SP." else "Elige abajo cuál bebe.", Modifier.padding(top = 4.dp)) {
            editar(CambioBot.Umbral(true, it))
        }
        ElegirPociones("Cuáles bebe de HP", b.pocionesHp, c.rojo) { editar(CambioBot.Pocion(false, it)) }
        ElegirPociones("Cuáles bebe de SP", b.pocionesSp, c.azul) { editar(CambioBot.Pocion(true, it)) }
    }
    SeccionBot("Habilidades en rotación · ${b.skills.size} de 5", "zap") { Rotacion(p, b, nav, ::editar) }
    SeccionBot("Botín y monstruos", "backpack") { BotinYMonstruos(b, ::editar) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BotonOro("Guardar en el juego", Modifier.weight(2f), alto = 50f, tam = 14.5f) { nav.aviso.mostrar(control.guardarBotJuego(p.clave)) }
        BotonSecundario("Deshacer", Modifier.weight(1f), alto = 48f) { nav.aviso.mostrar(control.deshacerBotJuego(p.clave)) }
    }
    if (b.hayOriginal) {
        BotonSecundario("Volver a la config de la primera conexión", Modifier.fillMaxWidth(), alto = 44f, icono = "rotate-ccw") {
            nav.aviso.mostrar(control.volverAConfigOriginal(p.clave))
        }
    }
}

/** El bot de uno en una tarjeta chica: cómo ataca, cuándo bebe, cuántas habilidades usa y si tiene cambios sin guardar. */
@Composable
private fun TarjetaBotDe(x: VistaPersonaje, elegido: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = ro
    val forma = redondo(14f)
    val borde by animateColorAsState(if (elegido) c.oro else c.borde, tween(250), label = "botDeBorde")
    val b = x.botJuego
    Column(modifier.heightIn(min = 104.dp).background(if (elegido) c.superficieAlta else c.superficie, forma).marco(borde, forma)
        .presionable(0.97f, alTocar = alTocar).padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icono(x.icono, if (elegido) c.oro else c.tinta2, 15f)
            Texto(x.nombre, nunito(14f, 800, c.tinta), Modifier.weight(1f), lineas = 1)
        }
        if (b == null) {
            Texto(if (x.conectado) "Su config llega al conectar" else "Sin conectar", nunito(11.5f, 700, c.tinta3), lineas = 2)
            return@Column
        }
        Texto(MODOS_DE_ATAQUE.getOrNull(b.modoAtaque)?.second ?: "—", nunito(11.5f, 700, c.tinta2), lineas = 1)
        Texto("HP ${b.umbralHp} % · SP ${b.umbralSp} %", nunito(11f, 700, c.tinta3), lineas = 1)
        Texto(when (b.skills.size) { 0 -> "Sin habilidades"; 1 -> "1 habilidad"; else -> "${b.skills.size} habilidades" }, nunito(11f, 700, c.tinta3), lineas = 1)
        if (b.cambiado) Texto("● Cambios sin guardar", nunito(11f, 800, c.ambar), lineas = 1)
    }
}

/** Una sección del bot del juego: tarjeta con su icono y título. */
@Composable
private fun SeccionBot(titulo: String, icono: String, contenido: @Composable ColumnScope.() -> Unit) {
    val c = ro
    Tarjeta(radio = 16f, relleno = PaddingValues(14.dp), espacio = 10f) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono(icono, c.oro, 15f)
            Texto(titulo, nunito(14f, 800, c.tinta), Modifier.weight(1f), lineas = 1)
        }
        contenido()
    }
}

/** Un modo de ataque: el círculo, su nombre en el juego y lo que hace. */
@Composable
private fun OpcionDeModo(nombre: String, explica: String, elegido: Boolean, alTocar: () -> Unit) {
    val c = ro
    val forma = redondo(12f)
    val borde by animateColorAsState(if (elegido) c.oro.al(0.6f) else c.borde, tween(200), label = "modoBorde")
    Row(Modifier.fillMaxWidth().background(if (elegido) c.oro.tinte else Color.Transparent, forma).marco(borde, forma)
        .presionable(0.98f, alTocar = alTocar).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.padding(top = 2.dp).size(18.dp).marco(if (elegido) c.oro else c.bordeFuerte, CircleShape), contentAlignment = Alignment.Center) {
            if (elegido) Box(Modifier.size(10.dp).background(c.oro, CircleShape))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(nombre, nunito(13.5f, 800, if (elegido) c.tinta else c.tinta2), lineas = 1)
            Texto(explica, nunito(12f, 700, c.tinta3, alto = 1.3f))
        }
    }
}

/** «Poción de HP · bebe bajo 50 %», los 20 segmentos que se tocan (cada uno, 5 %) y cuál lleva. */
@Composable
private fun UmbralDePocion(titulo: String, color: Color, umbral: Int, detalle: String, modifier: Modifier = Modifier, alCambiar: (Int) -> Unit) {
    val c = ro
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Texto(titulo, nunito(13f, 800, color), Modifier.weight(1f), lineas = 1)
            Texto("bebe bajo $umbral %", nunito(13f, 800, c.tinta), lineas = 1)
        }
        val lleno = umbral / 5 - 1
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (j in 0 until 20) {
                val fondo by animateColorAsState(if (j <= lleno) color else c.borde, tween(200), label = "seg")
                Box(Modifier.weight(1f).height(22.dp).background(fondo, redondo(3f))
                    .clickable(remember { MutableInteractionSource() }, null) { alCambiar((j + 1) * 5) })
            }
        }
        Texto(detalle, nunito(12f, 700, c.tinta3), lineas = 1)
    }
}

/** Las pociones de la mochila que el bot puede beber: tocar una la pone o la saca. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ElegirPociones(titulo: String, lista: List<PocionElegible>, color: Color, alTocar: (Int) -> Unit) {
    if (lista.isEmpty()) return
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Texto(titulo, nunito(11.5f, 800, c.tinta3), lineas = 1)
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
    if (b.skills.isEmpty()) Texto("Ninguna habilidad en la rotación: el bot usa solo el ataque básico (o no ataca en «Solo habilidades»).",
        nunito(12.5f, 700, c.tinta3, alto = 1.35f))
    b.skills.forEachIndexed { i, s ->
        Row(Modifier.fillMaxWidth().background(c.superficieAlta, redondo(12f)).padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Texto("${i + 1}", fredoka(15f, c.oro, cifras = true), lineas = 1)
            Column(Modifier.weight(1f)) {
                Texto(s.nombre, nunito(13.5f, 800, c.tinta), lineas = 1)
                Texto("Nv ${s.nivel}", nunito(11.5f, 700, c.tinta3), lineas = 1)
            }
            Box(Modifier.size(40.dp).presionable(0.9f) { editar(CambioBot.QuitarSkill(s.id)) }, contentAlignment = Alignment.Center) {
                Icono("x", c.tinta3, 16f, descripcion = "Quitar de rotación")
            }
        }
    }
    var agregando by rememberSaveable(p.clave) { mutableStateOf(false) }
    when {
        b.skills.size >= 5 -> Texto("Caben 5: quita una para poner otra.", nunito(12f, 700, c.tinta3), lineas = 1)
        b.disponibles.isEmpty() -> Texto("No sabe más habilidades de ataque que el bot pueda usar.", nunito(12f, 700, c.tinta3, alto = 1.3f))
        else -> {
            Row(Modifier.fillMaxWidth().heightIn(min = 42.dp).marco(if (agregando) c.oro.al(0.6f) else c.bordeFuerte, redondo(12f))
                .presionable(0.98f) { agregando = !agregando }, verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                Icono(if (agregando) "chevron-up" else "plus", c.oro, 15f)
                Texto("Poner en rotación (${b.disponibles.size} más que sabe)", nunito(13f, 800, c.oro), lineas = 1)
            }
            AnimatedVisibility(agregando, enter = fadeIn(tween(250)) + expandVertically(tween(300)), exit = fadeOut(tween(150)) + shrinkVertically(tween(200))) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    b.disponibles.forEach { s ->
                        FichaElegible("+ ${s.nombre} ${s.nivel}", false, c.oro) {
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
        Texto("Recoger objetos del suelo", nunito(13.5f, 700, c.tinta), Modifier.weight(1f), lineas = 1)
        Interruptor(b.recoger) { editar(CambioBot.Recoger(it)) }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Texto("Radio de recogida", nunito(13.5f, 700, c.tinta), lineas = 1)
            Texto("en celdas, alrededor del personaje", nunito(11.5f, 700, c.tinta3), lineas = 1)
        }
        BotonChico("−", b.radio > 1) { editar(CambioBot.Radio(b.radio - 1)) }
        Texto("${b.radio}", fredoka(18f, c.tinta, cifras = true), Modifier.width(26.dp), lineas = 1, alinear = androidx.compose.ui.text.style.TextAlign.Center)
        BotonChico("+", b.radio < 20) { editar(CambioBot.Radio(b.radio + 1)) }
    }
    Separador()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Texto(if (b.mapa.isBlank()) "Monstruos ignorados en este mapa" else "Monstruos ignorados en ${b.mapa}", nunito(13.5f, 700, c.tinta), lineas = 2)
        if (b.monstruos.isEmpty()) Texto("Aparecen cuando está en un mapa de caza.", nunito(12f, 700, c.tinta3))
        else {
            Texto("Toca uno para que el bot no lo ataque; otra vez, para que vuelva a atacarlo.", nunito(12f, 700, c.tinta3, alto = 1.3f))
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
    Box(Modifier.presionable(0.95f, alTocar = alTocar).background(if (elegida) color.tinte else Color.Transparent, Pildora)
        .marco(borde, Pildora).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Texto(texto, nunito(12.5f, 800, if (elegida) color else c.tinta2), lineas = 1)
    }
}

@Composable
private fun BotonChico(signo: String, activo: Boolean, alTocar: () -> Unit) {
    val c = ro
    Box(Modifier.size(38.dp).presionable(0.92f, activo, alTocar).marco(c.bordeFuerte, redondo(10f)), contentAlignment = Alignment.Center) {
        Texto(signo, fredoka(18f, if (activo) c.tinta else c.apagado2), lineas = 1)
    }
}
