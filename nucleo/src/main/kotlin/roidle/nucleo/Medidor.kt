package roidle.nucleo

import org.json.JSONObject

/**
 * El medidor del grupo del juego (v1.208): la ventana «Medidor do grupo» (RAGIDLE_MEDIDOR, CZ 4158 en JSON, ZC 4159 en binario). Por
 * personaje del grupo en tu mapa cuenta, según el juego:
 * - el daño: la vida que el monstruo de verdad perdió, sin el exceso del golpe final (lo del homúnculo, el mercenario, el halcón, las
 *   trampas y las invocaciones cuenta para su dueño);
 * - el daño mágico: el de las habilidades mágicas (va también dentro del daño);
 * - el daño recibido: lo que los monstruos le quitaron, ya con las reducciones;
 * - la cura: la vida que de verdad entró, por habilidad, en él o en alguien del grupo (las pociones bebidas no cuentan);
 * - los abates (el golpe final) y las muertes.
 * La sesión empieza cuando el grupo caza y termina tras 5 min sin luchar. Solo cuenta lo que pasa en el mapa de quien mira.
 */
object Medidor {
    const val CZ = 4158
    const val ZC = 4159
    /** Sin noticias en tanto, la sesión se da por parada (como el cliente). */
    const val PARADA_MS = 300_000L

    /** «abrir»: empieza a mandar (todo lo de la sesión y después lo que cambia); «fechar»: deja de mandar. */
    fun pedir(acao: String): ByteArray = Armar.json(CZ, JSONObject().put("v", 1).put("acao", acao).toString())

    /** Lo de un personaje en la sesión. [desdeMs]: desde qué momento de la sesión cuenta (llegó después). */
    data class Linea(val personajeId: Long, val desdeMs: Long, val dano: Long, val magico: Long, val recibido: Long,
                     val cura: Long, val abates: Long, val muertes: Long)

    /** Un retrato: [entero] trae todo (con [Linea.desdeMs]); el parcial, solo lo que cambió. */
    data class Retrato(val entero: Boolean, val sesion: Long, val duracionMs: Long, val terminada: Boolean, val lineas: List<Linea>)

    /**
     * El retrato binario, como `lerRetrato` del cliente: versión (1), tipo (0 entero, 1 parcial), banderas (bit 0: terminada) y
     * después números de largo variable (7 bits por byte, el más bajo primero): sesión, duración en ms, cuántas líneas y, por línea,
     * el personaje, desde cuándo cuenta (solo en el entero) y sus 6 valores. null si no se entiende.
     */
    fun leer(b: ByteArray): Retrato? {
        if (b.size < 6 || b[0].toInt() != 1) return null
        val tipo = b[1].toInt()
        if (tipo != 0 && tipo != 1) return null
        val entero = tipo == 0
        val terminada = b[2].toInt() and 1 != 0
        var pos = 3
        fun numero(): Long {
            var valor = 0L
            var peso = 1L
            while (true) {
                if (pos >= b.size || peso > (1L shl 56)) throw IllegalArgumentException("cortado")
                val x = b[pos++].toInt() and 0xFF
                valor += (x and 0x7F) * peso
                if (x < 0x80) return valor
                peso *= 128
            }
        }
        return try {
            val sesion = numero()
            val duracion = numero()
            val cuantas = numero()
            if (cuantas > 200) return null
            val lineas = (0 until cuantas.toInt()).map {
                val id = numero()
                val desde = if (entero) numero() else 0L
                val v = LongArray(6) { numero() }
                Linea(id, desde, v[0], v[1], v[2], v[3], v[4], v[5])
            }
            Retrato(entero, sesion, duracion, terminada, lineas)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /** Para las pruebas y el servidor falso: el retrato en binario. */
    fun armar(r: Retrato): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        fun numero(n: Long) {
            var x = n
            while (x >= 0x80) { out.write(((x and 0x7F) or 0x80).toInt()); x = x shr 7 }
            out.write(x.toInt())
        }
        out.write(1); out.write(if (r.entero) 0 else 1); out.write(if (r.terminada) 1 else 0)
        numero(r.sesion); numero(r.duracionMs); numero(r.lineas.size.toLong())
        r.lineas.forEach { l ->
            numero(l.personajeId)
            if (r.entero) numero(l.desdeMs)
            listOf(l.dano, l.magico, l.recibido, l.cura, l.abates, l.muertes).forEach { numero(it) }
        }
        val datos = out.toByteArray()
        return Escritor(4 + datos.size).u16(ZC).u16(4 + datos.size).crudo(datos).bytes()
    }
}

/**
 * Lo que mide el juego en la sesión de ahora, como `aplicarRetrato` del cliente: el entero reemplaza todo (si es otra sesión, la
 * anterior queda en [anterior]); el parcial solo cambia los valores de las líneas de su misma sesión.
 */
class EstadoDelMedidor {
    data class Foto(val sesion: Long, val duracionMs: Long, val lineas: Map<Long, Medidor.Linea>)

