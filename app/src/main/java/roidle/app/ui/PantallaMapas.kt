package roidle.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/** Los segmentos de Mapas en su orden (v1.257: «Materiales» antes de «Buscar»; el enum sigue como estaba). */
private val METAS = listOf(MetaMapa.EXP, MetaMapa.ZENY, MetaMapa.MEJORA, MetaMapa.OBJETO)

/**
 * Mapas: dónde cazan ahora y dónde conviene cazar para el personaje elegido (o el grupo), por EXP, zeny, materiales o un objeto.
 * v1.257: arriba, «Ahora» (el mapa de ahora, por qué están ahí, lo que rinde y qué hará el autopiloto); cada mapa con sus niveles y sus
 * monstruos y, al abrirlo, lo que rinde por hora, la EXP de cada uno, cada monstruo, el riesgo explicado y «Fijar aquí».
 */
@Composable
fun PantallaMapas(p: VistaPersonaje?, control: ControlUi, nav: EstadoNav) {
    val ahora = control.ahoraMapa(p?.clave)
    val ranking = if (nav.meta == MetaMapa.OBJETO) null else control.mapas(p?.clave, nav.meta)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TituloOrnamental("Dónde cazar")
        if (ahora != null) TarjetaAhora(ahora, ranking, nav.meta, control, nav)
        ControlSegmentado(listOf("EXP", "Zeny", "Materiales", "Buscar"), METAS.indexOf(nav.meta).coerceAtLeast(0)) {
            nav.meta = METAS[it]; nav.mapaAbierto = 0
        }
        if (ranking == null) Entrada("objeto", 300) { BuscadorDeObjetos(p, control, nav) }
        else RankingDeMapas(ranking, p, control, nav)
    }
}

// ── Ahora ───────────────────────────────────────────────────────────────────────────────────

/** Arriba de todo: dónde cazan, por qué, cuánto rinde, si hay uno mejor y qué hará el autopiloto. */
@Composable
private fun TarjetaAhora(a: AhoraMapa, m: VistaMapas?, meta: MetaMapa, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Tarjeta(radio = 18f, borde = c.oro.al(0.35f), degradado = true, relleno = PaddingValues(16.dp), espacio = 8f) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto(a.porQue, rotulo(c.oro), Modifier.weight(1f), lineas = 2)
            a.riesgo?.let { PildoraTexto(it.texto, colorDeRiesgo(it, c)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (a.fijado) Icono("map-pin", c.oro, 18f)
            Texto(a.nombre, fredoka(22f, c.tinta), Modifier.weight(1f), lineas = 2)
        }
        if (a.cifras.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { a.cifras.forEach { (v, u) -> CifraAhora(v, u) } }
            Texto(if (a.medido) "La EXP, medida en esta sesión." else "Calculado por la app (la EXP medida llega a los 10 min).",
                nunito(11.5f, 700, c.tinta3), lineas = 2)
        }
        posicionEnElRanking(m, meta)?.let { (mejor, texto) ->
            LineaAhora(if (mejor) "check" else "arrow-up", if (mejor) c.verde else c.oro, texto)
        }
        a.siguiente?.let { LineaAhora("bot", c.tinta3, it) }
        if (a.fijado) BotonSecundario("Soltar el mapa", Modifier.fillMaxWidth(), alto = 42f, icono = "map-pin") {
            nav.aviso.mostrar(control.soltarMapa())
        }
    }
}

/** Un icono y una frase (las líneas de «Ahora»). */
@Composable
private fun LineaAhora(icono: String, color: Color, texto: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Icono(icono, color, 14f, Modifier.padding(top = 2.dp), trazo = 2.4f)
        Texto(texto, nunito(12.5f, 700, ro.tinta2, alto = 1.35f), Modifier.weight(1f))
    }
}

@Composable
private fun CifraAhora(valor: String, unidad: String) {
    val c = ro
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Texto(valor, fredoka(18f, c.tinta, cifras = true), Modifier.alignByBaseline(), lineas = 1)
        Texto(unidad, nunito(12f, 700, c.tinta3), Modifier.alignByBaseline(), lineas = 1)
    }
}

/**
 * Dónde queda el mapa de ahora en la lista de [meta]: (es el mejor, la frase). «Es el mejor de los 10 para EXP.», «Es el 3.º de 10
 * para EXP: Cueva de Payon 1 rinde un 12 % más.» o «No está entre los 10 mejores…». Null sin lista (o buscando un objeto).
 */
