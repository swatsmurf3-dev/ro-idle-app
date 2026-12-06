package roidle.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Ocupa también el relleno de los lados de la pantalla (el «margin: 0 -16px» de las filas de chips). */
fun Modifier.sangrado(lados: Dp): Modifier = this.layout { m, k ->
    val extra = (lados * 2).roundToPx()
    val p = m.measure(k.copy(minWidth = k.minWidth + extra, maxWidth = k.maxWidth + extra))
    layout(p.width - extra, p.height) { p.place(-lados.roundToPx(), 0) }
}

/** La pestaña Personaje: todo lo del personaje elegido (principal o acompañante, lo mismo). */
@Composable
fun PantallaPersonaje(p: VistaPersonaje, pausados: Boolean, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val pausado = pausados && p.conectado
    val estado = if (pausado) EstadoPj.PAUSA else p.estado
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TituloOrnamental(p.nombre, 32f) {
                val nv = listOfNotNull(p.nivelBase, p.nivelClase).joinToString(" / ")
                if (nv.isNotEmpty()) Texto("Nv $nv", nunito(13f, 700, c.tinta2), lineas = 1)
            }
            Row { PildoraDeEstado(estado, if (pausado) "En pausa" else p.frase) }
        }
        val aviso = p.aviso
        if (aviso != null && !pausado) {
            Entrada(aviso.texto, 400) {
                Row(Modifier.fillMaxWidth().background(c.rojo.al(0.1f), redondo(16f)).marco(c.rojo.al(0.4f), redondo(16f))
                    .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Texto(aviso.texto, nunito(14f, 700, c.tinta, alto = 1.35f), Modifier.weight(1f))
                    if (aviso.boton != null && aviso.accion != null) {
                        Box(Modifier.presionable(0.95f) {
                            when (aviso.accion) {
                                AccionAviso.ELEGIR_BUILD -> { nav.seccion = Seccion.BUILD; nav.elegirBuild = true }
                                AccionAviso.VER_REGISTRO -> nav.ir(Pestana.REGISTRO)
                                else -> nav.aviso.mostrar(control.resolverAviso(p.clave, aviso.accion))
                            }
                        }
                            .background(c.oro, redondo(12f)).padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Texto(aviso.boton, nunito(13f, 800, c.sobreOro), lineas = 1)
                        }
                    }
                }
            }
        }
        TarjetaVitales(p)
        TarjetaExp(p, pausado)
        Row(Modifier.sangrado(16.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Seccion.entries.forEach { s -> Chip(s.texto, nav.seccion == s) { nav.seccion = s } }
        }
        Entrada(nav.seccion to p.clave, 300) {
            when (nav.seccion) {
                Seccion.RESUMEN -> SeccionResumen(p, control, nav)
                Seccion.EQUIPO -> SeccionEquipo(p, nav)
                Seccion.BUILD -> SeccionBuild(p, nav)
                Seccion.HABILIDADES -> SeccionHabilidades(p)
                Seccion.MOCHILA -> SeccionMochila(p)
                Seccion.MISIONES -> SeccionMisiones(p, control, nav)
            }
        }
    }
}

/** La píldora con el punto que late (solo cazando o apoyando). */
@Composable
fun PildoraDeEstado(estado: EstadoPj, frase: String) {
    val c = ro
    val color = colorDeEstado(estado, c)
    val late = estado == EstadoPj.CAZANDO || estado == EstadoPj.APOYANDO
    Row(Modifier.background(color.tinte, Pildora).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val pulso = if (late) vaivenInfinito(0f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Restart), 0.8f, "pulso") else -1f
        Box(Modifier.size(8.dp).drawBehind {
            if (pulso in 0f..0.7f) {
                // box-shadow 0 → 9 dp que se desvanece (70 % del ciclo).
                val f = pulso / 0.7f
                drawCircle(color.al(1f - f), radius = size.minDimension / 2 + 9.dp.toPx() * f)
            }
        }.background(color, CircleShape))
        Texto(frase, nunito(13.5f, 800, color), lineas = 1)
    }
}

@Composable
private fun TarjetaVitales(p: VistaPersonaje) {
    val c = ro
    Tarjeta(espacio = 14f) {
        Vital("HP", c.rojo, p.hp, p.hpMax, listOf(Color(0xFFC94A45), c.rojo))
        Vital("SP", c.azul, p.sp, p.spMax, listOf(Color(0xFF4A7FD6), c.azul))
    }
}

