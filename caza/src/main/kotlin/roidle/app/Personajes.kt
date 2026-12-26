package roidle.app

import roidle.caza.Almacenes
import roidle.nucleo.Paso

/** El color de un personaje en el resumen: va bien, necesita algo o está detenido. */
enum class Semaforo { BIEN, ATENCION, DETENIDO }

data class AvisoDePersonaje(val nivel: Semaforo, val texto: String)

/** Qué caza el grupo de un acompañante (v1.264: también su Historia y sus misiones), en palabras. */
enum class DelGrupo(val suyo: String, val mayusculas: String) {
    EDEN("su curso del Eden", "EL CURSO"), PRUEBA("su prueba de clase", "LA PRUEBA DE CLASE"), HISTORIA("su Historia", "LA HISTORIA"),
    MISION("una misión suya", "LA MISIÓN"),
}

/**
 * Lo que caza el piloto de la principal para un acompañante («grupo:ranura:misión»): su ranura y qué es (su prueba de clase, una misión del
 * Marco de Classe; su curso del Eden; desde v1.264, un paso de su Historia o una de sus misiones). null si el piloto caza otra cosa.
 */
fun delGrupoEnElPiloto(actual: String?): Pair<Int, DelGrupo>? {
    if (actual == null || !actual.startsWith("grupo:")) return null
    val partes = actual.split(':', limit = 3)
    val ranura = partes.getOrNull(1)?.toIntOrNull() ?: return null
    val id = partes.getOrNull(2)
    if (id == roidle.nucleo.PilotoDeMisiones.HISTORIA) return ranura to DelGrupo.HISTORIA
    // De una cuenta del otro teléfono (v1.385), como la pide él.
    ConOtroTelefono.de(ranura)?.compartida?.let { c ->
        return ranura to when (c.cazas.firstOrNull { it.mision == id }?.que) {
            roidle.nucleo.CuentaCompartida.CazaPedida.Que.PRUEBA -> DelGrupo.PRUEBA
            roidle.nucleo.CuentaCompartida.CazaPedida.Que.HISTORIA -> DelGrupo.HISTORIA
            else -> DelGrupo.MISION
        }
    }
    val a = Acompanantes.de(ranura)
    val origen = a?.misiones?.misiones?.firstOrNull { it.id == id }?.origen
    return ranura to when {
        origen == "marco" -> DelGrupo.PRUEBA
        origen == "eden" -> DelGrupo.EDEN
        a?.cazasDelGrupo?.any { it.id == actual } == true -> DelGrupo.MISION
        else -> DelGrupo.EDEN
    }
}

/**
 * La misión de un acompañante que el piloto de la principal tiene en su cola («grupo:ranura:misión»: su curso del Eden, su prueba de clase
 * o, desde v1.264, lo que su piloto tiene para cazar: su misión o el paso de su Historia): de quién es y la misión (null si ya no está).
 * null si [id] no es del grupo o ese acompañante no está.
 */
fun misionDelGrupo(id: String?): Pair<Acompanante, roidle.nucleo.Mision?>? {
    if (id == null || !id.startsWith("grupo:")) return null
    val partes = id.split(':', limit = 3)
    val ranura = partes.getOrNull(1)?.toIntOrNull() ?: return null
    ConOtroTelefono.de(ranura)?.let { x ->
        val c = x.compartida?.cazas?.firstOrNull { it.mision == partes.getOrNull(2) }
        return x to c?.let { roidle.nucleo.MisionesDelGrupo.delOtroTelefono(ranura, it, x.quien()) }?.let { it.copy(nombre = it.nombre.removeSuffix(" (de ${x.quien()})")) }
    }
    val a = Acompanantes.de(ranura) ?: return null
    return a to (a.misiones?.misiones?.firstOrNull { it.id == partes.getOrNull(2) } ?: a.cazasDelGrupo.firstOrNull { it.id == id })
}

/**
 * El nombre para la pantalla de una misión de la cola del piloto (v1.216): la Historia, la de un acompañante con su dueño («Mazmorra de
 * Hielo (de SarenixX)») o la tuya. Antes, lo del grupo salía con su id («grupo:0:eden-eq-4-gelo»).
 */
