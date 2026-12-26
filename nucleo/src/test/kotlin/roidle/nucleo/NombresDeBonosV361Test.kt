package roidle.nucleo

import org.junit.Test
import kotlin.test.assertEquals

/**
 * v1.361 (la revisión de errores, lo nuevo de `main`): desde la v1.354, los bonos de una pieza cuyo efecto depende del refino, la clase o los
 * atributos salen de sus efectos ([Conjuntos.bonos], también con [DatosDelJuego.Objeto.bonusDe] en los cambios de pieza), con las claves de
 * los efectos. Tres no tenían su nombre en español ([EquipoDeBuild.nombreDeBono]) y salían como la clave: «critDano% +15» (la Carta Mafioso),
 * «atk% +5» y «posConjuracao% -10». Van como en las runas, que los dicen como el juego en español ([Runas.texto]).
 */
class NombresDeBonosV361Test {
    @Test fun `todos los bonos que arma un efecto tienen su nombre en espanol`() {
        val todo = Efectos(atributos = Atributos(1, 1, 1, 1, 1, 1), atk = 1, matk = 1, atkPct = 1, matkPct = 1, hp = 1, hpPct = 1, sp = 1,
            spPct = 1, def = 1, mdef = 1, hit = 1, flee = 1, crit = 1.0, aspdPct = 1, aspd = 1, castPct = 1, delayPct = 1, spUsoPct = 1,
            critDanoPct = 1, distPct = 1, regenHpPct = 1, regenSpPct = 1, curaPct = 1, fleeP = 1)
        val claves = Conjuntos.bonos(todo).keys
        // 30 desde la v1.362, con la esquiva perfecta.
        assertEquals(30, claves.size)
        assertEquals(emptyList(), claves.filter { EquipoDeBuild.nombreDeBono(it) == it })
        assertEquals("ATQ %", EquipoDeBuild.nombreDeBono("atk%"))
        assertEquals("daño crítico %", EquipoDeBuild.nombreDeBono("critDano%"))
        assertEquals("retraso tras el lanzamiento %", EquipoDeBuild.nombreDeBono("posConjuracao%"))
    }

    @Test fun `la Carta Mafioso dice su dano critico en espanol`() {
        // Su guion: «bonus bCritAtkRate,15; if (BaseClass == Job_Thief) bonus bCritical,4;». Lo seguro, a cualquiera: el daño crítico.
        val d = DatosDelJuego.delRecurso()
        val texto = EquipoDeBuild.bonosTexto(d.objeto(4317))
        assertEquals("daño crítico % +15", texto)
    }
}
