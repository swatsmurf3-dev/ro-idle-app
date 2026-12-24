package roidle.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
 * Mapas (v1.265): para quién se calcula (el grupo, o el elegido si cazan cada uno por su lado), dónde cazan ahora y por qué, y dónde
 * conviene cazar por EXP, zeny, materiales o un objeto: una lista con la posición, el valor por hora, el riesgo (medido donde cazan) y,
 * al tocar un mapa, lo que rinde, la EXP de cada uno, cada monstruo, el riesgo explicado, «Ir a cazar aquí» y «Fijar aquí».
 */
@Composable
fun PantallaMapas(v: VistaApp, p: VistaPersonaje?, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val ahora = control.ahoraMapa(p?.clave)
    val ranking = if (nav.meta == MetaMapa.OBJETO) null else control.mapas(p?.clave, nav.meta)
    // En «Buscar» no hay lista de mapas: vale lo último que se supo (para el grupo o cada uno). En [EstadoNav] (v1.336): antes se olvidaba
    // al salir de la pestaña, y al volver ya en «Buscar» no había chips para elegir para quién.
    ranking?.takeIf { it.paraQuien.isNotBlank() }?.let { if (nav.paraElGrupo != it.grupo) nav.paraElGrupo = it.grupo }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            TituloDePestana("Mapas")
            ranking?.paraQuien?.takeIf { it.isNotBlank() }?.let { q ->
                Row(Modifier.padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icono(if (ranking.grupo) "users" else "user", c.tinta3, 14f)
                    Texto(q, letra(13f, 500, c.tinta2), Modifier.weight(1f), lineas = 2)
                }
            }
        }
        // Cada uno por su lado: para quién (antes era el retrato elegido arriba).
        if (!nav.paraElGrupo && v.personajes.size > 1) {
            Row(Modifier.sangrado(16.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                v.personajes.forEach { x ->
                    Chip(x.nombre, x.clave == p?.clave, relleno = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) {
                        nav.elegido = x.clave; nav.mapaAbierto = -1; nav.objetoAbierto = 0
                    }
                }
            }
        }
        if (ahora != null) TarjetaAhora(ahora, ranking, nav.meta, medidoAqui(v, p, ahora.conQuienes), p?.clave, control, nav)
        ControlSegmentado(listOf("EXP", "Zeny", "Materiales", "Buscar"), METAS.indexOf(nav.meta).coerceAtLeast(0)) {
            nav.meta = METAS[it]; nav.mapaAbierto = -1
        }
        if (ranking == null) Entrada("objeto", 300) { BuscadorDeObjetos(p, control, nav) }
        else RankingDeMapas(ranking, nav.meta, medidoAqui(v, p, ahora?.conQuienes), p, control, nav)
    }
}

/**
 * Lo medido donde cazan ahora (v1.265): las muertes del medidor del juego en lo que lleva la sesión, de todos los que cazan ahí («Medido
 * aquí: nadie murió en 50 min.»): los de [conQuienes] ([AhoraMapa.conQuienes]) o, sin ellos, [p]. v1.336: con el grupo eran las de todos los
 * personajes de la app, también las de quien juega por su cuenta en otro mapa o lleva otro grupo. Null si todavía no hay medidor.
 */
fun medidoAqui(v: VistaApp, p: VistaPersonaje?, conQuienes: List<String>?): String? {
    val de = (if (!conQuienes.isNullOrEmpty()) v.personajes.filter { it.clave in conQuienes } else listOfNotNull(p))
        .filter { it.conectado && it.combate?.medido == true && !v.pausados }
    if (de.isEmpty()) return null
    val min = de.maxOf { it.combate?.minutos ?: 0 }
    if (min <= 0) return null
    val muertes = de.sumOf { it.combate?.muertes ?: 0L }
    return "Medido aquí: " + when (muertes) { 0L -> "nadie murió"; 1L -> "1 muerte"; else -> "$muertes muertes" } + " en ${duracion(min)}."
}

