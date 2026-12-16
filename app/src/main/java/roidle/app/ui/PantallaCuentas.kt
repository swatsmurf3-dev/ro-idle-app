package roidle.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
    GRUPO("Grupo y acompañantes", "users"),
    /** Cómo va, lo que propone («Hazlo») y los límites. Sin interruptores (v1.204): esos están solo en Bot › Lo que hace la app. */
    AUTOPILOTO("Autopiloto: cómo va y límites", "sliders-horizontal"),
    MISIONES("Misiones e historia", "scroll-text"),
    PROGRESION("Objetivos y progresión", "trophy"),
    BUILDS("Guía de builds", "book-open"),
    VENTA("Reglas de venta", "coins"),
    PERFILES("Guardar y editar perfiles", "list"),
    DIAGNOSTICO("Diagnóstico", "stethoscope"),
}

/** Cuentas (engranaje de la cabecera): las cuentas, los perfiles de equipo, el cupón y desconectar. */
@Composable
fun PantallaCuentas(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val scroll = rememberScrollState()
    LaunchedEffect(Unit) { scroll.scrollTo(0) }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TituloOrnamental("Cuentas") {
            BotonIcono("x", borde = c.borde, color = c.tinta, descripcion = "Cerrar") { nav.cuentas = false }
        }
        // Al tocar una cuenta, su usuario, su contraseña y su personaje, cada uno se copia con un toque (v1.261).
        TarjetaLista {
            v.cuentas.forEach { cu ->
                val esta = nav.cuentaAbierta == cu.clave
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).filaTocable { nav.cuentaAbierta = if (esta) null else cu.clave }.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icono(cu.icono, c.oro, 22f)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Texto(cu.nombre, nunito(15f, 800, c.tinta), lineas = 1)
                        Texto(cu.rol, nunito(12f, 700, c.tinta3), lineas = 1)
                    }
                    Box(Modifier.size(9.dp).background(if (cu.conectada) c.verde else c.apagado2, CircleShape))
                    Icono(if (esta) "chevron-up" else "chevron-down", c.tinta3, 16f)
                }
                if (esta) {
                    val cr = remember(cu.clave) { control.credencialesDe(cu.clave) }
                    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (cr == null) Texto("No encontré sus datos guardados.", nunito(13f, 700, c.tinta3))
                        else {
                            DatoCopiable("Usuario", cr.usuario, "Copiado el usuario ${cr.usuario}.", control, nav)
                            DatoCopiable("Contraseña", cr.contrasena, "Copiada la contraseña de ${cr.usuario}.", control, nav, sensible = true)
                            if (cr.personaje.isNotBlank()) DatoCopiable("Personaje", cr.personaje, "Copiado el personaje ${cr.personaje}.", control, nav)
                        }
                    }
                }
                Separador()
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { nav.aviso.mostrar(control.agregarCuenta()) },
                contentAlignment = Alignment.Center) {
                Texto("+ Agregar cuenta", nunito(14f, 800, c.oro), lineas = 1)
            }
        }
        GuardarCuentas(control, nav, remember(v.cuentas, control.cuentasCreadas.size) { control.resumenDeCuentas() })
        if (v.aMano.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RotuloDeGrupo("A mano en el navegador")
                Tarjeta(radio = 16f, borde = c.ambar.al(0.4f), relleno = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 12.dp), espacio = 10f) {
                    v.aMano.forEach { m ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Texto(m.nombre, nunito(15f, 800, c.tinta), Modifier.weight(1f), lineas = 1)
                            BotonSecundario("Volver al automático", relleno = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 9.dp)) {
                                nav.aviso.mostrar(control.volverAlAutomatico(m.ranura))
                            }
                        }
                    }
                    Texto("Mientras lo juegas tú, la app no le cambia mapa, config, compras ni refino.", nunito(12.5f, 700, c.tinta3, alto = 1.4f))
                }
            }
        }
        if (v.perfiles.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RotuloDeGrupo("Perfiles de equipo")
                v.perfiles.forEach { pf ->
                    Row(Modifier.fillMaxWidth().background(c.superficie, redondo(16f)).marco(if (pf.enUso) c.oro.al(0.4f) else c.borde, redondo(16f))
                        .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Texto(pf.nombre, nunito(15f, 800, c.tinta), lineas = 1)
                            Texto(pf.detalle, nunito(12f, 700, c.tinta3), lineas = 1)
                        }
                        if (pf.enUso) Texto("● En uso", nunito(12f, 800, c.verde), lineas = 1)
                        else BotonSecundario("Cargar", relleno = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 9.dp)) {
                            nav.aviso.mostrar(control.cargarPerfil(pf.id))
                        }
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RotuloDeGrupo("Cupón")
            var codigo by rememberSaveable { mutableStateOf("") }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).heightIn(min = 52.dp).background(c.superficie, redondo(14f)).marco(c.bordeFuerte, redondo(14f))
                    .padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                    CampoDeTexto(codigo, "Escribe el código", Modifier.fillMaxWidth(), nunito(14.5f, 700, c.tinta),
                        teclado = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done)) { codigo = it }
                }
                Box(Modifier.fillMaxHeight().presionable { nav.aviso.mostrar(control.canjearCupon(codigo.trim())); if (codigo.isNotBlank()) codigo = "" }
                    .background(c.oro, redondo(14f)).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Texto("Canjear", nunito(14f, 800, c.sobreOro), lineas = 1)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RotuloDeGrupo("Más ajustes")
            TarjetaLista {
                Avanzado.entries.forEach { a ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).filaTocable { nav.avanzado = a }.padding(start = 14.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icono(a.icono, c.tinta2, 20f)
                        Texto(a.titulo, nunito(14.5f, 700, c.tinta), Modifier.weight(1f), lineas = 1)
                        Icono("chevron-right", c.apagado2, 14f, trazo = 2.5f)
                    }
                    Separador()
                }
            }
        }
        Actualizaciones(v, control, nav)
        if (v.activa) {
            BotonDelineado("Desconectar a todos", Modifier.fillMaxWidth().padding(top = 6.dp), color = c.rojo, borde = c.rojo.al(0.5f), alto = 50f, tam = 14f) {
                nav.cuentas = false
                nav.aviso.mostrar(control.desconectar())
            }
        }
        if (v.version.isNotBlank()) Centrado { Texto("RO Idle · v${v.version}", nunito(12f, 700, c.apagado), lineas = 1) }
    }
}

