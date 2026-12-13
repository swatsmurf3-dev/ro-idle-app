package roidle.nucleo

/**
 * Lo que se hace solo, sin pasar por el piloto de misiones (v1.214; antes solo la Jornada): recibir lo que quedó listo y no ocupa decisión
 * (la Jornada, los contratos del tablero, las páginas del Álbum de Memorias) y aceptar las páginas rasgadas que cayeron cazando (no ocupan
 * vaga y solo cuentan lo cazado después de aceptarlas). Un contrato listo sigue ocupando su vaga hasta recibirlo: con «Upar com o Quadro»
 * el juego acepta solo el contrato siguiente, pero el listo se quedaba ahí y el tablero no avanzaba. Lo que está en la cola del piloto lo
 * hace el piloto; lo que pide elegir un arma, también.
 */
object MisionesSolas {
    /** De dónde se recibe solo lo que queda listo. */
    private val SE_RECIBEN = setOf("jornada", "tablero", "album")

    /** (acción del canal nuevo, misión), en orden: primero lo que paga («receber»), después lo que se acepta («aceitar»). */
    fun pendientes(lista: ListaDeMisiones?, cola: Collection<String> = emptyList()): List<Pair<String, Mision>> {
        lista ?: return emptyList()
        val recibir = ArrayList<Pair<String, Mision>>()
        val aceptar = ArrayList<Pair<String, Mision>>()
        for (m in lista.misiones) {
            if (m.id in cola) continue
            when {
                m.lista && m.origen in SE_RECIBEN && m.armas.size <= 1 -> recibir += "receber" to m
                m.origen == "album" && !m.aceptada && m.sePuedeAceptar -> aceptar += "aceitar" to m
            }
        }
        return recibir + aceptar
    }

    /** En palabras, para el registro: «Tablero: recibo el contrato «Cazar 30× Zangão».». */
    fun texto(acao: String, m: Mision): String = when (m.origen) {
        "jornada" -> "Jornada de Midgard: recibo «${m.nombre}»."
        "tablero" -> "Tablero: recibo el contrato «${m.nombre}»."
        "album" -> if (acao == "aceitar") "Álbum de Memorias: acepto la página «${m.nombre}» (cuenta lo que caces desde ahora)."
            else "Álbum de Memorias: finalizo la página «${m.nombre}»."
        else -> (if (acao == "aceitar") "Acepto" else "Recibo") + " «${m.nombre}»."
    }
}
