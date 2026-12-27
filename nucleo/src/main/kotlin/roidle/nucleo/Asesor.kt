package roidle.nucleo

import kotlin.math.max
import kotlin.math.min

/** HP máximo pre-renovación por clase: (35 + nivel·B + Σ i·A/100) × (1 + VIT/100). */
object HpDeClase {
    private val FACTORES = mapOf(
        "Novice" to (0.0 to 5.0), "Swordman" to (70.0 to 5.0), "Mage" to (30.0 to 5.0), "Archer" to (50.0 to 5.0),
        "Acolyte" to (40.0 to 5.0), "Merchant" to (40.0 to 5.0), "Thief" to (50.0 to 5.0), "Knight" to (150.0 to 5.0),
        "Priest" to (75.0 to 5.0), "Wizard" to (55.0 to 5.0), "Blacksmith" to (90.0 to 5.0), "Hunter" to (85.0 to 5.0),
        "Assassin" to (110.0 to 5.0), "Crusader" to (110.0 to 7.0), "Monk" to (90.0 to 6.5), "Sage" to (75.0 to 5.0),
        "Rogue" to (85.0 to 5.0), "Alchemist" to (90.0 to 5.0), "Bard" to (75.0 to 3.0), "Dancer" to (75.0 to 3.0),
        "Supernovice" to (0.0 to 5.0), "Gunslinger" to (90.0 to 5.0), "Ninja" to (90.0 to 5.0), "Taekwon" to (70.0 to 5.0),
    )

    /** v1.188: con la tabla de HP de cada nivel del motor del juego ([ClasesDelMotor]) si está; si no, la fórmula aproximada de siempre. */
    fun estimar(clase: String?, nivel: Int, vit: Int, trans: Boolean = false): Double {
        ClasesDelMotor.hp(clase, nivel, vit, trans)?.let { return it.toDouble() }
        val (a, b) = FACTORES[clase] ?: (70.0 to 5.0)
        val suma = (2..nivel).sumOf { it * a / 100.0 }
        return (35 + nivel * b + suma) * (1 + vit / 100.0)
    }

    /** HP en [nivel2]/[vit2] escalando el real de ahora (así entra lo que dan el equipo y las cartas). */
    fun proyectar(clase: String?, hpReal: Int, nivel: Int, vit: Int, nivel2: Int, vit2: Int): Int {
        val ahora = estimar(clase, nivel, vit).coerceAtLeast(1.0)
        return (hpReal * estimar(clase, nivel2, vit2) / ahora).toInt().coerceAtLeast(hpReal)
    }
}

/**
 * El SP máximo en otro nivel o con otra INT (v1.186), para la ruta: pre-renovación, (10 + nivel × factor de la clase) × (1 + INT/100);
 * se escala el real de ahora (así entra lo que dan el equipo y las cartas). Antes la ruta usaba el SP de hoy hasta el 99 y un mago
 * casi no lanzaba en los niveles altos.
 */
object SpDeClase {
    private val FACTORES = mapOf(
        "Novice" to 1.0, "Swordman" to 2.0, "Mage" to 6.0, "Archer" to 2.0, "Acolyte" to 5.0, "Merchant" to 2.0, "Thief" to 2.0,
        "Knight" to 3.0, "Priest" to 8.0, "Wizard" to 9.0, "Blacksmith" to 3.0, "Hunter" to 3.0, "Assassin" to 4.0, "Crusader" to 4.7,
        "Monk" to 4.7, "Sage" to 7.0, "Rogue" to 5.0, "Alchemist" to 4.0, "Bard" to 6.0, "Dancer" to 6.0, "Supernovice" to 1.0,
        "Gunslinger" to 3.0, "Ninja" to 3.0, "Taekwon" to 1.0,
    )

    /** v1.188: con la tabla de SP de cada nivel del motor del juego ([ClasesDelMotor]) si está. */
    fun estimar(clase: String?, nivel: Int, int: Int, trans: Boolean = false): Double =
        ClasesDelMotor.sp(clase, nivel, int, trans)?.toDouble() ?: ((10 + nivel * (FACTORES[clase] ?: 3.0)) * (1 + int / 100.0))

    fun proyectar(clase: String?, spReal: Int, nivel: Int, int: Int, nivel2: Int, int2: Int): Int {
        if (spReal <= 0) return spReal
        val ahora = estimar(clase, nivel, int).coerceAtLeast(1.0)
        return (spReal * estimar(clase, nivel2, int2) / ahora).toInt().coerceAtLeast(spReal)
    }
}

/** Tu personaje en otro nivel, con otros atributos u otra pieza de equipo: parte de tus números reales. */
object Proyeccion {
    private fun atkEst(a: Atributos, distancia: Boolean) = if (distancia) a.dex + (a.dex / 10) * (a.dex / 10) + a.str / 5 + a.luk / 5
        else a.str + (a.str / 10) * (a.str / 10) + a.dex / 5 + a.luk / 5

    /** El ATK mágico que da la INT (pre-renovación): mínimo INT + (INT/7)², máximo INT + (INT/5)². */
    private fun matkMinEst(a: Atributos) = a.int + (a.int / 7) * (a.int / 7)
    private fun matkMaxEst(a: Atributos) = a.int + (a.int / 5) * (a.int / 5)

    private fun amotionEst(clase: String, tipo: String, a: Atributos): Int =
        Luchador.amotionBase(clase, tipo).let { b -> max(AjustesDelJuego.AMOTION_MINIMA_MS, b - b * (4 * a.agi + a.dex) / 1000) }

