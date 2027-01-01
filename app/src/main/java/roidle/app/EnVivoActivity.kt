package roidle.app

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.ScriptHandler
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import roidle.nucleo.PaginaEnVivo
import roidle.nucleo.PuenteEnVivo

/**
 * «Ver en vivo» (v1.348): el juego oficial dentro de la app para MIRAR a un personaje mientras la app lo sigue llevando.
 *
 * El juego deja una sola conexión por cuenta y esa la tiene la app. Aquí la página del juego no se conecta: antes que cualquier script
 * suyo corre un guion ([PaginaEnVivo]) que cambia su WebSocket por uno de mentira, y ese habla con la app ([PuenteEnVivo]), que le da lo
 * mismo que el servidor le manda a su sesión (el espejo, [roidle.nucleo.Espejo]). Lo que la página «manda» se queda en la app: nada
 * llega al servidor. La caza no cambia; lo único que hace por esta pantalla es volver a entrar al mapa una vez, para que el servidor
 * mande todo desde el principio.
 *
 * Esta pantalla solo pone la página, pasa los mensajes y dice en qué va; cuándo cargarla de nuevo y cuándo cerrarla lo decide quien
 * mira ([roidle.nucleo.Mirada], en el hilo de las sesiones) y llega aquí por [PuenteEnVivo.Vista].
 *
 * Corre en el mismo proceso que la caza: nada de lo que pase aquí (una WebView que falla, un mensaje raro) puede tumbarlo. Todo lo que
 * corre en el hilo de la pantalla va por [cuidando]: si algo falla, la pantalla se cierra diciéndolo y la caza sigue. Y si el motor de
 * la página se cae o Android lo cierra por memoria ([motorCaido]), se atiende: sin eso Android cerraría la app entera.
 */
class EnVivoActivity : Activity(), PuenteEnVivo.Vista {
    private val ui = Handler(Looper.getMainLooper())
    private var web: WebView? = null
    private var cortina: TextView? = null
    private var puente: PuenteEnVivo? = null
    private var guion: ScriptHandler? = null
    private var ranura = -1
    private var nombre = ""
    @Volatile private var cerrada = false
    private var avisoDeEnVivo = false
    /** Las cargas de la página pedidas hace poco (para no cargarla sin fin si algo no anda). */
    private val recargas = ArrayDeque<Long>()
    private var recargaPendiente = false
    private var carga = 0
    private var falla: AlertDialog? = null
    private var mensajeRaro = false

