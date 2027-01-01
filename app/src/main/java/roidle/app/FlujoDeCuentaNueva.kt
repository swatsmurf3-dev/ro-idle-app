package roidle.app

import android.content.Context
import android.os.Handler
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import roidle.app.ui.CreacionVista
import roidle.app.ui.CuentaCreadaVista
import roidle.app.ui.CuentaNuevaVista
import roidle.app.ui.EstadoCreacion
import roidle.app.ui.EstadoCuentaNueva
import roidle.nucleo.CrearPersonaje
import roidle.nucleo.Cuenta
import roidle.nucleo.CuentaNueva
import roidle.nucleo.CuentasNuevas
import roidle.nucleo.ListaDeCuentas
import roidle.nucleo.NuevoPersonaje
import roidle.nucleo.TusGrupos
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/**
 * «Crear cuenta» de la pantalla de inicio (v1.259). La app inventa los datos (o los escribes tú) y los guarda cifrados con las demás
 * cuentas ([Credenciales]); el correo es el tuyo, que recuerda para las próximas (el juego pide uno de verdad). Abre la página oficial del juego con todo escrito ([CrearCuentaActivity]); ahí tú pasas la verificación de
 * Cloudflare si la pide y tocas «Registrarme». Cuando el juego la acepta, al volver ([alVolver]) la app crea el personaje en ella
 * ([CreadorDePersonajes]) y la pone en uso como cualquier otra ([TusCuentas], v1.292): en el primer lugar libre y en tu primer grupo; si es
 * la primera, la app entra a cazar con ella, y si no, se conecta con las demás.
 *
 * [conectar]: lo de «Conectar» de la pantalla de inicio. [abrirPagina]: abre la página con la cuenta (su «generada»).
 */
