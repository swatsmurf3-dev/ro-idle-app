package roidle.nucleo

/** Lo que el piloto de misiones decide hacer ahora. */
sealed class PasoPiloto {
    data class Aceptar(val mision: String) : PasoPiloto()
    data class Entregar(val mision: String) : PasoPiloto()
    /**
     * Ir a [mapa] y cazar para [objetivo]: el bot ignora a [ignorar] (null = no se sabe quién hay en ese mapa: no se toca
     * lo que ya ignoras); [itemId] si hay que juntar un objeto.
     */
    data class Cazar(val mision: String, val objetivo: Objetivo, val mapa: String, val ignorar: List<Int>?, val itemId: Int?) : PasoPiloto()
    /**
     * Esperar, diciendo [texto]. [sinTurno] (v1.289): lo que espera a que su mapa abra para todo el grupo, que no es cosa de un rato: no
     * guarda su turno los 2 min de [PilotoDeMisiones.ESPERA_MAX] y le toca enseguida al siguiente (y si no hay, el piloto no frena al
     * autopiloto, al pase ni al equipo). Antes, en esos 2 min por misión, el líder se quedaba en un mapa donde el apoyo no entraba.
     */
    data class Esperar(val texto: String, val sinTurno: Boolean = false) : PasoPiloto()
    /**
     * Ir a [tienda] y comprar lo que [mision] pide entregar (v1.213): de cada uno de [compras], los que faltan. Antes eso salía como
     * «hazlo dentro del juego» (o se cazaba para siempre un objeto que cae al 0,3 % y el NPC vende por 1.000 z).
     */
    data class Comprar(val mision: String, val tienda: Tienda, val compras: List<CompraDeMision>) : PasoPiloto() {
        val gasto: Long get() = compras.sumOf { it.precio.toLong() * it.cantidad }
    }
    /**
     * Ir al armazém de la Kafra y sacar lo que [mision] pide entregar y ya tienes guardado (v1.215): de cada uno de [retiros], los que
     * faltan (hasta lo que hay). Va antes que comprarlo o cazarlo cuando cazarlo no conviene: antes se compraba lo que tenías guardado y
     * lo que no se vende ni cae quedaba en «consíguelo dentro del juego» aunque estuviera en tu armazém.
     */
    data class Retirar(val mision: String, val retiros: List<RetiroDeMision>) : PasoPiloto()
    /** Se termina hablando con un NPC dentro del juego: la app no habla con NPCs. */
    data class Npc(val mision: String, val texto: String) : PasoPiloto()
    /** Paso de la historia que se resuelve con una acción del canal nuevo (aceitar, receber). */
    data class AccionHistoria(val acao: String, val id: String, val titulo: String) : PasoPiloto()
    data class PedirEscena(val cena: String) : PasoPiloto()
    /** Escena sin pregunta: solo diálogos; se da por vista. */
    data class CerrarEscena(val cena: String) : PasoPiloto()
    /**
     * La escena pregunta algo (el camino del capítulo): desde v1.215 lo elige el piloto, la primera opción ([opcion], que dice [rotulo]).
     * El servidor no dice qué da cada una (solo `{id, rotulo}`); antes se esperaba al jugador y la Historia se quedaba en esa escena.
     */
    data class Escoger(val cena: String, val opcion: String, val rotulo: String, val pregunta: String?) : PasoPiloto()
    /**
     * Las misiones están en el estilo «Só itens» del juego y eso para lo que hay en la cola (la Historia, el Prólogo): se pasan a
     * «Aventura completa» (v1.215), como el botón de arriba de la ventana Misiones. El progreso de la Historia queda guardado.
     */
    object EstiloAventura : PasoPiloto()
    /** Para entregar hay que elegir el arma de la recompensa: la elige el servicio por la build ([ArmaDeRecompensa.elegir]). */
    data class ElegirArma(val mision: String, val armas: List<Pair<Int, String>>) : PasoPiloto()
    object Listo : PasoPiloto()
}

/** Un objeto que el piloto saca del armazém para una misión (v1.215): [cantidad] de [itemId] (hay [tengo] en la mochila), para [objetivo]. */
data class RetiroDeMision(val itemId: Int, val cantidad: Int, val tengo: Int, val objetivo: Objetivo)

/**
 * Un objeto que compra el piloto para una misión: [cantidad] más de [itemId] (hay [tengo] en la mochila), a [precio] cada uno según
 * la wiki (el mandado paga el de la tienda, si no pasa del autorizado), para [objetivo].
 */
data class CompraDeMision(val itemId: Int, val cantidad: Int, val tengo: Int, val precio: Int, val objetivo: Objetivo) {
    /** Lo que tiene que haber en la mochila al terminar: el mandado compra la diferencia. */
    val hasta: Int get() = tengo + cantidad
}

/**
 * Hace las misiones que eligió el jugador, en orden: la acepta si hace falta, va al mapa del primer
 * objetivo sin cumplir y caza solo a quien sirve (como «Ir a cazar»), pasa al siguiente objetivo
 * cuando el servidor lo marca cumplido, y la entrega cuando está lista. Lógica pura: el servicio le
 * pasa la lista de misiones y el mapa, y ejecuta lo que devuelve [decidir].
 */
class PilotoDeMisiones {
    companion object {
        const val HISTORIA = "historia"
        /** Lo que solo espera (algo que la app no puede hacer) más de esto deja pasar a la siguiente y deja de frenar. */
        const val ESPERA_MAX = 120_000L
        /** Rechazos del servidor a aceptar o entregar la misma misión antes de dejar de insistir (durante [RECHAZOS_MS]). */
        const val RECHAZOS_MAX = 2
        const val RECHAZOS_MS = 600_000L
        /**
         * El cambio a «Aventura completa» (v1.215): tras pedirlo se espera [ESTILO_ESPERA] a que el servidor lo aplique; si
         * [ESTILO_MAX] pedidos en [ESTILO_VENTANA] no lo cambian, se deja de insistir (y se dice).
         */
        const val ESTILO_ESPERA = 90_000L
        const val ESTILO_MAX = 3
        const val ESTILO_VENTANA = 1_800_000L
        /**
         * Lo que se espera a que la mochila sume tras salir al armazém por una misión (viaje a Prontera, la Kafra y la vuelta), y las
         * visitas que no sumaron antes de dejarlo un rato (se compra o se caza).
         */
        const val RETIRO_ESPERA_MS = 360_000L
        const val RETIROS_FALLIDOS_MAX = 2
        const val RETIROS_FALLIDOS_MS = 30 * 60_000L
        /** Una opción de escena mandada tantas veces (en [ESCOGER_VENTANA]) sin que la escena avance: se deja de mandar. */
        const val ESCOGER_MAX = 3
        const val ESCOGER_VENTANA = 600_000L
        /**
         * Una misión de la cola que deja de venir en la lista (y que el piloto no mandó entregar) se espera esto antes de
         * quitarla: tras un viaje o una reconexión la lista llega por partes y una lista a medias vaciaba la cola.
         */
        const val FALTA_MAX = 60_000L
        /** Cazando en otro mapa porque el de la misión no abre para todos: si el objetivo no sube en esto, vuelve al de la misión. */
        const val SIN_AVANCE_EN_OTRO_MS = 10 * 60_000L
        /** Un mapa donde se murió haciendo lo de relleno (v1.276, [vetarRelleno]): lo de relleno no vuelve ahí en este rato. */
        const val RELLENO_VETO_MS = 6 * 60 * 60_000L
        /** Lo de relleno cazando en su mapa sin que avance nada (v1.276): pasado esto, ese mapa se deja [RELLENO_VETO_MS]. */
        const val RELLENO_SIN_AVANCE_MS = 30 * 60_000L

        /**
         * Abates que en promedio pide juntar lo que falta de un objeto en su mapa (con la probabilidad del botín): desde aquí, si una
         * tienda lo vende y alcanza el zeny, se compra (v1.213). 3 Cristales Azules al 0,4 % son 750 abates y el NPC los vende a 1.000 z;
         * 10 Hierbas Verdes al 20 % son 50 (100 z en la tienda). 5 Scell al 60 %, 9: se cazan.
         */
        const val ABATES_PARA_COMPRAR = 30.0
        /**
         * Una compra pedida que en esto no sumó nada en la mochila cuenta como fallida: el mandado se rinde a los 90 s y lo comprado
         * entra a la mochila apenas se paga. Menos que los 3 min en que el servicio no repite la misma salida.
         */
        const val COMPRA_ESPERA_MS = 150_000L
        /** Compras fallidas del mismo objeto antes de dejar de intentarlo durante [COMPRAS_FALLIDAS_MS] (se caza, o se espera). */
        const val COMPRAS_FALLIDAS_MAX = 2
        const val COMPRAS_FALLIDAS_MS = 30 * 60_000L

        /** El motivo dice que lo para el estilo «Só itens» del juego (la recusa «pausada» o el texto del servidor). */
        fun porElEstilo(motivo: String?): Boolean =
            motivo != null && ("(pausada)" in motivo || Regex("""(?i)\bs[oó] itens\b|solo objetos""").containsMatchIn(motivo))

        /** «Chegue ao nível 20», «Alcance o nível de classe 10»: un objetivo que se cumple subiendo de nivel (cazando), no hablando con nadie. */
        fun esDeNivel(texto: String): Boolean = Regex("""(?i)(^|[^a-z])(n[ií]vel|level|lv)([^a-z]|$)""").containsMatchIn(sinAcentos(texto))

        /** La ranura del acompañante de una misión del grupo («grupo:ranura:curso»); null si no es del grupo. */
        fun ranuraDelGrupo(id: String): Int? = if (id.startsWith("grupo:")) id.split(':', limit = 3).getOrNull(1)?.toIntOrNull() else null

        /**
         * De las tiendas que venden [item], a cuál ir y su precio: primero las de la calle (el viaje lleva al mapa de la ciudad; las de
         * adentro de un edificio o de la iglesia, después, como las pociones), las de Prontera y la más barata.
         */
        fun tiendaPara(tiendas: List<Tienda>, item: Int): Pair<Tienda, Int>? =
            tiendas.mapNotNull { t -> t.items[item]?.takeIf { it > 0 }?.let { t to it } }
                .minWithOrNull(compareBy<Pair<Tienda, Int>>({ if (it.first.mapa.contains("_in") || it.first.mapa.contains("church")) 1 else 0 },
                    { if (it.first.mapa == "prontera") 0 else 1 }, { it.second }))

        /**
         * La probabilidad (de 0 a 1) con que el monstruo suelta el objeto (v1.200): la pone la app con el botín del Codex del servidor
         * o el de la wiki. Sin ella, el mapa para juntar un objeto es el de menor nivel donde alguno lo suelta, como antes.
         */
        @Volatile var probabilidadDeDrop: ((monstruo: Int, item: Int) -> Double)? = null

        /**
         * Dónde juntar [item] entre [mapas] (todos con algún monstruo que lo suelta): de los que lo dan al menos a la mitad de la
         * mejor probabilidad, el de menor nivel (el más tranquilo). Antes era siempre el de menor nivel, aunque ahí cayera al 0,01 %
         * y en otro abierto al 50 %: la misión no terminaba nunca.
         */
        fun mapaParaJuntar(mapas: List<MapaDelCatalogo>, item: Int): MapaDelCatalogo? {
            val p = probabilidadDeDrop ?: return mapas.minByOrNull { it.nivelMedio }
            val conProb = mapas.map { mp -> mp to (mp.monstruos.filter { item in it.drops }.maxOfOrNull { p(it.id, item) } ?: 0.0) }
            val tope = conProb.maxOfOrNull { it.second } ?: 0.0
            if (tope <= 0.0) return mapas.minByOrNull { it.nivelMedio }
            return conProb.filter { it.second >= tope / 2 }.minByOrNull { it.first.nivelMedio }?.first
        }
    }

