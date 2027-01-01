package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import kotlin.random.Random

/**
 * Una cuenta del juego hecha desde la app (v1.259): lo que pide el registro de la página oficial (roclassicidle.com.br, «Registrarme»:
 * nombre y apellido, teléfono, correo, usuario, contraseña y el sexo del personaje) y el personaje que la app crea en ella después.
 * El correo es el del jugador (ver [CuentasNuevas]); lo demás, inventado o escrito a mano.
 *
 * [generada] la identifica (cuándo se inventó, en ms). [creada]: cuándo la aceptó el juego (0 = todavía no). [conPersonaje]: el
 * personaje ya está en la cuenta. [destino]: dónde quedó en la app: [PRINCIPAL], la ranura de acompañante (0…4) o null (solo en la
 * lista). [aviso]: lo último que dijo la página al rechazarla, para mostrarlo al volver.
 */
data class CuentaNueva(
    val nombre: String,
    val telefono: String,
    val correo: String,
    val usuario: String,
    val contrasena: String,
    val femenino: Boolean = false,
    val personaje: String = "",
    val peinado: Int = 1,
    val color: Int = 0,
    val generada: Long = 0L,
    val creada: Long = 0L,
    val conPersonaje: Boolean = false,
    val destino: Int? = null,
    val aviso: String = "",
) {
    /** El personaje, como lo crea [CrearPersonaje] (siempre humano y Principiante). */
    fun personajeNuevo() = NuevoPersonaje(
        CrearPersonaje.normalizar(personaje),
        if (femenino) CrearPersonaje.FEMENINO else CrearPersonaje.MASCULINO,
        peinado.coerceIn(CrearPersonaje.PEINADOS.first, CrearPersonaje.PEINADOS.last),
        color.coerceIn(CrearPersonaje.COLORES.first, CrearPersonaje.COLORES.last),
    )

    fun aJson(): JSONObject = JSONObject()
        .put("nombre", nombre).put("telefono", telefono).put("correo", correo).put("usuario", usuario).put("contrasena", contrasena)
        .put("femenino", femenino).put("personaje", personaje).put("peinado", peinado).put("color", color)
        .put("generada", generada).put("creada", creada).put("conPersonaje", conPersonaje)
        .put("destino", destino ?: JSONObject.NULL).put("aviso", aviso)

    companion object {
        /** [destino] de la cuenta principal (las acompañantes van de 0 a 4). */
        const val PRINCIPAL = -1

        fun deJson(o: JSONObject): CuentaNueva? = try {
            CuentaNueva(
                nombre = o.optString("nombre"),
                telefono = o.optString("telefono"),
                correo = o.optString("correo"),
                usuario = o.optString("usuario"),
                contrasena = o.optString("contrasena"),
                femenino = o.optBoolean("femenino"),
                personaje = o.optString("personaje"),
                peinado = o.optInt("peinado", 1),
                color = o.optInt("color", 0),
                generada = o.optLong("generada"),
                creada = o.optLong("creada"),
                conPersonaje = o.optBoolean("conPersonaje"),
                destino = if (!o.has("destino") || o.isNull("destino")) null else o.getInt("destino"),
                aviso = o.optString("aviso"),
            ).takeIf { it.generada > 0L }
        } catch (e: Exception) { null }
    }
}

/**
 * Las cuentas hechas desde la app: inventar los datos, revisarlos como la página del juego y guardarlos.
 *
 * Se inventan el nombre, el teléfono, el usuario, la contraseña y el personaje. El teléfono no es de nadie: es de los cien números de
 * América del Norte reservados para la ficción (555-0100 a 555-0199, NANPA). El correo no se inventa: el servidor del juego revisa que
 * exista y reciba mensajes («Ese correo no recibe mensajes», «Usa tu correo real para crear la cuenta», de la página), y uno inventado
 * o sería de otra persona o no lo aceptaría. Va el del jugador, el mismo en todas (el juego no pide uno distinto por cuenta): ahí le
 * llega «Olvidé mi contraseña».
 */
