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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import roidle.nucleo.ContrasenaDelGrupo
import roidle.nucleo.NombreDelGrupo
import roidle.nucleo.TusGrupos.OtroTelefono

/**
 * Cuentas y grupos (v1.292; rehecha en la v1.301. Angel: «Es muy confuso ahora el entrar a una cuenta o seleccionar la cuenta y grupo, si quiero
 * más grupos ni siquiera puedo cambiarles el nombre del grupo, el principal quedó con el mismo nombre»; «el grupo 2 y 3 no puede renombrarse»).
 *
 * Una tarjeta por grupo, con «Editar»: su hoja tiene el nombre arriba, sus cuentas (una casilla por cuenta, diciendo dónde está ahora), quién lo
 * lleva y sus reglas, y se guarda todo junto con «Guardar» (o con «Listo» en el teclado). «Crear grupo» lo arma con su nombre desde el principio,
 * aunque todavía no tenga cuentas. Cada cuenta se abre en su hoja: dónde juega (cada grupo con las suyas, un grupo nuevo, sola o no se conecta;
 * vale con un toque), que lleve su grupo, «Solo apoyo», sus datos para copiar, su ficha, cambiar sus datos o quitarla.
 *
 * Hasta la v1.298 un grupo solo aparecía después de mover una cuenta ahí (el 2 y el 3 no se podían crear ni nombrar antes), su nombre iba al
 * fondo de la tarjeta con un «Guardar» chico que solo salía al escribir (y «Listo» en el teclado no guardaba), y la cuenta se desplegaba dentro
 * de la lista.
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
            LoQueSeEstaCreando(control, nav)
            GuardadasSinUsar(v, control, nav)
            AgregarCuenta(control, nav)
        } else {
            if (t.porLider) AvisoDelNavegador()
            t.grupos.forEach { g -> key(g.numero) { TarjetaDeGrupo(g, t.deGrupo(g.numero), v.deAlla.filter { it.grupo == g.numero }, control, nav) } }
            CrearGrupo(nav, crear = t.nuevo != null)
            if (t.solas.isNotEmpty()) TarjetaDeSueltas(if (t.solas.size == 1) "Sola" else "Solas", "Cada una elige su mapa y hace sus misiones, su pase y su tienda.",
                "user", t.solas, nav)
            if (t.apagadas.isNotEmpty()) TarjetaDeSueltas(if (t.apagadas.size == 1) "No se conecta" else "No se conectan", "Guardadas en la app, pero apagadas.",
                "power", t.apagadas, nav)
            LoQueSeEstaCreando(control, nav)
            GuardadasSinUsar(v, control, nav)
            AgregarCuenta(control, nav)
            Texto("Toca «Editar» en un grupo para cambiarle el nombre, sus cuentas o quién lo lleva. Toca una cuenta para cambiarla de grupo, dejarla " +
                "sola, apagarla o cambiarla por otra. Un grupo se arma en el juego con 2 cuentas o más, y cada grupo caza en su mapa. Para repartirlo en dos teléfonos: en uno, " +
                "«Editar» y «En dos teléfonos»; en el otro, «Unirme con un código».",
                letra(12.5f, 500, c.tinta3, alto = 1.4f), Modifier.padding(horizontal = 4.dp))
        }
    }
}

/**
 * Un grupo: su cabecera (nombre, si está armado, su líder, dónde caza y su EXP por hora) con «Editar», cómo se llama en el juego, sus cuentas
 * (cada una abre su hoja), las builds que van juntas y, si hace falta, por qué todavía no está como lo pediste. [deAlla]: los del otro teléfono con su ficha
 * aquí (v1.386), que se abre al tocarlos.
 */
