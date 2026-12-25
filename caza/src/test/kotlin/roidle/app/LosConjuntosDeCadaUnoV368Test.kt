package roidle.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import roidle.nucleo.ApoyoAtrasado
import roidle.nucleo.Atributos
import roidle.nucleo.ConjuntosMedidos
import roidle.nucleo.EnMochila
import roidle.nucleo.EstadoBot
import roidle.nucleo.EstadoDeGrupo
import roidle.nucleo.Evento
import roidle.nucleo.Luchador
import roidle.nucleo.MedidorDeCombate
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.Paso
import roidle.nucleo.PesosDeRunas
import roidle.nucleo.PlanDeFarmeo
import roidle.nucleo.Riesgo
import roidle.nucleo.SkillDelBot

/**
 * v1.368 (Angel: «Si mide los conjuntos»): el autopiloto le dice al Director con quiénes caza cada uno, y con ellos se miden con el motor de caza
 * los conjuntos enteros de su build ([ConjuntosMedidos]). Con GrinSluner y MordeSlime como en su informe.
 */
class LosConjuntosDeCadaUnoV368Test {
    private val d get() = Registro.datos
    private fun Any.campo(n: String) = javaClass.getDeclaredField(n).apply { isAccessible = true }
    private fun Any.campoDe(n: String): Any? = campo(n).get(this)
    private fun Any.llamar(n: String, vararg a: Any?) = javaClass.declaredMethods.single { it.name == n }.apply { isAccessible = true }.invoke(this, *a)

    private var n = 0
    private fun p(id: Int, donde: Int, refino: Int = 0, cantidad: Int = 1) = EnMochila(++n, id, 5, cantidad, donde.toLong(), refino)
    /** Arco del Edén III, Uniforme del Edén IV, Manto de Vali +5, Botas de Vidar +5, Diadema de Fricca, Gafas de friki, sus accesorios y sus flechas. */
    private fun deGrin() = listOf(p(18106, 34), p(15031, 16), p(2517, 4, 5), p(2418, 64, 5), p(5124, 256), p(2243, 512), p(2262, 1), p(2610, 8), p(2613, 128),
        p(1767, 32768, cantidad = 5000))
    private fun deMorde() = listOf(p(1658, 2), p(2114, 32, 8), p(15031, 16), p(2517, 4, 5), p(2418, 64, 4), p(5124, 256, 4), p(2243, 512), p(5113, 1), p(2618, 8), p(2613, 128))
    /** Disparo Doble y lo que siempre lleva: Ojo de Búho, Ojo de Buitre y Mejorar Concentración, que se pone el bot. */
    private val disparo = listOf(SkillDelBot(46, "AC_DOUBLE", "Disparo Doble", 10, true)) + listOf(43, 44, 45).map { SkillDelBot(it, "", "", 10, false) }
    private val POCIONES = """"sobrevivencia":{"pocoesHp":{"itens":[504,503,505],"abaixoDe":50,"auto":false}}"""
    private fun configDeGrin() = JSONObject("""{"suporte":{"lista":[{"skillId":45,"destino":"eu"}]},"skills":{"geral":[{"skillId":46,"nivel":"aprendido"}]},$POCIONES}""")
    private fun build(id: String) = d.builds.first { it.id == id }
    private val encendido = EstadoBot.leer("""{"tipo":"resposta","ok":true,"ligado":true}""")!!

