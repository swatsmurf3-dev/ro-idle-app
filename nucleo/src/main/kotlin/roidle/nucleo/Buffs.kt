package roidle.nucleo

import kotlin.math.max

/**
 * Los buffs de apoyo en los cálculos (pre-renovación), los tuyos y los que te dan tus personajes del grupo.
 *
 * - Bendición: +nv a STR, DEX e INT. Aumentar Agilidad: +(2+nv) AGI. Gloria: +30 LUK. (Con eso cambian el
 *   ATK de atributos, el HIT, la esquiva, el crítico, el MATK y la velocidad de ataque.)
 * - Angelus: +5 % por nivel a la DEF de VIT. Impositio Manus: +5 ATK de arma por nivel.
 * - Kyrie Eleison: una barrera de (10 + 2·nv) % del HP máximo que el sacerdote vuelve a poner (al tanque).
 * - Magnificat: duplica la recuperación de SP.
 * - Del Herrero al grupo: Adrenalina Pura (−20 % de retraso con hacha o maza; −30 % el Herrero, ya está en
 *   [Maestrias]), Manejo Perfecto (sin castigo de tamaño) y Fuerza Violenta (+5 % de daño).
 * - Propios: Concentración (+(2+nv) % de AGI y DEX), Guardia automática (bloquea golpes, el escudo) y Amplificación Mística (el Gran
 *   Hechicero: +2 % de MATQ por nivel a todas sus magias; v1.374).
 *
 * Lo que el servidor ya muestra en tus números (ATK, HIT, ASPD, DEF de VIT…) incluye los buffs que tienes
 * puestos en ese momento: un buff activo que nadie te va a mantener se quita del cálculo, y uno que ya está
 * activo no se suma otra vez.
 *
 * El +25 de Impositio Manus llega sumado al ATK de la izquierda, el mismo número de los atributos, pero es ATK del arma (v1.355): en un
 * arco de 140, que se multiplica por sí mismo ([MotorDeCaza.golpe]), vale +76. Antes quedaba con el de los atributos.
 */
object Buffs {
    // Habilidades (id del juego).
    const val AUMENTAR_AGI = 29
    const val ANGELUS = 33
    const val BENDICION = 34
    const val CONCENTRACION = 45
    const val IMPOSITIO = 66
    const val KYRIE = 73
    const val MAGNIFICAT = 74
    const val GLORIA = 75
    const val GUARDIA = 249
    const val AMPLIFICACION_MISTICA = 366

    /** Icono de estado del juego (EFST) de cada habilidad. */
    val EFST = mapOf(ANGELUS to 9, BENDICION to 10, AUMENTAR_AGI to 12, IMPOSITIO to 15, KYRIE to 19, MAGNIFICAT to 20, GLORIA to 21,
        Maestrias.ADRENALINA to 23, Maestrias.MANEJO_PERFECTO to 24, Maestrias.FUERZA_VIOLENTA to 25, CONCENTRACION to 3, GUARDIA to 58,
        AMPLIFICACION_MISTICA to 113)
    private val NIVEL_MAX = mapOf(BENDICION to 10, AUMENTAR_AGI to 10, ANGELUS to 10, IMPOSITIO to 5, GLORIA to 5, CONCENTRACION to 10,
        AMPLIFICACION_MISTICA to 10)
    /** Los que cambian números que el servidor muestra (y por eso se quitan o no se repiten si ya están puestos). */
    private val SE_VEN = setOf(BENDICION, AUMENTAR_AGI, ANGELUS, IMPOSITIO, GLORIA, CONCENTRACION, AMPLIFICACION_MISTICA)
    private val BLOQUEO = doubleArrayOf(0.0, 0.05, 0.10, 0.14, 0.18, 0.21, 0.24, 0.26, 0.28, 0.29, 0.30)
    private val CON_HACHA_O_MAZA = setOf("1hAxe", "2hAxe", "Mace", "2hMace")

    /** Un buff que da alguien: nivel y si llega al grupo (o solo a sí mismo). */
    data class Dado(val nivel: Int, val alGrupo: Boolean)

