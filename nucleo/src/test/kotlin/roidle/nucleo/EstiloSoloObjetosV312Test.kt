package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.312: el estilo de misiones «Só itens» del juego se llama «Solo objetos» en español (el catálogo oficial: «Aventura completa trae
 * la historia junto con el equipamiento, y Solo objetos se queda solo con el equipo y las habilidades»). El aviso del rechazo ya lo
 * decía así; los del piloto, la Historia parada, la Actividad y «Lo que hace la app» seguían con el nombre en portugués.
 */
class EstiloSoloObjetosV312Test {
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"pay_fild04","rotulo":"Payon 04","nivelQueAbre":1,"nivelMedio":20,"monstros":[{"mobId":1002,"nome":"Poring","drops":[909]}]}]}""")))
    private val vacia = ListaDeMisiones(emptyList(), null, 0)

    private fun parada(): Historia {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""")
        e.aplicar("""{"v":1,"tipo":"historia","capitulos":[{"numero":1,"estado":"em-andamento"}],"pausada":true,"atual":{"capitulo":1,"passos":[
            {"numero":2,"id":"c1-p2","tipo":"cacar","titulo":"Limpe o campo","estado":"atual","mapa":"pay_fild04","atual":0,"total":10}]},"vaga":{}}""")
        return e.historia()!!
    }

    private fun comoEnElJuego(texto: String?) {
        assertTrue(texto != null && "«Solo objetos»" in texto && "Só itens" !in texto, "$texto")
    }

    @Test fun `la Historia parada y los avisos del piloto dicen «Solo objetos»`() {
        val h = parada()
        comoEnElJuego(h.espera)
        val p = PilotoDeMisiones().also { it.agregar(PilotoDeMisiones.HISTORIA) }
        val t = 1_000_000L
        assertEquals(PasoPiloto.EstiloAventura, p.decidir(vacia, cat, null, h, ahora = t))
        p.estiloPedido(t)
        // Recién pedido, espera al servidor.
        comoEnElJuego((p.decidir(vacia, cat, null, h, ahora = t + 30_000L) as PasoPiloto.Esperar).texto)
        // Pedido tres veces sin efecto: te dice que lo cambies tú.
        p.estiloPedido(t + 100_000L); p.estiloPedido(t + 200_000L)
        comoEnElJuego((p.decidir(vacia, cat, null, h, ahora = t + 300_000L) as PasoPiloto.Esperar).texto)
        // El rechazo del servidor ya lo decía así, y se sigue reconociendo como del estilo.
        assertTrue(PilotoDeMisiones.porElEstilo(Textos.rechazo("pausada")))
        assertTrue(PilotoDeMisiones.porElEstilo(h.espera))
    }

    @Test fun `ningún texto de la app dice «Só itens»`() {
        // Lo que manda el servidor (en portugués) se compara aparte (`PilotoDeMisiones.porElEstilo`); aquí, lo que escribe la app.
        // La caza vive en caza/ desde la v1.310 (lo que era ServicioCaza).
        val raices = listOf(java.io.File("src/main/kotlin"), java.io.File("../app/src/main/java"), java.io.File("../caza/src/main/kotlin"))
        raices.forEach { assertTrue(it.isDirectory, "no encuentro ${it.absolutePath}") }
        val malos = raices.flatMap { r -> r.walkTopDown().filter { it.extension == "kt" }.toList() }.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, l ->
                val t = l.trimStart()
                if ("Só itens" in l && !t.startsWith("//") && !t.startsWith("*") && !t.startsWith("/*")) "${f.name}:${i + 1}" else null
            }
        }
        assertEquals(emptyList(), malos)
    }
}
