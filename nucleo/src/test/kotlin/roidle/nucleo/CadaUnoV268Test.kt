package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.268 (Angel: «quiero que jueguen independientemente: 2 o 3 cuentas con el bot sin que estén en un grupo y ellos haciendo sus propias
 * cosas»): cómo juegan tus cuentas (juntos, cada uno por su cuenta o solo la principal), el que juega por su cuenta sale del grupo que tenga
 * con tus otros personajes (y no se mete con un grupo de otros), y el mapa de cada uno: lo que rinde para él, sin ir y venir, y repartidos.
 */
class CadaUnoV268Test {
    @Test fun `cómo juegan tus cuentas con lo guardado`() {
        assertEquals(ModoDeJuego.JUNTOS, CadaUno.modo(grupoActivo = true, independientes = false))
        // El grupo encendido manda aunque haya quedado guardado «cada uno».
        assertEquals(ModoDeJuego.JUNTOS, CadaUno.modo(grupoActivo = true, independientes = true))
        assertEquals(ModoDeJuego.CADA_UNO, CadaUno.modo(grupoActivo = false, independientes = true))
        assertEquals(ModoDeJuego.SOLO_PRINCIPAL, CadaUno.modo(grupoActivo = false, independientes = false))
        // Los acompañantes se conectan juntos o cada uno por su cuenta; con «solo la principal», no (lo de antes con el grupo apagado).
        assertTrue(CadaUno.conectar(ModoDeJuego.JUNTOS) && CadaUno.conectar(ModoDeJuego.CADA_UNO))
        assertFalse(CadaUno.conectar(ModoDeJuego.SOLO_PRINCIPAL))
        // Por su cuenta: todos con «cada uno»; juntos, solo el marcado.
        assertTrue(CadaUno.porSuCuenta(ModoDeJuego.CADA_UNO, marcado = false))
        assertTrue(CadaUno.porSuCuenta(ModoDeJuego.JUNTOS, marcado = true))
        assertFalse(CadaUno.porSuCuenta(ModoDeJuego.JUNTOS, marcado = false))
        assertFalse(CadaUno.porSuCuenta(ModoDeJuego.SOLO_PRINCIPAL, marcado = true))
        assertEquals("Cada uno por su cuenta", ModoDeJuego.CADA_UNO.texto)
    }

    private fun m(n: String, lider: Boolean = false, yo: Boolean = false) = MiembroDeGrupo(n, "pay_fild04", true, true, lider, yo, 1, 30)
    private val cfg = ConfigDeGrupo(false, "Redingo", setOf("Redingo", "Stravline", "Relekr"), independiente = true)