class FlujoDeCuentaNueva(
    private val contexto: Context,
    private val manejador: Handler,
    private val conectar: (Cuenta) -> String?,
    private val abrirPagina: (Long) -> Unit,
) {
    var vista by mutableStateOf<CuentaNuevaVista?>(null)
        private set
    var creadas by mutableStateOf<List<CuentaCreadaVista>>(emptyList())
        private set

    private var lista: List<CuentaNueva> = emptyList()
    private var actualId = 0L
    /** La que se mandó a la página en esta sesión: si al volver ya está creada, la app sigue sola con el personaje. */
    private var enviada = 0L
    /** Las que ya probó crearles el personaje en esta sesión (para no volver a probar sola cada vez que vuelves a la app). */
    private val probadas = HashSet<Long>()
    /** Cómo cortar la creación en curso, y cuál es (lo que avisa una cortada o reemplazada ya no cambia nada). */
    private var cortar: (() -> Unit)? = null
    private var vigente: Any? = null
    private var creandoId = 0L
    private var paso = ""
    /**
     * La que espera su turno para crear el personaje (v1.260): se creó otra cuenta (o pediste su personaje) mientras la app creaba el
     * de otra. Sigue sola al terminar (bien, mal o cancelada) la de ahora.
     */
    private var pendiente = 0L
    /** Por qué no se creó el personaje de cada una (y si fue por el nombre), y dónde quedó la que se terminó en esta sesión. */
    private val avisos = HashMap<Long, String>()
    private val nombreEnUso = HashSet<Long>()
    private val terminadas = HashMap<Long, String>()
    /** v1.267: el azar criptográfico (antes, uno común sembrado con la hora: de él salían también las contraseñas). */
    private val rnd: Random = roidle.nucleo.AzarSeguro.random

    init { cargar() }

    private fun cargar() {
        lista = Credenciales.cuentasNuevas(contexto)
        actualId = Credenciales.cuentaNuevaActual(contexto)
        pintar()
    }

    // ── Lo que pide la pantalla ──────────────────────────────────────────────────────────────────────

    /** Datos nuevos. Si está creando el personaje de otra, eso sigue (v1.260: antes no dejaba crear otra cuenta hasta terminar). */
    fun generar(femenino: Boolean): String? {
        val id = maxOf(System.currentTimeMillis(), (lista.maxOfOrNull { it.generada } ?: 0L) + 1)
        val c = CuentasNuevas.generar(rnd, femenino, id, correoParaLaProxima(), existentes = lista)
        guardar(c)
        elegir(id)
        pintar()
        return null
    }

    /** Lo escrito a mano en el borrador (lo creado ya no se cambia aquí). */
    fun cambiar(v: CuentaNuevaVista) {
        val c = lista.firstOrNull { it.generada == v.id && it.creada == 0L } ?: return
        val nueva = c.copy(nombre = v.nombre, telefono = v.telefono, correo = v.correo, usuario = v.usuario, contrasena = v.contrasena,
            femenino = v.femenino, personaje = v.personaje, peinado = v.peinado, color = v.color)
        if (nueva == c) return
        guardar(nueva)
        recordarCorreo(nueva.correo)
        pintar()
    }

    /** El correo que escribiste en esta (si sirve) o el que la app recuerda: va en la próxima. */
    private fun correoParaLaProxima(): String =
        lista.lastOrNull { it.generada == actualId }?.correo?.trim()?.takeIf { CuentasNuevas.correoValido(it) }
            ?: Credenciales.correoPropio(contexto)

    private fun recordarCorreo(correo: String) {
        val c = correo.trim()
        if (CuentasNuevas.correoValido(c) && c != Credenciales.correoPropio(contexto)) Credenciales.guardarCorreoPropio(contexto, c)
    }

    fun revisar(v: CuentaNuevaVista): String? = CuentasNuevas.rechazo(
        CuentaNueva(v.nombre, v.telefono, v.correo, v.usuario, v.contrasena, v.femenino, v.personaje, v.peinado, v.color, generada = v.id))

    fun crear(): String? {
        val c = lista.firstOrNull { it.generada == actualId && it.creada == 0L } ?: return "Primero elige los datos de la cuenta."
        CuentasNuevas.rechazo(c)?.let { return it }
        // Como lo manda la página: sin espacios a los lados (la contraseña, tal cual).
        val limpia = c.copy(nombre = c.nombre.trim(), telefono = c.telefono.trim(), correo = c.correo.trim(), usuario = c.usuario.trim(),
            personaje = CrearPersonaje.normalizar(c.personaje), aviso = "")
        guardar(limpia)
        recordarCorreo(limpia.correo)
        enviada = limpia.generada
        abrirPagina(limpia.generada)
        pintar()
        return null
    }

    /**
     * Al volver a la app (de la página o de otra): lo guardado puede haber cambiado; si la mandada ya está creada, sigue sola con el
     * personaje. También si el teléfono cerró la app mientras estabas en la página (se pierde cuál se mandó): la elegida, creada hace
     * poco y sin personaje, que todavía no probó crear.
     */
    fun alVolver() {
        lista = Credenciales.cuentasNuevas(contexto)
        val id = if (enviada != 0L) enviada else actualId
        val c = lista.firstOrNull { it.generada == id }
        val sigue = c != null && c.creada > 0L &&
            (id == enviada || (id !in probadas && System.currentTimeMillis() - c.creada in 0..RECIENTE_MS))
        if (sigue) {
            enviada = 0L
            elegir(id)
            // Con otro personaje creándose, espera su turno (v1.260).
            if (!c!!.conPersonaje) { if (creandoId == 0L) crearPersonaje(c) else if (creandoId != id) pendiente = id }
        }
        pintar()
    }

    fun crearPersonajeDe(id: Long, otroNombre: Boolean): String? {
        var c = lista.firstOrNull { it.generada == id } ?: return "Esa cuenta ya no está."
        if (c.creada == 0L) return "Primero hay que crear la cuenta en el juego."
        if (c.conPersonaje) return "Ya tiene su personaje."
        // Ya se está creando: solo se muestra cómo va (v1.393).
        if (creandoId == id) { elegir(id); pintar(); return null }
        if (otroNombre) {
            c = c.copy(personaje = CuentasNuevas.nombreDePersonaje(rnd, lista.filterNot { it.generada == id }.map { it.personaje }))
            guardar(c)
        }
        elegir(id)
        CrearPersonaje.rechazo(CrearPersonaje.normalizar(c.personaje))?.let { avisos[id] = it; pintar(); return it }
        // Se está creando el de otra: este va después, solo (v1.260; antes había que volver a tocarlo).
        if (creandoId != 0L) {
            pendiente = id
            avisos.remove(id)
            pintar()
            return "Va después del personaje que se está creando en la otra cuenta."
        }
        crearPersonaje(c)
        return null
    }

    /**
     * Corta la creación del personaje en curso (v1.260): la cuenta queda en la lista sin personaje, para crearlo cuando quieras. Si otra
     * esperaba su turno, sigue esa.
     */
    fun cancelarCreacion() {
        val id = creandoId
        if (id == 0L) return
        cortar?.invoke()
        cortar = null; vigente = null; creandoId = 0L; paso = ""
        avisos[id] = "Cancelaste la creación del personaje. Puedes crearlo cuando quieras, aquí o en «Cuentas creadas con la app»."
        nombreEnUso -= id
        Registro.anotar("Crear cuenta: cancelada la creación del personaje de ${roidle.nucleo.Tapar.usuario(lista.firstOrNull { it.generada == id }?.usuario.orEmpty())}.")
        seguirConLaPendiente()
        pintar()
    }

    /** La que esperaba su turno, si sigue sin personaje (v1.260). */
    private fun seguirConLaPendiente() {
        val id = pendiente
        pendiente = 0L
        if (id == 0L || creandoId != 0L) return
        lista.firstOrNull { it.generada == id && it.creada > 0L && !it.conPersonaje }?.let { crearPersonaje(it) }
    }

    /** Lo terminado se cierra (queda en la lista); un borrador o una a medias quedan para la próxima vez. */
    fun cerrar() {
        val c = lista.firstOrNull { it.generada == actualId }
        if (c == null || c.conPersonaje) elegir(0L)
        pintar()
    }

    fun copiar(id: Long): String? {
        val c = lista.firstOrNull { it.generada == id } ?: return "Esa cuenta ya no está."
        val texto = listOf(
            "Usuario: ${c.usuario}",
            "Contraseña: ${c.contrasena}",
            "Personaje: ${if (c.conPersonaje) c.personaje else "(todavía sin crear)"}",
            "Nombre: ${c.nombre}",
            "Teléfono: ${c.telefono}",
            "Correo: ${c.correo}",
        ).joinToString("\n")
        // Lleva la contraseña: que el teléfono no la muestre en la vista previa del portapapeles.
        CuentasEnTexto.copiar(contexto, texto, sensible = true)
        return "Copiados el usuario, la contraseña y los demás datos de ${c.usuario}."
    }

    /**
     * Las creadas, de la más vieja a la más nueva, para copiarlas junto con las demás (v1.261): con dónde está cada una (como en la
     * lista) y los datos del registro.
     */
    fun filasParaCopiar(): List<ListaDeCuentas.Fila> = CuentasNuevas.creadas(lista).reversed().map { c ->
        val f = if (c.conPersonaje) CuentasEnTexto.fila(contexto, Cuenta(c.usuario, c.contrasena, c.personaje), dondeEsta(c))
            else ListaDeCuentas.Fila(c.usuario, c.contrasena, ListaDeCuentas.SIN_CREAR, dondeEsta(c))
        f.copy(correo = c.correo, nombre = c.nombre, telefono = c.telefono, creada = c.creada)
    }

    /** Las creadas que ya tienen su personaje, la más nueva primero (v1.393: se pueden poner en la app con un toque). */
    fun conPersonaje(): List<Cuenta> = CuentasNuevas.creadas(lista).filter { it.conPersonaje }.map { Cuenta(it.usuario, it.contrasena, it.personaje) }

    // ── El personaje y dónde queda ───────────────────────────────────────────────────────────────────

    private fun crearPersonaje(c: CuentaNueva) {
        cortar?.invoke()
        if (pendiente == c.generada) pendiente = 0L
        probadas += c.generada
        avisos.remove(c.generada)
        nombreEnUso.remove(c.generada)
        creandoId = c.generada
        paso = "Leyendo la versión del juego"
        // La cuenta es nueva: nadie está en ella, así que se crea aunque la app esté conectada con las otras (su propia conexión).
        val esta = Any()
        vigente = esta
        cortar = crearEnElJuego(c.usuario, c.contrasena, c.personajeNuevo()) { v -> manejador.post { if (vigente === esta) alCrear(c.generada, v) } }
        pintar()
    }

    private fun alCrear(id: Long, v: CreacionVista) {
        when (v.estado) {
            EstadoCreacion.CREANDO -> paso = v.paso.ifBlank { paso }
            EstadoCreacion.LISTO -> { cortar = null; vigente = null; creandoId = 0L; paso = ""; ponerEnUso(id, v.nombre, v.ranura); seguirConLaPendiente() }
            EstadoCreacion.FALLO -> {
                cortar = null; vigente = null; creandoId = 0L; paso = ""
                avisos[id] = "El personaje no se creó: ${v.motivo}"
                if (v.motivo == CrearPersonaje.EN_USO) nombreEnUso += id else nombreEnUso -= id
                seguirConLaPendiente()
            }
            EstadoCreacion.NADA -> Unit
        }
        pintar()
    }

    /** Ya con su personaje (en el espacio [ranura]): a la app como las demás, en el primer lugar libre ([TusCuentas.guardarOAgregar]); la primera entra a cazar. */
    private fun ponerEnUso(id: Long, nombre: String, ranura: Int) {
        val c0 = lista.firstOrNull { it.generada == id } ?: return
        val personaje = nombre.ifBlank { CrearPersonaje.normalizar(c0.personaje) }
        // Recién creado: Principiante, nivel 1 (v1.377). Lo demás lo dice el juego cuando entre.
        Credenciales.anotarPersonajes(contexto) { it.conCreado(c0.usuario, personaje, ranura) }
        val cuenta = Cuenta(c0.usuario, c0.contrasena, personaje)
        val primera = Credenciales.lugaresGuardados(contexto).isEmpty()
        val lugar = TusCuentas.guardarOAgregar(contexto, cuenta)?.first
        val texto = when {
            lugar == null -> "Ya tienes ${TusGrupos.CUENTAS} cuentas en la app: quedó guardada, sin usar. En Cuentas y grupos la cambias por otra."
            primera && Registro.activo -> "Quedó en la app: entra a cazar la próxima vez que conectes."
            primera -> conectar(cuenta)?.let { "Quedó en la app. $it" } ?: "Quedó en la app y ya entra a cazar."
            else -> {
                // Con la app conectada, el servicio la suma enseguida a su grupo (o la conecta sola).
                val conectada = ServicioCaza.reacomodar(contexto)
                "Quedó en la app, " + TusCuentas.conQuienes(contexto, lugar, ::nombreDe) +
                    if (conectada) ", y ya se está conectando." else ": entra al conectar."
            }
        }
        // Lo guardado: el lugar 0 como antes la «principal» (CuentaNueva.PRINCIPAL), los demás en su ranura (lugar − 1).
        val destino = lugar?.let { if (it == 0) CuentaNueva.PRINCIPAL else it - 1 }
        guardar(c0.copy(personaje = personaje, conPersonaje = true, destino = destino))
        terminadas[id] = texto
        Registro.anotar("Crear cuenta: ${roidle.nucleo.Tapar.usuario(c0.usuario)} ya tiene a $personaje. $texto")
    }

    /** El nombre de la cuenta del lugar [lugar] para los avisos: su personaje o, sin él, su usuario. */
    private fun nombreDe(lugar: Int): String = Credenciales.quienEs(contexto, Credenciales.cuenta(contexto, lugar)).nombre.ifBlank { "Cuenta ${lugar + 1}" }

    /** Dónde va a quedar al terminar, para decirlo antes de crearla. */
    private fun destinoPrevisto(): String {
        val guardadas = Credenciales.lugaresGuardados(contexto)
        if (guardadas.isEmpty()) return "Va a ser tu primera cuenta en la app: al terminar, entra a cazar con ella."
        if (TusCuentas.lugarLibre(contexto) == null) return "Ya tienes ${TusGrupos.CUENTAS} cuentas en la app: va a quedar guardada, sin usar."
        val r = Preferencias.reparto(contexto)
        return "Al terminar, va a la app en ${TusGrupos.nombre(r, TusCuentas.grupoParaNueva(r, guardadas))} y se conecta con las demás."
    }

    /** Cómo la usa la app ahora (puede haber cambiado después de crearla): «En la app · Grupo 1», «En la app · sola», «Sin usar». */
    private fun dondeEsta(c: CuentaNueva): String {
        if (c.generada == creandoId) return "Creando su personaje"
        if (c.generada == pendiente) return "Su personaje va después"
        if (!c.conPersonaje) return "Falta su personaje"
        val juega = TusCuentas.dondeJuega(contexto, c.usuario) ?: return "Sin usar"
        return "En la app · $juega"
    }

    // ── Guardar y pintar ─────────────────────────────────────────────────────────────────────────────

    private fun guardar(c: CuentaNueva) {
        Credenciales.cambiarCuentaNueva(contexto, c)
        lista = Credenciales.cuentasNuevas(contexto)
    }

    private fun elegir(id: Long) {
        actualId = id
        Credenciales.guardarCuentaNuevaActual(contexto, id)
    }

    private fun pintar() {
        vista = lista.firstOrNull { it.generada == actualId }?.let(::vistaDe)
        val dia = SimpleDateFormat("d MMM yyyy", Locale("es"))
        creadas = CuentasNuevas.creadas(lista).map { c ->
            CuentaCreadaVista(c.generada, c.usuario, c.contrasena, if (c.conPersonaje) c.personaje else "", c.nombre, c.telefono, c.correo,
                dia.format(Date(c.creada)), dondeEsta(c), creando = c.generada == creandoId)
        }
    }

    private fun vistaDe(c: CuentaNueva): CuentaNuevaVista {
        val estado = when {
            c.creada == 0L -> EstadoCuentaNueva.BORRADOR
            c.generada == creandoId -> EstadoCuentaNueva.CREANDO_PERSONAJE
            c.conPersonaje -> EstadoCuentaNueva.LISTA
            else -> EstadoCuentaNueva.SIN_PERSONAJE
        }
        val aviso = when {
            estado == EstadoCuentaNueva.BORRADOR -> c.aviso
            estado == EstadoCuentaNueva.SIN_PERSONAJE && c.generada == pendiente ->
                "Su personaje va después del que se está creando en la otra cuenta: sigue solo."
            estado == EstadoCuentaNueva.SIN_PERSONAJE -> avisos[c.generada] ?: "La cuenta ya está en el juego; falta crear su personaje."
            else -> ""
        }
        val destino = when (estado) {
            EstadoCuentaNueva.LISTA -> terminadas[c.generada] ?: TusCuentas.lugarDe(contexto, c.usuario)?.let { l ->
                val r = Preferencias.reparto(contexto)
                when (val n = r.lugar(l)) {
                    TusGrupos.SOLA -> "Está en la app y juega sola."
                    TusGrupos.APAGADA -> "Está en la app, apagada: no se conecta."
                    else -> "Está en la app, en ${TusGrupos.nombre(r, n)}."
                }
            } ?: "No está en uso: la tienes en Cuentas y grupos, en «Guardadas, sin usar»."
            else -> destinoPrevisto()
        }
        return CuentaNuevaVista(c.generada, c.nombre, c.telefono, c.correo, c.usuario, c.contrasena, c.femenino, c.personaje, c.peinado, c.color,
            estado, if (estado == EstadoCuentaNueva.CREANDO_PERSONAJE) paso else "", aviso, c.generada in nombreEnUso, destino)
    }

    companion object {
        /** Cuánto después de creada sigue sola si la app se cerró mientras estabas en la página. */
        const val RECIENTE_MS = 15 * 60_000L

        /**
         * Crea el personaje en el juego con su propia conexión ([CreadorDePersonajes]) y devuelve cómo cortarlo. Las pruebas lo
         * cambian para no salir a la red.
         */
        @Volatile internal var crearEnElJuego: (String, String, NuevoPersonaje, (CreacionVista) -> Unit) -> (() -> Unit) =
            { usuario, contrasena, nuevo, alCambiar ->
                val creador = CreadorDePersonajes(alCambiar)
                creador.crear(usuario, contrasena, nuevo)
                creador::cancelar
            }
    }
}
