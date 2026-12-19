package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.287 (Angel: «¿por qué si solo es de apoyo aparece atacando?»). Una Acólita de Nv 38, solo apoyo, con la principal en 44 y otro de los
 * tuyos por su cuenta en 56: la app la sacó del grupo porque iba «18 niveles por debajo del más alto del grupo». Contaba al que juega por
 * su cuenta, que no está en el grupo del juego ni en su reparto: iba a 6. Fuera del grupo caza sola para subir, y sola ataca. Ahora el reparto
 * se mide solo con los que van con el grupo ([ApoyoAtrasado.nivelesDelReparto]); su tarjeta dice por qué caza aparte
 * ([ApoyoAtrasado.aparte]) y el diagnóstico, que el otro juega por su cuenta.
 */
class ApoyoAparteV287Test {
    private val porSuCuenta56 = ApoyoAtrasado.Otro(56, porSuCuenta = true)

    @Test fun `el que juega por su cuenta no cuenta para la regla de los 15 niveles`() {
        val delGrupo = ApoyoAtrasado.nivelesDelReparto(44, listOf(porSuCuenta56))
        assertEquals(listOf(44), delGrupo)
        // La Acólita de 38, solo apoyo, a 6 de la principal: se queda con el grupo (y ahí solo apoya).
        assertFalse(ApoyoAtrasado.atrasado(estaba = false, apoyoPuro = true, nivel = 38, delGrupo = delGrupo))
        // La que ya cazaba aparte por esa cuenta mal hecha vuelve con el grupo (6 ≤ 14).
        assertFalse(ApoyoAtrasado.atrasado(estaba = true, apoyoPuro = true, nivel = 38, delGrupo = delGrupo))
        // Con el de 56 contado (lo de antes) salía: 18 > 15.
        assertTrue(ApoyoAtrasado.atrasado(estaba = false, apoyoPuro = true, nivel = 38, delGrupo = listOf(44, 56)))
    }

    @Test fun `con el de 56 en el grupo sí sale, y solo cuentan los que van con el grupo`() {
        // El mismo de 56, pero con el grupo: ahí sí la deja fuera del reparto (18 > 15), y sale a subir.
        assertTrue(ApoyoAtrasado.atrasado(false, true, 38, ApoyoAtrasado.nivelesDelReparto(44, listOf(ApoyoAtrasado.Otro(56)))))
        // Sin el que ya caza aparte, el desconectado ni el que juega por su cuenta; sin nivel todavía, tampoco.
        val otros = listOf(ApoyoAtrasado.Otro(40), ApoyoAtrasado.Otro(70, aparte = true), ApoyoAtrasado.Otro(80, detenido = true), porSuCuenta56,
            ApoyoAtrasado.Otro(null))
        assertEquals(listOf(44, 40), ApoyoAtrasado.nivelesDelReparto(44, otros))
        // Quien no es apoyo puro sigue con el grupo hasta más de 30 abajo, como antes.
        assertFalse(ApoyoAtrasado.atrasado(false, false, 38, ApoyoAtrasado.nivelesDelReparto(44, listOf(ApoyoAtrasado.Otro(56)))))
    }

    @Test fun `por qué caza aparte quien juega con el grupo, para su tarjeta`() {
        assertEquals(ApoyoAtrasado.Aparte.ATRASADO, ApoyoAtrasado.aparte(atrasado = true, adelantado = false, mapaCerrado = false))
        assertEquals("Sube aparte", ApoyoAtrasado.Aparte.ATRASADO.estado)
        assertEquals("sube aparte por el nivel", ApoyoAtrasado.Aparte.ATRASADO.mapa)
        // El que quedó muy por encima de la principal renacida también es «atrasado» (sale del grupo): manda lo de su nivel.
        assertEquals(ApoyoAtrasado.Aparte.ADELANTADO, ApoyoAtrasado.aparte(atrasado = true, adelantado = true, mapaCerrado = false))
        assertEquals("Caza a su nivel", ApoyoAtrasado.Aparte.ADELANTADO.estado)
        assertEquals(ApoyoAtrasado.Aparte.MAPA_CERRADO, ApoyoAtrasado.aparte(atrasado = false, adelantado = false, mapaCerrado = true))
        assertEquals("el del grupo no le abre", ApoyoAtrasado.Aparte.MAPA_CERRADO.mapa)
        // Con el grupo: nada (su tarjeta sigue con «Apoyando al grupo» si solo apoya).
        assertNull(ApoyoAtrasado.aparte(atrasado = false, adelantado = false, mapaCerrado = false))
    }

    @Test fun `el diagnóstico dice que juega por su cuenta, y Tu grupo no lo cuenta como que falta`() {
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "Lider", setOf("Lider", "Libre", "Atras", "Mano"), aMano = setOf("Mano"),
            aparte = setOf("Libre", "Atras"), porSuCuenta = setOf("Libre")))
        val g = EstadoDeGrupo(true, true, listOf(MiembroDeGrupo("Lider", "gef_dun01", true, true, true, true)), 1, 1)
        val faltan = c.quienFalta(1_000_000, "Lider", g)
        assertEquals(listOf("Libre: juega por su cuenta (no la invito)", "Atras: caza aparte por el nivel (no la invito)",
            "Mano: la juegas a mano (no la invito)"), faltan)
        // En Ajustes › Tu grupo solo queda la que falta sin que lo eligieras.
        assertEquals(listOf("Atras: caza aparte por el nivel (no la invito)"), faltan.filterNot { CoordinadorDeGrupo.faltaPorEleccion(it) })
        assertTrue(CoordinadorDeGrupo.faltaPorEleccion("Libre: " + CoordinadorDeGrupo.FALTA_POR_SU_CUENTA))
        assertFalse(CoordinadorDeGrupo.faltaPorEleccion("Libre: todavía sin invitar"))
        // Con el nombre escrito con otras mayúsculas o espacios, igual.
        assertTrue(ConfigDeGrupo(porSuCuenta = setOf("Libre")).juegaPorSuCuenta(" libre "))
        assertFalse(ConfigDeGrupo(porSuCuenta = setOf("Libre")).juegaPorSuCuenta(""))
    }
}
