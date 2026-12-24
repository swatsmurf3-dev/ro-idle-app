package roidle.nucleo

import org.json.JSONArray
import org.junit.After
import org.junit.Test
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.334 (Angel: «La número 6 me interesa»): cuando se acaba el tiempo de hoy en la Plaza de EXP y el personaje tiene boletos (los de la
 * Tienda de Campanas llegan por el correo), la app entra con uno: la Guardiana ofrece usarlo y se elige esa opción, una vez por visita.
 * Sin pedirlo (cualquier otra visita), nunca se elige una opción que gaste un boleto. Y lo que el juego manda de la Plaza de MVP (sus
 * boletos y los jefes de la semana) y las Monedas de MVP se ven.
 */
class BoletosDeLaPlazaV334Test {
    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() { CoordinadorDeGrupo.anotarEnPraca("Angelito", false) }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun menusElegidos(): List<Int> = red.enviados.map { it.second }.filter { Lector(it).u16() == 184 }.map { Lector(it, 6).u8() }
    private fun conTexto(id: Int, gid: Long, texto: String): ByteArray {
        val b = texto.toByteArray(Charsets.UTF_8) + 0
        return ServidorFalso.variable(id, Escritor(4 + b.size).u32(gid).crudo(b).bytes())
    }
    private fun dialogo(gid: Long, texto: String) = conTexto(TiendaPaquetes.ZC_SAY_DIALOG, gid, texto)
    private fun menu(gid: Long, opciones: String) = conTexto(TiendaPaquetes.ZC_MENU_LIST, gid, opciones)
    private fun fila(json: String) = ServidorFalso.json(Id.ZC_RAGIDLE_FILA_DA_PRACA, json)

