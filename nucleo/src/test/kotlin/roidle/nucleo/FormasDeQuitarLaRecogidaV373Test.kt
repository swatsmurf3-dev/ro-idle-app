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
 * v1.373 (Angel, 26-dic, con la v1.372 puesta: «A pesar de estar apagado recogen los ítems creo que no funcionó, solamente para probar trata
 * de que también ignoren los ítems», «En el mismo bot hay un filtro para que ignore los ítems cada uno»). Su informe lo midió: GrinSluner,
 * que recogía, 42 objetos en 3 min; Draus, con la recogida apagada, 46 en 4 min; MordeSlime, 29 en 2 min; SandSliner, 18 en 2 min. Apagar
 * la recogida del Bot no cambia a quién le llega lo de los monstruos.
 *
 * Desde aquí se prueban, de a una, las otras formas que tiene el Bot ([RecogidaDirigida.Forma]) y de cada una se mide si lo de los demás
 * le pasa a quien recoge o no le llega a nadie, contra lo que le llegaba antes por cada 100 monstruos ([RecogidaDirigida.Partida]).
 */
class FormasDeQuitarLaRecogidaV373Test {
    private val rd = RecogidaDirigida
    private val A = RecogidaDirigida.Forma.APAGADA
    private val AF = RecogidaDirigida.Forma.APAGADA_Y_FILTRO
    private val F = RecogidaDirigida.Forma.FILTRO
    private val PASA = RecogidaDirigida.Resultado.PASA
    private val SE_PIERDE = RecogidaDirigida.Resultado.SE_PIERDE
    private val NO_CAMBIA = RecogidaDirigida.Resultado.NO_CAMBIA
    private val min = 60_000L
    private val MAPA = "alde_dun02"

    /** Como si no se hubiera medido nada: desde la v1.375 vale lo medido en el juego ([RecogidaDirigida.MEDIDO]) y no se prueba más. */
    @Before fun deCero() { rd.sabido = emptyMap() }
    @After fun loMedido() { rd.sabido = RecogidaDirigida.MEDIDO }

    // ── Qué forma se usa ──

    @Test fun `se prueban en orden, y las que siguen a la primera solo con un punto de partida`() {
        // Sin medir nada: la recogida apagada, como dijo el asistente del juego, y las piezas se cuentan solo entre los que recogen.
        assertEquals(A, rd.forma(conPartida = false)); assertEquals(A, rd.forma(conPartida = true))
        assertTrue(rd.vaAQuienRecoge())
        // Lo que midió la v1.372 en el grupo de Angel: apagada, les sigue llegando. Sin con qué comparar, sigue apagada; con eso, el filtro.
        rd.sabido = mapOf(A to NO_CAMBIA)
        assertEquals(A, rd.forma(conPartida = false))
        assertEquals(AF, rd.forma(conPartida = true))
        assertFalse(rd.vaAQuienRecoge())
        assertEquals(listOf(AF, F), rd.porProbar())
        // El filtro con la recogida apagada tampoco: se prueba con la recogida encendida.
        rd.sabido = mapOf(A to NO_CAMBIA, AF to NO_CAMBIA)
        assertEquals(F, rd.forma(conPartida = true)); assertEquals(A, rd.forma(conPartida = false))
        // Ninguna cambia nada: recogen todos (v1.375; en la v1.373 quedaba apagada) y las piezas se cuentan entre todos.
        rd.sabido = mapOf(A to NO_CAMBIA, AF to NO_CAMBIA, F to NO_CAMBIA)
        assertNull(rd.forma(conPartida = true)); assertFalse(rd.vaAQuienRecoge()); assertTrue(rd.porProbar().isEmpty()); assertFalse(rd.dirige())
    }

    @Test fun `la que pasa se queda, y la que pierde lo suyo no se usa`() {
        rd.sabido = mapOf(A to NO_CAMBIA, AF to PASA)
        assertEquals(AF, rd.forma(conPartida = false)); assertEquals(AF, rd.forma(conPartida = true))
        assertTrue(rd.vaAQuienRecoge()); assertTrue(rd.porProbar().isEmpty())
        // Con el filtro y la recogida apagada lo suyo no le llega a nadie: se prueba la que sigue, y si tampoco, ninguna (v1.375): recogen todos.
        rd.sabido = mapOf(A to NO_CAMBIA, AF to SE_PIERDE)
        assertEquals(F, rd.forma(conPartida = true)); assertEquals(A, rd.forma(conPartida = false))
        rd.sabido = mapOf(A to NO_CAMBIA, AF to SE_PIERDE, F to SE_PIERDE)
        assertNull(rd.forma(conPartida = true)); assertFalse(rd.vaAQuienRecoge())
        // Si hasta apagarla perdiera lo suyo, ninguna: recogen todos.
        rd.sabido = mapOf(A to SE_PIERDE, AF to SE_PIERDE, F to SE_PIERDE)
        assertNull(rd.forma(conPartida = true))
    }

