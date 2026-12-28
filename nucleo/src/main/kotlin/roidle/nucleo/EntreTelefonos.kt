package roidle.nucleo

import org.json.JSONObject
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

/**
 * La contraseña del grupo en el juego (v1.385): la misma en los dos teléfonos ([TusGrupos.OtroTelefono]), como «Contraseña del grupo» en el
 * Buscador de Grupos.
 */
object ContrasenaDelGrupo {
    /** Lo que deja escribir el juego («maxlength=16»). */
    const val MAX = 16

    /** Sin espacios a los lados ni saltos de línea, sin el [CodigoDelGrupo.SEPARADOR] del código y cortada como la corta el juego. */
    fun limpia(t: String): String = t.filter { !it.isISOControl() && it != CodigoDelGrupo.SEPARADOR }.trim().take(MAX).trim()

    /** Una nueva, de 6 cifras (fácil de pasar al otro teléfono), con el azar criptográfico. */
    fun nueva(): String = (100000..999999).random(AzarSeguro.random).toString()
}

/**
 * El código de un grupo en dos teléfonos (v1.385; Angel: «agregar algo en la app como poner un código en las dos app para que se sincronicen entre ellas»): su
 * nombre y su contraseña en uno solo, «Los Pibes#482913». Con él, el otro teléfono sabe a qué grupo entrar en el juego y las dos apps se reconocen en el wifi
 * ([EnlaceDeTelefonos]).
 */
object CodigoDelGrupo {
    /** Entre el nombre y la contraseña: la contraseña nunca lo lleva ([ContrasenaDelGrupo.limpia]); el nombre puede. */
    const val SEPARADOR = '#'

    data class Leido(val nombre: String, val contrasena: String) {
        /** Sin la contraseña a la vista. */
        override fun toString(): String = "Leido(«$nombre»)"
    }

    /** El código de ese grupo; null si le falta el nombre o la contraseña. */
    fun de(nombre: String, contrasena: String): String? {
        val n = NombreDelGrupo.limpio(nombre); val c = ContrasenaDelGrupo.limpia(contrasena)
        return if (n.isEmpty() || c.isEmpty()) null else "$n$SEPARADOR$c"
    }

    /**
     * El [codigo] como se copia para el otro teléfono: con la dirección de este en la red privada ([RedPrivada.mia]), si tiene, en otro renglón. Una app de antes
     * de la v1.394 lee solo el código.
     */
    fun paraCopiar(codigo: String, direccion: String?): String = if (direccion.isNullOrBlank()) codigo else "$codigo\nRed privada: $direccion"

    /**
     * Lo que dice [texto], escrito o pegado: la primera línea que tenga las dos partes (al pegarlo de un chat puede venir con otras). Null si no es un código: le
     * falta una parte o es más largo de lo que deja el juego.
     */
    fun leer(texto: String): Leido? = texto.lineSequence().firstNotNullOfOrNull { linea ->
        val l = linea.filter { !it.isISOControl() }.trim()
        val i = l.lastIndexOf(SEPARADOR)
        if (i < 0) return@firstNotNullOfOrNull null
        val nombre = l.substring(0, i).trim().replace(Regex("\\s+"), " "); val contrasena = l.substring(i + 1).trim()
        Leido(nombre, contrasena).takeIf { nombre.isNotEmpty() && contrasena.isNotEmpty() && nombre.length <= NombreDelGrupo.MAX && contrasena.length <= ContrasenaDelGrupo.MAX }
    }
}

/** Por qué el juego no deja entrar a un grupo por el Buscador de Grupos (v1.385). */
enum class NoEntro {
    /** La contraseña no es esa. */
    CONTRASENA,
    /** Se probaron muchas contraseñas equivocadas: el juego frena unos minutos, con cualquier grupo. */
    DEMASIADAS,
    /** Su nivel está fuera del que acepta el grupo. */
    NIVEL,
    LLENO,
    /** El líder está fuera del juego: nadie entra hasta que vuelva. */
    SIN_LIDER,
    /** El líder sacó a este personaje: solo vuelve si lo invita. */
    EXPULSADA,
    /** El juego dice que ya está en un grupo. */
    YA_EN_GRUPO,
    NO_EXISTE,
    /** El grupo está en la Torre sin Fin: no entra ni sale nadie. */
    TORRE,
    OTRO;

    /** Es de este personaje: los demás del teléfono sí pueden entrar. */
    val soloSuyo: Boolean get() = this == NIVEL || this == EXPULSADA
}

/** Lo que contestó el juego a «Entrar» del Buscador de Grupos (v1.385). [nivelMin] a [nivelMax]: los que acepta el grupo, si lo dijo. */
data class RespuestaAlEntrar(val ok: Boolean, val porque: NoEntro? = null, val motivo: String = "", val nivelMin: Int? = null, val nivelMax: Int? = null) {
    companion object {
        private val ACEPTA = Regex("aceita\\s+nivel\\s+(\\d+)\\s+a\\s+(\\d+)")

        /** ZC_RAGIDLE_LFG_RESULTADO (4072): lo que contestó a `entrar`, o null si es la respuesta a otra cosa. */
        fun leer(json: String): RespuestaAlEntrar? = try {
            val o = JSONObject(json)
            if (o.optString("acao") != "entrar") null
            else if (o.optBoolean("ok", true)) RespuestaAlEntrar(true)
            else {
                val motivo = listOf("texto", "motivo").map { o.optString(it).trim() }.firstOrNull { it.isNotEmpty() && it != "null" }.orEmpty()
                val acepta = ACEPTA.find(plano(motivo))?.destructured?.let { (a, b) -> a.toIntOrNull() to b.toIntOrNull() }
                RespuestaAlEntrar(false, de(motivo), motivo, acepta?.first, acepta?.second)
            }
        } catch (e: Exception) { null }

        private fun plano(t: String) = Normalizer.normalize(t, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

        /** El porqué, del texto del juego (llega en portugués, con acentos o sin ellos). */
        fun de(motivo: String): NoEntro {
            val m = plano(motivo)
            return when {
                "muitas senhas" in m -> NoEntro.DEMASIADAS
                "senha" in m -> NoEntro.CONTRASENA
                "torre sem fim" in m -> NoEntro.TORRE
                "te removeu" in m -> NoEntro.EXPULSADA
                "nao existe" in m -> NoEntro.NO_EXISTE
                "cheio" in m || "encher" in m || "lotado" in m -> NoEntro.LLENO
                "outro personagem" in m -> NoEntro.OTRO // «outro personagem da sua conta já está nesse grupo»
                "nivel" in m || "niveis" in m || "faixa" in m -> NoEntro.NIVEL
                Regex("lider.{0,24}(offline|desconect|nao esta|fora do jogo)").containsMatchIn(m) -> NoEntro.SIN_LIDER
                Regex("ja (esta|faz parte|participa)[^.]{0,24}grupo").containsMatchIn(m) -> NoEntro.YA_EN_GRUPO
                else -> NoEntro.OTRO
            }
        }

        /** El porqué de la lista de grupos (`recusa`), sin haberlo intentado. */
        fun deLaLista(recusa: String): NoEntro = when (recusa.trim().lowercase()) {
            "fora-da-faixa" -> NoEntro.NIVEL
            "cheio" -> NoEntro.LLENO
            "lider-offline" -> NoEntro.SIN_LIDER
            "ja-tem-grupo" -> NoEntro.YA_EN_GRUPO
            "sumiu" -> NoEntro.NO_EXISTE
            else -> NoEntro.OTRO
        }
    }
}

/**
 * Lo que les falta a las cuentas de este teléfono de lo que se hace por turnos con el otro (v1.385): sus misiones, su Pase de Batalla, su equipo y sus
 * cartas. Lo dice la caza ([Sesion.loSuyoEntreTelefonos]).
 */
enum class LoSuyo { SIN_SABER, NADA, ALGO }

/** Qué le toca a este teléfono con el grupo en dos (v1.385, [EntreTelefonos.queLeToca]). */
enum class QueLeToca {
    /** Todavía busca el grupo del otro: nadie de aquí elige mapa. */
    ESPERAR,
    /** El mapa lo elige el otro y los de aquí lo siguen. */
    SEGUIR,
    /** Sincronizado con el que lo lleva ([EntreTelefonos.sincronizar]): la corona cayó aquí y se le devuelve enseguida, sin mover a nadie. */
    DEVOLVER,
    /** Lleva el grupo solo a lo suyo (misiones, pase, equipo y cartas): el mapa de siempre lo calcula el otro. */
    LO_SUYO,
    /** Lleva el grupo: a lo suyo y, sin nada de eso, al mapa de siempre de todos. */
    TODO;

