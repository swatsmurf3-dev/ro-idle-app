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
    data class Esperar(val texto: String) : PasoPiloto()
    /** Se termina hablando con un NPC dentro del juego: la app no habla con NPCs. */
    data class Npc(val mision: String, val texto: String) : PasoPiloto()
    /** Paso de la historia que se resuelve con una acción del canal nuevo (aceitar, receber). */
    data class AccionHistoria(val acao: String, val id: String, val titulo: String) : PasoPiloto()
    data class PedirEscena(val cena: String) : PasoPiloto()
    /** Escena sin pregunta: solo diálogos; se da por vista. */
    data class CerrarEscena(val cena: String) : PasoPiloto()
    /** La escena pregunta algo: lo elige el jugador. */
    data class Elegir(val escena: Escena) : PasoPiloto()
    /** Para entregar hay que elegir el arma de la recompensa: la elige el jugador. */
    data class ElegirArma(val mision: String, val armas: List<Pair<Int, String>>) : PasoPiloto()
    object Listo : PasoPiloto()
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
         * Una misión de la cola que deja de venir en la lista (y que el piloto no mandó entregar) se espera esto antes de
         * quitarla: tras un viaje o una reconexión la lista llega por partes y una lista a medias vaciaba la cola.
         */
        const val FALTA_MAX = 60_000L
        /** Cazando en otro mapa porque el de la misión no abre para todos: si el objetivo no sube en esto, vuelve al de la misión. */
        const val SIN_AVANCE_EN_OTRO_MS = 10 * 60_000L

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
     * algo): el piloto no frena al pase, al autopiloto ni al equipo mientras tanto.
     */
    @Volatile var soloEspera = false
        private set

    /** Nivel del personaje (lo pone el servicio) para no mandar a juntar objetos a un mapa que todavía no abre. */
    @Volatile var nivelPersonaje = 0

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

    fun agregar(id: String) { if (id !in cola) cola += id }
    fun quitar(id: String) { cola -= id; tocadas -= id; esperaDesde -= id; rechazos -= id; faltaDesde -= id; entregando -= id }
    fun limpiar() {
        cola.clear(); tocadas.clear(); esperaDesde.clear(); rechazos.clear(); motivoRechazo.clear(); faltaDesde.clear(); entregando.clear()
        // Al vaciar la cola también se olvida qué mapa alternativo no sirvió: si no, esa misión no volvía a probar otro mapa nunca.
        alternativos.clear(); alternativoNoCuenta.clear(); soloEspera = false
    }
    /** Si lo último que dio [id] fue esperar (un NPC, que el servidor la marque lista, un rechazo…). */
    fun esperando(id: String): Boolean = esperaDesde.containsKey(id)

    /**
     * [id] vuelve al frente de la cola y se olvida lo que llevaba esperando: se le da otro turno ya. La marca de espera solo se borraba
     * cuando le tocaba por la cola, así que una prueba que había quedado atrás por esperar se quedaba detrás de todo aunque ya pudiera
     * avanzar.
     */
    fun alFrente(id: String) { if (cola.remove(id)) { cola.add(0, id); esperaDesde -= id } }
    private fun olvidar(id: String) { cola.remove(id); tocadas -= id; esperaDesde -= id; faltaDesde -= id; entregando -= id }
    val activo: Boolean get() = cola.isNotEmpty() && !pausado && !soloEspera
    val actual: String? get() = cola.firstOrNull()

    /** El servidor rechazó aceptar o entregar [id] (con [motivo]): tras [RECHAZOS_MAX], el piloto deja de insistir un rato. */
    fun rechazada(id: String, motivo: String, ahora: Long) {
        val (n, ultimo) = rechazos[id] ?: (0 to 0L)
        rechazos[id] = (if (ahora - ultimo > RECHAZOS_MS) 1 else n + 1) to ahora
        motivoRechazo[id] = motivo
    }

    private fun rechazadaHace(id: String, ahora: Long): Boolean =
        rechazos[id]?.let { (n, ultimo) -> n >= RECHAZOS_MAX && ahora - ultimo <= RECHAZOS_MS } == true

    private fun esEspera(p: PasoPiloto) = p is PasoPiloto.Esperar || p is PasoPiloto.Npc || p is PasoPiloto.Elegir || p is PasoPiloto.ElegirArma

    /**
     * Una misión de un acompañante que caza el grupo junto: su curso del Eden («eden-grupo») o su prueba de clase
     * («prueba-grupo»). Ya trae el mapa que abre para todos.
     */
    private fun delGrupo(m: Mision) = m.tipo == "eden-grupo" || m.tipo == "prueba-grupo"

    fun decidir(lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?, historia: Historia? = null, escena: Escena? = null,
                ahora: Long = System.currentTimeMillis()): PasoPiloto {
        if (pausado) return PasoPiloto.Esperar("En pausa.")
        var primeraEspera: PasoPiloto? = null
        var revisadas = 0
        while (revisadas < cola.size) {
            val id = cola.firstOrNull() ?: break
            val r = pasoDe(id, lista, catalogo, mapaActual, historia, escena, ahora) ?: continue
            if (!esEspera(r)) { esperaDesde -= id; soloEspera = false; return r }
            val desde = esperaDesde.getOrPut(id) { ahora }
            if (ahora - desde < ESPERA_MAX) { soloEspera = false; return r }
            // Lleva 2 min sin poder avanzar: la siguiente de la cola tiene su turno (esta vuelve al final).
            if (primeraEspera == null) primeraEspera = r
            if (cola.size > 1 && cola.remove(id)) cola.add(id)
            revisadas++
        }
        if (cola.isEmpty()) { soloEspera = false; esperaDesde.clear(); return PasoPiloto.Listo }
        soloEspera = true
        return primeraEspera ?: PasoPiloto.Esperar("Esperando.")
    }

    /** Lo que toca con [id], o null si ya no está (se quitó de la cola: terminada, desaparecida o sin más historia). */
    private fun pasoDe(id: String, lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?, historia: Historia?, escena: Escena?, ahora: Long): PasoPiloto? {
        if (id == HISTORIA) {
            val r = decidirHistoria(historia, escena, lista, catalogo, mapaActual, ahora)
            if (r == null) { cola.remove(id); esperaDesde -= id }
            return r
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
        return decidirUna(m, lista, catalogo, mapaActual, ahora)
    }

    /** El paso actual de la historia; null si ya no hay (se quita de la cola). */
    private fun decidirHistoria(h: Historia?, esc: Escena?, lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?, ahora: Long): PasoPiloto? {
        h ?: return PasoPiloto.Esperar("Esperando la historia del servidor…")
        val p = h.actual ?: return null
        p.recusa?.let { return PasoPiloto.Esperar("Historia: $it") }
        val cena = p.cenaId
        if (cena != null && (p.tipo == "cena" || p.acao == "ver-cena")) {
            if (esc != null && esc.id == cena) {
                return when {
                    esc.vista -> PasoPiloto.Esperar("Historia: escena vista, esperando el siguiente paso.")
                    esc.pideEleccion -> PasoPiloto.Elegir(esc)
                    else -> PasoPiloto.CerrarEscena(esc.id)
                }
            }
            return if (!p.cenaVista) PasoPiloto.PedirEscena(cena) else PasoPiloto.Esperar("Historia: «${p.titulo}».")
        }
        if (p.acao == "aceitar" || p.acao == "receber") {
            if (rechazadaHace(p.id, ahora)) return PasoPiloto.Esperar("Historia: el servidor no deja «${p.titulo}» (${motivoRechazo[p.id] ?: "sin motivo"}); lo vuelvo a intentar en unos minutos.")
            return PasoPiloto.AccionHistoria(p.acao, p.id, p.titulo)
        }
        lista.misiones.firstOrNull { it.id == p.id }?.let { return decidirUna(it, lista, catalogo, mapaActual, ahora) }
        if (p.mapa != null) {
            val obj = Objetivo(p.id, p.titulo, p.actual?.toLong(), p.total?.toLong(), p.mapa, p.mapaNombre, null)
            // A quién atacar no se sabe: no se toca lo que ignoras (null), salvo que el catálogo diga quién hay ahí. Si el
            // mapa solo tiene al de la misión (nada que ignorar), se ignora nada: con null seguía lo que tú ignorabas y, si
            // era ese monstruo, la historia no avanzaba.
            val (atacar, ignorar) = LectorDeMisiones.aQuienAtacar(obj, catalogo)
            return PasoPiloto.Cazar(HISTORIA, obj, p.mapa.substringBefore('@'), if (atacar.isEmpty() && ignorar.isEmpty()) null else ignorar.map { it.id }, null)
        }
        return PasoPiloto.Esperar("Historia: «${p.titulo}».")
    }

    private fun decidirUna(m: Mision, lista: ListaDeMisiones, catalogo: Catalogo?, mapaActual: String?, ahora: Long): PasoPiloto {
        if ((m.lista || !m.aceptada) && rechazadaHace(m.id, ahora))
            return PasoPiloto.Esperar("El servidor no deja ${if (m.lista) "entregar" else "aceptar"} «${m.nombre}» (${motivoRechazo[m.id] ?: "sin motivo"}); lo vuelvo a intentar en unos minutos.")
        if (m.lista) { entregando += m.id; return if (m.armas.size > 1) PasoPiloto.ElegirArma(m.id, m.armas) else PasoPiloto.Entregar(m.id) }
        if (!m.aceptada) {
            return when {
                m.estado == "bloqueada" -> PasoPiloto.Esperar("«${m.nombre}» está bloqueada todavía.")
                !m.ejecutable -> PasoPiloto.Npc(m.id, "«${m.nombre}» se hace hablando con un NPC dentro del juego" + (m.npc?.let { " ($it)" } ?: "") + ".")
                m.esperaSeg > 0 -> PasoPiloto.Esperar("«${m.nombre}» se puede repetir en ${m.esperaSeg / 60} min.")
                lista.sinVaga -> PasoPiloto.Esperar("Sin vaga para aceptar «${m.nombre}»: entrega o abandona otra.")
                m.sePuedeAceptar -> { tocadas += m.id; PasoPiloto.Aceptar(m.id) }
                else -> PasoPiloto.Esperar("«${m.nombre}» no se puede aceptar ahora (${m.estado}).")
            }
        }
        tocadas += m.id
        val obj = m.destino
        if (obj != null) {
            val mapa = obj.mapa!!.substringBefore('@')
            // Su mapa no abre para el de menor nivel del grupo: se caza en otro donde vive el mismo monstruo (o cae el objeto) que sí abre.
            mapaParaTodos(m.id, obj, mapa, catalogo, mapaActual, ahora)?.let { alt ->
                val ignorar = alt.monstruos.filter { mo -> if (obj.monstruo != null) mo.id != obj.monstruo else obj.itemId !in mo.drops }.map { it.id }
                return PasoPiloto.Cazar(m.id, obj.copy(mapa = alt.id, mapaNombre = alt.nombre), alt.id, ignorar, obj.itemId)
            }
            val (atacar, ignorar) = LectorDeMisiones.aQuienAtacar(obj, catalogo)
            // Sin el mapa en el catálogo no se sabe quién hay: null = no se toca lo que ignoras.
            return PasoPiloto.Cazar(m.id, obj, mapa, if (atacar.isEmpty() && ignorar.isEmpty()) null else ignorar.map { it.id }, obj.itemId)
        }
        // Un monstruo sin mapa (los cursos del Eden y las pruebas suelen traer solo `mob`): el mapa más tranquilo del catálogo
        // donde vive y que abre para su nivel. Antes eso salía como «hazlo dentro del juego» y el curso se quedaba esperando. Los
        // del grupo («eden-grupo») ya traen el mapa que abre para todos: no se cambia por uno que solo abre para la principal.
        if (!delGrupo(m)) m.objetivos.firstOrNull { !it.completo && it.monstruo != null && it.mapa.isNullOrBlank() }?.let { o ->
            val mob = o.monstruo!!
            val mapa = catalogo?.mapas?.filter { mp -> mp.monstruos.any { it.id == mob } && mp.nivelMedio > 0 && (nivelPersonaje <= 0 || mp.nivelQueAbre <= nivelPersonaje) }
                ?.minByOrNull { it.nivelMedio }
            if (mapa != null) {
                val ignorar = mapa.monstruos.filter { it.id != mob }.map { it.id }
                return PasoPiloto.Cazar(m.id, o.copy(mapa = mapa.id, mapaNombre = mapa.nombre), mapa.id, ignorar, null)
            }
        }
        // Un objeto que entregar sin mapa: el mapa más tranquilo del catálogo donde algún monstruo lo suelta (abierto
        // para su nivel y con nivel conocido: uno cerrado haría reintentar el viaje cada 90 s para siempre). v1.200: entre los que lo
        // dan al menos a la mitad de la mejor probabilidad ([mapaParaJuntar]).
        m.objetivos.firstOrNull { !it.completo && it.itemId != null }?.let { o ->
            val item = o.itemId!!
            val mapa = catalogo?.mapas?.filter { mp -> mp.monstruos.any { item in it.drops } && mp.nivelMedio > 0 && (nivelPersonaje <= 0 || mp.nivelQueAbre <= nivelPersonaje) }
                ?.let { mapaParaJuntar(it, item) }
            if (mapa != null) {
                val ignorar = mapa.monstruos.filter { item !in it.drops }.map { it.id }
                return PasoPiloto.Cazar(m.id, o.copy(mapa = mapa.id, mapaNombre = mapa.nombre), mapa.id, ignorar, item)
            }
        }
        val sinMapa = m.objetivos.firstOrNull { !it.completo }
        // El curso o la prueba de un acompañante sin un mapa que abra para todo el grupo: espera (no es «hazlo dentro del juego»).
        if (sinMapa != null && delGrupo(m))
            return PasoPiloto.Esperar("«${m.nombre}»: no encuentro un mapa con «${sinMapa.texto}» que abra para todo el grupo.")
        return if (sinMapa != null) PasoPiloto.Npc(m.id, "Falta «${sinMapa.texto}» en «${m.nombre}»: eso no es cazar; hazlo dentro del juego.")
        else PasoPiloto.Esperar("«${m.nombre}»: objetivos cumplidos, esperando que el servidor la marque lista.")
    }
}
