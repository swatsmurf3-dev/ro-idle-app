package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.380 (Angel: «revisa porque la mayoría no está usando habilidades» y «también revisa si se calcula el uso de pociones azules etc»). Al monstruo
 * que el SP que se recupera solo no llegaba a pagar, la app le ponía en el Bot la lista vacía: golpe normal siempre, aunque el SP estuviera
 * lleno. Ahora su habilidad va contra todos mientras tenga SP, el propio Bot guarda el SP de los buffs y las pociones de SP se compran con una
 * cuenta: lo que de verdad da cada una y cuántas se pagan solas en su mapa.
 */
class HabilidadesConSpV380Test {
    private val d = DatosDelJuego.delRecurso()
    private var n = 0
    private fun p(id: Int, donde: Long, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde, refino)
    private class U(val nombre: String, val yo: Luchador, val sp: Int, val hab: List<HabilidadOfensiva>)
    private fun uno(nombre: String, clase: String, nivel: Int, deClase: Int, a: Atributos, hp: Int, sp: Int, arma: List<EnMochila>, pasivas: Map<Int, Int>, vararg hab: Triple<Int, Int, String>) =
        U(nombre, Maestrias.aplicar(Luchador.armar(nivel, a, hp, emptyMap(), listOf(p(15011, 16, 5), p(2560, 4, 5), p(2458, 64, 5), p(5583, 256, 5)) + arma, d, clase, sumarEquipo = true,
            nivelClase = deClase), pasivas, emptySet(), d), sp, hab.map { (id, nv, nom) -> d.habilidad(id, nv, nom)!! })
    private val espada = uno("Espada", "Swordman", 50, 38, Atributos(43, 1, 20, 35, 35, 1), 1767, 181, listOf(p(13424, 2, 5)), mapOf(2 to 10, 4 to 10),
        Triple(5, 10, "Golpe Fulminante"), Triple(7, 7, "Impacto Explosivo"))
    private val arco = uno("Arco", "Archer", 50, 38, Atributos(1, 32, 15, 10, 54, 22), 1387, 155, listOf(p(1748, 34, 5), p(1755, 32768, cantidad = 581)), mapOf(43 to 10, 44 to 7),
        Triple(46, 10, "Disparo Doble"))
    private val vara = uno("Vara", "Mage", 45, 33, Atributos(1, 1, 13, 53, 37, 1), 956, 495, listOf(p(1651, 2, 5), p(2101, 32)), mapOf(9 to 10),
        Triple(14, 10, "Lanzas de Hielo"), Triple(19, 10, "Lanzas de Fuego"))
    private val carro = uno("Carro", "Merchant", 50, 38, Atributos(60, 20, 30, 1, 30, 1), 2200, 160, listOf(p(1354, 34, 5)), emptyMap(), Triple(42, 10, "Mammonita"))

    private fun plan(u: U, mapa: String, mientras: Boolean = true) = HabilidadesPorMonstruo.elegir(mapa, u.yo, d, null, emptySet(), u.hab, u.sp, mientrasTengaSp = mientras)!!
    private fun medir(u: U, mapa: String, sp: Double) = MotorDeCaza.rendimiento(mapa, u.yo, d, null, emptySet(), Pociones.de(emptyList(), d), 1.0, null, u.hab, u.sp, corregir = false, spExtraHora = sp)
    private fun cuenta(u: U, mapa: String, precio: Int? = 50, expPorZeny: Double? = null) =
        PocionesDeSp.cuenta(u.yo, u.hab, u.sp, 505, precio, expPorZeny, { d.objeto(it)?.nombre ?: "#$it" }) { medir(u, mapa, it) }

    // ——— Las habilidades ———

