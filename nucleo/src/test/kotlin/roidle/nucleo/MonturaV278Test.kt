package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.278, el Peco Peco: la app se sube sola con el botón «Montar» de la mochila del juego (`CZ_RAGIDLE_MONTAR_PECO`, 4003) si sabe Montar
 * Peco Peco y le conviene: con Maestría de Caballería 5 (pega igual que a pie) o si su bot usa Blandir Lanza (solo sale montado).
 */
class MonturaV278Test {
    private val montar = Maestrias.MONTARIA
    private val caballeria = Maestrias.MAESTRIA_CABALLERIA
    private val blandir = Maestrias.BRANDIR_LANZA

    @Test fun `conviene con Maestria de Caballeria 5 o si el bot usa Blandir Lanza`() {
        // Sin Montar Peco Peco, nunca (el juego no muestra el botón).
        assertNull(Montura.porQue(emptyMap(), emptySet()))
        assertNull(Montura.porQue(mapOf(caballeria to 5, blandir to 10), setOf(blandir)))
        // Con la Maestría de Caballería 5, montado pega igual de rápido: siempre.
        val r = assertNotNull(Montura.porQue(mapOf(montar to 1, caballeria to 5), emptySet()))
        assertEquals("con Maestría de Caballería 5 pega igual de rápido, carga 1.000 más y camina más rápido", r)
        // Con menos, el golpe tarda más (un 30 % con la 2): no, salvo que su bot use Blandir Lanza.
        assertNull(Montura.porQue(mapOf(montar to 1, caballeria to 2), emptySet()))
        assertNull(Montura.porQue(mapOf(montar to 1, caballeria to 2, blandir to 10), emptySet()))
        assertEquals("su bot usa Blandir Lanza, que solo sale montado; el golpe tarda un 30% más",
            Montura.porQue(mapOf(montar to 1, caballeria to 2, blandir to 10), setOf(blandir)))
        assertEquals("su bot usa Blandir Lanza, que solo sale montado; el golpe tarda un 50% más",
            Montura.porQue(mapOf(montar to 1, blandir to 3), setOf(blandir)))
        // Blandir Lanza en el bot sin haberla aprendido no cuenta.
        assertFalse(Montura.conviene(mapOf(montar to 1), setOf(blandir)))
        assertTrue(Montura.conviene(mapOf(montar to 1, caballeria to 5), emptySet()))
    }

    @Test fun `la build de lanza del Caballero aprende el Peco Peco, y su Lord Caballero tambien`() {
        // Angel: «Sí, cambia la build del Caballero». Aguante 1 (lo pide Montar Peco Peco), Montar Peco Peco 1 y Maestría de Caballería 5 en vez de
        // Mandoble Acelerado 10, que con lanza no sale.
        val lanza = DatosDelJuego.delRecurso().builds.first { it.id == "cavaleiro-lanca" }
        val aguante = 8; val mandobleAcelerado = 60
        for (b in listOf(lanza, lanza.trascendida!!)) {
            val niveles = b.habilidades.associate { it.id to it.nivel }
            assertEquals(1, niveles[aguante], b.nombre); assertEquals(1, niveles[montar], b.nombre); assertEquals(5, niveles[caballeria], b.nombre)
            assertNull(niveles[mandobleAcelerado], b.nombre)
            assertTrue("(en Peco Peco)" in b.nombre, b.nombre)
            // Con lo que aprende, la app se sube sola aunque su bot no use Blandir Lanza.
            assertNotNull(Montura.porQue(niveles, emptySet()), b.nombre)
        }
        // El Caballero: con Maestría de Lanza 10 y Perforar 10, sigue por Montar Peco Peco y la Maestría de Caballería, antes que el relleno.
        val caballero = lanza.habilidades.associate { it.id to (if (it.id in 1..8) it.nivel else 0) }.toMutableMap()
        caballero[55] = 10; caballero[56] = 10
        assertEquals(montar, SeguirBuild.siguienteHabilidad(lanza, caballero)?.id)
        caballero[montar] = 1
        assertEquals(caballeria, SeguirBuild.siguienteHabilidad(lanza, caballero)?.id)
        caballero[caballeria] = 5
        assertEquals(59, SeguirBuild.siguienteHabilidad(lanza, caballero)?.id)
        // Uno de antes (Provocar 8, sin Aguante) con puntos libres: lo primero, Aguante.
        val deAntes = HashMap(caballero).apply { put(6, 8); put(aguante, 0); put(montar, 0); put(caballeria, 0) }
        assertEquals(aguante, SeguirBuild.siguienteHabilidad(lanza, deAntes)?.id)
        // El Lord Caballero: después de Aura de Espada 5, Provocar 5, Aguante 1, Montar Peco Peco 1 y la Maestría de Caballería.
        val lk = lanza.trascendida!!
        val t = lk.habilidades.associate { it.id to 0 }.toMutableMap()
        t.putAll(mapOf(1 to 9, 2 to 10, 5 to 10, 4 to 10, 7 to 5, 3 to 5, 55 to 10, 56 to 10, 355 to 5))
        for ((id, nv) in listOf(6 to 5, aguante to 1, montar to 1, caballeria to 5)) {
            assertEquals(id, SeguirBuild.siguienteHabilidad(lk, t)?.id); t[id] = nv
        }
    }