    /** Este teléfono elige adónde va el grupo. */
    val lleva: Boolean get() = this == LO_SUYO || this == TODO
}

/**
 * Un grupo en dos teléfonos ([TusGrupos.OtroTelefono]; v1.385, Angel: «poder conectar un grupo en 2 teléfonos diferente, añadiendo el nombre del grupo
 * y su contraseña etc, para poder usar 2 cuentas en uno y otras 2 en otro en un solo grupo»). Los junta el
 * juego: cada cuenta de aquí busca el grupo en el Buscador de Grupos por su nombre y entra con la contraseña; adentro, el juego dice quiénes están,
 * quién tiene la corona y dónde caza, y con eso cada teléfono sabe qué le toca ([CoordinadorDeGrupo]):
 *
 * - Elige el mapa el teléfono de quien tiene la corona; las del otro la siguen a su mapa y a su canal ([sigueA]).
 * - En el mismo wifi los teléfonos se hablan ([EnlaceDeTelefonos]) y sus pilotos van sincronizados ([sincronizar]; Angel: «A sincronizar me refiero a que
 *   el piloto se sincronicen»): lo lleva siempre el que elegiste, que decide con las cuentas de los dos ([CuentaCompartida]).
 * - Si no se encuentran, el mapa de siempre (el que más EXP da) lo calcula uno solo, el que elegiste que lo lleve. Lo que cada teléfono sabe solo de las
 *   suyas —sus misiones, el pase, su equipo y sus cartas— va por turnos (Angel: «los turnos serían en las misiones, el pase, farmeo de equipo y cartas»):
 *   el que lo lleva le pasa la corona al otro, que lleva a todos a lo suyo hasta [TURNO] y se la devuelve; sin nada de eso, se la devuelve enseguida y
 *   nadie se mueve ([queLeToca], [aQuienPasarla]).
 * - Si quien la tiene se desconecta, las del otro teléfono siguen donde están ([ESPERA_AL_LIDER]); si no vuelve, su teléfono elige el mapa y, a los 15
 *   minutos, cuando el juego lo deja, pide la corona ([tocaPedirla]).
 * - El grupo lo crea el que lo lleva; el otro, solo si no aparece en [ESPERA_PARA_CREAR], para que las suyas no queden sin grupo. Si por eso hay dos,
 *   se pasan al del otro ([mudarse]).
 *
 * Guarda lo de un personaje. Quién hace qué lo decide [CoordinadorDeGrupo.tic].
 */
class EntreTelefonos {
    /** Qué hacer para llegar al grupo. */
    sealed class Paso {
        object Nada : Paso()
        /** Pedir la lista del Buscador de Grupos, con estos [filtros] del juego. */
        data class Listar(val filtros: List<String>) : Paso()
        data class Entrar(val grupoId: Long, val lider: String) : Paso()
        object Crear : Paso()
    }

    /** Cómo va, en palabras, para Cuentas y grupos y el diagnóstico; [problema]: algo que solo tú puedes arreglar. */
    data class Nota(val texto: String, val problema: Boolean = false)

    private class Visto(val grupo: GrupoDeLaLista, val en: Long)
    private class Rechazo(val porque: NoEntro, val hasta: Long, val veces: Int, val nivelMin: Int? = null, val nivelMax: Int? = null)
    private class Candidato(val grupoId: Long, val nombre: String, val lider: String, val grupo: GrupoDeLaLista?)

    /** Con qué nombre, contraseña y quién lo lleva se está ([alVer]): si cambian, se empieza de nuevo. */
    private var puesto = ""
    private var primeraVez = 0L

    // ── Buscarlo ──
    /** Desde cuándo está sin grupo (0 = tiene uno, o todavía no se sabe). */
    private var sinGrupoDesde = 0L
    private var ultimaLista = VIEJO
    private var esperaLista = false
    /** Listas que contestó el juego desde que está sin grupo, y en qué vuelta de [FILTROS] va. */
    private var contestadas = 0
    private var vuelta = 0
    /** Cuándo se terminó de revisar la lista (con sus vueltas, si el juego dejó grupos fuera). */
    private var listaCompletaEn = VIEJO
    private val vistos = LinkedHashMap<Long, Visto>()
    private val rechazos = HashMap<Long, Rechazo>()
    private var demasiadasHasta = 0L
    /** El juego dijo que esa no es la contraseña del grupo que se llama así (hasta que aparezca alguien del otro teléfono o la cambies). */
    private var noEsLaContrasena = false
    private var ultimaEntrada = VIEJO
    private var entrandoA = 0L
    private var entrandoNombre = ""
    private var entradasSinRespuesta = 0
    /** El grupo del otro teléfono al que se pasa ([mudarse]): va delante de los demás. */
    private var destino = 0L
    private var miGrupo = 0L
    private var solosDesde = 0L

