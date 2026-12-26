package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Los hallazgos (v1.369; Angel: «saber perfectamente si cayó un equipo o objeto raro o útil al personaje, ya que en la ventana de actividad son
 * muchas notificaciones y todo se va quedando abajo y abajo»). Hasta la v1.368 lo que recogía cada personaje solo se sumaba al botín: una pieza
 * de su build o una carta que le faltaba no dejaba rastro, y lo poco que se anotaba se perdía entre las 400 líneas del registro (mapas,
 * tienda, niveles, el bot). Aquí va aparte cada pieza de equipo, cada carta y cada objeto raro o que le sirve a quien lo recogió, con quién, dónde,
 * cuándo, sus runas y qué pasa con él (le sirve, lo guarda o lo vende). Se guarda con el historial y no lo empuja nada: lo que no viste queda
 * marcado hasta que abras la lista. No cambia cómo cazan. La munición nunca es un hallazgo ([esMunicion], v1.376).
 */
class Hallazgos(private val tope: Int = TOPE) {
    /** Qué es: una pieza de equipo, una carta o un objeto (raro, buscado o que le sirve). */
    enum class Tipo { EQUIPO, CARTA, OBJETO }

    /** Qué pasa con lo que cayó: le sirve a quien lo recogió, lo guarda por otra razón o va a la tienda. */
    enum class Destino { LE_SIRVE, GUARDA, VENDE }

    /**
     * Lo que recogió [quien] en [mapa]. [motivo]: por qué lo guarda (lo que dice su mochila; vacío si lo vende). [raro]: cae de menos de 1 de
     * cada 100 monstruos ([chance], de 0 a 1; 0 = no se sabe). [buscado]: es lo que elegiste cazar en Mapas.
     */
    data class Hallazgo(val cuando: Long, val quien: String, val mapa: String, val itemId: Int, val cantidad: Int, val tipo: Tipo,
                        val destino: Destino, val motivo: String = "", val raro: Boolean = false, val chance: Double = 0.0,
                        val buscado: Boolean = false, val runas: List<Runa> = emptyList()) {
        /** Trae una runa Legendaria (el juego ya no deja vendérsela al NPC). */
        val legendaria: Boolean get() = runas.any { it.rareza >= 3 }
        /** Lo que hay que mirar sí o sí: lo que buscabas, lo que le sirve a quien lo recogió y lo que trae una runa Legendaria. */
        val destacado: Boolean get() = buscado || destino == Destino.LE_SIRVE || legendaria
        /** Lo mismo otra vez (para juntarlo en una sola fila): sin runas, del mismo, con el mismo destino. */
        internal fun igualQue(o: Hallazgo) = quien == o.quien && itemId == o.itemId && runas.isEmpty() && o.runas.isEmpty() &&
            destino == o.destino && motivo == o.motivo && buscado == o.buscado
    }

    private val lista = ArrayDeque<Hallazgo>()
    /** Cambia con cada hallazgo y al marcarlos vistos (para guardar solo cuando hay algo nuevo). */
    @Volatile var version = 0; private set
    /** Hasta cuándo los viste: los de después son nuevos. */
    @Volatile var visto = 0L; private set

    /**
     * Anota [h]. Lo mismo del mismo en la última media hora (30 de lo que pide una misión, dos cartas iguales) va en una sola fila, con la
     * cantidad sumada y la hora de la última. Al pasar el tope se van primero los más viejos que no son [Hallazgo.destacado]: 16 piezas por
     * hora que van a la tienda no se llevan la carta que le faltaba a su álbum. Devuelve si es una fila nueva (false: se juntó con otra).
     */
    @Synchronized fun anotar(h: Hallazgo): Boolean {
        if (h.quien.isBlank() || h.cantidad <= 0) return false
        val antes = lista.lastOrNull { it.igualQue(h) }?.takeIf { h.cuando - it.cuando in 0..JUNTAR_MS }
        if (antes != null) { lista.remove(antes); lista.addLast(h.copy(cantidad = antes.cantidad + h.cantidad)) }
        else lista.addLast(h)
        recortar()
        version++
        return antes == null
    }

    private fun recortar() {
        while (lista.size > tope) {
            val i = lista.indexOfFirst { !it.destacado }
            if (i >= 0) lista.removeAt(i) else lista.removeFirst()
        }
    }

    /** Del más nuevo al más viejo. */
    @Synchronized fun recientes(): List<Hallazgo> = lista.reversed()
    val cuantos: Int @Synchronized get() = lista.size

    /** Los que no viste (los de después de [visto]). */
    @Synchronized fun nuevos(): Int = lista.count { it.cuando > visto }
    /** De los que no viste, los [Hallazgo.destacado]. */
    @Synchronized fun nuevosDestacados(): Int = lista.count { it.cuando > visto && it.destacado }

