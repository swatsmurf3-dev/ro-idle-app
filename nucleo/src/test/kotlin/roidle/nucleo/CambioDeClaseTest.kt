package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El cambio de clase automático: la prueba de la clase de la build, el Mestre y su menú (v1.158). */
class CambioDeClaseTest {
    private val datos = DatosDelJuego.delRecurso()
    private fun build(id: String) = datos.builds.first { it.id == id }

    /** Un Marco como lo manda el servidor: la troca bloqueada por las pruebas de Espadachim y de Mago. */
    private fun marco(estadoEsp: String = "disponivel", troca: String = "bloqueada", conBloqueo: Boolean = true) = JSONObject("""
        {"v":1,"tipo":"marco","troca":{"id":"troca-de-classe","estado":"$troca","titulo":"Troca de Classe","recusa":"Conclua a prova de vocação","faltas":[],
          "ofertas":[
            {"classe":"Swordman","nomePt":"Espadachim","mestre":"Mestre dos Espadachins","cidade":"Izlude","mapa":"izlude_in","viagem":"mestre-espadachim"
             ${if (conBloqueo) ""","bloqueadaPorId":"prova-espadachim","bloqueadaPor":"Prova de Vocação: Espadachim"""" else ""}},
            {"classe":"Mage","nomePt":"Mago","mestre":"Mestre da Guilda dos Magos","cidade":"Geffen","mapa":"geffen_in","bloqueadaPorId":"prova-mago","bloqueadaPor":"Prova de Vocação: Mago"}]},
         "provas":[
           {"id":"prova-espadachim","titulo":"Prova de Vocação: Espadachim","tipo":"vocacao","estado":"$estadoEsp",
            ${if (estadoEsp == "disponivel") "\"acao\":{\"acao\":\"aceitar\"}," else if (estadoEsp == "pronta") "\"acao\":{\"acao\":\"receber\"}," else ""}
            "objetivos":[{"id":"cacar-1008","descricao":"Caçar 30 Pupa","mob":1008,"mapa":"prt_fild08","progresso":4,"alvo":30},
                         {"id":"coletar-915","descricao":"Coletar 12 Crisálida","progresso":0,"alvo":12}],"levaAoMestre":true},
           {"id":"prova-mago","titulo":"Prova de Vocação: Mago","tipo":"vocacao","estado":"em-andamento","objetivos":[]}],
         "caminho":[]}""".trimIndent())

    @Test fun `la tabla de clases trae el Mestre, el nivel y la prueba de cada cambio`() {
        val esp = assertNotNull(datos.clases["Swordman"])
        assertEquals(1, esp.job); assertEquals("Espadachim", esp.nombre)
        val t = assertNotNull(esp.troca)
        assertEquals(10, t.nivelClase); assertEquals("prova-espadachim", t.prueba)
        assertEquals(MestreDeClase("Mestre dos Espadachins", "Swordman", "izlude_in", 74, 172), t.mestre)
        assertEquals(40, datos.clases["Knight"]?.troca?.nivelClase)
        // Bardo y Odalisca comparten la prueba del artista.
        assertEquals(datos.clases["Bard"]?.troca?.prueba, datos.clases["Dancer"]?.troca?.prueba)
    }

    @Test fun `lee el Marco de Classe y el aviso de evolucion`() {
        val m = assertNotNull(MarcoDeClase.leer(marco()))
        assertEquals("bloqueada", m.troca?.estado)
        assertEquals(listOf("Swordman", "Mage"), m.troca?.ofertas?.map { it.clase })
        assertEquals("prova-espadachim", m.troca?.ofertas?.first()?.pruebaId)
        val p = assertNotNull(m.prueba("prova-espadachim"))
        assertEquals("aceitar", p.acao); assertTrue(p.llevaAlMestre); assertEquals("vocacao", p.tipo)
        val d = assertNotNull(DestinoDeClase.leer("""{"v":1,"destinos":[{"nomePt":"Espadachim","mestre":"Mestre dos Espadachins","mapa":"izlude_in","viagem":"x"}]}"""))
        assertEquals(DestinoDeClase(null, "Espadachim", "Mestre dos Espadachins", "izlude_in", "x"), d.single())
        assertNull(DestinoDeClase.leer("""{"v":2}"""))
    }

