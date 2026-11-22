package roidle.app

import roidle.nucleo.Evento
import roidle.nucleo.Paso

/**
 * La segunda cuenta del grupo: entra junto con la principal, acepta su grupo, va a donde caza el líder
 * y deja cazar al bot del servidor. Lo que pasa se anota en el Registro con su nombre delante.
 */
object Acompanante {
    @Volatile var paso: Paso = Paso.DETENIDO
    @Volatile var nombre: String = ""
    @Volatile var mapa: String = ""
    @Volatile var nivel: Long? = null
    @Volatile var hp: Long? = null
    @Volatile var hpMax: Long? = null
    @Volatile var botLigado: Boolean? = null
    @Volatile var motivo: String = ""
    @Volatile var grupo: roidle.nucleo.EstadoDeGrupo? = null
    @Volatile var claseId: Int? = null
    @Volatile var atributos: roidle.nucleo.Atributos? = null
    @Volatile var config: org.json.JSONObject? = null
    @Volatile var skills: List<roidle.nucleo.SkillDelBot> = emptyList()
    @Volatile var mochila: List<roidle.nucleo.EnMochila> = emptyList()
    private val parametros = java.util.concurrent.ConcurrentHashMap<String, Long>()
    /** Lo último que la app decidió para él (para mostrarlo). */
    @Volatile var rol: roidle.nucleo.DecisorDeRoles.Asignacion? = null
    @Volatile var planTexto: String = ""
    /** La build que sigue (la suya, guardada con su nombre). */
    @Volatile var build: roidle.nucleo.Build? = null

    fun reiniciar() {
        paso = Paso.DETENIDO; nombre = ""; mapa = ""; nivel = null; hp = null; hpMax = null; botLigado = null; motivo = ""; grupo = null
        claseId = null; atributos = null; config = null; skills = emptyList(); mochila = emptyList(); parametros.clear(); rol = null; planTexto = ""; build = null
    }

    /** Sus números de combate, como los de la principal (con maestrías y buffs que usa su bot). */
    fun luchador(datos: roidle.nucleo.DatosDelJuego): roidle.nucleo.Luchador? {
        val n = nivel?.toInt() ?: return null
        val a = atributos ?: return null
        val h = hpMax?.toInt() ?: return null
        val base = roidle.nucleo.Luchador.armar(n, a, h, HashMap(parametros), mochila, datos)
        return roidle.nucleo.Maestrias.aplicar(base, skills.associate { it.id to it.nivel }, roidle.nucleo.Maestrias.queUsaElBot(config))
    }

    fun habilidades(datos: roidle.nucleo.DatosDelJuego): List<roidle.nucleo.HabilidadOfensiva> =
        skills.filter { it.nivel > 0 && it.sirveParaAtacar }.mapNotNull { datos.habilidad(it.id, it.nivel, it.nombre, it.clave) }

    fun spMax(): Int = parametros["SP máximo"]?.toInt() ?: 0
    fun parametro(n: String): Long? = parametros[n]

    /** ¿Necesita ir a la tienda? Mochila al 70 % o casi sin pociones de HP mientras las usa. */
    fun necesitaTienda(): String? {
        val p = parametros["Peso"]; val pm = parametros["Peso máximo"]
        if (p != null && pm != null && pm > 0 && p * 100 / pm >= 70) return "mochila al ${p * 100 / pm}%"
        val hp = config?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty().filter { it < 9_000_000 }
        if (hp.isEmpty()) return null
        val quedan = mochila.filter { it.itemId in hp }.sumOf { it.cantidad }
        return if (quedan < 8 && mochila.isNotEmpty()) "le quedan $quedan pociones" else null
    }

    private fun quien() = nombre.ifBlank { "acompañante" }

    fun aplicar(e: Evento) {
        when (e) {
            is Evento.Linea -> if (!e.texto.startsWith("Del mapa llegaron")) Registro.anotar("[${quien()}] ${e.texto}")
            is Evento.CambioDePaso -> paso = e.paso
            is Evento.Ficha -> with(e.personaje) { this@Acompanante.nombre = nombre; claseId = clase; atributos = roidle.nucleo.Atributos(str, agi, vit, int, dex, luk) }
            is Evento.Puntos -> e.atributos?.let { atributos = it }
            is Evento.Mochila -> mochila = e.objetos
            is Evento.MapaActual -> mapa = e.mapa
            is Evento.Parametro -> { parametros[e.nombre] = e.valor; when (e.nombre) { "Nivel base" -> nivel = e.valor; "HP" -> hp = e.valor; "HP máximo" -> hpMax = e.valor } }
            is Evento.Bot -> { e.estado.ligado?.let { botLigado = it }; e.estado.config?.let { config = it }; e.estado.skills?.let { skills = it } }
            is Evento.Grupo -> grupo = e.estado
            is Evento.Detenida -> { motivo = e.motivo; Registro.anotar("[${quien()}] Detenida: ${e.motivo}") }
            is Evento.Muerte -> Registro.anotar("[${quien()}] murió en ${e.mapa}.")
            else -> Unit
        }
        Registro.avisarPantalla()
    }

    fun resumen(): String = when {
        paso == Paso.DETENIDO -> if (motivo.isNotEmpty()) "Detenido: $motivo" else "Sin conectar"
        paso != Paso.CAZANDO -> paso.texto
        else -> listOfNotNull(nombre.ifBlank { null }, nivel?.let { "Nv $it" }, mapa.ifBlank { null },
            if (hp != null && hpMax != null) "HP $hp/$hpMax" else null, when (botLigado) { true -> "bot encendido"; false -> "bot apagado"; null -> null }).joinToString(" · ")
    }
}
