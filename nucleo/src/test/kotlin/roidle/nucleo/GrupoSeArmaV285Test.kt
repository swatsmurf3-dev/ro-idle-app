package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.285 (Angel: «no se están haciendo los grupos, cambio el nombre y tampoco, entro manualmente y no se hacen los grupos»). La app no leía lo
 * que contesta el juego al crear un grupo ([RespuestaAlCrear]): con el nombre en uso (los nombres de grupo no se repiten y un grupo viejo dura
 * hasta 24 h) el líder lo pedía cada 30 s con el mismo nombre para siempre. Ahora prueba el siguiente de [CoordinadorDeGrupo.nombresParaCrear]. Y
 * con tu líder en el navegador, los tuyos aceptan la invitación del grupo con el nombre que elegiste en Tu grupo.
 */
class GrupoSeArmaV285Test {
    private val sinGrupo = EstadoDeGrupo(false, false, emptyList(), null, null)
    private fun m(n: String, lider: Boolean = false, yo: Boolean = false) = MiembroDeGrupo(n, "pay_fild04", true, true, lider, yo, 1, 30)
    private fun armado(nombre: String) = EstadoDeGrupo(true, true, listOf(m("Redingo", lider = true, yo = true), m("Stravline")), 1, 1, nombre = nombre)
    private fun cfg(nombre: String = "") = ConfigDeGrupo(true, "Redingo", setOf("Redingo", "Stravline", "Relekr"), nombre = nombre)
    private fun crear(c: CoordinadorDeGrupo, ahora: Long, estado: EstadoDeGrupo = sinGrupo) =
        c.tic(ahora, "Redingo", "pay_fild04", estado, false).filterIsInstance<CoordinadorDeGrupo.Accion.Crear>().singleOrNull()

    // ── Lo que contesta el juego ────────────────────────────────────────────────────────────────

    @Test fun `el paquete clásico de la respuesta al crear, con los números del cliente del juego`() {
        fun paquete(r: Int) = Fragmento.Paquete(GrupoPaquetes.ZC_ACK_MAKE_GROUP, Escritor(3).u16(GrupoPaquetes.ZC_ACK_MAKE_GROUP).u8(r).bytes())
        assertEquals(250, GrupoPaquetes.ZC_ACK_MAKE_GROUP)
        assertEquals(RespuestaAlCrear.CREADO, RespuestaAlCrear.leer(paquete(0)))
        assertEquals(RespuestaAlCrear.NOMBRE_EN_USO, RespuestaAlCrear.leer(paquete(1)))
        assertEquals(RespuestaAlCrear.YA_EN_UN_GRUPO, RespuestaAlCrear.leer(paquete(2)))
        assertEquals(RespuestaAlCrear.MAPA_NO_DEJA, RespuestaAlCrear.leer(paquete(3)))
        assertEquals("ya existe un grupo con ese nombre", RespuestaAlCrear.texto(1))
        assertEquals("ya estoy en un grupo", RespuestaAlCrear.texto(2))
        assertEquals("en este mapa no se puede crear un grupo", RespuestaAlCrear.texto(3))
        assertEquals("el juego contestó 9", RespuestaAlCrear.texto(9))
        // La tabla de tamaños de la app lo trae (3 bytes): el flujo no se desarma.
        assertEquals(3, TablaDeTamanos.delRecurso().de(GrupoPaquetes.ZC_ACK_MAKE_GROUP))
    }

