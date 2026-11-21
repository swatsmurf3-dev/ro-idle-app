package roidle.nucleo

import java.nio.charset.Charset

/** Los paquetes de Ragnarok son little-endian; las cadenas van de tamaño fijo, rellenas con ceros. */
internal val TEXTO: Charset = Charsets.UTF_8

class Escritor(tamano: Int) {
    private val datos = ByteArray(tamano)
    private var pos = 0

    fun u8(v: Int) = apply { datos[pos++] = v.toByte() }

    fun u16(v: Int) = apply {
        datos[pos++] = v.toByte()
        datos[pos++] = (v ushr 8).toByte()
    }

    /** 32 bits sin signo; como el `setUint32` de JS, se queda con los 32 bits de abajo. */
    fun u32(v: Long) = apply {
        for (i in 0 until 4) datos[pos++] = (v ushr (8 * i)).toByte()
    }

    /** Cadena de [n] bytes: se corta si sobra y se rellena con ceros si falta. */
    fun cadena(texto: String, n: Int) = apply {
        val b = texto.toByteArray(TEXTO)
        for (i in 0 until n) datos[pos++] = if (i < b.size) b[i] else 0
    }

    fun crudo(b: ByteArray) = apply {
        b.copyInto(datos, pos)
        pos += b.size
    }

    fun bytes(): ByteArray {
        check(pos == datos.size) { "paquete mal armado: escribí $pos de ${datos.size} bytes" }
        return datos
    }
}

class Lector(private val datos: ByteArray, inicio: Int = 0, private val fin: Int = datos.size) {
    var pos = inicio
        private set

    val restante: Int get() = fin - pos

    private fun pedir(n: Int) {
        if (pos + n > fin) throw FaltanBytes("faltan bytes: pedí $n en la posición $pos y el paquete termina en $fin")
    }

    fun u8(): Int { pedir(1); return datos[pos++].toInt() and 0xFF }

    fun u16(): Int { pedir(2); val v = (datos[pos].toInt() and 0xFF) or ((datos[pos + 1].toInt() and 0xFF) shl 8); pos += 2; return v }

    fun i32(): Int {
        pedir(4)
        var v = 0
        for (i in 0 until 4) v = v or ((datos[pos + i].toInt() and 0xFF) shl (8 * i))
        pos += 4
        return v
    }

    fun u32(): Long = i32().toLong() and 0xFFFFFFFFL

    fun i64(): Long {
        pedir(8)
        var v = 0L
        for (i in 0 until 8) v = v or ((datos[pos + i].toLong() and 0xFF) shl (8 * i))
        pos += 8
        return v
    }

    /** Cadena de [n] bytes hasta el primer cero. */
    fun cadena(n: Int): String {
        pedir(n)
        var largo = 0
        while (largo < n && datos[pos + largo] != 0.toByte()) largo++
        val s = String(datos, pos, largo, TEXTO)
        pos += n
        return s
    }

    /** Lo que queda del paquete como texto (los paquetes JSON del juego). */
    fun resto(): String {
        var largo = restante
        while (largo > 0 && datos[pos + largo - 1] == 0.toByte()) largo--
        val s = String(datos, pos, largo, TEXTO)
        pos = fin
        return s
    }

    /** Lo que queda como texto de nombre: UTF-8 si es válido; si no, Latin-1 (nombres de NPC del cliente clásico). */
    fun restoNombre(): String {
        var largo = restante
        while (largo > 0 && datos[pos + largo - 1] == 0.toByte()) largo--
        val b = datos.copyOfRange(pos, pos + largo)
        pos = fin
        return try {
            Charsets.UTF_8.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(b)).toString()
        } catch (e: java.nio.charset.CharacterCodingException) { String(b, Charsets.ISO_8859_1) }
    }

    fun crudo(n: Int): ByteArray { pedir(n); val b = datos.copyOfRange(pos, pos + n); pos += n; return b }

    fun saltar(n: Int) { pedir(n); pos += n }
}

class FaltanBytes(mensaje: String) : RuntimeException(mensaje)

/** Como `utilsLongToIP` del cliente: los 4 bytes del entero, en el orden en que llegan. */
fun ipDesdeEntero(v: Long): String = (0 until 4).joinToString(".") { ((v ushr (8 * it)) and 0xFF).toString() }

fun hex(id: Int): String = "0x" + id.toString(16).padStart(4, '0')
