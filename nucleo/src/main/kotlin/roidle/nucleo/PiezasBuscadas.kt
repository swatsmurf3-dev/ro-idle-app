package roidle.nucleo

/**
 * Las piezas que busca una salida de «Farmear el equipo» y cuántas tenía su dueño de cada una al elegirla (v1.356). En cuanto le llega otra, se
 * vuelve a elegir: la salida se elegía solo cada 15 minutos y seguían buscando la que ya había caído (Angel, con la v307: «el manto de vali ya le
 * cayó a GrinSluner desde hace rato y siguen cazando buscando ese item»; en esos minutos le cayó el segundo).
 *
 * Se cuentan, y no se mira solo si la tiene: de un accesorio puede buscar el segundo.
 */
class PiezasBuscadas(piezas: List<PlanDeFarmeo.Pieza>, integrantes: List<PlanDeFarmeo.Integrante>) {
    private val habia: List<Pair<PlanDeFarmeo.Pieza, Int>> = piezas.distinctBy { PiezasEmpezadas.clave(it.quien) to it.itemId }.mapNotNull { p ->
        integrantes.firstOrNull { PiezasEmpezadas.clave(it.nombre) == PiezasEmpezadas.clave(p.quien) }?.let { p to cuantas(it.mochila, p.itemId) }
    }

    /** Las que ya le cayeron a su dueño, con lo que lleva cada uno ahora ([mochilaDe]; null o vacía = no se sabe, como al reconectar). */
    fun cayeron(mochilaDe: (quien: String) -> List<EnMochila>?): List<PlanDeFarmeo.Pieza> =
        habia.filter { (p, n) -> mochilaDe(p.quien)?.let { cuantas(it, p.itemId) > n } == true }.map { it.first }

    companion object {
        private fun cuantas(mochila: List<EnMochila>, item: Int) = mochila.filter { it.itemId == item }.sumOf { it.cantidad }

        /** Lo que va al registro: «Manto de Vali ya le cayó a GrinSluner: elijo qué buscar ahora.» */
        fun texto(cayeron: List<PlanDeFarmeo.Pieza>): String =
            cayeron.joinToString(" y ") { "${it.nombre} ya le cayó a ${it.quien}" } + ": elijo qué buscar ahora."
    }
}
