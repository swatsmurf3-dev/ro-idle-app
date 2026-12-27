package roidle.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
 * La ficha de un personaje (v1.270, «Foco»). Arriba, quién es y cómo está en una sola tarjeta: lo que hace (con el riesgo del mapa), la
 * misión que lleva y lo que le falta, el nivel y la clase (con cuándo sube), HP y SP, sus pociones, su peso y su zeny. Debajo, su aviso y su
 * Control: cómo juega (con el grupo o por su cuenta), su piloto de misiones, quién lo juega (la app o tú, a mano) y su mapa (con «Ir» al que
 * le conviene y «Soltar» el que le fijaste). Después, sus partes en una cuadrícula, cada una con su dato, y la elegida abierta debajo. Se
 * pasa a otro con la barra del grupo, arriba, y la parte elegida sigue abierta: así se compara lo mismo de cada uno. En la v1.265 era una
 * página larga (la cabecera, «Haciendo ahora», «Cómo juega» con tres botones, ocho partes plegables y los botones de abajo) y lo que se
 * controla de cada uno quedaba repartido entre ellas.
 */
@Composable
fun PantallaPersonaje(v: VistaApp, p: VistaPersonaje, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val pausado = v.enPausa(p)
    val estado = if (pausado) EstadoPj.PAUSA else p.estado
    val color = if (!p.conectado) c.apagado else colorDeEstado(estado, c)
    // Si se pidió bajar a una parte que este personaje no tiene (un pase), que no quede pendiente para después.
    LaunchedEffect(nav.enfocar) { if (nav.enfocar != null) { delay(1500); nav.enfocar = null } }
    Column(Modifier.padding(top = if (v.todos.size > 1) 8.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Con uno solo no hay barra del grupo arriba: se vuelve con «‹ Inicio».
        if (v.todos.size <= 1) {
            Row(Modifier.heightIn(min = 44.dp).padding(top = 4.dp).clickable(remember { MutableInteractionSource() }, null) { nav.ir(Pestana.GRUPO) }
                .padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Icono("chevron-left", c.tinta2, 18f, trazo = 2.4f)
                Texto("Inicio", letra(14f, 600, c.tinta2), lineas = 1)
            }
        }
        Entrada(p.clave, 250) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CabeceraDeFicha(v, p, pausado, color, nav)
                if (p.sinNoticias) SinNoticias()
                p.aviso?.takeIf { !pausado }?.let { FranjaAviso(p, it, control, nav) }
                ControlDeFicha(v, p, control, nav)
                if (p.conectado && !p.aMano) TarjetaDeBuffs(p, control, nav)
                PartesDeLaFicha(v, p, pausado, control, nav)
                // El informe es de lo que hace este teléfono: el de uno del otro (v1.386) se copia en él.
                if (!p.deAlla) BotonSecundario("Copiar informe", Modifier.fillMaxWidth(), alto = 44f, tam = 13.5f, icono = "copy") { nav.aviso.mostrar(control.copiarRegistro()) }
            }
        }
    }
}

/**
 * Los buffs de [p] (v1.392): los que tiene puestos y los que le faltan de los que le dan los de su grupo. Si es quien los da, además a quién sigue: lo elige la
 * app, el líder, uno del grupo o la ronda por todos.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TarjetaDeBuffs(p: VistaPersonaje, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val b = p.buffs?.takeIf { it.puestos.isNotEmpty() || it.de.isNotEmpty() }
    val s = p.sigue
    if (b == null && s == null) return
    Tarjeta(Modifier.fillMaxWidth(), relleno = PaddingValues(12.dp), espacio = 10f) {
        if (b != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icono("sparkles", c.tinta2, 16f)
                Texto("Buffs", letra(14.5f, 600, c.tinta), Modifier.weight(1f), lineas = 1)
                when {
                    b.faltan.isNotEmpty() -> Texto(if (b.faltan.size == 1) "le falta 1" else "le faltan ${b.faltan.size}", letra(12.5f, 600, c.ambar), lineas = 1)
                    b.de.isNotEmpty() -> Texto("los tiene todos", letra(12.5f, 600, c.verde), lineas = 1)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                b.puestos.forEach { PildoraTexto(it, c.verde, Modifier.semantics { contentDescription = "$it, puesto" }) }
                b.faltan.forEach { PildoraTexto("Sin $it", c.ambar, Modifier.semantics { contentDescription = "Le falta $it" }) }
            }
            if (b.de.isNotEmpty()) Texto("Se los da ${unirNombres(b.de)}.", letra(12f, 500, c.tinta3, alto = 1.35f))
        }
        if (s != null) {
            if (b != null) Separador()
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto("A quién sigue", letra(14.5f, 600, c.tinta), lineas = 1)
                Texto(s.ahora, letra(12.5f, 500, c.tinta2, alto = 1.35f))
            }
            if (s.opciones.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                s.opciones.forEach { o ->
                    Chip(o.texto, o.clave == s.elegido, Modifier.semantics { contentDescription = "A quién sigue ${p.nombre}: ${o.texto}" + if (o.clave == s.elegido) ", elegido" else "" },
                        relleno = PaddingValues(horizontal = 13.dp, vertical = 9.dp)) { nav.aviso.mostrar(control.aQuienSigue(p.clave, o.clave)) }
                }
            }
            if (s.elegido.isEmpty() && s.opciones.isNotEmpty()) Texto("Sigue al líder y, si cazan por su cuenta, ronda al grupo.", letra(12f, 500, c.tinta3, alto = 1.35f))
        }
    }
}

/** «Mari», «Mari y Lumen», «Mari, Lumen y Tadeo». */
private fun unirNombres(l: List<String>): String = if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString(", ") + " y " + l.last()

