package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.233: el refino arriesgado va primero al arma y a lo definitivo de la build (lo que cambia en una fase siguiente, después; con
 * «Refino: todo por igual», como antes), y lo de la fase siguiente se compra de antemano, a 3 niveles o menos de esa fase, con lo que
 * sobra de lo de la fase de ahora.
 */
class RefinoYAdelantoV233Test {
    private val d = DatosDelJuego.delRecurso()
    private val crux = d.builds.first { it.id == "templario-crux" }

    private companion object {
        const val TSURUGI = 1119; const val BROQUEL = 2103; const val GAFAS = 2224; const val COTA = 2314; const val SOBREPELIZ = 2503
        const val BOTAS = 2405; const val ESCUDO = 2105; const val ARMADURA_METALICA = 2316; const val MANTEAU = 2505
        const val ROSARIO = 2608; const val ELUNIUM = 985
    }

    private var i = 1
    private fun puesta(id: Int, donde: Long, refino: Int = 0) = EnMochila(i++, id, if (donde == 2L) 4 else 5, 1, donde, refino)
    private fun suelta(id: Int, cantidad: Int = 1) = EnMochila(i++, id, if (id == ELUNIUM) 3 else 5, cantidad, 0L, 0)

    /** Redingo a nivel 44 (fase Espadachín II; el Cruzado, desde el 47) con lo de su fase puesto. */
    private fun espadachinII(conAccesorios: Boolean) = listOf(puesta(TSURUGI, 2), puesta(BROQUEL, 32), puesta(GAFAS, 768), puesta(COTA, 16),
        puesta(SOBREPELIZ, 4), puesta(BOTAS, 64)) + (if (conAccesorios) listOf(puesta(ROSARIO, 8), puesta(ROSARIO, 128)) else emptyList())

    @Test fun `lo definitivo es lo que la build deja hasta el final y no se cambia por una que se compra`() {
        val p = assertNotNull(EquipoDeBuild.refinoPrimero(crux, 44, apoyo = false, datos = d))
        assertTrue(p(TSURUGI, 2L), "el arma del que pega, primero")
        assertTrue(p(BOTAS, 64L), "las Botas: la última fase pone antes las de Vidar, que no se venden")
        assertFalse(p(COTA, 16L), "la Cota de Malla la cambia la Armadura Metálica")
        assertFalse(p(BROQUEL, 32L), "el Broquel lo cambia el Escudo")
        assertFalse(p(SOBREPELIZ, 4L), "la Sobrepeliz la cambia el Manteau")
        assertFalse(p(GAFAS, 768L), "las Gafas de Protección: la última fase pone antes el Yelmo, que se vende")
        assertFalse(p(BOTAS, 0L), "lo de la mochila, nunca (ahí solo hay pasos seguros)")
        // Sin los datos, solo la lista de la última fase: las Gafas están (detrás del Yelmo).
        assertTrue(assertNotNull(EquipoDeBuild.refinoPrimero(crux, 44, apoyo = false))(GAFAS, 768L))
        // El que solo apoya: el arma no va primero.
        assertFalse(assertNotNull(EquipoDeBuild.refinoPrimero(crux, 44, apoyo = true, datos = d))(TSURUGI, 2L))
        // En la última fase de la build, todo lo de su lista es definitivo.
        val final = assertNotNull(EquipoDeBuild.refinoPrimero(crux, 68, apoyo = false, datos = d))
        assertTrue(final(ARMADURA_METALICA, 16L) && final(ESCUDO, 32L) && final(MANTEAU, 4L))
        // Sin build con equipo por fase: todo por igual.
        assertNull(EquipoDeBuild.refinoPrimero(null, 44, apoyo = false, datos = d))
        assertNull(EquipoDeBuild.refinoPrimero(crux.copy(equipoCompleto = emptyList()), 44, apoyo = false, datos = d))
    }

