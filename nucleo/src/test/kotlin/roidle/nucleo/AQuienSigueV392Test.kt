package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A quién sigue quien solo apoya, y la ronda de buffs (v1.392; Angel: «Agrega las 2, no importa que no llegue a tiempo a darle los buffs … Pero sí que dé buffs a
 * quien ya se les acabaron»).
 */
class AQuienSigueV392Test {
    private val B = Buffs.BENDICION; private val AGI = Buffs.AUMENTAR_AGI
    private fun compa(id: Long, vararg faltan: Int, lejos: Int? = 40, lider: Boolean = false) = RondaDeBuffs.Compa(id, "P$id", lider, faltan.toList(), lejos)

    // ——— Lo que se le dice al Bot y lo que contesta ———

    @Test fun `la eleccion se le escribe al Bot como en el menu del juego`() {
        val c = JSONObject().put("postura", JSONObject().put("tipo", "ranged-buff")).put("modoNoGrupo", "seguir")
        assertTrue(EditarConfig.sigueAAlguien(c))
        assertFalse(EditarConfig.sigueAAlguien(JSONObject().put("postura", JSONObject().put("tipo", "melee"))))
        assertNull(EditarConfig.aQuienSigueDe(c))
        val otro = EditarConfig.aQuienSigue(c, 150003L)
        assertEquals("membro", otro.getJSONObject("quemSeguir").getString("modo")); assertEquals(150003L, otro.getJSONObject("quemSeguir").getLong("personagemId"))
        assertEquals(150003L, EditarConfig.aQuienSigueDe(otro)); assertEquals("seguir", otro.getString("modoNoGrupo"))
        val lider = EditarConfig.aQuienSigue(otro, null)
        assertEquals("""{"modo":"lider"}""", lider.getJSONObject("quemSeguir").toString()); assertNull(EditarConfig.aQuienSigueDe(lider))
        assertFalse(c.has("quemSeguir"), "sobre una copia")
        // Lo que decide el papel no lo mira: cambiar a quién sigue no hace que se arme otra vez su config.
        assertEquals(ConfigDeRol.firma(c), ConfigDeRol.firma(otro))
    }

    @Test fun `el estado del Bot dice si deja elegir a quien sigue y por que no sigue al elegido`() {
        val e = EstadoBot.leer("""{"v":1,"tipo":"resposta","ok":true,"capacidades":{"quemSeguir":true},"status":{"codigo":"apoiando","seguindo":150003,
            "escolhidoFora":{"personagemId":150004,"motivo":"outro-mapa","nome":"Tadeo"}}}""")!!
        assertEquals(true, e.eligeAQuienSeguir); assertEquals(150003L, e.siguiendoA)
        assertEquals(ElegidoFuera(150004L, "outro-mapa", "Tadeo"), e.elegidoFuera)
        val nada = EstadoBot.leer("""{"v":1,"tipo":"status","status":{"codigo":"apoiando","seguindo":null,"escolhidoFora":null}}""")!!
        assertNull(nada.eligeAQuienSeguir); assertNull(nada.siguiendoA); assertNull(nada.elegidoFuera)
        assertEquals(false, EstadoBot.leer("""{"v":1,"tipo":"resposta","capacidades":{"quemSeguir":false}}""")!!.eligeAQuienSeguir)
    }

    @Test fun `la eleccion guardada se lee igual`() {
        for (q in listOf(AQuienSigue.LoMejor, AQuienSigue.AlLider, AQuienSigue.Rondar, AQuienSigue.A("Tadeo"))) assertEquals(q, AQuienSigue.de(q.clave))
        assertEquals("Tadeo", (AQuienSigue.de("=Tadeo") as AQuienSigue.A).nombre)
        for (raro in listOf(null, "", "=", "otra cosa")) assertEquals(AQuienSigue.LoMejor, AQuienSigue.de(raro))
    }

    // ——— Qué buffs le tocan a cada uno y cuáles le faltan ———

    private fun apoyo(id: Int, destino: String = "grupo", con: JSONObject.() -> Unit = {}) =
        JSONObject().put("skillId", id).put("nivel", "aprendido").put("destino", destino).put("gatilho", "manter").apply(con)
    private fun config(vararg l: JSONObject) = JSONObject().put("suporte", JSONObject().put("lista", JSONArray(l.toList())))

