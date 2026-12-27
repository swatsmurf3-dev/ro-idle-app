package roidle.nucleo

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min

/**
 * Las pociones de SP de quien ataca (v1.380; Angel, 26-dic: «revisa si se calcula el uso de pociones azules etc»). No se calculaba: en cada viaje a la
 * tienda la app compraba las que le faltarían para usar su habilidad con todos los monstruos, hasta 200, costaran lo que costaran, contando 50 de
 * SP por Poción Azul para cualquiera y después de las de HP, con el peso que quedara.
 *
 * Ahora cada uno tiene su cuenta en su mapa ([cuenta], con el motor de caza): cuánto SP gasta por hora usando su habilidad siempre que le conviene,
 * cuánto recupera solo y cuántas pociones por hora se pagan solas: lo que suben la EXP y el zeny de cada hora, menos lo que cuestan. A un
 * Espadachín o un Arquero de nivel 50 le cambian la caza: con golpe normal tarda 13 s en lo que su habilidad tira en 2, y una Poción Azul
 * (50 z, 85 de SP con 35 de INT) son cinco o seis Golpes Fulminantes. Matando más rápido también gasta menos pociones de HP.
 *
 * El bot del juego toma la poción cuando el SP baja de su límite, sin mirar a qué ritmo. Pero lo que se gana con cada una es lo mismo hasta que la
 * habilidad sale contra todos, así que da igual tomarlas repartidas que seguidas: se compran las de [HORAS] a ese ritmo, o las del tiempo que pasó
 * desde las últimas ([cuantasComprar]), y si se acaban antes sigue con lo que recupera. Así nunca se va en ellas más de lo que dice la cuenta.
 *
 * Quien cura o da buffs sigue con lo suyo ([CompraDePociones.spApoyo]). La elección de mapa, los tiers de las builds y el equipo medido se calculan sin
 * pociones de SP, como hasta ahora (`REVISION_DE_BUILDS.md`, decisión 1).
 */
object PocionesDeSp {
    /** Para cuánto se compra en un viaje: 1,5 h de caza, como las de HP. */
    const val HORAS = 1.5
    /**
     * Lo más que lleva encima (como las de HP, [CompraDePociones.TANDA_MAX]) y la parte de su peso máximo que pueden ocupar. En un viaje, además, no más de
     * un cuarto de su zeny: en total se va como mucho la mitad, y el resto es para las de HP.
     */
    const val TANDA_MAX = CompraDePociones.TANDA_MAX
    const val PARTE_DEL_PESO = 0.30
    const val PARTE_DEL_ZENY = 0.25
    /** Lo que tiene que subir lo que gana por hora, ya pagadas, para comprarlas (1 %). */
    const val MEJORA_MINIMA = 0.01
    /** Aunque suban la EXP, el zeny que deja la caza cada hora no baja por ellas más de un tercio: con el resto se paga el equipo y el refino. */
    const val PARTE_DE_LO_QUE_GANA = 1.0 / 3
    /**
     * Lo menos que se compra. Y para ir a la tienda solo por ellas: con menos de [POCAS] encima y el SP al [SP_BAJO] % o menos, si con las que puede comprar gana al menos
     * [VECES_EL_VIAJE] veces lo que deja de cazar en el camino ([HORAS_DEL_VIAJE]: unos 3 min) y pasó [PAUSA_DEL_VIAJE_MS] desde las últimas.
     */
    const val POCAS = 10
    const val SP_BAJO = 30
    const val HORAS_DEL_VIAJE = 0.05
    const val VECES_EL_VIAJE = 3
    const val PAUSA_DEL_VIAJE_MS = 30 * 60_000L

    /** Los ritmos que se prueban, en pociones por hora; el último es siempre el que alcanza para usarla con todos. */
    private val RITMOS = listOf(10, 20, 30, 45, 65, 90, 130, 180, 250, 350, 500, 700)
    /** SP por hora de sobra: para saber cuánto gastaría sin que le falte nunca. */
    private const val DE_SOBRA = 1e9