    // La pantalla la cambia desde su hilo y el servicio desde el suyo: listas seguras entre hilos.
    val cola = java.util.concurrent.CopyOnWriteArrayList<String>()
    @Volatile var pausado = false

    /**
     * Lo que puso en la cola [PlanDeMisiones] (v1.275: la Historia, el Prólogo, los contratos del tablero y las misiones de habilidad que el
     * piloto toma solo), no tú. No avisa «Misiones terminadas» y, si tus misiones están en el estilo «Só itens», sale de la cola en vez de
     * pasarlas a «Aventura completa»: eso solo lo hace lo que elegiste tú.
     */
    val solas: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    /** Lo que quitaste tú de la cola («Quitar», «Detener»): [PlanDeMisiones] no lo vuelve a poner (hasta que lo pidas con «Hacer»). */
    val quitadasPorTi: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    /**
     * Lo de relleno (v1.276, [PlanDeMisiones]): la Jornada de Midgard y los contratos del Tablón que el juego deja aceptar de nuevo. Lo hace
     * solo cuando lo demás de la cola no tiene nada que hacer (o solo espera) y nada lo frena ([cedeA]); lo demás, que puede entrar después,
     * va siempre primero. Antes la Jornada se hacía de a una con «Hacer» y el piloto no repetía ningún contrato.
     */
    val relleno: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    /**
     * A qué cede lo de relleno (v1.276): «el Pase de Batalla», «el farmeo del equipo»; null = a nada. Lo pone el servicio con lo que esos
     * cazan ahora. Mientras cede, lo de relleno espera y no frena a nadie ([activo]). A las cartas no les cede (v1.277: van aparte, después de
     * las misiones; [CazaPorSuCuenta.Tipo.antesQueElRelleno]).
     */
    @Volatile var cedeA: String? = null

    /** Lo que no es relleno solo espera (más de [ESPERA_MAX]) desde la última decisión; lo de relleno, igual (v1.276). */
    @Volatile private var firmeEspera = false
    @Volatile private var rellenoEspera = false

    /** La última decisión fue de relleno (v1.276): una muerte ahí deja ese mapa ([vetarRelleno]) en vez de pausar al piloto. */
    @Volatile var enRelleno = false
        private set

    /** Los mapas que lo de relleno deja un rato ([vetarRelleno]): hasta cuándo. */
    private val rellenoVetadoHasta = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** Lo de relleno cazando en un mapa (v1.276): lo que lleva hecho ahí, desde cuándo no cambia y la última vez que se miró. */
    private class CazaDeRelleno(val mapa: String, val hecho: Long, val desde: Long, var visto: Long)
    @Volatile private var cazaDeRelleno: CazaDeRelleno? = null

    /** Lo que el piloto decidió por su cuenta y conviene anotar (v1.276: un mapa de relleno que deja porque no avanza): el servicio lo saca. */
    val avisos: java.util.concurrent.ConcurrentLinkedQueue<String> = java.util.concurrent.ConcurrentLinkedQueue()

    /** Misiones que el piloto aceptó o empezó a cazar: cuando salen como terminadas, se quitan. */
    private val tocadas = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    /** Desde cuándo cada misión de la cola solo espera (NPC, bloqueada, elegir, rechazada…). */
    private val esperaDesde = java.util.concurrent.ConcurrentHashMap<String, Long>()
    /** Rechazos del servidor por misión: cuántos y el último. */
    private val rechazos = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Long>>()
    private val motivoRechazo = java.util.concurrent.ConcurrentHashMap<String, String>()
    /** Desde cuándo falta en la lista cada misión de la cola ([FALTA_MAX]). */
    private val faltaDesde = java.util.concurrent.ConcurrentHashMap<String, Long>()
    /** Las que el piloto mandó entregar: si dejan de venir en la lista, ya se entregaron (se quitan enseguida). */
    private val entregando = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /**
     * Todo lo que queda en la cola solo espera hace más de 2 min (una misión de NPC, una que el servidor rechaza, elegir
     * algo) o es relleno que cede (v1.276): el piloto no frena al pase, al autopiloto ni al equipo mientras tanto.
     */
    val soloEspera: Boolean get() = cola.isNotEmpty() && !pausado && !activo

    /** Nivel del personaje (lo pone el servicio) para no mandar a juntar objetos a un mapa que todavía no abre. */
    @Volatile var nivelPersonaje = 0

    /**
     * El nivel de quien hace el viaje (v1.305; lo pone el servicio): la principal en su piloto, el acompañante en el suyo. Con el grupo,
     * [nivelPersonaje] es el del menor y lo que elegiste tú va igual al mapa de la misión aunque no abra para él (el líder entra y el otro
     * caza donde puede); pero si no abre para quien viaja, el juego no deja ir y el viaje se pedía cada 90 s para siempre, con el bot
     * apagado en la ciudad (Draus, nivel 59, a Ruande, la cueva del norte (F2), que abre en el 60). Ahí ahora espera, sin el turno. 0 = no se sabe
     * (como antes).
     */
    @Volatile var nivelPropio = 0

    /**
     * Los mapas a los que el viaje no llega (v1.305; lo pone el servicio con lo que dice la sesión: [Sesion.mapasSinViaje]), por la razón
     * que sea (nivel, una entrada que el juego no deja, un mapa que ya no existe): lo que se cazaba ahí espera sin el turno mientras la
     * sesión no lo vuelva a probar ([Sesion.SIN_VIAJE_MS]) y le toca a lo demás (y, si no hay, el autopiloto elige el mapa). Antes el viaje
     * se pedía cada 90 s sin fin.
     */
    @Volatile var mapasSinViaje: Set<String> = emptySet()

    /**
     * Con el grupo, quién tiene [nivelPersonaje] si no es el propio personaje (v1.289; lo pone el servicio): para decir por quién espera un
     * mapa («abre en el nivel 40 y X tiene 39»). Null = el propio, o no se sabe.
     */
    @Volatile var elDeMenorNivel: String? = null

    /**
     * Lo que de verdad ignora el bot al cazar para una misión (v1.271, [Ignorados.proteger]; lo pone el servicio con quién caza): recibe el
     * mapa y los que el paso ignoraría (todos menos el de la misión) y devuelve la lista sin los agresivos que hacen daño y se vencen. Null =
     * la lista tal cual. Antes el bot ignoraba a todos los demás y los agresivos se juntaban hasta matar al personaje.
     */
    @Volatile var protegerIgnorados: ((mapa: String, ignorar: List<Int>) -> List<Int>)? = null

    /** Las tiendas de NPC que conoce la app (las pone el servicio): para comprar lo que una misión pide entregar (v1.213). */
    @Volatile var tiendas: List<Tienda> = emptyList()
    /** El zeny que se puede gastar en lo que piden las misiones (lo que pasa de tu reserva); null = no se sabe: no se compra. */
    @Volatile var zenyLibre: Long? = null
    /**
     * Cuántos de un objeto hay en la mochila (sin lo puesto); null = no se sabe. Las misiones cuentan lo que hay en la mochila: con
     * esto, lo recién comprado ya cuenta aunque la lista del servidor no haya llegado (no se compra dos veces ni se sale a cazarlo).
     */
    @Volatile var enMochila: ((Int) -> Int)? = null

    /**
     * Lo de un acompañante para su curso del Eden que caza el grupo («grupo:ranura:curso», v1.216): cuántos de un objeto hay en SU mochila
     * (sin lo puesto) y el zeny que puede gastar. Lo que su curso pide entregar cuenta en su mochila, no en la de la principal.
     */
    class Bolsa(val enMochila: (Int) -> Int, val zenyLibre: Long?)

    /**
     * La [Bolsa] del acompañante de cada ranura (la pone el servicio para la principal); null = no se sabe. Con ella, lo que su curso pide
     * y vende una tienda lo compra él (v1.216: antes el curso esperaba para siempre «no encuentro un mapa… que abra para todo el grupo»).
     */
    @Volatile var bolsaDelGrupo: ((Int) -> Bolsa?)? = null

    /** Cuándo se pidió pasar las misiones a «Aventura completa» (v1.215): los últimos [ESTILO_MAX]. */
    private val estilosPedidos = java.util.concurrent.CopyOnWriteArrayList<Long>()
    /** Opciones de escena mandadas, por escena: cuántas veces y la última (v1.215). */
    private val escogidas = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Long>>()

    /**
     * El servicio pidió «Aventura completa»: se espera a que el servidor la aplique. Los rechazos que eran por el estilo se olvidan (la
     * misión se vuelve a intentar enseguida, no a los 10 min).
     */
    fun estiloPedido(ahora: Long) {
        estilosPedidos += ahora
        while (estilosPedidos.size > ESTILO_MAX) estilosPedidos.removeAt(0)
        motivoRechazo.filterValues { porElEstilo(it) }.keys.forEach { rechazos -= it; motivoRechazo -= it }
    }

    /** El servicio mandó la opción de la escena [cena]: si la escena sigue igual tras [ESCOGER_MAX], se deja de mandar. */
    fun escogida(cena: String, ahora: Long) {
        val (n, ultima) = escogidas[cena] ?: (0 to 0L)
        escogidas[cena] = (if (ahora - ultima > ESCOGER_VENTANA) 1 else n + 1) to ahora
    }

    /**
     * Pasar las misiones a «Aventura completa» ([que] la necesita), salvo si se acaba de pedir (se espera al servidor) o si ya se pidió
     * [ESTILO_MAX] veces en [ESTILO_VENTANA] sin efecto (se dice y se espera).
     */
    private fun aAventura(que: String, ahora: Long): PasoPiloto {
        val ultimo = estilosPedidos.lastOrNull()
        return when {
            ultimo != null && ahora - ultimo < ESTILO_ESPERA ->
                PasoPiloto.Esperar("$que: pasé tus misiones a «Aventura completa» (estaban en «Solo objetos»); espero que el servidor la aplique.")
            estilosPedidos.size >= ESTILO_MAX && ahora - estilosPedidos.first() <= ESTILO_VENTANA ->
                PasoPiloto.Esperar("$que: tus misiones siguen en el estilo «Solo objetos» aunque pedí $ESTILO_MAX veces «Aventura completa»; cámbialo arriba de la ventana Misiones del juego.")
            else -> PasoPiloto.EstiloAventura
        }
    }

    /**
     * Cuántos de un objeto hay en el armazém de la Kafra (lo visto en la última visita; lo pone el servicio, solo para la principal);
     * null = no se sabe o no se puede ir: no se saca nada.
     */
    @Volatile var enArmazem: ((Int) -> Int)? = null
    /** Visitas al armazém pedidas por «misión:objeto»: cuántos había en la mochila y cuándo. */
    private val retiroPedido = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Long>>()
    /** Visitas que no sumaron nada (o que no pudieron ni salir), por «misión:objeto»: cuántas y la última. */
    private val retirosFallidos = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Long>>()

    /** El servicio salió al armazém por [paso]: si en [RETIRO_ESPERA_MS] la mochila no suma, cuenta como fallida. */
    fun retiroPedido(paso: PasoPiloto.Retirar, ahora: Long) {
        for (r in paso.retiros) {
            val k = "${paso.mision}:${r.itemId}"
            retiroPedido[k]?.let { (antes, _) -> if (r.tengo <= antes) retiroFallido(paso.mision, r.itemId, ahora) }
            retiroPedido[k] = r.tengo to ahora
        }
    }

    /** No se pudo sacar [item] del armazém para [mision]: tras [RETIROS_FALLIDOS_MAX], se deja un rato (se compra o se caza). */
    fun retiroFallido(mision: String, item: Int, ahora: Long) {
        val k = "$mision:$item"
        retiroPedido -= k
        val (n, ultima) = retirosFallidos[k] ?: (0 to 0L)
        retirosFallidos[k] = (if (ahora - ultima > RETIROS_FALLIDOS_MS) 1 else n + 1) to ahora
    }

