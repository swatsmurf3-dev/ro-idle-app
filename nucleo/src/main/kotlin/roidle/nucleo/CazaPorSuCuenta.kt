package roidle.nucleo

/**
 * Lo que caza quien juega por su cuenta (v1.274): las piezas de su build, las cartas (primero las de su build, después las del Álbum de su cuenta) y
 * las misiones de matar de su Pase de Batalla. Hasta la v1.273 eso lo hacía solo la principal con los que iban con ella ([PilotoDelPase], [PilotoDeCartas],
 * [PlanDeFarmeo]): un acompañante por su cuenta (o todos, con «Cada uno por su cuenta») nunca hacía su pase ni buscaba sus cartas ni sus
 * piezas, aunque los interruptores estuvieran encendidos (Angel, 18-dic: «hay muchas opciones para el grupo y ahora ya no solo es grupo si
 * no también individual, revisa todo»).
 *
 * Como la principal, pero él solo y con sus números:
 * - el orden: primero sus piezas (sin límite de tiempo desde la v1.352: mientras haya dónde buscarlas), después su pase y al final, aparte de las
 *   misiones, su carta (v1.277; hasta la v1.276, antes que el pase): la de su build que ya puede llevar, las demás de su build y las del Álbum, y de
 *   cada una de esas etapas la que más le cae por hora (v1.384, [PilotoDeCartas.elegir]);
 * - el mapa: el de su nivel donde él solo mata más de ese monstruo sin riesgo, sin los que se dejaron, con los agresivos que vence
 *   protegidos ([Ignorados.proteger]);
 * - la carta se cambia solo por otra que rinda [CAMBIO_CARTA] veces más (las cartas caen sin memoria: insistir no acerca la siguiente);
 * - el pase se deja [HORAS_NO_COMPENSA] h si una hora cazándolo vale menos del [PASE_MINIMO] de una en su mejor mapa (la EXP y el zeny a
 *   lo que vale en su plan, [BonoDeExp.valorDelMapa]), y si en [MIN_SIN_AVANCE] min ahí no avanza ([Avance]).
 */
object CazaPorSuCuenta {
    /**
     * Lo que caza por su cuenta. [antesQueElRelleno]: si va antes que lo de relleno de su piloto de misiones (la Jornada, los contratos que se
     * repiten, [PilotoDeMisiones.cedeA]): sus piezas y su pase, sí; sus cartas, no (v1.277, Angel: «Las cartas deben ser
     * aparte, no en misiones»: van después de las misiones). Lo mismo para la principal con su grupo.
     */
    enum class Tipo(val etiqueta: String, val antesQueElRelleno: Boolean) { EQUIPO("Equipo", true), CARTAS("Cartas", false), PASE("Pase", true) }

    /**
     * Lo que caza: [mob] en [mapa] (con lo que ignora ahí) por [tipo]. [texto]: lo que dicen su ficha y el registro («Pase: caza Poring en
     * …»). [carta]: la que busca; [piezas]: cada cuánto le cae cada pieza; [rinde]: cartas o piezas por hora; [faltan]: lo que le faltaba del
     * pase al elegirlo. [recogen] (v1.371; [PlanDeFarmeo.Salida.recogen]): buscando piezas con la bolsa común de su grupo, quiénes dejan la
     * recogida encendida (vacío = todas).
     */
    data class Objetivo(
        val tipo: Tipo, val mob: Int, val mapa: PilotoDelPase.Mapa, val texto: String,
        val carta: Int? = null, val piezas: List<PlanDeFarmeo.Aporte> = emptyList(), val rinde: Double = 0.0, val faltan: Int = 0,
        val recogen: Set<String> = emptySet(),
    ) {
        /** El mismo objetivo (para no repetir el viaje ni el registro): el tipo, el monstruo y el mapa. */
        val clave: String get() = "${tipo.name}:$mob:${mapa.mapa}"
    }

    /** Un monstruo que se deja [horas] h, con [motivo] (sin mapa seguro para él, no compensa, no avanza). */
    data class Descarte(val mob: Int, val motivo: String, val horas: Double)

