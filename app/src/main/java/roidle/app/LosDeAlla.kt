package roidle.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import roidle.app.ui.AccionAviso
import roidle.app.ui.CambioBot
import roidle.app.ui.VistaPersonaje
import roidle.caza.MandoDeLaApp
import roidle.nucleo.MandoDelGrupo.Ficha
import roidle.nucleo.MandoDelGrupo.Pedido
import roidle.nucleo.MandoDelGrupo.Respuesta

/**
 * Los dos teléfonos de un grupo, desde la app (v1.386, [MandoDeLaApp]). En el que sigue al otro arma las fichas de los suyos y hace lo que se toca en ellas allá, aunque
 * esta app no esté a la vista (la caza sigue en el servicio); en el que lleva el grupo lee las que llegan, para que las muestre [LosDeAlla].
 */
class MandoEnLaApp(private val app: Context) : MandoDeLaApp {
    private val pantalla = Handler(Looper.getMainLooper())

    // ── En el teléfono que sigue al otro; todo en el hilo de la pantalla ──

    private var controlador: ControladorUi? = null
    private var ultimas: List<Ficha> = emptyList()

    private fun losDeAqui() = controlador ?: ControladorUi(app, null).also { controlador = it }

    override fun fichas(listas: (List<Ficha>) -> Unit) {
        pantalla.post {
            // Si algo falla, las últimas buenas: sin ninguna, el otro teléfono las borraría.
            try { ultimas = losDeAqui().fichasParaElOtro().map { FichaEntreTelefonos.escribir(it) } } catch (e: Exception) { noPude("armar las fichas para el otro teléfono", e) }
            listas(ultimas)
        }
    }

    override fun hacer(p: Pedido, contesta: (Respuesta) -> Unit) {
        pantalla.post {
            contesta(try {
                PedidoDeFicha.leer(p)?.let { losDeAqui().hacerDesdeElOtro(p.quien, it, contesta) } ?: Respuesta(false, "El otro teléfono no conoce eso: actualiza RO Idle en él.")
            } catch (e: Exception) { noPude("hacer lo que pidió el teléfono que lleva el grupo (${p.que})", e); Respuesta(false, "El otro teléfono no pudo hacerlo.") })
        }
    }

    override fun yaNoMiran() { pantalla.post { controlador = null; ultimas = emptyList() } }

    private var error = ""
    /** Una vez por cada error distinto: las fichas se arman cada dos segundos. */
    private fun noPude(que: String, e: Exception) {
        val donde = e.stackTrace.firstOrNull { it.className.startsWith("roidle.") }?.let { " · ${it.fileName}:${it.lineNumber}" } ?: ""
        val t = "No pude $que (${e.javaClass.simpleName}: ${e.message}$donde)."
        if (t != error) { error = t; Registro.anotar(t) }
    }

    // ── En el que lleva el grupo ──

    private var leidas: Map<Ficha, VistaPersonaje?> = emptyMap()

    @Synchronized override fun llegaron(fichas: List<Ficha>) {
        val antes = leidas
        // La que no cambió es la misma: no se lee otra vez.
        leidas = fichas.associateWith { f -> if (f in antes) antes[f] else FichaEntreTelefonos.leer(f) }
        LosDeAlla.fichas = leidas.values.filterNotNull()
        LosDeAlla.sinLeer = leidas.values.any { it == null }
        Registro.avisarPantalla()
    }
}

/**
 * Los personajes del otro teléfono en la pantalla del que lleva el grupo (v1.386; Angel: «no hay forma que desde el teléfono del líder pueda configurar incluso lo de
 * sus personajes?, es decir verlos también aquí … y poder activar o desactivar sus opciones»): sus fichas, como las armó la otra app, y lo que se toca en ellas, que se
 * le pide a ese teléfono. El cambio se ve al tocarlo; lo que contesta llega después, y si no lo hizo vuelve a como estaba.
 *
 * En la pantalla tienen otra clave y otro lugar ([clave], [LUGAR]): ninguno se confunde con uno de aquí. Todo en el hilo de la pantalla.
 */
