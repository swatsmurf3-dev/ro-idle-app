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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Ajustes (v1.265): todo lo que se configura, en un solo lugar y en este orden. El autopiloto (el modo, dónde cazan, los límites), cómo
 * juegan tus cuentas (v1.269: juntas en grupo, cada una por su cuenta o solo la principal), lo que la app hace sola (cada interruptor con lo último que hizo), el bot del juego de cada uno (lleva a su ficha), las cuentas y los perfiles,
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

        // v1.269: juntos en grupo, cada uno por su cuenta o solo la principal (con acompañantes guardados).
        v.juego?.let { j ->
            Espacio()
            RotuloDeSeccion("Cómo juegan tus cuentas")
            TarjetaModoDeJuego(j, control, nav)
            // v1.282: el nombre del grupo, quién va en el grupo y quién por su cuenta, y las reglas (con «Solo la principal» no se conectan).
            j.grupo?.takeIf { j.elegido != 2 }?.let { g ->
                Espacio()
                RotuloDeSeccion("Tu grupo")
                TarjetaTuGrupo(g, j.elegido == 0, control, nav)
            }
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
 * Cómo juegan tus cuentas (v1.269): juntas en un grupo del juego, cada una por su cuenta (sin grupo: su mapa, su piloto de misiones, su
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

/**
 * Tu grupo (v1.282; Angel: «no puedo seleccionar quiénes pueden hacer grupo y quiénes serían independientes, también quisiera poder seleccionar
 * el nombre del grupo»). Arriba el nombre del grupo (vacío = el del líder, como «Criar grupo» del juego, hasta 23 letras); debajo cada cuenta con
 * su interruptor (encendido va en el grupo, apagado juega por su cuenta; el líder siempre va) y, juntos, las reglas que el líder le pide al juego.
 */
@Composable
private fun TarjetaTuGrupo(g: TuGrupoVista, juntos: Boolean, control: ControlUi, nav: EstadoNav) {
    val c = ro
    var texto by rememberSaveable(g.nombre) { mutableStateOf(g.nombre) }
    val limpio = roidle.nucleo.NombreDelGrupo.limpio(texto)
    val guardar = { nav.aviso.mostrar(control.nombreDelGrupo(limpio)) }
    Tarjeta(relleno = PaddingValues(14.dp), espacio = 10f) {
        Texto("Nombre del grupo", letra(12f, 600, c.tinta3), lineas = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.weight(1f).heightIn(min = 48.dp).background(c.superficieAlta, redondo(12f)).marco(c.borde, redondo(12f))
                .padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icono("users", c.tinta2, 17f)
                CampoDeTexto(texto, "Vacío: «${g.lider}», como el líder", Modifier.weight(1f).semantics { contentDescription = "Nombre del grupo" },
                    letra(15f, 600, c.tinta)) { texto = it.take(roidle.nucleo.NombreDelGrupo.MAX) }
            }
            if (limpio != g.nombre) BotonSuave("Guardar", alto = 48f, tam = 13.5f) { guardar() }
        }
        val ahora = g.nombreAhora
        Texto(when {
            ahora != null && g.nombre.isNotEmpty() && ahora != g.nombre ->
                "Ahora se llama «$ahora». El juego no deja cambiarle el nombre a un grupo armado: el líder lo vuelve a crear con «${g.nombre}» y los demás entran solos."
            ahora != null -> "Ahora se llama «$ahora». Hasta ${roidle.nucleo.NombreDelGrupo.MAX} letras; así lo ven los demás jugadores en la lista de grupos."
            else -> "Hasta ${roidle.nucleo.NombreDelGrupo.MAX} letras; así lo ven los demás jugadores en la lista de grupos. Si ya hay grupo, el líder lo vuelve a crear con el nombre nuevo."
        }, letra(12.5f, 500, c.tinta3, alto = 1.35f))
        // Por qué todavía no hay grupo, o quién falta (v1.285): lo que dice el líder, con lo que contestó el juego.
        g.estado?.let { Texto(it, letra(12.5f, 500, c.ambar, alto = 1.35f)) }
    }
    TarjetaLista {
        g.filas.forEachIndexed { i, f ->
            if (i > 0) Separador()
            CuentaDeTuGrupo(f) { si -> nav.aviso.mostrar(control.enElGrupo(f.ranura ?: return@CuentaDeTuGrupo, si)) }
        }
    }
    Nota(g.resumen + ". Encendido: va en el grupo y sigue al líder. Apagado: juega por su cuenta, con su mapa, sus misiones y su tienda." +
        (if (juntos) "" else " Poner a uno en el grupo arma uno con tu principal; los demás siguen por su cuenta."))
    if (juntos) TarjetaLista {
        FilaInterruptor("EXP en partes iguales", g.expRepartida) { nav.aviso.mostrar(control.reglaDelGrupo(0, it)) }
        Separador()
        FilaInterruptor("Botín en bolsa común", g.botinComun) { nav.aviso.mostrar(control.reglaDelGrupo(1, it)) }
    }
}

/** Una cuenta en Tu grupo: el icono de su clase, su nombre, su clase y su lugar, y su interruptor (el líder, «Líder»). */
@Composable
private fun CuentaDeTuGrupo(f: FilaTuGrupo, alCambiar: (Boolean) -> Unit) {
    val c = ro
    val color = when { f.lider -> c.oro; f.enGrupo -> c.acento; else -> c.tinta2 }
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(34.dp).background(color.al(0.14f), redondo(9f)), contentAlignment = Alignment.Center) { Icono(f.icono, color, 17f) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(f.nombre, letra(14.5f, 600, c.tinta), lineas = 1)
            // El lugar va abajo con el interruptor y con la corona; si no, ya lo dice la píldora de la derecha.
            Texto(if (f.sePuedeCambiar || f.lider) f.detalle + " · " + f.lugar else f.detalle, letra(12.5f, 500, if (f.enGrupo) c.tinta2 else c.tinta3), lineas = 1)
        }
        when {
            f.lider -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icono("crown", c.oro, 15f)
                Texto("Líder", letra(13f, 600, c.oro), lineas = 1)
            }
            f.sePuedeCambiar -> Interruptor(f.enGrupo, Modifier.semantics { contentDescription = "${f.nombre} en el grupo" }, alCambiar)
            else -> PildoraTexto(f.lugar, c.tinta2)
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
