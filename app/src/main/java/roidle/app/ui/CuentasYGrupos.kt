package roidle.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
 * Cuentas y grupos (v1.292; Angel: «No trates a la primer cuenta como cuenta principal. Se deberá poder hacer más de un grupo […] y poder
 * seleccionar a qué grupo pertenece cada uno»). Todas tus cuentas, iguales, en el orden de tus grupos: una tarjeta por grupo (quién lo lleva,
 * dónde caza, su nombre y sus reglas), las que juegan solas, las apagadas y «Agregar cuenta». Al tocar una cuenta: dónde juega (un grupo,
 * sola o apagada), «Que lleve el grupo», «Solo apoyo», sus datos para copiar, «Cambiar datos» y «Quitar». Va primero en Ajustes y en la
 * hoja de Cuentas de la pantalla de conectar. Antes: «Cómo juegan tus cuentas», «Tu grupo» y la lista de cuentas, cada uno por su lado.
 */
@Composable
fun CuentasYGrupos(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val t = v.grupos
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (t == null) {
            Tarjeta(relleno = PaddingValues(14.dp), espacio = 6f) {
                Texto("Todavía no hay cuentas en la app", letra(14.5f, 600, c.tinta), lineas = 1)
                Texto("Agrega las tuyas: después eliges con cuáles armas cada grupo y cuáles juegan solas.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
            }
            AgregarCuenta(control, nav)
        } else {
            if (t.porLider) AvisoDelNavegador()
            t.grupos.forEach { g -> TarjetaDeGrupo(g, t.deGrupo(g.numero), t, control, nav) }
            if (t.solas.isNotEmpty()) TarjetaDeSueltas("Solas", "Cada una elige su mapa y hace sus misiones, su pase y su tienda.", "user", t.solas, t, control, nav)
            if (t.apagadas.isNotEmpty()) TarjetaDeSueltas("Apagadas", "Guardadas en la app, pero no se conectan.", "power", t.apagadas, t, control, nav)
            AgregarCuenta(control, nav)
            Texto("Cada grupo caza en su mapa: lo elige su líder y las demás lo siguen. Un grupo necesita 2 cuentas; con una, esa juega sola. " +
                "Toca una cuenta para cambiarla de grupo, dejarla sola o apagarla.", letra(12.5f, 500, c.tinta3, alto = 1.4f), Modifier.padding(horizontal = 4.dp))
        }
    }
}

/** Un grupo: su cabecera (nombre, si está armado, su líder, dónde caza y su EXP por hora), sus cuentas, su nombre en el juego y sus reglas. */
@Composable
private fun TarjetaDeGrupo(g: GrupoVista, cuentas: List<CuentaEnGruposVista>, t: TusGruposVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    TarjetaLista {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(34.dp).background(c.acento.al(0.14f), redondo(9f)), contentAlignment = Alignment.Center) { Icono("users", c.acento, 17f) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto(g.titulo, letra(16f, 700, c.tinta), lineas = 1)
                Texto(subtituloDelGrupo(g, cuentas.size), letra(12.5f, 500, c.tinta3), lineas = 2)
            }
            if (g.armado) PildoraTexto("Armado", c.verde) else PildoraTexto("Sin armar", c.ambar)
        }
        cuentas.forEach { cu -> Separador(); FilaDeCuenta(cu, t, control, nav) }
        if (cuentas.size >= 2) control.buildsQueVanJuntas(g.numero)?.let { v -> Separador(); BuildsQueVanJuntas(g.numero, v, control, nav) }
        Separador()
        NombreDelGrupoEnElJuego(g, control, nav)
        Separador()
        FilaInterruptor("EXP en partes iguales", g.expRepartida) { nav.aviso.mostrar(control.reglaDeGrupo(g.numero, 0, it)) }
        Separador()
        FilaInterruptor("Botín en bolsa común", g.botinComun) { nav.aviso.mostrar(control.reglaDeGrupo(g.numero, 1, it)) }
        // Por qué todavía no está armado o quién falta, según su líder; sin armar, qué le falta.
        val nota = g.estado ?: if (!g.armado) "Con una sola cuenta no se arma: ${cuentas.firstOrNull()?.nombre ?: "esa cuenta"} juega sola hasta que " +
            "pongas otra en ${g.titulo}." else null
        if (nota != null) {
            Separador()
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icono("triangle-alert", c.ambar, 15f, Modifier.padding(top = 2.dp))
                Texto(nota, letra(12.5f, 500, c.ambar, alto = 1.35f), Modifier.weight(1f))
            }
        }
    }
}

