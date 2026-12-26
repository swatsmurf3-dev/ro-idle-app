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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Copiar y pegar las cuentas (v1.261): cada dato con un toque, todas juntas y en orden (lista o tabla), y lo copiado de vuelta a los campos.

/** Un dato guardado que se copia con un toque: su nombre, el valor y el ícono de copiar. [aviso]: lo que dice al copiarlo. */
@Composable
fun DatoCopiable(rotulo: String, valor: String, aviso: String, control: ControlUi, nav: EstadoNav, sensible: Boolean = false) {
    val c = ro
    // Una contraseña a la vista: sin capturas de pantalla mientras se ve (v1.267).
    ProtegerDeCapturas(sensible)
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).presionable(0.98f) { nav.aviso.mostrar(control.copiarDato(valor, aviso, sensible)) },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Texto(rotulo, letra(12.5f, 500, c.tinta3), Modifier.width(84.dp), lineas = 1)
        Texto(valor, letra(13.5f, 500, c.tinta), Modifier.weight(1f), lineas = 2)
        Icono("copy", c.acento, 15f, descripcion = "Copiar ${rotulo.lowercase()}")
    }
}

/** Cuántas se ven en «Guardar tus cuentas» (al copiar van todas). */
private const val CUENTAS_A_LA_VISTA = 8

/**
 * «Guardar tus cuentas»: el usuario, la contraseña y el personaje (con su clase y su nivel; v1.377) de todas las cuentas que conoce la app, en
 * orden. La lista, para las notas; la tabla, para una hoja de cálculo. Arriba, cuántas son y cada una por su personaje.
 */
@Composable
fun GuardarCuentas(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val (resumen, cuentas) = remember(v.cuentas, v.perfiles, control.cuentasCreadas) { control.resumenDeCuentas() to control.cuentasParaCopiar() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RotuloDeGrupo("Guardar tus cuentas")
        Tarjeta(radio = 16f, relleno = PaddingValues(horizontal = 14.dp, vertical = 14.dp), espacio = 12f) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(36.dp).background(c.acento.al(0.13f), CircleShape), contentAlignment = Alignment.Center) { Icono("key-round", c.acento, 17f) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Texto(resumen.ifBlank { "Todavía no hay cuentas guardadas" }, letra(14.5f, 600, c.tinta, alto = 1.3f))
                    Texto("Copia el usuario, la contraseña y el personaje de cada una, con su clase y su nivel, para guardarlos donde quieras.",
                        letra(12.5f, 500, c.tinta3, alto = 1.4f))
                }
            }
            if (cuentas.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                RenglonesDeCuentas(cuentas.take(CUENTAS_A_LA_VISTA))
                if (cuentas.size > CUENTAS_A_LA_VISTA) Texto("y ${cuentas.size - CUENTAS_A_LA_VISTA} más", letra(12.5f, 500, c.tinta3), Modifier.padding(start = 22.dp), lineas = 1)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val relleno = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                BotonSecundario("Como lista", Modifier.weight(1f), alto = 44f, relleno = relleno, icono = "list") {
                    nav.aviso.mostrar(control.copiarCuentas(tabla = false))
                }
                BotonSecundario("Como tabla", Modifier.weight(1f), alto = 44f, relleno = relleno, icono = "sheet") {
                    nav.aviso.mostrar(control.copiarCuentas(tabla = true))
                }
            }
            Texto("La lista va a tus notas; la tabla, a una hoja de cálculo, con cada dato en su columna. Las dos llevan las contraseñas: " +
                "guárdalas en un lugar privado.", letra(12f, 500, c.tinta3, alto = 1.4f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icono("clipboard-paste", c.tinta3, 14f, Modifier.padding(top = 2.dp))
                Texto("Para usar una que guardaste: cópiala y toca «Pegar», junto a «Usuario del juego» en la pantalla de inicio o en «Agregar " +
                    "cuenta».", letra(12f, 500, c.tinta3, alto = 1.4f), Modifier.weight(1f))
            }
        }
    }
}

/** Las cuentas que había en lo copiado, cada una por su personaje (v1.377), para elegir cuál poner en los campos ([alElegir]); [alCerrar] la esconde. */
@Composable
fun ElegirCopiada(copiadas: List<CredencialVista>, control: ControlUi, alElegir: (CredencialVista) -> Unit, alCerrar: () -> Unit) {
    val c = ro
    Column(Modifier.fillMaxWidth().background(c.superficie, redondo(14f)).marco(c.acento.al(0.45f), redondo(14f))) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono("clipboard-paste", c.acento, 16f)
            Texto("En lo copiado hay ${copiadas.size} cuentas: ¿cuál pongo?", letra(13.5f, 600, c.tinta), Modifier.weight(1f), lineas = 2)
            Box(Modifier.size(44.dp).presionable(0.92f, alTocar = alCerrar), contentAlignment = Alignment.Center) {
                Icono("x", c.tinta2, 16f, descripcion = "Cerrar")
            }
        }
        copiadas.forEach { x ->
            val q = remember(x) { control.quienEs(x.usuario, x.personaje) }
            Separador()
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { alElegir(x) }.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icono(q.icono, c.acento, 16f)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Texto(q.nombre, letra(14.5f, 600, c.tinta), lineas = 1)
                    // Sin saber todavía quién es, su usuario arriba y con qué personaje entra.
                    Texto(if (q.nombre == x.usuario) x.personaje.trim().toIntOrNull()?.let { "El personaje del espacio $it" } ?: "El primer personaje de la cuenta"
                        else listOf(q.detalle, x.usuario).filter { it.isNotBlank() }.joinToString(" · "), letra(12f, 500, c.tinta3), lineas = 1)
                }
                Icono("chevron-right", c.apagado2, 14f, trazo = 2.5f)
            }
        }
    }
}