    @Test fun `el refino arriesgado va primero a lo definitivo y los pasos seguros siguen saliendo antes`() {
        val cota = puesta(COTA, 16, 4)
        val botas = puesta(BOTAS, 64, 4)
        val mochila = listOf(cota, botas, suelta(ELUNIUM, 10))
        val p = EquipoDeBuild.refinoPrimero(crux, 44, apoyo = false, datos = d)
        // Las dos a +4 (a +5, arriesgado): por igual, la primera de la mochila; con el turno, las Botas.
        assertEquals(COTA, PlanDeRefino.evaluar(mochila, d, 1_000_000, 0, false).first().itemId)
        assertEquals(BOTAS, PlanDeRefino.evaluar(mochila, d, 1_000_000, 0, false, primero = p).first().itemId)
        // En la forja, tras un intento en la Cota: con el turno no sigue (las Botas tienen el suyo listo); por igual, sí.
        assertNull(PlanDeRefino.siguiente(cota, 16L, mochila, d, 1_000_000, 0, false, primero = p))
        assertNotNull(PlanDeRefino.siguiente(cota, 16L, mochila, d, 1_000_000, 0, false))
        assertNotNull(PlanDeRefino.siguiente(botas, 64L, mochila, d, 1_000_000, 0, false, primero = p))
        // Un paso seguro de la Cota (+3 → +4) sale antes que el arriesgado de las Botas: los seguros, siempre primero.
        val segura = listOf(puesta(COTA, 16, 3), botas, suelta(ELUNIUM, 10))
        assertEquals(COTA, PlanDeRefino.evaluar(segura, d, 1_000_000, 0, false, primero = p).first().itemId)
    }

    @Test fun `a tres niveles de la fase siguiente compra de antemano lo que esa fase cambia`() {
        val r = assertNotNull(EquipoDeBuild.revisar(crux, 44, "Crusader", espadachinII(conAccesorios = true), d, 600_000, 150_000))
        assertEquals(setOf(ESCUDO, ARMADURA_METALICA, MANTEAU), r.adelanto.map { it.objeto }.toSet(), r.adelanto.toString())
        assertTrue(r.adelanto.all { it.estado == EquipoDeBuild.Estado.COMPRAR && it.texto.startsWith("De antemano, para la fase Cruzado (desde el nivel 47): ") },
            r.adelanto.toString())
        // A cuatro niveles, todavía no.
        assertTrue(assertNotNull(EquipoDeBuild.revisar(crux, 43, "Crusader", espadachinII(conAccesorios = true), d, 600_000, 150_000)).adelanto.isEmpty())
        // En el 68 (la última fase, desde el 71): lo que esa fase pone antes no se vende en la plaza (Manteau [1], Botas de Vidar).
        val cruzado = listOf(puesta(1129, 2), puesta(ESCUDO, 32), puesta(2228, 256), puesta(2242, 512), puesta(ARMADURA_METALICA, 16),
            puesta(MANTEAU, 4), puesta(BOTAS, 64), puesta(ROSARIO, 8), puesta(ROSARIO, 128))
        assertTrue(assertNotNull(EquipoDeBuild.revisar(crux, 68, "Crusader", cruzado, d, 600_000, 150_000)).adelanto.isEmpty())
    }

    @Test fun `ya comprado se queda puesto y no se vuelve a pedir`() {
        val comprado = listOf(puesta(TSURUGI, 2), puesta(ESCUDO, 32), puesta(GAFAS, 768), puesta(ARMADURA_METALICA, 16), puesta(MANTEAU, 4),
            puesta(BOTAS, 64), puesta(ROSARIO, 8), puesta(ROSARIO, 128), suelta(BROQUEL), suelta(COTA), suelta(SOBREPELIZ))
        val r = assertNotNull(EquipoDeBuild.revisar(crux, 44, "Crusader", comprado, d, 600_000, 150_000))
        val ranuras = setOf(RanuraDeBuild.ESCUDO, RanuraDeBuild.ARMADURA, RanuraDeBuild.CAPA)
        assertTrue(r.lineas.filter { it.ranura in ranuras }.all { it.estado in setOf(EquipoDeBuild.Estado.PUESTO, EquipoDeBuild.Estado.SE_QUEDA) },
            r.lineas.toString())
        assertTrue(r.adelanto.isEmpty(), r.adelanto.toString())
    }

