package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Las builds completas: equipo por fase y ranura (de la build oficial del juego) y lo que el director hace con él. */
class EquipoDeBuildTest {
    private val datos = DatosDelJuego.delRecurso()
    private fun build(id: String) = datos.builds.first { it.id == id }
    private fun linea(r: EquipoDeBuild.Revision, ranura: RanuraDeBuild) = r.lineas.first { it.ranura == ranura }

    @Test fun `cada build de la app trae el equipo completo de la oficial de su clase`() {
        val sin = datos.builds.filter { it.equipoCompleto.isEmpty() }.map { it.id }
        assertTrue(sin.isEmpty(), "sin equipo completo: $sin")
        val rifle = build("justiceiro-rifle")
        assertEquals("Gunslinger/revolver", rifle.buildOficial)
        assertEquals(3, rifle.equipoCompleto.size)
        for (f in rifle.equipoCompleto) {
            val ranuras = f.piezas.map { it.ranura }.toSet()
            assertTrue(ranuras.containsAll(setOf(RanuraDeBuild.ARRIBA, RanuraDeBuild.MEDIO, RanuraDeBuild.ARMADURA, RanuraDeBuild.CAPA,
                RanuraDeBuild.CALZADO, RanuraDeBuild.ACCESORIO)), "${f.nombre}: $ranuras")
            // El arma es la de su build (rifle), no el revólver de la oficial; la munición la elige la app.
            val arma = f.piezas.first { it.ranura == RanuraDeBuild.ARMA }
            assertEquals("Rifle", datos.objeto(arma.item)?.equipo?.armaTipo, f.nombre)
            assertTrue(f.piezas.none { it.ranura == RanuraDeBuild.MUNICION })
        }
        // Calculada con el motor del juego: su equipo es el suyo (ya no el de la oficial Crusader/fe), con escudo y cartas en cada fase.
        val cruzado = build("templario-crux")
        assertTrue(cruzado.calculada && cruzado.buildOficial == null)
        assertTrue(cruzado.equipoCompleto.all { f -> f.piezas.any { it.ranura == RanuraDeBuild.ESCUDO } })
        assertTrue(cruzado.equipoCompleto.all { f -> f.cartas.isNotEmpty() })
        // Los bonos del juego llegan a cada objeto: Guantes DES +2, Rosario SOR +2 y DEF mágica +5.
        assertEquals(mapOf("des" to 2), datos.objeto(2604)?.bonus)
        assertEquals(2, datos.objeto(2608)?.bonus?.get("sor"))
        assertEquals("DEX +2", EquipoDeBuild.bonosTexto(datos.objeto(2604)))
    }

