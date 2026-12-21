package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Lo que el servidor midió de la caza de cada personaje en cada mapa (v1.316): la «Caça medida» del juego («Sua EXP/h», «Seu zeny/h»,
 * «Seus mapas» en el Mapa de Caza). Llega dentro del catálogo de mapas (`cacaMedida`, versión 3), que la app ya pide al entrar y cada
 * 30 min (el cliente la pide suelta, con CZ_RAGIDLE_CACA_MEDIDA (4020), solo mientras «Explorar» prueba mapas, y la app no explora: mueve al
 * personaje). Se lee como el cliente (`lerBlocoDaCacaMedida`):
 * - `medida`: por mapa, `[minutos, fichaAtual, expBasePorHora, expClassePorHora, zenyPorHora, pocoesPorHora, mortes, mortesPorHora,
 *   abatesPorHora]`; `fichaAtual` es 1 si se midió con el equipo de ahora;
 * - `risco`: el sello de cada mapa con el equipo de ahora, en el orden de los mapas del catálogo (`g`, cuántos golpes del peor monstruo
 *   aguanta; `l`, una letra por mapa: `s` Seguro, `c` Cuidado, `a` Arriesgado; `n`, cuántos mapas);
 * - `limites`: desde cuántos golpes es Seguro (7) y Cuidado (4).
 *
 * El servidor mide también lo que la app no ve: el rato en el navegador, la hora que sigue cazando sin conexión. Por eso la app lo usa
 * para elegir mapa ([Medicion.paraElegir]) y no solo lo que midió ella.
 */