    // ── Quién lo lleva ──
    /** La última del otro teléfono que tuvo la corona, y cuándo se la vio conectada. */
    var liderDeAlla = ""
        private set
    private var vistaConectada = VIEJO
    /**
     * Quién decidía allá la última vez, y cuándo se la vio conectada. Si no está, a la media hora se prueba con otra de allá ([probada]) y, si la devuelve
     * enseguida, sigue siendo ella; hasta cuándo no se vuelve a probar.
     */
    private var decidia = ""
    private var delanteVistaEn = VIEJO
    private var probada = false
    private var sinDelanteHasta = 0L
    private var ultimoPase = VIEJO
    private var ultimoPedidoDeCorona = VIEJO
    /** Lo que les falta a las de aquí, cómo se dice («farmea la Carta X») y desde cuándo no les falta nada. */
    private var loSuyo = LoSuyo.SIN_SABER
    private var queHace = ""
    private var sinNadaDesde = 0L
    /** Desde cuándo tiene la corona este teléfono, y desde cuándo el otro (0 = no la tiene). */
    private var turnoDesde = 0L
    private var turnoDeAllaDesde = 0L
    /** Cuánto duró el último turno del otro (−1 = todavía ninguno) y cuándo terminó. */
    private var duroElDeAlla = -1L
    private var terminoElDeAlla = 0L
    /** Veces seguidas que se pasó sin nada pendiente y volvió enseguida: el otro teléfono también espera que lo lleve este. */
    private var devueltas = 0
    private var pasadaSinNada = false
    /** Desde cuándo toca pasarla y no se pudo (0 = no toca). */
    private var porPasarlaDesde = 0L
    /** La cuenta que va delante en el otro teléfono, si los pilotos van sincronizados ([sincronizar]); null, por turnos. */
    private var sincronizadaCon: String? = null
    /** Este personaje creó el grupo en esta sesión: pone sus reglas aunque lo lleve el otro teléfono. */
    var creadoAqui = false
        private set

    /**
     * Lo que dice el juego del grupo ahora ([estado]), con lo que está puesto en la app ([c]). Si cambió el nombre, la contraseña o quién lo lleva,
     * empieza de nuevo: lo que el juego rechazó era con lo de antes.
     */
    fun alVer(c: ConfigDeGrupo, estado: EstadoDeGrupo?, ahora: Long) {
        val k = clave(c) + "\n" + c.otroTelefono
        if (k != puesto) { puesto = k; deNuevo(ahora) }
        if (primeraVez == 0L) primeraVez = ahora
        if (estado == null) return
        if (!estado.enGrupo) {
            if (sinGrupoDesde == 0L) { sinGrupoDesde = ahora; contestadas = 0; vuelta = 0; ultimaLista = VIEJO; esperaLista = false }
            miGrupo = 0L; solosDesde = 0L; turnoDesde = 0L; turnoDeAllaDesde = 0L; porPasarlaDesde = 0L
            creadoAqui = creadoAqui && ultimaCreacion > ahora - 60_000
            return
        }
        if (sinGrupoDesde != 0L) {
            // Recién entró: si fue por la lista, ese es su número.
            sinGrupoDesde = 0L; destino = 0L; entradasSinRespuesta = 0
            if (entrandoA != 0L && ahora - ultimaEntrada < 60_000 && variante(estado.nombre, entrandoNombre) == 0) saberMiGrupo(c, entrandoA, estado.nombre, ahora)
            entrandoA = 0L
        }
        if (deAlla(c, estado).isNotEmpty()) noEsLaContrasena = false
        if (deAlla(c, estado).any { it.online && it.nombre.trim().equals(delanteDeAlla, true) }) delanteVistaEn = ahora
        val jefe = estado.lider ?: return
        if (jefe.yo || c.esDeAqui(jefe.nombre)) empiezaElMio(ahora) else {
            // La vio por primera vez ya desconectada: la espera empieza ahora.
            if (jefe.online || !jefe.nombre.equals(liderDeAlla, true)) vistaConectada = ahora
            liderDeAlla = jefe.nombre
            if (!probada || turnoDeAllaDesde != 0L && ahora - turnoDeAllaDesde >= ENSEGUIDA) { probada = false; if (jefe.online) decidia = jefe.nombre }
            if (turnoDeAllaDesde == 0L) { turnoDeAllaDesde = ahora; turnoDesde = 0L; porPasarlaDesde = 0L; olvidarLoSuyo() }
        }
    }

    /** La corona está en este teléfono: si acaba de llegar, empieza su turno. */
    private fun empiezaElMio(ahora: Long) {
        if (turnoDesde != 0L) return
        turnoDesde = ahora; olvidarLoSuyo()
        if (turnoDeAllaDesde == 0L) return
        // La devolvió el otro (y no que se quedó aquí porque se desconectó): cuánto la tuvo dice si le faltaba algo.
        if (ahora - vistaConectada < 60_000) {
            duroElDeAlla = ahora - turnoDeAllaDesde; terminoElDeAlla = ahora
            if (!probada) devueltas = if (pasadaSinNada && duroElDeAlla < ENSEGUIDA) devueltas + 1 else 0
        }
        turnoDeAllaDesde = 0L; probada = false
    }

    private fun olvidarLoSuyo() { loSuyo = LoSuyo.SIN_SABER; queHace = ""; sinNadaDesde = 0L }

    /**
     * Los pilotos de los dos teléfonos van sincronizados por el wifi con el de [quien], la que va delante en el otro (null = no: por turnos). Lo dice la caza
     * cada segundo. Al empezar o al terminar no quedan turnos de antes: si se corta, el que lo lleva sigue unos minutos antes de pasarle el suyo al otro.
     */
    fun sincronizar(quien: String?, ahora: Long) {
        val va = quien?.trim()?.ifEmpty { null }
        if ((va == null) != (sincronizadaCon == null)) {
            duroElDeAlla = -1L; terminoElDeAlla = 0L; devueltas = 0; pasadaSinNada = false; porPasarlaDesde = 0L
            if (turnoDesde != 0L) { turnoDesde = ahora; olvidarLoSuyo() }
        }
        sincronizadaCon = va
    }

    /** Quién elige el mapa en el otro teléfono: la que dijo él por el wifi o la última de allá que lo hizo; vacío si no se sabe. */
    private val delanteDeAlla: String get() = sincronizadaCon ?: decidia

    /**
     * La que elige el mapa en el otro teléfono está en el grupo pero fuera del juego (reconectándose, o la juegas en otra parte): con la corona en otra de allá
     * no decidiría nadie, así que se queda en este. A la media hora se prueba con las otras (puede que allá ahora vaya delante otra), una vez por hora.
     */
    private fun nadieDecideAlla(c: ConfigDeGrupo, estado: EstadoDeGrupo?, ahora: Long): Boolean {
        val d = deAlla(c, estado).firstOrNull { it.nombre.trim().equals(delanteDeAlla, true) } ?: return false
        return !d.online && (sincronizadaCon != null || ahora - delanteVistaEn < 30 * 60_000L || ahora < sinDelanteHasta)
    }

