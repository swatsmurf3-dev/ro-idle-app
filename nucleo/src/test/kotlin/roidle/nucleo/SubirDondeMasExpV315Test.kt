package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * v1.315 (Angel: «¿caza siempre los de su nivel?»): el que sube por su cuenta (el apoyo atrasado y el que no entra al mapa del grupo)
 * caza en el mapa seguro que más EXP le da por hora. Antes tomaba el primero seguro de los mapas, que no van en ningún orden: podía
 * tocarle uno de monstruos 30 o 40 niveles por debajo del suyo, que casi no lo sube.
 */
class SubirDondeMasExpV315Test {
    private val d = DatosDelJuego.delRecurso()

    private fun rinde(mapa: String, exp: Double, riesgo: Riesgo = Riesgo.SEGURO) =
        Rendimiento(mapa, 100.0, 36.0, exp, exp / 2, 0.0, 0.0, 0.0, 0.0, riesgo, emptyList(), 1, notas = emptyList())

    @Test fun `entre los seguros el que mas EXP da por hora`() {
        val r = mapOf("bajo" to rinde("bajo", 1_000.0), "suyo" to rinde("suyo", 9_000.0), "medio" to rinde("medio", 4_000.0, Riesgo.POCIONES),
            "fuerte" to rinde("fuerte", 20_000.0, Riesgo.ARRIESGADO), "mortal" to rinde("mortal", 50_000.0, Riesgo.MORTAL))
        val todos = listOf("bajo", "medio", "suyo", "fuerte", "mortal")
        assertEquals("suyo", ApoyoAtrasado.dondeSubir(todos, curar = false, datos = d) { r[it] })
        // «Con pociones» también es seguro, como antes: si es el que más da, ese.
        val r2 = r + ("medio" to rinde("medio", 12_000.0, Riesgo.POCIONES))
        assertEquals("medio", ApoyoAtrasado.dondeSubir(todos, false, d) { r2[it] })
        // Sin cálculo no cuenta como seguro; sin ninguno seguro, null (quien llama va al que abre más bajo, con su aviso).
        assertEquals("suyo", ApoyoAtrasado.dondeSubir(listOf("sinDatos", "suyo"), false, d) { r[it] })
        assertEquals(null, ApoyoAtrasado.dondeSubir(listOf("fuerte", "mortal", "sinDatos"), false, d) { r[it] })
    }

    @Test fun `con Curar sigue yendo donde hay no muertos y sin Curar donde mas EXP da`() {
        val conNoMuertos = d.mapas.keys.sorted().first { ApoyoAtrasado.parteNoMuertos(it, d) >= 0.6 }
        val r = mapOf("prt_fild08" to rinde("prt_fild08", 9_000.0), conNoMuertos to rinde(conNoMuertos, 1_000.0))
        assertEquals(conNoMuertos, ApoyoAtrasado.dondeSubir(listOf("prt_fild08", conNoMuertos), curar = true, datos = d) { r[it] })
        assertEquals("prt_fild08", ApoyoAtrasado.dondeSubir(listOf(conNoMuertos, "prt_fild08"), curar = false, datos = d) { r[it] })
    }

    @Test fun `un caballero 60 que sube por su cuenta caza donde mas EXP le da`() {
        fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4, emptyList())
        val yo = Luchador.armar(60, Atributos(70, 30, 50, 1, 40, 1), HpDeClase.estimar("Knight", 60, 50).toInt(), emptyMap(),
            listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L), pieza(3, 2505, 0x04L)), d, "Knight")
        val abren = PlanificadorDeRuta.mapasPara(60, d, null).filter { AccesoDelGrupo.entran(it, 60, d, null) }
        val rinde = abren.associateWith { MotorDeCaza.rendimiento(it, yo, d, null, corregir = false) }
        val seguros = abren.filter { m -> rinde[m]?.riesgo?.let { it.orden <= Riesgo.POCIONES.orden } == true }
        val ahora = assertNotNull(ApoyoAtrasado.dondeSubir(abren, false, d) { rinde[it] })
        val antes = seguros.first()
        fun nivel(m: String) = d.mapas.getValue(m).spawn.mapNotNull { d.monstruos[it.first]?.takeIf { x -> !x.jefe }?.nivel }.average()
        println("Caballero 60, ${seguros.size} mapas seguros de ${abren.size}: antes ${d.mapas[antes]?.nombre} (monstruos Nv %.0f, %.0f EXP/h); ahora %s (Nv %.0f, %.0f EXP/h)"
            .format(nivel(antes), rinde.getValue(antes)!!.expHora, d.mapas[ahora]?.nombre, nivel(ahora), rinde.getValue(ahora)!!.expHora))
        assertEquals(seguros.maxOf { rinde.getValue(it)!!.expHora }, rinde.getValue(ahora)!!.expHora)
    }
}
