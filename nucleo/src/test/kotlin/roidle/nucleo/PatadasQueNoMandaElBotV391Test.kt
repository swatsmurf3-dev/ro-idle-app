package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Las patadas que el Bot no manda (v1.391; Angel, 27-dic, con las capturas de Belraric: «Solo básico», las posturas «Sin uso» y 479 Pociones Azules sin
 * tomar, ya con la v1.388 en los dos teléfonos). La lista de habilidades del Bot trae las posturas y no las patadas, y la app las buscaba ahí: con la lista
 * de verdad no encendía nada de lo suyo. Las trae el árbol de habilidades que el servidor manda al entrar.
 */
class PatadasQueNoMandaElBotV391Test {
    private val d = DatosDelJuego.delRecurso()
    /** Las once de su ficha. */
    private val laDelBot = """[{"skillId":142,"chave":"NV_FIRSTAID","nome":"Primeiros Socorros","aprendido":1,"aceita":false,"suporte":"cura"},
        {"skillId":1,"chave":"NV_BASIC","nome":"Habilidade Básica","aprendido":9,"aceita":false},{"skillId":422,"chave":"TK_HPTIME","nome":"Descanso Tranquilo","aprendido":2,"aceita":false},
        {"skillId":424,"chave":"TK_POWER","nome":"Kihop","aprendido":5,"aceita":false},{"skillId":435,"chave":"SG_SUN_ANGER","nome":"Ira Solar","aprendido":3,"aceita":false},
        {"skillId":411,"chave":"TK_RUN","nome":"Corrida","aprendido":10,"aceita":false},{"skillId":412,"chave":"TK_READYSTORM","nome":"Postura do Tornado","aprendido":1,"aceita":false},
        {"skillId":414,"chave":"TK_READYDOWN","nome":"Postura da Patada Voadora","aprendido":1,"aceita":false},{"skillId":416,"chave":"TK_READYTURN","nome":"Postura da Rasteira","aprendido":1,"aceita":false},
        {"skillId":418,"chave":"TK_READYCOUNTER","nome":"Postura do Contrachute","aprendido":1,"aceita":false},{"skillId":434,"chave":"SG_HATE","nome":"Oposição","aprendido":3,"aceita":false}]"""
    private val arbol = mapOf(142 to 1, 1 to 9, 422 to 2, 424 to 5, 435 to 3, 411 to 10, 412 to 1, 413 to 7, 414 to 1, 415 to 7, 416 to 1, 417 to 6, 418 to 1, 419 to 7, 434 to 3)
    private fun estado(status: String = "", config: String = "") = """{"v":1,"tipo":"estado","ok":true,"revisao":3,"ligado":true$status$config,"skills":$laDelBot}"""
    private fun List<SkillDelBot>.niveles() = associate { it.id to it.nivel }

    @Test fun `con la lista del Bot sola ya le salen las cuatro`() {
        val suyas = EstadoBot.leer(estado())!!.skills!!
        assertEquals(11, suyas.size); assertTrue(suyas.none { it.id in PatadasDeTaekwon.PATADAS })
        // Antes, ninguna: por eso seguía en «Solo ataque básico». La postura pide la patada en 1 para aprenderse: al menos eso tiene.
        assertEquals(listOf(413, 415, 417, 419), PatadasDeTaekwon.leSalen("Star_Gladiator", suyas.niveles()).map { it.patada })
        val taekwon = PatadasDeTaekwon.de(suyas.niveles(), PatadasDeTaekwon.POSTURAS, "Star_Gladiator", d)!!
        assertEquals(listOf(1, 1, 1, 1), taekwon.patadas.map { it.second.nivel })
        // Sin la postura no sale, aunque sepa la patada; y al Vinculador de Almas, nunca.
        assertEquals(emptyList(), PatadasDeTaekwon.leSalen("Star_Gladiator", mapOf(413 to 7)))
        assertEquals(emptyList(), PatadasDeTaekwon.leSalen("Soul_Linker", arbol))
    }

    @Test fun `las pone el arbol, con su nivel`() {
        val e = EstadoBot.leer(estado())!!
        val con = e.conPatadas(arbol).skills!!
        assertEquals(15, con.size)
        assertEquals(mapOf(413 to 7, 415 to 7, 417 to 6, 419 to 7), con.niveles().filterKeys { it in PatadasDeTaekwon.PATADAS })
        // No son ataques de la lista del Bot: no se ofrecen para la rotación.
        assertTrue(con.none { it.sirveParaAtacar })
        assertEquals(listOf("Patada Torbellino", "Patada de Talón", "Patada Remolino", "Contrapatada"), con.takeLast(4).map { it.nombre })
        assertEquals(listOf(7, 7, 6, 7), PatadasDeTaekwon.de(con.niveles(), PatadasDeTaekwon.POSTURAS, "Star_Gladiator", d)!!.patadas.map { it.second.nivel })
        // Si un día las manda, valen las suyas; las que manda en 0 las pone el árbol, sin repetirlas.
        assertSame(con, PatadasDeTaekwon.conPatadas(con, mapOf(413 to 3)))
        val en0 = PatadasDeTaekwon.conPatadas(con.map { if (it.id == 413) it.copy(nivel = 0) else it }, arbol)
        assertEquals(15, en0.size); assertEquals(7, en0.single { it.id == 413 }.nivel)
        // Sin el árbol, o de otra clase, la lista queda como llegó.
        assertSame(e, e.conPatadas(emptyMap())); assertSame(e, e.conPatadas(mapOf(46 to 10)))
    }

