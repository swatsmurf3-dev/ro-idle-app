package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.224: la lista completa de lo que farmea cada uno, con las builds reales. Antes la lista de «Farmear el equipo» tomaba solo lo que la
 * guía de la build marcaba «cae», y casi nunca salía nada: la guía compra la alternativa de la plaza. Ahora entran las piezas de la build
 * que solo caen y la guía se pondría si cayeran (las alternativas con encaje cuando ya tiene la carta, las de la fase siguiente que ya se
 * pueden poner, la principal del arma del que apoya), y la cadena entera funciona: cae → la guía se la pone → la carta se encaja → no se
 * vende.
 */
class ListaCompletaV224Test {
    private val d = GuiaSinMedir.datos
    private fun build(id: String) = d.builds.first { it.id == id }
    private var i = 100
    private fun puesta(id: Int, donde: Long, refino: Int = 0, cartas: List<Int> = emptyList()) = EnMochila(i++, id, 5, 1, donde, refino, cartas)
    private fun suelta(id: Int, refino: Int = 0) = EnMochila(i++, id, if (d.objeto(id)?.tipo == "Carta") 6 else 5, 1, 0L, refino)
    private fun lista(b: String, nivel: Int, clase: String, mochila: List<EnMochila>, apoyo: Boolean = false) =
        EquipoDeBuild.paraFarmear(build(b), nivel, clase, mochila, d, apoyo)
    private fun guia(b: String, nivel: Int, clase: String, mochila: List<EnMochila>) =
        assertNotNull(EquipoDeBuild.revisar(build(b), nivel, clase, mochila, d, 1_000_000, 250_000)).lineas
    private fun encaje(b: String, nivel: Int, clase: String?, mochila: List<EnMochila>) =
        Encaje.siguiente(build(b), nivel, mochila, d, clase, 1_000_000, 250_000)

    // Lo de la tienda de un Sacerdote de apoyo y de un Caballero de lanza.
    private val BASTON = 1619; private val PRINCIPIOS = 1572
    private val SOLIDEO = 2216; private val SOLIDEO_1 = 2217; private val CORSARIO = 5019
    private val MANTO = 2325; private val MANTO_1 = 2326; private val GOIBNE = 2354
    private val BROQUEL = 2103; private val SOBREPELIZ = 2503; private val VELO = 2518
    private val ZAPATOS = 2403; private val ZAPATOS_1 = 2404; private val VIDAR = 2418
    private val ROSARIO = 2608; private val ANILLO = 2677
    private val METALICA = 2316; private val COTA_1 = 2315; private val YELMO = 2228
    private val MANTEAU = 2505; private val MANTEAU_1 = 2506; private val BOTAS = 2405; private val SANDALIAS_1 = 2402; private val CINTURON_1 = 2627
    private val SAUCE = 4052; private val PECOPECO = 4031; private val RAYDRIC = 4133; private val SOHEE = 4100; private val EGGYRA = 4070
    private val ESPORA = 4022

    private fun sacerdote() = listOf(puesta(BASTON, 2), puesta(SOLIDEO, 256), puesta(MANTO, 16), puesta(BROQUEL, 32), puesta(SOBREPELIZ, 4),
        puesta(ZAPATOS, 64), puesta(ROSARIO, 8), puesta(ROSARIO, 128))
    private fun caballero() = listOf(puesta(METALICA, 16), puesta(YELMO, 256), puesta(MANTEAU, 4), puesta(BOTAS, 64), puesta(CINTURON_1, 8), puesta(CINTURON_1, 128))

    @Test fun `la lista del Sacerdote de apoyo en su fase final, lo que solo cae y rinde mas que lo de la tienda`() {
        val l = lista("sacerdote-suporte", 70, "Priest", sacerdote(), apoyo = true)
        // v1.227: el Sombrero de Corsário (el Drake) y el Anillo Espiritual (el Ifrit y el Obispo Decadente) solo caen de MVP: el bot no
        // los ataca, ya no se farmean.
        // v1.238: el Velo de Morpheu cae de la Aliza en kh_dun02 (0,2 %); hasta la v1.237 «dónde cae» no lo tenía y no se farmeaba.
        assertEquals(setOf(GOIBNE, VELO, VIDAR, PRINCIPIOS), l.map { it.itemId }.toSet(), l.toString())
        assertTrue(l.none { it.itemId in setOf(CORSARIO, ANILLO) }, l.toString())
        assertEquals("rinde más que Bufanda (puesta)", l.first { it.itemId == VELO }.razon)
        // Las alternativas con encaje no se farmean sin su carta (el encaje vacío no cuenta).
        assertTrue(l.none { it.itemId in setOf(SOLIDEO_1, MANTO_1, ZAPATOS_1) }, l.toString())
        assertEquals("rinde más que Calzado (puesta)", l.first { it.itemId == VIDAR }.razon)
        assertTrue("principal del arma" in l.first { it.itemId == PRINCIPIOS }.razon, l.toString())
        // Con la Carta Sauce Anciano, el Solideo [1] entra (con ella rinde más que el Corsário que la build pone detrás).
        val conSauce = lista("sacerdote-suporte", 70, "Priest", sacerdote() + suelta(SAUCE), apoyo = true)
        assertEquals("con la Carta Sauce anciano que ya tienes, rinde más que Birreta (puesta)", conSauce.first { it.itemId == SOLIDEO_1 }.razon)
        // El arma, solo para quien no simula su arma: el Pistolero o el Caballero la dejan al cálculo de EXP.
        assertTrue(lista("sacerdote-suporte", 70, "Priest", sacerdote(), apoyo = false).any { it.itemId == PRINCIPIOS }, "build de magia: también")
    }