    /** Lo que manda el servidor de cada uno: sus números con lo que lleva puesto. */
    private fun numeros(nivel: Int, suyos: Atributos, hp: Int, sp: Int, zeny: Long, mochila: List<EnMochila>, clase: String): Map<String, Long> {
        val l = Luchador.armar(nivel, suyos, hp, emptyMap(), mochila, d, clase, sumarEquipo = true, nivelClase = 50)
        val mas = listOf(l.atributos.str - suyos.str, l.atributos.agi - suyos.agi, l.atributos.vit - suyos.vit, l.atributos.int - suyos.int, l.atributos.dex - suyos.dex, l.atributos.luk - suyos.luk)
        return Atributos.NOMBRES.zip(mas).associate { (n, v) -> "$n extra" to v.toLong() } + mapOf("Nivel base" to nivel.toLong(), "Nivel de clase" to 50L,
            "HP máximo" to l.hpMax.toLong(), "SP máximo" to sp.toLong(), "Zeny" to zeny, "ATK" to (l.atkStatus + l.atkArma).toLong(), "ATK arma" to l.atkRefino.toLong(),
            "HIT" to l.hit.toLong(), "FLEE" to l.flee.toLong(), "ASPD" to l.amotionMs.toLong(), "DEF" to l.defEquipo.toLong(), "DEF VIT" to l.defVit.toLong())
    }
    private val deCazador = Atributos(1, 73, 30, 14, 93, 36)

    /** MordeSlime, que solo apoya: sus bendiciones van al grupo. */
    private fun morde() = Acompanante(2).apply {
        nombre = "MordeSlime"; claseId = 8; atributos = Atributos(85, 70, 30, 1, 25, 42); mochila = deMorde(); build = build("sacerdote-critico"); soloApoyo = true
        val da = mapOf(28 to 7, 33 to 2, 34 to 10, 29 to 10, 73 to 10, 74 to 5, 75 to 5, 66 to 5)
        skills = da.map { (id, nv) -> SkillDelBot(id, "", "", nv, false, "buff", alGrupo = true) }
        config = JSONObject("""{"suporte":{"lista":[${da.keys.joinToString(",") { """{"skillId":$it,"destino":"grupo"}""" }}]},$POCIONES}""")
        for ((k, v) in numeros(92, atributos!!, 6190, 1259, 11_138_460, mochila, "Priest")) aplicar(Evento.Parametro(k, v))
        paso = Paso.CAZANDO; botLigado = true; mapa = "abyss_03"
    }
    /** GrinSluner como acompañante que juega por su cuenta y lleva su grupo. */
    private fun grin() = Acompanante(1).apply {
        nombre = "GrinSluner"; claseId = 11; atributos = deCazador; mochila = deGrin(); build = build("cacador-dex"); skills = disparo
        config = configDeGrin()
        for ((k, v) in numeros(94, deCazador, 7102, 682, 9_579_484, mochila, "Hunter")) aplicar(Evento.Parametro(k, v))
        paso = Paso.CAZANDO; botLigado = true; mapa = "abyss_03"; independiente = true; lideraGrupo = true; numeroDeGrupo = 2
    }
    /** GrinSluner como la principal, con MordeSlime en su grupo. */
    private fun grinLleva(): Acompanante {
        Registro.nombrePersonaje = "GrinSluner"; Registro.clase = 11; Registro.atributos = deCazador; Registro.mochila = deGrin()
        Registro.skills = disparo; Registro.config = configDeGrin(); Autopiloto.build = build("cacador-dex")
        for ((k, v) in numeros(94, deCazador, 7102, 682, 9_579_484, Registro.mochila, "Hunter")) Registro.aplicar(Evento.Parametro(k, v))
        Registro.bot = encendido; Registro.paso = Paso.CAZANDO; Registro.mapaActual = "abyss_03"
        val m = morde(); Acompanantes.lista += m
        Registro.grupo = EstadoDeGrupo(true, true, listOf(MiembroDeGrupo("GrinSluner", "abyss_03", true, true, true, true, 1, 94),
            MiembroDeGrupo("MordeSlime", "abyss_03", true, true, false, false, 2, 92)), 1, 1)
        return m
    }