    private val cerrarPorFondo = Runnable {
        if (!cerrada) {
            Registro.anotar("Ver en vivo: un minuto con la pantalla del juego sin mirar; la cierro. La caza sigue igual.")
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        leerPedido(intent)
        if (!soportado()) { cerrar(FALTA_WEBVIEW); return }
        try {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            armar()
        } catch (e: Throwable) {
            // Sin WebView en el teléfono (o actualizándose), o una que no deja preparar la página: no hay pantalla, y la caza ni se entera.
            Registro.anotar("Ver en vivo: no pude preparar la pantalla del juego (${e.javaClass.simpleName} · ${e.message}).")
            cerrar("No pude abrir el juego en vivo en este teléfono (${e.javaClass.simpleName}). La caza sigue igual.")
            return
        }
        synchronized(abiertas) { abiertas += java.lang.ref.WeakReference(this) }
        empezar()
    }

    /** No se puede (o ya no hay qué mirar): lo dice y se cierra. */
    private fun cerrar(motivo: String) {
        cerrada = true
        try { Toast.makeText(this, motivo, Toast.LENGTH_LONG).show() } catch (e: Throwable) { }
        finish()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun armar() {
        val w = WebView(this)
        web = w
        configurarUserAgentNavegador(w)
        val c = TextView(this).apply {
            setTextColor(Color.WHITE); setBackgroundColor(Color.BLACK); textSize = 18f; gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            // Un toque la quita para ver cómo va cargando el juego; vuelve con el próximo cambio.
            setOnClickListener { visibility = View.GONE }
        }
        cortina = c
        decir("Preparando el juego en vivo…")
        setContentView(FrameLayout(this).apply {
            addView(w, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(c, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        })
        w.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(false)
            // Solo el juego, de internet: nada de los archivos del teléfono.
            allowFileAccess = false
            allowContentAccess = false
        }
        w.webChromeClient = WebChromeClient()
        w.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                // El juego se queda aquí (y lo que cargue dentro de sus marcos); los enlaces de afuera (tienda, redes) van al navegador.
                if (!request.isForMainFrame || JuegoActivity.delJuego(request.url.host.orEmpty()) || request.url.scheme == "about") return false
                return try { startActivity(Intent(Intent.ACTION_VIEW, request.url)); true } catch (e: Exception) { true }
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                // Solo la página misma (sin internet, por ejemplo); una imagen que no baja no es motivo.
                if (request.isForMainFrame) recargar("no pude abrir la página del juego (${error.description})")
            }
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                motorCaido(view, try { detail.didCrash() } catch (e: Throwable) { false })
                // Atendido: sin esto Android cierra la app entera, y con ella la caza.
                return true
            }
        }
        val p = PuenteEnVivo(this) { quien, f -> Caza.deLaPagina(quien, f) }
        // El objeto de la app dentro de la página: solo en páginas del juego (en cada marco suyo), y solo existe en esta pantalla.
        WebViewCompat.addWebMessageListener(w, PaginaEnVivo.OBJETO, setOf(PaginaEnVivo.ORIGEN)) { _, mensaje, _, _, marco ->
            if (!cerrada) try {
                // Solo texto (lo que manda el guion); cualquier otra cosa no se mira.
                if (mensaje.type == WebMessageCompat.TYPE_STRING) mensaje.data?.let { p.deLaPagina(marco, it) }
            } catch (e: Throwable) {
                if (!mensajeRaro) { mensajeRaro = true; Registro.anotar("Ver en vivo: no entendí un mensaje de la página (${e.javaClass.simpleName}).") }
            }
        }
        puente = p
    }

    /**
     * El motor que dibuja la página dejó de existir: se cayó, o Android lo cerró porque al teléfono le faltaba memoria (el juego pesa). Si
     * no se atiende, Android cierra la app entera ([MotorDePaginas]). Esa WebView ya no sirve: se quita, la pantalla se cierra diciéndolo y
     * la caza sigue.
     */
    private fun motorCaido(view: WebView, seCayo: Boolean) {
        try {
            Registro.anotar("Ver en vivo: " + (if (seCayo) "el motor de la página del juego se cayó" else "Android cerró el motor de la página del juego (le faltaba memoria al teléfono)") +
                "; cierro la pantalla. La caza sigue igual.")
        } catch (e: Throwable) { }
        if (view === web) web = null
        MotorDePaginas.quitar(view)
        if (!cerrada) cerrar(if (seCayo) MOTOR_CAIDO else SIN_MEMORIA)
    }

    private fun leerPedido(i: Intent?) {
        ranura = i?.getIntExtra(EXTRA_RANURA, -1) ?: -1
        nombre = i?.getStringExtra(EXTRA_NOMBRE).orEmpty()
        @Suppress("DEPRECATION")
        try { setTaskDescription(ActivityManager.TaskDescription("RO en vivo · ${nombre.ifBlank { "tu personaje" }}")) } catch (e: Exception) { }
    }

    /** Le pide a la caza mirar a este personaje. Lo demás llega por [PuenteEnVivo.Vista]: primero [preparar], que carga la página. */
    private fun empezar() {
        val p = puente ?: return
        recargas.clear()
        if (!Caza.mirar(ranura, p)) cerrar("La app no está conectada: no hay nada que mirar. Conéctala y vuelve a abrir «Ver en vivo».")
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        // Se pidió otra vez: si es otro personaje, esta misma pantalla pasa a mirarlo.
        setIntent(intent)
        val antes = ranura
        leerPedido(intent)
        if (ranura != antes && puente != null && !cerrada) cuidando { decir("Preparando el juego en vivo…"); empezar() }
    }

