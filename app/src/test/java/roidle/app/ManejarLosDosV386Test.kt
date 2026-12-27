package roidle.app

import android.os.Handler
import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import roidle.app.MandoEntreTelefonos.Alla
import roidle.app.ui.CambioBot
import roidle.app.ui.EstadoPj
import roidle.app.ui.Pestana
import roidle.app.ui.Seccion
import roidle.app.ui.VistaPersonaje
import roidle.caza.LadoDeLaCaza
import roidle.caza.MandoDeLaApp
import roidle.caza.RedOkHttp
import roidle.nucleo.Atributos
import roidle.nucleo.CodigoDelGrupo
import roidle.nucleo.Cuenta
import roidle.nucleo.CuentaCompartida
import roidle.nucleo.DecisionCompartida
import roidle.nucleo.EditarConfig
import roidle.nucleo.EnMochila
import roidle.nucleo.EntreTelefonos
import roidle.nucleo.EstadoDeGrupo
import roidle.nucleo.Evento
import roidle.nucleo.ListaDeMisiones
import roidle.nucleo.LoQueHaceCadaUno
import roidle.nucleo.MandoDelGrupo.Ficha
import roidle.nucleo.MandoDelGrupo.Pedido
import roidle.nucleo.MandoDelGrupo.Respuesta
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.Mision
import roidle.nucleo.Objetivo
import roidle.nucleo.Paso
import roidle.nucleo.QueLeToca
import roidle.nucleo.Red
import roidle.nucleo.RedLocal
import roidle.nucleo.Sesion
import roidle.nucleo.SkillDelBot
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.TusGrupos
import roidle.nucleo.TusGrupos.OtroTelefono
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.Executors