/** Se cortó el wifi con su teléfono (v1.386): lo que se ve es lo último que contó. */
@Composable
private fun SinNoticias() {
    val c = ro
    Row(Modifier.fillMaxWidth().background(c.ambar.al(0.1f), redondo(14f)).marco(c.ambar.al(0.4f), redondo(14f)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Icono("wifi", c.ambar, 16f, Modifier.padding(top = 1.dp))
        Texto("Ahora no me comunico con su teléfono: esto es lo último que contó, y lo que cambies aquí no le llega.", letra(13f, 500, c.tinta, alto = 1.4f), Modifier.weight(1f))
    }
}

// ── La cabecera ─────────────────────────────────────────────────────────────────────────────

/**
 * Quién es y cómo está, en una sola tarjeta (v1.270; antes la cabecera y «Haciendo ahora», aparte): su clase y dónde juega (v1.292: su grupo,
 * si lo lleva, o «sola»; antes «tu principal» o «acompañante N»), la EXP por hora, la franja de lo que hace (con el riesgo del mapa), la misión que lleva (la de su piloto o la del grupo, con
 * lo que lleva y lo que falta; un toque abre Misiones), el nivel y la clase con su barra, HP y SP, y sus pociones, su peso y su zeny.
 */
@Composable
private fun CabeceraDeFicha(v: VistaApp, p: VistaPersonaje, pausado: Boolean, color: Color, nav: EstadoNav) {
    val c = ro
    val r = p.resumen
    // Contra las de su grupo (v1.287; v1.292 por grupo): las de otro grupo no se reparten la EXP con ella.
    val maxNv = nivelDeReferencia(v.todos, p)
    Tarjeta(relleno = PaddingValues(12.dp), espacio = 10f) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Retrato(p.icono, color, 46f)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto(p.nombre, cifra(21f, c.tinta, peso = 700), lineas = 1)
                val rol = listOfNotNull(p.claseNombre.takeIf { it.isNotBlank() }, if (p.deAlla) "en el otro teléfono" else dondeJuega(v, p)).joinToString(" · ")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (p.deAlla) Icono("smartphone", c.tinta3, 13f)
                    Texto(rol, letra(12.5f, 500, c.tinta2), lineas = 1)
                }
            }
            val exp = p.expHora.takeIf { it.isNotBlank() && it != "—" && !pausado && p.conectado }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Texto(exp?.let { if (p.expCalculada) "≈$it" else it } ?: "—", cifra(18f, c.tinta, cifras = true), lineas = 1)
                Texto(when { pausado -> "en pausa"; exp == null -> if (p.expMidiendo && p.conectado) "midiendo" else "sin EXP"; else -> "EXP/h" },
                    letra(12f, 500, c.tinta3), lineas = 1)
            }
        }
        // Lo que hace, con el riesgo del mapa donde caza.
        val frase = when {
            p.aMano -> "Lo juegas a mano"
            !p.conectado -> p.frase.ifBlank { "Sin conectar" }
            pausado -> "En pausa"
            else -> listOfNotNull(p.frase.takeIf { it.isNotBlank() }, p.combate?.ahora?.takeIf { !p.frase.contains(it, ignoreCase = true) })
                .joinToString(" · ")
        }
        Row(Modifier.fillMaxWidth().background(color.al(0.12f), redondo(10f)).padding(start = 10.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Texto(frase.ifBlank { "—" }, letra(13.5f, 600, color, alto = 1.3f), Modifier.weight(1f), lineas = 2)
            r.riesgo?.takeIf { p.conectado && !pausado && !p.aMano && p.estado != EstadoPj.DETENIDO }?.let { PildoraTexto(it.texto, colorDeRiesgo(it, c)) }
        }
        misionQueLleva(v, p, pausado)?.let { m -> LineaDeMision(m) { nav.seccion = Seccion.MISIONES; nav.enfocar = Seccion.MISIONES } }
        val atras = if (p.nivelBase != null && maxNv != null) maxNv - p.nivelBase else 0
        val sube = p.subeEn.takeIf { it.isNotBlank() && it != "—" }?.let { s ->
            if (pausado) "en pausa" else if (s.firstOrNull()?.isDigit() == true || s.startsWith("~") || s.startsWith("≈")) "sube en $s" else s
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BarraDeFicha("Nivel ${p.nivelBase ?: "—"}", p.basePct?.let { "$it %" } ?: "—", (p.basePct ?: 0) / 100f,
                if (atras >= NIVELES_ATRAS) c.ambar else c.verde,
                listOfNotNull(if (atras >= NIVELES_ATRAS) "$atras atrás" else null, sube).joinToString(" · "), Modifier.weight(1f),
                if (atras >= NIVELES_ATRAS) c.ambar else c.tinta3)
            BarraDeFicha("Clase ${p.nivelClase ?: "—"}", p.clasePct?.let { "$it %" } ?: "—", (p.clasePct ?: 0) / 100f, c.verde, "", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BarraDeFicha("HP", if (p.hpMax > 0) "${miles(p.hp)}/${miles(p.hpMax)}" else "—", fraccion(p.hp, p.hpMax), c.vida, "", Modifier.weight(1f))
            BarraDeFicha("SP", if (p.spMax > 0) "${miles(p.sp)}/${miles(p.spMax)}" else "—", fraccion(p.sp, p.spMax), c.azul, "", Modifier.weight(1f))
        }
        // Lo que lleva encima: la poción (y cuánto le dura), el peso y el zeny.
        Row(Modifier.fillMaxWidth().background(c.superficieAlta, redondo(10f)).padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val po = r.pocion
            val dura = po?.dura?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
            DatoChico(po?.nombre ?: "Pociones de HP", po?.let { "×${miles(it.cantidad.toLong())}$dura" } ?: "ninguna", Modifier.weight(1.4f),
                if (po == null) c.tinta2 else c.tinta)
            DatoChico("Peso", r.pesoPct?.let { "$it %" } ?: "—", Modifier.weight(0.75f), if ((r.pesoPct ?: 0) >= 70) c.ambar else c.tinta)
            DatoChico("Zeny", r.zeny?.let { cifraCorta(it.toDouble()) + " z" } ?: "—", Modifier.weight(1f), c.oro)
        }
    }
}

@Composable
private fun BarraDeFicha(rotulo: String, valor: String, fr: Float, color: Color, nota: String, modifier: Modifier, colorNota: Color = ro.tinta3) {
    val c = ro
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Texto(rotulo, letra(12f, 600, c.tintaSuave), Modifier.alignByBaseline(), lineas = 1)
            Spacer(Modifier.weight(1f))
            Texto(valor, cifra(13f, c.tinta, cifras = true, peso = 500), Modifier.alignByBaseline(), lineas = 1)
        }
        Barra(fr, alto = 5f, radio = 3f, color = color, carril = c.divisor, duracion = 800, redondoRelleno = false)
        if (nota.isNotBlank()) Texto(nota, letra(12f, 500, colorNota), lineas = 1)
    }
}

/** Un dato chico de la cabecera: su rótulo arriba y la cifra debajo. */
@Composable
private fun DatoChico(rotulo: String, valor: String, modifier: Modifier, color: Color) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Texto(rotulo, letra(12f, 500, ro.tinta3), lineas = 1)
        Texto(valor, cifra(14.5f, color, cifras = true), lineas = 1)
    }
}

/** La misión que lleva ahora (la de su piloto o la que caza el grupo), para la cabecera. */
private class MisionLlevada(
    val icono: String, val titulo: String, val cuanto: String?, val fraccion: Float?, val falta: String?, val quien: String,
)

