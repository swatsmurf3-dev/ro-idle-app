package roidle.nucleo

import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.244: el sacerdote de apoyo se quedaba otra vez 20 niveles atrás (Angel: «no hace nada de daño y tarda demasiado en matar, aún en la
 * plaza de exp»). Cazando sola usa el espacio 2 de las builds de puntos del juego con FUE y DES; los de arriba salen de la praça de EXP al
 * quedar 10 niveles por encima del de menor nivel, y el que caza aparte vuelve al grupo a 14.
 */
class EspacioDePeleaV244Test {
    private class Manos(var t: Long = 1_000_000L) : ManosDelMandado {
        val vueltas = ArrayList<String>()
        val enviados = ArrayList<ByteArray>()
        val lineas = ArrayList<String>()
        var apagados = 0
        override val ahora get() = t
        override val mapaActual = "gef_fild07"
        override val posicion: Pair<Int, Int>? = null
        override val zeny = 0L
        override fun entidades(): Collection<Entidad> = emptyList()
        override fun mochila() = Mochila()
        override fun enviar(b: ByteArray) { enviados += b }
        override fun viajar(mapa: String) {}
        override fun apagarBot() { apagados++ }
        override fun volverACazar(mapa: String, config: JSONObject?) { vueltas += mapa }
        override fun linea(t: String) { lineas += t }
    }

    private fun retrato(activa: Int, segunda: String = "null", resultado: String = "", espera: Long = 0, vagas: Int = 5, v: Int = 1): String {
        val lista = (1..vagas).joinToString(",") { n ->
            val atr = when (n) { 1 -> "[1,1,12,35,2,1]"; 2 -> segunda; else -> "null" }
            val tipo = when (n) { 1, 2 -> "gratis"; 3 -> "vip"; else -> "paga" }
            """{"vaga":$n,"nome":"Build $n","tipo":"$tipo","ativa":${n == activa},"liberada":${n <= 2},"atributos":$atr}"""
        }
        return """{"v":$v,"ativa":$activa,"vip":false,"precoMinor":500,"saldoMinor":0,"esperaRestanteMs":$espera,"vagas":[$lista]""" +
            (if (resultado.isNotEmpty()) ""","resultado":$resultado""" else "") + "}"
    }

    private fun json(b: ByteArray): JSONObject = JSONObject(Lector(b, 4).resto())

    @Test fun `el retrato de las builds de puntos se lee como lo lee el cliente`() {
        val r = VagasDeAtributos.leer(retrato(1, resultado = """{"acao":"trocar","ok":false,"motivo":"espera","texto":"Aguarde 40 s.","vaga":2,"restanteMs":40000}"""))
        assertNotNull(r)
        assertEquals(1, r.activa)
        assertEquals(5, r.vagas.size)
        assertEquals(listOf(1, 1, 12, 35, 2, 1), r.vaga(1)!!.atributos)
        assertNull(r.vaga(2)!!.atributos) // vacía: todos los puntos libres
        assertTrue(r.vaga(2)!!.liberada); assertFalse(r.vaga(3)!!.liberada)
        assertEquals("vip", r.vaga(3)!!.tipo)
        assertEquals(VagasDeAtributos.Resultado("trocar", false, "espera", "Aguarde 40 s.", 2, 40_000L), r.resultado)
        // Lo que el cliente descarta, también: otra versión, 4 espacios, uno en uso que no existe, un tipo raro, 5 atributos.
        assertNull(VagasDeAtributos.leer(retrato(1, v = 2)))
        assertNull(VagasDeAtributos.leer(retrato(1, vagas = 4)))
        assertNull(VagasDeAtributos.leer(retrato(6)))
        assertNull(VagasDeAtributos.leer(retrato(1).replace("\"vip\",", "\"otro\",")))
        assertNull(VagasDeAtributos.leer(retrato(1, segunda = "[1,1,1,1,1]")))
        assertNull(VagasDeAtributos.leer("no es json"))
        // Un resultado de otra acción no cuenta.
        assertNull(VagasDeAtributos.leer(retrato(1, resultado = """{"acao":"pedir","ok":true,"texto":"x"}"""))!!.resultado)
    }

