package roidle.nucleo

/**
 * Tamaño de cada paquete que manda el servidor, para la versión de protocolo del juego.
 * Sale del propio cliente (herramientas/generar-tamanos.py). -1 = variable: el tamaño viene en los
 * bytes 2-3 del paquete.
 */
class TablaDeTamanos(private val tamanos: Map<Int, Int>) {
    val cantidad: Int get() = tamanos.size

    fun de(id: Int): Int? = tamanos[id]

    companion object {
        const val PACKETVER = 20211103

        fun delRecurso(packetver: Int = PACKETVER): TablaDeTamanos {
            val nombre = "/roidle/nucleo/tamanos-$packetver.txt"
            val texto = TablaDeTamanos::class.java.getResourceAsStream(nombre)?.bufferedReader()?.readText()
                ?: error("No viene la tabla de tamaños $nombre dentro de la app")
            return desdeTexto(texto)
        }

        fun desdeTexto(texto: String): TablaDeTamanos {
            val m = HashMap<Int, Int>()
            texto.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .forEach { linea ->
                    val (id, tam) = linea.split(' ')
                    m[id.toInt()] = tam.toInt()
                }
            return TablaDeTamanos(m)
        }
    }
}

/** Lo que sale de partir el flujo de bytes del servidor. */
sealed class Fragmento {
    /** Un paquete completo, con su cabecera (id en los bytes 0-1). */
    class Paquete(val id: Int, val datos: ByteArray) : Fragmento() {
        /** Lector parado justo después de la cabecera (2 bytes, o 4 si es de tamaño variable). */
        fun lector(variable: Boolean): Lector = Lector(datos, if (variable) 4 else 2)
    }

    /** Bytes sin cabecera que el servidor manda una vez (el AID al entrar al servidor de personajes). */
    class Crudo(val datos: ByteArray) : Fragmento()
    /** Paquete propio del juego que la tabla no trae: se salta por su largo; jamás se interpreta como comando. */
    class ExtensionJson(val id:Int,val largo:Int):Fragmento()

    /** Un id que no está en la tabla: como el cliente, se toma el resto del bloque y se sigue. */
    class Desconocido(val id: Int, val largo: Int, val anterior: Int? = null, val largoAnterior: Int = 0, val offset: Int = 0) : Fragmento()
}

/**
 * Parte en paquetes lo que llega por el WebSocket. Un mensaje puede traer varios paquetes o la mitad
 * de uno: lo que sobra se guarda para el siguiente. Es la misma lógica que `processarPacotes` del
 * cliente del juego.
 */
class Fragmentador(private val tabla: TablaDeTamanos) {
    companion object {
        /** Los paquetes propios de RO Classic Idle (RAGIDLE_*: 0x0FA0 en adelante). */
        val PROPIOS = 0x0FA0..0x10FF
    }

    private var pendiente: ByteArray = ByteArray(0)
    private var crudoPorLeer = 0
    private var anterior: Int? = null
    private var largoAnterior = 0

    /** Los próximos [n] bytes no tienen cabecera (el AID que manda el servidor de personajes). */
    fun esperarCrudo(n: Int) {
        crudoPorLeer = n
    }

    fun reiniciar() {
        pendiente = ByteArray(0)
        crudoPorLeer = 0
        anterior = null; largoAnterior = 0
    }

    fun alimentar(llegada: ByteArray): List<Fragmento> {
        val b = if (pendiente.isEmpty()) llegada else pendiente + llegada
        pendiente = ByteArray(0)
        val salida = ArrayList<Fragmento>()
        var pos = 0

        if (crudoPorLeer > 0) {
            if (b.size < crudoPorLeer) {
                pendiente = b
                return salida
            }
            salida += Fragmento.Crudo(b.copyOfRange(0, crudoPorLeer))
            pos = crudoPorLeer
            crudoPorLeer = 0
        }

        while (pos < b.size) {
            if (pos + 2 > b.size) {
                pendiente = b.copyOfRange(pos, b.size)
                break
            }
            val id = (b[pos].toInt() and 0xFF) or ((b[pos + 1].toInt() and 0xFF) shl 8)
            // Un paquete propio del juego que la tabla aún no trae (el juego agrega varios en cada actualización:
            // el 25-nov llegaron 0x1018–0x101b y la app reconectaba en ciclo). Los del servidor son [id][largo][JSON]:
            // se salta por su largo, sin interpretarlo, en vez de perder el resto del bloque.
            val extension = id in PROPIOS && tabla.de(id) == null
            val conocido = if(extension) -1 else tabla.de(id)
            val largo: Int = when {
                conocido == null || conocido == 0 -> {
                    salida += Fragmento.Desconocido(id, b.size - pos, anterior, largoAnterior, pos)
                    pos = b.size
                    continue
                }
                conocido < 0 -> {
                    if (pos + 4 > b.size) {
                        pendiente = b.copyOfRange(pos, b.size)
                        break
                    }
                    (b[pos + 2].toInt() and 0xFF) or ((b[pos + 3].toInt() and 0xFF) shl 8)
                }
                else -> conocido
            }
            if (largo < 2 || (conocido < 0 && largo < 4)) {
                // Un tamaño imposible: el flujo ya no se puede seguir. Se descarta el bloque.
                salida += Fragmento.Desconocido(id, b.size - pos, anterior, largoAnterior, pos)
                pos = b.size
                continue
            }
            if (pos + largo > b.size) {
                pendiente = b.copyOfRange(pos, b.size)
                break
            }
            if(extension){
                // Se acepta si trae un JSON completo o si lo que sigue empieza con un paquete que existe (el largo cuadra).
                val fin = pos + largo
                val texto = Lector(b,pos+4,fin).resto().trim()
                val json = runCatching {
                    if(!texto.startsWith("{") && !texto.startsWith("[")) false
                    else {
                        val tok=org.json.JSONTokener(texto)
                        val valor=tok.nextValue()
                        (valor is org.json.JSONObject || valor is org.json.JSONArray) && tok.nextClean() == '\u0000'
                    }
                }.getOrDefault(false)
                val siguienteCuadra = fin + 2 <= b.size && ((b[fin].toInt() and 0xFF) or ((b[fin + 1].toInt() and 0xFF) shl 8)).let { sig ->
                    tabla.de(sig)?.let { it != 0 } == true || sig in PROPIOS }
                if(!json && !siguienteCuadra){
                    salida += Fragmento.Desconocido(id,b.size-pos,anterior,largoAnterior,pos)
                    break
                }
                salida += Fragmento.ExtensionJson(id,largo)
            } else salida += Fragmento.Paquete(id, b.copyOfRange(pos, pos + largo))
            anterior = id; largoAnterior = largo
            pos += largo
        }
        return salida
    }
}
