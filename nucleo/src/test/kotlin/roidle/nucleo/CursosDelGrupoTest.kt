package roidle.nucleo

import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.216: el curso del Eden de un acompañante que pide algo de una tienda (la Salsa Dulce de Ingredientes, en Comodo) lo compra él, con su
 * mochila y su zeny (antes el piloto esperaba para siempre «no encuentro un mapa… que abra para todo el grupo»), y el objeto de un
 * «Entregar N …» del Eden sale del texto: el curso no trae su id y sin él ni la principal lo compraba.
 */
class CursosDelGrupoTest {
    private val datos = DatosDelJuego.delRecurso()
    private val tr = TraducirServidor(datos)
    private val probAntes = PilotoDeMisiones.probabilidadDeDrop

    @Before fun sinProbabilidad() { PilotoDeMisiones.probabilidadDeDrop = null }
    @After fun devolver() { PilotoDeMisiones.probabilidadDeDrop = probAntes }

    // Siroma (1776) en la Mazmorra de Hielo 01: suelta el Cubo de Hielo (7066).
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[{"mapa":"ice_dun01","rotulo":"Mazmorra de Hielo 01","nivelQueAbre":60,
        "nivelMedio":70,"monstros":[{"mobId":1776,"nome":"Siroma","drops":[7066]}]}]}""")))

    /** El curso «Mazmorra de Hielo» como lo manda el servidor (cada objetivo solo con su texto) y ya traducido por la app. */
    private fun curso(salsa: Int = 0, leche: Int = 1) = tr.misiones(LectorDeMisiones.leer(EstadoMisionesV2().also { e ->
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        e.aplicar("""{"v":1,"tipo":"eden","nivel":95,"vagas":{"usadas":1,"max":1},"graus":[{"grau":4,"cursos":[
            {"id":"eden-eq-4-gelo","nome":"Masmorra de Gelo","estado":"em-andamento","objetivos":[
             {"id":"o1","descricao":"Caçar 60 Siroma","mob":1776,"mapa":"ice_dun01","progresso":60,"alvo":60},
             {"id":"o2","descricao":"Entregar 30 Cubo de Gelo","progresso":30,"alvo":30},
             {"id":"o3","descricao":"Entregar 1 Molho Doce (compre na loja Ingredientes, em Comodo)","progresso":$salsa,"alvo":1},
             {"id":"o4","descricao":"Entregar 1 Leite","progresso":$leche,"alvo":1}]}]}]}""")
    }.comoLista())!!)

    /** El mismo curso como lo pone el servicio en la cola de la principal cuando es del acompañante de la ranura 0. */
    private fun delGrupo(l: ListaDeMisiones, tipo: String = "eden-grupo") = ListaDeMisiones(l.misiones.map { m ->
        m.copy(id = "grupo:0:${m.id}", nombre = "${m.nombre} (de SarenixX)", tipo = tipo, armas = emptyList(), aceptada = true, lista = false,
            estado = "em-andamento")
    }, 3, 1)

    private val ID = "grupo:0:eden-eq-4-gelo"

    /** El piloto de la principal: [suya] es la mochila de la principal; [bolsa], la del acompañante de la ranura 0. */
    private fun piloto(id: String, bolsa: PilotoDeMisiones.Bolsa?, suya: Map<Int, Int> = emptyMap()) = PilotoDeMisiones().also { p ->
        p.agregar(id); p.tiendas = datos.tiendas; p.zenyLibre = 100_000; p.enMochila = { suya[it] ?: 0 }; p.nivelPersonaje = 95
        p.bolsaDelGrupo = { r -> if (r == 0) bolsa else null }
    }

    @Test
    fun `el objeto de un Entregar del Eden sale del texto del servidor`() {
        val o = curso().misiones.single().objetivos
        assertEquals(listOf(null, 7066, 7453, 519), o.map { it.itemId })
        // Como sale en Misiones (el texto traducido no cambia; desde la v1.242, como en el juego en español).
        assertEquals("Entregar 1 Salsa dulce (se compra en la tienda Ingredientes, en Comodo)", o[2].texto)
        assertEquals(7453, tr.objetoDelTexto("Entregar 1 Molho Doce (compre na loja Ingredientes, em Comodo)"))
        assertEquals(909, tr.objetoDelTexto("Junte e entregue 10 Jellopy."))
        assertEquals(7066, tr.objetoDelTexto("Entregar 30× Cubo de Gelo"))
        assertEquals(7066, tr.objetoDelTexto("Traga 5 Cubo de Gelo para o Mestre"))
        assertNull(tr.objetoDelTexto("Caçar 60 Siroma"))
        assertNull(tr.objetoDelTexto("Entregar o pacote ao Mestre"))
        // El que ya trae su id lo conserva.
        val conId = ListaDeMisiones(listOf(Mision("m", "M", "", "", "em-andamento", true, false, true, false, 0, "", null,
            listOf(Objetivo("coletar-909", "Entregar 1 Molho Doce", 0, 1, null, null, 909)), emptyList())), 3, 1)
        assertEquals(909, tr.misiones(conId).misiones.single().objetivos.single().itemId)
    }

    @Test
    fun `el curso propio de la principal compra la Salsa en Comodo`() {
        val c = piloto("eden-eq-4-gelo", null).decidir(curso(), cat, "ice_dun01") as PasoPiloto.Comprar
        assertEquals("comodo", c.tienda.mapa)
        assertEquals(listOf(7453 to 1), c.compras.map { it.itemId to it.cantidad })
    }

    @Test
    fun `el curso del acompanante lo compra el con su mochila y su zeny`() {
        // La principal tiene una Salsa: no cuenta para el curso del acompañante (el servidor la cuenta en la mochila de él).
        val c = piloto(ID, PilotoDeMisiones.Bolsa({ 0 }, 5_000), suya = mapOf(7453 to 1)).decidir(delGrupo(curso()), cat, "ice_dun01") as PasoPiloto.Comprar
        assertEquals(ID, c.mision); assertEquals(0, PilotoDeMisiones.ranuraDelGrupo(c.mision))
        assertEquals("comodo", c.tienda.mapa)
        assertEquals(listOf(7453 to 1), c.compras.map { it.itemId to it.cantidad }); assertEquals(0, c.compras[0].tengo)
    }

    @Test
    fun `con la Salsa en su mochila el curso espera que el servidor lo marque listo`() {
        val p = piloto(ID, PilotoDeMisiones.Bolsa({ if (it == 7453) 1 else 0 }, 5_000))
        val e = p.decidir(delGrupo(curso()), cat, "ice_dun01") as PasoPiloto.Esperar
        assertTrue("objetivos cumplidos" in e.texto, e.texto)
    }

    @Test
    fun `sin zeny para la Salsa junta zeny y lo dice de el`() {
        val e = piloto(ID, PilotoDeMisiones.Bolsa({ 0 }, 300)).decidir(delGrupo(curso()), cat, "ice_dun01") as PasoPiloto.Esperar
        assertTrue("Ingredientes" in e.texto && "tiene 300 z libres sobre su reserva" in e.texto, e.texto)
    }

    @Test
    fun `sin saber su mochila no compra y no dice que falta un mapa`() {
        val e = piloto(ID, null, suya = mapOf(7453 to 1)).decidir(delGrupo(curso()), cat, "ice_dun01") as PasoPiloto.Esperar
        assertTrue("se compra en Ingredientes" in e.texto && "no encuentro un mapa" !in e.texto, e.texto)
    }

    @Test
    fun `dos compras que no suman la dejan un rato con el porque`() {
        val p = piloto(ID, PilotoDeMisiones.Bolsa({ 0 }, 5_000))
        p.compraFallida(ID, 7453, 1_000L); p.compraFallida(ID, 7453, 2_000L)
        val e = p.decidir(delGrupo(curso()), cat, "ice_dun01", ahora = 3_000L) as PasoPiloto.Esperar
        assertTrue("no pude comprar" in e.texto, e.texto)
    }

    @Test
    fun `la prueba de clase del acompanante la compra su propio piloto`() {
        val p = piloto("grupo:0:eden-eq-4-gelo", PilotoDeMisiones.Bolsa({ 0 }, 5_000))
        val e = p.decidir(delGrupo(curso(), tipo = "prueba-grupo"), cat, "ice_dun01") as PasoPiloto.Esperar
        assertTrue("lo compra él con su prueba" in e.texto, e.texto)
    }

    @Test
    fun `lo que nadie vende ni cae se pide en su mochila`() {
        // La Leche no la vende ninguna tienda y en este catálogo no cae: el curso del acompañante avisa qué falta (antes: «no encuentro un mapa…»).
        val paso = piloto(ID, PilotoDeMisiones.Bolsa({ if (it == 7453) 1 else 0 }, 5_000)).decidir(delGrupo(curso(leche = 0)), cat, "ice_dun01")
        assertTrue(paso is PasoPiloto.Npc && "Ponlo en su mochila" in paso.texto, paso.toString())
    }
}
