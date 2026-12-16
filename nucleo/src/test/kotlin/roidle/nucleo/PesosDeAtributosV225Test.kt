package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * v1.225: las piezas y las cartas valen lo que mide el motor para cada uno, como las runas (v1.223). Antes un punto de cualquier atributo
 * valía 1, como uno de DEF, para todos: el Cazador de DEX se quedaba con los dos Rosarios (SOR +2 y DEF mágica +5) en lugar del Cinturón
 * [1] con la Carta Zerom (DEX +3) que pone su build, y el Sacerdote de apoyo, con el Rosario en lugar del Cinturón [1] con la Carta Espora
 * (VIT +2).
 */
class PesosDeAtributosV225Test {
    private val d = DatosDelJuego.delRecurso()
    private val pocion = Pociones.de(listOf(504, 503, 505), d)
    private fun build(id: String) = d.builds.first { it.id == id }
    private var i = 100
    private fun puesta(id: Int, donde: Long, refino: Int = 0, cartas: List<Int> = emptyList()) = EnMochila(i++, id, 5, 1, donde, refino, cartas)
    private fun suelta(id: Int) = EnMochila(i++, id, if (d.objeto(id)?.tipo == "Carta") 6 else 5, 1, 0L, 0)
    private fun accesorios(b: String, nivel: Int, clase: String, mochila: List<EnMochila>, perfil: PerfilDeRunas? = null) =
        assertNotNull(EquipoDeBuild.revisar(build(b), nivel, clase, mochila, d, 1_000_000, 250_000, perfil = perfil)).lineas
            .filter { it.ranura == RanuraDeBuild.ACCESORIO }

    private val ROSARIO = 2608; private val CINTURON_1 = 2627; private val ZEROM = 4064; private val ESPORA = 4022
    private val GOIBNE = 2354; private val TRAJE_1 = 2336; private val PECOPECO = 4031
    private val BROCHE = 2605; private val BROCHE_1 = 2607; private val GUANTES = 2604; private val ANILLO = 2680; private val ANILLO_DE_PLATA = 2611; private val ANILLO_FUE = 2601

    @After fun olvidar() = PesosDeRunas.olvidar()

