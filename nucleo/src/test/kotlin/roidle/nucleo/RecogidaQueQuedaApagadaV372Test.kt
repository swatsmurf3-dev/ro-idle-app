package roidle.nucleo

import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.372 (Angel, 26-dic, con la v1.371 puesta: «si está funcionando y si activan la opción de farmear por su cuenta, pero no desactivan la
 * opción de recoger ítems a quien no le corresponde»). En su informe la salida no decía «recoge solo…»: la medida en vivo de la v1.371 había
 * dado su aviso (10 objetos recibidos con la recogida apagada, sin compararlo con nadie) y con eso todos volvían a recoger, para siempre. Y
 * quien tenía menos de 200.000 z (SandSliner, 79.568 z) seguía recogiendo aunque no buscara nada.
 *
 * Desde aquí la recogida se apaga a quien no busca nada ahí y queda apagada; lo medido solo dice entre cuántos se cuentan las piezas.
 */
class RecogidaQueQuedaApagadaV372Test {
    /** Lo de estas pruebas es dirigir la recogida: sin lo medido en el juego, que la deja sin dirigir (v1.375). */
    @Before fun sinMedir() { RecogidaDirigida.sabido = emptyMap() }
    @After fun salta() { PlanDeFarmeo.saltaElTurno = true; RecogidaDirigida.sabido = RecogidaDirigida.MEDIDO }

    // El grupo del informe de Angel: Draus lleva el grupo; GrinSluner busca el Arco de Arquero orco en el Sótano de la Torre del Reloj (F2).
    private val grupo = listOf("Draus" to 2_049_573L, "SandSliner" to 79_568L, "GrinSluner" to 11_281_402L, "MordeSlime" to 14_595_590L)
    private val busca = listOf("GrinSluner")
    private val min = 60_000L

    @Test fun `recoge solo quien busca la pieza, tambien con lo medido en contra`() {
        fun revisar() {
            assertEquals(setOf("GrinSluner"), PlanDeFarmeo.recogenDe(grupo, busca))
            assertTrue(PlanDeFarmeo.sinZeny(grupo, busca).isEmpty(), "con 79.568 z también cede")
            val recogen = PlanDeFarmeo.recogenDe(grupo, busca)
            for ((nombre, _) in grupo)
                assertEquals(nombre == "GrinSluner", RecogidaDirigida.enciende(nombre, recogen, enLaSalida = true, botinComun = true), nombre)
        }
        revisar()
        // En la v1.371, con la medida en contra no recogía nadie en particular: todos, y así quedaba.
        sinQueSalteElTurno { revisar() }
        // Fuera de la salida, o sin la bolsa común, todos recogen como siempre.
        assertTrue(RecogidaDirigida.enciende("Draus", setOf("GrinSluner"), enLaSalida = false, botinComun = true))
        assertTrue(RecogidaDirigida.enciende("Draus", setOf("GrinSluner"), enLaSalida = true, botinComun = false))
    }

    @Test fun `solo el que se quedo sin zeny sigue recogiendo, y la salida lo dice`() {
        val sin = grupo.map { if (it.first == "SandSliner") "SandSliner" to 12_000L else it }
        assertEquals(setOf("GrinSluner", "SandSliner"), PlanDeFarmeo.recogenDe(sin, busca))
        assertEquals(setOf("SandSliner"), PlanDeFarmeo.sinZeny(sin, busca))
        // El que busca y además tiene poco zeny no sale como «sin zeny»: recoge porque busca.
        assertTrue(PlanDeFarmeo.sinZeny(grupo.map { if (it.first == "GrinSluner") "GrinSluner" to 5L else it }, busca).isEmpty())
        fun salida(recogen: Set<String>, sinZeny: Set<String> = emptySet()) = PlanDeFarmeo.Salida("alde_dun02", PlanDeFarmeo.Modo.SOLO, emptyList(),
            setOf("SandSliner", "GrinSluner"), mapOf("MordeSlime" to "Draus"), emptyList(), 800.0, Riesgo.SEGURO, 1189, recogen = recogen, enBolsaComun = true,
            sinZeny = sinZeny)
        assertEquals("recoge solo GrinSluner (Bolsa común: lo que mata cualquiera del grupo va a quien recoge)", salida(setOf("GrinSluner")).recogida())
        assertEquals("recogen solo GrinSluner y SandSliner (Bolsa común: lo que mata cualquiera del grupo va por turnos a quienes recogen; " +
            "SandSliner no busca nada aquí, pero tiene menos de 20.000 z)", salida(setOf("GrinSluner", "SandSliner"), setOf("SandSliner")).recogida())
        assertEquals("", salida(emptySet()).recogida())
        sinQueSalteElTurno {
            assertEquals("recoge solo GrinSluner (a los demás se les apaga la recogida; lo medido hasta ahora: el juego les sigue dando su turno de la Bolsa común)",
                salida(setOf("GrinSluner")).recogida())
        }
    }

    @Test fun `lo medido solo cambia entre cuantos se cuentan las piezas`() {
        assertEquals(1, PlanDeFarmeo.turnos(4, setOf("GrinSluner")))
        assertEquals(2, PlanDeFarmeo.turnos(4, setOf("GrinSluner", "SandSliner")))
        assertEquals(4, PlanDeFarmeo.turnos(4, emptySet()))
        sinQueSalteElTurno { assertEquals(4, PlanDeFarmeo.turnos(4, setOf("GrinSluner"))) }
    }

