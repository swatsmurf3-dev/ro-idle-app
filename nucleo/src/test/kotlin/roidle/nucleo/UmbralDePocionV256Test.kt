package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.256: lo que aguantas en cada pelea se cuenta con el % de vida al que tu bot toma las pociones (`sobrevivencia.pocoesHp.abaixoDe`;
 * el autopiloto lo pone entre el 30 y el 70 %), no con el 50 % fijo de la v1.247. Quien bebe al 70 % llega a lo más bajo de la pelea con
 * más vida, y un golpe fuerte ya no lo mata; quien bebe al 30 %, con menos.
 */
class UmbralDePocionV256Test {
    private val datos = DatosDelJuego.delRecurso()
    private fun e(i: Int, id: Int, p: Int) = EnMochila(i, id, 4, 1, p.toLong(), 0)
    private val ropa = listOf(e(3, 2501, 0x04), e(4, 2401, 0x40))
    /** Caballero 70 con Katana, Cota de malla, Capucha y Sandalias (el de la v1.247). */
    private val caballero = Luchador.armar(70, Atributos(80, 60, 40, 1, 30, 1), HpDeClase.estimar("Knight", 70, 40).toInt(), emptyMap(),
        listOf(e(1, 1116, 0x22), e(2, 2314, 0x10)) + ropa, datos)
    private val cazador = Luchador.armar(68, Atributos(1, 50, 20, 10, 80, 20), HpDeClase.estimar("Hunter", 68, 20).toInt(), emptyMap(),
        listOf(e(1, 1705, 0x22), e(2, 2302, 0x10)) + ropa, datos)
    private fun blancaAl(umbral: Int) = Pociones.de(listOf(504), datos, umbral)
    private fun solo(mapa: String, umbral: Int) = MotorDeCaza.rendimiento(mapa, caballero, datos, null, emptySet(), blancaAl(umbral), corregir = false)!!
    private fun grupo(umbral: Int) = listOf(CazaEnGrupo.Miembro("K", caballero, tanque = true, pocion = blancaAl(umbral)), CazaEnGrupo.Miembro("H", cazador))

    @Test fun `la poción del bot lleva el % de su config`() {
        val p = Pociones.delBot(EditarConfig.pociones(JSONObject(), "pocoesHp", listOf(504, 501), 70), datos)
        assertEquals(504, p.id)
        assertEquals(70, p.umbral)
        // Sin config, la Roja al 50 % del juego; sin el % en la config, el 50 % (lo que lee la pantalla del bot).
        assertEquals(501, Pociones.delBot(null, datos).id)
        assertEquals(Aguante.UMBRAL, Pociones.delBot(null, datos).umbral)
        val sinUmbral = JSONObject().put("sobrevivencia", JSONObject().put("pocoesHp", JSONObject().put("itens", JSONArray(listOf(503)))))
        assertEquals(503, Pociones.delBot(sinUmbral, datos).id)
        assertEquals(50, Pociones.delBot(sinUmbral, datos).umbral)
        // Sin decir el %, como antes.
        assertEquals(Aguante.UMBRAL, Pociones.de(listOf(504), datos).umbral)
    }

    @Test fun `bebiendo antes llega a lo más bajo de la pelea con más vida`() {
        // 1.000 HP; te quitan 80 por segundo y un golpe llega a 600. Las pociones alcanzan: la vida se queda en el límite (menos lo que
        // entra entre trago y trago). Al 50 %, ~438 en lo más bajo y el golpe mata; al 70 %, ~638: arriesgado.
        val al50 = Aguante.pelea(1000.0, 80.0, 60.0, 600.0, 2.0, 88.0, umbral = 50)
        val al70 = Aguante.pelea(1000.0, 80.0, 60.0, 600.0, 2.0, 88.0, umbral = 70)
        assertEquals(Aguante.Nivel.CAE, al50.nivel)
        assertEquals(Aguante.Motivo.GOLPE, al50.motivo)
        assertEquals(Aguante.Nivel.JUSTO, al70.nivel)
        assertEquals(200.0, al70.vidaMinima - al50.vidaMinima, 0.01)
    }

