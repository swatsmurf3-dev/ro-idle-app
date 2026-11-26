package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tu principal juega en el navegador y la app solo conecta a tus acompañantes (p. ej. un sacerdote de apoyo). */
class LiderEnNavegadorTest {
    private val cfg = ConfigDeGrupo(true, "LiderNav", setOf("LiderNav", "SacerdoteNav"), liderExterno = true)
    private val sinGrupo = EstadoDeGrupo(false, false, emptyList(), null, null)

    /** La entrada directa de un líder de esta misma app es global: que no la deje otra prueba. */
    @Before fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun lista(vararg g: JSONObject) = JSONObject().put("grupos", JSONArray(g.toList())).put("meu", JSONObject.NULL).toString()
    private fun grupo(id: Long, nombre: String, lider: String, privado: Boolean = false, anunciado: Boolean = true, miembros: List<String> = listOf(lider)) =
        JSONObject().put("grupoId", id).put("nome", nombre).put("liderNome", lider).put("privado", privado).put("anunciado", anunciado)
            .put("membros", JSONArray(miembros.map { JSONObject().put("nome", it).put("nivel", 40).put("ehLider", it == lider) }))

    @Test fun leeLaListaDeGruposDelJuego() {
        val l = GrupoDeLaLista.leer(lista(grupo(7, "Los Pros", "LiderNav", miembros = listOf("LiderNav", "Otro")), grupo(9, "", "Ajeno", privado = true, anunciado = false)))
        assertEquals(2, l.size)
        assertEquals(GrupoDeLaLista(7, "Los Pros", "LiderNav", false, false, listOf("LiderNav", "Otro")), l[0])
        assertTrue(l[1].privado && l[1].cerrado && l[1].nombre.isEmpty())
        assertTrue(l[0].esDe("otro") && !l[0].esDe("SacerdoteNav"))
        assertTrue(GrupoDeLaLista.leer("no es json").isEmpty())
    }

    @Test fun entraSoloAlGrupoPublicoDeTuLider() {
        val c = CoordinadorDeGrupo(cfg)
        // Sin grupo: primero pide la lista de grupos.
        assertTrue(CoordinadorDeGrupo.Accion.PedirListaDeGrupos in c.tic(100_000, "SacerdoteNav", "pay_dun00", sinGrupo, false))
        c.alVerGrupos(GrupoDeLaLista.leer(lista(grupo(5, "Ajeno", "Otro"), grupo(7, "Los Pros", "LiderNav"))), 100_500)
        assertEquals(7L, c.grupoDelLider?.grupoId)
        val entrar = CoordinadorDeGrupo.Accion.EntrarAlGrupo(7, "", "LiderNav")
        assertTrue(entrar in c.tic(101_000, "SacerdoteNav", "pay_dun00", sinGrupo, false))
        // No insiste antes de 30 s, ni mientras está ocupado (tienda, viaje, muerte).
        assertFalse(entrar in c.tic(110_000, "SacerdoteNav", "pay_dun00", sinGrupo, false))
        c.alVerGrupos(GrupoDeLaLista.leer(lista(grupo(7, "Los Pros", "LiderNav"))), 130_500)
        assertFalse(entrar in c.tic(132_000, "SacerdoteNav", "pay_dun00", sinGrupo, true))
        assertTrue(entrar in c.tic(133_000, "SacerdoteNav", "pay_dun00", sinGrupo, false))
        // Tras tres intentos sin entrar, espera 5 min entre intentos.
        c.alVerGrupos(GrupoDeLaLista.leer(lista(grupo(7, "Los Pros", "LiderNav"))), 164_000)
        assertTrue(entrar in c.tic(164_500, "SacerdoteNav", "pay_dun00", sinGrupo, false))
        c.alVerGrupos(GrupoDeLaLista.leer(lista(grupo(7, "Los Pros", "LiderNav"))), 200_000)
        assertFalse(entrar in c.tic(200_500, "SacerdoteNav", "pay_dun00", sinGrupo, false))
        c.alVerGrupos(GrupoDeLaLista.leer(lista(grupo(7, "Los Pros", "LiderNav"))), 464_000)
        assertTrue(entrar in c.tic(464_600, "SacerdoteNav", "pay_dun00", sinGrupo, false))
        // Con una lista vieja (más de 1 min) no entra: la vuelve a pedir.
        val viejo = c.tic(900_000, "SacerdoteNav", "pay_dun00", sinGrupo, false)
        assertFalse(viejo.any { it is CoordinadorDeGrupo.Accion.EntrarAlGrupo }); assertTrue(CoordinadorDeGrupo.Accion.PedirListaDeGrupos in viejo)
    }

