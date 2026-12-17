package roidle.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp

// Ajustes › Seguridad (v1.267): cómo están guardadas tus cuentas, la app y la llave de GitHub, y lo que el juego dijo de tus cuentas
// (alguien entró con una desde otro lugar, rechazó su contraseña, la bloqueó o la suspendió, un administrador la desconectó).

@Composable
fun SeccionSeguridad(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val s = v.seguridad
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TarjetaLista {
            FilaSeguridad(if (s.cifradas) "lock" else "triangle-alert", if (s.cifradas) c.verde else c.ambar, "Tus cuentas",
                if (s.cifradas) "Cifradas en el teléfono, con su almacén de llaves. Las contraseñas solo viajan al juego, por una conexión cifrada."
                else "Sin cifrar: el almacén de llaves de este teléfono falla (pasa si la app se copió de otro teléfono). Siguen solo en la " +
                    "app y solo viajan al juego, por una conexión cifrada.")
            Separador()
            FilaSeguridad(if (s.depurable) "triangle-alert" else "shield-check", if (s.depurable) c.ambar else c.verde, "La app",
                if (s.depurable) "Compilación de prueba: con un cable y la depuración USB del teléfono se pueden leer sus datos, tus cuentas " +
                    "incluidas. Instala la de Releases."
                else "Compilación final: no se puede depurar, ni leer sus datos con un cable.")
            Separador()
            FilaSeguridad("key-round", when { s.llave == null -> c.tinta3; s.llaveConAviso -> c.ambar; else -> c.verde }, "Llave de GitHub",
                s.llave ?: "No hay: sin ella no se ven las versiones nuevas (Ajustes › App).")
            Separador()
            FilaSeguridad("eye-off", c.tinta2, "Capturas de pantalla",
                "Con una contraseña a la vista, el teléfono no deja capturar ni grabar la pantalla, y en las apps recientes se ve en blanco.")
        }
        RotuloDeGrupo("Lo que el juego dijo de tus cuentas", Modifier.padding(top = 4.dp))
        TarjetaLista {
            if (s.alertas.isEmpty()) FilaSeguridad("shield-check", c.verde, "Nada raro",
                "Si alguien entra con una de tus cuentas desde otro lugar, o el juego rechaza su contraseña, la bloquea o la suspende, sale " +
                    "aquí y te aviso en el teléfono.")
            s.alertas.forEachIndexed { i, a ->
                if (i > 0) Separador()
                FilaSeguridad(if (a.grave) "shield-alert" else "info", if (a.grave) c.rojo else c.tinta2, a.titulo, a.consejo, a.cuando)
            }
        }
        if (s.alertas.isNotEmpty()) {
            BotonSecundario("Borrar la lista", Modifier.fillMaxWidth(), alto = 44f, icono = "x") { nav.aviso.mostrar(control.borrarAlertas()) }
        }
    }
}

/** Una fila de Seguridad: el ícono de su color, qué es, cómo está (y cuándo pasó, en las alertas). */
@Composable
private fun FilaSeguridad(icono: String, color: Color, titulo: String, texto: String, cuando: String? = null) {
    val c = ro
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icono(icono, color, 19f, Modifier.padding(top = 1.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // La hora, a la altura de la primera línea del título (que puede ocupar dos).
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Texto(titulo, letra(14.5f, 600, c.tinta, alto = 1.3f), Modifier.weight(1f))
                if (cuando != null) Texto(cuando, letra(12f, 500, c.tinta3), Modifier.padding(top = 2.dp), lineas = 1)
            }
            Texto(texto, letra(12.5f, 500, c.tinta3, alto = 1.4f))
        }
    }
}

/**
 * Mientras esto está en pantalla, el teléfono no deja capturar ni grabar la pantalla, y en las apps recientes la app se ve en blanco
 * (v1.267): va donde hay una contraseña a la vista. Se cuentan las que hay a la vez: si se cierra una de dos contraseñas abiertas, la
 * otra sigue tapada.
 */
@Composable
fun ProtegerDeCapturas(activo: Boolean = true) {
    if (activo) {
        val vista = LocalView.current
        DisposableEffect(vista) {
            val ventana = vista.context.actividad()?.window
            ventana?.let { CapturasBloqueadas.sumar(it) }
            onDispose { ventana?.let { CapturasBloqueadas.restar(it) } }
        }
    }
}

private fun Context.actividad(): Activity? {
    var x: Context? = this
    while (x is ContextWrapper) {
        if (x is Activity) return x
        x = x.baseContext
    }
    return null
}

/** Las ventanas con capturas bloqueadas y cuántas cosas lo piden en cada una (todo en el hilo de la pantalla). */
internal object CapturasBloqueadas {
    private val pedidas = java.util.WeakHashMap<Window, Int>()

    fun sumar(w: Window) {
        val n = (pedidas[w] ?: 0) + 1
        pedidas[w] = n
        if (n == 1) w.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    fun restar(w: Window) {
        val n = (pedidas[w] ?: 0) - 1
        if (n > 0) { pedidas[w] = n; return }
        pedidas.remove(w)
        w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}
