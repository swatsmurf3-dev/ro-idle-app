package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** v1.341: las pociones de velocidad de ataque. Cuál le conviene a cada uno en su mapa, cuántas compra y cómo las toma la sesión. */
class PocionesDeVelocidadV341Test {
    private val d = DatosDelJuego.delRecurso()
    private val berserk = PocionesDeVelocidad.de(657)!!
    private val despertar = PocionesDeVelocidad.de(656)!!
    private val concentracion = PocionesDeVelocidad.de(645)!!
    private val tienda = d.tiendas.first { it.id == "shop-11" }

    private fun arma(tipo: String) =
        d.objetos.first { it.equipo?.armaTipo == tipo && (it.equipo?.atk ?: 0) > 0 && it.bonus.isEmpty() && (it.efectos?.aspdPct ?: 0) == 0 }.id

    /** Uno con lo que manda el servidor: [retraso], su ASPD de la ventana de estado. */
    private fun luchador(clase: String, tipo: String, nivel: Int, retraso: Int = 600, atk: Long = 350): Luchador =
        Luchador.armar(nivel, Atributos(80, 50, 40, 10, 40, 10), 7000, mapOf("ATK" to atk, "HIT" to 170L, "ASPD" to retraso.toLong()),
            listOf(EnMochila(1, arma(tipo), 5, 1, 0x02, 0)), d, clase)

    private fun elegir(l: Luchador, clase: String, expPorZeny: Double? = 1.0, mapa: String = "gef_fild10", precio: (Int) -> Int? = { tienda.items[it] }) =
        PocionesDeVelocidad.elegir(l, clase, expPorZeny, precio) { MotorDeCaza.rendimiento(mapa, it, d, null) }

    @Test fun `la tienda de la plaza vende las tres y se llaman como en el juego`() {
        assertEquals(mapOf(657 to 3000, 656 to 1500, 645 to 800), PocionesDeVelocidad.IDS.associateWith { tienda.items[it] })
        PocionesDeVelocidad.TODAS.forEach { assertEquals(d.objeto(it.id)?.nombre, it.nombre) }
    }

    @Test fun `cada clase y cada nivel, las que el juego le deja tomar`() {
        fun puede(clase: String, nivel: Int) = PocionesDeVelocidad.TODAS.filter { PocionesDeVelocidad.puede(it, clase, nivel) }
        assertEquals(listOf(berserk, despertar, concentracion), puede("Knight", 85))
        assertEquals(listOf(despertar, concentracion), puede("Knight", 84))
        assertEquals(listOf(concentracion), puede("Knight", 39))
        // Una trascendida, como su clase base; el Cazador y el Asesino no toman la Berserk; el Sacerdote y el Bardo, solo la de Concentración.
        assertEquals(listOf(berserk, despertar, concentracion), puede("Lord_Knight", 90))
        assertEquals(listOf(despertar, concentracion), puede("Sniper", 99))
        assertEquals(listOf(despertar, concentracion), puede("Assassin_Cross", 99))
        assertEquals(listOf(concentracion), puede("High_Priest", 99))
        assertEquals(listOf(concentracion), puede("Clown", 99))
        assertEquals(listOf(berserk, despertar, concentracion), puede("Star_Gladiator", 99))
        // Sin saber su clase, la que toman todas.
        assertEquals(listOf(concentracion), puede("", 99))
    }

    @Test fun `se suma con la Rapidez en la misma cuenta, como el juego`() {
        val yo = luchador("Knight", "2hSword", 90, retraso = 700).copy(aceleraCon = setOf("2hSword"))
        assertEquals(700, yo.tasaDelRetraso)
        val con = PocionesDeVelocidad.con(yo, 20)
        assertEquals(500, con.tasaDelRetraso)
        assertEquals(500, con.amotionMs)
        // Se cambia por otra y se quita: vuelve a lo de antes.
        assertEquals(550, PocionesDeVelocidad.con(con, 15).amotionMs)
        assertEquals(yo, PocionesDeVelocidad.con(con, 0))
    }

