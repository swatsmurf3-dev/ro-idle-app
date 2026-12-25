package roidle.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.caza.RedOkHttp
import roidle.nucleo.AjusteMedido
import roidle.nucleo.Atributos
import roidle.nucleo.CazaEnGrupo
import roidle.nucleo.Cuenta
import roidle.nucleo.EleccionDeMapa
import roidle.nucleo.EnMochila
import roidle.nucleo.EstadoDeGrupo
import roidle.nucleo.Evento
import roidle.nucleo.Luchador
import roidle.nucleo.MedidorDeCombate
import roidle.nucleo.MemoriaDeMapas
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.Paso
import roidle.nucleo.PlanDeFarmeo
import roidle.nucleo.Pociones
import roidle.nucleo.PlanificadorDeRuta
import roidle.nucleo.Red
import roidle.nucleo.Riesgo
import roidle.nucleo.Runa
import roidle.nucleo.Sesion
import roidle.nucleo.SkillDelBot
import roidle.nucleo.TablaDeTamanos

/**
 * v1.357 (Angel, con la v307: «Solo para que veas desde hace cuánto tiempo sigue farmeando el mismo equipo y cuánto tardó el otro grupo en cambiar de
 * mapa»), con GrinSluner y MordeSlime como estaban en su informe:
 * - la salida de «Farmear el equipo» se compara con la EXP de su mejor mapa, y no sale si no la devuelve;
 * - su mapa se elige con la flecha que la app le pondría en cada uno, no con la que lleva puesta, y se cambia a los 10 minutos si el otro le da mucho más;
 * - el informe de la salida cuenta solo a los de su grupo.
 */
class EsperaYGrupoV357Test {
    @get:Rule val tmp = TemporaryFolder()

    private class LadoDeMentira : LadoDeLaCaza {
        override fun enCurso(texto: String): Boolean = true
        override fun avisar(id: Int, titulo: String, texto: String) {}
        override fun despierto(si: Boolean) {}
        override fun termino() {}
        override fun alReloj(tranquilo: Boolean) {}
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
    }
    private val sinRed = object : Red {
        override fun abrir(url: String): Int = 1
        override fun enviar(conexion: Int, datos: ByteArray) {}
        override fun cerrar(conexion: Int) {}
    }
    private val min = 60_000L
    private val ahora get() = System.currentTimeMillis()
    private val d get() = Registro.datos

    @Before @After fun deCero() {
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.seguimiento = null; FarmeoDeEquipo.texto = ""; FarmeoDeEquipo.enElMapa = false
        Registro.mochila = emptyList(); Registro.nombrePersonaje = ""; Registro.paseObjetivo = null; Registro.grupo = null; Registro.skills = emptyList()
        Registro.atributos = null; Registro.clase = null; Registro.mapaActual = ""
        Registro.config = null; Registro.medidor = MedidorDeCombate(); (Registro.campoDe("parametros") as MutableMap<*, *>).clear()
        Acompanantes.lista.clear()
        with(Autopiloto) { modo = Autopiloto.Modo.AUTO; build = null; acciones = emptyList(); decisionMapa = null; estadoMapa = null; calculadoEn = 0L
            ultimoCambioDeMapa = 0L; cambioAMano = false; mapaFijado = null }
    }

