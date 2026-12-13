package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v165 · Eden: el piloto no se queda esperando entre objetivos (pide el estado al cumplir uno y encuentra el mapa de un monstruo
 * sin mapa), y el equipo del Eden que está en la mochila se pone aunque no sea de la build.
 */
class EdenSinPausasTest {
    private val datos = DatosDelJuego.delRecurso()
    private val tyr = datos.builds.first { it.id == "cavaleiro-tyr" }
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[{"mapa":"pay_fild04","rotulo":"Payon 04","nivelQueAbre":1,"nivelMedio":15,
        "monstros":[{"mobId":1031,"nome":"Poporing","drops":[]},{"mobId":1002,"nome":"Poring","drops":[]}]},
        {"mapa":"pay_fild09","rotulo":"Payon 09","nivelQueAbre":40,"nivelMedio":45,"monstros":[{"mobId":1031,"nome":"Poporing","drops":[]}]}]}""")))

    private fun eden(objetivos: String, estado: String = "em-andamento") = """{"v":1,"tipo":"eden","nivel":20,"vagas":{"usadas":1,"max":1},"graus":[{"grau":1,"cursos":[
        {"id":"eden-1-a","nome":"Armas do Eden I","estado":"$estado","objetivos":[$objetivos]}]}]}"""

    @Test
    fun `al cumplir un objetivo del Eden pide el estado enseguida`() {
        val e = EstadoMisionesV2().also { it.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""") }
        e.aplicar(eden("""{"id":"o1","descricao":"Caçar 30 Poporing","mob":1031,"mapa":"pay_fild04","progresso":0,"alvo":30},
            {"id":"o2","descricao":"Caçar 20 Poring","mob":1002,"progresso":0,"alvo":20}"""))
        val avance = e.aplicar("""{"v":1,"tipo":"eden-delta","curso":"eden-1-a","passos":[{"id":"o1","progresso":12}]}""")
        assertTrue(avance.cambio); assertFalse(avance.pedirDeNuevo)
        val cumplido = e.aplicar("""{"v":1,"tipo":"eden-delta","curso":"eden-1-a","passos":[{"id":"o1","progresso":30}]}""")
        assertTrue(cumplido.cambio); assertTrue(cumplido.pedirDeNuevo, "al cumplir el objetivo se pide el Eden completo")
        // Y el siguiente objetivo (solo con el monstruo) ya no espera: el piloto lo caza donde vive.
        val p = PilotoDeMisiones(); p.agregar("eden-1-a"); p.nivelPersonaje = 20
        val c = p.decidir(LectorDeMisiones.leer(e.comoLista())!!, cat, null) as PasoPiloto.Cazar
        assertEquals("pay_fild04", c.mapa); assertEquals(listOf(1031), c.ignorar)
    }

    @Test
    fun `un monstruo sin mapa se caza en el mapa más bajo que abre para su nivel`() {
        val e = EstadoMisionesV2().also { it.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[]}""") }
        e.aplicar(eden("""{"id":"o1","descricao":"Caçar 30 Poporing","mob":1031,"progresso":0,"alvo":30}"""))
        val p = PilotoDeMisiones(); p.agregar("eden-1-a"); p.nivelPersonaje = 20
        val c = p.decidir(LectorDeMisiones.leer(e.comoLista())!!, cat, null) as PasoPiloto.Cazar
        assertEquals("pay_fild04", c.mapa); assertEquals(listOf(1002), c.ignorar); assertEquals("Payon 04", c.objetivo.mapaNombre)
    }

    @Test
    fun `el curso de un acompañante no se manda a un mapa que solo abre para la principal`() {
        val m = Mision("grupo:0:eden-1-a", "Armas do Eden I (de Nimbe)", "", "eden-grupo", "em-andamento", true, false, true, false, 0, "", null,
            listOf(Objetivo("o1", "Caçar 30 Poporing", 0, 30, null, null, null, mob = 1031)), emptyList())
        val p = PilotoDeMisiones(); p.agregar(m.id); p.nivelPersonaje = 50
        // Espera (sin el aviso de «hazlo dentro del juego»): el único mapa con Poporing que abre para todos no está en el catálogo.
        val paso = p.decidir(ListaDeMisiones(listOf(m), 1, 1), cat, null)
        assertTrue(paso is PasoPiloto.Esperar, paso.toString())
    }

    @Test
    fun `el equipo del Eden de la mochila se pone aunque no sea de la build`() {
        // Espadachín 20 con la Camisa de Algodón; en la mochila, el Uniforme, la Capa, el Chapéu y las Botas Valhalla.
        val m = listOf(EnMochila(1, 2301, 5, 1, 16L, 0), EnMochila(2, 15009, 5, 1, 0L, 0), EnMochila(3, 2560, 5, 1, 0L, 0),
            EnMochila(4, 5583, 5, 1, 0L, 0), EnMochila(5, 2456, 5, 1, 0L, 0))
        val r = EquipoDeBuild.revisar(tyr, 20, "Swordman", m, datos)!!
        val puestas = r.lineas.filter { it.estado == EquipoDeBuild.Estado.EN_MOCHILA && it.fueraDeBuild }.associate { it.ranura to it.objeto }
        assertEquals(15009, puestas[RanuraDeBuild.ARMADURA], r.lineas.joinToString("\n") { it.texto })
        assertEquals(2560, puestas[RanuraDeBuild.CAPA]); assertEquals(5583, puestas[RanuraDeBuild.ARRIBA]); assertEquals(2456, puestas[RanuraDeBuild.CALZADO])
        // El plan de la progresión lo toma (lo gratis primero) y dice que no es de la build.
        val plan = DirectorDeEquipo.planDeLaBuild("X", "f", r, 1000, 0, datos)!!
        assertTrue(plan.indice != null && "no es de la build" in plan.razon, plan.razon)
    }

    @Test
    fun `una ranura que la build no pide también se llena con lo de la mochila`() {
        // El Inicio de la build no pide casco del medio: una pieza del medio que rinde algo se pone.
        val medio = datos.objetos.filter { o -> o.equipo?.let { it.donde == 512 && it.nivelMinimo <= 20 && DirectorDeEquipo.claseValida(it, "Swordman", 20) } == true }
            .maxBy { EquipoDeBuild.valor(it) }
        val r = EquipoDeBuild.revisar(tyr, 20, "Swordman", listOf(EnMochila(1, medio.id, 5, 1, 0L, 0)), datos)!!
        assertEquals(medio.id, r.lineas.firstOrNull { it.ranura == RanuraDeBuild.MEDIO && it.estado == EquipoDeBuild.Estado.EN_MOCHILA }?.objeto)
    }

    @Test
    fun `la de la build puesta se queda si refinándola con lo que tiene supera a la del Eden`() {
        // Sandalias (DEF 1) puestas y las Botas Valhalla (DEF 2 y regeneración) en la mochila: con Elunium, las Sandalias +3 la superan.
        val conElunium = listOf(EnMochila(1, 2401, 5, 1, 64L, 0), EnMochila(2, 2456, 5, 1, 0L, 0), EnMochila(3, 985, 3, 10, 0L, 0))
        val l = EquipoDeBuild.revisar(tyr, 20, "Swordman", conElunium, datos)!!.lineas.first { it.ranura == RanuraDeBuild.CALZADO }
        assertEquals(EquipoDeBuild.Estado.PUESTO, l.estado, l.texto)
        // Sin el material, se pone las del Eden (rinden más ya).
        val sin = EquipoDeBuild.revisar(tyr, 20, "Swordman", conElunium.take(2), datos)!!.lineas.first { it.ranura == RanuraDeBuild.CALZADO }
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, sin.estado, sin.texto); assertEquals(2456, sin.objeto)
        // Con cartas, la puesta no se cambia.
        val conCartas = listOf(EnMochila(1, 2401, 5, 1, 64L, 0, listOf(4001)), EnMochila(2, 2456, 5, 1, 0L, 0))
        assertEquals(EquipoDeBuild.Estado.PUESTO, EquipoDeBuild.revisar(tyr, 20, "Swordman", conCartas, datos)!!.lineas.first { it.ranura == RanuraDeBuild.CALZADO }.estado)
    }

    @Test
    fun `un arma del Eden de la mochila se puede poner, pero no comprar a ciegas`() {
        val diccionario = datos.objeto(1583)!!
        // v1.172: ya no es una referencia: viene del motor del juego. v1.219: con el motor 271 no trae ATK mágico (el juego solo
        // se lo cuenta a las armas «renewal»), así que ya no se le pone un +110 que no da.
        assertTrue(!datos.armaEsReferencia(1583) && DirectorDeEquipo.esDelEden(diccionario))
        assertEquals(135, diccionario.equipo?.atk); assertNull(diccionario.bonus["matk"])
        val mochila = listOf(EnMochila(7, 1583, 4, 1, 0L, 0))
        assertTrue(DirectorDeEquipo.reemplazoSeguro(diccionario, mochila, datos, indiceNuevo = 7))
        assertFalse(DirectorDeEquipo.reemplazoSeguro(diccionario, mochila, datos))
        // Y la del Eden puesta se puede cambiar por otra del mismo tipo que rinda más.
        val libro = datos.objetos.first { it.equipo?.armaTipo == "Book" && it.equipo?.donde == 2 && !DirectorDeEquipo.esDelEden(it) }
        val conEden = listOf(EnMochila(7, 1583, 4, 1, 2L, 0), EnMochila(8, libro.id, 4, 1, 0L, 0))
        assertTrue(DirectorDeEquipo.reemplazoSeguro(libro, conEden, datos, indiceNuevo = 8))
    }

    // ── v1.166: lo que encontró la revisión ───────────────────────────────────────────────────────────────────────────────

    /** Lo que haría el servidor al ponerse la pieza [indice]: queda en su lugar y lo que ocupaba esas ranuras sale a la mochila. */
    private fun ponerse(m: List<EnMochila>, indice: Int): List<EnMochila> {
        val o = m.first { it.indice == indice }
        val donde = datos.objeto(o.itemId)!!.equipo!!.donde.toLong()
        return m.map { x -> when {
            x.indice == indice -> x.copy(puesto = donde)
            x.equipado && (x.puesto and donde) != 0L -> x.copy(puesto = 0L)
            else -> x } }
    }

    /** Vueltas de la progresión (lo gratis primero, como el plan): lo que se fue poniendo, hasta que no hay nada que cambiar. */
    private fun vueltas(m0: List<EnMochila>, nivel: Int, clase: String, build: Build, maximo: Int = 8): Pair<List<Int>, List<EnMochila>> {
        var m = m0; val puestas = ArrayList<Int>()
        repeat(maximo) {
            val l = EquipoDeBuild.revisar(build, nivel, clase, m, datos)!!.lineas.firstOrNull { it.estado == EquipoDeBuild.Estado.EN_MOCHILA && it.indice != null } ?: return puestas to m
            puestas += l.objeto; m = ponerse(m, l.indice!!)
        }
        return puestas to m
    }

    @Test
    fun `un casco de dos ranuras de la build no se pone y se quita una y otra vez`() {
        val gafas = datos.objeto(2224)!!
        assertTrue(gafas.equipo!!.donde and 512 != 0 && gafas.equipo!!.donde and 256 != 0, "las Gafas ocupan arriba y medio")
        // Un casco de arriba que rinde más que las Gafas (para un Espadachín 25).
        val casco = datos.objetos.filter { o -> o.equipo?.let { it.donde == 256 && it.nivelMinimo <= 25 && DirectorDeEquipo.claseValida(it, "Swordman", 25) } == true }
            .filter { EquipoDeBuild.valor(it) > EquipoDeBuild.valor(gafas) + 0.5 }.maxBy { EquipoDeBuild.valor(it) }
        val m = listOf(EnMochila(1, 2224, 5, 1, gafas.equipo!!.donde.toLong(), 0), EnMochila(2, casco.id, 5, 1, 0L, 0))
        val (puestas, _) = vueltas(m, 25, "Swordman", tyr)
        assertTrue(puestas.size <= 1 && puestas.distinct().size == puestas.size, "se puso: $puestas")
    }

    @Test
    fun `una pieza con cartas de la mochila no se pone sola`() {
        val m = listOf(EnMochila(1, 2401, 5, 1, 64L, 0), EnMochila(2, 2456, 5, 1, 0L, 0, listOf(4097)))
        val l = EquipoDeBuild.revisar(tyr, 20, "Swordman", m, datos)!!.lineas.first { it.ranura == RanuraDeBuild.CALZADO }
        assertTrue(l.estado != EquipoDeBuild.Estado.EN_MOCHILA || l.objeto != 2456, l.texto)
    }

    @Test
    fun `sin forja ahora o sin zeny para refinar se pone la del Eden`() {
        val conElunium = listOf(EnMochila(1, 2401, 5, 1, 64L, 0), EnMochila(2, 2456, 5, 1, 0L, 0), EnMochila(3, 985, 3, 10, 0L, 0))
        fun calzado(zeny: Long?, posible: Boolean) = EquipoDeBuild.revisar(tyr, 20, "Swordman", conElunium, datos, zeny, 0, posible)!!.lineas.first { it.ranura == RanuraDeBuild.CALZADO }
        assertEquals(EquipoDeBuild.Estado.PUESTO, calzado(1_000_000, true).estado)
        assertEquals(2456, calzado(1_000_000, false).objeto, "con misiones no hay forja: la del Eden ya")
        assertEquals(2456, calzado(100, true).objeto, "sin zeny para el refino: la del Eden ya")
    }

    @Test
    fun `el arma del Eden se pone de la mochila pero nunca se compra`() {
        val libro = datos.objetos.first { it.equipo?.armaTipo == "Book" && it.equipo?.donde == 2 && !DirectorDeEquipo.esDelEden(it) }
        val conEden = listOf(EnMochila(7, 1583, 4, 1, 2L, 0), EnMochila(8, libro.id, 4, 1, 0L, 0))
        assertTrue(DirectorDeEquipo.reemplazoSeguro(libro, conEden, datos, indiceNuevo = 8))
        // v1.172: con los números del motor, cambiar la del Eden puesta por una de la tienda lo decide el cálculo de EXP (antes no se
        // podía nunca: su ATK de referencia no era fiable). Lo que no se puede es comprar la del Eden: la dan sus cursos.
        assertFalse(DirectorDeEquipo.reemplazoSeguro(datos.objeto(1583)!!, listOf(EnMochila(8, libro.id, 4, 1, 2L, 0)), datos), "la del Eden no se compra")
    }
}
