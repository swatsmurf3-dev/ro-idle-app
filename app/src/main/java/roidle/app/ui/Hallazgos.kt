package roidle.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

// Los hallazgos (v1.369): lo que cayó que vale la pena (cada pieza de equipo, cada carta y cada objeto raro o que le sirve a quien lo
// recogió), aparte de las líneas de Actividad, donde se perdía entre las ventas, los cambios de mapa y las misiones. Angel: «saber
// perfectamente si cayó un equipo o objeto raro o útil al personaje».

/** Los filtros de los hallazgos ([EstadoNav.filtroHallazgos] es el índice). «Útiles»: los destacados. */
val FILTROS_DE_HALLAZGOS = listOf("Todos", "Útiles", "Equipo", "Cartas", "Objetos raros")

fun pasaFiltroDeHallazgos(f: Int, h: HallazgoVista): Boolean = when (f) {
    1 -> h.destacado
    2 -> h.tipo == TipoHallazgo.EQUIPO
    3 -> h.tipo == TipoHallazgo.CARTA
    4 -> h.tipo == TipoHallazgo.OBJETO
    else -> true
}

/** El color de un hallazgo: verde si le sirve (o ya lo lleva), oro lo que buscabas o trae runa Legendaria, gris lo que guarda y apagado lo que vende. */
fun colorDeHallazgo(h: HallazgoVista, c: EsquemaRo): Color = when {
    h.destino == DestinoHallazgo.LE_SIRVE || h.destino == DestinoHallazgo.PUESTO -> c.verde
    h.destacado -> c.oro
    h.destino == DestinoHallazgo.GUARDA -> c.tinta2
    else -> c.tinta3
}

/** El color de una runa por su rareza: Común gris, Incomún verde, Rara azul y Legendaria oro. */
fun colorDeRuna(rareza: Int, c: EsquemaRo): Color = when (rareza) {
    3 -> c.oro
    2 -> c.azul
    1 -> c.verde
    else -> c.tinta2
}

/** «2 de equipo · 1 carta · 1 objeto raro»: cuántos hallazgos de cada tipo hay en [hs] (vacío sin ninguno). */
fun cuentaDeHallazgos(hs: List<HallazgoVista>): String {
    val equipo = hs.count { it.tipo == TipoHallazgo.EQUIPO }
    val cartas = hs.count { it.tipo == TipoHallazgo.CARTA }
    val raros = hs.count { it.tipo == TipoHallazgo.OBJETO }
    return listOfNotNull(
        equipo.takeIf { it > 0 }?.let { "$it de equipo" },
        cartas.takeIf { it > 0 }?.let { if (it == 1) "1 carta" else "$it cartas" },
        raros.takeIf { it > 0 }?.let { if (it == 1) "1 objeto raro" else "$it objetos raros" },
    ).joinToString(" · ")
}

