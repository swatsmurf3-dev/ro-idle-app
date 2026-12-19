package roidle.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.abs

/** Desde cuántos niveles detrás del más alto del grupo se avisa (v1.265; Angel: «ya me sacan 20 niveles o más»). */
const val NIVELES_ATRAS = 10

/**
 * Con quiénes se mide cuántos niveles va atrás cada uno (v1.287): los que juegan con el grupo. El que juega por su cuenta no está en el grupo
 * del juego ni en su reparto: antes, con uno por su cuenta en 56 y la principal en 44, la que solo apoya en 38 salía «18 atrás» (eran 6). Sin
 * grupo con quién medirse (todos por su cuenta, o todos menos uno), todos.
 */
fun losQueSeComparan(ps: List<VistaPersonaje>): List<VistaPersonaje> =
    ps.filter { it.porSuCuenta?.independiente != true }.takeIf { it.size > 1 } ?: ps

/** El nivel contra el que [p] va atrás (v1.287): el más alto de [losQueSeComparan]; el que juega por su cuenta, contra todos. */
fun nivelDeReferencia(ps: List<VistaPersonaje>, p: VistaPersonaje): Int? =
    (if (p.porSuCuenta?.independiente == true) ps else losQueSeComparan(ps).takeIf { l -> l.any { it.clave == p.clave } } ?: ps)
        .mapNotNull { it.nivelBase }.maxOrNull()

/**
 * Grupo (v1.265, «Tablero»; la de inicio): todos a la vez, sin entrar a cada uno. Arriba, lo que necesita tu atención (un aviso, algo que el
 * autopiloto quiere hacer, misiones listas, alguien que se quedó atrás), cada cosa con su botón; después, el tablero: una fila por
 * personaje con lo de la lente elegida (estado, misiones, daño, niveles o equipo); lo que caza el grupo ahora con lo sumado del grupo, y lo
 * último que pasó. Antes había que entrar a Misiones, a Combate y a la ficha de cada uno para ver lo mismo.
 */
@Composable
fun PantallaGrupo(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CabeceraDeGrupo(v, control, nav)
        if (v.pausados) BandaPausa(v.personajes.size) { nav.aviso.mostrar(control.pausarTodo(false)) }
        TarjetaAtencion(v, control, nav)
        // Las 5 lentes a la vista (con fichas que se deslizaban, «Equipo» quedaba cortado al borde).
        ControlSegmentado(Lente.entries.map { it.texto }, nav.lente.ordinal, tam = 13f) { nav.lente = Lente.entries[it] }
        Entrada(nav.lente, 300) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (nav.lente == Lente.MISIONES) TableroDeMisiones(v, nav) else Tablero(v, nav)
                Texto(pieDeLente(nav.lente, v), letra(12f, 500, c.tinta3, alto = 1.4f), Modifier.padding(horizontal = 2.dp))
            }
        }
        TarjetaAhora(v)
        LoUltimo(v, nav)
    }
}

// ── Cabecera ─────────────────────────────────────────────────────────────────────────────────

/**
 * El nombre del grupo (v1.282: el que elegiste en Ajustes › Tu grupo, jugando juntos; si no, el perfil en uso; tocarlo abre Ajustes, donde se
 * cambia), cómo están y «Pausar».
 */
@Composable
private fun CabeceraDeGrupo(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Todo el ancho que deja «Pausar» (con un Spacer de peso al lado, el nombre se cortaba a la mitad: «Gremio …»).
            Row(Modifier.weight(1f).heightIn(min = 44.dp).clickable(remember { MutableInteractionSource() }, null) { nav.ir(Pestana.AJUSTES) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Texto(tituloDelGrupo(v), cifra(21f, c.tinta, peso = 700), Modifier.weight(1f, fill = false), lineas = 1)
                Icono("chevron-down", c.tinta2, 18f, trazo = 2.2f)
            }
            Row(Modifier.heightIn(min = 40.dp).presionable { nav.aviso.mostrar(control.pausarTodo(!v.pausados)) }.background(c.superficie, Pildora)
                .marco(c.borde, Pildora).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icono(if (v.pausados) "play" else "pause", if (v.pausados) c.verde else c.tinta2, 15f, trazo = 2.4f)
                Texto(if (v.pausados) "Reanudar" else "Pausar", letra(13.5f, 600, c.tinta), lineas = 1)
            }
        }
        Texto(resumenDelGrupo(v), letra(12.5f, 500, c.tinta2), lineas = 1)
    }
}

/** El título de Grupo: el nombre que elegiste para el grupo (jugando juntos; v1.282), el perfil en uso o «Tu grupo». */
fun tituloDelGrupo(v: VistaApp): String =
    v.juego?.takeIf { it.elegido == 0 }?.grupo?.nombre?.takeIf { it.isNotBlank() } ?: v.perfiles.firstOrNull { it.enUso }?.nombre ?: "Tu grupo"

/**
 * «4 cuentas · 3 cazando · 1 detenido» (o «en pausa»); con «Cada uno por su cuenta», «cada uno por su cuenta» y, juntos, cuántos van
 * por su cuenta (v1.270).
 */
fun resumenDelGrupo(v: VistaApp): String {
    val n = v.personajes.size
    val cuentas = if (n == 1) "1 cuenta" else "$n cuentas"
    if (v.pausados) return "$cuentas · en pausa"
    val solos = v.personajes.count { it.conectado && it.porSuCuenta?.independiente == true }
    val partes = listOfNotNull(
        when {
            v.juego?.elegido == 1 && n > 1 -> "cada uno por su cuenta"
            solos > 0 -> "$solos por su cuenta"
            else -> null
        },
        v.personajes.count { it.conectado && it.estado == EstadoPj.CAZANDO }.takeIf { it > 0 }?.let { "$it cazando" },
        v.personajes.count { it.conectado && it.estado == EstadoPj.APOYANDO }.takeIf { it > 0 }?.let { "$it apoyando" },
        v.personajes.count { it.conectado && it.estado == EstadoPj.DETENIDO }.takeIf { it > 0 }?.let { if (it == 1) "1 detenido" else "$it detenidos" },
        v.personajes.count { !it.conectado }.takeIf { it > 0 }?.let { "$it sin conectar" },
    )
    return (listOf(cuentas) + partes).joinToString(" · ")
}

// ── Necesita tu atención ─────────────────────────────────────────────────────────────────────

enum class TipoAtencion { AVISO, PROPUESTA, MISIONES, NIVEL }

/**
 * Algo que espera tu atención en Grupo (v1.265): el aviso de uno, lo que el autopiloto quiere hacer, las misiones listas para entregar o
 * alguien que se quedó [NIVELES_ATRAS] niveles atrás. [id]: lo identifica (para no volver a mostrar lo que ya miraste).
 */