@Composable
private fun Vital(rotulo: String, color: Color, valor: Long, maximo: Long, degradado: List<Color>) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Texto(rotulo, nunito(13f, 800, color), Modifier.alignByBaseline())
            Spacer(Modifier.weight(1f))
            Texto(miles(valor), fredoka(18f, c.tinta, cifras = true), Modifier.alignByBaseline(), lineas = 1)
            Texto("/ ${miles(maximo)}", nunito(13f, 700, c.tinta3), Modifier.alignByBaseline(), lineas = 1)
        }
        Barra(if (maximo > 0) valor.toFloat() / maximo else 0f, alto = 10f, degradado = degradado)
    }
}

@Composable
private fun TarjetaExp(p: VistaPersonaje, pausado: Boolean) {
    val c = ro
    Tarjeta(degradado = true, borde = c.oro.al(0.3f), espacio = 12f) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto("EXP POR HORA", rotulo(c.oro))
                Texto(if (pausado) "—" else p.expHora, fredoka(34f, c.tinta, alto = 1f, cifras = true), lineas = 1)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto("sube en", nunito(12f, 700, c.tinta2))
                Texto(if (pausado) "en pausa" else p.subeEn, fredoka(22f, c.oro, alto = 1f), lineas = 1)
            }
        }
        val alto = 16.4.dp
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Texto("Base", nunito(12f, 700, c.tinta2), Modifier.height(alto))
                Texto("Clase", nunito(12f, 700, c.tinta2), Modifier.height(alto))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.height(alto), contentAlignment = Alignment.Center) { Barra((p.basePct ?: 0) / 100f, alto = 5f, radio = 3f, color = c.oro, duracion = 800) }
                Box(Modifier.height(alto), contentAlignment = Alignment.Center) { Barra((p.clasePct ?: 0) / 100f, alto = 5f, radio = 3f, color = c.lila, duracion = 800) }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Texto(p.basePct?.let { "$it %" } ?: "—", nunito(12f, 700, c.tinta, cifras = true), Modifier.height(alto))
                Texto(p.clasePct?.let { "$it %" } ?: "—", nunito(12f, 700, c.tinta, cifras = true), Modifier.height(alto))
            }
        }
    }
}

// ── Resumen ──────────────────────────────────────────────────────────────────────────────────

@Composable
private fun Casilla(modifier: Modifier = Modifier, espacio: Float = 2f, fondo: Color = ro.superficie, borde: Color = ro.borde,
                    contenido: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(modifier.background(fondo, redondo(16f)).marco(borde, redondo(16f)).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(espacio.dp), content = contenido)
}

fun colorDeRiesgo(r: Riesgo, c: EsquemaRo): Color = when (r) {
    Riesgo.SEGURO -> c.verde
    Riesgo.POCIONES -> c.azul
    Riesgo.ARRIESGADO -> c.ambar
    Riesgo.MORTAL -> c.rojo
}