    @Test fun `a cada uno le faltan los que le tocan de la lista del Bot y no tiene puestos`() {
        val cfg = config(apoyo(28), apoyo(B), apoyo(AGI) { put("destinatarios", JSONObject().put("modo", "nominal").put("membros", JSONArray(listOf(1L, 2L)))) },
            apoyo(CatalogoDeApoyo.ASSUMPTIO) { put("destinatarios", JSONObject().put("modo", "lider")) }, apoyo(Buffs.KYRIE), apoyo(Buffs.GLORIA) { put("ativa", false) },
            apoyo(Buffs.MAGNIFICAT, "eu"), apoyo(Buffs.ANGELUS), apoyo(Buffs.IMPOSITIO) { put("destinatarios", JSONObject().put("modo", "ambos")) })
        val sabe = mapOf(28 to 10, B to 10, AGI to 10, CatalogoDeApoyo.ASSUMPTIO to 5, Buffs.KYRIE to 10, Buffs.GLORIA to 5, Buffs.MAGNIFICAT to 5, Buffs.IMPOSITIO to 5)
        val da = BuffsDelGrupo.queDa(cfg, sabe)
        // Sin curar ni Kyrie (se gasta), la apagada, la que es solo para sí mismo y la que no sabe (Ángelus).
        assertEquals(listOf(B, AGI, CatalogoDeApoyo.ASSUMPTIO, Buffs.IMPOSITIO), da.map { it.id })
        val lider = BuffsDelGrupo.Uno(1L, true); val otro = BuffsDelGrupo.Uno(2L, false); val mago = BuffsDelGrupo.Uno(3L, false)
        assertEquals(listOf(B, AGI, 361, 66), BuffsDelGrupo.faltan(da, lider, emptySet()))
        assertEquals(listOf(B, AGI), BuffsDelGrupo.faltan(da, otro, emptySet()))
        assertEquals(listOf(B), BuffsDelGrupo.faltan(da, mago, emptySet()))
        assertEquals(listOf(B, 66), BuffsDelGrupo.faltan(da, mago, emptySet(), propio = true))
        // Los iconos de estado del cliente: Bendición 10, Aumentar AGI 12, Assumptio 110.
        assertEquals(listOf(AGI), BuffsDelGrupo.faltan(da, otro, setOf(10, 27)))
        assertEquals(listOf(66), BuffsDelGrupo.faltan(da, lider, setOf(10, 12, 110)))
        assertTrue(BuffsDelGrupo.apoyaAlGrupo(cfg)); assertFalse(BuffsDelGrupo.apoyaAlGrupo(config(apoyo(45, "eu")))); assertFalse(BuffsDelGrupo.apoyaAlGrupo(null))
    }

    @Test fun `la Adrenalina solo le falta a quien lleva hacha o maza`() {
        val da = BuffsDelGrupo.queDa(config(apoyo(111), apoyo(112)), mapOf(111 to 5, 112 to 5))
        assertEquals(listOf(111, 112), BuffsDelGrupo.faltan(da, BuffsDelGrupo.Uno(1L, false, "2hAxe"), emptySet()))
        assertEquals(listOf(112), BuffsDelGrupo.faltan(da, BuffsDelGrupo.Uno(1L, false, "Bow"), emptySet()))
        assertEquals(listOf(112), BuffsDelGrupo.faltan(da, BuffsDelGrupo.Uno(1L, false), emptySet()), "sin saber su arma no se dice que le falta")
    }

    @Test fun `los buffs puestos se nombran como en el juego`() {
        assertEquals("Bendición y Assumptio", BuffsDelGrupo.nombres(BuffsDelGrupo.puestos(setOf(10, 110, 4000)).sorted()))
        assertEquals("Bendición, Gloria y Aumentar AGI", BuffsDelGrupo.nombres(listOf(B, Buffs.GLORIA, AGI)))
        val oficiales = JSONObject(javaClass.getResource("juego.json")!!.readText()).getJSONObject("nombresHabilidades")
        for (id in BuffsDelGrupo.ICONOS.keys) assertEquals(oficiales.getString("$id"), BuffsDelGrupo.nombre(id), "habilidad $id")
        assertEquals(BuffsDelGrupo.ICONOS.size, BuffsDelGrupo.ICONOS.values.toSet().size, "cada uno con su icono")
        assertTrue(BuffsDelGrupo.DURAN.all { it in BuffsDelGrupo.ICONOS })
    }

    // ——— La ronda ———