    private fun retiroBloqueado(mision: String, item: Int, ahora: Long): Boolean =
        retirosFallidos["$mision:$item"]?.let { (n, ultima) -> n >= RETIROS_FALLIDOS_MAX && ahora - ultima <= RETIROS_FALLIDOS_MS } == true

    /** Como [compraEnCurso], para la visita al armazém. */
    private fun retiroEnCurso(mision: String, item: Int, tengo: Int, ahora: Long): Boolean {
        val k = "$mision:$item"
        val (antes, cuando) = retiroPedido[k] ?: return false
        if (tengo > antes) { retiroPedido -= k; retirosFallidos -= k; return false }
        if (ahora - cuando < RETIRO_ESPERA_MS) return true
        retiroFallido(mision, item, ahora)
        return false
    }

    /** Compras pedidas por «misión:objeto»: cuántos había en la mochila al pedirla y cuándo. */
    private val compraPedida = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Long>>()
    /** Compras que no sumaron nada (o que no pudieron ni salir), por «misión:objeto»: cuántas y la última. */
    private val comprasFallidas = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Long>>()

    /**
     * El servicio salió a comprar [paso]: si en [COMPRA_ESPERA_MS] la mochila no suma, cuenta como fallida. Si la salida anterior por
     * lo mismo no sumó nada, esa también cuenta (así las salidas repetidas no tapan una compra que nunca sale).
     */
    fun compraPedida(paso: PasoPiloto.Comprar, ahora: Long) {
        for (c in paso.compras) {
            val k = "${paso.mision}:${c.itemId}"
            compraPedida[k]?.let { (antes, _) -> if (c.tengo <= antes) compraFallida(paso.mision, c.itemId, ahora) }
            compraPedida[k] = c.tengo to ahora
        }
    }

    /** No se pudo comprar [item] para [mision] (no salió a la tienda, o volvió sin nada): tras [COMPRAS_FALLIDAS_MAX], se deja un rato. */
    fun compraFallida(mision: String, item: Int, ahora: Long) {
        val k = "$mision:$item"
        compraPedida -= k
        val (n, ultima) = comprasFallidas[k] ?: (0 to 0L)
        comprasFallidas[k] = (if (ahora - ultima > COMPRAS_FALLIDAS_MS) 1 else n + 1) to ahora
    }

    private fun compraBloqueada(mision: String, item: Int, ahora: Long): Boolean =
        comprasFallidas["$mision:$item"]?.let { (n, ultima) -> n >= COMPRAS_FALLIDAS_MAX && ahora - ultima <= COMPRAS_FALLIDAS_MS } == true

    /**
     * La compra pedida de [item] para [mision]: si la mochila ya sumó, terminó bien; si pasó [COMPRA_ESPERA_MS] sin sumar, cuenta como
     * fallida. true = sigue en curso.
     */
    private fun compraEnCurso(mision: String, item: Int, tengo: Int, ahora: Long): Boolean {
        val k = "$mision:$item"
        val (antes, cuando) = compraPedida[k] ?: return false
        if (tengo > antes) { compraPedida -= k; comprasFallidas -= k; return false }
        if (ahora - cuando < COMPRA_ESPERA_MS) return true
        compraFallida(mision, item, ahora)
        return false
    }

    /**
     * Las misiones (con su objetivo) que se cazan en otro mapa porque el suyo no abre para el de menor nivel del grupo: el mapa, lo
     * que llevaba el objetivo y desde cuándo está ahí sin que suba (0 = todavía no llega). Las que ahí no avanzaron se descartan.
     */
    private val alternativos = java.util.concurrent.ConcurrentHashMap<String, Triple<String, Long, Long>>()
    private val alternativoNoCuenta = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /**
     * El mapa donde cazar [obj] de [mision] si su mapa ([mapa]) no abre para el de menor nivel ([nivelPersonaje]): el más tranquilo del
     * catálogo donde vive el mismo monstruo (o, si es de juntar, donde lo suelta alguno) y que abre para todos. Antes se iba igual al de la
     * misión y el que no entraba (un sacerdote atrasado) se quedaba parado y sin EXP. Si ahí el objetivo no sube en [SIN_AVANCE_EN_OTRO_MS]
     * (sus abates no cuentan fuera de su mapa), vuelve al de la misión. Null = el suyo.
     */
    private fun mapaParaTodos(mision: String, obj: Objetivo, mapa: String, catalogo: Catalogo?, mapaActual: String?, ahora: Long): MapaDelCatalogo? {
        val clave = "$mision:${obj.id}"
        if (nivelPersonaje <= 0 || catalogo == null || clave in alternativoNoCuenta) return null
        val abre = catalogo.mapa(mapa)?.nivelQueAbre ?: return null
        if (abre <= nivelPersonaje) { alternativos.remove(clave); return null }
        val mob = obj.monstruo
        val item = obj.itemId
        if (mob == null && item == null) return null
        val candidatos = catalogo.mapas.filter { mp -> mp.id != mapa && mp.nivelMedio > 0 && mp.nivelQueAbre <= nivelPersonaje &&
                (if (mob != null) mp.monstruos.any { it.id == mob } else mp.monstruos.any { item in it.drops }) }
        val alt = (if (mob != null) candidatos.minByOrNull { it.nivelMedio } else mapaParaJuntar(candidatos, item!!)) ?: return null
        val progreso = obj.actual ?: 0L
        val (mapaAlt, inicial, desde) = alternativos[clave]?.takeIf { it.first == alt.id } ?: Triple(alt.id, progreso, 0L)
        val ahi = mapaActual?.substringBefore('@') == mapaAlt
        alternativos[clave] = when {
            progreso > inicial -> Triple(mapaAlt, progreso, if (ahi) ahora else 0L)
            !ahi -> Triple(mapaAlt, inicial, 0L)
            desde == 0L -> Triple(mapaAlt, inicial, ahora)
            ahora - desde > SIN_AVANCE_EN_OTRO_MS -> { alternativos.remove(clave); alternativoNoCuenta += clave; return null }
            else -> Triple(mapaAlt, inicial, desde)
        }
        return alt
    }

    /**
     * [id] entra al final de lo que no es relleno (v1.276: lo de relleno queda detrás; antes de él, una misión que entra después, como el
     * paso siguiente de la Historia, esperaba a que se terminara la Jornada).
     */
    fun agregar(id: String) {
        if (id in cola) return
        cola.add(cola.indexOfLast { it !in relleno } + 1, id)
        firmeEspera = false
    }

    /**
     * [PlanDeMisiones] pone [id] en la cola (lo de [relleno], al final), salvo que ya esté, que lo hayas quitado tú o que el servidor no lo
     * haya dejado aceptar por el estilo «Só itens» hace menos de [RECHAZOS_MS] (si no, entraba y salía de la cola cada vez). true si entró.
     */
    fun agregarSola(id: String, ahora: Long = System.currentTimeMillis(), relleno: Boolean = false): Boolean {
        if (id in cola || id in quitadasPorTi) return false
        if (porElEstilo(motivoRechazo[id])) {
            if (rechazos[id]?.let { (_, ultimo) -> ahora - ultimo <= RECHAZOS_MS } == true) return false
            // Un rechazo por el estilo de hace rato: la tarjeta ya deja aceptarla (volviste a «Aventura completa»).
            rechazos -= id; motivoRechazo -= id
        }
        if (relleno) { this.relleno += id; cola += id; rellenoEspera = false } else agregar(id)
        solas += id
        return true
    }

    /** Lo pides tú («Hacer»): entra a la cola (si ya estaba porque lo tomó solo, ahora es tuyo; si era relleno, pasa delante de él). */
    fun agregarPorTi(id: String) {
        quitadasPorTi -= id; solas -= id
        if (relleno.remove(id)) cola.remove(id)
        agregar(id)
    }

    /** Lo quitas tú («Quitar»): sale de la cola y [PlanDeMisiones] no lo vuelve a tomar. */
    fun quitarPorTi(id: String) { quitar(id); quitadasPorTi += id }

    fun quitar(id: String) {
        cola -= id; tocadas -= id; esperaDesde -= id; rechazos -= id; faltaDesde -= id; entregando -= id; solas -= id; relleno -= id
        compraPedida.keys.removeIf { it.startsWith("$id:") }; comprasFallidas.keys.removeIf { it.startsWith("$id:") }
        retiroPedido.keys.removeIf { it.startsWith("$id:") }; retirosFallidos.keys.removeIf { it.startsWith("$id:") }
    }
    fun limpiar() {
        // «Detener» (v1.275): lo que había en la cola no lo vuelve a tomar solo.
        quitadasPorTi.addAll(cola); solas.clear(); relleno.clear()
        cola.clear(); tocadas.clear(); esperaDesde.clear(); rechazos.clear(); motivoRechazo.clear(); faltaDesde.clear(); entregando.clear()
        compraPedida.clear(); comprasFallidas.clear(); retiroPedido.clear(); retirosFallidos.clear(); escogidas.clear()
        // Al vaciar la cola también se olvida qué mapa alternativo no sirvió: si no, esa misión no volvía a probar otro mapa nunca.
        alternativos.clear(); alternativoNoCuenta.clear(); firmeEspera = false; rellenoEspera = false; enRelleno = false; cazaDeRelleno = null
    }

    /**
     * Lo de [otro] en este piloto (v1.292): la cola, lo que tomó solo, lo que quitaste, lo de relleno y la pausa. Cuando otra cuenta pasa a
     * llevar el grupo, cada personaje sigue con su piloto aunque cambie de lugar en la app.
     */
    fun copiarDe(otro: PilotoDeMisiones) {
        limpiar()
        quitadasPorTi.clear(); quitadasPorTi.addAll(otro.quitadasPorTi)
        relleno.addAll(otro.relleno.filter { it in otro.cola })
        solas.addAll(otro.solas.filter { it in otro.cola })
        cola.addAll(otro.cola)
        pausado = otro.pausado
    }

    /**
     * Se murió en [mapa] haciendo lo de relleno (v1.276): lo de relleno de ese mapa sale de la cola y no vuelve a él en [RELLENO_VETO_MS]
     * ([PlanDeMisiones] elige otro). Antes, como lo demás, a la tercera muerte se pausaba el piloto entero (también la Historia).
     */
    fun vetarRelleno(mapa: String, ahora: Long, lista: ListaDeMisiones?) {
        val base = mapa.substringBefore('@')
        rellenoVetadoHasta[base] = ahora + RELLENO_VETO_MS
        for (id in relleno.toList()) {
            val m = lista?.misiones?.firstOrNull { it.id == id } ?: continue
            if (m.aceptada && m.origen == "tablero") continue
            if (m.objetivos.any { !it.completo && it.mapa?.substringBefore('@') == base }) quitar(id)
        }
    }

    /** Si lo de relleno deja [mapa] por ahora ([vetarRelleno]). */
    fun rellenoVetado(mapa: String, ahora: Long): Boolean {
        val base = mapa.substringBefore('@')
        val hasta = rellenoVetadoHasta[base] ?: return false
        if (ahora < hasta) return true
        rellenoVetadoHasta.remove(base); return false
    }
    /** Si lo último que dio [id] fue esperar (un NPC, que el servidor la marque lista, un rechazo…). */
    fun esperando(id: String): Boolean = esperaDesde.containsKey(id)

    /**
     * [id] vuelve al frente de la cola y se olvida lo que llevaba esperando: se le da otro turno ya. La marca de espera solo se borraba
     * cuando le tocaba por la cola, así que una prueba que había quedado atrás por esperar se quedaba detrás de todo aunque ya pudiera
     * avanzar.
     */
    fun alFrente(id: String) { if (cola.remove(id)) { cola.add(0, id); esperaDesde -= id } }
    private fun olvidar(id: String) { cola.remove(id); tocadas -= id; esperaDesde -= id; faltaDesde -= id; entregando -= id; solas -= id; relleno -= id }

