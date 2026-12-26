package roidle.app

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import roidle.caza.BuildConfigLite
import roidle.caza.Pantalla
import roidle.caza.Plataforma

/**
 * La app de Android (v1.308): al arrancar, antes que la pantalla y el servicio, le da a la caza lo de Android ([plataformaAndroid]) y su
 * versión (v1.316: antes la ponía la pantalla; si Android volvía a arrancar el servicio sin ella, el juego veía «RoIdleApp/? (Android)» y el
 * informe decía «versión ?»).
 */
class AppRoIdle : Application() {
    override fun onCreate() {
        super.onCreate()
        plataformaAndroid()
        BuildConfigLite.version = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" }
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
