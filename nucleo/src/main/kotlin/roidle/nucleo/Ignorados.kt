package roidle.nucleo

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

/**
 * Los agresivos que el bot ignora (v1.271). Angel: «Entiendo que ignore monstruos y se centre en el indicado o en lo que depende de misión
 * o drop, pero a veces por ignorar a muchos otros se juntan y termina muriendo el personaje».
 *
 * El bot del juego no ataca a una especie que le desmarcas («Desmarque um para o Bot ignorá-lo»), ni siquiera si te pega (no tiene con qué
 * contestar), y con una de esas en el área no usa la habilidad de área («Há um monstro que você mandou ignorar na área da habilidade, então o
 * Bot espera ele sair da área ou escolhe outro alvo»). Un agresivo ignorado te ataca igual («Agressivo (ataca você primeiro)»): nadie lo
 * mata y no se va, se van juntando y te pegan todo el rato, en la pelea y entre una y otra, hasta que las pociones no alcanzan.
 *
 * Cuando la app arma la lista de los que se ignoran para cazar a uno solo (la misión, el pase, la carta, el equipo, un objeto), [proteger]
 * mira cada agresivo de la lista con el personaje (o con todo el grupo, que copia la lista del líder):
 *  - si no hace daño aunque se junten [JUNTOS] (lo que quitan entre todos no pasa de lo que se recupera solo), se sigue ignorando;
 *  - si hace daño y lo vencen ([vencen]: el personaje o, en grupo, los que pegan juntos lo matan en menos de [PELEA_MAX_SEG] y el que
 *    recibe los golpes aguanta con las pociones del ayudante del juego), sale de la lista: el bot lo mata como a uno más (defenderse) y el
 *    objetivo sigue siendo el mismo;
 *  - si hace daño y nadie lo vence, se sigue ignorando (pelear sería peor) y cuenta en el riesgo del mapa ([pila], [MotorDeCaza]): así el
 *    pase, las cartas y el equipo eligen otro mapa si lo hay.
 * Los pasivos (no atacan si no los atacas), los que nunca atacan y los MVP (el bot no los ataca) quedan como estaban. Lo que ignoras tú a
 * mano en BOT tampoco se toca.
 *
 * Donde alguien ya murió ignorando agresivos ([murio]), durante [CAUTELA_MS] se cuentan [JUNTOS_CAUTELA] juntos en vez de [JUNTOS]: se
 * defiende también de los que pegan menos.
 */
object Ignorados {
    /** Los que se cuentan juntos encima: los del sello de peligro del juego («até 3 deles batendo juntos»). */
    const val JUNTOS = 3
    /** Los que se cuentan donde ya se murió ignorando agresivos ([murio]). */
    const val JUNTOS_CAUTELA = 8
    /** Lo que dura esa cautela (ms). */
    const val CAUTELA_MS = 6 * 3_600_000L
    /**
     * Lo que vale un juicio ([proteger], ms): los buffs que van y vienen (y el HP con ellos) no cambian a cada rato la lista ni, con ella, la
     * config del bot.
     */
    const val VIGENCIA_MS = 60 * 60_000L
    /**
     * Una pelea más larga que esto (s) casi no termina (casi no le haces daño): pelear no te lo quita de encima y se sigue ignorando. Más
     * corta, conviene pelear aunque tarde: ignorado te pega igual, y todo el rato.
     */
    const val PELEA_MAX_SEG = 600.0
    private const val GUARDADOS_MAX = 400

