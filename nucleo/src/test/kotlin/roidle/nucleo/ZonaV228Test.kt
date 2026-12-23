package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.228 (Angel: «Haz los tres arreglos»): «Cada uno en su zona» como en el juego (NOVEDADES_WIKI §14, la cuenta del 14-dic).
 * 1. La EXP: los que farmean siguen en el mapa y el canal del líder, así que con la EXP repartida lo de todos va a un fondo y cada uno se
 *    lleva la misma parte, con el bono de todos (guía «Jogar em grupo», «Rateio igual»). La vista previa quedaba de 11 a 24 % abajo.
 * 2. La Asa de Mosca automática del líder se lleva también a los que farmean: la app la lee y avisa (no la cambia).
 * 3. El que farmea caza solo a los monstruos de sus piezas, nunca a un jefe: en las Pirámides (F3), los Guantes de Redingo le caen mucho
 *    más seguido que cazando todo el mapa.
 * El grupo, el de FarmeoSinSalidaV227Test (como el de Angel): KnightSkuner (líder, 94), SarenixX (Sacerdote, 92) y Redingo (el tanque,
 * 94), que busca los Guantes (2604).
 */
class ZonaV228Test {
    private val d = DatosDelJuego.delRecurso()
    private val pocion = Pociones.de(listOf(504, 503, 505), d)

    private fun pieza(i: Int, id: Int, donde: Long) = EnMochila(i, id, if (donde == 2L) 4 else 5, 1, donde, 4, emptyList())
    private fun build(id: String, clase: String, vararg piezas: Pair<RanuraDeBuild, Int>) = Build(id, id, listOf(clase), "", emptyList(), emptyList(),
        equipoCompleto = listOf(EquipoDeFase("prueba", 60, 99, piezas.map { (r, item) -> PiezaDeBuild(r, item, emptyList(), "") }, emptyList())))

