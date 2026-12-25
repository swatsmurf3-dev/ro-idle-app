package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.345: de cada poción de velocidad que lleva un personaje, el juego dice si la puede tomar (`consumiveis.buffs` del estado del bot). La que no
 * puede tomar no se compra, no se toma y se vende. Y la del Monje, según el motor: la de Despertar sí, la Berserk no.
 */
class PocionesSegunElJuegoV345Test {
    private val d = DatosDelJuego.delRecurso()
    private val berserk = PocionesDeVelocidad.de(657)!!
    private val despertar = PocionesDeVelocidad.de(656)!!
    private val concentracion = PocionesDeVelocidad.de(645)!!
    private val tienda = d.tiendas.first { it.id == "shop-11" }

    private fun arma(tipo: String) =
        d.objetos.first { it.equipo?.armaTipo == tipo && (it.equipo?.atk ?: 0) > 0 && it.bonus.isEmpty() && (it.efectos?.aspdPct ?: 0) == 0 }.id
    private fun luchador(clase: String, tipo: String, nivel: Int): Luchador =
        Luchador.armar(nivel, Atributos(80, 50, 40, 10, 40, 10), 7000, mapOf("ATK" to 350L, "HIT" to 170L, "ASPD" to 600L),
            listOf(EnMochila(1, arma(tipo), 5, 1, 0x02, 0)), d, clase)
    private fun elegir(clase: String, tipo: String, nivel: Int, noSirven: Set<Int> = emptySet()) =
        PocionesDeVelocidad.elegir(luchador(clase, tipo, nivel), clase, 1.0, { tienda.items[it] }, noSirven) { MotorDeCaza.rendimiento("gef_fild10", it, d, null) }

    /** Una de las de `consumiveis.buffs`, con los campos que lee el menú del bot del cliente. */
    private fun buff(id: Int, n: Int, sirve: Boolean?, motivo: String? = null, activa: Boolean = false) =
        """{"itemId":$id,"nome":"x","quantidade":$n""" + (if (sirve != null) ""","serve":$sirve""" else "") +
            ""","motivo":${motivo?.let { "\"$it\"" }},"ativo":$activa,"encanto":null,"gastaTambemPor":[],"reservaDoBot":0}"""
    private fun estado(vararg b: String) = """{"v":1,"tipo":"estado","ligado":true,"consumiveis":{"buffs":[${b.joinToString(",")}],"asa":{"quantidade":0,"vip":false}}}"""

    @Test fun `el Monje toma la de Despertar y nunca la Berserk, ni el Campeon, y el Sacerdote solo la de Concentracion`() {
        for (clase in listOf("Monk", "Champion")) {
            assertEquals(listOf(despertar, concentracion), PocionesDeVelocidad.TODAS.filter { PocionesDeVelocidad.puede(it, clase, 99) }, clase)
            val e = assertNotNull(elegir(clase, "Knuckle", 95))
            assertEquals(despertar, e.comprar)
            assertTrue(berserk !in e.sirven)
        }
        for (clase in listOf("Acolyte", "Priest", "High_Priest"))
            assertEquals(listOf(concentracion), PocionesDeVelocidad.TODAS.filter { PocionesDeVelocidad.puede(it, clase, 99) }, clase)
    }

    @Test fun `lee lo que el juego dice de cada una, y sin decirlo no es que no`() {
        val b = assertNotNull(EstadoBot.leer(estado(buff(656, 7, true, activa = true), buff(657, 2, false, "classe"), buff(645, 1, null)))?.buffs)
        assertEquals(listOf(BuffDelBot(656, 7, true, null, true), BuffDelBot(657, 2, false, "classe", false)), b)
        assertEquals(emptyList(), EstadoBot.leer(estado())?.buffs)
        assertNull(EstadoBot.leer("""{"v":1,"tipo":"status","status":{"codigo":"atacando"}}""")?.buffs)
        assertEquals("Tomando poción de velocidad", EstadoBot.leer("""{"v":1,"tipo":"status","ligado":true,"status":{"codigo":"mantendo-pocao-de-velocidade"}}""")?.frase())
    }

