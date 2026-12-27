package roidle.nucleo

import org.json.JSONObject

/**
 * Lo que suman las piezas puestas y sus cartas (v1.188): los efectos que el motor del propio juego lee del script de cada objeto
 * (`herramientas/datos-del-motor.py` → juego.json `objetos[i][11]`). Antes el motor de la app no sumaba ninguna carta ni bono de
 * equipo: ni los de tus personajes (los números del servidor traen los atributos, el ATK, el HIT… pero no el % contra raza, tamaño o
 * elemento, que el juego aplica al pegar) ni los de una build proyectada.
 *
 * Cómo entran (wiki, «Como funciona o dano» y «cadeiaFisica»/«cadeiaMagica»):
 * - Físico: las cartas de dano van al final y multiplican todo, refino incluido; las del mismo tipo (raza, tamaño, elemento, clase) se
 *   suman entre sí y las de tipos distintos se multiplican (Hidra + Kaho = 1,2 × 1,2).
 * - Mágico: solo el % contra raza (`mraza`); el % de MATK va en el MATK.
 * - % por habilidad: multiplica la % del golpe de esa habilidad.
 * - Reducciones: lo que te pega un monstruo, por su raza, tamaño, clase (normal o jefe) y el elemento del golpe (el golpe normal de un
 *   monstruo es neutro).
 * - Atributos, ATK, MATK, HIT, FLEE, crítico, velocidad, HP, SP y DEF solo se suman a lo estimado: el servidor ya los incluye en tus
 *   números.
 */