/** Lo que caza ahora: la misión de su piloto o, si va con el grupo, la que caza el grupo (con a quién ayuda); null si no caza nada de eso. */
private fun misionQueLleva(v: VistaApp, p: VistaPersonaje, pausado: Boolean): MisionLlevada? {
    if (!p.conectado || pausado || p.aMano || p.estado == EstadoPj.DETENIDO) return null
    val suya = p.misiones.firstOrNull { it.piloto == PilotoMision.HACIENDO }
    if (suya != null) {
        val o = suya.objetivos.firstOrNull { !it.completo } ?: suya.objetivos.firstOrNull()
        val conCifras = o?.takeIf { it.actual != null && it.total != null && it.total > 0 }
        return MisionLlevada(if (suya.id == "historia") "book-open" else "scroll-text", suya.nombre,
            conCifras?.let { "${miles(it.actual!!)}/${miles(it.total!!)}" } ?: suya.takeIf { it.meta > 1 }?.let { "${it.progreso}/${it.meta}" },
            conCifras?.fraccion ?: suya.takeIf { it.meta > 1 }?.let { it.progreso.toFloat() / it.meta }, o?.falta,
            if (p.ranura == null) "La hace el piloto" else "La hace su piloto")
    }
    // Lo de «Ahora» es de la cuenta que lleva el autopiloto y de su grupo (las de otro grupo o solas cazan lo suyo).
    val g = v.ahora?.takeIf { !it.pausado && p.porSuCuenta?.independiente != true } ?: return null
    val ayuda = g.de?.takeIf { it != p.nombre }
    val que = if (g.fuente == FuenteCaza.MISION || g.fuente == FuenteCaza.HISTORIA) g.titulo else "${g.fuente.texto}: ${g.titulo}"
    val o = g.objetivos.firstOrNull { !it.completo } ?: g.objetivos.firstOrNull()
    val conCifras = o?.takeIf { it.actual != null && it.total != null && it.total > 0 }
    return MisionLlevada(g.fuente.icono, que, conCifras?.let { "${miles(it.actual!!)}/${miles(it.total!!)}" }, conCifras?.fraccion, o?.falta,
        when { ayuda != null -> "Ayuda a $ayuda"; p.grupo > 0 -> "Con su grupo"; else -> "Caza sola" })
}

/** La misión que lleva, en la cabecera: su nombre, cuánto lleva con su barra, quién la hace y lo que falta. Un toque abre Misiones. */
@Composable
private fun LineaDeMision(m: MisionLlevada, alTocar: () -> Unit) {
    val c = ro
    Row(Modifier.fillMaxWidth().clip(redondo(10f)).filaTocable(alTocar = alTocar).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(32.dp).background(c.acento.al(0.14f), redondo(9f)), contentAlignment = Alignment.Center) { Icono(m.icono, c.acento, 16f) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Texto(m.titulo, letra(13.5f, 600, c.tinta), Modifier.weight(1f), lineas = 1)
                m.cuanto?.let { Texto(it, letra(13f, 600, c.tinta, cifras = true), lineas = 1) }
            }
            if (m.fraccion != null) Barra(m.fraccion, alto = 4f, radio = 2f, color = c.acento, carril = c.divisor, curva = FastOutSlowInEasing, redondoRelleno = false)
            Texto(listOfNotNull(m.quien, m.falta?.let { "faltan $it" }).joinToString(" · "), letra(12f, 500, c.tinta3), lineas = 1)
        }
        Icono("chevron-right", c.tinta3, 15f)
    }
}

// ── El control de cada uno ──────────────────────────────────────────────────────────────────

/** Un mando del Control: su icono, qué es, cómo está, su color y lo que hace un toque (null = solo muestra). */
private class Mando(
    val icono: String, val titulo: String, val valor: String, val color: Color, val resaltado: Boolean, val explica: String,
    val alTocar: (() -> Unit)?,
)

/**
 * Lo que se controla de cada uno (v1.270; v1.348, con «Ver en vivo» debajo), junto y a la vista: su grupo (v1.292: en cuál va, si lo lleva o si juega sola; un toque lo abre en
 * Ajustes › Cuentas y grupos, donde se cambia), su piloto de misiones (un toque lo pausa o lo reanuda), quién lo juega (la app o tú, a mano; v1.386: el del otro teléfono
 * se juega a mano y se ve en vivo en él) y su mapa (un toque abre
 * Mapas para él; por su cuenta, con «Ir» al que le conviene y «Soltar» el que le fijaste). Antes estaba repartido: «Cómo juega» con tres
 * botones, «Pausar» dentro de Misiones y «Jugar a mano» al final de la ficha.
 */
