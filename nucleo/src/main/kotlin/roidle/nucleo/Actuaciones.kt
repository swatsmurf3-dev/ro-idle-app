package roidle.nucleo

import kotlin.math.max

/**
 * Las canciones del Bardo, las danzas de la Odalisca, sus dúos y los espíritus del Espiritualista en el grupo (v1.188), con los números
 * de la wiki de este servidor (contenido 246):
 *
 * - **Canciones y danzas** (7×7 que siguen a quien toca; a quien toca le llega el 10 % desde el parche 1.1.13, [PARTE_PROPIA]): en este
 *   servidor cada uno toca **todas** las suyas a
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
 *   SP), Templário (Escudo Bumerangue ×2 y la mitad de espera), Mercenário (Lâminas Destruidoras +75 % de daño —+100 % hasta la 1.2.4— y la mitad de espera), Monge (los
 *   combos cuestan 2 de SP), Artistas (sus canciones les llegan enteras a ellos; sin el espíritu, el 10 %), Transcendentais (primera clase trascendida bajo el 70:
 *   cada atributo sube hasta el nivel − 10, 50 como mucho; v1.321) y Kaahi al tanque (cura por golpe que recibe, pagada con su SP).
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
    /** Lo que suma el Espíritu de Asesino al daño de Impacto Sónico (v1.325; juego 1.2.4 y motor 287: +75 %, antes +100 %). */
    const val ESP_MERCENARIO_PCT = 75
    const val ESP_MONGE = 447
    const val ESP_ARTISTAS = 455
    const val ESP_TRANSCENDENTAIS = 494
    const val ESP_ESPIRITUALISTA = 461
    const val KAAHI = 463
    private const val RAPIDEZ_UNA_MANO = 495
    private const val ADRENALINA_AVANZADA = 459
    private const val LUZ_SAGRADA = 156
    private const val ESCUDO_BUMERAN = 251
    private const val IMPACTO_SONICO = 136

    /**
     * Cómo se llama en el juego en español cada canción, dúo y espíritu de las notas (v1.242: antes iban en portugués o con los
     * nombres viejos de la app, «Assovio», «Crepúsculo Sangrento», «Espíritu del Cruzado: Escudo Bumerangue»). Una prueba los
     * compara con `nombresHabilidades` de juego.json.
     */
    val NOMBRES: Map<Int, String> = mapOf(
        ASSOVIO to "Tablatura Perfecta", CREPUSCULO to "Asesino del Desierto", BRAGI to "Poema de Bragi", IDUN to "Manzanas de Idun",
        SIBILO to "Ballet en Foco", BEIJO to "Beso de Diosa", DANCA_CIGANA to "Servicio para Ti", NJORD to "Percepción Mental",
        CAOS to "Ritmo Lento", TAMBORES to "Tambor Ensordecedor", NIBELUNGOS to "Fraseo Armónico",
        ESP_CAVALEIRO to "Espíritu de Caballero", ESP_FERREIRO to "Espíritu de Herrero", ESP_SACERDOTE to "Espíritu de Sacerdote",
        ESP_TEMPLARIO to "Espíritu de Cruzado", ESP_MERCENARIO to "Espíritu de Asesino", ESP_MONGE to "Espíritu de Monje",
        ESP_TRANSCENDENTAIS to "Espíritu de Trascendente", RAPIDEZ_UNA_MANO to "Aceleración de Una Mano",
        ADRENALINA_AVANZADA to "Ráfaga de Adrenalina Avanzada", LUZ_SAGRADA to "Luz Sagrada", ESCUDO_BUMERAN to "Escudo Bumerán",
        IMPACTO_SONICO to "Impacto Sónico",
    )

    private val ARTISTAS = setOf("Bard", "Dancer", "Clown", "Gypsy")
    private val COMBOS = setOf(272, 273, 371, 372)

    /**
     * Los iconos de estado (EFST, la tabla del cliente del juego) de cada canción, dúo y espíritu. Con uno puesto, el servidor ya cuenta su
     * efecto en los números del personaje (esquiva, precisión, crítico, velocidad, HP y SP máximos, ATK, DEF, atributos): eso no se suma
     * otra vez; lo que el servidor no muestra (lanzamiento, espera, costo de SP, cura, EXP) sí.
     */
    val EFST_CANCION = mapOf(ASSOVIO to 70, CREPUSCULO to 71, BRAGI to 72, IDUN to 73, SIBILO to 74, BEIJO to 76, DANCA_CIGANA to 77)
    val EFST_DUO = mapOf(NJORD to 78, CAOS to 79, TAMBORES to 80, NIBELUNGOS to 81)
    const val EFST_ENLACE = 149
    const val EFST_ADRENALINA = 23
    const val EFST_ADRENALINA_TOTAL = 147
    const val EFST_RAPIDEZ_UNA_MANO = 161

    /** Con estas armas el Crepúsculo Sangrento no acelera (el arco y las de fuego); con instrumento y látigo, sí. */
    private val SIN_CREPUSCULO = setOf("Bow", "Revolver", "Rifle", "Gatling", "Shotgun", "Grenade")

    /**
     * La velocidad de ataque del grupo de habilidades que no se suman (Rapidez con Duas Mãos y Uma Mão, Adrenalina, Crepúsculo Sangrento):
     * vale la mayor, como en el juego. Lo que ya lleva: [Luchador.aceleraPct] y, con el tipo de arma de su Rapidez o Adrenalina, ese 30 %.
     * Null si [pct] no le gana. [yaPuesta]: el servidor ya la cuenta en su velocidad (solo se anota que está).
     */
    fun acelerar(l: Luchador, pct: Int, yaPuesta: Boolean = false): Luchador? {
        val actual = l.aceleracionCon(l.armaTipo)
        if (pct <= actual) return null
        if (yaPuesta) return l.copy(aceleraPct = pct)
        // v1.243: −10 milésimas por cada % de más en la suma de las tasas del retraso, con la montura y el equipo, como el juego
        // ([Luchador.retrasoConTasa]). A pie y sin velocidad del equipo da lo mismo que antes, (100 − pct) / (100 − lo que tenía).
        return l.copy(amotionMs = l.retrasoConTasa(-10 * (pct - actual)), aceleraPct = pct)
    }

    /**
     * Lo que le llega de su propia canción a quien la toca (v1.238; parche 1.1.13: «Canção solo: quem toca ou dança também recebe 10% do
     * efeito da própria canção ou dança. Com Espírito dos Artistas, recebe o efeito completo»): cada número de la canción ×0,1, sin
     * decimales (motor del juego, `kr`). Como antes, el bot solo toca con alguien del grupo cerca.
     */
    const val PARTE_PROPIA = 0.1

    /** Las lecciones de quien toca (Lições de Música del Bardo; Lições de Dança de la Odalisca). */
    private fun lecciones(niveles: Map<Int, Int>) = max(niveles[LECCIONES_MUSICA] ?: 0, niveles[LECCIONES_DANZA] ?: 0)

    /**
     * Lo que suma la canción [id] de nivel [nv] de alguien con [a] y [lec] lecciones a [l]. Devuelve el nuevo y la nota; null si no hace
     * nada (Crepúsculo con arco, por ejemplo). [yaPuesta]: la tiene puesta ahora (su icono de estado): lo que el servidor ya cuenta en sus
     * números no se suma otra vez. [parte]: la que le llega (1 a los demás; [PARTE_PROPIA] a quien la toca, v1.238): cada número por ella,
     * sin decimales, como el motor del juego.
     */
    fun cancion(l: Luchador, id: Int, nv: Int, a: Atributos, lec: Int, yaPuesta: Boolean = false, parte: Double = 1.0): Pair<Luchador, String>? {
        val n = nv.coerceIn(1, 10)
        val ya = if (yaPuesta) " (ya puesta)" else ""
        val milesimas = Math.round(parte * 1000).toInt()
        fun p(v: Int) = if (milesimas >= 1000) v else (v * milesimas / 1000.0).toInt()
        return when (id) {
            ASSOVIO -> { if (yaPuesta) return null; val f = p(n + a.agi / 10 + lec / 2); if (f <= 0) return null; l.copy(flee = l.flee + f) to "${NOMBRES.getValue(ASSOVIO)}: esquiva +$f" }
            CREPUSCULO -> {
                if (l.armaTipo in SIN_CREPUSCULO) return null
                val pct = p(5 + n + a.agi / 20 + lec / 2)
                // No suma con Rapidez, Adrenalina y afines: vale la mayor.
                (acelerar(l, pct, yaPuesta) ?: return null) to "${NOMBRES.getValue(CREPUSCULO)}: velocidad +$pct%$ya"
            }
            BRAGI -> {
                val lanza = p(3 * n + a.dex / 10 + lec)
                val espera = p((if (n >= 10) 50 else 3 * n) + a.int / 5 + 2 * lec)
                if (lanza <= 0 && espera <= 0) return null
                l.copy(lanzamientoPct = l.lanzamientoPct - lanza, esperaPct = l.esperaPct - espera) to "${NOMBRES.getValue(BRAGI)}: lanzamiento −$lanza%, espera −$espera%"
            }
            IDUN -> {
                val pct = p(5 + 2 * n + a.vit / 10 + lec / 2)
                val cura = p(30 + 5 * n + a.vit / 2 + 5 * lec) / 6.0
                // El HP máximo de más ya está en el del servidor si la tiene puesta; la cura, no.
                l.copy(hpMax = if (yaPuesta) l.hpMax else l.hpMax * (100 + pct) / 100, curaExtraSeg = l.curaExtraSeg + cura) to
                    "${NOMBRES.getValue(IDUN)}: HP +$pct%, +${"%.0f".format(cura)} HP/s$ya"
            }
            SIBILO -> { if (yaPuesta) return null; val h = p(1 + 2 * n + a.dex / 10 + lec); if (h <= 0) return null; l.copy(hit = l.hit + h) to "${NOMBRES.getValue(SIBILO)}: precisión +$h" }
            BEIJO -> { if (yaPuesta) return null; val c = p(10 + n + a.luk / 10 + lec / 2); if (c <= 0) return null; l.copy(criticoPct = l.criticoPct + c) to "${NOMBRES.getValue(BEIJO)}: crítico +$c" }
            DANCA_CIGANA -> {
                val sp = p(15 + n + a.int / 10 + lec / 2)
                val uso = p(20 + 3 * n + a.int / 10 + lec / 2)
                // El SP máximo de más ya está en el del servidor si la tiene puesta; el costo de SP, no.
                l.copy(spMaxPct = if (yaPuesta) l.spMaxPct else l.spMaxPct + sp, spUsoPct = l.spUsoPct - uso) to "${NOMBRES.getValue(DANCA_CIGANA)}: SP +$sp%, costo de SP −$uso%$ya"
            }
            else -> null
        }
    }

    /** Lo que suma el dúo [id] de nivel [nv] a [l]. [yaPuesta]: lo tiene puesto ahora; el ATK y la DEF ya están en los números del servidor. */
    fun duo(l: Luchador, id: Int, nv: Int, yaPuesta: Boolean = false): Pair<Luchador, String>? {
        val n = nv.coerceIn(1, 5)
        if (yaPuesta && (id == TAMBORES || id == NIBELUNGOS)) return null
        return when (id) {
            TAMBORES -> l.copy(atkArma = l.atkArma + 25 * (n + 1), defEquipo = l.defEquipo + 2 * (n + 1)) to "${NOMBRES.getValue(TAMBORES)}: ATQ +${25 * (n + 1)}, DEF +${2 * (n + 1)}"
            NIBELUNGOS -> if (l.armaNivel != 4) null else l.copy(atkArma = l.atkArma + 50 + 25 * n) to "${NOMBRES.getValue(NIBELUNGOS)}: ATQ +${50 + 25 * n}"
            NJORD -> l.copy(expPct = l.expPct + 15 + 7 * n) to "${NOMBRES.getValue(NJORD)}: EXP +${15 + 7 * n}%"
            CAOS -> l.copy(sinDefVitMonstruo = true) to "${NOMBRES.getValue(CAOS)}: sin la DEF de VIT de los monstruos"
            else -> null
        }
    }

    /** ¿Rinde algo el dúo [id] en el grupo? (Nibelungos solo con armas de nivel 4.) */
    private fun sirve(id: Int, gente: List<Buffs.Persona>): Boolean = id != NIBELUNGOS || gente.any { it.yo.armaNivel == 4 }

    /**
     * El dúo que toca el grupo (uno a la vez): el primero de [DUOS] que sabe un Bardo/Ministril del grupo con una Bailarina/Gitana que también
     * lo sepa. Sale con el nivel del Bardo (v1.254): en el motor del juego la pareja recibe el nivel de quien lo empieza y le basta saberlo a
     * cualquier nivel, y en el bot del juego lo empieza el Bardo. Antes, el menor de los dos. Devuelve (dúo, nivel, quien lo empieza: no lo
     * recibe); null si no hay par.
     */
    fun duoDelGrupo(gente: List<Buffs.Persona>): Triple<Int, Int, String>? {
        // Con instrumento el Bardo y con látigo la Odalisca (con arco no tocan nada).
        val bardos = gente.filter { it.yo.clase in setOf("Bard", "Clown") && ReglasHabilidades.compatibleArma(TAMBORES, it.yo.armaTipo) }
        val odaliscas = gente.filter { it.yo.clase in setOf("Dancer", "Gypsy") && ReglasHabilidades.compatibleArma(TAMBORES, it.yo.armaTipo) }
        if (bardos.isEmpty() || odaliscas.isEmpty()) return null
        for (id in DUOS) {
            if (!sirve(id, gente)) continue
            if (odaliscas.none { (it.niveles[id] ?: 0) > 0 }) continue
            val b = bardos.maxByOrNull { it.niveles[id] ?: 0 } ?: continue
            val nv = b.niveles[id] ?: 0
            if (nv > 0) return Triple(id, nv, b.nombre)
        }
        return null
    }

    /** El dúo que la app pone en el bot del grupo (v1.254): quién lo toca, con quién y si va en su rotación de ataque o en su apoyo. */
    data class DuoDelBot(val id: Int, val nivel: Int, val bardo: String, val pareja: String, val enAtaque: Boolean)

    /**
     * El dúo que toca el bot del grupo (v1.254): el primero de [DUOS] que sabe un Bardo o Ministril con instrumento y que sabe también una
     * Bailarina o Gitana del grupo con látigo. En el motor del juego la pareja tiene que ser del otro tipo de artista, saberlo a cualquier nivel
     * y no estar en otro dúo, y el dúo sale con el nivel de quien lo empieza; en el bot del juego lo empieza el Bardo («Com um Bardo ou
     * Menestrel no grupo, quem toca o dueto é ele, e você serve de par»). De los Bardos que lo saben, el de nivel más alto cuyo servidor dice
     * que su bot lo usa ([lugarEnElBot]); si ninguno, el dúo siguiente. Anillo de Nibelungos no: solo suma con armas de nivel 4, que aquí
     * no se saben. Null si no hay par.
     */
    fun duoDelBot(grupo: List<PerfilDeCombate>): DuoDelBot? {
        val bardos = grupo.filter { it.clase == "Bard" && ReglasHabilidades.compatibleArma(TAMBORES, it.armaTipo) }
        val parejas = grupo.filter { it.clase == "Dancer" && ReglasHabilidades.compatibleArma(TAMBORES, it.armaTipo) }
        if (bardos.isEmpty() || parejas.isEmpty()) return null
        for (id in DUOS) {
            if (id == NIBELUNGOS) continue
            val pareja = parejas.firstOrNull { (it.habilidades[id] ?: 0) > 0 } ?: continue
            val (bardo, enAtaque) = bardos.filter { (it.habilidades[id] ?: 0) > 0 }
                .mapNotNull { b -> lugarEnElBot(b, id)?.let { b to it } }
                .maxByOrNull { (b, _) -> b.habilidades[id] ?: 0 } ?: continue
            return DuoDelBot(id, bardo.habilidades[id] ?: 0, bardo.nombre, pareja.nombre, enAtaque)
        }
        return null
    }

    /**
     * Dónde va el dúo [id] en el bot de [p], según lo que dice su servidor: true en la rotación de ataque (lo acepta como ataque, como el
     * perfil «Percepción Mental» del bot del juego), false en el apoyo (lo anuncia como apoyo) y null si su bot no lo usa, no sale con su
     * arma, tiene costo o pide un estado (o va en el ataque y lo marcaste «solo apoyo»).
     */
    fun lugarEnElBot(p: PerfilDeCombate, id: Int): Boolean? {
        val sk = p.delJuego[id] ?: return null
        if (!sk.saleConArmaConocida(p.armaTipo) || sk.opcional.isNotBlank() || sk.pideEstado.isNotBlank()) return null
        return when {
            sk.sirveParaAtacar -> if (p.soloApoyo) null else true
            sk.suporte.isNotBlank() -> false
            else -> null
        }
    }

    /**
     * Las canciones y danzas que le llegan a [p] de los artistas del grupo (cada canción, la mejor de quien la toque). A quien la toca le
     * llega el 10 % de la suya (v1.238, parche 1.1.13; [PARTE_PROPIA]) y, con el espíritu de los Artistas, entera. El bot solo toca con
     * alguien más del grupo cerca: sin nadie, ni la suya.
     */
    fun deArtistas(p: Buffs.Persona, gente: List<Buffs.Persona>, conEspiritu: Set<String>): Pair<Luchador, List<String>> {
        var l = p.yo
        val notas = ArrayList<String>()
        val conOtros = gente.any { it.nombre != p.nombre }
        for (id in CANCIONES) {
            var mejor: Pair<Luchador, String>? = null
            var mejorValor = Double.NEGATIVE_INFINITY
            var mejorPropia = false
            val yaPuesta = EFST_CANCION[id]?.let { p.activos[it] } != null
            for (o in gente) {
                val nv = o.da[id]?.nivel ?: continue
                val propia = o.nombre == p.nombre
                if (propia && !conOtros) continue
                val parte = if (propia && o.nombre !in conEspiritu) PARTE_PROPIA else 1.0
                // Solo toca con su arma (instrumento el Bardo, látigo la Odalisca): con arco no sale ninguna canción.
                if (!ReglasHabilidades.compatibleArma(id, o.yo.armaTipo)) continue
                val r = cancion(l, id, nv, o.yo.atributos, lecciones(o.niveles), yaPuesta, parte) ?: continue
                val v = valor(r.first, l)
                if (v > mejorValor) { mejorValor = v; mejor = r; mejorPropia = propia && parte < 1.0 }
            }
            mejor?.let { l = it.first; notas += it.second + (if (mejorPropia) " (la suya, al 10 %)" else " (del grupo)") }
        }
        return l to notas
    }

    /** Cuánto mejora un buff (para quedarse con el de quien lo toca mejor): una suma de lo que cambia, en unidades parecidas. */
    private fun valor(n: Luchador, l: Luchador): Double = (n.flee - l.flee) + (n.hit - l.hit) + (n.criticoPct - l.criticoPct) +
        (l.amotionMs - n.amotionMs) * 0.5 + (l.lanzamientoPct - n.lanzamientoPct) + (l.esperaPct - n.esperaPct) + (n.hpMax - l.hpMax) * 0.01 +
        (n.curaExtraSeg - l.curaExtraSeg) + (n.spMaxPct - l.spMaxPct) + (l.spUsoPct - n.spUsoPct)

    /**
     * El espíritu que le da un Espiritualista del grupo a [p] (según su clase), si lo sabe. [base]: sus atributos sin los buffs del grupo
     * (los que mira el de los Transcendentales; por defecto, los de [p]).
     */
    fun espiritu(p: Buffs.Persona, gente: List<Buffs.Persona>, base: Atributos = p.yo.atributos): Pair<Luchador, String>? {
        val sl = gente.filter { it.nombre != p.nombre && it.yo.clase == "Soul_Linker" }
        if (sl.isEmpty()) return null
        fun sabe(id: Int) = sl.any { (it.niveles[id] ?: 0) > 0 }
        val l = p.yo
        val c = l.clase
        // Los de velocidad no se suman con las canciones ni la Adrenalina del grupo (vale la mayor); con el icono puesto, el servidor ya la
        // cuenta. Los Transcendentales suben atributos: con el enlace puesto ya están en los números del servidor.
        return when {
            c in setOf("Knight", "Lord_Knight") && sabe(ESP_CAVALEIRO) && (p.niveles[60] ?: 0) >= 10 && l.armaTipo == "1hSword" && "1hSword" !in l.aceleraCon ->
                acelerar(l, 30, p.activos[EFST_RAPIDEZ_UNA_MANO] != null)?.let { it.copy(aceleraCon = it.aceleraCon + "1hSword") to
                    "${NOMBRES.getValue(ESP_CAVALEIRO)}: ${NOMBRES.getValue(RAPIDEZ_UNA_MANO)} (+30%)" }
            c in setOf("Blacksmith", "Whitesmith") && sabe(ESP_FERREIRO) && (p.niveles[111] ?: 0) >= 5 && l.armaTipo != "Bow" && l.armaTipo !in l.aceleraCon ->
                acelerar(l, 30, p.activos[EFST_ADRENALINA_TOTAL] != null)?.let { it.copy(aceleraCon = it.aceleraCon + l.armaTipo) to
                    "${NOMBRES.getValue(ESP_FERREIRO)}: ${NOMBRES.getValue(ADRENALINA_AVANZADA)} (+30% con cualquier arma)" }
            c in setOf("Priest", "High_Priest") && sabe(ESP_SACERDOTE) ->
                l.copy(habExtra = l.habExtra + (156 to 5.0 * (l.habExtra[156] ?: 1.0)), habSp = l.habSp + (156 to 5.0)) to "${NOMBRES.getValue(ESP_SACERDOTE)}: ${NOMBRES.getValue(LUZ_SAGRADA)} ×5"
            c in setOf("Crusader", "Paladin") && sabe(ESP_TEMPLARIO) ->
                l.copy(habExtra = l.habExtra + (251 to 2.0 * (l.habExtra[251] ?: 1.0)), habEspera = l.habEspera + (251 to 0.5)) to "${NOMBRES.getValue(ESP_TEMPLARIO)}: ${NOMBRES.getValue(ESCUDO_BUMERAN)} ×2"
            c in setOf("Assassin", "Assassin_Cross") && sabe(ESP_MERCENARIO) ->
                l.copy(habExtra = l.habExtra + (136 to (1 + ESP_MERCENARIO_PCT / 100.0) * (l.habExtra[136] ?: 1.0)), habEspera = l.habEspera + (136 to 0.5)) to
                    "${NOMBRES.getValue(ESP_MERCENARIO)}: ${NOMBRES.getValue(IMPACTO_SONICO)} +$ESP_MERCENARIO_PCT% de daño"
            c in setOf("Monk", "Champion") && sabe(ESP_MONGE) ->
                l.copy(habSpFijo = l.habSpFijo + COMBOS.associateWith { 2 }) to "${NOMBRES.getValue(ESP_MONGE)}: los combos cuestan 2 de SP"
            // Sube cada atributo hasta el nivel − 10 (50 como mucho), mirando los de base sin los buffs: lo que ya llega no sube (motor del
            // juego, `wP` y `bb`; status.cpp:11416). Antes sumaba lo mismo a todos: FUE 50 en el nivel 60 quedaba en 100 (v1.321).
            c in TRANS_PRIMERA && l.nivel < 70 && sabe(ESP_TRANSCENDENTAIS) && p.activos[EFST_ENLACE] == null -> {
                val tope = minOf(50, l.nivel - 10)
                fun sube(v: Int) = max(0, tope - v)
                val s = Atributos(sube(base.str), sube(base.agi), sube(base.vit), sube(base.int), sube(base.dex), sube(base.luk))
                if (s == Atributos(0, 0, 0, 0, 0, 0)) null
                else Buffs.atributos(l, str = s.str, agi = s.agi, dex = s.dex, int = s.int, luk = s.luk)
                    .let { it.copy(atributos = it.atributos.copy(vit = it.atributos.vit + s.vit), defVit = it.defVit + s.vit) } to
                    "${NOMBRES.getValue(ESP_TRANSCENDENTAIS)}: los atributos hasta $tope"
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
        val regen = EstrategiaDeHabilidades.regenSp(p.spMax, p.yo.atributos.int) * p.yo.multRegenSp
        val hp = regen * 40.0
        if (hp <= 0) return null
        return p.yo.copy(curaExtraSeg = p.yo.curaExtraSeg + hp) to "Kaahi de ${sl.nombre}: ≈ +${"%.0f".format(hp)} HP/s (lo que paga su SP)"
    }
}