@Composable
private fun TarjetaDeGrupo(g: GrupoVista, cuentas: List<CuentaEnGruposVista>, deAlla: List<VistaPersonaje>, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val abrir = { nav.nuevoCon = null; nav.grupoAbierto = g.numero }
    TarjetaLista {
        Row(Modifier.fillMaxWidth().filaTocable(alTocar = abrir).padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(34.dp).background(c.acento.al(0.14f), redondo(9f)), contentAlignment = Alignment.Center) { Icono("users", c.acento, 17f) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto(g.titulo, letra(16f, 700, c.tinta), Modifier.weight(1f, fill = false), lineas = 1)
                    if (g.armado) PildoraTexto("Armado", c.verde) else if (cuentas.isNotEmpty()) PildoraTexto("Sin armar", c.ambar)
                }
                Texto(subtituloDelGrupo(g, cuentas.size), letra(12.5f, 500, c.tinta3), lineas = 2)
            }
            BotonSecundario("Editar", Modifier.semantics { contentDescription = "Editar ${g.titulo}" }, alto = 34f, tam = 13f,
                relleno = PaddingValues(horizontal = 12.dp, vertical = 6.dp), icono = "pencil", alTocar = abrir)
        }
        g.nombreAhora?.let { enJuego ->
            Separador()
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icono("gamepad-2", c.tinta3, 15f)
                Texto("En el juego: «$enJuego»", letra(12.5f, 500, c.tinta2), Modifier.weight(1f), lineas = 1)
            }
        }
        // Repartido en dos teléfonos (v1.385): su código, para el otro.
        g.dosTelefonos?.let { d -> Separador(); FranjaDeDosTelefonos(d, control, nav) }
        cuentas.forEach { cu -> Separador(); FilaDeCuenta(cu, nav) }
        if (cuentas.isEmpty()) {
            Separador()
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable(alTocar = abrir), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                Icono("user-plus", c.enlace, 16f)
                Texto("Elegir sus cuentas", letra(14f, 600, c.enlace), lineas = 1)
            }
        }
        g.dosTelefonos?.let { d -> LasDelOtroTelefono(d, deAlla, nav) }
        if (cuentas.size + deAlla.size >= 2) control.buildsQueVanJuntas(g.numero)?.let { v -> Separador(); BuildsQueVanJuntas(g.numero, v, control, nav) }
        // Por qué todavía no está armado, quién falta o qué pasa con su nombre, según su líder; con una sola cuenta, que le falta otra.
        val nota = g.estado ?: if (cuentas.size == 1 && g.dosTelefonos == null) "Con una sola cuenta no se arma: ${cuentas.first().nombre} juega sola hasta que le agregues otra." else null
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
        if (v.faltan.isNotEmpty()) Texto("Sin contar a ${v.faltan.joinToString(", ")}: ${if (v.faltan.size == 1) "no está conectada" else "no están conectadas"}.",
            letra(12f, 500, c.ambar, alto = 1.35f))
        if (v.cambian > 0 && !v.calculando) BotonSuave(if (v.cambian == 1) "Usar esta build" else "Usar estas builds", Modifier.fillMaxWidth()) {
            nav.aviso.mostrar(control.usarBuildsQueVanJuntas(numero))
        }
    }
}

/** «Armado · Líder: Arkan · Campos de Prontera · 1,2 M EXP/h»; sin armar, cuántas tiene o que todavía no tiene. */
private fun subtituloDelGrupo(g: GrupoVista, cuentas: Int): String = when {
    cuentas == 0 -> "Sin cuentas todavía"
    !g.armado -> if (cuentas == 1) "1 cuenta: falta otra para armarlo" else "$cuentas cuentas"
    else -> listOfNotNull("Líder: ${g.lider}", g.mapa, g.expHora?.let { "$it EXP/h" }).joinToString(" · ")
}

/** «Crear grupo»: su hoja, con el nombre arriba (v1.301). Hasta 3 grupos (con ellos, sin [crear]). Y «Unirme con un código» (v1.385): al del otro teléfono. */
@Composable
private fun CrearGrupo(nav: EstadoNav, crear: Boolean) {
    val c = ro
    TarjetaLista(borde = c.acento.al(0.35f)) {
        if (crear) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { nav.nuevoCon = null; nav.grupoAbierto = EstadoNav.GRUPO_NUEVO },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                Icono("plus", c.enlace, 17f)
                Texto("Crear grupo", letra(14f, 600, c.enlace), lineas = 1)
            }
            Separador()
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { nav.uniendome = true },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            Icono("smartphone", c.enlace, 16f)
            Texto("Unirme con un código", letra(14f, 600, c.enlace), lineas = 1)
        }
    }
}

/** Las que juegan solas o las apagadas: su cabecera y sus cuentas. */
@Composable
private fun TarjetaDeSueltas(titulo: String, explicacion: String, icono: String, cuentas: List<CuentaEnGruposVista>, nav: EstadoNav) {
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
        cuentas.forEach { cu -> Separador(); FilaDeCuenta(cu, nav) }
    }
}

/**
 * Una cuenta en un renglón (v1.377): el icono de su clase, su personaje y, más suave, su clase y su nivel; la corona, si lleva su grupo. Lo usan la
 * pantalla de conectar, los perfiles, «Guardar tus cuentas» y «¿Dónde juega?». Un nombre largo pasa a la segunda línea: no se corta.
 */
@Composable
fun RenglonDeCuenta(x: QuienVista, apagada: Boolean = false) {
    val c = ro
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icono(x.icono, when { apagada -> c.apagado; x.lider -> c.oro; else -> c.acento }, 14f, Modifier.padding(top = 2.dp))
        Texto(buildAnnotatedString {
            withStyle(SpanStyle(color = if (apagada) c.tinta2 else c.tinta, fontWeight = FontWeight.SemiBold)) { append(x.nombre) }
            if (x.detalle.isNotBlank()) append(" · " + x.detalle)
        }, letra(13f, 500, c.tinta3, alto = 1.35f), Modifier.weight(1f), lineas = 2)
        if (x.lider) Icono("crown", c.oro, 13f, Modifier.padding(top = 3.dp), descripcion = "Lleva el grupo")
    }
}

