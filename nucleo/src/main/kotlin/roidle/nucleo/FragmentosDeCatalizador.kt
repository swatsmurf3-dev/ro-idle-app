package roidle.nucleo

/**
 * Los Fragmentos de Catalizador de Runa (v1.291, Angel: «haz que cambie los fragmentos sola»). Caen cazando («¡Encontraste un Fragmento
 * de Catalizador de Runa! Junta 20 y cámbialos por un Catalizador de Runa (doble clic en el fragmento)»); pesan 0 y no se venden. El
 * Catalizador sirve para lapidar una runa (la ventana de Runas: 1 Catalizador y 2.000.000 de zeny), y eso la app no lo hace: solo junta.
 *
 * El doble clic es el uso de siempre (CZ_USE_ITEM, 0x0439: el cliente no trata el fragmento aparte) y el cambio lo hace el servidor:
 * con 20 o más, 20 Fragmentos por 1 Catalizador; con menos, solo avisa cuántos faltan. Puede negarse en medio de un intercambio con otro
 * jugador o con la mochila demasiado pesada («nada foi cobrado»).
 */
object FragmentosDeCatalizador {
    const val FRAGMENTO = 9000163
    const val CATALIZADOR = 9000162
    const val POR_CATALIZADOR = 20
    /** Tras usar un fragmento, cuánto se espera a ver el cambio en la mochila. */
    const val CONFIRMAR_MS = 15_000L
    /** Si el cambio no se vio, cuánto no se intenta otra vez. */
    const val PAUSA_MS = 30 * 60_000L

    fun fragmentos(bolsa: List<EnMochila>) = bolsa.filter { it.itemId == FRAGMENTO }.sumOf { it.cantidad }
    fun catalizadores(bolsa: List<EnMochila>) = bolsa.filter { it.itemId == CATALIZADOR }.sumOf { it.cantidad }

    /** El fragmento que se usa para cambiar: con [POR_CATALIZADOR] o más entre todos; null si no alcanzan. */
    fun queUsar(bolsa: List<EnMochila>): EnMochila? =
        if (fragmentos(bolsa) < POR_CATALIZADOR) null else bolsa.firstOrNull { it.itemId == FRAGMENTO && it.cantidad > 0 }

    /**
     * El cambio en una sesión, tic a tic (la sesión lo llama con la conexión estable, fuera de mandados y de viajes). Usa un fragmento
     * y espera a ver en la mochila menos fragmentos o un Catalizador más; si en [CONFIRMAR_MS] no cambia nada, no lo intenta en
     * [PAUSA_MS] (el juego no quiso). Un cambio por vez: con 40, el segundo va en el tic siguiente al primero.
     */
    class Cambio {
        private var usadoEn: Long? = null
        private var fragmentosAntes = 0
        private var catalizadoresAntes = 0
        private var noAntes = 0L
        /** Los Catalizadores que sacó desde que se abrió la sesión. */
        var cambiados = 0
            private set

        fun tic(ahora: Long, bolsa: List<EnMochila>, usar: (EnMochila) -> Boolean, linea: (String) -> Unit): Boolean {
            val desde = usadoEn
            if (desde != null) {
                val f = fragmentos(bolsa); val c = catalizadores(bolsa)
                when {
                    f < fragmentosAntes || c > catalizadoresAntes -> {
                        usadoEn = null; cambiados++
                        linea("Fragmentos de Catalizador: cambié $POR_CATALIZADOR por 1 Catalizador de Runa (tengo $c; " +
                            (if (f == 1) "queda 1 fragmento" else "quedan $f fragmentos") + ").")
                    }
                    ahora - desde > CONFIRMAR_MS -> {
                        usadoEn = null; noAntes = ahora + PAUSA_MS
                        linea("Fragmentos de Catalizador: el juego no los cambió; lo intento otra vez en 30 min.")
                    }
                }
                return false
            }
            if (ahora < noAntes) return false
            val o = queUsar(bolsa) ?: return false
            if (!usar(o)) return false
            usadoEn = ahora; fragmentosAntes = fragmentos(bolsa); catalizadoresAntes = catalizadores(bolsa)
            return true
        }
    }
}