    /** [yo] subido a [nivel2] con [atr2]. */
    fun subir(yo: Luchador, clase: String?, nivel2: Int, atr2: Atributos): Luchador {
        val a = yo.atributos
        val dN = nivel2 - yo.nivel
        return yo.copy(
            nivel = nivel2, atributos = atr2,
            atributosBase = yo.atributosBase?.let { b -> Atributos(b.str + atr2.str - a.str, b.agi + atr2.agi - a.agi, b.vit + atr2.vit - a.vit,
                b.int + atr2.int - a.int, b.dex + atr2.dex - a.dex, b.luk + atr2.luk - a.luk) },
            hpMax = HpDeClase.proyectar(clase, yo.hpMax, yo.nivel, a.vit, nivel2, atr2.vit),
            atkStatus = yo.atkStatus + atkEst(atr2, yo.aDistancia) - atkEst(a, yo.aDistancia),
            defVit = yo.defVit + (atr2.vit - a.vit),
            // El nivel cuenta ×1,35 en el HIT y en la esquiva y el crítico sube 1 % cada 3 de LUK (el doble con katar), como el motor
            // del juego (v1.217; antes el nivel sumaba tal cual y la LUK 0,3 por punto).
            hit = yo.hit + Luchador.nivelPorEsquiva(nivel2) - Luchador.nivelPorEsquiva(yo.nivel) + (atr2.dex - a.dex),
            flee = yo.flee + Luchador.nivelPorEsquiva(nivel2) - Luchador.nivelPorEsquiva(yo.nivel) + (atr2.agi - a.agi),
            criticoPct = yo.criticoPct + (Luchador.criticoEstimado(atr2.luk) - Luchador.criticoEstimado(a.luk)) * (if (yo.armaTipo == "Katar") 2 else 1),
            // El ATK mágico sube con la INT (v1.186: antes se quedaba el de hoy y la ruta de un mago salía mucho más lenta).
            matkMin = if (yo.matkMax > 0) yo.matkMin + matkMinEst(atr2) - matkMinEst(a) else yo.matkMin,
            matkMax = if (yo.matkMax > 0) yo.matkMax + matkMaxEst(atr2) - matkMaxEst(a) else yo.matkMax,
            amotionMs = max(AjustesDelJuego.AMOTION_MINIMA_MS, (yo.amotionMs * amotionEst(yo.clase, yo.armaTipo, atr2).toDouble() / amotionEst(yo.clase, yo.armaTipo, a)).toInt()),
        )
    }

    /** Lo que da una pieza en la parte del cuerpo que ocupa (DEF con refino y la de sus runas, ATK de arma). */
    internal fun defDe(o: EnMochila, datos: DatosDelJuego): Double {
        val e = datos.objeto(o.itemId)?.equipo ?: return 0.0
        return e.def + (if (e.grupo == "Armor") o.refino * 0.7 else 0.0) + Runas.bono(o.runas, "def")
    }

    /** Las piezas puestas que quita ponerse [donde]. */
    fun quita(equipado: List<EnMochila>, donde: Int): List<EnMochila> = equipado.filter { it.equipado && it.puesto.toInt() and donde != 0 }