    @Test fun `los pedidos van como los arma el cliente`() {
        val pedir = VagasDeAtributos.pedir()
        assertEquals(4010, Lector(pedir).u16())
        assertEquals(pedir.size, Lector(pedir, 2).u16())
        assertEquals("""{"v":1,"acao":"pedir"}""", Lector(pedir, 4).resto())
        val trocar = json(VagasDeAtributos.trocar(2))
        assertEquals("trocar", trocar.getString("acao")); assertEquals(2, trocar.getInt("vaga")); assertEquals(1, trocar.getInt("v"))
    }

    @Test fun `el apoyo puro de la linea del Acolito quiere el espacio de pelea cuando caza sola y el de apoyo con el grupo`() {
        assertEquals(VagasDeAtributos.PELEA, VagaDePelea.quiere(4, apoyoPuro = true, sola = true))      // Acólito
        assertEquals(VagasDeAtributos.APOYO, VagaDePelea.quiere(8, apoyoPuro = true, sola = false))     // Sacerdote
        assertEquals(VagasDeAtributos.PELEA, VagaDePelea.quiere(4009, apoyoPuro = true, sola = true))   // Sumo Sacerdote
        // El que pega, otra clase o sin clase: la app no toca sus espacios.
        assertNull(VagaDePelea.quiere(8, apoyoPuro = false, sola = true))
        assertNull(VagaDePelea.quiere(7, apoyoPuro = true, sola = true))
        assertNull(VagaDePelea.quiere(15, apoyoPuro = true, sola = true)) // Monje
        assertNull(VagaDePelea.quiere(null, apoyoPuro = true, sola = true))
    }

    @Test fun `el espacio 2 sirve si esta vacio o es de pelea, y con tus puntos guardados ahi no se toca`() {
        fun vaga(atr: List<Int>?, liberada: Boolean = true) = VagasDeAtributos.Vaga(2, "Build 2", "gratis", false, liberada, atr)
        assertTrue(VagaDePelea.sirve(vaga(null)))
        assertTrue(VagaDePelea.sirve(vaga(listOf(33, 1, 1, 1, 16, 1))))
        assertFalse(VagaDePelea.sirve(vaga(listOf(1, 1, 12, 35, 2, 1))))  // tu reparto de apoyo guardado ahí
        assertFalse(VagaDePelea.sirve(vaga(listOf(30, 1, 1, 1, 20, 9))))  // con SUE: tuyo
        assertFalse(VagaDePelea.sirve(vaga(null, liberada = false)))
        assertFalse(VagaDePelea.sirve(null))
        assertTrue(VagaDePelea.puedeManejar(VagasDeAtributos.leer(retrato(1))!!))
        assertTrue(VagaDePelea.puedeManejar(VagasDeAtributos.leer(retrato(2, segunda = "[33,1,1,1,16,1]"))!!))
        assertFalse(VagaDePelea.puedeManejar(VagasDeAtributos.leer(retrato(1, segunda = "[1,1,20,40,1,1]"))!!))
        assertFalse(VagaDePelea.puedeManejar(VagasDeAtributos.leer(retrato(3))!!)) // usas el espacio 3 (VIP): es tuyo
    }

    /** Reparte [puntos] desde todo en 1 con [b] en [nivel], como la sesión (un punto por vez con [SeguirBuild.siguienteAtributo]). */
    private fun repartir(b: Build, nivel: Int, puntos: Int): List<Int> {
        var atr = Atributos(1, 1, 1, 1, 1, 1); var libres = puntos
        while (true) {
            val i = SeguirBuild.siguienteAtributo(b, nivel, atr, libres) ?: break
            libres -= SeguirBuild.costo(atr.lista()[i]); atr = atr.con(i, atr.lista()[i] + 1)
        }
        return atr.lista()
    }

