package roidle.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import roidle.app.MandoEntreTelefonos.Alla
import roidle.caza.MandoDeLaApp
import roidle.nucleo.Atributos
import roidle.nucleo.CodigoDelGrupo
import roidle.nucleo.Compartido
import roidle.nucleo.CuentaCompartida
import roidle.nucleo.DecisionCompartida
import roidle.nucleo.EnlaceDeTelefonos
import roidle.nucleo.MandoDelGrupo
import roidle.nucleo.MandoDelGrupo.Ficha
import roidle.nucleo.MandoDelGrupo.Pedido
import roidle.nucleo.MandoDelGrupo.Respuesta
import roidle.nucleo.RedLocal
import roidle.nucleo.TusGrupos.OtroTelefono
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * v1.386 (Angel: «que desde el teléfono del líder pueda configurar incluso lo de sus personajes … verlos también aquí» y «que las opciones del otro teléfono … se
 * desabiliten y pueda modificar o usar las configuraciones mías»), con dos teléfonos enlazados de verdad: las opciones del que lleva el grupo, las fichas de los
 * personajes del otro y lo que se toca en ellas.
 */
class MandoEnLaCazaV386Test : DosTelefonos() {
    private object Casa : RedLocal {
        override fun difusion(): List<InetAddress> = listOf(InetAddress.getByName("127.0.0.1"))
        override fun vecinas(): List<InetAddress> = emptyList()
    }
    private val puertos = List(2) { DatagramSocket(0) }.map { s -> s.localPort.also { s.close() } }
    private val codigo = CodigoDelGrupo.Leido("Los Pibes", "445566")
    private val abiertos = ArrayList<java.io.Closeable>()
    @After fun cerrar() { abiertos.forEach { it.close() }; MandoEntreTelefonos.olvidar(); MandoEntreTelefonos.aLaVista = false; Autopiloto.modo = Autopiloto.Modo.AUTO }

    private fun hasta(que: String, ms: Long = 10_000, listo: () -> Boolean) {
        val fin = System.currentTimeMillis() + ms
        while (!listo()) { if (System.currentTimeMillis() > fin) error("no pasó: $que"); Thread.sleep(15) }
    }

    /** La app de uno de los dos teléfonos: [suyas], las fichas de sus personajes, y qué contesta a lo que le piden. */
    private class App(var suyas: List<Ficha> = emptyList(), val hace: App.(Pedido) -> List<Respuesta> = { listOf(Respuesta(true, "Listo.")) }) : MandoDeLaApp {
        val armadas = AtomicInteger(); val dejaron = AtomicInteger()
        val pedidos = CopyOnWriteArrayList<String>()
        @Volatile var ve: List<Ficha> = emptyList()
        override fun fichas(listas: (List<Ficha>) -> Unit) { armadas.incrementAndGet(); listas(suyas) }
        override fun hacer(p: Pedido, contesta: (Respuesta) -> Unit) { pedidos += "${p.quien}:${p.que}:${p.datos}"; hace(p).forEach(contesta) }
        override fun yaNoMiran() { dejaron.incrementAndGet() }
        override fun llegaron(fichas: List<Ficha>) { ve = fichas }
    }

    private fun telefono(app: App?, aLaVista: () -> Boolean = { false }) =
        Sincronia({ Casa }, puertos, 10, { app }, aLaVista) { "1.386" }.also { s -> abiertos += java.io.Closeable { s.olvidar() } }
    private fun cuenta(quien: String) = CuentaCompartida(quien, CuentaCompartida.Numeros(0, 15, 80, 5000, Atributos(1, 1, 1, 1, 1, 1)))
    private fun ficha(quien: String, hp: Int, pase: Boolean = true) = Ficha(quien, mapOf("hp" to "$hp", "nombre" to "\"$quien\"", "pase" to "$pase"))

