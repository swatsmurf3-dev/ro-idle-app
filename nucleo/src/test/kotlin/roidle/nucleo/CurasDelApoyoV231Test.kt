package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.231: lo que vale el equipo del que apoya, con lo que cura. Antes sus pesos eran fijos y la curación % valía 0,025 (como para
 * cualquiera, en puntos de su DEF): la Carta Lady Blanca (curación +30 %, costo de SP +15 %) le restaba al Sacerdote de apoyo. Y su Curar no
 * contaba nada de lo puesto.
 */
class CurasDelApoyoV231Test {
    private val d = DatosDelJuego.delRecurso()
    private val CLAVA = 1501; private val ANILLO_DIABOLUS = 2729; private val ESPORA = 4022; private val ROSARIO = 2608; private val CINTURON_1 = 2627
    private fun build(id: String) = d.builds.first { it.id == id }
    private val clava = EnMochila(1, CLAVA, 4, 1, 2L, 0)

    // SarenixX: Sacerdote de apoyo a nivel 70, INT 80, Curar 10.
    private fun sacerdote(equipo: List<EnMochila> = listOf(clava)) =
        Luchador.armar(70, Atributos(1, 30, 30, 80, 40, 1), HpDeClase.estimar("Priest", 70, 30).toInt(), emptyMap(), equipo, d, "Priest")
    private val sp = SpDeClase.estimar("Priest", 70, 80).toInt()

    // El tanque (Cruzado de escudo, Redingo) y KnightSkuner, como en PesosDeAtributosV225Test.
    private fun equipo(vararg piezas: Pair<Int, Long>) = piezas.mapIndexed { i, (id, r) -> EnMochila(i + 1, id, if (r == 2L) 4 else 5, 1, r, 4) }
    private fun cruzado() = Luchador.armar(70, Atributos(58, 7, 71, 9, 29, 1), HpDeClase.estimar("Crusader", 70, 71).toInt(), emptyMap(),
        equipo(1119 to 0x02L, 2105 to 0x20L, 2316 to 0x10L, 2505 to 0x04L, 2405 to 0x40L), d, "Crusader")
    private fun knight() = Luchador.armar(70, Atributos(79, 9, 48, 1, 31, 1), HpDeClase.estimar("Knight", 70, 48).toInt(), emptyMap(),
        equipo(1463 to 0x02L, 2316 to 0x10L, 2505 to 0x04L, 2405 to 0x40L), d, "Knight")

    @After fun olvidar() = PesosDeRunas.olvidar()

    @Test fun `lo que cura cuenta la curacion y el costo de SP de lo puesto`() {
        val yo = sacerdote()
        val c = Buffs.curas(yo, 10, sp)
        // ((70 + 80) / 8) × (4 + 8 × 10) = 18 × 84 por cura, 10 + 3 × 10 de SP; lo limita el SP (una cura cada pocos segundos).
        assertEquals(1512.0, c.porCura, 1e-9); assertEquals(40.0, c.spPorCura, 1e-9)
        assertTrue(c.limitaSp, c.toString())
        assertEquals(c.spSeg / 40.0 * 1512.0, c.porSeg, 1e-9)
        assertEquals(c.porSeg, Buffs.curaPorSegundo(yo, 10, sp), 1e-9)
        // La Carta Lady Blanca: curación +30 % (sin decimales, como el motor del juego) y un 15 % más de SP por cura: sostiene un 13 % más.
        val lady = Buffs.curas(yo.copy(efectos = yo.efectos + Efectos(curaPct = 30, spUsoPct = 15)), 10, sp)
        assertEquals(1512.0 + 453, lady.porCura, 1e-9); assertEquals(46.0, lady.spPorCura, 1e-9)
        assertEquals(c.porSeg * 1965.0 / 1512.0 / 1.15, lady.porSeg, 1e-6)
        // El Anillo de Diabolus puesto (curación +5 %): lo cuenta el personaje armado con lo puesto.
        assertEquals(1512.0 + 75, Buffs.curas(sacerdote(listOf(clava, EnMochila(2, ANILLO_DIABOLUS, 5, 1, 8L, 0))), 10, sp).porCura, 1e-9)
        // Magnificat (la recuperación de SP ×2): el doble de curas mientras lo limite el SP.
        assertEquals(c.porSeg * 2, Buffs.curas(yo.copy(regenSpMult = 2.0), 10, sp).porSeg, 1e-6)
        // Sin Curar, nada.
        assertEquals(0.0, Buffs.curas(yo, 0, sp).porSeg)
    }