@Composable
private fun SeccionResumen(p: VistaPersonaje, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val r = p.resumen
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Casilla(Modifier.weight(1f).fillMaxHeight()) {
                Texto(r.pocion?.nombre ?: "Pociones", nunito(12f, 700, c.tinta2), lineas = 1)
                Texto(r.pocion?.cantidad?.let { miles(it.toLong()) } ?: "—", fredoka(24f, c.tinta, cifras = true), lineas = 1)
                r.pocion?.dura?.let { Texto("para $it", nunito(12f, 700, c.tinta3), lineas = 1) }
            }
            Casilla(Modifier.weight(1f).fillMaxHeight(), espacio = 6f) {
                Texto("Peso", nunito(12f, 700, c.tinta2))
                Texto(r.pesoPct?.let { "$it %" } ?: "—", fredoka(24f, c.tinta, alto = 1f, cifras = true), lineas = 1)
                Barra((r.pesoPct ?: 0) / 100f, alto = 5f, radio = 3f, color = if ((r.pesoPct ?: 0) >= 70) c.ambar else c.verde,
                    curva = androidx.compose.animation.core.FastOutSlowInEasing, redondoRelleno = false)
            }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Casilla(Modifier.weight(1f).fillMaxHeight()) {
                Texto("Zeny", nunito(12f, 700, c.tinta2))
                Texto(r.zeny?.let { miles(it) } ?: "—", fredoka(20f, c.tinta, cifras = true), lineas = 1)
            }
            Casilla(Modifier.weight(1f).fillMaxHeight()) {
                Texto("Botín de hoy", nunito(12f, 700, c.tinta2))
                Texto(r.botinHoy?.let { miles(it) + " z" } ?: "—", fredoka(20f, c.oro, cifras = true), lineas = 1)
            }
        }
        if (r.municionFalta != null) {
            Row(Modifier.fillMaxWidth().background(c.rojo.al(0.08f), redondo(16f)).marco(c.rojo.al(0.35f), redondo(16f))
                .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Texto("Munición", nunito(13f, 700, c.tinta2), Modifier.weight(1f))
                Texto(r.municionFalta, nunito(14f, 800, c.rojo), lineas = 1)
            }
        }
        Row(Modifier.fillMaxWidth().background(c.superficie, redondo(16f)).marco(c.borde, redondo(16f)).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icono("map-pin", c.tinta3, 18f)
            Texto(r.mapa ?: "Sin mapa", nunito(14f, 800, c.tinta), Modifier.weight(1f), lineas = 1)
            r.riesgo?.let { Texto(it.texto, nunito(12.5f, 800, colorDeRiesgo(it, c)), lineas = 1) }
        }
        // Jugarlo tú en el juego (el flujo de siempre: la app lo suelta y lo retomas con «Volver al automático»).
        if (p.conectado && !p.aMano) {
            BotonDelineado("Jugar a mano", Modifier.fillMaxWidth().padding(top = 4.dp), color = c.tinta2, borde = c.bordeFuerte, alto = 46f, tam = 14f) {
                nav.aviso.mostrar(control.jugarAMano(p.clave))
            }
        }
    }
}

// ── Equipo ───────────────────────────────────────────────────────────────────────────────────

/** La nota de la derecha de una fila del equipo y su color. */
fun notaDeFila(f: FilaEquipo, c: EsquemaRo): Pair<String, Color> {
    if (f.estado == EstadoFila.MEJORA) return (f.nota ?: "mejor en tienda") to c.ambar
    if (f.estado == EstadoFila.VACIO) return (f.nota ?: "vacía") to c.rojo
    val r = f.forja ?: return (f.nota ?: "") to c.tinta3
    val s = r.siguiente ?: return "al máximo" to c.tinta3
    return if (s.chancePct >= 100.0) "+${s.a} seguro" to c.verde else "+${s.a} · ${porcentaje(s.chancePct)}" to c.tinta3
}

/** «40 %» (sin decimales salvo por debajo de 10, «7,5 %»). */
fun porcentaje(p: Double): String = if (p < 10 && p % 1.0 != 0.0) "%.1f %%".format(p).replace('.', ',') else "${p.toInt()} %"

