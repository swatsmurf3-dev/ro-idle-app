package roidle.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import roidle.nucleo.CrearPersonaje
import roidle.nucleo.CuentasNuevas

/**
 * Los pasos de «Cuenta o personaje nuevo» (v1.393): [DONDE], en una cuenta nueva o en una que ya tienes; [PERSONAJE], su nombre y cómo se ve; [CUENTA],
 * tu correo y los datos que inventó la app (solo en una cuenta nueva).
 */
enum class PasoDeCrear { DONDE, PERSONAJE, CUENTA }

/** Lo que se ve: un paso o cómo va lo que ya se mandó al juego. */
private enum class PantallaDeCrear { DONDE, PERSONAJE, CUENTA, VA_LA_CUENTA, VA_EL_PERSONAJE }

private fun pantallaDeCrear(paso: PasoDeCrear, enOtra: CredencialVista?, cuenta: CuentaNuevaVista?, creacion: CreacionVista): PantallaDeCrear = when {
    paso == PasoDeCrear.DONDE -> PantallaDeCrear.DONDE
    enOtra != null -> if (creacion.estado == EstadoCreacion.NADA) PantallaDeCrear.PERSONAJE else PantallaDeCrear.VA_EL_PERSONAJE
    cuenta != null && cuenta.estado != EstadoCuentaNueva.BORRADOR -> PantallaDeCrear.VA_LA_CUENTA
    paso == PasoDeCrear.CUENTA -> PantallaDeCrear.CUENTA
    else -> PantallaDeCrear.PERSONAJE
}

/**
 * «Cuenta o personaje nuevo» (v1.393; Angel: «Puede hacer más organizada o más fácil lo que viene siendo la creación de personajes de las cuentas, ya que
 * es muy revuelto el proceso actual»): una cosa por pantalla. Primero dónde va (una cuenta nueva, o una de las tuyas sin escribir nada), después el
 * personaje, después la cuenta (si es nueva), y cómo va, con lo que ya está hecho. Antes eran dos formularios largos que se abrían en medio de la pantalla
 * de inicio, con todos los datos juntos; para crear un personaje había que escribir arriba la cuenta, en el formulario de «Agregar otra cuenta».
 *
 * Se puede cerrar mientras crea: sigue solo, y la pantalla de inicio dice cómo va ([LoQueSeEstaCreando]).
 */
@Composable
fun HojaDeCrear(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    // El último paso, mientras la hoja baja.
    val ultimo = remember { arrayOf(PasoDeCrear.DONDE) }
    nav.crear?.let { ultimo[0] = it }
    val pantalla = pantallaDeCrear(ultimo[0], nav.crearEn, control.cuentaNueva, control.creacion)
    val nueva = nav.crearEn == null
    val de = if (nueva) 3 else 2
    val numero = when (pantalla) { PantallaDeCrear.DONDE -> 1; PantallaDeCrear.PERSONAJE -> 2; PantallaDeCrear.CUENTA -> 3; else -> null }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (pantalla == PantallaDeCrear.PERSONAJE || pantalla == PantallaDeCrear.CUENTA)
                    BotonIcono("chevron-left", color = c.tinta, descripcion = "Volver al paso de antes") { nav.atrasEnCrear(control) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Texto("Cuenta o personaje nuevo", cifra(18f, c.tinta, peso = 700), lineas = 1)
                    Texto(if (numero == null) "Cómo va" else if (pantalla == PantallaDeCrear.DONDE) "Paso 1" else "Paso $numero de $de", letra(12.5f, 500, c.tinta3), lineas = 1)
                }
                BotonIcono("x", color = c.tinta, descripcion = "Cerrar") { nav.crear = null }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..de).forEach { i -> Box(Modifier.weight(1f).height(4.dp).background(if (i <= (numero ?: de)) c.acento else c.bordeFuerte, redondo(2f))) }
            }
        }
        key(pantalla) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(remember { ScrollState(0) }).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (pantalla) {
                    PantallaDeCrear.DONDE -> Donde(v, control, nav)
                    PantallaDeCrear.PERSONAJE -> ElPersonaje(control, nav)
                    PantallaDeCrear.CUENTA -> LaCuenta(control, nav)
                    PantallaDeCrear.VA_LA_CUENTA -> control.cuentaNueva?.let { ComoVaLaCuenta(it, control, nav) }
                    PantallaDeCrear.VA_EL_PERSONAJE -> nav.crearEn?.let { ComoVaElPersonaje(it, v, control, nav) }
                }
            }
        }
    }
}

