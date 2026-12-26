package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.Almacenes
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.Guardado
import roidle.caza.LadoDeLaCaza
import roidle.nucleo.Cuenta
import roidle.nucleo.Evento
import roidle.nucleo.Perfiles
import roidle.nucleo.TusGrupos
import java.io.File

/**
 * v1.333, la revisión de errores del área 17 (la app por fuera): lo que se guarda de tus cuentas (el mapa fijado de cada ranura, los
 * perfiles) y las notas de la build con los nombres del juego.
 */
class ElGuardadoV333Test {
    @get:Rule val tmp = TemporaryFolder()

    private class Lado : LadoDeLaCaza {
        override fun enCurso(texto: String): Boolean = true
        override fun avisar(id: Int, titulo: String, texto: String) {}
        override fun despierto(si: Boolean) {}
        override fun termino() {}
        override fun alReloj(tranquilo: Boolean) {}
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
    }

    /** Como el celular: las cuentas cifradas y, mientras el almacén de llaves falla, en otro archivo sin cifrar ([CuentasCifradas]). */
    private class ConLlavero(dir: File) : Almacenes {
        private val base = AlmacenesEnArchivos(dir)
        var falla = false
        override fun guardado(nombre: String): Guardado = base.guardado(nombre)
        override val carpeta: File get() = base.carpeta
        override fun secreto(): Guardado = base.guardado(if (falla) "cuenta_simple" else "cuenta")
        override val cifrado: Boolean get() = !falla
    }

    private fun llamar(o: Any, nombre: String, vararg args: Any?): Any? =
        o.javaClass.declaredMethods.single { it.name == nombre && it.parameterCount == args.size }.apply { isAccessible = true }.invoke(o, *args)

    @Suppress("UNCHECKED_CAST")
    private fun mapasFijados() =
        Caza::class.java.getDeclaredField("mapasFijados").apply { isAccessible = true }.get(null) as MutableMap<Int, String>

    private fun olvidarPerfilesLeidos() {
        for (n in listOf("perfilesLeidos", "activoLeido")) Credenciales::class.java.getDeclaredField(n).apply { isAccessible = true }.set(null, null)
    }

    @After fun despues() {
        mapasFijados().clear()
        olvidarPerfilesLeidos()
        Autopiloto.alCambiarFijado = null
    }

    @Test fun `al cargar un perfil con otra cuenta en la ranura, el mapa fijado de la de antes se olvida`() {
        val alm = AlmacenesEnArchivos(tmp.root)
        Credenciales.guardarCuenta(alm, 0, Cuenta("ana", "x", "Ana"))
        Credenciales.guardarCuenta(alm, 1, Cuenta("bea", "y", "Bea"))
        Credenciales.guardarMapaFijado(alm, 0, "prt_fild08")
        // El mismo equipo: Bea sigue con su mapa.
        Credenciales.cargarPerfil(alm, Perfiles.Perfil("Igual", Cuenta("ana", "x", "Ana"), listOf(Cuenta("bea", "y", "Bea")), listOf(false), null))
        assertEquals("prt_fild08", Credenciales.mapaFijado(alm, 0))
        // Cleo en su ranura: antes se quedaba con el mapa de Bea (el lugar 0 y Ajustes ya lo olvidaban).
        Credenciales.cargarPerfil(alm, Perfiles.Perfil("Otro", Cuenta("ana", "x", "Ana"), listOf(Cuenta("cleo", "z", "Cleo")), listOf(false), null))
        assertNull(Credenciales.mapaFijado(alm, 0))
    }

    @Test fun `la cuenta nueva de una ranura no va al mapa que le fijaste a la de antes`() {
        val alm = AlmacenesEnArchivos(tmp.root)
        Credenciales.guardarCuenta(alm, 1, Cuenta("bea", "y", "Bea"))
        Credenciales.guardarMapaFijado(alm, 0, "prt_fild08")
        val caza = Caza(alm, Lado())
        // Al conectarla, el suyo (y queda en la memoria del proceso, para reconectarla).
        assertEquals("prt_fild08", llamar(caza, "mapaFijadoAlConectar", 0))
        assertEquals("prt_fild08", Caza.mapaFijadoDe(0))
        // Cambias a Bea por Cleo en Ajustes: lo guardado se olvida y, antes, la memoria la mandaba igual al Campo de Prontera.
        Credenciales.guardarCuenta(alm, 1, Cuenta("cleo", "z", "Cleo"))
        assertNull(llamar(caza, "mapaFijadoAlConectar", 0))
        assertNull(Caza.mapaFijadoDe(0))
    }

