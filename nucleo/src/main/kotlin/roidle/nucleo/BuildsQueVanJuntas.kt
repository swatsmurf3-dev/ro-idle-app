package roidle.nucleo

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Las builds que van juntas en todo (v1.295; Angel: «busco combos que puedan hacer sinergia o se completen… no quiero un dúo para una
 * mazmorra, es en general en todo, que se complementen para todo»).
 *
 * Un grupo de builds se mide como lo jugaría la app: cada build armada a cada nivel como la deja seguirla (sus atributos, sus habilidades, el
 * equipo de su fase con un refino de su nivel y sus buffs al grupo, [armar]), cazando junta con el reparto de EXP del juego ([CazaEnGrupo]).
 * No en el mejor mapa de cada nivel, sino en TODOS los de su nivel ([mapasDelNivel]: monstruos de [ABAJO] niveles menos a [ARRIBA] más,
 * abiertos): el promedio de la EXP por hora del que menos saca, con lo arriesgado a la mitad y lo que lo puede matar en cero. Así gana el grupo
 * que rinde bien en cualquier parte (uno pega fuerte, el otro lo mantiene vivo o le cubre lo que no mata), no el que brilla en una mazmorra.
 * [general] da las horas hasta el 99 cazando así, la parte de los mapas que aguanta (seguro o con pociones) y en cuántos tramos no aguanta
 * ninguno. [sugerir] elige la build de cada uno de un grupo entre las de su clase (cambia una a la vez mientras mejora el grupo).
 *
 * v1.296 (Angel: «si selecciono la build de uno, en el otro personaje me aparezcan las mejores para hacer su combinación»): las que elegiste
 * tú quedan fijas en [sugerir] ([Miembro.fija]) y [conLasDemas] ordena las builds de uno por cómo van con las que siguen los demás, cada
 * una con su tier ([tier], los mismos cortes de la guía).
 */
object BuildsQueVanJuntas {
    /** Los niveles que se miran: cada uno cuenta por los de su tramo (del 10 al 99). */
    val NIVELES = listOf(15, 25, 35, 45, 52, 58, 64, 70, 76, 82, 87, 91, 94, 97)
    /** Los mapas de un nivel: los de monstruos (sin jefes) de nivel medio entre nivel − [ABAJO] y nivel + [ARRIBA]. */
    const val ABAJO = 15
    const val ARRIBA = 10
    /** Cuántas vueltas como mucho da [sugerir] (cada una prueba todas las builds de cada uno). */
    const val VUELTAS = 3

    /** Una build armada a un nivel: su clase de ese momento, su luchador con buffs propios, lo que da al grupo, sus habilidades y su SP. */
    class Armado(val build: Build, val nivel: Int, val clase: String, val yo: Luchador, val da: Map<Int, Buffs.Dado>, val niveles: Map<Int, Int>,
                 val habilidades: List<HabilidadOfensiva>, val sp: Int, val rol: Rol)

    /**
     * Cómo rinde un grupo en general: [horas] hasta el 99 cazando en cualquier mapa de su nivel (sin contar los tramos de [sinMapa]),
     * [aguanta] la parte de esos mapas en que caza seguro o con pociones (0 a 1) y [sinMapa] los tramos en que no aguanta ninguno.
     */
    data class General(val horas: Double, val aguanta: Double, val sinMapa: Int) : Comparable<General> {
        override fun compareTo(other: General): Int = compareValuesBy(this, other, { it.sinMapa }, { it.horas })
    }

    /**
     * Uno del grupo: sus builds posibles (las de su clase) y la que sigue ahora (null = ninguna). [fija]: la elegiste tú; [sugerir] no la
     * cambia (v1.296).
     */
    data class Miembro(val nombre: String, val opciones: List<Build>, val actual: Build?, val fija: Boolean = false)

    /**
     * Lo que [sugerir] propone: una build por miembro (en su orden; null si no tiene ninguna posible), cómo rinde así y cómo rinde con las
     * de ahora. [sinFijar]: con alguna fija, lo que propondría cambiando también las fijas (null si no hay fijas).
     */
    data class Sugerencia(val builds: List<Build?>, val general: General, val ahora: General?, val sinFijar: Sugerencia? = null)