@Composable
private fun ControlDeFicha(v: VistaApp, p: VistaPersonaje, control: ControlUi, nav: EstadoNav) {
    val c = ro
    // A mano, su aviso ya lo dice todo (con «Volver al automático»): la app no lo mueve, no hay nada más que mandar.
    if (p.aMano) return
    val mandos = listOfNotNull(mandoDeGrupo(v, p, nav, c), mandoDePiloto(p, control, nav, c), if (p.deAlla) null else mandoDeQuienJuega(p, control, nav, c))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (mandos.size) {
            0 -> Unit
            1 -> MandoDeFicha(mandos[0], Modifier.fillMaxWidth(), aLoAncho = true)
            else -> Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                mandos.forEach { MandoDeFicha(it, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
        if (!p.deAlla) mandoDeVerEnVivo(p, control, nav, c)?.let { MandoDeFicha(it, Modifier.fillMaxWidth(), aLoAncho = true) }
        TarjetaDelMapa(v, p, control, nav)
    }
}

/** Dónde juega [p], corto (su cabecera): «líder de Grupo 1», «en Grupo 1», «sola» o, con el líder en el navegador, «con tu líder». */
fun dondeJuega(v: VistaApp, p: VistaPersonaje): String? = when {
    v.grupos == null -> null
    v.grupos.porLider -> "con tu líder"
    p.grupo > 0 && p.lider -> "líder de " + v.grupos.titulo(p.grupo)
    p.grupo > 0 -> "en " + v.grupos.titulo(p.grupo)
    else -> "sola"
}

/**
 * Su grupo (v1.292; antes «Juega»: con el grupo o por su cuenta): en cuál va y si lo lleva, o si juega sola; debajo, lo que hace. Un toque abre
 * su hoja de Cuentas y grupos (v1.301), donde se cambia de grupo, se deja sola o lleva su grupo.
 */
private fun mandoDeGrupo(v: VistaApp, p: VistaPersonaje, nav: EstadoNav, c: EsquemaRo): Mando? {
    val t = v.grupos ?: return null
    // Su cuenta está en el otro teléfono (v1.386): aquí se ve su grupo.
    if (p.deAlla) return Mando("smartphone", "Juega", "Otro teléfono", c.acento, false, "Toca para ver su grupo") { nav.nuevoCon = null; nav.grupoAbierto = p.grupo }
    val (icono, valor) = when {
        t.porLider -> "users" to "Con tu líder"
        p.grupo > 0 && p.lider -> "crown" to t.titulo(p.grupo)
        p.grupo > 0 -> "users" to t.titulo(p.grupo)
        else -> "user" to "Sola"
    }
    return Mando(icono, if (p.lider && !t.porLider) "Lleva" else "Juega", valor, if (p.lider && !t.porLider) c.oro else c.acento, false,
        p.papel.ifBlank { "Se cambia en Cuentas y grupos" }) {
        // Su hoja de Cuentas y grupos, aquí mismo (v1.301; antes llevaba a Ajustes y la abría dentro de la lista).
        nav.cuentaAbierta = "l${p.lugar}"
    }
}

/** Su piloto de misiones: un toque lo pausa o lo reanuda; sin misiones, abre Misiones (para darle una con «Hacer»). */
private fun mandoDePiloto(p: VistaPersonaje, control: ControlUi, nav: EstadoNav, c: EsquemaRo): Mando? {
    val pv = p.piloto ?: return null
    val abrirMisiones = { nav.seccion = Seccion.MISIONES; nav.enfocar = Seccion.MISIONES }
    return when {
        pv.pausado -> Mando("pause", "Piloto", "En pausa", c.ambar, true, "Toca para que siga") {
            nav.aviso.mostrar(control.pausarPiloto(p.clave, false))
        }
        pv.enCola > 0 -> Mando("play", "Piloto", if (pv.enCola == 1) "1 misión" else "${pv.enCola} misiones", c.acento, false, "Toca para pausarlo") {
            nav.aviso.mostrar(control.pausarPiloto(p.clave, true))
        }
        else -> Mando("scroll-text", "Piloto", "Sin misiones", c.tinta2, false, "Toca para ver sus misiones", abrirMisiones)
    }
}

/** Quién lo juega: la app (un toque abre «Jugar a mano»; a mano, su aviso lo devuelve al automático). */
private fun mandoDeQuienJuega(p: VistaPersonaje, control: ControlUi, nav: EstadoNav, c: EsquemaRo): Mando? {
    if (!p.conectado) return null
    return Mando("bot", "Lo juega", "La app", c.verde, false, "Toca para jugarlo a mano") { nav.aviso.mostrar(control.jugarAMano(p.clave)) }
}

/** «Ver en vivo» (v1.348): el juego en pantalla para mirarlo mientras la app lo sigue llevando (no lo suelta). */
private fun mandoDeVerEnVivo(p: VistaPersonaje, control: ControlUi, nav: EstadoNav, c: EsquemaRo): Mando? {
    if (!p.conectado) return null
    return Mando("eye", "Ver en vivo", "Mira el juego sin soltarlo", c.acento, false, "Toca para ver el juego de ${p.nombre} mientras la app lo sigue llevando") {
        nav.aviso.mostrar(control.verEnVivo(p.clave))
    }
}

/**
 * Un mando: el icono en su cuadro, qué es y cómo está (resaltado con su color si no es lo de siempre). [aLoAncho]: es el único (sin
 * conectar, solo «Juega»): en una fila, con el icono a la izquierda.
 */
@Composable
private fun MandoDeFicha(m: Mando, modifier: Modifier, aLoAncho: Boolean = false) {
    val c = ro
    val forma = redondo(12f)
    val base = modifier.background(if (m.resaltado) m.color.al(0.10f) else c.superficie, forma)
        .marco(if (m.resaltado) m.color.al(0.5f) else c.borde, forma).clip(forma)
        .then(if (m.alTocar != null) Modifier.filaTocable(alTocar = m.alTocar) else Modifier)
        .semantics(mergeDescendants = true) { contentDescription = "${m.titulo}: ${m.valor}. ${m.explica}" }
    val icono = @Composable {
        Box(Modifier.size(28.dp).background(m.color.al(0.15f), redondo(8f)), contentAlignment = Alignment.Center) { Icono(m.icono, m.color, 16f) }
    }
    if (aLoAncho) {
        Row(base.heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            icono()
            Texto(m.titulo, letra(12.5f, 500, c.tinta3), lineas = 1)
            Texto(m.valor, letra(13.5f, 600, if (m.resaltado) m.color else c.tinta), Modifier.weight(1f), lineas = 1)
            if (m.alTocar != null) Icono("chevron-right", c.tinta3, 15f)
        }
        return
    }
    Column(base.heightIn(min = 72.dp).padding(horizontal = 8.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
        icono()
        Texto(m.titulo, letra(12f, 500, c.tinta3), lineas = 1, alinear = TextAlign.Center)
        Texto(m.valor, letra(13.5f, 600, if (m.resaltado) m.color else c.tinta), lineas = 1, alinear = TextAlign.Center)
    }
}

/**
 * Su mapa (v1.270): dónde caza y quién lo elige (un toque abre Mapas con sus números). Por su cuenta, por qué está ahí, «Ir» al que le
 * conviene y «Soltar» el que le fijaste.
 */
@Composable
private fun TarjetaDelMapa(v: VistaApp, p: VistaPersonaje, control: ControlUi, nav: EstadoNav) {
    val c = ro
    // Lo de su mapa propio (por qué está ahí, «Ir», «Soltar»): la que elige el suyo, sola o líder de un grupo (la que sigue va con su líder).
    val s = p.porSuCuenta?.takeIf { it.independiente && p.conectado && (p.grupo <= 0 || p.lider) }
    val mapa = p.resumen.mapa?.takeIf { p.conectado && !p.aMano }
    val quien = when {
        !p.conectado -> "sin conectar"
        p.aMano -> "lo juegas tú"
        s?.fijado != null -> "lo fijaste"
        // Con el grupo pero cazando aparte (v1.287): su nivel o el mapa del grupo cerrado para él.
        p.porSuCuenta?.aparte != null -> p.porSuCuenta.aparte
        v.grupos?.porLider == true -> "con tu líder"
        p.grupo > 0 && !p.lider -> "con su grupo"
        p.grupo > 0 -> "lo elige para su grupo"
        else -> "lo elige la app"
    }
    TarjetaLista {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).filaTocable { nav.elegido = p.clave; nav.mapaAbierto = -1; nav.ir(Pestana.MAPAS) }
            .padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val colorIcono = if (s?.fijado != null) c.acento else c.tinta2
            Box(Modifier.size(32.dp).background(colorIcono.al(0.14f), redondo(9f)), contentAlignment = Alignment.Center) {
                Icono("map-pin", colorIcono, 16f)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Texto("Mapa" + (quien?.let { " · $it" } ?: ""), letra(12f, 500, c.tinta3), lineas = 1)
                Texto(mapa ?: "—", letra(14.5f, 600, c.tinta), lineas = 1)
            }
            Texto("Ver mapas", letra(13f, 600, c.enlace), lineas = 1)
            Icono("chevron-right", c.enlace, 15f, trazo = 2.4f)
        }
        // Por su cuenta, por qué está ahí («Caza en …: rinde …», «Caza lo de su misión en …») y, al lado, «Ir» al que le conviene o
        // «Soltar» el que le fijaste (lo dice el mismo texto: «Le conviene …», «Lo fijaste: …»).
        if (s != null && (s.mapa != null || s.propuesto != null || s.fijado != null)) {
            Row(Modifier.fillMaxWidth().padding(start = 54.dp, end = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val texto = s.mapa ?: s.propuesto?.let { "Le conviene $it." } ?: s.fijado?.let { "Lo fijaste: se queda en $it hasta que lo sueltes." } ?: ""
                Texto(texto, letra(12.5f, 500, c.tinta2, alto = 1.35f), Modifier.weight(1f), lineas = 3)
                when {
                    s.propuesto != null -> BotonPrincipal("Ir", Modifier.widthIn(min = 64.dp), alto = 40f, radio = 10f, tam = 13.5f) {
                        nav.aviso.mostrar(control.irAlMapaPropuesto(p.clave))
                    }
                    s.fijado != null -> BotonSuave("Soltar", alto = 40f) { nav.aviso.mostrar(control.soltarMapa(p.clave)) }
                }
            }
        }
        // Con el pase, las cartas o el equipo encendidos y nada de eso que cazar (v1.274): por qué, en pequeño.
        s?.loSuyo?.let { t ->
            Texto(t, letra(12f, 500, c.tinta3, alto = 1.35f), Modifier.fillMaxWidth().padding(start = 54.dp, end = 10.dp, bottom = 10.dp), lineas = 4)
        }
    }
}

// ── Las partes ──────────────────────────────────────────────────────────────────────────────

/** El dato de una parte en la cuadrícula: el texto, su color (null = el de siempre) y un punto si algo espera (null = nada). */
private class DatoDeParte(val texto: String, val color: Color? = null, val punto: Color? = null)

/**
 * Las partes de la ficha (v1.270): una cuadrícula con cada una y su dato (lo de hoy, las misiones y las listas, el equipo, el pase, la
 * build, las habilidades, la mochila, el daño y su bot del juego) y la elegida abierta debajo. Antes eran ocho partes plegables, una debajo
 * de otra, de 58 dp cada una cerrada.
 */
@Composable
private fun PartesDeLaFicha(v: VistaApp, p: VistaPersonaje, pausado: Boolean, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val partes = Seccion.entries.filter { it != Seccion.PASE || p.pase != null }
    val abierta = nav.seccion.takeIf { it in partes } ?: Seccion.MISIONES
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            partes.chunked(3).forEach { fila ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    fila.forEach { s -> CeldaDeParte(s, datoDeParte(s, p, pausado, c), s == abierta, Modifier.weight(1f).fillMaxHeight()) { nav.seccion = s } }
                    repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        ParteAbierta(abierta, v, p, pausado, control, nav)
    }
}

/** Una parte en la cuadrícula: su nombre, su dato y, si algo espera, un punto; la elegida, en violeta. */
@Composable
private fun CeldaDeParte(s: Seccion, d: DatoDeParte, elegida: Boolean, modifier: Modifier, alTocar: () -> Unit) {
    val c = ro
    val forma = redondo(12f)
    Column(modifier.heightIn(min = 50.dp).background(if (elegida) c.acentoFondo else c.superficie, forma)
        .marco(if (elegida) c.acento.al(0.8f) else c.borde, forma).clip(forma)
        .clickable(remember { MutableInteractionSource() }, null, onClick = alTocar)
        .semantics(mergeDescendants = true) { contentDescription = "${s.texto}: ${d.texto}" + if (elegida) ", abierta" else "" }
        .padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Texto(s.corto, letra(13f, 600, if (elegida) c.acentoTinta else c.tinta), Modifier.weight(1f, fill = false), lineas = 1)
            d.punto?.let { Box(Modifier.size(7.dp).background(it, CircleShape)) }
        }
        Texto(d.texto, letra(12f, 500, d.color ?: if (elegida) c.acentoTinta.al(0.8f) else c.tinta2, cifras = true), lineas = 1)
    }
}

/** El dato de cada parte en la cuadrícula. */
private fun datoDeParte(s: Seccion, p: VistaPersonaje, pausado: Boolean, c: EsquemaRo): DatoDeParte = when (s) {
    Seccion.HOY -> p.hoy?.let { h ->
        if (h.minutos <= 0 && h.exp <= 0) DatoDeParte("sin cazar") else DatoDeParte("+" + cifraCorta(h.exp.toDouble()) + " EXP")
    } ?: DatoDeParte(if (p.conectado) "—" else "sin conectar")
    Seccion.MISIONES -> {
        val n = p.misiones.size
        val listas = p.misiones.count { it.lista && it.entregable }
        when {
            listas > 0 -> DatoDeParte(if (listas == 1) "1 lista" else "$listas listas", c.verde, c.verde)
            n > 0 -> DatoDeParte(if (n == 1) "1 en curso" else "$n en curso")
            p.paraEmpezar.isNotEmpty() -> DatoDeParte("${p.paraEmpezar.size} para empezar")
            else -> DatoDeParte("ninguna")
        }
    }
    Seccion.EQUIPO -> {
        val arma = p.equipo.firstOrNull { it.ranura == "Arma" && it.estado != EstadoFila.VACIO }
        val mejoras = p.equipo.count { it.estado == EstadoFila.MEJORA }
        val vacias = p.equipo.count { it.estado == EstadoFila.VACIO && it.ranura != "Munición" }
        when {
            p.equipo.isEmpty() -> DatoDeParte("—")
            // Rojo solo si no puede comprarla sola (v1.270); mientras va a la tienda, ámbar.
            p.resumen.municionFalta != null -> (if (p.municionTrabada) c.rojo else c.ambar).let { DatoDeParte("sin munición", it, it) }
            vacias > 0 -> DatoDeParte(if (vacias == 1) "1 vacía" else "$vacias vacías", c.ambar, c.ambar)
            mejoras > 0 -> DatoDeParte(if (mejoras == 1) "1 mejora" else "$mejoras mejoras", c.enlace, c.acento)
            arma != null -> DatoDeParte("arma +${arma.refino}")
            else -> DatoDeParte("al día")
        }
    }
    Seccion.PASE -> p.pase?.let { DatoDeParte("${it.nivel} de ${it.de}", punto = if (it.premios > 0) c.oro else null) } ?: DatoDeParte("—")
    Seccion.BUILD -> p.build?.let { b ->
        if (b.libres > 0) DatoDeParte(if (b.libres == 1) "1 punto libre" else "${b.libres} libres", c.ambar, c.ambar) else DatoDeParte(b.fase ?: "al día")
    } ?: DatoDeParte("sin build", c.ambar)
    Seccion.HABILIDADES -> DatoDeParte(if (p.habilidades.isEmpty()) "—" else "${p.habilidades.count { it.uso != UsoHabilidad.SIN_USO }} en uso")
    Seccion.MOCHILA -> {
        val peso = p.resumen.pesoPct
        DatoDeParte(peso?.let { "peso $it %" } ?: if (p.mochila.isEmpty()) "vacía" else "${p.mochila.size} objetos",
            if ((peso ?: 0) >= 70) c.ambar else null, if ((peso ?: 0) >= 70) c.ambar else null)
    }
    Seccion.COMBATE -> {
        val k = p.combate
        when {
            k == null -> DatoDeParte("sin medir")
            pausado -> DatoDeParte("en pausa")
            (k.curaSeg ?: 0) > (k.danoSeg ?: 0) -> DatoDeParte("cura ${cifraCorta((k.curaSeg ?: 0L).toDouble())}/s")
            k.medido -> DatoDeParte("${cifraCorta((k.danoSeg ?: 0L).toDouble())}/s", punto = if ((k.muertes ?: 0) > 0) c.rojo else null)
            else -> DatoDeParte("calculado")
        }
    }
    Seccion.BOT -> p.botJuego?.let { b ->
        when {
            b.cambiado -> DatoDeParte("sin guardar", c.ambar, c.ambar)
            // Las patadas del Taekwon no van en la rotación: con ella vacía decía «solo básico» (v1.391).
            b.skills.isEmpty() && b.salenSolas > 0 -> DatoDeParte(if (b.salenSolas == 1) "1 patada" else "${b.salenSolas} patadas")
            b.modoAtaque == 0 || b.skills.isEmpty() -> DatoDeParte("solo básico")
            else -> DatoDeParte(if (b.skills.size == 1) "1 habilidad" else "${b.skills.size} habilidades")
        }
    } ?: DatoDeParte(if (p.conectado) "—" else "sin conectar")
    // Lo que hace de lo que se elige por personaje (v1.281); con algo apagado en su ficha, un punto ámbar.
    Seccion.SOLO -> if (p.haceSolo.isEmpty()) DatoDeParte("—") else
        DatoDeParte("${p.haceSolo.count { it.hace }} de ${p.haceSolo.size}", punto = if (p.haceSolo.any { !it.propio }) c.ambar else null)
}

/**
 * La parte elegida, abierta debajo de la cuadrícula: su nombre y su resumen, y lo de adentro. Si se pidió ([EstadoNav.enfocar]), baja hasta
 * ella.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ParteAbierta(s: Seccion, v: VistaApp, p: VistaPersonaje, pausado: Boolean, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val pedir = remember { BringIntoViewRequester() }
    LaunchedEffect(nav.enfocar) {
        if (nav.enfocar == s) { delay(450); pedir.bringIntoView(); nav.enfocar = null }
    }
    val parada = p.estado == EstadoPj.DETENIDO && p.conectado
    val (titulo, resumen) = cabeceraDeParte(s, p, pausado)
    Entrada(s, 220) {
        Tarjeta(Modifier.fillMaxWidth().bringIntoViewRequester(pedir), relleno = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icono(s.icono, c.tinta2, 18f)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Texto(titulo, letra(15f, 600, c.tinta), lineas = 1)
                    Texto(resumen, letra(12.5f, 500, c.tinta2, alto = 1.3f), lineas = 2)
                }
            }
            when (s) {
                Seccion.HOY -> ContenidoHoy(v, p, pausado)
                Seccion.MISIONES -> {
                    // Su piloto (v1.269): qué hace y «Hacer su Historia» (pausarlo, en el Control de arriba).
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
                Seccion.EQUIPO -> {
                    if (p.equipo.isEmpty()) Texto("Todavía no veo su equipo.", letra(13f, 500, c.tinta3), Modifier.padding(vertical = 8.dp))
                    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        p.equipo.chunked(2).forEach { fila ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                fila.forEach { f -> PiezaDeEquipo(f, Modifier.weight(1f)) { nav.detalle = f.clave } }
                                if (fila.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    if (p.equipo.isNotEmpty()) Texto("Toca una pieza para refinarla, cambiarla o ver dónde cae.", letra(12f, 500, c.tinta3), Modifier.padding(top = 10.dp))
                }
                Seccion.PASE -> p.pase?.let { Box(Modifier.padding(top = 6.dp)) { ContenidoPase(it) } }
                Seccion.BUILD -> Box(Modifier.padding(top = 6.dp)) { ContenidoBuild(p, nav) }
                Seccion.HABILIDADES -> ContenidoHabilidades(p)
                Seccion.MOCHILA -> ContenidoMochila(p)
                Seccion.COMBATE -> {
                    val k = p.combate
                    if (k == null) Texto("Todavía no hay combate: el juego manda su medidor mientras caza.", letra(13f, 500, c.tinta3), Modifier.padding(vertical = 8.dp))
                    else Box(Modifier.padding(top = 6.dp)) { ContenidoCombate(k, pausado) }
                }
                Seccion.BOT -> EditorBotDelJuego(p, control, nav)
                Seccion.SOLO -> ContenidoHaceSolo(p, control, nav)
            }
        }
    }
}

/**
 * Lo que hace solo, elegido para cada uno (v1.281, Angel: «Aunque la principal esté en la app, necesito poder seleccionar entre cada uno que haga
 * automáticamente»): cada interruptor de Ajustes › Lo que hace solo, con el suyo. El de Ajustes manda: apagado ahí, no lo hace nadie (y se dice
 * debajo). La Torre sin Fin no está: sube con los 4 o no sube.
 */
@Composable
private fun ContenidoHaceSolo(p: VistaPersonaje, control: ControlUi, nav: EstadoNav) {
    val c = ro
    if (p.haceSolo.isEmpty()) {
        Texto("Todavía no sé su nombre: sus interruptores salen al entrar.", letra(13f, 500, c.tinta3), Modifier.padding(vertical = 8.dp))
        return
    }
    Texto("Cada interruptor de Ajustes › Lo que hace solo, aquí solo para ${p.nombre}. Apagado en Ajustes, no lo hace nadie.",
        letra(12.5f, 500, c.tinta2, alto = 1.4f), Modifier.padding(top = 6.dp, bottom = 2.dp))
    // El del otro teléfono (v1.386) no tiene aquí hoja de cuenta: su «Solo apoyo» va con lo demás.
    p.soloApoyo?.let { si ->
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto("Solo apoyo", letra(14.5f, 600, if (si) c.tinta else c.tintaSuave), lineas = 1)
                Texto("Usa habilidades de apoyo y se queda atrás. Apagado: ataca y apoya según su clase.", letra(12f, 500, c.tinta3), lineas = 2)
            }
            Interruptor(si, Modifier.semantics { contentDescription = "Solo apoyo de ${p.nombre}" }) { nav.aviso.mostrar(control.soloApoyo(p.lugar, it)) }
        }
        Separador()
    }
    p.haceSolo.forEachIndexed { i, t ->
        if (i > 0) Separador()
        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto(t.texto, letra(14.5f, 600, if (t.hace) c.tinta else c.tintaSuave), lineas = 2)
                if (!t.general) Texto("Apagado en Ajustes: no lo hace nadie", letra(12f, 500, c.tinta3), lineas = 2)
                else if (!t.propio) Texto("Apagado solo aquí: los demás lo hacen", letra(12f, 500, c.ambar), lineas = 2)
            }
            Interruptor(t.propio, Modifier.semantics { contentDescription = "${t.texto}, de ${p.nombre}" }) { nav.aviso.mostrar(control.haceSoloDe(p.clave, t.clave, it)) }
        }
    }
}

