package roidle.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Conectar (v1.292): con cuentas guardadas, tus grupos y «Conectar» (todas las que no apagaste), «Cuentas y grupos» y el líder en el navegador;
 * debajo, «Agregar otra cuenta» (usuario, contraseña y personaje). Sin cuentas, ese formulario y «Conectar». Antes el formulario era siempre el de
 * «tu principal» y las demás eran «acompañantes». Debajo, en una lista (v1.393): «Agregar otra cuenta», «Crear cuenta o personaje», que se hace paso a
 * paso en su propia pantalla ([HojaDeCrear]; antes eran dos formularios largos que se abrían en medio de esta, y para «Crear personaje» había que
 * escribir arriba la cuenta), y las guardadas sin usar. Al final, plegadas, las cuentas que creó la app, con sus datos.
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
    val t = v.grupos
    // Con cuentas guardadas el formulario es para agregar otra: plegado hasta que lo abras (o lo llene «Pegar»).
    var agregar by rememberSaveable { mutableStateOf(false) }
    // Con el ojo abierto la contraseña se ve: sin capturas de pantalla mientras tanto (v1.267).
    ProtegerDeCapturas(ver && contrasena.isNotEmpty())
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to c.fondoBrillo, 0.42f to c.fondo))) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Texto(if (v.version.isNotBlank()) "v${v.version}" else "", letra(12f, 500, c.apagado), Modifier.weight(1f), lineas = 1)
                Box(Modifier.size(46.dp).presionable(0.92f) { nav.cuentas = true }.background(c.superficie, redondo(14f)).marco(c.borde, redondo(14f)),
                    contentAlignment = Alignment.Center) {
                    Icono("settings", c.tinta2, 20f, descripcion = "Cuentas")
                }
            }
            Column(Modifier.padding(top = 18.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TituloOrnamental("RO Idle", 32f)
                Texto(if (t == null) "Conecta tu cuenta y caza sola." else "Conecta tus cuentas y cada grupo caza solo.", letra(14f, 500, c.tinta2),
                    Modifier.padding(horizontal = 4.dp))
            }
            if (t != null) TarjetaDeTusCuentas(t, control, nav)
            val formulario = t == null || agregar || usuario.isNotEmpty() || nav.copiadas.isNotEmpty()
            if (formulario) Tarjeta(radio = 20f, degradado = true, borde = c.acento.al(0.35f), relleno = PaddingValues(16.dp), espacio = 12f) {
                if (t != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    Texto("Agregar otra cuenta", letra(15f, 600, c.tinta), Modifier.weight(1f), lineas = 1)
                    Box(Modifier.size(40.dp).presionable(0.92f) { agregar = false; usuario = ""; contrasena = ""; personaje = ""; nav.copiadas = emptyList() },
                        contentAlignment = Alignment.Center) { Icono("x", c.tinta2, 16f, descripcion = "Cerrar") }
                }
                // Pegar una cuenta copiada (v1.261): con una, va a los campos; con varias, se elige cuál.
                fun poner(x: CredencialVista) {
                    usuario = x.usuario; contrasena = x.contrasena; personaje = x.personaje; nav.copiadas = emptyList()
                    nav.aviso.mostrar("Listo: ${control.quienEs(x.usuario, x.personaje).nombre} está arriba. Toca «${if (t == null) "Conectar" else "Agregar y conectar"}».")
                }
                fun repartir(l: List<CredencialVista>) { if (l.size == 1) poner(l[0]) else nav.copiadas = l }
                Campo("Usuario del juego", usuario, teclado = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    alPegar = {
                        val l = control.cuentasCopiadas()
                        if (l.isEmpty()) nav.aviso.mostrar("No encontré usuario y contraseña en lo copiado. Copia una cuenta de la app (o líneas " +
                            "«Usuario: …» y «Contraseña: …», o «usuario:contraseña») y vuelve a tocar «Pegar».")
                        else repartir(l)
                    }) { nuevo ->
                    // Si pegaste un bloque entero (con saltos de línea o tabuladores), cada dato va a su campo.
                    val bloque = '\n' in nuevo || '\t' in nuevo
                    val l = if (bloque) control.leerCuentas(nuevo) else emptyList()
                    when {
                        l.isNotEmpty() -> repartir(l)
                        // Un bloque sin cuenta: su primera línea (el usuario no lleva saltos de línea ni tabuladores).
                        bloque -> usuario = nuevo.split('\n', '\t').map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
                        else -> usuario = nuevo
                    }
                }
                Campo("Contraseña", contrasena, secreto = !ver, ojo = ver, alOjo = { ver = !ver },
                    teclado = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next)) { contrasena = it }
                Campo("Personaje: nombre o ranura (vacío = el primero)", personaje) { personaje = it }
                if (nav.copiadas.isNotEmpty()) ElegirCopiada(nav.copiadas, control, alElegir = { poner(it) }, alCerrar = { nav.copiadas = emptyList() })
                if (t != null) Texto("Va en tu primer grupo; después la cambias en Cuentas y grupos.", letra(12.5f, 500, c.tinta3, alto = 1.35f))
                BotonPrincipal(if (t == null) "Conectar" else "Agregar y conectar", Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    nav.aviso.mostrar(control.conectar(usuario.trim(), contrasena, personaje.trim()))
                }
            }
            if (v.motivoParada.isNotBlank()) {
                Row(Modifier.fillMaxWidth().background(c.rojo.al(0.1f), redondo(16f)).marco(c.rojo.al(0.4f), redondo(16f))
                    .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icono("circle-alert", c.rojo, 18f)
                    Texto("Se detuvo: ${v.motivoParada}", letra(14f, 500, c.tinta, alto = 1.35f), Modifier.weight(1f))
                }
            }
            if (v.aMano.isNotEmpty()) {
                Texto("A mano en el navegador: ${v.aMano.joinToString { it.nombre }}. Al tocar «Conectar», la app los retoma a todos.",
                    letra(13f, 500, c.ambar, alto = 1.4f), Modifier.padding(horizontal = 4.dp))
            }

            // ── Más cuentas y personajes (v1.393: en una lista; lo de crear, paso a paso en su pantalla) ──
            LoQueSeEstaCreando(control, nav)
            TarjetaLista {
                if (!formulario) {
                    FilaDeInicio("user-plus", "Agregar otra cuenta", "Una que ya tienes: su usuario y su contraseña.") { agregar = true }
                    Separador()
                }
                FilaDeInicio("sparkles", "Crear cuenta o personaje", "Paso a paso; los datos los inventa la app.") { nav.abrirCrear(control) }
                if (v.sinUsar.isNotEmpty()) {
                    Separador()
                    FilaDeInicio("key-round", "Guardadas, sin usar · ${v.sinUsar.size}", v.sinUsar.joinToString(", ") { it.quien.nombre }) { nav.cuentas = true }
                }
            }
            CuentasCreadas(v, control, nav)

            Texto("La app sigue conectada con la pantalla apagada; el bot del juego caza en el servidor mientras esté conectada.",
                letra(12.5f, 500, c.tinta3, alto = 1.4f), Modifier.padding(horizontal = 4.dp))
        }
    }
}