    /**
     * Lo elegido ([objetivo]; null = nada que cazar ahora, con [motivo]) y lo que se dejó al elegir ([descartes]). [saltadas]: las cartas para su
     * equipo que irían antes que la elegida y todavía no se pueden buscar (v1.384).
     */
    data class Eleccion(val objetivo: Objetivo?, val motivo: String = "", val descartes: List<Descarte> = emptyList(), val saltadas: List<PilotoDeCartas.Saltada> = emptyList())

    /**
     * Para buscar sus piezas ([PlanDeFarmeo], como un grupo de uno): él como [integrante] (su build, su mochila) y como [miembro] (lo que rinde
     * cazando). [sinMedir]: todavía no se le mide lo que vale cada bono ([EquipoDelGrupo.sinMedir]).
     */
    data class Equipo(val integrante: PlanDeFarmeo.Integrante, val miembro: CazaEnGrupo.Miembro, val sinMedir: Boolean = false)

    /** El pase se deja si una hora cazándolo vale menos que esto de una en su mejor mapa (como el de la principal, v1.192). */
    const val PASE_MINIMO = 0.4
    /** Una carta se cambia por otra solo si rinde esto más (como la de la principal, v1.179). */
    const val CAMBIO_CARTA = 1.5
    /** Cuánto se deja un monstruo del pase que no compensa. */
    const val HORAS_NO_COMPENSA = 1.0
    /** Cuánto se deja un monstruo sin mapa seguro para él, que no avanza o al que no llega (al subir de nivel se vuelve a probar). */
    const val HORAS_SIN_MAPA = 6.0
    /** Cazando lo de su pase en su mapa, sin que baje lo que falta en estos minutos, se deja (el servidor no lo cuenta, o casi no sale). */
    const val MIN_SIN_AVANCE = 20

    /**
     * Para buscar las piezas de un grupo (v1.294): cada una de sus cuentas como [integrantes] (su build, su mochila; con «Farmear el equipo»
     * apagado en su ficha, sin sus piezas: [PlanDeFarmeo.Integrante.buscaPiezas]), el grupo que caza ([miembros]) y la regla del botín de su
     * grupo ([botinComun]). [empezadas]: las que ya le cayeron a una y a otra que las buscaba no (v1.353, [PiezasEmpezadas]). [sinMedir]: a alguna
     * que busca las suyas todavía no se le mide lo que vale cada bono ([PesosDeRunas]; v1.358): que no salga ninguna no dice que no le falten.
     */
    data class EquipoDelGrupo(val integrantes: List<PlanDeFarmeo.Integrante>, val miembros: List<CazaEnGrupo.Miembro>, val botinComun: Boolean,
                              val empezadas: Set<PiezasEmpezadas.Una> = emptySet(), val sinMedir: Boolean = false)

