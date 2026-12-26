package roidle.nucleo

/**
 * La Historia y las misiones de cada acompañante, hechas con todo el grupo (v1.264). Antes la Historia de los acompañantes no avanzaba
 * nunca (el piloto solo hacía la de la principal) y sus misiones quedaban para hacerlas a mano: solo sus cursos del Eden y sus pruebas de
 * clase se cazaban con el grupo.
 *
 * Cada acompañante tiene su propio [PilotoDeMisiones]: acepta, entrega, abre y cierra las escenas de su Historia, elige el arma de la
 * recompensa y compra lo suyo. Cuando le toca cazar, [deCaza] lo vuelve una misión de la principal («grupo:ranura:id»): el piloto de la
 * principal lleva al grupo a ese mapa, y el abate de cualquiera en el mismo mapa cuenta para las misiones de todos (wiki «Jogar em
 * grupo»). Nadie caza lo suyo solo. En la cola de la principal cada una va detrás de la misma de ella ([insertar]) y van por turnos
 * ([cederTurno], v1.283): quien entrega una misión o un paso de su Historia pasa detrás de los demás, la principal también.
 */
object MisionesDelGrupo {
    /** Un paso de la Historia de un acompañante, en el piloto de la principal. */
    const val HISTORIA = "historia-grupo"
    /** Una misión de un acompañante, en el piloto de la principal. */
    const val MISION = "mision-grupo"
    /** La prueba de clase de un acompañante, en el piloto de la principal: va primero. */
    const val PRUEBA = "prueba-grupo"

    /** Las de su propio piloto (lo que piden lo compra él; aquí solo se caza). */
    fun esDeSuPiloto(tipo: String) = tipo == HISTORIA || tipo == MISION

    fun id(ranura: Int, mision: String) = "grupo:$ranura:$mision"

    /**
     * La misión de la principal que caza [paso] del acompañante de [ranura]: con el objetivo y el mapa que eligió su piloto (abre para el de
     * menor nivel del grupo). [de]: lo que es en la cola de su piloto ([PilotoDeMisiones.HISTORIA] o la misión; un paso de la Historia que es
     * una misión de la lista caza con el id de esa misión, pero en la cola es su Historia). [nombre]: el de su misión o el título del paso de
     * su Historia (la principal le suma de quién es).
     */
    fun deCaza(ranura: Int, de: String, paso: PasoPiloto.Cazar, nombre: String): Mision {
        val historia = de == PilotoDeMisiones.HISTORIA
        val obj = paso.objetivo.copy(mapa = paso.mapa, itemId = paso.objetivo.itemId ?: paso.itemId)
        return Mision(id(ranura, de), if (historia) "Historia: $nombre" else nombre, "", if (historia) HISTORIA else MISION,
            "em-andamento", aceptada = true, lista = false, ejecutable = true, repetible = false, esperaSeg = 0, dificultad = "", npc = null,
            objetivos = listOf(obj), recompensas = emptyList())
    }

    /**
     * Lo que pide cazar una cuenta del otro teléfono (v1.385, [CuentaCompartida.cazas]), como misión de la principal de este: con el objetivo y el mapa que eligió
     * el piloto de allá, y de quién es. Aceptar, comprar y entregar, en su teléfono.
     */
    fun delOtroTelefono(ranura: Int, c: CuentaCompartida.CazaPedida, quien: String): Mision {
        val que = c.que
        val historia = que == CuentaCompartida.CazaPedida.Que.HISTORIA
        return Mision(id(ranura, c.mision), (if (historia) "Historia: ${c.nombre}" else c.nombre) + " (de $quien)", "",
            if (historia) HISTORIA else if (que == CuentaCompartida.CazaPedida.Que.PRUEBA) PRUEBA else MISION,
            "em-andamento", aceptada = true, lista = false, ejecutable = true, repetible = false, esperaSeg = 0, dificultad = "", npc = null,
            objetivos = listOf(c.objetivo), recompensas = emptyList())
    }

    /** Lo que publica un teléfono de [cazas] (la cola de quien va delante ahí, [PilotoDeMisiones.cazas]): de quién es cada una y cómo la pide ([delOtroTelefono]). */
    fun pedidas(cazas: List<Pair<String, PasoPiloto.Cazar>>, misiones: List<Mision>, tituloDeLaHistoria: String?): List<Pair<Int?, CuentaCompartida.CazaPedida>> =
        cazas.map { (id, paso) ->
            val m = misiones.firstOrNull { it.id == id }
            val suya = suya(id) ?: id
            val que = when {
                suya == PilotoDeMisiones.HISTORIA || m?.tipo == HISTORIA -> CuentaCompartida.CazaPedida.Que.HISTORIA
                m?.tipo == PRUEBA || m?.origen == "marco" -> CuentaCompartida.CazaPedida.Que.PRUEBA
                else -> CuentaCompartida.CazaPedida.Que.MISION
            }
            // El nombre pelado: sin de quién es ni «Historia:», que se los pone el otro teléfono.
            val nombre = when {
                suya(id) != null -> m?.nombre.orEmpty().substringBeforeLast(" (de ").removePrefix("Historia: ")
                que == CuentaCompartida.CazaPedida.Que.HISTORIA -> tituloDeLaHistoria.orEmpty()
                else -> m?.nombre.orEmpty()
            }.ifBlank { paso.objetivo.texto }
            PilotoDeMisiones.ranuraDelGrupo(id) to CuentaCompartida.CazaPedida(suya, que, nombre,
                paso.objetivo.copy(mapa = paso.mapa, itemId = paso.objetivo.itemId ?: paso.itemId))
        }