fun posicionEnElRanking(m: VistaMapas?, meta: MetaMapa): Pair<Boolean, String>? {
    if (m == null || m.filas.isEmpty()) return null
    val para = when (meta) { MetaMapa.EXP -> "EXP"; MetaMapa.ZENY -> "zeny"; MetaMapa.MEJORA -> "materiales"; MetaMapa.OBJETO -> return null }
    val n = m.filas.size
    val i = m.filas.indexOfFirst { it.aqui }
    val primero = m.filas[0]
    return when {
        n == 1 && i == 0 -> true to "Es el único que sirve para $para a su nivel."
        i == 0 -> true to "Es el mejor de los $n para $para."
        i < 0 && n == 1 -> false to "El único que sirve para $para a su nivel es ${primero.nombre}."
        i < 0 -> false to "No está entre los $n mejores para $para: el primero es ${primero.nombre}."
        else -> {
            val mas = m.filas[i].cifra.takeIf { it > 0 }?.let { ((primero.cifra / it - 1) * 100).roundToInt() }?.takeIf { it > 0 }
            false to "Es el ${i + 1}.º de $n para $para" + (mas?.let { ": ${primero.nombre} rinde un $it\u00A0% más." } ?: ".")
        }
    }
}

// ── Ranking por EXP, zeny o materiales ──────────────────────────────────────────────────────

@Composable
private fun RankingDeMapas(m: VistaMapas, p: VistaPersonaje?, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RotuloDeCalculo(m.paraQuien, m.unidad, if (m.grupo) "users" else "user")
        when {
            m.filas.isEmpty() && m.calculando -> Vacio("Calculando…")
            m.filas.isEmpty() -> Vacio(m.vacio ?: "Todavía no hay mapas para mostrar.")
            else -> {
                val tope = m.filas.maxOf { it.cifra }.takeIf { it > 0 } ?: 1.0
                m.filas.forEachIndexed { i, f ->
                    TarjetaDeMapa(i, f.nombre, f.valor, (f.cifra / tope).toFloat(), f.riesgo, nav.mapaAbierto == i,
                        alAbrir = { nav.mapaAbierto = if (nav.mapaAbierto == i) -1 else i },
                        abajo = {
                            Texto(listOfNotNull(f.abates, f.niveles).joinToString(" · "), nunito(12f, 700, c.tinta3), Modifier.weight(1f), lineas = 1)
                            when {
                                f.fijado -> Texto("Fijado", nunito(12f, 800, c.oro), lineas = 1)
                                f.aqui -> Texto("● Están aquí", nunito(12f, 800, c.verde), lineas = 1)
                            }
                        },
                        monstruos = f.monstruos) {
                        DetalleDeMapa(f, m, p, control, nav)
                    }
                }
                if (m.calculando) Texto("Recalculando…", nunito(12f, 700, c.tinta3), Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

/** «Para el grupo de 4 · los mueve a todos» con su icono y, a la derecha, la unidad. */
@Composable
private fun RotuloDeCalculo(paraQuien: String, unidad: String, icono: String? = null) {
    val c = ro
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (icono != null && paraQuien.isNotBlank()) Icono(icono, c.tinta3, 14f)
        Texto(paraQuien, nunito(12f, 700, c.tinta3), Modifier.weight(1f), lineas = 2)
        Texto(unidad, nunito(12f, 700, c.tinta3), lineas = 1)
    }
}

/**
 * Una tarjeta del ranking: posición, nombre, valor, barra del color del riesgo, abajo el riesgo con [abajo] y, si hay, sus
 * [monstruos]. Abierta, el borde se dora y aparece [detalle].
 */
@Composable
private fun TarjetaDeMapa(i: Int, nombre: String, valor: String, fraccion: Float, riesgo: Riesgo, abierta: Boolean, alAbrir: () -> Unit,
                          abajo: @Composable RowScope.() -> Unit, monstruos: String? = null,
                          detalle: @Composable ColumnScope.() -> Unit) {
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
        if (monstruos != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icono("swords", c.tinta3, 13f)
                Texto(monstruos, nunito(12f, 700, c.tinta2), Modifier.weight(1f), lineas = 1)
            }
        }
        if (abierta) Entrada(nombre, 250) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { detalle() } }
    }
}

