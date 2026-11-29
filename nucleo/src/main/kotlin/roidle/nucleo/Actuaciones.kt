package roidle.nucleo

import kotlin.math.max

/**
 * Las canciones del Bardo, las danzas de la Odalisca, sus dúos y los espíritus del Espiritualista en el grupo (v1.188), con los números
 * de la wiki de este servidor (contenido 246):
 *
 * - **Canciones y danzas** (7×7 que siguen a quien toca; quien toca no las recibe): en este servidor cada uno toca **todas** las suyas a
 *   la vez («Toca junto com as suas outras canções»). Assovio: esquiva +nv + AGI/10 + lecciones/2. Crepúsculo Sangrento: velocidad
 *   +(5+nv) % + AGI/20 + lecciones/2 (no con arco ni arma de fuego; con Rapidez o Adrenalina vale la mayor). Poema de Bragi: lanzamiento
 *   −3·nv % − DEX/10 − lecciones, espera −3·nv % (−50 % en el 10) − INT/5 − 2·lecciones. Maçãs de Idun: HP máx +(5+2·nv) % + VIT/10 +
 *   lecciones/2 y cura (30 + 5·nv + VIT/2 + 5·lecciones) cada 6 s. Sibilo: precisión +(1+2·nv) + DEX/10 + lecciones. Beijo da Sorte:
 *   crítico +(10+nv) + SUERTE/10 + lecciones/2. Dança Cigana: SP máx +(15+nv) % + INT/10 + lecciones/2 y costo de SP −(20+3·nv) % −
 *   INT/10 − lecciones/2.
 * - **Dúos** (9×9; uno a la vez; hace falta el par —Bardo y Odalisca que lo sepan— en el grupo; quien lo empieza no lo recibe): Rufar dos
 *   Tambores ATK de arma +25·(nv+1) y DEF +2·(nv+1); Anel dos Nibelungos ATK de arma +(50+25·nv) con arma de nivel 4; Banquete de Njord
 *   EXP de los monstruos +(15+7·nv) % para todos (es del monstruo); Ritmo Caótico, la DEF de VIT de los monstruos en 0.
 * - **Espíritus** (uno por personaje de esa clase): Cavaleiro (con Rapidez con Duas Mãos 10, Rapidez con Uma Mão: +30 % con espada de una
 *   mano), Ferreiro (con Adrenalina 5: +30 % él y +20 % el grupo con cualquier arma menos arco), Sacerdote (Luz Divina ×5 de daño y de
 *   SP), Templário (Escudo Bumerangue ×2 y la mitad de espera), Mercenário (Lâminas Destruidoras ×2 y la mitad de espera), Monge (los
 *   combos cuestan 2 de SP), Artistas (sus canciones también les llegan a ellos), Transcendentais (primera clase trascendida bajo el 70:
 *   cada atributo + (nivel − 10), hasta 50) y Kaahi al tanque (cura por golpe que recibe, pagada con su SP).
 *   Los que en este servidor no cambian nada (Bruxo, Caçador, Superaprendiz, Arruaceiro, Alquimista) o no se modelan (Sábio, Mestre
 *   Taekwon) no se aplican.
 */
object Actuaciones {
    const val LECCIONES_MUSICA = 315
    const val LECCIONES_DANZA = 323
    const val ASSOVIO = 319
    const val CREPUSCULO = 320
    const val BRAGI = 321
    const val IDUN = 322
    const val SIBILO = 327
    const val BEIJO = 329
    const val DANCA_CIGANA = 330
    const val NJORD = 307
    const val CAOS = 308
    const val TAMBORES = 309
    const val NIBELUNGOS = 310

    val CANCIONES = setOf(ASSOVIO, CREPUSCULO, BRAGI, IDUN, SIBILO, BEIJO, DANCA_CIGANA)
    /** Los dúos que cambian números del cálculo, en el orden en que conviene tocarlos para subir. */
    val DUOS = listOf(NJORD, TAMBORES, NIBELUNGOS, CAOS)

    const val ESP_CAVALEIRO = 452
    const val ESP_FERREIRO = 458
    const val ESP_SACERDOTE = 454
    const val ESP_TEMPLARIO = 450
    const val ESP_MERCENARIO = 457
    const val ESP_MONGE = 447
    const val ESP_ARTISTAS = 455
    const val ESP_TRANSCENDENTAIS = 494
    const val ESP_ESPIRITUALISTA = 461
    const val KAAHI = 463

