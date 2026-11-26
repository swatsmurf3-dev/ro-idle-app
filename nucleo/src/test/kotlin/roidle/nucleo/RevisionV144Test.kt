package roidle.nucleo

import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Las dos revisiones de la v144: cada caso reproducía un error (las plazas y el resto del modo automático) y ahora
 * comprueba el arreglo.
 */
class RevisionV144Test {
    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CoordinadorDeGrupo.anotarEnPraca("Angelito", false); CoordinadorDeGrupo.anotarEnPraca("Spacing", false) }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun ordenes(): List<JSONObject> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_BOT_ACAO }.map { JSONObject(Lector(it, 4).resto()) }
    private fun viajes(): List<String> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }.map { Lector(it, 2).cadena(16) }
    private fun menuElegido(): Int? = red.enviados.map { it.second }.lastOrNull { Lector(it).u16() == 184 }?.let { Lector(it, 6).u8() }
    private fun conTexto(id: Int, gid: Long, texto: String): ByteArray {
        val b = texto.toByteArray(Charsets.UTF_8) + 0
        return ServidorFalso.variable(id, Escritor(4 + b.size).u32(gid).crudo(b).bytes())
    }
    private fun dialogo(gid: Long, texto: String) = conTexto(TiendaPaquetes.ZC_SAY_DIALOG, gid, texto)
    private fun menu(gid: Long, opciones: String) = conTexto(TiendaPaquetes.ZC_MENU_LIST, gid, opciones)
    private fun botStatus(ligado: Boolean) = ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"tipo":"status","ligado":$ligado}""")
    private fun fila(json: String) = ServidorFalso.json(Id.ZC_RAGIDLE_FILA_DA_PRACA, json)
    /** Unas manos que no hacen nada (fuera de las pruebas: su clase lleva el nombre de la función y los acentos rompen el archivo). */
    private val manosQuietas = object : ManosDelMandado {
        override val ahora = 0L; override val mapaActual = "prt_fild01"; override val posicion: Pair<Int, Int>? = null; override val zeny = 0L
        override fun entidades(): Collection<Entidad> = emptyList(); override fun mochila() = Mochila()
        override fun enviar(b: ByteArray) {}; override fun viajar(mapa: String) {}; override fun apagarBot() {}
        override fun volverACazar(mapa: String, config: JSONObject?) {}; override fun linea(t: String) {}
    }

    private fun login() {
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 4001, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    private val pracasJson = """[{"id":"exp","nome":"Praça de EXP","nivelMinimo":10,"minutosFree":30,"restanteMs":1800000,"motivo":null,
        "faixas":[{"romano":"I","nivelMinimo":10,"aberta":true,"bonusPct":50},{"romano":"II","nivelMinimo":10,"aberta":true,"bonusPct":60}]},
        {"id":"zeny","nome":"Praça de Zeny","nivelMinimo":25,"minutosFree":30,"restanteMs":1800000,"motivo":null}]"""

    private fun cazandoConPracas() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        login()
        sesion.viajarYCazar("prt_fild01@c2")
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_CATALOGO, """{"parte":1,"partes":1,"fixo":"x","mapas":[],"pracas":$pracasJson}"""))
        vivo(70_000)
    }

    private fun cfg(vetadas: String, marca: String) = JSONObject("""{"especiesVetadas":$vetadas,"marca":"$marca"}""")

    private fun hastaDentro(adentro: JSONObject? = null, volver: JSONObject? = null) {
        assertTrue(sesion.irAPraca(sesion.pracas!!.first { it.id == "exp" }, configAdentro = adentro, configAlVolver = volver))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(menu(9001, "Praça de EXP I:Agora não"))
        llega(ServidorFalso.cambioDeMapa("praca_exp01.gat", 50, 50))
        assertEquals(MandadoDePraca.Fase.DENTRO, sesion.pracaActiva!!.fase)
    }

    // ── Plazas ───────────────────────────────────────────────────────────────────────────────────

    @Test fun `ya en la fila, cada aviso de lugar solo anota el lugar (no la vuelve a mandar a su mapa viejo)`() {
        cazandoConPracas()
        assertTrue(sesion.irAPraca(sesion.pracas!!.first { it.id == "exp" }))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(menu(9001, "Praça de EXP I:Agora não"))
        llega(fila("""{"v":1,"praca":"exp","faixa":1,"posicao":3,"abrir":true}"""))
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        sesion.viajarYCazar("pay_fild04@c1")
        llega(ServidorFalso.cambioDeMapa("pay_fild04.gat"))
        val antes = viajes().size
        llega(fila("""{"v":1,"praca":"exp","faixa":1,"posicao":2}"""))
        assertEquals(emptyList(), viajes().drop(antes))
        assertEquals(2, sesion.pracaActiva!!.enFila)
        assertEquals(1 to 2, sesion.filaDePraca)
    }

    @Test fun `un aviso de la fila de EXP no corta una visita a la de Zeny`() {
        cazandoConPracas()
        assertTrue(sesion.irAPraca(sesion.pracas!!.first { it.id == "zeny" }))
        pasar(9_000)
        llega(fila("""{"v":1,"praca":"exp","faixa":1,"posicao":1}"""))
        assertNotEquals(MandadoDePraca.Fase.FILA, sesion.pracaActiva!!.fase)
        assertTrue(sesion.enMandado)
    }

    @Test fun `el turno de la fila es de la de EXP (aunque la última fue la de Zeny) y con el piso del turno`() {
        cazandoConPracas()
        assertTrue(sesion.irAPraca(sesion.pracas!!.first { it.id == "zeny" }))
        vivo(40_000) // la Guardiã no la llevó: termina (con la conexión viva)
        assertTrue(!sesion.enMandado)
        assertEquals(MandadoDePraca.Resultado.NO_ENTRO, sesion.pracaActiva!!.resultado)
        vivo(10_000)
        llega(fila("""{"v":1,"praca":"exp","faixa":2,"vez":true,"prazoMs":60000}"""))
        assertTrue(!sesion.enMandado) // no entra solo: la app decide
        assertTrue(sesion.irAPracaConTurno())
        assertEquals("exp", sesion.pracaActiva!!.praca.id)
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(menu(9001, "Praça de EXP I:Praça de EXP II:Agora não"))
        assertEquals(2, menuElegido())
    }

    @Test fun `apagar el bot adentro no cuenta como que no enciende, y si sigue apagado 2 min sale por eso`() {
        cazandoConPracas()
        hastaDentro()
        llega(botStatus(true))
        sesion.pausadoPorTi = true; sesion.apagarBot()
        llega(botStatus(false))
        val antes = ordenes().size
        repeat(60) { reloj += 1000; sesion.tic(reloj); if (it % 9 == 0) llega(ServidorFalso.pingLive()) }
        assertEquals(MandadoDePraca.Fase.DENTRO, sesion.pracaActiva!!.fase)
        assertTrue(ordenes().drop(antes).none { it.getString("verbo") == "ligar" })
        repeat(70) { reloj += 1000; sesion.tic(reloj); if (it % 9 == 0) llega(ServidorFalso.pingLive()) }
        assertEquals(MandadoDePraca.Fase.LISTO, sesion.pracaActiva!!.fase)
        assertEquals(MandadoDePraca.Resultado.PAUSA, sesion.pracaActiva!!.resultado)
        assertTrue("apagaste el bot" in sesion.pracaActiva!!.fallo!!, sesion.pracaActiva!!.fallo)
    }

    @Test fun `con el bot apagado por ti no empieza una visita (tampoco con el turno de la fila)`() {
        cazandoConPracas()
        sesion.pausadoPorTi = true
        assertTrue(!sesion.irAPraca(sesion.pracas!!.first { it.id == "exp" }))
        llega(fila("""{"v":1,"praca":"exp","faixa":1,"vez":true,"prazoMs":60000}"""))
        assertTrue(!sesion.enMandado)
        assertTrue(!sesion.irAPracaConTurno())
    }

    @Test fun `tras hablar de tickets, un Sim genérico nunca se elige`() {
        cazandoConPracas()
        assertTrue(sesion.irAPraca(sesion.pracas!!.first { it.id == "exp" }))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(menu(9001, "Praça de EXP I:Agora não"))
        llega(dialogo(9001, "Seu tempo de hoje acabou, e você tem 2 ticket(s). Cada um vale 30 minutos. Usar um agora?"), menu(9001, "Sim:Não"))
        assertEquals(2, menuElegido()) // «Não»
        assertTrue(!sesion.enMandado)
        assertEquals(MandadoDePraca.Resultado.NO_ENTRO, sesion.pracaActiva!!.resultado)
    }

    @Test fun `un Sim genérico solo vale en el primer menú y sin hablar de tickets`() {
        assertEquals(1, Praca.opcion(listOf("Sim", "Não"), "exp", "I", false))
        assertNull(Praca.opcion(listOf("Sim", "Não"), "exp", "I", false, primerMenu = false))
        assertNull(Praca.opcion(listOf("Sim", "Não"), "exp", "I", false, conversa = "Você tem 1 ticket. Quer usar?"))
        assertNull(Praca.opcion(listOf("Praça de EXP I", "Não"), "exp", "I", false, conversa = "Seu tempo de hoje acabou."))
        // El piso nombrado sí vale aunque se hable de tickets (no es una confirmación a ciegas).
        assertEquals(1, Praca.opcion(listOf("Praça de EXP I", "Usar ticket"), "exp", "I", false, conversa = "Cada ticket soma 30 minutos."))
    }

    @Test fun `el menú real de la Praça de EXP (piso al principio, color y «sua») elige tu piso`() {
        val swatskn = listOf("Praça III · ^2E7D32+50% de EXP (sua)", "Praça II · ^B3611C+25% de EXP (inferior)", "Praça I · ^B3611C+25% de EXP (inferior)", "Agora não")
        assertEquals(1, Praca.opcion(swatskn, "exp", "III", false))
        val nimbe = listOf("Praça II · ^2E7D32+50% de EXP (sua)", "Praça I · ^B3611C+25% de EXP (inferior)", "Agora não")
        assertEquals(1, Praca.opcion(nimbe, "exp", "II", false))
        // Sin la marca, por el piso (I no confunde con II ni III).
        assertEquals(3, Praca.opcion(listOf("Praça III · +50% de EXP", "Praça II · +25% de EXP", "Praça I · +25% de EXP", "Agora não"), "exp", "I", false))
        // Con el tiempo acabado, nada (sería con ticket).
        assertNull(Praca.opcion(swatskn, "exp", "III", false, conversa = "Seu tempo de hoje acabou."))
    }

    @Test fun `para salir nunca elige Sair da fila`() {
        assertNull(Praca.opcion(listOf("Continuar na fila", "Sair da fila"), "exp", "I", false))
        assertNull(Praca.opcionSalir(listOf("Continuar na fila", "Sair da fila")))
        assertNull(Praca.opcion(listOf("Sim, sair da fila", "Continuar na fila"), "exp", "I", false))
        assertEquals(2, Praca.opcionSalir(listOf("Usar ticket", "Agora não")))
    }

    @Test fun `al detener la sesión adentro, ya no figura en una praça para el grupo`() {
        cazandoConPracas()
        hastaDentro()
        pasar(1_000)
        assertTrue(CoordinadorDeGrupo.estaEnPraca("Angelito"))
        sesion.detener("a mano")
        assertTrue(!CoordinadorDeGrupo.estaEnPraca("Angelito"))
    }

    @Test fun `si se cae la conexión adentro, al volver pone la config de antes de entrar`() {
        cazandoConPracas()
        hastaDentro(adentro = cfg("[]", "adentro"), volver = cfg("[1002,1113]", "antes"))
        sesion.alCerrar(red.ultima, 1006, "")
        assertEquals(Paso.ESPERANDO, sesion.paso)
        pasar(6_000)
        login() // el servidor la deja en prontera
        vivo(100_000)
        assertTrue(viajes().any { it.startsWith("prt_fild01") }, viajes().toString())
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        val aplicadas = ordenes().filter { it.optString("verbo") == "aplicar" }.map { it.getJSONObject("config").optString("marca") }
        assertTrue("antes" in aplicadas, aplicadas.toString())
    }

    @Test fun `el turno que llega mientras vuelve de la fila se guarda y se puede usar al llegar`() {
        cazandoConPracas()
        assertTrue(sesion.irAPraca(sesion.pracas!!.first { it.id == "exp" }))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(menu(9001, "Praça de EXP I:Agora não"))
        llega(fila("""{"v":1,"praca":"exp","faixa":1,"posicao":1,"abrir":true}"""))
        llega(fila("""{"v":1,"praca":"exp","faixa":1,"vez":true,"prazoMs":60000}"""))
        assertTrue(!sesion.irAPracaConTurno()) // todavía viajando de vuelta
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        vivo(20_000)
        assertTrue(sesion.irAPracaConTurno())
        assertTrue(sesion.enMandado)
    }

    @Test fun `el turno vencido se suelta y se avisa`() {
        cazandoConPracas()
        llega(fila("""{"v":1,"praca":"exp","faixa":1,"vez":true,"prazoMs":30000}"""))
        vivo(40_000)
        assertNull(sesion.turnoDePraca)
        assertTrue("se me pasó el turno" in lineas())
    }

    @Test fun `con una vuelta a cazar pendiente no empieza una visita`() {
        cazandoConPracas()
        sesion.viajarYCazar("pay_fild04@c1")
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        vivo(70_000)
        assertTrue("No llegué a pay_fild04" in lineas(), lineas())
        assertTrue(!sesion.irAPraca(sesion.pracas!!.first { it.id == "exp" }))
    }

    @Test fun `si muere adentro y revive en la ciudad, vuelve a su mapa de caza (no a la praça)`() {
        cazandoConPracas()
        hastaDentro()
        llega(ServidorFalso.parametro(5, 100))
        llega(ServidorFalso.parametro(5, 0))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(ServidorFalso.parametro(5, 100))
        repeat(12) { reloj += 1000; sesion.tic(reloj); llega(ServidorFalso.pingLive()) }
        val canales = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_PEDIR_MONSTROS }.map { Lector(it, 2).cadena(16) }
        assertTrue(viajes().none { it.startsWith("praca_exp01") } && canales.none { it.startsWith("praca_exp01") }, "${viajes()} $canales")
        assertEquals(MandadoDePraca.Resultado.MUERTE, sesion.pracaActiva!!.resultado)
        assertTrue(viajes().any { it.startsWith("prt_fild01") }, viajes().toString())
    }

    @Test fun `un acompañante que revive con su líder en la praça no se teletransporta a él`() {
        cazandoConPracas()
        sesion.configDeGrupo = ConfigDeGrupo(true, "Spacing", setOf("Spacing", "Angelito"))
        CoordinadorDeGrupo.anotarEnPraca("Spacing", true)
        val grupo = """{"eu":{"souLider":false},"grupo":{"exp":1,"itens":0,"membros":[{"nome":"Spacing","mapa":"praca_exp01","online":true,"vivo":true,"ehLider":true,"souEu":false},{"nome":"Angelito","mapa":"prt_fild01","online":true,"vivo":true,"ehLider":false,"souEu":true}]}}"""
        llega(ServidorFalso.variable(GrupoPaquetes.ZC_RAGIDLE_GRUPO, grupo.toByteArray()))
        llega(ServidorFalso.parametro(5, 100))
        llega(ServidorFalso.parametro(5, 0))
        repeat(10) { reloj += 1000; sesion.tic(reloj); llega(ServidorFalso.pingLive()) }
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(ServidorFalso.parametro(5, 100))
        val antes = red.enviados.size
        repeat(8) { reloj += 1000; sesion.tic(reloj); llega(ServidorFalso.pingLive()) }
        val ids = red.enviados.drop(antes).map { Lector(it.second).u16() }
        assertTrue(4074 !in ids, ids.toString())
    }

    @Test fun `si el servidor la lleva adentro sin menú, cuenta como adentro`() {
        cazandoConPracas()
        assertTrue(sesion.irAPraca(sesion.pracas!!.first { it.id == "exp" }))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(ServidorFalso.cambioDeMapa("praca_exp01.gat", 50, 50))
        assertEquals(MandadoDePraca.Fase.DENTRO, sesion.pracaActiva!!.fase)
    }

    @Test fun `el aviso de la fila no llega antes del menú a la de Zeny ni corta la conversación de otra`() {
        val v = MandadoDePraca(Praca("zeny", "Praça de Zeny", 25, 30, null, false, 1_800_000, 0, null), "prt_fild01@c2")
        v.fila(manosQuietas, 1)
        assertEquals(MandadoDePraca.Fase.PAUSAR, v.fase)
    }

    // ── El resto del modo automático ─────────────────────────────────────────────────────────────

    @Test fun `la firma de una config no cambia si el servidor reordena sus campos, y sí si cambia lo que decide`() {
        val a = JSONObject("""{"cacar":true,"especiesVetadas":[1002,1113],"postura":{"tipo":"ofensiva"}}""")
        val b = JSONObject("""{"postura":{"tipo":"ofensiva"},"especiesVetadas":[1113,1002],"cacar":true,"extra":1}""")
        val c = JSONObject("""{"cacar":true,"especiesVetadas":[1002],"postura":{"tipo":"ofensiva"}}""")
        assertEquals(ConfigDeRol.firma(a), ConfigDeRol.firma(b))
        assertNotEquals(ConfigDeRol.firma(a), ConfigDeRol.firma(c))
        assertTrue(!ConfigDeRol.distinta(a, b))
    }

    @Test fun `una caza de la historia en un mapa con solo su monstruo no deja lo que ignorabas`() {
        val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[{"mapa":"prt_fild08","rotulo":"Campo 08","nivelQueAbre":1,"nivelMedio":5,
            "monstros":[{"mobId":1002,"nome":"Poring","drops":[909]}]}]}""")))
        val h = LectorDeHistoria.historia(JSONObject("""{"v":1,"tipo":"historia","capitulos":[{"numero":1}],"vaga":{},"atual":{"numero":1,"titulo":"O Chamado","passos":[
            {"numero":1,"id":"m1","tipo":"cacar","titulo":"Caçar Porings","estado":"atual","mapa":"prt_fild08","atual":0,"total":10}]}}"""))!!
        val p = PilotoDeMisiones(); p.agregar(PilotoDeMisiones.HISTORIA)
        val c = p.decidir(LectorDeMisiones.leer("""{"v":1,"missoes":[]}""")!!, cat, null, h, null) as PasoPiloto.Cazar
        assertEquals(emptyList(), c.ignorar)
    }

    @Test fun `al volver de un mandado sin saber el canal, vuelve al mapa (no al canal 1 a ciegas)`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        login()
        llega(ServidorFalso.cambioDeMapa("prt_fild05.gat"))
        assertEquals("prt_fild05", sesion.mapaParaVolver)
        assertEquals("prt_fild05@c1", sesion.mapaConCanal)
        sesion.viajarYCazar("prt_fild01@c3")
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        assertEquals("prt_fild01@c3", sesion.mapaParaVolver)
    }

    @Test fun `con el bot apagado por ti, encenderBot no lo enciende`() {
        cazandoConPracas()
        sesion.pausadoPorTi = true
        val antes = ordenes().size
        sesion.encenderBot()
        assertTrue(ordenes().drop(antes).none { it.getString("verbo") == "ligar" })
        sesion.pausadoPorTi = false
        sesion.encenderBot()
        assertTrue(ordenes().drop(antes).any { it.getString("verbo") == "ligar" })
    }

    @Test fun `el código 5 avisa a la app para que vuelva a leer la versión del juego`() {
        var avisos = 0
        sesion.alRechazarVersion = { avisos++ }
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        sesion.alRecibir(red.ultima, ServidorFalso.rechazo(5))
        assertEquals(1, avisos)
        assertEquals(Paso.ESPERANDO, sesion.paso)
    }
}
