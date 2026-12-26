package roidle.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** La hoja de detalle de una pieza del equipo: refino, límite automático, «Intentar» y lo que conviene. */
@Composable
fun HojaObjeto(p: VistaPersonaje, f: FilaEquipo, control: ControlUi, nav: EstadoNav) {
    val c = ro
    var refinandoAqui by remember(f.clave) { mutableStateOf(false) }
    val refinando = refinandoAqui || f.refinando
    // Las animaciones del resultado: el «pop» del nivel nuevo, el destello de la hoja y el temblor del medidor.
    val pop = remember(f.clave) { Animatable(1f) }
    var popEn by remember(f.clave) { mutableIntStateOf(-1) }
    val destello = remember(f.clave) { Animatable(0f) }
    val temblor = remember(f.clave) { Animatable(0f) }
    val alcance = rememberCoroutineScope()
    fun alResultado(r: ResultadoRefino) {
        refinandoAqui = false
        nav.aviso.mostrar(r.texto)
        alcance.launch {
            if (r.logrado) {
                popEn = r.nuevo - 1
                launch { pop.snapTo(0.3f); pop.animateTo(1f, keyframes { durationMillis = 600; 0.3f at 0; 1.25f at 360 using CurvaRebote; 1f at 600 }) }
                destello.snapTo(0f)
                destello.animateTo(1f, keyframes { durationMillis = 1200; 0f at 0; 1f at 300; 0f at 1200 })
            } else {
                temblor.snapTo(0f)
                temblor.animateTo(0f, keyframes { durationMillis = 500; 0f at 0; -7f at 100; 6f at 200; -4f at 300; 2f at 400; 0f at 500 })
            }
        }
    }
    CuerpoDeHoja(Modifier.drawBehind {
        // inset 0 0 90 rgba(232,190,106,.3): un brillo dorado que entra desde los bordes.
        val a = destello.value * 0.3f
        if (a > 0f) {
            val d = 90.dp.toPx()
            val oro = c.oro
            drawRect(Brush.verticalGradient(listOf(oro.al(a), Color.Transparent), 0f, d))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, oro.al(a)), size.height - d, size.height))
            drawRect(Brush.horizontalGradient(listOf(oro.al(a), Color.Transparent), 0f, d))
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, oro.al(a)), size.width - d, size.width))
        }
    }) {
        // Encabezado: ranura, «+7 Mandoble» y sus datos.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Texto(f.ranura.uppercase(), rotulo(c.acento))
                Row {
                    if (f.refino > 0) Texto("+${f.refino}", cifra(28f, c.oro, alto = 1.1f),
                        Modifier.alignByBaseline().graphicsLayer { scaleX = pop.value; scaleY = pop.value })
                    Texto((if (f.refino > 0) " " else "") + f.nombre, cifra(28f, c.tinta, alto = 1.1f), Modifier.alignByBaseline())
                }
                val datos = listOfNotNull(f.datos, if (f.cartas > 0) "${f.cartas} carta${if (f.cartas > 1) "s" else ""}" else null).joinToString(" · ")
                if (datos.isNotEmpty()) Texto(datos, letra(13f, 500, c.tinta2))
            }
            BotonIcono("x", color = c.tinta, descripcion = "Cerrar") { nav.detalle = null }
        }
        val r = f.forja
        if (r != null) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                MedidorDeRefino(f.refino, r, popEn, pop.value, Modifier.graphicsLayer { translationX = temblor.value.dp.toPx() })
                val s = r.siguiente
                if (s != null) {
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CasillaPaso("Para +${s.a}", Modifier.weight(1f)) { Texto("${s.porIntento} ${s.material}", letra(14.5f, 600, c.tinta)) }
                        CasillaPaso("Éxito", Modifier.weight(1f)) {
                            Texto(porcentaje(s.chancePct), cifra(19f, when {
                                s.chancePct >= 100.0 -> c.verde
                                s.chancePct >= 40.0 -> c.oro
                                else -> c.rojo
                            }, alto = 1.1f))
                        }
                        CasillaPaso("Costo", Modifier.weight(1f)) { Texto("${miles(s.zeny)} z", letra(14.5f, 600, c.tinta), lineas = 1) }
                    }
                    Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (s.chancePct < 100.0) {
                            val baja = if (s.bajaPct > 0) "Si falla: ${porcentaje(s.bajaPct)} de bajar a +${(f.refino - 1).coerceAtLeast(0)}."
                                else "Si falla, sigue en +${f.refino}."
                            Texto(baja, letra(13f, 500, c.ambar))
                        }
                        Texto(if (s.tengo > 0) "Tienes ${s.tengo} ${s.material}." else "No tienes ${s.material}. Solo uso los que ya tienes.",
                            letra(13f, 500, if (s.tengo > 0) c.verde else c.ambar))
                    }
                }
                LimiteAutomatico(f, r) { control.cambiarLimite(p.clave, f, it) }
                when {
                    s == null -> Box(Modifier.fillMaxWidth().heightIn(min = 54.dp).background(c.deshabilitado, redondo(14f)).marco(c.borde, redondo(14f)),
                        contentAlignment = Alignment.Center) { Texto("Refino al máximo", letra(14.5f, 600, c.apagado)) }
                    s.tengo < s.porIntento && !refinando -> BotonDelineado("Buscar dónde cae ${s.material}", Modifier.fillMaxWidth()) {
                        nav.buscarObjeto(ObjetoBuscable(s.materialId, s.material, TipoObjeto.REFINO))
                    }
                    else -> BotonIntentar(if (refinando) "Refinando…" else "Intentar +${s.a} · ${porcentaje(s.chancePct)}", refinando) {
                        if (!refinando) {
                            val aviso = control.intentarRefino(p.clave, f) { alResultado(it) }
                            if (aviso != null) nav.aviso.mostrar(aviso) else refinandoAqui = true
                        }
                    }
                }
            }
        }
        f.mejor?.let { m ->
            Column(Modifier.fillMaxWidth().background(c.ambar.al(0.07f), redondo(16f)).marco(c.ambar.al(0.35f), redondo(16f)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Texto("MEJOR OPCIÓN", rotulo(c.ambar))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto(m.nombre, cifra(19f, c.tinta), Modifier.weight(1f).alignByBaseline())
                    Texto(m.precio, letra(14f, 600, c.oro), Modifier.alignByBaseline(), lineas = 1)
                }
                Texto(listOf(m.datos, m.donde).filter { it.isNotBlank() }.joinToString(" · "), letra(13f, 500, c.tinta2))
                BotonPrincipal("Comprar y poner", Modifier.fillMaxWidth().padding(top = 4.dp), alto = 50f, tam = 14.5f) {
                    nav.aviso.mostrar(control.comprarYPoner(p.clave, f)); nav.detalle = null
                }
            }
        }
        f.sugerencia?.let { sug ->
            Column(Modifier.fillMaxWidth().background(c.superficie, redondo(16f)).marco(c.borde, redondo(16f)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Texto("SUGERENCIA", rotulo(c.acento))
                Texto(sug.nombre, cifra(19f, c.tinta))
                if (sug.nota.isNotBlank()) Texto(sug.nota, letra(13f, 500, c.tinta2))
                if (sug.itemId != null) BotonDelineado("Buscar dónde cazarlo", Modifier.fillMaxWidth().padding(top = 4.dp), alto = 50f, tam = 14.5f) {
                    nav.buscarObjeto(ObjetoBuscable(sug.itemId, sug.nombre, TipoObjeto.EQUIPO))
                }
            }
        }
        f.comprar?.let { t ->
            BotonPrincipal(t, Modifier.fillMaxWidth()) { nav.aviso.mostrar(control.comprar(p.clave, f)); nav.detalle = null }
        }
    }
}