    private val ARTISTAS = setOf("Bard", "Dancer", "Clown", "Gypsy")
    private val COMBOS = setOf(272, 273, 371, 372)

    /** Las lecciones de quien toca (Lições de Música del Bardo; Lições de Dança de la Odalisca). */
    private fun lecciones(niveles: Map<Int, Int>) = max(niveles[LECCIONES_MUSICA] ?: 0, niveles[LECCIONES_DANZA] ?: 0)

    /**
     * Lo que suma la canción [id] de nivel [nv] de alguien con [a] y [lec] lecciones a [l] (que no la toca). Devuelve el nuevo y la nota;
     * null si no hace nada (Crepúsculo con arco, por ejemplo).
     */
    fun cancion(l: Luchador, id: Int, nv: Int, a: Atributos, lec: Int): Pair<Luchador, String>? {
        val n = nv.coerceIn(1, 10)
        return when (id) {
            ASSOVIO -> { val f = n + a.agi / 10 + lec / 2; l.copy(flee = l.flee + f) to "Assovio: esquiva +$f" }
            CREPUSCULO -> {
                if (l.aDistancia) return null
                val pct = 5 + n + a.agi / 20 + lec / 2
                // No suma con Rapidez a Dos Manos, Adrenalina y afines: vale la mayor (esas dan 30 % con su arma).
                if (l.armaTipo in l.aceleraCon && pct <= 30) return null
                l.copy(amotionMs = max(AjustesDelJuego.AMOTION_MINIMA_MS, (l.amotionMs * (100 - pct) / 100.0).toInt())) to "Crepúsculo Sangrento: velocidad +$pct%"
            }
            BRAGI -> {
                val lanza = 3 * n + a.dex / 10 + lec
                val espera = (if (n >= 10) 50 else 3 * n) + a.int / 5 + 2 * lec
                l.copy(lanzamientoPct = l.lanzamientoPct - lanza, esperaPct = l.esperaPct - espera) to "Poema de Bragi: lanzamiento −$lanza%, espera −$espera%"
            }
            IDUN -> {
                val pct = 5 + 2 * n + a.vit / 10 + lec / 2
                val cura = (30 + 5 * n + a.vit / 2 + 5 * lec) / 6.0
                l.copy(hpMax = l.hpMax * (100 + pct) / 100, curaExtraSeg = l.curaExtraSeg + cura) to "Maçãs de Idun: HP +$pct%%, +%.0f HP/s".format(cura)
            }
            SIBILO -> { val h = 1 + 2 * n + a.dex / 10 + lec; l.copy(hit = l.hit + h) to "Sibilo: precisión +$h" }
            BEIJO -> { val c = 10 + n + a.luk / 10 + lec / 2; l.copy(criticoPct = l.criticoPct + c) to "Beijo da Sorte: crítico +$c" }
            DANCA_CIGANA -> {
                val sp = 15 + n + a.int / 10 + lec / 2
                val uso = 20 + 3 * n + a.int / 10 + lec / 2
                l.copy(spMaxPct = l.spMaxPct + sp, spUsoPct = l.spUsoPct - uso) to "Dança Cigana: SP +$sp%, costo de SP −$uso%"
            }
            else -> null
        }
    }

    /** Lo que suma el dúo [id] de nivel [nv] a [l]. */
    fun duo(l: Luchador, id: Int, nv: Int): Pair<Luchador, String>? {
        val n = nv.coerceIn(1, 5)
        return when (id) {
            TAMBORES -> l.copy(atkArma = l.atkArma + 25 * (n + 1), defEquipo = l.defEquipo + 2 * (n + 1)) to "Rufar dos Tambores: ATK +${25 * (n + 1)}, DEF +${2 * (n + 1)}"
            NIBELUNGOS -> if (l.armaNivel != 4) null else l.copy(atkArma = l.atkArma + 50 + 25 * n) to "Anel dos Nibelungos: ATK +${50 + 25 * n}"
            NJORD -> l.copy(expPct = l.expPct + 15 + 7 * n) to "Banquete de Njord: EXP +${15 + 7 * n}%"
            CAOS -> l.copy(sinDefVitMonstruo = true) to "Ritmo Caótico: sin la DEF de VIT de los monstruos"
            else -> null
        }
    }

