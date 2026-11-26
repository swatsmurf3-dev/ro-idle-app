package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Un personaje de INT baja también usa sus habilidades de ataque (antes quedaba en solo golpe básico). */
class PresupuestoSpTest {
    private val datos = DatosDelJuego.delRecurso()
    private val yo = Luchador.armar(45, Atributos(60, 30, 40, 1, 25, 1), 3000, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 34, 0)), datos)
    private val bash = datos.habilidad(5, 10, "Golpe Fuerte")!!

    @Test fun aunqueElSpNoAlcanceParaTodoElMasRentableLlevaLaHabilidad() {
        for (mapa in listOf("moc_fild02", "moc_fild12", "pay_dun00")) {
            // Con 150 de SP regenera ~1 200 por hora: no alcanza para usar Golpe Fuerte en todos los encuentros de ninguna especie.
            val p = assertNotNull(HabilidadesPorMonstruo.elegir(mapa, yo, datos, null, emptySet(), listOf(bash), 150))
            assertTrue(p.porMonstruo.values.any { it?.id == 5 }, "$mapa: ${p.razon}")
            assertTrue(p.ahorroPct > 0, "$mapa: ${p.razon}")
            val c = ConfigDeRol.aplicar(JSONObject("""{"modoDeAtaque":"apenas-basico"}"""),
                PerfilDeCombate("Espadachin", 1, 45, yo.atributos, 3000, yo.armaTipo, mapOf(5 to 10)), Rol.CUERPO, false, false, p, false)
            assertEquals("skills-e-basico", EditarConfig.modo(c), mapa)
            assertTrue(5 in LecturaCombate.ataques(c), mapa)
        }
    }

    @Test fun conMasSpLaHabilidadLlegaAMasMonstruos() {
        val poco = assertNotNull(HabilidadesPorMonstruo.elegir("moc_fild02", yo, datos, null, emptySet(), listOf(bash), 150))
        val mucho = assertNotNull(HabilidadesPorMonstruo.elegir("moc_fild02", yo, datos, null, emptySet(), listOf(bash), 2000))
        assertTrue(mucho.porMonstruo.values.count { it != null } >= poco.porMonstruo.values.count { it != null })
        assertTrue(mucho.ahorroPct >= poco.ahorroPct)
    }

    @Test fun dondeNoConvieneSigueConGolpeNormal() {
        // Monstruos que caen en 1–2 golpes: la habilidad no ahorra tiempo.
        val p = assertNotNull(HabilidadesPorMonstruo.elegir("pay_fild04", yo, datos, null, emptySet(), listOf(bash), 150))
        assertTrue(p.porMonstruo.values.all { it == null }, p.razon)
    }
}