    /**
     * Lo que no es relleno tiene algo que hacer (v1.276): el pase, las cartas y el farmeo del equipo lo esperan. Lo de relleno no los
     * frena: les cede ([cedeA]).
     */
    val ocupado: Boolean get() = !pausado && !firmeEspera && cola.any { it !in relleno }

    /**
     * El piloto decide el mapa: lo que no es relleno tiene algo que hacer o, si nada lo frena ([cedeA]), lo de relleno. Mientras tanto el
     * autopiloto no cambia de mapa.
     */
    val activo: Boolean get() = ocupado || (!pausado && cedeA == null && !rellenoEspera && cola.any { it in relleno })
    val actual: String? get() = cola.firstOrNull()

    /** El servidor rechazó aceptar o entregar [id] (con [motivo]): tras [RECHAZOS_MAX], el piloto deja de insistir un rato. */
    fun rechazada(id: String, motivo: String, ahora: Long) {
        val (n, ultimo) = rechazos[id] ?: (0 to 0L)
        rechazos[id] = (if (ahora - ultimo > RECHAZOS_MS) 1 else n + 1) to ahora
        motivoRechazo[id] = motivo
    }

    private fun rechazadaHace(id: String, ahora: Long): Boolean =
        rechazos[id]?.let { (n, ultimo) -> n >= RECHAZOS_MAX && ahora - ultimo <= RECHAZOS_MS } == true

    private fun esEspera(p: PasoPiloto) = p is PasoPiloto.Esperar || p is PasoPiloto.Npc

    /**
     * Por turnos en el grupo (v1.283, [MisionesDelGrupo.cederTurno]): [dueno] terminó su turno y lo suyo pasa detrás de lo de los demás.
     * Lo de relleno y las pruebas de clase (la de la principal y las del grupo, que van primero) no se mueven. Devuelve lo que toca ahora
     * (`«Cazar 20 Poring (de Bruma)»`, `la Historia`), o null si no cambió nada (nadie más tiene algo en la cola).
     */
    fun cederTurno(dueno: String, lista: ListaDeMisiones?): String? {
        val misiones = lista?.misiones?.associateBy { it.id } ?: emptyMap()
        val fija = { id: String -> misiones[id]?.let { it.origen == "marco" || it.tipo == "prueba-grupo" } == true }
        if (!MisionesDelGrupo.cederTurno(cola, dueno) { id -> id !in relleno && !fija(id) }) return null
        firmeEspera = false
        val ahora = cola.firstOrNull { it !in relleno } ?: return null
        return if (ahora == HISTORIA) "la Historia" else "«${misiones[ahora]?.nombre ?: ahora}»"
    }

    /**
     * Una misión de un acompañante que caza el grupo junto: su curso del Eden («eden-grupo»), su prueba de clase («prueba-grupo») o, desde
     * v1.264, un paso de su Historia o una de sus misiones ([MisionesDelGrupo]). Ya trae el mapa que abre para todos.
     */
    private fun delGrupo(m: Mision) = m.tipo == "eden-grupo" || m.tipo == "prueba-grupo" || MisionesDelGrupo.esDeSuPiloto(m.tipo)

    /**
     * Lo de cada misión de la cola a la vez (v1.264, para el piloto de un acompañante): lo de cazar lo caza el grupo con la principal (cada
     * una, una misión de ella) y lo demás (aceptar, entregar, las escenas, comprar) lo hace él, de a uno. Sin los turnos de [decidir]: sus
     * misiones no se esperan unas a otras mientras el grupo caza una. Lo que ya no está (terminada o sin más Historia) sale de la cola.
     */
    fun decidirCada(lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?, historia: Historia? = null, escena: Escena? = null,
                    ahora: Long = System.currentTimeMillis()): List<Pair<String, PasoPiloto>> {
        if (pausado) return emptyList()
        // Lo de relleno (v1.276) es de quien elige su mapa: con el grupo lo decide la principal (y la Jornada de cada uno avanza con lo que
        // caza el grupo en su mapa). Lo que quedó de cuando jugaba por su cuenta sale de la cola.
        relleno.toList().forEach { if (it in cola) olvidar(it) else relleno -= it }
        val r = cola.toList().mapNotNull { id -> pasoDe(id, lista, catalogo, mapaActual, historia, escena, ahora)?.let { id to it } }
        firmeEspera = r.isNotEmpty() && r.all { esEspera(it.second) }
        enRelleno = false
        return r
    }

    /**
     * Lo primero de la cola que se puede hacer sin cazar (aceptar, entregar, una escena, comprar), sin mover la cola (v1.385): con el grupo en dos
     * teléfonos, mientras lo lleva el otro ([EntreTelefonos]), lo de cazar espera su turno y esto no. Primero lo que no es relleno. Null si todo caza
     * o espera.
     */
    fun sinCazar(lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?, historia: Historia? = null, escena: Escena? = null,
                 ahora: Long = System.currentTimeMillis()): PasoPiloto? {
        if (pausado) return null
        for (id in cola.filter { it !in relleno } + cola.filter { it in relleno }) {
            val p = pasoDe(id, lista, catalogo, mapaActual, historia, escena, ahora) ?: continue
            if (p !is PasoPiloto.Cazar && !esEspera(p)) return p
        }
        return null
    }

    /**
     * Lo de la cola que hay que cazar ahora, cada cosa en el mapa que le toca y en su orden, sin mover la cola (v1.385): con los dos teléfonos del grupo
     * sincronizados ([EnlaceDeTelefonos]), el que sigue al otro se lo cuenta y lo caza el grupo entero. Lo de relleno no: es de quien elige el mapa.
     */
    fun cazas(lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?, historia: Historia? = null, escena: Escena? = null,
              ahora: Long = System.currentTimeMillis()): List<Pair<String, PasoPiloto.Cazar>> {
        if (pausado) return emptyList()
        // Qué se ignora ahí lo decide el teléfono que lo caza.
        val protege = protegerIgnorados
        protegerIgnorados = null
        try {
            return cola.filter { it !in relleno }.mapNotNull { id -> (pasoDe(id, lista, catalogo, mapaActual, historia, escena, ahora) as? PasoPiloto.Cazar)?.let { id to it } }
        } finally { protegerIgnorados = protege }
    }

    /**
     * Lo que toca ahora: lo primero de la cola que tiene algo que hacer (lo que solo espera más de [ESPERA_MAX] deja pasar al siguiente y
     * vuelve al final). Desde la v1.276, en dos partes: primero lo que no es relleno y, si eso solo espera (o no hay), lo de [relleno],
     * salvo que ceda ([cedeA]). [mapaDeOtro] (v1.385): el mapa lo elige el otro teléfono; que ahí no avance lo de relleno no dice nada.
     */
    fun decidir(lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?, historia: Historia? = null, escena: Escena? = null,
                ahora: Long = System.currentTimeMillis(), mapaDeOtro: Boolean = false): PasoPiloto {
        if (pausado) return PasoPiloto.Esperar("En pausa.")
        val firme = decidirEntre(false, lista, catalogo, mapaActual, historia, escena, ahora)
        firmeEspera = firme?.second != false
        if (firme != null && !firme.second) { enRelleno = false; return firme.first }
        val cede = cedeA
        var rel: Pair<PasoPiloto, Boolean>? = null
        if (cede == null) {
            rel = decidirEntre(true, lista, catalogo, mapaActual, historia, escena, ahora)
            // Sin avanzar nada en su mapa en [RELLENO_SIN_AVANCE_MS]: ese mapa se deja y sigue con lo demás de relleno.
            if (rel != null && !rel.second && sinAvance(rel.first, lista, catalogo, mapaActual.takeIf { !mapaDeOtro }, ahora))
                rel = decidirEntre(true, lista, catalogo, mapaActual, historia, escena, ahora)
            rellenoEspera = rel?.second != false
            if (rel != null && !rel.second) { enRelleno = true; return rel.first }
        }
        enRelleno = false
        if (cola.isEmpty()) { esperaDesde.clear(); return PasoPiloto.Listo }
        firme?.let { return it.first }
        rel?.let { return it.first }
        // Solo queda relleno y cede: espera sin frenar a nadie.
        return PasoPiloto.Esperar(textoDeLoQueCede(lista, cede ?: "lo demás"))
    }

    /**
     * Lo que toca en una parte de la cola: lo de [relleno] o lo demás ([deRelleno]). El primero de esa parte; si solo espera hace más de
     * [ESPERA_MAX], le toca al siguiente de la misma parte (y él vuelve al final de ella). null si no hay nada de esa parte; el segundo, true
     * si todo lo de esa parte solo espera.
     */
    private fun decidirEntre(deRelleno: Boolean, lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?, historia: Historia?,
                             escena: Escena?, ahora: Long): Pair<PasoPiloto, Boolean>? {
        var primeraEspera: PasoPiloto? = null
        var revisadas = 0
        while (true) {
            val parte = cola.filter { (it in relleno) == deRelleno }
            if (parte.isEmpty()) return primeraEspera?.let { it to true }
            if (revisadas >= parte.size) return (primeraEspera ?: PasoPiloto.Esperar("Esperando.")) to true
            val id = parte.first()
            val r0 = pasoDe(id, lista, catalogo, mapaActual, historia, escena, ahora) ?: run {
                // Quedó hecha (o ya no está) la que tenía el turno: por turnos en el grupo (v1.283), le toca al siguiente.
                if (!deRelleno) cederTurno(MisionesDelGrupo.dueno(id), lista)?.let { avisos += "por turnos en el grupo, ahora le toca a $it." }
                null
            } ?: continue
            // Lo de relleno en un mapa que se deja por ahora ([vetarRelleno]; un contrato ya aceptado sigue en la cola): espera su turno.
            val r = if (deRelleno && r0 is PasoPiloto.Cazar && rellenoVetado(r0.mapa, ahora)) {
                val n = lista.misiones.firstOrNull { it.id == id }?.nombre ?: id
                val donde = r0.objetivo.mapaNombre ?: catalogo?.mapa(r0.mapa)?.nombre ?: r0.mapa
                val texto = PasoPiloto.Esperar("«$n»: $donde queda para más tarde (ahí no avanzaba o moriste).")
                if (primeraEspera == null) primeraEspera = texto
                if (parte.size > 1) alFinalDeSuParte(id)
                revisadas++
                continue
            } else r0
            if (!esEspera(r)) { esperaDesde -= id; return r to false }
            // Espera a que su mapa abra para todo el grupo (v1.289): no guarda el turno; le toca enseguida a la siguiente de su parte.
            if (r is PasoPiloto.Esperar && r.sinTurno) {
                if (primeraEspera == null) primeraEspera = r
                if (parte.size > 1) alFinalDeSuParte(id)
                revisadas++
                continue
            }
            val desde = esperaDesde.getOrPut(id) { ahora }
            if (ahora - desde < ESPERA_MAX) return r to false
            // Lleva 2 min sin poder avanzar: la siguiente de su parte tiene su turno (esta vuelve al final de su parte).
            if (primeraEspera == null) primeraEspera = r
            if (parte.size > 1) alFinalDeSuParte(id)
            revisadas++
        }
    }

