package roidle.nucleo

/** Decisiones conservadoras: los datos de referencia identifican, no autorizan gastos. */
object DirectorDeEquipo {
    // Refino seguro y purificación automáticos. Protocolo comprobado contra el cliente 2.0.0-20261125 (Online.js): la forja
    // del NPC Refino (antes Hollgrehenn; plaza de Prontera 163,193) abre con 2720, se elige la pieza con 2721, el servidor manda la lista
    // (2722) y su ficha (4051: motivo «pode», tasa 10000 = 100 %), se refina con 2723 y el resultado llega en 392. La pieza
    // puesta no entra (motivo «esta-vestida»): se quita antes y se vuelve a poner. Hasta +10: fallar no rompe, puede bajar un nivel.
    const val forjaAutomaticaValidada = true
    /** [cambioDeBuild]: un arma de otro tipo, el que pide la build (por ejemplo, del revólver al rifle). */
    data class Plan(val personaje: String, val firma: String, val objeto: DatosDelJuego.Objeto,
        val indice: Int?, val tienda: Tienda?, val precio: Int, val mejora: Double,
        val reserva: Long, val retorno: Double?, val razon: String, val cambioDeBuild: Boolean = false,
        /** Del equipo de la build: otras piezas de la misma tienda en el mismo viaje, y la ranura exacta (accesorios). */
        val lote: List<Compra> = emptyList(), val ponerEn: Int = 0, val deLaBuild: Boolean = false,
        /** La firma sin el mapa: un plan de ponerse algo de la mochila sigue valiendo aunque cambie de mapa. */
        val firmaSinMapa: String = "",
        /** false: la primera pieza se compra para prepararla (refinarla en la mochila antes de ponérsela); no se pone al comprarla. */
        val ponerse: Boolean = true,
        /** El arma de la mochila que solo conviene en este mapa (v1.356; en los demás de su nivel rinde menos): fuera de él el plan no vale. "" = en todos. */
        val soloEn: String = "") {
        val total: Int get() = precio + lote.sumOf { it.precio }
    }
    /** Una pieza más de un viaje a la tienda: [ponerEn] 0 = su lugar de siempre. */
    data class Compra(val objeto: DatosDelJuego.Objeto, val precio: Int, val ponerEn: Int,
        /** false: se compra para refinarla en la mochila hasta superar a la puesta (v1.184); no se pone al salir de la tienda. */
        val ponerse: Boolean = true)
    data class Informe(val plan: Plan?, val notas: List<String>, val refinos: List<PlanDeRefino.Paso> = emptyList(), val purificacion: PlanDeRefino.Purificacion? = null,
        /** El equipo de la build, ranura por ranura (null si su build no lo trae). */
        val build: EquipoDeBuild.Revision? = null,
        /** El arma de la mochila que se refina ahí hasta ganarle a la puesta (v1.349; la forja la ve con [ArmaQueCae.vigente]). */
        val armaPorPreparar: ArmaQueCae.PorPreparar? = null)

    /**
     * Lo que hace el equipo de la build: primero ponerse lo que ya está en la mochila (gratis); si no, comprar en una tienda
     * de la plaza de Prontera lo que falta (las ranuras vacías primero y lo más barato antes), todo lo que quepa en un viaje
     * sin bajar de la reserva ni gastar más del 60 % del saldo.
     */
    /** La clave de una pieza para no repetir un intento: el objeto, y en accesorios y la mano izquierda también la ranura (dos iguales son dos piezas). */
    fun claveDeIntento(objeto: Int, ponerEn: Int): String = if (conSuLugar(ponerEn)) "$objeto:$ponerEn" else "$objeto"

    /** Si una pieza que va en [ponerEn] puede ser la segunda igual que se pone: los dos accesorios y las dos dagas (v1.385). */
    fun conSuLugar(ponerEn: Int): Boolean = ponerEn == RanuraDeBuild.ACCESORIO_1 || ponerEn == RanuraDeBuild.ACCESORIO_2 || ponerEn == DosArmas.IZQUIERDA

    /** El lugar que lleva la clave de quien se pone [e] en [donde], como lo da la línea de la guía ([EquipoDeBuild.Linea.ponerEn]): un escudo, 0. */
    fun lugarDeIntento(e: DatosDelJuego.Equipo?, donde: Int): Int = if (conSuLugar(donde) && !(donde == DosArmas.IZQUIERDA && e?.donde == donde)) donde else 0

    /** [intentadas]: piezas ([claveDeIntento]) ya intentadas en las últimas 24 h: se pasa a la siguiente (antes una que el
     * servidor no dejaba poner frenaba todo el equipo de ese personaje). */
    /**
     * [conMochila] false: solo compras. Lo de la mochila lo pone [DeLaMochila] en el momento, con sus propios reintentos; si el
     * plan del autopiloto era esa pieza y el servidor no la dejaba poner, el plan se quedaba en ella y ese personaje no compraba
     * nada ni cambiaba de arma (lo que esté en la mochila no pasa por [progresarEquipo] desde la v1.167).
     */
    fun planDeLaBuild(nombre: String, firma: String, r: EquipoDeBuild.Revision, zeny: Long, reserva: Long, datos: DatosDelJuego,
                      intentadas: Set<String> = emptySet(), conMochila: Boolean = true,
                      /**
                       * Lo que sube la EXP por hora cada pieza (v1.272; [PlanALargoPlazo.ganancias], medido con el motor en el mejor mapa
                       * seguro de su nivel): lo que más sube por zeny va primero, antes que llenar una ranura vacía o lo más barato.
                       */
                      ganancias: Map<Int, Double> = emptyMap()): Plan? {
        fun intentada(l: EquipoDeBuild.Linea) = claveDeIntento(l.objeto, l.ponerEn) in intentadas
        if (conMochila) r.lineas.firstOrNull { it.estado == EquipoDeBuild.Estado.EN_MOCHILA && it.indice != null && !intentada(it) }?.let { l ->
            val o = datos.objeto(l.objeto) ?: return@let
            return Plan(nombre, firma, o, l.indice, null, 0, 0.0, reserva, null,
                if (l.fueraDeBuild) "${o.nombre} (${l.ranura.nombre.lowercase()}) · rinde más que lo puesto (no es de la build ${r.build.nombre}) · la tienes en la mochila"
                else "${o.nombre} (${l.ranura.nombre.lowercase()}) · de la build ${r.build.nombre}, fase ${r.fase.nombre} · la tienes en la mochila",
                ponerEn = l.ponerEn, deLaBuild = true)
        }
        fun sePuede(l: EquipoDeBuild.Linea) = l.estado == EquipoDeBuild.Estado.COMPRAR && l.tienda != null && l.precio > 0 && !intentada(l)
        val deAhora = r.lineas.filter { sePuede(it) }
        // Lo de la fase siguiente, de antemano (v1.233): después de lo de la fase de ahora, con lo que sobre.
        val antes = r.adelanto.filter { sePuede(it) && it.objeto !in deAhora.map { a -> a.objeto } }
        val compras = deAhora + antes
        if (compras.isEmpty()) return null
        val tope = minOf(zeny * 6 / 10, zeny - reserva)
        // La tienda con más piezas de la build (casi siempre el Maestro de las Armaduras de la plaza); con algo de la fase de ahora, la suya.
        val tienda = deAhora.ifEmpty { antes }.groupBy { it.tienda!!.id }.maxByOrNull { it.value.size }!!.value.first().tienda!!
        val lote = ArrayList<EquipoDeBuild.Linea>()
        var total = 0L
        // Lo que más adelanta la ruta por zeny primero (v1.272; sin medir, 0): con poco zeny, lo que sube la EXP antes que lo que solo llena.
        fun porZeny(l: EquipoDeBuild.Linea) = (ganancias[l.objeto] ?: 0.0).takeIf { it >= PlanALargoPlazo.GANANCIA_MIN }?.let { it / l.precio } ?: 0.0
        for (l in compras.filter { it.tienda!!.id == tienda.id }.sortedWith(compareBy({ it in antes }, { -porZeny(it) }, { !it.vacia }, { it.precio }))) {
            // Dos iguales en ranuras distintas (dos Cinturones) van juntos; la misma pieza dos veces, no.
            if (lote.any { it.objeto == l.objeto && it.ponerEn == l.ponerEn } || total + l.precio > tope) continue
            lote += l; total += l.precio
        }
        if (lote.isEmpty()) return null
        val piezas = lote.mapNotNull { l -> datos.objeto(l.objeto)?.let { Compra(it, l.precio, l.ponerEn, l.refinarA == 0) } }
        if (piezas.size != lote.size) return null
        val primera = piezas.first()
        // Lo de fuera de la build (v1.230), dicho: «Zapatos de Fricco (12.000 z, fuera de la build: rinde más)».
        val fuera = lote.filter { it.fueraDeBuild }.map { it.objeto }.toSet()
        val deAntemano = lote.filter { it in antes }.map { it.objeto }.toSet()
        return Plan(nombre, firma, primera.objeto, null, tienda, primera.precio, 0.0, reserva, null,
            "build ${r.build.nombre}, fase ${r.fase.nombre}: " + piezas.joinToString(", ") { "${it.objeto.nombre} (${"%,d".format(it.precio)} z" +
                ((ganancias[it.objeto.id] ?: 0.0).takeIf { g -> g >= PlanALargoPlazo.GANANCIA_MIN }?.let { g -> ", +${"%.1f".format(g * 100)} % EXP/h" } ?: "") +
                (if (it.objeto.id in fuera) ", fuera de la build: rinde más" else "") +
                (if (it.objeto.id in deAntemano) ", de antemano para la fase siguiente" else "") + ")" } +
                " en ${tienda.nombre} · ${"%,d".format(total)} z en total, sin tocar la reserva",
            lote = piezas.drop(1), ponerEn = primera.ponerEn, deLaBuild = true, ponerse = primera.ponerse)
    }
    fun reservaReal(zeny: Long, minimo: Long): Long = maxOf(minimo.coerceAtLeast(0), zeny.coerceAtLeast(0) / 4)
    /** Consumibles esenciales pueden usar parte de la reserva de equipo, pero nunca todo el saldo. */
    fun reservaOperativa(zeny: Long): Long = zeny.coerceAtLeast(0) / 10
    fun firma(nombre: String, nivel: Int, clase: String?, build: Build?, mapa: String, mochila: List<EnMochila>): String =
        listOf(nombre, nivel, clase?.let { Trascendidas.base(it) }, build?.id, mapa, mochila.filter { it.equipado }.sortedBy { it.indice }
            .joinToString(";") { "${it.indice}:${it.itemId}:${it.puesto}:${it.refino}:${it.cartas.joinToString(",")}" }).joinToString("|")

