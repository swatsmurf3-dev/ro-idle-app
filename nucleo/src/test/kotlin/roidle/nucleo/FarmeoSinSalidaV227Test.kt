package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.227 (Angel: «active la opción de que casen solos o por separado. Pero todos siguen en el mismo mapa»): el resumen decía «Por farmear:
 * SarenixX: Anillo Espiritual · Stravline: Guantes. Pero ningún mapa donde caen deja al grupo a salvo… o da al menos una pieza cada 5 h».
 * El Anillo Espiritual solo lo sueltan el Ifrit y el Obispo Decadente (MVP: el bot no los ataca), y no decía cuánto faltaba para los
 * Guantes (solo la Momia, 3 de cada 10.000). Ahora lo de MVP no se farmea y, sin salida, dice pieza por pieza lo más que caería y dónde.
 * El grupo, como el de Angel: KnightSkuner (líder, nivel 94), SarenixX (Sacerdote, 92) y Redingo (el tanque, 94). A nivel 70 (el de
 * VistaPreviaEInformeV226Test) las Pirámides les son «arriesgado» y no hay dónde.
 */
class FarmeoSinSalidaV227Test {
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

    /** Las builds de prueba: [guantes] quién busca los Guantes (2604); el Sacerdote, el Anillo Espiritual (2677, solo de MVP). */
    private fun integrantes(guantes: String) = listOf(
        PlanDeFarmeo.Integrante("KnightSkuner", knight, "Knight",
            if (guantes == "KnightSkuner") build("knight", "Knight", RanuraDeBuild.ACCESORIO to 2604) else build("knight", "Knight"),
            eqKnight, lider = true, habilidades = habKnight, spMax = spKnight, pocion = pocion, farmarPorConta = true),
        PlanDeFarmeo.Integrante("SarenixX", sac, "Priest", build("sacerdote", "Priest", RanuraDeBuild.ACCESORIO to 2677), eqSac,
            apoyo = true, pocion = pocion, farmarPorConta = true),
        PlanDeFarmeo.Integrante("Redingo", cruzado, "Crusader",
            if (guantes == "Redingo") build("cruzado", "Crusader", RanuraDeBuild.ACCESORIO to 2604) else build("cruzado", "Crusader"),
            eqCruzado, tanque = true, habilidades = habCruzado, spMax = spCruzado, pocion = pocion, farmarPorConta = true),
    )
    private fun grupo(l: List<PlanDeFarmeo.Integrante>) = l.map { i ->
        CazaEnGrupo.Miembro(i.nombre, i.yo, tanque = i.tanque, ataca = !i.apoyo, habilidades = i.habilidades, spMax = i.spMax)
    }

    @Test fun `lo que solo sueltan los MVP no se farmea`() {
        // El Anillo espiritual: el Ifrit (Volcán de Thor F3) y el Fallen Bishop Hibram (Abadía Maldita 2), los dos jefes.
        val anillo = d.quienesLoSueltan(2677)
        assertEquals(listOf("Ifrit", "Fallen Bishop Hibram"), anillo.map { it.nombre })
        assertTrue(anillo.all { it.jefe })
        assertFalse(d.caeDeComunes(2677))
        // Los Guantes: solo la Momia (Pirámides de Morocc F3 y F4).
        assertEquals(listOf(1041), d.quienesLoSueltan(2604).map { it.id })
        assertTrue(d.caeDeComunes(2604))
        // La lista del Sacerdote ya no lo trae; los Guantes del Knight sí.
        assertTrue(EquipoDeBuild.paraFarmear(build("s", "Priest", RanuraDeBuild.ACCESORIO to 2677), 92, "Priest", eqSac, d, apoyo = true).none { it.itemId == 2677 })
        assertTrue(EquipoDeBuild.paraFarmear(build("k", "Knight", RanuraDeBuild.ACCESORIO to 2604), 94, "Knight", eqKnight, d).any { it.itemId == 2604 })
        assertTrue(PlanDeFarmeo.piezas(integrantes("KnightSkuner")[1], d).isEmpty())
    }

