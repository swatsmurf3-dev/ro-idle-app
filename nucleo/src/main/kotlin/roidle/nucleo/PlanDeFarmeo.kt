package roidle.nucleo

/**
 * «Farmear el equipo» (v1.223, apagado de fábrica; FARMEO_DE_EQUIPO.md §5.2). Salidas, con un tope de minutos por día, a un mapa donde
 * caen las piezas de la build que le faltan a cada uno ([EquipoDeBuild.paraFarmear], v1.224: las que solo caen y la guía se pondría si
 * cayeran, también las alternativas para las cartas que ya tiene y las de la fase siguiente que ya se puede poner; antes solo las que la guía
 * marcaba «cae», que casi nunca salían). Las cartas no: caen 1 de cada 20.000 y se dejan al azar, a la Torre y al piloto del Álbum.
 *
 * Dos maneras, a elegir:
 * - [Modo.GRUPO]: van todos juntos («Seguir o líder») y cazan solo a los monstruos que sueltan esas piezas, como el farmeo de cartas.
 *   Siguen las curas y el tanque. El botín, con la regla que tengas: en bolsa común, cada pieza le toca a uno del grupo por turnos.
 * - [Modo.SOLO]: el que aguanta solo en ese mapa (riesgo hasta «con pociones») caza su zona con «Farmar por conta própria» y el botín es
 *   de quien lo recoge («Quem pega, fica»): lo que cae en su zona es suyo. El líder nunca se separa (lleva al grupo) y el Sacerdote (o el
 *   que solo apoya) siempre acompaña a alguien: sigue al líder; si el Sacerdote es el líder, se queda con él el tanque (o el de más HP).
 *   Donde nadie aguanta solo, la salida es en grupo.
 *
 * Los que farmean solo cazan su zona entera, con lo que ignoran siempre (no solo los monstruos de su pieza): el tamaño de la zona no se
 * sabe (NOVEDADES_WIKI §14) y con un filtro tan corto podían quedarse sin nada que matar o dejar sin respuesta a un agresivo.
 */
object PlanDeFarmeo {
    enum class Modo { GRUPO, SOLO }

    /**
     * Uno del grupo (el líder, la principal, primero). [apoyo]: solo apoya o es Sacerdote, nunca farmea solo; [evitar]: lo que ignora su
     * bot; [farmarPorConta]: el servidor le ofrece «Farmar por conta própria» ([EstadoBot.farmarPorConta]).
     */
    data class Integrante(
        val nombre: String, val yo: Luchador, val clase: String?, val build: Build?, val mochila: List<EnMochila>,
        val lider: Boolean = false, val apoyo: Boolean = false, val tanque: Boolean = false,
        val habilidades: List<HabilidadOfensiva> = emptyList(), val spMax: Int = 0, val pocion: Pocion? = null,
        val evitar: Set<Int> = emptySet(), val farmarPorConta: Boolean = false,
    )

    /** Una pieza de la build de [quien] que no tiene y cae de monstruos; [razon]: por qué la quiere ([EquipoDeBuild.Objetivo]). */
    data class Pieza(val quien: String, val itemId: Int, val nombre: String, val razon: String = "")

    /** Cuántas de [pieza] le llegan a su dueño por hora (ya contando la regla del botín). */
    data class Aporte(val pieza: Pieza, val porHora: Double)

    data class Salida(
        val mapa: String, val modo: Modo,
        /** Lo que ignora el grupo del líder: en grupo, todo menos los monstruos de las piezas; solo, lo de siempre del líder. */
        val ignorar: List<Int>,
        /** Los que cazan su zona con «Farmar por conta própria» ([Modo.SOLO]). */
        val farmean: Set<String>,
        /** Quién acompaña a quién: el Sacerdote al líder, o el que se queda con el Sacerdote cuando él es el líder. */
        val acompanan: Map<String, String>,
        val aportes: List<Aporte>,
        val abatesHora: Double,
        val riesgo: Riesgo,
        /** El monstruo que más piezas da (el que se muestra y el objetivo del grupo). */
        val objetivo: Int,
    ) {
        val piezasHora: Double get() = aportes.sumOf { it.porHora }

        fun texto(datos: DatosDelJuego): String {
            val como = if (modo == Modo.SOLO) "cada uno en su zona: ${farmean.joinToString(", ")}" +
                (if (acompanan.isNotEmpty()) " · " + acompanan.entries.joinToString(", ") { (a, b) -> "$a va con $b" } else "")
                else "en grupo"
            val porQuien = aportes.groupBy { it.pieza.quien }.entries.joinToString(" · ") { (q, l) ->
                "$q: " + l.sortedByDescending { it.porHora }.joinToString(", ") { "${it.pieza.nombre} (una cada ${cada(it.porHora)})" }
            }
            return "${datos.mapas[mapa]?.nombre ?: mapa} · $como · $porQuien"
        }
    }

