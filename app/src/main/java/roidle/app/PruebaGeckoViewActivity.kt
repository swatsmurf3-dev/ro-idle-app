package roidle.app

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

/**
 * Piloto aislado de GeckoView. No reemplaza las WebView actuales ni interviene en la lógica de caza.
 * La página about:buildconfig es interna del motor y permite comprobar que Gecko arrancó realmente.
 */
class PruebaGeckoViewActivity : Activity() {
    private lateinit var geckoView: GeckoView
    private lateinit var session: GeckoSession

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(7, 11, 22)
        window.navigationBarColor = Color.rgb(7, 11, 22)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(10, 15, 30))
        }
        val header = TextView(this).apply {
            text = "GECKOVIEW · MOTOR INTEGRADO\nPrueba del sitio real · sesión aislada"
            textSize = 13f
            setTextColor(Color.rgb(236, 230, 214))
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        root.addView(header, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        geckoView = GeckoView(this)
        root.addView(geckoView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)

        session = MotorGecko.nuevaSesion(applicationContext)
        session.setContentDelegate(object : GeckoSession.ContentDelegate {})
        geckoView.setSession(session)
        // Primera validación con el mismo sitio del juego; no cambia aún el motor de las pantallas productivas.
        MotorGecko.conectarPuente(
            applicationContext,
            session,
            alAbrirPagina = { href ->
                runOnUiThread { header.text = "GECKOVIEW · PUENTE CONECTADO\n$href" }
            },
            alInstalar = { session.loadUri(JuegoActivity.URL) },
            alFallar = { error ->
                runOnUiThread {
                    header.text = "GECKOVIEW · ERROR DEL PUENTE\n${error.javaClass.simpleName}"
                }
            }
        )
    }

    override fun onResume() {
        super.onResume()
        if (::session.isInitialized) session.setActive(true)
    }

    override fun onPause() {
        if (::session.isInitialized) session.setActive(false)
        super.onPause()
    }

    override fun onDestroy() {
        if (::session.isInitialized) {
            try {
                session.close()
            } catch (_: Throwable) {
            }
        }
        super.onDestroy()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

}