    @Test fun `la guia dice que solo cae de MVP`() {
        val r = assertNotNull(EquipoDeBuild.revisar(build("s", "Priest", RanuraDeBuild.ACCESORIO to 2677), 92, "Priest", eqSac, d))
        val l = r.lineas.first { it.objeto == 2677 }
        println(l.texto)
        assertEquals(EquipoDeBuild.Estado.OTRA_FUENTE, l.estado)
        assertTrue("Anillo espiritual: solo cae de MVP (Ifrit, Fallen Bishop Hibram): no se farmea (objetivo)." in l.texto, l.texto)
        // Antes: «cae en Volcán de Thor (F3)…», como si se farmeara.
        assertFalse("cae en" in l.texto, l.texto)
        // Los Guantes (el Guante) siguen diciendo dónde caen.
        val g = assertNotNull(EquipoDeBuild.revisar(build("k", "Knight", RanuraDeBuild.ACCESORIO to 2604), 94, "Knight", eqKnight, d))
        val lg = g.lineas.first { it.objeto == 2604 }
        println(lg.texto)
        assertEquals(EquipoDeBuild.Estado.CAE, lg.estado)
        assertTrue(lg.texto.startsWith("Guante: cae en Interior de la pirámide (F3)"), lg.texto)
    }

    @Test fun `sin salida dice lo mas que caeria cada pieza y donde`(): Unit = sinDirigirLaRecogida {
        // Con el reparto de antes de la v1.371 (la bolsa común entre todos): con la recogida dirigida a quien busca le cae varias veces más.
        // En grupo: los Guantes del líder en bolsa común (un tercio para él), cazando solo a las Momias.
        val l = integrantes("KnightSkuner")
        val e = PlanDeFarmeo.evaluar(l, grupo(l), PlanDeFarmeo.Modo.GRUPO, botinComun = true, nivelMin = 92, datos = d, catalogo = null, expRepartida = true)
        assertNull(e.salida)
        val guantes = e.opciones.flatMap { s -> s.aportes.filter { it.pieza.itemId == 2604 }.map { s to it.porHora } }
        println(guantes.map { (s, ph) -> s.mapa to PlanDeFarmeo.cada(ph) })
        val (mapa, ph) = guantes.maxByOrNull { it.second }!!
        assertTrue(ph > 0 && ph < PlanDeFarmeo.MINIMO_PIEZAS_HORA)
        val t = PlanDeFarmeo.porQueNo(e, l, d)
        println(t)
        assertEquals("Por farmear: KnightSkuner: Guante (lo más, una cada ${PlanDeFarmeo.cada(ph)}: ${d.mapas[mapa.mapa]!!.nombre}, en grupo). " +
            PlanDeFarmeo.PARA_SALIR, t)
        // Ni el Anillo espiritual del Sacerdote.
        assertFalse("Anillo" in t, t)
    }

    @Test fun `en su zona dice cada cuanto le caeria a quien farmea solo`() {
        // Redingo (no es el líder ni el Sacerdote) busca los Guantes. En las Pirámides F3 farmea su zona (v1.228: solo a las Momias, las que
        // los sueltan; antes, todo el mapa); en la F4 el grupo que sigue al líder no aguanta el mapa entero y van juntos, solo a las Momias.
        // Lo más, el mejor de los dos.
        val l = integrantes("Redingo")
        val e = PlanDeFarmeo.evaluar(l, grupo(l), PlanDeFarmeo.Modo.SOLO, botinComun = true, nivelMin = 92, datos = d, catalogo = null, expRepartida = true)
        // Hasta la v1.359 no salía (menos de una cada 5 h); desde la v1.360 basta una al día. Lo que diría sin salida se sigue armando igual.
        assertTrue(e.opciones.all { it.piezasHora < 0.2 } && e.salida != null)
        val zona = e.opciones.single { it.modo == PlanDeFarmeo.Modo.SOLO }
        assertEquals("moc_pryd03", zona.mapa)
        assertEquals(setOf("Redingo"), zona.farmean)
        fun deRedingo(s: PlanDeFarmeo.Salida) = s.aportes.filter { it.pieza.quien == "Redingo" && it.pieza.itemId == 2604 }.sumOf { it.porHora }
        assertTrue(deRedingo(zona) > 0)
        val mejor = e.opciones.maxByOrNull { deRedingo(it) }!!
        val fin = ". " + PlanDeFarmeo.PARA_SALIR
        val t = PlanDeFarmeo.porQueNo(e, l, d)
        println(t)
        assertEquals("Por farmear: Redingo: Guante (lo más, una cada ${PlanDeFarmeo.cada(deRedingo(mejor))}: ${d.mapas[mejor.mapa]!!.nombre}, " +
            (if (mejor === zona) "en su zona" else "en grupo") + ")" + fin, t)
        // Si la de su zona fuera la mejor: «en su zona».
        assertEquals("Por farmear: Redingo: Guante (lo más, una cada ${PlanDeFarmeo.cada(deRedingo(zona))}: Interior de la pirámide (F3), en su zona)" + fin,
            PlanDeFarmeo.porQueNo(e.copy(opciones = listOf(zona)), l, d))
    }