/** Varias, una debajo de otra; donde empieza un grupo que tiene título, su título. */
@Composable
fun RenglonesDeCuentas(cuentas: List<QuienVista>, modifier: Modifier = Modifier, apagadas: Boolean = false) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        cuentas.forEachIndexed { i, x ->
            if (x.titulo.isNotBlank()) Texto(x.titulo, letra(12f, 600, ro.tinta2), Modifier.padding(top = if (i > 0) 3.dp else 0.dp), lineas = 1)
            RenglonDeCuenta(x, apagadas)
        }
    }
}

/** La clave con que se abre la hoja de [cu]: la de quién es (la sigue aunque cambie de lugar) o, sin ella, su lugar. */
private fun claveDe(cu: CuentaEnGruposVista) = if (cu.id.isNotEmpty()) "u:${cu.id}" else "l${cu.lugar}"

/** El color de una cuenta: oro la que lleva su grupo, el acento en un grupo, gris sola y apagado si no se conecta. */
@Composable
internal fun colorDeCuenta(cu: CuentaEnGruposVista) = ro.let { c ->
    when {
        cu.lider -> c.oro
        cu.grupo > 0 -> c.acento
        cu.grupo == TusGruposVista.SOLA -> c.tinta2
        else -> c.apagado
    }
}

/** Una cuenta: el icono de su clase, su nombre, su clase y nivel (o «Sin conectar» si todavía no se saben), la corona si lleva su grupo y si está conectada. Abre su hoja. */
@Composable
private fun FilaDeCuenta(cu: CuentaEnGruposVista, nav: EstadoNav) {
    val c = ro
    val color = colorDeCuenta(cu)
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).filaTocable { nav.cuentaAbierta = claveDe(cu) }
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
        Icono("chevron-right", c.tinta3, 16f)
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
        Separador()
        // Paso a paso, también con la app conectada (v1.393; antes, solo en la pantalla de inicio).
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { nav.abrirCrear(control) },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            Icono("sparkles", c.enlace, 17f)
            Texto("Crear cuenta o personaje", letra(14f, 600, c.enlace), lineas = 1)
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

// ── Las hojas (v1.301) ──────────────────────────────────────────────────────────────────────────

/**
 * Las hojas de Cuentas y grupos, sobre cualquier pantalla (Ajustes, las cuentas de la pantalla de conectar, la ficha): la de la cuenta abierta
 * ([EstadoNav.cuentaAbierta]) y la del grupo que se edita o se crea ([EstadoNav.grupoAbierto]).
 */
@Composable
fun HojasDeCuentasYGrupos(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val t = v.grupos
    val cuenta = t?.cuenta(nav.cuentaAbierta)
    // La hoja sigue a su cuenta aunque la app la cambie de lugar (al reconectar, la que lleva el autopiloto pasa al lugar 0): «l3» → «u:…».
    // Si la cuenta ya no está (la quitaste), la hoja se cierra.
    LaunchedEffect(nav.cuentaAbierta, cuenta?.id, t == null) {
        val clave = nav.cuentaAbierta ?: return@LaunchedEffect
        when {
            cuenta == null -> nav.cuentaAbierta = null
            !clave.startsWith("u:") && cuenta.id.isNotEmpty() -> nav.cuentaAbierta = "u:${cuenta.id}"
        }
    }
    // Lo último que mostró cada hoja, para que no se vacíe mientras se cierra.
    val ultima = remember { arrayOfNulls<CuentaEnGruposVista>(1) }
    if (cuenta != null) ultima[0] = cuenta
    HojaInferior(abierta = cuenta != null, alCerrar = { nav.cuentaAbierta = null }) {
        val cu = cuenta ?: ultima[0]
        if (cu != null && t != null) key(cu.id, cu.lugar) { HojaDeCuenta(cu, t, control, nav) }
    }
    val numero = nav.grupoAbierto?.takeIf { t != null && (it == EstadoNav.GRUPO_NUEVO && t.nuevo != null || t.grupo(it) != null) }
    LaunchedEffect(nav.grupoAbierto, numero) { if (nav.grupoAbierto != null && numero == null) nav.grupoAbierto = null }
    val ultimoGrupo = remember { IntArray(1) { -1 } }
    if (numero != null) ultimoGrupo[0] = numero
    HojaInferior(abierta = numero != null, alCerrar = { nav.grupoAbierto = null }) {
        val n = numero ?: ultimoGrupo[0]
        if (t != null && n >= 0) key(n) { HojaDeGrupo(n, t, control, nav) }
    }
    // «Unirme con un código» (v1.385): al grupo del otro teléfono.
    LaunchedEffect(nav.uniendome, t == null) { if (nav.uniendome && t == null) nav.uniendome = false }
    HojaInferior(abierta = nav.uniendome && t != null, alCerrar = { nav.uniendome = false }) { if (t != null) HojaParaUnirse(t, control, nav) }
    HojaDelCambio(v, control, nav)
}

