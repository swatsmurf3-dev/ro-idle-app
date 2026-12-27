package roidle.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** El color de cada tipo de línea de Actividad (y del punto de «Lo último» en Grupo). */
fun colorDeLinea(t: TipoLinea, c: EsquemaRo): Color = when (t) {
    TipoLinea.ALERTA -> c.rojo
    TipoLinea.BOTIN, TipoLinea.BOT -> c.lila
    TipoLinea.TIENDA, TipoLinea.MISION -> c.oro
    TipoLinea.NIVEL -> c.verde
    TipoLinea.MAPA -> c.azul
    TipoLinea.RED -> c.tinta3
}

/** El nombre del tipo de una línea («Aviso», «Botín»…), debajo de cada una. */
fun nombreDeTipo(t: TipoLinea): String = when (t) {
    TipoLinea.ALERTA -> "Aviso"
    TipoLinea.BOTIN -> "Botín"
    TipoLinea.TIENDA -> "Tienda"
    TipoLinea.NIVEL -> "Nivel"
    TipoLinea.MAPA -> "Mapa"
    TipoLinea.BOT -> "Bot y autopiloto"
    TipoLinea.MISION -> "Misión"
    TipoLinea.RED -> "Conexión"
}

/** Los filtros por tipo de Actividad ([EstadoNav.tipoActividad] es el índice). */
val FILTROS_DE_ACTIVIDAD = listOf("Todo", "Avisos", "Misiones", "Niveles", "Botín y tienda", "Mapas y bot")

fun pasaFiltroDeActividad(f: Int, t: TipoLinea): Boolean = when (f) {
    1 -> t == TipoLinea.ALERTA
    2 -> t == TipoLinea.MISION
    3 -> t == TipoLinea.NIVEL
    4 -> t == TipoLinea.BOTIN || t == TipoLinea.TIENDA
    5 -> t == TipoLinea.MAPA || t == TipoLinea.BOT
    else -> true
}

/**
 * De quién es una línea: [LineaVista.quien], o la principal si no lleva nombre (lo de la principal y lo de todos va sin nombre).
 * [principal]: el nombre de la principal (null si no se sabe).
 */
fun quienDe(l: LineaVista, principal: String?): String? = l.quien ?: principal

/**
 * Actividad (v1.265; antes Registro). Desde la v1.369, en dos partes: «Hallazgos» (lo de entrada: cada pieza de equipo, carta y objeto raro que
 * cayó, con quién lo recogió y qué hizo con él) y «Registro» (lo de hoy de un vistazo —EXP, monstruos, botín y muertes, y cuánto cazó cada uno,
 * para ver quién se quedó parado— y todo lo que pasó, filtrado por tipo, cada línea con de quién es). Las dos, de todos o de uno. «Copiar
 * informe» lleva todo para el chat. Antes lo que caía era una línea más entre las ventas, los mapas y las misiones, y se iba para abajo.
 */
@Composable
fun PantallaActividad(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    // Los hallazgos, también los de los del otro teléfono (v1.387); su registro se lee en el suyo.
    val quienes = if (nav.vistaActividad == VistaActividad.HALLAZGOS) v.todos else v.personajes
    // Uno que ya no está en la cuenta (cambió el perfil): vuelve a todos.
    val quien = nav.quienActividad?.takeIf { q -> quienes.any { it.nombre == q } }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TituloDePestana("Actividad") {
            BotonPrincipal("Copiar informe", alto = 40f, radio = 20f, tam = 13f) { nav.aviso.mostrar(control.copiarRegistro()) }
        }
        // Mirando el registro, cuántos hallazgos útiles no viste.
        val sinVer = v.hallazgos.count { it.nuevo && it.destacado }.takeIf { it > 0 && nav.vistaActividad != VistaActividad.HALLAZGOS }
        ControlSegmentado(VistaActividad.entries.map { if (it == VistaActividad.HALLAZGOS && sinVer != null) "${it.texto} · $sinVer" else it.texto },
            nav.vistaActividad.ordinal) { nav.vistaActividad = VistaActividad.entries[it] }
        // De quién: solo con más de uno (con uno solo, «Todos» y su nombre eran lo mismo).
        if (quienes.size > 1) Row(Modifier.sangrado(16.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("Todos", quien == null, relleno = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) { nav.quienActividad = null }
            quienes.forEach { p ->
                Chip(p.nombre, quien == p.nombre, relleno = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) { nav.quienActividad = p.nombre }
            }
        }
        Entrada(nav.vistaActividad, 300) {
            if (nav.vistaActividad == VistaActividad.HALLAZGOS) HallazgosDeActividad(v, control, nav, quien) else RegistroDeActividad(v, nav, quien)
        }
    }
}