    // KnightSkuner (Caballero de lanza, en el grupo) y Redingo (Cruzado de escudo, el tanque) a nivel 70, como en RunasConMotorTest.
    private fun equipo(vararg piezas: Pair<Int, Long>) = piezas.mapIndexed { i, (id, r) -> EnMochila(i + 1, id, if (r == 2L) 4 else 5, 1, r, 4) }
    private fun knight() = Luchador.armar(70, Atributos(79, 9, 48, 1, 31, 1), HpDeClase.estimar("Knight", 70, 48).toInt(), emptyMap(),
        equipo(1463 to 0x02L, 2316 to 0x10L, 2505 to 0x04L, 2405 to 0x40L), d, "Knight")
    private fun cruzado() = Luchador.armar(70, Atributos(58, 7, 71, 9, 29, 1), HpDeClase.estimar("Crusader", 70, 71).toInt(), emptyMap(),
        equipo(1119 to 0x02L, 2105 to 0x20L, 2316 to 0x10L, 2505 to 0x04L, 2405 to 0x40L), d, "Crusader")
    private val habKnight = listOf(56 to 10, 57 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val habCruzado = listOf(253 to 10, 5 to 10).mapNotNull { (id, n) -> d.habilidad(id, n, "") }
    private val spKnight = SpDeClase.estimar("Knight", 70, 1).toInt()
    private val spCruzado = SpDeClase.estimar("Crusader", 70, 9).toInt()

    /** Un Cazador de la build cacador-dex al 50 (los atributos de su build, el arco de su fase y sus habilidades) en el Campo de Geffen 02. */
    private fun cazador(): Triple<Luchador, List<HabilidadOfensiva>, Int> {
        val b = build("cacador-dex")
        val atr = PlanificadorDeRuta.atributosEn(Atributos(1, 1, 1, 1, 1, 1), 1, 50, b, d)
        val arco = b.equipoEn(50)!!.piezas.first { it.ranura == RanuraDeBuild.ARMA }.todas.first { id ->
            d.objeto(id)?.equipo?.let { e -> e.nivelMinimo <= 50 && DirectorDeEquipo.claseValida(e, "Hunter", 50) } == true }
        val yo = Luchador.armar(50, atr, HpDeClase.estimar("Hunter", 50, atr.vit).toInt(), emptyMap(), listOf(EnMochila(1, arco, 4, 1, 34L, 0)), d, "Hunter")
        return Triple(yo, b.habilidades.mapNotNull { d.habilidad(it.id, it.nivel, it.nombre) }, SpDeClase.estimar("Hunter", 50, atr.int).toInt())
    }
    private fun pesosDelCazador(recibeGolpes: Boolean = true, atacantes: Int = 1): Map<String, Double> {
        val (yo, hab, sp) = cazador()
        return assertNotNull(PesosDeRunas.medir(yo, "gef_fild02", d, null, emptySet(), pocion, 1.0, hab, sp, recibeGolpes, atacantes))
    }

    @Test fun `sin pesos medidos, las piezas y las cartas valen lo de siempre`() {
        for (o in d.objetos) {
            if (o.equipo != null) for (r in listOf(0, 4)) {
                assertEquals(EquipoDeBuild.valor(o, r), EquipoDeBuild.valor(o, r, null), 1e-9, o.nombre)
                assertEquals(EquipoDeBuild.valor(o, r), EquipoDeBuild.valor(o, r, PerfilDeRunas(magia = true)), 1e-9, o.nombre)
            }
            if (o.tipo == "Carta") assertEquals(EquipoDeBuild.valorDeCarta(o), EquipoDeBuild.valorDeCarta(o, PerfilDeRunas()), 1e-9, o.nombre)
        }
    }

    @Test fun `lo que no se midio vale lo de siempre en puntos de su DEF`() {
        // Con un punto de DEF que vale 1 y nada más medido, cada bono vale lo de siempre (la cuenta fija, [EquipoDeBuild.valorDeBonos]).
        val uno = PerfilDeRunas(pesos = mapOf("def" to 1.0))
        val fijas = listOf("for", "agi", "vit", "int", "des", "sor", "def", "hp%", "sp%", "mdef", "flee", "hit", "crit", "atk", "hp", "sp", "aspd%",
            "hpreg%", "spreg%", "regenHp%", "regenSp%", "neutro%")
        for (k in fijas) assertEquals(EquipoDeBuild.valorDeBonos(mapOf(k to 1)), uno.peso(k), 1e-9, k)
        var piezas = 0
        for (o in d.objetos.filter { it.bonus.keys.all { k -> k in fijas } }) {
            val e = o.equipo
            if (e != null && e.donde and 2 == 0) { piezas++; assertEquals(EquipoDeBuild.valor(o, 4), EquipoDeBuild.valor(o, 4, uno), 1e-9, o.nombre) }
            if (o.tipo == "Carta") assertEquals(EquipoDeBuild.valorDeCarta(o), EquipoDeBuild.valorDeCarta(o, uno), 1e-9, o.nombre)
        }
        assertTrue(piezas > 300, "$piezas piezas")
        // Y cada runa, lo de siempre según cómo pega (ATK mágico para el mago, daño a distancia para el arquero…).
        for (id in 1..200) {
            Runas.claveDe(id) ?: continue
            for (magia in listOf(false, true)) for (distancia in listOf(false, true)) {
                val r = listOf(Runa(id, 7, 3))
                assertEquals(Runas.valor(r, magia, distancia), Runas.valor(r, PerfilDeRunas(magia, distancia, mapOf("def" to 1.0))), 1e-9, "runa $id")
            }
        }
        // A quien no recibe los golpes un punto de DEF le vale la cuarta parte: lo que no se midió, también.
        val cuarto = PerfilDeRunas(pesos = mapOf("def" to 0.25))
        assertEquals(0.25 * 0.5 * 10, EquipoDeBuild.valorDeBonos(mapOf("hp%" to 10), cuarto), 1e-9)
        // El refino de un arma vale el ATK que da; el de lo demás, 0,7 puntos de DEF.
        val p = PerfilDeRunas(pesos = mapOf("def" to 0.25, "atk" to 0.4))
        val arco = d.objeto(1718)!!
        assertEquals(EquipoDeBuild.valor(arco, 0, p) + 4 * Luchador.refinoArma(arco.equipo!!.nivel) * 0.4, EquipoDeBuild.valor(arco, 4, p), 1e-9)
        val malla = d.objeto(2330)!!
        assertEquals((6 + 4 * 0.7) * 0.25 + 1 * 0.25, EquipoDeBuild.valor(malla, 4, cuarto), 1e-9) // Malla: DEF 6 y DEX +1
    }

    @Test fun `un punto de cada atributo con lo que sale de el`() {
        val yo = knight()
        val vit = Proyeccion.conAtributos(yo, Atributos.de("vit", 5), spKnight)
        assertEquals(yo.atributos.vit + 5, vit.atributos.vit)
        assertEquals(yo.defVit + 5, vit.defVit)
        assertEquals((yo.hpMax * (100.0 + 48 + 5) / (100.0 + 48)).toInt(), vit.hpMax) // +1 % de HP por punto, como HpDeClase
        val int = Proyeccion.conAtributos(yo, Atributos.de("int", 5), 300)
        assertEquals(yo.spMaxExtra + Math.round(300 * 5 / 101.0).toInt(), int.spMaxExtra) // +1 % de SP por punto
        assertEquals(yo.spMaxExtra, Proyeccion.conAtributos(yo, Atributos.de("int", 5)).spMaxExtra) // sin saber su SP, nada
        val des = Proyeccion.conAtributos(yo, Atributos.de("des", 5))
        assertEquals(yo.atributos.dex + 5, des.atributos.dex); assertEquals(yo.hit + 5, des.hit)
        val agi = Proyeccion.conAtributos(yo, Atributos.de("agi", 5))
        assertEquals(yo.flee + 5, agi.flee); assertTrue(agi.amotionMs < yo.amotionMs)
        val fue = Proyeccion.conAtributos(yo, Atributos.de("for", 5))
        assertTrue(fue.atkStatus > yo.atkStatus)
        // Una clave que no es de atributo no suma nada.
        assertEquals(Atributos(0, 0, 0, 0, 0, 0), Atributos.de("def", 5))
        assertEquals(Atributos(0, 0, 0, 0, 3, 0), Atributos.de("des", 3))
    }

    @Test fun `cada atributo vale lo que mide el motor, y la VIT y la AGI al menos lo que protegen`() {
        val pk = assertNotNull(PesosDeRunas.medir(knight(), "lhz_dun02", d, null, emptySet(), pocion, 1.0, habKnight, spKnight, recibeGolpes = false, atacantes = 3))
        val pc = assertNotNull(PesosDeRunas.medir(cruzado(), "lhz_dun02", d, null, emptySet(), pocion, 1.0, habCruzado, spCruzado, recibeGolpes = true, atacantes = 3))
        println("KnightSkuner: " + PesosDeRunas.textoAtributos(pk))
        println("Redingo: " + PesosDeRunas.textoAtributos(pc))
        for (k in PesosDeRunas.ATRIBUTOS) { assertTrue(pk.getValue(k) >= 0); assertTrue(pc.getValue(k) >= 0) }
        // El tanque: la VIT y la AGI, al menos lo de siempre (VIT 1, AGI 0,3); el que pega detrás, al menos la cuarta parte.
        assertTrue(pc.getValue("vit") >= 1.0); assertTrue(pc.getValue("agi") >= 0.3)
        assertTrue(pk.getValue("vit") >= 0.25); assertTrue(pk.getValue("agi") >= 0.075)
        // Al Caballero de lanza la FUE le sube los abates; la SOR casi nada.
        assertTrue(pk.getValue("for") > pk.getValue("sor"), PesosDeRunas.textoAtributos(pk))
        // Cada uno, el promedio de lo que da un punto con +5, +10, +20 y +30: el motor cuenta golpes enteros y con una sola medida salta.
        val yo = knight()
        val base = MotorDeCaza.rendimiento("lhz_dun02", yo, d, null, emptySet(), pocion, 1.0, null, habKnight, spKnight)!!.expHora
        val porPunto = PesosDeRunas.PUNTOS.map { n ->
            val e = MotorDeCaza.rendimiento("lhz_dun02", Proyeccion.conAtributos(yo, Atributos.de("for", n), spKnight), d, null, emptySet(), pocion, 1.0, null,
                habKnight, spKnight)!!.expHora
            maxOf(0.0, (e / base - 1) * 100) / 3 / n
        }
        println("FUE por punto con ${PesosDeRunas.PUNTOS}: $porPunto")
        assertEquals(porPunto.average(), pk.getValue("for"), 1e-9)
        // El texto para la pantalla, del que más vale al que menos.
        val t = PesosDeRunas.textoAtributos(mapOf("des" to 1.2, "vit" to 0.25, "sor" to 0.001, "for" to 0.5))
        assertEquals("DES ${"%.2f".format(1.2)} · FUE ${"%.2f".format(0.5)} · VIT ${"%.2f".format(0.25)}", t)
    }

    @Test fun `al Cazador de DEX la Carta Zerom en el Cinturon le gana al Rosario`() {
        val solo = pesosDelCazador()
        val grupo = pesosDelCazador(recibeGolpes = false, atacantes = 3)
        println("Cazador solo: " + PesosDeRunas.textoAtributos(solo) + " | en el grupo: " + PesosDeRunas.textoAtributos(grupo))
        for (p in listOf(solo, grupo)) {
            assertTrue(p.getValue("des") > p.getValue("for") && p.getValue("des") > p.getValue("sor"), PesosDeRunas.textoAtributos(p))
            val perfil = PerfilDeRunas(pesos = p) // la DEF mágica no se mide: lo de siempre en puntos de su DEF
            assertTrue(3 * perfil.peso("des") > 2 * perfil.peso("sor") + 5 * perfil.peso("mdef"), "DES +3 contra SUE +2 y DEF mágica +5")
        }
        val (magia, distancia) = Runas.perfil(build("cacador-dex"), d)
        assertFalse(magia); assertTrue(distancia)
        val rosarios = listOf(puesta(ROSARIO, 8), puesta(ROSARIO, 128))
        val conZerom = rosarios + suelta(CINTURON_1) + suelta(ZEROM)
        // Sin medir: los dos Rosarios se quedan (la cuenta fija: el Rosario 3,5 y la preferencia de la build; el Cinturón [1] con la Zerom, 3,5).
        assertTrue(accesorios("cacador-dex", 50, "Hunter", conZerom).all { it.estado == EquipoDeBuild.Estado.PUESTO })
        // Medido, cazando solo o en el grupo: el Cinturón [1] de la mochila va en lugar de un Rosario.
        for (p in listOf(solo, grupo)) {
            val g = accesorios("cacador-dex", 50, "Hunter", conZerom, PerfilDeRunas(magia, distancia, p))
            val cambio = g.single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }
            assertEquals(CINTURON_1, cambio.objeto, g.toString())
            assertEquals(1, g.count { it.estado == EquipoDeBuild.Estado.PUESTO && it.objeto == ROSARIO })
            // Sin el Cinturón [1] en la mochila, con la Zerom, lo compra en la plaza (uno solo) para el lugar de un Rosario, aunque la build
            // ponga primero el Rosario. Antes lo tenía que encontrar en la mochila.
            val compra = accesorios("cacador-dex", 50, "Hunter", rosarios + suelta(ZEROM), PerfilDeRunas(magia, distancia, p))
            assertEquals(listOf(CINTURON_1), compra.filter { it.estado == EquipoDeBuild.Estado.COMPRAR }.map { it.objeto }, compra.toString())
        }
        // Sin medir, no lo compra: con la cuenta fija el Rosario rinde lo mismo y la build lo pone primero.
        assertTrue(accesorios("cacador-dex", 50, "Hunter", rosarios + suelta(ZEROM)).none { it.estado == EquipoDeBuild.Estado.COMPRAR })
        // Puesto, la carta se encaja en él (el encaje lee lo medido de su build, como en la app).
        val puesto = listOf(puesta(ROSARIO, 8), puesta(CINTURON_1, 128), suelta(ZEROM))
        PesosDeRunas.guardar("cacador-dex", solo)
        assertEquals("Carta Zerom en Cinturón [1]", Encaje.siguiente(build("cacador-dex"), 50, puesto, d, "Hunter", 1_000_000, 250_000)?.texto)
        assertTrue(accesorios("cacador-dex", 50, "Hunter", puesto).all { it.estado == EquipoDeBuild.Estado.PUESTO })
    }

