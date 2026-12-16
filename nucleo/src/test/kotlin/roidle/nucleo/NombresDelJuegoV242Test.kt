package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * v1.242: lo que escribe la app con los nombres del juego en español. Las notas de combate y de buffs (Maestrias, Buffs, Actuaciones,
 * la tabla de apoyo) y los textos de las guías, que decían «Maestría en Espada», «Grito de Guerra», «Ráfaga de Flechas»,
 * «Tirachinas» u «Odalisca»: las guías se corrigen al cargarlas ([NombresDelJuego]); las notas se escriben ya con el nombre del juego.
 */
class NombresDelJuegoV242Test {
    private val d = DatosDelJuego.delRecurso()
    private val j = JSONObject(javaClass.getResourceAsStream("/roidle/nucleo/juego.json")!!.readBytes().toString(Charsets.UTF_8))
    private val oficial: Map<Int, String> = j.getJSONObject("nombresHabilidades").let { m -> m.keys().asSequence().associate { it.toInt() to m.getString(it) } }
    private val clases: Map<Int, String> = d.clases.values.associate { it.job to it.nombreEs }
    private val nombres = NombresDelJuego(oficial, clases) { d.monstruos[it]?.nombre }

    @Test fun `la tabla del juego trae todas las habilidades`() {
        // Las que el juego en español deja como en portugués también (v1.242): «Curar», «Kyrie Eleison», «Medicar».
        assertEquals(539, oficial.size)
        assertEquals("Medicar", oficial[35]); assertEquals("Kyrie Eleison", oficial[73]); assertEquals("Disparo Doble", oficial[46])
        assertEquals("Bailarina", clases[20]); assertEquals("Cruzado", clases[14]); assertEquals("Principiante T.", clases[4001])
    }

    @Test fun `las notas de combate y de buffs con el nombre del juego`() {
        for ((id, n) in Maestrias.NOMBRES) assertEquals(oficial[id], n, "Maestrias.NOMBRES[$id]")
        for ((id, n) in Actuaciones.NOMBRES) assertEquals(oficial[id], n, "Actuaciones.NOMBRES[$id]")
        for ((id, h) in CatalogoDeApoyo.TABLA) assertEquals(oficial[id], h.nombre, "CatalogoDeApoyo.TABLA[$id]")
        val yo = Luchador.armar(60, Atributos(60, 50, 30, 1, 30, 1), 6000, emptyMap(), listOf(EnMochila(1, 1101, 5, 1, 0x02, 0)), d, "Knight", sumarEquipo = true)
        assertEquals("1hSword", yo.armaTipo)
        val notas = Maestrias.aplicar(yo, mapOf(Maestrias.MAESTRIA_ESPADA to 10, Maestrias.GRITO_DE_GUERRA to 5), setOf(Maestrias.GRITO_DE_GUERRA)).notasHabilidades
        assertTrue("Maestría de Espada +40 ATQ" in notas, notas.toString())
        assertTrue("Rugido de Batalla +4 FUE" in notas, notas.toString())
        val (_, nota) = Actuaciones.cancion(yo, Actuaciones.DANCA_CIGANA, 10, Atributos(1, 1, 1, 50, 1, 1), 10)!!
        assertTrue(nota.startsWith("Servicio para Ti: SP +"), nota)
        assertEquals("Mejorar Concentración", Buffs.nombre(Buffs.CONCENTRACION))
    }

