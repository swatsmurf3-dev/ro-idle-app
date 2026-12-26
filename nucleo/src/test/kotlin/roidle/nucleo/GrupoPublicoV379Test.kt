package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.379 (Angel: «busca porque entraron 2 ajenos al grupo»): en un grupo «Público» entra cualquiera de su nivel por el Buscador de Grupos, sin
 * invitación. La app no leía quién puede entrar (`grupo.visibilidade`) y solo le ponía contraseña al grupo si faltaba uno de los tuyos: con los
 * cuatro adentro, uno creado a mano en el juego («Público» viene marcado) o con el paquete clásico se quedaba abierto. Ahora lo pasa a «Privado»
 * y saca a los que entraron solos.
 */
class GrupoPublicoV379Test {
    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private val mios = setOf("Escudo", "Espada", "Arco", "Vara")
    private val cfg = ConfigDeGrupo(true, "Escudo", mios)
    private fun m(nombre: String, cuenta: Long, nivel: Int = 50, online: Boolean = true) =
        MiembroDeGrupo(nombre, "pay_fild10", online, true, nombre == "Escudo", nombre == "Escudo", cuenta, nivel, 1)
    private val losCuatro = listOf(m("Escudo", 1), m("Espada", 2), m("Arco", 3), m("Vara", 4, 46))
    private fun estado(visibilidad: String, miembros: List<MiembroDeGrupo> = losCuatro, soyLider: Boolean = true) =
        EstadoDeGrupo(true, soyLider, miembros, 1, 1, llamaAlViajar = true, nombre = "Escudo", visibilidad = visibilidad)
    private fun CoordinadorDeGrupo.en(ahora: Long, e: EstadoDeGrupo, trabado: Boolean = false) = tic(ahora, "Escudo", "pay_fild10", e, false, trabado = trabado)
    private fun List<CoordinadorDeGrupo.Accion>.contrasena() = filterIsInstance<CoordinadorDeGrupo.Accion.PonerContrasena>().singleOrNull()
    private fun List<CoordinadorDeGrupo.Accion>.expulsados() = filterIsInstance<CoordinadorDeGrupo.Accion.Expulsar>().map { it.nombre }.toSet()

    @Test fun `lee del juego quien puede entrar solo al grupo`() {
        fun de(v: String) = EstadoDeGrupo.leer("""{"eu":{"souLider":true},"grupo":{"nome":"Escudo","exp":1,"itens":1,$v"membros":[{"nome":"Escudo","ehLider":true,"souEu":true}]}}""")!!.visibilidad
        assertEquals(VisibilidadDelGrupo.PUBLICO, de(""""visibilidade":"publico","""))
        assertEquals(VisibilidadDelGrupo.PRIVADO, de(""""visibilidade":"privado","""))
        assertEquals(VisibilidadDelGrupo.CERRADO, de(""""visibilidade":"fechado","""))
        // El juego no lo dijo (o dijo otra cosa): no se sabe.
        assertEquals("", de("")); assertEquals("", de(""""visibilidade":null,""")); assertEquals("", de(""""visibilidade":"otra","""))
        // Como lo dice el juego en español.
        assertEquals(listOf("Público", "Privado", "Cerrado", ""), listOf("publico", "privado", "fechado", "").map { VisibilidadDelGrupo.texto(it) })
        // «Cerrado», como el botón de la ventana del juego.
        val p = GrupoPaquetes.cerrar()
        assertEquals(GrupoPaquetes.CZ_RAGIDLE_LFG_ACAO, Lector(p).u16()); assertEquals("""{"acao":"fechar-anuncio"}""", String(p, 4, p.size - 4))
    }

