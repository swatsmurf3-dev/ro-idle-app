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
 * v1.317: también los íconos de los bonos de EXP que no son objetos ([ESTADOS_EXP]): el evento de EXP del juego («EXP Event», CASH_PLUSEXP,
 * el 250 de la tabla del cliente; la v1.316 no lo había encontrado), el de los votos y el de Twitch.
 */
object BonosDelJuego {
    /** «Evento de Drop»: «Aumenta a chance de drop» (no las cartas de MVP). */
    const val EVENTO_DROP = 1904
    /** «Evento de Respawn»: «Os monstros renascem mais rápido (menos MVPs e o Covil)». */
    const val EVENTO_REAPARICION = 1905

    /** «EXP Event» (CASH_PLUSEXP), «Bônus de EXP por votos» y «Bônus de EXP da Twitch»: más EXP por un rato. */
    const val EVENTO_EXP = 250
    const val EXP_POR_VOTOS = 1916
    const val EXP_DE_TWITCH = 1920
    val ESTADOS_EXP = setOf(EVENTO_EXP, EXP_POR_VOTOS, EXP_DE_TWITCH)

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

    /**
     * Tiene un bono de EXP por tiempo puesto que todavía suma (le sirve la EXP de base o la de clase): uno que dice el bot
     * ([bonosTemporales]) o el ícono de uno de [ESTADOS_EXP] en sus [estados].
     */
    fun quiereExp(bonosTemporales: List<String>?, baseSirve: Boolean, claseSirve: Boolean, estados: Collection<Int> = emptySet()): Boolean =
        (!bonosTemporales.isNullOrEmpty() || estados.any { it in ESTADOS_EXP }) && (baseSirve || claseSirve)
}