    /**
     * La clase con la que se decide el equipo del número [job] del juego (v1.346): la que tiene de verdad, con las trascendidas por su
     * nombre («Sniper», no «Hunter»). Es la que hay que darle a [claseValida] y a todo lo que decide qué se pone, compra o farmea
     * ([EquipoDeBuild.revisar], [DeLaMochila.siguiente], [evaluar], [EquipoDelMapa.candidatas]…): con la clase base una trascendida
     * cuenta como normal, y lo que es solo para trascendidas no entra.
     */
    fun claseDe(job: Int?): String? = job?.let { Trascendidas.nombre(it) }

    /**
     * El trabajo y el género: [clase] (o su clase base, si es trascendida) está entre los trabajos de la pieza. La lista trae los
     * trabajos como el motor («Hunter», «BardDancer»); si trajera la clase tal cual («Sniper»), también vale. El género solo separa
     * los instrumentos (Bardo) de los látigos (Bailarina): el juego no tiene otra pieza con género.
     */
    private fun deSuTrabajo(e: DatosDelJuego.Equipo, clase: String): Boolean {
        if (e.clases.isEmpty()) return false
        val base = Trascendidas.base(clase)
        val equivalente = when (base) {
            "Bard", "Dancer" -> "BardDancer"
            "Supernovice" -> "SuperNovice"
            "Star_Gladiator" -> "StarGladiator"
            "Soul_Linker" -> "SoulLinker"
            else -> base
        }
        if (clase !in e.clases && base !in e.clases && equivalente !in e.clases) return false
        return e.genero.isEmpty() || (base == "Bard" && e.genero == "M") || (base == "Dancer" && e.genero == "F")
    }

    /**
     * ¿[clase] se la puede poner ahora, con [nivel]? Como lo decide el servidor: su trabajo, su nivel, el género y, desde la v1.346, si
     * la pieza es solo para las clases trascendidas (o solo para las normales). [clase] es la que tiene de verdad ([claseDe]); con el
     * nombre de la clase base cuenta como normal. Antes la app no sabía de esa marca y trataba a la trascendida como su clase base:
     * a un Cazador le ponía la Malla Mejorada del Francotirador y el servidor contestaba «no dejó ponerse».
     */
    fun claseValida(e: DatosDelJuego.Equipo, clase: String?, nivel: Int): Boolean {
        if (clase == null || e.nivelMinimo > nivel || !deSuTrabajo(e, clase)) return false
        return if (Trascendidas.es(clase)) !e.soloNormales else !e.soloTrascendidas
    }

    /**
     * ¿[clase] se la podrá poner alguna vez? (v1.346) Para guardar, vender y contar lo puesto, no para ponérsela: a cualquier nivel
     * (el nivel lo alcanza) y contando con que renace. Lo que es solo para trascendidas le sirve a la clase normal cuando renazca
     * (al renacer el equipo va a la mochila), salvo a las que no tienen trascendida; lo que fuera solo para normales no le sirve
     * a la que ya renació.
     */
    fun algunaVez(e: DatosDelJuego.Equipo, clase: String?): Boolean {
        if (clase == null || !deSuTrabajo(e, clase)) return false
        if (Trascendidas.es(clase)) return !e.soloNormales
        return !e.soloTrascendidas || Trascendidas.renace(clase)
    }

    /**
     * [b] sin las piezas que nadie de su camino podrá ponerse nunca (v1.346). Las guías que vinieron de la wiki traían el Manto para
     * el Hechicero, el Sabio, el Cazador, el Sacerdote y el Monje, la Celada con gemas para el Hechicero y el Sabio, el Yelmo para el
     * Herrero y el Alquimista, la Ropa de Ladrón para el Monje y el Taekwon, el Gladius para el Superprincipiante… (28 piezas en 19 guías). La
     * revisión del equipo ya las saltaba (el servidor no deja ponérselas), pero seguían en la guía: salían en su pantalla y entre lo que
     * falta, y no se vendían «porque la build las pide». Lo que es solo para trascendidas se queda si alguien de su camino renace (el
     * Ala de Ixion del Cazador: para cuando sea Francotirador). En el equipo completo, si la pieza de una ranura no le sirve a nadie,
     * pasa a ser su primera alternativa que sí; sin ninguna, la ranura queda libre para lo que rinda más.
     */
    fun sinLoAjeno(b: Build, objeto: (Int) -> DatosDelJuego.Objeto?): Build {
        fun cabe(id: Int): Boolean {
            val e = objeto(id)?.equipo ?: return true
            return e.clases.isEmpty() || b.camino.any { algunaVez(e, it) }
        }
        val equipo = b.equipo.mapNotNull { f ->
            if (f.objetos.all(::cabe)) f else f.objetos.filter(::cabe).takeIf { it.isNotEmpty() }?.let { f.copy(objetos = it) }
        }
        val completo = b.equipoCompleto.map { f ->
            if (f.piezas.all { p -> p.todas.all(::cabe) }) f
            else f.copy(piezas = f.piezas.mapNotNull { p ->
                val sirven = p.todas.filter(::cabe)
                if (sirven.isEmpty()) null else p.copy(item = sirven.first(), alternativas = sirven.drop(1))
            })
        }
        return if (equipo == b.equipo && completo == b.equipoCompleto) b else b.copy(equipo = equipo, equipoCompleto = completo)
    }

    /** Por qué [clase] no se la puede poner con [nivel], para decirlo; null si los datos dicen que sí puede (o no traen sus clases). */
    fun porQueNo(e: DatosDelJuego.Equipo, clase: String?, nivel: Int): String? = when {
        clase == null || e.clases.isEmpty() -> null
        !deSuTrabajo(e, clase) -> "no es para su clase"
        e.soloTrascendidas && !Trascendidas.es(clase) -> "es solo para clases trascendidas"
        e.soloNormales && Trascendidas.es(clase) -> "no es para clases trascendidas"
        e.nivelMinimo > nivel -> "pide nivel ${e.nivelMinimo}"
        else -> null
    }

    /**
     * Lo que se dice cuando el servidor no deja ponerse [itemId] (v1.346): con el nombre de la pieza (antes salía su número: «el objeto
     * 2390») y, si los datos del juego lo saben, el motivo. [porNivel]: el servidor contestó que es por el nivel (su respuesta 2).
     */
    fun avisoDeRechazo(itemId: Int?, datos: DatosDelJuego?, clase: String?, nivel: Int, porNivel: Boolean = false): String {
        val o = itemId?.let { datos?.objeto(it) }
        val nombre = o?.nombre?.takeIf { it.isNotBlank() } ?: itemId?.let { "el objeto $it" } ?: "ese objeto"
        val motivo = o?.equipo?.let { porQueNo(it, clase, nivel) } ?: "le falta nivel".takeIf { porNivel }
        return "El servidor no dejó ponerse $nombre" + (motivo?.let { " ($it)" } ?: "") + "."
    }
    private val ranuras = setOf(1,2,4,16,32,34,64,256,512)
    /**
     * Del Eden por su nombre («Espada III del Grupo Edén», «Eden Revlover I», «Guitarra I do Grupo Éden») o por ser Valhalla (las
     * de Iniciante e Intermedio: «Maza Valhalla de Iniciante» no dice «Eden»). Solo equipo (la Flor de Valhalla no cuenta).
     */
    fun esDelEden(o: DatosDelJuego.Objeto?): Boolean = o?.equipo != null &&
        sinAcentos(o.nombre + " " + o.nombrePt).lowercase().let { "eden" in it || "valhalla" in it }
    /**
     * Una copia del mismo objeto que puede rendir más que la puesta: con más refino o, con el mismo, con mejores runas (v1.185: la que
     * cayó con ATK +15 frente a la de tienda). Cuál rinde más lo decide después el cálculo (que cuenta el refino que se pierde).
     */
    fun copiaMejor(nueva: EnMochila?, puesta: EnMochila, magia: Boolean = false, distancia: Boolean = false): Boolean = nueva != null &&
        (nueva.refino > puesta.refino || (nueva.refino == puesta.refino && Runas.valor(nueva.runas, magia, distancia) > Runas.valor(puesta.runas, magia, distancia) + 0.01))

    /**
     * Una copia que rinde más para alguien: con el arma, con magia o a distancia (v1.189). Lo usa [reemplazoSeguro], que no sabe cómo
     * pega el personaje; cuál le conviene a él lo decide quien arma el plan, con su perfil. Antes solo contaban las runas del que pega
     * con el arma y la copia con ATK mágico +8 % de un mago no se ponía nunca.
     */
    fun copiaMejorParaAlguien(nueva: EnMochila, puesta: EnMochila): Boolean =
        copiaMejor(nueva, puesta) || copiaMejor(nueva, puesta, magia = true) || copiaMejor(nueva, puesta, distancia = true)

    /**
     * Lo que vale una copia de una pieza para quien la usa (v1.223): su refino (el ATK y, v1.337, el MATQ que da en un arma, la DEF en lo demás) y sus runas,
     * con los pesos de [perfil] (los medidos con el motor, [PesosDeRunas]). Con esto se elige qué copia probar; el motor decide después
     * si se la pone (con la pieza entera: base, refino y runas).
     */
    fun valorDeCopia(m: EnMochila, datos: DatosDelJuego, perfil: PerfilDeRunas): Double {
        val e = datos.objeto(m.itemId)?.equipo
        val refino = when {
            e == null || m.refino <= 0 -> 0.0
            e.donde and 2 != 0 -> m.refino * (Luchador.refinoArma(e.nivel) * perfil.peso("atk") + Luchador.matkPorRefino(e.armaTipo, e.nivel) * perfil.peso("matk"))
            else -> m.refino * 0.7 * perfil.peso("def")
        }
        return refino + Runas.valor(m.runas, perfil)
    }

    /**
     * [copiaMejor] con lo que vale cada runa para él (v1.223): una copia +0 con una Lendária de Recuperação de SP puede rendir más que la
     * puesta +4 sin runas, y lo prueba el motor. Sin pesos medidos, la regla de siempre (el refino primero; después las runas, con pesos fijos).
     */
    fun copiaMejor(nueva: EnMochila?, puesta: EnMochila, datos: DatosDelJuego, perfil: PerfilDeRunas): Boolean =
        if (perfil.pesos == null) copiaMejor(nueva, puesta, perfil.magia, perfil.distancia)
        else nueva != null && valorDeCopia(nueva, datos, perfil) > valorDeCopia(puesta, datos, perfil) + 0.01

