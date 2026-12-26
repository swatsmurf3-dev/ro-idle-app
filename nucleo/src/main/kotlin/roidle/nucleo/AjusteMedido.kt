package roidle.nucleo

import org.json.JSONObject

/**
 * El daño de cada habilidad, el del golpe básico y el que te quitan los monstruos, corregidos con lo que se ve en el juego (v1.192 y
 * v1.193). El motor calcula con las fórmulas del juego; aquí se compara, en el mapa de ahora y contra los monstruos que caza, lo que
 * muestra cada uso o golpe (la observación de combate: daño mostrado entre impactos, fallos incluidos) con lo que calcula el motor para
 * ese mismo uso o golpe, y el cociente corrige los cálculos ([Luchador.habExtra], [Luchador.basicoMedido], [Luchador.recibidoMedido]).
 *
 * Con cuidado: hacen falta [MIN_IMPACTOS]; el factor se acerca a 1 con pocas muestras ([PESO_PREVIO] «virtuales» en 1) y queda entre
 * [MINIMO] y [MAXIMO]. Esconjurar no se ajusta (mata o no; no muestra daño).
 */
object AjusteMedido {
    const val MIN_IMPACTOS = 30L
    const val PESO_PREVIO = 60.0
    const val MINIMO = 0.5
    const val MAXIMO = 2.0
    /** Claves de lo que no es una habilidad. */
    const val BASICO = -1
    const val RECIBIDO = -2

    data class Factor(val skill: Int, val factor: Double, val impactos: Long, val medido: Double, val calculado: Double, val llegan: Double = 1.0) {
        fun texto(nombre: String): String = "$nombre ×%.2f (medido %,.0f contra %,.0f calculado, %d)".format(factor, medido, calculado, impactos) +
            (if (llegan < 0.95) " · llegan %.0f%% de los lanzamientos".format(llegan * 100) else "")
    }

    /** Lo sumado de una clave: daño, impactos y lanzamientos empezados (v1.199). */
    data class Suma(val dano: Long, val impactos: Long, val inicios: Long = 0) {
        operator fun minus(o: Suma) = Suma(dano - o.dano, impactos - o.impactos, inicios - o.inicios)
    }

    /** Lo sumado de cada clave ([BASICO], [RECIBIDO] o el id de la habilidad) en [mapa]: daño, impactos e inicios. */
    fun totales(observado: JSONObject?, mapa: String): Map<Int, Suma> {
        val filas = observado?.optJSONArray("filas") ?: return emptyMap()
        val base = mapa.substringBefore('@').removeSuffix(".gat")
        val out = HashMap<Int, Suma>()
        for (i in 0 until filas.length()) {
            val x = filas.optJSONObject(i) ?: continue
            if (x.optString("mapa") != base) continue
            val clave = when (x.optString("sentido")) {
                "propio" -> x.optInt("id").takeIf { it > 0 }
                "ataque básico propio" -> BASICO
                "ataque básico recibido" -> RECIBIDO
                else -> null
            } ?: continue
            // Los inicios llegan en su propia fila (sin impactos): también cuentan.
            if (x.optLong("impactos") <= 0 && x.optLong("inicios") <= 0) continue
            val a = out[clave] ?: Suma(0, 0, 0)
            out[clave] = Suma(a.dano + x.optLong("dano"), a.impactos + x.optLong("impactos"), a.inicios + x.optLong("inicios"))
        }
        return out
    }