    /**
     * Los bonos de [entra] contra los de lo que sale ([sale]): STR, AGI, DEX, INT, LUK (con todo lo que sale de ellos), precisión,
     * esquiva, crítico, ATK y HP. Lo que dan las que salen ya está en tus números del servidor: se quita y se suma lo de la nueva.
     * Antes no se contaban: un arco con DEX +2 rendía igual que uno sin nada, y el revólver del Eden (precisión −5) parecía mejor.
     */
    private fun conBonos(yo: Luchador, sale: List<EnMochila>, entra: DatosDelJuego.Objeto, datos: DatosDelJuego, runasEntra: List<Runa>, refino: Int = 0): Luchador {
        // Lo que depende del refino, de los atributos o de la clase, con lo suyo (v1.354).
        val bonosEntra = entra.bonusDe(refino, yo.quien)
        val bonosSale = sale.map { (datos.objeto(it.itemId)?.bonusDe(it.refino, yo.quien) ?: emptyMap()) to it.runas }
        // Con las runas (v1.185): las de lo que sale ya están en tus números del servidor (se quitan); las de la que entra, se suman.
        fun cambio(k: String) = (bonosEntra[k] ?: 0) + Runas.bono(runasEntra, k) - bonosSale.sumOf { (b, r) -> (b[k] ?: 0) + Runas.bono(r, k) }
        val l = Buffs.atributos(yo, str = cambio("for"), agi = cambio("agi"), dex = cambio("des"), int = cambio("int"), luk = cambio("sor"))
        // La velocidad de ataque en porcentaje (runas y algunas piezas): −10 milésimas por cada % en la suma de las tasas del retraso, con
        // la montura y los buffs (v1.243; antes el golpe tardaba ese % menos de lo que tardaba).
        val aspd = cambio("aspd%")
        // El ATK mágico fijo y en % (piezas y runas): el del servidor ya trae el de lo que sale; se quita y se pone el de lo que entra.
        fun de(k: String) = bonosSale.sumOf { (b, r) -> (b[k] ?: 0) + Runas.bono(r, k) }
        val pctSale = de("matk%"); val fijoSale = de("matk")
        val pctEntra = (bonosEntra["matk%"] ?: 0) + Runas.bono(runasEntra, "matk%"); val fijoEntra = (bonosEntra["matk"] ?: 0) + Runas.bono(runasEntra, "matk")
        // El del refino del arma que sale (v1.337), que ese % también multiplica: se quita (la que entra va a +0; el suyo lo pone
        // [Luchador.conRefinoDelArma]). Antes el bastón +7 que se quitaba dejaba su MATQ en la cuenta del nuevo.
        val (refMin, refMax) = sale.mapNotNull { o -> datos.objeto(o.itemId)?.equipo?.takeIf { it.grupo == "Weapon" }?.let { Luchador.matkDeRefino(it.armaTipo, it.nivel, o.refino) } }
            .fold(0 to 0) { a, b -> a.first + b.first to a.second + b.second }
        val cambiaMagia = pctSale != pctEntra || fijoSale != fijoEntra || refMin != 0 || refMax != 0
        fun conMagia(v: Int, refino: Int) = if (v <= 0) v
            else max(0, (((v - fijoSale) * 100.0 / (100.0 + pctSale).coerceAtLeast(1.0) - refino) * (100.0 + pctEntra) / 100.0 + 1e-6).toInt() + fijoEntra)
        // La VIT (v1.230): +1 % de HP por punto y su defensa, como [conAtributos]; antes no contaba y el Yelmo de Goibne (VIT +3) se proyectaba
        // como uno sin nada. El HP en %, de la pieza y de sus runas, sobre el de ahora: se quita el de lo que sale y se pone el de la que entra.
        val vit = cambio("vit")
        val vitAntes = yo.atributos.vit
        val conVit = if (vit == 0) l else l.copy(atributos = l.atributos.copy(vit = vitAntes + vit), defVit = l.defVit + vit,
            hpMax = max(1, (l.hpMax * (100.0 + vitAntes + vit) / (100.0 + vitAntes).coerceAtLeast(1.0)).toInt()))
        val hpPctSale = de("hp%"); val hpPctEntra = (bonosEntra["hp%"] ?: 0) + Runas.bono(runasEntra, "hp%")
        val hp = if (hpPctSale == hpPctEntra) conVit.hpMax else (conVit.hpMax * (100.0 + hpPctEntra) / (100.0 + hpPctSale).coerceAtLeast(1.0)).toInt()
        // La DEF de los bonos de la pieza (la de algunas armas: la Espada Ancha, DEF +5); la de las runas ya va con la de la pieza ([defDe]).
        val defBonos = (bonosEntra["def"] ?: 0) - bonosSale.sumOf { (b, _) -> b["def"] ?: 0 }
        // El SP máximo (v1.223): el fijo y el %, de la pieza y de sus runas. La Recuperação de SP, el costo de SP y la conjuración van en
        // los efectos de lo puesto ([Efectos.de], con las runas), que [conPieza] rehace con la pieza nueva.
        return conVit.copy(hit = l.hit + cambio("hit"), flee = l.flee + cambio("flee"), criticoPct = l.criticoPct + cambio("crit"),
            spMaxExtra = l.spMaxExtra + cambio("sp"), spMaxPct = l.spMaxPct + cambio("sp%"),
            atkStatus = max(0, l.atkStatus + cambio("atk")), hpMax = max(1, hp + cambio("hp")),
            defEquipo = (l.defEquipo + defBonos).coerceAtLeast(0),
            amotionMs = if (aspd == 0) l.amotionMs else l.retrasoConTasa(-10 * aspd),
            matkMin = if (cambiaMagia) conMagia(l.matkMin, refMin) else l.matkMin,
            matkMax = if (cambiaMagia) conMagia(l.matkMax, refMax) else l.matkMax)
    }

    private val SIN_NADA = DatosDelJuego.Objeto(0, "", "", "", emptyList())

    /**
     * [yo] con [runas] de más, sin quitar nada (v1.223): para medir con el motor cuánto vale cada efecto ([PesosDeRunas]). Lo que el
     * servidor muestra (ATK, HP, SP…) como en [conPieza]; lo que no (Recuperação de SP, costo de SP, conjuración), en sus efectos.
     */
    fun conRunas(yo: Luchador, runas: List<Runa>, datos: DatosDelJuego): Luchador {
        if (runas.isEmpty()) return yo
        val l = conBonos(yo.copy(defEquipo = (yo.defEquipo + Runas.bono(runas, "def")).coerceAtLeast(0)), emptyList(), SIN_NADA, datos, runas)
        return l.copy(efectos = l.efectos + Runas.efectos(runas))
    }

    /**
     * [yo] con los atributos [d] de más (v1.225), sin quitar nada: para medir con el motor cuánto vale cada uno ([PesosDeRunas]). STR, AGI,
     * DEX, INT y LUK con lo que sale de ellos ([Buffs.atributos]: ATK, precisión, esquiva, velocidad, crítico, ATK mágico); la VIT, que eso
     * no cambia, con su HP (+1 % por punto, como [HpDeClase]) y su defensa; la INT, también con su SP (+1 % por punto, [spMax]).
     */
    fun conAtributos(yo: Luchador, d: Atributos, spMax: Int = 0): Luchador {
        val a = yo.atributos
        val l = Buffs.atributos(yo, str = d.str, agi = d.agi, dex = d.dex, int = d.int, luk = d.luk)
        val conVit = if (d.vit == 0) l else l.copy(atributos = l.atributos.copy(vit = a.vit + d.vit), defVit = yo.defVit + d.vit,
            hpMax = max(1, (yo.hpMax * (100.0 + a.vit + d.vit) / (100.0 + a.vit)).toInt()))
        return if (d.int == 0 || spMax <= 0) conVit
            else conVit.copy(spMaxExtra = conVit.spMaxExtra + Math.round(spMax * d.int / (100.0 + a.int)).toInt())
    }

