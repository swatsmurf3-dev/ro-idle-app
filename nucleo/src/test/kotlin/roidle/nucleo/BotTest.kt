package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BotTest {
    // Respuesta real del servidor a «pedir» (21-nov-2026), recortada.
    private val respuesta = """{"v":1,"tipo":"resposta","requestId":1,"personagemId":176603,"mapa":"prontera","ok":true,"erro":null,"problemas":[],"revisao":0,
      "config":{"v":1,"cacar":true,"especiesVetadas":[],"modoDeAtaque":"skills-e-basico","raioDePercepcao":15,"skills":{"geral":[],"porSkill":{},"porMonstro":{}},
      "sobrevivencia":{"pocoesHp":{"itens":[],"abaixoDe":50,"auto":true},"pocoesSp":{"itens":[],"abaixoDe":50,"auto":true},"descanso":{"sentarHpAbaixoDe":0,"sentarSpAbaixoDe":0,"levantarEm":100}},
      "coleta":{"ligada":true,"raio":20,"ignorar":[]},"armazem":{"ligado":false}},
      "ligado":false,"situacao":"desligado","status":{"codigo":"controle-manual","alvo":null},"statusRevision":1,
      "skills":[{"skillId":1,"chave":"NV_BASIC","nome":"Habilidades Básicas","aprendido":3,"aceita":false}],
      "pocoes":[{"itemId":9000120,"nome":"Poção Vermelha da Conta","hp":true,"sp":false,"quantidade":400},{"itemId":9000111,"nome":"Poção Azul da Conta","hp":false,"sp":true,"quantidade":400}],
      "monstros":[],"contexto":{"mapa":"prontera","rotuloDoMapa":"Prontera","ehCidade":true},
      "diagnostico":{"status":{"codigo":"controle-manual","alvo":null},"sessao":{"desdeMs":null,"abates":7}}}"""

    // Aviso real de estado mientras caza.
    private val status = """{"v":1,"tipo":"status","requestId":null,"personagemId":176603,"mapa":"prt_fild08","ok":true,"erro":null,"problemas":[],"revisao":0,
      "ligado":true,"situacao":"ativo","status":{"codigo":"atacando","alvo":{"nome":"Lunático","especie":1063}},"statusRevision":99,
      "contexto":{"mapa":"prt_fild08","rotuloDoMapa":"Campo de Prontera","ehCidade":false},"diagnostico":null}"""

    @Test
    fun `lee la respuesta completa del bot`() {
        val e = assertNotNull(EstadoBot.leer(respuesta))
        assertEquals("resposta", e.tipo)
        assertEquals(1, e.requestId)
        assertEquals(false, e.ligado)
        assertEquals(0, e.revision)
        assertEquals(true, e.esCiudad)
        assertEquals("Prontera", e.mapaNombre)
        assertEquals(7, e.abatesSesion)
        assertEquals(listOf("Poção Vermelha da Conta", "Poção Azul da Conta"), e.pociones!!.map { it.nombre })
        assertEquals(false, e.skills!!.single().sirveParaAtacar)
        assertEquals("Bot apagado", e.frase())
        assertNotNull(e.config)
    }

    @Test
    fun `lee el aviso de estado mientras caza`() {
        val e = assertNotNull(EstadoBot.leer(status))
        assertEquals("status", e.tipo)
        assertNull(e.requestId)
        assertEquals("Atacando Lunático", e.frase())
        assertNull(e.config)
        assertEquals("Campo de Prontera", e.mapaNombre)
    }

    @Test
    fun `editar la config no toca la original y deja lo demás igual`() {
        val original = EstadoBot.leer(respuesta)!!.config!!
        var c = EditarConfig.modoDeAtaque(original, "apenas-skills")
        c = EditarConfig.pociones(c, "pocoesHp", listOf(9000120), 35)
        c = EditarConfig.recoger(c, false, 12)
        c = EditarConfig.skills(c, listOf(5, 7, 5, 9, 10, 11, 12))
        c = EditarConfig.evitar(c, listOf(1063, 1063, 1002))
        assertEquals("skills-e-basico", EditarConfig.modo(original))
        assertEquals("apenas-skills", EditarConfig.modo(c))
        assertEquals(listOf(9000120) to 35, EditarConfig.pocionesDe(c, "pocoesHp"))
        assertEquals(true, c.getJSONObject("sobrevivencia").getJSONObject("pocoesHp").getBoolean("auto"))
        assertEquals(false to 12, EditarConfig.recogerDe(c))
        assertEquals(listOf(5, 7, 9, 10, 11), EditarConfig.skillsDe(c))
        assertEquals("aprendido", c.getJSONObject("skills").getJSONArray("geral").getJSONObject(0).getString("nivel"))
        assertEquals(listOf(1063, 1002), EditarConfig.evitadosDe(c))
        assertEquals(15, c.getInt("raioDePercepcao"))
    }

    @Test
    fun `la orden al bot lleva v, requestId, verbo y lo extra`() {
        val b = Armar.czBot("aplicar", 4, JSONObject().put("baseRevision", 3).put("config", JSONObject().put("cacar", true)))
        val r = Lector(b)
        assertEquals(Id.CZ_RAGIDLE_BOT_ACAO, r.u16())
        assertEquals(b.size, r.u16())
        val j = JSONObject(r.resto())
        assertEquals(1, j.getInt("v")); assertEquals(4, j.getInt("requestId")); assertEquals("aplicar", j.getString("verbo"))
        assertEquals(3, j.getInt("baseRevision")); assertTrue(j.getJSONObject("config").getBoolean("cacar"))
    }

    @Test
    fun `viajar manda el mapa con su canal en 18 bytes`() {
        val b = Armar.czViajar("prt_fild08@c2")
        assertEquals(18, b.size)
        val r = Lector(b)
        assertEquals(4082, r.u16())
        assertEquals("prt_fild08@c2", r.cadena(16))
    }
}

