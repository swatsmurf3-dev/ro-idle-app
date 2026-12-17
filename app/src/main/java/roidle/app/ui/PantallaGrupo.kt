package roidle.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.abs

/** Las partes de Grupo (v1.250). */
enum class SeccionGrupo(val texto: String) { RESUMEN("Resumen"), MISIONES("Misiones"), COMBATE("Combate") }

/**
 * La pestaña Grupo (v1.250, la de inicio): todos los personajes a la vez. Resumen: lo que caza el grupo ahora (para qué misión, de quién,
 * dónde y cuánto lleva cada objetivo) y una tarjeta por personaje; Misiones: las de todos, con cada objetivo, y su pase; Combate: el daño,
 * los abates y las muertes de cada uno. Antes había que elegir a cada uno y entrar en Misiones, que mostraba una barra por misión, y lo
 * que se cazaba y dónde solo salía de la principal, en Cuentas › Más ajustes.
 */
@Composable
fun PantallaGrupo(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TituloOrnamental("Grupo", 32f) {
            val activos = v.personajes.count { it.conectado && (it.estado == EstadoPj.CAZANDO || it.estado == EstadoPj.APOYANDO) }
            Texto(if (v.pausados) "En pausa" else "$activos de ${v.personajes.size} cazando", nunito(13f, 700, c.tinta2), lineas = 1)
        }
        ControlSegmentado(SeccionGrupo.entries.map { it.texto }, nav.seccionGrupo.ordinal) { nav.seccionGrupo = SeccionGrupo.entries[it] }
        Entrada(nav.seccionGrupo, 300) {
            when (nav.seccionGrupo) {
                SeccionGrupo.RESUMEN -> GrupoResumen(v, control, nav)
                SeccionGrupo.MISIONES -> GrupoMisiones(v, control, nav)
                SeccionGrupo.COMBATE -> GrupoCombate(v, nav)
            }
        }
    }
}

// ── Resumen ──────────────────────────────────────────────────────────────────────────────────

@Composable
private fun GrupoResumen(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        v.ahora?.let { TarjetaAhora(it, v.pausados) }
        TotalesDelGrupo(v)
        v.personajes.forEach { p -> TarjetaMiembro(p, v.pausados, control, nav) }
    }
}

/** Lo que caza el grupo ahora y para qué: la misión del piloto (de quién, dónde y cada objetivo), el pase, las cartas o la EXP. */
@Composable
private fun TarjetaAhora(a: AhoraVista, pausados: Boolean) {
    val c = ro
    Tarjeta(degradado = true, borde = c.oro.al(0.35f), radio = 18f, relleno = PaddingValues(horizontal = 16.dp, vertical = 14.dp), espacio = 12f) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono(a.fuente.icono, c.oro, 15f)
            Texto("AHORA · ${a.fuente.texto.uppercase()}", rotulo(c.oro), Modifier.weight(1f), lineas = 1)
            when {
                pausados -> PildoraTexto("En pausa", c.ambar)
                a.pausado -> PildoraTexto("Piloto en pausa", c.ambar)
                a.riesgo != null -> PildoraTexto(a.riesgo.texto, colorDeRiesgo(a.riesgo, c))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Texto(a.titulo, fredoka(21f, c.tinta, alto = 1.15f), lineas = 2)
            if (a.de != null || a.mapa != null) Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                a.de?.let { Dato("user", it) }
                a.mapa?.let { Dato("map-pin", it, Modifier.weight(1f, fill = false)) }
            }
        }
        if (a.objetivos.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            a.objetivos.forEach { o -> FilaObjetivo(o.copy(mapa = o.mapa.takeIf { it != a.mapa }, falta = o.falta.takeIf { !pausados && !a.pausado })) }
        }
        a.detalle?.let { Texto(it, nunito(12.5f, 700, c.tinta3, alto = 1.35f)) }
    }
}

/** Un dato chico con su ícono («Arkan», «Bosque de Payon»). */
@Composable
private fun Dato(icono: String, texto: String, modifier: Modifier = Modifier, color: Color = ro.tinta2) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icono(icono, ro.tinta3, 13f)
        Texto(texto, nunito(13f, 700, color), lineas = 1)
    }
}