/**
 * «Builds que van juntas» (v1.295; Angel: «busco combos que se complementen… en general en todo»): la build que le conviene a cada cuenta
 * del grupo para que rindan bien juntas en todos los mapas de su nivel, cuál sigue ahora, cuánto ganan y «Usar estas builds». v1.296: las
 * que elegiste tú quedan («La elegiste tú: queda así»), la tier del grupo y lo que daría cambiarlas.
 */
@Composable
private fun BuildsQueVanJuntas(numero: Int, v: VistaBuildsJuntas, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono("sparkles", c.acento, 16f)
            Texto("Builds que van juntas", letra(14.5f, 700, c.tinta), Modifier.weight(1f), lineas = 1)
            if (v.calculando) Texto("calculando…", letra(12f, 500, c.tinta3), lineas = 1)
            else v.tier?.let { PildoraTexto(it, colorDeTier(it, c)) }
        }
        when {
            v.vacio != null -> Texto(v.vacio, letra(12.5f, 500, c.tinta3, alto = 1.4f))
            v.filas.isEmpty() -> Texto("Pruebo las builds de cada clase juntas en muchos mapas de su nivel (la mitad donde mejor les va), no solo en el mejor.",
                letra(12.5f, 500, c.tinta3, alto = 1.4f))
        }
        v.filas.forEach { f ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Texto(listOf(f.nombre, f.clase).filter { it.isNotBlank() }.joinToString(" · "), letra(12f, 600, c.tinta3), lineas = 1)
                    Texto(f.sugerida, letra(14f, 600, if (f.cambia) c.acento else c.tinta), lineas = 2)
                    if (f.cambia) Texto(f.ahora?.let { "Ahora: $it" } ?: "Ahora no sigue build", letra(12f, 500, c.tinta3), lineas = 2)
                    else if (f.fija) Texto("La elegiste tú: queda así", letra(12f, 500, c.tinta3), lineas = 1)
                }
                if (!f.cambia) Icono("check", c.verde, 16f, descripcion = "Ya la sigue")
            }
        }
        if (v.resumen.isNotBlank()) Texto(v.resumen, letra(12.5f, 500, c.tinta2, alto = 1.4f))
        v.sinFijar?.let { Texto("$it Elige otra en su ficha si quieres: «Elegir build» las ordena por cómo van con su grupo.", letra(12.5f, 500, c.ambar, alto = 1.4f)) }
        if (v.faltan.isNotEmpty()) Texto("Sin contar a ${v.faltan.joinToString(", ")}: conéctala para saber su clase.",
            letra(12f, 500, c.ambar, alto = 1.35f))
        if (v.cambian > 0 && !v.calculando) BotonSuave(if (v.cambian == 1) "Usar esta build" else "Usar estas builds", Modifier.fillMaxWidth()) {
            nav.aviso.mostrar(control.usarBuildsQueVanJuntas(numero))
        }
    }
}

/** «Líder: Arkan · Campos de Prontera · 1,2 M EXP/h»; sin armar, cuántas tiene. */
private fun subtituloDelGrupo(g: GrupoVista, cuentas: Int): String =
    if (!g.armado) (if (cuentas == 1) "1 cuenta: falta otra para armarlo" else "$cuentas cuentas")
    else listOfNotNull("Líder: ${g.lider}", g.mapa, g.expHora?.let { "$it EXP/h" }).joinToString(" · ")

