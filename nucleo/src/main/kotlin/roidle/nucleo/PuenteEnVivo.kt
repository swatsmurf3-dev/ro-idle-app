package roidle.nucleo

import java.util.Base64

/**
 * «Ver en vivo» (v1.348): lo que va dentro de la página del juego.
 *
 * El guion (`ver-en-vivo.js`) corre en la página antes que cualquier script suyo: cambia su WebSocket por uno de mentira que habla con
 * la app por mensajes de texto (ver [PuenteEnVivo]) y deja guardado con qué entrar ([EnVivo.paraLaPagina]).
 */
object PaginaEnVivo {
    /** Dónde vive el juego: el guion y el puente solo existen en páginas de este origen. */
    const val ORIGEN = "https://play.roclassicidle.com.br"
    /** El nombre del objeto de la app dentro de la página. */
    const val OBJETO = "RoIdleEspejo"
    private const val HUECO = "/*RETOMADA*/null/*FIN*/"

    private val texto: String by lazy {
        PaginaEnVivo::class.java.getResourceAsStream("/roidle/nucleo/ver-en-vivo.js")?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: error("No viene ver-en-vivo.js dentro de la app")
    }

    /** El guion para la página, con [arranque] (un objeto JSON) como lo que su cliente encuentra guardado para entrar. */
    fun guion(arranque: String): String {
        // Tiene que ser un objeto JSON y nada más: va tal cual dentro del guion.
        val json = org.json.JSONObject(arranque).toString().replace("\u2028", "\\u2028").replace("\u2029", "\\u2029").replace("</", "<\\/")
        check(HUECO in texto) { "ver-en-vivo.js no trae el hueco del arranque" }
        return texto.replace(HUECO, json)
    }
}

/**
 * El puente entre la página del juego y el espejo de la conexión.
 *
 * La página abre, usa y cierra sus «WebSocket» con mensajes de texto («o|id|url», «s|id|base64», «c|id»); aquí cada uno es un canal
 * del espejo ([Espejo.delCanal], [Espejo.canalCerrado]) y lo que el espejo entrega vuelve a la página («o|id», «d|id|base64»). Nada de
 * lo que la página manda sale de la app: el espejo no tiene cómo mandar al servidor.
 *
 * El juego puede correr en la página o en un marco suyo, y cada marco tiene su propio objeto para hablar con la app: lo de un canal
 * vuelve por el marco que lo abrió (o por el que insistió, si por el primero no le llegó la respuesta).
 *
 * Dos hilos: lo de la página llega en el de la pantalla ([deLaPagina], [cargaNueva]) y lo del espejo en el de las sesiones (lo que es
 * [EnVivo.Pantalla]); lo de la página para el espejo se pasa al hilo de las sesiones con [alEspejo].
 */