@Composable
private fun CasillaPaso(rotulo: String, modifier: Modifier, valor: @Composable () -> Unit) {
    val c = ro
    Column(modifier.fillMaxHeight().background(c.superficie, redondo(14f)).marco(c.borde, redondo(14f)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Texto(rotulo, letra(12f, 500, c.tinta3), lineas = 1)
        valor()
    }
}

/**
 * El medidor de refino: [RefinoVista.tope] segmentos (seguro en verde, riesgo en oro, el último en rojo; los vacíos con un contorno
 * del color de su zona al 33 %), el siguiente que late y, debajo, el rombo del límite automático.
 */
@Composable
private fun MedidorDeRefino(refino: Int, r: RefinoVista, popEn: Int, pop: Float, modifier: Modifier) {
    val c = ro
    val alfa = vaivenInfinito(1f, 0.35f, infiniteRepeatable(tween(800), RepeatMode.Reverse), 1f, "latido")
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Texto("Refino", letra(12f, 600, c.tinta2), Modifier.alignByBaseline())
            Spacer(Modifier.weight(1f))
            Texto("Seguro hasta +${r.seguroHasta}", letra(12f, 600, c.verde), Modifier.alignByBaseline())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (k in 0 until r.tope) {
                val zona = if (k < r.seguroHasta) c.verde else if (k < r.tope - 1) c.oro else c.rojo
                val lleno = k < refino
                val siguiente = r.siguiente != null && k == refino
                Box(Modifier.weight(1f).height(16.dp)
                    .graphicsLayer {
                        if (siguiente) alpha = alfa
                        if (k == popEn) { scaleX = pop; scaleY = pop }
                    }
                    .background(if (lleno) zona else Color.Transparent, redondo(4f))
                    .drawBehind {
                        val ancho = 1.5.dp.toPx()
                        val color = if (lleno) zona else zona.al(0x55 / 255f)
                        drawRoundRect(color, topLeft = Offset(ancho / 2, ancho / 2), size = Size(size.width - ancho, size.height - ancho),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx() - ancho / 2), style = Stroke(ancho))
                    })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (k in 0 until r.tope) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { Rombo(if (k == r.limite - 1) c.oro else Color.Transparent) }
            }
        }
    }
}