    @Test fun `la respuesta de la ventana de grupos a crear, y por qué no lo creó`() {
        assertEquals(RespuestaAlCrear.DeLaVentana(true, ""), RespuestaAlCrear.deLaVentana("""{"acao":"criar","ok":true}"""))
        val no = RespuestaAlCrear.deLaVentana("""{"acao":"criar","ok":false,"motivo":"Já existe um grupo com esse nome."}""")!!
        assertFalse(no.ok)
        assertEquals("Já existe um grupo com esse nome.", no.motivo)
        // La de otra acción no es la de crear.
        assertNull(RespuestaAlCrear.deLaVentana("""{"acao":"entrar","ok":false,"motivo":"Grupo cheio."}"""))
        assertNull(RespuestaAlCrear.deLaVentana("no es json"))
        // Por el nombre: en uso, ofensivo, inválido.
        assertTrue(RespuestaAlCrear.porElNombre("Já existe um grupo com esse nome."))
        assertTrue(RespuestaAlCrear.porElNombre("Esse nome já está em uso."))
        assertTrue(RespuestaAlCrear.porElNombre("Nome ofensivo. Escolha outro."))
        assertTrue(RespuestaAlCrear.porElNombre("Nome inválido."))
        // Ya en un grupo (no es por el nombre aunque diga «grupo»).
        assertTrue(RespuestaAlCrear.porEstarEnGrupo("Você já está em um grupo."))
        assertTrue(RespuestaAlCrear.porEstarEnGrupo("Você já faz parte de um grupo."))
        assertFalse(RespuestaAlCrear.porElNombre("Você já está em um grupo."))
        assertFalse(RespuestaAlCrear.porEstarEnGrupo("Já existe um grupo com esse nome."))
        // Otra razón: ni una ni otra.
        assertFalse(RespuestaAlCrear.porElNombre("Não é possível criar grupo neste mapa."))
        assertFalse(RespuestaAlCrear.porEstarEnGrupo("Não é possível criar grupo neste mapa."))
    }

    @Test fun `crear como la ventana del juego manda el nombre limpio, y sin nombre no lo manda (el juego usa el del personaje)`() {
        fun json(b: ByteArray) = JSONObject(String(b, 4, b.size - 4, Charsets.UTF_8))
        val con = json(GrupoPaquetes.crearComoElJuego("  Los   Pibes ", "123456"))
        assertEquals("criar", con.getString("acao"))
        assertEquals("Los Pibes", con.getString("nome"))
        assertEquals("123456", con.getString("senha"))
        assertTrue(con.getBoolean("privado"))
        assertFalse(json(GrupoPaquetes.crearComoElJuego("   ", "123456")).has("nome"))
    }

    // ── Los nombres con que prueba el líder ───────────────────────────────────────────────────────

    @Test fun `los nombres para crear el grupo, en orden y sin pasarse de lo que deja el juego`() {
        assertEquals(listOf("Los Pibes", "Redingo", "Los Pibes 2", "Los Pibes 3"), CoordinadorDeGrupo(cfg("Los Pibes")).nombresParaCrear("Redingo"))
        assertEquals(listOf("Redingo", "Redingo 2", "Redingo 3"), CoordinadorDeGrupo(cfg()).nombresParaCrear("Redingo"))
        val largo = CoordinadorDeGrupo(cfg("x".repeat(30))).nombresParaCrear("Redingo")
        assertTrue(largo.all { it.length <= NombreDelGrupo.MAX }, largo.toString())
        assertEquals("x".repeat(21) + " 2", largo[2])
    }

    @Test fun `con el nombre en uso, el líder lo pide enseguida con el siguiente`() {
        val c = CoordinadorDeGrupo(cfg("Los Pibes"))
        assertEquals(CoordinadorDeGrupo.Accion.Crear("Los Pibes", comoElJuego = true), crear(c, 1_000_000))
        val (acciones, linea) = c.alCrear(1_001_000, creado = false, porElNombre = true, yaEnGrupo = false, motivo = "Já existe um grupo com esse nome.")
        assertTrue(acciones.isEmpty())
        assertEquals("Grupo: el juego no dejó crear el grupo con «Los Pibes» (Já existe um grupo com esse nome); lo creo con «Redingo».", linea)
        // La misma respuesta por el paquete clásico no cuenta dos veces.
        assertEquals("", c.alCrear(1_001_200, false, true, false, RespuestaAlCrear.texto(RespuestaAlCrear.NOMBRE_EN_USO)).second)
        // En unos segundos, no en los 30 de entre pedidos.
        assertNull(crear(c, 1_005_000))
        assertEquals(CoordinadorDeGrupo.Accion.Crear("Redingo", comoElJuego = true), crear(c, 1_006_000))
        assertTrue("el juego contestó" !in c.sinGrupo(1_006_500, "Redingo", sinGrupo).orEmpty())
        c.alCrear(1_010_000, false, true, false, RespuestaAlCrear.texto(RespuestaAlCrear.NOMBRE_EN_USO))
        assertEquals(CoordinadorDeGrupo.Accion.Crear("Los Pibes 2", comoElJuego = true), crear(c, 1_015_000))
        // Para el diagnóstico: con qué nombre lo pide y con cuáles probó antes.
        assertEquals("todavía sin grupo: el líder lo pide con «Los Pibes 2» (3 pedidos); probó antes con «Los Pibes», «Redingo»",
            c.sinGrupo(1_016_000, "Redingo", sinGrupo))
        c.alCrear(1_017_000, false, true, false, RespuestaAlCrear.texto(RespuestaAlCrear.NOMBRE_EN_USO))
        assertTrue("el juego contestó: ya existe un grupo con ese nombre" in c.sinGrupo(1_018_000, "Redingo", sinGrupo).orEmpty())
    }

