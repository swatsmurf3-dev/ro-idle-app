package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.219: las builds oficiales de la wiki de diciembre (de 27 a 33) y las armas del Éden como las trae el motor 271: los cajados
 * dan ATK mágico +15 % (no el fijo), el diccionario, las dagas y la shuriken no traen ATK mágico, y entra la Lanza del Edén I.
 */
class BuildsOficialesV219Test {
    private val d = DatosDelJuego.delRecurso()
    private fun build(id: String) = d.builds.first { it.id == id }
    private val oficiales = BuildsOficiales.leer(
        JSONObject(javaClass.getResourceAsStream("/roidle/nucleo/juego.json")!!.bufferedReader().readText()).optJSONArray("buildsOficiales"))

    @Test fun `la wiki trae 33 builds y la de adaga del Arruaceiro ya no esta`() {
        assertEquals(33, oficiales.size, oficiales.joinToString { it.id })
        val ids = oficiales.map { it.id }.toSet()
        assertTrue(ids.containsAll(setOf("Assassin_Cross/duas-adagas", "Gunslinger/granadeiro", "Ninja/arremesso", "Rogue/ataque-duplo",
            "Sniper/arco", "Supernovice/magia", "Wizard/conjuracao")), ids.toString())
        assertFalse("Rogue/adaga-critico" in ids)
        // Cada una con sus fases y arma en cada una (menos la línea del Taekwon, que empieza peleando sin arma).
        for (o in oficiales) {
            assertTrue(o.fases.isNotEmpty(), o.id)
            if (o.clase !in setOf("Star_Gladiator", "Soul_Linker"))
                assertTrue(o.fases.all { f -> f.piezas.any { it.ranura == RanuraDeBuild.ARMA } }, o.id)
        }
        // Los textos de la wiki, en español.
        val textos = oficiales.flatMap { o -> o.fases.flatMap { f -> f.piezas.map { it.porque } + f.cartas.map { it.porque } } + o.nombre }
        for (portugues in listOf("Início", "mesmas", "mesmos", "comezando", "Lanzamiento Rápida"))
            assertTrue(textos.none { portugues in it }, "$portugues: " + textos.filter { portugues in it }.take(3))
    }

    @Test fun `el Arruaceiro, el Super Aprendiz mago y el Ninja de arremesso van a su oficial nueva`() {
        assertEquals("Rogue/ataque-duplo", build("arruaceiro-farm").buildOficial)
        assertEquals("Rogue/ataque-duplo", build("arruaceiro-arco").buildOficial)
        // Antes, por el prefijo, el mago caía en la de adaga y el de arremesso en la mágica.
        assertEquals("Supernovice/magia", build("superaprendiz-mago").buildOficial)
        assertEquals("Supernovice/adaga", build("superaprendiz").buildOficial)
        assertEquals("Ninja/arremesso", build("ninja-arremesso").buildOficial)
        assertEquals("Ninja/magico", build("ninja-magico").buildOficial)
        assertTrue(listOf("arruaceiro-farm", "superaprendiz-mago", "ninja-arremesso").all { build(it).equipoCompleto.size == 3 })
    }

    @Test fun `los bonos de la wiki llegan a los objetos nuevos y los del Eden quedan como los da el motor`() {
        assertEquals(mapOf("des" to 2, "matk%" to 3), d.objeto(2701)?.bonus)
        assertEquals(mapOf("hp" to 400), d.objeto(4012)?.bonus)
        // La herramienta de las builds ya no le borra el bono a lo que la wiki no lista (la armadura del Éden, del motor).
        assertEquals(500, d.objeto(15031)?.bonus?.get("hp")); assertEquals(1, d.objeto(15031)?.bonus?.get("int"))
    }

    @Test fun `los cajados del Eden dan ATK magico +15 por ciento y entre cajados decide la INT`() {
        val cajados = mapOf(1650 to 2, 1651 to 3, 1658 to 4, 1699 to 3, 26100 to 4, 26101 to 5)
        for ((id, int) in cajados) {
            val o = d.objeto(id)!!
            assertEquals(15, o.bonus["matk%"], o.nombre); assertNull(o.bonus["matk"], o.nombre); assertEquals(int, o.bonus["int"], o.nombre)
        }
        // Las colas de zorro también dan DEX.
        assertEquals(5, d.objeto(26101)?.bonus?.get("des"))
        // El diccionario, las dagas y la shuriken del Éden: sin ATK mágico.
        for (id in listOf(1583, 13050, 13051, 13066, 13310)) {
            val o = d.objeto(id)!!
            assertNull(o.bonus["matk"], o.nombre); assertNull(o.bonus["matk%"], o.nombre)
        }
        // Con 200 de ATK mágico de atributos, el Bastón de la tienda y el del Éden suman lo mismo (+30): ya no gana siempre el del Éden.
        assertEquals(30.0, DirectorDeEquipo.magiaDeArma(d.objeto(1601), 200))
        assertEquals(30.0, DirectorDeEquipo.magiaDeArma(d.objeto(1650), 200))
        assertEquals(0.0, DirectorDeEquipo.magiaDeArma(d.objeto(1583), 200))
        // Solo una carta da ATK mágico fijo.
        assertEquals(listOf(4452), d.objetos.filter { (it.bonus["matk"] ?: 0) != 0 }.map { it.id })
    }

    @Test fun `la Lanza del Eden I es de dos manos, del Eden y no se compra`() {
        val lanza = d.objeto(9000001)!!
        val e = lanza.equipo!!
        assertEquals("2hSpear", e.armaTipo); assertEquals(165, e.atk); assertEquals(60, e.nivelMinimo)
        assertTrue(e.clases.containsAll(listOf("Swordman", "Knight", "Crusader")), e.clases.toString())
        assertTrue(DirectorDeEquipo.esDelEden(lanza)); assertFalse(e.refinable)
        assertNull(AsesorDeEquipo.dondeComprar(lanza.id, d))
    }
}
