package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.366: el juego pone más monstruos en el canal donde hay más gente (nota 1.0.6: «quanto mais gente caçando no canal, mais monstros
 * nascem para todos»; desde la 1.1.4 la regla es la misma en todos los canales; wiki «Canais»: «O canal com mais jogadores tem mais
 * monstros, e o canal 1 nunca fica abaixo da quantidade normal do mapa»). La app entraba siempre al canal más vacío: ahora entra al de
 * más gente que no esté lleno, y cazando se pasa a otro si tiene bastante más gente que el suyo.
 */
class CanalConMasGenteV366Test {
    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun viajes(): List<String> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }.map { Lector(it, 2).cadena(16) }
    /** Lo que pidió con CZ_RAGIDLE_PEDIR_MONSTROS: «mapa@c» (los canales) o «mapa» (la ficha con la población). */
    private fun pedidos(): List<String> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_PEDIR_MONSTROS }.map { Lector(it, 2).cadena(16) }
    private fun canales(json: String, mapa: String = "prt_fild01") = ServidorFalso.json(Id.ZC_RAGIDLE_MONSTROS, """{"v":3,"canaisDe":"$mapa","canais":$json}""")
    /** Deja pasar el tiempo (con latidos) hasta que pregunte por los canales, como mucho [maxMs]; true si preguntó. */
    private fun hastaQuePregunte(maxMs: Long): Boolean {
        val antes = pedidos().count { it.endsWith("@c") }; var t = 0L
        while (t < maxMs) { llega(ServidorFalso.pingLive()); pasar(10_000); t += 10_000; if (pedidos().count { it.endsWith("@c") } > antes) return true }
        return false
    }

    private fun login() {
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 0, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    private fun enLaCiudad() {
        sesion.revisarCanales = true
        sesion.esMapaDeCaza = { it.startsWith("prt_fild") || it.startsWith("pay_d03") }
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj); login()
    }

    /** Cazando en [mapa], canal 1, con la conexión estable. */
    private fun cazandoEnElCanal1(mapa: String = "prt_fild01") {
        enLaCiudad()
        sesion.viajarYCazar("$mapa@c1")
        llega(ServidorFalso.cambioDeMapa("$mapa.gat"))
        vivo(70_000)
    }

    @Test fun `al viajar entra al canal con mas gente que no este lleno`() {
        enLaCiudad()
        sesion.viajarYCazar("prt_fild01")
        assertEquals("prt_fild01@c", pedidos().last())
        llega(canales("""[{"n":1,"jogadores":30,"lotado":true},{"n":2,"jogadores":22},{"n":3,"jogadores":12}]"""))
        assertEquals("prt_fild01@c2", viajes().last(), lineas())
        assertTrue("Elijo el 2" in lineas(), lineas())
        // Lo que vio al elegir: con cuántos compite ahí y cuántos hay en todo el mapa (para estimar el canal de los mapas sin ver).
        val e = eventos.filterIsInstance<Evento.Canal>().last()
        assertEquals(22, e.jugadores); assertEquals(64, e.total)
    }

    @Test fun `cazando se pasa al canal que tiene bastante mas gente`() {
        cazandoEnElCanal1()
        assertTrue(hastaQuePregunte(16 * 60_000), "a los 15 min pregunta")
        // En el 1 está ella con 2 más; en el 2 hay 14; el 3 está lleno.
        llega(canales("""[{"n":1,"jogadores":3},{"n":2,"jogadores":14},{"n":3,"jogadores":30,"lotado":true}]"""))
        assertEquals("prt_fild01@c2", viajes().last(), lineas())
        assertTrue("me cambio al 2" in lineas(), lineas())
        assertTrue("donde hay más jugadores el juego pone más monstruos" in lineas(), lineas())
    }

    @Test fun `con poca diferencia se queda en su canal`() {
        cazandoEnElCanal1()
        val viajesAntes = viajes().size
        assertTrue(hastaQuePregunte(16 * 60_000))
        // En el 1 está ella con 3 más; en el 2 hay 5: dos de diferencia, pero no el doble.
        llega(canales("""[{"n":1,"jogadores":4},{"n":2,"jogadores":5}]"""))
        assertEquals(viajesAntes, viajes().size, lineas())
        // Lo que vio en su canal queda como con cuántos compite: los 3 que no son ella.
        assertEquals(3, eventos.filterIsInstance<Evento.Canal>().last().jugadores)
        // Tampoco se va del canal con más gente a uno más vacío (lo que hacía antes).
        assertTrue(hastaQuePregunte(16 * 60_000))
        llega(canales("""[{"n":1,"jogadores":12},{"n":2,"jogadores":1}]"""))
        assertEquals(viajesAntes, viajes().size, lineas())
    }

    @Test fun `donde los monstruos tardan en volver sigue entrando al canal mas vacio`() {
        // La Guarida de los Jefes: los que vuelven (cada 10 a 20 min) se reparten entre los del canal.
        sesion.tardanEnVolver = { it == "pay_d03_i" }
        enLaCiudad()
        sesion.viajarYCazar("pay_d03_i")
        llega(canales("""[{"n":1,"jogadores":12},{"n":2,"jogadores":3}]""", "pay_d03_i"))
        assertEquals("pay_d03_i@c2", viajes().last(), lineas())
        assertTrue("Elijo el 2, el más vacío: aquí los monstruos tardan en volver y se reparten." in lineas(), lineas())
        val e = eventos.filterIsInstance<Evento.Canal>().last()
        assertEquals(3, e.jugadores); assertEquals(false, e.masGente)
        // Y cazando ahí, se pasa a otro si tiene bastante menos gente.
        llega(ServidorFalso.cambioDeMapa("pay_d03_i.gat"))
        vivo(70_000)
        assertTrue(hastaQuePregunte(16 * 60_000))
        llega(canales("""[{"n":1,"jogadores":1},{"n":2,"jogadores":9}]""", "pay_d03_i"))
        assertEquals("pay_d03_i@c1", viajes().last(), lineas())
    }

    @Test fun `al llegar y en cada revision lee la poblacion de su canal y la anota`() {
        cazandoEnElCanal1()
        // Recién llegada pide la ficha del mapa (el nombre solo, como el Mapa de Caza del juego).
        assertEquals(1, pedidos().count { it == "prt_fild01" }, pedidos().toString())
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_MONSTROS, """{"v":3,"mapa":"prt_fild01","base":140,"ate":280,"jogadores":12,
            "contagemDoCanal":{"n":1,"onde":"aqui"},"mvp":null,
            "monstros":[{"mobId":1002,"nome":"Poring","quantidade":90,"drops":[]},{"mobId":1063,"nome":"Lunático","quantidade":78}]}"""))
        assertTrue("Población de prt_fild01 (canal 1): 168 monstruos con 12 jugador(es); la base del mapa es 140 y llega hasta 280." in lineas(), lineas())
        val p = sesion.poblacionDe("prt_fild01.gat")!!
        assertEquals(140, p.base); assertEquals(280, p.hasta); assertEquals(12, p.jugadores); assertEquals(168, p.monstruos)
        assertEquals(true, p.crece); assertTrue(p.aqui)
        // No viaja ni cambia nada por la ficha.
        assertEquals(listOf("prt_fild01@c1"), viajes())
        // En la revisión de cada 15 min pide los canales y, otra vez, la población.
        assertTrue(hastaQuePregunte(16 * 60_000))
        assertEquals(2, pedidos().count { it == "prt_fild01" }, pedidos().toString())
    }

    @Test fun `si el servidor dice que la poblacion de un mapa no crece, ahi entra al mas vacio`() {
        enLaCiudad()
        // El tope igual a la base: en ese mapa no hay más monstruos con más gente (el juego no muestra «até»).
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_MONSTROS, """{"v":3,"mapa":"prt_fild01","base":140,"ate":140,"jogadores":22,"contagemDoCanal":{"n":1,"onde":"la"}}"""))
        assertEquals(false, sesion.poblacionDe("prt_fild01")!!.crece)
        assertTrue("Población de prt_fild01 (canal 1, al que entraría): 22 jugador(es); la base del mapa es 140 y no crece con la gente." in lineas(), lineas())
        sesion.viajarYCazar("prt_fild01")
        llega(canales("""[{"n":1,"jogadores":22},{"n":2,"jogadores":5}]"""))
        assertEquals("prt_fild01@c2", viajes().last(), lineas())
        assertTrue("Elijo el 2, el más vacío: en este mapa la población no crece con la gente." in lineas(), lineas())
    }

    @Test fun `sin el tope en la ficha vale la regla general del juego`() {
        enLaCiudad()
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_MONSTROS, """{"v":3,"mapa":"prt_fild01","base":140,"jogadores":22}"""))
        assertEquals(null, sesion.poblacionDe("prt_fild01")!!.crece)
        assertTrue("Población de prt_fild01: 22 jugador(es); la base del mapa es 140." in lineas(), lineas())
        sesion.viajarYCazar("prt_fild01")
        llega(canales("""[{"n":1,"jogadores":22},{"n":2,"jogadores":5}]"""))
        assertEquals("prt_fild01@c1", viajes().last(), lineas())
    }

    @Test fun `elige el de mas gente que no este lleno y con la misma gente el de numero mas bajo`() {
        val c = { n: Int, j: Int, lleno: Boolean -> Canales.Canal(n, j, lleno) }
        val lista = listOf(c(1, 30, true), c(2, 18, false), c(3, 18, false), c(4, 2, false))
        assertEquals(2, Canales.elegir(lista, masGente = true)!!.n)
        assertEquals(4, Canales.elegir(lista, masGente = false)!!.n)
        assertEquals(null, Canales.elegir(listOf(c(1, 30, true)), masGente = true))
        // Un canal lleno donde entra tu grupo no cuenta como lleno (el juego da 5 lugares más al grupo).
        val (_, conGrupo) = Canales.leer("""{"v":3,"canaisDe":"prt_fild01","canais":[{"n":1,"jogadores":30,"lotado":true,"grupoEntra":true},{"n":2,"jogadores":4}]}""")!!
        assertEquals(1, Canales.elegir(conGrupo, masGente = true)!!.n)
        // Cambiarse solo con bastante diferencia: 2 o más, y el doble.
        assertTrue(Canales.convieneCambiar(0, c(2, 2, false), masGente = true))
        assertTrue(Canales.convieneCambiar(5, c(2, 10, false), masGente = true))
        assertTrue(!Canales.convieneCambiar(0, c(2, 1, false), masGente = true))
        assertTrue(!Canales.convieneCambiar(3, c(2, 5, false), masGente = true))
        assertTrue(!Canales.convieneCambiar(10, c(2, 2, false), masGente = true))
        assertTrue(Canales.convieneCambiar(10, c(2, 5, false), masGente = false))
        assertTrue(!Canales.convieneCambiar(5, c(2, 3, false), masGente = false))
    }

    @Test fun `la poblacion solo sale de una ficha de mapa con su base y sus jugadores`() {
        // La lista de canales no es una ficha.
        assertEquals(null, Canales.leerPoblacion("""{"v":3,"canaisDe":"prt_fild01","canais":[{"n":1,"jogadores":3}]}"""))
        assertEquals(null, Canales.leerPoblacion("no es json"))
        assertEquals(null, Canales.leerPoblacion("""{"v":3,"mapa":"prt_fild01","monstros":[]}"""))
        assertEquals(null, Canales.leerPoblacion("""{"v":3,"mapa":"prt_fild01","base":-1,"jogadores":3}"""))
        assertEquals(null, Canales.leerPoblacion("""{"v":3,"mapa":"prt_fild01","base":"140","jogadores":3}"""))
        assertEquals(null, Canales.leerPoblacion("""{"v":3,"mapa":"prt_fild01","base":140.5,"jogadores":3}"""))
        // Con el MVP del mapa (solo vive en el canal 1) y en un canal que no es el suyo.
        val p = Canales.leerPoblacion("""{"v":3,"mapa":"moc_pryd04","base":60,"ate":95,"jogadores":0,"contagemDoCanal":{"n":3,"onde":"destino","novo":true},
            "monstros":[{"mobId":1,"quantidade":35},{"mobId":2,"quantidade":25},{"mobId":3}],"mvp":{"mobId":9,"quantidade":1}}""")!!
        assertEquals(Canales.Poblacion("moc_pryd04", 60, 95, 0, 61, 3, false), p)
        assertEquals("Población de moc_pryd04 (canal 3, al que entraría): 61 monstruos con 0 jugador(es); la base del mapa es 60 y llega hasta 95.", p.texto())
    }

    @Test fun `la estimacion del canal al que entra cuenta el de mas gente y lo aprende aparte`() {
        // De los que hay en todo el mapa (el catálogo), los que suele haber en el canal con más gente que no está lleno.
        assertEquals(0, Competencia.conMasGente(0))
        assertEquals(1, Competencia.conMasGente(1))
        assertEquals(3, Competencia.conMasGente(5))    // visto: 3 y 2
        assertEquals(22, Competencia.conMasGente(44))  // visto: 19, 9 y 16
        assertEquals(29, Competencia.conMasGente(300)) // un canal que no está lleno no llega a 30
        assertEquals(9, Competencia.conMasGente(44, 0.2))
        val m = MemoriaDeMapas()
        assertEquals(0.5, m.parteConMasGente, 1e-9)
        repeat(20) { m.canal(20, 50, masGente = true) } // siempre el 40 %
        assertTrue(m.parteConMasGente in 0.40..0.43, "parte ${m.parteConMasGente}")
        // Lo del canal más vacío (la Guarida de los Jefes) se aprende aparte: no lo mueve.
        assertEquals(0.2, m.parteDelCanal, 1e-9)
        repeat(20) { m.canal(5, 50) }
        assertTrue(m.parteDelCanal < 0.13 && m.parteConMasGente in 0.40..0.43)
        val leida = MemoriaDeMapas.leer(m.aTexto())
        assertEquals(m.parteConMasGente, leida.parteConMasGente, 1e-9)
        assertEquals(m.parteDelCanal, leida.parteDelCanal, 1e-9)
        // Lo guardado por una versión de antes no trae la parte nueva: empieza en la inicial.
        assertEquals(0.5, MemoriaDeMapas.leer("""{"k":0.004,"c":[10,50],"mapas":{}}""").parteConMasGente, 1e-9)
    }
}