    @Test fun `el espacio de pelea reparte FUE y DES como se midio con el motor del juego`() {
        // Nivel 20 (135 puntos, los de Darilk): FUE 33 y DES 16; INT y SUE en 1 (así se reconoce el espacio).
        assertEquals(listOf(33, 1, 1, 1, 16, 1), repartir(VagaDePelea.build, 20, 135))
        // Nivel 25 (170 puntos): FUE 38 y DES 19.
        assertEquals(listOf(38, 1, 1, 1, 19, 1), repartir(VagaDePelea.build, 25, 170))
        // Con todos los puntos de un trascendido 99 sigue sin INT ni SUE: el espacio sigue siendo de pelea.
        val final = repartir(VagaDePelea.build, 99, 1_273)
        assertEquals(1, final[3]); assertEquals(1, final[5])
        assertTrue(VagaDePelea.sirve(VagasDeAtributos.Vaga(2, "Build 2", "gratis", true, true, final)))
        // El de apoyo en el 20, para comparar: la FUE en 1 y casi todo a INT (con su build, INT 29; Darilk lo tenía en 35).
        val apoyo = repartir(BuildsDePrueba.deLaComunidad("sacerdote-suporte"), 20, 135)
        assertEquals(1, apoyo[0], apoyo.toString()); assertTrue(apoyo[3] >= 25, apoyo.toString())
        assertFalse(VagaDePelea.sirve(VagasDeAtributos.Vaga(2, "Build 2", "gratis", false, true, apoyo)))
    }

    @Test fun `el cambio de espacio pausa el bot, pide el cambio y vuelve a cazar`() {
        val m = Manos()
        val v = MandadoDeVaga(VagasDeAtributos.PELEA, "gef_fild07", "cazo sola")
        v.tic(m, botLigado = true)
        assertEquals(1, m.apagados)
        assertEquals(MandadoDeVaga.Fase.PAUSAR, v.fase)
        m.t += 1_000; v.tic(m, botLigado = false)
        assertTrue(m.enviados.isEmpty(), "espera 3 s fuera de combate")
        m.t += 2_000; v.tic(m, botLigado = false)
        assertEquals(MandadoDeVaga.Fase.TROCAR, v.fase)
        assertEquals(2, json(m.enviados.single()).getInt("vaga"))
        // Un retrato sin resultado (otro pedido) no la termina.
        v.respuesta(m, VagasDeAtributos.leer(retrato(1))!!)
        assertFalse(v.terminado)
        v.respuesta(m, VagasDeAtributos.leer(retrato(2, resultado = """{"acao":"trocar","ok":true,"texto":"Build 2 aplicada.","vaga":2}"""))!!)
        assertTrue(v.terminado && v.ok)
        assertEquals(listOf("gef_fild07"), m.vueltas)
        assertTrue(m.lineas.any { "ya estoy en el espacio 2" in it }, m.lineas.joinToString("\n"))
    }

    @Test fun `todavia en combate espera y pide de nuevo, y otro rechazo termina con la espera del juego`() {
        val m = Manos()
        val v = MandadoDeVaga(VagasDeAtributos.PELEA, "gef_fild07", "cazo sola")
        v.tic(m, botLigado = false); m.t += 3_000; v.tic(m, botLigado = false)
        v.respuesta(m, VagasDeAtributos.leer(retrato(1, resultado = """{"acao":"trocar","ok":false,"motivo":"em-combate","texto":"Saia de combate para trocar.","vaga":2}"""))!!)
        assertEquals(MandadoDeVaga.Fase.PAUSAR, v.fase)
        m.t += 3_000; v.tic(m, botLigado = false)
        assertEquals(2, m.enviados.size)
        v.respuesta(m, VagasDeAtributos.leer(retrato(1, resultado = """{"acao":"trocar","ok":false,"motivo":"espera","texto":"Aguarde 40 s.","vaga":2,"restanteMs":40000}"""))!!)
        assertTrue(v.terminado); assertFalse(v.ok)
        assertEquals(40_000L, v.restanteMs)
        assertEquals("Aguarde 40 s.", v.fallo)
        assertEquals(listOf("gef_fild07"), m.vueltas) // vuelve a cazar como estaba
        // Sin respuesta en 10 s, también termina.
        val w = MandadoDeVaga(VagasDeAtributos.APOYO, "gef_fild07", "con el grupo")
        w.tic(m, botLigado = false); m.t += 13_000; w.tic(m, botLigado = true)
        assertEquals(MandadoDeVaga.Fase.TROCAR, w.fase)
        m.t += 11_000; w.tic(m, botLigado = false)
        assertTrue(w.terminado); assertFalse(w.ok)
    }