    /** Una build posible de uno del grupo y cómo queda el grupo con ella ([conLasDemas]). */
    data class Opcion(val build: Build, val general: General)

    /** Los cortes de las tiers (como en la guía): SSS desde 90 puntos, SS 75, S 60, A 45, B 30, C 15, D lo demás; F, sin mapa en más tramos. */
    val TIERS = listOf(90 to "SSS", 75 to "SS", 60 to "S", 45 to "A", 30 to "B", 15 to "C")

    /** Los puntos de [g] frente a [mejor] (100 = igual de rápido; 0 si en más tramos no aguanta ningún mapa). */
    fun puntos(g: General, mejor: General): Int = when {
        g.sinMapa > mejor.sinMapa -> 0
        g.horas <= 0.0 || mejor.horas <= 0.0 -> 100
        else -> (100 * mejor.horas / g.horas).roundToInt().coerceIn(0, 100)
    }

    /** La tier de [g] frente a [mejor]: «SSS» a «D», o «F» si en más tramos de niveles no aguanta ningún mapa. */
    fun tier(g: General, mejor: General): String {
        if (g.sinMapa > mejor.sinMapa) return "F"
        val p = puntos(g, mejor)
        return TIERS.firstOrNull { p >= it.first }?.second ?: "D"
    }

    private val armados = ConcurrentHashMap<String, Armado>()
    private val generales = ConcurrentHashMap<String, General>()
    private val medios = ConcurrentHashMap<String, Map<String, Double>>()
    @Volatile private var datosDeLaCache: DatosDelJuego? = null

    private fun cacheDe(d: DatosDelJuego) {
        if (datosDeLaCache === d) return
        synchronized(this) {
            if (datosDeLaCache === d) return
            armados.clear(); generales.clear(); medios.clear(); datosDeLaCache = d
        }
    }

    /** La clase y el nivel de clase con que llega la build a [nivel]: primera clase hasta el 55 (nivel de clase de su ritmo de subida) y después la segunda. */
    fun claseEn(b: Build, nivel: Int): Pair<String, Int> {
        val c = b.camino
        if (nivel < 10 || c.size < 2) return "Novice" to min(10, nivel)
        val primera = { tope: Int -> ((nivel - 10) * 1.4 + 1).toInt().coerceIn(1, tope) }
        if (c.size == 2) {
            val tope = when (c[1]) { "Gunslinger", "Ninja" -> 70; "Supernovice" -> 99; else -> 50 }
            return c[1] to primera(tope)
        }
        if (nivel < 55) return c[1] to primera(50)
        val segunda = when { nivel <= 70 -> 28 + (nivel - 55) * 17 / 15; nivel <= 85 -> 45 + (nivel - 70) * 5 / 15; else -> 50 }
        return c[2] to segunda
    }

    /** El refino que suele llevar el equipo a [nivel]. */
    fun refino(nivel: Int) = when { nivel <= 30 -> 4; nivel <= 50 -> 6; nivel <= 70 -> 7; nivel <= 85 -> 8; else -> 9 }

    /** [b] a [nivel] como la deja seguirla: atributos de sus fases, habilidades en su orden con los puntos de su nivel de clase y el equipo de su fase. */
    fun armar(b: Build, nivel: Int, d: DatosDelJuego): Armado {
        cacheDe(d)
        return armados.getOrPut("${b.id}@$nivel") { armarSinGuardar(b, nivel, d) }
    }

