package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.243: en la Guarida de los Jefes, lo que te toca de los que vuelven se aprende de lo que cazas de verdad. La v1.240 suponía que cada
 * uno de los demás del canal se lleva lo mismo que tú (con todos esperando a que vuelvan es lo esperable, pero pueden estar en la ciudad,
 * cazar otros o tardar más). Cada medida de 5 min con gente en el canal, matando bastante menos de lo que podrías solo, dice cuánto se
 * llevó cada uno de ellos ([MemoriaDeMapas.medirReparto]); el cálculo cuenta a los demás por eso ([MemoriaDeMapas.reparto]) y lo
 * aprendido nunca pasa de los que vuelven.
 */
class GuaridaRepartoV243Test {
    private val d = DatosDelJuego.delRecurso()

    @After fun limpiar() { MotorDeCaza.jugadoresDe = null; MotorDeCaza.correccion = null }

    private fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4, emptyList())
    private val knight = Luchador.armar(94, Atributos(99, 30, 70, 1, 50, 1), HpDeClase.estimar("Knight", 94, 70).toInt(), emptyMap(),
        listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L), pieza(3, 2505, 0x04L)), d, "Knight")

    private val guaridaI = "pay_d03_i"
    private val soloCuatro = d.mapas.getValue(guaridaI).spawn.map { it.first }.toSet() - setOf(1018, 1090, 1093, 1091)

    @Test fun `cada medida dice cuanto se llevo cada uno de los demas`() {
        val m = MemoriaDeMapas()
        // De 111 que vuelven por hora, con 3 más en el canal: 28 es lo mismo que tú (uno de cada 4); 55, cada uno la mitad de ti más o menos.
        assertEquals((111.0 / 28 - 1) / 3, assertNotNull(m.medirReparto(guaridaI, 28.0, 360.0, 111.0, 3, 5.0)), 1e-9)
        assertEquals((111.0 / 55 - 1) / 3, assertNotNull(m.medirReparto(guaridaI, 55.0, 360.0, 111.0, 3, 5.0)), 1e-9)
        // Si te tocó casi todo, casi nada; y como mucho 3.
        assertEquals(MemoriaDeMapas.REPARTO_MIN, assertNotNull(m.medirReparto(guaridaI, 120.0, 360.0, 111.0, 3, 5.0)), 1e-9)
        assertEquals(MemoriaDeMapas.REPARTO_MAX, assertNotNull(m.medirReparto(guaridaI, 5.0, 360.0, 111.0, 3, 5.0)), 1e-9)
        // No dice nada del reparto: solo en el canal, matando lo que podrías (no esperaste a nadie), o una medida rota.
        assertNull(m.medirReparto(guaridaI, 28.0, 360.0, 111.0, 0, 5.0))
        assertNull(m.medirReparto(guaridaI, 300.0, 360.0, 111.0, 3, 5.0))
        assertNull(m.medirReparto(guaridaI, Double.NaN, 360.0, 111.0, 3, 5.0))
        assertNull(m.medirReparto(guaridaI, 28.0, 360.0, 0.0, 3, 5.0))
        assertEquals(4, m.de(guaridaI)!!.reparto.size)
    }

    @Test fun `lo medido se junta con lo de partida y se guarda`() {
        val m = MemoriaDeMapas()
        assertNull(m.reparto(guaridaI))
        // Una medida de 0,2: con lo de partida (1, como 3 medidas), 0,8.
        m.medirReparto(guaridaI, 111.0 / 1.6, 360.0, 111.0, 3, 5.0)
        assertEquals((3 + 0.2) / 4, assertNotNull(m.reparto(guaridaI)).valor, 1e-9)
        repeat(11) { m.medirReparto(guaridaI, 111.0 / 1.6, 360.0, 111.0, 3, 5.0) }
        val r = assertNotNull(m.reparto(guaridaI))
        assertEquals((3 + 12 * 0.2) / 15, r.valor, 1e-9)
        assertEquals(12, r.muestras)
        // Las horas cazando también cuentan (para las muertes por hora).
        assertTrue(m.de(guaridaI)!!.horas > 0.9)
        // Se guarda con lo demás y vuelve igual.
        val leida = MemoriaDeMapas.leer(m.aTexto())
        assertEquals(r, leida.reparto(guaridaI))
        // Lo guardado por una versión de antes (sin reparto) se lee igual.
        assertNull(MemoriaDeMapas.leer("""{"k":0.004,"mapas":{"$guaridaI":{"muertes":0,"horas":1,"m":[[1.2,3,5]]}}}""").reparto(guaridaI))
        // Al olvidar el ritmo, también el reparto.
        leida.olvidarRitmo()
        assertNull(leida.reparto(guaridaI))
    }

    @Test fun `el calculo cuenta a los demas por lo que se llevan`() {
        MotorDeCaza.jugadoresDe = { if (it == guaridaI) 3 else 0 }
        val puro = assertNotNull(MotorDeCaza.rendimiento(guaridaI, knight, d, null, soloCuatro, corregir = false))
        assertEquals(3, puro.otrosEnElCanal)
        assertTrue(puro.ofertaSolo > 0 && puro.abatesSinEspera > puro.ofertaSolo, "${puro.ofertaSolo} ${puro.abatesSinEspera}")
        // Sin medidas, como la v1.240: uno de cada 4.
        val m = MemoriaDeMapas()
        MotorDeCaza.correccion = m
        val sinMedidas = assertNotNull(MotorDeCaza.rendimiento(guaridaI, knight, d, null, soloCuatro, viajesPropios = null))
        assertEquals(puro.abatesHora, sinMedidas.abatesHora, 1e-6)
        assertTrue(sinMedidas.notas.any { "te toca uno de cada 4 de los que vuelven." in it }, sinMedidas.notas.toString())
        // Medido: cada uno se lleva una quinta parte de lo tuyo (12 medidas: 0,36 con lo de partida). 3 cuentan como 1,08.
        repeat(12) { m.medirReparto(guaridaI, puro.ofertaSolo / 1.6, puro.abatesSinEspera, puro.ofertaSolo, 3, 5.0) }
        val medido = assertNotNull(MotorDeCaza.rendimiento(guaridaI, knight, d, null, soloCuatro, viajesPropios = null))
        val r = (3 + 12 * 0.2) / 15
        println("Guarida I, Caballero 94 con 3 más: %.1f abates por hora; con lo medido (%.2f cada uno), %.1f".format(puro.abatesHora, r, medido.abatesHora))
        assertEquals(puro.abatesHora * 4 / (1 + 3 * r), medido.abatesHora, puro.abatesHora * 0.02)
        assertTrue(medido.notas.any { "te toca ~48% de los que vuelven: lo medido aquí, cada uno se lleva ~36% de lo que tú (12 medidas)." in it },
            medido.notas.toString())
        // Solo en el canal, lo medido no cambia nada.
        MotorDeCaza.jugadoresDe = { 0 }
        val solo = assertNotNull(MotorDeCaza.rendimiento(guaridaI, knight, d, null, soloCuatro, viajesPropios = null))
        val soloPuro = assertNotNull(MotorDeCaza.rendimiento(guaridaI, knight, d, null, soloCuatro, corregir = false))
        assertEquals(soloPuro.abatesHora, solo.abatesHora, 1e-6)
    }

    @Test fun `lo aprendido no pasa de los que vuelven`() {
        MotorDeCaza.jugadoresDe = { if (it == guaridaI) 3 else 0 }
        val puro = assertNotNull(MotorDeCaza.rendimiento(guaridaI, knight, d, null, soloCuatro, corregir = false))
        // Un ritmo medido de más en la Guarida (con menos gente, o de antes del reparto): el triple.
        val m = MemoriaDeMapas()
        repeat(20) { m.medir(guaridaI, 3 * puro.abatesHora, puro.abatesHora, 3, 5.0) }
        MotorDeCaza.correccion = m
        val corregido = assertNotNull(MotorDeCaza.rendimiento(guaridaI, knight, d, null, soloCuatro, viajesPropios = null))
        // Sin el tope, el triple; con él, lo que te toca (un poco más: matando más rápido cada uno vuelve antes).
        assertTrue(corregido.abatesHora <= puro.abatesHora * 1.02, "${corregido.abatesHora} de ${puro.abatesHora}")
        // En el campo de siempre lo aprendido sí sube el ritmo (no hay tope de los que vuelven).
        MotorDeCaza.jugadoresDe = { 0 }
        val campo = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", knight, d, null, corregir = false))
        repeat(20) { m.medir("prt_fild08", 2 * campo.abatesHora, campo.abatesHora, 0, 5.0) }
        assertTrue(assertNotNull(MotorDeCaza.rendimiento("prt_fild08", knight, d, null, viajesPropios = null)).abatesHora > campo.abatesHora * 1.5)
        assertEquals(0.0, campo.ofertaSolo)
    }
}
