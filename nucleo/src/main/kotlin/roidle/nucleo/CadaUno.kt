package roidle.nucleo

/**
 * Cómo juegan tus cuentas (v1.269). [JUNTOS]: en el grupo del juego, siguiendo al líder (lo de siempre; un acompañante marcado «Por su
 * cuenta» juega solo). [CADA_UNO]: se conectan todas y cada una juega por su cuenta, sin grupo: su mapa, sus misiones, su tienda. [SOLO_PRINCIPAL]:
 * solo la principal (los acompañantes no se conectan).
 */
enum class ModoDeJuego(val texto: String) {
    JUNTOS("Juntos en grupo"),
    CADA_UNO("Cada uno por su cuenta"),
    SOLO_PRINCIPAL("Solo la principal"),
}

/** Quién juega por su cuenta (v1.269). */
object CadaUno {
    /** El modo con lo guardado: el grupo encendido manda; apagado, [independientes] dice si igual se conectan los acompañantes. */
    fun modo(grupoActivo: Boolean, independientes: Boolean): ModoDeJuego = when {
        grupoActivo -> ModoDeJuego.JUNTOS
        independientes -> ModoDeJuego.CADA_UNO
        else -> ModoDeJuego.SOLO_PRINCIPAL
    }

    /** Si se conectan los acompañantes guardados. */
    fun conectar(modo: ModoDeJuego): Boolean = modo != ModoDeJuego.SOLO_PRINCIPAL

    /** Si un acompañante juega por su cuenta: todos con [ModoDeJuego.CADA_UNO]; con [ModoDeJuego.JUNTOS], el que marcaste ([marcado]). */
    fun porSuCuenta(modo: ModoDeJuego, marcado: Boolean): Boolean =
        modo == ModoDeJuego.CADA_UNO || (modo == ModoDeJuego.JUNTOS && marcado)
}

/**
 * Tu grupo (v1.280, Ajustes › Tu grupo; Angel: «no puedo seleccionar quiénes pueden hacer grupo y quiénes serían independientes»): cada cuenta
 * en una fila con su lugar. Con «Juntos en grupo», la principal lo lidera (es la que elige el mapa) y cada acompañante va con el grupo o por su
 * cuenta (su interruptor, el mismo «Por su cuenta» de su ficha). Con «Cada uno por su cuenta», poner a uno en el grupo pasa a «Juntos» con los
 * demás por su cuenta: así se arma un grupo con algunos y el resto sigue solo. Con «Solo la principal» los acompañantes no se conectan.
 */
object TuGrupo {
    enum class Lugar(val texto: String) {
        LIDER("Líder"), EN_EL_GRUPO("En el grupo"), POR_SU_CUENTA("Por su cuenta"), NO_SE_CONECTA("No se conecta"),
    }

    /** Un acompañante guardado: su nombre (vacío si todavía no se sabe), su ranura y si lo marcaste «Por su cuenta». */
    data class Acompanante(val nombre: String, val ranura: Int, val marcado: Boolean)

    /** Una fila: [ranura] null es la principal; [sePuedeCambiar], si su interruptor cambia algo. */
    data class Fila(val nombre: String, val ranura: Int?, val lugar: Lugar, val sePuedeCambiar: Boolean)

    fun filas(modo: ModoDeJuego, principal: String, acompanantes: List<Acompanante>): List<Fila> {
        val arriba = Fila(principal, null, when (modo) {
            ModoDeJuego.JUNTOS -> Lugar.LIDER
            ModoDeJuego.CADA_UNO -> Lugar.POR_SU_CUENTA
            ModoDeJuego.SOLO_PRINCIPAL -> Lugar.POR_SU_CUENTA
        }, false)
        return listOf(arriba) + acompanantes.sortedBy { it.ranura }.map { a ->
            when (modo) {
                ModoDeJuego.JUNTOS -> Fila(a.nombre, a.ranura, if (a.marcado) Lugar.POR_SU_CUENTA else Lugar.EN_EL_GRUPO, true)
                ModoDeJuego.CADA_UNO -> Fila(a.nombre, a.ranura, Lugar.POR_SU_CUENTA, true)
                ModoDeJuego.SOLO_PRINCIPAL -> Fila(a.nombre, a.ranura, Lugar.NO_SE_CONECTA, false)
            }
        }
    }

