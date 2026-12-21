package roidle.app

import roidle.caza.RedOkHttp
import roidle.app.ui.CreacionVista
import roidle.app.ui.EstadoCreacion
import roidle.nucleo.ConfigDelJuego
import roidle.nucleo.ConfigServidor
import roidle.nucleo.CrearPersonaje
import roidle.nucleo.Cuenta
import roidle.nucleo.Evento
import roidle.nucleo.NuevoPersonaje
import roidle.nucleo.Paso
import roidle.nucleo.Sesion
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.VersionDelCliente
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * «Crear personaje» de la pantalla de inicio (v1.256): entra a la cuenta con su propia conexión, como el juego al abrir «Crear
 * personaje», lo crea en el primer espacio libre y sale ([Cuenta.crear]). No toca el servicio de caza ni lo guardado de la app.
 * [alCambiar] se llama desde su hilo.
 */
class CreadorDePersonajes(private val alCambiar: (CreacionVista) -> Unit) {
    private val hilo = Executors.newSingleThreadScheduledExecutor()
    private var sesion: Sesion? = null
    @Volatile private var terminado = false
    @Volatile private var vista = CreacionVista()
    /** El paso de la sesión y cuánto lleva fuera de la fila de entrada (en la fila espera lo que haga falta: dice el lugar). */
    @Volatile private var pasoActual: Paso? = null
    private var segundosFueraDeLaFila = 0

    fun crear(usuario: String, contrasena: String, nuevo: NuevoPersonaje) {
        cambiar(CreacionVista(EstadoCreacion.CREANDO, "Leyendo la versión del juego", nuevo.nombre, usuario = usuario))
        val red = RedOkHttp(
            hilo = hilo,
            alAbrir = { sesion?.alAbrir(it) },
            alRecibir = { id, datos -> sesion?.alRecibir(id, datos) },
            alCerrar = { id, codigo, razon -> sesion?.alCerrar(id, codigo, razon) },
        )
        hilo.execute {
            try {
                val config = leerConfig(red)
                if (terminado) return@execute
                val s = Sesion(red, TablaDeTamanos.delRecurso(), refrescarConfig = { leerConfig(red) }) { e -> alEvento(e) }
                sesion = s
                s.iniciar(Cuenta(usuario, contrasena, "", crear = nuevo), config, System.currentTimeMillis())
                hilo.scheduleWithFixedDelay({
                    try {
                        if (!terminado) {
                            sesion?.tic(System.currentTimeMillis())
                            // Con dos reintentos de la sesión cabe de sobra; nunca se queda «creando» para siempre (v1.260: sin contar la fila).
                            if (pasoActual != Paso.FILA && ++segundosFueraDeLaFila >= LIMITE_S) {
                                sesion?.detener("Se acabó el tiempo.")
                                fallo(CrearPersonaje.TARDO)
                            }
                        }
                    } catch (e: Exception) { fallo("Error de la app: ${e.message}") }
                }, 1, 1, TimeUnit.SECONDS)
            } catch (e: Exception) {
                fallo("No pude empezar: ${e.javaClass.simpleName} · ${e.message}")
            }
        }
    }

    /** Lo corta (sin avisar nada más): la cuenta queda libre. */
    fun cancelar() {
        terminado = true
        try { hilo.execute { sesion?.detener("Cancelada por ti."); hilo.shutdown() } } catch (e: Exception) { }
    }

    private fun alEvento(e: Evento) {
        if (terminado) return
        when (e) {
            is Evento.Linea -> Registro.anotar("Crear personaje: ${e.texto}")
            is Evento.CambioDePaso -> { pasoActual = e.paso; pasoTexto(e.paso)?.let { cambiar(vista.copy(paso = it)) } }
            // Lo que hace dentro de cada paso (v1.260): la fila con su lugar, el pedido, la revisión de la lista, el reintento.
            is Evento.Creando -> cambiar(vista.copy(paso = e.paso))
            is Evento.Creacion -> {
                terminar(if (e.ok) vista.copy(estado = EstadoCreacion.LISTO, nombre = e.nombre, ranura = e.ranura, paso = "", yaEstaba = e.yaEstaba)
                    else vista.copy(estado = EstadoCreacion.FALLO, motivo = e.motivo, paso = ""))
            }
            // Se detuvo sin decir cómo terminó (no debería pasar): se cuenta como fallida, con su motivo.
            is Evento.Detenida -> fallo(e.motivo)
            else -> Unit
        }
    }

    private fun pasoTexto(p: Paso): String? = when (p) {
        Paso.CUENTA -> "Entrando a la cuenta"
        Paso.FILA -> "En la fila de entrada"
        Paso.PERSONAJES -> "Leyendo los personajes de la cuenta"
        Paso.ESPERANDO -> "Esperando para reintentar"
        else -> null
    }

    private fun fallo(motivo: String) {
        if (!terminado) terminar(vista.copy(estado = EstadoCreacion.FALLO, motivo = motivo, paso = ""))
    }

    private fun terminar(final: CreacionVista) {
        terminado = true
        cambiar(final)
        // Deja que la sesión cierre su conexión y apaga el hilo.
        try { hilo.schedule({ hilo.shutdown() }, 2, TimeUnit.SECONDS) } catch (e: Exception) { }
    }

    private fun cambiar(v: CreacionVista) { vista = v; alCambiar(v) }

    companion object {
        /** Lo más que espera fuera de la fila de entrada antes de decir que el servidor tardó (con los reintentos, cabe de sobra). */
        const val LIMITE_S = 180
    }

    /** La dirección y la versión del juego, como al conectar (sin la versión, el servidor rechaza la entrada). */
    private fun leerConfig(red: RedOkHttp): ConfigServidor {
        val base = try { ConfigDelJuego.leer(red.texto(ConfigDelJuego.URL)).config } catch (e: Exception) { null }
        val version = try { VersionDelCliente.leer(red.texto(VersionDelCliente.URL)) } catch (e: Exception) { null }
        val config = base ?: ConfigServidor()
        return if (version != null) config.copy(version = version) else config
    }
}