/** Lo del grupo sumado: EXP por hora, daño por segundo y botín de hoy. */
@Composable
private fun TotalesDelGrupo(v: VistaApp) {
    val c = ro
    val exp = v.personajes.mapNotNull { it.expHoraValor }.takeIf { it.isNotEmpty() && !v.pausados }?.sum()
    val dps = v.personajes.mapNotNull { it.combate?.takeIf { k -> k.medido && !k.terminada }?.danoSeg }.takeIf { it.isNotEmpty() && !v.pausados }?.sum()
    val botin = v.personajes.mapNotNull { it.resumen.botinHoy }.takeIf { it.isNotEmpty() }?.sum()
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Total("EXP por hora", exp?.let { cifraCorta(it) } ?: "—", c.tinta, Modifier.weight(1f).fillMaxHeight())
        Total("Daño por seg.", dps?.let { cifraCorta(it.toDouble()) } ?: "—", c.tinta, Modifier.weight(1f).fillMaxHeight())
        Total("Botín de hoy", botin?.let { cifraCorta(it.toDouble()) + " z" } ?: "—", c.oro, Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun Total(rotulo: String, valor: String, color: Color, modifier: Modifier) {
    val c = ro
    Column(modifier.background(c.superficie, redondo(16f)).marco(c.borde, redondo(16f)).padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Texto(rotulo, nunito(11.5f, 700, c.tinta2), lineas = 1)
        Texto(valor, fredoka(20f, color, cifras = true), lineas = 1)
    }
}

/**
 * Un personaje en Grupo: cómo está (vida, SP, lo que hace), lo que rinde (EXP, daño y abates por hora), su misión de ahora con cuánto
 * lleva y su pase, y su aviso con el botón que lo arregla. Al tocarla se abre su ficha.
 */
@Composable
private fun TarjetaMiembro(p: VistaPersonaje, pausados: Boolean, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val pausado = pausados && p.conectado
    val estado = if (pausado) EstadoPj.PAUSA else p.estado
    val colorEstado = colorDeEstado(estado, c)
    val aviso = p.aviso?.takeIf { !pausado }
    val forma = redondo(18f)
    Column(Modifier.fillMaxWidth().presionable(0.985f) { nav.verPersonaje(p.clave) }.background(c.superficie, forma)
        .marco(if (aviso != null) c.rojo.al(0.45f) else c.borde, forma).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp)) {
                Box(Modifier.matchParentSize().background(c.superficieAlta, CircleShape).border(1.dp, c.borde, CircleShape), contentAlignment = Alignment.Center) {
                    Icono(p.icono, c.oro, 21f)
                }
                Box(Modifier.align(Alignment.BottomEnd).size(12.dp).anillo(c.superficie, 2.dp).background(colorEstado, CircleShape))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Texto(p.nombre, nunito(16.5f, 800, c.tinta), lineas = 1)
                val nv = listOfNotNull(p.nivelBase, p.nivelClase).joinToString(" / ")
                Texto(listOf(p.claseNombre, if (nv.isNotEmpty()) "Nv $nv" else "").filter { it.isNotBlank() }.joinToString(" · "),
                    nunito(12.5f, 700, c.tinta3), lineas = 1)
            }
            Icono("chevron-right", c.apagado2, 16f, trazo = 2.5f)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(7.dp).background(colorEstado, CircleShape))
                Texto(if (pausado) "En pausa" else p.frase, nunito(13.5f, 800, colorEstado), lineas = 1)
            }
            p.combate?.ahora?.takeIf { !pausado && p.conectado }?.let { Dato("crosshair", it, color = c.tinta2) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            MiniVital("HP", p.hp, p.hpMax, c.rojo, Modifier.weight(1f))
            MiniVital("SP", p.sp, p.spMax, c.azul, Modifier.weight(1f))
        }
        // Lo que rinde (sin nada que mostrar, detenido o en pausa, no va: eran tres rayas).
        val k = p.combate?.takeIf { p.conectado && !pausado }
        val dps = k?.takeIf { it.medido }?.danoSeg
        val hps = k?.curaSeg
        val apoyo = (hps ?: 0L) > (dps ?: 0L)
        val abates = k?.let { kk -> kk.abatesHora?.let { cifraCorta(it.toDouble()) + if (kk.medido) "" else "*" } }
        val exp = p.expHora.takeIf { !pausado && p.conectado && it.isNotBlank() && it != "—" }
        val dano = (if (apoyo) hps else dps)?.let { cifraCorta(it.toDouble()) }
        if (exp != null || dano != null || abates != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cifra("EXP por hora", exp ?: "—", Modifier.weight(1f))
                Cifra(if (apoyo) "Cura por seg." else "Daño por seg.", dano ?: "—", Modifier.weight(1f))
                Cifra("Monstruos por hora", abates ?: "—", Modifier.weight(1f))
            }
        }
        val m = p.misiones.firstOrNull()
        if (m != null || p.pase != null) Column(Modifier.fillMaxWidth().background(c.fondo.al(0.35f), redondo(12f)).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (m != null) LineaDeMision(m, p.misiones.size - 1)
            p.pase?.let { pase ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icono("ticket", c.tinta3, 14f)
                    Texto("Pase ${pase.nivel}/${pase.de} · ${pase.pendientes} por hacer", nunito(12.5f, 700, c.tinta2), Modifier.weight(1f), lineas = 1)
                    if (pase.premios > 0) PildoraTexto("${pase.premios} premio${if (pase.premios > 1) "s" else ""}", c.oro, tam = 11f)
                }
            }
        }
        if (aviso != null) FranjaAviso(p, aviso, control, nav, compacta = true)
    }
}

