package roidle.app

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import roidle.nucleo.EnMochila

/**
 * v1.304: la app no pone en la config del bot las habilidades que gastan un objeto que el personaje no lleva. GrinSluner tenía la Trampa
 * Congelante en su lista de ataques sin ninguna Trampa: el servidor no la deja salir. Aquí, lo que le falta a cada habilidad
 * ([Registro.sinObjetoPara]); el núcleo la saca del ataque y del apoyo ([roidle.nucleo.PerfilDeCombate.sinObjeto]).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HabilidadesSinObjetoV304Test {
    private fun pila(id: Int, cantidad: Int = 1) = EnMochila(id, id, 0, cantidad, 0L, 0)

    @Test fun lasQueGastanUnObjetoQueNoLlevaSeSaben() {
        // Disparo Doble (flechas, que son munición: no cuentan aquí), Trampa Congelante, Barrera de Protección y Pilar de Fuego Nv 5.
        val habilidades = mapOf(46 to 10, 121 to 1, 12 to 1, 80 to 5)
        // Lleva flechas y pociones: ni Trampa ni Gema Azul.
        assertEquals(mapOf(121 to "Trampa", 12 to "Gema Azul"), Registro.sinObjetoPara(habilidades, listOf(pila(1750, 5000), pila(501, 30))))
        // El Pilar de Fuego gasta Gema Azul solo desde el nivel 6.
        assertEquals(mapOf(80 to "Gema Azul"), Registro.sinObjetoPara(mapOf(80 to 6), listOf(pila(501))))
        // Con lo que gastan en la mochila, ninguna.
        assertEquals(emptyMap<Int, String>(), Registro.sinObjetoPara(habilidades, listOf(pila(1065, 40), pila(717, 3))))
        // Con la mochila sin llegar todavía no se sabe: ninguna.
        assertEquals(emptyMap<Int, String>(), Registro.sinObjetoPara(habilidades, emptyList()))
    }

    /** Arrojar Shuriken pide un shuriken cualquiera. */
    @Test fun arrojarShurikenPideUnShurikenCualquiera() {
        assertEquals(emptyMap<Int, String>(), Registro.sinObjetoPara(mapOf(523 to 5), listOf(pila(13252, 100))))
        assertEquals(mapOf(523 to "Shuriken"), Registro.sinObjetoPara(mapOf(523 to 5), listOf(pila(501))))
    }
}