    /**
     * [yo] con lo que suma [ef] a lo que muestra el servidor (v1.229: lo de un conjunto que se completa o se rompe al cambiar una pieza;
     * [signo] −1: lo que se pierde): los atributos con lo que sale de ellos ([conAtributos]), el HP fijo y en %, el SP, la DEF, la precisión,
     * la esquiva, el crítico, la velocidad de ataque, el ATK y el ATK mágico. Lo que se aplica al pegar (el % contra una raza…) va en los
     * efectos de lo puesto ([Efectos.de]).
     */
    fun conEstadisticas(yo: Luchador, ef: Efectos, signo: Int = 1, spMax: Int = 0): Luchador {
        if (ef.vacio) return yo
        val a = ef.atributos
        val l = conAtributos(yo, Atributos(a.str * signo, a.agi * signo, a.vit * signo, a.int * signo, a.dex * signo, a.luk * signo), spMax)
        fun pct(v: Int, p: Int): Int = if (p == 0 || v <= 0) v else if (signo > 0) (v * (100.0 + p) / 100.0).toInt() else (v * 100.0 / (100.0 + p).coerceAtLeast(1.0)).toInt()
        val hp = pct(l.hpMax + ef.hp * signo, ef.hpPct)
        fun magia(v: Int) = if (v <= 0) v else max(0, pct(v, ef.matkPct) + ef.matk * signo)
        // La velocidad en %, en la suma de las tasas del retraso (v1.243; [Luchador.retrasoConTasa]); la fija, 10 ms por punto.
        val amotion = if (ef.aspdPct == 0 && ef.aspd == 0) l.amotionMs
            else max(AjustesDelJuego.AMOTION_MINIMA_MS, l.retrasoConTasa(-10 * ef.aspdPct * signo) - 10 * ef.aspd * signo)
        return l.copy(hpMax = max(1, hp), defEquipo = (l.defEquipo + ef.def * signo).coerceAtLeast(0), hit = l.hit + ef.hit * signo,
            flee = l.flee + ef.flee * signo, criticoPct = (l.criticoPct + ef.crit * signo).coerceAtLeast(0.0),
            spMaxExtra = l.spMaxExtra + ef.sp * signo, spMaxPct = l.spMaxPct + ef.spPct * signo, atkStatus = max(0, l.atkStatus + ef.atk * signo),
            amotionMs = amotion, matkMin = magia(l.matkMin), matkMax = magia(l.matkMax))
    }

    /**
     * [yo] con [obj] puesto en lugar de lo que ocupe su lugar; null si no se puede (escudo con arma de dos manos) o si la app no sabe qué
     * da (un arma sin ATK). Desde la v1.230 también la pieza sin DEF que solo trae bonos (un accesorio, un casco de abajo): sus atributos,
     * su HP, su SP, su precisión… ([conBonos]). [refino]: el suyo, solo para los bonos que dependen de él (v1.354; la DEF y el ATQ del refino los
     * pone quien llama). Lo que las cartas de lo que sale suman a tus números también se va (v1.382; antes solo en [conPiezaPropia]: una pieza con
     * cartas no se cambiaba, y al probar otra en su lugar se quedaba con lo que daban); [spMax]: para lo que quitan de SP.
     */
    fun conPieza(yo: Luchador, equipado: List<EnMochila>, obj: DatosDelJuego.Objeto, datos: DatosDelJuego, runas: List<Runa> = emptyList(), refino: Int = 0,
                 spMax: Int = 0): Luchador? {
        val sinEfectos = conPiezaSinEfectos(yo, equipado, obj, datos, runas, refino) ?: return null
        // Los efectos del equipo (v1.188): los de lo que sale (con sus cartas) se van y entran los de la pieza nueva (sin cartas: es la que
        // se compra o cayó). Con ellos, el % contra raza, tamaño o elemento, el elemento del arma y el «sin castigo de tamaño».
        val e = obj.equipo ?: return sinEfectos
        val salen = if (e.donde and 2 != 0) equipado.filter { it.equipado && it.puesto.toInt() and (2 or (if (e.donde and 32 != 0) 32 else 0)) != 0 }
            else quita(equipado, e.donde).let { if (e.donde == 136) it.sortedBy { o -> defDe(o, datos) }.take(1) else it }
        val nuevo = equipado.filter { it.equipado && it !in salen } + EnMochila(-1, obj.id, 0, 1, e.donde.toLong(), refino, runas = runas)
        val ef = Efectos.de(nuevo, datos, yo.clase, yo.quien)
        // Los conjuntos (v1.229): lo que suma el que se completa con la pieza nueva y lo que deja de sumar el que se rompe. Sus atributos, HP,
        // DEF… ya están en tus números del servidor si estaba completo: se quitan y se pone lo del que queda.
        val conjAntes = Conjuntos.efectos(equipado.filter { it.equipado }, datos, yo.clase)
        val conjDespues = Conjuntos.efectos(nuevo, datos, yo.clase)
        val conConjuntos = if (conjAntes == conjDespues) sinEfectos else conEstadisticas(conEstadisticas(sinEfectos, conjAntes, -1), conjDespues, 1)
        val r = conEstadisticas(conConjuntos, deSusCartas(salen, datos, yo), -1, spMax)
        // El elemento: con un arma de munición, el de la munición puesta solo si la vieja usaba la misma (flecha con arco, bala con
        // revólver y rifle); si no, neutro (antes un arco probado tras una espada sagrada pegaba sagrado). Al dejar el arco, la flecha ya
        // no cuenta; el del arma nueva (sus efectos) manda.
        val tipoAntes = yo.armaTipo
        val familia = Municion.familia(r.armaTipo)
        // La daga de la mano izquierda (v1.385; [SegundaArma]): sigue con otra arma de una mano, y sale con una de dos manos o con un escudo.
        val otra = SegundaArma.de(nuevo, datos, yo.clase)
        val elemAtk = SegundaArma.elementoDeLaDerecha(otra, nuevo, datos, ef)
        val ritmo = if (otra?.tipo == yo.segundaArma?.tipo) 1.0 else Luchador.amotionBase(yo.clase, r.armaTipo, otra).toDouble() / Luchador.amotionBase(yo.clase, r.armaTipo) *
            Luchador.amotionBase(yo.clase, tipoAntes) / Luchador.amotionBase(yo.clase, tipoAntes, yo.segundaArma)
        val elemento = when {
            r.armaTipo in Luchador.CON_MUNICION -> if (familia != null && familia == Municion.familia(tipoAntes)) r.elementoAtaque else 0
            elemAtk != null -> elemAtk
            tipoAntes in Luchador.CON_MUNICION && r.armaTipo != tipoAntes -> 0
            yo.efectos.elemAtk != null && r.elementoAtaque == yo.efectos.elemAtk -> 0
            else -> r.elementoAtaque
        }
        return r.copy(efectos = ef + r.album, elementoAtaque = elemento, sinCastigoDeTamano = (r.sinCastigoDeTamano && !yo.efectos.sinTam) || ef.sinTam,
            segundaArma = otra, amotionMs = if (ritmo == 1.0) r.amotionMs else r.retrasoConTasa(0, ritmo))
    }