    /**
     * Los factores de [yo] (sus números SIN ajuste y como está, con los buffs que tiene puestos: [Buffs.comoEsta]) en [mapa], contra los monstruos que no ignora ([evitar]), con lo sumado en [medido]
     * (daño e impactos por clave; ver [totales]). [spMax]: su SP máximo, para saber con qué habilidades hiere a cada uno ([MotorDeCaza.hiere]).
     */
    fun factores(yo: Luchador, habilidades: List<HabilidadOfensiva>, medido: Map<Int, Suma>, mapa: String, datos: DatosDelJuego,
                 evitar: Set<Int> = emptySet(), spMax: Int = 0): List<Factor> {
        val t = datos.combate ?: return emptyList()
        val base = mapa.substringBefore('@').removeSuffix(".gat")
        val spawn = datos.mapas[base]?.spawn.orEmpty().mapNotNull { (id, n) -> datos.monstruo(id, base)?.takeIf { !it.jefe && it.id !in evitar }?.let { it to n } }
        if (spawn.isEmpty()) return emptyList()
        val total = spawn.sumOf { it.second }.toDouble()
        val peleas = spawn.map { (m, n) -> MotorDeCaza.pelea(yo, m, t, 1.0, 100) { 0 } to n / total }
        // Lo que pega se mide solo en los que ataca: al que no hiere, el bot no lo ataca y busca otro (v1.356, [MotorDeCaza.hiere]). Lo calculado,
        // igual (v1.362): antes contaban con daño 0. En la Mazmorra de la mina (F1), con arma neutra (30 de 110 son Nuvem Tóxica, Fantasma 3), el
        // factor del golpe básico llegaba a 1,35 a los 1.000 golpes (y a 1,375 con más) aunque pegara justo lo calculado, y valía en todos sus mapas.
        val hiere = spawn.filter { (m, _) -> MotorDeCaza.hiere(yo, m, habilidades, spMax, t) }
        val totalHiere = hiere.sumOf { it.second }.toDouble()
        val peleasQueHiere = if (hiere.size == spawn.size) peleas else hiere.map { (m, n) -> MotorDeCaza.pelea(yo, m, t, 1.0, 100) { 0 } to n / totalHiere }
        // El golpe básico medido son solo los golpes normales: la Golpe Trifecta Furiosa llega aparte, como habilidad #263. Desde la
        // v1.303 el golpe calculado la incluye (sale en lugar del golpe normal: el 70 % de los golpes del Monje), así que lo medido se
        // compara con el golpe normal sin ella (v1.304). Antes Draus medía 284 contra 898 y el factor bajaba hacia 0,5: la app creía
        // que pegaba un 3 a 5 % menos.
        val normal = if (yo.tripleAtaque != null && yo.probTriple > 0) yo.copy(tripleAtaque = null, probTriple = 0.0) else yo
        val peleasNormales by lazy { if (normal === yo) peleasQueHiere else hiere.map { (m, n) -> MotorDeCaza.pelea(normal, m, t, 1.0, 100) { 0 } to n / totalHiere } }
        return medido.mapNotNull { (clave, suma) ->
            val dano = suma.dano; val impactos = suma.impactos
            if (impactos < MIN_IMPACTOS || dano <= 0 || clave == 77) return@mapNotNull null
            val calculado = when (clave) {
                BASICO -> peleasNormales.sumOf { (p, w) -> p.danoPorGolpe * w }
                // Los que pegan (por golpe que te tiran, fallos incluidos).
                RECIBIDO -> peleas.filter { it.first.monstruo.ataca }.let { l -> val s = l.sumOf { it.second }
                    if (s <= 0) 0.0 else l.sumOf { (p, w) -> MotorDeCaza.teAcierta(yo, p.monstruo) * MotorDeCaza.golpeSuyo(yo, p.monstruo) * w } / s }
                else -> habilidades.firstOrNull { it.id == clave }
                    ?.let { h -> peleasQueHiere.sumOf { (p, w) -> EstrategiaDeHabilidades.danoPorUso(yo, p, h, t) * w } } ?: 0.0
            }
            if (calculado <= 0 || calculado.isNaN()) return@mapNotNull null
            // Los lanzamientos que no llegan (v1.199): una habilidad con carga (Rastrear el Objetivo, 1,8 s) se corta si otro del grupo mata
            // al monstruo antes; Stravline empezó 8.332 y pegaron 3.377. Ese tiempo se pierde: el daño medio es por lanzamiento empezado.
            val llegan = if (clave > 0 && suma.inicios > impactos) impactos.toDouble() / suma.inicios else 1.0
            val medio = dano.toDouble() / impactos * llegan
            val f = (1 + (medio / calculado - 1) * impactos / (impactos + PESO_PREVIO)).coerceIn(MINIMO, MAXIMO)
            Factor(clave, f, impactos, medio, calculado, llegan)
        }.sortedBy { it.skill }
    }

