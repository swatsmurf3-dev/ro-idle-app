package roidle.nucleo

import kotlin.math.abs
import kotlin.math.ln

/**
 * Las cuentas del otro teléfono en los cálculos de este (v1.385, [EntreTelefonos]; Angel: «Y que se ayuden entre ellos? Cómo si fueran las 4 cuentas en un
 * teléfono?»). De cada una el juego dice su clase, su nivel, su HP y dónde está ([MiembroDeGrupo]); sus atributos, su equipo y sus habilidades los sabe solo
 * su teléfono. Se supone que sigue la build de su clase que más se parece a su HP, armada a su nivel ([BuildsQueVanJuntas.armar]), y así cuenta al elegir el
 * mapa del grupo (lo que pega, lo que aguanta y lo que cura), al repartir los papeles y al dirigir los buffs (Kyrie a su tanque, Aumentar AGI a los que
 * pelean).
 *
 * El tanque tiene que ser el mismo en los dos teléfonos, y cada uno sabe de verdad solo lo de las suyas: sale de lo que el juego les dice a los dos ([tanque]).
 */
object DelOtroTelefono {
    /** Una cuenta del otro teléfono, como se la supone. [elegidaCon]: el HP con que se eligió su build. */
    class Supuesta(val miembro: MiembroDeGrupo, val armado: BuildsQueVanJuntas.Armado, private val elegidaCon: Int = miembro.hpMax) {
        val nombre: String get() = miembro.nombre
        /** [m] es la misma cuenta con el mismo nivel y casi el mismo HP (una pieza o un buff lo mueven): la build que se le supuso sigue valiendo. */
        fun sigueSiendo(m: MiembroDeGrupo): Boolean = m.nombre.equals(nombre, ignoreCase = true) && m.clase == miembro.clase && m.nivel == miembro.nivel &&
            (m.hpMax == elegidaCon || m.hpMax > 0 && elegidaCon > 0 && abs(m.hpMax - elegidaCon) * 10 <= elegidaCon)
        fun con(m: MiembroDeGrupo) = Supuesta(m, armado, elegidaCon)
        /** Su luchador con el HP que dice el juego, sin los buffs de los demás. */
        val yo: Luchador = if (miembro.hpMax > 0) armado.yo.copy(hpMax = miembro.hpMax) else armado.yo

        /** Para repartir los papeles. Sin los dúos del Bardo y la Bailarina: si no sabe el suyo, el Bardo de aquí lo tocaría para nadie. */
        val perfil: PerfilDeCombate = PerfilDeCombate(miembro.nombre, miembro.clase, miembro.nivel, yo.atributos, yo.hpMax, yo.armaTipo,
            armado.niveles - Actuaciones.DUOS.toSet(), buildId = armado.build.id)

        /** Para cazar con el grupo ([CazaEnGrupo]) con su papel. [pocion]: la que se supone que toma (la de aquí); la munición, la que la app le pondría en cada mapa. */
        fun paraCazar(rol: Rol?, pocion: Pocion?): CazaEnGrupo.Miembro =
            CazaEnGrupo.Miembro(nombre, yo, rol == Rol.TANQUE, rol != Rol.APOYO, armado.habilidades, armado.sp, pocion, armado.equipo, null)

        /** Para los buffs que se dan: los que tiene la build, a su nivel. */
        fun paraBuffs(luchador: Luchador, tanque: Boolean): Buffs.Persona =
            Buffs.Persona(nombre, luchador, armado.da.filterKeys { it !in Actuaciones.DUOS }, emptyMap(), tanque, armado.sp, perfil.habilidades)

        /** Para farmear el equipo: caza con todos y tiene su turno en la bolsa común, pero sus piezas las busca su teléfono. [enSuZona]: «Farmear por mi cuenta». */
        fun paraFarmear(m: CazaEnGrupo.Miembro, enSuZona: Boolean): PlanDeFarmeo.Integrante =
            PlanDeFarmeo.Integrante(nombre, yo, DirectorDeEquipo.claseDe(miembro.clase), null, armado.equipo, apoyo = !m.ataca || PlanDeFarmeo.esSacerdote(armado.clase),
                tanque = m.tanque, habilidades = armado.habilidades, spMax = armado.sp, pocion = m.pocion, farmarPorConta = enSuZona, buscaPiezas = false)
    }

    /** Lo que el HP de dos builds puede diferir y contar como igual: manda la que mejor va en grupo. */
    private const val PARECIDAS = 0.12

