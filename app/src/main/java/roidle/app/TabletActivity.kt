package roidle.app

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import roidle.nucleo.ChromeDeLaTablet
import roidle.nucleo.MiradaDeTablet
import roidle.nucleo.TablaDeTamanos
import kotlin.concurrent.thread

/**
 * «RO Tablet»: el juego se juega en el Chrome de la tablet y aquí se lee lo que manda el servidor, sin iniciar sesión.
 * Solo lectura. La conexión vive mientras esta pantalla exista.
 */
class TabletActivity : Activity() {
    private lateinit var estado: TextView
    private val campos = HashMap<String, EditText>()
    private var adb: AdbDeTablet? = null
    /** Cada «Conectar» es un turno nuevo: el hilo de uno viejo se calla. */
    @Volatile private var turno = 0
    @Volatile private var flujo: AutoCloseable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val prefs = getSharedPreferences("tablet", MODE_PRIVATE)
        val margen = (16 * resources.displayMetrics.density).toInt()
        val columna = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(margen, margen, margen, margen)
            fitsSystemWindows = true
        }
        fun texto(t: String) = TextView(this).apply { text = t; textSize = 15f; columna.addView(this) }
        fun campo(clave: String, pista: String, tipo: Int) = EditText(this).apply {
            hint = pista; inputType = tipo; setText(prefs.getString(clave, ""))
            campos[clave] = this; columna.addView(this)
        }
        fun boton(t: String, al: () -> Unit) = Button(this).apply { text = t; setOnClickListener { al() }; columna.addView(this) }

        texto("En la tablet: Opciones de desarrollador › Depuración inalámbrica. No conectes esta misma cuenta desde el celular: sacarías a la tablet.")
        campo("ip", "IP de la tablet (ej. 192.168.1.20)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        texto("\nSolo la primera vez: «Vincular dispositivo con código»")
        campo("puertoPar", "Puerto de vinculación", InputType.TYPE_CLASS_NUMBER)
        campo("codigo", "Código de 6 dígitos", InputType.TYPE_CLASS_NUMBER)
        boton("Emparejar") { emparejar() }
        texto("\nPuerto de la pantalla principal de Depuración inalámbrica (es otro):")
        campo("puerto", "Puerto de conexión", InputType.TYPE_CLASS_NUMBER)
        boton("Conectar") { conectar() }
        estado = texto("")
        estado.setTextIsSelectable(true)
        setContentView(ScrollView(this).apply { addView(columna) })
    }

    private fun valor(clave: String) = campos.getValue(clave).text.toString().trim()

    private fun guardar() = getSharedPreferences("tablet", MODE_PRIVATE).edit()
        .putString("ip", valor("ip")).putString("puerto", valor("puerto")).apply()

    private fun decir(t: String, de: Int = turno) = runOnUiThread { if (de == turno && !isDestroyed) estado.text = t }

    @Synchronized private fun adb(): AdbDeTablet = adb ?: AdbDeTablet(applicationContext).also { adb = it }

    private fun emparejar() {
        val ip = valor("ip"); val puerto = valor("puertoPar").toIntOrNull(); val codigo = valor("codigo")
        if (ip.isEmpty() || puerto == null || codigo.isEmpty()) return decirYa("Faltan la IP, el puerto de vinculación o el código.")
        guardar()
        decirYa("Emparejando…")
        val de = turno
        thread {
            try {
                decir(if (adb().pair(ip, puerto, codigo)) "Emparejado. Ahora pon el puerto de conexión y toca «Conectar»." else "La tablet no aceptó el código.", de)
            } catch (e: Throwable) {
                decir("No se pudo emparejar: ${e.message ?: e.javaClass.simpleName}", de)
            }
        }
    }

    private fun decirYa(t: String) { estado.text = t }

    private fun cortar() {
        turno++
        val viejo = flujo
        flujo = null
        val a = adb
        thread { try { viejo?.close() } catch (e: Exception) { }; try { a?.disconnect() } catch (e: Exception) { } }
    }

    private fun conectar() {
        val ip = valor("ip"); val puerto = valor("puerto").toIntOrNull()
        if (ip.isEmpty() || puerto == null) return decirYa("Faltan la IP o el puerto de conexión.")
        guardar()
        cortar()
        val de = turno
        decirYa("Conectando…")
        thread {
            try {
                val a = adb()
                // Espera a que termine de cerrarse la anterior antes de abrir otra.
                synchronized(a) {
                    if (a.isConnected) a.disconnect()
                    if (!a.connect(ip, puerto)) throw IllegalStateException("la tablet no respondió")
                }
                val pestanas = a.openStream(ChromeDeLaTablet.SOCKET).use {
                    ChromeDeLaTablet.pestanas(it.openInputStream(), it.openOutputStream())
                }
                val juego = pestanas.firstOrNull(ChromeDeLaTablet::esDelJuego)
                    ?: return@thread decir("Conectado, pero no veo el juego en las pestañas de Chrome. Ábrelo en la tablet y toca «Conectar» otra vez.", de)
                a.openStream(ChromeDeLaTablet.SOCKET).use { s ->
                    if (de != turno) return@thread
                    flujo = s
                    val canal = ChromeDeLaTablet.Canal(s.openInputStream(), s.openOutputStream())
                    canal.abrir(juego.ruta)
                    canal.pedir("Network.enable")
                    val mirada = MiradaDeTablet(TablaDeTamanos.delRecurso())
                    var dicho = ""
                    var pintadoEn = 0L
                    decir(mirada.resumen(), de)
                    while (de == turno) {
                        mirada.evento(canal.leer() ?: break)
                        val ahora = System.currentTimeMillis()
                        if (ahora - pintadoEn < 300) continue
                        pintadoEn = ahora
                        val r = mirada.resumen()
                        if (r != dicho) { dicho = r; decir(r, de) }
                    }
                    decir("Chrome cerró la conexión con la pestaña. Toca «Conectar» otra vez.", de)
                }
            } catch (e: Throwable) {
                decir("No se pudo leer la tablet: ${e.message ?: e.javaClass.simpleName}\nRevisa el puerto (cambia al reactivar la depuración), el Wi-Fi y que Chrome esté abierto.", de)
            }
        }
    }

    override fun onDestroy() {
        cortar()
        super.onDestroy()
    }
}
