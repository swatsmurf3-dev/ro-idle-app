package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * v1.264: la Historia y las misiones de cada acompañante se hacen con todo el grupo. Su piloto acepta, entrega y abre las escenas; lo que
 * hay que cazar lo lleva el piloto de la principal como una misión suya («grupo:ranura:id»), y el grupo va junto a ese mapa.
 */
class MisionesDelGrupoV264Test {
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"pay_fild04","rotulo":"Payon 04","nivelQueAbre":1,"nivelMedio":20,"monstros":[{"mobId":1002,"nome":"Poring","drops":[909]}]},
        {"mapa":"prt_fild08","rotulo":"Campo 08","nivelQueAbre":1,"nivelMedio":3,"monstros":[{"mobId":1002,"nome":"Poring","drops":[909]}]}]}""")))
    private val capitulos = """"capitulos":[{"numero":1,"estado":"em-andamento"}]"""
    private val vacia = ListaDeMisiones(emptyList(), null, 0)

    private fun historia(paso: String) = LectorDeHistoria.historia(JSONObject("""{"v":1,"tipo":"historia",$capitulos,"atual":{"capitulo":1,"passos":[$paso]},"vaga":{}}"""))!!
    private val deCazar = """{"numero":2,"id":"c1-p2","tipo":"cacar","titulo":"Limpe o campo","estado":"atual","mapa":"pay_fild04","atual":3,"total":10}"""
    private val deAceptar = """{"numero":3,"id":"c1-p3","tipo":"missao","titulo":"Entregue o pacote","estado":"atual","acao":"aceitar"}"""

    private fun lista(vararg m: String) = LectorDeMisiones.leer("""{"v":1,"missoes":[${m.joinToString(",")}],"execucao":{"maximo":3,"aceitas":[]}}""")!!
    private fun encargo(id: String, aceita: Boolean, pronta: Boolean = false, estado: String = "em-andamento") =
        """{"id":"$id","titulo":"Encargo $id","estado":"$estado","executavel":true,"aceita":$aceita,"pronta":$pronta,"repetivel":false,
            "objetivos":[{"id":"matar-1002","descricao":"Cazar 20 Poring","progresso":5,"alvo":20,"mapa":"prt_fild08"}],"recompensas":[]}"""

    @Test fun `el paso de cazar de su Historia es una mision de la principal que caza el grupo`() {
        val suyo = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA) }
        val caza = suyo.decidirCada(vacia, cat, "prt_fild08", historia(deCazar)).single().second as PasoPiloto.Cazar
        assertEquals("pay_fild04", caza.mapa)
        val m = MisionesDelGrupo.deCaza(1, PilotoDeMisiones.HISTORIA, caza, "Limpe o campo")
        assertEquals("grupo:1:historia", m.id)
        assertEquals(MisionesDelGrupo.HISTORIA, m.tipo)
        assertEquals("Historia: Limpe o campo", m.nombre)
        // El piloto de la principal lo caza con el grupo en su mapa.
        val principal = PilotoDeMisiones().also { it.agregar(m.id); it.nivelPersonaje = 20 }
        val r = principal.decidir(ListaDeMisiones(listOf(m), 3, 0), cat, "prt_fild08", ahora = 1_000_000L) as PasoPiloto.Cazar
        assertEquals("grupo:1:historia", r.mision)
        assertEquals("pay_fild04", r.mapa)
        assertEquals("3/10", r.objetivo.progreso())
    }

    @Test fun `un paso de su Historia que es una mision de la lista va como su Historia`() {
        // El paso c1-p4 es la misión «c1-p4» de su lista: su piloto la caza con ese id, pero en la cola es su Historia.
        val paso = """{"numero":4,"id":"c1-p4","tipo":"missao","titulo":"Cace os lobos","estado":"atual"}"""
        val suLista = lista(encargo("c1-p4", aceita = true))
        val suyo = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA) }
        val (de, caza) = suyo.decidirCada(suLista, cat, "prt_fild08", historia(paso)).single()
        assertEquals(PilotoDeMisiones.HISTORIA, de)
        assertEquals("c1-p4", (caza as PasoPiloto.Cazar).mision)
        val m = MisionesDelGrupo.deCaza(2, de, caza, "Cace os lobos")
        assertEquals("grupo:2:historia", m.id)
        assertEquals(MisionesDelGrupo.HISTORIA, m.tipo)
        assertEquals("Historia: Cace os lobos", m.nombre)
    }

    @Test fun `lo que pide juntar no lo compra la principal ni cuenta su mochila`() {
        val juntar = PasoPiloto.Cazar("encargo", Objetivo("coletar-909", "Entregar 3 Jellopy", 0, 3, "prt_fild08", "Campo 08", 909), "prt_fild08", emptyList(), 909)
        val m = MisionesDelGrupo.deCaza(0, "encargo", juntar, "Encargo")
        val principal = PilotoDeMisiones().also { p ->
            p.agregar(m.id); p.nivelPersonaje = 20; p.zenyLibre = 1_000_000
            p.tiendas = listOf(Tienda("t", "Tienda", "Loja", "prontera", 150, 150, mapOf(909 to 10)))
            // La principal tiene 50 Jellopy: no son de él.
            p.enMochila = { if (it == 909) 50 else 0 }
        }
        val r = principal.decidir(ListaDeMisiones(listOf(m), 3, 0), cat, "prontera", ahora = 1_000_000L)
        assertTrue(r is PasoPiloto.Cazar && r.mapa == "prt_fild08" && r.itemId == 909, "$r")
    }

    @Test fun `su piloto hace a la vez lo que no es cazar`() {
        // La Historia en un paso de cazar (lo caza el grupo) y un encargo listo: lo entrega él mientras tanto.
        val suyo = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA); it.agregar("e1") }
        val pasos = suyo.decidirCada(lista(encargo("e1", aceita = true, pronta = true)), cat, "prt_fild08", historia(deCazar))
        assertTrue(pasos[0].second is PasoPiloto.Cazar)
        assertEquals("e1" to PasoPiloto.Entregar("e1"), pasos[1])
        // La Historia que pide aceptar un paso: lo acepta él.
        val otro = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA) }
        assertEquals(PasoPiloto.AccionHistoria("aceitar", "c1-p3", "Entregue o pacote"), otro.decidirCada(vacia, cat, null, historia(deAceptar)).single().second)
    }

    @Test fun `al terminar su paso de cazar la mision del grupo sale enseguida de la cola de la principal`() {
        val caza = PasoPiloto.Cazar(PilotoDeMisiones.HISTORIA, Objetivo("c1-p2", "Limpe o campo", 3, 10, "pay_fild04", null, null), "pay_fild04", null, null)
        val m = MisionesDelGrupo.deCaza(1, PilotoDeMisiones.HISTORIA, caza, "Limpe o campo")
        val principal = PilotoDeMisiones().also { it.agregar(m.id); it.agregar("propia") }
        val propia = lista(encargo("propia", aceita = true))
        // Ya no viene (su paso cambió): no se espera el minuto de una lista a medias.
        val r = principal.decidir(propia, cat, "prt_fild08", ahora = 1_000_000L)
        assertEquals("propia", (r as PasoPiloto.Cazar).mision)
        assertEquals(listOf("propia"), principal.cola.toList())
    }

    @Test fun `su cola sigue a la de la principal`() {
        val suLista = lista(encargo("e1", aceita = false, estado = "disponivel"), encargo("e2", aceita = true), encargo("e3", aceita = false, estado = "bloqueada"))
        val auto = { id: String -> id.startsWith("eden-") || id.startsWith("grupo:") }
        // La Historia y lo que eligió para la principal que él también puede hacer (no lo bloqueado ni lo automático de ella).
        val c = MisionesDelGrupo.sincronizar(listOf(PilotoDeMisiones.HISTORIA, "e1", "e3", "eden-1", "grupo:0:historia", "x"), suLista, emptyList(), emptySet(), automatica = auto)
        assertEquals(listOf(PilotoDeMisiones.HISTORIA, "e1"), c.agregar)
        assertEquals(emptyList(), c.quitar)
        // La principal deja la Historia y e1 (que él no aceptó todavía): salen. e2, que ya aceptó, sigue aunque ella la entregó.
        val d = MisionesDelGrupo.sincronizar(emptyList(), suLista, listOf(PilotoDeMisiones.HISTORIA, "e1", "e2", "propia"),
            setOf(PilotoDeMisiones.HISTORIA, "e1", "e2"), automatica = auto)
        assertEquals(emptyList(), d.agregar)
        assertEquals(listOf(PilotoDeMisiones.HISTORIA, "e1"), d.quitar)
        // Lo que pusiste tú para él («propia», no espejada) no se toca.
        assertTrue("propia" !in d.quitar)
        // La principal llegó al fin de las Crónicas (su piloto la quitó por eso): la Historia de él sigue.
        val e = MisionesDelGrupo.sincronizar(emptyList(), suLista, listOf(PilotoDeMisiones.HISTORIA, "e1"), setOf(PilotoDeMisiones.HISTORIA, "e1"),
            historiaTerminada = true, automatica = auto)
        assertEquals(listOf("e1"), e.quitar)
    }

    @Test fun `las del grupo no piden vaga`() {
        val caza = PasoPiloto.Cazar("e1", Objetivo("matar-1002", "Cazar 20 Poring", 5, 20, "prt_fild08", null, null), "prt_fild08", null, null)
        val m = MisionesDelGrupo.deCaza(0, "e1", caza, "Encargo e1")
        assertFalse(ListaDeMisiones(emptyList(), 1, 3).sinVagaPara(m))
    }

    @Test fun `cada una va detras de la misma de la principal`() {
        val cola = mutableListOf("prueba", PilotoDeMisiones.HISTORIA, "e1", "eden-1")
        MisionesDelGrupo.insertar(cola, "grupo:0:historia")
        MisionesDelGrupo.insertar(cola, "grupo:1:e1")
        MisionesDelGrupo.insertar(cola, "grupo:1:historia")
        MisionesDelGrupo.insertar(cola, "grupo:0:e1")
        // Lo que ella no tiene, al final; lo que ya está no se repite.
        MisionesDelGrupo.insertar(cola, "grupo:0:solo-suya")
        MisionesDelGrupo.insertar(cola, "grupo:0:historia")
        assertEquals(listOf("prueba", PilotoDeMisiones.HISTORIA, "grupo:0:historia", "grupo:1:historia", "e1", "grupo:1:e1", "grupo:0:e1", "eden-1",
            "grupo:0:solo-suya"), cola)
    }

    @Test fun `la Historia va por turnos un paso cada uno`() {
        val h = PilotoDeMisiones.HISTORIA
        val cola = mutableListOf(h, "e1")
        MisionesDelGrupo.insertar(cola, "grupo:0:historia")
        MisionesDelGrupo.insertar(cola, "grupo:1:historia")
        assertEquals(listOf(h, "grupo:0:historia", "grupo:1:historia", "e1"), cola)
        // La principal recibió su paso: les toca a ellos (desde la v1.283, con [MisionesDelGrupo.cederTurno], lo de todos).
        assertTrue(MisionesDelGrupo.cederTurno(cola, MisionesDelGrupo.PRINCIPAL))
        assertEquals(listOf("grupo:0:historia", "grupo:1:historia", h, "e1"), cola)
        // El de 0 terminó su paso (sale) y vuelve con el siguiente: detrás del de ella.
        cola.remove("grupo:0:historia"); MisionesDelGrupo.insertar(cola, "grupo:0:historia")
        assertEquals(listOf("grupo:1:historia", h, "grupo:0:historia", "e1"), cola)
        cola.remove("grupo:1:historia"); MisionesDelGrupo.insertar(cola, "grupo:1:historia")
        // Otra vez el de ella primero.
        assertEquals(listOf(h, "grupo:0:historia", "grupo:1:historia", "e1"), cola)
        // Sin las de ellos (o ya detrás), no cambia nada.
        val sola = mutableListOf("grupo:0:historia", h)
        assertFalse(MisionesDelGrupo.cederTurno(sola, MisionesDelGrupo.PRINCIPAL))
        assertFalse(MisionesDelGrupo.cederTurno(mutableListOf(h, "e1"), MisionesDelGrupo.PRINCIPAL))
    }
}
