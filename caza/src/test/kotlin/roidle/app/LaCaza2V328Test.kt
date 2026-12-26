package roidle.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.caza.RedOkHttp
import roidle.nucleo.CazaPorSuCuenta
import roidle.nucleo.Cuenta
import roidle.nucleo.EditarConfig
import roidle.nucleo.EstadoBot
import roidle.nucleo.Evento
import roidle.nucleo.Paso
import roidle.nucleo.PilotoDelPase
import roidle.nucleo.PlanDeFarmeo
import roidle.nucleo.Red
import roidle.nucleo.Riesgo
import roidle.nucleo.Sesion
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.TusGrupos
import java.util.concurrent.Executor

/**
 * v1.328, la revisión de errores del área 13 (la caza, de la línea 2600 a la 5200 de `Caza.kt`): la salida a farmear el equipo, el pase,
 * lo que ignora la que pasa a jugar sola y los mapas con su nombre en el registro y en los avisos. Lo de adentro de la caza es privado:
 * estas pruebas lo llaman por reflexión, sin conectar nada.
 */
class LaCaza2V328Test {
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

    /** Una sesión sin conectar que la caza ve cazando, con la red estable (desde hace más de 1 min). */
    private fun cazando(): Sesion = sesionSinConectar().also { s ->
        val ahora = System.currentTimeMillis()
        poner(s, "paso", Paso.CAZANDO); poner(s, "conectada", true); poner(s, "ahora", ahora); poner(s, "redConfiableDesde", ahora - 120_000L)
        assertTrue(s.protocoloEstable)
    }

    private fun companero(a: Acompanante): Any {
        val k = Class.forName("roidle.app.Caza\$Companero")
        val ct = k.declaredConstructors.single().apply { isAccessible = true }
        val red = RedOkHttp(Executor { it.run() }, {}, { _, _ -> }, { _, _, _ -> })
        return ct.newInstance(a, sesionSinConectar(), red, Cuenta("cuenta${a.ranura}", "clave", a.nombre))
    }

    private fun campo(o: Any, nombre: String) = o.javaClass.getDeclaredField(nombre).apply { isAccessible = true }
    private fun poner(o: Any, nombre: String, v: Any?) = campo(o, nombre).set(o, v)
    private fun leer(o: Any, nombre: String): Any? = campo(o, nombre).get(o)
    private fun llamar(o: Any, nombre: String, vararg args: Any?): Any? =
        o.javaClass.declaredMethods.single { it.name == nombre && it.parameterCount == args.size }.apply { isAccessible = true }.invoke(o, *args)

    /** Una salida a farmear el equipo en [mapa]: cada uno en su zona, y Bea farmea por su cuenta. */
    private fun salida(mapa: String, modo: PlanDeFarmeo.Modo = PlanDeFarmeo.Modo.SOLO) =
        PlanDeFarmeo.Salida(mapa, modo, emptyList(), setOf("Bea"), emptyMap(), emptyList(), 100.0, Riesgo.SEGURO, 1002)

    private fun config(vararg ignora: Int) = JSONObject().put("especiesVetadas", JSONArray(ignora.toList()))

    /** Dos cuentas en tu primer grupo, que lleva la principal. */
    private fun conGrupo(): AlmacenesEnArchivos {
        val alm = AlmacenesEnArchivos(tmp.root)
        Credenciales.guardarCuenta(alm, 0, Cuenta("ana", "x", "Ana"))
        Credenciales.guardarCuenta(alm, 1, Cuenta("bea", "y", "Bea"))
        Preferencias.guardarReparto(alm, TusGrupos.Reparto())
        assertTrue(Preferencias.grupo(alm).activo)
        return alm
    }

    @After fun limpiar() {
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false
        Registro.paseObjetivo = null; Registro.objetivoDeCarta = false; Registro.paseTexto = ""; Registro.objetoBuscado = null
        // El mapa, el bot, el botín y lo demás de la sesión.
        Registro.nuevaSesion()
    }

