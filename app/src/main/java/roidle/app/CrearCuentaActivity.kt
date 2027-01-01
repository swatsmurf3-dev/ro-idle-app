package roidle.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import org.json.JSONTokener
import roidle.nucleo.CuentaNueva

/**
 * La página oficial del juego para crear una cuenta (roclassicidle.com.br/es, su «Registrarme»), dentro de la app.
 *
 * v1.259: con una cuenta de «Crear cuenta» ([EXTRA_ID]) la app escribe sus datos en el formulario (el juego deja rellenarlo) y mira lo
 * que dice la página: un rechazo (lo guarda para mostrarlo en la app) o «Cuenta creada». La verificación de Cloudflare es de la página
 * y la pasa la persona, igual que el botón «Registrarme», que lo toca la persona: la app no toca ninguno de los dos. Cuando el juego la
 * acepta, la guarda como creada con lo que se mandó (por si cambiaste algo en la página) y vuelve; la app sigue con el personaje.
 * Sin cuenta (como en la v1.256) abre la página vacía.
 */
class CrearCuentaActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var estado: TextView
    private val manejador = Handler(Looper.getMainLooper())
    private var cuenta: CuentaNueva? = null
    private var cargadaEn = 0L
    private var terminada = false
    /** Evita consultas JS solapadas y detiene el sondeo cuando la pantalla no está visible. */
    private var mirandoActiva = false
    private var consultaPendiente = false
    private var avisoGuardado = ""
    /** Lo que había en el formulario: lo último que se vio y lo que había mientras se enviaba. */
    private var ultimo: JSONObject? = null
    private var enviado: JSONObject? = null

    private val mirar = object : Runnable {
        override fun run() {
            if (terminada || isFinishing) return
            if (mirandoActiva && !consultaPendiente) {
                consultaPendiente = true
                try {
                    web.evaluateJavascript(JS_ESTADO) { r ->
                        consultaPendiente = false
                        if (mirandoActiva && !terminada && !isFinishing) leerEstado(r)
                    }
                } catch (e: Exception) {
                    consultaPendiente = false
                }
            }
            if (mirandoActiva) manejador.postDelayed(this, 700)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getLongExtra(EXTRA_ID, 0L)
        cuenta = if (id == 0L) null else Credenciales.cuentasNuevas(this).firstOrNull { it.generada == id && it.creada == 0L }
        // La app escribe en la página la contraseña inventada (y, sin formulario, la muestra aquí arriba): sin capturas de pantalla ni
        // vista en las apps recientes mientras tanto (v1.267).
        if (cuenta != null) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        val dp = { v: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt() }
        val volver = TextView(this).apply {
            text = "‹  Volver a RO Idle"
            setTextColor(Color.rgb(0xE8, 0xBE, 0x6A)); textSize = 16f
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16f), 0, dp(16f), 0)
            setBackgroundColor(Color.rgb(0x07, 0x0B, 0x16))
            setOnClickListener { finish() }
        }
        val barra = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(0x07, 0x0B, 0x16))
            addView(volver, LinearLayout.LayoutParams(0, dp(52f), 1f))
            val diagnostico = TextView(this@CrearCuentaActivity).apply {
                text = "Diagnóstico"
                setTextColor(Color.rgb(0xE8, 0xBE, 0x6A))
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(dp(12f), 0, dp(16f), 0)
                setOnClickListener {
                    startActivity(Intent(this@CrearCuentaActivity, DiagnosticoNavegadorActivity::class.java))
                }
            }
            addView(diagnostico, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(52f)))
        }
        estado = TextView(this).apply {
            text = if (cuenta != null) "Abriendo la página del juego…" else "Cuando la crees, vuelve y escribe el usuario y la contraseña en la pantalla de inicio."
            setTextColor(Color.rgb(0xEC, 0xE6, 0xD6)); textSize = 14f
            setLineSpacing(0f, 1.25f)
            setPadding(dp(16f), dp(2f), dp(16f), dp(12f))
            setBackgroundColor(Color.rgb(0x07, 0x0B, 0x16))
        }
        web = WebView(this)
        configurarWebViewBase(web)
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(0x0A, 0x0F, 0x1E))
            addView(barra, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52f)))
            addView(estado, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        })
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            setSupportZoom(false)
            // Solo la página del juego, de internet: nada de los archivos del teléfono (v1.267; en Android 8 a 10 venía permitido).
            allowFileAccess = false
            allowContentAccess = false
        }
        // La verificación de Cloudflare vive en su propio marco: necesita sus cookies.
        CookieManager.getInstance().apply { setAcceptCookie(true); setAcceptThirdPartyCookies(web, true) }
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                val host = u.host.orEmpty()
                // Creada con pase de entrada: la página lleva al juego ya dentro (play…/#entrada=usuario.pase). No hace falta: la app
                // entra sola con el usuario y la contraseña.
                val delPase = usuarioDelPase(u)
                if (cuenta != null && request.isForMainFrame && delPase != null) {
                    creada(delPase)
                    return true
                }
                // La página del juego (y su verificación) se queda aquí; los enlaces de afuera (redes, correo) van al navegador.
                if (JuegoActivity.delJuego(host) || host == "challenges.cloudflare.com" || u.scheme == "about") return false
                return try { startActivity(Intent(Intent.ACTION_VIEW, u)); true } catch (e: Exception) { true }
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                // Por si el WebView no preguntó antes de ir al juego con el pase: se corta ahí mismo.
                val delPase = url?.let { usuarioDelPase(Uri.parse(it)) }
                if (cuenta != null && delPase != null && !terminada) {
                    view.stopLoading()
                    creada(delPase)
                }
            }

            override fun onPageFinished(view: WebView, url: String?) {
                cargadaEn = System.currentTimeMillis()
            }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame && !terminada)
                    mostrar("No se pudo abrir la página del juego (${error.description}). Revisa la conexión y vuelve a tocar «Crear la cuenta en el juego».")
            }

            // v1.348: sin atenderlo, Android cierra la app entera, con la caza ([MotorDePaginas]).
            override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                manejador.removeCallbacks(mirar)
                return MotorDePaginas.seCerro(this@CrearCuentaActivity, view, "Crear cuenta", MOTOR_CAIDO)
            }
        }
        if (savedInstanceState != null) web.restoreState(savedInstanceState) else web.loadUrl(if (cuenta != null) URL_ES else URL)
    }

    override fun onStart() {
        super.onStart()
        if (cuenta != null && !terminada) {
            mirandoActiva = true
            manejador.removeCallbacks(mirar)
            manejador.post(mirar)
        }
    }

    override fun onStop() {
        mirandoActiva = false
        manejador.removeCallbacks(mirar)
        super.onStop()
    }

    /** Lo que contó la página (ver [JS_ESTADO]). */
    private fun leerEstado(r: String?) {
        if (terminada) return
        val c = cuenta ?: return
        val o = try { (JSONTokener(r ?: return).nextValue() as? String)?.let { JSONObject(it) } } catch (e: Exception) { null } ?: return
        if (!o.optBoolean("form")) {
            if (cargadaEn > 0L && System.currentTimeMillis() - cargadaEn > 20_000L) mostrar(sinFormulario(c))
            return
        }
        if (!o.optBoolean("escrito")) {
            // Una vez por página (la marca queda en su formulario: si se recarga, se vuelve a escribir; si no, no pisa lo que cambies a
            // mano), y solo en la del juego (los datos no se escriben en otra, aunque tuviera un formulario igual).
            if (!JuegoActivity.delJuego(Uri.parse(web.url.orEmpty()).host.orEmpty())) return
            web.evaluateJavascript(jsRellenar(c), null)
            mostrar(ESCRITO)
            return
        }
        ultimo = o
        when {
            o.optBoolean("creada") -> creada(null)
            o.optBoolean("enviando") -> { enviado = o; mostrar("Enviando tus datos al juego…") }
            o.optString("tom") == "erro" && o.optString("recado").isNotBlank() -> {
                val recado = o.optString("recado").trim()
                mostrar("La página dice: «$recado» Corrígelo ahí mismo y vuelve a tocar «Registrarme».")
                if (recado != avisoGuardado) {
                    avisoGuardado = recado
                    cuenta = c.copy(aviso = recado).also { Credenciales.cambiarCuentaNueva(this, it) }
                }
            }
            o.optBoolean("humano") -> mostrar("Marca «Confirma que eres humano» y después toca «Registrarme».")
            else -> mostrar(ESCRITO)
        }
    }

    /** El juego la aceptó: se guarda con lo que se mandó (y el usuario que dijo el juego, si vino) y se vuelve a la app. */
    private fun creada(usuarioDelJuego: String?) {
        val c = cuenta ?: return
        if (terminada) return
        terminada = true
        manejador.removeCallbacks(mirar)
        val hecha = hecha(c, enviado ?: ultimo, usuarioDelJuego, System.currentTimeMillis())
        Credenciales.cambiarCuentaNueva(this, hecha)
        Registro.anotar("Crear cuenta: el juego aceptó la cuenta ${roidle.nucleo.Tapar.usuario(hecha.usuario)}.")
        mostrar("¡Cuenta creada! Vuelvo a la app para crear el personaje…")
        manejador.postDelayed({ if (!isFinishing) finish() }, 1200)
    }

    private fun mostrar(texto: String) { if (estado.text != texto) estado.text = texto }

    private fun sinFormulario(c: CuentaNueva) =
        "No encuentro el formulario de la página (puede que haya cambiado). Escribe estos datos a mano: nombre ${c.nombre} · teléfono ${c.telefono} · " +
            "correo ${c.correo} · usuario ${c.usuario} · contraseña ${c.contrasena}."

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    @Deprecated("Atrás vuelve en la página y, al principio, a la app")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else finish()
    }

    override fun onDestroy() {
        manejador.removeCallbacksAndMessages(null)
        try { web.destroy() } catch (e: Exception) { }
        super.onDestroy()
    }

    companion object {
        const val MOTOR_CAIDO = "La página del juego se cerró sola (al teléfono le faltó memoria, o falló). Vuelve a tocar «Crear la cuenta en el juego»."
        /** La página de registro del juego (la misma que abre el juego en «Criar conta»). */
        const val URL = "https://roclassicidle.com.br/#cadastro"
        /** La misma, en español (sus textos: «Registrarme», «Confirma que eres humano»). */
        const val URL_ES = "https://roclassicidle.com.br/es#cadastro"
        /** La cuenta de «Crear cuenta» (su «generada»). */
        const val EXTRA_ID = "cuenta_nueva"

        /**
         * [c] ya creada en el juego, con lo que había en el formulario al mandarla ([o], ver [JS_ESTADO]: puede que hayas cambiado algo
         * en la página) y el usuario que dijo el juego ([usuarioDelJuego], del pase de entrada), si vino.
         */
        /**
         * El usuario del pase de entrada con que la página lleva al juego al crear la cuenta (`play…/#entrada=usuario.pase`, de main.js),
         * o null si [u] no es eso.
         */
        internal fun usuarioDelPase(u: Uri): String? {
            if (u.host != "play.roclassicidle.com.br") return null
            val f = u.fragment.orEmpty()
            if (!f.startsWith("entrada=")) return null
            return f.removePrefix("entrada=").substringBefore('.').takeIf { it.isNotBlank() }
        }

        internal fun hecha(c: CuentaNueva, o: JSONObject?, usuarioDelJuego: String?, ahora: Long): CuentaNueva {
            fun campo(clave: String, antes: String) = o?.optString(clave)?.trim()?.takeIf { it.isNotEmpty() } ?: antes
            val sexo = o?.optString("sexo").orEmpty()
            return c.copy(
                nombre = campo("nome", c.nombre),
                telefono = campo("telefone", c.telefono),
                correo = campo("email", c.correo),
                usuario = usuarioDelJuego?.trim()?.takeIf { it.isNotEmpty() } ?: campo("usuario", c.usuario),
                contrasena = o?.optString("senha")?.takeIf { it.isNotEmpty() } ?: c.contrasena,
                femenino = if (sexo.isBlank()) c.femenino else sexo == "0",
                creada = ahora,
                aviso = "",
            )
        }

        private const val ESCRITO = "Ya escribí tus datos. Toca «Registrarme» abajo; si aparece «Confirma que eres humano», márcalo primero. " +
            "Lo demás lo hace la app."

        /**
         * Lo que la app mira de la página (su formulario `#pre-form`, de main.js): si está, si la app ya lo escribió (su marca), si el
         * juego ya dijo «Cuenta creada» (la etapa 2, sin ser la de «Ya tengo cuenta»), su recado (un rechazo: `data-tom="erro"`), si
         * se está enviando, si Cloudflare pide el clic (su casilla se ve) y lo que hay escrito.
         */
        internal const val JS_ESTADO = """(function(){
  var d=document,f=d.getElementById('pre-form');
  if(!f)return JSON.stringify({form:false});
  var e2=d.getElementById('pre-etapa-discord'),r=d.getElementById('pre-recado'),b=d.getElementById('pre-enviar'),ts=d.getElementById('pre-turnstile');
  function v(id){var x=d.getElementById(id);return x?x.value:'';}
  var s=f.querySelector('input[name=sexo]:checked');
  return JSON.stringify({form:true,escrito:f.getAttribute('data-roidle')==='1',
    creada:!!(e2&&!e2.hidden&&!e2.classList.contains('is-ja-tenho')),
    recado:(r&&!r.hidden)?(r.textContent||''):'',tom:r?(r.getAttribute('data-tom')||''):'',
    enviando:!!(b&&(b.disabled||b.classList.contains('is-loading'))),
    humano:!!(ts&&ts.offsetHeight>20),
    nome:v('pre-nome'),telefone:v('pre-telefone'),email:v('pre-email'),usuario:v('pre-usuario'),senha:v('pre-senha'),sexo:s?s.value:''});
})()"""

        /**
         * Escribe [c] en el formulario como si se tecleara (con sus eventos), lo marca como escrito, abre la ventana de registro si
         * estuviera cerrada y deja el botón a la vista. No toca la verificación ni el botón.
         */
        internal fun jsRellenar(c: CuentaNueva): String {
            val datos = JSONObject().put("nome", c.nombre).put("telefone", c.telefono).put("email", c.correo).put("usuario", c.usuario)
                .put("senha", c.contrasena).put("sexo", if (c.femenino) "0" else "1")
            return """(function(c){
  var d=document,f=d.getElementById('pre-form');if(!f)return 'sin-form';
  f.setAttribute('data-roidle','1');
  var m=d.getElementById('pre-modal');
  if(m&&(m.hidden||!m.classList.contains('is-open'))){var a=d.querySelector('[data-abrir-pre]');if(a)a.click();}
  var set=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;
  function poner(id,val){var x=d.getElementById(id);if(!x)return;set.call(x,val);x.dispatchEvent(new Event('input',{bubbles:true}));x.dispatchEvent(new Event('change',{bubbles:true}));}
  poner('pre-nome',c.nome);poner('pre-telefone',c.telefone);poner('pre-email',c.email);poner('pre-usuario',c.usuario);poner('pre-senha',c.senha);
  var s=f.querySelector('input[name=sexo][value="'+c.sexo+'"]');if(s){s.checked=true;s.dispatchEvent(new Event('change',{bubbles:true}));}
  if(d.activeElement&&d.activeElement.blur)d.activeElement.blur();
  var b=d.getElementById('pre-enviar');if(b&&b.scrollIntoView)b.scrollIntoView({block:'center'});
  return 'ok';
})(""" + datos.toString() + ")"
        }
    }
}