    @Test fun `la habilidad va contra todos los que no caen en dos golpes mientras tenga SP`() {
        for (u in listOf(espada, arco)) for (mapa in listOf("orcsdun02", "pay_fild10")) {
            val antes = plan(u, mapa, mientras = false); val ahora = plan(u, mapa)
            // Como estaba: el SP que recupera solo no llegaba a todos, y a los demás les pegaba normal con el SP lleno.
            assertTrue(antes.porMonstruo.values.any { it == null }, "${u.nombre} en $mapa: ${antes.razon}")
            assertTrue(ahora.porMonstruo.values.all { it != null }, "${u.nombre} en $mapa: ${ahora.razon}")
            // Los que ya la tenían, con la misma.
            antes.porMonstruo.filterValues { it != null }.forEach { (mob, h) -> assertEquals(h?.id, ahora.porMonstruo[mob]?.id, "${u.nombre} en $mapa") }
            assertTrue("mientras tenga SP; reducción estimada" in ahora.razon, ahora.razon)
            assertFalse("mientras tenga SP" in antes.razon, antes.razon)
            assertTrue(ahora.spPide > ahora.spRecupera && ahora.spRecupera > 0, "${ahora.spPide} y ${ahora.spRecupera}")
            // Sin pociones, lo peor que pasa es ahorrar un poco menos.
            assertTrue(ahora.ahorroPct >= antes.ahorroPct * 0.7, "${ahora.ahorroPct} contra ${antes.ahorroPct}")
        }
        // A quien le alcanza para todos, nada cambia.
        assertEquals(plan(vara, "orcsdun02", mientras = false), plan(vara, "orcsdun02"))
    }

    @Test fun `al bot le llega la lista de cada monstruo con su habilidad`() {
        val perfil = PerfilDeCombate("Espada", 1, 50, espada.yo.atributos, 1767, espada.yo.armaTipo, mapOf(5 to 10, 7 to 7))
        fun listas(mientras: Boolean): Map<String, Int> {
            val c = ConfigDeRol.aplicar(JSONObject("""{"v":1,"modoDeAtaque":"apenas-basico"}"""), perfil, Rol.CUERPO, false, false, plan(espada, "orcsdun02", mientras), false)
            assertEquals("skills-e-basico", EditarConfig.modo(c))
            val por = c.getJSONObject("skills").getJSONObject("porMonstro")
            return por.keys().asSequence().associateWith { por.getJSONObject(it).also { o -> assertFalse(o.getBoolean("herdar")) }.getJSONArray("lista").length() }
        }
        assertEquals(3, listas(true).size)
        assertTrue(listas(true).values.all { it > 0 }, "${listas(true)}")
        assertTrue(listas(false).values.any { it == 0 }, "una lista vacía es «golpe normal siempre»: ${listas(false)}")
    }

    @Test fun `la que gasta algo mas que SP sigue solo donde la paga lo que recupera`() {
        for (mapa in listOf("orcsdun02", "pay_fild10", "ama_fild01")) assertEquals(plan(carro, mapa, mientras = false).porMonstruo, plan(carro, mapa).porMonstruo, mapa)
        // Y si lo demás le quitaría el SP a algo mucho mejor (Mammonita cuesta 5 y Golpe Fulminante 15), a ese monstruo le sigue pegando normal.
        val dos = U("Carro", carro.yo, carro.sp, carro.hab + espada.hab.first())
        val antes = plan(dos, "pay_fild10", mientras = false); val ahora = plan(dos, "pay_fild10")
        assertEquals(antes.porMonstruo, ahora.porMonstruo, "${antes.razon} → ${ahora.razon}")
        assertTrue(ahora.porMonstruo.values.any { it == null } && ahora.porMonstruo.values.any { it?.id == 42 }, ahora.razon)
        assertTrue(ReglasHabilidades.gastanAlgoMas.containsAll(listOf(42, 254, 229, 230, 523, 524)))
        // Las de siempre gastan solo SP.
        assertTrue(listOf(5, 7, 13, 14, 19, 46, 56, 62, 253).none { it in ReglasHabilidades.gastanAlgoMas })
    }

    // ——— El SP de los buffs lo guarda el propio Bot ———

    private fun apoyo(id: Int, gatillo: String = "manter", destino: String = "eu") = JSONObject().put("skillId", id).put("gatilho", gatillo).put("destino", destino).put("ativa", true)
    private fun config(ataques: List<Int>, vararg apoyos: JSONObject, modo: String = "skills-e-basico") = JSONObject().put("v", 1).put("modoDeAtaque", modo)
        .put("skills", JSONObject().put("porMonstro", JSONObject()).put("geral", JSONArray().apply { ataques.forEach { put(JSONObject().put("skillId", it).put("nivel", "aprendido")) } }))
        .put("suporte", JSONObject().put("lista", JSONArray().apply { apoyos.forEach { put(it) } }))