    /** Lo que las cartas encajadas en [l] suman a lo que muestra el servidor (atributos, HP, DEF, precisión…), y lo que hacen al pegar. */
    private fun deSusCartas(l: List<EnMochila>, datos: DatosDelJuego, yo: Luchador): Efectos =
        l.flatMap { x -> x.cartasPuestas.mapNotNull { datos.objeto(it)?.efectosDe(x.refino, yo.quien) } }.fold(Efectos()) { a, b -> a + b }

    /**
     * [yo] con la munición [t] puesta en lugar de la que lleva (v1.349): su ATQ, su elemento y lo que suma el conjunto que completa con el
     * arma ([Conjuntos]: el Arco de Arquero orco con la Flecha de acero, +50 % a distancia) o el que deja de sumar la que sale. [equipado]: lo
     * que lleva [yo], con el arma con que se prueba. Sin arma de munición, como está.
     */
    fun conMunicion(yo: Luchador, equipado: List<EnMochila>, t: Municion.Tipo, datos: DatosDelJuego): Luchador {
        if (yo.armaTipo !in Luchador.CON_MUNICION) return yo
        val lleva = equipado.filter { it.equipado }
        val nuevo = lleva.filter { it.puesto and Municion.RANURA.toLong() == 0L } + Municion.deLaRanura(t.id)
        val antes = Conjuntos.efectos(lleva, datos, yo.clase)
        val despues = Conjuntos.efectos(nuevo, datos, yo.clase)
        val r = if (antes == despues) yo else conEstadisticas(conEstadisticas(yo, antes, -1), despues, 1)
        val ef = Efectos.de(nuevo, datos, yo.clase, yo.quien)
        return r.copy(atkMunicion = t.atk, elementoAtaque = t.elemento.takeIf { it != 0 } ?: ef.elemAtk ?: 0, efectos = ef + r.album)
    }

    /** Lo puesto después de ponerse el arma [obj] (v1.349): sin el arma de ahora (ni el escudo, si es de dos manos), para probarle su munición. */
    fun conEsaArma(equipado: List<EnMochila>, obj: DatosDelJuego.Objeto, refino: Int = 0): List<EnMochila> {
        val donde = obj.equipo?.donde ?: return equipado
        val ocupa = 2 or (if (donde and 32 != 0) 32 else 0)
        return equipado.filter { it.equipado && it.puesto.toInt() and ocupa == 0 } + EnMochila(-1, obj.id, 5, 1, donde.toLong(), refino)
    }

    /**
     * [yo] con [pieza], una de su mochila, puesta con su refino, sus cartas y sus runas (v1.236; el equipo según el mapa), en [donde] (la ranura:
     * la de un accesorio, 8 o 128; 0 = la suya). [conPieza] la proyecta como de tienda (a +0 y sin cartas): aquí entran la DEF de su refino y lo
     * que sus cartas suman a lo que muestra el servidor (atributos, HP, DEF, precisión…), y lo de las cartas de lo que sale se va (ya estaba en
     * tus números). Lo que se aplica al pegar o al recibir (el % contra una raza, lo que quita el Sapo de Thara) va en sus efectos, con sus
     * cartas. Sin armas: las elige el cálculo de armas. Null si no se puede poner (escudo con arma de dos manos) o no es equipo.
     */
    fun conPiezaPropia(yo: Luchador, equipado: List<EnMochila>, pieza: EnMochila, datos: DatosDelJuego, donde: Int = 0, spMax: Int = 0): Luchador? {
        val obj = datos.objeto(pieza.itemId) ?: return null
        val e = obj.equipo ?: return null
        if (e.donde and 2 != 0 || e.donde == 0) return null
        val ranura = if (donde != 0 && donde and e.donde == donde) donde else e.donde
        val o = if (ranura == e.donde) obj else obj.copy(equipo = e.copy(donde = ranura))
        val sinCartas = conPieza(yo, equipado, o, datos, pieza.runas, pieza.refino, spMax) ?: return null
        // Lo que sale: lo mismo que quita [conPieza] (un accesorio sin ranura dada, el de menos DEF).
        val salen = quita(equipado, ranura).let { if (ranura == 136) it.sortedBy { x -> defDe(x, datos) }.take(1) else it }
        val refino = if (e.grupo == "Armor") (pieza.refino * 0.7).toInt() else 0
        var l = if (refino == 0) sinCartas else sinCartas.copy(defEquipo = sinCartas.defEquipo + refino)
        l = conEstadisticas(l, deSusCartas(listOf(pieza), datos, yo), 1, spMax)
        // Los efectos de lo puesto, ya con la pieza de verdad (sus cartas y sus runas): [conPieza] los hizo con una a +0 y sin cartas.
        val nuevo = equipado.filter { it.equipado && it !in salen } + pieza.copy(puesto = ranura.toLong())
        return l.copy(efectos = Efectos.de(nuevo, datos, yo.clase, yo.quien) + l.album)
    }

