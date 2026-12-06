package roidle.nucleo

import org.json.JSONObject
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La revisión de la sesión y los mandados de la v1.172: cada prueba reproduce lo que fallaba (y falla con el código de antes). */
class SesionRevisionV172Test {
    private val datos = DatosDelJuego.delRecurso()
    private val tabla = TablaDeTamanos.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private val sesion = Sesion(red, tabla) { eventos += it }
    private var reloj = 1_000_000L
    private val aid = 2000001L
    private val gid = 150001L

    @After fun limpiar() {
        CoordinadorDeGrupo.anotarEnPraca("Angelito", false); CoordinadorDeGrupo.anotarEnPraca("Spacing", false)
        CoordinadorDeGrupo.entrada = null
    }

    private fun pasar(ms: Long) { val fin = reloj + ms; while (reloj < fin) { reloj += 1000; sesion.tic(reloj) } }
    private fun llega(vararg paquetes: ByteArray) = sesion.alRecibir(red.ultima, paquetes.fold(ByteArray(0)) { a, b -> a + b })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
    /** Mantiene viva la conexión de mapa [ms] (un latido del servidor cada 10 s). */
    private fun vivo(ms: Long) { repeat((ms / 10_000).toInt()) { llega(ServidorFalso.pingLive()); pasar(10_000) } }
    private fun ordenes(): List<JSONObject> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_BOT_ACAO }.map { JSONObject(Lector(it, 4).resto()) }
    private fun viajes(): List<String> = red.enviados.map { it.second }.filter { Lector(it).u16() == Id.CZ_RAGIDLE_VIAJAR }.map { Lector(it, 2).cadena(16) }
    private fun respuesta(id: Int, extra: String = "") =
        ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"tipo":"resposta","requestId":$id,"ok":true,"erro":null,"problemas":[],"revisao":3$extra}""")
    /** Los teletransportes al líder (CZ 4074 {acao: teleportar}) desde el envío [desde]. */
    private fun teletransportes(desde: Int = 0) = red.enviados.drop(desde).map { it.second }
        .filter { Lector(it).u16() == GrupoPaquetes.CZ_RAGIDLE_LFG_ACAO && JSONObject(Lector(it, 4).resto()).optString("acao") == "teleportar" }.size

    /** Desde la cuenta hasta el mapa (prontera), con el personaje Novato (clase 0). */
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

    private fun entrar() { sesion.iniciar(Cuenta("angel_M", "secreta", ""), ConfigServidor(), reloj); login() }

    /** Tras una caída: espera el reintento y vuelve a entrar hasta el mapa. */
    private fun reentrar() {
        pasar(Sesion.ESPERAS[0] + 1_000)
        assertEquals(Paso.CUENTA, sesion.paso)
        login()
    }

    // ── Praças ──────────────────────────────────────────────────────────────────────────────────────────────────────────────

    private val pracasJson = """[{"id":"exp","nome":"Praça de EXP","nivelMinimo":10,"minutosFree":30,"restanteMs":1800000,"motivo":null,
        "faixas":[{"romano":"I","nivelMinimo":10,"aberta":true,"bonusPct":50}]}]"""
    private val catalogo = ServidorFalso.json(Id.ZC_RAGIDLE_CATALOGO,
        """{"parte":1,"partes":1,"fixo":"x","mapas":[{"mapa":"prt_fild01","rotulo":"Campo","monstros":[]}],"pracas":$pracasJson}""")
    private fun conTexto(id: Int, npc: Long, texto: String): ByteArray {
        val b = texto.toByteArray(Charsets.UTF_8) + 0
        return ServidorFalso.variable(id, Escritor(4 + b.size).u32(npc).crudo(b).bytes())
    }
    private fun menu(npc: Long, opciones: String) = conTexto(TiendaPaquetes.ZC_MENU_LIST, npc, opciones)
    private fun fila(json: String) = ServidorFalso.json(Id.ZC_RAGIDLE_FILA_DA_PRACA, json)

    /** Cazando en prt_fild01@c2, con el catálogo (y su Praça de EXP libre) y la conexión estable. */
    private fun cazandoConPracas() {
        entrar()
        sesion.viajarYCazar("prt_fild01@c2")
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        llega(catalogo)
        assertNotNull(sesion.pracas)
        vivo(70_000)
    }

    /** Va a la Praça de EXP y elige entrar en el menú de la Guardiã (queda esperando el cambio de mapa). */
    private fun hastaElegirEntrar() {
        assertTrue(sesion.irAPraca(sesion.pracas!!.first { it.id == "exp" }))
        pasar(9_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(menu(9001, "Praça de EXP I:Agora não"))
        assertEquals(MandadoDePraca.Fase.ENTRAR, sesion.pracaActiva!!.fase)
    }

    @Test fun `si el servidor la manda a un mapa de caza en vez de a la praca, la visita termina sin entrar`() {
        cazandoConPracas()
        sesion.esMapaDeCaza = { it.startsWith("prt_fild") || it.startsWith("pay_fild") }
        hastaElegirEntrar()
        // La praça está llena y el servidor la devuelve a un campo.
        llega(ServidorFalso.cambioDeMapa("pay_fild04.gat"))
        val v = sesion.pracaActiva!!
        // Antes quedaba «adentro» en el campo: los abates seguían llegando y la visita no terminaba nunca.
        assertEquals(MandadoDePraca.Fase.LISTO, v.fase)
        assertEquals(MandadoDePraca.Resultado.NO_ENTRO, v.resultado)
        assertNull(v.mapaPraca)
        assertFalse(sesion.enMandado)
        assertEquals("prt_fild01@c2", viajes().last()) // vuelve a cazar a su mapa
    }

    @Test fun `sin saber que mapas son de caza, volver a su mapa de caza tampoco cuenta como entrar`() {
        cazandoConPracas()
        hastaElegirEntrar()
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        assertEquals(MandadoDePraca.Resultado.NO_ENTRO, sesion.pracaActiva!!.resultado)
        assertFalse(sesion.enMandado)
        // Y la praça de verdad sí cuenta (aunque la app no diga qué mapas son de caza).
        vivo(10_000)
        llega(catalogo) // tras la visita se piden de nuevo
        hastaElegirEntrar()
        llega(ServidorFalso.cambioDeMapa("praca_exp01.gat", 50, 50))
        assertEquals(MandadoDePraca.Fase.DENTRO, sesion.pracaActiva!!.fase)
    }

    @Test fun `la praca cuenta como adentro aunque la app crea que todo es de caza`() {
        // Como en la app antes de que llegue el catálogo: lo que no conoce lo da por mapa de caza.
        cazandoConPracas()
        sesion.esMapaDeCaza = { true }
        hastaElegirEntrar()
        llega(ServidorFalso.cambioDeMapa("praca_exp01.gat", 50, 50))
        assertEquals(MandadoDePraca.Fase.DENTRO, sesion.pracaActiva!!.fase)
        assertTrue(sesion.enMandado)
    }

    @Test fun `tras entrar sola desde la fila, al salir vuelve a pedir las pracas`() {
        cazandoConPracas()
        sesion.esMapaDeCaza = { it.startsWith("prt_fild") }
        hastaElegirEntrar()
        llega(fila("""{"v":1,"praca":"exp","faixa":1,"posicao":3,"abrir":true}"""))
        assertEquals(MandadoDePraca.Fase.FILA, sesion.pracaActiva!!.fase)
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        pasar(1_000)
        assertNull(sesion.pracas) // entrar a la fila ya la dio por atendida: las pide de nuevo
        llega(catalogo)
        vivo(20_000)
        // Se abre una vaga y el servidor la mete sola; caza y, al acabarse su tiempo, la saca.
        llega(ServidorFalso.cambioDeMapa("praca_exp01.gat", 50, 50))
        assertEquals(MandadoDePraca.Fase.DENTRO, sesion.pracaActiva!!.fase)
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":true}"""))
        repeat(3) { llega(ServidorFalso.abate(500L + it, 1002)) }
        vivo(20_000)
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        assertEquals(MandadoDePraca.Resultado.BIEN, sesion.pracaActiva!!.resultado)
        val pedidos = red.idsEnviados().count { it == Id.CZ_RAGIDLE_PEDIR_CATALOGO }
        pasar(1_000)
        // Antes se quedaba la lista de antes de entrar, con el tiempo de hoy «libre», y la app podía volver a ir en balde.
        assertNull(sesion.pracas)
        assertEquals(pedidos + 1, red.idsEnviados().count { it == Id.CZ_RAGIDLE_PEDIR_CATALOGO })
    }

    // ── Catálogo ────────────────────────────────────────────────────────────────────────────────────────────────────────────

    @Test fun `una actualizacion del catalogo en partes no se completa con las partes del anterior`() {
        val a = ArmadorDeCatalogo()
        fun parte(n: Int, mapa: String) = """{"fixo":"f1","parte":$n,"partes":2,"mapas":[{"mapa":"$mapa","rotulo":"$mapa","monstros":[]}]}"""
        assertNull(a.agregar(parte(1, "viejo1")))
        assertEquals(listOf("viejo1", "viejo2"), a.agregar(parte(2, "viejo2"))!!.mapas.map { it.id })
        // La siguiente (misma fixo): con solo su parte 1 no está completa. Antes salía ya, mezclada con la parte 2 vieja.
        assertNull(a.agregar(parte(1, "nuevo1")))
        assertEquals(listOf("nuevo1", "nuevo2"), a.agregar(parte(2, "nuevo2"))!!.mapas.map { it.id })
    }

    // ── Mochila y botín ─────────────────────────────────────────────────────────────────────────────────────────────────────

    @Test fun `la pocion que toma otro jugador no cambia la mochila`() {
        entrar()
        llega(EquipoTest.normal(9, 501, 30))
        fun uso(quien: Long, quedan: Int) = ServidorFalso.fijo(Id.ZC_USE_ITEM_ACK2, Escritor(13).u16(9).u32(501).u32(quien).u16(quedan).u8(1).bytes())
        // Otro jugador de alrededor se toma la última de su índice 9: antes se borraba nuestra pila del mismo índice.
        llega(uso(2000777L, 0))
        assertEquals(30, sesion.mochila.cantidad(501))
        llega(uso(2000777L, 4))
        assertEquals(30, sesion.mochila.cantidad(501))
        // La nuestra sí cuenta.
        llega(uso(aid, 29))
        assertEquals(29, sesion.mochila.cantidad(501))
    }

    /** ZC_ITEM_PICKUP_ACK7 entero (69 bytes), recogido sin refino ni cartas. */
    private fun recogido(indice: Int, item: Int, cantidad: Int): ByteArray {
        val e = Escritor(69).u16(Id.ZC_ITEM_PICKUP_ACK7).u16(indice).u16(cantidad).u32(item.toLong()).u8(1).u8(0).u8(0)
            .u32(0).u32(0).u32(0).u32(0).u32(0).u8(3).u8(0).u32(0).u16(0)
        repeat(5) { e.u16(0).u16(0).u8(0) }
        return e.u8(0).u16(0).bytes()
    }

    @Test fun `lo recogido adentro de una praca cuenta como botin y lo comprado en la tienda no`() {
        cazandoConPracas()
        hastaElegirEntrar()
        llega(ServidorFalso.cambioDeMapa("praca_exp01.gat", 50, 50))
        assertTrue(sesion.enMandado)
        llega(recogido(12, 909, 3))
        // Antes no contaba: la praça también es un mandado.
        assertEquals(listOf(909 to 3), eventos.filterIsInstance<Evento.Recogido>().map { it.itemId to it.cantidad })
        // Sale, vuelve a su mapa y va a la tienda: lo comprado entra a la mochila pero no es botín.
        llega(ServidorFalso.cambioDeMapa("prontera.gat", 150, 179))
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        assertFalse(sesion.enMandado || sesion.viajando)
        sesion.irDeCompras(MandadoDeTienda(Tienda("t", "Tienda", "Vendedor", "prontera", 150, 150, mapOf(501 to 50)), { false }, listOf(501 to 5), 1000, "prt_fild01@c2", null))
        assertTrue(sesion.enMandado)
        llega(recogido(13, 501, 5))
        assertEquals(listOf(909 to 3), eventos.filterIsInstance<Evento.Recogido>().map { it.itemId to it.cantidad })
        assertEquals(5, sesion.mochila.cantidad(501))
    }

    // ── Estados ─────────────────────────────────────────────────────────────────────────────────────────────────────────────

    @Test fun `al volver a entrar al mapa se sueltan los estados de antes`() {
        entrar()
        llega(ServidorFalso.fijo(406, Escritor(7).u16(12).u32(aid).u8(1).bytes())) // ZC_MSG_STATE_CHANGE: un estado puesto
        assertEquals(mapOf(12 to 0), eventos.filterIsInstance<Evento.Estados>().last().activos)
        sesion.alCerrar(red.ultima, 1006, "")
        reentrar()
        // Antes seguía activo: venció mientras estaba desconectada y el servidor ya no lo manda.
        assertEquals(emptyMap(), eventos.filterIsInstance<Evento.Estados>().last().activos)
    }

    // ── Personajes ──────────────────────────────────────────────────────────────────────────────────────────────────────────

    private fun hastaLaPrimeraPagina(personaje: String) {
        sesion.iniciar(Cuenta("angel_M", "secreta", personaje), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        // El estado del PIN llega antes que las páginas (dos).
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(2), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, "Angelito", 12, 0, "prontera")))
    }

    @Test fun `el personaje de la segunda pagina se elige aunque el PIN llegue antes que las paginas`() {
        hastaLaPrimeraPagina("Herrero")
        // Antes: «No encontré el personaje» con la primera página, y se detenía para siempre.
        assertEquals(Paso.PERSONAJES, sesion.paso)
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(150002, 3, "Herrero", 55, 10, "pay_fild07")))
        assertTrue("Entrando con Herrero (ranura 3)." in lineas(), lineas())
        assertEquals(1, red.idsEnviados().count { it == Id.CH_SELECT_CHAR })
    }

    @Test fun `si el personaje no esta en ninguna pagina se detiene a los 3 s sin otra`() {
        hastaLaPrimeraPagina("Nadie")
        assertEquals(Paso.PERSONAJES, sesion.paso)
        pasar(4_000)
        assertEquals(Paso.DETENIDO, sesion.paso)
        assertEquals("No encontré el personaje «Nadie». Hay: Angelito (ranura 0).", eventos.filterIsInstance<Evento.Detenida>().single().motivo)
    }

    // ── Config del bot ──────────────────────────────────────────────────────────────────────────────────────────────────────

    private val nueva = JSONObject().put("v", 1).put("cacar", true).put("marca", "nueva")

    /** Llega a prt_fild01 con [nueva] para guardar (y encender al guardarla); devuelve el «aplicar». */
    private fun llegarConConfig(): JSONObject {
        entrar()
        vivo(70_000)
        sesion.viajarYCazar("prt_fild01@c2", nueva)
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        return ordenes().last().also { assertEquals("aplicar", it.getString("verbo")) }
    }

    /** Con la conexión viva, espera (hasta 2 min) el siguiente «aplicar» después de [despuesDe] y lo devuelve. */
    private fun reintentoDe(despuesDe: Int): JSONObject {
        fun nuevo() = ordenes().lastOrNull { it.getString("verbo") == "aplicar" && it.getInt("requestId") > despuesDe }
        var n = 0
        while (nuevo() == null && n++ < 120) { llega(ServidorFalso.pingLive()); pasar(1_000) }
        return assertNotNull(nuevo(), lineas())
    }

    @Test fun `un guardado sin respuesta y sin revision actual se reintenta y al guardarse enciende el bot`() {
        val aplicar = llegarConConfig()
        // Ni el guardado ni la revisión contestan (la conexión sigue viva).
        repeat(25) { llega(ServidorFalso.pingLive()); pasar(1_000) }
        assertTrue("no llegó la revisión actual" in lineas(), lineas())
        // Antes no quedaba nada que reintentar (aunque decía «la reintento en 1 min») y el vigía podía encender con la vieja.
        assertEquals("nueva", sesion.configSinGuardar?.optString("marca"))
        val reintento = reintentoDe(aplicar.getInt("requestId"))
        assertEquals("nueva", reintento.getJSONObject("config").optString("marca"))
        llega(respuesta(reintento.getInt("requestId")))
        assertEquals("ligar", ordenes().last().getString("verbo"))
        assertNull(sesion.configSinGuardar)
    }

    @Test fun `si el servidor ya tiene la config del guardado sin respuesta, la da por guardada y enciende`() {
        val aplicar = llegarConConfig()
        repeat(12) { llega(ServidorFalso.pingLive()); pasar(1_000) }
        val refresco = ordenes().first { it.getInt("requestId") > aplicar.getInt("requestId") }
        assertEquals("pedir", refresco.getString("verbo"))
        // Solo se perdió la respuesta: el servidor la tiene (con su almacén y en otro orden).
        llega(respuesta(refresco.getInt("requestId"), ""","ligado":false,"config":{"marca":"nueva","armazem":{"ligado":false},"cacar":true,"v":1}"""))
        assertEquals("ligar", ordenes().last().getString("verbo")) // antes no encendía
        assertNull(sesion.configSinGuardar)
        assertFalse(sesion.configuracionPendiente)
    }

    @Test fun `si el servidor no tiene la config del guardado sin respuesta, la reintenta y no enciende`() {
        val aplicar = llegarConConfig()
        repeat(12) { llega(ServidorFalso.pingLive()); pasar(1_000) }
        val refresco = ordenes().first { it.getInt("requestId") > aplicar.getInt("requestId") }
        llega(respuesta(refresco.getInt("requestId"), ""","ligado":false,"config":{"v":1,"cacar":true,"marca":"vieja"}"""))
        // Antes se soltaba sin más (y el vigía de la app encendía el bot con la vieja).
        assertEquals("nueva", sesion.configSinGuardar?.optString("marca"))
        assertTrue(ordenes().none { it.getString("verbo") == "ligar" })
    }

    @Test fun `si se cae la conexion con un guardado en vuelo lo reintenta al volver y luego enciende`() {
        val aplicar = llegarConConfig()
        sesion.alCerrar(red.ultima, 1006, "") // antes de la respuesta
        reentrar()
        // Antes se borraba al reconectar: el viaje ya había llegado, así que nada la volvía a guardar.
        assertEquals("nueva", sesion.configSinGuardar?.optString("marca"))
        val reintento = reintentoDe(aplicar.getInt("requestId"))
        assertEquals("nueva", reintento.getJSONObject("config").optString("marca"))
        llega(respuesta(reintento.getInt("requestId")))
        assertEquals("ligar", ordenes().last().getString("verbo"))
    }

    @Test fun `la orden de encender al guardar no sobrevive a un mandado`() {
        val aplicar = llegarConConfig()
        // Antes de la respuesta empieza una compra: apaga el bot y va a la ciudad.
        sesion.irDeCompras(MandadoDeTienda(Tienda("t", "Tienda", "Vendedor", "prontera", 150, 150, mapOf(501 to 50)), { false }, listOf(501 to 5), 1000, "prt_fild01@c2", null))
        assertEquals("desligar", ordenes().last().getString("verbo"))
        llega(respuesta(aplicar.getInt("requestId")))
        // Antes la respuesta encendía el bot en plena compra.
        assertTrue(ordenes().none { it.getString("verbo") == "ligar" }, ordenes().toString())
        assertTrue(sesion.enMandado)
    }

    @Test fun `apagar el bot mientras pregunta los canales no sale de viaje`() {
        entrar()
        sesion.viajarYCazar("prt_fild01")
        assertEquals(Id.CZ_RAGIDLE_PEDIR_MONSTROS, red.idsEnviados().last())
        sesion.apagarBot()
        pasar(5_000)
        // Antes viajaba igual a los 4 s (sin encender el bot al llegar).
        assertEquals(emptyList(), viajes())
        assertFalse(sesion.viajando)
    }

    // ── Red ─────────────────────────────────────────────────────────────────────────────────────────────────────────────────

    @Test fun `un paquete corto que se repite no frena la red confiable ni llena la bitacora`() {
        entrar()
        val corto = ServidorFalso.variable(TiendaPaquetes.ZC_MENU_LIST, ByteArray(0)) // sin el NPC: faltan bytes al leerlo
        repeat(8) { llega(ServidorFalso.pingLive(), corto); pasar(10_000) }
        // Antes cada uno volvía a contar los 60 s: con uno cada 10 s la red nunca quedaba asentada.
        assertTrue(sesion.protocoloEstable)
        assertEquals(1, lineas().lines().count { it.startsWith("No pude leer el paquete 0x00b7") }, lineas())
    }

    // ── Cambio de clase ─────────────────────────────────────────────────────────────────────────────────────────────────────

    private fun entidad(npc: Long, nombre: String, x: Int, y: Int): ByteArray {
        val e = Escritor(104).u8(6).u32(npc).u32(0)
        repeat(59 - 9) { e.u8(0) }
        TiendaPaquetes.escribirPos(e, x, y)
        e.u8(0).u8(0).u8(0).u16(0).u16(0).u32(0).u32(0).u8(0).u16(0).cadena(nombre, 24)
        return ServidorFalso.variable(TiendaPaquetes.ZC_NOTIFY_STANDENTRY11, e.bytes())
    }

    @Test fun `una caida en la visita al Mestre no cuenta como fallida y vuelve a cazar`() {
        entrar()
        sesion.esMapaDeCaza = { it.startsWith("prt_fild") }
        llega(ServidorFalso.cambioDeMapa("prt_fild08.gat"))
        val esp = datos.clases.getValue("Swordman")
        val ir = PasoDeClase.IrAlMestre(esp, "Espadachim", esp.troca?.mestre, "Mestre dos Espadachins", "izlude_in", "mestre-espadachim")
        pasar(1_000)
        assertNull(sesion.iniciarCambioDeClase(ir, PlanDeClase.otras("Novice", "Swordman", datos.clases)))
        llega(ServidorFalso.json(Id.ZC_RAGIDLE_BOT, """{"v":1,"ligado":false}"""))
        pasar(1_000)
        llega(ServidorFalso.cambioDeMapa("izlude_in.gat", 74, 170), entidad(5001L, "Mestre dos Espadachins", 74, 172))
        pasar(3_000)
        assertEquals(MandadoDeClase.Fase.DIALOGO, sesion.claseActiva!!.fase)
        sesion.alCerrar(red.ultima, 1006, "") // se cae hablando con el Mestre
        reentrar()
        vivo(70_000)
        // Antes, al reconectar, su diálogo vencía: un fallo y la app esperaba 10 min para volver con el Mestre.
        assertEquals(0, sesion.claseFallos)
        assertTrue(sesion.claseActiva!!.terminado)
        assertFalse(sesion.enMandado)
        assertTrue(viajes().any { it.startsWith("prt_fild08") }, viajes().toString())
    }

    // ── Grupo ───────────────────────────────────────────────────────────────────────────────────────────────────────────────

    private fun grupo(liderEn: String, yoEn: String) = ServidorFalso.variable(GrupoPaquetes.ZC_RAGIDLE_GRUPO,
        ("""{"eu":{"souLider":false},"grupo":{"exp":1,"itens":0,"membros":[""" +
            """{"nome":"Spacing","mapa":"$liderEn","online":true,"vivo":true,"ehLider":true,"souEu":false},""" +
            """{"nome":"Angelito","mapa":"$yoEn","online":true,"vivo":true,"ehLider":false,"souEu":true}]}}""").toByteArray())
    private fun llamada(pedido: Int) = ServidorFalso.json(GrupoPaquetes.ZC_RAGIDLE_CHAMADA, """{"fase":"aberto","pedido":$pedido,"lider":"Spacing","mapa":"pay_fild04@c1"}""")
    private fun respuestasALlamadas() = red.enviados.map { it.second }.filter { Lector(it).u16() == GrupoPaquetes.CZ_RAGIDLE_GRUPO_ACAO }
        .map { JSONObject(Lector(it, 4).resto()) }.filter { it.optString("acao") == "responder-chamada" }

    /** Un acompañante en el mapa de su prueba (prt_fild02) y su líder cazando en otro (pay_fild04). */
    private fun acompananteEnSuPrueba(liderEnNavegador: Boolean) {
        entrar()
        sesion.esMapaDeCaza = { it.startsWith("prt_fild") || it.startsWith("pay_fild") }
        sesion.configDeGrupo = ConfigDeGrupo(true, "Spacing", setOf("Spacing", "Angelito"), liderExterno = liderEnNavegador)
        llega(ServidorFalso.cambioDeMapa("prt_fild02.gat"))
    }

    private fun sinSeguirAlLiderUnMinutoYDespuesSi(liderEnNavegador: Boolean) {
        acompananteEnSuPrueba(liderEnNavegador)
        sesion.noSeguirAlLider = true
        val antes = red.enviados.size
        repeat(7) { llega(ServidorFalso.pingLive(), grupo("pay_fild04", "prt_fild02")); pasar(10_000) }
        // Antes su propio coordinador lo teletransportaba con el líder (a los 25 s; con el líder en el navegador, a los 15 s).
        assertEquals(0, teletransportes(antes), lineas())
        assertTrue(viajes().none { it.startsWith("pay_fild04") }, viajes().toString())
        // Terminada la prueba, lo sigue como antes (y con el teletransporte: sus intentos no se gastaron).
        sesion.noSeguirAlLider = false
        repeat(2) { llega(ServidorFalso.pingLive(), grupo("pay_fild04", "prt_fild02")); pasar(10_000) }
        assertEquals(1, teletransportes(antes), lineas())
    }

    @Test fun `en su prueba de clase el acompanante no se va con el lider`() = sinSeguirAlLiderUnMinutoYDespuesSi(liderEnNavegador = false)

    @Test fun `en su prueba de clase el acompanante no se va con el lider del navegador`() = sinSeguirAlLiderUnMinutoYDespuesSi(liderEnNavegador = true)

    @Test fun `en su prueba de clase el acompanante no acepta la llamada del lider`() {
        acompananteEnSuPrueba(liderEnNavegador = false)
        llega(grupo("pay_fild04", "prt_fild02"))
        sesion.noSeguirAlLider = true
        sesion.porQueNoSigo = "estoy en mi prueba de clase"
        llega(llamada(7))
        assertEquals(false, respuestasALlamadas().single().getBoolean("vai"))
        assertTrue("no voy (estoy en mi prueba de clase)" in lineas(), lineas())
        assertFalse(sesion.viajando)
    }

    @Test fun `seguir al lider no cambia el destino de un viaje que lleva su config`() {
        entrar()
        sesion.esMapaDeCaza = { it.startsWith("prt_fild") || it.startsWith("pay_fild") }
        sesion.configDeGrupo = ConfigDeGrupo(true, "Spacing", setOf("Spacing", "Angelito"))
        llega(grupo("pay_fild04", "prontera"))
        // Como la vuelta de la tienda: a su mapa con la config de las pociones compradas.
        val antes = red.enviados.size
        sesion.viajarYCazar("prt_fild01@c2", JSONObject().put("v", 1).put("marca", "pociones"))
        pasar(1_000) // el grupo revisa: el líder está en otro mapa
        llega(llamada(8)) // y el líder llama
        // Antes se iba con el líder y tiraba la config: las pociones nunca llegaban a las listas del bot.
        assertEquals(0, teletransportes(antes), lineas())
        assertEquals(false, respuestasALlamadas().single().getBoolean("vai"))
        llega(ServidorFalso.cambioDeMapa("prt_fild01.gat"))
        val aplicar = ordenes().last()
        assertEquals("aplicar", aplicar.getString("verbo"))
        assertEquals("pociones", aplicar.getJSONObject("config").optString("marca"))
        llega(respuesta(aplicar.getInt("requestId")))
        assertEquals("ligar", ordenes().last().getString("verbo"))
        // Ya guardada, el grupo lo lleva con el líder.
        repeat(4) { llega(ServidorFalso.pingLive(), grupo("pay_fild04", "prt_fild01")); pasar(10_000) }
        assertEquals(1, teletransportes(antes), lineas())
    }
}
