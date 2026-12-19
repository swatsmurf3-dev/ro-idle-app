package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * El cambio de clase que no cambiaba (v1.284). Angel: «dejó de funcionar la selección de profesión»: iba con el Maestro, le hablaba y la clase
 * no cambiaba («hablé con el Maestro pero la clase no cambió»), a todos. Lo que la app no cubría: ir con puntos de habilidad sin gastar cuando
 * el cambio los pide, la ventana de confirmación del juego, y darse cuenta del cambio solo por el aspecto (0x01d7).
 */
class CambioDeClaseV284Test {
    private val datos = DatosDelJuego.delRecurso()
    private fun build(id: String) = datos.builds.first { it.id == id }

    /** De Espadachín a Caballero: la prueba entregada y la troca disponible ([faltas] y sus códigos, como los manda el servidor). */
    private fun marcoCaballero(faltas: List<String> = emptyList(), codigos: List<String> = emptyList()) = MarcoDeClase(
        TrocaDeClase("segunda-profissao", "disponivel", null, faltas, false,
            listOf(OfertaDeClase("Knight", "Cavaleiro", "Capitão da Cavalaria", "Prontera", "prt_in", "mestre-cavaleiro", null)), codigos),
        listOf(PruebaDeClase("prova-cavaleiro", "Prova de Especialização: Cavaleiro", "especializacao", "concluida", null, null, true)))

    @Test fun `con puntos de habilidad sin gastar no va con el Maestro si el cambio los pide`() {
        val tyr = build("cavaleiro-tyr")
        val m = marcoCaballero()
        // Antes iba igual: el Maestro no la cambiaba (en la visita no se reparten los puntos) y contaba como fallida.
        val espera = PlanDeClase.decidir(tyr, true, "Swordman", 40, 60, m, datos.clases, puntosHabilidad = 3)
        assertTrue(espera is PasoDeClase.Esperar, espera.toString())
        assertTrue("gasto los 3 puntos de habilidad" in espera.texto, espera.texto)
        // Gastados, va.
        assertTrue(PlanDeClase.decidir(tyr, true, "Swordman", 40, 60, m, datos.clases, puntosHabilidad = 0) is PasoDeClase.IrAlMestre)
        // Y la sesión los gasta: el cambio a Caballero los pide desde el nivel de clase 40.
        assertTrue(PlanDeClase.pideGastarPuntos(tyr, "Swordman", 40, datos.clases, m))
    }

    @Test fun `el Marco tambien puede pedir gastar los puntos aunque la enciclopedia no lo diga`() {
        val tyr = build("cavaleiro-tyr")
        val j = JSONObject("""{"v":1,"tipo":"marco","troca":{"id":"troca-de-classe","estado":"disponivel","titulo":"Troca de Classe",
            "faltas":["gastar os 2 pontos de habilidade que sobram"],"faltasCodigo":["pontos-de-habilidade"],
            "ofertas":[{"classe":"Swordman","nomePt":"Espadachim","mestre":"Mestre dos Espadachins","mapa":"izlude_in","viagem":"mestre-espadachim"}]},
            "provas":[{"id":"prova-espadachim","titulo":"Prova de Vocação: Espadachim","tipo":"vocacao","estado":"concluida"}]}""")
        val m = assertNotNull(MarcoDeClase.leer(j))
        assertEquals(listOf("pontos-de-habilidade"), m.troca?.faltasCodigo)
        assertTrue(PlanDeClase.pidePuntos(m.troca))
        // Sin código, por el texto.
        assertTrue(PlanDeClase.pidePuntos(m.troca?.copy(faltasCodigo = emptyList())))
        assertFalse(PlanDeClase.pidePuntos(m.troca?.copy(faltas = listOf("Nível de classe 10"), faltasCodigo = listOf("nivel"))))
        // El Espadachín no pide gastar (la enciclopedia), pero el Marco sí: la sesión los gasta y no va hasta gastarlos.
        assertFalse(PlanDeClase.pideGastarPuntos(tyr, "Novice", 10, datos.clases))
        assertTrue(PlanDeClase.pideGastarPuntos(tyr, "Novice", 10, datos.clases, m))
        assertTrue(PlanDeClase.decidir(tyr, true, "Novice", 10, 12, m, datos.clases, puntosHabilidad = 2) is PasoDeClase.Esperar)
        assertTrue(PlanDeClase.decidir(tyr, true, "Novice", 10, 12, m, datos.clases, puntosHabilidad = 0) is PasoDeClase.IrAlMestre)
        // Sin que nadie lo pida, los puntos que sobran no frenan el primer cambio (como antes).
        val sinFaltas = m.copy(troca = m.troca?.copy(faltas = emptyList(), faltasCodigo = emptyList()))
        assertTrue(PlanDeClase.decidir(tyr, true, "Novice", 10, 12, sinFaltas, datos.clases, puntosHabilidad = 2) is PasoDeClase.IrAlMestre)
    }

