package roidle.nucleo

/**
 * Cómo caza el grupo (v1.375; Angel, 26-dic: «un interruptor para todo que pueda elegir entre grupo o farmear por su cuenta»): en grupo, todos con quien
 * lo lleva, o «Farmear por mi cuenta», cada uno en su zona del mapa del grupo, siempre (v1.378; [PilotoDelPase.repartir]).
 *
 * No da lo mismo, y no siempre gana la misma: separados matan más monstruos por hora (caen más objetos), pero pierden el bono de EXP por cada uno
 * que ayuda en la baja ([CazaEnGrupo.BONO_POR_ATACANTE]) y cada uno aguanta solo lo suyo. Con un grupo de Angel de nivel 90 (dos pueden separarse), el
 * motor calcula así menos EXP y más monstruos; con otro de nivel 33 a 38 (se separan los tres que siguen al líder), más de las dos cosas. Lo elige
 * quien juega; la app le pone las dos cuentas delante.
 */
object ComoCazaElGrupo {
    /** Los nombres de las dos formas, como en el juego («Farmear por mi cuenta», del Bot), en el orden del selector. */
    val NOMBRES = listOf("En grupo", "Farmear por mi cuenta")

    /**
     * Lo que rinde una forma en el mapa que elegiría el autopiloto: el [mapa], la EXP y los monstruos por hora de todo el grupo y quiénes cazan su
     * zona ([enSuZona]; vacío, juntos).
     */
    data class Forma(val mapa: String, val expHora: Double, val abatesHora: Double, val enSuZona: Set<String> = emptySet())

    /** Las dos formas, cada una en su mejor mapa; [separados] null: nadie puede separarse de quien lleva el grupo ([PilotoDelPase.papeles]). */
    data class Comparacion(val juntos: Forma, val separados: Forma?)

    /** Las dos cuentas en una frase, para elegir ([mapa]: el nombre de un mapa como lo ve el jugador). */
    fun texto(c: Comparacion, mapa: (String) -> String): String {
        fun f(x: Forma) = "≈ ${PlanDeFarmeo.compacto(x.expHora)} de EXP y ${PlanDeFarmeo.miles(x.abatesHora)} monstruos por hora entre todos (${mapa(x.mapa)})"
        return "En grupo: ${f(c.juntos)}. Por su cuenta: " + (c.separados?.let { f(it) + "." }
            ?: "nadie puede separarse de quien lleva el grupo; irían juntos igual.")
    }
}