    @Test fun `la lista del Caballero, las de la fase final que ya puede ponerse y las alternativas para sus cartas`() {
        assertEquals(setOf(GOIBNE, VIDAR), lista("cavaleiro-lanca", 66, "Knight", caballero()).map { it.itemId }.toSet())
        // Antes del 54 la Armadura de Goibne no se puede poner, ni antes del 65 las Botas de Vidar.
        assertEquals(emptySet(), lista("cavaleiro-lanca", 50, "Knight", caballero()).map { it.itemId }.toSet())
        // Con la Raydric y la PecoPeco: el Manteau [1] y la Cota de Malla [1]. La Eggyra no alcanza para dejar las Botas por las Sandalias [1].
        val conCartas = lista("cavaleiro-lanca", 66, "Knight", caballero() + suelta(RAYDRIC) + suelta(PECOPECO) + suelta(EGGYRA))
        assertEquals(setOf(GOIBNE, VIDAR, MANTEAU_1, COTA_1), conCartas.map { it.itemId }.toSet(), conCartas.toString())
        assertTrue("Carta Raydric" in conCartas.first { it.itemId == MANTEAU_1 }.razon)
        assertTrue(conCartas.none { it.itemId == SANDALIAS_1 })
        // Lo que ya tiene no se farmea.
        assertTrue(lista("cavaleiro-lanca", 66, "Knight", caballero() + suelta(VIDAR)).none { it.itemId == VIDAR })
    }

