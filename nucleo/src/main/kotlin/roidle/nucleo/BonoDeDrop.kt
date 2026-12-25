package roidle.nucleo

/**
 * Los objetos que suben el botín de los monstruos (v1.232; los tres, desde la v1.351, Angel: «que usen esos ítems cuando encienda "farmear
 * equipo"»). La app los usa sola en el mapa de una salida de «Farmear el equipo», y solo en los que pegan: el que solo apoya no mata y el bono
 * no le serviría.
 *
 * - **Bonificación de Drop (1 hora)**: del Álbum de Fantasías.
 * - **Goma de mascar** (+100 %, también en las cartas): una por personaje, del piso 35 de la Torre sin Fin.
 * - **Bendición de la Fortuna** (+100 %, también en las cartas): de la tienda de cash, suelta o en un paquete. Hasta la v1.350 se usaba a mano.
 *
 * Cómo se juntan, según el juego:
 * - **Entre ellos no se suman.** Usar otro con el bono puesto solo alarga el tiempo («Ya tienes +X % de botín activo… Usar otro extenderá el
 *   tiempo, y no se sumará al bono»): por eso va uno a la vez, y el siguiente cuando se acaba el anterior.
 * - **Con los demás bonos propios se suman**: VIP (+20 % en objetos, +10 % en cartas), Tarjeta de Botín de los votos (+10 %), Twitch (+15 %), el
 *   Cofre de la ciudad (cartas) y los de equipo y cartas.
 * - **El Evento de Botín del servidor multiplica por encima** de todo eso (también en los raros y en la carta de un monstruo común; no en los MVP).
 *
 * La Tarjeta de Botín de los votos no es un objeto y la app no gasta votos: con ellos se compra también el VIP.
 */
object BonoDeDrop {
    const val BONO_HORA = 9000174
    const val GOMA = 9000123
    const val BENDICION = 9000102
    /** En el orden en que se usan: primero lo que se gana jugando, al final lo de la tienda de cash. */
    val OBJETOS = listOf(BONO_HORA, GOMA, BENDICION)

    /** «Bono de botín (Goma o Bendición)» (CASH_RECEIVEITEM). */
    const val ESTADO = 252
    /** «Bendición de la Fortuna» (PERIOD_RECEIVEITEM_2ND). */
    const val ESTADO_BENDICION = 1084
    /** Con cualquiera de estos ya hay un bono puesto (los dos de arriba y las variantes del mismo bono en el cliente). */
    val ESTADOS = setOf(ESTADO, ESTADO_BENDICION, 922, 938, 983)
    /** «Evento de Botín» del servidor: multiplica por encima de los bonos, no frena ninguno. */
    const val ESTADO_EVENTO = 1904

    /** Tras usar uno, cuánto se espera a ver el bono puesto. */
    const val CONFIRMAR_MS = 15_000L
    /** Si no se vio, cuánto no se intenta otra vez. */
    const val PAUSA_MS = 30 * 60_000L
    /** Con menos que esto del tope de hoy no se empieza uno: el bono seguiría corriendo cuando la salida ya terminó. */
    const val QUEDA_MIN_MS = 10 * 60_000L

    /** Los nombres como en el juego en español. */
    private val NOMBRES = mapOf(BONO_HORA to "Bonificación de Drop (1 hora)", GOMA to "Goma de mascar", BENDICION to "Bendición de la Fortuna")
    fun nombre(item: Int): String = NOMBRES[item] ?: "objeto $item"

    /** Lo que da [item], en palabras (el juego no publica el % de la Bonificación de 1 hora). */
    private fun efecto(item: Int): String = if (item == BONO_HORA) "más botín por 1 h" else "+100 % de botín, también en las cartas"

    /** Los de la salida que lo usan: los que pegan (en minúsculas, para comparar nombres). */
    fun quienes(integrantes: List<PlanDeFarmeo.Integrante>): Set<String> =
        integrantes.filter { !it.apoyo }.map { it.nombre.trim().lowercase() }.toSet()

    /** A la salida le queda hoy lo suficiente ([quedaMs], de su tope) para empezar uno. */
    fun alcanza(quedaMs: Long): Boolean = quedaMs >= QUEDA_MIN_MS

    /** El que conviene usar ahora: la salida en su mapa ([quiere]), sin un bono puesto y con uno en la mochila que no esté en [pausados]. */
    fun queUsar(bolsa: List<EnMochila>, activos: Set<Int>, quiere: Boolean, pausados: Set<Int> = emptySet()): EnMochila? =
        if (!quiere || activos.any { it in ESTADOS }) null
        else OBJETOS.filter { it !in pausados }.firstNotNullOfOrNull { id -> bolsa.firstOrNull { it.itemId == id && it.cantidad > 0 && it.puesto == 0L } }

    private fun cuantos(bolsa: List<EnMochila>, item: Int) = bolsa.filter { it.itemId == item }.sumOf { it.cantidad }

    /**
     * El uso en una sesión, tic a tic (la sesión lo llama cazando, con la conexión estable y fuera de mandados). Usa uno y espera a ver el
     * bono puesto. Si en [CONFIRMAR_MS] no aparece y se gastó, no usa ninguno en [PAUSA_MS] (el bono puede estar con otro nombre, y otro
     * objeto solo lo alargaría); si no se gastó, el juego no lo dejó usar: ese espera y se prueba el siguiente.
     */
    class Uso {
        /** El que se usó y espera su bono (null = ninguno), cuándo y cuántos había. */
        private var esperando: Int? = null
        private var usadoEn = 0L
        private var antes = 0
        private var noAntes = 0L
        private val pausas = HashMap<Int, Long>()
        /** Los que pusieron su bono desde que se abrió la sesión. */
        var usadas = 0
            private set

        fun tic(ahora: Long, quiere: Boolean, bolsa: List<EnMochila>, activos: Set<Int>, usar: (EnMochila) -> Boolean, linea: (String) -> Unit): Boolean {
            val e = esperando
            if (e != null) {
                when {
                    activos.any { it in ESTADOS } -> {
                        esperando = null; usadas++
                        linea("${nombre(e)}: bono de botín puesto (${efecto(e)})" +
                            (if (ESTADO_EVENTO in activos) ", y el Evento de Botín del servidor lo multiplica." else "."))
                    }
                    ahora - usadoEn > CONFIRMAR_MS -> {
                        esperando = null
                        if (cuantos(bolsa, e) < antes) {
                            noAntes = ahora + PAUSA_MS
                            linea("${nombre(e)}: se gastó y no vi el bono de botín; no uso otro en 30 min.")
                        } else {
                            pausas[e] = ahora + PAUSA_MS
                            linea("${nombre(e)}: el juego no lo usó; lo intento otra vez en 30 min.")
                        }
                    }
                }
                return false
            }
            if (ahora < noAntes) return false
            val o = queUsar(bolsa, activos, quiere, pausas.filterValues { it > ahora }.keys) ?: return false
            if (!usar(o)) return false
            esperando = o.itemId; usadoEn = ahora; antes = cuantos(bolsa, o.itemId)
            linea("${nombre(o.itemId)}: para la salida a farmear (${efecto(o.itemId)}; " + (if (antes - 1 <= 0) "no me quedan más" else "me quedan ${antes - 1}") + ").")
            return true
        }
    }
}
