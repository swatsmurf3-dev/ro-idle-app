package roidle.nucleo

/** Compatibilidad de una build con los puntos ya invertidos. No resetea ni elige por DPS imaginario. */
object AsesorDeBuild {
    data class Evaluacion(val build: Build, val puntosFuera: Int, val faltanAtributos: Int, val puntosSkillFuera: Int, val faltanSkills: Int, val bloqueos: List<String>)
    fun evaluar(b: Build, nivel: Int, atributos: Atributos, aprendidas: Map<Int, Int>, clase: Int? = null, conocimiento: ConocimientoHabilidades = ConocimientoHabilidades.local): Evaluacion {
        val obj = b.fase(nivel)?.objetivo ?: atributos
        val final = b.fases.lastOrNull()?.objetivo ?: obj
        val actual = atributos.lista()
        fun coste(desde: Int, hasta: Int) = (desde.coerceAtLeast(1) until hasta.coerceAtMost(99)).sumOf { SeguirBuild.costo(it) }
        val fuera = actual.zip(final.lista()).sumOf { (a, f) -> coste(f, a) }
        val faltan = actual.zip(obj.lista()).sumOf { (a, f) -> coste(a, f) }
        val metas = b.habilidades.associate { it.id to it.nivel }
        val fueraSkill = aprendidas.entries.filter { it.key != 1 }.sumOf { (id,n) -> (n - (metas[id] ?: 0)).coerceAtLeast(0) }
        val faltanSkill = metas.entries.filter { it.key != 1 }.sumOf { (id,n) -> (n - (aprendidas[id] ?: 0)).coerceAtLeast(0) }
        val bloqueos = b.habilidades.filter { it.id != 1 }.mapNotNull { h ->
            val req = conocimiento.faltantes(clase, h.id, metas)
            val max = conocimiento.skills[h.id]?.max ?: 0
            when { max > 0 && h.nivel > max -> "${h.nombre}: meta supera nivel de wiki $max"
                req.isNotEmpty() -> "${h.nombre}: requisitos ausentes en guía " + req.joinToString { "${it.id} Nv${it.nivel}" }
                else -> null }
        }
        return Evaluacion(b, fuera, faltan, fueraSkill, faltanSkill, bloqueos)
    }
    fun ordenar(builds: List<Build>, clase: Int?, nivel: Int, atributos: Atributos, aprendidas: Map<Int, Int>): List<Evaluacion> {
        val n = clase?.let { SeguirBuild.CLASES[it] } ?: return emptyList()
        // Ya renacido, contra la parte trascendida de cada build que la trae (v1.239): sus 52 puntos de más y sus habilidades.
        return builds.filter { n in it.camino }.map { evaluar(it.paraClase(clase),nivel,atributos,aprendidas,clase) }
            .sortedWith(compareBy<Evaluacion> { it.bloqueos.size }.thenBy { it.puntosFuera }.thenBy { it.puntosSkillFuera }.thenBy { it.faltanAtributos }.thenBy { it.faltanSkills })
    }
}
