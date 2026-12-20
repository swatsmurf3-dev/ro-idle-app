package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La ronda de errores de la v1.168: cada prueba reproduce lo que fallaba (y falla con el código de antes). */
class RondaV168Test {
    private val datos = DatosDelJuego.delRecurso()

    // ── Sesión ────────────────────────────────────────────────────────────────────────────────────────────────────────────

    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    private fun ordenes() = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_BOT_ACAO }
        .map { JSONObject(Lector(it, 4).resto()) }
    private fun viajes() = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }.map { Lector(it, 2).cadena(16) }

    private fun entrar() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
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

    private fun dialogo(npc: Long, texto: String) = ServidorFalso.variable(TiendaPaquetes.ZC_SAY_DIALOG, Escritor(4).u32(npc).bytes() + texto.toByteArray())
    private fun menu(npc: Long, texto: String) = ServidorFalso.variable(TiendaPaquetes.ZC_MENU_LIST, Escritor(4).u32(npc).bytes() + texto.toByteArray())
    private fun cerrar(npc: Long) = ServidorFalso.fijo(0x00b6, Escritor(4).u32(npc).bytes())
    private fun sprite(quien: Long, job: Int) = ServidorFalso.fijo(0x01d7, Escritor(13).u32(quien).u8(0).u32(job.toLong()).u32(0).bytes())
    private fun entidad(gid: Long, nombre: String, x: Int, y: Int): ByteArray {
        val e = Escritor(104).u8(6).u32(gid).u32(0)
        repeat(59 - 9) { e.u8(0) }
        TiendaPaquetes.escribirPos(e, x, y)
        e.u8(0).u8(0).u8(0).u16(0).u16(0).u32(0).u32(0).u8(0).u16(0).cadena(nombre, 24)
        return ServidorFalso.variable(TiendaPaquetes.ZC_NOTIFY_STANDENTRY11, e.bytes())
    }

    @Test
    fun `una visita al Mestre que falla al leer su menu cuenta el fallo`() {
        entrar()
        sesion.esMapaDeCaza = { it.startsWith("prt_fild") }
        llega(ServidorFalso.cambioDeMapa("prt_fild08.gat"))
        val esp = datos.clases.getValue("Swordman")
        val ir = PasoDeClase.IrAlMestre(esp, "Espadachim", esp.troca?.mestre, "Mestre dos Espadachins", "izlude_in", "mestre-espadachim")
        val otras = PlanDeClase.otras("Novice", "Swordman", datos.clases)
        repeat(2) { vuelta ->
            pasar(1_000)
            assertNull(sesion.iniciarCambioDeClase(ir, otras))
            llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":false}"""))
            pasar(1_000)
            llega(ServidorFalso.cambioDeMapa("izlude_in.gat", 74, 170), entidad(5001L, "Mestre dos Espadachins", 74, 172))
            pasar(3_000)
            // El menú no nombra Espadachim: la visita termina al leer el paquete (no en su tic).
            llega(menu(5001, "Quero ser Mago:Sair"))
            val v = assertNotNull(sesion.claseActiva)
            assertTrue(v.terminado && !v.exito, lineas())
            // Antes quedaba en 0 y la app volvía a ir cada 30 s, sin esperar.
            assertEquals(vuelta + 1, sesion.claseFallos)
            // Vuelve a cazar (pregunta los canales, viaja y llega).
            pasar(5_000)
            llega(ServidorFalso.cambioDeMapa("prt_fild08.gat"))
            pasar(1_000)
        }
    }

    @Test
    fun `tras cambiar de clase en la ciudad del Mestre vuelve al ultimo mapa de caza`() {
        entrar()
        sesion.esMapaDeCaza = { it.startsWith("prt_fild") }
        llega(ServidorFalso.cambioDeMapa("prt_fild08.gat"))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":true}"""))
        val esp = datos.clases.getValue("Swordman")
        sesion.claseEsperada = PasoDeClase.IrAlMestre(esp, "Espadachim", esp.troca?.mestre, "Mestre dos Espadachins", "izlude_in", "mestre-espadachim")
        sesion.claseOtras = PlanDeClase.otras("Novice", "Swordman", datos.clases)
        pasar(2_000)
        // Al entregar la prueba el servidor la lleva con el Mestre (una ciudad sin bot) y abre su diálogo.
        llega(ServidorFalso.cambioDeMapa("izlude_in.gat", 74, 170))
        llega(dialogo(5001, "Parabéns! Você concluiu a prova. Deseja se tornar um Espadachim?"))
        llega(menu(5001, "Sim:Não"))
        llega(cerrar(5001))
        llega(sprite(aid, 1))
        // Vuelve a cazar: pregunta los canales del mapa (4 s sin respuesta) y viaja.
        pasar(6_000)
        val v = assertNotNull(sesion.claseActiva)
        assertTrue(v.terminado && v.exito, lineas())
        // Antes volvía a «izlude_in» y se quedaba en la ciudad con el bot sin poder cazar.
        assertEquals("prt_fild08", v.regreso)
        assertTrue(viajes().any { it.startsWith("prt_fild08") }, viajes().toString())
    }

    @Test
    fun `montar el Peco o un traje no es un cambio de clase`() {
        // v1.211: el aspecto (0x01d7 tipo 0) de la misma clase montada o de un traje no pone el nivel de clase en 1.
        val fichas = ArrayList<Evento.Ficha>()
        val s2 = Sesion(red, TablaDeTamanos.delRecurso()) { e -> if (e is Evento.Ficha) fichas += e }
        s2.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        s2.alAbrir(red.ultima)
        s2.alRecibir(red.ultima, ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        s2.alAbrir(red.ultima)
        s2.alRecibir(red.ultima, Escritor(4).u32(aid).bytes() + ServidorFalso.cabeceraDePersonajes() + ServidorFalso.paginas(1))
        s2.alRecibir(red.ultima, ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Cavaleiro", 80, 7, "prontera")) +
            ServidorFalso.estadoDelPin(0, aid))
        s2.alRecibir(red.ultima, ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        s2.alAbrir(red.ultima)
        s2.alRecibir(red.ultima, ServidorFalso.entradaAceptada3())
        val antes = fichas.size
        s2.alRecibir(red.ultima, sprite(aid, 13))   // Cavaleiro en el Peco
        s2.alRecibir(red.ultima, sprite(aid, 22))   // el traje de boda
        assertEquals(antes, fichas.size, fichas.toString())
        // Una clase nueva de verdad, sí.
        s2.alRecibir(red.ultima, sprite(aid, 4008))
        assertEquals(4008, fichas.last().personaje.clase)
    }

    @Test
    fun `la config que no se guarda se reintenta 3 veces y despues se deja`() {
        entrar()
        llega(ServidorFalso.cambioDeMapa("prt_fild08.gat"))
        pasar(2_000)
        sesion.viajarYCazar("prt_fild01", JSONObject().put("v", 1).put("cacar", true))
        pasar(5_000)
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        var aplicados = 0
        repeat(8 * 60) {
            val o = ordenes().lastOrNull()
            if (o != null && o.getString("verbo") == "aplicar" && o.getInt("requestId") > aplicados) {
                aplicados = o.getInt("requestId")
                llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"resposta","requestId":${o.getInt("requestId")},"ok":false,"erro":"revisao-desatualizada","problemas":[]}"""))
            }
            llega(ServidorFalso.pingLive())
            pasar(1_000)
        }
        val reintentos = lineas().lines().filter { it.startsWith("Config: reintento") }
        // Antes cada fallo volvía la cuenta a cero («1 de 3» para siempre) y el bot quedaba apagado.
        assertEquals(listOf("(1 de 3)", "(2 de 3)", "(3 de 3)"), reintentos.map { it.substringAfterLast(" (").let { s -> "($s" }.removeSuffix(".") })
        assertNull(sesion.configSinGuardar)
        assertTrue(lineas().contains("no se guardó en 3 reintentos"), lineas())
    }

    @Test
    fun `tras un viaje la lista vieja de misiones no reemplaza a la del canal nuevo`() {
        entrar()
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_MISSOES, """{"v":1,"fioNovo":1,"missoes":[]}"""))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_MISSOES_V2, """{"v":1,"tipo":"estado","rev":1,"cartoes":[{"id":"caca","titulo":"Caça","estado":"em-andamento","objetivos":[]}]}"""))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_MISSOES_V2, """{"v":1,"tipo":"eden","graus":[{"grau":1,"cursos":[{"id":"eden-1","nome":"Curso 1","estado":"em-andamento","objetivos":[{"id":"o1","mob":1002,"progresso":1,"alvo":5}]}]}]}"""))
        fun ultima() = LectorDeMisiones.leer(eventos.filterIsInstance<Evento.Misiones>().last { !it.nuevas }.texto)!!.misiones.map { it.id }.toSet()
        assertEquals(setOf("caca", "eden-1"), ultima())
        // Otro servidor de mapa: entra de nuevo; la lista vieja llega antes que la del canal nuevo.
        llega(ServidorFalso.cambioDeServidor("prt_fild08.gat", "127.0.0.1", 5122))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_MISSOES, """{"v":1,"fioNovo":1,"missoes":[]}"""))
        // Antes salía como lista completa (vacía) y el piloto quitaba de su cola todo lo que no venía.
        assertEquals(setOf("caca", "eden-1"), ultima())
        // Llega el estado nuevo (solo tarjetas): el Eden de antes se queda hasta que llegue el suyo.
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_MISSOES_V2, """{"v":1,"tipo":"estado","rev":7,"cartoes":[{"id":"caca","titulo":"Caça","estado":"em-andamento","objetivos":[]}]}"""))
        assertEquals(setOf("caca", "eden-1"), ultima())
    }

    @Test
    fun `sin respuesta del canal nuevo en un minuto se usa la lista vieja`() {
        entrar()
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_MISSOES, """{"v":1,"fioNovo":1,"missoes":[{"id":"vieja","titulo":"Vieja","estado":"disponivel","objetivos":[]}]}"""))
        assertTrue(eventos.filterIsInstance<Evento.Misiones>().none { !it.nuevas })
        pasar(61_000)
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_MISSOES, """{"v":1,"fioNovo":1,"missoes":[{"id":"vieja","titulo":"Vieja","estado":"disponivel","objetivos":[]}]}"""))
        val l = LectorDeMisiones.leer(eventos.filterIsInstance<Evento.Misiones>().last { !it.nuevas }.texto)!!
        assertEquals(listOf("vieja"), l.misiones.map { it.id })
    }

    @Test
    fun `el estado del canal nuevo se queda entre servidores de mapa hasta que llega el nuevo`() {
        val e = EstadoMisionesV2()
        e.aplicar("""{"v":1,"tipo":"estado","rev":1,"cartoes":[{"id":"caca","titulo":"Caça","estado":"em-andamento","objetivos":[]}]}""")
        e.aplicar("""{"v":1,"tipo":"quadro","missoes":[{"id":3,"titulo":"Tablero","estado":"em-curso","atual":1,"total":5}]}""")
        e.nuevoServidor()
        assertFalse(e.listo)
        // Un delta antes del estado nuevo se ignora y pide el estado.
        assertTrue(e.aplicar("""{"v":1,"tipo":"delta","de":1,"rev":2,"cartoes":[]}""").pedirDeNuevo)
        e.aplicar("""{"v":1,"tipo":"estado","rev":9,"cartoes":[{"id":"caca","titulo":"Caça","estado":"em-andamento","objetivos":[]}]}""")
        assertTrue(e.listo)
        val ids = LectorDeMisiones.leer(e.comoLista())!!.misiones.map { it.id }
        assertTrue("caca" in ids && "quadro-3" in ids, ids.toString())
    }

    @Test
    fun `con la respuesta lenta de una habilidad de la build no gasta el punto en un relleno`() {
        entrar()
        sesion.seguirBuild(BuildsDePrueba.deLaComunidad("cavaleiro-tyr"))
        // La 2 es de la build y se puede subir; la 49 no es de la build (sería el relleno). Dos puntos libres.
        llega(ServidorFalso.habilidadesSubibles(Triple(1, 9, false), Triple(2, 0, true), Triple(49, 0, true)), ServidorFalso.parametro(12, 2))
        sesion.gastarPuntosParaCambio = true
        pasar(1_000)
        fun subidas() = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_UPGRADE_SKILLLEVEL }.map { Lector(it, 2).u16() }
        assertEquals(listOf(2), subidas())
        // El servidor no confirma en 4 s (respuesta lenta): la siguiente vez es la 2 otra vez, no la 49.
        pasar(5_000)
        assertEquals(2, subidas().last(), subidas().toString())
        // Tras tres veces sin subir, sí rellena con otra.
        pasar(15_000)
        assertEquals(49, subidas().last(), subidas().toString())
    }

    // ── Paquetes ───────────────────────────────────────────────────────────────────────────────────────────────────────────

    /** 0x0b0a con el EQUIPITEM_INFO de 67 bytes (refino tras WearState). */
    private fun item67(indice: Int, item: Int, puesto: Long, refino: Int): ByteArray =
        Escritor(67).u16(indice).u32(item.toLong()).u8(5).u32(0x02).u32(puesto).u8(refino)
            .u32(0).u32(0).u32(0).u32(0)
            .u32(0).u16(0).u16(0).u8(0)
            .crudo(ByteArray(25)).u8(1).bytes()

    @Test fun `la lista de equipo 0x0b0a se lee entera`() {
        val cuerpo = byteArrayOf(0) + item67(2, 1201, 0x02, 5) + item67(3, 2301, 0x10, 4)
        val p = Fragmento.Paquete(Id.ZC_SPLIT_ITEMLIST_EQUIP, ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_EQUIP, cuerpo))
        val l = Leer.mochila(p)
        assertEquals(listOf(1201 to 5, 2301 to 4), l.map { it.itemId to it.refino })
    }

    // ── Equipo ─────────────────────────────────────────────────────────────────────────────────────────────────────────────

    private val tyr = datos.builds.first { it.id == "cavaleiro-tyr" }

    @Test fun `con el calzado del Eden puesto no pide comprar otra vez las Sandalias que ya tiene`() {
        // Botas del Eden puestas (se pusieron con misiones), las Sandalias de la build en la mochila y Elunium para +3.
        val m = listOf(EnMochila(1, 2401, 5, 1, 0L, 0), EnMochila(2, 2456, 5, 1, 64L, 0), EnMochila(3, 985, 3, 10, 0L, 0))
        // Sin viajes a la forja (misiones): las del Eden se quedan; nada que comprar en esa ranura.
        val sin = EquipoDeBuild.revisar(tyr, 20, "Swordman", m, datos, 1_000_000, 250_000, refinoPosible = false)!!
        val l1 = sin.lineas.first { it.ranura == RanuraDeBuild.CALZADO }
        // (Otra pieza de la build para esa ranura, como los Zapatos, sí se puede comprar: no es la que ya tiene.)
        assertTrue(l1.estado != EquipoDeBuild.Estado.COMPRAR || l1.objeto != 2401, l1.texto)
        val plan = DirectorDeEquipo.planDeLaBuild("X", "f", sin, 1_000_000, 250_000, datos)
        assertTrue(plan == null || (listOf(plan.objeto.id) + plan.lote.map { it.objeto.id }).none { it == 2401 }, plan?.razon)
        // Con viajes a la forja y el material: las Sandalias se refinan en la mochila hasta +3 y, al superar a las del Eden, se ponen
        // (v1.184; antes se ponían a +0 y se refinaban puestas). Tampoco se compran otra vez.
        val con = EquipoDeBuild.revisar(tyr, 20, "Swordman", m, datos, 1_000_000, 250_000, refinoPosible = true)!!
        val l2 = con.lineas.first { it.ranura == RanuraDeBuild.CALZADO }
        assertEquals(EquipoDeBuild.Estado.PREPARAR, l2.estado, l2.texto); assertEquals(2401, l2.objeto); assertEquals(3, l2.refinarA)
        // Ya puestas, se quedan (no vuelve a las del Eden: las mismas cuentas en los dos sentidos).
        val puestas = listOf(EnMochila(1, 2401, 5, 1, 64L, 0), EnMochila(2, 2456, 5, 1, 0L, 0), EnMochila(3, 985, 3, 10, 0L, 0))
        val r3 = EquipoDeBuild.revisar(tyr, 20, "Swordman", puestas, datos, 1_000_000, 250_000, refinoPosible = true)!!
        assertEquals(EquipoDeBuild.Estado.PUESTO, r3.lineas.first { it.ranura == RanuraDeBuild.CALZADO }.estado)
    }

    @Test fun `con otra pieza igual en la mochila no cuenta con refinarla`() {
        // Sandalias puestas y otras iguales en la mochila: el refino automático no sabe cuál subir (no la refina).
        val m = listOf(EnMochila(1, 2401, 5, 1, 64L, 0), EnMochila(4, 2401, 5, 1, 0L, 0), EnMochila(2, 2456, 5, 1, 0L, 0), EnMochila(3, 985, 3, 4, 0L, 0))
        val r = EquipoDeBuild.revisar(tyr, 20, "Swordman", m, datos, 1_000_000, 250_000, refinoPosible = true)!!
        val l = r.lineas.first { it.ranura == RanuraDeBuild.CALZADO }
        // Se pone las del Eden (rinden más ya) en vez de esperar un refino que nunca llega.
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, l.estado, l.texto); assertEquals(2456, l.objeto)
    }

    @Test fun `con uno de la cuenta y uno comun la forja no dice que falta material`() {
        val o = datos.objetos.first { it.equipo?.grupo == "Armor" && it.equipo.refinable && it.equipo.donde == 16 }
        val puesta = EnMochila(7, o.id, 4, 1, 16, 0)
        val comun = EnMochila(8, 985, 3, 1, 0, 0)
        val deLaCuenta = EnMochila(9, 9000125, 3, 1, 0, 0)
        val p = PlanDeRefino.evaluar(listOf(puesta, comun, deLaCuenta), datos, 10000, 5000, false).single()
        assertEquals(PlanDeRefino.Estado.LISTO, p.estado)
        val pieza = puesta.copy(puesto = 0)
        val mo = listOf(pieza, comun, deLaCuenta)
        val ficha = { tem: Int -> RefinoServidor.leer("""{"v":1,"indice":7,"itemId":${o.id},"refino":0,"motivo":"pode","zeny":10000,"degrau":{"materialId":9000125,"materialPrecisa":2,"materialTem":$tem,"preco":2000,"taxa":10000}}""")!! }
        assertNull(RefinoServidor.impedimento(ficha(2), p, pieza, mo, 10000, 5000))
        // Si el servidor dice que no le alcanza, manda él.
        assertEquals("material insuficiente", RefinoServidor.impedimento(ficha(1), p, pieza, mo, 10000, 5000))
    }

    @Test fun `el botin se puede leer mientras otro hilo lo llena`() {
        val b = Botin()
        // Cada objeto nuevo cambia la estructura del mapa (recogió algo que no tenía): ahí se rompía la lectura de la pantalla.
        // 20.000 y no 200.000 (v1.299): cada lectura recorre todo lo recogido, y con 200.000 la prueba tardaba de 15 s a varios
        // minutos según cómo se repartieran los hilos (en GitHub, la mayor parte de las pruebas del núcleo).
        val empezo = java.util.concurrent.CountDownLatch(1)
        val escritor = Thread { empezo.await(); repeat(20_000) { b.agregar(it, 1) } }
        escritor.start()
        var leidas = 0
        empezo.countDown()
        while (escritor.isAlive) { b.lineas(datos); b.objetos; leidas++ }
        escritor.join()
        assertEquals(20_000L, b.objetos)
        assertTrue(leidas > 0)
    }

    // ── Cambio de clase: la búsqueda del Mestre ────────────────────────────────────────────────────────────────────────────

    private class Manos : ManosDelMandado {
        var t = 1_000_000L
        override val ahora get() = t
        override var mapaActual = "prt_fild08"
        override var posicion: Pair<Int, Int>? = 50 to 50
        override val zeny = 0L
        var npcs: List<Entidad> = emptyList()
        val enviados = ArrayList<ByteArray>()
        val viajes = ArrayList<String>()
        val lineas = ArrayList<String>()
        override fun entidades(): Collection<Entidad> = npcs
        override fun mochila() = Mochila()
        override fun enviar(b: ByteArray) { enviados += b }
        override fun viajar(mapa: String) { viajes += mapa }
        override fun apagarBot() {}
        override fun volverACazar(mapa: String, config: JSONObject?) {}
        override fun linea(t: String) { lineas += t }
    }

    // Una opción elegida; el 255 (cancelar el menú, v1.211) no cuenta.
    private fun elegido(m: Manos): Int? = m.enviados.lastOrNull { (it[0].toInt() and 0xff) == 184 && (it[6].toInt() and 0xff) != 255 }?.get(6)?.toInt()

    @Test fun `los parecidos por nombre no tapan al NPC de las coordenadas de la enciclopedia`() {
        val c = datos.clases.getValue("Knight")
        val v = MandadoDeClase(c, c.nombre, c.troca?.mestre, "Capitão da Cavalaria", "prt_in", "mestre-cavaleiro", "prt_fild08",
            PlanDeClase.otras("Swordman", c.id, datos.clases))
        val m = Manos(); v.tic(m, false, 0)
        // Llega a 88,95: cuatro guardias «Cavaleiro de Prontera» a su lado y el Capitão (otro nombre aquí) en 88,101.
        m.mapaActual = "prt_in"; m.posicion = 88 to 95
        m.npcs = listOf(Entidad(6001, 6, "Chivalry Captain", 88, 101), Entidad(7001, 6, "Cavaleiro de Prontera", 87, 96),
            Entidad(7002, 6, "Cavaleiro de Prontera", 89, 96), Entidad(7003, 6, "Cavaleiro de Prontera", 86, 95), Entidad(7004, 6, "Cavaleiro de Prontera", 90, 95))
        m.t += 1_000; v.tic(m, false, 0)
        // Camina al Capitão (no habla con un guardia) y al llegar le habla a él.
        repeat(3) { m.t += 3_000; v.tic(m, false, 0) }
        assertTrue(m.lineas.none { "hablo con Cavaleiro" in it }, m.lineas.toString())
        m.posicion = 88 to 99
        m.t += 3_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        assertTrue(m.lineas.any { "hablo con Chivalry Captain" in it }, m.lineas.toString())
    }

    @Test fun `nunca contesta Sim a una pregunta para desistir de la prueba`() {
        val c = datos.clases.getValue("Swordman")
        val v = MandadoDeClase(c, c.nombre, c.troca?.mestre, null, "izlude_in", "mestre-espadachim", "prt_fild08",
            PlanDeClase.otras("Novice", c.id, datos.clases))
        val m = Manos(); v.tic(m, false, 0)
        m.mapaActual = "izlude_in"; m.posicion = 20 to 20
        m.npcs = listOf(Entidad(2, 6, "Examinador dos Espadachins", 21, 20))
        m.t += 1_000; v.tic(m, false, 0); m.t += 1_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        v.dialogoTexto(2, "Você quer desistir da prova e começar tudo de novo?")
        v.menu(m, 2, "Sim:Não")
        assertNull(elegido(m), m.lineas.toString())
        // Ni con el Mestre de verdad: una pregunta para dejar algo no se contesta con un «Sim» a secas.
        val obj = listOf("Espadachim", "Swordman")
        val otras = PlanDeClase.otras("Novice", "Swordman", datos.clases)
        assertNull(MandadoDeClase.opcion("Sim:Não", obj, otras, listOf("Deseja cancelar a troca de classe?")))
        assertEquals(1, MandadoDeClase.opcion("Sim:Não", obj, otras, listOf("Deseja se tornar um Espadachim?")))
    }

    @Test fun `un NPC al que no llega se deja a los 25 s y busca otro`() {
        val c = datos.clases.getValue("Swordman")
        val v = MandadoDeClase(c, c.nombre, c.troca?.mestre, null, "izlude_in", "mestre-espadachim", "prt_fild08",
            PlanDeClase.otras("Novice", c.id, datos.clases))
        val m = Manos(); v.tic(m, false, 0)
        m.mapaActual = "izlude_in"; m.posicion = 20 to 20
        // Detrás de una pared (no se acerca nunca): el más cercano a donde dejó el viaje, y otro un poco más lejos.
        m.npcs = listOf(Entidad(2, 6, "Instrutor Lucas", 26, 20), Entidad(3, 6, "Instrutora Ana", 20, 26))
        m.t += 1_000; v.tic(m, false, 0)
        repeat(10) { m.t += 3_000; v.tic(m, false, 0) }
        assertTrue(m.lineas.any { "no llego hasta Instrutor Lucas" in it }, m.lineas.toString())
        // Ahora camina hacia la otra: al llegar le habla.
        m.posicion = 20 to 24
        m.t += 3_000; v.tic(m, false, 0)
        assertEquals(MandadoDeClase.Fase.DIALOGO, v.fase)
        assertTrue(m.lineas.any { "hablo con Instrutora Ana" in it }, m.lineas.toString())
    }
}