    @Test fun `sin mapa abierto o seguro lo dice`() {
        // A nivel 30 las Pirámides (F3 abre en el 37) no le abren al grupo: no hay dónde. Desde la v1.248 dice cuál y en qué nivel abre (antes,
        // «donde cae, el grupo no aguanta o no le abre a todos»).
        val l = integrantes("KnightSkuner")
        val e = PlanDeFarmeo.evaluar(l, grupo(l), PlanDeFarmeo.Modo.GRUPO, botinComun = true, nivelMin = 30, datos = d, catalogo = null, expRepartida = true)
        assertNull(e.salida)
        assertTrue(e.opciones.isEmpty())
        assertEquals("Por farmear: KnightSkuner: Guante (en Interior de la pirámide (F3): abre en el nivel 37; en Interior de la pirámide (F4): abre " +
            "en el nivel 47). " + PlanDeFarmeo.PARA_SALIR, PlanDeFarmeo.porQueNo(e, l, d))
    }

    @Test fun `sin nada que farmear sigue diciendo que nadie tiene piezas`() {
        // Solo el Anillo Espiritual (de MVP): nadie tiene nada que farmear.
        val l = integrantes("nadie")
        val e = PlanDeFarmeo.evaluar(l, grupo(l), PlanDeFarmeo.Modo.SOLO, botinComun = true, nivelMin = 92, datos = d, catalogo = null, expRepartida = true)
        assertNull(e.salida)
        assertEquals(PlanDeFarmeo.sinSalida(l, d), PlanDeFarmeo.porQueNo(e, l, d))
        assertTrue(PlanDeFarmeo.porQueNo(e, l, d).startsWith("Nadie tiene piezas de la build por farmear"))
    }

    @Test fun `con los bonos de botin se abre la salida que no llegaba`(): Unit = sinDirigirLaRecogida {
        // Con el reparto de antes de la v1.371 (la bolsa común entre todos): con la recogida dirigida a quien busca le cae varias veces más.
        // v1.352: una pieza que sin bonos cae menos de una vez cada 5 h y con el VIP, la Bendición y el Evento de Botín (×4,4), más.
        val bonos = BonosDeBotin(2.2, 2.0, "VIP +20 % y Bendición de la Fortuna +100 %")
        fun ver(l: List<PlanDeFarmeo.Integrante>) =
            PlanDeFarmeo.evaluar(l, grupo(l), PlanDeFarmeo.Modo.GRUPO, botinComun = true, nivelMin = 92, datos = d, catalogo = null, expRepartida = true)
        fun buscando(ranura: RanuraDeBuild, id: Int) =
            integrantes("nadie").map { if (it.lider) it.copy(build = build("knight", "Knight", ranura to id)) else it }
        val piezas = listOf(RanuraDeBuild.CALZADO to 2401..2420, RanuraDeBuild.CAPA to 2501..2520, RanuraDeBuild.ACCESORIO to 2601..2640)
            .flatMap { (r, ids) -> ids.map { r to it } }
        val (sin, antes) = piezas.asSequence().map { (r, id) -> buscando(r, id).let { it to ver(it) } }
            .first { (_, e) -> e.salida == null && (e.opciones.maxOfOrNull { it.piezasHora } ?: 0.0) * 4.4 > PlanDeFarmeo.MINIMO_PIEZAS_HORA * 1.05 }
        val ahora = ver(sin.map { if (it.apoyo) it else it.copy(botin = bonos) })
        println(PlanDeFarmeo.porQueNo(antes, sin, d))
        val s = assertNotNull(ahora.salida)
        println(s.texto(d))
        assertEquals(antes.opciones.first { it.mapa == s.mapa }.piezasHora * 4.4, s.piezasHora, 1e-9)
        assertTrue(s.texto(d).endsWith("contando KnightSkuner y Redingo: VIP +20 % y Bendición de la Fortuna +100 %; Evento de Botín +100 %"), s.texto(d))
        // Sin salida, también dice con qué bonos lo calculó.
        val poco = sin.map { if (it.apoyo) it else it.copy(botin = BonosDeBotin(1.2, 1.0, "VIP +20 %")) }
        val t = PlanDeFarmeo.porQueNo(ver(poco), poco, d)
        assertTrue(" · contando KnightSkuner y Redingo: VIP +20 %. Para salir" in t, t)
    }
}
