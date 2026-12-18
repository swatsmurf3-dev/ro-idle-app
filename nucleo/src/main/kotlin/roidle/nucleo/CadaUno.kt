package roidle.nucleo

/**
 * Cómo juegan tus cuentas (v1.268). [JUNTOS]: en el grupo del juego, siguiendo al líder (lo de siempre; un acompañante marcado «Por su
 * cuenta» juega solo). [CADA_UNO]: se conectan todas y cada una juega por su cuenta, sin grupo: su mapa, sus misiones, su tienda. [SOLO_PRINCIPAL]:
 * solo la principal (los acompañantes no se conectan).
 */
enum class ModoDeJuego(val texto: String) {
    JUNTOS("Juntos en grupo"),
    CADA_UNO("Cada uno por su cuenta"),
    SOLO_PRINCIPAL("Solo la principal"),
}

/** Quién juega por su cuenta (v1.268). */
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
 * El mapa de un personaje que juega por su cuenta (v1.268): lo mismo que el autopiloto con la principal sola (lo que rinde según el motor:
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
