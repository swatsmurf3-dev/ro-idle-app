package roidle.app

import android.webkit.WebSettings
import android.webkit.WebView

/**
 * Configuración segura compartida por las WebViews de RO Idle.
 *
 * Cada pantalla conserva después sus opciones funcionales (por ejemplo, DOM Storage
 * o reproducción multimedia). No se habilita contenido mixto ni acceso local.
 */
internal fun configurarUserAgentNavegador(web: WebView) {
    val settings = web.settings
    val userAgentDelSistema = WebSettings.getDefaultUserAgent(web.context)

    settings.userAgentString = normalizarUserAgentWebView(userAgentDelSistema)
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    settings.javaScriptCanOpenWindowsAutomatically = false
    settings.setSupportMultipleWindows(false)
}

internal fun normalizarUserAgentWebView(userAgent: String): String =
    userAgent
        .replace(Regex(""";\s*wv(?=\s|\))"""), "")
        .replace(Regex("""\bVersion/4\.0\s+"""), "")
        .replace(Regex("""[ \t]{2,}"""), " ")
        .trim()
