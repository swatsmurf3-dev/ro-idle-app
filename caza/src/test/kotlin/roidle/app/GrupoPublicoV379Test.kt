package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.caza.RedOkHttp
import roidle.nucleo.ConfigServidor
import roidle.nucleo.Cuenta
import roidle.nucleo.EstadoDeGrupo
import roidle.nucleo.Evento
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.Paso
import roidle.nucleo.Personaje
import roidle.nucleo.Sesion
import roidle.nucleo.TusGrupos
import java.util.concurrent.Executors

/**
 * v1.379 (Angel: «busca porque entraron 2 ajenos al grupo»): al sacar a los que entraron solos, el líder no toma por ajena a una cuenta tuya que
 * todavía no se conectó y de la que la app solo tiene un número (o nada) en «personaje»; y el informe dice quién puede entrar al grupo.
 */
class GrupoPublicoV379Test {
    @get:Rule val tmp = TemporaryFolder()

    private class LadoDeMentira : LadoDeLaCaza {
        override fun enCurso(texto: String): Boolean = true
        override fun avisar(id: Int, titulo: String, texto: String) {}
        override fun despierto(si: Boolean) {}
        override fun termino() {}
        override fun alReloj(tranquilo: Boolean) {}
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
    }
    private fun Any.campo(n: String) = javaClass.getDeclaredField(n).apply { isAccessible = true }
    private fun Any.leer(n: String): Any? = campo(n).get(this)
    private fun Any.poner(n: String, v: Any?) = campo(n).set(this, v)
    private fun Any.llamar(n: String, vararg a: Any?): Any? = javaClass.declaredMethods.single { it.name == n }.apply { isAccessible = true }.invoke(this, *a)

    @Before @After fun deCero() {
        listOf("lugaresLeidos", "perfilesLeidos", "activoLeido", "vistosLeidos").forEach { Credenciales.poner(it, null) }
        Registro.nombrePersonaje = ""; Registro.clase = null; Registro.paso = Paso.DETENIDO; Registro.mapaActual = ""; Registro.atributos = null; Registro.grupo = null
        (Registro.leer("parametros") as MutableMap<*, *>).clear(); (Registro.leer("lineas") as MutableCollection<*>).clear()
        Acompanantes.lista.clear(); Autopiloto.build = null
    }

    private fun pj(ranura: Int, nombre: String) = Personaje(100L + ranura, ranura, nombre, 1, 50, 38, 0, "prontera", 1, 1, 1, 1, 1, 1)

    @Test fun `la cuenta tuya que todavia no se conecto no es ajena, y no por eso se la invita`() {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira())
        Credenciales.guardarCuenta(caza, 0, Cuenta("cuenta_1", "c", "Escudo"))
        Credenciales.guardarCuenta(caza, 1, Cuenta("cuenta_2", "c", "")) // en blanco: entra con el primero
        Credenciales.guardarCuenta(caza, 2, Cuenta("cuenta_3", "c", "1")) // por su lugar en la lista
        Preferencias.guardarReparto(caza, TusGrupos.Reparto(listOf(1, 1, 1) + List(3) { TusGrupos.APAGADA }))
        // Lo que guardó la app la última vez que entró cada una (v1.377).
        Credenciales.anotarPersonajes(caza) { it.conLista("cuenta_1", listOf(pj(0, "Escudo")), true).conLista("cuenta_2", listOf(pj(0, "Espada"), pj(1, "Otro")), true)
            .conLista("cuenta_3", listOf(pj(0, "Uno"), pj(1, "Arco")), true) }
        val hilo = Executors.newSingleThreadScheduledExecutor()
        caza.poner("hilo", hilo)
        hilo.submit { caza.llamar("iniciarPrincipal", RedOkHttp(hilo, {}, { _, _ -> }, { _, _, _ -> }), ConfigServidor(proxy = "ws://127.0.0.1:9")) }.get()
        hilo.submit { caza.llamar("aplicarGrupo") }.get()
        hilo.shutdownNow()
        val c = (caza.leer("sesion") as Sesion).configDeGrupo
        assertTrue("$c", c.activo)
        // La que entra con el primero y la que entra por su lugar: las dos se saben tuyas. A quien no es tuyo, no lo conoce.
        assertTrue("${c.vistos}", c.vistos.containsAll(listOf("Escudo", "Espada", "Arco")))
        assertTrue(c.esConocido("Espada") && c.esConocido("arco"))
        assertFalse(c.esConocido("Bruma"))
        // Saber que es tuya no la hace invitar: eso, cuando se conecta y se sabe con quién entró.
        assertFalse("${c.misPersonajes}", c.esMio("Arco"))
    }

    @Test fun `el informe dice como esta el grupo en el Buscador de Grupos`() {
        fun linea(visibilidad: String): String {
            Registro.grupo = EstadoDeGrupo(true, true, listOf(MiembroDeGrupo("Escudo", "pay_fild10", true, true, true, true, 1, 50, 1)), 1, 1, elegibles = 1, bonoPorElegibles = mapOf(1 to 0), visibilidad = visibilidad)
            return Registro.todo().lineSequence().first { it.startsWith("Grupo: ") && "miembros" in it }
        }
        assertTrue(linea("publico"), linea("publico").endsWith(" · «Público»: entra cualquiera por el Buscador de Grupos"))
        assertTrue(linea("privado"), linea("privado").endsWith(" · «Privado»: entra quien tenga la contraseña o quien invite su líder"))
        assertTrue(linea("fechado"), linea("fechado").endsWith(" · «Cerrado»: solo entra quien invite su líder"))
        assertEquals("sin decirlo el juego, como antes", "EXP repartida", linea("").substringAfterLast(" · "))
    }
}
