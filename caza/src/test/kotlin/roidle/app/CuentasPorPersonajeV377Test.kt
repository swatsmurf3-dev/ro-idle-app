package roidle.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.Almacenes
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.caza.RedOkHttp
import roidle.nucleo.ConfigServidor
import roidle.nucleo.Cuenta
import roidle.nucleo.CuentaNueva
import roidle.nucleo.Evento
import roidle.nucleo.Paso
import roidle.nucleo.Personaje
import roidle.nucleo.TusGrupos
import java.util.concurrent.Executors

/**
 * v1.377 (Angel, 26-dic: «que al guardar los grupos o cuentas etc aparezcan mejor por qué personaje es su nivel y clase»): la caza anota quién es cada
 * cuenta al entrar, al subir de nivel y al cambiar de clase; queda guardado con ella (también en los perfiles) y se borra con ella.
 */
class CuentasPorPersonajeV377Test {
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
        Registro.nombrePersonaje = ""; Registro.clase = null; Registro.paso = Paso.DETENIDO; Registro.mapaActual = ""; Registro.atributos = null
        (Registro.leer("parametros") as MutableMap<*, *>).clear(); (Registro.leer("lineas") as MutableCollection<*>).clear()
        Acompanantes.lista.clear(); Autopiloto.build = null
    }

    private fun pj(ranura: Int, nombre: String, clase: Int, nivel: Int) = Personaje(100L + ranura, ranura, nombre, clase, nivel, 40, 0, "prontera", 1, 1, 1, 1, 1, 1)
    private fun quien(a: Almacenes, lugar: Int) = Credenciales.quienEs(a, Credenciales.cuenta(a, lugar)).renglon
    private fun guardadoEnElTelefono() = tmp.root.walkTopDown().filter { it.isFile }.joinToString("\n") { it.readText() }

    @Test fun `la caza anota quien es cada cuenta - la que lleva el autopiloto y las demas`() {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira())
        Credenciales.guardarCuenta(caza, 0, Cuenta("draus_01", "c", ""))
        Credenciales.guardarCuenta(caza, 1, Cuenta("Sand_7", "c", "SandSliner"))
        Preferencias.guardarReparto(caza, TusGrupos.Reparto(listOf(1, 1) + List(4) { TusGrupos.APAGADA }))
        assertEquals("sin haber entrado, su usuario o su nombre", listOf("draus_01", "SandSliner"), listOf(quien(caza, 0), quien(caza, 1)))
        // Arrancan las dos de verdad; la conexión, a una dirección de este equipo donde no contesta nadie.
        val hilo = Executors.newSingleThreadScheduledExecutor()
        caza.poner("hilo", hilo)
        hilo.submit { caza.llamar("iniciarPrincipal", RedOkHttp(hilo, {}, { _, _ -> }, { _, _, _ -> }), ConfigServidor(proxy = "ws://127.0.0.1:9")) }.get()
        hilo.shutdownNow()
        @Suppress("UNCHECKED_CAST") fun leDicen(sesion: Any, e: Evento) = (sesion.leer("oyente") as (Evento) -> Unit)(e)
        val principal = caza.leer("sesion")!!; val otra = (caza.leer("companeros") as List<*>).single()!!.leer("sesion")!!

        leDicen(principal, Evento.Personajes(listOf(pj(1, "Bruma", 8, 55), pj(0, "Draus", 7, 78)), entera = true))
        leDicen(otra, Evento.Personajes(listOf(pj(0, "SandSliner", 19, 76)), entera = true))
        assertEquals("Draus · Caballero · Nv 78", quien(caza, 0)); assertEquals("SandSliner · Bardo · Nv 76", quien(caza, 1))
        // Entran y suben de nivel: cada una lo suyo.
        leDicen(principal, Evento.Ficha(pj(0, "Draus", 7, 78), "prontera")); leDicen(otra, Evento.Ficha(pj(0, "SandSliner", 19, 76), "prontera"))
        leDicen(principal, Evento.Parametro("Nivel base", 79)); leDicen(principal, Evento.Parametro("Nivel de clase", 50)); leDicen(otra, Evento.Parametro("Nivel base", 77))
        assertEquals("Draus · Caballero · Nv 79", quien(caza, 0)); assertEquals("SandSliner · Bardo · Nv 77", quien(caza, 1))
        // Cambia de clase: el juego vuelve a dar la ficha de cuando entró; el nivel de ahora se queda.
        leDicen(otra, Evento.Ficha(pj(0, "SandSliner", 4020, 76), "prontera"))
        assertTrue(quien(caza, 1), quien(caza, 1).startsWith("SandSliner · ") && quien(caza, 1).endsWith(" · Nv 77") && "Bardo ·" !in quien(caza, 1))
        // El programa se cierra y vuelve a abrir, sin conectar nada: igual. El otro personaje de la cuenta, también.
        val otraVez = AlmacenesEnArchivos(tmp.root)
        assertEquals("Draus · Caballero · Nv 79", quien(otraVez, 0))
        assertEquals("Bruma · Sacerdote · Nv 55", Credenciales.quienEs(otraVez, Cuenta("DRAUS_01", "", "1")).renglon)
    }

    @Test fun `queda mientras la cuenta esta en la app, en un perfil o entre las creadas, y al quitarla no queda ni su usuario`() {
        val a = AlmacenesEnArchivos(tmp.root)
        Credenciales.guardarCuenta(a, 0, Cuenta("draus_01", "c", "Draus")); Credenciales.guardarCuenta(a, 1, Cuenta("sand_7", "c", "SandSliner"))
        Preferencias.guardarReparto(a, TusGrupos.Reparto())
        Credenciales.guardarCuentasNuevas(a, listOf(CuentaNueva("Ana Ruiz", "1", "a@b.c", "nueva_9", "c", true, "Wynlavain", generada = 5L, creada = 6L, conPersonaje = true)))
        Credenciales.anotarPersonajes(a) { it.conLista("draus_01", listOf(pj(0, "Draus", 7, 78)), true).conLista("sand_7", listOf(pj(0, "SandSliner", 19, 76)), true)
            .conCreado("nueva_9", "Wynlavain", 0) }
        Credenciales.guardarPerfil(a, "Farm")
        val delPerfil = { Credenciales.perfiles(a).single().let { p -> p.renglones { c -> Credenciales.quienEs(a, c) } } }
        assertEquals("•  Draus · Caballero · Nv 78 · lleva el grupo\n•  SandSliner · Bardo · Nv 76", delPerfil())
        // Fuera de la app, sigue en su perfil; la creada, en su lista.
        Credenciales.borrarCuenta(a, 1)
        assertEquals("•  Draus · Caballero · Nv 78 · lleva el grupo\n•  SandSliner · Bardo · Nv 76", delPerfil())
        // Sin su perfil, no queda nada de ella en el teléfono; de las otras, sí.
        assertTrue("sand_7" in guardadoEnElTelefono())
        Credenciales.borrarPerfil(a, "Farm")
        assertFalse("sand_7" in guardadoEnElTelefono() || "SandSliner" in guardadoEnElTelefono())
        assertEquals("Draus · Caballero · Nv 78", quien(a, 0)); assertEquals("Wynlavain · Principiante · Nv 1", Credenciales.quienEs(a, Cuenta("nueva_9", "", "")).renglon)
        // Otra cuenta en su lugar: la de antes se olvida.
        Credenciales.guardarCuenta(a, 0, Cuenta("nueva_9", "c", "Wynlavain"))
        assertFalse("draus_01" in guardadoEnElTelefono())
        assertEquals("Wynlavain · Principiante · Nv 1", quien(a, 0))
    }

    @Test fun `el nombre de la clase, sin leer los datos del juego, es el mismo que dan los datos`() {
        // Si el juego le cambia el nombre a una (o llega una nueva), va también a `Registro.CLASES_ES`.
        val tabla = Registro.leer("CLASES_ES") as Map<*, *>
        assertEquals(Registro.datos.clases.values.associate { it.job to it.nombreEs }.toSortedMap(), tabla.mapKeys { it.key as Int }.toSortedMap())
        for (id in tabla.keys) assertEquals(Registro.claseNombre(id as Int), Registro.claseNombreSinDatos(id))
        // La pantalla de conectar los pide en su hilo: esa función mira la tabla primero.
        val fuente = java.io.File("src/main/kotlin/roidle/app/Credenciales.kt").takeIf { it.exists() }?.readText() ?: return
        assertTrue("claseNombreSinDatos(it)" in fuente && "Registro.claseNombre(it)" !in fuente)
    }

    @Test fun `si no se puede guardar, la caza sigue`() {
        class Falla(val a: Almacenes, var falla: Boolean = false) : Almacenes by a { override fun secreto() = if (falla) error("llave rota") else a.secreto() }
        val almacenes = Falla(AlmacenesEnArchivos(tmp.root)); val caza = Caza(almacenes, LadoDeMentira())
        caza.poner("cuentaPrincipal", Cuenta("draus_01", "c", "")); almacenes.falla = true
        caza.llamar("anotarQuienEs", Cuenta("draus_01", "c", ""), "Draus", Evento.Personajes(listOf(pj(0, "Draus", 7, 78)), true))
        assertTrue(Registro.bitacora(5), "Cuentas: no pude guardar quién es Draus" in Registro.bitacora(5))
        assertFalse("su usuario no va al registro", "draus_01" in Registro.bitacora(20))
    }
}