fun nombreEnElPiloto(id: String, datos: roidle.nucleo.ListaDeMisiones): String = when {
    id == roidle.nucleo.PilotoDeMisiones.HISTORIA -> "Historia"
    id.startsWith("grupo:") -> misionDelGrupo(id)?.let { (a, m) -> "${m?.nombre ?: "Su misión"} (de ${a.quien()})" } ?: "Misión de otra de tus cuentas"
    else -> datos.misiones.firstOrNull { it.id == id }?.nombre ?: id
}

/**
 * Un personaje tuyo (la principal o un acompañante) leído igual para la pantalla: el resumen del grupo y la ficha de Estado, y las
 * tarjetas de BOT, lo usan sin saber cuál es. Solo lee: no cambia nada del personaje.
 */
abstract class Personaje {
    abstract val ranura: Int?
    abstract val nombre: String
    abstract fun parametro(n: String): Long?
    abstract val claseId: Int?
    abstract val paso: Paso
    abstract val botLigado: Boolean?
    abstract val mapa: String
    abstract val build: roidle.nucleo.Build?
    abstract val mochila: List<roidle.nucleo.EnMochila>
    abstract val conectadoDesde: Long
    abstract val expGanada: Double
    abstract val nivelInicial: Long?
    abstract val zenyInicial: Long?
    abstract val abatesSesion: Int?
    abstract val puntosAtributo: Int
    abstract val puntosHabilidad: Int
    abstract val faltas: List<roidle.nucleo.FaltaDelBot>
    abstract val skills: List<roidle.nucleo.SkillDelBot>
    abstract val pase: roidle.nucleo.EstadoDelPase?
    abstract val albumTexto: String
    abstract val misiones: roidle.nucleo.ListaDeMisiones?
    abstract val config: org.json.JSONObject?
    /** Lo que está haciendo fuera de la caza: «en la tienda», «con el Mestre», «en la Praça de EXP»… (vacío = nada). */
    abstract val ocupacion: String
    /** Por qué se detuvo (vacío si no). */
    abstract val motivo: String
    abstract fun rendimiento(): roidle.nucleo.Rendimiento?
    abstract fun esApoyoPuro(): Boolean
    abstract fun sePuedeVender(o: roidle.nucleo.EnMochila): Boolean
    /** Por qué lo guarda (null = lo vende; v1.265, para su mochila). */
    abstract fun motivoParaGuardar(o: roidle.nucleo.EnMochila): String?
    abstract fun pausadoPorTi(c: Almacenes): Boolean
    abstract fun buildPorTi(c: Almacenes): Boolean
    /** Elegiste tú «No seguir build» (repartes tú): no es un aviso de «sin build». */
    abstract fun sinBuildPorTi(c: Almacenes): Boolean

    val clave: String get() = ranura?.let { "a$it" } ?: "p"
    /** Su lugar entre tus cuentas (v1.292, [roidle.nucleo.TusGrupos]): 0 la que lleva el autopiloto, del 1 al 5 las demás (su ranura más uno). */
    val lugar: Int get() = ranura?.plus(1) ?: 0
    /** Su nombre o, sin él todavía, «Cuenta N» por su lugar (v1.292: antes «Principal» la del lugar 0). */
    val quien: String get() = nombre.ifBlank { "Cuenta ${lugar + 1}" }
    val nivel: Long? get() = parametro("Nivel base")
    val nivelClase: Long? get() = parametro("Nivel de clase")
    val claseNombre: String? get() = claseId?.let { Registro.claseNombre(it) }
    /** Renacido (v1.188): su EXP de base sigue la curva de la transclase. */
    val esTrans: Boolean get() = claseId?.let { roidle.nucleo.Trascendidas.CLASES.containsKey(it) } == true
    val cazando: Boolean get() = paso == Paso.CAZANDO

    /** Horas desde que entró a cazar (0 si aún no). */
    fun horasConectado(): Double = if (conectadoDesde > 0) (System.currentTimeMillis() - conectadoDesde) / 3_600_000.0 else 0.0

    /**
     * EXP base por hora y si es real: la ganada de verdad desde que entró (con 10 min o más, con lo que pasa en la tienda, las
     * praças y los viajes); si no, cazando con el grupo, la parte que le toca (v1.266, [Autopiloto.expEnGrupo]: con la EXP repartida, la
     * misma para todos, también para el que solo apoya); si no, la que calcula el motor cazando solo en su mapa (null si no hay ninguna).
     */
    fun expHora(): Pair<Double, Boolean>? {
        val h = horasConectado()
        if (h >= 10 / 60.0 && expGanada > 0) return expGanada / h to true
        expDelGrupo()?.let { return it to false }
        val r = if (esApoyoPuro()) null else rendimiento()
        return r?.expHora?.takeIf { it > 0 }?.let { it to false }
    }