    /** [yo] con los factores aplicados (los de habilidades multiplican lo que ya hubiera en [Luchador.habExtra]). */
    fun aplicar(yo: Luchador, factores: Map<Int, Double>): Luchador {
        if (factores.isEmpty()) return yo
        val hab = factores.filterKeys { it > 0 }
        return yo.copy(habExtra = yo.habExtra + hab.mapValues { (k, v) -> v * (yo.habExtra[k] ?: 1.0) },
            basicoMedido = yo.basicoMedido * (factores[BASICO] ?: 1.0), recibidoMedido = yo.recibidoMedido * (factores[RECIBIDO] ?: 1.0))
    }
}

/**
 * Lo aprendido de un personaje, por ventanas (v1.193): la observación de combate se suma toda la conexión, así que solo cuenta lo de
 * después del último cambio de mapa o de monstruos ignorados (si no, se mezclaban monstruos de otro filtro). Lo aprendido se queda
 * (y se guarda: [aTexto]/[desdeTexto]) y se actualiza con cada ventana que tenga muestra suficiente.
 */
class MedidorDeCombate {
    @Volatile var factores: Map<Int, Double> = emptyMap()
        private set
    @Volatile var texto: String = ""
        private set
    private var firma: String? = null
    private var inicio: Map<Int, AjusteMedido.Suma> = emptyMap()

    /** true si aprendió algo nuevo. */
    fun actualizar(yo: Luchador, habilidades: List<HabilidadOfensiva>, observado: JSONObject?, mapa: String, datos: DatosDelJuego,
                   evitar: Set<Int>, nombre: (Int) -> String, spMax: Int = 0): Boolean {
        val ahora = AjusteMedido.totales(observado, mapa)
        val f = mapa.substringBefore('@') + "|" + evitar.sorted().joinToString(",")
        // Otra ventana: otro mapa, otro filtro o la observación empezó de nuevo (reconexión).
        if (f != firma || ahora.any { (k, v) -> v.impactos < (inicio[k]?.impactos ?: 0L) || v.inicios < (inicio[k]?.inicios ?: 0L) }) { firma = f; inicio = ahora; return false }
        val ventana = ahora.mapValues { (k, v) -> v - (inicio[k] ?: AjusteMedido.Suma(0, 0, 0)) }
        val nuevos = AjusteMedido.factores(yo, habilidades, ventana, mapa, datos, evitar, spMax)
        if (nuevos.isEmpty()) return false
        factores = factores + nuevos.associate { it.skill to it.factor }
        texto = nuevos.joinToString(" · ") { it.texto(when (it.skill) { AjusteMedido.BASICO -> "Golpe básico"; AjusteMedido.RECIBIDO -> "Daño recibido"; else -> nombre(it.skill) }) }
        return true
    }

    fun aTexto(): String = JSONObject().apply { factores.forEach { (k, v) -> put(k.toString(), v) } }.put("_texto", texto)
        .put("_v", VERSION).toString()

    /**
     * Lo guardado. Lo que pega (el golpe básico y las habilidades), si es de antes de la v1.355, no se usa: se midió sin contar los buffs del
     * Sacerdote ([Buffs.comoEsta]) o, antes de la v1.305, el golpe de un Monje contra el de la Golpe Trifecta Furiosa. Se vuelve a medir a los
     * [AjusteMedido.MIN_IMPACTOS] golpes. El daño recibido se queda.
     */
    fun desdeTexto(t: String?) {
        val o = t?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return
        val todo = o.keys().asSequence().mapNotNull { k -> k.toIntOrNull()?.let { it to o.optDouble(k, 1.0).coerceIn(AjusteMedido.MINIMO, AjusteMedido.MAXIMO) } }.toMap()
        val vale = o.optInt("_v", 0) >= VERSION
        factores = if (vale) todo else todo.filterKeys { it == AjusteMedido.RECIBIDO }
        texto = o.optString("_texto").let { x -> if (vale) x else x.split(" · ").filter { it.startsWith("Daño recibido ") }.joinToString(" · ") }
    }

    companion object {
        /**
         * La versión de lo guardado ([aTexto]): sube cuando cambia contra qué se compara lo que pega. La v1.305, el golpe normal de un Monje sin la
         * Trifecta; la v1.355, el personaje con los buffs que tiene puestos.
         */
        const val VERSION = 355
    }
}