    private val fuera = Autopiloto.fueraDeLaBuild; private val progresion = Autopiloto.progresionEquipo
    @Before fun soloLaBuild() { deCero(); Autopiloto.fueraDeLaBuild = false; Autopiloto.progresionEquipo = true }
    @After fun comoVenia() { deCero(); Autopiloto.fueraDeLaBuild = fuera; Autopiloto.progresionEquipo = progresion }
    private fun deCero() {
        PesosDeRunas.olvidar(); ConjuntosMedidos.olvidar(); Autopiloto.roles = emptyMap(); Autopiloto.planesEquipo = emptyMap()
        (Autopiloto.campoDe("medidas") as MutableMap<*, *>).clear()
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.seguimiento = null; FarmeoDeEquipo.texto = ""; FarmeoDeEquipo.enElMapa = false
        Registro.mochila = emptyList(); Registro.nombrePersonaje = ""; Registro.paseObjetivo = null; Registro.grupo = null; Registro.skills = emptyList()
        Registro.atributos = null; Registro.clase = null; Registro.mapaActual = ""; Registro.bot = null; Registro.paso = Paso.DETENIDO
        Registro.config = null; Registro.medidor = MedidorDeCombate(); (Registro.campoDe("parametros") as MutableMap<*, *>).clear()
        Acompanantes.lista.clear()
        with(Autopiloto) { modo = Autopiloto.Modo.AUTO; build = null; acciones = emptyList(); decisionMapa = null; estadoMapa = null; calculadoEn = 0L
            ultimoCambioDeMapa = 0L; cambioAMano = false; mapaFijado = null }
    }

    private fun delCazador() = ConjuntosMedidos.de("cacador-dex", "Hunter", 94)?.ultima(DE_FRICCO)
    private fun nota(nombre: String) = Autopiloto.planesEquipo[nombre]?.notas?.singleOrNull { it.startsWith("Conjunto ") }

    @Test fun `la que lleva su grupo se mide con los suyos y sale a buscar su conjunto`() {
        val g = grin(); val m = morde().apply { independiente = true; sigueA = 1; numeroDeGrupo = 2 }
        Acompanantes.lista += listOf(g, m)
        assertNull("todavía no se revisó a nadie", ConjuntosMedidos.de("cacador-dex", "Hunter", 94))
        medir()
        val medida = delCazador()!!
        assertTrue("con su Sacerdote", medida.grupo)
        assertTrue("${medida.refinado}", medida.refinado >= ConjuntosMedidos.PARA_BUSCAR && medida.buscado)
        val dice = nota("GrinSluner")!!
        assertTrue(dice, dice.startsWith("Conjunto Bendición de Odín + Calzado de Fricco + Bufanda de halcón, medido con el motor de caza en ${medida.mapas} mapas con su " +
            "grupo: entero y refinado +") && dice.endsWith(" %; lo que llevas +0 %. Lo busca."))
        // La salida de «Farmear el equipo» de su grupo ya las trae (hasta la v1.366, ninguna de las tres).
        val busca = Autopiloto.grupoParaFarmearDe(g, listOf(m))!!.second.associate { i -> i.nombre to PlanDeFarmeo.piezas(i, d) }
        for (id in DE_FRICCO) {
            val pieza = busca.getValue("GrinSluner").single { it.itemId == id }
            assertTrue(pieza.razon, pieza.razon.startsWith("es del conjunto Bendición de Odín + Calzado de Fricco + Bufanda de halcón") &&
                "sube lo que rinde la caza del grupo un" in pieza.razon && "medido con el motor de caza" in pieza.razon)
        }
        // El Sacerdote, que solo apoya, no se mide: revisado y sin nada (sigue con lo que vale cada bono).
        assertNull(ConjuntosMedidos.de("sacerdote-critico", "Priest", 92)!!.ultima(DE_FRICCO))
        assertNull(nota("MordeSlime"))
        // Si su Sacerdote caza aparte un rato (un mapa que no le abre, la tienda), vale lo medido con él: no deja de buscarlo.
        m.aparte = ApoyoAtrasado.Aparte.MAPA_CERRADO; medir()
        assertTrue(delCazador()!!.let { it.grupo && it.buscado })
        val solo = PlanDeFarmeo.piezas(PlanDeFarmeo.Integrante(g.nombre, g.luchador(d)!!, "Hunter", g.build, g.mochila), d).map { it.itemId }
        assertTrue(solo.toString(), solo.containsAll(DE_FRICCO))
    }