    @Test fun `puesta, el retraso del servidor ya la trae y la Rapidez no se da por puesta`() {
        val sinTasas = Luchador.amotionBase("Knight", "2hSword").let { it - it * (4 * 50 + 40) / 1000 }
        val rapidez = mapOf(Maestrias.RAPIDEZ_DOS_MANOS to 10)
        val conBerserk = luchador("Knight", "2hSword", 90, retraso = sinTasas * 800 / 1000)
        // Sin contarla, el 20 % menos parecía la Rapidez y no se sumaba.
        val antes = Maestrias.aplicar(conBerserk, rapidez, rapidez.keys)
        assertEquals(conBerserk.amotionMs, antes.amotionMs)
        val ahora = Maestrias.aplicar(PocionesDeVelocidad.conLaPuesta(conBerserk, setOf(berserk.estado)), rapidez, rapidez.keys)
        assertEquals(sinTasas * 500 / 1000.0, ahora.amotionMs.toDouble(), 2.0)
        assertEquals(conBerserk, PocionesDeVelocidad.conLaPuesta(conBerserk, setOf(1, 2, 3)))
    }

    @Test fun `elige la que mas deja, y solo si se paga sola`() {
        val yo = luchador("Knight", "2hSword", 88)
        val e = assertNotNull(elegir(yo, "Knight"))
        assertEquals(berserk, e.comprar)
        assertEquals(6000, e.costoHora)
        assertTrue(e.expPct in 8.0..30.0, "${e.expPct}")
        assertEquals(listOf(berserk, despertar, concentracion), e.sirven)
        // El Cazador, la de Despertar.
        assertEquals(despertar, elegir(luchador("Hunter", "Bow", 88), "Hunter")?.comprar)
        // Con la tienda a precio de oro o sin venderla, ninguna.
        assertNull(elegir(yo, "Knight", precio = { 5_000_000 }))
        assertNull(elegir(yo, "Knight", precio = { null }))
        // Con una puesta sale lo mismo: compara contra no llevar ninguna.
        val puesta = PocionesDeVelocidad.con(yo, 20)
        assertEquals(e.comprar, elegir(puesta, "Knight")?.comprar)
        assertEquals(e.expPct, elegir(puesta, "Knight")!!.expPct, 0.6)
    }

    @Test fun `compra hasta ocho, con el 20 por ciento de lo que sobra de la reserva y contando las que ya le sirven`() {
        val e = PocionesDeVelocidad.Eleccion(berserk, listOf(berserk, despertar), 14.0, 6000)
        fun bolsa(vararg p: Pair<Int, Int>) = p.mapIndexed { i, (id, n) -> EnMochila(i + 2, id, 2, n, 0L, 0) }
        assertEquals(8, PocionesDeVelocidad.cuantoTener(e, 3000, 1_000_000, bolsa()))
        assertEquals(3, PocionesDeVelocidad.cuantoTener(e, 3000, 50_000, bolsa()))
        assertEquals(0, PocionesDeVelocidad.cuantoTener(e, 3000, 14_000, bolsa()))
        assertEquals(0, PocionesDeVelocidad.cuantoTener(e, 3000, -5, bolsa()))
        // El mandado compra hasta ese número en total: con 2 compra 6; con 5 de Despertar, 3; con 8, nada.
        assertEquals(8, PocionesDeVelocidad.cuantoTener(e, 3000, 1_000_000, bolsa(657 to 2)))
        assertEquals(3, PocionesDeVelocidad.cuantoTener(e, 3000, 1_000_000, bolsa(656 to 5)))
        assertEquals(0, PocionesDeVelocidad.cuantoTener(e, 3000, 1_000_000, bolsa(657 to 8)))
        // La que no le sirve no cuenta.
        assertEquals(8, PocionesDeVelocidad.cuantoTener(e, 3000, 1_000_000, bolsa(645 to 20)))
        assertEquals(5, PocionesDeVelocidad.cuantas(e, bolsa(656 to 5, 645 to 20)))
    }

