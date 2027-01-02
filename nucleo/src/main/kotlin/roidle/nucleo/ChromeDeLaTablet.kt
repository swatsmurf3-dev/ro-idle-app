package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlin.random.Random

/**
 * El Chrome de otro aparato por su depuración remota (DevTools), sobre un flujo ya abierto: en la app, el socket
 * `chrome_devtools_remote` de la tablet por ADB inalámbrico; en las pruebas, un TCP. Solo escucha: lo único que le pide
 * a la pestaña es que cuente su tráfico de red (`Network.enable`).
 */
object ChromeDeLaTablet {
    /** Dónde atiende Chrome de Android su depuración. */
    const val SOCKET = "localabstract:chrome_devtools_remote"

    data class Pestana(val id: String, val titulo: String, val url: String, val ruta: String)

    fun esDelJuego(p: Pestana): Boolean = p.url.contains("roclassicidle.com")

    /**
     * Un byte (0..255), o -1 al final. No usa `read()`: el de libadb-android lo devuelve con signo, y el primer byte de
     * cada mensaje de Chrome (0x81) parecía el final de la conexión.
     */
    private fun InputStream.unByte(): Int {
        val b = ByteArray(1)
        while (true) {
            val r = read(b, 0, 1)
            if (r < 0) return -1
            if (r == 1) return b[0].toInt() and 0xFF
        }
    }

    private fun InputStream.linea(): String {
        val b = ByteArrayOutputStream()
        while (true) {
            val c = unByte()
            if (c < 0) throw EOFException("Chrome cerró la conexión")
            if (c == '\n'.code) return b.toString("UTF-8").trimEnd('\r')
            b.write(c)
        }
    }

    internal fun InputStream.exacto(n: Int): ByteArray {
        val b = ByteArray(n)
        var i = 0
        while (i < n) {
            val r = read(b, i, n - i)
            if (r < 0) throw EOFException("Chrome cerró la conexión")
            i += r
        }
        return b
    }

    /** Las pestañas abiertas (`GET /json/list`). [entrada] y [salida] son de un flujo nuevo, que después se cierra. */
    fun pestanas(entrada: InputStream, salida: OutputStream): List<Pestana> {
        salida.write("GET /json/list HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n".toByteArray())
        salida.flush()
        val estado = entrada.linea()
        var largo = -1
        while (true) {
            val l = entrada.linea()
            if (l.isEmpty()) break
            if (l.startsWith("Content-Length:", ignoreCase = true)) largo = l.substringAfter(':').trim().toInt()
        }
        if (!estado.contains(" 200") || largo < 0) throw IOException("Chrome no dio la lista de pestañas: $estado")
        val a = JSONArray(String(entrada.exacto(largo), Charsets.UTF_8))
        return (0 until a.length()).map { a.getJSONObject(it) }
            .filter { it.optString("type") == "page" }
            .map {
                val ws = it.optString("webSocketDebuggerUrl")
                val ruta = if (ws.isNotBlank()) "/" + ws.substringAfter("://").substringAfter('/') else "/devtools/page/" + it.optString("id")
                Pestana(it.optString("id"), it.optString("title"), it.optString("url"), ruta)
            }
    }

    /** La conexión con una pestaña: un WebSocket mínimo (texto, ping y cierre), que es lo que habla DevTools. */
    class Canal(private val entrada: InputStream, private val salida: OutputStream) {
        private var pedidos = 0
        /** Por qué [leer] devolvió null, para el registro. */
        var motivo = ""
            private set

        fun abrir(ruta: String) {
            val clave = java.util.Base64.getEncoder().encodeToString(Random.nextBytes(16))
            // Sin «Origin»: Chrome rechaza las conexiones de depuración que lo traen.
            salida.write(("GET $ruta HTTP/1.1\r\nHost: localhost\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n" +
                "Sec-WebSocket-Key: $clave\r\nSec-WebSocket-Version: 13\r\n\r\n").toByteArray())
            salida.flush()
            val estado = entrada.linea()
            while (entrada.linea().isNotEmpty()) Unit
            if (!estado.contains(" 101")) throw IOException("Chrome no dejó enganchar la pestaña: $estado")
        }

        fun pedir(metodo: String) {
            mandar(1, JSONObject().put("id", ++pedidos).put("method", metodo).toString().toByteArray(Charsets.UTF_8))
        }

        @Synchronized private fun mandar(tipo: Int, datos: ByteArray) {
            val b = ByteArrayOutputStream()
            b.write(0x80 or tipo)
            if (datos.size < 126) b.write(0x80 or datos.size)
            else {
                require(datos.size <= 0xFFFF)
                b.write(0x80 or 126); b.write(datos.size shr 8); b.write(datos.size and 0xFF)
            }
            val mascara = Random.nextBytes(4)
            b.write(mascara)
            datos.forEachIndexed { i, v -> b.write(v.toInt() xor mascara[i % 4].toInt()) }
            salida.write(b.toByteArray())
            salida.flush()
        }

        /** El siguiente mensaje de Chrome, entero; null si cerró. Bloquea. */
        fun leer(): JSONObject? {
            val mensaje = ByteArrayOutputStream()
            while (true) {
                val primero = entrada.unByte()
                if (primero < 0) { motivo = "el flujo terminó sin aviso de cierre"; return null }
                val segundo = entrada.exacto(1)[0].toInt() and 0xFF
                var largo = (segundo and 0x7F).toLong()
                if (largo == 126L) largo = entrada.exacto(2).fold(0L) { n, v -> (n shl 8) or (v.toLong() and 0xFF) }
                else if (largo == 127L) largo = entrada.exacto(8).fold(0L) { n, v -> (n shl 8) or (v.toLong() and 0xFF) }
                if (largo < 0 || largo > 32_000_000) throw IOException("Mensaje de Chrome de $largo bytes")
                val datos = entrada.exacto(largo.toInt())
                when (primero and 0x0F) {
                    8 -> {
                        val codigo = if (datos.size >= 2) ((datos[0].toInt() and 0xFF) shl 8) or (datos[1].toInt() and 0xFF) else null
                        val razon = if (datos.size > 2) String(datos, 2, datos.size - 2, Charsets.UTF_8) else ""
                        motivo = "Chrome mandó cierre" + (codigo?.let { " (código $it $razon)" } ?: " sin código")
                        return null
                    }
                    9 -> mandar(10, datos)
                    0, 1, 2 -> {
                        mensaje.write(datos)
                        if (primero and 0x80 != 0) return JSONObject(mensaje.toString("UTF-8"))
                    }
                }
            }
        }
    }
}
