package roidle.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Diagnóstico visible y manual de lo que Android expone de Chrome al servicio de accesibilidad. */
class InspeccionChromeActivity : Activity() {
    private lateinit var estado: TextView
    private lateinit var contenido: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 28, 32, 24)
        }
        raiz.addView(TextView(this).apply {
            text = "INSPECCIÓN DEL JUEGO EN CHROME"
            textSize = 19f
        })
        estado = TextView(this).apply { textSize = 14f; setPadding(0, 18, 0, 14) }
        raiz.addView(estado)
        raiz.addView(Button(this).apply {
            text = "Activar servicio de accesibilidad"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        raiz.addView(Button(this).apply {
            text = "Actualizar lectura de Chrome"
            setOnClickListener { actualizar() }
        })
        raiz.addView(TextView(this).apply {
            text = "CONTROLES Y TEXTOS QUE ANDROID PUEDE LEER"
            textSize = 12f
            setPadding(0, 18, 0, 8)
        })
        contenido = TextView(this).apply {
            textSize = 14f
            setTextIsSelectable(true)
            setPadding(12, 12, 12, 12)
        }
        val scroll = ScrollView(this).apply { addView(contenido) }
        raiz.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        raiz.addView(Button(this).apply {
            text = "Volver"
            setOnClickListener { finish() }
        })
        setContentView(raiz)
        actualizar()
    }

    override fun onResume() {
        super.onResume()
        if (::estado.isInitialized) actualizar()
    }

    private fun actualizar() {
        val textos = ServicioAccesibilidadJuego.inspeccionarChrome()
        when {
            textos == null -> {
                estado.text = "El servicio no está conectado. Actívalo en los ajustes de accesibilidad y vuelve aquí."
                contenido.text = "Todavía no hay lectura."
            }
            textos.isEmpty() -> {
                estado.text = "Servicio conectado, pero Chrome no está al frente o no expone texto accesible."
                contenido.text = "Abre el juego en Chrome y vuelve a actualizar."
            }
            else -> {
                estado.text = "Lectura disponible: ${textos.size} textos. Aún no se ha ejecutado ninguna acción."
                contenido.text = textos.joinToString("\n\n") { "• $it" }
            }
        }
    }
}
