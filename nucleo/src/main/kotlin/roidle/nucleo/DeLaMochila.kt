package roidle.nucleo

/**
 * Ponerse ya lo que está en la mochila y rinde más que lo puesto: el equipo del Eden que dan los cursos, la pieza de la build que
 * cayó o se compró, el arma que el cálculo de EXP por hora ya eligió. Ponérselo no mueve al personaje ni interrumpe la caza, así
 * que va en paralelo con las misiones, el pase o lo que esté haciendo (antes esperaba la vuelta del autopiloto y se posponía con
 * cada cambio de mapa, viaje, HP bajo o compañero ocupado). Lógica pura: el servicio la consulta cada pocos segundos.
 */
object DeLaMochila {
    /**
     * Lo que hay que ponerse: el índice en la mochila, dónde (máscara), el objeto y por qué. [soloAqui] (v1.356): el arma que solo conviene en este
     * mapa ([DirectorDeEquipo.Plan.soloEn]); la que quita vuelve al salir de él, sin esperar ([RecienQuitadas]).
     */
    data class Ponerse(val indice: Int, val donde: Int, val objeto: Int, val texto: String, val soloAqui: Boolean = false)

    /**
     * La primera pieza que conviene ponerse ahora, o null. [recientes] (objeto, ranura) dice si ya se intentó hace poco (no se
     * repite mientras el servidor contesta, ni se pone otra de su conjunto: v1.370). Primero la revisión de la build (armadura, cascos, capa, calzado, escudo y
     * accesorios, con lo que no es de la build pero rinde más); después el arma de [plan] (del autopiloto) si ese plan es de algo
     * de la mochila y sigue valiendo con lo que lleva puesto ([firmaSinMapa]), aunque haya cambiado de mapa. [fijas] (v1.236): las ranuras
     * (máscara) de lo que lleva puesto por el mapa donde caza ([EquipoDelMapa]); la revisión no las cambia mientras siga en ese mapa.
     * [mapa] (v1.356): un arma que solo conviene en su mapa ([DirectorDeEquipo.Plan.soloEn]) no se pone en otro. [todaviaNo] (v1.356): la pieza que la
     * app le quitó hace poco ([RecienQuitadas]); se pasa a la siguiente.
     */
    fun siguiente(build: Build?, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego, zeny: Long, reserva: Long,
                  refinoPosible: Boolean, plan: DirectorDeEquipo.Plan?, firmaSinMapa: String, recientes: (Int, Int) -> Boolean): Ponerse? =
        siguiente(build, nivel, clase, mochila, datos, zeny, reserva, refinoPosible, plan, firmaSinMapa, 0, recientes = recientes)

    /** [siguiente] sin cambiar las ranuras [fijas] (máscara; v1.236). */
    fun siguiente(build: Build?, nivel: Int, clase: String?, mochila: List<EnMochila>, datos: DatosDelJuego, zeny: Long, reserva: Long,
                  refinoPosible: Boolean, plan: DirectorDeEquipo.Plan?, firmaSinMapa: String, fijas: Int,
                  mapa: String = "", todaviaNo: (EnMochila) -> Boolean = { false }, recientes: (Int, Int) -> Boolean): Ponerse? {
        if (mochila.isEmpty()) return null
        val lineas = EquipoDeBuild.revisar(build, nivel, clase, mochila, datos, zeny, reserva, refinoPosible)?.lineas
        /** Si esa pieza de la mochila se puede poner ahora: sigue ahí, la app no se la quitó hace poco y su lugar no está fijo por el mapa. */
        fun sePuede(l: EquipoDeBuild.Linea) = mochila.any { o -> o.indice == l.indice && o.itemId == l.objeto && !o.equipado && !todaviaNo(o) } &&
            ((l.ponerEn.takeIf { r -> r != 0 } ?: datos.objeto(l.objeto)?.equipo?.donde ?: l.ranura.mascara) and fijas) == 0
        // Las piezas de un conjunto entero (v1.368; [EquipoDeBuild.Linea.conConjunto]) van todas o ninguna: si una no se puede poner, o uno de sus
        // lugares está fijo por el mapa, no se pone las demás (a medias no da su bono y pierde lo que llevaba). Tampoco mientras una que ya se pidió
        // sigue en la mochila ([recientes], v1.370): el servidor todavía no contesta o dijo que no. Antes se ponía la siguiente sola, y con la primera
        // rechazada (tras tres negativas seguidas se espera horas) el conjunto quedaba a medias, y lo que llevaba no volvía en 24 h ([RecienQuitadas]).
        // Puesta la primera, siguen las otras.
        val sinArmar = lineas.orEmpty().filter { it.conConjunto != 0 && it.estado == EquipoDeBuild.Estado.EN_MOCHILA && it.indice != null &&
            (!sePuede(it) || recientes(it.objeto, it.ponerEn) || it.conConjunto and fijas != 0) }.map { it.conConjunto }.toSet()
        lineas
            ?.firstOrNull { it.estado == EquipoDeBuild.Estado.EN_MOCHILA && it.indice != null && !recientes(it.objeto, it.ponerEn) && sePuede(it) &&
                it.conConjunto !in sinArmar }
            ?.let { l ->
                val donde = l.ponerEn.takeIf { it != 0 } ?: datos.objeto(l.objeto)?.equipo?.donde ?: return@let null
                return Ponerse(l.indice!!, donde, l.objeto, l.texto)
            }
        val p = plan ?: return null
        val ind = p.indice ?: return null
        // Las piezas de la build ya las vio la revisión de arriba; aquí, el arma (la genérica o la que pide la build para su papel).
        if (p.deLaBuild && !p.cambioDeBuild) return null
        if (p.firmaSinMapa.isBlank() || p.firmaSinMapa != firmaSinMapa || recientes(p.objeto.id, p.ponerEn)) return null
        if (p.soloEn.isNotBlank() && p.soloEn != mapa) return null
        if (mochila.none { it.indice == ind && it.itemId == p.objeto.id && !it.equipado }) return null
        val e = p.objeto.equipo ?: return null
        if (!DirectorDeEquipo.claseValida(e, clase, nivel)) return null
        if (!p.deLaBuild && !DirectorDeEquipo.reemplazoSeguro(p.objeto, mochila, datos, ind, p.cambioDeBuild)) return null
        return Ponerse(ind, p.ponerEn.takeIf { it != 0 } ?: e.donde, p.objeto.id, p.razon, p.soloEn.isNotBlank())
    }
}
