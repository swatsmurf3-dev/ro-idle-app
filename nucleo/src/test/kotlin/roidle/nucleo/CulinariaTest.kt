package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La Culinária (v1.209): las comidas, la chance de la wiki, qué come y qué cocina, lo que guarda y la sesión comiendo y cocinando. */
class CulinariaTest {
    private val datos by lazy { DatosDelJuego.delRecurso() }
    private fun pila(indice: Int, id: Int, cantidad: Int = 1) = EnMochila(indice, id, 3, cantidad, 0, 0)

    @Test fun lasComidasLosKitsYLasRecetasDelJuego() {
        assertEquals(60, Culinaria.COMIDAS.size)
        assertEquals(Culinaria.Comida(12041, "str", 1), Culinaria.COMIDAS[12041]) // Pernas de Gafanhoto Fritas
        assertEquals(Culinaria.Comida(12046, "int", 1), Culinaria.COMIDAS[12046]) // Chá de Ervas com Uvas
        assertEquals(Culinaria.Comida(12065, "dex", 5), Culinaria.COMIDAS[12065]) // Salada Verde
        assertEquals(Culinaria.Comida(12080, "int", 10), Culinaria.COMIDAS[12080]) // Coquetel Sopro do Dragão
        assertEquals(Culinaria.Comida(12100, "luk", 10), Culinaria.COMIDAS[12100]) // Nove Caudas Cozidas
        assertEquals("+5 DES", Culinaria.COMIDAS.getValue(12065).texto)
        assertEquals(3, Culinaria.KITS[12127]); assertEquals(10, Culinaria.LIBROS[7481])
        // Cada kit tiene nombre: el de los datos del juego o, el Portátil y el Caseiro (la wiki no los lista), el del motor.
        assertTrue(Culinaria.KITS.keys.all { datos.objeto(it) != null || it in Culinaria.NOMBRES })
        assertTrue(Culinaria.NOMBRES.keys.none { datos.objeto(it) != null })
        // Las 60 recetas de la wiki: la comida de cada una suma el nivel de su libro.
        val r = datos.recetas
        assertEquals(60, r.size)
        assertTrue(r.all { Culinaria.COMIDAS[it.comida]?.suma == it.libro })
        assertEquals(Culinaria.Receta(12041, 1, mapOf(940 to 5, 7031 to 1, 7457 to 1)), r.first { it.comida == 12041 })
        // El nombre de la comida en la app es el de su id (los datos del juego la conocen).
        assertEquals("Pernas de Gafanhoto Fritas", datos.objeto(12041)?.nombrePt)
    }

    @Test fun laChanceComoLaTablaDeLaWiki() {
        // Pernas de Gafanhoto Fritas (libro 1, 3 ingredientes) con nivel 99, DES 99 y SOR 99: de 63,8 % a 89,8 % con el Profissional
        // (el punto medio, 76,8) y de 75,8 % a 100 % con el Real.
        assertEquals(76, Culinaria.chance(3, 1, 3, 99, 99, 99))
        assertEquals(88, Culinaria.chance(4, 1, 3, 99, 99, 99))
        // Chá de Ervas com Uvas (2 ingredientes): 5 puntos más.
        assertEquals(81, Culinaria.chance(3, 1, 2, 99, 99, 99))
        // El Fantástico siempre sale; nunca llega a cero.
        assertEquals(100, Culinaria.chance(5, 10, 8, 1, 1, 1))
        assertEquals(1, Culinaria.chance(1, 10, 8, 1, 1, 1))
    }

    @Test fun losAtributosQueUsaSonLosDeSuBuild() {
        assertEquals(setOf("int", "dex"), Culinaria.queUsa(Atributos(1, 1, 1, 90, 60, 1)))
        assertEquals(setOf("str", "agi", "vit"), Culinaria.queUsa(Atributos(80, 50, 40, 1, 30, 1)))
        // Sin build o todavía sin subir nada: todos.
        assertNull(Culinaria.queUsa(null)); assertNull(Culinaria.queUsa(Atributos(9, 5, 5, 1, 5, 1)))
        assertTrue(Culinaria.laCome(12041, setOf("str")))
        assertFalse(Culinaria.laCome(12046, setOf("str")))   // INT: su build no lo usa
        assertFalse(Culinaria.laCome(12072, null))           // libro 7 (20.000 z): vale más vendida
        assertTrue(Culinaria.laCome(12071, null))            // libro 6
        assertFalse(Culinaria.laCome(501, null))
    }