object CuentasNuevas {
    // Lo que revisa la página antes de mandarlo (`ot` y `fe` de su main.js), con sus textos oficiales en español.
    const val NOMBRE = "Escribe tu nombre (de 2 a 60 caracteres)."
    const val CORREO = "El correo electrónico no parece válido."
    /** Sin correo: el juego pide uno de verdad. */
    const val CORREO_FALTA = "Escribe tu correo: el juego pide uno de verdad."
    /** El texto del juego para un correo que no recibe mensajes (lo dice su servidor; la app lo adelanta con los reservados). */
    const val CORREO_SIN_BUZON = "Ese correo no recibe mensajes. Revisa la dirección o usa otro correo."
    const val TELEFONO_LARGO = "El teléfono es demasiado largo."
    const val TELEFONO = "Escribe el teléfono con el código de país, ej.: +54 9 11 1234-5678."
    const val USUARIO = "El usuario debe tener de 4 a 23 caracteres: letras, números y _."
    const val CONTRASENA = "La contraseña debe tener de 4 a 23 caracteres."

    private val USUARIO_VALIDO = Regex("^[A-Za-z0-9_]{4,23}$")
    private val CORREO_VALIDO = Regex("^[^\\s@]+@[^\\s@.]+\\.[^\\s@]+$")
    /** Los dominios reservados para ejemplos (RFC 2606 y 6761): no reciben correo, el juego los rechaza. */
    private val SIN_BUZON = listOf("example.com", "example.net", "example.org")
    private val TLD_SIN_BUZON = setOf("test", "example", "invalid", "localhost")

    /** Un dominio que seguro no recibe correo (los reservados para ejemplos). */
    fun correoSinBuzon(correo: String): Boolean {
        val dominio = correo.trim().substringAfterLast('@').lowercase().trimEnd('.')
        return SIN_BUZON.any { dominio == it || dominio.endsWith(".$it") } || dominio.substringAfterLast('.') in TLD_SIN_BUZON
    }

    /** Un correo que la página acepta y que puede recibir mensajes (el que la app recuerda para las próximas cuentas). */
    fun correoValido(correo: String): Boolean {
        val c = correo.trim()
        return CORREO_VALIDO.matches(c) && c.length <= 120 && !correoSinBuzon(c)
    }

    /**
     * El teléfono como lo acepta la página en español: con + y el código de país, de 8 a 15 cifras (sin contar los ceros del
     * principio). La de portugués también acepta los de Brasil sin +; la app pide siempre el +, que sirve en las dos.
     */
    fun telefonoValido(telefono: String): Boolean {
        val t = telefono.trim()
        val cifras = t.filter { it in '0'..'9' }.trimStart('0')
        return t.startsWith("+") && cifras.length in 8..15
    }

    /** Null si la página la aceptaría (y el personaje sirve); si no, por qué, con el texto de la página. */
    fun rechazo(c: CuentaNueva): String? {
        val correo = c.correo.trim()
        return when {
            c.nombre.trim().length !in 2..60 -> NOMBRE
            correo.isEmpty() -> CORREO_FALTA
            !CORREO_VALIDO.matches(correo) || correo.length > 120 -> CORREO
            correoSinBuzon(correo) -> CORREO_SIN_BUZON
            c.telefono.trim().length > 24 -> TELEFONO_LARGO
            !telefonoValido(c.telefono) -> TELEFONO
            !USUARIO_VALIDO.matches(c.usuario.trim()) -> USUARIO
            c.contrasena.length !in 4..23 -> CONTRASENA
            else -> CrearPersonaje.rechazo(CrearPersonaje.normalizar(c.personaje))
        }
    }

    // ── Inventar ─────────────────────────────────────────────────────────────────────────────────────