    /**
     * [cambioDeBuild]: el arma nueva es del tipo que pide la build. Solo entonces se puede dejar un arma identificada por
     * referencia externa (como los revólveres del Edén): el cálculo usa su ATK de referencia y la vieja queda en la mochila.
     */
    fun reemplazoSeguro(o: DatosDelJuego.Objeto, mochila: List<EnMochila>, datos: DatosDelJuego, indiceNuevo: Int? = null, cambioDeBuild: Boolean = false,
                        /** Lo que vale cada runa para él (v1.223): con él, otra copia de la puesta se compara con [copiaMejor]. */
                        perfil: PerfilDeRunas? = null,
                        /**
                         * Si una pieza puesta ya no se cambia por sus cartas. Quien conoce la build pasa [Encaje.fija] (v1.382): el arma de paso con
                         * su carta se deja por una mejor. Sin eso, ninguna con cartas se cambia.
                         */
                        fija: (EnMochila) -> Boolean = { o -> o.cartas.any { it > 0 } }): Boolean {
        val e = o.equipo ?: return false
        // El equipo del Eden lo dan sus cursos: no se compra (solo se pone el de la mochila).
        if (indiceNuevo == null && esDelEden(o)) return false
        // Un arma de referencia (no está en la wiki del servidor) no se compra a ciegas; la que ya está en la mochila (la del Eden
        // que dio un curso) sí se puede poner, si el cálculo dice que rinde más.
        if (e.donde !in ranuras || (datos.armaEsReferencia(o.id) && indiceNuevo == null)) return false
        val puestos = mochila.filter { it.equipado }
        val sale = Proyeccion.quita(puestos,e.donde)
        val nueva = indiceNuevo?.let { i -> mochila.firstOrNull { it.indice == i && it.itemId == o.id && !it.equipado && it.cantidad > 0 && it.cartas.none { c -> c > 0 } } }
        if (indiceNuevo != null && nueva == null) return false
        // Una pieza refinada sí se puede reemplazar por otra mejor: la proyección ya descuenta el refino que se pierde y la
        // vieja se guarda (nunca se vende, por refinada). Antes no se reemplazaba nunca: un Branch +4 frenaba un Ciclón que
        // rinde +22 % EXP/h. La que se queda por sus cartas, no ([fija]); y una copia igual solo si tiene más refino.
        // El arma del tipo que pide la build puede pasar de dos manos a una (arco → instrumento) o al revés: lo que sale (el
        // arma, o el escudo si la nueva es de dos manos) queda en la mochila. Antes se exigía la misma ranura exacta y el
        // bardo nunca dejaba el arco: sin instrumento no sale ninguna canción.
        val cambioDeManos = cambioDeBuild && e.donde and 2 != 0
        // Un arma de referencia puesta solo se deja por el tipo que pide la build; la del Eden (de inicio), también por otra de su
        // mismo tipo que rinda más (la del curso siguiente o una de la tienda).
        // Solo por una de la mochila (la del curso siguiente): el ATK de referencia de algunas del Eden no es fiable (el Revlover I
        // figura con 4) y cualquiera de la tienda parecía mejor.
        fun eden(o: EnMochila) = indiceNuevo != null && datos.objeto(o.itemId).let { v -> esDelEden(v) && v?.equipo?.armaTipo == e.armaTipo }
        fun mejor(n: EnMochila, puesta: EnMochila) = if (perfil != null) copiaMejor(n, puesta, datos, perfil) else copiaMejorParaAlguien(n, puesta)
        if (sale.any { (nueva != null && nueva.itemId == it.itemId && !mejor(nueva, it)) || fija(it) || datos.objeto(it.itemId)?.equipo == null ||
                    (datos.armaEsReferencia(it.itemId) && !cambioDeManos && !eden(it)) || (it.puesto.toInt() != e.donde && !(cambioDeManos && it.puesto and 34L != 0L)) }) return false
        if (e.donde == 32 && puestos.any { it.puesto and 34L == 34L }) return false
        if (!cambioDeManos && e.donde and 2 != 0 && puestos.any { it.puesto and 2L != 0L && it.puesto.toInt() != e.donde }) return false
        return true
    }
    /**
     * Los tipos de arma hacia los que va la build ahora: los que fija su papel ([LecturaCombate.armasPreferidas]: pistolero,
     * bardo, odalisca) o, si no, los de todas las armas que acepta la fase que le toca (antes nada: un espadachín de build de dos
     * manos nunca pasaba a la espada de dos manos, ni un monje al puño). Solo los que su clase ya puede usar, con su género: un
     * Arquero de build de bardo sigue mejorando su arco hasta ser Bardo (antes, con el instrumento como preferido, no cambiaba ni
     * de arco). Vacío = la regla de siempre: un arma de su mismo tipo.
     */
    fun armasDeLaBuild(build: Build?, apoyo: Boolean, nivel: Int, clase: String?, datos: DatosDelJuego): Set<String> =
        armasFijas(build, apoyo, clase, datos).ifEmpty { armasDeLaFase(build, nivel, clase, datos) }

    /** De [tipos], los que [clase] ya puede usar (con su género). */
    private fun usables(tipos: Set<String>, clase: String?, datos: DatosDelJuego): Set<String> =
        tipos.filter { t -> datos.objetos.any { o -> o.equipo?.let { e -> e.armaTipo == t && e.donde and 2 != 0 && claseValida(e, clase, 99) } == true } }.toSet()

    /**
     * Los tipos que fija el papel de la build (pistolero, bardo, odalisca): estrictos. Mientras lleve otro tipo, solo se prueban
     * armas de estos (el pistolero de rifle no compra otro revólver) y con todas sus habilidades aprendidas (con otra arma sirven
     * otras).
     */
    fun armasFijas(build: Build?, apoyo: Boolean, clase: String?, datos: DatosDelJuego): Set<String> =
        usables(LecturaCombate.armasPreferidas(build, apoyo), clase, datos)

    /**
     * Los tipos de todas las armas que acepta la fase que le toca. No son estrictos: se prueban junto con las de su mismo tipo. Con
     * solo los de la fase, un espadachín al 47 dejaba de mejorar su espada de una mano cuando ninguna de dos manos convenía todavía.
     * Una de estas (de otro tipo que la puesta) se mide con todas las aprendidas contra la puesta también con todas las aprendidas:
     * probar solo la nueva con todas inflaba la ganancia, y probarla con las de ahora no veía lo que da su tipo (Perforar con lanza).
     */
    fun armasDeLaFase(build: Build?, nivel: Int, clase: String?, datos: DatosDelJuego): Set<String> =
        usables(build?.equipoEn(nivel)?.piezas.orEmpty().filter { it.ranura == RanuraDeBuild.ARMA }.flatMap { it.todas }
            .mapNotNull { datos.objeto(it)?.equipo?.armaTipo?.takeIf { t -> t.isNotBlank() } }.toSet(), clase, datos)

    /**
     * Los bonos de un arma, por dirección. Para cambiarla sin simular, ninguno puede empeorar; uno que no está en ninguna de las dos
     * listas tiene que quedar igual (antes se ignoraba: el de apoyo cambiaba un arma con +5 % de curación por el bastón del Eden).
     */
    private val MAS_ES_MEJOR = setOf("for", "agi", "vit", "int", "des", "sor", "hp", "sp", "hp%", "sp%", "def", "mdef", "hit", "flee", "crit",
        "atk", "aspd%", "aspd", "esquivaPerfeita", "cura%", "regenSp%", "regenHp%", "reducaoDistancia%", "hpreg%", "spreg%", "neutro%")
    private val MENOS_ES_MEJOR = setOf("conjuracao%", "custoSp%")
    /** Las runas que [armaSinPerder] suma a lo que da el arma (ATK mágico %, ATK y ATK mágico); las demás van como un solo valor. */
    private val RUNAS_DEL_ARMA = setOf(14, 17, 19)
    private fun noPierde(k: String, nuevo: Int, viejo: Int) = when (k) { in MENOS_ES_MEJOR -> nuevo <= viejo; in MAS_ES_MEJOR -> nuevo >= viejo; else -> nuevo == viejo }
    private fun gana(k: String, nuevo: Int, viejo: Int) = when (k) { in MENOS_ES_MEJOR -> nuevo < viejo; in MAS_ES_MEJOR -> nuevo > viejo; else -> false }

    /**
     * Las armas que valen con «Solo la build» (v1.356; [EquipoDeBuild.soloLaBuild]): las que pide [build] en la fase de [nivel] o en una siguiente.
     * null = cualquiera: sin build, o si todavía no puede llevar ninguna de ellas (ni la tiene ni se vende en la plaza para su nivel).
     */
    fun armasDeSuBuild(build: Build?, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego): Set<Int>? {
        val suyas = EquipoDeBuild.deAhoraEnAdelante(build, nivel).filter { (datos.objeto(it)?.equipo?.donde ?: 0) and 2 != 0 }.toSet()
        val alcanza = suyas.any { id ->
            claseValida(datos.objeto(id)!!.equipo!!, clase, nivel) && (mochila.any { it.itemId == id && it.cantidad > 0 } || EquipoDeBuild.tiendaEnProntera(id, datos) != null) }
        return suyas.takeIf { alcanza }
    }

    /** El ATK de [o] con [refino] (el refino da más ATK según el nivel del arma). */
    private fun atkCon(o: DatosDelJuego.Objeto, refino: Int): Int = (o.equipo?.atk ?: 0) + refino * Luchador.refinoArma(o.equipo?.nivel ?: 0)

    /**
     * El ATK mágico que da un arma, en una sola cuenta: el fijo más el porcentaje (los cajados: +15 %) sobre el ATK mágico de sus
     * atributos ([baseMatk]). Por separado, el bastón de la tienda «ganaba» siempre en el porcentaje y el del Eden nunca se ponía.
     * v1.219: desde el juego 1.0.8 los cajados del Éden y del Valhalla también dan +15 % en vez del fijo (+125 a +195), y con el
     * motor 271 el diccionario, las dagas y la shuriken del Éden no traen ATQ mágico; entre cajados decide la INT (y la DEX).
     * v1.337: también lo de su [refino], que da tanto MATQ como ATQ (menos en el arco).
     */
    fun magiaDeArma(o: DatosDelJuego.Objeto?, baseMatk: Int, refino: Int = 0, quien: Quien? = null): Double {
        val b = o?.bonusDe(refino, quien)
        return (b?.get("matk") ?: 0) + (b?.get("matk%") ?: 0) * baseMatk.coerceAtLeast(0) / 100.0 + Luchador.matkDeRefinoProm(o?.equipo, refino)
    }

