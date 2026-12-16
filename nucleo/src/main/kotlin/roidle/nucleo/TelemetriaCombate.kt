package roidle.nucleo

/**
 * Evidencia observada por cuenta. HP/SP son variaciones netas, no daño/curación ni coste por skill.
 * No atribuye abates o estados a una habilidad sin un evento explícito de lanzamiento.
 */
class TelemetriaCombate {
    data class Resumen(val segundos: Double, val abates: Int, val muertes: Int, val hpSube: Long, val hpBaja: Long,
        val spSube: Long, val spBaja: Long, val estados: Map<Int, Double>, val compartidos: Int = 0) {
        fun texto(): String = "última ventana %.0f s · %d monstruos · %d muertes · HP +%d/-%d · SP +%d/-%d (variaciones, no atribución)".format(segundos, abates, muertes, hpSube, hpBaja, spSube, spBaja) + " · propios ${abates-compartidos}, compartidos $compartidos" +
            if (estados.isEmpty()) " · sin estados observados" else " · estados (tiempo observado): " + estados.entries.sortedBy { it.key }.joinToString(" ") { "${it.key}=${"%.0f".format(it.value * 100)}%" }
    }
    private var contexto: String? = null
    private var inicio = 0L
    private var ultimo = 0L
    private var hp: Long? = null
    private var sp: Long? = null
    private var hpSube = 0L; private var hpBaja = 0L
    private var spSube = 0L; private var spBaja = 0L
    private var abates = 0; private var muertes = 0; private var compartidos = 0
    private var activos = emptySet<Int>()
    private val tiempo = HashMap<Int, Long>()
    private var anterior: Resumen? = null

    @Synchronized fun observar(clave: String?, ahora: Long, hpActual: Long?, spActual: Long?, estados: Set<Int>, e: Evento) {
        if (clave != contexto || ahora < ultimo) {
            contexto = clave; inicio = ahora; ultimo = ahora
            hp = hpActual; sp = spActual; hpSube = 0; hpBaja = 0; spSube = 0; spBaja = 0; abates = 0; muertes = 0; compartidos = 0
            activos = estados.toSet(); tiempo.clear(); anterior = null
            if (clave != null && e is Evento.Abate) { abates++; if (e.compartido) compartidos++ }
            if (clave != null && e is Evento.Muerte) muertes++
            return
        }
        if (clave == null) return
        avanzar(ahora)
        if (e is Evento.Parametro) {
            if (e.nombre == "HP") { hp?.let { val d = e.valor - it; if (d > 0) hpSube += d else hpBaja -= d }; hp = e.valor }
            if (e.nombre == "SP") { sp?.let { val d = e.valor - it; if (d > 0) spSube += d else spBaja -= d }; sp = e.valor }
        }
        if (e is Evento.Abate) { abates++; if (e.compartido) compartidos++ }
        if (e is Evento.Muerte) muertes++
        if (e is Evento.Estados) activos = estados.toSet()
        if (ahora - inicio >= 300_000) {
            anterior = resumen(ahora)
            inicio = ahora; hpSube = 0; hpBaja = 0; spSube = 0; spBaja = 0; abates = 0; muertes = 0; compartidos = 0; tiempo.clear()
        }
    }
    private fun avanzar(ahora: Long) {
        val delta = (ahora - ultimo).coerceIn(0, 30_000)
        activos.forEach { id -> tiempo[id] = (tiempo[id] ?: 0L) + delta }
        ultimo = ahora
    }
    private fun resumen(ahora: Long): Resumen {
        val ms = (ahora - inicio).coerceAtLeast(1)
        return Resumen(ms / 1000.0, abates, muertes, hpSube, hpBaja, spSube, spBaja, tiempo.mapValues { (_, v) -> (v.toDouble() / ms).coerceIn(0.0, 1.0) }, compartidos)
    }
    @Synchronized fun ultimo(): Resumen? = if (contexto == null) null else resumen(ultimo).takeIf { it.segundos >= 10 } ?: anterior
    @Synchronized fun limpiar() { contexto = null; anterior = null }

    companion object {
        /** No mezclar configuraciones, mapas, niveles, habilidades aprendidas ni equipo. */
        fun clave(nombre: String, mapa: String, nivel: Long?, build: String?, cfg: org.json.JSONObject?, skills: List<SkillDelBot>, equipo: List<EnMochila>): String {
            val partes = listOf("modoDeAtaque", "postura", "skills", "suporte", "curaComoAtaque", "especiesVetadas").map { cfg?.opt(it)?.toString().orEmpty() }
            val h = skills.filter { it.nivel > 0 }.sortedBy { it.id }.joinToString(",") { "${it.id}:${it.nivel}" }
            // Consumir una flecha/bala no es un cambio de equipo. No reiniciar las ventanas por cantidad o índice.
            val eq = equipo.filter { it.equipado && it.cantidad > 0 }
                .map { "${it.puesto}:${it.itemId}:${it.refino}:${it.cartas.joinToString(".")}" }.sorted().joinToString(",")
            return "$nombre|$mapa|$nivel|$build|${partes.joinToString("|")}|$h|$eq"
        }
    }
}