    /**
     * Lo que se decidió con una lista: [ignorar], la que va al bot (la de antes sin los que se defienden, en el mismo orden); [defender], los
     * agresivos que el bot mata aunque no sean el objetivo; [inofensivos], los agresivos que se siguen ignorando porque no hacen daño aunque
     * se junten; [peligrosos], los que hacen daño y nadie vence (siguen ignorados y cuentan en el riesgo); [cautela], si se contó con
     * [JUNTOS_CAUTELA].
     */
    data class Juicio(
        val ignorar: List<Int>,
        val defender: List<MonstruoInfo> = emptyList(),
        val inofensivos: List<MonstruoInfo> = emptyList(),
        val peligrosos: List<MonstruoInfo> = emptyList(),
        val cautela: Boolean = false,
        /**
         * Lo mismo con la munición que llevaría peleando también con los agresivos (v1.359), si con la mejor contra el que busca queda alguno
         * peligroso y con esta los vence a todos: por el Draco, con la Flecha de Fuego no puede con los Aqua Elemental de su mapa, y con la sagrada
         * sí. Al que busca le pega menos, así que quien elige el mapa compara las dos ([PilotoDelPase.mapaPara]). Null: no la hay.
         */
        val peleando: Juicio? = null,
    ) {
        /** Hay algo que contar: a quién mata además o de quién cuidarse. */
        val dice: Boolean get() = defender.isNotEmpty() || peligrosos.isNotEmpty()

        /** Para anotarlo una vez y no en cada vuelta: cambia solo si cambia lo decidido. */
        val firma: String get() = defender.map { it.id }.sorted().joinToString(",") + "|" + peligrosos.map { it.id }.sorted().joinToString(",") + "|" + cautela

        /**
         * Lo decidido en una frase (null si no hay nada que contar): «el bot también mata a Lobo y Esqueleto (son agresivos: te atacan aunque
         * no los busque, se te juntarían, y los vences); ojo con Orco Guerrero (te ataca y no lo vences: sigue ignorado)».
         */
        fun texto(): String? {
            if (!dice) return null
            val partes = ArrayList<String>()
            if (defender.isNotEmpty()) {
                val uno = defender.distinctBy { it.nombre }.size == 1
                partes += "el bot también mata a ${nombres(defender)} (" + (if (uno) "es agresivo: te ataca aunque no lo busque, se te juntarían, y lo vences"
                    else "son agresivos: te atacan aunque no los busque, se te juntarían, y los vences") +
                    (if (cautela) "; ya se murió aquí ignorándolos" else "") + ")"
            }
            if (peligrosos.isNotEmpty()) {
                val uno = peligrosos.distinctBy { it.nombre }.size == 1
                partes += "ojo con ${nombres(peligrosos)} (" + (if (uno) "te ataca y no lo vences: sigue ignorado" else "te atacan y no los vences: siguen ignorados") + ")"
            }
            return partes.joinToString("; ")
        }
    }

    /** «Lobo», «Lobo y Esqueleto», «Lobo, Esqueleto y Orco Guerrero». */
    fun nombres(l: List<MonstruoInfo>): String = enLista(l.map { it.nombre })

    /** Lo mismo con los nombres ya sacados. */
    fun enLista(nombres: List<String>): String {
        val n = nombres.distinct()
        return if (n.size <= 1) n.joinToString("") else n.dropLast(1).joinToString(", ") + " y " + n.last()
    }

    private fun base(mapa: String) = mapa.substringBefore('@').removeSuffix(".gat")

    /** Cuántos hay de cada monstruo en [mapa] (null si el mapa no está en los datos). */
    private fun cuantos(mapa: String, datos: DatosDelJuego): Map<Int, Int>? =
        datos.mapas[mapa]?.spawn?.groupBy({ it.first }, { it.second })?.mapValues { it.value.sum() }

    /**
     * Lo que se hace con cada uno de [ignorar] en [mapa] con [miembros] (el personaje, o todo el grupo: la lista del líder vale para todos), cada
     * uno con la munición que llevaría ahí ([CazaEnGrupo.Miembro.en], v1.357).
     * Sin nadie, sin las tablas de combate o sin nada que ignorar, la lista tal cual. Solo se miran los que viven en ese mapa (si el mapa no
     * está en los datos, todos los de la lista).
     * Si queda alguno peligroso, también lo que se haría con la munición para pelear con todos ([Juicio.peleando], v1.359).
     */
    fun juzgar(ignorar: Collection<Int>, mapa: String, miembros: List<CazaEnGrupo.Miembro>, datos: DatosDelJuego, cautela: Boolean = false): Juicio {
        val lista = ignorar.distinct()
        val t = datos.combate
        if (miembros.isEmpty() || lista.isEmpty() || t == null) return Juicio(lista, cautela = cautela)
        val m0 = base(mapa)
        val enMapa = cuantos(m0, datos)
        val j = juzgarCon(miembros.map { it.en(m0, datos, lista.toSet()) }, lista, m0, enMapa, t, datos, cautela)
        if (j.peligrosos.isEmpty()) return j
        val hacenDano = (j.defender + j.peligrosos).mapTo(HashSet()) { it.id }
        val conTodos = miembros.map { it.en(m0, datos, lista.toSet() - hacenDano) }
        val otro = juzgarCon(conTodos, lista, m0, enMapa, t, datos, cautela)
        val busca = enMapa.orEmpty().keys.filter { it !in lista }.mapNotNull { datos.monstruo(it, m0) }.filter { !it.jefe }
        return if (otro.peligrosos.isEmpty() && busca.all { vencen(conTodos, it, t, datos) }) j.copy(peleando = otro) else j
    }