    /** Lo que da un personaje con su bot: los buffs de su lista de apoyo (o de habilidades) que tiene aprendidos. */
    fun queDa(config: org.json.JSONObject?, niveles: Map<Int, Int>): Map<Int, Dado> {
        config ?: return emptyMap()
        val out = HashMap<Int, Dado>()
        config.optJSONObject("suporte")?.optJSONArray("lista")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { o ->
                val id = o.optInt("skillId", o.optInt("id", 0)); val nv = niveles[id] ?: 0
                if (id > 0 && nv > 0) out[id] = Dado(nv, o.optString("destino") == "grupo" && CatalogoDeApoyo.TABLA[id]?.alGrupo == true)
            }
        }
        // Propios que el bot lanza como habilidad (Concentración, Guardia automática…).
        Maestrias.queUsaElBot(config).forEach { id -> val nv = niveles[id] ?: 0; if (nv > 0 && id !in out) out[id] = Dado(nv, false) }
        return out
    }

    /**
     * Un personaje del grupo: [yo] ya con sus propios buffs ([propios]); [activos] los que tiene puestos ahora. [niveles]: sus habilidades
     * (v1.188: las lecciones de quien canta, los dúos que sabe, los espíritus del Espiritualista y lo que pide cada espíritu).
     */
    data class Persona(val nombre: String, val yo: Luchador, val da: Map<Int, Dado>, val activos: Map<Int, Int>, val tanque: Boolean, val spMax: Int = 0,
                       val niveles: Map<Int, Int> = emptyMap())

    const val CURAR = 28
    /** Como mucho una cura cada tanto (s). */
    const val SEG_POR_CURA = 1.5
    /** La parte de lo que cura alguien que le llega al tanque (también cura a los demás). */
    const val PARTE_AL_TANQUE = 0.7

    /**
     * Lo que cura alguien con Curar (v1.231): [porCura] HP cada cura, [spPorCura] el SP que cuesta, [spSeg] el SP que recupera por segundo y
     * [porSeg] las HP por segundo que sostiene.
     */
    data class Curas(val porCura: Double, val spPorCura: Double, val spSeg: Double, val porSeg: Double) {
        /** Lo limita el SP (casi siempre): no le alcanza para curar cada [SEG_POR_CURA] s. */
        val limitaSp: Boolean get() = porCura > 0 && porSeg < porCura / SEG_POR_CURA - 1e-9
    }

    /**
     * Lo que cura alguien con Curar (pre-renovación, como el motor del juego): cada cura da ((nivel + INT) / 8) × (4 + 8·nv) más su curación %
     * (piezas, cartas, runas y conjuntos: `bHealPower`) y cuesta 10 + 3·nv de SP más su costo de SP (Dança Cigana, piezas, cartas, runas);
     * como mucho una cada [SEG_POR_CURA] s y lo que alcance su SP: lo que recupera, con su SP máximo (y lo que suma lo que se prueba
     * ponerse), su INT, su Recuperação de SP y Magnificat. v1.231: antes no contaba nada de lo puesto: la Carta Lady Blanca (+30 % de
     * curación, +15 % de SP) no cambiaba lo que curaba.
     */
    fun curas(yo: Luchador, nv: Int, spMax: Int): Curas {
        if (nv <= 0) return Curas(0.0, 0.0, 0.0, 0.0)
        val base = ((yo.nivel + yo.atributos.int) / 8) * (4 + 8 * nv)
        val porCura = max(0, base + base * yo.efectos.curaPct / 100).toDouble()
        val sp = (10.0 + 3 * nv) * (100 + yo.spUsoPct + yo.efectos.spUsoPct).coerceAtLeast(0) / 100.0
        val spEf = yo.spCon(spMax).let { if (yo.spMaxPct != 0) it * (100 + yo.spMaxPct) / 100 else it }
        val spSeg = EstrategiaDeHabilidades.regenSp(spEf, yo.atributos.int) * yo.multRegenSp + EstrategiaDeHabilidades.regenSpHabilidad(yo.nivelRecuperarSp, spEf)
        val porSeg = if (sp <= 0.0) porCura / SEG_POR_CURA else minOf(porCura / SEG_POR_CURA, spSeg / sp * porCura)
        return Curas(porCura, sp, spSeg, porSeg)
    }

    /** HP por segundo que puede curar alguien con Curar ([curas]). */
    fun curaPorSegundo(yo: Luchador, nv: Int, spMax: Int): Double = curas(yo, nv, spMax).porSeg

    /** Tus propios buffs (solo): quita los activos que nadie mantiene y suma los que te pones tú. */
    fun propios(yo: Luchador, da: Map<Int, Dado>, activos: Map<Int, Int>, solo: Boolean = true): Luchador =
        aplicar(yo, da.mapValues { it.value.nivel }, activos, tanque = solo)

    /**
     * [yo] como está ahora (v1.355): con los buffs que tiene puestos, sean de quien sean, y los suyos. Contra esto se compara el daño que se ve
     * en el juego ([AjusteMedido]), que sale con ellos. Antes se comparaba con [propios], sin los del Sacerdote: el Disparo Doble de un Cazador
     * con Bendición, Gloria e Impositio Manus daba ×1,44 y el cálculo del grupo le sumaba además esos mismos buffs.
     */
    fun comoEsta(yo: Luchador, da: Map<Int, Dado>, activos: Map<Int, Int>): Luchador {
        val puestos = SE_VEN.mapNotNull { id -> activoNivel(id, activos)?.let { id to it } }
        return aplicar(yo, da.mapValues { it.value.nivel } + puestos, activos, tanque = true)
    }

    /** Lo que le dan los demás del grupo: id → el mejor nivel, solo lo que él no se da igual o mejor. */
    fun recibeDeOtros(p: Persona, gente: List<Persona>): Map<Int, Int> {
        val out = HashMap<Int, Int>()
        gente.filter { it !== p && it.nombre != p.nombre }.forEach { o -> o.da.forEach { (id, d) -> if (d.alGrupo && d.nivel > (out[id] ?: 0)) out[id] = d.nivel } }
        return out.filter { (id, nv) -> nv > (p.da[id]?.nivel ?: 0) }
    }

    /** El grupo: a cada quien (ya con sus buffs) se le suma lo que le mantienen los demás. */
    fun deGrupo(gente: List<Persona>): Map<String, Luchador> {
        // v1.188: el dúo del Bardo y la Odalisca (uno a la vez), las canciones que les llegan a los propios artistas con su espíritu y la
        // Adrenalina del Herrero con su espíritu (con cualquier arma menos el arco).
        val duo = Actuaciones.duoDelGrupo(gente)
        val conEspirituArtistas = Actuaciones.conEspirituDeArtistas(gente)
        val haySl = { id: Int -> gente.any { it.yo.clase == "Soul_Linker" && (it.niveles[id] ?: 0) > 0 } }
        val adrenalinaTotal = haySl(Actuaciones.ESP_FERREIRO) && gente.any { o -> o.yo.clase in setOf("Blacksmith", "Whitesmith") &&
            o.da[Maestrias.ADRENALINA]?.alGrupo == true && (o.niveles[Maestrias.ADRENALINA] ?: o.da[Maestrias.ADRENALINA]?.nivel ?: 0) >= 5 }
        return gente.associate { p -> p.nombre to deGrupoUno(p, gente, duo, conEspirituArtistas, adrenalinaTotal) }
    }

    private fun deGrupoUno(p: Persona, gente: List<Persona>, duo: Triple<Int, Int, String>?, conEspirituArtistas: Set<String>, adrenalinaTotal: Boolean): Luchador {
        val otros = recibeDeOtros(p, gente)
        var l = p.yo
        val notas = ArrayList<String>()
        // Al tanque lo curan los demás con Curar (al grupo): lo que dé su SP, con margen porque también curan a otros.
        // La simulación de riesgo concentra el daño en un miembro. No duplicar el SP de curación en todos.
        if (p.tanque) {
            val cura = gente.filter { it !== p && it.da[CURAR]?.alGrupo == true }.sumOf { curaPorSegundo(it.yo, it.da[CURAR]!!.nivel, it.spMax) } * PARTE_AL_TANQUE
            if (cura > 0) { l = l.copy(curaExtraSeg = l.curaExtraSeg + cura); notas += "Curar del grupo ≈ +%.0f HP/s".format(cura) }
        }
        for ((id, nv) in otros) {
            when (id) {
                in SE_VEN -> {
                    val propio = p.da[id]?.nivel ?: 0
                    if (propio > 0) l = efecto(l, id, propio, -1)
                    l = efecto(l, id, nv, +1); notas += "${nombre(id)} $nv (del grupo)"
                }
                KYRIE -> if (p.tanque) { val porSeg = l.hpMax * (0.10 + 0.02 * nv) / 12.0; l = l.copy(curaExtraSeg = l.curaExtraSeg + porSeg); notas += "Kyrie Eleison del grupo ≈ +%.0f HP/s".format(porSeg) }
                MAGNIFICAT -> { l = l.copy(regenSpMult = max(l.regenSpMult, 2.0)); notas += "Magníficat del grupo: SP ×2" }
                // Las canciones y danzas van abajo, con los atributos y las lecciones de quien las toca (v1.188).
                in ReglasHabilidades.canciones -> {}
                // No se suma con Rapidez, el Crepúsculo Sangrento ni los espíritus de velocidad: vale la mayor (v1.188). Puesta (su icono), el
                // servidor ya la cuenta en la velocidad.
                Maestrias.ADRENALINA -> if (l.armaTipo in CON_HACHA_O_MAZA || (adrenalinaTotal && l.armaTipo != "Bow")) {
                    val puesta = p.activos[Actuaciones.EFST_ADRENALINA] != null || p.activos[Actuaciones.EFST_ADRENALINA_TOTAL] != null
                    Actuaciones.acelerar(l, 20, puesta)?.let { nl ->
                        l = nl
                        if (!puesta) notas += if (l.armaTipo in CON_HACHA_O_MAZA) "Ráfaga de Adrenalina del grupo: ataque 20% más rápido"
                            else "Ráfaga de Adrenalina Avanzada del grupo (Espíritu de Herrero): ataque 20% más rápido"
                    }
                }
                Maestrias.MANEJO_PERFECTO -> if (!l.sinCastigoDeTamano) { l = l.copy(sinCastigoDeTamano = true); notas += "Perfección de Arma del grupo" }
                Maestrias.FUERZA_VIOLENTA -> if (l.multDano <= 1.0) { l = l.copy(multDano = l.multDano * 1.05); notas += "Propulsión Máxima del grupo +5% daño" }
            }
        }
        // Canciones y danzas (cada una, la de quien la toque mejor), el dúo, el espíritu de su clase y Kaahi al tanque (v1.188).
        Actuaciones.deArtistas(p.copy(yo = l), gente, conEspirituArtistas).let { (nl, ns) -> l = nl; notas += ns }
        duo?.let { (id, nv, quien) ->
            // Quien empieza el dúo no lo recibe; el Banquete de Njord es de los monstruos: la EXP de más es para todos.
            val puesto = Actuaciones.EFST_DUO[id]?.let { p.activos[it] } != null
            if (p.nombre != quien || id == Actuaciones.NJORD) Actuaciones.duo(l, id, nv, puesto)?.let { (nl, n) -> l = nl; notas += "$n (dúo del grupo)" }
        }
        Actuaciones.espiritu(p.copy(yo = l), gente)?.let { (nl, n) -> l = nl; notas += n }
        Actuaciones.kaahi(p.copy(yo = l), gente)?.let { (nl, n) -> l = nl; notas += n }
        // Kihop del Taekwon (v1.388): pega más por cada compañero de grupo en su mapa.
        PatadasDeTaekwon.conCompaneros(l, gente.size - 1).let { nl ->
            l = nl
            nl.taekwon?.let { PatadasDeTaekwon.kihopPct(it.kihop, it.companeros) }?.takeIf { it > 0 }?.let { notas += "${PatadasDeTaekwon.NOMBRES.getValue(PatadasDeTaekwon.KIHOP)}: +$it% de daño por ir en grupo" }
        }
        return if (notas.isEmpty()) l else l.copy(notasHabilidades = l.notasHabilidades + notas)
    }

    /**
     * [recibe]: id → nivel de lo que le mantienen; [activos]: EFST → valor que mandó el juego (el nivel, si lo dio).
     * Los del Herrero que se da a sí mismo ya los cuenta [Maestrias].
     */
    fun aplicar(yo: Luchador, recibe: Map<Int, Int>, activos: Map<Int, Int>, tanque: Boolean): Luchador {
        // El de Impositio Manus, al arma (v1.355): el servidor lo manda junto con el de los atributos.
        var l = activoNivel(IMPOSITIO, activos)?.let { nv -> minOf(5 * nv, yo.atkStatus).let { yo.copy(atkStatus = yo.atkStatus - it, atkArma = yo.atkArma + it) } } ?: yo
        val notas = ArrayList<String>()
        for (id in SE_VEN) {
            val puesto = activoNivel(id, activos) ?: 0
            val quiere = recibe[id] ?: 0
            if (puesto == quiere) { if (quiere > 0) notas += "${nombre(id)} ${quiere} (ya puesto)"; continue }
            if (puesto > 0) l = efecto(l, id, puesto, -1)
            if (quiere > 0) { l = efecto(l, id, quiere, +1); notas += "${nombre(id)} $quiere" }
            else notas += "sin ${nombre(id)} (estaba puesto y nadie lo mantiene)"
        }
        recibe[KYRIE]?.takeIf { tanque }?.let { nv ->
            val porSeg = l.hpMax * (0.10 + 0.02 * nv) / 12.0
            l = l.copy(curaExtraSeg = l.curaExtraSeg + porSeg); notas += "Kyrie Eleison ≈ +%.0f HP/s".format(porSeg)
        }
        recibe[MAGNIFICAT]?.let { l = l.copy(regenSpMult = max(l.regenSpMult, 2.0)); notas += "Magníficat: SP ×2" }
        recibe[GUARDIA]?.let { nv ->
            val b = BLOQUEO[nv.coerceIn(0, 10)]; l = l.copy(bloqueo = max(l.bloqueo, b)); notas += "Guardia bloquea ${(b * 100).toInt()}%"
        }
        return if (notas.isEmpty()) l else l.copy(notasHabilidades = l.notasHabilidades + notas)
    }

    /** El nivel de [id] entre los [activos] (el más alto, si el juego no lo dijo); null si no está puesto. */
    private fun activoNivel(id: Int, activos: Map<Int, Int>): Int? =
        EFST[id]?.let { activos[it] }?.let { v -> if (v in 1..(NIVEL_MAX[id] ?: 10)) v else NIVEL_MAX[id] ?: 10 }

    fun nombre(id: Int) = CatalogoDeApoyo.TABLA[id]?.nombre ?: when (id) { CONCENTRACION -> "Mejorar Concentración"; else -> "habilidad $id" }

    /** El efecto de un buff ([signo] +1 lo pone, −1 lo quita). */
    fun efecto(yo: Luchador, id: Int, nv: Int, signo: Int): Luchador = when (id) {
        BENDICION -> atributos(yo, str = signo * nv, dex = signo * nv, int = signo * nv)
        AUMENTAR_AGI -> atributos(yo, agi = signo * (2 + nv))
        GLORIA -> atributos(yo, luk = signo * 30)
        CONCENTRACION -> atributos(yo, agi = signo * yo.atributos.agi * (2 + nv) / 100, dex = signo * yo.atributos.dex * (2 + nv) / 100)
        ANGELUS -> yo.copy(defVit = if (signo > 0) (yo.defVit * (1 + 0.05 * nv)).toInt() else (yo.defVit / (1 + 0.05 * nv)).toInt())
        IMPOSITIO -> yo.copy(atkArma = max(0, yo.atkArma + signo * 5 * nv))
        AMPLIFICACION_MISTICA -> (1 + 0.02 * nv).let { k -> if (signo > 0) k else 1 / k }
            .let { yo.copy(matkMin = Math.round(yo.matkMin * it).toInt(), matkMax = Math.round(yo.matkMax * it).toInt()) }
        else -> yo
    }

    /** Cambia atributos y todo lo que sale de ellos (ATK de atributos, HIT, esquiva, crítico, MATK y velocidad de ataque). */
    fun atributos(yo: Luchador, str: Int = 0, agi: Int = 0, dex: Int = 0, int: Int = 0, luk: Int = 0): Luchador {
        val a = yo.atributos
        val b = Atributos(a.str + str, a.agi + agi, a.vit, a.int + int, a.dex + dex, a.luk + luk)
        fun atkDe(s: Atributos) = if (yo.aDistancia) s.dex + (s.dex / 10) * (s.dex / 10) + s.str / 5 + s.luk / 5
            else s.str + (s.str / 10) * (s.str / 10) + s.dex / 5 + s.luk / 5
        fun mMin(s: Atributos) = s.int + (s.int / 7) * (s.int / 7)
        fun mMax(s: Atributos) = s.int + (s.int / 5) * (s.int / 5)
        val base = Luchador.amotionBase(yo.clase, yo.armaTipo)
        return yo.copy(
            atributos = b,
            atkStatus = max(0, yo.atkStatus + atkDe(b) - atkDe(a)),
            hit = yo.hit + dex, flee = yo.flee + agi,
            criticoPct = yo.criticoPct + (Luchador.criticoEstimado(b.luk) - Luchador.criticoEstimado(a.luk)) * (if (yo.armaTipo == "Katar") 2 else 1),
            // Lo que quitan AGI y DES, por la suma de las tasas del retraso (v1.243; motor del juego, `e3`): con la Rapidez, el 70 %.
            amotionMs = (yo.amotionMs - base * (4 * agi + dex) / 1000 * yo.tasaDelRetraso / 1000).coerceIn(100, 2000),
            matkMin = if (yo.matkMax > 0) max(0, yo.matkMin + mMin(b) - mMin(a)) else yo.matkMin,
            matkMax = if (yo.matkMax > 0) max(0, yo.matkMax + mMax(b) - mMax(a)) else yo.matkMax,
        )
    }
}
