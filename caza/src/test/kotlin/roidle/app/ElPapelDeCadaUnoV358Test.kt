package roidle.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.caza.RedOkHttp
import roidle.nucleo.ApoyoAtrasado
import roidle.nucleo.Atributos
import roidle.nucleo.Cuenta
import roidle.nucleo.DecisorDeRoles
import roidle.nucleo.EnMochila
import roidle.nucleo.EstadoDeGrupo
import roidle.nucleo.Evento
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.PapelParaElEquipo
import roidle.nucleo.Paso
import roidle.nucleo.PesosDeRunas
import roidle.nucleo.PlanDeFarmeo
import roidle.nucleo.Red
import roidle.nucleo.Rol
import roidle.nucleo.Runa
import roidle.nucleo.Sesion
import roidle.nucleo.SkillDelBot
import roidle.nucleo.TablaDeTamanos
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService

/**
 * v1.358 (Angel, con la v309, con «Farmear el equipo» encendido: «a ninguna de su grupo le falta una pieza de su build»; «Pero grin es arquero, no
 * tanke»): las piezas de las que van en un grupo que lleva otra de tus cuentas se valoraban como si cada una cazara sola y recibiera los golpes. Y
 * lo elegido antes de medirlas, segundos después de conectar, se quedaba 15 minutos.
 */
class ElPapelDeCadaUnoV358Test {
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

    private fun Any.campo(n: String) = javaClass.getDeclaredField(n).apply { isAccessible = true }
    private fun Any.poner(n: String, v: Any?) = campo(n).set(this, v)
    private fun Any.leer(n: String): Any? = campo(n).get(this)
    private fun Any.llamar(n: String, vararg a: Any?) = javaClass.declaredMethods.single { it.name == n }.apply { isAccessible = true }.invoke(this, *a)

    private val DACTILERA = 2619
    private var indice = 0
    private fun p(id: Int, donde: Long, refino: Int = 0, vararg runas: Runa, cantidad: Int = 1) = EnMochila(++indice, id, 5, cantidad, donde, refino, runas = runas.toList())

    private fun cuenta(ranura: Int, n: String, clase: Int, build: String, nivel: Long, hp: Long, sp: Long, a: Atributos, m: List<EnMochila>, vararg s: SkillDelBot) =
        Acompanante(ranura).apply {
            nombre = n; paso = Paso.CAZANDO; botLigado = true; mapa = "alde_dun03"; claseId = clase; this.nivel = nivel; hpMax = hp; atributos = a
            mochila = m; skills = s.toList(); this.build = Registro.datos.builds.first { it.id == build }
            config = JSONObject().put("skills", JSONObject().put("geral", org.json.JSONArray(s.filter { it.sirveParaAtacar }.map { JSONObject().put("skillId", it.id).put("nivel", "aprendido") })))
            @Suppress("UNCHECKED_CAST") (leer("parametros") as MutableMap<String, Long>).putAll(mapOf("SP máximo" to sp, "Nivel de clase" to 50L, "Zeny" to 9_000_000L))
        }.also { Acompanantes.lista += it }

    /** Como en su informe: el Cazador, con su Arco del Edén III, el Anillo de diamantes con DEF +3 y Disparo Doble. */
    private fun grin(ranura: Int = 1) = cuenta(ranura, "GrinSluner", 11, "cacador-dex", 94, 7102, 682, Atributos(1, 73, 30, 14, 93, 36),
        listOf(p(18106, 34), p(15031, 16), p(2517, 4, 2, Runa(172, 6, 2)), p(2418, 64, 4, Runa(24, 3, 1)), p(5124, 256, 0, Runa(16, 1, 0), Runa(22, 3, 1)), p(2243, 512),
            p(2262, 1, 0, Runa(20, 3, 1), Runa(12, 8, 0)), p(2610, 8, 0, Runa(12, 31, 2), Runa(1, 169, 2)), p(2613, 128, 0, Runa(20, 3, 1)), p(1752, 32768, cantidad = 3000)),
        SkillDelBot(46, "AC_DOUBLE", "Disparo Doble", 10, true))
    /** Y el Sacerdote, que solo apoya. */
    private fun morde(ranura: Int = 2) = cuenta(ranura, "MordeSlime", 8, "sacerdote-critico", 92, 6160, 1259, Atributos(85, 70, 30, 1, 25, 42),
        listOf(p(1658, 2), p(2114, 32, 8, Runa(12, 20, 1)), p(15031, 16), p(2517, 4, 3, Runa(10, 2, 0)), p(2418, 64, 2, Runa(16, 2, 1), Runa(20, 3, 1)),
            p(5124, 256, 3, Runa(2, 7, 0)), p(2243, 512), p(5113, 1, 0, Runa(12, 16, 1)), p(2618, 8, 0, Runa(170, 1, 0), Runa(20, 2, 0)),
            p(2613, 128, 0, Runa(172, 1, 0), Runa(18, 2, 0), Runa(170, 4, 1))),
        SkillDelBot(28, "AL_HEAL", "Curar", 7, false, suporte = "cura", alGrupo = true)).apply { soloApoyo = true }
    /** El grupo 2, que lleva GrinSluner y sigue MordeSlime. */
    private fun suGrupo() = grin().apply { independiente = true; lideraGrupo = true; numeroDeGrupo = 2 } to morde().apply { independiente = true; sigueA = 1; numeroDeGrupo = 2 }

