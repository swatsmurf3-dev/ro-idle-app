package roidle.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/** Mapas: dónde cazar para el personaje elegido (o el grupo), por EXP, zeny, un objeto o mejoras. */
@Composable
fun PantallaMapas(p: VistaPersonaje?, control: ControlUi, nav: EstadoNav) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TituloOrnamental("Dónde cazar")
        ControlSegmentado(listOf("EXP", "Zeny", "Objeto", "Mejora"), nav.meta.ordinal) {
            nav.meta = MetaMapa.entries[it]; nav.mapaAbierto = 0
        }
        if (nav.meta == MetaMapa.OBJETO) Entrada("objeto", 300) { BuscadorDeObjetos(p, control, nav) }
        else RankingDeMapas(p, control, nav)
    }
}

// ── Ranking por EXP, zeny o mejoras ─────────────────────────────────────────────────────────

@Composable
private fun RankingDeMapas(p: VistaPersonaje?, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val m = control.mapas(p?.clave, nav.meta)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RotuloDeCalculo(m.paraQuien, m.unidad)
        when {
            m.filas.isEmpty() && m.calculando -> Vacio("Calculando…")
            m.filas.isEmpty() -> Vacio(m.vacio ?: "Todavía no hay mapas para mostrar.")
            else -> {
                val tope = m.filas.maxOf { it.cifra }.takeIf { it > 0 } ?: 1.0
                m.filas.forEachIndexed { i, f ->
                    TarjetaDeMapa(i, f.nombre, f.valor, (f.cifra / tope).toFloat(), f.riesgo, nav.mapaAbierto == i, "Ir a cazar aquí",
                        alAbrir = { nav.mapaAbierto = i }, alIr = { nav.aviso.mostrar(control.irACazar(p?.clave, f)) }) {
                        if (f.abates != null) Texto(f.abates, nunito(12f, 700, c.tinta3), lineas = 1)
                        if (f.aqui) {
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                                Texto("● Están aquí", nunito(12f, 800, c.verde), lineas = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** «Calculado con los números de Arkan» y, a la derecha, la unidad. */
@Composable
private fun RotuloDeCalculo(paraQuien: String, unidad: String) {
    val c = ro
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Texto(paraQuien, nunito(12f, 700, c.tinta3), Modifier.weight(1f), lineas = 1)
        Texto(unidad, nunito(12f, 700, c.tinta3), lineas = 1)
    }
}

/**
 * Una tarjeta del ranking: posición, nombre, valor, barra del color del riesgo y, abajo, el riesgo con [abajo]. Abierta, el borde se
 * dora y aparece el botón [boton].
 */
@Composable
private fun TarjetaDeMapa(i: Int, nombre: String, valor: String, fraccion: Float, riesgo: Riesgo, abierta: Boolean, boton: String,
                          alAbrir: () -> Unit, alIr: () -> Unit,
                          abajo: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val c = ro
    val borde by animateColorAsState(if (abierta) c.oro.al(0.55f) else c.borde, tween(250), label = "mapaBorde")
    val rc = colorDeRiesgo(riesgo, c)
    val forma = redondo(16f)
    Column(Modifier.fillMaxWidth().background(c.superficie, forma).marco(borde, forma)
        .presionable(1f, alTocar = alAbrir).padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Texto((i + 1).toString().padStart(2, '0'), fredoka(15f, if (i == 0) c.oro else c.tinta3), Modifier.alignByBaseline(), lineas = 1)
            Texto(nombre, nunito(15f, 800, c.tinta), Modifier.weight(1f).alignByBaseline())
            Texto(valor, fredoka(17f, c.tinta, cifras = true), Modifier.alignByBaseline(), lineas = 1)
        }
        Barra(fraccion, alto = 6f, radio = 3f, color = rc)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PildoraTexto(riesgo.texto, rc)
            abajo()
        }
        if (abierta) Entrada(nombre, 250) { BotonOro(boton, Modifier.fillMaxWidth(), alto = 46f, radio = 12f, tam = 14f, alTocar = alIr) }
    }
}

// ── Buscador de objetos ─────────────────────────────────────────────────────────────────────

fun colorDeTipo(t: TipoObjeto, c: EsquemaRo) = when (t) {
    TipoObjeto.REFINO -> c.verde
    TipoObjeto.CARTA -> c.oro
    TipoObjeto.EQUIPO -> c.azul
    TipoObjeto.MATERIAL -> c.tinta2
}

/** «1,8 / h», «1 cada 67 min» o «1 cada 2,5 h». */
fun cuantosCaen(h: Double): String {
    if (h <= 0.0 || h.isNaN()) return "—"
    fun num(v: Double) = (if (v < 10) String.format(Locale.US, "%.1f", v).removeSuffix(".0") else v.roundToInt().toString()).replace('.', ',')
    return when {
        h >= 1 -> num(h) + " / h"
        60 / h <= 120 -> "1 cada " + (60 / h).roundToInt() + " min"
        else -> "1 cada " + num(1 / h) + " h"
    }
}

@Composable
private fun BuscadorDeObjetos(p: VistaPersonaje?, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val obj = nav.objeto
    if (obj == null) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CampoDeBusqueda(nav.busqueda) { nav.busqueda = it }
            val q = nav.busqueda.trim()
            if (q.isNotEmpty()) {
                val sugs = control.buscarObjetos(q)
                TarjetaLista(radio = 16f) {
                    sugs.forEach { s ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { nav.objeto = s; nav.busqueda = ""; nav.objetoAbierto = 0 }
                            .padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Texto(s.nombre, nunito(15f, 800, c.tinta), Modifier.weight(1f), lineas = 1)
                            PildoraTexto(s.tipo.texto, colorDeTipo(s.tipo, c))
                        }
                        Separador()
                    }
                    if (sugs.isEmpty()) Texto("No encuentro ese objeto.", nunito(14f, 700, c.tinta3), Modifier.padding(horizontal = 14.dp, vertical = 16.dp))
                }
            } else {
                val faltan = control.faltantes()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Texto("Le falta a tu grupo", nunito(12f, 800, c.tinta2), Modifier.padding(horizontal = 4.dp))
                    if (faltan.isEmpty()) Vacio("A tu grupo no le falta nada por ahora.")
                    else TarjetaLista(radio = 16f) {
                        faltan.forEach { f ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp)
                                .filaTocable { nav.objeto = ObjetoBuscable(f.id, f.nombre, f.tipo); nav.busqueda = ""; nav.objetoAbierto = 0 }
                                .padding(start = 14.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Texto(f.nombre, nunito(15f, 800, c.tinta), lineas = 1)
                                    Texto(f.para, nunito(12f, 700, c.tinta3), lineas = 2)
                                }
                                PildoraTexto(f.tipo.texto, colorDeTipo(f.tipo, c))
                                Icono("chevron-right", c.apagado2, 14f, trazo = 2.5f)
                            }
                            Separador()
                        }
                    }
                }
            }
        }
        return
    }
    val v = control.objeto(obj.id, p?.clave)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // La tarjeta «BUSCANDO» con el objeto y el botón para quitarlo.
        Row(Modifier.padding(bottom = 4.dp).fillMaxWidth()
            .background(Brush.verticalGradient(listOf(c.superficieAlta, c.superficie)), redondo(16f)).marco(c.oro.al(0.35f), redondo(16f))
            .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Texto("BUSCANDO", rotulo(c.oro), lineas = 1)
                Texto(obj.nombre, fredoka(21f, c.tinta), lineas = 2)
            }
            PildoraTexto(obj.tipo.texto, colorDeTipo(obj.tipo, c))
            BotonIcono("x", borde = c.bordeFuerte, color = c.tinta, tam = 18f, descripcion = "Quitar") { nav.objeto = null; nav.busqueda = "" }
        }
        RotuloDeCalculo(v.paraQuien, "Cuántos caen")
        when {
            v.filas.isEmpty() && v.calculando -> Vacio("Calculando…")
            v.filas.isEmpty() -> Vacio("No cae en los mapas que ya abriste.")
            else -> {
                val tope = v.filas.maxOf { it.porHora }.takeIf { it > 0 } ?: 1.0
                v.filas.forEachIndexed { i, f ->
                    val fr = max(4, (f.porHora / tope * 100).roundToInt()) / 100f
                    TarjetaDeMapa(i, f.nombre, cuantosCaen(f.porHora), fr, f.riesgo, nav.objetoAbierto == i, "Cazar aquí",
                        alAbrir = { nav.objetoAbierto = i }, alIr = { nav.aviso.mostrar(control.cazarObjeto(p?.clave, obj, f)) }) {
                        Texto("Lo sueltan: " + f.loSueltan, nunito(12f, 700, c.tinta3), Modifier.weight(1f, fill = false))
                    }
                }
            }
        }
        if (!v.cerrados.isNullOrBlank()) {
            Texto("También cae en mapas que aún no abres: ${v.cerrados}.", nunito(12.5f, 700, c.tinta3, alto = 1.4f),
                Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
        }
    }
}

