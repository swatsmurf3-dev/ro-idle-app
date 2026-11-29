package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.189: las runas no se sacan ni se pasan de una pieza a otra (el Mestre das Runas solo las resortea en la misma, y la app no gasta en
 * eso): lo que conviene es llevar la copia que cayó con mejores runas. Con la pieza de la build ya puesta, otra copia igual con mejores
 * runas (o más refino) en la mochila se pone; el arma de un mago también por sus runas de magia; y dos copias con runas distintas ya no
 * frenan el refino.
 */
class RunasPuestasTest {
    private val d = DatosDelJuego.delRecurso()
    private val build = d.builds.first { it.id == "cavaleiro-tyr" }
    private fun conPieza(p: PiezaDeBuild) = build.copy(equipoCompleto = listOf(EquipoDeFase("Prueba", 1, 99, listOf(p), emptyList())))
    private val conBotas = conPieza(PiezaDeBuild(RanuraDeBuild.CALZADO, 2405, emptyList(), "prueba"))
    private val elunium = EnMochila(3, 985, 3, 10, 0L, 0)
    private fun calzado(m: List<EnMochila>) = EquipoDeBuild.revisar(conBotas, 20, "Swordman", m, d)!!.lineas.first { it.ranura == RanuraDeBuild.CALZADO }
    private fun ponerse(b: Build, m: List<EnMochila>) = DeLaMochila.siguiente(b, 20, "Swordman", m, d, 0, 0, false, null, "") { _, _ -> false }