    /** Sincronizados y con el otro teléfono dentro del grupo: para el que se une, con quien lo lleva allá conectada (si no, aquí nadie decidiría). */
    private fun enSincronia(c: ConfigDeGrupo, estado: EstadoDeGrupo?): Boolean {
        val con = sincronizadaCon ?: return false
        return deAlla(c, estado).any { it.online && (!c.loLlevaElOtro || it.nombre.trim().equals(con, ignoreCase = true)) }
    }

    /** Lo que les falta a las de aquí, visto por la caza con la corona en este teléfono; [hace], en qué anda («farmea su equipo en Payon»). */
    fun alSaberLoSuyo(que: LoSuyo, hace: String, ahora: Long) {
        if (turnoDesde == 0L) return
        if (que != LoSuyo.NADA) sinNadaDesde = 0L else if (loSuyo != LoSuyo.NADA) sinNadaDesde = ahora
        loSuyo = que; queHace = hace
    }

    private fun deNuevo(ahora: Long) {
        sinGrupoDesde = 0L; ultimaLista = VIEJO; esperaLista = false; contestadas = 0; vuelta = 0; listaCompletaEn = VIEJO
        vistos.clear(); rechazos.clear(); demasiadasHasta = 0L; noEsLaContrasena = false; ultimaEntrada = VIEJO; entrandoA = 0L; entradasSinRespuesta = 0; destino = 0L; miGrupo = 0L
        solosDesde = 0L; primeraVez = ahora; creadoAqui = false
        turnoDesde = 0L; turnoDeAllaDesde = 0L; duroElDeAlla = -1L; terminoElDeAlla = 0L; devueltas = 0; pasadaSinNada = false; porPasarlaDesde = 0L
        decidia = ""; delanteVistaEn = VIEJO; probada = false; sinDelanteHasta = 0L
        olvidarLoSuyo()
    }

    // ── Entrar ───────────────────────────────────────────────────────────────────────────────────

    /**
     * Sin grupo: qué hacer ahora. Entra al primero que se llame así y lo deje entrar; si no hay ninguno, pide la lista (enseguida, cada 30 s y, desde
     * los 10 minutos, cada minuto; si el juego dejó grupos fuera de la lista, otra vez con filtros) y, cuando toca ([tocaCrear]), lo crea.
     */
    fun buscar(c: ConfigDeGrupo, miNombre: String, ahora: Long, ocupado: Boolean): Paso {
        if (sinGrupoDesde == 0L) sinGrupoDesde = ahora
        val x = candidatos(c, ahora).firstOrNull { impide(it, ahora) == null }
        if (x != null) {
            if (ocupado || ahora - ultimaEntrada < 20_000) return Paso.Nada
            // Tres pedidos sin que el juego conteste nada: ese no, por un rato.
            if (x.grupoId == entrandoA && entradasSinRespuesta >= 3) { rechazar(x.grupoId, NoEntro.OTRO, ahora); entradasSinRespuesta = 0; return Paso.Nada }
            if (x.grupoId != entrandoA) entradasSinRespuesta = 0
            ultimaEntrada = ahora; entrandoA = x.grupoId; entrandoNombre = x.nombre; entradasSinRespuesta++
            return Paso.Entrar(x.grupoId, x.lider)
        }
        tocaListar(ahora, if (ahora - sinGrupoDesde < 10 * 60_000L) 30_000L else 60_000L)?.let { return it }
        return if (tocaCrear(c, miNombre, ahora)) Paso.Crear else Paso.Nada
    }

    /** Llegó la lista del Buscador de Grupos; [meu], el número del grupo en que está este personaje (0 = ninguno) y [nombre], cómo se llama. */
    fun alVerLista(c: ConfigDeGrupo, lista: ListaDeGrupos, meu: Long, nombre: String, ahora: Long) {
        esperaLista = false; contestadas++
        vistos.values.removeAll { ahora - it.en > VALE_LA_LISTA }
        // Solo los que piden contraseña: uno público con ese nombre no es el de los dos teléfonos.
        val suyos = lista.grupos.filter { it.privado && !it.cerrado && variante(it.nombre, c.nombre) != null }
        suyos.forEach { vistos[it.grupoId] = Visto(it, ahora) }
        if (meu > 0) saberMiGrupo(c, meu, nombre, ahora)
        if (suyos.none { it.grupoId != meu } && lista.omitidos > 0 && vuelta < FILTROS.lastIndex) vuelta++ else { vuelta = 0; listaCompletaEn = ahora }
    }

    /** Lo que contestó el juego a [Paso.Entrar]. */
    fun alEntrar(c: ConfigDeGrupo, r: RespuestaAlEntrar, ahora: Long) {
        entradasSinRespuesta = 0
        if (r.ok) { rechazos.remove(entrandoA); return }
        val porque = r.porque ?: NoEntro.OTRO
        if (porque == NoEntro.DEMASIADAS) demasiadasHasta = ahora + 10 * 60_000L
        if (porque == NoEntro.CONTRASENA) noEsLaContrasena = true
        if (porque == NoEntro.NO_EXISTE) {
            vistos.remove(entrandoA)
            conocidos.entries.removeAll { it.key == clave(c) && it.value.grupoId == entrandoA }
        }
        if (entrandoA != 0L) rechazar(entrandoA, porque, ahora, r.nivelMin, r.nivelMax)
        if (entrandoA == destino) destino = 0L
        // Con otro candidato a la vista, el siguiente intento no espera.
        ultimaEntrada = minOf(ultimaEntrada, ahora - 15_000)
    }

    /** El mapa del grupo al que acaba de entrar, según la lista: el juego lleva hasta su líder. Vacío si no se sabe. */
    val mapaAlEntrar: String get() = vistos[entrandoA]?.grupo?.mapa.orEmpty()

    /** El juego no dejó crear el grupo por el nombre: antes de probar con otro, se mira la lista otra vez (puede que lo acabe de crear el otro teléfono). */
    fun volverABuscar() { listaCompletaEn = VIEJO; ultimaLista = VIEJO; esperaLista = false; vuelta = 0; contestadas = maxOf(1, contestadas) }

    private var ultimaCreacion = VIEJO
    /** Este personaje pidió crear el grupo. */
    fun creandolo(ahora: Long) { creadoAqui = true; ultimaCreacion = ahora }

