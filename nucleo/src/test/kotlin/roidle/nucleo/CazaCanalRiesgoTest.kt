package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v164 · Cazar: la competencia es la del canal al que entra la app (no la de todo el mapa) y el riesgo cuenta a los agresivos que
 * se suman a la pelea y que con el 50 % de peso o más no se regenera HP.
 */
class CazaCanalRiesgoTest {
    private val datos = DatosDelJuego.delRecurso()
    private val espada = EnMochila(1, 1101, 4, 1, 0x02, 0)
    private val camisa = EnMochila(2, 2301, 4, 1, 0x10, 0)
    private fun espadachin(nivel: Int = 30, hp: Int = 900, vit: Int = 20) =
        Luchador.armar(nivel, Atributos(50, 20, vit, 1, 20, 1), hp, emptyMap(), listOf(espada, camisa), datos)

    @After fun limpiar() { MotorDeCaza.jugadoresDe = null; MotorDeCaza.viajes = null }

    /**
     * Un mapa de prueba con [objetivo] (el que se caza) y [otro] (que el bot evita; por omisión uno fuerte), cada uno con su agresividad.
     */
    private fun mapaDePrueba(otroAgresivo: Boolean, elOtro: MonstruoInfo? = null): Pair<DatosDelJuego, Set<Int>> {
        val base = datos.monstruos.getValue(1002) // Poring: el que se caza
        val fuerte = elOtro ?: datos.monstruos.values.filter { it.ataca && !it.jefe && it.nivel in 40..60 && it.atkMax in 150..400 }.maxBy { it.atkMax }
        val otro = fuerte.copy(id = 990001, agresivo = otroAgresivo)
        val m = mapOf(base.id to base.copy(agresivo = false), otro.id to otro)
        val info = DatosDelJuego.InfoMapa("Prueba", 100, 100, 1, listOf(base.id to 60, otro.id to 40))
        return DatosDelJuego(mapOf("prueba" to info), datos.objetos, monstruos = m, combate = datos.combate) to setOf(otro.id)
    }

    @Test
    fun `el canal más vacío lleva una parte de la gente del mapa`() {
        assertEquals(0, Competencia.enCanal(0))
        assertEquals(1, Competencia.enCanal(1))
        assertEquals(2, Competencia.enCanal(5))   // visto: 3 y 2
        assertEquals(9, Competencia.enCanal(44))  // visto: 19, 9 y 16
        assertEquals(11, Competencia.enCanal(55)) // visto: 40, 3 (lleno) y 12
        assertEquals(60, Competencia.enCanal(300))
        assertEquals(30, Competencia.enCanal(300, 0.1))
    }

    @Test
    fun `un mapa lleno de gente ya no sale hasta 3 veces más lento`() {
        val yo = espadachin()
        val mapa = "prt_fild08"
        MotorDeCaza.jugadoresDe = { 300 } // como antes: todos los jugadores del mapa
        val conTodos = assertNotNull(MotorDeCaza.rendimiento(mapa, yo, datos, null))
        MotorDeCaza.jugadoresDe = { Competencia.enCanal(300) } // los del canal más vacío (desde la v1.366, solo en la Guarida de los Jefes)
        val conCanal = assertNotNull(MotorDeCaza.rendimiento(mapa, yo, datos, null))
        MotorDeCaza.jugadoresDe = { 0 }
        val vacio = assertNotNull(MotorDeCaza.rendimiento(mapa, yo, datos, null))
        assertTrue(conCanal.abatesHora > conTodos.abatesHora * 1.3, "canal ${conCanal.abatesHora} contra todos ${conTodos.abatesHora}")
        assertTrue(conCanal.abatesHora < vacio.abatesHora, "la gente del canal sigue contando")
    }