    private val NOMBRES_M = listOf("Mateo", "Santiago", "Sebastián", "Diego", "Nicolás", "Samuel", "Alejandro", "Daniel", "Martín", "Lucas",
        "Gabriel", "Tomás", "Joaquín", "Emiliano", "Andrés", "Felipe", "Rafael", "Bruno", "Gustavo", "Thiago", "Leonardo", "Rodrigo",
        "Pablo", "Iván", "Hugo", "Marcos", "Adrián", "Julián", "Ricardo", "Fernando", "Ángel", "Benjamín", "Damián", "Esteban", "Fabián",
        "Gael", "Iker", "Jerónimo", "Lautaro", "Máximo", "Nahuel", "Octavio", "Patricio", "Ramiro", "Simón", "Valentín", "Vicente",
        "Alonso", "Bautista", "Ciro", "Dante", "Ezequiel", "Franco", "Ignacio", "Leandro", "Matías", "Thierry", "Ulises", "Facundo",
        "Cristóbal", "Ernesto", "Ismael", "Javier", "Kevin", "Lorenzo", "Mauricio", "Néstor", "Renzo", "Salvador", "Teodoro", "Yahir",
        "Abel", "Aarón", "Agustín", "Arturo", "Elías", "Emilio", "Felix", "Héctor", "Isaac", "Joel", "Marco", "Rogelio", "Saúl", "Tadeo")
    private val NOMBRES_F = listOf("Sofía", "Valentina", "Isabella", "Camila", "Lucía", "Martina", "Mariana", "Daniela", "Gabriela",
        "Victoria", "Elena", "Paula", "Julia", "Laura", "Carolina", "Renata", "Ximena", "Andrea", "Fernanda", "Beatriz", "Luana", "Larissa",
        "Natalia", "Alicia", "Clara", "Inés", "Regina", "Abril", "Emilia", "Lorena", "Alma", "Aitana", "Amalia", "Antonia", "Bianca",
        "Catalina", "Celeste", "Delfina", "Elisa", "Eva", "Florencia", "Isidora", "Josefina", "Julieta", "Mía", "Milagros", "Olivia",
        "Paloma", "Pilar", "Rocío", "Sara", "Violeta", "Zoe", "Agustina", "Ariadna", "Brenda", "Cecilia", "Diana", "Estela", "Frida",
        "Irene", "Jimena", "Lara", "Maite", "Noelia", "Paulina", "Silvana", "Tamara", "Valeria", "Yasmin", "Ainhoa", "Araceli", "Bárbara")
    private val APELLIDOS = listOf("García", "Rodríguez", "Martínez", "López", "González", "Pérez", "Sánchez", "Ramírez", "Torres", "Flores",
        "Rivera", "Gómez", "Díaz", "Reyes", "Morales", "Ortiz", "Castillo", "Romero", "Herrera", "Medina", "Vargas", "Castro", "Ruiz",
        "Silva", "Souza", "Oliveira", "Santos", "Almeida", "Ferreira", "Costa", "Mendes", "Rocha", "Navarro", "Molina", "Delgado", "Rojas",
        "Campos", "Vega", "Fuentes", "Cabrera", "Acosta", "Aguirre", "Alvarado", "Arias", "Benítez", "Bravo", "Cárdenas", "Carrillo",
        "Cervantes", "Contreras", "Cortés", "Cuevas", "Domínguez", "Duarte", "Escobar", "Espinoza", "Figueroa", "Galindo", "Gallardo",
        "Guerrero", "Ibarra", "Juárez", "Lara", "León", "Luna", "Maldonado", "Marín", "Márquez", "Mejía", "Mendoza", "Miranda",
        "Montes", "Muñoz", "Nava", "Núñez", "Ochoa", "Pacheco", "Padilla", "Palacios", "Paredes", "Paz", "Peña", "Peralta", "Ponce",
        "Quintero", "Rangel", "Ríos", "Rivas", "Robles", "Salazar", "Salinas", "Sandoval", "Soto", "Suárez", "Tapia", "Trejo", "Valdez",
        "Valencia", "Vázquez", "Zamora", "Zúñiga", "Barbosa", "Batista", "Cardoso", "Moura", "Nogueira", "Pereira", "Ribeiro", "Teixeira")

    /** Códigos de área de América del Norte: con 555-01xx ninguno llama a nadie. */
    private val AREAS = listOf(201, 202, 206, 212, 213, 214, 305, 310, 312, 323, 347, 404, 415, 424, 469, 512, 602, 617, 646, 702, 713,
        718, 786, 805, 818, 917, 929)

    // Los nombres de personaje: un comienzo, a veces un medio y un final, como de fantasía.
    private val INICIOS = listOf("Ka", "Ae", "Bri", "Cy", "Da", "Ely", "Fa", "Gwe", "Ha", "Isa", "Ja", "Kye", "Ly", "Ma", "Ny", "Ori", "Ra",
        "Sy", "Ta", "Va", "Xe", "Za", "Bel", "Cor", "Dra", "Eri", "Fen", "Gal", "Hel", "Ila", "Jor", "Kae", "Lor", "Mor", "Ner", "Ol", "Per",
        "Quin", "Ryn", "Sel", "Tor", "Ul", "Vel", "Wyn", "Yr", "Zor", "Ari", "Aza", "Cal", "Cae", "Dar", "Evo", "Fae", "Fir", "Gala", "Iri",
        "Jae", "Kora", "Lio", "Mira", "Navi", "Ory", "Pha", "Rae", "Sora", "Tali", "Ura", "Vey", "Xan", "Yva", "Zai", "Aven", "Bela",
        "Cira", "Dela", "Eira", "Fira", "Ivar", "Luma", "Nira", "Orin", "Runa", "Syla", "Thal", "Vara", "Zena")
    private val MEDIOS = listOf("la", "ri", "no", "ve", "the", "ra", "li", "ma", "ne", "si", "ro", "di", "va", "mi", "len", "dor", "nae",
        "ae", "io", "el", "an", "ir", "or", "ul", "ys", "en", "ar", "eth", "iel", "wyn", "sha", "tha", "ryn", "dra", "ria", "lia", "mir",
        "nor", "ven", "zel", "kai", "rei", "lun", "sol", "ryn", "vyr", "ael", "eir", "oth", "uma", "ari", "esi", "iva", "oni")
    private val FINALES = listOf("n", "th", "ra", "ys", "or", "iel", "wyn", "ar", "is", "on", "eth", "ia", "us", "ax", "yn", "el", "ara",
        "ion", "ane", "ric", "dris", "vain", "mir", "ael", "ien", "ith", "ora", "ius", "eon", "ira", "aris", "eron", "yra", "anor", "eris",
        "orin", "alis", "amir", "enya", "orin", "eira", "yss", "oth", "aris", "avor", "elis", "oria", "eon", "ir", "aith", "ionis")

