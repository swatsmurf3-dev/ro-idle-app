package roidle.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import roidle.caza.AlmacenesEnArchivos
import roidle.caza.LadoDeLaCaza
import roidle.nucleo.EnVivo
import roidle.nucleo.Evento

/**
 * «Ver en vivo» (v1.348) del lado de la caza: con la caza sin andar no hay conexión que mirar, y la pantalla tiene que saberlo para
 * decirlo y cerrarse. Lo que pasa mirando (el espejo, quien mira, el puente con la página) se prueba en el núcleo (`VerEnVivoV348Test`)
 * y, con la página real del juego, con `herramientas/en-vivo/probar.js`.
 */
class VerEnVivoV348Test {
    @get:Rule val tmp = TemporaryFolder()

    private class LadoDeMentira : LadoDeLaCaza {
        override fun enCurso(texto: String): Boolean = true
        override fun avisar(id: Int, titulo: String, texto: String) {}
        override fun despierto(si: Boolean) {}
        override fun termino() {}
        override fun alReloj(tranquilo: Boolean) {}
        override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? = null
    }

    /** Una pantalla que anota lo que le piden. */
    private class PantallaDeMentira : EnVivo.Pantalla {
        val pedido = ArrayList<String>()
        override fun entregar(canal: Int, datos: ByteArray) { pedido += "datos por el canal $canal" }
        override fun recargar(motivo: String) { pedido += "recargar: $motivo" }
        override fun preparar(arranque: String) { pedido += "preparar" }
        override fun estado(texto: String, enVivo: Boolean) { pedido += "estado: $texto" }
        override fun terminar(motivo: String) { pedido += "terminar: $motivo" }
    }

    @Test fun `sin la caza andando no hay nada que mirar - la pantalla recibe un no y no queda nada enganchado`() {
        val caza = Caza(AlmacenesEnArchivos(tmp.root), LadoDeMentira())
        assertFalse(caza.andando)
        val pantalla = PantallaDeMentira()
        // No se le ofrece a nadie: ni al del lugar 0 ni a un acompañante.
        assertFalse(Caza.loLlevaLaApp(-1))
        assertFalse(Caza.loLlevaLaApp(0))
        // La pantalla abierta igual (quedó de antes, o la caza se detuvo justo): recibe un no, para decirlo y cerrarse.
        assertFalse(Caza.mirar(-1, pantalla))
        assertFalse(Caza.mirar(2, pantalla))
        var llego = false
        assertFalse(Caza.deLaPagina(pantalla) { llego = true })
        assertFalse(llego)
        assertFalse(Caza.dejarDeMirar(pantalla))
        assertNull(Caza.estadoEnVivo())
        assertEquals(emptyList<String>(), pantalla.pedido)
        // Y detenerla (o cerrar el programa) con eso no hace nada raro.
        caza.alCerrar("Se cerró el programa.")
        assertEquals(emptyList<String>(), pantalla.pedido)
        assertFalse(Caza.hayCaza)
    }

    @Test fun `una pantalla sin nada que decir de su página no agrega nada al diagnóstico`() {
        assertEquals("", PantallaDeMentira().diagnostico())
    }
}
