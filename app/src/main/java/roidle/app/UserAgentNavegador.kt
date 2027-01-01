package roidle.app

import android.webkit.WebSettings
import android.webkit.WebView

internal fun configurarUserAgentNavegador(web: WebView) {
    val userAgentDelSistema = WebSettings.getDefaultUserAgent(web.context)
    web.settings.userAgentString = normalizarUserAgentWebView(userAgentDelSistema)
}

internal fun normalizarUserAgentWebView(userAgent: String): String =
    userAgent
        .replace(Regex(""";\s*wv(?=\s|\))"""), "")
        .replace(Regex("""\bVersion/4\.0\s+"""), "")
        .replace(Regex("""[ \t]{2,}"""), " ")
        .trim()