@Immutable data class Atencion(
    val id: String, val tipo: TipoAtencion, val titulo: String, val texto: String?, val boton: String, val inicial: String,
    val clave: String? = null, val grave: Boolean = false,
)

/** Lo de «Necesita tu atención», en orden: los detenidos, los demás avisos, lo que propone el autopiloto, las misiones listas y los niveles. */
fun cosasDeAtencion(v: VistaApp, vistos: Set<String> = emptySet()): List<Atencion> {
    val l = mutableListOf<Atencion>()
    if (!v.pausados) {
        v.personajes.filter { it.aviso != null }.sortedBy { if (it.estado == EstadoPj.DETENIDO) 0 else 1 }.forEach { p ->
            val a = p.aviso!!
            l += Atencion("aviso:${p.clave}", TipoAtencion.AVISO, p.nombre, sinNombreDelante(a.texto, p.nombre), a.boton ?: "Ver",
                inicialDe(p.nombre), p.clave, grave = p.estado == EstadoPj.DETENIDO)
        }
    }
    v.botApp.propuestas.forEach { pr -> l += Atencion("propuesta:${pr.clave}", TipoAtencion.PROPUESTA, pr.titulo, pr.texto, "Hazlo", "", pr.clave) }
    val listas = v.personajes.flatMap { p -> p.misiones.filter { it.lista && it.entregable }.map { p to it } }
    if (listas.isNotEmpty()) {
        val n = listas.size
        val texto = listas.take(3).joinToString(" · ") { (p, m) -> "${p.nombre}: ${m.nombre}" } + if (n > 3) " · y ${n - 3} más" else ""
        l += Atencion("misiones", TipoAtencion.MISIONES, if (n == 1) "1 misión lista para entregar" else "$n misiones listas para entregar", texto,
            if (n == 1) "Entregar" else "Entregar las $n", n.toString())
    }
    // Solo los que juegan con el grupo (v1.287; sin grupo, todos): el que juega por su cuenta no cuenta para el reparto.
    val niveles = losQueSeComparan(v.personajes).mapNotNull { p -> p.nivelBase?.let { p to it } }
    val maximo = niveles.maxOfOrNull { it.second }
    if (maximo != null && niveles.size > 1) {
        // Los que van atrás, en una sola fila (v1.265: con 3 atrás eran 3 filas que decían lo mismo).
        val atras = niveles.filter { (_, nv) -> maximo - nv >= NIVELES_ATRAS }
        val id = "nivel:" + atras.joinToString(",") { (p, nv) -> "${p.clave}:$nv" } + ":$maximo"
        if (atras.size == 1 && id !in vistos) {
            val (p, nv) = atras.single()
            val otros = niveles.filter { it.first.clave != p.clave }.map { it.second }
            l += Atencion(id, TipoAtencion.NIVEL, "${p.nombre} va ${maximo - nv} niveles atrás",
                "Nv $nv · " + (if (otros.size == 1) "el otro va en ${otros[0]}" else "el resto va en ${otros.min()}–${otros.max()}") +
                    subeUno(p.subeEn), "Ver niveles", inicialDe(p.nombre), p.clave)
        } else if (atras.size > 1 && id !in vistos) {
            val alto = niveles.filter { it.second == maximo }.joinToString(" y ") { it.first.nombre }
            l += Atencion(id, TipoAtencion.NIVEL, "${atras.size} van $NIVELES_ATRAS o más niveles atrás",
                // Sin corte entre el nombre y su nivel («Vesper» y «61» quedaban en líneas distintas).
                atras.sortedBy { it.second }.joinToString(" · ") { (p, nv) -> "${p.nombre}\u00A0$nv" } + " · el más alto: $alto\u00A0$maximo",
                "Ver niveles", atras.size.toString())
        }
    }
    return l
}

private fun inicialDe(nombre: String) = nombre.trim().firstOrNull()?.uppercase() ?: "?"

/** « · sube uno en 2 h 10» (o « · en pausa»; nada si no se sabe). */
private fun subeUno(subeEn: String): String = when {
    subeEn.isBlank() || subeEn == "—" -> ""
    subeEn.first().isDigit() || subeEn.startsWith("~") -> " · sube uno en $subeEn"
    else -> " · $subeEn"
}

/** «Vesper se quedó sin balas…» debajo de «Vesper» dice el nombre dos veces: «Se quedó sin balas…». */
fun sinNombreDelante(texto: String, nombre: String): String =
    if (nombre.isNotBlank() && texto.startsWith("$nombre ")) texto.removePrefix("$nombre ").replaceFirstChar { it.uppercase() } else texto

/** Lo que pide tu atención: dos a la vista y «Ver N más»; sin nada, «Todo en orden». */
@Composable
private fun TarjetaAtencion(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val todas = cosasDeAtencion(v, nav.vistos)
    val n = todas.size
    val color = if (n == 0) c.verde else c.ambar
    Tarjeta(relleno = PaddingValues(horizontal = 14.dp, vertical = 12.dp), espacio = 10f) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono(if (n == 0) "check" else "triangle-alert", color, 16f, trazo = 2.2f)
            Texto(if (n == 0) "TODO EN ORDEN" else "NECESITA TU ATENCIÓN · $n", letra(12f, 700, color, espacio = 0.08f), lineas = 1)
        }
        if (n == 0) {
            Texto("Nada te espera: cada uno avanza solo.", letra(13.5f, 500, c.tinta2))
            return@Tarjeta
        }
        val visibles = if (nav.verTodaAtencion) todas else todas.take(2)
        visibles.forEach { a -> FilaAtencion(a, v, control, nav) }
        if (n > visibles.size) {
            Texto("Ver ${n - visibles.size} más", letra(13f, 600, c.enlace),
                Modifier.clickable(remember { MutableInteractionSource() }, null) { nav.verTodaAtencion = true }.padding(vertical = 6.dp), lineas = 1)
        }
    }
}

