package roidle.app

import org.json.JSONObject
import roidle.caza.BuildConfigLite
import roidle.caza.Plataforma
import roidle.nucleo.CodigoDelGrupo
import roidle.nucleo.Compartido
import roidle.nucleo.CuentaCompartida
import roidle.nucleo.DecisionCompartida
import roidle.nucleo.EnlaceDeTelefonos
import roidle.nucleo.RedLocal
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Los dos pilotos de un grupo en dos teléfonos, juntos por el wifi (v1.385; Angel: «poner un código en las dos app para que se sincronicen entre ellas … me
 * refiero a que el piloto se sincronicen»). Lleva el enlace ([EnlaceDeTelefonos]) y lo que se cuentan ([Compartido]): cada uno, cómo están sus cuentas y qué
 * quiere cazar cada una; el que lleva el grupo, además, qué decidió. Con eso hay un solo piloto para todas y no hay turnos.
 *
 * Es de la caza ([Caza]): todo corre en su hilo, un [tic] por segundo; lo que llega por el wifi espera a ese tic. Si el enlace se corta, sigue con lo último
 * que supo hasta [AGUANTA_MS]; después, por turnos ([roidle.nucleo.EntreTelefonos]) hasta que se encuentren otra vez.
 */
class Sincronia(
    private val red: () -> RedLocal? = { Plataforma.redLocal },
    private val puertos: List<Int>? = null,
    private val prisa: Int = 1,
    private val version: () -> String = { BuildConfigLite.version },
) {
    enum class Estado {
        /** El grupo no va en dos teléfonos, o donde corre la caza no hay wifi que mirar (el servidor). */
        APAGADA,
        SIN_WIFI,
        BUSCA,
        /** Lleva un rato buscando y no lo ve. */
        NO_APARECE,
        /** Los dos llevan el grupo, o los dos se unieron. */
        MISMO_PAPEL,
        /** Uno de los dos tiene una versión de la app que habla distinto. */
        OTRA_VERSION,
        /** Se encontraron y se están contando cómo están sus cuentas. */
        SE_PRESENTAN,
        JUNTOS,
        /** Iban juntos y se cortó hace poco: siguen con lo último que supieron. */
        SE_CORTO,
    }

    /** Lo que se muestra: el [estado], desde cuándo (hora del reloj) y la versión de la app del otro, si la dijo. */
    data class Vista(val estado: Estado, val desde: Long, val suVersion: String = "") {
        val juntos: Boolean get() = estado == Estado.JUNTOS || estado == Estado.SE_CORTO
        /** Hay algo que arreglar para que vayan juntos. */
        val problema: Boolean get() = estado == Estado.SIN_WIFI || estado == Estado.NO_APARECE || estado == Estado.MISMO_PAPEL || estado == Estado.OTRA_VERSION
        val texto: String get() = when (estado) {
            Estado.APAGADA -> ""
            Estado.SIN_WIFI -> "Este teléfono no está en un wifi: mientras tanto, los dos teléfonos se turnan."
            Estado.BUSCA -> "Busco el otro teléfono en el wifi."
            Estado.NO_APARECE -> "No encuentro el otro teléfono: pon los dos en el mismo wifi (no en el de invitados) y con RO Idle encendido. Mientras tanto se turnan."
            Estado.MISMO_PAPEL -> "Los dos teléfonos están puestos igual: en uno crea el grupo y en el otro únete con su código. Mientras tanto se turnan."
            Estado.OTRA_VERSION -> "Las dos apps no son de la misma versión" + (if (suVersion.isBlank()) "" else " (la del otro teléfono, v$suVersion)") +
                ": actualiza RO Idle en los dos. Mientras tanto se turnan."
            Estado.SE_PRESENTAN -> "Encontré el otro teléfono; se cuentan cómo están sus cuentas."
            Estado.JUNTOS -> "Sincronizados por el wifi: un solo piloto para las cuentas de los dos teléfonos."
            Estado.SE_CORTO -> "Se cortó el wifi entre los dos teléfonos; sigo con lo último que supe y lo busco otra vez."
        }
    }

    @Volatile var vista = Vista(Estado.APAGADA, 0L)
        private set
    /** Quién va delante en el otro teléfono, con los pilotos juntos; null si no lo están: van por turnos. */
    var quien: String? = null
        private set
    /** Lo que contó el otro teléfono; vale mientras [quien] no es null. */
    val alla: List<CuentaCompartida> get() = compartido.alla
    val suDecision: DecisionCompartida? get() = compartido.suDecision

    private var enlace: EnlaceDeTelefonos? = null
    private var con: Pair<CodigoDelGrupo.Leido, Boolean>? = null
    private var llegaron = ConcurrentLinkedQueue<JSONObject>()
    private val compartido = Compartido()
    private var buscaDesde = 0L
    private var juntosEn = 0L
    private var contadoEn = 0L

    /**
     * Lo de este segundo, con el [codigo] del grupo (null: no va en dos teléfonos) y si este lo [lleva]. [cuentas]: cómo están las de aquí (se le piden cada
     * [CONTAR_MS]); [decision]: lo que decidió este, si lo lleva. Devuelve si cambió quién va delante allá (o si van juntos).
     */
    fun tic(codigo: CodigoDelGrupo.Leido?, lleva: Boolean, ahora: Long, cuentas: () -> List<CuentaCompartida>, decision: () -> DecisionCompartida?): Boolean {
        val antes = quien
        val wifi = red()
        if (codigo == null || wifi == null) { olvidar(); return antes != null }
        // Otro código, u otro papel: es otro grupo.
        if (con != codigo to lleva) {
            olvidar()
            con = codigo to lleva; buscaDesde = ahora
            val cola = ConcurrentLinkedQueue<JSONObject>()
            llegaron = cola
            enlace = (if (puertos == null) EnlaceDeTelefonos(codigo, lleva, { compartido.saludo(version()) }, wifi, prisa = prisa) { cola += it }
                else EnlaceDeTelefonos(codigo, lleva, { compartido.saludo(version()) }, wifi, puertos, prisa = prisa) { cola += it }).empezar()
        }
        val e = enlace ?: return antes != null
        while (true) compartido.recibir(llegaron.poll() ?: break)
        val enlazado = e.estado == EnlaceDeTelefonos.Estado.ENLAZADO
        if (enlazado) buscaDesde = ahora
        if (enlazado && compartido.seEntienden) {
            if (!compartido.contado || ahora - contadoEn >= CONTAR_MS) { contadoEn = ahora; mandar(e, compartido.cambios(cuentas())) }
            decision()?.let { d -> compartido.cambio(d)?.let { mandar(e, listOf(it)) } }
        }
        // Van juntos cuando cada uno sabe de las cuentas del otro.
        val delante = compartido.alla.firstOrNull { it.numeros.lugar == 0 }?.nombre
        val seSaben = enlazado && compartido.seEntienden && delante != null && compartido.contado
        if (seSaben) juntosEn = ahora
        quien = if (seSaben || antes != null && ahora - juntosEn < AGUANTA_MS && !(enlazado && compartido.suContrato != null && !compartido.seEntienden)) delante ?: antes else null
        val estado = when {
            enlazado && compartido.suContrato != null && !compartido.seEntienden -> Estado.OTRA_VERSION
            seSaben -> Estado.JUNTOS
            quien != null -> Estado.SE_CORTO
            enlazado -> Estado.SE_PRESENTAN
            e.estado == EnlaceDeTelefonos.Estado.SIN_RED -> Estado.SIN_WIFI
            e.mismoPapel -> Estado.MISMO_PAPEL
            ahora - buscaDesde >= NO_APARECE_MS -> Estado.NO_APARECE
            else -> Estado.BUSCA
        }
        if (estado != vista.estado || compartido.suVersion != vista.suVersion) vista = Vista(estado, if (estado != vista.estado) ahora else vista.desde, compartido.suVersion)
        return quien != antes
    }

    /** Lo que no salió se le cuenta entero la próxima vez. */
    private fun mandar(e: EnlaceDeTelefonos, l: List<JSONObject>) { for (o in l) if (!e.mandar(o)) { compartido.repetir(); return } }

    /** Deja el enlace y lo que contó el otro teléfono. */
    fun olvidar() {
        enlace?.close(); enlace = null; con = null; llegaron = ConcurrentLinkedQueue(); compartido.olvidar()
        quien = null; buscaDesde = 0L; juntosEn = 0L; contadoEn = 0L
        if (vista.estado != Estado.APAGADA) vista = Vista(Estado.APAGADA, 0L)
    }

    companion object {
        /** Cada cuánto se miran las cuentas de aquí, para contarle al otro lo que cambió. */
        const val CONTAR_MS = 3_000L
        /** Cuánto se sigue con lo último que se supo del otro teléfono si se corta el enlace. */
        const val AGUANTA_MS = 150_000L
        /** Buscando esto sin verlo, se avisa. */
        const val NO_APARECE_MS = 90_000L
    }
}
