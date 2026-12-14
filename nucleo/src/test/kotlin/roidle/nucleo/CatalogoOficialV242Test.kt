package roidle.nucleo

import org.json.JSONArray
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.242: la traducción del propio juego en el teléfono (`roidle/nucleo/catalogo-es.json`, el catálogo de la copia del cliente) con el
 * algoritmo del cliente ([CatalogoOficial], como `herramientas/catalogo_oficial.py`). Lo que manda el servidor sale como en el juego en
 * español; lo que el juego deja en portugués lo sigue traduciendo el traductor de la app.
 */
class CatalogoOficialV242Test {
    private val cat = assertNotNull(CatalogoOficial.compartido, "falta roidle/nucleo/catalogo-es.json")

    @Test fun `traduce igual que la herramienta en Python, que traduce como el cliente`() {
        // Los casos los saca herramientas/catalogo_oficial.py del mismo catálogo (`python3 -I herramientas/casos-del-catalogo.py`, otra vez
        // si cambia el catálogo): exactos (con espacios de más), modelos con huecos, por segmentos, listas y lo que el juego deja tal cual
        // (null).
        val casos = JSONArray(javaClass.getResourceAsStream("/roidle/nucleo/catalogo-oficial-casos.json")!!.bufferedReader().readText())
        assertTrue(casos.length() > 400)
        val mal = (0 until casos.length()).map { casos.getJSONArray(it) }.mapNotNull { c ->
            val pt = c.getString(0); val esperado = if (c.isNull(1)) null else c.getString(1)
            val r = cat.traducir(pt)
            if (r == esperado) null else "«$pt» → «$r» (esperado «$esperado»)"
        }
        assertTrue(mal.isEmpty(), "${mal.size} distintos:\n" + mal.take(10).joinToString("\n"))
    }

    @Test fun `lo que manda el servidor sale como en el juego en espanol`() {
        assertEquals("Prueba de Vocación: Espadachín", cat.traducir("Prova de Vocação: Espadachim"))
        assertEquals("Cazar 20 Lunatic", cat.traducir("Caçar 20 Lunático"))
        assertEquals("Cazar 30 Pupa · Campo de Prontera", cat.traducir("Caçar 30 Pupa · Campo de Prontera"))
        assertEquals("5x Poción Roja", cat.traducir("5x Poção Vermelha"))
        assertEquals("\"Caçar Porings\" aceptada (1 de 3). Los monstruos derrotados cuentan para todas tus misiones.",
            cat.traducir("\"Caçar Porings\" aceita (1 de 3). Os abates contam para todas as suas missões."))
        // Lo que el juego no traduce: null (el juego lo muestra en portugués).
        assertNull(cat.traducir("Junte e entregue 10 Jellopy"))
        assertNull(cat.traducir("123")); assertNull(cat.traducir("  "))
    }

    @Test fun `el traductor del servidor usa el del juego y si no, el de la app`() {
        val d = DatosDelJuego.delRecurso()
        val t = TraducirServidor(d)
        assertEquals("Recolectar 12 Crisálida", t.texto("Coletar 12 Crisálida"))
        // Lo que el juego deja en portugués, con el traductor de la app, como antes.
        val sinJuego = TraducirServidor(d) { null }
        assertEquals(sinJuego.texto("Junte e entregue 10 Jellopy"), t.texto("Junte e entregue 10 Jellopy"))
        assertTrue(t.texto("Junte e entregue 10 Jellopy") != "Junte e entregue 10 Jellopy")
        // Las misiones: el objetivo nombra al monstruo como el catálogo del mapa (antes «Lunático» en el texto y «Lunatic» en el mapa,
        // y a quién atacar no lo encontraba en el texto).
        val l = ListaDeMisiones(listOf(Mision("m1", "Caça aos Lunáticos", "", "", "disponivel", false, false, true, false, 0, "", null,
            listOf(Objetivo("caca-lunatico", "Caçar 20 Lunático", 0, 20, "prt_fild08", null, null)), emptyList())), null, 0)
        assertEquals("Cazar 20 Lunatic", t.misiones(l).misiones.single().objetivos.single().texto)
    }
}