@Composable
private fun MiniVital(rotulo: String, valor: Long, maximo: Long, color: Color, modifier: Modifier) {
    val c = ro
    val f = if (maximo > 0) valor.toFloat() / maximo else 0f
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Texto(rotulo, nunito(11.5f, 800, color))
            Spacer(Modifier.weight(1f))
            Texto(if (maximo > 0) "${(f * 100).toInt()} %" else "—", nunito(11.5f, 700, c.tinta2, cifras = true), lineas = 1)
        }
        Barra(f, alto = 5f, radio = 3f, color = color, curva = FastOutSlowInEasing, redondoRelleno = false)
    }
}

@Composable
private fun Cifra(rotulo: String, valor: String, modifier: Modifier = Modifier, color: Color = ro.tinta) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Texto(rotulo, nunito(11f, 700, ro.tinta3), lineas = 1)
        Texto(valor, fredoka(16.5f, color, cifras = true), lineas = 1)
    }
}

/** La misión de ahora de un personaje en una línea: nombre, cuánto lleva y su barra (o «¡Lista!»). */
@Composable
private fun LineaDeMision(m: MisionVista, mas: Int) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono(if (m.piloto == PilotoMision.HACIENDO) "bot" else "scroll-text", if (m.piloto == PilotoMision.HACIENDO) c.verde else c.tinta3, 14f)
            Texto(m.nombre, nunito(12.5f, 800, c.tinta), Modifier.weight(1f), lineas = 1)
            when {
                m.lista -> Texto("¡Lista!", nunito(12.5f, 800, c.oro), lineas = 1)
                m.meta > 1 || m.progreso > 0 -> Texto("${m.progreso}/${m.meta}", nunito(12.5f, 800, c.tinta, cifras = true), lineas = 1)
            }
            if (mas > 0) Texto("+$mas más", nunito(12f, 700, c.tinta3), lineas = 1)
        }
        if (!m.lista && m.meta > 0) Barra(m.progreso.toFloat() / m.meta, alto = 3f, radio = 2f, color = c.verde, curva = FastOutSlowInEasing, redondoRelleno = false)
    }
}

