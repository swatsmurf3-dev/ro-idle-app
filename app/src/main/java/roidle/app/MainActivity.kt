package roidle.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import roidle.nucleo.Cuenta

/**
 * Versión 1: solo lectura. Entra al juego, se queda conectada y muestra lo que manda el servidor
 * (personaje, config del bot, catálogo de mapas) para aprender su formato antes de cambiar nada.
 */
class MainActivity : Activity() {
    private lateinit var usuario: EditText
    private lateinit var contrasena: EditText
    private lateinit var personaje: EditText
    private lateinit var boton: Button
    private lateinit var estado: TextView
    private lateinit var datos: TextView
    private lateinit var bitacora: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BuildConfigLite.version = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        } catch (e: Exception) {
            "?"
        }
        setContentView(armarPantalla())
        val c = Credenciales.leer(this)
        usuario.setText(c.usuario)
        contrasena.setText(c.contrasena)
        personaje.setText(c.personaje)
    }

    override fun onResume() {
        super.onResume()
        Registro.escuchar { pintar() }
        pintar()
    }

    override fun onPause() {
        Registro.escuchar(null)
        super.onPause()
    }

    private fun alTocarBoton() {
        if (Registro.activo) {
            startService(Intent(this, ServicioCaza::class.java).setAction(ServicioCaza.ACCION_DETENER))
            return
        }
        val cuenta = Cuenta(usuario.text.toString().trim(), contrasena.text.toString(), personaje.text.toString().trim())
        if (cuenta.usuario.isEmpty() || cuenta.contrasena.isEmpty()) {
            Toast.makeText(this, "Escribe el usuario y la contraseña del juego.", Toast.LENGTH_LONG).show()
            return
        }
        Credenciales.guardar(this, cuenta)
        pedirPermisos()
        startForegroundService(Intent(this, ServicioCaza::class.java))
        Registro.activo = true
        pintar()
    }

    /** Notificaciones (Android 13+) y que el ahorro de batería no corte la red con la pantalla apagada. */
    @SuppressLint("BatteryLife")
    private fun pedirPermisos() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        val energia = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!energia.isIgnoringBatteryOptimizations(packageName)) {
            try {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            } catch (e: Exception) {
                Registro.anotar("No pude pedir que la app quede fuera del ahorro de batería (${e.javaClass.simpleName}). Hazlo a mano en Ajustes › Batería.")
            }
        }
    }

    private fun copiarTodo() {
        val portapapeles = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        portapapeles.setPrimaryClip(ClipData.newPlainText("RO Idle", Registro.todo()))
        Toast.makeText(this, "Copiado. Pégalo en el chat.", Toast.LENGTH_SHORT).show()
    }

    private fun pintar() {
        val activo = Registro.activo
        boton.text = if (activo) "Detener" else "Conectar"
        usuario.isEnabled = !activo
        contrasena.isEnabled = !activo
        personaje.isEnabled = !activo
        estado.text = buildString {
            append(Registro.paso.texto)
            if (Registro.abates > 0) append(" · ${Registro.abates} abates (último monstruo ${Registro.ultimoMonstruo})")
            if (Registro.ficha.isNotEmpty()) append("\n").append(Registro.ficha)
            val p = Registro.parametrosTexto()
            if (p.isNotEmpty()) append("\n").append(p)
            if (!activo && Registro.motivoDeParada.isNotEmpty()) append("\nDetenida: ").append(Registro.motivoDeParada)
        }
        val j = Registro.jsonsTexto(maxPorTipo = 3000)
        datos.text = j
        datos.visibility = if (j.isEmpty()) View.GONE else View.VISIBLE
        bitacora.text = Registro.bitacora(ultimas = 150).ifEmpty { "Aún no hay nada en la bitácora." }
    }

    // ── Pantalla ─────────────────────────────────────────────────────────────────────────────────

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun armarPantalla(): View {
        val columna = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }

        columna.addView(TextView(this).apply {
            text = "RO Idle · versión 1 (solo lectura)"
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
        })
        columna.addView(TextView(this).apply {
            text = "Entra al juego y se queda conectada con la pantalla apagada. No cambia nada del bot: solo lee."
            textSize = 14f
            setPadding(0, dp(4), 0, dp(12))
        })

        usuario = campo("Usuario del juego", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
        contrasena = campo("Contraseña", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        personaje = campo("Personaje: nombre o ranura (vacío = el primero)", InputType.TYPE_CLASS_TEXT)
        columna.addView(usuario)
        columna.addView(contrasena)
        columna.addView(personaje)

        boton = Button(this).apply {
            minHeight = dp(56)
            textSize = 18f
            setOnClickListener { alTocarBoton() }
        }
        columna.addView(boton, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })

        estado = TextView(this).apply {
            textSize = 16f
            setPadding(0, dp(16), 0, dp(8))
        }
        columna.addView(estado)

        columna.addView(Button(this).apply {
            text = "Copiar todo (para mandarlo)"
            minHeight = dp(48)
            setOnClickListener { copiarTodo() }
        })

        datos = mono(12f).apply { setPadding(0, dp(12), 0, dp(12)) }
        columna.addView(datos)

        columna.addView(TextView(this).apply {
            text = "Bitácora"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(12), 0, dp(4))
        })
        bitacora = mono(12f)
        columna.addView(bitacora)

        return ScrollView(this).apply {
            isFillViewport = true
            addView(columna)
        }
    }

    private fun campo(pista: String, tipo: Int) = EditText(this).apply {
        hint = pista
        inputType = tipo
        setSingleLine(true)
        minHeight = dp(48)
    }

    private fun mono(tamano: Float) = TextView(this).apply {
        typeface = Typeface.MONOSPACE
        textSize = tamano
        setTextIsSelectable(true)
    }
}