    private class RedDeMentira : Red {
        var ultima = 0
        override fun abrir(url: String): Int = ++ultima
        override fun enviar(conexion: Int, datos: ByteArray) {}
        override fun cerrar(conexion: Int) {}
    }

    @Test fun `la sesion las agrega con lo que manda el servidor`() {
        val red = RedDeMentira(); val eventos = ArrayList<Evento>()
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
        fun llega(vararg p: ByteArray) = s.alRecibir(red.ultima, p.fold(ByteArray(0)) { a, b -> a + b })
        s.iniciar(Cuenta("u", "c", ""), ConfigServidor(), 1_000_000L); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2_000_001L, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2_000_001L).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Patadas", 90, 4047, "gl_church")), ServidorFalso.estadoDelPin(0, 2_000_001L))
        llega(ServidorFalso.mapaAsignado(150001, "gl_church", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, s.paso)
        llega(ServidorFalso.variable(Id.ZC_SKILLINFO_LIST, Escritor(37 * arbol.size).also { e ->
            arbol.forEach { (id, nv) -> e.u16(id).u32(1).u16(nv).u16(if (id in PatadasDeTaekwon.PATADAS) 2 else 0).u16(1).cadena("x", 24).u8(0) } }.bytes()))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, estado()))
        val suyas = eventos.filterIsInstance<Evento.Bot>().last().estado.skills!!.filter { it.id in PatadasDeTaekwon.PATADAS }
        assertEquals(mapOf(413 to 7, 415 to 7, 417 to 6, 419 to 7), suyas.niveles())
        assertEquals(setOf(2), suyas.map { it.sp }.toSet(), "con el SP que cobra el servidor")
        // Sube una: con el siguiente estado (la app lo pide cada minuto) va el nivel nuevo.
        llega(ServidorFalso.fijo(Id.ZC_SKILLINFO_UPDATE, Escritor(9).u16(417).u16(7).u16(2).u16(1).u8(0).bytes()), ServidorFalso.json(Id.ZC_RAGIDLE_BOT, estado()))
        assertEquals(7, eventos.filterIsInstance<Evento.Bot>().last().estado.skills!!.single { it.id == 417 }.nivel)
    }

    @Test fun `al otro telefono le llegan con lo demas`() {
        val con = EstadoBot.leer(estado())!!.conPatadas(arbol).conSp(mapOf(413 to 2)).skills!!
        val c = CuentaCompartida("Patadas", CuentaCompartida.Numeros(0, 4047, 90, 7100, Atributos(90, 80, 40, 1, 40, 1)), con)
        val alla = Compartido()
        Compartido().cambios(listOf(c)).forEach { alla.recibir(JSONObject(it.toString())) }
        assertEquals(con, alla.alla.single().habilidades)
    }

    @Test fun `lee las patadas que conto el juego`() {
        assertEquals(PatadasContadas(132, 48), EstadoBot.leer(estado(status = ""","status":{"codigo":"atacando","taekwon":{"chutes":132,"porcento":48}}"""))!!.patadas)
        assertEquals("132 en esta sesión, en el 48 % de los golpes", PatadasContadas(132, 48).texto())
        assertNull(EstadoBot.leer(estado())!!.patadas)
        assertNull(EstadoBot.leer(estado(status = ""","status":{"codigo":"atacando","taekwon":{"missao":{}}}"""))!!.patadas)
    }

    @Test fun `lo que trabaja solo no esta sin uso`() {
        fun c(modo: String = "skills-e-basico", mas: String = "") = JSONObject("""{"modoDeAtaque":"$modo"$mas}""")
        fun solas(c: JSONObject?, clase: String = "Star_Gladiator") = PatadasDeTaekwon.solas(c, clase, arbol + (427 to 3))
        fun salen(c: JSONObject?) = PatadasDeTaekwon.salenCon(c, "Star_Gladiator", arbol).map { it.patada }
        assertEquals(listOf(413, 415, 417, 419), salen(c()))
        assertEquals(setOf(411, 412, 414, 416, 418, 427, 434), solas(c()))
        // Una postura apagada, o «Solo ataque básico»: esas no.
        assertEquals(listOf(413, 415, 419), salen(c(mas = ""","taekwon":{"giro":false}""")))
        assertFalse(416 in solas(c(mas = ""","taekwon":{"giro":false}""")))
        assertEquals(emptyList(), salen(c("apenas-basico"))); assertEquals(setOf(411, 427, 434), solas(c("apenas-basico")))
        assertEquals(emptyList(), salen(null)); assertEquals(setOf(411), solas(null))
        assertEquals(emptySet(), solas(c(), "Soul_Linker"))
        // La Oposición en 3 graba los tres: con uno encendido trabaja; con los tres apagados, no.
        assertTrue(434 in solas(c(mas = ""","transclasses":{"oposicaoSol":false,"oposicaoLua":false}""")))
        assertFalse(434 in solas(c(mas = ""","transclasses":{"oposicaoSol":false,"oposicaoLua":false,"oposicaoEstrela":false}""")))
    }
}
