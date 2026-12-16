package roidle.nucleo

/**
 * Un personaje para crear desde la app (v1.256), como en la pantalla «Crear personaje» del juego: siempre humano y Principiante.
 * [sexo]: 0 = femenino, 1 = masculino (los códigos del juego). [peinado] de 1 a 29 y [colorDePelo] de 0 a 8 (los de los humanos).
 */
data class NuevoPersonaje(
    val nombre: String,
    val sexo: Int = CrearPersonaje.MASCULINO,
    val peinado: Int = 1,
    val colorDePelo: Int = 0,
)

/**
 * Lo del juego para crear un personaje (`Online.js`, 16-dic-2026): las reglas del nombre que revisa el cliente antes de mandarlo
 * (`normalizarNomeDoPersonagem` y `recusaDoNomeNoCliente`), los espacios de la cuenta (`vagasDaConta`, `podeCriarNaVaga`) y lo que
 * dice cada rechazo del servidor (`textoDaRecusaDeCriacao`), con los textos oficiales del juego en español.
 */
object CrearPersonaje {
    const val FEMENINO = 0
    const val MASCULINO = 1

    /** La raza humana (`W5.HUMAN`): se crea como Principiante. La Doram (4218) la app todavía no la sabe llevar. */
    const val HUMANO = 0
    val PEINADOS = 1..29
    val COLORES = 0..8

    /** Lo que el juego espera la respuesta antes de decir que el servidor tardó (`_Te`, 20 s). */
    const val ESPERA_MS = 20_000L

    // Los textos oficiales del juego en español (i18n/es). El de 4 a 23 caracteres no tiene traducción oficial.
    const val LARGO = "El nombre del personaje debe tener de 4 a 23 caracteres."
    const val ESPACIOS = "El nombre no puede tener espacios."
    const val BYTES = "Nombre demasiado largo: las letras con tilde ocupan más espacio."
    const val NO_PERMITIDO = "Este nombre no está permitido. Usa solo letras, números y _ - . entre ellas. Los nombres con términos " +
        "del equipo (GM, ADM...), nombres del equipo o símbolos como [ ] están reservados."
    const val EN_USO = "Este nombre ya está en uso."
    const val ESPACIO_BLOQUEADO = "Espacio bloqueado. Desbloquéalo con \"+1 Espacio de personaje\" en la RO Shop, dentro del juego."
    const val MAS_TARDE = "No se pudo crear ahora. Inténtalo de nuevo en unos segundos."
    const val TARDO = "El servidor tardó en responder. Inténtalo de nuevo."

    /** Lo que el juego quita al principio y al final del nombre, y junta en un solo espacio adentro (`xTe`). */
    private const val APARADOS = "­ \u001a\t\n\r "

    /** Lo que el juego cuenta como espacio (`GP = /[\s᠎​]/`). */
    private fun esEspacio(c: Char) = c.isWhitespace() || c == ' ' || c == '﻿' || c == '᠎' || c == '​'

    /** El nombre como lo manda el juego: sin espacios a los lados y con los de adentro juntados en uno. */
    fun normalizar(texto: String): String {
        val partes = ArrayList<String>()
        val actual = StringBuilder()
        for (c in texto) {
            if (c in APARADOS) {
                if (actual.isNotEmpty()) { partes += actual.toString(); actual.clear() }
            } else actual.append(c)
        }
        if (actual.isNotEmpty()) partes += actual.toString()
        return partes.joinToString(" ")
    }

    /** Lo que ocupa el nombre en el paquete (UTF-8, como el juego): caben 23. */
    fun bytes(nombre: String): Int = nombre.toByteArray(Charsets.UTF_8).size

    /**
     * Null si el nombre sirve; si no, por qué. Primero lo que revisa el juego antes de mandarlo (largo, bytes y espacios) y después
     * los caracteres que el servidor rechaza con su texto (solo letras, números y _ - . entre ellas).
     */
    fun rechazo(nombre: String): String? {
        if (nombre.length < 4 || nombre.length > 23) return LARGO
        if (bytes(nombre) > 23) return BYTES
        if (nombre.any(::esEspacio)) return ESPACIOS
        val simbolo = { c: Char -> c == '_' || c == '-' || c == '.' }
        if (nombre.any { !it.isLetterOrDigit() && !simbolo(it) }) return NO_PERMITIDO
        if (!nombre.first().isLetterOrDigit() || !nombre.last().isLetterOrDigit()) return NO_PERMITIDO
        return null
    }

    /** El texto de cada rechazo del servidor (HC_REFUSE_MAKECHAR). */
    fun textoDelRechazo(codigo: Int): String = when (codigo) {
        0 -> EN_USO
        2 -> ESPACIOS
        3 -> ESPACIO_BLOQUEADO
        80 -> BYTES
        81 -> NO_PERMITIDO
        255 -> MAS_TARDE
        else -> "El juego no dejó crear el personaje (código $codigo)."
    }

    /** Cuántos espacios de personaje tiene la cuenta, como `vagasDaConta` del juego: de 1 a 15, y 15 si el servidor no lo dice. */
    fun espacios(total: Int, premium: Int): Int {
        val s = total + premium
        return (if (s > 0) s else 15).coerceIn(1, 15)
    }

    /** El primer espacio libre (de 0 a [espacios] − 1), o null si están todos ocupados (`podeCriarNaVaga`). */
    fun espacioLibre(espacios: Int, ocupados: Collection<Int>): Int? = (0 until espacios).firstOrNull { it !in ocupados }
}