// ── Paso 1: dónde ───────────────────────────────────────────────────────────────────────────────

@Composable
private fun ColumnScope.Donde(v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Pregunta("¿Dónde va el personaje nuevo?")
    // Las que se crearon y se quedaron sin personaje: con un toque sigue.
    val aMedias = control.cuentasCreadas.filter { it.personaje.isBlank() }
    if (aMedias.isNotEmpty()) TarjetaLista(borde = c.ambar.al(0.5f)) {
        aMedias.forEachIndexed { i, x ->
            if (i > 0) Separador()
            FilaParaElegir("hourglass", if (x.creando) "Creando el personaje de ${x.usuario}" else "Terminar ${x.usuario}",
                if (x.creando) "Toca para ver cómo va" else "La cuenta ya está en el juego: falta su personaje") {
                nav.crearEn = null
                nav.aviso.mostrar(control.crearPersonajeDeCuentaNueva(x.id))
                nav.crear = PasoDeCrear.CUENTA
            }
        }
    }
    TarjetaLista {
        FilaDeInicio("user-plus", "En una cuenta nueva", "La app inventa los datos; tú pones tu correo.") {
            // El borrador que quedó de antes sigue; si no hay, datos nuevos.
            if (control.cuentaNueva?.estado != EstadoCuentaNueva.BORRADOR) nav.aviso.mostrar(control.generarCuenta(control.cuentaNueva?.femenino == true))
            nav.crearEn = null; nav.crear = PasoDeCrear.PERSONAJE
        }
    }
    Texto("EN UNA CUENTA QUE YA TENGO", rotulo(), Modifier.padding(top = 4.dp), lineas = 1)
    if (v.activa) {
        Caja(c.ambar, "info") {
            Texto("Para crearlo, la app tiene que entrar a esa cuenta, y ahora está cazando. Toca «Desconectar a todos» en Ajustes y vuelve aquí. " +
                "En una cuenta nueva sí se puede ahora.", letra(13f, 500, c.tinta2, alto = 1.4f))
        }
        return
    }
    fun en(x: CredencialVista?) {
        if (x == null) { nav.aviso.mostrar("Esa cuenta ya no está guardada."); return }
        if (nav.personajeNuevo.nombre.isBlank()) nav.personajeNuevo = nav.personajeNuevo.copy(nombre = control.inventarNombre())
        nav.crearEn = x; nav.crear = PasoDeCrear.PERSONAJE
    }
    var escribir by remember { mutableStateOf(false) }
    val enLaApp = v.grupos?.cuentas.orEmpty()
    TarjetaLista {
        enLaApp.forEach { x -> FilaParaElegir(x.icono, x.nombre, x.clase) { en(control.credencialesDe("l${x.lugar}")) }; Separador() }
        v.sinUsar.forEach { x ->
            FilaParaElegir(x.quien.icono, x.quien.nombre, listOf(x.quien.detalle, "sin usar").filter { it.isNotBlank() }.joinToString(" · ")) { en(control.credencialesDe("u:${x.usuario}")) }
            Separador()
        }
        FilaParaElegir("log-in", "Otra cuenta", "Escribe su usuario y su contraseña") { escribir = !escribir }
    }
    if (escribir) {
        var usuario by remember { mutableStateOf("") }
        var contrasena by remember { mutableStateOf("") }
        var ver by remember { mutableStateOf(false) }
        ProtegerDeCapturas(ver && contrasena.isNotEmpty())
        Campo("Usuario del juego", usuario, teclado = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)) { usuario = it }
        Campo("Contraseña", contrasena, secreto = !ver, ojo = ver, alOjo = { ver = !ver }, teclado = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)) { contrasena = it }
        val lista = usuario.isNotBlank() && contrasena.isNotEmpty()
        BotonPrincipal("Siguiente: el personaje", Modifier.fillMaxWidth(), activo = lista) { en(CredencialVista(usuario.trim(), contrasena)) }
    }
}

