package roidle.nucleo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.247: el riesgo de cada mapa con las pociones como las toma el ayudante automático del juego (un trago cada 0,8 s bajo el 50 % de
 * vida), lo que se recupera solo y lo que curan, y lo medido. Antes se comparaba todo lo que te quitan en la pelea con tu vida, sin
 * nada de eso: una pelea larga contra uno que pega poco salía «te puede matar».
 */
class RiesgoConPocionesV247Test {
    private val datos = DatosDelJuego.delRecurso()
    private fun e(i: Int, id: Int, p: Int) = EnMochila(i, id, 4, 1, p.toLong(), 0)
    private val ropa = listOf(e(3, 2501, 0x04), e(4, 2401, 0x40))
    /** Caballero 70 con Katana, Cota de malla, Capucha y Sandalias. */
    private val caballero = Luchador.armar(70, Atributos(80, 60, 40, 1, 30, 1), HpDeClase.estimar("Knight", 70, 40).toInt(), emptyMap(),
        listOf(e(1, 1116, 0x22), e(2, 2314, 0x10)) + ropa, datos)
    private val cazador = Luchador.armar(68, Atributos(1, 50, 20, 10, 80, 20), HpDeClase.estimar("Hunter", 68, 20).toInt(), emptyMap(),
        listOf(e(1, 1705, 0x22), e(2, 2302, 0x10)) + ropa, datos)
    private val blanca = Pociones.de(listOf(504), datos)
    private val roja = Pociones.de(listOf(501), datos)

    // --- La pelea ([Aguante.pelea]) ---

    @Test fun `una pelea larga contra uno que pega poco no te mata si las pociones alcanzan`() {
        // 1.000 HP; te quitan 30 por segundo durante 120 s: 3.600 en toda la pelea (antes, «te puede matar»). Bajo el 50 %, una Roja
        // (~88 con VIT) cada 0,8 s cura ~110 por segundo: la vida se queda en el límite.
        val a = Aguante.pelea(1000.0, 30.0, 120.0, 60.0, 2.0, 88.0)
        assertEquals(Aguante.Nivel.AGUANTA, a.nivel)
        assertTrue("${a.vidaMinima}", a.vidaMinima > 450)
        assertEquals(110.0, a.curaPociones, 0.01)
    }

    @Test fun `si te quitan más de lo que curan las pociones y la pelea es larga, te mata`() {
        val a = Aguante.pelea(1000.0, 200.0, 60.0, 150.0, 2.0, 88.0)
        assertEquals(Aguante.Nivel.CAE, a.nivel)
        assertEquals(Aguante.Motivo.DESGASTE, a.motivo)
        // La misma pelea, corta: no llega a vaciarte (500 de margen bajo el límite, pierdes ~88 por segundo).
        assertTrue(Aguante.pelea(1000.0, 200.0, 4.0, 150.0, 2.0, 88.0).nivel < Aguante.Nivel.CAE)
    }

    @Test fun `un golpe que se lleva lo que queda en lo más bajo de la pelea te mata`() {
        val a = Aguante.pelea(1000.0, 80.0, 60.0, 600.0, 2.0, 88.0)
        assertEquals(Aguante.Nivel.CAE, a.nivel)
        assertEquals(Aguante.Motivo.GOLPE, a.motivo)
        // Uno que se lleva la mitad de lo que queda: arriesgado.
        assertEquals(Aguante.Nivel.JUSTO, Aguante.pelea(1000.0, 80.0, 60.0, 300.0, 2.0, 88.0).nivel)
    }

    @Test fun `si las pociones apenas alcanzan es arriesgado`() {
        val a = Aguante.pelea(1000.0, 100.0, 60.0, 100.0, 2.0, 88.0)
        assertEquals(Aguante.Nivel.JUSTO, a.nivel)
        assertEquals(Aguante.Motivo.DESGASTE, a.motivo)
    }

