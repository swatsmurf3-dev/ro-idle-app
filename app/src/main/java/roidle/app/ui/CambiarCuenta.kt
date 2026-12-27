package roidle.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Cambiar una cuenta por otra (v1.393; Angel: «si son varias cuentas o diferentes mejor dicho es muy revuelto quitar una y luego otra a veces se
 * confunde»). [sale] ([CuentaEnGruposVista.id]): se eligió la que sale y falta quién entra («Cambiar por otra cuenta», en su hoja). [entra] (su usuario):
 * se eligió la que entra y falta por cuál, con los seis lugares ocupados («Usar», en las guardadas).
 */
data class CambioDeCuenta(val sale: String? = null, val entra: String? = null)

/** Las cuentas que la app conoce y no usa, cada una con «Usar» (v1.393): las que guardaste al sacarlas, las creadas con la app y las de los perfiles. */
@Composable
fun GuardadasSinUsar(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    if (v.sinUsar.isEmpty()) return
    val c = ro
    TarjetaLista {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(34.dp).background(c.tinta3.al(0.14f), redondo(9f)), contentAlignment = Alignment.Center) { Icono("key-round", c.tinta2, 17f) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto("Guardadas, sin usar", letra(15f, 700, c.tinta), lineas = 1)
                Texto("Con sus datos: «Usar» las pone en la app.", letra(12.5f, 500, c.tinta3), lineas = 2)
            }
        }
        v.sinUsar.forEach { x ->
            Separador()
            Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icono(x.quien.icono, c.tinta2, 17f)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Texto(x.quien.nombre, letra(14.5f, 600, c.tinta), lineas = 1)
                    val detalle = listOf(x.quien.detalle, x.origen).filter { it.isNotBlank() }.joinToString(" · ")
                    if (detalle.isNotEmpty()) Texto(detalle, letra(12.5f, 500, c.tinta3), lineas = 2)
                }
                if (x.borrable) Box(Modifier.size(40.dp).presionable(0.92f) { nav.aviso.mostrar(control.borrarGuardada(x.usuario)) }, contentAlignment = Alignment.Center) {
                    Icono("trash-2", c.tinta3, 17f, descripcion = "Borrar ${x.quien.nombre}")
                }
                BotonSecundario("Usar", Modifier.semantics { contentDescription = "Usar ${x.quien.nombre}" }, alto = 38f,
                    relleno = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) { nav.usarCuenta(v, control, x.usuario) }
            }
        }
    }
}

/** La hoja de [EstadoNav.cambio]; se cierra sola si la cuenta que salía o la que entraba ya no están. */
@Composable
fun HojaDelCambio(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val t = v.grupos
    val x = nav.cambio
    val sirve = x != null && t != null && (if (x.sale != null) t.cuentas.any { it.id == x.sale } else v.sinUsar.any { it.usuario == x.entra })
    LaunchedEffect(x, sirve) { if (x != null && !sirve) nav.cambio = null }
    // Lo último que mostró, para que no se vacíe mientras se cierra.
    val ultimo = remember { arrayOfNulls<Any>(1) }
    if (x != null && t != null && sirve) ultimo[0] = t.cuentas.firstOrNull { it.id == x.sale } ?: v.sinUsar.firstOrNull { it.usuario == x.entra }
    HojaInferior(abierta = sirve, alCerrar = { nav.cambio = null }) {
        when (val q = if (t == null) null else ultimo[0]) {
            is CuentaEnGruposVista -> QuienEntra(q, t!!, v, control, nav)
            is CuentaSinUsarVista -> PorCualEntra(q, t!!, control, nav)
        }
    }
}

