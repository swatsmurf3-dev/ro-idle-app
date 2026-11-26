package roidle.app

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject

/**
 * El juego oficial (play.roclassicidle.com.br) dentro de la app, para jugar a mano un personaje que la app soltó.
 *
 * Entra directo al personaje con la «retomada» del propio cliente: lo que el juego guarda en `sessionStorage`
 * (`ragidle:retomada`) para volver a entrar tras recargar la página —la sesión de la cuenta, su servidor de personajes y
 * el personaje; vale 5 min—. Se escribe con una página mínima del mismo origen y luego se abre el juego en la misma
 * pestaña, que la consume y entra sin pedir cuenta ni elegir personaje. Si el servidor no la acepta, el juego muestra su
 * pantalla de entrada de siempre.
 */
class JuegoActivity : Activity() {
    private lateinit var web: WebView
    private var ranura: Int? = null
    private var nombre = ""

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ranura = intent.getIntExtra(EXTRA_RANURA, -1).takeIf { it >= 0 }
        nombre = intent.getStringExtra(EXTRA_NOMBRE).orEmpty()
        web = WebView(this)
        setContentView(web)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(false)
        }
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                // El juego se queda aquí; los enlaces de afuera (tienda, redes) van al navegador.
                val host = request.url.host.orEmpty()
                if (host.endsWith("roclassicidle.com.br") || request.url.scheme == "about") return false
                return try { startActivity(Intent(Intent.ACTION_VIEW, request.url)); true } catch (e: Exception) { true }
            }
        }
        if (savedInstanceState != null) { web.restoreState(savedInstanceState); return }
        val retomada = intent.getStringExtra(EXTRA_RETOMADA)
        if (retomada != null) {
            val js = "try{sessionStorage.setItem('ragidle:retomada'," + JSONObject.quote(retomada) + ")}catch(e){}" +
                ";location.replace(" + JSONObject.quote(URL) + ")"
            web.loadDataWithBaseURL(URL, "<html><body style=\"background:#000\"><script>$js</script></body></html>", "text/html", "utf-8", null)
        } else web.loadUrl(URL)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    @Deprecated("Atrás abre la pregunta de salir")
    override fun onBackPressed() {
        AlertDialog.Builder(this).setTitle("Salir del juego")
            .setMessage("¿Que la app vuelva a tomar a ${nombre.ifBlank { "este personaje" }}? Si sales sin volver, sigue a mano y lo retomas después desde «Estado».")
            .setPositiveButton("Volver al automático") { _, _ -> salir(volver = true) }
            .setNeutralButton("Salir (sigue a mano)") { _, _ -> salir(volver = false) }
            .setNegativeButton("Seguir jugando", null)
            .show()
    }

    private fun salir(volver: Boolean) {
        // Primero se cierra el juego (su conexión), después la app reconecta al personaje.
        try { web.loadUrl("about:blank"); web.destroy() } catch (e: Exception) { }
        if (volver) {
            val r = ranura
            Handler(Looper.getMainLooper()).postDelayed({
                if (r == null) ServicioCaza.retomarPrincipal() else ServicioCaza.retomarAcompanante(r)
            }, 1500)
        }
        finish()
    }

    override fun onDestroy() {
        try { web.destroy() } catch (e: Exception) { }
        super.onDestroy()
    }

    companion object {
        const val URL = "https://play.roclassicidle.com.br/"
        private const val EXTRA_RETOMADA = "retomada"
        private const val EXTRA_RANURA = "ranura"
        private const val EXTRA_NOMBRE = "nombre"

        /** Abre el juego para [nombre] ([ranura] null = la principal), entrando directo con [retomada] si la hay. */
        fun abrir(c: Context, nombre: String, ranura: Int?, retomada: String?) {
            c.startActivity(Intent(c, JuegoActivity::class.java)
                .putExtra(EXTRA_NOMBRE, nombre).putExtra(EXTRA_RANURA, ranura ?: -1)
                .apply { retomada?.let { putExtra(EXTRA_RETOMADA, it) } })
        }

        /** Por si no hay pantalla del juego: el navegador del teléfono. */
        fun enNavegador(c: Context) {
            c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(URL)))
        }
    }
}
