package roidle.servidor

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.app.Credenciales
import roidle.app.Preferencias
import roidle.caza.AlmacenesEnArchivos
import roidle.nucleo.Cuenta
import roidle.nucleo.ListaDeCuentas
import roidle.nucleo.TusGrupos
import roidle.nucleo.TusGrupos.APAGADA
import roidle.nucleo.TusGrupos.SOLA
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.311 (fase 11.2 del plan, decisión 18): tus cuentas llegan al servidor a mano. En el celular, Ajustes › Cuentas › «Guardar tus cuentas»
 * (como lista o como tabla); en la máquina, se pega. Hasta 4, las que deja el juego por persona.
 */
class CuentasDelServidorTest {
    @get:Rule val tmp = TemporaryFolder()

    private val ana = ListaDeCuentas.Fila("ana_lopez1234", "K7mPq2xRt9Lb", "Wynlavain", "Cuenta 1 · Grupo 1")
    private val bea = ListaDeCuentas.Fila("bea.ruiz", "0042-clave", "Beatrix", "Cuenta 2 · Grupo 1")
    // Sin personaje (la app entra con el primero) y con una contraseña que una hoja de cálculo tomaría como fórmula.
    private val eva = ListaDeCuentas.Fila("eva_mx", "=Suma+1", "", "Cuenta 3 · sola")
    private val ivo = ListaDeCuentas.Fila("ivo77", "clave-ivo", "Ivotron")
    private val uma = ListaDeCuentas.Fila("uma99", "clave-uma", "Umanita")

    private fun cuenta(f: ListaDeCuentas.Fila) = Cuenta(f.usuario, f.contrasena, f.personaje)

    /** La carpeta del programa, leída de nuevo (como al volver a abrirlo). */
    private fun servidor() = AlmacenesEnArchivos(tmp.root)

    private fun lugares(r: TusGrupos.Reparto) = (0 until TusGrupos.CUENTAS).map { r.lugar(it) }

    @Test fun `pega la lista del celular - quedan en su orden, juntas en un grupo, y los demás lugares apagados`() {
        val r = CuentasDelServidor.poner(servidor(), ListaDeCuentas.lista(listOf(ana, bea, eva), hoy = 1_766_300_000_000L))
        assertEquals(CuentasDelServidor.Resultado.Puestas(listOf(cuenta(ana), cuenta(bea), cuenta(eva))), r)
        // Las lee la caza de sus archivos.
        val otraVez = servidor()
        assertEquals(listOf(0, 1, 2), Credenciales.lugaresGuardados(otraVez))
        assertEquals(listOf(cuenta(ana), cuenta(bea), cuenta(eva)), (0..2).map { Credenciales.cuenta(otraVez, it) })
        val reparto = Preferencias.reparto(otraVez)
        assertEquals(listOf(1, 1, 1, APAGADA, APAGADA, APAGADA), lugares(reparto))
        assertEquals(0, reparto.lider(1, listOf(0, 1, 2)))
        assertNull(CuentasDelServidor.problema(otraVez))
    }

    @Test fun `pega la tabla del celular - también las contraseñas que la hoja de cálculo cambiaría`() {
        val numeros = ListaDeCuentas.Fila("ivo77", "004217", "Ivotron")
        val r = CuentasDelServidor.poner(servidor(), ListaDeCuentas.tabla(listOf(numeros, eva)))
        assertEquals(CuentasDelServidor.Resultado.Puestas(listOf(Cuenta("ivo77", "004217", "Ivotron"), cuenta(eva))), r)
        assertEquals(listOf(Cuenta("ivo77", "004217", "Ivotron"), cuenta(eva)), (0..1).map { Credenciales.cuenta(servidor(), it) })
    }

    @Test fun `con más de 4 no cambia nada - el juego deja 4 por persona`() {
        val s = servidor()
        CuentasDelServidor.poner(s, ListaDeCuentas.lista(listOf(ana, bea)))
        val r = CuentasDelServidor.poner(s, ListaDeCuentas.lista(listOf(ana, bea, eva, ivo, uma)))
        assertIs<CuentasDelServidor.Resultado.NoSePuede>(r)
        assertTrue("hay 5 cuentas" in r.motivo && "4 por persona" in r.motivo, r.motivo)
        val otraVez = servidor()
        assertEquals(listOf(0, 1), Credenciales.lugaresGuardados(otraVez))
        assertEquals(listOf(1, 1, APAGADA, APAGADA, APAGADA, APAGADA), lugares(Preferencias.reparto(otraVez)))
    }

    @Test fun `sin ninguna cuenta en lo pegado no cambia nada`() {
        val s = servidor()
        CuentasDelServidor.poner(s, ListaDeCuentas.lista(listOf(ana)))
        for (texto in listOf("", "hola, esto no es una cuenta", "Usuario: sin_su_clave")) {
            val r = CuentasDelServidor.poner(s, texto)
            assertIs<CuentasDelServidor.Resultado.NoSePuede>(r)
            assertTrue("«Guardar tus cuentas»" in r.motivo, r.motivo)
        }
        assertEquals(listOf(0), Credenciales.lugaresGuardados(servidor()))
        assertEquals(cuenta(ana), Credenciales.cuenta(servidor(), 0))
    }