@Composable
private fun SeccionEquipo(p: VistaPersonaje, nav: EstadoNav) {
    val c = ro
    if (p.equipo.isEmpty()) { Vacio("Todavía no veo su equipo."); return }
    TarjetaLista {
        p.equipo.forEach { f ->
            val (nota, colorNota) = notaDeFila(f, c)
            Row(Modifier.fillMaxWidth().heightIn(min = 54.dp)
                .filaTocable(if (f.estado == EstadoFila.MEJORA) c.ambar.al(0.07f) else Color.Transparent) { nav.detalle = f.clave }
                .padding(start = 14.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Texto(f.ranura, nunito(12f, 700, c.tinta3), Modifier.width(78.dp), lineas = 1)
                Texto(conRefino(f.refino, f.nombre, c.oro), nunito(14.5f, 800, if (f.estado == EstadoFila.VACIO) c.tinta3 else c.tinta), Modifier.weight(1f), lineas = 2)
                if (nota.isNotEmpty()) Texto(nota, nunito(12f, 700, colorNota), lineas = 2, alinear = TextAlign.End, modifier = Modifier.widthInMax(150.dp))
                Icono("chevron-right", c.apagado2, 14f, trazo = 2.5f)
            }
            Separador()
        }
    }
}

private fun Modifier.widthInMax(d: Dp) = this.then(Modifier.layout { m, k ->
    val p = m.measure(k.copy(maxWidth = minOf(k.maxWidth, d.roundToPx())))
    layout(p.width, p.height) { p.place(0, 0) }
})

@Composable
fun Vacio(texto: String) {
    Texto(texto, nunito(14f, 700, ro.tinta3), Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
}

// ── Build ────────────────────────────────────────────────────────────────────────────────────

@Composable
private fun SeccionBuild(p: VistaPersonaje, nav: EstadoNav) {
    val c = ro
    val b = p.build
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().background(c.superficie, redondo(18f)).marco(c.oro.al(0.3f), redondo(18f)).padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (b != null) {
                    Texto((if (b.porTi) "Elegida por ti" else "Elegida por la app") + (b.fase?.let { " · $it" } ?: ""),
                        nunito(12f, 800, if (b.porTi) c.tinta2 else c.ambar))
                    Texto(b.nombre, fredoka(19f, c.tinta))
                } else {
                    Texto("Sin build", nunito(12f, 800, c.ambar))
                    Texto("Repartes tú", fredoka(19f, c.tinta))
                }
            }
            BotonSecundario("Cambiar") { nav.elegirBuild = true }
        }
        if (b != null) {
            b.atributos.chunked(3).forEach { fila ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fila.forEach { a -> Atributo(a, Modifier.weight(1f)) }
                    repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            b.sigue?.let { s ->
                Row(Modifier.fillMaxWidth().background(c.superficie, redondo(14f)).marco(c.borde, redondo(14f)).padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Texto("Sigue", nunito(12.5f, 700, c.tinta3))
                    Texto(s, nunito(14f, 800, c.tinta), Modifier.weight(1f))
                }
            }
            if (b.libres > 0) Texto("${b.libres} punto${if (b.libres == 1) "" else "s"} libre${if (b.libres == 1) "" else "s"} · se reparten solos",
                nunito(13f, 800, c.oro), Modifier.padding(horizontal = 4.dp))
        }
    }
}

@Composable
private fun Atributo(a: AtributoVista, modifier: Modifier) {
    val c = ro
    val llego = a.tiene >= a.meta
    Column(modifier.background(c.superficie, redondo(14f)).marco(c.borde, redondo(14f)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Texto(a.nombre, nunito(12f, 800, c.tinta2), Modifier.alignByBaseline())
            Spacer(Modifier.weight(1f))
            Texto(a.tiene.toString(), fredoka(17f, if (llego) c.verde else c.tinta), Modifier.alignByBaseline(), lineas = 1)
            Texto(" / ${a.meta}", nunito(12f, 700, c.tinta3), Modifier.alignByBaseline(), lineas = 1)
        }
        Barra(if (a.meta > 0) a.tiene.toFloat() / a.meta else 1f, alto = 4f, radio = 2f, color = if (llego) c.verde else c.oro,
            curva = androidx.compose.animation.core.FastOutSlowInEasing, redondoRelleno = false)
    }
}

// ── Habilidades y mochila ──────────────────────────────────────────────────────────────────

fun colorDeUso(u: UsoHabilidad, c: EsquemaRo): Color = when (u) {
    UsoHabilidad.ATAQUE -> c.oro
    UsoHabilidad.APOYO -> c.azul
    UsoHabilidad.PASIVA -> c.tinta2
    UsoHabilidad.SIN_USO -> c.apagado
}

@Composable
private fun SeccionHabilidades(p: VistaPersonaje) {
    val c = ro
    if (p.habilidades.isEmpty()) { Vacio("Todavía no veo sus habilidades."); return }
    TarjetaLista {
        p.habilidades.forEach { h ->
            val color = colorDeUso(h.uso, c)
            Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Texto(h.nombre, nunito(14.5f, 800, if (h.uso == UsoHabilidad.SIN_USO) c.tinta3 else c.tinta), Modifier.weight(1f))
                Texto("Nv ${h.nivel}", nunito(12.5f, 700, c.tinta3), lineas = 1)
                PildoraTexto(h.uso.texto, color, tam = 12f, relleno = PaddingValues(horizontal = 9.dp, vertical = 5.dp), anchoMin = 62.dp)
            }
            Separador()
        }
    }
}