    @Test fun comeLaQueMasSumaDeLoQueNoTienePuesto() {
        val mochila = listOf(pila(1, 12041), pila(2, 12043), pila(3, 12046), pila(4, 12056), pila(5, 12073), pila(6, 501, 30))
        val usa = setOf("str", "agi", "vit")
        // FOR +3 antes que FOR +1 y AGI +1; el INT no lo usa y el FOR +8 (libro 8) no lo come.
        assertEquals(2, Culinaria.queComer(mochila, emptySet(), usa)?.indice)
        // Con la comida de FOR puesta (241), la de AGI.
        assertEquals(4, Culinaria.queComer(mochila, setOf(241), usa)?.indice)
        assertNull(Culinaria.queComer(mochila, setOf(241, 242), usa))
        // La que hace poco no puso su efecto espera.
        assertEquals(1, Culinaria.queComer(mochila, emptySet(), usa, noAhora = setOf(12043))?.indice)
    }

    private val cocinero = listOf(pila(1, 12126), pila(2, 7472), pila(3, 940, 5), pila(4, 7031), pila(5, 7457))

    @Test fun cocinaConElKitMasBaratoQueDaLaChance() {
        val r = datos.recetas
        // Nivel 90, DES 40, SOR 10: el Caseiro da 42 % en Pernas de Gafanhoto Fritas.
        val p = assertNotNull(Culinaria.queCocinar(cocinero, r, setOf("str"), 90, 40, 10))
        assertEquals(12041, p.receta.comida); assertEquals(12126, p.kit.itemId); assertEquals(42, p.chance)
        // Con el Portátil (30 %) y el Real (66 %), el Real; con el Portátil solo, nada (casi siempre se quemaría).
        val otros = cocinero.drop(1)
        assertEquals(12128, Culinaria.queCocinar(otros + pila(6, 12125) + pila(7, 12128), r, null, 90, 40, 10)?.kit?.itemId)
        assertNull(Culinaria.queCocinar(otros + pila(6, 12125), r, null, 90, 40, 10))
        // El Fantástico, el último: siempre sale.
        assertEquals(12129, Culinaria.queCocinar(otros + pila(6, 12125) + pila(7, 12129), r, null, 90, 40, 10)?.kit?.itemId)
        // Sin libro, sin un ingrediente, de un atributo que no usa o ya con 2: nada.
        assertNull(Culinaria.queCocinar(cocinero.filter { it.itemId != 7472 }, r, null, 90, 40, 10))
        assertNull(Culinaria.queCocinar(cocinero.map { if (it.itemId == 940) it.copy(cantidad = 4) else it }, r, null, 90, 40, 10))
        assertNull(Culinaria.queCocinar(cocinero, r, setOf("int"), 90, 40, 10))
        assertNull(Culinaria.queCocinar(cocinero + pila(8, 12041, 2), r, null, 90, 40, 10))
    }

    @Test fun deLoQueUsaSuBotCocinaSoloConReserva() {
        // Chá de Ervas com Uvas: 3 Uvas y 2 Poções Vermelhas, que su bot bebe.
        val base = listOf(pila(1, 12128), pila(2, 7472), pila(3, 514, 3))
        assertNotNull(Culinaria.queCocinar(base + pila(4, 501, 2), datos.recetas, setOf("int"), 90, 40, 10))
        assertNull(Culinaria.queCocinar(base + pila(4, 501, 11), datos.recetas, setOf("int"), 90, 40, 10, reservados = setOf(501)))
        assertNotNull(Culinaria.queCocinar(base + pila(4, 501, 12), datos.recetas, setOf("int"), 90, 40, 10, reservados = setOf(501)))
    }

