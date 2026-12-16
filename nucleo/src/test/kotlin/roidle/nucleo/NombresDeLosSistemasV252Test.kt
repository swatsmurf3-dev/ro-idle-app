package roidle.nucleo

import org.json.JSONArray
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.252: los sistemas del juego con el nombre que tienen en el juego en español (la Torre sin Fin, las Plazas y su Guardiana, el
 * almacén, la Cocina, la Asistencia, el Cofre de la Cumbre, el Pase de Batalla…), el medidor con sus «Derrotas» y «monstruos» en
 * lugar de «abates»; y lo que el servidor manda en portugués al recoger, con el catálogo del juego.
 */
class NombresDeLosSistemasV252Test {
    @Test fun `las plazas con su nombre del juego en español`() {
        val l = Praca.leer(JSONArray("""[{"id":"exp","nome":"Praça de EXP","nivelMinimo":1},{"id":"zeny","nome":"","nivelMinimo":10},
            {"id":"mvp","nome":"Praça de MVP"}]"""))!!
        assertEquals(listOf("Plaza de EXP", "Plaza de Zeny", "Plaza de MVP"), l.map { it.nombre })
        // Lo que el juego deja en portugués queda como llega.
        assertEquals("Praça Nova", Praca.leer(JSONArray("""[{"id":"exp","nome":"Praça Nova"}]"""))!!.single().nombre)
    }

    @Test fun `lo que se recoge sale como lo muestra el juego`() {
        // La Asistencia: los objetos del premio.
        val p = Recogidas.leerPresenca("""{"v":1,"podeRecolher":false,"diaDeHoje":11,"recolhido":{"dia":11,"destino":"mochila",
            "itens":[{"itemId":503,"quantidade":3,"nome":"Poção Laranja"},{"itemId":12208,"quantidade":1,"nome":"Manual de Combate"}]}}""")!!
        assertEquals("día 11: 3× Poción Naranja, 1× Manual de Combate", p.recogido)
        val r = Presencia()
        r.alEstado(p, 1_000_000)
        assertEquals("Asistencia: recogí el día 11: 3× Poción Naranja, 1× Manual de Combate.", r.ultimo)
        // El correo: los títulos de lo que quedó.
        val c = Recogidas.leerRetiro("""{"acao":"coletar-todos","coletadas":1,"mantidas":[{"titulo":"Cupom NATAL","motivo":"peso"}]}""")!!
        assertEquals("retiré lo de 1 carta; 1 quedó por el peso: Cupón NATAL.", c.texto())
        // Los eventos: el cofre del día y de la semana, y la misión con el texto del juego.
        val e = EventoDelJuego.leer("""{"v":1,"fase":"ativo","dias":[{"dia":3,"hoje":true,"diarias":[{"id":"d3","titulo":"Derrote 10 Lunatic",
            "progresso":10,"meta":10}],"bau":{"pronto":true}}],"semanal":{"semanas":[{"semana":2,"atual":true,"missoes":[],"bau":{"pronto":true}}]}}""")!!
        assertEquals(listOf("la misión «Derrota 10 Lunatic» del día 3", "el cofre del día 3", "el cofre de la semana 2"), e.paraRecoger.map { it.texto })
    }

    @Test fun `derrotas en el medidor y monstruos en lo demas`() {
        val tres = Jornada.Pendiente(List(3) { Jornada.Mision(mob = 1002, faltan = 40, expBase = 3_000, expClase = 0) })
        assertEquals("3 misiones de la Jornada (faltan 120 monstruos, +${"%,d".format(9_000)} EXP)", Jornada.texto(tres))
        val s = ProgresoDiario.Suma(segundos = 120.0, exp = 4_000.0, abates = 8, muertes = 0, pociones = 2)
        assertTrue("· 8 monstruos (240/h) ·" in ProgresoDiario.texto(s), ProgresoDiario.texto(s))
    }
}