    /** Lo que un nombre inventado no puede llevar dentro: palabrotas en español y portugués y lo que el juego reserva (GM, ADM…). */
    private val PROHIBIDOS = listOf("puta", "puto", "pinto", "caca", "merd", "bost", "porr", "xota", "rola", "pica", "cono", "culo", "pene",
        "teta", "nazi", "gm", "adm", "gay", "viad", "bich", "foda", "cag", "sexo", "anal", "kkk", "rata")

    private const val MINUSCULAS = "abcdefghijkmnpqrstuvwxyz"
    private const val MAYUSCULAS = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val CIFRAS = "23456789"

    /** Sin tildes ni eñes, en minúsculas (para el usuario, que no las acepta). */
    fun simple(texto: String): String =
        Normalizer.normalize(texto, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase().filter { it in 'a'..'z' || it in '0'..'9' }

    /**
     * Datos nuevos para una cuenta, con el nombre de la persona según [femenino] (el sexo del personaje, que elige quien la crea) y el
     * [correo] del jugador (vacío si todavía no lo escribió).
     *
     * v1.267: la contraseña sale siempre de [secreto], el azar criptográfico, aunque lo demás salga de [rnd]. Antes salía del mismo
     * generador común (sembrado con la hora) que inventa el nombre del personaje, que cualquiera ve en el juego.
     */
    fun generar(
        rnd: Random,
        femenino: Boolean,
        ahora: Long,
        correo: String = "",
        secreto: Random = AzarSeguro.random,
        existentes: Collection<CuentaNueva> = emptyList(),
    ): CuentaNueva {
        val usuariosUsados = existentes.mapTo(HashSet()) { it.usuario.lowercase() }
        val personajesUsados = existentes.mapNotNullTo(HashSet()) { cuenta -> cuenta.personaje.takeIf { it.isNotBlank() }?.lowercase() }
        val nombresUsados = existentes.mapTo(HashSet()) { it.nombre.lowercase() }
        val nombre = nombreHumano(rnd, femenino, nombresUsados)
        val usuario = usuarioUnico(rnd, nombre, usuariosUsados)
        return CuentaNueva(
            nombre = nombre,
            telefono = telefono(rnd),
            correo = correo.trim(),
            usuario = usuario,
            contrasena = contrasena(secreto),
            femenino = femenino,
            personaje = nombreDePersonaje(rnd, personajesUsados),
            peinado = rnd.nextInt(CrearPersonaje.PEINADOS.first, CrearPersonaje.PEINADOS.last + 1),
            color = rnd.nextInt(CrearPersonaje.COLORES.first, CrearPersonaje.COLORES.last + 1),
            generada = ahora,
        )
    }

    private fun nombreHumano(rnd: Random, femenino: Boolean, usados: Set<String>): String {
        val nombres = if (femenino) NOMBRES_F else NOMBRES_M
        repeat(120) {
            val candidato = "${nombres.random(rnd)} ${APELLIDOS.random(rnd)}"
            if (candidato.lowercase() !in usados) return candidato
        }
        val base = "${nombres.random(rnd)} ${APELLIDOS.random(rnd)}"
        var indice = 2
        while ("${base} ${indice}".lowercase() in usados) indice++
        return "${base} ${indice}"
    }

    private fun usuarioUnico(rnd: Random, nombre: String, usados: Set<String>): String {
        val base = simple(nombre.substringBefore(' ')) + "_" + simple(nombre.substringAfterLast(' ')).take(3)
        repeat(500) {
            val sufijo = rnd.nextInt(100_000, 1_000_000).toString()
            val candidato = (base + sufijo).take(23)
            if (candidato.lowercase() !in usados) return candidato
        }
        // Respaldo sin colisiones, incluso si se agotan los sufijos aleatorios probados.
        var sufijo = 1L
        while (true) {
            val candidato = (base.take(13) + sufijo++).take(23)
            if (candidato.lowercase() !in usados) return candidato
        }
    }

    /** Un número de los reservados para la ficción: +1 (área) 555-0100 a 555-0199. */
    fun telefono(rnd: Random): String = "+1 (${AREAS.random(rnd)}) 555-01" + rnd.nextInt(0, 100).toString().padStart(2, '0')

    /**
     * 12 letras y cifras (sin las que se confunden: l, o, I, O, 0, 1), con al menos una minúscula, una mayúscula y una cifra. [rnd] tiene
     * que ser el azar criptográfico ([AzarSeguro]): con uno común, quien vea otros datos que salieron de él podría adivinarla.
     */
    fun contrasena(rnd: Random = AzarSeguro.random): String {
        val todo = MINUSCULAS + MAYUSCULAS + CIFRAS
        val c = CharArray(12) { todo[rnd.nextInt(todo.length)] }
        val lugares = (0 until 12).shuffled(rnd)
        c[lugares[0]] = MINUSCULAS[rnd.nextInt(MINUSCULAS.length)]
        c[lugares[1]] = MAYUSCULAS[rnd.nextInt(MAYUSCULAS.length)]
        c[lugares[2]] = CIFRAS[rnd.nextInt(CIFRAS.length)]
        return String(c)
    }

    /** Un nombre de personaje que el juego acepta ([CrearPersonaje.rechazo]): de 4 a 12 letras, sin palabrotas ni términos del equipo. */
    fun nombreDePersonaje(rnd: Random, usados: Collection<String> = emptyList()): String {
        val existentes = usados.mapTo(HashSet()) { it.lowercase() }
        repeat(600) {
            // Dos o tres sílabas; el repertorio ampliado permite decenas de miles de combinaciones válidas.
            val n = INICIOS.random(rnd) + (if (rnd.nextInt(100) < 72) MEDIOS.random(rnd) else "") + FINALES.random(rnd)
            val minusculas = n.lowercase()
            if (n.length in 4..12 && minusculas !in existentes &&
                PROHIBIDOS.none { it in minusculas } && CrearPersonaje.rechazo(n) == null) return n
        }
        repeat(200) {
            val base = (INICIOS.random(rnd) + FINALES.random(rnd)).take(9)
            val candidato = (base + rnd.nextInt(10, 1000)).take(12)
            val minusculas = candidato.lowercase()
            if (minusculas !in existentes && PROHIBIDOS.none { it in minusculas } && CrearPersonaje.rechazo(candidato) == null)
                return candidato
        }
        // Nunca reciclar un nombre de los ya guardados, incluso si el conjunto crece mucho.
        var indice = 1
        while (true) {
            val candidato = "Rov" + indice++
            if (candidato.lowercase() !in existentes && PROHIBIDOS.none { it in candidato.lowercase() }) return candidato
        }
    }

    // ── Guardar ──────────────────────────────────────────────────────────────────────────────────────

    fun leer(texto: String?): List<CuentaNueva> = try {
        if (texto.isNullOrBlank()) emptyList()
        else JSONArray(texto).let { a -> (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { CuentaNueva.deJson(it) } } }
    } catch (e: Exception) { emptyList() }

    fun escribir(lista: List<CuentaNueva>): String = JSONArray().apply { lista.forEach { put(it.aJson()) } }.toString()

    /** Las que el juego ya aceptó, la más nueva primero. */
    fun creadas(lista: List<CuentaNueva>): List<CuentaNueva> = lista.filter { it.creada > 0L }.sortedByDescending { it.creada }

    /** La que se está armando (todavía no se mandó o el juego no la aceptó): una sola, la última. */
    fun borrador(lista: List<CuentaNueva>): CuentaNueva? = lista.lastOrNull { it.creada == 0L }

    /** [c] en lugar de la que tiene su mismo [CuentaNueva.generada] (o al final). Un borrador nuevo reemplaza al de antes. */
    fun con(lista: List<CuentaNueva>, c: CuentaNueva): List<CuentaNueva> {
        val sinElla = lista.filter { it.generada != c.generada && (c.creada > 0L || it.creada > 0L) }
        return sinElla + c
    }
}
