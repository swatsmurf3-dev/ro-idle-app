package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.177: la misión de la principal cuyo mapa no abre para el de menor nivel del grupo se caza en otro mapa donde vive el mismo
 * monstruo y que abre para todos. Antes se iba al de la misión: el sacerdote atrasado no entraba, se quedaba parado y sin EXP.
 */
class MapaParaTodosTest {
    private fun mapa(id: String, abre: Int, medio: Double, vararg mobs: Int) =
        MapaDelCatalogo(id, id, "", abre, abre, medio, abre + 10, mobs.map { MonstruoDelMapa(it, "m$it", listOf(it + 5000)) }, 100.0, 100.0, false)
    private val catalogo = Catalogo(listOf(mapa("alto", 65, 70.0, 1023), mapa("bajo", 40, 45.0, 1023, 1024), mapa("otro", 30, 35.0, 1099)),
        0, emptyList(), emptyMap(), null, null)

    private fun mision(actual: Long) = Mision("eden-70", "Curso 70", "", "eden", "em-andamento", true, false, true, false, 0, "", null,
        listOf(Objetivo("matar-1023", "Caçar 60 Orc", actual, 60, "alto", "Alto", null, mob = 1023)), emptyList())
    private fun lista(actual: Long) = ListaDeMisiones(listOf(mision(actual)), null, 0)

    @Test fun `si su mapa no abre para el de menor nivel, caza en otro con el mismo monstruo que abre para todos`() {
        val p = PilotoDeMisiones().apply { agregar("eden-70"); nivelPersonaje = 58 }
        val paso = p.decidir(lista(5), catalogo, "prontera", ahora = 1_000L) as PasoPiloto.Cazar
        assertEquals("bajo", paso.mapa)
        // Ahí ignora a los demás monstruos del mapa (no al de la misión).
        assertEquals(listOf(1024), paso.ignorar)
        // Si el mapa sí abre para todos, el de la misión.
        val p2 = PilotoDeMisiones().apply { agregar("eden-70"); nivelPersonaje = 70 }
        assertEquals("alto", (p2.decidir(lista(5), catalogo, "prontera", ahora = 1_000L) as PasoPiloto.Cazar).mapa)
    }

    @Test fun `si en el otro mapa la mision no avanza en 10 min, vuelve al de la mision`() {
        val p = PilotoDeMisiones().apply { agregar("eden-70"); nivelPersonaje = 58 }
        assertEquals("bajo", (p.decidir(lista(5), catalogo, "prontera", ahora = 0L) as PasoPiloto.Cazar).mapa)
        // El viaje no cuenta: el reloj empieza al llegar.
        assertEquals("bajo", (p.decidir(lista(5), catalogo, "prontera", ahora = 20 * 60_000L) as PasoPiloto.Cazar).mapa)
        val llegada = 21 * 60_000L
        assertEquals("bajo", (p.decidir(lista(5), catalogo, "bajo", ahora = llegada) as PasoPiloto.Cazar).mapa)
        // Avanza: sigue ahí aunque pasen más de 10 min desde que llegó.
        assertEquals("bajo", (p.decidir(lista(9), catalogo, "bajo", ahora = llegada + 9 * 60_000L) as PasoPiloto.Cazar).mapa)
        assertEquals("bajo", (p.decidir(lista(9), catalogo, "bajo", ahora = llegada + 15 * 60_000L) as PasoPiloto.Cazar).mapa)
        // Ya no avanza en 10 min: sus abates no cuentan fuera de su mapa; vuelve al de la misión (y no lo vuelve a intentar).
        assertEquals("alto", (p.decidir(lista(9), catalogo, "bajo", ahora = llegada + 20 * 60_000L) as PasoPiloto.Cazar).mapa)
        assertEquals("alto", (p.decidir(lista(9), catalogo, "alto", ahora = llegada + 40 * 60_000L) as PasoPiloto.Cazar).mapa)
    }

    @Test fun `sin otro mapa con su monstruo que abra para todos, el de la mision`() {
        val solo = Catalogo(listOf(mapa("alto", 65, 70.0, 1023), mapa("otro", 30, 35.0, 1099)), 0, emptyList(), emptyMap(), null, null)
        val p = PilotoDeMisiones().apply { agregar("eden-70"); nivelPersonaje = 58 }
        assertTrue((p.decidir(lista(5), solo, "prontera", ahora = 1_000L) as PasoPiloto.Cazar).mapa == "alto")
    }
}
