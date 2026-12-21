package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * v1.318: las cartas de los dos accesorios. Si la fase pide cartas distintas para ellos (el Superaprendiz de magia, del 71 al 99: Carta
 * Siroma y Carta Diablillo), cada una va en un solo accesorio: se cuentan las de los dos. Antes se contaba cada pieza por su lado, y con
 * una segunda Siroma en la mochila iba al otro accesorio y la Diablillo ya no cabía (encajada no sale). Con una sola carta para los dos
 * («Carta Zerom en cada Cinturón»), una en cada uno, como antes.
 */
class CartasDeLosAccesoriosV318Test {
    private val d = DatosDelJuego.delRecurso()
    private val base = d.builds.first { it.id == "cavaleiro-tyr" }
    private val clip = 2607
    private val siroma = 4416
    private val diablillo = 4433
    private val zerom = 4064

    /** Dos Clip [1] (el de la mano 8 y el de la 128) en toda la build, con [cartas] en los accesorios. */
    private fun build(vararg cartas: Int) = base.copy(equipoCompleto = listOf(EquipoDeFase("F", 1, 99,
        listOf(PiezaDeBuild(RanuraDeBuild.ACCESORIO, clip, emptyList(), "prueba"), PiezaDeBuild(RanuraDeBuild.ACCESORIO, clip, emptyList(), "prueba")),
        cartas.map { CartaDeRanura(RanuraDeBuild.ACCESORIO, it, "prueba") })))

    private fun clipEn(indice: Int, mano: Long, vararg cartas: Int) = EnMochila(indice, clip, 5, 1, mano, 0, cartas.toList() + List(4 - cartas.size) { 0 })
    private fun carta(indice: Int, id: Int) = EnMochila(indice, id, 6, 1, 0L, 0)

    @Test
    fun `con cartas distintas para los accesorios, la segunda copia no va al otro`() {
        val b = build(siroma, diablillo)
        val mochila = listOf(clipEn(1, 8L, siroma), clipEn(2, 128L), carta(7, siroma))
        assertNull(Encaje.siguiente(b, 80, mochila, d), "la segunda Siroma iba al otro Clip")
        // Con la Diablillo en la mochila, esa va al otro Clip.
        val p = assertNotNull(Encaje.siguiente(b, 80, mochila + carta(8, diablillo), d))
        assertEquals(diablillo, p.carta); assertEquals(2, p.pieza.indice)
        // Sin ninguna puesta, la primera Siroma sí va (al primero de la build).
        val primera = assertNotNull(Encaje.siguiente(b, 80, listOf(clipEn(1, 8L), clipEn(2, 128L), carta(7, siroma)), d))
        assertEquals(siroma, primera.carta)
    }

    @Test
    fun `con una sola carta para los dos accesorios, una en cada uno`() {
        val b = build(zerom)
        val p = assertNotNull(Encaje.siguiente(b, 80, listOf(clipEn(1, 8L, zerom), clipEn(2, 128L), carta(7, zerom)), d))
        assertEquals(zerom, p.carta); assertEquals(2, p.pieza.indice)
        // Con las dos puestas, nada más.
        assertNull(Encaje.siguiente(b, 80, listOf(clipEn(1, 8L, zerom), clipEn(2, 128L, zerom), carta(7, zerom)), d))
    }
}