// ── Paso 2: el personaje ────────────────────────────────────────────────────────────────────────

/** El nombre (viene uno inventado), el sexo y, plegado, el cabello. El de una cuenta nueva se guarda con ella; el otro, mientras la app está abierta. */
@Composable
private fun ColumnScope.ElPersonaje(control: ControlUi, nav: EstadoNav) {
    val c = ro
    val en = nav.crearEn
    val cn = control.cuentaNueva
    if (en == null) LaunchedEffect(cn == null) { if (cn == null) nav.aviso.mostrar(control.generarCuenta(false)) }
    var d by remember(en, cn?.id) {
        mutableStateOf(if (en != null) nav.personajeNuevo else cn?.let { NuevoPersonajeVista(it.personaje, it.femenino, it.peinado, it.color) } ?: NuevoPersonajeVista("", false, 1, 0))
    }
    fun cambiar(n: NuevoPersonajeVista) {
        d = n
        if (en != null) nav.personajeNuevo = n
        else cn?.let { control.cambiarCuentaNueva(it.copy(personaje = n.nombre, femenino = n.femenino, peinado = n.peinado, color = n.color)) }
    }
    val rechazo = if (d.nombre.isBlank()) null else control.revisarNombre(d.nombre)
    val sirve = d.nombre.isNotBlank() && rechazo == null

    Pregunta("¿Cómo se llama?")
    if (en != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icono("key-round", c.tinta3, 15f)
        val q = control.quienEs(en.usuario, en.personaje)
        Texto("Va en la cuenta de ${q.nombre}, en un espacio libre.", letra(13f, 500, c.tinta2, alto = 1.35f), Modifier.weight(1f))
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).background(c.superficie, redondo(14f))
            .marco(if (rechazo != null) c.rojo.al(0.6f) else c.bordeFuerte, redondo(14f)).padding(start = 14.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            CampoDeTexto(d.nombre, "Como lo verán los demás", Modifier.weight(1f), letra(17f, 600, c.tinta), teclado = KeyboardOptions(imeAction = ImeAction.Done)) { cambiar(d.copy(nombre = it)) }
            if (d.nombre.isNotBlank()) Icono(if (sirve) "check" else "x", if (sirve) c.verde else c.rojo, 18f)
        }
        when {
            d.nombre.isBlank() -> Texto("De 4 a 23 letras, sin espacios: letras, números y _ - . entre ellas.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
            rechazo != null -> Texto(rechazo, letra(12.5f, 500, c.rojo, alto = 1.4f))
        }
        BotonSecundario("Inventar otro nombre", Modifier.fillMaxWidth(), alto = 44f, icono = "dices") { cambiar(d.copy(nombre = control.inventarNombre())) }
    }
    ControlSegmentado(listOf("Masculino", "Femenino"), if (d.femenino) 1 else 0) { cambiar(d.copy(femenino = it == 1)) }
    var cabello by remember { mutableStateOf(false) }
    TarjetaLista {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { cabello = !cabello }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Texto("Cabello", letra(14.5f, 500, c.tinta), Modifier.weight(1f), lineas = 1)
            Texto("estilo ${d.peinado}, color ${d.color + 1}", letra(13f, 500, c.tinta3), lineas = 1)
            Icono(if (cabello) "chevron-up" else "chevron-down", c.tinta3, 17f)
        }
        if (cabello) Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto("ESTILO", rotulo(), lineas = 1)
                    Selector("${d.peinado} de 29", alMenos = { cambiar(d.copy(peinado = if (d.peinado <= 1) 29 else d.peinado - 1)) },
                        alMas = { cambiar(d.copy(peinado = if (d.peinado >= 29) 1 else d.peinado + 1)) })
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Texto("COLOR", rotulo(), lineas = 1)
                    Selector("${d.color + 1} de 9", alMenos = { cambiar(d.copy(color = if (d.color <= 0) 8 else d.color - 1)) },
                        alMas = { cambiar(d.copy(color = if (d.color >= 8) 0 else d.color + 1)) })
                }
            }
            Texto("Aquí no hay vista previa: lo verás en el juego.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
        }
    }
    if (en == null) BotonPrincipal("Siguiente: la cuenta", Modifier.fillMaxWidth(), activo = sirve && cn != null) { nav.crear = PasoDeCrear.CUENTA }
    else {
        BotonPrincipal("Crear personaje", Modifier.fillMaxWidth(), activo = sirve) { nav.aviso.mostrar(control.crearPersonaje(en.usuario, en.contrasena, d)) }
        Texto("La app entra a la cuenta solo para crearlo y sale. Empieza de Principiante, en el nivel 1.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
    }
}