    @Test fun `la salida dice lo que falta probar y lo que ya se probo`() {
        val salida = PlanDeFarmeo.Salida("alde_dun02", PlanDeFarmeo.Modo.GRUPO, emptyList(), emptySet(), emptyMap(), emptyList(), 0.0, Riesgo.SEGURO, 0,
            recogen = setOf("GrinSluner"))
        val antes = PlanDeFarmeo.saltaElTurno
        try {
            PlanDeFarmeo.saltaElTurno = true
            assertEquals("recoge solo GrinSluner (Bolsa común: lo que mata cualquiera del grupo va a quien recoge)", salida.recogida())
            PlanDeFarmeo.saltaElTurno = false
            val base = "recoge solo GrinSluner (a los demás se les apaga la recogida; lo medido hasta ahora: el juego les sigue dando su turno de la Bolsa común"
            rd.sabido = mapOf(A to NO_CAMBIA)
            assertEquals("$base, y se prueba además con lo que sueltan los monstruos en sus «Objetos ignorados»)", salida.recogida())
            rd.sabido = mapOf(A to NO_CAMBIA, AF to SE_PIERDE)
            assertEquals("$base, y se prueba además con lo que sueltan los monstruos en sus «Objetos ignorados»)", salida.recogida())
            rd.sabido = mapOf(A to NO_CAMBIA, AF to SE_PIERDE, F to NO_CAMBIA)
            assertEquals("$base, y con lo que sueltan los monstruos en sus «Objetos ignorados» tampoco le pasa a quien recoge)", salida.recogida())
        } finally { PlanDeFarmeo.saltaElTurno = antes }
    }

    @Test fun `lo medido se guarda y se lee`() {
        val m = mapOf(A to NO_CAMBIA, AF to SE_PIERDE, F to PASA)
        assertEquals("APAGADA=NO_CAMBIA,APAGADA_Y_FILTRO=SE_PIERDE,FILTRO=PASA", rd.aTexto(m))
        assertEquals(m, rd.deTexto(rd.aTexto(m)))
        assertEquals(mapOf(A to NO_CAMBIA), rd.deTexto("APAGADA=NO_CAMBIA"))
        // Lo que no se entiende (otra versión) se salta.
        assertEquals(mapOf(F to PASA), rd.deTexto("OTRA=PASA, FILTRO = PASA ,APAGADA=QUIZAS,,x"))
        assertTrue(rd.deTexto("").isEmpty())
        assertEquals(A, RecogidaDirigida.Forma.de(apagada = true, ignora = false)); assertEquals(AF, RecogidaDirigida.Forma.de(true, true))
        assertEquals(F, RecogidaDirigida.Forma.de(false, true)); assertNull(RecogidaDirigida.Forma.de(false, false))
    }

    // ── La medida ──

    /**
     * El grupo de Angel, [minutos] en el mapa: lo que le llega por minuto a GrinSluner, que recoge, y a cada uno de los otros tres, que están
     * de la [forma]; el grupo mata 39 monstruos por minuto (lo de su informe: 569 en 14 min y medio) y a cada uno le cuentan todos.
     */
    private fun medir(recoge: Int, otros: Int, forma: RecogidaDirigida.Forma, minutos: Int = 4, conMonstruos: Boolean = true,
                      uno: Pair<String, RecogidaDirigida.Forma>? = null): RecogidaDirigida.Vigia {
        val v = RecogidaDirigida.Vigia()
        for (t in listOf(0L, 1 * min, (1 + minutos) * min)) {
            val pasados = ((t - 1 * min) / min).coerceAtLeast(0)
            val monstruos = if (conMonstruos) 5_000L + 39 * pasados else null
            v.mirar("GrinSluner", MAPA, false, 1_000 + recoge * pasados, t, false, monstruos)
            for (n in listOf("Draus", "MordeSlime", "SandSliner")) {
                val f = uno?.takeIf { it.first == n }?.second ?: forma
                v.mirar(n, MAPA, f.apaga, 1_000 + otros * pasados, t, f.ignora, monstruos)
            }
        }
        return v
    }

