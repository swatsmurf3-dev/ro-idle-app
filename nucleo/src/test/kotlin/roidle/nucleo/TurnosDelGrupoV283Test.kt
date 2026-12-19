package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.283 (Angel: «Necesito que cuando estén en grupo y tengan misiones se ayuden respectivamente, no solo ayuden al líder a hacer las de
 * él»): en el piloto de la principal, lo de cada uno va por turnos. Quien entrega una misión (o un paso de su Historia) pasa detrás de los
 * demás. Antes lo de los acompañantes iba al final de la cola y la principal, que toma misiones sola, siempre tenía otra delante.
 */
class TurnosDelGrupoV283Test {
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"pay_fild04","rotulo":"Payon 04","nivelQueAbre":1,"nivelMedio":20,"monstros":[{"mobId":1002,"nome":"Poring","drops":[909]}]},
        {"mapa":"prt_fild08","rotulo":"Campo 08","nivelQueAbre":1,"nivelMedio":3,"monstros":[{"mobId":1002,"nome":"Poring","drops":[909]}]}]}""")))

    private fun lista(vararg m: String) = LectorDeMisiones.leer("""{"v":1,"missoes":[${m.joinToString(",")}],"execucao":{"maximo":3,"aceitas":[]}}""")!!
    private fun encargo(id: String, aceita: Boolean, estado: String = "em-andamento") =
        """{"id":"$id","titulo":"Encargo $id","estado":"$estado","executavel":true,"aceita":$aceita,"pronta":false,"repetivel":false,
            "objetivos":[{"id":"matar-1002","descricao":"Cazar 20 Poring","progresso":5,"alvo":20,"mapa":"prt_fild08"}],"recompensas":[]}"""

    /** Una misión de un acompañante en el piloto de la principal, como la arma el servicio (con «(de …)» en el nombre). */
    private fun delGrupo(ranura: Int, id: String, quien: String): Mision {
        val caza = PasoPiloto.Cazar(id, Objetivo("matar-1002", "Cazar 20 Poring", 5, 20, "pay_fild04", null, null), "pay_fild04", null, null)
        return MisionesDelGrupo.deCaza(ranura, id, caza, "Encargo $id (de $quien)")
    }

    @Test fun `de quien es cada una`() {
        assertEquals(MisionesDelGrupo.PRINCIPAL, MisionesDelGrupo.dueno("e1"))
        assertEquals(MisionesDelGrupo.PRINCIPAL, MisionesDelGrupo.dueno(PilotoDeMisiones.HISTORIA))
        assertEquals("1", MisionesDelGrupo.dueno("grupo:1:e1"))
        assertEquals("0", MisionesDelGrupo.dueno("grupo:0:historia"))
        // Un id de misión con «:» adentro sigue siendo de la misma ranura.
        assertEquals("2", MisionesDelGrupo.dueno("grupo:2:raro:id"))
    }

    @Test fun `una mision cada uno por turnos`() {
        // La principal tiene tres (las toma sola); Bruma (1) dos y Lumen (2) una: antes iban todas detrás de las de ella.
        val cola = mutableListOf("p2", "p3", "grupo:1:a", "grupo:1:b", "grupo:2:c")
        // La principal entregó «p1» (ya salió): ahora Bruma, Lumen y después ella.
        assertTrue(MisionesDelGrupo.cederTurno(cola, MisionesDelGrupo.PRINCIPAL))
        assertEquals(listOf("grupo:1:a", "grupo:1:b", "grupo:2:c", "p2", "p3"), cola)
        // Bruma entregó la suya: lo que le queda va detrás de la principal.
        cola.remove("grupo:1:a")
        assertTrue(MisionesDelGrupo.cederTurno(cola, "1"))
        assertEquals(listOf("grupo:2:c", "p2", "p3", "grupo:1:b"), cola)
        // Lumen entregó la única que tenía: nada que mover, le toca a la principal.
        cola.remove("grupo:2:c")
        assertFalse(MisionesDelGrupo.cederTurno(cola, "2"))
        assertEquals("p2", cola.first())
        cola.remove("p2")
        assertTrue(MisionesDelGrupo.cederTurno(cola, MisionesDelGrupo.PRINCIPAL))
        assertEquals(listOf("grupo:1:b", "p3"), cola)
    }

    @Test fun `sin nadie mas o ya detras no cambia nada`() {
        val sola = mutableListOf("p1", "p2")
        assertFalse(MisionesDelGrupo.cederTurno(sola, MisionesDelGrupo.PRINCIPAL))
        assertEquals(listOf("p1", "p2"), sola)
        val detras = mutableListOf("grupo:1:a", "p1")
        assertFalse(MisionesDelGrupo.cederTurno(detras, MisionesDelGrupo.PRINCIPAL))
        assertEquals(listOf("grupo:1:a", "p1"), detras)
        assertFalse(MisionesDelGrupo.cederTurno(mutableListOf<String>(), "1"))
    }

    @Test fun `lo que no se mueve se queda en su lugar`() {
        // La prueba de clase va primero y lo de relleno al final: no se mueven con el turno.
        val cola = mutableListOf("prueba", "p1", "grupo:1:a", "jornada")
        val fijas = setOf("prueba", "jornada")
        assertTrue(MisionesDelGrupo.cederTurno(cola, MisionesDelGrupo.PRINCIPAL) { it !in fijas })
        assertEquals(listOf("prueba", "grupo:1:a", "p1", "jornada"), cola)
    }

    @Test fun `el piloto de la principal le da el turno al acompanante al entregar la suya`() {
        val bruma = delGrupo(1, "e9", "Bruma")
        val principal = PilotoDeMisiones().also { it.agregar("e1"); it.agregar("e2"); it.nivelPersonaje = 20 }
        MisionesDelGrupo.insertar(principal.cola, bruma.id)
        assertEquals(listOf("e1", "e2", "grupo:1:e9"), principal.cola.toList())
        // «e1» quedó entregada: antes seguía con «e2» (y con las que tomara sola después); ahora le toca a Bruma.
        val base = lista(encargo("e1", aceita = false, estado = "concluida"), encargo("e2", aceita = true))
        val l = base.copy(misiones = base.misiones + bruma)
        val r = principal.decidir(l, cat, "prt_fild08", ahora = 1_000_000L)
        assertEquals("grupo:1:e9", (r as PasoPiloto.Cazar).mision)
        assertEquals("pay_fild04", r.mapa)
        assertEquals(listOf("grupo:1:e9", "e2"), principal.cola.toList())
        assertEquals("por turnos en el grupo, ahora le toca a «Encargo e9 (de Bruma)».", principal.avisos.poll())
        // La de Bruma quedó hecha (ya no viene): vuelve la de la principal.
        val r2 = principal.decidir(base.copy(misiones = base.misiones.filter { it.id == "e2" }), cat, "prt_fild08", ahora = 1_001_000L)
        assertEquals("e2", (r2 as PasoPiloto.Cazar).mision)
        assertEquals(listOf("e2"), principal.cola.toList())
        assertNull(principal.avisos.poll())
    }

    @Test fun `su prueba de clase y lo de relleno no ceden el lugar`() {
        val bruma = delGrupo(1, "e9", "Bruma")
        val prueba = bruma.copy(id = "prueba", nombre = "Prueba de clase", tipo = "marco")
        val principal = PilotoDeMisiones().also { p ->
            p.agregar("prueba"); p.agregar("e1"); p.agregarSola("jornada", 0L, relleno = true)
        }
        MisionesDelGrupo.insertar(principal.cola, bruma.id)
        // Lo de relleno se hace aparte, cuando lo demás no tiene nada que hacer: dónde quede en la cola no cambia el turno.
        fun firmes() = principal.cola.filter { it !in principal.relleno }
        assertEquals(listOf("prueba", "e1", "grupo:1:e9"), firmes())
        val l = ListaDeMisiones(listOf(prueba, bruma), 3, 0)
        // La principal entregó algo: Bruma pasa delante de «e1», pero la prueba sigue primero (cambiar de clase es lo que más sube).
        assertEquals("«Prueba de clase»", principal.cederTurno(MisionesDelGrupo.PRINCIPAL, l))
        assertEquals(listOf("prueba", "grupo:1:e9", "e1"), firmes())
        assertTrue("jornada" in principal.cola && "jornada" in principal.relleno)
    }

    @Test fun `al entregar un paso de su Historia lo de la principal pasa detras`() {
        val h = PilotoDeMisiones.HISTORIA
        val principal = PilotoDeMisiones().also { it.agregar(h); it.agregar("e1") }
        MisionesDelGrupo.insertar(principal.cola, "grupo:0:historia")
        MisionesDelGrupo.insertar(principal.cola, "grupo:2:e5")
        assertEquals(listOf(h, "grupo:0:historia", "e1", "grupo:2:e5"), principal.cola.toList())
        val paso = PasoPiloto.Cazar(h, Objetivo("c1-p2", "Limpe o campo", 3, 10, "pay_fild04", null, null), "pay_fild04", null, null)
        val suHistoria = MisionesDelGrupo.deCaza(0, h, paso, "Limpe o campo").let { it.copy(nombre = "${it.nombre} (de Arkan)") }
        val l = ListaDeMisiones(listOf(suHistoria, delGrupo(2, "e5", "Lumen")), 3, 0)
        // Lo que toca ahora, en palabras (lo anota el servicio): el paso de la Historia de Arkan.
        assertEquals("«Historia: Limpe o campo (de Arkan)»", principal.cederTurno(MisionesDelGrupo.PRINCIPAL, l))
        assertEquals(listOf("grupo:0:historia", "grupo:2:e5", h, "e1"), principal.cola.toList())
        // Sin nadie más en la cola, no cambia nada.
        val sola = PilotoDeMisiones().also { it.agregar(h); it.agregar("e1") }
        assertNull(sola.cederTurno(MisionesDelGrupo.PRINCIPAL, l))
        assertEquals(listOf(h, "e1"), sola.cola.toList())
    }
}
