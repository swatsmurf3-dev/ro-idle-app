package roidle.nucleo

import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Por dónde se puede caminar en un mapa, leído del .gat del juego (el mismo archivo que baja el
 * cliente del navegador de assets.roclassicidle.com.br/data/<mapa>.gat). Tipo 1 (pared) y 5
 * (barranco) no se pisan; lo demás sí, como en el servidor.
 */
class MapaDeCasillas(val ancho: Int, val alto: Int, private val pisable: BooleanArray) {
    init { require(pisable.size == ancho * alto) { "casillas: ${pisable.size} para ${ancho}x$alto" } }

    fun sePisa(x: Int, y: Int): Boolean = x in 0 until ancho && y in 0 until alto && pisable[y * ancho + x]

    /** Forma compacta para guardar en el teléfono (un bit por casilla). */
    fun aBytes(): ByteArray {
        val bits = ByteArray((pisable.size + 7) / 8)
        for (i in pisable.indices) if (pisable[i]) bits[i shr 3] = (bits[i shr 3].toInt() or (1 shl (i and 7))).toByte()
        val e = Escritor(8 + bits.size).u8('C'.code).u8('A'.code).u8('S'.code).u8('1'.code).u16(ancho).u16(alto)
        bits.forEach { e.u8(it.toInt() and 0xff) }
        return e.bytes()
    }

    companion object {
        /** Lee un .gat (cabecera «GRAT», ancho y alto u32, y 20 bytes por casilla con el tipo al final). */
        fun deGat(d: ByteArray): MapaDeCasillas {
            require(d.size >= 14 && d[0] == 'G'.code.toByte() && d[1] == 'R'.code.toByte() && d[2] == 'A'.code.toByte() && d[3] == 'T'.code.toByte()) { "no es un .gat" }
            val w = u32(d, 6); val h = u32(d, 10)
            require(w in 1..2000 && h in 1..2000 && d.size >= 14 + w * h * 20) { "gat incompleto (${w}x$h, ${d.size} bytes)" }
            val p = BooleanArray(w * h) { i -> val t = u32(d, 14 + i * 20 + 16); t != 1 && t != 5 }
            return MapaDeCasillas(w, h, p)
        }

        /** Lee lo guardado con [aBytes]; null si no es eso. */
        fun deBytes(d: ByteArray): MapaDeCasillas? {
            if (d.size < 8 || d[0] != 'C'.code.toByte() || d[3] != '1'.code.toByte()) return null
            val w = (d[4].toInt() and 0xff) or ((d[5].toInt() and 0xff) shl 8)
            val h = (d[6].toInt() and 0xff) or ((d[7].toInt() and 0xff) shl 8)
            if (d.size < 8 + (w * h + 7) / 8) return null
            return MapaDeCasillas(w, h, BooleanArray(w * h) { i -> (d[8 + (i shr 3)].toInt() shr (i and 7)) and 1 == 1 })
        }

        private fun u32(d: ByteArray, o: Int) = (d[o].toInt() and 0xff) or ((d[o + 1].toInt() and 0xff) shl 8) or
            ((d[o + 2].toInt() and 0xff) shl 16) or ((d[o + 3].toInt() and 0xff) shl 24)
    }
}

/** Camino de casilla en casilla (A*, en 8 direcciones; en diagonal solo si los dos lados se pisan, como el servidor). */
object Camino {
    /** La casilla pisable más cercana a ([x],[y]) dentro de [radio]; null si no hay. */
    fun pisableCerca(m: MapaDeCasillas, x: Int, y: Int, radio: Int): Pair<Int, Int>? {
        if (m.sePisa(x, y)) return x to y
        for (r in 1..radio) {
            var mejor: Pair<Int, Int>? = null; var md = Int.MAX_VALUE
            for (dx in -r..r) for (dy in -r..r) {
                if (max(abs(dx), abs(dy)) != r || !m.sePisa(x + dx, y + dy)) continue
                val d = dx * dx + dy * dy
                if (d < md) { md = d; mejor = (x + dx) to (y + dy) }
            }
            if (mejor != null) return mejor
        }
        return null
    }

    /**
     * Las casillas de [desde] a la casilla más cercana a [hacia] que esté a [cerca] o menos (sin contar
     * [desde]); null si no hay camino. Se rinde tras [maxNodos] casillas revisadas.
     */
    fun buscar(m: MapaDeCasillas, desde: Pair<Int, Int>, hacia: Pair<Int, Int>, cerca: Int = 0, maxNodos: Int = 200_000): List<Pair<Int, Int>>? {
        val ini = pisableCerca(m, desde.first, desde.second, 3) ?: return null
        val (hx, hy) = hacia
        fun meta(x: Int, y: Int) = max(abs(x - hx), abs(y - hy)) <= cerca
        fun h(x: Int, y: Int): Int { val dx = abs(x - hx); val dy = abs(y - hy); return 10 * max(dx, dy) + 4 * min(dx, dy) }
        val w = m.ancho
        val g = IntArray(m.ancho * m.alto) { Int.MAX_VALUE }
        val de = IntArray(m.ancho * m.alto) { -1 }
        val abiertos = PriorityQueue<Long>()
        val i0 = ini.second * w + ini.first
        g[i0] = 0
        abiertos += h(ini.first, ini.second).toLong() shl 32 or i0.toLong()
        var revisados = 0
        while (abiertos.isNotEmpty()) {
            val c = (abiertos.poll() and 0xffffffffL).toInt()
            val x = c % w; val y = c / w
            if (meta(x, y)) {
                val l = ArrayList<Pair<Int, Int>>()
                var i = c
                while (i != i0) { l += (i % w) to (i / w); i = de[i] }
                l.reverse()
                if (ini != desde) l.add(0, ini)
                return l
            }
            if (++revisados > maxNodos) return null
            for (dx in -1..1) for (dy in -1..1) {
                if (dx == 0 && dy == 0) continue
                val nx = x + dx; val ny = y + dy
                if (!m.sePisa(nx, ny)) continue
                if (dx != 0 && dy != 0 && (!m.sePisa(x + dx, y) || !m.sePisa(x, y + dy))) continue
                val ni = ny * w + nx
                val ng = g[c] + if (dx != 0 && dy != 0) 14 else 10
                if (ng >= g[ni]) continue
                g[ni] = ng; de[ni] = c
                abiertos += (ng + h(nx, ny)).toLong() shl 32 or ni.toLong()
            }
        }
        return null
    }
}

/** De dónde salen los mapas de casillas (en el teléfono: bajados del juego y guardados). */
interface FuenteDeCasillas {
    /** El mapa si ya está; si no, empieza a conseguirlo y devuelve null. */
    fun casillas(mapa: String): MapaDeCasillas?
    /** true si no se pudo conseguir [mapa]. */
    fun fallo(mapa: String): Boolean
}