/** El nombre de la parte abierta y su resumen (lo que decía la parte plegada de la v1.265). */
private fun cabeceraDeParte(s: Seccion, p: VistaPersonaje, pausado: Boolean): Pair<String, String> = when (s) {
    Seccion.HOY -> "Hoy" to "Lo que hace ahora y lo de hoy, desde las 00:00."
    Seccion.MISIONES -> {
        val parada = p.estado == EstadoPj.DETENIDO && p.conectado
        val listas = p.misiones.count { it.lista }
        val res = listOfNotNull(
            p.misiones.count { it.piloto == PilotoMision.HACIENDO }.takeIf { it > 0 }?.let { if (p.ranura == null) "la hace el piloto" else "la hace su piloto" },
            listas.takeIf { it > 0 }?.let { if (it == 1) "1 lista para entregar" else "$it listas para entregar" },
            if (parada && p.misiones.any { !it.lista }) "paradas" else null,
            p.paraEmpezar.size.takeIf { it > 0 }?.let { "$it para empezar" },
        ).joinToString(" · ").ifBlank { if (p.misiones.isEmpty()) "Sin misiones por ahora" else "En curso" }
        (if (p.misiones.isEmpty()) "Misiones" else "Misiones · ${p.misiones.size}") to res.replaceFirstChar { it.uppercase() }
    }
    Seccion.EQUIPO -> "Equipo" to resumenDeEquipo(p)
    Seccion.PASE -> "Pase de Batalla" to (p.pase?.let { pase ->
        "Nivel ${pase.nivel} de ${pase.de} · ${pase.pendientes} por hacer" + (if (pase.premios > 0) " · ${pase.premios} premio${if (pase.premios > 1) "s" else ""}" else "")
    } ?: "")
    Seccion.BUILD -> "Build" to (p.build?.let { b -> b.nombre + (b.fase?.let { " · $it" } ?: "") + (if (b.libres > 0) " · ${b.libres} libres" else "") }
        ?: "Sin build: repartes tú")
    Seccion.HABILIDADES -> {
        val ataque = p.habilidades.count { it.uso == UsoHabilidad.ATAQUE }
        val apoyo = p.habilidades.count { it.uso == UsoHabilidad.APOYO }
        "Habilidades" to (if (p.habilidades.isEmpty()) "Todavía no las veo" else listOfNotNull("${p.habilidades.size}",
            ataque.takeIf { it > 0 }?.let { "$it de ataque" }, apoyo.takeIf { it > 0 }?.let { "$it de apoyo" }).joinToString(" · "))
    }
    Seccion.MOCHILA -> {
        val seVenden = p.mochila.count { it.motivo == null && it.valor.any(Char::isDigit) }
        "Mochila" to (if (p.mochila.isEmpty()) "Vacía" else listOfNotNull("${p.mochila.size} objetos",
            seVenden.takeIf { it > 0 }?.let { "$it se venden" }, p.resumen.pesoPct?.let { "peso $it %" }).joinToString(" · "))
    }
    Seccion.COMBATE -> "Daño" to resumenDeCombate(p.combate, pausado)
    Seccion.BOT -> "Bot del juego" to resumenDelBot(p.botJuego, p.conectado)
    Seccion.SOLO -> "Lo que hace solo" to when {
        p.haceSolo.isEmpty() -> "Se elige cuando sepa su nombre"
        p.haceSolo.none { !it.propio } -> "Todo lo encendido en Ajustes"
        else -> p.haceSolo.count { !it.propio }.let { n -> if (n == 1) "1 apagado en su ficha" else "$n apagados en su ficha" }
    }
}

