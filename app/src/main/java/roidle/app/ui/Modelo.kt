package roidle.app.ui

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import roidle.nucleo.TusGrupos.OtroTelefono

/*
 * Lo que la interfaz muestra, ya armado (v1.201). Las pantallas solo leen esto y avisan con [ControlUi]: no tocan Registro,
 * Acompanantes ni el servicio. La app lo arma con lo que hay en vivo ([roidle.app.ControladorUi]) y las capturas de verificación,
 * con los datos de ejemplo del diseño.
 */

/** Cómo está un personaje: el color de su punto y de su píldora. */
enum class EstadoPj { CAZANDO, DETENIDO, APOYANDO, PAUSA }

/** Lo que hace el botón del aviso de un personaje. */
enum class AccionAviso { COMPRAR_MUNICION, IR_A_LA_TIENDA, ENCENDER_BOT, ELEGIR_BUILD, VOLVER_AL_AUTOMATICO, VER_REGISTRO }

@Serializable @Immutable data class AvisoPj(val texto: String, val boton: String? = null, val accion: AccionAviso? = null)

enum class Riesgo(val texto: String) { SEGURO("Seguro"), POCIONES("Con pociones"), ARRIESGADO("Arriesgado"), MORTAL("Te puede matar") }

@Serializable @Immutable data class PocionVista(val nombre: String, val cantidad: Int, val dura: String?)

@Serializable @Immutable data class ResumenVista(
    val pocion: PocionVista?,
    /** Peso en % (null = sin dato). */
    val pesoPct: Int?,
    val zeny: Long?,
    val botinHoy: Long?,
    /** Solo si le falta: «Balas de plata ×0». */
    val municionFalta: String?,
    val mapa: String?,
    val riesgo: Riesgo?,
)

/** El siguiente refino de una pieza. */
@Serializable @Immutable data class PasoRefinoVista(
    val a: Int, val chancePct: Double, val bajaPct: Double,
    val materialId: Int, val material: String, val porIntento: Int, val zeny: Long,
    /** Cuántos de ese material tiene (el común y el de la cuenta). */
    val tengo: Int,
)

@Serializable @Immutable data class RefinoVista(
    val seguroHasta: Int, val tope: Int,
    /** Hasta dónde la refina sola (uno por objeto, guardado por personaje). */
    val limite: Int,
    /** null = ya está al máximo. */
    val siguiente: PasoRefinoVista?,
    /** «Desde +6, la Carta Cabra pierde su bono.» (v1.337); null si ninguna de sus cartas pierde con el refino. */
    val avisoCarta: String? = null,
)

@Serializable @Immutable data class MejorOpcionVista(val nombre: String, val precio: String, val datos: String, val donde: String, val itemId: Int)
@Serializable @Immutable data class SugerenciaVista(val nombre: String, val nota: String, val itemId: Int?)

enum class EstadoFila { OK, MEJORA, VACIO }

@Serializable @Immutable data class FilaEquipo(
    val clave: String,
    val ranura: String,
    val nombre: String,
    val refino: Int,
    val itemId: Int?,
    val indice: Int?,
    val datos: String?,
    val cartas: Int,
    val estado: EstadoFila,
    /** La nota de la derecha cuando no es la del refino («mejor en tienda», «cae en Cueva de Orcos», «se acabaron»). */
    val nota: String? = null,
    val forja: RefinoVista? = null,
    val mejor: MejorOpcionVista? = null,
    val sugerencia: SugerenciaVista? = null,
    /** Una compra directa («Comprar balas de plata»). */
    val comprar: String? = null,
    /** Hay una visita a la forja en curso con esta pieza. */
    val refinando: Boolean = false,
)

@Serializable @Immutable data class AtributoVista(val nombre: String, val tiene: Int, val meta: Int)

@Serializable @Immutable data class BuildVista(
    val nombre: String,
    val porTi: Boolean,
    val fase: String?,
    val atributos: List<AtributoVista>,
    val sigue: String?,
    val libres: Int,
    /** Sus tiers (v1.298); null en las oficiales: no se miden. */
    val tiers: TiersVista? = null,
    /** Para abrirla en la guía y decir de dónde sale (v1.385): oficial del juego o hecha para él. */
    val id: String? = null,
    val oficial: Boolean = false,
)

/**
 * Los tiers de una build (v1.298, [roidle.nucleo.TiersDeBuilds], los de la guía): sola, en pareja y en grupo, de SSS a F. [pareja]: con
 * qué build va mejor en pareja.
 */
/**
 * Los tiers de una build (v1.298): sola, en pareja y en grupo, y con quién va mejor en pareja. [firmes] (v1.300): por columna, si el tier
 * no cambia más de uno con otros supuestos (el riesgo, el refino); si no, la app le pone «≈».
 */
@Serializable @Immutable data class TiersVista(val sola: String, val enPareja: String, val enGrupo: String, val pareja: String? = null,
                                 val firmes: List<Boolean> = listOf(true, true, true)) {
    val todosFirmes: Boolean get() = firmes.all { it }
}

/**
 * Su plan a largo plazo (v1.272, en su ficha desde la v1.274; [roidle.nucleo.PlanALargoPlazo.ficha]): lo que vale su zeny en EXP, lo que tarda
 * al 99 y lo que espera zeny. Antes solo salía en el informe (y el de la principal, en Ajustes).
 */
@Serializable @Immutable data class PlanVista(val vale: String, val al99: String?, val esperan: String?)

enum class UsoHabilidad(val texto: String) { ATAQUE("Ataque"), APOYO("Apoyo"), PASIVA("Pasiva"), SIN_USO("Sin uso") }
@Serializable @Immutable data class HabilidadVista(val nombre: String, val nivel: Int, val uso: UsoHabilidad)

enum class EtiquetaObjeto { CARTA, REFINO }
/**
 * Un objeto de la mochila: [valor], lo que da en la tienda («2.120 z»), o «guardar»; [motivo] (v1.265), por qué lo guarda («es de su
 * build», «para refinar», «la pide una misión»…; null = lo vende). Antes decía solo «guardar» y no se sabía por qué.
 */
@Serializable @Immutable data class FilaMochila(val nombre: String, val cantidad: Int, val etiqueta: EtiquetaObjeto?, val valor: String, val motivo: String? = null)

/** Lo de hoy de un personaje (v1.265, del progreso del día): cuánto cazó, la EXP, los monstruos y las muertes. */
@Serializable @Immutable data class HoyVista(val minutos: Int, val exp: Long, val monstruos: Long, val muertes: Int)

/** Qué pide un objetivo de misión (v1.250): cazar un monstruo, juntar un objeto u otra cosa (hablar con alguien, llegar a un lugar). */
enum class TipoObjetivo(val icono: String) { CAZAR("sword"), JUNTAR("package"), OTRO("map-pin") }

/**
 * Un objetivo de una misión (v1.250), como lo pide el juego («Cazar 25 Poring»): cuánto lleva, dónde se hace, quiénes sueltan lo que hay
 * que juntar y, si se midió, cuánto falta al ritmo de los últimos minutos («≈ 12 min»). Antes la misión era una sola barra con la suma
 * de todo y no se veía qué había que cazar ni dónde.
 */
@Serializable @Immutable data class ObjetivoVista(
    val texto: String,
    val tipo: TipoObjetivo,
    val actual: Long?,
    val total: Long?,
    /** El mapa donde se hace («Bosque de Payon»). */
    val mapa: String? = null,
    /** Juntar: los monstruos de ese mapa que lo sueltan («Wolf», para la Garra de lobo). */
    val loSueltan: String? = null,
    /** Lo que falta al ritmo medido («≈ 12 min»); null si todavía no se midió o no avanza. */
    val falta: String? = null,
) {
    val completo: Boolean get() = actual != null && total != null && total > 0 && actual >= total
    val fraccion: Float get() = if (actual != null && total != null && total > 0) (actual.toFloat() / total).coerceIn(0f, 1f) else if (completo) 1f else 0f
}