    /** Lo que le conviene comprar: [porHora] de la poción [id]; [expPct]: lo que le sube la EXP por hora; [costoHora]: lo que cuestan. */
    data class Eleccion(val id: Int, val nombre: String, val porHora: Int, val spCada: Int, val expPct: Double, val costoHora: Int) {
        /** «90 Poción Azul por hora (+35 % de EXP por hora, 4.500 z por hora; cada una le da 85 de SP)». */
        val texto: String get() = "$porHora $nombre por hora (+${Math.round(expPct)} % de EXP por hora, ${miles(costoHora.toDouble())} z por hora; cada una le da $spCada de SP)"
    }

    /**
     * La cuenta de SP de uno en su mapa. [pide]: el SP por hora que gastaría usando [habilidad] siempre que le conviene (0 = ni con SP de sobra le
     * conviene); [recupera]: el que recupera solo; [alcanza]: con cuántos monstruos la usa sin pociones (0 a 1); [compra]: null = ninguna se paga sola.
     * [patadas] (v1.388): lo que gasta su SP son las patadas del Taekwon, que salen solas de sus golpes ([PatadasDeTaekwon]); [alcanza], cuántas le salen.
     */
    data class Cuenta(val habilidad: String, val pide: Double, val recupera: Double, val alcanza: Double, val compra: Eleccion?, val patadas: Boolean = false) {
        /** Para qué las compra, para el Registro. */
        val para: String get() = if (patadas) "para que le salgan todas las patadas de sus golpes" else "para usar $habilidad con más monstruos"
    }

    /** El SP por hora que recupera solo [l]: el de siempre y, mientras pelea, el de Aumentar Recuperación de SP, como en [EstrategiaDeHabilidades.elegir]. */
    private fun recupera(l: Luchador, spMax: Int, r: Rendimiento): Double {
        val e = r.estrategia
        val peleando = (if (e != null) e.segConEstrategia * r.abatesHora / r.abatesPorPelea.coerceAtLeast(1.0) else 0.0).coerceIn(0.0, 3600.0)
        return EstrategiaDeHabilidades.regenSp(spMax, l.atributos.int) * l.multRegenSp * 3600 + EstrategiaDeHabilidades.regenSpHabilidad(l.nivelRecuperarSp, spMax) * peleando
    }

    /**
     * La cuenta de [l] con las [habilidades] que usa su bot. [medir]: lo que rinde en su mapa con ese SP de más por hora ([MotorDeCaza.rendimiento], `spExtraHora`);
     * [id] y [precio]: la poción de SP que vende la tienda; [expPorZeny]: lo que vale el zeny en su plan ([PlanALargoPlazo]). Null = no usa ninguna que
     * el motor sepa simular: no se sabe lo que gasta.
     */
    fun cuenta(l: Luchador, habilidades: List<HabilidadOfensiva>, spMax: Int, id: Int?, precio: Int?, expPorZeny: Double?, nombre: (Int) -> String,
               medir: (Double) -> Rendimiento?): Cuenta? {
        val usables = habilidades.filter { EstrategiaDeHabilidades.utilizable(l, it, spMax) }
        val patadas = l.taekwon?.takeIf { usables.isEmpty() && it.patadas.isNotEmpty() }
        if (usables.isEmpty() && patadas == null) return null
        val sin = medir(0.0)?.takeIf { it.abatesHora > 0 } ?: return null
        val recupera = recupera(l, spMax, sin)
        if (patadas != null) {
            val todas = medir(DE_SOBRA)?.patadas ?: return null
            val aparte = patadas.protecciones * 3600
            val pide = todas.spPorHora + aparte
            // Con pociones su Bot también mantiene las Protecciones: de lo que dan, esa parte no llega a las patadas.
            val llega = if (pide > recupera) ((todas.spPorHora - recupera) / (pide - recupera)).coerceIn(0.0, 1.0) else 1.0
            return conSuCompra(Cuenta(if (patadas.patadas.size == 1) "su patada" else "sus patadas", pide, recupera, (sin.patadas?.alcanza ?: 0.0).coerceIn(0.0, 1.0), null, true),
                sin, l, id, precio, expPorZeny, nombre) { sp -> medir(sp * llega) }
        }
        val lleno = medir(DE_SOBRA)?.estrategia
        val h = lleno?.habilidad
        if (lleno == null || h == null || !lleno.usarHabilidades || lleno.spPorHora <= 0) return Cuenta((h ?: usables.first()).nombre, 0.0, recupera, 1.0, null)
        val pide = lleno.spPorHora
        val e0 = sin.estrategia
        val alcanza = (if (e0 != null && e0.usarHabilidades) e0.alcanzaSp else recupera / pide).coerceIn(0.0, 1.0)
        return conSuCompra(Cuenta(h.nombre, pide, recupera, alcanza, null), sin, l, id, precio, expPorZeny, nombre, medir)
    }