    @Test fun `con la recogida apagada les sigue llegando - lo que le llega a quien recoge es el punto de partida`() {
        // Lo del informe de Angel: 14 por minuto a GrinSluner y de 9 a 14 a los demás.
        val c = assertNotNull(medir(recoge = 14, otros = 12, forma = A).concluir())
        assertEquals(RecogidaDirigida.Veredicto.NO_SALTA, c.veredicto)
        assertEquals(A, c.forma); assertEquals(NO_CAMBIA, c.resultado)
        // Recibían los cuatro y recoge uno: si lo de los otros le pasara, le llegaría 4 veces más.
        assertEquals(4, c.reciben); assertEquals(1, c.recogen); assertEquals(4.0, c.esperado)
        // 56 objetos por 156 monstruos: 36 por cada 100.
        assertEquals(36.0, c.recoge.porCien!!, 0.5)
        assertEquals("GrinSluner (recoge): 56 en 4 min (36 por cada 100 monstruos) · Draus (apagada): 48 en 4 min (31 por cada 100 monstruos) · " +
            "MordeSlime (apagada): 48 en 4 min (31 por cada 100 monstruos) · SandSliner (apagada): 48 en 4 min (31 por cada 100 monstruos)",
            rd.textoDe(medir(recoge = 14, otros = 12, forma = A).medidas()))
    }

    private val partida = RecogidaDirigida.Partida(porCien = 36.0, ritmo = 14.0, esperado = 4.0)

    @Test fun `con el filtro no les llega y a quien recoge le llega lo de todos - pasa`() {
        // Lo de los cuatro (unos 50 por minuto) le llega a GrinSluner: 128 por cada 100 monstruos, contra 36.
        val c = assertNotNull(medir(recoge = 50, otros = 0, forma = AF).concluir(partida))
        assertEquals(RecogidaDirigida.Veredicto.PASA, c.veredicto); assertEquals(AF, c.forma); assertEquals(PASA, c.resultado)
        assertEquals("comprobado: con la recogida apagada y lo que sueltan los monstruos en sus «Objetos ignorados», a Draus no le llega lo de los monstruos " +
            "(0 en 4 min) y a GrinSluner, que recoge, le llega más que antes (128 por cada 100 monstruos; antes, 36): lo del grupo le pasa a quien recoge.", c.texto())
        // Con la recogida encendida y lo de los monstruos ignorado, lo mismo.
        val d = assertNotNull(medir(recoge = 50, otros = 0, forma = F).concluir(partida))
        assertEquals(RecogidaDirigida.Veredicto.PASA, d.veredicto); assertEquals(F, d.forma)
        assertTrue(d.texto().startsWith("comprobado: con la recogida encendida y lo que sueltan los monstruos en sus «Objetos ignorados», a Draus no le llega"), d.texto())
        // Sin punto de partida no se sabe a dónde va lo suyo: solo que no les llega (lo de una forma que ya se vio pasar, tras reiniciar la app).
        val e = assertNotNull(medir(recoge = 50, otros = 0, forma = AF).concluir())
        assertEquals(RecogidaDirigida.Veredicto.SALTA, e.veredicto); assertEquals(PASA, e.resultado)
        assertEquals("con la recogida apagada y lo que sueltan los monstruos en sus «Objetos ignorados», a Draus no le llega lo de los monstruos " +
            "(0 en 4 min; a GrinSluner, que recoge, 200 en 4 min).", e.texto())
    }

    @Test fun `con el filtro no les llega pero a quien recoge le llega lo mismo - se pierde`() {
        val c = assertNotNull(medir(recoge = 14, otros = 0, forma = AF).concluir(partida))
        assertEquals(RecogidaDirigida.Veredicto.SE_PIERDE, c.veredicto); assertEquals(SE_PIERDE, c.resultado)
        assertEquals("con la recogida apagada y lo que sueltan los monstruos en sus «Objetos ignorados», a Draus no le llega lo de los monstruos (0 en 4 min), " +
            "pero a GrinSluner, que recoge, le llega lo mismo que antes (36 por cada 100 monstruos; antes, 36): lo que le tocaba a Draus no le llega a nadie.", c.texto())
        // Un poco más que antes (16 por minuto) tampoco es lo de los cuatro.
        assertEquals(RecogidaDirigida.Veredicto.SE_PIERDE, medir(recoge = 16, otros = 0, forma = F).concluir(partida)?.veredicto)
    }