    /** Su parte de la EXP del grupo cazando juntos en su mapa (v1.266; null si no caza con el grupo). */
    private fun expDelGrupo(): Double? = if (cazando) Autopiloto.expEnGrupo(nombre, mapa) else null

    /**
     * EXP de clase por hora: la calculada, ajustada con lo real de la base cuando lo hay o con su parte del grupo (v1.266); un apoyo puro, solo
     * con una de esas dos.
     */
    fun expClaseHora(): Double? {
        val r = rendimiento() ?: return null
        val base = expHora()
        val ajustada = base != null && (base.second || expDelGrupo() != null)
        // Quien solo apoya no pelea: el cálculo de caza no dice cuánta EXP gana (sin lo real o su parte del grupo, no se adivina).
        if (esApoyoPuro() && !ajustada) return null
        val f = if (ajustada && r.expHora > 0) base!!.first / r.expHora else 1.0
        return (r.expClaseHora * f).takeIf { it > 0 }
    }

    /** Cuánto le falta para el siguiente nivel ([base] o de clase) y en cuánto tiempo a su ritmo (null si no se sabe). */
    fun faltaNivel(base: Boolean): Pair<Long, Double?>? {
        val exp = parametro(if (base) "EXP base" else "EXP de clase") ?: return null
        val meta = parametro(if (base) "EXP base siguiente" else "EXP de clase siguiente")?.takeIf { it > 0 }
            ?: if (base) nivel?.toInt()?.let { Registro.datos.curvaDe(esTrans).getOrNull(it) }?.takeIf { it > 0 } else null
        meta ?: return null
        val falta = (meta - exp).coerceAtLeast(0L)
        val porHora = if (base) expHora()?.first else expClaseHora()
        return falta to porHora?.takeIf { it > 0 }?.let { falta / it }
    }

    /** Las pociones de HP que bebe su bot (las de su config; si no dice, la Roja) y cuántas lleva. */
    fun pocionesHp(): Int {
        val hp = config?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty()
        val ids = hp.filter { it < 9_000_000 }.ifEmpty { listOf(501) }
        val cuentan = (hp + ids).toSet()
        return mochila.filter { it.itemId in cuentan }.sumOf { it.cantidad }
    }

    /** Para cuántas horas le alcanzan las pociones a lo que gasta en su mapa (null si casi no gasta). */
    fun horasDePociones(): Double? {
        // Quien solo apoya no pelea: el cálculo de caza no dice cuánto bebe.
        if (esApoyoPuro()) return null
        val porHora = rendimiento()?.pocionesHora?.takeIf { it >= 0.5 } ?: return null
        return pocionesHp() / porHora
    }

    /** Los cursos del Eden en curso y los listos para entregar. */
    fun eden(): Pair<List<roidle.nucleo.Mision>, List<roidle.nucleo.Mision>> {
        val l = misiones?.misiones.orEmpty().filter { it.origen == "eden" }
        return l.filter { it.aceptada && !it.lista } to l.filter { it.lista }
    }

    /** En qué va su cambio de clase (vacío si nada). */
    fun textoClase(): String = Registro.cambioDeClase[nombre.lowercase()].orEmpty()

    /** Lo que hace ahora, en pocas palabras, y su color. */
    fun actividad(): Pair<String, Semaforo> = when {
        paso == Paso.DETENIDO -> (if (motivo.isNotBlank()) "Detenido: $motivo" else "Sin conectar") to Semaforo.DETENIDO
        paso != Paso.CAZANDO -> paso.texto to Semaforo.ATENCION
        ocupacion == "muerta" -> "Muerto: esperando revivir" to Semaforo.DETENIDO
        ocupacion.isNotBlank() -> ocupacion.replaceFirstChar { it.uppercase() } to Semaforo.BIEN
        botLigado == false -> "Bot apagado" to Semaforo.ATENCION
        else -> "Cazando" + (mapa.ifBlank { null }?.let { " · " + (Registro.datos.mapas[roidle.nucleo.Lugar.base(it)]?.nombre ?: it) } ?: "") + paraQue() to Semaforo.BIEN
    }