    /** Menos que esto (piezas útiles por hora entre todos), no se sale: en una hora casi nunca caería nada. */
    const val MINIMO_PIEZAS_HORA = 0.2

    /** Se cambia de mapa a mitad de una salida solo si otro da esto más veces piezas (como el farmeo de cartas). */
    const val CAMBIO = 1.5

    /** Las clases del Sacerdote: siempre acompaña a alguien, aunque también ataque. */
    val SACERDOTES = setOf("Acolyte", "Priest", "High Priest")

    fun esSacerdote(clase: String?): Boolean = clase in SACERDOTES

    /** «Una cada 3,5 h» o «una cada 40 min». */
    fun cada(porHora: Double): String {
        if (porHora <= 0) return "—"
        val h = 1 / porHora
        return if (h >= 1) "%.1f h".format(h) else "%.0f min".format(h * 60)
    }

    /**
     * Las piezas de la build de [i] que no tiene, caen de monstruos y se pondría si cayeran ([EquipoDeBuild.paraFarmear]; el arma, si es de
     * los que no simulan su arma: [Integrante.apoyo] o una build de magia).
     */
    fun piezas(i: Integrante, datos: DatosDelJuego): List<Pieza> =
        EquipoDeBuild.paraFarmear(i.build, i.yo.nivel, i.clase, i.mochila, datos, i.apoyo)
            .filter { datos.objeto(it.itemId)?.tipo != "Carta" }
            .map { Pieza(i.nombre, it.itemId, EquipoDeBuild.nombreConRanuras(datos.objeto(it.itemId), it.itemId), it.razon) }
            .distinctBy { it.itemId }

    /**
     * Por qué no hay salida, para la pantalla (v1.224): a nadie le falta una pieza que caiga y rinda más que lo que tiene, o lo que falta no cae
     * donde el grupo aguanta (o cae menos de [MINIMO_PIEZAS_HORA] por hora).
     */
    fun sinSalida(integrantes: List<Integrante>, datos: DatosDelJuego): String {
        val listas = integrantes.associate { it.nombre to piezas(it, datos) }.filterValues { it.isNotEmpty() }
        if (listas.isEmpty()) return "Nadie tiene piezas de la build por farmear: lo que le falta a cada uno se compra en la plaza de Prontera, ya lo tiene " +
            "o no rinde más que lo que lleva (las alternativas con encaje cuentan cuando ya tiene la carta)."
        return "Por farmear: " + listas.entries.joinToString(" · ") { (q, l) -> "$q: " + l.joinToString(", ") { it.nombre } } +
            ". Pero ningún mapa donde caen deja al grupo a salvo (riesgo hasta «con pociones») o da al menos una pieza cada 5 h."
    }

    /** Lo que busca cada uno y por qué, para el registro (v1.224). */
    fun porQue(aportes: List<Aporte>): String = aportes.map { it.pieza }.distinctBy { it.quien to it.itemId }.groupBy { it.quien }.entries
        .joinToString(" · ") { (q, l) -> "$q: " + l.joinToString("; ") { p -> p.nombre + (if (p.razon.isNotBlank()) " (${p.razon})" else "") } }

    /** Los monstruos de [mapa] (la wiki y el catálogo del servidor). */
    fun monstruos(mapa: String, datos: DatosDelJuego, catalogo: Catalogo?): Set<Int> =
        (datos.mapas[mapa]?.spawn.orEmpty().map { it.first } + catalogo?.mapa(mapa)?.monstruos.orEmpty().map { it.id }).toSet()

    /** La chance por abate (en diezmilésimas, la de las cartas ya en 0,5) de que [mob] suelte [item]; 0 si no lo suelta. */
    fun chance(mob: Int, item: Int, datos: DatosDelJuego): Double {
        val m = datos.monstruos[mob] ?: return 0.0
        val c = m.drops.firstOrNull { it.first == item }?.second ?: return 0.0
        return datos.chancePorAbate(item, c, m.jefe)
    }

    /** Cuántas de [item] caen por hora con [abates] de cada monstruo (como [Rendimiento.objetoHora]). */
    fun porHora(item: Int, abates: Map<Int, Double>, datos: DatosDelJuego): Double =
        abates.entries.sumOf { (mob, n) -> n * chance(mob, item, datos) / 10000.0 } * MotorDeCaza.ELITE_PROMEDIO