/**
 * Tus cuentas guardadas (v1.292): cada grupo con las suyas (su líder primero; v1.377: cada una con su clase y su nivel), las que juegan solas y
 * las apagadas; «Conectar» (todas las que no
 * apagaste), «Cuentas y grupos» (donde se cambia todo eso) y el líder en el navegador. v1.301: cada grupo se toca para editarlo (su hoja: nombre,
 * cuentas, quién lo lleva y reglas) y las solas o apagadas abren Cuentas y grupos.
 */
@Composable
private fun TarjetaDeTusCuentas(t: TusGruposVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val conectan = t.cuentas.count { it.grupo != TusGruposVista.APAGADA }
    Tarjeta(radio = 20f, degradado = true, borde = c.acento.al(0.35f), relleno = PaddingValues(16.dp), espacio = 8f) {
        Texto("Tus cuentas", letra(15f, 600, c.tinta), lineas = 1)
        t.grupos.forEach { g ->
            val suyas = t.deGrupo(g.numero)
            FilaDeTusCuentas(if (g.armado) "users" else "user", g.titulo, suyas, nota = when {
                suyas.isEmpty() -> "Sin cuentas todavía"
                g.dosTelefonos != null -> if (g.dosTelefonos.lleva) "En dos teléfonos: lo lleva este" else "En dos teléfonos: lo lleva el otro"
                g.armado -> null
                else -> "Juega sola hasta que le agregues otra"
            }, descripcion = "Editar ${g.titulo}") { nav.nuevoCon = null; nav.grupoAbierto = g.numero }
        }
        if (t.solas.isNotEmpty()) FilaDeTusCuentas("user", if (t.solas.size == 1) "Sola" else "Solas", t.solas) { nav.cuentas = true }
        if (t.apagadas.isNotEmpty()) FilaDeTusCuentas("power", if (t.apagadas.size == 1) "Apagada" else "Apagadas", t.apagadas,
            nota = if (t.apagadas.size == 1) "No se conecta" else "No se conectan", apagada = true) { nav.cuentas = true }
        BotonPrincipal(if (conectan <= 1) "Conectar" else "Conectar las $conectan", Modifier.fillMaxWidth().padding(top = 2.dp)) {
            nav.aviso.mostrar(control.conectar("", "", ""))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val relleno = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
            BotonSecundario("Cuentas y grupos", Modifier.weight(1f), alto = 44f, relleno = relleno, icono = "users") { nav.cuentas = true }
            BotonSecundario("Líder en navegador", Modifier.weight(1f), alto = 44f, relleno = relleno, icono = "globe") {
                nav.aviso.mostrar(control.conectarConLiderEnNavegador())
            }
        }
    }
}