/**
 * Un hallazgo: qué es (el icono de su tipo, con el borde de su color y un punto si es nuevo), su nombre y cuántos, qué se hizo con él (la
 * píldora: «Le sirve», «Lo lleva puesto», «Lo guarda» o «Se vende»), quién lo recogió, dónde y a qué hora, por qué, y sus runas, cada una
 * con el color de su rareza. [conQuien]: con el nombre de quien lo recogió (sin él cuando la lista ya es de uno solo).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilaDeHallazgo(h: HallazgoVista, conQuien: Boolean, nuevo: Boolean = h.nuevo, alTocar: (() -> Unit)? = null) {
    val c = ro
    val color = colorDeHallazgo(h, c)
    val vende = h.destino == DestinoHallazgo.VENDE
    Row((if (alTocar != null) Modifier.filaTocable(alTocar = alTocar) else Modifier).fillMaxWidth().heightIn(min = 56.dp)
        .padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.padding(top = 1.dp)) { IconoDeHallazgo(h, if (vende) c.apagado else color, 32f, nuevo) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Texto(buildAnnotatedString {
                    append(h.nombre)
                    if (h.cantidad > 1) withStyle(SpanStyle(color = c.tinta3, fontWeight = FontWeight.Medium)) { append(" ×${h.cantidad}") }
                }, letra(14.5f, 600, if (vende) c.tinta2 else c.tinta, alto = 1.3f), Modifier.weight(1f).padding(top = 1.dp), lineas = 2)
                PildoraTexto(h.destino.texto, color)
            }
            Texto(buildAnnotatedString {
                if (conQuien) withStyle(SpanStyle(color = if (vende) c.tinta2 else c.tintaSuave, fontWeight = FontWeight.SemiBold)) { append(h.quien) }
                val resto = listOfNotNull(h.mapa, h.hora).joinToString(" · ")
                if (conQuien && resto.isNotEmpty()) append(" · ")
                append(resto)
            }, letra(12.5f, 500, c.tinta3), lineas = 1)
            // Por qué (lo de la píldora no se repite: «Va a la tienda») y, de lo raro, cada cuántos cae.
            val nota = listOfNotNull(h.nota.takeIf { it.isNotBlank() && !vende }, h.raro?.let { "cae $it" }).joinToString(" · ")
            if (nota.isNotEmpty()) Texto(nota, letra(12.5f, 500, if (h.destacado) color else c.tinta2, alto = 1.35f), lineas = 2)
            if (h.runas.isNotEmpty()) FlowRow(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                h.runas.forEach { r ->
                    val cr = colorDeRuna(r.rareza, c)
                    PildoraTexto(r.texto, if (vende && r.rareza == 0) c.tinta3 else cr, tam = 11f, relleno = PaddingValues(horizontal = 7.dp, vertical = 3.dp))
                }
            }
        }
    }
}

/** El punto de «nuevo» sobre el icono de un hallazgo. */
@Composable
private fun IconoDeHallazgo(h: HallazgoVista, color: Color, tam: Float, nuevo: Boolean) {
    val c = ro
    Box {
        Inicial("", color, tam, icono = h.tipo.icono)
        if (nuevo) Box(Modifier.align(Alignment.TopEnd).offset(x = 2.dp, y = (-2).dp).size(11.dp).background(c.superficie, CircleShape).padding(2.dp)
            .background(c.acento, CircleShape))
    }
}

/** Un hallazgo en dos renglones, para Inicio: su nombre y qué se hizo con él; quién lo recogió y por qué. Entero, en Actividad › Hallazgos. */
@Composable
private fun FilaCortaDeHallazgo(h: HallazgoVista, conQuien: Boolean, alTocar: () -> Unit) {
    val c = ro
    val color = colorDeHallazgo(h, c)
    Row(Modifier.fillMaxWidth().filaTocable(alTocar = alTocar).heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconoDeHallazgo(h, color, 28f, h.nuevo)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(buildAnnotatedString {
                append(h.nombre)
                if (h.cantidad > 1) withStyle(SpanStyle(color = c.tinta3, fontWeight = FontWeight.Medium)) { append(" ×${h.cantidad}") }
            }, letra(14f, 600, c.tinta), lineas = 1)
            Texto(buildAnnotatedString {
                if (conQuien) withStyle(SpanStyle(color = c.tintaSuave, fontWeight = FontWeight.SemiBold)) { append(h.quien) }
                if (conQuien && h.nota.isNotBlank()) append(" · ")
                append(h.nota)
            }, letra(12.5f, 500, c.tinta2), lineas = 1)
        }
        PildoraTexto(h.destino.texto, color)
    }
}

/** Cuántos hallazgos útiles caben en Inicio (los demás, en Actividad). */
const val HALLAZGOS_EN_INICIO = 3

/**
 * Los hallazgos en Inicio (v1.369), debajo de «Necesita tu atención»: los útiles que no viste (hasta [HALLAZGOS_EN_INICIO], en dos renglones cada
 * uno) y, vistos ya, lo de hoy en un renglón, para que no le quite el lugar a lo que hace cada grupo. Tocarla abre Actividad › Hallazgos. Sin
 * nada de hoy ni nada nuevo, no sale.
 */