    @Test fun `guarda el SP del buff mas caro que mantiene, y nada si cuesta como un ataque`() {
        // Mejorar Concentración al nivel 10: 70 de SP; Disparo Doble: 12. De 155: la mitad (46 % → de 5 en 5, 50 %).
        val costos = mapOf(45 to 70, 46 to 12, 8 to 10, 34 to 64)
        fun con(c: JSONObject, spMax: Int = 155, costo: (Int) -> Int = { costos[it] ?: 0 }) = ConfigDeRol.guardarSp(c, costo, spMax) to EditarConfig.guardarSpDe(c)
        val arquero = config(listOf(46), apoyo(45))
        assertEquals(50 to 50, con(arquero))
        assertEquals(JSONObject().put("ligado", true).put("porcento", 50).toString(), arquero.getJSONObject("guardarSp").toString())
        // El que cuesta menos que el ataque no hace falta guardarlo; el que no entra en el 90 % de su SP, tampoco sirve.
        assertEquals(0 to 0, con(config(listOf(46), apoyo(8))))
        assertEquals(0 to 0, con(config(listOf(46), apoyo(45)), spMax = 75))
        // Sin saber lo que cuesta (la lista de habilidades todavía no llegó), el 30 % de fábrica del juego.
        assertEquals(30 to 30, con(config(listOf(46), apoyo(45)), costo = { 0 }))
        // Una cura o un buff apagado no cuentan; sin ataques o solo con golpe normal, no hay nada que frenar.
        assertEquals(0 to 0, con(config(listOf(46), apoyo(142, "hp"), apoyo(45).put("ativa", false))))
        assertEquals(0 to 0, con(config(emptyList(), apoyo(45))))
        assertEquals(0 to 0, con(config(listOf(46), apoyo(45), modo = "apenas-basico")))
        // El que tú pusiste más alto en el Bot se queda; el más bajo sube.
        assertEquals(70 to 70, con(EditarConfig.guardarSp(config(listOf(46), apoyo(45)), 70)))
        assertEquals(50 to 50, con(EditarConfig.guardarSp(config(listOf(46), apoyo(45)), 20)))
        // Como la barra del juego: de 5 en 5, de 5 a 95; 0 la apaga.
        assertEquals(listOf(5, 45, 95, 0), listOf(1, 47, 100, 0).map { EditarConfig.guardarSpDe(EditarConfig.guardarSp(JSONObject(), it)) })
        // Se ve en lo que cambió de su config (y se vuelve a guardar si el servidor no la conserva).
        assertEquals(listOf("guardar SP para los buffs: tiene 0 y se pidió 50"), ConfigDeRol.diferencias(config(listOf(46), apoyo(45)), arquero))
    }

    @Test fun `las pociones de SP del Bot se toman desde donde deja de atacar con habilidades`() {
        fun umbral(c: JSONObject, rol: Rol = Rol.DISTANCIA) =
            ConfigDeRol.pocionesSp(EditarConfig.pociones(c, "pocoesSp", emptyList(), 10), rol, listOf(505), 155)?.let { EditarConfig.pocionesDe(it, "pocoesSp") }
        assertEquals(listOf(505) to 30, umbral(config(listOf(46))))
        // Con «Guardar SP para los buffs» al 50 %, por debajo no ataca con habilidades: con el límite en 30 no bebería nunca para seguir.
        assertEquals(listOf(505) to 50, umbral(EditarConfig.guardarSp(config(listOf(46), apoyo(45)), 50)))
        assertEquals(listOf(505) to 40, umbral(config(listOf(46)), Rol.APOYO_ATAQUE))
    }