    private fun armarSinGuardar(b: Build, nivel: Int, d: DatosDelJuego): Armado {
        val (clase, job) = claseEn(b, nivel)
        val puntos = when {
            clase == "Novice" -> 0
            b.camino.size == 2 || clase == b.camino[1] -> job - 1
            else -> 49 + job - 1
        }
        val nv = HashMap<Int, Int>()
        var gastados = 0
        for ((h, hasta) in SeguirBuild.ordenDeAprendizaje(b)) {
            if (h.id == 1) { nv[1] = hasta; continue }
            val antes = nv[h.id] ?: 0
            val cuesta = hasta - antes
            if (cuesta <= 0) continue
            if (gastados + cuesta > puntos) {
                val queda = puntos - gastados
                if (queda > 0) { nv[h.id] = antes + queda; gastados += queda }
                break
            }
            nv[h.id] = hasta; gastados += cuesta
        }
        val base = PlanificadorDeRuta.atributosEn(Atributos(1, 1, 1, 1, 1, 1), 1, nivel, b, d)
        val bono = ClasesDelMotor.bono(clase, job)
        val atr = Atributos(base.str + bono.str, base.agi + bono.agi, base.vit + bono.vit, base.int + bono.int, base.dex + bono.dex, base.luk + bono.luk)
        // El equipo de la fase: de cada pieza, la primera que su clase y su nivel pueden usar.
        val fase = b.equipoEn(nivel)
        val eq = ArrayList<EnMochila>()
        var accesorios = 0
        fase?.piezas?.forEach { p ->
            if (p.ranura == RanuraDeBuild.MUNICION) return@forEach
            val o = p.todas.mapNotNull { d.objeto(it) }.firstOrNull { o ->
                val e = o.equipo ?: return@firstOrNull false
                (e.clases.isEmpty() && e.nivelMinimo <= nivel) || DirectorDeEquipo.claseValida(e, clase, nivel)
            } ?: return@forEach
            val e = o.equipo!!
            val mascara = if (p.ranura == RanuraDeBuild.ACCESORIO) { accesorios++; if (accesorios == 1) 8 else 128 } else (e.donde.takeIf { it != 0 } ?: p.ranura.mascara)
            if (p.ranura == RanuraDeBuild.ACCESORIO && accesorios > 2) return@forEach
            if (eq.any { it.puesto.toInt() and mascara != 0 }) return@forEach
            val cartas = fase.cartas.filter { it.ranura == p.ranura }.map { it.item }.take(max(0, e.huecos))
            eq += EnMochila(eq.size + 1, o.id, 5, 1, mascara.toLong(), if (e.refinable) refino(nivel) else 0, cartas)
        }
        val hp = HpDeClase.estimar(clase, nivel, atr.vit).toInt()
        var l = Luchador.armar(nivel, atr, hp, emptyMap(), eq, d, clase, sumarEquipo = true)
        l = Maestrias.aplicar(l, nv, nv.keys)
        val da = nv.filter { (id, n) -> n > 0 && CatalogoDeApoyo.TABLA.containsKey(id) }.mapValues { (id, n) -> Buffs.Dado(n, CatalogoDeApoyo.TABLA.getValue(id).alGrupo) }
        l = Buffs.propios(l, da, emptyMap(), true)
        val arma = l.armaTipo
        val habilidades = nv.mapNotNull { (id, n) ->
            if (n <= 0 || id == 1 || !ReglasHabilidades.compatibleArma(id, arma)) null
            else b.habilidades.firstOrNull { it.id == id }?.let { h -> d.habilidad(id, n, h.nombre, h.codigo) }
        }
        val sp = SpDeClase.estimar(clase, nivel, atr.int).toInt()
        val idClase = SeguirBuild.CLASES.entries.filter { it.value == clase }.minOfOrNull { it.key }
        val rol = DecisorDeRoles.rolNatural(PerfilDeCombate(b.id, idClase, nivel, base, l.hpMax, arma, nv, buildId = b.id)).first
        return Armado(b, nivel, clase, l, da, nv, habilidades, sp, rol)
    }

    /** Los mapas de [nivel]: abiertos a ese nivel y con monstruos (sin jefes) de nivel medio entre nivel − [ABAJO] y nivel + [ARRIBA]. */
    fun mapasDelNivel(nivel: Int, d: DatosDelJuego): List<String> {
        cacheDe(d)
        val medio = medios.getOrPut("") {
            d.mapas.mapNotNull { (id, info) ->
                val nv = info.spawn.mapNotNull { d.monstruos[it.first]?.takeIf { x -> !x.jefe }?.nivel }
                if (nv.isEmpty()) null else id to nv.average()
            }.toMap()
        }
        return medio.filter { (id, m) -> (d.mapas[id]?.abre ?: 1) <= nivel && m >= nivel - ABAJO && m <= nivel + ARRIBA }.keys.sorted()
    }

