package roidle.nucleo

/**
 * Lo que valen para un personaje las runas de una pieza que todavía no cayó (v1.340). Todo equipo que cae de un monstruo trae de 1 a 4 runas:
 * un Anillo de plata, que no da nada, puede rendir más que el Cinturón [1] de la tienda, y llena una ranura vacía. El juego no publica qué tan
 * seguido sale cada una; la app anota las de cada pieza que recoge ([RegistroDeRunas]) y con esas se cuenta: lo que vale la pieza del medio
 * (la mitad de las que caen rinden más, la otra mitad menos). Sin bastantes anotadas ([MINIMO_PIEZAS]), lo menos que se puede esperar: dos
 * runas comunes, cualquiera de las que salen, con el valor del medio de la wiki.
 */
object RunasQueCaen {
    /** Lo anotado (la app pone el suyo al arrancar). */
    @Volatile var registro: RegistroDeRunas? = null
    /** Con menos piezas anotadas, la del medio todavía se mueve mucho. */
    const val MINIMO_PIEZAS = 40
    /** Las últimas que se miran: alcanzan, y si el juego cambia lo que sale, se nota pronto. */
    const val ULTIMAS = 600

    /** Las que salen en una pieza que no es un arma (el ATQ mágico solo sale en armas), Comunes, con el valor del medio de la wiki. */
    private val COMUNES = listOf(Runa(1, 20, 0), Runa(2, 8, 0), Runa(17, 2, 0), Runa(20, 2, 0), Runa(18, 2, 0), Runa(22, 2, 0), Runa(24, 1, 0),
        Runa(12, 8, 0), Runa(10, 2, 0), Runa(172, 2, 0), Runa(170, 2, 0), Runa(16, 1, 0))
    private val SIN_DATOS: List<List<Runa>> = COMUNES.flatMap { a -> COMUNES.map { b -> listOf(a, b) } }

    @Volatile private var ultima: Triple<RegistroDeRunas, Int, List<List<Runa>>>? = null

    /** Las runas de las últimas piezas recogidas que no son armas (con ninguna, vacía); con pocas, [SIN_DATOS]. */
    private fun muestras(): List<List<Runa>> {
        val r = registro ?: return SIN_DATOS
        val version = r.version
        ultima?.takeIf { it.first === r && it.second == version }?.let { return it.third }
        val l = r.todas().filter { !it.arma }.takeLast(ULTIMAS).map { it.runas }.takeIf { it.size >= MINIMO_PIEZAS } ?: SIN_DATOS
        ultima = Triple(r, version, l)
        return l
    }

    /** Lo que valen para [perfil] las runas de la pieza del medio de las que caen, en las unidades de [EquipoDeBuild.valor]. */
    fun tipicas(perfil: PerfilDeRunas): Double {
        val v = muestras().map { Runas.valor(it, perfil) }.sorted()
        return if (v.isEmpty()) 0.0 else v[v.size / 2]
    }
}
