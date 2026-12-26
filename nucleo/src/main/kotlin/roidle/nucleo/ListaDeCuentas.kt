package roidle.nucleo

import java.text.Normalizer
import java.time.Instant
import java.time.ZoneId

/**
 * Las cuentas en texto (v1.261): para guardarlas fuera de la app, ordenadas, y pegarlas de vuelta sin escribirlas.
 *
 * - [lista], para las notas: un bloque por cuenta, numerado, con «Usuario:», «Contraseña:», «Personaje:» y lo demás que se sepa.
 * - [tabla], para una hoja de cálculo: una fila por cuenta y las columnas separadas por tabulador. Al pegarla, cada dato va en su celda.
 * - [leer]: lo copiado, de vuelta a cuentas. Entiende las dos formas, el bloque de «Copiar todo», las filas de una hoja de cálculo
 *   (con sus títulos o sin ellos) y «usuario:contraseña», una cuenta por línea.
 */
object ListaDeCuentas {

    /**
     * Una cuenta para copiar. [uso]: dónde la usa la app («Cuenta 1 · Grupo 1», «Cuenta 3 · sola», «Sin usar»…). [creada]: cuándo la creó la app
     * (0 = no la creó la app); con ella van [correo], [nombre] y [telefono], los datos del registro. [clase] y [nivel] (v1.377): los de su
     * personaje la última vez que entró ("" y 0 si todavía no se sabe).
     */
    data class Fila(
        val usuario: String,
        val contrasena: String,
        val personaje: String = "",
        val uso: String = "",
        val correo: String = "",
        val nombre: String = "",
        val telefono: String = "",
        val creada: Long = 0L,
        val clase: String = "",
        val nivel: Int = 0,
    )

    /** Una cuenta leída de lo pegado: lo que hace falta para entrar ([personaje] vacío = el primero de la cuenta). */
    data class Leida(val usuario: String, val contrasena: String, val personaje: String = "")

    /** En «Personaje:» cuando no se sabe el nombre: la app entra con el primero. Al pegarlo de vuelta, cuenta como vacío. */
    const val EL_PRIMERO = "(el primero de la cuenta)"
    /** En «Personaje:» de una cuenta creada que todavía no tiene personaje. */
    const val SIN_CREAR = "(todavía sin crear)"

    /** Los títulos de la tabla, en su orden. */
    val COLUMNAS = listOf("Usuario", "Contraseña", "Personaje", "Clase", "Nivel", "Uso", "Correo", "Nombre", "Teléfono", "Creada")

    private val MESES = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

    // ── Copiar ──────────────────────────────────────────────────────────────────────────────────────────

    /**
     * Para las notas. Arriba, cuántas y [hoy] (el día en que se copió, en [zona]); después, un bloque por cuenta, que empieza por su personaje
     * (v1.377) y dónde la usa la app:
     * ```
     * 1. Wynlavain · Caballero · Nv 58
     * Cuenta 1 · Grupo 1
     * Usuario: ana_lopez1234
     * Contraseña: K7mPq2xRt9Lb
     * Personaje: Wynlavain
     * ```
     * y, si la creó la app, su correo, su nombre, su teléfono y el día.
     */
    fun lista(cuentas: List<Fila>, hoy: Long = 0L, zona: ZoneId = ZoneId.systemDefault()): String = buildString {
        append("RO Idle · ").append(if (cuentas.size == 1) "1 cuenta" else "${cuentas.size} cuentas")
        if (hoy > 0L) append(" · copiadas el ").append(dia(hoy, zona))
        cuentas.forEachIndexed { i, f ->
            append("\n\n").append(i + 1).append('.')
            val quien = listOfNotNull(f.personaje.takeUnless { soloRanura(it) }, f.clase.ifBlank { null }, f.nivel.takeIf { it > 0 }?.let { "Nv $it" }).joinToString(" · ")
            append(listOf(quien, f.uso).filter { it.isNotBlank() }.joinToString("\n") { linea(it) }.let { if (it.isEmpty()) "" else " $it" })
            append("\nUsuario: ").append(linea(f.usuario))
            append("\nContraseña: ").append(linea(f.contrasena))
            append("\nPersonaje: ").append(linea(f.personaje).ifBlank { EL_PRIMERO })
            if (f.correo.isNotBlank()) append("\nCorreo: ").append(linea(f.correo))
            if (f.nombre.isNotBlank()) append("\nNombre: ").append(linea(f.nombre))
            if (f.telefono.isNotBlank()) append("\nTeléfono: ").append(linea(f.telefono))
            if (f.creada > 0L) append("\nCreada con la app: ").append(dia(f.creada, zona))
        }
    }

