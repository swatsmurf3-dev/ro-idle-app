package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.251: el español de las guías. Las 14 guías de la comunidad que la app todavía muestra y el equipo completo de las oficiales
 * traían restos del traductor automático («usted apaña menos», «deixe-el regenerar», «FOR +2», «Louva-a-Dios», «solo vale se
 * aparecer») y datos que ya no son ciertos: el conjunto Angelical «al 30 % de monstruos débiles», el Tubo de ensayo «sin fuente», las
 * dos dagas «sin efecto en combate», el Homúnculo «sin habilidades», la Maestría de Ninja «que sube el daño mágico».
 */
class GuiasEnEspanolV251Test {
    private val d = DatosDelJuego.delRecurso()
    private fun build(id: String) = d.builds.first { it.id == id }

    /** Todo lo que se lee de una guía (y de su parte trascendida). */
    private fun textos(b: Build): List<String> = buildList {
        add(b.nombre); add(b.resumen); addAll(b.cuidados); addAll(b.porque); addAll(b.calculos)
        b.equipo.forEach { add(it.nombre); add(it.porque) }
        b.cartas.forEach { add(it.porque) }
        b.equipoCompleto.forEach { f -> add(f.nombre); f.piezas.forEach { add(it.porque) }; f.cartas.forEach { add(it.porque) } }
        b.trascendida?.let { addAll(textos(it)) }
    }

    @Test fun `ninguna guia trae restos del portugues`() {
        val quedan = d.builds.flatMap { b ->
            textos(b).mapNotNull { t -> PORTUGUES.find(t)?.let { "${b.id}: «${it.value}» en «${t.take(90)}»" } }
        }
        assertTrue(quedan.isEmpty(), quedan.take(10).joinToString("\n"))
    }

    @Test fun `el conjunto Angelical como cae hoy`() {
        // Cada pieza, del mini jefe que la suelta al 10 % (la chance de la wiki, que en la Guarida ya viene a la mitad).
        val piezas = mapOf(2116 to 1090, 2355 to 1093, 5125 to 1089, 2420 to 1088, 2521 to 1092)
        val sa = build("superaprendiz")
        for ((pieza, mob) in piezas) {
            val m = d.monstruos.getValue(mob)
            assertEquals(1000, m.dropsWiki.first { it.first == pieza }.second, "${d.objeto(pieza)?.nombre} de ${m.nombre}")
            assertTrue(m.nombre in sa.porque[1], "${m.nombre} en «${sa.porque[1]}»")
            // Y solo viven en la Guarida de los Jefes I, que abre al 30.
            assertEquals(setOf("pay_d03_i"), d.mapas.filterValues { i -> i.spawn.any { it.first == mob } }.keys, m.nombre)
        }
        assertEquals(30, d.mapas.getValue("pay_d03_i").abre)
        assertTrue("10 %" in sa.porque[1] && "Guarida de los Jefes I" in sa.porque[1], sa.porque[1])
        assertTrue("abre al nivel 30" in sa.equipo[0].porque, sa.equipo[0].porque)
        // Solo para Principiante y Superprincipiante, y con las cinco: HP +900 y SP +100.
        assertTrue(piezas.keys.all { d.objeto(it)?.equipo?.clases == listOf("Novice", "SuperNovice") })
        assertTrue("HP +900 y SP +100" in sa.resumen, sa.resumen)
        assertTrue(d.builds.none { b -> textos(b).any { "30% de drop" in it || "cae fácil" in it || "drop fácil" in it } })
    }