    @Test fun `Primeros Auxilios no frena los ataques con el SP bajo`() {
        // Cualquiera lo trae desde Principiante: con él en la lista, al 20 % de SP la app pasaba el bot a golpe normal hasta recuperar el 45 %.
        val conAuxilios = config(listOf(5), apoyo(142, "hp"))
        assertFalse(ConfigDeRol.reservarSp(conAuxilios, conAuxilios, 20, 181))
        assertEquals("skills-e-basico", EditarConfig.modo(conAuxilios))
        assertFalse(ConfigDeRol.cuidaSuSp(Rol.CUERPO, listOf(apoyo(142, "hp"), apoyo(53, "status"), apoyo(8))))
        // Curar o levantar a otros, sí es para guardar su SP; y quien apoya, siempre.
        assertTrue(ConfigDeRol.cuidaSuSp(Rol.CUERPO, listOf(apoyo(28, "hp", "grupo"))))
        assertTrue(ConfigDeRol.cuidaSuSp(Rol.APOYO_ATAQUE, emptyList()))
        val cura = config(listOf(5), apoyo(28, "hp", "grupo"))
        assertTrue(ConfigDeRol.reservarSp(cura, cura, 20, 181))
        assertEquals("apenas-basico", EditarConfig.modo(cura))
        // Un buff al grupo frenaba los ataques igual: si el propio Bot ya le guarda SP, la app no tiene que pararlos.
        val buff = config(listOf(5), apoyo(34, destino = "grupo"))
        val conReserva = EditarConfig.guardarSp(buff, 40)
        assertFalse(ConfigDeRol.reservarSp(conReserva, conReserva, 20, 181))
        assertTrue(ConfigDeRol.reservarSp(buff, buff, 20, 181))
    }

    @Test fun `lee del servidor lo que cuesta cada habilidad`() {
        fun lista(vararg h: Triple<Int, Int, Int>) = ServidorFalso.variable(Id.ZC_SKILLINFO_LIST,
            Escritor(37 * h.size).also { e -> h.forEach { (id, nv, sp) -> e.u16(id).u32(1).u16(nv).u16(sp).u16(1).cadena("x", 24).u8(1) } }.bytes())
        val leido = Fragmento.Paquete(Id.ZC_SKILLINFO_LIST, lista(Triple(45, 10, 70), Triple(46, 10, 12), Triple(43, 10, 0)))
        assertEquals(mapOf(45 to 70, 46 to 12), Leer.spDeHabilidades(leido))
        assertEquals(mapOf(45 to 10, 46 to 10, 43 to 10), Leer.habilidades(leido), "los niveles, como siempre")
        val sube = Fragmento.Paquete(Id.ZC_SKILLINFO_UPDATE, ServidorFalso.fijo(Id.ZC_SKILLINFO_UPDATE, Escritor(9).u16(45).u16(9).u16(65).u16(1).u8(1).bytes()))
        assertEquals(45 to 65, Leer.habilidadSp(sube)); assertEquals(45 to 9, Leer.habilidad(sube))
        // Y queda en lo que la app sabe de cada una.
        val e = EstadoBot.leer("""{"v":1,"tipo":"status","ok":true,"skills":[{"skillId":45,"chave":"AC_CONCENTRATION","nome":"Concentrar","aprendido":10,"aceita":false},
            {"skillId":46,"chave":"AC_DOUBLE","nome":"Rajada de Flechas","aprendido":10,"aceita":true},{"skillId":43,"chave":"AC_OWL","nome":"Olhos de Coruja","aprendido":10,"aceita":false}]}""")!!
        assertEquals(listOf(70, 12, 0), e.conSp(Leer.spDeHabilidades(leido)).skills!!.map { it.sp })
        assertEquals(e, e.conSp(emptyMap()))
    }

    @Test fun `si el juego no acepta la reserva, la config va sin eso y no lo vuelve a intentar`() {
        val r = RechazosConfig()
        val c = EditarConfig.guardarSp(config(listOf(46), apoyo(45)), 50)
        assertEquals(50, EditarConfig.guardarSpDe(r.limpiar(c)))
        assertFalse(r.aprenderReserva(listOf("suporte.lista[0]: nível inválido")))
        assertTrue(r.aprenderReserva(listOf("se esperaba el bloque \"Guardar SP para los buffs\"")))
        assertFalse(r.limpiar(c).has("guardarSp"))
        assertEquals(listOf(46), LecturaCombate.ataques(r.limpiar(c)).toList())
        assertFalse(r.aprenderReserva(listOf("guardarSp.porcento: 50")), "ya va sin eso: otro rechazo es por otra cosa")
    }