    /**
     * Lo que caza ahora [quien] (nivel [nivel]) por su cuenta. [equipo]: «Farmear el equipo» encendido (null, apagado o sin sus datos);
     * [cartas]: las que le faltan con «Farmear cartas» encendido, a su equipo y al Álbum de su cuenta (null, apagado o sin saberlo todavía);
     * [pase]: su pase con el piloto del pase encendido (null, apagado o sin su estado). [actual]: lo que caza ahora (se sigue con la misma carta, el
     * mismo monstruo del pase o el mismo mapa del equipo mientras convenga). [descartados]: los monstruos dejados; [mapasDescartados]: donde
     * murió dos veces en una hora o no llegó. [simular]: lo que mata por hora y el riesgo cazando en un mapa con lo que ignora, él solo;
     * [proteger]: lo que de verdad ignora (sin los agresivos que vence); [valor]: lo que vale una hora cazando en un mapa con lo que ignora y
     * [valorMejor], una en su mejor mapa (sin los dos, el pase no se compara).
     */
    fun elegir(
        quien: String, nivel: Int, datos: DatosDelJuego, catalogo: Catalogo?,
        equipo: Equipo?, cartas: Set<Int>?, pase: EstadoDelPase?,
        actual: Objetivo? = null, descartados: Set<Int> = emptySet(), mapasDescartados: Set<String> = emptySet(),
        calibracion: Double = 1.0,
        proteger: ((mapa: String, ignorar: Set<Int>) -> Set<Int>)? = null,
        valor: ((mapa: String, ignorar: Set<Int>) -> Double?)? = null, valorMejor: Double? = null,
        /** De [cartas], las que cada uno quiere para su equipo (v1.384; [CartasDeBuild.paraSuEquipo]). */
        paraSuEquipo: (String) -> Map<Int, CartasDeBuild.Una> = { emptyMap() },
        /** Su EXP por hora en su mejor mapa (v1.357; [PlanDeFarmeo.expDelMejorMapa]): para saber si sus piezas valen lo que cuestan. */
        expMejor: Double? = null,
        simular: (mapa: String, ignorar: Set<Int>) -> Pair<Double, Riesgo>?,
    ): Eleccion = elegirPara(false, nivel, datos, catalogo,
        // Él solo, como un grupo de uno: lo que cae es suyo.
        equipo?.let { EquipoDelGrupo(listOf(it.integrante), listOf(it.miembro), botinComun = false, sinMedir = it.sinMedir) },
        cartas?.let { mapOf(quien to it) }, pase?.let { mapOf(quien to it) }, expRepartida = false,
        actual, descartados, mapasDescartados, calibracion, proteger, valor, valorMejor, paraSuEquipo, expMejor, simular)

    /**
     * Lo que caza el grupo que lleva una de tus cuentas aparte del grupo del autopiloto (v1.294; Angel: «Se supone que la app es para que todo
     * se automatice»): lo mismo que [elegir], pero de todas las de su grupo y con lo que rinde el grupo entero, como el grupo del autopiloto:
     * - las piezas de todas ([equipo]), donde el grupo junto más saca por hora, con la regla del botín de su grupo ([PlanDeFarmeo]);
     * - el pase ([pases]: quién → su pase): el monstruo que más de ellas necesitan ([PilotoDelPase.elegir]);
     * - las cartas ([cartas]: quién → las que le faltan; [paraSuEquipo]: las de su equipo): primero las de sus builds, y de cada etapa la que más
     *   cartas útiles le da por hora al grupo ([PilotoDeCartas.elegir]).
     * [nivelMin]: el de la de menos nivel (el mapa tiene que abrirle a todas); [expRepartida]: la regla de EXP de su grupo; [simular],
     * [proteger], [valor], [valorMejor] y [expMejor]: con el grupo entero. Hasta la v1.292, lo de un grupo así esperaba mientras iba con su líder.
     */
    fun elegirEnGrupo(
        nivelMin: Int, datos: DatosDelJuego, catalogo: Catalogo?,
        equipo: EquipoDelGrupo?, cartas: Map<String, Set<Int>>?, pases: Map<String, EstadoDelPase?>?, expRepartida: Boolean = true,
        actual: Objetivo? = null, descartados: Set<Int> = emptySet(), mapasDescartados: Set<String> = emptySet(),
        calibracion: Double = 1.0,
        proteger: ((mapa: String, ignorar: Set<Int>) -> Set<Int>)? = null,
        valor: ((mapa: String, ignorar: Set<Int>) -> Double?)? = null, valorMejor: Double? = null,
        paraSuEquipo: (String) -> Map<Int, CartasDeBuild.Una> = { emptyMap() }, expMejor: Double? = null,
        simular: (mapa: String, ignorar: Set<Int>) -> Pair<Double, Riesgo>?,
    ): Eleccion = elegirPara(true, nivelMin, datos, catalogo, equipo, cartas?.takeIf { it.isNotEmpty() }, pases?.takeIf { it.isNotEmpty() },
        expRepartida, actual, descartados, mapasDescartados, calibracion, proteger, valor, valorMejor, paraSuEquipo, expMejor, simular)