    @Test fun `el Pure Potter con lo que da el juego`() {
        val potter = build("alquimista-potter")
        // DEX y LUK a 99 entran en los puntos del nivel 99 (antes la guía decía que no y dejaba LUK en 98).
        val fin = potter.fases.last().objetivo
        assertEquals(Atributos(1, 1, 9, 1, 99, 99), fin)
        val total = d.puntosPorNivel.take(100).sum()
        val hasta99 = (1 until 99).sumOf { SeguirBuild.costo(it) }
        assertEquals(1273, total); assertEquals(628, hasta99)
        assertTrue(fin.lista().sumOf { v -> (1 until v).sumOf { SeguirBuild.costo(it) } } <= total)
        assertTrue("1.256 de los 1.273" in potter.porque[3], potter.porque[3])
        // El Tubo de ensayo vacío se vende (3 z en el Mercader de Herramientas de Geffen): la Poción blanca condensada se puede hacer.
        val tubo = d.objeto(1092)!!
        assertEquals(3, tubo.precioCompra)
        assertTrue(tubo.tiendas.any { it.startsWith("Mercader de Herramientas") && "Geffen" in it }, tubo.tiendas.toString())
        assertTrue(potter.cuidados.any { "Tubo de ensayo vacío" in it && "Mercader de Herramientas del interior de Geffen" in it }, potter.cuidados.toString())
        assertTrue(textos(potter).none { "bloqueada" in it || "no tiene fuente" in it || "Tubo de Ensaio" in it })
        // Lo demás que cita, como está en los datos: la hierba roja vale más que la poción, la azul la vende el NPC a 50.
        assertEquals(9, d.objeto(507)!!.ventaNpc); assertEquals(7, d.objeto(501)!!.ventaNpc); assertEquals(50, d.objeto(505)!!.precioCompra)
        assertEquals(100_000, d.objeto(7144)!!.precioCompra); assertEquals(240_000, d.objeto(7133)!!.precioCompra); assertEquals(8, d.objeto(7134)!!.precioCompra)
    }

    @Test fun `lo que cambio en el motor del juego`() {
        // Las dos dagas: el motor tiene Maestría de Mano Derecha/Izquierda (50 % y 30 %, +10 % por nivel); ya no «sin efecto en combate».
        val katar = textos(build("assassino-katar"))
        assertTrue(katar.none { "NO funciona" in it || "Sin efecto en combate" in it }, katar.toString())
        assertTrue(build("assassino-katar").porque[0].let { "50 %" in it && "30 %" in it }, build("assassino-katar").porque[0])
        // La Maestría de Ninja solo recupera SP.
        assertTrue(build("ninja-magico").porque.none { "Maestría de Ninja aumenta el daño" in it })
        assertTrue(build("ninja-magico").porque.any { "Maestría de Ninja recupera SP" in it })
        // El Homúnculo usa sus habilidades; el carrito se alquila en la Kafra.
        assertTrue(textos(build("alquimista-homunculus")).none { "Sin skills" in it || "sin las skills" in it.lowercase() || "liberadas" in it })
        assertTrue(build("ferreiro-carrinho").cuidados.any { "se alquila en la Kafra" in it })
    }

    @Test fun `el equipo completo de las oficiales`() {
        // Todos los textos de las builds oficiales (herramientas/equipo-de-builds.py), también los de las que hoy ninguna guía usa.
        val oficiales = ArrayList<String>()
        fun junta(x: Any?, clave: String?) {
            when (x) {
                is String -> if (clave != "id" && clave != "classe") oficiales += x
                is JSONArray -> for (i in 0 until x.length()) junta(x.get(i), null)
                is JSONObject -> for (k in x.keys()) junta(x.get(k), k)
            }
        }
        junta(JSONObject(javaClass.getResourceAsStream("/roidle/nucleo/juego.json")!!.readBytes().toString(Charsets.UTF_8)).getJSONArray("buildsOficiales"), null)
        assertTrue(oficiales.size > 1000, "${oficiales.size}")
        val quedan = oficiales.filter { PORTUGUES.containsMatchIn(it) || ATRIBUTO_VIEJO.containsMatchIn(it) }
        assertTrue(quedan.isEmpty(), quedan.take(5).joinToString("\n"))
        assertTrue("FUE +2. El Tarou vive en las alcantarillas de Prontera." in oficiales)
        assertTrue(oficiales.any { it.startsWith("Se vende en tienda y tiene 1 ranura: ponle una segunda Carta Kukre. Si todavía tienes el Broche") })
        // Y lo que se ve en las guías: la carta del Mantis, con su nombre del juego.
        assertTrue(d.builds.none { b -> textos(b).any { "Louva-a-Dios" in it } })
        assertTrue(textos(build("cavaleiro-tyr")).any { "Carta Mantis (FUE +3)" in it })
    }