/** El campo «Busca un objeto o una carta» (alto 52, lupa de 18). */
@Composable
private fun CampoDeBusqueda(texto: String, alCambiar: (String) -> Unit) {
    val c = ro
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).background(c.superficie, redondo(14f)).marco(c.bordeFuerte, redondo(14f))
        .padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icono("search", c.tinta2, 18f)
        CampoDeTexto(texto, "Busca un objeto o una carta", Modifier.weight(1f), nunito(15f, 700, c.tinta), alCambiar = alCambiar)
    }
}

/** Un campo de texto sin adornos: el texto con [estilo] y, vacío, la [pista] en #8A8CA3. */
@Composable
fun CampoDeTexto(texto: String, pista: String, modifier: Modifier = Modifier, estilo: androidx.compose.ui.text.TextStyle = nunito(15f, 700, ro.tinta),
                 secreto: Boolean = false, teclado: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), alCambiar: (String) -> Unit) {
    val c = ro
    BasicTextField(texto, alCambiar, modifier, textStyle = estilo, singleLine = true, cursorBrush = SolidColor(c.oro), keyboardOptions = teclado,
        visualTransformation = if (secreto) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        decorationBox = { campo ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (texto.isEmpty()) Texto(pista, estilo.copy(color = c.tinta3), lineas = 1)
                campo()
            }
        })
}