    /** [elegir] (una cuenta sola) y [elegirEnGrupo] ([enGrupo]): lo mismo, con los textos de cada uno. */
    private fun elegirPara(
        enGrupo: Boolean, nivel: Int, datos: DatosDelJuego, catalogo: Catalogo?,
        equipo: EquipoDelGrupo?, cartas: Map<String, Set<Int>>?, pases: Map<String, EstadoDelPase?>?, expRepartida: Boolean,
        actual: Objetivo?, descartados: Set<Int>, mapasDescartados: Set<String>, calibracion: Double,
        proteger: ((mapa: String, ignorar: Set<Int>) -> Set<Int>)?,
        valor: ((mapa: String, ignorar: Set<Int>) -> Double?)?, valorMejor: Double?, paraSuEquipo: (String) -> Map<Int, CartasDeBuild.Una>, expMejor: Double?,
        simular: (mapa: String, ignorar: Set<Int>) -> Pair<Double, Riesgo>?,
    ): Eleccion {
        val motivos = ArrayList<String>()
        val descartes = ArrayList<Descarte>()
        fun mob(id: Int) = datos.monstruos[id]?.nombre ?: "monstruo $id"
        fun mapa(m: String) = datos.mapas[m]?.nombre ?: m
        val sim: (String, Set<Int>) -> Pair<Double, Riesgo>? = { m, i -> if (m in mapasDescartados) null else simular(m, i) }
        val dondeLoCace = if (enGrupo) "ningún mapa abierto para el nivel $nivel donde su grupo lo cace sin riesgo" else "ningún mapa de su nivel donde lo cace solo sin riesgo"

        // 1. Las piezas (sola, como un grupo de uno: caza solo a los monstruos que las sueltan, y lo que cae es suyo; en grupo, el grupo junto
        // con la regla del botín de su grupo).
        if (equipo != null) {
            val e = PlanDeFarmeo.evaluar(equipo.integrantes, equipo.miembros, PlanDeFarmeo.Modo.GRUPO, botinComun = equipo.botinComun,
                nivelMin = nivel, datos = datos, catalogo = catalogo, expRepartida = expRepartida, calibracion = calibracion,
                actual = actual?.takeIf { it.tipo == Tipo.EQUIPO }?.mapa?.mapa, descartados = mapasDescartados, empezadas = equipo.empezadas,
                expMejor = expMejor)
            val s = e.salida
            if (s != null) {
                val piezas = s.aportes.sortedByDescending { it.porHora }
                val texto = "Equipo: busca " + piezas.joinToString(", ") {
                    it.pieza.nombre + (if (enGrupo) " para ${it.pieza.quien}" else "") + " (una cada ${PlanDeFarmeo.cada(it.porHora)})"
                } + " en ${mapa(s.mapa)}" + listOf(s.recogida(), s.terminar(), s.pago()).filter { it.isNotEmpty() }.joinToString("") { " · $it" }
                return Eleccion(Objetivo(Tipo.EQUIPO, s.objetivo, PilotoDelPase.Mapa(s.mapa, s.abatesHora, s.ignorar, s.riesgo), texto,
                    piezas = piezas, rinde = s.piezasHora, recogen = s.recogen), "", descartes)
            }
            // Sin piezas por farmear, corto (el texto del grupo habla de «nadie» y de la plaza); con piezas, cuánto le caería y dónde.
            motivos += "Equipo: " + if (e.listas.values.all { it.isEmpty() }) {
                if (equipo.sinMedir) PlanDeFarmeo.TODAVIA_MIDO.replaceFirstChar { it.lowercase() }
                else if (enGrupo) "a ninguna de su grupo le falta una pieza de su build que caiga de monstruos y rinda más que lo que lleva."
                else "no le falta ninguna pieza de su build que caiga de monstruos y rinda más que lo que lleva."
            } else PlanDeFarmeo.porQueNo(e, equipo.integrantes, datos)
        }

        // 2. El pase: el mismo monstruo mientras le falte a alguien; si no hay mapa seguro o no compensa, se deja y sigue con otro. Antes que las
        // cartas (v1.277, Angel: «Las cartas deben ser aparte, no en misiones»): hasta la v1.276 iban las cartas primero y, como casi siempre le
        // falta alguna, el pase no tenía turno.
        if (pases != null) {
            val fuera = HashSet(descartados)
            var obj = PilotoDelPase.elegir(pases, actual?.takeIf { it.tipo == Tipo.PASE }?.mob, fuera, datos)
            while (obj != null) {
                val id = obj.mobId
                val m = PilotoDelPase.mapaPara(id, nivel, datos, catalogo, proteger, simular = sim)
                val motivo = if (m == null) dondeLoCace else {
                    val v = valor?.invoke(m.mapa, m.ignorar.toSet())
                    if (v != null && valorMejor != null && valorMejor > 0 && v < valorMejor * PASE_MINIMO)
                        "cazarlo en ${mapa(m.mapa)} vale ${PlanDeFarmeo.miles(v)} por hora y su mejor mapa ${PlanDeFarmeo.miles(valorMejor)} " +
                            "(menos del ${(PASE_MINIMO * 100).toInt()} %)"
                    else null
                }
                if (m != null && motivo == null) {
                    // Sola, cuánto le falta; en grupo, a quién y cuánto.
                    val falta = obj.pendientes.joinToString(" · ") { (if (enGrupo) "${it.quien} " else "") + "${it.mision.progreso}/${it.mision.alvo}" }
                    return Eleccion(Objetivo(Tipo.PASE, id, m, "Pase: caza ${mob(id)} en ${mapa(m.mapa)} · $falta", rinde = m.abatesHora,
                        faltan = obj.faltan), "", descartes)
                }
                descartes += Descarte(id, "${mob(id)}: $motivo", if (m == null) HORAS_SIN_MAPA else HORAS_NO_COMPENSA)
                fuera += id
                obj = PilotoDelPase.elegir(pases, null, fuera, datos)
            }
            motivos += "Pase: " + when {
                descartes.isEmpty() && enGrupo -> "a ninguna de su grupo le quedan misiones de cazar que sumen XP."
                descartes.isEmpty() -> "no le quedan misiones de cazar que sumen XP."
                else -> (if (enGrupo) "no les quedan misiones de cazar que les convengan (" else "no le quedan misiones de cazar que le convengan (") +
                    descartes.joinToString("; ") { it.motivo } + ")."
            }
        }

        // 3. La carta, aparte, al final: primero las de sus builds (v1.384) y, de cada etapa, la que más cartas útiles da por hora (la de ahora
        // mientras le falte a alguien y otra no rinda 1,5 veces más).
        if (cartas != null) {
            val conFalta = cartas.filterValues { it.isNotEmpty() }
            if (conFalta.isEmpty()) motivos += if (enGrupo) "Cartas: a ninguna de su grupo le falta una carta común." else "Cartas: ya no le falta ninguna carta común."
            else {
                // La que cae le toca a una: de lo que mata el grupo, cuenta la parte de las que la necesitan (sola, todo).
                val e = PilotoDeCartas.elegir(cartas, paraSuEquipo, nivel, datos, catalogo, descartados, actual?.takeIf { it.tipo == Tipo.CARTAS }?.carta) {
                    PilotoDelPase.mapaPara(it, nivel, datos, catalogo, proteger, simular = sim)
                }
                val elegida = e.elegida
                if (elegida != null) {
                    val o = elegida.objetivo; val m = elegida.mapa
                    val r = PilotoDeCartas.rinde(o, m.abatesHora, cartas.size)
                    val uso = o.usos.values.firstOrNull()
                    // Sola, para qué es; en grupo, para quiénes.
                    val paraQue = if (enGrupo) "" else "; " + (if (uso == null) "es para su Álbum" else if (uso.etapa == CartasDeBuild.Etapa.YA) "es para ${CartasDeBuild.donde(uso, datos)}"
                        else CartasDeBuild.donde(uso, datos))
                    val texto = "Cartas: busca ${datos.objeto(o.carta)?.nombre ?: "la carta ${o.carta}"} de ${mob(o.mobId)} en ${mapa(m.mapa)}" +
                        " (una cada ${PlanDeFarmeo.cada(r)}$paraQue)" + (if (enGrupo) " · ${PilotoDeCartas.laNecesitan(o, datos)}" else "")
                    return Eleccion(Objetivo(Tipo.CARTAS, o.mobId, m, texto, carta = o.carta, rinde = r), "", descartes, e.saltadas)
                }
                motivos += if (enGrupo) "Cartas: ninguna de las que les faltan tiene un mapa abierto para el nivel $nivel donde su grupo la cace sin riesgo."
                    else "Cartas: ninguna de las que le faltan tiene un mapa de su nivel donde la cace solo sin riesgo."
            }
        }
        return Eleccion(null, motivos.joinToString(" "), descartes)
    }