@Composable
fun TarjetaDeHallazgos(v: VistaApp, nav: EstadoNav) {
    val c = ro
    val deHoy = v.hallazgos.filter { it.hoy }
    val nuevos = v.hallazgos.filter { it.nuevo && it.destacado }
    if (deHoy.isEmpty() && nuevos.isEmpty()) return
    val color = if (nuevos.isNotEmpty()) c.verde else c.tinta2
    val conQuien = v.personajes.size > 1
    TarjetaLista(borde = if (nuevos.isNotEmpty()) c.verde.al(0.4f) else c.borde) {
        Row(Modifier.fillMaxWidth().filaTocable { nav.verHallazgos() }.heightIn(min = 42.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono("star", color, 16f)
            Texto(when (nuevos.size) { 0 -> "HALLAZGOS DE HOY"; 1 -> "HALLAZGOS · 1 NUEVO"; else -> "HALLAZGOS · ${nuevos.size} NUEVOS" },
                letra(12f, 700, color, espacio = 0.08f), Modifier.weight(1f), lineas = 1)
            Texto("Ver todos", letra(13f, 600, c.enlace), lineas = 1)
        }
        if (nuevos.isNotEmpty()) {
            nuevos.take(HALLAZGOS_EN_INICIO).forEach { h ->
                Separador()
                FilaCortaDeHallazgo(h, conQuien) { nav.verHallazgos() }
            }
            (nuevos.size - HALLAZGOS_EN_INICIO).takeIf { it > 0 }?.let {
                Separador()
                Texto(if (it == 1) "Y 1 más sin ver." else "Y $it más sin ver.", letra(12.5f, 500, c.tinta2),
                    Modifier.fillMaxWidth().filaTocable { nav.verHallazgos() }.padding(horizontal = 14.dp, vertical = 9.dp))
            }
        } else {
            // Ya los viste: lo de hoy en un renglón (los útiles por su nombre; lo demás, cuántos).
            val utiles = deHoy.filter { it.destacado }
            val texto = if (utiles.isEmpty()) cuentaDeHallazgos(deHoy) + ". Nada que les sirva todavía."
            else utiles.take(HALLAZGOS_EN_INICIO).joinToString(" · ") { if (conQuien) "${it.nombre} (${it.quien})" else it.nombre } +
                ((deHoy.size - minOf(utiles.size, HALLAZGOS_EN_INICIO)).takeIf { it > 0 }?.let { " y $it más" } ?: "") + "."
            Texto(texto, letra(12.5f, 500, c.tinta2, alto = 1.35f),
                Modifier.fillMaxWidth().filaTocable { nav.verHallazgos() }.padding(start = 14.dp, end = 14.dp, bottom = 11.dp), lineas = 2)
        }
    }
}

/**
 * Actividad › Hallazgos (v1.369): todo lo que cayó que vale la pena, por día y lo más nuevo arriba, de todos o de [quien], con sus filtros
 * (cada uno con cuántos hay). Al abrirla se dan por vistos; los que no habías visto siguen con su punto mientras la miras.
 */
@Composable
fun HallazgosDeActividad(v: VistaApp, control: ControlUi, nav: EstadoNav, quien: String?) {
    val c = ro
    var marcados by remember { mutableStateOf(emptySet<String>()) }
    val sinVer = v.hallazgos.filter { it.nuevo }.map { it.clave }
    LaunchedEffect(sinVer) {
        if (sinVer.isNotEmpty()) { marcados = marcados + sinVer; control.hallazgosVistos() }
    }
    val deQuien = v.hallazgos.filter { quien == null || it.quien == quien }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.sangrado(16.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FILTROS_DE_HALLAZGOS.forEachIndexed { i, t ->
                val n = deQuien.count { pasaFiltroDeHallazgos(i, it) }
                Chip(if (n > 0) "$t · $n" else t, nav.filtroHallazgos == i, relleno = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) { nav.filtroHallazgos = i }
            }
        }
        val lista = deQuien.filter { pasaFiltroDeHallazgos(nav.filtroHallazgos, it) }
        Entrada(Pair(quien, nav.filtroHallazgos), 300) {
            if (lista.isEmpty()) {
                Vacio(when {
                    v.hallazgos.isEmpty() -> "Todavía no cayó nada que anotar."
                    quien != null -> "Nada de $quien con este filtro."
                    else -> "Nada con este filtro."
                })
            } else Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Por día (ya vienen del más nuevo al más viejo).
                var desde = 0
                while (desde < lista.size) {
                    val dia = lista[desde].dia
                    var hasta = desde
                    while (hasta < lista.size && lista[hasta].dia == dia) hasta++
                    val delDia = lista.subList(desde, hasta)
                    RotuloDeSeccion(dia, color = c.tinta2)
                    TarjetaLista {
                        delDia.forEachIndexed { i, h ->
                            if (i > 0) Separador()
                            FilaDeHallazgo(h, conQuien = quien == null && v.personajes.size > 1, nuevo = h.nuevo || h.clave in marcados)
                        }
                    }
                    desde = hasta
                }
            }
        }
        Texto("Aquí queda cada pieza de equipo, cada carta y cada objeto raro que recogen, con quién lo recogió y qué hizo con él. «Útiles»: lo que le " +
            "sirve a quien lo recogió, lo que buscabas y las piezas con runa Legendaria.", letra(12.5f, 500, c.tinta3, alto = 1.4f),
            Modifier.padding(horizontal = 4.dp))
    }
}