    /** ¿Rinde algo el dúo [id] en el grupo? (Nibelungos solo con armas de nivel 4.) */
    private fun sirve(id: Int, gente: List<Buffs.Persona>): Boolean = id != NIBELUNGOS || gente.any { it.yo.armaNivel == 4 }

    /**
     * El dúo que toca el grupo (uno a la vez): el primero de [DUOS] que saben una Bardo/Menestrel y una Odalisca/Cigana del grupo (el de
     * menor nivel entre los dos). Devuelve (dúo, nivel, quien lo empieza: no lo recibe); null si no hay par.
     */
    fun duoDelGrupo(gente: List<Buffs.Persona>): Triple<Int, Int, String>? {
        val bardos = gente.filter { it.yo.clase in setOf("Bard", "Clown") }
        val odaliscas = gente.filter { it.yo.clase in setOf("Dancer", "Gypsy") }
        if (bardos.isEmpty() || odaliscas.isEmpty()) return null
        for (id in DUOS) {
            if (!sirve(id, gente)) continue
            val b = bardos.maxByOrNull { it.niveles[id] ?: 0 } ?: continue
            val o = odaliscas.maxByOrNull { it.niveles[id] ?: 0 } ?: continue
            val nv = minOf(b.niveles[id] ?: 0, o.niveles[id] ?: 0)
            if (nv > 0) return Triple(id, nv, b.nombre)
        }
        return null
    }

    /**
     * Las canciones y danzas que le llegan a [p] de los artistas del grupo (cada canción, la mejor de quien la toque); el espíritu de los
     * Artistas hace que las suyas también le lleguen a quien las toca.
     */
    fun deArtistas(p: Buffs.Persona, gente: List<Buffs.Persona>, conEspiritu: Set<String>): Pair<Luchador, List<String>> {
        var l = p.yo
        val notas = ArrayList<String>()
        for (id in CANCIONES) {
            var mejor: Pair<Luchador, String>? = null
            var mejorValor = Double.NEGATIVE_INFINITY
            for (o in gente) {
                val nv = o.da[id]?.nivel ?: continue
                if (o.nombre == p.nombre && o.nombre !in conEspiritu) continue
                val r = cancion(l, id, nv, o.yo.atributos, lecciones(o.niveles)) ?: continue
                val v = valor(r.first, l)
                if (v > mejorValor) { mejorValor = v; mejor = r }
            }
            mejor?.let { l = it.first; notas += it.second + " (del grupo)" }
        }
        return l to notas
    }

    /** Cuánto mejora un buff (para quedarse con el de quien lo toca mejor): una suma de lo que cambia, en unidades parecidas. */
    private fun valor(n: Luchador, l: Luchador): Double = (n.flee - l.flee) + (n.hit - l.hit) + (n.criticoPct - l.criticoPct) +
        (l.amotionMs - n.amotionMs) * 0.5 + (l.lanzamientoPct - n.lanzamientoPct) + (l.esperaPct - n.esperaPct) + (n.hpMax - l.hpMax) * 0.01 +
        (n.curaExtraSeg - l.curaExtraSeg) + (n.spMaxPct - l.spMaxPct) + (l.spUsoPct - n.spUsoPct)

