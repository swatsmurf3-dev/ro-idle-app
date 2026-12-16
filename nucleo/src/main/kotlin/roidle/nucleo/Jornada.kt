package roidle.nucleo

/**
 * La Jornada de Midgard (v1.185; wiki «Jornada de Midgard»): una misión por cada monstruo de cada mapa, con la meta de cuántos de
 * ese monstruo viven ahí; solo cuenta el abate en ese mapa (en grupo, también el de un compañero en el mismo mapa, en cualquier
 * canal). Anda sola, sin vaga: es solo cazar. Cada misión paga EXP de base y de clase según el nivel del mapa (menos de 40: 600 y
 * 400; de 40 a 69: 3.000 y 2.000; 70 o más: 9.000 y 6.000). La wiki aconseja pasar unos minutos en cada mapa: lo pendiente de cada
 * uno suma a lo que rinde cazar ahí, repartido en lo que tarda en completarse.
 */
object Jornada {
    /** Una misión que falta: su monstruo ([mob]; null si no se sabe), cuántos abates faltan y la EXP de base y de clase que paga. */
    data class Mision(val mob: Int?, val faltan: Long, val expBase: Long, val expClase: Long)

    /** Lo que falta en un mapa: sus misiones. */
    data class Pendiente(val lista: List<Mision>) {
        val misiones: Int get() = lista.size
        val faltan: Long get() = lista.sumOf { it.faltan }
        val expBase: Long get() = lista.sumOf { it.expBase }
        val expClase: Long get() = lista.sumOf { it.expClase }
    }

    /** El premio de una misión (EXP de base, de clase) por el nivel del mapa. */
    fun premio(nivelMapa: Int): Pair<Long, Long> = when {
        nivelMapa >= 70 -> 9_000L to 6_000L
        nivelMapa >= 40 -> 3_000L to 2_000L
        else -> 600L to 400L
    }

    /** Lo menos en que se reparte el premio: 20 min, para no cambiar de mapa por un abate suelto. */
    const val HORAS_MINIMAS = 1.0 / 3

    /**
     * Lo que falta de la Jornada, por mapa: las misiones de la Jornada sin terminar con su mapa y su meta. [nivelDelMapa]: el nivel del
     * mapa para el premio (null = no se sabe: no se cuenta).
     */
    fun pendientes(lista: ListaDeMisiones?, nivelDelMapa: (String) -> Int?): Map<String, Pendiente> {
        lista ?: return emptyMap()
        val m = HashMap<String, MutableList<Mision>>()
        for (x in lista.misiones) {
            if (x.origen != "jornada" || x.lista || x.estado == "concluida" || x.estado == "bloqueada") continue
            val o = x.objetivos.firstOrNull { !it.completo && !it.mapa.isNullOrBlank() && (it.total ?: 0) > 0 } ?: continue
            val mapa = o.mapa!!.substringBefore('@')
            val faltan = ((o.total ?: 0) - (o.actual ?: 0)).coerceAtLeast(0)
            if (faltan <= 0) continue
            val (b, c) = premio(nivelDelMapa(mapa) ?: continue)
            m.getOrPut(mapa) { ArrayList() } += Mision(o.monstruo, faltan, b, c)
        }
        return m.mapValues { Pendiente(it.value) }
    }

    /**
     * La EXP de base por hora que suma lo pendiente de un mapa cazando a [abatesHora]: cada misión, su premio repartido en lo que tarda
     * en juntar los abates que faltan de SU monstruo ([parte]: qué parte de los abates es ese monstruo; 0 si el bot no lo caza, es jefe
     * o no se sabe cuál es), no menos de [HORAS_MINIMAS]. Una misión de un monstruo que el bot no caza no suma nada (antes quedaba
     * sumando para siempre).
     */
    fun expHora(p: Pendiente?, abatesHora: Double, parte: (Int?) -> Double): Double {
        if (p == null || abatesHora <= 0) return 0.0
        return p.lista.sumOf { mi ->
            val ritmo = abatesHora * parte(mi.mob)
            if (ritmo <= 0 || mi.faltan <= 0) 0.0 else mi.expBase / maxOf(mi.faltan / ritmo, HORAS_MINIMAS)
        }
    }

    /**
     * Qué parte de los abates de un mapa es cada monstruo: los que el bot caza ([spawn]: monstruo y cuántos hay, sin jefes ni los de
     * [evitar]), en proporción a cuántos hay (como reparte el motor). 0 para los demás.
     */
    fun partes(spawn: List<Pair<MonstruoInfo, Int>>, evitar: Set<Int>): (Int?) -> Double {
        val caza = spawn.filter { (mo, n) -> !mo.jefe && mo.id !in evitar && n > 0 }
        val total = caza.sumOf { it.second }.toDouble()
        val por = caza.associate { it.first.id to it.second / total }
        return { id -> if (id == null || total <= 0) 0.0 else por[id] ?: 0.0 }
    }

    /** Las listas para recibir (por si el servidor pide «Receber» para pagar la EXP). */
    fun listas(lista: ListaDeMisiones?): List<Mision_> = lista?.misiones.orEmpty().filter { it.origen == "jornada" && it.lista }

    /** «3 misiones de la Jornada (faltan 120 monstruos, +9.000 EXP)». */
    fun texto(p: Pendiente): String = "${p.misiones} misi${if (p.misiones == 1) "ón" else "ones"} de la Jornada (faltan ${p.faltan} monstruos, +${"%,d".format(p.expBase)} EXP)"
}

/** La misión de la lista (para no confundirla con [Jornada.Mision]). */
private typealias Mision_ = roidle.nucleo.Mision