    private fun rechazar(grupoId: Long, porque: NoEntro, ahora: Long, min: Int? = null, max: Int? = null) {
        val veces = (rechazos[grupoId]?.takeIf { it.porque == porque }?.veces ?: 0) + 1
        val espera = when (porque) {
            NoEntro.CONTRASENA, NoEntro.DEMASIADAS, NoEntro.EXPULSADA -> 10 * 60_000L
            NoEntro.NIVEL -> 5 * 60_000L
            NoEntro.LLENO, NoEntro.TORRE -> 2 * 60_000L
            NoEntro.SIN_LIDER -> 60_000L
            NoEntro.YA_EN_GRUPO, NoEntro.NO_EXISTE -> 30_000L
            NoEntro.OTRO -> minOf(60_000L shl (veces - 1).coerceAtMost(5), 30 * 60_000L)
        }
        rechazos[grupoId] = Rechazo(porque, ahora + espera, veces, min, max)
    }

    private fun candidatos(c: ConfigDeGrupo, ahora: Long): List<Candidato> {
        val deLaLista = vistos.values.filter { ahora - it.en <= VALE_LA_LISTA }.map { Candidato(it.grupo.grupoId, it.grupo.nombre, it.grupo.lider, it.grupo) }
        val delTelefono = conocidos[clave(c)]?.takeIf { k -> ahora - k.cuando < 6 * 3_600_000L && deLaLista.none { it.grupoId == k.grupoId } }
            ?.let { Candidato(it.grupoId, it.nombre, "", null) }
        return (deLaLista + listOfNotNull(delTelefono)).sortedBy { if (it.grupoId == destino) -1 else variante(it.nombre, c.nombre) ?: 9 }
    }

    /** Por qué no puede entrar a [x] ahora; null = se prueba. */
    private fun impide(x: Candidato, ahora: Long): NoEntro? {
        rechazos[x.grupoId]?.takeIf { ahora < it.hasta }?.let { return it.porque }
        if (ahora < demasiadasHasta) return NoEntro.DEMASIADAS
        val g = x.grupo ?: return null
        return when {
            g.expulsado -> NoEntro.EXPULSADA
            !g.liderConectado -> NoEntro.SIN_LIDER
            g.lugares == 0 -> NoEntro.LLENO
            g.puede == false -> RespuestaAlEntrar.deLaLista(g.recusa)
            else -> null
        }
    }

    /** Por qué no entra al grupo que se llama así (el primero); null si no aparece ninguno o si puede. */
    fun motivo(c: ConfigDeGrupo, ahora: Long): NoEntro? = candidatos(c, ahora).let { l -> if (l.any { impide(it, ahora) == null }) null else l.firstOrNull()?.let { impide(it, ahora) } }

    /** No entra por su nivel: caza por su cuenta mientras tanto, como el que quedó atrás. */
    fun fueraPorNivel(c: ConfigDeGrupo, estado: EstadoDeGrupo?, ahora: Long): Boolean = c.compartido && estado?.enGrupo == false && motivo(c, ahora) == NoEntro.NIVEL

    private fun tocaListar(ahora: Long, cada: Long): Paso.Listar? {
        val hace = ahora - ultimaLista
        if (esperaLista && hace < 10_000) return null
        // La vuelta que sigue, enseguida: es la misma búsqueda.
        val espera = if (vuelta > 0) 3_000L else cada
        if (hace < espera) return null
        ultimaLista = ahora; esperaLista = true
        return Paso.Listar(FILTROS[vuelta])
    }

    /**
     * ¿Lo crea este personaje? Solo el que va delante de los de aquí, y con la lista revisada entera (o si el juego no la contesta). El teléfono que lo
     * lleva, enseguida; el otro, a los [ESPERA_PARA_CREAR], si tiene otra cuenta con quien compartirlo y no es solo este el que no entra (otra de aquí
     * ya está adentro). Al que sacó el líder lo pueden estar invitando: espera más ([ESPERA_LA_INVITACION]).
     */
    private fun tocaCrear(c: ConfigDeGrupo, miNombre: String, ahora: Long): Boolean {
        if (!c.esCabeza(miNombre)) return false
        val lleva = ahora - sinGrupoDesde
        if (listaCompletaEn < sinGrupoDesde && !(contestadas == 0 && lleva >= 20_000)) return false
        val porque = motivo(c, ahora)
        // Está, con su líder reconectándose o en la Torre: el que lo lleva espera un poco antes de armar otro.
        if (!c.loLlevaElOtro) return lleva >= 2 * 60_000L || porque != NoEntro.SIN_LIDER && porque != NoEntro.TORRE
        if (c.deAqui.size < 2 || lleva < (if (porque == NoEntro.EXPULSADA) ESPERA_LA_INVITACION else ESPERA_PARA_CREAR)) return false
        return porque?.soloSuyo != true || candidatos(c, ahora).none { x -> x.grupo?.miembros?.any { c.esDeAqui(it) } == true }
    }

    /** Se supo el número del grupo en que está este personaje: los demás de este teléfono entran con él sin esperar a que salga en su lista. */
    private fun saberMiGrupo(c: ConfigDeGrupo, id: Long, nombre: String, ahora: Long) {
        miGrupo = id
        if (variante(nombre, c.nombre) != null) conocidos[clave(c)] = Conocido(id, nombre, ahora)
    }

    /**
     * En el grupo sin nadie conectado del otro teléfono: si hay otro con el mismo nombre donde sí está (los dos crearon el suyo), el que hay que buscar
     * para pasarse; si no, pide la lista cada tanto. Al del otro se pasan las del teléfono que se une; las del que lo lleva, solo si a los 8 minutos
     * siguen solas y el otro es el del nombre sin número (para no cruzarse). Los demás de aquí van adonde ya fue el primero.
     */
    fun mudarse(c: ConfigDeGrupo, estado: EstadoDeGrupo, miNombre: String, ahora: Long): Paso {
        if (deAlla(c, estado).any { it.online }) { solosDesde = 0L; return Paso.Nada }
        if (solosDesde == 0L) solosDesde = ahora
        val solos = ahora - solosDesde
        val delPrimero = conocidos[clave(c)]?.takeIf { miGrupo > 0 && it.grupoId != miGrupo && it.cuando > solosDesde && libre(c, it.grupoId, ahora) }
        if (delPrimero != null && !c.esCabeza(miNombre)) return pasarA(delPrimero.grupoId, "", ahora)
        val busca = c.esCabeza(miNombre) || estado.miembros.none { !it.yo && it.online && c.esCabeza(it.nombre) }
        if (!busca || solos < 60_000) return if (miGrupo == 0L && busca) tocaListar(ahora, 60_000) ?: Paso.Nada else Paso.Nada
        val mia = variante(estado.nombre, c.nombre) ?: 9
        val x = vistos.values.filter { ahora - it.en <= VALE_LA_LISTA }.map { it.grupo }
            .filter { it.grupoId != miGrupo && !it.esDe(miNombre) && !c.esDeAqui(it.lider) && it.liderConectado && meDejaria(it, estado) && libre(c, it.grupoId, ahora) }
            .minByOrNull { variante(it.nombre, c.nombre) ?: 9 }
        if (x != null && (c.loLlevaElOtro || solos >= 8 * 60_000L && (variante(x.nombre, c.nombre) ?: 9) < mia)) return pasarA(x.grupoId, x.lider, ahora)
        return tocaListar(ahora, if (c.loLlevaElOtro) 2 * 60_000L else 5 * 60_000L) ?: Paso.Nada
    }