    /** [juzgar] con la munición que ya llevan [quienes]. */
    private fun juzgarCon(quienes: List<CazaEnGrupo.Miembro>, lista: List<Int>, mapa: String, enMapa: Map<Int, Int>?, t: TablasDeCombate,
                          datos: DatosDelJuego, cautela: Boolean): Juicio {
        val juntos = if (cautela) JUNTOS_CAUTELA else JUNTOS
        val defender = ArrayList<MonstruoInfo>()
        val inofensivos = ArrayList<MonstruoInfo>()
        val peligrosos = ArrayList<MonstruoInfo>()
        for (id in lista) {
            if (enMapa != null && id !in enMapa) continue
            val m = datos.monstruo(id, mapa) ?: continue
            if (m.jefe || !m.agresivo || !m.ataca) continue
            // Cuántos de este se te pueden juntar: no más de los que hay.
            val n = min(juntos, enMapa?.get(id) ?: juntos)
            when {
                quienes.none { q -> haceDano(q.yo, m, n) } -> inofensivos += m
                vencen(quienes, m, t, datos) -> defender += m
                else -> peligrosos += m
            }
        }
        val fuera = defender.mapTo(HashSet()) { it.id }
        return Juicio(lista.filter { it !in fuera }, defender, inofensivos, peligrosos, cautela)
    }

    /**
     * El aviso al ignorar tú a [id] en BOT con [yo] en [mapa]: si es un agresivo que ataca (no un MVP) y los que se le juntan (hasta
     * [JUNTOS], no más de los que hay en el mapa) le quitan más de lo que recupera solo, «Ojo: Lobo es agresivo: ignorado, te ataca igual
     * y no se va; con 3 encima te quitan ~45 HP por segundo (recuperas ~3,0 solo).». Se ignora igual (lo decides tú). Null si no hay nada
     * que decir.
     */
    fun avisoAlIgnorar(id: Int, mapa: String?, yo: Luchador, datos: DatosDelJuego): String? {
        val m0 = mapa?.let { base(it) }?.takeIf { it.isNotBlank() }
        val m = datos.monstruo(id, m0) ?: return null
        if (m.jefe || !m.agresivo || !m.ataca) return null
        val n = min(JUNTOS, m0?.let { cuantos(it, datos) }?.get(id) ?: JUNTOS)
        if (n <= 0 || !haceDano(yo, m, n)) return null
        return ("Ojo: ${m.nombre} es agresivo: ignorado, te ataca igual y no se va; con $n encima te quitan ~%,.0f HP por segundo (recuperas " +
            "~%,.1f solo).").format(n * MotorDeCaza.dpsContra(yo, m), MotorDeCaza.regenNatural(yo) + yo.curaExtraSeg)
    }

    /** [n] de [m] encima le quitan a [yo] más de lo que recupera solo (y lo que le curan). */
    fun haceDano(yo: Luchador, m: MonstruoInfo, n: Int = JUNTOS): Boolean =
        n * MotorDeCaza.dpsContra(yo, m) > MotorDeCaza.regenNatural(yo) + yo.curaExtraSeg

    /**
     * Lo que tarda [q] solo en matar a [m] (s): con el golpe normal o, si tiene, con la habilidad más rápida que le alcanza el SP. Infinito
     * si no pega o no le hace daño.
     */
    fun segundosContra(q: CazaEnGrupo.Miembro, m: MonstruoInfo, t: TablasDeCombate): Double {
        if (!q.ataca) return Double.POSITIVE_INFINITY
        val p = MotorDeCaza.pelea(q.yo, m, t, 1.0, 100) { 0 }
        val conHabilidad = q.habilidades.mapNotNull { h ->
            EstrategiaDeHabilidades.pelea(q.yo, p, h, t).takeIf { (seg, sp) -> seg.isFinite() && sp.isFinite() && (q.spMax <= 0 || sp <= q.spMax) }?.first
        }.minOrNull()
        return min(p.segundos, conHabilidad ?: Double.POSITIVE_INFINITY).takeIf { it > 0 } ?: Double.POSITIVE_INFINITY
    }