    @Test fun `sin tiempo para pegarte o recuperando más de lo que te quitan no hay riesgo`() {
        assertEquals(Aguante.Nivel.AGUANTA, Aguante.pelea(1000.0, 500.0, 0.0, 400.0, 2.0, 88.0).nivel)
        assertEquals(Aguante.Nivel.AGUANTA, Aguante.pelea(1000.0, 40.0, 600.0, 100.0, 50.0, 0.0).nivel)
    }

    @Test fun `sin pociones el desgaste te vacía`() {
        assertEquals(Aguante.Nivel.CAE, Aguante.pelea(1000.0, 40.0, 60.0, 100.0, 2.0, 0.0).nivel)
    }

    @Test fun `si la caza gasta pociones cada pelea empieza en el límite`() {
        val llena = Aguante.pelea(1000.0, 60.0, 5.0, 100.0, 2.0, 88.0)
        val enElLimite = Aguante.pelea(1000.0, 60.0, 5.0, 100.0, 2.0, 88.0, empiezaLlena = false)
        assertTrue(enElLimite.vidaMinima < llena.vidaMinima)
        assertEquals(Aguante.Nivel.AGUANTA, enElLimite.nivel)
    }

    // --- El mapa ([MotorDeCaza.rendimiento]) ---

    @Test fun `Caballero 70 en la Raíz de Yggdrasil 1 ya no sale que te puede matar`() {
        val r = MotorDeCaza.rendimiento("nyd_dun01", caballero, datos, null, emptySet(), blanca, corregir = false)!!
        // v1.325: desde la 1.2.4 los monstruos de ahí pegan 2,7 veces más: gasta muchas pociones (antes POCIONES), pero no lo matan.
        assertEquals(Riesgo.ARRIESGADO, r.riesgo)
    }

    @Test fun `donde los golpes pasan lo que cura la poción sigue siendo mortal y dice por qué`() {
        val r = MotorDeCaza.rendimiento("tha_t10", caballero, datos, null, emptySet(), blanca, corregir = false)!!
        assertEquals(Riesgo.MORTAL, r.riesgo)
        assertTrue(r.notas.toString(), r.notas.any {
            it.startsWith("Te puede matar: contra Lady Solace te quitan ~") && "Poción Blanca (un trago cada 0,8 s bajo el 50 % de vida) cura ~" in it &&
                it.endsWith("no alcanza.")
        })
    }

    @Test fun `arriesgado solo por las pociones que gasta lo dice`() {
        val r = MotorDeCaza.rendimiento("gl_church", caballero, datos, null, emptySet(), blanca, corregir = false)!!
        assertEquals(Riesgo.ARRIESGADO, r.riesgo)
        assertTrue(r.pocionesHora > 400)
        assertTrue(r.notas.toString(), r.notas.any { it.startsWith("Arriesgado: aguantas cada pelea, pero gastas ~") && "Poción Blanca por hora (más de 400)" in it })
    }

    @Test fun `con una poción que cura menos el riesgo no baja`() {
        for (mapa in listOf("nyd_dun01", "gl_church", "c_tower1", "tha_t10")) {
            val b = MotorDeCaza.rendimiento(mapa, caballero, datos, null, emptySet(), blanca, corregir = false)!!
            val r = MotorDeCaza.rendimiento(mapa, caballero, datos, null, emptySet(), roja, corregir = false)!!
            assertTrue("$mapa: ${b.riesgo} con Blanca, ${r.riesgo} con Roja", r.riesgo.orden >= b.riesgo.orden)
        }
    }

    // --- Lo medido ---