    /**
     * Lo de relleno lleva [RELLENO_SIN_AVANCE_MS] cazando en su mapa sin que avance nada (v1.276: un monstruo que no aparece, uno que el bot
     * no ataca): ese mapa se deja [RELLENO_VETO_MS] ([vetarRelleno]) y [PlanDeMisiones] elige otro. Solo cuenta el tiempo en el mapa (de
     * viaje, cediendo al pase o haciendo otra cosa, no). true si lo dejó.
     */
    private fun sinAvance(paso: PasoPiloto, lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?, ahora: Long): Boolean {
        val c = paso as? PasoPiloto.Cazar
        val mapa = c?.mapa?.substringBefore('@')
        if (c == null || mapa == null || mapaActual?.substringBefore('@') != mapa) { cazaDeRelleno = null; return false }
        val hecho = relleno.sumOf { id ->
            lista.misiones.firstOrNull { it.id == id }?.objetivos?.filter { it.mapa?.substringBefore('@') == mapa }?.sumOf { it.actual ?: 0L } ?: 0L
        }
        val antes = cazaDeRelleno
        if (antes == null || antes.mapa != mapa || antes.hecho != hecho || ahora - antes.visto > 3 * 60_000L) {
            cazaDeRelleno = CazaDeRelleno(mapa, hecho, ahora, ahora); return false
        }
        antes.visto = ahora
        if (ahora - antes.desde < RELLENO_SIN_AVANCE_MS) return false
        cazaDeRelleno = null
        vetarRelleno(mapa, ahora, lista)
        avisos += "${RELLENO_SIN_AVANCE_MS / 60_000} min cazando en ${c.objetivo.mapaNombre ?: catalogo?.mapa(mapa)?.nombre ?: mapa} sin que avance; dejo ese mapa " +
            "${RELLENO_VETO_MS / 3_600_000} h y sigo con lo demás."
        return true
    }

    /** [id] al final de su parte de la cola: lo de relleno, al final de todo; lo demás, detrás de lo último que no es relleno. */
    private fun alFinalDeSuParte(id: String) {
        val esRelleno = id in relleno
        if (!cola.remove(id)) return
        if (esRelleno) cola.add(id) else cola.add(cola.indexOfLast { it !in relleno } + 1, id)
    }

    /** «3 misiones de la Jornada y 1 contrato del Tablón esperan: primero el Pase de Batalla.» */
    private fun textoDeLoQueCede(lista: ListaDeMisiones, a: String): String {
        val de = cola.filter { it in relleno }.map { id -> lista.misiones.firstOrNull { it.id == id }?.origen }
        val j = de.count { it == "jornada" }
        val t = de.count { it == "tablero" }
        val que = listOfNotNull(
            j.takeIf { it > 0 }?.let { if (it == 1) "1 misión de la Jornada" else "$it misiones de la Jornada" },
            t.takeIf { it > 0 }?.let { if (it == 1) "1 contrato del Tablón" else "$it contratos del Tablón" },
        ).joinToString(" y ").ifBlank { "Lo de relleno" }
        return "$que espera${if (j + t > 1) "n" else ""}: primero $a."
    }

    /** Lo que toca con [id], o null si ya no está (se quitó de la cola: terminada, desaparecida o sin más historia). */
    private fun pasoDe(id: String, lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?, historia: Historia?, escena: Escena?, ahora: Long): PasoPiloto? {
        if (id == HISTORIA) {
            val r = decidirHistoria(historia, escena, lista, catalogo, mapaActual, ahora)
            if (r == null) { cola.remove(id); esperaDesde -= id; solas -= id; relleno -= id }
            return protegido(conViaje(r, "Historia: «${historia?.actual?.titulo ?: (r as? PasoPiloto.Cazar)?.objetivo?.texto ?: ""}»", catalogo, mapaActual))
        }
        val m = lista.misiones.firstOrNull { it.id == id }
        if (m == null) {
            // Entregada (o el curso de un acompañante que ya quedó listo): se quita. Si no, puede ser una lista a medias (tras un
            // viaje llega por partes): se espera [FALTA_MAX] antes de darla por ida.
            val desde = faltaDesde.getOrPut(id) { ahora }
            if (id !in entregando && !id.startsWith("grupo:") && ahora - desde < FALTA_MAX)
                return PasoPiloto.Esperar("Esperando que el servidor vuelva a mandar la lista de misiones…")
            olvidar(id); return null
        }
        // Volvió: lo que esperó mientras faltaba no cuenta para su turno.
        if (faltaDesde.remove(id) != null) esperaDesde -= id
        val terminada = m.estado == "concluida" && !m.aceptada && !m.lista
        if (terminada && (id in tocadas || !m.repetible)) { olvidar(id); return null }
        // La Jornada completa (v1.275): la paga el juego solo (no hay «receber»); ya no queda nada que hacer.
        if (m.origen == "jornada" && m.lista) { olvidar(id); return null }
        // Un contrato del Tablón que el piloto entregó vuelve como «Entregado» (o en recarga), v1.275: ya está hecho y sale de la cola (antes
        // lo aceptaba otra vez en la misma vuelta, sin fin). Lo que tomó solo y ya entregaste (tú, en el juego) también. Repetirlo lo decide
        // [PlanDeMisiones] (v1.276: como relleno, si el juego lo deja aceptar de nuevo); con «Hacer», se acepta de nuevo.
        if (m.origen == "tablero" && !m.aceptada && !m.lista &&
            (id in entregando || m.estado == "recarga" && id in solas || (m.entregada && id in solas && id !in relleno))) {
            olvidar(id); return null
        }
        // Lo que tomó solo y el estilo «Só itens» no deja aceptar: sale de la cola (el estilo lo elegiste tú; no se cambia por esto).
        if (id in solas && !m.aceptada && !m.lista && (porElEstilo(m.rechazo) || porElEstilo(motivoRechazo[id]))) { olvidar(id); return null }
        val r = decidirUna(m, lista, catalogo, mapaActual, ahora, cambiaElEstilo = id !in solas, sola = id in solas)
        // La Jornada que tomó solo de relleno y cuyo mapa ya no abre para todo el grupo (v1.289; la tomó mientras el de menor nivel no
        // contaba: lo jugabas a mano o estaba desconectado) sale de la cola con las demás de ese mapa: [PlanDeMisiones] elige uno que abre
        // para todos. Antes esperaba 2 min por misión con el turno y el líder seguía ahí, sin el apoyo, que no entraba.
        if (r is PasoPiloto.Esperar && r.sinTurno && id in relleno && m.origen == "jornada") { dejarLaJornada(m, lista, catalogo); return null }
        return protegido(conViaje(r, "«${m.nombre}»", catalogo, mapaActual))
    }

    /**
     * Saca de la cola lo de relleno de la Jornada en el mapa de [m] (v1.289, [pasoDe]): ese mapa no abre para [nivelPersonaje]. Lo dice una
     * vez por mapa ([avisos]). Es lo que tomó solo: [PlanDeMisiones] lo vuelve a tomar cuando su mapa abra para todos.
     */
    private fun dejarLaJornada(m: Mision, lista: ListaDeMisiones, catalogo: Catalogo?) {
        val o = m.objetivos.firstOrNull { !it.completo && !it.mapa.isNullOrBlank() }
        val mapa = o?.mapa?.substringBefore('@')
        val ids = relleno.filter { id ->
            id == m.id || lista.misiones.firstOrNull { it.id == id }?.let { x -> x.origen == "jornada" && mapa != null &&
                x.objetivos.any { !it.completo && it.mapa?.substringBefore('@') == mapa } } == true
        }
        ids.forEach { quitar(it) }
        val nombre = o?.mapaNombre ?: mapa?.let { catalogo?.mapa(it)?.nombre } ?: mapa ?: "su mapa"
        val abre = mapa?.let { catalogo?.mapa(it)?.nivelQueAbre }
        avisos += "la Jornada en $nombre" + (if (abre != null) " abre en el nivel $abre" else " no abre") + porQuien() +
            ": la dejo por ahora (${if (ids.size == 1) "1 misión" else "${ids.size} misiones"}) y sigo en un mapa que abra para todos."
    }

    /** « y X tiene 39» ([elDeMenorNivel]) o, sin saber quién, « (el de menor nivel tiene 39)». */
    private fun porQuien(): String = elDeMenorNivel?.let { " y $it tiene $nivelPersonaje" } ?: " (el de menor nivel tiene $nivelPersonaje)"

    /** En qué nivel abre [mapa] si no abre para [nivelPersonaje] (v1.289); null si abre o no se sabe. */
    private fun abreDespues(mapa: String, catalogo: Catalogo?): Int? =
        catalogo?.mapa(mapa.substringBefore('@'))?.nivelQueAbre?.takeIf { nivelPersonaje in 1 until it }

    /**
     * En qué nivel abre [mapa] si no abre para quien hace el viaje ([nivelPropio], v1.305): ahí el juego no deja ir, lo haya elegido quien
     * lo haya elegido. Null si abre o si no se sabe (su nivel o el del mapa).
     */
    private fun noAbreParaQuienViaja(mapa: String, catalogo: Catalogo?): Int? =
        catalogo?.mapa(mapa.substringBefore('@'))?.nivelQueAbre?.takeIf { nivelPropio in 1 until it }

    /**
     * Cazar en un mapa al que el viaje no llega ([mapasSinViaje], v1.305), sin estar ya ahí: espera sin el turno, y le toca a lo demás (si no
     * hay, el autopiloto elige el mapa). [que] es lo que se caza («Misión» o «Historia: «Paso»»). Lo demás, tal cual.
     */
    private fun conViaje(r: PasoPiloto?, que: String, catalogo: Catalogo?, mapaActual: String?): PasoPiloto? {
        if (r !is PasoPiloto.Cazar) return r
        val mapa = r.mapa.substringBefore('@')
        if (mapa !in mapasSinViaje || mapaActual?.substringBefore('@') == mapa) return r
        val donde = r.objetivo.mapaNombre ?: catalogo?.mapa(mapa)?.nombre ?: mapa
        return PasoPiloto.Esperar("$que: el viaje a $donde no llegó las últimas veces; sigo con lo demás y lo vuelvo a probar en un rato.", sinTurno = true)
    }

    /**
     * El mapa (su nombre) y su nivel de un objetivo de matar de [m] que no abre para [nivelPersonaje] y cuyo monstruo no vive en otro mapa que
     * abra (v1.289): ese no se puede cazar con todo el grupo. Null si todo lo de matar se puede (lo de juntar o comprar lo decide lo demás).
     */
    private fun mapaCerradoDe(m: Mision, catalogo: Catalogo?): Pair<String, Int>? {
        if (nivelPersonaje <= 0 || catalogo == null) return null
        for (o in m.objetivos) {
            val mob = o.monstruo ?: continue
            if (o.completo) continue
            val mapa = o.mapa?.substringBefore('@')?.takeIf { it.isNotBlank() } ?: continue
            val abre = abreDespues(mapa, catalogo) ?: continue
            if (catalogo.mapas.any { mp -> mp.id != mapa && mp.nivelMedio > 0 && mp.nivelQueAbre <= nivelPersonaje && mp.monstruos.any { it.id == mob } }) continue
            return (o.mapaNombre ?: catalogo.mapa(mapa)?.nombre ?: mapa) to abre
        }
        return null
    }

    /** Un paso de cazar con la lista de ignorados que de verdad va al bot ([protegerIgnorados], v1.271). */
    private fun protegido(p: PasoPiloto?): PasoPiloto? {
        if (p !is PasoPiloto.Cazar || p.ignorar.isNullOrEmpty()) return p
        val f = protegerIgnorados ?: return p
        val l = f(p.mapa, p.ignorar)
        return if (l == p.ignorar) p else p.copy(ignorar = l)
    }

