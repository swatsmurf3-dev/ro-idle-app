package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * v1.305 (Angel: «Revisa a fondo por qué el bot del monje se ha estado parando solo»): Draus, Monje de nivel 59, en Kunlun con el bot
 * apagado, «Viajando» y 0 monstruos en 11 min. El piloto de misiones lo mandaba cada 90 s a Ruande, la cueva del norte (F2), que abre en el
 * nivel 60: el juego no deja viajar ahí, el viaje no llegaba nunca y, con el piloto «activo», el autopiloto no elegía otro mapa. Lo que
 * elegiste tú iba igual al mapa de la misión (v1.289: el líder entra y el apoyo atrasado caza aparte) aunque no abriera para quien viaja.
 * Además: los viajes que no llegan se cuentan, el golpe básico guardado contra la Trifecta se vuelve a medir y las ciudades nuevas del
 * juego (nota 1.0.7) son ciudades para la visita a la plaza.
 */
class BotParadoEnLaCiudadV305Test {
    // Ruande (F2) abre en el 60 (el Golem Estalactítico solo vive ahí); la Mazmorra de Gonryun (F2), en el 59.
    private val cat = ArmadorDeCatalogo.armar(listOf(JSONObject("""{"mapas":[
        {"mapa":"beach_dun2","rotulo":"Ruande, la cueva del norte (F2)","nivelQueAbre":60,"nivelMedio":60,"monstros":[
          {"mobId":1278,"nome":"Stalactic Golem","drops":[]},{"mobId":1072,"nome":"Kaho","drops":[]},{"mobId":1323,"nome":"Sea Otter","drops":[]}]},
        {"mapa":"gon_dun02","rotulo":"Mazmorra de Gonryun (F2)","nivelQueAbre":59,"nivelMedio":57,"monstros":[
          {"mobId":1412,"nome":"Evil Cloud Hermit","drops":[]},{"mobId":1416,"nome":"Wicked Nymph","drops":[]}]}]}""")))

    private val golems = """{"id":8,"estado":"em-curso","alvoNome":"Stalactic Golem","mobId":1278,"atual":0,"total":20,"mapa":"beach_dun2"}"""
    private val ermitanos = """{"id":9,"estado":"em-curso","alvoNome":"Evil Cloud Hermit","mobId":1412,"atual":0,"total":30,"mapa":"gon_dun02"}"""

