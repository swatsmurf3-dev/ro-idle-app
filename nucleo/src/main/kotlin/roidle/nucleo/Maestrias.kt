package roidle.nucleo

import kotlin.math.max

/**
 * Lo que las habilidades suman a tus números y el servidor no muestra en ATK/ASPD (pre-renovación):
 * - Pasivas, siempre: maestrías de arma (ATK que no reduce la DEF), Pericia en Armamento (ATK y HIT),
 *   Puño Firme, Ataque Doble (daga) y Recuperación de HP.
 * - Buffs, solo si el bot los usa (están en su lista de habilidades o de apoyo): Rapidez con Dos Manos
 *   y Adrenalina Pura (−30 % de retraso con su arma), Fuerza Violenta (+5 % de daño por nivel), Manejo
 *   Perfecto (sin castigo de tamaño) y Grito de Guerra (+4 STR).
 */
object Maestrias {
    // Ids del juego (pre-renovación).
    const val MAESTRIA_ESPADA = 2        // +4 ATK por nivel con espada de una mano o daga
    const val MAESTRIA_DOS_MANOS = 3     // +4 por nivel con espada de dos manos
    const val RECUPERAR_HP = 4           // cada 10 s: 5·nv + 0,2 %·nv del HP máximo
    const val ATAQUE_DOBLE = 48          // 5 % por nivel de golpe doble con daga
    const val MAESTRIA_LANZA = 55        // +4 por nivel con lanza
    const val RAPIDEZ_DOS_MANOS = 60     // buff: −30 % de retraso con espada de dos manos
    const val MAESTRIA_MAZA = 65         // +3 por nivel con maza
    const val PUNO_FIRME = 105           // +4 ATK
    const val PERICIA_ARMAMENTO = 107    // +2 ATK y +2 HIT por nivel, con cualquier arma
    const val ADRENALINA = 111           // buff: −30 % de retraso con hacha o maza
    const val MANEJO_PERFECTO = 112      // buff: 100 % a todos los tamaños
    const val FUERZA_VIOLENTA = 113      // buff: +5 % de daño por nivel
    const val MAESTRIA_KATAR = 134       // +3 por nivel con katar
    const val GRITO_DE_GUERRA = 155      // buff: +4 STR
    const val PUNO_DE_HIERRO = 259       // +3 por nivel con nudillos o puños

    private val CON_HACHA_O_MAZA = setOf("1hAxe", "2hAxe", "Mace", "2hMace")

    /** Retraso estimado sin buffs, para no contar dos veces uno que ya estaba activo cuando el servidor dio el ASPD. */
    private fun amotionSinBuff(yo: Luchador): Int {
        val a = yo.atributos
        return Luchador.amotionBase(yo.clase, yo.armaTipo).let { b -> max(AjustesDelJuego.AMOTION_MINIMA_MS, b - b * (4 * a.agi + a.dex) / 1000) }
    }

    /** Las pasivas que dependen del tipo de arma (para volver a calcularlas si se prueba otra arma). */
    private val DE_ARMA = setOf(MAESTRIA_ESPADA, MAESTRIA_DOS_MANOS, MAESTRIA_LANZA, MAESTRIA_MAZA, MAESTRIA_KATAR, PUNO_DE_HIERRO, ATAQUE_DOBLE, 511)

    /** El ATK de maestrías que da solo [arma] (Maestría en Espada con espada o daga, en Katar con katar…). */
    fun atkDeArma(arma: String, niveles: Map<Int, Int>): Int {
        fun nv(id: Int) = niveles[id] ?: 0
        return (if (arma == "1hSword" || arma == "Dagger") 4 * nv(MAESTRIA_ESPADA) else 0) +
            (if (arma == "2hSword") 4 * nv(MAESTRIA_DOS_MANOS) else 0) +
            (if (arma == "1hSpear" || arma == "2hSpear") 4 * nv(MAESTRIA_LANZA) else 0) +
            (if (arma == "Mace" || arma == "2hMace") 3 * nv(MAESTRIA_MAZA) else 0) +
            (if (arma == "Katar") 3 * nv(MAESTRIA_KATAR) else 0) +
            (if (arma == "Knuckle" || arma == "Fist") 3 * nv(PUNO_DE_HIERRO) else 0)
    }

    /** La probabilidad de golpe doble que da [arma] (Ataque Doble con daga; Reacción en Cadena con revólver). */
    fun dobleDeArma(arma: String, niveles: Map<Int, Int>): Double = when (arma) {
        "Dagger" -> 0.05 * (niveles[ATAQUE_DOBLE] ?: 0).coerceIn(0, 10)
        "Revolver" -> 0.05 * (niveles[511] ?: 0).coerceIn(0, 10) // Reacción en Cadena: estimación clásica
        else -> 0.0
    }