    /** Los viste todos hasta [hasta] (al abrir la lista). No vuelve atrás. */
    @Synchronized fun marcarVistos(hasta: Long = System.currentTimeMillis()) {
        if (hasta <= visto) return
        visto = hasta; version++
    }

    /** Saca los que cumplen [cuales] (v1.376: la munición que quedó anotada de antes). Devuelve cuántos eran. */
    @Synchronized fun quitar(cuales: (Hallazgo) -> Boolean): Int {
        val antes = lista.size
        lista.removeAll(cuales)
        return (antes - lista.size).also { if (it > 0) version++ }
    }

    /** Sin ninguno (y sin marca de vistos). */
    @Synchronized fun vaciar() { lista.clear(); visto = 0L; version++ }

    @Synchronized fun aTexto(): String = JSONObject().put("visto", visto).put("h", JSONArray().apply {
        lista.forEach { h ->
            put(JSONArray().put(h.cuando).put(h.quien).put(h.mapa).put(h.itemId).put(h.cantidad).put(h.tipo.ordinal).put(h.destino.ordinal)
                .put(h.motivo).put(if (h.raro) 1 else 0).put(h.chance).put(if (h.buscado) 1 else 0)
                .put(JSONArray().apply { h.runas.forEach { r -> put(JSONArray().put(r.id).put(r.valor).put(r.rareza)) } }))
        }
    }).toString()

    @Synchronized fun cargar(texto: String?) {
        if (texto.isNullOrBlank()) return
        val o = try { JSONObject(texto) } catch (e: Exception) { return }
        val a = o.optJSONArray("h") ?: return
        lista.clear()
        for (i in 0 until a.length()) {
            val f = a.optJSONArray(i) ?: continue
            val rs = f.optJSONArray(11) ?: JSONArray()
            val tipo = Tipo.entries.getOrNull(f.optInt(5)) ?: continue
            val destino = Destino.entries.getOrNull(f.optInt(6)) ?: continue
            lista.addLast(Hallazgo(f.optLong(0), f.optString(1), f.optString(2), f.optInt(3), f.optInt(4), tipo, destino, f.optString(7),
                f.optInt(8) == 1, f.optDouble(9, 0.0).takeIf { !it.isNaN() } ?: 0.0, f.optInt(10) == 1,
                (0 until rs.length()).mapNotNull { j -> rs.optJSONArray(j)?.let { r -> Runa(r.optInt(0), r.optInt(1), r.optInt(2)) } }))
        }
        recortar()
        visto = o.optLong("visto")
        version++
    }

    /**
     * Cuándo avisar en el teléfono (v1.369): solo de los [Hallazgo.destacado] y como mucho uno cada [cada] ms; los de en medio se cuentan en el
     * siguiente («Y 2 más»). Con cuatro cuentas en un mapa donde cae equipo, un aviso por pieza sería el mismo ruido que el registro.
     */
    class Avisos(private val cada: Long = CADA_MS) {
        private var ultimo: Long? = null
        private var callados = 0

        /** El título y el texto del aviso de [h] ([nombre]: el del objeto; [mapa]: el del mapa), o null si no toca avisar. */
        @Synchronized fun de(h: Hallazgo, nombre: String, mapa: String, ahora: Long): Pair<String, String>? {
            if (!h.destacado) return null
            if (ultimo?.let { ahora - it < cada } == true) { callados++; return null }
            val mas = callados
            callados = 0; ultimo = ahora
            val runa = h.runas.filter { it.rareza >= 3 }.joinToString(", ") { Runas.texto(it) }.ifBlank { null }
            val texto = nota(h) + (runa?.let { " · runa Legendaria: $it" } ?: "") + (if (mapa.isBlank()) "." else ". En $mapa.") +
                (if (mas > 0) " Y $mas más: están en Actividad › Hallazgos." else "")
            return "${h.quien} recogió $nombre" + (if (h.cantidad > 1) " ×${h.cantidad}" else "") to texto
        }

        companion object {
            /** Como mucho un aviso de hallazgos cada 10 minutos. */
            const val CADA_MS = 10 * 60_000L
        }
    }