    @Test fun `va primero con quien lleva mas tiempo sin sus buffs y cambia en cuanto se los pone`() {
        val r = RondaDeBuffs()
        // Al empezar, a nadie le falta nada: va con uno de paso.
        val primero = r.siguiente(listOf(compa(1), compa(2, lejos = 5), compa(3)), 0)!!
        assertEquals(2L, primero.id); assertEquals("va con P2", primero.texto())
        // Se le acaba uno al 3 y, después, dos al 1: primero el 3.
        assertEquals(2L, r.siguiente(listOf(compa(1), compa(2, lejos = 5), compa(3, B)), 5_000)!!.id, "a los 5 s de cambiar, todavía no")
        val d = r.siguiente(listOf(compa(1, B, AGI), compa(2, lejos = 5), compa(3, B)), 9_000)!!
        assertEquals(3L, d.id); assertEquals("va con P3: le falta Bendición", d.texto())
        assertEquals(3L, r.siguiente(listOf(compa(1, B, AGI), compa(2), compa(3, B, lejos = 8)), 25_000)!!.id, "todavía no se la pone")
        val sigue = r.siguiente(listOf(compa(1, B, AGI), compa(2), compa(3, lejos = 4)), 27_000)!!
        assertEquals(1L, sigue.id); assertEquals("va con P1: le faltan Bendición y Aumentar AGI", sigue.texto())
    }

    @Test fun `lo que no entra a su lado se deja y no se queda pegado a el`() {
        val r = RondaDeBuffs()
        fun gente(t: Long) = r.siguiente(listOf(compa(1, B, lejos = 3), compa(2, AGI, lejos = 30)), t)!!.id
        assertEquals(1L, gente(0))
        assertEquals(1L, gente(20_000))
        assertEquals(2L, gente(26_000), "25 s a su lado y no le entró")
        // Al 2 tampoco se le puede poner; mientras tanto el 1 sigue sin la suya y no se vuelve enseguida con él.
        assertEquals(2L, gente(95_000))
        assertTrue(r.siguiente(listOf(compa(1, B, lejos = 3), compa(2, lejos = 3)), 110_000)!!.faltan.isEmpty(), "a los 3 min se le vuelve a probar, no antes")
        val despues = r.siguiente(listOf(compa(1, B, lejos = 3), compa(2, lejos = 3)), 26_000 + RondaDeBuffs.NO_ENTRA_MS + 40_000)!!
        assertEquals(listOf(B), despues.faltan); assertEquals(1L, despues.id)
        // Sin SP no cuenta como que no se puede: se queda en la lista de pendientes.
        val sinSp = RondaDeBuffs()
        sinSp.siguiente(listOf(compa(1, B, lejos = 3), compa(2, lejos = 3)), 0, conSp = false)
        assertEquals(listOf(B), sinSp.siguiente(listOf(compa(1, B, lejos = 3), compa(2, lejos = 3)), 30_000, conSp = false)!!.faltan)
    }

    @Test fun `a quien no alcanza lo deja un rato y al que el juego no deja seguir tambien`() {
        val r = RondaDeBuffs()
        fun va(t: Long) = r.siguiente(listOf(compa(1, B, lejos = 90), compa(2, lejos = 30)), t)?.id
        assertEquals(1L, va(0)); assertEquals(1L, va(70_000)); assertEquals(2L, va(76_000))
        assertEquals(1L, va(76_000 + RondaDeBuffs.SALTAR_MS), "después lo vuelve a intentar")
        r.noPuede(1L, 140_000); assertEquals(2L, va(140_000))
        r.noPuede(2L, 141_000); assertNull(va(141_000), "con nadie a quien seguir, al líder")
    }

    @Test fun `sin nada que poner da la vuelta por todos y a los que no son tuyos los visita cada tanto`() {
        val r = RondaDeBuffs()
        val visto = LinkedHashSet<Long>()
        for (t in 0L..130_000L step 1_000) visto += r.siguiente(listOf(compa(1, lejos = 5), compa(2, lejos = 5), compa(3, lejos = 5)), t)!!.id
        assertEquals(setOf(1L, 2L, 3L), visto)
        // Del que no es tuyo no se sabe qué le falta: va una vez al principio y vuelve a los 4 minutos, lo que duran.
        val s = RondaDeBuffs(); val con = ArrayList<Pair<Long, Long>>()
        for (t in 0L..600_000L step 1_000) {
            val d = s.siguiente(listOf(compa(1, lejos = 5), RondaDeBuffs.Compa(9, "Ajeno", false, null, 5)), t)!!
            if (con.lastOrNull()?.first != d.id) con += d.id to t
        }
        assertEquals(9L, con.first().first); assertEquals(1L, con[1].first)
        val visitas = con.filter { it.first == 9L }.map { it.second }
        assertTrue(visitas.size >= 3, "$con")
        // Solo con uno, siempre con él.
        assertEquals(7L, RondaDeBuffs().let { u -> (0L..200_000L step 1_000).map { u.siguiente(listOf(compa(7, lejos = 5)), it)!!.id }.toSet() }.single())
    }