    /** Dos teléfonos: [lider] lleva el grupo y [otro] lo sigue. */
    private inner class Dos(val appLider: App?, val appOtro: App?, val mira: () -> Boolean = { true }, val ajustes: () -> JSONObject? = { null }) {
        val lider = telefono(appLider, mira); val otro = telefono(appOtro)
        var ahora = 1_000_000L
        fun pasa(ms: Long = 1000) {
            ahora += ms
            lider.tic(codigo, true, ahora, { listOf(cuenta("GrinSluner")) }, ajustes) { DecisionCompartida() }
            otro.tic(codigo, false, ahora, { listOf(cuenta("Draus")) }) { null }
        }
        fun juntos() = apply { hasta("van juntos") { pasa(); lider.quien != null && otro.quien != null } }
    }

    @Test fun `los personajes del otro se ven mientras la app esta a la vista, y solo entonces se arman sus fichas`() {
        var mira = false
        val suya = App(listOf(ficha("Draus", 100), ficha("SandSliner", 90))); val mia = App()
        val t = Dos(mia, suya, { mira }).juntos()
        repeat(10) { t.pasa() }
        assertEquals("nadie mira: no se arma nada", 0, suya.armadas.get()); assertEquals(Alla.LISTO, t.lider.tieneDeAlla); assertEquals(Alla.NADA, t.otro.tieneDeAlla)
        mira = true
        hasta("se ven") { t.pasa(); mia.ve.size == 2 }
        assertEquals(listOf("Draus", "SandSliner"), mia.ve.map { it.nombre }); assertEquals("100", mia.ve[0].partes["hp"])
        suya.suyas = listOf(ficha("Draus", 55), ficha("SandSliner", 90))
        hasta("lo que cambió") { t.pasa(); mia.ve[0].partes["hp"] == "55" }
        assertEquals("\"Draus\"", mia.ve[0].partes["nombre"])
        // Cada dos segundos, no en cada uno.
        val iban = suya.armadas.get(); repeat(10) { t.pasa() }; assertTrue("${suya.armadas.get() - iban}", suya.armadas.get() - iban in 4..6)
        mira = false
        hasta("dejó de mirar") { t.pasa(); suya.dejaron.get() == 1 }
        val fueron = suya.armadas.get(); repeat(10) { t.pasa() }; assertEquals(fueron, suya.armadas.get())
    }

    @Test fun `lo que se toca se hace ya en el otro, y vuelve con su ficha al dia`() {
        val suya = App(listOf(ficha("Draus", 100))) { p ->
            if (p.que == "solo") suyas = listOf(ficha("Draus", 100, pase = p.datos.getBoolean("h")))
            when (p.que) { "solo" -> listOf(Respuesta(true, "Apagado.")); "refinar" -> listOf(Respuesta(true, "", sigue = true), Respuesta(true, "¡Salió!", JSONObject().put("n", 8))); else -> listOf(Respuesta(false, "No sé hacer eso.")) }
        }
        val mia = App(); val t = Dos(mia, suya).juntos()
        hasta("se ve") { t.pasa(); mia.ve.size == 1 }
        // Desde aquí no pasa ni un segundo de la caza: la respuesta no lo espera.
        val dijo = CopyOnWriteArrayList<String>()
        assertTrue(t.lider.pedir("Draus", "solo", JSONObject().put("p", "pase").put("h", false)) { r -> dijo += "${r.salio}:${r.texto}:${mia.ve[0].partes["pase"]}" })
        hasta("contesta") { dijo.isNotEmpty() }
        assertEquals("con la respuesta ya está su ficha como quedó", listOf("true:Apagado.:false"), dijo); assertTrue(suya.pedidos.single().startsWith("Draus:solo:"))
        val refino = CopyOnWriteArrayList<Respuesta>()
        assertTrue(t.lider.pedir("Draus", "refinar", JSONObject().put("i", 4)) { refino += it }); hasta("las dos") { refino.size == 2 }
        assertEquals(listOf(true, false), refino.map { it.sigue }); assertEquals(8, refino[1].datos!!.getInt("n"))
        // El que sigue no le pide nada al que lleva el grupo.
        assertFalse(t.otro.pedir("GrinSluner", "solo", JSONObject()) { error("no") }); assertTrue(mia.pedidos.isEmpty())
    }