    private fun conPiezaSinEfectos(yo: Luchador, equipado: List<EnMochila>, obj: DatosDelJuego.Objeto, datos: DatosDelJuego, runas: List<Runa>, refino: Int): Luchador? {
        val e = obj.equipo ?: return null
        if (e.donde == 0 || (e.donde and 2 != 0 && e.atk == 0 && e.def == 0)) return null
        val arma = equipado.firstOrNull { it.equipado && it.puesto.toInt() and 2 != 0 }
        if (e.donde and 2 != 0) {
            val infoArma = arma?.let { datos.objeto(it.itemId)?.equipo }
            val tipoAntes = infoArma?.armaTipo?.ifBlank { null } ?: "Fist"
            val tipo = e.armaTipo.ifBlank { "Fist" }
            // Sin saber el tipo de una de las dos armas, la velocidad y las maestrías saldrían inventadas: no se proyecta.
            if (tipo == "Unknown" || tipoAntes == "Unknown" || yo.armaTipo == "Unknown") return null
            // Dos manos: también se quita el escudo.
            val escudo = if (e.donde and 32 != 0) equipado.firstOrNull { it.equipado && it.puesto.toInt() and 32 != 0 && it.indice != arma?.indice } else null
            val distancia = tipo in Luchador.DISTANCIA
            // De cuerpo a cuerpo a distancia (o al revés) el ATK de tus atributos sale de otra cuenta (DEX en vez de FUE).
            val atkStatus = if (distancia == yo.aDistancia) yo.atkStatus
                else max(0, yo.atkStatus + atkEst(yo.atributos, distancia) - atkEst(yo.atributos, yo.aDistancia))
            // La munición puesta sirve igual si el arma nueva usa la misma (bala con revólver y rifle); si no, no se cuenta.
            val familia = Municion.familia(tipo)
            val municion = if (tipo in Luchador.CON_MUNICION && familia != null && familia == Municion.familia(tipoAntes)) yo.atkMunicion else 0
            // Las maestrías y el golpe doble son del tipo de arma: con otro tipo, se quitan las de la vieja y se ponen las de
            // la nueva (antes un asesino probando una daga seguía con su Maestría en Katar). Con dos manos no hay escudo: sin
            // Guardia automática.
            val cambiaTipo = tipo != tipoAntes
            val atkMaestria = if (cambiaTipo) max(0, yo.atkMaestria - yo.atkMaestriaArma + Maestrias.atkDeArma(tipo, yo.nivelesPasivos, yo.clase, yo.montado == true)) else yo.atkMaestria
            val atkMaestriaArma = if (cambiaTipo) Maestrias.atkDeArma(tipo, yo.nivelesPasivos, yo.clase, yo.montado == true) else yo.atkMaestriaArma
            val doble = if (cambiaTipo) Maestrias.dobleDeArma(tipo, yo.nivelesPasivos, yo.clase) else yo.dobleGolpe
            val katar = if (cambiaTipo) Maestrias.katarDeArma(tipo, yo.nivelesPasivos) else yo.katarExtra
            val bloqueo = if (e.donde and 32 != 0) 0.0 else yo.bloqueo
            // Rapidez a Dos Manos o Adrenalina (30 % más rápido) solo con su tipo de arma: se quita al dejarlo y se pone al tomarlo.
            // Antes una espada de dos manos se probaba sin la Rapidez del Caballero y siempre salía peor que la de una mano.
            // v1.243: como el juego, en la suma de las tasas del retraso con la montura, el equipo y lo del grupo, que sigue
            // ([Luchador.retrasoConTasa]; antes ×0,7: montado sin Maestría de Caballería, la Rapidez valía de más).
            val tasaArma = -10 * (yo.aceleracionCon(tipo) - yo.aceleracionCon(tipoAntes))
            // La katar dobla toda la probabilidad de crítico (motor del juego; v1.217): al tomarla o dejarla, el crítico va o vuelve.
            val critico = when {
                tipo == "Katar" && tipoAntes != "Katar" -> yo.criticoPct * 2
                tipoAntes == "Katar" && tipo != "Katar" -> yo.criticoPct / 2
                else -> yo.criticoPct
            }
            return conBonos(yo.copy(
                atkMaestria = atkMaestria, atkMaestriaArma = atkMaestriaArma, dobleGolpe = doble, katarExtra = katar, bloqueo = bloqueo,
                atkStatus = atkStatus, criticoPct = critico,
                atkArma = max(0, yo.atkArma - (infoArma?.atk ?: 0) + e.atk),
                atkRefino = 0,
                armaTipo = tipo, armaNivel = e.nivel,
                aDistancia = distancia,
                amotionMs = yo.retrasoConTasa(tasaArma, Luchador.amotionBase(yo.clase, tipo).toDouble() / Luchador.amotionBase(yo.clase, tipoAntes)),
                atkMunicion = municion,
                defEquipo = (yo.defEquipo - (escudo?.let { defDe(it, datos) } ?: 0.0)).toInt().coerceAtLeast(0),
            ), listOfNotNull(arma, escudo), obj, datos, runas, refino)
        }
        if (e.donde and 32 != 0 && arma != null && arma.puesto.toInt() and 32 != 0) return null
        // Un accesorio (va en cualquiera de las dos ranuras) saca uno solo, el de menos DEF; antes se restaban los dos.
        val salen = quita(equipado, e.donde).let { if (e.donde == 136) it.sortedBy { o -> defDe(o, datos) }.take(1) else it }
        val sale = salen.sumOf { defDe(it, datos) }
        return conBonos(yo.copy(defEquipo = (yo.defEquipo - sale + e.def + Runas.bono(runas, "def")).toInt().coerceAtLeast(0)), salen, obj, datos, runas, refino)
    }
}

