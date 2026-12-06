package roidle.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** El color de cada tipo de línea del registro. */
fun colorDeLinea(t: TipoLinea, c: EsquemaRo): Color = when (t) {
    TipoLinea.ALERTA -> c.rojo
    TipoLinea.BOTIN, TipoLinea.TIENDA -> c.oro
    TipoLinea.NIVEL -> c.lila
    TipoLinea.MAPA -> c.azul
    TipoLinea.BOT, TipoLinea.MISION -> c.verde
    TipoLinea.RED -> c.tinta3
}

private val FILTROS = listOf("Todo", "Alertas", "Botín", "Viajes", "Niveles")

private fun pasaFiltro(f: Int, t: TipoLinea) = when (f) {
    1 -> t == TipoLinea.ALERTA
    2 -> t == TipoLinea.BOTIN || t == TipoLinea.TIENDA
    3 -> t == TipoLinea.MAPA
    4 -> t == TipoLinea.NIVEL
    else -> true
}

/** Registro: lo que pasó, en una línea de tiempo con iconos y frases cortas (lo más nuevo arriba). */
@Composable
fun PantallaRegistro(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    var filtro by rememberSaveable { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TituloOrnamental("Lo que pasó") {
            Row(Modifier.presionable { nav.aviso.mostrar(control.copiarRegistro()) }.marco(c.bordeFuerte, redondo(12f))
                .padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icono("copy", c.tinta, 15f)
                Texto("Copiar", nunito(12.5f, 800, c.tinta), lineas = 1)
            }
        }
        Row(Modifier.sangrado(16.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FILTROS.forEachIndexed { i, t -> Chip(t, filtro == i, relleno = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) { filtro = i } }
        }
        val lineas = v.registro.filter { pasaFiltro(filtro, it.tipo) }
        if (lineas.isEmpty()) Vacio(if (v.registro.isEmpty()) "Todavía no pasó nada." else "Nada de esto por ahora.")
        Entrada(filtro, 350) {
            Column {
                lineas.forEachIndexed { j, l -> LineaDeTiempo(l, j == lineas.lastIndex) }
            }
        }
    }
}

@Composable
private fun LineaDeTiempo(l: LineaVista, ultima: Boolean) {
    val c = ro
    val color = colorDeLinea(l.tipo, c)
    Row(Modifier.height(IntrinsicSize.Min)) {
        Column(Modifier.width(36.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(36.dp).background(color.al(0x1C / 255f), CircleShape), contentAlignment = Alignment.Center) {
                Icono(l.tipo.icono, color, 18f)
            }
            Box(Modifier.weight(1f).width(2.dp).heightIn(min = 14.dp).background(if (ultima) Color.Transparent else c.borde))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(top = 6.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(l.hora, nunito(12f, 800, c.tinta3, cifras = true), lineas = 1)
            Texto(l.texto, nunito(14.5f, 700, if (l.tipo == TipoLinea.ALERTA) c.tinta else c.tintaSuave, alto = 1.4f))
        }
    }
}