    @Test fun `el que juega por su cuenta sale del grupo con tus otros personajes, una vez por minuto y no en un mandado`() {
        val c = CoordinadorDeGrupo(cfg)
        val conMios = EstadoDeGrupo(true, false, listOf(m("Redingo", lider = true), m("Stravline", yo = true)), 1, 1)
        val a1 = c.tic(1_000_000, "Stravline", "pay_fild04", conMios, ocupado = false)
        val salir = a1.filterIsInstance<CoordinadorDeGrupo.Accion.SalirDelGrupo>().single()
        assertFalse(salir.alDelLider)
        assertTrue("juego por mi cuenta" in salir.porque && "Redingo" in salir.porque, salir.porque)
        // Ni sigue al líder, ni lo llama, ni invita, ni crea un grupo, ni pasa la corona.
        assertTrue(a1.none { it is CoordinadorDeGrupo.Accion.IrAlLider || it is CoordinadorDeGrupo.Accion.ViajarAlLider || it is CoordinadorDeGrupo.Accion.Invitar ||
            it is CoordinadorDeGrupo.Accion.Crear || it is CoordinadorDeGrupo.Accion.PasarCorona || it == CoordinadorDeGrupo.Accion.Llamar }, a1.toString())
        // Al rato, si sigue ahí (el juego tardó), otra vez; antes del minuto, no.
        assertTrue(c.tic(1_030_000, "Stravline", "pay_fild04", conMios, false).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        assertTrue(c.tic(1_061_000, "Stravline", "pay_fild04", conMios, false).any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        // En medio de un mandado (la tienda, la forja), espera.
        val d = CoordinadorDeGrupo(cfg)
        assertTrue(d.tic(1_000_000, "Stravline", "pay_fild04", conMios, ocupado = true).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }

    @Test fun `con un grupo de otros jugadores o sin grupo no hace nada más que mirar el estado cada minuto`() {
        val c = CoordinadorDeGrupo(cfg)
        val deOtros = EstadoDeGrupo(true, false, listOf(m("Desconocido", lider = true), m("Stravline", yo = true)), 1, 1)
        assertEquals(listOf<CoordinadorDeGrupo.Accion>(CoordinadorDeGrupo.Accion.PedirEstado), c.tic(1_000_000, "Stravline", "pay_fild04", deOtros, false))
        assertTrue(c.tic(1_020_000, "Stravline", "pay_fild04", deOtros, false).isEmpty())
        assertEquals(listOf<CoordinadorDeGrupo.Accion>(CoordinadorDeGrupo.Accion.PedirEstado),
            c.tic(1_061_000, "Stravline", "pay_fild04", EstadoDeGrupo(false, false, emptyList(), null, null), false))
        // Lo mismo si es el líder elegido: por su cuenta no arma el grupo.
        val lider = CoordinadorDeGrupo(cfg)
        assertTrue(lider.tic(1_000_000, "Redingo", "pay_fild04", EstadoDeGrupo(false, false, emptyList(), null, null), false).none { it is CoordinadorDeGrupo.Accion.Crear })
    }

    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private var reloj = 1_000_000L
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun pasar(segundos: Int) = repeat(segundos) { reloj += 1000; sesion.tic(reloj); llega(ServidorFalso.pingLive()) }

    @Test fun `su sesión sale del grupo del juego y lo dice sin hablar del líder`() {
        val aid = 2000001L; val gid = 150001L
        sesion.iniciar(Cuenta("cuenta", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "StravCU", 40, 1, "pay_fild04")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "pay_fild04", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
        sesion.configDeGrupo = ConfigDeGrupo(false, "KnightCU", setOf("KnightCU", "StravCU"), independiente = true)
        llega(ServidorFalso.json(GrupoPaquetes.ZC_RAGIDLE_GRUPO, """{"eu":{"souLider":false},"grupo":{"exp":1,"itens":1,"chamaAoViajar":true,"membros":[""" +
            """{"nome":"KnightCU","mapa":"pay_fild04","online":true,"vivo":true,"ehLider":true,"souEu":false},""" +
            """{"nome":"StravCU","mapa":"pay_fild04","online":true,"vivo":true,"ehLider":false,"souEu":true}]}}"""))
        pasar(3)
        val salir = GrupoPaquetes.salir().toList()
        assertTrue(red.enviados.any { it.second.toList() == salir }, "no mandó salir del grupo")
        val lineas = eventos.filterIsInstance<Evento.Linea>().map { it.texto }
        assertTrue(lineas.any { it == "Grupo: salgo del grupo (juego por mi cuenta y estoy en un grupo con KnightCU)." }, lineas.toString())
        assertTrue(lineas.none { "para entrar al de tu líder" in it }, lineas.toString())
    }

    @Test fun `el mapa de cada uno, el que más rinde para él`() {
        val c = listOf(MapaPropio.Candidato("pay_fild04", 1000.0), MapaPropio.Candidato("prt_fild08", 1300.0), MapaPropio.Candidato("moc_fild01", 900.0))
        // En la ciudad (o recién conectado): el mejor.
        assertEquals("prt_fild08", MapaPropio.elegir(c, "prontera")!!.mapa)
        assertEquals("prt_fild08", MapaPropio.elegir(c, null)!!.mapa)
        // Ya cazando en uno que rinde parecido (menos del 15 % de diferencia): se queda (si no, iría y vendría).
        val parejos = listOf(MapaPropio.Candidato("pay_fild04", 1000.0), MapaPropio.Candidato("prt_fild08", 1100.0))
        assertEquals("pay_fild04", MapaPropio.elegir(parejos, "pay_fild04")!!.mapa)
        assertEquals("prt_fild08", MapaPropio.elegir(c, "pay_fild04")!!.mapa)
        // Donde se espera morir más de lo que se tolera, no (ni con lo que rinde).
        val peligroso = c + MapaPropio.Candidato("gef_fild10", 5000.0, muertesHora = 0.5)
        assertEquals("prt_fild08", MapaPropio.elegir(peligroso, null)!!.mapa)
        assertNull(MapaPropio.elegir(emptyList(), "prontera"))
        assertNull(MapaPropio.elegir(listOf(MapaPropio.Candidato("gef_fild10", 5000.0, muertesHora = 0.5)), null))
    }

    @Test fun `tus personajes se reparten los mapas`() {
        assertEquals(800.0, MapaPropio.compartido(1000.0, 1), 1e-9)
        assertEquals(1000.0 / 1.5, MapaPropio.compartido(1000.0, 2), 1e-9)
        assertEquals(1000.0, MapaPropio.compartido(1000.0, 0), 1e-9)
        val c = listOf(MapaPropio.Candidato("pay_fild04", 1000.0), MapaPropio.Candidato("prt_fild08", 1100.0))
        // Otro de los tuyos ya caza en el mejor: este va al siguiente.
        assertEquals("pay_fild04", MapaPropio.elegir(c, null, mapOf("prt_fild08" to 1))!!.mapa)
        // Pero si el mejor rinde mucho más, va igual (se reparten y aun así le conviene).
        val mucho = listOf(MapaPropio.Candidato("pay_fild04", 1000.0), MapaPropio.Candidato("prt_fild08", 2000.0))
        assertEquals("prt_fild08", MapaPropio.elegir(mucho, null, mapOf("prt_fild08" to 1))!!.mapa)
    }

    @Test fun `el equipo guardado recuerda cómo juegan y quién va por su cuenta`() {
        val ana = Cuenta("ana123", "secreta1", "Ana"); val beto = Cuenta("beto", "clave2", "Beto"); val vacia = Cuenta("", "", "")
        val cadaUno = Perfiles.Grupo(false, "", "", true, true, null, independientes = true)
        val p = Perfiles.Perfil("Cada uno", ana, listOf(beto, vacia), listOf(false, false), cadaUno, porSuCuenta = listOf(true, false))
        val vuelta = Perfiles.leer(Perfiles.aTexto(listOf(p))).single()
        assertEquals(p, vuelta)
        assertTrue(vuelta.grupo!!.independientes)
        assertTrue(Perfiles.igual(p, vuelta))
        // Lo guardado antes de la v1.268 (sin «suya» ni «cada»): juntos, como siempre.
        val viejo = Perfiles.leer("""[{"n":"Viejo","p":{"u":"ana123","c":"s","pj":"Ana"},"a":[{"u":"beto","c":"c","pj":"Beto","apoyo":false}],""" +
            """"g":{"activo":true,"lider":"","otros":"","exp":true,"botin":true,"dif":0}}]""").single()
        assertEquals(emptyList<Boolean>(), viejo.porSuCuenta)
        assertFalse(viejo.grupo!!.independientes)
        assertEquals(ModoDeJuego.JUNTOS, CadaUno.modo(viejo.grupo!!.activo, viejo.grupo!!.independientes))
        // Marcar o desmarcar a uno «Por su cuenta» es otro equipo (la pantalla avisa que el de ahora no está guardado); en una ranura vacía, no.
        assertFalse(Perfiles.igual(p, p.copy(porSuCuenta = listOf(false, false))))
        assertTrue(Perfiles.igual(p, p.copy(porSuCuenta = listOf(true))))
        assertFalse(Perfiles.igual(p, p.copy(grupo = cadaUno.copy(independientes = false))))
    }
}