/**
 * Hoy (v1.270; antes «Haciendo ahora», debajo de la cabecera): lo de hoy en cuatro cifras y el botín, lo que caza ahora con cada objetivo y
 * su premio (su misión, o la del grupo con a quién ayuda), dónde (con el riesgo) y la munición que falta.
 */
@Composable
private fun ContenidoHoy(v: VistaApp, p: VistaPersonaje, pausado: Boolean) {
    val c = ro
    val r = p.resumen
    val activo = p.conectado && !pausado && p.estado != EstadoPj.DETENIDO && !p.aMano
    val suya = p.misiones.firstOrNull { it.piloto == PilotoMision.HACIENDO }?.takeIf { activo }
    // Lo de «Ahora» es de la cuenta que lleva el autopiloto y de su grupo (v1.269; v1.292: no de otro grupo ni de las que juegan solas).
    val grupo = v.ahora?.takeIf { activo && suya == null && !it.pausado && p.porSuCuenta?.independiente != true }
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val h = p.hoy
        when {
            h == null -> Texto(if (p.conectado) "Lo de hoy llega con el progreso del día." else "Sin conectar.", letra(13f, 500, c.tinta3))
            h.minutos <= 0 && h.exp <= 0 -> Texto("Hoy todavía no cazó.", letra(13f, 500, c.tinta2))
            // Lo de hoy en cuatro cifras (en una frase, «0 muertes» quedaba solo en otra línea).
            else -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cifra("cazando hoy", duracion(h.minutos), Modifier.weight(1.1f))
                Cifra("EXP hoy", "+" + cifraCorta(h.exp.toDouble()), Modifier.weight(1f))
                Cifra("monstruos", miles(h.monstruos), Modifier.weight(1f))
                Cifra("muertes", h.muertes.toString(), Modifier.weight(0.8f), if (h.muertes > 0) c.rojo else c.tinta)
            }
        }
        r.botinHoy?.takeIf { it > 0 }?.let { LineaDeDato("coins", "Botín de hoy: +${cifraCorta(it.toDouble())} z", c.oro, colorIcono = c.oro) }
        Separador()
        when {
            p.aMano -> Texto("Lo juegas tú.", letra(13.5f, 500, c.tinta2))
            !p.conectado -> Texto("Sin conectar.", letra(13.5f, 500, c.tinta3))
            pausado -> Texto("En pausa: sigue conectado y no caza.", letra(13.5f, 500, c.tinta2))
            p.estado == EstadoPj.DETENIDO -> Texto("Parado" + (p.frase.takeIf { it.isNotBlank() }?.let { ": " + it.replaceFirstChar { ch -> ch.lowercase() } }
                ?: "") + ".", letra(14f, 600, c.rojo, alto = 1.3f), lineas = 2)
            suya != null -> {
                Texto(suya.nombre, letra(14.5f, 600, c.tinta, alto = 1.3f), lineas = 2)
                suya.objetivos.filter { !it.completo }.ifEmpty { suya.objetivos }.take(3).forEach { FilaObjetivo(it) }
                suya.recompensa?.let { Texto("Premio: $it", letra(12.5f, 500, c.tinta2), lineas = 2) }
            }
            grupo != null -> {
                val ayuda = grupo.de?.takeIf { it != p.nombre }
                Texto((if (ayuda != null) "Ayuda a $ayuda: " else "") + grupo.titulo, letra(14.5f, 600, c.tinta, alto = 1.3f), lineas = 2)
                grupo.objetivos.filter { !it.completo }.ifEmpty { grupo.objetivos }.take(3).forEach { FilaObjetivo(it) }
                grupo.detalle?.let { Texto(it, letra(12.5f, 500, c.tinta3, alto = 1.35f)) }
            }
            else -> Texto(p.frase.ifBlank { "Cazando." }, letra(13.5f, 500, c.tinta2))
        }
        if (p.conectado && !p.aMano) r.mapa?.let { m ->
            LineaDeDato("map-pin", m, c.tinta) { r.riesgo?.let { PildoraTexto(it.texto, colorDeRiesgo(it, c)) } }
        }
        r.municionFalta?.let {
            if (p.municionTrabada) LineaDeDato("triangle-alert", "Munición: $it", c.rojo, colorIcono = c.rojo)
            else LineaDeDato("shopping-bag", "Munición: $it · va a comprar", c.tinta, colorIcono = c.ambar)
        }
    }
}

