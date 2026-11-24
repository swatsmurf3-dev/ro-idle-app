package roidle.nucleo

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Habilidades de ataque que el motor sabe simular (pre-renovación): multiplicador de daño, golpes,
 * SP por nivel, elemento, tiempo de lanzamiento y espera. Las que no están aquí no se usan en el
 * cálculo (el bot puede tenerlas igual).
 */
data class HabilidadOfensiva(
    val id: Int,
    val nombre: String,
    val nivel: Int,
    val sp: Int,
    /** Daño físico: multiplicador sobre tu golpe normal. Mágico: golpes de MATK. */
    val multiplicador: Double,
    val magica: Boolean,
    /** Elemento del daño (índice de [TablasDeCombate.ELEMENTOS]); null = el del arma. */
    val elemento: Int?,
    /** Segundos de lanzamiento (antes de DEX) y de espera después. */
    val lanzamiento: Double,
    val espera: Double,
    /** Golpea a varios (Magnum Break, Bowling Bash): rinde más cuando vienen en grupo. */
    val area: Boolean = false,
    val hitExtra: Int = 0,
    /** Lanzamiento fijo (no lo baja la DEX). */
    val fijo: Double = 0.0,
    /** Recarga propia de la habilidad, distinta de espera global. */
    val recarga: Double = 0.0,
)

/** Una habilidad de ataque de la wiki (juego.json `habilidades`): números por nivel con los ajustes del servidor. */
class HabilidadWiki(val id: Int, val nombre: String, val clave: String, val magica: Boolean, val area: Boolean, val elemento: Int?, val niveles: List<IntArray>, val multiplicadores: List<Double>) {
    fun en(nivel: Int): HabilidadOfensiva? {
        if (niveles.isEmpty()) return null
        val i = (nivel - 1).coerceIn(0, niveles.lastIndex)
        val n = niveles[i]
        // n = [sp, golpes, lanzamiento ms, fijo ms, espera ms, recarga ms, hit extra]
        // El catálogo antiguo interpretó porcentajes con separador de miles (1.000%) como 1%.
        // Reparar solo los valores anómalos conocidos; conservar los ajustes normales del servidor.
        val original = multiplicadores[i]
        val corregido = if (original in 0.009..0.013 && clave in setOf("GS_TRACKING", "GS_RAPIDSHOWER", "GS_FULLBUSTER")) original * 1000.0 else original
        return HabilidadOfensiva(id, nombre, nivel, n[0], corregido, magica, elemento,
            n[2] / 1000.0, n[4] / 1000.0, area, n[6], n[3] / 1000.0, n[5] / 1000.0)
    }

    companion object {
        fun leer(id: Int, a: org.json.JSONArray): HabilidadWiki {
            val niv = a.optJSONArray(5) ?: org.json.JSONArray()
            val filas = (0 until niv.length()).mapNotNull { niv.optJSONArray(it) }
            return HabilidadWiki(
                id, a.optString(0), a.optString(1), a.optString(2) == "M", a.optInt(3) == 1, a.optInt(4, -1).takeIf { it >= 0 },
                filas.map { f -> intArrayOf(f.optInt(0), f.optInt(2), f.optInt(3), f.optInt(4), f.optInt(5), f.optInt(6), f.optInt(7)) },
                filas.map { it.optDouble(1, 1.0) },
            )
        }
    }
}