    @Test fun conGrupoPrivadoPideQueLoInvites() {
        val c = CoordinadorDeGrupo(cfg)
        c.alVerGrupos(GrupoDeLaLista.leer(lista(grupo(7, "Los Pros", "LiderNav", privado = true))), 100_000)
        val a = c.tic(100_500, "SacerdoteNav", "pay_dun00", sinGrupo, false)
        assertFalse(a.any { it is CoordinadorDeGrupo.Accion.EntrarAlGrupo })
        assertTrue(a.any { it is CoordinadorDeGrupo.Accion.Aviso && "invítame" in it.texto })
        // El aviso no se repite enseguida.
        assertFalse(c.tic(101_000, "SacerdoteNav", "pay_dun00", sinGrupo, false).any { it is CoordinadorDeGrupo.Accion.Aviso })
        // Su invitación se acepta aunque el grupo no lleve su nombre; la de otro grupo, no.
        assertTrue(c.aceptarInvitacion("Los Pros", "SacerdoteNav", 101_000))
        assertFalse(c.aceptarInvitacion("Grupo raro", "SacerdoteNav", 101_000))
        // Con el nombre del líder (el juego lo pone si el grupo no tiene nombre), como antes.
        assertTrue(CoordinadorDeGrupo(cfg).aceptarInvitacion("LiderNav", "SacerdoteNav", 101_000))
    }

    @Test fun sinLiderEnNavegadorNoBuscaGrupos() {
        val c = CoordinadorDeGrupo(cfg.copy(liderExterno = false))
        c.alVerGrupos(GrupoDeLaLista.leer(lista(grupo(7, "Los Pros", "LiderNav"))), 100_000)
        assertNull(c.grupoDelLider)
        assertFalse(c.aceptarInvitacion("Los Pros", "SacerdoteNav", 100_000))
        assertFalse(c.tic(100_500, "SacerdoteNav", "pay_dun00", sinGrupo, false).any { it is CoordinadorDeGrupo.Accion.EntrarAlGrupo })
    }

    @Test fun entrarAUnGrupoPublicoNoMandaContrasena() {
        val t = String(GrupoPaquetes.entrar(7, "").let { it.copyOfRange(4, it.size) })
        assertEquals("entrar", JSONObject(t).getString("acao")); assertFalse(JSONObject(t).has("senha"))
        val p = String(GrupoPaquetes.entrar(7, "abc123").let { it.copyOfRange(4, it.size) })
        assertEquals("abc123", JSONObject(p).getString("senha"))
    }

    private fun sesionEnMapa(red: RedFalsa, ev: ArrayList<Evento>): Pair<Sesion, (Array<out ByteArray>) -> Unit> {
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { ev += it }
        val llega = { b: Array<out ByteArray> -> s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x }) }
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), 1_000_000); s.alAbrir(red.ultima)
        llega(arrayOf(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121))); s.alAbrir(red.ultima)
        llega(arrayOf(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1)))
        llega(arrayOf(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "SacerdoteNav", 40, 8, "prontera")), ServidorFalso.estadoDelPin(0, 2000001)))
        llega(arrayOf(ServidorFalso.mapaAsignado(150001, "prontera.gat", "127.0.0.1", 5121))); s.alAbrir(red.ultima)
        llega(arrayOf(ServidorFalso.entradaAceptada3()))
        s.configDeGrupo = cfg
        return s to llega
    }

    private fun invitacion(grid: Long, nombre: String) = ServidorFalso.fijo(GrupoPaquetes.ZC_PARTY_JOIN_REQ, Escritor(28).u32(grid).cadena(nombre, 24).bytes())
    private fun respuestas(red: RedFalsa) = red.enviados.map { it.second }.filter { Lector(it).u16() == GrupoPaquetes.CZ_PARTY_JOIN_REQ_ACK }
        .map { Lector(it, 2).u32() to Lector(it, 6).u8() }

    @Test fun laSesionMiraLaListaAntesDeContestarLaInvitacion() {
        val red = RedFalsa(); val ev = ArrayList<Evento>()
        val (_, llega) = sesionEnMapa(red, ev)
        llega(arrayOf(invitacion(77, "Los Pros")))
        // No contesta todavía: pidió la lista de grupos.
        assertTrue(respuestas(red).isEmpty())
        assertTrue(red.enviados.map { it.second }.any { Lector(it).u16() == GrupoPaquetes.CZ_RAGIDLE_LFG_ACAO && "\"listar\"" in String(it, 4, it.size - 4) })
        llega(arrayOf(ServidorFalso.variable(4073, lista(grupo(7, "Los Pros", "LiderNav")).toByteArray())))
        assertEquals(listOf(77L to 1), respuestas(red))
        assertTrue(ev.filterIsInstance<Evento.Linea>().any { "acepto (es el grupo de LiderNav)" in it.texto })
    }

    @Test fun siNoEsSuGrupoLaRechazaALos5Segundos() {
        val red = RedFalsa(); val ev = ArrayList<Evento>()
        val (s, llega) = sesionEnMapa(red, ev)
        llega(arrayOf(invitacion(88, "Grupo raro")))
        s.tic(1_003_000)
        assertTrue(respuestas(red).isEmpty())
        s.tic(1_006_000)
        assertEquals(listOf(88L to 0), respuestas(red))
        // Con el nombre del líder se acepta enseguida, como antes.
        llega(arrayOf(invitacion(99, "LiderNav")))
        assertEquals(99L to 1, respuestas(red).last())
    }
}