    @Test fun `la build de lanza del Cruzado aprende el Peco Peco sin perder HP`() {
        // Angel: «Si» (al Cruzado de lanza, sin Flagelo del Demonio). Montar Peco Peco 1 y Maestría de Caballería 5 en vez de Flagelo del
        // Demonio 5 y un nivel de Protección Divina; Fe 10 se queda (con Fe 9 perdería HP). Aguante ya lo tenía.
        val cruzado = DatosDelJuego.delRecurso().builds.first { it.id == "templario-lanca" }
        val aguante = 8; val fe = 248; val medicar = 35; val proteccionDivina = 22; val flagelo = 23
        val niveles = cruzado.habilidades.associate { it.id to it.nivel }
        assertEquals(4, niveles[aguante]); assertEquals(1, niveles[montar]); assertEquals(5, niveles[caballeria])
        assertEquals(10, niveles[fe]); assertEquals(2, niveles[proteccionDivina]); assertNull(niveles[flagelo])
        assertTrue("en Peco Peco" in cruzado.nombre, cruzado.nombre)
        assertNotNull(Montura.porQue(niveles, emptySet()))
        // Con Aceleración de Lanza 10: Fe 10, Medicar 1, Montar Peco Peco 1, la Maestría de Caballería y al final Protección Divina 2.
        val c = cruzado.habilidades.associate { it.id to (if (it.id in 1..8) it.nivel else 0) }.toMutableMap()
        c.putAll(mapOf(fe to 7, 253 to 10, 55 to 10, 258 to 10))
        for ((id, nv) in listOf(fe to 10, medicar to 1, montar to 1, caballeria to 5, proteccionDivina to 2)) {
            assertEquals(id, SeguirBuild.siguienteHabilidad(cruzado, c)?.id); c[id] = nv
        }
        assertNull(SeguirBuild.siguienteHabilidad(cruzado, c))
        // Uno de antes con Protección Divina 3 y puntos libres: sigue por Montar Peco Peco.
        val deAntes = HashMap(c).apply { put(proteccionDivina, 3); put(montar, 0); put(caballeria, 0) }
        assertEquals(montar, SeguirBuild.siguienteHabilidad(cruzado, deAntes)?.id)
    }

    @Test fun `el pedido es el del boton Montar del juego y los reintentos se espacian`() {
        val b = Montura.pedido()
        assertEquals(2, b.size)
        assertEquals(4003, Lector(b).u16())
        assertEquals(0L, Montura.espera(0))
        assertEquals(listOf(10L, 20L, 40L, 60L, 60L, 60L), (1..6).map { Montura.espera(it) / 60_000 })
    }

    // ── La sesión ────────────────────────────────────────────────────────────────────────────────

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
    private fun pedidos() = red.enviados.map { it.second }.count { it.size >= 2 && Lector(it).u16() == Montura.CZ_MONTAR }
    private fun riding(on: Boolean, quien: Long = aid) = ServidorFalso.fijo(406, Escritor(7).u16(Maestrias.EFST_MONTADO).u32(quien).u8(if (on) 1 else 0).bytes())
    private fun opcion(efecto: Int, quien: Long = aid) = ServidorFalso.fijo(553, Escritor(13).u32(quien).u16(0).u16(0).u32(efecto.toLong()).u8(0).bytes())
    private fun ultimosEstados() = eventos.filterIsInstance<Evento.Estados>().lastOrNull()?.activos?.keys ?: emptySet<Int>()