    @Test fun `las pruebas del marco salen como misiones del canal nuevo`() {
        val e = EstadoMisionesV2()
        assertTrue(e.aplicar(marco().toString()).cambio)
        val lista = assertNotNull(LectorDeMisiones.leer(e.comoLista()))
        val esp = lista.misiones.first { it.id == "prova-espadachim" }
        assertEquals("marco", esp.tipo)
        assertTrue(esp.sePuedeAceptar)
        assertEquals(1008, esp.objetivos[0].monstruo); assertEquals("prt_fild08", esp.destino?.mapa)
        assertEquals(915, esp.objetivos[1].itemId)
        // Sus acciones van por el canal nuevo, con su id.
        assertTrue(e.tiene("prova-espadachim"))
        assertTrue(lista.misiones.first { it.id == "prova-mago" }.aceptada)
    }

    @Test fun `solo hace la prueba de la clase de la build y solo con la build que eligio el jugador`() {
        val tyr = build("cavaleiro-tyr")
        val m = MarcoDeClase.leer(marco())
        // Le faltan niveles de clase.
        assertTrue(PlanDeClase.decidir(tyr, true, "Novice", 9, 9, m, datos.clases) is PasoDeClase.Nada)
        // La build la eligió la app (o no hay build): avisa, no hace nada.
        assertTrue(PlanDeClase.decidir(tyr, false, "Novice", 10, 12, m, datos.clases) is PasoDeClase.FaltaBuild)
        assertTrue(PlanDeClase.decidir(null, false, "Novice", 10, 12, m, datos.clases) is PasoDeClase.FaltaBuild)
        assertTrue(PlanDeClase.decidir(null, false, "Novice", 5, 6, m, datos.clases) is PasoDeClase.Nada)
        // La de Espadachim, aunque la de Mago esté a medias.
        val p = PlanDeClase.decidir(tyr, true, "Novice", 10, 12, m, datos.clases)
        assertEquals(PasoDeClase.Prueba("prova-espadachim", "Prova de Vocação: Espadachim", "Espadachín"), p)
        // Con una build de Mago, la de Mago.
        assertEquals("prova-mago", (PlanDeClase.decidir(build("bruxo-aoe"), true, "Novice", 10, 12, m, datos.clases) as PasoDeClase.Prueba).id)
        // Sin el Marco todavía, espera.
        assertTrue(PlanDeClase.decidir(tyr, true, "Novice", 10, 12, null, datos.clases) is PasoDeClase.Esperar)
        // Ya en la última clase de su camino (desde la v1.185, la trascendida), nada; el Caballero 99/50 espera que el servidor ofrezca
        // el renacimiento (RenacimientoTest).
        assertTrue(PlanDeClase.decidir(tyr, true, "Lord_Knight", 50, 99, m, datos.clases) is PasoDeClase.Nada)
        assertTrue(PlanDeClase.decidir(tyr, true, "Knight", 50, 99, m, datos.clases) is PasoDeClase.Esperar)
        // De Espadachim al 40 con la build de Cruzado: su prueba de especialización (la de la enciclopedia).
        val cruz = MarcoDeClase(TrocaDeClase("segunda-profissao", "bloqueada", null, emptyList(), false, emptyList()),
            listOf(PruebaDeClase("prova-templario", "Prova de Especialização: Templário", "especializacao", "disponivel", "aceitar", null, true),
                PruebaDeClase("prova-cavaleiro", "Prova de Especialização: Cavaleiro", "especializacao", "disponivel", "aceitar", null, true)))
        assertEquals("prova-templario", (PlanDeClase.decidir(build("templario-crux"), true, "Swordman", 40, 60, cruz, datos.clases) as PasoDeClase.Prueba).id)
        assertTrue(PlanDeClase.decidir(build("templario-crux"), true, "Swordman", 35, 60, cruz, datos.clases) is PasoDeClase.Nada)
    }