    @Test
    fun `sin la cuenta de la app se estima el canal con el total del catálogo`() {
        val yo = espadachin()
        val cat = Catalogo(emptyList(), 0, emptyList(), mapOf("prt_fild08" to 300), null, null, null)
        val sinCatalogo = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, null))
        val conCatalogo = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, cat))
        MotorDeCaza.jugadoresDe = { 60 }
        val sesenta = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, null))
        assertEquals(sesenta.abatesHora, conCatalogo.abatesHora, 1e-6) // 300 en el mapa → ~60 en el canal
        assertTrue(conCatalogo.abatesHora < sinCatalogo.abatesHora)
    }

    @Test
    fun `aprende qué parte del mapa toca en el canal y la guarda`() {
        val m = MemoriaDeMapas()
        assertEquals(0.2, m.parteDelCanal, 1e-9)
        repeat(20) { m.canal(5, 50) } // siempre el 10 %
        assertTrue(m.parteDelCanal < 0.13, "parte ${m.parteDelCanal}")
        val antes = m.parteDelCanal
        m.canal(10, 5) // imposible (más en el canal que en el mapa): no cuenta
        assertEquals(antes, m.parteDelCanal, 1e-12)
        val leida = MemoriaDeMapas.leer(m.aTexto())
        assertEquals(m.parteDelCanal, leida.parteDelCanal, 1e-9)
    }

    @Test
    fun `olvidar el ritmo deja las muertes y la EXP medidas`() {
        val m = MemoriaDeMapas()
        m.medir("prt_fild08", 300.0, 200.0, 10, 5.0)
        m.medir("prt_fild08", 310.0, 200.0, 12, 5.0)
        m.murio("prt_fild08")
        m.medirExtra("prt_fild08", MemoriaDeMapas.Medida.EXP, 120.0, 100.0)
        assertEquals(2, m.creencia("prt_fild08", 10, 1.0).muestras)
        m.olvidarRitmo()
        assertEquals(0, m.creencia("prt_fild08", 10, 1.0).muestras)
        assertEquals(1.0, m.de("prt_fild08")!!.muertes, 0.01)
        assertTrue(m.factor("prt_fild08", MemoriaDeMapas.Medida.EXP).second > 0)
    }

    @Test
    fun `con el 70 por ciento de peso o más no regenera`() {
        // v1.186 (wiki: «a partir de 70% do peso o HP e o SP param de recuperar sozinhos»; antes la app cortaba en el 50 %).
        assertEquals(1.0, Viajes(1000.0).conRegen, 1e-9)                       // sin peso máximo: como antes
        assertEquals(1.0, Viajes(1500.0, pesoMax = 10000.0).conRegen, 1e-9)     // lo que no vende es el 55 %: regenera (antes no)
        assertEquals(1.0, Viajes(6000.0, pesoMax = 10000.0).conRegen, 1e-9)     // de 10 % a 70 %: siempre bajo el 70 %
        assertEquals(1.0, Viajes(2.0, pesoMax = 10000.0).conRegen, 1e-9)        // casi en el 70 %
        assertEquals(0.0, Viajes(1.0, pesoMax = 10000.0).conRegen, 1e-9)        // la app manda 1 cuando ya no cabe nada (lo que no vende llega al 70 %)
        assertEquals(0.0, Viajes(0.0, pesoMax = 10000.0).conRegen, 1e-9)        // lo que no vende ya es el 70 %
        assertEquals(0.0, Viajes(-500.0, pesoMax = 10000.0).conRegen, 1e-9)     // y más
    }

    @Test
    fun `el peso alto sube las pociones y la regeneración baja`() {
        val yo = espadachin(hp = 700, vit = 1)
        val (d, evitar) = mapaDePrueba(otroAgresivo = true)
        // Los mismos viajes; solo cambia saber el peso máximo (lo que no vende ya es el 70 %: no regenera nunca).
        MotorDeCaza.viajes = Viajes(0.0, 150.0)
        val ligero = assertNotNull(MotorDeCaza.rendimiento("prueba", yo, d, null, evitar))
        MotorDeCaza.viajes = Viajes(0.0, 150.0, pesoMax = 10000.0)
        val pesado = assertNotNull(MotorDeCaza.rendimiento("prueba", yo, d, null, evitar))
        assertTrue(MotorDeCaza.regenSeg(yo) < MotorDeCaza.regenSeg(yo, null))
        assertEquals(ligero.abatesHora, pesado.abatesHora, 1e-6)
        assertTrue(pesado.pocionesHora > ligero.pocionesHora, "pesado ${pesado.pocionesHora} ligero ${ligero.pocionesHora}")
        assertTrue(pesado.notas.any { "no regenera" in it }, pesado.notas.toString())
    }

    @Test
    fun `los agresivos que se suman cuentan en el riesgo y en las pociones`() {
        val yo = espadachin()
        val (pasivo, evitar) = mapaDePrueba(otroAgresivo = false)
        val (agresivo, _) = mapaDePrueba(otroAgresivo = true)
        assertEquals(0.0, MotorDeCaza.agresivos("prueba", pasivo).pSuma, 1e-9)
        val ag = MotorDeCaza.agresivos("prueba", agresivo)
        assertTrue(ag.pSuma > 0.1, "pSuma ${ag.pSuma}")
        val sin = assertNotNull(MotorDeCaza.rendimiento("prueba", yo, pasivo, null, evitar))
        val con = assertNotNull(MotorDeCaza.rendimiento("prueba", yo, agresivo, null, evitar))
        assertTrue(sin.peleas.all { it.extraAgresivos == 0.0 })
        assertTrue(con.peleas.all { it.extraAgresivos > 0.0 })
        assertEquals(sin.abatesHora, con.abatesHora, 1e-6) // no cambia el ritmo, solo lo que te hacen
        assertTrue(con.pocionesHora > sin.pocionesHora, "con ${con.pocionesHora} sin ${sin.pocionesHora}")
        assertTrue(con.riesgo.orden > sin.riesgo.orden, "con ${con.riesgo} sin ${sin.riesgo}")
        assertTrue(con.notas.any { it.startsWith("Agresivos:") }, con.notas.toString())
    }

    @Test
    fun `el simulador de riesgo usa la misma cuenta de agresivos y de peso`() {
        // Con 1.500 de HP (con 700 muere cada minuto y medio y la regeneración no se nota entre muerte y muerte: v1.186).
        val yo = espadachin(hp = 1500, vit = 1)
        // v1.271: el agresivo que el bot ignora se queda encima ([Ignorados.pila]); con el fuerte, 3 encima lo matan cada minuto, con peso o
        // sin él. Uno que entre 3 quita más de lo que se recupera solo y menos de lo que curan las Rojas: ahí la regeneración se nota.
        val medio = datos.monstruos.values.filter { it.ataca && !it.jefe }.map { it to MotorDeCaza.dpsContra(yo, it) }
            .filter { (_, dps) -> dps * Ignorados.JUNTOS in 4.0..20.0 }.minBy { it.second }.first
        val (d, evitar) = mapaDePrueba(otroAgresivo = true, elOtro = medio)
        val (pasivo, _) = mapaDePrueba(otroAgresivo = false, elOtro = medio)
        val roja = Pociones.de(listOf(501), datos)
        MotorDeCaza.viajes = Viajes(0.0, 150.0)
        val ligero = assertNotNull(SimuladorDeRiesgo.simular("prueba", yo, d, null, evitar, roja, 50, horas = 4.0))
        val sinAgresivo = assertNotNull(SimuladorDeRiesgo.simular("prueba", yo, pasivo, null, evitar, roja, 50, horas = 4.0))
        MotorDeCaza.viajes = Viajes(0.0, 150.0, pesoMax = 10000.0)
        val pesado = assertNotNull(SimuladorDeRiesgo.simular("prueba", yo, d, null, evitar, roja, 50, horas = 4.0))
        println("simulador · ${medio.nombre} · ligero: ${ligero.pocionesHora} pociones/h, ${ligero.muertesPorHora} muertes/h · pesado: ${pesado.pocionesHora}, " +
            "${pesado.muertesPorHora} · sin el agresivo: ${sinAgresivo.pocionesHora}")
        // Los ignorados encima gastan pociones (la misma cuenta del motor).
        assertTrue(ligero.pocionesHora > sinAgresivo.pocionesHora + 10, "con ${ligero.pocionesHora} sin ${sinAgresivo.pocionesHora}")
        // Sin regenerar se gasta más o se muere más (cada muerte corta la pelea y no gasta pociones).
        assertTrue(pesado.muertesPorHora > ligero.muertesPorHora || pesado.pocionesHora > ligero.pocionesHora,
            "pesado ${pesado.pocionesHora}/${pesado.muertesPorHora} ligero ${ligero.pocionesHora}/${ligero.muertesPorHora}")
    }

    @Test
    fun `en grupo el tanque también recibe a los agresivos`() {
        val yo = espadachin()
        val (pasivo, evitar) = mapaDePrueba(otroAgresivo = false)
        val (agresivo, _) = mapaDePrueba(otroAgresivo = true)
        val miembros = listOf(CazaEnGrupo.Miembro("A", yo, tanque = true), CazaEnGrupo.Miembro("B", yo))
        val sin = assertNotNull(CazaEnGrupo.rendimiento("prueba", miembros, pasivo, null, true, evitar = evitar))
        val con = assertNotNull(CazaEnGrupo.rendimiento("prueba", miembros, agresivo, null, true, evitar = evitar))
        assertTrue(con.riesgo.orden >= sin.riesgo.orden, "con ${con.riesgo} sin ${sin.riesgo}")
    }

    @Test
    fun `la peor pelea con un agresivo encima sube el riesgo y lo dice`() {
        // Pocos agresivos (en promedio suman poco) pero uno que pega fuerte: la peor pelea lo lleva y el riesgo lo dice.
        val base = datos.monstruos.getValue(1002)
        val fuerte = datos.monstruos.values.filter { it.ataca && !it.jefe && it.nivel in 40..60 && it.atkMax in 150..400 }.maxBy { it.atkMax }
        val m = mapOf(base.id to base.copy(agresivo = false), 990001 to fuerte.copy(id = 990001, agresivo = true))
        fun datosCon(nAgresivos: Int) = DatosDelJuego(mapOf("prueba" to DatosDelJuego.InfoMapa("Prueba", 100, 100, 1, listOf(base.id to 200, 990001 to nAgresivos))),
            datos.objetos, monstruos = m, combate = datos.combate)
        val yo = espadachin()
        val sin = assertNotNull(MotorDeCaza.rendimiento("prueba", yo, datosCon(0), null, setOf(990001)))
        val con = assertNotNull(MotorDeCaza.rendimiento("prueba", yo, datosCon(6), null, setOf(990001)))
        assertTrue(con.riesgo.orden > sin.riesgo.orden, "con ${con.riesgo} sin ${sin.riesgo}")
        assertTrue(con.notas.any { it.startsWith("Agresivos:") && "lo peor" in it }, con.notas.toString())
    }

    @Test
    fun `en grupo el tanque cuenta a los agresivos aunque sin ellos esté seguro`() {
        // Un objetivo que no ataca y tarda en morir (mucho HP): sin agresivos es seguro; con uno fuerte que se suma, no.
        val base = datos.monstruos.values.filter { !it.jefe && !it.agresivo && !it.ataca && it.hp in 3000..9000 }.minBy { it.hp }
        val fuerte = datos.monstruos.values.filter { it.ataca && !it.jefe && it.nivel in 40..60 && it.atkMax in 150..400 }.maxBy { it.atkMax }
        fun mapa(ag: Boolean) = DatosDelJuego(mapOf("prueba" to DatosDelJuego.InfoMapa("Prueba", 100, 100, 1, listOf(base.id to 60, 990001 to 40))), datos.objetos,
            monstruos = mapOf(base.id to base, 990001 to fuerte.copy(id = 990001, agresivo = ag)), combate = datos.combate)
        val yo = espadachin(hp = 900, vit = 20)
        val miembros = listOf(CazaEnGrupo.Miembro("A", yo, tanque = true), CazaEnGrupo.Miembro("B", yo))
        val sin = assertNotNull(CazaEnGrupo.rendimiento("prueba", miembros, mapa(false), null, true, evitar = setOf(990001)))
        val con = assertNotNull(CazaEnGrupo.rendimiento("prueba", miembros, mapa(true), null, true, evitar = setOf(990001)))
        assertTrue(con.riesgo.orden > sin.riesgo.orden, "con ${con.riesgo} sin ${sin.riesgo}")
    }

    @Test
    fun `cada personaje usa su propio peso para regenerar`() {
        val yo = espadachin(hp = 700, vit = 1)
        val (d, evitar) = mapaDePrueba(otroAgresivo = true)
        MotorDeCaza.viajes = Viajes(0.0, 150.0, pesoMax = 10000.0) // la principal, en el 70 % con lo que no vende: no regenera
        val principal = assertNotNull(MotorDeCaza.rendimiento("prueba", yo, d, null, evitar))
        // Un acompañante con los mismos viajes pero sin peso de más (su mochila, no la de la principal): sí regenera.
        val acompanante = assertNotNull(MotorDeCaza.rendimiento("prueba", yo, d, null, evitar, viajesPropios = Viajes(0.0, 150.0)))
        assertTrue(acompanante.pocionesHora < principal.pocionesHora, "acompañante ${acompanante.pocionesHora} principal ${principal.pocionesHora}")
        assertTrue(acompanante.notas.none { "no regenera" in it })
    }
}