/**
 * Si el piloto de misiones la lleva (v1.250): la está haciendo ahora, la tiene en su cola o no. [SU_PILOTO] (v1.264): la de un acompañante
 * que lleva su propio piloto (la acepta, la entrega y abre sus escenas él; lo de cazar, cuando lo caza el grupo, pasa a la cola de la principal).
 */
enum class PilotoMision { HACIENDO, EN_COLA, SU_PILOTO, NO }

@Serializable @Immutable data class MisionVista(
    val id: String, val nombre: String, val tipo: String, val progreso: Int, val meta: Int, val lista: Boolean,
    /** Cada objetivo con lo suyo (v1.250). */
    val objetivos: List<ObjetivoVista> = emptyList(),
    /** «4.500 z · 1.800 EXP base». */
    val recompensa: String? = null,
    val piloto: PilotoMision = PilotoMision.NO,
    /** Su lugar en la cola del piloto (1 = la que hace ahora; 0 = no está). */
    val enCola: Int = 0,
    /** Una línea más: por qué espera, con quién se empieza… */
    val nota: String? = null,
    /** Se entrega desde la app (la Historia no: la entrega el piloto con su paso). */
    val entregable: Boolean = true,
    /** «Hacer» (v1.269): se le puede poner a su piloto de misiones (la acepta, la caza y la entrega). */
    val hacer: Boolean = false,
    /** «Quitar» (v1.269): está en su piloto de misiones y se le puede sacar. */
    val quitar: Boolean = false,
)

/**
 * Su piloto de misiones (v1.269), arriba de sus misiones en la ficha: lo que hace ([texto]), si está en pausa, cuántas lleva y si hace su
 * Historia ([historia]) o la podría hacer ([hayHistoria]: tiene un capítulo por hacer).
 */
@Serializable @Immutable data class PilotoVista(
    val texto: String? = null,
    val pausado: Boolean = false,
    val enCola: Int = 0,
    val historia: Boolean = false,
    val hayHistoria: Boolean = false,
    /** Lo que falta de la Jornada de Midgard, que el piloto hace solo (v1.276; null si no falta nada o no la hace solo). */
    val jornada: String? = null,
)

/**
 * Lo que juega una cuenta sola (v1.269; desde la v1.292 también la que lleva un grupo que no es el primero): [independiente], juega así ahora;
 * [mapa]: lo que dice de su mapa («Caza en …: ≈ … EXP y … z por hora»); [propuesto]: el mapa que le conviene, para «Ir»; [fijado]: el que le
 * fijaste (se queda ahí hasta que lo sueltes).
 */
@Serializable @Immutable data class PorSuCuentaVista(
    val independiente: Boolean = false,
    val mapa: String? = null,
    val propuesto: String? = null,
    val fijado: String? = null,
    /** Lo suyo (v1.274): con el pase, las cartas o el equipo encendidos y nada de eso que cazar, por qué (null = caza algo o están apagados). */
    val loSuyo: String? = null,
    /** Con el grupo pero cazando aparte (v1.287): por qué, en su mapa («sube aparte por el nivel»); null = con el grupo o por su cuenta. */
    val aparte: String? = null,
)

/**
 * Tus cuentas y tus grupos (v1.292, Ajustes › Cuentas y grupos; Angel: «No trates a la primer cuenta como cuenta principal. Se deberá poder
 * hacer más de un grupo […] y poder seleccionar a qué grupo pertenece cada uno»). [cuentas]: todas las guardadas, en el orden en que se muestran
 * (las de cada grupo, con su líder primero; después las solas y las apagadas); [grupos]: tus grupos, del 1 al 3 (v1.301: también los que
 * creaste y todavía no tienen cuentas); [resumen]: «2 grupos · 1 sola»; [porLider]: conectaste con «líder en navegador» (van con él mientras
 * tanto); [nuevo] (v1.301): el número del próximo grupo que crees (null: ya tienes los 3).
 */
@Immutable data class TusGruposVista(
    val cuentas: List<CuentaEnGruposVista>,
    val grupos: List<GrupoVista>,
    val resumen: String,
    val porLider: Boolean = false,
    /** Cómo se llama cada grupo (1 a 3), tenga cuentas o no: para elegir a cuál va una cuenta. */
    val titulos: List<String> = (1..GRUPOS).map { "Grupo $it" },
    val nuevo: Int? = null,
) {
    fun titulo(n: Int) = titulos.getOrNull(n - 1) ?: "Grupo $n"

    /** El grupo [n], si está entre los tuyos. */
    fun grupo(n: Int) = grupos.firstOrNull { it.numero == n }

    /**
     * La cuenta de la clave de [EstadoNav.cuentaAbierta]: «l3», la del lugar 3, o «u:…», la de ese [CuentaEnGruposVista.id] (la hoja abierta
     * sigue a su cuenta aunque la app la cambie de lugar al reconectar).
     */
    fun cuenta(clave: String?): CuentaEnGruposVista? = when {
        clave == null -> null
        clave.startsWith("u:") -> clave.removePrefix("u:").takeIf { it.isNotEmpty() }?.let { id -> cuentas.firstOrNull { it.id == id } }
        else -> clave.removePrefix("l").toIntOrNull()?.let { l -> cuentas.firstOrNull { it.lugar == l } }
    }

    /** Las cuentas del grupo [n] (su líder primero). */
    fun deGrupo(n: Int) = cuentas.filter { it.grupo == n }
    val solas: List<CuentaEnGruposVista> get() = cuentas.filter { it.grupo == SOLA }
    val apagadas: List<CuentaEnGruposVista> get() = cuentas.filter { it.grupo == APAGADA }

    companion object {
        /** Como [roidle.nucleo.TusGrupos]: la cuenta no se conecta, o juega sola. */
        const val APAGADA = 0
        const val SOLA = -1
        /** Hasta cuántos grupos. */
        const val GRUPOS = 3
    }
}

/**
 * Una cuenta en Cuentas y grupos: [lugar], el suyo (0 a 5; con él se cambia); [clave], la de su ficha si está conectada («p», «a0»…; null si
 * no); [detalle], su clase y nivel (sin conectar, los de la última vez que entró; v1.377) o, si todavía no se saben, «Sin conectar»; [grupo],
 * 1 a 3, [TusGruposVista.SOLA] o [TusGruposVista.APAGADA]; [lider], lleva su grupo;
 * [queHace], en palabras («Lidera Grupo 1 · elige el mapa», «Grupo 1 · sigue a Arkan», «Juega sola»…); [soloApoyo], su interruptor (solo
 * se ve en las que siguen al líder: [puedeApoyar]).
 */
@Immutable data class CuentaEnGruposVista(
    val lugar: Int,
    val clave: String?,
    val nombre: String,
    val detalle: String,
    val icono: String,
    val grupo: Int,
    val lider: Boolean,
    val queHace: String,
    val conectada: Boolean,
    val soloApoyo: Boolean = false,
    val puedeApoyar: Boolean = false,
    /** La juegas a mano en el navegador (v1.292: se dice en su fila). */
    val aMano: Boolean = false,
    /** Quién es (v1.301: su usuario y su personaje), para que su hoja la siga aunque cambie de lugar; vacío = por su lugar. */
    val id: String = "",
    /** Su clase y su nivel (v1.377): «Caballero · Nv 58», conectada o no; vacío si todavía no se saben. */
    val clase: String = "",
) {
    /** En un renglón, para las listas de quiénes van juntas. */
    val renglon: QuienVista get() = QuienVista(nombre, clase, icono, lider)
}

