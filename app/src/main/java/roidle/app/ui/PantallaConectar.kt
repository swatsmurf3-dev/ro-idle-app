package roidle.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * Conectar (todavía sin diseño propio): lo mismo de antes con el estilo nuevo. Usuario, contraseña y personaje, «Conectar» y, si hay
 * acompañantes guardados, conectarlos con el líder en el navegador.
 */
@Composable
fun PantallaConectar(control: ControlUi, nav: EstadoNav) {
    val c = ro
    val v = control.vista
    val guardados = remember { control.datosDeConexion() }
    var usuario by rememberSaveable { mutableStateOf(guardados.usuario) }
    var contrasena by rememberSaveable { mutableStateOf(guardados.contrasena) }
    var personaje by rememberSaveable { mutableStateOf(guardados.personaje) }
    var ver by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to c.fondoBrillo, 0.42f to c.fondo))) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Texto(if (v.version.isNotBlank()) "v${v.version}" else "", nunito(12f, 700, c.apagado), Modifier.weight(1f), lineas = 1)
                Box(Modifier.size(46.dp).presionable(0.92f) { nav.cuentas = true }.background(c.superficie, redondo(14f)).marco(c.borde, redondo(14f)),
                    contentAlignment = Alignment.Center) {
                    Icono("settings", c.tinta2, 20f, descripcion = "Cuentas")
                }
            }
            Column(Modifier.padding(top = 18.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TituloOrnamental("RO Idle", 32f)
                Texto("Conecta tu cuenta y el grupo caza solo.", nunito(14f, 700, c.tinta2), Modifier.padding(horizontal = 4.dp))
            }
            Tarjeta(radio = 20f, degradado = true, borde = c.oro.al(0.35f), relleno = PaddingValues(16.dp), espacio = 12f) {
                Campo("Usuario del juego", usuario, teclado = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)) { usuario = it }
                Campo("Contraseña", contrasena, secreto = !ver, ojo = ver, alOjo = { ver = !ver },
                    teclado = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next)) { contrasena = it }
                Campo("Personaje: nombre o ranura (vacío = el primero)", personaje) { personaje = it }
                BotonOro("Conectar", Modifier.fillMaxWidth().padding(top = 2.dp)) { nav.aviso.mostrar(control.conectar(usuario.trim(), contrasena, personaje.trim())) }
                if (guardados.hayAcompanantes) {
                    BotonDelineado("Conectar acompañantes · líder en navegador", Modifier.fillMaxWidth(), alto = 48f, tam = 14f) {
                        nav.aviso.mostrar(control.conectarConLiderEnNavegador())
                    }
                }
            }
            if (v.motivoParada.isNotBlank()) {
                Row(Modifier.fillMaxWidth().background(c.rojo.al(0.1f), redondo(16f)).marco(c.rojo.al(0.4f), redondo(16f))
                    .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icono("circle-alert", c.rojo, 18f)
                    Texto("Se detuvo: ${v.motivoParada}", nunito(14f, 700, c.tinta, alto = 1.35f), Modifier.weight(1f))
                }
            }
            if (v.aMano.isNotEmpty()) {
                Texto("A mano en el navegador: ${v.aMano.joinToString { it.nombre }}. Al tocar «Conectar», la app los retoma a todos.",
                    nunito(13f, 700, c.ambar, alto = 1.4f), Modifier.padding(horizontal = 4.dp))
            }
            Texto("La app sigue conectada con la pantalla apagada; el bot del juego caza en el servidor mientras esté conectada.",
                nunito(12.5f, 700, c.tinta3, alto = 1.4f), Modifier.padding(horizontal = 4.dp))
        }
    }
}

/** Un campo de la pantalla de conectar (alto 52, como el buscador). */
@Composable
private fun Campo(pista: String, texto: String, secreto: Boolean = false, ojo: Boolean? = null, alOjo: (() -> Unit)? = null,
                  teclado: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), alCambiar: (String) -> Unit) {
    val c = ro
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).background(c.superficie, redondo(14f)).marco(c.bordeFuerte, redondo(14f))
        .padding(start = 14.dp, end = if (alOjo != null) 4.dp else 14.dp), verticalAlignment = Alignment.CenterVertically) {
        CampoDeTexto(texto, pista, Modifier.weight(1f), nunito(15f, 700, c.tinta), secreto = secreto, teclado = teclado, alCambiar = alCambiar)
        if (alOjo != null) {
            Box(Modifier.size(44.dp).presionable(0.92f, alTocar = alOjo), contentAlignment = Alignment.Center) {
                Icono(if (ojo == true) "eye-off" else "eye", c.tinta2, 18f, descripcion = if (ojo == true) "Ocultar" else "Mostrar")
            }
        }
    }
}