    /** Lo que le falta del pase de [mob] (todas sus misiones de matar que suman XP); 0 si ya no le falta nada. */
    fun faltanDe(pase: EstadoDelPase?, mob: Int): Int =
        pase?.misiones.orEmpty().filter { it.pendiente && it.paga && it.mobId == mob }.sumOf { it.faltan }

    /**
     * Si [o] sigue teniendo sentido con lo que se sabe ahora: del pase, que le falte algo de ese monstruo; de las cartas, que le siga faltando
     * esa carta (y no la tenga en la mochila: [cartas]); el equipo, siempre (se vuelve a elegir cada 15 min y al caer una pieza: [PiezasBuscadas]). Null en lo que no se sabe = sigue.
     */
    fun sigue(o: Objetivo, pase: EstadoDelPase?, cartas: Set<Int>?): Boolean = when (o.tipo) {
        Tipo.PASE -> pase == null || faltanDe(pase, o.mob) > 0
        Tipo.CARTAS -> cartas == null || o.carta in cartas
        Tipo.EQUIPO -> true
    }

    /**
     * Lo de un grupo ([elegirEnGrupo], v1.294) sigue si a alguna de las que lo hacen todavía le sirve: del pase, a una le falta algo de ese
     * monstruo ([pases]: los de las que hacen el pase; null = no se sabe, sigue); de las cartas, a una le falta esa ([cartas], igual); el
     * equipo, siempre. Sin ninguna que lo haga, no sigue.
     */
    fun sigueEnGrupo(o: Objetivo, pases: Collection<EstadoDelPase?>, cartas: Collection<Set<Int>?>): Boolean = when (o.tipo) {
        Tipo.PASE -> pases.any { it == null || faltanDe(it, o.mob) > 0 }
        Tipo.CARTAS -> cartas.any { it == null || o.carta in it }
        Tipo.EQUIPO -> true
    }

