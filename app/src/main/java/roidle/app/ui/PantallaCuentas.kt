package roidle.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp

/** Lo de antes que todavía no tiene diseño: se abre en una hoja aparte con su panel de siempre (con los colores nuevos). */
enum class Avanzado(val titulo: String, val icono: String) {
    /** v1.292: lo de todos tus grupos y cómo está cada uno en el juego (antes «Grupo y acompañantes»: las cuentas y el grupo están en Cuentas y grupos). */
    GRUPO("Grupo en el juego: detalles", "users"),
    /** Cómo va, lo que propone («Hazlo») y los límites. Sin interruptores (v1.204): esos están solo en Ajustes › Lo que hace solo (v1.265). */
    AUTOPILOTO("Autopiloto: cómo va y límites", "sliders-horizontal"),
    MISIONES("Misiones e historia", "scroll-text"),
    PROGRESION("Objetivos y progresión", "trophy"),
    BUILDS("Guía de builds", "book-open"),
    VENTA("Reglas de venta", "coins"),
    PERFILES("Guardar y editar perfiles", "list"),
    DIAGNOSTICO("Diagnóstico", "stethoscope"),
}

/**
 * Cuentas y grupos (la rueda de la pantalla de conectar): tus cuentas y tus grupos (v1.292), guardarlas, los perfiles de equipo, el cupón,
 * los ajustes de antes, las actualizaciones y desconectar. Con la app conectada, lo mismo está en Ajustes (v1.265), con piezas compartidas.
 */
@Composable
fun PantallaCuentas(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val scroll = rememberScrollState()
    LaunchedEffect(Unit) { scroll.scrollTo(0) }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TituloOrnamental("Cuentas y grupos") {
            BotonIcono("x", borde = c.borde, color = c.tinta, descripcion = "Cerrar") { nav.cuentas = false }
        }
        CuentasYGrupos(v, control, nav)
        CuentasAMano(v, control, nav)
        // Con los perfiles (v1.336): el resumen cuenta también sus cuentas, y borrar o cambiar uno no lo rehacía.
        GuardarCuentas(control, nav, remember(v.cuentas, v.perfiles, control.cuentasCreadas.size) { control.resumenDeCuentas() })
        PerfilesDeEquipo(v, control, nav)
        Cupon(control, nav)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RotuloDeGrupo("Más ajustes")
            MasAjustes(nav)
        }
        Actualizaciones(v, control, nav)
        BotonDesconectar(v, control, nav)
    }
}

/** Los que juegas a mano en el navegador, cada uno con «Volver al automático». */
@Composable
fun CuentasAMano(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    if (v.aMano.isEmpty()) return
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RotuloDeGrupo("A mano en el navegador")
        Tarjeta(radio = 16f, borde = c.ambar.al(0.4f), relleno = PaddingValues(horizontal = 14.dp, vertical = 12.dp), espacio = 10f) {
            v.aMano.forEach { m ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Texto(m.nombre, letra(15f, 600, c.tinta), Modifier.weight(1f), lineas = 1)
                    BotonSecundario("Volver al automático", alto = 40f) { nav.aviso.mostrar(control.volverAlAutomatico(m.ranura)) }
                }
            }
            Texto("Mientras lo juegas tú, la app no le cambia mapa, config, compras ni refino.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
        }
    }
}

/** Los perfiles de equipo (cada uno, sus cuentas): el que está en uso y «Cargar» en los otros. */
@Composable
fun PerfilesDeEquipo(v: VistaApp, control: ControlUi, nav: EstadoNav, rotulo: Boolean = true) {
    if (v.perfiles.isEmpty()) return
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (rotulo) RotuloDeGrupo("Perfiles de equipo")
        TarjetaLista {
            v.perfiles.forEachIndexed { i, pf ->
                if (i > 0) Separador()
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Texto(pf.nombre, letra(15f, 600, c.tinta), lineas = 1)
                        Texto(pf.detalle, letra(12.5f, 500, c.tinta3), lineas = 2)
                    }
                    if (pf.enUso) PildoraTexto("En uso", c.verde)
                    else BotonSecundario("Cargar", alto = 40f) { nav.aviso.mostrar(control.cargarPerfil(pf.id)) }
                }
            }
        }
    }
}

/** El cupón: el código y «Canjear». */
@Composable
fun Cupon(control: ControlUi, nav: EstadoNav, rotulo: Boolean = true) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (rotulo) RotuloDeGrupo("Cupón")
        var codigo by rememberSaveable { mutableStateOf("") }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).heightIn(min = 52.dp).background(c.superficie, redondo(14f)).marco(c.bordeFuerte, redondo(14f))
                .padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                CampoDeTexto(codigo, "Escribe el código", Modifier.fillMaxWidth(), letra(14.5f, 500, c.tinta),
                    teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done)) { codigo = it }
            }
            Box(Modifier.fillMaxHeight().presionable {
                val r = control.canjearCupon(codigo.trim())
                nav.aviso.mostrar(r)
                // Solo si se manda a canjear (v1.336): sin conectar o mal escrito, sigue ahí para reintentarlo o corregirlo (antes se borraba igual).
                if (r?.startsWith("Canjeando") == true) codigo = ""
            }
                .background(c.boton, redondo(14f)).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Texto("Canjear", letra(14f, 600, c.sobreBoton), lineas = 1)
            }
        }
    }
}

