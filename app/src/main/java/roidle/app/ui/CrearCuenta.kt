package roidle.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/**
 * «Crear cuenta» de la pantalla de inicio (v1.259): los datos que inventa la app (o los tuyos), tu correo (el juego pide uno de verdad;
 * la app lo recuerda), el personaje, dónde va a quedar y «Crear la cuenta en el juego». Después, cómo va el personaje y dónde quedó.
 * Al abrirla sin ninguna en curso, la app inventa una.
 */
@Composable
fun TarjetaCrearCuenta(control: ControlUi, nav: EstadoNav, modifier: Modifier, alCerrar: () -> Unit) {
    val c = ro
    val v = control.cuentaNueva
    LaunchedEffect(v == null) { if (v == null) nav.aviso.mostrar(control.generarCuenta(false)) }
    Tarjeta(modifier, radio = 20f, degradado = true, borde = c.acento.al(0.35f), relleno = PaddingValues(16.dp), espacio = 12f) {
        TituloOrnamental("Crear cuenta", 22f) {
            Box(Modifier.size(36.dp).presionable(0.92f, alTocar = alCerrar), contentAlignment = Alignment.Center) {
                Icono("x", c.tinta3, 18f, descripcion = "Cerrar")
            }
        }
        when {
            v == null -> Texto("Inventando los datos…", letra(13f, 500, c.tinta2))
            v.estado == EstadoCuentaNueva.BORRADOR -> Borrador(control, nav, v)
            else -> YaCreada(control, nav, v)
        }
    }
}

/** Los datos, todavía sin mandar: se pueden cambiar a mano (se guardan al momento) o inventar otros. */
@Composable
private fun ColumnScope.Borrador(control: ControlUi, nav: EstadoNav, v: CuentaNuevaVista) {
    val c = ro
    var d by remember(v.id) { mutableStateOf(v) }
    fun cambiar(n: CuentaNuevaVista) { d = n; control.cambiarCuentaNueva(n) }
    val rechazo = control.revisarCuentaNueva(d)
    // La contraseña inventada está a la vista: sin capturas de pantalla mientras tanto (v1.267).
    ProtegerDeCapturas()

    Texto("La app inventa el nombre, el teléfono, el usuario, la contraseña y el personaje, y los guarda en el teléfono. El teléfono es " +
        "de ejemplo: no es de nadie.", letra(13f, 500, c.tinta2, alto = 1.4f))
    BotonSecundario("Generar otros datos", Modifier.fillMaxWidth(), alto = 44f, icono = "dices") {
        nav.aviso.mostrar(control.generarCuenta(d.femenino))
    }
    if (v.aviso.isNotBlank()) {
        Caja(c.rojo, "circle-alert") {
            Texto("La página del juego dijo: «${v.aviso}». Cambia ese dato (o genera otros) y vuelve a crearla.", letra(13.5f, 500, c.tinta, alto = 1.4f))
        }
    }

    Texto("TU CORREO", rotulo(), Modifier.padding(top = 2.dp))
    Dato("mail", "Tu correo", d.correo, tipo = KeyboardType.Email, pista = "tucorreo@gmail.com") { cambiar(d.copy(correo = it)) }
    Texto("El juego pide uno de verdad: ahí te llega «Olvidé mi contraseña». Puede ser el mismo en todas tus cuentas; la app lo " +
        "recuerda.", letra(12.5f, 500, c.tinta3, alto = 1.4f))

    Texto("LA CUENTA", rotulo(), Modifier.padding(top = 2.dp))
    Dato("user", "Nombre y apellido", d.nombre) { cambiar(d.copy(nombre = it)) }
    Dato("phone", "Teléfono", d.telefono, tipo = KeyboardType.Phone) { cambiar(d.copy(telefono = it)) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Dato("log-in", "Usuario", d.usuario, Modifier.weight(1f), KeyboardType.Email) { cambiar(d.copy(usuario = it)) }
        Dato("key-round", "Contraseña", d.contrasena, Modifier.weight(1f), KeyboardType.Password) { cambiar(d.copy(contrasena = it)) }
    }

    Texto("SU PERSONAJE", rotulo(), Modifier.padding(top = 2.dp))
    Dato("sparkles", "Nombre del personaje", d.personaje) { cambiar(d.copy(personaje = it)) }
    ControlSegmentado(listOf("Masculino", "Femenino"), if (d.femenino) 1 else 0) { cambiar(d.copy(femenino = it == 1)) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("ESTILO DE CABELLO", rotulo(), lineas = 1)
            Selector("${d.peinado} de 29", alMenos = { cambiar(d.copy(peinado = if (d.peinado <= 1) 29 else d.peinado - 1)) },
                alMas = { cambiar(d.copy(peinado = if (d.peinado >= 29) 1 else d.peinado + 1)) })
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("COLOR DE CABELLO", rotulo(), lineas = 1)
            Selector("${d.color + 1} de 9", alMenos = { cambiar(d.copy(color = if (d.color <= 0) 8 else d.color - 1)) },
                alMas = { cambiar(d.copy(color = if (d.color >= 8) 0 else d.color + 1)) })
        }
    }

    if (rechazo != null) Texto(rechazo, letra(13f, 500, c.rojo, alto = 1.4f))
    if (v.destino.isNotBlank()) {
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono("info", c.acento, 16f, Modifier.padding(top = 2.dp))
            Texto(v.destino, letra(13f, 500, c.tinta2, alto = 1.4f), Modifier.weight(1f))
        }
    }
    BotonPrincipal("Crear la cuenta en el juego", Modifier.fillMaxWidth().alpha(if (rechazo == null) 1f else 0.45f), activo = rechazo == null) {
        nav.aviso.mostrar(control.crearCuenta())
    }
    Texto("Se abre la página del juego con todo escrito: tú tocas «Registrarme» (y marcas «Confirma que eres humano» si lo pide). Lo " +
        "demás lo hace la app: crea el personaje y lo pone a cazar.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
}