    @Test fun `la pregunta del juego se contesta que si solo si es la del cambio a su clase`() {
        val obj = listOf("Espadachim", "Swordman")
        val otras = PlanDeClase.otras("Novice", "Swordman", datos.clases)
        assertTrue(MandadoDeClase.confirma("Tornar-se Espadachim? A escolha é definitiva.", obj, otras))
        assertTrue(MandadoDeClase.confirma("^0000ffConfirma a troca de classe?^000000", obj, otras))
        // Otra clase, dejar algo o algo que no es del cambio: no.
        assertFalse(MandadoDeClase.confirma("Tornar-se Mago? A escolha é definitiva.", obj, otras))
        assertFalse(MandadoDeClase.confirma("Deseja desistir da prova de Espadachim?", obj, otras))
        assertFalse(MandadoDeClase.confirma("Confirma?", obj, otras))
        // Al renacer, volver al nivel 1 es lo que se busca.
        val valq = listOf("Aprendiz T", "Novice High", "Renascer", "Renascimento", "Rebirth", "Reborn")
        assertTrue(MandadoDeClase.confirma("Renascer agora? Você recomeça do nível 1.", valq, listOf("Lorde", "Paladino"), renacer = true))
        // El nivel de clase que vuelve a 1 es la clase nueva.
        assertTrue(MandadoDeClase.cambioPorNivel(10, 1)); assertTrue(MandadoDeClase.cambioPorNivel(50, 1))
        assertFalse(MandadoDeClase.cambioPorNivel(1, 1)); assertFalse(MandadoDeClase.cambioPorNivel(10, 11)); assertFalse(MandadoDeClase.cambioPorNivel(0, 1))
    }