data class Efectos(
    val atributos: Atributos = CERO,
    val atk: Int = 0, val matk: Int = 0, val atkPct: Int = 0, val matkPct: Int = 0,
    val hp: Int = 0, val hpPct: Int = 0, val sp: Int = 0, val spPct: Int = 0,
    val def: Int = 0, val mdef: Int = 0, val hit: Int = 0, val flee: Int = 0, val crit: Double = 0.0,
    val aspdPct: Int = 0, val aspd: Int = 0, val castPct: Int = 0, val delayPct: Int = 0, val spUsoPct: Int = 0,
    val critDanoPct: Int = 0, val distPct: Int = 0, val meleePct: Int = 0,
    val raza: Map<String, Int> = emptyMap(), val tam: List<Int> = CEROS3, val elem: List<Int> = CEROS10, val cls: Map<String, Int> = emptyMap(),
    val mraza: Map<String, Int> = emptyMap(),
    val rraza: Map<String, Int> = emptyMap(), val rtam: List<Int> = CEROS3, val relem: List<Int> = CEROS10, val rcls: Map<String, Int> = emptyMap(),
    val rtodo: Int = 0, val rdist: Int = 0,
    /** % por habilidad, por código del juego (WZ_METEOR…). */
    val hab: Map<String, Int> = emptyMap(),
    val expRaza: Map<String, Int> = emptyMap(),
    val regenHpPct: Int = 0, val regenSpPct: Int = 0, val curaPct: Int = 0,
    /** Sin castigo de tamaño del arma (Carta Drake). */
    val sinTam: Boolean = false,
    /** Elemento del golpe que da el arma (Cruz Divina: sagrado); null = el de siempre. */
    val elemAtk: Int? = null,
    /** Ignora la DEF de esas razas o clases (Boss/Normal): todo ([ignDefTodo]) o en parte (%). */
    val ignDefRaza: Map<String, Int> = emptyMap(), val ignDefCls: Map<String, Int> = emptyMap(), val ignDefTodo: Set<String> = emptySet(),
    /** Ignora parte (%) de la DEF mágica de esas razas o clases (v1.354: el Báculo perforante, la Carta Vesper). */
    val ignMdefRaza: Map<String, Int> = emptyMap(), val ignMdefCls: Map<String, Int> = emptyMap(),
    /** Crítico de más contra esas razas (v1.354). */
    val critRaza: Map<String, Int> = emptyMap(),
    /** Esquiva perfecta de más, en % (v1.354: la Carta Yoyo, +5). */
    val fleeP: Int = 0,
    /** % contra un monstruo (por su id) y contra los de un grupo —orcos, duendes, kobolds, gólems— (v1.354: la Carta Dama orco). */
    val mob: Map<String, Int> = emptyMap(), val grupo: Map<String, Int> = emptyMap(),
) {
    /** Sin nada que sumar (se calcula una vez: lo preguntan en cada golpe). */
    val vacio: Boolean = atributos.lista().all { it == 0 } && atk == 0 && matk == 0 && atkPct == 0 && matkPct == 0 && hp == 0 && hpPct == 0 &&
        sp == 0 && spPct == 0 && def == 0 && mdef == 0 && hit == 0 && flee == 0 && crit == 0.0 && aspdPct == 0 && aspd == 0 && castPct == 0 &&
        delayPct == 0 && spUsoPct == 0 && critDanoPct == 0 && distPct == 0 && meleePct == 0 && raza.isEmpty() && tam.all { it == 0 } &&
        elem.all { it == 0 } && cls.isEmpty() && mraza.isEmpty() && rraza.isEmpty() && rtam.all { it == 0 } && relem.all { it == 0 } &&
        rcls.isEmpty() && rtodo == 0 && rdist == 0 && hab.isEmpty() && expRaza.isEmpty() && regenHpPct == 0 && regenSpPct == 0 && curaPct == 0 &&
        !sinTam && elemAtk == null && ignDefRaza.isEmpty() && ignDefCls.isEmpty() && ignDefTodo.isEmpty() &&
        ignMdefRaza.isEmpty() && ignMdefCls.isEmpty() && critRaza.isEmpty() && fleeP == 0 && mob.isEmpty() && grupo.isEmpty()

    private fun pct(m: Map<String, Int>, k: String) = (m[k] ?: 0) / 100.0

    /** La clase del monstruo para las cartas: «Boss» (el MVP y el mini jefe, v1.248: [MonstruoInfo.claseBoss]) o «Normal». */
    private fun claseDe(m: MonstruoInfo) = if (m.claseBoss) "Boss" else "Normal"

    /** Lo que multiplican las cartas y el equipo un golpe físico contra [m]; [distancia]: con arco o arma de fuego. */
    fun multFisico(m: MonstruoInfo, distancia: Boolean): Double {
        if (vacio) return 1.0
        val r = 1 + pct(raza, m.raza)
        val t = 1 + tam.getOrElse(m.tamano.coerceIn(0, 2)) { 0 } / 100.0
        val e = 1 + elem.getOrElse(m.elemento.coerceIn(0, 9)) { 0 } / 100.0
        val c = 1 + pct(cls, claseDe(m)) + pct(cls, "All")
        val modo = 1 + (if (distancia) distPct else meleePct) / 100.0
        val suyo = if (mob.isEmpty() && grupo.isEmpty()) 1.0 else m.id.toString().let { (1 + pct(grupo, it)) * (1 + pct(mob, it)) }
        return (r * t * e * c * modo * suyo * (1 + atkPct / 100.0)).coerceAtLeast(0.0)
    }

    /** Sin lo que sube el golpe según a quién o desde dónde pega (una raza, un tamaño, un elemento…): lo de la mano izquierda (v1.385; [SegundaArma]). */
    fun sinContraQuien(): Efectos = copy(raza = emptyMap(), tam = CEROS3, elem = CEROS10, cls = emptyMap(), mob = emptyMap(), grupo = emptyMap(), distPct = 0, meleePct = 0)

    /** La DEF mágica de [m] que le queda después de lo que ignora (0 a 99). */
    fun mdefDe(m: MonstruoInfo): Double {
        val d = m.mdef.coerceIn(0, 99).toDouble()
        if (ignMdefRaza.isEmpty() && ignMdefCls.isEmpty()) return d
        return d * (1 - (maxOf(ignMdefRaza[m.raza] ?: 0, ignMdefCls[claseDe(m)] ?: 0, ignMdefCls["All"] ?: 0) / 100.0).coerceIn(0.0, 1.0))
    }

    /** Lo que multiplica la magia contra [m] (solo el % contra raza entra en la magia). */
    fun multMagico(m: MonstruoInfo): Double = if (vacio) 1.0 else (1 + pct(mraza, m.raza)).coerceAtLeast(0.0)

    /** El extra de la habilidad [codigo] (Salamandra: Coluna de Fogo y Chuva de Meteoros ×1,4). */
    fun habMult(codigo: String?): Double = if (vacio || codigo.isNullOrBlank()) 1.0 else (1 + (hab[codigo] ?: 0) / 100.0).coerceAtLeast(0.0)

    /** Cuánto de la DEF del monstruo ignora: 1 = toda. */
    fun ignoraDef(m: MonstruoInfo): Double {
        if (vacio) return 0.0
        if (m.raza in ignDefTodo || claseDe(m) in ignDefTodo) return 1.0
        return (maxOf(ignDefRaza[m.raza] ?: 0, ignDefCls[claseDe(m)] ?: 0, ignDefCls["All"] ?: 0) / 100.0).coerceIn(0.0, 1.0)
    }

    /** Lo que llega del golpe normal de [m] (neutro): por su raza, tamaño, clase y el elemento. */
    fun reduccion(m: MonstruoInfo): Double {
        if (vacio) return 1.0
        val r = 1 - pct(rraza, m.raza)
        val t = 1 - rtam.getOrElse(m.tamano.coerceIn(0, 2)) { 0 } / 100.0
        val e = 1 - (relem[0] + rtodo) / 100.0
        val c = 1 - pct(rcls, claseDe(m)) - pct(rcls, "All")
        return (r * t * e * c).coerceIn(0.0, 2.0)
    }

    /** La EXP extra de [m] por su raza (Carta Am Mut: +10 % con humanoides). */
    fun expMult(m: MonstruoInfo): Double = if (vacio) 1.0 else 1 + pct(expRaza, m.raza)

    /** La suma de dos (las piezas y sus cartas). */
    operator fun plus(o: Efectos): Efectos {
        if (o.vacio) return this
        if (vacio) return o
        fun s(a: Map<String, Int>, b: Map<String, Int>) = if (b.isEmpty()) a else if (a.isEmpty()) b else (a.keys + b.keys).associateWith { (a[it] ?: 0) + (b[it] ?: 0) }
        fun s(a: List<Int>, b: List<Int>) = List(a.size) { a[it] + b.getOrElse(it) { 0 } }
        fun mx(a: Map<String, Int>, b: Map<String, Int>) = (a.keys + b.keys).associateWith { maxOf(a[it] ?: 0, b[it] ?: 0) }
        val at = atributos; val bt = o.atributos
        return Efectos(Atributos(at.str + bt.str, at.agi + bt.agi, at.vit + bt.vit, at.int + bt.int, at.dex + bt.dex, at.luk + bt.luk),
            atk + o.atk, matk + o.matk, atkPct + o.atkPct, matkPct + o.matkPct, hp + o.hp, hpPct + o.hpPct, sp + o.sp, spPct + o.spPct,
            def + o.def, mdef + o.mdef, hit + o.hit, flee + o.flee, crit + o.crit, aspdPct + o.aspdPct, aspd + o.aspd, castPct + o.castPct,
            delayPct + o.delayPct, spUsoPct + o.spUsoPct, critDanoPct + o.critDanoPct, distPct + o.distPct, meleePct + o.meleePct,
            s(raza, o.raza), s(tam, o.tam), s(elem, o.elem), s(cls, o.cls), s(mraza, o.mraza), s(rraza, o.rraza), s(rtam, o.rtam), s(relem, o.relem),
            s(rcls, o.rcls), rtodo + o.rtodo, rdist + o.rdist, s(hab, o.hab), s(expRaza, o.expRaza), regenHpPct + o.regenHpPct,
            regenSpPct + o.regenSpPct, curaPct + o.curaPct, sinTam || o.sinTam, elemAtk ?: o.elemAtk, mx(ignDefRaza, o.ignDefRaza),
            mx(ignDefCls, o.ignDefCls), ignDefTodo + o.ignDefTodo, mx(ignMdefRaza, o.ignMdefRaza), mx(ignMdefCls, o.ignMdefCls),
            s(critRaza, o.critRaza), fleeP + o.fleeP, s(mob, o.mob), s(grupo, o.grupo))
    }

    /** En pocas palabras, lo que más pesa en el daño (para las notas). */
    fun resumen(): String {
        if (vacio) return ""
        val p = ArrayList<String>()
        raza.filterValues { it != 0 }.filterKeys { !it.startsWith("Player") }.forEach { (k, v) -> p += "+$v% a $k" }
        tam.forEachIndexed { i, v -> if (v != 0) p += "+$v% a ${listOf("pequeños", "medianos", "grandes")[i]}" }
        elem.forEachIndexed { i, v -> if (v != 0) p += "+$v% a ${TablasDeCombate.ELEMENTOS[i]}" }
        cls.forEach { (k, v) -> if (v != 0) p += "+$v% a ${if (k == "Boss") "jefes" else if (k == "All") "todos" else "normales"}" }
        mraza.filterKeys { !it.startsWith("Player") }.forEach { (k, v) -> if (v != 0) p += "magia +$v% a $k" }
        if (matkPct != 0) p += "MATQ +$matkPct%"
        if (atkPct != 0) p += "ATQ +$atkPct%"
        if (critDanoPct != 0) p += "crítico +$critDanoPct%"
        if (distPct != 0) p += "a distancia +$distPct%"
        return p.joinToString(", ")
    }

    companion object {
        private val CERO = Atributos(0, 0, 0, 0, 0, 0)
        private val CEROS3 = List(3) { 0 }
        private val CEROS10 = List(10) { 0 }
        val NADA = Efectos()

        /** Lo de juego.json (objetos[i][11]); null si no trae nada que se sepa sumar. */
        fun leer(o: JSONObject?): Efectos? {
            if (o == null || o.length() == 0 || o.has("ef?")) return null
            fun i(k: String) = o.optDouble(k, 0.0).toInt()
            fun mapa(k: String) = o.optJSONObject(k)?.let { m -> m.keys().asSequence().associateWith { m.optDouble(it, 0.0).toInt() }.filterValues { it != 0 } } ?: emptyMap()
            fun arreglo(k: String, n: Int): List<Int> = IntArray(n).also { a -> o.optJSONObject(k)?.let { m -> m.keys().forEach { key -> key.toIntOrNull()?.takeIf { it in 0 until n }?.let { a[it] = m.optDouble(key, 0.0).toInt() } } } }.toList()
            val a = o.optJSONArray("a")
            val todo = HashSet<String>()
            listOf("ignDefRazaTodo", "ignDefClsTodo").forEach { k -> o.optJSONArray(k)?.let { arr -> for (x in 0 until arr.length()) todo += arr.optString(x) } }
            return Efectos(
                atributos = if (a != null && a.length() >= 6) Atributos(a.optInt(0), a.optInt(1), a.optInt(2), a.optInt(3), a.optInt(4), a.optInt(5)) else CERO,
                atk = i("atk"), matk = i("matk"), atkPct = i("atk%"), matkPct = i("matk%"), hp = i("hp"), hpPct = i("hp%"), sp = i("sp"), spPct = i("sp%"),
                def = i("def"), mdef = i("mdef"), hit = i("hit"), flee = i("flee"), crit = o.optDouble("crit", 0.0),
                aspdPct = i("aspd%"), aspd = i("aspd"), castPct = i("cast%"), delayPct = i("delay%"), spUsoPct = i("spUso%"),
                critDanoPct = i("critDano%"), distPct = i("dist%"), meleePct = i("melee%"),
                raza = mapa("raza"), tam = arreglo("tam", 3), elem = arreglo("elem", 10), cls = mapa("cls"), mraza = mapa("mraza"),
                rraza = mapa("rraza"), rtam = arreglo("rtam", 3), relem = arreglo("relem", 10), rcls = mapa("rcls"), rtodo = i("rtodo"), rdist = i("rdist"),
                hab = mapa("hab"), expRaza = mapa("expRaza"), regenHpPct = i("regenHp%"), regenSpPct = i("regenSp%"), curaPct = i("cura%"),
                sinTam = o.optInt("sinTam") == 1, elemAtk = if (o.has("elemAtk")) o.optInt("elemAtk") else null,
                ignDefRaza = mapa("ignDefRaza"), ignDefCls = mapa("ignDefCls"), ignDefTodo = todo,
                ignMdefRaza = mapa("ignMdefRaza"), ignMdefCls = mapa("ignMdefCls"), critRaza = mapa("critRaza"), fleeP = i("fleeP"),
                mob = mapa("mob"), grupo = mapa("grupo"),
            )
        }

        /**
         * Todo lo puesto (sin la munición, que va aparte) con sus cartas y, desde la v1.223, lo de sus runas que el servidor no muestra
         * ([Runas.efectos]: Recuperação de SP, costo de SP, conjuración…), con el tope del juego. Desde la v1.229, también lo de los
         * conjuntos completos ([Conjuntos]; [clase]: para lo que suman según la clase). Desde la v1.354, lo que depende del refino, de los
         * atributos, del nivel o de la clase, como el juego ([GuionDeEfectos]; [quien]: quien lo lleva).
         */
        fun de(equipo: List<EnMochila>, datos: DatosDelJuego, clase: String? = null, quien: Quien? = null): Efectos {
            var t = NADA
            var runas = NADA
            val puesto by lazy(LazyThreadSafetyMode.NONE) { Puesto(equipo, datos) }
            fun suyo(id: Int, refino: Int): Efectos? {
                val o = datos.objeto(id) ?: return null
                val g = o.guion ?: return o.efectos
                return g.efectos(GuionDeEfectos.Contexto(refino, quien, puesto.arma, puesto.refinos, puesto.ids))
            }
            for (o in equipo) {
                if (!o.equipado || o.puesto and Municion.RANURA.toLong() != 0L) continue
                suyo(o.itemId, o.refino)?.let { t += it }
                for (c in o.cartas) if (c > 0) suyo(c, o.refino)?.let { t += it }
                if (o.runas.isNotEmpty()) runas += Runas.efectos(o.runas)
            }
            return t + Runas.conTope(runas) + Conjuntos.efectos(equipo, datos, clase)
        }

        /** Lo puesto que miran algunos efectos ([GuionDeEfectos.Contexto]). */
        private class Puesto(equipo: List<EnMochila>, datos: DatosDelJuego) {
            private val lleva = equipo.filter { it.equipado && it.puesto and Municion.RANURA.toLong() == 0L }
            val arma: String = lleva.firstOrNull { it.puesto and 2L != 0L }?.let { datos.objeto(it.itemId)?.equipo?.armaTipo }.orEmpty()
            val refinos: Map<Int, Int> = listOf(2, 32, 4, 256).mapNotNull { r -> lleva.firstOrNull { it.puesto.toInt() and r != 0 }?.let { r to it.refino } }.toMap()
            val ids: Set<Int> = lleva.flatMap { o -> o.cartasPuestas + o.itemId }.toSet()
        }
    }
}
