package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.290: el apoyo de la línea del Acólito pasa al espacio de pelea de las builds de puntos cuando caza sola (aparte por el nivel, con el
 * mapa del grupo cerrado o por su cuenta) y entra con él a su plaza, aunque no tenga «Solo apoyo». La app lo decidía con su papel de ahora,
 * que cazando sola (o con la principal en su plaza) es el de quien caza sola, «apoyo y ataque»: sin «Solo apoyo» no pasaba al de pelea o, si
 * ya estaba, al minuto volvía al de apoyo, y entraba a su plaza con INT. Ahora lo dice también su build ([VagaDePelea.esApoyo]).
 */
class EspacioDelApoyoV290Test {
    private val curar = mapOf(28 to 10, 29 to 3, 34 to 10)

    /** La Acólita de apoyo (Nv 39, «Apoyo de lanzamiento rápido», sin «Solo apoyo») con los atributos de [atr]. */
    private fun acolita(atr: Atributos, build: String? = "sacerdote-fastcast", soloApoyo: Boolean = false) =
        PerfilDeCombate("Bruma", 4, 39, atr, 616, "Mace", curar, soloApoyo = soloApoyo, buildId = build)

    private val deApoyo = Atributos(1, 1, 11, 38, 19, 1)
    private val dePelea = Atributos(41, 11, 1, 1, 25, 1)
    private val arquero = PerfilDeCombate("Lider", 3, 45, Atributos(1, 32, 15, 7, 54, 1), 1800, "Bow", emptyMap())

    /** Lo que antes decidía la app: «Solo apoyo» o su papel de ahora. */
    private fun antes(p: PerfilDeCombate, rol: Rol?) = p.soloApoyo || rol == Rol.APOYO

    @Test
    fun `cazando sola sigue siendo el apoyo y pasa al espacio de pelea`() {
        // Con el grupo, solo apoya; sola (aparte, por su cuenta o con la principal en su plaza), también ataca.
        val conElGrupo = DecisorDeRoles.asignar(listOf(arquero, acolita(deApoyo)))["Bruma"]!!.rol
        val sola = DecisorDeRoles.asignar(listOf(acolita(deApoyo)))["Bruma"]!!.rol
        assertEquals(Rol.APOYO, conElGrupo)
        assertEquals(Rol.APOYO_ATAQUE, sola)
        // Antes: con ese papel, sin espacio pedido (la sesión la devolvía al de apoyo al minuto).
        assertNull(VagaDePelea.quiere(4, antes(acolita(deApoyo), sola), sola = true))
        // Ahora: por su build sigue siendo el apoyo.
        assertTrue(VagaDePelea.esApoyo(4, "sacerdote-fastcast", soloApoyo = false, rolApoyo = sola == Rol.APOYO))
        assertEquals(VagasDeAtributos.PELEA, VagaDePelea.quiere(4, VagaDePelea.esApoyo(4, "sacerdote-fastcast", false, sola == Rol.APOYO), sola = true))
        // Ya en el espacio de pelea (FUE, INT 1): sola, «apoyo y ataque»; con el grupo, otra vez solo apoyo, y vuelve al espacio de apoyo.
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.asignar(listOf(acolita(dePelea)))["Bruma"]!!.rol)
        val deVuelta = DecisorDeRoles.asignar(listOf(arquero, acolita(dePelea)))["Bruma"]!!.rol
        assertEquals(Rol.APOYO, deVuelta)
        assertEquals(VagasDeAtributos.APOYO, VagaDePelea.quiere(4, VagaDePelea.esApoyo(4, "sacerdote-fastcast", false, deVuelta == Rol.APOYO), sola = false))
        // Con «Solo apoyo», como antes.
        assertTrue(VagaDePelea.esApoyo(4, null, soloApoyo = true, rolApoyo = false))
        // El Sacerdote y las transclases, igual.
        assertTrue(VagaDePelea.esApoyo(8, "sacerdote-suporte", false, false))
        assertTrue(VagaDePelea.esApoyo(4009, "sacerdote-suporte", false, false))
    }

    @Test
    fun `una build de dano, otra clase o sin build no cambian`() {
        // La build de batalla ataca también en grupo: no es el apoyo y la app no toca sus espacios.
        val batalla = PerfilDeCombate("Sol", 8, 60, Atributos(60, 30, 10, 1, 35, 1), 3000, "Mace", curar, buildId = "sacerdote-batalha")
        assertEquals(Rol.APOYO_ATAQUE, DecisorDeRoles.asignar(listOf(arquero, batalla))["Sol"]!!.rol)
        for (b in DecisorDeRoles.BUILDS_DE_DANO) assertFalse(VagaDePelea.esApoyo(8, b, false, false), b)
        assertNull(VagaDePelea.quiere(8, VagaDePelea.esApoyo(8, "sacerdote-batalha", false, false), sola = true))
        // Sin build (todavía no llegó, o «No seguir build»), lo dice su papel, como antes.
        assertFalse(VagaDePelea.esApoyo(4, null, false, false))
        assertTrue(VagaDePelea.esApoyo(4, null, false, true))
        // El Bardo de apoyo es el apoyo, pero el espacio de pelea es de la línea del Acólito; el Monje no.
        assertTrue(VagaDePelea.esApoyo(19, "bardo-bragi", false, true))
        assertNull(VagaDePelea.quiere(19, true, sola = true))
        assertFalse(VagaDePelea.esApoyo(15, "monge-combo", false, false))
        // Lo mismo que el reparto de papeles en grupo.
        assertTrue(DecisorDeRoles.soloApoyaEnGrupo("Acolyte", "sacerdote-fastcast"))
        assertTrue(DecisorDeRoles.soloApoyaEnGrupo("Priest", "sacerdote-suporte"))
        assertFalse(DecisorDeRoles.soloApoyaEnGrupo("Priest", "sacerdote-magnus"))
        assertFalse(DecisorDeRoles.soloApoyaEnGrupo("Monk", "monge-combo"))
    }

    @Test
    fun `dice por que caza sola al cambiar de espacio`() {
        assertEquals("cazo sola para alcanzar al grupo: con FUE y DES mato mucho más que con INT",
            VagaDePelea.porQue(VagasDeAtributos.PELEA, VagaDePelea.Sola.ATRASADA))
        assertEquals("cazo sola mientras el mapa del grupo no me abre: con FUE y DES mato mucho más que con INT",
            VagaDePelea.porQue(VagasDeAtributos.PELEA, VagaDePelea.Sola.MAPA_CERRADO))
        assertEquals("juego por mi cuenta: con FUE y DES mato mucho más que con INT",
            VagaDePelea.porQue(VagasDeAtributos.PELEA, VagaDePelea.Sola.POR_SU_CUENTA))
        assertEquals("con el grupo, con mis atributos de apoyo", VagaDePelea.porQue(VagasDeAtributos.APOYO, null))
        assertEquals("", VagaDePelea.porQue(null, null))
    }
}
