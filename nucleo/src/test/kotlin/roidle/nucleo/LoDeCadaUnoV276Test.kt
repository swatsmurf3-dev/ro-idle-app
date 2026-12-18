package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * v1.276: lo de cada uno, para todos (Angel: «si activo algunas opciones solo las está aplicando a la principal… y ahora también es individual,
 * no solo en grupo»). El equipo de cada personaje espera solo por lo suyo ([EquipoDeCadaUno]); la principal en el grupo de otro líder la frena
 * solo a ella ([LoDeCadaUno.enGrupoDeOtroLider]); el «de a uno a la plaza» con el pase cuenta solo a los que cazan con el grupo
 * ([LoDeCadaUno.cuentaParaLaPlazaDelPase]); y lo que el piloto de un acompañante del grupo toma solo no sale cuando la principal deja lo suyo.
 */
class LoDeCadaUnoV276Test {
    private val libre = EquipoDeCadaUno.Estado(cazando = true)
    private val deViaje = EquipoDeCadaUno.Estado(cazando = true, ocupado = true)
    private val conConfigPendiente = EquipoDeCadaUno.Estado(cazando = true, configPendiente = true)
    private val sinBot = EquipoDeCadaUno.Estado(cazando = true, bot = false)

    private fun porQueNo(donde: EquipoDeCadaUno.Donde, yo: EquipoDeCadaUno.Estado = libre, principal: EquipoDeCadaUno.Estado? = libre,
                         enOtroGrupo: Boolean = false, grupoOcupado: Boolean = false, conElLider: Boolean = true, soloPonerse: Boolean = false) =
        EquipoDeCadaUno.porQueNo("Ana", donde, yo, principal, enOtroGrupo, grupoOcupado, conElLider, soloPonerse)

    @Test
    fun `quien caza aparte compra aunque la principal este de viaje, en otro grupo o no este en la app`() {
        assertNull(porQueNo(EquipoDeCadaUno.Donde.APARTE, principal = deViaje))
        assertNull(porQueNo(EquipoDeCadaUno.Donde.APARTE, principal = null))
        assertNull(porQueNo(EquipoDeCadaUno.Donde.APARTE, enOtroGrupo = true))
        // Ni lo frena el grupo ocupado (otro comprando) ni no estar en el mapa de la principal.
        assertNull(porQueNo(EquipoDeCadaUno.Donde.APARTE, grupoOcupado = true, conElLider = false))
        // Lo suyo sí: su viaje, su config pendiente, su bot.
        assertEquals("Ana: ocupado, con turno de plaza o conexión aún no estable", porQueNo(EquipoDeCadaUno.Donde.APARTE, yo = deViaje))
        assertEquals("Ana: su config aún no se confirma", porQueNo(EquipoDeCadaUno.Donde.APARTE, yo = conConfigPendiente))
        assertEquals("Ana: su bot está apagado", porQueNo(EquipoDeCadaUno.Donde.APARTE, yo = sinBot))
        assertNotNull(porQueNo(EquipoDeCadaUno.Donde.APARTE, yo = EquipoDeCadaUno.Estado(cazando = true, turnoDePraca = true)))
        assertNotNull(porQueNo(EquipoDeCadaUno.Donde.APARTE, yo = EquipoDeCadaUno.Estado(cazando = false)))
    }

    @Test
    fun `el del grupo sin la principal en la app sale solo y con ella espera a que este libre`() {
        // A mano o en el navegador: como quien caza aparte (antes nadie compraba nada mientras tanto).
        assertNull(porQueNo(EquipoDeCadaUno.Donde.CON_EL_GRUPO, principal = null, conElLider = false))
        assertEquals("Ana: su bot está apagado", porQueNo(EquipoDeCadaUno.Donde.CON_EL_GRUPO, yo = sinBot, principal = null))
        // Con ella cazando en la app: va y vuelve con el grupo, así que espera a que ella y el grupo estén libres y a estar con ella.
        assertNull(porQueNo(EquipoDeCadaUno.Donde.CON_EL_GRUPO))
        assertTrue(porQueNo(EquipoDeCadaUno.Donde.CON_EL_GRUPO, principal = deViaje)!!.contains("tu principal esté libre"))
        assertTrue(porQueNo(EquipoDeCadaUno.Donde.CON_EL_GRUPO, principal = conConfigPendiente)!!.contains("tu principal esté libre"))
        assertEquals("Ana: no está en tu mapa y canal con el bot encendido", porQueNo(EquipoDeCadaUno.Donde.CON_EL_GRUPO, conElLider = false))
        assertTrue(porQueNo(EquipoDeCadaUno.Donde.CON_EL_GRUPO, grupoOcupado = true)!!.contains("espera a que el grupo esté libre"))
    }