    @Test fun `al Sacerdote de apoyo la Carta Espora en el Cinturon le gana al Rosario`() {
        val (magia, distancia) = Runas.perfil(build("sacerdote-suporte"), d)
        val apoyo = PesosDeRunas.deApoyo(magia, recibeGolpes = false)
        val rosarios = listOf(puesta(ROSARIO, 8), puesta(ROSARIO, 128))
        val conEspora = rosarios + suelta(CINTURON_1) + suelta(ESPORA)
        // Sin medir, empatan (el Cinturón [1] con la Espora y la preferencia de la build: 3,5; el Rosario, 3,5) y se queda lo puesto.
        assertTrue(accesorios("sacerdote-suporte", 50, "Priest", conEspora).all { it.estado == EquipoDeBuild.Estado.PUESTO })
        val g = accesorios("sacerdote-suporte", 50, "Priest", conEspora, PerfilDeRunas(magia, distancia, apoyo))
        assertEquals(CINTURON_1, g.single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }.objeto, g.toString())
        // Sin el Cinturón [1] en la mochila, con la Espora, lo compra (uno solo); sin medir, no.
        val compra = accesorios("sacerdote-suporte", 50, "Priest", rosarios + suelta(ESPORA), PerfilDeRunas(magia, distancia, apoyo))
        assertEquals(listOf(CINTURON_1), compra.filter { it.estado == EquipoDeBuild.Estado.COMPRAR }.map { it.objeto }, compra.toString())
        assertTrue(accesorios("sacerdote-suporte", 50, "Priest", rosarios + suelta(ESPORA)).none { it.estado == EquipoDeBuild.Estado.COMPRAR })
        // Puesto, la Espora se encaja en él.
        PesosDeRunas.guardar("sacerdote-suporte", apoyo)
        val puesto = listOf(puesta(ROSARIO, 8), puesta(CINTURON_1, 128), suelta(ESPORA))
        assertEquals("Carta Espora en Cinturón [1]", Encaje.siguiente(build("sacerdote-suporte"), 50, puesto, d, "Priest", 1_000_000, 250_000)?.texto)
    }

    @Test fun `al Asesino la Armadura de Goibne le sigue ganando al Traje de Ladron con la PecoPeco`() {
        // Lo dice el motor: la AGI del Traje (+1) vale menos que la VIT (+2) y la DEF (+1) de la Goibne, solo y en el grupo.
        val b = build("assassino-katar")
        val (magia, distancia) = Runas.perfil(b, d)
        val goibne = listOf(puesta(GOIBNE, 16), suelta(TRAJE_1), suelta(PECOPECO))
        for (p in listOf(mapOf("def" to 1.0, "agi" to 0.54, "vit" to 1.0), mapOf("def" to 0.25, "agi" to 0.18, "vit" to 0.25))) {
            val l = assertNotNull(EquipoDeBuild.revisar(b, 85, "Assassin", goibne, d, 1_000_000, 250_000, perfil = PerfilDeRunas(magia, distancia, p))).lineas
                .first { it.ranura == RanuraDeBuild.ARMADURA }
            assertEquals(EquipoDeBuild.Estado.PUESTO, l.estado, l.texto); assertEquals(GOIBNE, l.objeto)
        }
    }

    @Test fun `lo que sobra solo con lo medido no se vende`() {
        val b = build("cavaleiro-tyr").copy(equipoCompleto = listOf(EquipoDeFase("Prueba", 1, 99,
            listOf(PiezaDeBuild(RanuraDeBuild.CALZADO, 2406, emptyList(), "prueba")), emptyList())))
        val botas = EnMochila(1, 2405, 5, 1, 64L, 0)  // DEF 4, puestas
        val negras = EnMochila(2, 2425, 5, 1, 0L, 0)  // Botas Negras de Cuero: DEF 4 y AGI +1
        val zapatos = EnMochila(3, 2403, 5, 1, 0L, 0) // DEF 2
        assertFalse(Sobrante.es(negras, listOf(botas, negras), d, b))
        assertTrue(Sobrante.es(zapatos, listOf(botas, zapatos), d, b))
        // Medido que la AGI no le sirve: con lo medido las Botas Negras sobran y con la cuenta de siempre no. Vender no tiene vuelta (lo
        // medido cambia con el mapa y el grupo): se guardan. Los Zapatos sobran con las dos.
        PesosDeRunas.guardar(b.id, mapOf("def" to 1.0, "agi" to 0.0))
        val perfil = PerfilDeRunas(pesos = PesosDeRunas.de(b.id))
        assertTrue(EquipoDeBuild.valorDe(negras, d, perfil) <= EquipoDeBuild.valorDe(botas, d, perfil) + 0.01)
        assertFalse(Sobrante.es(negras, listOf(botas, negras), d, b))
        assertTrue(Sobrante.es(zapatos, listOf(botas, zapatos), d, b))
    }

    @Test fun `el Director usa lo medido en su revision y solo lo guarda si la app lo pide`() {
        val (yo, hab, sp) = cazador()
        val mochila = listOf(EnMochila(1, 1714, 4, 1, 34L, 0), puesta(ROSARIO, 8), puesta(ROSARIO, 128), suelta(CINTURON_1), suelta(ZEROM))
        val b = build("cacador-dex")
        fun evaluar(guardar: Boolean) = DirectorDeEquipo.evaluar("Cazador v1.225", yo, "Hunter", b, false, "gef_fild02", mochila, d, null, 1_000_000,
            250_000, 50.0, 5, emptySet(), pocion, 1.0, hab, sp, guardarPesos = guardar)
        val informe = evaluar(false)
        assertEquals(null, PesosDeRunas.de("cacador-dex"), "una prueba no cambia lo que ve otra")
        assertTrue(informe.notas.any { "Lo que vale un punto de cada atributo" in it && "DES" in it }, informe.notas.joinToString(" | "))
        // La revisión del Director ya lo usa: el Cinturón [1] de la mochila en lugar de un Rosario.
        val acc = assertNotNull(informe.build).lineas.filter { it.ranura == RanuraDeBuild.ACCESORIO }
        assertEquals(CINTURON_1, acc.single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }.objeto, acc.toString())
        evaluar(true)
        assertNotNull(PesosDeRunas.de("cacador-dex"))
    }

    /** Las piezas de accesorio que se farmean para [b] en [nivel] y, de cada una, si al caer la guía se la pone de la mochila. */
    private fun alCaer(b: String, nivel: Int, clase: String, m: List<EnMochila>): List<Pair<EquipoDeBuild.Objetivo, Boolean>> =
        EquipoDeBuild.paraFarmear(build(b), nivel, clase, m, d).filter { it.ranura == RanuraDeBuild.ACCESORIO }.map { f ->
            f to accesorios(b, nivel, clase, m + suelta(f.itemId)).any { it.estado == EquipoDeBuild.Estado.EN_MOCHILA && it.objeto == f.itemId } }

    @Test fun `con una ranura de accesorio vacia, lo de la mochila que le sirve va ahi y no se farmea otro`() {
        // El Ninja al 72: las piezas de accesorio de su build son el Broche [1] o el Anillo Elemental Menor, y el Broche o el Anillo. Con el
        // Anillo puesto (de las dos listas), la otra ranura vacía y el Broche [1] en la mochila, el Anillo era de la primera pieza y la vacía
        // esperaba un Broche que cayera: el Broche [1] no se ponía y la lista farmeaba el Broche. No depende de en qué lugar esté el Anillo.
        for (donde in listOf(8L, 128L)) {
            val m = listOf(puesta(ANILLO, donde), suelta(BROCHE_1))
            val acc = accesorios("ninja-arremesso", 72, "Ninja", m)
            assertEquals(listOf(EquipoDeBuild.Estado.PUESTO to ANILLO, EquipoDeBuild.Estado.EN_MOCHILA to BROCHE_1), acc.map { it.estado to it.objeto }, acc.toString())
            assertEquals((136 - donde).toInt(), acc.single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }.ponerEn)
            val farmeo = alCaer("ninja-arremesso", 72, "Ninja", m)
            assertTrue(farmeo.none { (f, _) -> f.itemId == BROCHE }, farmeo.toString())
            // Lo que pide es otro Anillo, que rinde más que el Clip [1] (el Broche), y al caer se lo pone.
            val anillo = farmeo.single { (f, _) -> f.itemId == ANILLO }
            assertTrue("Clip [1]" in anillo.first.razon, anillo.first.razon)
            for ((f, puesto) in farmeo) assertTrue(puesto, "${f.itemId}: ${f.razon}")
        }
    }

    @Test fun `sin ranura de accesorio vacia, lo de la mochila no cambia con que pieza va cada accesorio puesto`() {
        // El Asesino al 50 (Broche [1] o Guantes; Broche o Guantes) con los Guantes y uno de fuera de la build puestos (el Rosario, el Anillo
        // de Plata) y el Broche [1] en la mochila: si el Broche [1] hiciera que los Guantes fueran de la segunda pieza, la lista farmearía el
        // Broche para el lugar de los Guantes y, ya con el Broche en la mochila, la guía los volvería a emparejar con la primera y no se lo
        // pondría. Sin ranura vacía, lo que queda sin pareja va en lugar del de fuera de la build solo si rinde más, como antes.
        for (fuera in listOf(ROSARIO, ANILLO_DE_PLATA)) for ((a, g) in listOf(8L to 128L, 128L to 8L)) {
            val m = listOf(puesta(fuera, a), puesta(GUANTES, g))
            val sinBroche = alCaer("assassino-katar", 50, "Assassin", m)
            val conBroche = alCaer("assassino-katar", 50, "Assassin", m + suelta(BROCHE_1))
            assertEquals(sinBroche.map { it.first }, conBroche.map { it.first })
            for ((f, puesto) in conBroche) assertTrue(puesto, "${f.itemId}: ${f.razon}")
            // Al Anillo de Plata le gana el Broche (o unos Guantes más): se farmea para su lugar. v1.238: también el Anillo (FUE + 2), que cae
            // de la Isilla en ra_san01 (hasta la v1.237 «dónde cae» no lo tenía).
            if (fuera == ANILLO_DE_PLATA) assertEquals(setOf(BROCHE, GUANTES, ANILLO_FUE), conBroche.map { it.first.itemId }.toSet(), conBroche.toString())
        }
    }
}