    @Test fun `un texto de guia con los nombres del juego`() {
        assertEquals("Bailarina — Híbrida (látigo, Flecha Honda 1 y danzas)", nombres.corregir("Odalisca — Híbrida (látigo, Tirachinas 1 y danzas)"))
        // El artículo sigue al nombre nuevo; a los verbos el juego no les pone.
        assertEquals("DES/AGI como arquero para el Ataque Musical.", nombres.corregir("DEX/AGI como arquero para la Flecha Melódica."))
        assertEquals("La Guardia solo funciona con escudo.", nombres.corregir("El Bloqueo solo funciona con escudo."))
        assertEquals("Más VIT para aguantar el costo de vida de la Gran Cruz.", nombres.corregir("Más VIT para aguantar el costo de vida del Crux Magnum."))
        assertEquals("Al ser atacado, liga Mejorar Concentración solo.", nombres.corregir("Al ser atacado, liga el Concentrar solo."))
        assertEquals("la arquera depende de Robar Moneda.", nombres.corregir("la arquera depende del Afanar."))
        // Lo que ya está con el nombre del juego no cambia (tampoco el pedazo de adentro: «Recuperación de SP»).
        assertEquals("Aumentar Recuperación de SP 10 y Ráfaga de Adrenalina", nombres.corregir("Aumentar Recuperación de SP 10 y Ráfaga de Adrenalina"))
        assertEquals("la sostiene Aumentar Recuperación de SP 10", nombres.corregir("la sostiene la Recuperación de SP 10"))
        assertEquals("Maestría de Caballería y Montar Peco Peco", nombres.corregir("Pericia en Montura y Montura"))
        assertEquals("Un Hechicero de nivel 80; del Principiante T., la 1ª clase T", nombres.corregir("Un Bruxo de nivel 80; del Aprendiz T, la 1ª clase T"))
        // Las clases en portugués que también son otra cosa quedan: el Mestre del cambio de clase, monstruos como el Orc Arqueiro.
        assertEquals("Con el Mestre; Orc Arqueiro", nombres.corregir("Con el Mestre; Orc Arqueiro"))
        // «Ráfaga» es la de la build: el Disparo Doble del Arquero, la Secuencia Frenética del Pistolero; sin ninguna de las dos, queda.
        assertEquals("con el Disparo Doble 10", nombres.corregir("con la Ráfaga 10", setOf(46)))
        assertEquals("con la Secuencia Frenética 10", nombres.corregir("con la Ráfaga 10", setOf(515)))
        assertEquals("con la Ráfaga 10", nombres.corregir("con la Ráfaga 10"))
        assertEquals(listOf(NombresDelJuego.Cambio("la", "Flecha Melódica", "Ataque Musical")), nombres.cambios("para la Flecha Melódica"))
        // Las listas con barra, sin repetir lo que tienen en común.
        assertEquals("Dotar Brasa/Tsunami/Tornado/Terremoto cambian el elemento del arma",
            nombres.corregir("Encantar con Llama/Escarcha/Vendaval/Terremoto cambian el elemento del arma"))
        assertEquals("Nunca invista en Maestría de Mano Derecha/Izquierda.", nombres.corregir("Nunca invista en Pericia con Mano Derecha/Izquierda."))
        assertEquals(listOf(NombresDelJuego.Cambio(null, "Encantar con Llama/Escarcha", "Dotar Brasa/Tsunami")), nombres.cambios("Encantar con Llama/Escarcha"))
        assertEquals("porque Imbuir Veneno Mortal multiplica la izquierda", nombres.corregir("porque el Encantar con Veneno Mortal multiplica la izquierda"))
        // «Redención» era la Devoción del Cruzado; en el juego es otra habilidad (la del Sacerdote), y sola queda.
        assertEquals("Devoción y Providencia no tienen efecto en combate aquí", nombres.corregir("Redención y Divina Providencia no tienen efecto en combate aquí"))
        assertEquals("con Redención", nombres.corregir("con Redención"))
    }

    @Test fun `los calculos del motor con habilidades y monstruos del juego`() {
        val bardo = d.builds.flatMap { listOfNotNull(it, it.trascendida) }.flatMap { it.calculos }
        assertTrue(bardo.none { CODIGO.containsMatchIn(it) }, bardo.filter { CODIGO.containsMatchIn(it) }.take(3).toString())
        val arquero = d.builds.first { b -> b.calculos.any { "(1273)" in it } }.calculos.first { "(1273)" in it }
        assertTrue(arquero.startsWith("Nv 40 · Orc Lady (1273) "), arquero)
        // El mismo monstruo más adelante en la línea, también.
        assertTrue("Señora Orc" !in arquero && "Senhora Orc" !in arquero, arquero)
        val sacerdote = d.builds.flatMap { it.calculos }.first { "habilidades " in it && "Kyrie Eleison" in it }
        assertTrue("Aumentar Recuperación de SP" in sacerdote && "SRECOVERY" !in sacerdote, sacerdote)
    }

    @Test fun `las guias ya no traen nombres viejos`() {
        val quedan = ArrayList<String>()
        for (b in d.builds) for ((ids, t) in textos(b)) {
            val c = nombres.cambios(t, ids)
            if (c.isNotEmpty()) quedan += "${b.id}: ${c.joinToString { "${it.viejo} → ${it.nuevo}" }} en «${t.take(80)}»"
        }
        assertTrue(quedan.isEmpty(), quedan.take(10).joinToString("\n"))
        // Y los nombres de las guías de siempre, como en el juego.
        assertEquals("Bailarina — Híbrida (látigo, Flecha Honda 1 y danzas)", d.builds.first { it.nombre.startsWith("Bailarina — Híbrida") }.nombre)
        assertTrue(d.builds.none { "Odalisca" in it.nombre || "Tirachinas" in it.nombre || "Crux" in it.nombre }, d.builds.map { it.nombre }.toString())
    }

