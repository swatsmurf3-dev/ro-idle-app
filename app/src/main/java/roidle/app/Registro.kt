package roidle.app

import android.os.Handler
import android.os.Looper
import roidle.nucleo.Evento
import roidle.nucleo.Paso
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * Lo que la pantalla muestra. El servicio lo escribe desde su hilo; la pantalla lo lee en el hilo
 * principal cuando se le avisa. Vive mientras viva el proceso.
 */
object Registro {
    private const val MAX_LINEAS = 400

    @Volatile var activo = false
    @Volatile var paso: Paso = Paso.DETENIDO
    @Volatile var ficha: String = ""
    @Volatile var abates = 0
    @Volatile var ultimoMonstruo: Long = 0
    @Volatile var motivoDeParada: String = ""

    private val parametros = LinkedHashMap<String, Long>()
    private val jsons = LinkedHashMap<String, String>()
    private val lineas = ArrayDeque<String>()
    private val hora = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val principal = Handler(Looper.getMainLooper())
    private var oyente: (() -> Unit)? = null
    private var avisoPendiente = false

    fun escuchar(o: (() -> Unit)?) {
        oyente = o
    }

    @Synchronized
    fun anotar(texto: String) {
        lineas.addLast(hora.format(Date()) + "  " + texto)
        while (lineas.size > MAX_LINEAS) lineas.removeFirst()
        avisar()
    }

    @Synchronized
    fun aplicar(e: Evento) {
        when (e) {
            is Evento.Linea -> {
                anotar(e.texto)
                return
            }
            is Evento.CambioDePaso -> {
                paso = e.paso
                anotar("Paso: ${e.paso.texto}")
                return
            }
            is Evento.Ficha -> with(e.personaje) {
                ficha = "$nombre · nivel $nivelBase/$nivelClase · clase $clase · ${e.mapa}\n" +
                    "STR $str · AGI $agi · VIT $vit · INT $int · DEX $dex · LUK $luk · $zeny z"
            }
            is Evento.Parametro -> parametros[e.nombre] = e.valor
            is Evento.Abate -> {
                abates = e.total
                ultimoMonstruo = e.mobId
            }
            is Evento.Json -> {
                jsons[e.tipo] = e.texto
                anotar("${e.tipo}: guardado (${e.texto.length} caracteres)")
                return
            }
            is Evento.Detenida -> {
                motivoDeParada = e.motivo
                anotar("Detenida: ${e.motivo}")
                return
            }
        }
        avisar()
    }

    @Synchronized
    fun nuevaSesion() {
        parametros.clear()
        abates = 0
        ultimoMonstruo = 0
        motivoDeParada = ""
    }

    @Synchronized
    fun parametrosTexto(): String = parametros.entries.joinToString(" · ") { "${it.key} ${it.value}" }

    @Synchronized
    fun jsonsTexto(maxPorTipo: Int): String = jsons.entries.joinToString("\n\n") { (tipo, texto) ->
        val corto = if (texto.length > maxPorTipo) texto.take(maxPorTipo) + "… (${texto.length} caracteres; completo en «Copiar todo»)" else texto
        "── $tipo ──\n$corto"
    }

    @Synchronized
    fun bitacora(ultimas: Int): String = lineas.toList().takeLast(ultimas).joinToString("\n")

    /** Todo, para pegarlo en el chat cuando algo falla. */
    @Synchronized
    fun todo(): String = buildString {
        appendLine("RO Idle · versión ${BuildConfigLite.version}")
        appendLine("Paso: ${paso.texto}")
        if (ficha.isNotEmpty()) appendLine(ficha)
        appendLine("Abates: $abates · último monstruo: $ultimoMonstruo")
        appendLine(parametrosTexto())
        if (motivoDeParada.isNotEmpty()) appendLine("Detenida: $motivoDeParada")
        appendLine()
        appendLine("── Bitácora ──")
        lineas.forEach { appendLine(it) }
        jsons.forEach { (tipo, texto) ->
            appendLine()
            appendLine("── $tipo ──")
            appendLine(texto)
        }
    }

    /** Junta los avisos: la pantalla se repinta como mucho cada 300 ms. */
    private fun avisar() {
        if (avisoPendiente) return
        avisoPendiente = true
        principal.postDelayed({
            avisoPendiente = false
            oyente?.invoke()
        }, 300)
    }
}

/** La versión que se muestra, sin depender de BuildConfig (que AGP 8 ya no genera solo). */
object BuildConfigLite {
    var version: String = "?"
}