    private fun Any.campo(n: String) = javaClass.getDeclaredField(n).apply { isAccessible = true }
    private fun Any.campoDe(n: String): Any? = campo(n).get(this)
    private fun Any.poner(n: String, v: Any?) = campo(n).set(this, v)
    private fun metodo(n: String) = Caza::class.java.declaredMethods.single { it.name == n }.apply { isAccessible = true }
    private fun nueva() = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira()).also { Preferencias.guardarFarmearEquipo(it, true) }
    private fun companero(a: Acompanante): Any =
        Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
            .newInstance(a, Sesion(sinRed, TablaDeTamanos.delRecurso()) {}, RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> }), Cuenta("u", "c", a.nombre))

    // ── GrinSluner (Cazador 94) y MordeSlime (Sacerdote 92), con lo que llevaban puesto ──

    private val VALI = 2517; private val MANTO_EDEN = 2571; private val FLECHA_SOMBRIA = 1767; private val FLECHA_SAGRADA = 1772
    private var n = 0
    private fun p(id: Int, donde: Int, refino: Int = 0, runas: List<Runa> = emptyList(), cantidad: Int = 1) =
        EnMochila(++n, id, 5, cantidad, donde.toLong(), refino, runas = runas)
    private val eden4 = d.objetos.first { it.nombre == "Uniforme del Edén IV" }.id
    private fun deGrin(flecha: Int, capa: Int) = listOf(p(2418, 64, 4, listOf(Runa(24, 3, 1))), p(5124, 256, 0, listOf(Runa(16, 1, 0), Runa(22, 3, 1))),
        p(2262, 1, 0, listOf(Runa(20, 3, 1), Runa(12, 8, 0))), p(2610, 8, 0, listOf(Runa(12, 31, 2), Runa(1, 169, 2))), p(2613, 128, 0, listOf(Runa(20, 3, 1))),
        p(18106, 34), p(eden4, 16), p(capa, 4), p(flecha, 32768, 0, emptyList(), 8000))
    private fun deMorde(capa: Int) = listOf(p(1658, 2), p(2114, 32, 8), p(eden4, 16), p(capa, 4), p(2418, 64, 2), p(5124, 256, 3), p(2618, 8), p(2613, 128))
    /** Disparo Doble y lo que siempre lleva: Ojo de Búho, Ojo de Buitre y Mejorar Concentración, que se pone el bot. */
    private val disparo = listOf(SkillDelBot(46, "AC_DOUBLE", "Disparo Doble", 10, true)) + listOf(43, 44, 45).map { SkillDelBot(it, "", "", 10, false) }
    private fun configDeGrin() = JSONObject("""{"suporte":{"lista":[{"skillId":45,"destino":"eu"}]},$POCIONES}""")
    private fun build(id: String) = d.builds.first { it.id == id }
    private val POCIONES = """"sobrevivencia":{"pocoesHp":{"itens":[504,503,505],"abaixoDe":50,"auto":false}}"""

    /** Lo que manda el servidor de cada uno: sus números con lo que lleva puesto. */
    private fun numeros(nivel: Int, suyos: Atributos, hp: Int, sp: Int, zeny: Long, mochila: List<EnMochila>, clase: String): Map<String, Long> {
        val l = Luchador.armar(nivel, suyos, hp, emptyMap(), mochila, d, clase, sumarEquipo = true, nivelClase = 50)
        val mas = listOf(l.atributos.str - suyos.str, l.atributos.agi - suyos.agi, l.atributos.vit - suyos.vit, l.atributos.int - suyos.int, l.atributos.dex - suyos.dex, l.atributos.luk - suyos.luk)
        return Atributos.NOMBRES.zip(mas).associate { (n, v) -> "$n extra" to v.toLong() } + mapOf("Nivel base" to nivel.toLong(), "Nivel de clase" to 50L,
            "HP máximo" to l.hpMax.toLong(), "SP máximo" to sp.toLong(), "Zeny" to zeny, "ATK" to (l.atkStatus + l.atkArma).toLong(), "ATK arma" to l.atkRefino.toLong(),
            "HIT" to l.hit.toLong(), "FLEE" to l.flee.toLong(), "ASPD" to l.amotionMs.toLong(), "DEF" to l.defEquipo.toLong(), "DEF VIT" to l.defVit.toLong())
    }
    /** Lo que la app ya midió de cada uno en el juego (su informe): cuánto pega su habilidad y cuánto recibe, contra lo calculado. */
    private fun medido(m: MedidorDeCombate, vararg factores: Pair<Int, Double>) =
        m.desdeTexto(JSONObject().apply { factores.forEach { (k, v) -> put(k.toString(), v) } }.put("_v", MedidorDeCombate.VERSION).toString())
    private val deCazador = Atributos(1, 73, 30, 14, 93, 36)
    private fun numerosDeGrin(m: List<EnMochila>) = numeros(94, deCazador, 7102, 581, 8_800_000, m, "Hunter")

    /** MordeSlime, que solo apoya: sus bendiciones van al grupo. */
    private fun morde(capa: Int = VALI) = Acompanante(2).apply {
        nombre = "MordeSlime"; claseId = 8; atributos = Atributos(85, 70, 30, 1, 25, 42); mochila = deMorde(capa); build = build("sacerdote-critico"); soloApoyo = true
        val da = mapOf(28 to 7, 33 to 2, 34 to 10, 29 to 10, 73 to 10, 74 to 5, 75 to 5, 66 to 5)
        skills = da.map { (id, nv) -> SkillDelBot(id, "", "", nv, false, "buff", alGrupo = true) }
        config = JSONObject("""{"suporte":{"lista":[${da.keys.joinToString(",") { """{"skillId":$it,"destino":"grupo"}""" }}]},$POCIONES}""")
        for ((k, v) in numeros(92, atributos!!, 6160, 1259, 11_000_000, mochila, "Priest")) aplicar(Evento.Parametro(k, v))
        medido(medidor, AjusteMedido.RECIBIDO to 0.65); paso = Paso.CAZANDO
    }
    /** GrinSluner como acompañante que juega por su cuenta y lleva su grupo. */
    private fun grin(flecha: Int, capa: Int = VALI) = Acompanante(1).apply {
        nombre = "GrinSluner"; claseId = 11; atributos = deCazador; mochila = deGrin(flecha, capa); build = build("cacador-dex"); skills = disparo
        config = configDeGrin()
        for ((k, v) in numerosDeGrin(mochila)) aplicar(Evento.Parametro(k, v))
        medido(medidor, 46 to 1.28, AjusteMedido.BASICO to 1.05, AjusteMedido.RECIBIDO to 0.5); paso = Paso.CAZANDO; independiente = true; lideraGrupo = true
    }
    /** GrinSluner como la principal, con MordeSlime en su grupo. */
    private fun grinLleva(flecha: Int, capa: Int, capaDeMorde: Int): Acompanante {
        Registro.nombrePersonaje = "GrinSluner"; Registro.clase = 11; Registro.atributos = deCazador; Registro.mochila = deGrin(flecha, capa)
        Registro.skills = disparo; Registro.config = configDeGrin(); Autopiloto.build = build("cacador-dex")
        for ((k, v) in numerosDeGrin(Registro.mochila)) Registro.aplicar(Evento.Parametro(k, v))
        medido(Registro.medidor, 46 to 1.28, AjusteMedido.BASICO to 1.05, AjusteMedido.RECIBIDO to 0.5)
        val m = morde(capaDeMorde); Acompanantes.lista += m
        Registro.grupo = EstadoDeGrupo(true, true, listOf(MiembroDeGrupo("GrinSluner", "abbey03", true, true, true, true, 1, 94),
            MiembroDeGrupo("MordeSlime", "abbey03", true, true, false, false, 2, 92)), 1, 1)
        return m
    }

    // ── La salida, contra su mejor mapa ──

    @Test fun `farmear el equipo compara lo que cuesta la salida con su mejor mapa`() {
        val caza = nueva()
        val m = grinLleva(FLECHA_SAGRADA, MANTO_EDEN, MANTO_EDEN)
        val yo = Registro.luchador()!!
        val (miembros, integrantes) = Autopiloto.grupoParaFarmear(yo)!!
        assertEquals(listOf("GrinSluner", "MordeSlime"), integrantes.map { it.nombre })
        assertEquals("cada uno, con su mochila y su zeny para la munición de cada mapa", listOf(Registro.mochila to 8_800_000L, m.mochila to 11_000_000L), miembros.map { it.mochila to it.zeny })
        // Sin compararla, la salida no dice lo que cuesta.
        val sin = PlanDeFarmeo.evaluar(integrantes, miembros, PlanDeFarmeo.Modo.GRUPO, true, 92, d, null, true).salida!!
        assertNull(sin.cuesta)
        metodo("farmearEquipo").invoke(caza, Sesion(sinRed, TablaDeTamanos.delRecurso()) {}, listOf(companero(m)), yo, 92)
        // Hasta la v1.359, lo que costaba más de lo que daba no se hacía («no compensa»). Desde la v1.360, con «Farmear el equipo» encendido sale igual
        // (Angel: «deberían dejar de hacerlo hasta conseguirlo»), a la misma, y lo que cuesta queda dicho en la salida.
        assertNotNull(FarmeoDeEquipo.texto, FarmeoDeEquipo.salida)
        val sale = FarmeoDeEquipo.salida!!
        assertEquals(sin.mapa, sale.mapa)
        assertNotNull(sale.cuesta)
        // Desde la v1.364 el Manto de Vali cuenta a +4 frente al del Edén, que no se refina: les mejora a los dos («lo que mejoran»).
        assertTrue(FarmeoDeEquipo.texto, Regex(" menos de EXP que en su mejor mapa; lo que mejoran? la devuelve en ≈ ").containsMatchIn(FarmeoDeEquipo.texto) &&
            "no compensa" !in FarmeoDeEquipo.texto)
    }

    private fun opcion(mapa: String, valor: Double) = EleccionDeMapa.Opcion(mapa, valor, MemoriaDeMapas.Creencia(1.0, 0.0, 2), 0, 0.0)

    @Test fun `su mejor mapa es el de la ultima eleccion que aguanta, o el de su nivel`() {
        grinLleva(FLECHA_SAGRADA, VALI, VALI)
        val g = Autopiloto.grupoParaFarmear(Registro.luchador()!!)!!.first
        fun r(m: String) = CazaEnGrupo.rendimiento(m, g, d, null, Preferencias.expRepartidaCache)!!
        val abiertos = (PlanificadorDeRuta.mapasPara(92, d, null) + PlanificadorDeRuta.mapasPara(94, d, null)).distinct()
            .filter { roidle.nucleo.AccesoDelGrupo.entran(it, 92, d, null) }.mapNotNull { CazaEnGrupo.rendimiento(it, g, d, null, Preferencias.expRepartidaCache) }
        val seguros = abiertos.filter { it.riesgo.orden <= Riesgo.POCIONES.orden }
        assertEquals("sin elección todavía", seguros.maxOf { it.expHora.values.sum() }, Autopiloto.expDelMejorMapa(g, 92, emptySet())!!, 1.0)
        // Con la última elección: el primero de sus opciones que ahora aguanta.
        val peligroso = abiertos.first { it.riesgo.orden > Riesgo.POCIONES.orden }.mapa
        val (otro, tercero) = seguros.sortedByDescending { it.expHora.values.sum() }.drop(1).map { it.mapa }
        Autopiloto.decisionMapa = EleccionDeMapa.Decision(otro, false, "", listOf(opcion(tercero, 1.0), opcion(otro, 2.0), opcion(peligroso, 3.0)))
        assertEquals("el que iba a ser, sin el que ahora no aguanta", r(otro).expHora.values.sum(), Autopiloto.expDelMejorMapa(g, 92, emptySet())!!, 1.0)
    }

    @Test fun `el informe de la salida cuenta solo a los de su grupo`() {
        Registro.nombrePersonaje = "Draus"
        val sand = Acompanante(1).apply { nombre = "SandSliner"; paso = Paso.CUENTA }
        Acompanantes.lista += listOf(sand, grin(FLECHA_SAGRADA), morde().apply { independiente = true; sigueA = 1 })
        assertEquals(listOf("Draus", "SandSliner"), Autopiloto.fotosDelGrupo().map { it.quien })
    }

    // ── El mapa, con la flecha de cada uno ──

    @Test fun `el mapa no depende de la flecha que lleva puesta`() {
        val caza = nueva()
        val clase = Class.forName("roidle.app.Caza\$ParaElMapaDelGrupo").declaredConstructors.first { it.parameterCount == 6 }.apply { isAccessible = true }
        /** Lo que elige el grupo que lleva GrinSluner, con lo que vale el zeny en su plan (nada: manda la EXP); [solo], él sin nadie. */
        fun elegir(flecha: Int, solo: Boolean): Any {
            val a = grin(flecha); val m = morde(); Acompanantes.lista.clear(); Acompanantes.lista += listOf(a, m)
            val c = companero(a)
            return if (solo) metodo("elegirMapaPropio").invoke(caza, c, a.luchador(d)!!, emptySet<Int>(), Pociones.de(listOf(504, 503, 505), d), a.habilidades(d), a.spMax(), true, null,
                emptySet<String>(), "schg_dun01", false, a.mochila, a.parametro("Zeny"))
            else metodo("elegirMapaDelGrupo").invoke(caza, c, clase.newInstance(Autopiloto.miembrosDe(a, listOf(m))!!, 92, true, listOf(null, null), 0.0, setOf(companero(m))),
                emptySet<Int>(), emptySet<String>(), "schg_dun01", false)
        }
        // El Lago del abismo (F3), como en el informe a la 1:24. Medido con la que llevaba puesta, con la Sagrada le salía el Campo de Juno (11), con un 36 % menos.
        val (sombria, sagrada) = listOf(FLECHA_SOMBRIA, FLECHA_SAGRADA).map { elegir(it, solo = false) }
        assertEquals("abyss_03", sombria.campoDe("mapa")); assertEquals("abyss_03", sagrada.campoDe("mapa"))
        assertEquals((sombria.campoDe("ranking") as List<*>).take(8), (sagrada.campoDe("ranking") as List<*>).take(8))
        assertEquals("donde está ya no lo aguanta: a los 10 minutos", 10 * min, sombria.campoDe("espera"))
        assertEquals("y él solo, igual", elegir(FLECHA_SOMBRIA, solo = true).campoDe("mapa"), elegir(FLECHA_SAGRADA, solo = true).campoDe("mapa"))
    }

    // ── Lo que espera en cada mapa ──

    @Test fun `el autopiloto cambia a los 10 minutos si el otro rinde mucho mas, y a la media hora si no`() {
        Autopiloto.calculadoEn = ahora
        val mucho = Autopiloto.Accion.Mapa("abbey03", false, "", espera = EleccionDeMapa.ENTRE_CAMBIOS_SI_MUCHO_MAS_MS)
        val poco = Autopiloto.Accion.Mapa("abbey03", false, "")
        fun yaVa(a: Autopiloto.Accion.Mapa, minutos: Int): Boolean {
            Autopiloto.acciones = listOf(a); Autopiloto.ultimoCambioDeMapa = ahora - minutos * min
            assertEquals(Autopiloto.faltaParaCambiar(a) < 0, Autopiloto.mapaPendiente())
            return Autopiloto.mapaPendiente()
        }
        assertEquals(listOf(false, true), listOf(9, 11).map { yaVa(mucho, it) })
        assertEquals(listOf(false, false, true), listOf(11, 29, 31).map { yaVa(poco, it) })
        fun texto(a: Autopiloto.Accion.Mapa): String { Autopiloto.acciones = listOf(a); Autopiloto.ultimoCambioDeMapa = ahora - 4 * min - 30_000; return Autopiloto.textoMapa() }
        assertEquals("Mapa: cambio solo a ${d.mapas["abbey03"]!!.nombre} en ~6 min (cambio de mapa como mucho cada 10 min: ahí rinde mucho más).", texto(mucho))
        assertEquals("Mapa: cambio solo a ${d.mapas["abbey03"]!!.nombre} en ~26 min (cambio de mapa como mucho cada 30 min).", texto(poco))
        // Donde lo mandaste tú se queda su media hora, rinda lo que rinda el otro.
        Autopiloto.marcarViajeManual()
        assertEquals(listOf(false, false, true), listOf(11, 29, 31).map { yaVa(mucho, it) })
        assertTrue(texto(mucho), texto(mucho).endsWith("en ~26 min (cambio de mapa como mucho cada 30 min)."))
        // Salvo que sea urgente (alguien no puede entrar, el mapa los mata).
        assertEquals(0L, Autopiloto.faltaParaCambiar(Autopiloto.Accion.Mapa("abbey03", false, "", urgente = true)))
    }

    @Test fun `quien elige su mapa, igual`() {
        val caza = nueva()
        val a = grin(FLECHA_SAGRADA); val c = companero(a)
        val elegido = Class.forName("roidle.app.Caza\$MapaElegido").declaredConstructors.first { it.parameterCount == 5 }.apply { isAccessible = true }
        /** Lo elegido le conviene por [espera] y lleva [minutos] en el de ahora: si se va ya. */
        fun seVa(espera: Long, minutos: Int): Boolean {
            c.poner("moverA", null); c.poner("cambiaDesde", 0L); a.mapaPropuesto = null; c.poner("cambioPropioEn", ahora - minutos * min)
            metodo("aplicarMapaPropio").invoke(caza, c, elegido.newInstance("abbey03", listOf("abbey03"), "≈ 3,2 M EXP/h", false, espera), false)
            return c.campoDe("moverA") == ("abbey03" to "≈ 3,2 M EXP/h")
        }
        assertTrue(seVa(10 * min, 11)); assertNull(a.mapaPropuesto)
        assertFalse(seVa(10 * min, 9)); assertEquals("abbey03", a.mapaPropuesto)
        assertTrue(a.mapaPropioTexto, a.mapaPropioTexto.endsWith("se cambia sola cuando lleve 10 min en este mapa."))
        assertEquals((c.campoDe("cambioPropioEn") as Long) + 10 * min, c.campoDe("cambiaDesde"))
        assertFalse(seVa(30 * min, 11)); assertTrue(a.mapaPropioTexto, a.mapaPropioTexto.endsWith("se cambia sola cuando lleve media hora en este mapa."))
        assertTrue(seVa(30 * min, 31))
        // Donde lo mandaste tú («Ir a cazar» en Mapas), media hora.
        val hilo = java.util.concurrent.Executors.newSingleThreadScheduledExecutor()
        val servicio = Caza::class.java.getDeclaredField("instancia").apply { isAccessible = true }
        try {
            @Suppress("UNCHECKED_CAST") (caza.campoDe("companeros") as MutableList<Any>).add(c)
            caza.poner("hilo", hilo); servicio.set(null, caza)
            assertTrue(Caza.viajeManualAcompanante(1, "schg_dun01")); hilo.submit {}.get()
        } finally { servicio.set(null, null); hilo.shutdownNow() }
        assertFalse(seVa(10 * min, 11)); assertTrue(seVa(10 * min, 31))
        // Al irse sola, el mapa nuevo ya es de la app.
        metodo("irAMapaPropio").invoke(caza, c, "abbey03", "≈ 3,2 M EXP/h")
        assertEquals(false, c.campoDe("cambioAMano"))
    }

    @Test fun `se va en cuanto se cumple lo que espera, no en la cuenta siguiente`() {
        val caza = nueva()
        val a = grin(FLECHA_SAGRADA).apply { lideraGrupo = false }; val c = companero(a)
        (c.campoDe("sesion") as Sesion).poner("mapa", "schg_dun01.gat")
        val hace2min = ahora - 2 * min
        fun recalcula(cambiaDesde: Long, propuesto: String?): Boolean {
            c.poner("mapaPropioEn", hace2min); c.poner("mapaPropioNivel", 94 * 100); c.poner("cambiaDesde", cambiaDesde); a.mapaPropuesto = propuesto
            metodo("cazarPorSuCuenta").invoke(caza, c)
            return c.campoDe("mapaPropioEn") != hace2min
        }
        assertFalse("todavía no", recalcula(ahora + min, "abbey03"))
        assertTrue("ya puede", recalcula(ahora - 1, "abbey03"))
        assertFalse("sin otro que le convenga, cada 10 minutos", recalcula(0L, null))
        Autopiloto.modo = Autopiloto.Modo.CONFIRMAR
        assertFalse("en «Me pregunta» la llevas tú", recalcula(ahora - 1, "abbey03"))
    }
}
