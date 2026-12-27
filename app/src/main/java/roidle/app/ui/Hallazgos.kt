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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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

// ── Ordenados (v1.387) ──
// Angel: «trata de hacerlo organizado, si no solo se llenará y no se mirará bien». Con cuatro cazando todo el día caen cientos, casi todos para la tienda.

/** Lo mismo que cayó varias veces en un día, en una sola fila: [todos], del más nuevo al más viejo. De uno solo, menos lo que va a la tienda, que es de todos. */
@Immutable class FilaDeHallazgos(val todos: List<HallazgoVista>) {
    /** El que se muestra: el que lleva puesto, el que le sirve o, si no, el último. */
    val uno: HallazgoVista = todos.firstOrNull { it.destino == DestinoHallazgo.PUESTO } ?: todos.firstOrNull { it.destino == DestinoHallazgo.LE_SIRVE } ?: todos.first()
    val cantidad: Int = todos.sumOf { it.cantidad }
    val clave: String get() = "${uno.dia}|${uno.quien}|${uno.nombre}"
    /** «Broquel [1] ×12». */
    val nombre: String get() = uno.nombre + (if (cantidad > 1) " ×$cantidad" else "")
}

/** Los [hs] de lo mismo, en una fila cada uno (y del mismo, si importa [porQuien]); la que tiene lo más nuevo, primero. */
fun juntarHallazgos(hs: List<HallazgoVista>, porQuien: Boolean = true): List<FilaDeHallazgos> =
    hs.groupBy { (if (porQuien) it.quien else "") to it.nombre }.values.map { FilaDeHallazgos(it) }

/** Los hallazgos de un día: [utiles], lo que les sirve (con lo que buscabas y lo que trae runa Legendaria); aparte, lo que [guardan] por otra razón y lo que va a la tienda. */
@Immutable class DiaDeHallazgos(val dia: String, hs: List<HallazgoVista>) {
    val cuantos: Int = hs.size
    val utiles: List<FilaDeHallazgos> = juntarHallazgos(hs.filter { it.destacado })
    val guardan: List<FilaDeHallazgos> = juntarHallazgos(hs.filter { !it.destacado && it.destino != DestinoHallazgo.VENDE })
    val venden: List<FilaDeHallazgos> = juntarHallazgos(hs.filter { !it.destacado && it.destino == DestinoHallazgo.VENDE }, porQuien = false)
}

/** Los [hs] (del más nuevo al más viejo) por día. */
fun hallazgosPorDia(hs: List<HallazgoVista>): List<DiaDeHallazgos> = hs.groupBy { it.dia }.map { (dia, l) -> DiaDeHallazgos(dia, l) }

/** Qué hay en [filas], en un renglón: «Broquel [1] ×9, Mandoble [2] ×4 y 12 más» (los objetos, sin decir de quién). */
fun hallazgosEnUnRenglon(filas: List<FilaDeHallazgos>): String {
    val objetos = filas.groupBy { it.uno.nombre }.map { (nombre, l) -> l.sumOf { it.cantidad }.let { if (it > 1) "$nombre ×$it" else nombre } }
    return objetos.take(EN_UN_RENGLON).joinToString(", ") + (if (objetos.size > EN_UN_RENGLON) " y ${objetos.size - EN_UN_RENGLON} más" else "")
}
private const val EN_UN_RENGLON = 2

/**
 * Lo que le sirve a uno: qué es (el icono de su tipo, con el borde de su color y un punto si es nuevo), su nombre y cuántos, qué se hizo con él (la
 * píldora: «Le sirve», «Lo lleva puesto»…), quién lo recogió, a qué hora el último y dónde, por qué, y sus runas, cada una con el color de su rareza.
 * Si cayó más de una vez ese día, al tocarla ([abierta]) salen todos, cada uno con su hora y sus runas. [conQuien]: con el nombre de quien lo
 * recogió (sin él cuando la lista ya es de uno solo).
 */
