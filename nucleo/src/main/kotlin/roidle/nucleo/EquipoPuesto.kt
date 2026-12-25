package roidle.nucleo

/**
 * Todo lo que lleva puesto un personaje en una línea, para el informe que se comparte (v1.337, Angel: «añade el equipo completo al
 * informe»): cada ranura con su pieza, su refino, sus cartas y los encajes libres; lo que queda vacío, y lo que suma el refino. Las runas
 * van en su propia línea.
 */
object EquipoPuesto {
    /** Las ranuras que cuentan (sin lo visual), en el orden de [Ranura]. */
    private val RANURAS = listOf(0x02L, 0x20L, 0x10L, 0x04L, 0x40L, 0x100L, 0x200L, 0x01L, 0x08L, 0x80L)
    private val TODAS = RANURAS.fold(Municion.RANURA.toLong()) { a, b -> a or b }

    /**
     * «Arma: Laúd oriental +8 [Carta X; 1 encaje libre] · … · vacío: Cabeza (medio) · el refino suma…». Lo que se refina lleva siempre su «+»
     * (también +0); lo que no, sin él. Vacío si todavía no llegó la mochila.
     */
    fun texto(mochila: List<EnMochila>, datos: DatosDelJuego): String {
        if (mochila.isEmpty()) return ""
        // La munición, solo de quien la usa (v1.355): el juego marca como puestas todas las que lleva cualquiera, también un Monje o un Sacerdote.
        val arma = mochila.firstOrNull { it.puesto and 0x02L != 0L }?.let { datos.objeto(it.itemId)?.equipo?.armaTipo }.orEmpty()
        val cuentan = if (Municion.familia(arma) != null) TODAS else TODAS and Municion.RANURA.toLong().inv()
        val puestas = mochila.filter { it.puesto and cuentan != 0L }.sortedBy { Ranura.orden(it.puesto) }
        if (puestas.isEmpty()) return "nada puesto"
        val vacias = RANURAS.filter { r -> puestas.none { it.puesto and r != 0L } }.map { Ranura.nombre(it) }
        return (puestas.map { "${ranura(it, datos)}: ${pieza(it, datos)}" } +
            listOfNotNull(vacias.takeIf { it.isNotEmpty() }?.let { "vacío: " + it.joinToString(", ") }, refino(puestas, datos))).joinToString(" · ")
    }

    private fun esArma(o: EnMochila, datos: DatosDelJuego) = datos.objeto(o.itemId)?.equipo?.grupo == "Weapon"

    private fun ranura(o: EnMochila, datos: DatosDelJuego): String =
        if (o.puesto and 0x22L == 0x20L && esArma(o, datos)) "Arma (izquierda)" else Ranura.nombre(o.puesto)

    private fun pieza(o: EnMochila, datos: DatosDelJuego): String {
        val obj = datos.objeto(o.itemId)
        val e = obj?.equipo
        val nombre = obj?.nombre ?: "objeto ${o.itemId}"
        if (o.puesto and Municion.RANURA.toLong() != 0L) return "$nombre ×${"%,d".format(o.cantidad)}"
        // Lo forjado no lleva cartas: sus cuatro palabras son la firma (v1.318), y el cliente no le muestra huecos (v1.347).
        val cartas = o.cartasConEfecto.map { datos.objeto(it)?.nombre ?: "carta $it" }
        val libres = if (o.firmada) 0 else ((e?.huecos ?: 0) - cartas.size).coerceAtLeast(0)
        val encajes = listOfNotNull(cartas.takeIf { it.isNotEmpty() }?.joinToString(", "),
            if (libres > 0) "$libres encaje${if (libres > 1) "s" else ""} libre${if (libres > 1) "s" else ""}" else null).joinToString("; ")
        return nombre + (if (o.refino > 0 || e?.refinable == true) " +${o.refino}" else "") + (if (encajes.isEmpty()) "" else " [$encajes]") +
            (if (o.danada) " (rota)" else "") + (CartasQuePierden.aviso(o, datos)?.let { " ($it)" } ?: "")
    }

    /** Lo que suma el refino de lo puesto (motor del juego): el ATQ y el MATQ del arma, y 0,7 de DEF por nivel de lo demás. */
    private fun refino(puestas: List<EnMochila>, datos: DatosDelJuego): String? {
        val partes = ArrayList<String>()
        puestas.firstOrNull { it.puesto and 0x02L != 0L && it.refino > 0 }?.let { a ->
            val e = datos.objeto(a.itemId)?.equipo ?: return@let
            val fijo = a.refino * Luchador.refinoArma(e.nivel)
            if (e.grupo != "Weapon" || fijo <= 0) return@let
            val sobre = Luchador.topeSobreRefino(e.nivel, a.refino)
            val (min, max) = Luchador.matkDeRefino(e.armaTipo, e.nivel, a.refino)
            partes += "ATQ +$fijo" + (if (sobre > 0) " (y de 1 a $sobre más al azar en cada golpe)" else "")
            if (max > 0) partes += "MATQ +$min" + (if (max > min) " a +$max" else "")
        }
        val niveles = puestas.filter { datos.objeto(it.itemId)?.equipo?.grupo == "Armor" }.sumOf { it.refino }
        if (niveles > 0) partes += "DEF +${(niveles * 70 + 50) / 100}"
        return partes.takeIf { it.isNotEmpty() }?.let { "el refino suma " + it.joinToString(", ") }
    }
}