/**
 * El piloto de misiones de [p] (v1.269), arriba de sus misiones: qué hace y, si tiene un capítulo por hacer, «Hacer su Historia» (v1.270:
 * pausarlo y reanudarlo, en su Control).
 */
@Composable
private fun PilotoDeLaFicha(p: VistaPersonaje, pv: PilotoVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val historiaAbajo = p.misiones.any { it.id == "historia" }
    val botonHistoria = pv.hayHistoria && !pv.historia && !historiaAbajo
    // Lo que hace, si no lo dice ya la misión que está haciendo (por su cuenta, su nota es el mismo texto).
    val repetido = !pv.pausado && pv.texto != null && p.misiones.any { it.piloto == PilotoMision.HACIENDO && it.nota == pv.texto }
    // Lo que falta de la Jornada, que hace solo (v1.276): una línea, en vez de una fila con «Hacer» por cada misión.
    val jornada = pv.jornada
    if ((pv.enCola == 0 || repetido) && !botonHistoria && jornada == null) return
    val suyo = if (p.ranura == null) "El piloto" else "Su piloto"
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!repetido && (pv.enCola > 0 || botonHistoria)) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono(if (pv.pausado) "pause" else "bot", if (pv.pausado) c.ambar else c.enlace, 15f)
            Texto(when {
                pv.enCola == 0 -> "$suyo de misiones no lleva ninguna."
                pv.pausado -> "$suyo de misiones está en pausa (${pv.enCola} en su cola)."
                else -> pv.texto ?: "$suyo de misiones lleva ${pv.enCola}."
            }, letra(12.5f, 500, if (pv.pausado) c.ambar else c.tinta2, alto = 1.35f), Modifier.weight(1f))
        }
        if (jornada != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono("map-pin", c.tinta3, 15f)
            Texto(jornada, letra(12.5f, 500, c.tinta2, alto = 1.35f), Modifier.weight(1f))
        }
        if (botonHistoria) BotonSecundario(if (p.ranura == null) "Hacer la Historia" else "Hacer su Historia", Modifier.fillMaxWidth(), alto = 40f,
            icono = "book-open") {
            nav.aviso.mostrar(control.misionEnPiloto(p.clave, MisionVista("historia", "Historia", "Historia", 0, 1, false), true))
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

/** «7 piezas · arma +7 · 1 mejora · 1 vacía». */
fun resumenDeEquipo(p: VistaPersonaje): String {
    if (p.equipo.isEmpty()) return "Todavía no lo veo"
    val arma = p.equipo.firstOrNull { it.ranura == "Arma" && it.estado != EstadoFila.VACIO }
    val mejoras = p.equipo.count { it.estado == EstadoFila.MEJORA }
    val vacias = p.equipo.count { it.estado == EstadoFila.VACIO && it.ranura != "Munición" }
    return listOfNotNull(
        "${p.equipo.count { it.estado != EstadoFila.VACIO }} piezas",
        arma?.let { "arma +${it.refino}" },
        if (p.resumen.municionFalta != null) (if (p.municionTrabada) "sin munición" else "va a comprar munición") else null,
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
                    // De dónde sale (v1.385) y su guía entera.
                    Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PildoraDeOrigen(b.oficial)
                        b.id?.let { id -> Texto("Ver la guía", letra(13f, 600, c.enlace), Modifier.filaTocable { nav.verBuild(id) }.padding(vertical = 8.dp, horizontal = 2.dp), lineas = 1) }
                    }
                } else {
                    Texto("Sin build", letra(12f, 600, c.ambar))
                    Texto("Repartes tú", cifra(17f, c.tinta))
                }
            }
            BotonSecundario("Cambiar", alto = 40f) { nav.elegirBuildDe = p.lugar }
        }
        // Sus tiers (v1.298): los de la guía de builds, y con qué build va mejor en pareja.
        b?.tiers?.let { t ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilaDeTiers(t)
                t.pareja?.let { Texto("Mejor pareja: $it", letra(12.5f, 500, c.tinta2)) }
                if (!t.todosFirmes) Texto("≈: con otros supuestos (el riesgo, el refino) cambia más de un tier", letra(11.5f, 500, c.tinta3))
            }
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
        // Su plan a largo plazo (v1.274): cada uno el suyo, juegue con el grupo o por su cuenta.
        p.plan?.let { pl ->
            Separador()
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Texto("Su plan al 99", letra(12.5f, 500, c.tinta3))
                Texto(pl.vale, letra(13.5f, 600, c.tinta))
                pl.al99?.let { Texto(it, letra(12.5f, 500, c.tinta2)) }
                pl.esperan?.let { Texto(it, letra(12.5f, 500, c.tinta2)) }
            }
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
