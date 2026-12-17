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

/**
 * «Guardar tus cuentas»: el usuario, la contraseña y el personaje de todas las cuentas que conoce la app, en orden. La lista, para las
 * notas; la tabla, para una hoja de cálculo. [resumen]: cuántas y cuáles.
 */
@Composable
fun GuardarCuentas(control: ControlUi, nav: EstadoNav, resumen: String) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RotuloDeGrupo("Guardar tus cuentas")
        Tarjeta(radio = 16f, relleno = PaddingValues(horizontal = 14.dp, vertical = 14.dp), espacio = 12f) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(36.dp).background(c.acento.al(0.13f), CircleShape), contentAlignment = Alignment.Center) { Icono("key-round", c.acento, 17f) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Texto(resumen.ifBlank { "Todavía no hay cuentas guardadas" }, letra(14.5f, 600, c.tinta, alto = 1.3f))
                    Texto("Copia el usuario, la contraseña y el personaje de cada una, en orden, para guardarlos donde quieras.",
                        letra(12.5f, 500, c.tinta3, alto = 1.4f))
                }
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

/** Las cuentas que había en lo copiado, para elegir cuál poner en los campos ([alElegir]); [alCerrar] la esconde. */
@Composable
fun ElegirCopiada(copiadas: List<CredencialVista>, alElegir: (CredencialVista) -> Unit, alCerrar: () -> Unit) {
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
            Separador()
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { alElegir(x) }.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icono("user", c.acento, 16f)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Texto(x.usuario, letra(14.5f, 600, c.tinta), lineas = 1)
                    Texto(x.personaje.ifBlank { "El primer personaje de la cuenta" }, letra(12f, 500, c.tinta3), lineas = 1)
                }
                Icono("chevron-right", c.apagado2, 14f, trazo = 2.5f)
            }
        }
    }
}