    /**
     * [quienes] vencen a [m]: los que pegan, juntos (como en [CazaEnGrupo.rendimiento]: cada uno le quita su vida entre lo que tarda solo),
     * lo matan en menos de [PELEA_MAX_SEG], y el que recibe los golpes (el tanque o, sin tanque, el que pega con más vida) no cae con su
     * poción ([Aguante], como el ayudante del juego). Uno solo a distancia recibe desde que el monstruo llega.
     */
    fun vencen(quienes: List<CazaEnGrupo.Miembro>, m: MonstruoInfo, t: TablasDeCombate, datos: DatosDelJuego): Boolean {
        val pegan = quienes.filter { it.ataca }
        if (pegan.isEmpty()) return false
        val dps = pegan.sumOf { q -> segundosContra(q, m, t).let { s -> if (s.isFinite()) m.hp / s else 0.0 } }
        if (dps <= 0) return false
        val seg = m.hp / dps
        if (!seg.isFinite() || seg > PELEA_MAX_SEG) return false
        val tanque = quienes.firstOrNull { it.tanque } ?: pegan.maxBy { it.yo.hpMax }
        val yo = tanque.yo
        val expuesto = if (quienes.size == 1 && yo.aDistancia) max(0.0, seg - yo.intervaloSeg) else seg
        val pocion = tanque.pocion ?: Pociones.de(emptyList(), datos)
        return Aguante.pelea(yo.hpMax.toDouble(), MotorDeCaza.dpsContra(yo, m), expuesto, Aguante.golpeMax(yo, m), MotorDeCaza.regenSeg(yo, null),
            pocion.curaProm * yo.multPocion).nivel != Aguante.Nivel.CAE
    }

    /** [q] solo vence a [m] ([vencen] con él solo). */
    fun vence(q: CazaEnGrupo.Miembro, m: MonstruoInfo, t: TablasDeCombate, datos: DatosDelJuego): Boolean = vencen(listOf(q), m, t, datos)

    /** Lo ya juzgado ([proteger]): cuándo y qué. */
    private val juicios = ConcurrentHashMap<String, Pair<Long, Juicio>>()
    /** Dónde murió cada uno ignorando agresivos ([murio]): «nombre|mapa» y cuándo. */
    private val muertes = ConcurrentHashMap<String, Long>()

    private fun claveMuerte(quien: String, mapa: String) = quien.trim().lowercase() + "|" + base(mapa)

    /**
     * Como [juzgar], con lo ya juzgado en los últimos [VIGENCIA_MS] para los mismos (por nombre, nivel y clase), el mismo mapa, la misma
     * lista y la misma cautela ([enCautela] de alguno de [quienes]). [Juicio.ignorar] sale de la lista que llega (su orden).
     */
    fun proteger(ignorar: Collection<Int>, mapa: String, quienes: List<CazaEnGrupo.Miembro>, datos: DatosDelJuego,
                 ahora: Long = System.currentTimeMillis()): Juicio {
        val lista = ignorar.distinct()
        if (quienes.isEmpty() || lista.isEmpty()) return Juicio(lista)
        val m0 = base(mapa)
        val cautela = quienes.any { enCautela(it.nombre, m0, ahora) }
        // Por nombre, con su nivel y su clase (subir de nivel o cambiar de clase sí cuenta enseguida; los buffs no).
        val clave = quienes.map { "${it.nombre.trim().lowercase()}:${it.yo.nivel}:${it.yo.clase}" }.sorted().joinToString(",") + "|" + m0 + "|" +
            lista.sorted().joinToString(",") + "|" + cautela
        val visto = juicios[clave]?.takeIf { (en, _) -> ahora - en in 0L until VIGENCIA_MS }?.second
        val j = visto ?: juzgar(lista, m0, quienes, datos, cautela).also { nuevo ->
            if (juicios.size >= GUARDADOS_MAX) juicios.entries.removeIf { e -> ahora - e.value.first !in 0L until VIGENCIA_MS }
            if (juicios.size >= GUARDADOS_MAX) juicios.clear()
            juicios[clave] = ahora to nuevo
        }
        fun conSuLista(x: Juicio): Juicio {
            val fuera = x.defender.mapTo(HashSet()) { it.id }
            return x.copy(ignorar = lista.filter { it !in fuera })
        }
        return conSuLista(j).copy(peleando = j.peleando?.let { conSuLista(it) })
    }