/** «Refina sola hasta»: de max(seguro, refino actual) hasta el tope; uno por objeto. */
@Composable
private fun LimiteAutomatico(f: FilaEquipo, r: RefinoVista, alCambiar: (Int) -> Unit) {
    val c = ro
    val minimo = maxOf(r.seguroHasta, f.refino).coerceAtMost(r.tope)
    var limite by remember(f.clave, r.limite) { mutableIntStateOf(r.limite.coerceIn(minimo, r.tope)) }
    val arriesgado = limite > r.seguroHasta
    Row(Modifier.fillMaxWidth().background(c.superficie, redondo(16f)).marco(c.borde, redondo(16f)).padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto("Refina sola hasta", letra(14.5f, 600, c.tinta))
            Texto(if (arriesgado) "Más allá de +${r.seguroHasta} puede bajar de nivel." else "Solo pasos seguros.", letra(12f, 500, if (arriesgado) c.ambar else c.verde))
            r.avisoCarta?.let { Texto(it, letra(12f, 500, c.ambar)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            BotonPaso("−", limite > minimo) { limite = (limite - 1).coerceAtLeast(minimo); alCambiar(limite) }
            Texto("+$limite", cifra(21f, if (arriesgado) c.oro else c.verde), Modifier.widthIn(min = 46.dp), lineas = 1, alinear = TextAlign.Center)
            BotonPaso("+", limite < r.tope) { limite = (limite + 1).coerceAtMost(r.tope); alCambiar(limite) }
        }
    }
}

/** El − o el + de un número. */
@Composable
fun BotonPaso(signo: String, activo: Boolean, alTocar: () -> Unit) {
    val c = ro
    Box(Modifier.size(46.dp).presionable(0.92f, activo, alTocar).marco(c.bordeFuerte, redondo(12f)), contentAlignment = Alignment.Center) {
        Texto(signo, cifra(22f, if (activo) c.tinta else c.apagado2), lineas = 1)
    }
}

@Composable
private fun BotonIntentar(texto: String, refinando: Boolean, alTocar: () -> Unit) {
    val c = ro
    val brillo = brilloQueRecorre(refinando)
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).presionable(alTocar = alTocar)
        .sombra(c.oro.al(0.22f), 24.dp, 8.dp, 14.dp, fondo = c.oro)
        .then(if (brillo != null) Modifier.background(brillo, redondo(14f)) else Modifier.background(c.oro, redondo(14f))),
        contentAlignment = Alignment.Center) {
        Texto(texto, letra(15f, 600, c.sobreOro), lineas = 1)
    }
}

