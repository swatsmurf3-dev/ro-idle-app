package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Los cursos del Eden que hace sola y el arma de recompensa que elige para la build (v1.160). */
class RecompensasTest {
    private val datos = DatosDelJuego.delRecurso()
    private fun build(id: String) = datos.builds.first { it.id == id }

    /** Las armas de un curso del Eden, con ids que el catálogo no trae (como las del servidor). */
    private val eden = listOf(900001 to "Arco Valhalla Iniciante", 900002 to "Guitarra I do Grupo Éden", 900003 to "Dicionário I do Grupo Éden",
        900004 to "Maça Valhalla Iniciante", 900005 to "Revólver Valhalla Iniciante", 900006 to "Sabre Valhalla Iniciante", 900007 to "Cajado Valhalla Iniciante")

    @Test fun `reconoce el tipo de arma por su nombre`() {
        assertEquals("Musical", ArmaDeRecompensa.tipoPorNombre("Guitarra I do Grupo Éden"))
        assertEquals("Book", ArmaDeRecompensa.tipoPorNombre("Dicionário I do Grupo Éden"))
        assertEquals("Revolver", ArmaDeRecompensa.tipoPorNombre("Revólver Valhalla Iniciante"))
        assertEquals("Grenade", ArmaDeRecompensa.tipoPorNombre("Lança-granadas II do Grupo Éden"))
        assertEquals("1hSpear", ArmaDeRecompensa.tipoPorNombre("Lança I do Grupo Éden"))
        assertEquals("2hSword", ArmaDeRecompensa.tipoPorNombre("Espada de Duas Mãos do Grupo Éden"))
        assertEquals("Mace", ArmaDeRecompensa.tipoPorNombre("Maza I del Grupo Edén"))
        assertNull(ArmaDeRecompensa.tipoPorNombre("Uniforme do Grupo Éden"))
        // Si el catálogo lo trae, manda el catálogo.
        assertEquals("Musical", ArmaDeRecompensa.tipo(1931, "x", datos))
    }

    @Test fun `elige el arma del tipo de su build en la fase que le toca`() {
        // Bardo al 55: instrumento; Arquero al 30 (su build todavía usa arco): arco.
        assertEquals(900002, ArmaDeRecompensa.elegir(eden, build("bardo-suporte"), 55, datos))
        assertEquals(900001, ArmaDeRecompensa.elegir(eden, build("bardo-suporte"), 30, datos))
        // Sacerdote de apoyo al 65: libro (antes del 65, bastón).
        assertEquals(900003, ArmaDeRecompensa.elegir(eden, build("sacerdote-suporte"), 65, datos))
        assertEquals(900007, ArmaDeRecompensa.elegir(eden, build("sacerdote-suporte"), 50, datos))
        // Caballero de dos manos al 60: no hay espada de dos manos, la de la misma familia (sabre).
        assertEquals(900006, ArmaDeRecompensa.elegir(eden, build("cavaleiro-tyr"), 60, datos))
        // Una sola arma: esa. Sin armas: nada.
        assertEquals(900004, ArmaDeRecompensa.elegir(listOf(900004 to "Maça Valhalla Iniciante"), build("bardo-suporte"), 55, datos))
        assertNull(ArmaDeRecompensa.elegir(emptyList(), build("bardo-suporte"), 55, datos))
        // Ninguna del tipo de la build: la que pueda usar su clase (nunca se queda esperando a que elijas tú).
        assertEquals(1583, ArmaDeRecompensa.elegir(listOf(13423 to "Sabre Valhalla Iniciante", 1583 to "Dicionário I do Grupo Éden"), build("bardo-suporte"), 55, datos, listOf("Priest")))
        kotlin.test.assertNotNull(ArmaDeRecompensa.elegir(eden, null, 55, datos))
    }

    private fun curso(id: String, estado: String, aceptada: Boolean = false, lista: Boolean = false, sugerido: Boolean = false, mapa: String? = "pay_fild04") =
        Mision(id, "Curso $id", "", "eden", estado, aceptada, lista, true, false, 0, "", null,
            listOf(Objetivo("o-$id", "Caçar 20", 0, 20, mapa, null, null, mob = if (mapa != null) 1002 else null)), emptyList(), sugerido = sugerido)

    @Test fun `hace los cursos listos, los en curso y el sugerido si no hay otro`() {
        val l1 = ListaDeMisiones(listOf(curso("a", "disponivel"), curso("b", "disponivel", sugerido = true), curso("c", "disponivel", sugerido = true)), null, 0)
        assertEquals(listOf("b"), PlanDeEden.cola(l1))
        // Con uno en curso no acepta otro; el listo va primero.
        val l2 = ListaDeMisiones(listOf(curso("b", "em-andamento", aceptada = true), curso("d", "em-andamento", aceptada = true, lista = true), curso("c", "disponivel", sugerido = true)), null, 0)
        assertEquals(listOf("d", "b"), PlanDeEden.cola(l2))
        // Sin vaga, no acepta; uno que no se puede cazar (sin mapa ni monstruo ni objeto), no.
        assertEquals(emptyList(), PlanDeEden.cola(ListaDeMisiones(listOf(curso("b", "disponivel", sugerido = true)), 3, 3)))
        assertEquals(emptyList(), PlanDeEden.cola(ListaDeMisiones(listOf(curso("e", "disponivel", sugerido = true, mapa = null)), null, 0)))
        // Lo que no es del Eden no entra.
        assertEquals(emptyList(), PlanDeEden.cola(ListaDeMisiones(listOf(curso("b", "disponivel", sugerido = true).copy(tipo = "tablero")), null, 0)))
    }