    /**
     * Un mapa de verdad, en pequeño: cuatro que cazan cada uno en su zona y se van moviendo, un Sacerdote que camina 6 celdas por segundo detrás del que le digan y
     * da Bendición y Aumentar AGI (240 s) a quien tenga a 14 celdas y le falten. Se mide cuánto rato pasa cada uno sin alguno de los dos.
     */
    private fun sinBuffs(ronda: Boolean, minutos: Int = 40): Map<Long, Double> {
        val r = RondaDeBuffs(); val azar = java.util.Random(7)
        val zonas = listOf(60 to 60, 220 to 60, 60 to 220, 220 to 220)
        val pos = zonas.map { intArrayOf(it.first, it.second) }; val hasta = List(4) { LongArray(2) }
        val yo = doubleArrayOf(60.0, 60.0); var lanza = 0L
        val sin = LongArray(4); var cambios = 0; var ultimo = -1L
        val total = minutos * 60
        for (s in 0 until total) {
            val t = s * 1000L
            for (i in 0..3) for (k in 0..1) pos[i][k] = (pos[i][k] + azar.nextInt(7) - 3).coerceIn((if (k == 0) zonas[i].first else zonas[i].second) - 30, (if (k == 0) zonas[i].first else zonas[i].second) + 30)
            fun lejos(i: Int) = maxOf(Math.abs(pos[i][0] - yo[0]), Math.abs(pos[i][1] - yo[1])).toInt()
            val gente = (0..3).map { i -> RondaDeBuffs.Compa(i + 1L, "P$i", i == 0, listOf(B, AGI).filterIndexed { k, _ -> hasta[i][k] <= t }, lejos(i)) }
            val con = if (ronda) r.siguiente(gente, t)!!.id.toInt() - 1 else 0
            if (con.toLong() != ultimo) { cambios++; ultimo = con.toLong() }
            if (lejos(con) > 3) for (k in 0..1) { val d = pos[con][k] - yo[k]; yo[k] += d.coerceIn(-6.0, 6.0) }
            // Un buff por segundo, al primero que le falte y tenga cerca.
            if (t >= lanza) (0..3).firstNotNullOfOrNull { i -> if (lejos(i) > 14) null else (0..1).firstOrNull { hasta[i][it] <= t }?.let { i to it } }?.let { (i, k) -> hasta[i][k] = t + 240_000; lanza = t + 1_000 }
            if (s >= 300) for (i in 0..3) if (hasta[i].any { it <= t }) sin[i]++
        }
        if (ronda) assertTrue(cambios in 20..minutos * 6, "cambia de a quién sigue $cambios veces en $minutos min")
        return (0..3).associate { it + 1L to sin[it].toDouble() / (total - 300) }
    }

    @Test fun `con cuatro repartidos por el mapa nadie se queda sin buffs - y siguiendo al lider solo los tiene el`() {
        val lider = sinBuffs(ronda = false); val ronda = sinBuffs(ronda = true)
        println("Sin alguno de sus buffs, siguiendo al líder: $lider · rondando: $ronda")
        assertTrue((2L..4L).all { lider.getValue(it) > 0.99 }, "$lider")
        assertTrue(ronda.values.all { it < 0.25 }, "$ronda")
    }

    // ——— La sesión ———