class PuenteEnVivo(
    private val vista: Vista,
    /** Pasa algo al espejo de esta pantalla en el hilo de las sesiones (false: ya no hay quien mire). */
    private val alEspejo: (PuenteEnVivo, (Espejo) -> Unit) -> Boolean,
) : EnVivo.Pantalla {

    /** La pantalla de la app que tiene la página. Lo de [EnVivo.Pantalla] le llega en el hilo de las sesiones. */
    interface Vista {
        /** [texto] para el marco [marco] de la página (el que abrió ese canal). */
        fun alMarco(marco: Any, texto: String)
        /** Poner [guion] para que corra al empezar cada carga de la página, y cargarla. */
        fun preparar(guion: String)
        /** Cargar la página de nuevo ([motivo], para decirlo). */
        fun recargar(motivo: String)
        fun estado(texto: String, enVivo: Boolean)
        fun terminar(motivo: String)
    }

    private class Canal(val numero: Int, @Volatile var marco: Any, val id: String)

    private val porId = HashMap<String, Canal>()
    private val porNumero = HashMap<Int, Canal>()
    private var siguiente = 1
    /** Cómo quedó enganchada la página en esta carga, dicho por su guion («i|…»). */
    private val dicho = LinkedHashSet<String>()

    /** Canales que la página abrió desde la última carga (para saber si arrancó). */
    @Volatile var abiertos = 0
        private set

    /** La página se va a cargar (de nuevo): sus canales de antes ya no existen. En el hilo de la pantalla, antes de cargarla. */
    fun cargaNueva() {
        synchronized(this) { porId.clear(); porNumero.clear(); dicho.clear(); abiertos = 0 }
        alEspejo(this) { it.paginaNueva() }
    }

    /** Para el diagnóstico: cómo quedó enganchada la página del juego en esta carga (en su página, en su marco, por dónde habla). */
    override fun diagnostico(): String = synchronized(this) { dicho.joinToString(", ") }

    /** Un mensaje de la página (de su marco [marco]). En el hilo de la pantalla. */
    fun deLaPagina(marco: Any, texto: String) {
        val tipo = texto.substringBefore('|')
        val resto = texto.substringAfter('|', "")
        when (tipo) {
            "o" -> {
                val id = resto.substringBefore('|')
                if (!idValido(id)) return
                // Solo las conexiones del juego con su servidor; cualquier otra no se abre (ni aquí ni en internet).
                if (!delJuego(resto.substringAfter('|', ""))) { vista.alMarco(marco, "c|$id|1006"); return }
                synchronized(this) {
                    val ya = porId[id]
                    // La página insiste con el mismo canal por otro marco (por el primero no le llegó la respuesta): desde ahora va por ese.
                    if (ya != null) ya.marco = marco
                    else {
                        // Los de una página que se recargó sola quedan sin cerrar: con el cupo lleno se olvida el más viejo (los de
                        // ahora son siempre los últimos).
                        if (porId.size >= MAX_CANALES) porNumero.keys.minOrNull()?.let { viejo -> porNumero.remove(viejo)?.let { porId.remove(it.id) } }
                        Canal(siguiente++, marco, id).also { porId[id] = it; porNumero[it.numero] = it; abiertos++ }
                    }
                }
                vista.alMarco(marco, "o|$id")
            }
            "s" -> {
                val c = synchronized(this) { porId[resto.substringBefore('|')] } ?: return
                val datos = try { Base64.getDecoder().decode(resto.substringAfter('|', "")) } catch (e: IllegalArgumentException) { return }
                if (datos.isEmpty() || datos.size > MAX_MENSAJE) return
                alEspejo(this) { it.delCanal(c.numero, datos) }
            }
            "c" -> {
                val c = synchronized(this) { porId.remove(resto.substringBefore('|'))?.also { porNumero.remove(it.numero) } } ?: return
                alEspejo(this) { it.canalCerrado(c.numero) }
            }
            // La página terminó en su ventana de entrada: no pudo seguir con lo que tenía.
            "v" -> if (resto == "login") vista.recargar("el juego volvió a su ventana de entrada")
            // Cómo quedó enganchada (solo para decirlo en el diagnóstico): pocas, cortas y sin nada raro.
            "i" -> resto.filter { it.isLetterOrDigit() || it == ' ' }.take(MAX_DICHO).trim().takeIf { it.isNotEmpty() }?.let { t ->
                synchronized(this) { if (dicho.size < MAX_DICHOS) dicho += t }
            }
        }
    }

    // ── Lo que viene del espejo (hilo de las sesiones) ───────────────────────────────────────────

    override fun entregar(canal: Int, datos: ByteArray) {
        val c = synchronized(this) { porNumero[canal] } ?: return
        vista.alMarco(c.marco, "d|${c.id}|${Base64.getEncoder().encodeToString(datos)}")
    }

    override fun recargar(motivo: String) = vista.recargar(motivo)
    override fun preparar(arranque: String) = vista.preparar(PaginaEnVivo.guion(arranque))
    override fun estado(texto: String, enVivo: Boolean) = vista.estado(texto, enVivo)
    override fun terminar(motivo: String) = vista.terminar(motivo)

    companion object {
        /** Los canales que se recuerdan a la vez (el cliente usa uno o dos; los demás son de cargas anteriores de la página). */
        const val MAX_CANALES = 16
        /** Lo más grande que la página puede «mandar» de una vez (sus paquetes son de pocos bytes). */
        const val MAX_MENSAJE = 1 shl 16
        /** Lo que se guarda de lo que la página dice de sí misma para el diagnóstico. */
        const val MAX_DICHOS = 8
        const val MAX_DICHO = 70

        private fun idValido(id: String) = id.length in 1..64 && id.all { it.isLetterOrDigit() || it == '-' }

        /**
         * Si [url] es la conexión del cliente con el servidor del juego: su puente (`wss://…roclassicidle.com.br/ip:puerto`), o cualquier
         * otro con la misma forma. Da igual a dónde apunte: no se abre; solo dice si ese canal es del juego.
         */
        fun delJuego(url: String): Boolean {
            val u = try { java.net.URI(url) } catch (e: Exception) { return false }
            if (u.scheme != "wss" && u.scheme != "ws") return false
            val host = u.host?.lowercase() ?: return false
            return host == "roclassicidle.com.br" || host.endsWith(".roclassicidle.com.br") || Regex("""/\d{1,3}(\.\d{1,3}){3}:\d{1,5}/?""").matches(u.path.orEmpty())
        }
    }
}