/**
 * La hoja de una cuenta: quién es y lo que hace; dónde juega (cada grupo con sus cuentas, un grupo nuevo, sola o no se conecta: vale con un
 * toque); que lleve su grupo y cambiarle el nombre; «Solo apoyo»; sus datos para copiar; su ficha, cambiarla por otra (v1.393), editar sus datos y quitarla.
 */
@Composable
private fun HojaDeCuenta(cu: CuentaEnGruposVista, t: TusGruposVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val color = colorDeCuenta(cu)
    CuerpoDeHoja {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).background(color.al(0.14f), redondo(12f)), contentAlignment = Alignment.Center) { Icono(cu.icono, color, 21f) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto(cu.nombre, letra(18f, 700, c.tinta), lineas = 1)
                Texto(listOfNotNull(cu.detalle, "conectada".takeIf { cu.conectada }, "a mano".takeIf { cu.aMano }).joinToString(" · "),
                    letra(12.5f, 500, c.tinta3), lineas = 1)
            }
            BotonIcono("x", descripcion = "Cerrar") { nav.cuentaAbierta = null }
        }
        Row(Modifier.fillMaxWidth().background(color.al(0.08f), redondo(12f)).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icono(if (cu.lider) "crown" else if (cu.grupo > 0) "users" else if (cu.grupo == TusGruposVista.SOLA) "user" else "power", color, 16f)
            Texto(cu.queHace, letra(13.5f, 500, c.tinta2, alto = 1.35f), Modifier.weight(1f))
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("¿DÓNDE JUEGA?", rotulo(), lineas = 1)
            TarjetaLista {
                t.grupos.forEachIndexed { i, g ->
                    if (i > 0) Separador()
                    val otras = t.deGrupo(g.numero).filter { it.lugar != cu.lugar }
                    OpcionDeLugar(g.titulo, if (otras.isEmpty()) (if (cu.grupo == g.numero) "Solo ella por ahora" else "Sin cuentas todavía")
                        else "Con " + otras.joinToString(", ") { it.nombre + (if (it.lider) " (líder)" else "") + (if (it.clase.isBlank()) "" else " " + it.clase) },
                        cu.grupo == g.numero, cuentas = otras.map { it.renglon }) {
                        nav.aviso.mostrar(control.grupoDeCuenta(cu.lugar, g.numero))
                    }
                }
                if (t.nuevo != null) {
                    if (t.grupos.isNotEmpty()) Separador()
                    OpcionDeLugar("Grupo nuevo", "Créalo con ${cu.nombre}: le pones nombre y eliges las demás", false, icono = "plus") {
                        nav.cuentaAbierta = null; nav.nuevoCon = cu.lugar; nav.grupoAbierto = EstadoNav.GRUPO_NUEVO
                    }
                }
                if (t.grupos.isNotEmpty() || t.nuevo != null) Separador()
                OpcionDeLugar("Sola", "Elige su mapa, hace sus misiones y va sola a la tienda", cu.grupo == TusGruposVista.SOLA) {
                    nav.aviso.mostrar(control.grupoDeCuenta(cu.lugar, TusGruposVista.SOLA))
                }
                Separador()
                OpcionDeLugar("No se conecta", "Queda guardada en la app, apagada", cu.grupo == TusGruposVista.APAGADA) {
                    nav.aviso.mostrar(control.grupoDeCuenta(cu.lugar, TusGruposVista.APAGADA))
                }
            }
        }
        if (cu.grupo > 0) {
            val titulo = t.titulo(cu.grupo)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val relleno = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                // Si ya lo lleva, no (v1.311): sola en su grupo lo lleva aunque no esté armado, y el botón no hacía nada.
                // Si lo lleva el otro teléfono (v1.385), quién va delante de las de aquí.
                val delOtro = t.grupo(cu.grupo)?.dosTelefonos?.lleva == false
                if (!cu.lider && t.grupo(cu.grupo)?.lugarLider != cu.lugar) BotonSecundario(if (delOtro) "Que vaya delante" else "Que lo lleve",
                    Modifier.weight(1f).semantics { contentDescription = if (delOtro) "Que vaya delante en $titulo" else "Que lleve $titulo" }, alto = 44f,
                    relleno = relleno, icono = if (delOtro) "arrow-up" else "crown") { nav.aviso.mostrar(control.liderDeGrupo(cu.lugar)) }
                BotonSecundario("Editar el grupo", Modifier.weight(1f).semantics { contentDescription = "Editar $titulo" }, alto = 44f, relleno = relleno,
                    icono = "pencil") { nav.cuentaAbierta = null; nav.nuevoCon = null; nav.grupoAbierto = cu.grupo }
            }
        }
        if (cu.puedeApoyar) TarjetaLista {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Texto("Solo apoyo", letra(14.5f, 500, c.tinta), lineas = 1)
                    Texto("Usa habilidades de apoyo y se queda atrás. Apagado: ataca y apoya según su clase.", letra(12f, 500, c.tinta3, alto = 1.35f))
                }
                Interruptor(cu.soloApoyo, Modifier.semantics { contentDescription = "Solo apoyo de ${cu.nombre}" }) { nav.aviso.mostrar(control.soloApoyo(cu.lugar, it)) }
            }
        }
        val cr = remember(cu.lugar, cu.id) { control.credencialesDe("l${cu.lugar}") }
        if (cr != null) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("DATOS DE LA CUENTA", rotulo(), lineas = 1)
            Tarjeta(relleno = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                DatoCopiable("Usuario", cr.usuario, "Copiado el usuario ${cr.usuario}.", control, nav)
                DatoCopiable("Contraseña", cr.contrasena, "Copiada la contraseña de ${cr.usuario}.", control, nav, sensible = true)
                if (cr.personaje.isNotBlank()) DatoCopiable("Personaje", cr.personaje, "Copiado el personaje ${cr.personaje}.", control, nav)
            }
        }
        cu.clave?.let { clave ->
            BotonSecundario("Ver su ficha", Modifier.fillMaxWidth(), alto = 44f, icono = "user") { nav.cuentaAbierta = null; nav.cuentas = false; nav.verPersonaje(clave) }
        }
        // Otra en su lugar, con un toque (v1.393): sin quitar esta y escribir la nueva.
        BotonSecundario("Cambiar por otra cuenta", Modifier.fillMaxWidth(), alto = 44f, icono = "refresh-cw") {
            nav.cuentaAbierta = null; nav.cambio = CambioDeCuenta(sale = cu.id)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonSecundario("Editar datos", Modifier.weight(1f), alto = 44f, relleno = PaddingValues(horizontal = 10.dp, vertical = 10.dp), icono = "pencil") {
                nav.aviso.mostrar(control.cambiarCuenta(cu.lugar))
            }
            BotonDelineado("Quitar de la app", Modifier.weight(1f), color = c.rojo, borde = c.rojo.al(0.5f), alto = 44f, radio = 12f, tam = 13.5f) {
                nav.aviso.mostrar(control.quitarCuenta(cu.lugar))
            }
        }
    }
}

