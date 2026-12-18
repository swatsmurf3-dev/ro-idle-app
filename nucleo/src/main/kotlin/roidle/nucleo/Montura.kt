package roidle.nucleo

/**
 * El Peco Peco (v1.277): la app se sube sola cuando le conviene.
 *
 * En este juego el Peco Peco no se alquila: viene con la habilidad Montar Peco Peco (Montaria, KN_RIDING, [Maestrias.MONTARIA]) del
 * Caballero, el Cruzado, el Lord Caballero y el Paladín, que pide Aguante (Vigor) 1. El juego se sube con el botón «Montar» de la mochila,
 * que manda `CZ_RAGIDLE_MONTAR_PECO` (4003, solo el opcode; gratis), y se baja con «Desmontar» (`CZ_REQ_CARTOFF`, [Sesion.desmontar]).
 * El botón sale solo si la habilidad está aprendida (`estadoDoBotao` del cliente); si no, el servidor contesta que hay que aprenderla.
 *
 * Montado (motor del juego, `pc_isriding`): +1.000 de peso máximo y camina más rápido (como con Aumentar AGI); con lanza, la Maestría de
 * Lanza da 5 por nivel y al mediano le pega como al grande; Blandir Lanza solo sale así. Pero el golpe tarda un 50 % más, 10 % menos por
 * cada nivel de Maestría de Caballería ([Maestrias.MAESTRIA_CABALLERIA]): con el 5, igual que a pie. Medido con el motor del juego
 * (Caballero de lanza y Cruzado de lanza con Perforar y Crux Divinum, Caballero de Impacto de Tyr; del 70 al 99): con la Maestría de
 * Caballería 5 mata lo mismo o más que a pie (con lanza, del 0 al +15 %); sin ella, entre un 1 y un 34 % menos.
 */
object Montura {
    /** `CZ_RAGIDLE_MONTAR_PECO`: el botón «Montar» de la mochila del juego (0x0fa3, 2 bytes). */
    const val CZ_MONTAR = 0x0FA3

    /** El bit de la montura en el estado del personaje (`effectState` de ZC_STATE_CHANGE; `EffectState.RIDING` del cliente). */
    const val OPCION_MONTADO = 0x20

    /** El nivel de Maestría de Caballería con el que montado el golpe tarda lo mismo que a pie. */
    const val CABALLERIA_SIN_CASTIGO = 5

    fun pedido(): ByteArray = Escritor(2).u16(CZ_MONTAR).bytes()

    /**
     * Por qué conviene subir al Peco Peco con estas habilidades ([niveles]: id → nivel) y lo que lanza su bot ([usaElBot]); null si no
     * conviene. Hace falta saber Montar Peco Peco y que, montado, no pegue más lento (Maestría de Caballería 5) o que su bot use Blandir
     * Lanza, que solo sale montado.
     */
    fun porQue(niveles: Map<Int, Int>, usaElBot: Set<Int>): String? {
        fun nv(id: Int) = niveles[id] ?: 0
        if (nv(Maestrias.MONTARIA) <= 0) return null
        val caballeria = nv(Maestrias.MAESTRIA_CABALLERIA)
        if (caballeria >= CABALLERIA_SIN_CASTIGO)
            return "con ${Maestrias.nombre(Maestrias.MAESTRIA_CABALLERIA)} $caballeria pega igual de rápido, carga 1.000 más y camina más rápido"
        if (nv(Maestrias.BRANDIR_LANZA) > 0 && Maestrias.BRANDIR_LANZA in usaElBot)
            return "su bot usa ${Maestrias.nombre(Maestrias.BRANDIR_LANZA)}, que solo sale montado; el golpe tarda un ${(500 - 100 * caballeria) / 10}% más"
        return null
    }

    fun conviene(niveles: Map<Int, Int>, usaElBot: Set<Int>): Boolean = porQue(niveles, usaElBot) != null

    /**
     * Cuánto esperar antes de pedirlo otra vez si la vez anterior no subió ([intentos] ya hechos): 10, 20, 40 y luego cada 60 min (el
     * servidor no deja, por ejemplo, con una fantasía puesta: «não dá para montar disfarçado»).
     */
    fun espera(intentos: Int): Long = if (intentos <= 0) 0L else minOf(60L, 10L shl (intentos - 1).coerceAtMost(3)) * 60_000L
}