    /**
     * El paso actual de la historia; null si ya no hay (se quita de la cola): solo al final de las Crónicas. v1.214: con el capítulo
     * terminado se espera al siguiente (antes se quitaba de la cola y el capítulo siguiente no se hacía) y, si la Historia está parada
     * por el estilo «Só itens» del juego, se dice eso.
     */
    private fun decidirHistoria(h: Historia?, esc: Escena?, lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?, ahora: Long): PasoPiloto? {
        h ?: return PasoPiloto.Esperar("Esperando la historia del servidor…")
        if (h.terminada) return null
        // Parada por el estilo «Só itens»: se pasa a «Aventura completa» (v1.215; antes esperaba a que lo cambiaras tú). Si la tomó solo
        // (v1.275), sale de la cola: el estilo lo elegiste tú.
        val tuya = HISTORIA !in solas
        if (h.pausada) return if (tuya) aAventura("Historia", ahora) else null
        val p = h.actual ?: return PasoPiloto.Esperar(when {
            h.proximoNivel != null && nivelPersonaje in 1 until h.proximoNivel -> "Historia: el capítulo ${h.proximoCapitulo ?: "siguiente"} abre en el nivel ${h.proximoNivel}; sigo cuando llegues."
            else -> "Historia: capítulo terminado; espero que el servidor abra el siguiente."
        })
        p.recusa?.let { return if (!porElEstilo(it)) PasoPiloto.Esperar("Historia: «${p.titulo}»: ${it.trimEnd('.')}.") else if (tuya) aAventura("Historia", ahora) else null }
        val cena = p.cenaId
        if (cena != null && (p.tipo == "cena" || p.acao == "ver-cena")) {
            if (esc != null && esc.id == cena) {
                return when {
                    esc.vista -> PasoPiloto.Esperar("Historia: escena vista, esperando el siguiente paso.")
                    esc.pideEleccion -> escoger(esc, ahora)
                    else -> PasoPiloto.CerrarEscena(esc.id)
                }
            }
            // Ya se eligió [ESCOGER_MAX] veces y la escena no avanza: tampoco se vuelve a pedir (el servicio la daba por vista sin opción).
            if (escogidasDeMas(cena, ahora) > 0) return PasoPiloto.Esperar("Historia: elegí en «${p.titulo}» y la escena no avanza; elígelo en Misiones dentro del juego.")
            return if (!p.cenaVista) PasoPiloto.PedirEscena(cena) else PasoPiloto.Esperar("Historia: «${p.titulo}».")
        }
        if (p.acao == "aceitar" || p.acao == "receber") {
            if (rechazadaHace(p.id, ahora)) return PasoPiloto.Esperar("Historia: el servidor no deja «${p.titulo}» (${motivoRechazo[p.id] ?: "sin motivo"}); lo vuelvo a intentar en unos minutos.")
            return PasoPiloto.AccionHistoria(p.acao, p.id, p.titulo)
        }
        // Un paso de «achar item» (obter) cuenta lo que cae después de aceptarlo: ahí comprar no sirve ni la mochila dice cuántos van.
        lista.misiones.firstOrNull { it.id == p.id }?.let { return decidirUna(it, lista, catalogo, mapaActual, ahora, cuentaLaMochila = p.tipo != "obter", cambiaElEstilo = tuya, sola = !tuya) }
        if (p.mapa != null) {
            // El mapa del paso no abre para su nivel (recusaDaViagem): el viaje no sale; se espera a tener el nivel.
            p.recusaViaje?.let { return PasoPiloto.Esperar("Historia: «${p.titulo}»: ${it.trimEnd('.')}; sigo cuando llegues.") }
            // La tomó sola y el mapa del paso no abre para todo el grupo (v1.289): espera, sin el turno, a que abra para todos (antes iba igual
            // y el que no entraba, el apoyo, cazaba aparte). La que pusiste tú con «Hacer la Historia» va igual, como antes.
            if (!tuya) abreDespues(p.mapa, catalogo)?.let { abre ->
                return PasoPiloto.Esperar("Historia: «${p.titulo}»: ${p.mapaNombre ?: catalogo?.mapa(p.mapa.substringBefore('@'))?.nombre ?: p.mapa} abre en el nivel $abre" +
                    porQuien() + "; sigo cuando abra para todos.", sinTurno = true)
            }
            // Ni la que pusiste tú va a un mapa que no abre para quien viaja (v1.305): el juego no deja ir y el viaje se pedía cada 90 s,
            // con el bot apagado en la ciudad. Espera sin el turno.
            noAbreParaQuienViaja(p.mapa, catalogo)?.let { abre ->
                return PasoPiloto.Esperar("Historia: «${p.titulo}»: ${p.mapaNombre ?: catalogo?.mapa(p.mapa.substringBefore('@'))?.nombre ?: p.mapa} abre en el nivel $abre" +
                    " y tengo $nivelPropio; sigo cuando llegue (antes el juego no deja viajar ahí).", sinTurno = true)
            }
            // Con partes (cazar a varios monstruos), a quién atacar sale de las que faltan (v1.214): sus nombres, no el título del paso.
            val faltan = p.partes.filter { !it.completa && it.rotulo.isNotBlank() }
            val texto = if (faltan.isNotEmpty()) faltan.joinToString(" · ") { "${it.rotulo} (${it.actual}/${it.total})" } else p.titulo
            val obj = Objetivo(p.id, texto, p.actual?.toLong(), p.total?.toLong(), p.mapa, p.mapaNombre, null)
            // A quién atacar no se sabe: no se toca lo que ignoras (null), salvo que el catálogo diga quién hay ahí. Si el
            // mapa solo tiene al de la misión (nada que ignorar), se ignora nada: con null seguía lo que tú ignorabas y, si
            // era ese monstruo, la historia no avanzaba.
            val (atacar, ignorar) = LectorDeMisiones.aQuienAtacar(obj, catalogo)
            return PasoPiloto.Cazar(HISTORIA, obj, p.mapa.substringBefore('@'), if (atacar.isEmpty() && ignorar.isEmpty()) null else ignorar.map { it.id }, null)
        }
        return PasoPiloto.Esperar("Historia: «${p.titulo}»" + (if (p.actual != null && p.total != null) " (${p.actual}/${p.total})" else "") +
            if (esDeNivel(p.titulo)) ": se cumple subiendo de nivel; el bot sigue cazando." else ".")
    }

    /**
     * La escena pregunta algo (el camino del capítulo): el piloto elige la primera opción (v1.215). El servidor solo manda `{id, rotulo}`
     * de cada una, sin lo que da: no hay con qué preferir otra. Si ya se mandó [ESCOGER_MAX] veces y la escena sigue igual, se espera.
     */
    private fun escoger(esc: Escena, ahora: Long): PasoPiloto {
        val (id, rotulo) = esc.opciones.first()
        val intentos = escogidasDeMas(esc.id, ahora)
        if (intentos > 0)
            return PasoPiloto.Esperar("Historia: elegí «$rotulo» en «${esc.pregunta ?: "la escena"}» $intentos veces y la escena no avanza; elígelo en Misiones dentro del juego.")
        return PasoPiloto.Escoger(esc.id, id, rotulo, esc.pregunta)
    }

    /** Cuántas veces se mandó la opción de [cena] en [ESCOGER_VENTANA], si ya son [ESCOGER_MAX] o más; 0 si todavía se puede mandar. */
    private fun escogidasDeMas(cena: String, ahora: Long): Int =
        escogidas[cena]?.takeIf { (n, ultima) -> n >= ESCOGER_MAX && ahora - ultima <= ESCOGER_VENTANA }?.first ?: 0

