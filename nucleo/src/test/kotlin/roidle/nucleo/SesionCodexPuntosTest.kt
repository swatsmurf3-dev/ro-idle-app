package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** v1.182: la sesión abre el Codex, gasta los puntos de a un nivel con su confirmación y lo cierra. */
class SesionCodexPuntosTest {
    private class Armado(val red: RedFalsa, val s: Sesion, val lineas: List<String>) {
        fun llega(vararg b: ByteArray) = s.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
        private var reloj = 1_000_000L
        /** Avanza el reloj hasta [t] con el servidor mandando algo cada 20 s (si se calla 35 s, la sesión se corta). */
        fun tic(t: Long) {
            while (reloj + 20_000 < t) { reloj += 20_000; llega(ServidorFalso.variable(4067, """{"v":4,"tipo":"estado"}""".toByteArray())); s.tic(reloj) }
            reloj = t; llega(ServidorFalso.variable(4067, """{"v":4,"tipo":"estado"}""".toByteArray())); s.tic(t)
        }
        fun codex(j: JSONObject) = llega(ServidorFalso.variable(4067, j.toString().toByteArray()))
        fun pedidos() = red.enviados.map { it.second }.filter { Lector(it).u16() == 4068 }.map { JSONObject(String(it, 4, it.size - 4)) }
            .map { o -> o.getString("acao") + (o.optString("eixo").takeIf { it.isNotEmpty() }?.let { " $it" } ?: "") }
    }

    private fun armar(): Armado {
        val red = RedFalsa(); val lineas = ArrayList<String>()
        val s = Sesion(red, TablaDeTamanos.delRecurso()) { e -> if (e is Evento.Linea) lineas += e.texto }
        val a = Armado(red, s, lineas)
        s.iniciar(Cuenta("a", "b", ""), ConfigServidor(), 1_000_000); s.alAbrir(red.ultima)
        a.llega(ServidorFalso.loginAceptado3(2000001, 99, 1, "127.0.0.1", 6121)); s.alAbrir(red.ultima)
        a.llega(Escritor(4).u32(2000001).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        a.llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150001, 0, "Spacing", 25, 1, "prontera")), ServidorFalso.estadoDelPin(0, 2000001))
        a.llega(ServidorFalso.mapaAsignado(150001, "prontera.gat", "127.0.0.1", 5121)); s.alAbrir(red.ultima)
        a.llega(ServidorFalso.entradaAceptada3())
        s.codexAutomatico = true
        s.pesosCodex = { PuntosDelCodex.pesos(Rol.CUERPO, false) }
        return a
    }

    private fun eje(eje: String, nivel: Int, costo: Int?, porNivel: Int) = JSONObject().put("eixo", eje).put("nivel", nivel)
        .put("custoDoProximo", costo ?: JSONObject.NULL).put("recusa", JSONObject.NULL).put("porNivel", porNivel)
    private fun retrato(rev: Int, puntos: Int, vararg ejes: JSONObject) = JSONObject().put("v", 2).put("rev", rev).put("tetoDeNivel", 20)
        .put("pontos", JSONObject().put("disponiveis", puntos)).put("eixos", JSONArray(ejes.toList()))
    private fun parcial(de: Int, puntos: Int, vararg ejes: JSONObject) = JSONObject().put("v", 3).put("de", de).put("rev", de + 1)
        .put("campos", JSONObject().put("eixos", JSONArray(ejes.toList())).put("pontos", JSONObject().put("disponiveis", puntos)))

    @Test fun `abre el Codex, gasta de a un nivel con su confirmacion y lo cierra`() {
        val a = armar()
        a.tic(1_100_000)
        assertEquals(emptyList(), a.pedidos()) // a los 2 min de cazar, no antes
        a.tic(1_121_000)
        assertEquals(listOf("pedir"), a.pedidos())
        a.codex(retrato(7, 3, eje("ataque", 0, 1, 50), eje("aspd", 0, 1, 25)))
        assertEquals(listOf("pedir", "gastar ataque"), a.pedidos())
        // Un parcial que no es la respuesta (sin el nivel nuevo): espera.
        a.codex(JSONObject().put("v", 3).put("de", 7).put("rev", 8))
        assertEquals(2, a.pedidos().size)
        // La confirmación: Ataque físico Nv 1; sigue con Ataque físico Nv 2 (0,5 % por 2 puntos > Velocidad 0,2 por 1).
        a.codex(parcial(8, 2, eje("ataque", 1, 2, 50), eje("aspd", 0, 1, 25)))
        assertEquals(listOf("pedir", "gastar ataque", "gastar ataque"), a.pedidos())
        assertTrue(a.lineas.any { "subo Ataque físico a Nv 1" in it })
        // Nv 2 confirmado y 0 puntos: lo mejor ahora es Velocidad de ataque (1 punto) y no alcanza; cierra y lo dice.
        a.codex(parcial(9, 0, eje("ataque", 2, 4, 50), eje("aspd", 0, 1, 25)))
        assertEquals(listOf("pedir", "gastar ataque", "gastar ataque", "fechar"), a.pedidos())
        assertEquals(2, a.s.puntosDelCodex?.ejes?.first { it.eje == "ataque" }?.nivel)
        // La siguiente vuelta, a los 20 min.
        a.tic(1_700_000)
        assertEquals(4, a.pedidos().size)
        a.tic(2_330_000)
        assertEquals("pedir", a.pedidos().last())
    }

    @Test fun `si el servidor rechaza el punto o no contesta, cierra y espera 20 min`() {
        val a = armar()
        a.tic(1_121_000)
        a.codex(retrato(1, 7, eje("ataque", 3, 6, 50)))
        assertEquals(listOf("pedir", "gastar ataque"), a.pedidos())
        a.codex(retrato(2, 7, eje("ataque", 3, 6, 50)).put("recusa", "sem-ponto"))
        assertEquals(listOf("pedir", "gastar ataque", "fechar"), a.pedidos())
        assertTrue(a.lineas.any { "no aceptó el punto en Ataque físico (sem-ponto)" in it })
        // Sin respuesta al abrir: a los 15 s lo cierra.
        a.tic(2_330_000)
        assertEquals("pedir", a.pedidos().last())
        a.tic(2_346_000)
        assertEquals("fechar", a.pedidos().last())
        assertTrue(a.lineas.any { "el Codex no mandó sus puntos" in it })
    }

    @Test fun `apagado no abre el Codex`() {
        val a = armar()
        a.s.codexAutomatico = false
        a.tic(1_200_000); a.tic(3_000_000)
        assertEquals(emptyList(), a.pedidos())
    }
}