    // ── En la sesión, como llega del servidor ──────────────────────────────────────────────────────────────────────────────

    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L
    private val npc = 5001L

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    private fun conTexto(id: Int, gid: Long, texto: String): ByteArray {
        val b = texto.toByteArray(Charsets.UTF_8) + 0
        return ServidorFalso.variable(id, Escritor(4 + b.size).u32(gid).crudo(b).bytes())
    }
    private fun entidad(gid: Long, nombre: String, x: Int, y: Int): ByteArray {
        val e = Escritor(104).u8(6).u32(gid).u32(0)
        repeat(59 - 9) { e.u8(0) }
        TiendaPaquetes.escribirPos(e, x, y)
        e.u8(0).u8(0).u8(0).u16(0).u16(0).u32(0).u32(0).u8(0).u16(0).cadena(nombre, 24)
        return ServidorFalso.variable(TiendaPaquetes.ZC_NOTIFY_STANDENTRY11, e.bytes())
    }
    /** Las respuestas a la ventana de confirmación: (id, respuesta). */
    private fun confirmaciones() = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_CONFIRMAR }
        .map { Lector(it, 2).let { r -> r.u32() to r.u8() } }

    /** Un Aprendiz (nivel de clase 10) cazando en prt_fild08, que va con el Maestro de los Espadachines y le habla. */
    private fun hablandoConElMaestro() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 0, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
        sesion.esMapaDeCaza = { it.startsWith("prt_fild") }
        llega(ServidorFalso.cambioDeMapa("prt_fild08.gat"), ServidorFalso.parametro(55, 10))
        assertEquals(10, sesion.nivelClase)
        val esp = datos.clases.getValue("Swordman")
        val ir = PasoDeClase.IrAlMestre(esp, "Espadachim", esp.troca?.mestre, "Mestre dos Espadachins", "izlude_in", "mestre-espadachim")
        pasar(1_000)
        assertEquals(null, sesion.iniciarCambioDeClase(ir, PlanDeClase.otras("Novice", "Swordman", datos.clases)))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":false}"""))
        pasar(1_000)
        llega(ServidorFalso.cambioDeMapa("izlude_in.gat", 74, 170), entidad(npc, "Mestre dos Espadachins", 74, 172))
        pasar(3_000)
        assertEquals(MandadoDeClase.Fase.DIALOGO, sesion.claseActiva!!.fase)
        llega(conTexto(TiendaPaquetes.ZC_SAY_DIALOG, npc, "[Espadachim] Quer se tornar um Espadachim agora mesmo?"), conTexto(TiendaPaquetes.ZC_MENU_LIST, npc, "Sim:Não"))
    }

    private fun cierraElDialogo() = llega(ServidorFalso.fijo(0x00b6, Escritor(4).u32(npc).bytes()))

    @Test fun `el nivel de clase que vuelve a 1 hablando con el Maestro es la clase nueva`() {
        hablandoConElMaestro()
        cierraElDialogo()
        assertEquals(MandadoDeClase.Fase.CONFIRMAR, sesion.claseActiva!!.fase)
        // El servidor cambia la clase y el nivel de clase vuelve a 1, sin el aspecto (0x01d7): antes, a los 20 s, «la clase no cambió».
        llega(ServidorFalso.parametro(55, 1))
        assertEquals(1, sesion.claseActual, lineas())
        pasar(2_000)
        val v = sesion.claseActiva!!
        assertTrue(v.terminado && v.exito, v.motivo)
        assertEquals(0, sesion.claseFallos)
        assertTrue("mi nivel de clase volvió a 1" in lineas(), lineas())
    }

    @Test fun `el aspecto con el valor en un byte (0x00c3) tambien dice la clase nueva`() {
        hablandoConElMaestro()
        cierraElDialogo()
        llega(ServidorFalso.fijo(Id.ZC_SPRITE_CHANGE, Escritor(6).u32(gid).u8(0).u8(1).bytes()))
        pasar(2_000)
        assertEquals(1, sesion.claseActual)
        assertTrue(sesion.claseActiva!!.exito)
    }

    @Test fun `la ventana de confirmacion del juego se contesta en la visita al Maestro y solo ahi`() {
        hablandoConElMaestro()
        // La del cambio a su clase: sí.
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_CONFIRMAR, """{"id":77,"texto":"Tornar-se Espadachim? A escolha é definitiva.","sim":"Sim","nao":"Não"}"""))
        assertEquals(listOf(77L to 1), confirmaciones())
        // Otra (desistir, otra clase): no.
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_CONFIRMAR, """{"id":78,"texto":"Deseja desistir da prova?"}"""))
        assertEquals(listOf(77L to 1, 78L to 0), confirmaciones())
        assertTrue("el juego pregunta «Tornar-se Espadachim? A escolha é definitiva.»; contesto que sí" in lineas(), lineas())
        // La clase cambia con el aspecto, como siempre.
        cierraElDialogo()
        llega(ServidorFalso.fijo(Id.ZC_SPRITE_CHANGE2, Escritor(13).u32(gid).u8(0).u32(1).u32(0).bytes()))
        pasar(2_000)
        assertTrue(sesion.claseActiva!!.exito)
        // Fuera de la visita no se contesta nada: se anota.
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_CONFIRMAR, """{"id":79,"texto":"Usar o item?"}"""))
        assertEquals(2, confirmaciones().size)
        assertTrue("El juego pregunta «Usar o item?» (no es de nada que haga la app; no contesto)." in lineas(), lineas())
    }

    @Test fun `si no cambia, lo que dijo el Maestro queda para el aviso`() {
        hablandoConElMaestro()
        cierraElDialogo()
        pasar(22_000)
        val v = sesion.claseActiva!!
        assertTrue(v.terminado && !v.exito)
        assertEquals("hablé con el Maestro pero la clase no cambió", v.motivo)
        assertEquals("[Espadachim] Quer se tornar um Espadachim agora mesmo? / Menú: Sim | Não", v.loQueDijo())
    }
}