    /**
     * El arma de la mochila que rinde igual o más en todo que la puesta (ATK con refino, ATK mágico, atributos, HP, SP…) y más en
     * algo, para quien no se puede simular: el que solo apoya (no se simulan sus abates) y el que caza con magia (el cálculo de
     * EXP no ve el ATK mágico del arma). Del tipo que lleva, o del que pide su build si lo que lleva no lo es; sin quitar un escudo.
     * Así el Acólito de apoyo se pone el bastón o la maza del Eden (en su prueba de clase también caza) sin perder nada de lo que
     * le da el que tiene; si la puesta tiene algo que la nueva no (DEX, HP, ATK mágico %), se queda.
     */
    fun armaSinPerder(nombre: String, firma: String, yo: Luchador, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego,
                      preferidas: Set<String>, reserva: Long,
                      /** Pega con magia (o apoya): para el valor de las runas que no son de ATK ni de ATK mágico. */
                      magia: Boolean = false,
                      /** Las ya intentadas en las últimas 24 h ([claveDeIntento]): se pasa a la siguiente (v1.212). */
                      intentadas: Set<String> = emptySet(),
                      /** Con «Solo la build» (v1.356), las de su build y las del Edén. */
                      permitida: (DatosDelJuego.Objeto) -> Boolean = { true },
                      /** Si la puesta ya no se cambia por sus cartas, como en [reemplazoSeguro]. Lo que suma una carta de paso no se compara. */
                      fija: (EnMochila) -> Boolean = { o -> o.cartas.any { it > 0 } }): Plan? {
        val puesta = mochila.firstOrNull { it.equipado && it.puesto and 2L != 0L }
        val vieja = puesta?.let { datos.objeto(it.itemId) }
        // Una puesta que la app no conoce o que se queda por sus cartas no se cambia.
        if (puesta != null && (vieja?.equipo == null || fija(puesta))) return null
        val tipoPuesta = vieja?.equipo?.armaTipo
        val conEscudo = mochila.any { it.equipado && it.puesto and 32L != 0L && it.puesto and 2L == 0L }
        val baseMatk = (yo.matkMin + yo.matkMax) / 2
        // Con lo que da cada una a su refino y a quien la lleva (v1.354).
        val bv = vieja?.bonusDe(puesta.refino, yo.quien).orEmpty()
        fun b(m: Map<String, Int>, k: String) = m[k] ?: 0
        // Con las runas de cada copia (v1.185): las de ATK y ATK mágico, sumadas a lo que da el arma; las demás, como un solo valor
        // que puede ganar (y perder hasta una runa chica: casi toda arma que cae trae alguna; si no, el bastón del Eden no se ponía
        // nunca por un HP +20 del que se lleva).
        fun magia(m: EnMochila?, o: DatosDelJuego.Objeto?) = magiaDeArma(o, baseMatk, m?.refino ?: 0, yo.quien) + Runas.bono(m?.runas, "matk") +
            Runas.bono(m?.runas, "matk%") * baseMatk.coerceAtLeast(0) / 100.0
        fun atk(m: EnMochila?, o: DatosDelJuego.Objeto) = atkCon(o, m?.refino ?: 0) + Runas.bono(m?.runas, "atk")
        fun runas(m: EnMochila?) = Runas.valor(m?.runas?.filter { it.id !in RUNAS_DEL_ARMA }, magia, yo.aDistancia)
        val mejores = mochila.filter { !it.equipado && it.cantidad > 0 && it.cartas.none { c -> c > 0 } && claveDeIntento(it.itemId, 0) !in intentadas }
            .mapNotNull { m -> datos.objeto(m.itemId)?.let { m to it } }
            .filter { (m, o) ->
                val e = o.equipo ?: return@filter false
                val otroTipo = e.armaTipo != tipoPuesta
                e.grupo == "Weapon" && e.donde and 2 != 0 && permitida(o) && claseValida(e, clase, yo.nivel) &&
                    (!otroTipo || (tipoPuesta !in preferidas && e.armaTipo in preferidas)) &&
                    (e.donde and 32 == 0 || !conEscudo) && reemplazoSeguro(o, mochila, datos, m.indice, otroTipo, fija = fija) &&
                    (vieja == null || run {
                        val atk = atk(m, o) - atk(puesta, vieja)
                        val mag = magia(m, o) - magia(puesta, vieja)
                        val dr = runas(m) - runas(puesta)
                        val bo = o.bonusDe(m.refino, yo.quien)
                        val claves = (bv.keys + bo.keys) - setOf("matk", "matk%")
                        atk >= 0 && mag >= -0.01 && dr >= -1.0 && claves.all { k -> noPierde(k, b(bo, k), b(bv, k)) } &&
                            (atk > 0 || mag > 0.01 || dr > 0.01 || claves.any { k -> gana(k, b(bo, k), b(bv, k)) })
                    })
            }
        val (m, o) = mejores.maxWithOrNull(compareBy({ magia(it.first, it.second) + b(it.second.bonusDe(it.first.refino, yo.quien), "int") * 5 }, { atk(it.first, it.second) })) ?: return null
        val bo = o.bonusDe(m.refino, yo.quien)
        val cambios = (listOf(Triple("ATQ", vieja?.let { atk(puesta, it) } ?: 0, atk(m, o)),
                Triple("MATQ", magia(puesta, vieja).toInt(), magia(m, o).toInt())) +
            ((bv.keys + bo.keys) - setOf("matk", "matk%")).sorted()
                .map { k -> Triple(EquipoDeBuild.nombreDeBono(k), b(bv, k), b(bo, k)) }).filter { it.second != it.third }
        val mejora = vieja?.let { v -> atk(puesta, v).takeIf { it > 0 }?.let { 100.0 * (atk(m, o) - it) / it } } ?: 100.0
        val razon = "${o.nombre} · mochila · " + (if (vieja != null) "rinde igual o más en todo que ${vieja.nombre}" else "no llevaba arma") + " (" +
            cambios.joinToString(", ") { (n, a, d) -> "$n $a → $d" } + ")" +
            (if (m.runas.isNotEmpty()) " · runas: ${Runas.lista(m.runas)}" else "") +
            (if (tipoPuesta != null && o.equipo?.armaTipo != tipoPuesta) " · pasa de $tipoPuesta a ${o.equipo?.armaTipo}, como pide la build" else "") +
            " · conserva lo reemplazado"
        return Plan(nombre, firma, o, m.indice, null, 0, mejora.coerceAtLeast(0.1), reserva, null, razon, cambioDeBuild = tipoPuesta != null && o.equipo?.armaTipo != tipoPuesta)
    }

    /**
     * El arma que pide la fase de la build cuando la puesta es de otro tipo y la clase ya puede usarla, para el bardo y la
     * odalisca: cantan y bailan solo con instrumento o látigo (con el arco no sale ninguna canción). No pasa por el cálculo de
     * EXP (el apoyo no simula abates): sin esa arma la build no hace su papel. Primero la de la mochila; si no, la de la plaza.
     */
    fun armaDeLaFase(nombre: String, firma: String, r: EquipoDeBuild.Revision, yo: Luchador, clase: String?, mochila: List<EnMochila>,
                     datos: DatosDelJuego, zeny: Long, reserva: Long, intentadas: Set<String> = emptySet()): Plan? {
        val pieza = r.fase.piezas.firstOrNull { it.ranura == RanuraDeBuild.ARMA } ?: return null
        val tipos = pieza.todas.mapNotNull { datos.objeto(it)?.equipo?.armaTipo }.toSet()
        if (tipos.none { it == "Musical" || it == "Whip" } || yo.armaTipo in tipos) return null
        for (id in pieza.todas) {
            if (claveDeIntento(id, 0) in intentadas) continue
            val o = datos.objeto(id) ?: continue
            val e = o.equipo ?: continue
            if (e.armaTipo !in tipos || !claseValida(e, clase, yo.nivel)) continue
            val propia = mochila.filter { it.itemId == id && !it.equipado && it.cantidad > 0 }.maxByOrNull { it.refino }
            if (!reemplazoSeguro(o, mochila, datos, propia?.indice, cambioDeBuild = true, fija = { Encaje.fija(r.build, yo.nivel, it, datos) })) continue
            val porque = "de la build ${r.build.nombre}, fase ${r.fase.nombre}: con ${yo.armaTipo} no salen sus canciones"
            if (propia != null) return Plan(nombre, firma, o, propia.indice, null, 0, 0.0, reserva, null,
                "${o.nombre} · $porque · la tienes en la mochila", cambioDeBuild = true, deLaBuild = true)
            val (t, precio) = AsesorDeEquipo.dondeComprar(id, datos) ?: continue
            if (precio <= 0 || zeny - precio < reserva || precio > zeny * 6 / 10 || t.mapa != "prontera" || t.npc.isBlank() || t.x <= 0 || t.y <= 0) continue
            return Plan(nombre, firma, o, null, t, precio, 0.0, reserva, null,
                "${o.nombre} (${"%,d".format(precio)} z en ${t.nombre}) · $porque", cambioDeBuild = true, deLaBuild = true)
        }
        return null
    }