    /** Del 10 al 99, los niveles de [nivel] (cada uno de [NIVELES] cuenta por los de su tramo). */
    private fun tramo(i: Int): IntRange {
        val l = NIVELES[i]
        val desde = if (i == 0) 10 else (NIVELES[i - 1] + l) / 2 + 1
        val hasta = if (i == NIVELES.lastIndex) 98 else (l + NIVELES[i + 1]) / 2
        return desde..hasta
    }

    /** Los miembros del motor de grupo para [armados] (uno solo caza solo: sin reparto ni buffs de grupo). */
    private fun miembros(armados: List<Armado>): List<CazaEnGrupo.Miembro> {
        val nombres = armados.mapIndexed { i, a -> "${a.build.id}#$i" }
        if (armados.size == 1) return listOf(CazaEnGrupo.Miembro(nombres[0], armados[0].yo, false, true, armados[0].habilidades, armados[0].sp))
        val gente = armados.mapIndexed { i, a -> Buffs.Persona(nombres[i], a.yo, a.da, emptyMap(), a.rol == Rol.TANQUE, a.sp, a.niveles) }
        val conBuffs = Buffs.deGrupo(gente)
        return armados.mapIndexed { i, a -> CazaEnGrupo.Miembro(nombres[i], conBuffs.getValue(nombres[i]), a.rol == Rol.TANQUE, a.rol != Rol.APOYO, a.habilidades, a.sp) }
    }

    /**
     * Cómo rinde en general el grupo de [builds] (una o más, se pueden repetir) desde [desde] hasta el 99: en cada nivel, el promedio en
     * todos los mapas de su nivel de la EXP por hora del que menos saca (arriesgado, la mitad; lo que puede matar, cero). Null sin builds.
     */
    fun general(builds: List<Build>, d: DatosDelJuego, desde: Int = 10): General? {
        if (builds.isEmpty()) return null
        cacheDe(d)
        val clave = builds.map { it.id }.sorted().joinToString("+") + "@" + desde.coerceIn(10, 98)
        generales[clave]?.let { return it }
        val curva = d.curvaDe(false)
        var horas = 0.0; var aguanta = 0; var mapas = 0; var sinMapa = 0
        MotorDeCaza.aparte {
            for (i in NIVELES.indices) {
                val t = tramo(i)
                if (t.last < desde) continue
                val exp = (max(t.first, desde)..t.last).sumOf { curva.getOrNull(it) ?: 0L }.toDouble()
                val nivel = NIVELES[i]
                val ms = miembros(builds.map { armar(it, nivel, d) })
                val lista = mapasDelNivel(nivel, d)
                var suma = 0.0
                if (ms.any { it.ataca }) for (m in lista) {
                    val r = CazaEnGrupo.rendimiento(m, ms, d, null, true) ?: continue
                    val e = r.expHora.values.minOrNull() ?: 0.0
                    suma += when {
                        r.riesgo.orden <= Riesgo.POCIONES.orden -> { aguanta++; e }
                        r.riesgo == Riesgo.ARRIESGADO -> e / 2
                        else -> 0.0
                    }
                }
                mapas += lista.size
                val media = if (lista.isEmpty()) 0.0 else suma / lista.size
                if (media > 0) horas += exp / media else sinMapa++
            }
        }
        return General(horas, if (mapas == 0) 0.0 else aguanta.toDouble() / mapas, sinMapa).also { generales[clave] = it }
    }