    /**
     * [quien] murió en [mapa] con [ignorados] en su bot: si alguno es un agresivo que vive ahí, durante [CAUTELA_MS] ahí se cuenta con
     * [JUNTOS_CAUTELA] ([proteger]). true si quedó anotado.
     */
    fun murio(quien: String, mapa: String, ignorados: Collection<Int>, datos: DatosDelJuego, ahora: Long = System.currentTimeMillis()): Boolean {
        if (quien.isBlank() || ignorados.isEmpty()) return false
        val m0 = base(mapa)
        val enMapa = cuantos(m0, datos) ?: return false
        val agresivo = ignorados.any { id -> id in enMapa && datos.monstruo(id, m0)?.let { it.agresivo && it.ataca && !it.jefe } == true }
        if (!agresivo) return false
        muertes[claveMuerte(quien, m0)] = ahora
        return true
    }

    /** [quien] murió en [mapa] ignorando agresivos hace menos de [CAUTELA_MS]. */
    fun enCautela(quien: String, mapa: String, ahora: Long = System.currentTimeMillis()): Boolean =
        muertes[claveMuerte(quien, mapa)]?.let { ahora - it in 0L until CAUTELA_MS } == true

    /** Olvida lo juzgado y las muertes (las pruebas, o al cambiar de cuenta). */
    fun olvidar() { juicios.clear(); muertes.clear() }

    /**
     * Los agresivos ignorados que se te juntan (v1.271; [MotorDeCaza]): de los de [spawn] (cada monstruo con cuántos hay) que están en
     * [evitar], son agresivos, atacan y no son MVP, hasta [juntos], los que más le quitan a [yo] (de cada uno, no más de los que hay).
     */
    fun pila(spawn: List<Pair<MonstruoInfo, Int>>, evitar: Set<Int>, yo: Luchador, juntos: Int = JUNTOS): Pila {
        if (evitar.isEmpty()) return Pila.VACIA
        val candidatos = spawn.filter { (m, n) -> n > 0 && m.id in evitar && m.agresivo && m.ataca && !m.jefe }
            .map { (m, n) -> Triple(m, n, MotorDeCaza.dpsContra(yo, m)) }.sortedByDescending { it.third }
        if (candidatos.isEmpty()) return Pila.VACIA
        val lista = ArrayList<MonstruoInfo>()
        var dps = 0.0
        var golpe = 0.0
        var quien: MonstruoInfo? = null
        for ((m, n, d) in candidatos) {
            if (lista.size >= juntos) break
            repeat(min(n, juntos - lista.size)) { lista += m; dps += d }
            val g = Aguante.golpeMax(yo, m)
            if (g > golpe) { golpe = g; quien = m }
        }
        return Pila(lista, dps, golpe, quien)
    }

    /**
     * Los ignorados que se te juntan ([pila]): [monstruos] (uno por cada uno encima), lo que te quitan por segundo entre todos ([dps]) y el
     * golpe más fuerte de uno de ellos ([golpe], de [quienPegaMas]).
     */
    data class Pila(val monstruos: List<MonstruoInfo>, val dps: Double, val golpe: Double, val quienPegaMas: MonstruoInfo? = null) {
        val vacia: Boolean get() = monstruos.isEmpty()

        /** «3 Lobo», «2 Lobo y 1 Esqueleto». */
        fun texto(): String {
            val n = monstruos.groupingBy { it.nombre }.eachCount().entries.map { (nombre, c) -> "$c $nombre" }
            return if (n.size <= 1) n.joinToString("") else n.dropLast(1).joinToString(", ") + " y " + n.last()
        }

        companion object {
            val VACIA = Pila(emptyList(), 0.0, 0.0)
        }
    }
}
