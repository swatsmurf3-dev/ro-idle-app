package roidle.nucleo

import org.json.JSONObject

/**
 * La Despensa del homúnculo (juego, 9-dic-2026; app v1.221): una reserva en la ventana del homúnculo solo para sus comidas
 * (Ração para Bichinho, Garleta, Scell, Zargônio y Ração Alquímica), fuera de la mochila y **sin peso**, hasta 1.000 en total.
 * La alimentación automática del servidor come primero de ella y después de la mochila (también al despertar del Dormir). Lo que
 * está ahí **no cuenta para las misiones**. Es del personaje: queda aunque el homúnculo se vaya.
 *
 * Protocolo (RAGIDLE_DESPENSA, CZ 4156 / ZC 4157, JSON v1, `criarDespensa` y `lerDespensa` del cliente):
 * - pedidos: `{v:1, acao:"abrir"|"fechar"}`, `{v:1, acao:"comer", itemId}` y `{v:1, acao:"depositar"|"retirar", itemId, quantidade}`;
 *   uno a la vez (el cliente espera la respuesta 5 s). «abrir» suscribe a la ventana y «fechar» la suelta;
 * - respuesta: el estado ([Estado]) y, tras guardar o sacar, su `resultado`.
 *
 * El servidor la anuncia en el estado entero de las habilidades (RAGIDLE_SKILLS, ZC 4090, JSON v5, a veces en pedazos) con
 * `despensaDoHomunculo: 1`; el cliente pide ese estado con RAGIDLE_PEDIR_SKILLS (CZ 4089) al abrir la ventana de habilidades. Sin el
 * anuncio el cliente nunca abre la Despensa, y la app tampoco.
 */
object Despensa {
    const val CZ = 4156
    const val ZC = 4157
    /** El estado de las habilidades: de ahí sale el anuncio. */
    const val ZC_HABILIDADES = 4090
    /** El pedido de ese estado (2 bytes, sin cuerpo), el mismo que manda el cliente al abrir la ventana de habilidades. */
    const val CZ_PEDIR_HABILIDADES = 4089
    /** La versión del estado de las habilidades que lee el cliente (`i2`). */
    const val VERSION_HABILIDADES = 5

    /** La línea del Alquimista (Alquimista, Creador y Alquimista Bebé): la que tiene homúnculo. */
    val CLASES = setOf(18, 4019, 4041)
    /** La Ração Alquímica: la alimentación automática no la come salvo con su casilla marcada; la app no la mueve. */
    const val RACAO_ALQUIMICA = 9002101
    /** Las comidas que se quedan en la mochila: la Ração Alquímica que se prepara a mano pide una de cada comida ahí. */
    const val DEJAR_EN_MOCHILA = 10
    /** Menos que esto no se guarda: no se pide cada media hora por 2 o 3 comidas. */
    const val MINIMO = 10
    /** Cada cuánto se mira, cazando. */
    const val CADA_MS = 30 * 60_000L
    /** Lo que se espera la respuesta a un pedido (el cliente espera 5 s; la app, como con el álbum, 10). */
    const val ESPERA_MS = 10_000L
    /** Lo que se espera el estado de las habilidades (puede venir en varios pedazos). */
    const val ESPERA_HABILIDADES_MS = 30_000L
    /** Si queda comida para menos horas que esto, se avisa (sin comida y con mucha hambre, el bot lo manda a descansar). */
    const val POCAS_HORAS = 2.0
    /** Cuántos pedidos de guardar o sacar como mucho en cada vuelta. */
    const val PEDIDOS_POR_VUELTA = 4

    /** Las franjas de la intimidad (`faixa`, de 0 a 6). */
    val FRANJAS = listOf("Odeia muito", "Odeia", "Estranho", "Tímido", "Neutro", "Cordial", "Leal")
    private val ACCIONES = setOf("depositar", "retirar")

    /** La respuesta a guardar o sacar. */
    data class Resultado(val acao: String, val ok: Boolean, val texto: String)

    data class Estado(
        /** Si hay homúnculo ahora. Sin él, los datos del homúnculo vienen en null (la Despensa igual se lee). */
        val tem: Boolean,
        /** De 0 a 1000. */
        val intimidad: Int?,
        val franja: Int?,
        /** Horas de juego hasta Leal con la alimentación automática; null si ya es Leal o si no vino. */
        val horasHastaLeal: Double?,
        val yaLeal: Boolean,
        val evolucionado: Boolean,
        val leal: Boolean,
        val piedra: Boolean,
        /** El id de lo que come este homúnculo. */
        val comida: Int?,
        /** Para cuántas horas alcanza su comida (la Despensa más la mochila). */
        val horasDeComida: Double?,
        /** Cuántas de su comida hay en la mochila, según el servidor. */
        val enMochila: Int?,
        /** Lo guardado: objeto → cuántos. */
        val guardado: Map<Int, Int>,
        val total: Int,
        val tope: Int,
        /** Lo que admite la Despensa. */
        val aceptadas: List<Int>,
        val resultado: Resultado?,
    ) {
        val libre: Int get() = (tope - total).coerceAtLeast(0)
        val nombreFranja: String? get() = franja?.let { FRANJAS.getOrNull(it) }
    }

