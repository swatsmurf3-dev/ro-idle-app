package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * v1.293 (Angel: «Sí, haz … la Torre»): las dos reglas viejas de la Torre sin Fin. Con los pisos de 20 min (1.2.0) la app sale de un piso
 * trabado tras dos intentos enteros (45 min; antes 30), y lee `regras.limite` como el cliente para saber si las entradas gratis van por
 * día o por semana (1.1.18: 2 gratis por semana; la app sube una vez y la segunda queda para ti).
 */
class TorreV293Test {
    private class Manos : ManosDelMandado {
        override var ahora = 1_797_692_400_000L // 19-dic-2026, 12:00 de Brasilia
        override var mapaActual = "1@tower"
        override val posicion: Pair<Int, Int>? = null
        override val zeny = 0L
        val bolsa = Mochila()
        val pedidos = ArrayList<JSONObject>()
        val lineas = ArrayList<String>()
        override fun entidades(): Collection<Entidad> = emptyList()
        override fun mochila() = bolsa
        override fun enviar(b: ByteArray) { if (Lector(b).u16() == Torre.CZ) pedidos += JSONObject(String(b, 4, b.size - 4, Charsets.UTF_8)) }
        override fun viajar(mapa: String) { mapaActual = mapa }
        override fun apagarBot() {}
        override fun volverACazar(mapa: String, config: JSONObject?) {}
        override fun linea(t: String) { lineas += t }
        fun salidas() = pedidos.count { it.getString("acao") == "sair" }
    }

    private fun corrida(fase: String, piso: Int) = Torre.leer("""{"v":1,"tipo":"corrida","fase":"$fase","andar":$piso,"nivelDeAmeaca":0,"vivos":4,"total":4,""" +
        """"restanteDoAndarMs":1200000,"membros":[]}""")!!

    private fun ventana(regras: JSONObject?) = JSONObject().put("v", 1).put("tipo", "janela").put("modo", "todos")
        .put("membros", JSONArray(listOf("Lider" to 7, "Cura" to 8, "Alqui" to 18, "Sombra" to 12).mapIndexed { i, (n, c) ->
            JSONObject().put("personagemId", 101 + i).put("nome", n).put("classeId", c).put("nivel", 60).put("lider", i == 0)
                .put("gratisDisponivel", true).put("motivos", JSONArray())
        }))
        .put("motivosDoGrupo", JSONArray()).put("corridaEmAndamento", false)
        .apply { regras?.let { put("regras", it) } }.toString()

    private fun diaria(regras: JSONObject?) = (Torre.leer(ventana(regras)) as Torre.Janela).diaria

    @Before fun antes() { SubidaDeTorre.olvidar() }
    @After fun despues() { SubidaDeTorre.olvidar() }

    @Test fun losPisosDuranVeinteMinutos() {
        assertEquals(20 * 60_000L, Torre.PISO_MS)
        assertEquals(45 * 60_000L, Torre.PISO_TRABADO_MS)
    }

    @Test fun leeElLimiteComoElCliente() {
        // 1.1.18: por semana, aunque traiga los campos del día (`definirOPeriodoDaTorre` del cliente decide solo con `limite`).
        assertEquals(false, diaria(JSONObject().put("gratisPorDia", 2).put("ticketsPorDia", 2).put("zenyPorDia", 1).put("limite", "semana")))
        assertEquals(false, diaria(JSONObject().put("limite", "semana")))
        // Otro `limite`, por día, aunque traiga los de la semana.
        assertEquals(true, diaria(JSONObject().put("gratisPorSemana", 1).put("limite", "dia")))
        // Sin `limite`, como antes: la 1.1.16 (por día) y las de antes (por semana); sin nada, no se sabe.
        assertEquals(true, diaria(JSONObject().put("gratisPorDia", 1)))
        assertEquals(false, diaria(JSONObject().put("gratisPorSemana", 1)))
        assertNull(diaria(JSONObject().put("nivelMinimo", 50)))
        assertNull(diaria(null))
    }