// ── Paso 3: la cuenta ───────────────────────────────────────────────────────────────────────────

/** Tu correo, a la vista; lo que inventó la app, plegado (se abre solo si el juego rechazó algo de eso). Al final, la página del juego con todo escrito. */
@Composable
private fun ColumnScope.LaCuenta(control: ControlUi, nav: EstadoNav) {
    val c = ro
    val v = control.cuentaNueva ?: return
    // Al volver de la página rechazada, lo que quedó guardado (allí se puede haber cambiado algo).
    var d by remember(v.id, v.aviso) { mutableStateOf(v) }
    fun cambiar(n: CuentaNuevaVista) { d = n; control.cambiarCuentaNueva(n) }
    val rechazo = control.revisarCuentaNueva(d)
    val correoSirve = CuentasNuevas.correoValido(d.correo.trim())
    var abiertos by remember(v.id, v.aviso) { mutableStateOf(v.aviso.isNotBlank()) }
    LaunchedEffect(rechazo != null && correoSirve) { if (rechazo != null && correoSirve) abiertos = true }
    // La contraseña inventada, a la vista: sin capturas de pantalla mientras tanto (v1.267).
    ProtegerDeCapturas(abiertos)

    Pregunta("Tu correo")
    if (v.aviso.isNotBlank()) Caja(c.rojo, "circle-alert") {
        Texto("La página del juego dijo: «${v.aviso}». Cambia ese dato (o inventa otros) y vuelve a crearla.", letra(13.5f, 500, c.tinta, alto = 1.4f))
    }
    Dato("mail", "Tu correo", d.correo, tipo = KeyboardType.Email, pista = "tucorreo@gmail.com") { cambiar(d.copy(correo = it)) }
    Texto("El juego pide uno de verdad: ahí te llega «Olvidé mi contraseña». Puede ser el mismo en todas tus cuentas; la app lo recuerda.",
        letra(12.5f, 500, c.tinta3, alto = 1.4f))
    TarjetaLista {
        Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).filaTocable { abiertos = !abiertos }.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto("Lo demás lo inventó la app", letra(14.5f, 600, c.tinta), lineas = 1)
                Texto("Usuario ${d.usuario}, contraseña, nombre y teléfono", letra(12.5f, 500, c.tinta3, alto = 1.3f), lineas = 2)
            }
            Icono(if (abiertos) "chevron-up" else "chevron-down", c.tinta3, 17f)
        }
        if (abiertos) Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Dato("log-in", "Usuario", d.usuario, tipo = KeyboardType.Email) { cambiar(d.copy(usuario = it)) }
            Dato("key-round", "Contraseña", d.contrasena, tipo = KeyboardType.Password) { cambiar(d.copy(contrasena = it)) }
            Dato("user", "Nombre y apellido", d.nombre) { cambiar(d.copy(nombre = it)) }
            Dato("phone", "Teléfono", d.telefono, tipo = KeyboardType.Phone) { cambiar(d.copy(telefono = it)) }
            Texto("El teléfono es de ejemplo: no es de nadie.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
            BotonSecundario("Inventar otros", Modifier.fillMaxWidth(), alto = 44f, icono = "dices") {
                // El personaje que ya elegiste se queda.
                val pj = d
                nav.aviso.mostrar(control.generarCuenta(pj.femenino))
                control.cuentaNueva?.let { control.cambiarCuentaNueva(it.copy(personaje = pj.personaje, femenino = pj.femenino, peinado = pj.peinado, color = pj.color)) }
            }
        }
    }
    if (rechazo != null && d.correo.isNotBlank()) Texto(rechazo, letra(13f, 500, c.rojo, alto = 1.4f))
    BotonPrincipal("Crear la cuenta en el juego", Modifier.fillMaxWidth(), activo = rechazo == null) { nav.aviso.mostrar(control.crearCuenta()) }
    Texto("Se abre la página del juego con todo escrito: tú tocas «Registrarme» (y marcas «Confirma que eres humano» si lo pide). Al volver, la app crea a " +
        "${d.personaje} sola." + (if (v.destino.isBlank()) "" else " " + v.destino), letra(12.5f, 500, c.tinta3, alto = 1.4f))
}