    /**
     * Para una hoja de cálculo: los [COLUMNAS] y una fila por cuenta, separadas por tabulador. El día va como 2026-12-16 (la hoja lo toma
     * como fecha). Lo que la hoja cambiaría (una contraseña de solo cifras pierde los ceros de adelante; lo que empieza con =, + o - se
     * toma como fórmula, como el teléfono) va con un apóstrofo delante: la hoja lo deja tal cual y no lo muestra.
     */
    fun tabla(cuentas: List<Fila>, zona: ZoneId = ZoneId.systemDefault()): String = buildString {
        append(COLUMNAS.joinToString("\t"))
        cuentas.forEach { f ->
            append('\n')
            append(listOf(f.usuario, f.contrasena, f.personaje, f.clase).joinToString("\t") { celda(it) })
            // El nivel, como número (para ordenar por él).
            append('\t').append(if (f.nivel > 0) f.nivel.toString() else "").append('\t')
            append(listOf(f.uso, f.correo, f.nombre, f.telefono).joinToString("\t") { celda(it) })
            append('\t').append(if (f.creada > 0L) Instant.ofEpochMilli(f.creada).atZone(zona).toLocalDate().toString() else "")
        }
    }

    /**
     * Una sola cuenta por usuario (sin distinguir mayúsculas), en el orden de [filas]. La primera manda (la contraseña, el uso); lo que le
     * falte (el personaje, los datos del registro) lo toma de las siguientes del mismo usuario. Las que no tienen usuario o contraseña
     * no van.
     */
    fun juntar(filas: List<Fila>): List<Fila> {
        val porUsuario = LinkedHashMap<String, Fila>()
        for (f in filas) {
            val u = f.usuario.trim()
            if (u.isEmpty() || f.contrasena.isEmpty()) continue
            val clave = u.lowercase()
            val antes = porUsuario[clave]
            if (antes == null) { porUsuario[clave] = f.copy(usuario = u); continue }
            val personaje = antes.personaje.takeUnless { soloRanura(it) } ?: f.personaje.takeUnless { soloRanura(it) }
                ?: antes.personaje.takeUnless { sinNombre(it) } ?: antes.personaje.ifBlank { f.personaje }
            // Su clase y su nivel, solo de una fila de ese mismo personaje (la cuenta puede llevar a otro en un perfil).
            val suyas = listOf(antes, f).filter { it.personaje.equals(personaje, ignoreCase = true) }
            porUsuario[clave] = antes.copy(
                personaje = personaje,
                correo = antes.correo.ifBlank { f.correo },
                nombre = antes.nombre.ifBlank { f.nombre },
                telefono = antes.telefono.ifBlank { f.telefono },
                creada = if (antes.creada > 0L) antes.creada else f.creada,
                clase = suyas.firstOrNull { it.clase.isNotBlank() }?.clase.orEmpty(),
                nivel = suyas.firstOrNull { it.nivel > 0 }?.nivel ?: 0,
            )
        }
        return porUsuario.values.toList()
    }

    // ── Pegar ───────────────────────────────────────────────────────────────────────────────────────────

    /** Las cuentas que hay en [texto], una por usuario (la primera que aparece), en su orden. Vacía si no hay ninguna completa. */
    fun leer(texto: String): List<Leida> {
        val lineas = texto.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val conEtiquetas = lineas.any { etiqueta(it) != null }
        val leidas = when {
            conEtiquetas -> leerBloques(lineas)
            lineas.any { '\t' in it } -> leerTabla(lineas)
            else -> lineas.mapNotNull(::leerLinea)
        }
        val vistos = HashSet<String>()
        return leidas.filter { vistos.add(it.usuario.lowercase()) }
    }

    private enum class Campo { USUARIO, CONTRASENA, PERSONAJE }

    /** Cómo se llama cada dato (sin tildes ni mayúsculas): el de la app, en portugués y en inglés, y los de siempre en las notas. */
    private val ETIQUETAS: Map<String, Campo> = buildMap {
        listOf("usuario", "usuario del juego", "user", "username", "login", "cuenta", "conta", "nombre de usuario").forEach { put(it, Campo.USUARIO) }
        listOf("contrasena", "clave", "password", "pass", "senha", "pwd", "contra").forEach { put(it, Campo.CONTRASENA) }
        listOf("personaje", "personagem", "pj", "char", "character").forEach { put(it, Campo.PERSONAJE) }
    }

    private val VINETA = Regex("""^[\s\-*•·>]*(\d+[.)]\s*)?""")

    /** «Usuario: x» (también «- Usuario: x», «1. Usuario: x» o «**Usuario:** x»): el dato y lo escrito; null si no es de una cuenta. */
    private fun etiqueta(linea: String): Pair<Campo, String>? {
        val i = linea.indexOf(':')
        if (i <= 0 || i > 40) return null
        val antes = linea.substring(0, i)
        val campo = ETIQUETAS[normal(antes.replace(VINETA, "").trimEnd('*', ' '))] ?: return null
        // En negrita («**Usuario:** x»), los asteriscos que cierran van después de los dos puntos.
        val valor = linea.substring(i + 1).trim().let { v -> if ('*' in antes) v.trimStart('*').trim() else v }
        return campo to valor
    }