    @Test fun `la que pasa al lugar 0 no se lleva el mapa fijado de la que estaba antes en su lugar`() {
        val alm = AlmacenesEnArchivos(tmp.root)
        Credenciales.guardarCuenta(alm, 0, Cuenta("ana", "x", "Ana"))
        Credenciales.guardarCuenta(alm, 1, Cuenta("cleo", "z", "Cleo"))
        // Cleo, en la cuenta 2, lleva tu primer grupo; en la memoria del proceso sigue el mapa que le fijaste a Bea en esa ranura.
        Preferencias.guardarReparto(alm, TusGrupos.Reparto().conLider(1))
        mapasFijados()[0] = "prt_fild08"
        Autopiloto.alCambiarFijado = { Preferencias.guardarMapaFijadoPrincipal(alm) }
        llamar(Caza(alm, Lado()), "ponerConductoraEnSuLugar")
        assertEquals("cleo", Credenciales.cuenta(alm, 0).usuario)
        // Antes: Cleo llevaba el grupo fijada al mapa de Bea.
        assertNull(Preferencias.mapaFijadoPrincipal(alm))
    }

    @Test fun `fijar o soltar el mapa de una acompañante sin la caza andando no cambia nada`() {
        // «No está conectado.», y antes quedaba en la memoria: al conectar iba igual a ese mapa.
        assertFalse(Caza.fijarMapaAcompanante(0, "prt_fild08"))
        assertNull(Caza.mapaFijadoDe(0))
        mapasFijados()[0] = "pay_fild04"
        assertFalse(Caza.fijarMapaAcompanante(0, null))
        assertEquals("pay_fild04", Caza.mapaFijadoDe(0))
        assertFalse(Caza.fijarMapaAcompanante(0, "prt_fild08"))
        assertEquals("pay_fild04", Caza.mapaFijadoDe(0))
    }

    @Test fun `un fallo pasajero del almacén de llaves no borra tus perfiles`() {
        val alm = ConLlavero(tmp.root)
        Credenciales.guardarCuenta(alm, 0, Cuenta("ana", "x", "Ana"))
        assertNotNull(Credenciales.guardarPerfil(alm, "Viejo"))
        olvidarPerfilesLeidos()
        // Falla un momento: se lee el archivo sin cifrar, que no tiene perfiles.
        alm.falla = true
        assertEquals(emptyList<String>(), Credenciales.perfiles(alm).map { it.nombre })
        assertEquals("", Credenciales.perfilActivo(alm))
        // Vuelve a andar: antes la lista vacía quedaba para todo el proceso...
        alm.falla = false
        assertEquals(listOf("Viejo"), Credenciales.perfiles(alm).map { it.nombre })
        assertEquals("Viejo", Credenciales.perfilActivo(alm))
        // ...y «Guardar perfil» la escribía en el cifrado: se perdía «Viejo».
        assertNotNull(Credenciales.guardarPerfil(alm, "Nuevo"))
        olvidarPerfilesLeidos()
        assertEquals(setOf("Viejo", "Nuevo"), Credenciales.perfiles(alm).map { it.nombre }.toSet())
    }

    @Test fun `las notas de la build dicen la clase como el juego en español`() {
        val alm = AlmacenesEnArchivos(tmp.root)
        // Antes: «Build: Ana es Novicio; …».
        val (b0, nota0) = Preferencias.resolverBuild(alm, "Ana", "Novice", 5, null)
        assertNull(b0)
        assertEquals("Build: Ana es Principiante; no le elijo build sola (depende de la clase que tome). Elígela en BOT si quieres.", nota0)
        // Un Caballero con una build de Mago: antes, «Build: Beto ahora es Knight y …».
        val maga = Registro.datos.builds.first { "Mage" in it.camino && "Knight" !in it.camino }
        Preferencias.guardarBuild(alm, "Beto", maga.id)
        val (b1, nota1) = Preferencias.resolverBuild(alm, "Beto", "Knight", 60, null)
        assertNotNull(b1)
        assertTrue(nota1.orEmpty(), nota1.orEmpty().startsWith("Build: Beto ahora es Caballero y «${maga.nombre}» no es de su camino;"))
    }
}
