package roidle.app

import roidle.nucleo.DatosDelJuego
import roidle.nucleo.DecisorDeRoles
import roidle.nucleo.DelOtroTelefono
import roidle.nucleo.EntreTelefonos
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.PerfilDeCombate
import roidle.nucleo.QueLeToca

/**
 * El grupo de la cuenta del lugar 0 en dos teléfonos, visto por la caza de este (v1.385, [EntreTelefonos]; Angel: «El mapa del equipo igual con que 1
 * teléfono lo calculé estaría bien … talvez los turnos serían en las misiones, el pase, farmeo de equipo y cartas»). Lo pone el reloj cada segundo con lo
 * que sabe su sesión ([Caza]); sin un grupo en dos teléfonos está vacío y todo va como siempre.
 *
 * - [sigue]: el mapa lo elige el otro teléfono. Aquí no se elige ninguno ([Registro.grupoMiembro]); lo de cada cuenta que no mueve al grupo (compras,
 *   forja, almacén, plaza, cocina, equipo de la mochila) sigue igual.
 * - [soloLoSuyo]: este lleva el grupo a lo suyo (misiones, pase, equipo y cartas) y nada más: el mapa de siempre lo calcula el otro.
 * - Las cuentas del otro ([alla]) cuentan en los cálculos de este como las de aquí ([supuestas]): en el mapa, en los papeles, en los buffs y en los
 *   turnos de la bolsa común.
 */
object ConOtroTelefono {
    /** Qué le toca a este teléfono; null si el grupo no va en dos. */
    @Volatile var leToca: QueLeToca? = null
        private set
    /** Quién lleva el grupo en el otro teléfono; vacío si lo lleva este o si todavía lo busca. */
    @Volatile var lider = ""
        private set
    /** Los del grupo que van en el otro teléfono. */
    @Volatile var alla: List<MiembroDeGrupo> = emptyList()
        private set
    /** Cómo va, en palabras, para Cuentas y grupos y el diagnóstico. */
    @Volatile var nota: EntreTelefonos.Nota? = null
        private set
    /** Desde cuándo le toca lo de ahora. */
    @Volatile var desde = 0L
        private set

    val enDos: Boolean get() = leToca != null
    /** Aquí nadie elige el mapa: lo lleva el otro teléfono, o este todavía lo busca. */
    val sigue: Boolean get() = leToca == QueLeToca.SEGUIR || leToca == QueLeToca.ESPERAR
    val soloLoSuyo: Boolean get() = leToca == QueLeToca.LO_SUYO
    /** Quién lo lleva, para los textos: su nombre o, mientras se lo busca, «el otro teléfono». */
    val quien: String get() = lider.ifBlank { "el otro teléfono" }

    fun esDeAlla(nombre: String): Boolean = nombre.isNotBlank() && alla.any { it.nombre.trim().equals(nombre.trim(), ignoreCase = true) }

    /** Lo de este segundo, según la sesión de la cuenta del lugar 0. Devuelve si cambió lo que le toca a este teléfono. */
    fun ver(toca: QueLeToca?, quien: String, otros: List<MiembroDeGrupo>, comoVa: EntreTelefonos.Nota?, ahora: Long): Boolean {
        val cambio = toca != leToca
        if (cambio) desde = ahora
        lider = quien; nota = comoVa
        if (otros != alla) alla = otros
        leToca = toca
        return cambio
    }

    fun olvidar() { leToca = null; lider = ""; alla = emptyList(); nota = null; desde = 0L; hechas = null }

    // ── Las del otro teléfono en los cálculos ────────────────────────────────────────────────

    private class Hechas(val de: List<MiembroDeGrupo>, val datos: DatosDelJuego, val todas: List<DelOtroTelefono.Supuesta>)
    @Volatile private var hechas: Hechas? = null

    /** Cómo se supone que son las del otro teléfono que cuentan ahora ([DelOtroTelefono.suponer]). Vacío si el grupo no va en dos o si no están. */
    @Synchronized fun supuestas(d: DatosDelJuego = Registro.datos): List<DelOtroTelefono.Supuesta> {
        val ahora = alla
        if (ahora.isEmpty()) return emptyList()
        val antes = hechas?.takeIf { it.datos === d }
        if (antes?.de === ahora) return antes.todas
        val nuevas = ahora.filter { DelOtroTelefono.cuenta(it) }
            .mapNotNull { m -> antes?.todas?.firstOrNull { it.sigueSiendo(m) }?.con(m) ?: DelOtroTelefono.suponer(m, d) }
        hechas = Hechas(ahora, d, nuevas)
        return nuevas
    }

    /**
     * El papel de cada uno del grupo de la cuenta del lugar 0: el de siempre con las de aquí ([aqui]) o, con el grupo en dos teléfonos, contando a las del
     * otro y con un solo tanque en los dos ([DelOtroTelefono.asignar]).
     */
    fun papeles(aqui: List<PerfilDeCombate>, d: DatosDelJuego = Registro.datos): Map<String, DecisorDeRoles.Asignacion> {
        val otras = supuestas(d).filter { s -> aqui.none { it.nombre.trim().equals(s.nombre.trim(), ignoreCase = true) } }
        return if (otras.isEmpty()) DecisorDeRoles.asignar(aqui) else DelOtroTelefono.asignar(aqui, otras, Registro.grupo?.miembros.orEmpty(), d)
    }
}