@Composable
private fun SeccionMochila(p: VistaPersonaje) {
    val c = ro
    if (p.mochila.isEmpty()) { Vacio("La mochila está vacía."); return }
    TarjetaLista {
        p.mochila.forEach { m ->
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Texto(m.nombre, nunito(14.5f, 800, c.tinta), Modifier.weight(1f, fill = false))
                    Texto("×${m.cantidad}", nunito(12.5f, 700, c.tinta3), lineas = 1)
                    when (m.etiqueta) {
                        EtiquetaObjeto.CARTA -> PildoraTexto("Carta", c.oro, tam = 11f, fondo = c.oro.al(0.14f), relleno = PaddingValues(horizontal = 8.dp, vertical = 4.dp))
                        EtiquetaObjeto.REFINO -> PildoraTexto("Refino", c.verde, tam = 11f, fondo = c.verde.al(0.12f), relleno = PaddingValues(horizontal = 8.dp, vertical = 4.dp))
                        null -> Unit
                    }
                }
                Texto(m.valor, nunito(13f, 700, c.tinta2, cifras = true), lineas = 1)
            }
            Separador()
        }
    }
}

// ── Misiones ─────────────────────────────────────────────────────────────────────────────────

@Composable
private fun SeccionMisiones(p: VistaPersonaje, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        p.pase?.let { pase ->
            Tarjeta(degradado = true, borde = c.oro.al(0.3f), radio = 18f, relleno = PaddingValues(horizontal = 16.dp, vertical = 14.dp), espacio = 8f) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto("PASE DE BATALLA", rotulo(c.oro), Modifier.alignByBaseline())
                    Spacer(Modifier.weight(1f))
                    Texto(pase.nivel.toString(), fredoka(20f, c.tinta), Modifier.alignByBaseline())
                    Texto(" / ${pase.de}", nunito(13f, 700, c.tinta3), Modifier.alignByBaseline())
                }
                Barra(if (pase.de > 0) pase.nivel.toFloat() / pase.de else 0f, alto = 6f, radio = 3f, color = c.oro,
                    curva = androidx.compose.animation.core.FastOutSlowInEasing, redondoRelleno = false)
                Row(Modifier.fillMaxWidth()) {
                    Texto("${pase.pendientes} misi${if (pase.pendientes == 1) "ón" else "ones"} por hacer", nunito(12.5f, 700, c.tinta2), lineas = 1)
                    Spacer(Modifier.weight(1f))
                    Texto(if (pase.premios > 0) "${pase.premios} premio${if (pase.premios > 1) "s" else ""} por recoger" else "Sin premios pendientes",
                        nunito(12.5f, 700, if (pase.premios > 0) c.oro else c.tinta3), lineas = 1)
                }
            }
        }
        if (p.misiones.isEmpty()) Vacio("Sin misiones por ahora.")
        p.misiones.forEach { m ->
            Column(Modifier.fillMaxWidth().background(c.superficie, redondo(16f)).marco(if (m.lista) c.oro.al(0.5f) else c.borde, redondo(16f))
                .padding(horizontal = 14.dp, vertical = 13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto(m.nombre, nunito(15f, 800, c.tinta), Modifier.weight(1f).alignByBaseline())
                    Texto(m.tipo, nunito(12f, 700, c.tinta3), Modifier.alignByBaseline(), lineas = 1)
                }
                if (m.lista) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Texto("¡Lista para entregar!", nunito(13f, 800, c.oro), Modifier.weight(1f))
                        Box(Modifier.presionable { nav.aviso.mostrar(control.entregarMision(p.clave, m)) }.background(c.oro, redondo(12f))
                            .padding(horizontal = 14.dp, vertical = 9.dp)) {
                            Texto("Entregar", nunito(13f, 800, c.sobreOro), lineas = 1)
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.weight(1f)) {
                            Barra(if (m.meta > 0) m.progreso.toFloat() / m.meta else 0f, alto = 5f, radio = 3f, color = c.verde,
                                curva = androidx.compose.animation.core.FastOutSlowInEasing, redondoRelleno = false)
                        }
                        Texto("${m.progreso} / ${m.meta}", nunito(12.5f, 800, c.tinta, cifras = true), lineas = 1)
                    }
                }
            }
        }
    }
}