    private fun login() {
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 4001, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    /** Las plazas como las manda el catálogo: la de EXP con el tiempo de hoy acabado y [boletos]; la de MVP, con los jefes de la semana. */
    private fun pracasJson(boletos: Int, motivo: String = "pedir-bilhete") = """[{"id":"exp","nome":"Praça de EXP","nivelMinimo":10,"minutosFree":30,
        "restanteMs":0,"bilhetes":$boletos,"motivo":"$motivo",
        "faixas":[{"romano":"I","nivelMinimo":10,"aberta":true,"bonusPct":25},{"romano":"II","nivelMinimo":30,"aberta":true,"bonusPct":50}]},
        {"id":"zeny","nome":"Praça de Zeny","nivelMinimo":25,"minutosFree":30,"restanteMs":0,"motivo":"sem-saldo"},
        {"id":"mvp","nome":"Praça de MVP","nivelMinimo":70,"minutosFree":0,"minutosVip":30,"restanteMs":0,"bilhetes":2,"motivo":"nivel",
         "chefes":["Osíris","Bafomé","",7,"Drácula"]}]"""

    private fun cazandoConPracas(boletos: Int = 2, motivo: String = "pedir-bilhete") {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        login()
        sesion.viajarYCazar("prt_fild01@c2")
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_CATALOGO, """{"parte":1,"partes":1,"fixo":"x","mapas":[],"pracas":${pracasJson(boletos, motivo)}}"""))
        vivo(70_000)
    }

    private fun exp() = sesion.pracas!!.first { it.id == "exp" }

    private fun conLaGuardiana(conBoleto: Boolean = true) {
        assertTrue(sesion.irAPraca(exp(), conBoleto = conBoleto, aunqueNoEsteLibre = !conBoleto))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
    }

    // ── Lo que manda el juego ────────────────────────────────────────────────────────────────

    @Test fun `lee los boletos de cada plaza y los jefes de la semana de la de MVP`() {
        val l = Praca.leer(JSONArray(pracasJson(2)))!!
        val exp = l.first { it.id == "exp" }
        assertEquals(2, exp.bilhetes)
        assertTrue(exp.conBoleto); assertFalse(exp.libre)
        assertTrue(exp.jefes.isEmpty())
        // Solo los nombres (lo que no es texto o viene vacío, no), como `lerPracas` del cliente.
        val mvp = l.first { it.id == "mvp" }
        assertEquals(listOf("Osíris", "Bafomé", "Drácula"), mvp.jefes)
        // Con boletos pero sin que se haya acabado el tiempo (otro motivo, o libre), no es una visita con boleto.
        assertFalse(mvp.conBoleto)
        assertFalse(Praca.leer(JSONArray(pracasJson(0)))!!.first { it.id == "exp" }.conBoleto)
        assertFalse(Praca.leer(JSONArray(pracasJson(3, motivo = "ja-dentro-com-outro")))!!.first { it.id == "exp" }.conBoleto)
        val libre = Praca.leer(JSONArray("""[{"id":"exp","nome":"Praça de EXP","restanteMs":1800000,"bilhetes":3,"motivo":null}]"""))!!.single()
        assertTrue(libre.libre); assertFalse(libre.conBoleto)
    }

    @Test fun `en palabras - los boletos, el nivel que la abre y los jefes de la semana`() {
        val l = Praca.leer(JSONArray(pracasJson(2)))!!
        assertEquals("Plaza de EXP: se acabó el tiempo de hoy (solo con boleto) · 2 boletos · piso II (+50 % EXP)", l.first { it.id == "exp" }.texto())
        assertEquals("Plaza de EXP: se acabó el tiempo de hoy (solo con boleto) · 1 boleto · piso II (+50 % EXP)", Praca.leer(JSONArray(pracasJson(1)))!!.first { it.id == "exp" }.texto())
        // La de MVP: los jefes, con su nombre del juego en español si la app tiene la traducción.
        val mvp = l.first { it.id == "mvp" }.texto()
        assertTrue(mvp.startsWith("Plaza de MVP: abre en el nivel 70 · 2 boletos · esta semana: "), mvp)
        assertEquals(3, mvp.substringAfter("esta semana: ").split(", ").size)
        // El resumen de la pantalla: la de MVP solo si tiene con qué entrar (aquí, 2 boletos), y las Monedas de MVP de la mochila.
        val pantalla = ResumenDePracas.texto(l, null, null, 0L, monedas = 2)
        assertTrue(" · Plaza de MVP: abre en el nivel 70 · 2 boletos" in pantalla, pantalla)
        assertTrue(pantalla.endsWith(" · 2 Monedas de MVP"), pantalla)
        val sinNada = ResumenDePracas.texto(l.map { if (it.id == "mvp") it.copy(bilhetes = 0) else it }, null, null, 0L)
        assertFalse("MVP" in sinNada, sinNada)
        assertTrue(ResumenDePracas.texto(l, null, null, 0L, monedas = 1).endsWith(" · 1 Moneda de MVP"))
        // El diagnóstico: la de MVP siempre, y las Monedas.
        assertTrue(ResumenDePracas.mvp(l.map { if (it.id == "mvp") it.copy(bilhetes = 0) else it }, 0).startsWith("Plaza de MVP: abre en el nivel 70 · esta semana: "))
        assertTrue(ResumenDePracas.mvp(l, 2).endsWith(" · 2 Monedas de MVP (se usan en Prontera, cada una para un MVP a solas; la app elige el más fácil de la semana, desde el nivel 70)"))
        assertEquals("", ResumenDePracas.mvp(null, 0))
        assertEquals("1 Moneda de MVP (se usan en Prontera, cada una para un MVP a solas; la app elige el más fácil de la semana, desde el nivel 70)", ResumenDePracas.mvp(null, 1))
    }

    // ── La opción del boleto ───────────────────────────────────────────────────────────────────

    @Test fun `la opción del boleto - la única que lo nombra y no es la de no usarlo, comprarlo o salir`() {
        assertEquals(1, Praca.opcionDeBoleto(listOf("Usar 1 ticket (30 minutos)", "Agora não")))
        assertEquals(2, Praca.opcionDeBoleto(listOf("Não usar ticket", "Usar um bilhete", "Sair")))
        assertEquals(2, Praca.opcionDeBoleto(listOf("Comprar ticket na RO Shop", "^2E7D32Usar ticket", "Cancelar")))
        // Ninguna, o más de una sin saber cuál: null.
        assertNull(Praca.opcionDeBoleto(listOf("Praça de EXP I", "Agora não")))
        assertNull(Praca.opcionDeBoleto(listOf("Comprar ticket", "Sem ticket, obrigado")))
        assertNull(Praca.opcionDeBoleto(listOf("Usar 1 ticket", "Usar 2 tickets", "Agora não")))
        // Una por piso: la suya, o la del piso que le toca.
        val porPiso = listOf("Praça I · usar ticket", "Praça II · usar ticket (sua)", "Agora não")
        assertEquals(2, Praca.opcionDeBoleto(porPiso))
        assertEquals(1, Praca.opcionDeBoleto(listOf("Praça I · usar ticket", "Praça II · usar ticket", "Agora não"), romano = "I"))
        assertNull(Praca.opcionDeBoleto(listOf("Praça I · usar ticket", "Praça II · usar ticket", "Agora não"), romano = "IV"))
    }

    @Test fun `un Sim solo vale si la Guardiana preguntó por usar un boleto y no habló de comprar`() {
        val pregunta = "Seu tempo de hoje acabou, e você tem 2 ticket(s). Cada um vale 30 minutos. Usar um agora?"
        assertEquals(1, Praca.opcionDeBoleto(listOf("Sim", "Não"), pregunta))
        assertEquals(2, Praca.opcionDeBoleto(listOf("Não", "Usar"), pregunta))
        // Sin hablar de boletos, sin la palabra «usar», o hablando de comprar o de la tienda: no.
        assertNull(Praca.opcionDeBoleto(listOf("Sim", "Não"), "Quer entrar na Praça de EXP?"))
        assertNull(Praca.opcionDeBoleto(listOf("Sim", "Não"), "Você tem 2 tickets."))
        assertNull(Praca.opcionDeBoleto(listOf("Sim", "Não"), "Seu tempo acabou. Quer comprar um ticket e usar agora?"))
        assertNull(Praca.opcionDeBoleto(listOf("Sim", "Não"), "Seu tempo acabou. Usar um ticket da RO Shop (RO Cash)?"))
        // Dos confirmaciones: no se sabe cuál.
        assertNull(Praca.opcionDeBoleto(listOf("Sim", "Usar", "Não"), pregunta))
    }

    // ── La visita ────────────────────────────────────────────────────────────────────────────

    @Test fun `con el tiempo acabado y boletos, entra con uno y después elige su piso`() {
        cazandoConPracas()
        assertFalse(sesion.irAPraca(exp()), "sin pedir el boleto, no va: no está libre")
        conLaGuardiana()
        assertTrue("Plaza de EXP: pauso el bot y voy con la Guardiana de la Plaza con un boleto" in lineas(), lineas())
        llega(dialogo(9001, "Seu tempo de hoje acabou, e você tem 2 ticket(s). Cada um vale 30 minutos. Usar um agora?"), menu(9001, "Sim:Não"))
        assertEquals(listOf(1), menusElegidos())
        assertTrue(sesion.pracaActiva!!.boletoUsado)
        assertTrue("Plaza de EXP: uso un boleto (30 min más): elijo «Sim»." in lineas(), lineas())
        // Lo que sigue es una visita como cualquiera: su piso.
        llega(dialogo(9001, "Pronto! Escolha o andar."), menu(9001, "Praça II · ^2E7D32+50% de EXP (sua):Praça I · ^B3611C+25% de EXP (inferior):Agora não"))
        assertEquals(listOf(1, 1), menusElegidos())
        llega(ServidorFalso.cambioDeMapa("praca_exp01.gat", 50, 50))
        assertEquals(MandadoDePraca.Fase.DENTRO, sesion.pracaActiva!!.fase)
    }

    @Test fun `la opción que nombra el boleto, en el mismo menú del piso`() {
        cazandoConPracas()
        conLaGuardiana()
        llega(dialogo(9001, "Seu tempo de hoje acabou."), menu(9001, "Usar ticket (30 minutos):Comprar ticket:Agora não"))
        assertEquals(listOf(1), menusElegidos())
        llega(ServidorFalso.cambioDeMapa("praca_exp01.gat", 50, 50))
        assertEquals(MandadoDePraca.Fase.DENTRO, sesion.pracaActiva!!.fase)
    }

    @Test fun `en una visita nunca usa dos boletos`() {
        cazandoConPracas()
        conLaGuardiana()
        llega(dialogo(9001, "Seu tempo de hoje acabou. Usar um ticket agora?"), menu(9001, "Sim:Não"))
        llega(dialogo(9001, "Ticket usado. Usar outro ticket agora?"), menu(9001, "Sim:Não"))
        assertEquals(listOf(1, 2), menusElegidos()) // el segundo, «Não»
        assertFalse(sesion.enMandado)
        assertEquals(MandadoDePraca.Resultado.NO_ENTRO, sesion.pracaActiva!!.resultado)
    }

    @Test fun `si la Guardiana no ofrece usar el boleto, no entra y no elige nada que pague`() {
        cazandoConPracas()
        conLaGuardiana()
        llega(dialogo(9001, "Seu tempo de hoje acabou. Compre um ticket na RO Shop."), menu(9001, "Comprar ticket:Agora não"))
        assertEquals(listOf(2), menusElegidos())
        assertFalse(sesion.pracaActiva!!.boletoUsado)
        assertTrue(sesion.pracaActiva!!.boletoSinOferta)
        assertEquals(MandadoDePraca.Resultado.NO_ENTRO, sesion.pracaActiva!!.resultado)
        assertTrue("no encuentro la opción para usar el boleto" in sesion.pracaActiva!!.fallo!!, sesion.pracaActiva!!.fallo)
    }

    @Test fun `usó el boleto y la Guardiana cerró sin llevarlo adentro - lo dice, y los 30 min quedan`() {
        cazandoConPracas()
        conLaGuardiana()
        llega(dialogo(9001, "Seu tempo de hoje acabou. Usar um ticket agora?"), menu(9001, "Sim:Não"))
        llega(ServidorFalso.fijo(0x00b6, Escritor(4).u32(9001).bytes()))
        vivo(10_000)
        assertTrue(sesion.pracaActiva!!.boletoUsado)
        assertFalse(sesion.pracaActiva!!.boletoSinOferta)
        assertEquals(MandadoDePraca.Resultado.NO_ENTRO, sesion.pracaActiva!!.resultado)
        assertTrue("usé el boleto y la Guardiana cerró la conversación sin llevarme adentro: sus 30 min quedan para la próxima visita" in sesion.pracaActiva!!.fallo!!, sesion.pracaActiva!!.fallo)
    }

    @Test fun `una visita sin boleto nunca lo gasta (como antes)`() {
        cazandoConPracas()
        conLaGuardiana(conBoleto = false)
        llega(dialogo(9001, "Seu tempo de hoje acabou, e você tem 2 ticket(s). Cada um vale 30 minutos. Usar um agora?"), menu(9001, "Sim:Não"))
        assertEquals(listOf(2), menusElegidos())
        assertFalse(sesion.pracaActiva!!.boletoUsado)
        assertEquals(MandadoDePraca.Resultado.NO_ENTRO, sesion.pracaActiva!!.resultado)
        assertTrue("sin boleto no entro" in sesion.pracaActiva!!.fallo!!, sesion.pracaActiva!!.fallo)
    }

    @Test fun `sin boletos, o sin que se haya acabado el tiempo, no hay visita con boleto`() {
        cazandoConPracas(boletos = 0)
        assertFalse(sesion.irAPraca(exp(), conBoleto = true))
        assertFalse(sesion.enMandado)
    }

    @Test fun `con el turno de la fila y el tiempo acabado - con boleto entra, sin él suelta el lugar`() {
        cazandoConPracas()
        llega(fila("""{"v":1,"praca":"exp","faixa":2,"vez":true,"prazoMs":60000}"""))
        assertTrue(sesion.irAPracaConTurno(conBoleto = true))
        assertTrue(sesion.pracaActiva!!.conBoleto)
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(dialogo(9001, "Seu tempo de hoje acabou."), menu(9001, "Usar ticket:Agora não"))
        llega(menu(9001, "Praça de EXP I:Praça de EXP II:Agora não"))
        assertEquals(listOf(1, 2), menusElegidos())
    }

    @Test fun `con el turno de la fila, el tiempo acabado y sin boleto, suelta el lugar`() {
        cazandoConPracas(boletos = 0)
        llega(fila("""{"v":1,"praca":"exp","faixa":2,"vez":true,"prazoMs":60000}"""))
        assertFalse(sesion.irAPracaConTurno(conBoleto = true))
        assertNull(sesion.turnoDePraca)
        assertTrue("Plaza de EXP: me tocó en la fila, pero se acabó el tiempo de hoy (solo con boleto): no entro y suelto el lugar." in lineas(), lineas())
    }

    // ── Cuándo toca ──────────────────────────────────────────────────────────────────────────

    @Test fun `cuándo toca una visita con boleto - solo la de EXP, con sus reglas y hasta 2 por día`() {
        val ahora = Instant.parse("2026-12-24T15:00:00Z").toEpochMilli()
        val l = Praca.leer(JSONArray(pracasJson(2)))!!
        val v = VisitasConBoleto()
        assertEquals("exp", v.plaza(l, "Angelito", puedeLaDeExp = true, ahora = ahora, esperaHasta = 0L)?.id)
        // No puede ir a la de EXP (el grupo lo espera, o es un apoyo puro que no caza ahí): tampoco con boleto.
        assertNull(v.plaza(l, "Angelito", puedeLaDeExp = false, ahora = ahora, esperaHasta = 0L))
        // Esperando por una visita que salió mal.
        assertNull(v.plaza(l, "Angelito", true, ahora, esperaHasta = ahora + 1))
        // Sin boletos, o con la plaza libre (va sin boleto, por la regla de siempre).
        assertNull(v.plaza(Praca.leer(JSONArray(pracasJson(0)))!!, "Angelito", true, ahora, 0L))
        assertNull(v.plaza(l.map { if (it.id == "exp") it.copy(motivo = null, restanteMs = 600_000) else it }, "Angelito", true, ahora, 0L))
        // La de MVP con boletos no entra en esta regla (la app todavía no pelea ahí).
        assertNull(v.plaza(l.filter { it.id == "mvp" }.map { it.copy(motivo = "pedir-bilhete") }, "Angelito", true, ahora, 0L))
        // Hasta 2 por día y por personaje (las que deja el juego); a la medianoche de Brasilia, de nuevo.
        repeat(Praca.VISITAS_CON_BOLETO_POR_DIA) { assertEquals("exp", v.plaza(l, "Angelito", true, ahora, 0L)?.id); v.anotar("Angelito", ahora) }
        assertEquals(2, Praca.VISITAS_CON_BOLETO_POR_DIA)
        assertEquals(2, v.hoy("angelito", ahora))
        assertNull(v.plaza(l, "Angelito", true, ahora, 0L))
        assertEquals("exp", v.plaza(l, "Otra", true, ahora, 0L)?.id)
        val manana = Instant.parse("2026-12-25T03:00:01Z").toEpochMilli()
        assertEquals(0, v.hoy("Angelito", manana))
        assertEquals("exp", v.plaza(l, "Angelito", true, manana, 0L)?.id)
        // La Guardiana no ofreció usarlo: hoy no más; mañana, sí.
        v.noMasHoy("Otra", ahora)
        assertNull(v.plaza(l, "Otra", true, ahora, 0L))
        assertEquals("exp", v.plaza(l, "Otra", true, manana, 0L)?.id)
    }
}