    @Test fun `las opciones del que lleva el grupo le llegan al otro, tambien las que cambia despues`() {
        var pase = true
        val t = Dos(App(), App(), ajustes = { JSONObject().put("pase", pase) }).juntos()
        hasta("le llegan") { t.pasa(); t.otro.ajustesDelOtro?.optBoolean("pase") == true }; assertNull(t.lider.ajustesDelOtro)
        pase = false; hasta("la que cambió") { t.pasa(); t.otro.ajustesDelOtro?.optBoolean("pase", true) == false }
        // Se corta: valen un rato más; después, ya no manda el otro.
        t.lider.olvidar(); hasta("se cortó") { t.otro.tic(codigo, false, t.ahora, { listOf(cuenta("Draus")) }) { null }; t.otro.vista.estado == Sincronia.Estado.SE_CORTO }
        assertNotNull(t.otro.ajustesDelOtro)
        t.otro.tic(codigo, false, t.ahora + Sincronia.AGUANTA_MS, { listOf(cuenta("Draus")) }) { null }; assertNull(t.otro.ajustesDelOtro)
    }

    @Test fun `si se corta o no contesta, se sabe`() {
        val muda = App(listOf(ficha("Draus", 100))) { emptyList() }; val mia = App(); val t = Dos(mia, muda).juntos()
        hasta("se ve") { t.pasa(); mia.ve.size == 1 }
        val dijo = CopyOnWriteArrayList<String>()
        assertTrue(t.lider.pedir("Draus", "solo", JSONObject()) { dijo += it.texto }); hasta("le llegó") { muda.pedidos.size == 1 }
        t.pasa(MandoDelGrupo.ESPERA_MS); assertEquals(listOf("El otro teléfono no contestó: prueba otra vez."), dijo)
        assertTrue(t.lider.pedir("Draus", "solo", JSONObject()) { dijo += it.texto })
        t.otro.olvidar(); hasta("se cortó") { t.ahora += 1; t.lider.tic(codigo, true, t.ahora, { listOf(cuenta("GrinSluner")) }) { null }; t.lider.vista.estado == Sincronia.Estado.SE_CORTO }
        assertEquals("Se cortó la conexión con el otro teléfono: no sé si lo hizo.", dijo.last()); assertEquals(2, dijo.size)
        assertEquals(Alla.CORTADO, t.lider.tieneDeAlla); assertEquals("se ve lo último", 1, mia.ve.size)
        assertFalse(t.lider.pedir("Draus", "solo", JSONObject()) { error("no") })
        t.lider.tic(codigo, true, t.ahora + Sincronia.AGUANTA_MS, { listOf(cuenta("GrinSluner")) }) { null }; assertEquals(Alla.NADA, t.lider.tieneDeAlla)
        t.lider.olvidar(); assertEquals(emptyList<Ficha>(), mia.ve)
    }