    @Test fun `con la prueba entregada y la troca disponible va con el Mestre de su clase`() {
        val tyr = build("cavaleiro-tyr")
        val listo = MarcoDeClase.leer(marco(estadoEsp = "concluida", troca = "disponivel", conBloqueo = false))
        val p = PlanDeClase.decidir(tyr, true, "Novice", 10, 12, listo, datos.clases) as PasoDeClase.IrAlMestre
        assertEquals("Swordman", p.destino.id); assertEquals("izlude_in", p.mapa); assertEquals("mestre-espadachim", p.viagem)
        assertEquals("Mestre dos Espadachins", p.nombreMestre); assertEquals(74, p.mestre?.x)
        // Entregada pero la troca sigue bloqueada (faltan puntos, por ejemplo): espera.
        assertTrue(PlanDeClase.decidir(tyr, true, "Novice", 10, 12, MarcoDeClase.leer(marco(estadoEsp = "concluida")), datos.clases) is PasoDeClase.Esperar)
        // Las otras clases que un menú podría ofrecer desde Aprendiz (nunca se confirman).
        val otras = PlanDeClase.otras("Novice", "Swordman", datos.clases)
        assertTrue("Mago" in otras && "Arqueiro" in otras && "Espadachim" !in otras)
    }

    @Test fun `en el menu del Mestre solo elige la opcion que nombra su clase`() {
        val obj = listOf("Espadachim", "Swordman")
        val otras = PlanDeClase.otras("Novice", "Swordman", datos.clases)
        assertEquals(1, MandadoDeClase.opcion("Quero ser Espadachim:Agora não", obj, otras, emptyList()))
        assertEquals(2, MandadoDeClase.opcion("Mago:Espadachim:Arqueiro", obj, otras, emptyList()))
        assertEquals(2, MandadoDeClase.opcion("Não quero ser Espadachim:Quero ser Espadachim", obj, otras, emptyList()))
        assertEquals(1, MandadoDeClase.opcion("^0000ffSim^000000:Não", obj, otras, listOf("Deseja se tornar um Espadachim?")))
        // El plural también cuenta («Mestre dos Espadachins»).
        assertEquals(1, MandadoDeClase.opcion("Sim:Não", obj, otras, listOf("Bem-vindo à guilda dos Espadachins. Pronto para a troca?")))
        // Confirmar sin que nadie nombre la clase: sí (es el Mestre de su clase; así preguntaba el del Espadachín).
        assertEquals(1, MandadoDeClase.opcion("Sim:Não", obj, otras, listOf("Você está pronto?")))
        assertEquals(2, MandadoDeClase.opcion("Conversar:Mudar de classe:Sair", obj, otras, listOf("Olá, aventureiro.")))
        assertEquals(1, MandadoDeClase.opcion("Aceitar:Agora não", obj, otras, emptyList()))
        // Un menú que nombra otra clase y no la suya: no.
        assertNull(MandadoDeClase.opcion("Quero ser Mago:Sair", obj, otras, emptyList()))
        // Lo que dijo el Mestre habla de otra clase: no se confirma.
        assertNull(MandadoDeClase.opcion("Sim:Não", obj, otras, listOf("Deseja se tornar um Mago?")))
        // Dos que confirman: ambiguo.
        assertNull(MandadoDeClase.opcion("Sim:Claro", obj, otras, listOf("Deseja se tornar um Espadachim?")))
    }

    /** Manos de prueba con mapa, posición y NPCs que se cambian a mano; anota lo enviado, los viajes y las vueltas. */
    private class Manos : ManosDelMandado {
        var t = 1_000_000L
        override val ahora get() = t
        override var mapaActual = "prt_fild08"
        override var posicion: Pair<Int, Int>? = 50 to 50
        override val zeny = 0L
        var npcs: List<Entidad> = emptyList()
        val enviados = ArrayList<ByteArray>()
        val viajes = ArrayList<String>()
        val vueltas = ArrayList<String>()
        val lineas = ArrayList<String>()
        override fun entidades(): Collection<Entidad> = npcs
        override fun mochila() = Mochila()
        override fun enviar(b: ByteArray) { enviados += b }
        override fun viajar(mapa: String) { viajes += mapa }
        override fun apagarBot() {}
        override fun volverACazar(mapa: String, config: JSONObject?) { vueltas += mapa }
        override fun linea(t: String) { lineas += t }
        fun ids() = enviados.map { (it[0].toInt() and 0xff) or ((it[1].toInt() and 0xff) shl 8) }
    }

