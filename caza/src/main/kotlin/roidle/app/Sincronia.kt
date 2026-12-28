package roidle.app

import org.json.JSONObject
import roidle.caza.BuildConfigLite
import roidle.caza.MandoDeLaApp
import roidle.caza.Plataforma
import roidle.nucleo.CodigoDelGrupo
import roidle.nucleo.Compartido
import roidle.nucleo.CuentaCompartida
import roidle.nucleo.DecisionCompartida
import roidle.nucleo.EnlaceDeTelefonos
import roidle.nucleo.Hallazgos
import roidle.nucleo.MandoDelGrupo
import roidle.nucleo.RedLocal
import roidle.nucleo.RedPrivada
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Los dos pilotos de un grupo en dos teléfonos, juntos por el wifi (v1.385; Angel: «poner un código en las dos app para que se sincronicen entre ellas … me
 * refiero a que el piloto se sincronicen»). Lleva el enlace ([EnlaceDeTelefonos]) y lo que se cuentan ([Compartido]): cada uno, cómo están sus cuentas y qué
 * quiere cazar cada una; el que lleva el grupo, además, qué decidió. Con eso hay un solo piloto para todas y no hay turnos.
 *
 * Es de la caza ([Caza]): todo corre en su hilo, un [tic] por segundo; lo que llega por el wifi espera a ese tic. Si el enlace se corta, sigue con lo último
 * que supo hasta [AGUANTA_MS]; después, por turnos ([roidle.nucleo.EntreTelefonos]) hasta que se encuentren otra vez.
 *
 * Por el mismo enlace, desde el que lleva el grupo se manejan las cuentas de los dos (v1.386, [MandoDelGrupo]): eso no espera al tic, porque es alguien tocando la
 * pantalla. Las fichas y los toques son de la app ([MandoDeLaApp]). Mientras se miran, van también los hallazgos de los del otro (v1.387).
 *
 * Con [privada] (v1.394, [RedPrivada]), se encuentran también fuera del mismo wifi. Ya enlazados, cada uno le dice al otro su dirección ahí: con una vez en el
 * mismo wifi, después se encuentran desde cualquier lado.
 */
