package roidle.nucleo

import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.337 (Angel: «corrige los fallos y añade el equipo completo al informe»): lo que se espera gastar en un refino, el MATQ que da el del
 * arma, las cartas que pierden su bono y el equipo puesto en el informe.
 */
class RefinoV337Test {
    private val d = DatosDelJuego.delRecurso()
    private val tabla = d.refino!!
    private fun equipo(id: Int) = d.objeto(id)!!.equipo!!

    private companion object {
        const val TSURUGI = 1119; const val BALLESTA = 1722; const val BASTON = 1611; const val ARCO = 1718; const val COTA = 2314
        const val ESCUDO = 2105; const val CABRA = 4150; const val ACIDO_AZUL = 4379; const val ORIDECON = 984; const val ELUNIUM = 985
    }

    private var i = 1
    private fun puesta(id: Int, donde: Long, refino: Int = 0, vararg cartas: Int) =
        EnMochila(i++, id, if (donde and 2L != 0L) 4 else 5, 1, donde, refino, cartas.toList())
    private fun suelta(id: Int, n: Int) = EnMochila(i++, id, 3, n, 0L, 0)

    @Before @After fun sinLoDelServidor() = RefinoServidor.olvidarTasas()

    // ── Lo que se espera gastar ──

    @Test fun `cada nivel cuenta lo que cuesta recuperar lo que baja`() {
        val arma4 = equipo(BALLESTA)
        assertEquals(4, arma4.nivel)
        fun zeny(de: Int) = tabla.esperado(arma4, BALLESTA, de)!!.zeny.roundToLong()
        // Los seguros, su precio; desde +4, la cadena entera (comprobado simulando la forja).
        assertEquals(20_000, zeny(3))
        assertEquals(listOf(49_250L, 154_392L, 293_257L, 1_259_428L, 5_435_978L, 56_687_371L), (4..9).map(::zeny))
        assertEquals(178, tabla.esperado(arma4, BALLESTA, 8)!!.intentos.roundToInt())
        // El material: 2 de Oridecon por intento.
        assertEquals(355, tabla.esperado(arma4, BALLESTA, 8)!!.material.roundToInt())
        assertEquals(543_598, tabla.esperado(equipo(COTA), COTA, 8)!!.zeny.roundToLong())
        assertNull(tabla.esperado(arma4, BALLESTA, 10))
    }

    @Test fun `lo esperado sale igual que tirando los dados`() {
        val azar = java.util.Random(7)
        val e = equipo(BALLESTA)
        var intentos = 0L
        val veces = 20_000
        repeat(veces) {
            var r = 6
            while (r < 7) {
                val p = tabla.siguiente(e, r)!!
                intentos++
                if (azar.nextDouble() * 100 < p.chancePct) r++ else if (azar.nextDouble() * 100 < p.bajaPct) r--
            }
        }
        assertEquals(tabla.esperado(e, BALLESTA, 6)!!.intentos, intentos.toDouble() / veces, 0.25)
    }

    @Test fun `manda la probabilidad que dio el servidor`() {
        RefinoServidor.cargarTasas("$BALLESTA:4=10000")
        assertEquals(20_000, tabla.esperado(equipo(BALLESTA), BALLESTA, 4)!!.zeny.roundToLong())
        RefinoServidor.cargarTasas("$BALLESTA:4=0")
        assertNull(tabla.esperado(equipo(BALLESTA), BALLESTA, 4))
    }

    @Test fun `el plan a largo plazo cobra la cadena entera desde el primer paso`() {
        MotorDeCaza.olvidarCalculos()
        val crux = d.builds.first { it.id == "templario-crux" }
        val pocion = Pociones.de(listOf(501), d)
        fun refinos(oridecon: Int): List<PlanALargoPlazo.Inversion> {
            val m = listOf(puesta(TSURUGI, 2, 8), puesta(COTA, 16), suelta(ORIDECON, oridecon))
            val yo = Luchador.armar(45, Atributos(60, 40, 40, 1, 30, 1), 3000, emptyMap(), m, d, "Crusader")
            return PlanALargoPlazo.inversiones(yo, PlanificadorDeRuta.mapasPara(45, d, null), crux, "Crusader", m, d, null, emptySet(), pocion, 1.0, null, 0)
                .filter { it.tipo == PlanALargoPlazo.Tipo.REFINO }
        }
        // De +8 a +9: unos 178 intentos con 355 Oridecon. Antes: 6 intentos, 53.125 z y 13 Oridecon.
        val r = refinos(400)
        assertEquals(listOf(8), r.map { it.paso }, "para el de +10 hacen falta 3.700")
        assertEquals(tabla.esperado(equipo(TSURUGI), TSURUGI, 8)!!.zeny, r.single().costo.toDouble(), 2.0)
        assertTrue(r.single().costo > 1_300_000, r.toString())
        assertTrue(refinos(50).isEmpty(), "con 50 Oridecon no alcanza para lo que se espera")
    }