// ── Ahora ───────────────────────────────────────────────────────────────────────────────────

/**
 * Arriba de todo: dónde cazan, por qué, cuánto rinde, si hay uno mejor, lo medido y qué hará el autopiloto (v1.269: de quien juega por su
 * cuenta, [clave], su mapa: lo elige la app para él).
 */
@Composable
private fun TarjetaAhora(a: AhoraMapa, m: VistaMapas?, meta: MetaMapa, medido: String?, clave: String?, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Tarjeta(relleno = PaddingValues(14.dp), espacio = 8f) {
        Row(Modifier.heightIn(min = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("AHORA", letra(12f, 700, c.tinta2, espacio = 0.08f), Modifier.weight(1f), lineas = 1)
            a.porQue.substringAfter("AHORA · ", "").takeIf { it.isNotBlank() }?.let { pq ->
                PildoraTexto(pq.lowercase().replaceFirstChar { it.uppercase() }.replace("historia", "Historia"),
                    if (a.fijado) c.oro else c.acentoTinta, fondo = if (a.fijado) c.oro.tinte else c.acentoFondo)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (a.fijado) Icono("map-pin", c.oro, 18f)
            Texto(a.nombre, cifra(20f, c.tinta, peso = 700), Modifier.weight(1f), lineas = 2)
            a.riesgo?.let { PildoraTexto(it.texto, colorDeRiesgo(it, c)) }
        }
        if (a.cifras.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                a.cifras.forEach { (v, u) -> Cifra(u, v, Modifier.weight(1f)) }
            }
            Texto(if (a.medido) "Medido en esta sesión." else "Calculado por la app (lo medido llega a los 10 min).", letra(12f, 500, c.tinta3), lineas = 2)
        }
        posicionEnElRanking(m, meta)?.let { (mejor, texto) ->
            LineaAhora(if (mejor) "check" else "arrow-up", if (mejor) c.verde else c.ambar, texto)
        }
        medido?.let { LineaAhora("shield", c.verde, it) }
        a.siguiente?.let { LineaAhora("bot", c.tinta3, it) }
        if (a.fijado) BotonSecundario(if (a.propio) "Soltar: que elija la app" else "Soltar: que elija el autopiloto", Modifier.fillMaxWidth(), alto = 42f,
            icono = "map-pin") {
            nav.aviso.mostrar(control.soltarMapa(clave))
        }
    }
}

/** Un icono y una frase (las líneas de «Ahora»). */
@Composable
private fun LineaAhora(icono: String, color: Color, texto: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icono(icono, color, 14f, Modifier.padding(top = 2.dp), trazo = 2.4f)
        Texto(texto, letra(12.5f, 500, ro.tinta2, alto = 1.35f), Modifier.weight(1f))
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

/** El valor de una fila sin la «z» del final y su unidad corta: «1,24 M» «EXP/h», «210 k» «z/h». */
private fun valorYUnidad(valor: String, meta: MetaMapa): Pair<String, String> = when (meta) {
    MetaMapa.EXP -> valor to "EXP/h"
    MetaMapa.ZENY -> valor.removeSuffix(" z") to "z/h"
    MetaMapa.MEJORA -> valor.removeSuffix(" z") to "z/h al NPC"
    MetaMapa.OBJETO -> valor to ""
}

@Composable
private fun RankingDeMapas(m: VistaMapas, meta: MetaMapa, medido: String?, p: VistaPersonaje?, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when {
            m.filas.isEmpty() && m.calculando -> Vacio("Calculando…")
            m.filas.isEmpty() -> Vacio(m.vacio ?: "Todavía no hay mapas para mostrar.")
            else -> {
                val tope = m.filas.maxOf { it.cifra }.takeIf { it > 0 } ?: 1.0
                val barra = when (meta) { MetaMapa.ZENY -> c.oro; MetaMapa.MEJORA -> c.verde; else -> c.acento }
                TarjetaLista {
                    m.filas.forEachIndexed { i, f ->
                        if (i > 0) Separador()
                        val (valor, unidad) = valorYUnidad(f.valor, meta)
                        FilaDeMapa(i, f.nombre, valor, unidad, (f.cifra / tope).toFloat(), barra, f.riesgo, nav.mapaAbierto == i,
                            etiqueta = when { f.fijado -> "Fijado" to c.oro; f.aqui -> "Aquí" to c.verde; else -> null },
                            linea2 = listOfNotNull(f.niveles, f.monstruos).joinToString(" · ").ifBlank { null },
                            linea3 = f.abates,
                            alAbrir = { nav.mapaAbierto = if (nav.mapaAbierto == i) -1 else i }) {
                            DetalleDeMapa(f, m, medido.takeIf { f.aqui }, p, control, nav)
                        }
                    }
                }
                if (m.calculando) Texto("Recalculando…", letra(12f, 500, c.tinta3), Modifier.padding(horizontal = 4.dp))
                Texto("Riesgo medido: lo que les pasó ahí de verdad. Calculado: lo que estima el motor del juego mientras nadie haya cazado ahí.",
                    letra(12f, 500, c.tinta3, alto = 1.4f), Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

/**
 * Una fila de la lista de mapas: la posición, el nombre (con «Aquí» o «Fijado»), sus niveles y monstruos, el riesgo, el valor por hora a
 * la derecha y la barra. Tocada, se abre con [detalle].
 */
@Composable
private fun FilaDeMapa(i: Int, nombre: String, valor: String, unidad: String, fraccion: Float, colorBarra: Color, riesgo: Riesgo, abierta: Boolean,
                       etiqueta: Pair<String, Color>?, linea2: String?, linea3: String?, alAbrir: () -> Unit, detalle: @Composable ColumnScope.() -> Unit) {
    val c = ro
    Column(Modifier.fillMaxWidth().filaTocable(if (abierta) c.superficieAlta.al(0.55f) else Color.Transparent, alAbrir)
        .padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Texto("${i + 1}", cifra(15f, if (i == 0) c.acento else c.tinta3, cifras = true), Modifier.width(18.dp).padding(top = 1.dp), lineas = 1)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Texto(nombre, letra(14.5f, 600, c.tinta, alto = 1.3f), Modifier.weight(1f, fill = false), lineas = 2)
                    etiqueta?.let { (t, col) -> PildoraTexto(t, col, tam = 11f, relleno = PaddingValues(horizontal = 7.dp, vertical = 2.dp)) }
                }
                linea2?.let { Texto(it, letra(12.5f, 500, c.tinta3), lineas = 1) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PildoraTexto(riesgo.texto, colorDeRiesgo(riesgo, c), tam = 11f, relleno = PaddingValues(horizontal = 8.dp, vertical = 3.dp))
                    linea3?.let { Texto(it, letra(12f, 500, c.tinta3), Modifier.weight(1f, fill = false), lineas = 1) }
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Texto(valor, cifra(16f, c.tinta, cifras = true), lineas = 1)
                if (unidad.isNotBlank()) Texto(unidad, letra(11.5f, 500, c.tinta3), lineas = 1)
            }
        }
        Barra(fraccion, Modifier.padding(start = 28.dp), alto = 4f, radio = 2f, color = colorBarra, carril = c.divisor, redondoRelleno = false)
        if (abierta) Entrada(nombre, 250) { Column(Modifier.padding(start = 28.dp, top = 4.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) { detalle() } }
    }
}

/** Lo que se ve al abrir un mapa: por hora, cada uno del grupo, los materiales, cada monstruo, el riesgo (y lo medido) y los botones. */
@Composable
private fun DetalleDeMapa(f: FilaMapa, m: VistaMapas, medido: String?, p: VistaPersonaje?, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val d = f.detalle
    if (d != null) {
        if (d.porHora.isNotEmpty()) {
            Texto("POR HORA", rotulo(c.tinta3), lineas = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { d.porHora.forEach { (v, r) -> CasillaPorHora(v, r, Modifier.weight(1f)) } }
        }
        d.zeny?.let { Texto(it, letra(12.5f, 500, c.tinta3, alto = 1.35f)) }
        if (d.cadaUno.isNotEmpty()) {
            Texto("EXP DE CADA UNO AQUÍ", rotulo(c.tinta3), Modifier.padding(top = 4.dp), lineas = 1)
            d.cadaUno.forEach { u ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Texto(u.nombre, letra(12.5f, 600, c.tinta2), Modifier.width(76.dp), lineas = 1)
                    Barra(u.fraccion, Modifier.weight(1f), alto = 5f, radio = 3f, color = c.acento, carril = c.divisor, redondoRelleno = false)
                    Texto(u.valor, cifra(13.5f, c.tinta, cifras = true), Modifier.width(54.dp), lineas = 1, alinear = TextAlign.End)
                }
            }
        }
        if (d.materiales.isNotEmpty()) {
            Texto("LOS MATERIALES", rotulo(c.tinta3), Modifier.padding(top = 4.dp), lineas = 1)
            d.materiales.forEach { (n, v) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto(n, letra(13f, 600, c.tinta), Modifier.weight(1f), lineas = 1)
                    Texto(v, letra(12.5f, 500, c.tinta2), lineas = 1)
                }
            }
        }
        if (d.monstruos.isNotEmpty()) {
            Texto(if (m.grupo) "LOS MONSTRUOS · CUÁNTOS MATA EL GRUPO" else "LOS MONSTRUOS · CÓMO ES LA PELEA", rotulo(c.tinta3),
                Modifier.padding(top = 4.dp), lineas = 1)
            d.monstruos.forEach { mo ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto(mo.nombre, letra(13f, 600, c.tinta), Modifier.widthIn(max = 140.dp), lineas = 1)
                    mo.nivel?.let { Texto("Nv $it", letra(12f, 500, c.tinta3), lineas = 1) }
                    Texto(mo.texto, letra(12f, 500, c.tinta2, alto = 1.3f), Modifier.weight(1f), lineas = 2, alinear = TextAlign.End)
                }
            }
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono(if (f.riesgo.ordinal <= Riesgo.POCIONES.ordinal) "shield" else "triangle-alert", colorDeRiesgo(f.riesgo, c), 15f, Modifier.padding(top = 2.dp))
            Texto(d.riesgo, letra(12.5f, 500, c.tinta2, alto = 1.35f), Modifier.weight(1f))
        }
    }
    medido?.let {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono("activity", c.verde, 15f, Modifier.padding(top = 2.dp))
            Texto(it, letra(12.5f, 500, c.tinta2, alto = 1.35f), Modifier.weight(1f))
        }
    }
    val ir = { nav.aviso.mostrar(control.irACazar(p?.clave, f)) }
    val fijar = { nav.aviso.mostrar(control.fijarMapa(p?.clave, f)) }
    when {
        // Fijado donde están: se suelta arriba, en «Ahora» (un solo botón).
        f.fijado && f.aqui -> Texto(if (m.propio) "Fijado: la app no le cambia el mapa. Se suelta arriba, en «Ahora»."
            else "Fijado: el autopiloto no los mueve de aquí. Se suelta arriba, en «Ahora».", letra(12.5f, 500, c.tinta3, alto = 1.35f))
        f.fijado -> BotonSecundario("Soltar el mapa", Modifier.fillMaxWidth().padding(top = 4.dp), alto = 44f, icono = "map-pin") {
            nav.aviso.mostrar(control.soltarMapa(p?.clave))
        }
        f.aqui && m.sePuedeFijar -> BotonSecundario("Fijar aquí", Modifier.fillMaxWidth().padding(top = 4.dp), alto = 44f, icono = "map-pin", alTocar = fijar)
        f.aqui -> Texto("Ya caza aquí.", letra(12.5f, 500, c.tinta3))
        m.sePuedeFijar -> Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonPrincipal("Ir a cazar aquí", Modifier.weight(1.6f), alto = 46f, radio = 12f, tam = 14f, alTocar = ir)
            BotonSecundario("Fijar aquí", Modifier.weight(1f), alto = 44f, icono = "map-pin", alTocar = fijar)
        }
        else -> BotonPrincipal("Ir a cazar aquí", Modifier.fillMaxWidth().padding(top = 4.dp), alto = 46f, radio = 12f, tam = 14f, alTocar = ir)
    }
    if (m.sePuedeFijar && !f.fijado) {
        Texto(when {
            // Quien juega por su cuenta (v1.269): su mapa lo elige la app para él.
            m.propio && f.aqui -> "«Fijar»: se queda aquí hasta que lo sueltes; mientras, la app no le cambia el mapa."
            m.propio -> "«Ir»: la app lo puede cambiar si encuentra uno mejor (no antes de media hora). «Fijar»: se queda aquí hasta que lo sueltes."
            f.aqui -> "«Fijar»: se quedan aquí hasta que lo sueltes; mientras, el autopiloto no los mueve."
            else -> "«Ir»: el autopiloto lo puede cambiar si encuentra uno mejor. «Fijar»: se quedan aquí hasta que lo sueltes."
        }, letra(12f, 500, c.tinta3, alto = 1.35f))
    }
}

/** Una casilla de «Por hora»: el valor y, debajo, qué es. */
@Composable
private fun CasillaPorHora(valor: String, rotuloTexto: String, modifier: Modifier = Modifier) {
    val c = ro
    Column(modifier.background(c.superficieAlta, redondo(12f)).padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Texto(valor, cifra(16f, c.tinta, cifras = true), lineas = 1)
        Texto(rotuloTexto, letra(11f, 500, c.tinta3), lineas = 1)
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
                    sugs.forEachIndexed { i, s ->
                        if (i > 0) Separador()
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { nav.objeto = s; nav.busqueda = ""; nav.objetoAbierto = 0 }
                            .padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Texto(s.nombre, letra(15f, 600, c.tinta), Modifier.weight(1f), lineas = 1)
                            PildoraTexto(s.tipo.texto, colorDeTipo(s.tipo, c))
                        }
                    }
                    if (sugs.isEmpty()) Texto("No encuentro ese objeto.", letra(14f, 500, c.tinta3), Modifier.padding(horizontal = 14.dp, vertical = 16.dp))
                }
            } else {
                val faltan = control.faltantes()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RotuloDeSeccion("Le falta a tu grupo")
                    if (faltan.isEmpty()) Vacio("A tu grupo no le falta nada por ahora.")
                    else TarjetaLista(radio = 16f) {
                        faltan.forEachIndexed { i, f ->
                            if (i > 0) Separador()
                            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp)
                                .filaTocable { nav.objeto = ObjetoBuscable(f.id, f.nombre, f.tipo); nav.busqueda = ""; nav.objetoAbierto = 0 }
                                .padding(start = 14.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Texto(f.nombre, letra(15f, 600, c.tinta), lineas = 1)
                                    Texto(f.para, letra(12.5f, 500, c.tinta3), lineas = 2)
                                }
                                PildoraTexto(f.tipo.texto, colorDeTipo(f.tipo, c))
                                Icono("chevron-right", c.tinta3, 15f, trazo = 2.4f)
                            }
                        }
                    }
                }
            }
        }
        return
    }
    val v = control.objeto(obj.id, p?.clave)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // El objeto que busca, con el botón para quitarlo.
        Row(Modifier.fillMaxWidth().background(c.superficie, redondo(16f)).marco(c.acento.al(0.5f), redondo(16f))
            .padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Texto("BUSCANDO", letra(12f, 700, c.enlace, espacio = 0.08f), lineas = 1)
                Texto(obj.nombre, cifra(20f, c.tinta, peso = 700), lineas = 2)
            }
            PildoraTexto(obj.tipo.texto, colorDeTipo(obj.tipo, c))
            BotonIcono("x", borde = c.bordeFuerte, color = c.tinta, tam = 18f, descripcion = "Quitar") { nav.objeto = null; nav.busqueda = "" }
        }
        if (v.paraQuien.isNotBlank()) {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Texto(v.paraQuien, letra(12.5f, 500, c.tinta2), Modifier.weight(1f), lineas = 2)
                Texto("Cuántos caen", letra(12.5f, 500, c.tinta3), lineas = 1)
            }
        }
        when {
            v.filas.isEmpty() && v.calculando -> Vacio("Calculando…")
            v.filas.isEmpty() -> Vacio("No cae en los mapas que ya abriste.")
            else -> {
                val tope = v.filas.maxOf { it.porHora }.takeIf { it > 0 } ?: 1.0
                TarjetaLista {
                    v.filas.forEachIndexed { i, f ->
                        if (i > 0) Separador()
                        val fr = max(4, (f.porHora / tope * 100).roundToInt()) / 100f
                        FilaDeMapa(i, f.nombre, cuantosCaen(f.porHora), "", fr, c.acento, f.riesgo, nav.objetoAbierto == i, etiqueta = null,
                            linea2 = "Lo sueltan: " + f.loSueltan, linea3 = null,
                            alAbrir = { nav.objetoAbierto = if (nav.objetoAbierto == i) -1 else i }) {
                            BotonPrincipal("Cazar aquí", Modifier.fillMaxWidth(), alto = 46f, radio = 12f, tam = 14f) {
                                nav.aviso.mostrar(control.cazarObjeto(p?.clave, obj, f))
                            }
                            Texto("Se quedan ahí, ignorando a los que no lo sueltan, hasta que elijas otro mapa o lo sueltes.",
                                letra(12f, 500, c.tinta3, alto = 1.35f))
                        }
                    }
                }
            }
        }
        if (!v.cerrados.isNullOrBlank()) {
            Texto("También cae en mapas que aún no abres: ${v.cerrados}.", letra(12.5f, 500, c.tinta3, alto = 1.4f),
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
        CampoDeTexto(texto, "Busca un objeto o una carta", Modifier.weight(1f), letra(15f, 500, c.tinta), alCambiar = alCambiar)
    }
}

/** Un campo de texto sin adornos: el texto con [estilo] y, vacío, la [pista] en #8A8CA3. */
@Composable
fun CampoDeTexto(texto: String, pista: String, modifier: Modifier = Modifier, estilo: androidx.compose.ui.text.TextStyle = letra(15f, 500, ro.tinta),
                 secreto: Boolean = false, teclado: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), alListo: (() -> Unit)? = null,
                 alCambiar: (String) -> Unit) {
    val c = ro
    // [alListo] (v1.301): lo que hace la tecla «Listo» del teclado (el nombre de un grupo se guarda con ella); sin él, solo cierra el teclado.
    val acciones = if (alListo != null) androidx.compose.foundation.text.KeyboardActions(onDone = { alListo() }) else androidx.compose.foundation.text.KeyboardActions.Default
    BasicTextField(texto, alCambiar, modifier, textStyle = estilo, singleLine = true, cursorBrush = SolidColor(c.acento), keyboardOptions = teclado,
        keyboardActions = acciones,
        visualTransformation = if (secreto) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        decorationBox = { campo ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (texto.isEmpty()) Texto(pista, estilo.copy(color = c.tinta3), lineas = 1)
                campo()
            }
        })
}