    @Test fun guardaLosKitsLosLibrosLoQueComeYLoQueTieneCompleto() {
        val r = datos.recetas
        assertTrue(Culinaria.guarda(12129, emptyList(), r, null))
        assertTrue(Culinaria.guarda(7481, emptyList(), r, null))
        assertTrue(Culinaria.guarda(12041, emptyList(), r, setOf("str")))
        assertFalse(Culinaria.guarda(12041, emptyList(), r, setOf("int")))
        assertFalse(Culinaria.guarda(12080, emptyList(), r, null))     // libro 10: se vende como siempre
        // Los ingredientes, solo con la receta completa (y un kit).
        assertTrue(Culinaria.guarda(940, cocinero, r, null))
        assertFalse(Culinaria.guarda(940, cocinero.drop(1), r, null))
        assertFalse(Culinaria.guarda(940, cocinero.filter { it.itemId != 7457 }, r, null))
        // De lo que usa su bot (la Poção Vermelha), con la misma reserva que para cocinar: las Uvas del Chá de Ervas com Uvas (3 Uvas y
        // 2 Poções Vermelhas) se guardan solo si después de cocinar le quedan 10 pociones.
        val cha = listOf(pila(1, 12127), pila(2, 7472), pila(3, 514, 3))
        assertTrue(Culinaria.guarda(514, cha + pila(4, 501, 5), r, null))
        assertFalse(Culinaria.guarda(514, cha + pila(4, 501, 11), r, null, reservados = setOf(501)))
        assertTrue(Culinaria.guarda(514, cha + pila(4, 501, 12), r, null, reservados = setOf(501)))
    }

    @Test fun conQuienCocinaGuardaSoloLoQueCocinaria() {
        // v1.211: con los kits que tiene, ¿le da la chance? Nivel 90, DES 40, SOR 10: el Caseiro da 42 % (cocina) y el Portátil 30 % (no).
        val r = datos.recetas
        val yo = Culinaria.Cocinero(90, 40, 10)
        assertTrue(Culinaria.guarda(940, cocinero, r, null, cocinero = yo))
        val conPortatil = cocinero.drop(1) + pila(6, 12125)
        assertFalse(Culinaria.guarda(940, conPortatil, r, null, cocinero = yo))
        // Sin saber quién cocina, como antes (lo completo).
        assertTrue(Culinaria.guarda(940, conPortatil, r, null))
        // Con poco nivel y DES, tampoco el Caseiro; los kits, los libros y lo que come se guardan igual.
        assertFalse(Culinaria.guarda(940, cocinero, r, null, cocinero = Culinaria.Cocinero(20, 5, 1)))
        assertTrue(Culinaria.guarda(12125, conPortatil, r, null, cocinero = yo))
        assertTrue(Culinaria.guarda(7472, conPortatil, r, null, cocinero = yo))
        assertEquals(listOf(12041), Culinaria.cocinables(cocinero, r, null, yo).map { it.comida })
    }

    @Test fun laListaYLaEleccionComoElCliente() {
        val lista = ServidorFalso.variable(Culinaria.ZC_LISTA, Escritor(10).u16(1).u32(12041).u32(12046).bytes())
        assertEquals(1 to listOf(12041, 12046), Culinaria.leerLista(lista))
        val b = Culinaria.elegir(12041)
        val l = Lector(b)
        assertEquals(listOf(0x025b, 1), listOf(l.u16(), l.u16())); assertEquals(12041L, l.u32())
        // Cancelar: −1, como el cliente al cerrar la lista.
        assertEquals(0xFFFFFFFFL, Lector(Culinaria.elegir(-1), 4).u32())
    }

    // ── La sesión ────────────────────────────────────────────────────────────────────────────────

    private val red = RedFalsa()
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun enviados(id: Int) = red.enviados.map { it.second }.filter { Lector(it).u16() == id }
    /** Los índices de la mochila que usó (CZ_USE_ITEM2). */
    private fun usados() = enviados(0x0439).map { Lector(it, 2).u16() }
    private fun elegidos() = enviados(Culinaria.CZ_ELEGIR).map { Lector(it, 4).u32() }