    @Test fun `lo que le hace falta al tanque del grupo`() {
        val gente = listOf(
            Buffs.Persona("Redingo", cruzado(), emptyMap(), emptyMap(), tanque = true),
            Buffs.Persona("KnightSkuner", knight(), emptyMap(), emptyMap(), tanque = false),
            Buffs.Persona("SarenixX", sacerdote(), mapOf(Buffs.CURAR to Buffs.Dado(10, true)), emptyMap(), tanque = false, spMax = sp))
        val conBuffs = Buffs.deGrupo(gente)
        val miembros = listOf(
            CazaEnGrupo.Miembro("Redingo", conBuffs.getValue("Redingo"), tanque = true),
            CazaEnGrupo.Miembro("KnightSkuner", conBuffs.getValue("KnightSkuner")),
            CazaEnGrupo.Miembro("SarenixX", conBuffs.getValue("SarenixX"), ataca = false, spMax = sp))
        val r = assertNotNull(CazaEnGrupo.rendimiento("gl_chyard", miembros, d, null, true))
        assertEquals("Redingo", r.tanque)
        assertTrue(r.danoTanqueSeg > 0, r.toString())
        val n = assertNotNull(CazaEnGrupo.necesidadDeCura("gl_chyard", miembros, "SarenixX", 10, d, null))
        assertEquals("Redingo", n.tanque); assertEquals(r.danoTanqueSeg, n.danoSeg, 1e-9)
        // Lo del Sacerdote que el grupo ya le contaba al tanque se resta: nadie más lo cura.
        assertEquals(0.0, n.otrasSeg, 1e-6)
        assertEquals(MotorDeCaza.regenNatural(cruzado()), n.regenSeg, 1e-9)
        assertEquals(maxOf(0.0, n.danoSeg - n.regenSeg), n.falta, 1e-9)
        // En un mapa que el grupo no conoce, nada.
        assertNull(CazaEnGrupo.necesidadDeCura("no_existe", miembros, "SarenixX", 10, d, null))
    }

    @Test fun `lo que vale cada cosa para el que cura, segun lo que le hace falta al tanque`() {
        val yo = sacerdote()
        val c = Buffs.curas(yo, 10, sp)
        val p = PesosDeRunas.deApoyo(magia = false, recibeGolpes = false, yo = yo, nivelCurar = 10, spMax = sp, parte = 1.0)
        // Lo limita el SP: un 1 % más de curación, de recuperación o un 1 % menos de costo suben casi lo mismo (~1 %).
        assertEquals(1.0, p.getValue("cura%"), 0.1, p.toString())
        assertEquals(1.0, p.getValue("spreg%"), 0.1, p.toString())
        assertEquals(-1.0, p.getValue("custoSp%"), 0.1, p.toString())
        // La INT da las dos cosas (más por cura y más SP): vale más que un 1 % de curación; y mucho más que la DEF del que no recibe golpes.
        assertTrue(p.getValue("int") > 1.5 * p.getValue("cura%"), p.toString())
        assertTrue(p.getValue("cura%") > 3 * p.getValue("def"), p.toString())
        // Lo que no se mide con Curar, lo de siempre.
        val fijos = PesosDeRunas.deApoyo(magia = false, recibeGolpes = false)
        for (k in listOf("des", "vit", "agi", "def", "mdef", "hp", "flee", "for", "sor")) assertEquals(fijos.getValue(k), p.getValue(k), 1e-9, k)
        // Con la parte que le hace falta al tanque: la mitad, la mitad.
        val media = PesosDeRunas.deApoyo(false, false, yo, 10, sp, 0.5)
        for (k in PesosDeRunas.DE_CURAR) assertEquals(p.getValue(k) * 0.5, media.getValue(k), 1e-9, k)
        // La parte: lo que le falta al tanque contra el 70 % de lo que cura; nunca menos de lo mínimo; sin saber lo que recibe, la mitad.
        assertEquals(1.0, PesosDeRunas.parteQueHaceFalta(c.porSeg, NecesidadDeCura("gl_chyard", "Redingo", c.porSeg * 2, 0.0, 0.0)), 1e-9)
        assertEquals(0.5, PesosDeRunas.parteQueHaceFalta(c.porSeg, NecesidadDeCura("gl_chyard", "Redingo", c.porSeg * 0.35 + 5.0, 3.0, 2.0)), 1e-9)
        assertEquals(PesosDeRunas.MINIMO_CURA, PesosDeRunas.parteQueHaceFalta(c.porSeg, NecesidadDeCura("pay_dun01", "Redingo", 4.0, 6.8, 0.0)), 1e-9)
        assertEquals(PesosDeRunas.CURA_SIN_DATOS, PesosDeRunas.parteQueHaceFalta(c.porSeg, null), 1e-9)
        // Sin Curar, nada que medir.
        assertNull(PesosDeRunas.curar(yo, 0, sp, 1.0))
    }

