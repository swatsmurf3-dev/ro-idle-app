package roidle.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.caza.RedOkHttp
import roidle.nucleo.ApoyoAtrasado
import roidle.nucleo.Cuenta
import roidle.nucleo.DecisorDeRoles
import roidle.nucleo.Evento
import roidle.nucleo.Red
import roidle.nucleo.Rol
import roidle.nucleo.Sesion
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.TusGrupos
import java.util.concurrent.Executor

/**
 * v1.327, la revisión de errores del área 12 (la caza, hasta la línea 2600 de `Caza.kt`). Lo de adentro de la caza (sus acompañantes, sus
 * pasos) es privado: estas pruebas lo llaman por reflexión, sin conectar nada.
 */
class LaCaza1V327Test {
    @get:Rule val tmp = TemporaryFolder()

    private class Lado : LadoDeLaCaza {
        override fun enCurso(texto: String): Boolean = true
        override fun avisar(id: Int, titulo: String, texto: String) {}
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

    /** Una acompañante de la caza ([Caza] la guarda con su sesión y su conexión), sin conectar. */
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
    private fun estatico(nombre: String) = Caza::class.java.getDeclaredField(nombre).apply { isAccessible = true }.get(null) as MutableMap<*, *>

    private fun conMision(c: Any) {
        poner(c, "mapaDelPiloto", "pay_fild04"); poner(c, "cazaPiloto", "c:1:2:pay_fild04"); poner(c, "destinoPropio", "pay_fild04")
        poner(c, "ignorarMision", listOf(1002, 1113))
    }

    @Test fun `la que pasa a seguir a la que lleva su grupo suelta lo de su piloto de cuando elegía su mapa`() {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), Lado())
        // Jugaba sola, con su piloto en una misión (ignoraba todo menos el monstruo de la misión), y ahora sigue a la que lleva su grupo.
        val sigue = companero(Acompanante(1).apply { nombre = "Bea"; independiente = true; sigueA = 2 })
        conMision(sigue)
        llamar(caza, "cambioDeGrupo", sigue)
        // Antes se quedaba: cazando aparte (por el nivel, en un mapa que no le abre al grupo) ignoraba lo de su misión de antes.
        assertNull(leer(sigue, "ignorarMision"))
        assertNull(leer(sigue, "mapaDelPiloto"))
        assertEquals("", leer(sigue, "cazaPiloto"))
        assertNull(leer(sigue, "destinoPropio"))
        // La que pasa a llevar su grupo sigue eligiendo su mapa: su piloto sigue con lo suyo.
        val lleva = companero(Acompanante(2).apply { nombre = "Cid"; independiente = true; lideraGrupo = true; numeroDeGrupo = 2 })
        conMision(lleva)
        llamar(caza, "cambioDeGrupo", lleva)
        assertEquals(listOf(1002, 1113), leer(lleva, "ignorarMision"))
        assertEquals("pay_fild04", leer(lleva, "mapaDelPiloto"))
    }

    @Test fun `la que pasa al lugar 0 para llevar el grupo conserva su mapa fijado`() {
        val alm = AlmacenesEnArchivos(tmp.root)
        Credenciales.guardarCuenta(alm, 0, Cuenta("ana", "x", "Ana"))
        Credenciales.guardarCuenta(alm, 1, Cuenta("bea", "y", "Bea"))
        // Bea, en la cuenta 2, lleva tu primer grupo, con un mapa fijado.
        Preferencias.guardarReparto(alm, TusGrupos.Reparto().conLider(1))
        Credenciales.guardarMapaFijadoDelLugar(alm, 1, "prt_fild08")
        // Como al conectar ([Caza.arrancar]): el mapa fijado de la principal se guarda cada vez que cambia.
        Autopiloto.alCambiarFijado = { Preferencias.guardarMapaFijadoPrincipal(alm) }
        try {
            llamar(Caza(alm, Lado()), "ponerConductoraEnSuLugar")
            assertEquals("bea", Credenciales.cuenta(alm, 0).usuario)
            assertEquals("ana", Credenciales.cuenta(alm, 1).usuario)
            // Antes se guardaba y enseguida se borraba (al soltar el mapa fijado de la app): Bea llevaba el grupo sin su mapa.
            assertEquals(Triple("Bea", "prt_fild08", null), Preferencias.mapaFijadoPrincipal(alm))
        } finally {
            Autopiloto.alCambiarFijado = null
            estatico("mapasFijados").clear(); estatico("pilotosGuardados").clear()
        }
    }

    @Test fun `sin saber aún el nivel de la principal el que mata no sale del grupo`() {
        val alm = AlmacenesEnArchivos(tmp.root)
        Credenciales.guardarCuenta(alm, 0, Cuenta("ana", "x", "Ana"))
        Credenciales.guardarCuenta(alm, 1, Cuenta("bea", "y", "Bea"))
        // Las dos en tu primer grupo, que lleva la principal.
        Preferencias.guardarReparto(alm, TusGrupos.Reparto())
        assertTrue(Preferencias.grupo(alm).activo)
        val caza = Caza(alm, Lado())
        // La principal se está conectando: su sesión existe, pero el juego todavía no dijo su nivel.
        poner(caza, "sesion", sesionSinConectar())
        Registro.nuevaSesion(); Registro.grupoMiembro = false
        try {
            val c = companero(Acompanante(0).apply { nombre = "Bea"; nivel = 60L; rol = DecisorDeRoles.Asignacion(Rol.CUERPO, "") })
            // Antes contaba como Nv 1: «Su líder, que lleva el grupo, está 59 niveles por debajo (Nv 1)… Salgo del grupo».
            assertEquals(false, llamar(caza, "atrasadoParaElReparto", c, null))
            assertEquals(ApoyoAtrasado.Arriba.NO, leer(c, "arriba"))
            // Con su nivel, la regla de siempre: con la principal en Nv 1, el que mata sale (en sus mapas se llevaría la EXP).
            Registro.aplicar(Evento.Parametro("Nivel base", 1L))
            assertEquals(true, llamar(caza, "atrasadoParaElReparto", c, null))
            assertEquals(ApoyoAtrasado.Arriba.SALE, leer(c, "arriba"))
        } finally {
            Registro.nuevaSesion()
        }
    }
}