@Composable
private fun FilaAtencion(a: Atencion, v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val color = when (a.tipo) {
        TipoAtencion.AVISO -> if (a.grave) c.rojo else c.ambar
        TipoAtencion.PROPUESTA -> c.acento
        TipoAtencion.MISIONES -> c.verde
        TipoAtencion.NIVEL -> c.ambar
    }
    Separador()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Inicial(a.inicial, color, 30f, icono = if (a.tipo == TipoAtencion.PROPUESTA) "sparkles" else null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Texto(a.titulo, letra(14f, 600, c.tinta, alto = 1.3f), lineas = 2)
            a.texto?.let { Texto(it, letra(12.5f, 500, c.tinta2, alto = 1.35f), lineas = 3) }
            if (a.tipo == TipoAtencion.PROPUESTA) {
                Texto("Ahora no", letra(12.5f, 600, c.enlace), Modifier.clickable(remember { MutableInteractionSource() }, null) {
                    nav.aviso.mostrar(control.posponerPropuesta(a.clave ?: ""))
                }.padding(vertical = 6.dp), lineas = 1)
            }
        }
        val alTocar: () -> Unit = {
            when (a.tipo) {
                TipoAtencion.AVISO -> {
                    val p = v.personajes.firstOrNull { it.clave == a.clave }
                    val aviso = p?.aviso
                    if (p != null && aviso != null) resolverAviso(p, aviso, control, nav)
                }
                TipoAtencion.PROPUESTA -> nav.aviso.mostrar(control.hacerPropuesta(a.clave ?: ""))
                TipoAtencion.MISIONES -> nav.aviso.mostrar(entregarListas(v, control))
                TipoAtencion.NIVEL -> { nav.lente = Lente.NIVELES; nav.vistos = nav.vistos + a.id }
            }
        }
        if (a.tipo == TipoAtencion.NIVEL) BotonSuave(a.boton, alTocar = alTocar)
        else BotonPrincipal(a.boton, alto = 40f, radio = 10f, tam = 13f, alTocar = alTocar)
    }
}

/** Entrega todas las misiones listas de todos; vuelve lo que dijo la app (el primer problema, si hubo). */
private fun entregarListas(v: VistaApp, control: ControlUi): String? {
    val listas = v.personajes.flatMap { p -> p.misiones.filter { it.lista && it.entregable }.map { p to it } }
    val respuestas = listas.map { (p, m) -> control.entregarMision(p.clave, m) }
    if (listas.size == 1) return respuestas.firstOrNull()
    val problema = respuestas.firstOrNull { it != null && !it.contains(" entrega «") }
    return problema ?: "Entregando ${listas.size} misiones."
}

/** Lo que hace el botón del aviso de [p] (en Grupo y en su ficha). */
fun resolverAviso(p: VistaPersonaje, aviso: AvisoPj, control: ControlUi, nav: EstadoNav) {
    when (aviso.accion) {
        null -> nav.verPersonaje(p.clave)
        AccionAviso.ELEGIR_BUILD -> { nav.verPersonaje(p.clave, Seccion.BUILD); nav.elegirBuild = true }
        AccionAviso.VER_REGISTRO -> { nav.quienActividad = p.nombre; nav.tipoActividad = 0; nav.ir(Pestana.ACTIVIDAD) }
        else -> nav.aviso.mostrar(control.resolverAviso(p.clave, aviso.accion))
    }
}

/** Un botón gris con texto claro (lo que no es la acción principal: «Ver niveles»). */
@Composable
fun BotonSuave(texto: String, modifier: Modifier = Modifier, alto: Float = 40f, tam: Float = 13f, alTocar: () -> Unit) {
    val c = ro
    Box(modifier.heightIn(min = alto.dp).presionable(alTocar = alTocar).background(c.divisor, redondo(10f)).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center) {
        Texto(texto, letra(tam, 600, c.tinta), lineas = 1, alinear = TextAlign.Center)
    }
}

// ── El tablero ───────────────────────────────────────────────────────────────────────────────

/** Lo de una fila del tablero en la lente elegida. */
private class FilaDeTablero(
    val sub: String, val linea2: String, val tinta2: Color, val barras: List<Pair<Float, Color>>, val valor: String, val unidad: String,
    val tintaValor: Color, val borde: Color, val linea3: String? = null,
)

@Composable
private fun Tablero(v: VistaApp, nav: EstadoNav) {
    val c = ro
    val ps = v.personajes
    val dps = ps.associate { it.clave to (it.combate?.takeIf { k -> k.medido }?.danoSeg ?: 0L) }
    val cura = ps.associate { it.clave to (it.combate?.curaSeg ?: 0L) }
    val maxDps = dps.values.maxOrNull()?.takeIf { it > 0 } ?: 1L
    val maxCura = cura.values.maxOrNull()?.takeIf { it > 0 } ?: 1L
    TarjetaLista {
        ps.forEachIndexed { i, p ->
            val pausado = v.pausados && p.conectado
            val estado = if (pausado) EstadoPj.PAUSA else p.estado
            val colorEstado = if (!p.conectado) c.apagado else colorDeEstado(estado, c)
            val f = when (nav.lente) {
                Lente.ESTADO -> filaDeEstado(p, pausado, colorEstado, c)
                Lente.DANO -> filaDeDano(p, pausado, colorEstado, dps.getValue(p.clave), cura.getValue(p.clave), maxDps, maxCura, c)
                Lente.NIVELES -> filaDeNiveles(p, nivelDeReferencia(ps, p), colorEstado, c)
                else -> filaDeEquipo(p, colorEstado, c)
            }
            if (i > 0) Separador()
            FilaTablero(p, f) { nav.verPersonaje(p.clave) }
        }
    }
}

private fun filaDeEstado(p: VistaPersonaje, pausado: Boolean, color: Color, c: EsquemaRo): FilaDeTablero {
    val ahora = p.combate?.ahora?.takeIf { p.conectado && !pausado && !p.frase.contains(it, ignoreCase = true) }
    val linea = when {
        !p.conectado -> "Sin conectar"
        pausado -> "En pausa"
        else -> listOfNotNull(p.frase.takeIf { it.isNotBlank() }, ahora).joinToString(" · ")
    }
    val exp = p.expHora.takeIf { it.isNotBlank() && it != "—" }
    return FilaDeTablero(
        sub = listOfNotNull(p.claseNombre.takeIf { it.isNotBlank() }, p.nivelBase?.toString()).joinToString(" · "),
        linea2 = linea, tinta2 = color,
        barras = listOf(fraccion(p.hp, p.hpMax) to c.vida, fraccion(p.sp, p.spMax) to c.azul),
        // Con «≈» la calculada (v1.266: los primeros 10 min; en grupo, la parte de cada uno, la misma para todos con la EXP repartida).
        valor = if (pausado || !p.conectado) "—" else exp?.let { if (p.expCalculada) "≈$it" else it } ?: "—",
        unidad = when { pausado -> "en pausa"; !p.conectado -> "sin conectar"; exp == null -> if (p.expMidiendo) "midiendo" else "sin EXP"; else -> "EXP/h" },
        tintaValor = c.tinta, borde = color)
}

