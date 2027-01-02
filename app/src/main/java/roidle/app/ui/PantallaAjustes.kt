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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Ajustes (v1.265): todo lo que se configura, en un solo lugar y en este orden. Tus cuentas y tus grupos (v1.292: primero, todas iguales:
 * en qué grupo va cada una, quién lo lleva, cuáles juegan solas y cuáles no se conectan), el autopiloto (el modo, dónde cazan, los
 * límites), lo que la app hace sola (cada interruptor con lo último que hizo), el bot del juego de cada uno (lleva a su ficha), guardar tus
 * cuentas y los perfiles, la seguridad (v1.267), el cupón, los ajustes de antes, la app (actualizaciones, el informe para Claude) y
 * desconectar.
 */
@Composable
fun PantallaAjustes(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val a = v.botApp
    // En un grupo en dos teléfonos (v1.386), las del que lo lleva valen en los dos: en el otro no se cambian.
    val activas = v.opcionesDeLosDos?.lasPoneElOtro != true
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloDePestana("Ajustes")
        RotuloDeSeccion("Cuentas y grupos")
        Tarjeta(relleno = PaddingValues(14.dp), espacio = 10f) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icono("tablet-smartphone", ro.acento, 21f)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Texto("Vincular tablet", letra(14.5f, 600, ro.tinta), lineas = 1)
                    Texto("Conecta el Chrome de otro Android por Depuración inalámbrica.", letra(12.5f, 500, ro.tinta3, alto = 1.35f))
                }
            }
            BotonPrincipal("Abrir vinculación", Modifier.fillMaxWidth().padding(top = 2.dp), alto = 44f, radio = 11f, tam = 14f) {
                nav.aviso.mostrar(control.abrirRoTablet())
            }
        }
        CuentasYGrupos(v, control, nav)
        CuentasAMano(v, control, nav)

        Espacio()
        RotuloDeSeccion("Autopiloto")
        v.opcionesDeLosDos?.let { AvisoDeLosDos(it) }
        TarjetaAutopiloto(a, v.todos.size, control, nav, activas)

        Espacio()
        RotuloDeLoQueHaceSolo(a, control, nav, activas)
        ListaDeLoQueHaceSolo(a, control, nav, activas)
        Nota("Debajo de cada uno, lo último que hizo o por qué está esperando. Los cursos del Eden y el cambio de clase siempre van solos " +
            "(el cambio de clase, con la build que elijas tú).")

        if (v.personajes.isNotEmpty()) {
            Espacio()
            RotuloDeSeccion("Bot del juego · cómo pelea cada uno")
            FilasBotDelJuego(v, nav)
            Nota("Se guarda en el juego: sigue igual aunque cierres la app.")
        }

        Espacio()
        GuardarCuentas(v, control, nav)

        if (v.perfiles.isNotEmpty()) {
            Espacio()
            RotuloDeSeccion("Perfiles de equipo")
            PerfilesDeEquipo(v, control, nav, rotulo = false)
        }

        Espacio()
        RotuloDeSeccion("Seguridad")
        SeccionSeguridad(v, control, nav)

        Espacio()
        RotuloDeSeccion("Cupón")
        Cupon(control, nav, rotulo = false)

        Espacio()
        RotuloDeSeccion("Más ajustes")
        MasAjustes(nav)

        Espacio()
        RotuloDeSeccion("App")
        Actualizaciones(v, control, nav)
        Tarjeta(relleno = PaddingValues(14.dp), espacio = 10f) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icono("clipboard-copy", c.acento, 20f)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Texto("Informe para Claude", letra(14.5f, 600, c.tinta), lineas = 1)
                    Texto("Cómo está cada uno, lo de hoy, la actividad y el diagnóstico, para pegarlo en el chat.", letra(12.5f, 500, c.tinta3, alto = 1.35f))
                }
            }
            BotonPrincipal("Copiar informe", Modifier.fillMaxWidth().padding(top = 2.dp), alto = 44f, radio = 11f, tam = 14f) { nav.aviso.mostrar(control.copiarRegistro()) }
        }
        BotonDesconectar(v, control, nav)
    }
}

/** El aire entre una sección y la siguiente. */
@Composable
private fun Espacio() = Hueco(8f)

/** Una nota gris debajo de una lista. */
@Composable
private fun Nota(texto: String) {
    Texto(texto, letra(12.5f, 500, ro.tinta3, alto = 1.4f), Modifier.padding(horizontal = 4.dp))
}
