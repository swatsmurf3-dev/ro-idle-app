package roidle.nucleo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class AlbumEfectosTest {
    private fun album(bonus: String) = AlbumDeCartas().apply {
        recibir("""{"v":1,"tipo":"estado","total":414,"registradas":{"4001":1},"bonus":$bonus}""")
    }

    @Test fun losBonosEnPorcentajeEntranEnLosEfectos() {
        val e = album("""[{"tipo":"danoRaca:DemiHuman","valor":3,"cartas":3},{"tipo":"danoTamanho:Large","valor":2},
            {"tipo":"danoElemento:Water","valor":1},{"tipo":"recebidoRaca:Brute","valor":4},{"tipo":"atk","valor":5}]""").efectos()
        // El álbum dice «DemiHuman»; el motor del juego, «Demihuman».
        assertEquals(mapOf("Demihuman" to 3), e.raza)
        assertEquals(listOf(0, 0, 2), e.tam)
        assertEquals(1, e.elem[1])
        assertEquals(mapOf("Brute" to 4), e.rraza)
        // Los fijos ya vienen en los números del servidor.
        assertEquals(0, e.atk)
    }

    @Test fun elLuchadorSumaElAlbumYLoConservaAlProbarOtraPieza() {
        val yo = Luchador(10, Atributos(10, 10, 10, 10, 10, 10), 500, 20, 30, 0, "Sword", 1, 5, 5, 50, 30, 1.0, 600, false, "prueba")
        val a = album("""[{"tipo":"danoRaca:Brute","valor":2}]""")
        val con = yo.conAlbum(a)
        assertEquals(2, con.efectos.raza["Brute"])
        assertEquals(2, con.album.raza["Brute"])
        assertSame(yo, yo.conAlbum(null))
        assertSame(yo, yo.conAlbum(AlbumDeCartas()))
    }
}
