package roidle.app

import android.content.Context
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession

/**
 * Punto único de acceso al motor Gecko integrado en RO Idle.
 *
 * El runtime vive mientras vive el proceso; cada pantalla conserva su propia sesión.
 * No comparte cookies ni estado de navegación entre sesiones por accidente.
 */
internal object MotorGecko {
    @Volatile private var runtime: GeckoRuntime? = null

    fun runtime(context: Context): GeckoRuntime =
        runtime ?: synchronized(this) {
            runtime ?: GeckoRuntime.create(context.applicationContext).also { runtime = it }
        }

    fun nuevaSesion(context: Context): GeckoSession =
        GeckoSession().also { it.open(runtime(context)) }
}
