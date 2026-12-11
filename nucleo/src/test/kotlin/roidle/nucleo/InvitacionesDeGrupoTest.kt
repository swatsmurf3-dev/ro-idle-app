package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.210 (Angel: «revisa por qué Stravline no entra al grupo»): lo que el juego contesta a cada invitación, las invitaciones apagadas
 * («Não receber»), la invitación que quedó colgada, la cuenta que quedaba «viajando» para el líder y los nombres repetidos.
 * (Los registros compartidos entre sesiones son de toda la app: cada prueba usa nombres propios.)
 */
class InvitacionesDeGrupoTest {
    private fun yoLider(nombre: String) = MiembroDeGrupo(nombre, "in_sphinx5", true, true, true, true)
    private fun enGrupo(vararg m: MiembroDeGrupo) = EstadoDeGrupo(true, m.any { it.yo && it.lider }, m.toList(), 1, 1, llamaAlViajar = true)
    private fun sinGrupo(acepta: Boolean? = null) = EstadoDeGrupo(false, false, emptyList(), null, null, aceptaInvitaciones = acepta)
    private fun invitados(a: List<CoordinadorDeGrupo.Accion>) = a.filterIsInstance<CoordinadorDeGrupo.Accion.Invitar>().map { it.nombre }

    @Test fun `lee la respuesta del juego a la invitación y si el personaje recibe invitaciones`() {
        assertEquals(false, EstadoDeGrupo.leer("""{"eu":{"souLider":false,"aceitaConvites":false},"grupo":null}""")!!.aceptaInvitaciones)
        assertEquals(true, EstadoDeGrupo.leer("""{"eu":{"aceitaConvites":true},"grupo":null}""")!!.aceptaInvitaciones)
        assertNull(EstadoDeGrupo.leer("""{"eu":{"souLider":true},"grupo":null}""")!!.aceptaInvitaciones)
        // El paquete nuevo (u32) y el clásico (u8), como los lee el cliente.
        val nuevo = Fragmento.Paquete(GrupoPaquetes.ZC_RESPUESTA_INVITACION, Escritor(30).u16(GrupoPaquetes.ZC_RESPUESTA_INVITACION).cadena("Stravline", 24).u32(5).bytes())
        assertEquals("Stravline" to RespuestaAInvitacion.INVITACIONES_APAGADAS, RespuestaAInvitacion.leer(nuevo))
        val clasico = Fragmento.Paquete(GrupoPaquetes.ZC_RESPUESTA_INVITACION_CLASICA, Escritor(27).u16(GrupoPaquetes.ZC_RESPUESTA_INVITACION_CLASICA).cadena("Redingo", 24).u8(0).bytes())
        assertEquals("Redingo" to RespuestaAInvitacion.EN_OTRO_GRUPO, RespuestaAInvitacion.leer(clasico))
        assertTrue("apagadas las invitaciones" in RespuestaAInvitacion.texto(5, "Stravline"))
        assertTrue("no está en línea" in RespuestaAInvitacion.texto(7, "Stravline"))
        // Encender las invitaciones es la preferencia «convites» de la ventana Grupo del juego.
        val p = GrupoPaquetes.recibirInvitaciones(true)
        assertEquals(GrupoPaquetes.CZ_RAGIDLE_GRUPO_ACAO, Lector(p).u16())
        val t = String(p, 4, p.size - 4)
        assertTrue("\"acao\":\"preferencias\"" in t && "\"convites\":true" in t, t)
    }