    private fun entrar(vararg habilidades: Pair<Int, Int>) {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Lanceiro", 80, 7, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        llega(ServidorFalso.estado(0, Atributos(80, 10, 40, 30, 40, 1)), ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":true}"""))
        llega(ServidorFalso.habilidades(*habilidades))
    }

    @Test fun `con Maestria de Caballeria 5 se sube una vez y no lo vuelve a pedir montada`() {
        entrar(55 to 10, 56 to 10, montar to 1, caballeria to 5)
        // Antes del minuto de red estable, nada.
        vivo(30_000)
        assertEquals(0, pedidos())
        vivo(40_000)
        assertEquals(1, pedidos())
        assertTrue(eventos.filterIsInstance<Evento.Linea>().any { it.texto == "Peco Peco: me subo (con Maestría de Caballería 5 pega igual de rápido, carga 1.000 más y camina más rápido)." })
        // El juego la sube: el ícono «Riding». Ya no lo pide.
        llega(riding(true))
        assertTrue(sesion.montado)
        vivo(3_600_000)
        assertEquals(1, pedidos())
        // Si la bajan (tú, en el juego), se sube otra vez.
        llega(riding(false))
        vivo(10_000)
        assertEquals(2, pedidos())
    }

    @Test fun `si el juego no la sube lo pide a los 10 20 y 40 minutos`() {
        entrar(montar to 1, caballeria to 5)
        vivo(70_000)
        assertEquals(1, pedidos())
        vivo(9 * 60_000)
        assertEquals(1, pedidos())
        vivo(60_000)
        assertEquals(2, pedidos())
        assertTrue(eventos.filterIsInstance<Evento.Linea>().any { it.texto.startsWith("Peco Peco: lo pido otra vez") })
        vivo(20 * 60_000)
        assertEquals(3, pedidos())
        vivo(40 * 60_000)
        assertEquals(4, pedidos())
    }

    @Test fun `sin la Maestria de Caballeria entera ni Blandir Lanza en el bot no se sube`() {
        entrar(55 to 10, montar to 1, caballeria to 3, blandir to 10)
        vivo(10 * 60_000)
        assertEquals(0, pedidos())
        // Con Blandir Lanza en la lista del bot, sí.
        sesion.habilidadesDelBot = setOf(blandir)
        vivo(10_000)
        assertEquals(1, pedidos())
        assertTrue(eventos.filterIsInstance<Evento.Linea>().any { it.texto == "Peco Peco: me subo (su bot usa Blandir Lanza, que solo sale montado; el golpe tarda un 20% más)." })
    }

    @Test fun `sin Montar Peco Peco nunca lo pide`() {
        entrar(55 to 10, 56 to 10, caballeria to 5)
        vivo(10 * 60_000)
        assertEquals(0, pedidos())
    }

    @Test fun `para renacer no se sube`() {
        entrar(montar to 1, caballeria to 5)
        sesion.noMontar = true
        vivo(10 * 60_000)
        assertEquals(0, pedidos())
        sesion.noMontar = false
        vivo(10_000)
        assertEquals(1, pedidos())
    }

    @Test fun `con el interruptor apagado no se sube`() {
        entrar(montar to 1, caballeria to 5)
        sesion.montarSolo = false
        vivo(10 * 60_000)
        assertEquals(0, pedidos())
        sesion.montarSolo = true
        vivo(10_000)
        assertEquals(1, pedidos())
    }

    @Test fun `con el bot apagado no se sube`() {
        entrar(montar to 1, caballeria to 5)
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":false}"""))
        vivo(10 * 60_000)
        assertEquals(0, pedidos())
    }

    @Test fun `el bit de la montura en el estado del personaje cuenta como el icono Riding`() {
        entrar(montar to 1, caballeria to 5)
        // El de otro jugador no cuenta.
        llega(opcion(Montura.OPCION_MONTADO, quien = aid + 1))
        assertFalse(sesion.montado)
        // El suyo, con otros bits (el halcón, 0x10), sí: la app lo ve como el ícono 27 (la luchadora montada, v1.240).
        llega(opcion(Montura.OPCION_MONTADO or 0x10))
        assertTrue(sesion.montado)
        assertTrue(Maestrias.EFST_MONTADO in ultimosEstados())
        vivo(10 * 60_000)
        assertEquals(0, pedidos())
        // Sin el bit, a pie.
        llega(opcion(0))
        assertFalse(sesion.montado)
        assertFalse(Maestrias.EFST_MONTADO in ultimosEstados())
        // Con el ícono y el bit a la vez, una sola vez montado (sin eventos de más).
        val antes = eventos.filterIsInstance<Evento.Estados>().size
        llega(riding(true), opcion(Montura.OPCION_MONTADO))
        assertEquals(antes + 1, eventos.filterIsInstance<Evento.Estados>().size)
    }
}