    /**
     * [niveles]: id → nivel aprendido. [usaElBot]: ids que el bot lanza (los buffs solo cuentan si están).
     */
    fun aplicar(yo: Luchador, niveles: Map<Int, Int>, usaElBot: Set<Int>): Luchador {
        fun nv(id: Int) = niveles[id] ?: 0
        val arma = yo.armaTipo
        var atk = 0
        var hit = 0
        val notas = ArrayList<String>()
        fun suma(id: Int, porNivel: Int, aplica: Boolean, nombre: String) {
            val n = nv(id); if (n <= 0 || !aplica) return
            atk += n * porNivel; notas += "$nombre +${n * porNivel} ATK"
        }
        suma(MAESTRIA_ESPADA, 4, arma == "1hSword" || arma == "Dagger", "Maestría en Espada")
        suma(MAESTRIA_DOS_MANOS, 4, arma == "2hSword", "Maestría a Dos Manos")
        suma(MAESTRIA_LANZA, 4, arma == "1hSpear" || arma == "2hSpear", "Maestría en Lanza")
        suma(MAESTRIA_MAZA, 3, arma == "Mace" || arma == "2hMace", "Maestría en Maza")
        suma(MAESTRIA_KATAR, 3, arma == "Katar", "Maestría en Katar")
        suma(PUNO_DE_HIERRO, 3, arma == "Knuckle" || arma == "Fist", "Puño de Hierro")
        suma(PUNO_FIRME, 4, true, "Puño Firme")
        if (nv(PERICIA_ARMAMENTO) > 0) { atk += 2 * nv(PERICIA_ARMAMENTO); hit += 2 * nv(PERICIA_ARMAMENTO); notas += "Pericia en Armamento +${2 * nv(PERICIA_ARMAMENTO)} ATK/HIT" }
        val doble = when {
            arma == "Dagger" -> 0.05 * nv(ATAQUE_DOBLE).coerceIn(0, 10)
            arma == "Revolver" -> 0.05 * nv(511).coerceIn(0, 10) // Reacción en Cadena: estimación clásica
            else -> 0.0
        }
        if (doble > 0) notas += (if (arma == "Revolver") "Reacción en Cadena (estimada)" else "Ataque Doble") + " ${(doble * 100).toInt()}%"
        val cura = if (nv(RECUPERAR_HP) > 0) nv(RECUPERAR_HP) * (5 + yo.hpMax * 0.002) / 10.0 else 0.0
        if (cura > 0) notas += "Recuperación de HP +%.1f HP/s".format(cura)

        var amotion = yo.amotionMs
        val sinBuff = amotionSinBuff(yo)
        // «servidor · arma de referencia» también viene del servidor.
        val yaRapido = yo.fuente.startsWith("servidor") && amotion <= sinBuff * 0.8
        val acelera = (nv(RAPIDEZ_DOS_MANOS) > 0 && RAPIDEZ_DOS_MANOS in usaElBot && arma == "2hSword") ||
            (nv(ADRENALINA) > 0 && ADRENALINA in usaElBot && arma in CON_HACHA_O_MAZA)
        if (acelera && !yaRapido) { amotion = max(AjustesDelJuego.AMOTION_MINIMA_MS, (amotion * 0.7).toInt()); notas += "ataque 30% más rápido (buff)" }
        val mult = if (nv(FUERZA_VIOLENTA) > 0 && FUERZA_VIOLENTA in usaElBot) 1 + 0.05 * nv(FUERZA_VIOLENTA) else 1.0
        if (mult > 1) notas += "Fuerza Violenta +${((mult - 1) * 100).toInt()}% daño"
        val perfecto = nv(MANEJO_PERFECTO) > 0 && MANEJO_PERFECTO in usaElBot
        if (perfecto) notas += "Manejo Perfecto"
        val grito = if (nv(GRITO_DE_GUERRA) > 0 && GRITO_DE_GUERRA in usaElBot) 4 else 0
        if (grito > 0) notas += "Grito de Guerra +4 STR"

        return yo.copy(
            atkStatus = yo.atkStatus + grito, hit = yo.hit + hit, amotionMs = amotion,
            atkMaestria = yo.atkMaestria + atk, multDano = yo.multDano * mult,
            atkMaestriaArma = yo.atkMaestriaArma + atkDeArma(arma, niveles),
            nivelesPasivos = yo.nivelesPasivos + niveles.filterKeys { it in DE_ARMA },
            aceleraCon = yo.aceleraCon + (if (nv(RAPIDEZ_DOS_MANOS) > 0 && RAPIDEZ_DOS_MANOS in usaElBot) setOf("2hSword") else emptySet()) +
                (if (nv(ADRENALINA) > 0 && ADRENALINA in usaElBot) CON_HACHA_O_MAZA else emptySet()),
            sinCastigoDeTamano = yo.sinCastigoDeTamano || perfecto, dobleGolpe = max(yo.dobleGolpe, doble),
            curaExtraSeg = yo.curaExtraSeg + cura, notasHabilidades = yo.notasHabilidades + notas,
        )
    }

    /** Lo que el bot lanza según su config: su lista de habilidades y la de apoyo. */
    fun queUsaElBot(config: org.json.JSONObject?): Set<Int> {
        config ?: return emptySet()
        val out = HashSet<Int>(EditarConfig.skillsDe(config))
        config.optJSONObject("suporte")?.optJSONArray("lista")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { o -> o.optInt("skillId", o.optInt("id", 0)).takeIf { it > 0 }?.let { out += it } }
        }
        config.optJSONObject("skills")?.optJSONObject("porSkill")?.keys()?.forEach { k -> k.toIntOrNull()?.let { out += it } }
        return out
    }
}
