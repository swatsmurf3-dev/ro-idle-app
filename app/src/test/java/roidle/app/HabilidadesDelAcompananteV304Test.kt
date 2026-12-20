package roidle.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import roidle.nucleo.CatalogoOficial
import roidle.nucleo.EstadoBot
import roidle.nucleo.Evento

/**
 * v1.304: las habilidades de las cuentas acompañantes van con el nombre del juego en español, como las de la principal. Antes el
 * acompañante guardaba las que mandaba su bot sin traducir, y el informe decía «Rajada de Flechas», «Armadilha Congelante» o
 * «Escudo Mágico» (y lo mismo en sus avisos, su daño medido y su pantalla).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HabilidadesDelAcompananteV304Test {
    @Test fun lasHabilidadesDelAcompananteVanConElNombreDelJuego() {
        val estado = EstadoBot.leer("""{"tipo":"resposta","ok":true,"skills":[
            {"skillId":46,"chave":"AC_DOUBLE","nome":"Rajada de Flechas","aprendido":10,"aceita":true},
            {"skillId":121,"chave":"HT_FREEZINGTRAP","nome":"Armadilha Congelante","aprendido":1,"aceita":true},
            {"skillId":12,"chave":"MG_SAFETYWALL","nome":"Escudo Mágico","aprendido":1,"aceita":false,"suporte":"buff"}]}""")!!
        // En el teléfono lo que manda el servidor llega fuera del hilo de la pantalla y espera a la traducción del juego
        // ([Registro.tr]); la prueba corre en ese hilo, donde no espera: se lee antes.
        assertNotNull(CatalogoOficial.compartido)
        val a = Acompanante(0)
        a.aplicar(Evento.Bot(estado))
        assertEquals(listOf("Disparo Doble", "Trampa Congelante", "Barrera de Protección"), a.skills.map { it.nombre })
        // Lo que se compara con el servidor sigue igual: el id, la clave y el nivel.
        assertEquals(listOf(46 to "AC_DOUBLE", 121 to "HT_FREEZINGTRAP", 12 to "MG_SAFETYWALL"), a.skills.map { it.id to it.clave })
        assertEquals(listOf(10, 1, 1), a.skills.map { it.nivel })
    }
}