    private val red = RedFalsa(); private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
    private fun llega(vararg p: ByteArray) = sesion.alRecibir(red.ultima, p.fold(ByteArray(0)) { a, b -> a + b })
    private fun ordenes() = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_BOT_ACAO }.map { JSONObject(Lector(it, 4).resto()) }
    private fun pasos() = red.enviados.map { it.second }.filter { it.size == TiendaPaquetes.mover(1, 1).size && Lector(it).u16() == Lector(TiendaPaquetes.mover(1, 1)).u16() }
    private fun entra() {
        sesion.iniciar(Cuenta("cuenta_1", "secreta", ""), ConfigServidor(), 1_000_000L)
        sesion.alAbrir(red.ultima); llega(ServidorFalso.loginAceptado3(2000001L, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(2000001L).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001L, 0, "Mari", 80, 8, "pay_fild07")), ServidorFalso.estadoDelPin(0, 2000001L))
        llega(ServidorFalso.mapaAsignado(150001L, "pay_fild07", "127.0.0.1", 5121)); sesion.alAbrir(red.ultima); llega(ServidorFalso.entradaAceptada3())
        sesion.puestoDeApoyo = 0; sesion.configDeGrupo = ConfigDeGrupo(lider = "Belraric", misPersonajes = setOf("Mari", "Belraric", "Tadeo"), activo = true)
        llega(ServidorFalso.cambioDeMapa("pay_fild07.gat", 100, 100))
        fun m(nombre: String, n: Int, lider: Boolean, yo: Boolean, canal: Int = 1) = JSONObject().put("nome", nombre).put("contaId", 2000000L + n).put("personagemId", 150000L + n)
            .put("nivel", 80).put("hp", 9000).put("hpMaximo", 9000).put("online", true).put("vivo", true).put("mapa", "pay_fild07").put("canal", canal).put("ehLider", lider).put("souEu", yo)
        llega(ServidorFalso.json(GrupoPaquetes.ZC_RAGIDLE_GRUPO, JSONObject().put("eu", JSONObject()).put("grupo", JSONObject().put("nome", "Los Pibes").put("exp", 1).put("itens", 0)
            .put("membros", JSONArray(listOf(m("Mari", 1, false, true), m("Belraric", 2, true, false), m("Tadeo", 3, false, false), m("Otro", 4, false, false, 2))))).toString()))
    }
    private fun esta(cuenta: Long, x: Int, y: Int) = ServidorFalso.fijo(0x0107, Escritor(8).u32(cuenta).u16(x).u16(y).bytes())

    @Test fun `la sesion sabe a cuantas celdas esta cada uno del grupo`() {
        entra()
        assertEquals(1, sesion.estadoGrupo!!.miembros.count { it.yo })
        assertNull(sesion.aCuantasCeldas("Tadeo"), "el juego todavía no lo dijo")
        llega(esta(2000003L, 130, 90), esta(2000002L, 101, 100), esta(2000004L, 105, 100))
        assertEquals(30, sesion.aCuantasCeldas("Tadeo")); assertEquals(1, sesion.aCuantasCeldas("belraric"))
        assertNull(sesion.aCuantasCeldas("Otro"), "está en otro canal"); assertNull(sesion.aCuantasCeldas("Nadie"))
        llega(ServidorFalso.cambioDeMapa("pay_fild07.gat", 10, 10))
        assertNull(sesion.aCuantasCeldas("Tadeo"), "tras teletransportarse espera la nueva")
    }

    @Test fun `cambiar a quien sigue guarda su config sin llenar la bitacora`() {
        entra()
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"resposta","requestId":1,"ok":true,"revisao":4,"ligado":true,"capacidades":{"quemSeguir":true},
            "config":{"v":1,"cacar":false,"postura":{"tipo":"ranged-buff"}}}"""))
        val cfg = eventos.filterIsInstance<Evento.Bot>().last().estado.config!!
        fun lineas() = eventos.filterIsInstance<Evento.Linea>().map { it.texto }.filter { "onfig" in it }
        val antes = lineas()
        assertTrue(sesion.seguirA(cfg, 150003L))
        val o = ordenes().last()
        assertEquals("aplicar", o.getString("verbo")); assertEquals(4, o.getInt("baseRevision")); assertEquals(150003L, EditarConfig.aQuienSigueDe(o.getJSONObject("config")))
        assertFalse(sesion.seguirA(cfg, 150002L), "espera la respuesta del anterior")
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, JSONObject().put("v", 1).put("tipo", "resposta").put("requestId", o.getInt("requestId")).put("ok", true).put("revisao", 5)
            .put("config", o.getJSONObject("config")).toString()))
        assertEquals(antes, lineas()); assertFalse(sesion.configuracionPendiente)
        // Una config de verdad sí se anota, también después.
        sesion.guardarConfig(EditarConfig.modoDeAtaque(cfg, "apenas-basico"))
        assertEquals(antes + "Guardo la config del bot.", lineas())
    }
}
