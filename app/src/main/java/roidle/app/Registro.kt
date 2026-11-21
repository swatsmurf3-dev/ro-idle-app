package roidle.app

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import roidle.nucleo.Catalogo
import roidle.nucleo.DatosDelJuego
import roidle.nucleo.EstadoBot
import roidle.nucleo.Evento
import roidle.nucleo.MonstruoDelBot
import roidle.nucleo.Paso
import roidle.nucleo.PocionDelBot
import roidle.nucleo.SkillDelBot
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
    @Volatile var motivoDeParada: String = ""
    @Volatile var mapaActual: String = ""

    // Bot
    @Volatile var bot: EstadoBot? = null
    @Volatile var config: JSONObject? = null
    /** La primera config que se vio en esta instalación de la app: para «volver a la de antes». */
    @Volatile var configOriginal: JSONObject? = null
    @Volatile var pociones: List<PocionDelBot> = emptyList()
    @Volatile var skills: List<SkillDelBot> = emptyList()
    @Volatile var monstruos: List<MonstruoDelBot> = emptyList()
    @Volatile var abatesSesion: Int? = null
    @Volatile var catalogo: Catalogo? = null
    @Volatile var misiones: roidle.nucleo.ListaDeMisiones? = null
    @Volatile var atributos: roidle.nucleo.Atributos? = null
    @Volatile var puntosAtributo = 0
    @Volatile var puntosHabilidad = 0
    /** Id de clase del personaje (0 = Aprendiz…), de la lista de personajes. */
    @Volatile var clase: Int? = null
    /** El objeto que se está buscando (Cazar o misión): avisa cuando cae. */
    @Volatile var objetoBuscado: Int? = null
    /** Lo que lleva el personaje (puesto y en la mochila), según el servidor. */
    @Volatile var mochila: List<roidle.nucleo.EnMochila> = emptyList()
    val botin = roidle.nucleo.Botin()
    @Volatile var misionesCrudo: String = ""
    @Volatile var misionesNuevasCrudo: String = ""
    /** Sube cada vez que llega una config nueva: la pestaña Bot se rearma solo entonces. */
    @Volatile var versionConfig = 0

    // Sesión
    @Volatile var conectadoDesde = 0L
    private val parametros = LinkedHashMap<String, Long>()
    private var nivelInicial: Long? = null
    private var zenyInicial: Long? = null

    val datos: DatosDelJuego by lazy { DatosDelJuego.delRecurso() }

    private val lineas = ArrayDeque<String>()
    private val hora = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val principal = Handler(Looper.getMainLooper())
    private var oyente: (() -> Unit)? = null
    private var avisoPendiente = false

    fun escuchar(o: (() -> Unit)?) { oyente = o }

    @Synchronized
    fun anotar(texto: String) {
        lineas.addLast(hora.format(Date()) + "  " + texto)
        while (lineas.size > MAX_LINEAS) lineas.removeFirst()
        avisar()
    }

    @Synchronized
    fun aplicar(e: Evento) {
        when (e) {
            is Evento.Linea -> { anotar(e.texto); return }
            is Evento.CambioDePaso -> {
                paso = e.paso
                if (e.paso == Paso.CAZANDO && conectadoDesde == 0L) conectadoDesde = System.currentTimeMillis()
                anotar("Paso: ${e.paso.texto}")
                return
            }
            is Evento.Ficha -> with(e.personaje) {
                this@Registro.clase = clase
                ficha = "$nombre · nivel $nivelBase/$nivelClase\nSTR $str · AGI $agi · VIT $vit · INT $int · DEX $dex · LUK $luk"
            }
            is Evento.Parametro -> {
                parametros[e.nombre] = e.valor
                if (e.nombre == "Nivel base" && nivelInicial == null) nivelInicial = e.valor
                if (e.nombre == "Zeny" && zenyInicial == null) zenyInicial = e.valor
            }
            is Evento.Abate -> Unit
            is Evento.Json -> { anotar("${e.tipo}: ${e.texto.length} caracteres"); return }
            is Evento.Detenida -> { motivoDeParada = e.motivo; anotar("Detenida: ${e.motivo}"); return }
            is Evento.MapaActual -> mapaActual = e.mapa
            is Evento.CatalogoListo -> catalogo = e.catalogo
            is Evento.Recogido -> botin.agregar(e.itemId, e.cantidad)
            is Evento.Mochila -> mochila = e.objetos
            is Evento.Puntos -> { atributos = e.atributos; puntosAtributo = e.puntosAtributo; puntosHabilidad = e.puntosHabilidad }
            is Evento.Misiones -> {
                if (e.nuevas) misionesNuevasCrudo = e.texto
                else roidle.nucleo.LectorDeMisiones.leer(e.texto)?.let { misiones = it; misionesCrudo = e.texto }
                    ?: run { if (misionesCrudo.isEmpty()) misionesCrudo = e.texto }
            }
            is Evento.Bot -> {
                val b = e.estado
                bot = if (b.tipo == "status") (bot?.let { it.copy(ligado = b.ligado ?: it.ligado, estado = b.estado, objetivo = b.objetivo, situacion = b.situacion ?: it.situacion, mapaNombre = b.mapaNombre ?: it.mapaNombre) } ?: b) else b
                b.config?.let {
                    config = it
                    if (configOriginal == null) configOriginal = it
                    versionConfig++
                }
                b.pociones?.let { pociones = it }
                b.skills?.let { skills = it }
                b.monstruos?.let { monstruos = it }
                b.abatesSesion?.let { abatesSesion = it }
            }
        }
        avisar()
    }

    @Synchronized
    fun nuevaSesion() {
        parametros.clear()
        nivelInicial = null; zenyInicial = null
        conectadoDesde = 0; abatesSesion = null
        motivoDeParada = ""; bot = null; mapaActual = ""
        botin.vaciar()
        mochila = emptyList()
    }

    @Synchronized fun parametro(n: String): Long? = parametros[n]

    @Synchronized
    fun resumenSesion(): String {
        val partes = ArrayList<String>()
        if (conectadoDesde > 0) {
            val min = (System.currentTimeMillis() - conectadoDesde) / 60000
            partes += if (min < 60) "$min min conectada" else "${min / 60} h ${min % 60} min conectada"
        }
        val n = parametros["Nivel base"]
        if (n != null) partes += "Nivel $n" + (nivelInicial?.let { if (n > it) " (+${n - it})" else "" } ?: "")
        parametros["Nivel de clase"]?.let { partes += "Nv clase $it" }
        if (puntosAtributo > 0 || puntosHabilidad > 0) partes += "libres: $puntosAtributo atrib. · $puntosHabilidad hab."
        abatesSesion?.let { partes += "$it abates" }
        val z = parametros["Zeny"]
        if (z != null) partes += "%,d z".format(z) + (zenyInicial?.let { if (z != it) " (%+,d)".format(z - it) else "" } ?: "")
        val hp = parametros["HP"]; val hpm = parametros["HP máximo"]
        if (hp != null && hpm != null) partes += "HP $hp/$hpm"
        val p = parametros["Peso"]; val pm = parametros["Peso máximo"]
        if (p != null && pm != null && pm > 0) partes += "peso ${p * 100 / pm}%"
        return partes.joinToString(" · ")
    }

    /** «23 objetos · ≈ 1,250 z (Jellopy ×15, …)» */
    @Synchronized
    fun resumenBotin(max: Int): String {
        val l = botin.lineas(datos)
        return "${botin.objetos} objetos · ≈ %,d z al NPC".format(botin.zeny(datos)) +
            if (l.isEmpty()) "" else " (" + l.take(max).joinToString(", ") { "${it.nombre} ×${it.cantidad}" } + (if (l.size > max) ", …" else "") + ")"
    }

    @Synchronized fun lineasBotin(): List<roidle.nucleo.Botin.Linea> = botin.lineas(datos)

    @Synchronized fun bitacora(ultimas: Int): String = lineas.toList().takeLast(ultimas).joinToString("\n")

    /** Para pegar en el chat: corto (sin el catálogo ni los avisos repetidos del bot). */
    @Synchronized
    fun todo(): String = buildString {
        appendLine("RO Idle · versión ${BuildConfigLite.version}")
        appendLine("Paso: ${paso.texto} · ${bot?.frase() ?: "bot sin datos"} · mapa $mapaActual")
        if (ficha.isNotEmpty()) appendLine(ficha)
        appendLine(resumenSesion())
        if (motivoDeParada.isNotEmpty()) appendLine("Detenida: $motivoDeParada")
        catalogo?.let { appendLine("Catálogo: ${it.mapas.size} mapas") }
        if (!botin.vacio) appendLine("Botín: " + resumenBotin(8))
        appendLine()
        appendLine("── Bitácora ──")
        lineas.toList().takeLast(150).forEach { appendLine(it) }
        config?.let { appendLine(); appendLine("── Config del bot ──"); appendLine(it.toString()) }
        if (misionesCrudo.isNotEmpty()) { appendLine(); appendLine("── Misiones (lo que manda el servidor) ──"); appendLine(misionesCrudo.take(6000)) }
        if (misionesNuevasCrudo.isNotEmpty()) { appendLine(); appendLine("── Misiones v2 ──"); appendLine(misionesNuevasCrudo.take(3000)) }
    }

    private fun avisar() {
        if (avisoPendiente) return
        avisoPendiente = true
        principal.postDelayed({ avisoPendiente = false; oyente?.invoke() }, 400)
    }
}

/** La versión que se muestra, sin depender de BuildConfig (que AGP 8 ya no genera solo). */
object BuildConfigLite {
    var version: String = "?"
}
