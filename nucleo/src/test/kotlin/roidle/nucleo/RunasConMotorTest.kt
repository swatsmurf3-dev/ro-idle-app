package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** v1.223: las runas de SP en el motor y lo que vale cada runa para cada uno, medido con el motor (FARMEO_DE_EQUIPO, sección 9). */
class RunasConMotorTest {
    private val d = DatosDelJuego.delRecurso()
    private val pocion = Pociones.de(listOf(504, 503, 505), d)

    // KnightSkuner (Caballero de lanza) y Redingo (Cruzado de escudo) a nivel 70, como en el estudio de la sección 9.3.
    private fun equipo(vararg piezas: Pair<Int, Long>, runasEn: Int = -1, runas: List<Runa> = emptyList()) = piezas.mapIndexed { i, (id, r) ->
        EnMochila(i + 1, id, if (r == 2L) 4 else 5, 1, r, 4, runas = if (i == runasEn) runas else emptyList())
    }
    private val eqKnight = equipo(1463 to 0x02L, 2316 to 0x10L, 2505 to 0x04L, 2405 to 0x40L)
    private val eqCruzado = equipo(1119 to 0x02L, 2105 to 0x20L, 2316 to 0x10L, 2505 to 0x04L, 2405 to 0x40L)
    private fun knight(eq: List<EnMochila> = eqKnight) =
        Luchador.armar(70, Atributos(79, 9, 48, 1, 31, 1), HpDeClase.estimar("Knight", 70, 48).toInt(), emptyMap(), eq, d, "Knight")
    private fun cruzado() =
        Luchador.armar(70, Atributos(58, 7, 71, 9, 29, 1), HpDeClase.estimar("Crusader", 70, 71).toInt(), emptyMap(), eqCruzado, d, "Crusader")
    private val habKnight = listOf(56 to 10, 57 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val habCruzado = listOf(253 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val spKnight = SpDeClase.estimar("Knight", 70, 1).toInt()
    private val spCruzado = SpDeClase.estimar("Crusader", 70, 9).toInt()

    @Test
    fun `las runas que el servidor no muestra entran en los efectos de lo puesto, con el tope del 30 por ciento`() {
        val runas = listOf(Runa(12, 50, 3), Runa(172, 9, 3), Runa(170, 20, 3), Runa(170, 15, 3))
        val ef = Efectos.de(equipo(2405 to 0x40L, runasEn = 0, runas = runas), d)
        assertEquals(50, ef.regenSpPct)
        assertEquals(-9, ef.spUsoPct)
        assertEquals(-30, ef.castPct) // −35 en runas: el juego corta en −30
        // Y el motor las usa: la recuperación de SP ×1,5.
        assertEquals(1.5, knight(equipo(1463 to 0x02L, 2405 to 0x40L, runasEn = 1, runas = listOf(Runa(12, 50, 3)))).multRegenSp, 1e-9)
    }

    @Test
    fun `probar una pieza con runas de SP cambia el SP maximo, su recuperacion y su costo`() {
        val yo = knight()
        assertEquals(1.0, yo.multRegenSp, 1e-9)
        val botas = d.objeto(2405)!!
        val l = Proyeccion.conPieza(yo, eqKnight, botas, d, listOf(Runa(2, 80, 3), Runa(10, 11, 3), Runa(12, 50, 3), Runa(172, 9, 3)))
        assertNotNull(l)
        assertEquals(80, l.spMaxExtra)
        assertEquals(yo.spMaxPct + 11, l.spMaxPct)
        assertEquals(1.5, l.multRegenSp, 1e-9)
        assertEquals(-9, l.efectos.spUsoPct)
        assertEquals(302, l.spCon(222))
        // Al quitarla (las mismas botas sin runas), todo vuelve.
        val puesta = eqKnight.map { if (it.itemId == 2405) it.copy(runas = listOf(Runa(12, 50, 3), Runa(2, 80, 3))) else it }
        val conRunas = knight(puesta)
        val sin = Proyeccion.conPieza(conRunas, puesta, botas, d, emptyList())!!
        assertEquals(-80, sin.spMaxExtra)
        assertEquals(1.0, sin.multRegenSp, 1e-9)
    }

    @Test
    fun `a KnightSkuner la Recuperacao de SP le vale mas que la Defesa y al tanque la Defesa le vale lo de siempre`() {
        val pk = PesosDeRunas.medir(knight(), "lhz_dun02", d, null, emptySet(), pocion, 1.0, habKnight, spKnight, recibeGolpes = false, atacantes = 3)
        assertNotNull(pk)
        println("KnightSkuner: " + PesosDeRunas.texto(pk))
        val sp = 50 * pk.getValue("spreg%")
        val def = 12 * pk.getValue("def")
        assertTrue(sp > 3.0, "Recuperação de SP Lendária: $sp")
        assertTrue(sp > def * 1.5, "SP $sp contra DEF $def")
        assertEquals(0.25, pk.getValue("def"), 1e-9) // no recibe los golpes: la cuarta parte de lo de siempre
        assertTrue(pk.getValue("custoSp%") < 0) // el costo de SP va en negativo: −9 % vale algo
        assertTrue(Runas.valor(listOf(Runa(172, 9, 3)), PerfilDeRunas(pesos = pk)) > 0)

        val pc = PesosDeRunas.medir(cruzado(), "lhz_dun02", d, null, emptySet(), pocion, 1.0, habCruzado, spCruzado, recibeGolpes = true, atacantes = 3)
        assertNotNull(pc)
        println("Redingo: " + PesosDeRunas.texto(pc))
        assertTrue(pc.getValue("def") >= 1.0)
        assertTrue(12 * pc.getValue("def") > 50 * pc.getValue("spreg%"), "el tanque: la Defesa antes que el SP")
    }

    @Test
    fun `con pesos medidos, las runas valen lo medido y lo que no se midio, lo de siempre en puntos de su DEF`() {
        val perfil = PerfilDeRunas(pesos = mapOf("spreg%" to 0.1, "def" to 0.25))
        assertEquals(5.0 + 3.0, Runas.valor(listOf(Runa(12, 50, 3), Runa(20, 12, 3)), perfil), 1e-9)
        // v1.225: lo que no se midió vale lo de siempre en puntos de su DEF (a este, un punto de DEF le vale 0,25), como las piezas.
        assertEquals(Runas.valor(listOf(Runa(24, 8, 3))) * 0.25, Runas.valor(listOf(Runa(24, 8, 3)), perfil), 1e-9)
        // Sin pesos, los fijos de siempre: la Defesa primero.
        assertTrue(Runas.valor(listOf(Runa(20, 12, 3)), PerfilDeRunas()) > Runas.valor(listOf(Runa(12, 50, 3)), PerfilDeRunas()))
    }

    @Test
    fun `una copia +0 con una Lendaria de Recuperacao de SP le gana a la puesta +4 si el motor lo dice`() {
        val nueva = EnMochila(9, 2316, 5, 1, 0, 0, runas = listOf(Runa(12, 50, 3)))
        val puesta = EnMochila(2, 2316, 5, 1, 0x10, 4)
        val pesos = PerfilDeRunas(pesos = mapOf("spreg%" to 0.13, "def" to 0.25, "atk" to 0.15))
        assertTrue(DirectorDeEquipo.copiaMejor(nueva, puesta, d, pesos))
        assertFalse(DirectorDeEquipo.copiaMejor(nueva, puesta, d, PerfilDeRunas())) // sin medir: el refino primero, como siempre
        // Un arma: el refino vale el ATK que da.
        val lanza = EnMochila(1, 1463, 4, 1, 0x02, 4)
        assertEquals(4 * Luchador.refinoArma(d.objeto(1463)!!.equipo!!.nivel) * 0.15, DirectorDeEquipo.valorDeCopia(lanza, d, pesos), 1e-9)
    }

    @Test
    fun `los pesos se guardan mientras no cambie lo puesto y el que solo apoya sube lo del SP`() {
        var veces = 0
        val medir = { veces++; mapOf("spreg%" to 0.1) }
        PesosDeRunas.medirGuardado("prueba-runas", "a", 0L, medir)
        PesosDeRunas.medirGuardado("prueba-runas", "a", 60_000L, medir)
        assertEquals(1, veces)
        PesosDeRunas.medirGuardado("prueba-runas", "b", 60_000L, medir)
        PesosDeRunas.medirGuardado("prueba-runas", "b", 60_000L + PesosDeRunas.VIGENCIA_MS, medir)
        assertEquals(3, veces)
        val apoyo = PesosDeRunas.deApoyo(magia = true, recibeGolpes = false)
        assertTrue(50 * apoyo.getValue("spreg%") > 12 * apoyo.getValue("def"))
        assertTrue(Runas.valor(listOf(Runa(170, 9, 3)), PerfilDeRunas(true, false, apoyo)) > 0)
    }
}