    /**
     * [cuentaLaMochila]: lo que la misión pide entregar se cuenta en la mochila (casi todas; no un paso de «achar item» de la
     * historia, que cuenta lo que cae después de aceptarlo): entonces se puede comprar, y lo que ya hay en la mochila cuenta.
     * [cambiaElEstilo]: si el estilo «Só itens» no la deja, se pasan las misiones a «Aventura completa» (lo que elegiste tú); si no (lo
     * que tomó solo, v1.275), se espera.
     */
    private fun decidirUna(m: Mision, lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?, ahora: Long, cuentaLaMochila: Boolean = true,
                           cambiaElEstilo: Boolean = true, sola: Boolean = false): PasoPiloto {
        val estilo = { que: String -> if (cambiaElEstilo) aAventura(que, ahora)
            else PasoPiloto.Esperar("$que: tus misiones están en el estilo «Solo objetos» del juego y así no anda; vuelve a «Aventura completa» para seguirla.") }
        // La Jornada de Midgard (v1.275): no se acepta ni se entrega (el juego no tiene cómo); empieza con el primer monstruo que cazas
        // en su mapa y la paga el juego al completarla. Se caza directo.
        val jornada = m.origen == "jornada"
        if (jornada && m.estado == "bloqueada")
            return PasoPiloto.Esperar("«${m.nombre}»: la Jornada de Midgard se abre cuando eliges una profesión (el primer cambio de clase)" +
                (m.rechazo?.let { "; ${it.trimEnd('.')}" } ?: "") + ".")
        if (!jornada && (m.lista || !m.aceptada) && rechazadaHace(m.id, ahora)) {
            // El Prólogo y las del Aprendiz no andan en el estilo «Só itens»: se pasa a «Aventura completa» (v1.215).
            if (porElEstilo(motivoRechazo[m.id])) return estilo("«${m.nombre}»")
            return PasoPiloto.Esperar("El servidor no deja ${if (m.lista) "entregar" else "aceptar"} «${m.nombre}» (${motivoRechazo[m.id] ?: "sin motivo"}); lo vuelvo a intentar en unos minutos.")
        }
        if (m.lista) { entregando += m.id; return if (m.armas.size > 1) PasoPiloto.ElegirArma(m.id, m.armas) else PasoPiloto.Entregar(m.id) }
        if (!m.aceptada && !jornada) {
            return when {
                porElEstilo(m.rechazo) -> estilo("«${m.nombre}»")
                m.estado == "bloqueada" -> PasoPiloto.Esperar("«${m.nombre}» está bloqueada todavía" + (m.rechazo?.let { ": ${it.trimEnd('.')}" } ?: "") + ".")
                // El servidor dice por qué no deja aceptarla (sin vaga, nivel, recarga, uno a la vez): se espera, no es cosa de un NPC (v1.214).
                m.rechazo != null -> PasoPiloto.Esperar("«${m.nombre}»: ${m.rechazo.trimEnd('.')}; lo vuelvo a mirar cuando cambie.")
                // Una prueba de clase que no se acepta desde la ventana (la da el Mestre): la hace el cambio de clase de la app, que va con
                // el Mestre cuando la build que elegiste llega al nivel de clase (v1.215; antes decía «habla con un NPC»).
                !m.ejecutable && esDeClase(m) -> PasoPiloto.Esperar("«${m.nombre}» no se acepta en la ventana Misiones: la da el Maestro de la clase, y el cambio de clase de la app va con él cuando la build que elegiste lo pide.")
                !m.ejecutable -> PasoPiloto.Npc(m.id, "«${m.nombre}» no se acepta en la ventana Misiones: se empieza hablando con " + (m.npc?.let { "«$it»" } ?: "un NPC") +
                    " dentro del juego. Cuando la aceptes, el piloto la sigue solo (caza, compra y entrega).")
                m.esperaSeg > 0 -> PasoPiloto.Esperar("«${m.nombre}» se puede repetir en ${(m.esperaSeg + 59) / 60} min.")
                // Cada tipo tiene sus vagas (v1.214): la troca de clase, la Jornada o una página del Álbum no esperan por los contratos.
                lista.sinVagaPara(m) -> PasoPiloto.Esperar("Sin vaga para aceptar «${m.nombre}»: entrega o abandona otra de su tipo.")
                // Lo que tomó solo no se acepta mientras haya que cazarlo en un mapa que no abre para todo el grupo y no viva en otro que sí
                // (v1.289; [PlanDeMisiones.soltar] lo saca de la cola): aceptado, ocupaba su vaga sin poder hacerse.
                sola && !delGrupo(m) && mapaCerradoDe(m, catalogo) != null -> mapaCerradoDe(m, catalogo)!!.let { (donde, abre) ->
                    PasoPiloto.Esperar("«${m.nombre}»: $donde abre en el nivel $abre" + porQuien() + "; no la acepto hasta que abra para todos.", sinTurno = true)
                }
                m.sePuedeAceptar -> { tocadas += m.id; PasoPiloto.Aceptar(m.id) }
                else -> PasoPiloto.Esperar("«${m.nombre}» no se puede aceptar ahora (${m.estado}).")
            }
        }
        tocadas += m.id
        // El curso del Eden de un acompañante (v1.216): lo que pide entregar cuenta en SU mochila y lo compra él. Su prueba de clase la
        // compra su propio piloto (aquí no se cuenta ninguna mochila: la de la principal no es la suya).
        val grupo = delGrupo(m)
        // Su Historia y sus misiones (v1.264): su propio piloto ya miró su mochila, sus compras y si le toca cazar; aquí solo se caza.
        val cuenta = cuentaLaMochila && !MisionesDelGrupo.esDeSuPiloto(m.tipo)
        val bolsa = if (m.tipo == "eden-grupo") ranuraDelGrupo(m.id)?.let { bolsaDelGrupo?.invoke(it) } else null
        val mochila = if (grupo) bolsa?.enMochila else enMochila
        // Lo que hay en la mochila ya cuenta (v1.213): lo recién comprado o juntado no se sale a cazar mientras llega la lista nueva.
        val cumplido = { o: Objetivo -> o.completo || (cuenta && o.itemId != null && o.total != null && o.total > 0 &&
            (mochila?.invoke(o.itemId) ?: 0) >= o.total) }
        // Lo que ya tienes en el armazém y no conviene cazar se saca de ahí (v1.215: gratis, antes que comprarlo).
        if (cuenta && !grupo) decidirRetiro(m, catalogo, cumplido, ahora)?.let { return it }
        // Lo que vende una tienda y no conviene cazar va primero: un viaje a la tienda trae todo lo de la misión que vende (v1.213).
        if (cuenta && (!grupo || bolsa != null))
            decidirCompra(m, catalogo, cumplido, ahora, mochila, if (grupo) bolsa?.zenyLibre else zenyLibre)?.let { return it }
        val obj = m.objetivos.firstOrNull { !cumplido(it) && !it.mapa.isNullOrBlank() && !esDeTienda(it) }
        if (obj != null) {
            val mapa = obj.mapa!!.substringBefore('@')
            // La Jornada solo cuenta el abate en su mapa (v1.275): si no abre para su nivel (o para el de menor nivel del grupo), se espera.
            // Sin el turno (v1.289): eso no se arregla en 2 min, y mientras tanto el grupo caza en otro lado.
            if (jornada) abreDespues(mapa, catalogo)?.let { abre ->
                return PasoPiloto.Esperar("«${m.nombre}»: ${obj.mapaNombre ?: mapa} abre en el nivel $abre" + (if (elDeMenorNivel != null) porQuien() else "") +
                    "; solo cuentan los que caces ahí.", sinTurno = true)
            }
            // La Jornada (v1.276): todos los de la Jornada que faltan en ese mapa, no solo el de esta misión (cada abate cuenta para la suya;
            // antes las demás del mapa esperaban su turno ignoradas).
            if (jornada) catalogo?.mapa(mapa)?.takeIf { it.monstruos.isNotEmpty() }?.let { mp ->
                val faltan = jornadaQueFalta(lista, mapa) + listOfNotNull(obj.monstruo)
                if (mp.monstruos.any { it.id in faltan })
                    return PasoPiloto.Cazar(m.id, obj, mapa, mp.monstruos.filter { it.id !in faltan }.map { it.id }, null)
            }
            // Su mapa no abre para el de menor nivel del grupo: se caza en otro donde vive el mismo monstruo (o cae el objeto) que sí abre.
            if (!jornada) mapaParaTodos(m.id, obj, mapa, catalogo, mapaActual, ahora)?.let { alt ->
                val ignorar = alt.monstruos.filter { mo -> if (obj.monstruo != null) mo.id != obj.monstruo else obj.itemId !in mo.drops }.map { it.id }
                return PasoPiloto.Cazar(m.id, obj.copy(mapa = alt.id, mapaNombre = alt.nombre), alt.id, ignorar, obj.itemId)
            }
            // Sin otro mapa que abra para todos, lo que tomó solo espera (v1.289), sin el turno: lo tomó cuando su mapa abría para el de menor
            // nivel (o mientras ese no contaba: lo jugabas a mano). Lo que elegiste tú va igual al de la misión, como antes.
            if (sola && !delGrupo(m)) abreDespues(mapa, catalogo)?.let { abre ->
                return PasoPiloto.Esperar("«${m.nombre}»: ${obj.mapaNombre ?: catalogo?.mapa(mapa)?.nombre ?: mapa} abre en el nivel $abre" + porQuien() +
                    "; la sigo cuando abra para todos.", sinTurno = true)
            }
            // Ni lo que elegiste tú, ni lo del grupo, va a un mapa que no abre para quien viaja (v1.305): el juego no deja ir, el viaje se
            // pedía cada 90 s para siempre y el bot quedaba apagado en la ciudad. Espera sin el turno: le toca a lo demás y, si no hay, el
            // autopiloto elige dónde cazar mientras tanto.
            noAbreParaQuienViaja(mapa, catalogo)?.let { abre ->
                return PasoPiloto.Esperar("«${m.nombre}»: ${obj.mapaNombre ?: catalogo?.mapa(mapa)?.nombre ?: mapa} abre en el nivel $abre y tengo $nivelPropio; " +
                    "la sigo cuando llegue (antes el juego no deja viajar ahí).", sinTurno = true)
            }
            val (atacar, ignorar) = LectorDeMisiones.aQuienAtacar(obj, catalogo)
            // Sin el mapa en el catálogo no se sabe quién hay: null = no se toca lo que ignoras.
            return PasoPiloto.Cazar(m.id, obj, mapa, if (atacar.isEmpty() && ignorar.isEmpty()) null else ignorar.map { it.id }, obj.itemId)
        }
        // La Jornada sin mapa no se caza en otro (no contaría); completa, la paga el juego.
        if (jornada) return PasoPiloto.Esperar("«${m.nombre}»: " +
            if (m.objetivos.all { cumplido(it) }) "completa; el juego la paga solo." else "no sé en qué mapa cuenta (solo cuentan los de su mapa).")
        // Un monstruo sin mapa (los cursos del Eden y las pruebas suelen traer solo `mob`): el mapa más tranquilo del catálogo
        // donde vive y que abre para su nivel. Antes eso salía como «hazlo dentro del juego» y el curso se quedaba esperando. Los
        // del grupo («eden-grupo») ya traen el mapa que abre para todos: no se cambia por uno que solo abre para la principal.
        // v1.213: el primero que tenga dónde (antes solo se miraba el primero sin cumplir y, si ese no tenía mapa, la misión paraba
        // aunque el siguiente sí se pudiera cazar).
        if (!delGrupo(m)) for (o in m.objetivos) {
            val mob = o.monstruo ?: continue
            if (cumplido(o) || !o.mapa.isNullOrBlank()) continue
            val mapa = catalogo?.mapas?.filter { mp -> mp.monstruos.any { it.id == mob } && mp.nivelMedio > 0 && (nivelPersonaje <= 0 || mp.nivelQueAbre <= nivelPersonaje) }
                ?.minByOrNull { it.nivelMedio } ?: continue
            val ignorar = mapa.monstruos.filter { it.id != mob }.map { it.id }
            return PasoPiloto.Cazar(m.id, o.copy(mapa = mapa.id, mapaNombre = mapa.nombre), mapa.id, ignorar, null)
        }
        // Un objeto que entregar sin mapa (o que se iba a comprar y no alcanzó): el mapa más tranquilo del catálogo donde algún
        // monstruo lo suelta (abierto para su nivel y con nivel conocido: uno cerrado haría reintentar el viaje cada 90 s para
        // siempre). v1.200: entre los que lo dan al menos a la mitad de la mejor probabilidad ([mapaParaJuntar]).
        for (o in m.objetivos) {
            val item = o.itemId ?: continue
            if (cumplido(o)) continue
            val mapa = mapaDondeCae(item, catalogo) ?: continue
            val ignorar = mapa.monstruos.filter { item !in it.drops }.map { it.id }
            return PasoPiloto.Cazar(m.id, o.copy(mapa = mapa.id, mapaNombre = mapa.nombre), mapa.id, ignorar, item)
        }
        val sinMapa = m.objetivos.firstOrNull { !cumplido(it) }
        // El curso o la prueba de un acompañante sin cómo cazarlo con todo el grupo ni comprarlo: por qué (v1.216).
        if (sinMapa != null && grupo) return sinCaminoDelGrupo(m, sinMapa, catalogo, bolsa, ahora)
        return if (sinMapa != null) sinCamino(m, sinMapa, catalogo, cuenta, ahora)
        else PasoPiloto.Esperar("«${m.nombre}»: objetivos cumplidos, esperando que el servidor la marque lista.")
    }

    /**
     * Una prueba de clase (del Marco de Classe, o la de un acompañante) o una tarjeta de la sección Classe del juego (la troca, la segunda
     * profesión, el renacimiento; por su nombre en portugués, como lo manda el servidor): de esas se ocupa el cambio de clase de la app
     * ([PlanDeClase]).
     */
    private fun esDeClase(m: Mision): Boolean = m.tipo == "marco" || m.tipo == "prueba-grupo" ||
        Regex("""\b(troca de classe|segunda profiss|renasc|transcend|prova de (voca|especializa))""")
            .containsMatchIn(sinAcentos("${m.id.replace('-', ' ')} ${m.nombre} ${m.descripcion}"))

    /** Los monstruos con una misión de la Jornada sin completar en [mapa] (v1.276). */
    private fun jornadaQueFalta(lista: ListaDeMisiones, mapa: String): Set<Int> =
        lista.misiones.asSequence().filter { it.origen == "jornada" && !it.lista && it.estado != "bloqueada" && it.estado != "concluida" }
            .flatMap { it.objetivos.asSequence() }
            .filter { !it.completo && it.mapa?.substringBefore('@') == mapa }
            .mapNotNull { it.monstruo }.toSet()

    /** El mapa abierto para su nivel (y con nivel conocido) donde juntar [item] ([mapaParaJuntar]); null si no hay. */
    private fun mapaDondeCae(item: Int, catalogo: Catalogo?): MapaDelCatalogo? =
        catalogo?.mapas?.filter { mp -> mp.monstruos.any { item in it.drops } && mp.nivelMedio > 0 && (nivelPersonaje <= 0 || mp.nivelQueAbre <= nivelPersonaje) }
            ?.let { mapaParaJuntar(it, item) }

    /** El mapa de [o] (sin canal), si trae uno. */
    private fun mapaDe(o: Objetivo): String? = o.mapa?.substringBefore('@')?.takeIf { it.isNotBlank() }

    /**
     * El objetivo pide un objeto y su mapa es el de una tienda (una ciudad): es de comprar, no de cazar. Sin esto el piloto mandaba
     * al bot a «cazar» a la ciudad.
     */
    private fun esDeTienda(o: Objetivo): Boolean = o.itemId != null && mapaDe(o)?.let { m -> tiendas.any { it.mapa == m } } == true

    /** ¿Se puede cazar [o]? Con su mapa (si no es el de una tienda), o en un mapa abierto para su nivel donde cae su objeto. */
    private fun cazable(o: Objetivo, catalogo: Catalogo?): Boolean =
        (mapaDe(o) != null && !esDeTienda(o)) || o.itemId?.let { mapaDondeCae(it, catalogo) } != null