    @Test fun `las proximas mejoras tambien`() {
        val crux = d.builds.first { it.id == "templario-crux" }
        val m = listOf(puesta(TSURUGI, 2, 8), puesta(COTA, 16, 8), suelta(ORIDECON, 10), suelta(ELUNIUM, 10))
        val rev = assertNotNull(EquipoDeBuild.revisar(crux, 44, "Crusader", m, d))
        val pasos = PlanDeRefino.evaluar(m, d, 900_000, 100_000, false)
        val cota = EquipoDeBuild.proximasMejoras(rev, 44, "Crusader", m, d, 900_000, 100_000, pasos).single { it.texto.startsWith("${d.objeto(COTA)!!.nombre} +8") }
        val e = tabla.esperado(equipo(COTA), COTA, 8)!!
        assertEquals((e.zeny + e.material * d.objeto(ELUNIUM)!!.ventaNpc).roundToLong(), cota.costo)
        assertTrue(cota.costo > 540_000 && cota.relacion > 0, cota.toString())
    }

    // ── El MATQ del refino ──

    @Test fun `el refino del arma da tanto MATQ como ATQ, menos en el arco`() {
        assertEquals(20 to 20, Luchador.matkDeRefino("Staff", 3, 4))
        // Con sobre-refino (nivel 3, desde +6: 8 por nivel), como el motor: 1 al mínimo y el tope menos 1 al máximo.
        assertEquals(51 to 89, Luchador.matkDeRefino("Staff", 3, 10))
        assertEquals(57 to 107, Luchador.matkDeRefino("Musical", 4, 8))
        assertEquals(0 to 0, Luchador.matkDeRefino("Bow", 3, 5))
        assertEquals(1 to 39, Luchador.matkDeRefino("Bow", 3, 10))
    }

    private val int = Atributos(1, 1, 30, 80, 40, 1)
    private fun mago(refino: Int, servidor: Map<String, Long> = emptyMap(), sumar: Boolean = true) =
        Luchador.armar(60, int, 3000, servidor, listOf(puesta(BASTON, 2, refino)), d, "Wizard", sumarEquipo = sumar)

    @Test fun `el personaje proyectado lo lleva y el conectado sigue con lo del servidor`() {
        val (a, b) = mago(0) to mago(10)
        // Antes del 15 % del bastón.
        assertEquals(51 * 1.15, (b.matkMin - a.matkMin).toDouble(), 1.0)
        assertEquals(89 * 1.15, (b.matkMax - a.matkMax).toDouble(), 1.0)
        val s = mapOf("MATK mín" to 300L, "MATK máx" to 500L)
        assertEquals(300 to 500, mago(10, s, sumar = false).let { it.matkMin to it.matkMax })
    }

    @Test fun `subir el refino del arma puesta sube su ATQ y su MATQ`() {
        val yo = mago(4)
        val mas = yo.conRefinoDelArma(4, 5)
        assertEquals(yo.atkRefino + 5, mas.atkRefino)
        assertEquals(mago(5).matkMin.toDouble(), mas.matkMin.toDouble(), 1.0)
        assertEquals(mago(5).matkMax.toDouble(), mas.matkMax.toDouble(), 1.0)
    }

    @Test fun `al cambiar de arma se va el MATQ del refino de la que sale`() {
        val m = listOf(puesta(BASTON, 2, 7))
        val yo = Luchador.armar(60, int, 3000, mapOf("MATK mín" to 300L, "MATK máx" to 500L), m, d, "Wizard")
        val (min, max) = Luchador.matkDeRefino("Staff", 3, 7)
        // El mismo bastón a +0: solo cambia el refino (y su 15 %).
        val nuevo = assertNotNull(Proyeccion.conPieza(yo, m, d.objeto(BASTON)!!, d))
        assertEquals(300 - min * 1.15, nuevo.matkMin.toDouble(), 1.0)
        assertEquals(500 - max * 1.15, nuevo.matkMax.toDouble(), 1.0)
        // Y con el refino de la que entra, todo como estaba.
        val igual = nuevo.conRefinoDelArma(0, 7)
        assertEquals(300.0, igual.matkMin.toDouble(), 1.0)
        assertEquals(500.0, igual.matkMax.toDouble(), 1.0)
        assertEquals(35, igual.atkRefino)
    }