    @Test fun `la lista del Pistolero, la Maca de Guilherme Tell sobre el Turbante a +0 y no sobre uno refinado`() {
        val tienda = listOf(puesta(2222, 256), puesta(2309, 16), puesta(SOBREPELIZ, 4), puesta(BOTAS, 64), puesta(CINTURON_1, 8))
        assertTrue(lista("justiceiro-rifle", 50, "Gunslinger", tienda).any { it.itemId == 2285 })
        val refinado = tienda.filter { it.itemId != 2222 } + puesta(2222, 256, refino = 4)
        assertTrue(lista("justiceiro-rifle", 50, "Gunslinger", refinado).none { it.itemId == 2285 })
        // Y la guía se la pone cuando cae: rinden casi igual y la build la pone antes.
        val l = guia("justiceiro-rifle", 50, "Gunslinger", tienda + suelta(2285)).first { it.ranura == RanuraDeBuild.ARRIBA }
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, l.estado); assertEquals(2285, l.objeto)
        assertTrue("la build la pone antes" in l.texto, l.texto)
    }

    @Test fun `la guia cambia una pieza de la build por otra de la build que cayo`() {
        // Las Botas de Vidar sobre las Botas +7 al 66 (de la fase final, ya se pueden poner).
        val conVidar = caballero().filter { it.itemId != BOTAS } + puesta(BOTAS, 64, refino = 7) + suelta(VIDAR)
        val l = guia("cavaleiro-lanca", 66, "Knight", conVidar).first { it.ranura == RanuraDeBuild.CALZADO }
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, l.estado); assertEquals(VIDAR, l.objeto)
        // La misma pieza que se pone sola ([DeLaMochila]).
        val p = assertNotNull(DeLaMochila.siguiente(build("cavaleiro-lanca"), 66, "Knight", conVidar, d, 1_000_000, 250_000, true, null, "") { _, _ -> false })
        assertEquals(VIDAR, p.objeto); assertEquals(64, p.donde)
        // El Solideo [1] cuando ya tiene la Carta Sauce Anciano.
        val sol = guia("sacerdote-suporte", 50, "Priest", sacerdote() + suelta(SOLIDEO_1) + suelta(SAUCE)).first { it.ranura == RanuraDeBuild.ARRIBA }
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA, sol.estado); assertEquals(SOLIDEO_1, sol.objeto)
        assertTrue("Carta Sauce anciano" in sol.texto, sol.texto)
        // Sin la carta, el Solideo se queda (el encaje vacío no la hace mejor).
        assertEquals(EquipoDeBuild.Estado.PUESTO, guia("sacerdote-suporte", 50, "Priest", sacerdote().filter { it.itemId != SOLIDEO } +
            puesta(SOLIDEO, 256, refino = 4) + suelta(SOLIDEO_1)).first { it.ranura == RanuraDeBuild.ARRIBA }.estado)
    }

    @Test fun `una pieza con cartas se cambia solo por una que rinde mas, no por el orden de la lista`() {
        // Las Botas de Vidar sí pasan a los Zapatos [1] con la Carta Sohee (como dice la build: «solo hasta tener las Botas de Vidar»).
        val sohee = sacerdote().filter { it.itemId != ZAPATOS } + puesta(ZAPATOS_1, 64, cartas = listOf(SOHEE))
        val l = guia("sacerdote-suporte", 70, "Priest", sohee + suelta(VIDAR)).first { it.ranura == RanuraDeBuild.CALZADO }
        assertEquals(VIDAR, l.objeto); assertTrue("sus cartas se quedan en ella" in l.texto, l.texto)
        // Unos Zapatos +9 de la tienda no (rinden menos que los Zapatos [1] con la Sohee).
        assertEquals(EquipoDeBuild.Estado.PUESTO, guia("sacerdote-suporte", 70, "Priest", sohee + suelta(ZAPATOS, refino = 9))
            .first { it.ranura == RanuraDeBuild.CALZADO }.estado)
        // El Manteau +3 frente al Manteau [1] con una carta: rinden lo mismo y la build pone antes el Manteau; con cartas, eso no alcanza.
        val conCarta = caballero().filter { it.itemId != MANTEAU } + puesta(MANTEAU_1, 4, cartas = listOf(4009))
        assertEquals(EquipoDeBuild.Estado.PUESTO, guia("cavaleiro-lanca", 66, "Knight", conCarta + suelta(MANTEAU, refino = 3))
            .first { it.ranura == RanuraDeBuild.CAPA }.estado)
        // Sin la carta, el Manteau +3 sí (la build lo pone antes y rinde más).
        val sinCarta = caballero().filter { it.itemId != MANTEAU } + puesta(MANTEAU_1, 4)
        assertEquals(MANTEAU, guia("cavaleiro-lanca", 66, "Knight", sinCarta + suelta(MANTEAU, refino = 3)).first { it.ranura == RanuraDeBuild.CAPA }.objeto)
    }

    @Test fun `el Anillo Espiritual que cayo va en lugar de un Rosario, en su misma ranura`() {
        val lineas = guia("sacerdote-suporte", 70, "Priest", sacerdote() + suelta(ANILLO)).filter { it.ranura == RanuraDeBuild.ACCESORIO }
        val l = lineas.single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }
        assertEquals(ANILLO, l.objeto); assertTrue(l.ponerEn == 8 || l.ponerEn == 128, l.toString())
        assertEquals(1, lineas.count { it.estado == EquipoDeBuild.Estado.PUESTO && it.objeto == ROSARIO })
    }

    @Test fun `la guia compra la pieza de la build que la fase pone antes que la puesta`() {
        // Al 35 (fase Espadachín, calzado Botas o Zapatos) con los Zapatos del inicio: antes se quedaban hasta el 46.
        val l = guia("cavaleiro-lanca", 35, "Knight", listOf(puesta(ZAPATOS, 64), puesta(2309, 16), puesta(YELMO, 256)))
        val botas = l.first { it.ranura == RanuraDeBuild.CALZADO }
        assertEquals(EquipoDeBuild.Estado.COMPRAR, botas.estado); assertEquals(BOTAS, botas.objeto); assertFalse(botas.vacia)
        // Con los Zapatos +5 no (a +0 las Botas no los superan).
        assertEquals(EquipoDeBuild.Estado.PUESTO, guia("cavaleiro-lanca", 35, "Knight", listOf(puesta(ZAPATOS, 64, refino = 5)))
            .first { it.ranura == RanuraDeBuild.CALZADO }.estado)
        // Solo sube en el orden de la build: al 20 (Inicio: Sandalias o Zapatos) no compra las Botas de la fase del 30.
        assertEquals(EquipoDeBuild.Estado.PUESTO, guia("cavaleiro-tyr", 20, "Swordman", listOf(puesta(2401, 64))).first { it.ranura == RanuraDeBuild.CALZADO }.estado)
        // El Monje del 10 al 26 lleva el Sombrero barato: el Solideo, que rinde más, recién desde el 27, cuando la build lo pone primero.
        assertEquals(EquipoDeBuild.Estado.PUESTO, guia("monge-combo", 20, "Acolyte", listOf(puesta(2220, 256))).first { it.ranura == RanuraDeBuild.ARRIBA }.estado)
        val solideo = guia("monge-combo", 30, "Acolyte", listOf(puesta(2220, 256))).first { it.ranura == RanuraDeBuild.ARRIBA }
        assertEquals(EquipoDeBuild.Estado.COMPRAR, solideo.estado); assertEquals(SOLIDEO, solideo.objeto)
        // Solo si rinde más de verdad: al 50 (capa Manteau o Manteau [1], con la Carta Raydric) con el Manteau [1] que farmeó, sin la carta,
        // no compra el Manteau (64.000 z), primero en la lista pero igual sin la ranura. Con la carta, la recibe el Manteau [1].
        val capa = listOf(puesta(MANTEAU_1, 4), puesta(METALICA, 16), puesta(YELMO, 256))
        assertEquals(EquipoDeBuild.Estado.PUESTO, guia("cavaleiro-lanca", 50, "Knight", capa).first { it.ranura == RanuraDeBuild.CAPA }.estado)
        assertEquals(EquipoDeBuild.Estado.PUESTO, guia("cavaleiro-lanca", 50, "Knight", capa + suelta(RAYDRIC)).first { it.ranura == RanuraDeBuild.CAPA }.estado)
        assertEquals("Carta Raydric en Manto [1]", encaje("cavaleiro-lanca", 50, "Knight", capa + suelta(RAYDRIC))?.texto)
        // El Cinturón [1] sin la Espora (la build lo pone primero por la carta): el Rosario de la tienda, que sin ella rinde más; con la
        // Espora, se queda y la recibe.
        val acc = listOf(puesta(CINTURON_1, 8), puesta(ROSARIO, 128), puesta(MANTO, 16))
        val rosario = guia("sacerdote-suporte", 50, "Priest", acc).filter { it.ranura == RanuraDeBuild.ACCESORIO }.single { it.estado == EquipoDeBuild.Estado.COMPRAR }
        assertEquals(ROSARIO, rosario.objeto); assertEquals(8, rosario.ponerEn)
        assertEquals("Carta Espora en Cinturón [1]", encaje("sacerdote-suporte", 50, "Priest", acc + suelta(ESPORA))?.texto)
        // Con la Espora no compra nada: el Cinturón [1] puesto la recibe y no compra otro para el lugar del Rosario (esa Espora ya tiene
        // dueño; la build pide una sola para los accesorios y con dos, la otra no se guarda para encajar).
        for (n in 1..2) assertTrue(guia("sacerdote-suporte", 50, "Priest", acc + EnMochila(i++, ESPORA, 6, n, 0L, 0))
            .none { it.estado == EquipoDeBuild.Estado.COMPRAR && it.ranura == RanuraDeBuild.ACCESORIO }, "$n Espora")
        // Una ranura de accesorio vacía sin la carta: el Rosario, no un Cinturón [1] que esperaría la carta (antes compraba el Cinturón [1]
        // y enseguida lo cambiaba por un Rosario: 40.000 z perdidos). Con la carta en la mochila, el Cinturón [1].
        val vacia = listOf(puesta(ROSARIO, 128), puesta(MANTO, 16))
        assertEquals(ROSARIO, guia("sacerdote-suporte", 50, "Priest", vacia).single { it.ranura == RanuraDeBuild.ACCESORIO && it.estado == EquipoDeBuild.Estado.COMPRAR }.objeto)
        assertEquals(CINTURON_1, guia("sacerdote-suporte", 50, "Priest", vacia + suelta(ESPORA)).single { it.ranura == RanuraDeBuild.ACCESORIO && it.estado == EquipoDeBuild.Estado.COMPRAR }.objeto)
        // Dos Cinturones [1] y una Espora: la Espora es del primero (como la encaja [Encaje]); el segundo, sin ella, deja su lugar al Rosario
        // que tiene en la mochila (la build lo pone detrás, pero sin la carta rinde más).
        val dosCinturones = listOf(puesta(CINTURON_1, 8), puesta(CINTURON_1, 128), puesta(MANTO, 16), suelta(ESPORA), suelta(ROSARIO))
        val g = guia("sacerdote-suporte", 50, "Priest", dosCinturones).filter { it.ranura == RanuraDeBuild.ACCESORIO }
        assertEquals(ROSARIO, g.single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }.objeto, g.toString())
        assertEquals("Carta Espora en Cinturón [1]", encaje("sacerdote-suporte", 50, "Priest", dosCinturones)?.texto)
    }

    @Test fun `una carta de la build que resta en la cuenta no saca la pieza que la build pone para ella`() {
        // La Carta Obispo Decadente (ATK mágico +10 %, SP −50 %) en el calzado del Superaprendiz: con el SP valía −20 y la guía le sacaba
        // los Zapatos del Aprendiz [1] por las Sandalias viejas de la mochila; la carta no se encajaba nunca.
        val obispo = 4441; val zapatosAprendiz = 2416
        assertEquals(0.0, EquipoDeBuild.valorDeCarta(d.objeto(obispo)))
        val m = listOf(puesta(zapatosAprendiz, 64), suelta(2401), suelta(obispo))
        assertEquals(EquipoDeBuild.Estado.PUESTO, guia("superaprendiz-mago", 72, "Supernovice", m).first { it.ranura == RanuraDeBuild.CALZADO }.estado)
        assertEquals("Carta Obispo caído en Calzado para Principiantes [1]", encaje("superaprendiz-mago", 72, "Supernovice", m)?.texto)
        // Encajada, tampoco la cambia por la otra de la build que rinde menos.
        val conCarta = listOf(puesta(zapatosAprendiz, 64, cartas = listOf(obispo)), suelta(2401), suelta(2420))
        assertEquals(EquipoDeBuild.Estado.PUESTO, guia("superaprendiz-mago", 72, "Supernovice", conCarta).first { it.ranura == RanuraDeBuild.CALZADO }.estado)
    }

    @Test fun `dos accesorios de listas distintas, cada uno con lo suyo`() {
        // El Asesino al 20: un accesorio es el Broche [1] (para la Carta Tarou) y el otro, el Broche o el Rosario.
        val m = listOf(puesta(2607, 8), puesta(ROSARIO, 128), puesta(2335, 16))
        // El Broche (AGI +2) no le gana al Rosario (SOR +2, DEF mágica 5) aunque la build lo ponga antes: no se farmea ni se pone.
        assertTrue(lista("assassino-katar", 20, "Thief", m).none { it.itemId == 2605 })
        assertTrue(guia("assassino-katar", 20, "Thief", m + suelta(2605)).filter { it.ranura == RanuraDeBuild.ACCESORIO }.all { it.estado == EquipoDeBuild.Estado.PUESTO })
        // Un Rosario de la mochila no saca al Broche [1] de su lugar: va en el libre.
        val g = guia("assassino-katar", 20, "Thief", listOf(puesta(2607, 8), puesta(2335, 16), suelta(ROSARIO))).filter { it.ranura == RanuraDeBuild.ACCESORIO }
        assertEquals(ROSARIO, g.single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }.objeto); assertEquals(128, g.single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }.ponerEn)
        // Los Guantes de la fase siguiente, en lugar del Broche [1] (DES +2 frente a SP +10).
        val guantes = lista("assassino-katar", 20, "Thief", m)
        assertEquals("rinde más que Clip [1] (puesta)", guantes.single { it.itemId == 2604 }.razon)
        val conGuantes = listOf(puesta(2604, 8), puesta(ROSARIO, 128), puesta(2335, 16), suelta(2607))
        assertTrue(guia("assassino-katar", 20, "Thief", conGuantes).filter { it.ranura == RanuraDeBuild.ACCESORIO }.all { it.estado == EquipoDeBuild.Estado.PUESTO },
            "con los Guantes puestos no vuelve al Broche [1] ni compra otro Rosario")
        // Con la Carta Tarou que pide su fase, sí (v1.382; antes no se encajaba, porque la fase final deja el Broche [1], y la registraba el álbum):
        // vuelve al Broche [1] y la carta va en él.
        val vuelve = guia("assassino-katar", 20, "Thief", conGuantes + suelta(4028)).single { it.estado != EquipoDeBuild.Estado.PUESTO && it.ranura == RanuraDeBuild.ACCESORIO }
        assertEquals(EquipoDeBuild.Estado.EN_MOCHILA to 2607, vuelve.estado to vuelve.objeto)
        assertTrue("con la Carta Tarou que tienes para encajarle rinde más" in vuelve.texto, vuelve.texto)
        assertEquals("Carta Tarou en Clip [1]", encaje("assassino-katar", 20, "Thief", listOf(puesta(2607, 8), puesta(ROSARIO, 128), suelta(4028)))?.texto)
    }

    @Test fun `lo de la mochila que sirve a los dos accesorios va al lugar que mas gana`() {
        // El Ninja al 72: las dos piezas de accesorio de la fase final llevan el Anillo Elemental Menor (todos los atributos +1). Con el
        // Broche [1] y la Carta Kukre en un lugar y el Broche (AGI +2) en el otro, el Anillo de la mochila va en lugar del Broche, que rinde
        // menos; antes iba en lugar del primero y la carta volvía a la mochila.
        val brocheConRanura = 2607; val broche = 2605; val anilloElemental = 2680; val kukre = 4027
        for ((a, b) in listOf(8L to 128L, 128L to 8L)) {
            val g = guia("ninja-arremesso", 72, "Ninja", listOf(puesta(brocheConRanura, a, cartas = listOf(kukre)), puesta(broche, b), suelta(anilloElemental)))
                .filter { it.ranura == RanuraDeBuild.ACCESORIO }
            assertEquals(EquipoDeBuild.Estado.PUESTO, g.single { it.objeto == brocheConRanura }.estado)
            val anillo = g.single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }
            assertEquals(anilloElemental, anillo.objeto); assertEquals(b.toInt(), anillo.ponerEn)
        }
        // Con los dos Anillos, la Carta Kukre (AGI +2) espera en la mochila: el Broche [1] con ella rinde menos que el Anillo.
        assertNull(encaje("ninja-arremesso", 72, "Ninja", listOf(puesta(anilloElemental, 8), puesta(anilloElemental, 128), suelta(brocheConRanura), suelta(kukre))))
        // Con un Anillo y el Broche puestos, el Broche [1] con la Carta Kukre va en lugar del Broche (SP +10 más): el Anillo, de las dos
        // listas, pasa a ser de la otra pieza. Sin la carta no (el Broche [1] solo, SP +10, rinde menos que el Broche, AGI +2).
        for ((a, b) in listOf(8L to 128L, 128L to 8L)) {
            val m = listOf(puesta(anilloElemental, a), puesta(broche, b), suelta(brocheConRanura))
            val g = guia("ninja-arremesso", 72, "Ninja", m + suelta(kukre)).filter { it.ranura == RanuraDeBuild.ACCESORIO }
            val cambio = g.single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }
            assertEquals(brocheConRanura, cambio.objeto); assertEquals(b.toInt(), cambio.ponerEn)
            assertEquals(EquipoDeBuild.Estado.PUESTO, g.single { it.objeto == anilloElemental }.estado)
            assertTrue(guia("ninja-arremesso", 72, "Ninja", m).filter { it.ranura == RanuraDeBuild.ACCESORIO }.all { it.estado == EquipoDeBuild.Estado.PUESTO })
            // Puesto, la carta se encaja en él y la guía no lo saca.
            val puesto = listOf(puesta(anilloElemental, a), puesta(brocheConRanura, b), suelta(broche), suelta(kukre))
            assertEquals("Carta Kukre en Clip [1]", encaje("ninja-arremesso", 72, "Ninja", puesto)?.texto)
            assertTrue(guia("ninja-arremesso", 72, "Ninja", puesto).filter { it.ranura == RanuraDeBuild.ACCESORIO }.all { it.estado == EquipoDeBuild.Estado.PUESTO })
        }
        // El Alquimista al 28 con el Brinco (la fase del 46 lo pone con el Anillo), una ranura libre y el Broche [1] en la mochila: el Brinco
        // queda en el lugar del Anillo o el Cinturón [1] y el Broche [1] va a la libre; antes compraba un Cinturón [1] (40.000 z) que el
        // Broche [1] sacaba enseguida.
        val g = guia("alquimista-acido", 28, "Merchant", listOf(puesta(2602, 8), suelta(brocheConRanura))).filter { it.ranura == RanuraDeBuild.ACCESORIO }
        assertTrue(g.none { it.estado == EquipoDeBuild.Estado.COMPRAR }, g.joinToString { "${it.estado} ${it.objeto}" })
        assertEquals(brocheConRanura, g.single { it.estado == EquipoDeBuild.Estado.EN_MOCHILA }.objeto)
    }

    @Test fun `los mismos accesorios en el otro lugar dan lo mismo`() {
        // El Caballero al 34: las dos listas llevan el Cinturón [1]; el Rosario, solo la primera. Con el Cinturón [1] a la izquierda,
        // la primera pieza se quedaba con él, el Rosario pasaba a la otra y compraba otro Rosario (30.000 z); al revés, nada.
        for ((a, b) in listOf(8L to 128L, 128L to 8L)) {
            val g = guia("cavaleiro-tyr", 34, "Swordman", listOf(puesta(CINTURON_1, a), puesta(ROSARIO, b))).filter { it.ranura == RanuraDeBuild.ACCESORIO }
            assertTrue(g.all { it.estado == EquipoDeBuild.Estado.PUESTO }, g.joinToString { "${it.estado} ${it.objeto}" })
        }
        // El Superaprendiz al 75: una carta de accesorio (la fase pide la Siroma y la Imp) y el Broche [1] y el Cinturón [1] puestos (el
        // Cinturón [1], la alternativa del Brazalete de Aprendiz [1]). La carta va primero en la que la build pone antes en su lista (el
        // Broche [1]); antes iba en la primera de la mochila: con el Cinturón [1] primero, compraba el Brazalete para recibirla y la
        // carta se encajaba después en el Broche [1].
        val siroma = 4416; val brocheConRanura = 2607; val brazalete = 2628
        for ((a, b) in listOf(8L to 128L, 128L to 8L)) for (primero in listOf(true, false)) {
            val broche = puesta(brocheConRanura, a); val cinturon = puesta(CINTURON_1, b)
            val m = (if (primero) listOf(broche, cinturon) else listOf(cinturon, broche)) + suelta(siroma)
            val g = guia("superaprendiz-mago", 75, "Supernovice", m).filter { it.ranura == RanuraDeBuild.ACCESORIO }
            assertTrue(g.none { it.estado == EquipoDeBuild.Estado.COMPRAR && it.objeto == brazalete }, g.joinToString { "${it.estado} ${it.objeto}" })
            assertEquals("Carta Siroma en Clip [1]", encaje("superaprendiz-mago", 75, "Supernovice", m)?.texto)
        }
    }

    @Test fun `la carta se encaja en la alternativa que la guia deja puesta y no en la que va a cambiar`() {
        val manteau1 = listOf(puesta(METALICA, 16), puesta(YELMO, 256), puesta(MANTEAU_1, 4), puesta(BOTAS, 64), suelta(RAYDRIC))
        assertEquals("Carta Raydric en Manto [1]", encaje("cavaleiro-lanca", 66, "Knight", manteau1)?.texto)
        // Con el Manteau (la principal) en la mochila también: con la Raydric, el Manteau [1] rinde más y la guía lo deja.
        assertEquals("Carta Raydric en Manto [1]", encaje("cavaleiro-lanca", 66, "Knight", manteau1 + suelta(MANTEAU))?.texto)
        // Sin saber la clase, la regla de siempre: solo en la principal.
        assertNull(encaje("cavaleiro-lanca", 66, null, manteau1))
        // Los Zapatos [1] con la Sohee en la mochila y las Botas de Vidar también: la guía se pone las Vidar; la Sohee espera.
        val zapatos1 = listOf(puesta(ZAPATOS_1, 64), puesta(MANTO, 16), suelta(SOHEE))
        assertEquals("Carta Sohee en Calzado [1]", encaje("sacerdote-suporte", 70, "Priest", zapatos1)?.texto)
        assertNull(encaje("sacerdote-suporte", 70, "Priest", zapatos1 + suelta(VIDAR)))
        // Las Sandalias [1] con la Eggyra: la guía compra las Botas (rinden más); la Eggyra no se gasta en unas Sandalias de paso.
        assertNull(encaje("cavaleiro-lanca", 50, "Knight", listOf(puesta(SANDALIAS_1, 64), puesta(METALICA, 16), suelta(EGGYRA))))
    }

    @Test fun `con la carta encajada la guia no vuelve a la otra`() {
        // Antes de encajar: el Solideo [1] con la Sauce que tiene rinde más que un Solideo +4; después, igual (no se cambia de ida y vuelta).
        val antes = listOf(puesta(SOLIDEO_1, 256), puesta(MANTO, 16), suelta(SAUCE), suelta(SOLIDEO, refino = 4))
        assertEquals(EquipoDeBuild.Estado.PUESTO, guia("sacerdote-suporte", 50, "Priest", antes).first { it.ranura == RanuraDeBuild.ARRIBA }.estado)
        assertNotNull(encaje("sacerdote-suporte", 50, "Priest", antes))
        val despues = listOf(puesta(SOLIDEO_1, 256, cartas = listOf(SAUCE)), puesta(MANTO, 16), suelta(SOLIDEO, refino = 4))
        assertEquals(EquipoDeBuild.Estado.PUESTO, guia("sacerdote-suporte", 50, "Priest", despues).first { it.ranura == RanuraDeBuild.ARRIBA }.estado)
        // Y lo que farmea no cambia por encajarla: el Solideo [1] ya no está en la lista (lo tiene).
        assertTrue(lista("sacerdote-suporte", 50, "Priest", despues, apoyo = true).none { it.itemId == SOLIDEO_1 })
    }

    @Test fun `el Sacerdote de apoyo se pone el Principios de la Magia que cayo y no vuelve al Baston`() {
        val apoyo = build("sacerdote-suporte")
        fun plan(mochila: List<EnMochila>): DirectorDeEquipo.Plan? {
            val yo = Luchador.armar(70, Atributos(1, 1, 30, 80, 40, 1), 4000, emptyMap(), mochila, d, "Priest")
            return DirectorDeEquipo.evaluar("Apoyo", yo, "Priest", apoyo, true, PlanificadorDeRuta.mapasPara(70, d, null).first(), mochila, d, null,
                300_000, 10_000, 24.0, 5, emptySet(), Pociones.de(emptyList(), d), 1.0, null, 200).plan
        }
        val conLibro = listOf(EnMochila(1, BASTON, 4, 1, 2, 0), EnMochila(2, PRINCIPIOS, 4, 1, 0, 0))
        val p = assertNotNull(plan(conLibro))
        assertEquals(PRINCIPIOS, p.objeto.id, p.razon); assertEquals(2, p.indice); assertTrue(p.cambioDeBuild && p.deLaBuild, p.razon)
        // [DeLaMochila] lo pone (el plan es un cambio de arma de la build).
        val firma = DirectorDeEquipo.firma("Apoyo", 70, "Priest", apoyo, "", conLibro)
        val pon = assertNotNull(DeLaMochila.siguiente(apoyo, 70, "Priest", conLibro, d, 300_000, 75_000, true, p.copy(firmaSinMapa = firma), firma) { _, _ -> false })
        assertEquals(PRINCIPIOS, pon.objeto); assertEquals(2, pon.indice)
        // Ya puesto, no vuelve al Bastón (la build lo pone detrás).
        val puesto = listOf(EnMochila(1, BASTON, 4, 1, 0, 0), EnMochila(2, PRINCIPIOS, 4, 1, 2, 0))
        assertTrue(plan(puesto)?.objeto?.id != BASTON)
        // Con cartas en el Bastón, no se toca.
        assertNull(DirectorDeEquipo.armaPrincipal("Apoyo", "f", assertNotNull(EquipoDeBuild.revisar(apoyo, 70, "Priest",
            listOf(EnMochila(1, BASTON, 4, 1, 2, 0, listOf(4001)), EnMochila(2, PRINCIPIOS, 4, 1, 0, 0)), d)), 70, "Priest",
            listOf(EnMochila(1, BASTON, 4, 1, 2, 0, listOf(4001)), EnMochila(2, PRINCIPIOS, 4, 1, 0, 0)), d, 0))
    }

    @Test fun `lo que se farmea y lo que deja la guia no se vende`() {
        val b = build("cavaleiro-lanca")
        // El Manteau [1] que cayó, en la mochila mientras lleva el Manteau: es de la build.
        val m1 = suelta(MANTEAU_1)
        assertFalse(Sobrante.es(m1, caballero() + m1, d, b, listOf("Knight")))
        // Las Botas que dejó por las Vidar: también de la build.
        val botas = suelta(BOTAS)
        assertFalse(Sobrante.es(botas, caballero().filter { it.itemId != BOTAS } + puesta(VIDAR, 64) + botas, d, b, listOf("Knight")))
    }

    @Test fun `la salida del farmeo usa la lista completa y dice por que`() {
        val yo = Luchador.armar(70, Atributos(1, 1, 30, 80, 40, 1), 4000, emptyMap(), sacerdote(), d, "Priest")
        val i = PlanDeFarmeo.Integrante("Apoyo", yo, "Priest", build("sacerdote-suporte"), sacerdote(), apoyo = true)
        val piezas = PlanDeFarmeo.piezas(i, d)
        // v1.227: sin el Corsário ni el Anillo Espiritual (solo caen de MVP). v1.238: con el Velo de Morpheu (cae de la Aliza).
        assertEquals(setOf(GOIBNE, VELO, VIDAR, PRINCIPIOS), piezas.map { it.itemId }.toSet())
        assertTrue(piezas.all { it.razon.isNotBlank() })
        assertTrue("Botas de Vidar (rinde más que Calzado (puesta))" in PlanDeFarmeo.porQue(piezas.map { PlanDeFarmeo.Aporte(it, 0.1) }))
        // Sin nada que farmear, la pantalla lo dice (antes: «no hay piezas … donde el grupo aguante», aunque la lista estuviera vacía).
        val nada = PlanDeFarmeo.Integrante("Apoyo", yo, "Priest", null, sacerdote(), apoyo = true)
        assertTrue(PlanDeFarmeo.sinSalida(listOf(nada), d).startsWith("Nadie tiene piezas de la build por farmear"))
        assertTrue(PlanDeFarmeo.sinSalida(listOf(i), d).startsWith("Por farmear: Apoyo: "))
    }
}
