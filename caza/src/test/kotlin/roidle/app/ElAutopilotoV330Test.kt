package roidle.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.caza.RedOkHttp
import roidle.nucleo.Cuenta
import roidle.nucleo.Evento
import roidle.nucleo.Paso
import roidle.nucleo.PlanDeFarmeo
import roidle.nucleo.Red
import roidle.nucleo.Riesgo
import roidle.nucleo.Sesion
import roidle.nucleo.TablaDeTamanos
import java.util.concurrent.Executor

/**
 * v1.330, la revisión de errores del área 15 (el autopiloto y las acompañantes). Lo de adentro de la caza es privado: estas pruebas lo
 * llaman por reflexión, sin conectar nada.
 */
class ElAutopilotoV330Test {
    @get:Rule val tmp = TemporaryFolder()

    private class Lado : LadoDeLaCaza {
        val avisos = mutableListOf<String>()
        override fun enCurso(texto: String): Boolean = true
        override fun avisar(id: Int, titulo: String, texto: String) { avisos += "$titulo $texto" }
        override fun despierto(si: Boolean) {}
        override fun termino() {}
        override fun alReloj(tranquilo: Boolean) {}
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
    }

    private fun sesionSinConectar() = Sesion(object : Red {
        override fun abrir(url: String) = 0
        override fun enviar(conexion: Int, datos: ByteArray) {}
        override fun cerrar(conexion: Int) {}
    }, TablaDeTamanos(emptyMap())) { }

    private fun companero(a: Acompanante): Any {
        val k = Class.forName("roidle.app.Caza\$Companero")
        val ct = k.declaredConstructors.single().apply { isAccessible = true }
        val red = RedOkHttp(Executor { it.run() }, {}, { _, _ -> }, { _, _, _ -> })
        return ct.newInstance(a, sesionSinConectar(), red, Cuenta("cuenta${a.ranura}", "clave", a.nombre))
    }

    private fun campo(o: Any, nombre: String) = o.javaClass.getDeclaredField(nombre).apply { isAccessible = true }
    private fun poner(o: Any, nombre: String, v: Any?) = campo(o, nombre).set(o, v)
    private fun llamar(o: Any, nombre: String, vararg args: Any?): Any? =
        o.javaClass.declaredMethods.single { it.name == nombre && it.parameterCount == args.size }.apply { isAccessible = true }.invoke(o, *args)

    @After fun limpiar() {
        FarmeoDeEquipo.salida = null
        FarmeoDeEquipo.enElMapa = false
        FarmeoDeEquipo.restaurado("Bea")
        // El registro, el bot, el mapa y lo demás de la sesión (los atributos y las habilidades no los borra).
        Registro.nuevaSesion()
        Registro.atributos = null; Registro.skills = emptyList()
    }

    private val aumentarRecuperacion = roidle.nucleo.SkillDelBot(roidle.nucleo.Maestrias.RECUPERAR_HP, "SM_RECOVERY", "Aumentar Recuperación de HP", 10, false)

    @Test fun `las ayudas de lo que hace solo dicen los nombres del juego en español`() {
        // Lo que traduce el juego (la traducción oficial que lleva la app): ninguna ayuda deja entre «» un nombre del juego en portugués.
        val exatos = JSONObject(javaClass.getResourceAsStream("/roidle/nucleo/catalogo-es.json")!!.bufferedReader(Charsets.UTF_8).use { it.readText() })
            .getJSONObject("exatos")
        val ayudas = LoQueHaceLaApp::class.java.declaredFields.filter { it.name.startsWith("EXPLICA_") }
            .map { f -> f.isAccessible = true; f.name to (f.get(null) as String) }
        assertTrue(ayudas.size >= 10)
        val enPortugues = ayudas.flatMap { (n, t) ->
            Regex("«([^«»]+)»").findAll(t).map { it.groupValues[1] }.filter { s -> exatos.optString(s).let { it.isNotEmpty() && it != s } }
                .map { "$n: «$it» (en el juego: «${exatos.getString(it)}»)" }.toList()
        }
        // Antes: «Farmar por conta própria» y «Quem pega, fica» en la de «Farmear el equipo».
        assertTrue(enPortugues.joinToString("\n"), enPortugues.isEmpty())
        assertTrue("«Farmear por mi cuenta»" in LoQueHaceLaApp.EXPLICA_FARMEO)
        assertTrue("«Quien recoge, gana»" in LoQueHaceLaApp.EXPLICA_FARMEO)
    }

