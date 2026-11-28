package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.173: lo que mostró el diagnóstico de la v1.171 (KnightSkuner, SarenixX, Redingo y Stravline cazando la Pesadilla del pase).
 */
class DiagnosticoV173Test {
    private val d = DatosDelJuego.delRecurso()
    private val t = d.combate!!
    private val pesadilla = d.monstruos[1061]!!

    // ── El elemento de la bala ──────────────────────────────────────────────────────────────────────────────────────────────

    private fun pistolero(bala: Int): Luchador {
        val arma = d.objeto(13100)!!.equipo!!
        val mochila = listOf(EnMochila(1, 13100, 4, 1, arma.donde.toLong(), 0), EnMochila(2, bala, 10, 5000, 32768, 0))
        return Luchador.armar(59, Atributos(1, 56, 1, 11, 63, 1), 1951, emptyMap(), mochila, d, "Gunslinger")
    }

    @Test fun `el golpe normal y Rajada Certeira usan el elemento de la bala puesta`() {
        val plata = pistolero(13201)
        val comun = pistolero(13200)
        assertEquals(6, plata.elementoAtaque, "Proyectil de Plata: sagrado")
        assertEquals(0, comun.elementoAtaque, "Proyectil: neutro")
        // La Pesadilla es fantasma 3: la bala neutra casi no la hiere y la de plata sí (antes las dos salían neutras).
        val golpePlata = MotorDeCaza.golpe(plata, pesadilla, t)
        val golpeComun = MotorDeCaza.golpe(comun, pesadilla, t)
        assertTrue(golpePlata > golpeComun * 2, "plata $golpePlata · común $golpeComun")
        // Rajada Certeira (elemento del arma): con la de plata hiere lo mismo que su golpe, no como neutra.
        val rajada = assertNotNull(d.habilidad(515, 4, ""))
        val pelea = MotorDeCaza.pelea(plata, pesadilla, t, 1.0, 100) { 0 }
        val conPlata = EstrategiaDeHabilidades.danoPorUso(plata, pelea, rajada, t)
        val conComun = EstrategiaDeHabilidades.danoPorUso(comun, MotorDeCaza.pelea(comun, pesadilla, t, 1.0, 100) { 0 }, rajada, t)
        assertTrue(conPlata > conComun * 2, "Rajada con plata $conPlata · con la común $conComun")
        // Y el golpe normal de la pelea también: antes la Pesadilla salía casi inmortal para el pistolero.
        assertTrue(pelea.danoPorGolpe > MotorDeCaza.pelea(comun, pesadilla, t, 1.0, 100) { 0 }.danoPorGolpe * 2)
    }

    // ── Las habilidades de lanza ────────────────────────────────────────────────────────────────────────────────────────────

    @Test fun `Perforar y las demas de lanza solo valen con lanza`() {
        for (id in listOf(56, 57, 58, 59, 397)) {
            assertFalse(ReglasHabilidades.compatibleArma(id, "1hSword"), "habilidad $id con espada")
            assertTrue(ReglasHabilidades.compatibleArma(id, "2hSpear"), "habilidad $id con lanza de dos manos")
            assertTrue(ReglasHabilidades.compatibleArma(id, "1hSpear"), "habilidad $id con lanza de una mano")
        }
        assertFalse(ReglasHabilidades.compatibleArma(136, "Dagger")); assertTrue(ReglasHabilidades.compatibleArma(136, "Katar"))
        assertFalse(ReglasHabilidades.compatibleArma(148, "Musical")); assertTrue(ReglasHabilidades.compatibleArma(148, "Bow"))
        // Golpe Fulminante, con cualquiera.
        assertTrue(ReglasHabilidades.compatibleArma(5, "1hSword")); assertTrue(ReglasHabilidades.compatibleArma(5, "2hSpear"))
    }

    // ── El Caballero de lanza con espada ────────────────────────────────────────────────────────────────────────────────────

    private fun build(id: String) = d.builds.first { it.id == id }

    private fun caballero(): Pair<List<EnMochila>, Luchador> {
        val flamberge = d.objeto(1129)!!.equipo!!
        val mochila = listOf(EnMochila(1, 1129, 4, 1, flamberge.donde.toLong(), 1), EnMochila(2, 2103, 4, 1, 32, 0))
        val yo = Maestrias.aplicar(Luchador.armar(61, Atributos(49, 1, 26, 51, 35, 1), 4839, emptyMap(), mochila, d, "Knight"),
            mapOf(Maestrias.MAESTRIA_ESPADA to 10, Maestrias.MAESTRIA_LANZA to 10, Maestrias.MAESTRIA_DOS_MANOS to 1), emptySet())
        return mochila to yo
    }

