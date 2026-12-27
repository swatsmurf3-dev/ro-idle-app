package roidle.app

import roidle.nucleo.CuentaCompartida
import roidle.nucleo.DatosDelJuego
import roidle.nucleo.DecisionCompartida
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
 * - [sincronizados]: en el mismo wifi los dos pilotos van juntos ([Sincronia]; Angel: «Así ya no sería por turnos … que el piloto se sincronicen»): las del
 *   otro teléfono son las de verdad ([compartidas]), el que lleva el grupo caza también lo de ellas y el otro hace lo que él decidió ([decision]).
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
    /** «EXP en partes iguales» y «Bolsa común» del grupo, como las tiene el juego, cuando las pone el otro teléfono; null = las de este ([reglas]). */
    @Volatile var expRepartida: Boolean? = null
        private set
    @Volatile var botinComun: Boolean? = null
        private set

    val enDos: Boolean get() = leToca != null
    /** Aquí nadie elige el mapa: lo lleva el otro teléfono (o se le devuelve ahora), o este todavía lo busca. */
    val sigue: Boolean get() = leToca == QueLeToca.SEGUIR || leToca == QueLeToca.ESPERAR || leToca == QueLeToca.DEVOLVER
    val soloLoSuyo: Boolean get() = leToca == QueLeToca.LO_SUYO
    /** Quién lo lleva, para los textos: su nombre o, mientras se lo busca, «el otro teléfono». */
    val quien: String get() = lider.ifBlank { "el otro teléfono" }

    /** Por qué lo de estas cuentas (misiones, pase, equipo y cartas) no se decide en este teléfono, para los textos; null si se decide en él. */
    val espera: String? get() = when (leToca) {
        QueLeToca.SEGUIR, QueLeToca.DEVOLVER -> if (sincronizados) "Los dos teléfonos van juntos: $quien lleva el grupo también para lo de estas cuentas" +
            (decision?.texto?.takeIf { it.isNotBlank() }?.let { " · ahora: $it" } ?: "") + "."
            else "Ahora el grupo lo lleva $quien, en el otro teléfono: sigo cuando sea el turno de este."
        QueLeToca.ESPERAR -> "Busco el grupo del otro teléfono: sigo cuando sea el turno de este."
        else -> null
    }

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

    /** Las reglas del grupo las pone el teléfono que lo lleva siempre (o el que lo creó): en el otro valen las que dice el juego, no las elegidas ahí. */
    fun reglas(exp: Boolean?, botin: Boolean?) { expRepartida = exp; botinComun = botin }

    fun olvidar() {
        leToca = null; lider = ""; alla = emptyList(); nota = null; desde = 0L; hechas = null; reglas(null, null)
        sincronizados = false; compartidas = emptyList(); suDecision = null; enlace = Sincronia.Vista(Sincronia.Estado.APAGADA, 0L)
    }

    /** Para el diagnóstico: qué le toca a este teléfono y hace cuánto, cómo va y las reglas que puso el otro. */
    fun enPalabras(ahora: Long = System.currentTimeMillis()): String {
        val que = when (leToca) {
            QueLeToca.ESPERAR -> "este busca el grupo"
            QueLeToca.SEGUIR -> "lo lleva $quien (el otro)"
            QueLeToca.DEVOLVER -> "este se lo devuelve a $quien (el otro)"
            QueLeToca.LO_SUYO -> "lo lleva este, para lo suyo"
            QueLeToca.TODO -> "lo lleva este"
            null -> return "no"
        }
        fun regla(que: String, si: Boolean?) = si?.let { "$que ${if (it) "sí" else "no"}" }
        val reglas = listOfNotNull(regla("EXP en partes iguales", expRepartida), regla("Bolsa común", botinComun))
        return "$que desde hace ${(ahora - desde) / 60_000} min" + (nota?.let { " · ${it.texto}" } ?: "") +
            (if (reglas.isEmpty()) "" else " · reglas del otro: ${reglas.joinToString(", ")}") +
            (if (enlace.estado == Sincronia.Estado.APAGADA) "" else " · enlace: ${enlace.estado.name.lowercase().replace('_', ' ')} desde hace ${(ahora - enlace.desde) / 60_000} min") +
            (if (!sincronizados) "" else " · del otro teléfono sé de verdad cómo están: " + compartidas.joinToString(", ") { a ->
                "${a.quien()} (Nv ${a.nivel ?: "?"}${if (a.compartida?.numeros?.conElGrupo == true) "" else ", aparte"})" }.ifEmpty { "ninguna todavía" })
    }

    // ── Los dos pilotos juntos ([Sincronia]) ─────────────────────────────────────────────────

    /** Los dos teléfonos se hablan por el wifi y sus pilotos van juntos. */
    @Volatile var sincronizados = false
        private set
    /**
     * Las del otro teléfono como las cuenta él ([CuentaCompartida]), en su orden: con sus números, su mochila, su config y lo que busca cada una. No están en
     * [Acompanantes.lista]: entran en los cálculos del grupo y en lo que caza, y nada más.
     */
    @Volatile var compartidas: List<Acompanante> = emptyList()
        private set
    /** Cómo va el enlace por el wifi, para Cuentas y grupos y el diagnóstico. */
    @Volatile var enlace = Sincronia.Vista(Sincronia.Estado.APAGADA, 0L)
    @Volatile private var suDecision: DecisionCompartida? = null
    /** La que entra en el piloto de este con [ranura] ([CuentaCompartida.ranura]). */
    fun de(ranura: Int): Acompanante? = compartidas.firstOrNull { it.ranura == ranura }

    /** Lo que decidió el que lleva el grupo, para las cuentas de aquí; null si lo lleva este, o por turnos. */
    val decision: DecisionCompartida? get() = suDecision?.takeIf { sincronizados && sigue }

    /** El que lleva el grupo caza ahora [mision] de [quien], de este teléfono ([DecisionCompartida.mision]). */
    fun cazaAhora(quien: String, mision: String): Boolean = quien.isNotBlank() && mision.isNotBlank() &&
        decision?.let { it.mision == mision && it.misionDe.trim().equals(quien.trim(), ignoreCase = true) } == true

    /** El mapa donde está quien lleva el grupo en el otro teléfono; vacío si no se sabe. */
    val mapaDelLider: String get() = alla.firstOrNull { it.nombre.trim().equals(lider.trim(), ignoreCase = true) && it.online }?.mapa?.let { roidle.nucleo.Lugar.base(it) }.orEmpty()

    /** Lo de este segundo del enlace: si van [juntos], cómo están las [cuentas] del otro teléfono y qué decidió ([decidio]). [deAqui]: las que juegan en este. */
    fun contar(juntos: Boolean, cuentas: List<CuentaCompartida>, decidio: DecisionCompartida?, deAqui: Set<String>, d: DatosDelJuego = Registro.datos) {
        val antes = compartidas
        // La que juega aquí es de aquí, aunque el otro teléfono también la tenga guardada.
        val nuevas = if (!juntos) emptyList() else cuentas.filter { c -> deAqui.none { it.trim().equals(c.nombre.trim(), ignoreCase = true) } }.map { c ->
            val ya = antes.firstOrNull { it.ranura == c.ranura && it.nombre.equals(c.nombre, ignoreCase = true) }
            (ya ?: Acompanante(c.ranura)).also { if (it.compartida !== c) it.contada(c, d) }
        }
        if (nuevas.size != antes.size || nuevas.indices.any { nuevas[it] !== antes[it] }) compartidas = nuevas
        suDecision = decidio
        sincronizados = juntos
    }

    /** Las [compartidas] que cazan con el grupo: conectadas, y no en su plaza ni en su prueba de clase. [presentes]: además, vivas en el mapa y el canal de quien va delante aquí. */
    fun conElGrupo(presentes: Boolean = false): List<Acompanante> = compartidas.filter { a ->
        a.compartida?.numeros?.conElGrupo == true && a.paso == roidle.nucleo.Paso.CAZANDO &&
            alla.any { it.nombre.trim().equals(a.nombre.trim(), ignoreCase = true) && DelOtroTelefono.cuenta(it) } &&
            (!presentes || Registro.grupo?.apoyoDisponible(a.nombre) == true)
    }

    // ── Las del otro teléfono en los cálculos ────────────────────────────────────────────────

    private class Hechas(val de: List<MiembroDeGrupo>, val datos: DatosDelJuego, val todas: List<DelOtroTelefono.Supuesta>)
    @Volatile private var hechas: Hechas? = null

    /**
     * Cómo se supone que son las del otro teléfono que cuentan ahora ([DelOtroTelefono.suponer]). Vacío si el grupo no va en dos o si no están, y sin las que él
     * cuenta por el enlace ([compartidas]): de esas se sabe.
     */
    @Synchronized fun supuestas(d: DatosDelJuego = Registro.datos): List<DelOtroTelefono.Supuesta> {
        val ahora = alla
        if (ahora.isEmpty()) return emptyList()
        val antes = hechas?.takeIf { it.datos === d }
        val todas = if (antes?.de === ahora) antes.todas else ahora.filter { DelOtroTelefono.cuenta(it) }
            .mapNotNull { m -> antes?.todas?.firstOrNull { it.sigueSiendo(m) }?.con(m) ?: DelOtroTelefono.suponer(m, d) }
            .also { hechas = Hechas(ahora, d, it) }
        val sabidas = compartidas
        return if (sabidas.isEmpty()) todas else todas.filter { s -> sabidas.none { it.nombre.trim().equals(s.nombre.trim(), ignoreCase = true) } }
    }

    /** Hay cuentas del otro teléfono en los cálculos ([conElGrupo], [supuestas]). */
    val hay: Boolean get() = conElGrupo().isNotEmpty() || supuestas().isNotEmpty()
    /** Quiénes del otro teléfono cuentan, para saber si el grupo es otro que la última vez que se calculó algo. */
    val quienes: String get() = (conElGrupo().map { it.nombre } + supuestas().map { it.nombre }).sorted().joinToString("") { "|$it" }

    /**
     * El papel de cada uno del grupo de la cuenta del lugar 0: el de siempre con las de aquí y las que cuenta el otro teléfono ([aqui]) o, sin el enlace,
     * suponiendo a las del otro y con un solo tanque en los dos ([DelOtroTelefono.asignar]). Con los pilotos juntos los reparte el que lleva el grupo.
     */
    fun papeles(aqui: List<PerfilDeCombate>, d: DatosDelJuego = Registro.datos): Map<String, DecisorDeRoles.Asignacion> {
        decision?.papeles?.let { p ->
            val suyos = aqui.mapNotNull { a -> p.entries.firstOrNull { it.key.trim().equals(a.nombre.trim(), ignoreCase = true) }?.let { a.nombre to it.value } }.toMap()
            if (aqui.isNotEmpty() && suyos.size == aqui.distinctBy { it.nombre }.size)
                return suyos + p.filterKeys { k -> suyos.keys.none { it.trim().equals(k.trim(), ignoreCase = true) } }
        }
        val otras = supuestas(d).filter { s -> aqui.none { it.nombre.trim().equals(s.nombre.trim(), ignoreCase = true) } }
        return if (otras.isEmpty()) DecisorDeRoles.asignar(aqui) else DelOtroTelefono.asignar(aqui, otras, Registro.grupo?.miembros.orEmpty(), d)
    }
}