/** Actividad › Registro: lo de hoy y todo lo que pasó (lo más nuevo arriba), de todos o de [quien] y por tipo. */
@Composable
private fun RegistroDeActividad(v: VistaApp, nav: EstadoNav, quien: String?) {
    val c = ro
    val principal = v.personajes.firstOrNull { it.ranura == null }?.nombre
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TarjetaDeHoy(v, quien)
        Row(Modifier.sangrado(16.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FILTROS_DE_ACTIVIDAD.forEachIndexed { i, t ->
                Chip(t, nav.tipoActividad == i, relleno = PaddingValues(horizontal = 14.dp, vertical = 9.dp)) { nav.tipoActividad = i }
            }
        }
        val lineas = v.registro.filter { l ->
            pasaFiltroDeActividad(nav.tipoActividad, l.tipo) && (quien == null || quienDe(l, principal) == quien)
        }
        Entrada(Pair(quien, nav.tipoActividad), 300) {
            if (lineas.isEmpty()) {
                Vacio(when {
                    v.registro.isEmpty() -> "Todavía no pasó nada."
                    quien != null -> "Nada de $quien con este filtro en las últimas horas."
                    else -> "Nada de eso en las últimas horas."
                })
            } else {
                TarjetaLista {
                    lineas.forEachIndexed { i, l ->
                        if (i > 0) Separador()
                        FilaDeActividad(l, quienDe(l, principal), v.personajes.size > 1)
                    }
                }
            }
        }
        Texto("Lo más nuevo arriba. «Copiar informe» lleva también cómo está cada uno y el diagnóstico.", letra(12.5f, 500, c.tinta3, alto = 1.4f),
            Modifier.padding(horizontal = 4.dp))
    }
}

/** Una línea: la hora, de quién (la inicial, del color del tipo), lo que pasó y «Quien · Tipo». */
@Composable
private fun FilaDeActividad(l: LineaVista, quien: String?, conNombre: Boolean) {
    val c = ro
    val color = colorDeLinea(l.tipo, c)
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Texto(l.hora, letra(12.5f, 600, c.tinta3, cifras = true), Modifier.width(40.dp).padding(top = 4.dp), lineas = 1)
        if (conNombre && quien != null) Inicial(quien.take(1).uppercase(), color, 26f) else Inicial("", color, 26f, icono = l.tipo.icono)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Texto(l.texto, letra(14f, 500, if (l.tipo == TipoLinea.ALERTA) c.tinta else c.tintaSuave, alto = 1.4f))
            Texto(listOfNotNull(quien.takeIf { conNombre }, nombreDeTipo(l.tipo)).joinToString(" · "), letra(12f, 600, color), lineas = 1)
        }
    }
}

/**
 * «Hoy, desde las 00:00»: la EXP, los monstruos, el botín y las muertes de hoy (de todos o del elegido) y, de todos, cuánto cazó cada uno
 * (así se ve enseguida quién se quedó parado).
 */
@Composable
private fun TarjetaDeHoy(v: VistaApp, quien: String?) {
    val c = ro
    val de = v.personajes.filter { quien == null || it.nombre == quien }
    val hoy = de.mapNotNull { it.hoy }
    if (hoy.isEmpty()) return
    val exp = hoy.sumOf { it.exp }
    val monstruos = hoy.sumOf { it.monstruos }
    val muertes = hoy.sumOf { it.muertes }
    val botin = de.sumOf { it.resumen.botinHoy ?: 0L }
    Tarjeta(relleno = PaddingValues(14.dp), espacio = 10f) {
        Texto(if (quien == null) "HOY, DESDE LAS 00:00" else "HOY, DESDE LAS 00:00 · ${quien.uppercase()}", letra(12f, 700, c.tinta2, espacio = 0.08f), lineas = 1)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Cifra("EXP", "+" + cifraCorta(exp.toDouble()), Modifier.weight(1f))
            Cifra("monstruos", miles(monstruos), Modifier.weight(1f))
            Cifra("botín", cifraCorta(botin.toDouble()) + " z", Modifier.weight(1f), color = c.oro)
            Cifra("muertes", miles(muertes.toLong()), Modifier.weight(1f), color = if (muertes > 0) c.rojo else c.tinta)
        }
        if (quien == null && v.personajes.size > 1) {
            Separador()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icono("hourglass", c.tinta3, 14f)
                // Cada «Vesper 1 h 35» sin cortes por dentro (se partía en «Vesper 1» y «h 35»).
                Texto("Cazando hoy: " + v.personajes.joinToString(" · ") { p ->
                    "${p.nombre} ${p.hoy?.let { duracion(it.minutos) } ?: "—"}".replace(' ', '\u00A0')
                },
                    letra(12.5f, 500, c.tinta2, alto = 1.4f), Modifier.weight(1f))
            }
        }
    }
}
