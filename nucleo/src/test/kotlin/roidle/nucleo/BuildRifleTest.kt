package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** La build de rifle rehecha con el motor de combate del juego (26-nov-2026). */
class BuildRifleTest {
    private val datos = DatosDelJuego.delRecurso()
    private val rifle = datos.builds.first { it.id == "justiceiro-rifle" }

    @Test fun dexPrimeroIntALaMitadYAgiBajaHastaEl70() {
        assertTrue("Rifle" in rifle.nombre && "recomendado" in rifle.nombre)
        for (nivel in listOf(25, 39, 55, 70, 85, 99)) {
            val o = assertNotNull(rifle.fase(nivel)).objetivo
            assertTrue(o.dex >= maxOf(o.int, o.agi, o.vit, o.str, o.luk), "nivel $nivel: la DEX manda")
            assertEquals(1, o.str); assertEquals(1, o.luk)
            if (nivel <= 70) { assertEquals(1, o.agi, "nivel $nivel"); assertTrue(o.int in (nivel / 4)..(nivel * 3 / 5), "nivel $nivel: INT ${o.int}") }
            else assertEquals(30, o.agi)
        }
        assertEquals(99, rifle.fase(85)!!.objetivo.dex)
        // La lista de equipo: Ciclone de tienda antes del 70 y Carabina desde el 70.
        assertTrue(rifle.equipo.any { 13151 in it.objetos } && rifle.equipo.any { 13165 in it.objetos })
        assertTrue(LecturaCombate.armasPreferidas(rifle, false).contains("Rifle"))
    }

    @Test fun aprendeRastrearElObjetivoAntesDeLasPasivasYNadaDeRevolverHastaElFinal() {
        val niveles = mutableMapOf(1 to 9, 500 to 0, 504 to 0, 506 to 0, 509 to 0, 510 to 0, 511 to 0, 512 to 0, 514 to 0, 515 to 0, 516 to 0, 517 to 0)
        val orden = ArrayList<Int>()
        repeat(80) {
            val h = SeguirBuild.siguienteHabilidad(rifle, niveles) ?: return@repeat
            niveles[h.id] = niveles.getValue(h.id) + 1
            orden += h.id
        }
        // Ataque Concentrado 5, luego Rastrear el Objetivo a 10 antes de terminar las pasivas.
        assertEquals(List(5) { 509 } + List(10) { 512 }, orden.take(15))
        // Las habilidades de revólver solo después de todo lo que sirve con rifle (41 puntos).
        val primeraDeRevolver = orden.indexOfFirst { it in setOf(511, 515, 516, 517, 504) }
        assertEquals(41, primeraDeRevolver)
        assertEquals(67, orden.size) // cabe en los 69 puntos de la clase 70
    }

    @Test fun stravlineNoSubeMasAgiConLaBuildDeRifle() {
        // Hoy: AGI 52 / DEX 61 / INT 5. Con la build de rifle, los puntos nuevos van a INT y DEX, nunca a AGI.
        val hoy = Atributos(1, 52, 1, 5, 61, 1)
        val elegido = SeguirBuild.siguienteAtributo(rifle, 56, hoy, 10)
        assertTrue(elegido != null && elegido != 1, "subiría ${elegido?.let { Atributos.NOMBRES[it] }}")
        assertEquals(3, elegido) // INT es la que más le falta en proporción
    }

    @Test fun aumentarPrecisionSeEnciendeSolaConMonedas() {
        fun perfil(hab: Map<Int, Int>) = PerfilDeCombate("Stravline", 24, 70, Atributos(1, 1, 3, 35, 96, 1), 2400, "Rifle", hab)
        fun justiceiro(p: PerfilDeCombate) = ConfigDeRol.aplicar(JSONObject(), p, Rol.DISTANCIA, true, true, null, false).getJSONObject("justiceiro")
        val conTodo = justiceiro(perfil(mapOf(509 to 10, 512 to 10, 510 to 10, 500 to 5, 506 to 1)))
        assertTrue(conTodo.getBoolean("caraOuCoroa")); assertTrue(conTodo.getBoolean("aumentarPrecisao")); assertEquals(4, conTodo.getInt("moedasMinimas"))
        // Con Cara o Cruz por debajo de 4 no hay monedas: se queda apagada.
        val sinMonedas = justiceiro(perfil(mapOf(509 to 10, 512 to 10, 510 to 10, 500 to 3, 506 to 1)))
        assertFalse(sinMonedas.getBoolean("aumentarPrecisao")); assertFalse(sinMonedas.getBoolean("caraOuCoroa"))
        // Si el Ataque Triple gasta las monedas, Aumentar Precisión no compite con él.
        val triple = PerfilDeCombate("Stravline", 24, 70, Atributos(1, 1, 3, 35, 96, 1), 2400, "Revolver", mapOf(500 to 5, 506 to 1, 510 to 10, 511 to 10, 502 to 1), ataquesDelJuego = setOf(502))
        val j = ConfigDeRol.aplicar(JSONObject(), triple, Rol.DISTANCIA, true, true, null, false).getJSONObject("justiceiro")
        assertTrue(j.getBoolean("caraOuCoroa")); assertFalse(j.getBoolean("aumentarPrecisao"))
        // Los cuatro interruptores siempre van como verdadero o falso (el servidor rechaza la config si falta uno).
        for (k in listOf("aumentarPrecisao", "panico", "resistenciaFinal", "ataqueGatling")) assertTrue(conTodo.opt(k) is Boolean, k)
        assertEquals("se mantiene sola con Cara o Cruz 4 o más", CatalogoDeApoyo.porQueNoVa(506))
    }
}

/**
 * Las builds del Pistolero (hechas con el motor, punto por punto) no piden en una fase más puntos de los que hay a ese
 * nivel, contando lo ya gastado en fases anteriores. (Las de la wiki dan metas proporcionales que no caben: la app las
 * sigue en proporción, y eso está bien.)
 */
class BuildsAlcanzanTest {
    private fun puntosAlNivel(n: Int): Int = 48 + (1 until n).sumOf { (it + 15) / 5 }
    private fun gastado(a: List<Int>) = a.sumOf { v -> (1 until v).sumOf { SeguirBuild.costo(it) } }

    @Test fun cadaFaseCabeConLoYaGastado() {
        val malas = ArrayList<String>()
        for (b in DatosDelJuego.delRecurso().builds.filter { it.id.startsWith("justiceiro") }) {
            var max = List(6) { 1 }
            for (f in b.fases.sortedBy { it.desde }) {
                max = max.zip(f.objetivo.lista()) { x, y -> maxOf(x, y) }
                val pide = gastado(max); val hay = puntosAlNivel(f.hasta)
                if (pide > hay) malas += "${b.id} ${f.desde}–${f.hasta}: pide $pide, hay $hay"
            }
        }
        assertTrue(malas.isEmpty(), malas.joinToString("\n"))
    }
}