/**
 * Qué arma o armadura conviene: junta lo que vende alguna tienda o suelta algún monstruo y tu clase y
 * nivel pueden usar, lo prueba en el motor (tu mejor mapa con la pieza puesta) y calcula en cuántas
 * horas de caza se paga: precio (menos lo que dan por la vieja) entre lo que sube tu zeny por hora.
 * Para un drop, el costo es el tiempo de farmeo valorado en el zeny que dejas de ganar.
 */
object AsesorDeEquipo {
    data class Recomendacion(
        val objeto: DatosDelJuego.Objeto,
        val reemplaza: List<EnMochila>,
        val tienda: Tienda?,
        val precio: Int,
        val ventaViejo: Int,
        val mapaDrop: String?,
        val horasFarmeo: Double?,
        val antes: Rendimiento,
        val despues: Rendimiento,
        val horasRetorno: Double?,
        val alcanza: Boolean,
        /** Se puede hacer solo: de tienda, lo que quita no está refinado de más ni tiene cartas. */
        val automatica: Boolean,
        val razon: String,
        /** % que sube la EXP/h, cada una en su mejor mapa de EXP. */
        val deltaExpPct: Double = 0.0,
    ) {
        val deltaZeny: Double get() = despues.zenyHora - antes.zenyHora
    }

    /**
     * Quién puede usarla: su clase (si la lista viene y se sabe su clase), nivel y género. La clase, con la regla de siempre
     * ([DirectorDeEquipo.claseValida], v1.346): antes se buscaba tal cual en la lista y al Bardo, la Bailarina, el Superprincipiante, el
     * Maestro de Taekwon y el Vinculador de Almas (que el juego anota «BardDancer», «SuperNovice»…) no les encontraba ninguna pieza; y lo
     * que es solo para clases trascendidas se le ofrecía a la normal.
     */
    fun puedeUsar(e: DatosDelJuego.Equipo, clase: String?, nivel: Int, genero: String?): Boolean =
        (e.clases.isEmpty() || clase == null || DirectorDeEquipo.claseValida(e, clase, nivel)) && e.nivelMinimo <= nivel &&
            (e.genero.isEmpty() || genero == null || e.genero == genero)

    /**
     * Dónde comprarla y a qué precio: primero las tiendas al aire libre (se llega viajando a la ciudad;
     * a un interior puede no dejar), la de Prontera antes, y la más barata.
     */
    fun dondeComprar(id: Int, datos: DatosDelJuego): Pair<Tienda, Int>? =
        datos.tiendas.mapNotNull { t -> t.items[id]?.takeIf { it > 0 }?.let { t to it } }
            .minWithOrNull(compareBy({ if ("_in" in it.first.mapa || "in0" in it.first.mapa) 1 else 0 }, { if (it.first.mapa == "prontera") 0 else 1 }, { it.second }))