    @Test fun `los atributos como los abrevia el juego en espanol`() {
        // Su catálogo: FOR y STR → FUE, DEX → DES, SOR y LUK → SUE; los mismos de la pantalla de la build.
        assertEquals(listOf("FUE", "AGI", "VIT", "INT", "DES", "SUE"), Atributos.NOMBRES_DEL_JUEGO)
        val quedan = d.builds.flatMap { b -> textos(b).filter { ATRIBUTO_VIEJO.containsMatchIn(it) }.map { "${b.id}: $it" } }
        assertTrue(quedan.isEmpty(), quedan.take(5).joinToString("\n"))
        val n = NombresDelJuego(emptyMap(), emptyMap())
        assertEquals("FUE/AGI, DES +3 y SUE 99; la DESTREZA y SM_STR quedan", n.corregir("STR/AGI, DEX +3 y LUK 99; la DESTREZA y SM_STR quedan"))
        assertEquals("FUE +2 · SUE +2", n.corregir("FOR +2 · SOR +2"))
        // Lo que escribe la app: los bonos de las piezas, las comidas y las runas.
        assertEquals("DES +2", EquipoDeBuild.bonosTexto(d.objeto(2604)))
        assertTrue("SUE +2" in EquipoDeBuild.bonosTexto(d.objeto(2608)), EquipoDeBuild.bonosTexto(d.objeto(2608)))
        assertEquals("+1 FUE", Culinaria.COMIDAS.getValue(12041).texto); assertEquals("+5 DES", Culinaria.COMIDAS.getValue(12065).texto)
        assertEquals("SUE +2", Runas.texto(Runa(8, 2, 1)))
    }

    @Test fun `las tiendas del Mercader no son la clase`() {
        val n = NombresDelJuego(emptyMap(), mapOf(5 to "Comerciante"))
        assertEquals("lo vende el Mercader de Herramientas de Geffen", n.corregir("lo vende el Mercader de Herramientas de Geffen"))
        assertEquals("el Mercader de Flechas y el Mercader Sepulcral", n.corregir("el Mercader de Flechas y el Mercader Sepulcral"))
        assertEquals("las habilidades de Comerciante", n.corregir("las habilidades de Mercader"))
    }

    private companion object {
        /** Las abreviaturas de los atributos en inglés o en portugués (el juego en español: FUE, DES, SUE). */
        val ATRIBUTO_VIEJO = Regex("(?<![\\p{L}\\p{N}_])(STR|FOR|DEX|LUK|SOR)(?![\\p{L}\\p{N}_])")

        /** Palabras y giros que el traductor dejaba en portugués o rotos. */
        val PORTUGUES = Regex(
            "(?U)\\b(usted|você|coisa|poña|ponha|usa-las|usa-el|usa-la|usa-lo|usar-lo|deixe|deixe-el|aguentar|aguenta|rendem|forem|puxar|apanha|" +
                "chega|chegar|manter|mantém|voltou|voltando|estava|demales|ficou|intera|espazo|úteis|faza|achar|prejuízo|custarian|soman|" +
                "comezo|Lutador|alugado|aluguel|Vasilha|Ensaio|trava|trocan|rosto|poupar|diante|trecho|puder|dropa|dropam|então|também|" +
                "Louva-a-Dios|la la|logo cedo|se aparecer|el bonificación|Un ranura|FOR [+]\\d|SOR [+]\\d)\\b"
        )
    }
}
