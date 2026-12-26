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
    /** Sube con cada cambio de lo aprendido (v1.186): lo guardado del motor de caza no sirve si cambió. */
    @Volatile var version = 0
        private set
    data class Muestra(val ratio: Double, val jugadores: Int, val minutos: Double)

    class DeMapa {
        val muestras = ArrayList<Muestra>()
        /** Muertes en el mapa, que se olvidan solas con las horas cazando (en cualquier mapa: la mitad cada 6 h). */
        var muertes = 0.0
        /** Horas cazando en el mapa, que se olvidan al mismo ritmo que las muertes (como mucho [HORAS_MAX]). */
        var horas = 0.0
        /** ln(real/calculado) de EXP por abate, botín por abate y pociones por hora. */
        val extra = HashMap<Medida, ArrayList<Double>>()
        /**
         * Donde los monstruos tardan en volver (la Guarida de los Jefes; v1.243): cuánto se llevó cada uno de los demás del canal de los
         * que vuelven, respecto de lo que te llevas tú (1 = lo mismo), en cada medida ([medirReparto]).
         */
        val reparto = ArrayList<Double>()
    }

    /** Lo medido del reparto en un mapa ([reparto]): cuánto se lleva cada uno de los demás respecto de ti, y con cuántas medidas. */
    data class Reparto(val valor: Double, val muestras: Int)

    /** Lo que se mide además del ritmo de abates. */
    enum class Medida(val nombre: String) { EXP("EXP"), BOTIN("botín"), POCIONES("pociones") }

    private val mapas = HashMap<String, DeMapa>()
    /** Cuánto baja ln(ratio) por jugador (0 = la gente no afecta). */
    var porJugador = 0.004
        private set
    /**
     * Lo visto al elegir canal: jugadores del canal elegido y de todo el mapa (sumas que se van olvidando, la mitad en unas 14
     * veces). Con eso se estima el canal de los mapas a los que aún no se ha ido ([parteDelCanal]).
     */
    private var canalElegido = 0.0
    private var canalTotal = 0.0
    /** Lo mismo cuando se eligió el canal con más gente (v1.366; [parteConMasGente]): son partes distintas del mismo mapa. */
    private var canalConGente = 0.0
    private var canalConGenteTotal = 0.0

    companion object {
        /** Duda del punto de partida (en ln): ±35 %. */
        const val SIGMA_PREVIA = 0.35
        /** Ruido de cada medida de 5 min (en ln). */
        const val SIGMA_MEDIDA = 0.25
        const val MAX_MUESTRAS = 40
        /** El reparto de la Guarida (v1.243; [reparto]): lo de partida (1, lo mismo que tú) vale como 3 medidas, y queda entre 0,05 y 3. */
        const val REPARTO_PREVIA = 3.0
        const val REPARTO_MIN = 0.05
        const val REPARTO_MAX = 3.0
        /** Lo más que suman las horas de un mapa, que se olvidan la mitad cada 6 h (cazando ahí sin parar): 6 / ln 2 ≈ 8,7 h. */
        val HORAS_MAX = 6.0 / ln(2.0)
        /** Las horas cazando en un mapa sin morir con que deja de salir «te puede matar» (v1.247; [horasSinMorir]). */
        const val HORAS_SIN_MORIR = 1.0

        fun leer(t: String?): MemoriaDeMapas {
            val m = MemoriaDeMapas()
            if (t.isNullOrBlank()) return m
            try {
                val o = JSONObject(t)
                m.porJugador = o.optDouble("k", m.porJugador).takeIf { it.isFinite() } ?: m.porJugador
                o.optJSONArray("c")?.let { c ->
                    val e = c.optDouble(0, 0.0); val t = c.optDouble(1, 0.0)
                    if (e.isFinite() && t.isFinite() && e >= 0 && t >= e) { m.canalElegido = e; m.canalTotal = t }
                }
                o.optJSONArray("cg")?.let { c ->
                    val e = c.optDouble(0, 0.0); val t = c.optDouble(1, 0.0)
                    if (e.isFinite() && t.isFinite() && e >= 0 && t >= e) { m.canalConGente = e; m.canalConGenteTotal = t }
                }
                o.optJSONObject("mapas")?.let { ms ->
                    ms.keys().forEach { k ->
                        val x = ms.getJSONObject(k)
                        val d = DeMapa()
                        d.muertes = x.optDouble("muertes", 0.0).takeIf { it.isFinite() && it >= 0 } ?: 0.0; d.horas = x.optDouble("horas", 0.0).takeIf { it.isFinite() && it >= 0 } ?: 0.0
                        // Lo guardado por una versión de antes son horas de siempre (no se olvidaban): hasta lo más que suman ahora.
                        d.horas = d.horas.coerceAtMost(HORAS_MAX)
                        // Lo guardado por una versión vieja con un NaN se descarta (no se arrastra).
                        x.optJSONArray("m")?.let { a -> for (i in 0 until a.length()) a.optJSONArray(i)?.let {
                            val r = it.optDouble(0); val min = it.optDouble(2, 5.0)
                            if (r.isFinite() && r > 0 && min.isFinite()) d.muestras += Muestra(r, it.optInt(1), min)
                        } }
                        x.optJSONObject("x")?.let { xx -> Medida.values().forEach { md -> xx.optJSONArray(md.name)?.let { a ->
                            d.extra[md] = ArrayList((0 until a.length()).map { a.optDouble(it) }.filter { it.isFinite() })
                        } } }
                        x.optJSONArray("r")?.let { a -> for (i in 0 until a.length()) a.optDouble(i).takeIf { it.isFinite() && it > 0 }?.let { d.reparto += it } }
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
                .put("m", JSONArray().apply { d.muestras.forEach { s -> put(JSONArray().put(s.ratio).put(s.jugadores).put(s.minutos)) } })
                .put("x", JSONObject().apply { d.extra.forEach { (md, l) -> put(md.name, JSONArray().apply { l.forEach { put(it) } }) } })
                .apply { if (d.reparto.isNotEmpty()) put("r", JSONArray().apply { d.reparto.forEach { put(it) } }) })
        }
        return JSONObject().put("k", porJugador).put("c", JSONArray().put(canalElegido).put(canalTotal))
            .put("cg", JSONArray().put(canalConGente).put(canalConGenteTotal)).put("mapas", ms).toString()
    }

    /**
     * Al elegir canal: [elegido] jugadores en el canal al que fue, de [totalMapa] en todos los canales del mapa. [masGente] (v1.366): si
     * fue al de más gente (lo normal desde entonces) o al más vacío (la Guarida de los Jefes); cada uno aprende su parte.
     */
    @Synchronized
    fun canal(elegido: Int, totalMapa: Int, masGente: Boolean = false) {
        version++
        if (totalMapa <= 0 || elegido < 0 || elegido > totalMapa) return
        if (masGente) { canalConGente = canalConGente * 0.95 + elegido; canalConGenteTotal = canalConGenteTotal * 0.95 + totalMapa }
        else { canalElegido = canalElegido * 0.95 + elegido; canalTotal = canalTotal * 0.95 + totalMapa }
    }

    /**
     * Qué parte de la gente de un mapa suele haber en el canal más vacío: lo visto al elegir canal, empezando por
     * [Competencia.PARTE_INICIAL] como si se hubieran visto 40 jugadores así.
     */
    val parteDelCanal: Double
        @Synchronized get() = ((canalElegido + Competencia.PARTE_INICIAL * 40) / (canalTotal + 40)).coerceIn(0.05, 1.0)

    /**
     * Qué parte de la gente de un mapa suele haber en el canal con más gente de los que no están llenos (v1.366): lo visto al elegir
     * canal, empezando por [Competencia.PARTE_CON_MAS_GENTE] como si se hubieran visto 40 jugadores así.
     */
    val parteConMasGente: Double
        @Synchronized get() = ((canalConGente + Competencia.PARTE_CON_MAS_GENTE * 40) / (canalConGenteTotal + 40)).coerceIn(0.05, 1.0)

    /**
     * Olvida el ritmo medido de todos los mapas (y cuánto baja por jugador), sin tocar las muertes, las horas ni lo medido de EXP
     * y botín. Para cuando cambia cómo se calcula el tiempo entre abates: las medidas eran correcciones del cálculo viejo.
     */
    @Synchronized
    fun olvidarRitmo() {
        version++
        mapas.values.forEach { it.muestras.clear(); it.reparto.clear() }
        porJugador = 0.004
    }

    @Synchronized
    fun de(mapa: String): DeMapa? = mapas[mapa]
    val conocidos: Set<String> @Synchronized get() = mapas.keys.toSet()

    /** Una medida: [abatesReales] y [abatesCalculados] (sin calibración) por hora, con [jugadores] en el canal. */
    @Synchronized
    fun medir(mapa: String, abatesReales: Double, abatesCalculados: Double, jugadores: Int, minutos: Double) {
        version++
        // Un NaN o un infinito pasaba las comparaciones y envenenaba la creencia del mapa (y la elección de mapa) para siempre.
        if (!abatesReales.isFinite() || !abatesCalculados.isFinite() || !minutos.isFinite() || minutos <= 0) return
        if (abatesReales <= 0 || abatesCalculados <= 0) return
        val d = mapas.getOrPut(mapa) { DeMapa() }
        d.muestras += Muestra((abatesReales / abatesCalculados).coerceIn(0.1, 5.0), jugadores, minutos)
        while (d.muestras.size > MAX_MUESTRAS) d.muestras.removeAt(0)
        sumarHoras(d, minutos)
        ajustarPorJugador()
    }

    /**
     * Una medida del reparto donde los monstruos tardan en volver (la Guarida de los Jefes; v1.243): [real] abates por hora de verdad,
     * con [otros] jugadores más en el canal; [capacidad], los que harías solo sin esperar a que vuelvan; [oferta], los que vuelven por
     * hora de los que cazas. Si mataste bastante menos de lo que podrías (menos del 80 %), lo que faltó se lo llevaron los demás:
     * de real = oferta / (1 + otros × r) sale r, cuánto se lleva cada uno de ellos respecto de ti (como mucho 3; si te tocó todo, casi
     * nada). Devuelve r, o null si la medida no dice nada del reparto (solo en el canal, o matando lo que podrías): esa va a [medir].
     */
    @Synchronized
    fun medirReparto(mapa: String, real: Double, capacidad: Double, oferta: Double, otros: Int, minutos: Double): Double? {
        if (!real.isFinite() || !capacidad.isFinite() || !oferta.isFinite() || !minutos.isFinite()) return null
        if (real <= 0 || oferta <= 0 || otros <= 0 || minutos <= 0 || real >= capacidad * 0.8) return null
        version++
        val r = ((oferta / real - 1) / otros).coerceIn(REPARTO_MIN, REPARTO_MAX)
        val d = mapas.getOrPut(mapa) { DeMapa() }
        d.reparto += r
        while (d.reparto.size > MAX_MUESTRAS) d.reparto.removeAt(0)
        sumarHoras(d, minutos)
        return r
    }

    /**
     * Cuánto se lleva cada uno de los demás del canal de los monstruos que vuelven en [mapa], respecto de ti (v1.243): lo medido
     * ([medirReparto]) junto con lo de partida, lo mismo que tú (1), como si valiera [REPARTO_PREVIA] medidas. Null sin medidas.
     */
    @Synchronized
    fun reparto(mapa: String): Reparto? {
        val l = mapas[mapa]?.reparto?.takeIf { it.isNotEmpty() } ?: return null
        return Reparto((REPARTO_PREVIA + l.sum()) / (REPARTO_PREVIA + l.size), l.size)
    }

    /**
     * Horas cazando en [mapa] sin medida de ritmo (en grupo no se mide): cuentan para las muertes por hora. Sin esto, una
     * sola muerte en grupo dejaba el mapa descartado para siempre (las horas no subían nunca).
     */
    @Synchronized
    fun horasCazando(mapa: String, minutos: Double) {
        version++
        if (!minutos.isFinite() || minutos <= 0) return
        sumarHoras(mapas.getOrPut(mapa) { DeMapa() }, minutos)
    }

    /**
     * Las horas en ese mapa y, en todos, las muertes se olvidan un poco: un mapa descartado por una muerte no se vuelve a
     * cazar, así que si solo se olvidaran cazando ahí, quedaría descartado para siempre (aunque subas de nivel).
     * Las horas de cada mapa se olvidan igual que sus muertes (la mitad cada 6 h cazando): antes eran el total de siempre y las
     * muertes de ahora se repartían entre cientos de horas (dos muertes en la última hora, en un mapa de 100 h, daban menos de
     * 0,02 por hora y el mapa seguía «seguro»).
     */
    private fun sumarHoras(d: DeMapa, minutos: Double) {
        val f = Math.pow(0.5, minutos / 360.0)
        mapas.values.forEach { it.muertes *= f; it.horas *= f }
        d.horas += minutos / 60.0
    }

    /**
     * Tras morir en [mapa]: ¿se muere seguido ahí? Dos muertes recientes y más muertes por hora que [EleccionDeMapa.TOPE_MUERTES],
     * el mismo tope con que [EleccionDeMapa.decidir] descarta un mapa. Antes pedía 0,05 por hora: entre 0,02 y 0,05 la elección
     * de mapa lo descartaba, pero al revivir se volvía a él.
     */
    @Synchronized
    fun peligroso(mapa: String, simuladas: Double): Boolean {
        val d = mapas[mapa] ?: return false
        return d.muertes >= 1.5 && muertesPorHora(mapa, simuladas) > EleccionDeMapa.TOPE_MUERTES
    }

    /**
     * Olvida las muertes y las horas de todos los mapas (v1.200), sin tocar lo medido: para cuando la principal pasa a ser otro
     * personaje (otro perfil). Las muertes son de quien caza (su nivel, su equipo); el ritmo, la EXP, el botín y las pociones son
     * correcciones del cálculo, que ya cuenta al personaje. Las horas se van con las muertes: si no, las primeras muertes del nuevo
     * se repartían entre las horas del anterior.
     */
    @Synchronized
    fun olvidarMuertes() { version++; mapas.values.forEach { it.muertes = 0.0; it.horas = 0.0 } }

    /** Borra lo aprendido de [medida] en todos los mapas (p. ej. si cambió cómo se calcula). */
    @Synchronized
    fun olvidar(medida: Medida) { version++; mapas.values.forEach { it.extra.remove(medida) } }

    /** Una medida de EXP, botín o pociones: lo real entre lo que calculó el motor sin corregir. */
    @Synchronized
    fun medirExtra(mapa: String, medida: Medida, real: Double, calculado: Double) {
        version++
        if (!real.isFinite() || !calculado.isFinite() || real < 0 || calculado <= 0) return
        val r = (real / calculado).coerceIn(0.05, 20.0)
        val l = mapas.getOrPut(mapa) { DeMapa() }.extra.getOrPut(medida) { ArrayList() }
        l += ln(r)
        while (l.size > MAX_MUESTRAS) l.removeAt(0)
    }

    /**
     * El factor de [medida] para [mapa] y cuántas medidas lo respaldan. Jerárquico: el promedio de
     * todos los mapas (encogido hacia 1 con 2 medidas ficticias) es el punto de partida de cada mapa,
     * y lo medido en ese mapa lo mueve (pesa como 3 medidas el punto de partida). Así, si el servidor
     * da menos EXP que la wiki en todas partes, unos pocos mapas medidos corrigen también a los demás.
     */
    @Synchronized
    fun factor(mapa: String, medida: Medida): Pair<Double, Int> {
        val (suma, n) = deTodos(medida)
        if (n == 0) return 1.0 to 0
        val general = suma / (n + 2)
        val propias = mapas[mapa]?.extra?.get(medida).orEmpty()
        val f = (general * 3 + propias.sum()) / (3 + propias.size)
        return exp(f).coerceIn(0.1, 10.0) to n
    }

    /**
     * La suma y la cuenta de [medida] en todos los mapas, guardadas hasta que algo cambie (v1.186: el motor lo pide tres veces en cada
     * cálculo y antes juntaba en una lista nueva las medidas de todos los mapas cada vez).
     */
    private val deTodosGuardado = HashMap<Medida, Pair<Double, Int>>()
    private var versionDeTodos = -1

    private fun deTodos(medida: Medida): Pair<Double, Int> {
        if (versionDeTodos != version) { deTodosGuardado.clear(); versionDeTodos = version }
        return deTodosGuardado.getOrPut(medida) {
            var suma = 0.0; var n = 0
            for (d in mapas.values) d.extra[medida]?.let { l -> for (x in l) suma += x; n += l.size }
            suma to n
        }
    }

    @Synchronized
    fun murio(mapa: String) { version++; mapas.getOrPut(mapa) { DeMapa() }.muertes++ }

    /**
     * Las horas cazando en [mapa] sin morir ahí (v1.247): las recientes (se olvidan como las muertes), y 0 si ahí murió hace poco (media
     * muerte o más sin olvidar). Con [HORAS_SIN_MORIR] o más, el mapa no sale «te puede matar» ([MotorDeCaza], [CazaEnGrupo]).
     */
    @Synchronized
    fun horasSinMorir(mapa: String): Double = mapas[mapa]?.takeIf { it.muertes < 0.5 }?.horas ?: 0.0

    /**
     * Si alguien murió en [mapa] hace poco (v1.248): media muerte o más sin olvidar (una muerte se olvida a la mitad cada 6 h cazando). La
     * salida a un mini jefe «arriesgada» solo por las pociones no vuelve a un mapa así ([PlanDeFarmeo.TOPE_POCIONES_HORA]).
     */
    @Synchronized
    fun murioHacePoco(mapa: String): Boolean = (mapas[mapa]?.muertes ?: 0.0) >= 0.5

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

    /**
     * Las muertes por hora con que se elige el mapa (v1.200): con menos de dos muertes recientes, solo la simulación; desde la segunda,
     * también lo que pasó. Es el mismo criterio que [peligroso]: antes una sola muerte (un MVP, un tirón de la red) sacaba el mapa de la
     * elección unas 13 h, mientras que al revivir se volvía a él para irse a los 3 min.
     */
    @Synchronized
    fun muertesParaElegir(mapa: String, simuladas: Double): Double {
        val d = mapas[mapa] ?: return simuladas
        return if (d.muertes < 1.5) simuladas else muertesPorHora(mapa, simuladas)
    }
}

/**
 * Elige el mapa con lo aprendido: valor calculado × lo que rinde de verdad ese mapa, con los jugadores
 * de su canal más vacío. Si un mapa poco probado podría superar al mejor por más del [margenProbar],
 * propone probarlo un rato (explorar) en vez de quedarse con lo seguro.
 */
object EleccionDeMapa {
    /** [valor]: lo que rinde según el motor ya corregido con lo aprendido; [creencia]: su duda (para explorar). */
    data class Opcion(val mapa: String, val valor: Double, val creencia: MemoriaDeMapas.Creencia, val jugadores: Int, val muertesHora: Double) {
        val esperado: Double get() = valor
        val optimista: Double get() = valor * kotlin.math.exp(creencia.duda)
    }

    data class Decision(val mapa: String, val explorar: Boolean, val razon: String, val opciones: List<Opcion>)

    /** Muertes por hora por encima de las que un mapa no se elige (y tras morir dos veces en él, se cambia: [MemoriaDeMapas.peligroso]). */
    const val TOPE_MUERTES = 0.02

    /** Lo que se queda como mínimo en un mapa antes de cambiarlo por otro que rinde más: cada viaje corta la caza y las cuentas varían un poco. */
    const val ENTRE_CAMBIOS_MS = 30 * 60_000L
    /** Y si el otro rinde [MUCHO_MAS] veces lo de este (v1.357). */
    const val ENTRE_CAMBIOS_SI_MUCHO_MAS_MS = 10 * 60_000L
    const val MUCHO_MAS = 1.5

    /**
     * Lo que tiene que llevar en [actual] para cambiarlo por el que eligió [d] (v1.357): media hora o, si el otro rinde mucho más ([MUCHO_MAS]) o en este
     * ya no conviene cazar (no está entre las opciones), 10 min. Antes, siempre media hora: el grupo de GrinSluner la pasó entera en la Mazmorra de gremio
     * subterránea, con el Monasterio maldito (3) dándole más del doble.
     */
    fun espera(d: Decision, actual: String?): Long {
        val otro = d.opciones.firstOrNull { it.mapa == d.mapa } ?: return ENTRE_CAMBIOS_MS
        val aqui = d.opciones.firstOrNull { it.mapa == actual }
        return if (aqui == null || otro.esperado >= aqui.esperado * MUCHO_MAS) ENTRE_CAMBIOS_SI_MUCHO_MAS_MS else ENTRE_CAMBIOS_MS
    }

    /**
     * Las [n] mejores de [ordenadas] y la del mapa de [actual] aunque no llegue a ellas (v1.357): sin ella no se sabe cuánto se gana al cambiar, y se
     * cambiaba también por menos del margen.
     */
    fun <T> conLaDeAhora(ordenadas: List<T>, actual: String?, n: Int = 12, mapa: (T) -> String): List<T> =
        ordenadas.take(n) + ordenadas.drop(n).filter { mapa(it) == actual }

    /**
     * [nombre]: cómo se llama cada mapa en la razón (v1.330: el autopiloto pasa el nombre del juego; antes la razón decía el código,
     * «pruebo prt_fild08», y así salía en la propuesta «Cambiar de mapa» y en el Registro).
     */
    fun decidir(opciones: List<Opcion>, actual: String?, margenCambio: Double = 0.15, margenProbar: Double = 0.10, topeMuertes: Double = TOPE_MUERTES,
                nombre: (String) -> String = { it }): Decision? {
        val validas = opciones.filter { it.muertesHora <= topeMuertes && it.valor > 0 }.ifEmpty { return null }
        val mejor = validas.maxBy { it.esperado }
        val actualOp = validas.firstOrNull { it.mapa == actual }
        // Explorar: el más prometedor sin probar (menos de 2 medidas) que en lo optimista gana por el margen
        // al mejor ya medido (o al de ahora, si nada está medido).
        val conocido = validas.filter { it.creencia.muestras >= 2 }.maxByOrNull { it.esperado } ?: actualOp
        val probar = validas.filter { it.creencia.muestras < 2 && it.mapa != actual }.maxByOrNull { it.optimista }
        if (probar != null && conocido != null && probar.optimista > conocido.esperado * (1 + margenProbar))
            return Decision(probar.mapa, true, "pruebo ${nombre(probar.mapa)}: podría rendir hasta ${"%.0f".format((probar.optimista / conocido.esperado - 1) * 100)}% más que el mejor medido (aún sin medir)", validas)
        if (actualOp != null && mejor.esperado < actualOp.esperado * (1 + margenCambio))
            return Decision(actualOp.mapa, false, "me quedo: ningún mapa supera a este por más del ${"%.0f".format(margenCambio * 100)}%", validas)
        val gana = actualOp?.let { " (+${"%.0f".format((mejor.esperado / it.esperado - 1) * 100)}% contra el actual)" } ?: ""
        return Decision(mejor.mapa, false, "el mejor con lo medido: ${nombre(mejor.mapa)}$gana", validas)
    }
}
