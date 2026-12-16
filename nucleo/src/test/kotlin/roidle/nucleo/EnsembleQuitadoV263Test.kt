package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.263 (Angel, a «¿Quito de la app las dos builds del Ensemble (Bardo y Bailarina) y paso a la de Tambor Ensordecedor a quien las
 * siga?»: «Si»). Tocaban el mismo Tambor Ensordecedor 5 que la pareja de daño (v1.262), en peor. Quedan dos parejas con dúo: la de
 * daño (Tambor Ensordecedor) y la de EXP (Percepción Mental). Lo que la app guardó para cada personaje pasa a la que la reemplaza
 * (`Preferencias.buildGuardada`, con `SeguirBuild.idVigente`).
 */
class EnsembleQuitadoV263Test {
    private val datos = DatosDelJuego.delRecurso()
    private val quitadas = listOf("bardo-ensemble", "odalisca-ensemble")

    @Test fun `las del Ensemble ya no estan y quien las seguia pasa a las de Tambor Ensordecedor`() {
        for (id in quitadas) {
            assertTrue(datos.builds.none { it.id == id }, id)
            assertTrue(BuildsClases.catalogo.none { it.id == id }, id)
        }
        assertEquals("bardo-tambor", SeguirBuild.idVigente("bardo-ensemble"))
        assertEquals("odalisca-tambor", SeguirBuild.idVigente("odalisca-ensemble"))
        assertEquals(quitadas.toSet(), SeguirBuild.QUITADAS.keys)
        // Las demás (y «-», sin build) no cambian.
        for (id in listOf("bardo-bragi", "odalisca-sp", "bardo-njord", "odalisca-tambor", "-")) assertEquals(id, SeguirBuild.idVigente(id))
        // La que la reemplaza está en la app y es de la misma clase.
        assertEquals("Bard", datos.builds.first { it.id == "bardo-tambor" }.camino.last())
        assertEquals("Dancer", datos.builds.first { it.id == "odalisca-tambor" }.camino.last())
        for (q in SeguirBuild.QUITADAS.values) assertTrue(datos.builds.any { it.id == q.por }, q.por)
    }

    @Test fun `quedan dos parejas con duo, la de dano y la de EXP`() {
        val conDuo = datos.builds.filter { b -> b.habilidades.any { it.id in Actuaciones.DUOS && it.nivel > 0 } }
        assertEquals(listOf("bardo-njord", "bardo-tambor", "odalisca-njord", "odalisca-tambor"), conDuo.map { it.id }.sorted())
        fun duo(id: String) = conDuo.first { it.id == id }.habilidades.filter { it.id in Actuaciones.DUOS && it.nivel > 0 }.map { it.id }
        assertEquals(listOf(Actuaciones.TAMBORES), duo("bardo-tambor"))
        assertEquals(listOf(Actuaciones.TAMBORES), duo("odalisca-tambor"))
        assertEquals(listOf(Actuaciones.NJORD), duo("bardo-njord"))
        assertEquals(listOf(Actuaciones.NJORD), duo("odalisca-njord"))
        assertEquals(6, datos.builds.count { it.camino.last() == "Bard" })
        assertEquals(6, datos.builds.count { it.camino.last() == "Dancer" })
    }

    @Test fun `ningun texto de las builds apunta a una que se quito`() {
        for (b in datos.builds) for (parte in listOfNotNull(b, b.trascendida)) {
            val textos = listOf(parte.nombre, parte.resumen) + parte.porque + parte.cuidados + parte.calculos
            for (t in textos) for (id in quitadas) assertFalse(id in t, "${b.id}: $t")
        }
        // Las de Tambor Ensordecedor dicen que la reemplazan.
        assertTrue(datos.builds.first { it.id == "bardo-tambor" }.porque.any { it.startsWith("Reemplaza al Bardo del Ensemble desde la v1.263") })
        assertTrue(datos.builds.first { it.id == "odalisca-tambor" }.porque.any { it.startsWith("Reemplaza a la Bailarina del Ensemble desde la v1.263") })
    }

    @Test fun `el papel natural de quien venia del Ensemble es el de la pareja de dano`() {
        fun perfil(clase: Int, arma: String, buildId: String) =
            PerfilDeCombate("X", clase, 85, Atributos(1, 40, 30, 50, 93, 1), 5000, arma, emptyMap(), buildId = buildId)
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.rolNatural(perfil(19, "Musical", SeguirBuild.idVigente("bardo-ensemble"))).first)
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.rolNatural(perfil(20, "Whip", SeguirBuild.idVigente("odalisca-ensemble"))).first)
    }
}