    @Test fun `sin respuesta, cada nombre se pide como el juego y con el clásico, y después el siguiente`() {
        val c = CoordinadorDeGrupo(cfg())
        assertEquals(CoordinadorDeGrupo.Accion.Crear("Redingo", true), crear(c, 1_000_000))
        assertEquals(CoordinadorDeGrupo.Accion.Crear("Redingo", false), crear(c, 1_030_000))
        assertEquals(CoordinadorDeGrupo.Accion.Crear("Redingo 2", true), crear(c, 1_060_000))
        assertTrue("el juego no contesta" in c.sinGrupo(1_061_000, "Redingo", sinGrupo).orEmpty())
    }

    @Test fun `por otra razón (el mapa) sigue con el mismo nombre y lo dice`() {
        val c = CoordinadorDeGrupo(cfg())
        crear(c, 1_000_000)
        val linea = c.alCrear(1_001_000, false, false, false, RespuestaAlCrear.texto(RespuestaAlCrear.MAPA_NO_DEJA)).second
        assertTrue("no creó" in linea && "mapa" in linea, linea)
        assertNull(crear(c, 1_020_000))
        assertEquals(CoordinadorDeGrupo.Accion.Crear("Redingo", false), crear(c, 1_030_000))
        c.alCrear(1_031_000, false, false, false, RespuestaAlCrear.texto(RespuestaAlCrear.MAPA_NO_DEJA))
        assertEquals(CoordinadorDeGrupo.Accion.Crear("Redingo", true), crear(c, 1_060_000))
        assertTrue("en este mapa no se puede crear un grupo" in c.sinGrupo(1_061_000, "Redingo", sinGrupo).orEmpty())
    }

    @Test fun `si el juego no deja ninguno, vuelve a empezar por el primero a los 30 s`() {
        val c = CoordinadorDeGrupo(cfg())
        var t = 1_000_000L
        val pedidos = ArrayList<String>()
        repeat(3) {
            pedidos += crear(c, t)!!.nombre
            val linea = c.alCrear(t + 500, false, true, false, "ya existe un grupo con ese nombre").second
            if (it == 2) assertTrue("ninguno" in linea && "Cuentas y grupos" in linea, linea)
            t += 6_000
        }
        assertEquals(listOf("Redingo", "Redingo 2", "Redingo 3"), pedidos)
        assertNull(crear(c, t))
        assertEquals("Redingo", crear(c, t - 6_000 + 30_000)!!.nombre)
    }

    @Test fun `al armarse el grupo, el próximo vuelve a empezar por el primer nombre que sirve y como el juego`() {
        val c = CoordinadorDeGrupo(cfg())
        crear(c, 1_000_000)
        c.alCrear(1_001_000, false, true, false, "ya existe um grupo com esse nome")
        assertEquals("Redingo 2", crear(c, 1_006_000)!!.nombre)
        assertEquals("Grupo: el juego creó el grupo «Redingo 2».", c.alCrear(1_007_000, true, false, false, "").second)
        c.tic(1_010_000, "Redingo", "pay_fild04", armado("Redingo 2"), false)
        assertNull(c.sinGrupo(1_010_000, "Redingo", armado("Redingo 2")))
        assertEquals(0, c.intentosCrear)
        // Se deshace: «Redingo» sigue rechazado (30 min), así que va con «Redingo 2», como la ventana del juego.
        assertEquals(CoordinadorDeGrupo.Accion.Crear("Redingo 2", true), crear(c, 1_100_000))
        // Pasada la media hora, se vuelve a probar con el primero.
        c.tic(1_101_000, "Redingo", "pay_fild04", armado("Redingo 2"), false)
        assertEquals(CoordinadorDeGrupo.Accion.Crear("Redingo", true), crear(c, 1_001_000 + 30 * 60_000L))
    }