object TablaHabilidades {
    fun de(id: Int, nivel: Int, nombre: String, clave: String = ""): HabilidadOfensiva? {
        val lv = nivel.coerceIn(1, 10)
        fun h(mult: Double, sp: Int, magica: Boolean = false, elem: Int? = null, lanz: Double = 0.0, esp: Double = 0.0, area: Boolean = false, hit: Int = 0) =
            HabilidadOfensiva(id, nombre, lv, sp, mult, magica, elem, lanz, esp, area, hit)
        return when (clave.ifBlank { null } ?: CLAVES[id]) {
            "SM_BASH" -> h(1 + 0.3 * lv, if (lv <= 5) 8 else 15, hit = 5 * lv)
            "SM_MAGNUM" -> h(1 + 0.2 * lv, 30, elem = 3, esp = 2.0, area = true, hit = 10 * lv)
            "AC_DOUBLE" -> h(2 * (1 + 0.1 * lv), 12)
            "AC_SHOWER" -> h(0.75 + 0.05 * lv, 15, area = true)
            "MC_MAMMONITE" -> h(1 + 0.5 * lv, 5)
            "TF_POISON" -> h(1.0, 12, elem = 5)
            "KN_PIERCE" -> h(2 * (1 + 0.1 * lv), 7, hit = 5 * lv)
            "KN_BOWLINGBASH" -> h(1 + 0.4 * lv, 13 + lv, esp = 0.7, area = true)
            "KN_BRANDISHSPEAR" -> h(1 + 0.2 * lv, 12, esp = 1.0, area = true)
            "AS_SONICBLOW" -> h(3 + 0.5 * lv, 14 + 2 * lv, esp = 2.0)
            "AS_GRIMTOOTH" -> h(1 + 0.2 * lv, 3, area = true)
            "HT_BLITZBEAT" -> null
            "CR_SHIELDCHARGE" -> h(1 + 0.2 * lv, 10)
            "CR_HOLYCROSS" -> h(2 * (1 + 0.35 * lv), 10 + lv, elem = 6)
            "MO_FINGEROFFENSIVE" -> h(1 + 0.5 * lv, 10, lanz = 1.0, esp = 0.5)
            "BS_HAMMERFALL" -> null
            "MG_COLDBOLT" -> h(lv.toDouble(), 10 + 2 * lv, magica = true, elem = 1, lanz = 0.7 * lv, esp = 0.8 + 0.2 * lv)
            "MG_FIREBOLT" -> h(lv.toDouble(), 10 + 2 * lv, magica = true, elem = 3, lanz = 0.7 * lv, esp = 0.8 + 0.2 * lv)
            "MG_LIGHTNINGBOLT" -> h(lv.toDouble(), 10 + 2 * lv, magica = true, elem = 4, lanz = 0.7 * lv, esp = 0.8 + 0.2 * lv)
            "MG_SOULSTRIKE" -> h(((lv + 1) / 2).toDouble(), 10 + 2 * ((lv + 1) / 2), magica = true, elem = 8, lanz = 0.5, esp = 1.2)
            "MG_NAPALMBEAT" -> h(0.8 + 0.1 * lv, 9 + lv, magica = true, elem = 8, lanz = 1.0, esp = 1.0, area = true)
            "MG_FIREBALL" -> h(0.7 + 0.1 * lv, 25, magica = true, elem = 3, lanz = 1.5, esp = 1.5, area = true)
            "WZ_EARTHSPIKE", "SA_EARTHSPIKE" -> h(lv.toDouble(), 10 + 2 * lv, magica = true, elem = 2, lanz = 0.7 * lv, esp = 0.8 + 0.2 * lv)
            "WZ_JUPITEL" -> h((lv + 2).toDouble(), 15 + 2 * lv, magica = true, elem = 4, lanz = 2.0 + 0.5 * lv, esp = 0.5)
            "AL_HOLYLIGHT" -> h(1.25, 15, magica = true, elem = 6, lanz = 2.0, esp = 0.5)
            else -> null
        }
    }

    /** Ids del juego → clave (por si el bot no manda la clave). */
    private val CLAVES = mapOf(
        5 to "SM_BASH", 7 to "SM_MAGNUM", 46 to "AC_DOUBLE", 47 to "AC_SHOWER", 42 to "MC_MAMMONITE", 52 to "TF_POISON",
        56 to "KN_PIERCE", 62 to "KN_BOWLINGBASH", 57 to "KN_BRANDISHSPEAR", 136 to "AS_SONICBLOW", 137 to "AS_GRIMTOOTH",
        250 to "CR_SHIELDCHARGE", 253 to "CR_HOLYCROSS", 267 to "MO_FINGEROFFENSIVE",
        14 to "MG_COLDBOLT", 19 to "MG_FIREBOLT", 20 to "MG_LIGHTNINGBOLT", 13 to "MG_SOULSTRIKE", 11 to "MG_NAPALMBEAT", 17 to "MG_FIREBALL",
        90 to "WZ_EARTHSPIKE", 84 to "WZ_JUPITEL", 156 to "AL_HOLYLIGHT",
    )
}