    /** La vuelta del autopiloto que mide lo que valen las piezas (la primera, al minuto de conectar; después, cada 3). */
    private fun medir(vuelve: Boolean = false) = Autopiloto.llamar("calcularAcompanantes", vuelve)
    private fun papel(n: String) = Autopiloto.comoSeValoran(listOf(n)).values.singleOrNull()?.papel
    private val DETRAS = PapelParaElEquipo(recibeGolpes = false, atacantes = 1)

    @Suppress("UNCHECKED_CAST") private val medidas = Autopiloto.leer("medidas") as MutableMap<String, Autopiloto.Medida>
    private val fueraDeLaBuild = Autopiloto.fueraDeLaBuild; private val progresion = Autopiloto.progresionEquipo

    @Before fun soloLaBuild() { deCero(); Autopiloto.fueraDeLaBuild = false; Autopiloto.progresionEquipo = true }
    @After fun comoVenia() { deCero(); Autopiloto.fueraDeLaBuild = fueraDeLaBuild; Autopiloto.progresionEquipo = progresion }
    private fun deCero() {
        PesosDeRunas.olvidar(); roidle.nucleo.ConjuntosMedidos.olvidar(); medidas.clear(); Autopiloto.roles = emptyMap(); Autopiloto.planesEquipo = emptyMap()
        Registro.grupo = null; Registro.paso = Paso.DETENIDO; Registro.nombrePersonaje = ""; Registro.mochila = emptyList(); Registro.paseObjetivo = null
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.seguimiento = null; FarmeoDeEquipo.texto = ""; FarmeoDeEquipo.enElMapa = false
        Acompanantes.lista.clear()
    }

    @Test fun `en el grupo que lleva el Cazador, no recibe los golpes, y le falta la Dactilera`() {
        val (g, m) = suGrupo()
        medir()
        assertEquals(DETRAS, papel("GrinSluner")); assertEquals(DETRAS, papel("MordeSlime"))
        assertEquals(0.25, PesosDeRunas.de("cacador-dex")!!["def"]!!, 0.0)
        assertEquals(0.25, PesosDeRunas.de("sacerdote-critico")!!["def"]!!, 0.0)
        val faltan = Autopiloto.grupoParaFarmearDe(g, listOf(m))!!.second.associate { i -> i.nombre to PlanDeFarmeo.piezas(i, Registro.datos).map { it.itemId } }
        assertEquals(listOf(DACTILERA), faltan["GrinSluner"])
    }

    @Test fun `quien de verdad caza sola si los recibe`() {
        val g = grin().apply { independiente = true }
        medir()
        assertEquals(PapelParaElEquipo.SOLO, papel("GrinSluner"))
        assertEquals(1.0, PesosDeRunas.de("cacador-dex")!!["def"]!!, 0.0)
        // Llevando un grupo sin nadie conectado, también; y con la que la sigue cazando aparte por su nivel.
        g.lideraGrupo = true; medir()
        assertEquals(PapelParaElEquipo.SOLO, papel("GrinSluner"))
        val m = morde().apply { independiente = true; sigueA = 1; aparte = ApoyoAtrasado.Aparte.entries.first() }
        medir()
        assertEquals(PapelParaElEquipo.SOLO, papel("GrinSluner")); assertEquals(PapelParaElEquipo.SOLO, papel("MordeSlime"))
        // Al volver con ella, cada una con su papel. Reconectándose, también.
        m.aparte = null; medir()
        assertEquals(DETRAS, papel("GrinSluner")); assertEquals(DETRAS, papel("MordeSlime"))
        m.paso = Paso.ESPERANDO; medir()
        assertEquals(DETRAS, papel("GrinSluner"))
    }

