package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** v1.185: el historial de la forja y las habilidades aprendidas que no sirven con el arma de ahora. */
class ForjaYHabilidadesTest {
    @Test fun `el historial cuenta logrados, fallidos y niveles perdidos`() {
        val h = HistorialDeForja(tope = 3)
        assertEquals("", h.resumen { "x" })
        h.anotar(1, 2405, 4, 5, true); h.anotar(2, 2405, 5, 6, true); h.anotar(3, 2405, 6, 5, false)
        assertEquals("3 intentos: 2 logrados, 1 fallidos (bajó 1 nivel) · último: Botas +6 → +5 (falló)", h.resumen { "Botas" })
        h.anotar(4, 2405, 5, 6, true)
        assertEquals(3, h.todos().size)
    }

    @Test fun `avisa la Rapidez con Dos Manos con lanza y no lo que sirve`() {
        val niveles = mapOf(Maestrias.RAPIDEZ_DOS_MANOS to 6, Maestrias.MAESTRIA_LANZA to 10, 5 to 10, 56 to 5)
        val nombres = mapOf(Maestrias.RAPIDEZ_DOS_MANOS to "Rapidez com Duas Mãos", Maestrias.MAESTRIA_LANZA to "Perícia com Lança", 5 to "Golpe Fulminante", 56 to "Perfurar")
        assertEquals(listOf("Rapidez com Duas Mãos Nv 6"), Maestrias.inutilesConArma(niveles, "2hSpear") { nombres[it] ?: "?" })
        // Con espada de dos manos: Perforar no sirve; la maestría en lanza tampoco, pero es requisito de Perforar (aprendida): no se marca.
        val conEspada = Maestrias.inutilesConArma(niveles, "2hSword") { nombres[it] ?: "?" }
        assertEquals(listOf("Perfurar Nv 5"), conEspada)
        assertEquals(emptyList(), Maestrias.inutilesConArma(niveles, "Unknown") { "?" })
    }

    @Test fun `el Codex pesa la Precisión y la Esquiva contra los monstruos del mapa`() {
        val d = DatosDelJuego.delRecurso()
        val katana = EnMochila(1, 1116, 5, 1, 34, 0)
        val yo = Luchador.armar(40, Atributos(45, 10, 25, 1, 25, 1), 1100, emptyMap(), listOf(katana), d)
        val base = PuntosDelCodex.pesos(Rol.CUERPO, false)
        val poring = d.monstruos.getValue(1002)
        // Contra el Poring (nivel 1) acierta siempre: la Precisión no vale nada.
        assertEquals(0.0, PuntosDelCodex.conAciertoYEsquiva(base, yo, listOf(poring to 50)).getValue("acerto"), 1e-9)
        // Contra uno que esquiva la mitad de los golpes: la Precisión vale más que el ataque.
        val esquivo = poring.copy(nivel = 50, agi = 45 + (yo.hit - 65))
        assertTrue(PuntosDelCodex.conAciertoYEsquiva(base, yo, listOf(esquivo to 50)).getValue("acerto") > base.getValue("ataque"))
        // Un jefe esquivo entre 90 Porings no infla la Precisión (antes salía mayor que el ataque en gef_fild02).
        assertEquals(0.0, PuntosDelCodex.conAciertoYEsquiva(base, yo, listOf(poring to 90, esquivo.copy(jefe = true) to 1)).getValue("acerto"), 1e-9)
        // En el piso del 5 % un punto más no cambia nada.
        assertEquals(0.0, PuntosDelCodex.conAciertoYEsquiva(base, yo, listOf(poring.copy(nivel = 99, agi = 200) to 10)).getValue("acerto"), 1e-9)
        // Sin monstruos o sin números, los pesos de su papel.
        assertEquals(base, PuntosDelCodex.conAciertoYEsquiva(base, yo, emptyList()))
        assertEquals(base, PuntosDelCodex.conAciertoYEsquiva(base, null, listOf(poring to 50)))
    }

    @Test fun `una habilidad que es requisito de otra aprendida no se marca, ni nada con el puño`() {
        // Golpe en Remolino (62) pide Maestría en Dos Manos 5 y Rapidez 10: con lanza no se avisan.
        val niveles = mapOf(Maestrias.MAESTRIA_DOS_MANOS to 5, Maestrias.RAPIDEZ_DOS_MANOS to 10, 62 to 5)
        assertEquals(emptyList(), Maestrias.inutilesConArma(niveles, "2hSpear") { "x$it" })
        assertEquals(emptyList(), Maestrias.inutilesConArma(mapOf(Maestrias.RAPIDEZ_DOS_MANOS to 10), "Fist") { "x$it" })
    }
}