    @Test fun `pegar otra vez reemplaza a las de antes - no queda nada de ellas`() {
        val s = servidor()
        CuentasDelServidor.poner(s, ListaDeCuentas.lista(listOf(ana, bea, eva, ivo)))
        Credenciales.guardarMapaFijadoDelLugar(s, 3, "prt_fild08")
        CuentasDelServidor.poner(s, ListaDeCuentas.lista(listOf(uma)))
        val otraVez = servidor()
        assertEquals(listOf(0), Credenciales.lugaresGuardados(otraVez))
        assertEquals(cuenta(uma), Credenciales.cuenta(otraVez, 0))
        assertNull(Credenciales.mapaFijadoDelLugar(otraVez, 3))
        assertEquals(listOf(1, APAGADA, APAGADA, APAGADA, APAGADA, APAGADA), lugares(Preferencias.reparto(otraVez)))
        val archivos = tmp.root.walk().filter { it.isFile }.toList()
        for (vieja in listOf(ana, bea, eva, ivo)) assertTrue(archivos.none { vieja.contrasena in it.readText() }, vieja.usuario)
    }

    @Test fun `las contraseñas quedan solo en el archivo secreto, que solo lee el usuario del programa`() {
        CuentasDelServidor.poner(servidor(), ListaDeCuentas.lista(listOf(ana, bea)))
        val conClaves = tmp.root.walk().filter { f -> f.isFile && listOf(ana, bea).any { it.contrasena in f.readText() } }.toList()
        assertEquals(1, conClaves.size, conClaves.toString())
        val secreto = conClaves.single()
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(secreto.toPath())))
        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(secreto.parentFile.toPath())))
    }

    @Test fun `qué impide cazar - sin cuentas, todas apagadas o más de 4 encendidas`() {
        val s = servidor()
        assertTrue("No hay cuentas" in CuentasDelServidor.problema(s)!!)
        CuentasDelServidor.poner(s, ListaDeCuentas.lista(listOf(ana, bea)))
        assertNull(CuentasDelServidor.problema(s))
        Preferencias.guardarReparto(s, TusGrupos.Reparto(List(TusGrupos.CUENTAS) { APAGADA }))
        assertTrue("apagadas" in CuentasDelServidor.problema(s)!!)
        // Cinco encendidas (el programa no las deja así: llegaron por otro lado) no cazan.
        listOf(ana, bea, eva, ivo, uma).forEachIndexed { l, f -> Credenciales.guardarCuenta(s, l, cuenta(f)) }
        Preferencias.guardarReparto(s, TusGrupos.Reparto())
        assertTrue("Hay 5 cuentas encendidas" in CuentasDelServidor.problema(s)!!)
        Preferencias.guardarReparto(s, TusGrupos.Reparto(listOf(1, 1, SOLA, 2, APAGADA, APAGADA)))
        assertNull(CuentasDelServidor.problema(s))
    }

    @Test fun `el resumen dice dónde juega cada una, sin las contraseñas y con el usuario tapado`() {
        val s = servidor()
        CuentasDelServidor.poner(s, ListaDeCuentas.lista(listOf(ana, bea, eva)))
        val r = CuentasDelServidor.resumen(s)
        assertEquals(
            """
            Cuentas en el servidor (3 de 4):
              1. Wynlavain · usuario an•••34 · Grupo 1, lo lleva
              2. Beatrix · usuario be•••iz · Grupo 1
              3. (el primer personaje de la cuenta) · usuario ev•••mx · Grupo 1
            """.trimIndent(),
            r,
        )
        for (dato in listOf(ana.contrasena, bea.contrasena, eva.contrasena, ana.usuario, bea.usuario)) assertFalse(dato in r, dato)
        // Sola en su grupo, sola por elección y apagada.
        Preferencias.guardarReparto(s, TusGrupos.Reparto(listOf(1, SOLA, APAGADA, APAGADA, APAGADA, APAGADA)))
        assertEquals(
            """
            Cuentas en el servidor (2 de 4):
              1. Wynlavain · usuario an•••34 · juega sola (única de Grupo 1)
              2. Beatrix · usuario be•••iz · juega sola
              3. (el primer personaje de la cuenta) · usuario ev•••mx · apagada
            """.trimIndent(),
            CuentasDelServidor.resumen(s),
        )
        assertEquals("No hay cuentas en el servidor. Ponlas con: java -jar roidle-servidor.jar cuentas",
            CuentasDelServidor.resumen(AlmacenesEnArchivos(tmp.newFolder("vacia"))))
    }
}