/**
 * Una cuenta por su personaje, en un renglón (v1.377; Angel: «que al guardar los grupos o cuentas etc aparezcan mejor por qué personaje es su nivel
 * y clase»): [nombre], el de su personaje (o su usuario mientras no se sabe); [detalle], su clase y su nivel de la última vez que entró («Caballero ·
 * Nv 58»; vacío si todavía no entró); [icono], el de su clase; [lider], lleva su grupo; [titulo], el del grupo que empieza en ella (en un perfil con
 * más de uno).
 */
@Immutable data class QuienVista(val nombre: String, val detalle: String = "", val icono: String = "user", val lider: Boolean = false, val titulo: String = "")

/**
 * Un grupo en Cuentas y grupos y en Inicio: [numero] (1 a 3); [nombre], el que elegiste (vacío = el del líder) y [titulo], cómo se muestra
 * («Grupo 1» o el nombre); [lider], el nombre de su líder; [armado]: tiene 2 cuentas o más (con una, esa juega sola); [expRepartida] y
 * [botinComun], sus reglas; [nombreAhora], cómo se llama en el juego ahora (null sin grupo armado); [estado], por qué todavía no está armado
 * o quién falta, según su líder; [mapa], dónde caza ahora; [expHora], la EXP por hora de sus cuentas sumada («≈1,2 M»).
 */
@Immutable data class GrupoVista(
    val numero: Int,
    val nombre: String,
    val titulo: String,
    val lider: String,
    val armado: Boolean,
    val expRepartida: Boolean = true,
    val botinComun: Boolean = true,
    val nombreAhora: String? = null,
    val estado: String? = null,
    val mapa: String? = null,
    val expHora: String? = null,
    /** El lugar de su líder (v1.301; null sin cuentas): el que viene elegido en su hoja. */
    val lugarLider: Int? = null,
    /** Va repartido en dos teléfonos (v1.385); null si todas sus cuentas van en este. */
    val dosTelefonos: DosTelefonosVista? = null,
) {
    /** Cómo se llama en el juego (v1.301): el nombre que elegiste o, vacío, el de su líder (como «Criar grupo» del juego). */
    val nombreEnElJuego: String get() = nombre.ifBlank { lider }
}

/**
 * Un grupo repartido en dos teléfonos, visto desde este (v1.385; Angel: «conectar un grupo en 2 teléfonos diferente […] para poder usar 2 cuentas en uno y
 * otras 2 en otro en un solo grupo»): [lleva], lo lleva este y muestra su [codigo]; si no, se unió con el del otro. [alla], las cuentas del otro teléfono que ya
 * están en el grupo, quien lo lleva primero; [juntos], los dos pilotos van sincronizados; [notas], cómo va, en palabras.
 */
@Immutable data class DosTelefonosVista(
    val lleva: Boolean,
    val codigo: String,
    val contrasena: String,
    val alla: List<QuienVista> = emptyList(),
    val juntos: Boolean = false,
    val notas: List<NotaDelGrupo> = emptyList(),
    /** Las fichas de los del otro teléfono están aquí (v1.386): sus cifras cuentan en las del grupo y se manejan desde este. */
    val conFichas: Boolean = false,
) {
    /** Sin el código a la vista: lleva la contraseña del grupo. */
    override fun toString(): String = "DosTelefonosVista(lleva=$lleva, juntos=$juntos, alla=${alla.map { it.nombre }}, notas=$notas)"
}

/**
 * La red privada (Tailscale…) por donde se encuentran los dos teléfonos de un grupo sin estar en el mismo wifi (v1.394): [mia], la dirección de este en ella (null:
 * no está en una), y [suya], la del otro teléfono (vacía: no se sabe).
 */
@Immutable data class RedPrivadaVista(val mia: String? = null, val suya: String = "")

/** Algo que decir de cómo va un grupo; [problema]: hay algo que arreglar (en ámbar). */
@Immutable data class NotaDelGrupo(val texto: String, val problema: Boolean = false)

/**
 * Lo que dejaste en la hoja de un grupo (v1.301, «Crear grupo» o «Editar»): su [nombre] (vacío = «Grupo N» en la app y el de su líder en el
 * juego), sus [cuentas] (por lugar; las que salen juegan solas), su [lider] (un lugar de [cuentas]; null = la primera) y sus reglas. En dos teléfonos
 * (v1.385), quién lo lleva ([otroTelefono]) y su [contrasena] en el juego; las cuentas que salen no se conectan aquí.
 */
@Immutable data class GrupoEditado(
    val nombre: String,
    val cuentas: Set<Int>,
    val lider: Int?,
    val expRepartida: Boolean = true,
    val botinComun: Boolean = true,
    val otroTelefono: OtroTelefono = OtroTelefono.NO,
    val contrasena: String = "",
    /** La dirección del otro teléfono en la red privada (v1.394), como la escribiste; null: no se tocó. */
    val direccion: String? = null,
) {
    /** Sin la contraseña a la vista. */
    override fun toString(): String = "GrupoEditado(«$nombre», cuentas=$cuentas, lider=$lider, exp=$expRepartida, botin=$botinComun, otroTelefono=$otroTelefono)"
}

/**
 * El pase de batalla de un personaje. [objetivos] (v1.250): sus misiones de cazar con el monstruo y cuánto lleva (las que faltan
 * primero); [cazando]: el monstruo de una de ellas es el que caza el grupo ahora.
 */
@Serializable @Immutable data class PaseVista(
    val nivel: Int, val de: Int, val pendientes: Int, val premios: Int,
    val objetivos: List<ObjetivoVista> = emptyList(),
    /** «Diarias 2/5 · semanales 1/3». */
    val cuenta: String? = null,
    val cazando: String? = null,
    /** Lo caza él solo (v1.274: juega por su cuenta, o la principal sin nadie en el grupo): «Caza X para su pase», no «El grupo caza…». */
    val solo: Boolean = false,
)

/**
 * El combate de un personaje (v1.250): lo que mide el juego en la sesión de caza («Medidor do grupo»: el daño que de verdad perdió el
 * monstruo, el recibido, la cura, los abates y las muertes) y, mientras no llega, lo que calcula la app en su mapa. Antes solo salía en
 * el diagnóstico, como una línea de texto.
 */
@Serializable @Immutable data class CombateVista(
    /** Del medidor del juego (true) o calculado por la app en su mapa (false). */
    val medido: Boolean,
    val danoSeg: Long? = null,
    val dano: Long? = null,
    val magicoPct: Int? = null,
    val recibido: Long? = null,
    val cura: Long? = null,
    /** La cura por segundo (el apoyo: lo suyo es curar). */
    val curaSeg: Long? = null,
    val abates: Long? = null,
    val abatesHora: Long? = null,
    val muertes: Long? = null,
    /** Lo que lleva la sesión del medidor, en minutos. */
    val minutos: Int? = null,
    /** La sesión del medidor terminó (5 min sin pelear). */
    val terminada: Boolean = false,
    /** Calculado: segundos por abate. */
    val segPorAbate: Double? = null,
    /** Lo que hace su bot ahora («Atacando Wolf»). */
    val ahora: String? = null,
)