/** El aviso de un personaje con el botón que lo arregla (en Grupo y en su ficha). */
@Composable
fun FranjaAviso(p: VistaPersonaje, aviso: AvisoPj, control: ControlUi, nav: EstadoNav, compacta: Boolean = false) {
    val c = ro
    Row(Modifier.fillMaxWidth().background(c.rojo.al(0.1f), redondo(if (compacta) 12f else 16f)).marco(c.rojo.al(0.4f), redondo(if (compacta) 12f else 16f))
        .padding(horizontal = if (compacta) 12.dp else 14.dp, vertical = if (compacta) 10.dp else 12.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Texto(aviso.texto, nunito(if (compacta) 13f else 14f, 700, c.tinta, alto = 1.35f), Modifier.weight(1f))
        if (aviso.boton != null && aviso.accion != null) {
            Box(Modifier.presionable(0.95f) {
                when (aviso.accion) {
                    AccionAviso.ELEGIR_BUILD -> { nav.elegido = p.clave; nav.seccion = Seccion.BUILD; nav.ir(Pestana.PERSONAJE); nav.elegirBuild = true }
                    AccionAviso.VER_REGISTRO -> nav.ir(Pestana.REGISTRO)
                    else -> nav.aviso.mostrar(control.resolverAviso(p.clave, aviso.accion))
                }
            }.background(c.oro, redondo(12f)).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Texto(aviso.boton, nunito(13f, 800, c.sobreOro), lineas = 1)
            }
        }
    }
}

// ── Misiones ─────────────────────────────────────────────────────────────────────────────────

/** Las misiones de todos: cada una con sus objetivos (qué, cuánto, dónde y cuánto falta), el piloto y su pase. Se puede ver a uno solo. */
@Composable
private fun GrupoMisiones(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val filtro = nav.filtroMisiones?.takeIf { f -> v.personajes.any { it.clave == f } }
    val visibles = v.personajes.filter { filtro == null || it.clave == filtro }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val enCurso = visibles.sumOf { p -> p.misiones.count { !it.lista } }
        val listas = visibles.sumOf { p -> p.misiones.count { it.lista && it.entregable } }
        val pase = visibles.sumOf { it.pase?.pendientes ?: 0 }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Total("En curso", enCurso.toString(), c.tinta, Modifier.weight(1f).fillMaxHeight())
            Total("Para entregar", listas.toString(), if (listas > 0) c.oro else c.tinta, Modifier.weight(1f).fillMaxHeight())
            Total("Del pase", pase.toString(), c.tinta, Modifier.weight(1f).fillMaxHeight())
        }
        if (v.personajes.size > 1) Row(Modifier.sangrado(16.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("Todos", filtro == null) { nav.filtroMisiones = null }
            v.personajes.forEach { p -> Chip(p.nombre, filtro == p.clave) { nav.filtroMisiones = p.clave } }
        }
        visibles.forEach { p ->
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth().presionable(0.98f) { nav.verPersonaje(p.clave, Seccion.MISIONES) }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icono(p.icono, c.oro, 18f)
                    Texto(p.nombre, fredoka(19f, c.tinta), lineas = 1)
                    val n = p.misiones.size
                    Texto(if (n == 0) "sin misiones" else "$n misi${if (n == 1) "ón" else "ones"}", nunito(12.5f, 700, c.tinta3), Modifier.weight(1f), lineas = 1)
                    Icono("chevron-right", c.apagado2, 15f, trazo = 2.5f)
                }
                p.misiones.forEach { m -> TarjetaMision(p.clave, m, control, nav) }
                p.pase?.let { TarjetaPase(it, maxObjetivos = 4) }
                if (p.misiones.isEmpty() && p.pase == null) Vacio(if (p.conectado) "Sin misiones por ahora." else "Sin conectar: sus misiones aparecen al entrar.")
            }
        }
    }
}

fun colorDeTipoDeMision(tipo: String, c: EsquemaRo): Color = when (tipo) {
    "Historia" -> c.oro
    "Tablero" -> c.azul
    "Eden", "Álbum" -> c.lila
    "Jornada" -> c.verde
    "Clase", "Arma", "Taekwon", "Evento" -> c.ambar
    else -> c.tinta2
}

/**
 * Una misión con todo (v1.250): su tipo, si la hace el piloto o está en su cola, cada objetivo (qué, cuánto lleva, dónde, quién lo suelta
 * y cuánto falta a este ritmo), por qué no se acepta todavía, el premio y, lista, el botón de entregar.
 */
