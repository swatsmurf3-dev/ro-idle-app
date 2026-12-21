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
import roidle.caza.LadoDeLaCaza
import roidle.nucleo.Evento

/**
 * Mantiene la caza ([Caza]) andando con la pantalla apagada. Android no corta un servicio en primer plano; la notificación fija es el
 * precio. Desde la v1.309 (fase 11.1 del plan) aquí queda solo lo de Android: arrancar y parar con lo que pide la pantalla, la
 * notificación fija y los avisos, mantenerse despierto (el wake lock), la actualización de la app y las alertas de Ajustes › Seguridad.
 */
class ServicioCaza : Service(), LadoDeLaCaza {
    private var caza: Caza? = null
    private var candado: PowerManager.WakeLock? = null

    /** La caza de este servicio (una por servicio: si Android lo vuelve a crear, otra). */
    private fun caza(): Caza = caza ?: Caza(almacenes, this).also { caza = it }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // La traducción del propio juego (v1.242), leída en segundo plano antes de que llegue la primera misión.
        roidle.nucleo.CatalogoOficial.precargar()
        val c = caza()
        if (intent?.action == ACCION_DETENER) {
            c.detenerPorTi()
            return START_NOT_STICKY
        }
        if (intent?.action == ACCION_REACOMODAR) {
            c.reacomodar()
            return START_STICKY
        }
        if (!enCurso("Arrancando…") && !c.andando) {
            // Android la reinició sola con la app en segundo plano y (desde Android 12, sin la batería «sin restricciones») no deja
            // ponerla en primer plano: un aviso para volver a conectar en vez de que la app se cierre con error (v1.211).
            Registro.activo = false
            Registro.anotar("Aviso: RO Idle se detuvo")
            avisar(Caza.AVISO_REINICIO, "RO Idle se detuvo", "Android cerró la app y no la dejó volver a conectarse sola. Tócala para abrirla y toca «Conectar». " +
                "Para que vuelva sola, deja su batería «Sin restricciones».")
            stopSelf()
            return START_NOT_STICKY
        }
        if (!c.andando) {
            val externo = when {
                intent?.action == ACCION_ACOMPANANTE ->
                    intent.getStringExtra("lider").orEmpty() to (intent.getIntArrayExtra("ranuras") ?: intArrayOf(intent.getIntExtra("ranura", -1))).toSet()
                // Android la reinició (sin la orden): el «líder en navegador» sale de lo guardado al conectar con él, para no entrar con la
                // principal y sacarte del navegador (v1.211).
                intent == null -> Preferencias.modoExterno(this)
                else -> null
            }
            c.arrancarSiNoAnda(externo)
        }
        // Siempre STICKY (v1.211): con REDELIVER_INTENT (el «líder en navegador»), Android esperaba el doble del tiempo que llevaba andando para
        // reiniciarla (tras 3 h cerrada por falta de memoria, 6 h sin cazar).
        return START_STICKY
    }

    override fun onDestroy() {
        caza?.alCerrar("Android cerró el servicio.")
        super.onDestroy()
    }

    // ── Lo que la caza le pide a Android ([LadoDeLaCaza]) ────────────────────────────────────────────────────

    /** Pone (o actualiza) la notificación de la caza. false si Android no deja ponerla en primer plano (v1.211). */
    override fun enCurso(texto: String): Boolean {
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
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICACION, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIFICACION, n)
            }
            true
        } catch (e: Exception) {
            // ForegroundServiceStartNotAllowedException (Android 12+, reiniciada en segundo plano) es una IllegalStateException.
            Registro.anotar("Android no dejó mostrar la caza en primer plano (${e.javaClass.simpleName}).")
            false
        }
    }

    override fun avisar(id: Int, titulo: String, texto: String) {
        val gestor = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (gestor.getNotificationChannel(CANAL_AVISOS) == null) {
            gestor.createNotificationChannel(NotificationChannel(CANAL_AVISOS, "Avisos de la caza", NotificationManager.IMPORTANCE_HIGH))
        }
        val abrir = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CANAL_AVISOS)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(Notification.BigTextStyle().bigText(texto))
            .setAutoCancel(true)
            .setContentIntent(abrir)
            .build()
        try { gestor.notify(id, n) } catch (e: SecurityException) { Registro.anotar("Sin permiso de notificaciones: «$titulo» no se mostró.") }
    }

    override fun despierto(si: Boolean) {
        if (si) {
            candado = (getSystemService(Context.POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "roidle:caza")
                .apply { setReferenceCounted(false); acquire() }
        } else {
            candado?.let { if (it.isHeld) it.release() }
            candado = null
        }
    }

    override fun termino() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Las versiones nuevas de la app (v1.204): busca cada 3 h y, con «Actualizar sola», se instala en un momento tranquilo. */
    override fun alReloj(tranquilo: Boolean) = Actualizador.alReloj(this, tranquilo)

    override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = Seguridad.anotar(this, e, quien)

    companion object {
        /**
         * Desde la pantalla del juego o «Estado»: el personaje vuelve al automático. Con la app andando, lo reconecta; si
         * la app ya se había parado (soltaste al único o al último), lo quita de «a mano» y la arranca como la última vez:
         * con la principal, o solo con los acompañantes si arrancó con el líder en el navegador (para no sacarte de allí).
         */
        fun volverAlAutomatico(c: Context, ranura: Int?) {
            // Su pantalla del juego (si quedó abierta) ya no sirve: al reconectarlo la app, el servidor la desconecta.
            JuegoActivity.cerrar(ranura)
            if (if (ranura == null) Caza.retomarPrincipal() else Caza.retomarAcompanante(ranura)) return
            val am = Preferencias.aMano(c)
            Preferencias.guardarAMano(c, if (ranura == null) am.copy(principal = "") else am.copy(acompanantes = am.acompanantes - ranura))
            val externo = Preferencias.modoExterno(c)
            val i = Intent(c, ServicioCaza::class.java)
            if (ranura != null && externo != null) {
                Preferencias.guardarModoExterno(c, externo.first, externo.second + ranura)
                i.setAction(ACCION_ACOMPANANTE).putExtra("ranuras", (externo.second + ranura).toIntArray()).putExtra("lider", externo.first)
            } else if (ranura != null && am.principal.isNotBlank()) {
                // La principal sigue a mano: arranca solo con los acompañantes (ella de líder), como al reiniciarse.
            } else {
                Preferencias.guardarModoExterno(c, "", emptySet())
            }
            Registro.activo = true
            try { c.startForegroundService(i) } catch (e: Exception) {
                Registro.activo = false
                Registro.anotar("No pude arrancar la app para retomarlo (${e.javaClass.simpleName}); toca «Conectar».")
            }
        }
        const val ACCION_ACOMPANANTE = "roidle.app.SOLO_ACOMPANANTE"
        const val ACCION_DETENER = "roidle.app.DETENER"
        /** Cambiaste tus grupos (v1.292): reconecta si cambió quién lleva el primero ([Caza.reacomodar]); si no, los aplica. */
        const val ACCION_REACOMODAR = "roidle.app.REACOMODAR"

        /**
         * Desde la pantalla (v1.292): cambiaste dónde juega una cuenta, el líder o las reglas de un grupo. Conectada, la app lo aplica: con otro
         * líder en tu primer grupo, reconecta todas (unos segundos); si no, al momento (y conecta o suelta las que encendiste o apagaste).
         */
        fun reacomodar(c: Context): Boolean {
            if (!Caza.hayCaza) return false
            return try { c.startService(Intent(c, ServicioCaza::class.java).setAction(ACCION_REACOMODAR)); true } catch (e: Exception) { false }
        }
        private const val CANAL = "caza"
        private const val CANAL_AVISOS = "avisos"
        private const val NOTIFICACION = 1
    }
}
