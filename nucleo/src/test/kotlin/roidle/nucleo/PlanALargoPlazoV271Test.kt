package roidle.nucleo

import org.junit.Test
import roidle.nucleo.PlanALargoPlazo.Inversion
import roidle.nucleo.PlanALargoPlazo.Tipo
import roidle.nucleo.PlanALargoPlazo.Tramo
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.271: el plan a largo plazo decide. El zeny vale lo que adelanta la ruta al 99 lo que se compra con él (antes, 1 zeny = 10 EXP
 * siempre): con algo por pagar que espera zeny, el mapa de más zeny gana; sin nada que lo espere, manda la EXP.
 */
class PlanALargoPlazoV271Test {
    private val P = PlanALargoPlazo

    /** 10 tramos de 10 h (niveles 10 a 39) a 10.000 z/h: 100 h y 1.000.000 z sin compras. */
    private val ruta = (0 until 10).map { Tramo(10.0, 10_000.0, 10 + it * 3, 12 + it * 3) }

    /** Un arma de 500.000 z que sube la EXP un 50 %: la app la paga con el 60 % del saldo (833.333 z). */
    private val arma = Inversion("Arma", Tipo.PIEZA, 500_000, 0.5, saldoMinimo = (500_000 / 0.6).toLong(), id = 1)

    @Test fun `sin nada por pagar el zeny no adelanta nada y manda la EXP`() {
        val p = assertNotNull(P.precio(ruta, 0, 0, emptyList(), expRef = 100_000.0, zenyRef = 10_000.0))
        assertEquals(0.0, p.horasPorZeny)
        assertEquals(0.0, p.expPorZeny)
        assertEquals(100.0, p.horas, 1e-6)
        assertTrue(p.esperanZeny.isEmpty())
        assertTrue("casi no adelanta" in p.texto(), p.texto())
        // El mapa de más EXP gana aunque dé menos zeny (antes, el de más zeny: 1 zeny = 10 EXP).
        val masExp = BonoDeExp.valorDelMapa(5_000.0, 100_000.0, 0.0, 0.0, false, p.expPorZeny)
        val masZeny = BonoDeExp.valorDelMapa(20_000.0, 85_000.0, 0.0, 0.0, false, p.expPorZeny)
        assertTrue(masExp > masZeny)
        assertTrue(BonoDeExp.valorDelMapa(5_000.0, 100_000.0, 0.0, 0.0, false) < BonoDeExp.valorDelMapa(20_000.0, 85_000.0, 0.0, 0.0, false))
        // Con el mismo EXP, el zeny desempata.
        assertTrue(BonoDeExp.valorDelMapa(20_000.0, 100_000.0, 0.0, 0.0, false, 0.0) > BonoDeExp.valorDelMapa(5_000.0, 100_000.0, 0.0, 0.0, false, 0.0))
    }

    @Test fun `una compra que espera zeny le da precio y el mapa de mas zeny gana`() {
        val p = assertNotNull(P.precio(ruta, 0, 0, listOf(arma), expRef = 100_000.0, zenyRef = 10_000.0))
        // Sin zeny de más: se compra a las 83,3 h de ruta (833.333 z) y lo que queda va un 50 % más rápido.
        val c = p.compras.single()
        assertEquals(83.333, c.hora, 1e-2)
        assertEquals(83.333 + 16.667 / 1.5, p.horas, 1e-2)
        assertEquals(100.0, p.horasSinCompras, 1e-9)
        // Con 20.000 z de más (2 h del mapa de la ruta) llega 2 h antes: ahorra 2 − 2/1,5 = 0,667 h.
        assertEquals(0.667 / 20_000, p.horasPorZeny, 1e-7)
        assertEquals(1 / 3.0, p.parteZeny, 1e-3)
        assertEquals(5.0, p.expPorZeny, 1e-2)
        assertEquals(listOf(arma), p.esperanZeny)
        assertTrue(p.texto().contains("Arma") && (p.texto().contains("5.00 EXP") || p.texto().contains("5,00 EXP")), p.texto())
        assertTrue(P.textoCorto(p.expPorZeny).startsWith("1 zeny ≈ 5"), P.textoCorto(p.expPorZeny))
        assertEquals("el zeny casi no adelanta tu ruta: manda la EXP", P.textoCorto(0.0))
        // Ahora gana el mapa de más zeny.
        assertTrue(BonoDeExp.valorDelMapa(20_000.0, 85_000.0, 0.0, 0.0, false, p.expPorZeny) > BonoDeExp.valorDelMapa(5_000.0, 100_000.0, 0.0, 0.0, false, p.expPorZeny))
        // Coherente con la ruta: una hora en su mapa vale su EXP entre lo que no es zeny.
        assertEquals(100_000.0 / (1 - p.parteZeny), BonoDeExp.valorDelMapa(10_000.0, 100_000.0, 0.0, 0.0, false, p.expPorZeny), 1.0)
        assertTrue("textoRuta: ${p.textoRuta()}") { p.textoRuta().startsWith("Con lo que la app compra y refina por el camino: ~94 h") }
    }