    /**
     * La principal del arma de la fase, de la mochila, para quien no se simula (el que apoya y el que pega con magia; v1.224): el Princípios
     * da Magia [2] que cayó farmeando, en lugar del Bastón del Superviviente o el Cetro [1] de la tienda, que la build pone detrás. Solo si lo
     * puesto es otra arma de la lista de la fase y no se queda por sus cartas: [armaSinPerder] no la elegía (es de otro tipo, y el Bastón trae HP +300
     * que el libro no tiene). Un arma fuera de la lista (la del Eden) la sigue decidiendo [armaSinPerder]. [EquipoDeBuild.paraFarmear] la
     * pone en la lista de lo que se farmea con estas mismas condiciones.
     */
    fun armaPrincipal(nombre: String, firma: String, r: EquipoDeBuild.Revision, nivel: Int, clase: String?, mochila: List<EnMochila>,
                      datos: DatosDelJuego, reserva: Long, intentadas: Set<String> = emptySet()): Plan? {
        val pieza = r.fase.piezas.firstOrNull { it.ranura == RanuraDeBuild.ARMA } ?: return null
        val puesta = mochila.firstOrNull { it.equipado && it.puesto and 2L != 0L }
        fun fija(x: EnMochila) = Encaje.fija(r.build, nivel, x, datos)
        if (puesta != null && (fija(puesta) || pieza.todas.indexOf(puesta.itemId) <= 0)) return null
        if (claveDeIntento(pieza.item, 0) in intentadas) return null
        val o = datos.objeto(pieza.item) ?: return null
        val e = o.equipo ?: return null
        if (e.nivelMinimo > nivel || !claseValida(e, clase, nivel)) return null
        val propia = mochila.filter { it.itemId == o.id && !it.equipado && it.cantidad > 0 && it.cartas.none { c -> c > 0 } }
            .maxWithOrNull(compareBy({ it.refino }, { Runas.valor(it.runas, true, false) })) ?: return null
        if (!reemplazoSeguro(o, mochila, datos, propia.indice, cambioDeBuild = true, fija = ::fija)) return null
        val antes = puesta?.let { datos.objeto(it.itemId)?.nombre }
        return Plan(nombre, firma, o, propia.indice, null, 0, 0.0, reserva, null,
            "${o.nombre} · la principal del arma de la build ${r.build.nombre}, fase ${r.fase.nombre} · la tienes en la mochila" +
                (antes?.let { " · $it, que la build pone detrás, queda en la mochila" } ?: ""), cambioDeBuild = true, deLaBuild = true)
    }

    /**
     * «Curar: ~113 HP/s sostenidos (1.512 por cura, 40 SP; recupera 3,0 SP/s: lo limita el SP) · Redingo pierde ~105 HP/s en Iglesia Abandonada
     * (después de lo que recupera solo y lo que le curan los demás): le hace falta el 93 % de lo que le llega» (v1.231). [parte]: con la que
     * se valoran sus curas ([PesosDeRunas.parteRecordada]); si es más que la de ahora, se dice.
     */
    fun textoCuras(c: Buffs.Curas, n: NecesidadDeCura?, parte: Double, datos: DatosDelJuego): String {
        val propio = "Curar: ~%,.0f HP/s sostenidos (%,.0f por cura, %.0f SP; recupera %.1f SP/s: %s)".format(c.porSeg, c.porCura, c.spPorCura, c.spSeg,
            if (c.limitaSp) "lo limita el SP" else "una cada ${"%.1f".format(Buffs.SEG_POR_CURA)} s")
        val ahora = n?.let { PesosDeRunas.parteQueHaceFalta(c.porSeg, it) }
        val tanque = if (n == null) "sin el tanque del grupo en su mapa"
            else "${n.tanque} pierde ~%,.0f HP/s en %s (después de lo que recupera solo y lo que le curan los demás): le hace falta el %.0f%% de lo que le llega"
                .format(n.falta, datos.mapas[n.mapa]?.nombre ?: n.mapa, ahora!! * 100) +
                (if (ahora <= PesosDeRunas.MINIMO_CURA + 1e-9) " (lo menos que se cuenta)" else "")
        val cuenta = if (ahora != null && parte <= ahora + 1e-9) "" else if (n == null && parte == PesosDeRunas.CURA_SIN_DATOS) "; cuenta la mitad de lo que cura"
            else "; cuenta el %.0f%% (lo más del último día: no cambia de equipo con cada mapa)".format(parte * 100)
        return "$propio · $tanque$cuenta"
    }