    @Test fun `la parte que hace falta se recuerda un dia`() {
        val h = 3_600_000L
        // En la Iglesia Abandonada le hace falta todo; al rato, en un mapa fácil, sigue contando todo (no cambia de equipo con cada mapa).
        assertEquals(1.0, PesosDeRunas.parteRecordada("SarenixX", 1.0, 0L), 1e-9)
        assertEquals(1.0, PesosDeRunas.parteRecordada("SarenixX", 0.2, 2 * h), 1e-9)
        assertEquals(1.0, PesosDeRunas.parteRecordada("SarenixX", null, 3 * h), 1e-9)
        // Pasado un día desde la última vez que hizo falta todo, lo más alto que queda (la del mapa fácil).
        assertEquals(0.2, PesosDeRunas.parteRecordada("SarenixX", 0.2, 25 * h), 1e-9)
        // Sin nada recordado y sin datos, la mitad; cada uno lo suyo.
        assertEquals(PesosDeRunas.CURA_SIN_DATOS, PesosDeRunas.parteRecordada("Otro", null, 0L), 1e-9)
        assertEquals(0.6, PesosDeRunas.parteRecordada("Otro", 0.6, 0L), 1e-9)
        assertEquals(0.2, PesosDeRunas.parteRecordada("SarenixX", null, 26 * h), 1e-9)
    }

    @Test fun `la Carta Lady Blanca le suma al Sacerdote de apoyo`() {
        val yo = sacerdote()
        val lady = assertNotNull(d.objeto(4372))
        val medidos = PerfilDeRunas(pesos = PesosDeRunas.deApoyo(false, false, yo, 10, sp, 1.0))
        val fijos = PerfilDeRunas(pesos = PesosDeRunas.deApoyo(false, false))
        // Con los pesos fijos no valía nada (el costo de SP pesaba más que la curación: −3, y una carta vale 0 como mucho); medida con su
        // Curar, lo que sube lo que cura (~13 %).
        assertEquals(0.0, EquipoDeBuild.valorDeCarta(lady, fijos))
        assertTrue(EquipoDeBuild.valorDeBonos(lady.bonus, fijos) < 0)
        val v = EquipoDeBuild.valorDeCarta(lady, medidos)
        assertTrue(v > 10, "$v")
        // El Anillo de Diabolus (curación +5 %, HP y SP +100) vale más que el Rosario (SOR +2, DEF mágica +5) para el que cura.
        val anillo = assertNotNull(d.objeto(ANILLO_DIABOLUS)); val rosario = assertNotNull(d.objeto(ROSARIO))
        assertTrue(EquipoDeBuild.valor(anillo, 0, medidos) > EquipoDeBuild.valor(rosario, 0, medidos) + 3,
            "${EquipoDeBuild.valor(anillo, 0, medidos)} contra ${EquipoDeBuild.valor(rosario, 0, medidos)}")
    }