    /**
     * Las recomendaciones, de la que se paga más rápido a la más lenta. [mapas]: dónde probar cada pieza
     * (tus mejores mapas de hoy, para no recorrer los 230); [valor]: qué se maximiza (zeny/h o EXP/h).
     */
    fun recomendar(
        yo: Luchador, equipado: List<EnMochila>, datos: DatosDelJuego, catalogo: Catalogo?, clase: String?, genero: String?,
        zeny: Long, reserva: Long, mapas: List<String>, evitar: Set<Int> = emptySet(), pocion: Pocion = Pociones.de(emptyList(), datos),
        calibracion: Double = 1.0, topeHoras: Double = 10.0, descartadas: Set<Int> = emptySet(),
        habilidades: List<HabilidadOfensiva>? = null, spMax: Int = 0, armasPreferidas: Set<String> = emptySet(),
        valor: (Rendimiento) -> Double = { it.zenyHora },
    ): List<Recomendacion> {
        fun todos(l: Luchador) = mapas.mapNotNull { MotorDeCaza.rendimiento(it, l, datos, catalogo, evitar, pocion, calibracion, null, habilidades, spMax) }
            .filter { it.riesgo.orden <= Riesgo.POCIONES.orden }
        fun mejor(l: Luchador): Rendimiento? = todos(l).maxByOrNull(valor)
        val todosAntes = todos(yo)
        val antes = todosAntes.maxByOrNull(valor) ?: return emptyList()
        val expAntes = todosAntes.maxOf { it.expHora }
        val puestos = equipado.filter { it.equipado }.map { it.itemId }.toSet()
        val arma = equipado.firstOrNull { it.equipado && it.puesto.toInt() and 2 != 0 }
        val atkArma = arma?.let { datos.objeto(it.itemId)?.equipo?.atk } ?: 0

        // Candidatas: usables, con algo que el motor sabe medir, que mejoran lo que hay en su lugar.
        val usables = datos.objetos.filter { o ->
            val e = o.equipo ?: return@filter false
            o.id !in puestos && o.id !in descartadas && e.donde != 0 && (e.atk > 0 || e.def > 0) && puedeUsar(e, clase, yo.nivel, genero) &&
                (dondeComprar(o.id, datos) != null || o.dondeCae.any { !it.legendario && it.por100 > 0 })
        }
        val armas = usables.filter { o ->
            val e = o.equipo!!
            e.donde and 2 != 0 && (armasPreferidas.isEmpty() || e.armaTipo in armasPreferidas) &&
                (e.atk >= atkArma * 0.9 || e.armaTipo != yo.armaTipo && e.armaTipo in armasPreferidas)
        }.groupBy { it.equipo!!.armaTipo }.values.flatMap { it.sortedByDescending { o -> o.equipo!!.atk }.take(4) }.take(24)
        val armaduras = usables.filter { it.equipo!!.donde and 2 == 0 }.groupBy { it.equipo!!.donde }
            .flatMap { (donde, l) ->
                val ahora = Proyeccion.quita(equipado, donde).sumOf { datos.objeto(it.itemId)?.equipo?.def ?: 0 }
                l.filter { it.equipo!!.def > ahora }.sortedByDescending { it.equipo!!.def }.take(3)
            }

        val out = ArrayList<Recomendacion>()
        for (o in armas + armaduras) {
            val l = Proyeccion.conPieza(yo, equipado, o, datos) ?: continue
            val todosDespues = todos(l)
            val despues = todosDespues.maxByOrNull(valor) ?: continue
            val expDespues = todosDespues.maxOf { it.expHora }
            val e = o.equipo!!
            val sale = if (e.donde and 2 != 0 && e.donde and 32 != 0) Proyeccion.quita(equipado, 2 or 32) else Proyeccion.quita(equipado, e.donde)
            val guardar = sale.any { it.refino >= 5 || it.cartas.any { c -> c > 0 } }
            val ventaViejo = if (guardar) 0 else sale.sumOf { datos.objeto(it.itemId)?.ventaNpc ?: 0 }
            val compra = dondeComprar(o.id, datos)
            val delta = despues.zenyHora - antes.zenyHora
            // La EXP se compara cada una en su mejor mapa de EXP (no en el mejor de zeny).
            val deltaExp = if (expAntes > 0) (expDespues / expAntes - 1) * 100 else 0.0
            // Con un mapa que hoy deja zeny negativo (gasta más en pociones de lo que saca), el 2 % de un número negativo
            // dejaba pasar piezas que no mejoran nada: la mejora tiene que ser positiva y del 2 % de lo que se mueve.
            if ((delta <= 0 || delta <= kotlin.math.abs(antes.zenyHora) * 0.02) && deltaExp < 2) continue
            if (compra != null) {
                val neto = max(0, compra.second - ventaViejo)
                val horas = if (delta > 0) neto / delta else null
                val alcanza = zeny - compra.second >= reserva
                out += Recomendacion(o, sale, compra.first, compra.second, ventaViejo, null, null, antes, despues, horas, alcanza,
                    automatica = !guardar && (e.donde and 2 == 0 || e.armaTipo == yo.armaTipo) && (horas ?: Double.MAX_VALUE) <= topeHoras, deltaExpPct = deltaExp,
                    razon = "${o.nombre} (${"%,d".format(compra.second)} z en ${compra.first.nombre}): " +
                        (if (delta > 0) "+${"%,.0f".format(delta)} z/h" else "") + (if (deltaExp >= 2) (if (delta > 0) ", " else "") + "+${"%.0f".format(deltaExp)}% EXP/h" else "") +
                        (horas?.let { " · se paga en ${"%.1f".format(it)} h" } ?: "") +
                        (if (guardar) " · lo que quita está refinado o con cartas: lo guardo" else "") +
                        (if (!alcanza) " · te faltan ${"%,d".format(compra.second + reserva - zeny)} z (con la reserva)" else ""))
            } else {
                // Drop: el mapa donde más rápido cae (entre los que sueltan la pieza), valorado en zeny que dejas de ganar.
                val dondeCae = o.dondeCae.filter { !it.legendario && it.por100 > 0 }.sortedByDescending { it.por100 }.take(3)
                val farmeo = dondeCae.mapNotNull { d -> MotorDeCaza.rendimiento(d.mapa, yo, datos, catalogo, emptySet(), pocion, calibracion, o.id)?.takeIf { it.objetoHora > 0 && it.riesgo.orden <= Riesgo.POCIONES.orden } }
                    .maxByOrNull { it.objetoHora } ?: continue
                val horasFarmeo = 1 / farmeo.objetoHora
                if (horasFarmeo > 40) continue
                val costo = horasFarmeo * max(0.0, antes.zenyHora - farmeo.zenyHora)
                val horas = if (delta > 0) (costo / delta) + horasFarmeo else null
                out += Recomendacion(o, sale, null, 0, ventaViejo, farmeo.mapa, horasFarmeo, antes, despues, horas, true, automatica = false, deltaExpPct = deltaExp,
                    razon = "${o.nombre} (drop en ${datos.mapas[farmeo.mapa]?.nombre ?: farmeo.mapa}, ~${"%.1f".format(horasFarmeo)} h de farmeo): " +
                        (if (delta > 0) "+${"%,.0f".format(delta)} z/h" else "") + (if (deltaExp >= 2) " +${"%.0f".format(deltaExp)}% EXP/h" else "") +
                        (horas?.let { " · se paga en ${"%.1f".format(it)} h contando el farmeo" } ?: ""))
            }
        }
        return out.sortedWith(compareBy({ it.horasRetorno ?: Double.MAX_VALUE }, { -it.deltaExpPct }))
    }
}