    /**
     * Si caza para un curso del Eden, su prueba de clase, su Historia o una misión (lo que lleva el piloto de la principal): « · su curso
     * del Eden».
     */
    private fun paraQue(): String {
        // Sin la principal cazando en la app (desconectada, a mano o líder en el navegador) el piloto no lleva a nadie.
        if (Registro.paso != Paso.CAZANDO || Caza.ranurasIndividuales != null) return ""
        val actual = Registro.pilotoMision ?: return ""
        return when {
            actual.startsWith("grupo:") -> delGrupoEnElPiloto(actual)?.takeIf { it.first == ranura }?.let { " · ${it.second.suyo}" } ?: ""
            ranura == null -> if (misiones?.misiones?.firstOrNull { it.id == actual }?.origen == "eden") " · su curso del Eden" else " · una misión"
            else -> ""
        }
    }

    /** Lo que necesita atención, lo más grave primero (vacío si va bien). */
    fun avisos(c: Almacenes): List<AvisoDePersonaje> {
        val l = ArrayList<AvisoDePersonaje>()
        val (act, sem) = actividad()
        if (sem == Semaforo.DETENIDO) l += AvisoDePersonaje(Semaforo.DETENIDO, act)
        if (!cazando) return l
        if (botLigado == false && ocupacion.isBlank()) l += AvisoDePersonaje(Semaforo.ATENCION, if (pausadoPorTi(c)) "Bot apagado por ti" else "Bot apagado")
        val clase = textoClase()
        val sinBuildAPropósito = build == null && sinBuildPorTi(c)
        if (build == null && !sinBuildAPropósito) l += AvisoDePersonaje(Semaforo.ATENCION, if (clase.contains("elige su build")) clase else "Sin build: elígela en BOT")
        else if (clase.contains("confirma su build")) l += AvisoDePersonaje(Semaforo.ATENCION, clase)
        val porHora = if (esApoyoPuro()) 0.0 else rendimiento()?.pocionesHora ?: 0.0
        val quedan = pocionesHp()
        if (mochila.isNotEmpty() && porHora >= 1) {
            if (quedan == 0) l += AvisoDePersonaje(Semaforo.ATENCION, "Sin pociones de HP")
            else if (quedan < maxOf(8, (porHora / 3).toInt())) l += AvisoDePersonaje(Semaforo.ATENCION, "Pocas pociones: $quedan (≈ ${(quedan / porHora * 60).toInt()} min)")
        }
        val peso = parametro("Peso"); val pm = parametro("Peso máximo")
        if (peso != null && pm != null && pm > 0 && peso * 100 / pm >= 80) l += AvisoDePersonaje(Semaforo.ATENCION, "Peso ${peso * 100 / pm} %: no regenera y casi no carga")
        if (faltas.isNotEmpty()) l += AvisoDePersonaje(Semaforo.ATENCION, "Le falta: " + Registro.textoFaltas(faltas, skills).joinToString("; "))
        if (build == null && !sinBuildAPropósito && puntosAtributo + puntosHabilidad > 0) l += AvisoDePersonaje(Semaforo.ATENCION, "Puntos sin repartir: $puntosAtributo de atributo, $puntosHabilidad de habilidad")
        return l.sortedByDescending { it.nivel.ordinal }
    }

    fun semaforo(c: Almacenes): Semaforo = (listOf(actividad().second) + avisos(c).map { it.nivel }).maxBy { it.ordinal }
}