    @Test fun `en la ciudad no se mide, y no cuenta como otra medida`() {
        val (g, m) = suGrupo()
        medir()
        // Se queda sin nadie estando en la ciudad: siguen los pesos de antes, y con qué se midieron.
        m.paso = Paso.DETENIDO; g.mapa = "prontera"; medir()
        assertEquals(0.25, PesosDeRunas.de("cacador-dex")!!["def"]!!, 0.0)
        assertEquals(DETRAS, papel("GrinSluner"))
        // De vuelta en su mapa se mide, ya como quien caza solo.
        g.mapa = "alde_dun03"; medir()
        assertEquals(1.0, PesosDeRunas.de("cacador-dex")!!["def"]!!, 0.0)
        assertEquals(PapelParaElEquipo.SOLO, papel("GrinSluner"))
    }

    private fun miembro(n: String, yo: Boolean = false, online: Boolean = true) = MiembroDeGrupo(n, "alde_dun03", online, true, n == "Draus", yo)
    private fun grupoDe(yo: String, vararg otros: MiembroDeGrupo) = EstadoDeGrupo(true, false, listOf(miembro(yo, yo = true)) + otros, null, null)

    @Test fun `sin la principal en la app, cuentan los de su grupo que estan conectados`() {
        val g = grin()
        // La principal a mano en el navegador: va con ella.
        g.grupo = grupoDe("GrinSluner", miembro("Draus")); medir()
        assertEquals(PapelParaElEquipo(false, 2), papel("GrinSluner"))
        // La que juegas a mano y lleva otro de tus grupos, igual.
        g.liderAMano = "Draus"; g.independiente = true; medir()
        assertEquals(PapelParaElEquipo(false, 2), papel("GrinSluner"))
        g.liderAMano = null; g.independiente = false
        // La principal desconectada y nadie más: caza sola. Con el Sacerdote, los dos juntos.
        g.grupo = grupoDe("GrinSluner", miembro("Draus", online = false)); medir()
        assertEquals(PapelParaElEquipo.SOLO, papel("GrinSluner"))
        morde().grupo = grupoDe("MordeSlime", miembro("Draus", online = false), miembro("GrinSluner"))
        g.grupo = grupoDe("GrinSluner", miembro("Draus", online = false), miembro("MordeSlime")); medir()
        assertEquals(DETRAS, papel("GrinSluner")); assertEquals(DETRAS, papel("MordeSlime"))
    }

    @Test fun `mientras la principal se reconecta, los suyos siguen con su papel`() {
        val g = grin(); g.grupo = grupoDe("GrinSluner", miembro("Draus", online = false))
        Registro.grupo = EstadoDeGrupo(true, true, listOf(miembro("Draus", yo = true), miembro("GrinSluner")), null, null)
        Autopiloto.roles = mapOf("Draus" to DecisorDeRoles.Asignacion(Rol.TANQUE, ""), "GrinSluner" to DecisorDeRoles.Asignacion(Rol.DISTANCIA, ""))
        medir(vuelve = true)
        assertEquals(PapelParaElEquipo(false, 2), papel("GrinSluner"))
        // Farmeando su zona («cada uno en su zona») le pegan a él.
        FarmeoDeEquipo.salida = PlanDeFarmeo.Salida("alde_dun03", PlanDeFarmeo.Modo.SOLO, emptyList(), setOf("GrinSluner"), emptyMap(), emptyList(), 100.0, roidle.nucleo.Riesgo.SEGURO, 1735)
        FarmeoDeEquipo.enElMapa = true; medir(vuelve = true)
        assertEquals(PapelParaElEquipo.SOLO, papel("GrinSluner"))
        // Con la principal detenida, solo.
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false; medir()
        assertEquals(PapelParaElEquipo.SOLO, papel("GrinSluner"))
    }

