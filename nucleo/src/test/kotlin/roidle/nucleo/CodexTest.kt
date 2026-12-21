package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CodexTest {
    private val datos = DatosDelJuego.delRecurso()

    @After fun volverALaWiki() = DropsDelServidor.limpiar()

    private fun pagina(versao: String, parte: Int, partes: Int, vararg especies: JSONObject) = JSONObject()
        .put("v", 4).put("tipo", "especies").put("versao", versao).put("parte", parte).put("partes", partes)
        .put("especies", JSONArray().apply { especies.forEach { put(it) } })

    private fun especie(mob: Int, vararg drops: Triple<Int, Int?, Boolean>) = JSONObject().put("mobId", mob).put("nome", "m$mob")
        .put("drops", JSONArray().apply { drops.forEach { (i, c, r) -> put(JSONObject().put("itemId", i).put("chance", c ?: JSONObject.NULL).put("raro", r)) } })

    @Test fun juntaLasPaginasEnCualquierOrden() {
        val p = PaginasDelCodex()
        assertNull(p.agregar(JSONObject().put("v", 4).put("tipo", "estado")))
        assertNull(p.agregar(pagina("a", 2, 2, especie(2, Triple(10, 50, false)))))
        val todas = assertNotNull(p.agregar(pagina("a", 1, 2, especie(1, Triple(9, 100, false)))))
        assertEquals(listOf(1, 2), (0 until todas.length()).map { todas.getJSONObject(it).getInt("mobId") })
        // Una versión nueva empieza de cero.
        assertNull(p.agregar(pagina("b", 1, 2, especie(3, Triple(9, 1, false)))))
        // Y la misma versión otra vez (v1.308: la respuesta de otra conexión), también: no se completa con las páginas ya entregadas.
        assertNotNull(p.agregar(pagina("b", 2, 2, especie(4, Triple(9, 1, false)))))
        assertNull(p.agregar(pagina("b", 1, 2, especie(3, Triple(9, 1, false)))))
        assertEquals(listOf(3, 4), assertNotNull(p.agregar(pagina("b", 2, 2, especie(4, Triple(9, 1, false))))).let { a -> (0 until a.length()).map { a.getJSONObject(it).getInt("mobId") } })
    }

    @Test fun lasProbabilidadesDelServidorMandanSobreLaWiki() {
        val lobo = assertNotNull(datos.monstruos[1106]) // Lobo del desierto
        val wiki = lobo.dropsWiki
        val (comun, chWiki) = wiki.first { it.second > 1 }
        val carta = wiki.firstOrNull { it.second == 1 }?.first ?: 4082
        val mapa = datos.mapas.entries.first { e -> e.value.spawn.any { it.first == 1106 } }.key
        val antesCae = assertNotNull(datos.objeto(comun)).dondeCae.first { it.mapa == mapa }.por100
        val antesZeny = assertNotNull(MotorDeCaza.rendimiento(mapa, Luchador.armar(60, Atributos(60, 1, 40, 20, 40, 1), 3000, emptyMap(), emptyList(), datos), datos, null, corregir = false)).zenyBrutoHora

        val nuevo = chWiki * 3
        val m = DropsDelServidor.leerEspecies(JSONArray().put(especie(1106, Triple(comun, nuevo, false), Triple(carta, null, true))))
        DropsDelServidor.poner(m, datos)

        assertEquals(listOf(comun to nuevo, carta to (wiki.firstOrNull { it.first == carta }?.second ?: 1)), lobo.drops)
        assertEquals(nuevo / 10000.0, assertNotNull(datos.mejorProbabilidad(comun)), 1e-9)
        val ahoraCae = assertNotNull(datos.objeto(comun)).dondeCae.first { it.mapa == mapa }.por100
        assertTrue(ahoraCae > antesCae * 2, "por cada 100: wiki $antesCae → servidor $ahoraCae")
        val dif = DropsDelServidor.diferencias(datos)
        assertTrue(dif.any { it.monstruo == 1106 && it.item == comun && it.wiki == chWiki && it.servidor == nuevo })
        // Lo que el lobo ya no suelta según el servidor deja de contar.
        wiki.filter { it.first != comun && it.first != carta && it.second > 1 }.forEach { (i, _) -> assertTrue(lobo.drops.none { it.first == i }) }
        val ahoraZeny = assertNotNull(MotorDeCaza.rendimiento(mapa, Luchador.armar(60, Atributos(60, 1, 40, 20, 40, 1), 3000, emptyMap(), emptyList(), datos), datos, null, corregir = false)).zenyBrutoHora
        assertTrue(ahoraZeny != antesZeny)

        // Guardado y vuelto a cargar, igual.
        val texto = DropsDelServidor.aTexto()
        assertEquals(m, DropsDelServidor.desdeTexto(texto))

        DropsDelServidor.limpiar()
        assertEquals(wiki, lobo.drops)
        assertEquals(antesCae, assertNotNull(datos.objeto(comun)).dondeCae.first { it.mapa == mapa }.por100)
    }

    @Test fun laPrincipalPideElCodexYLoLee() {
        val red = RedFalsa(); val ev = ArrayList<Evento>()
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), 1_000_000); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Spacing", 25, 1, "prontera")), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "prontera.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        fun pedidos() = red.enviados.map { it.second }.filter { Lector(it).u16() == 4068 }.map { String(it, 4, it.size - 4) }

        s.tic(1_016_000)
        assertEquals(0, pedidos().size) // solo la que lo quiere
        s.quiereCodex = true
        s.tic(1_017_000)
        assertEquals(listOf("""{"acao":"especies"}"""), pedidos())
        s.tic(1_020_000)
        assertEquals(1, pedidos().size) // no lo repite enseguida

        llega(ServidorFalso.variable(4067, pagina("x", 1, 2, especie(1002, Triple(909, 7000, false))).toString().toByteArray()))
        assertTrue(ev.none { it is Evento.Codex })
        llega(ServidorFalso.variable(4067, pagina("x", 2, 2, especie(1113, Triple(909, 6000, false))).toString().toByteArray()))
        val c = ev.filterIsInstance<Evento.Codex>().single()
        assertEquals(2, c.especies.length())
        s.tic(1_200_000)
        assertEquals(1, pedidos().size) // ya llegó: no lo vuelve a pedir
    }

    @Test fun siNoContestaLoAbreYVuelveAPedir() {
        val red = RedFalsa()
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), 1_000_000); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Spacing", 25, 1, "prontera")), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "prontera.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        s.quiereCodex = true
        fun pedidos() = red.enviados.map { it.second }.filter { Lector(it).u16() == 4068 }.map { JSONObject(String(it, 4, it.size - 4)).getString("acao") }
        s.tic(1_016_000)
        // Sin respuesta, a los 60 s se abre el Codex, se pide y se cierra (el servidor sigue mandando cosas).
        llega(ServidorFalso.variable(4067, """{"v":4,"tipo":"estado"}""".toByteArray()))
        s.tic(1_030_000); llega(ServidorFalso.variable(4067, """{"v":4,"tipo":"estado"}""".toByteArray()))
        s.tic(1_060_000); llega(ServidorFalso.variable(4067, """{"v":4,"tipo":"estado"}""".toByteArray()))
        s.tic(1_077_000)
        assertEquals(listOf("especies", "pedir", "especies", "fechar"), pedidos())
    }
}