    /** Si, fuera del suyo, entraría a [g]: con uno, el juego contesta de todos «ya tienes grupo» y del nivel hay que mirar el rango. */
    private fun meDejaria(g: GrupoDeLaLista, estado: EstadoDeGrupo): Boolean {
        if (g.puede == true) return true
        val nivel = estado.miembros.firstOrNull { it.yo }?.nivel ?: 0
        return RespuestaAlEntrar.deLaLista(g.recusa) == NoEntro.YA_EN_GRUPO && g.lugares != 0 && !g.expulsado &&
            (nivel <= 0 || nivel >= (g.nivelMin ?: nivel) && nivel <= (g.nivelMax ?: nivel))
    }

    /**
     * Si se deja el grupo de las suyas para probar con ese. El que ya dijo que la contraseña no es esa es de otra gente, o la cambiaste solo en el otro
     * teléfono: el que lo lleva no lo vuelve a probar y el que se une, una vez por hora (cada prueba deja a las suyas sin grupo un momento).
     */
    private fun libre(c: ConfigDeGrupo, grupoId: Long, ahora: Long): Boolean {
        if (ahora < demasiadasHasta) return false
        val r = rechazos[grupoId] ?: return true
        return if (r.porque == NoEntro.CONTRASENA) c.loLlevaElOtro && ahora >= r.hasta + 50 * 60_000L else ahora >= r.hasta
    }

    private fun pasarA(grupoId: Long, lider: String, ahora: Long): Paso {
        // Al que deja no vuelve por un rato, aunque se llame como el elegido.
        if (miGrupo > 0) rechazos[miGrupo] = Rechazo(NoEntro.OTRO, ahora + 10 * 60_000L, 1)
        destino = grupoId; ultimaEntrada = VIEJO
        return Paso.Entrar(grupoId, lider)
    }

    // ── Quién lo lleva ───────────────────────────────────────────────────────────────────────────

    /** Los del grupo que no son de este teléfono. */
    fun deAlla(c: ConfigDeGrupo, estado: EstadoDeGrupo?): List<MiembroDeGrupo> =
        estado?.takeIf { it.enGrupo }?.miembros?.filter { !it.yo && it.nombre.isNotBlank() && !c.esDeAqui(it.nombre) }.orEmpty()

    /**
     * A quién del otro teléfono sigue este personaje (el mapa lo elige aquel); null si lo lleva este. Es quien tiene la corona, conectada o fuera del
     * juego hace menos de [ESPERA_AL_LIDER] (reconectándose: aquí se quedan donde están).
     */
    fun sigueA(c: ConfigDeGrupo, estado: EstadoDeGrupo?, ahora: Long): String? {
        if (!c.compartido || estado?.enGrupo != true) return null
        val jefe = estado.lider ?: return null
        return jefe.nombre.takeIf { !jefe.yo && !c.esDeAqui(it) && (jefe.online || ahora - vistaConectada < ESPERA_AL_LIDER) }
    }

    /** Los dos teléfonos están puestos para que lo lleve el otro: el mapa de siempre no lo calcularía nadie, así que lo calcula quien tenga la corona. */
    private val esperanLosDos: Boolean get() = devueltas >= 2

    /** Qué le toca ahora a este teléfono; null si el grupo no va en dos. */
    fun queLeToca(c: ConfigDeGrupo, estado: EstadoDeGrupo?, ahora: Long): QueLeToca? {
        if (!c.compartido) return null
        if (estado?.enGrupo != true) return if (loBusca(c, estado, ahora)) QueLeToca.ESPERAR else QueLeToca.TODO
        if (sigueA(c, estado, ahora) != null) return QueLeToca.SEGUIR
        val aqui = estado.lider?.let { it.yo || c.esDeAqui(it.nombre) } ?: true
        // Sin nadie del otro teléfono, o con su líder fuera del juego, todo se decide aquí.
        if (!aqui || deAlla(c, estado).none { it.online }) return QueLeToca.TODO
        if (enSincronia(c, estado)) return if (c.loLlevaElOtro) QueLeToca.DEVOLVER else QueLeToca.TODO
        if (nadieDecideAlla(c, estado, ahora)) return QueLeToca.TODO
        if (c.loLlevaElOtro && !esperanLosDos) return QueLeToca.LO_SUYO
        // Al otro se le acabó el turno con algo a medias: si aquí no falta nada, le vuelve a tocar sin pasar por el mapa de siempre.
        val aMedias = duroElDeAlla >= TURNO - MARGEN && loSuyo != LoSuyo.ALGO && turnoDesde != 0L && ahora - turnoDesde < SIN_SABERLO
        return if (aMedias) QueLeToca.LO_SUYO else QueLeToca.TODO
    }

    /**
     * El teléfono que se une todavía busca el grupo del otro (hasta [ESPERA_PARA_CREAR]): su autopiloto espera, para no viajar por nada. Con un no del
     * juego que no se arregla esperando (la contraseña, el nivel…), no.
     */
    fun loBusca(c: ConfigDeGrupo, estado: EstadoDeGrupo?, ahora: Long): Boolean {
        if (!c.loLlevaElOtro || estado?.enGrupo == true) return false
        val desde = when { sinGrupoDesde != 0L -> sinGrupoDesde; primeraVez != 0L -> primeraVez; else -> return true }
        return ahora - desde < ESPERA_PARA_CREAR && motivo(c, ahora).let { it == null || it == NoEntro.SIN_LIDER || it == NoEntro.TORRE || it == NoEntro.NO_EXISTE }
    }

    /**
     * ¿Se le acabó el turno a este teléfono? Sincronizados no hay turnos: el que se une devuelve la corona enseguida y el que lo lleva no la pasa. Tampoco se
     * acaba si allá no está quien decide ([nadieDecideAlla]).
     * - Con algo suyo: a la hora ([TURNO]).
     * - Sin nada suyo: el que se une, enseguida. El que lo lleva sigue con el mapa de siempre hasta que le toque mirar lo suyo al otro ([leTocaAlOtro]).
     * - Sin saberse (el que va delante aquí no está): el que se une, a los 5 minutos; el que lo lleva, a los 10.
     */
    private fun seAcabo(c: ConfigDeGrupo, estado: EstadoDeGrupo, ahora: Long): Boolean {
        if (enSincronia(c, estado)) return c.loLlevaElOtro
        if (nadieDecideAlla(c, estado, ahora)) return false
        val lleva = ahora - turnoDesde
        val soloLoSuyo = c.loLlevaElOtro && !esperanLosDos
        return when (loSuyo) {
            LoSuyo.SIN_SABER -> lleva >= if (soloLoSuyo) SIN_SABERLO else 2 * SIN_SABERLO
            LoSuyo.NADA -> if (soloLoSuyo) sinNadaDesde != 0L && ahora - sinNadaDesde >= 20_000 else ahora >= leTocaAlOtro()
            LoSuyo.ALGO -> lleva >= TURNO && (soloLoSuyo || ahora >= leTocaAlOtro())
        }
    }