    @Test fun `con un curso aceptado que ya cumplio todo y falta que lo marquen listo no acepta otro`() {
        // v1.172: el curso «b» ya no tiene nada que cazar (20/20) y el servidor todavía no lo marca listo: antes en ese rato se
        // aceptaba el sugerido «c» (dos cursos a la vez).
        val cumplido = curso("b", "em-andamento", aceptada = true).let { m -> m.copy(objetivos = m.objetivos.map { it.copy(actual = 20) }) }
        assertEquals(emptyList(), PlanDeEden.cola(ListaDeMisiones(listOf(cumplido, curso("c", "disponivel", sugerido = true)), null, 0)))
        // Ya listo: primero se entrega y después se acepta el sugerido (en ese orden en la cola).
        assertEquals(listOf("b", "c"), PlanDeEden.cola(ListaDeMisiones(listOf(cumplido.copy(lista = true), curso("c", "disponivel", sugerido = true)), null, 0)))
    }
}

/** v1.172: [PilotoDeMisiones.alFrente] le da otro turno ya a una misión que había quedado atrás por esperar. */
class PilotoAlFrenteTest {
    @Test fun `alFrente la pone primera y olvida su espera`() {
        val p = PilotoDeMisiones()
        p.agregar("a"); p.agregar("prueba"); p.agregar("c")
        p.alFrente("prueba")
        assertEquals(listOf("prueba", "a", "c"), p.cola.toList())
        assertEquals("prueba", p.actual)
        kotlin.test.assertFalse(p.esperando("prueba"))
        // Una que no está en la cola no se agrega.
        p.alFrente("otra")
        assertEquals(listOf("prueba", "a", "c"), p.cola.toList())
    }

    @Test fun `alFrente borra la marca de espera de una que solo esperaba`() {
        val p = PilotoDeMisiones()
        p.agregar("prueba")
        // Una misión que no viene en la lista (falta) da una espera: queda marcada.
        p.decidir(ListaDeMisiones(emptyList(), null, 0), null, null, ahora = 1_000L)
        kotlin.test.assertTrue(p.esperando("prueba"))
        // Quedó detrás de otra; alFrente la pone primera y sin la marca.
        p.cola.add(0, "a")
        p.alFrente("prueba")
        kotlin.test.assertFalse(p.esperando("prueba"))
        assertEquals(listOf("prueba", "a"), p.cola.toList())
    }
}

/** El equipo del Eden frente al de la tienda (v1.161): se queda si rinde más; la de la tienda se compra y se refina para superarlo. */
class EdenContraTiendaTest {
    private val datos = DatosDelJuego.delRecurso()
    private fun build(id: String) = datos.builds.first { it.id == id }

    @Test fun `el equipo del Eden esta en el catalogo, no se refina y no se vende`() {
        val armadura = datos.objeto(15031)!!
        assertEquals(7, armadura.equipo?.def); assertEquals(60, armadura.equipo?.nivelMinimo)
        assertEquals(false, armadura.equipo?.refinable); assertEquals(0, armadura.ventaNpc)
        assertEquals(500, armadura.bonus["hp"])
        assertEquals("Book", datos.objeto(1583)?.equipo?.armaTipo)
    }

    @Test fun `la armadura del Eden se queda frente al Manto Sagrado`() {
        val m = listOf(EnMochila(1, 15031, 5, 1, 16L, 0))
        val r = EquipoDeBuild.revisar(build("sacerdote-suporte"), 65, "Priest", m, datos)!!
        val l = r.lineas.first { it.ranura == RanuraDeBuild.ARMADURA }
        assertEquals(EquipoDeBuild.Estado.SE_QUEDA, l.estado, l.texto)
    }

    @Test fun `la de la tienda se compra y se refina si asi supera al Eden`() {
        // Espadachín 20 con las Botas Valhalla de Iniciante (DEF 2 y regeneración de HP y SP, no se refinan); la build pide
        // Sandalias (DEF 1): +3 las superan (v1.169: con la regeneración, +2 ya no).
        val conElunium = listOf(EnMochila(1, 2456, 5, 1, 64L, 0), EnMochila(2, 985, 3, 10, 0L, 0))
        val l = EquipoDeBuild.revisar(build("cavaleiro-tyr"), 20, "Swordman", conElunium, datos)!!.lineas.first { it.ranura == RanuraDeBuild.CALZADO }
        assertEquals(EquipoDeBuild.Estado.COMPRAR, l.estado, l.texto)
        assertEquals(2401, l.objeto); kotlin.test.assertTrue("se refina a +3" in l.texto, l.texto)
        // Sin el material, no compra nada que rinda menos que las del Eden (ni los Zapatos, DEF 2 a secas): se quedan.
        val sin = EquipoDeBuild.revisar(build("cavaleiro-tyr"), 20, "Swordman", listOf(EnMochila(1, 2456, 5, 1, 64L, 0)), datos)!!.lineas.first { it.ranura == RanuraDeBuild.CALZADO }
        assertEquals(EquipoDeBuild.Estado.SE_QUEDA, sin.estado, sin.texto); assertEquals(2456, sin.objeto, sin.texto)
    }
}
