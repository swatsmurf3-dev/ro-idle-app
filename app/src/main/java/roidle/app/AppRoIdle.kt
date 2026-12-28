package roidle.app

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import roidle.caza.Pantalla
import roidle.caza.Plataforma
import roidle.nucleo.RedPrivada

/**
 * La app de Android (v1.308): al arrancar, antes que la pantalla y el servicio, le da a la caza lo de Android ([plataformaAndroid]).
 */
class AppRoIdle : Application() {
    override fun onCreate() {
        super.onCreate()
        plataformaAndroid()
        // El wifi por donde se encuentran los dos teléfonos de un grupo (v1.385).
        Plataforma.redLocal = RedDelWifi(this)
        // Y, si no están en el mismo wifi, la red privada de los dos (Tailscale…, v1.394).
        Plataforma.redPrivada = VpnDelCelular(this).let { vpn ->
            RedPrivada(vpn::direcciones, { Preferencias.direccionDelOtro(this) }, { Preferencias.guardarDireccionDelOtro(this, it) })
        }
        // Y lo que se ve y se toca de los del otro teléfono desde el que lleva el grupo (v1.386).
        Plataforma.mando = MandoEnLaApp(this)
    }
}

/**
 * Las piezas de Android para la caza ([Plataforma], fase 11.1 del plan): el reloj de siempre (`SystemClock.elapsedRealtime()`), el hilo
 * principal para avisarle a la pantalla y la prioridad de fondo de Android para el autopiloto. Lo mismo que se usaba antes de la v1.308.
 */
fun plataformaAndroid() {
    Plataforma.reloj = { SystemClock.elapsedRealtime() }
    Plataforma.pantalla = PantallaAndroid(Handler(Looper.getMainLooper()))
    Plataforma.deFondo = { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND) }
}

/** El hilo principal de Android como [Pantalla]. */
class PantallaAndroid(private val principal: Handler) : Pantalla {
    override fun enSuHilo(): Boolean = Looper.myLooper() == Looper.getMainLooper()

    override fun despues(ms: Long, accion: () -> Unit) {
        principal.postDelayed(accion, ms)
    }
}