    companion object {
        /**
         * Qué pasa con [h], en pocas palabras (el registro, el aviso y la pantalla): «Es lo que buscabas», por qué le sirve («Falta en su
         * álbum», «Es de su build»), «Lo guarda: …» o «Va a la tienda».
         */
        fun nota(h: Hallazgo): String = when {
            h.buscado -> "Es lo que buscabas"
            h.destino == Destino.LE_SIRVE -> h.motivo.replaceFirstChar { it.uppercase() }
            h.destino == Destino.GUARDA -> "Lo guarda: ${h.motivo}"
            else -> "Va a la tienda"
        }

        /** Unos días de caza: lo que se guarda. */
        const val TOPE = 400
        /** Menos de 1 de cada 100 monstruos: raro (la misma vara que «Raros» en las Reglas de venta). */
        const val RARO = 0.01
        /** Lo mismo del mismo en este rato va en una sola fila. */
        const val JUNTAR_MS = 30 * 60_000L

        /**
         * Por qué lo guarda cuando es porque le sirve a él (lo que dice su mochila): es de su build, es una carta para su arma o que le
         * falta a su álbum, trae runas buenas y se lo puede poner, se lo pone en alguno de sus mapas o es equipo de su clase que rinde más que
         * lo puesto. Lo demás que guarda (el refino, lo de su bot, las Reglas de venta) no es para él: es para gastar o para la cuenta.
         */
        val LE_SIRVE = setOf("es de su build", "es para su arma", "falta en su álbum", "runas buenas y se lo puede poner",
            "se lo pone en alguno de sus mapas", "equipo de su clase")

        /** ¿[o] es una carta? (como la mira la venta: por su número o por su tipo). */
        fun esCarta(o: DatosDelJuego.Objeto): Boolean = o.id in 4001..4999 || "carta" in sinAcentos(o.tipo)

        /** ¿[o] es una pieza de equipo que se pone? (el arma, la armadura, los accesorios y lo del aspecto; la munición no). */
        fun esEquipo(o: DatosDelJuego.Objeto): Boolean = o.equipo?.let { it.donde and 0x3FFF != 0 } == true

        /**
         * ¿[o] es munición? (flechas, balas, esferas, shurikens, kunais). Nunca es un hallazgo (v1.376; Angel: «muchas flechas se recogieron y me hace
         * demasiado spam»): cae de a montones y las de su build contaban como «le sirve», cada tipo con su fila y su aviso.
         */
        fun esMunicion(o: DatosDelJuego.Objeto): Boolean = "municion" in sinAcentos(o.tipo) || o.equipo?.let { it.donde and Municion.RANURA != 0 } == true

        private fun esRaro(chance: Double?): Boolean = chance != null && chance > 0 && chance < RARO

        /**
         * ¿Vale la pena preguntar por qué lo guarda? (barato, para no mirar la mochila con cada Jellopy): el equipo, las cartas, lo raro, lo que
         * se busca y lo que sale en una build ([deBuild]). La munición, nunca (v1.376).
         */
        fun candidato(o: DatosDelJuego.Objeto?, chance: Double?, buscado: Boolean, deBuild: Boolean): Boolean =
            o != null && !esMunicion(o) && (buscado || deBuild || esEquipo(o) || esCarta(o) || esRaro(chance))

        /**
         * El hallazgo de [o] que recogió [quien], o null si no lo es. Lo son todas las piezas de equipo y todas las cartas; de lo demás, lo
         * raro ([chance] por debajo de [RARO]), lo que se busca ([buscado]) y lo que guarda porque le sirve ([motivo] en [LE_SIRVE]). [motivo]:
         * por qué lo guarda (null = lo vende). La munición no lo es nunca, tampoco la que buscas o la de su build (v1.376).
         */
        fun de(o: DatosDelJuego.Objeto, cantidad: Int, runas: List<Runa>, chance: Double?, motivo: String?, buscado: Boolean, quien: String,
               mapa: String, cuando: Long): Hallazgo? {
            if (esMunicion(o)) return null
            val tipo = when { esCarta(o) -> Tipo.CARTA; esEquipo(o) -> Tipo.EQUIPO; else -> Tipo.OBJETO }
            val raro = esRaro(chance)
            val destino = when { motivo == null -> Destino.VENDE; motivo in LE_SIRVE -> Destino.LE_SIRVE; else -> Destino.GUARDA }
            if (tipo == Tipo.OBJETO && !raro && !buscado && destino != Destino.LE_SIRVE) return null
            return Hallazgo(cuando, quien, mapa, o.id, cantidad, tipo, destino, motivo.orEmpty(), raro, chance?.takeIf { it > 0 } ?: 0.0, buscado, runas)
        }

        /** «1 de cada 5.000» para una [chance] de 0 a 1; null sin dato. */
        fun unoDeCada(chance: Double): String? {
            if (chance <= 0 || chance >= 1) return null
            val n = Math.round(1 / chance)
            return "1 de cada " + "%,d".format(java.util.Locale.US, n).replace(',', '.')
        }
    }
}
