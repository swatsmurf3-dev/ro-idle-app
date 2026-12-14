package roidle.nucleo

/**
 * Los bonos de drop (v1.232). La **Goma de Mascar** (+100 % de drop, también en las cartas) se gana una vez por personaje en el piso 35 de
 * la Torre sem Fim y queda ligada a él. La app la usa sola al llegar al mapa de una salida de «Farmear el equipo», cuando todos buscan
 * piezas, y solo en los que pegan: el que solo apoya no mata y el bono no le serviría.
 *
 * Lo que la app no usa sola:
 * - la **Bênção da Fortuna** (el mismo bono; viene de la tienda de cash): se usa a mano;
 * - el **Cartão de Drop** (+10 %, 2 h): no es un objeto, es un bono de la tienda de votos (5 votos). La app no gasta votos: con ellos se
 *   compra también el VIP.
 *
 * La Goma y la Bênção ponen el mismo estado del juego (CASH_RECEIVEITEM, «Bônus de Drop (Goma ou Bênção)»): no se suman. Con ese estado
 * puesto no se usa otra.
 */
object BonoDeDrop {
    const val GOMA = 9000123
    const val BENCAO = 9000102
    /** El estado del juego del bono de la Goma o la Bênção (CASH_RECEIVEITEM). */
    const val ESTADO = 252
    /** Tras usarla, cuánto se espera a ver el estado puesto. */
    const val CONFIRMAR_MS = 15_000L
    /** Si no se vio el estado, cuánto no se intenta otra vez (lo que dura la Goma en el juego original). */
    const val PAUSA_MS = 30 * 60_000L

    /** Los de la salida que la usan: los que pegan (en minúsculas, para comparar nombres). */
    fun quienes(integrantes: List<PlanDeFarmeo.Integrante>): Set<String> =
        integrantes.filter { !it.apoyo }.map { it.nombre.trim().lowercase() }.toSet()

    /** La Goma que conviene usar ahora: la salida en su mapa ([quiere]), sin el bono puesto y con una en la mochila. */
    fun queUsar(bolsa: List<EnMochila>, activos: Set<Int>, quiere: Boolean): EnMochila? =
        if (!quiere || ESTADO in activos) null else bolsa.firstOrNull { it.itemId == GOMA && it.cantidad > 0 && it.puesto == 0L }

    private fun cuantas(bolsa: List<EnMochila>) = bolsa.filter { it.itemId == GOMA }.sumOf { it.cantidad }

    /**
     * El uso en una sesión, tic a tic (la sesión lo llama cazando, con la conexión estable y fuera de mandados). Usa una Goma, espera a
     * ver el estado puesto; si en [CONFIRMAR_MS] no aparece, no usa otra en [PAUSA_MS] (si se gastó, el bono puede estar con otro nombre;
     * si no se gastó, el juego no la dejó usar): así no se gastan todas seguidas.
     */
    class Uso {
        /** Cuándo se usó la última (null = no espera ninguna). */
        private var usadaEn: Long? = null
        private var antes = 0
        private var noAntes = 0L
        /** Las que puso su bono desde que se abrió la sesión. */
        var usadas = 0
            private set

        fun tic(ahora: Long, quiere: Boolean, bolsa: List<EnMochila>, activos: Set<Int>, usar: (EnMochila) -> Boolean, linea: (String) -> Unit): Boolean {
            val desde = usadaEn
            if (desde != null) {
                when {
                    ESTADO in activos -> {
                        usadaEn = null; usadas++
                        linea("Goma de Mascar: bono de drop puesto (+100 %, también en las cartas).")
                    }
                    ahora - desde > CONFIRMAR_MS -> {
                        usadaEn = null; noAntes = ahora + PAUSA_MS
                        linea(if (cuantas(bolsa) < antes) "Goma de Mascar: se gastó y no vi el bono de drop; no uso otra en 30 min."
                            else "Goma de Mascar: el juego no la usó; lo intento otra vez en 30 min.")
                    }
                }
                return false
            }
            if (ahora < noAntes) return false
            val o = queUsar(bolsa, activos, quiere) ?: return false
            if (!usar(o)) return false
            usadaEn = ahora; antes = cuantas(bolsa)
            linea("Goma de Mascar: la uso para la salida a farmear (+100 % de drop; " +
                (if (antes - 1 <= 0) "era la única" else "me quedan ${antes - 1}") + ").")
            return true
        }
    }
}