    private val eqKnight = listOf(pieza(1, 1463, 0x02L), pieza(2, 2316, 0x10L), pieza(3, 2505, 0x04L))
    private val eqCruzado = listOf(pieza(1, 1119, 0x02L), pieza(2, 2105, 0x20L), pieza(3, 2316, 0x10L), pieza(4, 2505, 0x04L))
    private val eqSac = listOf(pieza(1, 1601, 0x02L))
    private val knight = Luchador.armar(94, Atributos(99, 30, 70, 1, 50, 1), HpDeClase.estimar("Knight", 94, 70).toInt(), emptyMap(), eqKnight, d, "Knight")
    private val cruzado = Luchador.armar(94, Atributos(80, 10, 90, 20, 45, 1), HpDeClase.estimar("Crusader", 94, 90).toInt(), emptyMap(), eqCruzado, d, "Crusader")
    private val sac = Luchador.armar(92, Atributos(1, 1, 40, 99, 70, 1), HpDeClase.estimar("Priest", 92, 40).toInt(), mapOf("MATK mín" to 400L, "MATK máx" to 400L), eqSac, d, "Priest")
    private val habKnight = listOf(56 to 10, 57 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val habCruzado = listOf(253 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val spKnight = SpDeClase.estimar("Knight", 94, 1).toInt()
    private val spCruzado = SpDeClase.estimar("Crusader", 94, 20).toInt()

    private fun integrantes(sacerdote: Luchador = sac) = listOf(
        PlanDeFarmeo.Integrante("KnightSkuner", knight, "Knight", build("knight", "Knight"), eqKnight, lider = true, habilidades = habKnight,
            spMax = spKnight, pocion = pocion, farmarPorConta = true),
        PlanDeFarmeo.Integrante("SarenixX", sacerdote, "Priest", build("sacerdote", "Priest"), eqSac, apoyo = true, pocion = pocion, farmarPorConta = true),
        PlanDeFarmeo.Integrante("Redingo", cruzado, "Crusader", build("cruzado", "Crusader", RanuraDeBuild.ACCESORIO to 2604), eqCruzado,
            tanque = true, habilidades = habCruzado, spMax = spCruzado, pocion = pocion, farmarPorConta = true),
    )
    private fun grupo(l: List<PlanDeFarmeo.Integrante>) = l.map { i ->
        CazaEnGrupo.Miembro(i.nombre, i.yo, tanque = i.tanque, ataca = !i.apoyo, habilidades = i.habilidades, spMax = i.spMax)
    }
    private fun zona(l: List<PlanDeFarmeo.Integrante> = integrantes(), expRepartida: Boolean = true) = assertNotNull(
        PlanDeFarmeo.enSuZona("moc_pryd03", l, l.associate { it.nombre to PlanDeFarmeo.piezas(it, d) }, grupo(l), d, null, expRepartida, 1.0))

    private fun suyo(z: PlanDeFarmeo.Salida) = MotorDeCaza.rendimiento("moc_pryd03", cruzado, d, null, z.ignorarDe.getValue("Redingo").toSet(), pocion,
        1.0, null, habCruzado, spCruzado)!!

    @Test fun `en su zona caza solo a los monstruos de sus piezas y nunca a un jefe`() {
        val z = zona()
        assertEquals(setOf("Redingo"), z.farmean)
        val enMapa = PlanDeFarmeo.monstruos("moc_pryd03", d, null)
        val objetivos = z.objetivosDe.getValue("Redingo")
        val ignora = z.ignorarDe.getValue("Redingo")
        assertTrue(objetivos.isNotEmpty())
        for (m in objetivos) { assertTrue(PlanDeFarmeo.chance(m, 2604, d) > 0, "$m"); assertNotEquals(true, d.monstruos[m]?.jefe, "$m") }
        // Lo demás del mapa, ignorado (los jefes también).
        assertEquals(enMapa, (objetivos + ignora).toSet())
        assertTrue(objetivos.none { it in ignora })
        assertTrue(enMapa.filter { d.monstruos[it]?.jefe == true }.all { it in ignora })
        assertTrue(enMapa.filter { PlanDeFarmeo.chance(it, 2604, d) <= 0 }.all { it in ignora })
        // El líder sigue con lo suyo de siempre (aquí, nada).
        assertEquals(emptyList(), z.ignorar)
        // El texto dice qué caza cada uno que farmea.
        val nombres = objetivos.mapNotNull { d.monstruos[it]?.nombre }.distinct()
        println(z.texto(d))
        assertTrue("cada uno en su zona: Redingo (solo ${nombres.joinToString(", ")})" in z.texto(d), z.texto(d))
        // Para su bot (sin importar mayúsculas ni espacios); al líder, en grupo o sin salida, null (lo de siempre).
        assertEquals(ignora, PlanDeFarmeo.ignorarDe(" redingo ", z))
        assertNull(PlanDeFarmeo.ignorarDe("KnightSkuner", z))
        assertNull(PlanDeFarmeo.ignorarDe("Redingo", z.copy(modo = PlanDeFarmeo.Modo.GRUPO)))
        assertNull(PlanDeFarmeo.ignorarDe("Redingo", null))
    }

    @Test fun `cazando solo esos le caen mucho mas seguido que cazando todo el mapa`() {
        val z = zona()
        val ignora = z.ignorarDe.getValue("Redingo").toSet()
        val soloSuyos = MotorDeCaza.rendimiento("moc_pryd03", cruzado, d, null, ignora, pocion, 1.0, 2604, habCruzado, spCruzado)!!.objetoHora
        val todo = MotorDeCaza.rendimiento("moc_pryd03", cruzado, d, null, emptySet(), pocion, 1.0, 2604, habCruzado, spCruzado)!!.objetoHora
        println("Guantes de Redingo en las Pirámides (F3): solo los que los sueltan, una cada ${PlanDeFarmeo.cada(soloSuyos)}; " +
            "todo el mapa (hasta la v1.227), una cada ${PlanDeFarmeo.cada(todo)}")
        assertTrue(soloSuyos > todo * 1.5, "$soloSuyos contra $todo")
        // La salida cuenta lo de cazar solo esos.
        assertEquals(soloSuyos, z.aportes.filter { it.pieza.quien == "Redingo" && it.pieza.itemId == 2604 }.sumOf { it.porHora }, 1e-9)
    }

    @Test fun `la EXP es la del juego, un fondo y la misma parte para cada uno`() {
        val z = zona()
        val l = integrantes()
        val solo = suyo(z)
        val conElLider = CazaEnGrupo.rendimiento("moc_pryd03", grupo(l).filter { it.nombre != "Redingo" }, d, null, true, 1.0, emptySet())!!
        assertTrue(conElLider.repartida)
        // El fondo: lo que mata Redingo y lo del grupo del líder sin su bono de 2 (+26 %); cada uno, un tercio con el bono de 3 (+40 %).
        val (dos, tres) = (1 + CazaEnGrupo.bonoDe(2) / 100.0) to (1 + CazaEnGrupo.bonoDe(3) / 100.0)
        assertEquals(1.26 to 1.40, dos to tres)
        val fondo = solo.expHora + conElLider.expHora.values.sum() / dos
        assertEquals(setOf("KnightSkuner", "SarenixX", "Redingo"), z.expHora.keys)
        for ((n, e) in z.expHora) assertEquals(fondo / 3 * tres, e, 1e-6, n)
        assertEquals(fondo * tres, z.expHoraGrupo, 1e-6)
        // Hasta la v1.227: a Redingo le quedaba lo suyo entero y lo del líder se dividía entre los suyos. Quedaba abajo.
        val antes = solo.expHora + conElLider.expHora.values.sum()
        println("EXP del grupo por hora: ${PlanDeFarmeo.compacto(z.expHoraGrupo)} (antes se contaba ${PlanDeFarmeo.compacto(antes)})")
        assertTrue(z.expHoraGrupo > antes)
    }

    @Test fun `sin EXP repartida o con mas de 15 niveles entre todos, a cada uno le queda lo suyo`() {
        // La regla de los 15 niveles es de todo el grupo: con el Sacerdote a nivel 70 (24 menos que el líder), nadie divide.
        val sac70 = Luchador.armar(70, Atributos(1, 1, 30, 90, 60, 1), HpDeClase.estimar("Priest", 70, 30).toInt(),
            mapOf("MATK mín" to 300L, "MATK máx" to 300L), eqSac, d, "Priest")
        for ((l, repartida) in listOf(integrantes(sac70) to true, integrantes() to false)) {
            val z = zona(l, repartida)
            val conElLider = CazaEnGrupo.rendimiento("moc_pryd03", grupo(l).filter { it.nombre != "Redingo" }, d, null, repartida, 1.0, emptySet())!!
            assertFalse(conElLider.repartida)
            assertEquals(suyo(z).expHora, z.expHora.getValue("Redingo"), 1e-6)
            assertEquals(conElLider.expHora.getValue("KnightSkuner"), z.expHora.getValue("KnightSkuner"), 1e-6)
            // El Sacerdote no pega: sin reparto, no gana.
            assertEquals(0.0, z.expHora.getValue("SarenixX"), 1e-9)
        }
    }

    @Test fun `la Asa automatica se lee como en el menu del juego`() {
        fun asa(json: String) = EditarConfig.asaAutomatica(JSONObject(json))
        assertFalse(asa("{}").encendida)
        // Con «ligada» apagada no vale ningún gatillo (`asaEfetiva` del cliente).
        assertFalse(asa("""{"consumiveis":{"asa":{"ligada":false,"semAlvoPorSegundos":10,"aoVerMvp":true}}}""").encendida)
        // Encendida sin los campos: lo de fábrica, 10 s sin monstruos.
        assertEquals(EditarConfig.AsaAutomatica(10, 0, 0, false), asa("""{"consumiveis":{"asa":{"ligada":true}}}"""))
        val todo = asa("""{"consumiveis":{"asa":{"ligada":true,"semAlvoPorSegundos":5,"cercadoPor":3,"hpAbaixoDe":30,"reserva":2,"aoVerMvp":true}}}""")
        assertTrue(todo.encendida)
        assertEquals("sin monstruos 5 s, rodeado por 3, vida bajo 30 %, al ver un MVP", todo.texto())
        // Solo la de escape.
        val escape = asa("""{"consumiveis":{"asa":{"ligada":true,"semAlvoPorSegundos":0,"hpAbaixoDe":25}}}""")
        assertTrue(escape.encendida)
        assertEquals("vida bajo 25 %", escape.texto())
        assertFalse(asa("""{"consumiveis":{"asa":{"ligada":true,"semAlvoPorSegundos":0}}}""").encendida)
    }

    @Test fun `el VIP de la Asa y Copiar cacada do lider se leen del bot`() {
        // `consumiveis` viene en el mensaje del bot, aparte de la config: {buffs, asa: {quantidade, vip, infinita}}.
        assertEquals(true, assertNotNull(EstadoBot.leer("""{"v":1,"tipo":"estado","consumiveis":{"buffs":[],"asa":{"quantidade":12,"vip":true,"infinita":false}}}""")).asaVip)
        assertEquals(false, assertNotNull(EstadoBot.leer("""{"v":1,"tipo":"estado","consumiveis":{"asa":{"quantidade":0,"vip":false}}}""")).asaVip)
        assertNull(assertNotNull(EstadoBot.leer("""{"v":1,"tipo":"estado","consumiveis":{"buffs":[]}}""")).asaVip)
        assertNull(assertNotNull(EstadoBot.leer("""{"v":1,"tipo":"status","ligado":true}""")).asaVip)
        assertTrue(EditarConfig.copiaLaCazaDelLider(JSONObject("""{"copiarCacaDoLider":true}""")))
        assertFalse(EditarConfig.copiaLaCazaDelLider(JSONObject("""{"copiarCacaDoLider":false}""")))
        assertFalse(EditarConfig.copiaLaCazaDelLider(JSONObject("{}")))
    }

    @Test fun `avisa si la Asa automatica del lider se llevaria a los que farmean`() {
        val z = zona()
        val asa = EditarConfig.AsaAutomatica(10, 0, 0, false)
        val t = assertNotNull(PlanDeFarmeo.avisoAsa(z, "KnightSkuner", asa, true))
        println(t)
        // El Ala de mosca, como en el juego en español (v1.330: «la Asa de Mosca», como en portugués).
        assertTrue(t.startsWith("Ojo: el Bot de KnightSkuner tiene encendida el Ala de mosca automática (sin monstruos 10 s), y en el juego " +
            "el Ala de mosca del líder se lleva a todos los del grupo que están en su mapa, también a los que farmean su zona (Redingo): la de " +
            "«sin monstruos» espera hasta 30 s si están peleando y después se los lleva igual, a media pelea."), t)
        assertTrue(t.endsWith("apágala en el Bot de KnightSkuner mientras dura la salida (la app no la toca)."), t)
        // Sin saber si la cuenta es VIP, lo dice.
        assertTrue("(sin monstruos 10 s), si su cuenta tiene VIP (sin VIP el bot no la usa), y en el juego" in PlanDeFarmeo.avisoAsa(z, "KnightSkuner", asa, null)!!)
        // Solo la de escape: sale enseguida, sin la espera.
        val escape = assertNotNull(PlanDeFarmeo.avisoAsa(z, "KnightSkuner", EditarConfig.AsaAutomatica(0, 0, 30, true), true))
        assertTrue("(vida bajo 30 %, al ver un MVP)" in escape, escape)
        assertFalse("espera" in escape, escape)
        // Sin aviso: sin VIP, apagada, en grupo o sin salida.
        assertNull(PlanDeFarmeo.avisoAsa(z, "KnightSkuner", asa, false))
        assertNull(PlanDeFarmeo.avisoAsa(z, "KnightSkuner", EditarConfig.AsaAutomatica(), true))
        assertNull(PlanDeFarmeo.avisoAsa(z.copy(modo = PlanDeFarmeo.Modo.GRUPO), "KnightSkuner", asa, true))
        assertNull(PlanDeFarmeo.avisoAsa(null, "KnightSkuner", asa, true))
    }

    @Test fun `avisa si el que farmea copia la caza del lider`() {
        val z = zona()
        val t = assertNotNull(PlanDeFarmeo.avisoCopiar(z, listOf("redingo ")))
        println(t)
        assertTrue(t.startsWith("Ojo: Redingo tiene encendida «Copiar la caza del líder»: con el líder en el mapa, su Bot ataca los monstruos que " +
            "marcó el líder y no su lista"), t)
        assertTrue(t.endsWith("Para que cace solo esos, apágala en su Bot (pestaña Caza) mientras dura la salida (la app no la toca)."), t)
        // El Sacerdote sigue al líder: que copie no cambia nada. En grupo, tampoco.
        assertNull(PlanDeFarmeo.avisoCopiar(z, listOf("SarenixX")))
        assertNull(PlanDeFarmeo.avisoCopiar(z.copy(modo = PlanDeFarmeo.Modo.GRUPO), listOf("Redingo")))
        assertNull(PlanDeFarmeo.avisoCopiar(z, emptyList()))
    }

    @Test fun `la vista previa lleva los avisos al final`() {
        val z = zona()
        val avisos = listOfNotNull(PlanDeFarmeo.avisoAsa(z, "KnightSkuner", EditarConfig.AsaAutomatica(10, 0, 0, false), true),
            PlanDeFarmeo.avisoCopiar(z, listOf("Redingo")))
        assertEquals(2, avisos.size)
        val sin = PlanDeFarmeo.vistaPrevia(z, "", null, 60, d)
        val con = PlanDeFarmeo.vistaPrevia(z, "", null, 60, d, avisos)
        println(con)
        assertEquals(sin + " " + avisos.joinToString(" "), con)
        assertTrue(sin.endsWith("."), sin)
        assertTrue("cada uno en su zona: Redingo (solo " in con, con)
    }
}