    @Test fun `el grupo en Publico se cierra con contrasena aunque no falte ninguno de los tuyos`() {
        val c = CoordinadorDeGrupo(cfg)
        val pon = c.en(1_000_000, estado("publico")).contrasena()!!
        assertTrue(pon.porPublico); assertTrue(pon.senha.matches(Regex("\\d{6}")), pon.senha)
        c.contrasenaPuesta(pon.senha)
        // El juego todavía no lo confirma: no se pide otra vez en cada revisión, sino a los 30 s (con la misma contraseña).
        assertNull(c.en(1_005_000, estado("publico")).contrasena())
        assertEquals(pon.senha, c.en(1_031_000, estado("publico")).contrasena()!!.senha)
        // Y al minuto siguiente, «Cerrado»: fuera del Buscador de Grupos.
        assertTrue(c.en(1_060_000, estado("publico")).none { it == CoordinadorDeGrupo.Accion.CerrarGrupo })
        assertTrue(CoordinadorDeGrupo.Accion.CerrarGrupo in c.en(1_092_000, estado("publico")))
        // Cerrado: nada más que hacer. Si lo vuelven a poner «Público», se cierra enseguida otra vez.
        val ya = c.en(1_100_000, estado("fechado"))
        assertTrue(ya.none { it == CoordinadorDeGrupo.Accion.CerrarGrupo || it is CoordinadorDeGrupo.Accion.PonerContrasena }, ya.toString())
        assertEquals(pon.senha, c.en(1_200_000, estado("publico")).contrasena()!!.senha)
    }

    @Test fun `el que ya esta Privado o Cerrado no se toca, ni cuando el juego no dice como esta`() {
        for (v in listOf("privado", "fechado", "")) {
            val c = CoordinadorDeGrupo(cfg)
            val a = c.en(1_000_000, estado(v)) + c.en(1_300_000, estado(v))
            assertTrue(a.none { it == CoordinadorDeGrupo.Accion.CerrarGrupo || it is CoordinadorDeGrupo.Accion.PonerContrasena || it is CoordinadorDeGrupo.Accion.Expulsar }, "$v: $a")
        }
        // Solo lo cambia el líder: el que lo sigue, no.
        val sigue = CoordinadorDeGrupo(cfg)
        val deEl = losCuatro.map { it.copy(yo = it.nombre == "Arco") }
        assertNull(sigue.tic(1_000_000, "Arco", "pay_fild10", estado("publico", deEl, soyLider = false), false).contrasena())
        // Yendo a la Torre sin Fin o adentro, el grupo no puede cambiar: espera, y al salir lo cierra.
        val torre = CoordinadorDeGrupo(cfg)
        assertNull(torre.en(1_000_000, estado("publico"), trabado = true).contrasena())
        assertTrue(torre.en(1_001_000, estado("publico")).contrasena()!!.porPublico)
    }

    @Test fun `salen los que entraron solos y se queda quien invitas despues`() {
        val c = CoordinadorDeGrupo(cfg)
        val conDos = losCuatro + m("Bruma", 91, 48) + m("Vesper", 92, 52)
        // Antes: conectados y a menos de 15 niveles, se quedaban repartiéndose la EXP y el botín.
        val a = c.en(1_000_000, estado("publico", conDos))
        assertEquals(setOf("Bruma", "Vesper"), a.expulsados())
        assertTrue(a.filterIsInstance<CoordinadorDeGrupo.Accion.Expulsar>().all { "Público" in it.porque && "tuyos" in it.paraQue }, a.toString())
        assertEquals("hay 2 que no son tuyos (Bruma y Vesper): entraron por el Buscador de Grupos con el grupo en «Público»; los saco y paso el grupo a «Privado», con contraseña",
            c.ajenos("Escudo", estado("publico", conDos)))
        // Uno sigue adentro con el grupo ya cerrado: se vuelve a sacar a los 30 s. Y otro que se coló justo antes del cierre, también.
        val ultimo = estado("privado", losCuatro + m("Bruma", 91, 48) + m("Colado", 93, 50))
        assertEquals(setOf("Colado"), c.en(1_010_000, ultimo).expulsados())
        assertEquals(setOf("Bruma", "Colado"), c.en(1_041_000, ultimo).expulsados())
        // Con el grupo cerrado, a quien invitas tú no se le toca.
        assertTrue(c.en(1_050_000, estado("privado")).expulsados().isEmpty())
        val conAmigo = estado("privado", losCuatro + m("Amigo", 94, 55))
        assertTrue(c.en(1_060_000, conAmigo).expulsados().isEmpty())
        assertTrue(c.en(1_400_000, conAmigo).expulsados().isEmpty())
        assertEquals("hay 1 que no es tuyo (Amigo); el grupo está en «Privado»: entra quien tenga la contraseña o quien invite su líder", c.ajenos("Escudo", conAmigo))
        assertNull(c.ajenos("Escudo", estado("privado")))
        assertNull(c.ajenos("Arco", conAmigo)) // lo dice quien lleva el grupo
    }