@Composable
private fun FilaUtil(f: FilaDeHallazgos, conQuien: Boolean, nuevo: Boolean, abierta: Boolean, alTocar: () -> Unit) {
    val c = ro
    val h = f.uno
    val color = colorDeHallazgo(h, c)
    val varios = f.todos.size > 1
    Column((if (varios) Modifier.filaTocable(alTocar = alTocar) else Modifier).fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.padding(top = 1.dp)) { IconoDeHallazgo(h, color, 32f, nuevo) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto(conCantidad(h.nombre, f.cantidad, c), letra(14.5f, 600, c.tinta, alto = 1.3f), Modifier.weight(1f).padding(top = 1.dp), lineas = 2)
                    PildoraTexto(h.destino.texto, color)
                }
                Texto(deQuien(f, conQuien, c.tintaSuave, f.todos.first().mapa), letra(12.5f, 500, c.tinta3), lineas = 1)
                // Por qué (de lo raro, también cada cuántos cae) y sus runas, en el mismo renglón si caben.
                val nota = listOfNotNull(h.nota.takeIf { it.isNotBlank() }, h.raro?.let { "cae $it" }).joinToString(" · ")
                RunasDeHallazgo(if (abierta) emptyList() else h.runas, nota, color)
                if (varios) Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Texto(if (abierta) "Ver menos" else "Ver las ${f.todos.size} veces", letra(12.5f, 600, c.enlace), lineas = 1)
                    Icono(if (abierta) "chevron-up" else "chevron-down", c.enlace, 14f)
                }
            }
        }
        if (abierta && varios) Column(Modifier.padding(start = 42.dp, top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            f.todos.take(FILAS_A_LA_VEZ).forEach { x ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto(x.hora + (if (x.cantidad > 1) " ×${x.cantidad}" else ""), letra(12.5f, 600, c.tinta2, cifras = true), lineas = 1)
                    Box(Modifier.weight(1f)) { if (x.runas.isEmpty()) Texto("Sin runas", letra(12.5f, 500, c.tinta3), lineas = 1) else RunasDeHallazgo(x.runas) }
                    if (x.destino == DestinoHallazgo.PUESTO) Texto(x.destino.texto, letra(12f, 600, c.verde), lineas = 1)
                }
            }
            (f.todos.size - FILAS_A_LA_VEZ).takeIf { it > 0 }?.let { Texto("Y $it más.", letra(12.5f, 500, c.tinta3)) }
        }
    }
}

/** Uno de los que guardan o venden, en dos renglones: qué es y cuántos; quién o quiénes, a qué hora el último y por qué lo guarda (o dónde cayó). */
@Composable
private fun FilaBreve(f: FilaDeHallazgos, conQuien: Boolean) {
    val c = ro
    val h = f.uno
    val donde = f.todos.map { it.mapa }.distinct().singleOrNull()
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { Icono(h.tipo.icono, c.tinta3, 16f) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(conCantidad(h.nombre, f.cantidad, c), letra(13.5f, 600, c.tinta2), lineas = 1)
            Texto(deQuien(f, conQuien, c.tinta2, h.nota.takeIf { it.isNotBlank() && h.destino != DestinoHallazgo.VENDE } ?: donde), letra(12.5f, 500, c.tinta3), lineas = 1)
        }
    }
}

/** «Broquel [1] ×12», con la cantidad más suave. */
private fun conCantidad(nombre: String, cantidad: Int, c: EsquemaRo) = buildAnnotatedString {
    append(nombre)
    if (cantidad > 1) withStyle(SpanStyle(color = c.tinta3, fontWeight = FontWeight.Medium)) { append(" ×$cantidad") }
}

/** «Arkan · 21:44 · Bosque de Payon»: de quién o quiénes (si hace falta), a qué hora cayó el último y [mas] (dónde o por qué). */
private fun deQuien(f: FilaDeHallazgos, conQuien: Boolean, color: Color, mas: String?) = buildAnnotatedString {
    if (conQuien) { withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold)) { append(f.todos.map { it.quien }.distinct().sorted().joinToString(", ")) }; append(" · ") }
    append(listOfNotNull(f.todos.first().hora, mas).joinToString(" · "))
}