    @Test fun `donde ya cazaste una hora sin morir no te puede matar, y si mueres ahí vuelve`() {
        val antes = MotorDeCaza.correccion
        val mem = MemoriaDeMapas()
        try {
            MotorDeCaza.correccion = mem
            assertEquals(Riesgo.MORTAL, MotorDeCaza.rendimiento("tha_t10", caballero, datos, null, emptySet(), blanca)!!.riesgo)
            mem.horasCazando("tha_t10", 70.0)
            assertTrue(mem.horasSinMorir("tha_t10") >= MemoriaDeMapas.HORAS_SIN_MORIR)
            val con = MotorDeCaza.rendimiento("tha_t10", caballero, datos, null, emptySet(), blanca)!!
            assertEquals(Riesgo.ARRIESGADO, con.riesgo)
            assertTrue(con.notas.toString(), con.notas.any { it.startsWith("Lo medido: ya cazaste aquí ~") && "queda en «arriesgado» aunque el cálculo diga «te puede matar»" in it })
            assertTrue(con.notas.toString(), con.notas.any { it.startsWith("Según el cálculo te puede matar: contra Lady Solace") })
            // Media hora no alcanza.
            val otra = MemoriaDeMapas().also { it.horasCazando("tha_t10", 30.0) }
            MotorDeCaza.correccion = otra
            assertEquals(Riesgo.MORTAL, MotorDeCaza.rendimiento("tha_t10", caballero, datos, null, emptySet(), blanca)!!.riesgo)
            MotorDeCaza.correccion = mem
            mem.murio("tha_t10")
            assertEquals(0.0, mem.horasSinMorir("tha_t10"), 0.0)
            assertEquals(Riesgo.MORTAL, MotorDeCaza.rendimiento("tha_t10", caballero, datos, null, emptySet(), blanca)!!.riesgo)
        } finally {
            MotorDeCaza.correccion = antes
        }
    }

    // --- En grupo ([CazaEnGrupo.rendimiento]) ---

    @Test fun `en grupo el tanque aguanta con sus pociones y lo que recupera`() {
        val g = listOf(CazaEnGrupo.Miembro("K", caballero, tanque = true, pocion = blanca), CazaEnGrupo.Miembro("H", cazador, pocion = blanca))
        // Antes: «te puede matar» en los dos (lo que recibía el Caballero en la peor pelea contra su vida).
        // v1.325: la Raíz de Yggdrasil 1 pega 2,7 veces más desde la 1.2.4 (antes POCIONES).
        assertEquals(Riesgo.ARRIESGADO, CazaEnGrupo.rendimiento("nyd_dun01", g, datos, null, true)!!.riesgo)
        assertEquals(Riesgo.ARRIESGADO, CazaEnGrupo.rendimiento("c_tower1", g, datos, null, true)!!.riesgo)
    }

    @Test fun `en grupo cuenta la poción del tanque, sin ella la Roja`() {
        val conBlanca = listOf(CazaEnGrupo.Miembro("K", caballero, tanque = true, pocion = blanca), CazaEnGrupo.Miembro("H", cazador))
        val sinPocion = listOf(CazaEnGrupo.Miembro("K", caballero, tanque = true), CazaEnGrupo.Miembro("H", cazador))
        for (mapa in listOf("nyd_dun01", "c_tower1", "tha_t10", "gl_church")) {
            val b = CazaEnGrupo.rendimiento(mapa, conBlanca, datos, null, true)!!
            val r = CazaEnGrupo.rendimiento(mapa, sinPocion, datos, null, true)!!
            assertTrue("$mapa: ${b.riesgo} con Blanca, ${r.riesgo} sin poción", r.riesgo.orden >= b.riesgo.orden)
        }
    }

    @Test fun `en grupo también manda lo medido`() {
        val antes = MotorDeCaza.correccion
        val g = listOf(CazaEnGrupo.Miembro("K", caballero, tanque = true, pocion = blanca), CazaEnGrupo.Miembro("H", cazador, pocion = blanca))
        try {
            MotorDeCaza.correccion = MemoriaDeMapas()
            val sin = CazaEnGrupo.rendimiento("tha_t10", g, datos, null, true)!!.riesgo
            MotorDeCaza.correccion = MemoriaDeMapas().also { it.horasCazando("tha_t10", 90.0) }
            val con = CazaEnGrupo.rendimiento("tha_t10", g, datos, null, true)!!.riesgo
            if (sin == Riesgo.MORTAL) assertEquals(Riesgo.ARRIESGADO, con) else assertEquals(sin, con)
        } finally {
            MotorDeCaza.correccion = antes
        }
    }
}