    /**
     * La salida: de los mapas donde cae alguna pieza de la lista de alguien, abiertos para todos ([nivelMin]) y no [descartados], el que más
     * piezas útiles da por hora a los que las necesitan. Con [actual] se sigue en él mientras otro no dé [CAMBIO] veces más. Null si
     * ninguno llega a [MINIMO_PIEZAS_HORA]. [grupo]: el mismo grupo con que el autopiloto elige el mapa (el líder primero), con los
     * mismos nombres que [integrantes]; [botinComun]: la regla del botín que tienes elegida (vale para las salidas en grupo).
     */
    fun elegir(
        integrantes: List<Integrante>, grupo: List<CazaEnGrupo.Miembro>, modo: Modo, botinComun: Boolean,
        nivelMin: Int, datos: DatosDelJuego, catalogo: Catalogo?, expRepartida: Boolean, calibracion: Double = 1.0,
        actual: String? = null, descartados: Set<String> = emptySet(),
    ): Salida? {
        if (integrantes.isEmpty() || grupo.isEmpty()) return null
        val listas = integrantes.associate { it.nombre to piezas(it, datos) }
        val todas = listas.values.flatten()
        if (todas.isEmpty()) return null
        val mapas = todas.flatMap { p -> datos.objeto(p.itemId)?.dondeCae.orEmpty().filter { !it.legendario && it.por100 > 0 }.map { it.mapa } }
            .distinct().filter { m -> m !in descartados && datos.mapas[m]?.spawn?.isNotEmpty() == true && AccesoDelGrupo.entran(m, nivelMin, datos, catalogo) }
        val opciones = mapas.mapNotNull { m ->
            (if (modo == Modo.SOLO) enSuZona(m, integrantes, listas, grupo, datos, catalogo, expRepartida, calibracion) else null)
                ?: juntos(m, integrantes, listas, grupo, botinComun, datos, catalogo, expRepartida, calibracion)
        }
        val mejor = opciones.maxByOrNull { it.piezasHora } ?: return null
        val sigue = actual?.let { a -> opciones.firstOrNull { it.mapa == a } }
        val elegida = if (sigue != null && mejor.piezasHora < sigue.piezasHora * CAMBIO) sigue else mejor
        return elegida.takeIf { it.piezasHora >= MINIMO_PIEZAS_HORA }
    }

    /** Todos juntos en [mapa], cazando solo a los monstruos que sueltan alguna pieza de la lista. */
    fun juntos(
        mapa: String, integrantes: List<Integrante>, listas: Map<String, List<Pieza>>, grupo: List<CazaEnGrupo.Miembro>, botinComun: Boolean,
        datos: DatosDelJuego, catalogo: Catalogo?, expRepartida: Boolean, calibracion: Double,
    ): Salida? {
        val todas = listas.values.flatten()
        val enMapa = monstruos(mapa, datos, catalogo)
        val objetivos = enMapa.filter { mob -> todas.any { chance(mob, it.itemId, datos) > 0 } }.toSet()
        if (objetivos.isEmpty()) return null
        val ignorar = (enMapa - objetivos).sorted()
        val r = CazaEnGrupo.rendimiento(mapa, grupo, datos, catalogo, expRepartida, calibracion, ignorar.toSet()) ?: return null
        if (r.riesgo.orden > Riesgo.POCIONES.orden || r.abatesHora <= 0) return null
        // A quién le llega: en bolsa común, por turnos a cualquiera del grupo; para quien lo recoge, a uno de los que pegan (el que solo
        // apoya no mata y no se queda con nada).
        val atacan = grupo.filter { it.ataca }.map { it.nombre.lowercase() }.toSet()
        val aportes = todas.mapNotNull { p ->
            val parte = if (botinComun) 1.0 / integrantes.size else if (p.quien.lowercase() in atacan) 1.0 / atacan.size.coerceAtLeast(1) else 0.0
            Aporte(p, porHora(p.itemId, r.abatesPorMonstruo, datos) * parte).takeIf { it.porHora > 0 }
        }
        val objetivo = objetivos.maxByOrNull { mob -> todas.sumOf { (r.abatesPorMonstruo[mob] ?: 0.0) * chance(mob, it.itemId, datos) } } ?: objetivos.first()
        return Salida(mapa, Modo.GRUPO, ignorar, emptySet(), emptyMap(), aportes, r.abatesHora, r.riesgo, objetivo)
    }