/** Las [runas], cada una con el color de su rareza; delante, la [nota] (en [color]). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RunasDeHallazgo(runas: List<RunaVista>, nota: String = "", color: Color = ro.tinta2) {
    val c = ro
    if (runas.isEmpty() && nota.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (nota.isNotEmpty()) Texto(nota, letra(12.5f, 500, color, alto = 1.35f), Modifier.align(Alignment.CenterVertically), lineas = 2)
        runas.forEach { r -> PildoraTexto(r.texto, colorDeRuna(r.rareza, c), Modifier.align(Alignment.CenterVertically), tam = 11f, relleno = PaddingValues(horizontal = 7.dp, vertical = 3.dp)) }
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
private fun FilaCortaDeHallazgo(f: FilaDeHallazgos, conQuien: Boolean, alTocar: () -> Unit) {
    val c = ro
    val h = f.uno
    val color = colorDeHallazgo(h, c)
    Row(Modifier.fillMaxWidth().filaTocable(alTocar = alTocar).heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconoDeHallazgo(h, color, 28f, h.nuevo)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(conCantidad(h.nombre, f.cantidad, c), letra(14f, 600, c.tinta), lineas = 1)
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

/** Hace falta decir de quién es cada uno: hay más de un personaje, o alguno es de quien ahora no está (su teléfono no contesta, o cambiaste de cuentas). */
private fun VistaApp.conQuien(): Boolean = todos.size > 1 || hallazgos.any { h -> todos.none { it.nombre == h.quien } }

/** Cuántos útiles de un día se ven sin tocar «Ver más» (los más nuevos). */
const val UTILES_A_LA_VISTA = 6
/** Cuántas filas salen de una vez al abrir algo de Actividad › Hallazgos (las más nuevas). */
private const val FILAS_A_LA_VEZ = 60

/**
 * Lo que recogieron [ps] (solo [quien], si se eligió uno) en la última hora (v1.387; Angel: «después de un tiempo deja de refrescarse»): hay mapas donde no cae nada
 * para la lista en horas, y con esto se ve que está al día. Vacío si no recogieron nada.
 */
fun ultimaHoraEnPalabras(ps: List<VistaPersonaje>, quien: String?): String {
    val de = ps.filter { quien == null || it.nombre == quien }.mapNotNull { it.ultimaHora }
    val objetos = de.sumOf { it.objetos }; val hallazgos = de.sumOf { it.hallazgos }
    if (objetos == 0) return ""
    return "Última hora: ${if (objetos == 1) "1 objeto recogido" else "${miles(objetos.toLong())} objetos recogidos"}, ${if (hallazgos == 0) "ninguno" else miles(hallazgos.toLong())} para esta lista."
}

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
    val conQuien = v.conQuien()
    TarjetaLista(borde = if (nuevos.isNotEmpty()) c.verde.al(0.4f) else c.borde) {
        Row(Modifier.fillMaxWidth().filaTocable { nav.verHallazgos() }.heightIn(min = 42.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono("star", color, 16f)
            Texto(when (nuevos.size) { 0 -> "HALLAZGOS DE HOY"; 1 -> "HALLAZGOS · 1 NUEVO"; else -> "HALLAZGOS · ${nuevos.size} NUEVOS" },
                letra(12f, 700, color, espacio = 0.08f), Modifier.weight(1f), lineas = 1)
            Texto("Ver todos", letra(13f, 600, c.enlace), lineas = 1)
        }
        if (nuevos.isNotEmpty()) {
            // Lo mismo de uno, en una sola fila (v1.387).
            val filas = juntarHallazgos(nuevos).take(HALLAZGOS_EN_INICIO)
            filas.forEach { f ->
                Separador()
                FilaCortaDeHallazgo(f, conQuien) { nav.verHallazgos() }
            }
            (nuevos.size - filas.sumOf { it.todos.size }).takeIf { it > 0 }?.let {
                Separador()
                Texto(if (it == 1) "Y 1 más sin ver." else "Y $it más sin ver.", letra(12.5f, 500, c.tinta2),
                    Modifier.fillMaxWidth().filaTocable { nav.verHallazgos() }.padding(horizontal = 14.dp, vertical = 9.dp))
            }
        } else {
            // Ya los viste: lo de hoy en un renglón (los útiles por su nombre; lo demás, cuántos).
            val utiles = juntarHallazgos(deHoy.filter { it.destacado }).take(HALLAZGOS_EN_INICIO)
            val texto = if (utiles.isEmpty()) cuentaDeHallazgos(deHoy) + ". Nada que les sirva todavía."
            else utiles.joinToString(" · ") { if (conQuien) "${it.nombre} (${it.uno.quien})" else it.nombre } +
                ((deHoy.size - utiles.sumOf { it.todos.size }).takeIf { it > 0 }?.let { " y $it más" } ?: "") + "."
            Texto(texto, letra(12.5f, 500, c.tinta2, alto = 1.35f),
                Modifier.fillMaxWidth().filaTocable { nav.verHallazgos() }.padding(start = 14.dp, end = 14.dp, bottom = 11.dp), lineas = 2)
        }
    }
}