    @Test fun `al que pega con magia el refino del baston le vale`() {
        val magia = PerfilDeRunas(magia = true, pesos = mapOf("atk" to 0.0, "matk" to 0.2, "def" to 1.0))
        val o = d.objeto(BASTON)
        assertEquals(5 * 5 * 0.2, EquipoDeBuild.valor(o, 5, magia) - EquipoDeBuild.valor(o, 0, magia), 1e-9)
        assertEquals(5 * 5 * 0.2, DirectorDeEquipo.valorDeCopia(puesta(BASTON, 0, 5), d, magia), 1e-9)
        // El arco no da MATQ.
        assertEquals(0.0, EquipoDeBuild.valor(d.objeto(ARCO), 5, magia) - EquipoDeBuild.valor(d.objeto(ARCO), 0, magia), 1e-9)
    }

    // ── Las cartas que pierden su bono ──

    @Test fun `la forja sola se para antes de que la carta pierda su bono`() {
        val cota = puesta(COTA, 16, 5, CABRA)
        assertEquals(5, CartasQuePierden.limite(cota))
        val m = listOf(cota, suelta(ELUNIUM, 50))
        fun pasos(p: EnMochila) = PlanDeRefino.evaluar(listOf(p, m[1]), d, 1_000_000, 0, false, limite = CartasQuePierden::limite)
        assertTrue(pasos(cota).isEmpty())
        assertNull(PlanDeRefino.siguiente(cota, 16L, m, d, 1_000_000, 0, false, limite = CartasQuePierden::limite))
        assertEquals(5, pasos(cota.copy(refino = 4)).single().paso.a)
        // A mano se puede igual, y sin esa carta sigue hasta el tope.
        assertNotNull(PlanDeRefino.aMano(cota.indice, m, d, 1_000_000, 0))
        assertEquals(6, pasos(cota.copy(cartas = listOf(0, 0, 0, 0))).single().paso.a)
        // Si ya la perdió (+6 o más), no queda nada que cuidar.
        assertEquals(7, pasos(cota.copy(refino = 6)).single().paso.a)
    }

    @Test fun `la que da la mitad desde +5 se queda en +4`() {
        val p = puesta(ESCUDO, 32, 4, ACIDO_AZUL, CABRA)
        assertEquals(4, CartasQuePierden.limite(p))
        assertEquals("desde +5, la ${d.objeto(ACIDO_AZUL)!!.nombre} da la mitad o menos", CartasQuePierden.aviso(p, d))
        assertEquals("desde +6, la ${d.objeto(CABRA)!!.nombre} pierde su bono", CartasQuePierden.aviso(p.copy(refino = 5), d))
        assertNull(CartasQuePierden.aviso(p.copy(refino = 6), d))
    }

    // ── El equipo puesto, en el informe ──

    @Test fun `el equipo puesto sale entero, con refino, cartas, encajes y lo que suma`() {
        val m = listOf(puesta(COTA, 16, 5), puesta(BASTON, 2, 7, CABRA), puesta(ESCUDO, 32, 4), puesta(2608, 8),
            EnMochila(i++, 1750, 10, 1234, 0x8000L, 0), suelta(ELUNIUM, 9))
        val t = EquipoPuesto.texto(m, d)
        val baston = d.objeto(BASTON)!!.nombre
        assertTrue(t.startsWith("Arma: $baston +7 [${d.objeto(CABRA)!!.nombre}; 1 encaje libre] · Escudo: ${d.objeto(ESCUDO)!!.nombre} +4 · Armadura: ${d.objeto(COTA)!!.nombre} +5 · "), t)
        // Con un bastón no se gastan flechas: el juego las marca puestas igual (v1.355).
        assertTrue("Munición" !in t, t)
        assertTrue("vacío: Capa, Zapatos, Cabeza (arriba), Cabeza (medio), Cabeza (abajo), Accesorio der." in t, t)
        assertTrue(t.endsWith("el refino suma ATQ +35 (y de 1 a 16 más al azar en cada golpe), MATQ +36 a +50, DEF +6"), t)
        assertTrue(d.objeto(ELUNIUM)!!.nombre !in t, t)
    }

    @Test fun `el arma de dos manos no deja el escudo vacio, y sin mochila no hay linea`() {
        val t = EquipoPuesto.texto(listOf(puesta(ARCO, 34)), d)
        assertTrue(t.startsWith("Arma (dos manos): ${d.objeto(ARCO)!!.nombre} +0 · vacío: Armadura, Capa"), t)
        assertTrue("Escudo" !in t && "suma" !in t, t)
        assertEquals("", EquipoPuesto.texto(emptyList(), d))
        assertEquals("nada puesto", EquipoPuesto.texto(listOf(suelta(ELUNIUM, 1)), d))
    }
}