    private val golpe = d.habilidad(5, 10, "")!!
    private val perforar = d.habilidad(56, 10, "")!!

    @Test fun `el caballero de build de lanza deja la espada por una lanza de la plaza, medida con Perforar`() {
        // KnightSkuner al 61: Flamberge +1 y Broquel, 899 mil zeny, Golpe Fulminante configurado y Perforar 10 aprendido. Su build pide
        // lanza de dos manos y el Maestro Espada y Lanca de la plaza las vende.
        val (mochila, yo) = caballero()
        val lanca = build("cavaleiro-lanca")
        assertEquals(setOf("2hSpear"), DirectorDeEquipo.armasDeLaBuild(lanca, false, 61, "Knight", d))
        for (mapa in listOf("moc_pryd04", "gef_fild08")) {
            val inf = DirectorDeEquipo.evaluar("Knight", yo, "Knight", lanca, false, mapa, mochila, d, null, 899_771, 100_000, 24.0, 5,
                emptySet(), Pociones.de(emptyList(), d), 1.0, listOf(golpe), 363, aprendidas = listOf(golpe, perforar))
            val plan = assertNotNull(inf.plan, "$mapa: ${inf.notas.take(2)}")
            assertEquals("2hSpear", plan.objeto.equipo?.armaTipo, "$mapa: ${plan.razon}")
            assertTrue(plan.cambioDeBuild, plan.razon)
            assertEquals("prontera", plan.tienda?.mapa, plan.razon)
            // Con Perforar contra sus grandes rinde mucho más (antes se medía con Golpe Fulminante y no llegaba al mínimo).
            assertTrue(plan.mejora >= 20.0, "$mapa: ${plan.razon}")
        }
    }

    // ── Las praças de los acompañantes durante el pase ──────────────────────────────────────────────────────────────────────

    @Test fun `durante el pase va a su praca de a uno y solo si el monstruo no es de su mision`() {
        // La Pesadilla era de la misión de Stravline: Redingo puede ir, Stravline no.
        assertEquals(null, PracaDuranteElPase.motivo("Redingo", setOf("Stravline"), otroEnSuPraca = false))
        assertTrue(PracaDuranteElPase.motivo("Stravline", setOf("Stravline"), otroEnSuPraca = false)!!.contains("mi misión"))
        // Con otro adentro de la suya (o en su fila), espera su turno.
        assertTrue(PracaDuranteElPase.motivo("Redingo", setOf("Stravline"), otroEnSuPraca = true)!!.contains("de a uno"))
        // Mientras el pase no dice para quién es el monstruo (recién arrancado), nadie se va.
        assertTrue(PracaDuranteElPase.motivo("Redingo", null, otroEnSuPraca = false) != null)
        // El nombre, sin importar mayúsculas.
        assertTrue(PracaDuranteElPase.motivo("stravline", setOf("Stravline"), otroEnSuPraca = false) != null)
    }

    @Test fun `con la lanza y la espada medidas igual no se infla la ganancia`() {
        // Sin Perforar entre lo aprendido, la lanza se mide con Golpe Fulminante, igual que la espada: su ganancia es la del arma sola,
        // menor que con Perforar.
        val (mochila, yo) = caballero()
        val lanca = build("cavaleiro-lanca")
        fun mejora(aprendidas: List<HabilidadOfensiva>): Double =
            DirectorDeEquipo.evaluar("Knight", yo, "Knight", lanca, false, "moc_pryd04", mochila, d, null, 899_771, 100_000, 24.0, 5,
                emptySet(), Pociones.de(emptyList(), d), 1.0, listOf(golpe), 363, aprendidas = aprendidas).plan
                ?.takeIf { it.objeto.equipo?.armaTipo == "2hSpear" }?.mejora ?: 0.0
        assertTrue(mejora(listOf(golpe, perforar)) > mejora(listOf(golpe)) + 10.0, "${mejora(listOf(golpe, perforar))} · ${mejora(listOf(golpe))}")
    }
}