    @Test fun `un Pistolero de nivel 27 se pone lo de la mochila y compra el resto en la plaza de Prontera`() {
        val rifle = build("justiceiro-rifle")
        val mochila = listOf(
            EnMochila(1, 13152, 4, 1, 34L, 4),      // Ciclón +4 puesto (dos manos)
            EnMochila(2, 2220, 5, 1, 256L, 0),      // Sombrero puesto
            EnMochila(3, 2608, 5, 1, 0L, 0),        // Rosario en la mochila
        )
        val r = assertNotNull(EquipoDeBuild.revisar(rifle, 27, "Gunslinger", mochila, datos))
        assertEquals("Inicio", r.fase.nombre)
        assertEquals(EquipoDeBuild.Estado.PUESTO, linea(r, RanuraDeBuild.ARMA).estado)
        assertEquals(EquipoDeBuild.Estado.PUESTO, linea(r, RanuraDeBuild.ARRIBA).estado)
        val armadura = linea(r, RanuraDeBuild.ARMADURA)
        assertEquals(EquipoDeBuild.Estado.COMPRAR, armadura.estado)
        assertEquals(2339, armadura.objeto); assertEquals(2000, armadura.precio)
        assertEquals("prontera", armadura.tienda?.mapa)
        assertEquals(EquipoDeBuild.Estado.COMPRAR, linea(r, RanuraDeBuild.CAPA).estado)
        assertEquals(EquipoDeBuild.Estado.COMPRAR, linea(r, RanuraDeBuild.CALZADO).estado)
        assertEquals(EquipoDeBuild.Estado.COMPRAR, linea(r, RanuraDeBuild.MEDIO).estado)
        val acc = linea(r, RanuraDeBuild.ACCESORIO)
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, acc.estado)
        assertEquals(2608, acc.objeto); assertEquals(3, acc.indice); assertEquals(RanuraDeBuild.ACCESORIO_2, acc.ponerEn)
        // Primero lo gratis: ponerse el Rosario en la ranura de accesorio libre.
        val plan = assertNotNull(DirectorDeEquipo.planDeLaBuild("Nimbe", "f", r, 100_000, 25_000, datos))
        assertEquals(3, plan.indice); assertEquals(RanuraDeBuild.ACCESORIO_2, plan.ponerEn); assertTrue(plan.deLaBuild)
        assertEquals(0, plan.total)
    }

    @Test fun `las compras de la build van en un viaje, ranuras vacías y lo barato primero, sin pasar del tope`() {
        val rifle = build("justiceiro-rifle")
        val mochila = listOf(EnMochila(1, 13152, 4, 1, 34L, 4), EnMochila(2, 2220, 5, 1, 256L, 0))
        val r = assertNotNull(EquipoDeBuild.revisar(rifle, 27, "Gunslinger", mochila, datos))
        val plan = assertNotNull(DirectorDeEquipo.planDeLaBuild("Nimbe", "f", r, 100_000, 25_000, datos))
        assertNull(plan.indice)
        val ids = listOf(plan.objeto.id) + plan.lote.map { it.objeto.id }
        // Sandalias 800, Roupa de Bajo 2.000, Capucha 2.000 y Rosario 30.000: 34.800 (el Cuatro-Ojos de 40.000 ya no cabe en el 60 %).
        // v1.224: sin la Carta Zerom, el Rosario (rinde 3,5) y no el Cinturón [1] de 40.000, que sin su carta rinde 0,5.
        assertEquals(listOf(2401, 2339, 2501, 2608), ids)
        assertEquals(34_800, plan.total)
        assertTrue(plan.total <= 60_000)
        assertTrue(plan.tienda!!.mapa == "prontera")
        // Con poco zeny, solo lo que cabe sin tocar la reserva.
        val poco = assertNotNull(DirectorDeEquipo.planDeLaBuild("Nimbe", "f", r, 6_000, 1_500, datos))
        assertEquals(listOf(2401, 2339), listOf(poco.objeto.id) + poco.lote.map { it.objeto.id })
    }

    @Test fun `no cambia una pieza con cartas ni una de fuera de la build que rinde más`() {
        val rifle = build("justiceiro-rifle")
        // Armadura con carta (fuera de la build): se queda.
        val conCarta = listOf(EnMochila(1, 13152, 4, 1, 34L, 0), EnMochila(2, 2302, 5, 1, 16L, 0, listOf(4031, 0, 0, 0)))
        val r1 = assertNotNull(EquipoDeBuild.revisar(rifle, 27, "Gunslinger", conCarta, datos))
        assertEquals(EquipoDeBuild.Estado.SE_QUEDA, linea(r1, RanuraDeBuild.ARMADURA).estado)
        // Una armadura de más defensa y refinada (fuera de la build): rinde más que la de la build; se queda.
        val mejor = listOf(EnMochila(1, 13152, 4, 1, 34L, 0), EnMochila(2, 2314, 5, 1, 16L, 5))
        val r2 = assertNotNull(EquipoDeBuild.revisar(rifle, 27, "Gunslinger", mejor, datos))
        assertEquals(EquipoDeBuild.Estado.SE_QUEDA, linea(r2, RanuraDeBuild.ARMADURA).estado, linea(r2, RanuraDeBuild.ARMADURA).texto)
    }

    @Test fun `con arma de dos manos no pide escudo, y con una de una mano sí`() {
        val cruzado = build("templario-crux")
        val dosManos = listOf(EnMochila(1, 1157, 4, 1, 34L, 0))
        val r1 = assertNotNull(EquipoDeBuild.revisar(cruzado, 30, "Crusader", dosManos, datos))
        assertEquals(EquipoDeBuild.Estado.SE_QUEDA, linea(r1, RanuraDeBuild.ESCUDO).estado)
        val unaMano = listOf(EnMochila(1, 1122, 4, 1, 2L, 0))
        val r2 = assertNotNull(EquipoDeBuild.revisar(cruzado, 30, "Crusader", unaMano, datos))
        assertTrue(linea(r2, RanuraDeBuild.ESCUDO).estado in setOf(EquipoDeBuild.Estado.COMPRAR, EquipoDeBuild.Estado.CAE, EquipoDeBuild.Estado.OTRA_FUENTE))
    }

    @Test fun `lo que solo cae de monstruos queda de objetivo con dónde cae, y lo que pide más nivel lo dice`() {
        val rifle = build("justiceiro-rifle")
        // Nivel 45 (fase Medio): Manzana de Guilherme Tell (DES +3) solo cae del Esqueleto Arquero.
        val r = assertNotNull(EquipoDeBuild.revisar(rifle, 45, "Gunslinger", listOf(EnMochila(1, 13152, 4, 1, 34L, 0)), datos))
        assertEquals("Medio", r.fase.nombre)
        val arriba = linea(r, RanuraDeBuild.ARRIBA)
        // La principal (Manzana) no se vende: queda la alternativa de tienda (Turbante) o el objetivo de drop.
        assertTrue(arriba.estado in setOf(EquipoDeBuild.Estado.COMPRAR, EquipoDeBuild.Estado.CAE), arriba.texto)
        assertTrue(r.cartas.isNotEmpty())
        assertTrue(r.cartas.all { "Carta" in it || it.contains(":") })
        // Nivel 10: el Cinturón (nivel 25) y el Rosario (nivel 20) todavía no: lo dice.
        val r10 = assertNotNull(EquipoDeBuild.revisar(rifle, 10, "Gunslinger", listOf(EnMochila(1, 13100, 4, 1, 34L, 0)), datos))
        assertEquals(EquipoDeBuild.Estado.PIDE_NIVEL, linea(r10, RanuraDeBuild.ACCESORIO).estado)
    }

    @Test fun `lo de la build en la mochila se lo pone DeLaMochila y el plan del director queda para comprar`() {
        val rifle = build("justiceiro-rifle")
        val mochila = listOf(EnMochila(1, 13152, 4, 1, 34L, 4), EnMochila(2, 2220, 5, 1, 256L, 0), EnMochila(3, 2608, 5, 1, 0L, 0))
        val yo = Luchador(27, Atributos(1, 1, 4, 20, 50, 1), 1200, 60, 120, 16, "Rifle", 2, 1, 4, 77, 28, 1.0, 900, true, "prueba", clase = "Gunslinger")
        val inf = DirectorDeEquipo.evaluar("Nimbe", yo, "Gunslinger", rifle, false, "pay_fild01", mochila, datos, null,
            100_000, 0, 10.0, 5, emptySet(), Pociones.de(emptyList(), datos), 1.0, null, 100)
        assertNotNull(inf.build)
        // v1.168: el plan ya no es el Rosario de la mochila (si el servidor no lo dejaba poner, el plan se quedaba en él y ese
        // personaje no compraba nada): es lo que falta comprar de la build.
        val plan = assertNotNull(inf.plan)
        assertTrue(plan.deLaBuild); assertNull(plan.indice); assertTrue(plan.objeto.id != 2608, plan.razon)
        // El Rosario se lo pone DeLaMochila en el momento.
        val p = assertNotNull(DeLaMochila.siguiente(rifle, 27, "Gunslinger", mochila, datos, 100_000, 25_000, true, inf.plan, "", { _, _ -> false }))
        assertEquals(2608, p.objeto)
        assertTrue(inf.notas.any { it.startsWith("Build ") }, inf.notas.joinToString("\n"))
    }
}