    @Test fun `cada nombre nuevo con articulo delante tiene su genero`() {
        // Sobre los textos tal como están escritos (antes de corregir): juego.json y las guías escritas en la app.
        val falta = sortedSetOf<String>()
        fun revisa(ids: Set<Int>, t: String) {
            // En una lista con barra («Dotar Brasa/Tsunami»), el artículo va con el primero.
            for (c in nombres.cambios(t, ids)) if (c.articulo != null && c.nuevo.substringBefore('/') !in NombresDelJuego.GENERO) falta += "${c.articulo} ${c.viejo} → ${c.nuevo}"
        }
        for (k in listOf("builds", "buildsCalculadas", "buildsTrascendidas", "buildsOficiales")) {
            val a = j.optJSONArray(k) ?: continue
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val ids = (listOfNotNull(o.optJSONArray("skills"), o.optJSONArray("habilidades"))).flatMap { l -> (0 until l.length()).mapNotNull { l.optJSONArray(it)?.optInt(0) } }.toSet()
                cadenas(o).forEach { revisa(ids, it) }
            }
        }
        for (b in BuildsPistolero.catalogo + BuildsClases.catalogo) for ((ids, t) in textos(b)) revisa(ids, t)
        assertTrue(falta.isEmpty(), "Sin género en NombresDelJuego.GENERO: $falta")
        // Y lo que dice la tabla son nombres del juego.
        val todos = oficial.values.toSet() + clases.values
        assertTrue(NombresDelJuego.GENERO.keys.all { it in todos }, NombresDelJuego.GENERO.keys.filter { it !in todos }.toString())
    }

    @Test fun `las tablas de nombres viejos apuntan a habilidades y clases que existen`() {
        for ((viejo, id) in NombresDelJuego.HABILIDADES) {
            val n = oficial[id]
            assertTrue(n != null && n != viejo, "$viejo → $id ($n)")
        }
        for ((viejo, job) in NombresDelJuego.CLASES) assertTrue(clases[job] != null && clases[job] != viejo, "$viejo → $job")
        assertTrue(NombresDelJuego.ABREVIADAS.values.flatten().all { it in oficial })
        assertTrue(NombresDelJuego.FRASES.values.flatten().all { it in oficial })
        // Todo nombre de habilidad de las builds que no es el del juego está en la tabla (si no, sus textos no se corregirían). Menos
        // los que en el juego son el nombre de otra habilidad («Sigilo» era el Camuflaje en la app y es otra en el juego): en el
        // texto no se sabe cuál es, y quedan.
        val deOtra = oficial.values.toSet()
        val sueltos = sortedSetOf<String>()
        fun suelto(id: Int, n: String) { if (n.isNotBlank() && n != oficial[id] && n !in NombresDelJuego.HABILIDADES && n !in deOtra) sueltos += "$id $n" }
        for (b in BuildsPistolero.catalogo + BuildsClases.catalogo) for (h in b.habilidades) suelto(h.id, h.nombre)
        for (k in listOf("builds", "buildsCalculadas", "buildsTrascendidas")) {
            val a = j.optJSONArray(k) ?: continue
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                for (l in listOfNotNull(o.optJSONArray("skills"), o.optJSONArray("habilidades"))) for (x in 0 until l.length()) {
                    val h = l.getJSONArray(x); suelto(h.getInt(0), h.optString(2))
                }
            }
        }
        assertTrue(sueltos.isEmpty(), "Nombres de habilidad de las builds que faltan en NombresDelJuego.HABILIDADES: $sueltos")
    }

    /** Los textos de una build (y de su parte trascendida) con las habilidades que tiene. */
    private fun textos(b: Build, deBase: Set<Int> = emptySet()): List<Pair<Set<Int>, String>> {
        val ids = deBase + b.habilidades.map { it.id }
        val l = ArrayList<String>()
        l += b.nombre; l += b.resumen; l += b.cuidados; l += b.porque; l += b.calculos
        b.equipo.forEach { l += it.nombre; l += it.porque }
        b.cartas.forEach { l += it.porque }
        b.equipoCompleto.forEach { f -> l += f.nombre; f.piezas.forEach { l += it.porque }; f.cartas.forEach { l += it.porque } }
        return l.map { ids to it } + (b.trascendida?.let { textos(it, ids) } ?: emptyList())
    }

    /** Las cadenas de un objeto de juego.json, sin ids, códigos ni las listas de habilidades. */
    private fun cadenas(x: Any?): List<String> = when (x) {
        is JSONObject -> x.keys().asSequence().filter { it !in setOf("id", "codigo", "caminho", "skills", "habilidades", "clase") }.flatMap { cadenas(x.get(it)).asSequence() }.toList()
        is JSONArray -> (0 until x.length()).flatMap { cadenas(x.get(it)) }
        is String -> listOf(x)
        else -> emptyList()
    }

    private companion object {
        val CODIGO = Regex("\\b[A-Z]{2,4}_[A-Z0-9_]+\\b")
    }
}
