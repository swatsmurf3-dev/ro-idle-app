package roidle.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Ocupa también el relleno de los lados de la pantalla (el «margin: 0 -16px» de las filas de chips). */
fun Modifier.sangrado(lados: Dp): Modifier = this.layout { m, k ->
    val extra = (lados * 2).roundToPx()
    val p = m.measure(k.copy(minWidth = k.minWidth + extra, maxWidth = k.maxWidth + extra))
    layout(p.width - extra, p.height) { p.place(-lados.roundToPx(), 0) }
}

/**
 * La ficha de un personaje (v1.265): todo lo suyo en una sola página, sin pestañas adentro. Arriba, quién es y cómo está (nivel, clase, HP
 * y SP con lo que falta para subir y las pociones), su aviso y lo que hace ahora; después sus misiones y su equipo, abiertos, y lo demás
 * (pase, build, habilidades, mochila, daño y su bot del juego) en partes que se abren con un toque, cada una con su resumen. Se cambia de
 * personaje arriba sin volver a Grupo.
 */
@Composable
fun PantallaPersonaje(v: VistaApp, p: VistaPersonaje, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val pausado = v.pausados && p.conectado
    val estado = if (pausado) EstadoPj.PAUSA else p.estado
    val color = if (!p.conectado) c.apagado else colorDeEstado(estado, c)
    // Si se pidió bajar a una parte que este personaje no tiene (un pase), que no quede pendiente para después.
    LaunchedEffect(nav.enfocar) { if (nav.enfocar != null) { delay(1500); nav.enfocar = null } }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.heightIn(min = 44.dp).padding(top = 4.dp).clickable(remember { MutableInteractionSource() }, null) { nav.ir(Pestana.GRUPO) }
            .padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Icono("chevron-left", c.tinta2, 18f, trazo = 2.4f)
            Texto("Grupo", letra(14f, 600, c.tinta2), lineas = 1)
        }
        if (v.personajes.size > 1) SelectorDePersonaje(v, p, nav)
        Entrada(p.clave, 250) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CabeceraDeFicha(p, pausado, color, v.personajes.mapNotNull { it.nivelBase }.maxOrNull())
                p.aviso?.takeIf { !pausado }?.let { FranjaAviso(p, it, control, nav) }
                TarjetaHaciendoAhora(v, p, pausado)
                TarjetaComoJuega(p, control, nav)
                PartesDeLaFicha(p, pausado, control, nav)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // «Volver al automático» ya está en su aviso (lo juegas a mano).
                    if (p.conectado) BotonSecundario("Jugar a mano", Modifier.weight(1f), alto = 46f, tam = 13.5f) { nav.aviso.mostrar(control.jugarAMano(p.clave)) }
                    BotonSecundario("Copiar informe", Modifier.weight(1f), alto = 46f, tam = 13.5f, icono = "copy") { nav.aviso.mostrar(control.copiarRegistro()) }
                }
            }
        }
    }
}

