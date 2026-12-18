package roidle.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Ajustes (v1.265): todo lo que se configura, en un solo lugar y en este orden. El autopiloto (el modo, dónde cazan, los límites), cómo
 * juegan tus cuentas (v1.268: juntas en grupo, cada una por su cuenta o solo la principal), lo que la app hace sola (cada interruptor con lo último que hizo), el bot del juego de cada uno (lleva a su ficha), las cuentas y los perfiles,
 * la seguridad (v1.267), el cupón, los ajustes de antes, la app (actualizaciones, el informe para Claude) y desconectar. Antes, repartido entre Bot y la rueda
 * de Cuentas.
 */
@Composable
fun PantallaAjustes(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val a = v.botApp
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloDePestana("Ajustes")
        RotuloDeSeccion("Autopiloto")
        TarjetaAutopiloto(a, v.personajes.size, control, nav)

        // v1.268: juntos en grupo, cada uno por su cuenta o solo la principal (con acompañantes guardados).
        v.juego?.let { j ->
            Espacio()
            RotuloDeSeccion("Cómo juegan tus cuentas")
            TarjetaModoDeJuego(j, control, nav)
        }

        Espacio()
        RotuloDeLoQueHaceSolo(a, control, nav)
        ListaDeLoQueHaceSolo(a, control, nav)
        Nota("Debajo de cada uno, lo último que hizo o por qué está esperando. Los cursos del Eden y el cambio de clase siempre van solos " +
            "(el cambio de clase, con la build que elijas tú).")

        if (v.personajes.isNotEmpty()) {
            Espacio()
            RotuloDeSeccion("Bot del juego · cómo pelea cada uno")
            FilasBotDelJuego(v, nav)
            Nota("Se guarda en el juego: sigue igual aunque cierres la app.")
        }

        Espacio()
        RotuloDeSeccion("Cuentas")
        ListaDeCuentas(v, control, nav)
        GuardarCuentas(control, nav, remember(v.cuentas, control.cuentasCreadas.size) { control.resumenDeCuentas() })
        CuentasAMano(v, control, nav)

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

/**
 * Cómo juegan tus cuentas (v1.268): juntas en un grupo del juego, cada una por su cuenta (sin grupo: su mapa, su piloto de misiones, su
 * tienda) o solo la principal; debajo, lo que hace la elegida. Con el líder en el navegador van juntas con él mientras tanto: se dice.
 */
@Composable
private fun TarjetaModoDeJuego(j: ModoDeJuegoVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Tarjeta(relleno = PaddingValues(14.dp), espacio = 10f) {
        ControlSegmentado(listOf("Juntos", "Cada uno", "Solo principal"), j.elegido, tam = 12.5f) { nav.aviso.mostrar(control.modoDeJuego(it)) }
        j.textos.getOrNull(j.elegido)?.let { Texto(it, letra(14.5f, 600, c.tinta), lineas = 1) }
        Texto(j.explicacion, letra(12.5f, 500, c.tinta2, alto = 1.4f))
        if (j.porLider) Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono("triangle-alert", c.ambar, 15f, Modifier.padding(top = 2.dp))
            Texto("Ahora el líder está en el navegador: van juntos con él. Lo que elijas aquí vale cuando conectes a tu principal en la app.",
                letra(12.5f, 500, c.ambar, alto = 1.35f), Modifier.weight(1f))
        }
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
