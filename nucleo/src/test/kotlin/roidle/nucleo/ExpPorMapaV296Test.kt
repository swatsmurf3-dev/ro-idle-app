package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * La EXP por mapa como la da el juego (v1.296): la de cada monstruo tal cual (sin escalarla a la «EXP media» del catálogo de mapas), con la
 * diferencia de nivel y la etapa sin decimales, los bonos sumados, los Elite solo donde salen y lo medido sin los bonos temporales.
 */
class ExpPorMapaV296Test {
    private val datos = DatosDelJuego.delRecurso()
    private val t = datos.combate!!
    private val espada = EnMochila(1, 1101, 4, 1, 0x02, 0)
    private val camisa = EnMochila(2, 2301, 4, 1, 0x10, 0)

    private fun espadachin(nivel: Int, str: Int = 50) =
        Luchador.armar(nivel, Atributos(str, 20, 20, 1, 30, 1), 3000, emptyMap(), listOf(espada, camisa), datos, "Swordman")

    /** La tabla del juego (tabelas.json, `penalidadeDeNivel`): desde la diferencia 0 (con menos, 100 %); 16 o más, 40 %. */
    private val tasas = listOf(100, 100, 100, 102, 105, 107, 110, 112, 115, 117, 120, 100, 100, 100, 100, 100, 40)

    private fun tasa(dif: Int) = tasas[dif.coerceIn(0, tasas.lastIndex)]

    /** Un catálogo con la tabla del juego y, para cada mapa, la «EXP media» que se le pase. */
    private fun catalogo(vararg mapas: Pair<String, Double>) = Catalogo(
        mapas.map { (id, exp) -> MapaDelCatalogo(id, id, "", 1, 1, 1.0, 99, emptyList(), exp, exp, false) }, 0, tasas, emptyMap(), null, null)

    @Test
    fun `la EXP de un abate como la da el juego`() {
        // El cliente del juego («Para você»): max(1, ⌊⌊EXP × diferencia / 100⌋ × etapa / 100⌋).
        assertEquals(21L, MotorDeCaza.expPorAbate(7, 105, 300))     // 7,35 → 7; × 300 % = 21
        assertEquals(15L, MotorDeCaza.expPorAbate(5, 117, 300))     // 5,85 → 5; × 300 % = 15 (sin cortar, 17,55)
        assertEquals(1L, MotorDeCaza.expPorAbate(3, 100, 40))       // 1,2 → 1
        assertEquals(1L, MotorDeCaza.expPorAbate(1, 100, 40))       // 0,4 → 0: al menos 1
        assertEquals(26L, MotorDeCaza.expPorAbate(67, 40, 100))     // 26,8 → 26
        assertEquals(960L, MotorDeCaza.expPorAbate(1000, 120, 80))
        // Sin pasarse con la EXP de un MVP en la etapa de 300 %.
        assertEquals(3_000_000_000L, MotorDeCaza.expPorAbate(1_000_000_000, 100, 300))
    }