@Composable
fun TarjetaMision(clave: String, m: MisionVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val borde = when {
        m.lista -> c.oro.al(0.5f)
        m.piloto == PilotoMision.HACIENDO -> c.verde.al(0.4f)
        else -> c.borde
    }
    Column(Modifier.fillMaxWidth().background(c.superficie, redondo(16f)).marco(borde, redondo(16f)).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto(m.nombre, nunito(15f, 800, c.tinta, alto = 1.3f), Modifier.weight(1f))
            PildoraTexto(m.tipo, colorDeTipoDeMision(m.tipo, c), tam = 11f)
        }
        when (m.piloto) {
            PilotoMision.HACIENDO -> EstadoDelPiloto("bot", "La está haciendo el piloto", c.verde)
            PilotoMision.EN_COLA -> EstadoDelPiloto("list", if (m.enCola <= 2) "Es la siguiente del piloto" else "En la cola del piloto: ${m.enCola - 1} antes", c.tinta2)
            PilotoMision.SU_PILOTO -> EstadoDelPiloto("list", "En su piloto de misiones", c.tinta2)
            PilotoMision.NO -> Unit
        }
        if (m.objetivos.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { m.objetivos.forEach { FilaObjetivo(it) } }
        } else if (!m.lista && m.meta > 1) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    Barra(m.progreso.toFloat() / m.meta, alto = 5f, radio = 3f, color = c.verde, curva = FastOutSlowInEasing, redondoRelleno = false)
                }
                Texto("${m.progreso} / ${m.meta}", nunito(12.5f, 800, c.tinta, cifras = true), lineas = 1)
            }
        }
        m.nota?.let { Texto(it, nunito(12.5f, 700, c.tinta3, alto = 1.35f)) }
        m.recompensa?.let {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icono("star", c.oro.al(0.85f), 13f)
                Texto(it, nunito(12.5f, 700, c.tinta2), Modifier.weight(1f), lineas = 2)
            }
        }
        if (m.lista) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Texto("¡Lista para entregar!", nunito(13f, 800, c.oro), Modifier.weight(1f))
                if (m.entregable) Box(Modifier.presionable { nav.aviso.mostrar(control.entregarMision(clave, m)) }.background(c.oro, redondo(12f))
                    .padding(horizontal = 14.dp, vertical = 9.dp)) {
                    Texto("Entregar", nunito(13f, 800, c.sobreOro), lineas = 1)
                }
            }
        }
    }
}

@Composable
private fun EstadoDelPiloto(icono: String, texto: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Icono(icono, color, 14f)
        Texto(texto, nunito(12.5f, 800, color), lineas = 1)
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
                Texto(o.texto, nunito(13.5f, 700, if (hecho) c.tinta2 else c.tinta, alto = 1.3f), Modifier.weight(1f).alignByBaseline())
                if (o.actual != null && o.total != null) {
                    Texto("${miles(o.actual)} / ${miles(o.total)}", nunito(13f, 800, if (hecho) c.verde else c.tinta, cifras = true),
                        Modifier.alignByBaseline(), lineas = 1, alinear = TextAlign.End)
                }
            }
            if (o.total != null && o.total > 0) Barra(o.fraccion, alto = 4f, radio = 2f, color = if (hecho) c.verde else c.oro,
                curva = FastOutSlowInEasing, redondoRelleno = false)
            val donde = listOfNotNull(o.mapa?.takeIf { !hecho }?.let { "en $it" }, o.loSueltan?.let { "lo sueltan $it" }).joinToString(" · ")
            if (donde.isNotEmpty() || o.falta != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto(donde, nunito(11.5f, 700, c.tinta3, alto = 1.3f), Modifier.weight(1f))
                    o.falta?.let { Texto("faltan $it", nunito(11.5f, 800, c.oro), lineas = 1) }
                }
            }
        }
    }
}