    private fun leerBloques(lineas: List<String>): List<Leida> {
        val salida = ArrayList<Leida>()
        var u = ""; var c = ""; var p = ""
        fun cerrar() {
            if (usuarioValido(u) && c.isNotEmpty()) salida += Leida(u, c, p)
            u = ""; c = ""; p = ""
        }
        for (l in lineas) {
            val e = etiqueta(l)
            if (e == null) {
                // Una línea en blanco cierra la cuenta si ya está completa (las de la lista van separadas así).
                if (l.isBlank() && u.isNotEmpty() && c.isNotEmpty()) cerrar()
                continue
            }
            val (campo, valor) = e
            when (campo) {
                Campo.USUARIO -> { if (u.isNotEmpty()) cerrar(); u = valor }
                Campo.CONTRASENA -> { if (u.isNotEmpty() && c.isNotEmpty()) cerrar(); c = valor }
                Campo.PERSONAJE -> p = if (sinNombre(valor)) "" else valor
            }
        }
        cerrar()
        return salida
    }

    /** Filas separadas por tabulador. Con la fila de títulos, cada dato sale de su columna; sin ella: usuario, contraseña y personaje. */
    private fun leerTabla(lineas: List<String>): List<Leida> {
        var iu = 0; var ic = 1; var ip = 2
        val salida = ArrayList<Leida>()
        for (l in lineas) {
            if (l.isBlank()) continue
            val celdas = l.split('\t').map { it.trim().removePrefix("'") }
            val titulos = celdas.map { ETIQUETAS[normal(it)] }
            if (Campo.USUARIO in titulos && Campo.CONTRASENA in titulos) {
                iu = titulos.indexOf(Campo.USUARIO); ic = titulos.indexOf(Campo.CONTRASENA); ip = titulos.indexOf(Campo.PERSONAJE)
                continue
            }
            val u = celdas.getOrNull(iu).orEmpty()
            val c = celdas.getOrNull(ic).orEmpty()
            val p = (if (ip >= 0) celdas.getOrNull(ip) else null).orEmpty().takeUnless { sinNombre(it) }.orEmpty()
            if (usuarioValido(u) && c.isNotEmpty()) salida += Leida(u, c, p)
        }
        return salida
    }

    private val USUARIO_Y_CONTRASENA = Regex("""^\s*([A-Za-z0-9_]{4,23})\s*[:|;,/]\s*(\S{4,64})\s*$""")

    /**
     * «usuario:contraseña» (o con |, ;, coma o /), una cuenta por línea. El usuario, con las reglas del juego, y la contraseña sin espacios:
     * así una frase cualquiera no se lee como cuenta («usuario contraseña», solo con un espacio, tampoco).
     */
    private fun leerLinea(l: String): Leida? {
        if ("://" in l) return null // una dirección (https://…), no una cuenta
        val m = USUARIO_Y_CONTRASENA.matchEntire(l) ?: return null
        return Leida(m.groupValues[1], m.groupValues[2])
    }

    // ── Detalles ────────────────────────────────────────────────────────────────────────────────────────

    /** Un usuario: sin espacios y no muy largo (los de antes del juego pueden no seguir las reglas de hoy). */
    private fun usuarioValido(u: String) = u.isNotEmpty() && u.length <= 40 && u.none { it.isWhitespace() }

    /** Vacío o uno de los textos entre paréntesis ([EL_PRIMERO], [SIN_CREAR]). */
    private fun sinNombre(p: String) = p.isBlank() || (p.trim().startsWith("(") && p.trim().endsWith(")"))

    /** Sin el nombre del personaje: vacío, entre paréntesis o solo el número del espacio («2»). */
    private fun soloRanura(p: String) = sinNombre(p) || p.trim().all { it.isDigit() }

    private fun normal(s: String) = Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    /** Sin saltos de línea ni tabuladores (cada dato, en su línea o en su celda). */
    private fun linea(s: String) = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')

    /** Lo que la hoja toma como número, hora, fecha, porcentaje o dinero. */
    private val COMO_NUMERO = Regex("""[${'$'}€£]?[0-9][0-9.,:/\- %]*|[0-9.]+[eE][+-]?[0-9]+""")

    /** Una celda de la tabla: lo que la hoja de cálculo cambiaría, con el apóstrofo que lo deja como texto. */
    private fun celda(s: String): String {
        val v = linea(s)
        if (v.isEmpty()) return v
        val cambiaria = v[0] in "=+-@'" || COMO_NUMERO.matches(v) || v.lowercase() in setOf("true", "false", "verdadero", "falso")
        return if (cambiaria) "'$v" else v
    }

    /** «16 dic 2026», el día como lo muestra la app. */
    fun dia(ms: Long, zona: ZoneId = ZoneId.systemDefault()): String {
        val d = Instant.ofEpochMilli(ms).atZone(zona).toLocalDate()
        return "${d.dayOfMonth} ${MESES[d.monthValue - 1]} ${d.year}"
    }
}