class LosDeAlla(
    private val alCambiar: () -> Unit,
    /** Un aviso que llega después de haber tocado. */
    private val decir: (String) -> Unit,
    private val enPantalla: (() -> Unit) -> Unit,
    private val pedir: (String, String, JSONObject, (Respuesta) -> Unit) -> Boolean = Caza.Companion::pedirAlOtroTelefono,
) {
    /** Algo que se tocó y todavía no contestan: así queda la ficha mientras tanto. */
    private class Cambio(val numero: Int, val como: (VistaPersonaje) -> VistaPersonaje)
    private val cambios = LinkedHashMap<String, Cambio>()
    private var numero = 0

    /** Lo cambiado en su bot del juego. [hasta]: ya se mandó; hasta esa hora se espera a que su ficha lo diga. */
    private class SinGuardar(val cambios: CambiosDelBot, val hasta: Long = 0L)
    private val bots = HashMap<String, SinGuardar>()

    /**
     * Las fichas de los del otro teléfono, para el grupo [grupo] de este. [general]: cómo está cada interruptor en Ajustes › Lo que hace solo, que valen en los dos;
     * [cortado]: hace un momento que no se comunican, y es lo último que contó.
     */
    fun vistas(grupo: Int, general: (String) -> Boolean, ahora: Long = System.currentTimeMillis(),
               cortado: Boolean = MandoEntreTelefonos.alla == MandoEntreTelefonos.Alla.CORTADO): List<VistaPersonaje> = fichas.map { f ->
        val clave = clave(f)
        var v = f.copy(clave = clave, lugar = LUGAR + f.lugar, ranura = LUGAR + f.lugar, deAlla = true, grupo = grupo, lider = false, papel = "Juega en el otro teléfono", sinNoticias = cortado,
            equipo = f.equipo.map { it.copy(clave = clave(it.clave)) }, haceSolo = f.haceSolo.map { it.copy(general = general(it.clave)) },
            // Lo que no se puede desde aquí: jugarlo a mano es de su teléfono, y su actividad se lee en él.
            aviso = f.aviso?.let { a -> if (a.accion in SOLO_EN_SU_TELEFONO) a.copy(boton = null, accion = null) else a })
        for ((k, c) in cambios) if (k.startsWith("$clave|")) v = c.como(v)
        bots[clave]?.let { b ->
            val base = v.botJuego
            val con = base?.let { b.cambios.sobre(it) }
            // Ya está como se quería, o se mandó hace rato y no quedó: vale lo que dice su ficha.
            if (con == null || !con.cambiado || b.hasta in 1..ahora) bots.remove(clave) else v = v.copy(botJuego = con)
        }
        v
    }

    /**
     * Le pide [p] al otro teléfono, para [v]. [cosa] y [como]: lo que cambia y cómo queda su ficha mientras contesta. Devuelve qué decir ya (que no se puede) o null: lo
     * que conteste se dice cuando llega, o se le da a [alContestar].
     */
    fun pedirle(v: VistaPersonaje, p: PedidoDeFicha, cosa: String? = null, como: ((VistaPersonaje) -> VistaPersonaje)? = null, alContestar: ((Respuesta) -> Unit)? = null): String? {
        val (que, datos) = PedidoDeFicha.escribir(p)
        val k = "${v.clave}|$cosa"
        val n = ++numero
        if (como != null) cambios[k] = Cambio(n, como)
        val salio = pedir(v.nombre, que, datos) { r -> enPantalla {
            // Si mientras tanto se tocó otra vez lo mismo, queda lo último que se tocó.
            if (!r.sigue && cambios[k]?.numero == n) { cambios.remove(k); alCambiar() }
            if (alContestar != null) alContestar(r) else if (r.texto.isNotBlank()) decir(r.texto)
        } }
        if (!salio) { cambios.remove(k); return SIN_WIFI }
        if (como != null) alCambiar()
        return null
    }

    // ── Su bot del juego: se cambia aquí y va entero con «Guardar en el juego» ──

    fun editarBot(v: VistaPersonaje, cambio: CambioBot): String? {
        val b = v.botJuego ?: return "Su config llega del juego al conectar."
        if (cambio is CambioBot.PonerSkill && b.skills.size >= 5) return "Máximo 5 habilidades."
        bots[v.clave] = SinGuardar((bots[v.clave]?.cambios ?: CambiosDelBot()).con(b, cambio))
        alCambiar()
        return null
    }

    fun guardarBot(v: VistaPersonaje, ahora: Long = System.currentTimeMillis()): String? {
        val c = bots[v.clave]?.cambios ?: return "No hay cambios sin guardar."
        return pedirle(v, PedidoDeFicha.Bot(c)) { r ->
            // Mientras el juego lo guarda se sigue viendo como se pidió; si no pudo, quedan sin guardar para probar otra vez.
            if (r.salio && bots[v.clave]?.cambios === c) { bots[v.clave] = SinGuardar(c, ahora + ESPERA_MS); alCambiar() }
            if (r.texto.isNotBlank()) decir(r.texto)
        }
    }

    fun deshacerBot(v: VistaPersonaje): String { bots.remove(v.clave); alCambiar(); return "Cambios descartados." }

    companion object {
        /** Las fichas que contó el otro teléfono, como él las armó; vacío si no hay ninguna. Las pone [MandoEnLaApp]. */
        @Volatile var fichas: List<VistaPersonaje> = emptyList()
        /** Llegó alguna que esta versión no sabe leer: hay que actualizar una de las dos apps. */
        @Volatile var sinLeer = false

        /** Su lugar en la pantalla: desde aquí, muy por encima de los de este teléfono. */
        const val LUGAR = 100
        /** Lo que tarda el juego en guardar el bot y su ficha en decirlo. */
        const val ESPERA_MS = 20_000L
        const val SIN_WIFI = "Ahora no me comunico con el otro teléfono: revisa que los dos estén en el mismo wifi o en la misma red privada."
        private const val MARCA = "t"
        private val SOLO_EN_SU_TELEFONO = setOf(AccionAviso.VOLVER_AL_AUTOMATICO, AccionAviso.VER_REGISTRO)

        fun clave(deAlla: String) = MARCA + deAlla
        private fun clave(f: VistaPersonaje) = clave(f.clave)
        /** La clave que tiene en su teléfono. */
        fun suya(clave: String) = clave.removePrefix(MARCA)
        fun es(clave: String?) = clave?.startsWith(MARCA) == true
        fun es(lugar: Int) = lugar >= LUGAR
    }
}
