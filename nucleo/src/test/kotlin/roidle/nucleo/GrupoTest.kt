package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GrupoTest {
    private val cfg = ConfigDeGrupo(true, "Spacing", setOf("Spacing", "Herrerito"), expRepartida = true)
    private fun estado(vararg m: MiembroDeGrupo, exp: Int = 0, soyLider: Boolean = false) = EstadoDeGrupo(m.isNotEmpty(), soyLider, m.toList(), exp, 0)

    @Test
    fun `lee el estado del grupo que manda el servidor`() {
        val e = assertNotNull(EstadoDeGrupo.leer("""{"eu":{"souLider":true},"grupo":{"exp":1,"itens":0,"membros":[{"nome":"Spacing","mapa":"pay_dun00","online":true,"vivo":true,"ehLider":true,"souEu":true},{"nome":"Herrerito","mapa":"prontera","online":true,"vivo":false,"ehLider":false,"souEu":false}]}}"""))
        assertTrue(e.enGrupo); assertTrue(e.soyLider); assertEquals(1, e.exp); assertEquals("Spacing", e.lider!!.nombre)
        assertEquals(false, e.miembros[1].vivo)
        assertTrue(!EstadoDeGrupo.leer("""{"eu":{},"grupo":null}""")!!.enGrupo)
        // El reparto: elegibles y la tabla de bonos (pestaña Reparto del juego).
        val r = assertNotNull(EstadoDeGrupo.leer("""{"rateio":{"membros":2,"elegiveis":1,"totalDeReferencia":1000,"porMembro":1000},"tabela":[{"elegiveis":1,"premio":0,"porMembro":1000},{"elegiveis":2,"premio":16,"porMembro":580}],"grupo":{"membros":[{"nome":"A","ehLider":true},{"nome":"B"}]}}"""))
        assertEquals(1, r.elegibles); assertEquals(16, r.bonoPorElegibles[2])
    }

    @Test
    fun `el líder crea, invita a los suyos, reparte EXP y llama cuando están lejos`() {
        val c = CoordinadorDeGrupo(cfg)
        val a1 = c.tic(1_000_000, "Spacing", "pay_dun00", estado(), false)
        assertTrue(a1.any { it is CoordinadorDeGrupo.Accion.Crear && (it as CoordinadorDeGrupo.Accion.Crear).nombre.contains("Spacing") })
        val yo = MiembroDeGrupo("Spacing", "pay_dun00", true, true, true, true)
        val a2 = c.tic(1_100_000, "Spacing", "pay_dun00", estado(yo, soyLider = true), false)
        assertTrue(a2.contains(CoordinadorDeGrupo.Accion.Invitar("Herrerito")))
        assertTrue(a2.contains(CoordinadorDeGrupo.Accion.ReglaExp(true)))
        assertTrue(a2.contains(CoordinadorDeGrupo.Accion.ReglaBotin(true)))
        assertTrue(a2.contains(CoordinadorDeGrupo.Accion.LlamarAlViajar))
        // No vuelve a invitar enseguida.
        assertTrue(c.tic(1_130_000, "Spacing", "pay_dun00", estado(yo, soyLider = true), false).none { it is CoordinadorDeGrupo.Accion.Invitar })
        val otro = MiembroDeGrupo("Herrerito", "prontera", true, true, false, false)
        val a3 = c.tic(1_300_000, "Spacing", "pay_dun00", estado(yo, otro, exp = 1, soyLider = true), false)
        assertTrue(a3.contains(CoordinadorDeGrupo.Accion.Llamar))
        assertTrue(a3.none { it is CoordinadorDeGrupo.Accion.ReglaExp })
        // Ocupado (en la tienda): no llama.
        val c2 = CoordinadorDeGrupo(cfg)
        assertTrue(c2.tic(1_300_000, "Spacing", "pay_dun00", estado(yo, otro, exp = 1, soyLider = true), true).none { it == CoordinadorDeGrupo.Accion.Llamar })
    }

    @Test
    fun `el miembro solo acepta lo de sus personajes y va donde caza el líder`() {
        val c = CoordinadorDeGrupo(cfg)
        assertTrue(c.aceptarInvitacion("RO Idle Spacing", "Herrerito"))
        assertTrue(!c.aceptarInvitacion("Grupo de un extraño", "Herrerito"))
        assertTrue(!c.aceptarInvitacion("RO Idle Spacing", "Spacing")) // el líder no acepta invitaciones
        assertEquals(CoordinadorDeGrupo.RespuestaALlamada(7, "Spacing", null), c.contestarLlamada("""{"fase":"aberto","pedido":7,"lider":"Spacing","mapa":"pay_dun00"}""", "Herrerito"))
        // La de quien no es tuyo también se contesta, que no: callar es ir (v1.200).
        assertEquals("Desconocido no es de tus personajes", c.contestarLlamada("""{"fase":"aberto","pedido":8,"lider":"Desconocido","mapa":"x"}""", "Herrerito")?.noVoy)
        assertNull(c.contestarLlamada("""{"fase":"fechado","pedido":9,"lider":"Spacing","mapa":"x"}""", "Herrerito"))
        val lider = MiembroDeGrupo("Spacing", "pay_dun00@c2", true, true, true, false)
        val yo = MiembroDeGrupo("Herrerito", "prontera", true, true, false, true)
        val a = c.tic(2_000_000, "Herrerito", "prontera", estado(lider, yo), false)
        assertTrue(a.contains(CoordinadorDeGrupo.Accion.IrAlLider("pay_dun00")), a.toString())
        assertTrue(c.tic(2_000_000, "Herrerito", "pay_dun00", estado(lider, yo), false).none { it is CoordinadorDeGrupo.Accion.IrAlLider })
        // Apagado: nada.
        assertTrue(CoordinadorDeGrupo(cfg.copy(activo = false)).tic(1, "Herrerito", "x", estado(lider, yo), false).isEmpty())
    }

    @Test
    fun `el líder llama apenas llega a otro mapa y el miembro lo sigue enseguida`() {
        val c = CoordinadorDeGrupo(cfg)
        val yoEn = { m: String -> MiembroDeGrupo("Spacing", m, true, true, true, true) }
        val otro = MiembroDeGrupo("Herrerito", "pay_dun00", true, true, false, false)
        c.tic(1_000_000, "Spacing", "pay_dun00", estado(yoEn("pay_dun00"), otro, exp = 1, soyLider = true), false)
        // Llega a otro mapa: llama en la siguiente revisión, sin esperar.
        c.forzarLlamada()
        assertTrue(c.tic(1_005_000, "Spacing", "moc_fild13", estado(yoEn("moc_fild13"), otro, exp = 1, soyLider = true), false).contains(CoordinadorDeGrupo.Accion.Llamar))
        // Otro mapa a los 10 s: el juego pide 30 s entre llamadas (v1.190: antes con otro mapa llamaba igual y la rechazaba).
        assertTrue(c.tic(1_015_000, "Spacing", "moc_fild12", estado(yoEn("moc_fild12"), otro, exp = 1, soyLider = true), false).none { it == CoordinadorDeGrupo.Accion.Llamar })
        assertTrue(c.tic(1_036_000, "Spacing", "moc_fild12", estado(yoEn("moc_fild12"), otro, exp = 1, soyLider = true), false).contains(CoordinadorDeGrupo.Accion.Llamar))
        // El miembro: a los 25 s vuelve a intentar si sigue lejos.
        val m = CoordinadorDeGrupo(cfg)
        val lider = MiembroDeGrupo("Spacing", "moc_fild13", true, true, true, false)
        val yo = MiembroDeGrupo("Herrerito", "pay_dun00", true, true, false, true)
        assertTrue(m.tic(3_000_000, "Herrerito", "pay_dun00", estado(lider, yo), false).any { it is CoordinadorDeGrupo.Accion.IrAlLider })
        assertTrue(m.tic(3_010_000, "Herrerito", "pay_dun00", estado(lider, yo), false).none { it is CoordinadorDeGrupo.Accion.IrAlLider })
        assertTrue(m.tic(3_026_000, "Herrerito", "pay_dun00", estado(lider, yo), false).any { it is CoordinadorDeGrupo.Accion.IrAlLider })
        // Líder caído: no lo sigue (iría a la ciudad).
        val m2 = CoordinadorDeGrupo(cfg)
        assertTrue(m2.tic(1, "Herrerito", "pay_dun00", estado(lider.copy(vivo = false), yo), false).none { it is CoordinadorDeGrupo.Accion.IrAlLider })
    }

    @Test
    fun `pide las reglas hasta que el juego las confirma y lee lo que responde`() {
        val c = CoordinadorDeGrupo(cfg)
        val yo = MiembroDeGrupo("Spacing", "pay_dun00", true, true, true, true)
        val confirmado = EstadoDeGrupo(true, true, listOf(yo, MiembroDeGrupo("Herrerito", "pay_dun00", true, true, false, false)), exp = 1, itens = 1, llamaAlViajar = true)
        val a = c.tic(1_000_000, "Spacing", "pay_dun00", confirmado, false)
        assertTrue(a.none { it is CoordinadorDeGrupo.Accion.ReglaExp || it is CoordinadorDeGrupo.Accion.ReglaBotin || it == CoordinadorDeGrupo.Accion.LlamarAlViajar }, a.toString())
        val e = assertNotNull(EstadoDeGrupo.leer("""{"recado":"Regras aplicadas.","problemas":["Só o líder muda as regras."],"eu":{"souLider":true},"grupo":{"exp":1,"itens":1,"chamaAoViajar":true,"membros":[{"nome":"Spacing","ehLider":true,"souEu":true}]}}"""))
        assertEquals("Regras aplicadas.", e.recado); assertEquals(listOf("Só o líder muda as regras."), e.problemas); assertEquals(true, e.llamaAlViajar); assertEquals(1, e.itens)
        val crear = GrupoPaquetes.crearComoElJuego("RO Idle Spacing", "123456")
        assertEquals(4074, Lector(crear).u16())
        val t = String(crear, 4, crear.size - 4)
        assertTrue("\"acao\":\"criar\"" in t && "\"privado\":true" in t && "\"senha\":\"123456\"" in t, t)
        assertTrue("\"itens\":1" in String(GrupoPaquetes.reglaBotin(true), 4, GrupoPaquetes.reglaBotin(true).size - 4))
    }

    @Test
    fun `si el juego tiene de líder a otro de los tuyos, ese le pasa la corona al elegido`() {
        // Cambiaste de personajes: el elegido ahora es «Cura», pero el juego sigue con «Relekr» de líder.
        val cfg2 = ConfigDeGrupo(true, "Cura", setOf("Cura", "Relekr"))
        val relekr = MiembroDeGrupo("Relekr", "pay_dun00", true, true, true, true, cuenta = 111)
        val cura = MiembroDeGrupo("Cura", "pay_dun00", true, true, false, false, cuenta = 222)
        val c = CoordinadorDeGrupo(cfg2)
        val a = c.tic(1_000_000, "Relekr", "pay_dun00", EstadoDeGrupo(true, true, listOf(relekr, cura), 1, 1), false)
        assertTrue(a.contains(CoordinadorDeGrupo.Accion.PasarCorona(222, "Cura")), a.toString())
        // En otro mapa también (v1.200, la wiki: «a qualquer membro online, mesmo que ele esteja em outro mapa ou em outro canal»).
        val lejos = CoordinadorDeGrupo(cfg2).tic(1_000_000, "Relekr", "moc_fild13", EstadoDeGrupo(true, true, listOf(relekr.copy(mapa = "moc_fild13"), cura), 1, 1), false)
        assertTrue(lejos.contains(CoordinadorDeGrupo.Accion.PasarCorona(222, "Cura")), lejos.toString())
        // Desconectado no: no la puede recibir.
        val fuera = CoordinadorDeGrupo(cfg2).tic(1_000_000, "Relekr", "pay_dun00", EstadoDeGrupo(true, true, listOf(relekr, cura.copy(online = false)), 1, 1), false)
        assertTrue(fuera.none { it is CoordinadorDeGrupo.Accion.PasarCorona }, fuera.toString())
        // Mientras tanto, «Cura» (elegido, sin corona) no llama al grupo ni Relekr se teletransporta a sí mismo.
        val elegido = CoordinadorDeGrupo(cfg2).tic(1_000_000, "Cura", "moc_fild13", EstadoDeGrupo(true, false, listOf(relekr.copy(yo = false), cura.copy(yo = true, mapa = "moc_fild13")), 1, 1, llamaAlViajar = false), false)
        assertTrue(elegido.none { it == CoordinadorDeGrupo.Accion.Llamar }, elegido.toString())
        assertEquals(2010, Lector(GrupoPaquetes.pasarCorona(222)).u16()); assertEquals(222L, Lector(GrupoPaquetes.pasarCorona(222), 2).u32())
    }

    @Test
    fun `los paquetes salen como los del cliente`() {
        val crear = GrupoPaquetes.crear("RO Idle Spacing")
        assertEquals(28, crear.size); assertEquals(0x01e8, Lector(crear).u16())
        val si = GrupoPaquetes.aceptar(1234, true)
        assertEquals(0x02c7, Lector(si).u16()); assertEquals(1234L, Lector(si, 2).u32()); assertEquals(1, Lector(si, 6).u8())
        val inv = GrupoPaquetes.invitar("Herrerito")
        assertEquals(4043, Lector(inv).u16()); assertEquals(inv.size, Lector(inv, 2).u16())
        assertTrue(String(inv, 4, inv.size - 4).contains("\"acao\":\"convidar\""))
        assertEquals(4074, Lector(GrupoPaquetes.irAlLider()).u16())
        assertEquals(4045, Lector(GrupoPaquetes.pedirEstado()).u16())
    }
}