/** Quién entra en lugar de [sale]: las sin usar, las de la app que juegan en otro lado (se cambian el lugar) u otra que se escribe. */
@Composable
private fun QuienEntra(sale: CuentaEnGruposVista, t: TusGruposVista, v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    fun elegir(entra: String) { nav.cambio = null; nav.aviso.mostrar(control.cambiarPorOtra(sale.id, entra)) }
    CuerpoDeHoja {
        TituloDelCambio("¿Quién entra por ${sale.nombre}?", "Toma su lugar: ${dondeJuega(sale, t)}" + if (sale.lider) ", y lo lleva." else ".", nav)
        if (v.sinUsar.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("GUARDADAS, SIN USAR", rotulo(), lineas = 1)
            TarjetaLista {
                v.sinUsar.forEachIndexed { i, x ->
                    if (i > 0) Separador()
                    FilaParaElegir(x.quien.icono, x.quien.nombre, listOf(x.quien.detalle, x.origen).filter { it.isNotBlank() }.joinToString(" · ")) { elegir(x.usuario) }
                }
            }
        }
        val otras = t.cuentas.filter { it.id != sale.id && it.grupo != sale.grupo }
        if (otras.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("YA EN LA APP: SE CAMBIAN EL LUGAR", rotulo(), lineas = 1)
            TarjetaLista {
                otras.forEachIndexed { i, x ->
                    if (i > 0) Separador()
                    FilaParaElegir(x.icono, x.nombre, listOf(x.clase, dondeJuega(x, t)).filter { it.isNotBlank() }.joinToString(" · ")) { elegir(x.id.substringBeforeLast('|')) }
                }
            }
        }
        TarjetaLista {
            FilaParaElegir("clipboard-paste", "Otra cuenta", "Escribe o pega su usuario y su contraseña") { nav.cambio = null; nav.aviso.mostrar(control.escribirOtra(sale.id)) }
        }
        Texto("${sale.nombre} queda guardada con sus datos, sin usar: vuelves a ponerla con un toque.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
    }
}

/** Con los seis lugares ocupados: por cuál de las de la app entra [entra]. */
@Composable
private fun PorCualEntra(entra: CuentaSinUsarVista, t: TusGruposVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    CuerpoDeHoja {
        TituloDelCambio("¿Por cuál entra ${entra.quien.nombre}?", "Los ${t.cuentas.size} lugares están ocupados: toca la que sale.", nav)
        TarjetaLista {
            t.cuentas.forEachIndexed { i, x ->
                if (i > 0) Separador()
                FilaParaElegir(x.icono, x.nombre, listOf(x.clase, dondeJuega(x, t)).filter { it.isNotBlank() }.joinToString(" · ")) {
                    nav.cambio = null; nav.aviso.mostrar(control.cambiarPorOtra(x.id, entra.usuario))
                }
            }
        }
        Texto("La que sale queda guardada con sus datos, sin usar.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
    }
}

/** «Grupo 1», «juega sola», «apagada». */
private fun dondeJuega(x: CuentaEnGruposVista, t: TusGruposVista): String = when (x.grupo) {
    TusGruposVista.SOLA -> "juega sola"
    TusGruposVista.APAGADA -> "apagada"
    else -> t.titulo(x.grupo)
}

@Composable
private fun TituloDelCambio(titulo: String, detalle: String, nav: EstadoNav) {
    val c = ro
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Texto(titulo, letra(18f, 700, c.tinta, alto = 1.25f), lineas = 2)
            Texto(detalle, letra(12.5f, 500, c.tinta3, alto = 1.35f))
        }
        BotonIcono("x", descripcion = "Cerrar") { nav.cambio = null }
    }
}

/** Una cuenta (u otra cosa) que se elige con un toque. */
@Composable
internal fun FilaParaElegir(icono: String, titulo: String, detalle: String, alTocar: () -> Unit) {
    val c = ro
    Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).filaTocable(alTocar = alTocar).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icono(icono, c.acento, 18f)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(titulo, letra(15f, 600, c.tinta), lineas = 1)
            if (detalle.isNotBlank()) Texto(detalle, letra(12.5f, 500, c.tinta3, alto = 1.3f), lineas = 2)
        }
        Icono("chevron-right", c.tinta3, 16f)
    }
}