    /** [cuenta] con las pociones que se pagan solas, si las hay (`compra`); [sin]: lo que rinde sin ninguna. */
    private fun conSuCompra(cuenta: Cuenta, sin: Rendimiento, l: Luchador, id: Int?, precio: Int?, expPorZeny: Double?, nombre: (Int) -> String,
                            medir: (Double) -> Rendimiento?): Cuenta {
        val spCada = id?.let { Pociones.spQueDa(it, l) } ?: 0
        // Lo que falta para usarla con todos: más pociones que esas no cambian nada.
        val tope = if (spCada > 0) ceil((cuenta.pide - cuenta.recupera).coerceAtLeast(0.0) / spCada).toInt() else 0
        if (cuenta.alcanza >= 1.0 || tope <= 0 || precio == null || precio <= 0) return cuenta
        fun vale(r: Rendimiento, costo: Double) = BonoDeExp.valorDelMapa(r.zenyHora - costo, r.expHora, 0.0, 0.0, false, expPorZeny)
        val base = vale(sin, 0.0)
        // Lo que tiene que quedar de zeny por hora: donde ya se perdía zeny en pociones de HP, que no se pierda más.
        val queda = sin.zenyHora - maxOf(0.0, sin.zenyHora) * PARTE_DE_LO_QUE_GANA
        val (gana, n, r) = (RITMOS.filter { it < tope } + tope).mapNotNull { n ->
            val costo = n.toDouble() * precio
            val r = medir(n.toDouble() * spCada) ?: return@mapNotNull null
            if (r.zenyHora - costo < queda) null else Triple(vale(r, costo) - base, n, r)
        }.maxByOrNull { it.first } ?: return cuenta
        if (gana <= abs(base) * MEJORA_MINIMA) return cuenta
        val pct = if (sin.expHora > 0) (r.expHora / sin.expHora - 1) * 100 else (r.abatesHora / sin.abatesHora - 1) * 100
        return cuenta.copy(compra = Eleccion(id!!, nombre(id), n, spCada, pct, n * precio))
    }

    /** Cuántas lleva, contadas en pociones [id]: las de la cuenta (gratis) valen lo mismo que la Poción Azul. */
    fun lleva(bolsa: List<EnMochila>, id: Int): Int {
        val cada = Pociones.SP[id] ?: return 0
        return bolsa.sumOf { (Pociones.SP[it.itemId] ?: 0).toLong() * it.cantidad }.let { (it / cada).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() }
    }

    /**
     * Cuántas comprar en este viaje (0 = ninguna): las de [HORAS] a su ritmo, o las del tiempo que pasó desde las últimas si es menos ([desdeLasUltimasMs];
     * null = no compró): quien pasa por la tienda cada 10 min no compra cada vez lo de hora y media. Sin contar las que ya lleva y sin pasar de
     * [TANDA_MAX], de [PARTE_DEL_PESO] de su peso máximo, de [pesoParaEllas] ([pesoLibre]; null = no se sabe) ni de [PARTE_DEL_ZENY] de [dinero]
     * (su zeny y lo que vende en el mismo viaje). Con menos de [POCAS], ninguna: se juntan para el viaje siguiente.
     */
    fun cuantasComprar(e: Eleccion?, precio: Int?, dinero: Long, bolsa: List<EnMochila>, pesoDeUna: Int, pesoMax: Long?, pesoParaEllas: Long?, desdeLasUltimasMs: Long?): Int {
        if (e == null || precio == null || precio <= 0 || dinero <= 0) return 0
        val horas = if (desdeLasUltimasMs == null) HORAS else min(HORAS, desdeLasUltimasMs.coerceAtLeast(0L) / 3_600_000.0)
        val caben = if (pesoMax != null && pesoMax > 0 && pesoDeUna > 0) (pesoMax * PARTE_DEL_PESO / pesoDeUna).toInt() else TANDA_MAX
        val faltan = minOf(ceil(e.porHora * horas - 1e-9).toInt(), TANDA_MAX, caben) - lleva(bolsa, e.id)
        val porPeso = if (pesoParaEllas != null && pesoDeUna > 0) pesoParaEllas.coerceAtLeast(0L) / pesoDeUna else Long.MAX_VALUE
        return minOf(faltan.toLong(), porPeso, (dinero * PARTE_DEL_ZENY).toLong() / precio).toInt().let { if (it < POCAS) 0 else it }
    }