// ── Cómo va ─────────────────────────────────────────────────────────────────────────────────────

private enum class Marca { HECHO, AHORA, FALTA, MAL }

/** Un renglón de cómo va: con su marca (hecho, haciéndose, falta o no se pudo), qué es y su detalle. */
@Composable
private fun Renglon(marca: Marca, titulo: String, detalle: String = "") {
    val c = ro
    val color = when (marca) { Marca.HECHO -> c.verde; Marca.AHORA -> c.acento; Marca.FALTA -> c.tinta3; Marca.MAL -> c.ambar }
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(28.dp).background(color.al(0.14f), CircleShape), contentAlignment = Alignment.Center) {
            Icono(when (marca) { Marca.HECHO -> "check"; Marca.AHORA -> "hourglass"; Marca.FALTA -> "minus"; Marca.MAL -> "circle-alert" }, color, 15f)
        }
        Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Texto(titulo, letra(14.5f, 600, if (marca == Marca.FALTA) c.tinta3 else c.tinta, alto = 1.3f), lineas = 2)
            if (detalle.isNotBlank()) Texto(detalle, letra(12.5f, 500, c.tinta3, alto = 1.4f))
        }
    }
}

/** El paso de la sesión en el juego, como lo dice ella (la fila, el pedido, el reintento), sin puntos repetidos (v1.260). */
private fun pasoEnPalabras(paso: String): String = paso.ifBlank { "Empezando" }.trimEnd('.', '…', ' ') + "…"