/** Los del grupo, para pasar de uno a otro sin volver a Grupo (con el punto de su estado). */
@Composable
private fun SelectorDePersonaje(v: VistaApp, p: VistaPersonaje, nav: EstadoNav) {
    val c = ro
    val largo = v.personajes.maxOf { it.nombre.length }
    val porFila = when { v.personajes.size <= 4 && largo <= 7 -> v.personajes.size; largo <= 9 -> 3; else -> 2 }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        v.personajes.chunked(porFila).forEach { fila ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                fila.forEach { x ->
                    val elegido = x.clave == p.clave
                    val punto = when {
                        !x.conectado -> c.apagado
                        v.pausados -> c.ambar
                        x.aviso != null && x.estado != EstadoPj.DETENIDO -> c.ambar
                        else -> colorDeEstado(x.estado, c)
                    }
                    Row(Modifier.weight(1f).heightIn(min = 46.dp).background(if (elegido) c.acentoFondo else c.superficie, redondo(12f))
                        .marco(if (elegido) c.acento else c.borde, redondo(12f)).clip(redondo(12f))
                        .clickable(remember { MutableInteractionSource() }, null) { nav.elegido = x.clave; nav.detalle = null }.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
                        Box(Modifier.size(8.dp).background(punto, CircleShape))
                        Texto(x.nombre, letra(13.5f, 600, if (elegido) c.tinta else c.tintaSuave), Modifier.weight(1f, fill = false), lineas = 1)
                    }
                }
                repeat(porFila - fila.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Quién es, cómo está y sus cuatro barras: nivel y clase (con cuándo sube), HP (con sus pociones) y SP. */
@Composable
private fun CabeceraDeFicha(p: VistaPersonaje, pausado: Boolean, color: Color, maxNv: Int?) {
    val c = ro
    Tarjeta(relleno = PaddingValues(14.dp), espacio = 12f) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Retrato(p.icono, color, 52f)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto(p.nombre, cifra(24f, c.tinta, peso = 700), lineas = 1)
                val rol = listOfNotNull(p.claseNombre.takeIf { it.isNotBlank() }, if (p.ranura == null) "tu principal" else "acompañante ${p.ranura + 1}",
                    if (p.aMano) "a mano" else null).joinToString(" · ")
                Texto(rol, letra(13f, 500, c.tinta2), lineas = 1)
            }
            val exp = p.expHora.takeIf { it.isNotBlank() && it != "—" && !pausado && p.conectado }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Texto(exp?.let { if (p.expCalculada) "≈$it" else it } ?: "—", cifra(18f, c.tinta, cifras = true), lineas = 1)
                Texto(when { pausado -> "en pausa"; exp == null -> if (p.expMidiendo && p.conectado) "midiendo" else "sin EXP"; else -> "EXP/h" },
                    letra(11.5f, 500, c.tinta3), lineas = 1)
            }
        }
        val frase = when {
            p.aMano -> "Lo juegas a mano"
            !p.conectado -> p.frase.ifBlank { "Sin conectar" }
            pausado -> "En pausa"
            else -> listOfNotNull(p.frase.takeIf { it.isNotBlank() }, p.combate?.ahora?.takeIf { !p.frase.contains(it, ignoreCase = true) }).joinToString(" · ")
        }
        Row(Modifier.fillMaxWidth().background(color.al(0.12f), redondo(10f)).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Texto(frase, letra(13.5f, 600, color, alto = 1.3f), Modifier.weight(1f), lineas = 2)
        }
        val atras = if (p.nivelBase != null && maxNv != null) maxNv - p.nivelBase else 0
        val sube = p.subeEn.takeIf { it.isNotBlank() && it != "—" }?.let { s ->
            if (pausado) "en pausa" else if (s.firstOrNull()?.isDigit() == true || s.startsWith("~") || s.startsWith("≈")) "sube en $s" else s
        }
        val pocion = p.resumen.pocion?.let { po -> "${po.nombre} ×${miles(po.cantidad.toLong())}" + (po.dura?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BarraDeFicha("Nivel ${p.nivelBase ?: "—"}", p.basePct?.let { "$it %" } ?: "—", (p.basePct ?: 0) / 100f,
                if (atras >= NIVELES_ATRAS) c.ambar else c.verde,
                listOfNotNull(if (atras >= NIVELES_ATRAS) "$atras atrás" else null, sube).joinToString(" · "), Modifier.weight(1f))
            BarraDeFicha("Clase ${p.nivelClase ?: "—"}", p.clasePct?.let { "$it %" } ?: "—", (p.clasePct ?: 0) / 100f, c.verde, "", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BarraDeFicha("HP", if (p.hpMax > 0) "${miles(p.hp)}/${miles(p.hpMax)}" else "—", fraccion(p.hp, p.hpMax), c.vida, pocion ?: "sin pociones de HP",
                Modifier.weight(1f))
            BarraDeFicha("SP", if (p.spMax > 0) "${miles(p.sp)}/${miles(p.spMax)}" else "—", fraccion(p.sp, p.spMax), c.azul, "", Modifier.weight(1f))
        }
    }
}

@Composable
private fun BarraDeFicha(rotulo: String, valor: String, fr: Float, color: Color, nota: String, modifier: Modifier) {
    val c = ro
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Texto(rotulo, letra(12f, 600, c.tintaSuave), Modifier.alignByBaseline(), lineas = 1)
            Spacer(Modifier.weight(1f))
            Texto(valor, cifra(13f, c.tinta, cifras = true, peso = 500), Modifier.alignByBaseline(), lineas = 1)
        }
        Barra(fr, alto = 5f, radio = 3f, color = color, carril = c.divisor, duracion = 800, redondoRelleno = false)
        if (nota.isNotBlank()) Texto(nota, letra(11.5f, 500, c.tinta3), lineas = 1)
    }
}

/**
 * Lo que hace ahora (v1.265): lo que caza (su misión, la del grupo o lo que eligió el autopiloto) con cada objetivo y su barra, dónde (con
 * el riesgo), la munición que falta, el peso, el zeny y el botín de hoy, y lo de hoy (cuánto cazó, la EXP, los monstruos y las muertes).
 */