    private fun visita(): Pair<MandadoDeClase, Manos> {
        val esp = datos.clases.getValue("Swordman")
        val v = MandadoDeClase(esp, "Espadachim", esp.troca?.mestre, "Mestre dos Espadachins", "izlude_in", "mestre-espadachim", "prt_fild08",
            PlanDeClase.otras("Novice", "Swordman", datos.clases))
        val m = Manos()
        v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.VIAJAR, v.fase); assertEquals(listOf("mestre-espadachim"), m.viajes)
        // Llegó: el Mestre está a 2 casillas.
        m.mapaActual = "izlude_in"; m.posicion = 74 to 170; m.npcs = listOf(Entidad(5001, 6, "Swordman", 74, 172))
        m.t += 1_000; v.tic(m, false, 0); m.t += 1_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase); assertTrue(TiendaPaquetes.CZ_CONTACTNPC in m.ids())
        return v to m
    }

    @Test fun `la visita al Mestre escoge su clase y termina cuando el servidor la cambia`() {
        val (v, m) = visita()
        v.dialogoTexto(5001, "Olá! Deseja se tornar um Espadachim?")
        v.siguiente(m, 5001)
        v.menu(m, 5001, "Sim:Não")
        val elegido = m.enviados.last { (it[0].toInt() and 0xff) == 184 }
        assertEquals(1, elegido[6].toInt())
        v.cerrado(m, 5001)
        assertEquals(MandadoDeClase.Fase.CONFIRMAR, v.fase)
        m.t += 2_000; v.tic(m, null, 1)
        assertTrue(v.terminado && v.exito); assertEquals(listOf("prt_fild08"), m.vueltas)
    }

    @Test fun `toma el dialogo que el servidor abrio solo al llevarla con el Mestre`() {
        val esp = datos.clases.getValue("Swordman")
        val v = MandadoDeClase(esp, "Espadachim", esp.troca?.mestre, "Mestre dos Espadachins", "izlude_in", null, "prt_fild08",
            PlanDeClase.otras("Novice", "Swordman", datos.clases))
        val m = Manos(); m.mapaActual = "izlude_in"
        v.adoptar(m, 7001)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        v.dialogoTexto(7001, "Parabéns! Você concluiu a prova.")
        v.menu(m, 7001, "Aceitar:Agora não")
        assertEquals(1, m.enviados.last { (it[0].toInt() and 0xff) == 184 }[6].toInt())
        v.cerrado(m, 7001); m.t += 1_000; v.tic(m, null, 1)
        assertTrue(v.terminado && v.exito)
        // Otro NPC no lo cambia.
        val v2 = MandadoDeClase(esp, "Espadachim", esp.troca?.mestre, null, "izlude_in", null, "prt_fild08", emptyList())
        v2.adoptar(m, 1); v2.adoptar(m, 2)
        v2.menu(m, 2, "Sim:Não")
        assertTrue(m.enviados.count { (it[0].toInt() and 0xff) == 184 } == 1)
    }

    @Test fun `en el camino no toma el dialogo de otro NPC que se abre solo`() {
        // v1.211: lejos del mapa del Mestre, un NPC sin su nombre que abre su diálogo (al pasar, de evento) no es el Mestre.
        val esp = datos.clases.getValue("Swordman")
        val v = MandadoDeClase(esp, "Espadachim", esp.troca?.mestre, "Mestre dos Espadachins", "izlude_in", null, "prt_fild08",
            PlanDeClase.otras("Novice", "Swordman", datos.clases))
        val m = Manos(); m.mapaActual = "izlude"
        v.adoptar(m, 8001)
        assertTrue(v.fase != MandadoDeClase.Fase.DIALOGO)
        v.menu(m, 8001, "Sim:Não")
        assertTrue(m.enviados.none { (it[0].toInt() and 0xff) == 184 })
        // En su mapa sí (al entregar la prueba el servidor lleva al Mestre y él abre el diálogo).
        m.mapaActual = "izlude_in"
        v.adoptar(m, 7001)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
    }

    @Test fun `con un menu que no nombra su clase no elige nada y vuelve a cazar`() {
        val (v, m) = visita()
        v.menu(m, 5001, "Quero ser Mago:Sair")
        assertTrue(v.terminado); assertFalse(v.exito)
        // No elige ninguna opción: cancela el menú como el cliente (255) y no lo cierra con CZ_CLOSE_DIALOG (v1.211: con el menú abierto,
        // cerrarlo podía tomar su última opción).
        assertTrue(m.enviados.filter { (it[0].toInt() and 0xff) == 184 }.all { (it[6].toInt() and 0xff) == 255 })
        assertEquals(1, m.enviados.count { (it[0].toInt() and 0xff) == 184 })
        assertTrue(m.ids().none { it == TiendaPaquetes.CZ_CLOSE_DIALOG })
        assertEquals(listOf("prt_fild08"), m.vueltas)
        assertTrue(m.lineas.any { "no elegí nada" in it && "Quero ser Mago" in it })
        // Habló pero la clase no cambió: se rinde a los 20 s.
        val (v2, m2) = visita()
        v2.dialogoTexto(5001, "Deseja se tornar um Espadachim?"); v2.menu(m2, 5001, "Sim:Não"); v2.cerrado(m2, 5001)
        m2.t += 21_000; v2.tic(m2, null, 0)
        assertTrue(v2.terminado); assertFalse(v2.exito)
    }

    // ── v1.166: el Mestre por pistas y el «Ir até o NPC» del juego ────────────────────────────────────────────────────────

    private fun mandado(clase: String, nombreMestre: String?, mapa: String, viagem: String?, desde: String = "Swordman") =
        datos.clases.getValue(clase).let { c -> MandadoDeClase(c, c.nombre, c.troca?.mestre, nombreMestre, mapa, viagem, "prt_fild08",
            PlanDeClase.otras(desde, c.id, datos.clases)) }

    /** Lo que eligió en un menú (paquete 184) para el NPC [gid]; null si no eligió nada. */
    // Una opción elegida (CZ_CHOOSE_MENU); el 255 es cancelar el menú sin elegir nada (v1.211), no cuenta.
    private fun elegidoPara(m: Manos, gid: Long): Int? = m.enviados.lastOrNull { (it[0].toInt() and 0xff) == 184 && (it[6].toInt() and 0xff) != 255 &&
        ((it[2].toLong() and 0xff) or ((it[3].toLong() and 0xff) shl 8) or ((it[4].toLong() and 0xff) shl 16) or ((it[5].toLong() and 0xff) shl 24)) == gid }?.get(6)?.toInt()

    @Test fun `usa la clave de viaje del Mestre aunque ya este en su mapa`() {
        val v = mandado("Swordman", "Mestre dos Espadachins", "izlude_in", "mestre-espadachim", "Novice")
        val m = Manos(); m.mapaActual = "izlude_in"; m.posicion = 30 to 30
        v.tic(m, false, 0)
        assertEquals(listOf("mestre-espadachim"), m.viajes)
        // Hasta que la clave de viaje la mueva (o pasen 6 s) no empieza a buscar.
        m.t += 1_000; v.tic(m, false, 0); assertEquals(MandadoDeClase.Fase.VIAJAR, v.fase)
        m.posicion = 74 to 170; m.npcs = listOf(Entidad(5001, 6, "Swordman", 74, 172))
        m.t += 1_000; v.tic(m, false, 0); m.t += 1_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
    }

    @Test fun `encuentra al Mestre por las coordenadas aunque su nombre no sea el de la enciclopedia`() {
        // El Capitão da Cavalaria se llama «Chivalry Captain» en este servidor: por las coordenadas de la enciclopedia (prt_in 88,101).
        val v = mandado("Knight", "Capitão da Cavalaria", "prt_in", "mestre-cavaleiro")
        val m = Manos()
        v.tic(m, false, 0)
        m.mapaActual = "prt_in"; m.posicion = 88 to 99
        m.npcs = listOf(Entidad(6001, 6, "Chivalry Captain", 88, 101), Entidad(6002, 6, "Kafra", 95, 101))
        m.t += 1_000; v.tic(m, false, 0); m.t += 1_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        assertTrue(m.lineas.any { "Chivalry Captain" in it && "por pistas" in it }, m.lineas.toString())
        v.dialogoTexto(6001, "Você concluiu a prova. Deseja se tornar um Cavaleiro?")
        v.menu(m, 6001, "Sim:Não")
        assertEquals(1, elegidoPara(m, 6001))
    }

    @Test fun `si el NPC por pistas no era el Mestre prueba otro y no confirma lo que no habla de la clase`() {
        // Nada se llama como el Mestre ni está en sus coordenadas: el más cercano a donde dejó la clave de viaje.
        val v = mandado("Swordman", null, "izlude_in", "mestre-espadachim", "Novice")
        val m = Manos()
        v.tic(m, false, 0)
        m.mapaActual = "izlude_in"; m.posicion = 20 to 20
        m.npcs = listOf(Entidad(1, 6, "izlude warp", 20, 21, especie = 45), Entidad(2, 6, "Kafra Funcionária", 21, 20), Entidad(3, 6, "Instrutor Lucas", 23, 20))
        m.t += 1_000; v.tic(m, false, 0); m.t += 1_000; v.tic(m, false, 0)
        // El portal no cuenta: la Kafra primero. Pregunta «Sim:Não» por un teletransporte: no se confirma, se prueba otro.
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        v.dialogoTexto(2, "Deseja ser teletransportado para Prontera?")
        v.menu(m, 2, "Sim:Não")
        assertNull(elegidoPara(m, 2)); assertEquals(MandadoDeClase.Fase.NPC, v.fase)
        m.t += 3_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        v.dialogoTexto(3, "Muito bem, você terminou a prova. Deseja mudar de classe?")
        v.menu(m, 3, "Sim:Não")
        assertEquals(1, elegidoPara(m, 3))
        v.cerrado(m, 3); m.t += 1_000; v.tic(m, null, 1)
        assertTrue(v.terminado && v.exito)
    }

    @Test fun `un NPC por pistas que no contesta se cambia por otro a los 8 s`() {
        val v = mandado("Swordman", null, "izlude_in", "mestre-espadachim", "Novice")
        val m = Manos(); v.tic(m, false, 0)
        m.mapaActual = "izlude_in"; m.posicion = 20 to 20
        m.npcs = listOf(Entidad(2, 6, "Estátua", 21, 20), Entidad(3, 6, "Instrutor Lucas", 22, 20))
        m.t += 1_000; v.tic(m, false, 0); m.t += 1_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        m.t += 9_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.NPC, v.fase)
        m.t += 3_000; v.tic(m, false, 0)
        assertTrue(m.lineas.any { "Instrutor Lucas" in it })
    }

    @Test fun `sin encontrarlo viaja otra vez y al rendirse dice que NPCs vio`() {
        val v = mandado("Swordman", null, "izlude_in", "mestre-espadachim", "Novice")
        val m = Manos(); v.tic(m, false, 0)
        m.mapaActual = "izlude_in"; m.posicion = 20 to 20
        m.npcs = listOf(Entidad(1, 6, "izlude warp", 20, 21, especie = 45), Entidad(9, 6, "Guarda de Izlude", 60, 60))
        m.t += 1_000; v.tic(m, false, 0); m.t += 1_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.NPC, v.fase)
        m.t += 61_000; v.tic(m, false, 0)
        assertEquals(2, m.viajes.size, "viaja otra vez con la clave de viaje"); assertEquals(MandadoDeClase.Fase.VIAJAR, v.fase)
        m.t += 7_000; v.tic(m, false, 0); m.t += 61_000; v.tic(m, false, 0)
        assertTrue(v.terminado); assertFalse(v.exito)
        assertTrue("NPCs a la vista" in v.motivo && "Guarda de Izlude" in v.motivo, v.motivo)
    }

    // ── v1.205: varios NPCs con el nombre del Mestre ──────────────────────────────────────────────────────────────────────

    @Test fun `con varios NPCs con el nombre del Mestre le habla al de las coordenadas de la enciclopedia`() {
        // En izlude_in hay tres «Swordman» (la wiki: 74,172, que es el Mestre; 62,170 y 30,175). La lista de la sesión viene de un
        // HashMap: el de 62,170 (casi enfrente) podía salir primero y la app iba siempre con él.
        val v = mandado("Swordman", "Mestre dos Espadachins", "izlude_in", "mestre-espadachim", "Novice")
        val m = Manos(); v.tic(m, false, 0)
        m.mapaActual = "izlude_in"; m.posicion = 70 to 170
        m.npcs = listOf(Entidad(5002, 6, "Swordman", 62, 170), Entidad(5003, 6, "Swordman", 30, 175), Entidad(5001, 6, "Swordman", 74, 172))
        m.t += 1_000; v.tic(m, false, 0); m.t += 1_000; v.tic(m, false, 0)
        // Camina hacia el de 74,172, no hacia el de 62,170 (el primero de la lista).
        val paso = m.enviados.last { (it[0].toInt() and 0xff) or ((it[1].toInt() and 0xff) shl 8) == TiendaPaquetes.CZ_REQUEST_MOVE2 }
        val (x, _) = TiendaPaquetes.leerPos(Lector(paso, 2))
        assertTrue(x >= 70, "camina hacia 74,172 (x=$x)")
        m.posicion = 73 to 170
        m.t += 3_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        assertTrue(m.lineas.any { "hablo con Swordman (74,172)" in it }, m.lineas.toString())
        v.dialogoTexto(5001, "Você está pronto?"); v.menu(m, 5001, "Sim:Não")
        assertEquals(1, elegidoPara(m, 5001)); assertNull(elegidoPara(m, 5002))
    }

    /** El último paso que mandó (CZ_REQUEST_MOVE2), o null si no caminó. */
    private fun ultimoPaso(m: Manos): Pair<Int, Int>? = m.enviados.lastOrNull { (it[0].toInt() and 0xff) or ((it[1].toInt() and 0xff) shl 8) == TiendaPaquetes.CZ_REQUEST_MOVE2 }
        ?.let { TiendaPaquetes.leerPos(Lector(it, 2)) }

    @Test fun `si solo ve a otro con el nombre del Mestre lejos de su lugar primero camina hasta el lugar`() {
        // Sin clave de viaje llega lejos del Mestre: solo se ve el «Swordman» de 30,175.
        val v = mandado("Swordman", "Mestre dos Espadachins", "izlude_in", null, "Novice")
        val m = Manos(); v.tic(m, false, 0)
        m.mapaActual = "izlude_in"; m.posicion = 32 to 172
        m.npcs = listOf(Entidad(5003, 6, "Swordman", 30, 175))
        m.t += 1_000; v.tic(m, false, 0); m.t += 1_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.NPC, v.fase)
        assertTrue(m.lineas.none { "hablo con" in it }, m.lineas.toString())
        assertEquals(74 to 172, ultimoPaso(m), "camina hacia el lugar de la enciclopedia")
        // Ya cerca del lugar se ve al Mestre (y al de 62,170): le habla a él.
        m.posicion = 72 to 171
        m.npcs = listOf(Entidad(5003, 6, "Swordman", 30, 175), Entidad(5002, 6, "Swordman", 62, 170), Entidad(5001, 6, "Swordman", 74, 172))
        m.t += 3_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        assertTrue(m.lineas.any { "hablo con Swordman (74,172) para ser" in it }, m.lineas.toString())
    }

    @Test fun `si no llega al lugar a los 20 s le habla al que tiene el nombre y si no contesta prueba otro`() {
        val v = mandado("Swordman", "Mestre dos Espadachins", "izlude_in", null, "Novice")
        val m = Manos(); v.tic(m, false, 0)
        m.mapaActual = "izlude_in"; m.posicion = 32 to 172
        m.npcs = listOf(Entidad(5003, 6, "Swordman", 30, 175))
        m.t += 1_000; v.tic(m, false, 0)
        // No avanza (una pared): espera hasta 20 s.
        repeat(6) { m.t += 3_000; v.tic(m, false, 0) }
        assertTrue(m.lineas.none { "hablo con" in it }, m.lineas.toString())
        m.t += 3_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        assertTrue(m.lineas.any { "hablo con Swordman (30,175) (tiene el nombre del Maestro pero no está donde lo pone la enciclopedia, 74,172)" in it }, m.lineas.toString())
        // No contesta en 8 s: no se rinde, busca otro.
        m.t += 9_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.NPC, v.fase)
        assertTrue(m.lineas.any { "Swordman no contestó; pruebo con otro NPC" in it }, m.lineas.toString())
        assertFalse(v.terminado)
    }

    @Test fun `si la enciclopedia lo pone en otro lado le habla al que tiene su nombre y confirma`() {
        // Nadie en 74,172; el Mestre está unas casillas más allá: con su nombre y a la vista del lugar, se le habla y se confía en él.
        val v = mandado("Swordman", "Mestre dos Espadachins", "izlude_in", "mestre-espadachim", "Novice")
        val m = Manos(); v.tic(m, false, 0)
        m.mapaActual = "izlude_in"; m.posicion = 78 to 178
        m.npcs = listOf(Entidad(5009, 6, "Swordman", 80, 180))
        m.t += 1_000; v.tic(m, false, 0); m.t += 1_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        v.dialogoTexto(5009, "Você está pronto?"); v.menu(m, 5009, "Sim:Não")
        assertEquals(1, elegidoPara(m, 5009))
    }

    @Test fun `uno con el nombre del Mestre fuera de su lugar que no cambia la clase no termina la visita prueba el otro`() {
        // Nadie en 74,172 y dos «Swordman» cerca: el más cercano al lugar primero; habla, cierra y la clase no cambia.
        val v = mandado("Swordman", "Mestre dos Espadachins", "izlude_in", "mestre-espadachim", "Novice")
        val m = Manos(); v.tic(m, false, 0)
        m.mapaActual = "izlude_in"; m.posicion = 79 to 167
        m.npcs = listOf(Entidad(5011, 6, "Swordman", 70, 180), Entidad(5012, 6, "Swordman", 80, 165))
        m.t += 1_000; v.tic(m, false, 0); m.t += 1_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        assertTrue(m.lineas.any { "hablo con Swordman (80,165)" in it }, m.lineas.toString())
        v.dialogoTexto(5012, "Bem-vindo à associação dos espadachins."); v.cerrado(m, 5012)
        assertEquals(MandadoDeClase.Fase.CONFIRMAR, v.fase)
        m.t += 21_000; v.tic(m, false, 0)
        assertFalse(v.terminado, m.lineas.toString())
        assertEquals(MandadoDeClase.Fase.NPC, v.fase)
        // El otro: camina hasta él, le habla y confirma.
        m.t += 1_000; v.tic(m, false, 0)
        assertEquals(70 to 180, ultimoPaso(m))
        m.posicion = 71 to 179
        m.t += 3_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        v.dialogoTexto(5011, "Você está pronto?"); v.menu(m, 5011, "Sim:Não")
        assertEquals(1, elegidoPara(m, 5011))
        v.cerrado(m, 5011); m.t += 1_000; v.tic(m, null, 1)
        assertTrue(v.terminado && v.exito)
    }

    @Test fun `con el Mestre en su lugar que no cambia la clase no se pone a probar a los otros que se llaman igual`() {
        val (v, m) = visita()
        m.npcs = m.npcs + Entidad(5002, 6, "Swordman", 62, 170)
        v.dialogoTexto(5001, "Você ainda não pode."); v.cerrado(m, 5001)
        m.t += 21_000; v.tic(m, null, 0)
        assertTrue(v.terminado); assertFalse(v.exito)
        assertTrue(m.lineas.none { "pruebo con otro NPC" in it }, m.lineas.toString())
        assertTrue(m.ids().count { it == TiendaPaquetes.CZ_CONTACTNPC } == 1)
    }

    @Test fun `las segundas clases piden gastar todos los puntos de habilidad`() {
        val tyr = build("cavaleiro-tyr")
        assertFalse(PlanDeClase.pideGastarPuntos(tyr, "Swordman", 39, datos.clases))
        assertTrue(PlanDeClase.pideGastarPuntos(tyr, "Swordman", 40, datos.clases))
        assertFalse(PlanDeClase.pideGastarPuntos(tyr, "Novice", 10, datos.clases)) // al Espadachim no se le pide
        assertFalse(PlanDeClase.pideGastarPuntos(null, "Swordman", 50, datos.clases))
    }
}