    /** La misión del acompañante en una del grupo («grupo:ranura:misión» → «misión»); null si no es del grupo. */
    fun suya(id: String): String? = if (id.startsWith("grupo:")) id.split(':', limit = 3).getOrNull(2) else null

    /**
     * Pone [id] (de un acompañante) en la cola de la principal: detrás de la misma de ella (su Historia detrás de la Historia de ella) y de
     * las de los demás acompañantes que ya van ahí, así lo que cazan juntos cuenta para todos; si ella no la tiene, al final.
     */
    fun insertar(cola: MutableList<String>, id: String) {
        if (id in cola) return
        val suyo = suya(id)
        // Sobre una copia: la pantalla puede cambiar la cola en el medio (vaciarla con «Detener»); si ya no cabe ahí, va al final.
        val l = cola.toList()
        var i = if (suyo == null) -1 else l.indexOf(suyo)
        if (i >= 0) {
            i++
            while (i < l.size && suya(l[i]) == suyo) i++
            try { cola.add(i, id); return } catch (_: IndexOutOfBoundsException) {}
        }
        cola.add(id)
    }

    /** De quién es [id] en la cola de la principal: [PRINCIPAL] o la ranura del acompañante («grupo:ranura:…»). */
    const val PRINCIPAL = ""
    fun dueno(id: String): String = if (id.startsWith("grupo:")) id.split(':', limit = 3).getOrNull(1).orEmpty() else PRINCIPAL

    /**
     * Por turnos en el grupo (v1.283; Angel: «que cuando estén en grupo y tengan misiones se ayuden respectivamente, no solo ayuden al
     * líder a hacer las de él»). [dueno] terminó su turno (entregó una misión o un paso de su Historia): lo suyo que [mueve] pasa detrás
     * de lo último de los demás, en el mismo orden. Así le toca al siguiente, una misión cada uno. Antes lo de los acompañantes iba al final
     * de la cola y la principal, que toma misiones sola, siempre tenía otra delante: el grupo solo le hacía las suyas (los turnos eran solo
     * de la Historia, v1.264). Lo que no [mueve] (lo de relleno, una prueba de clase) se queda donde está. true si cambió el orden.
     */
    fun cederTurno(cola: MutableList<String>, dueno: String, mueve: (String) -> Boolean = { true }): Boolean {
        val l = cola.toList()
        val suyos = l.filter { dueno(it) == dueno && mueve(it) }
        if (suyos.isEmpty()) return false
        val ancla = l.lastOrNull { dueno(it) != dueno && mueve(it) } ?: return false
        // Ya está todo lo suyo detrás de lo de los demás: no cambia nada.
        if (l.indexOf(suyos.first()) > l.indexOf(ancla)) return false
        // La pantalla puede cambiar la cola en el medio: lo que ya no está no vuelve; si el ancla ya no está, al final (no se pierde).
        val quedan = suyos.filter { cola.remove(it) }
        if (quedan.isEmpty()) return false
        val i = cola.indexOf(ancla)
        try { if (i >= 0) cola.addAll(i + 1, quedan) else cola.addAll(quedan) } catch (_: IndexOutOfBoundsException) { cola.addAll(quedan) }
        return true
    }

    /** Lo que cambia en la cola del piloto de un acompañante: lo que entra y lo que sale. */
    data class Cambio(val agregar: List<String>, val quitar: List<String>)

    /**
     * Lo que cambia en la cola del piloto de un acompañante ([suCola]) para hacer lo mismo que la principal: su Historia mientras la principal
     * hace la suya ([colaPrincipal] con [PilotoDeMisiones.HISTORIA]) y, de lo que elegiste para la principal, lo que él también tiene para
     * hacer (se hace junto: lo que caza uno cuenta para los dos). [espejadas]: lo que ya se puso así (lo que pusiste tú para él no se toca).
     * Lo puesto así sale cuando la principal lo deja, salvo lo que ya aceptó: eso sigue hasta entregarlo. [historiaTerminada]: la principal
     * llegó al fin de las Crónicas (su piloto la quitó de la cola por eso, no porque la dejaras): la de él sigue. [automatica]: lo que la app
     * puso sola en la cola de la principal (sus cursos del Eden, su prueba, lo del grupo): eso cada uno lo tiene aparte.
     */
    fun sincronizar(colaPrincipal: List<String>, suLista: ListaDeMisiones?, suCola: List<String>, espejadas: Set<String>,
                    historiaTerminada: Boolean = false, automatica: (String) -> Boolean): Cambio {
        val suyas = suLista?.misiones?.associateBy { it.id } ?: emptyMap()
        fun haciendola(id: String) = suyas[id]?.let { it.aceptada || it.lista } == true
        fun puede(id: String) = suyas[id]?.let { m -> m.aceptada || m.lista || m.sePuedeAceptar } == true
        val quiere = LinkedHashSet<String>()
        if (PilotoDeMisiones.HISTORIA in colaPrincipal) quiere += PilotoDeMisiones.HISTORIA
        for (id in colaPrincipal) if (id != PilotoDeMisiones.HISTORIA && !automatica(id) && puede(id)) quiere += id
        val agregar = quiere.filter { it !in suCola }
        val quitar = suCola.filter { id ->
            id in espejadas && id !in quiere && (if (id == PilotoDeMisiones.HISTORIA) !historiaTerminada else !haciendola(id))
        }
        return Cambio(agregar, quitar)
    }
}