    private fun lista(vararg c: String): ListaDeMisiones {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[],"execucao":{"maximo":3,"aceitas":[]}}""")
        e.aplicar("""{"v":1,"tipo":"quadro","faixa":"56-65","vagas":{"usadas":${c.size},"max":3},"missoes":[${c.joinToString(",")}]}""")
        return LectorDeMisiones.leer(e.comoLista())!!
    }

    private val t0 = 10_000_000L

    // ── El piloto: un mapa que no abre para quien viaja ──────────────────────────────────────

    @Test
    fun `lo que elegiste tu no va a un mapa que no abre para quien viaja espera sin el turno`() {
        val l = lista(golems)
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 59; it.nivelPropio = 59; it.agregarPorTi("quadro-8") }
        assertEquals(PasoPiloto.Esperar("«Cazar 20× Stalactic Golem»: Ruande, la cueva del norte (F2) abre en el nivel 60 y tengo 59; la sigo " +
            "cuando llegue (antes el juego no deja viajar ahí).", sinTurno = true), p.decidir(l, cat, "gonryun", ahora = t0))
        // No frena al autopiloto (elige dónde cazar mientras tanto) y sigue en la cola: la hace al llegar al nivel.
        assertFalse(p.activo); assertFalse(p.ocupado); assertTrue(p.soloEspera)
        assertEquals(listOf("quadro-8"), p.cola.toList())
        p.nivelPersonaje = 60; p.nivelPropio = 60
        assertEquals("beach_dun2", (p.decidir(l, cat, "gonryun", ahora = t0 + 1) as PasoPiloto.Cazar).mapa)
        assertTrue(p.activo)
        // Sin saber el nivel de quien viaja, como antes.
        val q = PilotoDeMisiones().also { it.nivelPersonaje = 59; it.agregarPorTi("quadro-8") }
        assertEquals("beach_dun2", (q.decidir(l, cat, "gonryun", ahora = t0) as PasoPiloto.Cazar).mapa)
    }

    @Test
    fun `con el grupo lo que elegiste tu va igual si el lider entra y el otro no`() {
        val l = lista(golems)
        // El líder tiene 61 y el apoyo 59: el líder va (como desde la v1.289) y el apoyo caza donde puede.
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 59; it.nivelPropio = 61; it.elDeMenorNivel = "Draus"; it.agregarPorTi("quadro-8") }
        assertEquals("beach_dun2", (p.decidir(l, cat, "gonryun", ahora = t0) as PasoPiloto.Cazar).mapa)
    }

    @Test
    fun `el turno pasa a lo siguiente que si se puede cazar`() {
        val l = lista(golems, ermitanos)
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 59; it.nivelPropio = 59; it.agregarPorTi("quadro-8"); it.agregarPorTi("quadro-9") }
        val c = p.decidir(l, cat, "gonryun", ahora = t0) as PasoPiloto.Cazar
        assertEquals("quadro-9", c.mision); assertEquals("gon_dun02", c.mapa)
        assertEquals(listOf("quadro-9", "quadro-8"), p.cola.toList())
    }

    @Test
    fun `lo que el grupo caza de un acompanante tampoco va si no abre para quien viaja`() {
        // Lo que su piloto puso para cazar con el grupo (abre para él, de nivel 61) no abre para la principal, de nivel 59.
        val obj = Objetivo("matar-1278", "Stalactic Golem (0/20)", 0, 20, "beach_dun2", "Ruande, la cueva del norte (F2)", null)
        val suya = MisionesDelGrupo.deCaza(1, "quadro-8", PasoPiloto.Cazar("quadro-8", obj, "beach_dun2", null, null), "Cazar 20× Stalactic Golem")
        val l = ListaDeMisiones(listOf(suya), null, 0)
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 59; it.nivelPropio = 59; it.agregar(suya.id) }
        val e = p.decidir(l, cat, "gonryun", ahora = t0) as PasoPiloto.Esperar
        assertTrue(e.sinTurno)
        assertTrue("abre en el nivel 60 y tengo 59" in e.texto, e.texto)
    }

    @Test
    fun `la Historia que pusiste tu tampoco va a un mapa que no abre para quien viaja`() {
        val h = LectorDeHistoria.historia(JSONObject("""{"atual":{"numero":5,"passos":[
            {"numero":2,"id":"p2","tipo":"cacar","titulo":"Golems de la cueva","estado":"atual","atual":0,"total":20,"mapa":"beach_dun2","mapaRotulo":"Ruande, la cueva del norte (F2)"}]}}"""))!!
        val vacia = LectorDeMisiones.leer("""{"v":1,"missoes":[]}""")!!
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 59; it.nivelPropio = 59; it.agregarPorTi(PilotoDeMisiones.HISTORIA) }
        assertEquals(PasoPiloto.Esperar("Historia: «Golems de la cueva»: Ruande, la cueva del norte (F2) abre en el nivel 60 y tengo 59; sigo cuando " +
            "llegue (antes el juego no deja viajar ahí).", sinTurno = true), p.decidir(vacia, cat, "gonryun", h, null, t0))
        assertFalse(p.activo)
        p.nivelPersonaje = 60; p.nivelPropio = 60
        assertEquals("beach_dun2", (p.decidir(vacia, cat, "gonryun", h, null, t0 + 1) as PasoPiloto.Cazar).mapa)
    }

    // ── El piloto: un mapa al que el viaje no llega ──────────────────────────────────────────

    @Test
    fun `un mapa al que el viaje no llega espera sin el turno y lo demas sigue`() {
        val l = lista(ermitanos)
        val p = PilotoDeMisiones().also { it.nivelPersonaje = 59; it.nivelPropio = 59; it.agregarPorTi("quadro-9"); it.mapasSinViaje = setOf("gon_dun02") }
        assertEquals(PasoPiloto.Esperar("«Cazar 30× Evil Cloud Hermit»: el viaje a Mazmorra de Gonryun (F2) no llegó las últimas veces; sigo con lo " +
            "demás y lo vuelvo a probar en un rato.", sinTurno = true), p.decidir(l, cat, "gonryun", ahora = t0))
        assertFalse(p.activo)
        // Ya ahí (llegó por otro lado): caza.
        assertEquals("gon_dun02", (p.decidir(l, cat, "gon_dun02", ahora = t0 + 1) as PasoPiloto.Cazar).mapa)
        // La sesión lo vuelve a probar pasado el rato: el piloto lo pide otra vez.
        p.mapasSinViaje = emptySet()
        assertEquals("gon_dun02", (p.decidir(l, cat, "gonryun", ahora = t0 + 2) as PasoPiloto.Cazar).mapa)
    }

    // ── La sesión: los viajes que no llegan ──────────────────────────────────────────────────

    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L

    @After fun limpiar() { CoordinadorDeGrupo.anotarEnPraca("Angelito", false) }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun viajes(): List<String> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }.map { Lector(it, 2).cadena(16) }
    private fun conTexto(id: Int, gid: Long, texto: String): ByteArray {
        val b = texto.toByteArray(Charsets.UTF_8) + 0
        return ServidorFalso.variable(id, Escritor(4 + b.size).u32(gid).crudo(b).bytes())
    }

    private fun cazando() {
        val aid = 2000001L; val gid = 150001L
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 4001, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
        sesion.viajarYCazar("prt_fild01@c2")
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_CATALOGO, """{"parte":1,"partes":1,"fixo":"x","mapas":[],"pracas":[{"id":"exp","nome":"Praça de EXP",
            "nivelMinimo":10,"minutosFree":30,"restanteMs":1800000,"motivo":null,"faixas":[{"romano":"I","nivelMinimo":10,"aberta":true,"bonusPct":50}]}]}"""))
        vivo(70_000)
    }

    @Test
    fun `tres viajes seguidos que no llegan al mismo mapa dejan de pedirse un rato`() {
        cazando()
        llega(ServidorFalso.cambioDeMapa("gonryun.gat", 160, 120))
        sesion.viajarYCazar("beach_dun2@c1")
        // El juego no la lleva: el viaje y sus dos vueltas (cada 30 s) no llegan.
        vivo(300_000)
        assertTrue("El viaje a beach_dun2 no llegó 3 veces seguidas: no lo pido más por 30 min" in lineas(), lineas())
        assertTrue("No vuelvo a beach_dun2: el viaje no llegó las últimas 3 veces; me quedo aquí" in lineas(), lineas())
        assertEquals(setOf("beach_dun2"), sesion.mapasSinViaje())
        assertFalse(sesion.vueltaPendiente)
        assertFalse(sesion.viajando)
        assertEquals(3, viajes().count { it.startsWith("beach_dun2") }, viajes().toString())
        // Nadie lo vuelve a pedir solo; pasado el rato se puede probar otra vez.
        vivo(31 * 60_000L)
        assertEquals(3, viajes().count { it.startsWith("beach_dun2") })
        assertEquals(emptySet(), sesion.mapasSinViaje())
    }

    @Test
    fun `llegar al mapa olvida los viajes que no llegaron`() {
        cazando()
        llega(ServidorFalso.cambioDeMapa("gonryun.gat", 160, 120))
        sesion.viajarYCazar("gon_dun02@c1")
        vivo(70_000)
        assertTrue("No llegué a gon_dun02 en 60 s" in lineas(), lineas())
        // La vuelta pendiente lo reintenta y esta vez llega.
        vivo(30_000)
        llega(ServidorFalso.cambioDeMapa("gon_dun02.gat", 50, 50))
        assertFalse(sesion.vueltaPendiente)
        // Dos fallos más después de llegar no lo dejan sin viaje (la cuenta empezó de nuevo).
        llega(ServidorFalso.cambioDeMapa("gonryun.gat", 160, 120))
        sesion.viajarYCazar("gon_dun02@c1")
        vivo(70_000)
        assertEquals(emptySet(), sesion.mapasSinViaje())
    }

    // ── Las ciudades nuevas y la plaza ───────────────────────────────────────────────────────

    @Test
    fun `las ciudades nuevas del juego son ciudades`() {
        for (c in listOf("rachel", "veins", "umbala", "brasilis", "amatsu", "louyang", "ayothaya", "gonryun", "moscovia", "xmas"))
            assertTrue(c in Praca.CIUDADES, c)
        assertFalse("gon_dun02" in Praca.CIUDADES)
    }

    @Test
    fun `una llegada a Kunlun durante la visita a la plaza no cuenta como entrar`() {
        cazando()
        assertTrue(sesion.irAPraca(sesion.pracas!!.first { it.id == "exp" }))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(conTexto(TiendaPaquetes.ZC_MENU_LIST, 9001, "Praça de EXP I:Agora não"))
        llega(ServidorFalso.cambioDeMapa("gonryun.gat", 160, 120))
        assertNotEquals(MandadoDePraca.Fase.DENTRO, sesion.pracaActiva!!.fase)
        assertEquals(MandadoDePraca.Resultado.NO_ENTRO, sesion.pracaActiva!!.resultado)
        assertTrue("me llevó a gonryun y no a la plaza" in lineas(), lineas())
    }

    // ── El golpe básico guardado contra la Trifecta ──────────────────────────────────────────

    private val d = DatosDelJuego.delRecurso()

    private fun luchador(clase: String, nivel: Int, atr: Atributos, arma: Int, refino: Int = 0) =
        Luchador.armar(nivel, atr, 5000, emptyMap(), listOf(EnMochila(1, arma, 5, 1, 0x02, refino)), d, clase, sumarEquipo = true)

    /** Draus: Monje 59 con la Maza del Edén II +5 y la Golpe Trifecta Furiosa Nv 6. */
    private val draus = Maestrias.aplicar(luchador("Monk", 59, Atributos(61, 44, 10, 1, 31, 1), 16005, 5), mapOf(Maestrias.TRIPLE to 6), emptySet(), d)

    private val guardado = """{"-1":0.5,"-2":0.52,"_texto":"Daño recibido ×0.52 (medido 29 contra 59 calculado, 1015) · Golpe básico ×0.50 (medido 183 contra 820 calculado, 510)"}"""

    @Test
    fun `el golpe basico de un Monje guardado antes se vuelve a medir`() {
        val m = MedidorDeCombate().also { it.desdeTexto(guardado) }
        assertEquals(0.5, m.factores[AjusteMedido.BASICO])
        assertTrue(m.revisarBasico(draus))
        assertEquals(mapOf(AjusteMedido.RECIBIDO to 0.52), m.factores)
        assertEquals("Daño recibido ×0.52 (medido 29 contra 59 calculado, 1015)", m.texto)
        assertFalse(m.revisarBasico(draus))
        // Lo guardado desde ahora lleva su versión: no se vuelve a soltar.
        val otra = MedidorDeCombate().also { it.desdeTexto(MedidorDeCombate().also { x -> x.desdeTexto(guardado) }.aTexto()) }
        assertEquals(MedidorDeCombate.VERSION, JSONObject(otra.aTexto()).getInt("_v"))
        assertFalse(otra.revisarBasico(draus))
        assertEquals(0.5, otra.factores[AjusteMedido.BASICO])
        // Quien no tiene la Trifecta se queda con lo suyo.
        val cazador = luchador("Hunter", 59, Atributos(1, 60, 20, 10, 60, 1), d.objetos.first { it.equipo?.armaTipo == "Bow" }.id)
        val c = MedidorDeCombate().also { it.desdeTexto(guardado) }
        assertFalse(c.revisarBasico(cazador))
        assertEquals(0.5, c.factores[AjusteMedido.BASICO])
    }

    @Test
    fun `los 183 que mide Draus son su golpe normal y los 820 eran con la Trifecta`() {
        val t = d.combate!!
        val mapa = "gon_dun02"
        val spawn = d.mapas.getValue(mapa).spawn.mapNotNull { (id, n) -> d.monstruo(id, mapa)?.takeIf { !it.jefe }?.let { it to n } }
        val total = spawn.sumOf { it.second }.toDouble()
        val conTrifecta = spawn.sumOf { (m, n) -> MotorDeCaza.pelea(draus, m, t, 1.0, 100) { 0 }.danoPorGolpe * n / total }
        // Unas 4 veces el normal: los 820 del informe eran el golpe con la Trifecta adentro.
        assertTrue(conTrifecta in 700.0..900.0, "con la Trifecta: $conTrifecta")
        val filas = JSONObject().put("filas", JSONArray().put(JSONObject().put("mapa", mapa).put("id", 0).put("sentido", "ataque básico propio")
            .put("dano", 183L * 510).put("impactos", 510)))
        val f = AjusteMedido.factores(draus, emptyList(), AjusteMedido.totales(filas, mapa), mapa, d).single()
        assertTrue(f.calculado in 150.0..210.0, "normal: ${f.calculado}")
        assertEquals(1.0, f.factor, 0.1)
    }
}