    @Test fun `el viaje a la tienda pone primero lo de la fase de ahora`() {
        // Sin accesorios: los dos Rosarios de su fase primero y, con lo que sobra del 60 % del saldo, lo de antemano.
        val r = assertNotNull(EquipoDeBuild.revisar(crux, 44, "Crusader", espadachinII(conAccesorios = false), d, 600_000, 150_000))
        val deAhora = r.lineas.filter { it.estado == EquipoDeBuild.Estado.COMPRAR }.map { it.objeto }
        assertEquals(listOf(ROSARIO, ROSARIO), deAhora)
        val plan = assertNotNull(DirectorDeEquipo.planDeLaBuild("Redingo", "f", r, 600_000, 150_000, d))
        val ids = listOf(plan.objeto.id) + plan.lote.map { it.objeto.id }
        assertEquals(deAhora, ids.take(2), plan.razon)
        assertTrue(ids.drop(2).isNotEmpty() && ids.drop(2).all { id -> r.adelanto.any { it.objeto == id } }, plan.razon)
        assertTrue("Rosario (30,000 z), Rosario (30,000 z), " in plan.razon && ", de antemano para la fase siguiente)" in plan.razon, plan.razon)
        assertTrue(plan.total <= 360_000, plan.razon)
        // Con su fase completa: solo lo de antemano, en la tienda que lo vende, y se lo pone al comprarlo.
        val completa = assertNotNull(EquipoDeBuild.revisar(crux, 44, "Crusader", espadachinII(conAccesorios = true), d, 600_000, 150_000))
        val soloAntes = assertNotNull(DirectorDeEquipo.planDeLaBuild("Redingo", "f", completa, 600_000, 150_000, d))
        assertEquals(setOf(ESCUDO, ARMADURA_METALICA, MANTEAU), (listOf(soloAntes.objeto) + soloAntes.lote.map { it.objeto }).map { it.id }.toSet(), soloAntes.razon)
        assertTrue(soloAntes.ponerse && soloAntes.lote.all { it.ponerse }, soloAntes.razon)
        // Lo que se va a cambiar por lo de antemano ya no se refina (si le alcanza para comprarlo).
        assertEquals(52L, EquipoDeBuild.preparacion(completa, d) { true }.reemplazar and 52L)
        assertEquals(0L, EquipoDeBuild.preparacion(completa, d).reemplazar)
    }

    @Test fun `el director dice el turno del refino arriesgado salvo con todo por igual`() {
        val mochila = espadachinII(conAccesorios = true).map { if (it.itemId == COTA || it.itemId == BOTAS) it.copy(refino = 4) else it } + suelta(ELUNIUM, 10)
        val yo = Luchador.armar(44, Atributos(50, 20, 40, 1, 30, 1), 3500, emptyMap(), mochila.filter { it.equipado }, d, "Crusader")
        val sp = SpDeClase.estimar("Crusader", 44, 1).toInt()
        fun notas(porIgual: Boolean) = DirectorDeEquipo.evaluar("Redingo", yo, "Crusader", crux, false, "pay_dun01", mochila, d, null, 1_000_000, 10_000,
            10.0, 5, emptySet(), Pociones.de(listOf(501), d), 1.0, null, sp, refinoPorIgual = porIgual).notas
        val turno = notas(false).firstOrNull { it.startsWith("Refino arriesgado: primero el arma y lo que su build deja hasta el final") }
        assertNotNull(turno, notas(false).toString())
        assertTrue("después, lo que cambia en una fase siguiente (" in turno && "Cota de Malla" in turno && "Botas" !in turno, turno)
        assertTrue(notas(true).none { it.startsWith("Refino arriesgado") })
    }
}