class CatalogoTest {
    private fun parte(n: Int, de: Int, mapas: String, extra: String = "") =
        """{"v":3,"fixo":"535b16749cdb","parte":$n,"partes":$de,$extra"mapas":[$mapas]}"""

    private val cabecera = """"taxaDeExpPorDiferenca":{"de":-31,"taxas":[10,35,35,35,35,35,60,60,60,60,60,85,85,85,85,85,90,90,90,90,90,95,95,95,95,95,100,100,100,100,100,100,100,100,102,105,107,110,112,115,117,120,100,100,100,100,100,40]},"nivel":6,"mapaAtual":"prt_fild08@c2","jogadoresPorMapa":{"prt_fild08":704,"prt_fild01":53,"pay_fild03":134},"""

    private val campo = """{"mapa":"prt_fild08","rotulo":"Campo de Prontera","regiao":"Prontera","nivelMinimo":1,"nivelMedio":1.9,"nivelMaximo":3,"nivelQueAbre":1,"monstros":[{"mobId":1002,"nome":"Poring","drops":[909,4001]},{"mobId":1063,"nome":"Lunático","drops":[705,4006]}],"mvp":null,"expMedia":[3.3,1.9]}"""
    private val campo01 = """{"mapa":"prt_fild01","rotulo":"Campo de Prontera 01","regiao":"Prontera","nivelMinimo":1,"nivelMedio":4.5,"nivelMaximo":6,"nivelQueAbre":4,"monstros":[{"mobId":1063,"nome":"Lunático","drops":[705]}],"mvp":null,"expMedia":[6,3]}"""
    private val payon = """{"mapa":"pay_fild03","rotulo":"Floresta de Payon 03","regiao":"Payon","nivelMinimo":1,"nivelMedio":2.5,"nivelMaximo":4,"nivelQueAbre":3,"monstros":[{"mobId":1063,"nome":"Lunático","drops":[705]}],"mvp":null,"expMedia":[3.8,2.8]}"""
    private val lejano = """{"mapa":"gef_fild10","rotulo":"Vila dos Orcs","regiao":"Geffen","nivelMinimo":20,"nivelMedio":25,"nivelMaximo":30,"nivelQueAbre":25,"monstros":[{"mobId":1023,"nome":"Orc","drops":[]}],"mvp":null,"expMedia":[200,100]}"""

    @Test
    fun `junta las partes y arma el catálogo al llegar la última`() {
        val a = ArmadorDeCatalogo()
        assertNull(a.agregar(parte(1, 3, campo, cabecera)))
        assertNull(a.agregar(parte(2, 3, campo01)))
        val c = assertNotNull(a.agregar(parte(3, 3, "$payon,$lejano")))
        assertEquals(listOf("prt_fild08", "prt_fild01", "pay_fild03", "gef_fild10"), c.mapas.map { it.id })
        assertEquals(704, c.jugadores["prt_fild08"])
        assertEquals(6, c.nivel)
        assertEquals(listOf(1002, 1063), c.mapa("prt_fild08")!!.monstruos.map { it.id })
        assertEquals(3.3, c.mapa("prt_fild08")!!.expBase)
    }

    @Test
    fun `la tabla de EXP por diferencia de nivel es la del servidor`() {
        val c = ArmadorDeCatalogo.armar(listOf(JSONObject(parte(1, 1, campo, cabecera))))
        assertEquals(10, c.tasaExp(-31)) // monstruo 31 niveles por debajo
        assertEquals(10, c.tasaExp(-80))
        assertEquals(100, c.tasaExp(0))
        assertEquals(120, c.tasaExp(10))
        assertEquals(40, c.tasaExp(16))
        assertEquals(40, c.tasaExp(40))
    }

