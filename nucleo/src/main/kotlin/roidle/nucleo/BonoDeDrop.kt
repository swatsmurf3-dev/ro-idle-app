package roidle.nucleo

/**
 * Los objetos que suben el botín de los monstruos (v1.232; los tres, desde la v1.351, Angel: «que usen esos ítems cuando encienda "farmear
 * equipo"»). La app los usa sola en el mapa de una salida de «Farmear el equipo», y solo en los que pegan: el que solo apoya no mata y el bono
 * no le serviría.
 *
 * - **Goma de mascar** (+100 % por 3 h, también en las cartas): una por personaje, del piso 35 de la Torre sin Fin.
 * - **Bendición de la Fortuna** (+100 % por 8 h, también en las cartas): de la tienda de cash, suelta o en un paquete. Hasta la v1.350 se usaba a mano.
 * - **Bonificación de Drop (1 hora)** (+15 %): la de la Tienda de Twitch, también en el Álbum de Fantasías. Es otro bono, con su propio estado y su propio
 *   tiempo: se suma con los de arriba (v1.353).
 *
 * Cómo se juntan, según el juego:
 * - **La Goma y la Bendición no se suman entre ellas.** Usar otra con el bono puesto solo alarga el tiempo («Ya tienes +X % de botín activo… Usar otro extenderá el
 *   tiempo, y no se sumará al bono»): por eso va una a la vez, y la siguiente cuando se acaba la anterior.
 * - **La Bonificación de 1 hora se suma con ellas** («La Bonificación de Botín de la Tienda de Twitch es otra y se suma con ellos», la ficha de la
 *   Bendición). Hasta la v1.352 la app la creía el mismo bono: la usaba primero, no veía el estado que esperaba y dejaba la Bendición en la mochila
 *   media hora (Angel, con la v306: «al parecer no usaron la bendición»).
 * - **Con los demás bonos propios se suman**: VIP (+20 % en objetos, +10 % en cartas), Tarjeta de Botín de los votos (+10 %), el
 *   Cofre de la ciudad (cartas) y los de equipo y cartas.
 * - **El Evento de Botín del servidor multiplica por encima** de todo eso (también en los raros y en la carta de un monstruo común; no en los MVP).
 *
 * La Tarjeta de Botín de los votos no es un objeto y la app no gasta votos: con ellos se compra también el VIP.
 *
 * El tiempo de estos bonos corre también en las plazas (nota 1.0.6 del
 * juego: «Os bônus de drop e de dano continuam correndo»), y en la de EXP no cae nada: quien está por entrar a la suya no empieza uno (v1.353).
 */
object BonoDeDrop {
    const val BONO_HORA = 9000174
    const val GOMA = 9000123
    const val BENDICION = 9000102
    /** En el orden en que se usan: primero lo que más sube y, de eso, antes lo que se gana jugando que lo de la tienda de cash. */
    val OBJETOS = listOf(GOMA, BENDICION, BONO_HORA)

    /** «Bono de botín (Goma o Bendición)» (CASH_RECEIVEITEM). */
    const val ESTADO = 252
    /** «Bendición de la Fortuna» (PERIOD_RECEIVEITEM_2ND). */
    const val ESTADO_BENDICION = 1084
    /** «Bonificación de Botín de Twitch» (+15 %): la que pone la Bonificación de Drop (1 hora), aparte de los otros dos. */
    const val ESTADO_HORA = 1921
    private const val HORA_PCT = 15
    /** Con cualquiera de estos ya hay una Goma o una Bendición puesta (los dos de arriba y las variantes del mismo bono en el cliente). */
    val ESTADOS = setOf(ESTADO, ESTADO_BENDICION, 922, 938, 983)
    /** «Evento de Botín» del servidor: multiplica por encima de los bonos, no frena ninguno. */
    const val ESTADO_EVENTO = 1904

    /** Los otros bonos propios, que se suman con el del objeto (v1.352): el estado, cuánto da en los objetos y cómo se llama. */
    val OTROS = listOf(Triple(1902, 20, "VIP"), Triple(1917, 10, "Tarjeta de Botín"), Triple(ESTADO_HORA, HORA_PCT, "Twitch"))

    /** Los estados que pone [item]: con uno de ellos ya no hace falta otro igual. */
    fun estadosDe(item: Int): Set<Int> = if (item == BONO_HORA) setOf(ESTADO_HORA) else ESTADOS

    /** Tras usar uno, cuánto se espera a ver el bono puesto. */
    const val CONFIRMAR_MS = 15_000L
    /** Si no se vio, cuánto no se intenta otra vez. */
    const val PAUSA_MS = 30 * 60_000L

    /** Los nombres como en el juego en español. */
    private val NOMBRES = mapOf(BONO_HORA to "Bonificación de Drop (1 hora)", GOMA to "Goma de mascar", BENDICION to "Bendición de la Fortuna")
    fun nombre(item: Int): String = NOMBRES[item] ?: "objeto $item"

    /** Con su plaza por delante, cuánto espera a que vaya (v1.353): si en ese rato no fue (la munición, el grupo, su HP), lo usa igual. */
    const val ESPERA_PLAZA_MS = 10 * 60_000L