/** La cuenta nueva ya está en el juego: su personaje (creándose, sin poder crearse o listo) y dónde queda. */
@Composable
private fun ColumnScope.ComoVaLaCuenta(x: CuentaNuevaVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val relleno = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
    fun otra() { nav.aviso.mostrar(control.generarCuenta(x.femenino)); nav.crear = PasoDeCrear.PERSONAJE }
    Pregunta(when (x.estado) {
        EstadoCuentaNueva.CREANDO_PERSONAJE -> "Creando a ${x.personaje}"
        EstadoCuentaNueva.SIN_PERSONAJE -> "Falta su personaje"
        else -> "${x.personaje} ya está en el juego"
    })
    TarjetaLista {
        Renglon(Marca.HECHO, "La cuenta está en el juego", x.usuario)
        Separador()
        when (x.estado) {
            EstadoCuentaNueva.CREANDO_PERSONAJE -> { Renglon(Marca.AHORA, "Su personaje", pasoEnPalabras(x.paso)); Separador(); Renglon(Marca.FALTA, "Ponerla en la app", x.destino) }
            EstadoCuentaNueva.SIN_PERSONAJE -> { Renglon(Marca.MAL, "Su personaje: ${x.personaje}", x.aviso); Separador(); Renglon(Marca.FALTA, "Ponerla en la app", x.destino) }
            else -> { Renglon(Marca.HECHO, "Su personaje: ${x.personaje}", "Principiante, nivel 1"); Separador(); Renglon(Marca.HECHO, "En la app", x.destino) }
        }
    }
    when (x.estado) {
        EstadoCuentaNueva.CREANDO_PERSONAJE -> {
            Texto("Suele tardar unos segundos. Puedes cerrar esto: sigue solo.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BotonSecundario("Cancelar", Modifier.weight(1f), alto = 44f, relleno = relleno, icono = "x") { control.cancelarCreacionDeCuentaNueva() }
                BotonSecundario("Crear otra", Modifier.weight(1f), alto = 44f, relleno = relleno, icono = "user-plus") { otra() }
            }
        }
        EstadoCuentaNueva.SIN_PERSONAJE -> {
            if (x.nombreEnUso) BotonPrincipal("Probar con otro nombre", Modifier.fillMaxWidth()) { nav.aviso.mostrar(control.crearPersonajeDeCuentaNueva(x.id, otroNombre = true)) }
            BotonSecundario(if (x.nombreEnUso) "Intentar otra vez con ${x.personaje}" else "Crear a ${x.personaje}", Modifier.fillMaxWidth(), alto = 44f, icono = "refresh-cw") {
                nav.aviso.mostrar(control.crearPersonajeDeCuentaNueva(x.id))
            }
            // v1.260: con una cuenta sin personaje se puede empezar otra.
            BotonSecundario("Crear otra cuenta", Modifier.fillMaxWidth(), alto = 44f, icono = "user-plus") { otra() }
        }
        else -> {
            BotonPrincipal("Listo", Modifier.fillMaxWidth()) { nav.crear = null }
            BotonSecundario("Crear otra cuenta", Modifier.fillMaxWidth(), alto = 44f, icono = "user-plus") { otra() }
            Texto("Su usuario y su contraseña quedan en la pantalla de inicio, en «Cuentas creadas con la app».", letra(12.5f, 500, c.tinta3, alto = 1.4f))
        }
    }
}