@Composable
private fun TarjetaHaciendoAhora(v: VistaApp, p: VistaPersonaje, pausado: Boolean) {
    val c = ro
    val r = p.resumen
    val activo = p.conectado && !pausado && p.estado != EstadoPj.DETENIDO
    val suya = p.misiones.firstOrNull { it.piloto == PilotoMision.HACIENDO }?.takeIf { activo }
    // Lo del grupo no es de quien juega por su cuenta (v1.269).
    val grupo = v.ahora?.takeIf { activo && suya == null && !it.pausado && p.porSuCuenta?.independiente != true }
    Tarjeta(relleno = PaddingValues(horizontal = 14.dp, vertical = 12.dp), espacio = 10f) {
        Row(Modifier.heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("HACIENDO AHORA", letra(12f, 700, c.tinta2, espacio = 0.08f), Modifier.weight(1f), lineas = 1)
            val chip = when {
                suya != null -> if (p.porSuCuenta?.independiente == true) "Lo hace su piloto" else "Lo hace el piloto"
                grupo != null && grupo.de != null && grupo.de != p.nombre -> "En grupo"
                grupo != null -> grupo.fuente.texto
                else -> null
            }
            chip?.let { PildoraTexto(it, c.acentoTinta, fondo = c.acentoFondo) }
        }
        when {
            p.aMano -> Texto("Lo juegas tú.", letra(13.5f, 500, c.tinta2))
            !p.conectado -> Texto("Sin conectar.", letra(13.5f, 500, c.tinta3))
            pausado -> Texto("En pausa: sigue conectado y no caza.", letra(13.5f, 500, c.tinta2))
            p.estado == EstadoPj.DETENIDO -> Texto("Parado" + (p.frase.takeIf { it.isNotBlank() }?.let { ": " + it.replaceFirstChar { ch -> ch.lowercase() } }
                ?: "") + ".", letra(14f, 600, c.rojo, alto = 1.3f), lineas = 2)
            suya != null -> {
                Texto(suya.nombre, letra(14.5f, 600, c.tinta, alto = 1.3f), lineas = 2)
                suya.objetivos.filter { !it.completo }.ifEmpty { suya.objetivos }.take(2).forEach { FilaObjetivo(it) }
                suya.recompensa?.let { Texto("Premio: $it", letra(12.5f, 500, c.tinta2), lineas = 2) }
            }
            grupo != null -> {
                val ayuda = grupo.de?.takeIf { it != p.nombre }
                Texto((if (ayuda != null) "Ayuda a $ayuda: " else "") + grupo.titulo, letra(14.5f, 600, c.tinta, alto = 1.3f), lineas = 2)
                grupo.objetivos.filter { !it.completo }.ifEmpty { grupo.objetivos }.take(2).forEach { FilaObjetivo(it) }
            }
        }
        if (p.conectado) r.mapa?.let { m ->
            LineaDeDato("map-pin", m, c.tinta) { r.riesgo?.let { PildoraTexto(it.texto, colorDeRiesgo(it, c)) } }
        }
        r.municionFalta?.let { LineaDeDato("triangle-alert", "Munición: $it", c.rojo, colorIcono = c.rojo) }
        val bolsa = listOfNotNull(r.pesoPct?.let { "Peso $it %" }, r.zeny?.let { "${miles(it)} z" }).joinToString(" · ")
        if (bolsa.isNotBlank() || (r.botinHoy ?: 0) > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icono("backpack", c.tinta3, 15f)
                Texto(bolsa, letra(13f, 500, if ((r.pesoPct ?: 0) >= 70) c.ambar else c.tinta2), Modifier.weight(1f), lineas = 1)
                r.botinHoy?.takeIf { it > 0 }?.let { Texto("+${cifraCorta(it.toDouble())} z hoy", letra(13f, 600, c.oro), lineas = 1) }
            }
        }
        p.hoy?.let { h ->
            Separador()
            // Lo de hoy en cuatro cifras (en una frase, «0 muertes» quedaba solo en otra línea).
            if (h.minutos <= 0 && h.exp <= 0) Texto("Hoy todavía no cazó.", letra(12.5f, 500, c.tinta2))
            else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cifra("cazando hoy", duracion(h.minutos), Modifier.weight(1.1f))
                Cifra("EXP hoy", "+" + cifraCorta(h.exp.toDouble()), Modifier.weight(1f))
                Cifra("monstruos", miles(h.monstruos), Modifier.weight(1f))
                Cifra("muertes", h.muertes.toString(), Modifier.weight(0.8f), if (h.muertes > 0) c.rojo else c.tinta)
            }
        }
    }
}

