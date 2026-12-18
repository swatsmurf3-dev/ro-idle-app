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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/**
 * «Crear cuenta» de la pantalla de inicio (v1.259). La app inventa los datos (o los escribes tú) y los guarda cifrados con las demás
 * cuentas ([Credenciales]); el correo es el tuyo, que recuerda para las próximas (el juego pide uno de verdad). Abre la página oficial del juego con todo escrito ([CrearCuentaActivity]); ahí tú pasas la verificación de
 * Cloudflare si la pide y tocas «Registrarme». Cuando el juego la acepta, al volver ([alVolver]) la app crea el personaje en ella
 * ([CreadorDePersonajes]) y la pone en uso: de principal si no tienes ninguna (y entra a cazar), si no de acompañante en la primera
 * ranura libre (y se conecta con el grupo, como «Agregar cuenta»).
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
        val c = CuentasNuevas.generar(rnd, femenino, id, correoParaLaProxima())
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
        val c = lista.firstOrNull { it.generada == actualId && it.creada == 0L } ?: return "Primero toca «Generar datos»."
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
        if (creandoId == id) return null
        if (otroNombre) {
            c = c.copy(personaje = CuentasNuevas.nombreDePersonaje(rnd))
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
        avisos[id] = "Cancelaste la creación del personaje. Puedes crearlo cuando quieras, aquí o en la lista de abajo."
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
        ListaDeCuentas.Fila(c.usuario, c.contrasena, if (c.conPersonaje) c.personaje else ListaDeCuentas.SIN_CREAR, dondeEsta(c),
            c.correo, c.nombre, c.telefono, c.creada)
    }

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
            EstadoCreacion.LISTO -> { cortar = null; vigente = null; creandoId = 0L; paso = ""; ponerEnUso(id, v.nombre); seguirConLaPendiente() }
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

    /** Ya con su personaje: de principal si no hay ninguna (y entra a cazar), si no de acompañante en la primera ranura libre. */
    private fun ponerEnUso(id: Long, nombre: String) {
        val c0 = lista.firstOrNull { it.generada == id } ?: return
        val personaje = nombre.ifBlank { CrearPersonaje.normalizar(c0.personaje) }
        val cuenta = Cuenta(c0.usuario, c0.contrasena, personaje)
        val libre = ranuraLibre()
        val destino: Int?
        val texto: String
        when {
            Credenciales.leer(contexto).usuario.isBlank() -> {
                destino = CuentaNueva.PRINCIPAL
                Credenciales.guardar(contexto, cuenta)
                texto = if (Registro.activo) "Quedó como tu cuenta principal: entra a cazar la próxima vez que conectes."
                else conectar(cuenta)?.let { "Quedó como tu cuenta principal. $it" } ?: "Quedó como tu cuenta principal y ya entra a cazar."
            }
            libre != null -> {
                destino = libre
                Credenciales.guardarAcompanante(contexto, libre, cuenta)
                val g = Preferencias.grupo(contexto)
                // Con «Cada uno por su cuenta» (v1.268) se queda así: se conecta y juega por su cuenta; con «solo la principal», el grupo.
                val cadaUno = g.modo == roidle.nucleo.ModoDeJuego.CADA_UNO
                if (g.modo == roidle.nucleo.ModoDeJuego.SOLO_PRINCIPAL) Preferencias.guardarGrupo(contexto, g.conModo(roidle.nucleo.ModoDeJuego.JUNTOS))
                texto = "Quedó como tu acompañante ${libre + 1}" + when {
                    ServicioCaza.aplicarGrupoYa() -> if (cadaUno) " y ya se está conectando: juega por su cuenta." else " y ya se está conectando con tu grupo."
                    cadaUno -> ": entra al conectar y juega por su cuenta."
                    else -> ": entra con tu grupo al conectar."
                }
            }
            else -> {
                destino = null
                texto = "Ya tienes ${Acompanantes.MAX} acompañantes: quedó guardada en la lista de abajo, sin usar."
            }
        }
        guardar(c0.copy(personaje = personaje, conPersonaje = true, destino = destino))
        terminadas[id] = texto
        Registro.anotar("Crear cuenta: ${roidle.nucleo.Tapar.usuario(c0.usuario)} ya tiene a $personaje. $texto")
    }

    private fun ranuraLibre(): Int? = (0 until Acompanantes.MAX).firstOrNull { Credenciales.leerAcompanante(contexto, it).usuario.isBlank() }

    /** Dónde va a quedar al terminar, para decirlo antes de crearla. */
    private fun destinoPrevisto(): String {
        if (Credenciales.leer(contexto).usuario.isBlank()) return "Va a ser tu cuenta principal: al terminar, la app entra a cazar con ella."
        val libre = ranuraLibre() ?: return "Ya tienes ${Acompanantes.MAX} acompañantes: va a quedar guardada en la lista, sin usar."
        return "Va a ser tu acompañante ${libre + 1}: al terminar, se conecta con tu grupo."
    }

    /** Cómo la usa la app ahora (puede haber cambiado después de crearla). */
    private fun dondeEsta(c: CuentaNueva): String {
        if (c.generada == creandoId) return "Creando su personaje"
        if (c.generada == pendiente) return "Su personaje va después"
        if (!c.conPersonaje) return "Falta su personaje"
        val u = c.usuario.trim()
        if (Credenciales.leer(contexto).usuario.trim().equals(u, true)) return "Tu principal"
        val r = (0 until Acompanantes.MAX).firstOrNull { Credenciales.leerAcompanante(contexto, it).usuario.trim().equals(u, true) }
        return if (r != null) "Acompañante ${r + 1}" else "Sin usar"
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
            EstadoCuentaNueva.LISTA -> terminadas[c.generada] ?: when (val d = dondeEsta(c)) {
                "Tu principal" -> "Es tu cuenta principal."
                "Sin usar" -> "No está en uso: la tienes en la lista de abajo."
                else -> "Es tu ${d.lowercase()}."
            }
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