    @Test
    fun `la principal en el grupo de otro lider se frena ella sola`() {
        assertEquals("Ana: está en el grupo de otro líder", porQueNo(EquipoDeCadaUno.Donde.PRINCIPAL, enOtroGrupo = true))
        // Ni para ponerse algo de la mochila (el líder decide el mapa y lo que rinde ahí).
        assertEquals("Ana: está en el grupo de otro líder", porQueNo(EquipoDeCadaUno.Donde.PRINCIPAL, enOtroGrupo = true, soloPonerse = true))
        assertNull(porQueNo(EquipoDeCadaUno.Donde.CON_EL_GRUPO, enOtroGrupo = true))
        assertTrue(porQueNo(EquipoDeCadaUno.Donde.PRINCIPAL, grupoOcupado = true)!!.contains("espera a que el grupo esté libre"))
        assertEquals("Ana: su bot está apagado", porQueNo(EquipoDeCadaUno.Donde.PRINCIPAL, yo = sinBot))
        assertNull(porQueNo(EquipoDeCadaUno.Donde.PRINCIPAL))
    }

    @Test
    fun `ponerse algo de la mochila no espera al grupo ni a su bot, solo a estar libre`() {
        assertNull(porQueNo(EquipoDeCadaUno.Donde.CON_EL_GRUPO, yo = sinBot, principal = deViaje, grupoOcupado = true, conElLider = false, soloPonerse = true))
        assertNull(porQueNo(EquipoDeCadaUno.Donde.PRINCIPAL, yo = sinBot, grupoOcupado = true, soloPonerse = true))
        assertNotNull(porQueNo(EquipoDeCadaUno.Donde.CON_EL_GRUPO, yo = deViaje, soloPonerse = true))
    }

    @Test
    fun `en el grupo de otro lider solo con la principal conocida y otro nombre de lider`() {
        // La principal sin conectar en la app (a mano, el líder en el navegador): no se sabe, no lo está (antes frenaba almacén y forja de todos).
        assertFalse(LoDeCadaUno.enGrupoDeOtroLider(true, "Redingo", ""))
        // Ella misma como líder, con otras mayúsculas o espacios.
        assertFalse(LoDeCadaUno.enGrupoDeOtroLider(true, " redingo ", "Redingo"))
        assertFalse(LoDeCadaUno.enGrupoDeOtroLider(true, "", "Redingo"))
        assertFalse(LoDeCadaUno.enGrupoDeOtroLider(false, "Tamiris", "Redingo"))
        assertTrue(LoDeCadaUno.enGrupoDeOtroLider(true, "Tamiris", "Redingo"))
    }

    @Test
    fun `de a uno a la plaza con el pase solo cuentan los que cazan con el grupo`() {
        assertTrue(LoDeCadaUno.cuentaParaLaPlazaDelPase(independiente = false, atrasado = false, mapaCerrado = false, pruebaSolo = false))
        assertFalse(LoDeCadaUno.cuentaParaLaPlazaDelPase(independiente = true, atrasado = false, mapaCerrado = false, pruebaSolo = false))
        assertFalse(LoDeCadaUno.cuentaParaLaPlazaDelPase(independiente = false, atrasado = true, mapaCerrado = false, pruebaSolo = false))
        assertFalse(LoDeCadaUno.cuentaParaLaPlazaDelPase(independiente = false, atrasado = false, mapaCerrado = true, pruebaSolo = false))
        assertFalse(LoDeCadaUno.cuentaParaLaPlazaDelPase(independiente = false, atrasado = false, mapaCerrado = false, pruebaSolo = true))
    }

    @Test
    fun `lo que el acompanante del grupo tomo solo no sale cuando la principal deja lo suyo`() {
        // Él tomó su Historia solo (no es copia de la de ella): ella no la hace y no se le quita.
        val propia = MisionesDelGrupo.sincronizar(emptyList(), null, listOf(PilotoDeMisiones.HISTORIA), espejadas = emptySet()) { false }
        assertEquals(emptyList(), propia.quitar)
        // La copiada de ella, sí.
        val copiada = MisionesDelGrupo.sincronizar(emptyList(), null, listOf(PilotoDeMisiones.HISTORIA), espejadas = setOf(PilotoDeMisiones.HISTORIA)) { false }
        assertEquals(listOf(PilotoDeMisiones.HISTORIA), copiada.quitar)
        // Si ella la hace también, no entra dos veces.
        val ambas = MisionesDelGrupo.sincronizar(listOf(PilotoDeMisiones.HISTORIA), null, listOf(PilotoDeMisiones.HISTORIA), espejadas = emptySet()) { false }
        assertEquals(emptyList(), ambas.agregar)
    }
}