/** De dónde sale lo que caza el grupo ahora (v1.250). */
enum class FuenteCaza(val texto: String, val icono: String) {
    MISION("Misión", "scroll-text"), HISTORIA("Historia", "book-open"), PASE("Pase de Batalla", "ticket"), CARTAS("Cartas", "gem"),
    EQUIPO("Farmeo de equipo", "shield"), OBJETO("Objeto que buscas", "target"), EXP("Por EXP", "sparkles"),
    /** El mapa que fijaste en Mapas (v1.257). */
    FIJADO("Mapa fijado", "map-pin"),
}

/**
 * Lo que hace el grupo ahora (v1.250), arriba de todo en Grupo: qué caza, para qué (la misión del piloto, la Historia, el pase, las
 * cartas, el equipo o la EXP), de quién es, dónde y cuánto lleva cada objetivo.
 */
@Immutable data class AhoraVista(
    val fuente: FuenteCaza,
    /** La misión («Contrato del tablero: Wolf»), el monstruo («Wolf») o el mapa («Bosque de Payon»). */
    val titulo: String,
    /** La frase del piloto o del autopiloto, si dice algo más que los objetivos («Entregando «…».»). */
    val detalle: String? = null,
    /** De quién es la misión («Bruma»). */
    val de: String? = null,
    val mapa: String? = null,
    val riesgo: Riesgo? = null,
    val objetivos: List<ObjetivoVista> = emptyList(),
    /** El piloto está en pausa. */
    val pausado: Boolean = false,
)

@Serializable @Immutable data class SkillVista(val id: Int, val nombre: String, val nivel: Int)
@Serializable @Immutable data class PocionElegible(val id: Int, val nombre: String, val cantidad: Int, val elegida: Boolean)
@Serializable @Immutable data class MonstruoEvitable(val especie: String, val nombre: String, val evitado: Boolean)

/** El bot del servidor de un personaje (lo que se edita en su ficha › Bot del juego): el borrador, sin guardar hasta «Guardar en el juego». */
@Serializable @Immutable data class BotJuegoVista(
    /** 0 Básico · 1 Skills + básico · 2 Solo skills. */
    val modoAtaque: Int,
    /** Bebe bajo este % (5 a 100). */
    val umbralHp: Int,
    val umbralSp: Int,
    /** Las de la rotación (hasta 5). */
    val skills: List<SkillVista>,
    /** Las de ataque que sabe y no están en la rotación. */
    val disponibles: List<SkillVista>,
    val recoger: Boolean,
    val radio: Int = 0,
    val pocionesHp: List<PocionElegible> = emptyList(),
    val pocionesSp: List<PocionElegible> = emptyList(),
    /** Los monstruos del mapa donde está (para evitarlos). */
    val monstruos: List<MonstruoEvitable> = emptyList(),
    val mapa: String = "",
    /** Hay cambios sin guardar. */
    val cambiado: Boolean = false,
    /** Hay una config de la primera conexión para volver a ella. */
    val hayOriginal: Boolean = false,
    /** Las patadas del Taekwon con su postura encendida (v1.391): salen solas de los golpes, sin estar en la rotación. */
    val patadas: Int = 0,
    /** Las que contó el juego: «132 en esta sesión, en el 48 % de los golpes» ("" = todavía no las mandó). */
    val patadasContadas: String = "",
) {
    /** Las que le salen con el modo elegido: en «Solo ataque básico» el bot no usa habilidades. */
    val salenSolas: Int get() = if (modoAtaque == 0) 0 else patadas
}

/** Un cambio en el borrador del bot del juego. */
sealed interface CambioBot {
    data class Ataque(val modo: Int) : CambioBot
    data class Umbral(val sp: Boolean, val pct: Int) : CambioBot
    data class Pocion(val sp: Boolean, val id: Int) : CambioBot
    data class QuitarSkill(val id: Int) : CambioBot
    data class PonerSkill(val id: Int) : CambioBot
    data class Recoger(val si: Boolean) : CambioBot
    data class Radio(val radio: Int) : CambioBot
    data class Evitar(val especie: String) : CambioBot
}

@Serializable @Immutable data class VistaPersonaje(
    val clave: String,
    val ranura: Int?,
    val nombre: String,
    val claseNombre: String,
    val icono: String,
    val nivelBase: Int?,
    val nivelClase: Int?,
    val estado: EstadoPj,
    val frase: String,
    val aviso: AvisoPj?,
    val hp: Long, val hpMax: Long, val sp: Long, val spMax: Long,
    val expHora: String,
    val subeEn: String,
    val basePct: Int?,
    val clasePct: Int?,
    val resumen: ResumenVista,
    val equipo: List<FilaEquipo>,
    val build: BuildVista?,
    val habilidades: List<HabilidadVista>,
    val mochila: List<FilaMochila>,
    val misiones: List<MisionVista>,
    val pase: PaseVista?,
    val botJuego: BotJuegoVista?,
    val conectado: Boolean = true,
    /** Lo juegas a mano en el navegador o en la pantalla del juego. */
    val aMano: Boolean = false,
    /** El combate (v1.250): lo medido en el juego o lo calculado. */
    val combate: CombateVista? = null,
    /** La EXP base por hora en número (v1.250, para la suma del grupo); null si no se sabe. */
    val expHoraValor: Double? = null,
    /** Lo de hoy (v1.265): para ver quién se quedó parado. */
    val hoy: HoyVista? = null,
    /**
     * [expHora] es calculada (v1.266: los primeros 10 min cazando; en grupo, la parte que le toca), no lo ganado de verdad: sale con «≈».
     */
    val expCalculada: Boolean = false,
    /** Sin EXP por hora todavía pero cazando hace menos de 10 min (v1.266): «midiendo», no «sin EXP». */
    val expMidiendo: Boolean = false,
    /** Lo que juega solo (v1.269; null = lo lleva el autopiloto con su grupo): su mapa, lo que propone, lo fijado. */
    val porSuCuenta: PorSuCuentaVista? = null,
    /** Su lugar (v1.292: 0 a 5; con él se le cambia el grupo desde su ficha). */
    val lugar: Int = 0,
    /** Su grupo (v1.292): 1 a 3, o [TusGruposVista.SOLA]. */
    val grupo: Int = TusGruposVista.SOLA,
    /** Lleva su grupo (v1.292). */
    val lider: Boolean = false,
    /** Lo que hace en sus grupos, en palabras (v1.292: «Lidera Grupo 1 · elige el mapa», «Grupo 2 · sigue a Lumen», «Juega sola»). */
    val papel: String = "",
    /** Su piloto de misiones (v1.269; null sin conectar). */
    val piloto: PilotoVista? = null,
    /** Las misiones que puede empezar (v1.269): todavía sin aceptar, con «Hacer» para su piloto. */
    val paraEmpezar: List<MisionVista> = emptyList(),
    /** Su plan a largo plazo (v1.274; null sin plan: nivel 99, sin ruta o el que solo apoya). */
    val plan: PlanVista? = null,
    /** Lo que hace solo (v1.281): cada interruptor de Ajustes que se elige por personaje, con el suyo. Vacío sin su nombre todavía. */
    val haceSolo: List<InterruptorPropio> = emptyList(),
    /** Juega en el otro teléfono del grupo (v1.386): su ficha es la que arma esa app, y lo que se toca en ella se le pide a ese teléfono. */
    val deAlla: Boolean = false,
    /** Su interruptor de «Solo apoyo» (v1.386, para la ficha de uno del otro teléfono: aquí no tiene hoja de cuenta); null si no le toca: no sigue a nadie. */
    val soloApoyo: Boolean? = null,
    /** Le apagaste el bot (v1.386: a los del otro teléfono se les dice uno por uno; a los de aquí, [VistaApp.pausados]). */
    val pausado: Boolean = false,
    /** Se cortó el wifi con su teléfono hace un momento (v1.386): esto es lo último que contó, y nada de lo que se toque le llega. */
    val sinNoticias: Boolean = false,
    /** Lo que recogió en la última hora (v1.387); null si nada. */
    val ultimaHora: RecogidoVista? = null,
    /** Los buffs que tiene puestos y los que le faltan (v1.392); null si ahora no está cazando. */
    val buffs: BuffsVista? = null,
    /** A quién sigue, si en su grupo solo apoya (v1.392); null si no. */
    val sigue: SigueVista? = null,
)