    /** Un pedido a la Despensa (null si la acción o los números no valen, como `corpoDaDespensa` del cliente). */
    fun pedir(acao: String, itemId: Int? = null, cantidad: Int? = null): ByteArray? {
        val o = JSONObject().put("v", 1).put("acao", acao)
        when (acao) {
            "abrir", "fechar" -> Unit
            "comer" -> { if (itemId == null || itemId <= 0) return null; o.put("itemId", itemId) }
            in ACCIONES -> {
                if (itemId == null || itemId <= 0 || cantidad == null || cantidad <= 0) return null
                o.put("itemId", itemId).put("quantidade", cantidad)
            }
            else -> return null
        }
        return Armar.json(CZ, o.toString())
    }

    /** El pedido del estado de las habilidades (para leer el anuncio). */
    fun pedirHabilidades(): ByteArray = Escritor(2).u16(CZ_PEDIR_HABILIDADES).bytes()

    /** El estado que manda el servidor, con las mismas comprobaciones que `lerDespensa` del cliente; null si no vale. */
    fun leer(texto: String): Estado? {
        val o = try { JSONObject(texto) } catch (e: Exception) { return null }
        if (entero(o, "v") != 1L) return null
        val tem = o.opt("tem") as? Boolean ?: return null
        val total = entero(o, "total")?.takeIf { it >= 0 } ?: return null
        val tope = entero(o, "teto")?.takeIf { it >= 0 } ?: return null
        val guardado = LinkedHashMap<Int, Int>()
        o.optJSONArray("despensa")?.let { a ->
            for (k in 0 until a.length()) {
                val par = a.optJSONArray(k) ?: continue
                val id = enteroDe(par.opt(0))?.takeIf { it in 1..Int.MAX_VALUE } ?: continue
                val n = enteroDe(par.opt(1))?.takeIf { it in 1..Int.MAX_VALUE } ?: continue
                guardado[id.toInt()] = n.toInt()
            }
        }
        val aceptadas = ArrayList<Int>()
        o.optJSONArray("aceitas")?.let { a ->
            for (k in 0 until a.length()) enteroDe(a.opt(k))?.takeIf { it in 1..Int.MAX_VALUE }?.toInt()?.let { if (it !in aceptadas) aceptadas += it }
        }
        val crudoLeal = if (o.has("horasAteLeal")) o.opt("horasAteLeal") else null
        val yaLeal = tem && crudoLeal == JSONObject.NULL
        val horasHastaLeal = if (tem && !yaLeal) horas(crudoLeal) else null
        val resultado = o.optJSONObject("resultado")?.let { r ->
            val acao = r.opt("acao") as? String
            val ok = r.opt("ok") as? Boolean
            val t = r.opt("texto") as? String
            if (acao in ACCIONES && ok != null && !t.isNullOrEmpty()) Resultado(acao!!, ok, t) else null
        }
        return Estado(
            tem = tem,
            intimidad = if (tem) (o.opt("intimidade") as? Number)?.toDouble()?.takeIf { it.isFinite() }
                ?.let { Math.floor(it).coerceIn(0.0, TOPE_INTIMIDAD.toDouble()).toInt() } else null,
            franja = if (tem) entero(o, "faixa")?.takeIf { it in 0 until FRANJAS.size }?.toInt() else null,
            horasHastaLeal = horasHastaLeal,
            yaLeal = yaLeal,
            evolucionado = tem && o.opt("evoluido") == true,
            leal = tem && o.opt("leal") == true,
            piedra = tem && o.opt("pedra") == true,
            comida = if (tem) entero(o, "comida")?.takeIf { it in 1..Int.MAX_VALUE }?.toInt() else null,
            horasDeComida = if (tem) horas(o.opt("horasDeComida")) else null,
            enMochila = if (tem) entero(o, "naMochila")?.takeIf { it in 0..Int.MAX_VALUE }?.toInt() else null,
            guardado = guardado, total = total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            tope = tope.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), aceptadas = aceptadas, resultado = resultado,
        )
    }

    private const val TOPE_INTIMIDAD = 1000

    /**
     * Cuánta comida del homúnculo pasar de la mochila a la Despensa: la que sobra después de dejar [DEJAR_EN_MOCHILA] y lo que piden
     * las misiones aceptadas (guardada, la misión no la cuenta), hasta lo que entra. 0 si es menos de [MINIMO], si no hay homúnculo o
     * si la Despensa no admite su comida. Las otras comidas (y la Ração Alquímica) quedan en la mochila: sirven para prepararla.
     */
    fun aGuardar(e: Estado, enMochila: Int, paraMisiones: Long): Int {
        val comida = e.comida ?: return 0
        if (!e.tem || comida !in e.aceptadas || comida == RACAO_ALQUIMICA) return 0
        val sobra = enMochila.toLong() - DEJAR_EN_MOCHILA - paraMisiones.coerceAtLeast(0)
        // El mínimo, también en lo que entra (v1.320): con la Despensa casi llena se guardaban 2 o 3, y como el homúnculo come primero de
        // ella, en cada revisión otra vez.
        val n = minOf(sobra, e.libre.toLong())
        return if (n < MINIMO) 0 else n.toInt()
    }

    /**
     * Lo que piden las misiones aceptadas y está en la Despensa pero no en la mochila: (objeto, cuántos sacar), en el orden de la
     * Despensa. Sacarlo es lo único que hace que la misión lo cuente.
     */
    fun aRetirar(e: Estado, enMochila: (Int) -> Int, paraMisiones: (Int) -> Long): List<Pair<Int, Int>> =
        e.guardado.mapNotNull { (id, n) ->
            val falta = paraMisiones(id) - enMochila(id)
            if (falta <= 0 || n <= 0) null else id to minOf(falta, n.toLong()).toInt()
        }

    /** El panel del lazo en una línea: «intimidad 456/1000 (Neutro), Leal en ~3,5 h de juego; comida para ~12 h». */
    fun panel(e: Estado): String {
        if (!e.tem) return "sin homúnculo ahora"
        val partes = ArrayList<String>()
        e.intimidad?.let { partes += "intimidad $it/$TOPE_INTIMIDAD" + (e.nombreFranja?.let { f -> " ($f)" } ?: "") }
        when {
            e.yaLeal -> partes += "ya es Leal"
            e.horasHastaLeal != null -> partes += "Leal en ~${horasEnTexto(e.horasHastaLeal)} h de juego"
        }
        e.horasDeComida?.let { partes += if (it > 0) "comida para ~${horasEnTexto(it)} h" else "sin comida para la alimentación automática" }
        if (!e.evolucionado) {
            // La Piedra de Sabio, como en el juego en español (v1.330: decía «la Pedra do Sábio», como en portugués).
            val falta = listOfNotNull("ser Leal".takeIf { !e.leal }, "la Piedra de Sabio en la mochila".takeIf { !e.piedra })
            partes += if (falta.isEmpty()) "ya puede evolucionar" else "para evolucionar le falta " + falta.joinToString(" y ")
        }
        return partes.joinToString(", ").ifBlank { "sin datos del homúnculo" }
    }

    /** 3,5 o 12 (como `horasNoTexto` del cliente: una cifra decimal con coma). */
    fun horasEnTexto(h: Double): String {
        val r = Math.round(maxOf(0.0, h) * 10) / 10.0
        return if (r == Math.floor(r)) r.toLong().toString() else String.format(java.util.Locale.ROOT, "%.1f", r).replace('.', ',')
    }

    /**
     * El anuncio de la Despensa en el estado entero de las habilidades (ZC 4090). Junta los pedazos (`{pedaco:{id, i, de}, texto}`)
     * como `juntarPedaco` del cliente; los parciales (`parcial: true`) no traen el anuncio.
     */
    class Anuncio {
        private var activo = false
        private var id: Any? = null
        private var de = 0L
        private val fatias = ArrayList<String>()

        fun reiniciar() { activo = false; id = null; de = 0; fatias.clear() }

        /** true o false si llegó el estado entero (con o sin Despensa); null si es un pedazo intermedio, un parcial u otra cosa. */
        fun recibir(texto: String): Boolean? {
            var o = try { JSONObject(texto) } catch (e: Exception) { return null }
            val p = o.optJSONObject("pedaco")
            val i = p?.let { entero(it, "i") }
            val total = p?.let { entero(it, "de") }
            val trozo = o.opt("texto") as? String
            if (p != null && i != null && total != null && total > 0 && trozo != null) {
                val suId = if (p.has("id")) p.opt("id") else null
                if (i == 0L) { activo = true; id = suId; de = total; fatias.clear() }
                if (!activo || id != suId || de != total || i != fatias.size.toLong()) { reiniciar(); return null }
                fatias += trozo
                if (fatias.size < de) return null
                val junto = fatias.joinToString("")
                reiniciar()
                o = try { JSONObject(junto) } catch (e: Exception) { return null }
            }
            if (o.opt("parcial") == true) return null
            if (entero(o, "v") != VERSION_HABILIDADES.toLong()) return null
            return (o.opt("despensaDoHomunculo") as? Number)?.toDouble() == 1.0
        }
    }

    private fun entero(o: JSONObject, k: String): Long? = if (o.has(k)) enteroDe(o.opt(k)) else null

    /** Un entero «seguro» de JavaScript (también 5.0); null si no lo es. */
    private fun enteroDe(v: Any?): Long? = when (v) {
        is Int -> v.toLong()
        is Long -> v.takeIf { kotlin.math.abs(it) <= 9_007_199_254_740_991L }
        is Number -> v.toDouble().takeIf { it.isFinite() && it == Math.floor(it) && kotlin.math.abs(it) <= 9_007_199_254_740_991.0 }?.toLong()
        else -> null
    }

    private fun horas(v: Any?): Double? = (v as? Number)?.toDouble()?.takeIf { it.isFinite() && it >= 0 }
}