/** Lo que se ve al abrir un mapa: por hora, cada uno del grupo, los materiales, cada monstruo, el riesgo y los botones. */
@Composable
private fun DetalleDeMapa(f: FilaMapa, m: VistaMapas, p: VistaPersonaje?, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val d = f.detalle
    if (d != null) {
        Separador()
        if (d.porHora.isNotEmpty()) {
            Texto("POR HORA", rotulo(c.tinta3), lineas = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { d.porHora.forEach { (v, r) -> CasillaPorHora(v, r, Modifier.weight(1f)) } }
        }
        d.zeny?.let { Texto(it, nunito(12f, 700, c.tinta3, alto = 1.35f)) }
        if (d.cadaUno.isNotEmpty()) {
            Texto("EXP DE CADA UNO", rotulo(c.tinta3), Modifier.padding(top = 4.dp), lineas = 1)
            d.cadaUno.forEach { u ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Texto(u.nombre, nunito(12.5f, 800, c.tinta2), Modifier.width(84.dp), lineas = 1)
                    Barra(u.fraccion, Modifier.weight(1f), alto = 6f, radio = 3f, color = c.oro.al(0.85f))
                    Texto(u.valor, fredoka(13.5f, c.tinta, cifras = true), Modifier.width(54.dp), lineas = 1, alinear = TextAlign.End)
                }
            }
        }
        if (d.materiales.isNotEmpty()) {
            Texto("LOS MATERIALES", rotulo(c.tinta3), Modifier.padding(top = 4.dp), lineas = 1)
            d.materiales.forEach { (n, v) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto(n, nunito(13f, 800, c.tinta), Modifier.weight(1f), lineas = 1)
                    Texto(v, nunito(12f, 700, c.tinta2), lineas = 1)
                }
            }
        }
        if (d.monstruos.isNotEmpty()) {
            Texto(if (m.grupo) "LOS MONSTRUOS · CUÁNTOS MATA EL GRUPO" else "LOS MONSTRUOS · CÓMO ES LA PELEA", rotulo(c.tinta3),
                Modifier.padding(top = 4.dp), lineas = 1)
            d.monstruos.forEach { mo ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto(mo.nombre, nunito(13f, 800, c.tinta), Modifier.widthIn(max = 150.dp), lineas = 1)
                    mo.nivel?.let { Texto("Nv $it", nunito(12f, 700, c.tinta3), lineas = 1) }
                    Texto(mo.texto, nunito(12f, 700, c.tinta2, alto = 1.3f), Modifier.weight(1f), lineas = 2, alinear = TextAlign.End)
                }
            }
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono(if (f.riesgo.ordinal <= Riesgo.POCIONES.ordinal) "shield" else "triangle-alert", colorDeRiesgo(f.riesgo, c), 15f, Modifier.padding(top = 2.dp))
            Texto(d.riesgo, nunito(12.5f, 700, c.tinta2, alto = 1.35f), Modifier.weight(1f))
        }
    }
    val ir = { nav.aviso.mostrar(control.irACazar(p?.clave, f)) }
    val fijar = { nav.aviso.mostrar(control.fijarMapa(p?.clave, f)) }
    when {
        // Fijado donde están: se suelta arriba, en «Ahora» (un solo botón).
        f.fijado && f.aqui -> Texto("Fijado: el autopiloto no los mueve de aquí. Se suelta arriba, en «Ahora».", nunito(12.5f, 700, c.tinta3, alto = 1.35f))
        f.fijado -> BotonSecundario("Soltar el mapa", Modifier.fillMaxWidth().padding(top = 4.dp), alto = 44f, icono = "map-pin") {
            nav.aviso.mostrar(control.soltarMapa())
        }
        f.aqui && m.sePuedeFijar -> BotonSecundario("Fijar aquí", Modifier.fillMaxWidth().padding(top = 4.dp), alto = 44f, icono = "map-pin", alTocar = fijar)
        f.aqui -> Texto("Ya caza aquí.", nunito(12.5f, 700, c.tinta3))
        m.sePuedeFijar -> Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonOro("Ir a cazar aquí", Modifier.weight(1.6f), alto = 46f, radio = 12f, tam = 14f, alTocar = ir)
            BotonSecundario("Fijar aquí", Modifier.weight(1f), alto = 44f, icono = "map-pin", alTocar = fijar)
        }
        else -> BotonOro("Ir a cazar aquí", Modifier.fillMaxWidth().padding(top = 4.dp), alto = 46f, radio = 12f, tam = 14f, alTocar = ir)
    }
    if (m.sePuedeFijar && !f.fijado) {
        Texto(if (f.aqui) "«Fijar»: se quedan aquí hasta que lo sueltes; mientras, el autopiloto no los mueve."
            else "«Ir»: el autopiloto lo puede cambiar si encuentra uno mejor. «Fijar»: se quedan aquí hasta que lo sueltes.",
            nunito(11.5f, 700, c.tinta3, alto = 1.35f))
    }
}

/** Una casilla de «Por hora»: el valor y, debajo, qué es. */
@Composable
private fun CasillaPorHora(valor: String, rotuloTexto: String, modifier: Modifier = Modifier) {
    val c = ro
    Column(modifier.background(c.superficieAlta, redondo(12f)).padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Texto(valor, fredoka(16f, c.tinta, cifras = true), lineas = 1)
        Texto(rotuloTexto, nunito(11f, 700, c.tinta3), lineas = 1)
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
                    TarjetaDeMapa(i, f.nombre, cuantosCaen(f.porHora), fr, f.riesgo, nav.objetoAbierto == i,
                        alAbrir = { nav.objetoAbierto = if (nav.objetoAbierto == i) -1 else i },
                        abajo = { Texto("Lo sueltan: " + f.loSueltan, nunito(12f, 700, c.tinta3), Modifier.weight(1f, fill = false)) }) {
                        BotonOro("Cazar aquí", Modifier.fillMaxWidth(), alto = 46f, radio = 12f, tam = 14f) {
                            nav.aviso.mostrar(control.cazarObjeto(p?.clave, obj, f))
                        }
                        Texto("Se quedan ahí, ignorando a los que no lo sueltan, hasta que elijas otro mapa o lo sueltes.",
                            nunito(11.5f, 700, c.tinta3, alto = 1.35f))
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