    @Test
    fun `un catálogo nuevo (otra fixo) reemplaza las partes viejas`() {
        val a = ArmadorDeCatalogo()
        assertNull(a.agregar(parte(1, 2, campo, cabecera)))
        assertNull(a.agregar(parte(1, 2, campo01, cabecera).replace("535b16749cdb", "otro")))
        val c = assertNotNull(a.agregar(parte(2, 2, payon).replace("535b16749cdb", "otro")))
        assertEquals(listOf("prt_fild01", "pay_fild03"), c.mapas.map { it.id })
    }

    private val datos = DatosDelJuego.delRecurso()
    private val catalogo = ArmadorDeCatalogo.armar(listOf(JSONObject(parte(1, 1, "$campo,$campo01,$payon,$lejano", cabecera))))

    @Test
    fun `los datos del juego traen mapas y dónde cae cada objeto`() {
        assertEquals(86, datos.mapas["prt_fild08"]!!.hpPromedio)
        val trebol = datos.objetos.first { it.id == 705 }
        assertEquals("Trébol", trebol.nombre)
        assertEquals("prt_fild01", trebol.dondeCae.first().mapa)
        assertEquals("Trébol", datos.buscar("trevo").first().nombre) // también en portugués
        assertEquals("Trébol", datos.buscar("trebol").first().nombre) // sin acento
    }

    @Test
    fun `con el grupo conectado ordena por lo que rinde el grupo junto`() {
        val yo = Luchador.armar(10, Atributos(20, 5, 5, 1, 10, 1), 200, emptyMap(), listOf(EnMochila(1, 1301, 5, 1, 2, 0)), datos)
        val otro = Luchador.armar(10, Atributos(18, 10, 5, 1, 12, 1), 180, emptyMap(), listOf(EnMochila(1, 1301, 5, 1, 2, 0)), datos)
        val solo = Recomendador.sugerir(Recomendador.Meta.EXP, 10, catalogo, datos, yo = yo)
        val grupo = Recomendador.sugerir(Recomendador.Meta.EXP, 10, catalogo, datos, yo = yo,
            grupo = listOf(CazaEnGrupo.Miembro("Yo", yo, true), CazaEnGrupo.Miembro("Otro", otro)))
        assertTrue(grupo.isNotEmpty() && grupo.all { it.grupo != null })
        assertTrue(grupo.first().valor.startsWith("Grupo de 2"))
        assertTrue(grupo.first().grupo!!.expHora.keys == setOf("Yo", "Otro"))
        assertTrue(solo.all { it.grupo == null })
    }

    @Test
    fun `solo sugiere mapas que tu nivel ya abre`() {
        val s = Recomendador.sugerir(Recomendador.Meta.EXP, 3, catalogo, datos)
        assertTrue(s.none { it.mapa == "prt_fild01" || it.mapa == "gef_fild10" })
        assertTrue(s.any { it.mapa == "prt_fild08" })
    }

    @Test
    fun `para un objeto ordena por veces que cae por cada 100`() {
        val s = Recomendador.sugerir(Recomendador.Meta.OBJETO, 10, catalogo, datos, objetoId = 705)
        assertEquals("prt_fild01", s.first().mapa) // 31,8 por 100, el mejor y abierto en Nv 4
        assertTrue(s.first().valor.contains("por cada 100"))
    }

    @Test
    fun `las cartas se ordenan con su tasa estimada`() {
        val s = Recomendador.sugerir(Recomendador.Meta.OBJETO, 10, catalogo, datos, objetoId = 4006)
        assertTrue(s.isNotEmpty())
        assertTrue(s.first().valor.contains("tasa estimada"), s.first().valor)
    }

    @Test
    fun `la dificultad compara el nivel medio de los monstruos con el tuyo`() {
        assertEquals("parejo", Recomendador.dificultad(9.0, 8))
        assertEquals("exigente", Recomendador.dificultad(13.0, 8))
        assertEquals("difícil", Recomendador.dificultad(20.0, 8))
        assertEquals("muy fácil", Recomendador.dificultad(2.0, 20))
    }

    @Test
    fun `separa los monstruos que sueltan el objeto de los que no`() {
        val (atacar, ignorar) = Recomendador.quienLoSuelta(catalogo, "prt_fild08", 705)
        assertEquals(listOf("Lunático"), atacar.map { it.nombre })
        assertEquals(listOf("Poring"), ignorar.map { it.nombre })
        assertEquals(emptyList<MonstruoDelMapa>() to emptyList(), Recomendador.quienLoSuelta(catalogo, "no-existe", 705))
    }
}