    @Test fun `al Sacerdote de apoyo medido la Carta Espora en el Cinturon le sigue ganando al Rosario`() {
        // Lo de la v1.225 no cambia: la VIT del que no recibe golpes y lo del Rosario no se miden con Curar.
        val (magia, distancia) = Runas.perfil(build("sacerdote-suporte"), d)
        val p = PesosDeRunas.deApoyo(magia, false, sacerdote(), 10, sp, PesosDeRunas.CURA_SIN_DATOS)
        var i = 100
        fun puesta(id: Int, donde: Long) = EnMochila(i++, id, 5, 1, donde, 0)
        fun suelta(id: Int) = EnMochila(i++, id, if (d.objeto(id)?.tipo == "Carta") 6 else 5, 1, 0L, 0)
        val conEspora = listOf(puesta(ROSARIO, 8), puesta(ROSARIO, 128), suelta(CINTURON_1), suelta(ESPORA))
        val g = assertNotNull(EquipoDeBuild.revisar(build("sacerdote-suporte"), 50, "Priest", conEspora, d, 1_000_000, 250_000,
            perfil = PerfilDeRunas(magia, distancia, p))).lineas.filter { it.ranura == RanuraDeBuild.ACCESORIO }
        assertEquals(CINTURON_1, g.single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }.objeto, g.toString())
    }

    @Test fun `el director mide los pesos del que cura y lo explica`() {
        val yo = sacerdote()
        val b = build("sacerdote-suporte")
        val mochila = listOf(clava)
        val n = NecesidadDeCura("gl_chyard", "Redingo", 80.0, 5.0, 0.0)
        val inf = DirectorDeEquipo.evaluar("SarenixX", yo, "Priest", b, true, "gl_chyard", mochila, d, null, 100_000, 10_000, 10.0, 5, emptySet(),
            Pociones.de(listOf(501), d), 1.0, null, sp, recibeGolpes = false, guardarPesos = true, nivelCurar = 10, necesidadDeCura = n)
        val curar = inf.notas.firstOrNull { it.startsWith("Curar: ") }
        assertNotNull(curar, inf.notas.toString())
        assertTrue("lo limita el SP" in curar && "Redingo pierde ~75 HP/s" in curar && "le hace falta el 94% de lo que le llega" in curar, curar)
        assertTrue("cuenta el" !in curar, curar)
        assertTrue(inf.notas.any { it.startsWith("Lo que vale cada cosa de sus piezas, cartas y runas para su Curar") && "curación %" in it }, inf.notas.toString())
        // Guardado para su build: con esto valoran sus piezas la guía, el encaje, la lista de farmeo y la venta.
        val parte = 75.0 / (Buffs.curas(yo, 10, sp).porSeg * Buffs.PARTE_AL_TANQUE)
        val guardados = assertNotNull(PesosDeRunas.de(b.id))
        assertEquals(PesosDeRunas.deApoyo(Runas.perfil(b, d).first, false, yo, 10, sp, parte), guardados)
        // En un mapa fácil (le hace falta lo mínimo), sigue contando lo de antes y lo dice.
        val facil = DirectorDeEquipo.evaluar("SarenixX", yo, "Priest", b, true, "pay_dun01", mochila, d, null, 100_000, 10_000, 10.0, 5, emptySet(),
            Pociones.de(listOf(501), d), 1.0, null, sp, recibeGolpes = false, guardarPesos = true, nivelCurar = 10,
            necesidadDeCura = NecesidadDeCura("pay_dun01", "Redingo", 4.0, 6.8, 0.0))
        val curarFacil = assertNotNull(facil.notas.firstOrNull { it.startsWith("Curar: ") })
        assertTrue("(lo menos que se cuenta); cuenta el 94% (lo más del último día" in curarFacil, curarFacil)
        assertEquals(guardados, PesosDeRunas.de(b.id))
        // Sin Curar (nivel 0), los fijos de siempre y la nota de siempre.
        PesosDeRunas.olvidar()
        val sin = DirectorDeEquipo.evaluar("SarenixX", yo, "Priest", b, true, "gl_chyard", mochila, d, null, 100_000, 10_000, 10.0, 5, emptySet(),
            Pociones.de(listOf(501), d), 1.0, null, sp, recibeGolpes = false, guardarPesos = true)
        assertTrue(sin.notas.none { it.startsWith("Curar: ") })
        assertEquals(PesosDeRunas.deApoyo(Runas.perfil(b, d).first, false), PesosDeRunas.de(b.id))
    }
}