/**
 * Una parte de Tus cuentas: el icono, el grupo (o «Solas»), sus cuentas (una por renglón: su personaje, su clase y su nivel; v1.377) y [nota]; se
 * toca (v1.301) para editar el grupo o abrir Cuentas y grupos.
 */
@Composable
private fun FilaDeTusCuentas(icono: String, titulo: String, cuentas: List<CuentaEnGruposVista>, nota: String? = null, apagada: Boolean = false,
                             descripcion: String? = null, alTocar: () -> Unit) {
    val c = ro
    Row(Modifier.fillMaxWidth().clip(redondo(10f)).filaTocable(alTocar = alTocar).padding(vertical = 6.dp)
        .then(if (descripcion != null) Modifier.semantics { contentDescription = descripcion } else Modifier),
        verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icono(icono, if (apagada) c.apagado else c.acento, 16f, Modifier.padding(top = 2.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Texto(titulo, letra(13.5f, 600, if (apagada) c.tinta2 else c.tinta), lineas = 1)
            if (cuentas.isNotEmpty()) RenglonesDeCuentas(cuentas.map { it.renglon }, apagadas = apagada)
            if (nota != null) Texto(nota, letra(12.5f, 500, c.tinta3, alto = 1.35f))
        }
        Icono("chevron-right", c.tinta3, 16f, Modifier.padding(top = 2.dp))
    }
}

/** Una de las entradas de abajo de la pantalla de inicio (v1.393): su icono, qué es y, debajo, cómo se hace. */
@Composable
internal fun FilaDeInicio(icono: String, titulo: String, detalle: String, alTocar: () -> Unit) {
    val c = ro
    Row(Modifier.fillMaxWidth().heightIn(min = 62.dp).filaTocable(alTocar = alTocar).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).background(c.acento.al(0.13f), CircleShape), contentAlignment = Alignment.Center) { Icono(icono, c.acento, 17f) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(titulo, letra(15f, 600, c.tinta), lineas = 1)
            Texto(detalle, letra(12.5f, 500, c.tinta3, alto = 1.3f), lineas = 2)
        }
        Icono("chevron-right", c.tinta3, 16f)
    }
}

/** Anterior y siguiente (como las flechas del juego), con lo elegido en medio. */
@Composable
internal fun Selector(texto: String, alMenos: () -> Unit, alMas: () -> Unit) {
    val c = ro
    Row(Modifier.fillMaxWidth().height(48.dp).background(c.superficie, redondo(14f)).marco(c.bordeFuerte, redondo(14f)),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).presionable(0.92f, alTocar = alMenos), contentAlignment = Alignment.Center) { Icono("minus", c.tinta2, 18f, descripcion = "Anterior") }
        Texto(texto, letra(14.5f, 600, c.tinta), Modifier.weight(1f), lineas = 1, alinear = TextAlign.Center)
        Box(Modifier.size(44.dp).presionable(0.92f, alTocar = alMas), contentAlignment = Alignment.Center) { Icono("plus", c.tinta2, 18f, descripcion = "Siguiente") }
    }
}

/** Un campo de la pantalla de conectar (alto 52, como el buscador). [alPegar] (v1.261): el botón «Pegar» a la derecha. */
@Composable
internal fun Campo(pista: String, texto: String, secreto: Boolean = false, ojo: Boolean? = null, alOjo: (() -> Unit)? = null,
                  teclado: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), alPegar: (() -> Unit)? = null, alCambiar: (String) -> Unit) {
    val c = ro
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).background(c.superficie, redondo(14f)).marco(c.bordeFuerte, redondo(14f))
        .padding(start = 14.dp, end = if (alOjo != null || alPegar != null) 4.dp else 14.dp), verticalAlignment = Alignment.CenterVertically) {
        CampoDeTexto(texto, pista, Modifier.weight(1f), letra(15f, 500, c.tinta), secreto = secreto, teclado = teclado, alCambiar = alCambiar)
        if (alOjo != null) {
            Box(Modifier.size(44.dp).presionable(0.92f, alTocar = alOjo), contentAlignment = Alignment.Center) {
                Icono(if (ojo == true) "eye-off" else "eye", c.tinta2, 18f, descripcion = if (ojo == true) "Ocultar" else "Mostrar")
            }
        }
        if (alPegar != null) {
            Row(Modifier.heightIn(min = 44.dp).presionable(0.94f, alTocar = alPegar).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icono("clipboard-paste", c.acento, 16f)
                Texto("Pegar", letra(13.5f, 600, c.acento), lineas = 1)
            }
        }
    }
}
