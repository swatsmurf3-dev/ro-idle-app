package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.235: el progreso de cada día por personaje (fase 8.6, «Medir que mejoran»): por día, mapa, equipo y si caza en grupo, el tiempo
 * cazando, la EXP, los abates propios, las muertes y las pociones; y lo que rinde en el mismo mapa con el equipo de ahora frente al
 * anterior.
 */
class ProgresoDiarioV235Test {
    private val d = DatosDelJuego.delRecurso()
    private fun nombre(id: Int) = EquipoDeBuild.nombreConRanuras(d.objeto(id), id)

    private val cota = listOf(EnMochila(1, 1119, 4, 1, 2, 5), EnMochila(2, 2103, 5, 1, 32, 4), EnMochila(3, 2314, 5, 1, 16, 4),
        EnMochila(4, 2405, 5, 1, 64, 4))
    /** Lo mismo con las Botas a +5 y el Escudo en lugar del Broquel. */
    private val escudo = listOf(EnMochila(1, 1119, 4, 1, 2, 5), EnMochila(5, 2105, 5, 1, 32, 0), EnMochila(3, 2314, 5, 1, 16, 4),
        EnMochila(4, 2405, 5, 1, 64, 5))

    /** Fotos cada 15 s durante [minutos] cazando en [mapa]: [expPorFoto] de EXP, un abate cada foto y una poción cada 4. */
    private class Caza(val p: ProgresoDiario, val quien: String, var t: Long = 1_000_000L, var exp: Double = 0.0, var abates: Int = 0,
                       var muertes: Int = 0, var pociones: Int = 500) {
        fun foto(dia: String, mapa: String, equipo: String, cazando: Boolean = true, grupo: Boolean = false) =
            p.anotar(quien, dia, ProgresoDiario.Foto(t, cazando, mapa, equipo, grupo, exp, abates, muertes, pociones))
        fun cazar(dia: String, mapa: String, equipo: String, minutos: Int, expPorFoto: Double, grupo: Boolean = false) {
            foto(dia, mapa, equipo, grupo = grupo)
            repeat(minutos * 4) { i ->
                t += 15_000; exp += expPorFoto; abates += 1; if (i % 4 == 3) pociones -= 1
                foto(dia, mapa, equipo, grupo = grupo)
            }
        }
    }

    @Test fun `suma lo cazado entre fotos seguidas y vuelve a contar si algo no cuadra`() {
        val p = ProgresoDiario()
        val c = Caza(p, "Redingo")
        val e = ProgresoDiario.firma(cota)
        c.cazar("2026-12-14", "pay_fild10", e, 10, 1_000.0)
        val s = p.delDia("redingo", "2026-12-14")
        assertEquals(600.0, s.segundos, 0.01)
        assertEquals(40_000.0, s.exp, 0.01)
        assertEquals(40L, s.abates)
        assertEquals(10, s.pociones)
        assertEquals(240_000.0, s.porHora(s.exp), 0.01)
        // Otra sesión: la EXP vuelve a 0. Esa foto no suma; desde ahí, sí.
        c.exp = 0.0; c.t += 15_000
        assertFalse(c.foto("2026-12-14", "pay_fild10", e))
        c.t += 15_000; c.exp += 1_000.0
        assertTrue(c.foto("2026-12-14", "pay_fild10", e))
        // Más de 95 s sin fotos: no suma ese hueco.
        c.t += 200_000; c.exp += 50_000.0
        assertFalse(c.foto("2026-12-14", "pay_fild10", e))
        // Las pociones que compra (suben) no cuentan; las que bebe cazando, sí.
        c.t += 15_000; c.pociones += 100
        c.foto("2026-12-14", "pay_fild10", e)
        assertEquals(10, p.delDia("Redingo", "2026-12-14").pociones)
        // La muerte cuenta aunque la foto siguiente ya no lo vea cazando (volvió a la ciudad).
        c.t += 15_000; c.muertes += 1
        assertTrue(c.foto("2026-12-14", "prontera", e, cazando = false))
        assertEquals(1, p.delDia("Redingo", "2026-12-14").muertes)
        assertEquals(630.0, p.delDia("Redingo", "2026-12-14").segundos, 0.01)
    }