    /**
     * Si cazando lo de su pase no baja lo que falta (como la principal, v1.192): cuenta el tiempo en el mapa del objetivo (un salto, como un
     * reinicio, no cuenta más de 2 min) y vuelve a empezar cada vez que cambia lo que falta (si baja avanzó; si sube, empezó otra misión).
     */
    class Avance {
        private var mob = -1
        private var faltan = -1
        private var sinAvanceMs = 0L
        private var ultimoTic = 0L

        /** True cuando lleva [MIN_SIN_AVANCE] min en el mapa de [mob] sin que cambie lo que falta ([faltan]). */
        fun tic(mob: Int, faltan: Int, enSuMapa: Boolean, ahora: Long): Boolean {
            if (mob != this.mob || faltan != this.faltan) { this.mob = mob; this.faltan = faltan; sinAvanceMs = 0L }
            if (enSuMapa && ultimoTic > 0L) sinAvanceMs += minOf(ahora - ultimoTic, 120_000L).coerceAtLeast(0L)
            ultimoTic = if (enSuMapa) ahora else 0L
            return sinAvanceMs > MIN_SIN_AVANCE * 60_000L
        }

        fun reiniciar() { mob = -1; faltan = -1; sinAvanceMs = 0L; ultimoTic = 0L }
    }
}