    @Test fun `ninguno de tus personajes cuenta como ajeno`() {
        // Una cuenta con su lugar en blanco que todavía no se conectó, la que juegas a mano y una de otro de tus grupos.
        val c = CoordinadorDeGrupo(cfg.copy(misPersonajes = setOf("Escudo", "Espada"), vistos = setOf("arco "), aMano = setOf("Vara"), enOtroGrupo = setOf("Bruma")))
        val e = estado("publico", losCuatro + m("Bruma", 91))
        assertTrue(c.en(1_000_000, e).expulsados().isEmpty())
        assertEquals("está en «Público» y así entra cualquiera por el Buscador de Grupos: lo paso a «Privado», con contraseña", c.ajenos("Escudo", e))
        // Estar entre los vistos no la invita: eso sigue siendo de las que conecta la app.
        assertFalse(c.en(1_050_000, estado("privado", losCuatro.filter { it.nombre != "Arco" })).any { it is CoordinadorDeGrupo.Accion.Invitar && it.nombre.trim().equals("arco", true) })
    }

    // ── La sesión: lo que le manda al juego y lo que dice ──────────────────────────────────

    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    private fun lfg() = red.enviados.map { it.second }.filter { Lector(it).u16() == GrupoPaquetes.CZ_RAGIDLE_LFG_ACAO }.map { String(it, 4, it.size - 4) }
    private fun grupo(visibilidad: String, vararg otros: Pair<String, Long>): ByteArray {
        val ms = (listOf("Escudo" to 2000001L) + otros).joinToString(",") { (n, aid) ->
            """{"nome":"$n","contaId":$aid,"nivel":50,"mapa":"prt_fild01","online":true,"vivo":true,"ehLider":${n == "Escudo"},"souEu":${n == "Escudo"}}""" }
        return ServidorFalso.json(GrupoPaquetes.ZC_RAGIDLE_GRUPO,
            """{"eu":{"souLider":true},"grupo":{"nome":"Escudo","exp":1,"itens":1,"chamaAoViajar":true,"diferenca":15,"visibilidade":"$visibilidad","membros":[$ms]}}""")
    }

    @Test fun `la sesion del lider cierra el grupo, saca al ajeno y lo dice`() {
        val aid = 2000001L; val gid = 150001L
        sesion.configDeGrupo = ConfigDeGrupo(true, "Escudo", setOf("Escudo", "Espada"))
        sesion.iniciar(Cuenta("cuenta_1", "secreta", ""), ConfigServidor(), reloj); sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121)); sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Escudo", 50, 1, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121)); sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
        sesion.viajarYCazar("prt_fild01@c1"); llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        pasar(5_000)

        llega(grupo("publico", "Espada" to 2000002L, "Bruma" to 2000091L)); pasar(2_000)
        val pedido = lfg().single { "\"acao\":\"privacidade\"" in it }
        assertTrue("\"privado\":true" in pedido && Regex("\"senha\":\"\\d{6}\"").containsMatchIn(pedido), pedido)
        // Sacar del grupo: la cuenta y el nombre (CZ_REQ_EXPEL_GROUP_MEMBER).
        val fuera = red.enviados.map { it.second }.single { Lector(it).u16() == 259 }
        assertEquals(2000091L, Lector(fuera, 2).u32()); assertEquals("Bruma", Lector(fuera, 6).cadena(24))
        assertTrue("está en «Público» y así entra cualquiera por el Buscador de Grupos: lo paso a «Privado», con contraseña" in lineas(), lineas())
        assertTrue("saco a Bruma del grupo (no es tuyo: entró por el Buscador de Grupos con el grupo en «Público»)" in lineas(), lineas())
        assertTrue("hay 1 que no es tuyo (Bruma)" in sesion.porQueNoHayGrupo()!!, sesion.porQueNoHayGrupo())

        // El juego lo acepta y manda el estado: lo dice en palabras y no se vuelve a pedir.
        llega(ServidorFalso.json(4072, """{"acao":"privacidade","ok":true}"""), grupo("privado", "Espada" to 2000002L)); pasar(8_000)
        assertTrue("el juego confirma que está en «Privado»: entra quien tenga la contraseña o quien invite su líder" in lineas(), lineas())
        assertFalse("{\"acao\":\"privacidade\"" in lineas(), lineas())
        assertEquals(1, lfg().count { "\"acao\":\"privacidade\"" in it })
        assertEquals("", sesion.porQueNoHayGrupo())
    }
}