/** La lista «Elegir build» (todavía sin diseño propio: la de siempre, con el estilo nuevo). */
@Composable
fun HojaBuilds(p: VistaPersonaje, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val todas = remember(p.clave, p.build?.nombre) { control.builds(p.clave) }
    // Con su grupo (v1.296): ordenadas por cómo van con las builds que siguen las demás de su grupo, cada una con su tier.
    val conSuGrupo = control.buildsConSuGrupo(p.clave)
    val enOrden = conSuGrupo?.opciones.orEmpty()
    val opciones = remember(todas, enOrden) { if (enOrden.isEmpty()) todas else todas.sortedBy { o -> o.id?.let { enOrden[it]?.orden } ?: Int.MAX_VALUE } }
    CuerpoDeHoja {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Texto("BUILD DE ${p.nombre.uppercase()}", rotulo(c.acento))
                Texto("Elegir build", cifra(28f, c.tinta, alto = 1.1f))
                Texto(p.claseNombre, letra(13f, 500, c.tinta2))
            }
            BotonIcono("x", color = c.tinta, descripcion = "Cerrar") { nav.elegirBuild = false }
        }
        conSuGrupo?.let { g ->
            val texto = when {
                g.con.isBlank() -> "Cuando las demás de su grupo sigan una build, aquí salen ordenadas por cómo van con ellas."
                g.calculando -> "Calculando cómo va cada una con ${g.con}…"
                else -> "Ordenadas por cómo van con ${g.con}, en la mitad de los mapas de su nivel donde mejor les va."
            }
            Texto(texto, letra(13f, 500, c.tinta2, alto = 1.4f))
            if (g.sinContar.isNotEmpty()) Texto("Sin contar a ${g.sinContar.joinToString(", ")}: no sigue build o no está conectada.",
                letra(12f, 500, c.ambar, alto = 1.35f))
        }
        // v1.300: el «≈» de los tiers que cambian con otros supuestos.
        if (opciones.any { o -> o.tiers?.todosFirmes == false }) Texto("≈: con otros supuestos (el riesgo, el refino) el tier cambia más de uno.",
            letra(12f, 500, c.tinta3, alto = 1.35f))
        if (opciones.isEmpty()) Vacio("No conozco builds de su clase todavía.")
        TarjetaLista {
            opciones.forEach { o ->
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).filaTocable { nav.aviso.mostrar(control.elegirBuild(p.clave, o.id)); nav.elegirBuild = false }
                    .padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Texto(o.nombre, letra(15f, 600, if (o.elegida) c.acento else c.tinta))
                        if (o.detalle.isNotBlank()) Texto(o.detalle, letra(12f, 500, c.tinta3))
                        // Sus tiers de la guía (v1.298): sola, en pareja y en grupo.
                        o.tiers?.let { FilaDeTiers(it, Modifier.padding(top = 3.dp)) }
                        o.id?.let { enOrden[it] }?.let { g ->
                            Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PildoraTexto(g.tier, colorDeTier(g.tier, c))
                                Texto(g.texto, letra(12f, 600, if (g.orden == 0) c.verde else c.tinta3), Modifier.weight(1f, fill = false))
                            }
                        }
                    }
                    if (o.elegida) Icono("check", c.acento, 18f) else Icono("chevron-right", c.apagado2, 14f, trazo = 2.5f)
                }
                Separador()
            }
        }
    }
}