    /** Los cuatro, 5 min en el mapa: [recoge] y [apagada], lo que le llegó a GrinSluner y a cada uno de los otros desde el minuto 1. */
    private fun medir(recoge: Long, apagada: Long, hasta: Long = 5 * min): RecogidaDirigida.Vigia {
        val v = RecogidaDirigida.Vigia()
        for (t in listOf(0L, 1 * min, hasta)) for ((nombre, _) in grupo) {
            val suyo = if (nombre == "GrinSluner") recoge else apagada
            v.mirar(nombre, "alde_dun02", nombre != "GrinSluner", 1_000 + (if (t > 1 * min) suyo else 0L), t)
        }
        return v
    }

    @Test fun `si al de la recogida apagada no le llega casi nada, el juego salta su turno`() {
        val c = assertNotNull(medir(recoge = 142, apagada = 0).concluir())
        assertEquals(RecogidaDirigida.Veredicto.SALTA, c.veredicto)
        assertEquals(RecogidaDirigida.Medida("GrinSluner", false, 142, 4 * min), c.recoge)
        assertTrue(c.apagada.apagada && c.apagada.objetos == 0L)
        assertTrue(c.texto().startsWith("comprobado: con la recogida apagada a "), c.texto())
        assertTrue(c.texto().endsWith(" y a GrinSluner, que recoge, 142 en 4 min. El juego salta su turno de la Bolsa común: lo del grupo va a quien recoge."), c.texto())
        // Lo que le llega de otra parte (la recompensa de una misión, 12 pociones de una vez) no es su turno: en la v1.371 bastaba para el aviso.
        assertEquals(RecogidaDirigida.Veredicto.SALTA, medir(recoge = 400, apagada = 12).concluir()?.veredicto)
    }

    @Test fun `si le llega como al que recoge, el juego no salta su turno - y se dice sin volver a encender nada`() {
        val c = assertNotNull(medir(recoge = 36, apagada = 34).concluir())
        assertEquals(RecogidaDirigida.Veredicto.NO_SALTA, c.veredicto)
        assertEquals(34L, c.apagada.objetos)
        val t = c.texto()
        assertTrue(" tiene la recogida apagada y le siguieron llegando objetos de los monstruos (34 en 4 min; a GrinSluner, que recoge, 36 en 4 min): " in t, t)
        assertTrue(t.endsWith("Su recogida queda apagada igual (lo que le llega no depende de ella) y las piezas se cuentan repartidas entre todos, como antes."), t)
        assertFalse("vuelven a recoger" in t, t)
    }

    @Test fun `sin bastante medido no se dice nada`() {
        // Menos de 3 min medidos.
        assertNull(medir(recoge = 142, apagada = 0, hasta = 3 * min).concluir())
        // Al que recoge le llegó muy poco (casi no cae nada): no se puede comparar.
        assertNull(medir(recoge = RecogidaDirigida.UMBRAL - 1, apagada = 0).concluir())
        // Entre medio (al de la recogida apagada le llega la quinta parte): se sigue midiendo.
        assertNull(medir(recoge = 100, apagada = 20).concluir())
        // Sin nadie con la recogida apagada, o sin nadie que recoja: nada que comparar.
        val soloRecogen = RecogidaDirigida.Vigia().apply { for (t in listOf(0L, min, 5 * min)) mirar("GrinSluner", "alde_dun02", false, t / 1000, t) }
        assertNull(soloRecogen.concluir())
        val soloApagadas = RecogidaDirigida.Vigia().apply { for (t in listOf(0L, min, 5 * min)) mirar("Draus", "alde_dun02", true, t / 1000, t) }
        assertNull(soloApagadas.concluir())
        assertEquals("GrinSluner (recoge): 142 en 4 min · Draus (apagada): 0 en 4 min · MordeSlime (apagada): 0 en 4 min · SandSliner (apagada): 0 en 4 min",
            RecogidaDirigida.textoDe(medir(recoge = 142, apagada = 0).medidas()))
    }

    @Test fun `al volver a un mapa no cuenta lo que ya habia recogido ahi`() {
        // Con la recogida encendida juntó 300 objetos de este mapa; se va, vuelve en una salida y se le apaga: se mide desde que volvió.
        val v = RecogidaDirigida.Vigia()
        v.mirar("MordeSlime", "moc_pryd04", true, 0, 0); v.mirar("MordeSlime", "moc_pryd04", true, 0, 2 * min)
        v.mirar("MordeSlime", "alde_dun02", true, 300, 3 * min); v.mirar("MordeSlime", "alde_dun02", true, 300, 4 * min)
        v.mirar("MordeSlime", "alde_dun02", true, 300, 8 * min)
        for (t in listOf(3 * min, 4 * min, 8 * min)) v.mirar("GrinSluner", "alde_dun02", false, t / 1000, t)
        assertEquals(RecogidaDirigida.Veredicto.SALTA, v.concluir()?.veredicto)
    }
}