    override fun onStart() {
        super.onStart()
        ui.removeCallbacks(cerrarPorFondo)
    }

    override fun onStop() {
        super.onStop()
        // Sin nadie mirando no tiene caso tener el juego cargado: al minuto se cierra sola.
        if (!cerrada) ui.postDelayed(cerrarPorFondo, FONDO_MAX_MS)
    }

    override fun onDestroy() {
        cerrada = true
        ui.removeCallbacksAndMessages(null)
        try { puente?.let { Caza.dejarDeMirar(it) } } catch (e: Throwable) { }
        try { falla?.dismiss() } catch (e: Throwable) { }
        synchronized(abiertas) { abiertas.removeAll { it.get() == null || it.get() === this } }
        try { web?.let { it.loadUrl("about:blank"); it.destroy() } } catch (e: Throwable) { }
        web = null
        super.onDestroy()
    }

    /** Corre [f] cuidando al proceso (es el de la caza): si falla, la pantalla se cierra diciéndolo y nada más. */
    private fun cuidando(f: () -> Unit) {
        if (cerrada) return
        try { f() } catch (e: Throwable) {
            Registro.anotar("Ver en vivo: la pantalla del juego falló (${e.javaClass.simpleName} · ${e.message}); la cierro. La caza sigue igual.")
            cerrar("La pantalla del juego falló (${e.javaClass.simpleName}). La caza sigue igual.")
        }
    }

    /** En el hilo de la pantalla y [cuidando]. */
    private fun enPantalla(f: () -> Unit) { ui.post { cuidando(f) } }

    // ── Lo que pide quien mira (llega en el hilo de las sesiones) ────────────────────────────────

    override fun alMarco(marco: Any, texto: String) {
        // Un marco que ya no existe (la página cambió) no es una falla: ese mensaje no tiene a quién llegarle.
        ui.post { if (!cerrada) try { (marco as JavaScriptReplyProxy).postMessage(texto) } catch (e: Throwable) { } }
    }

    override fun preparar(guion: String) = enPantalla {
        val w = web ?: return@enPantalla
        try {
            this.guion?.remove()
            this.guion = WebViewCompat.addDocumentStartJavaScript(w, guion, setOf(PaginaEnVivo.ORIGEN))
        } catch (e: Throwable) {
            Registro.anotar("Ver en vivo: no pude preparar la página del juego (${e.javaClass.simpleName} · ${e.message}).")
            fallar("no pude preparar la página del juego")
            return@enPantalla
        }
        cargar()
    }

    override fun recargar(motivo: String) = enPantalla {
        // Varios motivos seguidos son una sola carga.
        if (recargaPendiente || falla != null) return@enPantalla
        val ahora = SystemClock.elapsedRealtime()
        while (recargas.isNotEmpty() && ahora - recargas.first() > VENTANA_MS) recargas.removeFirst()
        if (recargas.size >= MAX_RECARGAS) { fallar(motivo); return@enPantalla }
        recargas.addLast(ahora)
        Registro.anotar("Ver en vivo: cargo el juego de nuevo ($motivo).")
        recargaPendiente = true
        decir("Cargando el juego de nuevo…")
        ui.postDelayed({ recargaPendiente = false; if (falla == null) cuidando { cargar() } }, ESPERA_DE_RECARGA_MS)
    }

    override fun estado(texto: String, enVivo: Boolean) = enPantalla {
        if (!enVivo) { decir(texto); return@enPantalla }
        cortina?.visibility = View.GONE
        if (!avisoDeEnVivo) {
            avisoDeEnVivo = true
            Toast.makeText(this, "En vivo: ves lo que el servidor le manda a la app. Es solo para mirar; lo que toques no llega al juego.", Toast.LENGTH_LONG).show()
        }
    }

    override fun terminar(motivo: String) = enPantalla { cerrar(motivo) }

    // ── La página ────────────────────────────────────────────────────────────────────────────────