/** La cuenta ya está en el juego: el personaje (creándose, sin poder crearse o listo) y dónde quedó. */
@Composable
private fun ColumnScope.YaCreada(control: ControlUi, nav: EstadoNav, v: CuentaNuevaVista) {
    val c = ro
    Caja(c.verde, "check") {
        Texto(buildAnnotatedString {
            append("La cuenta ")
            withStyle(SpanStyle(color = c.tinta, fontWeight = FontWeight(800))) { append(v.usuario) }
            append(" ya está en el juego.")
        }, letra(14f, 500, c.tinta2, alto = 1.4f))
    }
    when (v.estado) {
        EstadoCuentaNueva.CREANDO_PERSONAJE -> {
            // El paso, como lo dice la sesión (la fila, el pedido, la revisión, el reintento), sin puntos repetidos (v1.260).
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icono("hourglass", c.acento, 16f, Modifier.padding(top = 2.dp))
                Texto("Creando a ${v.personaje}: ${v.paso.ifBlank { "empezando" }.trimEnd('.', '…', ' ').replaceFirstChar { it.lowercase() }}…",
                    letra(13.5f, 500, c.tinta2, alto = 1.4f), Modifier.weight(1f), lineas = 3)
            }
            Texto("Suele tardar unos segundos. Si tarda, aquí dice por qué. Puedes cancelar y crearlo después desde la lista, o crear otra " +
                "cuenta mientras tanto.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val relleno = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                BotonSecundario("Cancelar", Modifier.weight(1f), alto = 44f, relleno = relleno, icono = "x") { control.cancelarCreacionDeCuentaNueva() }
                BotonSecundario("Crear otra cuenta", Modifier.weight(1f), alto = 44f, relleno = relleno, icono = "user-plus") {
                    nav.aviso.mostrar(control.generarCuenta(v.femenino))
                }
            }
        }
        EstadoCuentaNueva.SIN_PERSONAJE -> {
            Caja(c.ambar, "circle-alert") { Texto(v.aviso, letra(13.5f, 500, c.tinta, alto = 1.4f)) }
            if (v.nombreEnUso) BotonPrincipal("Probar con otro nombre", Modifier.fillMaxWidth()) {
                nav.aviso.mostrar(control.crearPersonajeDeCuentaNueva(v.id, otroNombre = true))
            }
            BotonSecundario("Crear a ${v.personaje} otra vez", Modifier.fillMaxWidth(), alto = 44f, icono = "refresh-cw") {
                nav.aviso.mostrar(control.crearPersonajeDeCuentaNueva(v.id))
            }
            // v1.260: antes, con una cuenta sin personaje, no había cómo empezar otra.
            BotonSecundario("Crear otra cuenta", Modifier.fillMaxWidth(), alto = 44f, icono = "user-plus") {
                nav.aviso.mostrar(control.generarCuenta(v.femenino))
            }
        }
        else -> {
            Caja(c.acento, "sparkles") {
                Texto(buildAnnotatedString {
                    withStyle(SpanStyle(color = c.tinta, fontWeight = FontWeight(800))) { append(v.personaje) }
                    append(" ya está en ella, de Principiante en el nivel 1. ${v.destino}")
                }, letra(14f, 500, c.tinta2, alto = 1.4f))
            }
            BotonPrincipal("Crear otra cuenta", Modifier.fillMaxWidth()) { nav.aviso.mostrar(control.generarCuenta(v.femenino)) }
            Texto("Sus datos quedan abajo, en «Cuentas creadas con la app».", letra(12.5f, 500, c.tinta3, alto = 1.4f))
        }
    }
}

/**
 * Las cuentas que la app ya creó (la más nueva primero), con todos sus datos al tocarlas: copiarlos, usarlas para conectar o, si les
 * falta, crear su personaje.
 */
@Composable
fun CuentasCreadas(control: ControlUi, nav: EstadoNav, alUsar: (CuentaCreadaVista) -> Unit) {
    val c = ro
    val lista = control.cuentasCreadas
    if (lista.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Texto("CUENTAS CREADAS CON LA APP · ${lista.size}", rotulo(c.tinta3), Modifier.weight(1f).padding(start = 4.dp), lineas = 1)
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
                            if (x.personaje.isNotBlank()) BotonSecundario("Usarla", Modifier.weight(1f), alto = 42f, relleno = relleno, icono = "log-in") { alUsar(x) }
                            else if (!x.creando) BotonSecundario("Crear personaje", Modifier.weight(1f), alto = 42f, relleno = relleno, icono = "sparkles") {
                                nav.crearCuenta = true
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
private fun Dato(icono: String, rotulo: String, valor: String, modifier: Modifier = Modifier.fillMaxWidth(), tipo: KeyboardType = KeyboardType.Text,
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
private fun Caja(color: Color, icono: String, contenido: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().background(color.al(0.1f), redondo(14f)).marco(color.al(0.4f), redondo(14f))
        .padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icono(icono, color, 18f, Modifier.padding(top = 1.dp))
        Box(Modifier.weight(1f)) { contenido() }
    }
}
