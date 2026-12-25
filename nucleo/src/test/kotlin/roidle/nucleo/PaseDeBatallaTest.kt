package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PaseDeBatallaTest {
    private val datos = DatosDelJuego.delRecurso()

    private fun objetivo(id: String, mob: Int?, alvo: Int, prog: Int, concluido: Boolean = false, paga: Boolean = true) = JSONObject()
        .put("id", id).put("texto", "Derrote $alvo").put("alvo", alvo).put("progresso", prog).put("concluido", concluido).put("paga", paga)
        .apply { if (mob != null) put("mobId", mob).put("cacar", JSONObject().put("pode", true)) }

    private fun temporada(rev: Int, diarias: List<JSONObject>, semanais: List<JSONObject> = emptyList()) = JSONObject().put("v", 3).put("rev", rev)
        .put("passe", JSONObject().put("nivel", 4).put("niveis", 50).put("xpNoNivel", 120).put("xpPorNivel", 1000)
            .put("diarias", JSONObject().put("objetivos", JSONArray(diarias)).put("concluidas", 1).put("queContam", 3).put("xpPorObjetivo", 100))
            .put("semanais", JSONObject().put("objetivos", JSONArray(semanais)).put("concluidas", 0).put("queContam", 2))
            .put("premios", JSONArray().put(JSONObject().put("nivel", 3).put("trilha", "free").put("situacao", "AVAILABLE"))))

    @Test fun leeLasMisionesDelPase() {
        val t = TemporadaDelServidor()
        assertEquals(TemporadaDelServidor.Resultado.ACTUALIZADO, t.recibir(temporada(7, listOf(objetivo("d1", 1002, 50, 10), objetivo("d2", null, 3, 0)), listOf(objetivo("s1", 1113, 200, 0))).toString()))
        val e = assertNotNull(t.pase())
        assertEquals(4, e.nivel); assertEquals(50, e.niveles); assertEquals(1, e.premiosListos)
        assertEquals(1 to 3, e.diarias); assertEquals(0 to 2, e.semanales)
        val d1 = e.misiones.first { it.id == "d1" }
        assertEquals(1002, d1.mobId); assertEquals(40, d1.faltan); assertTrue(d1.pendiente && d1.paga && !d1.semanal && d1.cazarPuede == true)
        assertNull(e.misiones.first { it.id == "d2" }.mobId)
        assertTrue(e.misiones.first { it.id == "s1" }.semanal)
        assertEquals(7, t.rev)
    }

    @Test fun aplicaLosCambiosParcialesComoElCliente() {
        val t = TemporadaDelServidor()
        t.recibir(temporada(7, listOf(objetivo("d1", 1002, 50, 10))).toString())
        // v4: lo que cambió desde la 7 (el progreso de la primera diaria).
        val parcial = JSONObject().put("v", 4).put("de", 7).put("rev", 8)
            .put("trocas", JSONArray().put(JSONArray().put(JSONArray().put("passe").put("diarias").put("objetivos").put(0).put("progresso")).put(31)))
        assertEquals(TemporadaDelServidor.Resultado.ACTUALIZADO, t.recibir(parcial.toString()))
        assertEquals(31, t.pase()!!.misiones.single().progreso)
        assertEquals(8, t.rev)
        // Sobre otra revisión: hay que pedirla entera.
        assertEquals(TemporadaDelServidor.Resultado.PEDIR_ENTERO, t.recibir(parcial.put("de", 5).put("rev", 9).toString()))
        assertEquals(31, t.pase()!!.misiones.single().progreso)
        assertEquals(TemporadaDelServidor.Resultado.PEDIR_ENTERO, TemporadaDelServidor().recibir(parcial.toString()))
    }

    private fun estado(vararg m: MisionDelPase) = EstadoDelPase(1, 50, 0, 1000, m.toList(), 0, null, null)
    private fun mision(id: String, mob: Int?, alvo: Int, prog: Int, semanal: Boolean = false, paga: Boolean = true, concluida: Boolean = false) =
        MisionDelPase(id, "x", mob, alvo, prog, concluida, paga, semanal, true, "")

    /** Lo que elige si en su mapa se matan [porHora] de cada monstruo por hora (100 si no dice). */
    private fun elige(quienes: Map<String, EstadoDelPase?>, actual: Int? = null, fuera: Set<Int> = emptySet(), porHora: Map<Int, Double> = emptyMap()) =
        PilotoDelPase.elegir(quienes, actual, fuera, datos) { PilotoDelPase.Mapa("prt_fild08", porHora[it] ?: 100.0, emptyList(), Riesgo.SEGURO) }.elegido?.first

    @Test fun eligeLoQueAntesTerminaMisionesYSigueConEl() {
        val jefe = datos.monstruos.values.first { it.jefe }.id
        val grupo = mapOf(
            "Rendingo" to estado(mision("a", 1002, 30, 0), mision("b", 1113, 30, 29), mision("c", jefe, 1, 0), mision("d", 1063, 10, 10, concluida = true)),
            "Acolito" to estado(mision("e", 1113, 40, 0), mision("f", 1049, 20, 0, paga = false)),
            "Otro" to null,
        )
        // Con 40 de 1113 terminan los dos; con 30 de 1002, uno solo. El jefe, lo terminado y lo que no suma XP no cuentan.
        val o = assertNotNull(elige(grupo))
        assertEquals(1113, o.mobId); assertEquals(setOf("Rendingo", "Acolito"), o.pendientes.map { it.quien }.toSet()); assertEquals(41, o.faltan)
        // Si el 1002 se mata el doble de rápido, él primero: 30/200 de hora contra 40/100 para dos.
        assertEquals(1002, elige(grupo, porHora = mapOf(1002 to 200.0))!!.mobId)
        // Misión por misión: si ya va por 1002, sigue con él mientras alguien lo necesite.
        assertEquals(1002, elige(grupo, actual = 1002)!!.mobId)
        // Descartado: el siguiente.
        assertEquals(1002, elige(grupo, fuera = setOf(1113))!!.mobId)
        assertNull(elige(grupo, fuera = setOf(1113, 1002)))
        // Primero las diarias (se reinician antes que las semanales) y, de ellas, la que menos falta.
        val solo = mapOf("A" to estado(mision("x", 1063, 3, 0, semanal = true), mision("y", 1008, 100, 0), mision("z", 1010, 5, 0)))
        assertEquals(1010, elige(solo)!!.mobId)
    }

    @Test fun elMapaEsElQueMasLoMataSinRiesgoYAbiertoParaTodos() {
        val mob = 1002 // Poring: aparece en muchos campos
        val visto = HashMap<String, Set<Int>>()
        val m = assertNotNull(PilotoDelPase.mapaPara(mob, 10, datos, null) { mapa, ignorar ->
            visto[mapa] = ignorar
            // Más rápido donde más Porings hay, pero «ra_fild12»… no aparece; y uno peligroso.
            val n = datos.mapas[mapa]!!.spawn.first { it.first == mob }.second.toDouble()
            if (mapa == "prt_fild08") 999.0 to Riesgo.MORTAL else n to Riesgo.SEGURO
        })
        assertTrue(m.mapa != "prt_fild08", "el peligroso no")
        assertTrue(visto.keys.all { (datos.mapas[it]?.abre ?: 1) <= 10 }, "solo los que abre el de menor nivel")
        assertTrue(mob !in m.ignorar && m.ignorar.isNotEmpty() && m.ignorar.toSet() == visto[m.mapa])
        val mejor = visto.keys.filter { it != "prt_fild08" }.maxByOrNull { k -> datos.mapas[k]!!.spawn.first { it.first == mob }.second }
        assertEquals(datos.mapas[mejor]!!.spawn.first { it.first == mob }.second, datos.mapas[m.mapa]!!.spawn.first { it.first == mob }.second)
        // Ninguno seguro: no hay mapa.
        assertNull(PilotoDelPase.mapaPara(mob, 10, datos, null) { _, _ -> 50.0 to Riesgo.ARRIESGADO })
    }

    @Test fun laSesionPideElPaseYAvisaCuandoCambia() {
        val red = RedFalsa(); val ev = ArrayList<Evento>()
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), 1_000_000); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Spacing", 25, 1, "prontera")), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "prontera.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        fun pedidos() = red.enviados.map { it.second }.filter { Lector(it).u16() == 4026 }.map { JSONObject(String(it, 4, it.size - 4)) }

        s.tic(1_006_000)
        assertEquals(0, pedidos().size)
        s.quierePase = true
        s.tic(1_007_000)
        assertEquals("pedir", pedidos().single().getString("acao"))
        assertTrue(!pedidos().single().has("base"))
        llega(ServidorFalso.variable(4027, temporada(3, listOf(objetivo("d1", 1002, 50, 10))).toString().toByteArray()))
        assertEquals(10, ev.filterIsInstance<Evento.Pase>().last().estado.misiones.single().progreso)
        // El minuto siguiente pide lo que cambió desde la revisión 3 (el servidor sigue mandando cosas entre medio).
        s.tic(1_040_000); llega(ServidorFalso.variable(4027, """{"v":0}""".toByteArray()))
        s.tic(1_068_000)
        assertEquals(3, pedidos().last().getInt("base"))
        llega(ServidorFalso.variable(4027, JSONObject().put("v", 4).put("de", 3).put("rev", 4)
            .put("trocas", JSONArray().put(JSONArray().put(JSONArray().put("passe").put("diarias").put("objetivos").put(0).put("progresso")).put(12))).toString().toByteArray()))
        assertEquals(12, ev.filterIsInstance<Evento.Pase>().last().estado.misiones.single().progreso)
        // Un cambio que no encaja: la pide entera.
        llega(ServidorFalso.variable(4027, """{"v":4,"de":1,"rev":9,"trocas":[]}""".toByteArray()))
        assertTrue(!pedidos().last().has("base"))
    }
}