private fun filaDeDano(p: VistaPersonaje, pausado: Boolean, color: Color, dps: Long, cura: Long, maxDps: Long, maxCura: Long, c: EsquemaRo): FilaDeTablero {
    val k = p.combate?.takeIf { p.conectado }
    val apoyo = cura > dps
    val muertes = k?.muertes ?: 0L
    val linea = when {
        k == null -> if (p.conectado) "Sin medir todavía" else "Sin conectar"
        p.estado == EstadoPj.DETENIDO -> p.frase
        apoyo -> listOfNotNull(k.cura?.takeIf { it > 0 }?.let { "Curó ${cifraCorta(it.toDouble())}" }, muertes(muertes)).joinToString(" · ")
        k.medido -> listOfNotNull(k.abatesHora?.let { "${cifraCorta(it.toDouble())} monstruos/h" }, muertes(muertes)).joinToString(" · ")
        else -> listOfNotNull(k.segPorAbate?.let { "${segundos(it)} por monstruo" }, "calculado").joinToString(" · ")
    }
    val (valor, unidad) = when {
        pausado -> "—" to "en pausa"
        k == null -> "—" to "sin medir"
        apoyo -> cifraCorta(cura.toDouble()) to "cura/s"
        k.medido -> cifraCorta(dps.toDouble()) to "daño/s"
        else -> (k.abatesHora?.let { cifraCorta(it.toDouble()) + "*" } ?: "—") to "monstruos/h"
    }
    val fr = if (apoyo) cura.toFloat() / maxCura else if (k?.medido == true) dps.toFloat() / maxDps else 0f
    return FilaDeTablero(p.claseNombre, linea, if (muertes > 0 && !apoyo) c.ambar else c.tinta2,
        listOf(fr to if (apoyo) c.azul else c.acento), valor, unidad,
        if (k != null && !apoyo && k.medido && dps == 0L && p.estado == EstadoPj.DETENIDO) c.rojo else c.tinta, color)
}

private fun muertes(n: Long): String = if (n == 1L) "1 muerte" else "$n muertes"

private fun filaDeNiveles(p: VistaPersonaje, maxNv: Int?, color: Color, c: EsquemaRo): FilaDeTablero {
    val nv = p.nivelBase
    val atras = if (nv != null && maxNv != null) maxNv - nv else 0
    val atrasado = atras >= NIVELES_ATRAS
    val sube = p.subeEn.takeIf { it.isNotBlank() && it != "—" }
    // Lo atrás que va ya lo dice la columna de la derecha (−13): aquí, cuánto lleva del nivel y cuándo sube.
    val linea = listOfNotNull(
        p.basePct?.let { "$it %" },
        sube?.let { if (it.firstOrNull()?.isDigit() == true || it.startsWith("~") || it.startsWith("≈")) "sube en $it" else it },
    ).joinToString(" · ")
    val hoy = p.hoy?.takeIf { it.minutos > 0 || it.exp > 0 }?.let { h ->
        "Hoy: ${duracion(h.minutos)}" + (if (h.exp > 0) " · +${cifraCorta(h.exp.toDouble())} EXP" else "")
    } ?: p.hoy?.let { "Hoy: todavía no cazó" }
    return FilaDeTablero(
        sub = p.nivelClase?.let { "clase $it" } ?: p.claseNombre, linea2 = linea.ifBlank { "—" }, tinta2 = if (atrasado) c.ambar else c.tinta2,
        barras = listOf(((p.basePct ?: 0) / 100f) to if (atrasado) c.ambar else c.verde),
        valor = nv?.let { "Nv $it" } ?: "—", unidad = when { nv == null -> "sin dato"; atras == 0 -> "el más alto"; else -> "$atras atrás" },
        tintaValor = if (atrasado) c.ambar else c.tinta, borde = if (atrasado) c.ambar else color, linea3 = hoy)
}

private fun filaDeEquipo(p: VistaPersonaje, color: Color, c: EsquemaRo): FilaDeTablero {
    val peso = p.resumen.pesoPct
    val arma = p.equipo.firstOrNull { it.ranura == "Arma" && it.estado != EstadoFila.VACIO }
    val mejoras = p.equipo.count { it.estado == EstadoFila.MEJORA }
    val vacias = p.equipo.count { it.estado == EstadoFila.VACIO && it.ranura != "Munición" }
    val sinMunicion = p.resumen.municionFalta != null
    val partes = listOfNotNull(
        if (sinMunicion) (if (p.municionTrabada) "Sin munición" else "Va a comprar munición") else null,
        arma?.let { "arma +${it.refino}" },
        mejoras.takeIf { it > 0 }?.let { if (it == 1) "1 mejora" else "$it mejoras" },
        vacias.takeIf { it > 0 }?.let { if (it == 1) "1 vacía" else "$it vacías" },
    )
    val linea = when {
        p.equipo.isEmpty() -> "Todavía no veo su equipo"
        partes.isEmpty() || (mejoras == 0 && vacias == 0 && !sinMunicion) -> (partes + "al día").joinToString(" · ")
        else -> partes.joinToString(" · ")
    }.replaceFirstChar { it.uppercase() }
    val lleno = (peso ?: 0) >= 70
    return FilaDeTablero(p.claseNombre, linea, when { p.municionTrabada -> c.rojo; sinMunicion -> c.ambar; else -> c.tinta2 }, listOf(((peso ?: 0) / 100f) to if (lleno) c.ambar else c.apagado),
        peso?.let { "$it %" } ?: "—", "peso", if (lleno) c.ambar else c.tinta, color)
}

/** Una fila del tablero: retrato, nombre, lo de la lente con sus barras y, a la derecha, la cifra. Toca para abrir su ficha. */
@Composable
private fun FilaTablero(p: VistaPersonaje, f: FilaDeTablero, alTocar: () -> Unit) {
    val c = ro
    Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).filaTocable(alTocar = alTocar).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Retrato(p.icono, f.borde, 40f)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Texto(p.nombre, letra(15f, 600, c.tinta), Modifier.weight(1f, fill = false), lineas = 1)
                if (f.sub.isNotBlank()) Texto(f.sub, letra(12f, 500, c.tinta3), Modifier.weight(1f, fill = false), lineas = 1)
            }
            Texto(f.linea2, letra(13f, 500, f.tinta2, alto = 1.3f), lineas = 2)
            f.barras.forEach { (fr, color) ->
                Barra(fr, alto = 4f, radio = 2f, color = color, carril = c.divisor, curva = FastOutSlowInEasing, redondoRelleno = false)
            }
            f.linea3?.let { Texto(it, letra(12f, 500, c.tinta3), lineas = 1) }
        }
        Column(Modifier.width(80.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Texto(f.valor, cifra(16f, f.tintaValor, cifras = true), lineas = 1)
            Texto(f.unidad, letra(11.5f, 500, c.tinta3), lineas = 1)
        }
    }
}