    private fun normal(vararg o: Triple<Int, Int, Int>): ByteArray {
        val e = Escritor(1 + 34 * o.size).u8(0)
        o.forEach { (i, id, n) -> e.u16(i).u32(id.toLong()).u8(3).u16(n).u32(0).u32(0).u32(0).u32(0).u32(0).u32(0).u8(0) }
        return ServidorFalso.variable(Id.ZC_SPLIT_ITEMLIST_NORMAL, e.bytes())
    }
    private fun usado(indice: Int, id: Int, quedan: Int) =
        ServidorFalso.fijo(Id.ZC_USE_ITEM_ACK2, Escritor(13).u16(indice).u32(id.toLong()).u32(aid).u16(quedan).u8(1).bytes())
    private fun efecto(efst: Int) = ServidorFalso.fijo(406, Escritor(7).u16(efst).u32(aid).u8(1).bytes())
    private fun borrado(indice: Int, n: Int) = ServidorFalso.fijo(Id.ZC_DELETE_ITEM_FROM_BODY, Escritor(6).u16(0).u16(indice).u16(n).bytes())
    private fun recogido(indice: Int, id: Int, n: Int): ByteArray {
        val e = Escritor(70).u16(Id.ZC_ITEM_PICKUP_ACK8).u16(indice).u16(n).u32(id.toLong()).u8(1).u8(0)
            .u32(0).u32(0).u32(0).u32(0).u32(0).u8(3).u8(0).u32(0).u16(0)
        repeat(5) { e.u16(0).u16(0).u8(0) }
        return e.u8(0).u16(0).u8(0).u8(0).bytes()
    }