    @Test fun `la que caza sola se mide sola`() {
        Acompanantes.lista += grin().apply { lideraGrupo = false; numeroDeGrupo = 0 }
        medir()
        assertFalse(delCazador()!!.grupo)
        assertTrue(nota("GrinSluner"), "con su grupo" !in nota("GrinSluner")!!)
    }

    @Test fun `la principal se mide con su grupo, y farmeando su zona por su cuenta no se mide de nuevo`() {
        grinLleva()
        Autopiloto.llamar("calcularYa")
        assertEquals("", Autopiloto.ultimoError)
        val medida = delCazador()!!
        assertTrue(medida.grupo && medida.buscado)
        assertNotNull(nota("GrinSluner"))
        // En «cada uno en su zona» caza solo mientras dura la salida: no se mide así (dejaría de buscar lo que salió a buscar); vale lo medido con su grupo.
        FarmeoDeEquipo.salida = PlanDeFarmeo.Salida("abyss_03", PlanDeFarmeo.Modo.SOLO, emptyList(), setOf("GrinSluner"), emptyMap(), emptyList(), 100.0, Riesgo.SEGURO, 2353)
        FarmeoDeEquipo.enElMapa = true
        Autopiloto.llamar("calcularYa")
        assertNull("esta vuelta no se midió", nota("GrinSluner"))
        assertEquals(medida, delCazador())
    }

    @Test fun `los que van con la principal se miden con el grupo de ella`() {
        // MordeSlime como la principal, con GrinSluner en su grupo.
        val da = mapOf(28 to 7, 33 to 2, 34 to 10, 29 to 10, 73 to 10, 74 to 5, 75 to 5, 66 to 5)
        Registro.nombrePersonaje = "MordeSlime"; Registro.clase = 8; Registro.atributos = Atributos(85, 70, 30, 1, 25, 42); Registro.mochila = deMorde()
        Registro.skills = da.map { (id, nv) -> SkillDelBot(id, "", "", nv, false, "buff", alGrupo = true) }
        Registro.config = JSONObject("""{"suporte":{"lista":[${da.keys.joinToString(",") { """{"skillId":$it,"destino":"grupo"}""" }}]},$POCIONES}""")
        Autopiloto.build = build("sacerdote-critico")
        for ((k, v) in numeros(92, Registro.atributos!!, 6190, 1259, 11_138_460, Registro.mochila, "Priest")) Registro.aplicar(Evento.Parametro(k, v))
        Registro.bot = encendido; Registro.paso = Paso.CAZANDO; Registro.mapaActual = "abyss_03"
        Acompanantes.lista += grin().apply { independiente = false; lideraGrupo = false; numeroDeGrupo = 0 }
        Registro.grupo = EstadoDeGrupo(true, true, listOf(MiembroDeGrupo("MordeSlime", "abyss_03", true, true, true, true, 1, 92),
            MiembroDeGrupo("GrinSluner", "abyss_03", true, true, false, false, 2, 94)), 1, 1)
        Autopiloto.llamar("calcularYa")
        assertEquals("", Autopiloto.ultimoError)
        assertTrue(Autopiloto.planesEquipo.keys.toString(), "GrinSluner" in Autopiloto.planesEquipo)
        val medida = delCazador()!!
        assertTrue("con la principal, que le da sus bendiciones: ${medida.refinado}", medida.grupo && medida.refinado >= ConjuntosMedidos.PARA_BUSCAR)
        assertTrue(nota("GrinSluner"), "con su grupo" in nota("GrinSluner")!!)
    }

    private fun medir() = Autopiloto.llamar("calcularAcompanantes", false)

    private companion object {
        val DE_FRICCO = listOf(2353, 2417, 2516)
    }
}
