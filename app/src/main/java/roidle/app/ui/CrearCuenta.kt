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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * Las cuentas que la app ya creó (la más nueva primero), con todos sus datos al tocarlas: copiarlos, ponerlas en la app (v1.393: con un toque) o, si
 * les falta, crear su personaje. Plegadas hasta que las abras (v1.393).
 */
@Composable
fun CuentasCreadas(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val lista = control.cuentasCreadas
    if (lista.isEmpty()) return
    var desplegadas by rememberSaveable { mutableStateOf(false) }
    val abiertas = desplegadas || nav.cuentaCreadaAbierta != 0L
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).presionable(0.98f) { desplegadas = !abiertas; nav.cuentaCreadaAbierta = 0L }.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("Cuentas creadas con la app · ${lista.size}", letra(13.5f, 600, c.tinta2), Modifier.weight(1f), lineas = 1)
            Icono(if (abiertas) "chevron-up" else "chevron-down", c.tinta3, 18f)
        }
        if (!abiertas) return@Column
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            // Todas las cuentas de la app (también la principal y las acompañantes), en lista; la tabla, en Cuentas (v1.261).
            Row(Modifier.heightIn(min = 36.dp).presionable(0.95f) {
                nav.aviso.mostrar(control.copiarCuentas(tabla = false)?.let { if (it.startsWith("Copiad")) "$it Para una hoja de cálculo: ⚙ › Guardar tus cuentas › Como tabla." else it })
            }.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icono("copy", c.acento, 14f)
                Texto("Copiar todas", letra(13f, 600, c.acento), lineas = 1)
            }
        }
        TarjetaLista {
            lista.forEachIndexed { i, x ->
                if (i > 0) Separador()
                val esta = nav.cuentaCreadaAbierta == x.id
                // Su clase y su nivel de la última vez que entró (v1.377).
                val q = remember(x) { if (x.personaje.isBlank()) null else control.quienEs(x.usuario, x.personaje) }
                Row(Modifier.fillMaxWidth().presionable(0.98f) { nav.cuentaCreadaAbierta = if (esta) 0L else x.id }.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(36.dp).background(c.acento.al(0.13f), CircleShape), contentAlignment = Alignment.Center) {
                        Icono(q?.icono ?: "user-plus", c.acento, 17f)
                    }
                    // Por su personaje, con su clase y su nivel (v1.377); sin él todavía, por su usuario.
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Texto(q?.nombre ?: x.usuario, letra(15f, 600, c.tinta), lineas = 1)
                        Texto(listOfNotNull(q?.detalle?.ifBlank { null }, x.usuario.takeIf { q != null }, x.donde, x.cuando).joinToString(" · "),
                            letra(12.5f, 500, when { x.personaje.isNotBlank() -> c.tinta3; x.creando -> c.acento; else -> c.ambar }), lineas = 2)
                    }
                    Icono(if (esta) "chevron-up" else "chevron-down", c.tinta3, 18f)
                }
                if (esta) {
                    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        // Cada dato se copia con un toque (v1.261); la contraseña, marcada como sensible.
                        DatoCopiable("Usuario", x.usuario, "Copiado el usuario ${x.usuario}.", control, nav)
                        DatoCopiable("Contraseña", x.contrasena, "Copiada la contraseña de ${x.usuario}.", control, nav, sensible = true)
                        if (x.personaje.isNotBlank()) DatoCopiable("Personaje", x.personaje, "Copiado el personaje ${x.personaje}.", control, nav)
                        DatoCopiable("Nombre", x.nombre, "Copiado el nombre de ${x.usuario}.", control, nav)
                        DatoCopiable("Teléfono", x.telefono, "Copiado el teléfono de ${x.usuario}.", control, nav)
                        DatoCopiable("Correo", x.correo, "Copiado el correo de ${x.usuario}.", control, nav)
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val relleno = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            BotonSecundario("Copiar todo", Modifier.weight(1f), alto = 42f, relleno = relleno, icono = "copy") {
                                nav.aviso.mostrar(control.copiarCuentaCreada(x.id))
                            }
                            if (x.personaje.isNotBlank()) {
                                // En la app ya se usa; si no, un toque la pone (v1.393: antes iba a los campos de arriba y había que tocar otro botón).
                                if (v.sinUsar.any { it.usuario.equals(x.usuario.trim(), ignoreCase = true) })
                                    BotonSecundario("Usarla", Modifier.weight(1f), alto = 42f, relleno = relleno, icono = "log-in") { nav.usarCuenta(v, control, x.usuario) }
                            }
                            else if (!x.creando) BotonSecundario("Crear personaje", Modifier.weight(1f), alto = 42f, relleno = relleno, icono = "sparkles") {
                                nav.crearEn = null; nav.crear = PasoDeCrear.CUENTA
                                nav.aviso.mostrar(control.crearPersonajeDeCuentaNueva(x.id))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Un dato de la cuenta para escribir: su ícono, su nombre y lo escrito. */
@Composable
internal fun Dato(icono: String, rotulo: String, valor: String, modifier: Modifier = Modifier.fillMaxWidth(), tipo: KeyboardType = KeyboardType.Text,
                 pista: String = rotulo, alCambiar: (String) -> Unit) {
    val c = ro
    Row(modifier.heightIn(min = 58.dp).background(c.superficie, redondo(14f)).marco(c.bordeFuerte, redondo(14f))
        .padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icono(icono, c.tinta3, 16f)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Texto(rotulo, letra(11.5f, 500, c.tinta3), lineas = 1)
            CampoDeTexto(valor, pista, Modifier.fillMaxWidth(), letra(14.5f, 500, c.tinta),
                teclado = KeyboardOptions(keyboardType = tipo, imeAction = ImeAction.Next), alCambiar = alCambiar)
        }
    }
}

/** Un recuadro de [color] con su ícono: lo que pasó (bien, a medias o mal). */
@Composable
internal fun Caja(color: Color, icono: String, contenido: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().background(color.al(0.1f), redondo(14f)).marco(color.al(0.4f), redondo(14f))
        .padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icono(icono, color, 18f, Modifier.padding(top = 1.dp))
        Box(Modifier.weight(1f)) { contenido() }
    }
}