    @Test fun `con la de la build puesta se pone otra igual con mejores runas`() {
        val puestas = EnMochila(1, 2405, 5, 1, 64L, 0, emptyList(), listOf(Runa(1, 20, 0)))   // HP +20 (Común)
        val otras = EnMochila(2, 2405, 5, 1, 0L, 0, emptyList(), listOf(Runa(20, 6, 2)))      // DEF +6 (Rara)
        val l = calzado(listOf(puestas, otras, elunium))
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, l.estado, l.texto)
        assertEquals(2, l.indice); assertTrue("DEF +6 (Rara)" in l.texto, l.texto)
        // Y se las pone de verdad (lo que consulta el servicio cada pocos segundos).
        val p = assertNotNull(ponerse(conBotas, listOf(puestas, otras, elunium)))
        assertEquals(2, p.indice); assertEquals(64, p.donde)
        // Ya puestas las mejores, se quedan: no vuelve a las otras.
        val despues = listOf(otras.copy(puesto = 64L), puestas.copy(puesto = 0L), elunium)
        assertEquals(EquipoDeBuild.Estado.PUESTO, calzado(despues).estado)
        assertNull(ponerse(conBotas, despues))
    }

    @Test fun `cuenta el refino de la puesta y las runas de las dos`() {
        // Puestas a +4 con HP +20: DEF 4 + 2,8 + 0,2 = 7. Las otras a +0 con DEF +2 (4 + 2 = 6) no les ganan; con DEF +12 Legendaria (16), sí.
        val puestas = EnMochila(1, 2405, 5, 1, 64L, 4, emptyList(), listOf(Runa(1, 20, 0)))
        val flojas = EnMochila(2, 2405, 5, 1, 0L, 0, emptyList(), listOf(Runa(20, 2, 0)))
        assertEquals(EquipoDeBuild.Estado.PUESTO, calzado(listOf(puestas, flojas, elunium)).estado)
        val l = calzado(listOf(puestas, flojas.copy(runas = listOf(Runa(20, 12, 3))), elunium))
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, l.estado, l.texto); assertEquals(2, l.indice)
        // Con cartas en la puesta no se cambia (encajadas no salen).
        assertEquals(EquipoDeBuild.Estado.PUESTO, calzado(listOf(puestas.copy(cartas = listOf(4001)), flojas.copy(runas = listOf(Runa(20, 12, 3))), elunium)).estado)
    }

    @Test fun `el accesorio de la build tambien se cambia por otro igual con mejores runas, en la misma ranura`() {
        val acc = d.objetos.first { o -> o.equipo?.let { it.donde == 136 && it.nivelMinimo <= 20 && DirectorDeEquipo.claseValida(it, "Swordman", 20) } == true }
        val b = conPieza(PiezaDeBuild(RanuraDeBuild.ACCESORIO, acc.id, emptyList(), "prueba"))
        val puesto = EnMochila(1, acc.id, 5, 1, 8L, 0, emptyList(), listOf(Runa(1, 20, 0)))
        val otro = EnMochila(2, acc.id, 5, 1, 0L, 0, emptyList(), listOf(Runa(3, 3, 2)))       // STR +3 (Rara)
        val l = EquipoDeBuild.revisar(b, 20, "Swordman", listOf(puesto, otro), d)!!.lineas.first { it.ranura == RanuraDeBuild.ACCESORIO }
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, l.estado, l.texto)
        assertEquals(2, l.indice); assertEquals(8, l.ponerEn)
        val p = assertNotNull(ponerse(b, listOf(puesto, otro)))
        assertEquals(2, p.indice); assertEquals(8, p.donde)
    }

    @Test fun `el arma de un mago tambien se cambia por la copia con runas de magia`() {
        val vara = d.objetos.first { o -> o.equipo?.let { it.grupo == "Weapon" && it.armaTipo == "Staff" && it.atk > 0 && DirectorDeEquipo.claseValida(it, "Mage", 20) } == true &&
            !d.armaEsReferencia(o.id) && !DirectorDeEquipo.esDelEden(o) }
        val donde = vara.equipo!!.donde.toLong()
        val puesta = EnMochila(1, vara.id, 4, 1, donde, 0, emptyList(), listOf(Runa(1, 20, 0)))   // HP +20
        val magia = EnMochila(2, vara.id, 4, 1, 0L, 0, emptyList(), listOf(Runa(14, 8, 3)))       // ATK mágico +8 % (Legendaria)
        // Con las cuentas del que pega con el arma, la de magia «vale» menos que la del HP: antes nunca se cambiaba.
        assertFalse(DirectorDeEquipo.copiaMejor(magia, puesta))
        assertTrue(DirectorDeEquipo.reemplazoSeguro(vara, listOf(puesta, magia), d, 2))
        // Dos iguales sin diferencia (ni refino ni runas) siguen sin cambiarse.
        assertFalse(DirectorDeEquipo.reemplazoSeguro(vara, listOf(puesta, magia.copy(runas = puesta.runas)), d, 2))
        // Y el mago se la pone: rinde igual en todo y más en ATK mágico.
        val yo = Luchador.armar(40, Atributos(1, 1, 20, 60, 30, 1), 900, emptyMap(), listOf(puesta), d, "Mage")
        val plan = assertNotNull(DirectorDeEquipo.armaSinPerder("X", "f", yo, "Mage", listOf(puesta, magia), d, emptySet(), 0, magia = true))
        assertEquals(2, plan.indice)
    }

    @Test fun `dos copias con runas distintas no frenan el refino de la puesta`() {
        // Sandalias de la build puestas y otras iguales con una runa (HP +10) en la mochila. Antes «otra igual en la mochila» frenaba el
        // refino y se ponía las del Eden; ahora se distinguen: se pone la de la runa y, ya puesta, se queda para refinarla (refinada a +3
        // supera a las del Eden, con el material que tiene).
        val tyr = d.builds.first { it.id == "cavaleiro-tyr" }
        val sinRuna = EnMochila(1, 2401, 5, 1, 64L, 0)
        val conRuna = EnMochila(4, 2401, 5, 1, 0L, 0, emptyList(), listOf(Runa(1, 10, 0)))
        val eden = EnMochila(2, 2456, 5, 1, 0L, 0)
        val material = EnMochila(3, 985, 3, 10, 0L, 0)
        fun calzado(m: List<EnMochila>) = EquipoDeBuild.revisar(tyr, 20, "Swordman", m, d, 1_000_000, 250_000, refinoPosible = true)!!
            .lineas.first { it.ranura == RanuraDeBuild.CALZADO }
        val l = calzado(listOf(sinRuna, conRuna, eden, material))
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, l.estado, l.texto); assertEquals(4, l.indice)
        val l2 = calzado(listOf(conRuna.copy(puesto = 64L), sinRuna.copy(puesto = 0L), eden, material))
        assertEquals(EquipoDeBuild.Estado.PUESTO, l2.estado, l2.texto)
    }
}