/**
 * Cómo juega un acompañante (v1.269): con el grupo o por su cuenta (con «Juntos en grupo», su interruptor «Por su cuenta»). Por su cuenta,
 * su mapa (dónde caza y por qué, o el que le conviene, con «Ir»), el que le fijaste (con «Soltar») y «Elegir su mapa» (Mapas, con sus
 * números). La principal no la tiene.
 */
@Composable
private fun TarjetaComoJuega(p: VistaPersonaje, control: ControlUi, nav: EstadoNav) {
    val s = p.porSuCuenta ?: return
    if (!p.conectado || (!s.sePuedeMarcar && !s.independiente)) return
    val c = ro
    Tarjeta(relleno = PaddingValues(horizontal = 14.dp, vertical = 12.dp), espacio = 10f) {
        Row(Modifier.heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("CÓMO JUEGA", letra(12f, 700, c.tinta2, espacio = 0.08f), Modifier.weight(1f), lineas = 1)
            if (s.independiente) PildoraTexto("Por su cuenta", c.oro)
            else PildoraTexto("Con el grupo", c.acentoTinta, fondo = c.acentoFondo)
        }
        if (s.sePuedeMarcar) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Texto("Por su cuenta", letra(14.5f, 600, c.tinta), lineas = 1)
                    Texto("No va con el grupo: elige su mapa, hace sus misiones con su piloto y va sola a la tienda.",
                        letra(12.5f, 500, c.tinta3, alto = 1.35f))
                }
                Interruptor(s.marcado) { nav.aviso.mostrar(control.porSuCuenta(p.clave, it)) }
            }
        }
        if (s.independiente) {
            if (s.sePuedeMarcar) Separador()
            LineaDeDato(if (s.fijado != null) "map-pin" else "map", s.mapa ?: "Elige su mapa en cuanto lleguen sus números.", c.tinta2,
                colorIcono = if (s.fijado != null) c.oro else null)
            s.propuesto?.let { m ->
                BotonPrincipal("Ir a $m", Modifier.fillMaxWidth(), alto = 44f, radio = 11f, tam = 14f) { nav.aviso.mostrar(control.irAlMapaPropuesto(p.clave)) }
            }
            s.fijado?.let { m ->
                BotonSecundario("Soltar $m: que elija la app", Modifier.fillMaxWidth(), alto = 42f, icono = "map-pin") {
                    nav.aviso.mostrar(control.soltarMapa(p.clave))
                }
            }
            BotonSecundario("Elegir su mapa en Mapas", Modifier.fillMaxWidth(), alto = 42f, icono = "map") {
                nav.elegido = p.clave; nav.mapaAbierto = -1; nav.ir(Pestana.MAPAS)
            }
        }
    }
}

/**
 * El piloto de misiones de [p] (v1.269), arriba de sus misiones: qué hace, «Pausar» o «Reanudar» y, si tiene un capítulo por hacer, «Hacer
 * su Historia».
 */
@Composable
private fun PilotoDeLaFicha(p: VistaPersonaje, pv: PilotoVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val historiaAbajo = p.misiones.any { it.id == "historia" }
    val botonHistoria = pv.hayHistoria && !pv.historia && !historiaAbajo
    if (pv.enCola == 0 && !botonHistoria) return
    val suyo = if (p.ranura == null) "El piloto" else "Su piloto"
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono("bot", if (pv.pausado) c.ambar else c.enlace, 15f)
            Texto(when {
                pv.enCola == 0 -> "$suyo de misiones no lleva ninguna."
                pv.pausado -> "$suyo de misiones está en pausa (${pv.enCola} en su cola)."
                else -> pv.texto ?: "$suyo de misiones lleva ${pv.enCola}."
            }, letra(12.5f, 500, if (pv.pausado) c.ambar else c.tinta2, alto = 1.35f), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (pv.enCola > 0) BotonSecundario(if (pv.pausado) "Reanudar" else "Pausar", Modifier.weight(1f), alto = 40f, icono = if (pv.pausado) "play" else "pause") {
                nav.aviso.mostrar(control.pausarPiloto(p.clave, !pv.pausado))
            }
            if (botonHistoria) BotonSecundario(if (p.ranura == null) "Hacer la Historia" else "Hacer su Historia", Modifier.weight(1f), alto = 40f, icono = "book-open") {
                nav.aviso.mostrar(control.misionEnPiloto(p.clave, MisionVista("historia", "Historia", "Historia", 0, 1, false), true))
            }
        }
    }
    if (p.misiones.isNotEmpty()) Separador()
}