/**
 * Los buffs de un personaje (v1.392, Angel: «agrega también en la app en las ventanas de cada uno si tienen buff o no, para así saber si funciona»): los
 * [puestos] según los iconos de estado que manda el juego, y los que le [faltan] de los que le dan los de su grupo ([de]).
 */
@Serializable @Immutable data class BuffsVista(val puestos: List<String> = emptyList(), val faltan: List<String> = emptyList(), val de: List<String> = emptyList())

/** A quién sigue quien solo apoya (v1.392): lo [elegido] ([roidle.nucleo.AQuienSigue.clave]), lo que hace [ahora] y a quién se le puede poner a seguir. */
@Serializable @Immutable data class SigueVista(val elegido: String = "", val ahora: String = "", val opciones: List<OpcionDeSeguir> = emptyList())

@Serializable @Immutable data class OpcionDeSeguir(val clave: String, val texto: String)

/** Lo que recogió uno en un rato (v1.387): todos los [objetos] y, de esos, cuántos son [hallazgos]. */
@Serializable @Immutable data class RecogidoVista(val objetos: Int, val hallazgos: Int)

/**
 * Un interruptor de lo que hace solo, en la ficha de uno (v1.281, Angel: «Aunque la principal esté en la app, necesito poder seleccionar entre
 * cada uno que haga automáticamente»). [propio]: el suyo; [general]: el de Ajustes › Lo que hace solo (apagado ahí, no lo hace nadie).
 */
@Serializable @Immutable data class InterruptorPropio(val clave: String, val texto: String, val propio: Boolean, val general: Boolean,
                                                      /** Lo último que hizo él de esto (v1.386): solo en las fichas que van al otro teléfono, que lo dice en Ajustes. */
                                                      val ultimo: UltimoHecho? = null) {
    /** Si lo hace: los dos encendidos. */
    val hace: Boolean get() = propio && general
}

/** Algo que hizo sola la app: cuándo y qué. */
@Serializable @Immutable data class UltimoHecho(val en: Long, val texto: String)

/**
 * Sin munición y trabado (v1.270). La app compra la munición sola, así que «sin munición» solo es rojo cuando no puede comprarla (no le alcanza
 * el zeny o el peso, ninguna tienda vende una que sirva): entonces queda detenido. Mientras va a la tienda es ámbar y dice «va a comprar».
 */
val VistaPersonaje.municionTrabada: Boolean get() = resumen.municionFalta != null && estado == EstadoPj.DETENIDO

// ── Bot › Lo que hace la app (global) ───────────────────────────────────────────────────────────

/**
 * Un interruptor de «Lo que hace la app»: cada uno manda solo en lo suyo (v1.204), sin depender del modo del autopiloto. [opciones]: lo que
 * se elige debajo cuando está encendido (v1.230: «Comprar y refinar equipo»). Cómo va el grupo (juntos o cada uno en su zona) ya no es de cada
 * interruptor: se elige una vez para todo ([ComoCazaVista], v1.375).
 */
@Immutable data class ParteAutomatica(val clave: String, val texto: String, val encendida: Boolean, val explicacion: String = "",
                                      val opciones: List<OpcionesDeParte> = emptyList(),
                                      /** Lo enciende «Todo automático» (v1.223: «Farmear el equipo» no, porque cuesta EXP). */
                                      val enTodo: Boolean = true,
                                      /**
                                       * Una línea debajo (v1.226, «Farmear el equipo»): apagado, lo que haría si lo enciendes; encendido, la salida
                                       * de ahora; y lo que dejó la última salida.
                                       */
                                      val detalle: String = "",
                                      /**
                                       * Lo que dice debajo del título (v1.258): lo último que hizo y cuándo («Hace 12 min · Bruma: guardé 14
                                       * objetos…»), «Todavía nada en esta sesión» o «Apagado».
                                       */
                                      val ultimo: String = "",
                                      /** Un número que se elige debajo de las opciones (v1.383: «Mínimo de minerales para ir a la forja»). */
                                      val numero: NumeroDeParte? = null)

/**
 * Algo que el autopiloto quiere hacer y espera tu OK (v1.258): «Comprar para Arkan» · «Gorro [1] (12.000 z en …): +1.200 z/h…». [clave]: la
 * de la acción, para «Hazlo» y «Ahora no».
 */
@Immutable data class PropuestaVista(val clave: String, val titulo: String, val texto: String)

/** Una fila de opciones de un interruptor: los textos y cuál está elegida; [titulo], qué se elige (v1.258: «Cómo van»). */
@Immutable data class OpcionesDeParte(val textos: List<String>, val elegida: Int, val titulo: String = "")

/** Un número de un interruptor (v1.383), entre [minimo] y [maximo]: se escribe o se cambia con − y +. [ayuda]: lo que significa el elegido. */
@Immutable data class NumeroDeParte(val titulo: String, val valor: Int, val minimo: Int, val maximo: Int, val ayuda: String = "") {
    /** El que sigue a [desde] con + ([sube]) o con −: de 5 en 5, en los múltiplos de 5. */
    fun vecino(desde: Int, sube: Boolean): Int = (if (sube) (desde / 5 + 1) * 5 else (desde - 1) / 5 * 5).coerceIn(minimo, maximo)
}

/**
 * «Lo que hace la app» (v1.204: el único lugar con estos controles; antes la rueda › Ajustes del autopiloto tenía otra copia de cada
 * interruptor y del modo, y aquí «Elegir mapa y pociones» era el mismo modo dos veces).
 */
@Immutable data class BotAppVista(
    val partes: List<ParteAutomatica>,
    /** El modo del mapa, las pociones y las habilidades: 0 Apagado · 1 Me pregunta · 2 Automático. */
    val modo: Int,
    /** Qué hace cada modo (para «¿Qué hace cada uno?»). */
    val explicacionModo: String = "",
    /** Lo que el autopiloto quiere hacer y espera tu «Hazlo» (v1.258: antes solo en Límites › Lo que propone). */
    val propuestas: List<PropuestaVista> = emptyList(),
    /**
     * Dónde cazan y qué hará el autopiloto con el mapa («Cazan en Bosque de Payon. El autopiloto se queda aquí…»; con otro grupo o una cuenta
     * sola cazando en otro mapa, «Arkan y Bruma cazan en…»); null sin conectar.
     */
    val estadoMapa: String? = null,
    /** «Cómo caza el grupo» (v1.375); null sin un grupo armado (una cuenta sola no tiene qué elegir). */
    val comoCaza: ComoCazaVista? = null,
) {
    /** «Todo automático»: el modo en Automático y cada interruptor encendido. */
    val todo: Boolean get() = modo == 2 && partes.filter { it.enTodo }.all { it.encendida }
}

/**
 * «Cómo caza el grupo» (v1.375; Angel: «un interruptor para todo que pueda elegir entre grupo o farmear por su cuenta»): una sola vez, para todo lo
 * que caza el grupo que lleva el autopiloto (la EXP y el zeny, las piezas, las cartas, el Pase de Batalla y las misiones). Antes, una opción en cada
 * uno de tres interruptores, y por la EXP y el zeny iban siempre juntos.
 */