    /**
     * Cómo se supone que es [m] ([Supuesta]); null si el juego no dijo su clase o su nivel. De las builds de su clase, la que más se parece a su HP y, entre
     * parecidas, la de mejor tier en grupo ([TiersDeBuilds]). El Acólito y el Sacerdote, una de las que apoyan: en grupo es lo de siempre.
     */
    fun suponer(m: MiembroDeGrupo, d: DatosDelJuego): Supuesta? {
        val clase = SeguirBuild.CLASES[m.clase] ?: return null
        if (m.nivel <= 0 || m.nombre.isBlank()) return null
        val deSuClase = d.builds.filter { clase in it.camino && it.equipoCompleto.isNotEmpty() }
        val posibles = deSuClase.filter { DecisorDeRoles.soloApoyaEnGrupo(clase, it.id) }.ifEmpty { deSuClase }
        val elegida = posibles.map { BuildsQueVanJuntas.armar(it, m.nivel, d) }
            .minWithOrNull(compareBy<BuildsQueVanJuntas.Armado> { a ->
                if (m.hpMax <= 0) 0 else (abs(ln(a.yo.hpMax.coerceAtLeast(1).toDouble() / m.hpMax)) / PARECIDAS).toInt()
            }.thenByDescending { TiersDeBuilds.tabla?.get(it.build.id)?.grupo?.puntos ?: 0 }.thenBy { it.build.id }) ?: return null
        return Supuesta(m, elegida)
    }

    /** Las del otro teléfono que cuentan ahora ([alla], [EntreTelefonos.deAlla]): las conectadas que no están en su plaza ni en la Torre sin Fin. */
    fun suponer(alla: List<MiembroDeGrupo>, d: DatosDelJuego): List<Supuesta> = alla.filter { cuenta(it) }.mapNotNull { suponer(it, d) }

    /** Si [m] cuenta con el grupo ahora: conectada y no en un mapa donde solo está ella. */
    fun cuenta(m: MiembroDeGrupo): Boolean = m.online && !CoordinadorDeGrupo.esSoloSuyo(m.mapa)

    /**
     * El tanque del grupo de los dos teléfonos: el mismo en los dos, porque sale solo de lo que el juego les dice a los dos de cada uno de [todos] (su clase,
     * su nivel y su HP), también de las suyas. Si cada teléfono lo decidiera con los números de las suyas, podían salir dos, o ninguno. Null si no hay a quién
     * ponerlo.
     */
    fun tanque(todos: List<MiembroDeGrupo>, d: DatosDelJuego): String? {
        val perfiles = todos.filter { cuenta(it) }.sortedBy { it.nombre.lowercase() }.mapNotNull { suponer(it, d)?.perfil }.distinctBy { it.nombre }
        if (perfiles.size < 2) return null
        return DecisorDeRoles.asignar(perfiles).entries.firstOrNull { it.value.rol == Rol.TANQUE }?.key
    }

    /**
     * El papel de cada uno ([DecisorDeRoles.asignar]) con las de este teléfono ([aqui], con sus números de verdad) y las del otro ([alla]), y un solo tanque
     * en los dos ([tanque]): si es una de aquí, ella; si es una de allá, las de aquí pegan. A quien marcaste «solo apoyo», o pega de lejos, no se la pone
     * delante. Sin nadie del otro teléfono, lo de siempre.
     */
    fun asignar(aqui: List<PerfilDeCombate>, alla: List<Supuesta>, todos: List<MiembroDeGrupo>, d: DatosDelJuego): Map<String, DecisorDeRoles.Asignacion> {
        if (alla.isEmpty()) return DecisorDeRoles.asignar(aqui)
        val r = DecisorDeRoles.asignar((aqui + alla.map { it.perfil }).distinctBy { it.nombre })
        val quien = tanque(todos, d)?.let { t -> r.keys.firstOrNull { it.equals(t, ignoreCase = true) } } ?: return r
        val suyo = r.getValue(quien)
        if (suyo.rol != Rol.TANQUE && suyo.rol != Rol.CUERPO) return r
        return r.mapValues { (n, a) ->
            when {
                n == quien -> if (a.rol == Rol.TANQUE) a else DecisorDeRoles.Asignacion(Rol.TANQUE, "el que más aguanta entre los dos teléfonos: se queda adelante y protege", a.duo)
                a.rol == Rol.TANQUE -> DecisorDeRoles.Asignacion(Rol.CUERPO, "el tanque del grupo es $quien; este pega", a.duo)
                else -> a
            }
        }
    }
}
