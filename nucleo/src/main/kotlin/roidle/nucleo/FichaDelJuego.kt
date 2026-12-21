package roidle.nucleo

import org.json.JSONObject

/**
 * La ficha del personaje que calcula el servidor (v1.316): la ventana «Status» del juego. Se pide con CZ_RAGIDLE_PEDIR_FICHA (4095, sin
 * cuerpo) y llega en ZC_RAGIDLE_FICHA (4079) como JSON versión 2 (`renderFicha`, `onFichaReceived` del cliente):
 * - `atributos`: cada uno (`forca`, `agilidade`, `vitalidade`, `inteligencia`, `destreza`, `sorte`) con su `base`, su `total` y de
 *   dónde sale lo de más;
 * - `derivados`: `atk`, `hit`, `crit`, `flee`, `fleePerfeita`, `aspd` (el número que se ve, no milisegundos) y `metades`;
 * - `gerais`: `{chave, unidade, valor}`, entre ellos `ataquesPorSegundo` (los golpes normales por segundo con la velocidad de ahora:
 *   con las pociones, los buffs y el Codex), `regenHp` y `regenSp`.
 *
 * La app ya recibe del servidor el HIT, la esquiva, el crítico y la velocidad (ZC_STATUS), pero no los golpes por segundo de verdad: con
 * la ficha, el diagnóstico dice en qué no coincide su cálculo con el del juego ([diferencias]), y cuando el servidor no da la velocidad
 * de ataque (o da una de menos de 100 ms, que la app descarta) se toma la de la ficha en vez de estimarla por AGI y DES ([amotionMs]).
 */
data class FichaDelJuego(
    /** FUE, AGI, VIT, INT, DES y SUE totales (con el equipo y los buffs), en ese orden; null si no vino alguno. */
    val atributos: List<Int>?,
    val hit: Int?,
    val flee: Int?,
    val critico: Int?,
    /** La velocidad de ataque como la muestra el juego (190 = un golpe cada 0,2 s). */
    val aspd: Int?,
    /** Golpes normales por segundo con la velocidad de ahora. */
    val golpesPorSegundo: Double?,
    val regenHpSeg: Double?,
    val regenSpSeg: Double?,
) {
    /** El retraso de la ventana de estado que corresponde a [aspd] ((200 − ASPD) × 10 ms), para el cálculo; null sin ASPD. */
    val amotionMs: Int? get() = aspd?.takeIf { it in 1..199 }?.let { (200 - it) * 10 }

    /**
     * Lo que no coincide con lo que calcula la app para el mismo personaje ([yo], ya con sus buffs y maestrías), en palabras. Vacío si todo
     * coincide. Los golpes por segundo difieren si se van más de un 5 %; lo demás, en cuanto no es igual.
     */
    fun diferencias(yo: Luchador): List<String> = buildList {
        fun cmp(nombre: String, juego: Int?, app: Int) { if (juego != null && juego != app) add("$nombre $juego (la app $app)") }
        golpesPorSegundo?.takeIf { it > 0 }?.let { g ->
            val app = 1.0 / yo.intervaloSeg
            if (kotlin.math.abs(app - g) > g * 0.05) add("golpes por segundo %.2f (la app %.2f)".format(g, app))
        }
        cmp("HIT", hit, yo.hit)
        cmp("FLEE", flee, yo.flee)
        critico?.let { c -> if (kotlin.math.abs(c - yo.criticoPct) >= 1.0) add("CRIT $c (la app ${yo.criticoPct.toInt()})") }
        atributos?.let { a ->
            val b = yo.atributos
            listOf(b.str, b.agi, b.vit, b.int, b.dex, b.luk).forEachIndexed { i, v -> cmp(Atributos.NOMBRES_DEL_JUEGO[i], a[i], v) }
        }
    }

    companion object {
        const val CZ = 4095
        const val ZC = 4079
        /** Cada cuánto se pide cazando (la ficha cambia con el equipo, el nivel y los buffs). */
        const val CADA_MS = 30 * 60_000L
        /** El parámetro con la velocidad de ataque de la ficha (el retraso en ms, como «ASPD»), para [Luchador.armar]. */
        const val PARAMETRO_ASPD = "ASPD ficha"
        /** Lo que se suma a [Luchador.fuente] cuando la velocidad salió de la ficha (ya trae los buffs, como la del servidor). */
        const val FUENTE = " · velocidad de la ficha"

        private val ATRIBUTOS = listOf("forca", "agilidade", "vitalidade", "inteligencia", "destreza", "sorte")

        /** El pedido: el número del paquete, sin cuerpo (como el cliente). */
        fun pedir(): ByteArray = Escritor(2).u16(CZ).bytes()

        /** Lee la ficha; null si no es la versión 2 o le faltan los atributos o los derivados (como el cliente, que la descarta). */
        fun leer(texto: String): FichaDelJuego? {
            val j = try { JSONObject(texto) } catch (e: Exception) { return null }
            if (j.optInt("v") != 2) return null
            val atr = j.optJSONObject("atributos") ?: return null
            val der = j.optJSONObject("derivados") ?: return null
            fun entero(o: JSONObject?, k: String): Int? = o?.optDouble(k, Double.NaN)?.takeIf { it.isFinite() }?.toInt()
            val atributos = ATRIBUTOS.map { entero(atr.optJSONObject(it), "total") }.takeIf { l -> l.all { it != null } }?.map { it!! }
            val gerais = HashMap<String, Double>()
            j.optJSONArray("gerais")?.let { a ->
                for (i in 0 until a.length()) {
                    val g = a.optJSONObject(i) ?: continue
                    val v = g.optDouble("valor", Double.NaN)
                    if (v.isFinite()) gerais[g.optString("chave")] = v
                }
            }
            return FichaDelJuego(atributos, entero(der, "hit"), entero(der, "flee"), entero(der, "crit"), entero(der, "aspd"),
                gerais["ataquesPorSegundo"], gerais["regenHp"], gerais["regenSp"])
        }

        /** La última de cada personaje (por su nombre). */
        private val deCadaUno = java.util.concurrent.ConcurrentHashMap<String, FichaDelJuego>()

        fun guardar(nombre: String, ficha: FichaDelJuego) { if (nombre.isNotBlank()) deCadaUno[nombre] = ficha }
        fun de(nombre: String?): FichaDelJuego? = nombre?.let { deCadaUno[it] }
        fun olvidarTodo() = deCadaUno.clear()
    }
}