/** Lo que el motor decide sobre las habilidades en un mapa. */
data class Estrategia(
    val usarHabilidades: Boolean,
    val habilidad: HabilidadOfensiva?,
    val razon: String,
    /** Segundos promedio para matar con solo ataque básico y con la estrategia elegida. */
    val segBasico: Double,
    val segConEstrategia: Double,
    val spPorHora: Double,
    /** Qué parte de los abates puede pagar tu SP (1 = todos). */
    val alcanzaSp: Double,
)

object EstrategiaDeHabilidades {
    /** Compatibilidad clásica de armas de fuego: solo se recomienda lo que puede usar el arma equipada. */
    fun compatible(yo: Luchador, h: HabilidadOfensiva): Boolean = ReglasHabilidades.compatibleArma(h.id, yo.armaTipo)

    /** Restricciones adicionales para la selección automática; no niega capacidades manuales del juego. */
    fun utilizable(yo: Luchador, h: HabilidadOfensiva, spMax: Int): Boolean =
        compatible(yo, h) && ReglasHabilidades.ataqueSimulable(h.id) && h.sp <= spMax &&
            (h.id == 77 || !h.magica || yo.matkMax > 0)

    fun tiempoUso(yo: Luchador, h: HabilidadOfensiva): Double =
        max(yo.intervaloSeg, h.lanzamiento * max(0.0, 1 - yo.atributos.dex / 150.0) + h.fijo + max(h.espera, h.recarga))

    /** SP que regeneras por segundo de pie (pre-renovación: 1 + SPmáx/100 + INT/6 cada 8 s). */
    fun regenSp(spMax: Int, int: Int): Double = (1 + spMax / 100.0 + int / 6.0) / 8.0

    /** Segundos que tarda una pelea si cada golpe es [h] (mientras alcance el SP). */
    fun pelea(yo: Luchador, p: Pelea, h: HabilidadOfensiva, t: TablasDeCombate): Pair<Double, Double> {
        val m = p.monstruo
        if (!compatible(yo, h) || !ReglasHabilidades.ataqueSimulable(h.id) || !ReglasHabilidades.objetivoValido(h.id, m))
            return Double.POSITIVE_INFINITY to Double.POSITIVE_INFINITY
        val tiempoUso = tiempoUso(yo, h)
        if (h.id == 77) {
            val usos = ReglasHabilidades.usosEsconjurar(yo, m, h.nivel, t)
            return usos * tiempoUso to usos * h.sp
        }
        val porUso: Double
        if (h.magica) {
            val matk = (yo.matkMin + yo.matkMax) / 2.0
            val elem = (h.elemento?.let { t.elemento(it, m.elemento, m.elementoNivel) } ?: 100) / 100.0
            porUso = max(1.0, matk * (100 - m.mdef.coerceIn(0, 99)) / 100.0 - m.int) * elem * h.multiplicador
        } else {
            // Reacción en Cadena mejora golpes normales, no multiplica Ráfaga/Desperado.
            val base = p.danoPorGolpe / max(0.05, p.aciertoPct / 100) / (if (yo.armaTipo == "Revolver") 1 + yo.dobleGolpe else 1.0)
            val acierto = min(0.95, p.aciertoPct / 100 + h.hitExtra / 100.0)
            val elemExtra = h.elemento?.let { t.elemento(it, m.elemento, m.elementoNivel) / max(1.0, t.elemento(0, m.elemento, m.elementoNivel).toDouble()) } ?: 1.0
            porUso = base * h.multiplicador * elemExtra * acierto
        }
        if (porUso <= 0.0) return Double.POSITIVE_INFINITY to Double.POSITIVE_INFINITY
        val usos = ceil(m.hp / porUso)
        return usos * tiempoUso to usos * h.sp
    }