    /** El espíritu que le da un Espiritualista del grupo a [p] (según su clase), si lo sabe. */
    fun espiritu(p: Buffs.Persona, gente: List<Buffs.Persona>): Pair<Luchador, String>? {
        val sl = gente.filter { it.nombre != p.nombre && it.yo.clase == "Soul_Linker" }
        if (sl.isEmpty()) return null
        fun sabe(id: Int) = sl.any { (it.niveles[id] ?: 0) > 0 }
        val l = p.yo
        val c = l.clase
        return when {
            c in setOf("Knight", "Lord_Knight") && sabe(ESP_CAVALEIRO) && (p.niveles[60] ?: 0) >= 10 && l.armaTipo == "1hSword" && "1hSword" !in l.aceleraCon ->
                l.copy(amotionMs = max(AjustesDelJuego.AMOTION_MINIMA_MS, (l.amotionMs * 0.7).toInt()), aceleraCon = l.aceleraCon + "1hSword") to
                    "Espíritu del Caballero: Rapidez con Uma Mão (+30%)"
            c in setOf("Blacksmith", "Whitesmith") && sabe(ESP_FERREIRO) && (p.niveles[111] ?: 0) >= 5 && l.armaTipo != "Bow" && l.armaTipo !in l.aceleraCon ->
                l.copy(amotionMs = max(AjustesDelJuego.AMOTION_MINIMA_MS, (l.amotionMs * 0.7).toInt()), aceleraCon = l.aceleraCon + l.armaTipo) to
                    "Espíritu del Herrero: Adrenalina Concentrada (+30% con cualquier arma)"
            c in setOf("Priest", "High_Priest") && sabe(ESP_SACERDOTE) ->
                l.copy(habExtra = l.habExtra + (156 to 5.0), habSp = l.habSp + (156 to 5.0)) to "Espíritu del Sacerdote: Luz Divina ×5"
            c in setOf("Crusader", "Paladin") && sabe(ESP_TEMPLARIO) ->
                l.copy(habExtra = l.habExtra + (251 to 2.0), habEspera = l.habEspera + (251 to 0.5)) to "Espíritu del Cruzado: Escudo Bumerangue ×2"
            c in setOf("Assassin", "Assassin_Cross") && sabe(ESP_MERCENARIO) ->
                l.copy(habExtra = l.habExtra + (136 to 2.0), habEspera = l.habEspera + (136 to 0.5)) to "Espíritu del Asesino: Lâminas Destruidoras ×2"
            c in setOf("Monk", "Champion") && sabe(ESP_MONGE) ->
                l.copy(habSpFijo = l.habSpFijo + COMBOS.associateWith { 2 }) to "Espíritu del Monje: los combos cuestan 2 de SP"
            c in TRANS_PRIMERA && l.nivel < 70 && sabe(ESP_TRANSCENDENTAIS) -> {
                val s = minOf(50, max(0, l.nivel - 10))
                Buffs.atributos(l, str = s, agi = s, dex = s, int = s, luk = s).let { it.copy(atributos = it.atributos.copy(vit = it.atributos.vit + s), defVit = it.defVit + s) } to
                    "Espíritu de los Transcendentales: +$s a cada atributo"
            }
            else -> null
        }
    }

    private val TRANS_PRIMERA = setOf("Swordman_High", "Mage_High", "Archer_High", "Acolyte_High", "Merchant_High", "Thief_High")

    /** ¿Tiene [p] el espíritu de los Artistas (sus canciones también le llegan a él)? */
    fun conEspirituDeArtistas(gente: List<Buffs.Persona>): Set<String> {
        val sl = gente.any { it.yo.clase == "Soul_Linker" && (it.niveles[ESP_ARTISTAS] ?: 0) > 0 }
        return if (!sl) emptySet() else gente.filter { it.yo.clase in ARTISTAS }.map { it.nombre }.toSet()
    }

    /**
     * Kaahi del Espiritualista (con su Espíritu, en cualquiera) al tanque: cada golpe físico que recibe le cura 200·nv de HP y le cuesta
     * 5·nv de SP; lo sostiene el SP que regenera (≈ 40 HP por cada SP).
     */
    fun kaahi(p: Buffs.Persona, gente: List<Buffs.Persona>): Pair<Luchador, String>? {
        if (!p.tanque) return null
        val sl = gente.firstOrNull { it.nombre != p.nombre && it.yo.clase == "Soul_Linker" && (it.niveles[KAAHI] ?: 0) > 0 && (it.niveles[ESP_ESPIRITUALISTA] ?: 0) > 0 }
            ?: return null
        val regen = EstrategiaDeHabilidades.regenSp(p.spMax, p.yo.atributos.int) * p.yo.regenSpMult
        val hp = regen * 40.0
        if (hp <= 0) return null
        return p.yo.copy(curaExtraSeg = p.yo.curaExtraSeg + hp) to "Kaahi de ${sl.nombre}: ≈ +%.0f HP/s (lo que paga su SP)".format(hp)
    }
}