/** La cuenta del lugar 0, la que lleva el autopiloto (lo que ve el Registro; v1.292: ya no «la principal», la elige la app con tus grupos). */
class PersonajePrincipal(private val c: Almacenes) : Personaje() {
    override val ranura: Int? get() = null
    override val nombre: String get() = Registro.nombrePersonaje.ifBlank { Registro.ficha.substringBefore(" · ") }
    override fun parametro(n: String) = Registro.parametro(n)
    override val claseId get() = Registro.clase
    override val paso get() = Registro.paso
    override val botLigado get() = Registro.bot?.ligado
    override val mapa get() = Registro.mapaActual
    override val build get() = Preferencias.build(c, Registro.nombrePersonaje)?.let { id -> Registro.datos.builds.firstOrNull { it.id == id } }?.paraClase(Registro.clase) ?: Autopiloto.build
    override val mochila get() = Registro.mochila
    override val conectadoDesde get() = Registro.conectadoDesde
    override val expGanada get() = Registro.expGanada
    override val nivelInicial get() = Registro.nivelInicial
    override val zenyInicial get() = Registro.zenyInicial
    override val abatesSesion get() = Registro.abatesSesion
    override val puntosAtributo get() = Registro.puntosAtributo
    override val puntosHabilidad get() = Registro.puntosHabilidad
    override val faltas get() = Registro.faltas
    override val skills get() = Registro.skills
    override val pase get() = Registro.pase
    override val albumTexto get() = Registro.albumTexto
    override val misiones get() = Registro.misiones
    override val config get() = Registro.config
    override val ocupacion get() = Registro.mandadoTexto
    override val motivo get() = Registro.motivoDeParada
    override fun rendimiento() = try { Registro.rendimientoActual() } catch (e: Exception) { null }
    override fun esApoyoPuro() = Autopiloto.roles[Registro.nombrePersonaje]?.rol == roidle.nucleo.Rol.APOYO
    override fun sePuedeVender(o: roidle.nucleo.EnMochila) = Registro.sePuedeVender(o)
    override fun motivoParaGuardar(o: roidle.nucleo.EnMochila) = Registro.motivoParaGuardar(o)
    override fun pausadoPorTi(c: Almacenes) = Preferencias.pausado(c, Registro.nombrePersonaje)
    override fun buildPorTi(c: Almacenes) = Preferencias.buildElegidaPorTi(c, Registro.nombrePersonaje)
    override fun sinBuildPorTi(c: Almacenes) = Preferencias.sinBuildPorTi(c, Registro.nombrePersonaje)
}

/** Una de las demás cuentas (las del lugar 1 al 5). */
class PersonajeAcompanante(val a: Acompanante) : Personaje() {
    override val ranura: Int? get() = a.ranura
    override val nombre get() = a.nombre
    override fun parametro(n: String) = a.parametro(n)
    override val claseId get() = a.claseId
    override val paso get() = a.paso
    override val botLigado get() = a.botLigado
    override val mapa get() = a.mapa
    override val build get() = a.build
    override val mochila get() = a.mochila
    override val conectadoDesde get() = a.conectadoDesde
    override val expGanada get() = a.expGanada
    override val nivelInicial get() = a.nivelInicial
    override val zenyInicial get() = a.zenyInicial
    override val abatesSesion get() = a.abatesSesion
    override val puntosAtributo get() = a.puntosAtributo
    override val puntosHabilidad get() = a.puntosHabilidad
    override val faltas get() = a.faltas
    override val skills get() = a.skills
    override val pase get() = a.pase
    override val albumTexto get() = a.albumTexto
    override val misiones get() = a.misiones
    override val config get() = a.config
    override val ocupacion get() = a.ocupacion
    override val motivo get() = a.motivo
    override fun rendimiento() = try { a.rendimiento(Registro.datos) } catch (e: Exception) { null }
    override fun esApoyoPuro() = a.esApoyoPuro()
    override fun sePuedeVender(o: roidle.nucleo.EnMochila) = a.sePuedeVender(o)
    override fun motivoParaGuardar(o: roidle.nucleo.EnMochila) = a.motivoParaGuardar(o)
    override fun pausadoPorTi(c: Almacenes) = Preferencias.pausado(c, a.nombre)
    override fun buildPorTi(c: Almacenes) = a.nombre.isNotBlank() && Preferencias.buildElegidaPorTi(c, a.nombre)
    override fun sinBuildPorTi(c: Almacenes) = Preferencias.sinBuildPorTi(c, a.nombre)
}

/** Tiempo corto para la pantalla: «35 min», «2 h 10 min», «más de 2 días». */
fun tiempoCorto(horas: Double): String = when {
    !horas.isFinite() || horas < 0 -> "—"
    horas < 1 / 60.0 -> "menos de 1 min"
    horas < 1 -> "${(horas * 60).toInt()} min"
    horas < 48 -> "${horas.toInt()} h" + ((horas * 60).toInt() % 60).let { if (it > 0) " $it min" else "" }
    else -> "más de ${(horas / 24).toInt()} días"
}