    @Test fun `con lo que sigue (la praca) no vuelve a cazar, y un corte no cuenta como rechazo`() {
        val m = Manos()
        var siguio = false
        val v = MandadoDeVaga(VagasDeAtributos.PELEA, "gef_fild07", "para la praça") { siguio = true; true }
        v.tic(m, botLigado = false); m.t += 3_000; v.tic(m, botLigado = false)
        v.respuesta(m, VagasDeAtributos.leer(retrato(2, resultado = """{"acao":"trocar","ok":true,"texto":"ok","vaga":2}"""))!!)
        assertTrue(siguio)
        assertTrue(m.vueltas.isEmpty())
        val w = MandadoDeVaga(VagasDeAtributos.PELEA, "gef_fild07", "cazo sola")
        w.tic(m, botLigado = true)
        w.interrumpir("se cortó la conexión")
        assertTrue(w.terminado && w.cortado && !w.ok)
    }

    private val exp = Praca("exp", "Praça de EXP", null, 30, 60, false, 30 * 60_000L, 0, null)

    @Test fun `adentro de la praca de EXP, el que quedo 10 arriba del de menor nivel sale y vuelve a cazar`() {
        val m = Manos()
        val v = MandadoDePraca(exp, "pay_fild02@c1")
        v.tic(m, botLigado = false); v.mapaCambiado(m, "prontera"); v.mapaCambiado(m, "praca_exp01")
        assertEquals(MandadoDePraca.Fase.DENTRO, v.fase)
        assertNull(PracaDeExpEnGrupo.motivo(30, listOf(37, 36, 36, 21)), "a 9 del de menor nivel todavía no")
        val arriba = PracaDeExpEnGrupo.motivo(31, listOf(31, 21))!!
        v.porElGrupo(m, arriba)
        assertEquals(MandadoDePraca.Resultado.GRUPO, v.resultado)
        assertEquals(listOf("pay_fild02@c1"), m.vueltas)
        // Fuera de la praça (o en la de Zeny) no hace nada.
        val zeny = MandadoDePraca(exp.copy(id = "zeny", nombre = "Praça de Zeny"), "pay_fild02")
        zeny.tic(m, botLigado = false); zeny.mapaCambiado(m, "prontera"); zeny.mapaCambiado(m, "praca_zeny01")
        zeny.porElGrupo(m, arriba)
        assertEquals(MandadoDePraca.Fase.DENTRO, zeny.fase)
        val antes = MandadoDePraca(exp, "pay_fild02")
        antes.porElGrupo(m, arriba)
        assertEquals(MandadoDePraca.Fase.PAUSAR, antes.fase)
    }

    @Test fun `el que caza aparte vuelve con el grupo a 14 niveles, uno menos que el limite del reparto`() {
        assertEquals(14, ApoyoAtrasado.VUELVE_A)
        assertTrue(ApoyoAtrasado.atrasado(estaba = true, apoyoPuro = true, nivel = 22, delGrupo = listOf(37, 36, 36)))   // 15: sigue aparte
        assertFalse(ApoyoAtrasado.atrasado(estaba = true, apoyoPuro = true, nivel = 23, delGrupo = listOf(37, 36, 36)))  // 14: vuelve
        // Para salir sigue haciendo falta más de 15 (el juego reparte hasta 15).
        assertFalse(ApoyoAtrasado.atrasado(estaba = false, apoyoPuro = true, nivel = 22, delGrupo = listOf(37)))
        assertTrue(ApoyoAtrasado.atrasado(estaba = false, apoyoPuro = true, nivel = 21, delGrupo = listOf(37)))
    }
}