/**
 * Las versiones nuevas de la app (v1.204): el estado, «Actualizar sola», la llave de GitHub (el repositorio es privado: sin ella no se
 * ven las Releases) y el botón para buscar o instalar ya.
 */
@Composable
private fun Actualizaciones(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val u = v.actualizacion
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RotuloDeGrupo("Actualizaciones")
        TarjetaLista {
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icono(if (u.nueva != null) "arrow-up" else "refresh-cw", if (u.nueva != null) c.verde else c.oro, 22f)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Texto(if (u.nueva != null) "Hay una nueva: v${u.nueva}" else "RO Idle" + (if (v.version.isNotBlank()) " v${v.version}" else ""),
                        nunito(15f, 800, if (u.nueva != null) c.verde else c.tinta), lineas = 1)
                    if (u.estado.isNotBlank()) Texto(u.estado, nunito(12f, 700, c.tinta3, alto = 1.35f))
                }
            }
            Separador()
            FilaInterruptor("Actualizar sola", u.sola) { nav.aviso.mostrar(control.actualizarSola(it)) }
            Separador()
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { nav.aviso.mostrar(control.llaveDeGitHub()) }.padding(start = 14.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Texto("Llave de GitHub", nunito(14.5f, 700, c.tinta), Modifier.weight(1f), lineas = 1)
                Texto(if (u.conLlave) "Guardada · cambiar" else "Falta · ponerla", nunito(13f, 800, if (u.conLlave) c.tinta3 else c.ambar), lineas = 1)
                Icono("chevron-right", c.apagado2, 14f, trazo = 2.5f)
            }
        }
        when {
            u.ocupada -> BotonSecundario(if (u.nueva != null) "Bajando la v${u.nueva}…" else "Buscando…", Modifier.fillMaxWidth(), alto = 46f) { }
            u.nueva != null -> BotonOro("Actualizar a v${u.nueva}", Modifier.fillMaxWidth(), alto = 50f, tam = 14.5f) { nav.aviso.mostrar(control.instalarActualizacion()) }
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
            Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).fillMaxWidth().background(c.superficie, redondo(14f))
                .marco(c.oro.al(0.35f), redondo(14f)).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Texto("Lo que se enciende y se apaga está en Bot › Lo que hace la app.", nunito(13f, 700, c.tinta2, alto = 1.35f), Modifier.weight(1f))
                BotonSecundario("Ir a Bot", relleno = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                    nav.avanzado = null; nav.cuentas = false; nav.seccionBot = 0; nav.ir(Pestana.BOT)
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { control.PanelAvanzado(a) }
    }
}
