package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Los perfiles de equipo (v1.186): guardar, reemplazar, borrar, comparar y pasar a texto sin perder nada. */
class PerfilesTest {
    private val ana = Cuenta("ana123", "secreta1", "Ana")
    private val beto = Cuenta("beto", "clave2", "Beto")
    private val cami = Cuenta("cami", "clave3", "")
    private val vacia = Cuenta("", "", "")
    private val grupo = Perfiles.Grupo(true, "Ana", "Dani, Eli", true, false, 10)

    private fun perfil(nombre: String = "Equipo A", principal: Cuenta = ana, acs: List<Cuenta> = listOf(beto, cami, vacia, vacia, vacia),
                       apoyo: List<Boolean> = listOf(true, false, false, false, false), g: Perfiles.Grupo? = grupo) =
        Perfiles.Perfil(nombre, principal, acs, apoyo, g)

    @Test
    fun `pasa a texto y vuelve igual`() {
        val l = listOf(perfil(), perfil("Equipo B", beto, listOf(ana, vacia, vacia, vacia, vacia), listOf(false, false, false, false, false), null))
        val vuelta = Perfiles.leer(Perfiles.aTexto(l))
        assertEquals(l, vuelta)
        assertEquals(10, vuelta[0].grupo?.diferenciaEntrada)
        assertNull(vuelta[1].grupo)
    }

    @Test
    fun `lo que no se entiende se salta sin fallar`() {
        assertTrue(Perfiles.leer(null).isEmpty())
        assertTrue(Perfiles.leer("").isEmpty())
        assertTrue(Perfiles.leer("{roto").isEmpty())
        assertTrue(Perfiles.leer("{\"n\":\"no es lista\"}").isEmpty())
        // Uno sin nombre y uno repetido (sin importar mayúsculas) se saltan; el bueno queda.
        val t = """[{"p":{"u":"x"}},{"n":"Bueno","p":{"u":"ana123","c":"s","pj":"Ana"}},{"n":"bueno","p":{"u":"otro"}},7]"""
        val l = Perfiles.leer(t)
        assertEquals(1, l.size); assertEquals("Bueno", l[0].nombre); assertEquals("ana123", l[0].principal.usuario)
        assertTrue(l[0].acompanantes.isEmpty())
    }

    @Test
    fun `guardar reemplaza el del mismo nombre y respeta el tope`() {
        val a = perfil("Equipo A")
        val b = perfil("Equipo B", principal = beto)
        var l = Perfiles.conGuardado(emptyList(), a)!!
        l = Perfiles.conGuardado(l, b)!!
        // El mismo nombre en otras mayúsculas: se reemplaza en su lugar.
        val a2 = perfil("equipo a", principal = cami)
        l = Perfiles.conGuardado(l, a2)!!
        assertEquals(listOf("equipo a", "Equipo B"), l.map { it.nombre })
        assertEquals(cami, l[0].principal)
        // Con el tope lleno, uno nuevo no entra, pero reemplazar sí.
        val llena = (1..Perfiles.MAX_PERFILES).map { perfil("P$it") }
        assertNull(Perfiles.conGuardado(llena, perfil("Otro")))
        assertEquals(Perfiles.MAX_PERFILES, Perfiles.conGuardado(llena, perfil("p3", principal = beto))!!.size)
        // Borrar, sin importar mayúsculas.
        assertEquals(listOf("Equipo B"), Perfiles.sin(l, " EQUIPO A ").map { it.nombre })
    }

    @Test
    fun `el nombre se limpia`() {
        assertEquals("Equipo de noche", Perfiles.nombreValido("  Equipo   de   noche "))
        assertNull(Perfiles.nombreValido("   "))
        assertEquals(Perfiles.MAX_NOMBRE, Perfiles.nombreValido("x".repeat(80))!!.length)
        assertTrue(Perfiles.mismo("Equipo A", " equipo a"))
    }

    @Test
    fun `el mismo equipo aunque cambie el nombre o el largo de las ranuras`() {
        val a = perfil()
        assertTrue(Perfiles.igual(a, a.copy(nombre = "Otro nombre")))
        // Ranuras vacías de más o de menos no cambian el equipo; el «solo apoyo» de una ranura vacía tampoco.
        assertTrue(Perfiles.igual(a, a.copy(acompanantes = listOf(beto, cami), soloApoyo = listOf(true, false))))
        assertTrue(Perfiles.igual(a, a.copy(soloApoyo = listOf(true, false, true, true, false))))
        // Otra contraseña, otro personaje, otro «solo apoyo» o otro grupo: es otro equipo.
        assertFalse(Perfiles.igual(a, a.copy(principal = ana.copy(contrasena = "nueva"))))
        assertFalse(Perfiles.igual(a, a.copy(acompanantes = listOf(beto.copy(personaje = "Beto2"), cami))))
        assertFalse(Perfiles.igual(a, a.copy(soloApoyo = listOf(false, false, false, false, false))))
        assertFalse(Perfiles.igual(a, a.copy(grupo = grupo.copy(lider = "Beto"))))
    }

    @Test
    fun `el resumen dice quién va y nunca la contraseña`() {
        val r = perfil().resumen()
        assertEquals("Principal: Ana (usuario ana123) · 2 acompañantes: Beto, Cuenta 2", r)
        assertFalse("secreta1" in r || "clave2" in r || "clave3" in r)
        assertEquals("Principal: sin cuenta · sin acompañantes", perfil(principal = vacia, acs = emptyList(), apoyo = emptyList()).resumen())
    }
}
