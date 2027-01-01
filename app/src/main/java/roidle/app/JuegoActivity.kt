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
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.TextView
import org.json.JSONObject

/**
 * El juego oficial (play.roclassicidle.com.br) dentro de la app, para jugar a mano un personaje que la app soltó.
 *
 * Entra solo, como lo haría el jugador: con el usuario y la contraseña de esa cuenta (los que ya usa la app) llena la
 * ventana «Entrar» del juego (`#WinLogin`: `input.user`, `input.pass`, `.connect`), en la lista de personajes toca al
 * personaje por su nombre (`.char_canvas` › `.name`; `mousedown` en su lienzo lo elige) y «Entrar em Midgard»
 * (`.btn.ok`). Mientras tanto tapa la pantalla con «Entrando…» y la muestra cuando el personaje ya está en el mapa
 * (aparece su ventana de estado, `#BasicInfo…`). Las ventanas del juego están en «shadow DOM» y a veces en un iframe del
 * mismo sitio: el vigía las busca en los dos. La contraseña queda solo dentro de ese vigía (no en variables del juego).
 */
class JuegoActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var cortina: TextView
    private val manejador = Handler(Looper.getMainLooper())
    private val mostrarJuego = Runnable {
        if (::cortina.isInitialized && !isFinishing) cortina.visibility = View.GONE
    }
    private var ranura: Int? = null
    private var nombre = ""

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ranura = intent.getIntExtra(EXTRA_RANURA, -1).takeIf { it >= 0 }
        nombre = intent.getStringExtra(EXTRA_NOMBRE).orEmpty()
        // Android la recrea (desde «recientes») después de que la app retomó a este personaje: no se vuelve a entrar (el
        // vigía entraría solo con la cuenta y la app y el juego se la quitarían uno al otro).
        if (savedInstanceState != null && laAppLoTiene()) {
            android.widget.Toast.makeText(this, "La app ya tiene a ${nombre.ifBlank { "este personaje" }} en automático.", android.widget.Toast.LENGTH_LONG).show()
            finish(); return
        }
        synchronized(abiertas) { abiertas[ranura ?: -1] = java.lang.ref.WeakReference(this) }
        val cuenta = ranura?.let { Credenciales.leerAcompanante(this, it) } ?: Credenciales.leer(this)
        val personaje = nombre.ifBlank { cuenta.personaje }.trim()
        // Cada personaje en su propia tarea (su tarjeta en «recientes»): volver a la app desde el ícono o un aviso no
        // cierra esta pantalla (la principal es «singleTask» y cerraría todo lo que tenga encima en su tarea).
        @Suppress("DEPRECATION")
        try { setTaskDescription(ActivityManager.TaskDescription("RO · ${personaje.ifBlank { "juego" }}")) } catch (e: Exception) { }

        web = WebView(this)
        configurarWebViewBase(web)
        cortina = TextView(this).apply {
            text = "Entrando con ${personaje.ifBlank { "tu personaje" }}…\n\n(toca para ver el juego ya)"
            setTextColor(Color.WHITE); setBackgroundColor(Color.BLACK); textSize = 18f; gravity = Gravity.CENTER
            setOnClickListener {
                manejador.removeCallbacks(mostrarJuego)
                visibility = View.GONE
            }
        }
        setContentView(FrameLayout(this).apply {
            addView(web, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(cortina, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        })
        // Por si algo del camino cambia en el juego: a los 90 s se muestra igual.
        // El callback se conserva para poder retirarlo al cerrar la Activity.
        manejador.postDelayed(mostrarJuego, 90_000)

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(false)
            // Solo el juego, de internet: nada de los archivos del teléfono (v1.267; en Android 8 a 10 venía permitido).
            allowFileAccess = false
            allowContentAccess = false
        }
        web.addJavascriptInterface(object {
            @JavascriptInterface fun enMapa() {
                runOnUiThread {
                    manejador.removeCallbacks(mostrarJuego)
                    cortina.visibility = View.GONE
                }
            }
        }, "RoIdleApp")
        web.webChromeClient = WebChromeClient()
        val vigia = vigia(cuenta.usuario, cuenta.contrasena, personaje)
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                // El juego se queda aquí; los enlaces de afuera (tienda, redes) van al navegador.
                if (delJuego(request.url.host.orEmpty()) || request.url.scheme == "about") return false
                return try { startActivity(Intent(Intent.ACTION_VIEW, request.url)); true } catch (e: Exception) { true }
            }
            override fun onPageFinished(view: WebView, url: String) {
                // El vigía (que lleva la contraseña) solo en la página del juego, nunca en otra que se le parezca.
                val u = Uri.parse(url)
                if (u.scheme == "https" && u.host == HOST) view.evaluateJavascript(vigia, null)
            }
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                motorCaido(view)
                // Atendido (v1.348): sin esto Android cierra la app entera, y con ella la caza de los demás personajes.
                return true
            }
        }
        if (savedInstanceState != null) { web.restoreState(savedInstanceState); cortina.visibility = View.GONE; return }
        web.loadUrl(URL)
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

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        // Se volvió a pedir el mismo personaje: esta pantalla ya lo tiene abierto y se trae al frente. Si la app lo tenía
        // conectado hasta ahora (lo acaba de soltar), la sesión de esta pantalla ya la cerró el servidor: se vuelve a entrar.
        setIntent(intent)
        if (intent?.getBooleanExtra(EXTRA_RECARGAR, false) == true && ::web.isInitialized) {
            cortina.visibility = View.VISIBLE
            web.loadUrl(URL)
        }
    }

    /** La app está conectada y este personaje no está a mano: es de la app. */
    private fun laAppLoTiene(): Boolean {
        if (!Registro.activo) return false
        val m = Preferencias.aMano(this)
        val r = ranura
        return if (r == null) m.principal.isBlank() else r !in m.acompanantes
    }

    private fun soltarRegistro() { synchronized(abiertas) { if (abiertas[ranura ?: -1]?.get() === this) abiertas.remove(ranura ?: -1) } }

    /**
     * El motor que dibuja la página dejó de existir (se cayó, o Android lo cerró porque al teléfono le faltaba memoria): esa WebView ya no
     * sirve. La pantalla se cierra diciéndolo; el personaje sigue a mano, como al salir sin volver (v1.348, [MotorDePaginas]: el motor es
     * el mismo de «Ver en vivo»).
     */
    private fun motorCaido(view: WebView) {
        soltarRegistro()
        MotorDePaginas.seCerro(this, view, "Jugar a mano (${nombre.ifBlank { "el personaje" }} sigue a mano)", MOTOR_CAIDO)
    }

    private fun salir(volver: Boolean) {
        // Primero se cierra el juego (su conexión), después la app reconecta al personaje (si la app ya se había parado,
        // la arranca: por eso se pide con esta pantalla todavía a la vista).
        soltarRegistro()
        try { web.loadUrl("about:blank"); web.destroy() } catch (e: Exception) { }
        if (volver) ServicioCaza.volverAlAutomatico(applicationContext, ranura)
        finish()
    }

    override fun onDestroy() {
        manejador.removeCallbacks(mostrarJuego)
        soltarRegistro()
        if (::web.isInitialized) try { web.destroy() } catch (e: Exception) { }
        super.onDestroy()
    }

    companion object {
        const val HOST = "play.roclassicidle.com.br"
        const val URL = "https://$HOST/"
        const val MOTOR_CAIDO = "La página del juego se cerró sola (al teléfono le faltó memoria, o falló). Tu personaje sigue a mano: vuelve a entrar desde «Estado»."
        private const val EXTRA_RANURA = "ranura"
        private const val EXTRA_NOMBRE = "nombre"
        private const val EXTRA_RECARGAR = "recargar"

        /** Las pantallas abiertas por cuenta (−1 = la principal), para cerrarlas cuando la app retoma a ese personaje. */
        private val abiertas = HashMap<Int, java.lang.ref.WeakReference<JuegoActivity>>()

        /** Hay alguna pantalla del juego abierta (juegas a mano): la app no se actualiza sola mientras tanto (v1.204). */
        fun hayAbiertas(): Boolean = synchronized(abiertas) { abiertas.values.any { it.get()?.isFinishing == false } }

        /** La app retoma la cuenta [ranura]: su pantalla del juego se cierra (el servidor ya desconectó esa sesión). */
        fun cerrar(ranura: Int?) {
            val a = synchronized(abiertas) { abiertas.remove(ranura ?: -1)?.get() } ?: return
            a.runOnUiThread {
                if (a.isFinishing) return@runOnUiThread
                try { a.web.loadUrl("about:blank") } catch (e: Exception) { }
                a.finish()
            }
        }

        /** Páginas del juego (el sitio y sus subdominios, no otro dominio que termine igual). */
        fun delJuego(host: String): Boolean = host == "roclassicidle.com.br" || host.endsWith(".roclassicidle.com.br")

        /**
         * Abre el juego para [nombre] ([ranura] null = la principal; sus credenciales las lee de lo guardado). Cada cuenta
         * tiene su propia tarea (documento): si ya está abierta, se trae al frente en vez de abrir otra. [recargar]: la app
         * lo tenía conectado hasta ahora, así que una pantalla que ya estuviera abierta vuelve a entrar.
         */
        fun abrir(c: Context, nombre: String, ranura: Int?, recargar: Boolean = false) {
            c.startActivity(Intent(c, JuegoActivity::class.java)
                .setData(Uri.parse("roidle-juego://cuenta/${ranura ?: -1}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT)
                .putExtra(EXTRA_NOMBRE, nombre).putExtra(EXTRA_RANURA, ranura ?: -1).putExtra(EXTRA_RECARGAR, recargar))
        }

        /**
         * El vigía que corre en la página del juego cada segundo, hasta 2 min: entra con la cuenta (como mucho 2 veces,
         * por si la contraseña no es), elige al personaje y avisa cuando está en el mapa.
         */
        fun vigia(usuario: String, contrasena: String, personaje: String): String = """
            (function(){
              if (window.__roidleVigia) return; window.__roidleVigia = 1;
              var U = ${JSONObject.quote(usuario)}, P = ${JSONObject.quote(contrasena)}, alvo = ${JSONObject.quote(personaje.lowercase())};
              var inicio = Date.now(), entradas = 0, fase = 0, ciclos = 0, espera = 0;
              function raices(){
                var out = [], pila = [document];
                while (pila.length) {
                  var r = pila.pop(); out.push(r);
                  try {
                    var t = r.querySelectorAll('*');
                    for (var i = 0; i < t.length; i++) {
                      if (t[i].shadowRoot) pila.push(t[i].shadowRoot);
                      if (t[i].tagName === 'IFRAME') { try { if (t[i].contentDocument) pila.push(t[i].contentDocument); } catch (e) {} }
                    }
                  } catch (e) {}
                }
                return out;
              }
              function buscar(sel){
                var rs = raices(), out = [];
                for (var i = 0; i < rs.length; i++) { try { var l = rs[i].querySelectorAll(sel); for (var j = 0; j < l.length; j++) out.push(l[j]); } catch (e) {} }
                return out;
              }
              function visible(e){ try { var r = e.getBoundingClientRect(); return r.width > 0 && r.height > 0; } catch (e) { return false; } }
              function primero(sel){ var l = buscar(sel); for (var i = 0; i < l.length; i++) if (visible(l[i])) return l[i]; return null; }
              function listo(){ clearInterval(reloj); try { window.RoIdleApp && RoIdleApp.enMapa(); } catch (e) {} }
              var reloj = setInterval(function(){
                if (Date.now() - inicio > 120000) { listo(); return; }
                if (primero('[id^="BasicInfo"]')) { listo(); return; }
                var cs = primero('#CharSelectV4,#CharSelectV3,#CharSelectV2,#CharSelect');
                if (cs) {
                  var cajas = cs.querySelectorAll('.char_canvas'), elegido = null, llenos = [];
                  for (var i = 0; i < cajas.length; i++) {
                    var n = cajas[i].querySelector('.name'), tx = n ? (n.textContent || '').trim() : '';
                    if (tx) { llenos.push(cajas[i]); if (alvo && tx.toLowerCase() === alvo) elegido = cajas[i]; }
                  }
                  if (!elegido && llenos.length === 1) elegido = llenos[0];
                  if (!elegido) return;
                  if (fase === 0) {
                    var cv = elegido.querySelector('canvas');
                    if (cv) { cv.dispatchEvent(new MouseEvent('mousedown', { bubbles: true })); try { cv.focus(); } catch (e) {} }
                    fase = 1; return;
                  }
                  if (fase === 1) { var b = cs.querySelector('.btn.ok'); if (b) b.click(); fase = 2; espera = Date.now() + 6000; return; }
                  if (fase === 2 && Date.now() > espera && ciclos < 2) { ciclos++; fase = 0; }
                  return;
                }
                var wl = primero('#WinLogin');
                if (wl && entradas < 2 && U && P) {
                  var u = wl.querySelector('input.user'), p = wl.querySelector('input.pass'), c = wl.querySelector('.connect');
                  if (u && p && c) {
                    u.value = U; p.value = P;
                    u.dispatchEvent(new Event('input', { bubbles: true })); p.dispatchEvent(new Event('input', { bubbles: true }));
                    c.click(); entradas++;
                  }
                }
              }, 1000);
            })();
        """.trimIndent()
    }
}