    @Test
    fun `la EXP media del catálogo ya no mueve la de cada monstruo`() {
        val yo = espadachin(5)
        MotorDeCaza.olvidarCalculos()
        val a = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, catalogo("prt_fild08" to 3.0), corregir = false))
        MotorDeCaza.olvidarCalculos()
        val b = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, catalogo("prt_fild08" to 9.0), corregir = false))
        assertEquals(a.expHora, b.expHora, 1e-9)
        assertEquals(a.expClaseHora, b.expClaseHora, 1e-9)
        // Cada monstruo con su diferencia de nivel y la etapa del nivel 5 (300 %), sin decimales: Lunático 6 → 18, Poring 2 → 6.
        for (p in a.peleas) {
            assertEquals(MotorDeCaza.expPorAbate(p.monstruo.exp, tasa(p.monstruo.nivel - 5), 300).toDouble(), p.exp, 1e-9, p.monstruo.nombre)
            assertEquals(MotorDeCaza.expPorAbate(p.monstruo.expClase, tasa(p.monstruo.nivel - 5), 300).toDouble(), p.expClase, 1e-9, p.monstruo.nombre)
        }
        // Lo de cada abate: los de cada uno por cuántos hay, con el 2 % de los Elite (aquí todos pueden salir Elite).
        val cuantos = datos.mapas.getValue("prt_fild08").spawn.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
        val unicos = a.peleas.distinctBy { it.monstruo.id }
        val porAbate = unicos.sumOf { it.exp * cuantos.getValue(it.monstruo.id) } / unicos.sumOf { cuantos.getValue(it.monstruo.id).toDouble() }
        assertEquals(porAbate * MotorDeCaza.ELITE_PROMEDIO, a.expHora / a.abatesHora, 1e-9)
    }

    @Test
    fun `con más nivel que el monstruo no se corta y con 16 o más de diferencia queda el 40 por ciento`() {
        val yo = espadachin(40)
        MotorDeCaza.olvidarCalculos()
        val r = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, catalogo(), corregir = false))
        // Monstruos de nivel 1 a 3 para el 40: la etapa (80 %) y nada por la diferencia.
        for (p in r.peleas) assertEquals(MotorDeCaza.expPorAbate(p.monstruo.exp, 100, 80).toDouble(), p.exp, 1e-9, p.monstruo.nombre)
        assertEquals(40, catalogo().tasaExp(20))
        assertEquals(120, catalogo().tasaExp(10))
        assertEquals(100, catalogo().tasaExp(-30))
    }

    @Test
    fun `los Elite solo donde salen`() {
        val comun = datos.monstruos.values.first { !it.jefe && !it.mini }
        val mini = datos.monstruos.values.first { it.mini }
        val mvp = datos.monstruos.values.first { it.jefe }
        assertEquals(1.02, MotorDeCaza.elite(comun), 1e-9)
        assertEquals(1.0, MotorDeCaza.elite(mini), 1e-9)
        assertEquals(1.0, MotorDeCaza.elite(mvp), 1e-9)
        assertEquals(1.0, MotorDeCaza.elite(comun, guarida = true), 1e-9)
        // En el Monasterio maldito (3) dos de cada tres son mini jefes y en la Guarida ninguno nace Elite: la EXP de cada abate es la de
        // cada uno por cuántos hay, con el 2 % solo en los que pueden salir Elite.
        for (mapa in listOf("abbey03", "pay_d03_i")) {
            val info = datos.mapas.getValue(mapa)
            MotorDeCaza.olvidarCalculos()
            val r = assertNotNull(MotorDeCaza.rendimiento(mapa, espadachin(90, 90), datos, catalogo(), corregir = false), mapa)
            val cuantos = info.spawn.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
            val unicos = r.peleas.distinctBy { it.monstruo.id }
            val total = unicos.sumOf { cuantos.getValue(it.monstruo.id).toDouble() }
            val conElite = unicos.sumOf { it.exp * cuantos.getValue(it.monstruo.id) * MotorDeCaza.elite(it.monstruo, info.guarida) } / total
            val sinElite = unicos.sumOf { it.exp * cuantos.getValue(it.monstruo.id) } / total
            assertEquals(conElite, r.expHora / r.abatesHora, conElite * 1e-9, mapa)
            assertTrue(conElite < sinElite * MotorDeCaza.ELITE_PROMEDIO - 1e-6, mapa)
            // La pelea con un Elite de triple vida no sale entre los mini jefes ni en la Guarida.
            if (info.guarida) assertTrue(r.notas.none { it.startsWith("Elite:") }, r.notas.toString())
        }
        assertTrue(datos.mapas.getValue("pay_d03_i").guarida)
    }

    @Test
    fun `los bonos de EXP se suman`() {
        val yo = espadachin(20)
        val lobo = datos.monstruos.values.first { !it.jefe && it.raza == "Brute" && it.exp >= 100 }
        val sin = MotorDeCaza.pelea(yo, lobo, t, 1.0, 100) { 0 }
        val con = MotorDeCaza.pelea(yo.copy(expPct = 22, efectos = Efectos(expRaza = mapOf("Brute" to 10))), lobo, t, 1.0, 100) { 0 }
        // +10 % por la carta de raza y +22 % del Banquete de Njord: +32 % (antes 1,1 × 1,22 = +34,2 %).
        assertEquals(sin.exp * 1.32, con.exp, 1e-9)
        assertEquals(sin.expClase * 1.32, con.expClase, 1e-9)
        assertEquals(lobo.exp.toDouble(), sin.exp, 1e-9)
    }

    @Test
    fun `lo medido va sin los bonos temporales`() {
        assertEquals(1.0, BonoDeExp.sinTemporales(emptySet())!!, 1e-12)
        // El VIP se queda: dura el mes y la EXP que se aprende de cada mapa es la que da con él.
        assertEquals(1.0, BonoDeExp.sinTemporales(setOf(BonoDeExp.ESTADO_VIP))!!, 1e-12)
        // El manual (+50 %): de 150 quedan 100; con el VIP, de 180 quedan 130 (se suman, no se multiplican).
        assertEquals(100.0 / 150, BonoDeExp.sinTemporales(setOf(923))!!, 1e-12)
        assertEquals(130.0 / 180, BonoDeExp.sinTemporales(setOf(BonoDeExp.ESTADO_VIP, 923))!!, 1e-12)
        // La comida (+20 %), la Galleta (+20 %) y la Twitch (+10 %).
        assertEquals(100.0 / 150, BonoDeExp.sinTemporales(setOf(BonoDeExp.ESTADO_COMIDA, BonoDeExp.ESTADO_GALLETA, BonoDeExp.ESTADO_TWITCH))!!, 1e-12)
        // El Cofre (+50 %) con el manual y el voto (+25 %): 125, bajo el tope.
        val cofre50 = BonoDeExp.ESTADOS_COFRE.getValue(50)
        assertEquals(100.0 / 225, BonoDeExp.sinTemporales(setOf(923, BonoDeExp.ESTADO_VOTO, cofre50))!!, 1e-12)
        // Con el VIP, el tope de +150 % corta solo la parte del Cofre: 30 + 75 + 45.
        assertEquals(130.0 / 250, BonoDeExp.sinTemporales(setOf(BonoDeExp.ESTADO_VIP, 923, BonoDeExp.ESTADO_VOTO, cofre50))!!, 1e-12)
        // Un bono solo de clase no toca la EXP de base.
        assertEquals(1.0, BonoDeExp.sinTemporales(setOf(312))!!, 1e-12)
        // Con el evento de EXP del servidor o la live no se sabe cuánto dan: esa EXP no se mide.
        assertNull(BonoDeExp.sinTemporales(setOf(BonoDeExp.ESTADO_EVENTO)))
        assertNull(BonoDeExp.sinTemporales(setOf(BonoDeExp.ESTADO_VIP, BonoDeExp.ESTADO_LIVE)))
    }

    @Test
    fun `sin tus números de combate la EXP por monstruo también es la de cada uno`() {
        val cat = catalogo("prt_fild08" to 50.0)
        val (exp, tasa) = assertNotNull(Recomendador.expPorMonstruo("prt_fild08", 1, cat, datos))
        val spawn = datos.mapas.getValue("prt_fild08").spawn.mapNotNull { (id, n) -> datos.monstruo(id, "prt_fild08")?.takeIf { !it.jefe }?.let { it to n } }
        val esperado = spawn.sumOf { (m, n) -> MotorDeCaza.expPorAbate(m.exp, tasa(m.nivel - 1), 300) * n.toDouble() } / spawn.sumOf { it.second }
        assertEquals(esperado, exp, 1e-9)
        assertEquals(100, tasa)
        // La «EXP media» del catálogo (aquí 50) no cuenta.
        assertTrue(exp < 50)
        assertNull(Recomendador.expPorMonstruo("no_existe", 1, cat, datos))
    }
}