    @Test fun `ya en un grupo que su estado no muestra, pide el estado y, a la segunda, sale de ese para crear el suyo`() {
        val c = CoordinadorDeGrupo(cfg())
        crear(c, 1_000_000)
        val (acciones, linea) = c.alCrear(1_001_000, false, false, true, "Você já está em um grupo.")
        assertEquals(listOf<CoordinadorDeGrupo.Accion>(CoordinadorDeGrupo.Accion.PedirEstado), acciones)
        assertEquals("Grupo: el juego no creó el grupo (Você já está em um grupo). Pido el estado del grupo.", linea)
        crear(c, 1_030_000)
        c.alCrear(1_031_000, false, false, true, RespuestaAlCrear.texto(RespuestaAlCrear.YA_EN_UN_GRUPO))
        val a = c.tic(1_040_000, "Redingo", "pay_fild04", sinGrupo, false)
        val salir = a.filterIsInstance<CoordinadorDeGrupo.Accion.SalirDelGrupo>().single()
        assertFalse(salir.alDelLider)
        assertTrue(a.none { it is CoordinadorDeGrupo.Accion.Crear }, a.toString())
        // Y lo crea enseguida.
        assertNotNull(crear(c, 1_046_000))
        // En un mandado, no sale.
        val ocupada = CoordinadorDeGrupo(cfg())
        crear(ocupada, 1_000_000); ocupada.alCrear(1_001_000, false, false, true, "Você já está em um grupo.")
        crear(ocupada, 1_030_000); ocupada.alCrear(1_031_000, false, false, true, "Você já está em um grupo.")
        assertTrue(ocupada.tic(1_040_000, "Redingo", "pay_fild04", sinGrupo, true).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }

    @Test fun `no rehace el grupo por el nombre elegido si el juego no lo dejó usar hace poco`() {
        val c = CoordinadorDeGrupo(cfg("Los Pibes"))
        crear(c, 1_000_000)
        c.alCrear(1_001_000, false, true, false, "Já existe um grupo com esse nome.")
        assertEquals("Redingo", crear(c, 1_006_000)!!.nombre)
        // Armado como «Redingo»: no sale a rehacerlo con «Los Pibes» (quedaría otra vez sin grupo).
        assertTrue(c.tic(1_010_000, "Redingo", "pay_fild04", armado("Redingo"), false).none { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
        // Pasada la media hora, sí lo intenta.
        assertTrue(c.tic(1_001_000 + 30 * 60_000L, "Redingo", "pay_fild04", armado("Redingo"), false).any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }

    @Test fun `sin grupo dice por qué solo el líder, y nada antes del primer pedido`() {
        val c = CoordinadorDeGrupo(cfg())
        assertNull(c.sinGrupo(1_000_000, "Redingo", sinGrupo))
        crear(c, 1_000_000)
        assertEquals("todavía sin grupo: el líder lo pide con «Redingo» (1 pedido)", c.sinGrupo(1_000_500, "Redingo", sinGrupo))
        assertNull(c.sinGrupo(1_000_500, "Stravline", sinGrupo))
        assertNull(c.sinGrupo(1_000_500, "Redingo", armado("Redingo")))
    }

    // ── Tu líder en el navegador ──────────────────────────────────────────────────────────────────

    @Test fun `con tu líder en el navegador, aceptan la invitación del grupo con el nombre que elegiste`() {
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "Redingo", setOf("Redingo", "Stravline"), liderExterno = true, nombre = "Los Pibes"))
        assertTrue(c.aceptarInvitacion("Los Pibes", "Stravline", 5_000_000))
        assertTrue(c.aceptarInvitacion(" los pibes", "Stravline", 5_000_000))
        // El de su personaje, como siempre.
        assertTrue(c.aceptarInvitacion("Redingo", "Stravline", 5_000_000))
        // Uno cualquiera, no (se busca en la lista de grupos del juego antes de contestar).
        assertFalse(c.aceptarInvitacion("Banana PT", "Stravline", 5_000_000))
        assertFalse(CoordinadorDeGrupo(ConfigDeGrupo(true, "Redingo", setOf("Redingo", "Stravline"), liderExterno = true)).aceptarInvitacion("Los Pibes", "Stravline", 5_000_000))
    }

    @Test fun `con tu líder en el navegador, la invitación que no se reconoce se acepta si su grupo no sale en la lista, y no si sale con otro nombre`() {
        val c = CoordinadorDeGrupo(ConfigDeGrupo(true, "Redingo", setOf("Redingo", "Stravline"), liderExterno = true))
        // La lista del juego no lo trae (no los trae todos): puede ser el suyo; si no lo es, sale enseguida (en un grupo sin su líder).
        c.alVerGrupos(listOf(GrupoDeLaLista(7, "Banana PT", "Fulano", false, false, listOf("Fulano"))), 5_000_000)
        assertTrue(c.aceptarSinReconocer("Stravline"))
        // Sale sin nombre: tampoco se sabe cómo se llama.
        c.alVerGrupos(listOf(GrupoDeLaLista(8, "", "Redingo", true, false, listOf("Redingo"))), 5_001_000)
        assertTrue(c.aceptarSinReconocer("Stravline"))
        // Sale con otro nombre: la invitación es de otro grupo.
        c.alVerGrupos(listOf(GrupoDeLaLista(8, "Los de Payon", "Redingo", true, false, listOf("Redingo"))), 5_002_000)
        assertFalse(c.aceptarSinReconocer("Stravline"))
        assertTrue(c.aceptarInvitacion("Los de Payon", "Stravline", 5_002_000))
        // Con tu líder en la app (o siendo el líder, o cazando aparte), no.
        assertFalse(CoordinadorDeGrupo(ConfigDeGrupo(true, "Redingo", setOf("Redingo", "Stravline"))).aceptarSinReconocer("Stravline"))
        assertFalse(c.aceptarSinReconocer("Redingo"))
        assertFalse(CoordinadorDeGrupo(ConfigDeGrupo(true, "Redingo", setOf("Redingo", "Stravline"), liderExterno = true, aparte = setOf("Stravline")))
            .aceptarSinReconocer("Stravline"))
        // Y si entró a uno sin su líder, sale.
        val ajeno = EstadoDeGrupo(true, false, listOf(m("Fulano", lider = true), m("Stravline", yo = true)), 1, 1, nombre = "Banana PT")
        assertTrue(c.tic(5_100_000, "Stravline", "pay_fild04", ajeno, false).any { it is CoordinadorDeGrupo.Accion.SalirDelGrupo })
    }

    // ── Contra un servidor de grupos de mentira ────────────────────────────────────────────────────

    /** Un servidor de grupos como el del juego: nombres que no se repiten; la corona pasa al siguiente si sale el líder. */
    private class Servidor {
        class G(val id: Long, val nome: String, var lider: String, val membros: MutableList<String>)
        val grupos = LinkedHashMap<Long, G>()
        var sig = 100L
        fun grupoDe(n: String) = grupos.values.firstOrNull { g -> g.membros.any { it.equals(n, true) } }
        fun estado(n: String): EstadoDeGrupo {
            val g = grupoDe(n) ?: return EstadoDeGrupo(false, false, emptyList(), null, null, aceptaInvitaciones = true)
            val ms = g.membros.map { MiembroDeGrupo(it, "prt_fild08", true, true, it.equals(g.lider, true), it.equals(n, true), it.hashCode().toLong() and 0xffff, 50) }
            return EstadoDeGrupo(true, g.lider.equals(n, true), ms, 1, 1, llamaAlViajar = true, nombre = g.nome, aceptaInvitaciones = true)
        }
        /** Como la ventana de grupos: null = creado; si no, el motivo. */
        fun crear(n: String, nome: String): String? {
            if (grupoDe(n) != null) return "Você já está em um grupo."
            if (grupos.values.any { it.nome.equals(nome, true) }) return "Já existe um grupo com esse nome."
            val g = G(sig++, nome, n, mutableListOf(n)); grupos[g.id] = g; return null
        }
        fun salir(n: String) {
            val g = grupoDe(n) ?: return
            g.membros.removeIf { it.equals(n, true) }
            if (g.membros.isEmpty()) grupos.remove(g.id) else if (g.lider.equals(n, true)) g.lider = g.membros.first()
        }
    }

    private class Pj(val nombre: String, val config: ConfigDeGrupo) {
        val c = CoordinadorDeGrupo()
        var estado: EstadoDeGrupo? = null
        fun efectiva() = config.copy(lider = config.lider.ifBlank { nombre }, misPersonajes = ConfigDeGrupo.unirNombres(listOf(nombre), config.misPersonajes))
    }

    private fun correr(s: Servidor, pjs: List<Pj>, desde: Long, segundos: Int) {
        var ahora = desde
        repeat(segundos) {
            ahora += 1000
            for (p in pjs) {
                p.c.config = p.efectiva()
                for (a in p.c.tic(ahora, p.nombre, "prt_fild08", p.estado, false)) when (a) {
                    CoordinadorDeGrupo.Accion.PedirEstado -> p.estado = s.estado(p.nombre)
                    is CoordinadorDeGrupo.Accion.Crear -> {
                        val no = s.crear(p.nombre, a.nombre)
                        p.c.alCrear(ahora, no == null, no != null && RespuestaAlCrear.porElNombre(no), no != null && RespuestaAlCrear.porEstarEnGrupo(no), no.orEmpty())
                        p.estado = s.estado(p.nombre)
                    }
                    is CoordinadorDeGrupo.Accion.SalirDelGrupo -> { s.salir(p.nombre); p.estado = s.estado(p.nombre) }
                    is CoordinadorDeGrupo.Accion.Invitar -> {
                        CoordinadorDeGrupo.anotarInvitacion(a.nombre, ahora)
                        val g = s.grupoDe(p.nombre)
                        val o = pjs.firstOrNull { it.nombre.equals(a.nombre, true) }
                        if (g != null && o != null && s.grupoDe(o.nombre) == null) {
                            o.c.config = o.efectiva()
                            if (o.c.aceptarInvitacion(g.nome, o.nombre, ahora)) { g.membros += o.nombre; o.estado = s.estado(o.nombre) }
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    @Test fun `con el nombre del líder ocupado por un grupo viejo, el grupo igual se arma`() {
        val s = Servidor()
        // Un grupo viejo con el nombre del líder (p. ej. de un acompañante que quedó desconectado adentro: dura hasta 24 h).
        s.grupos[1] = Servidor.G(1, "LiderV", "Fulano", mutableListOf("Fulano"))
        val mios = setOf("LiderV", "UnoV", "DosV")
        val pjs = listOf(Pj("LiderV", ConfigDeGrupo(true, "", mios)), Pj("UnoV", ConfigDeGrupo(true, "LiderV", mios)), Pj("DosV", ConfigDeGrupo(true, "LiderV", mios)))
        correr(s, pjs, 3_000_000_000L, 180)
        val g = s.grupoDe("LiderV")!!
        assertEquals("LiderV 2", g.nome)
        assertEquals(setOf("LiderV", "UnoV", "DosV"), g.membros.toSet())
        assertEquals("LiderV", g.lider)
    }

    @Test fun `con el nombre elegido ocupado por otro jugador, el grupo se arma con el del líder`() {
        val s = Servidor()
        s.grupos[1] = Servidor.G(1, "Los Pibes", "Mengano", mutableListOf("Mengano", "Zutano"))
        val mios = setOf("LiderW", "UnoW", "DosW")
        val pjs = listOf(Pj("LiderW", ConfigDeGrupo(true, "", mios, nombre = "Los Pibes")),
            Pj("UnoW", ConfigDeGrupo(true, "LiderW", mios, nombre = "Los Pibes")), Pj("DosW", ConfigDeGrupo(true, "LiderW", mios, nombre = "Los Pibes")))
        correr(s, pjs, 4_000_000_000L, 600)
        val g = s.grupoDe("LiderW")!!
        assertEquals("LiderW", g.nome)
        assertEquals(setOf("LiderW", "UnoW", "DosW"), g.membros.toSet())
        // El de otro jugador sigue como estaba.
        assertEquals(listOf("Mengano", "Zutano"), s.grupos[1]!!.membros)
    }
}