    /** Solo objetos con ranura, clase y efectos básicos modelables. El retorno es proyectado, nunca observado. */
    fun evaluar(nombre: String, yo: Luchador, clase: String?, build: Build?, apoyo: Boolean,
        mapa: String, mochila: List<EnMochila>, datos: DatosDelJuego, cat: Catalogo?,
        zeny: Long, reservaMin: Long, topeHoras: Double, minimoPct: Int, evitar: Set<Int>,
        pocion: Pocion, calibracion: Double, habilidades: List<HabilidadOfensiva>?, spMax: Int,
        aprendidas: List<HabilidadOfensiva>? = null, intentadas: Set<String> = emptySet(),
        /** false = no hay viajes a la forja (el refino automático apagado): no se cuenta con refinar para superar al Eden. */
        refinoAhora: Boolean = true,
        /**
         * Recibe los golpes (v1.223): el tanque del grupo, o el que caza solo. Para él, la Defesa, la Esquiva y el HP de las runas valen lo de
         * siempre; para los demás, la cuarta parte ([PesosDeRunas]).
         */
        recibeGolpes: Boolean = true,
        /** Los del grupo que pegan (v1.223): lo que le sube a él la EXP es su parte de lo del grupo ([PesosDeRunas.medir]). 1 = caza solo. */
        atacantes: Int = 1,
        /**
         * Guardar lo medido para su build (v1.225; [PesosDeRunas.guardar]): con eso valoran sus piezas la guía, el encaje, la lista de
         * farmeo y lo que se vende fuera de aquí. La app lo pide; sin pedirlo (las pruebas), lo medido solo vale en esta revisión y una
         * prueba no cambia lo que ve otra.
         */
        guardarPesos: Boolean = false,
        /**
         * «Lo que rinda más» (v1.230): también comprar lo de fuera de la build que rinde claramente más que lo que la build le da en esa ranura
         * ([EquipoDeBuild.revisar]), si el cálculo de EXP por hora en su mapa no lo ve peor ni con más riesgo.
         */
        fueraDeLaBuild: Boolean = false,
        /**
         * El que apoya (v1.231): el nivel de su Curar y lo que tiene que curarle al tanque del grupo en su mapa
         * ([CazaEnGrupo.necesidadDeCura]). Con Curar, lo que valen su INT, su curación y lo de su SP se mide con lo que cura
         * ([PesosDeRunas.curar]); sin Curar, los pesos fijos de siempre.
         */
        nivelCurar: Int = 0, necesidadDeCura: NecesidadDeCura? = null,
        /**
         * «Todo por igual» (v1.233; la opción del refino de «Comprar y refinar equipo»): el refino arriesgado sin turno, como antes. false = el
         * arma y lo definitivo de su build primero ([EquipoDeBuild.refinoPrimero]).
         */
        refinoPorIgual: Boolean = false,
        /** Lo que sube la EXP por hora cada pieza por comprar (v1.272; [PlanALargoPlazo.ganancias]): lo que más adelanta por zeny, primero. */
        ganancias: Map<Int, Double> = emptyMap(),
        /** «Solo la build» (v1.356; [EquipoDeBuild.soloLaBuild]): también en lo que se pone; las armas, las de su build o las del Edén. */
        soloLaBuild: Boolean = EquipoDeBuild.soloLaBuild,
        /** El arma de la mochila que la app le quitó hace poco (v1.356; [RecienQuitadas]). */
        recienQuitada: (EnMochila) -> Boolean = { false },
        /**
         * Con quiénes caza (v1.368), él incluido y con su mochila, como los mide la caza en grupo ([CazaEnGrupo.Miembro]: con el papel de cada uno
         * y los buffs que se dan); uno solo si caza solo, también en su zona del mapa del grupo (v1.375). Con ellos se miden con el motor de caza
         * los conjuntos enteros de su build ([ConjuntosMedidos]). null = no se mide ahora (va con alguien que no lleva la app, o es una prueba):
         * vale lo último que se midió con su grupo; si nunca se midió, sus conjuntos siguen con lo que vale cada bono.
         */
        grupo: List<CazaEnGrupo.Miembro>? = null): Informe {
        val notas = ArrayList<String>()
        val reserva = reservaReal(zeny,reservaMin)
        val firma = firma(nombre,yo.nivel,clase,build,mapa,mochila)
        val firmaSinMapa = firma(nombre,yo.nivel,clase,build,"",mochila)
        fun conFirma(p: Plan?) = p?.copy(firmaSinMapa = firmaSinMapa)
        // Lo que vale cada runa para él (v1.223), medido con el motor en su mapa, con sus habilidades y su SP; el que solo apoya, con pesos
        // fijos que suben lo del SP (el motor no mide sus curas). Antes de revisar la build: con esto elige entre dos copias de una pieza.
        val (magiaBuild, distanciaBuild) = Runas.perfil(build, datos)
        // El que apoya y cura (v1.231): lo de sus curas, por la parte que le hace falta al tanque (la más alta del último día).
        val curas = if (apoyo && nivelCurar > 0) Buffs.curas(yo, nivelCurar, spMax).takeIf { it.porSeg > 0 } else null
        val parteCura = curas?.let { c ->
            val ahora = necesidadDeCura?.let { PesosDeRunas.parteQueHaceFalta(c.porSeg, it) }
            if (nombre.isBlank()) ahora ?: PesosDeRunas.CURA_SIN_DATOS else PesosDeRunas.parteRecordada(nombre, ahora)
        }
        val pesos = if (curas != null && parteCura != null) PesosDeRunas.deApoyo(magiaBuild, recibeGolpes, yo, nivelCurar, spMax, parteCura)
            else if (apoyo) PesosDeRunas.deApoyo(magiaBuild, recibeGolpes)
            else if (nombre.isBlank() || mapa !in datos.mapas) null
            else PesosDeRunas.medirGuardado(nombre, listOf(firma, spMax, habilidades?.map { it.id }?.sorted(), recibeGolpes, atacantes).joinToString("|")) {
                PesosDeRunas.medir(yo, mapa, datos, cat, evitar, pocion, calibracion, habilidades, spMax, recibeGolpes, atacantes)
            }
        if (pesos != null && guardarPesos) PesosDeRunas.guardar(build?.id, pesos)
        // El equipo de la build, ranura por ranura (cascos, armadura, escudo, capa, calzado y accesorios). Con él, lo genérico
        // solo decide el arma (antes elegía armaduras por defensa y nunca accesorios: no sabía de bonos como DES +2).
        // Con lo que vale cada bono de sus piezas y cartas para él, recién medido (v1.225; [EquipoDeBuild.valor]).
        val perfilGuia = PerfilDeRunas(magiaBuild, distanciaBuild, pesos ?: PesosDeRunas.de(build?.id), yo.quien)
        // Lo puesto, en su mapa (para comparar lo de fuera de la build y, abajo, las armas).
        val antes by lazy { if (apoyo || mapa !in datos.mapas) null else MotorDeCaza.rendimiento(mapa,yo,datos,cat,evitar,pocion,calibracion,null,habilidades,spMax) }
        // Lo de fuera de la build que se compraría (v1.230): con el motor, que la EXP por hora en su mapa no baje (medio por ciento de margen,
        // la cuenta tiene redondeos) ni suba el riesgo. El que apoya no se simula: le basta lo que valen sus bonos ([PesosDeRunas.deApoyo]).
        val probarFuera: ((EquipoDeBuild.Alcanzable) -> Boolean)? = if (apoyo) null else { a ->
            val o = datos.objeto(a.itemId)
            val base = antes
            val despues = o?.let { Proyeccion.conPieza(yo, mochila, it, datos) }?.let {
                MotorDeCaza.rendimiento(mapa, it, datos, cat, evitar, pocion, calibracion, null, habilidades, spMax) }
            base != null && despues != null && despues.riesgo.orden <= base.riesgo.orden && despues.expHora >= base.expHora * 0.995
        }
        // Los conjuntos enteros de su build, medidos con el motor de caza con su grupo (v1.368; [ConjuntosMedidos]): cada media hora o cuando
        // cambia lo que lleva. El que solo apoya no se mide (el motor no cuenta sus curas): se guarda vacío y sigue con sus pesos.
        val medidos = if (build == null || nombre.isBlank()) null
            else if (apoyo) emptyMap()
            else grupo?.let { g -> ConjuntosMedidos.medirGuardado(nombre, ConjuntosMedidos.clave(nombre, g, build, clase, datos, evitar), g.map { it.nombre }.toSet()) {
                ConjuntosMedidos.medir(nombre, g, build, clase, datos, evitar, perfilGuia) } }
        // Con lo que venía buscando (la vez anterior) se elige lo que busca ahora, y eso queda dicho para la vez siguiente: lo que ya se busca no se
        // suelta ni se cambia por otro porque la medida se mueva un poco.
        var masAdelante = emptyMap<List<Int>, String>()
        val conjuntos = medidos?.takeIf { it.isNotEmpty() }?.let { m ->
            val antes = ConjuntosMedidos.deNombre(build?.id, nombre)
            val conLoDeAntes = m.mapValues { (k, x) -> x.copy(buscado = antes?.get(k)?.buscado == true) }
            val busca = EquipoDeBuild.conjuntosQueBusca(build, yo.nivel, clase, mochila, datos, ConjuntosMedidos.Medidos(conLoDeAntes), perfilGuia)
            masAdelante = busca.masAdelante
            conLoDeAntes.mapValues { (k, x) -> x.copy(buscado = k in busca.claves) }
        } ?: medidos
        if (conjuntos != null && guardarPesos) ConjuntosMedidos.guardar(build?.id, nombre, clase, yo.nivel, conjuntos, mochila = mochila)
        val revision = EquipoDeBuild.revisar(build, yo.nivel, clase, mochila, datos, zeny, reserva, refinoAhora, perfilGuia,
            fueraDeLaBuild = fueraDeLaBuild, probarFuera = probarFuera, soloLaBuild = soloLaBuild, conjuntos = conjuntos?.let { ConjuntosMedidos.Medidos(it) })
        val planBuild = revision?.let { planDeLaBuild(nombre, firma, it, zeny, reserva, datos, intentadas, conMochila = false, ganancias = ganancias) }
        val planArma = revision?.let { armaDeLaFase(nombre, firma, it, yo, clase, mochila, datos, zeny, reserva, intentadas) }
        revision?.let { notas += it.titulo() }
        // Lo que se midió de sus conjuntos (v1.368), para el diagnóstico: en % frente a lo que llevaría sin ninguno.
        conjuntos?.forEach { (piezas, m) ->
            notas += "Conjunto ${piezas.joinToString(" + ") { datos.objeto(it)?.nombre ?: "objeto $it" }}, medido con el motor de caza en ${m.mapas} mapas" +
                "${if (m.grupo) " con su grupo" else ""}: entero y refinado ${"%+.0f".format(m.refinado)} %" +
                (m.comoEsta?.let { ", con las tuyas como están ${"%+.0f".format(it)} %" } ?: "") + "; lo que llevas ${"%+.0f".format(m.actual)} %." +
                (if (m.buscado) " Lo busca." + (masAdelante[piezas]?.let { " $it: hasta entonces junta las demás." } ?: "") else "")
        }
        if (pesos != null && !apoyo) PesosDeRunas.texto(pesos).takeIf { it.isNotBlank() }?.let {
            notas += "Lo que vale una runa Legendaria (% de EXP por hora${if (atacantes > 1) " del grupo" else ""}; la defensa, en DEF): $it"
        }
        if (curas != null && parteCura != null) notas += textoCuras(curas, necesidadDeCura, parteCura, datos)
        if (pesos != null && curas != null) PesosDeRunas.textoCurar(pesos).takeIf { it.isNotBlank() }?.let {
            notas += "Lo que vale cada cosa de sus piezas, cartas y runas para su Curar (% de más de lo que cura, por la parte que le hace falta al tanque): $it"
        }
        if (pesos != null) PesosDeRunas.textoAtributos(pesos).takeIf { it.isNotBlank() }?.let {
            notas += "Lo que vale un punto de cada atributo de sus piezas y cartas" + (if (apoyo && curas != null) " (la INT, con lo que cura; los demás, estimados)"
                else if (apoyo) " (estimado: el motor no mide sus curas)"
                else " (% de EXP por hora${if (atacantes > 1) " del grupo" else ""}; la VIT y la AGI, al menos lo que protegen)") + ": $it"
        }
        // Los tipos que fija el papel de la build son estrictos; los de la fase, una preferencia más (ver armasDeLaFase).
        val fijas = armasFijas(build, apoyo, clase, datos)
        val preferidas = fijas.ifEmpty { armasDeLaFase(build, yo.nivel, clase, datos) }
        val tengo = mochila.map { it.itemId }.toSet()
        val puestos = mochila.filter { it.equipado }
        // Lo puesto con todas sus aprendidas (el motor usa solo las que esa arma permite): contra esto se mide un arma de otro tipo.
        val antesConAprendidas by lazy { if (apoyo || aprendidas == null) antes else MotorDeCaza.rendimiento(mapa,yo,datos,cat,evitar,pocion,calibracion,null,aprendidas,spMax) }
        val meta = if (revision != null) emptyList() else build?.equipo.orEmpty().flatMap { it.objetos }.distinct()
        for (id in meta.filter { it !in tengo }.take(12)) {
            val o = datos.objeto(id) ?: continue
            val e = o.equipo ?: continue
            val compra = AsesorDeEquipo.dondeComprar(id,datos)
            val drop = o.dondeCae.filter { !it.legendario && !it.estimado && it.por100 > 0 && (datos.mapas[it.mapa]?.abre ?: Int.MAX_VALUE) <= yo.nivel }.maxByOrNull { it.por100 }
            val fuente = when {
                datos.armaEsReferencia(id) -> "referencia externa, adquisición no confirmada"
                compra != null -> "NPC ${compra.first.nombre}, ${compra.second} z (verificar en tienda)"
                drop != null -> "drop en ${datos.mapas[drop.mapa]?.nombre ?: drop.mapa} (estimación del catálogo)"
                else -> "misión/mercado u otra fuente por verificar"
            }
            notas += "${o.nombre}: Nv ${e.nivelMinimo} · $fuente"
        }
        if (revision == null) build?.cartas.orEmpty().filter { it.id !in tengo }.take(5).forEach { c ->
            notas += "Carta ${datos.objeto(c.id)?.nombre ?: "#${c.id}"} · ${c.ranura}: ${c.porque} (no insertar automáticamente)"
        }
        // Lo que la build prepara en la mochila se refina ahí; lo puesto que se va a cambiar, ya no (v1.184).
        val preparacion = EquipoDeBuild.preparacion(revision, datos)
        val primero = if (refinoPorIgual) null else EquipoDeBuild.refinoPrimero(build, yo.nivel, apoyo, datos)
        val refinos = PlanDeRefino.evaluar(mochila, datos, zeny, reserva, apoyo, preparacion.piezas, preparacion.reemplazar,
            limite = CartasQuePierden::limite, primero = primero)
        val purificacion = PlanDeRefino.purificar(mochila)
        val notasRefino = refinos.take(3).map { it.texto(datos) }.toMutableList()
        if (purificacion != null) notasRefino += purificacion.texto()
        // El turno del refino arriesgado (v1.233), dicho con lo que se deja para después.
        if (primero != null && refinos.any { it.paso.chancePct < 100.0 }) {
            val despues = mochila.filter { it.equipado && !primero(it.itemId, it.puesto) && it.refino < 10 && datos.objeto(it.itemId)?.equipo?.refinable == true }
                .map { datos.objeto(it.itemId)?.nombre ?: "#${it.itemId}" }.distinct()
            notasRefino += "Refino arriesgado: primero " + (if (apoyo) "" else "el arma y ") + "lo que su build deja hasta el final" +
                (if (despues.isEmpty()) "." else "; después, lo que cambia en una fase siguiente (${despues.joinToString(", ")}).")
        }
        if (notasRefino.isNotEmpty()) notasRefino += if(forjaAutomaticaValidada) "Refino y purificación: solos, hasta +10, al juntar ${PlanDeRefino.minimoParaIr} minerales y sin tocar la reserva de zeny; arriba del nivel seguro puede fallar y bajar un nivel (nunca se rompe)." else "Refino/purificación: ejecución bloqueada hasta validar protocolo y restauración en vivo."
        if (nombre.isBlank() || clase == null || mochila.isEmpty() || mapa !in datos.mapas || (!apoyo && antes == null))
            return Informe(conFirma((planArma ?: planBuild)?.takeIf { clase != null && mochila.isNotEmpty() }),listOf("Faltan datos de personaje, mochila o mapa") + notasRefino + notas, refinos, purificacion, revision)
        val candidatos = ArrayList<Plan>()
        // Lo puesto con la munición que la app le va a poner en este mapa (v1.349; [ArmaQueCae.conSuMunicion]; null si sigue con la que lleva): un
        // arma se mide contra eso, y cada una con la suya.
        val conSuya by lazy { ArmaQueCae.conSuMunicion(yo, mochila, mochila, mapa, datos, evitar, zeny).takeIf { it.second != 0 }?.first }
        fun antesDeArma(todas: Boolean): Rendimiento? = conSuya?.let { l -> MotorDeCaza.rendimiento(mapa, l, datos, cat, evitar, pocion, calibracion, null,
            if (todas) aprendidas else habilidades, spMax) } ?: if (todas) antesConAprendidas else antes
        val porPreparar = ArrayList<Triple<ArmaQueCae.PorPreparar, Luchador, DatosDelJuego.Objeto>>()
        // Cómo pega (para las runas que solo le sirven a uno): con magia si su build es de bastón o libro y lanza magia; a distancia.
        val magiaPerfil = habilidades.orEmpty().any { it.magica } &&
            (if (preferidas.isNotEmpty()) preferidas.any { it in ArmaDeRecompensa.MAGIA } else yo.armaTipo in ArmaDeRecompensa.MAGIA)
        // La copia que más rinde: refino y runas (v1.185; antes solo el refino). Con lo que vale cada runa para él, medido con el motor
        // (v1.223): el refino en el ATK o la DEF que da, y las runas con sus pesos.
        val perfilRunas = PerfilDeRunas(magiaPerfil, yo.aDistancia, pesos, yo.quien)
        fun propia(o: DatosDelJuego.Objeto) = mochila.filter { it.itemId == o.id && !it.equipado && it.cantidad > 0 && it.cartas.none { c -> c > 0 } }
            .let { l -> if (pesos != null) l.maxByOrNull { valorDeCopia(it, datos, perfilRunas) }
                else l.maxWithOrNull(compareBy({ it.refino }, { Runas.valor(it.runas, magiaPerfil, yo.aDistancia) })) }
        var sinFuente = 0; var sinRetorno = 0; var sinMejora = 0; var fueraPresupuesto = 0
        // Si el arma puesta no es del tipo que pide la build (o no hay arma), se buscan también las de ese tipo: así un
        // Pistolero con build de rifle puede pasar del revólver al rifle cuando el cálculo dice que rinde más.
        val haciaLaBuild = !apoyo && preferidas.isNotEmpty() && yo.armaTipo !in preferidas
        fun deLaBuild(e: DatosDelJuego.Equipo) = haciaLaBuild && e.donde and 2 != 0 && e.armaTipo in preferidas
        // Las armas de referencia que ya tiene en la mochila (las del Eden que dan los cursos) también se prueban: se ponen si el
        // cálculo dice que rinden más (comprarlas no se puede).
        val referenciasPropias = mochila.filter { !it.equipado && it.cantidad > 0 && datos.armaEsReferencia(it.itemId) }
            .mapNotNull { datos.objeto(it.itemId) }.distinctBy { it.id }
        // «Solo la build» (v1.356): armas, las de su build; de la mochila, también las del Edén, y cualquiera si no lleva ninguna. Antes la opción solo
        // frenaba lo demás del equipo y lo que se farmea: el arma era siempre la que dijera el cálculo.
        val deSuBuild = if (soloLaBuild) armasDeSuBuild(build, yo.nivel, clase, mochila, datos) else null
        val sinArma = puestos.none { it.puesto and 2L != 0L }
        fun permitida(o: DatosDelJuego.Objeto) = deSuBuild == null || (o.equipo?.donde ?: 0) and 2 == 0 || o.id in deSuBuild || propia(o) != null && (sinArma || esDelEden(o))
        // Lo puesto que ya no se cambia por sus cartas (v1.382; [Encaje.fija]): un arma de paso con su carta sí se deja por una mejor.
        fun fija(o: EnMochila) = Encaje.fija(build, yo.nivel, o, datos)
        val opciones = (datos.objetos + referenciasPropias).filter { o ->
            val e = o.equipo ?: return@filter false
            e.grupo in setOf("Weapon","Armor") && (e.atk > 0 || e.def > 0) && claseValida(e,clase,yo.nivel) && (revision == null || e.donde and 2 != 0) && permitida(o) &&
                reemplazoSeguro(o,mochila,datos,propia(o)?.indice,deLaBuild(e),perfilRunas.takeIf { pesos != null }, ::fija) &&
                puestos.none { it.itemId == o.id && !copiaMejor(propia(o), it, datos, perfilRunas) } &&
                (e.donde and 2 == 0 || (!apoyo && yo.armaTipo != "Unknown" &&
                    // Las de su mismo tipo siempre (salvo que el papel de la build fije otro); las del tipo de la build, también.
                    (deLaBuild(e) || e.armaTipo == yo.armaTipo && (fijas.isEmpty() || e.armaTipo in fijas))))
        }
        // El que caza con magia: el cálculo de EXP no ve el ATK mágico ni la INT del arma; una que tenga menos de eso que la puesta
        // no se toma por rendir más (el bastón del Eden por uno de más ATK y nada de magia). Es de magia si lanza magia y su build
        // es de bastón o libro (sin build, si lleva uno): un Acólito de maza con Luz Sagrada no (antes no se ponía la maza del Eden).
        val usaMagia = magiaPerfil
        // Lo que dijo el cálculo de EXP de cada arma de la mochila (para no contradecirlo abajo).
        val expDeLaMochila = HashMap<Int, Double>()
        // Un arma no se cambia por lo que rinde en un solo mapa (v1.356): aparte de rendir más aquí, tiene que rendir más de media en los mapas de su
        // nivel ([ArmaQueCae.deMedia]). La de la mochila que rinde mucho más aquí sí entra, solo para este mapa. Lo que da cada una en sus mapas se mide
        // al elegir, y solo de las que llegan a elegirse (son decenas de mapas).
        val conQueSeMide = java.util.IdentityHashMap<Plan, Triple<Luchador, Int, Boolean>>()
        val loDeAhora = HashMap<Boolean, Map<String, Rendimiento>>()
        fun media(l: Luchador, o: DatosDelJuego.Objeto, refino: Int, todas: Boolean): Double? {
            val hab = if (todas) aprendidas else habilidades
            val ahora = loDeAhora.getOrPut(todas) { ArmaQueCae.enSusMapas(yo, mochila, mochila, datos, hab, spMax, pocion, evitar, zeny) }
            return ArmaQueCae.deMedia(ahora, ArmaQueCae.enSusMapas(l, Proyeccion.conEsaArma(mochila, o, refino), mochila, datos, hab, spMax, pocion, evitar, zeny))
        }
        val armaPuestaEn = puestos.firstOrNull { it.puesto and 2L != 0L }
        fun enGeneral(p: Plan): Plan? {
            val (l, refino, todas) = conQueSeMide[p] ?: return p
            val m = media(l, p.objeto, refino, todas)
            return when {
                m == null || m >= ArmaQueCae.ALGO_DE_MEDIA -> p
                // Con una carta en la que lleva, no: al salir del mapa no volvería a ella (de la mochila solo se eligen armas sin cartas).
                p.indice != null && p.mejora >= ArmaQueCae.MUCHO_AQUI && armaPuestaEn?.cartasPuestas.isNullOrEmpty() ->
                    p.copy(soloEn = mapa, razon = p.razon + " · solo en este mapa: en los demás de su nivel rinde menos")
                else -> { sinMejora++; null }
            }
        }
        val armaPuesta = armaPuestaEn?.let { datos.objeto(it.itemId) }
        // Con las runas de esa copia (ATK mágico fijo y %, INT): v1.185.
        fun magiaDe(o: DatosDelJuego.Objeto?, m: EnMochila?): Double {
            val base = (yo.matkMin + yo.matkMax) / 2
            return magiaDeArma(o, base, m?.refino ?: 0, yo.quien) + Runas.bono(m?.runas, "matk") + Runas.bono(m?.runas, "matk%") * base.coerceAtLeast(0) / 100.0 +
                ((o?.bonusDe(m?.refino ?: 0, yo.quien)?.get("int") ?: 0) + Runas.bono(m?.runas, "int")) * 5
        }
        for (o in opciones) {
            val e = o.equipo!!
            // La ya intentada hoy (el servidor no la dejó poner, o ya se compró) no se vuelve a elegir: se pasa a la siguiente
            // (v1.212: antes solo la build y el arma de la fase lo miraban; una gratis de la mochila que el servidor rechaza iba
            // primero en cada vuelta, la compra la saltaba por «ya intentó hoy» y nada más del equipo avanzaba).
            if (claveDeIntento(o.id, 0) in intentadas) continue
            val propia = propia(o)
            val cambio = deLaBuild(e) && e.armaTipo != yo.armaTipo
            if (usaMagia && e.donde and 2 != 0 && magiaDe(o, propia) < magiaDe(armaPuesta, armaPuestaEn)) { sinMejora++; continue }
            // No comprar duplicados, ni piezas cuyo precio/fuente solo es una referencia.
            if (propia == null && o.id in tengo) continue
            val compra = if (propia == null) AsesorDeEquipo.dondeComprar(o.id,datos) ?: run { sinFuente++; null } else null
            if (propia == null && compra == null) continue
            val precio = compra?.second ?: 0
            // La reserva (la mayor entre la configurada y el 25 % del saldo) queda siempre; una sola compra hasta el 60 % del
            // saldo (antes el 25 %: con 104 mil no compraba un Ciclón de 35 mil que se paga en 8 h).
            if (compra != null && (precio <= 0 || zeny-precio < reserva || precio > zeny * 6 / 10 ||
                    compra.first.mapa != "prontera" || compra.first.npc.isBlank() || compra.first.x <= 0 || compra.first.y <= 0)) { fueraPresupuesto++; continue }
            // La proyección no modela cartas ni todos los scripts; las runas sí (v1.185): las de lo que sale se quitan, las de la
            // que entra (la de la mochila; la de tienda no trae) se suman.
            val l0 = Proyeccion.conPieza(yo,mochila,o,datos,propia?.runas.orEmpty(),propia?.refino ?: 0) ?: continue
            val ref = propia?.refino ?: 0
            val l = if (e.donde and 2 != 0) l0.conRefinoDelArma(0, ref)
                else l0.copy(defEquipo = l0.defEquipo + (ref * 0.7).toInt())
            // Menos DEF solo si es el arma de dos manos que pide la build (sale el escudo; «VIT compensa») y el riesgo no sube
            // (eso se mira abajo). Antes nunca: un espadachín de build de dos manos no dejaba el escudo nunca.
            if (l.defEquipo < yo.defEquipo && !cambio) continue
            val defensa = (l.defEquipo-yo.defEquipo).coerceAtLeast(0)
            // Con un arma de otro tipo que pide la build cambian las habilidades que sirven (Perforar solo con lanza, Rastrear con
            // rifle, Lluvia de Balas solo con revolver): se prueban las dos, la puesta y la nueva, con todas las aprendidas, y el motor
            // usa en cada una solo las que esa arma permite. Después del cambio, la config de combate se recalcula sola con el arma
            // nueva. Antes la nueva iba con las de ahora (un Caballero de build de lanza se quedaba con la espada: la Alabarda se medía
            // con Golpe Fulminante, sin Perforar) o, si el papel fijaba el tipo, con todas contra la puesta con las de ahora (inflado).
            val conAprendidas = cambio && aprendidas != null
            val esArma = e.donde and 2 != 0
            val base = if (esArma && !apoyo) antesDeArma(conAprendidas) else if (conAprendidas) antesConAprendidas else antes
            // Un arma de munición, con la que la app le pondría en este mapa (v1.349; [ArmaQueCae.conSuMunicion]): el Arco de Arquero orco con la
            // Flecha de acero pega un 50 % más a distancia, y con la flecha de ahora se veía como un arco cualquiera.
            fun rinde(l: Luchador, refino: Int): Pair<Rendimiento, Int>? {
                val (x, m) = if (!esArma) l to 0 else ArmaQueCae.conSuMunicion(l, Proyeccion.conEsaArma(mochila, o, refino), mochila, mapa, datos, evitar, zeny)
                return MotorDeCaza.rendimiento(mapa,x,datos,cat,evitar,pocion,calibracion,null,if (conAprendidas) aprendidas else habilidades,spMax)?.let { it to m }
            }
            val medido = if (apoyo) null else rinde(l, ref)
            val despues = medido?.first
            val municionNueva = medido?.second ?: 0
            if (!apoyo && (despues == null || base == null || despues.riesgo.orden > base.riesgo.orden)) continue
            val exp = if (base != null && despues != null && base.expHora > 0) 100*(despues.expHora/base.expHora-1) else 0.0
            if (propia != null && e.donde and 2 != 0) expDeLaMochila[o.id] = exp
            val ahorro = if (base != null && despues != null) despues.zenyHora-base.zenyHora else 0.0
            val mejora = maxOf(exp, defensa * 100.0 / (100-yo.defEquipo.coerceIn(0,90)))
            // El mínimo de mejora es para comprar; lo de la mochila (el arma del Eden) es gratis: basta con que rinda algo más (1 %).
            if (mejora < (if (propia != null) 1.0 else minimoPct.toDouble()) || exp < -0.01) {
                sinMejora++
                // El arma de la mochila que todavía no le gana a la puesta, pero sí refinada con pasos seguros (v1.349): se refina ahí, como las
                // demás piezas de la build ([EquipoDeBuild.Estado.PREPARAR]). Solo las de su build y de su mismo tipo.
                if (propia != null && refinoAhora && !apoyo && !usaMagia && !cambio && e.donde and 2 != 0 && base != null && base.expHora > 0 &&
                    build?.equipoCompleto.orEmpty().any { f -> f.piezas.any { it.ranura == RanuraDeBuild.ARMA && o.id in it.todas } })
                    (ref + 1..ArmaQueCae.refinoSeguro(e, o.id, datos)).firstNotNullOfOrNull { n ->
                        val refinada = l0.conRefinoDelArma(0, n)
                        rinde(refinada, n)?.first?.takeIf { it.riesgo.orden <= base.riesgo.orden && it.expHora >= base.expHora * 1.01 }
                            ?.let { Triple(ArmaQueCae.PorPreparar(propia.indice, o.id, n, 100 * (it.expHora / base.expHora - 1)), refinada, o) }
                    }?.let { porPreparar += it }
                continue
            }
            // La que la app le quitó hace poco (v1.356; [RecienQuitadas]): solo vuelve si aquí rinde mucho más.
            if (propia != null && esArma && !apoyo && !sinArma && exp < ArmaQueCae.MUCHO_AQUI && recienQuitada(propia)) { sinMejora++; continue }
            val retorno = if (precio == 0) 0.0 else if (ahorro > 0) precio / ahorro else null
            // Apoyo: no simular abates ficticios. Compra defensiva pequeña; conserva armas/instrumentos.
            if (precio > 0 && (if (apoyo) defensa < 3 || precio > minOf(25_000L,zeny/10) else retorno == null || retorno > topeHoras)) { sinRetorno++; continue }
            val razon = "${o.nombre} · ${if (propia != null) "mochila" else "NPC ${compra?.first?.nombre}, $precio z"} · " +
                (if (apoyo) "+$defensa DEF base" else "+${"%.1f".format(exp)}% EXP/h estimada, +$defensa DEF") +
                (retorno?.takeIf { precio > 0 }?.let { " · retorno ~${"%.1f".format(it)} h" } ?: "") +
                (if (municionNueva != 0) " · con ${datos.objeto(municionNueva)?.nombre ?: "#$municionNueva"}" else "") +
                (if (cambio) " · pasa de ${yo.armaTipo} a ${e.armaTipo}, como pide la build" else "") +
                " · conserva lo reemplazado"
            candidatos += Plan(nombre,firma,o,propia?.indice,compra?.first,precio,mejora,reserva,retorno,razon,cambio)
                .also { if (esArma && !apoyo && !sinArma) conQueSeMide[it] = Triple(l, ref, conAprendidas) }
        }
        // El arma de la mochila que rinde igual o más en todo que la puesta. El de apoyo (no se simulan sus abates) y el que caza con
        // magia (el cálculo no ve el ATK mágico): también hacia el tipo de la build; antes el de apoyo nunca cambiaba de arma y el
        // bastón o la maza del Eden se quedaban en la mochila. El que caza: de su mismo tipo, para el mapa donde el arma no es lo que
        // limita (aquí rinde lo mismo, en uno más difícil más), y solo si el cálculo de EXP la probó y no rinde menos: el refino
        // pega después de la DEF y del tamaño, así que una puesta refinada puede «perder» en la suma de ATK y pegar más; sin esto,
        // una vuelta se ponía la del Eden y la siguiente la de antes, para siempre. Va detrás de lo que el cálculo dice que rinde más.
        armaSinPerder(nombre, firma, yo, clase, mochila, datos, if (apoyo || usaMagia) preferidas else emptySet(), reserva, magia = usaMagia || apoyo,
            intentadas = intentadas, permitida = ::permitida, fija = ::fija)
            ?.let { p -> when {
                apoyo || usaMagia -> p
                (expDeLaMochila[p.objeto.id] ?: -1.0) >= -0.01 -> p.copy(mejora = 0.1)
                else -> null
            } }
            ?.takeIf { p -> candidatos.none { it.objeto.id == p.objeto.id && it.indice == p.indice } }?.let { candidatos += it }
        // La principal del arma de la fase que cayó (v1.224), para quien no se simula su arma (el que apoya, el que pega con magia o tiene build
        // de magia, el Sacerdote): antes que otra de la mochila. Con la principal ya puesta, no vuelve a una de más atrás de la lista de la fase
        // (si no, [armaPrincipal] se la volvería a poner y cambiaría de arma en cada vuelta).
        val principalPrimero = revision != null && (apoyo || usaMagia || magiaBuild || PlanDeFarmeo.esSacerdote(clase))
        val piezaArma = revision?.fase?.piezas?.firstOrNull { it.ranura == RanuraDeBuild.ARMA }
        if (principalPrimero && piezaArma != null && armaPuestaEn?.itemId == piezaArma.item)
            candidatos.removeAll { (it.objeto.equipo?.donde ?: 0) and 2 != 0 && it.objeto.id in piezaArma.alternativas }
        val planPrincipal = if (principalPrimero) armaPrincipal(nombre, firma, revision!!, yo.nivel, clase, mochila, datos, reserva, intentadas) else null
        val generico = candidatos.sortedWith(compareBy<Plan>({ it.precio != 0 }, { -(it.mejora / (1 + it.precio/10000.0)) }, { it.precio })).firstNotNullOfOrNull(::enGeneral)
        // Primero lo gratis (ponerse lo de la mochila: la build antes que el arma); después, las piezas baratas de la build (hasta
        // el 15 % del saldo en el viaje) antes que un arma; si no, el arma que más rinde y luego lo demás de la build.
        // El arma que necesita la build para su papel (instrumento del bardo) va antes que todo lo demás.
        val mejor = planArma?.takeIf { it.indice != null } ?: planPrincipal ?: planBuild?.takeIf { it.indice != null } ?: generico?.takeIf { it.precio == 0 }
            ?: planArma ?: planBuild?.takeIf { it.total <= zeny * 15 / 100 } ?: generico ?: planBuild
        // El arma que se refina en la mochila hasta ganarle a la puesta (v1.349), si no se pone otra antes.
        val arma = if (mejor != null && (mejor.objeto.equipo?.donde ?: 0) and 2 != 0) null
            else porPreparar.sortedByDescending { it.first.mejoraPct }.firstOrNull { (p, l, o) -> (media(l, o, p.hasta, false) ?: 0.0) >= ArmaQueCae.ALGO_DE_MEDIA }?.first
        val refinosConArma = if (arma == null) refinos else PlanDeRefino.evaluar(mochila, datos, zeny, reserva, apoyo, preparacion.piezas + (arma.indice to arma.hasta),
            preparacion.reemplazar or ArmaQueCae.reemplaza(arma, mochila, datos), limite = CartasQuePierden::limite, primero = primero)
        if (arma != null) notas.add(0, "${datos.objeto(arma.itemId)?.nombre ?: "#${arma.itemId}"} (en la mochila): refinada a +${arma.hasta} le gana a la que lleva " +
            "(+${"%.1f".format(arma.mejoraPct)}% EXP/h aquí); se refina ahí, con pasos seguros, y después se la pone")
        return Informe(conFirma(mejor),listOf(if (mejor != null) mejor.razon else "Sin mejora automática verificable; se mantiene el equipo") + listOf("Equipo: ${opciones.size} candidatos compatibles; sin fuente $sinFuente, fuera de presupuesto/tienda $fueraPresupuesto, mejora insuficiente $sinMejora, retorno insuficiente $sinRetorno; referencias, cartas y piezas protegidas no se sustituyen a ciegas.") + notasRefino + notas, refinosConArma, purificacion, revision, arma)
    }
}