    var sesion = 0L
        private set
    var duracionMs = 0L
        private set
    var terminada = false
        private set
    /** Cuándo llegó el último retrato (0 = nunca en esta conexión). */
    var recibidoEn = 0L
        private set
    private val lineas = LinkedHashMap<Long, Medidor.Linea>()
    /** La sesión anterior, terminada. */
    var anterior: Foto? = null
        private set

    @Synchronized fun aplicar(r: Medidor.Retrato, ahora: Long) {
        if (r.entero) {
            if (r.sesion != sesion && sesion != 0L && lineas.isNotEmpty()) anterior = Foto(sesion, duracionMs, LinkedHashMap(lineas))
            sesion = r.sesion
            lineas.clear()
            r.lineas.forEach { lineas[it.personajeId] = it }
        } else {
            if (r.sesion != sesion) return
            r.lineas.forEach { l -> lineas[l.personajeId] = l.copy(desdeMs = lineas[l.personajeId]?.desdeMs ?: 0L) }
        }
        duracionMs = r.duracionMs; terminada = r.terminada; recibidoEn = ahora
    }

    /** Lo que dura la sesión ahora: lo último que dijo el servidor más lo que pasó desde entonces, si sigue en curso. */
    @Synchronized fun duracionAhora(ahora: Long): Long {
        if (sesion == 0L) return 0
        val desde = (ahora - recibidoEn).coerceAtLeast(0)
        return if (terminada || desde > Medidor.PARADA_MS) duracionMs else duracionMs + desde
    }

    /** Parada: terminó o hace 5 min que no llega nada. */
    @Synchronized fun parada(ahora: Long): Boolean = sesion != 0L && (terminada || ahora - recibidoEn > Medidor.PARADA_MS)

    @Synchronized fun linea(id: Long): Medidor.Linea? = lineas[id]
    @Synchronized fun todas(): List<Medidor.Linea> = lineas.values.toList()

    /** Los segundos que cuenta [l]: desde que empezó a contar (al menos 5, como el cliente para el DPS). */
    fun segundos(l: Medidor.Linea, ahora: Long): Double = maxOf(5.0, (duracionAhora(ahora) - l.desdeMs) / 1000.0)

    /** Se cortó la conexión: lo de antes ya no sigue (el servidor manda todo de nuevo al pedirlo). */
    @Synchronized fun olvidar() {
        if (sesion != 0L && lineas.isNotEmpty()) anterior = Foto(sesion, duracionMs, LinkedHashMap(lineas))
        sesion = 0; duracionMs = 0; terminada = false; recibidoEn = 0; lineas.clear()
    }

    /**
     * Lo de [l] en palabras: «45.300 de daño (151/s, 30 % mágico) · recibió 2.100 · curó 800 · 34 abates (68/h) · 1 muerte · 5 min».
     * Lo que es 0 no se dice (salvo el daño).
     */
    fun texto(l: Medidor.Linea, ahora: Long): String {
        val s = segundos(l, ahora)
        fun n(x: Long) = String.format(java.util.Locale.ROOT, "%,d", x).replace(',', '.')
        val partes = ArrayList<String>()
        partes += "${n(l.dano)} de daño (${n((l.dano / s).toLong())}/s" +
            (if (l.magico > 0 && l.dano > 0) ", ${(l.magico * 100 / l.dano).coerceAtMost(100)} % mágico" else "") + ")"
        if (l.recibido > 0) partes += "recibió ${n(l.recibido)}"
        if (l.cura > 0) partes += "curó ${n(l.cura)}"
        if (l.abates > 0) partes += "${n(l.abates)} derrota${if (l.abates == 1L) "" else "s"} (${n((l.abates * 3600 / s).toLong())}/h)"
        if (l.muertes > 0) partes += "${n(l.muertes)} muerte${if (l.muertes == 1L) "" else "s"}"
        partes += "${(s / 60).toLong().coerceAtLeast(1)} min" + if (parada(ahora)) ", sesión terminada" else ""
        return partes.joinToString(" · ")
    }
}