    @Test fun `la salida que pasa a otro mapa - los que farmean por su cuenta siguen al líder hasta que llega`() {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), Lado())
        val s = sesionSinConectar()
        FarmeoDeEquipo.salida = salida("prt_fild08"); Registro.mapaActual = "prt_fild08"
        llamar(caza, "marcarEnElMapa", s)
        assertTrue(FarmeoDeEquipo.enElMapa)
        assertEquals(EditarConfig.FARMAR, PlanDeFarmeo.modoDe("Bea", FarmeoDeEquipo.salida, FarmeoDeEquipo.enElMapa))
        // A los 15 min la salida pasa a otro mapa, y el líder todavía está en el de antes: antes seguía «en el mapa» (los 3 min de un
        // mandado) y Bea se quedaba farmeando en el de antes.
        FarmeoDeEquipo.salida = salida("pay_fild04")
        llamar(caza, "marcarEnElMapa", s)
        assertFalse(FarmeoDeEquipo.enElMapa)
        assertEquals(EditarConfig.SEGUIR, PlanDeFarmeo.modoDe("Bea", FarmeoDeEquipo.salida, FarmeoDeEquipo.enElMapa))
        // Con el líder ya en el mapa nuevo, otra vez cada uno en su zona.
        Registro.mapaActual = "pay_fild04"
        llamar(caza, "marcarEnElMapa", s)
        assertTrue(FarmeoDeEquipo.enElMapa)
        // Un mandado corto en la misma salida sigue sin juntarlos (los 3 min de siempre).
        Registro.mapaActual = "prontera"
        llamar(caza, "marcarEnElMapa", s)
        assertTrue(FarmeoDeEquipo.enElMapa)
    }

    @Test fun `apagar el pase o las cartas no corta la salida a farmear el equipo`() {
        val alm = AlmacenesEnArchivos(tmp.root)
        Preferencias.guardarFarmearEquipo(alm, true); Preferencias.guardarPaseActivo(alm, false); Preferencias.guardarFarmearCartas(alm, false)
        val caza = Caza(alm, Lado())
        val s = sesionSinConectar()
        // La salida caza su monstruo con el piloto del pase (el viaje y el filtro).
        FarmeoDeEquipo.salida = salida("prt_fild08", PlanDeFarmeo.Modo.GRUPO)
        poner(caza, "paseEnCurso", true); Registro.paseObjetivo = 1002
        llamar(caza, "aplicarPase", s)
        // Antes se terminaba: lo de relleno del piloto tomaba el mapa hasta que la salida lo retomaba.
        assertEquals(true, leer(caza, "paseEnCurso"))
        assertEquals(1002, Registro.paseObjetivo)
        llamar(caza, "aplicarCartas", s)
        assertEquals(true, leer(caza, "paseEnCurso"))
        assertEquals(1002, Registro.paseObjetivo)
        // Sin la salida, apagarlo termina lo que cazaba, como siempre.
        FarmeoDeEquipo.salida = null
        llamar(caza, "aplicarPase", s)
        assertEquals(false, leer(caza, "paseEnCurso"))
        assertNull(Registro.paseObjetivo)
    }

    @Test fun `la que pasa a jugar sola en medio del pase del grupo recupera lo que ignoraba antes del pase`() {
        val alm = conGrupo()
        Preferencias.guardarPaseActivo(alm, true)
        val caza = Caza(alm, Lado())
        // El grupo de la principal sigue con su pase.
        poner(caza, "paseEnCurso", true); Registro.paseObjetivo = 1002; Registro.grupoMiembro = false
        // Bea iba con el grupo (su lista de antes del pase quedó guardada) y ahora juega sola; el servidor ya tiene su lista de antes.
        Preferencias.guardarEvitarAntesDelPase(alm, "Bea", listOf(1031, 1113))
        val c = companero(Acompanante(0).apply { nombre = "Bea"; independiente = true; paso = Paso.CAZANDO; config = config(1113, 1031) })
        llamar(caza, "configurarAcompanante", c)
        // Antes esperaba a que terminara el pase del grupo, que ya no es suyo: cazaba sola con el filtro del pase.
        assertNull(Preferencias.evitarAntesDelPase(alm, "Bea"))
    }

    @Test fun `con lo del pase por devolver lo que ignora de siempre es lo de antes del pase`() {
        val alm = conGrupo()
        val caza = Caza(alm, Lado())
        // Bea tiene todavía el filtro del pase del grupo (todo menos el monstruo del pase) y su lista de antes guardada.
        Preferencias.guardarEvitarAntesDelPase(alm, "Bea", listOf(1031))
        val c = companero(Acompanante(0).apply { nombre = "Bea"; independiente = true; paso = Paso.CAZANDO; config = config(1113, 1049) })
        val o = CazaPorSuCuenta.Objetivo(CazaPorSuCuenta.Tipo.CARTAS, 1063, PilotoDelPase.Mapa("prt_fild08", 100.0, listOf(1113), Riesgo.SEGURO),
            "Cartas: busca Carta Fabre")
        assertEquals(true, llamar(caza, "cazarSuObjetivoYa", c, o, "prt_fild08", System.currentTimeMillis()))
        // Lo que se le devuelve al terminar: lo de antes del pase. Antes era el filtro del pase, y se le quedaba como suyo.
        assertEquals(listOf(1031), Preferencias.evitarAntesDelPiloto(alm, "Bea"))
    }

    @Test fun `el aviso de lo que cayó dice el mapa con su nombre`() {
        val lado = Lado()
        val caza = Caza(AlmacenesEnArchivos(tmp.root), lado)
        Registro.objetoBuscado = 909; Registro.mapaActual = "prt_fild08"
        llamar(caza, "alEvento", Evento.Recogido(909, 1))
        val aviso = lado.avisos.single()
        // Antes: «Lo recogió el bot en prt_fild08».
        assertTrue(aviso, "Lo recogió el bot en Campo de Prontera." in aviso)
    }

    @Test fun `la vuelta de la plaza a medias dice el mapa con su nombre`() {
        val alm = AlmacenesEnArchivos(tmp.root)
        val caza = Caza(alm, Lado())
        val s = cazando()
        Preferencias.guardarPracaPendiente(alm, "Ana", Preferencias.PracaPendiente("prt_fild08", null, System.currentTimeMillis()))
        llamar(caza, "retomarPracaPendiente", s, "Ana", "[Ana] ")
        // v1.335 (en main): «a la plaza o a la Sala de MVP».
        val linea = Registro.lineasCon("[Ana] La última visita a la plaza o a la Sala de MVP quedó a medias", 1).single()
        // Antes: «vuelvo a prt_fild08».
        assertTrue(linea, "vuelvo a Campo de Prontera." in linea)
    }

    @Test fun `el bot de la principal que se apagó solo dice el mapa con su nombre`() {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), Lado())
        val s = cazando()
        Registro.mapaActual = "prt_fild08"
        Registro.bot = EstadoBot(tipo = "estado", requestId = null, ok = true, error = null, problemas = emptyList(), ligado = false,
            situacion = null, estado = null, objetivo = null, mapa = "prt_fild08", mapaNombre = null, esCiudad = false, revision = null,
            config = null, skills = null, pociones = null, monstruos = null, abatesSesion = null)
        // Apagado hace 50 s sin que lo apagaras.
        poner(caza, "botPrincipalApagadoDesde", System.currentTimeMillis() - 50_000L)
        llamar(caza, "vigilarBotPrincipal", s)
        val linea = Registro.lineasCon("sin que lo apagaras: lo enciendo.", 1).single()
        // Antes: «quedó apagado en prt_fild08».
        assertTrue(linea, "quedó apagado en Campo de Prontera sin que lo apagaras" in linea)
    }
}