    @Test fun `con una app de antes en el otro van juntos igual, y se sabe que hay que actualizarla`() {
        // La v1.385: se presenta sin decir que entiende esto, y lo que no conoce lo deja pasar.
        val suyo = Compartido(); val llegaron = CopyOnWriteArrayList<String>()
        lateinit var viejo: EnlaceDeTelefonos
        viejo = EnlaceDeTelefonos(codigo, false, { suyo.saludo("1.385") }, Casa, puertos, prisa = 10) { o -> llegaron += o.optString("t"); synchronized(suyo) { suyo.recibir(o) } }
        abiertos += viejo; viejo.empezar()
        val mia = App(); val lider = telefono(mia) { true }; var ahora = 1_000_000L
        hasta("van juntos") {
            ahora += 1000; synchronized(suyo) { if (suyo.seEntienden) suyo.cambios(listOf(cuenta("Draus"))).forEach { viejo.mandar(it) } }
            lider.tic(codigo, true, ahora, { listOf(cuenta("GrinSluner")) }, { JSONObject().put("pase", true) }) { DecisionCompartida() }; lider.quien == "Draus"
        }
        assertEquals(Alla.APP_DE_ANTES, lider.tieneDeAlla); assertFalse(lider.pedir("Draus", "solo", JSONObject()) { error("no") })
        assertTrue("$llegaron", llegaron.none { it in setOf("ajustes", "mira", "pedido") })
    }

    @Test fun `en la caza de verdad, el que sigue usa las opciones del otro y al dejar de ir juntos vuelven las suyas`() {
        val t = Telefono(OtroTelefono.SE_UNE); Preferencias.guardarPaseActivo(t.caza, true); Preferencias.guardarUsarTorre(t.caza, true)
        val otro = telefono(App()); t.caza.poner("sincronia", telefono(App()))
        var suyas = AjustesDelGrupo.leer(t.caza).put("pase", false).put("modo", "CONFIRMAR"); var ahora = 1_000_000L
        fun pasa() { ahora += 1000; otro.tic(codigo, true, ahora, { listOf(cuenta("GrinSluner")) }, { suyas }) { DecisionCompartida() }; t.ve(grupo("GrinSluner"), 0) }
        hasta("usa las suyas") { pasa(); !Preferencias.paseActivo(t.caza) }
        assertTrue(MandoEntreTelefonos.loPoneElOtro); assertEquals(Autopiloto.Modo.CONFIRMAR, Autopiloto.modo); assertTrue(Preferencias.usarTorre(t.caza))
        suyas = JSONObject(suyas.toString()).put("torre", false); hasta("la que cambió") { pasa(); !Preferencias.usarTorre(t.caza) }
        // Se detiene la caza: ya no las pone el otro, y las que puso se quedan mientras el grupo siga en los dos teléfonos.
        t.caza.llamar("olvidarElOtroTelefono"); assertFalse(MandoEntreTelefonos.loPoneElOtro); assertFalse(Preferencias.paseActivo(t.caza))
        t.repartir(OtroTelefono.NO); t.caza.llamar("aplicarGrupo")
        assertTrue(Preferencias.paseActivo(t.caza)); assertTrue(Preferencias.usarTorre(t.caza)); assertEquals(Autopiloto.Modo.AUTO, Autopiloto.modo)
    }

    @Test fun `en la caza de verdad, el que lleva el grupo le da las suyas al otro`() {
        val t = Telefono(OtroTelefono.LLEVA); Preferencias.guardarPaseActivo(t.caza, false); Preferencias.guardarFarmearCartas(t.caza, true)
        val otro = telefono(App()); t.caza.poner("sincronia", telefono(App()))
        fun pasa() { otro.tic(codigo, false, System.currentTimeMillis(), { listOf(cuenta("GrinSluner")) }) { null }; t.ve(grupo("Draus"), 0) }
        hasta("le llegan") { pasa(); otro.ajustesDelOtro != null }
        assertTrue(otro.ajustesDelOtro!!.similar(JSONObject(AjustesDelGrupo.leer(t.caza).toString()))); assertFalse(otro.ajustesDelOtro!!.getBoolean("pase")); assertTrue(otro.ajustesDelOtro!!.getBoolean("cartas"))
        assertEquals(Alla.LISTO, MandoEntreTelefonos.alla); assertFalse(MandoEntreTelefonos.loPoneElOtro); assertNull(Preferencias.ajustesPropios(t.caza))
        t.caza.llamar("olvidarElOtroTelefono"); assertEquals(Alla.NADA, MandoEntreTelefonos.alla)
    }
}