/**
 * Actividad › Hallazgos (v1.369): todo lo que cayó que vale la pena, de todos o de [quien], con sus filtros (cada uno con cuántos hay). Desde la v1.387,
 * ordenado: un día por tarjeta, con el último abierto (y los que traen algo útil que no viste) y los demás en un renglón; en cada día, primero lo que
 * les sirve (los [UTILES_A_LA_VISTA] últimos, con «Ver más») y, cerrado en un renglón, lo que guardan y lo que va a la tienda. Al abrir la pantalla se
 * dan por vistos; los que no habías visto siguen con su punto mientras la miras.
 */
@Composable
fun HallazgosDeActividad(v: VistaApp, control: ControlUi, nav: EstadoNav, quien: String?) {
    val c = ro
    var marcados by remember { mutableStateOf(emptySet<String>()) }
    // Lo que abriste o cerraste, por su clave: sigue así aunque caiga algo más.
    val tocados = remember { mutableStateMapOf<String, Boolean>() }
    val sinVer = v.hallazgos.filter { it.nuevo }.map { it.clave }
    LaunchedEffect(sinVer) {
        if (sinVer.isNotEmpty()) { marcados = marcados + sinVer; control.hallazgosVistos() }
    }
    val deUno = remember(v.hallazgos, quien) { v.hallazgos.filter { quien == null || it.quien == quien } }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.sangrado(16.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FILTROS_DE_HALLAZGOS.forEachIndexed { i, t ->
                val n = deUno.count { pasaFiltroDeHallazgos(i, it) }
                Chip(if (n > 0) "$t · $n" else t, nav.filtroHallazgos == i, relleno = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) { nav.filtroHallazgos = i }
            }
        }
        ultimaHoraEnPalabras(v.todos, quien).takeIf { it.isNotEmpty() }?.let { Texto(it, letra(12.5f, 500, c.tinta2, alto = 1.4f), Modifier.padding(horizontal = 4.dp)) }
        val dias = remember(deUno, nav.filtroHallazgos) { hallazgosPorDia(deUno.filter { pasaFiltroDeHallazgos(nav.filtroHallazgos, it) }) }
        val conQuien = quien == null && v.conQuien()
        Entrada(Pair(quien, nav.filtroHallazgos), 300) {
            if (dias.isEmpty()) {
                Vacio(when {
                    v.hallazgos.isEmpty() -> "Todavía no cayó nada que anotar."
                    quien != null -> "Nada de $quien con este filtro."
                    else -> "Nada con este filtro."
                })
            } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                dias.forEachIndexed { i, d ->
                    fun sinVer(f: FilaDeHallazgos) = f.todos.any { it.nuevo || it.clave in marcados }
                    fun abierto(que: String) = tocados["${d.dia}|$que"] ?: (que == DIA && (i == 0 || d.utiles.any(::sinVer)))
                    fun tocar(que: String) { tocados["${d.dia}|$que"] = !abierto(que) }
                    TarjetaLista {
                        EncabezadoDeDia(d, conQuien, abierto(DIA)) { tocar(DIA) }
                        if (abierto(DIA)) {
                            d.utiles.take(if (abierto(MAS)) d.utiles.size else UTILES_A_LA_VISTA).forEach { f ->
                                Separador()
                                FilaUtil(f, conQuien, sinVer(f), abierto(f.clave)) { tocar(f.clave) }
                            }
                            (d.utiles.size - UTILES_A_LA_VISTA).takeIf { it > 0 }?.let { VerMas(it, abierto(MAS)) { tocar(MAS) } }
                            Aparte("backpack", if (conQuien) "Lo guardan" else "Lo guarda", d.guardan, conQuien, abierto(GUARDAN)) { tocar(GUARDAN) }
                            Aparte("store", "A la tienda", d.venden, conQuien, abierto(VENDEN)) { tocar(VENDEN) }
                        }
                    }
                }
            }
        }
        Texto("Aquí queda cada pieza de equipo, cada carta y cada objeto raro que recogen. Primero, lo útil: lo que le sirve a quien lo recogió, lo que buscabas y las " +
            "piezas con runa Legendaria.", letra(12.5f, 500, c.tinta3, alto = 1.4f), Modifier.padding(horizontal = 4.dp))
    }
}
/** Lo que se abre y se cierra de un día (además de cada fila, por su clave). */
private const val DIA = "dia"
private const val MAS = "mas"
private const val GUARDAN = "guardan"
private const val VENDEN = "venden"