    private fun decir(texto: String) {
        val c = cortina ?: return
        c.text = "${texto.ifBlank { "Cargando el juego…" }}\n\nLa app sigue jugando con ${nombre.ifBlank { "tu personaje" }}.\n(toca para ver cómo carga)"
        c.visibility = View.VISIBLE
    }

    /** Carga la página del juego desde cero: su guion corre primero y ella entra sola con lo que le dejó. */
    private fun cargar() {
        val p = puente ?: return
        val w = web ?: return
        p.cargaNueva()
        val esta = ++carga
        w.loadUrl(JuegoActivity.URL)
        // Si a los 3 min la página ni siquiera abrió su conexión (no bajó, se colgó), se carga de nuevo.
        ui.postDelayed({ if (!cerrada && carga == esta && p.abiertos == 0) recargar("la página del juego no arrancó en 3 min") }, ARRANQUE_MAX_MS)
    }

    /** No se pudo (o se cargó demasiadas veces): se dice y se ofrece reintentar. La caza no se entera. */
    private fun fallar(motivo: String) {
        if (cerrada || falla != null) return
        Registro.anotar("Ver en vivo: no pude mantener el juego en vivo ($motivo).")
        decir("No pude mantener el juego en vivo.")
        falla = try {
            AlertDialog.Builder(this).setTitle("Ver en vivo")
                .setMessage("No pude mantener el juego en vivo: $motivo.\n\nLa caza sigue igual: esto es solo la pantalla para mirar.")
                .setCancelable(false)
                .setPositiveButton("Reintentar") { _, _ -> falla = null; recargas.clear(); cuidando { decir("Cargando el juego de nuevo…"); cargar() } }
                .setNegativeButton("Cerrar") { _, _ -> falla = null; finish() }
                .show()
        } catch (e: Throwable) { finish(); null }
    }

    companion object {
        const val FALTA_WEBVIEW = "Para ver en vivo hace falta una versión más nueva de «WebView del sistema Android». Actualízala desde Play Store y vuelve a probar."
        const val SIN_MEMORIA = "Android cerró el juego en vivo: al teléfono le faltaba memoria. La caza sigue igual; puedes volver a abrir «Ver en vivo»."
        const val MOTOR_CAIDO = "La página del juego en vivo se cayó. La caza sigue igual; puedes volver a abrir «Ver en vivo»."
        private const val EXTRA_RANURA = "ranura"
        private const val EXTRA_NOMBRE = "nombre"
        /** Las veces que se carga la página de nuevo en [VENTANA_MS] antes de parar y preguntar. */
        private const val MAX_RECARGAS = 6
        private const val VENTANA_MS = 10 * 60_000L
        private const val ESPERA_DE_RECARGA_MS = 1_500L
        private const val ARRANQUE_MAX_MS = 180_000L
        private const val FONDO_MAX_MS = 60_000L

        private val abiertas = ArrayList<java.lang.ref.WeakReference<EnVivoActivity>>()

        /** Solo para las pruebas: da por buena (o por mala) la WebView sin preguntarle. */
        @Volatile internal var soporteDePrueba: Boolean? = null

        /** Hay una pantalla «Ver en vivo» abierta: la app no se actualiza sola mientras tanto (se cerraría en tus manos). */
        fun hayAbierta(): Boolean = synchronized(abiertas) { abiertas.any { it.get()?.let { a -> !a.cerrada && !a.isFinishing } == true } }

        /** Si la WebView del teléfono trae lo que hace falta: correr un guion antes que la página y hablar con ella por mensajes. */
        fun soportado(): Boolean = soporteDePrueba ?: try {
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) && WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)
        } catch (e: Throwable) { false }

        /** Abre «Ver en vivo» para [nombre] ([ranura] null = la del lugar 0). Una sola pantalla: si ya está abierta, pasa a mirarlo a él. */
        fun abrir(c: Context, nombre: String, ranura: Int?) {
            c.startActivity(Intent(c, EnVivoActivity::class.java)
                .setData(Uri.parse("roidle-en-vivo://ver"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT)
                .putExtra(EXTRA_NOMBRE, nombre).putExtra(EXTRA_RANURA, ranura ?: -1))
        }
    }
}
