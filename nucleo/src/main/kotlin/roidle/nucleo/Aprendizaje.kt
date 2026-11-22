package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Lo que el bot aprendió de cada mapa cazando de verdad: cuánto rinde frente al cálculo (abates
 * reales / calculados), con su margen de duda, cuánto baja con cada jugador más en el canal, y las
 * muertes por hora. Modelo: ln(real/calculado) = a(mapa) − k·jugadores + ruido; a(mapa) parte de la
 * calibración general y se afina con cada medida (normal-normal); k se ajusta con todas las medidas.
 */
class MemoriaDeMapas {
    data class Muestra(val ratio: Double, val jugadores: Int, val minutos: Double)

    class DeMapa {
        val muestras = ArrayList<Muestra>()
        var muertes = 0
        var horas = 0.0
    }

    private val mapas = HashMap<String, DeMapa>()
    /** Cuánto baja ln(ratio) por jugador (0 = la gente no afecta). */
    var porJugador = 0.004
        private set

    companion object {
        /** Duda del punto de partida (en ln): ±35 %. */
        const val SIGMA_PREVIA = 0.35
        /** Ruido de cada medida de 5 min (en ln). */
        const val SIGMA_MEDIDA = 0.25
        const val MAX_MUESTRAS = 40

        fun leer(t: String?): MemoriaDeMapas {
            val m = MemoriaDeMapas()
            if (t.isNullOrBlank()) return m
            try {
                val o = JSONObject(t)
                m.porJugador = o.optDouble("k", m.porJugador)
                o.optJSONObject("mapas")?.let { ms ->
                    ms.keys().forEach { k ->
                        val x = ms.getJSONObject(k)
                        val d = DeMapa()
                        d.muertes = x.optInt("muertes"); d.horas = x.optDouble("horas", 0.0)
                        x.optJSONArray("m")?.let { a -> for (i in 0 until a.length()) a.optJSONArray(i)?.let { d.muestras += Muestra(it.getDouble(0), it.getInt(1), it.optDouble(2, 5.0)) } }
                        m.mapas[k] = d
                    }
                }
            } catch (e: Exception) { /* memoria vieja o rota: se empieza de cero */ }
            return m
        }
    }

    @Synchronized
    fun aTexto(): String {
        val ms = JSONObject()
        mapas.forEach { (k, d) ->
            ms.put(k, JSONObject().put("muertes", d.muertes).put("horas", d.horas)
                .put("m", JSONArray().apply { d.muestras.forEach { s -> put(JSONArray().put(s.ratio).put(s.jugadores).put(s.minutos)) } }))
        }
        return JSONObject().put("k", porJugador).put("mapas", ms).toString()
    }

    @Synchronized
    fun de(mapa: String): DeMapa? = mapas[mapa]
    val conocidos: Set<String> @Synchronized get() = mapas.keys.toSet()

    /** Una medida: [abatesReales] y [abatesCalculados] (sin calibración) por hora, con [jugadores] en el canal. */
    @Synchronized
    fun medir(mapa: String, abatesReales: Double, abatesCalculados: Double, jugadores: Int, minutos: Double) {
        if (abatesReales <= 0 || abatesCalculados <= 0) return
        val d = mapas.getOrPut(mapa) { DeMapa() }
        d.muestras += Muestra((abatesReales / abatesCalculados).coerceIn(0.1, 5.0), jugadores, minutos)
        while (d.muestras.size > MAX_MUESTRAS) d.muestras.removeAt(0)
        d.horas += minutos / 60.0
        ajustarPorJugador()
    }

    @Synchronized
    fun murio(mapa: String) { mapas.getOrPut(mapa) { DeMapa() }.muertes++ }

    /** k con lo que varía dentro de cada mapa (cada mapa contra su propio promedio). */
    @Synchronized
    private fun ajustarPorJugador() {
        var num = 0.0; var den = 0.0
        mapas.values.forEach { d ->
            if (d.muestras.size < 2) return@forEach
            val pm = d.muestras.map { it.jugadores.toDouble() }.average()
            val lm = d.muestras.map { ln(it.ratio) }.average()
            d.muestras.forEach { s -> num += (s.jugadores - pm) * (ln(s.ratio) - lm); den += (s.jugadores - pm) * (s.jugadores - pm) }
        }
        if (den >= 50) porJugador = (-num / den).coerceIn(0.0, 0.03)
    }

