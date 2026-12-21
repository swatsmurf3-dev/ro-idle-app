package roidle.app

import android.content.Context
import android.os.Looper
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.Plataforma
import roidle.nucleo.Cuenta
import roidle.nucleo.TusGrupos
import java.time.Duration

/**
 * v1.308 (fase 11.1 del plan, la caza sin Android): el reloj, el hilo de la pantalla y tus cuentas pasan por las piezas de la caza
 * ([Plataforma], [roidle.caza.Almacenes.secreto]). En el celular son lo mismo de antes (los pone [AppRoIdle] al arrancar), y el servidor
 * guarda tus cuentas con las mismas reglas.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PiezasV308Test {
    @get:Rule val tmp = TemporaryFolder()
    private val contexto: Context = ApplicationProvider.getApplicationContext()
    private val principal get() = shadowOf(Looper.getMainLooper())

    /** Las cuentas de otras pruebas no cuentan aquí (todo lo de tus cuentas vive en un solo lugar del teléfono). */
    @Before fun sinCuentas() {
        contexto.almacenes.secreto().edit().clear().commit()
    }

    @Test fun `la app de Android le da a la caza su reloj y su hilo principal al arrancar`() {
        assertTrue(contexto is AppRoIdle)
        assertTrue(Plataforma.pantalla is PantallaAndroid)
        // El reloj es el de siempre: el que no salta, desde que se prendió el teléfono.
        val antes = Plataforma.ahora()
        assertEquals(SystemClock.elapsedRealtime(), antes)
        principal.idleFor(Duration.ofMillis(1_500))
        assertEquals(antes + 1_500, Plataforma.ahora())
    }

    @Test fun `lo que se le manda a la pantalla corre en el hilo principal, cuando le toca`() {
        assertTrue(Plataforma.pantalla.enSuHilo())
        var enOtro: Boolean? = null
        Thread { enOtro = Plataforma.pantalla.enSuHilo() }.apply { start(); join() }
        assertEquals(false, enOtro)
        var corrio = false
        Plataforma.pantalla.despues(400) { corrio = true }
        principal.idleFor(Duration.ofMillis(399))
        assertFalse(corrio)
        principal.idleFor(Duration.ofMillis(1))
        assertTrue(corrio)
    }

    @Test fun `el registro le avisa a la pantalla como antes - una vez, a los 400 ms`() {
        // Un aviso de otra prueba que quedó sin entregar (Robolectric vacía la cola del hilo principal entre pruebas) no frena este.
        Registro::class.java.getDeclaredField("avisoPendiente").apply { isAccessible = true }.setBoolean(null, false)
        var avisos = 0
        Registro.escuchar { avisos++ }
        try {
            Registro.anotar("Prueba: uno")
            Registro.anotar("Prueba: dos")
            principal.idleFor(Duration.ofMillis(399))
            assertEquals(0, avisos)
            principal.idleFor(Duration.ofMillis(1))
            assertEquals(1, avisos)
        } finally {
            Registro.escuchar(null)
        }
    }

    @Test fun `tus cuentas por su pieza - las mismas que con el Context, en el mismo lugar de antes`() {
        Credenciales.guardarCuenta(contexto, 0, Cuenta("ana", "clave1", "Ana"))
        Credenciales.guardarCuenta(contexto.almacenes, 2, Cuenta("bea", "clave2", "Bea"))
        assertEquals(Cuenta("bea", "clave2", "Bea"), Credenciales.cuenta(contexto, 2))
        assertEquals(Cuenta("ana", "clave1", "Ana"), Credenciales.leer(contexto.almacenes))
        assertEquals(listOf(0, 2), Credenciales.lugaresGuardados(contexto.almacenes))
        // En las preferencias de antes: las cifradas o, si el almacén de llaves falla (como aquí), las sin cifrar de siempre.
        assertEquals("bea", CuentasCifradas.prefs(contexto).getString("a1_usuario", null))
        assertEquals(CuentasCifradas.cifradas(contexto), Credenciales.cifradas(contexto.almacenes))
    }

    @Test fun `el servidor guarda tus cuentas con las mismas reglas - queda lo mismo que en el celular`() {
        val servidor = AlmacenesEnArchivos(tmp.root)
        for (a in listOf(contexto.almacenes, servidor)) {
            Credenciales.guardarCuenta(a, 0, Cuenta("ana", "clave1", "Ana"))
            Credenciales.guardarCuenta(a, 3, Cuenta("eva", "clave3", "Eva"))
            Credenciales.guardarMapaFijadoDelLugar(a, 3, "prt_fild08")
            Credenciales.guardarSoloApoyoDelLugar(a, 3, true)
            // La que lleva el autopiloto pasa al lugar 0 con lo suyo (como al conectar).
            Credenciales.intercambiar(a, 0, 3)
        }
        assertEquals(Cuenta("eva", "clave3", "Eva"), Credenciales.leer(servidor))
        assertEquals(Cuenta("ana", "clave1", "Ana"), Credenciales.cuenta(servidor, 3))
        assertEquals("prt_fild08", Credenciales.mapaFijadoDelLugar(servidor, 0))
        assertTrue(Credenciales.soloApoyoDelLugar(servidor, 0))
        assertFalse(Credenciales.soloApoyoDelLugar(servidor, 3))
        assertEquals(listOf(0, 3), Credenciales.lugaresGuardados(servidor))
        assertFalse(Credenciales.cifradas(servidor))
        assertEquals(contexto.almacenes.secreto().all, servidor.secreto().all)
        // Y queda en su archivo.
        assertEquals(servidor.secreto().all, AlmacenesEnArchivos(tmp.root).secreto().all)
    }

    @Test fun `tus grupos en el servidor - el reparto, el grupo y los interruptores, con sus cuentas`() {
        val servidor = AlmacenesEnArchivos(tmp.root)
        Credenciales.guardarCuenta(servidor, 0, Cuenta("ana", "clave1", "Ana"))
        Credenciales.guardarCuenta(servidor, 1, Cuenta("bea", "clave2", "Bea"))
        val r = TusGrupos.Reparto(listOf(1, 1, TusGrupos.APAGADA, TusGrupos.APAGADA, TusGrupos.APAGADA, TusGrupos.APAGADA))
        Preferencias.guardarReparto(servidor, r)
        assertEquals(r, Preferencias.reparto(AlmacenesEnArchivos(tmp.root)))
        // Las dos cuentas del grupo 1 están guardadas: el grupo se arma.
        assertTrue(Preferencias.grupo(servidor).activo)
        Preferencias.guardarUsarTorre(servidor, false)
        assertFalse(LoQueHaceLaApp.encendida(servidor, "torre"))
        assertFalse(Preferencias.haceSolo(servidor, "torre", "Ana"))
    }
}