    /**
     * El peso que pueden ocupar en un viaje: de [libre] (lo que cabe en la mochila, ya vendido lo que se vende; null = no se sabe), la mitad como mucho y
     * dejando lugar para media hora de las de HP ([hp]: las que compra en el mismo viaje; [pesoDeUnaDeHp]).
     */
    fun pesoLibre(libre: Long?, hp: CompraDePociones.Compra?, pesoDeUnaDeHp: Int): Long? {
        if (libre == null || libre == Long.MAX_VALUE) return null
        val paraHp = if (hp == null) 0L else maxOf(CompraDePociones.umbralDeViaje(hp.porHora), ceil(hp.porHora / 2).toInt()).toLong() * pesoDeUnaDeHp
        return minOf(libre / 2, libre - paraHp).coerceAtLeast(0L)
    }

    /** ¿Vale el viaje a la tienda solo por ellas? [cuantas]: las que podría comprar ([cuantasComprar]); se pregunta solo si lo demás se cumple. */
    fun valeElViaje(c: Cuenta?, sp: Long?, spMax: Int, bolsa: List<EnMochila>, desdeLasUltimasMs: Long?, cuantas: () -> Int): Boolean {
        val e = c?.compra ?: return false
        if (sp == null || spMax <= 0 || sp !in 0L..spMax.toLong() || e.porHora <= 0) return false
        if (sp * 100 > spMax.toLong() * SP_BAJO || lleva(bolsa, e.id) >= POCAS) return false
        if (desdeLasUltimasMs != null && desdeLasUltimasMs < PAUSA_DEL_VIAJE_MS) return false
        // Lo que gana con ellas, en horas de caza como la de ahora.
        return cuantas() * e.expPct / 100 / e.porHora >= VECES_EL_VIAJE * HORAS_DEL_VIAJE
    }

    private fun miles(n: Double): String = "%,d".format(Math.round(n)).replace(',', '.')

    /** Para el informe: lo que gasta su habilidad, lo que recupera, las pociones que se pagan solas y las que lleva. Vacío sin cuenta. */
    fun resumen(c: Cuenta?, bolsa: List<EnMochila>, nombre: (Int) -> String): String {
        c ?: return ""
        val partes = ArrayList<String>()
        partes += when {
            c.pide <= 0 -> "${c.habilidad} no le conviene aquí ni con SP de sobra"
            c.compra == null && c.alcanza >= 0.995 -> "con ${c.habilidad} gasta ≈ ${miles(c.pide)} de SP por hora y recupera ≈ ${miles(c.recupera)}: le alcanza sin pociones"
            c.patadas -> "con ${c.habilidad} gasta ≈ ${miles(c.pide)} de SP por hora y recupera ≈ ${miles(c.recupera)}: sin pociones le salen el ${(c.alcanza * 100).toInt()} % de las que le tocan"
            else -> "usar siempre ${c.habilidad} gasta ≈ ${miles(c.pide)} de SP por hora y recupera ≈ ${miles(c.recupera)}: sin pociones la usa con el " +
                "${(c.alcanza * 100).toInt()} % de los monstruos y a los demás les pega normal"
        }
        if (c.compra != null) partes += "le convienen ${c.compra.texto}" else if (c.pide > 0 && c.alcanza < 0.995) partes += "comprar pociones de SP no se paga solo"
        val lleva = bolsa.filter { it.itemId in Pociones.SP && it.cantidad > 0 }.groupBy { it.itemId }.mapValues { (_, l) -> l.sumOf { it.cantidad } }
        partes += if (lleva.isEmpty()) "no lleva pociones de SP" else "lleva " + lleva.entries.sortedByDescending { it.value }.joinToString(" y ") { (id, n) -> "$n ${nombre(id)}" }
        return partes.joinToString(" · ")
    }
}