/** La lente Misiones: todas las misiones de cada uno con lo que llevan, y su pase (v1.265: antes, una sola por personaje en Grupo). */
@Composable
private fun TableroDeMisiones(v: VistaApp, nav: EstadoNav) {
    val c = ro
    TarjetaLista {
        v.personajes.forEachIndexed { i, p ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(vertical = 0.dp).heightIn(min = 1.dp).background(c.borde))
            val pausado = v.pausados && p.conectado
            val color = if (!p.conectado) c.apagado else colorDeEstado(if (pausado) EstadoPj.PAUSA else p.estado, c)
            val listas = p.misiones.count { it.lista }
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { nav.verPersonaje(p.clave, Seccion.MISIONES) }.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Retrato(p.icono, color, 30f)
                Texto(p.nombre, letra(15f, 600, c.tinta), lineas = 1)
                val n = p.misiones.size
                Texto(listOfNotNull(if (n == 0) "sin misiones" else if (n == 1) "1 misión" else "$n misiones",
                    listas.takeIf { it > 0 }?.let { if (it == 1) "1 lista" else "$it listas" }).joinToString(" · "),
                    letra(12.5f, 500, if (listas > 0) c.oro else c.tinta3), Modifier.weight(1f), lineas = 1)
                // Su piloto en pausa (v1.270): sus misiones no avanzan hasta que lo sigas (en su ficha, «Piloto»).
                if (p.piloto?.pausado == true && p.piloto.enCola > 0) PildoraTexto("Piloto en pausa", c.ambar)
                Icono("chevron-right", c.apagado2, 15f, trazo = 2.5f)
            }
            p.misiones.forEach { m ->
                Separador()
                MisionEnTablero(m, p.estado == EstadoPj.DETENIDO && !m.lista) { nav.verPersonaje(p.clave, Seccion.MISIONES) }
            }
            p.pase?.let { pase ->
                Separador()
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).filaTocable { nav.verPersonaje(p.clave, Seccion.PASE) }.padding(start = 54.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icono("ticket", c.tinta3, 15f)
                    Texto("Pase ${pase.nivel}/${pase.de} · ${pase.pendientes} por hacer", letra(12.5f, 500, c.tinta2), Modifier.weight(1f), lineas = 1)
                    if (pase.premios > 0) Texto(if (pase.premios == 1) "1 premio" else "${pase.premios} premios", letra(12.5f, 600, c.oro), lineas = 1)
                }
            }
            if (p.misiones.isEmpty() && p.pase == null) {
                Separador()
                Texto(if (p.conectado) "Sin misiones por ahora." else "Sin conectar: sus misiones aparecen al entrar.", letra(12.5f, 500, c.tinta3),
                    Modifier.padding(start = 54.dp, end = 14.dp, top = 10.dp, bottom = 10.dp))
            }
        }
    }
}

/** Una misión en la lente Misiones: nombre y tipo, qué pide y cuánto lleva con su barra, y lo del piloto o cuánto falta. */
@Composable
private fun MisionEnTablero(m: MisionVista, parada: Boolean, alTocar: () -> Unit) {
    val c = ro
    Column(Modifier.fillMaxWidth().filaTocable(alTocar = alTocar).padding(start = 54.dp, end = 14.dp, top = 9.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto(m.nombre, letra(13.5f, 600, c.tinta), Modifier.weight(1f), lineas = 1)
            Texto(m.tipo, letra(11.5f, 600, colorDeTipoDeMision(m.tipo, c)), lineas = 1)
        }
        val (que, cuanto) = resumenDeMision(m)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto(que, letra(12.5f, 500, c.tinta2), Modifier.weight(1f), lineas = 1)
            if (cuanto != null) Texto(cuanto, letra(13f, 600, if (m.lista) c.oro else c.tinta, cifras = true), lineas = 1)
        }
        if (m.meta > 0 && (m.objetivos.isNotEmpty() || m.meta > 1 || m.lista)) {
            Barra(if (m.lista) 1f else m.progreso.toFloat() / m.meta, alto = 4f, radio = 2f, carril = c.divisor, curva = FastOutSlowInEasing, redondoRelleno = false,
                color = when { m.lista -> c.verde; parada -> c.rojo; m.piloto == PilotoMision.HACIENDO -> c.acento; else -> c.apagado })
        }
        val nota = notaDeMision(m, parada)
        if (nota.isNotBlank()) Texto(nota, letra(12f, 500, when { parada -> c.rojo; m.piloto == PilotoMision.HACIENDO -> c.enlace; else -> c.tinta3 }), lineas = 2)
    }
}

/** Qué pide una misión en una línea y cuánto lleva («Cazar 50 Wolf», «34/50»; lista, «¡Lista!»). */
fun resumenDeMision(m: MisionVista): Pair<String, String?> {
    val que = when {
        m.objetivos.size == 1 -> m.objetivos[0].texto
        m.objetivos.isNotEmpty() -> m.objetivos.joinToString(" · ") { o ->
            o.texto + (if (o.actual != null && o.total != null) " ${o.actual}/${o.total}" else "")
        }
        else -> m.nota ?: ""
    }
    val cuanto = when {
        m.lista -> "¡Lista!"
        m.objetivos.size == 1 && m.objetivos[0].actual != null && m.objetivos[0].total != null -> "${miles(m.objetivos[0].actual!!)}/${miles(m.objetivos[0].total!!)}"
        m.meta > 1 || m.progreso > 0 -> "${m.progreso}/${m.meta}"
        else -> null
    }
    return que to cuanto
}

/** Lo del piloto y lo que falta («La hace el piloto · faltan ≈ 9 min», «Es la siguiente del piloto»). */
fun notaDeMision(m: MisionVista, parada: Boolean = false): String {
    val falta = m.objetivos.firstOrNull { !it.completo && it.falta != null }?.falta
    val piloto = when (m.piloto) {
        PilotoMision.HACIENDO -> "La hace el piloto"
        PilotoMision.EN_COLA -> if (m.enCola <= 2) "Es la siguiente del piloto" else "En la cola del piloto: ${m.enCola - 1} antes"
        PilotoMision.SU_PILOTO -> "En su piloto de misiones"
        PilotoMision.NO -> null
    }
    return listOfNotNull(
        if (parada) "Parada: no caza" else null,
        piloto,
        falta?.takeIf { !m.lista && !parada }?.let { "faltan $it" },
        m.nota?.takeIf { m.objetivos.isNotEmpty() },
    ).joinToString(" · ")
}

