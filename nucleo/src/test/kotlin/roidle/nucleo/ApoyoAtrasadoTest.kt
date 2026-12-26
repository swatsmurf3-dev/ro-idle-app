package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.177: el apoyo puro que quedó fuera del reparto de EXP del grupo caza por su cuenta para subir (espadachín 49, magos 33 y 30,
 * acólito 25: «el soporte no puede subir nivel como los demás en la plaza de exp porque no hace daño, los demás lo dejan muy atrás»).
 */
class ApoyoAtrasadoTest {
    private val d = DatosDelJuego.delRecurso()

    @Test fun `el apoyo a mas de 15 niveles del mas alto sale a subir y vuelve al quedar a 14 o menos`() {
        // El caso de Angel: acólito 25 con el espadachín en 49.
        assertTrue(ApoyoAtrasado.atrasado(estaba = false, apoyoPuro = true, nivel = 25, delGrupo = listOf(49, 33, 30)))
        // A 15 o menos sigue en el reparto: con el grupo.
        assertFalse(ApoyoAtrasado.atrasado(false, true, 34, listOf(49, 33, 30)))
        // El que pega mata solo: no sale (solo el apoyo puro).
        assertFalse(ApoyoAtrasado.atrasado(false, false, 25, listOf(49)))
        // Ya fuera: sigue hasta quedar a 14 o menos (v1.244; antes 12. Al cazar solo su papel cambia; no va y viene en el borde de 15).
        assertTrue(ApoyoAtrasado.atrasado(estaba = true, apoyoPuro = false, nivel = 34, delGrupo = listOf(49)))
        assertFalse(ApoyoAtrasado.atrasado(estaba = true, apoyoPuro = false, nivel = 35, delGrupo = listOf(49)))
        // Sin datos de los demás, nada.
        assertFalse(ApoyoAtrasado.atrasado(false, true, 25, emptyList()))
    }

    @Test fun `la praca de EXP espera para el que va 10 niveles o mas arriba del de menor nivel`() {
        // Espadachín 50, magos 34 y 31, acólito 27: los tres de arriba esperan; el acólito sí entra.
        val grupo = listOf(50, 34, 31, 27)
        assertTrue(PracaDeExpEnGrupo.motivo(50, grupo) != null)
        assertTrue(PracaDeExpEnGrupo.motivo(37, grupo) != null)
        assertEquals(null, PracaDeExpEnGrupo.motivo(36, grupo))
        assertEquals(null, PracaDeExpEnGrupo.motivo(27, grupo))
        // Sin datos del grupo, nada cambia.
        assertEquals(null, PracaDeExpEnGrupo.motivo(50, emptyList()))
    }

    @Test fun `todo papel que ataca caza y el que solo apoya no salvo en su prueba`() {
        // MageSmu solo en la Alcantarilla: «apoyo y ataque» con la caza apagada. Ahora caza.
        assertTrue(ConfigDeRol.caza(Rol.APOYO_ATAQUE, enPrueba = false, atacaEnGrupo = false))
        assertTrue(ConfigDeRol.caza(Rol.TANQUE, false, false))
        assertFalse(ConfigDeRol.caza(Rol.APOYO, false, false))
        assertTrue(ConfigDeRol.caza(Rol.APOYO, enPrueba = true, atacaEnGrupo = false))
        assertTrue(ConfigDeRol.caza(Rol.APOYO, enPrueba = false, atacaEnGrupo = true))
    }

    @Test fun `con Curar caza donde hay no muertos y sin Curar donde mas EXP da`() {
        val conNoMuertos = d.mapas.keys.sorted().first { ApoyoAtrasado.parteNoMuertos(it, d) >= 0.6 }
        val sinNoMuertos = "prt_fild08"
        assertEquals(0.0, ApoyoAtrasado.parteNoMuertos(sinNoMuertos, d))
        // v1.315: sin Curar, el que más EXP da por hora (antes, el primero de la lista).
        val exp = mapOf(sinNoMuertos to 1_000.0, conNoMuertos to 5_000.0)
        assertEquals(conNoMuertos, ApoyoAtrasado.mapaParaSubir(listOf(sinNoMuertos, conNoMuertos), curar = true, datos = d) { exp.getValue(it) })
        assertEquals(conNoMuertos, ApoyoAtrasado.mapaParaSubir(listOf(sinNoMuertos, conNoMuertos), curar = false, datos = d) { exp.getValue(it) })
        assertEquals(sinNoMuertos, ApoyoAtrasado.mapaParaSubir(listOf(sinNoMuertos, conNoMuertos), curar = false, datos = d) { 6_000.0 - exp.getValue(it) })
        // Con Curar pero sin mapas de no muertos entre los seguros, el que más EXP da.
        assertEquals(sinNoMuertos, ApoyoAtrasado.mapaParaSubir(listOf(sinNoMuertos), curar = true, datos = d) { exp.getValue(it) })
        assertEquals(null, ApoyoAtrasado.mapaParaSubir(emptyList(), curar = true, datos = d) { 0.0 })
    }
}
