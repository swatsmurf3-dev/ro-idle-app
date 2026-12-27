package roidle.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import roidle.app.ui.AccionAviso
import roidle.app.ui.CambioBot
import roidle.app.ui.Demo
import roidle.app.ui.EstadoPj
import roidle.app.ui.InterruptorPropio
import roidle.app.ui.UltimoHecho
import roidle.app.ui.VistaPersonaje
import roidle.nucleo.LoQueHaceCadaUno
import roidle.nucleo.MandoDelGrupo.Ficha
import roidle.nucleo.MandoDelGrupo.Pedido
import roidle.nucleo.MandoDelGrupo.Respuesta

/**
 * v1.386 (Angel: «desde el teléfono del líder pueda configurar incluso lo de sus personajes … verlos también aquí»): lo que va y viene entre los dos teléfonos. La
 * ficha llega como la armó la otra app, aunque no sean de la misma versión; cada cosa que se toca se escribe y se lee igual; y en el que lleva el grupo se ve al
 * tocarla, y vuelve a como estaba si el otro no la hizo.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FichasEntreTelefonosV386Test {
    @Before @After fun deCero() { LosDeAlla.fichas = emptyList(); LosDeAlla.sinLeer = false }

    private fun de(nombre: String) = Demo.personajes().first { it.nombre == nombre }
    private fun viaja(v: VistaPersonaje) = FichaEntreTelefonos.leer(FichaEntreTelefonos.escribir(v))

    // ── La ficha ──

    @Test fun `la ficha llega como la armo la otra app`() {
        for (v in Demo.personajes()) assertEquals(v, viaja(v))
        // Con lo que solo va al otro teléfono, y con un número que no se pudo sacar.
        val v = de("Lumen").copy(soloApoyo = true, pausado = true, expHoraValor = Double.NaN,
            haceSolo = listOf(InterruptorPropio("pase", "Hacer el pase", true, true, UltimoHecho(1_700_000_000_000L, "Reclamó 3 premios del pase."))))
        assertEquals(v, viaja(v))
        // Va por partes, una por cada cosa: así se mandan solo las que cambian.
        val partes = FichaEntreTelefonos.escribir(v).partes
        assertEquals(setOf("hp"), FichaEntreTelefonos.escribir(v.copy(hp = 17)).partes.filter { (k, t) -> partes[k] != t }.keys)
    }

    @Test fun `con una app de otra version se lee lo que se conoce`() {
        val v = de("Bruma"); val f = FichaEntreTelefonos.escribir(v)
        // De una más nueva: trae partes, y cosas dentro de una parte, que esta no conoce.
        val resumen = JSONObject(f.partes.getValue("resumen")).put("clima", "nublado").toString()
        assertEquals(v, FichaEntreTelefonos.leer(Ficha(v.nombre, f.partes + ("mascota" to """{"nombre":"Poring"}""") + ("resumen" to resumen))))
        // De una más vieja: le falta algo que se agregó después.
        assertEquals(v.copy(soloApoyo = null, haceSolo = emptyList()), FichaEntreTelefonos.leer(Ficha(v.nombre, f.partes - "soloApoyo" - "haceSolo")))
        // Sin algo que hace falta, o con un estado que no conoce, no se inventa: no se lee.
        assertNull(FichaEntreTelefonos.leer(Ficha(v.nombre, f.partes - "hp")))
        assertNull(FichaEntreTelefonos.leer(Ficha(v.nombre, f.partes + ("estado" to "\"DURMIENDO\""))))
        assertNull(FichaEntreTelefonos.leer(Ficha(v.nombre, f.partes + ("estado" to "{roto"))))
    }

    @Test fun `el que lleva el grupo lee las que llegan y avisa si alguna no la entiende`() {
        val app = MandoEnLaApp(org.robolectric.RuntimeEnvironment.getApplication())
        val f = Demo.personajes().map { FichaEntreTelefonos.escribir(it) }
        app.llegaron(f.take(2))
        assertEquals(listOf("Arkan", "Bruma"), LosDeAlla.fichas.map { it.nombre }); assertFalse(LosDeAlla.sinLeer)
        // La que no cambió no se lee otra vez: es la misma.
        val bruma = LosDeAlla.fichas[1]
        app.llegaron(listOf(f[3], f[1]))
        assertEquals(listOf("Lumen", "Bruma"), LosDeAlla.fichas.map { it.nombre }); assertSame(bruma, LosDeAlla.fichas[1])
        app.llegaron(listOf(f[1], Ficha("Vesper", f[2].partes - "hp")))
        assertEquals(listOf("Bruma"), LosDeAlla.fichas.map { it.nombre }); assertTrue(LosDeAlla.sinLeer)
        app.llegaron(emptyList())
        assertTrue(LosDeAlla.fichas.isEmpty()); assertFalse(LosDeAlla.sinLeer)
    }

    // ── Lo que se toca ──

    @Test fun `cada cosa que se toca se escribe y se lee igual`() {
        val cambios = CambiosDelBot(2, 45, 20, listOf(5, 7), false, 9, mapOf(501 to true, 502 to false), mapOf(505 to true), mapOf("1013" to true))
        val todos = LoQueHaceCadaUno.PARTES.flatMap { listOf(PedidoDeFicha.Solo(it.clave, true), PedidoDeFicha.Solo(it.clave, false)) } + listOf(PedidoDeFicha.Apoyo(true),
            PedidoDeFicha.Build("templario-crux"), PedidoDeFicha.Build(null), PedidoDeFicha.Piloto(true), PedidoDeFicha.Mision("contrato-lobo", false),
            PedidoDeFicha.Entregar("eden-3"), PedidoDeFicha.Aviso(AccionAviso.COMPRAR_MUNICION), PedidoDeFicha.Refinar(4, 1101, 7), PedidoDeFicha.Limite(4, 1101, 6),
            PedidoDeFicha.Poner("a0-3", 2502), PedidoDeFicha.Municion, PedidoDeFicha.Bot(cambios), PedidoDeFicha.Bot(CambiosDelBot()), PedidoDeFicha.BotOriginal, PedidoDeFicha.Pausar(true))
        // Los 13 interruptores de cada personaje: también las cartas y el Álbum.
        assertEquals(setOf("equipo", "farmeo", "pase", "cartas", "misiones", "pracas", "monedas", "armazem", "culinaria", "velocidad", "montura", "album", "codex"),
            todos.filterIsInstance<PedidoDeFicha.Solo>().map { it.parte }.toSet())
        for (p in todos) {
            val (que, datos) = PedidoDeFicha.escribir(p)
            assertEquals(p, PedidoDeFicha.leer(Pedido(1, "Bruma", que, JSONObject(datos.toString()))))
        }
        assertEquals("cada uno, con su nombre", todos.map { it::class }.toSet().size, todos.map { PedidoDeFicha.escribir(it).first }.toSet().size)
        // Lo que pide una app más nueva y esta no conoce, no se hace.
        assertNull(PedidoDeFicha.leer(Pedido(1, "Bruma", "bailar", JSONObject().put("que", "bailar"))))
        assertNull(PedidoDeFicha.leer(Pedido(1, "Bruma", "solo", JSONObject().put("que", "solo"))))
        assertNull(PedidoDeFicha.leer(Pedido(1, "Bruma", "aviso", JSONObject().put("que", "aviso").put("accion", "GASTAR_TODO"))))
    }

    @Test fun `los cambios del bot van con lo que se eligio, no con uno mas o uno menos`() {
        val b = de("Arkan").botJuego!!.copy(cambiado = false)
        fun con(vararg c: CambioBot) = c.fold(CambiosDelBot() to b) { (van, se), cambio -> van.con(se, cambio).let { it to it.sobre(b) } }
        assertEquals(b, CambiosDelBot().sobre(b))
        val (c, se) = con(CambioBot.Ataque(2), CambioBot.Umbral(false, 40), CambioBot.Umbral(true, 25), CambioBot.Pocion(false, 502), CambioBot.Pocion(false, 501), CambioBot.Pocion(true, 505),
            CambioBot.PonerSkill(7), CambioBot.QuitarSkill(0), CambioBot.Recoger(false), CambioBot.Radio(30), CambioBot.Evitar("wolf"), CambioBot.Evitar("bigfoot"))
        assertEquals(CambiosDelBot(2, 40, 25, listOf(7), false, 20, mapOf(502 to true, 501 to false), mapOf(505 to false), mapOf("wolf" to true, "bigfoot" to false)), c)
        assertEquals(listOf(2, 40, 25, 20), listOf(se.modoAtaque, se.umbralHp, se.umbralSp, se.radio)); assertFalse(se.recoger); assertTrue(se.cambiado)
        assertEquals(listOf(7), se.skills.map { it.id }); assertEquals("la que se quitó vuelve a las que puede poner", listOf(0), se.disponibles.map { it.id })
        assertEquals(listOf(501 to false, 502 to true), se.pocionesHp.map { it.id to it.elegida }); assertEquals(listOf("wolf"), se.monstruos.filter { it.evitado }.map { it.especie })
        // Tocar dos veces lo mismo lo deja como estaba: no hay nada que guardar.
        assertFalse(con(CambioBot.Pocion(false, 502), CambioBot.Pocion(false, 502)).second.cambiado)
        assertFalse(con(CambioBot.QuitarSkill(0), CambioBot.PonerSkill(0)).second.cambiado)
        // Si su config ya cambió allá, queda lo que se eligió aquí y lo demás como está ahora.
        assertEquals(listOf(40, 15), CambiosDelBot(umbralHp = 40).sobre(b.copy(umbralHp = 80, umbralSp = 15)).let { listOf(it.umbralHp, it.umbralSp) })
    }

    // ── En la pantalla del que lleva el grupo ──

    /** El otro teléfono, que contesta cuando uno quiere. */
    private inner class Pantalla {
        val pedidos = ArrayList<Triple<String, PedidoDeFicha, (Respuesta) -> Unit>>()
        val dijo = ArrayList<String>(); var cambios = 0; var hayWifi = true
        val losDeAlla = LosDeAlla({ cambios++ }, { dijo += it }, { it() }) { quien, que, datos, contesta ->
            hayWifi && pedidos.add(Triple(quien, PedidoDeFicha.leer(Pedido(1, quien, que, datos))!!, contesta))
        }
        var general: (String) -> Boolean = { true }
        fun ve(nombre: String, ahora: Long = 1L, cortado: Boolean = false) = losDeAlla.vistas(1, general, ahora, cortado).first { it.nombre == nombre }
        fun contesta(i: Int, r: Respuesta) = pedidos[i].third(r)
    }

    @Test fun `se ven con su lugar aparte y con las opciones generales de este telefono`() {
        LosDeAlla.fichas = listOf(de("Bruma"), de("Vesper"))
        val p = Pantalla().apply { general = { it != "cartas" } }
        val bruma = p.ve("Bruma")
        assertEquals(listOf("ta0", LosDeAlla.LUGAR + 1, LosDeAlla.LUGAR + 1, 1), listOf(bruma.clave, bruma.lugar, bruma.ranura, bruma.grupo))
        assertTrue(bruma.deAlla); assertFalse(bruma.lider); assertFalse(bruma.sinNoticias)
        assertTrue(LosDeAlla.es(bruma.clave) && LosDeAlla.es(bruma.lugar)); assertFalse(LosDeAlla.es("a0") || LosDeAlla.es("p") || LosDeAlla.es(5) || LosDeAlla.es(null))
        assertEquals("a0", LosDeAlla.suya(bruma.clave)); assertEquals(de("Bruma").equipo.map { "t" + it.clave }, bruma.equipo.map { it.clave })
        // Apagado en las opciones de aquí, no lo hace ninguno de los dos teléfonos, aunque el suyo esté encendido.
        assertEquals(listOf("cartas"), bruma.haceSolo.filter { !it.general }.map { it.clave }); assertFalse(bruma.haceSolo.first { it.clave == "cartas" }.hace)
        // El botón de su aviso, si se puede desde aquí; «Ver Registro» o retomar al que juega a mano, no.
        assertEquals(AccionAviso.COMPRAR_MUNICION, p.ve("Vesper").aviso!!.accion)
        LosDeAlla.fichas = listOf(de("Vesper").let { it.copy(aviso = it.aviso!!.copy(accion = AccionAviso.VER_REGISTRO)) })
        assertNull(p.ve("Vesper").aviso!!.accion); assertNull(p.ve("Vesper").aviso!!.boton); assertNotNull(p.ve("Vesper").aviso!!.texto)
        assertTrue("sin el wifi, se avisa que es lo último que contó", p.ve("Vesper", cortado = true).sinNoticias)
    }

    @Test fun `se ve al tocarlo, y si no lo hizo vuelve a como estaba y dice por que`() {
        LosDeAlla.fichas = listOf(de("Bruma").copy(soloApoyo = false))
        val p = Pantalla()
        fun apoyo(si: Boolean) = p.losDeAlla.pedirle(p.ve("Bruma"), PedidoDeFicha.Apoyo(si), "apoyo", { it.copy(soloApoyo = si) })
        assertNull(apoyo(true)); assertEquals(true, p.ve("Bruma").soloApoyo); assertEquals("Bruma" to PedidoDeFicha.Apoyo(true), p.pedidos[0].let { it.first to it.second })
        // Lo hizo: su ficha, que llega antes que la respuesta, ya lo dice.
        LosDeAlla.fichas = listOf(de("Bruma").copy(soloApoyo = true)); p.contesta(0, Respuesta(true, "Bruma va solo de apoyo."))
        assertEquals(true, p.ve("Bruma").soloApoyo); assertEquals(listOf("Bruma va solo de apoyo."), p.dijo)
        // No pudo.
        assertNull(apoyo(false)); assertEquals(false, p.ve("Bruma").soloApoyo)
        p.contesta(1, Respuesta(false, "Esa cuenta ya no está guardada.")); assertEquals(true, p.ve("Bruma").soloApoyo); assertEquals("Esa cuenta ya no está guardada.", p.dijo.last())
        // Dos toques seguidos: la respuesta del primero no borra lo que se tocó después.
        apoyo(false); apoyo(true); p.contesta(2, Respuesta(true, "")); assertEquals(true, p.ve("Bruma").soloApoyo); assertEquals("sin nada que decir, no dice nada", 2, p.dijo.size)
        // Sin wifi con él, lo dice al tocarlo y no cambia nada.
        LosDeAlla.fichas = listOf(de("Bruma").copy(soloApoyo = true)); p.contesta(3, Respuesta(true, "")); p.hayWifi = false; val antes = p.cambios
        assertEquals(LosDeAlla.SIN_WIFI, apoyo(false)); assertEquals(true, p.ve("Bruma").soloApoyo); assertEquals(antes, p.cambios); assertEquals(4, p.pedidos.size)
    }

    @Test fun `un refino contesta dos veces y el que lo pidio oye las dos`() {
        LosDeAlla.fichas = listOf(de("Bruma")); val p = Pantalla(); val oyo = ArrayList<Respuesta>()
        assertNull(p.losDeAlla.pedirle(p.ve("Bruma"), PedidoDeFicha.Refinar(4, 1101, 6), alContestar = { oyo += it }))
        p.contesta(0, Respuesta(true, "", sigue = true)); p.contesta(0, Respuesta(true, "¡Salió! Espada +7.", JSONObject().put("logrado", true).put("refino", 7)))
        assertEquals(listOf(true, false), oyo.map { it.sigue }); assertEquals(emptyList<String>(), p.dijo)
    }

    @Test fun `su bot del juego se cambia aqui y va entero con Guardar en el juego`() {
        val suyo = de("Bruma").let { it.copy(botJuego = it.botJuego!!.copy(cambiado = false)) }
        LosDeAlla.fichas = listOf(suyo); val p = Pantalla(); val l = p.losDeAlla
        assertEquals("No hay cambios sin guardar.", l.guardarBot(p.ve("Bruma")))
        assertNull(l.editarBot(p.ve("Bruma"), CambioBot.Umbral(false, 45))); assertNull(l.editarBot(p.ve("Bruma"), CambioBot.Pocion(false, 502)))
        p.ve("Bruma").botJuego!!.let { b -> assertEquals(45, b.umbralHp); assertTrue(b.cambiado); assertTrue(b.pocionesHp.all { it.elegida }) }
        assertTrue("todavía no se pidió nada", p.pedidos.isEmpty())
        assertEquals("Cambios descartados.", l.deshacerBot(p.ve("Bruma"))); assertEquals(suyo.botJuego, p.ve("Bruma").botJuego)
        // Se guarda: mientras el juego lo guarda se sigue viendo como se pidió, ya sin nada pendiente cuando su ficha lo dice.
        l.editarBot(p.ve("Bruma"), CambioBot.Umbral(false, 45)); assertNull(l.guardarBot(p.ve("Bruma"), 1_000L))
        assertEquals(PedidoDeFicha.Bot(CambiosDelBot(umbralHp = 45)), p.pedidos.single().second)
        p.contesta(0, Respuesta(true, "Guardando el bot de Bruma en el juego…")); assertEquals(45, p.ve("Bruma", 2_000L).botJuego!!.umbralHp)
        LosDeAlla.fichas = listOf(suyo.copy(botJuego = suyo.botJuego!!.copy(umbralHp = 45))); assertFalse(p.ve("Bruma", 3_000L).botJuego!!.cambiado)
        LosDeAlla.fichas = listOf(suyo); assertEquals("ya no queda nada de aquello", suyo.botJuego, p.ve("Bruma", 4_000L).botJuego)
        // Si no pudo, quedan sin guardar para probar otra vez; si dijo que sí y no quedó, a los 20 s vale lo que dice su ficha.
        l.editarBot(p.ve("Bruma"), CambioBot.Radio(9)); l.guardarBot(p.ve("Bruma"), 5_000L); p.contesta(1, Respuesta(false, "Todavía no está en un mapa: espera a que entre."))
        assertEquals(9, p.ve("Bruma", 60_000L).botJuego!!.radio)
        l.guardarBot(p.ve("Bruma"), 60_000L); p.contesta(2, Respuesta(true, "Guardando…")); assertEquals(9, p.ve("Bruma", 61_000L).botJuego!!.radio)
        assertEquals(suyo.botJuego, p.ve("Bruma", 60_000L + LosDeAlla.ESPERA_MS).botJuego)
        // Con 5 habilidades no cabe otra.
        LosDeAlla.fichas = listOf(suyo.copy(botJuego = suyo.botJuego!!.copy(skills = (1..5).map { roidle.app.ui.SkillVista(it, "Habilidad", 1) })))
        assertEquals("Máximo 5 habilidades.", l.editarBot(p.ve("Bruma"), CambioBot.PonerSkill(9)))
        LosDeAlla.fichas = listOf(suyo.copy(botJuego = null, estado = EstadoPj.DETENIDO)); assertEquals("Su config llega del juego al conectar.", l.editarBot(p.ve("Bruma"), CambioBot.Radio(3)))
    }
}