class GrupoSesionTest {
    @Test
    fun `la sesión acepta la invitación de tu grupo, rechaza la de un extraño y responde la llamada del líder`() {
        val red = RedFalsa(); val ev = ArrayList<Evento>(); var reloj = 1_000_000L
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), reloj); s.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Herrerito", 25, 5, "prontera")), ServidorFalso.estadoDelPin(0, 2000001))
        llega(ServidorFalso.mapaAsignado(150001, "prontera.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        s.configDeGrupo = ConfigDeGrupo(true, "Spacing", setOf("Spacing"))
        fun invitacion(grid: Long, nombre: String) = ServidorFalso.fijo(GrupoPaquetes.ZC_PARTY_JOIN_REQ, Escritor(28).u32(grid).cadena(nombre, 24).bytes())
        llega(invitacion(77, "RO Idle Spacing"))
        val ack = red.enviados.map { it.second }.last { Lector(it).u16() == GrupoPaquetes.CZ_PARTY_JOIN_REQ_ACK }
        assertEquals(77L, Lector(ack, 2).u32()); assertEquals(1, Lector(ack, 6).u8())
        llega(invitacion(88, "Grupo raro"))
        val no = red.enviados.map { it.second }.last { Lector(it).u16() == GrupoPaquetes.CZ_PARTY_JOIN_REQ_ACK }
        assertEquals(88L, Lector(no, 2).u32()); assertEquals(0, Lector(no, 6).u8())
        val json = """{"fase":"aberto","pedido":5,"lider":"Spacing","mapa":"pay_dun00","mapaRotulo":"Cueva"}""".toByteArray()
        llega(ServidorFalso.variable(GrupoPaquetes.ZC_RAGIDLE_CHAMADA, json))
        val resp = red.enviados.map { it.second }.last { Lector(it).u16() == GrupoPaquetes.CZ_RAGIDLE_GRUPO_ACAO }
        val t = String(resp, 4, resp.size - 4)
        assertTrue("\"responder-chamada\"" in t && "\"vai\":true" in t && "\"pedido\":5" in t, t)
        assertTrue(ev.filterIsInstance<Evento.Linea>().any { "el líder me llama a pay_dun00" in it.texto })
    }
}
