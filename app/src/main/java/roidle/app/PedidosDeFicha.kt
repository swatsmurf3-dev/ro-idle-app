package roidle.app

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject
import roidle.app.ui.AccionAviso
import roidle.app.ui.BotJuegoVista
import roidle.app.ui.CambioBot
import roidle.app.ui.VistaPersonaje
import roidle.nucleo.MandoDelGrupo

/*
 * Lo que va y viene entre los dos teléfonos de un grupo para manejarlos desde el que lo lleva (v1.386, [roidle.nucleo.MandoDelGrupo]): la ficha de cada personaje,
 * tal como la arma su app, y lo que se toca en ella. Aquí se escribe y se lee; de llevarlo se encarga la caza.
 */

/** Con lo que no conoce la otra app (una versión más nueva o más vieja) se sigue: lo que sobra se deja pasar y lo que falta queda como si no estuviera. */
private val JSON = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = true; allowSpecialFloatingPointValues = true; classDiscriminator = "que" }

/** La ficha de un personaje para el otro teléfono: una parte por cada cosa que muestra, para mandar solo las que cambian. */
object FichaEntreTelefonos {
    fun escribir(v: VistaPersonaje): MandoDelGrupo.Ficha =
        MandoDelGrupo.Ficha(v.nombre, JSON.encodeToJsonElement(VistaPersonaje.serializer(), v).jsonObject.mapValues { it.value.toString() })

    /** Null si la mandó una app que ya no arma la ficha igual: hay que actualizar una de las dos. */
    fun leer(f: MandoDelGrupo.Ficha): VistaPersonaje? = try {
        JSON.decodeFromJsonElement(VistaPersonaje.serializer(), JsonObject(f.partes.mapValues { JSON.parseToJsonElement(it.value) }))
    } catch (e: IllegalArgumentException) { null }
}

/**
 * Lo que se toca en la ficha de un personaje del otro teléfono. Es lo mismo que se puede tocar en la de uno de aquí, menos lo que es de cada teléfono: conectar y
 * desconectar, los datos de las cuentas, jugar a mano, «Ver en vivo» y los cupones. El otro teléfono lo comprueba con lo que él ve antes de hacerlo.
 */
@Serializable
sealed interface PedidoDeFicha {
    /** Un interruptor suyo de «Lo que hace solo». */
    @Serializable @SerialName("solo") data class Solo(val parte: String, val hacer: Boolean) : PedidoDeFicha
    /** «Solo apoyo». */
    @Serializable @SerialName("apoyo") data class Apoyo(val si: Boolean) : PedidoDeFicha
    /** A quién sigue cuando solo apoya (v1.392, [roidle.nucleo.AQuienSigue.clave]). */
    @Serializable @SerialName("sigue") data class Sigue(val a: String) : PedidoDeFicha
    /** La build que sigue; null, ninguna. */
    @Serializable @SerialName("build") data class Build(val id: String?) : PedidoDeFicha
    /** Pausar o reanudar su piloto de misiones. */
    @Serializable @SerialName("piloto") data class Piloto(val pausar: Boolean) : PedidoDeFicha
    /** Poner o quitar una misión de su piloto. */
    @Serializable @SerialName("mision") data class Mision(val id: String, val hacer: Boolean) : PedidoDeFicha
    @Serializable @SerialName("entregar") data class Entregar(val id: String) : PedidoDeFicha
    /** El botón de su aviso. */
    @Serializable @SerialName("aviso") data class Aviso(val accion: AccionAviso) : PedidoDeFicha
    /** Un intento de refino de la pieza [item] que lleva en [indice] con +[refino]: si allá ya es otra, no se hace. */
    @Serializable @SerialName("refinar") data class Refinar(val indice: Int, val item: Int, val refino: Int) : PedidoDeFicha
    /** «Refina sola hasta». */
    @Serializable @SerialName("limite") data class Limite(val indice: Int, val item: Int, val limite: Int) : PedidoDeFicha
    /** «Comprar y poner» la mejor opción de la fila [fila] de su equipo, si sigue siendo [item]. */
    @Serializable @SerialName("poner") data class Poner(val fila: String, val item: Int) : PedidoDeFicha
    @Serializable @SerialName("municion") data object Municion : PedidoDeFicha
    /** Los cambios de su bot del juego, todos juntos con «Guardar en el juego». */
    @Serializable @SerialName("bot") data class Bot(val cambios: CambiosDelBot) : PedidoDeFicha
    /** Volver a la config de la primera conexión. */
    @Serializable @SerialName("botOriginal") data object BotOriginal : PedidoDeFicha
    /** Apagar o encender su bot («Pausar todo» en el que lleva el grupo). */
    @Serializable @SerialName("pausar") data class Pausar(val si: Boolean) : PedidoDeFicha