    /**
     * Cada uno en su zona: farmea solo quien no es el líder ni el Sacerdote (ni el que se queda con el Sacerdote líder), tiene «Farmar» en
     * su bot, tiene alguna pieza en [mapa] y caza ahí solo sin más riesgo que «con pociones». Los demás siguen con el líder (todo el mapa,
     * lo que el líder ignora siempre), y ese grupo también tiene que aguantar. Null si nadie puede farmear solo ahí.
     */
    fun enSuZona(
        mapa: String, integrantes: List<Integrante>, listas: Map<String, List<Pieza>>, grupo: List<CazaEnGrupo.Miembro>,
        datos: DatosDelJuego, catalogo: Catalogo?, expRepartida: Boolean, calibracion: Double,
    ): Salida? {
        val lider = integrantes.firstOrNull { it.lider } ?: integrantes.first()
        val conElSacerdote = if (!lider.apoyo) null else integrantes.filter { it !== lider && !it.apoyo }
            .let { l -> l.firstOrNull { it.tanque } ?: l.maxByOrNull { it.yo.hpMax } }
        val enMapa = monstruos(mapa, datos, catalogo)
        val farmean = ArrayList<Integrante>()
        val aportes = ArrayList<Aporte>()
        var abates = 0.0
        var riesgo = Riesgo.SEGURO
        for (c in integrantes) {
            if (c === lider || c.apoyo || c === conElSacerdote || !c.farmarPorConta) continue
            val suyas = listas[c.nombre].orEmpty().filter { p -> enMapa.any { chance(it, p.itemId, datos) > 0 } }
            if (suyas.isEmpty()) continue
            val pocion = c.pocion ?: Pociones.de(emptyList(), datos)
            val r = MotorDeCaza.rendimiento(mapa, c.yo, datos, catalogo, c.evitar, pocion, calibracion, null, c.habilidades, c.spMax) ?: continue
            if (r.riesgo.orden > Riesgo.POCIONES.orden || r.abatesHora <= 0) continue
            val propios = suyas.mapNotNull { p ->
                val ph = MotorDeCaza.rendimiento(mapa, c.yo, datos, catalogo, c.evitar, pocion, calibracion, p.itemId, c.habilidades, c.spMax)?.objetoHora ?: 0.0
                Aporte(p, ph).takeIf { ph > 0 }
            }
            if (propios.isEmpty()) continue
            farmean += c; aportes += propios; abates += r.abatesHora
            if (r.riesgo.orden > riesgo.orden) riesgo = r.riesgo
        }
        if (farmean.isEmpty()) return null
        val nombres = farmean.map { it.nombre.lowercase() }.toSet()
        val quedan = grupo.filter { it.nombre.lowercase() !in nombres }
        val rq = CazaEnGrupo.rendimiento(mapa, quedan, datos, catalogo, expRepartida, calibracion, lider.evitar) ?: return null
        if (rq.riesgo.orden > Riesgo.POCIONES.orden || rq.abatesHora <= 0) return null
        if (rq.riesgo.orden > riesgo.orden) riesgo = rq.riesgo
        // Con el líder, para quien lo recoge: a uno de los que pegan.
        val atacan = quedan.filter { it.ataca }.map { it.nombre.lowercase() }.toSet()
        for (q in integrantes) if (q.nombre.lowercase() in atacan)
            listas[q.nombre].orEmpty().forEach { p ->
                val ph = porHora(p.itemId, rq.abatesPorMonstruo, datos) / atacan.size
                if (ph > 0) aportes += Aporte(p, ph)
            }
        val acompanan = if (conElSacerdote != null) mapOf(conElSacerdote.nombre to lider.nombre)
            else integrantes.filter { it.apoyo && it !== lider }.associate { it.nombre to lider.nombre }
        val spawn = datos.mapas[mapa]?.spawn.orEmpty().toMap()
        val objetivo = enMapa.maxByOrNull { mob -> aportes.sumOf { (spawn[mob] ?: 1) * chance(mob, it.pieza.itemId, datos) } } ?: enMapa.first()
        return Salida(mapa, Modo.SOLO, lider.evitar.sorted(), farmean.map { it.nombre }.toSet(), acompanan, aportes, abates + rq.abatesHora, riesgo, objetivo)
    }

    /**
     * Lo que va en «No grupo» del bot de [nombre]: «farmar» si farmea en [salida] y el líder ya llegó al mapa; si no, «seguir». El líder no
     * se toca (lleva al grupo).
     */
    fun modoDe(nombre: String, salida: Salida?, liderEnElMapa: Boolean): String =
        if (salida != null && salida.modo == Modo.SOLO && liderEnElMapa && salida.farmean.any { it.equals(nombre.trim(), ignoreCase = true) })
            EditarConfig.FARMAR else EditarConfig.SEGUIR

    /** Lo que queda hoy del tope ([topeMin] minutos por día); lo usado ([usadoMs]) cuenta solo si es de [hoy]. */
    fun quedaMs(topeMin: Int, hoy: String, diaUsado: String, usadoMs: Long): Long =
        (topeMin * 60_000L - (if (diaUsado == hoy) usadoMs else 0L)).coerceAtLeast(0L)
}