    /** Lo que da [item], en palabras (v1.353: con lo que dura, de sus fichas). */
    private fun efecto(item: Int): String = when (item) {
        BONO_HORA -> "+15 % de botín por 1 h; se suma con la Goma y la Bendición"
        GOMA -> "+100 % de botín por 3 h, también en las cartas"
        else -> "+100 % de botín por 8 h, también en las cartas"
    }

    /** Los de la salida que lo usan: los que pegan (en minúsculas, para comparar nombres). */
    fun quienes(integrantes: List<PlanDeFarmeo.Integrante>): Set<String> =
        integrantes.filter { !it.apoyo }.map { it.nombre.trim().lowercase() }.toSet()

    /** Los contados al elegir una salida (v1.353), en minúsculas: los que [pegan] usan el bono; los que [apoyan], no. Quien no está en ninguno no contó. */
    data class Contados(val pegan: Set<String> = emptySet(), val apoyan: Set<String> = emptySet())

    fun contados(integrantes: List<PlanDeFarmeo.Integrante>): Contados {
        val pegan = quienes(integrantes)
        return Contados(pegan, integrantes.map { it.nombre.trim().lowercase() }.toSet() - pegan)
    }

    /**
     * Por qué [quien] no usa ahora lo que sube el botín (v1.353; null = lo usa). Lo mismo decide y lo dice el informe. Cada uno con lo suyo: está en el
     * mapa de la [salida] ([suMapa]) y pega, esté o no el líder ahí. Hasta la v1.352 mandaba el mapa del líder: con el líder en su plaza, los que seguían
     * cazando en la salida se quedaban sin bono.
     */
    fun freno(quien: String, salida: String?, suMapa: String, contados: Contados, conSuGrupo: Boolean, enSuPlaza: Boolean, esperaPlaza: Boolean): String? {
        val k = quien.trim().lowercase()
        return when {
            enSuPlaza -> "está en su plaza"
            salida.isNullOrBlank() -> "no hay una salida por el equipo"
            !conSuGrupo -> "ahora no caza con su grupo"
            suMapa != salida -> "no está en el mapa de la salida"
            k in contados.apoyan -> "apoya al grupo; lo usan los que pegan"
            k !in contados.pegan -> "todavía no cuenta en la salida (se vuelve a elegir en un minuto)"
            esperaPlaza -> "primero va a su plaza, donde el tiempo del bono se perdería"
            else -> null
        }
    }

    /** Quién espera a ir a su plaza antes de empezar un bono (v1.353), y desde cuándo: como mucho [ESPERA_PLAZA_MS] cada vez que le toca una. */
    class EsperaDeLaPlaza {
        private val desde = HashMap<String, Long>()
        fun espera(quien: String, leToca: Boolean, ahora: Long): Boolean {
            val k = quien.trim().lowercase()
            if (!leToca) { desde.remove(k); return false }
            return ahora - desde.getOrPut(k) { ahora } < ESPERA_PLAZA_MS
        }
    }

    /**
     * Cómo está lo que sube el botín de uno, para el informe (v1.353, Angel: «al parecer no usaron la bendición»; el informe no lo decía): el bono
     * [puesto], o por qué no usa lo que lleva ([freno]), y lo que le queda en la mochila.
     */
    fun texto(bolsa: List<EnMochila>, activos: Set<Int>, puesto: Int?, pausados: Set<Int>, freno: String?): String {
        val lleva = OBJETOS.map { it to cuantos(bolsa, it) }.filter { it.second > 0 }
        val puestos = listOfNotNull(if (activos.any { it in ESTADOS }) puesto?.let { nombre(it) } ?: "Goma de mascar o Bendición de la Fortuna" else null,
            if (ESTADO_HORA in activos) nombre(BONO_HORA) else null)
        val faltan = lleva.map { it.first }.filter { id -> activos.none { it in estadosDe(id) } }
        return listOfNotNull(
            if (puestos.isEmpty()) null else "puesto: " + puestos.joinToString(" y "),
            when {
                faltan.isEmpty() -> null
                freno != null -> "sin usar: $freno"
                faltan.all { it in pausados } -> "sin usar: el último no funcionó; lo intenta otra vez en menos de 30 min"
                else -> "lo usa en unos segundos"
            },
            if (lleva.isEmpty()) "no lleva ninguno en la mochila" else "en la mochila: " + lleva.joinToString(", ") { (id, n) -> "$n × ${nombre(id)}" }
        ).joinToString(" · ")
    }

    /** El que conviene usar ahora: la salida en su mapa ([quiere]), con uno en la mochila cuyo bono no esté puesto y que no esté en [pausados]. */
    fun queUsar(bolsa: List<EnMochila>, activos: Set<Int>, quiere: Boolean, pausados: Set<Int> = emptySet()): EnMochila? =
        if (!quiere) null
        else OBJETOS.filter { it !in pausados && activos.none { e -> e in estadosDe(it) } }.firstNotNullOfOrNull { id -> bolsa.firstOrNull { it.itemId == id && it.cantidad > 0 && it.puesto == 0L } }