/** Lo que dice debajo del tablero, según la lente. */
private fun pieDeLente(l: Lente, v: VistaApp): String = when (l) {
    Lente.ESTADO -> "Barras: HP (rojo) y SP (azul)." +
        (if (v.personajes.any { it.conectado && it.expCalculada }) " Con ≈, la EXP calculada hasta que lleve 10 min cazando (en grupo, lo que le toca a cada uno)." else "") +
        " Toca a uno para ver su ficha."
    Lente.MISIONES -> "Todas las misiones de cada uno y lo que llevan. Toca una para ver cada objetivo y entregarla."
    Lente.DANO -> {
        val medidos = v.personajes.mapNotNull { it.combate?.takeIf { k -> k.medido } }
        if (medidos.isEmpty()) "Calculado por la app hasta que el juego mande su medidor (* monstruos por hora)."
        else "Medidor del juego, últimos ${medidos.mapNotNull { it.minutos }.maxOrNull() ?: 1} min. La barra compara con el que más pega (o cura)."
    }
    Lente.NIVELES -> "Ámbar: $NIVELES_ATRAS niveles o más detrás del más alto del grupo. «Hoy»: lo que cazó desde las 00:00."
    Lente.EQUIPO -> "Peso en ámbar desde el 70 %. Toca a uno para ver pieza por pieza."
}

// ── Ahora y lo último ────────────────────────────────────────────────────────────────────────

/** Lo que caza el grupo ahora y para qué (la misión del piloto, el pase, las cartas, la EXP) y lo del grupo sumado. */
@Composable
private fun TarjetaAhora(v: VistaApp) {
    val c = ro
    val a = v.ahora
    Tarjeta(relleno = PaddingValues(horizontal = 14.dp, vertical = 12.dp), espacio = 8f) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val rot = if (a == null) (if (v.juego?.elegido == 1) "LO DE TODOS" else "LO DEL GRUPO") else "AHORA · " + a.fuente.texto.uppercase() + (a.de?.let { " DE ${it.uppercase()}" } ?: "")
            Texto(rot, letra(12f, 700, c.tinta2, espacio = 0.08f), Modifier.weight(1f), lineas = 1)
            when {
                a == null -> Unit
                v.pausados -> PildoraTexto("En pausa", c.ambar)
                a.pausado -> PildoraTexto("Piloto en pausa", c.ambar)
                a.riesgo != null -> PildoraTexto(a.riesgo.texto, colorDeRiesgo(a.riesgo, c))
            }
        }
        if (a != null) {
            Texto(a.titulo, cifra(19f, c.tinta, alto = 1.2f), lineas = 2)
            a.mapa?.takeIf { m -> a.objetivos.none { it.mapa == m } || a.objetivos.size > 1 }?.let {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Icono("map-pin", c.tinta3, 13f)
                    Texto(it, letra(12.5f, 500, c.tinta2), lineas = 1)
                }
            }
            a.objetivos.forEach { o -> FilaObjetivo(o.copy(falta = o.falta.takeIf { !v.pausados && !a.pausado })) }
            a.detalle?.let { Texto(it, letra(12.5f, 500, c.tinta3, alto = 1.35f)) }
            Separador()
        }
        val exp = v.personajes.mapNotNull { it.expHoraValor }.takeIf { it.isNotEmpty() && !v.pausados }?.sum()
        val expAprox = v.personajes.any { it.expHoraValor != null && it.expCalculada }
        val dps = v.personajes.mapNotNull { it.combate?.takeIf { k -> k.medido && !k.terminada }?.danoSeg }.takeIf { it.isNotEmpty() && !v.pausados }?.sum()
        val botin = v.personajes.mapNotNull { it.resumen.botinHoy }.takeIf { it.isNotEmpty() }?.sum()
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Total(exp?.let { (if (expAprox) "≈" else "") + cifraCorta(it) } ?: "—", when {
                v.personajes.size <= 1 -> "EXP/h"
                v.juego?.elegido == 1 -> "EXP de todos/h"
                else -> "EXP del grupo/h"
            }, c.tinta, Modifier.weight(1f))
            Total(dps?.let { cifraCorta(it.toDouble()) } ?: "—", "daño/s", c.tinta, Modifier.weight(1f))
            Total(botin?.let { cifraCorta(it.toDouble()) + " z" } ?: "—", "botín de hoy", c.oro, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Total(valor: String, rotulo: String, color: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Texto(valor, cifra(17f, color, cifras = true), lineas = 1)
        Texto(rotulo, letra(11.5f, 500, ro.tinta3), lineas = 1)
    }
}

/** Las tres últimas líneas de Actividad, con de quién son. */
@Composable
private fun LoUltimo(v: VistaApp, nav: EstadoNav) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        RotuloDeSeccion("Lo último", enlace = "Ver todo") { nav.quienActividad = null; nav.tipoActividad = 0; nav.ir(Pestana.ACTIVIDAD) }
        if (v.registro.isEmpty()) Texto("Todavía no pasó nada.", letra(13f, 500, c.tinta3), Modifier.padding(vertical = 4.dp))
        v.registro.take(3).forEach { l ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Texto(l.hora, cifra(13f, c.tinta3, cifras = true, peso = 500), Modifier.width(40.dp), lineas = 1)
                Box(Modifier.padding(top = 5.dp).size(8.dp).background(colorDeLinea(l.tipo, c), CircleShape))
                Texto(conQuien(l, c), letra(13f, 500, c.tintaSuave, alto = 1.35f), Modifier.weight(1f), lineas = 2)
            }
        }
    }
}

/**
 * «Bruma: Vendí 64 objetos…» con el nombre en negrita; si el texto ya lo nombra («Lumen subió a nivel 71»), solo ese nombre en
 * negrita, sin repetirlo delante (sin nombre, el texto tal cual).
 */
fun conQuien(l: LineaVista, c: EsquemaRo) = buildAnnotatedString {
    val q = l.quien
    val negrita = SpanStyle(color = c.tinta, fontWeight = FontWeight.SemiBold)
    val i = if (q.isNullOrBlank()) -1 else nombreEn(l.texto, q)
    when {
        q.isNullOrBlank() -> append(l.texto)
        i >= 0 -> {
            append(l.texto.substring(0, i)); withStyle(negrita) { append(q) }; append(l.texto.substring(i + q.length))
        }
        else -> { withStyle(negrita) { append(q) }; append(": "); append(l.texto) }
    }
}

/** Dónde está [nombre] como palabra entera en [texto] (−1 si no está). */
fun nombreEn(texto: String, nombre: String): Int {
    var i = texto.indexOf(nombre)
    while (i >= 0) {
        val antes = texto.getOrNull(i - 1)
        val despues = texto.getOrNull(i + nombre.length)
        if ((antes == null || !antes.isLetterOrDigit()) && (despues == null || !despues.isLetterOrDigit())) return i
        i = texto.indexOf(nombre, i + 1)
    }
    return -1
}