    @Test fun `con el filtro les sigue llegando - no cambia`() {
        val c = assertNotNull(medir(recoge = 14, otros = 13, forma = AF).concluir(partida))
        assertEquals(RecogidaDirigida.Veredicto.NO_SALTA, c.veredicto); assertEquals(AF, c.forma); assertEquals(NO_CAMBIA, c.resultado)
        assertEquals("Draus, con la recogida apagada y lo que sueltan los monstruos en sus «Objetos ignorados», sigue recibiendo lo de los monstruos " +
            "(52 en 4 min; a GrinSluner, que recoge, 56 en 4 min): así tampoco cambia a quién le toca.", c.texto())
    }

    @Test fun `entre medio se sigue midiendo, y a las tres ventanas se dice lo que mas se le parece`() {
        // Le llega el doble que antes (se esperaba el cuádruple): ni lo mismo ni lo de todos.
        assertNull(medir(recoge = 28, otros = 0, forma = AF).concluir(partida))
        assertNull(medir(recoge = 28, otros = 0, forma = AF, minutos = 8).concluir(partida))
        // A los 9 min: el doble queda más cerca de «lo mismo» (1) que la mitad de camino a lo esperado (2,05): se pierde. Con 2,5 veces, pasa.
        assertEquals(RecogidaDirigida.Veredicto.SE_PIERDE, medir(recoge = 28, otros = 0, forma = AF, minutos = 9).concluir(partida)?.veredicto)
        assertEquals(RecogidaDirigida.Veredicto.PASA, medir(recoge = 32, otros = 0, forma = AF, minutos = 9).concluir(partida)?.veredicto)
        // Con poco caído para quien recoge (menos de 30 objetos) no se compara todavía.
        assertNull(medir(recoge = 7, otros = 0, forma = AF).concluir(partida))
    }

    @Test fun `sin la cuenta de monstruos se compara por minuto`() {
        val c = assertNotNull(medir(recoge = 50, otros = 0, forma = AF, conMonstruos = false).concluir(partida))
        assertEquals(RecogidaDirigida.Veredicto.PASA, c.veredicto)
        assertEquals("50 por minuto; antes, 14", c.comparado())
        assertEquals("GrinSluner (recoge): 200 en 4 min", c.recoge.texto())
        assertEquals(RecogidaDirigida.Veredicto.SE_PIERDE, medir(recoge = 15, otros = 0, forma = AF, conMonstruos = false).concluir(partida)?.veredicto)
    }

    @Test fun `mientras se esta cambiando de forma solo se dice si a los de la nueva les sigue llegando`() {
        // SandSliner todavía con la recogida apagada sola (su guardado no quedó) y le sigue llegando: lo de GrinSluner sube menos de lo esperado.
        // No es que se pierda: no se dice nada hasta que estén todos igual.
        assertNull(medir(recoge = 25, otros = 0, forma = AF, uno = "SandSliner" to A).concluir(partida))
        // Pero si a uno con el filtro le sigue llegando, eso ya se sabe.
        val c = assertNotNull(medir(recoge = 14, otros = 13, forma = AF, uno = "SandSliner" to A).concluir(partida))
        assertEquals(RecogidaDirigida.Veredicto.NO_SALTA, c.veredicto); assertEquals(AF, c.forma)
    }