    /**
     * Si cazar [faltan] de [item] para [o] no conviene frente a comprarlo (v1.213): su mapa es el de una tienda o no es de caza (no está
     * en el catálogo), no hay mapa abierto donde cazarlo, ahí no lo suelta nadie, o en promedio pide [ABATES_PARA_COMPRAR] abates o
     * más. Sin el catálogo o sin la probabilidad del botín, con el mapa que trae la misión se caza (como antes).
     */
    private fun mejorComprar(o: Objetivo, item: Int, faltan: Int, catalogo: Catalogo?): Boolean {
        val suyo = mapaDe(o)
        if (esDeTienda(o)) return true
        catalogo ?: return suyo == null
        val propio = suyo?.let { catalogo.mapa(it) }
        if (suyo != null && propio == null) return true
        // Donde se cazaría: el suyo si abre para su nivel; si no (o sin mapa), el mejor abierto donde cae.
        val mapa = propio?.takeIf { nivelPersonaje <= 0 || it.nivelQueAbre <= nivelPersonaje } ?: mapaDondeCae(item, catalogo) ?: return true
        if (mapa.monstruos.none { item in it.drops }) return true
        val n = abates(mapa, item, faltan) ?: return false
        return n >= ABATES_PARA_COMPRAR
    }

    /** Abates que en promedio pide juntar [faltan] de [item] en [mapa], con el que mejor lo suelta; null si no se sabe la probabilidad. */
    private fun abates(mapa: MapaDelCatalogo, item: Int, faltan: Int): Double? {
        val p = probabilidadDeDrop ?: return null
        val mejor = mapa.monstruos.filter { item in it.drops }.maxOfOrNull { p(it.id, item) } ?: return null
        return if (mejor <= 0.0) null else faltan / mejor
    }

    /**
     * Sacar del armazém lo que pide [m], si lo tienes guardado ([enArmazem]) y cazarlo no conviene ([mejorComprar]: no cae en un mapa
     * abierto, su mapa es una ciudad, o pide 30 abates o más): todo lo de la misión en una visita. Lo que ya se intentó sacar sin éxito
     * [RETIROS_FALLIDOS_MAX] veces se deja un rato (lo visto en el armazém puede ser viejo: lo sacaste tú).
     */
    private fun decidirRetiro(m: Mision, catalogo: Catalogo?, cumplido: (Objetivo) -> Boolean, ahora: Long): PasoPiloto? {
        val guardado = enArmazem ?: return null
        val retiros = m.objetivos.mapNotNull { o ->
            val item = o.itemId ?: return@mapNotNull null
            val total = o.total?.takeIf { it > 0 } ?: return@mapNotNull null
            if (cumplido(o)) return@mapNotNull null
            val hay = guardado(item).takeIf { it > 0 } ?: return@mapNotNull null
            val tengo = enMochila?.invoke(item) ?: 0
            val faltan = (total - maxOf(o.actual ?: 0L, tengo.toLong())).coerceIn(0L, 30_000L).toInt()
            if (faltan <= 0) return@mapNotNull null
            val enCurso = retiroEnCurso(m.id, item, tengo, ahora)
            if (!enCurso && (retiroBloqueado(m.id, item, ahora) || !mejorComprar(o, item, faltan, catalogo))) return@mapNotNull null
            RetiroDeMision(item, minOf(faltan, hay), tengo, o)
        }
        return if (retiros.isEmpty()) null else PasoPiloto.Retirar(m.id, retiros)
    }

    /**
     * Comprar lo que pide [m] y no conviene cazar ([mejorComprar]), si una tienda conocida lo vende: todo lo de la misma tienda en un
     * viaje, hasta donde alcance [zenyLibre]. Si no alcanza ni para uno: lo que se puede cazar, se caza (null); si no, se espera
     * juntando zeny. Lo que ya se intentó comprar sin éxito [COMPRAS_FALLIDAS_MAX] veces se deja un rato.
     */
    private fun decidirCompra(m: Mision, catalogo: Catalogo?, cumplido: (Objetivo) -> Boolean, ahora: Long,
                              mochila: ((Int) -> Int)?, libre: Long?): PasoPiloto? {
        if (tiendas.isEmpty()) return null
        class Opcion(val compra: CompraDeMision, val tienda: Tienda)
        val opciones = m.objetivos.mapNotNull { o ->
            val item = o.itemId ?: return@mapNotNull null
            val total = o.total?.takeIf { it > 0 } ?: return@mapNotNull null
            if (cumplido(o)) return@mapNotNull null
            val (tienda, precio) = tiendaPara(tiendas, item) ?: return@mapNotNull null
            val tengo = mochila?.invoke(item) ?: 0
            val faltan = (total - maxOf(o.actual ?: 0L, tengo.toLong())).coerceIn(0L, 30_000L).toInt()
            if (faltan <= 0) return@mapNotNull null
            // Primero cómo salió la compra pedida (si no sumó, cuenta como fallida); después, si ya se intentó demasiado.
            val enCurso = compraEnCurso(m.id, item, tengo, ahora)
            if (!enCurso && (compraBloqueada(m.id, item, ahora) || !mejorComprar(o, item, faltan, catalogo))) return@mapNotNull null
            Opcion(CompraDeMision(item, faltan, tengo, precio, o), tienda)
        }
        if (opciones.isEmpty()) return null
        for ((tienda, deEsta) in opciones.groupBy { it.tienda.id }.values.map { it.first().tienda to it }) {
            var queda = libre ?: break
            val compras = ArrayList<CompraDeMision>()
            for (op in deEsta) {
                val c = op.compra
                val n = minOf(c.cantidad.toLong(), queda / c.precio).toInt()
                if (n <= 0) continue
                compras += c.copy(cantidad = n); queda -= n.toLong() * c.precio
            }
            if (compras.isNotEmpty()) return PasoPiloto.Comprar(m.id, tienda, compras)
        }
        // No alcanza para nada: lo que no se puede cazar espera al zeny (el bot sigue cazando y vendiendo mientras tanto).
        val sinCaza = opciones.firstOrNull { !cazable(it.compra.objetivo, catalogo) } ?: return null
        val c = sinCaza.compra
        return PasoPiloto.Esperar("«${m.nombre}»: ${c.objetivo.texto} — se compra en ${sinCaza.tienda.nombre} (${"%,d".format(c.precio)} z c/u, faltan ${c.cantidad}); " +
            (if (delGrupo(m)) libre?.let { "junto zeny: tiene ${"%,d".format(maxOf(0L, it))} z libres sobre su reserva." } ?: "todavía no sé cuánto zeny tiene."
            else libre?.let { "junto zeny: tienes ${"%,d".format(maxOf(0L, it))} z libres sobre tu reserva." } ?: "todavía no sé cuánto zeny tienes."))
    }

    /**
     * [o] del curso o de la prueba de un acompañante no se puede cazar con todo el grupo ni comprar: por qué (v1.216; antes siempre
     * «no encuentro un mapa… que abra para todo el grupo», también para un objeto que vende una tienda).
     */
    private fun sinCaminoDelGrupo(m: Mision, o: Objetivo, catalogo: Catalogo?, bolsa: Bolsa?, ahora: Long): PasoPiloto {
        val item = o.itemId ?: return PasoPiloto.Esperar("«${m.nombre}»: no encuentro un mapa con «${o.texto}» que abra para todo el grupo.")
        tiendaPara(tiendas, item)?.let { (t, _) ->
            return PasoPiloto.Esperar(when {
                // Su prueba la compra él con su propio piloto (la de la principal no sale a comprar por él).
                m.tipo == "prueba-grupo" -> "«${m.nombre}»: «${o.texto}» se compra en ${t.nombre}; lo compra él con su prueba."
                // Su Historia y sus misiones (v1.264), con su piloto de misiones.
                m.tipo != "eden-grupo" -> "«${m.nombre}»: «${o.texto}» se compra en ${t.nombre}; lo compra él con su piloto de misiones."
                bolsa == null -> "«${m.nombre}»: «${o.texto}» se compra en ${t.nombre}; espero a saber qué lleva y cuánto zeny tiene."
                compraBloqueada(m.id, item, ahora) -> "«${m.nombre}»: no pude comprar «${o.texto}» en ${t.nombre}; lo vuelvo a intentar en unos minutos."
                else -> "«${m.nombre}»: «${o.texto}» se compra en ${t.nombre}; todavía no alcanza su zeny."
            })
        }
        val abre = catalogo?.mapas?.filter { mp -> mp.monstruos.any { item in it.drops } && mp.nivelQueAbre > 0 }?.minOfOrNull { it.nivelQueAbre }
        if (abre != null && nivelPersonaje in 1 until abre)
            return PasoPiloto.Esperar("«${m.nombre}»: «${o.texto}» solo cae en mapas que abren desde el nivel $abre para todo el grupo; sigo cuando lleguen.")
        return PasoPiloto.Npc(m.id, "Falta «${o.texto}» en «${m.nombre}»: no lo vende ninguna tienda de NPC ni cae de los monstruos de los mapas " +
            "de caza (puede salir de cajas, de la Cocina o del mercado). Ponlo en su mochila y el piloto sigue solo.")
    }

    /**
     * [o] no se puede cazar ni comprar: por qué, en palabras. Si es esperar algo que llega solo (nivel para el mapa, zeny, otro intento de
     * compra), espera; si no, sí hay que hacerlo dentro del juego.
     */
    private fun sinCamino(m: Mision, o: Objetivo, catalogo: Catalogo?, cuentaLaMochila: Boolean, ahora: Long): PasoPiloto {
        val item = o.itemId
        if (item != null) {
            if (cuentaLaMochila) tiendaPara(tiendas, item)?.let { (t, _) ->
                if (compraBloqueada(m.id, item, ahora))
                    return PasoPiloto.Esperar("«${m.nombre}»: no pude comprar «${o.texto}» en ${t.nombre}; lo vuelvo a intentar en unos minutos.")
            }
            val abre = catalogo?.mapas?.filter { mp -> mp.monstruos.any { item in it.drops } && mp.nivelQueAbre > 0 }?.minOfOrNull { it.nivelQueAbre }
            if (abre != null && nivelPersonaje in 1 until abre)
                return PasoPiloto.Esperar("«${m.nombre}»: «${o.texto}» solo cae en mapas que abren desde el nivel $abre; sigo cuando llegues.")
            if (cuentaLaMochila && (enArmazem?.invoke(item) ?: 0) > 0 && retiroBloqueado(m.id, item, ahora))
                return PasoPiloto.Esperar("«${m.nombre}»: no pude sacar «${o.texto}» del almacén; lo vuelvo a intentar en unos minutos.")
            return PasoPiloto.Npc(m.id, "Falta «${o.texto}» en «${m.nombre}»: no lo vende ninguna tienda de NPC, no cae de los monstruos de los mapas " +
                "de caza y no lo vi en tu almacén (puede salir de cajas, de la Cocina o del mercado). Ponlo en la mochila y el piloto entrega la misión solo.")
        }
        o.monstruo?.let { mob ->
            val abre = catalogo?.mapas?.filter { mp -> mp.monstruos.any { it.id == mob } && mp.nivelQueAbre > 0 }?.minOfOrNull { it.nivelQueAbre }
            if (abre != null && nivelPersonaje in 1 until abre)
                return PasoPiloto.Esperar("«${m.nombre}»: «${o.texto}» vive en mapas que abren desde el nivel $abre; sigo cuando llegues.")
        }
        // «Chegue ao nível 20» (un paso de las Crónicas): se cumple cazando; no es «hazlo dentro del juego» (v1.214).
        if (o.monstruo == null && esDeNivel(o.texto))
            return PasoPiloto.Esperar("«${m.nombre}»: «${o.texto}»" + (if (o.progreso().isNotEmpty()) " (${o.progreso()})" else "") + " se cumple subiendo de nivel; el bot sigue cazando.")
        return PasoPiloto.Npc(m.id, "Falta «${o.texto}» en «${m.nombre}»: no es cazar, juntar ni comprar; hazlo dentro del juego y el piloto sigue con lo demás de la misión.")
    }
}
