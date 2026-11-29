package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** El motor más rápido de la v1.186: lo guardado, las notas que se arman al leerlas, el catálogo por id y los mapas de cada nivel. */
class MotorRapidoTest {
    private val datos = DatosDelJuego.delRecurso()
    private val espada = EnMochila(1, 1101, 4, 1, 0x02, 0)
    private val camisa = EnMochila(2, 2301, 4, 1, 0x10, 0)

    private fun espadachin(str: Int = 31, nivel: Int = 16, hp: Int = 239) =
        Luchador.armar(nivel, Atributos(str, 1, 1, 1, 3, 1), hp, emptyMap(), listOf(espada, camisa), datos)

    @Test
    fun `lo mismo se calcula una vez y lo aprendido nuevo lo vuelve a calcular`() {
        MotorDeCaza.olvidarCalculos()
        val antes = MotorDeCaza.correccion
        try {
            val mem = MemoriaDeMapas()
            MotorDeCaza.correccion = mem
            val yo = espadachin()
            val a = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, null))
            val calculados = MotorDeCaza.calculados
            // El mismo pedido con otro Luchador igual (otro objeto): lo guardado.
            assertSame(a, MotorDeCaza.rendimiento("prt_fild08", espadachin(), datos, null))
            assertEquals(calculados, MotorDeCaza.calculados)
            // Lo aprendido cambia (la EXP real es la mitad): se vuelve a calcular y lo nota.
            repeat(4) { mem.medirExtra("prt_fild08", MemoriaDeMapas.Medida.EXP, 50.0, 100.0) }
            val b = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, null))
            assertTrue(b.expHora < a.expHora * 0.8, "con lo aprendido ${b.expHora} contra ${a.expHora}")
            assertTrue(b.notas.any { it.startsWith("Corregido con lo medido") }, "notas ${b.notas}")
            // Otros datos del juego (otro objeto con los mismos mapas): no se mezclan.
            val otros = DatosDelJuego.delRecurso()
            assertNotEquals(MotorDeCaza.calculados, calculados)
            val c = MotorDeCaza.calculados
            MotorDeCaza.rendimiento("prt_fild08", yo, otros, null)
            assertEquals(c + 1, MotorDeCaza.calculados)
        } finally { MotorDeCaza.correccion = antes; MotorDeCaza.olvidarCalculos() }
    }

    @Test
    fun `si cambian tus reglas de venta se vuelve a calcular`() {
        MotorDeCaza.olvidarCalculos()
        var vende = true
        var version = 1
        try {
            MotorDeCaza.seVende = { vende }
            MotorDeCaza.versionVenta = { version }
            val yo = espadachin(nivel = 22)
            val a = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, null))
            assertTrue(a.zenyBrutoHora > 0 && a.guardadoHora == 0.0)
            // Ahora no se vende nada (la misma función, otras respuestas) y la app sube la versión: se recalcula.
            vende = false; version = 2
            val b = assertNotNull(MotorDeCaza.rendimiento("prt_fild08", yo, datos, null))
            assertEquals(0.0, b.zenyBrutoHora, 1e-9)
            assertTrue(b.guardadoHora > 0)
        } finally { MotorDeCaza.seVende = null; MotorDeCaza.versionVenta = null; MotorDeCaza.olvidarCalculos() }
    }

    @Test
    fun `lo calculado aparte no se queda guardado`() {
        MotorDeCaza.olvidarCalculos()
        val yo = espadachin(nivel = 20)
        MotorDeCaza.aparte {
            MotorDeCaza.rendimiento("prt_fild08", yo, datos, null)
            val n = MotorDeCaza.calculados
            // Dentro de lo aparte sí se reutiliza.
            MotorDeCaza.rendimiento("prt_fild08", yo, datos, null)
            assertEquals(n, MotorDeCaza.calculados)
        }
        val n = MotorDeCaza.calculados
        MotorDeCaza.rendimiento("prt_fild08", yo, datos, null)
        assertEquals(n + 1, MotorDeCaza.calculados)
        MotorDeCaza.olvidarCalculos()
    }

    @Test
    fun `las notas se arman al leerlas y dicen lo mismo`() {
        MotorDeCaza.olvidarCalculos()
        val r = assertNotNull(MotorDeCaza.rendimiento("gl_chyard", espadachin(), datos, null, corregir = false))
        assertTrue(r.notas is NotasPerezosas)
        assertTrue(r.notas.isNotEmpty())
        assertTrue(r.notas.any { it.startsWith("Pegan fuerte") || it.startsWith("Tardas más de 1 min") }, "notas ${r.notas}")
        // Una lista común para quien la lee: se compara, se recorre y se copia igual.
        assertEquals(r.notas.toList(), ArrayList(r.notas))
        assertEquals(r.notas.joinToString(), r.notas.toList().joinToString())
    }

    @Test
    fun `el catálogo busca por id como antes (el primero de cada id)`() {
        val a = MapaDelCatalogo("x", "A", "", 1, 1, 1.0, 1, emptyList(), 0.0, 0.0, false)
        val b = MapaDelCatalogo("x", "B", "", 1, 1, 1.0, 1, emptyList(), 0.0, 0.0, false)
        val cat = Catalogo(listOf(a, b), 0, emptyList(), emptyMap(), null, null)
        assertSame(a, cat.mapa("x"))
        assertEquals(null, cat.mapa("y"))
    }

    @Test
    fun `los mapas de cada nivel son los de siempre`() {
        val cat = Catalogo(datos.mapas.entries.take(40).map { (id, m) -> MapaDelCatalogo(id, m.nombre, "", (m.abre ?: 1) + 3, 1, 1.0, 1, emptyList(), 0.0, 0.0, false) },
            0, emptyList(), emptyMap(), null, null)
        for (c in listOf(null, cat)) for (nivel in listOf(1, 15, 40, 60, 85, 99)) {
            val antes = datos.mapas.filter { (id, m) ->
                val abre = c?.mapa(id)?.nivelQueAbre ?: m.abre ?: 1
                val niveles = m.spawn.mapNotNull { datos.monstruos[it.first]?.takeIf { x -> !x.jefe }?.nivel }
                abre <= nivel && niveles.isNotEmpty() && niveles.average() in (nivel - 45.0)..(nivel + 20.0)
            }.keys.toList()
            assertEquals(antes, PlanificadorDeRuta.mapasPara(nivel, datos, c), "nivel $nivel")
        }
    }

    @Test
    fun `lo aprendido de todos los mapas se rehace al medir`() {
        val m = MemoriaDeMapas()
        assertEquals(1.0 to 0, m.factor("prt_fild08", MemoriaDeMapas.Medida.BOTIN))
        m.medirExtra("prt_fild05", MemoriaDeMapas.Medida.BOTIN, 200.0, 100.0)
        val (f1, n1) = m.factor("prt_fild08", MemoriaDeMapas.Medida.BOTIN)
        assertEquals(1, n1); assertTrue(f1 > 1.0)
        m.medirExtra("prt_fild05", MemoriaDeMapas.Medida.BOTIN, 200.0, 100.0)
        val (f2, n2) = m.factor("prt_fild08", MemoriaDeMapas.Medida.BOTIN)
        assertEquals(2, n2); assertTrue(f2 > f1)
        m.olvidar(MemoriaDeMapas.Medida.BOTIN)
        assertEquals(1.0 to 0, m.factor("prt_fild08", MemoriaDeMapas.Medida.BOTIN))
    }

    @Test
    fun `la ruta usa tus habilidades`() {
        MotorDeCaza.olvidarCalculos()
        val yo = Luchador.armar(60, Atributos(70, 30, 40, 1, 40, 5), 3600, emptyMap(), listOf(EnMochila(1, 1116, 5, 1, 0x02, 4), EnMochila(2, 2314, 5, 1, 0x10, 4)), datos, "Knight")
        val hab = listOfNotNull(datos.habilidad(62, 10, "Impacto Explosivo"))
        val pocion = Pociones.de(listOf(501), datos)
        val sin = PlanificadorDeRuta.planear(yo, "Knight", null, emptyList(), 0, 0, datos, null, null, 1.0, pocion, hasta = 70, evaluarCompras = false)
        val con = PlanificadorDeRuta.planear(yo, "Knight", null, emptyList(), 0, 0, datos, null, null, 1.0, pocion, hasta = 70, evaluarCompras = false, habilidades = hab, spMax = 400)
        assertTrue(sin.tramos.isNotEmpty() && con.tramos.isNotEmpty())
        assertTrue(con.horasTotal <= sin.horasTotal, "con habilidades ${con.horasTotal} h contra ${sin.horasTotal} h")
    }
}