// ── Piezas de misiones, pase y combate (también en la ficha) ─────────────────────────────────

fun colorDeTipoDeMision(tipo: String, c: EsquemaRo): Color = when (tipo) {
    "Historia" -> c.oro
    // El Quadro del juego en español (v1.275: antes «Tablero»).
    "Tablón", "Tablero" -> c.azul
    "Eden", "Álbum" -> c.lila
    "Jornada" -> c.verde
    "Clase", "Arma", "Taekwon", "Evento" -> c.ambar
    else -> c.tinta2
}

/** El aviso de un personaje con el botón que lo arregla (en su ficha). */
@Composable
fun FranjaAviso(p: VistaPersonaje, aviso: AvisoPj, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val grave = p.estado == EstadoPj.DETENIDO
    val color = if (grave) c.rojo else c.ambar
    Row(Modifier.fillMaxWidth().background(color.al(0.1f), redondo(14f)).marco(color.al(0.4f), redondo(14f))
        .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Texto(sinNombreDelante(aviso.texto, p.nombre), letra(13.5f, 500, c.tinta, alto = 1.4f), Modifier.weight(1f))
        if (aviso.boton != null && aviso.accion != null) {
            BotonPrincipal(aviso.boton, alto = 40f, radio = 10f, tam = 13f) { resolverAviso(p, aviso, control, nav) }
        }
    }
}

/**
 * Una misión con todo (v1.250; v1.265 dentro de la tarjeta de Misiones de la ficha): su tipo, si la hace el piloto o está en su cola, cada
 * objetivo (qué, cuánto lleva, dónde, quién lo suelta y cuánto falta), por qué no se acepta todavía, el premio y, lista, «Entregar».
 */
@Composable
fun FilaMision(clave: String, m: MisionVista, parada: Boolean, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Column(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto(m.nombre, letra(14.5f, 600, c.tinta, alto = 1.3f), Modifier.weight(1f))
            Texto(m.tipo, letra(11.5f, 600, colorDeTipoDeMision(m.tipo, c)), Modifier.padding(top = 2.dp), lineas = 1)
        }
        val piloto = when (m.piloto) {
            PilotoMision.HACIENDO -> "La está haciendo el piloto" to c.enlace
            PilotoMision.EN_COLA -> (if (m.enCola <= 2) "Es la siguiente del piloto" else "En la cola del piloto: ${m.enCola - 1} antes") to c.tinta2
            PilotoMision.SU_PILOTO -> "En su piloto de misiones" to c.tinta2
            PilotoMision.NO -> null
        }
        if (parada) Texto("Parada: no caza", letra(12.5f, 600, c.rojo), lineas = 1)
        piloto?.let { (t, col) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icono(if (m.piloto == PilotoMision.HACIENDO) "bot" else "list", col, 14f)
                Texto(t, letra(12.5f, 600, col), lineas = 1)
            }
        }
        if (m.objetivos.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { m.objetivos.forEach { FilaObjetivo(it.copy(falta = it.falta.takeIf { !parada })) } }
        } else if (!m.lista && m.meta > 1) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    Barra(m.progreso.toFloat() / m.meta, alto = 4f, radio = 2f, color = c.acento, carril = c.divisor, curva = FastOutSlowInEasing, redondoRelleno = false)
                }
                Texto("${m.progreso}/${m.meta}", letra(12.5f, 600, c.tinta, cifras = true), lineas = 1)
            }
        }
        m.nota?.let { Texto(it, letra(12.5f, 500, c.tinta3, alto = 1.35f)) }
        if (m.recompensa != null || m.lista) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (m.lista) Texto("¡Lista para entregar!", letra(13f, 600, c.oro), lineas = 1)
                    m.recompensa?.let {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icono("star", c.oro.al(0.85f), 13f)
                            Texto(it, letra(12.5f, 500, c.tinta2), Modifier.weight(1f), lineas = 2)
                        }
                    }
                }
                if (m.lista && m.entregable) BotonPrincipal("Entregar", alto = 40f, radio = 10f, tam = 13f) { nav.aviso.mostrar(control.entregarMision(clave, m)) }
            }
        }
        // Su piloto de misiones (v1.269): «Hacer» la deja en sus manos (aceptar, cazar y entregar); «Quitar», la saca.
        if (m.hacer || m.quitar) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (m.hacer) BotonSecundario(if (m.id == "historia") "Hacer la Historia" else "Hacer con el piloto", Modifier.weight(1f), alto = 40f, icono = "bot") {
                    nav.aviso.mostrar(control.misionEnPiloto(clave, m, true))
                }
                if (m.quitar) BotonSecundario("Quitar del piloto", Modifier.weight(1f), alto = 40f, icono = "x") {
                    nav.aviso.mostrar(control.misionEnPiloto(clave, m, false))
                }
            }
        }
    }
}

/**
 * Un objetivo: qué pide (cazar, juntar o hacer), cuánto lleva de cuánto con su barra, dónde se hace, quién suelta lo que hay que juntar y,
 * al ritmo de los últimos minutos, cuánto falta.
 */
@Composable
fun FilaObjetivo(o: ObjetivoVista, modifier: Modifier = Modifier) {
    val c = ro
    val hecho = o.completo
    val color = if (hecho) c.verde else c.tinta2
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(24.dp).background(color.al(0.12f), CircleShape), contentAlignment = Alignment.Center) {
            Icono(if (hecho) "check" else o.tipo.icono, color, 13f, trazo = 2.4f)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Texto(o.texto, letra(13.5f, 500, if (hecho) c.tinta2 else c.tinta, alto = 1.3f), Modifier.weight(1f).alignByBaseline())
                if (o.actual != null && o.total != null) {
                    Texto("${miles(o.actual)} / ${miles(o.total)}", letra(13f, 600, if (hecho) c.verde else c.tinta, cifras = true),
                        Modifier.alignByBaseline(), lineas = 1, alinear = TextAlign.End)
                }
            }
            if (o.total != null && o.total > 0) Barra(o.fraccion, alto = 4f, radio = 2f, color = if (hecho) c.verde else c.acento, carril = c.divisor,
                curva = FastOutSlowInEasing, redondoRelleno = false)
            val donde = listOfNotNull(o.mapa?.takeIf { !hecho }?.let { "en $it" }, o.loSueltan?.let { "lo sueltan $it" }).joinToString(" · ")
            if (donde.isNotEmpty() || o.falta != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto(donde, letra(12f, 500, c.tinta3, alto = 1.3f), Modifier.weight(1f))
                    o.falta?.takeIf { !hecho }?.let { Texto("faltan $it", letra(12f, 600, c.tinta2), lineas = 1) }
                }
            }
        }
    }
}