    @Test fun `lo que espera nivel no lo apura el zeny`() {
        // Con zeny de sobra, el arma de nivel 25 se compra al llegar a 25 con o sin zeny de más.
        val deNivel = arma.copy(nivel = 25)
        val p = assertNotNull(P.precio(ruta, 5_000_000, 0, listOf(deNivel), 100_000.0, 10_000.0))
        assertEquals(0.0, p.horasPorZeny)
        assertTrue(p.esperanZeny.isEmpty())
        assertEquals(25.0, p.compras.single().nivel, 1e-6)
        // Sin zeny, sí lo espera.
        val pobre = assertNotNull(P.precio(ruta, 0, 0, listOf(deNivel), 100_000.0, 10_000.0))
        assertTrue(pobre.horasPorZeny > 0)
        // La reserva no se toca: con 5.000.000 z y 4.900.000 de reserva no alcanza.
        val conReserva = assertNotNull(P.precio(ruta, 5_000_000, 4_900_000, listOf(arma), 100_000.0, 10_000.0))
        assertTrue(conReserva.compras.single().hora > 0)
    }

    @Test fun `el zeny no pesa mas que el tope`() {
        // Una compra que hace la caza 11 veces más rápida: cada hora de zeny ahorraría 0,91 h; el tope lo deja en el 75 %.
        val enorme = Inversion("Enorme", Tipo.PIEZA, 300_000, 10.0, saldoMinimo = 500_000, id = 7)
        val p = assertNotNull(P.precio(ruta, 0, 0, listOf(enorme), 100_000.0, 10_000.0))
        assertEquals(P.PARTE_MAX, p.parteZeny, 1e-9)
        assertEquals(100_000.0 * (P.PARTE_MAX / 10_000.0) / (1 - P.PARTE_MAX), p.expPorZeny, 1e-6)
    }

    @Test fun `los refinos de una pieza van en orden`() {
        // El paso 5 rinde más por zeny que el 4, pero va después.
        val r4 = Inversion("Arma +4 → +5", Tipo.REFINO, 50_000, 0.01, cadena = "arma", paso = 4, id = 1)
        val r5 = Inversion("Arma +5 → +6", Tipo.REFINO, 10_000, 0.05, cadena = "arma", paso = 5, id = 2)
        val s = P.simular(ruta, 1_000_000.0, 0.0, listOf(r5, r4))
        assertEquals(listOf(r4, r5), s.compras.map { it.inversion })
        // Sin el paso 4 pagado, el 5 no se hace aunque sobre el zeny.
        val sinZenyParaEl4 = P.simular(ruta.take(1), 20_000.0, 0.0, listOf(r5, r4.copy(costo = 900_000)))
        assertTrue(sinZenyParaEl4.compras.isEmpty())
    }

    @Test fun `sin ruta o sin EXP no hay precio y se usa lo de siempre`() {
        assertNull(P.precio(emptyList(), 0, 0, listOf(arma), 100_000.0, 10_000.0))
        assertNull(P.precio(ruta, 0, 0, listOf(arma), 0.0, 10_000.0))
        assertNull(P.precio(ruta, 0, 0, listOf(arma), 100_000.0, 0.0))
        for (porExp in listOf(false, true)) for ((z, e) in listOf(1_000.0 to 50_000.0, 30_000.0 to 2_000.0))
            assertEquals(BonoDeExp.valorDelMapa(z, e, 300.0, 50.0, porExp), BonoDeExp.valorDelMapa(z, e, 300.0, 50.0, porExp, null))
        // Con un bono de EXP para aprovechar, la EXP manda aunque el zeny valga.
        assertEquals(BonoDeExp.valorDelMapa(9_000.0, 1_000.0, 0.0, 0.0, true), BonoDeExp.valorDelMapa(9_000.0, 1_000.0, 0.0, 0.0, true, 5.0))
    }

    @Test fun `el grupo usa el promedio de los que tienen plan`() {
        val a = assertNotNull(P.precio(ruta, 0, 0, listOf(arma), 100_000.0, 10_000.0))
        val b = assertNotNull(P.precio(ruta, 0, 0, emptyList(), 100_000.0, 10_000.0))
        assertEquals((a.expPorZeny + b.expPorZeny) / 2, P.expPorZenyDelGrupo(listOf(a, null, b))!!, 1e-9)
        assertNull(P.expPorZenyDelGrupo(listOf(null, null)))
    }

    // Con los datos del juego: un Espadachín de la build del Cruzado.
    private val d = DatosDelJuego.delRecurso()
    private val crux = d.builds.first { it.id == "templario-crux" }
    private var i = 1
    private fun puesta(id: Int, donde: Long, refino: Int = 0) = EnMochila(i++, id, if (donde == 2L) 4 else 5, 1, donde, refino)

