package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v1.353 (Angel, con la v306: «al parecer no usaron la bendición»). */
class LaBendicionNoSeUsoV353Test {
    private fun item(indice: Int, id: Int, cantidad: Int = 1) = EnMochila(indice, id, 2, cantidad, 0L, 0)
    private val goma = item(1, BonoDeDrop.GOMA)
    private val bendicion = item(2, BonoDeDrop.BENDICION)
    private val hora = item(3, BonoDeDrop.BONO_HORA)

    /** El Cazador llevaba las dos: gastó la de 1 hora, salió el icono de Twitch y la Bendición se quedó en la mochila. */
    @Test fun usaLaBendicionYTambienLaDeUnaHora() {
        val u = BonoDeDrop.Uso()
        val bolsa = arrayListOf(hora, bendicion)
        val activos = hashSetOf(BonoDeDrop.ESTADO_EVENTO, 250, 923)
        val lineas = ArrayList<String>()
        var t = 0L
        repeat(60) {
            u.tic(t, true, bolsa.toList(), activos.toSet(), { o ->
                bolsa -= o; activos += if (o.itemId == BonoDeDrop.BONO_HORA) 1921 else 252; true
            }) { lineas += it }
            t += 1_000
        }
        assertEquals(emptyList(), bolsa.toList(), "las dos, en el primer minuto")
        assertTrue(252 in activos && 1921 in activos)
        assertEquals(2, u.usadas)
        assertEquals(BonoDeDrop.BENDICION, u.puesto)
        assertFalse(lineas.any { "no vi el bono" in it }, lineas.toString())
        assertTrue("+100 % de botín por 8 h" in lineas.first(), lineas.first())
    }

    @Test fun unBonoQueNoSeVeSoloFrenaLosDelMismoBono() {
        val u = BonoDeDrop.Uso()
        val usados = ArrayList<Int>()
        fun tic(t: Long, bolsa: List<EnMochila>, activos: Set<Int> = emptySet()) = u.tic(t, true, bolsa, activos, { usados += it.itemId; true }) { }
        // Con la Goma ya puesta por ti usa la de 1 hora; se gasta y no se ve.
        assertTrue(tic(0, listOf(hora), setOf(252)))
        assertFalse(tic(16_000, emptyList(), setOf(252)))
        // Se acaba la Goma: la Bendición no espera a nada.
        assertTrue(tic(20_000, listOf(bendicion)))
        assertEquals(listOf(BonoDeDrop.BONO_HORA, BonoDeDrop.BENDICION), usados)
        assertEquals(setOf(BonoDeDrop.BONO_HORA), u.pausados(20_000))
    }

    private val grupo = BonoDeDrop.Contados(pegan = setOf("monje", "bardo"), apoyan = setOf("sacerdote"))
    private fun freno(quien: String = "Bardo", salida: String? = "kh_dun02", mapa: String = "kh_dun02", conSuGrupo: Boolean = true, enSuPlaza: Boolean = false,
                      esperaPlaza: Boolean = false) = BonoDeDrop.freno(quien, salida, mapa, grupo, conSuGrupo, enSuPlaza, esperaPlaza)

    /** Lo que decide es dónde está él: con el líder en su plaza, los demás siguen cazando en la salida y usan el suyo. */
    @Test fun cadaUnoPorElMapaDondeEsta() {
        assertNull(freno())
        assertEquals("no está en el mapa de la salida", freno(mapa = "prontera"))
        assertEquals("está en su plaza", freno(mapa = "rockrdg2", conSuGrupo = false, enSuPlaza = true))
        assertEquals("no hay una salida por el equipo", freno(salida = null))
        assertEquals("apoya al grupo; lo usan los que pegan", freno("Sacerdote"))
        assertTrue("todavía no cuenta" in freno("Cazador")!!)
        assertEquals("ahora no caza con su grupo", freno(conSuGrupo = false))
        assertTrue("su plaza" in freno(esperaPlaza = true)!!)
    }

    @Test fun antesDeSuPlazaEsperaPeroNoParaSiempre() {
        val e = BonoDeDrop.EsperaDeLaPlaza()
        assertFalse(e.espera("Monje", false, 0))
        assertTrue(e.espera("Monje", true, 1_000))
        assertTrue(e.espera("monje ", true, 1_000 + BonoDeDrop.ESPERA_PLAZA_MS - 1))
        assertFalse(e.espera("Monje", true, 1_000 + BonoDeDrop.ESPERA_PLAZA_MS), "algo no lo deja entrar: lo usa igual")
        assertTrue(e.espera("Bardo", true, 1_000 + BonoDeDrop.ESPERA_PLAZA_MS), "cada uno la suya")
        // Fue y volvió: con otra por delante (la de Zeny), vuelve a esperar.
        assertFalse(e.espera("Monje", false, 2_000_000))
        assertTrue(e.espera("Monje", true, 2_001_000))
    }

    @Test fun elInformeDiceQueTieneYPorQueNoLoUsa() {
        fun texto(bolsa: List<EnMochila>, activos: Set<Int> = emptySet(), puesto: Int? = null, pausados: Set<Int> = emptySet(), freno: String? = null) =
            BonoDeDrop.texto(bolsa, activos, puesto, pausados, freno)
        assertEquals("no lleva ninguno en la mochila", texto(emptyList(), freno = "no hay una salida por el equipo"))
        assertEquals("sin usar: no está en el mapa de la salida · en la mochila: 1 × Bendición de la Fortuna",
            texto(listOf(bendicion), freno = "no está en el mapa de la salida"))
        assertEquals("puesto: Bonificación de Drop (1 hora) · lo usa en unos segundos · en la mochila: 1 × Bendición de la Fortuna",
            texto(listOf(bendicion), setOf(1921)))
        assertEquals("puesto: Goma de mascar y Bonificación de Drop (1 hora) · en la mochila: 2 × Bendición de la Fortuna",
            texto(listOf(item(2, BonoDeDrop.BENDICION, 2)), setOf(252, 1921), puesto = BonoDeDrop.GOMA))
        assertTrue("en menos de 30 min" in texto(listOf(goma), pausados = setOf(BonoDeDrop.GOMA)))
    }
}