    /**
     * Elige: solo ataque básico si los monstruos caen en 1–2 golpes o si ninguna habilidad ahorra al
     * menos el 3 % del tiempo con el SP que regeneras (el SP sin usar se pierde); si no, la que más ahorra.
     */
    fun elegir(yo: Luchador, peleas: List<Pair<Pelea, Double>>, habilidades: List<HabilidadOfensiva>, t: TablasDeCombate, spMax: Int, busquedaSeg: Double): Estrategia {
        val total = peleas.sumOf { it.second }.coerceAtLeast(0.0001)
        val segBasico = peleas.sumOf { it.first.segundos * it.second } / total
        val golpes = peleas.sumOf { it.first.golpes * it.second } / total
        if (golpes <= 2.2) return Estrategia(false, null, "Caen en ${"%.1f".format(golpes)} golpes: con ataque básico basta y no gastas SP.", segBasico, segBasico, 0.0, 1.0)
        val disponibles = habilidades.filter { utilizable(yo, it, spMax) }
        if (disponibles.isEmpty()) return Estrategia(false, null, "No tienes habilidades de ataque que el motor sepa simular.", segBasico, segBasico, 0.0, 1.0)
        val regen = regenSp(spMax, yo.atributos.int) * yo.regenSpMult
        var mejor: Estrategia? = null
        for (h in disponibles) {
            val porMonstruo = peleas.map { (p, w) ->
                val uso = pelea(yo, p, h, t)
                Triple(p, w, if (uso.first.isFinite() && uso.second.isFinite() && uso.first < p.segundos) uso else p.segundos to 0.0)
            }
            val segSkill = porMonstruo.sumOf { it.third.first * it.second } / total
            val spPorAbate = porMonstruo.sumOf { it.third.second * it.second } / total
            if (segSkill >= segBasico) continue
            // Lo que el SP alcanza a pagar: lo que regeneras en un ciclo (pelea + búsqueda) frente a lo que gasta.
            val ciclo = segSkill + busquedaSeg
            val alcanza = min(1.0, regen * ciclo / max(0.1, spPorAbate))
            val segEfectivo = alcanza * segSkill + (1 - alcanza) * segBasico
            val ahorro = (segBasico - segEfectivo) / segBasico
            val spHora = alcanza * spPorAbate * 3600 / (segEfectivo + busquedaSeg)
            // El SP que regeneras se pierde si no lo usas: cualquier ahorro de 3 % o más ya vale la pena.
            val e = Estrategia(ahorro >= 0.03, h, "", segBasico, segEfectivo, spHora, alcanza)
            if (mejor == null || e.segConEstrategia < mejor.segConEstrategia) mejor = e
        }
        val m = mejor ?: return Estrategia(false, null, "Tus habilidades no matan más rápido que el golpe normal aquí.", segBasico, segBasico, 0.0, 1.0)
        val ahorro = ((m.segBasico - m.segConEstrategia) / m.segBasico * 100).toInt()
        return if (m.usarHabilidades) m.copy(razon = "${m.habilidad!!.nombre} Nv ${m.habilidad.nivel} mata un $ahorro% más rápido" +
                if (m.alcanzaSp < 1) ": la usa cuando tiene SP (alcanza para el ${(m.alcanzaSp * 100).toInt()}% de los abates) y si no, golpe normal." else "; tu SP se recupera entre peleas.")
            else m.copy(usarHabilidades = false, segConEstrategia = m.segBasico, spPorHora = 0.0,
                razon = "Ataque básico: ${m.habilidad!!.nombre} ahorraría menos del 3% (tu SP no alcanza para más).")
    }
}