/** Una opción de «¿Dónde juega?»: el círculo (lleno en la elegida), su nombre y quiénes van ahí ([cuentas], una por renglón; v1.377) o qué hace. */
@Composable
private fun OpcionDeLugar(titulo: String, detalle: String, elegida: Boolean, icono: String? = null, cuentas: List<QuienVista> = emptyList(), alTocar: () -> Unit) {
    val c = ro
    Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).filaTocable(if (elegida) c.acento.al(0.07f) else androidx.compose.ui.graphics.Color.Transparent, alTocar)
        .padding(horizontal = 14.dp, vertical = 9.dp).semantics(mergeDescendants = true) {
            role = Role.RadioButton; selected = elegida; contentDescription = "$titulo: $detalle"
        },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (icono != null) Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { Icono(icono, c.enlace, 18f) }
        else Box(Modifier.size(20.dp).marco(if (elegida) c.acento else c.bordeFuerte, CircleShape, 2.dp), contentAlignment = Alignment.Center) {
            if (elegida) Box(Modifier.size(10.dp).background(c.acento, CircleShape))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (cuentas.isEmpty()) 2.dp else 5.dp)) {
            Texto(titulo, letra(15f, 600, if (icono != null) c.enlace else c.tinta), lineas = 1)
            if (cuentas.isEmpty()) Texto(detalle, letra(12.5f, 500, c.tinta3, alto = 1.3f), lineas = 2) else RenglonesDeCuentas(cuentas)
        }
    }
}