    @Test fun `en el mapa el riesgo sigue el % del bot`() {
        // ama_dun03: un Gryphon pega hasta ~704 de un golpe. Al 50 % quedan ~12 HP en lo más bajo de la pelea (te puede matar); al 70 %,
        // más de 1.000 (arriesgado).
        val al50 = solo("ama_dun03", 50)
        val al70 = solo("ama_dun03", 70)
        assertEquals(Riesgo.MORTAL, al50.riesgo)
        assertEquals(Riesgo.ARRIESGADO, al70.riesgo)
        assertTrue(al70.notas.toString(), al70.notas.any { it.startsWith("Arriesgado: Gryphon pega hasta ~") })
        // Lo que gasta no cambia: las pociones reponen lo mismo, solo que antes.
        assertEquals(al50.pocionesHora, al70.pocionesHora, 1e-6)
        // Al 30 %, lo que no alcanzan a reponer las pociones: la nota dice el % del bot.
        assertTrue(solo("ama_dun03", 30).notas.toString(), solo("ama_dun03", 30).notas.any {
            it.startsWith("Te puede matar: contra Gryphon te quitan ~") && "Poción Blanca (un trago cada 0,8 s bajo el 30 % de vida) cura ~" in it
        })
        // c_tower1: al 30 % te puede matar (dos Rideword juntos), al 50 % arriesgado.
        assertEquals(Riesgo.MORTAL, solo("c_tower1", 30).riesgo)
        val t50 = solo("c_tower1", 50)
        assertEquals(Riesgo.ARRIESGADO, t50.riesgo)
        assertTrue(t50.notas.toString(), t50.notas.any { "Poción Blanca (un trago cada 0,8 s bajo el 50 % de vida) cura ~" in it })
    }

    @Test fun `beber antes nunca sube el riesgo`() {
        for (mapa in listOf("ama_dun03", "c_tower1", "c_tower2", "gl_cas02", "gl_church", "nyd_dun01", "tha_t10")) {
            val r = listOf(30, 50, 70).map { solo(mapa, it).riesgo.orden }
            assertTrue("$mapa: $r", r[0] >= r[1] && r[1] >= r[2])
        }
    }

    @Test fun `en grupo cuenta el % del bot del tanque`() {
        assertEquals(Riesgo.MORTAL, CazaEnGrupo.rendimiento("juperos_02", grupo(50), datos, null, true)!!.riesgo)
        assertEquals(Riesgo.ARRIESGADO, CazaEnGrupo.rendimiento("juperos_02", grupo(70), datos, null, true)!!.riesgo)
        // Con la config de su bot, como la arma la app.
        val tanque = Pociones.delBot(EditarConfig.pociones(JSONObject(), "pocoesHp", listOf(504), 70), datos)
        val g = listOf(CazaEnGrupo.Miembro("K", caballero, tanque = true, pocion = tanque), CazaEnGrupo.Miembro("H", cazador))
        assertEquals(Riesgo.ARRIESGADO, CazaEnGrupo.rendimiento("juperos_02", g, datos, null, true)!!.riesgo)
        // nif_fild02: el tanque que bebe al 30 % puede caer; al 50 %, arriesgado.
        assertEquals(Riesgo.MORTAL, CazaEnGrupo.rendimiento("nif_fild02", grupo(30), datos, null, true)!!.riesgo)
        assertEquals(Riesgo.ARRIESGADO, CazaEnGrupo.rendimiento("nif_fild02", grupo(50), datos, null, true)!!.riesgo)
    }

    // --- Con el autopiloto: lo sube donde hace falta ---