    /**
     * La build de cada uno de [grupo] que mejor va con las de los demás: empieza por la de ahora (sin ninguna, la que mejor rinde sola de las
     * suyas) y prueba, uno a la vez, cada build posible de cada uno con las de los demás fijas; se queda con la que mejor deja al grupo y
     * da otra vuelta mientras algo cambie (hasta [VUELTAS]). Los que no tienen ninguna build posible no cuentan. Las [Miembro.fija] no se
     * cambian (v1.296); con alguna, [Sugerencia.sinFijar] dice lo que daría cambiándolas también. [parar]: para cortar a mitad (devuelve
     * null). Null si nadie tiene builds.
     */
    fun sugerir(grupo: List<Miembro>, d: DatosDelJuego, desde: Int = 10, parar: () -> Boolean = { false }): Sugerencia? {
        val cuentan = grupo.indices.filter { grupo[it].opciones.isNotEmpty() || grupo[it].actual != null }
        if (cuentan.isEmpty()) return null
        // Con alguna fija, también lo que daría cambiándolas (para decir cuánto se pierde por dejarlas).
        val sinFijar = if (grupo.any { it.fija && it.actual != null }) (sugerir(grupo.map { it.copy(fija = false) }, d, desde, parar) ?: return null) else null
        val opciones = grupo.map { m -> if (m.fija && m.actual != null) listOf(m.actual) else (listOfNotNull(m.actual) + m.opciones).distinctBy { it.id } }
        val elegidas: MutableList<Build?> = grupo.map { m ->
            m.actual ?: m.opciones.minByOrNull { b -> general(listOf(b), d, desde) ?: General(Double.MAX_VALUE, 0.0, Int.MAX_VALUE) }
        }.toMutableList()
        if (parar()) return null
        val ahora = if (cuentan.all { grupo[it].actual != null }) general(cuentan.map { grupo[it].actual!! }, d, desde) else null
        fun de(lista: List<Build?>) = general(cuentan.mapNotNull { lista[it] }, d, desde)
        var mejor = de(elegidas) ?: return null
        repeat(VUELTAS) {
            var cambio = false
            for (i in cuentan) {
                for (o in opciones[i]) {
                    if (parar()) return null
                    if (o.id == elegidas[i]?.id) continue
                    val prueba = elegidas.toMutableList().also { it[i] = o }
                    val g = de(prueba) ?: continue
                    if (g < mejor) { mejor = g; elegidas[i] = o; cambio = true }
                }
            }
            // Los dúos de Bardo y Bailarina solo suenan con los dos: cambiando de a uno no se llega a ellos (el Bardo de Percepción Mental
            // sin su Bailarina no da nada). Se prueban de a dos: cada par que sabe el mismo dúo.
            for ((x, i) in cuentan.withIndex()) for (j in cuentan.drop(x + 1)) for (duo in Actuaciones.DUOS) {
                for (oi in opciones[i].filter { sabe(it, duo) }) for (oj in opciones[j].filter { sabe(it, duo) }) {
                    if (parar()) return null
                    if (oi.id == elegidas[i]?.id && oj.id == elegidas[j]?.id) continue
                    val prueba = elegidas.toMutableList().also { it[i] = oi; it[j] = oj }
                    val g = de(prueba) ?: continue
                    if (g < mejor) { mejor = g; elegidas[i] = oi; elegidas[j] = oj; cambio = true }
                }
            }
            if (!cambio) return Sugerencia(elegidas, mejor, ahora, sinFijar)
        }
        return Sugerencia(elegidas, mejor, ahora, sinFijar)
    }

    /**
     * Las builds de [cual] del [grupo] ordenadas por cómo dejan al grupo con las que siguen ahora los demás (v1.296): la primera es la que
     * mejor va. Los que no siguen ninguna no cuentan. Null si ningún otro sigue build, si [cual] no tiene builds o con [parar].
     */
    fun conLasDemas(grupo: List<Miembro>, cual: Int, d: DatosDelJuego, desde: Int = 10, parar: () -> Boolean = { false }): List<Opcion>? {
        val demas = grupo.indices.filter { it != cual }.mapNotNull { grupo[it].actual }
        if (demas.isEmpty()) return null
        val propias = (grupo[cual].opciones + listOfNotNull(grupo[cual].actual)).distinctBy { it.id }
        if (propias.isEmpty()) return null
        val r = ArrayList<Opcion>()
        for (o in propias) {
            if (parar()) return null
            r += Opcion(o, general(demas + o, d, desde) ?: continue)
        }
        return r.sortedWith(compareBy { it.general })
    }

    /** Si [b] aprende el dúo [duo]. */
    private fun sabe(b: Build, duo: Int) = b.habilidades.any { it.id == duo && it.nivel > 0 }
}