/** El pase de batalla: su nivel, cuántas misiones quedan y sus premios, y las misiones de cazar que faltan (hasta [maxObjetivos]). */
@Composable
fun TarjetaPase(pase: PaseVista, maxObjetivos: Int = Int.MAX_VALUE) {
    val c = ro
    Tarjeta(degradado = true, borde = c.oro.al(0.3f), radio = 18f, relleno = PaddingValues(horizontal = 16.dp, vertical = 14.dp), espacio = 9f) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("PASE DE BATALLA", rotulo(c.oro), Modifier.alignByBaseline())
            Spacer(Modifier.weight(1f))
            Texto(pase.nivel.toString(), fredoka(20f, c.tinta), Modifier.alignByBaseline())
            Texto(" / ${pase.de}", nunito(13f, 700, c.tinta3), Modifier.alignByBaseline())
        }
        Barra(if (pase.de > 0) pase.nivel.toFloat() / pase.de else 0f, alto = 6f, radio = 3f, color = c.oro, curva = FastOutSlowInEasing, redondoRelleno = false)
        Row(Modifier.fillMaxWidth()) {
            Texto("${pase.pendientes} misi${if (pase.pendientes == 1) "ón" else "ones"} por hacer", nunito(12.5f, 700, c.tinta2), lineas = 1)
            Spacer(Modifier.weight(1f))
            Texto(if (pase.premios > 0) "${pase.premios} premio${if (pase.premios > 1) "s" else ""} por recoger" else "Sin premios pendientes",
                nunito(12.5f, 700, if (pase.premios > 0) c.oro else c.tinta3), lineas = 1)
        }
        pase.cuenta?.let { Texto(it, nunito(12f, 700, c.tinta3), lineas = 1) }
        pase.cazando?.let { EstadoDelPiloto("crosshair", "El grupo caza $it para el pase", c.verde) }
        val pendientes = pase.objetivos.filter { !it.completo }
        if (pendientes.isNotEmpty()) {
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                pendientes.take(maxObjetivos).forEach { FilaObjetivo(it) }
            }
        }
        val resto = pendientes.size - maxObjetivos
        val hechas = pase.objetivos.size - pendientes.size
        val pie = listOfNotNull(if (resto > 0) "y $resto más por hacer" else null, if (hechas > 0) "$hechas completada${if (hechas > 1) "s" else ""}" else null)
        if (pie.isNotEmpty()) Texto(pie.joinToString(" · ").replaceFirstChar { it.uppercase() }, nunito(12f, 700, c.tinta3))
    }
}

// ── Combate ──────────────────────────────────────────────────────────────────────────────────

/** El daño de cada uno (el medidor del juego, o lo calculado si todavía no llegó), sus abates, lo que recibe, lo que cura y sus muertes. */
@Composable
private fun GrupoCombate(v: VistaApp, nav: EstadoNav) {
    val c = ro
    val filas = v.personajes.mapNotNull { p -> p.combate?.let { p to it } }
    val medidas = filas.filter { it.second.medido }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Tarjeta(degradado = true, borde = c.oro.al(0.3f), radio = 18f, relleno = PaddingValues(horizontal = 16.dp, vertical = 14.dp), espacio = 10f) {
            val minutos = medidas.mapNotNull { it.second.minutos }.maxOrNull()
            val terminada = medidas.isNotEmpty() && medidas.all { it.second.terminada }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Texto("DAÑO DEL GRUPO", rotulo(c.oro), Modifier.weight(1f))
                Texto(when {
                    medidas.isEmpty() -> "sin medir"
                    terminada -> "sesión terminada"
                    else -> "últimos ${minutos ?: 1} min"
                }, nunito(12f, 700, c.tinta3), lineas = 1)
            }
            val dps = medidas.sumOf { it.second.danoSeg ?: 0L }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Texto(if (medidas.isEmpty()) "—" else cifraCorta(dps.toDouble()), fredoka(34f, c.tinta, alto = 1f, cifras = true), lineas = 1)
                Texto("por segundo", nunito(13f, 700, c.tinta2), Modifier.padding(bottom = 4.dp), lineas = 1)
            }
            if (medidas.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cifra("Daño total", cifraCorta(medidas.sumOf { it.second.dano ?: 0L }.toDouble()), Modifier.weight(1f))
                Cifra("Derrotas", miles(medidas.sumOf { it.second.abates ?: 0L }), Modifier.weight(1f))
                val muertes = medidas.sumOf { it.second.muertes ?: 0L }
                Cifra("Muertes", miles(muertes), Modifier.weight(1f), color = if (muertes > 0) c.rojo else c.tinta)
            }
        }
        if (filas.isEmpty()) {
            Vacio("Todavía no hay combate: el juego manda su medidor mientras cazan.")
        } else {
            val maximo = medidas.maxOfOrNull { it.second.danoSeg ?: 0L }?.takeIf { it > 0 } ?: 1L
            TarjetaLista {
                filas.sortedWith(compareBy({ if (it.second.medido) 0 else 1 }, { -(it.second.danoSeg ?: 0L) })).forEach { (p, k) ->
                    FilaCombate(p, k, maximo, v.pausados) { nav.verPersonaje(p.clave) }
                    Separador()
                }
            }
            Texto("El daño, las derrotas y las muertes salen del Medidor del Grupo del juego en esta sesión de caza. * Calculado por la app para su mapa.",
                nunito(12f, 700, c.tinta3, alto = 1.35f), Modifier.padding(horizontal = 4.dp))
        }
    }
}