@Immutable data class ComoCazaVista(
    /** «Farmear por mi cuenta»; si no, «En grupo». */
    val porSuCuenta: Boolean,
    /** Cómo van ahora («Ahora en …, cada uno en su zona: …»); vacío en grupo, sin conectar o mientras cazan otra cosa. */
    val ahora: String = "",
    /** Lo que rinde el grupo de cada forma en su mejor mapa; vacío hasta que el autopiloto lo calcule. */
    val comparacion: String = "",
    val explicacion: String = "",
)

// ── Cuentas › Actualizaciones ──────────────────────────────────────────────────────────────────

/** Las versiones nuevas de la app (v1.204), de las Releases del repositorio. */
@Immutable data class ActualizacionVista(
    /** La línea de estado: «Tienes la última (v1.204) · revisado a las 21:02», «Bajando la v1.206… 40 %», «Sin la llave de GitHub…». */
    val estado: String = "",
    /** La versión nueva, si hay («1.206»): el botón dice «Actualizar a v1.206». */
    val nueva: String? = null,
    /** «Actualizar sola»: la baja apenas sale y la instala en un momento tranquilo. */
    val sola: Boolean = false,
    /** Hay una llave de GitHub guardada (el repositorio es privado: sin ella no se ven las versiones). */
    val conLlave: Boolean = false,
    /** Buscando, bajándola o pasándosela a Android ahora. */
    val ocupada: Boolean = false,
)

// ── Registro ───────────────────────────────────────────────────────────────────────────────────

enum class TipoLinea(val icono: String) {
    ALERTA("triangle-alert"), BOTIN("gem"), TIENDA("coins"), NIVEL("arrow-up"), MAPA("map-pin"), BOT("bot"), MISION("scroll-text"), RED("check")
}
/** Una línea de Actividad: [quien] (v1.265), de qué personaje es (null = de la principal o de todos); [texto] va sin su nombre delante. */
@Immutable data class LineaVista(val hora: String, val tipo: TipoLinea, val texto: String, val quien: String? = null)

// ── Hallazgos (v1.369) ─────────────────────────────────────────────────────────────────────────

/** Qué es lo que cayó. */
enum class TipoHallazgo(val texto: String, val icono: String) { EQUIPO("Equipo", "shield"), CARTA("Carta", "gem"), OBJETO("Objeto raro", "sparkles") }

/**
 * Qué pasa con lo que cayó: le sirve a quien lo recogió, ya lo lleva puesto (se lo puso la app), lo guarda por otra razón o va a la tienda.
 */
enum class DestinoHallazgo(val texto: String) { LE_SIRVE("Le sirve"), PUESTO("Lo lleva puesto"), GUARDA("Lo guarda"), VENDE("Se vende") }

/** Una runa de la pieza: «ATQ +6 %» y su rareza (0 Común … 3 Legendaria). */
@Immutable data class RunaVista(val texto: String, val rareza: Int)

/**
 * Un hallazgo (v1.369; Angel: «saber perfectamente si cayó un equipo o objeto raro o útil al personaje»): una pieza de equipo, una carta o un
 * objeto raro que recogió [quien]. [dia]: «Hoy», «Ayer» o «23 dic»; [nota]: por qué le sirve o por qué lo guarda («Falta en su álbum», «Para
 * refinar»; de lo que vende, «Va a la tienda»); [raro]: «1 de cada 250» si cae de menos de 1 de cada 100 monstruos; [buscado]: es lo que elegiste cazar;
 * [destacado]: de los que hay que mirar sí o sí (le sirve, lo buscabas o trae una runa Legendaria); [nuevo]: cayó después de la última vez que
 * abriste la lista.
 */
@Immutable data class HallazgoVista(
    val clave: String,
    val hora: String,
    val dia: String,
    val quien: String,
    val nombre: String,
    val cantidad: Int,
    val tipo: TipoHallazgo,
    val destino: DestinoHallazgo,
    val nota: String,
    val mapa: String? = null,
    val runas: List<RunaVista> = emptyList(),
    val raro: String? = null,
    val buscado: Boolean = false,
    val destacado: Boolean = false,
    val nuevo: Boolean = false,
    val itemId: Int = 0,
) {
    /** Cayó hoy. */
    val hoy: Boolean get() = dia == HOY

    companion object {
        /** El día de los de hoy ([dia]). */
        const val HOY = "Hoy"
    }
}

// ── Mapas ─────────────────────────────────────────────────────────────────────────────────────

enum class MetaMapa { EXP, ZENY, OBJETO, MEJORA }

/** Un monstruo del mapa al abrirlo (v1.257): su nivel y cómo es la pelea («3 golpes (4 s) · te quita 45 HP») o cuántos mata el grupo. */
@Immutable data class MonstruoDelMapa(val nombre: String, val nivel: Int?, val texto: String)

/** La EXP por hora de uno del grupo en ese mapa (v1.257). */
@Immutable data class ExpDeUno(val nombre: String, val valor: String, val fraccion: Float)

/** Lo que se ve al abrir un mapa (v1.257): antes solo había el valor del ranking y el botón. */
@Immutable data class DetalleMapa(
    /** Las casillas de «Por hora» (valor, rótulo): EXP base, EXP de clase (en grupo, los abates) y zeny. */
    val porHora: List<Pair<String, String>>,
    /** De dónde sale el zeny: «Zeny: 58 k de botín − 16 k de pociones (~120 por hora).». */
    val zeny: String? = null,
    /** En grupo, la EXP de cada uno. */
    val cadaUno: List<ExpDeUno> = emptyList(),
    val monstruos: List<MonstruoDelMapa> = emptyList(),
    /** En Materiales: los que caen por hora (nombre, «2,1 por hora»). */
    val materiales: List<Pair<String, String>> = emptyList(),
    /** El riesgo explicado: «Seguro: Arkan se cura solo entre peleas. 18 jugadores en el mapa.». */
    val riesgo: String,
)

@Immutable data class FilaMapa(
    val id: String, val nombre: String,
    /** El valor ya escrito («1,24 M», «210 k z»). */
    val valor: String,
    /** Para el largo de la barra. */
    val cifra: Double,
    val riesgo: Riesgo,
    val abates: String?,
    val aqui: Boolean,
    /** «Nv 18–25»: los niveles de sus monstruos (v1.257). */
    val niveles: String? = null,
    /** Sus monstruos principales: «Wolf · Smokie · Bigfoot» (v1.257). */
    val monstruos: String? = null,
    val detalle: DetalleMapa? = null,
    /** Es el mapa fijado (v1.257): el grupo se queda ahí hasta soltarlo. */
    val fijado: Boolean = false,
)

/**
 * Dónde cazan ahora (v1.257), arriba de Mapas: el mapa, por qué están ahí (el autopiloto, una misión, el pase, lo fijaste), lo que
 * rinde y qué hará el autopiloto. Antes había que comparar a ojo con la lista («● Están aquí») y el porqué estaba en Bot.
 */
@Immutable data class AhoraMapa(
    val mapa: String, val nombre: String,
    /** «LO ELIGE EL AUTOPILOTO», «POR UNA MISIÓN», «LO FIJASTE»… */
    val porQue: String,
    val riesgo: Riesgo?,
    /** (valor, unidad): «1,24 M» «EXP/h», «412» «abates/h». */
    val cifras: List<Pair<String, String>>,
    /** Lo de [cifras] es lo medido en el juego (true) o lo calculado por la app. */
    val medido: Boolean,
    /** Lo que hará el autopiloto con el mapa: «Se cambia solo a Cueva de Payon 1 en ~18 min.». */
    val siguiente: String? = null,
    val fijado: Boolean = false,
    /** De un acompañante que juega por su cuenta (v1.269): «Soltar» lo deja elegir a la app. */
    val propio: Boolean = false,
)