/** Las misiones que [p] puede empezar (v1.269), plegadas: cada una con «Hacer» (su piloto la acepta, la caza y la entrega). */
@Composable
private fun ParaEmpezar(p: VistaPersonaje, control: ControlUi, nav: EstadoNav) {
    val c = ro
    var abierta by remember(p.clave) { mutableStateOf(false) }
    if (p.misiones.isNotEmpty()) Separador()
    Row(Modifier.fillMaxWidth().heightIn(min = 46.dp).filaTocable { abierta = !abierta }, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icono("plus", c.enlace, 15f)
        Texto("Para empezar · ${p.paraEmpezar.size}", letra(13.5f, 600, c.enlace), Modifier.weight(1f), lineas = 1)
        Icono(if (abierta) "chevron-up" else "chevron-down", c.tinta3, 16f)
    }
    if (abierta) p.paraEmpezar.forEach { m -> Separador(); FilaMision(p.clave, m, false, control, nav) }
}

/** Un icono y un dato en una línea (con algo a la derecha). */
@Composable
private fun LineaDeDato(icono: String, texto: String, color: Color = ro.tinta2, colorIcono: Color? = null, derecha: (@Composable () -> Unit)? = null) {
    val c = ro
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icono(icono, colorIcono ?: c.tinta3, 15f)
        Texto(texto, letra(13f, 500, color, alto = 1.3f), Modifier.weight(1f), lineas = 2)
        derecha?.invoke()
    }
}

// ── Las partes ──────────────────────────────────────────────────────────────────────────────

