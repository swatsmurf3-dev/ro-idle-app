package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.339, la revisión de errores del área 1 (la sesión) y de lo nuevo de `main` (v1.334–v1.335): adentro de la Plaza de EXP se usa la
 * Bonificación de EXP (1 hora), como dice la v1.264; el viaje al Maestro en la Valquiria con la cuenta en la fila de la plaza no es
 * «el servidor me metió desde la fila»; y quien muere en la Sala de MVP vuelve a su mapa sin pedir después un viaje a la arena.
 */
class LaSesionV339Test {
    private val datos = DatosDelJuego.delRecurso()
    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L
    private val npc = 110_000_555L

    @After fun limpiar() { CoordinadorDeGrupo.anotarEnPraca("Angelito", false) }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun enviados(id: Int) = red.enviados.map { it.second }.filter { Lector(it).u16() == id }
    private fun viajes(): List<String> = enviados(Id.CZ_RAGIDLE_VIAJAR).map { Lector(it, 2).cadena(16) }
    private fun conTexto(id: Int, quien: Long, texto: String): ByteArray {
        val b = texto.toByteArray(Charsets.UTF_8) + 0
        return ServidorFalso.variable(id, Escritor(4 + b.size).u32(quien).crudo(b).bytes())
    }
    private fun menu(quien: Long, opciones: String) = conTexto(TiendaPaquetes.ZC_MENU_LIST, quien, opciones)
    private fun dialogo(quien: Long, texto: String) = conTexto(TiendaPaquetes.ZC_SAY_DIALOG, quien, texto)
    private fun fila(json: String) = ServidorFalso.json(Id.ZC_RAGIDLE_FILA_DA_PRACA, json)
    private fun bot(ligado: Boolean) = ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":$ligado}""")
    private fun recogido(indice: Int, id: Int, n: Int): ByteArray {
        val e = Escritor(70).u16(Id.ZC_ITEM_PICKUP_ACK8).u16(indice).u16(n).u32(id.toLong()).u8(1).u8(0)
            .u32(0).u32(0).u32(0).u32(0).u32(0).u8(3).u8(0).u32(0).u16(0)
        repeat(5) { e.u16(0).u16(0).u8(0) }
        return e.u8(0).u16(0).u8(0).u8(0).bytes()
    }

    /** Desde la cuenta hasta el mapa (prontera), con el personaje Principiante de nivel 12. */
    private fun login() {
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 0, "prontera")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "prontera", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    // ── La Plaza de EXP ─────────────────────────────────────────────────────────────────────────────────────────────────────

    private val pracasJson = """[{"id":"exp","nome":"Praça de EXP","nivelMinimo":10,"minutosFree":30,"restanteMs":1800000,"motivo":null,
        "faixas":[{"romano":"I","nivelMinimo":10,"aberta":true,"bonusPct":50}]}]"""
    private val catalogo = ServidorFalso.json(Id.ZC_RAGIDLE_CATALOGO,
        """{"parte":1,"partes":1,"fixo":"x","mapas":[{"mapa":"prt_fild01","rotulo":"Campo","monstros":[]}],"pracas":$pracasJson}""")

    /** Cazando en prt_fild01@c2, con el catálogo (y su Plaza de EXP libre) y la conexión estable. */
    private fun cazandoConPlaza() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        login()
        sesion.esMapaDeCaza = { it.startsWith("prt_fild") }
        sesion.viajarYCazar("prt_fild01@c2")
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        llega(catalogo)
        assertNotNull(sesion.pracas)
        vivo(70_000)
    }

    /** Va a la Plaza de EXP y elige entrar en el menú de la Guardiana (queda esperando el cambio de mapa). */
    private fun hastaElegirEntrar() {
        assertTrue(sesion.irAPraca(sesion.pracas!!.first { it.id == "exp" }))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(menu(9001, "Praça de EXP I:Agora não"))
        assertEquals(MandadoDePraca.Fase.ENTRAR, sesion.pracaActiva!!.fase)
    }

    @Test fun `adentro de la Plaza de EXP usa la Bonificacion de EXP de 1 hora`() {
        cazandoConPlaza()
        hastaElegirEntrar()
        llega(ServidorFalso.cambioDeMapa("praca_exp01.gat", 50, 50))
        assertEquals(MandadoDePraca.Fase.DENTRO, sesion.pracaActiva!!.fase)
        llega(bot(true))
        repeat(3) { llega(ServidorFalso.abate(500L + it, 1002)) }
        vivo(70_000)
        assertEquals(MandadoDePraca.Fase.DENTRO, sesion.pracaActiva!!.fase)
        // Una Bonificación de EXP (1 hora) en la mochila, en el lugar 9.
        llega(recogido(9, BonoDeExp.BONO_HORA, 1))
        pasar(5_000)
        // La usa (CZ_USE_ITEM2 con su lugar y la cuenta, como el cliente). Antes no se usaba nunca: la visita a la plaza cuenta como
        // mandado y `usarObjeto` no usaba nada durante un mandado, aunque `ticBonoDeExp` la elegía justo para la plaza.
        val uso = enviados(0x0439)
        assertEquals(1, uso.size, lineas())
        assertEquals(9, Lector(uso.single(), 2).u16())
        assertTrue("lo uso en la Plaza de EXP" in lineas(), lineas())
        // La visita sigue contando como mandado: lo demás (las compras, los otros mandados) no empieza adentro.
        assertTrue(sesion.enMandado)
    }

    @Test fun `la visita al Maestro en la Valquiria no cuenta como entrar desde la fila de la plaza`() {
        cazandoConPlaza()
        hastaElegirEntrar()
        // La plaza está llena: queda en la fila y vuelve a cazar mientras espera.
        llega(fila("""{"v":1,"praca":"exp","faixa":1,"posicao":3,"abrir":true}"""))
        assertEquals(MandadoDePraca.Fase.FILA, sesion.pracaActiva!!.fase)
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        vivo(20_000)
        assertFalse(sesion.enMandado)
        // Le toca renacer: la Valquiria está en «valkyrie», que no es un mapa de caza ni una ciudad.
        val nh = datos.clases.getValue("Novice_High")
        val ir = PasoDeClase.IrAlMestre(nh, "Aprendiz T", nh.troca?.mestre, "Valquíria", "valkyrie", null)
        assertNull(sesion.iniciarCambioDeClase(ir, PlanDeClase.otras("Knight", "Novice_High", datos.clases)))
        llega(bot(false))
        pasar(1_000)
        assertEquals("valkyrie", viajes().last())
        llega(ServidorFalso.cambioDeMapa("valkyrie.gat", 48, 84))
        // Antes: «Plaza de EXP: se abrió un lugar y el servidor me metió desde la fila (valkyrie).», la fila olvidada (el servidor le
        // seguía guardando el lugar) y el bot encendido con la config de adentro en medio de la visita al Maestro.
        assertTrue("me metió desde la fila" !in lineas(), lineas())
        assertEquals(MandadoDePraca.Fase.FILA, sesion.pracaActiva!!.fase)
        assertNotNull(sesion.filaDePraca)
        assertFalse(sesion.claseActiva!!.terminado)
    }

    // ── La Sala de MVP ──────────────────────────────────────────────────────────────────────────────────────────────────────

    private val eddga = datos.monstruos.values.first { it.jefe && it.nombrePt == "Eddga" }
    private val juzgar: (MonstruoInfo) -> SalaDeMvp.Juicio = { m ->
        SalaDeMvp.Juicio(m, 70, 500.0, null, 9_000.0, null, if (m.id == eddga.id) 1.0 else 5.0, if (m.id == eddga.id) null else "no")
    }
    private val adentro = JSONObject().put("cacar", true).put("especiesVetadas", JSONArray())
    private val alVolver = JSONObject().put("cacar", true).put("especiesVetadas", JSONArray().put(1002))

    @Test fun `si muere en la Sala de MVP vuelve a su mapa y no pide despues un viaje a la arena`() {
        sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj)
        login()
        sesion.viajarYCazar("prt_fild01@c2")
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        vivo(70_000)
        llega(recogido(7, Praca.MONEDA_DE_MVP, 1))
        assertTrue(sesion.irALaSalaDeMvp(datos, juzgar, adentro, alVolver))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        pasar(4_000)
        llega(dialogo(npc, "MVPs desta semana"), menu(npc, "Osíris:Eddga:Ver quem ainda vai sair:Cancelar"))
        llega(ServidorFalso.cambioDeMapa("sala_mvp.gat", 50, 50))
        assertTrue(sesion.monedaActiva?.adentro == true)
        llega(ServidorFalso.parametro(6, 5000), ServidorFalso.parametro(5, 5000))
        vivo(30_000)
        // Cae contra el MVP; pide salir de la sala y el juego la deja en Prontera, revivida.
        llega(ServidorFalso.parametro(5, 0))
        vivo(20_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179), ServidorFalso.parametro(5, 2500))
        assertEquals(MandadoDeMoneda.Resultado.MUERTE, sesion.monedaActiva!!.resultado)
        assertEquals("prt_fild01", viajes().last().substringBefore('@'))
        val antes = viajes().size
        vivo(30_000)
        // Antes, 5 s después de revivir: «Reviví: vuelvo a cazar en sala_mvp.» y el pedido de viaje a la arena, que pisaba la vuelta (con
        // la config de antes de entrar) a su mapa.
        assertTrue("vuelvo a cazar en sala_mvp" !in lineas(), lineas())
        assertTrue(viajes().drop(antes).none { it.startsWith("sala_mvp") }, viajes().toString())
        // Ni los canales de la arena (lo que pide `viajarYCazar` antes del viaje).
        assertTrue(enviados(Id.CZ_RAGIDLE_PEDIR_MONSTROS).none { Lector(it, 2).cadena(16).startsWith("sala_mvp") })
    }
}