    /**
     * Desde cuándo le toca al otro teléfono mirar lo suyo, visto por el que lo lleva: a los 5 minutos si todavía no tuvo un turno; ya, si el último se le
     * acabó por tiempo (le quedaba algo); si no, a la hora de que terminó (si sigue sin faltarle nada la devuelve enseguida, sin mover a nadie).
     */
    private fun leTocaAlOtro(): Long = when {
        duroElDeAlla < 0 -> turnoDesde + 5 * 60_000L
        duroElDeAlla >= TURNO - MARGEN -> turnoDesde
        else -> terminoElDeAlla + TURNO
    }

    /**
     * La corona está en este personaje y al otro teléfono le toca: a quién pasársela ahora. A la que va delante allí (la que dijo su teléfono o la última que
     * la tuvo); si no está, al minuto, a la primera conectada (allí se la dan a la suya). A nadie que esté en su plaza o en la Torre sin Fin.
     */
    fun aQuienPasarla(c: ConfigDeGrupo, estado: EstadoDeGrupo, ahora: Long): MiembroDeGrupo? {
        if (!estado.soyLider || turnoDesde == 0L || ahora - ultimoPase < 30_000 || !seAcabo(c, estado, ahora)) { if (ahora - ultimoPase >= 30_000) porPasarlaDesde = 0L; return null }
        if (porPasarlaDesde == 0L) porPasarlaDesde = ahora
        val alla = deAlla(c, estado).filter { it.online && it.cuenta > 0 && !CoordinadorDeGrupo.esSoloSuyo(it.mapa) }
        val delante = delanteDeAlla
        val a = alla.firstOrNull { it.nombre.trim().equals(delante, true) }
            ?: alla.firstOrNull()?.takeIf { delante.isBlank() || ahora - porPasarlaDesde >= 60_000 }?.also { probada = delante.isNotBlank(); sinDelanteHasta = ahora + TURNO } ?: return null
        ultimoPase = ahora; pasadaSinNada = loSuyo == LoSuyo.NADA; porPasarlaDesde = 0L
        return a
    }

    /**
     * La corona está en este personaje, que no va delante aquí, y el que va delante está fuera del juego: aquí nadie decide. Al minuto, a quién del otro
     * teléfono dársela (a la que decide allá; si no se sabe quién es, a la primera conectada).
     */
    fun aQuienDevolverla(c: ConfigDeGrupo, estado: EstadoDeGrupo, ahora: Long): MiembroDeGrupo? {
        if (!estado.soyLider || turnoDesde == 0L || ahora - turnoDesde < 60_000 || ahora - ultimoPase < 30_000) return null
        val alla = deAlla(c, estado).filter { it.online && it.cuenta > 0 && !CoordinadorDeGrupo.esSoloSuyo(it.mapa) }
        val a = alla.firstOrNull { it.nombre.trim().equals(delanteDeAlla, true) } ?: alla.firstOrNull()?.takeIf { delanteDeAlla.isBlank() } ?: return null
        ultimoPase = ahora; pasadaSinNada = false
        return a
    }

    /** Quien tiene la corona está fuera del juego y el juego ya deja pedirla (a los 15 minutos): una vez por minuto. */
    fun tocaPedirla(estado: EstadoDeGrupo, ahora: Long): Boolean {
        val jefe = estado.lider ?: return false
        if (jefe.yo || jefe.online || estado.corona?.sePuede != true || ahora - ultimoPedidoDeCorona < 60_000) return false
        ultimoPedidoDeCorona = ahora
        return true
    }

    // ── En palabras ──────────────────────────────────────────────────────────────────────────────

    /** Cómo va el grupo de los dos teléfonos, visto por [miNombre], el que va delante de los de aquí. */
    fun nota(c: ConfigDeGrupo, miNombre: String, estado: EstadoDeGrupo?, ahora: Long): Nota? {
        if (!c.compartido) return null
        val nombre = "«${c.nombre}»"
        if (estado?.enGrupo != true) return sinEntrar(c, miNombre, nombre, ahora)
        val alla = deAlla(c, estado)
        val estan = alla.filter { it.online }
        val jefe = estado.lider
        val juntos = enSincronia(c, estado)
        if (jefe != null && !jefe.yo && !c.esDeAqui(jefe.nombre)) return when {
            jefe.online && juntos && c.loLlevaElOtro -> Nota("Con ${lista(estan)}, del otro teléfono. Los dos pilotos van sincronizados: ${jefe.nombre} elige el mapa para " +
                "todos, también para lo que buscan las de aquí.")
            jefe.online -> Nota("Con ${lista(estan)}, del otro teléfono. " + if (c.loLlevaElOtro || juntos) "El mapa lo elige ${jefe.nombre}." else "Ahora es su turno: el mapa lo elige ${jefe.nombre}.")
            sigueA(c, estado, ahora) != null -> Nota("${jefe.nombre}, que lleva el grupo en el otro teléfono, está fuera del juego: aquí siguen cazando donde están.")
            else -> Nota("${jefe.nombre}, que lleva el grupo en el otro teléfono, está fuera del juego: aquí cazan por su cuenta hasta que vuelva.")
        }
        val quien = c.cabeza.ifBlank { miNombre }
        if (alla.isEmpty() && noEsLaContrasena && c.loLlevaElOtro)
            return Nota("El juego dice que esa no es la contraseña del grupo $nombre: vuelve a poner aquí el código que muestra el otro teléfono. Mientras tanto, " +
                "aquí lo lleva $quien.", true)
        if (estan.isEmpty()) return when {
            alla.isNotEmpty() -> Nota("${lista(alla)}, del otro teléfono, ${if (alla.size == 1) "está" else "están"} fuera del juego." +
                if (c.loLlevaElOtro) " Aquí lo lleva $quien mientras tanto." else "")
            c.loLlevaElOtro -> Nota("El otro teléfono todavía no está en el grupo: aquí lo lleva $quien mientras tanto.")
            else -> Nota("Falta el otro teléfono: en él, en Cuentas y grupos, toca «Unirme con un código» y pon el del grupo $nombre.")
        }
        val con = "Con ${lista(estan)}, del otro teléfono. "
        if (juntos) return Nota(con + if (c.loLlevaElOtro) "Los dos pilotos van sincronizados: le devuelvo la corona a $sincronizadaCon, que lleva el grupo."
            else "Los dos pilotos van sincronizados: este elige el mapa para todos, también para lo que buscan las del otro.")
        val quedan = ((TURNO - (ahora - turnoDesde)) / 60_000).coerceAtLeast(1)
        return when {
            c.loLlevaElOtro && esperanLosDos -> Nota(con + "El otro teléfono le devuelve el grupo a este cada vez. Si en los dos elegiste que lo lleve el otro, cámbialo " +
                "en uno.", true)
            loSuyo == LoSuyo.ALGO -> Nota(con + (if (c.loLlevaElOtro) "Es el turno de este" else "Ahora es el turno de este") + (if (queHace.isBlank()) "" else ": $queHace") +
                (if (ahora - turnoDesde < TURNO) " (le quedan $quedan min)." else "."))
            c.loLlevaElOtro && loSuyo == LoSuyo.NADA -> Nota(con + "A las de aquí no les falta nada de misiones, pase, equipo ni cartas: le devuelvo el turno.")
            queLeToca(c, estado, ahora) == QueLeToca.LO_SUYO -> Nota(con + "Es el turno de este: miro qué les falta a las de aquí.")
            else -> Nota(con + "El mapa lo elige este.")
        }
    }