@Composable
private fun PartesDeLaFicha(p: VistaPersonaje, pausado: Boolean, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val parada = p.estado == EstadoPj.DETENIDO && p.conectado
    // Misiones (abierta de entrada).
    val listas = p.misiones.count { it.lista }
    val resMisiones = listOfNotNull(
        p.misiones.count { it.piloto == PilotoMision.HACIENDO }.takeIf { it > 0 }?.let { "la hace el piloto" },
        listas.takeIf { it > 0 }?.let { if (it == 1) "1 lista para entregar" else "$it listas para entregar" },
        if (parada && p.misiones.any { !it.lista }) "paradas" else null,
    ).joinToString(" · ").ifBlank { if (p.misiones.isEmpty()) "Sin misiones por ahora" else "En curso" }
    Plegable(Seccion.MISIONES, if (p.misiones.isEmpty()) "Misiones" else "Misiones · ${p.misiones.size}", resMisiones.replaceFirstChar { it.uppercase() },
        nav, "scroll-text") {
        // Su piloto (v1.269): qué hace, «Pausar» y «Hacer su Historia».
        p.piloto?.let { PilotoDeLaFicha(p, it, control, nav) }
        // Vacía, sin repetir lo que ya dice la línea de arriba («Sin misiones por ahora»).
        if (p.misiones.isEmpty()) Texto(if (p.conectado) "Las que acepte salen aquí, con lo que llevan y su premio."
            else "Sin conectar: sus misiones aparecen al entrar.", letra(13f, 500, c.tinta3), Modifier.padding(vertical = 8.dp))
        p.misiones.forEachIndexed { i, m ->
            if (i > 0) Separador()
            FilaMision(p.clave, m, parada && !m.lista, control, nav)
        }
        // Las que puede empezar (v1.269), con «Hacer».
        if (p.paraEmpezar.isNotEmpty()) ParaEmpezar(p, control, nav)
    }
    // Equipo (abierto de entrada).
    Plegable(Seccion.EQUIPO, "Equipo", resumenDeEquipo(p), nav, "shield") {
        if (p.equipo.isEmpty()) Texto("Todavía no veo su equipo.", letra(13f, 500, c.tinta3), Modifier.padding(vertical = 8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            p.equipo.chunked(2).forEach { fila ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fila.forEach { f -> PiezaDeEquipo(f, Modifier.weight(1f)) { nav.detalle = f.clave } }
                    if (fila.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        if (p.equipo.isNotEmpty()) Texto("Toca una pieza para refinarla, cambiarla o ver dónde cae.", letra(12f, 500, c.tinta3), Modifier.padding(top = 10.dp))
    }
    p.pase?.let { pase ->
        Plegable(Seccion.PASE, "Pase de Batalla", "Nivel ${pase.nivel} de ${pase.de} · ${pase.pendientes} por hacer" +
            (if (pase.premios > 0) " · ${pase.premios} premio${if (pase.premios > 1) "s" else ""}" else ""), nav, "ticket") { ContenidoPase(pase) }
    }
    val b = p.build
    Plegable(Seccion.BUILD, "Build", if (b == null) "Sin build: repartes tú" else b.nombre + (b.fase?.let { " · $it" } ?: "") +
        (if (b.libres > 0) " · ${b.libres} libres" else ""), nav, "trophy") { ContenidoBuild(p, nav) }
    val ataque = p.habilidades.count { it.uso == UsoHabilidad.ATAQUE }
    val apoyo = p.habilidades.count { it.uso == UsoHabilidad.APOYO }
    Plegable(Seccion.HABILIDADES, "Habilidades", if (p.habilidades.isEmpty()) "Todavía no las veo" else listOfNotNull("${p.habilidades.size}",
        ataque.takeIf { it > 0 }?.let { "$it de ataque" }, apoyo.takeIf { it > 0 }?.let { "$it de apoyo" }).joinToString(" · "), nav, "zap") {
        ContenidoHabilidades(p)
    }
    val seVenden = p.mochila.count { it.motivo == null && it.valor.any(Char::isDigit) }
    Plegable(Seccion.MOCHILA, "Mochila", if (p.mochila.isEmpty()) "Vacía" else listOfNotNull("${p.mochila.size} objetos",
        seVenden.takeIf { it > 0 }?.let { "$it se venden" }, p.resumen.pesoPct?.let { "peso $it %" }).joinToString(" · "), nav, "backpack") {
        ContenidoMochila(p)
    }
    val k = p.combate
    Plegable(Seccion.COMBATE, "Daño", resumenDeCombate(k, pausado), nav, "activity") {
        if (k == null) Texto("Todavía no hay combate: el juego manda su medidor mientras caza.", letra(13f, 500, c.tinta3), Modifier.padding(vertical = 8.dp))
        else ContenidoCombate(k, pausado)
    }
    Plegable(Seccion.BOT, "Bot del juego", resumenDelBot(p.botJuego, p.conectado), nav, "bot") { EditorBotDelJuego(p, control, nav) }
}

/** «7 piezas · arma +7 · 1 mejora · 1 vacía». */
fun resumenDeEquipo(p: VistaPersonaje): String {
    if (p.equipo.isEmpty()) return "Todavía no lo veo"
    val arma = p.equipo.firstOrNull { it.ranura == "Arma" && it.estado != EstadoFila.VACIO }
    val mejoras = p.equipo.count { it.estado == EstadoFila.MEJORA }
    val vacias = p.equipo.count { it.estado == EstadoFila.VACIO && it.ranura != "Munición" }
    return listOfNotNull(
        "${p.equipo.count { it.estado != EstadoFila.VACIO }} piezas",
        arma?.let { "arma +${it.refino}" },
        if (p.resumen.municionFalta != null) "sin munición" else null,
        mejoras.takeIf { it > 0 }?.let { if (it == 1) "1 mejora" else "$it mejoras" },
        vacias.takeIf { it > 0 }?.let { if (it == 1) "1 vacía" else "$it vacías" },
        if (mejoras == 0 && vacias == 0 && p.resumen.municionFalta == null) "al día" else null,
    ).joinToString(" · ")
}

/** «1,24 k daño/s · 307 monstruos/h · 0 muertes» (o la cura, o lo calculado). */
private fun resumenDeCombate(k: CombateVista?, pausado: Boolean): String {
    if (k == null) return "Sin medir todavía"
    if (pausado) return "En pausa"
    val muertes = k.muertes?.let { if (it == 1L) "1 muerte" else "$it muertes" }
    return when {
        (k.curaSeg ?: 0) > (k.danoSeg ?: 0) -> listOfNotNull("Cura ${cifraCorta((k.curaSeg ?: 0L).toDouble())}/s", muertes).joinToString(" · ")
        k.medido -> listOfNotNull("${cifraCorta((k.danoSeg ?: 0L).toDouble())} daño/s", k.abatesHora?.let { "${cifraCorta(it.toDouble())} monstruos/h" }, muertes)
            .joinToString(" · ")
        else -> listOfNotNull(k.abatesHora?.let { "${cifraCorta(it.toDouble())} monstruos/h" }, "calculado").joinToString(" · ")
    }
}

/**
 * Una parte de la ficha que se abre y se cierra con un toque: su título, su resumen (lo que se ve cerrada) y lo de adentro. Si se pidió
 * ([EstadoNav.enfocar]), baja hasta ella.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Plegable(s: Seccion, titulo: String, resumen: String, nav: EstadoNav, icono: String, contenido: @Composable ColumnScope.() -> Unit) {
    val c = ro
    val abierta = nav.abierta(s)
    val pedir = remember { BringIntoViewRequester() }
    LaunchedEffect(nav.enfocar) {
        if (nav.enfocar == s) { delay(450); pedir.bringIntoView(); nav.enfocar = null }
    }
    val forma = redondo(16f)
    Column(Modifier.fillMaxWidth().bringIntoViewRequester(pedir).background(c.superficie, forma).marco(c.borde, forma).clip(forma)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).filaTocable { nav.alternar(s) }.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icono(icono, c.tinta2, 19f)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Texto(titulo, letra(15f, 600, c.tinta), lineas = 1)
                Texto(resumen, letra(12.5f, 500, c.tinta2), lineas = 1)
            }
            Icono(if (abierta) "chevron-up" else "chevron-down", c.tinta3, 18f, trazo = 2.2f)
        }
        AnimatedVisibility(abierta, enter = fadeIn(tween(200)) + expandVertically(tween(250)), exit = fadeOut(tween(150)) + shrinkVertically(tween(200))) {
            Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), content = contenido)
        }
    }
}

/** Una pieza en la cuadrícula del equipo: la ranura, el nombre con su refino y la nota (el siguiente refino, una mejora, vacía). */
@Composable
private fun PiezaDeEquipo(f: FilaEquipo, modifier: Modifier, alTocar: () -> Unit) {
    val c = ro
    val (nota, colorNota) = notaDeFila(f, c)
    val borde = when (f.estado) { EstadoFila.VACIO -> c.rojo.al(0.45f); EstadoFila.MEJORA -> c.acento.al(0.5f); else -> c.borde }
    Column(modifier.heightIn(min = 72.dp).background(c.superficieAlta, redondo(12f)).marco(borde, redondo(12f)).clip(redondo(12f))
        .filaTocable(alTocar = alTocar).padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Texto(f.ranura.uppercase(), letra(11f, 600, c.tinta3, espacio = 0.04f), lineas = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Texto(f.nombre, letra(13.5f, 600, if (f.estado == EstadoFila.VACIO) c.tinta3 else c.tinta), Modifier.weight(1f), lineas = 1)
            if (f.refino > 0) Texto("+${f.refino}", cifra(13f, c.oro, cifras = true), lineas = 1)
        }
        val abajo = nota.ifBlank { f.datos ?: "" }
        if (abajo.isNotBlank()) Texto(abajo, letra(11.5f, 500, if (nota.isBlank()) c.tinta3 else colorNota), lineas = 1)
    }
}

/** La nota de una pieza del equipo y su color. */
fun notaDeFila(f: FilaEquipo, c: EsquemaRo): Pair<String, Color> {
    if (f.estado == EstadoFila.MEJORA) return (f.nota ?: "mejor en tienda") to c.enlace
    if (f.estado == EstadoFila.VACIO) return (f.nota ?: "vacía") to c.rojo
    val r = f.forja ?: return (f.nota ?: "") to c.tinta3
    val s = r.siguiente ?: return "al máximo" to c.tinta3
    return if (s.chancePct >= 100.0) "+${s.a} seguro" to c.verde else "+${s.a} · ${porcentaje(s.chancePct)}" to c.tinta3
}

/** «40 %» (sin decimales salvo por debajo de 10, «7,5 %»). */
fun porcentaje(p: Double): String = if (p < 10 && p % 1.0 != 0.0) "%.1f %%".format(p).replace('.', ',') else "${p.toInt()} %"

@Composable
fun Vacio(texto: String) {
    Texto(texto, letra(14f, 500, ro.tinta3), Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
}

fun colorDeRiesgo(r: Riesgo, c: EsquemaRo): Color = when (r) {
    Riesgo.SEGURO -> c.verde
    Riesgo.POCIONES -> c.ambar
    Riesgo.ARRIESGADO -> c.naranja
    Riesgo.MORTAL -> c.rojo
}

// ── Build, habilidades y mochila ─────────────────────────────────────────────────────────────

@Composable
private fun ContenidoBuild(p: VistaPersonaje, nav: EstadoNav) {
    val c = ro
    val b = p.build
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (b != null) {
                    Texto((if (b.porTi) "Elegida por ti" else "Elegida por la app") + (b.fase?.let { " · $it" } ?: ""),
                        letra(12f, 600, if (b.porTi) c.tinta2 else c.ambar))
                    Texto(b.nombre, cifra(17f, c.tinta))
                } else {
                    Texto("Sin build", letra(12f, 600, c.ambar))
                    Texto("Repartes tú", cifra(17f, c.tinta))
                }
            }
            BotonSecundario("Cambiar", alto = 40f) { nav.elegirBuild = true }
        }
        if (b != null) {
            b.atributos.chunked(3).forEach { fila ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fila.forEach { a -> Atributo(a, Modifier.weight(1f)) }
                    repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            b.sigue?.let { s ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto("Sigue", letra(12.5f, 500, c.tinta3))
                    Texto(s, letra(13.5f, 600, c.tinta), Modifier.weight(1f))
                }
            }
            if (b.libres > 0) Texto("${b.libres} punto${if (b.libres == 1) "" else "s"} libre${if (b.libres == 1) "" else "s"} · se reparten solos",
                letra(13f, 600, c.ambar))
        }
    }
}

@Composable
private fun Atributo(a: AtributoVista, modifier: Modifier) {
    val c = ro
    val llego = a.tiene >= a.meta
    Column(modifier.background(c.superficieAlta, redondo(12f)).padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Texto(a.nombre, letra(12f, 600, c.tinta2), Modifier.alignByBaseline())
            Spacer(Modifier.weight(1f))
            Texto(a.tiene.toString(), cifra(16f, if (llego) c.verde else c.tinta), Modifier.alignByBaseline(), lineas = 1)
            Texto(" / ${a.meta}", letra(11.5f, 500, c.tinta3), Modifier.alignByBaseline(), lineas = 1)
        }
        Barra(if (a.meta > 0) a.tiene.toFloat() / a.meta else 1f, alto = 4f, radio = 2f, color = if (llego) c.verde else c.acento, carril = c.divisor,
            curva = FastOutSlowInEasing, redondoRelleno = false)
    }
}

fun colorDeUso(u: UsoHabilidad, c: EsquemaRo): Color = when (u) {
    UsoHabilidad.ATAQUE -> c.acento
    UsoHabilidad.APOYO -> c.azul
    UsoHabilidad.PASIVA -> c.tinta2
    UsoHabilidad.SIN_USO -> c.apagado
}

@Composable
private fun ContenidoHabilidades(p: VistaPersonaje) {
    val c = ro
    if (p.habilidades.isEmpty()) { Texto("Todavía no veo sus habilidades.", letra(13f, 500, c.tinta3), Modifier.padding(vertical = 8.dp)); return }
    p.habilidades.forEachIndexed { i, h ->
        if (i > 0) Separador()
        Row(Modifier.fillMaxWidth().heightIn(min = 46.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Texto(h.nombre, letra(14f, 600, if (h.uso == UsoHabilidad.SIN_USO) c.tinta3 else c.tinta), Modifier.weight(1f))
            Texto("Nv ${h.nivel}", letra(12.5f, 500, c.tinta3), lineas = 1)
            PildoraTexto(h.uso.texto, colorDeUso(h.uso, c), tam = 11.5f, relleno = PaddingValues(horizontal = 9.dp, vertical = 4.dp), anchoMin = 60.dp)
        }
    }
}

/** La mochila: cada objeto con lo que da en la tienda o, si lo guarda, por qué (v1.265: antes decía solo «guardar»). */
@Composable
private fun ContenidoMochila(p: VistaPersonaje) {
    val c = ro
    if (p.mochila.isEmpty()) { Texto("La mochila está vacía.", letra(13f, 500, c.tinta3), Modifier.padding(vertical = 8.dp)); return }
    p.mochila.forEachIndexed { i, m ->
        if (i > 0) Separador()
        Column(Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // El precio pegado a la derecha (con el nombre y un Spacer con peso, quedaba a la mitad de la fila).
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto(m.nombre, letra(14f, 600, c.tinta), Modifier.weight(1f, fill = false), lineas = 1)
                    Texto("×${miles(m.cantidad.toLong())}", letra(12.5f, 500, c.tinta3), lineas = 1)
                    when (m.etiqueta) {
                        EtiquetaObjeto.CARTA -> PildoraTexto("Carta", c.oro, tam = 11f, relleno = PaddingValues(horizontal = 8.dp, vertical = 3.dp))
                        EtiquetaObjeto.REFINO -> PildoraTexto("Refino", c.verde, tam = 11f, relleno = PaddingValues(horizontal = 8.dp, vertical = 3.dp))
                        null -> Unit
                    }
                }
                Texto(if (m.motivo != null) "guarda" else m.valor, letra(13f, 500, if (m.motivo != null) c.tinta3 else c.tinta2, cifras = true), lineas = 1,
                    alinear = TextAlign.End)
            }
            m.motivo?.let { Texto("Lo guarda: $it", letra(12f, 500, c.tinta3), lineas = 2) }
        }
    }
}