/** El personaje nuevo en una cuenta que ya tenías ([en]): creándose, por qué no se pudo o listo para entrar con él. */
@Composable
private fun ColumnScope.ComoVaElPersonaje(en: CredencialVista, v: VistaApp, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val x = control.creacion
    val dueno = control.quienEs(en.usuario, en.personaje).nombre
    Pregunta(when (x.estado) {
        EstadoCreacion.LISTO -> if (x.yaEstaba) "${x.nombre} ya estaba en la cuenta" else "${x.nombre} ya está en el juego"
        EstadoCreacion.FALLO -> "No se creó"
        else -> "Creando a ${x.nombre}"
    })
    TarjetaLista {
        when (x.estado) {
            EstadoCreacion.LISTO -> Renglon(Marca.HECHO, x.nombre, "En la cuenta de $dueno" + (if (x.ranura >= 0) ", en el espacio ${x.ranura + 1}" else "") +
                if (x.yaEstaba) ": no hizo falta crearlo." else ". Principiante, nivel 1.")
            EstadoCreacion.FALLO -> Renglon(Marca.MAL, nav.personajeNuevo.nombre.ifBlank { x.nombre }, x.motivo)
            else -> Renglon(Marca.AHORA, "En la cuenta de $dueno", pasoEnPalabras(x.paso))
        }
    }
    when (x.estado) {
        EstadoCreacion.LISTO -> {
            // Una cuenta juega con un personaje a la vez: se dice cuál deja de cazar.
            val juega = v.grupos?.cuentas?.firstOrNull { it.id.substringBeforeLast('|') == en.usuario.trim().lowercase() }?.nombre?.takeIf { !it.equals(x.nombre, ignoreCase = true) }
            BotonPrincipal("Entrar con ${x.nombre}", Modifier.fillMaxWidth()) {
                nav.aviso.mostrar(control.conectar(en.usuario, en.contrasena, x.nombre))
                if (control.vista.activa) nav.crear = null
            }
            BotonSecundario("Todavía no", Modifier.fillMaxWidth(), alto = 44f) { nav.crear = null }
            Texto("Una cuenta juega con un personaje a la vez" + (if (juega == null) "." else ": al entrar con ${x.nombre}, $juega deja de cazar (sigue en la cuenta).") +
                " La app lo pone a cazar y lo sube sola.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
        }
        EstadoCreacion.FALLO -> {
            fun otraVez(p: NuevoPersonajeVista) { control.olvidarCreacion(); nav.personajeNuevo = p; nav.aviso.mostrar(control.crearPersonaje(en.usuario, en.contrasena, p)) }
            if (x.motivo == CrearPersonaje.EN_USO) BotonPrincipal("Probar con otro nombre", Modifier.fillMaxWidth()) { otraVez(nav.personajeNuevo.copy(nombre = control.inventarNombre())) }
            else BotonPrincipal("Intentar otra vez", Modifier.fillMaxWidth()) { otraVez(nav.personajeNuevo) }
            BotonSecundario("Cambiar el nombre", Modifier.fillMaxWidth(), alto = 44f, icono = "pencil") { control.olvidarCreacion() }
        }
        else -> {
            Texto("Suele tardar unos segundos. Puedes cerrar esto: sigue solo.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
            BotonSecundario("Cancelar", Modifier.fillMaxWidth(), alto = 44f, icono = "x") { control.olvidarCreacion() }
        }
    }
}

/** En la pantalla de inicio, lo que se está creando (o quedó a medias) con la hoja cerrada: se toca para ver cómo va. */
@Composable
fun LoQueSeEstaCreando(control: ControlUi, nav: EstadoNav) {
    if (nav.crear != null) return
    val cr = control.creacion
    val cn = control.cuentaNueva
    val (icono, titulo, detalle) = when {
        nav.crearEn != null && cr.estado == EstadoCreacion.CREANDO -> Triple("hourglass", "Creando a ${cr.nombre}", pasoEnPalabras(cr.paso))
        nav.crearEn != null && cr.estado == EstadoCreacion.LISTO -> Triple("check", "${cr.nombre} ya está en el juego", "Toca para entrar con él")
        nav.crearEn != null && cr.estado == EstadoCreacion.FALLO -> Triple("circle-alert", "El personaje no se creó", cr.motivo)
        cn == null || cn.estado == EstadoCuentaNueva.BORRADOR -> return
        cn.estado == EstadoCuentaNueva.CREANDO_PERSONAJE -> Triple("hourglass", "Creando a ${cn.personaje}", pasoEnPalabras(cn.paso))
        cn.estado == EstadoCuentaNueva.SIN_PERSONAJE -> Triple("circle-alert", "Falta el personaje de ${cn.usuario}", "La cuenta ya está en el juego: toca para terminarla")
        else -> Triple("check", "${cn.personaje} ya está en el juego", cn.destino)
    }
    TarjetaLista(borde = ro.acento.al(0.5f)) { FilaDeInicio(icono, titulo, detalle) { nav.abrirCrear(control) } }
}

@Composable
private fun Pregunta(texto: String) = Texto(texto, cifra(21f, ro.tinta, peso = 700, alto = 1.2f), lineas = 2)