    @Test fun `la sesion la manda otra vez sin la reserva y avisa`() {
        val red = RedFalsa(); val eventos = ArrayList<Evento>()
        val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
        fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
        sesion.iniciar(Cuenta("cuenta_1", "secreta", ""), ConfigServidor(), 1_000_000L)
        sesion.alAbrir(red.ultima); llega(ServidorFalso.loginAceptado3(2000001L, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001L).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001L, 0, "Arco", 50, 3, "pay_fild07")), ServidorFalso.estadoDelPin(0, 2000001L))
        llega(ServidorFalso.mapaAsignado(150001L, "pay_fild07", "127.0.0.1", 5121)); sesion.alAbrir(red.ultima); llega(ServidorFalso.entradaAceptada3())
        fun orden() = red.enviados.map { it.second }.last { Lector(it).u16() == Id.CZ_RAGIDLE_BOT_ACAO }.let { JSONObject(Lector(it, 4).resto()) }
        // Las habilidades que manda al entrar traen su SP: queda en lo que se sabe de cada una.
        llega(ServidorFalso.variable(Id.ZC_SKILLINFO_LIST, Escritor(37).u16(45).u32(4).u16(10).u16(70).u16(1).cadena("AC_CONCENTRATION", 24).u8(0).bytes()))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"status","ok":true,"revisao":1,"skills":[{"skillId":45,"chave":"AC_CONCENTRATION","nome":"Concentrar","aprendido":10,"aceita":false}]}"""))
        assertEquals(70, eventos.filterIsInstance<Evento.Bot>().last { it.estado.skills != null }.estado.skills!!.single().sp)
        sesion.guardarConfig(EditarConfig.guardarSp(config(listOf(46), apoyo(45)), 50))
        val primera = orden()
        assertEquals("aplicar", primera.getString("verbo")); assertEquals(50, EditarConfig.guardarSpDe(primera.getJSONObject("config")))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, JSONObject().put("v", 1).put("tipo", "resposta").put("requestId", primera.getInt("requestId")).put("ok", false).put("erro", "config-invalida")
            .put("problemas", JSONArray().put("guardarSp: era esperado o bloco \"Guardar SP para os buffs\"")).toString()))
        val segunda = orden()
        assertEquals("aplicar", segunda.getString("verbo")); assertTrue(segunda.getInt("requestId") != primera.getInt("requestId"))
        assertFalse(segunda.getJSONObject("config").has("guardarSp"))
        assertEquals(listOf(46), LecturaCombate.ataques(segunda.getJSONObject("config")).toList())
        assertTrue(eventos.filterIsInstance<Evento.Linea>().any { "el juego no aceptó «Guardar SP para los buffs»; sigo sin eso." in it.texto })
    }

    // ——— Las pociones de SP ———

    @Test fun `cada pocion da lo que dice el motor del juego segun su INT y sus habilidades`() {
        assertEquals(85, da(505, espada.yo))
        assertEquals(60, da(505, arco.yo))
        // Mago con 53 de INT, 3 más de su vara, y Aumentar Recuperación de SP al 10: 50 × (100 + 112 + 100) %.
        assertEquals(56, vara.yo.atributos.int); assertEquals(156, da(505, vara.yo))
        assertEquals(85, da(9000111, espada.yo))
        assertEquals(34, da(533, espada.yo))
        assertEquals(0, da(501, espada.yo))
    }
    private fun da(id: Int, l: Luchador) = Pociones.spQueDa(id, l)

    @Test fun `mas SP nunca rinde menos y sin pociones todo da lo mismo que antes`() {
        for (u in listOf(espada, arco, vara)) for (mapa in listOf("orcsdun02", "pay_fild10")) {
            val sin = MotorDeCaza.rendimiento(mapa, u.yo, d, null, emptySet(), Pociones.de(emptyList(), d), 1.0, null, u.hab, u.sp, corregir = false)!!
            assertEquals(sin.expHora, medir(u, mapa, 0.0)!!.expHora, 1e-6)
            val ritmos = listOf(0.0, 5_000.0, 20_000.0, 60_000.0, 1e9).map { medir(u, mapa, it)!!.expHora }
            ritmos.zipWithNext().forEach { (a, b) -> assertTrue(b >= a * 0.999, "${u.nombre} en $mapa: $ritmos") }
        }
    }

    @Test fun `al Espadachin y al Arquero las pociones de SP les cambian la caza y se pagan solas`() {
        for (u in listOf(espada, arco)) for (mapa in listOf("orcsdun02", "pay_fild10", "ama_fild01")) {
            val c = cuenta(u, mapa)!!
            assertTrue(c.pide > 5 * c.recupera && c.alcanza < 0.6, "${u.nombre} en $mapa: $c")
            val e = c.compra!!
            assertEquals(505, e.id); assertEquals(Pociones.spQueDa(505, u.yo), e.spCada); assertEquals(e.porHora * 50, e.costoHora)
            assertTrue(e.expPct > 50, "${u.nombre} en $mapa: ${e.texto}")
            // Nunca más de las que hacen falta para usarla con todos.
            assertTrue((e.porHora - 1) * e.spCada < c.pide - c.recupera, "${u.nombre} en $mapa: $c")
            // El zeny que queda cada hora, ya pagadas, no baja de dos tercios de lo que dejaba (y donde se perdía, no se pierde más).
            val sin = medir(u, mapa, 0.0)!!.zenyHora; val con = medir(u, mapa, e.porHora.toDouble() * e.spCada)!!.zenyHora - e.costoHora
            assertTrue(con >= sin - maxOf(0.0, sin) / 3 - 1e-6, "${u.nombre} en $mapa: de $sin a $con")
        }
    }

    @Test fun `caras no se compran, y a quien le alcanza con lo que recupera tampoco`() {
        val cara = cuenta(espada, "orcsdun02", precio = 5_000)!!
        assertNull(cara.compra, "$cara")
        assertNull(cuenta(espada, "orcsdun02", precio = null)!!.compra)
        val mago = cuenta(vara, "ama_fild01")!!
        assertNull(mago.compra); assertTrue(mago.alcanza > 0.99, "$mago")
        // Sin una habilidad que el motor sepa simular no se sabe lo que gasta: sin cuenta (sigue la reserva de siempre).
        assertNull(PocionesDeSp.cuenta(espada.yo, emptyList(), espada.sp, 505, 50, null, { "$it" }) { medir(espada, "orcsdun02", it) })
    }

    private val azul = PocionesDeSp.Eleccion(505, "Poción Azul", 100, 85, 60.0, 5_000)
    private fun bolsa(vararg x: Pair<Int, Int>) = x.map { (id, c) -> EnMochila(7, id, 0, c, 0L, 0) }

    @Test fun `compra las del tiempo que paso, con lo que lleva, lo que pesa y su zeny`() {
        fun n(e: PocionesDeSp.Eleccion? = azul, precio: Int? = 50, dinero: Long = 1_000_000, lleva: List<EnMochila> = emptyList(), pesoMax: Long? = 30_000, libre: Long? = null, desde: Long? = null) =
            PocionesDeSp.cuantasComprar(e, precio, dinero, lleva, 50, pesoMax, libre, desde)
        assertEquals(150, n(), "la primera vez, las de 1,5 h")
        // Volvió a los 12 min: las de 12 min, no otra vez las de hora y media. A las 3 h, las de 1,5 h como mucho.
        assertEquals(20, n(desde = 12 * 60_000L)); assertEquals(150, n(desde = 3 * 3_600_000L))
        assertEquals(0, n(desde = 0L)); assertEquals(0, n(desde = 3 * 60_000L), "5 no valen la compra: se juntan para el viaje siguiente")
        // Las que lleva cuentan, también las gratis de la cuenta.
        assertEquals(110, n(lleva = bolsa(505 to 10, 9000111 to 30))); assertEquals(0, n(lleva = bolsa(9000111 to 312)))
        // Lo más que lleva encima, por peso (30 % del máximo) y por cantidad.
        assertEquals(120, n(pesoMax = 20_000)); assertEquals(PocionesDeSp.TANDA_MAX, n(e = azul.copy(porHora = 700), pesoMax = 200_000))
        assertEquals(40, n(libre = 2_000)); assertEquals(0, n(libre = 0))
        // Un cuarto de su zeny como mucho.
        assertEquals(50, n(dinero = 10_000)); assertEquals(0, n(dinero = 1_500)); assertEquals(0, n(dinero = 0))
        assertEquals(0, n(precio = null)); assertEquals(0, n(e = null))
        // El peso libre: la mitad, dejando lugar para media hora de las de HP.
        assertEquals(5_000L, PocionesDeSp.pesoLibre(10_000, null, 0))
        assertEquals(3_000L, PocionesDeSp.pesoLibre(10_000, CompraDePociones.Compra(501, 100, "", 140.0), 100))
        assertEquals(0L, PocionesDeSp.pesoLibre(1_000, CompraDePociones.Compra(501, 100, "", 140.0), 100))
        assertNull(PocionesDeSp.pesoLibre(null, null, 0)); assertNull(PocionesDeSp.pesoLibre(Long.MAX_VALUE, null, 0))
    }

    @Test fun `va a la tienda solo por ellas si el viaje se paga`() {
        val c = PocionesDeSp.Cuenta("Golpe Fulminante", 12_000.0, 3_000.0, 0.25, azul)
        fun va(c0: PocionesDeSp.Cuenta? = c, sp: Long? = 40, lleva: List<EnMochila> = bolsa(501 to 50), desde: Long? = null, cuantas: Int = 100) =
            PocionesDeSp.valeElViaje(c0, sp, 181, lleva, desde) { cuantas }
        // 100 a 100 por hora con +60 %: una hora ganando 0,6 h de caza por 3 min de camino.
        assertTrue(va())
        assertFalse(va(cuantas = 20), "con 20 gana 0,12 h: no paga el camino")
        assertFalse(va(sp = 100), "tiene más de la mitad del SP"); assertFalse(va(sp = null))
        assertFalse(va(lleva = bolsa(9000111 to 40)), "le quedan 40 de las gratis")
        assertFalse(va(desde = 10 * 60_000L), "fue hace 10 min"); assertTrue(va(desde = 40 * 60_000L))
        assertFalse(va(c0 = c.copy(compra = null)), "no se le pagan solas"); assertFalse(va(c0 = null))
    }

    @Test fun `el informe dice lo que gasta, lo que recupera y las que lleva`() {
        val nombre = { id: Int -> d.objeto(id)?.nombre ?: "#$id" }
        val c = PocionesDeSp.Cuenta("Golpe Fulminante", 39_413.0, 3_339.0, 0.24, azul)
        assertEquals("usar siempre Golpe Fulminante gasta ≈ 39.413 de SP por hora y recupera ≈ 3.339: sin pociones la usa con el 24 % de los monstruos y a los demás les pega normal · " +
            "le convienen 100 Poción Azul por hora (+60 % de EXP por hora, 5.000 z por hora; cada una le da 85 de SP) · lleva 312 Poción Azul de la Cuenta y 7 Poción Azul",
            PocionesDeSp.resumen(c, bolsa(505 to 7, 9000111 to 312, 501 to 40), nombre))
        assertTrue(PocionesDeSp.resumen(c.copy(compra = null), emptyList(), nombre).endsWith("comprar pociones de SP no se paga solo · no lleva pociones de SP"))
        assertTrue("le alcanza sin pociones" in PocionesDeSp.resumen(c.copy(alcanza = 1.0, compra = null), emptyList(), nombre))
        assertTrue("no le conviene aquí ni con SP de sobra" in PocionesDeSp.resumen(c.copy(pide = 0.0, compra = null), emptyList(), nombre))
        assertEquals("", PocionesDeSp.resumen(null, emptyList(), nombre))
        // Con la cuenta de verdad, lo mismo que dice el motor.
        val e = cuenta(espada, "orcsdun02")!!
        assertTrue(abs(e.recupera - 3_339) < 60, "$e")
    }
}