    @Test fun salePasadosDosIntentosEnterosEnElMismoPiso() {
        val m = Manos()
        val t = MandadoDeTorre(false, "Cura", 102, null, "prt_fild08", yaAdentro = true)
        t.tic(m, true)
        assertTrue(t.adentro)
        t.recibir(m, corrida("andar", 7))
        val desde = m.ahora
        // Se acaba el primer intento y el piso empieza de nuevo: el reloj del piso sigue (es el mismo piso).
        m.ahora = desde + 21 * 60_000L; t.recibir(m, corrida("recomecando", 7)); t.tic(m, true)
        m.ahora = desde + 31 * 60_000L; t.tic(m, true)
        assertEquals("a los 31 min sigue (hasta la v1.292 salía a los 30)", 0, m.salidas())
        m.ahora = desde + 45 * 60_000L; t.tic(m, true)
        assertEquals(0, m.salidas())
        m.ahora = desde + 45 * 60_000L + 1_000L; t.tic(m, true)
        assertEquals(1, m.salidas())
        assertEquals("Torre: llevo 45 min sin pasar el piso 7 (dos intentos de 20 min); salgo de la Torre.", m.lineas.last())
    }

    @Test fun otroPisoEmpiezaElRelojDeNuevo() {
        val m = Manos()
        val t = MandadoDeTorre(false, "Cura", 102, null, "prt_fild08", yaAdentro = true)
        t.tic(m, true)
        val desde = m.ahora
        t.recibir(m, corrida("andar", 4))
        m.ahora = desde + 40 * 60_000L; t.recibir(m, corrida("andar", 5)); t.tic(m, true)
        m.ahora = desde + 80 * 60_000L; t.tic(m, true)
        assertEquals("40 min en el piso 5: sigue", 0, m.salidas())
        assertEquals(5, t.pisoMaximo)
    }

    @Test fun sinLosPisosUnPisoEnteroSinCazarNada() {
        val m = Manos()
        val t = MandadoDeTorre(false, "Cura", 102, null, "prt_fild08", yaAdentro = true)
        t.tic(m, true)
        val desde = m.ahora
        m.ahora = desde + 15 * 60_000L; t.alAbate(m.ahora); t.tic(m, true)
        m.ahora = desde + 34 * 60_000L; t.tic(m, true)
        assertEquals("19 min sin abates: sigue (hasta la v1.292 salía a los 10)", 0, m.salidas())
        m.ahora = desde + 35 * 60_000L + 1_000L; t.tic(m, true)
        assertEquals(1, m.salidas())
        assertEquals("Torre: llevo 20 min sin cazar nada adentro; salgo de la Torre.", m.lineas.last())
    }

    @Test fun porSemanaYaHechaElLiderNoLaInicia() {
        val m = Manos().apply { mapaActual = "prt_fild08" }
        val plan = SubidaDeTorre.planear("Lider", listOf("Lider", "Cura", "Alqui", "Sombra"), m.ahora)
        val t = MandadoDeTorre(true, "Lider", 101, plan, "prt_fild08")
        t.tic(m, true)
        t.tic(m, false)
        t.mapaCambiado(m, "alberta")
        assertEquals(listOf("abrir"), m.pedidos.map { it.getString("acao") })
        // La ventana de Alberta dice «por semana» (la sesión lo anota antes de pasársela) y esta semana ya subieron: la app se había
        // reiniciado y contaba por día hasta verla.
        SubidaDeTorre.diaria = false
        SubidaDeTorre.periodoHecho = Torre.semana(m.ahora)
        t.recibir(m, Torre.leer(ventana(JSONObject().put("gratisPorDia", 2).put("limite", "semana")))!!)
        assertTrue(t.terminado)
        assertEquals(MandadoDeTorre.Resultado.SIN_ENTRADA, t.resultado)
        assertFalse(m.pedidos.any { it.getString("acao") == "iniciar" })
        assertEquals("Torre: la subida de esta semana ya está hecha; la segunda gratis queda para ti. Vuelvo a cazar a prt_fild08.", m.lineas.last())
        assertEquals("la subida de esta semana ya está hecha; la segunda gratis queda para ti", plan.cancelado)
    }
}