class Sincronia(
    private val red: () -> RedLocal? = { Plataforma.redLocal },
    private val puertos: List<Int>? = null,
    private val prisa: Int = 1,
    private val app: () -> MandoDeLaApp? = { Plataforma.mando },
    private val aLaVista: () -> Boolean = { MandoEntreTelefonos.aLaVista },
    /** Lo que recogen los de aquí que vale la pena, y lo que se hace con lo del otro teléfono cuando llega. */
    private val hallazgos: () -> Hallazgos = { Registro.hallazgos },
    private val deAlla: (List<Hallazgos.Hallazgo>) -> Unit = { Registro.hallazgosDeAlla = it; Registro.avisarPantalla() },
    private val privada: () -> RedPrivada? = { Plataforma.redPrivada },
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

    /**
     * Lo que se muestra: el [estado], desde cuándo (hora del reloj) y la versión de la app del otro, si la dijo. [porPrivada] (v1.394): van por la red privada y
     * no por el wifi. [sinDireccion]: este está en una, pero no sabe la dirección del otro teléfono.
     */
    data class Vista(val estado: Estado, val desde: Long, val suVersion: String = "", val porPrivada: Boolean = false, val sinDireccion: Boolean = false) {
        val juntos: Boolean get() = estado == Estado.JUNTOS || estado == Estado.SE_CORTO
        /** Hay algo que arreglar para que vayan juntos. */
        val problema: Boolean get() = estado == Estado.SIN_WIFI || estado == Estado.NO_APARECE || estado == Estado.MISMO_PAPEL || estado == Estado.OTRA_VERSION
        val texto: String get() = when (estado) {
            Estado.APAGADA -> ""
            Estado.SIN_WIFI -> "Este teléfono no está en un wifi ni en una red privada como Tailscale: mientras tanto, los dos teléfonos se turnan."
            Estado.BUSCA -> "Busco el otro teléfono."
            Estado.NO_APARECE -> if (sinDireccion) "No encuentro el otro teléfono en el mismo wifi, y no sé su dirección en la red privada: ponla en «Editar» el grupo. Mientras tanto se turnan."
                else "No encuentro el otro teléfono: pon los dos en el mismo wifi (no en el de invitados) o en la misma red privada, como Tailscale, y con RO Idle encendido. " +
                    "Mientras tanto se turnan."
            Estado.MISMO_PAPEL -> "Los dos teléfonos están puestos igual: en uno crea el grupo y en el otro únete con su código. Mientras tanto se turnan."
            Estado.OTRA_VERSION -> "Las dos apps no son de la misma versión" + (if (suVersion.isBlank()) "" else " (la del otro teléfono, v$suVersion)") +
                ": actualiza RO Idle en los dos. Mientras tanto se turnan."
            Estado.SE_PRESENTAN -> "Encontré el otro teléfono; se cuentan cómo están sus cuentas."
            Estado.JUNTOS -> "Sincronizados por ${if (porPrivada) "la red privada" else "el wifi"}: un solo piloto para las cuentas de los dos teléfonos."
            Estado.SE_CORTO -> "Se cortó la conexión entre los dos teléfonos; sigo con lo último que supe y lo busco otra vez."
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

    @Volatile private var enlace: EnlaceDeTelefonos? = null
    @Volatile private var mando: MandoDelGrupo? = null
    private var con: Pair<CodigoDelGrupo.Leido, Boolean>? = null
    private var llegaron = ConcurrentLinkedQueue<JSONObject>()
    private val compartido = Compartido()
    private var buscaDesde = 0L
    private var juntosEn = 0L
    private var contadoEn = 0L
    private var fichasEn = 0L
    private var loMiraban = false
    /** La dirección de este en la red privada que ya se le dijo al otro, en esta conexión. */
    private var miaDicha: String? = null
    /** La hora del último [tic]: con ella se cuenta lo que espera respuesta. */
    @Volatile private var ultimoTic = 0L

    /** Qué tiene este del otro teléfono, si lleva el grupo. */
    var tieneDeAlla = MandoEntreTelefonos.Alla.NADA
        private set
    /** Las opciones generales del que lleva el grupo, si este lo sigue y van juntos (o se cortó hace poco); null: valen las de aquí. */
    var ajustesDelOtro: JSONObject? = null
        private set

    /**
     * Lo de este segundo, con el [codigo] del grupo (null: no va en dos teléfonos) y si este lo [lleva]. [cuentas]: cómo están las de aquí (se le piden cada
     * [CONTAR_MS]); [ajustes]: las opciones generales de este ([AjustesDelGrupo]) y [decision], lo que decidió, si lo lleva. Devuelve si cambió quién va delante allá
     * (o si van juntos).
     */
    fun tic(codigo: CodigoDelGrupo.Leido?, lleva: Boolean, ahora: Long, cuentas: () -> List<CuentaCompartida>, ajustes: () -> JSONObject? = { null },
            decision: () -> DecisionCompartida?): Boolean {
        ultimoTic = ahora
        val antes = quien
        val wifi = red()
        if (codigo == null || wifi == null) { olvidar(); return antes != null }
        // Otro código, u otro papel: es otro grupo.
        if (con != codigo to lleva) {
            olvidar()
            con = codigo to lleva; buscaDesde = ahora
            val cola = ConcurrentLinkedQueue<JSONObject>()
            val m = MandoDelGrupo(lleva)
            llegaron = cola; mando = m
            val saludo = { compartido.saludo(version()).put("m", MandoDelGrupo.ENTIENDE) }
            enlace = EnlaceDeTelefonos(codigo, lleva, saludo, wifi, puertos ?: EnlaceDeTelefonos.PUERTOS, prisa = prisa, privada = privada()) { if (!alLlegar(m, it)) cola += it }.empezar()
        }
        val e = enlace ?: return antes != null
        while (true) compartido.recibir(llegaron.poll() ?: break)
        val enlazado = e.estado == EnlaceDeTelefonos.Estado.ENLAZADO
        if (enlazado) buscaDesde = ahora else miaDicha = null
        if (enlazado && compartido.seEntienden) {
            if (!compartido.contado || ahora - contadoEn >= CONTAR_MS) { contadoEn = ahora; mandar(e, compartido.cambios(cuentas())); decirMiDireccion(e) }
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
        val porPrivada = when (estado) { Estado.JUNTOS -> e.porPrivada; Estado.SE_CORTO -> vista.porPrivada; else -> false }
        val sinDireccion = estado == Estado.NO_APARECE && privada()?.let { it.hay && it.difusion().isEmpty() } == true
        val nueva = Vista(estado, if (estado != vista.estado) ahora else vista.desde, compartido.suVersion, porPrivada, sinDireccion)
        if (nueva != vista) vista = nueva
        mando?.let { manejar(it, enlazado, ahora, ajustes) }
        return quien != antes
    }

    /** Lo que no salió se le cuenta entero la próxima vez. */
    private fun mandar(e: EnlaceDeTelefonos, l: List<JSONObject>) { for (o in l) if (!e.mandar(o)) { compartido.repetir(); return } }

    /** La dirección de este en la red privada, si el otro no la sabe todavía (v1.394). Una app de antes la deja pasar. */
    private fun decirMiDireccion(e: EnlaceDeTelefonos) {
        val mia = privada()?.mia ?: return
        if (mia != miaDicha && e.mandar(JSONObject().put("t", DIRECCION).put("d", mia))) miaDicha = mia
    }

    // ── Manejar los dos desde el que lleva el grupo ([MandoDelGrupo]) ──

    /**
     * Lo de cada segundo: el que lleva el grupo dice sus opciones y si la app está a la vista; el otro, mientras lo esté, cuenta cómo están los suyos. Cortado hace
     * poco, siguen como estaban.
     */
    private fun manejar(m: MandoDelGrupo, enlazado: Boolean, ahora: Long, ajustes: () -> JSONObject?) {
        if (enlazado && m.lleva) mandar(m, listOfNotNull(if (m.seEntienden) ajustes()?.let { m.ajustes(it) } else null, m.mira(aLaVista(), ahora)))
        val miran = enlazado && !m.lleva && m.loMiran(ahora)
        if (miran) m.contar(hallazgos())?.let { mandar(m, listOf(it)) }
        if (miran && ahora - fichasEn !in 0 until FICHAS_MS) { fichasEn = ahora; contarFichas(m) }
        if (loMiraban && !miran) { fichasEn = 0L; app()?.yaNoMiran() }
        loMiraban = miran
        for (falta in m.sinRespuesta(ahora, cortado = !enlazado))
            falta(MandoDelGrupo.Respuesta(false, if (enlazado) "El otro teléfono no contestó: prueba otra vez." else "Se cortó la conexión con el otro teléfono: no sé si lo hizo."))
        val siguen = enlazado || quien != null
        tieneDeAlla = when {
            !m.lleva || !siguen -> MandoEntreTelefonos.Alla.NADA
            !m.seEntienden -> if (compartido.suContrato == null) MandoEntreTelefonos.Alla.NADA else MandoEntreTelefonos.Alla.APP_DE_ANTES
            enlazado -> MandoEntreTelefonos.Alla.LISTO
            else -> MandoEntreTelefonos.Alla.CORTADO
        }
        ajustesDelOtro = if (siguen && m.seEntienden) m.ajustes else null
    }

    private fun mandar(m: MandoDelGrupo, l: List<JSONObject>) { for (o in l) if (mando !== m || enlace?.mandar(o) != true) { m.repetir(); return } }

    /** Las fichas de los de aquí que cambiaron, al otro teléfono; [despues] va detrás de ellas. */
    private fun contarFichas(m: MandoDelGrupo, despues: List<JSONObject> = emptyList()) {
        val a = app() ?: return mandar(m, despues)
        a.fichas { l -> mandar(m, m.cambios(l) + despues) }
    }

    /** Algo llegó del otro teléfono (en su hilo). Si es de manejar un teléfono desde el otro, se hace ya; si no (false), espera al [tic]. */
    private fun alLlegar(m: MandoDelGrupo, o: JSONObject): Boolean {
        if (o.optString("t") == DIRECCION) { privada()?.aprender(o.optString("d")); return true }
        when (val l = m.recibir(o) ?: return false) {
            is MandoDelGrupo.Llego.Cambio -> if (m.lleva) app()?.llegaron(m.fichas)
            // Con la respuesta va cómo quedó su ficha: quien lo tocó ve el cambio y el aviso a la vez.
            is MandoDelGrupo.Llego.Pide -> (app() ?: return true).hacer(l.pedido) { r -> contarFichas(m, listOf(MandoDelGrupo.respuesta(l.pedido, r))) }
            is MandoDelGrupo.Llego.Contesta -> l.a(l.respuesta)
            is MandoDelGrupo.Llego.Recogieron -> if (mando === m) deAlla(m.hallazgos)
            is MandoDelGrupo.Llego.Nada -> Unit
        }
        return true
    }

    /**
     * Desde la pantalla del que lleva el grupo (en cualquier hilo): algo que se toca en la ficha de [quien], del otro teléfono. False si ahora no se le puede pedir;
     * si no, [alContestar] se llama con lo que diga (o con que no contestó).
     */
    fun pedir(quien: String, que: String, datos: JSONObject, alContestar: (MandoDelGrupo.Respuesta) -> Unit): Boolean {
        val m = mando ?: return false
        val e = enlace ?: return false
        if (!m.lleva || !m.seEntienden || e.estado != EnlaceDeTelefonos.Estado.ENLAZADO) return false
        val o = m.pedir(quien, que, datos, ultimoTic, alContestar)
        return e.mandar(o).also { if (!it) m.noSalio(o) }
    }

    /** Deja el enlace y lo que contó el otro teléfono. */
    fun olvidar() {
        mando?.let { m ->
            mando = null
            m.sinRespuesta(0L, cortado = true).forEach { it(MandoDelGrupo.Respuesta(false, "El otro teléfono ya no está con este.")) }
            if (m.lleva) { app()?.llegaron(emptyList()); deAlla(emptyList()) } else if (loMiraban) app()?.yaNoMiran()
        }
        tieneDeAlla = MandoEntreTelefonos.Alla.NADA; ajustesDelOtro = null; loMiraban = false; fichasEn = 0L; miaDicha = null
        enlace?.close(); enlace = null; con = null; llegaron = ConcurrentLinkedQueue(); compartido.olvidar()
        quien = null; buscaDesde = 0L; juntosEn = 0L; contadoEn = 0L
        if (vista.estado != Estado.APAGADA) vista = Vista(Estado.APAGADA, 0L)
    }

    companion object {
        /** Cada cuánto se miran las cuentas de aquí, para contarle al otro lo que cambió. */
        const val CONTAR_MS = 3_000L
        /** Cada cuánto se cuentan las fichas de los de aquí mientras las miran en el otro teléfono. */
        const val FICHAS_MS = 2_000L
        /** Cuánto se sigue con lo último que se supo del otro teléfono si se corta el enlace. */
        const val AGUANTA_MS = 150_000L
        /** Buscando esto sin verlo, se avisa. */
        const val NO_APARECE_MS = 90_000L
        private const val DIRECCION = "direccion"
    }
}
