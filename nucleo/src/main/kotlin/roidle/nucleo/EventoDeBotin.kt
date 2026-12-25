package roidle.nucleo

/**
 * El Evento de Botín del servidor (v1.352, Angel: «Sí a las dos», contar el VIP, el bono y el evento al planear las salidas). Que está puesto lo dice
 * su estado ([BonoDeDrop.ESTADO_EVENTO]); de cuánto es, solo el anuncio del chat, que el servidor manda al empezar y a cada uno que entra:
 * - «Evento de Drop! +50% de chance de drop nos itens e cartas dos monstros (menos caixas, baús e MVPs) por 24 horas, em todos os canais. Bom farm!»
 * - «Evento de Drop ativo: +50% de chance de drop … Vale em todos os canais. Termina em 3 h.»
 *
 * Es el mismo para todos: lo que oye una cuenta vale para las demás.
 */
object EventoDeBotin {
    /**
     * Los paquetes en que puede venir: los avisos del servidor (ZC_BROADCAST, BROADCAST2 y BROADCAST4), su mensaje a uno mismo
     * (ZC_NOTIFY_PLAYERCHAT) y ZC_NPC_CHAT. El de lo que dicen los demás jugadores (ZC_NOTIFY_CHAT, 141) no: cualquiera podría escribirlo.
     */
    val PAQUETES = setOf(154, 451, 2079, 142, 705)

    private val NOMBRE = Regex("evento de (?:drop|bot)", RegexOption.IGNORE_CASE)
    private val CUANTO = Regex("""\+\s?(\d{1,4})\s?% de (?:chance de |probabilidad de )?(?:drop|bot)""", RegexOption.IGNORE_CASE)

    /** El último % anunciado (null = todavía no se oyó ninguno). Solo cuenta con el estado del evento puesto. */
    @Volatile var porcentaje: Int? = null

    /** El % que dice [texto], si es el anuncio del evento de botín. */
    fun leer(texto: String): Int? {
        val desde = NOMBRE.find(texto) ?: return null
        return CUANTO.find(texto, desde.range.last)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..1000 }
    }

    /** Lo que trae un aviso ([datos], el paquete entero). True si cambió el %. */
    fun recibir(datos: ByteArray): Boolean {
        // El nombre y el número van en ASCII: sirve igual venga en UTF-8 o en el juego de letras viejo.
        val p = leer(String(datos, Charsets.ISO_8859_1)) ?: return false
        if (p == porcentaje) return false
        porcentaje = p
        return true
    }
}

/**
 * Por cuánto se multiplica la chance de lo que mata uno (v1.352): [propio], sus bonos sumados (VIP, el objeto de botín, los votos, Twitch); [evento], el
 * del servidor, que multiplica por encima y no vale en los MVP. [detalle], cada bono con su %, para decirlo; [sinOir], que el evento está puesto y no
 * se oyó de cuánto es (no se cuenta).
 */
data class BonosDeBotin(val propio: Double = 1.0, val evento: Double = 1.0, val detalle: String = "", val sinOir: Boolean = false) {
    fun para(jefe: Boolean): Double = if (jefe) propio else propio * evento

    companion object {
        /** El de un grupo que mata junto: el promedio de los suyos (no se sabe quién remata a cada monstruo). */
        fun promedio(l: List<BonosDeBotin>): BonosDeBotin = if (l.isEmpty()) BonosDeBotin() else BonosDeBotin(l.map { it.propio }.average(), l.maxOf { it.evento })

        /** «VIP +20 %, Twitch +15 % y Goma de mascar +100 %». */
        fun lista(partes: List<Pair<Int, String>>): String = partes.map { (pct, n) -> "$n +$pct %" }
            .let { if (it.size < 2) it.joinToString() else it.dropLast(1).joinToString(", ") + " y " + it.last() }

        /** «Knight: VIP +20 % y Goma de mascar +100 %; Evento de Botín +50 %», o vacío si nadie tiene ninguno. */
        fun texto(porQuien: List<Pair<String, BonosDeBotin>>): String {
            val suyos = porQuien.filter { it.second.detalle.isNotBlank() }.groupBy({ it.second.detalle }, { it.first })
                .map { (d, q) -> q.joinToString(" y ") + ": " + d }
            val evento = porQuien.maxOfOrNull { it.second.evento }?.takeIf { it > 1.0 }?.let { "Evento de Botín +${Math.round((it - 1) * 100)} %" }
                ?: if (porQuien.any { it.second.sinOir }) "sin el Evento de Botín, que está puesto (el juego no dijo de cuánto es)" else null
            return (suyos + listOfNotNull(evento)).joinToString("; ")
        }
    }
}