@Immutable data class VistaMapas(
    val paraQuien: String,
    val unidad: String,
    val filas: List<FilaMapa>,
    val calculando: Boolean = false,
    val vacio: String? = null,
    /** Calculado para el grupo (el icono de varios). */
    val grupo: Boolean = false,
    /** Se puede fijar el mapa (la principal o, v1.269, un acompañante que juega por su cuenta; no cada cuenta con el líder en el navegador). */
    val sePuedeFijar: Boolean = false,
    /** Es el mapa de un acompañante que juega por su cuenta (v1.269): lo elige la app para él, no el autopiloto del grupo. */
    val propio: Boolean = false,
)

enum class TipoObjeto(val texto: String) { REFINO("Refino"), CARTA("Carta"), EQUIPO("Equipo"), MATERIAL("Material") }

@Immutable data class ObjetoBuscable(val id: Int, val nombre: String, val tipo: TipoObjeto)
@Immutable data class Faltante(val id: Int, val nombre: String, val para: String, val tipo: TipoObjeto)

@Immutable data class FilaObjetoMapa(
    val mapa: String, val nombre: String,
    /** Cuántos caen por hora. */
    val porHora: Double,
    val riesgo: Riesgo,
    val loSueltan: String,
)

@Immutable data class VistaObjeto(
    val objeto: ObjetoBuscable,
    val paraQuien: String,
    val filas: List<FilaObjetoMapa>,
    val cerrados: String?,
    val calculando: Boolean = false,
)

// ── Ajustes › Seguridad (v1.267) ───────────────────────────────────────────────────────────────

/** Cómo están guardadas tus cuentas, la app y la llave de GitHub, y lo que el juego dijo de tus cuentas. */
@Immutable data class SeguridadVista(
    /** Las cuentas se guardan cifradas con el almacén de llaves del teléfono (false: ese almacén falla y van sin cifrar). */
    val cifradas: Boolean = true,
    /** La app instalada es una compilación de prueba, que se puede depurar con un cable (y así leer sus datos). */
    val depurable: Boolean = false,
    /** Qué es y qué puede la llave de GitHub (null: no hay). */
    val llave: String? = null,
    /** La llave puede más de lo que la app necesita, o no vence nunca. */
    val llaveConAviso: Boolean = false,
    /** Lo que el juego dijo de tus cuentas, lo último primero. */
    val alertas: List<AlertaVista> = emptyList(),
)

/** Una alerta de una cuenta: qué pasó, qué conviene hacer, cuándo («17/12 21:04») y si es grave (otro la usa o la frenaron). */
@Immutable data class AlertaVista(val titulo: String, val consejo: String, val cuando: String, val grave: Boolean)

// ── Cuentas ────────────────────────────────────────────────────────────────────────────────────

@Immutable data class CuentaVista(val clave: String, val nombre: String, val rol: String, val icono: String, val conectada: Boolean)
/** Un perfil de equipo: [detalle], cómo juegan («1 grupo de 4»), y [cuentas], cada una por su personaje (v1.377), con la que lleva cada grupo primero. */
@Immutable data class PerfilVista(val id: String, val nombre: String, val detalle: String, val enUso: Boolean, val cuentas: List<QuienVista> = emptyList())

/** Quién juegas a mano (con su «Volver al automático»). */
@Immutable data class AManoVista(val nombre: String, val ranura: Int?)

@Immutable data class VistaApp(
    /** La app tiene una conexión (o la está armando). */
    val activa: Boolean,
    val personajes: List<VistaPersonaje>,
    val pausados: Boolean,
    val registro: List<LineaVista>,
    val botApp: BotAppVista,
    val cuentas: List<CuentaVista>,
    val perfiles: List<PerfilVista>,
    val aMano: List<AManoVista> = emptyList(),
    val version: String = "",
    /** Por qué se detuvo la última vez (para la pantalla de conectar). */
    val motivoParada: String = "",
    /** Líder en el navegador: el nombre del líder (null = la principal va con la app). */
    val liderEnNavegador: String? = null,
    val actualizacion: ActualizacionVista = ActualizacionVista(),
    /** Lo que hace el grupo ahora (v1.250); null si no caza o cada uno caza por su cuenta. */
    val ahora: AhoraVista? = null,
    /** Ajustes › Seguridad (v1.267). */
    val seguridad: SeguridadVista = SeguridadVista(),
    /** Tus cuentas y tus grupos (v1.292; null sin cuentas guardadas). */
    val grupos: TusGruposVista? = null,
    /**
     * Lo que hace cada grupo y cada cuenta sola ahora (v1.369; Angel: «en la ventana principal saber qué hace cada grupo en específico, no solo
     * lo de 1 grupo»): por la clave de quien lo lleva (la líder del grupo o la que juega sola). [ahora] es el de la cuenta que lleva el
     * autopiloto, que también está aquí.
     */
    val ahoras: Map<String, AhoraVista> = emptyMap(),
    /**
     * Los hallazgos (v1.369), del más nuevo al más viejo: el equipo, las cartas y lo raro o útil que recogió cada uno. Con el grupo en dos teléfonos, en el que lo
     * lleva también los de los del otro (v1.387).
     */
    val hallazgos: List<HallazgoVista> = emptyList(),
    /** Los personajes del otro teléfono, si este lleva un grupo en dos (v1.386; Angel: «verlos también aquí … y poder activar o desactivar sus opciones»). */
    val deAlla: List<VistaPersonaje> = emptyList(),
    /** Las opciones generales de un grupo en dos teléfonos (v1.386); null si no va en dos. */
    val opcionesDeLosDos: OpcionesDeLosDos? = null,
    /** Las cuentas que la app conoce y no usa (v1.393): se ponen con un toque. */
    val sinUsar: List<CuentaSinUsarVista> = emptyList(),
) {
    /** Los de aquí y los del otro teléfono, estos detrás de los de su grupo: para lo que se ve de todos (la barra, Inicio, las fichas y la Guía de builds). */
    val todos: List<VistaPersonaje> = if (deAlla.isEmpty()) personajes else {
        val i = personajes.indexOfLast { it.grupo == deAlla[0].grupo }.let { if (it < 0) personajes.size else it + 1 }
        personajes.take(i) + deAlla + personajes.drop(i)
    }

    /** Pausaste a [p] (esté o no conectado): los de aquí, todos a la vez; los del otro teléfono, cada uno. */
    fun lePausaste(p: VistaPersonaje): Boolean = if (p.deAlla) p.pausado else pausados

    /** [p] está en pausa: conectado y sin cazar porque lo pausaste. */
    fun enPausa(p: VistaPersonaje): Boolean = p.conectado && lePausaste(p)
}

/**
 * Las opciones generales de un grupo en dos teléfonos (v1.386; Angel: «que al conectarlo así, las opciones del otro teléfono … se desabiliten y pueda modificar o usar
 * las configuraciones mías»): mandan las del que lleva el grupo. [lasPoneElOtro]: este sigue al otro y aquí no se cambian; [texto], qué decir de eso arriba de ellas.
 */
@Immutable data class OpcionesDeLosDos(val lasPoneElOtro: Boolean, val texto: String)