    @Test fun `al cambiar de forma se mide de nuevo, y la cuenta de monstruos que vuelve a empezar tambien`() {
        val v = RecogidaDirigida.Vigia()
        v.mirar("Draus", MAPA, true, 100, 0, false, 500); v.mirar("Draus", MAPA, true, 100, 1 * min, false, 500); v.mirar("Draus", MAPA, true, 140, 3 * min, false, 580)
        assertEquals(listOf(RecogidaDirigida.Medida("Draus", true, 40, 2 * min, false, 80)), v.medidas())
        // Se le ponen los «Objetos ignorados»: otra forma, otra medida (con su minuto de gracia).
        v.mirar("Draus", MAPA, true, 150, 4 * min, true, 620)
        assertTrue(v.medidas().isEmpty())
        v.mirar("Draus", MAPA, true, 152, 5 * min, true, 660); v.mirar("Draus", MAPA, true, 152, 7 * min, true, 740)
        assertEquals(listOf(RecogidaDirigida.Medida("Draus", true, 0, 2 * min, true, 80)), v.medidas())
        // Se reconectó: su cuenta de monstruos vuelve a empezar, y la medida también.
        v.mirar("Draus", MAPA, true, 152, 8 * min, true, 3)
        assertEquals(listOf(RecogidaDirigida.Medida("Draus", true, 0, 0, true, 0)), v.medidas())
        // Con pocos monstruos contados no se dice lo que llega por cada 100.
        assertNull(RecogidaDirigida.Medida("Draus", true, 5, 2 * min, true, 20).porCien)
        assertEquals("Draus (apagada e ignora): 0 en 2 min (0 por cada 100 monstruos)", RecogidaDirigida.Medida("Draus", true, 0, 2 * min, true, 80).texto())
        assertEquals("Draus (ignora): 3 en 2 min", RecogidaDirigida.Medida("Draus", false, 3, 2 * min, true).texto())
    }

    @Test fun `se concluye con la ronda entera - al que no se mira se lo espera, y al que vuelve tambien`() {
        val v = RecogidaDirigida.Vigia()
        // Cada minuto, a cada uno de [quienes] le llegaron 12 objetos más (a GrinSluner, que recoge, 14).
        fun mirar(minuto: Int, vararg quienes: String) = quienes.forEach { v.mirar(it, MAPA, it != "GrinSluner", (if (it == "GrinSluner") 14L else 12L) * minuto, minuto * min) }
        for (m in 0..3) mirar(m, "GrinSluner", "Draus", "MordeSlime")
        // MordeSlime salió a la tienda: no se lo mira. Con su medida a medias no se concluye (antes se concluía con los que hubiera).
        mirar(4, "GrinSluner", "Draus")
        assertNull(v.concluir())
        mirar(5, "GrinSluner", "Draus")
        assertNull(v.concluir())
        // Más de 2 min sin mirarlo: ya no se lo cuenta, y se concluye con los que están.
        mirar(6, "GrinSluner", "Draus")
        val c = assertNotNull(v.concluir())
        assertEquals(RecogidaDirigida.Veredicto.NO_SALTA, c.veredicto); assertEquals(2, c.reciben)
        assertEquals(listOf("Draus", "GrinSluner"), v.medidas().map { it.quien }.sorted())
        // Vuelve: hasta que su medida no llega a los 3 min se espera, y después se cuenta entre los tres.
        for (m in 7..10) { mirar(m, "GrinSluner", "Draus", "MordeSlime"); assertNull(v.concluir(), "minuto $m") }
        mirar(11, "GrinSluner", "Draus", "MordeSlime")
        assertEquals(3, assertNotNull(v.concluir()).reciben)
        // A uno le cambia la recogida: lo de todos se mide de nuevo, con su minuto de gracia.
        v.deNuevo(12 * min)
        assertTrue(v.medidas().isEmpty())
        for (m in 12..15) { mirar(m, "GrinSluner", "Draus", "MordeSlime"); assertNull(v.concluir(), "minuto $m") }
        mirar(16, "GrinSluner", "Draus", "MordeSlime")
        assertEquals("GrinSluner (recoge): 42 en 3 min", assertNotNull(v.concluir()).recoge.texto())
    }

    @Test fun `con la recogida apagada sola y un punto de partida tambien se sabe a donde va lo suyo`() {
        val pasa = assertNotNull(medir(recoge = 50, otros = 0, forma = A).concluir(partida))
        assertEquals(RecogidaDirigida.Veredicto.PASA, pasa.veredicto)
        assertEquals("comprobado: con la recogida apagada a Draus no le llega lo de los monstruos (0 en 4 min) y a GrinSluner, que recoge, le llega más que antes " +
            "(128 por cada 100 monstruos; antes, 36). El juego salta su turno de la Bolsa común: lo del grupo va a quien recoge.", pasa.texto())
        val pierde = assertNotNull(medir(recoge = 14, otros = 0, forma = A).concluir(partida))
        assertEquals(RecogidaDirigida.Veredicto.SE_PIERDE, pierde.veredicto)
        assertTrue(pierde.texto().endsWith("le llega lo mismo que antes (36 por cada 100 monstruos; antes, 36): lo que le tocaba a Draus no le llega a nadie."), pierde.texto())
    }
}