/**
 * La hoja de un grupo ([numero], o [EstadoNav.GRUPO_NUEVO] para crear uno): su nombre arriba (como lo ven en la app y en el juego), sus cuentas
 * (una casilla por cuenta guardada, con dónde está ahora), quién lo lleva y sus reglas; «Guardar» (o «Crear grupo») lo aplica todo de una vez.
 * «Quitar grupo», con confirmación: sus cuentas juegan solas.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HojaDeGrupo(numero: Int, t: TusGruposVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val nuevo = numero == EstadoNav.GRUPO_NUEVO
    val g = if (nuevo) null else t.grupo(numero)
    // El número que lleva (el del grupo nuevo, el primero libre): para «Grupo 2» cuando va sin nombre.
    val n = if (nuevo) t.nuevo ?: 0 else numero
    // Las cuentas marcadas y la que lo lleva, por quién es cada una ([claveEnLaHoja], v1.311), no por su lugar: con la hoja abierta la app puede
    // cambiar de lugar a dos cuentas al reconectar, y la hoja guardaba con los lugares de antes (otras cuentas, otro líder).
    val conCuenta = if (nuevo) nav.nuevoCon?.let { l -> t.cuentas.firstOrNull { it.lugar == l } }?.let { t.claveEnLaHoja(it) } else null
    var nombre by remember { mutableStateOf(g?.nombre.orEmpty()) }
    var cuentas by remember { mutableStateOf(if (g != null) t.deGrupo(numero).map { t.claveEnLaHoja(it) }.toSet() else setOfNotNull(conCuenta)) }
    var lider by remember { mutableStateOf(g?.lugarLider?.let { l -> t.cuentas.firstOrNull { it.lugar == l } }?.let { t.claveEnLaHoja(it) } ?: conCuenta) }
    var exp by remember { mutableStateOf(g?.expRepartida ?: true) }
    var botin by remember { mutableStateOf(g?.botinComun ?: true) }
    // En dos teléfonos (v1.385): quién lo lleva y la contraseña con que entra el otro (en uno nuevo, una al azar).
    val comoIba = remember { g?.dosTelefonos?.let { if (it.lleva) OtroTelefono.LLEVA else OtroTelefono.SE_UNE } }
    var otro by remember { mutableStateOf(comoIba ?: OtroTelefono.NO) }
    var contrasena by remember { mutableStateOf(g?.dosTelefonos?.contrasena ?: ContrasenaDelGrupo.nueva()) }
    var quitando by remember { mutableStateOf(false) }
    val foco = LocalFocusManager.current
    // Las marcadas, con su lugar de ahora (el que se guarda).
    val marcadas = t.cuentas.filter { t.claveEnLaHoja(it) in cuentas }
    val lugares = marcadas.map { it.lugar }.toSet()
    // Sin elegir (o si quitaste a la elegida), lo lleva la primera, como en el núcleo.
    val quienLleva = marcadas.firstOrNull { t.claveEnLaHoja(it) == lider }?.lugar ?: lugares.minOrNull()
    val limpio = NombreDelGrupo.limpio(nombre)
    val seUne = otro == OtroTelefono.SE_UNE
    // En dos teléfonos, sin nombre o sin contraseña el otro no lo encuentra.
    val leFalta = when {
        otro != OtroTelefono.LLEVA -> null
        limpio.isEmpty() -> "Ponle un nombre al grupo: con él lo encuentra el otro teléfono."
        ContrasenaDelGrupo.limpia(contrasena).isEmpty() -> "Ponle una contraseña al grupo: con ella entra el otro teléfono."
        else -> null
    }
    val guardar = {
        foco.clearFocus()
        if (leFalta != null) nav.aviso.mostrar(leFalta) else {
            nav.aviso.mostrar(control.guardarGrupo(if (nuevo) null else numero, GrupoEditado(limpio, lugares, quienLleva, exp, botin, otro, contrasena)))
            nav.grupoAbierto = null; nav.nuevoCon = null
        }
    }
    CuerpoDeHoja {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).background(c.acento.al(0.14f), redondo(12f)), contentAlignment = Alignment.Center) {
                Icono(if (nuevo) "plus" else "users", c.acento, 21f)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto(if (nuevo) "Grupo nuevo" else g?.titulo ?: "Grupo $numero", letra(18f, 700, c.tinta), lineas = 1)
                Texto(if (nuevo) "Ponle nombre y elige sus cuentas" else if (seUne) "Lo lleva tu otro teléfono" else "Nombre, cuentas, líder y reglas", letra(12.5f, 500, c.tinta3), lineas = 1)
            }
            BotonIcono("x", descripcion = "Cerrar") { nav.grupoAbierto = null; nav.nuevoCon = null }
        }
        // El nombre, arriba de todo: como se ve en la app y en la lista de grupos del juego. El que se unió al del otro teléfono se llama como allá.
        if (!seUne) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Texto("NOMBRE DEL GRUPO", rotulo(), Modifier.weight(1f), lineas = 1)
                Texto("${limpio.length}/${NombreDelGrupo.MAX}", letra(12f, 600, c.tinta3, cifras = true), lineas = 1)
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).background(c.superficieAlta, redondo(12f)).marco(c.acento.al(0.45f), redondo(12f))
                .padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icono("pencil", c.tinta3, 16f)
                CampoDeTexto(nombre, "Grupo $n", Modifier.weight(1f).semantics { contentDescription = "Nombre del grupo" }, letra(16f, 600, c.tinta),
                    alListo = if (nuevo) null else guardar) { nombre = it.take(NombreDelGrupo.MAX) }
                if (nombre.isNotEmpty()) Box(Modifier.size(36.dp).presionable(0.9f) { nombre = "" }, contentAlignment = Alignment.Center) {
                    Icono("x", c.tinta3, 16f, descripcion = "Borrar el nombre")
                }
            }
            val ahora = g?.nombreAhora
            Texto(buildString {
                append("Así lo ves en la app y así lo ven todos en la lista de grupos del juego. Vacío: «Grupo $n» en la app y, en el juego, el nombre de su líder.")
                if (ahora != null) {
                    append(" Ahora en el juego se llama «$ahora».")
                    val queda = limpio.ifEmpty { null }
                    if (queda != null && queda != ahora) append(" El juego no deja cambiarle el nombre a un grupo armado: al guardar, su líder lo vuelve a crear con «$queda» y las demás entran solas.")
                }
            }, letra(12f, 500, c.tinta3, alto = 1.4f))
        }
        // Repartirlo en dos teléfonos (v1.385), con su código para el otro. Al encenderlo sin nombre, uno con el de quien lo lleva (si ya se sabe quién es).
        SeccionDosTelefonos(otro, limpio, contrasena, ocupado = t.grupos.firstOrNull { it.numero != numero && it.dosTelefonos != null }?.titulo, control, nav,
            alCambiar = { si ->
                otro = if (si) comoIba ?: OtroTelefono.LLEVA else OtroTelefono.NO
                if (otro == OtroTelefono.LLEVA && limpio.isEmpty())
                    marcadas.firstOrNull { it.lugar == quienLleva }?.takeIf { it.clase.isNotBlank() }?.let { nombre = NombreDelGrupo.limpio("Los de ${it.nombre}") }
            }) { contrasena = it }
        // Sus cuentas: todas las guardadas, con dónde están ahora (la que viene de otro grupo sale de él; la que desmarcas, juega sola).
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Texto("SUS CUENTAS", rotulo(), Modifier.weight(1f), lineas = 1)
                Texto("${marcadas.size} de ${t.cuentas.size}", letra(12f, 600, c.tinta3, cifras = true), lineas = 1)
            }
            TarjetaLista {
                t.cuentas.forEachIndexed { i, cu ->
                    if (i > 0) Separador()
                    val clave = t.claveEnLaHoja(cu)
                    CasillaDeCuenta(cu, clave in cuentas, dondeEsta(cu, t, if (nuevo) null else numero)) { si ->
                        cuentas = if (si) cuentas + clave else cuentas - clave
                    }
                }
            }
            Texto(when {
                otro != OtroTelefono.NO -> if (marcadas.isEmpty()) "Marca las que juegan en este teléfono: al menos una."
                    else "Marca solo las que juegan en este teléfono. Las que desmarcas no se conectan aquí: el juego deja una sola conexión por cuenta."
                marcadas.isEmpty() -> "Marca 2 cuentas o más para armarlo en el juego."
                marcadas.size == 1 -> "Con una sola cuenta no se arma: juega sola hasta que marques otra."
                else -> "Se arma en el juego con estas ${marcadas.size}. Las que vienen de otro grupo salen de él; las que desmarcas juegan solas."
            }, letra(12f, 500, if (marcadas.size < (if (otro != OtroTelefono.NO) 1 else 2)) c.ambar else c.tinta3, alto = 1.4f))
        }
        if (marcadas.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto(if (seUne) "QUIÉN VA DELANTE AQUÍ" else "QUIÉN LO LLEVA", rotulo(), lineas = 1)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                marcadas.forEach { cu ->
                    Chip(cu.nombre, cu.lugar == quienLleva, Modifier.semantics { contentDescription = "Que lo lleve ${cu.nombre}" },
                        relleno = PaddingValues(horizontal = 13.dp, vertical = 9.dp)) { lider = t.claveEnLaHoja(cu) }
                }
            }
            Texto(if (seUne) "Sigue al líder del otro teléfono y, si ese falta, lleva el grupo mientras tanto."
                else "Elige el mapa, arma el grupo en el juego y las demás lo siguen.", letra(12f, 500, c.tinta3, alto = 1.4f))
        }
        // Las reglas las pone quien lo lleva.
        if (!seUne) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("SUS REGLAS", rotulo(), lineas = 1)
            TarjetaLista {
                FilaInterruptor("EXP en partes iguales", exp) { exp = it }
                Separador()
                FilaInterruptor("Botín en bolsa común", botin) { botin = it }
            }
            // Quién puede entrar solo (v1.379; Angel: «busca porque entraron 2 ajenos al grupo»).
            Texto("En el Buscador de Grupos del juego va en «Privado», con contraseña: entran tus cuentas y a quien invite su líder. Si queda en «Público», " +
                "la app lo cierra y saca a quien haya entrado solo.", letra(12f, 500, c.tinta3, alto = 1.4f))
        }
        BotonPrincipal(if (nuevo) "Crear grupo" else "Guardar", Modifier.fillMaxWidth().semantics { contentDescription = if (nuevo) "Crear el grupo" else "Guardar el grupo" },
            alto = 50f, tam = 15f) { guardar() }
        if (!nuevo && g != null) {
            if (!quitando) BotonDelineado("Quitar grupo", Modifier.fillMaxWidth(), color = c.rojo, borde = c.rojo.al(0.5f), alto = 44f, radio = 12f, tam = 14f) {
                quitando = true
            } else Column(Modifier.fillMaxWidth().background(c.rojo.al(0.08f), redondo(14f)).marco(c.rojo.al(0.4f), redondo(14f)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val suyas = t.deGrupo(numero)
                val nombres = suyas.map { it.nombre }
                Texto("¿Quitar ${g.titulo}? " + (if (suyas.isEmpty()) "No tiene cuentas." else if (suyas.size == 1) "${nombres[0]} juega sola."
                    else nombres.dropLast(1).joinToString(", ") + " y " + nombres.last() + " juegan solas."), letra(13.5f, 500, c.tinta, alto = 1.35f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BotonSecundario("No", Modifier.weight(1f), alto = 42f) { quitando = false }
                    BotonDelineado("Sí, quitarlo", Modifier.weight(1f), color = c.rojo, borde = c.rojo.al(0.5f), alto = 42f, radio = 12f, tam = 13.5f) {
                        nav.aviso.mostrar(control.quitarGrupo(numero)); nav.grupoAbierto = null
                    }
                }
            }
        }
    }
}

/**
 * Cómo sigue la hoja de un grupo a [cu] (v1.311): por quién es ([CuentaEnGruposVista.id], su usuario y su personaje), como la hoja de una
 * cuenta. Al reconectar, la app pone en el lugar 0 a la cuenta que lleva el primero de tus grupos (cambia de lugar a dos cuentas) y la hoja
 * abierta guardaba con los lugares de antes: metía en el grupo a otra cuenta y le cambiaba el líder. Sin id, o con dos cuentas iguales, por su
 * lugar.
 */