/** El nombre del grupo en el juego (vacío = el de su líder, como «Criar grupo» del juego, hasta 23 letras) y «Guardar» si cambió. */
@Composable
private fun NombreDelGrupoEnElJuego(g: GrupoVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    var texto by rememberSaveable(g.numero, g.nombre) { mutableStateOf(g.nombre) }
    val limpio = roidle.nucleo.NombreDelGrupo.limpio(texto)
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Texto("Nombre en el juego", letra(12f, 600, c.tinta3), lineas = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.weight(1f).heightIn(min = 46.dp).background(c.superficieAlta, redondo(12f)).marco(c.borde, redondo(12f)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                CampoDeTexto(texto, "Vacío: como su líder", Modifier.weight(1f).semantics { contentDescription = "Nombre de ${g.titulo}" },
                    letra(15f, 600, c.tinta)) { texto = it.take(roidle.nucleo.NombreDelGrupo.MAX) }
            }
            if (limpio != g.nombre) BotonSuave("Guardar", alto = 46f, tam = 13.5f) { nav.aviso.mostrar(control.nombreDeGrupo(g.numero, limpio)) }
        }
        val ahora = g.nombreAhora
        Texto(when {
            ahora != null && g.nombre.isNotEmpty() && ahora != g.nombre ->
                "Ahora se llama «$ahora». El juego no deja cambiarle el nombre a un grupo armado: su líder lo vuelve a crear con «${g.nombre}» y las demás entran solas."
            ahora != null -> "Ahora se llama «$ahora» en el juego. Hasta ${roidle.nucleo.NombreDelGrupo.MAX} letras."
            else -> "Hasta ${roidle.nucleo.NombreDelGrupo.MAX} letras; así lo ven los demás jugadores en la lista de grupos."
        }, letra(12f, 500, c.tinta3, alto = 1.35f))
    }
}

/** Las que juegan solas o las apagadas: su cabecera y sus cuentas. */
@Composable
private fun TarjetaDeSueltas(titulo: String, explicacion: String, icono: String, cuentas: List<CuentaEnGruposVista>, t: TusGruposVista,
                             control: ControlUi, nav: EstadoNav) {
    val c = ro
    TarjetaLista {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(34.dp).background(c.tinta2.al(0.12f), redondo(9f)), contentAlignment = Alignment.Center) { Icono(icono, c.tinta2, 17f) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto(titulo, letra(16f, 700, c.tinta), lineas = 1)
                Texto(explicacion, letra(12.5f, 500, c.tinta3), lineas = 2)
            }
        }
        cuentas.forEach { cu -> Separador(); FilaDeCuenta(cu, t, control, nav) }
    }
}

/**
 * Una cuenta: el icono de su clase, su nombre, su clase y nivel (o «Sin conectar»), la corona si lleva su grupo y si está conectada. Al tocarla
 * se abre lo que se le cambia.
 */
@Composable
private fun FilaDeCuenta(cu: CuentaEnGruposVista, t: TusGruposVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val clave = "l${cu.lugar}"
    val abierta = nav.cuentaAbierta == clave
    val color = when {
        cu.lider -> c.oro
        cu.grupo > 0 -> c.acento
        cu.grupo == TusGruposVista.SOLA -> c.tinta2
        else -> c.apagado
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).filaTocable { nav.cuentaAbierta = if (abierta) null else clave }
        .padding(horizontal = 14.dp, vertical = 8.dp).semantics { contentDescription = "${cu.nombre}: ${cu.queHace}" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(34.dp).background(color.al(0.14f), redondo(9f)), contentAlignment = Alignment.Center) { Icono(cu.icono, color, 17f) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(cu.nombre, letra(15f, 600, if (cu.grupo == TusGruposVista.APAGADA) c.tinta2 else c.tinta), lineas = 1)
            Texto(listOfNotNull(cu.detalle, "a mano".takeIf { cu.aMano }, "solo apoyo".takeIf { cu.soloApoyo && cu.puedeApoyar }).joinToString(" · "),
                letra(12.5f, 500, c.tinta3), lineas = 1)
        }
        if (cu.lider) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icono("crown", c.oro, 15f)
            Texto("Líder", letra(12.5f, 600, c.oro), lineas = 1)
        }
        if (cu.grupo != TusGruposVista.APAGADA) Box(Modifier.size(9.dp).background(if (cu.conectada) c.verde else c.apagado2, CircleShape))
        Icono(if (abierta) "chevron-up" else "chevron-down", c.tinta3, 16f)
    }
    if (abierta) DetalleDeCuenta(cu, t, control, nav)
}