    // ── La sesión ──

    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun usados() = red.enviados.map { it.second }.filter { it.size >= 2 && Lector(it).u16() == 0x0439 }.map { Lector(it, 2).u16() }
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().map { it.texto }.filter { it.startsWith("Velocidad") }
    private fun normal(vararg o: Triple<Int, Int, Int>): ByteArray {
        val e = Escritor(1 + 34 * o.size).u8(0)
        o.forEach { (i, id, n) -> e.u16(i).u32(id.toLong()).u8(3).u16(n).u32(0).u32(0).u32(0).u32(0).u32(0).u32(0).u8(0) }
        return ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_NORMAL, e.bytes())
    }
    private fun usado(indice: Int, id: Int, quedan: Int) =
        ServidorFalso.fijo(Id.ZC_USE_ITEM_ACK2, Escritor(13).u16(indice).u32(id.toLong()).u32(aid).u16(quedan).u8(1).bytes())
    private fun efecto(efst: Int, on: Boolean = true) = ServidorFalso.fijo(406, Escritor(7).u16(efst).u32(aid).u8(if (on) 1 else 0).bytes())

    private fun entrar(vararg bolsa: Triple<Int, Int, Int>) {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Rapido", 90, 7, "gef_fild10")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "gef_fild10", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        llega(ServidorFalso.estado(0, Atributos(80, 50, 40, 10, 40, 1)), ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":true}"""))
        llega(normal(*bolsa))
    }
    private val lasTres = PocionesDeVelocidad.Eleccion(berserk, listOf(berserk, despertar, concentracion), 14.0, 6000)

    @Test fun `toma la mas fuerte que lleva, una sola, y otra cuando se le acaba el efecto`() {
        entrar(Triple(4, 645, 9), Triple(5, 657, 2))
        vivo(70_000)
        assertTrue(usados().isEmpty(), "sin elección del servicio no toma nada")
        sesion.velocidad = lasTres
        vivo(10_000)
        assertEquals(listOf(5), usados())
        llega(usado(5, 657, 1), efecto(39))
        vivo(30 * 60_000)
        assertEquals(listOf(5), usados())
        assertEquals(listOf("Velocidad: Poción Berserk puesta (+20 % de velocidad de ataque; me quedan 1)."), lineas())
        // Media hora después se acaba: la otra.
        llega(efecto(39, on = false))
        vivo(10_000)
        assertEquals(listOf(5, 5), usados())
        llega(usado(5, 657, 0), efecto(39))
        vivo(10_000)
        assertTrue(lineas().last().endsWith("era la única)."), lineas().toString())
        // Sin Berserk, la que le quede de las que le sirven.
        vivo(30 * 60_000)
        llega(efecto(39, on = false))
        vivo(10_000)
        assertEquals(listOf(5, 5, 4), usados())
    }

    @Test fun `si muere seguido no gasta una por muerte, y si no ve el efecto deja de intentar`() {
        entrar(Triple(5, 657, 8))
        vivo(70_000)
        sesion.velocidad = lasTres.copy(sirven = listOf(berserk))
        vivo(10_000)
        llega(usado(5, 657, 7), efecto(39))
        vivo(60_000)
        // Perdió el efecto al minuto: la siguiente, a los 10 min de la primera.
        llega(efecto(39, on = false))
        vivo(8 * 60_000)
        assertEquals(1, usados().size)
        var espera = 0
        while (usados().size < 2 && espera++ < 12) vivo(10_000)
        assertEquals(2, usados().size)
        // Esta se gasta y el icono no llega: media hora sin intentar, y la segunda vez, 6 h.
        llega(usado(5, 657, 6))
        vivo(20_000)
        assertEquals("Velocidad: Poción Berserk se gastó y no vi su efecto; no uso otra en 30 min.", lineas().last())
        vivo(29 * 60_000)
        assertEquals(2, usados().size)
        vivo(3 * 60_000)
        assertEquals(3, usados().size)
        assertTrue(lineas().last().startsWith("Velocidad: el juego no usó la Poción Berserk; la intento otra vez en 6 h"), lineas().toString())
        vivo(3 * 3_600_000)
        assertEquals(3, usados().size)
    }

    @Test fun `con una mas fuerte puesta, con el bot apagado o sin ninguna no manda nada`() {
        entrar(Triple(4, 645, 9))
        llega(efecto(38))
        sesion.velocidad = lasTres
        vivo(3 * 60_000)
        assertTrue(usados().isEmpty(), "con la de Despertar puesta, la de Concentración no hace nada")
        llega(efecto(38, on = false), ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":false}"""))
        vivo(3 * 60_000)
        assertTrue(usados().isEmpty())
        assertFalse(lineas().any { "puesta" in it })
    }
}