internal fun TusGruposVista.claveEnLaHoja(cu: CuentaEnGruposVista): String =
    if (cu.id.isNotEmpty() && cuentas.count { it.id == cu.id } == 1) "u:" + cu.id else "l" + cu.lugar

/** Dónde está [cu] ahora, para la casilla de la hoja de un grupo ([este]: el número del grupo que se edita; null, uno nuevo). */
internal fun dondeEsta(cu: CuentaEnGruposVista, t: TusGruposVista, este: Int?): String {
    val lleva = if (cu.lider) " · lo lleva" else ""
    return when {
        este != null && cu.grupo == este -> "En este grupo$lleva"
        cu.grupo > 0 -> "Ahora en ${t.titulo(cu.grupo)}$lleva"
        cu.grupo == TusGruposVista.SOLA -> "Ahora juega sola"
        else -> "Ahora no se conecta"
    }
}

/** Una cuenta en la hoja de un grupo: su casilla, el icono de su clase, su nombre, su clase y nivel y dónde está ahora. */
@Composable
internal fun CasillaDeCuenta(cu: CuentaEnGruposVista, marcada: Boolean, donde: String, alCambiar: (Boolean) -> Unit) {
    val c = ro
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).filaTocable { alCambiar(!marcada) }.padding(horizontal = 14.dp, vertical = 8.dp)
        .semantics(mergeDescendants = true) {
            role = Role.Checkbox; stateDescription = if (marcada) "En el grupo" else "Fuera del grupo"; contentDescription = "${cu.nombre}: $donde"
        },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(22.dp).background(if (marcada) c.acento else androidx.compose.ui.graphics.Color.Transparent, redondo(6f))
            .marco(if (marcada) c.acento else c.bordeFuerte, redondo(6f), 2.dp), contentAlignment = Alignment.Center) {
            if (marcada) Icono("check", c.fondo, 14f, trazo = 3f)
        }
        Icono(cu.icono, colorDeCuenta(cu), 17f)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(cu.nombre, letra(15f, 600, c.tinta), lineas = 1)
            Texto(listOf(cu.detalle, donde).filter { it.isNotBlank() }.joinToString(" · "), letra(12.5f, 500, c.tinta3, alto = 1.3f), lineas = 2)
        }
    }
}
