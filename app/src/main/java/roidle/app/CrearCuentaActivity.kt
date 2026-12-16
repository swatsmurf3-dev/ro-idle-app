package roidle.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView

/**
 * La página oficial del juego para crear una cuenta (roclassicidle.com.br/#cadastro), dentro de la app (v1.252). La cuenta se crea
 * ahí, como en el navegador: con el correo y la verificación de Cloudflare de la página. La app no llena ni lee nada de lo que
 * escribes; al volver, el usuario y la contraseña nuevos van en la pantalla de inicio.
 */
class CrearCuentaActivity : Activity() {
    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dp = { v: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt() }
        val volver = TextView(this).apply {
            text = "‹  Volver a RO Idle"
            setTextColor(Color.rgb(0xE8, 0xBE, 0x6A)); textSize = 16f
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16f), 0, dp(16f), 0)
            setBackgroundColor(Color.rgb(0x07, 0x0B, 0x16))
            setOnClickListener { finish() }
        }
        val pista = TextView(this).apply {
            text = "Cuando la crees, vuelve y escribe el usuario y la contraseña en la pantalla de inicio."
            setTextColor(Color.rgb(0xB5, 0xAE, 0x9E)); textSize = 13f
            setPadding(dp(16f), 0, dp(16f), dp(10f))
            setBackgroundColor(Color.rgb(0x07, 0x0B, 0x16))
        }
        web = WebView(this)
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(0x0A, 0x0F, 0x1E))
            addView(volver, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52f)))
            addView(pista, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        })
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            setSupportZoom(false)
        }
        // La verificación de Cloudflare vive en su propio marco: necesita sus cookies.
        CookieManager.getInstance().apply { setAcceptCookie(true); setAcceptThirdPartyCookies(web, true) }
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                // La página del juego (y su verificación) se queda aquí; los enlaces de afuera (redes, correo) van al navegador.
                val host = request.url.host.orEmpty()
                if (JuegoActivity.delJuego(host) || host == "challenges.cloudflare.com" || request.url.scheme == "about") return false
                return try { startActivity(Intent(Intent.ACTION_VIEW, request.url)); true } catch (e: Exception) { true }
            }
        }
        if (savedInstanceState != null) web.restoreState(savedInstanceState) else web.loadUrl(URL)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    @Deprecated("Atrás vuelve en la página y, al principio, a la app")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else finish()
    }

    override fun onDestroy() {
        try { web.destroy() } catch (e: Exception) { }
        super.onDestroy()
    }

    companion object {
        /** La página de registro del juego (la misma que abre el juego en «Criar conta»). */
        const val URL = "https://roclassicidle.com.br/#cadastro"
    }
}