    @Test fun `el autopiloto sube el % solo hasta donde mejora la pelea`() {
        // Cae al 30 y al 40 %, queda justo del 50 en adelante: con el autopiloto, el 50.
        val niveles = mapOf(30 to Aguante.Nivel.CAE, 40 to Aguante.Nivel.CAE, 50 to Aguante.Nivel.JUSTO, 60 to Aguante.Nivel.JUSTO, 70 to Aguante.Nivel.JUSTO)
        assertEquals(50, Aguante.elegirUmbral(30, 70, { it: Aguante.Nivel -> it }) { niveles.getValue(it) }.first)
        // De 35 sube de 10 en 10 (40, 50).
        assertEquals(50, Aguante.elegirUmbral(35, 70, { it: Aguante.Nivel -> it }) { niveles[it] ?: niveles.getValue(it / 10 * 10) }.first)
        // Sin autopiloto, o si ya está igual que con lo más alto, se queda.
        assertEquals(30, Aguante.elegirUmbral(30, null, { it: Aguante.Nivel -> it }) { niveles.getValue(it) }.first)
        assertEquals(60, Aguante.elegirUmbral(60, 70, { it: Aguante.Nivel -> it }) { niveles.getValue(it) }.first)
        // Por encima de lo que pone el autopiloto, el suyo.
        assertEquals(80, Aguante.elegirUmbral(80, 70, { it: Aguante.Nivel -> it }) { Aguante.Nivel.AGUANTA }.first)
    }

    @Test fun `con el autopiloto el mapa se cuenta con el % que pondría ahí`() {
        val conAuto = Pociones.delBot(EditarConfig.pociones(JSONObject(), "pocoesHp", listOf(504), 30), datos, autopiloto = true)
        assertEquals(30, conAuto.umbral)
        assertEquals(Aguante.UMBRAL_MAX, conAuto.subeHasta)
        val r = MotorDeCaza.rendimiento("ama_dun03", caballero, datos, null, emptySet(), conAuto, corregir = false)!!
        assertEquals(Riesgo.ARRIESGADO, r.riesgo)
        assertTrue("${r.umbralPocion}", r.umbralPocion in 40..70)
        // El mismo % sin el autopiloto: el de la config.
        val sinAuto = MotorDeCaza.rendimiento("ama_dun03", caballero, datos, null, emptySet(), conAuto.copy(subeHasta = null), corregir = false)!!
        assertEquals(Riesgo.MORTAL, sinAuto.riesgo)
        assertEquals(30, sinAuto.umbralPocion)
        // Donde con el de la config ya aguanta igual, se queda en el suyo.
        assertEquals(30, MotorDeCaza.rendimiento("nyd_dun01", caballero, datos, null, emptySet(), conAuto, corregir = false)!!.umbralPocion)
        // c_tower1: al 30 % dos Rideword juntos te pueden matar; con el autopiloto, al 40 % ya no (y la nota es la de ese %).
        val t = MotorDeCaza.rendimiento("c_tower1", caballero, datos, null, emptySet(), conAuto, corregir = false)!!
        assertEquals(Riesgo.ARRIESGADO, t.riesgo)
        assertEquals(40, t.umbralPocion)
        assertTrue(t.notas.toString(), t.notas.any { it.startsWith("Arriesgado: Rideword pega hasta ~437 de un golpe") })
    }

    @Test fun `en grupo el tanque con el autopiloto`() {
        val tanque = blancaAl(50).copy(subeHasta = Aguante.UMBRAL_MAX)
        val g = listOf(CazaEnGrupo.Miembro("K", caballero, tanque = true, pocion = tanque), CazaEnGrupo.Miembro("H", cazador))
        val r = CazaEnGrupo.rendimiento("juperos_02", g, datos, null, true)!!
        assertEquals(Riesgo.ARRIESGADO, r.riesgo)
        assertTrue("${r.umbralTanque}", r.umbralTanque in 60..70)
        assertEquals(50, CazaEnGrupo.rendimiento("juperos_02", grupo(50), datos, null, true)!!.umbralTanque)
    }

    @Test fun `lo que pegan fuerte va con los miles separados`() {
        val n = solo("ama_dun03", 50).notas.first { it.startsWith("Pegan fuerte: ") }
        // Antes «Owl Baron (~1062813 HP por pelea)».
        assertTrue(n, Regex("""Owl Baron \(~\d{1,3}([.,  ]\d{3})+ HP por pelea\)""").containsMatchIn(n))
    }
}