    /** Cuántos van en el grupo (el líder incluido). */
    fun enElGrupo(filas: List<Fila>): Int = filas.count { it.lugar == Lugar.LIDER || it.lugar == Lugar.EN_EL_GRUPO }

    /** «3 en el grupo · 1 por su cuenta», «Cada uno por su cuenta», «Solo tu principal». */
    fun resumen(filas: List<Fila>): String {
        val grupo = enElGrupo(filas)
        val solos = filas.count { it.lugar == Lugar.POR_SU_CUENTA }
        if (grupo == 0) return if (filas.any { it.lugar == Lugar.NO_SE_CONECTA }) "Solo tu principal" else "Cada uno por su cuenta"
        return listOfNotNull("$grupo en el grupo", if (solos > 0) "$solos por su cuenta" else null).joinToString(" · ")
    }

    /** Lo que queda al tocar un interruptor: el modo y las ranuras marcadas «Por su cuenta». */
    data class Cambio(val modo: ModoDeJuego, val marcados: Set<Int>)

    /**
     * El interruptor de [ranura] ([enGrupo]: lo pusiste en el grupo). [marcados]: las ranuras marcadas «Por su cuenta»; [todas], las de tus
     * acompañantes guardados. Con «Cada uno por su cuenta», ponerlo en el grupo pasa a «Juntos» con todos los demás marcados (siguen solos);
     * con «Solo la principal» no cambia nada (no se conectan).
     */
    fun alCambiar(modo: ModoDeJuego, marcados: Set<Int>, todas: Set<Int>, ranura: Int, enGrupo: Boolean): Cambio = when (modo) {
        ModoDeJuego.JUNTOS -> Cambio(modo, if (enGrupo) marcados - ranura else marcados + ranura)
        ModoDeJuego.CADA_UNO -> if (enGrupo) Cambio(ModoDeJuego.JUNTOS, todas - ranura) else Cambio(modo, marcados)
        ModoDeJuego.SOLO_PRINCIPAL -> Cambio(modo, marcados)
    }
}

/**
 * El mapa de un personaje que juega por su cuenta (v1.269): lo mismo que el autopiloto con la principal sola (lo que rinde según el motor:
 * el zeny más la décima parte de la EXP, o la EXP si tiene un bono de EXP para aprovechar; sin los mapas de riesgo ni los que matan más de lo
 * que se tolera) y no cambia por menos del 15 % (si no, iría y vendría). Sin las medidas de la principal (son de ella): lo calculado. Y con
 * tus otros personajes: un mapa donde ya caza otro de los tuyos cuenta un 20 % menos por cada uno (se reparten los monstruos del canal), así
 * no van todos al mismo.
 */
object MapaPropio {
    /** Un mapa posible: lo que vale ([BonoDeExp.valorDelMapa]) y cuántas veces se espera morir por hora ahí. */
    data class Candidato(val mapa: String, val valor: Double, val muertesHora: Double = 0.0)

    /** Lo que se descuenta por cada uno de tus otros personajes que ya caza en el mapa. */
    const val POR_CADA_OTRO = 0.25

    /** Lo que vale un mapa con [otros] de tus personajes cazando ahí. */
    fun compartido(valor: Double, otros: Int): Double = valor / (1.0 + POR_CADA_OTRO * otros.coerceAtLeast(0))

    /** Lo calculado, sin duda: así no «prueba» mapas como la principal (que mide lo suyo). */
    private val SIN_DUDA = MemoriaDeMapas.Creencia(1.0, 0.0, 2)

    /**
     * El mapa para él entre [candidatos], estando en [actual] (null o una ciudad: el mejor). [otrosMios]: cuántos de tus otros personajes
     * cazan en cada mapa (sin él). Null si no hay ninguno que convenga.
     */
    fun elegir(candidatos: List<Candidato>, actual: String?, otrosMios: Map<String, Int> = emptyMap(), margenCambio: Double = 0.15): EleccionDeMapa.Decision? =
        EleccionDeMapa.decidir(candidatos.map { c ->
            val n = otrosMios[c.mapa] ?: 0
            EleccionDeMapa.Opcion(c.mapa, compartido(c.valor, n), SIN_DUDA, n, c.muertesHora)
        }, actual?.takeIf { it.isNotBlank() }, margenCambio)
}
