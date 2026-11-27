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
        assertEquals(PasoDeClase.Prueba("prova-espadachim", "Prova de Vocação: Espadachim", "Espadachim"), p)
        // Con una build de Mago, la de Mago.
        assertEquals("prova-mago", (PlanDeClase.decidir(build("bruxo-aoe"), true, "Novice", 10, 12, m, datos.clases) as PasoDeClase.Prueba).id)
        // Sin el Marco todavía, espera.
        assertTrue(PlanDeClase.decidir(tyr, true, "Novice", 10, 12, null, datos.clases) is PasoDeClase.Esperar)
        // Ya en la última clase de su build, nada.
        assertTrue(PlanDeClase.decidir(tyr, true, "Knight", 50, 99, m, datos.clases) is PasoDeClase.Nada)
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

    @Test fun `con un menu que no nombra su clase no elige nada y vuelve a cazar`() {
        val (v, m) = visita()
        v.menu(m, 5001, "Quero ser Mago:Sair")
        assertTrue(v.terminado); assertFalse(v.exito)
        assertTrue(m.ids().none { it == 184 })
        assertEquals(listOf("prt_fild08"), m.vueltas)
        assertTrue(m.lineas.any { "no elegí nada" in it && "Quero ser Mago" in it })
        // Habló pero la clase no cambió: se rinde a los 20 s.
        val (v2, m2) = visita()
        v2.dialogoTexto(5001, "Deseja se tornar um Espadachim?"); v2.menu(m2, 5001, "Sim:Não"); v2.cerrado(m2, 5001)
        m2.t += 21_000; v2.tic(m2, null, 0)
        assertTrue(v2.terminado); assertFalse(v2.exito)
    }
}