/**
 * v1.386, con la app de verdad. En el teléfono que sigue al otro (Angel: «que las opciones del otro teléfono … se desabiliten» y «quiero todo el panel de farmear
 * cartas, álbum etc»): sus opciones generales no se tocan, manda las fichas de los del grupo y hace lo que se toca en el que lleva el grupo. En el que lo lleva
 * («verlos también aquí … y poder activar o desactivar sus opciones»): salen los cuatro, cada uno con su ficha, y lo que se toca en la de uno del otro se le pide.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w396dp-h4200dp-xhdpi")
class ManejarLosDosV386Test : DosTelefonosEnLaApp() {
    private var andando: Andando? = null

    override fun deCero() {
        andando?.parar(); andando = null
        super.deCero()
        MandoEntreTelefonos.olvidar(); MandoEntreTelefonos.aLaVista = false; LosDeAlla.fichas = emptyList(); LosDeAlla.sinLeer = false
        Preferencias.guardarAjustesPropios(ctx.almacenes, null)
        listOf("Arkan", "Bruma", "Lumen", "Vesper").forEach { q ->
            LoQueHaceCadaUno.PARTES.forEach { Preferencias.guardarDeCadaUno(ctx, q, it.clave, true) }
            Preferencias.guardarPausado(ctx, q, false); Preferencias.guardarBuild(ctx, q, null); Preferencias.guardarLimiteRefino(ctx, q, ESPADA, null)
        }
        (0 until TusGrupos.CUENTAS).forEach { Credenciales.guardarSoloApoyoDelLugar(ctx, it, false) }
        Autopiloto.modo = Autopiloto.Modo.AUTO; Autopiloto.build = null; Registro.config = null; Registro.configOriginal = null; Registro.mochila = emptyList(); Registro.skills = emptyList()
        Registro.atributos = null; Registro.misiones = null; Registro.piloto.limpiar()
        (Registro.leer("parametros") as MutableMap<*, *>).clear()
    }

    private fun Any.campo(n: String) = generateSequence<Class<*>>(javaClass) { it.superclass }.mapNotNull { c -> c.declaredFields.firstOrNull { it.name == n } }.first().apply { isAccessible = true }
    private fun Any.leer(n: String): Any? = campo(n).get(this)
    private fun Any.poner(n: String, v: Any?) = campo(n).set(this, v)

    private val ESPADA = 1101
    private fun config(ataque: Int) = JSONObject("""{"cacar":true,"coleta":{"ligada":true,"raio":12,"ignorar":[]},"skills":{"geral":[{"skillId":$ataque,"nivel":"aprendido"}]},
        "sobrevivencia":{"pocoesHp":{"itens":[501],"abaixoDe":50,"auto":false}}}""")
    private fun mision(id: String, lista: Boolean) = Mision(id, "Contrato: $id", "", "tablero", "em-andamento", true, lista, true, false, 0, "", null,
        listOf(Objetivo("matar-1002", "Cazar 30", if (lista) 30 else 3, 30, "pay_fild01", null, null)), emptyList())

    /** La caza andando sin servidor, con las cuentas de este teléfono en un mapa: lo que se le manda a cada sesión queda en ella. */
    private inner class Andando(val quienes: List<String>) {
        private val sinRed = object : Red {
            override fun abrir(url: String) = 1
            override fun enviar(conexion: Int, datos: ByteArray) {}
            override fun cerrar(conexion: Int) {}
        }
        private val lado = object : LadoDeLaCaza {
            override fun enCurso(texto: String) = true
            override fun avisar(id: Int, titulo: String, texto: String) {}
            override fun despierto(si: Boolean) {}
            override fun termino() {}
            override fun alReloj(tranquilo: Boolean) {}
            override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
        }
        private val hilo = Executors.newSingleThreadScheduledExecutor()
        private val caza = Caza(ctx.almacenes, lado)
        private val sesiones = HashMap<String, Sesion>()
        operator fun get(quien: String) = sesiones.getValue(quien)

        init {
            val clases = mapOf("Arkan" to 7, "Bruma" to 8, "Lumen" to 11, "Vesper" to 24)
            val suyos = Atributos(50, 40, 40, 10, 40, 5)
            val mochila = listOf(EnMochila(1, ESPADA, 5, 1, 0x2L, 4), EnMochila(4, 501, 0, 142, 0L, 0), EnMochila(5, 502, 0, 30, 0L, 0), EnMochila(6, 1010, 3, 9, 0L, 0))
            val numeros = mapOf("HP" to 3420L, "HP máximo" to 4100L, "SP" to 180L, "SP máximo" to 260L, "Nivel base" to 58L, "Nivel de clase" to 42L, "Zeny" to 1_204_330L,
                "Peso" to 480L, "Peso máximo" to 1000L, "EXP base" to 640_000L, "EXP base siguiente" to 1_000_000L)
            Registro.activo = true
            for ((lugar, quien) in quienes.withIndex()) {
                val s = Sesion(sinRed, TablaDeTamanos.delRecurso()) {}.apply { poner("paso", Paso.CAZANDO); poner("conectada", true); poner("conexion", 1) }
                sesiones[quien] = s
                val clase = clases.getValue(quien); val ataque = if (clase == 7) 5 else 28
                val misiones = ListaDeMisiones(listOf(mision("lista", true), mision("empezada", false)), null, 2)
                val skills = listOf(SkillDelBot(ataque, "", "La suya", 10, true), SkillDelBot(7, "", "La otra", 5, true))
                if (lugar == 0) {
                    Registro.paso = Paso.CAZANDO; Registro.nombrePersonaje = quien; Registro.clase = clase; Registro.mapaActual = "pay_fild01"; Registro.atributos = suyos
                    Registro.mochila = mochila; Registro.config = config(ataque); Registro.skills = skills; Registro.misiones = misiones
                    numeros.forEach { (k, v) -> Registro.aplicar(Evento.Parametro(k, v)) }
                    caza.poner("sesion", s)
                } else {
                    val a = Acompanante(lugar - 1).apply {
                        nombre = quien; claseId = clase; mapa = "pay_fild01"; atributos = suyos; this.mochila = mochila; config = config(ataque); this.skills = skills
                        this.misiones = misiones; numeros.forEach { (k, v) -> aplicar(Evento.Parametro(k, v)) }; hp = 3000; hpMax = 4100; paso = Paso.CAZANDO; botLigado = true
                    }
                    Acompanantes.lista += a
                    val c = Class.forName("roidle.app.Caza\$Companero").declaredConstructors.first { it.parameterCount == 4 }.apply { isAccessible = true }
                        .newInstance(a, s, RedOkHttp({ it.run() }, {}, { _, _ -> }, { _, _, _ -> }), Cuenta("u", "c", quien))
                    @Suppress("UNCHECKED_CAST") (caza.leer("companeros") as MutableList<Any>).add(c)
                }
            }
            caza.poner("hilo", hilo)
            Caza::class.java.getDeclaredField("instancia").apply { isAccessible = true }.set(null, caza)
        }

        /** Deja que la caza haga lo que se le pidió. */
        fun alDia() { hilo.submit {}.get() }
        /** La config que se le mandó guardar al juego; null si ninguna. */
        fun guardo(quien: String): JSONObject? { alDia(); return (this[quien].leer("configEnviada") as JSONObject?).also { this[quien].poner("configEnviada", null); this[quien].poner("aplicarEnCurso", 0L) } }
        fun parar() { Caza::class.java.getDeclaredField("instancia").apply { isAccessible = true }.set(null, null); hilo.shutdownNow() }
    }

    /** Este teléfono sigue al otro: Arkan y Bruma van en el grupo de los dos; Vesper juega sola y Lumen no se conecta aquí. */
    private fun sigueAlOtro(): Andando {
        cuatro()
        Preferencias.guardarReparto(ctx, reparto().conEdicion(1, "Los Pibes", listOf(0, 1), 0, true, true, listOf(0, 1, 2, 3), OtroTelefono.SE_UNE, "482913")
            .conLugar(2, TusGrupos.SOLA).conLugar(3, TusGrupos.APAGADA))
        return Andando(listOf("Arkan", "Bruma", "Lumen")).also { andando = it }
    }

    private fun hasta(que: String, ms: Long = 20_000, cada: () -> Unit = {}, listo: () -> Boolean) {
        val fin = System.currentTimeMillis() + ms
        while (true) {
            cada(); esperar(20)
            if (listo()) return
            if (System.currentTimeMillis() > fin) error("no pasó: $que · ${Registro.bitacora(20)}")
            Thread.sleep(15)
        }
    }

    // ── En el que sigue al otro ──

    @Test fun `las fichas son las de los del grupo, como se ven en su pantalla y sin nada de sus cuentas`() {
        val caza = sigueAlOtro()
        Preferencias.guardarDeCadaUno(ctx, "Bruma", "cartas", false); Credenciales.guardarSoloApoyoDelLugar(ctx, 1, true)
        var fichas: List<Ficha> = emptyList()
        MandoEnLaApp(ctx).fichas { fichas = it }; esperar(); caza.alDia()
        assertEquals("los del grupo de los dos; la que juega sola no se ve ni se maneja desde el otro", listOf("Arkan", "Bruma"), fichas.map { it.nombre })
        val (act, _) = abrir()
        val aqui = act.controlador.also { it.refrescarYa() }.vista.personajes.associateBy { it.nombre }
        for (f in fichas) {
            val v = FichaEntreTelefonos.leer(f)!!
            assertEquals(aqui.getValue(f.nombre).copy(combate = null), v.copy(combate = null, soloApoyo = null, haceSolo = v.haceSolo.map { it.copy(ultimo = null) }))
            assertEquals(LoQueHaceCadaUno.PARTES.map { it.clave }, v.haceSolo.map { it.clave })
            assertTrue("su equipo, su bolsa, su bot y sus misiones", v.equipo.isNotEmpty() && v.mochila.isNotEmpty() && v.botJuego != null && v.misiones.size == 2)
        }
        val bruma = FichaEntreTelefonos.leer(fichas[1])!!
        assertEquals(true, bruma.soloApoyo); assertEquals(listOf("cartas"), bruma.haceSolo.filter { !it.propio }.map { it.clave })
        val todo = fichas.joinToString { it.partes.toString() }
        for (secreto in listOf("482913", "cuenta0", "cuenta1", "\"x0\"", "\"x1\"")) assertFalse(secreto, secreto in todo)
        sinErrores()
    }

    @Test fun `las opciones generales quedan apagadas, todo el panel, y lo de cada uno no`() {
        sigueAlOtro()
        val (act, nav) = abrir(); val c = act.controlador
        nav.pestana = Pestana.AJUSTES; esperar()
        val claves = c.vista.botApp.partes.map { it.clave }
        assertTrue(claves.toString(), claves.containsAll(listOf("cartas", "album", "farmeo", "equipo", "pase", "misiones", "pracas", "monedas", "codex", "armazem", "culinaria", "velocidad", "montura", "torre")))
        val nombres = c.vista.botApp.partes.map { it.texto }
        fun interruptores() = nodos(act, unidos = false).filter { it.config.contains(SemanticsActions.OnClick) && suDescripcion(it) in nombres }
        assertEquals("un interruptor por parte", nombres.toSet(), interruptores().map { suDescripcion(it) }.toSet()); assertTrue(interruptores().none { it.config.contains(SemanticsProperties.Disabled) })
        val estaban = AjustesDelGrupo.leer(ctx.almacenes).toString()

        MandoEntreTelefonos.ver(Alla.NADA, true); c.refrescarYa(); esperar()
        assertTrue(c.vista.opcionesDeLosDos!!.lasPoneElOtro); assertTrue(textos(act).toString(), "Se cambian en el otro teléfono" in textos(act))
        assertEquals("los del panel, todos apagados", nombres.toSet(), interruptores().filter { it.config.contains(SemanticsProperties.Disabled) }.map { suDescripcion(it) }.toSet())
        assertFalse("«Encender todo»: ${textos(act)}", "Encender todo" in textos(act))
        // Tocarlos no cambia nada y dice dónde se cambian.
        val porQue = "Las opciones las pone el teléfono que lleva el grupo: cámbialas ahí y valen en los dos."
        for (k in claves) for (si in listOf(true, false)) assertEquals(k, porQue, c.parteAutomatica(k, si))
        assertEquals(porQue, c.todoAutomatico(false)); assertEquals(porQue, c.modoAutopiloto(0)); assertEquals(porQue, c.comoCazaElGrupo(1)); assertEquals(porQue, c.opcionAutomatica("equipo", 0, 1))
        c.numeroAutomatico("equipo", 30)
        assertEquals(estaban, AjustesDelGrupo.leer(ctx.almacenes).toString())
        // Lo de cada personaje sí, también aquí.
        assertTrue(c.haceSoloDe("a0", "cartas", false)!!.startsWith("Bruma: "))
        assertEquals(setOf("cartas"), Preferencias.apagadasDe(ctx, "Bruma"))
        // Cuando dejan de ir juntos, se cambian otra vez aquí.
        MandoEntreTelefonos.olvidar(); c.refrescarYa(); esperar()
        assertNull(c.vista.opcionesDeLosDos); assertTrue(interruptores().none { it.config.contains(SemanticsProperties.Disabled) })
        assertFalse(porQue == c.parteAutomatica("cartas", !JSONObject(estaban).getBoolean("cartas"))); assertFalse(estaban == AjustesDelGrupo.leer(ctx.almacenes).toString())
        c.parteAutomatica("cartas", JSONObject(estaban).getBoolean("cartas"))
        sinErrores()
    }

    private fun MandoDeLaApp.hace(quien: String, p: PedidoDeFicha): List<Respuesta> {
        val (que, datos) = PedidoDeFicha.escribir(p); val r = ArrayList<Respuesta>()
        hacer(Pedido(1, quien, que, datos)) { r += it }; esperar(); andando!!.alDia(); esperar(100)
        return r
    }

    @Test fun `hace lo que se toca en el que lleva el grupo, si es de los suyos y sigue ahi`() {
        val caza = sigueAlOtro(); val app = MandoEnLaApp(ctx)
        // Cada interruptor de cada uno, apagado y encendido.
        for (q in listOf("Arkan", "Bruma")) for (p in LoQueHaceCadaUno.PARTES) {
            assertTrue(app.hace(q, PedidoDeFicha.Solo(p.clave, false)).single().salio); assertEquals(setOf(p.clave), Preferencias.apagadasDe(ctx, q))
            assertTrue(app.hace(q, PedidoDeFicha.Solo(p.clave, true)).single().salio); assertEquals(emptySet<String>(), Preferencias.apagadasDe(ctx, q))
        }
        assertTrue(Registro.bitacora(400), "[Bruma] Desde el teléfono que lleva el grupo: Bruma vuelve a «" in Registro.bitacora(400))
        // «Solo apoyo».
        assertTrue(app.hace("Bruma", PedidoDeFicha.Apoyo(true)).single().salio); assertTrue(Credenciales.soloApoyoDelLugar(ctx, 1))
        // Su build: solo una de su clase.
        assertEquals("Arkan sigue «${Registro.datos.build("Knight/mandoble-agi")?.nombre ?: Registro.datos.builds.first { "Knight" in it.camino }.nombre}».",
            app.hace("Arkan", PedidoDeFicha.Build((Registro.datos.build("Knight/mandoble-agi") ?: Registro.datos.builds.first { "Knight" in it.camino }).id)).single().texto)
        assertNotNull(Preferencias.build(ctx, "Arkan"))
        app.hace("Bruma", PedidoDeFicha.Build("justiceiro-rifle-crit")).single().let { assertFalse(it.salio); assertEquals("Bruma no puede seguir esa build.", it.texto) }
        // Pausar y seguir, uno solo.
        assertEquals("Pausé a Bruma. Sigue conectado.", app.hace("Bruma", PedidoDeFicha.Pausar(true)).single().texto)
        assertTrue(caza["Bruma"].pausadoPorTi); assertFalse(caza["Arkan"].pausadoPorTi); assertTrue(Preferencias.pausado(ctx, "Bruma"))
        assertTrue(app.hace("Bruma", PedidoDeFicha.Aviso(roidle.app.ui.AccionAviso.ENCENDER_BOT)).single().salio); assertFalse(caza["Bruma"].pausadoPorTi)
        // Sus misiones y su piloto.
        assertTrue(app.hace("Bruma", PedidoDeFicha.Mision("empezada", true)).single().salio); assertEquals(listOf("empezada"), Acompanantes.de(0)!!.piloto.cola.toList())
        assertTrue(app.hace("Bruma", PedidoDeFicha.Piloto(true)).single().salio); assertTrue(Acompanantes.de(0)!!.piloto.pausado)
        assertEquals("Bruma entrega «Contrato: lista».", app.hace("Bruma", PedidoDeFicha.Entregar("lista")).single().texto)
        app.hace("Bruma", PedidoDeFicha.Mision("otra", true)).single().let { assertFalse(it.salio); assertEquals("Esa misión ya no está.", it.texto) }
        // Hasta dónde refina sola una pieza, y un refino de una que ya cambió.
        assertTrue(app.hace("Bruma", PedidoDeFicha.Limite(1, ESPADA, 6)).single().salio); assertEquals(6, Preferencias.limiteRefino(ctx.almacenes, "Bruma", ESPADA))
        app.hace("Bruma", PedidoDeFicha.Refinar(1, ESPADA, 7)).single().let { assertFalse(it.salio); assertTrue(it.texto, it.texto.endsWith("ya va por +4: mira su ficha otra vez.")) }
        app.hace("Bruma", PedidoDeFicha.Refinar(3, ESPADA, 4)).single().let { assertFalse(it.salio); assertEquals("Esa pieza ya no la lleva: mira su ficha otra vez.", it.texto) }
        assertEquals("Esa compra ya no está en el plan (se recalcula).", app.hace("Bruma", PedidoDeFicha.Poner("a0|2", 1102)).single().texto)
        // Lo que no se hace desde el otro teléfono, y lo que no es del grupo de los dos.
        app.hace("Bruma", PedidoDeFicha.Aviso(roidle.app.ui.AccionAviso.VOLVER_AL_AUTOMATICO)).single().let { assertFalse(it.salio); assertEquals("Eso se hace en su teléfono.", it.texto) }
        for (q in listOf("Lumen", "Vesper", "Nadie")) app.hace(q, PedidoDeFicha.Solo("pase", false)).single().let { assertFalse(it.salio); assertEquals("$q ya no está en el otro teléfono.", it.texto) }
        assertEquals(emptySet<String>(), Preferencias.apagadasDe(ctx, "Lumen"))
        // Lo que esta versión no conoce.
        val r = ArrayList<Respuesta>(); app.hacer(Pedido(9, "Bruma", "bailar", JSONObject().put("que", "bailar"))) { r += it }; esperar()
        assertEquals("El otro teléfono no conoce eso: actualiza RO Idle en él.", r.single().texto); assertFalse(r.single().salio)
        sinErrores()
    }

    @Test fun `el bot del juego se guarda sobre su config de ahora, con lo que se cambio y nada mas`() {
        val caza = sigueAlOtro(); val app = MandoEnLaApp(ctx)
        val a = Acompanantes.de(0)!!
        val r = app.hace("Bruma", PedidoDeFicha.Bot(CambiosDelBot(umbralHp = 70, skills = listOf(7, 28, 999), radio = 6, pocionesHp = mapOf(502 to true), evitar = mapOf("1002" to true)))).single()
        assertTrue(r.salio); assertTrue(r.texto, r.texto.startsWith("Guardando el bot de Bruma en el juego…"))
        val c = caza.guardo("Bruma")!!; assertNull("solo a ella", caza.guardo("Arkan"))
        assertEquals(listOf(501, 502) to 70, EditarConfig.pocionesDe(c, "pocoesHp"))
        assertEquals("la que no sabe no va", listOf(7, 28), EditarConfig.skillsDe(c)); assertEquals(listOf(1002), EditarConfig.evitadosDe(c)); assertEquals(true to 6, EditarConfig.recogerDe(c))
        // Mientras tanto su config cambió: queda lo que se tocó y lo demás como está ahora.
        a.config = EditarConfig.recoger(config(28), false, 3)
        app.hace("Bruma", PedidoDeFicha.Bot(CambiosDelBot(umbralHp = 40)))
        val d = caza.guardo("Bruma")!!; assertEquals(false to 3, EditarConfig.recogerDe(d)); assertEquals(listOf(501) to 40, EditarConfig.pocionesDe(d, "pocoesHp"))
        // Sin entrar al mapa, no.
        a.config = null
        app.hace("Bruma", PedidoDeFicha.Bot(CambiosDelBot(umbralHp = 40))).single().let { assertFalse(it.salio); assertEquals("Su config llega del juego al conectar.", it.texto) }
        sinErrores()
    }

    // ── Los dos teléfonos, por el wifi ──

    private object Casa : RedLocal {
        override fun difusion(): List<InetAddress> = listOf(InetAddress.getByName("127.0.0.1"))
        override fun vecinas(): List<InetAddress> = emptyList()
    }

    @Test fun `por el wifi se ven sus fichas en el que lleva el grupo y se cambia lo de cada uno`() {
        val caza = sigueAlOtro()
        val puertos = List(2) { DatagramSocket(0) }.map { s -> s.localPort.also { s.close() } }
        val codigo = CodigoDelGrupo.Leido("Los Pibes", "482913")
        // El que lleva el grupo solo mira y pide; el otro es la app de aquí.
        val pantalla = MandoEnLaApp(ctx)
        val soloMira = object : MandoDeLaApp by pantalla {
            override fun fichas(listas: (List<Ficha>) -> Unit) = error("él no cuenta las suyas")
            override fun hacer(p: Pedido, contesta: (Respuesta) -> Unit) = error("a él no le piden")
        }
        val lider = Sincronia({ Casa }, puertos, 10, { soloMira }, { true }) { "1.386" }
        val otro = Sincronia({ Casa }, puertos, 10, { MandoEnLaApp(ctx) }, { false }) { "1.386" }
        fun cuenta(q: String) = CuentaCompartida(q, CuentaCompartida.Numeros(0, 15, 80, 5000, Atributos(1, 1, 1, 1, 1, 1)))
        var ahora = 1_000_000L
        fun pasa() {
            ahora += 1000
            lider.tic(codigo, true, ahora, { listOf(cuenta("Lumen")) }, { JSONObject() }) { DecisionCompartida() }
            otro.tic(codigo, false, ahora, { listOf(cuenta("Bruma")) }) { null }
        }
        val dijo = ArrayList<String>()
        val alla = LosDeAlla({}, { dijo += it }, { Handler(Looper.getMainLooper()).post(it) }, lider::pedir)
        fun ve(q: String) = alla.vistas(1, { true }, System.currentTimeMillis(), false).first { it.nombre == q }
        try {
            hasta("se ven sus fichas", cada = ::pasa) { LosDeAlla.fichas.size == 2 }
            assertEquals(listOf("tp", "ta0"), alla.vistas(1, { true }).map { it.clave }); assertFalse(LosDeAlla.sinLeer)
            assertEquals(3000L to 4100L, ve("Bruma").let { it.hp to it.hpMax }); assertEquals(EstadoPj.CAZANDO, ve("Bruma").estado)
            // Cada interruptor de lo que hace solo: se apaga en el que lleva el grupo y queda apagado en el otro.
            for (p in LoQueHaceCadaUno.PARTES) {
                assertNull(alla.pedirle(ve("Bruma"), PedidoDeFicha.Solo(p.clave, false), "solo", { v -> v.copy(haceSolo = v.haceSolo.map { if (it.clave == p.clave) it.copy(propio = false) else it }) }))
                assertFalse("se ve al tocarlo", ve("Bruma").haceSolo.first { it.clave == p.clave }.propio)
            }
            hasta("lo hizo") { Preferencias.apagadasDe(ctx, "Bruma").size == LoQueHaceCadaUno.PARTES.size && dijo.size == LoQueHaceCadaUno.PARTES.size }
            assertTrue(LosDeAlla.fichas.first { it.nombre == "Bruma" }.haceSolo.none { it.propio }); assertTrue(ve("Bruma").haceSolo.none { it.propio })
            assertTrue("a Arkan no se le tocó", ve("Arkan").haceSolo.all { it.propio })
            // Su bot del juego, y lo que contesta.
            alla.editarBot(ve("Bruma"), CambioBot.Umbral(false, 65)); assertEquals(65, ve("Bruma").botJuego!!.umbralHp); assertNull(alla.guardarBot(ve("Bruma")))
            hasta("lo guardó") { dijo.last().startsWith("Guardando el bot de Bruma") }
            assertEquals(listOf(501) to 65, EditarConfig.pocionesDe(caza.guardo("Bruma")!!, "pocoesHp"))
            // Lo que cambia allá se ve aquí.
            Acompanantes.de(0)!!.hp = 1234
            hasta("se ve", cada = ::pasa) { ve("Bruma").hp == 1234L }
        } finally { lider.olvidar(); otro.olvidar() }
        esperar(); assertEquals("ya no van juntos", emptyList<VistaPersonaje>(), LosDeAlla.fichas)
        sinErrores()
    }

    // ── En el que lleva el grupo ──

    /** Este lleva el grupo con Arkan y Bruma, cazando; el otro tiene a Lumen y Vesper, con la ficha que armaría su app. [pedidos]: lo que se le pide. */
    private inner class Lleva {
        val pedidos = ArrayList<Triple<String, PedidoDeFicha, (Respuesta) -> Unit>>()
        var hayWifi = true
        val act: MainActivity; val nav: roidle.app.ui.EstadoNav
        val c get() = act.controlador
        init {
            cuatro()
            Preferencias.guardarReparto(ctx, reparto().conEdicion(1, "Los Pibes", listOf(0, 1), 0, true, true, listOf(0, 1, 2, 3), OtroTelefono.LLEVA, "482913"))
            andando = Andando(listOf("Arkan", "Bruma"))
            val demo = roidle.app.ui.Demo.personajes().associateBy { it.nombre }
            // En su teléfono, sus claves y sus lugares se repiten con los de aquí.
            LosDeAlla.fichas = listOf(demo.getValue("Vesper").copy(clave = "p", ranura = null, lugar = 0, lider = false, haceSolo = roidle.app.ui.haceSolo()),
                demo.getValue("Lumen").copy(clave = "a0", ranura = 0, lugar = 1, soloApoyo = false, haceSolo = roidle.app.ui.haceSolo()))
            // Los cuatro en el grupo del juego, y los dos teléfonos hablándose.
            fun va(nombre: String, clase: Int, lider: Boolean = false, propio: Boolean = false) = MiembroDeGrupo(nombre, "pay_fild01", true, true, lider, propio, clase = clase, nivel = 71)
            val otros = listOf(va("Vesper", 24), va("Lumen", 8))
            Registro.grupo = EstadoDeGrupo(true, true, listOf(va("Arkan", 7, lider = true, propio = true), va("Bruma", 8)) + otros, 1, 1, nombre = "Los Pibes")
            ConOtroTelefono.ver(QueLeToca.TODO, "Arkan", otros, EntreTelefonos.Nota("Con Vesper y Lumen, del otro teléfono."), 1L)
            ConOtroTelefono.enlace = Sincronia.Vista(Sincronia.Estado.JUNTOS, 2L)
            MandoEntreTelefonos.ver(Alla.LISTO, false)
            val (a, n) = abrir(); act = a; nav = n
            c.leer("losDeAlla")!!.poner("pedir", { quien: String, que: String, datos: JSONObject, contesta: (Respuesta) -> Unit ->
                hayWifi && pedidos.add(Triple(quien, PedidoDeFicha.leer(Pedido(1, quien, que, datos))!!, contesta)) })
            c.refrescarYa(); esperar()
        }
        fun contesta(r: Respuesta) { pedidos.last().third(r); esperar(500) }
        fun de(q: String) = c.vista.todos.first { it.nombre == q }
    }

    @Test fun `salen los cuatro, y lo que se toca en la ficha de uno del otro se le pide a su telefono`() {
        val l = Lleva(); val c = l.c
        assertEquals(listOf("Arkan", "Bruma", "Vesper", "Lumen"), c.vista.todos.map { it.nombre }); assertEquals(listOf("p", "a0", "tp", "ta0"), c.vista.todos.map { it.clave })
        assertEquals("los de aquí siguen siendo los de aquí", listOf("Arkan", "Bruma"), c.vista.personajes.map { it.nombre })
        assertFalse(c.vista.opcionesDeLosDos!!.lasPoneElOtro); assertEquals("Valen en los dos teléfonos: también para Vesper y Lumen.", c.vista.opcionesDeLosDos!!.texto)
        // La barra de arriba y las filas de Inicio.
        for (q in listOf("Arkan", "Bruma", "Vesper", "Lumen")) assertTrue("$q: ${textos(l.act)}", textos(l.act).count { it == q } >= 2)
        // Las opciones generales, encendidas aquí y para los cuatro.
        l.nav.pestana = Pestana.AJUSTES; esperar()
        assertTrue(textos(l.act).toString(), textos(l.act).containsAll(listOf("Para los dos teléfonos", "Mapa, pociones y habilidades de los 4", "Encender todo")))
        // La ficha de Lumen se abre desde la tarjeta del grupo, con todo el panel de lo que hace solo.
        tocar(l.act, "Ver la ficha de Lumen, en el otro teléfono"); assertEquals("ta0", l.nav.elegido)
        l.nav.seccion = Seccion.SOLO; esperar()
        for (p in LoQueHaceCadaUno.PARTES) assertTrue("${p.texto}: ${textos(l.act)}", p.texto in textos(l.act))
        assertTrue(textos(l.act).toString(), "Solo apoyo" in textos(l.act)); assertFalse("jugarlo a mano y verlo en vivo, en su teléfono", textos(l.act).any { it == "Ver en vivo" || it == "Lo juega" })
        assertFalse(textos(l.act).toString(), "Copiar informe" in textos(l.act))
        // Un toque: se ve ya, se le pide a su teléfono y lo que contesta sale en el aviso.
        val cartas = LoQueHaceCadaUno.texto("cartas")
        tocar(l.act, "$cartas, de Lumen")
        assertEquals("Lumen" to PedidoDeFicha.Solo("cartas", false), l.pedidos.single().let { it.first to it.second }); assertFalse(l.de("Lumen").haceSolo.first { it.clave == "cartas" }.propio)
        assertEquals("aquí no se guarda nada suyo", emptySet<String>(), Preferencias.apagadasDe(ctx, "Lumen"))
        l.contesta(Respuesta(false, "Lumen ya no está en el otro teléfono."))
        assertTrue("no lo hizo: vuelve", l.de("Lumen").haceSolo.first { it.clave == "cartas" }.propio); assertEquals("Lumen ya no está en el otro teléfono.", c.avisoTardio!!.texto)
        assertTrue(textos(l.act).toString(), "Lumen ya no está en el otro teléfono." in textos(l.act))
        tocar(l.act, "Solo apoyo de Lumen"); assertEquals(PedidoDeFicha.Apoyo(true), l.pedidos.last().second); assertEquals(true, l.de("Lumen").soloApoyo)
        // Lo de los de aquí sigue como siempre, sin pedirle nada a nadie.
        assertTrue(c.haceSoloDe("a0", "cartas", false)!!.startsWith("Bruma: "))
        assertEquals(2, l.pedidos.size); assertEquals(setOf("cartas"), Preferencias.apagadasDe(ctx, "Bruma"))
        // Sin el wifi, lo dice y no cambia.
        l.hayWifi = false
        assertEquals(LosDeAlla.SIN_WIFI, c.haceSoloDe("ta0", "pase", false)); assertTrue(l.de("Lumen").haceSolo.first { it.clave == "pase" }.propio)
        sinErrores()
    }

    @Test fun `si se corta el wifi se ve un rato lo ultimo que conto, y despues ya no`() {
        val l = Lleva(); val c = l.c
        fun va(a: Alla) { MandoEntreTelefonos.ver(a, false); c.refrescarYa(); esperar() }
        l.nav.verPersonaje("ta0"); esperar()
        assertTrue(c.vista.deAlla.none { it.sinNoticias })
        va(Alla.CORTADO)
        assertEquals(listOf("Vesper", "Lumen"), c.vista.deAlla.map { it.nombre }); assertTrue(c.vista.deAlla.all { it.sinNoticias })
        assertTrue(textos(l.act).toString(), textos(l.act).any { it.startsWith("Ahora no me comunico con su teléfono") })
        // Pasado ese rato, lo que contó es de hace minutos: ni sus fichas, ni sus números en los del grupo, ni las opciones de los dos.
        val exp = c.vista.grupos!!.grupos.first().expHora
        va(Alla.NADA)
        assertEquals(listOf("Arkan", "Bruma"), c.vista.todos.map { it.nombre }); assertNull(c.vista.opcionesDeLosDos)
        assertFalse("$exp", exp == c.vista.grupos!!.grupos.first().expHora); assertFalse(c.vista.grupos!!.grupos.first().dosTelefonos!!.conFichas)
        assertTrue("su ficha estaba abierta: queda una de aquí", "Arkan" in textos(l.act)); assertFalse(textos(l.act).toString(), "Lumen" in textos(l.act))
        assertEquals("Ya no está en la lista: vuelve a abrir su ficha.", c.haceSoloDe("ta0", "pase", false))
        // Se encuentran otra vez.
        va(Alla.LISTO)
        assertEquals(listOf("Arkan", "Bruma", "Vesper", "Lumen"), c.vista.todos.map { it.nombre }); assertTrue(c.vista.deAlla.none { it.sinNoticias })
        sinErrores()
    }

    @Test fun `todo lo que se puede en una ficha se le pide a su telefono`() {
        val l = Lleva(); val c = l.c
        fun pide(p: PedidoDeFicha, quien: String = "Lumen", que: () -> String?) { val antes = l.pedidos.size; assertNull(que()); assertEquals(antes + 1, l.pedidos.size); assertEquals(quien to p, l.pedidos.last().let { it.first to it.second }) }
        val lumen = l.de("Lumen"); val arma = lumen.equipo.first { it.ranura == "Arma" }
        pide(PedidoDeFicha.Piloto(false)) { c.pausarPiloto("ta0", false) }; assertEquals(false, l.de("Lumen").piloto!!.pausado)
        pide(PedidoDeFicha.Mision("m2", true)) { c.misionEnPiloto("ta0", lumen.misiones[1], true) }
        pide(PedidoDeFicha.Entregar("m1")) { c.entregarMision("ta0", lumen.misiones[0]) }
        pide(PedidoDeFicha.Aviso(roidle.app.ui.AccionAviso.COMPRAR_MUNICION), "Vesper") { c.resolverAviso("tp", roidle.app.ui.AccionAviso.COMPRAR_MUNICION) }
        pide(PedidoDeFicha.Municion, "Vesper") { c.comprar("tp", l.de("Vesper").equipo.last()) }
        pide(PedidoDeFicha.BotOriginal) { c.volverAConfigOriginal("ta0") }
        c.editarBotJuego("ta0", CambioBot.Umbral(true, 55)); assertEquals(55, l.de("Lumen").botJuego!!.umbralSp); pide(PedidoDeFicha.Bot(CambiosDelBot(umbralSp = 55))) { c.guardarBotJuego("ta0") }
        c.cambiarLimite("ta0", arma, 6); assertEquals(PedidoDeFicha.Limite(arma.indice!!, arma.itemId!!, 6), l.pedidos.last().second)
        assertEquals(6, l.de("Lumen").equipo.first { it.ranura == "Arma" }.forja!!.limite)
        // Un refino: primero dice que va y después cómo salió.
        val salio = ArrayList<roidle.app.ui.ResultadoRefino>()
        pide(PedidoDeFicha.Refinar(arma.indice!!, arma.itemId!!, arma.refino)) { c.intentarRefino("ta0", arma) { salio += it } }
        l.contesta(Respuesta(true, "", sigue = true)); assertTrue(salio.isEmpty())
        l.contesta(Respuesta(true, "¡Salió! Maza ahora es +5.", JSONObject().put("logrado", true).put("refino", 5))); assertEquals(listOf(true to 5), salio.map { it.logrado to it.nuevo })
        // «Pausar todo»: los de aquí, y a cada uno del otro se le pide.
        val antes = l.pedidos.size
        c.pausarTodo(true); assertEquals(setOf("Vesper", "Lumen").filter { q -> l.de(q).conectado }.toSet(), l.pedidos.drop(antes).filter { it.second == PedidoDeFicha.Pausar(true) }.map { it.first }.toSet())
        assertTrue(l.de("Lumen").pausado && c.vista.enPausa(l.de("Lumen")))
        // La que ya no está.
        LosDeAlla.fichas = emptyList(); c.refrescarYa()
        assertEquals("Ya no está en la lista: vuelve a abrir su ficha.", c.haceSoloDe("ta0", "pase", false)); assertEquals(listOf("Arkan", "Bruma"), c.vista.todos.map { it.nombre })
        sinErrores()
    }

    @Test fun `su build se elige aqui, y si las dos apps no son de la misma version se dice`() {
        val l = Lleva(); val c = l.c
        ConOtroTelefono.contar(true, listOf(CuentaCompartida("Lumen", CuentaCompartida.Numeros(1, 8, 71, 5200, Atributos(1, 1, 40, 70, 30, 1)))), null, setOf("Arkan", "Bruma"))
        c.refrescarYa()
        fun notas() = c.vista.grupos!!.grupos.first().dosTelefonos!!.notas
        assertTrue("todo bien: ${notas()}", notas().none { it.problema })
        val fila = c.quienesSiguenBuild().first { it.nombre == "Lumen" }; assertTrue(LosDeAlla.es(fila.lugar))
        val opciones = c.builds("ta0"); assertTrue("${opciones.size}", opciones.count { it.id != null } >= 2); assertTrue(opciones.filter { it.id != null }.all { "Priest" in Registro.datos.build(it.id)!!.camino })
        val otra = opciones.first { it.id != null && !it.elegida }
        assertNull(c.elegirBuild("ta0", otra.id)); assertEquals("Lumen" to PedidoDeFicha.Build(otra.id), l.pedidos.last().let { it.first to it.second })
        assertNull("aquí no se guarda", Preferencias.build(ctx, "Lumen"))
        // Una app de antes en el otro: sus fichas no llegan y se dice qué hacer.
        LosDeAlla.fichas = emptyList(); MandoEntreTelefonos.ver(Alla.APP_DE_ANTES, false); c.refrescarYa()
        assertTrue("${notas()}", notas().any { it.problema && it.texto == "Para manejar desde aquí a los del otro teléfono, actualiza RO Idle en él." })
        assertNull("no valen en los dos", c.vista.opcionesDeLosDos)
        sinErrores()
    }
}