@Composable
private fun FilaCombate(p: VistaPersonaje, k: CombateVista, maximo: Long, pausados: Boolean, alTocar: () -> Unit) {
    val c = ro
    Column(Modifier.fillMaxWidth().filaTocable(alTocar = alTocar).padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icono(p.icono, c.oro, 18f)
            Texto(p.nombre, nunito(15f, 800, c.tinta), Modifier.weight(1f), lineas = 1)
            if (k.medido) {
                Texto(cifraCorta((k.danoSeg ?: 0L).toDouble()), fredoka(18f, c.tinta, cifras = true), Modifier.alignByBaseline(), lineas = 1)
                Texto("/s", nunito(12f, 700, c.tinta3), Modifier.alignByBaseline(), lineas = 1)
            } else {
                PildoraTexto("calculado", c.tinta3, tam = 11f)
            }
        }
        if (k.medido) {
            val magico = (k.magicoPct ?: 0) >= 50
            Barra((k.danoSeg ?: 0L).toFloat() / maximo, alto = 6f, radio = 3f, color = if (magico) c.lila else c.oro, curva = FastOutSlowInEasing,
                redondoRelleno = false)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cifra("Daño total", cifraCorta((k.dano ?: 0L).toDouble()) + (k.magicoPct?.takeIf { it in 1..99 }?.let { " · $it % mág." } ?: ""), Modifier.weight(1.4f))
                Cifra("Recibido", cifraCorta((k.recibido ?: 0L).toDouble()), Modifier.weight(1f))
                Cifra("Curó", k.cura?.takeIf { it > 0 }?.let { cifraCorta(it.toDouble()) } ?: "—", Modifier.weight(0.8f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cifra("Derrotas", miles(k.abates ?: 0L), Modifier.weight(1.4f))
                Cifra("Por hora", k.abatesHora?.let { cifraCorta(it.toDouble()) } ?: "—", Modifier.weight(1f))
                val muertes = k.muertes ?: 0L
                Cifra("Muertes", miles(muertes), Modifier.weight(0.8f), color = if (muertes > 0) c.rojo else c.tinta)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Cifra("Monstruos por hora", k.abatesHora?.let { cifraCorta(it.toDouble()) + "*" } ?: "—", Modifier.weight(1f))
                Cifra("Seg. por monstruo", k.segPorAbate?.let { segundos(it) + "*" } ?: "—", Modifier.weight(1f))
            }
        }
        k.ahora?.takeIf { !pausados }?.let { Dato("crosshair", it) }
    }
}

/**
 * El combate de un personaje en su ficha: daño por segundo, total, recibido, derrotas y muertes (el Medidor del Grupo del juego) o, sin
 * eso, los monstruos por hora calculados.
 */
@Composable
fun TarjetaCombate(k: CombateVista, pausado: Boolean) {
    val c = ro
    Tarjeta(radio = 16f, relleno = PaddingValues(horizontal = 14.dp, vertical = 12.dp), espacio = 9f) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono("activity", c.oro, 14f)
            Texto("COMBATE", rotulo(c.oro), Modifier.weight(1f))
            Texto(when {
                !k.medido -> "calculado"
                k.terminada -> "sesión terminada"
                else -> "últimos ${k.minutos ?: 1} min"
            }, nunito(12f, 700, c.tinta3), lineas = 1)
        }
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
        k.ahora?.takeIf { !pausado }?.let { Dato("crosshair", it) }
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
private fun segundos(s: Double): String = if (s >= 120) "${(s / 60).toInt()} min" else String.format(Locale.US, "%.1f s", s).replace('.', ',')
