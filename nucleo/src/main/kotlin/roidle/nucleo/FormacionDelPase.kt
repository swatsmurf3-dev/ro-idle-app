package roidle.nucleo

import kotlin.math.abs

/** Ensayo conservador dentro del mismo mapa y grupo: mide contadores del pase, no abates inferidos. */
object FormacionDelPase {
    data class Persona(val nombre: String, val atacante: Boolean, val apoyo: Boolean)
    data class Parejas(val a: List<String>, val b: List<String>)
    /** El segundo dúo debe ser autosuficiente en ataque; los apoyos puros permanecen con el líder. */
    fun parejas(personas: List<Persona>): Parejas? {
        if (personas.size != 4 || personas.map { it.nombre }.distinct().size != 4) return null
        val lider = personas.first()
        val otras = personas.drop(1)
        for (companero in otras.sortedByDescending { it.apoyo }) {
            val b = otras.filter { it != companero }
            if ((lider.atacante || companero.atacante) && b.all { it.atacante && !it.apoyo })
                return Parejas(listOf(lider.nombre, companero.nombre), b.map { it.nombre })
        }
        return null
    }
    data class Contador(val persona: String, val id: String, val semanal: Boolean, val total: Int)
    fun muestra(estados: Map<String, EstadoDelPase?>, mob: Int): Map<Contador, Int>? {
        if (estados.values.any { it == null }) return null
        return estados.flatMap { (nombre, pase) ->
            pase!!.misiones.filter { it.mobId == mob && it.id.isNotBlank() && (it.paga || it.concluida) }
                .map { Contador(nombre,it.id,it.semanal,it.alvo) to it.progreso.coerceIn(0,it.alvo) }
        }.toMap()
    }
    fun activos(muestra: Map<Contador, Int>): Set<Contador> =
        muestra.filter { (k,v) -> v < k.total }.keys
    /** Null = misión reiniciada, desaparecida o muestra incompleta. Nunca se interpreta como cero. */
    fun avance(inicio: Map<Contador,Int>, fin: Map<Contador,Int>, claves: Set<Contador>): Map<String,Int>? {
        if (claves.isEmpty() || claves.any { it !in inicio || it !in fin || fin.getValue(it) < inicio.getValue(it) }) return null
        return claves.groupBy { it.persona }.mapValues { (_,l) -> l.sumOf { fin.getValue(it)-inicio.getValue(it) } }
    }
    /** Ventanas de igual duración: nadie activo pierde crédito y el total aumenta al menos 10 %. */
    fun mejora(base: Map<String,Int>, prueba: Map<String,Int>): Boolean =
        base.isNotEmpty() && base.keys == prueba.keys && base.values.sum() > 0 &&
            base.keys.all { prueba.getValue(it) > 0 && prueba.getValue(it) >= base.getValue(it) * 0.8 } &&
            prueba.values.sum() >= base.values.sum() * 1.1

    fun distancia(a: Pair<Int,Int>, b: Pair<Int,Int>) = maxOf(abs(a.first-b.first),abs(a.second-b.second))
    fun separados(p: Parejas, posiciones: Map<String,Pair<Int,Int>>): Boolean {
        if ((p.a+p.b).any { it !in posiciones }) return false
        val a = p.a.map { posiciones.getValue(it) }; val b = p.b.map { posiciones.getValue(it) }
        return distancia(a[0],a[1]) <= 5 && distancia(b[0],b[1]) <= 5 &&
            a.all { x -> b.all { y -> distancia(x,y) >= 4 } }
    }
}