/** El encabezado de un día: cuál, cuántos cayeron y, cerrado, lo que les sirvió. Al tocarlo se abre o se cierra. */
@Composable
private fun EncabezadoDeDia(d: DiaDeHallazgos, conQuien: Boolean, abierto: Boolean, alTocar: () -> Unit) {
    val c = ro
    Row(Modifier.fillMaxWidth().filaTocable(alTocar = alTocar).heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Texto("${d.dia} · ${d.cuantos}", letra(15f, 700, c.tinta), lineas = 1)
            // Cerrado, lo que les sirvió; abierto sin nada útil, que no lo hubo (si no, solo se ve lo de la tienda, cerrado).
            if (d.utiles.isEmpty()) Texto(if (conQuien) "Nada que les sirva." else "Nada que le sirva.", letra(12.5f, 500, c.tinta3), lineas = 1)
            else if (!abierto) Texto(hallazgosEnUnRenglon(d.utiles), letra(12.5f, 500, c.verde), lineas = 1)
        }
        Icono(if (abierto) "chevron-up" else "chevron-down", c.tinta3, 16f, descripcion = if (abierto) "Cerrar" else "Abrir")
    }
}

/** «Ver 14 más»: los útiles de un día que no caben a la vista. */
@Composable
private fun VerMas(cuantos: Int, abierto: Boolean, alTocar: () -> Unit) {
    val c = ro
    Separador()
    Row(Modifier.fillMaxWidth().filaTocable(alTocar = alTocar).heightIn(min = 44.dp).padding(start = 54.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Texto(if (abierto) "Ver menos" else "Ver $cuantos más", letra(13f, 600, c.enlace), Modifier.weight(1f), lineas = 1)
        Icono(if (abierto) "chevron-up" else "chevron-down", c.enlace, 16f)
    }
}

/** Lo que guardan o lo que va a la tienda, aparte de lo útil: cerrado, un renglón con cuántos y cuáles; al tocarlo, uno por uno. */
@Composable
private fun Aparte(icono: String, titulo: String, filas: List<FilaDeHallazgos>, conQuien: Boolean, abierto: Boolean, alTocar: () -> Unit) {
    if (filas.isEmpty()) return
    val c = ro
    Separador()
    Row(Modifier.fillMaxWidth().filaTocable(alTocar = alTocar).heightIn(min = 48.dp).padding(start = 12.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { Icono(icono, c.tinta2, 18f) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto("$titulo · ${filas.sumOf { it.todos.size }}", letra(13.5f, 600, c.tinta2), lineas = 1)
            if (!abierto) Texto(hallazgosEnUnRenglon(filas), letra(12.5f, 500, c.tinta3), lineas = 1)
        }
        Icono(if (abierto) "chevron-up" else "chevron-down", c.tinta3, 16f, descripcion = if (abierto) "Cerrar" else "Abrir")
    }
    if (abierto) {
        filas.take(FILAS_A_LA_VEZ).forEach { f -> Separador(); FilaBreve(f, conQuien) }
        (filas.size - FILAS_A_LA_VEZ).takeIf { it > 0 }?.let { Texto("Y $it más.", letra(12.5f, 500, c.tinta3), Modifier.padding(start = 54.dp, top = 4.dp, bottom = 10.dp)) }
    }
}