/** El pase de batalla: su nivel, cuántas misiones quedan y sus premios, y las misiones de cazar que faltan (hasta [maxObjetivos]). */
@Composable
fun ContenidoPase(pase: PaseVista, maxObjetivos: Int = Int.MAX_VALUE) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("Nivel", letra(12.5f, 500, c.tinta2), Modifier.alignByBaseline())
            Spacer(Modifier.weight(1f))
            Texto(pase.nivel.toString(), cifra(19f, c.tinta), Modifier.alignByBaseline())
            Texto(" / ${pase.de}", letra(12.5f, 500, c.tinta3), Modifier.alignByBaseline())
        }
        Barra(if (pase.de > 0) pase.nivel.toFloat() / pase.de else 0f, alto = 5f, radio = 3f, color = c.oro, carril = c.divisor, curva = FastOutSlowInEasing,
            redondoRelleno = false)
        Row(Modifier.fillMaxWidth()) {
            Texto("${pase.pendientes} misi${if (pase.pendientes == 1) "ón" else "ones"} por hacer", letra(12.5f, 500, c.tinta2), lineas = 1)
            Spacer(Modifier.weight(1f))
            Texto(if (pase.premios > 0) "${pase.premios} premio${if (pase.premios > 1) "s" else ""} por recoger" else "Sin premios pendientes",
                letra(12.5f, 500, if (pase.premios > 0) c.oro else c.tinta3), lineas = 1)
        }
        pase.cuenta?.let { Texto(it, letra(12f, 500, c.tinta3), lineas = 1) }
        pase.cazando?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icono("crosshair", c.verde, 14f)
                Texto(if (pase.solo) "Caza $it para su pase" else "El grupo caza $it para el pase", letra(12.5f, 600, c.verde), lineas = 1)
            }
        }
        val pendientes = pase.objetivos.filter { !it.completo }
        if (pendientes.isNotEmpty()) {
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                pendientes.take(maxObjetivos).forEach { FilaObjetivo(it) }
            }
        }
        val resto = pendientes.size - maxObjetivos
        val hechas = pase.objetivos.size - pendientes.size
        val pie = listOfNotNull(if (resto > 0) "y $resto más por hacer" else null, if (hechas > 0) "$hechas completada${if (hechas > 1) "s" else ""}" else null)
        if (pie.isNotEmpty()) Texto(pie.joinToString(" · ").replaceFirstChar { it.uppercase() }, letra(12f, 500, c.tinta3))
    }
}

/**
 * El combate de un personaje en su ficha: daño por segundo, total, recibido, derrotas y muertes (el Medidor del Grupo del juego) o, sin
 * eso, los monstruos por hora calculados.
 */
@Composable
fun ContenidoCombate(k: CombateVista, pausado: Boolean) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Texto(when {
            !k.medido -> "Calculado por la app para su mapa (el medidor del juego llega mientras caza)."
            k.terminada -> "Medidor del juego: la sesión de caza terminó."
            else -> "Medidor del juego, últimos ${k.minutos ?: 1} min."
        }, letra(12f, 500, c.tinta3), lineas = 2)
        if (k.medido) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cifra("Daño por seg.", if (pausado) "—" else cifraCorta((k.danoSeg ?: 0L).toDouble()), Modifier.weight(1f))
                Cifra("Daño total" + (k.magicoPct?.takeIf { it in 1..99 }?.let { " · $it % mág." } ?: ""), cifraCorta((k.dano ?: 0L).toDouble()), Modifier.weight(1f))
                Cifra("Recibido", cifraCorta((k.recibido ?: 0L).toDouble()), Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cifra("Derrotas", miles(k.abates ?: 0L), Modifier.weight(1f))
                Cifra("Por hora", k.abatesHora?.let { cifraCorta(it.toDouble()) } ?: "—", Modifier.weight(1f))
                val muertes = k.muertes ?: 0L
                Cifra("Muertes", miles(muertes), Modifier.weight(1f), color = if (muertes > 0) c.rojo else c.tinta)
            }
            k.cura?.takeIf { it > 0 }?.let { cura ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Cifra("Cura por seg.", if (pausado) "—" else k.curaSeg?.let { cifraCorta(it.toDouble()) } ?: "—", Modifier.weight(1f))
                    Cifra("Curó", cifraCorta(cura.toDouble()), Modifier.weight(1f))
                    Spacer(Modifier.weight(1f))
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cifra("Monstruos por hora", k.abatesHora?.let { cifraCorta(it.toDouble()) } ?: "—", Modifier.weight(1f))
                Cifra("Seg. por monstruo", k.segPorAbate?.let { segundos(it) } ?: "—", Modifier.weight(1f))
            }
        }
        k.ahora?.takeIf { !pausado }?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icono("crosshair", c.tinta3, 13f)
                Texto(it, letra(13f, 500, c.tinta2), lineas = 1)
            }
        }
    }
}

@Composable
fun Cifra(rotulo: String, valor: String, modifier: Modifier = Modifier, color: Color = ro.tinta) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Texto(rotulo, letra(11.5f, 500, ro.tinta3), lineas = 1)
        Texto(valor, cifra(16.5f, color, cifras = true), lineas = 1)
    }
}

// ── Cifras ───────────────────────────────────────────────────────────────────────────────────

/** «1,24 M», «850 k», «12,5 k», «930» (como la EXP por hora). */
fun cifraCorta(v: Double): String {
    val a = abs(v)
    val s = when {
        a >= 100_000_000 -> String.format(Locale.US, "%.0f M", a / 1e6)
        a >= 10_000_000 -> String.format(Locale.US, "%.1f M", a / 1e6)
        a >= 1_000_000 -> String.format(Locale.US, "%.2f M", a / 1e6)
        a >= 10_000 -> String.format(Locale.US, "%.0f k", a / 1e3)
        a >= 1_000 -> String.format(Locale.US, "%.1f k", a / 1e3)
        else -> String.format(Locale.US, "%.0f", a)
    }.replace('.', ',')
    return (if (v < 0) "−" else "") + s
}

/** «11,6 s», «2 min». */
fun segundos(s: Double): String = if (s >= 120) "${(s / 60).toInt()} min" else String.format(Locale.US, "%.1f s", s).replace('.', ',')

/** «45 min», «2 h 05». */
fun duracion(minutos: Int): String = if (minutos < 60) "$minutos min" else "${minutos / 60} h ${(minutos % 60).toString().padStart(2, '0')}"

/** [valor] de [maximo] entre 0 y 1 (0 sin máximo). */
fun fraccion(valor: Long, maximo: Long): Float = if (maximo > 0) (valor.toFloat() / maximo).coerceIn(0f, 1f) else 0f