    @Test fun `el registro dice «Farmear por mi cuenta» y «Seguir al líder», como el juego`() {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), Lado())
        val a = Acompanante(0).apply { nombre = "Bea"; paso = Paso.CAZANDO; farmarPorConta = true; config = JSONObject() }
        val c = companero(a)
        // Cada uno en su zona, con el líder ya en el mapa de la salida: Bea pasa a farmear su zona.
        FarmeoDeEquipo.salida = PlanDeFarmeo.Salida("pay_fild04", PlanDeFarmeo.Modo.SOLO, emptyList(), setOf("Bea"), emptyMap(), emptyList(),
            100.0, Riesgo.SEGURO, 1002)
        FarmeoDeEquipo.enElMapa = true
        assertEquals(true, llamar(caza, "ponerModoNoGrupo", c))
        // Terminó la salida: vuelve a seguir al líder.
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false
        a.config = JSONObject().put("modoNoGrupo", "farmar"); poner(c, "ultimoModoNoGrupo", 0L)
        assertEquals(true, llamar(caza, "ponerModoNoGrupo", c))
        // Si su bot no se queda con eso a la tercera, deja de insistir.
        poner(c, "vecesModoNoGrupo", 3); poner(c, "ultimoModoNoGrupo", 0L)
        assertEquals(false, llamar(caza, "ponerModoNoGrupo", c))
        val lineas = Registro.lineasCon("[Bea] Equipo:", 3)
        assertEquals(lineas.toString(), 3, lineas.size)
        // Antes: «Farmar por conta própria» y «Seguir o líder», los nombres del juego en portugués.
        assertTrue(lineas[0], "«Farmear por mi cuenta»" in lineas[0])
        assertTrue(lineas[1], "«Seguir al líder»" in lineas[1])
        assertTrue(lineas[2], "«Seguir al líder» (lo pedí 3 veces)" in lineas[2])
        lineas.forEach { assertFalse(it, "conta própria" in it || "Seguir o líder" in it) }
    }

    @Test fun `la ficha de una acompañante dice su mapa con su nombre`() {
        val a = Acompanante(0).apply { nombre = "Bea"; nivel = 50L; mapa = "prt_fild08"; paso = Paso.CAZANDO; botLigado = true }
        // Antes: «Bea · Nv 50 · prt_fild08 · bot encendido» (la ficha en «Avanzado › Grupo»).
        assertEquals("Bea · Nv 50 · Campo de Prontera · bot encendido", a.resumen())
    }

    @Test fun `la razón del cambio de mapa dice el nombre del mapa`() {
        // Como lo pide el autopiloto: el nombre del juego de cada mapa (antes la razón decía el código, «el mejor con lo medido: prt_fild08»,
        // y así salía en la propuesta «Cambiar de mapa» de «Me pregunta» y en el Registro).
        val nombre: (String) -> String = { m -> Registro.datos.mapas[m]?.nombre ?: m }
        val medido = roidle.nucleo.MemoriaDeMapas.Creencia(1.0, 0.0, 2)
        val mejor = roidle.nucleo.EleccionDeMapa.decidir(listOf(
            roidle.nucleo.EleccionDeMapa.Opcion("prt_fild08", 200.0, medido, 0, 0.0),
            roidle.nucleo.EleccionDeMapa.Opcion("pay_fild01", 100.0, medido, 0, 0.0)), "pay_fild01", nombre = nombre)!!
        assertEquals("prt_fild08", mejor.mapa)
        assertEquals("el mejor con lo medido: Campo de Prontera (+100% contra el actual)", mejor.razon)
        // El que se prueba (sin medir y que podría rendir más).
        val probar = roidle.nucleo.EleccionDeMapa.decidir(listOf(
            roidle.nucleo.EleccionDeMapa.Opcion("prt_fild08", 100.0, roidle.nucleo.MemoriaDeMapas.Creencia(1.0, 1.0, 0), 0, 0.0),
            roidle.nucleo.EleccionDeMapa.Opcion("pay_fild01", 100.0, medido, 0, 0.0)), "pay_fild01", nombre = nombre)!!
        assertTrue(probar.explorar)
        assertTrue(probar.razon, probar.razon.startsWith("pruebo Campo de Prontera: podría rendir hasta "))
        // Sin nombres (las otras elecciones del núcleo), como antes.
        assertEquals("el mejor con lo medido: prt_fild08 (+100% contra el actual)", roidle.nucleo.EleccionDeMapa.decidir(listOf(
            roidle.nucleo.EleccionDeMapa.Opcion("prt_fild08", 200.0, medido, 0, 0.0),
            roidle.nucleo.EleccionDeMapa.Opcion("pay_fild01", 100.0, medido, 0, 0.0)), "pay_fild01")!!.razon)
    }

    @Test fun `las pociones que prueba el autopiloto cuentan Aumentar Recuperación de HP`() {
        // VIT 20 y 4.000 de HP máximo: es «muy chica» la que cura menos de 240 (la mitad del 12 % de su HP).
        Registro.aplicar(Evento.Parametro("Nivel base", 70L)); Registro.aplicar(Evento.Parametro("HP máximo", 4000L))
        Registro.atributos = roidle.nucleo.Atributos(50, 30, 20, 1, 30, 1)
        fun posibles(): List<Int> = Autopiloto::class.java.getDeclaredMethod("pocionesPosibles").apply { isAccessible = true }
            .invoke(Autopiloto).let { l -> (l as List<*>).map { (it as roidle.nucleo.Pocion).id } }
        // Sin la habilidad, la Poción Naranja cura 125 × 1,4 = 175: queda fuera (la Amarilla y la Blanca de la tienda, no).
        val sin = posibles()
        assertFalse(sin.toString(), 502 in sin)
        assertTrue(sin.toString(), 503 in sin && 504 in sin)
        // Con Aumentar Recuperación de HP Nv 10 cura 125 × 2,4 = 300 (el motor del juego: 100 % + 2 % por VIT + 10 % por nivel): ya no
        // es muy chica. Antes el autopiloto contaba solo la VIT y la dejaba fuera de lo que elige la simulación del riesgo.
        Registro.skills = listOf(aumentarRecuperacion)
        assertEquals(2.4, Registro.luchador()!!.multPocion, 1e-9)
        assertEquals((sin + 502).sorted(), posibles().sorted())
    }

    @Test fun `la compra de pociones cuenta lo que curan con Aumentar Recuperación de HP`() {
        // En la Cueva de Payon, con 300 de HP, toma pociones (la Poción Roja: su config no dice otra).
        Registro.aplicar(Evento.Parametro("Nivel base", 12L)); Registro.aplicar(Evento.Parametro("HP máximo", 300L))
        Registro.atributos = roidle.nucleo.Atributos(20, 10, 20, 1, 10, 1)
        Registro.skills = listOf(aumentarRecuperacion)
        Registro.mapaActual = "pay_dun00"
        val r = Registro.rendimientoActual()!!
        assertTrue("toma pociones: ${r.pocionesHora}", r.pocionesHora > 1)
        val hp = Registro.comprasDePociones(Registro.tiendaDelMandado()!!).first { it.id in roidle.nucleo.Pociones.CURA }
        // Lo que cura por hora con las Pociones Rojas, en pociones de la que compra: las dos con el mismo bono. Antes lo que cura por hora contaba
        // solo la VIT (×1,4) y la que compra, el bono entero (×2,4): compraba el 58 % de lo que gasta.
        assertEquals(r.pocionesHora * 55.0 / roidle.nucleo.Pociones.CURA.getValue(hp.id), hp.porHora, 1e-6)
    }
}