    /** Lo que se hizo, para el Registro, cuando lo que se toca no dice nada en la pantalla. */
    fun enPalabras(v: VistaPersonaje): String {
        fun pieza(indice: Int) = v.equipo.firstOrNull { it.indice == indice }?.nombre ?: "su pieza"
        return when (this) {
            is Refinar -> "intenta +${refino + 1} en ${pieza(indice)}."
            is Limite -> "refina sola hasta +$limite: ${pieza(indice)}."
            is Solo -> "«${roidle.nucleo.LoQueHaceCadaUno.texto(parte)}» ${if (hacer) "encendido" else "apagado"}."
            is Apoyo -> "«Solo apoyo» ${if (si) "encendido" else "apagado"}."
            else -> "hecho."
        }
    }

    companion object {
        /** Qué se pide y con qué datos, para [Caza.pedirAlOtroTelefono]. */
        fun escribir(p: PedidoDeFicha): Pair<String, JSONObject> {
            val o = JSON.encodeToJsonElement(serializer(), p).jsonObject
            return o.getValue("que").jsonPrimitive.content to JSONObject(o.toString())
        }

        /** Null si es de una app más nueva, que pide algo que esta no conoce. */
        fun leer(p: MandoDelGrupo.Pedido): PedidoDeFicha? = try { JSON.decodeFromString(serializer(), p.datos.toString()) }
            catch (e: SerializationException) { null } catch (e: IllegalArgumentException) { null }
    }
}

/**
 * Lo que se cambió en el bot del juego de un personaje del otro teléfono, sin guardar todavía. Va lo que se eligió y no «una más» o «una menos»: así, aunque su
 * config cambie mientras tanto, queda lo que se veía en la pantalla.
 */
@Serializable
data class CambiosDelBot(
    val modo: Int? = null,
    val umbralHp: Int? = null,
    val umbralSp: Int? = null,
    /** La rotación entera, en orden. */
    val skills: List<Int>? = null,
    val recoger: Boolean? = null,
    val radio: Int? = null,
    /** Las pociones tocadas: si las bebe. */
    val pocionesHp: Map<Int, Boolean> = emptyMap(),
    val pocionesSp: Map<Int, Boolean> = emptyMap(),
    /** Los monstruos tocados: si los ignora. */
    val evitar: Map<String, Boolean> = emptyMap(),
) {
    /** Estos y [cambio], que se tocó en [vista] (la que ya se ve con estos). */
    fun con(vista: BotJuegoVista, cambio: CambioBot): CambiosDelBot = when (cambio) {
        is CambioBot.Ataque -> copy(modo = cambio.modo)
        is CambioBot.Umbral -> if (cambio.sp) copy(umbralSp = cambio.pct) else copy(umbralHp = cambio.pct)
        is CambioBot.Pocion -> {
            val bebe = (if (cambio.sp) vista.pocionesSp else vista.pocionesHp).firstOrNull { it.id == cambio.id }?.elegida ?: false
            if (cambio.sp) copy(pocionesSp = pocionesSp + (cambio.id to !bebe)) else copy(pocionesHp = pocionesHp + (cambio.id to !bebe))
        }
        is CambioBot.QuitarSkill -> copy(skills = vista.skills.map { it.id } - cambio.id)
        is CambioBot.PonerSkill -> copy(skills = (vista.skills.map { it.id } + cambio.id).distinct())
        is CambioBot.Recoger -> copy(recoger = cambio.si)
        is CambioBot.Radio -> copy(radio = cambio.radio.coerceIn(1, 20))
        is CambioBot.Evitar -> copy(evitar = evitar + (cambio.especie to !(vista.monstruos.firstOrNull { it.especie == cambio.especie }?.evitado ?: false)))
    }

    /** [base] como se ve con estos cambios. */
    fun sobre(base: BotJuegoVista): BotJuegoVista {
        val sabe = base.skills + base.disponibles
        val rotacion = skills?.mapNotNull { id -> sabe.firstOrNull { it.id == id } } ?: base.skills
        val nueva = base.copy(
            modoAtaque = modo ?: base.modoAtaque, umbralHp = umbralHp ?: base.umbralHp, umbralSp = umbralSp ?: base.umbralSp,
            skills = rotacion, disponibles = if (skills == null) base.disponibles else sabe.filter { it !in rotacion },
            recoger = recoger ?: base.recoger, radio = radio ?: base.radio,
            pocionesHp = base.pocionesHp.map { it.copy(elegida = pocionesHp[it.id] ?: it.elegida) },
            pocionesSp = base.pocionesSp.map { it.copy(elegida = pocionesSp[it.id] ?: it.elegida) },
            monstruos = base.monstruos.map { it.copy(evitado = evitar[it.especie] ?: it.evitado) },
        )
        // El orden de las que sabe no cuenta: lo que cambia es la rotación.
        return nueva.copy(cambiado = nueva.copy(disponibles = base.disponibles) != base)
    }
}
