package roidle.nucleo

/**
 * La Historia y las misiones de cada acompañante, hechas con todo el grupo (v1.264). Antes la Historia de los acompañantes no avanzaba
 * nunca (el piloto solo hacía la de la principal) y sus misiones quedaban para hacerlas a mano: solo sus cursos del Eden y sus pruebas de
 * clase se cazaban con el grupo.
 *
 * Cada acompañante tiene su propio [PilotoDeMisiones]: acepta, entrega, abre y cierra las escenas de su Historia, elige el arma de la
 * recompensa y compra lo suyo. Cuando le toca cazar, [deCaza] lo vuelve una misión de la principal («grupo:ranura:id»): el piloto de la
 * principal lleva al grupo a ese mapa, y el abate de cualquiera en el mismo mapa cuenta para las misiones de todos (wiki «Jogar em
 * grupo»). Nadie caza lo suyo solo. En la cola de la principal cada una va detrás de la misma de ella ([insertar]) y, tras cada paso de su
 * Historia, la de la principal cede el turno a las de ellos ([turnoDeLaHistoria]).
 */
object MisionesDelGrupo {
    /** Un paso de la Historia de un acompañante, en el piloto de la principal. */
    const val HISTORIA = "historia-grupo"
    /** Una misión de un acompañante, en el piloto de la principal. */
    const val MISION = "mision-grupo"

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

    /**
     * La principal recibió un paso de su Historia: la suya pasa detrás de las de los acompañantes que el grupo tiene para cazar. Así les toca
     * a ellos (la de la principal siempre tiene un paso más y no les dejaba turno) y la de cada uno vuelve detrás de la de ella al cambiar
     * de paso: por turnos, un paso cada uno. true si cambió el orden.
     */
    fun turnoDeLaHistoria(cola: MutableList<String>): Boolean {
        val l = cola.toList()
        val i = l.indexOf(PilotoDeMisiones.HISTORIA)
        if (i < 0) return false
        val ultima = l.indexOfLast { suya(it) == PilotoDeMisiones.HISTORIA }
        if (ultima < i) return false
        // La pantalla puede cambiar la cola en el medio: si ya no está (la vaciaste), nada; si ya no cabe ahí, al final (no se pierde).
        if (!cola.remove(PilotoDeMisiones.HISTORIA)) return false
        try { cola.add(ultima, PilotoDeMisiones.HISTORIA) } catch (_: IndexOutOfBoundsException) { cola.add(PilotoDeMisiones.HISTORIA) }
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