/** Lo que se le cambia a una cuenta: dónde juega, si lleva su grupo, «Solo apoyo», sus datos (para copiar), cambiarlos o quitarla. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetalleDeCuenta(cu: CuentaEnGruposVista, t: TusGruposVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val relleno = PaddingValues(horizontal = 13.dp, vertical = 8.dp)
    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Texto(cu.queHace, letra(13f, 500, c.tinta2, alto = 1.35f))
        Texto("Dónde juega", letra(12f, 600, c.tinta3), lineas = 1)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..TusGruposVista.GRUPOS).forEach { n ->
                Chip(t.titulo(n), cu.grupo == n, relleno = relleno) { nav.aviso.mostrar(control.grupoDeCuenta(cu.lugar, n)) }
            }
            Chip("Sola", cu.grupo == TusGruposVista.SOLA, relleno = relleno) { nav.aviso.mostrar(control.grupoDeCuenta(cu.lugar, TusGruposVista.SOLA)) }
            Chip("Apagada", cu.grupo == TusGruposVista.APAGADA, relleno = relleno) { nav.aviso.mostrar(control.grupoDeCuenta(cu.lugar, TusGruposVista.APAGADA)) }
        }
        if (cu.grupo > 0 && !cu.lider) BotonSecundario("Hacer líder de ${t.titulo(cu.grupo)}", Modifier.fillMaxWidth(), alto = 44f, icono = "crown") {
            nav.aviso.mostrar(control.liderDeGrupo(cu.lugar))
        }
        if (cu.puedeApoyar) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto("Solo apoyo", letra(14.5f, 500, c.tinta), lineas = 1)
                Texto("Usa habilidades de apoyo y se queda atrás. Apagado: ataca y apoya según su clase.", letra(12f, 500, c.tinta3, alto = 1.35f))
            }
            Interruptor(cu.soloApoyo, Modifier.semantics { contentDescription = "Solo apoyo de ${cu.nombre}" }) { nav.aviso.mostrar(control.soloApoyo(cu.lugar, it)) }
        }
        val cr = remember(cu.lugar, cu.nombre) { control.credencialesDe("l${cu.lugar}") }
        if (cr != null) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            DatoCopiable("Usuario", cr.usuario, "Copiado el usuario ${cr.usuario}.", control, nav)
            DatoCopiable("Contraseña", cr.contrasena, "Copiada la contraseña de ${cr.usuario}.", control, nav, sensible = true)
            if (cr.personaje.isNotBlank()) DatoCopiable("Personaje", cr.personaje, "Copiado el personaje ${cr.personaje}.", control, nav)
        }
        cu.clave?.let { clave -> BotonSecundario("Ver su ficha", Modifier.fillMaxWidth(), alto = 42f, icono = "user") { nav.cuentas = false; nav.verPersonaje(clave) } }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonSecundario("Cambiar datos", Modifier.weight(1f), alto = 42f, relleno = PaddingValues(horizontal = 10.dp, vertical = 10.dp), icono = "pencil") {
                nav.aviso.mostrar(control.cambiarCuenta(cu.lugar))
            }
            BotonDelineado("Quitar", Modifier.weight(1f), color = c.rojo, borde = c.rojo.al(0.5f), alto = 42f, radio = 12f, tam = 13f) {
                nav.aviso.mostrar(control.quitarCuenta(cu.lugar))
            }
        }
    }
}

/** «Agregar cuenta»: va al primer lugar libre y a tu primer grupo (después se cambia aquí). */
@Composable
fun AgregarCuenta(control: ControlUi, nav: EstadoNav) {
    val c = ro
    TarjetaLista {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { nav.aviso.mostrar(control.agregarCuenta()) },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            Icono("user-plus", c.enlace, 17f)
            Texto("Agregar cuenta", letra(14f, 600, c.enlace), lineas = 1)
        }
    }
}

/** Con el líder en el navegador, todas van con él: lo que se elige aquí vale al conectar en la app. */
@Composable
private fun AvisoDelNavegador() {
    val c = ro
    Row(Modifier.fillMaxWidth().background(c.ambar.al(0.08f), redondo(14f)).marco(c.ambar.al(0.4f), redondo(14f)).padding(12.dp),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icono("globe", c.ambar, 16f, Modifier.padding(top = 1.dp))
        Texto("Ahora juegas al líder en el navegador: todas van con él. Lo que elijas aquí vale cuando conectes en la app.",
            letra(12.5f, 500, c.ambar, alto = 1.35f), Modifier.weight(1f))
    }
}
