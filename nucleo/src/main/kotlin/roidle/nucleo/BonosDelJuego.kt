package roidle.nucleo

/**
 * Los bonos por tiempo que la app no aprovechaba (v1.316):
 * - los **eventos del equipo del juego**: por unas horas, más drop o reaparición más rápida, con un ícono de estado («Evento de Drop»,
 *   1904; «Evento de Respawn», 1905). La guía del juego: «Fique caçando enquanto ele dura: vale para o Bot também». La app salía igual a
 *   refinar o al almacén: ahora esos mandados esperan a que termine (el almacén, salvo con la mochila muy llena);
 * - los **bonos de EXP por tiempo** que dice el bot del juego (`contexto.bonusTemporariosAtivos`, [EstadoBot.bonosTemporales]): con uno
 *   puesto se caza donde más EXP da, como con los objetos de EXP de la v1.264 ([BonoDeExp.quiereMasExp]), que la app solo reconocía por
 *   sus íconos conocidos.
 *
 * El evento de EXP del juego (CASH_PLUSEXP) no tiene un número de ícono en el cliente que la app pueda leer: no entra.
 */
object BonosDelJuego {
    /** «Evento de Drop»: «Aumenta a chance de drop» (no las cartas de MVP). */
    const val EVENTO_DROP = 1904
    /** «Evento de Respawn»: «Os monstros renascem mais rápido (menos MVPs e o Covil)». */
    const val EVENTO_REAPARICION = 1905

    /** Con la mochila a este % o más, el almacén no espera al evento: con peso alto se caza peor. */
    const val PESO_QUE_NO_ESPERA = 85

    enum class Evento(val texto: String) { DROP("el evento de drop"), REAPARICION("el evento de reaparición") }

    /** Los eventos del juego que dicen los íconos de [estados] (los de cualquiera de tus personajes: valen para todo el servidor). */
    fun eventos(estados: Collection<Int>): Set<Evento> = buildSet {
        if (EVENTO_DROP in estados) add(Evento.DROP)
        if (EVENTO_REAPARICION in estados) add(Evento.REAPARICION)
    }

    /** «el evento de drop del juego» o «los eventos de drop y de reaparición del juego»; null si no hay ninguno. */
    fun texto(eventos: Set<Evento>): String? = when (eventos.size) {
        0 -> null
        1 -> eventos.first().texto + " del juego"
        else -> "los eventos de drop y de reaparición del juego"
    }

    /** Si un mandado que puede esperar (refinar, guardar en el almacén) espera ahora: con un evento puesto, salvo el peso en [pesoPct]. */
    fun aplazar(eventos: Set<Evento>, pesoPct: Long? = null): Boolean =
        eventos.isNotEmpty() && (pesoPct == null || pesoPct < PESO_QUE_NO_ESPERA)

    /** Tiene un bono de EXP por tiempo puesto que todavía suma (le sirve la EXP de base o la de clase). */
    fun quiereExp(bonosTemporales: List<String>?, baseSirve: Boolean, claseSirve: Boolean): Boolean =
        !bonosTemporales.isNullOrEmpty() && (baseSirve || claseSirve)
}
