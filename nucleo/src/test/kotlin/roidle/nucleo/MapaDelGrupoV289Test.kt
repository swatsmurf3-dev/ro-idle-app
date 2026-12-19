package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.289: lo que el piloto de misiones tomó solo en un mapa que no abre para el de menor nivel del grupo (lo tomó mientras ese no contaba: lo
 * jugabas a mano o estaba desconectado) ya no retiene al líder ahí. La Jornada de ese mapa sale de la cola y el plan elige un mapa que abre
 * para todos; lo demás espera sin el turno (no los 2 min por misión de [PilotoDeMisiones.ESPERA_MAX]) y no se acepta. Antes el líder seguía
 * en ese mapa sin el apoyo, que cazaba aparte porque no entraba, y moría sin curas.
 */
class MapaDelGrupoV289Test {
    // Bosque de Payon (10) abre en el 40: Nereid (solo vive ahí), Greatest General y Dokebi. Cueva de Payon (4) abre en el 37:
    // Greatest General y Dokebi. Mazmorra de los Orcos (F2) abre en el 31: Orc Zombie y Orc Skeleton.
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"prt_fild08","rotulo":"Campo de Prontera 08","nivelQueAbre":1,"nivelMedio":5,"monstros":[{"mobId":1002,"nome":"Poring","drops":[909]}]},
        {"mapa":"orcsdun02","rotulo":"Mazmorra de los Orcos (F2)","nivelQueAbre":31,"nivelMedio":35,"monstros":[
          {"mobId":1153,"nome":"Orc Zombie","drops":[]},{"mobId":1152,"nome":"Orc Skeleton","drops":[]}]},
        {"mapa":"pay_dun04","rotulo":"Cueva de Payon (4)","nivelQueAbre":37,"nivelMedio":40,"monstros":[
          {"mobId":1277,"nome":"Greatest General","drops":[]},{"mobId":1110,"nome":"Dokebi","drops":[]}]},
        {"mapa":"pay_fild10","rotulo":"Bosque de Payon (10)","nivelQueAbre":40,"nivelMedio":38,"monstros":[
          {"mobId":1255,"nome":"Nereid","drops":[]},{"mobId":1277,"nome":"Greatest General","drops":[]},{"mobId":1110,"nome":"Dokebi","drops":[]}]}]}""")))

    private fun carta(id: String, mapa: String, rotulo: String, mob: Int, nombre: String, alvo: Int) =
        """{"id":"$id","origem":"jornada","estado":"disponivel","titulo":"$nombre","mapa":"$mapa","mapaRotulo":"$rotulo","objetivos":[{"id":"matar-$mob","progresso":0,"alvo":$alvo}]}"""

    private val jn = carta("j-n", "pay_fild10", "Bosque de Payon (10)", 1255, "Nereids del bosque", 30)
    private val jg = carta("j-g", "pay_fild10", "Bosque de Payon (10)", 1277, "Greatest Generals del bosque", 30)
    private val jo = carta("j-o", "orcsdun02", "Mazmorra de los Orcos (F2)", 1153, "Orc Zombies", 40)

    private fun quadro(vararg c: String, vagas: String = """{"usadas":0,"max":3}""") =
        """{"v":1,"tipo":"quadro","faixa":"36-45","vagas":$vagas,"missoes":[${c.joinToString(",")}]}"""

    private fun lista(jornada: List<String> = emptyList(), quadro: String? = null): ListaDeMisiones {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[],"execucao":{"maximo":3,"aceitas":[]}}""")
        if (jornada.isNotEmpty()) e.aplicar("""{"v":1,"tipo":"especiais","parte":1,"partes":1,"completo":true,"jornada":{"cartoes":[${jornada.joinToString(",")}],""" +
            """"concluidas":3,"total":200,"desbloqueada":true},"armas":[]}""")
        quadro?.let { e.aplicar(it) }
        return LectorDeMisiones.leer(e.comoLista())!!
    }

    private fun quien(mapa: String?, nivel: Int) = PlanDeMisiones.Quien(nivel, cat, mapaActual = mapa)

    private val t0 = 10_000_000L

    @Test
    fun `la Jornada de un mapa que no abre para el de menor nivel sale de la cola enseguida y sigue en uno que abre para todos`() {
        val l = lista(listOf(jn, jg, jo))
        // Sin el apoyo (lo jugabas a mano): nivel 45, la Jornada del mapa de más nivel que abre, la Bosque de Payon (10).
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 45 }
        PlanDeMisiones.tomar(l, null, p, quien("payon", 45), t0).forEach { assertTrue(p.agregarSola(it.id, t0, it.relleno)) }
        assertEquals(listOf("j-n", "j-g"), p.cola.toList())
        assertEquals("pay_fild10", (p.decidir(l, cat, "payon", ahora = t0) as PasoPiloto.Cazar).mapa)
        assertTrue(p.activo)
        // Vuelve el apoyo con el nivel 39 y ese mapa abre en el 40: sale de la cola ya, sin esperar 2 min por misión (el líder seguía ahí
        // sin el apoyo) y lo dice una vez.
        p.nivelPersonaje = 39; p.elDeMenorNivel = "Bruma"
        assertEquals(PasoPiloto.Listo, p.decidir(l, cat, "pay_fild10", ahora = t0 + 30_000))
        assertTrue(p.cola.isEmpty()); assertFalse(p.activo); assertFalse(p.ocupado)
        assertEquals("la Jornada en Bosque de Payon (10) abre en el nivel 40 y Bruma tiene 39: la dejo por ahora (2 misiones) y sigo en un mapa " +
            "que abra para todos.", p.avisos.poll())
        assertNull(p.avisos.poll())
        // El plan elige un mapa que abre para todos (la Mazmorra de los Orcos, F2) y el piloto caza ahí.
        val t = PlanDeMisiones.tomar(l, null, p, quien("pay_fild10", 39), t0 + 45_000)
        assertEquals(listOf("j-o"), t.map { it.id })
        t.forEach { assertTrue(p.agregarSola(it.id, t0 + 45_000, it.relleno)) }
        assertEquals("orcsdun02", (p.decidir(l, cat, "pay_fild10", ahora = t0 + 60_000) as PasoPiloto.Cazar).mapa)
        assertTrue(p.activo)
        // Sin saber quién limita el nivel, lo dice sin nombre.
        val q = PilotoDeMisiones().also { it.nivelPersonaje = 45 }
        PlanDeMisiones.tomar(l, null, q, quien("payon", 45), t0).forEach { q.agregarSola(it.id, t0, it.relleno) }
        q.nivelPersonaje = 39
        assertEquals(PasoPiloto.Listo, q.decidir(l, cat, "pay_fild10", ahora = t0))
        assertEquals("la Jornada en Bosque de Payon (10) abre en el nivel 40 (el de menor nivel tiene 39): la dejo por ahora (2 misiones) y sigo " +
            "en un mapa que abra para todos.", q.avisos.poll())
    }

    @Test
    fun `la Jornada que elegiste tu espera su mapa sin frenar a lo demas`() {
        val l = lista(listOf(jn, jo), quadro("""{"id":9,"estado":"em-curso","alvoNome":"Orc Zombie","mobId":1153,"atual":0,"total":40,"mapa":"orcsdun02"}"""))
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 39; it.elDeMenorNivel = "Bruma"; it.agregarPorTi("j-n"); it.agregarPorTi("quadro-9") }
        // No sale de la cola (la pusiste tú), pero tampoco guarda el turno: le toca enseguida al contrato.
        assertEquals("quadro-9", (p.decidir(l, cat, "payon", ahora = t0) as PasoPiloto.Cazar).mision)
        assertEquals(listOf("quadro-9", "j-n"), p.cola.toList())
        val q = PilotoDeMisiones().also { it.nivelPersonaje = 39; it.elDeMenorNivel = "Bruma"; it.agregarPorTi("j-n") }
        assertEquals(PasoPiloto.Esperar("«Nereids del bosque»: Bosque de Payon (10) abre en el nivel 40 y Bruma tiene 39; solo cuentan los que caces ahí.",
            sinTurno = true), q.decidir(l, cat, "payon", ahora = t0))
        assertEquals(listOf("j-n"), q.cola.toList())
        assertFalse(q.ocupado); assertFalse(q.activo); assertTrue(q.soloEspera)
    }

    private val nereidas = """{"id":8,"estado":"em-curso","alvoNome":"Nereid","mobId":1255,"atual":4,"total":30,"mapa":"pay_fild10"}"""
    private val zombies = """{"id":9,"estado":"em-curso","alvoNome":"Orc Zombie","mobId":1153,"atual":0,"total":40,"mapa":"orcsdun02"}"""
    private val guardianes = """{"id":10,"estado":"em-curso","alvoNome":"Greatest General","mobId":1277,"atual":0,"total":20,"mapa":"pay_fild10"}"""

    @Test
    fun `lo que tomo solo y no se puede cazar con todo el grupo espera sin el turno`() {
        val l = lista(quadro = quadro(nereidas, zombies, guardianes, vagas = """{"usadas":3,"max":3}"""))
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 39; it.elDeMenorNivel = "Bruma" }
        listOf("quadro-8", "quadro-9").forEach { assertTrue(p.agregarSola(it, t0)) }
        // Los Nereid solo viven en la Bosque de Payon (10), que abre en el 40: le toca enseguida a lo siguiente (antes, 2 min ahí con el turno).
        val c = p.decidir(l, cat, "payon", ahora = t0) as PasoPiloto.Cazar
        assertEquals("quadro-9", c.mision); assertEquals("orcsdun02", c.mapa)
        assertEquals(listOf("quadro-9", "quadro-8"), p.cola.toList())
        assertTrue(p.ocupado)
        // Sola en la cola: espera y lo dice, sin frenar al autopiloto, al pase ni al equipo.
        val q = PilotoDeMisiones().also { it.nivelPersonaje = 39; it.elDeMenorNivel = "Bruma"; it.agregarSola("quadro-8", t0) }
        assertEquals(PasoPiloto.Esperar("«Cazar 30× Nereid»: Bosque de Payon (10) abre en el nivel 40 y Bruma tiene 39; la sigo cuando abra para todos.",
            sinTurno = true), q.decidir(l, cat, "payon", ahora = t0))
        assertFalse(q.ocupado); assertFalse(q.activo); assertTrue(q.soloEspera)
        assertEquals(listOf("quadro-8"), q.cola.toList())
        // Con el nivel para todos (el apoyo se fue o subió), a su mapa.
        q.nivelPersonaje = 45; q.elDeMenorNivel = null
        assertEquals("pay_fild10", (q.decidir(l, cat, "payon", ahora = t0 + 1) as PasoPiloto.Cazar).mapa)
        assertTrue(q.ocupado)
        // Los Greatest General también viven en la Cueva de Payon (4), que abre en el 37: se cazan ahí, como antes.
        val g = PilotoDeMisiones().also { it.nivelPersonaje = 39; it.agregarSola("quadro-10", t0) }
        assertEquals("pay_dun04", (g.decidir(l, cat, "payon", ahora = t0) as PasoPiloto.Cazar).mapa)
        // Lo que elegiste tú («Hacer») va a su mapa, como antes.
        val r = PilotoDeMisiones().also { it.nivelPersonaje = 39; it.agregarPorTi("quadro-8") }
        assertEquals("pay_fild10", (r.decidir(l, cat, "payon", ahora = t0) as PasoPiloto.Cazar).mapa)
        assertTrue(r.ocupado)
    }

    private val nuevoNereid = """{"id":11,"estado":"oferecida","acao":"aceitar","alvoNome":"Nereid","mobId":1255,"total":30,"mapa":"pay_fild10"}"""
    private val nuevoGuardian = """{"id":12,"estado":"oferecida","acao":"aceitar","alvoNome":"Greatest General","mobId":1277,"total":20,"mapa":"pay_fild10"}"""

    @Test
    fun `lo que tomo solo no lo acepta mientras su mapa no abra para todos y el plan lo suelta`() {
        val l = lista(quadro = quadro(nuevoNereid, nuevoGuardian))
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 39 }
        listOf("quadro-11", "quadro-12").forEach { assertTrue(p.agregarSola(it, t0)) }
        // La de los Nereid espera sin el turno (aceptada, ocupaba su vaga sin poder hacerse); la de los Greatest General se acepta enseguida
        // (viven también en la Cueva de Payon (4)).
        assertEquals(PasoPiloto.Aceptar("quadro-12"), p.decidir(l, cat, "payon", ahora = t0))
        val q = PilotoDeMisiones().also { it.nivelPersonaje = 39; it.agregarSola("quadro-11", t0) }
        val e = q.decidir(l, cat, "payon", ahora = t0) as PasoPiloto.Esperar
        assertEquals("«Cazar 30× Nereid»: Bosque de Payon (10) abre en el nivel 40 (el de menor nivel tiene 39); no la acepto hasta que abra para todos.", e.texto)
        assertTrue(e.sinTurno); assertFalse(q.ocupado)
        // Con «Hacer» se acepta, como antes.
        q.agregarPorTi("quadro-11")
        assertEquals(PasoPiloto.Aceptar("quadro-11"), q.decidir(l, cat, "payon", ahora = t0))
        // El plan, con el nivel de ahora, suelta la de los Nereid (sin el nivel, como antes, no) y no la vuelve a tomar hasta que abra. La de
        // los Greatest General sigue: el piloto la caza en la Cueva.
        val r = PilotoDeMisiones().also { it.agregarSola("quadro-11", t0); it.agregarSola("quadro-12", t0) }
        assertEquals(emptyList(), PlanDeMisiones.soltar(l, null, r))
        assertEquals(listOf("quadro-11"), PlanDeMisiones.soltar(l, null, r, quien("payon", 39)))
        assertEquals(emptyList(), PlanDeMisiones.soltar(l, null, r, quien("payon", 45)))
        assertTrue(PlanDeMisiones.factible(l.misiones.first { it.id == "quadro-12" }, quien("payon", 39), enOtroMapa = true))
        assertFalse(PlanDeMisiones.factible(l.misiones.first { it.id == "quadro-11" }, quien("payon", 39), enOtroMapa = true))
        assertTrue(PlanDeMisiones.tomar(l, null, PilotoDeMisiones(), quien("payon", 39), t0).none { it.id == "quadro-11" })
        // Lo aceptado no se suelta: lo sigue el piloto (y espera sin el turno si no hay otro mapa).
        val aceptadas = lista(quadro = quadro(nereidas))
        val a = PilotoDeMisiones().also { it.agregarSola("quadro-8", t0) }
        assertEquals(emptyList(), PlanDeMisiones.soltar(aceptadas, null, a, quien("payon", 39)))
    }

    @Test
    fun `la Historia que tomo solo espera sin el turno si su mapa no abre para todos`() {
        val h = LectorDeHistoria.historia(JSONObject("""{"atual":{"numero":4,"passos":[
            {"numero":3,"id":"p3","tipo":"cacar","titulo":"Espíritus del bosque","estado":"atual","atual":0,"total":20,"mapa":"pay_fild10","mapaRotulo":"Bosque de Payon (10)"}]}}"""))!!
        val vacia = LectorDeMisiones.leer("""{"v":1,"missoes":[]}""")!!
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 39; it.elDeMenorNivel = "Bruma"; it.agregarSola(PilotoDeMisiones.HISTORIA, t0) }
        val e = p.decidir(vacia, cat, "payon", h, null, t0) as PasoPiloto.Esperar
        assertEquals("Historia: «Espíritus del bosque»: Bosque de Payon (10) abre en el nivel 40 y Bruma tiene 39; sigo cuando abra para todos.", e.texto)
        assertTrue(e.sinTurno); assertFalse(p.ocupado); assertFalse(p.activo)
        assertEquals(listOf(PilotoDeMisiones.HISTORIA), p.cola.toList())
        // Con el nivel para todos, a su mapa.
        p.nivelPersonaje = 45
        assertEquals("pay_fild10", (p.decidir(vacia, cat, "payon", h, null, t0 + 1) as PasoPiloto.Cazar).mapa)
        // La que pusiste tú con «Hacer la Historia» va a su mapa, como antes.
        val q = PilotoDeMisiones().also { it.nivelPersonaje = 39; it.agregarPorTi(PilotoDeMisiones.HISTORIA) }
        assertEquals("pay_fild10", (q.decidir(vacia, cat, "payon", h, null, t0) as PasoPiloto.Cazar).mapa)
    }
}
