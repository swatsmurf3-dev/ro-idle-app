package roidle.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Diagnóstico local y de JavaScript del WebView, sin cargar páginas externas ni leer cookies. */
class DiagnosticoNavegadorActivity : Activity() {
    private lateinit var resultado: TextView
    private lateinit var web: WebView
    private val informe = StringBuilder()
    private var paginaLista = false

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(7, 11, 22)
        window.navigationBarColor = Color.rgb(7, 11, 22)

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(10, 15, 30))
        }
        val barra = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14f), dp(8f), dp(14f), dp(8f))
            setBackgroundColor(Color.rgb(7, 11, 22))
        }
        val volver = TextView(this).apply {
            text = "‹  Volver"
            textSize = 15f
            setTextColor(Color.rgb(232, 190, 106))
            setPadding(0, dp(8f), dp(12f), dp(8f))
            setOnClickListener { finish() }
        }
        val titulo = TextView(this).apply {
            text = "DIAGNÓSTICO DEL NAVEGADOR"
            textSize = 13f
            setTextColor(Color.rgb(236, 230, 214))
            gravity = Gravity.CENTER_VERTICAL
        }
        barra.addView(volver)
        barra.addView(titulo, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        raiz.addView(barra)

        val intro = TextView(this).apply {
            text = "Esta pantalla mide una instancia independiente de diagnóstico con la configuración base compartida de RO Idle. No es una captura en vivo de las otras pantallas, que pueden tener ajustes propios. No abre Chrome ni visita sitios externos."
            textSize = 13f
            setTextColor(Color.rgb(190, 196, 210))
            setPadding(dp(16f), dp(12f), dp(16f), dp(12f))
        }
        raiz.addView(intro)

        val acciones = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12f), dp(4f), dp(12f), dp(8f))
        }
        val ejecutar = boton("Ejecutar / actualizar") { ejecutarDiagnostico() }
        val copiar = boton("Copiar informe") {
            val texto = informe.toString()
            if (texto.isNotBlank()) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Diagnóstico RO Idle", texto))
                android.widget.Toast.makeText(this, "Informe copiado", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
        acciones.addView(ejecutar, LinearLayout.LayoutParams(0, dp(44f), 1f).apply { marginEnd = dp(6f) })
        acciones.addView(copiar, LinearLayout.LayoutParams(0, dp(44f), 1f).apply { marginStart = dp(6f) })
        raiz.addView(acciones)

        val filaMotor = LinearLayout(this).apply {
            setPadding(dp(12f), 0, dp(12f), dp(8f))
        }
        filaMotor.addView(boton("Probar motor GeckoView") {
            startActivity(Intent(this, PruebaGeckoViewActivity::class.java))
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44f)))
        raiz.addView(filaMotor)

        resultado = TextView(this).apply {
            text = "Preparando diagnóstico…"
            textSize = 12f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextColor(Color.rgb(236, 230, 214))
            setTextIsSelectable(true)
            setPadding(dp(14f), dp(14f), dp(14f), dp(24f))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(resultado)
        }
        raiz.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(raiz)

        web = WebView(this)
        configurarWebViewBase(web)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = false
            blockNetworkLoads = true
        }
        web.addJavascriptInterface(PuenteDiagnostico(), "ROIDLE_DIAG")
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                paginaLista = true
                ejecutarDiagnostico()
            }
        }
        web.loadDataWithBaseURL("https://diagnostico.ro-idle.invalid/", HTML, "text/html", "UTF-8", null)
    }

    private fun boton(texto: String, accion: () -> Unit) = TextView(this).apply {
        text = texto
        gravity = Gravity.CENTER
        textSize = 12f
        setTextColor(Color.rgb(7, 11, 22))
        setBackgroundColor(Color.rgb(232, 190, 106))
        setPadding(dp(8f), 0, dp(8f), 0)
        setOnClickListener { accion() }
    }

    private fun ejecutarDiagnostico() {
        if (!paginaLista) {
            resultado.text = "Preparando el diagnóstico…"
            return
        }
        val paqueteWebView = try {
            WebView.getCurrentWebViewPackage()?.let { "${it.packageName} ${it.versionName} (versionCode ${if (Build.VERSION.SDK_INT >=  P_VERSION_CODE) it.longVersionCode else it.versionCode.toLong()})" }
                ?: "No disponible"
        } catch (e: Exception) { "No disponible: ${e.javaClass.simpleName}" }
        val ua = try { web.settings.userAgentString } catch (e: Exception) { "No disponible" }
        val b = StringBuilder()
        b.appendLine("RO IDLE · DIAGNÓSTICO DEL NAVEGADOR")
        b.appendLine("Fecha: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())}")
        b.appendLine()
        b.appendLine("[APLICACIÓN Y ANDROID]")
        b.appendLine("Aplicación: ${packageName}")
        b.appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        b.appendLine("Dispositivo: ${Build.MANUFACTURER} ${Build.MODEL}")
        b.appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString()}")
        b.appendLine("WebView provider: $paqueteWebView")
        b.appendLine()
        b.appendLine("[CONFIGURACIÓN NATIVA DEL WEBVIEW]")
        b.appendLine("User-Agent configurado: $ua")
        b.appendLine("JavaScript: ${web.settings.javaScriptEnabled}")
        b.appendLine("DOM storage: ${web.settings.domStorageEnabled}")
        b.appendLine("Cookies aceptadas: ${android.webkit.CookieManager.getInstance().acceptCookie()}")
        b.appendLine("Acceso a archivos: ${web.settings.allowFileAccess}")
        b.appendLine("Acceso a contenido: ${web.settings.allowContentAccess}")
        b.appendLine("Contenido mixto: ${web.settings.mixedContentMode} (0 = nunca permitir)")
        b.appendLine("Ventanas JavaScript automáticas: ${web.settings.javaScriptCanOpenWindowsAutomatically}")
        b.appendLine("Ventanas múltiples: false (establecido por la configuración base)")
        b.appendLine("Cookies de terceros aceptadas en esta instancia: ${android.webkit.CookieManager.getInstance().acceptThirdPartyCookies(web)}")
        b.appendLine("Bloqueo de red en esta pantalla: ${web.settings.blockNetworkLoads} (solo diagnóstico)")
        b.appendLine()
        b.appendLine("[JAVASCRIPT]")
        b.appendLine("Esperando navigator y User-Agent Client Hints…")
        informe.clear()
        informe.append(b)
        resultado.text = b.toString()
        web.evaluateJavascript(JS) { raw ->
            val js = try { JSONObject(raw?.let { org.json.JSONTokener(it).nextValue() as? String ?: it } ?: "{}") }
                catch (_: Exception) { JSONObject().put("error", "No se pudo interpretar la respuesta de JavaScript") }
            val completo = StringBuilder(informe)
            completo.appendLine()
            completo.appendLine("[RESULTADOS JAVASCRIPT]")
            val keys = listOf(
                "userAgent", "platform", "vendor", "appVersion", "language", "languages", "hardwareConcurrency",
                "deviceMemory", "maxTouchPoints", "cookieEnabled", "javaEnabled", "webdriver", "plugins",
                "screen", "viewport", "timezone", "connection", "secureContext", "userAgentDataSupported",
                "uaBrands", "uaMobile", "uaPlatform", "uaHighEntropy", "error"
            )
            for (key in keys) if (js.has(key)) completo.appendLine("$key: ${js.opt(key)}")
            completo.appendLine()
            completo.appendLine("[LÍMITES DE ESTA PRUEBA]")
            completo.appendLine("No se leen cookies, tokens, contraseñas ni datos de sesión.")
            completo.appendLine("Los encabezados HTTP reales de la petición no se pueden confirmar desde navigator; requieren una captura del lado del servidor.")
            completo.appendLine("Los Client Hints de alta entropía solo aparecen si Chromium los expone en este WebView.")
            completo.appendLine("Esta pantalla usa contenido local y una instancia independiente; las opciones particulares de Juego, Crear cuenta, En vivo y Wiki deben comprobarse en sus propias pantallas.")
            informe.clear()
            informe.append(completo)
            resultado.text = completo.toString()
        }
    }

    private inner class PuenteDiagnostico {
        @JavascriptInterface fun listo(datos: String) {
            runOnUiThread {
                // El resultado JS se incorpora en ejecutarDiagnostico; este puente se reserva para futuras comprobaciones.
            }
        }
    }

    override fun onDestroy() {
        try { web.removeJavascriptInterface("ROIDLE_DIAG"); web.stopLoading(); web.loadUrl("about:blank"); web.destroy() } catch (_: Exception) { }
        super.onDestroy()
    }

    companion object {
        private const val P_VERSION_CODE = 28
        private val HTML = """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"></head><body><script>
(async function(){
 const d={};
 try {
  d.userAgent=navigator.userAgent||"";
  d.platform=navigator.platform||"";
  d.vendor=navigator.vendor||"";
  d.appVersion=navigator.appVersion||"";
  d.language=navigator.language||"";
  d.languages=(navigator.languages||[]).join(", ");
  d.hardwareConcurrency=navigator.hardwareConcurrency??"no expuesto";
  d.deviceMemory=navigator.deviceMemory??"no expuesto";
  d.maxTouchPoints=navigator.maxTouchPoints??"no expuesto";
  d.cookieEnabled=navigator.cookieEnabled;
  d.javaEnabled=typeof navigator.javaEnabled==="function"?navigator.javaEnabled():"API ausente";
  d.webdriver=("webdriver" in navigator)?navigator.webdriver:"propiedad ausente";
  d.plugins=navigator.plugins?String(navigator.plugins.length):"API ausente";
  d.screen=screen.width+"x"+screen.height+" · "+screen.colorDepth+" bits";
  d.viewport=innerWidth+"x"+innerHeight+" · DPR "+devicePixelRatio;
  d.timezone=Intl.DateTimeFormat().resolvedOptions().timeZone;
  d.connection=navigator.connection?JSON.stringify({effectiveType:navigator.connection.effectiveType,rtt:navigator.connection.rtt,downlink:navigator.connection.downlink}):"API ausente";
  d.secureContext=isSecureContext;
  d.userAgentDataSupported=!!navigator.userAgentData;
  if(navigator.userAgentData){
    d.uaBrands=JSON.stringify(navigator.userAgentData.brands||[]);
    d.uaMobile=navigator.userAgentData.mobile;
    d.uaPlatform=navigator.userAgentData.platform;
    try {
      const h=await navigator.userAgentData.getHighEntropyValues(["architecture","bitness","model","platformVersion","uaFullVersion","fullVersionList","wow64"]);
      d.uaHighEntropy=JSON.stringify(h);
    } catch(e) { d.uaHighEntropy="No disponible: "+e.name; }
  } else {
    d.uaBrands="API ausente";
    d.uaMobile="API ausente";
    d.uaPlatform="API ausente";
    d.uaHighEntropy="API ausente";
  }
 } catch(e) { d.error=e.name+": "+e.message; }
 document.title=JSON.stringify(d);
})();
</script></body></html>"""
        private const val JS = "(function(){return document.title;})()"
    }
}
