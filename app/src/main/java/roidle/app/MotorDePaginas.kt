package roidle.app

import android.app.Activity
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.Toast

/**
 * El motor de las páginas (v1.348). Android dibuja todas las páginas de la app (el juego a mano, el juego en vivo, crear la cuenta, el motor
 * de la wiki) en un mismo motor aparte. Cuando al teléfono le falta memoria, o ese motor falla, deja de existir, y Android le avisa a cada
 * pantalla que tenía una página (`WebViewClient.onRenderProcessGone`). Si una sola no atiende el aviso, Android cierra la app entera, y con
 * ella la caza. Todas lo atienden igual: esa página ya no sirve, se quita, y la pantalla se cierra diciéndolo.
 */
internal object MotorDePaginas {
    /** Quita de la pantalla la página [view], que ya no sirve, y la destruye. Nunca falla. */
    fun quitar(view: WebView) {
        try { (view.parent as? ViewGroup)?.removeView(view) } catch (e: Throwable) { }
        try { view.destroy() } catch (e: Throwable) { }
    }

    /**
     * El motor dejó de existir con [pantalla] abierta: lo anota ([cual] dice qué pantalla es), quita la página y, si la pantalla no se
     * estaba cerrando ya, la cierra diciendo [aviso]. Devuelve siempre true: el aviso quedó atendido y Android no cierra la app.
     */
    fun seCerro(pantalla: Activity, view: WebView, cual: String, aviso: String): Boolean {
        try { Registro.anotar("$cual: el motor de la página se cerró (falta de memoria o una falla); cierro esa pantalla.") } catch (e: Throwable) { }
        quitar(view)
        try {
            if (!pantalla.isFinishing) {
                Toast.makeText(pantalla, aviso, Toast.LENGTH_LONG).show()
                pantalla.finish()
            }
        } catch (e: Throwable) { }
        return true
    }
}