    @Test fun `compara el mismo mapa con el equipo de ahora y el anterior`() {
        val p = ProgresoDiario()
        val c = Caza(p, "Redingo")
        val antes = ProgresoDiario.firma(cota)
        val ahora = ProgresoDiario.firma(escudo)
        c.cazar("2026-12-13", "pay_fild10", antes, 40, 1_000.0)
        // Con el equipo nuevo, 20 min: todavía no se compara (30 min o más con cada uno).
        c.cazar("2026-12-14", "pay_fild10", ahora, 20, 1_100.0)
        assertNull(p.comparar("Redingo", "pay_fild10", ahora, false))
        c.cazar("2026-12-14", "pay_fild10", ahora, 20, 1_100.0)
        val cmp = assertNotNull(p.comparar("Redingo", "pay_fild10", ahora, false))
        assertEquals(antes, cmp.equipoAntes)
        assertEquals(264_000.0, cmp.ahora.porHora(cmp.ahora.exp), 1.0)
        assertEquals(240_000.0, cmp.antes.porHora(cmp.antes.exp), 1.0)
        // En grupo es otra cosa: no se mezcla con lo de solo.
        assertNull(p.comparar("Redingo", "pay_fild10", ahora, true))
        // En otro mapa, nada.
        assertNull(p.comparar("Redingo", "gl_chyard", ahora, false))
        val texto = ProgresoDiario.texto(cmp, "Campo de Payon") { nombre(it) }
        assertTrue(texto.startsWith("en Campo de Payon, con lo de ahora 264,000 EXP/h (+10 %) y 240 monstruos/h (+0 %) (40 min); antes 240,000 EXP/h y 240 monstruos/h (40 min)."), texto)
        assertTrue("Cambió: Escudo en lugar de Broquel +4, Botas +4 → +5." in texto, texto)
    }

    @Test fun `dice lo que cambio del equipo`() {
        val antes = ProgresoDiario.firma(cota + EnMochila(9, 2608, 5, 1, 8, 0))
        val con = cota.map { if (it.itemId == 2314) it.copy(cartas = listOf(4058)) else it } + EnMochila(10, 2627, 5, 1, 128, 0)
        val l = ProgresoDiario.cambios(antes, ProgresoDiario.firma(con)) { nombre(it) }
        assertEquals(listOf("Cota de malla con la ${nombre(4058)}", "Cinturón [1] (antes, nada)", "sin Rosario"), l)
        // La munición y los trajes no cuentan en la firma.
        assertEquals(ProgresoDiario.firma(cota), ProgresoDiario.firma(cota + EnMochila(11, 13200, 10, 300, 32768, 0) + EnMochila(12, 19500, 5, 1, 1024, 0)))
    }

    @Test fun `al morir la EXP que baja no cuenta como subir de nivel`() {
        val curva = d.curvaDe(false)
        val pide = curva[49]
        assertEquals(1_500.0, ExpGanada.entre(10_000, 11_500, 50, curva))
        // Murió: el juego quita el 1 % de lo que pide el nivel. Antes sumaba casi un nivel entero.
        assertEquals(0.0, ExpGanada.entre(pide / 2, pide / 2 - pide / 100, 50, curva))
        // Subió de nivel: lo que faltaba más lo de ahora.
        assertEquals(600.0, ExpGanada.entre(pide - 100, 500, 50, curva))
        // Una muerte en medio: ese tramo solo suma la muerte.
        val p = ProgresoDiario()
        val c = Caza(p, "KnightSkuner")
        c.cazar("2026-12-14", "gl_chyard", ProgresoDiario.firma(cota), 2, 1_000.0)
        c.t += 15_000; c.muertes += 1; c.exp += 1_000.0
        c.foto("2026-12-14", "gl_chyard", ProgresoDiario.firma(cota))
        val s = p.delDia("KnightSkuner", "2026-12-14")
        assertEquals(1, s.muertes)
        assertEquals(8_000.0, s.exp, 0.01)
        assertEquals(120.0, s.segundos, 0.01)
    }

    @Test fun `guarda catorce dias y se lee como se guardo`() {
        val p = ProgresoDiario()
        val c = Caza(p, "SarenixX")
        val e = ProgresoDiario.firma(cota)
        for (dia in 1..15) c.cazar("2026-12-%02d".format(dia), "gl_chyard", e, 2, 500.0, grupo = true)
        assertEquals(14, p.dias("sarenixx").size)
        assertEquals("2026-12-15", p.dias("SarenixX").first())
        assertEquals("2026-12-02", p.dias("SarenixX").last())
        val q = ProgresoDiario()
        q.cargar(p.aTexto())
        assertEquals(p.dias("SarenixX"), q.dias("SarenixX"))
        assertEquals(p.delDia("SarenixX", "2026-12-15"), q.delDia("SarenixX", "2026-12-15"))
        assertEquals("2 min cazando · 4,000 EXP (120,000/h) · 8 monstruos (240/h) · 0 muertes · 2 pociones", ProgresoDiario.texto(q.delDia("SarenixX", "2026-12-15")))
    }
}
