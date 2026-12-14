package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/**
 * v1.240: los nombres como los ve quien juega en español, de la traducción del propio juego (`i18n/es/catalogo.json.gz` de la copia
 * del cliente, con el mismo algoritmo del cliente: herramientas/catalogo_oficial.py, que usa herramientas/wiki-oficial.py). Antes los
 * ponía el traductor palabra por palabra de la app: «Lunático», «Velo de Morpheu», «Maestro Espada y Lanca», «Brandir Lança».
 */
class NombresOficialesV240Test {
    private val d = DatosDelJuego.delRecurso()

    @Test fun `objetos, monstruos, mapas, habilidades y tiendas con el nombre del juego`() {
        // El nombre en portugués queda el de la wiki: el mismo que manda el servidor.
        assertEquals("Manto de Morfeo", d.objeto(2518)?.nombre); assertEquals("Véu de Morpheu", d.objeto(2518)?.nombrePt)
        assertEquals("Clip", d.objeto(2607)?.nombre)  // el Broche; la app le suma las ranuras al mostrarlo («Clip [1]»)
        assertEquals("Cota de malla", d.objeto(2315)?.nombre)
        // Los monstruos, en el juego en español, siguen con el nombre en inglés.
        assertEquals("Lunatic", d.monstruos.getValue(1063).nombre); assertEquals("Lunático", d.monstruos.getValue(1063).nombrePt)
        assertEquals("Campo de Geffen (12)", d.mapas.getValue("gef_fild12").nombre)
        assertEquals("Blandir Lanza", d.habilidadesWiki.getValue(Maestrias.BRANDIR_LANZA).nombre)
        // La tienda se reconoce por su NPC (en portugués); el nombre es solo para mostrar.
        assertEquals("Espadas y Lanzas (plaza de Prontera)", d.tiendas.single { it.npc == "Mestre Espada e Lança" }.nombre)
    }

    @Test fun `lo que nombra el servidor en portugues sale con el nombre oficial`() {
        val t = TraducirServidor(d)
        assertEquals("Lunatic", t.monstruo(null, "Lunático"))
        assertEquals("Savage Babe", t.monstruo(null, "Bebê Selvagem"))
        assertEquals("Campo de Geffen (12)", t.mapa("gef_fild12", "Arredores de Geffen (12)"))
        assertEquals("2x Manto de Morfeo", t.recompensa("2x Véu de Morpheu"))
    }

    @Test fun `las habilidades de las builds con el nombre del juego`() {
        val lanza = d.builds.first { it.id == "cavaleiro-lanca" }
        assertEquals("Maestría de Lanza", lanza.habilidades.first { it.id == Maestrias.MAESTRIA_LANZA }.nombre)
        assertEquals("Habilidad Básica", lanza.habilidades.first { it.id == 1 }.nombre)
        // Las que se escriben igual en los dos idiomas también están en la tabla (v1.242: todas las del juego, con el nombre portugués si el catálogo no la traduce).
        assertEquals("Curar", d.builds.first { it.id == "sacerdote-suporte" }.habilidades.first { it.id == 28 }.nombre)
        // También las de las builds escritas en la app (las del Pistolero decían «Ráfaga Certera»).
        assertEquals("Secuencia Frenética", d.builds.first { it.id == "justiceiro-pistola" }.habilidades.first { it.id == 515 }.nombre)
        // Y las de lo que sigue después del renacimiento (v1.239): decían «Pericia con Lanza» y «Ráfaga de Flechas».
        assertEquals("Maestría de Lanza", lanza.trascendida!!.habilidades.first { it.id == Maestrias.MAESTRIA_LANZA }.nombre)
        assertEquals("Disparo Doble", d.builds.first { it.id == "cacador-dex" }.trascendida!!.habilidades.first { it.id == 46 }.nombre)
        assertSame(lanza.trascendida, lanza.paraClase(4008))
        // Sin la tabla, la build queda la misma.
        assertSame(lanza, lanza.conNombresOficiales(emptyMap()))
        assertEquals("otro", lanza.conNombresOficiales(mapOf(Maestrias.MAESTRIA_LANZA to "otro")).habilidades.first { it.id == Maestrias.MAESTRIA_LANZA }.nombre)
    }
}