/** Una build para elegir en la lista «Elegir build». */
@Immutable data class OpcionBuild(
    val id: String?, val nombre: String, val detalle: String, val elegida: Boolean, val tiers: TiersVista? = null,
    /** De dónde sale (v1.385): oficial del juego o hecha para él. [rama]: su clase para filtrar ([RamaDeBuilds.id]). */
    val oficial: Boolean = false,
    val rama: String = "",
    /** Qué pasa al renacer, si hay algo que decir, y lo que dice la wiki de una oficial («La recomienda el juego», «Fácil»). */
    val nota: String = "",
    val datos: List<String> = emptyList(),
)

/**
 * «Builds que van juntas» de un grupo (v1.295, [roidle.nucleo.BuildsQueVanJuntas]): la build que le conviene a cada cuenta del grupo para
 * que se complementen en todos los mapas de su nivel. [filas], una por cuenta; [resumen], cómo rinden así (y con las de ahora); [cambian],
 * cuántas cuentas tendrían que cambiar de build; [faltan], las cuentas que no cuentan porque no están conectadas;
 * [calculando] mientras se calcula; [vacio], por qué no hay sugerencia. v1.296: las que elegiste tú quedan fijas; [tier], cómo queda el
 * grupo frente a lo mejor para sus clases; [sinFijar], lo que daría cambiar también las que elegiste (null si nada).
 */
@Immutable data class VistaBuildsJuntas(
    val filas: List<FilaBuildJunta> = emptyList(),
    val resumen: String = "",
    val cambian: Int = 0,
    val faltan: List<String> = emptyList(),
    val calculando: Boolean = false,
    val vacio: String? = null,
    val tier: String? = null,
    val sinFijar: String? = null,
)

/**
 * Una cuenta en «Builds que van juntas»: [sugerida] (su nombre) y [ahora] (la que sigue; null sin build); [cambia] si no son la misma;
 * [fija], la elegiste tú y no se cambia (v1.296).
 */
@Immutable data class FilaBuildJunta(val clave: String, val nombre: String, val clase: String, val sugerida: String, val sugeridaId: String,
                                     val ahora: String?, val cambia: Boolean, val fija: Boolean = false)

/**
 * «Elegir build» con su grupo (v1.296; Angel: «si selecciono la build de uno, en el otro personaje me aparezcan las mejores para hacer su
 * combinación»): cómo va cada build suya con las que siguen las demás de su grupo ([con]: «Bruma (Bardo AGI/DES) y Lumen (…)»), por id de
 * build. [sinContar]: las de su grupo que no cuentan (sin build o sin conectar). [calculando] mientras se calcula.
 */
@Immutable data class VistaConSuGrupo(val con: String = "", val opciones: Map<String, OpcionConSuGrupo> = emptyMap(),
                                      val sinContar: List<String> = emptyList(), val calculando: Boolean = false)

/** Una build en «Elegir build» con su grupo: [orden] (0 = la que mejor va), su [tier] (SSS a F) y [texto] («Suben un 25 % más lento»). */
@Immutable data class OpcionConSuGrupo(val orden: Int, val tier: String, val texto: String)

/** Un aviso que llega después de tocar (v1.386): lo que contestó el otro teléfono del grupo. [numero]: sube con cada uno, para mostrar también el que dice lo mismo. */
@Immutable data class AvisoTardio(val numero: Int, val texto: String)

/** Lo que dejó un intento de refino manual. */
@Immutable data class ResultadoRefino(val logrado: Boolean, val nuevo: Int, val texto: String)

/** Los datos guardados para conectar (la pantalla de conectar). */
@Immutable data class DatosDeConexion(val usuario: String, val contrasena: String, val personaje: String, val hayAcompanantes: Boolean)

/** Para entrar a una cuenta (v1.261): la guardada de cada uno en Cuentas, o una leída de lo copiado. [personaje] vacío = el primero. */
@Immutable data class CredencialVista(val usuario: String, val contrasena: String, val personaje: String = "")

/**
 * Una cuenta que la app conoce y no está en ella (v1.393): su [usuario] (la identifica), quién es, de dónde sale ([origen]: «creada con la app», «del
 * perfil «Noche»»; vacío, la guardaste al sacarla) y si se puede borrar desde ahí ([borrable]).
 */
@Immutable data class CuentaSinUsarVista(val usuario: String, val quien: QuienVista, val origen: String = "", val borrable: Boolean = false)

/** Cómo va «Crear personaje» de la pantalla de inicio (v1.256). */
enum class EstadoCreacion { NADA, CREANDO, LISTO, FALLO }

/**
 * «Crear personaje»: [paso] es lo que hace ahora (mientras crea); [nombre] y [ranura] (desde 0), el creado; [motivo], por qué no se
 * pudo (el texto del juego); [usuario], la cuenta. [yaEstaba] (v1.260): ese personaje ya estaba en la cuenta y no hizo falta crearlo.
 */
@Immutable data class CreacionVista(
    val estado: EstadoCreacion = EstadoCreacion.NADA,
    val paso: String = "",
    val nombre: String = "",
    val ranura: Int = -1,
    val motivo: String = "",
    val usuario: String = "",
    val yaEstaba: Boolean = false,
)

/** Lo elegido en «Crear personaje»: [peinado] de 1 a 29 y [color] de 0 a 8, como en el juego. */
@Immutable data class NuevoPersonajeVista(val nombre: String, val femenino: Boolean, val peinado: Int, val color: Int)

/**
 * Cómo va «Crear cuenta» (v1.259): [BORRADOR] los datos, todavía sin mandar (o el juego no la aceptó); [SIN_PERSONAJE] la cuenta ya
 * está en el juego y falta su personaje (no se pudo crear o la app se cerró antes); [CREANDO_PERSONAJE]; [LISTA] con su personaje y
 * puesta en la app.
 */
enum class EstadoCuentaNueva { BORRADOR, SIN_PERSONAJE, CREANDO_PERSONAJE, LISTA }

/**
 * La cuenta de «Crear cuenta»: los datos (inventados o escritos por ti) y cómo va. [id]: cuándo se inventó (la identifica). [paso]:
 * qué hace mientras crea el personaje. [aviso]: lo que dijo la página del juego al rechazarla o por qué no se creó el personaje
 * ([nombreEnUso]: porque el nombre ya era de otro). [destino]: dónde va a quedar (o quedó) en la app.
 */
@Immutable data class CuentaNuevaVista(
    val id: Long = 0L,
    val nombre: String = "",
    val telefono: String = "",
    val correo: String = "",
    val usuario: String = "",
    val contrasena: String = "",
    val femenino: Boolean = false,
    val personaje: String = "",
    val peinado: Int = 1,
    val color: Int = 0,
    val estado: EstadoCuentaNueva = EstadoCuentaNueva.BORRADOR,
    val paso: String = "",
    val aviso: String = "",
    val nombreEnUso: Boolean = false,
    val destino: String = "",
)

/**
 * Una cuenta que la app creó en el juego, con todos sus datos (Inicio › Cuentas creadas con la app). [personaje] vacío: todavía sin
 * personaje ([creando]: la app lo está creando ahora). [donde]: cómo la usa la app ahora («En la app · Grupo 1», «Sin usar»). [cuando]: el
 * día que se creó. Su clase y su nivel los da [ControlUi.quienEs] (v1.377).
 */
@Immutable data class CuentaCreadaVista(
    val id: Long,
    val usuario: String,
    val contrasena: String,
    val personaje: String,
    val nombre: String,
    val telefono: String,
    val correo: String,
    val cuando: String,
    val donde: String,
    val creando: Boolean = false,
)