class CazaMedida(
    val porMapa: Map<String, Medicion>,
    val riesgo: Map<String, Sello>,
    val seguroDesde: Int = 7,
    val cuidadoDesde: Int = 4,
) {
    data class Medicion(
        val minutos: Double,
        /** Medido con el equipo de ahora (`fichaAtual`). */
        val equipoActual: Boolean,
        val expBaseHora: Double,
        val expClaseHora: Double,
        val zenyHora: Double,
        val pocionesHora: Double,
        val muertes: Double,
        val muertesHora: Double,
        val abatesHora: Double,
    ) {
        /**
         * Si sirve para elegir mapa: con el equipo de ahora y al menos [MINUTOS_PARA_ELEGIR] minutos (en menos, una racha de monstruos
         * o una muerte pesan demasiado). Con otro equipo, lo medido es de otro personaje.
         */
        fun paraElegir(): Boolean = equipoActual && minutos >= MINUTOS_PARA_ELEGIR && expBaseHora > 0
    }

    /** El sello del servidor: [golpes] del peor monstruo del mapa que aguanta con el equipo de ahora. */
    data class Sello(val golpes: Int, val tipo: Tipo)

    enum class Tipo(val letra: Char, val texto: String) {
        SEGURO('s', "Seguro"), CUIDADO('c', "Cuidado"), ARRIESGADO('a', "Arriesgado");

        companion object { fun de(letra: Char): Tipo? = entries.firstOrNull { it.letra == letra } }
    }

    fun medicion(mapa: String): Medicion? = porMapa[mapa]

    /** Lo medido de [mapa] si sirve para elegir ([Medicion.paraElegir]); si no, null. */
    fun paraElegir(mapa: String): Medicion? = porMapa[mapa]?.takeIf { it.paraElegir() }

    fun sello(mapa: String): Sello? = riesgo[mapa]

    val vacia: Boolean get() = porMapa.isEmpty() && riesgo.isEmpty()

    companion object {
        /** Lo mínimo medido para elegir con lo del servidor: 20 min, como la ventana con la que la app mide lo suyo. */
        const val MINUTOS_PARA_ELEGIR = 20.0

        /** Desde cuántos minutos medidos pesa del todo ([PESO_MAXIMO]); antes, en proporción. */
        const val MINUTOS_PARA_CONFIAR = 60.0

        /**
         * Cuánto pesa lo medido por el servidor frente a lo que calcula la app, como mucho. No del todo: el servidor no dice si se midió
         * cazando solo o en grupo, ni con qué gente en el canal, y el cálculo ya lleva lo que la app midió ella.
         */
        const val PESO_MAXIMO = 0.6

        /** Lo medido corrige el cálculo entre la mitad y el doble (como [HistorialRendimiento]): más allá, es otra manera de cazar. */
        const val CORRIGE_HASTA = 2.0

        /** Lo último que mandó el servidor de cada personaje (por su nombre): cada cuenta lo recibe con su catálogo de mapas. */
        private val deCadaUno = java.util.concurrent.ConcurrentHashMap<String, CazaMedida>()

        fun guardar(nombre: String, medida: CazaMedida?) {
            if (nombre.isBlank()) return
            if (medida == null) deCadaUno.remove(nombre) else deCadaUno[nombre] = medida
        }

        fun de(nombre: String?): CazaMedida? = nombre?.let { deCadaUno[it] }

        /** Para las pruebas. */
        fun olvidarTodo() = deCadaUno.clear()

        /** Cuánto pesa [m] (0 si no sirve para elegir). */
        fun peso(m: Medicion?): Double =
            if (m == null || !m.paraElegir()) 0.0 else PESO_MAXIMO * minOf(1.0, m.minutos / MINUTOS_PARA_CONFIAR)

        /**
         * [r] (lo que calcula la app para un personaje que caza solo) con lo que midió el servidor de ese personaje en ese mapa: la EXP de
         * base y de clase, y las pociones, mezcladas según [peso]. El zeny y el botín no: el «zeny/h» del servidor no dice qué cuenta.
         * Sin medición que sirva, [r] tal cual.
         */
        fun ajustar(r: Rendimiento, m: Medicion?): Rendimiento {
            val w = peso(m)
            if (m == null || w <= 0.0) return r
            fun mezcla(calculado: Double, medido: Double): Double {
                if (calculado <= 0.0) return medido * w
                val tope = medido.coerceIn(calculado / CORRIGE_HASTA, calculado * CORRIGE_HASTA)
                return calculado * (1 - w) + tope * w
            }
            val exp = mezcla(r.expHora, m.expBaseHora)
            val expClase = if (m.expClaseHora > 0) mezcla(r.expClaseHora, m.expClaseHora) else r.expClaseHora * (exp / r.expHora.coerceAtLeast(1e-9))
            // Las pociones, con medio frasco de más en los dos lados, como las aprende la app ([MemoriaDeMapas]).
            val pociones = maxOf(0.0, r.pocionesHora * (1 - w) + m.pocionesHora * w)
            val precio = if (r.pocionesHora > 0) r.costoPocionesHora / r.pocionesHora else 0.0
            val nota = "Medido por el juego: %.0f min con este equipo, %s EXP/h (pesa %.0f%%).".format(m.minutos, entero(m.expBaseHora), w * 100)
            return r.copy(expHora = exp, expClaseHora = expClase, pocionesHora = pociones,
                costoPocionesHora = if (precio > 0) pociones * precio else r.costoPocionesHora, notas = r.notas + nota)
        }

        private fun entero(x: Double): String = "%,d".format(x.toLong()).replace(',', '.')

        /**
         * Lee el bloque `cacaMedida` (versión 3). [mapas] son los ids de los mapas del catálogo, en su orden (para el sello de cada uno).
         * null si no viene o es de otra versión.
         */
        fun leer(bloque: JSONObject?, mapas: List<String>): CazaMedida? {
            if (bloque == null || bloque.optInt("v") != 3) return null
            val porMapa = HashMap<String, Medicion>()
            bloque.optJSONObject("medida")?.let { m ->
                for (k in m.keys()) {
                    val a = m.optJSONArray(k) ?: continue
                    leerMedicion(a)?.let { porMapa[k] = it }
                }
            }
            val riesgo = HashMap<String, Sello>()
            bloque.optJSONObject("risco")?.let { r ->
                val g = r.optJSONArray("g"); val l = r.optString("l", ""); val n = r.optInt("n", -1)
                if (g != null && n == mapas.size && g.length() == n && l.length == n) {
                    for (i in 0 until n) {
                        val tipo = Tipo.de(l[i]) ?: continue
                        val golpes = g.optDouble(i, Double.NaN)
                        if (!golpes.isFinite()) continue
                        riesgo[mapas[i]] = Sello(maxOf(0, golpes.toInt()), tipo)
                    }
                }
            }
            val lim = bloque.optJSONObject("limites")
            val seguro = lim?.optDouble("seguro", 7.0)?.takeIf { it.isFinite() }?.toInt() ?: 7
            val cuidado = lim?.optDouble("cuidado", 4.0)?.takeIf { it.isFinite() }?.toInt() ?: 4
            return CazaMedida(porMapa, riesgo, seguro, cuidado)
        }

        /** Una medición: los 9 números en su orden; si falta alguno o no es un número, no vale (como el cliente). */
        fun leerMedicion(a: JSONArray): Medicion? {
            if (a.length() < 9) return null
            val v = DoubleArray(9) { i -> a.optDouble(i, Double.NaN) }
            if (v.any { !it.isFinite() }) return null
            return Medicion(v[0], v[1] == 1.0, v[2], v[3], v[4], v[5], v[6], v[7], v[8])
        }
    }
}