    private fun companero(a: Acompanante): Any = Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
        .newInstance(a, Sesion(sinRed, TablaDeTamanos.delRecurso()) {}, RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> }), Cuenta("u", "c", a.nombre))

    @Test fun `al medirse lo que valen sus piezas se elige otra vez, una sola`() {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira()).also { Preferencias.guardarFarmearEquipo(it, true) }
        val hilo: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()
        try {
            caza.poner("hilo", hilo)
            val (g, m) = suGrupo()
            val c = companero(g); val otra = companero(m)
            @Suppress("UNCHECKED_CAST") (caza.leer("companeros") as MutableList<Any>).addAll(listOf(c, otra))
            c.poner("firmaDeSuObjetivo", "2")
            /** Una vuelta de la caza; si eligió otra vez, espera a que termine. True si eligió. */
            fun vuelta(): Boolean {
                val antes = c.leer("objetivoEn")
                Thread.sleep(2)
                caza.llamar("revisarSuObjetivo", c, System.currentTimeMillis())
                val hasta = System.currentTimeMillis() + 60_000
                while (c.leer("calculandoObjetivo") == true && System.currentTimeMillis() < hasta) Thread.sleep(10)
                return c.leer("objetivoEn") != antes
            }
            // Segundos después de conectar, sin medir: no dice que no falta nada.
            assertTrue(vuelta())
            // (O cuál le sale ya con los pesos de siempre y por qué no va: desde la v1.364 la build del Sacerdote pone delante lo de los mini jefes.)
            assertTrue(g.objetivoMotivo, g.objetivoMotivo == "Equipo: " + PlanDeFarmeo.TODAVIA_MIDO.replaceFirstChar { it.lowercase() } ||
                g.objetivoMotivo.startsWith("Equipo: Por farmear: "))
            assertFalse(g.objetivoMotivo, "le falta una pieza" in g.objetivoMotivo)
            assertFalse("sin medir no insiste", vuelta())
            // Al minuto, medidas: se elige otra vez, y ya dice lo que le falta a cada una.
            medir()
            assertTrue("se midieron: se elige otra vez", vuelta())
            val dice = (c.leer("objetivo") as roidle.nucleo.CazaPorSuCuenta.Objetivo?)?.texto ?: g.objetivoMotivo
            assertTrue(dice, "GrinSluner: Dactilera" in dice || "Dactilera para GrinSluner" in dice)
            assertFalse(dice, "le falta una pieza" in dice)
            // Con lo mismo medido, espera sus 15 minutos.
            medir()
            assertFalse(vuelta()); assertFalse(vuelta())
            // Si a su Sacerdote no le abre el mapa y caza aparte, los golpes son para él: se mide así y se elige otra vez.
            m.aparte = ApoyoAtrasado.Aparte.MAPA_CERRADO; medir()
            assertTrue("cambió su papel", vuelta())
            assertFalse(vuelta())
        } finally { hilo.shutdownNow() }
    }

    @Test fun `el grupo del autopiloto tambien, con la primera medida, y no al cambiar de papel`() {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira()).also { Preferencias.guardarFarmearEquipo(it, true) }
        val s = Sesion(sinRed, TablaDeTamanos.delRecurso()) {}
        Registro.nombrePersonaje = "Draus"
        val build = Registro.datos.builds.first { it.id == "cacador-dex" }
        val yo = grin().luchador(Registro.datos)!!.also { Acompanantes.lista.clear() }
        fun elige(): Boolean {
            val antes = caza.leer("farmeoEvaluadoEn"); Thread.sleep(2)
            caza.llamar("farmearEquipo", s, emptyList<Any>(), yo, 79)
            return caza.leer("farmeoEvaluadoEn") != antes
        }
        assertTrue("la primera vez", elige())
        assertFalse(elige())
        medidas["draus"] = Autopiloto.Medida(build.id, PapelParaElEquipo(false, 2))
        assertTrue("se midió: se elige otra vez", elige())
        assertFalse(elige())
        // En «cada uno en su zona» cada uno caza solo mientras dura la salida: no es otra medida (el grupo iría y volvería).
        medidas["draus"] = Autopiloto.Medida(build.id, PapelParaElEquipo.SOLO)
        assertFalse(elige())
        // Otra build, sí.
        medidas["draus"] = Autopiloto.Medida("sacerdote-critico", PapelParaElEquipo.SOLO)
        assertTrue("cambió de build", elige())
    }
}