    @Test fun `el miembro con las invitaciones apagadas las enciende, una vez cada 2 min mientras sigan apagadas`() {
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "KnightA", setOf("KnightA", "StravA")))
        val a1 = c.tic(1_000_000, "StravA", "in_sphinx5", sinGrupo(acepta = false), false)
        assertTrue(CoordinadorDeGrupo.Accion.RecibirInvitaciones in a1, a1.toString())
        assertTrue(CoordinadorDeGrupo.Accion.RecibirInvitaciones !in c.tic(1_030_000, "StravA", "in_sphinx5", sinGrupo(acepta = false), false))
        assertTrue(CoordinadorDeGrupo.Accion.RecibirInvitaciones in c.tic(1_125_000, "StravA", "in_sphinx5", sinGrupo(acepta = false), false))
        // Encendidas: nada.
        assertTrue(CoordinadorDeGrupo.Accion.RecibirInvitaciones !in c.tic(1_400_000, "StravA", "in_sphinx5", sinGrupo(acepta = true), false))
        // El líder no las toca (no necesita que lo inviten), ni quien ya está en el grupo.
        val lider = CoordinadorDeGrupo(ConfigDeGrupo(true, "KnightA", setOf("KnightA", "StravA")))
        assertTrue(CoordinadorDeGrupo.Accion.RecibirInvitaciones !in lider.tic(1_000_000, "KnightA", "in_sphinx5", sinGrupo(acepta = false), false))
        // Lo que dice el paquete del juego al entrar también cuenta.
        val d = CoordinadorDeGrupo(ConfigDeGrupo(true, "KnightA", setOf("KnightA", "StravA")))
        d.rechazaInvitaciones = true
        assertTrue(CoordinadorDeGrupo.Accion.RecibirInvitaciones in d.tic(1_000_000, "StravA", "in_sphinx5", sinGrupo(), false))
        // v1.211: si el estado de la ventana Grupo ya dice que están encendidas, la marca vieja de ese paquete no las vuelve a pedir.
        assertTrue(CoordinadorDeGrupo.Accion.RecibirInvitaciones !in d.tic(1_200_000, "StravA", "in_sphinx5", sinGrupo(acepta = true), false))
    }

    @Test fun `si la invitación del líder rebotó por invitaciones apagadas, el invitado las enciende aunque su estado no lo diga`() {
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "KnightB", setOf("KnightB", "StravB")))
        assertTrue(CoordinadorDeGrupo.Accion.RecibirInvitaciones !in c.tic(2_000_000, "StravB", "in_sphinx5", sinGrupo(), false))
        CoordinadorDeGrupo.anotarRespuesta("StravB", RespuestaAInvitacion.INVITACIONES_APAGADAS, 2_010_000)
        assertTrue(CoordinadorDeGrupo.Accion.RecibirInvitaciones in c.tic(2_011_000, "StravB", "in_sphinx5", sinGrupo(), false))
        // La misma respuesta vieja no lo repite; una nueva, pasados los 2 min, sí.
        assertTrue(CoordinadorDeGrupo.Accion.RecibirInvitaciones !in c.tic(2_200_000, "StravB", "in_sphinx5", sinGrupo(), false))
        CoordinadorDeGrupo.anotarRespuesta("StravB", RespuestaAInvitacion.INVITACIONES_APAGADAS, 2_250_000)
        assertTrue(CoordinadorDeGrupo.Accion.RecibirInvitaciones in c.tic(2_251_000, "StravB", "in_sphinx5", sinGrupo(), false))
    }

    @Test fun `la invitación que quedó colgada se contesta y la del grupo de tu líder se acepta si se sabe cuál es`() {
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "KnightC", setOf("KnightC", "StravC")))
        CoordinadorDeGrupo.anotarRespuesta("StravC", RespuestaAInvitacion.EN_OTRO_GRUPO, 3_000_000)
        assertTrue(CoordinadorDeGrupo.Accion.SoltarInvitacion(0, false) in c.tic(3_001_000, "StravC", "in_sphinx5", sinGrupo(), false))
        // No en seguida otra vez.
        CoordinadorDeGrupo.anotarRespuesta("StravC", RespuestaAInvitacion.EN_OTRO_GRUPO, 3_020_000)
        assertTrue(c.tic(3_021_000, "StravC", "in_sphinx5", sinGrupo(), false).none { it is CoordinadorDeGrupo.Accion.SoltarInvitacion })
        // Con el número del grupo de tu líder (de una invitación suya que aceptó otro de los tuyos), la acepta.
        CoordinadorDeGrupo.anotarGrupoDelLider("KnightC", 4242)
        CoordinadorDeGrupo.anotarRespuesta("StravC", RespuestaAInvitacion.EN_OTRO_GRUPO, 3_090_000)
        assertTrue(CoordinadorDeGrupo.Accion.SoltarInvitacion(4242, true) in c.tic(3_091_000, "StravC", "in_sphinx5", sinGrupo(), false))
        // Si está en un grupo (el de otro), no: de eso se encarga la salida de grupos sin tu líder.
        val d = CoordinadorDeGrupo(ConfigDeGrupo(true, "KnightC", setOf("KnightC", "StravC")))
        CoordinadorDeGrupo.anotarRespuesta("StravC", RespuestaAInvitacion.EN_OTRO_GRUPO, 3_200_000)
        val ajeno = enGrupo(MiembroDeGrupo("Otro", "in_sphinx5", true, true, true, false), MiembroDeGrupo("StravC", "in_sphinx5", true, true, false, true))
        val a = d.tic(3_201_000, "StravC", "in_sphinx5", ajeno, false)
        assertTrue(a.none { it is CoordinadorDeGrupo.Accion.SoltarInvitacion } && a.any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo }, a.toString())
    }

    @Test fun `el líder vuelve a invitar a la que quedó viajando por un viaje que no llegó`() {
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "KnightD", setOf("KnightD", "StravD")))
        CoordinadorDeGrupo.anotarListo("StravD", -1)
        val g = enGrupo(yoLider("KnightD"))
        assertTrue("StravD" !in invitados(c.tic(4_000_000, "KnightD", "in_sphinx5", g, false)))
        // Su sesión caza sin viaje pendiente: queda lista y, 3 s después, el líder la invita.
        CoordinadorDeGrupo.anotarQuieto("StravD", 4_010_000)
        assertTrue("StravD" !in invitados(c.tic(4_011_000, "KnightD", "in_sphinx5", g, false)))
        assertTrue("StravD" in invitados(c.tic(4_013_500, "KnightD", "in_sphinx5", g, false)))
        // No cambia a quien ya estaba quieto (su «desde» sigue siendo el de llegar), ni inventa a quien la app no conoce.
        CoordinadorDeGrupo.anotarListo("StravD2", 5_000_000)
        CoordinadorDeGrupo.anotarQuieto("StravD2", 5_100_000)
        assertTrue(CoordinadorDeGrupo.listoParaInvitar("StravD2", 5_003_000))
        CoordinadorDeGrupo.anotarQuieto("NadieConocidoD", 5_000_000)
        assertTrue(CoordinadorDeGrupo.listoParaInvitar("NadieConocidoD", 5_000_001))
    }

    @Test fun `los nombres repetidos con mayúsculas o espacios cuentan una vez y se invita con el del juego`() {
        assertEquals(listOf("StravE", "KnightE"), ConfigDeGrupo.unirNombres(listOf("StravE"), listOf("strave ", " STRAVE", "2", "", "KnightE")).toList())
        // Una lista vieja con las dos formas: una sola invitación, con el primero.
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "KnightE", setOf("KnightE", "StravE", "strave ")))
        assertEquals(listOf("StravE"), invitados(c.tic(6_000_000, "KnightE", "in_sphinx5", enGrupo(yoLider("KnightE")), false)))
        // «No está en línea» del mal escrito y del bueno es la misma persona: no se la invita por 10 min (ni con otra forma).
        val d = CoordinadorDeGrupo(ConfigDeGrupo(true, "KnightE", setOf("KnightE", "strave ", "StravE")))
        d.noEstaEnLinea("StravE", 6_100_000)
        assertTrue(invitados(d.tic(6_101_000, "KnightE", "in_sphinx5", enGrupo(yoLider("KnightE")), false)).isEmpty())
        // Ya dentro (con otra forma del nombre): no falta.
        val dentro = enGrupo(yoLider("KnightE"), MiembroDeGrupo("StravE", "in_sphinx5", true, true, false, false))
        assertTrue(invitados(c.tic(6_200_000, "KnightE", "in_sphinx5", dentro, false)).isEmpty())
    }

    @Test fun `el diagnóstico dice por qué falta cada uno de los tuyos`() {
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "KnightF", setOf("KnightF", "StravF", "ManoF"), aMano = setOf("ManoF")))
        val g = enGrupo(yoLider("KnightF"))
        assertEquals(listOf("StravF: todavía sin invitar", "ManoF: la juegas a mano (no la invito)"), c.quienFalta(7_000_000, "KnightF", g))
        c.tic(7_000_000, "KnightF", "in_sphinx5", g, false)
        assertTrue(c.quienFalta(7_020_000, "KnightF", g).first().startsWith("StravF: invitada hace 20 s"), c.quienFalta(7_020_000, "KnightF", g).toString())
        CoordinadorDeGrupo.anotarRespuesta("StravF", RespuestaAInvitacion.INVITACIONES_APAGADAS, 7_030_000)
        val f = c.quienFalta(7_040_000, "KnightF", g).first()
        assertTrue(f.startsWith("StravF: el juego contestó a la invitación: StravF tiene apagadas las invitaciones") && "hace 10 s" in f, f)
        // Solo lo dice el líder, y con grupo.
        assertTrue(c.quienFalta(7_040_000, "StravF", g).isEmpty())
        assertTrue(c.quienFalta(7_040_000, "KnightF", sinGrupo()).isEmpty())
    }

    // ── En la sesión ─────────────────────────────────────────────────────────────────────────────

    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun pasar(segundos: Int) = repeat(segundos) { reloj += 1000; sesion.tic(reloj); llega(ServidorFalso.pingLive()) }
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().map { it.texto }
    private fun acciones(): List<String> = red.enviados.map { it.second }.filter { Lector(it).u16() == GrupoPaquetes.CZ_RAGIDLE_GRUPO_ACAO }
        .map { String(it, 4, it.size - 4, Charsets.UTF_8) }

    private fun cazandoCon(nombre: String) {
        val aid = 2000001L; val gid = 150001L
        sesion.iniciar(Cuenta("cuenta", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, nombre, 89, 1, "in_sphinx5")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "in_sphinx5", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    @Test fun `la sesión del miembro enciende las invitaciones que el juego tenía apagadas`() {
        cazandoCon("StravG")
        sesion.configDeGrupo = ConfigDeGrupo(true, "KnightG", setOf("KnightG", "StravG"))
        llega(ServidorFalso.json(GrupoPaquetes.ZC_RAGIDLE_GRUPO, """{"eu":{"souLider":false,"aceitaConvites":false},"grupo":null}"""))
        pasar(3)
        assertTrue(acciones().any { "\"preferencias\"" in it && "\"convites\":true" in it }, acciones().toString())
        assertTrue(lineas().any { "tengo apagadas las invitaciones de grupo" in it && "KnightG" in it }, lineas().toString())
        // El paquete clásico del juego también lo dice (y se anota en palabras).
        llega(ServidorFalso.fijo(GrupoPaquetes.ZC_CONFIG_INVITACIONES, byteArrayOf(1)))
        assertTrue(lineas().any { "el juego dice que tengo apagadas las invitaciones" in it })
    }

    @Test fun `la sesión del líder lee la respuesta a la invitación y la dice una vez por cambio`() {
        cazandoCon("KnightH")
        sesion.configDeGrupo = ConfigDeGrupo(true, "KnightH", setOf("KnightH", "StravH"))
        fun respuesta(nombre: String, codigo: Int) = ServidorFalso.fijo(GrupoPaquetes.ZC_RESPUESTA_INVITACION, Escritor(28).cadena(nombre, 24).u32(codigo.toLong()).bytes())
        llega(respuesta("StravH", 5))
        assertEquals(RespuestaAInvitacion.INVITACIONES_APAGADAS, CoordinadorDeGrupo.respuesta("StravH")?.first)
        assertEquals(1, lineas().count { "el juego contesta a la invitación: StravH tiene apagadas las invitaciones" in it && "Su sesión las enciende" in it }, lineas().toString())
        llega(respuesta("StravH", 5))
        assertEquals(1, lineas().count { "StravH tiene apagadas las invitaciones" in it })
        // «No está en línea»: no se la invita por 10 min (como el aviso en texto del juego).
        llega(respuesta("StravH", 7))
        assertTrue(lineas().any { "StravH no está en línea" in it })
        llega(ServidorFalso.json(GrupoPaquetes.ZC_RAGIDLE_GRUPO, """{"eu":{"souLider":true},"grupo":{"exp":1,"itens":1,"chamaAoViajar":true,"membros":[{"nome":"KnightH","mapa":"in_sphinx5","online":true,"vivo":true,"ehLider":true,"souEu":true}]}}"""))
        val antes = acciones().size
        pasar(5)
        assertTrue(acciones().drop(antes).none { "\"convidar\"" in it && "StravH" in it }, acciones().toString())
        assertTrue(sesion.quienFaltaEnElGrupo()!!.single().startsWith("StravH: el juego contestó a la invitación: StravH no está en línea"), sesion.quienFaltaEnElGrupo().toString())
    }
}
