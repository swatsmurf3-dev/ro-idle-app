package roidle.nucleo

/** Evidencias independientes: abate propio con especie exacta y crédito del pase enviado por el servidor. */
class VerificadorDelPase(val mob: Int, val lugar: String, val desde: Long) {
    private data class Mision(val id: String, val semanal: Boolean, val total: Int)
    private data class Cuenta(
        var correctos: Int = 0, var otros: Int = 0, var ultimoOtro: Long? = null,
        var ultimoCorrecto: Long? = null, var otraEspecie: Long? = null,
        var inicio: Map<Mision,Int>? = null, var anterior: Map<Mision,Int>? = null,
        var ultimoPase: Long? = null, var ultimoAvance: Long? = null,
        var avance: Int = 0, var pendientes: Int = 0, var primeraMuestra: Long? = null
    )
    private val cuentas = HashMap<String,Cuenta>()
    private fun cuenta(nombre: String) = cuentas.getOrPut(nombre) { Cuenta() }
    fun abate(nombre: String, lugarActual: String, especie: Long, ahora: Long) {
        if (nombre.isBlank() || lugarActual != lugar || especie <= 0 || ahora < desde) return
        val c = cuenta(nombre)
        if (especie == mob.toLong()) { c.correctos++; c.ultimoCorrecto = ahora }
        else { c.otros++; c.ultimoOtro = ahora; c.otraEspecie = especie }
    }
    fun pase(nombre: String, lugarActual: String, estado: EstadoDelPase, ahora: Long) {
        if (nombre.isBlank() || lugarActual != lugar || ahora < desde) return
        val c = cuenta(nombre)
        val misiones = estado.misiones.filter { it.mobId == mob && it.id.isNotBlank() }
        val todas = misiones.associate { Mision(it.id,it.semanal,it.alvo) to it.progreso.coerceIn(0,it.alvo) }
        val activas = misiones.filter { it.paga && it.pendiente }
        c.pendientes = activas.sumOf { it.faltan }
        val anterior = c.anterior
        val inicio = c.inicio
        if (anterior == null || inicio == null || inicio.keys.any { it !in todas || todas.getValue(it) < (anterior[it] ?: 0) }) {
            c.inicio = activas.associate { Mision(it.id,it.semanal,it.alvo) to it.progreso.coerceIn(0,it.alvo) }
            c.avance = 0; c.ultimoAvance = null; c.primeraMuestra = ahora
        } else {
            val total = inicio.entries.sumOf { (k,v) -> todas.getValue(k) - v }
            if (total > c.avance) c.ultimoAvance = ahora
            c.avance = total
            // Objetivos que aparecen después se miden desde su primera lectura, no desde cero.
            val nuevas = activas.associate { Mision(it.id,it.semanal,it.alvo) to it.progreso.coerceIn(0,it.alvo) }.filterKeys { it !in inicio }
            if (nuevas.isNotEmpty()) c.inicio = inicio + nuevas
        }
        c.anterior = todas; c.ultimoPase = ahora
    }
    data class Informe(val correctos: Int, val otros: Int, val otraEspecie: Long?, val avance: Int,
        val pendientes: Int?, val estadoCaza: String, val estadoCredito: String)
    fun informe(nombre: String, ahora: Long, mismoLugar: Boolean, filtros: Boolean?, bot: Boolean?, apoyo: Boolean): Informe {
        val c = cuentas[nombre] ?: Cuenta()
        fun reciente(t: Long?, ms: Long) = t != null && ahora-t in 0..ms
        val caza = when {
            !mismoLugar -> "fuera del mapa/canal"
            bot == false -> "bot apagado"
            filtros == false -> "filtros incorrectos"
            reciente(c.ultimoOtro,120_000) -> "baja ajena al objetivo detectada"
            apoyo -> "apoyo; no requiere bajas propias"
            reciente(c.ultimoCorrecto,120_000) -> "baja propia del objetivo confirmada"
            ahora-desde >= 120_000 && c.correctos == 0 && c.otros == 0 -> "sin avisos de baja atribuibles"
            ahora-desde >= 120_000 -> "sin bajas propias recientes"
            else -> "esperando evidencia de bajas"
        }
        val credito = when {
            !mismoLugar -> "no comparable fuera del mapa/canal"
            !reciente(c.ultimoPase,90_000) -> "sin lectura reciente del pase"
            c.pendientes == 0 -> if (c.avance > 0) "progreso confirmado; sin pendientes" else "sin misión pendiente de esta especie"
            reciente(c.ultimoAvance,120_000) -> "progreso confirmado"
            c.primeraMuestra?.let { ahora-it >= 120_000 } == true -> "sin avance reciente"
            else -> "midiendo crédito del servidor"
        }
        return Informe(c.correctos,c.otros,c.otraEspecie,c.avance,c.pendientes.takeIf { reciente(c.ultimoPase,90_000) },caza,credito)
    }
}
