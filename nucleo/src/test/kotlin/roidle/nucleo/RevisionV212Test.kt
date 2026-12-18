package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Los arreglos de la segunda ronda de revisión (v1.212). */
class RevisionV212Test {
    private val d = DatosDelJuego.delRecurso()

    @Test fun `una pieza de la mochila ya intentada hoy no se vuelve a elegir y el plan pasa a la siguiente`() {
        // Espadachín sin build con la Tsurugi puesta y el sable del Eden en la mochila: lo genérico elige el sable (gratis).
        val mochila = listOf(EnMochila(1, 1119, 4, 1, 2, 0), EnMochila(2, 13423, 4, 1, 0, 0))
        val yo = Luchador.armar(30, Atributos(40, 10, 20, 1, 25, 1), 1200, emptyMap(), mochila, d, "Swordman")
        val mapa = PlanificadorDeRuta.mapasPara(30, d, null).first { MotorDeCaza.rendimiento(it, yo, d, null) != null }
        fun plan(intentadas: Set<String>) = DirectorDeEquipo.evaluar("Espada", yo, "Swordman", null, false, mapa, mochila, d, null, 100_000, 10_000,
            24.0, 5, emptySet(), Pociones.de(emptyList(), d), 1.0, null, 100, intentadas = intentadas).plan
        val primero = assertNotNull(plan(emptySet()))
        assertEquals(13423, primero.objeto.id, primero.razon)
        // El servidor no la dejó poner: antes se elegía igual en cada vuelta (la compra la saltaba por «ya intentó hoy» y el equipo no
        // avanzaba más). Ahora no vuelve.
        assertNotEquals(13423, plan(setOf(DirectorDeEquipo.claveDeIntento(13423, 0)))?.objeto?.id)
    }

    @Test fun `el arma que no pierde nada tampoco vuelve si ya se intento`() {
        // El de apoyo se pone el bastón del Eden porque no pierde nada respecto del Bastón; si ya se intentó hoy, no se elige otra vez.
        val apoyo = d.builds.first { it.id == "sacerdote-suporte" }
        val mochila = listOf(EnMochila(1, 1601, 4, 1, 2, 0), EnMochila(2, 1650, 4, 1, 0, 0))
        val yo = Luchador.armar(30, Atributos(1, 1, 20, 50, 30, 1), 900, emptyMap(), mochila, d, "Acolyte")
        fun plan(intentadas: Set<String>) = DirectorDeEquipo.evaluar("Apoyo", yo, "Acolyte", apoyo, true, PlanificadorDeRuta.mapasPara(30, d, null).first(),
            mochila, d, null, 50_000, 10_000, 24.0, 5, emptySet(), Pociones.de(emptyList(), d), 1.0, null, 200, intentadas = intentadas).plan
        assertEquals(1650, plan(emptySet())?.objeto?.id)
        assertNotEquals(1650, plan(setOf(DirectorDeEquipo.claveDeIntento(1650, 0)))?.objeto?.id)
        // Directo: armaSinPerder también pasa de largo la intentada.
        assertEquals(1650, DirectorDeEquipo.armaSinPerder("Apoyo", "f", yo, "Acolyte", mochila, d, setOf("Staff"), 0)?.objeto?.id)
        assertEquals(null, DirectorDeEquipo.armaSinPerder("Apoyo", "f", yo, "Acolyte", mochila, d, setOf("Staff"), 0, intentadas = setOf("1650")))
    }

    @Test fun `la entrada directa que el juego no deja se espacia en vez de repetirse cada 30 s`() {
        val anterior = CoordinadorDeGrupo.entrada
        try {
            val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "JefeV212", setOf("JefeV212", "CuraV212")))
            val sinGrupo = EstadoDeGrupo(false, false, emptyList(), null, null)
            fun intenta(t: Long) = c.tic(t, "CuraV212", "pay_dun00", sinGrupo, false).any { it is CoordinadorDeGrupo.Accion.EntrarAlGrupo }
            // La sesión del líder se cayó y su grupo ya no existe, pero su entrada publicada sigue valiendo (6 h).
            CoordinadorDeGrupo.entrada = CoordinadorDeGrupo.Companion.Entrada("JefeV212", 88L, "clave", 99_000)
            assertTrue(intenta(100_000))
            c.entradaFallida(100_500)
            assertFalse(intenta(131_000), "antes volvía a los 30 s")
            assertTrue(intenta(161_000), "al minuto")
            c.entradaFallida(161_500)
            assertFalse(intenta(200_000)); assertFalse(intenta(270_000))
            assertTrue(intenta(282_000), "a los 2 min")
            // Tope: 30 min entre intentos, por más que falle.
            repeat(8) { c.entradaFallida(282_500) }
            assertFalse(intenta(282_500 + 29 * 60_000L))
            val t = 282_500 + 30 * 60_000L + 1_000
            assertTrue(intenta(t))
            // Entró: la próxima falla vuelve a esperar 1 min.
            c.entradaLograda(); c.entradaFallida(t + 500)
            assertTrue(intenta(t + 62_000))
            // El líder publica otro grupo: se prueba enseguida.
            c.entradaFallida(t + 62_500)
            CoordinadorDeGrupo.entrada = CoordinadorDeGrupo.Companion.Entrada("JefeV212", 89L, "clave", t + 63_000)
            assertTrue(intenta(t + 93_000))
        } finally { CoordinadorDeGrupo.entrada = anterior }
    }

    @Test fun `solo acepta el grupo que nombra entero a tu lider o a uno de los tuyos`() {
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "Ana", setOf("Ana", "Leo", "CuraV212")))
        // Antes bastaba con contenerlo: «Ana» está en «Banana PT» y «Leo» en «Leopardos».
        assertFalse(c.aceptarInvitacion("Banana PT", "CuraV212", 1_000_000))
        assertFalse(c.aceptarInvitacion("Leopardos", "CuraV212", 1_000_000))
        // El de la app, el que se llama como él y el que lo nombra entero, sí.
        assertTrue(c.aceptarInvitacion("RO Idle Ana", "CuraV212", 1_000_000))
        assertTrue(c.aceptarInvitacion("ana", "CuraV212", 1_000_000))
        assertTrue(c.aceptarInvitacion("Grupo de Ana", "CuraV212", 1_000_000))
        assertTrue(c.aceptarInvitacion("Ana's party", "CuraV212", 1_000_000))
        assertTrue(c.aceptarInvitacion("PT [Leo]", "CuraV212", 1_000_000))
        // Un nombre largo: el grupo que armaba la app hasta la v1.267 sale cortado («RO Idle » + 15 letras) y antes no se reconocía.
        // Desde la v1.268 el grupo se llama como el líder (GrupoV268Test).
        val largo = "Caballerodelalba"
        val c2 = CoordinadorDeGrupo(ConfigDeGrupo(true, largo, setOf(largo, "CuraV212")))
        assertEquals(largo, c2.nombreDelGrupo(largo))
        assertTrue(c2.aceptarInvitacion("RO Idle Caballerodelalb", "CuraV212", 1_000_000))
    }
}