    private fun sinEntrar(c: ConfigDeGrupo, miNombre: String, nombre: String, ahora: Long): Nota {
        val x = candidatos(c, ahora).firstOrNull()
        val r = x?.let { rechazos[it.grupoId] }?.takeIf { ahora < it.hasta }
        val min = r?.nivelMin ?: x?.grupo?.nivelMin; val max = r?.nivelMax ?: x?.grupo?.nivelMax
        return when (motivo(c, ahora)) {
            NoEntro.CONTRASENA -> Nota("El juego dice que esa no es la contraseña del grupo $nombre: el código tiene que ser el mismo en los dos teléfonos.", true)
            NoEntro.DEMASIADAS -> Nota("El juego frena por unos minutos las contraseñas equivocadas: revisa que el código del grupo $nombre sea el mismo en los dos teléfonos.", true)
            NoEntro.NIVEL -> Nota((if (min != null && max != null) "El grupo $nombre acepta del nivel $min al $max" else "El grupo $nombre no acepta su nivel") + ": $miNombre no entra.", true)
            NoEntro.LLENO -> Nota("El grupo $nombre está lleno.", true)
            NoEntro.SIN_LIDER -> Nota("Quien lleva el grupo $nombre está fuera del juego: entro cuando vuelva.")
            NoEntro.EXPULSADA -> Nota("El líder del grupo $nombre había sacado a $miNombre y el juego solo deja volver a quien él invita. Si en unos minutos no entra, " +
                "ponle otro nombre al grupo en los dos teléfonos.", true)
            NoEntro.TORRE -> Nota("El grupo $nombre está en la Torre sin Fin: entro cuando termine.")
            NoEntro.YA_EN_GRUPO -> Nota("El juego dice que $miNombre ya está en un grupo: tiene que salir de ese para entrar a $nombre.")
            NoEntro.NO_EXISTE, NoEntro.OTRO -> Nota("El juego no dejó entrar al grupo $nombre: lo vuelvo a probar enseguida.")
            null -> if (c.loLlevaElOtro && sinGrupoDesde != 0L && ahora - sinGrupoDesde >= 60_000 && listaCompletaEn >= sinGrupoDesde && x == null)
                Nota("No aparece el grupo $nombre: conecta el otro teléfono y revisa que el código sea el mismo en los dos. Lo sigo buscando.", true)
                else Nota("Busco el grupo $nombre.")
        }
    }

    private fun lista(l: List<MiembroDeGrupo>): String = l.map { it.nombre }.let { n -> if (n.size < 2) n.joinToString() else n.dropLast(1).joinToString(", ") + " y " + n.last() }

    /** El número del grupo de los dos teléfonos en el juego, según la última de las cuentas de este que lo supo. */
    internal data class Conocido(val grupoId: Long, val nombre: String, val cuando: Long)

    companion object {
        /** Quien lleva el grupo se desconectó: lo que se la espera, cazando donde está, antes de que este teléfono elija su mapa. */
        const val ESPERA_AL_LIDER = 3 * 60_000L
        /** El teléfono que se une no encuentra el grupo: a los cuánto lo crea él para las suyas. */
        const val ESPERA_PARA_CREAR = 3 * 60_000L
        /** Lo mismo cuando el líder lo había sacado: el que lo lleva lo invita cada 2 minutos si lo sacó su app ([ConfigDeGrupo.sacados]). */
        const val ESPERA_LA_INVITACION = 10 * 60_000L
        /** Lo que dura el turno de un teléfono con algo suyo que hacer. */
        const val TURNO = 60 * 60_000L
        /** Un turno que duró casi una hora se acabó por tiempo. */
        private const val MARGEN = 5 * 60_000L
        /** Volvió antes de lo que el que lo lleva tardaría en pasarla otra vez (5 minutos): el otro también espera. */
        private const val ENSEGUIDA = 4 * 60_000L
        /** Lo que se espera a saber qué les falta a las de aquí. */
        private const val SIN_SABERLO = 5 * 60_000L
        private const val VALE_LA_LISTA = 90_000L
        private const val VIEJO = Long.MIN_VALUE / 2

        /**
         * Los filtros de cada vuelta de la lista. El juego los aplica antes de cortarla («+N grupos fuera de la lista»): si el grupo no salió y quedaron
         * otros fuera, con los llenos y los de otro nivel escondidos entran más.
         */
        internal val FILTROS = listOf(emptyList(), listOf("ocultarCheios", "ocultarForaDaFaixa"), listOf("ocultarCheios", "ocultarForaDaFaixa", "ocultarMapasBloqueados"))

        /** Lo que supo cada grupo de este teléfono, por su nombre y su contraseña (todas las cuentas de un teléfono viven en la misma app). */
        internal var conocidos = ConcurrentHashMap<String, Conocido>()

        private fun clave(c: ConfigDeGrupo) = NombreDelGrupo.limpio(c.nombre).lowercase() + "\n" + c.contrasena

        /** Los nombres que puede tener en el juego el grupo que elegiste llamar [elegido]: ese o, si ya había otro que se llama así, con « 2» o « 3». */
        fun nombres(elegido: String): List<String> = NombreDelGrupo.limpio(elegido).let { if (it.isEmpty()) emptyList() else listOf(it) + NombreDelGrupo.conNumero(it) }

        /** Cuál de [nombres] es [tiene] (0, el elegido); null si ninguno. */
        fun variante(tiene: String, elegido: String): Int? {
            val t = NombreDelGrupo.limpio(tiene)
            return if (t.isEmpty()) null else nombres(elegido).indexOfFirst { it.equals(t, ignoreCase = true) }.takeIf { it >= 0 }
        }
    }
}