    /**
     * Lo que sube el botín de uno (v1.352), para planear la salida: sus [estados] (id → valor) y, si todavía no tiene un bono puesto y los
     * [usa] (pega), la Goma o la Bendición que usaría al llegar ([queUsar]) y su Bonificación de 1 hora, que se suma (v1.353). [puesto]: el objeto
     * que puso el bono de ahora, si lo puso la app; [evento]: el % del Evento de Botín que anunció el servidor ([EventoDeBotin.porcentaje]). Un evento
     * del que no se oyó el %, no se cuenta.
     */
    fun cuenta(estados: Map<Int, Int>, bolsa: List<EnMochila>, usa: Boolean, puesto: Int?, pausados: Set<Int>, evento: Int?): BonosDeBotin {
        val partes = ArrayList<Pair<Int, String>>()
        OTROS.forEach { (id, pct, nombre) -> if (id in estados) partes += pct to nombre }
        val activo = estados.keys.any { it in ESTADOS }
        val item = if (activo) puesto else queUsar(bolsa, estados.keys, usa, pausados + BONO_HORA)?.itemId
        if (activo || item != null) partes += 100 to (item?.let { nombre(it) } ?: "bono de botín")
        if (queUsar(bolsa, estados.keys, usa, pausados + GOMA + BENDICION) != null) partes += HORA_PCT to nombre(BONO_HORA)
        return BonosDeBotin(1 + partes.sumOf { it.first } / 100.0, if (ESTADO_EVENTO in estados && evento != null) 1 + evento / 100.0 else 1.0,
            BonosDeBotin.lista(partes), sinOir = ESTADO_EVENTO in estados && evento == null)
    }

    private fun cuantos(bolsa: List<EnMochila>, item: Int) = bolsa.filter { it.itemId == item }.sumOf { it.cantidad }

    /**
     * El uso en una sesión, tic a tic (la sesión lo llama cazando, con la conexión estable y fuera de mandados). Usa uno y espera a ver el
     * bono puesto. Si en [CONFIRMAR_MS] no aparece y se gastó, no usa otro del mismo bono en [PAUSA_MS] (puede estar con otro nombre, y otro objeto
     * solo lo alargaría); los de otro bono siguen (v1.353: antes frenaba todos). Si no se gastó, el juego no lo dejó usar: ese espera y se prueba el siguiente.
     */
    class Uso {
        /** El que se usó y espera su bono (null = ninguno), cuándo y cuántos había. */
        private var esperando: Int? = null
        private var usadoEn = 0L
        private var antes = 0
        private val pausas = HashMap<Int, Long>()
        /** La Goma o la Bendición que puso el bono de ahora (v1.352; null = ninguna, o la usaste tú). Se lee desde otro hilo. */
        @Volatile var puesto: Int? = null
            private set
        @Volatile private var enPausa: Map<Int, Long> = emptyMap()
        /** Los que el juego no dejó usar hace poco (v1.352): no se cuentan al planear. */
        fun pausados(ahora: Long): Set<Int> = enPausa.filterValues { it > ahora }.keys
        /** Los que pusieron su bono desde que se abrió la sesión. */
        var usadas = 0
            private set

        fun tic(ahora: Long, quiere: Boolean, bolsa: List<EnMochila>, activos: Set<Int>, usar: (EnMochila) -> Boolean, linea: (String) -> Unit): Boolean {
            val e = esperando
            if (e == null && puesto != null && activos.none { it in ESTADOS }) puesto = null
            if (e != null) {
                when {
                    activos.any { it in estadosDe(e) } -> {
                        esperando = null; usadas++; if (e != BONO_HORA) puesto = e
                        linea("${nombre(e)}: bono de botín puesto (${efecto(e)})" +
                            (if (ESTADO_EVENTO in activos) ", y el Evento de Botín del servidor lo multiplica." else "."))
                    }
                    ahora - usadoEn > CONFIRMAR_MS -> {
                        esperando = null
                        if (cuantos(bolsa, e) < antes) {
                            OBJETOS.filter { estadosDe(it) == estadosDe(e) }.forEach { pausas[it] = ahora + PAUSA_MS }
                            linea("${nombre(e)}: se gastó y no vi el bono de botín; no uso otro igual en 30 min.")
                        } else {
                            pausas[e] = ahora + PAUSA_MS
                            linea("${nombre(e)}: el juego no lo usó; lo intento otra vez en 30 min.")
                        }
                        enPausa = HashMap(pausas)
                    }
                }
                return false
            }
            val o = queUsar(bolsa, activos, quiere, pausas.filterValues { it > ahora }.keys) ?: return false
            if (!usar(o)) return false
            esperando = o.itemId; usadoEn = ahora; antes = cuantos(bolsa, o.itemId)
            linea("${nombre(o.itemId)}: para la salida a farmear (${efecto(o.itemId)}; " + (if (antes - 1 <= 0) "no me quedan más" else "me quedan ${antes - 1}") + ").")
            return true
        }
    }
}