/** Los ajustes de antes (cada uno en su hoja, con su panel de siempre). */
@Composable
fun MasAjustes(nav: EstadoNav) {
    val c = ro
    TarjetaLista {
        Avanzado.entries.forEachIndexed { i, a ->
            if (i > 0) Separador()
            Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).filaTocable { nav.avanzado = a }.padding(start = 14.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icono(a.icono, c.tinta2, 19f)
                Texto(a.titulo, letra(14.5f, 500, c.tinta), Modifier.weight(1f), lineas = 1)
                Icono("chevron-right", c.tinta3, 15f, trazo = 2.4f)
            }
        }
    }
}

/** «Desconectar a todos» (con la app conectada) y la versión. */
@Composable
fun BotonDesconectar(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    if (v.activa) {
        BotonDelineado("Desconectar a todos", Modifier.fillMaxWidth().padding(top = 6.dp), color = c.rojo, borde = c.rojo.al(0.5f), alto = 50f, tam = 14f) {
            nav.cuentas = false
            nav.aviso.mostrar(control.desconectar())
        }
    }
    if (v.version.isNotBlank()) Centrado { Texto("RO Idle · v${v.version}", letra(12f, 500, c.apagado), lineas = 1) }
}

/**
 * Las versiones nuevas de la app (v1.204): el estado, «Actualizar sola», la llave de GitHub (el repositorio es privado: sin ella no se
 * ven las Releases) y el botón para buscar o instalar ya.
 */
@Composable
fun Actualizaciones(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val u = v.actualizacion
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RotuloDeGrupo("Actualizaciones")
        TarjetaLista {
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icono(if (u.nueva != null) "arrow-up" else "refresh-cw", if (u.nueva != null) c.verde else c.tinta2, 21f)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Texto(if (u.nueva != null) "Hay una nueva: v${u.nueva}" else "RO Idle" + (if (v.version.isNotBlank()) " v${v.version}" else ""),
                        letra(15f, 600, if (u.nueva != null) c.verde else c.tinta), lineas = 1)
                    if (u.estado.isNotBlank()) Texto(u.estado, letra(12f, 500, c.tinta3, alto = 1.35f))
                }
            }
            Separador()
            FilaInterruptor("Actualizar sola", u.sola) { nav.aviso.mostrar(control.actualizarSola(it)) }
            Separador()
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { nav.aviso.mostrar(control.llaveDeGitHub()) }.padding(start = 14.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Texto("Llave de GitHub", letra(14.5f, 500, c.tinta), Modifier.weight(1f), lineas = 1)
                Texto(if (u.conLlave) "Guardada · cambiar" else "Falta · ponerla", letra(13f, 600, if (u.conLlave) c.tinta3 else c.ambar), lineas = 1)
                Icono("chevron-right", c.tinta3, 15f, trazo = 2.4f)
            }
        }
        when {
            u.ocupada -> BotonSecundario(if (u.nueva != null) "Bajando la v${u.nueva}…" else "Buscando…", Modifier.fillMaxWidth(), alto = 46f) { }
            u.nueva != null -> BotonPrincipal("Actualizar a v${u.nueva}", Modifier.fillMaxWidth(), alto = 50f, tam = 14.5f) { nav.aviso.mostrar(control.instalarActualizacion()) }
            else -> BotonSecundario("Buscar ahora", Modifier.fillMaxWidth(), alto = 46f, icono = "refresh-cw") { nav.aviso.mostrar(control.buscarActualizacion()) }
        }
    }
}

/** La hoja de un panel de antes (grupo, ajustes, diagnóstico): título, cerrar y el panel. */
@Composable
fun HojaAvanzada(a: Avanzado, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)) {
            TituloOrnamental(a.titulo, 24f) {
                BotonIcono("x", borde = c.borde, color = c.tinta, descripcion = "Cerrar") { nav.avanzado = null }
            }
        }
        // El modo y cada interruptor están en un solo lugar (v1.204): aquí solo el camino hasta allí.
        if (a == Avanzado.AUTOPILOTO) {
            // Sin conectar no hay pestañas (v1.336): «Ir a Ajustes» cerraba las hojas sin llevar a ningún lado y la app abría en Ajustes al conectar.
            val conPestanas = control.vista.let { it.activa || it.personajes.isNotEmpty() }
            Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).fillMaxWidth().background(c.superficie, redondo(14f))
                .marco(c.borde, redondo(14f)).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Texto("El modo y lo que se enciende y se apaga están en Ajustes › Lo que hace solo" + if (conPestanas) "." else ", al conectar.",
                    letra(13f, 500, c.tinta2, alto = 1.35f), Modifier.weight(1f))
                if (conPestanas) BotonSecundario("Ir a Ajustes", alto = 40f) { nav.avanzado = null; nav.cuentas = false; nav.ir(Pestana.AJUSTES) }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { control.PanelAvanzado(a) }
    }
}