    /** Lo que se cree del mapa: ratio esperado (real/calculado) con [jugadores], y su duda (en ln). */
    data class Creencia(val ratio: Double, val duda: Double, val muestras: Int) {
        /** Optimista: lo que podría rendir si la duda cae a su favor (para decidir si vale la pena probarlo). */
        val optimista: Double get() = ratio * exp(duda)
    }

    @Synchronized
    fun creencia(mapa: String, jugadores: Int, calibracionGeneral: Double): Creencia {
        val previa = ln(1.0 / calibracionGeneral.coerceIn(0.3, 3.0))
        val d = mapas[mapa]
        val n = d?.muestras?.size ?: 0
        val precision = 1 / (SIGMA_PREVIA * SIGMA_PREVIA) + n / (SIGMA_MEDIDA * SIGMA_MEDIDA)
        val suma = previa / (SIGMA_PREVIA * SIGMA_PREVIA) + (d?.muestras?.sumOf { ln(it.ratio) + porJugador * it.jugadores } ?: 0.0) / (SIGMA_MEDIDA * SIGMA_MEDIDA)
        val a = suma / precision
        return Creencia(exp(a - porJugador * jugadores), sqrt(1 / precision), n)
    }

    /**
     * Muertes por hora en [mapa]: lo que dice la simulación ([simuladas]) mezclado con lo que pasó de
     * verdad (como si la simulación valiera 2 horas de experiencia).
     */
    @Synchronized
    fun muertesPorHora(mapa: String, simuladas: Double): Double {
        val d = mapas[mapa] ?: return simuladas
        return (d.muertes + simuladas * 2) / (d.horas + 2)
    }
}

/**
 * Elige el mapa con lo aprendido: valor calculado × lo que rinde de verdad ese mapa, con los jugadores
 * de su canal más vacío. Si un mapa poco probado podría superar al mejor por más del [margenProbar],
 * propone probarlo un rato (explorar) en vez de quedarse con lo seguro.
 */
object EleccionDeMapa {
    data class Opcion(val mapa: String, val valorCalculado: Double, val creencia: MemoriaDeMapas.Creencia, val jugadores: Int, val muertesHora: Double) {
        val esperado: Double get() = valorCalculado * creencia.ratio
        val optimista: Double get() = valorCalculado * creencia.optimista
    }

    data class Decision(val mapa: String, val explorar: Boolean, val razon: String, val opciones: List<Opcion>)

    fun decidir(opciones: List<Opcion>, actual: String?, margenCambio: Double = 0.15, margenProbar: Double = 0.10, topeMuertes: Double = 0.02): Decision? {
        val validas = opciones.filter { it.muertesHora <= topeMuertes && it.valorCalculado > 0 }.ifEmpty { return null }
        val mejor = validas.maxBy { it.esperado }
        val actualOp = validas.firstOrNull { it.mapa == actual }
        // Explorar: el más prometedor sin probar (menos de 2 medidas) que en lo optimista gana por el margen
        // al mejor ya medido (o al de ahora, si nada está medido).
        val conocido = validas.filter { it.creencia.muestras >= 2 }.maxByOrNull { it.esperado } ?: actualOp
        val probar = validas.filter { it.creencia.muestras < 2 && it.mapa != actual }.maxByOrNull { it.optimista }
        if (probar != null && conocido != null && probar.optimista > conocido.esperado * (1 + margenProbar))
            return Decision(probar.mapa, true, "pruebo ${probar.mapa}: podría rendir hasta ${"%.0f".format((probar.optimista / conocido.esperado - 1) * 100)}% más que el mejor medido (aún sin medir)", validas)
        if (actualOp != null && mejor.esperado < actualOp.esperado * (1 + margenCambio))
            return Decision(actualOp.mapa, false, "me quedo: ningún mapa supera a este por más del ${"%.0f".format(margenCambio * 100)}%", validas)
        val gana = actualOp?.let { " (+${"%.0f".format((mejor.esperado / it.esperado - 1) * 100)}% contra el actual)" } ?: ""
        return Decision(mejor.mapa, false, "el mejor con lo medido: ${mejor.mapa}$gana", validas)
    }
}