    private fun entrar() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Cocinero", 90, 0, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        llega(ServidorFalso.estado(0, Atributos(60, 30, 30, 1, 40, 10)), ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":true}"""))
        sesion.culinaria = Culinaria.Config(setOf("str", "agi", "vit", "dex"), datos.recetas) { datos.objeto(it)?.nombrePt ?: "objeto $it" }
    }

    @Test fun laSesionComeLoQueLeFaltaYCocinaConLoQueLleva() {
        entrar()
        // Kit Caseiro, el Livro 1, lo de las Pernas de Gafanhoto Fritas, un Chá (INT: no lo usa) y dos Sopas (AGI +1).
        llega(normal(Triple(2, 12126, 1), Triple(3, 7472, 1), Triple(4, 940, 5), Triple(5, 7031, 1), Triple(6, 7457, 1),
            Triple(7, 12046, 1), Triple(8, 12056, 2)))
        // Antes del minuto de red estable, nada.
        vivo(30_000)
        assertTrue(usados().isEmpty())
        vivo(40_000)
        // Come la Sopa (AGI); el Chá no.
        assertEquals(listOf(8), usados())
        llega(usado(8, 12056, 1), efecto(242))
        pasar(4_000)
        assertEquals(1, sesion.cocina.comidas)
        // Después usa el kit (42 % con el Caseiro) y, con la lista, elige las Pernas de Gafanhoto Fritas.
        assertEquals(listOf(8, 2), usados())
        llega(usado(2, 12126, 0))
        llega(ServidorFalso.variable(Culinaria.ZC_LISTA, Escritor(6).u16(1).u32(12041).bytes()))
        assertEquals(listOf(12041L), elegidos())
        // Salió: se van los ingredientes y llega la comida.
        llega(borrado(4, 5), borrado(5, 1), borrado(6, 1), recogido(9, 12041, 1))
        pasar(2_000)
        assertNull(sesion.cocina.cocinando)
        assertEquals(1, sesion.cocina.salieron); assertEquals(1, sesion.cocina.intentos)
        assertEquals("salió", sesion.cocina.ultimo?.porque)
        // Y se la come (FOR, sin su efecto puesto).
        pasar(4_000)
        assertEquals(listOf(8, 2, 9), usados())
        val t = assertNotNull(sesion.cocina.texto(reloj) { datos.objeto(it)?.nombrePt ?: "?" })
        assertTrue("comió 1" in t && "cocinó 1 de 1" in t && "Pernas de Gafanhoto Fritas, salió" in t, t)
    }

    @Test fun laSesionNoInsisteSiSeQuemaOLaRecetaNoEstaEnLaLista() {
        entrar()
        llega(normal(Triple(2, 12126, 3), Triple(3, 7472, 1), Triple(4, 940, 15), Triple(5, 7031, 3), Triple(6, 7457, 3)))
        vivo(60_000)
        assertEquals(listOf(2), usados())
        llega(usado(2, 12126, 2), ServidorFalso.variable(Culinaria.ZC_LISTA, Escritor(6).u16(1).u32(12041).bytes()))
        // Se quemó: los ingredientes se van y no llega nada.
        llega(borrado(4, 5), borrado(5, 1), borrado(6, 1))
        pasar(6_000)
        assertEquals("se quemó", sesion.cocina.ultimo?.porque); assertEquals(0, sesion.cocina.salieron)
        // A los 30 s del primer kit, otra vez; esta vez la lista no la trae: cancela (−1) y no cocina en 1 h.
        vivo(20_000); pasar(4_000)
        assertEquals(listOf(2, 2), usados())
        llega(usado(2, 12126, 1), ServidorFalso.variable(Culinaria.ZC_LISTA, Escritor(6).u16(1).u32(12046).bytes()))
        assertEquals(listOf(12041L, 0xFFFFFFFFL), elegidos())
        assertTrue(sesion.cocina.ultimo!!.porque.startsWith("no estaba en la lista"))
        vivo(600_000)
        assertEquals(listOf(2, 2), usados())
        // Si la comida no pone su efecto, no se come todas: espera 30 min.
        llega(normal(Triple(7, 12056, 3)))
        vivo(10_000)
        assertEquals(listOf(2, 2, 7), usados())
        vivo(30_000)
        assertEquals(listOf(2, 2, 7), usados())
        assertTrue(sesion.cocina.noAhora.containsKey(12056))
    }

    @Test fun sinRespuestaDelJuegoCadaIntentoEsperaElTriple() {
        // v1.211: el kit se gasta al abrir la lista; si la lista no llega, antes volvía a probar cada 10 min (un kit cada vez).
        entrar()
        llega(normal(Triple(2, 12126, 5), Triple(3, 7472, 1), Triple(4, 940, 25), Triple(5, 7031, 5), Triple(6, 7457, 5)))
        vivo(60_000)
        assertEquals(listOf(2), usados())
        vivo(20_000)
        assertEquals("no llegó la lista de recetas", sesion.cocina.ultimo?.porque)
        // 10 min sin cocinar; después, otra vez.
        vivo(600_000)
        assertEquals(listOf(2, 2), usados())
        vivo(20_000)
        assertEquals(2, sesion.cocina.seguidasSinResultado)
        // Ahora 30 min: a los 20 todavía no.
        vivo(1_200_000)
        assertEquals(listOf(2, 2), usados())
        var n = 0
        while (usados().size < 3 && n++ < 700) { if (n % 10 == 0) llega(ServidorFalso.pingLive()); pasar(1_000) }
        assertEquals(listOf(2, 2, 2), usados())
        // A los 30 min del 2.º fallo (que fue unos 17 s antes de los 20 min de arriba): unos 9 min 43 s después.
        assertTrue(n in 560..600, "esperó $n s")
        // Si sale, vuelve a contar desde cero.
        llega(usado(2, 12126, 2), ServidorFalso.variable(Culinaria.ZC_LISTA, Escritor(6).u16(1).u32(12041).bytes()))
        llega(borrado(4, 5), borrado(5, 1), borrado(6, 1), recogido(9, 12041, 1))
        pasar(2_000)
        assertEquals("salió", sesion.cocina.ultimo?.porque)
        assertEquals(0, sesion.cocina.seguidasSinResultado)
    }

    @Test fun sinLaCulinariaOConElBotApagadoNoHaceNada() {
        entrar()
        sesion.culinaria = null
        llega(normal(Triple(8, 12056, 2)))
        vivo(70_000)
        assertTrue(usados().isEmpty())
        sesion.culinaria = Culinaria.Config(null, datos.recetas)
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":false}"""))
        vivo(10_000)
        assertTrue(usados().isEmpty())
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":true}"""))
        vivo(10_000)
        assertEquals(listOf(8), usados())
    }
}