    @Test fun `la que no puede tomar no se elige, y la del nivel vuelve al subir`() {
        val dichas = ArrayList<String>()
        val juego = PocionesDeVelocidad.SegunElJuego()
        assertEquals(emptySet(), juego.noSirven(15, 76))
        juego.alEstado(listOf(BuffDelBot(656, 8, false, "classe"), BuffDelBot(645, 1, true), BuffDelBot(12020, 1, false, "classe")), 15, 76) { dichas += it }
        assertEquals(setOf(656), juego.noSirven(15, 76))
        assertEquals(setOf(656), juego.noSirven(15, 90))
        assertEquals(false, juego.sirve(656, 15)); assertEquals(true, juego.sirve(645, 15)); assertNull(juego.sirve(657, 15))
        assertEquals(listOf("Velocidad: el juego dice que no puedo tomar la Poción para Despertar (mi clase no la usa): no la compro más y vendo las que me quedan.",
            "Velocidad: el juego confirma que puedo tomar la Poción de Concentración."), dichas)
        // Lo mismo otra vez: no lo repite.
        juego.alEstado(listOf(BuffDelBot(656, 8, false, "classe"), BuffDelBot(645, 1, true)), 15, 77) { dichas += it }
        assertEquals(2, dichas.size)
        // Con otra clase (cambió de clase) no vale lo de antes.
        assertEquals(emptySet(), juego.noSirven(4016, 77)); assertNull(juego.sirve(656, 4016))
        // Elige entre las otras.
        assertEquals(listOf(concentracion), elegir("Monk", "Knuckle", 76, setOf(656))?.sirven)
        assertNull(elegir("Monk", "Knuckle", 76, setOf(656, 645)))
        // Por el nivel: hasta que suba.
        juego.alEstado(listOf(BuffDelBot(657, 1, false, "nivel")), 7, 84) { dichas += it }
        assertEquals("Velocidad: el juego dice que con mi nivel (84) todavía no puedo tomar la Poción Berserk: la dejo hasta subir.", dichas.last())
        assertEquals(setOf(657), juego.noSirven(7, 84))
        assertEquals(emptySet(), juego.noSirven(7, 85))
    }

    @Test fun `la linea del informe`() {
        val e = PocionesDeVelocidad.Eleccion(despertar, listOf(despertar, concentracion), 11.6, 3000)
        val bolsa = listOf(EnMochila(2, 656, 2, 7, 0L, 0), EnMochila(3, 657, 2, 1, 0L, 0))
        assertEquals("Poción para Despertar (+12 % de EXP por hora, 3.000 z por hora) · lleva 7 · puesta (+15 % de velocidad de ataque) · el juego confirma que la puede tomar",
            PocionesDeVelocidad.resumen(e, bolsa, setOf(despertar.estado)) { if (it == 656) true else null })
        assertEquals("Poción para Despertar (+12 % de EXP por hora, 3.000 z por hora) · no lleva · ninguna puesta · el juego dice que no puede tomar: Poción Berserk",
            PocionesDeVelocidad.resumen(e, emptyList(), emptySet()) { if (it == 657) false else null })
        assertEquals("el juego dice que no puede tomar: Poción Berserk", PocionesDeVelocidad.resumen(null, bolsa, emptySet()) { if (it == 657) false else null })
        assertEquals("", PocionesDeVelocidad.resumen(null, bolsa, emptySet()) { null })
    }

    // ── La sesión ──

    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); repeat(10) { reloj += 1000; sesion.tic(reloj) } } }
    private fun usados() = red.enviados.map { it.second }.filter { it.size >= 2 && Lector(it).u16() == 0x0439 }.map { Lector(it, 2).u16() }
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().map { it.texto }.filter { it.startsWith("Velocidad") }
    private fun bot(json: String) = ServidorFalso.json(Id.ZC_RAGIDLE_BOT, json)

    private fun entrar(vararg bolsa: Triple<Int, Int, Int>) {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Draus", 76, 15, "gef_fild10")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "gef_fild10", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        llega(ServidorFalso.estado(0, Atributos(80, 50, 40, 10, 40, 1)), bot("""{"v":1,"ligado":true}"""))
        val e = Escritor(1 + 34 * bolsa.size).u8(0)
        bolsa.forEach { (i, id, n) -> e.u16(i).u32(id.toLong()).u8(3).u16(n).u32(0).u32(0).u32(0).u32(0).u32(0).u32(0).u8(0) }
        llega(ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_NORMAL, e.bytes()))
    }

    @Test fun `la sesion no toma la que el juego dijo que no puede, y sigue con la otra`() {
        entrar(Triple(4, 645, 3), Triple(5, 656, 8))
        sesion.velocidad = PocionesDeVelocidad.Eleccion(despertar, listOf(despertar, concentracion), 12.0, 3000)
        llega(bot(estado(buff(656, 8, false, "classe"), buff(645, 3, true))))
        assertEquals(setOf(656), sesion.velocidadQueNoSirve)
        assertEquals(false, sesion.velocidadSirve(656)); assertEquals(true, sesion.velocidadSirve(645)); assertNull(sesion.velocidadSirve(657))
        vivo(80_000)
        assertEquals(listOf(4), usados(), "la de Concentración, no la de Despertar")
        assertEquals(1, lineas().count { "no puedo tomar la Poción para Despertar" in it }, lineas().toString())
    }

    @Test fun `la que confirma el juego se toma como siempre`() {
        entrar(Triple(5, 656, 8))
        sesion.velocidad = PocionesDeVelocidad.Eleccion(despertar, listOf(despertar, concentracion), 12.0, 3000)
        llega(bot(estado(buff(656, 8, true))))
        assertEquals(emptySet(), sesion.velocidadQueNoSirve)
        vivo(80_000)
        assertEquals(listOf(5), usados())
        assertEquals("Velocidad: el juego confirma que puedo tomar la Poción para Despertar.", lineas().first())
    }
}