    @Test fun `con los datos del juego lo que falta pagar sale de la build y del arma`() {
        MotorDeCaza.olvidarCalculos()
        // Con 30 Emveretarcon sueltos (el material del arma de nivel 2).
        val mochila = listOf(puesta(1122, 2), puesta(2339, 16), puesta(2224, 768), EnMochila(i++, 1011, 3, 30, 0L, 0))
        val yo = Luchador.armar(20, Atributos(40, 20, 20, 1, 15, 1), 700, emptyMap(), mochila, d, "Swordman")
        val pocion = Pociones.de(listOf(501), d)
        val r = PlanificadorDeRuta.planear(yo, "Swordman", null, mochila, 0, 0, d, null, crux, 1.0, pocion, evaluarCompras = false)
        val mapas = PlanificadorDeRuta.mapasPara(20, d, null)
        val ref = assertNotNull(P.mejor(yo, mapas, d, null, emptySet(), pocion, 1.0, null, 0))
        val inv = P.inversiones(yo, mapas, crux, "Swordman", mochila, d, null, emptySet(), pocion, 1.0, null, 0)
        val p = assertNotNull(P.precio(P.tramos(r), 0, 0, inv, ref.expHora, ref.zenyHora))
        assertTrue(inv.any { it.tipo == Tipo.PIEZA }, "piezas: $inv")
        assertTrue(inv.filter { it.tipo == Tipo.PIEZA }.all { it.costo > 0 && it.ganancia >= 0 })
        assertTrue(inv.any { it.tipo == Tipo.PIEZA && it.nivel == 27 }, "las de la fase Espadachín II, desde el 27")
        val refinos = inv.filter { it.tipo == Tipo.REFINO }
        assertEquals(refinos.map { it.paso }, refinos.map { it.paso }.sorted())
        assertTrue(refinos.all { it.cadena == "arma" })
        assertEquals(inv.map { it.id }.toSet().size, inv.size)
        // El arma de la fase Cruzado (la elige el cálculo de armas): se vende, y sube la EXP.
        assertTrue(inv.any { it.nombre == d.objeto(1129)?.nombre && it.nivel == 47 && it.ganancia > 0 }, "Flamígera: $inv")
        // Lo que sube la EXP espera zeny: el zeny vale, y la ruta con las compras es más corta.
        assertTrue(p.expPorZeny > 0 && p.horas < p.horasSinCompras, "${p.expPorZeny} ${p.horas} ${p.horasSinCompras}")
        // Los refinos se pagan con el material de la mochila: sin él, ninguno (no lo vende ningún NPC).
        val sinMaterial = P.inversiones(yo, mapas, crux, "Swordman", mochila.filter { it.itemId != 1011 }, d, null, emptySet(), pocion, 1.0, null, 0)
        assertTrue(sinMaterial.none { it.tipo == Tipo.REFINO })
        // Sin la progresión de equipo, solo lo automático del asesor (aquí, nada); el que solo apoya, nada.
        assertTrue(P.inversiones(yo, mapas, crux, "Swordman", mochila, d, null, emptySet(), pocion, 1.0, null, 0, progresion = false).isEmpty())
        assertTrue(P.inversiones(yo, mapas, crux, "Swordman", mochila, d, null, emptySet(), pocion, 1.0, null, 0, apoyo = true).isEmpty())
    }

    @Test fun `con poco zeny se compra primero lo que mas sube la EXP por zeny`() {
        val mochila = listOf(puesta(1122, 2), puesta(2339, 16), puesta(2224, 768))
        val rev = assertNotNull(EquipoDeBuild.revisar(crux, 20, "Swordman", mochila, d))
        // Con 20.000 z, una compra hasta 12.000 (el 60 %): sin lo medido, la más barata de las ranuras vacías (el Calzado, 7.000 z).
        val sin = assertNotNull(DirectorDeEquipo.planDeLaBuild("X", "f", rev, 20_000, 0, d, conMochila = false))
        assertEquals(2403, sin.objeto.id)
        // Si la Bufanda sube la EXP un 5 % (deja cazar en un mapa mejor), va ella primero, y se dice.
        val con = assertNotNull(DirectorDeEquipo.planDeLaBuild("X", "f", rev, 20_000, 0, d, conMochila = false, ganancias = mapOf(2503 to 0.05)))
        assertEquals(2503, con.objeto.id)
        assertTrue("+5.0 % EXP/h" in con.razon || "+5,0 % EXP/h" in con.razon, con.razon)
        // Lo que casi no sube (menos del 0,2 %) no cambia el orden.
        assertEquals(2403, assertNotNull(DirectorDeEquipo.planDeLaBuild("X", "f", rev, 20_000, 0, d, conMochila = false, ganancias = mapOf(2503 to 0.001))).objeto.id)
        // Lo que sube cada objeto, de lo que falta pagar (el mayor si está dos veces; los refinos, no).
        val g = P.ganancias(listOf(Inversion("A", Tipo.PIEZA, 10, 0.02, itemId = 5), Inversion("A", Tipo.PIEZA, 10, 0.03, nivel = 27, itemId = 5),
            Inversion("R", Tipo.REFINO, 10, 0.5, cadena = "arma")))
        assertEquals(mapOf(5 to 0.03), g)
    }
}
