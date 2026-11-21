package roidle.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import roidle.nucleo.ConfigDelJuego
import roidle.nucleo.ConfigServidor
import roidle.nucleo.Evento
import roidle.nucleo.Paso
import roidle.nucleo.Sesion
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.VersionDelCliente
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * Mantiene la conexión con el juego con la pantalla apagada. Android no corta un servicio en primer
 * plano; la notificación fija es el precio. Un solo hilo maneja la sesión: red, reloj y órdenes.
 */
class ServicioCaza : Service() {
    private var hilo: ScheduledExecutorService? = null
    private var sesion: Sesion? = null
    private var red: RedOkHttp? = null
    private var candado: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACCION_DETENER) {
            detenerTodo("Detenida por ti.")
            return START_NOT_STICKY
        }
        ponerEnPrimerPlano("Arrancando…")
        if (hilo == null) arrancar()
        return START_STICKY
    }

    private fun arrancar() {
        val h = Executors.newSingleThreadScheduledExecutor()
        hilo = h
        instancia = this
        Registro.activo = true
        Registro.nuevaSesion()
        candado = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "roidle:caza")
            .apply { setReferenceCounted(false); acquire() }

        val r = RedOkHttp(
            hilo = h,
            alAbrir = { sesion?.alAbrir(it) },
            alRecibir = { id, datos -> sesion?.alRecibir(id, datos) },
            alCerrar = { id, codigo, razon -> sesion?.alCerrar(id, codigo, razon) },
        )
        red = r

        h.execute {
            try {
                val tabla = TablaDeTamanos.delRecurso()
                val s = Sesion(r, tabla, refrescarConfig = { leerConfig(r) }) { e -> alEvento(e) }
                sesion = s
                val config = leerConfig(r)
                val cuenta = Credenciales.leer(this)
                if (cuenta.usuario.isBlank() || cuenta.contrasena.isBlank()) {
                    detenerTodo("Falta el usuario o la contraseña.")
                    return@execute
                }
                Registro.anotar("Conectando a ${config.url(config.direccion, config.puerto)} (packetver ${config.packetver}).")
                s.iniciar(cuenta, config, System.currentTimeMillis())
            } catch (e: Exception) {
                detenerTodo("No pude arrancar: ${e.javaClass.simpleName} · ${e.message}")
                return@execute
            }
            h.scheduleWithFixedDelay({
                try {
                    sesion?.tic(System.currentTimeMillis())
                } catch (e: Exception) {
                    Registro.anotar("Error en el reloj de la sesión: ${e.javaClass.simpleName} · ${e.message}")
                }
            }, 1, 1, TimeUnit.SECONDS)
        }
    }

    /**
     * La dirección del puente y la versión del cliente se leen del juego cada vez: cambian con sus
     * actualizaciones. Si no se pueden leer, queda lo conocido y se avisa.
     */
    private fun leerConfig(r: RedOkHttp): ConfigServidor {
        val base = try {
            val leido = ConfigDelJuego.leer(r.texto(ConfigDelJuego.URL))
            leido.avisos.forEach { Registro.anotar(it) }
            leido.config
        } catch (e: Exception) {
            Registro.anotar("No pude leer Config.local.js del juego (${e.message}); uso la dirección conocida.")
            ConfigServidor()
        }
        val version = try {
            VersionDelCliente.leer(r.texto(VersionDelCliente.URL))
                ?: run { Registro.anotar("versao-do-cliente.json no trae la versión."); null }
        } catch (e: Exception) {
            Registro.anotar("No pude leer la versión del juego (${e.message}).")
            null
        }
        if (version == null) {
            Registro.anotar("Sin la versión del juego, el servidor probablemente rechace la entrada (código 5).")
            return base
        }
        Registro.anotar("Versión del juego: $version.")
        return base.copy(version = version)
    }

    private fun alEvento(e: Evento) {
        Registro.aplicar(e)
        when (e) {
            is Evento.CambioDePaso -> ponerEnPrimerPlano(textoDeNotificacion())
            is Evento.Abate -> if (e.total % 10 == 0) ponerEnPrimerPlano(textoDeNotificacion())
            is Evento.Bot -> if (e.estado.tipo == "resposta") ponerEnPrimerPlano(textoDeNotificacion())
            is Evento.Detenida -> detenerTodo(null)
            else -> Unit
        }
    }

    private fun textoDeNotificacion(): String {
        val paso = Registro.paso
        if (paso != Paso.CAZANDO) return paso.texto
        return listOfNotNull(Registro.bot?.frase(), Registro.mapaActual.ifBlank { null }, Registro.abatesSesion?.let { "$it abates" }).joinToString(" · ")
    }

    /** [motivo] null = la sesión ya avisó por qué se detuvo. */
    private fun detenerTodo(motivo: String?) {
        val s = sesion
        val h = hilo
        sesion = null
        hilo = null
        if (motivo != null) {
            if (s != null && s.paso != Paso.DETENIDO) {
                h?.execute { s.detener(motivo) } ?: Registro.anotar("Detenida: $motivo")
            } else {
                Registro.motivoDeParada = motivo
                Registro.anotar("Detenida: $motivo")
            }
        }
        Registro.activo = false
        Registro.paso = Paso.DETENIDO
        if (instancia === this) instancia = null
        h?.execute { h.shutdown() }
        candado?.let { if (it.isHeld) it.release() }
        candado = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Ejecuta [accion] en el hilo de la sesión (la sesión nunca se toca desde dos hilos). */
    fun ejecutar(accion: (Sesion) -> Unit) {
        val h = hilo ?: return
        h.execute {
            val s = sesion ?: return@execute
            try { accion(s) } catch (e: Exception) { Registro.anotar("No pude hacer eso: ${e.javaClass.simpleName} · ${e.message}") }
        }
    }

    override fun onDestroy() {
        if (hilo != null) detenerTodo("Android cerró el servicio.")
        super.onDestroy()
    }

    private fun ponerEnPrimerPlano(texto: String) {
        val gestor = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (gestor.getNotificationChannel(CANAL) == null) {
            gestor.createNotificationChannel(NotificationChannel(CANAL, "Caza en curso", NotificationManager.IMPORTANCE_LOW))
        }
        val abrir = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val detener = PendingIntent.getService(
            this, 1, Intent(this, ServicioCaza::class.java).setAction(ACCION_DETENER), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(this, CANAL)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("RO Idle")
            .setContentText(texto)
            .setOngoing(true)
            .setContentIntent(abrir)
            .addAction(Notification.Action.Builder(null, "Detener", detener).build())
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICACION, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICACION, n)
        }
    }

    companion object {
        @Volatile private var instancia: ServicioCaza? = null

        /** Desde la pantalla: una orden a la sesión, si hay una conectada. Devuelve false si no hay. */
        fun orden(accion: (Sesion) -> Unit): Boolean {
            val s = instancia ?: return false
            s.ejecutar(accion)
            return true
        }

        const val ACCION_DETENER = "roidle.app.DETENER"
        private const val CANAL = "caza"
        private const val NOTIFICACION = 1
    }
}
