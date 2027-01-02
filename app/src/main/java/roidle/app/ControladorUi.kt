package roidle.app

import roidle.caza.BuildConfigLite
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.EditText
import android.widget.LinearLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import kotlin.math.roundToInt
import roidle.app.ui.ComoCazaVista
import roidle.app.ui.NuevoPersonajeVista
import roidle.app.ui.CredencialVista
import roidle.app.ui.EstadoCreacion
import roidle.app.ui.CreacionVista
import roidle.app.ui.AManoVista
import roidle.app.ui.AvisoTardio
import roidle.app.ui.OpcionesDeLosDos
import roidle.app.ui.AhoraVista
import roidle.app.ui.HallazgoVista
import roidle.app.ui.RecogidoVista
import roidle.app.ui.TipoHallazgo
import roidle.app.ui.DestinoHallazgo
import roidle.app.ui.RunaVista
import roidle.app.ui.SeguridadVista
import roidle.app.ui.AhoraMapa
import roidle.app.ui.DetalleMapa
import roidle.app.ui.ExpDeUno
import roidle.app.ui.MonstruoDelMapa
import roidle.app.ui.CombateVista
import roidle.app.ui.FuenteCaza
import roidle.app.ui.ObjetivoVista
import roidle.app.ui.PilotoMision
import roidle.app.ui.TipoObjetivo
import roidle.app.ui.AccionAviso
import roidle.app.ui.ActualizacionVista
import roidle.app.ui.AtributoVista
import roidle.app.ui.Avanzado
import roidle.app.ui.AvisoPj
import roidle.app.ui.BotAppVista
import roidle.app.ui.BotJuegoVista
import roidle.app.ui.BuildVista
import roidle.app.ui.QuienSigueBuild
import roidle.app.ui.GuiaVista
import roidle.app.ui.FichaDeBuild
import roidle.app.ui.CambioBot
import roidle.app.ui.ControlUi
import roidle.app.ui.CuentaVista
import roidle.app.ui.CuentaNuevaVista
import roidle.app.ui.CuentaCreadaVista
import roidle.app.ui.CuentaSinUsarVista
import roidle.app.ui.DatosDeConexion
import roidle.app.ui.EstadoFila
import roidle.app.ui.EstadoPj
import roidle.app.ui.EtiquetaObjeto
import roidle.app.ui.Faltante
import roidle.app.ui.FilaEquipo
import roidle.app.ui.FilaMapa
import roidle.app.ui.FilaMochila
import roidle.app.ui.HoyVista
import roidle.app.ui.FilaObjetoMapa
import roidle.app.ui.HabilidadVista
import roidle.app.ui.LineaVista
import roidle.app.ui.MejorOpcionVista
import roidle.app.ui.MetaMapa
import roidle.app.ui.MisionVista
import roidle.app.ui.TusGruposVista
import roidle.app.ui.CuentaEnGruposVista
import roidle.app.ui.GrupoVista
import roidle.app.ui.GrupoEditado
import roidle.app.ui.DosTelefonosVista
import roidle.app.ui.PlanRemotoVista
import roidle.app.ui.NotaDelGrupo
import roidle.app.ui.PilotoVista
import roidle.app.ui.PorSuCuentaVista
import roidle.app.ui.MonstruoEvitable
import roidle.app.ui.ObjetoBuscable
import roidle.app.ui.OpcionBuild
import roidle.app.ui.VistaBuildsJuntas
import roidle.app.ui.FilaBuildJunta
import roidle.app.ui.VistaConSuGrupo
import roidle.app.ui.OpcionConSuGrupo
import roidle.app.ui.NumeroDeParte
import roidle.app.ui.OpcionesDeParte
import roidle.app.ui.ParteAutomatica
import roidle.app.ui.InterruptorPropio
import roidle.app.ui.PaseVista
import roidle.app.ui.PlanVista
import roidle.app.ui.PropuestaVista
import roidle.app.ui.QuienVista
import roidle.app.ui.PasoRefinoVista
import roidle.app.ui.PerfilVista
import roidle.app.ui.PocionElegible
import roidle.app.ui.PocionVista
import roidle.app.ui.RefinoVista
import roidle.app.ui.ResultadoRefino
import roidle.app.ui.ResumenVista
import roidle.app.ui.Riesgo
import roidle.app.ui.SkillVista
import roidle.app.ui.SugerenciaVista
import roidle.app.ui.TipoLinea
import roidle.app.ui.TipoObjeto
import roidle.app.ui.UsoHabilidad
import roidle.app.ui.VistaApp
import roidle.app.ui.VistaMapas
import roidle.app.ui.VistaObjeto
import roidle.app.ui.VistaPersonaje
import roidle.nucleo.Cuenta
import roidle.nucleo.ListaDeCuentas
import roidle.nucleo.MandoDelGrupo.Respuesta
import roidle.nucleo.EditarConfig
import roidle.nucleo.Paso
import roidle.nucleo.Recomendador
import java.util.Locale
import kotlin.math.abs

/**
 * Las pantallas nuevas con lo que pasa de verdad (v1.201): arma [VistaApp] con el Registro, los acompañantes, el autopiloto y las
 * preferencias, y hace las órdenes con el servicio de caza. Todo en el hilo principal (como la pantalla de antes); los rankings de
 * mapas se calculan aparte y llegan solos. Lo de antes sin diseño (grupo, ajustes finos, diagnóstico) se muestra en una hoja con sus
 * paneles de siempre ([MainActivity.crearPanel]).
 *
 * Sin [pantalla] (v1.386) no dibuja nada: arma las fichas de los de aquí para el teléfono que lleva el grupo y hace lo que se toca en ellas allá ([MandoEnLaApp]),
 * con las mismas funciones que un toque en este.
 */
class ControladorUi(private val act: Context, private val pantalla: MainActivity? = act as? MainActivity) : ControlUi {
    private val manejador = Handler(Looper.getMainLooper())
    private var estado by mutableStateOf(VistaApp(false, emptyList(), false, emptyList(), BotAppVista(emptyList(), 2), emptyList(), emptyList()))
    override val vista: VistaApp get() = estado

    /**
     * Sube con cada armado y con cada orden de Mapas (v1.257): lo leen [ahoraMapa] y [mapas] para que Mapas se redibuje con lo que no
     * está en [vista] (el mapa fijado, el modo y la decisión del autopiloto, lo medido). Sin esto, «Fijar aquí» no se veía hasta otro cambio.
     */
    private var pulso by androidx.compose.runtime.mutableIntStateOf(0)

    /** Los del otro teléfono (v1.386): sus fichas y lo que se les pide. Lo que contestan llega después de tocar, y la pantalla lo dice entonces. */
    private val losDeAlla = LosDeAlla({ refrescarYa() }, ::decirDespues, { manejador.post(it) })
    override var avisoTardio by mutableStateOf<AvisoTardio?>(null)
        private set
    private fun decirDespues(texto: String) { avisoTardio = AvisoTardio((avisoTardio?.numero ?: 0) + 1, texto) }

    // ── Refresco ─────────────────────────────────────────────────────────────────────────────────

    private var ultimoArmado = 0L
    private var armadoPendiente = false
    private var ultimoError = ""

    /** Lo que llega del servicio: se rearma como mucho una vez por segundo (al pelear llegan muchos avisos seguidos). */
    fun refrescar() {
        if (pantalla == null) return
        // Como mucho 1 s (v1.202): si el reloj del teléfono se atrasa de golpe, la espera crecía y la pantalla quedaba quieta.
        val espera = (1000 - (System.currentTimeMillis() - ultimoArmado)).coerceAtMost(1000)
        if (espera <= 0) { refrescarYa(); return }
        if (armadoPendiente) return
        armadoPendiente = true
        manejador.postDelayed({ armadoPendiente = false; refrescarYa() }, espera)
    }

    fun refrescarYa() {
        if (pantalla == null) return
        ultimoArmado = System.currentTimeMillis()
        // Sin conectar no hay caza que las devuelva (v1.386): las opciones de este teléfono, si su grupo ya no va en dos.
        if (!Registro.activo) parte("las opciones de este teléfono", Unit) { AjustesDelGrupo.revisar(act.almacenes) }
        try {
            estado = armar()
        } catch (e: Exception) {
            val clave = e.javaClass.name + "|" + e.stackTrace.firstOrNull { it.className.startsWith("roidle.") }
            if (clave != ultimoError) { ultimoError = clave; Registro.anotar("Pantalla: no pude armar la vista (${textoDeError(e)}).") }
            // Que al menos el Registro siga al día (v1.202): ahí se ve este aviso; antes se quedaba quieto con todo lo demás.
            estado = estado.copy(registro = parte("el registro", estado.registro) { registro() })
        }
        pulso++
        // Fuera del armado, pero tampoco tumban la app (v1.202): esto corre en el hilo principal con cada aviso.
        parte("la respuesta de la forja", Unit) { revisarRefinos() }
        parte("el panel abierto", Unit) { repintarPanelSiToca() }
    }

    /** Lo que ya se anotó como error de una parte, por parte y tipo de error (para no repetirlo en cada refresco). */
    private val erroresDePartes = HashSet<String>()

    /** El error en palabras y dónde saltó en el código de la app (`ControladorUi.kt:320`), para leerlo en un diagnóstico copiado. */
    private fun textoDeError(e: Exception): String {
        val donde = e.stackTrace.firstOrNull { it.className.startsWith("roidle.") }?.let { " · ${it.fileName}:${it.lineNumber}" } ?: ""
        return "${e.javaClass.simpleName}: ${e.message}$donde"
    }

    /**
     * Arma una parte de la vista ([que]: «el equipo de KnightSkuner») y, si falla, la deja en [otro] y lo anota una vez (v1.202). Antes
     * un error en una sola parte (una pieza visual en el equipo) tiraba la vista entera: la pantalla se quedaba con lo primero que vio
     * al entrar (HP 0/0, sin zeny ni equipo) mientras el grupo cazaba, y el aviso caía en un Registro que tampoco se repintaba.
     */
    private inline fun <T> parte(que: String, otro: T, armar: () -> T): T = try { armar() } catch (e: Exception) {
        if (erroresDePartes.size > 200) erroresDePartes.clear()
        if (erroresDePartes.add("$que|${e.javaClass.name}")) Registro.anotar("Pantalla: no pude mostrar $que (${textoDeError(e)}).")
        otro
    }

    // ── Quiénes se ven ───────────────────────────────────────────────────────────────────────────

    /** La principal (si va con la app) y los acompañantes conectados o a mano, en el orden de sus ranuras. */
    private fun personajes(): List<Personaje> {
        if (!Registro.activo) return emptyList()
        val sel = Caza.ranurasIndividuales
        val m = Caza.aMano(act.almacenes)
        val l = ArrayList<Personaje>()
        if (sel == null) l += PersonajePrincipal(act.almacenes)
        val ranuras = (sel ?: Acompanantes.lista.filter { it.paso != Paso.DETENIDO }.map { it.ranura }.toSet()) + m.acompanantes
        l += ranuras.sorted().mapNotNull { Acompanantes.de(it) }.map { PersonajeAcompanante(it) }
        return l
    }

    // Con una clave que ya no está (se desconectó con su ficha abierta, cambió el modo), ninguno (v1.278): antes caía en el primero de la
    // lista, casi siempre la principal, y lo que pedías para ese acompañante (su build, su límite, su misión, «a mano») se le hacía a ella.
    private fun personaje(clave: String?): Personaje? = personajes().let { l -> l.firstOrNull { it.clave == clave } ?: if (clave == null) l.firstOrNull() else null }

    // ── La vista ─────────────────────────────────────────────────────────────────────────────────

    private fun armar(): VistaApp {
        val lista = personajes()
        val m = Caza.aMano(act.almacenes)
        compras.clear()
        // Por grupos (v1.292): los de cada grupo, con su líder primero; después las solas (el mismo orden que Ajustes › Cuentas y grupos).
        val orden = parte("el orden de tus grupos", emptyList()) { ordenDeLugares() }
        val vistas = lista.map { vistaDe(it, m) }.sortedBy { v -> orden.indexOf(v.lugar).let { if (it < 0) Int.MAX_VALUE else it } }
        // Las del otro teléfono (v1.386), si este lleva un grupo en dos.
        val alla = parte("los personajes del otro teléfono", emptyList()) { losDelOtroTelefono() }
        val cazando = lista.filter { it.paso == Paso.CAZANDO && !estaAMano(it, m) }
        val ahora = parte("lo que hace el grupo", null) { ahora(lista) }
        return VistaApp(
            activa = Registro.activo,
            personajes = vistas,
            pausados = cazando.isNotEmpty() && cazando.all { it.pausadoPorTi(act.almacenes) },
            registro = parte("el registro", emptyList()) { registro() },
            botApp = parte("lo que hace la app", BotAppVista(emptyList(), 2)) { botApp(alla) },
            cuentas = parte("las cuentas", emptyList()) { cuentas() },
            perfiles = parte("los perfiles", emptyList()) { perfiles() },
            aMano = parte("lo que juegas a mano", emptyList()) { aManoVista(m) },
            version = BuildConfigLite.version,
            motivoParada = Registro.motivoDeParada,
            liderEnNavegador = if (Caza.ranurasIndividuales != null) Preferencias.modoExterno(act)?.first else null,
            actualizacion = parte("las actualizaciones", ActualizacionVista()) { Actualizador.vista(act) },
            ahora = ahora,
            seguridad = parte("la seguridad", SeguridadVista()) { Seguridad.vista(act) },
            grupos = parte("tus grupos", null) { gruposVista(vistas, alla, m) },
            sinUsar = parte("las cuentas sin usar", emptyList()) { sinUsarVista() },
            ahoras = parte("lo que hace cada grupo", emptyMap()) { ahoras(lista, vistas, ahora) },
            hallazgos = parte("los hallazgos", emptyList()) { hallazgos(lista) },
            deAlla = alla,
            opcionesDeLosDos = opcionesDeLosDos(alla),
        )
    }

    private fun estaAMano(x: Personaje, m: Preferencias.AMano): Boolean = x.ranura?.let { it in m.acompanantes } ?: m.principal.isNotBlank()

    private fun vistaDe(x: Personaje, m: Preferencias.AMano): VistaPersonaje {
        val d = Registro.datos
        val a = (x as? PersonajeAcompanante)?.a
        val aMano = estaAMano(x, m)
        val l = try { if (a != null) a.luchador(d) else Registro.luchador() } catch (e: Exception) { null }
        // Cada parte por separado (v1.202): si una falla, esa queda vacía y lo demás (la vida, el zeny, el peso) se sigue viendo.
        val de = " de ${x.quien}"
        // Mientras entra (el juego todavía no mandó su ficha), su personaje, su clase y su nivel de la última vez (v1.377): antes, «Cuenta 2» a secas.
        val antes = if (x.nombre.isNotBlank() && x.claseId != null && x.nivel != null) null else parte("quién es$de", null) {
            Credenciales.quienEs(act, Credenciales.cuenta(act, x.lugar)).takeIf { !it.porUsuario && (x.nombre.isBlank() || it.nombre.equals(x.nombre.trim(), ignoreCase = true)) }
        }
        val quien = x.nombre.ifBlank { antes?.nombre ?: x.quien }
        val sinMunicion = parte("la munición$de", null) { sinMunicion(x, l) }
        // Sin munición, la compra sola (v1.270): solo si no puede (sin zeny, sin tienda que venda una que sirva) te pide algo.
        val municionBloqueada = if (sinMunicion != null) Caza.municionBloqueada(x.ranura) else null
        val (est, frase) = parte("lo que hace$de", (if (x.paso == Paso.CAZANDO) EstadoPj.CAZANDO else EstadoPj.PAUSA) to x.paso.texto) {
            estadoDe(x, aMano, sinMunicion, municionBloqueada)
        }
        val hp = (if (a != null) a.hp else x.parametro("HP")) ?: 0L
        val hpMax = (if (a != null) a.hpMax else x.parametro("HP máximo")) ?: 0L
        val spMax = parte("el SP$de", 0L) { (if (a != null) a.spMax() else Registro.spMax()).toLong() }.takeIf { it > 0 } ?: (x.parametro("SP máximo") ?: 0L)
        // Una vez por personaje (v1.266): lo ganado de verdad o, mientras tanto, lo calculado (en grupo, su parte).
        val expH = parte("la EXP por hora$de", null) { x.expHora() }
        return VistaPersonaje(
            clave = x.clave, ranura = x.ranura, nombre = quien,
            claseNombre = parte("la clase$de", "") { x.claseNombre ?: antes?.claseNombre ?: "" }, icono = iconoDeClase(x.claseId ?: antes?.clase),
            nivelBase = x.nivel?.toInt() ?: antes?.nivel, nivelClase = x.nivelClase?.toInt(),
            estado = est, frase = frase, aviso = parte("el aviso$de", null) { avisoDe(x, quien, aMano, sinMunicion, municionBloqueada) },
            hp = hp, hpMax = hpMax, sp = x.parametro("SP") ?: 0L, spMax = spMax,
            expHora = expH?.first?.takeIf { it > 0 && it.isFinite() }?.let { compacto(it) } ?: "—",
            subeEn = parte("cuándo sube$de", "—") { x.faltaNivel(true)?.second?.let { horasCortas(it) } ?: "—" },
            basePct = parte("la EXP$de", null) { porcentajeExp(x, true) }, clasePct = parte("la EXP de clase$de", null) { porcentajeExp(x, false) },
            resumen = parte("el resumen$de", resumenMinimo(x)) { resumenDe(x, sinMunicion) },
            equipo = parte("el equipo$de", emptyList()) { equipoDe(x, l) },
            build = parte("la build$de", null) { buildDe(x) },
            habilidades = parte("las habilidades$de", emptyList()) { habilidadesDe(x) },
            mochila = parte("la mochila$de", emptyList()) { mochilaDe(x) },
            // «Hacer» y «Quitar» del piloto solo con la app jugándolo (v1.269).
            misiones = parte("las misiones$de", emptyList()) { misionesDe(x) }
                .let { l -> if (aMano || x.paso == Paso.DETENIDO) l.map { it.copy(hacer = false, quitar = false) } else l },
            pase = parte("el pase$de", null) { paseDe(x) },
            botJuego = parte("su bot$de", null) { botJuegoDe(x) },
            conectado = x.paso != Paso.DETENIDO && !aMano,
            aMano = aMano,
            combate = if (aMano) null else parte("el combate$de", null) { combateDe(x) },
            expHoraValor = expH?.first?.takeIf { it > 0 && it.isFinite() },
            hoy = parte("lo de hoy$de", null) { hoyDe(x) },
            ultimaHora = ultimaHoraDe(x),
            expCalculada = expH?.second == false,
            // Sin cifra todavía, cazando hace menos de 10 min: «midiendo» (v1.266; «sin EXP» queda para quien de verdad no gana).
            expMidiendo = expH == null && x.cazando && x.horasConectado() < 10 / 60.0,
            porSuCuenta = if (a != null && !aMano) parte("cómo juega$de", null) { porSuCuentaDe(a) } else null,
            lugar = x.lugar,
            grupo = parte("el grupo$de", TusGruposVista.SOLA) { grupoEnPantalla(x) },
            lider = parte("el líder$de", false) { lideraEnPantalla(x) },
            papel = parte("el papel$de", "") { papelEnPantalla(x) },
            piloto = if (aMano || x.paso == Paso.DETENIDO) null else parte("su piloto$de", null) { pilotoDe(x) },
            paraEmpezar = if (aMano || x.paso == Paso.DETENIDO) emptyList() else parte("las misiones para empezar$de", emptyList()) { paraEmpezarDe(x) },
            plan = parte("su plan$de", null) { planDe(x) },
            haceSolo = parte("lo que hace solo$de", emptyList()) { interruptoresDe(x) },
            buffs = if (aMano || x.paso != Paso.CAZANDO) null else parte("sus buffs$de", null) {
                ApoyoDelGrupo.buffsDe(x.nombre, if (a != null) a.grupo else Registro.grupo)?.let { roidle.app.ui.BuffsVista(it.puestos, it.faltan, it.de) }
            },
            sigue = if (aMano || x.paso != Paso.CAZANDO) null else parte("a quién sigue$de", null) { sigueDe(x) },
        )
    }

    /** A quién sigue [x] si en su grupo solo apoya (v1.392), con lo que se le puede elegir; null si no solo apoya o si lleva el grupo. */
    private fun sigueDe(x: Personaje): roidle.app.ui.SigueVista? {
        val como = ApoyoDelGrupo.vista(x.nombre) ?: return null
        val a = (x as? PersonajeAcompanante)?.a
        val elegido = Preferencias.aQuienSigue(act.almacenes, x.nombre)
        val grupo = if (a != null) a.grupoDelBot else Registro.grupoDelBot
        val otros = grupo.filter { !it.yo && !it.lider }.map { it.nombre.trim() }.filter { it.isNotEmpty() }
        // El elegido que ahora no está en el grupo sigue en la lista: si no, no se vería qué hay elegido.
        val conElSuyo = if (elegido is roidle.nucleo.AQuienSigue.A && otros.none { it.equals(elegido.nombre, ignoreCase = true) } &&
            grupo.none { it.lider && it.nombre.trim().equals(elegido.nombre, ignoreCase = true) }) otros + elegido.nombre else otros
        fun opcion(q: roidle.nucleo.AQuienSigue, texto: String) = roidle.app.ui.OpcionDeSeguir(q.clave, texto)
        val opciones = if ((if (a != null) a.eligeAQuienSeguir else Registro.eligeAQuienSeguir) != true) emptyList() else
            listOf(opcion(roidle.nucleo.AQuienSigue.LoMejor, "Lo elige la app"), opcion(roidle.nucleo.AQuienSigue.AlLider, "Al líder"),
                opcion(roidle.nucleo.AQuienSigue.Rondar, "Rondar al grupo")) + conElSuyo.map { opcion(roidle.nucleo.AQuienSigue.A(it), it) }
        return roidle.app.ui.SigueVista(opciones.firstOrNull { roidle.nucleo.AQuienSigue.de(it.clave) == elegido }?.clave ?: elegido.clave, como.texto, opciones)
    }

    override fun aQuienSigue(clave: String, eleccion: String): String? {
        if (LosDeAlla.es(clave)) return alOtro(clave, PedidoDeFicha.Sigue(eleccion), "sigue") { v -> v.copy(sigue = v.sigue?.copy(elegido = eleccion)) }
        val x = personaje(clave) ?: return "Ya no está en la lista: vuelve a abrir su ficha."
        val nombre = x.nombre.trim()
        if (nombre.isEmpty()) return "Todavía no sé su nombre: espera a que entre."
        val q = roidle.nucleo.AQuienSigue.de(eleccion)
        if (Preferencias.aQuienSigue(act.almacenes, nombre) == q) return null
        Preferencias.guardarAQuienSigue(act.almacenes, nombre, q)
        refrescarYa()
        return when (q) {
            is roidle.nucleo.AQuienSigue.A -> "$nombre sigue a ${q.nombre}."
            roidle.nucleo.AQuienSigue.Rondar -> "$nombre ronda al grupo: va primero con quien se quedó sin buffs."
            roidle.nucleo.AQuienSigue.AlLider -> "$nombre sigue siempre al líder."
            else -> "$nombre sigue al líder y, si cazan por su cuenta, ronda al grupo."
        }
    }

    /**
     * Lo que hace solo [x] (v1.281, Angel: «Aunque la principal esté en la app, necesito poder seleccionar entre cada uno que haga
     * automáticamente»): cada interruptor de Ajustes que se elige por personaje, con el suyo. Sin su nombre todavía, nada (se guarda por nombre).
     */
    private fun interruptoresDe(x: Personaje): List<InterruptorPropio> {
        val nombre = x.nombre.trim()
        if (nombre.isEmpty()) return emptyList()
        val apagadas = Preferencias.apagadasDe(act, nombre)
        return roidle.nucleo.LoQueHaceCadaUno.PARTES.map { p -> InterruptorPropio(p.clave, p.texto, p.clave !in apagadas, Preferencias.general(act, p.clave)) }
    }

    /** Lo que cambia al apagar [parte] para uno solo (v1.281), para el aviso. */
    private fun alApagarParaUno(parte: String): String = when (parte) {
        "equipo" -> "no compra, no refina, no encaja ni se pone nada de su build"
        "farmeo" -> "sus piezas no se buscan al farmear el equipo (con el grupo sigue yendo)"
        "pase" -> "sus misiones del pase no cuentan al elegir qué cazar (con el grupo sigue yendo)"
        "cartas" -> "sus cartas (las de su build y las de su álbum) no cuentan al elegir qué farmear (con el grupo sigue yendo)"
        "misiones" -> "su piloto ya no toma misiones por su cuenta: lo que tomó sale de su cola; lo que elegiste tú sigue"
        "pracas" -> "no hace fila en las plazas; si ya está adentro, termina su tiempo"
        "monedas" -> "guarda sus Monedas de MVP; si ya está en la Sala de MVP, termina la pelea"
        "armazem" -> "no va al almacén de la Kafra"
        "culinaria" -> "no come ni cocina"
        "velocidad" -> "no compra ni toma pociones de velocidad"
        "montura" -> "no se sube al Peco Peco (si ya va montado, sigue así)"
        "album" -> "no registra sus cartas en el álbum"
        "codex" -> "no gasta sus puntos del Codex"
        else -> "no lo hace"
    }

    /**
     * El plan a largo plazo de [x] (v1.272; en su ficha desde la v1.274): de la principal, de los del grupo y de los que juegan por su cuenta,
     * cada uno con el suyo. Null sin plan.
     */
    private fun planDe(x: Personaje): PlanVista? {
        val p = x.nombre.trim().takeIf { it.isNotEmpty() }?.let { Autopiloto.preciosZeny[it.lowercase()] } ?: return null
        val f = roidle.nucleo.PlanALargoPlazo.ficha(p, Autopiloto.progresionEquipo)
        return PlanVista(f.vale, f.al99, f.esperan)
    }

    /** Lo de hoy de [x] (v1.265): lo que suma el progreso del día ([Registro.anotarProgreso], cada 15 s); null sin nombre todavía. */
    private fun hoyDe(x: Personaje): HoyVista? {
        if (x.nombre.isBlank()) return null
        val s = Registro.progreso.delDia(x.nombre, Registro.hoy())
        return HoyVista((s.segundos / 60).toInt(), s.exp.toLong().coerceAtLeast(0), s.abates.coerceAtLeast(0), s.muertes.coerceAtLeast(0))
    }

    private fun estadoDe(x: Personaje, aMano: Boolean, sinMunicion: String?, municionBloqueada: String?): Pair<EstadoPj, String> {
        // Juega con el grupo pero caza aparte (v1.287: su nivel o el mapa del grupo cerrado para él): ahí ataca aunque en el grupo solo apoye.
        val aparte = (x as? PersonajeAcompanante)?.a?.aparte
        // Sigue a la líder de otro de tus grupos (v1.294) y su grupo caza lo del pase, las cartas o el equipo en su mapa.
        val conLoDelGrupo = (x as? PersonajeAcompanante)?.a?.let { loDelGrupoDe(it, x.mapa) }
        return when {
            aMano -> EstadoPj.PAUSA to "Lo juegas a mano"
            x.paso == Paso.DETENIDO -> EstadoPj.DETENIDO to (x.motivo.ifBlank { null }?.let { "Detenido: $it" } ?: "Sin conectar")
            x.paso != Paso.CAZANDO -> EstadoPj.PAUSA to x.paso.texto
            x.ocupacion == "muerta" -> EstadoPj.DETENIDO to "Murió · espera revivir"
            x.ocupacion.isNotBlank() -> EstadoPj.CAZANDO to x.ocupacion.replaceFirstChar { it.uppercase() }
            x.botLigado == false -> EstadoPj.PAUSA to (if (x.pausadoPorTi(act.almacenes)) "Bot apagado por ti" else "Bot apagado")
            sinMunicion != null && municionBloqueada != null -> EstadoPj.DETENIDO to "Se quedó sin $sinMunicion"
            // La va a comprar sola (v1.270): no está parada por algo que tengas que hacer tú.
            sinMunicion != null -> EstadoPj.PAUSA to "Sin $sinMunicion: va a comprar"
            // Por su cuenta (v1.269): caza sola aunque en el grupo solo apoye. Cazando lo suyo (v1.274), qué: «Por su pase en …».
            (x as? PersonajeAcompanante)?.a?.eligeSuMapa == true -> EstadoPj.CAZANDO to (porQueCazaSolo((x as PersonajeAcompanante).a, x.mapa) +
                (nombreMapa(x.mapa)?.let { " en $it" } ?: ""))
            aparte != null -> EstadoPj.CAZANDO to (aparte.estado + (nombreMapa(x.mapa)?.let { " en $it" } ?: ""))
            x.esApoyoPuro() || (x as? PersonajeAcompanante)?.a?.soloApoyo == true -> EstadoPj.APOYANDO to "Apoyando al grupo"
            conLoDelGrupo != null -> EstadoPj.CAZANDO to (porLoSuyo(conLoDelGrupo) + (nombreMapa(x.mapa)?.let { " en $it" } ?: ""))
            else -> EstadoPj.CAZANDO to ("Cazando" + (nombreMapa(x.mapa)?.let { " en $it" } ?: ""))
        }
    }

    /**
     * La que juega sola (v1.274) o lleva otro grupo (v1.292): por qué caza en [mapa] si caza ahí lo suyo o lo de su grupo ([porLoSuyo]); si no,
     * «Lleva su grupo» o «Caza sola».
     */
    private fun porQueCazaSolo(a: Acompanante, mapa: String?): String {
        val m = a.mapaDeSuObjetivo
        if (m == null || mapa == null || roidle.nucleo.Lugar.base(mapa) != m)
            return if (a.lideraGrupo && Acompanantes.conectados().any { it.sigueA == a.ranura }) "Lleva su grupo" else "Caza sola"
        return porLoSuyo(a)
    }

    /**
     * Lo que caza [a] antes que su mapa: lo suyo (v1.274: «Por su equipo», «Por una carta», «Por su pase») o, llevando otro de tus grupos, lo de
     * todas las de su grupo (v1.294: «Por el equipo del grupo», «Por una carta», «Por el pase del grupo»).
     */
    private fun porLoSuyo(a: Acompanante): String = when (a.tipoDeSuObjetivo) {
        roidle.nucleo.CazaPorSuCuenta.Tipo.EQUIPO.name -> if (a.objetivoDelGrupo) "Por el equipo del grupo" else "Por su equipo"
        roidle.nucleo.CazaPorSuCuenta.Tipo.CARTAS.name -> "Por una carta"
        else -> if (a.objetivoDelGrupo) "Por el pase del grupo" else "Por su pase"
    }

    /**
     * La líder de [a] (la que sigue en otro de tus grupos) si caza lo de su grupo (v1.294: el pase, las cartas o el equipo de todas) en
     * [mapa], el de [a]; null si no.
     */
    private fun loDelGrupoDe(a: Acompanante, mapa: String?): Acompanante? {
        val l = a.sigueA?.let { Acompanantes.de(it) } ?: return null
        val m = l.mapaDeSuObjetivo ?: return null
        return l.takeIf { it.objetivoDelGrupo && mapa != null && roidle.nucleo.Lugar.base(mapa) == m }
    }

    /**
     * El aviso de arriba: lo más grave que necesita algo de ti, con el botón que lo resuelve. Lo que la app hace sola no (v1.270): la munición,
     * solo si no puede comprarla ([municionBloqueada]: por qué); las pociones, solo sin ninguna (con pocas va sola a reponer, en ese mismo
     * punto). Antes «Se quedó sin balas» y «Le quedan pocas pociones» pedían tu atención aunque ya fueran a la tienda.
     */
    private fun avisoDe(x: Personaje, quien: String, aMano: Boolean, sinMunicion: String?, municionBloqueada: String?): AvisoPj? {
        if (aMano) return AvisoPj("Lo juegas a mano. La app no lo toca hasta que vuelvas.", "Volver al automático", AccionAviso.VOLVER_AL_AUTOMATICO)
        if (x.paso == Paso.DETENIDO) return x.motivo.ifBlank { null }?.let { AvisoPj("$quien se detuvo: $it.", "Ver actividad", AccionAviso.VER_REGISTRO) }
        if (x.paso != Paso.CAZANDO) return null
        if (sinMunicion != null && municionBloqueada != null)
            return AvisoPj("$quien se quedó sin $sinMunicion: $municionBloqueada.", "Probar de nuevo", AccionAviso.COMPRAR_MUNICION)
        val t = x.avisos(act.almacenes).firstOrNull { !it.texto.startsWith("Pocas pociones") }?.texto ?: return null
        return when {
            t.startsWith("Bot apagado") ->
                AvisoPj(if (t.endsWith("por ti")) "Apagaste el bot de $quien." else "El bot de $quien está apagado.", "Encender", AccionAviso.ENCENDER_BOT)
            t.startsWith("Sin build") || t.contains("su build") || t.startsWith("Puntos sin repartir") ->
                AvisoPj("$quien no tiene build: elige una para que reparta sus puntos.", "Elegir build", AccionAviso.ELEGIR_BUILD)
            t.startsWith("Sin pociones") -> AvisoPj("$quien se quedó sin pociones de HP.", "Ir a la tienda", AccionAviso.IR_A_LA_TIENDA)
            t.startsWith("Peso") -> AvisoPj("$quien carga mucho peso (${t.substringAfter("Peso ").substringBefore(":")}): casi no recoge.", "Ir a vender", AccionAviso.IR_A_LA_TIENDA)
            t.startsWith("Le falta: ") -> AvisoPj("A $quien le falta ${t.removePrefix("Le falta: ")}.")
            else -> AvisoPj(t)
        }
    }

    /** «balas», «flechas» o «esferas» si usa munición y no le queda (null si no usa o le queda). */
    private fun sinMunicion(x: Personaje, l: roidle.nucleo.Luchador?): String? {
        if (x.paso != Paso.CAZANDO || x.mochila.isEmpty() || l == null) return null
        if (l.armaTipo in setOf("Musical", "Whip")) return null
        val fam = roidle.nucleo.Municion.familia(l.armaTipo) ?: return null
        return if (roidle.nucleo.Municion.quedan(x.mochila, fam.keys) == 0) roidle.nucleo.Municion.nombreFamilia(l.armaTipo) else null
    }

    private fun porcentajeExp(x: Personaje, base: Boolean): Int? {
        val exp = x.parametro(if (base) "EXP base" else "EXP de clase") ?: return null
        val meta = x.parametro(if (base) "EXP base siguiente" else "EXP de clase siguiente")?.takeIf { it > 0 }
            ?: (if (base) x.nivel?.toInt()?.let { Registro.datos.curvaDe(x.esTrans).getOrNull(it) }?.takeIf { it > 0 } else null) ?: return null
        return (exp * 100 / meta).toInt().coerceIn(0, 100)
    }

    // ── Resumen ──────────────────────────────────────────────────────────────────────────────────

    private fun resumenDe(x: Personaje, sinMunicion: String?): ResumenVista {
        val d = Registro.datos
        val a = (x as? PersonajeAcompanante)?.a
        val hpIds = x.config?.let { EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty()
        val pocion = (hpIds.firstOrNull { it < 9_000_000 } ?: 501).let { id ->
            PocionVista(d.objeto(id)?.nombre ?: "Pociones", x.pocionesHp(), x.horasDePociones()?.let { "~" + horasRedondas(it) })
        }
        val peso = x.parametro("Peso"); val pm = x.parametro("Peso máximo")
        val r = if (x.paso == Paso.CAZANDO) x.rendimiento() else null
        return ResumenVista(
            pocion = pocion,
            pesoPct = if (peso != null && pm != null && pm > 0) (peso * 100 / pm).toInt() else null,
            zeny = x.parametro("Zeny"),
            botinHoy = (a?.botin ?: Registro.botin).zeny(d),
            municionFalta = sinMunicion?.let { it.replaceFirstChar { c -> c.uppercase() } + " ×0" },
            mapa = nombreMapa(x.mapa),
            riesgo = riesgoUi(r?.riesgo),
        )
    }

    /** El resumen con lo que no puede fallar, si el completo falló (v1.202): el peso, el zeny y el mapa. */
    private fun resumenMinimo(x: Personaje): ResumenVista {
        val peso = x.parametro("Peso"); val pm = x.parametro("Peso máximo")
        return ResumenVista(pocion = null, pesoPct = if (peso != null && pm != null && pm > 0) (peso * 100 / pm).toInt() else null,
            zeny = x.parametro("Zeny"), botinHoy = null, municionFalta = null, mapa = runCatching { nombreMapa(x.mapa) }.getOrNull(), riesgo = null)
    }

    // ── Equipo ───────────────────────────────────────────────────────────────────────────────────

    /** Una compra que espera «Comprar y poner» (por fila del equipo). */
    private class Compra(val objeto: Int, val ponerEn: Int, val tienda: roidle.nucleo.Tienda, val precio: Int)
    private val compras = HashMap<String, Compra>()

    private val RANURAS = listOf(0x100L to "Cabeza", 0x200L to "Cara", 0x001L to "Boca", 0x010L to "Cuerpo", 0x002L to "Arma", 0x020L to "Escudo",
        0x004L to "Capa", 0x040L to "Calzado", 0x008L to "Accesorio", 0x080L to "Accesorio")

    private fun equipoDe(x: Personaje, l: roidle.nucleo.Luchador?): List<FilaEquipo> {
        val d = Registro.datos
        val mo = x.mochila
        val puestas = mo.filter { it.equipado && it.puesto and 0x8000L == 0L }
        if (puestas.isEmpty() && mo.isEmpty()) return emptyList()
        val ocupado = puestas.fold(0L) { acc, o -> acc or o.puesto }
        val informe = Autopiloto.planesEquipo[x.nombre]
        // Lo que conviene por ranura: la compra del plan y las piezas de la build (comprar o cazar).
        val usadas = HashSet<Any>()
        fun mascara(objeto: roidle.nucleo.DatosDelJuego.Objeto?, ponerEn: Int): Long = (ponerEn.takeIf { it != 0 } ?: objeto?.equipo?.donde ?: 0).toLong()
        fun compraPara(bit: Long): Triple<Int, Compra, String>? {
            informe?.plan?.let { p ->
                val t = p.tienda
                if (p.indice == null && t != null && p in usadas == false && mascara(p.objeto, p.ponerEn) and bit != 0L) {
                    usadas += p; return Triple(p.objeto.id, Compra(p.objeto.id, p.ponerEn.takeIf { it != 0 } ?: bit.toInt(), t, p.precio), p.razon)
                }
            }
            informe?.build?.lineas?.firstOrNull { ln ->
                ln.estado == roidle.nucleo.EquipoDeBuild.Estado.COMPRAR && ln.tienda != null && ln !in usadas &&
                    (ln.ponerEn.takeIf { it != 0 } ?: ln.ranura.mascara).toLong() and bit != 0L
            }?.let { ln -> usadas += ln; return Triple(ln.objeto, Compra(ln.objeto, ln.ponerEn.takeIf { it != 0 } ?: bit.toInt(), ln.tienda!!, ln.precio), ln.texto) }
            return null
        }
        fun caePara(bit: Long): roidle.nucleo.EquipoDeBuild.Linea? = informe?.build?.lineas?.firstOrNull { ln ->
            (ln.estado == roidle.nucleo.EquipoDeBuild.Estado.CAE || ln.estado == roidle.nucleo.EquipoDeBuild.Estado.OTRA_FUENTE) && ln !in usadas &&
                (ln.ponerEn.takeIf { it != 0 } ?: ln.ranura.mascara).toLong() and bit != 0L
        }?.also { usadas += it }

        val filas = ArrayList<Pair<Int, FilaEquipo>>()
        RANURAS.forEachIndexed { orden, (bit, ranura) ->
            // Las visuales (ranuras 1024 en adelante: el Aura del Alfa, el Espíritu Olímpico…) no son de ninguna de estas: antes
            // `RANURAS.first` lanzaba con una puesta y la pantalla entera dejaba de armarse (v1.202).
            val o = puestas.firstOrNull { p -> RANURAS.firstOrNull { it.first and p.puesto != 0L }?.first == bit }
            // El lugar del escudo, con un arma (v1.385; [roidle.nucleo.DosArmas]): la de la mano izquierda.
            val nombreRanura = if (bit == 0x020L && (o?.let { p -> roidle.nucleo.DosArmas.cabe(d.objeto(p.itemId)?.equipo) }
                    ?: informe?.build?.lineas.orEmpty().any { it.ranura == roidle.nucleo.RanuraDeBuild.SEGUNDA_ARMA })) "Arma (mano izquierda)" else ranura
            val clave = "${x.clave}|$bit"
            val compra = compraPara(bit)
            val mejor = compra?.let { (id, c, _) ->
                compras[clave] = c
                val obj = d.objeto(id)
                MejorOpcionVista(obj?.nombre ?: "Objeto $id", "${miles(c.precio.toLong())} z", datosDe(obj).orEmpty(), c.tienda.nombre, id)
            }
            if (o != null) {
                val obj = d.objeto(o.itemId)
                val cae = if (mejor == null) caePara(bit) else null
                filas += orden to FilaEquipo(clave, nombreRanura, obj?.nombre ?: "Objeto ${o.itemId}", o.refino, o.itemId, o.indice, datosDe(obj),
                    o.cartasPuestas.size, if (mejor != null) EstadoFila.MEJORA else EstadoFila.OK,
                    nota = if (mejor != null) "mejor en tienda" else if (obj?.equipo?.refinable == false) "no se refina" else null,
                    forja = forjaDe(x, o, obj), mejor = mejor, sugerencia = cae?.let { sugerenciaDe(it) },
                    refinando = refinos.values.any { it.clave == x.clave && it.indice == o.indice })
            } else if (ocupado and bit == 0L) {
                // Vacía: solo si hay algo que conviene ponerle (comprarlo o cazarlo).
                val cae = if (mejor == null) caePara(bit) else null
                if (mejor != null || cae != null) {
                    filas += orden to FilaEquipo(clave, nombreRanura, "Vacío", 0, null, null, null, 0,
                        if (mejor != null) EstadoFila.MEJORA else EstadoFila.VACIO,
                        nota = if (mejor != null) "${mejor.nombre} en tienda" else cae?.let { notaCae(it.objeto) },
                        mejor = mejor, sugerencia = cae?.let { sugerenciaDe(it) })
                }
            }
        }
        municionDe(x, l)?.let { filas += RANURAS.size to it }
        return filas.sortedBy { it.first }.map { it.second }
    }

    private fun forjaDe(x: Personaje, o: roidle.nucleo.EnMochila, obj: roidle.nucleo.DatosDelJuego.Objeto?): RefinoVista? {
        val eq = obj?.equipo ?: return null
        val tabla = Registro.datos.refino ?: return null
        if (!eq.refinable) return null
        val paso = tabla.siguiente(eq, o.refino)
        val seguro = paso?.seguroHasta ?: tabla.siguiente(eq, 0)?.seguroHasta ?: 0
        val limite = Preferencias.hastaQueRefino(act, x.nombre, o).coerceIn(0, tabla.tope)
        return RefinoVista(seguro, tabla.tope, limite, paso?.let { p ->
            val tengo = cantidad(x.mochila, p.material) + (roidle.nucleo.PlanDeRefino.deLaCuenta(p.material)?.let { cantidad(x.mochila, it) } ?: 0)
            PasoRefinoVista(p.a, p.chancePct, p.bajaPct, p.material, Registro.datos.objeto(p.material)?.nombre ?: "Material", p.porIntento, p.zeny.toLong(), tengo)
        }, roidle.nucleo.CartasQuePierden.aviso(o, Registro.datos)?.replaceFirstChar { it.uppercase() }?.plus("."))
    }

    private fun sugerenciaDe(ln: roidle.nucleo.EquipoDeBuild.Linea): SugerenciaVista {
        val obj = Registro.datos.objeto(ln.objeto)
        return SugerenciaVista(obj?.nombre ?: "Objeto ${ln.objeto}", ln.texto.replaceFirstChar { it.uppercase() }, ln.objeto.takeIf { obj?.dondeCae?.isNotEmpty() == true })
    }

    private fun notaCae(id: Int): String =
        Registro.datos.objeto(id)?.dondeCae?.filter { !it.legendario }?.maxByOrNull { it.por100 }?.let { "cae en ${nombreMapa(it.mapa) ?: it.mapa}" } ?: "le falta"

    /** La fila de la munición (solo si su arma la usa). */
    private fun municionDe(x: Personaje, l: roidle.nucleo.Luchador?): FilaEquipo? {
        l ?: return null
        if (l.armaTipo in setOf("Musical", "Whip")) return null
        val fam = roidle.nucleo.Municion.familia(l.armaTipo) ?: return null
        val que = roidle.nucleo.Municion.nombreFamilia(l.armaTipo)
        val puesta = x.mochila.firstOrNull { it.equipado && it.puesto and 0x8000L != 0L }
        val total = roidle.nucleo.Municion.quedan(x.mochila, fam.keys)
        val clave = "${x.clave}|${0x8000}"
        if (puesta != null) {
            val obj = Registro.datos.objeto(puesta.itemId)
            return FilaEquipo(clave, "Munición", obj?.nombre ?: que.replaceFirstChar { it.uppercase() }, 0, puesta.itemId, puesta.indice,
                fam[puesta.itemId]?.let { "ATQ +${it.atk}" }, 0, EstadoFila.OK, nota = "×${miles(total.toLong())}",
                comprar = if (total < 100) "Comprar $que" else null)
        }
        return FilaEquipo(clave, "Munición", if (total > 0) "Sin poner" else "Sin $que", 0, null, null, null, 0, EstadoFila.VACIO,
            nota = if (total > 0) "×${miles(total.toLong())} en la mochila" else "se acabaron", comprar = "Comprar $que")
    }

    private fun datosDe(o: roidle.nucleo.DatosDelJuego.Objeto?): String? {
        o ?: return null
        val e = o.equipo
        val partes = ArrayList<String>()
        if (e != null && e.atk > 0) partes += "ATQ ${e.atk}"
        if (e != null && e.def > 0) partes += "DEF ${e.def}"
        o.bonus.entries.sortedByDescending { abs(it.value) }.take(2).forEach { (k, v) -> partes += "${nombreBono(k)} ${if (v > 0) "+" else ""}$v" }
        if (partes.isEmpty() && e != null && e.grupo == "Weapon") partes += "Arma Nv ${e.nivel}"
        return partes.joinToString(" · ").ifBlank { null }
    }

    private fun nombreBono(k: String): String = when (k.lowercase()) {
        "for", "str" -> "FUE"; "agi" -> "AGI"; "vit" -> "VIT"; "int" -> "INT"; "des", "dex" -> "DES"; "sor", "luk" -> "SUE"
        "mdef" -> "MDEF"; "matk" -> "MATQ"; "hp", "hpmax" -> "HP"; "sp", "spmax" -> "SP"; "flee", "esquiva" -> "FLEE"; "hit", "precisao" -> "HIT"
        "crit", "critico" -> "CRIT"; "aspd" -> "ASPD"; else -> k.uppercase()
    }

    private fun cantidad(mo: List<roidle.nucleo.EnMochila>, id: Int): Int = mo.filter { it.itemId == id }.sumOf { it.cantidad }

    // ── Build y habilidades ──────────────────────────────────────────────────────────────────────

    private fun buildDe(x: Personaje): BuildVista? {
        val b = x.build ?: return null
        val nivel = x.nivel?.toInt() ?: 1
        val f = b.fase(nivel)
        val atr = (x as? PersonajeAcompanante)?.a?.atributos ?: Registro.atributos.takeIf { x.ranura == null }
        val nombres = listOf("FUE", "AGI", "VIT", "INT", "DES", "SUE")
        val atributos = if (f != null) nombres.mapIndexed { i, n -> AtributoVista(n, atr?.lista()?.getOrNull(i) ?: 0, f.objetivo.lista()[i]) } else emptyList()
        val niveles = x.skills.associate { it.id to it.nivel }
        val sigue = roidle.nucleo.SeguirBuild.siguienteHabilidad(b, niveles)?.let { "${it.nombre.ifBlank { "Habilidad ${it.id}" }} Nv ${it.nivel} · tiene ${niveles[it.id] ?: 0}" }
        return BuildVista(b.nombre, x.buildPorTi(act.almacenes), f?.let { "hasta Nv ${it.hasta}" }, atributos, sigue, x.puntosAtributo,
            GuiaParaPantalla.tiersDe(Registro.datos, b), b.id, b.oficial)
    }

    private fun habilidadesDe(x: Personaje): List<HabilidadVista> {
        val cfg = x.config
        val rotacion = cfg?.let { EditarConfig.skillsDe(it) }.orEmpty().toSet()
        val apoyos = cfg?.optJSONObject("suporte")?.optJSONArray("lista")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.optInt("skillId") } }.orEmpty().toSet()
        val pasivas = Registro.datos.pasivas
        // Las patadas del Taekwon salen solas de los golpes y sus posturas trabajan sin estar en ninguna lista (v1.391: decía «Sin uso»).
        val clase = roidle.nucleo.AjustesDelJuego.clase(x.claseId)
        val niveles = x.skills.associate { it.id to it.nivel }
        val patadas = roidle.nucleo.PatadasDeTaekwon.salenCon(cfg, clase, niveles).map { it.patada }
        val solas = roidle.nucleo.PatadasDeTaekwon.solas(cfg, clase, niveles)
        return x.skills.filter { it.nivel > 0 }.map { s ->
            HabilidadVista(s.nombre.ifBlank { "Habilidad ${s.id}" }, s.nivel, when {
                s.id in rotacion || s.id in patadas -> UsoHabilidad.ATAQUE
                s.id in apoyos -> UsoHabilidad.APOYO
                s.id in pasivas || s.id in solas -> UsoHabilidad.PASIVA
                else -> UsoHabilidad.SIN_USO
            })
        }.sortedBy { it.uso.ordinal }
    }

    // ── Mochila ──────────────────────────────────────────────────────────────────────────────────

    private val mochilas = HashMap<String, Pair<String, List<FilaMochila>>>()

    private fun mochilaDe(x: Personaje): List<FilaMochila> {
        val firma = "${System.identityHashCode(x.mochila)}|${Registro.versionDeVenta()}|${System.identityHashCode(x.config)}"
        mochilas[x.clave]?.takeIf { it.first == firma }?.let { return it.second }
        val d = Registro.datos
        val refino = refinoIds()
        val filas = x.mochila.filter { !it.equipado }.groupBy { it.itemId }.map { (id, pilas) ->
            val obj = d.objeto(id)
            val n = pilas.sumOf { it.cantidad }
            val etiqueta = when {
                obj?.tipo == "Carta" -> EtiquetaObjeto.CARTA
                id in refino -> EtiquetaObjeto.REFINO
                else -> null
            }
            // Se vende si alguna pila se vende; si no, el porqué de la primera (v1.265).
            val motivos = pilas.map { x.motivoParaGuardar(it) }
            val vende = motivos.any { it == null }
            val precio = (obj?.ventaNpc ?: 0).toLong() * n
            Triple(FilaMochila(obj?.nombre ?: "Objeto $id", n, etiqueta, if (!vende) "guardar" else if (precio > 0) "${miles(precio)} z" else "—",
                motivo = if (vende) null else motivos.firstOrNull()), etiqueta, precio)
        }.sortedWith(compareBy({ it.second?.ordinal ?: 9 }, { -it.third })).map { it.first }
        mochilas[x.clave] = firma to filas
        return filas
    }

    private fun refinoIds(): Set<Int> {
        val t = Registro.datos.refino
        return setOf(984, 985, 9000124, 9000125) + t?.brutos?.keys.orEmpty() + t?.brutos?.values.orEmpty()
    }

    // ── Misiones ─────────────────────────────────────────────────────────────────────────────────

    /**
     * Las misiones de [x] (v1.250): cada objetivo con lo que pide, cuánto lleva, dónde se hace y quiénes sueltan lo que hay que juntar;
     * si el piloto la hace o la tiene en su cola, y la recompensa. Primero la que hace el piloto, después las listas para entregar, las
     * de su cola y las demás. De la principal, también el paso de la Historia. Las del pase van con el pase ([paseDe]). Antes cada misión
     * era una barra con la suma de sus objetivos, y lo que se cazaba y dónde solo salía en Cuentas › Más ajustes, y solo de la principal.
     */
    private fun misionesDe(x: Personaje): List<MisionVista> {
        val midiendo = midiendo(x)
        var cola = colaDelPiloto()
        var haciendo = Registro.pilotoMision ?: Registro.piloto.actual
        // Las de un acompañante van en la cola del piloto como «grupo:ranura:misión».
        fun enPiloto(id: String) = x.ranura?.let { "grupo:$it:$id" } ?: id
        // Su propio piloto de misiones (v1.264): lo que hace él (aceptar, entregar, sus escenas) mientras el grupo caza lo suyo.
        val a = (x as? PersonajeAcompanante)?.a
        // La que sigue a la líder de otro grupo (v1.292): sus misiones las caza su grupo, en el piloto de esa líder (antes se miraba el de la
        // cuenta del lugar 0, y salían como si nadie las hiciera).
        val suLider = a?.sigueA?.let { Acompanantes.de(it) }
        if (suLider != null) { cola = suLider.piloto.cola.toList(); haciendo = suLider.piloto.actual }
        val suCola = a?.piloto?.cola?.toList().orEmpty()
        // Su piloto (v1.269: «Hacer» y «Quitar» en cada misión): el de él o, de la principal, el suyo.
        val propia = if (a != null) suCola else Registro.piloto.cola.toList()
        // Por su cuenta (v1.269): la que su piloto hace ahora, él solo (la caza, la acepta o la entrega).
        val suyaAhora = a?.takeIf { it.eligeSuMapa && it.piloto.activo }?.pilotoTextos?.keys?.firstOrNull()
        fun estado(pid: String, suyo: String): Pair<PilotoMision, Int> {
            val pos = cola.indexOf(pid)
            return when {
                // El grupo lo lleva el otro teléfono (v1.385): la que caza ahora la dice él; las demás esperan.
                pos >= 0 && suLider == null && ConOtroTelefono.sigue -> (if (ConOtroTelefono.cazaAhora(x.quien, suyo)) PilotoMision.HACIENDO else PilotoMision.EN_COLA) to pos + 1
                pos >= 0 && (pid == haciendo || (pos == 0 && (haciendo == null || haciendo !in cola))) -> PilotoMision.HACIENDO to pos + 1
                pos >= 0 -> PilotoMision.EN_COLA to pos + 1
                suyaAhora != null && suyo == suyaAhora -> PilotoMision.HACIENDO to 1
                suyo in suCola -> PilotoMision.SU_PILOTO to 0
                else -> PilotoMision.NO to 0
            }
        }
        /** Lo que dice su piloto de esa misión, si no la está cazando el grupo (eso ya lo dicen los objetivos; por su cuenta, sí: dónde la caza). */
        fun deSuPiloto(id: String, piloto: PilotoMision) = a?.pilotoTextos?.get(id)?.takeIf {
            it.isNotBlank() && (piloto == PilotoMision.SU_PILOTO || (piloto == PilotoMision.HACIENDO && a?.eligeSuMapa == true))
        }
        val l = ArrayList<MisionVista>()
        val historia = if (x.ranura == null) Registro.historia else a?.historia
        historia?.let { h ->
            val (piloto, pos) = estado(enPiloto(roidle.nucleo.PilotoDeMisiones.HISTORIA), roidle.nucleo.PilotoDeMisiones.HISTORIA)
            val paso = h.actual
            // Sin paso: solo si el piloto la tiene en su cola, con lo que espera (el capítulo que sigue, el nivel).
            if (paso == null) {
                if (piloto != PilotoMision.NO) l += MisionVista("historia", h.capitulo.ifBlank { "Historia" }, "Historia", 0, 1, false, piloto = piloto, enCola = pos,
                    nota = h.espera, entregable = false, quitar = roidle.nucleo.PilotoDeMisiones.HISTORIA in propia)
                return@let
            }
            val objetivos = objetivosDePaso(x.clave, paso, midiendo)
            l += MisionVista("historia", h.capitulo.ifBlank { "Historia" }, "Historia", objetivos.sumOf { minOf(it.actual ?: 0L, it.total ?: 0L) }.toInt(),
                objetivos.sumOf { it.total ?: 0L }.toInt().coerceAtLeast(1), false, objetivos, piloto = piloto, enCola = pos,
                nota = listOfNotNull(paso.recusa, paso.recusaViaje).firstOrNull()?.let { it.trimEnd('.').replaceFirstChar { c -> c.uppercase() } + "." }
                    ?: deSuPiloto(roidle.nucleo.PilotoDeMisiones.HISTORIA, piloto),
                entregable = false, hacer = roidle.nucleo.PilotoDeMisiones.HISTORIA !in propia && !h.terminada,
                quitar = roidle.nucleo.PilotoDeMisiones.HISTORIA in propia)
        }
        // La Jornada que el piloto hace solo (v1.276): solo la del mapa que caza ahora (las demás, en una línea arriba: [pilotoDe]). Antes salían
        // todas las empezadas, cada una con «Hacer».
        val jornadaSola = tomaSolo(x)
        x.misiones?.misiones.orEmpty().filter { it.aceptada || enPiloto(it.id) in cola || it.id in suCola }
            .filter { m -> !(jornadaSola && m.origen == "jornada" && !m.lista && enPiloto(m.id) !in cola && m.id !in suCola) }.forEach { m ->
            val (piloto, pos) = estado(enPiloto(m.id), m.id)
            val conMeta = m.objetivos.filter { (it.total ?: 0L) > 0L }
            val meta = conMeta.sumOf { it.total ?: 0L }
            val hecho = conMeta.sumOf { minOf(it.actual ?: 0L, it.total ?: 0L) }
            l += MisionVista(m.id, m.nombre, tipoDeMision(m.origen), if (meta > 0) hecho.toInt() else if (m.lista) 1 else 0, if (meta > 0) meta.toInt() else 1, m.lista,
                objetivos = m.objetivos.map { objetivoVista("${x.clave}|${m.id}|${it.id}", it, midiendo) },
                recompensa = m.recompensas.filter { it.isNotBlank() }.take(3).joinToString(" · ").ifBlank { null },
                piloto = piloto, enCola = pos, nota = deSuPiloto(m.id, piloto) ?: notaDeMision(m, m.id in propia, jornadaSola, x.ranura != null), entregable = m.lista && m.origen != "jornada",
                hacer = m.id !in propia && !m.lista, quitar = m.id in propia)
        }
        return l.sortedWith(compareBy({ when {
            it.piloto == PilotoMision.HACIENDO -> 0
            it.lista -> 1
            it.piloto == PilotoMision.EN_COLA || it.piloto == PilotoMision.SU_PILOTO -> 2
            else -> 3
        } }, { it.enCola }))
    }

    /** La cola del piloto de misiones (vacía si la principal no va con la app: sin ella el piloto no lleva a nadie). */
    private fun colaDelPiloto(): List<String> =
        if (Caza.ranurasIndividuales == null && Registro.paso == Paso.CAZANDO) Registro.piloto.cola.toList() else emptyList()

    // ── Cada uno por su cuenta (v1.269) ──────────────────────────────────────────────────────────

    /** Cómo juega la cuenta [a] (su ficha): si juega sola (o lleva un grupo que no es el primero), su mapa. */
    private fun porSuCuentaDe(a: Acompanante): PorSuCuentaVista {
        val indep = a.independiente
        fun nombre(m: String) = nombreMapa(m) ?: m
        return PorSuCuentaVista(
            independiente = indep,
            mapa = a.mapaPropioTexto.ifBlank { null }?.takeIf { indep },
            propuesto = a.mapaPropuesto?.takeIf { indep && a.mapaFijado == null }?.let { nombre(it) },
            fijado = a.mapaFijado?.takeIf { indep }?.let { nombre(it) },
            // Con el pase, las cartas o el equipo encendidos y nada de eso que cazar (v1.274): por qué.
            loSuyo = a.objetivoMotivo.ifBlank { null }?.takeIf { indep && a.mapaDeSuObjetivo == null && a.mapaFijado == null },
            // Con su grupo pero cazando aparte (v1.287; v1.292, también en otro grupo): su mapa no es el del grupo.
            aparte = a.aparte?.takeIf { !a.eligeSuMapa }?.mapa,
        )
    }

    /**
     * El piloto de misiones de [x] (el suyo o, de la principal, el de ella): qué hace, si está en pausa, cuántas lleva, su Historia y (v1.276) lo
     * que falta de la Jornada, que hace solo.
     */
    private fun pilotoDe(x: Personaje): PilotoVista {
        val a = (x as? PersonajeAcompanante)?.a
        val p = a?.piloto ?: Registro.piloto
        val cola = p.cola.toList()
        val historia = if (a != null) a.historia else Registro.historia
        val texto = (if (a != null) a.pilotoTexto else Registro.pilotoTexto).ifBlank { null }
        val jornada = x.misiones?.takeIf { tomaSolo(x) }?.let { l ->
            val (n, mapas) = roidle.nucleo.PlanDeMisiones.jornadaPendiente(l, p, quienEnPantalla(x))
            if (n == 0) null else "La Jornada de Midgard: faltan $n misi${if (n == 1) "ón" else "ones"} en $mapas mapa${if (mapas == 1) "" else "s"}. " +
                (if (a == null) "El piloto las hace" else "Su piloto las hace") + " solo, un mapa a la vez, cuando no hay otra cosa que cazar."
        }
        return PilotoVista(texto, p.pausado, cola.size, roidle.nucleo.PilotoDeMisiones.HISTORIA in cola, historia != null && !historia.terminada, jornada)
    }

    /**
     * Si el piloto de [x] toma misiones solo (v1.276): «Hacer las misiones solas» encendido y su plan corre: la principal (fuera del grupo de
     * otro líder, que decide el mapa) o quien juega por su cuenta. Los que van con el grupo hacen lo que hace la principal y, desde la v1.278,
     * toman solo lo suyo que no es de relleno (su Jornada no: avanza con lo que caza el grupo), así que aquí no cuentan.
     */
    private fun tomaSolo(x: Personaje): Boolean {
        // Con el interruptor de Ajustes y el suyo (v1.281: se apaga para uno en su ficha).
        if (!Preferencias.haceSolo(act, "misiones", x.nombre)) return false
        val a = (x as? PersonajeAcompanante)?.a ?: return !Registro.grupoMiembro
        return a.eligeSuMapa
    }

    /** Lo que el plan de misiones sabe de [x], para la pantalla (v1.276): su nivel, su mochila, su mapa, el catálogo, las tiendas y los MVP. */
    private fun quienEnPantalla(x: Personaje) = roidle.nucleo.PlanDeMisiones.Quien((x.nivel ?: 0L).toInt(), Registro.catalogo, Registro.datos.tiendas,
        enMochila = { id -> x.mochila.filter { it.itemId == id && !it.equipado }.sumOf { it.cantidad } }, mapaActual = x.mapa,
        esMvp = { Registro.datos.monstruos[it]?.jefe == true })

    /**
     * Las misiones que [x] puede empezar (v1.269): las que todavía no aceptó y el juego deja aceptar (o espera: sin vaga, la recarga; el piloto
     * las acepta cuando se pueda), sin las bloqueadas ni las que ya están en su piloto. Con «Hacer», su piloto la acepta, la caza y la entrega.
     * Desde la v1.276, si su piloto las toma solo ([tomaSolo]), sin lo que va a hacer por su cuenta ([roidle.nucleo.PlanDeMisiones.loHaceSolo]):
     * quedan las que necesitan algo tuyo (un NPC, un contrato abandonado, lo que no puede hacer todavía) o que quitaste de su cola.
     */
    private fun paraEmpezarDe(x: Personaje): List<MisionVista> {
        val l = x.misiones ?: return emptyList()
        val lista = l.misiones
        val a = (x as? PersonajeAcompanante)?.a
        val piloto = a?.piloto ?: Registro.piloto
        val cola = piloto.cola.toList()
        val quien = if (tomaSolo(x)) quienEnPantalla(x) else null
        return lista.filter { m -> !m.aceptada && !m.lista && m.id !in cola && m.grupo != "Bloqueadas" &&
                (m.sePuedeAceptar || ((!m.ejecutable || m.rechazo != null) && m.estado == "disponivel")) &&
                (quien == null || !roidle.nucleo.PlanDeMisiones.loHaceSolo(m, l, piloto, quien)) }
            // La Jornada al final (v1.275): no hace falta empezarla (anda sola con lo que cazas) y son muchas.
            .sortedBy { if (it.origen == "jornada") 1 else 0 }
            .take(20)
            .map { m ->
                MisionVista(m.id, m.nombre, tipoDeMision(m.origen), 0, 1, false,
                    objetivos = m.objetivos.map { objetivoVista("${x.clave}|${m.id}|${it.id}", it, false) },
                    recompensa = m.recompensas.filter { it.isNotBlank() }.take(3).joinToString(" · ").ifBlank { null },
                    nota = notaDeJornada(m, solas = quien != null) ?: notaDeEntregado(m, quien != null) ?: m.rechazo?.let { it.trimEnd('.').replaceFirstChar { c -> c.uppercase() } + "." },
                    entregable = false, hacer = true)
            }
    }

    // ── Cuentas y grupos (v1.292) ────────────────────────────────────────────────────────────────────

    /** Dónde juega cada cuenta y cuáles están guardadas (sus lugares). */
    private fun repartoAhora(): Pair<roidle.nucleo.TusGrupos.Reparto, List<Int>> = Preferencias.reparto(act) to Credenciales.lugaresGuardados(act)

    /**
     * El orden de tus cuentas en la pantalla (v1.292): las de cada grupo, con su líder primero; después las solas y las apagadas. El mismo en
     * Inicio, en la barra de arriba y en Ajustes › Cuentas y grupos: así el lugar de cada una (que la app cambia al conectar) no se nota.
     */
    private fun ordenDeLugares(): List<Int> {
        val (r, cuentas) = repartoAhora()
        val l = ArrayList<Int>()
        for (n in 1..roidle.nucleo.TusGrupos.GRUPOS) {
            val lider = r.lider(n, cuentas)
            l += listOfNotNull(lider) + r.miembros(n, cuentas).filter { it != lider }
        }
        l += cuentas.filter { r.lugar(it) == roidle.nucleo.TusGrupos.SOLA }
        l += cuentas.filter { r.lugar(it) == roidle.nucleo.TusGrupos.APAGADA }
        return l
    }

    /**
     * El nombre de la cuenta del lugar [lugar]: su personaje (el que dio el juego, ahora o la última vez que entró ([Credenciales.quienEs], v1.377), o
     * el guardado; no una ranura) o, sin él, su usuario. El de ahora solo si es el mismo que se sabe: al cambiar las cuentas de lugar, el del lugar 0
     * tarda unos segundos en ser el nuevo.
     */
    private fun nombreDelLugar(lugar: Int): String {
        val q = Credenciales.quienEs(act, Credenciales.cuenta(act, lugar))
        val enJuego = (if (lugar == 0) Registro.nombrePersonaje.takeIf { Registro.activo && Caza.ranurasIndividuales == null }
            else Acompanantes.de(lugar - 1)?.nombre)?.trim()?.ifBlank { null }?.takeIf { q.porUsuario || it.equals(q.nombre, ignoreCase = true) }
        return enJuego ?: q.nombre.ifBlank { "Cuenta ${lugar + 1}" }
    }

    /** [q] en un renglón (v1.377): su personaje, su clase, su nivel y el icono de su clase; [mas], algo más que decir de ella. */
    private fun renglonDe(q: roidle.nucleo.QuienEs, lider: Boolean = false, titulo: String = "", mas: String = "") =
        QuienVista(q.nombre, listOf(q.detalle, mas).filter { it.isNotBlank() }.joinToString(" · "), iconoDeClase(q.clase), lider, titulo)

    /** El líder que juegas en el navegador, si conectaste así (null = no). */
    private fun liderDelNavegador(): String? =
        if (Caza.ranurasIndividuales != null) Preferencias.modoExterno(act)?.first?.ifBlank { null } ?: "tu líder" else null

    private fun papelDe(x: Personaje): roidle.nucleo.TusGrupos.Papel {
        val (r, cuentas) = repartoAhora()
        return roidle.nucleo.TusGrupos.papel(r, x.lugar, cuentas)
    }

    /** El grupo de [x] para la pantalla: 1 a 3 si va en un grupo armado; si no, sola. Con el líder en el navegador, todas van en el suyo. */
    private fun grupoEnPantalla(x: Personaje): Int {
        if (liderDelNavegador() != null) return 1
        return when (val p = papelDe(x)) {
            is roidle.nucleo.TusGrupos.Papel.Lider -> p.grupo
            is roidle.nucleo.TusGrupos.Papel.Sigue -> p.grupo
            else -> TusGruposVista.SOLA
        }
    }

    private fun lideraEnPantalla(x: Personaje): Boolean = liderDelNavegador() == null && lleva(papelDe(x), repartoAhora().first)

    /** Con ese [papel] lleva su grupo; en uno que lleva el otro teléfono (v1.385), nadie de aquí: la que va delante sigue al líder del otro. */
    private fun lleva(papel: roidle.nucleo.TusGrupos.Papel, r: roidle.nucleo.TusGrupos.Reparto): Boolean =
        papel is roidle.nucleo.TusGrupos.Papel.Lider && !r.grupo(papel.grupo).loLlevaElOtro

    /**
     * Lo que hace [x] en tus grupos, en palabras (su ficha): lo que elegiste en Cuentas y grupos y, si ahora hace otra cosa, por qué (la que
     * sigue a una líder que no está cazando juega sola mientras tanto).
     */
    private fun papelEnPantalla(x: Personaje): String {
        liderDelNavegador()?.let { return "Va con $it, que juegas en el navegador" }
        val (r, cuentas) = repartoAhora()
        val texto = roidle.nucleo.TusGrupos.queHace(r, x.lugar, cuentas, ::nombreDelLugar)
        val a = (x as? PersonajeAcompanante)?.a ?: return texto
        val p = roidle.nucleo.TusGrupos.papel(r, x.lugar, cuentas)
        // A su líder la juegas a mano (v1.306): la sigue igual, sin salir del grupo del juego.
        if (p is roidle.nucleo.TusGrupos.Papel.Sigue && a.liderAMano != null) return "$texto, que juegas a mano"
        if (p is roidle.nucleo.TusGrupos.Papel.Sigue && p.lider != 0 && a.paso == Paso.CAZANDO && a.independiente && a.sigueA == null && !a.lideraGrupo && a.liderAMano == null)
            return "$texto · por ahora sola: ${nombreDelLugar(p.lider)} no está cazando"
        return texto
    }

    /**
     * Cuentas y grupos (v1.292, Ajustes; Angel: «No trates a la primer cuenta como cuenta principal. Se deberá poder hacer más de un grupo […] y
     * poder seleccionar a qué grupo pertenece cada uno»): cada cuenta guardada con su grupo y lo que hace, aunque no esté conectada, y cada grupo
     * con su líder, su nombre, sus reglas y cómo está en el juego. Null sin cuentas guardadas.
     */
    private fun gruposVista(vistas: List<VistaPersonaje>, alla: List<VistaPersonaje>, m: Preferencias.AMano): TusGruposVista? {
        val (r, cuentas) = repartoAhora()
        if (cuentas.isEmpty()) return null
        val enPantalla = vistas.associateBy { it.lugar }
        val filas = ordenDeLugares().map { l ->
            val v = enPantalla[l]
            val p = roidle.nucleo.TusGrupos.papel(r, l, cuentas)
            val grupo = r.lugar(l)
            val cuenta = Credenciales.cuenta(act, l)
            // Su clase y su nivel: los de ahora o, sin conectar, los de la última vez que entró (v1.377; antes, solo «Guardada» o «Sin conectar»).
            val q = Credenciales.quienEs(act, cuenta)
            val clase = listOfNotNull(v?.claseNombre?.takeIf { it.isNotBlank() }, v?.nivelBase?.let { "Nv $it" }).joinToString(" · ").ifBlank { q.detalle }
            val sinConectar = Registro.activo && v == null && grupo != roidle.nucleo.TusGrupos.APAGADA
            CuentaEnGruposVista(
                lugar = l, clave = v?.clave, nombre = v?.nombre?.takeIf { it.isNotBlank() && !it.startsWith("Cuenta ") } ?: nombreDelLugar(l),
                detalle = when {
                    clase.isNotBlank() -> clase + if (sinConectar) " · sin conectar" else ""
                    grupo == roidle.nucleo.TusGrupos.APAGADA -> "Apagada"
                    Registro.activo -> "Sin conectar"
                    else -> "Guardada"
                },
                icono = v?.icono?.takeIf { it != "user" } ?: iconoDeClase(q.clase), grupo = grupo, lider = lleva(p, r),
                queHace = roidle.nucleo.TusGrupos.queHace(r, l, cuentas, ::nombreDelLugar),
                conectada = v?.conectado == true,
                soloApoyo = Credenciales.soloApoyoDelLugar(act, l),
                puedeApoyar = p is roidle.nucleo.TusGrupos.Papel.Sigue,
                aMano = if (l == 0) m.principal.isNotBlank() else (l - 1) in m.acompanantes,
                id = cuenta.usuario.trim().lowercase() + "|" + cuenta.personaje.trim().lowercase(),
                clase = clase,
            )
        }
        // Los grupos que creaste o que tienen cuentas (v1.301: también los que todavía no tienen ninguna).
        val grupos = r.existentes(cuentas).map { n ->
            val g = r.grupo(n)
            val lider = r.lider(n, cuentas)
            val armado = r.armado(n, cuentas)
            val (enJuego, estado) = if (armado && lider != null) estadoDelGrupo(lider) else null to null
            // Lo de sus cuentas que cazan con la app (sumado solo dentro del grupo: cada grupo caza en su mapa).
            // En dos teléfonos (v1.386), también las del otro.
            val delOtro = alla.filter { it.grupo == n }
            val delGrupo = (r.miembros(n, cuentas).mapNotNull { enPantalla[it] } + delOtro).filter { it.conectado && it.expHoraValor != null }
            val exp = delGrupo.mapNotNull { it.expHoraValor }.takeIf { armado && it.isNotEmpty() }?.sum()
            GrupoVista(n, g.nombre, roidle.nucleo.TusGrupos.nombre(r, n), if (g.loLlevaElOtro) ConOtroTelefono.quien else lider?.let { nombreDelLugar(it) }.orEmpty(),
                armado, g.expRepartida, g.botinComun,
                nombreAhora = enJuego?.takeIf { it.enGrupo }?.nombre?.trim()?.ifBlank { null },
                estado = estado,
                mapa = lider?.let { enPantalla[it] }?.takeIf { it.conectado && armado }?.resumen?.mapa,
                expHora = exp?.let { (if (delGrupo.any { it.expCalculada }) "≈" else "") + compacto(it) },
                lugarLider = lider, dosTelefonos = dosTelefonosDe(g, armado)?.copy(conFichas = delOtro.isNotEmpty()))
        }
        return TusGruposVista(filas, grupos, roidle.nucleo.TusGrupos.resumen(r, cuentas), porLider = liderDelNavegador() != null,
            titulos = (1..roidle.nucleo.TusGrupos.GRUPOS).map { roidle.nucleo.TusGrupos.nombre(r, it) }, nuevo = r.paraCrear(cuentas))
    }

    /**
     * El grupo [g] repartido en dos teléfonos (v1.385), para su tarjeta y su hoja: su código, las del otro teléfono que ya están en él, si los pilotos van
     * sincronizados y cómo va, en palabras (lo del grupo en el juego y lo del enlace por el wifi). Null si todas sus cuentas van en este.
     */
    private fun dosTelefonosDe(g: roidle.nucleo.TusGrupos.Grupo, armado: Boolean): DosTelefonosVista? {
        val codigo = g.codigo ?: return null
        val v = DosTelefonosVista(!g.loLlevaElOtro, codigo, g.contrasena)
        if (!Registro.activo || !armado) return v
        if (liderDelNavegador() != null) return v.copy(notas = listOf(NotaDelGrupo("Con el líder en el navegador este grupo no va en dos teléfonos: vale cuando conectes en la app.")))
        if (!ConOtroTelefono.enDos) return v
        val enlace = ConOtroTelefono.enlace
        val alla = ConOtroTelefono.alla.sortedByDescending { it.lider }.map { m ->
            QuienVista(m.nombre, listOfNotNull(m.clase.takeIf { it > 0 }?.let { Registro.claseNombre(it) }, m.nivel.takeIf { it > 0 }?.let { "Nv $it" }, "fuera del juego".takeIf { !m.online }).joinToString(" · "),
                iconoDeClase(m.clase), m.lider)
        }
        val nota = ConOtroTelefono.nota?.let { NotaDelGrupo(it.texto, it.problema) }
        // Sincronizados, la nota ya lo dice; si no, qué falta para que lo estén (con las del otro ya en el grupo o con algo que arreglar).
        val delEnlace = NotaDelGrupo(enlace.texto, enlace.problema).takeIf { it.texto.isNotBlank() && enlace.estado != Sincronia.Estado.JUNTOS && (alla.isNotEmpty() || enlace.problema) }
        val plan = if (g.loLlevaElOtro) Caza.planDelTelefonoPrincipal()?.let { p ->
            PlanRemotoVista(p.personaje, p.clase, p.nivel, p.mapaNombre, p.atributos.toList().sortedBy { it.first }, p.habilidades.toList().sortedBy { it.first })
        } else null
        return v.copy(alla = alla, juntos = enlace.juntos, notas = listOfNotNull(nota, delEnlace, porActualizar()), plan = plan)
    }

    /**
     * Cómo está en el juego el grupo que lleva la cuenta del lugar [lider] (v1.285 para el de antes; v1.292 cada uno): su estado y, en palabras,
     * por qué todavía no está armado (con qué nombre lo pide y qué contestó el juego), quién está y no es tuyo (v1.379) y quién falta y por qué. Sin
     * los que faltan porque lo elegiste (a mano, sola). Nada si la app no está conectada.
     */
    private fun estadoDelGrupo(lider: Int): Pair<roidle.nucleo.EstadoDeGrupo?, String?> {
        if (!Registro.activo || liderDelNavegador() != null) return null to null
        val (e, sinArmar, faltan) = if (lider == 0) Triple(Registro.grupo, Registro.grupoSinArmar, Registro.faltanEnGrupo)
            else Acompanantes.de(lider - 1)?.takeIf { it.lideraGrupo }?.let { a -> Triple(a.grupo, a.porQueNoHaySuGrupo, a.faltanEnSuGrupo) } ?: return null to null
        val que = sinArmar.trim().takeIf { it.isNotBlank() }?.let { it.replaceFirstChar { c -> c.uppercase() }.trimEnd('.') + "." }
        val quienes = faltan.filterNot { roidle.nucleo.CoordinadorDeGrupo.faltaPorEleccion(it) }.takeIf { it.isNotEmpty() && e?.enGrupo == true }
            ?.let { "Falta " + it.joinToString("; ") + "." }
        // Las dos cosas si pasan las dos (v1.379: con alguien en el grupo que no es tuyo no se decía quién falta).
        return e to listOfNotNull(que, quienes).takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    /** Después de cambiar tus grupos: el servicio se acomoda (o reconecta, si cambió la cuenta que lleva el autopiloto) y la pantalla se repinta. */
    private fun alCambiarTusGrupos() {
        ServicioCaza.reacomodar(act)
        pulso++
        Registro.avisarPantalla()
        refrescarYa()
    }

    /** « Para eso vuelvo a conectar todas (unos segundos).» si con [r] cambia la cuenta que lleva el autopiloto (y la app está conectada). */
    private fun siReconecta(r: roidle.nucleo.TusGrupos.Reparto, cuentas: List<Int>): String {
        val x = roidle.nucleo.TusGrupos.conductora(r, cuentas)
        return if (Registro.activo && liderDelNavegador() == null && Caza.aMano(act.almacenes).nadie && x != null && x != 0)
            " Para eso vuelvo a conectar todas (unos segundos)." else ""
    }

    override fun grupoDeCuenta(lugar: Int, grupo: Int): String? {
        val (r, cuentas) = repartoAhora()
        if (lugar !in cuentas) return "Esa cuenta ya no está guardada."
        val valido = grupo == roidle.nucleo.TusGrupos.APAGADA || grupo == roidle.nucleo.TusGrupos.SOLA || grupo in 1..roidle.nucleo.TusGrupos.GRUPOS
        if (!valido || r.lugar(lugar) == grupo) return null
        val nuevo = r.conLugar(lugar, grupo)
        if (nuevo.conectan(cuentas).isEmpty()) return "Deja al menos una cuenta encendida: si no, no se conecta ninguna."
        val antes = r.lugar(lugar)
        Preferencias.guardarReparto(act, nuevo)
        val extra = siReconecta(nuevo, cuentas)
        alCambiarTusGrupos()
        val quien = nombreDelLugar(lugar)
        val texto = when (val p = roidle.nucleo.TusGrupos.papel(nuevo, lugar, cuentas)) {
            roidle.nucleo.TusGrupos.Papel.Apagada -> "$quien no se conecta" + if (Registro.activo) ": la desconecto." else "."
            is roidle.nucleo.TusGrupos.Papel.Lider -> "$quien va en ${roidle.nucleo.TusGrupos.nombre(nuevo, p.grupo)}" +
                if (nuevo.grupo(p.grupo).loLlevaElOtro) ": sigue al líder del otro teléfono." else " y lo lleva: elige el mapa y arma el grupo en el juego."
            is roidle.nucleo.TusGrupos.Papel.Sigue -> "$quien va en ${roidle.nucleo.TusGrupos.nombre(nuevo, p.grupo)}: " +
                (if (nuevo.grupo(p.grupo).loLlevaElOtro) "sigue al líder del otro teléfono." else "sigue a ${nombreDelLugar(p.lider)}.")
            roidle.nucleo.TusGrupos.Papel.Sola -> if (grupo in 1..roidle.nucleo.TusGrupos.GRUPOS)
                "$quien va en ${roidle.nucleo.TusGrupos.nombre(nuevo, grupo)}. Con una sola cuenta no se arma: juega sola hasta que pongas otra."
                else "$quien juega sola: elige su mapa y hace sus misiones."
        }
        // La que queda sola en el grupo de donde salió: el grupo se deshace.
        val quedo = antes.takeIf { it in 1..roidle.nucleo.TusGrupos.GRUPOS && r.armado(it, cuentas) && !nuevo.armado(it, cuentas) }
            ?.let { n -> nuevo.miembros(n, cuentas).singleOrNull() }
            ?.let { " ${nombreDelLugar(it)} queda sola en ${roidle.nucleo.TusGrupos.nombre(nuevo, antes)}: juega sola hasta que pongas otra." } ?: ""
        val navegador = if (liderDelNavegador() != null) " Ahora van con el líder del navegador: vale cuando conectes en la app." else ""
        return texto + quedo + extra + navegador
    }

    override fun liderDeGrupo(lugar: Int): String? {
        val (r, cuentas) = repartoAhora()
        val n = r.lugar(lugar).takeIf { it in 1..roidle.nucleo.TusGrupos.GRUPOS } ?: return "Primero ponla en un grupo."
        if (r.lider(n, cuentas) == lugar) return null
        val nuevo = r.conLider(lugar)
        Preferencias.guardarReparto(act, nuevo)
        // El líder caza: «Solo apoyo» es para las que lo siguen.
        val eraApoyo = Credenciales.soloApoyoDelLugar(act, lugar)
        if (eraApoyo) { Credenciales.guardarSoloApoyoDelLugar(act, lugar, false); if (lugar > 0) Caza.actualizarRol(lugar - 1, false) }
        val extra = siReconecta(nuevo, cuentas)
        alCambiarTusGrupos()
        // Lo lleva el otro teléfono (v1.385): la elegida va delante de las de aquí.
        return if (nuevo.grupo(n).loLlevaElOtro) "${nombreDelLugar(lugar)} va delante aquí: sigue al líder del otro teléfono y, si ese falta, lleva el grupo mientras tanto.$extra"
            else "${nombreDelLugar(lugar)} lleva ${roidle.nucleo.TusGrupos.nombre(nuevo, n)}: elige el mapa y arma el grupo; las demás la siguen." +
            (if (eraApoyo) " Ya no va solo de apoyo: el líder caza." else "") + extra
    }

    override fun nombreDeGrupo(numero: Int, nombre: String): String? {
        val (r, cuentas) = repartoAhora()
        if (numero !in 1..roidle.nucleo.TusGrupos.GRUPOS) return null
        val g = r.grupo(numero)
        val nuevo = roidle.nucleo.NombreDelGrupo.limpio(nombre)
        if (nuevo == g.nombre) return null
        Preferencias.guardarReparto(act, r.conGrupo(g.copy(nombre = nuevo)))
        alCambiarTusGrupos()
        Registro.anotar("Grupo $numero: " + (if (nuevo.isEmpty()) "vuelve a llamarse como su líder." else "se va a llamar «$nuevo»."))
        val como = if (nuevo.isEmpty()) "como su líder" else "«$nuevo»"
        val armadoAhora = r.lider(numero, cuentas)?.let { estadoDelGrupo(it).first }?.takeIf { it.enGrupo }?.nombre?.trim().orEmpty()
        return when {
            !r.armado(numero, cuentas) -> "Guardado: el grupo se va a llamar $como cuando tenga 2 cuentas."
            !Registro.activo -> "Guardado: el grupo se va a llamar $como al conectar."
            nuevo.isNotEmpty() && armadoAhora.isNotEmpty() && armadoAhora != nuevo ->
                "El grupo se va a llamar $como. El juego no deja cambiarle el nombre a un grupo armado: su líder lo vuelve a crear (las demás entran solas en un minuto)."
            else -> "El grupo se va a llamar $como."
        }
    }

    /**
     * La hoja de un grupo (v1.301, Cuentas y grupos › «Crear grupo» o «Editar»): su nombre, sus cuentas, quién lo lleva y sus reglas, de una vez
     * (la app se acomoda o reconecta una sola vez). [numero] null: uno nuevo, con el primer número libre. Lo que cambió, en palabras.
     */
    override fun guardarGrupo(numero: Int?, g: GrupoEditado): String? {
        val (r, cuentas) = repartoAhora()
        val n = numero ?: r.paraCrear(cuentas)
            ?: return "Ya tienes ${roidle.nucleo.TusGrupos.GRUPOS} grupos: quita uno para crear otro, o cambia las cuentas de los que tienes."
        if (n !in 1..roidle.nucleo.TusGrupos.GRUPOS) return null
        val miembros = g.cuentas.filter { it in cuentas }.toSet()
        val nuevo = r.conEdicion(n, g.nombre, miembros, g.lider, g.expRepartida, g.botinComun, cuentas, g.otroTelefono, g.contrasena)
        if (nuevo.conectan(cuentas).isEmpty()) return "Deja al menos una cuenta encendida: si no, no se conecta ninguna."
        val creado = numero == null || !r.existe(n, cuentas)
        val antes = r.grupo(n)
        val titulo = roidle.nucleo.TusGrupos.nombre(nuevo, n)
        val liderAntes = r.lider(n, cuentas)
        val liderAhora = nuevo.lider(n, cuentas)
        val nombreCambia = antes.nombre != nuevo.grupo(n).nombre
        val cuentasCambian = r.miembros(n, cuentas) != nuevo.miembros(n, cuentas)
        val reglasCambian = antes.expRepartida != g.expRepartida || antes.botinComun != g.botinComun
        // En dos teléfonos (v1.385): quién lo lleva o la contraseña con que entra el otro.
        val codigo = nuevo.grupo(n).codigo
        val repartoCambia = antes.codigo != codigo || antes.loLlevaElOtro != nuevo.grupo(n).loLlevaElOtro
        if (!creado && !nombreCambia && !cuentasCambian && !reglasCambian && !repartoCambia && liderAntes == liderAhora) return "Sin cambios en $titulo."
        Preferencias.guardarReparto(act, nuevo)
        // El líder caza: «Solo apoyo» es para las que lo siguen.
        val eraApoyo = liderAhora?.takeIf { it != liderAntes && Credenciales.soloApoyoDelLugar(act, it) }
        if (eraApoyo != null) { Credenciales.guardarSoloApoyoDelLugar(act, eraApoyo, false); if (eraApoyo > 0) Caza.actualizarRol(eraApoyo - 1, false) }
        val extra = siReconecta(nuevo, cuentas)
        alCambiarTusGrupos()
        if (creado) Registro.anotar("Grupo $n: lo creaste" + (if (nuevo.grupo(n).nombre.isNotEmpty()) " como «${nuevo.grupo(n).nombre}»" else "") + ".")
        else if (nombreCambia) Registro.anotar("Grupo $n: " + (if (nuevo.grupo(n).nombre.isEmpty()) "vuelve a llamarse como su líder." else "se va a llamar «${nuevo.grupo(n).nombre}»."))
        if (repartoCambia) Registro.anotar("Grupo $n: " + if (codigo == null) "ya no va en dos teléfonos." else if (antes.codigo == null) "va en dos teléfonos." else "cambió su código.")
        val suyas = nuevo.miembros(n, cuentas)
        val quienes = suyas.map { nombreDelLugar(it) }
        val partes = ArrayList<String>()
        partes += if (creado) "Creé $titulo" + (if (quienes.isEmpty()) "" else " con " + unir(quienes)) + "."
            else "Guardé $titulo."
        when {
            codigo != null && suyas.isEmpty() -> partes += "Elige al menos una cuenta para este teléfono."
            codigo != null -> if (repartoCambia && !nuevo.grupo(n).loLlevaElOtro) partes += "En el otro teléfono, toca «Unirme con un código» y pon $codigo."
            suyas.isEmpty() -> partes += "Elige 2 cuentas o más para armarlo en el juego."
            suyas.size == 1 -> partes += "Con una sola cuenta no se arma: ${quienes[0]} juega sola hasta que le agregues otra."
            liderAhora != null && (creado || liderAhora != liderAntes || cuentasCambian) -> partes += "Lo lleva ${nombreDelLugar(liderAhora)}: elige el mapa y las demás la siguen."
        }
        // Las que salieron del grupo, solas; las que vinieron de otro, fuera de aquel.
        if (codigo == null && antes.codigo != null) partes += "Ya no va en dos teléfonos."
        val salieron = r.miembros(n, cuentas).filter { it !in suyas }.map { nombreDelLugar(it) }
        if (salieron.isNotEmpty()) partes += unir(salieron) + when {
            codigo != null -> if (salieron.size == 1) " no se conecta aquí: va en el otro teléfono." else " no se conectan aquí: van en el otro teléfono."
            salieron.size == 1 -> " juega sola."
            else -> " juegan solas."
        }
        if (nombreCambia && !creado && suyas.size >= 2 && !nuevo.grupo(n).loLlevaElOtro) {
            val como = nuevo.grupo(n).nombre.ifEmpty { null }?.let { "«$it»" } ?: "como su líder"
            val armadoAhora = liderAntes?.let { estadoDelGrupo(it).first }?.takeIf { it.enGrupo }?.nombre?.trim().orEmpty()
            // Como lo mira su líder: vacío, le sirve el nombre de cualquiera de tus personajes (CoordinadorDeGrupo.rehacerPorElNombre).
            val leSirve = roidle.nucleo.NombreDelGrupo.sirve(armadoAhora, nuevo.grupo(n).nombre, cuentas.map { Credenciales.cuenta(act, it).personaje })
            partes += when {
                !Registro.activo -> "En el juego se va a llamar $como al conectar."
                !leSirve ->
                    "En el juego se va a llamar $como: el juego no deja cambiarle el nombre a un grupo armado, así que su líder lo vuelve a crear (las demás entran solas)."
                else -> "En el juego se va a llamar $como."
            }
        }
        if (eraApoyo != null) partes += "${nombreDelLugar(eraApoyo)} ya no va solo de apoyo: el líder caza."
        val navegador = if (liderDelNavegador() != null) " Ahora van con el líder del navegador: vale cuando conectes en la app." else ""
        return partes.joinToString(" ") + extra + navegador
    }

    /**
     * «Unirme con un código» (v1.385; Angel: «agregar algo en la app como poner un código en las dos app para que se sincronicen entre ellas»): las cuentas de
     * los lugares [cuentas] van al grupo del otro teléfono, el que se llama y tiene la contraseña que dice [codigo], y siguen a su líder.
     */
    override fun unirseConCodigo(codigo: String, cuentas: Set<Int>): String? {
        val (r, guardadas) = repartoAhora()
        val leido = roidle.nucleo.CodigoDelGrupo.leer(codigo) ?: return "Ese no es el código de un grupo: es su nombre, un # y su contraseña, como lo muestra el otro teléfono."
        val van = cuentas.filter { it in guardadas }.sorted()
        if (van.isEmpty()) return "Marca al menos una cuenta para este teléfono."
        val n = r.paraUnirse(van, guardadas)
        val nuevo = r.conCodigo(leido, van, guardadas)
        if (n == null || nuevo == null) return "Ya tienes ${roidle.nucleo.TusGrupos.GRUPOS} grupos con otras cuentas: quita uno para unirte al del otro teléfono."
        if (nuevo == r) return "Ya están unidas a «${leido.nombre}»."
        Preferencias.guardarReparto(act, nuevo)
        // Las demás del grupo que había aquí: van en el otro teléfono (el juego deja una sola conexión por cuenta).
        val fuera = r.miembros(n, guardadas).filter { it !in van }.map { nombreDelLugar(it) }
        val extra = siReconecta(nuevo, guardadas)
        alCambiarTusGrupos()
        Registro.anotar("Grupo $n: se une al grupo «${leido.nombre}» del otro teléfono.")
        val quienes = van.map { nombreDelLugar(it) }
        return "Listo: ${unir(quienes)} ${if (quienes.size == 1) "va" else "van"} al grupo «${leido.nombre}» del otro teléfono" +
            (if (Registro.activo) "." else " al conectar.") +
            (if (fuera.isEmpty()) "" else " ${unir(fuera)} ${if (fuera.size == 1) "no se conecta" else "no se conectan"} aquí.") + extra +
            (if (liderDelNavegador() != null) " Ahora van con el líder del navegador: vale cuando conectes en la app." else "")
    }

    override fun codigoCopiado(): String? = roidle.nucleo.CodigoDelGrupo.leer(CuentasEnTexto.copiado(act))?.let { roidle.nucleo.CodigoDelGrupo.de(it.nombre, it.contrasena) }

    /** «Quitar grupo» (v1.301, en su hoja): sus cuentas juegan solas y su número queda libre, sin nombre ni reglas. */
    override fun quitarGrupo(numero: Int): String? {
        val (r, cuentas) = repartoAhora()
        if (numero !in 1..roidle.nucleo.TusGrupos.GRUPOS || !r.existe(numero, cuentas)) return null
        val titulo = roidle.nucleo.TusGrupos.nombre(r, numero)
        val suyas = r.miembros(numero, cuentas).map { nombreDelLugar(it) }
        val nuevo = r.sinGrupo(numero)
        Preferencias.guardarReparto(act, nuevo)
        val extra = siReconecta(nuevo, cuentas)
        alCambiarTusGrupos()
        val solas = if (suyas.isEmpty()) "" else unir(suyas) + (if (suyas.size == 1) " juega sola." else " juegan solas.")
        Registro.anotar("Grupo $numero: lo quitaste." + (if (solas.isEmpty()) "" else " $solas"))
        return "Quité $titulo." + (if (solas.isEmpty()) "" else " $solas") + extra
    }

    override fun reglaDeGrupo(numero: Int, regla: Int, si: Boolean): String? {
        val (r, _) = repartoAhora()
        if (numero !in 1..roidle.nucleo.TusGrupos.GRUPOS) return null
        val g = r.grupo(numero)
        val nuevo = when (regla) { 0 -> g.copy(expRepartida = si); 1 -> g.copy(botinComun = si); else -> return null }
        if (nuevo == g) return null
        Preferencias.guardarReparto(act, r.conGrupo(nuevo))
        alCambiarTusGrupos()
        return when (regla) {
            0 -> if (si) "EXP en partes iguales: su líder se lo pide al juego." else "EXP para quien mata: su líder se lo pide al juego."
            else -> if (si) "Botín en bolsa común: su líder se lo pide al juego." else "Sin bolsa común: cada una se queda con lo que suelta el monstruo que mata."
        }
    }

    override fun soloApoyo(lugar: Int, si: Boolean): String? {
        if (LosDeAlla.es(lugar)) return alOtro(estado.deAlla.firstOrNull { it.lugar == lugar }?.clave, PedidoDeFicha.Apoyo(si), "apoyo") { it.copy(soloApoyo = si) }
        val (r, cuentas) = repartoAhora()
        if (lugar !in cuentas) return "Esa cuenta ya no está guardada."
        if (si && roidle.nucleo.TusGrupos.papel(r, lugar, cuentas) !is roidle.nucleo.TusGrupos.Papel.Sigue) return "«Solo apoyo» es para las que siguen al líder de su grupo."
        if (Credenciales.soloApoyoDelLugar(act, lugar) == si) return null
        Credenciales.guardarSoloApoyoDelLugar(act, lugar, si)
        if (lugar > 0) Caza.actualizarRol(lugar - 1, si)
        pulso++
        Registro.avisarPantalla()
        refrescarYa()
        val quien = nombreDelLugar(lugar)
        return if (si) "$quien va solo de apoyo: usa habilidades de apoyo y se queda atrás." else "$quien vuelve a su rol: ataca y apoya según su clase."
    }

    override fun cambiarCuenta(lugar: Int): String? {
        porQueNoSeToca(lugar)?.let { return it }
        pantalla?.dialogoCuenta(lugar)
        return null
    }

    override fun quitarCuenta(lugar: Int): String? {
        porQueNoSeToca(lugar)?.let { return it }
        pantalla?.dialogoQuitarCuenta(lugar, nombreDelLugar(lugar))
        return null
    }

    /**
     * Por qué la cuenta del lugar [lugar] no se cambia ni se quita ahora; null si se puede. La que lleva el autopiloto (el lugar 0) también, desde la
     * v1.393: la app vuelve a conectar todas (antes pedía desconectar, y no se sabía cuál era). Con una a mano en el navegador no se reconecta.
     */
    private fun porQueNoSeToca(lugar: Int): String? =
        if (lugar == 0 && Registro.activo && liderDelNavegador() == null && !Caza.aMano(act.almacenes).nadie)
            "${nombreDelLugar(0)} lleva el autopiloto y tienes otra a mano en el navegador: vuélvela al automático o desconecta primero." else null

    // ── Cambiar una cuenta por otra (v1.393) ───────────────────────────────────────────────────────

    private fun sinUsar() = TusCuentas.sinUsar(act, flujo.conPersonaje())

    private fun sinUsarVista(): List<CuentaSinUsarVista> = sinUsar().map { x ->
        CuentaSinUsarVista(x.cuenta.usuario.trim(), renglonDe(Credenciales.quienEs(act, x.cuenta)), x.origen, x.borrable)
    }

    override fun cambiarPorOtra(sale: String, entra: String): String? {
        val lugar = lugarDeId(sale) ?: return "Esa cuenta ya no está en la app."
        val otro = TusCuentas.lugarDe(act, entra)
        if (otro == lugar) return null
        if (otro != null) {
            // Las dos están en la app: se cambian el papel (dónde juega cada una y quién lleva su grupo); los datos de cada una siguen en su lugar.
            val (r, cuentas) = repartoAhora()
            val nuevo = roidle.nucleo.TusGrupos.intercambiar(r, lugar, otro)
            if (nuevo == r) return "${nombreDelLugar(otro)} y ${nombreDelLugar(lugar)} ya están en el mismo grupo."
            Preferencias.guardarReparto(act, nuevo)
            val extra = siReconecta(nuevo, cuentas)
            val texto = "${nombreDelLugar(otro)} toma el lugar de ${nombreDelLugar(lugar)}${dondeQueda(nuevo, otro)}. ${nombreDelLugar(lugar)} queda${dondeQueda(nuevo, lugar)}."
            alCambiarTusGrupos()
            return texto + extra
        }
        porQueNoSeToca(lugar)?.let { return it }
        val x = sinUsar().firstOrNull { it.cuenta.usuario.trim().equals(entra.trim(), ignoreCase = true) } ?: return "Esa cuenta ya no está guardada."
        return ponerEnLugarDe(lugar, x.cuenta, x.soloApoyo)
    }

    override fun escribirOtra(sale: String): String? {
        val lugar = lugarDeId(sale) ?: return "Esa cuenta ya no está en la app."
        porQueNoSeToca(lugar)?.let { return it }
        pantalla?.dialogoCuenta(lugar, enSuLugar = true)
        return null
    }

    override fun usarGuardada(usuario: String): String? {
        val x = sinUsar().firstOrNull { it.cuenta.usuario.trim().equals(usuario.trim(), ignoreCase = true) } ?: return "Esa cuenta ya no está guardada."
        val lugar = TusCuentas.guardarOAgregar(act, x.cuenta)?.first ?: return LLENA
        alCambiarTusGrupos()
        return "Puse a ${Credenciales.quienEs(act, x.cuenta).nombre} ${TusCuentas.conQuienes(act, lugar, ::nombreDelLugar)}: " +
            if (Registro.activo) "se está conectando." else "se conecta al tocar «Conectar»."
    }

    override fun borrarGuardada(usuario: String): String? {
        val x = Credenciales.guardadas(act).firstOrNull { it.cuenta.usuario.equals(usuario.trim(), ignoreCase = true) } ?: return "Esa cuenta ya no está guardada."
        pantalla?.dialogoBorrarGuardada(x.cuenta.usuario, Credenciales.quienEs(act, x.cuenta).nombre)
        return null
    }

    /** El lugar de la cuenta de [id] ([CuentaEnGruposVista.id]: usuario y personaje): se busca al tocar, porque la app las cambia de lugar al reconectar. */
    private fun lugarDeId(id: String): Int? = TusCuentas.lugarDe(act, id.substringBeforeLast('|'))

    /** « en Grupo 1», «, sola», «, apagada»: dónde queda la del lugar [lugar] con [r]. */
    private fun dondeQueda(r: roidle.nucleo.TusGrupos.Reparto, lugar: Int): String = when (val n = r.lugar(lugar)) {
        roidle.nucleo.TusGrupos.SOLA -> ", sola"
        roidle.nucleo.TusGrupos.APAGADA -> ", apagada"
        else -> " en ${roidle.nucleo.TusGrupos.nombre(r, n)}"
    }

    /** Pone [cuenta] en el lugar [lugar] ([TusCuentas.cambiarPorOtra]) y dice cómo quedó. Conectada, la app entra ya con ella. */
    internal fun ponerEnLugarDe(lugar: Int, cuenta: Cuenta, soloApoyo: Boolean): String {
        val sale = nombreDelLugar(lugar)
        val lleva = lugar == 0 && Registro.activo && liderDelNavegador() == null
        TusCuentas.cambiarPorOtra(act, lugar, cuenta, soloApoyo)
        alCambiarTusGrupos()
        val r = repartoAhora().first
        return "${Credenciales.quienEs(act, cuenta).nombre} entra en lugar de $sale${dondeQueda(r, lugar)}. $sale queda guardada, sin usar." + when {
            !Registro.activo || r.lugar(lugar) == roidle.nucleo.TusGrupos.APAGADA -> ""
            lleva -> " Para eso vuelvo a conectar todas (unos segundos)."
            else -> " Se está conectando."
        }
    }

    override fun irAlMapaPropuesto(clave: String): String? {
        val x = personaje(clave) as? PersonajeAcompanante ?: return null
        val m = x.a.mapaPropuesto ?: return "Ya no propone otro mapa."
        if (!Caza.irAlMapaPropuesto(x.a.ranura)) return "No está conectado."
        return "${x.quien} va a ${nombreMapa(m) ?: m}."
    }

    override fun pausarPiloto(clave: String, pausar: Boolean): String? {
        if (LosDeAlla.es(clave)) return alOtro(clave, PedidoDeFicha.Piloto(pausar), "piloto") { it.copy(piloto = it.piloto?.copy(pausado = pausar)) }
        val x = personaje(clave) ?: return null
        val a = (x as? PersonajeAcompanante)?.a
        if (a == null) {
            Registro.piloto.pausado = pausar
            if (!Caza.pilotear()) return "Conéctate primero: el piloto trabaja mientras la app está conectada."
            Registro.avisarPantalla()
            return if (pausar) "Piloto de misiones en pausa." else "El piloto de misiones sigue."
        }
        if (!Caza.pausarPilotoAcompanante(a.ranura, pausar)) return "No está conectado."
        return if (pausar) "El piloto de ${x.quien}, en pausa." else "El piloto de ${x.quien} sigue."
    }

    override fun misionEnPiloto(clave: String, mision: MisionVista, hacer: Boolean): String? {
        if (LosDeAlla.es(clave)) return alOtro(clave, PedidoDeFicha.Mision(mision.id, hacer))
        val x = personaje(clave) ?: return null
        val a = (x as? PersonajeAcompanante)?.a
        // «historia» es la Historia ([roidle.nucleo.PilotoDeMisiones.HISTORIA]).
        val id = mision.id
        val nombre = if (id == roidle.nucleo.PilotoDeMisiones.HISTORIA) "la Historia" else "«${mision.nombre}»"
        if (a == null) {
            // v1.275: lo que quitas no lo vuelve a tomar solo; lo que pides pasa a ser tuyo (avisa al terminar, y con «Só itens» cambia el estilo).
            if (hacer) { Registro.piloto.agregarPorTi(id); Registro.piloto.pausado = false } else Registro.piloto.quitarPorTi(id)
            if (!Caza.pilotear()) return "Conéctate primero: el piloto trabaja mientras la app está conectada."
            Registro.avisarPantalla()
            return if (hacer) "El piloto hace $nombre." else "Quitaste $nombre del piloto."
        }
        if (!Caza.misionAcompanante(a.ranura, id, hacer)) return "No está conectado."
        return if (hacer) "${x.quien}: su piloto hace $nombre." else "${x.quien}: quitaste $nombre de su piloto."
    }

    /**
     * La Jornada de Midgard (v1.275): no se acepta ni se entrega; cuenta lo que cazas en su mapa y el juego la paga al completarla. Antes decía
     * «El piloto la acepta en cuanto el juego lo deje» y el piloto la quería aceptar y recibir (el servidor no lo hace). Desde la v1.276 el
     * piloto la hace solo ([solas]), un mapa a la vez; con «Hacer», va primero.
     */
    private fun notaDeJornada(m: roidle.nucleo.Mision, enSuPiloto: Boolean = false, solas: Boolean = false): String? {
        if (m.origen != "jornada") return null
        if (m.lista) return "Completa: el juego la paga solo."
        val o = m.objetivos.firstOrNull { !it.completo && !it.mapa.isNullOrBlank() }
        val donde = o?.let { it.mapaNombre ?: nombreMapa(it.mapa!!.substringBefore('@')) ?: it.mapa }
        return "Avanza sola: cuenta cada monstruo que caces" + (donde?.let { " en $it" } ?: " en su mapa") + when {
            enSuPiloto -> "; el piloto va a cazarla ahí."
            solas -> "; el piloto la hace solo cuando le toque a ese mapa (con «Hacer», ya)."
            else -> "; con «Hacer», el piloto va a cazarla ahí."
        }
    }

    /**
     * Un contrato del Tablón que ya entregaste (v1.275, «Entregado» en el juego): se puede repetir con «Hacer». Desde la v1.276 el piloto repite
     * solo los de cazar ([solas]) cuando no le queda Jornada que hacer; los de entregar objetos, no (gastarían lo tuyo).
     */
    private fun notaDeEntregado(m: roidle.nucleo.Mision, solas: Boolean = false): String? = if (!m.entregada || m.aceptada) null
        else if (solas && m.objetivos.any { it.monstruo != null }) "Ya lo entregaste: el piloto lo repite solo cuando no le queda Jornada que hacer; " +
            "con «Hacer», lo acepta de nuevo ya."
        else "Ya lo entregaste: con «Hacer», el piloto lo acepta de nuevo" + (if (solas) " (solo no repite los de entregar objetos: gastarían lo tuyo)." else ".")

    /** Una línea más de una misión: por qué no se acepta todavía o qué falta para entregarla. */
    private fun notaDeMision(m: roidle.nucleo.Mision, enSuPiloto: Boolean = false, solas: Boolean = false, acompanante: Boolean = false): String? = when {
        m.origen == "jornada" -> notaDeJornada(m, enSuPiloto, solas)
        m.entregada && !m.aceptada -> notaDeEntregado(m, solas)
        m.lista && m.armas.size > 1 -> eligeElArma(acompanante)
        !m.aceptada -> m.rechazo?.let { it.trimEnd('.').replaceFirstChar { c -> c.uppercase() } + "." } ?: "El piloto la acepta en cuanto el juego lo deje."
        else -> null
    }

    /**
     * Dónde se elige el arma de premio: la de la principal, en Más ajustes; la de un acompañante (v1.278: ese panel es solo de ella), la elige su
     * piloto si una es del tipo de su build y, si no, tú en el juego.
     */
    private fun eligeElArma(acompanante: Boolean): String =
        if (acompanante) "Elige el arma de premio en el juego: su piloto la elige solo si una es del tipo de su build."
        // La principal del otro teléfono (v1.386): ese panel está en el suyo.
        else if (pantalla == null) "Elige el arma de premio en su teléfono: Ajustes › Más ajustes › Misiones e historia."
        else "Elige el arma de premio en Ajustes › Más ajustes › Misiones e historia."

    private val PALABRA_DE_CAZAR = Regex("""(?i)^(cazar|caza|derrota|derrotar|mata|matar|elimina|eliminar|caçar|cace|derrote|mate)\b""")
    private val PALABRA_DE_JUNTAR = Regex("""(?i)^(juntar|junta|recoge|recoger|reúne|reunir|trae|traer|entrega|entregar|consigue|conseguir|obtén|obtener|colete|junte|traga|entregue)\b""")

    /** Si [x] caza ahora (sin pausa): si no, lo que falta «a este ritmo» no se dice (no avanza). */
    private fun midiendo(x: Personaje): Boolean = x.paso == Paso.CAZANDO && !x.pausadoPorTi(act.almacenes)

    /** Un objetivo de misión para la pantalla (v1.250): qué pide, cuánto lleva, dónde, quiénes lo sueltan y cuánto falta a este ritmo. */
    private fun objetivoVista(clave: String, o: roidle.nucleo.Objetivo, midiendo: Boolean = true): ObjetivoVista {
        val tipo = when {
            o.monstruo != null -> TipoObjetivo.CAZAR
            o.itemId != null -> TipoObjetivo.JUNTAR
            PALABRA_DE_CAZAR.containsMatchIn(o.texto.trim()) -> TipoObjetivo.CAZAR
            PALABRA_DE_JUNTAR.containsMatchIn(o.texto.trim()) -> TipoObjetivo.JUNTAR
            else -> TipoObjetivo.OTRO
        }
        // Juntar: los monstruos de su mapa que lo sueltan (los que ataca el piloto).
        val sueltan = if (tipo == TipoObjetivo.JUNTAR && !o.completo && !o.mapa.isNullOrBlank())
            runCatching { roidle.nucleo.LectorDeMisiones.aQuienAtacar(o, Registro.catalogo).first.map { it.nombre }.distinct().take(3) }.getOrNull()
                ?.takeIf { it.isNotEmpty() }?.let { unir(it) } else null
        return ObjetivoVista(o.texto, tipo, o.actual, o.total, o.mapaNombre ?: o.mapa?.let { nombreMapa(it) }, sueltan,
            ritmo(clave, o.actual, o.total)?.takeIf { midiendo })
    }

    /** El paso de la Historia como objetivos: sus partes (varios monstruos, cada uno con su cuenta) o el paso entero. */
    private fun objetivosDePaso(clave: String, paso: roidle.nucleo.PasoHistoria, midiendo: Boolean = true): List<ObjetivoVista> {
        val tipo = when (paso.tipo) { "cacar" -> TipoObjetivo.CAZAR; "obter" -> TipoObjetivo.JUNTAR; else -> TipoObjetivo.OTRO }
        if (paso.partes.isNotEmpty()) return paso.partes.mapIndexed { i, p ->
            ObjetivoVista(p.rotulo, tipo, p.actual.toLong(), p.total.toLong(), paso.mapaNombre,
                falta = ritmo("$clave|historia|${paso.id}|$i", p.actual.toLong(), p.total.toLong())?.takeIf { midiendo })
        }
        return listOf(ObjetivoVista(paso.titulo, tipo, paso.actual?.toLong(), paso.total?.toLong(), paso.mapaNombre,
            falta = ritmo("$clave|historia|${paso.id}", paso.actual?.toLong(), paso.total?.toLong())?.takeIf { midiendo }))
    }

    /** Lo que avanzó cada objetivo en los últimos 20 min: (hora, cuenta) cada vez que cambió. */
    private val ritmos = HashMap<String, ArrayDeque<Pair<Long, Long>>>()

    /**
     * Cuánto falta a [clave] al ritmo de los últimos minutos («≈ 12 min»), medido aquí: cada vez que la cuenta sube se anota cuándo. Null
     * si todavía no avanzó en lo que se mira (al menos 1 min), si ya está o si no tiene cuenta.
     */
    private fun ritmo(clave: String, actual: Long?, total: Long?): String? {
        if (actual == null || total == null || total <= 0) return null
        val ahora = System.currentTimeMillis()
        if (ritmos.size > 400) ritmos.clear()
        val q = ritmos.getOrPut(clave) { ArrayDeque() }
        // Bajó (otra vuelta de una repetible, una reconexión): se empieza de nuevo.
        if (q.isNotEmpty() && actual < q.last().second) q.clear()
        if (q.isEmpty() || q.last().second != actual) q.addLast(ahora to actual)
        while (q.size > 1 && ahora - q.first().first > 20 * 60_000L) q.removeFirst()
        if (actual >= total) return null
        val (desde, antes) = q.first()
        val avanzo = actual - antes
        val ms = ahora - desde
        if (avanzo <= 0 || ms < 60_000L) return null
        val horas = (total - actual) * ms / avanzo.toDouble() / 3_600_000.0
        return "≈ " + tiempoCorto(horas)
    }

    private fun tipoDeMision(o: String) = when (o) {
        "tablero" -> "Tablón"; "eden" -> "Eden"; "jornada" -> "Jornada"; "arma" -> "Arma"; "taekwon" -> "Taekwon"; "marco" -> "Clase"; "album" -> "Álbum"
        "evento" -> "Evento"; else -> "Historia"
    }

    // ── Pase ─────────────────────────────────────────────────────────────────────────────────────

    /**
     * El pase de [x] (v1.250): su nivel y sus misiones de cazar, con el monstruo, cuánto lleva y cuánto falta (las pendientes primero). Quien
     * juega por su cuenta (v1.274), con lo que caza él para su pase (antes salía lo que cazaba el grupo de la principal, sin él).
     */
    private fun paseDe(x: Personaje): PaseVista? {
        val p = x.pase ?: return null
        val d = Registro.datos
        val midiendo = midiendo(x)
        val a = (x as? PersonajeAcompanante)?.a
        // La que elige su mapa (sola o llevando otro grupo) caza lo suyo o lo de su grupo; la que sigue a la líder de otro grupo, lo que caza su
        // grupo para el pase (v1.294; en la v1.292, nada: lo de su grupo esperaba); las del grupo de la cuenta del lugar 0, lo de su piloto.
        val propia = a != null && a.eligeSuMapa
        fun delPase(x: Acompanante) = x.mobDeSuObjetivo?.takeIf { x.tipoDeSuObjetivo == roidle.nucleo.CazaPorSuCuenta.Tipo.PASE.name }
        val mob = when {
            a == null || !a.independiente -> Registro.paseObjetivo
            propia -> delPase(a)
            else -> a.sigueA?.let { Acompanantes.de(it) }?.takeIf { it.objetivoDelGrupo }?.let { delPase(it) }
        }
        // La cuenta del lugar 0 sin nadie en su grupo (todas solas, o solo ella): lo caza ella sola. Lo de un grupo, el grupo (v1.294).
        val solo = (propia && !a!!.objetivoDelGrupo) || (a == null && Acompanantes.lista.none { !it.independiente && it.paso != Paso.DETENIDO })
        val objetivos = p.misiones.sortedWith(compareBy({ if (it.pendiente) 0 else 1 }, { if (it.mobId != null && it.mobId == mob) 0 else 1 })).map { m ->
            val nombre = m.mobId?.let { d.monstruos[it]?.nombre }
            val texto = (Registro.tr.texto(m.texto).ifBlank { null } ?: nombre ?: "Misión") +
                (if (m.semanal) " (semanal)" else "") + (if (m.pendiente && !m.paga) " · no suma XP" else "")
            ObjetivoVista(texto, if (m.mobId != null) TipoObjetivo.CAZAR else TipoObjetivo.OTRO, m.progreso.toLong(), m.alvo.toLong(),
                falta = if (m.pendiente) ritmo("${x.clave}|pase|${m.id}", m.progreso.toLong(), m.alvo.toLong())?.takeIf { midiendo } else null)
        }
        val cuenta = listOfNotNull(p.diarias?.let { "diarias ${it.first}/${it.second}" }, p.semanales?.let { "semanales ${it.first}/${it.second}" })
            .joinToString(" · ").ifBlank { null }?.replaceFirstChar { it.uppercase() }
        val cazando = mob?.takeIf { m -> p.misiones.any { it.mobId == m && it.pendiente } }?.let { d.monstruos[it]?.nombre }
        return PaseVista(p.nivel, p.niveles, p.misiones.count { it.pendiente }, p.premiosListos, objetivos, cuenta, cazando, solo)
    }

    // ── Combate ──────────────────────────────────────────────────────────────────────────────────

    /**
     * El combate de [x] (v1.250): lo que mide el juego en la sesión de caza (su «Medidor do grupo»: daño, mágico, recibido, cura, abates
     * y muertes) y, sin eso, lo que calcula la app en su mapa (abates por hora, segundos por abate). Con lo que hace su bot ahora.
     */
    private fun combateDe(x: Personaje): CombateVista? {
        val ahora = System.currentTimeMillis()
        val bot = if (x.ranura == null) Registro.bot else (x as? PersonajeAcompanante)?.a?.bot
        // El monstruo que ataca viene con el nombre del servidor («Lobo»): con el del juego en español («Wolf»).
        val frase = bot?.takeIf { x.paso == Paso.CAZANDO && it.ligado != false }
            ?.let { b -> b.copy(objetivo = b.objetivo?.let { o -> Registro.tr.texto(o).ifBlank { o } }).frase() }?.ifBlank { null }
        val s = if (x.nombre.isNotBlank()) Caza.sesionDe(x.nombre) else null
        val l = s?.miMedida()
        if (s != null && l != null) {
            val seg = s.medidor.segundos(l, ahora)
            return CombateVista(true, danoSeg = (l.dano / seg).toLong(), dano = l.dano,
                magicoPct = if (l.magico > 0 && l.dano > 0) (l.magico * 100 / l.dano).toInt().coerceAtMost(100) else null,
                recibido = l.recibido, cura = l.cura, curaSeg = (l.cura / seg).toLong().takeIf { l.cura > 0 }, abates = l.abates,
                abatesHora = (l.abates * 3600 / seg).toLong(), muertes = l.muertes, minutos = (seg / 60).toInt().coerceAtLeast(1),
                terminada = s.medidor.parada(ahora), ahora = frase)
        }
        if (x.paso != Paso.CAZANDO) return null
        val r = if (x.esApoyoPuro()) null else x.rendimiento()
        if (r == null && frase == null) return null
        return CombateVista(false, abatesHora = r?.abatesHora?.takeIf { it > 0 && it.isFinite() }?.let { Math.round(it) },
            segPorAbate = r?.segPorAbate?.takeIf { it > 0 && it.isFinite() }, ahora = frase)
    }

    // ── Lo que hace el grupo ─────────────────────────────────────────────────────────────────────

    /**
     * Lo que hace el grupo ahora (v1.250): la misión que lleva el piloto (de quién es, sus objetivos), la Historia, el monstruo del pase,
     * de las cartas o del farmeo del equipo, el mapa que elegiste para un objeto o la EXP. Null si la principal no caza con la app (cada
     * uno va por su cuenta).
     */
    private fun ahora(lista: List<Personaje>): AhoraVista? {
        if (!Registro.activo || Caza.ranurasIndividuales != null || Registro.paso != Paso.CAZANDO) return null
        val principal = lista.firstOrNull { it.ranura == null } ?: return null
        val riesgo = riesgoUi(principal.rendimiento()?.riesgo)
        val mapa = nombreMapa(Registro.mapaActual)
        val piloto = Registro.piloto
        val datos = Registro.misiones
        // Lo lleva el otro teléfono (v1.385): se caza lo que decidió él, y no lo que espera en el piloto de este.
        val deAlla = ConOtroTelefono.sigue
        val id = if (deAlla) misionDeAquiQueCazaElOtro(lista) else misionDelPiloto()
        if (id != null) {
            val detalle = if (deAlla) "El grupo lo lleva ${ConOtroTelefono.quien}, en el otro teléfono." else Registro.pilotoTexto.ifBlank { null }
            if (id == roidle.nucleo.PilotoDeMisiones.HISTORIA) {
                val h = Registro.historia
                val paso = h?.actual
                return AhoraVista(FuenteCaza.HISTORIA, paso?.titulo ?: h?.capitulo?.ifBlank { null } ?: "Historia", detalle ?: h?.espera, principal.quien,
                    paso?.mapaNombre ?: mapa, riesgo, paso?.let { objetivosDePaso(principal.clave, it) }.orEmpty(), piloto.pausado)
            }
            val delGrupo = misionDelGrupo(id)
            val quien = delGrupo?.first?.let { a -> lista.firstOrNull { it.ranura == a.ranura }?.quien ?: a.quien() } ?: principal.quien
            val m = if (delGrupo != null) delGrupo.second else datos?.misiones?.firstOrNull { it.id == id }
            val clave = delGrupo?.let { "a${it.first.ranura}" } ?: principal.clave
            // El paso de la Historia de un acompañante (v1.264): como la Historia, con el título del paso.
            val suHistoria = roidle.nucleo.MisionesDelGrupo.suya(id) == roidle.nucleo.PilotoDeMisiones.HISTORIA
            // «Misión»: Cazar 50 Wolf 34/50 · Bosque de Payon: eso ya va en sus objetivos.
            val repite = m != null && detalle != null && detalle.startsWith("«${m.nombre}") && m.objetivos.any { detalle.contains(it.texto) }
            return AhoraVista(if (suHistoria) FuenteCaza.HISTORIA else FuenteCaza.MISION,
                (if (suHistoria) m?.nombre?.removePrefix("Historia: ") else m?.nombre) ?: datos?.let { nombreEnElPiloto(id, it) } ?: "Misión", detalle.takeIf { !repite }, quien,
                m?.destino?.let { it.mapaNombre ?: it.mapa?.let { x -> nombreMapa(x) } } ?: mapa, riesgo,
                m?.let { mi -> mi.objetivos.map { objetivoVista("$clave|${mi.id}|${it.id}", it) } }.orEmpty(), piloto.pausado)
        }
        if (deAlla) return ahoraDelOtroTelefono(mapa, riesgo)
        val mob = Registro.paseObjetivo
        if (mob != null) {
            val fuente = when { FarmeoDeEquipo.salida != null -> FuenteCaza.EQUIPO; Registro.objetivoDeCarta -> FuenteCaza.CARTAS; else -> FuenteCaza.PASE }
            val nombre = Registro.datos.monstruos[mob]?.nombre ?: "Monstruo $mob"
            // El pase: la misión de cada uno con ese monstruo, con cuánto lleva.
            val objetivos = if (fuente != FuenteCaza.PASE) emptyList() else lista.flatMap { x ->
                x.pase?.misiones.orEmpty().filter { it.mobId == mob && it.pendiente }.map { m ->
                    ObjetivoVista("${x.quien}: ${Registro.tr.texto(m.texto).ifBlank { nombre }}", TipoObjetivo.CAZAR, m.progreso.toLong(), m.alvo.toLong(),
                        falta = ritmo("${x.clave}|pase|${m.id}", m.progreso.toLong(), m.alvo.toLong()))
                }
            }
            val detalle = Registro.paseTexto.ifBlank { null } ?: FarmeoDeEquipo.texto.takeIf { fuente == FuenteCaza.EQUIPO }?.ifBlank { null }
            return AhoraVista(fuente, nombre, detalle, null, mapa, riesgo, objetivos)
        }
        if (Autopiloto.mapaFijado != null) {
            val buscado = Registro.objetoBuscado?.let { Registro.datos.objeto(it)?.nombre }
            return AhoraVista(if (buscado != null) FuenteCaza.OBJETO else FuenteCaza.FIJADO, buscado ?: mapa ?: "El mapa que elegiste",
                "Se quedan en ${mapa ?: "ese mapa"} hasta que lo sueltes en Mapas, elijas otro o pongas todo en automático.", null, mapa, riesgo)
        }
        val exp = lista.filter { it.cazando }.mapNotNull { it.expHora()?.first }.sum().takeIf { it > 0 }
        val detalle = Autopiloto.estadoMapa?.ifBlank { null } ?: exp?.let { "El grupo gana ${compacto(it)} de EXP por hora aquí." }
        return AhoraVista(FuenteCaza.EXP, mapa ?: "Sin mapa todavía", detalle, null, mapa, riesgo)
    }

    /**
     * La misión de una cuenta de aquí que caza el grupo mientras lo lleva el otro teléfono (v1.385), como la nombra el piloto; null si caza otra cosa o si no
     * van sincronizados.
     */
    private fun misionDeAquiQueCazaElOtro(lista: List<Personaje>): String? {
        val d = ConOtroTelefono.decision?.takeIf { it.mision.isNotBlank() } ?: return null
        val x = lista.firstOrNull { it.quien.trim().equals(d.misionDe.trim(), ignoreCase = true) } ?: return null
        return x.ranura?.let { "grupo:$it:${d.mision}" } ?: d.mision
    }

    /** Lo que hace el grupo mientras lo lleva el otro teléfono (v1.385): lo que decidió él o, sin saberlo, el mapa que eligió. */
    private fun ahoraDelOtroTelefono(mapa: String?, riesgo: Riesgo?): AhoraVista {
        val que = ConOtroTelefono.decision?.texto.orEmpty()
        val fuente = when {
            que.startsWith("busca equipo") -> FuenteCaza.EQUIPO
            que.startsWith("farmea cartas") -> FuenteCaza.CARTAS
            que.startsWith("hace el Pase") -> FuenteCaza.PASE
            que.startsWith("hace misiones") -> FuenteCaza.MISION
            else -> FuenteCaza.EXP
        }
        val detalle = when {
            ConOtroTelefono.leToca == roidle.nucleo.QueLeToca.ESPERAR -> "Busco el grupo del otro teléfono."
            que.isBlank() -> "El mapa lo elige ${ConOtroTelefono.quien}, en el otro teléfono."
            else -> "El grupo lo lleva ${ConOtroTelefono.quien}, en el otro teléfono."
        }
        return AhoraVista(fuente, if (que.isBlank()) mapa ?: "Sin mapa todavía" else que.replaceFirstChar { it.uppercase() }, detalle, null, mapa, riesgo)
    }

    /**
     * Lo que hace cada grupo y cada cuenta sola ahora (v1.369; Angel: «en la ventana principal saber qué hace cada grupo en específico, no solo
     * lo de 1 grupo»), por la clave de quien lo lleva: el de la cuenta que lleva el autopiloto ([delAutopiloto], [ahora]) y el de cada
     * acompañante que elige su mapa (lleva otro de tus grupos o juega sola, [ahoraDe]). Antes, de los demás grupos solo se veía el mapa.
     */
    private fun ahoras(lista: List<Personaje>, vistas: List<VistaPersonaje>, delAutopiloto: AhoraVista?): Map<String, AhoraVista> {
        val m = LinkedHashMap<String, AhoraVista>()
        if (delAutopiloto != null) lista.firstOrNull { it.ranura == null }?.let { m[it.clave] = delAutopiloto }
        for (x in lista) {
            val a = (x as? PersonajeAcompanante)?.a ?: continue
            if (!a.eligeSuMapa || x.paso != Paso.CAZANDO || vistas.firstOrNull { it.clave == x.clave }?.aMano == true) continue
            parte("lo que hace ${x.quien}", null) { ahoraDe(x, a, lista, vistas) }?.let { m[x.clave] = it }
        }
        return m
    }

    /**
     * Lo que hace ahora [a], que elige su mapa (v1.369), con las que la siguen: la misión que caza su piloto (la suya o la de una de su grupo);
     * si no, lo que caza antes que su mapa (su equipo, una carta o su pase; llevando un grupo, lo de todas); si no, la misión que su piloto
     * entrega o acepta, el mapa que le fijaste o la EXP. El mismo orden con que elige dónde cazar: su misión manda sobre lo suyo.
     */
    private fun ahoraDe(x: Personaje, a: Acompanante, lista: List<Personaje>, vistas: List<VistaPersonaje>): AhoraVista {
        val riesgo = riesgoUi(x.rendimiento()?.riesgo)
        val mapa = nombreMapa(a.mapa)
        val suyas = listOf(x) + lista.filter { (it as? PersonajeAcompanante)?.a?.sigueA == a.ranura }
        // La misión que hace su piloto: la suya o la de una de las que la siguen.
        val mision = suyas.firstNotNullOfOrNull { s ->
            vistas.firstOrNull { it.clave == s.clave }?.misiones?.firstOrNull { it.piloto == PilotoMision.HACIENDO }?.let { s to it }
        }
        val pausado = a.piloto.pausado && a.piloto.cola.isNotEmpty()
        fun deMision(quien: Personaje, mi: MisionVista): AhoraVista {
            val historia = mi.id == "historia"
            // Lo que dice su piloto, si no repite lo que ya dicen los objetivos.
            val detalle = a.pilotoTexto.ifBlank { null }?.takeIf { d -> mi.objetivos.none { d.contains(it.texto) } } ?: mi.nota?.takeIf { mi.objetivos.isNotEmpty() }
            return AhoraVista(if (historia) FuenteCaza.HISTORIA else FuenteCaza.MISION, mi.nombre.removePrefix("Historia: "), detalle, quien.quien,
                a.mapaDeSuMision?.let { nombreMapa(it) } ?: mapa, riesgo, mi.objetivos, pausado)
        }
        if (mision != null && a.mapaDeSuMision != null) return deMision(mision.first, mision.second)
        val mob = a.mobDeSuObjetivo
        if (a.mapaDeSuObjetivo != null && mob != null) {
            val fuente = when (a.tipoDeSuObjetivo) {
                roidle.nucleo.CazaPorSuCuenta.Tipo.EQUIPO.name -> FuenteCaza.EQUIPO
                roidle.nucleo.CazaPorSuCuenta.Tipo.CARTAS.name -> FuenteCaza.CARTAS
                else -> FuenteCaza.PASE
            }
            val nombre = Registro.datos.monstruos[mob]?.nombre ?: "Monstruo $mob"
            // El pase: la misión de cada una con ese monstruo, con cuánto lleva (como el de la cuenta que lleva el autopiloto).
            val objetivos = if (fuente != FuenteCaza.PASE) emptyList() else suyas.flatMap { s ->
                s.pase?.misiones.orEmpty().filter { it.mobId == mob && it.pendiente }.map { m ->
                    ObjetivoVista((if (suyas.size > 1) "${s.quien}: " else "") + Registro.tr.texto(m.texto).ifBlank { nombre }, TipoObjetivo.CAZAR, m.progreso.toLong(),
                        m.alvo.toLong(), falta = ritmo("${s.clave}|pase|${m.id}", m.progreso.toLong(), m.alvo.toLong()))
                }
            }
            return AhoraVista(fuente, nombre, a.mapaPropioTexto.ifBlank { null } ?: porLoSuyo(a) + ".", null, nombreMapa(a.mapaDeSuObjetivo!!) ?: mapa, riesgo, objetivos)
        }
        if (mision != null) return deMision(mision.first, mision.second)
        a.mapaFijado?.let { f ->
            val fijado = nombreMapa(f) ?: f
            return AhoraVista(FuenteCaza.FIJADO, fijado, "Se queda en $fijado hasta que lo sueltes en su ficha.", null, fijado, riesgo)
        }
        val exp = suyas.filter { it.cazando }.mapNotNull { it.expHora()?.first }.sum().takeIf { it > 0 }
        val detalle = a.mapaPropioTexto.ifBlank { null } ?: exp?.let { (if (suyas.size > 1) "Su grupo gana " else "Gana ") + "${compacto(it)} de EXP por hora aquí." }
        return AhoraVista(FuenteCaza.EXP, mapa ?: "Sin mapa todavía", detalle, null, mapa, riesgo)
    }

    /**
     * La misión (o la Historia) que lleva el piloto ahora; null si no lleva ninguna. Sin paso ni texto, el piloto no tiene nada que hacer
     * ahora (espera algo): el grupo caza otra cosa.
     */
    private fun misionDelPiloto(): String? {
        val piloto = Registro.piloto
        val id = Registro.pilotoMision ?: piloto.actual
        val quieto = Registro.pilotoMision == null && Registro.pilotoTexto.isBlank() && !piloto.pausado
        // Lo de relleno que espera o cede (v1.276: la Jornada, un contrato que se repite) no manda en el mapa: «Ahora» dice lo que se caza (el
        // pase, el equipo, las cartas, el autopiloto) y lo que espera lo dice la tarjeta del piloto en la ficha (v1.277; antes decía «Por una
        // misión» con el pase cazando).
        if (id != null && id in piloto.relleno && !piloto.activo) return null
        return id?.takeIf { piloto.cola.isNotEmpty() && !quieto }
    }

    // ── Bot del juego (borrador por personaje) ───────────────────────────────────────────────────

    private val MODOS = listOf("apenas-basico", "skills-e-basico", "apenas-skills")
    /** clave → (la config del servidor de la que salió, el borrador). */
    private val borradores = HashMap<String, Pair<JSONObject, JSONObject>>()

    private fun configDe(x: Personaje): JSONObject? = (x as? PersonajeAcompanante)?.a?.config ?: Registro.config.takeIf { x.ranura == null }

    private fun borradorDe(x: Personaje): Pair<JSONObject, JSONObject>? {
        val base = configDe(x) ?: return null
        val b = borradores[x.clave]
        if (b != null && b.first === base) return b
        // La config del servidor cambió (o es la primera vez): el borrador parte de ella.
        return (base to EditarConfig.copiar(base)).also { borradores[x.clave] = it }
    }

    private fun botJuegoDe(x: Personaje): BotJuegoVista? {
        val (base, c) = borradorDe(x) ?: return null
        val d = Registro.datos
        val a = (x as? PersonajeAcompanante)?.a
        val (hpItems, hpUmbral) = EditarConfig.pocionesDe(c, "pocoesHp")
        val (spItems, spUmbral) = EditarConfig.pocionesDe(c, "pocoesSp")
        val enRotacion = EditarConfig.skillsDe(c)
        val porId = x.skills.associateBy { it.id }
        val (recoge, radio) = EditarConfig.recogerDe(c)
        val evitados = EditarConfig.evitadosDe(c).toSet()
        val pociones: List<Triple<Int, String, Int>> = if (a == null) Registro.pociones.map { Triple(it.id, it.nombre, it.cantidad) }
            else a.mochila.filter { it.itemId in roidle.nucleo.Pociones.CURA || it.itemId in roidle.nucleo.Pociones.SP }.groupBy { it.itemId }
                .map { (id, l) -> Triple(id, d.objeto(id)?.nombre ?: "Poción $id", l.sumOf { it.cantidad }) }
        fun esSp(id: Int) = if (a == null) Registro.pociones.firstOrNull { it.id == id }?.sp == true else id in roidle.nucleo.Pociones.SP
        fun esHp(id: Int) = if (a == null) Registro.pociones.firstOrNull { it.id == id }?.hp == true else id in roidle.nucleo.Pociones.CURA
        val monstruos = if (a == null) Registro.monstruos.map { MonstruoEvitable(it.especie.toString(), it.nombre, it.especie in evitados) }
            else Registro.catalogo?.mapa(roidle.nucleo.Lugar.base(a.mapa))?.monstruos.orEmpty().map { MonstruoEvitable(it.id.toString(), it.nombre, it.id in evitados) }
        return BotJuegoVista(
            modoAtaque = MODOS.indexOf(EditarConfig.modo(c)).coerceAtLeast(0),
            umbralHp = hpUmbral, umbralSp = spUmbral,
            skills = enRotacion.mapNotNull { id -> porId[id]?.let { SkillVista(id, it.nombre, it.nivel) } },
            disponibles = x.skills.filter { it.sirveParaAtacar && it.nivel > 0 && it.id !in enRotacion }.map { SkillVista(it.id, it.nombre, it.nivel) },
            recoger = recoge, radio = radio,
            pocionesHp = pociones.filter { esHp(it.first) }.map { PocionElegible(it.first, it.second, it.third, it.first in hpItems) },
            pocionesSp = pociones.filter { esSp(it.first) }.map { PocionElegible(it.first, it.second, it.third, it.first in spItems) },
            monstruos = monstruos,
            mapa = nombreMapa(x.mapa) ?: "",
            cambiado = c.toString() != base.toString(),
            hayOriginal = x.ranura == null && Registro.configOriginal != null,
            patadas = roidle.nucleo.PatadasDeTaekwon.leSalen(roidle.nucleo.AjustesDelJuego.clase(x.claseId), porId.mapValues { it.value.nivel })
                .count { it.postura in roidle.nucleo.PatadasDeTaekwon.encendidas(c) },
            patadasContadas = (if (a == null) Registro.bot else a.bot)?.patadas?.texto() ?: "",
        )
    }

    override fun editarBotJuego(clave: String, cambio: CambioBot): String? {
        if (LosDeAlla.es(clave)) return losDeAlla.editarBot(deAlla(clave) ?: return YA_NO_ESTA, cambio)
        val x = personaje(clave) ?: return "No lo encuentro."
        val (base, b) = borradorDe(x) ?: return "La config la manda el servidor al conectar."
        val nueva = when (cambio) {
            is CambioBot.Ataque -> EditarConfig.modoDeAtaque(b, MODOS.getOrElse(cambio.modo) { MODOS[1] })
            is CambioBot.Umbral -> {
                val cual = if (cambio.sp) "pocoesSp" else "pocoesHp"
                EditarConfig.pociones(b, cual, EditarConfig.pocionesDe(b, cual).first, cambio.pct.coerceIn(5, 100))
            }
            is CambioBot.Pocion -> {
                val cual = if (cambio.sp) "pocoesSp" else "pocoesHp"
                val (items, umbral) = EditarConfig.pocionesDe(b, cual)
                EditarConfig.pociones(b, cual, if (cambio.id in items) items - cambio.id else items + cambio.id, umbral)
            }
            is CambioBot.QuitarSkill -> EditarConfig.skills(b, EditarConfig.skillsDe(b) - cambio.id)
            is CambioBot.PonerSkill -> {
                val l = EditarConfig.skillsDe(b)
                if (l.size >= 5) return "Máximo 5 habilidades."
                EditarConfig.skills(b, l + cambio.id)
            }
            is CambioBot.Recoger -> EditarConfig.recoger(b, cambio.si, EditarConfig.recogerDe(b).second)
            is CambioBot.Radio -> EditarConfig.recoger(b, EditarConfig.recogerDe(b).first, cambio.radio.coerceIn(1, 20))
            is CambioBot.Evitar -> {
                val id = cambio.especie.toIntOrNull() ?: return null
                val l = EditarConfig.evitadosDe(b)
                EditarConfig.evitar(b, if (id in l) l - id else l + id)
            }
        }
        borradores[x.clave] = base to nueva
        refrescarYa()
        // Al ignorar a un agresivo que hace daño, el aviso (v1.271): se ignora igual, lo decides tú.
        if (cambio is CambioBot.Evitar) cambio.especie.toIntOrNull()?.takeIf { it in EditarConfig.evitadosDe(nueva) }?.let { return avisoAlIgnorar(x, it) }
        return null
    }

    /**
     * Lo que dice al ignorar a mano a [id] con [x] (v1.271, [roidle.nucleo.Ignorados.avisoAlIgnorar]): si es un agresivo que se le junta y le
     * hace daño. Null si no hay nada que decir.
     */
    private fun avisoAlIgnorar(x: Personaje, id: Int): String? {
        val d = Registro.datos
        val yo = (if (x is PersonajeAcompanante) x.a.luchador(d) else Registro.luchador()) ?: return null
        return roidle.nucleo.Ignorados.avisoAlIgnorar(id, x.mapa, yo, d)
    }

    override fun guardarBotJuego(clave: String): String? {
        if (LosDeAlla.es(clave)) return losDeAlla.guardarBot(deAlla(clave) ?: return YA_NO_ESTA)
        val x = personaje(clave) ?: return "No lo encuentro."
        val (_, b) = borradorDe(x) ?: return "La config la manda el servidor al conectar."
        val ok = conSesion(x) { it.guardarConfig(b) }
        return if (ok) "Guardando en el juego… el resultado sale en el Registro." else "Primero conéctate y espera a entrar al mapa."
    }

    override fun deshacerBotJuego(clave: String): String? {
        if (LosDeAlla.es(clave)) return losDeAlla.deshacerBot(deAlla(clave) ?: return YA_NO_ESTA)
        borradores.remove(personaje(clave)?.clave ?: clave)
        refrescarYa()
        return "Cambios descartados."
    }

    override fun volverAConfigOriginal(clave: String): String? {
        if (LosDeAlla.es(clave)) return alOtro(clave, PedidoDeFicha.BotOriginal)
        val o = Registro.configOriginal ?: return "No hay una config de antes."
        if (Registro.paso != Paso.CAZANDO || !Caza.orden { it.guardarConfig(o) }) return "Primero conéctate y espera a entrar al mapa."
        borradores.remove("p")
        return "Vuelvo a la primera config que vio la app."
    }

    // ── Ajustes › Lo que hace solo (antes Bot › Lo que hace la app) ─────────────────────────────────────────────────────────────────

    /**
     * El modo y los interruptores, el único lugar donde están (v1.204). Antes la rueda › Ajustes del autopiloto tenía una copia de cada
     * uno con otro nombre, y aquí «Elegir mapa y pociones» era el mismo modo que el control de abajo; además, con ese interruptor apagado
     * («Me pregunta») la compra y el refino, ponerse lo de la mochila, encajar cartas y la praça de la principal se frenaban callados
     * aunque sus interruptores siguieran encendidos. Ahora cada interruptor manda solo en lo suyo y el modo solo en el mapa, las
     * pociones y las habilidades.
     */
    private fun botApp(alla: List<VistaPersonaje>): BotAppVista = BotAppVista(listOf(
        // v1.230: solo la build, o también lo de fuera de la build que rinde claramente más. v1.233: el refino arriesgado, primero en el arma
        // y lo definitivo, o todo por igual.
        ParteAutomatica("equipo", "Comprar y refinar equipo", Autopiloto.progresionEquipo, LoQueHaceLaApp.EXPLICA_EQUIPO,
            // v1.258: con su título arriba y textos cortos (cabían cortados en medio control: «Refino: el arma y lo defin…»).
            opciones = listOf(OpcionesDeParte(listOf("Solo la build", "Lo que rinda más"), if (Autopiloto.fueraDeLaBuild) 1 else 0, "Qué se pone, compra y farmea"),
                OpcionesDeParte(listOf("El arma primero", "Todo por igual"), if (Autopiloto.refinoPorIgual) 1 else 0, "Refino arriesgado (arriba del nivel seguro)")),
            // v1.383 (Angel: «Agrega una opción para yo poner cuántos minerales mínimo se ocupan para ir»).
            numero = NumeroDeParte(LoQueHaceLaApp.MINIMO_DE_MINERALES, Autopiloto.minMinerales, roidle.nucleo.PlanDeRefino.MINIMOS.first,
                roidle.nucleo.PlanDeRefino.MINIMOS.last, LoQueHaceLaApp.explicaMinimo(Autopiloto.minMinerales))),
        ParteAutomatica("armazem", "Guardar en el almacén de la Kafra", Preferencias.armazemAutomatico(act), LoQueHaceLaApp.EXPLICA_ARMAZEM),
        ParteAutomatica("culinaria", "Comer y cocinar (la Cocina del juego)", Preferencias.culinariaAutomatica(act), LoQueHaceLaApp.EXPLICA_CULINARIA),
        // v1.341: la Poción de Concentración, la Poción para Despertar y la Poción Berserk, si se pagan solas en su mapa.
        ParteAutomatica("velocidad", "Pociones de velocidad de ataque", Preferencias.velocidadAutomatica(act), LoQueHaceLaApp.EXPLICA_VELOCIDAD),
        // v1.279: el Caballero y el Cruzado con Montar Peco Peco, cuando montado no pega más lento.
        ParteAutomatica("montura", "Subirse al Peco Peco", Preferencias.montarSolo(act), LoQueHaceLaApp.EXPLICA_MONTURA),
        ParteAutomatica("album", "Registrar cartas del álbum", Preferencias.albumAutomatico(act), LoQueHaceLaApp.EXPLICA_ALBUM),
        ParteAutomatica("codex", "Gastar puntos del Codex", Preferencias.codexAutomatico(act), LoQueHaceLaApp.EXPLICA_CODEX),
        ParteAutomatica("pracas", "Usar las plazas de EXP y Zeny", Preferencias.usarPracas(act), LoQueHaceLaApp.EXPLICA_PRACAS),
        // v1.335: la Moneda de MVP (Angel: «que usen las monedas y seleccionen el mvp»).
        ParteAutomatica("monedas", "Usar las Monedas de MVP", Preferencias.usarMonedas(act), LoQueHaceLaApp.EXPLICA_MONEDAS),
        ParteAutomatica("torre", "Subir la Torre sin Fin (gratis)", Preferencias.usarTorre(act), LoQueHaceLaApp.EXPLICA_TORRE),
        // v1.275: la Historia, el Prólogo, los contratos del tablero y las misiones de habilidad que el piloto puede hacer, sin elegirlas.
        // Cómo van las misiones, el pase, las cartas y el equipo (en grupo o cada uno en su zona), una vez para todo: [comoCaza] (v1.375).
        ParteAutomatica("misiones", "Hacer las misiones solas", Preferencias.misionesSolas(act), LoQueHaceLaApp.EXPLICA_MISIONES),
        // v1.274: ya no solo en grupo (quien juega por su cuenta hace el suyo).
        ParteAutomatica("pase", "Misiones del Pase de Batalla", Preferencias.paseActivo(act), LoQueHaceLaApp.EXPLICA_PASE),
        // v1.384: primero las de la build que se le eligió a cada uno, para su equipo; después, las del Álbum.
        ParteAutomatica("cartas", "Farmear cartas: build y álbum", Preferencias.farmearCartas(act), LoQueHaceLaApp.EXPLICA_CARTAS),
        // Sin límite de tiempo (v1.352: antes, un tope por día); «Todo automático» no lo enciende.
        ParteAutomatica("farmeo", "Farmear el equipo", Preferencias.farmearEquipo(act), LoQueHaceLaApp.EXPLICA_FARMEO,
            enTodo = false, detalle = detalleFarmeo()),
    ).map { it.copy(ultimo = ultimoDe(it.clave, it.encendida, alla) + apagadoEnFichas(it.clave, it.encendida, alla)) },
        Autopiloto.Modo.values().indexOf(Autopiloto.modo), LoQueHaceLaApp.EXPLICA_MODO, propuestas(), estadoMapaBot(), comoCaza())

    /**
     * «Cómo caza el grupo» (v1.375; Angel, 26-dic: «un interruptor para todo que pueda elegir entre grupo o farmear por su cuenta»): el grupo que lleva
     * el autopiloto. Null si ninguno de tus grupos se arma: una cuenta sola no tiene qué elegir.
     */
    private fun comoCaza(): ComoCazaVista? {
        if (!Preferencias.grupo(act).activo) return null
        val si = Preferencias.porSuCuenta(act)
        // Con más de un grupo armado, de cuál se habla: los otros los lleva su líder y van juntos.
        val (r, cuentas) = repartoAhora()
        val suyo = roidle.nucleo.TusGrupos.grupoDeLaConductora(r, cuentas)
        val cual = suyo?.takeIf { r.armados(cuentas).size > 1 }?.let { n ->
            " Vale para el grupo que lleva el autopiloto (${r.grupo(n).nombre.ifBlank { "Grupo $n" }}); tus otros grupos van juntos." }.orEmpty() +
            (if (suyo != null && r.grupo(suyo).loLlevaElOtro) " Con los dos teléfonos sincronizados vale lo que elijas en el otro, que lleva el grupo." else "")
        return ComoCazaVista(si, FarmeoDeEquipo.comoCazan.takeIf { si && Registro.activo && it.isNotBlank() }?.let { "Ahora, $it." }.orEmpty(),
            Autopiloto.formasDeCazar?.takeIf { Registro.activo }?.let { f -> roidle.nucleo.ComoCazaElGrupo.texto(f) { nombreMapa(it) ?: it } }.orEmpty(),
            LoQueHaceLaApp.EXPLICA_COMO_CAZA + cual)
    }

    /**
     * Debajo del título de cada interruptor (v1.258): lo último que hizo, cuándo y quién («Hace 12 min · Bruma: Voy a la Kafra de
     * Prontera…»). Antes no había forma de saber si un interruptor encendido estaba haciendo algo sin leer el registro entero. Con el grupo en dos teléfonos
     * (v1.386), lo último de los dos: [alla], los del otro.
     */
    private fun ultimoDe(clave: String, encendida: Boolean, alla: List<VistaPersonaje>, ahora: Long = System.currentTimeMillis()): String {
        if (!encendida) return "Apagado"
        if (clave == "torre") torreSinGrupo()?.let { return it }
        val deAqui = Registro.ultimaDe(clave)?.let { Triple(it.en, it.quien, it.texto) }
        val deAlla = alla.mapNotNull { v -> v.haceSolo.firstOrNull { it.clave == clave }?.ultimo?.let { Triple(it.en, v.nombre, it.texto) } }
        val (en, quien, texto) = (listOfNotNull(deAqui) + deAlla).maxByOrNull { it.first }
            ?: return if (Registro.activo) "Encendido · todavía nada en esta sesión" else "Encendido · empieza al conectar"
        return hace(ahora - en) + " · " + (quien.takeIf { it.isNotBlank() }?.let { "$it: " } ?: "") + texto
    }

    /** Debajo del interruptor de Ajustes encendido (v1.281): a quiénes se lo apagaste en su ficha (« · Apagado en la ficha de Bruma»). */
    private fun apagadoEnFichas(clave: String, encendida: Boolean, alla: List<VistaPersonaje>): String {
        if (!encendida || !roidle.nucleo.LoQueHaceCadaUno.esDeCadaUno(clave)) return ""
        val nombres = (listOf(Registro.nombrePersonaje) + Acompanantes.lista.map { it.nombre }).filter { it.isNotBlank() }
        val sin = roidle.nucleo.LoQueHaceCadaUno.sinEsto(Preferencias.apagadasDeTodos(act), clave, nombres) +
            alla.filter { v -> v.haceSolo.any { it.clave == clave && !it.propio } }.map { it.nombre }
        return if (sin.isEmpty()) "" else " · Apagado en la ficha de ${sin.joinToString(", ")}"
    }

    /**
     * La Torre sin Fin pide un grupo de exactamente [roidle.nucleo.Torre.MIEMBROS] (v1.274) y la sube la líder del grupo del juego: la de
     * cualquiera de tus grupos (v1.294; hasta la v1.292 aquí solo se contaba el primero armado, y un Grupo 2 de 4 que sí subía salía como si no).
     * Sin grupo armado, o sin ninguno de ese tamaño (tus cuentas y, en el primero, los otros personajes tuyos), no sube, y debajo del interruptor
     * lo dice (antes quedaba «todavía nada en esta sesión», como si fuera a subir). Null si puede (o si el líder va en el navegador: lo ve la
     * sesión con el grupo del juego).
     */
    private fun torreSinGrupo(): String? {
        if (liderDelNavegador() != null) return null
        val (r, cuentas) = repartoAhora()
        val pide = roidle.nucleo.Torre.MIEMBROS
        val armados = r.armados(cuentas)
        val n = armados.firstOrNull() ?: return if (r.conectan(cuentas).size > 1)
            "Encendido · todas juegan solas: la Torre pide un grupo de $pide (ármalo en Ajustes › Cuentas y grupos)"
        else "Encendido · se conecta una sola cuenta: la Torre pide un grupo de $pide"
        fun tam(g: Int) = r.miembros(g, cuentas).size + if (g == n) Preferencias.grupo(act).otrosNombres.size else 0
        // El que va en dos teléfonos (v1.385) no sube: los 4 tienen que ir en uno.
        val enteros = armados.filter { !r.grupo(it).enDosTelefonos }
        if (enteros.any { tam(it) == pide }) return null
        if (enteros.isEmpty()) return "Encendido · ${roidle.nucleo.TusGrupos.nombre(r, n)} va en dos teléfonos: a la Torre suben los $pide desde uno solo"
        return "Encendido · " + unir(armados.map { "${roidle.nucleo.TusGrupos.nombre(r, it)} tiene ${tam(it)}" }) +
            ": la Torre pide un grupo de exactamente $pide"
    }

    /** «Hace un momento», «Hace 12 min», «Hace 2 h», «Hace 3 días». */
    private fun hace(ms: Long): String {
        val min = ms / 60_000
        return when {
            min < 1 -> "Hace un momento"
            min < 60 -> "Hace $min min"
            min < 24 * 60 -> "Hace ${min / 60} h"
            else -> "Hace ${min / (24 * 60)} días"
        }
    }

    /**
     * Lo que el autopiloto quiere hacer y espera tu «Hazlo» (v1.258, en Bot; antes solo en Límites › Lo que propone): con «Me pregunta»,
     * todo; con «Automático» o «Apagado», las compras y los farmeos de equipo (el mapa, las pociones y las habilidades los hace o no los
     * hace él). Sin lo que dejaste para después con «Ahora no».
     */
    private fun propuestas(): List<PropuestaVista> {
        val ahora = System.currentTimeMillis()
        val quien = Autopiloto.nombrePrincipal().ifBlank { nombreDelLugar(0) }
        return Autopiloto.acciones.filter { a ->
            !Autopiloto.pospuesta(a.clave, ahora) &&
                (Autopiloto.modo == Autopiloto.Modo.CONFIRMAR || a is Autopiloto.Accion.Comprar || a is Autopiloto.Accion.Farmear)
        }.map { a ->
            when (a) {
                is Autopiloto.Accion.Mapa -> PropuestaVista(a.clave, "Cambiar de mapa", a.texto.removePrefix("Mapa: "))
                is Autopiloto.Accion.Pociones -> PropuestaVista(a.clave, "Pociones de $quien", a.texto.removePrefix("Pociones: ").replaceFirstChar { it.uppercase() })
                is Autopiloto.Accion.Rol -> PropuestaVista(a.clave, "Roles y habilidades", a.texto.removePrefix("Roles: "))
                is Autopiloto.Accion.Comprar -> PropuestaVista(a.clave, "Comprar para $quien", a.texto)
                is Autopiloto.Accion.Farmear -> PropuestaVista(a.clave, "Farmear para $quien", a.texto)
            }
        }
    }

    /**
     * Dónde caza la cuenta que lleva el autopiloto y qué hará el autopiloto con el mapa, para la tarjeta del modo (v1.258); null si no está
     * cazando. Con otro grupo o cuentas solas cazando en otro mapa, por su nombre las que van con ella (v1.292: «Arkan y Bruma cazan en…»;
     * antes «Cazan en…» parecía de todas).
     */
    private fun estadoMapaBot(): String? {
        if (Caza.ranurasIndividuales != null) return null
        val l = personajes()
        val x = l.firstOrNull { it.ranura == null } ?: return null
        val aqui = roidle.nucleo.Lugar.base(x.mapa)
        if (!x.cazando || aqui.isBlank()) return null
        val cazan = l.filter { it.cazando }
        val conElla = cazan.filter { p -> p.ranura?.let { Acompanantes.de(it)?.independiente != true } ?: true }
        val sujeto = when {
            conElla.size < cazan.size -> unir(conElla.map { it.nombre.ifBlank { "Tu cuenta" } }) + if (conElla.size > 1) " cazan" else " caza"
            cazan.size > 1 -> "Cazan"
            else -> "Caza"
        }
        return "$sujeto en ${nombreMapa(aqui) ?: aqui}." + (siguienteMapa(aqui)?.let { " $it" } ?: "")
    }

    override fun hacerPropuesta(clave: String): String? {
        val a = Autopiloto.acciones.firstOrNull { it.clave == clave } ?: run { refrescarYa(); return "Ya no hace falta: el autopiloto lo volvió a calcular." }
        if (!Caza.hacer(a)) return "Conéctate primero."
        Autopiloto.pospuestas.remove(clave)
        refrescarYa()
        return when (a) {
            is Autopiloto.Accion.Mapa -> "Vamos a ${nombreMapa(a.mapa) ?: a.mapa}."
            is Autopiloto.Accion.Pociones -> "Cambio las pociones del bot."
            is Autopiloto.Accion.Rol -> "Aplico los roles y las habilidades."
            is Autopiloto.Accion.Comprar -> "Voy a comprar ${a.rec.objeto.nombre}."
            is Autopiloto.Accion.Farmear -> "Voy a farmear ${a.rec.objeto.nombre}."
        }
    }

    override fun posponerPropuesta(clave: String): String? {
        Autopiloto.posponer(clave)
        refrescarYa()
        return "Lo dejo: no te lo vuelvo a proponer en 1 h."
    }

    /**
     * Debajo de «Farmear el equipo» (v1.226): apagado, lo que haría si lo enciendes (la vista previa: se le pide al servicio con la pantalla
     * abierta, cada 15 min); encendido, la salida de ahora; y lo que dejó la última salida.
     */
    private fun detalleFarmeo(): String {
        val encendido = Preferencias.farmearEquipo(act)
        val ahora = System.currentTimeMillis()
        if (!encendido && ahora - FarmeoDeEquipo.vistaPreviaEn > 15 * 60_000L) {
            // Se marca antes de pedirla: el servicio la puede calcular (o dejarla para dentro de un minuto) antes de que vuelva el pedido.
            val antes = FarmeoDeEquipo.vistaPreviaEn
            FarmeoDeEquipo.vistaPreviaEn = ahora
            // Sin el servicio (desconectado) no hay vista previa: la de antes ya no vale.
            if (!Caza.vistaPreviaEquipoYa()) { FarmeoDeEquipo.vistaPreviaEn = antes; FarmeoDeEquipo.vistaPrevia = "" }
        }
        val hoy = if (encendido) FarmeoDeEquipo.texto.takeIf { it.isNotBlank() }?.let { "Ahora: $it" } else FarmeoDeEquipo.vistaPrevia.takeIf { it.isNotBlank() }
        return listOfNotNull(hoy, FarmeoDeEquipo.ultimoInforme.takeIf { it.isNotBlank() }?.let { "Última salida: $it" }).joinToString("\n")
    }

    override fun todoAutomatico(encender: Boolean): String? {
        AjustesDelGrupo.alTocarlas(act.almacenes)?.let { return it }
        LoQueHaceLaApp.todo(act, encender)
        refrescarYa()
        return if (encender) "Todo automático encendido." else "Todo apagado: el mapa, las pociones y las habilidades te los propongo con «Hazlo»."
    }

    /** Un interruptor de lo que hace solo, en la ficha de uno (v1.281): se guarda por su nombre y se aplica ya. */
    override fun haceSoloDe(clave: String, parte: String, hacer: Boolean): String? {
        if (!roidle.nucleo.LoQueHaceCadaUno.esDeCadaUno(parte)) return null
        if (LosDeAlla.es(clave)) return alOtro(clave, PedidoDeFicha.Solo(parte, hacer), "solo $parte") { v ->
            v.copy(haceSolo = v.haceSolo.map { if (it.clave == parte) it.copy(propio = hacer) else it })
        }
        val x = personaje(clave) ?: return "Ya no está en la lista: vuelve a abrir su ficha."
        val nombre = x.nombre.trim()
        if (nombre.isEmpty()) return "Todavía no sé su nombre: espera a que entre."
        Preferencias.guardarDeCadaUno(act, nombre, parte, hacer)
        Caza.aplicarDeCadaUno(nombre, parte, hacer)
        refrescarYa()
        val texto = roidle.nucleo.LoQueHaceCadaUno.texto(parte)
        return when {
            !Preferencias.general(act, parte) -> "$nombre: «$texto» ${if (hacer) "encendido" else "apagado"}. En Ajustes › Lo que hace solo sigue apagado: no lo hace nadie hasta que lo enciendas ahí."
            hacer -> "$nombre vuelve a «$texto»."
            else -> "$nombre: ${alApagarParaUno(parte)}. Los demás siguen igual."
        }
    }

    override fun parteAutomatica(clave: String, encender: Boolean): String? {
        AjustesDelGrupo.alTocarlas(act.almacenes)?.let { return it }
        LoQueHaceLaApp.cambiar(act, clave, encender)
        refrescarYa()
        return when (clave) {
            "equipo" -> if (encender) "Compra, se pone, encaja y refina lo de la build solo, con cualquier modo." else "Ya no compra, no refina, no encaja ni se pone nada solo."
            "armazem" -> if (encender) "Guarda en el almacén de la Kafra el refino que sobra y lo que guardas sin usar cuando la mochila pesa." else "Ya no va al almacén: lo que guardas se queda en la mochila."
            "culinaria" -> if (encender) "Come las comidas de los atributos de su build y cocina con el kit, el libro y los ingredientes que lleve." else "Ya no come ni cocina: los kits, los libros y las comidas se venden según tus reglas."
            "velocidad" -> if (encender) "Quien pega con armas compra y toma la poción de velocidad que se pague sola en su mapa."
                else "Ya no compra ni toma pociones de velocidad: las que lleve se venden según tus reglas."
            "montura" -> if (encender) "Quien sabe Montar Peco Peco se sube solo cuando montado no pega más lento (Maestría de Caballería 5) o su bot usa Blandir Lanza."
                else "Ya no se sube al Peco Peco solo; quien ya va montado sigue montado."
            "pracas" -> if (encender) null else "Plazas apagadas: quien esté en la fila la deja; quien ya está adentro termina su tiempo y vuelve."
            "monedas" -> if (encender) "Quien tenga una Moneda de MVP la usa con el MVP de la semana que más fácil le resulte (desde el nivel 70; nunca paga por revivir)."
                else "Monedas de MVP guardadas: nadie va a la Sala de MVP; quien ya está adentro termina la pelea."
            "torre" -> if (encender) "Sube sola la Torre sin Fin una vez por día con la entrada gratis de los 4 (nunca paga)."
                else "Torre apagada: quien va de camino vuelve a cazar; quien ya está adentro termina la subida."
            "misiones" -> if (encender) "El piloto toma solo la Historia, los contratos del Tablón y lo demás que puede hacer" +
                (if (Registro.activo) "." else "; empieza al conectar.")
                else "Ya no toma misiones solo: lo que tomó sale de su cola; lo que elegiste tú sigue."
            "pase" -> if (encender) (if (Registro.activo) null else "Se empieza al conectar.")
                else if (Preferencias.farmearCartas(act)) "Pase apagado. El farmeo de cartas sigue encendido: el grupo puede seguir cazando un solo monstruo por su carta." else null
            "cartas" -> if (encender) (if (Registro.activo) null else "Se empieza al conectar.")
                else if (Preferencias.paseActivo(act)) "Farmeo de cartas apagado. El pase sigue encendido: el grupo puede seguir cazando un solo monstruo por una misión del pase." else null
            "farmeo" -> if (encender) "Sale a farmear las piezas de la build que les faltan, sin límite de tiempo" +
                (if (Registro.activo) "." else "; empieza al conectar.") + " Mientras haya dónde buscarlas, el pase y las cartas esperan."
                else "Farmear el equipo apagado: si estaban en una salida, vuelven a seguir al líder y a subir."
            else -> null
        }
    }

    /** «Mínimo de minerales para ir a la forja» (v1.383): la forja lo mira en su próxima vuelta (cada minuto). */
    override fun numeroAutomatico(clave: String, valor: Int) {
        if (clave != "equipo" || AjustesDelGrupo.alTocarlas(act.almacenes) != null) return
        Autopiloto.minMinerales = valor
        Preferencias.guardarAutopiloto(act)
        refrescarYa()
    }

    /**
     * Las opciones de «Comprar y refinar equipo» (v1.230): solo la build, o también lo de fuera de la build que rinde claramente más; y el refino
     * arriesgado (v1.233). Se aplican ya.
     */
    override fun opcionAutomatica(clave: String, fila: Int, opcion: Int): String? {
        AjustesDelGrupo.alTocarlas(act.almacenes)?.let { return it }
        if (clave == "equipo" && fila == 1) {
            Autopiloto.refinoPorIgual = opcion == 1
            Preferencias.guardarAutopiloto(act)
            refrescarYa()
            return if (opcion == 1) "Refino todo por igual: el refino arriesgado (arriba del nivel seguro) va a la pieza de menor refino, sea cual sea."
                else "Refino: el arma y lo definitivo primero. El refino arriesgado (arriba del nivel seguro) va primero al arma y a las piezas que su " +
                    "build deja hasta el final; lo que cambia en una fase siguiente, después (lo que sube con riesgo se pierde al cambiarla). " +
                    "Los pasos seguros, en todas."
        }
        if (clave == "equipo" && fila == 0) {
            Autopiloto.fueraDeLaBuild = opcion == 1
            Preferencias.guardarAutopiloto(act)
            refrescarYa()
            return if (opcion == 1) "Lo que rinda más: también se pone, compra en la plaza de Prontera y farmea lo de fuera de la build que rinde claramente " +
                "más que lo de la build en esa ranura (con lo que vale cada bono para él medido con el motor; si es una compra, el cálculo de EXP por " +
                "hora en su mapa no la tiene que ver peor). Con lo que rinde casi igual, va lo de la build."
                else "Solo la build: se pone, compra y farmea solo las piezas de su build. Lo de fuera que ya tenga solo va en un lugar vacío; lo del " +
                    "Edén, además, mientras ahí no lleve nada de la build (el arma del Edén, si rinde más). Lo que lleva puesto se queda hasta tener " +
                    "algo de la build que rinda igual o más."
        }
        return null
    }

    /**
     * «Cómo caza el grupo» (v1.375): en grupo o «Farmear por mi cuenta», para todo lo que caza. Se aplica ya: lo de ahora (el mapa que elige el
     * autopiloto, una pieza, una carta, el pase, una misión) se calcula otra vez.
     */
    override fun comoCazaElGrupo(opcion: Int): String? {
        AjustesDelGrupo.alTocarlas(act.almacenes)?.let { return it }
        val si = opcion == 1
        if (si == Preferencias.porSuCuenta(act)) return if (si) "El grupo ya caza con «Farmear por mi cuenta»." else "El grupo ya caza en grupo."
        Preferencias.guardarPorSuCuenta(act, si)
        Caza.aplicarComoCazanYa()
        refrescarYa()
        return if (si) "Farmear por mi cuenta, en todo lo que caza el grupo: en el mismo mapa, cada uno caza su zona, siempre. Matan más y caen más " +
            "objetos; la EXP puede subir o bajar. Quien lleva el grupo no se separa y el que solo apoya va con él."
            else "En grupo: van todos juntos, con quien lleva el grupo, en todo lo que cazan."
    }

    override fun modoAutopiloto(modo: Int): String? {
        val m = Autopiloto.Modo.values().getOrNull(modo) ?: return null
        AjustesDelGrupo.alTocarlas(act.almacenes)?.let { return it }
        Autopiloto.modo = m
        Preferencias.guardarAutopiloto(act)
        refrescarYa()
        return when (m) {
            Autopiloto.Modo.APAGADO -> "Apagado: no cambia mapa, pociones ni habilidades. Lo demás sigue con su interruptor."
            Autopiloto.Modo.CONFIRMAR -> "Te propongo cada cambio de mapa, pociones o habilidades; lo haces con «Hazlo», arriba en Inicio."
            Autopiloto.Modo.AUTO -> "Automático: cambia mapa, pociones y habilidades cuando conviene."
        }
    }

    // ── Actualizaciones (v1.204) ─────────────────────────────────────────────────────────────────

    override fun actualizarSola(encender: Boolean): String? {
        Preferencias.guardarActualizarSola(act, encender)
        refrescarYa()
        if (!encender) return "Ya no se instala sola: cuando haya una versión nueva, aquí sale «Actualizar a v…»."
        if (!Actualizador.conLlave(act)) { pantalla?.dialogoLlaveGitHub(); return "Para ver las versiones nuevas falta la llave de GitHub." }
        Actualizador.buscar(act, aMano = true)
        if (pantalla?.pedirPermisoDeInstalar() == true) return "Permite «Instalar apps desconocidas» para RO Idle: así se instala sola."
        return if (android.os.Build.VERSION.SDK_INT >= 31) "Se actualiza sola: busca cada 3 h y se instala cuando nadie está comprando, en la forja " +
            "ni en una plaza, con la app cerrada. Si estaba conectada, se vuelve a conectar sola."
            else "Se actualiza sola, pero en este Android cada instalación pide que la confirmes: te aviso con una notificación."
    }

    override fun buscarActualizacion(): String? {
        if (!Actualizador.conLlave(act)) { pantalla?.dialogoLlaveGitHub(); return null }
        Actualizador.buscar(act, aMano = true)
        refrescarYa()
        return null
    }

    override fun instalarActualizacion(): String? {
        val v = Actualizador.nueva ?: return "No hay una versión nueva: toca «Buscar ahora»."
        if (Actualizador.ocupada) return "Un momento: todavía la estoy bajando."
        if (pantalla?.pedirPermisoDeInstalar() == true) return "Permite «Instalar apps desconocidas» para RO Idle y vuelve a tocar «Actualizar a v${v.nombre}»."
        Actualizador.instalar(act, aMano = true)
        refrescarYa()
        return "Instalando la v${v.nombre}: la app se cierra un momento" + (if (Registro.activo) " y se vuelve a conectar sola." else "; después ábrela de nuevo.")
    }

    override fun llaveDeGitHub(): String? {
        pantalla?.dialogoLlaveGitHub()
        return null
    }

    override fun borrarAlertas(): String? {
        Seguridad.borrar(act)
        refrescarYa()
        return "Lista borrada. Si el juego vuelve a avisar algo de tus cuentas, aparece aquí."
    }

    // ── Hallazgos (v1.369) ───────────────────────────────────────────────────────────────────────

    private var hallazgosFirma = ""
    private var hallazgosVista: List<HallazgoVista> = emptyList()
    private val horaDeHallazgo = java.text.SimpleDateFormat("HH:mm", Locale.US)
    private val diaDeHallazgo = java.text.SimpleDateFormat("d MMM", Locale("es"))

    /**
     * Los hallazgos para la pantalla (v1.369), del más nuevo al más viejo: cada pieza de equipo, carta u objeto raro o que le sirve a quien lo
     * recogió, con su nombre del juego, quién, dónde, cuándo («Hoy», «Ayer», «23 dic»), sus runas y qué pasa con él. Si quien lo recogió ya lo
     * lleva puesto (se lo puso la app), lo dice. Con el grupo en dos teléfonos, también lo de los del otro (v1.387). Se rehace solo cuando cambia algo
     * (un hallazgo, lo puesto de alguien, el día).
     */
    private fun hallazgos(lista: List<Personaje>): List<HallazgoVista> {
        val h = Registro.hallazgos
        val deAlla = Registro.hallazgosDeAlla
        // Lo que lleva puesto cada uno ahora: la pieza (con sus runas) que recogió y se puso.
        val mochilas = lista.map { it.quien to it.mochila } + (if (deAlla.isEmpty()) emptyList() else ConOtroTelefono.compartidas.map { it.nombre to it.mochila })
        val puesto = mochilas.associate { (quien, m) -> quien to m.filter { it.equipado }.map { it.itemId to it.runas }.toSet() }
        fun numeroDelDia(d: java.util.Calendar) = d.get(java.util.Calendar.YEAR) * 1000 + d.get(java.util.Calendar.DAY_OF_YEAR)
        val hoy = numeroDelDia(java.util.Calendar.getInstance())
        val ayer = numeroDelDia(java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) })
        val firma = "${h.version}|${deAlla.hashCode()}|${puesto.hashCode()}|$hoy"
        if (firma == hallazgosFirma) return hallazgosVista
        val visto = h.visto
        val cal = java.util.Calendar.getInstance()
        hallazgosVista = (if (deAlla.isEmpty()) h.recientes() else (h.recientes() + deAlla).sortedByDescending { it.cuando }).map { x ->
            val o = Registro.datos.objeto(x.itemId)
            cal.timeInMillis = x.cuando
            val dia = numeroDelDia(cal)
            val loLleva = x.tipo == roidle.nucleo.Hallazgos.Tipo.EQUIPO && puesto[x.quien]?.contains(x.itemId to x.runas) == true
            HallazgoVista(
                clave = "${x.cuando}|${x.quien}|${x.itemId}",
                hora = horaDeHallazgo.format(java.util.Date(x.cuando)),
                dia = when (dia) { hoy -> HallazgoVista.HOY; ayer -> "Ayer"; else -> diaDeHallazgo.format(java.util.Date(x.cuando)).trimEnd('.') },
                quien = x.quien, nombre = roidle.nucleo.EquipoDeBuild.nombreConRanuras(o, x.itemId).replaceFirstChar { it.uppercase() }, cantidad = x.cantidad,
                tipo = when (x.tipo) {
                    roidle.nucleo.Hallazgos.Tipo.EQUIPO -> TipoHallazgo.EQUIPO
                    roidle.nucleo.Hallazgos.Tipo.CARTA -> TipoHallazgo.CARTA
                    roidle.nucleo.Hallazgos.Tipo.OBJETO -> TipoHallazgo.OBJETO
                },
                destino = when {
                    loLleva -> DestinoHallazgo.PUESTO
                    x.destino == roidle.nucleo.Hallazgos.Destino.LE_SIRVE -> DestinoHallazgo.LE_SIRVE
                    x.destino == roidle.nucleo.Hallazgos.Destino.GUARDA -> DestinoHallazgo.GUARDA
                    else -> DestinoHallazgo.VENDE
                },
                nota = when {
                    // Puesta la que iba a la tienda: rendía más que la que llevaba.
                    loLleva && x.destino == roidle.nucleo.Hallazgos.Destino.VENDE && !x.buscado -> "Rinde más que la que llevaba"
                    // Lo que la destaca es su runa (cuál, la dicen sus runas).
                    x.destino == roidle.nucleo.Hallazgos.Destino.GUARDA && x.legendaria && !x.buscado -> "Trae runa Legendaria"
                    // «Lo guarda» ya lo dice su píldora: aquí, por qué.
                    else -> roidle.nucleo.Hallazgos.nota(x).removePrefix("Lo guarda: ").replaceFirstChar { it.uppercase() }
                },
                mapa = nombreMapa(x.mapa),
                runas = x.runas.map { RunaVista(roidle.nucleo.Runas.texto(it), it.rareza.coerceIn(0, 3)) },
                // De las cartas el juego no publica la tasa (la app usa la de la guía): no se dice como dato.
                raro = if (x.raro && x.tipo != roidle.nucleo.Hallazgos.Tipo.CARTA) roidle.nucleo.Hallazgos.unoDeCada(x.chance) else null,
                buscado = x.buscado, destacado = x.destacado || loLleva, nuevo = x.cuando > visto, itemId = x.itemId)
        }
        hallazgosFirma = firma
        return hallazgosVista
    }

    /** Lo que recogió [x] en la última hora (v1.387), aunque no sea para la lista; null si nada (o si la app acaba de abrir). */
    private fun ultimaHoraDe(x: Personaje): RecogidoVista? =
        Registro.recogidos.enLaHora(x.nombre, System.currentTimeMillis()).takeIf { it.objetos > 0 }?.let { RecogidoVista(it.objetos, it.hallazgos) }

    override fun hallazgosVistos() {
        if (hallazgosVista.none { it.nuevo }) return
        // El reloj del otro teléfono puede ir unos segundos adelante: hasta el último que se ve.
        Registro.hallazgos.marcarVistos(maxOf(System.currentTimeMillis(), Registro.hallazgosDeAlla.firstOrNull()?.cuando ?: 0L))
        refrescarYa()
    }

    // ── Registro ─────────────────────────────────────────────────────────────────────────────────

    private var registroCrudo = ""
    private var registroVista: List<LineaVista> = emptyList()

    private fun registro(): List<LineaVista> {
        val crudo = Registro.bitacora(300)
        if (crudo == registroCrudo) return registroVista
        registroCrudo = crudo
        val lineas = roidle.nucleo.BitacoraCompacta.seleccionar(crudo.lines().filter { it.isNotBlank() }, 100)
        val conocidos = nombresConocidos()
        registroVista = lineas.asReversed().map { l ->
            val texto = l.substringAfter("  ")
            val (quien, sinNombre) = quienDeLinea(texto, conocidos)
            LineaVista(l.substringBefore("  ").take(5), tipoDeLinea(texto), sinNombre, quien)
        }
        return registroVista
    }

    /**
     * De quién es una línea (v1.265, para Actividad): «[Bruma] murió en …» y «Compra [Bruma]: voy a comprar …» son de Bruma (el nombre sale
     * de la línea); sin nombre, de la principal o de todos (null). Devuelve el nombre y la línea sin él.
     */
    internal fun quienDeLinea(t: String, conocidos: Collection<String> = nombresConocidos()): Pair<String?, String> {
        // Solo un nombre de la cuenta: «Gorro [1]: …» o «Mandoble [2]» no son de nadie.
        fun esDeLaCuenta(n: String) = n.isNotBlank() && conocidos.any { it.equals(n, ignoreCase = true) }
        if (t.startsWith("[")) {
            val f = t.indexOf("] ")
            if (f in 2..40 && esDeLaCuenta(t.substring(1, f))) return t.substring(1, f) to t.substring(f + 2)
        }
        // «Prefijo [Nombre]: …» (la compra, la forja, la progresión del equipo de un acompañante).
        val a = t.indexOf(" [")
        if (a in 1..24 && t.substring(0, a).none { it == ' ' || it == ':' }) {
            val f = t.indexOf("]: ", a + 2)
            if (f in (a + 3)..(a + 42) && esDeLaCuenta(t.substring(a + 2, f))) return t.substring(a + 2, f) to (t.substring(0, a) + ": " + t.substring(f + 3))
        }
        return null to t
    }

    /** Los nombres de los personajes de la cuenta (la principal y los acompañantes). */
    private fun nombresConocidos(): List<String> = (listOf(Registro.nombrePersonaje) + Acompanantes.lista.map { it.nombre }).filter { it.isNotBlank() }

    private val ALERTA = Regex("Detenida|falló|falla|no aceptó|no dejó|error|murió|Muerte|lleva 35 s|rechaz|se quedó sin|no se pudo|no pude", RegexOption.IGNORE_CASE)
    private val NIVEL = Regex("subí .* a nivel|Codex: subo|cambio de clase|ya es ", RegexOption.IGNORE_CASE)
    private val BOTIN = Regex("Cayó|recog|carta", RegexOption.IGNORE_CASE)
    private val TIENDA = Regex("tienda|vend|compr|Refino|Forja|zeny", RegexOption.IGNORE_CASE)
    private val MAPA = Regex("Viajo|Llegué|Cambio de mapa|Canales|Entré al mapa|viaja", RegexOption.IGNORE_CASE)
    private val MISION = Regex("Misión|Misiones|Eden|pase", RegexOption.IGNORE_CASE)
    private val BOT = Regex("bot|config|Motor|Build:|autopiloto", RegexOption.IGNORE_CASE)

    private fun tipoDeLinea(t: String): TipoLinea = when {
        ALERTA.containsMatchIn(t) -> TipoLinea.ALERTA
        NIVEL.containsMatchIn(t) -> TipoLinea.NIVEL
        BOTIN.containsMatchIn(t) -> TipoLinea.BOTIN
        TIENDA.containsMatchIn(t) -> TipoLinea.TIENDA
        MAPA.containsMatchIn(t) -> TipoLinea.MAPA
        MISION.containsMatchIn(t) -> TipoLinea.MISION
        BOT.containsMatchIn(t) -> TipoLinea.BOT
        else -> TipoLinea.RED
    }

    /**
     * Los de la cuenta de un vistazo, una línea cada uno (v1.265): va arriba del informe, para que lo de todos llegue aunque el chat corte
     * lo largo (Angel pegó un informe que se cortó antes de las líneas del grupo).
     */
    private fun deUnVistazo(): String {
        val pp = vista.todos
        if (pp.isEmpty()) return ""
        return buildString {
            appendLine("── De un vistazo (${pp.size}) ──")
            pp.forEach { p ->
                val nv = listOfNotNull(p.nivelBase, p.nivelClase).joinToString("/")
                val vida = if (p.hpMax > 0) "HP ${p.hp * 100 / p.hpMax} %" else null
                val hoy = p.hoy?.let { h -> "hoy ${h.minutos} min cazando, ${h.monstruos} monstruos, ${h.muertes} muertes" }
                appendLine(listOfNotNull(p.nombre + (if (p.deAlla) " (en el otro teléfono)" else ""), p.claseNombre.ifBlank { null }, nv.ifBlank { null }?.let { "Nv $it" }, p.frase,
                    p.resumen.mapa, vida, p.expHora.takeIf { it != "—" }?.let { if (p.expCalculada) "≈$it EXP/h (calculada)" else "$it EXP/h" }, hoy, p.aviso?.texto?.let { "aviso: $it" })
                    .joinToString(" · "))
            }
        }
    }

    override fun copiarRegistro(): String? {
        val pp = act.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        pp.setPrimaryClip(ClipData.newPlainText("RO Idle", deUnVistazo() + Registro.todo()))
        return "Copiado. Pégalo en el chat."
    }

    // ── Cuentas y perfiles ───────────────────────────────────────────────────────────────────────

    /** Tus cuentas guardadas (v1.292: todas iguales, en el orden de tus grupos), con dónde juega cada una, su clase y su nivel (v1.377). */
    private fun cuentas(): List<CuentaVista> {
        val (r, cuentas) = repartoAhora()
        return ordenDeLugares().filter { it in cuentas }.map { l ->
            val a = if (l == 0) null else Acompanantes.de(l - 1)
            val q = Credenciales.quienEs(act, Credenciales.cuenta(act, l))
            val conectada = if (l == 0) Registro.activo && Caza.ranurasIndividuales == null && Registro.paso == Paso.CAZANDO else a?.paso == Paso.CAZANDO
            CuentaVista(if (l == 0) "p" else "a${l - 1}", nombreDelLugar(l),
                listOf(roidle.nucleo.TusGrupos.textoDeLugar(r, r.lugar(l)), q.detalle).filter { it.isNotBlank() }.joinToString(" · "), iconoDeClase(q.clase), conectada)
        }
    }

    private fun perfiles(): List<PerfilVista> {
        val actual = try { Credenciales.equipoActual(act) } catch (e: Exception) { return emptyList() }
        return Credenciales.perfiles(act).map { pf ->
            val suyas = pf.cuentas
            PerfilVista(pf.nombre, pf.nombre, pf.reparte(), roidle.nucleo.Perfiles.igual(pf, actual), pf.conTitulo().flatMap { sec ->
                sec.lugares.mapIndexed { i, l -> renglonDe(Credenciales.quienEs(act, suyas[l]), lider = l == sec.lider, titulo = if (i == 0) sec.titulo else "") }
            })
        }
    }

    private fun aManoVista(m: Preferencias.AMano): List<AManoVista> {
        if (m.nadie) return emptyList()
        return listOfNotNull(m.principal.ifBlank { null }?.let { AManoVista(it, null) }) + m.acompanantes.sorted().map { r ->
            AManoVista(Acompanantes.de(r)?.nombre?.ifBlank { null } ?: nombreDelLugar(r + 1), r)
        }
    }

    // ── Consultas: mapas ─────────────────────────────────────────────────────────────────────────

    private val calculador = java.util.concurrent.Executors.newSingleThreadExecutor()
    /** El de «Builds que van juntas» (v1.295): aparte, para no hacer esperar a Mapas (prueba muchas builds en todos los mapas). */
    private val calculadorDeBuilds = java.util.concurrent.Executors.newSingleThreadExecutor()
    /** Los cálculos listos (en un estado de Compose: al llegar, la pantalla se redibuja sola). */
    private val calculos = mutableStateMapOf<String, Any>()
    private val ordenCalculos = ArrayDeque<String>()
    private val ultimos = HashMap<String, Any>()
    private val enCurso = HashSet<String>()
    /** Lo que se calculó por mapa (para la config al ir: su estrategia de ataque). */
    private val sugerencias = HashMap<String, Recomendador.Sugerencia>()

    /**
     * Con los números de quién se calcula: «g» = la cuenta del lugar 0 y su grupo; si el líder va en el navegador, la cuenta elegida; la que
     * juega sola (v1.269) o lleva otro grupo (v1.292), ella (con su grupo); la que sigue a la líder de otro grupo, esa líder con su grupo
     * (antes, ella sola: los mapas no eran los de su grupo).
     */
    private fun quienCalcula(clave: String?): Personaje? {
        val l = personajes()
        l.firstOrNull { it.clave == clave && (it as? PersonajeAcompanante)?.a?.independiente == true }?.let { x ->
            val r = (x as PersonajeAcompanante).a.sigueA ?: return x
            return l.firstOrNull { (it as? PersonajeAcompanante)?.a?.ranura == r } ?: x
        }
        if (Caza.ranurasIndividuales == null) return l.firstOrNull { it.ranura == null }
        return l.firstOrNull { it.clave == clave && it.ranura != null } ?: l.firstOrNull { it.ranura != null }
    }

    private fun firmaCalculo(x: Personaje): String = buildString {
        append(x.clave); append('|'); append(System.identityHashCode(Registro.catalogo)); append('|'); append(x.nivel); append('|')
        append(x.mochila.count { it.equipado }); append('|'); append(Registro.calibracion); append('|'); append(roidle.nucleo.DropsDelServidor.version)
        if (x.ranura == null) {
            append(Registro.atributos); append(Registro.parametro("ATK")); append(Registro.parametro("ASPD")); append(Registro.parametro("HP máximo"))
            Acompanantes.cazando().forEach { append(it.nombre); append(it.nivel); append(it.mochila.count { m -> m.equipado }) }
        } else {
            val a = (x as PersonajeAcompanante).a
            append(a.atributos); append(a.parametro("ATK")); append(a.hpMax)
        }
    }

    /** Lo que necesita un cálculo de mapas, leído aquí (en el hilo principal). */
    private class Entrada(val nivel: Int, val acceso: Int, val yo: roidle.nucleo.Luchador?, val pocion: roidle.nucleo.Pocion?,
                          val hab: List<roidle.nucleo.HabilidadOfensiva>?, val sp: Int, val grupo: List<roidle.nucleo.CazaEnGrupo.Miembro>?,
                          val expRep: Boolean, val evitar: Set<Int>, val paraQuien: String, val quien: String,
                          val mochila: List<roidle.nucleo.EnMochila>, val zeny: Long?)

    private fun entradaDe(x: Personaje): Entrada? {
        val d = Registro.datos
        val nivel = x.nivel?.toInt() ?: Registro.catalogo?.nivel ?: return null
        if (x is PersonajeAcompanante) {
            val a = x.a
            val yo = try { a.luchador(d) } catch (e: Exception) { null }
            val poc = roidle.nucleo.Pociones.de(a.config?.let { EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty(), d)
            val hab = a.habilidades(d).filter { it.id in roidle.nucleo.LecturaCombate.ataques(a.config) }
            // Llevando un grupo (v1.292): con lo que rinde el grupo entero y el mapa que abre a todas, como lo elige el servicio (antes, como si
            // cazara sola). Sin la que sube aparte por el nivel; la del mapa cerrado sí cuenta (el mapa tiene que abrirle).
            val suyas = if (a.lideraGrupo) Acompanantes.conectados().filter { it !== a && it.sigueA == a.ranura &&
                (it.aparte == null || it.aparte == roidle.nucleo.ApoyoAtrasado.Aparte.MAPA_CERRADO) } else emptyList()
            val grupo = if (suyas.isEmpty()) null else Autopiloto.miembrosDe(a, suyas)
            val acceso = (suyas.mapNotNull { it.nivel?.toInt() } + nivel).min()
            val expRep = a.numeroDeGrupo?.let { Preferencias.reparto(act).grupo(it).expRepartida } ?: true
            return Entrada(nivel, acceso, yo, poc, hab, a.spMax(), grupo, expRep, a.config?.let { EditarConfig.evitadosDe(it).toSet() }.orEmpty(),
                if (grupo != null) "Para el grupo de ${grupo.size} · los mueve a todos" else "Para ${x.quien}", x.quien, x.mochila, x.parametro("Zeny"))
        }
        val yo = try { Registro.luchador() } catch (e: Exception) { null }
        val grupo = yo?.let { Autopiloto.miembrosDelGrupo(it) }?.takeIf { it.size > 1 }
        return Entrada(nivel, Autopiloto.nivelDeAcceso(nivel), yo, Registro.pocion(), Registro.habilidades(), Registro.spMax(), grupo,
            Preferencias.grupo(act).expRepartida, Registro.config?.let { EditarConfig.evitadosDe(it).toSet() }.orEmpty(),
            if (grupo != null) "Para el grupo de ${grupo.size} · los mueve a todos" else "Para ${x.quien}", x.quien, x.mochila, x.parametro("Zeny"))
    }

    private fun lanzar(k: String, base: String, en: java.util.concurrent.ExecutorService = calculador, trabajo: () -> Any) {
        if (!enCurso.add(k)) return
        try {
            en.execute {
                val r = try { trabajo() } catch (e: Exception) { null }
                manejador.post {
                    enCurso.remove(k)
                    if (r != null) {
                        calculos[k] = r; ultimos[base] = r; ordenCalculos.addLast(k)
                        while (ordenCalculos.size > 16) calculos.remove(ordenCalculos.removeFirst())
                    }
                }
            }
        } catch (e: java.util.concurrent.RejectedExecutionException) { enCurso.remove(k) }
    }

    private fun unidad(meta: MetaMapa) = when (meta) {
        MetaMapa.EXP -> "EXP por hora"
        MetaMapa.ZENY -> "Zeny por hora"
        MetaMapa.MEJORA -> "z por hora al NPC"
        MetaMapa.OBJETO -> "Cuántos caen"
    }

    override fun mapas(clave: String?, meta: MetaMapa): VistaMapas {
        if (pulso < 0) return VistaMapas("", unidad(meta), emptyList())
        val x = quienCalcula(clave) ?: return VistaMapas("", unidad(meta), emptyList(), vacio = "Conéctate para ver los mapas: el servidor manda el catálogo al entrar.")
        if (Registro.catalogo == null) return VistaMapas("", unidad(meta), emptyList(), vacio = "El catálogo de mapas llega al entrar al juego. Espera un momento.")
        val base = "m|$meta|${x.clave}"
        val k = base + "|" + firmaCalculo(x)
        val aqui = roidle.nucleo.Lugar.base(x.mapa)
        (calculos[k] as? VistaMapas)?.let { return conAqui(it, aqui, x) }
        val e = entradaDe(x) ?: return VistaMapas("", unidad(meta), emptyList(), vacio = "Todavía no sé su nivel. Espera a que entre al mapa.")
        val cat = Registro.catalogo ?: return VistaMapas("", unidad(meta), emptyList(), vacio = "El catálogo de mapas llega al entrar al juego. Espera un momento.")
        val d = Registro.datos
        val cal = Registro.calibracion
        // Fijar es de la principal (y su grupo) y, v1.269, del que juega por su cuenta: el autopiloto no mueve a las cuentas que cazan cada una
        // por su lado con el líder en el navegador.
        val fijable = sePuedeFijar(x)
        val m = when (meta) { MetaMapa.EXP -> Recomendador.Meta.EXP; MetaMapa.ZENY -> Recomendador.Meta.ZENY; MetaMapa.MEJORA -> Recomendador.Meta.MEJORA; MetaMapa.OBJETO -> Recomendador.Meta.EXP }
        lanzar(k, base) {
            val l = Recomendador.sugerir(m, e.nivel, cat, d, null, 10, e.yo, e.pocion, cal, e.hab, e.sp, e.grupo, e.expRep, e.evitar, e.acceso, e.mochila, e.zeny)
            val filas = l.map { s ->
                val v = valorDe(s, meta)
                val enCat = cat.mapa(s.mapa)
                FilaMapa(s.mapa, s.nombre, compacto(v) + if (meta == MetaMapa.EXP) "" else " z", v.coerceAtLeast(0.0), riesgoDe(s),
                    (s.grupo?.abatesHora ?: s.rendimiento?.abatesHora)?.takeIf { it > 0 }?.let { "${miles(it.toLong())} monstruos/h" }, false,
                    niveles = enCat?.let { c -> if (c.nivelMin == c.nivelMax) "Nv ${c.nivelMin}" else "Nv ${c.nivelMin}–${c.nivelMax}" },
                    monstruos = monstruosDe(s, d).take(4).joinToString(" · ") { it.first.nombre }.ifBlank { null },
                    detalle = detalleDe(s, meta, d, e.quien))
            }
            manejador.post { l.forEach { s -> sugerencias[s.mapa] = s } }
            VistaMapas(e.paraQuien, unidad(meta), filas, vacio = "No hay mapas abiertos con datos para su nivel.", grupo = e.grupo != null, sePuedeFijar = fijable)
        }
        val viejo = ultimos[base] as? VistaMapas
        return viejo?.let { conAqui(it, aqui, x).copy(calculando = true) }
            ?: VistaMapas(e.paraQuien, unidad(meta), emptyList(), calculando = true, grupo = e.grupo != null, sePuedeFijar = fijable)
    }

    /** Si en Mapas se le puede fijar el mapa a [x]: la cuenta del lugar 0 o, v1.269, la que juega sola o (v1.292) lleva otro grupo. */
    private fun sePuedeFijar(x: Personaje): Boolean = x.ranura == null || (x as? PersonajeAcompanante)?.a?.eligeSuMapa == true

    private fun conAqui(v: VistaMapas, aqui: String, x: Personaje): VistaMapas {
        // El que juega por su cuenta (v1.269), con su mapa fijado; la principal, con el del grupo. Se mira cada vez: pudo cambiar de manera.
        val a = (x as? PersonajeAcompanante)?.a?.takeIf { it.eligeSuMapa }
        val fijable = sePuedeFijar(x)
        val fijado = (if (a != null) a.mapaFijado else Autopiloto.mapaFijado)?.takeIf { fijable }
        return v.copy(sePuedeFijar = fijable, propio = a != null, filas = v.filas.map { it.copy(aqui = it.id == aqui, fijado = it.id == fijado) })
    }

    override fun ahoraMapa(clave: String?): AhoraMapa? {
        if (pulso < 0) return null
        val x = quienCalcula(clave) ?: return null
        return ahoraMapa(x, roidle.nucleo.Lugar.base(x.mapa))
    }

    /** Los monstruos que el bot ataca en el mapa de [s], de los que más hay a los que menos (con los del catálogo si no hay más). */
    private fun monstruosDe(s: Recomendador.Sugerencia, d: roidle.nucleo.DatosDelJuego): List<Pair<roidle.nucleo.MonstruoInfo, Int>> {
        val spawn = d.mapas[s.mapa]?.spawn.orEmpty()
        val peleas = s.rendimiento?.peleas.orEmpty().map { it.monstruo.id }.toSet()
        val l = spawn.filter { peleas.isEmpty() || it.first in peleas }.mapNotNull { (id, n) -> d.monstruo(id, s.mapa)?.let { it to n } }
            .sortedByDescending { it.second }
        return l.ifEmpty { Registro.catalogo?.mapa(s.mapa)?.monstruos.orEmpty().mapNotNull { mm -> d.monstruo(mm.id, s.mapa)?.let { it to 0 } } }
    }

    /** Lo que se ve al abrir un mapa (v1.257): por hora, cada uno del grupo, cada monstruo y el riesgo explicado. */
    private fun detalleDe(s: Recomendador.Sugerencia, meta: MetaMapa, d: roidle.nucleo.DatosDelJuego, quien: String): DetalleMapa {
        val r = s.rendimiento
        val g = s.grupo
        val porHora = when {
            g != null -> listOf(compacto(g.expHora.values.sum()) to "EXP de todos", miles(Math.round(g.abatesHora)) to "monstruos",
                zenyCorto(g.zenyHoraGrupo) to "zeny (botín)")
            r != null -> listOf(compacto(r.expHora) to "EXP base", compacto(r.expClaseHora) to "EXP de clase", zenyCorto(r.zenyHora) to "zeny neto")
            else -> emptyList()
        }
        val zeny = r?.takeIf { g == null && it.costoPocionesHora >= 1 }?.let {
            "Zeny: ${compacto(it.zenyBrutoHora)} de botín − ${compacto(it.costoPocionesHora)} de pociones (~${Math.round(it.pocionesHora)} por hora)."
        }
        val tope = g?.expHora?.values?.maxOrNull()?.takeIf { it > 0 }
        val cadaUno = if (g == null || tope == null) emptyList() else g.expHora.entries.sortedByDescending { it.value }
            .map { (n, v) -> ExpDeUno(n, compacto(v), (v / tope).toFloat().coerceIn(0.04f, 1f)) }
        val peleas = r?.peleas.orEmpty().associateBy { it.monstruo.id }
        val monstruos = monstruosDe(s, d).take(5).map { (mi, _) ->
            val p = peleas[mi.id]
            val texto = when {
                g != null -> g.abatesPorMonstruo[mi.id]?.takeIf { it >= 0.5 }?.let { "~${Math.round(it)} por hora" } ?: "—"
                p != null -> peleaCorta(p)
                else -> "—"
            }
            MonstruoDelMapa(mi.nombre, mi.nivel.takeIf { it > 0 }, texto)
        }
        val materiales = if (meta != MetaMapa.MEJORA) emptyList() else s.materiales.take(4).map { (id, n) ->
            (d.objeto(id)?.nombre ?: "Objeto $id") to (if (n >= 10) miles(Math.round(n)) else String.format(Locale.US, "%.1f", n).replace('.', ',')) + " por hora"
        }
        return DetalleMapa(porHora, zeny, cadaUno, monstruos, materiales, riesgoExplicado(s, quien))
    }

    /** «3 golpes (4 s) · te quita 45 HP». */
    private fun peleaCorta(p: roidle.nucleo.Pelea): String {
        val golpes = Math.round(p.golpes).coerceAtLeast(1)
        val seg = p.segundos.takeIf { it.isFinite() && it > 0 }?.let { if (it < 10) String.format(Locale.US, "%.1f", it).removeSuffix(".0").replace('.', ',') else Math.round(it).toString() }
        val quita = Math.round(p.danoRecibido + p.extraAgresivos)
        return (if (golpes == 1L) "1 golpe" else "$golpes golpes") + (seg?.let { " ($it s)" } ?: "") +
            " · " + (if (quita <= 0) "no te toca" else "te quita ${miles(quita)} HP") +
            (if (p.aciertoPct in 0.0..89.0) " · aciertas ${Math.round(p.aciertoPct)}\u00A0%" else "")
    }

    /** El riesgo en una frase, con quién lo corre (en grupo, el tanque) y los jugadores del mapa. */
    private fun riesgoExplicado(s: Recomendador.Sugerencia, quien: String): String {
        val r = s.rendimiento
        val g = s.grupo
        // Sujeto y complemento: «el tanque, Bruma, se recupera…», «puede dejar al tanque, Bruma, con poca vida».
        val sujeto = g?.tanque?.let { "el tanque, $it," } ?: quien
        val aQuien = g?.tanque?.let { "al tanque, $it," } ?: "a $quien"
        val pociones = (g?.pocionesHora ?: r?.pocionesHora)?.takeIf { it >= 0.5 }?.let { Math.round(it) }
        val calculado = r != null || g != null
        val frase = when (riesgoDe(s)) {
            Riesgo.SEGURO -> "Seguro: $sujeto se recupera entre peleas sin pociones."
            Riesgo.POCIONES -> "Con pociones: $sujeto bebe ~${pociones ?: 1} por hora y aguanta cada pelea."
            Riesgo.ARRIESGADO -> when {
                !calculado -> "Arriesgado: sus monstruos son de más nivel (${s.dificultad})."
                g?.arriesgadoPorPociones ?: r?.arriesgadoPorPociones ?: false ->
                    "Arriesgado por el gasto: $sujeto aguanta cada pelea, pero bebe ~${pociones ?: 400} pociones por hora."
                else -> "Arriesgado: alguna pelea puede dejar $aQuien con poca vida" + (pociones?.let { ", aun con ~$it pociones por hora." } ?: ".")
            }
            Riesgo.MORTAL -> if (!calculado) "Te puede matar: sus monstruos son de mucho más nivel."
            else "Te puede matar: hay peleas que $sujeto no aguanta."
        }
        val gente = s.jugadores.takeIf { it > 0 }?.let { if (it == 1) " 1 jugador en el mapa." else " $it jugadores en el mapa." } ?: ""
        return frase + gente
    }

    /** «+42 k», «−3,1 k», «0». */
    private fun zenyCorto(v: Double): String = if (v >= 1) "+" + compacto(v) else compacto(v)

    /**
     * Dónde cazan ahora (v1.257): el mapa, por qué (lo que manda en el mapa: una misión, el pase, lo fijaste, el autopiloto), lo que
     * rinde (lo medido si lo hay) y qué hará el autopiloto. Null si no está cazando.
     */
    private fun ahoraMapa(x: Personaje, aqui: String): AhoraMapa? {
        if (!x.cazando || aqui.isBlank()) return null
        val nombre = nombreMapa(aqui) ?: aqui
        val principal = x.ranura == null
        // Los que cazan en este mapa ahora (v1.266): quien está en otro (la Plaza de EXP, la tienda) no suma su EXP a la de aquí.
        // Sin los que juegan por su cuenta (v1.269): aunque estén en el mismo mapa, no cazan con ella.
        val suya = (x as? PersonajeAcompanante)?.a
        val lista = when {
            principal && Caza.ranurasIndividuales == null ->
                personajes().filter { it.cazando && roidle.nucleo.Lugar.base(it.mapa) == aqui && (it as? PersonajeAcompanante)?.a?.independiente != true }
            // Llevando otro grupo (v1.292): ella y las que la siguen, en este mapa (antes, solo ella: la EXP del grupo salía de una).
            suya?.lideraGrupo == true -> personajes().filter { it.cazando && roidle.nucleo.Lugar.base(it.mapa) == aqui &&
                (it === x || (it as? PersonajeAcompanante)?.a?.sigueA == suya.ranura) }
            else -> listOf(x)
        }
        // Con la parte de cada uno cuando cazan juntos (v1.266), también la del que solo apoya: el juego se la da igual.
        val exps = lista.mapNotNull { it.expHora() }
        val exp = exps.sumOf { it.first }.takeIf { it > 0 && it.isFinite() }
        val combate = combateDe(x)
        val abates = combate?.abatesHora?.takeIf { it > 0 }
        val s = sugerencias[aqui]
        val zeny = (s?.grupo?.zenyHoraGrupo?.takeIf { lista.size > 1 } ?: s?.rendimiento?.zenyHora ?: x.rendimiento()?.zenyHora)
            ?.takeIf { it.isFinite() && kotlin.math.abs(it) >= 1 }
        val cifras = listOfNotNull(exp?.let { compacto(it) to "EXP/h" }, zeny?.let { zenyCorto(it) to "zeny/h" }, abates?.let { miles(it) to "monstruos/h" })
        val medido = exps.isNotEmpty() && exps.all { it.second }
        val riesgo = riesgoUi(s?.grupo?.takeIf { lista.size > 1 }?.riesgo ?: x.rendimiento()?.riesgo)
        // La que juega sola (v1.269) o lleva otro grupo (v1.292): por qué está ahí (su misión, lo fijaste, lo suyo o lo eligió la app) y qué hará.
        (x as? PersonajeAcompanante)?.a?.takeIf { it.eligeSuMapa }?.let { a ->
            val porQue = when {
                a.mapaDeSuMision == aqui -> "POR UNA MISIÓN"
                a.mapaFijado == aqui -> "LO FIJASTE"
                // Lo suyo (v1.274) o lo de su grupo (v1.294), como el grupo del autopiloto.
                a.mapaDeSuObjetivo == aqui -> porLoSuyo(a).uppercase()
                else -> "LO ELIGE LA APP"
            }
            return AhoraMapa(aqui, nombre, "AHORA · $porQue", riesgo, cifras, medido, a.mapaPropioTexto.ifBlank { null }, a.mapaFijado == aqui, propio = true)
        }
        // La que sigue a la líder de otro grupo (v1.294): lo de su grupo, si lo caza aquí.
        suya?.let { loDelGrupoDe(it, aqui) }?.let { l -> return AhoraMapa(aqui, nombre, "AHORA · " + porLoSuyo(l).uppercase(), riesgo, cifras, medido) }
        if (!principal || Caza.ranurasIndividuales != null) return AhoraMapa(aqui, nombre, "AHORA", riesgo, cifras, medido)
        val fijado = Autopiloto.mapaFijado == aqui
        return AhoraMapa(aqui, nombre, "AHORA · " + porQueAqui(), riesgo, cifras, medido, siguienteMapa(aqui), fijado)
    }

    /** Lo que manda en el mapa ahora, en el orden en que manda (el mismo de «Ahora» en Grupo). */
    private fun porQueAqui(): String {
        if (ConOtroTelefono.sigue) return "LO ELIGE EL OTRO TELÉFONO"
        misionDelPiloto()?.let { return if (it == roidle.nucleo.PilotoDeMisiones.HISTORIA) "POR LA HISTORIA" else "POR UNA MISIÓN" }
        if (Registro.paseObjetivo != null) return when {
            FarmeoDeEquipo.salida != null -> "FARMEANDO EQUIPO"
            Registro.objetivoDeCarta -> "POR UNA CARTA"
            else -> "POR EL PASE"
        }
        if (Autopiloto.mapaFijado != null) return if (Registro.objetoBuscado != null) "BUSCANDO UN OBJETO" else "LO FIJASTE"
        if (Registro.grupoMiembro) return "LO ELIGE EL LÍDER"
        return when (Autopiloto.modo) {
            Autopiloto.Modo.AUTO -> "LO ELIGE EL AUTOPILOTO"
            Autopiloto.Modo.CONFIRMAR -> "EL AUTOPILOTO TE PREGUNTA"
            Autopiloto.Modo.APAGADO -> "AUTOPILOTO APAGADO"
        }
    }

    /**
     * Qué hará el autopiloto con el mapa, en una frase (null si no hay nada que decir). Lo que espera tu OK está arriba en Grupo (v1.265),
     * se vea desde Mapas o desde Ajustes.
     */
    private fun siguienteMapa(aqui: String): String? {
        if (ConOtroTelefono.sigue) return "El mapa lo elige ${ConOtroTelefono.quien}, en el otro teléfono" +
            (ConOtroTelefono.decision?.texto?.takeIf { it.isNotBlank() }?.let { ": ahora $it." } ?: ".")
        if (misionDelPiloto() != null) return "El piloto de misiones elige el mapa mientras lleva una."
        if (Registro.paseObjetivo != null) return when {
            FarmeoDeEquipo.salida != null -> "Se quedan mientras buscan las piezas de «Farmear el equipo»."
            Registro.objetivoDeCarta -> "Se quedan mientras buscan esa carta."
            else -> "Se quedan mientras cazan el monstruo del pase."
        }
        if (Autopiloto.mapaFijado == aqui) return "Se quedan aquí hasta que lo sueltes: el autopiloto no los mueve."
        if (Registro.grupoMiembro) return "El mapa lo decide el líder de tu grupo."
        if (Autopiloto.calculadoEn == 0L) return "El autopiloto todavía no calcula (unos 2 minutos al entrar)."
        val a = Autopiloto.acciones.filterIsInstance<Autopiloto.Accion.Mapa>().firstOrNull()
        if (a == null) {
            if (Autopiloto.decisionMapa?.mapa == aqui) return "El autopiloto se queda aquí: sumando EXP y zeny, ningún otro rinde un 15\u00A0% más."
            return Autopiloto.estadoMapa?.removePrefix("Mapa: ")?.replaceFirstChar { it.uppercase() }
        }
        val otro = nombreMapa(a.mapa) ?: a.mapa
        return when (Autopiloto.modo) {
            Autopiloto.Modo.APAGADO -> "Convendría $otro, pero el autopiloto está apagado."
            Autopiloto.Modo.CONFIRMAR -> when {
                Autopiloto.pospuesta(a.clave) -> "Conviene $otro; lo dejaste para más tarde."
                else -> "Conviene $otro: el autopiloto espera tu OK en Inicio."
            }
            Autopiloto.Modo.AUTO -> {
                val falta = Autopiloto.faltaParaCambiar(a)
                if (falta > 0) "El autopiloto se cambia solo a $otro en ~${falta / 60_000 + 1} min." else "El autopiloto se cambia a $otro en la próxima revisión."
            }
        }
    }

    private fun valorDe(s: Recomendador.Sugerencia, meta: MetaMapa): Double {
        if (meta == MetaMapa.MEJORA) return s.valorMateriales
        val g = s.grupo
        if (g != null) return if (meta == MetaMapa.EXP) g.expHora.values.sum() else g.zenyHoraGrupo
        val r = s.rendimiento ?: return s.puntaje
        return if (meta == MetaMapa.EXP) r.expHora else r.zenyHora
    }

    override fun objeto(id: Int, clave: String?): VistaObjeto {
        val d = Registro.datos
        val ob = d.objeto(id)
        val buscable = ObjetoBuscable(id, ob?.nombre ?: "Objeto $id", ob?.let { tipoDe(it) } ?: TipoObjeto.MATERIAL)
        val x = quienCalcula(clave) ?: return VistaObjeto(buscable, "Conéctate para saber dónde cae a su nivel.", emptyList(), null)
        val cat = Registro.catalogo ?: return VistaObjeto(buscable, "El catálogo de mapas llega al entrar al juego.", emptyList(), null)
        val base = "o|$id|${x.clave}"
        val k = base + "|" + firmaCalculo(x)
        (calculos[k] as? VistaObjeto)?.let { return it }
        val e = entradaDe(x) ?: return VistaObjeto(buscable, "Todavía no sé su nivel.", emptyList(), null)
        val cal = Registro.calibracion
        lanzar(k, base) {
            val l = Recomendador.sugerir(Recomendador.Meta.OBJETO, e.nivel, cat, d, id, 10, e.yo, e.pocion, cal, e.hab, e.sp, e.grupo, e.expRep, e.evitar, e.acceso, e.mochila, e.zeny)
            val filas = l.map { s ->
                val r = s.rendimiento
                val g = s.grupo
                val porHora = if (r == null) 0.0 else if (g != null && r.abatesHora > 0) r.objetoHora * g.abatesHora / r.abatesHora else r.objetoHora
                FilaObjetoMapa(s.mapa, s.nombre, porHora, riesgoDe(s), Recomendador.quienLoSuelta(cat, s.mapa, id).first.joinToString(" · ") { it.nombre }.ifBlank { "—" })
            }.sortedByDescending { it.porHora }
            manejador.post { l.forEach { s -> sugerencias["$id@${s.mapa}"] = s } }
            val abiertos = filas.map { it.mapa }.toSet()
            val cerrados = ob?.dondeCae.orEmpty().map { it.mapa }.distinct()
                .filter { m -> m !in abiertos && (cat.mapa(m)?.nivelQueAbre ?: 0) > e.acceso }.take(3)
                .joinToString(", ") { nombreMapa(it) ?: it }.ifBlank { null }
            VistaObjeto(buscable, e.paraQuien, filas, cerrados)
        }
        val viejo = ultimos[base] as? VistaObjeto
        return viejo?.copy(calculando = true) ?: VistaObjeto(buscable, e.paraQuien, emptyList(), null, calculando = true)
    }

    override fun buscarObjetos(texto: String): List<ObjetoBuscable> =
        Registro.datos.buscar(texto, 8).map { ObjetoBuscable(it.id, it.nombre, tipoDe(it)) }

    private fun tipoDe(o: roidle.nucleo.DatosDelJuego.Objeto): TipoObjeto = when {
        o.tipo == "Carta" -> TipoObjeto.CARTA
        o.id in refinoIds() -> TipoObjeto.REFINO
        o.equipo != null || o.tipo in setOf("Equipo", "Arma", "Armadura") -> TipoObjeto.EQUIPO
        else -> TipoObjeto.MATERIAL
    }

    /** Lo que les falta: el material del próximo refino de cada pieza y las piezas de la build que se cazan. */
    override fun faltantes(): List<Faltante> {
        val d = Registro.datos
        val tabla = d.refino
        val quienes = LinkedHashMap<Int, LinkedHashSet<String>>()
        val tipo = HashMap<Int, TipoObjeto>()
        for (x in personajes()) {
            if (tabla != null) for (o in x.mochila.filter { it.equipado }) {
                val eq = d.objeto(o.itemId)?.equipo ?: continue
                val p = tabla.siguiente(eq, o.refino) ?: continue
                val limite = Preferencias.hastaQueRefino(act, x.nombre, o)
                if (o.refino >= limite) continue
                val tengo = cantidad(x.mochila, p.material) + (roidle.nucleo.PlanDeRefino.deLaCuenta(p.material)?.let { cantidad(x.mochila, it) } ?: 0)
                if (tengo >= p.porIntento) continue
                quienes.getOrPut(p.material) { LinkedHashSet() } += x.quien; tipo[p.material] = TipoObjeto.REFINO
            }
            Autopiloto.planesEquipo[x.nombre]?.build?.lineas.orEmpty().filter { it.estado == roidle.nucleo.EquipoDeBuild.Estado.CAE }.forEach { ln ->
                if (d.objeto(ln.objeto)?.dondeCae?.isNotEmpty() == true) {
                    quienes.getOrPut(ln.objeto) { LinkedHashSet() } += x.quien; tipo[ln.objeto] = TipoObjeto.EQUIPO
                }
            }
        }
        return quienes.entries.take(8).map { (id, l) -> Faltante(id, d.objeto(id)?.nombre ?: "Objeto $id", "Para " + unir(l.toList()), tipo[id] ?: TipoObjeto.MATERIAL) }
    }

    // ── La Guía de builds (v1.385) ────────────────────────────────────────────────────────

    /** El lugar de una cuenta sin conectar («l3») o el del personaje [clave]; null si no hay ninguna ahí. */
    private fun lugarDe(clave: String): Int? = personaje(clave)?.lugar
        ?: clave.takeIf { it.startsWith("l") }?.drop(1)?.toIntOrNull()?.takeIf { it in Credenciales.lugaresGuardados(act) }

    /**
     * El personaje de ese lugar que ya entró: con su nombre y su clase. El de ahora solo si es el de esa cuenta ([q], como en [nombreDelLugar]): al cambiar
     * las cuentas de lugar, el del lugar 0 tarda unos segundos en ser el nuevo, y no se le lee ni se le elige la build a quien no es.
     */
    private fun yaEntro(lugar: Int, q: roidle.nucleo.QuienEs, enJuego: List<Personaje> = personajes()): Personaje? =
        enJuego.firstOrNull { it.lugar == lugar }?.takeIf { it.nombre.isNotBlank() && it.claseId != null && (q.porUsuario || it.nombre.trim().equals(q.nombre, ignoreCase = true)) }

    /**
     * Ajustes › Guía de builds (v1.385; Angel: «también pueda seleccionar la de cada personaje ahí»): la build de cada una de tus cuentas, conectada o no.
     * Sin conectar, la guardada de su personaje y su clase de la última vez que entró.
     */
    override fun quienesSiguenBuild(): List<QuienSigueBuild> {
        if (pulso < 0) return emptyList()
        val d = Registro.datos
        val enJuego = personajes()
        val lugares = ordenDeLugares()
        val deAqui = (lugares + enJuego.map { it.lugar }.filter { it !in lugares }).map { l ->
            val q = Credenciales.quienEs(act, Credenciales.cuenta(act, l))
            val x = yaEntro(l, q, enJuego)
            val job = x?.claseId ?: q.clase
            val clase = job?.let { roidle.nucleo.SeguirBuild.CLASES[it] }
            val nombre = x?.nombre?.trim() ?: q.nombre
            val suya = if (x != null) x.build else Preferencias.build(act, nombre)?.let { d.build(it) }?.takeIf { clase == null || clase in it.camino }?.paraClase(job)
            val puede = x != null || !q.porUsuario
            val nota = when {
                !puede -> "Conéctala una vez para poder elegirle build"
                suya != null -> if (x?.buildPorTi(act.almacenes) ?: Preferencias.buildElegidaPorTi(act, nombre)) "La elegiste tú" else "La eligió la app"
                x?.sinBuildPorTi(act.almacenes) ?: Preferencias.sinBuildPorTi(act, nombre) -> "Repartes tú los puntos"
                clase == "Novice" -> "Elígesela tú: de ella sale a qué clase va"
                clase != null && d.builds.none { clase in it.camino } -> "No hay una hecha para ti de su clase: elígele una oficial"
                clase == null -> "Elígele una de su clase"
                else -> "La app le elige una cuando entre"
            }
            QuienSigueBuild(x?.clave ?: "l$l", l, nombre.ifBlank { "Cuenta ${l + 1}" },
                if (x == null) q.detalle else listOfNotNull(x.claseNombre, x.nivel?.let { "Nv $it" }).joinToString(" · "), iconoDeClase(job), clase,
                job != null && job in roidle.nucleo.Trascendidas.CLASES, x?.nivel?.toInt() ?: q.nivel, suya?.id, suya?.nombre, suya?.oficial == true, nota, x != null, puede)
        }
        // Las del otro teléfono (v1.386), detrás de las de su grupo.
        val deAlla = estado.deAlla.mapNotNull { v ->
            val x = conLoQueConto(v) ?: return@mapNotNull null
            val nota = when { v.build == null -> "Repartes tú los puntos"; v.build.porTi -> "La elegiste tú"; else -> "La eligió la app" }
            QuienSigueBuild(v.clave, v.lugar, v.nombre, listOfNotNull(v.claseNombre.ifBlank { null }, v.nivelBase?.let { "Nv $it" }, "en el otro teléfono").joinToString(" · "), v.icono,
                x.claseId?.let { roidle.nucleo.SeguirBuild.CLASES[it] }, x.claseId in roidle.nucleo.Trascendidas.CLASES, v.nivelBase, v.build?.id, v.build?.nombre, v.build?.oficial == true,
                nota, conectado = true, puede = x.claseId != null)
        }
        if (deAlla.isEmpty()) return deAqui
        val (r, cuentas) = repartoAhora()
        val delGrupo = grupoEnDos()?.let { r.miembros(it, cuentas) }.orEmpty()
        val i = deAqui.indexOfLast { it.lugar in delGrupo } + 1
        return deAqui.take(i) + deAlla + deAqui.drop(i)
    }

    /** Las listas de la guía: salen de los datos del juego, que sin conectar todavía no están leídos (tardan): se leen aparte y llegan después. */
    override fun guia(): GuiaVista? {
        (calculos["guia"] ?: ultimos["guia"])?.let { return it as GuiaVista }
        lanzar("guia", "guia", calculadorDeBuilds) { GuiaParaPantalla.guia(Registro.datos) }
        return null
    }

    override fun fichaDeBuild(id: String, renacida: Boolean?): FichaDeBuild? = GuiaParaPantalla.ficha(Registro.datos, id, renacida,
        (personajes() + estado.deAlla.mapNotNull { conLoQueConto(it) }).filter { it.nombre.isNotBlank() }.map { x -> GuiaParaPantalla.Mochila(x.quien, x.claseId?.let { roidle.nucleo.SeguirBuild.CLASES[it] }, x.mochila) })

    override fun builds(clave: String): List<OpcionBuild> {
        if (LosDeAlla.es(clave)) return deAlla(clave)?.let { conLoQueConto(it) }?.let { x ->
            GuiaParaPantalla.opciones(Registro.datos, x.claseId, x.nivel?.toInt() ?: 1, x.a.atributos, x.skills.associate { it.id to it.nivel }, x.build, x.build == null)
        }.orEmpty()
        val l = lugarDe(clave) ?: return emptyList()
        val q = Credenciales.quienEs(act, Credenciales.cuenta(act, l))
        val d = Registro.datos
        val x = yaEntro(l, q) ?: return GuiaParaPantalla.opciones(d, q.clase, q.nivel ?: 1, null, emptyMap(), d.build(Preferencias.build(act, q.nombre)),
            Preferencias.sinBuildPorTi(act, q.nombre))
        val atr = (x as? PersonajeAcompanante)?.a?.atributos ?: Registro.atributos.takeIf { x.ranura == null }
        return GuiaParaPantalla.opciones(d, x.claseId, x.nivel?.toInt() ?: 1, atr, x.skills.associate { it.id to it.nivel }, x.build, x.sinBuildPorTi(act.almacenes))
    }

    /**
     * Lo que va en los campos de la pantalla de inicio (v1.292): con cuentas guardadas, nada (se conectan con «Conectar» y los campos son para
     * agregar otra); antes, los de «la principal».
     */
    override fun datosDeConexion(): DatosDeConexion = DatosDeConexion("", "", "", Credenciales.lugaresGuardados(act).isNotEmpty())

    // ── Órdenes ──────────────────────────────────────────────────────────────────────────────────

    /** Una orden a la sesión de [x] (la principal o su acompañante); false si no está conectado. */
    private fun conSesion(x: Personaje, accion: (roidle.nucleo.Sesion) -> Unit): Boolean {
        val r = x.ranura
        return if (r == null) Registro.paso == Paso.CAZANDO && Caza.orden(accion) else Caza.ordenAcompanante(r, accion)
    }

    override fun pausarTodo(pausar: Boolean): String? {
        val m = Caza.aMano(act.almacenes)
        val lista = personajes().filter { it.paso == Paso.CAZANDO && !estaAMano(it, m) }
        // Los del otro teléfono, también (v1.386): son del mismo grupo y se manejan desde aquí.
        val deAlla = estado.deAlla.filter { it.conectado && it.pausado != pausar }
        if (lista.isEmpty() && deAlla.isEmpty()) return "No hay nadie cazando."
        // Los que sí recibieron la orden: con uno solo se nombra a ese (antes, al primero de la lista aunque no la hubiera recibido).
        val hechos = lista.filter { pausar(it, pausar) }
        val noPude = deAlla.mapNotNull { v ->
            losDeAlla.pedirle(v, PedidoDeFicha.Pausar(pausar), "pausado", { it.copy(pausado = pausar) }) { r -> if (!r.salio) decirDespues("${v.nombre}: ${r.texto}") }
        }
        refrescarYa()
        val n = hechos.size + deAlla.size - noPude.size
        if (n == 0) return noPude.firstOrNull() ?: "No pude: espera a que entren al mapa."
        val hecho = if (!pausar) "¡De vuelta a cazar!" else if (n == 1) "Pausé a ${hechos.firstOrNull()?.quien ?: deAlla.first().nombre}. Sigue conectado." else "Pausé a los $n. Siguen conectados."
        return hecho + (noPude.firstOrNull()?.let { " Solo a los de este teléfono: ${it.replaceFirstChar { c -> c.lowercase() }}" } ?: "")
    }

    /** Apaga o enciende el bot de [x]; false si todavía no está en un mapa. */
    private fun pausar(x: Personaje, si: Boolean): Boolean =
        conSesion(x) { s -> s.pausadoPorTi = si; if (si) s.apagarBot() else s.encenderBot() }.also { if (it) Preferencias.guardarPausado(act, x.nombre, si) }

    override fun resolverAviso(clave: String, accion: AccionAviso): String? {
        if (LosDeAlla.es(clave)) return if (accion in AVISOS_DE_ALLA) alOtro(clave, PedidoDeFicha.Aviso(accion)) else null
        val x = personaje(clave) ?: return "No lo encuentro."
        return when (accion) {
            AccionAviso.COMPRAR_MUNICION -> if (Caza.comprarMunicionYa(x.ranura)) "Miro ya la munición de ${x.quien}: si puede comprarla, va a la tienda." else "No está conectado."
            AccionAviso.IR_A_LA_TIENDA -> {
                val ok = x.ranura?.let { Caza.tiendaAcompananteYa(it) } ?: (Registro.paso == Paso.CAZANDO && Caza.irDeCompras())
                if (ok) "${x.quien} va a la tienda y vuelve a cazar." else "No está conectado."
            }
            AccionAviso.ENCENDER_BOT -> {
                if (conSesion(x) { s -> s.pausadoPorTi = false; s.encenderBot() }) { Preferencias.guardarPausado(act, x.nombre, false); refrescarYa(); "Enciendo el bot de ${x.quien}." }
                else "No está conectado."
            }
            AccionAviso.VOLVER_AL_AUTOMATICO -> volverAlAutomatico(x.ranura)
            AccionAviso.ELEGIR_BUILD, AccionAviso.VER_REGISTRO -> null
        }
    }

    // El refino a mano: el pedido, y su resultado cuando la forja contesta (el historial de la forja de su sesión).
    private class PedidoRefino(val clave: String, val nombre: String, val indice: Int, val itemId: Int, val de: Int, val desde: Long,
                               val listo: (ResultadoRefino) -> Unit) {
        var salio = false
        var vioEnCurso = false
        var sinForjaDesde = 0L
    }
    private val refinos = HashMap<String, PedidoRefino>()

    override fun intentarRefino(clave: String, fila: FilaEquipo, listo: (ResultadoRefino) -> Unit): String? {
        if (LosDeAlla.es(clave)) return losDeAlla.pedirle(deAlla(clave) ?: return YA_NO_ESTA,
            PedidoDeFicha.Refinar(fila.indice ?: return "No veo esa pieza.", fila.itemId ?: return "No veo esa pieza.", fila.refino)) { r ->
            // Primero contesta que va, y cuando vuelve de la forja, cómo salió.
            if (!r.sigue) listo(ResultadoRefino(r.salio && r.datos?.optBoolean("logrado") == true, r.datos?.optInt("refino", fila.refino) ?: fila.refino, r.texto))
        }
        val x = personaje(clave) ?: return "No lo encuentro."
        val indice = fila.indice ?: return "No veo esa pieza."
        val itemId = fila.itemId ?: return "No veo esa pieza."
        val k = "${x.clave}|$indice"
        if (refinos.containsKey(k)) return "Ya está en la forja."
        if (x.paso != Paso.CAZANDO) return "Primero conéctate y espera a entrar al mapa."
        // Lo que se sabe sin preguntarle a la sesión: el material y el zeny.
        val d = Registro.datos
        val z = x.parametro("Zeny") ?: return "Todavía no sé cuánto zeny tiene."
        val paso = roidle.nucleo.PlanDeRefino.aMano(indice, x.mochila, d, z, roidle.nucleo.DirectorDeEquipo.reservaReal(z, Autopiloto.reserva))
            ?: return "Esa pieza ya no se refina más."
        val material = d.objeto(paso.paso.material)?.nombre ?: "el material"
        when (paso.estado) {
            roidle.nucleo.PlanDeRefino.Estado.FALTA_MATERIAL -> return "Le falta $material."
            roidle.nucleo.PlanDeRefino.Estado.PURIFICAR -> return "Tiene $material bruto: primero hay que purificarlo."
            roidle.nucleo.PlanDeRefino.Estado.FALTA_ZENY -> return "No le alcanza el zeny sin tocar su reserva."
            roidle.nucleo.PlanDeRefino.Estado.LISTO -> Unit
        }
        val pedido = PedidoRefino(x.clave, x.nombre, indice, itemId, fila.refino, System.currentTimeMillis(), listo)
        refinos[k] = pedido
        val ok = Caza.refinarAMano(x.ranura, indice) { porQueNo ->
            manejador.post {
                if (porQueNo == null) { pedido.salio = true; return@post }
                if (refinos.remove(k) != null) listo(ResultadoRefino(false, fila.refino, "No pude: $porQueNo."))
            }
        }
        if (!ok) { refinos.remove(k); return "No está conectado." }
        programarRevision()
        return null
    }

    private var revisionProgramada = false
    private fun programarRevision() {
        if (revisionProgramada || refinos.isEmpty()) return
        revisionProgramada = true
        manejador.postDelayed({ revisionProgramada = false; revisarRefinos(); programarRevision() }, 1000)
    }

    /** ¿Ya contestó la forja? Mira el historial de la forja de cada pedido (lo anota la sesión al recibir el resultado). */
    private fun revisarRefinos() {
        if (refinos.isEmpty()) return
        val ahora = System.currentTimeMillis()
        val nombre: (Int) -> String = { Registro.datos.objeto(it)?.nombre ?: "la pieza" }
        for ((k, p) in refinos.entries.toList()) {
            val s = Caza.sesionDe(p.nombre)
            val intento = s?.historialForja?.todos()?.lastOrNull { it.en >= p.desde && it.itemId == p.itemId }
            if (intento != null) {
                refinos.remove(k)
                val texto = when {
                    intento.logrado -> "¡Salió! ${nombre(p.itemId)} ahora es +${intento.a}."
                    intento.a < intento.de -> "Falló y bajó a +${intento.a}."
                    else -> "Falló. Sigue en +${intento.a}."
                }
                p.listo(ResultadoRefino(intento.logrado, intento.a, texto))
                refrescarYa()
                continue
            }
            val enCurso = s?.refinoEnCurso != null
            if (enCurso) { p.vioEnCurso = true; p.sinForjaDesde = 0L }
            else if (p.salio && p.vioEnCurso) {
                // La visita terminó sin resultado (no llegó al refinador, se canceló): se avisa a los 5 s.
                if (p.sinForjaDesde == 0L) p.sinForjaDesde = ahora
                else if (ahora - p.sinForjaDesde > 5_000) { refinos.remove(k); p.listo(ResultadoRefino(false, p.de, "La visita a la forja terminó sin refinar. Mira el Registro.")) }
            }
            if (ahora - p.desde > 10 * 60_000L && refinos.remove(k) != null) p.listo(ResultadoRefino(false, p.de, "No sé cómo terminó. Mira el Registro."))
        }
    }

    override fun cambiarLimite(clave: String, fila: FilaEquipo, limite: Int) {
        if (LosDeAlla.es(clave)) {
            alOtro(clave, PedidoDeFicha.Limite(fila.indice ?: return, fila.itemId ?: return, limite), "limite ${fila.indice}") { v ->
                v.copy(equipo = v.equipo.map { if (it.indice == fila.indice) it.copy(forja = it.forja?.copy(limite = limite)) else it })
            }?.let { decirDespues(it) }
            return
        }
        val x = personaje(clave) ?: return
        val itemId = fila.itemId ?: return
        val tope = fila.forja?.tope ?: Registro.datos.refino?.tope ?: 10
        // Lo de siempre (hasta el tope, o hasta lo que aguantan sus cartas: v1.337) no se guarda; lo demás, sí: también el tope si una carta
        // la dejaba antes.
        val deSiempre = x.mochila.firstOrNull { it.indice == fila.indice && it.itemId == itemId }?.let { roidle.nucleo.CartasQuePierden.limite(it) }?.coerceAtMost(tope) ?: tope
        Preferencias.guardarLimiteRefino(act, x.nombre, itemId, limite.coerceIn(0, tope).takeIf { it != deSiempre })
        refrescarYa()
    }

    override fun comprarYPoner(clave: String, fila: FilaEquipo): String? {
        if (LosDeAlla.es(clave)) return alOtro(clave, PedidoDeFicha.Poner(LosDeAlla.suya(fila.clave), fila.mejor?.itemId ?: return YA_NO_VALE))
        val x = personaje(clave) ?: return "No lo encuentro."
        val c = compras[fila.clave] ?: return YA_NO_VALE
        val nombre = Registro.datos.objeto(c.objeto)?.nombre ?: "la pieza"
        if (x.paso != Paso.CAZANDO) return "Primero conéctate y espera a entrar al mapa."
        if (!Caza.comprarPiezaYa(x.ranura, c.objeto, c.ponerEn, c.tienda, c.precio)) return "No está conectado."
        return "${x.quien} va a comprar $nombre y se la pone. Lo ves en el Registro."
    }

    override fun comprar(clave: String, fila: FilaEquipo): String? {
        if (LosDeAlla.es(clave)) return alOtro(clave, PedidoDeFicha.Municion)
        return comprarMunicion(personaje(clave) ?: return "No lo encuentro.")
    }

    private fun comprarMunicion(x: Personaje): String =
        if (Caza.comprarMunicionYa(x.ranura)) "${x.quien} revisa su munición y va a comprar si le falta." else "No está conectado."

    override fun irACazar(clave: String?, mapa: FilaMapa): String? {
        val x = quienCalcula(clave) ?: return "Primero conéctate."
        val s = sugerencias[mapa.id]
        if (x.ranura == null) {
            if (Registro.paso != Paso.CAZANDO) return "Primero conéctate y espera a entrar al mapa."
            val base = Registro.config
            val quitar = base?.let { EditarConfig.evitadosDe(it).isNotEmpty() } == true
            val cfg = Registro.configPara(base, if (quitar) emptyList() else null, s?.rendimiento?.estrategia)
            Registro.objetoBuscado = null
            Autopiloto.mapaFijado = null
            if (!Caza.orden { Autopiloto.marcarViajeManual(); it.viajarYCazar(mapa.id, cfg) }) return "No está conectada."
            return if (conElGrupoAhora()) "El grupo viaja a ${mapa.nombre}." else "${x.quien} viaja a ${mapa.nombre}."
        }
        val a = (x as PersonajeAcompanante).a
        noLoMueves(a)?.let { return it }
        val cfg = a.config?.let { b -> if (EditarConfig.evitadosDe(b).isNotEmpty()) EditarConfig.evitar(b, emptyList()) else b }
        // La que juega sola (v1.269) o lleva otro grupo (v1.292): su elección de mapa no la saca de ahí antes de media hora (como un viaje a mano
        // de la cuenta del lugar 0); su grupo va con ella.
        if (a.eligeSuMapa) Caza.viajeManualAcompanante(a.ranura, mapa.id)
        if (!Caza.ordenAcompanante(a.ranura) { it.viajarYCazar(mapa.id, cfg) }) return "No está conectado."
        val quien = if (a.lideraGrupo && Acompanantes.conectados().any { it.sigueA == a.ranura }) "${x.quien} lleva su grupo a" else "${x.quien} viaja a"
        return "$quien ${mapa.nombre}." + (if (a.eligeSuMapa) " La app no le cambia el mapa antes de media hora." else "")
    }

    override fun fijarMapa(clave: String?, mapa: FilaMapa): String? {
        val x = quienCalcula(clave) ?: return "Primero conéctate."
        // La que juega sola (v1.269) o lleva otro grupo (v1.292): va y se queda ahí hasta que lo sueltes (su elección de mapa no la mueve).
        (x as? PersonajeAcompanante)?.a?.takeIf { it.eligeSuMapa }?.let { a ->
            if (!Caza.fijarMapaAcompanante(a.ranura, mapa.id)) return "No está conectado."
            // Sigue fijado al volver a abrir la app (v1.274).
            Credenciales.guardarMapaFijado(act, a.ranura, mapa.id)
            pulso++
            Registro.avisarPantalla()
            return if (roidle.nucleo.Lugar.base(x.mapa) == mapa.id) "Fijado: ${x.quien} se queda en ${mapa.nombre} hasta que lo sueltes."
                else "${x.quien} va a ${mapa.nombre} y se queda ahí hasta que lo sueltes."
        }
        if (x.ranura != null) return "${x.quien} va con su grupo: el mapa lo elige quien lo lleva."
        if (Registro.paso != Paso.CAZANDO) return "Primero conéctate y espera a entrar al mapa."
        val s = sugerencias[mapa.id]
        val aqui = roidle.nucleo.Lugar.base(Registro.mapaActual) == mapa.id
        // Los monstruos ignorados eran del mapa de antes (o de buscar un objeto): aquí cuentan todos.
        val base = Registro.config
        val quitar = base?.let { EditarConfig.evitadosDe(it).isNotEmpty() } == true && (!aqui || Registro.objetoBuscado != null)
        Registro.objetoBuscado = null
        Autopiloto.mapaFijado = mapa.id
        pulso++
        if (aqui) {
            if (quitar) Caza.orden { s2 -> Registro.configPara(Registro.config, emptyList(), null)?.let { s2.guardarConfig(it) } }
            Registro.avisarPantalla()
            return "Fijado: se quedan en ${mapa.nombre} hasta que lo sueltes."
        }
        val cfg = Registro.configPara(base, if (quitar) emptyList() else null, s?.rendimiento?.estrategia)
        if (!Caza.orden { Autopiloto.marcarViajeManual(); it.viajarYCazar(mapa.id, cfg) }) { Autopiloto.mapaFijado = null; return "No está conectada." }
        return (if (conElGrupoAhora()) "El grupo viaja a ${mapa.nombre}" else "${x.quien} viaja a ${mapa.nombre}") +
            " y se queda ahí hasta que lo sueltes."
    }

    /** Si algún acompañante caza con el grupo de la principal (no por su cuenta, v1.269): «El grupo viaja…». */
    private fun conElGrupoAhora(): Boolean = Acompanantes.cazando().any { !it.independiente }

    override fun soltarMapa(clave: String?): String? {
        // La que juega sola (v1.269) o lleva otro grupo (v1.292): su mapa fijado; si no, el de la cuenta del lugar 0 y su grupo.
        val a = (quienCalcula(clave) as? PersonajeAcompanante)?.a?.takeIf { it.eligeSuMapa } ?: return soltarMapa()
        val f = a.mapaFijado ?: Caza.mapaFijadoDe(a.ranura) ?: return null
        Credenciales.guardarMapaFijado(act, a.ranura, null)
        if (!Caza.fijarMapaAcompanante(a.ranura, null)) return "No está conectado."
        pulso++
        Registro.avisarPantalla()
        return "Soltado ${nombreMapa(f) ?: f}: la app vuelve a elegir el mapa de ${a.quien()}."
    }

    override fun soltarMapa(): String? {
        val f = Autopiloto.mapaFijado ?: return null
        val conObjeto = Registro.objetoBuscado != null
        Autopiloto.mapaFijado = null
        Registro.objetoBuscado = null
        // Los monstruos que se ignoraban para buscar el objeto vuelven a contar.
        if (conObjeto) Caza.orden { s -> Registro.configPara(Registro.config, emptyList(), null)?.let { s.guardarConfig(it) } }
        pulso++
        Registro.avisarPantalla()
        val nombre = nombreMapa(f) ?: f
        return when (Autopiloto.modo) {
            Autopiloto.Modo.AUTO -> "Soltado $nombre: el autopiloto vuelve a elegir el mapa."
            Autopiloto.Modo.CONFIRMAR -> "Soltado $nombre: el autopiloto te propone el mapa con «Hazlo»."
            Autopiloto.Modo.APAGADO -> "Soltado $nombre (el autopiloto está apagado: no cambia de mapa)."
        }
    }

    override fun cazarObjeto(clave: String?, objeto: ObjetoBuscable, mapa: FilaObjetoMapa): String? {
        val x = quienCalcula(clave) ?: return "Primero conéctate."
        val cat = Registro.catalogo ?: return "Primero conéctate."
        val ignorar = Recomendador.quienLoSuelta(cat, mapa.mapa, objeto.id).second.map { it.id }
        val s = sugerencias["${objeto.id}@${mapa.mapa}"]
        if (x.ranura == null) {
            if (Registro.paso != Paso.CAZANDO) return "Primero conéctate y espera a entrar al mapa."
            // Sin los agresivos que hacen daño y el grupo vence (v1.271): el bot también los mata, para que no se junten.
            val cfg = Registro.configPara(Registro.config, Autopiloto.protegerIgnorados(mapa.mapa, ignorar), s?.rendimiento?.estrategia)
            Registro.objetoBuscado = objeto.id
            // El grupo se queda ahí hasta que elijas otro mapa (el autopiloto no lo mueve).
            Autopiloto.mapaFijado = mapa.mapa
            if (!Caza.orden { Autopiloto.marcarViajeManual(); it.viajarYCazar(mapa.mapa, cfg) }) return "No está conectada."
            return "Cazando ${objeto.nombre} en ${mapa.nombre}. Se quedan ahí hasta que lo cambies."
        }
        val a = (x as PersonajeAcompanante).a
        noLoMueves(a)?.let { return it }
        val cfg = a.config?.let { EditarConfig.evitar(it, Autopiloto.protegerIgnoradosDe(a, mapa.mapa, ignorar)) }
        // Como «Ir a cazar aquí» (v1.278): su elección de mapa no lo saca de ahí antes de media hora (antes lo movía enseguida).
        if (a.eligeSuMapa) Caza.viajeManualAcompanante(a.ranura, mapa.mapa)
        if (!Caza.ordenAcompanante(a.ranura) { it.viajarYCazar(mapa.mapa, cfg) }) return "No está conectado."
        return "${x.quien} caza ${objeto.nombre} en ${mapa.nombre}." + (if (a.eligeSuMapa) " La app no le cambia el mapa antes de media hora." else "")
    }

    /**
     * Por qué no se puede mandar a [a] a otro mapa desde aquí (v1.278; null = se puede): si sigue al líder de su grupo, el grupo lo vuelve a
     * llevar con él (antes decía «viaja a…» y al rato volvía).
     */
    private fun noLoMueves(a: Acompanante): String? = Caza.liderQueLoMueve(a.ranura)?.let { lider ->
        "${a.quien()} va con el grupo de $lider: la sigue a su mapa. Para mandarla sola a otro mapa, ponla «Sola» en Ajustes › Cuentas y grupos."
    }

    override fun entregarMision(clave: String, mision: MisionVista): String? {
        if (LosDeAlla.es(clave)) return alOtro(clave, PedidoDeFicha.Entregar(mision.id))
        val x = personaje(clave) ?: return "No lo encuentro."
        val m = x.misiones?.misiones?.firstOrNull { it.id == mision.id } ?: return "Esa misión ya no está."
        if (!m.lista) return "Todavía no está lista."
        if (m.armas.size > 1) return eligeElArma(x.ranura != null)
        if (!conSesion(x) { it.mision("finalizar", m.id) }) return "Primero conéctate y espera a entrar al mapa."
        return "${x.quien} entrega «${m.nombre}»."
    }

    /**
     * «Builds que van juntas» del grupo [grupo] (v1.295; Angel: «busco combos que se complementen… en general en todo»): con la clase de cada
     * cuenta conectada del grupo, la build de cada una que mejor deja al grupo en todos los mapas de su nivel, desde el nivel del que va más
     * atrás hasta el 99 ([roidle.nucleo.BuildsQueVanJuntas.sugerir]). Se calcula aparte y llega después; cambia si cambian sus clases, sus
     * builds o el nivel del que va más atrás. v1.296: las que elegiste tú quedan fijas y las demás se eligen para ir con ellas.
     */
    override fun buildsQueVanJuntas(grupo: Int): VistaBuildsJuntas? {
        if (pulso < 0) return null
        val (r, cuentas) = repartoAhora()
        val lugares = r.miembros(grupo, cuentas)
        // En dos teléfonos (v1.386), con las del otro.
        val deAlla = estado.deAlla.filter { it.grupo == grupo }
        if (lugares.size + deAlla.size < 2) return null
        val enLaApp = personajes().associateBy { it.lugar }
        val fichas = deAlla.mapNotNull { v -> conLoQueConto(v)?.let { it to v } }.toMap()
        val conClase = (lugares.mapNotNull { enLaApp[it] } + fichas.keys).filter { it.claseId != null && it.nombre.isNotBlank() }
        val faltan = lugares.filter { l -> conClase.none { it.lugar == l } }.map { nombreDelLugar(it) }
        fun claveDe(x: Personaje) = fichas[x]?.clave ?: x.clave
        // v1.377: ya no dice que le falta saber su clase (se ve ahí arriba, la de la última vez que entró), sino que estén conectadas.
        if (conClase.size < 2) return VistaBuildsJuntas(vacio = "Conecta 2 cuentas del grupo o más para ver qué builds les van juntas.")
        val d = Registro.datos
        val fijas = conClase.map { x -> x.build != null && (fichas[x]?.let { it.build?.porTi == true } ?: x.buildPorTi(act.almacenes)) }
        val miembros = conClase.mapIndexed { i, x ->
            roidle.nucleo.BuildsQueVanJuntas.Miembro(x.quien, buildsMedidasDe(d, x.claseId), x.build, fijas[i])
        }
        val desde = conClase.mapNotNull { it.nivel?.toInt() }.minOrNull() ?: 10
        val base = "juntas|$grupo"
        val k = "$base|$desde|" + conClase.indices.joinToString(";") { i -> conClase[i].let { "${claveDe(it)}:${it.claseId}:${it.build?.id}:${fijas[i]}" } } +
            "|" + System.identityHashCode(d)
        (calculos[k] as? VistaBuildsJuntas)?.let { return it.copy(faltan = faltan) }
        val quienes = conClase.map { Triple(claveDe(it), it.quien, it.claseNombre.orEmpty()) }
        val clases = conClase.map { it.claseId }
        lanzar(k, base, calculadorDeBuilds) {
            val s = roidle.nucleo.BuildsQueVanJuntas.sugerir(miembros, d, desde)
                ?: return@lanzar VistaBuildsJuntas(vacio = "Todavía no conozco builds de sus clases.")
            val filas = quienes.indices.mapNotNull { i ->
                val b = s.builds[i] ?: return@mapNotNull null
                val (clave, nombre, clase) = quienes[i]
                val ahora = miembros[i].actual
                FilaBuildJunta(clave, nombre, clase, b.paraClase(clases[i]).nombre, b.id, ahora?.paraClase(clases[i])?.nombre, ahora?.id != b.id, fijas[i])
            }
            val libre = s.sinFijar
            val tier = roidle.nucleo.BuildsQueVanJuntas.tier(s.general, (libre ?: s).general)
            VistaBuildsJuntas(filas, resumenDeJuntas(s), filas.count { it.cambia }, tier = tier,
                sinFijar = libre?.let { textoSinFijar(s, it, quienes.map { q -> q.second }, clases) })
        }
        val viejo = (ultimos[base] as? VistaBuildsJuntas)?.takeIf { v -> v.filas.map { it.clave } == conClase.map { claveDe(it) } }
        return viejo?.copy(calculando = true, faltan = faltan) ?: VistaBuildsJuntas(calculando = true, faltan = faltan)
    }

    /** «Con estas suben un 40 % más rápido que con las de ahora y aguantan el 62 % de los mapas de su nivel (ahora, el 35 %).» */
    private fun resumenDeJuntas(s: roidle.nucleo.BuildsQueVanJuntas.Sugerencia): String {
        val g = s.general
        val aguanta = "${(g.aguanta * 100).roundToInt()} %"
        val sinMapa = if (g.sinMapa > 0) " En ${g.sinMapa} ${if (g.sinMapa == 1) "tramo" else "tramos"} de niveles no aguantan ningún mapa: les falta quien aguante o cure." else ""
        val a = s.ahora
        return when {
            a == null -> "Con estas aguantan el $aguanta de los mapas de su nivel.$sinMapa"
            a.sinMapa == g.sinMapa && a.horas <= g.horas * 1.005 -> "Ya siguen las que mejor van juntas: aguantan el $aguanta de los mapas de su nivel.$sinMapa"
            a.sinMapa > g.sinMapa -> "Con estas aguantan el $aguanta de los mapas de su nivel (ahora, el ${(a.aguanta * 100).roundToInt()} %) y les quedan " +
                "menos tramos de niveles sin ningún mapa que aguanten.$sinMapa"
            else -> "Con estas suben un ${((a.horas / g.horas - 1) * 100).roundToInt()} % más rápido que con las de ahora y aguantan el $aguanta de los " +
                "mapas de su nivel (ahora, el ${(a.aguanta * 100).roundToInt()} %).$sinMapa"
        }
    }

    /**
     * Lo que daría cambiar también las que elegiste tú (v1.296), si es un 5 % más rápido o aguantan más tramos: «Cambiando también la de Arkan
     * (a Monje · Combo), suben un 20 % más rápido.». Null si no vale la pena.
     */
    private fun textoSinFijar(s: roidle.nucleo.BuildsQueVanJuntas.Sugerencia, libre: roidle.nucleo.BuildsQueVanJuntas.Sugerencia,
                              nombres: List<String>, clases: List<Int?>): String? {
        val mejora = libre.general.sinMapa < s.general.sinMapa
        val pct = if (libre.general.horas > 0) ((s.general.horas / libre.general.horas - 1) * 100).roundToInt() else 0
        if (!mejora && pct < 5) return null
        val cambios = nombres.indices.filter { libre.builds[it] != null && libre.builds[it]?.id != s.builds[it]?.id }
            .map { "${nombres[it]} (a ${libre.builds[it]!!.paraClase(clases[it]).nombre})" }
        if (cambios.isEmpty()) return null
        val quienes = if (cambios.size == 1) "la de ${cambios[0]}" else "las de " + cambios.dropLast(1).joinToString(", ") + " y " + cambios.last()
        return "Cambiando también $quienes, " + (if (mejora) "aguantan algún tramo de niveles más." else "suben un $pct % más rápido.")
    }

    /**
     * «Elegir build» con su grupo (v1.296; Angel: «si selecciono la build de uno, en el otro personaje me aparezcan las mejores para hacer su
     * combinación»): cada build de [clave] con las que siguen las demás de su grupo, de la que mejor va a la que peor, con su tier
     * ([roidle.nucleo.BuildsQueVanJuntas.conLasDemas]). Las que no siguen build no cuentan.
     */
    override fun buildsConSuGrupo(clave: String): VistaConSuGrupo? {
        if (pulso < 0) return null
        val ficha = deAlla(clave)
        val x = (if (ficha != null) conLoQueConto(ficha) else personaje(clave))?.takeIf { it.claseId != null && it.nombre.isNotBlank() } ?: return null
        val (r, cuentas) = repartoAhora()
        val n = (ficha?.grupo ?: r.lugar(x.lugar)).takeIf { it in 1..roidle.nucleo.TusGrupos.GRUPOS } ?: return null
        val otros = r.miembros(n, cuentas).filter { ficha != null || it != x.lugar }
        // En dos teléfonos (v1.386), con las del otro.
        val otrosDeAlla = estado.deAlla.filter { it.grupo == n && it.clave != clave }.map { it.nombre to conLoQueConto(it) }
        if (otros.isEmpty() && otrosDeAlla.isEmpty()) return null
        val enLaApp = personajes().associateBy { it.lugar }
        fun cuenta(y: Personaje?) = y?.takeIf { it.build != null && it.nombre.isNotBlank() }
        val conBuild = otros.mapNotNull { cuenta(enLaApp[it]) } + otrosDeAlla.mapNotNull { cuenta(it.second) }
        val sinContar = otros.filter { l -> conBuild.none { it.lugar == l } }.map { nombreDelLugar(it) } + otrosDeAlla.filter { cuenta(it.second) == null }.map { it.first }
        if (conBuild.isEmpty()) return VistaConSuGrupo(sinContar = sinContar)
        val d = Registro.datos
        val nombres = conBuild.map { "${it.quien} (${it.build!!.paraClase(it.claseId).nombre})" }
        val con = if (nombres.size == 1) nombres[0] else nombres.dropLast(1).joinToString(", ") + " y " + nombres.last()
        val grupo = listOf(roidle.nucleo.BuildsQueVanJuntas.Miembro(x.quien, buildsMedidasDe(d, x.claseId), x.build)) +
            conBuild.map { roidle.nucleo.BuildsQueVanJuntas.Miembro(it.quien, emptyList(), it.build) }
        val desde = (listOf(x) + conBuild).mapNotNull { it.nivel?.toInt() }.minOrNull() ?: 10
        val base = "conSuGrupo|$clave"
        val k = "$base|$desde|${x.claseId}|" + conBuild.joinToString(";") { "${it.clave}:${it.build?.id}" } + "|" + System.identityHashCode(d)
        (calculos[k] as? VistaConSuGrupo)?.let { return it.copy(sinContar = sinContar) }
        lanzar(k, base, calculadorDeBuilds) {
            val l = roidle.nucleo.BuildsQueVanJuntas.conLasDemas(grupo, 0, d, desde) ?: return@lanzar VistaConSuGrupo(con)
            val mejor = l.first().general
            VistaConSuGrupo(con, l.mapIndexed { i, o ->
                o.build.id to OpcionConSuGrupo(i, roidle.nucleo.BuildsQueVanJuntas.tier(o.general, mejor), textoConSuGrupo(i, o.general, mejor))
            }.toMap())
        }
        val viejo = ultimos[base] as? VistaConSuGrupo
        return viejo?.copy(con = con, sinContar = sinContar, calculando = true) ?: VistaConSuGrupo(con, sinContar = sinContar, calculando = true)
    }

    /** «La que mejor va con su grupo», «Casi igual que la mejor», «Suben un 25 % más lento» o «Aguantan menos: …». */
    private fun textoConSuGrupo(orden: Int, g: roidle.nucleo.BuildsQueVanJuntas.General, mejor: roidle.nucleo.BuildsQueVanJuntas.General): String {
        if (orden == 0) return "La que mejor va con su grupo"
        if (g.sinMapa > mejor.sinMapa) return "Aguantan menos: en algún tramo de niveles no les queda ningún mapa"
        val pct = if (mejor.horas > 0) ((g.horas / mejor.horas - 1) * 100).roundToInt() else 0
        return if (pct < 2) "Casi igual que la mejor" else "Suben un $pct % más lento"
    }

    /** «Usar estas builds» (v1.295): cada cuenta del grupo que tiene que cambiar sigue la que le sugiere «Builds que van juntas». */
    override fun usarBuildsQueVanJuntas(grupo: Int): String? {
        val v = buildsQueVanJuntas(grupo) ?: return "El grupo necesita 2 cuentas o más."
        if (v.calculando) return "Espera a que termine de calcular."
        val cambian = v.filas.filter { it.cambia && !it.fija }
        if (cambian.isEmpty()) return "Ya siguen las builds que mejor van juntas."
        val avisos = cambian.map { f -> elegirBuild(f.clave, f.sugeridaId) }
        return avisos.filterNotNull().joinToString(" ")
    }

    override fun elegirBuild(clave: String, id: String?): String? {
        if (LosDeAlla.es(clave)) return alOtro(clave, PedidoDeFicha.Build(id))
        val b = Registro.datos.build(id)
        val x = personaje(clave) ?: return elegirBuildSinConectar(lugarDe(clave) ?: return "No lo encuentro.", b)
        if (x.nombre.isBlank()) return "Espera a que entre: la build se guarda para cada personaje."
        when (x) {
            is PersonajeAcompanante -> {
                Preferencias.guardarBuild(act, x.a.nombre, b?.id)
                if (!Caza.elegirBuildAcompanante(x.a.ranura, b)) return "Conéctate primero."
            }
            else -> {
                Preferencias.guardarBuild(act, Registro.nombrePersonaje, b?.id)
                Caza.orden { it.seguirBuild(b) }
                Autopiloto.build = b?.paraClase(Registro.clase)
            }
        }
        refrescarYa()
        return if (b == null) "${x.quien} ya no sigue build: repartes tú." else "${x.quien} sigue «${b.paraClase(x.claseId).nombre}»."
    }

    /** Lo mismo para la cuenta del lugar [lugar] sin conectar (v1.385): queda guardada para su personaje y la sigue cuando entre. */
    private fun elegirBuildSinConectar(lugar: Int, b: roidle.nucleo.Build?): String {
        if (personajes().any { it.lugar == lugar }) return "Espera a que entre: la build se guarda para cada personaje."
        val q = Credenciales.quienEs(act, Credenciales.cuenta(act, lugar))
        if (q.porUsuario) return "Conéctala una vez: todavía no sé cuál es su personaje."
        Preferencias.guardarBuild(act, q.nombre, b?.id)
        refrescarYa()
        return if (b == null) "${q.nombre} no va a seguir build: repartes tú." else "${q.nombre} va a seguir «${b.paraClase(q.clase).nombre}» cuando se conecte."
    }

    /** Las builds entre las que se le elige a uno de [clase] la que va con su grupo: las hechas para él (medidas); si no hay ninguna de su clase, las oficiales. */
    private fun buildsMedidasDe(d: roidle.nucleo.DatosDelJuego, clase: Int?): List<roidle.nucleo.Build> {
        val n = clase?.let { roidle.nucleo.SeguirBuild.CLASES[it] } ?: return d.builds
        return d.builds.filter { n in it.camino }.ifEmpty { d.oficiales.filter { n in it.camino } }
    }

    override fun conectar(usuario: String, contrasena: String, personaje: String): String? {
        if (Registro.activo) return "Ya está conectada."
        val u = usuario.trim()
        var agregada: Int? = null
        if (u.isNotEmpty() || contrasena.isNotEmpty()) {
            if (u.isEmpty() || contrasena.isEmpty()) return "Escribe el usuario y la contraseña del juego."
            // La cuenta escrita (v1.292): si ya está guardada, en su lugar; si no, al primero libre y a tu primer grupo (antes, siempre al de la
            // «principal», y la que estaba ahí se perdía).
            val (l, nueva) = TusCuentas.guardarOAgregar(act, Cuenta(u, contrasena, personaje.trim()))
                ?: return LLENA
            if (nueva) agregada = l
        } else if (Credenciales.lugaresGuardados(act).isEmpty()) return "Escribe el usuario y la contraseña del juego."
        val (r, cuentas) = repartoAhora()
        if (r.conectan(cuentas).isEmpty()) return "Todas tus cuentas están apagadas: enciende una en Cuentas y grupos."
        pantalla?.pedirPermisos()
        // Conectar = la app retoma a todos (también a los que estaban a mano en el navegador).
        Caza.olvidarAMano(act.almacenes)
        Preferencias.guardarModoExterno(act, "", emptySet())
        act.startForegroundService(Intent(act, ServicioCaza::class.java))
        Registro.activo = true
        refrescarYa()
        return agregada?.takeIf { cuentas.size > 1 }?.let { l -> "Agregué a ${nombreDelLugar(l)} " + TusCuentas.conQuienes(act, l, ::nombreDelLugar) + "; se conectan todas." }
    }

    // ── Crear cuenta y personaje (v1.256) ──────────────────────────────────────────────────────

    override var creacion by mutableStateOf(CreacionVista())
        private set
    private var creador: CreadorDePersonajes? = null

    override fun revisarNombre(nombre: String): String? =
        roidle.nucleo.CrearPersonaje.rechazo(roidle.nucleo.CrearPersonaje.normalizar(nombre))

    override fun crearPersonaje(usuario: String, contrasena: String, nuevo: NuevoPersonajeVista): String? {
        // La creación entra a la cuenta: con la app conectada sacaría del juego a quien esté en ella.
        if (Registro.activo) return "Desconecta primero: para crearlo, la app entra a la cuenta."
        if (usuario.isBlank() || contrasena.isEmpty()) return "Falta el usuario o la contraseña de la cuenta."
        if (creacion.estado == EstadoCreacion.CREANDO) return null
        val nombre = roidle.nucleo.CrearPersonaje.normalizar(nuevo.nombre)
        roidle.nucleo.CrearPersonaje.rechazo(nombre)?.let { return it }
        val sexo = if (nuevo.femenino) roidle.nucleo.CrearPersonaje.FEMENINO else roidle.nucleo.CrearPersonaje.MASCULINO
        creador?.cancelar()
        // Lo que avisa una creación cancelada (o reemplazada) ya no cambia la pantalla.
        lateinit var este: CreadorDePersonajes
        este = CreadorDePersonajes { c -> manejador.post { if (creador === este) creacion = c } }
        creador = este
        // Ya «creando» (un segundo toque no empieza otra).
        creacion = CreacionVista(EstadoCreacion.CREANDO, "Leyendo la versión del juego", nombre, usuario = usuario.trim())
        este.crear(usuario.trim(), contrasena, roidle.nucleo.NuevoPersonaje(nombre, sexo, nuevo.peinado, nuevo.color))
        return null
    }

    override fun olvidarCreacion() {
        creador?.cancelar()
        creador = null
        creacion = CreacionVista()
    }

    // ── Crear cuenta con datos inventados (v1.259) ─────────────────────────────────────────────

    private val flujo by lazy {
        FlujoDeCuentaNueva(act, manejador,
            conectar = { c -> conectar(c.usuario, c.contrasena, c.personaje) },
            abrirPagina = { id -> pantalla?.startActivity(Intent(act, CrearCuentaActivity::class.java).putExtra(CrearCuentaActivity.EXTRA_ID, id)) })
    }

    override val cuentaNueva: CuentaNuevaVista? get() = flujo.vista
    override val cuentasCreadas: List<CuentaCreadaVista> get() = flujo.creadas
    override fun generarCuenta(femenino: Boolean): String? = flujo.generar(femenino)
    override fun cambiarCuentaNueva(c: CuentaNuevaVista) = flujo.cambiar(c)
    override fun revisarCuentaNueva(c: CuentaNuevaVista): String? = flujo.revisar(c)
    override fun crearCuenta(): String? = flujo.crear()
    override fun crearPersonajeDeCuentaNueva(id: Long, otroNombre: Boolean): String? = flujo.crearPersonajeDe(id, otroNombre)
    override fun cancelarCreacionDeCuentaNueva() = flujo.cancelarCreacion()
    override fun cerrarCuentaNueva() = flujo.cerrar()
    override fun copiarCuentaCreada(id: Long): String? = flujo.copiar(id)

    // ── Copiar y pegar las cuentas (v1.261) ──────────────────────────────────────────────────────

    override fun copiarDato(texto: String, aviso: String, sensible: Boolean): String? {
        if (texto.isBlank()) return "No hay nada que copiar."
        CuentasEnTexto.copiar(act, texto, sensible)
        return aviso
    }

    override fun copiarCuentas(tabla: Boolean): String? {
        val filas = CuentasEnTexto.todas(act, flujo.filasParaCopiar())
        if (filas.isEmpty()) return "Todavía no hay cuentas guardadas en la app."
        val texto = if (tabla) ListaDeCuentas.tabla(filas) else ListaDeCuentas.lista(filas, System.currentTimeMillis())
        CuentasEnTexto.copiar(act, texto, sensible = true)
        Registro.anotar("Cuentas: copiadas ${filas.size} en ${if (tabla) "tabla" else "lista"} (con las contraseñas).")
        val cuales = if (filas.size == 1) "Copiada tu cuenta" else "Copiadas tus ${filas.size} cuentas"
        val pega = if (filas.size == 1) "pégala" else "pégalas"
        return if (tabla) "$cuales en tabla: $pega en una hoja de cálculo (cada dato va en su columna)."
        else "$cuales en lista: $pega en tus notas."
    }

    override fun resumenDeCuentas(): String = CuentasEnTexto.resumen(CuentasEnTexto.todas(act, flujo.filasParaCopiar()))

    override fun cuentasParaCopiar(): List<QuienVista> = CuentasEnTexto.todas(act, flujo.filasParaCopiar()).map { f ->
        val sinCrear = f.personaje == ListaDeCuentas.SIN_CREAR
        renglonDe(Credenciales.quienEs(act, Cuenta(f.usuario, "", if (sinCrear) "" else f.personaje)),
            mas = if (CuentasEnTexto.enLaApp(f)) "" else f.uso.replaceFirstChar { it.lowercase() })
    }

    override fun quienEs(usuario: String, personaje: String): QuienVista = renglonDe(Credenciales.quienEs(act, Cuenta(usuario, "", personaje)))

    override fun cuentasCopiadas(): List<CredencialVista> = leerCuentas(CuentasEnTexto.copiado(act))

    override fun leerCuentas(texto: String): List<CredencialVista> =
        ListaDeCuentas.leer(texto).map { CredencialVista(it.usuario, it.contrasena, it.personaje) }

    override fun credencialesDe(clave: String): CredencialVista? {
        // «l3»: la cuenta del lugar 3 (Cuentas y grupos, v1.292); «p» y «a0»…, la de una ficha.
        val c = when {
            clave == "p" -> Credenciales.leer(act)
            clave.startsWith("a") -> clave.drop(1).toIntOrNull()?.let { Credenciales.leerAcompanante(act, it) }
            clave.startsWith("l") -> clave.drop(1).toIntOrNull()?.takeIf { it in 0 until roidle.nucleo.TusGrupos.CUENTAS }?.let { Credenciales.cuenta(act, it) }
            // «u:usuario»: una de las que no están en la app (v1.393).
            clave.startsWith("u:") -> sinUsar().firstOrNull { it.cuenta.usuario.trim().equals(clave.drop(2), ignoreCase = true) }?.cuenta
            else -> null
        } ?: return null
        if (c.usuario.isBlank()) return null
        return CredencialVista(c.usuario.trim(), c.contrasena, c.personaje.trim())
    }

    /** Al volver a la pantalla (de la página de registro, por ejemplo): «Crear cuenta» sigue donde quedó. */
    fun alVolver() = flujo.alVolver()

    override fun abrirRoTablet(): String? {
        act.startActivity(Intent(act, TabletActivity::class.java))
        return null
    }

    override fun conectarConLiderEnNavegador(): String? {
        if (Credenciales.lugaresGuardados(act).isEmpty()) return "Primero agrega una cuenta (Ajustes › Cuentas y grupos › Agregar cuenta)."
        pantalla?.elegirAcompanantes()
        return null
    }

    override fun desconectar(): String? {
        if (!Registro.activo) return "Ya está desconectada."
        act.startService(Intent(act, ServicioCaza::class.java).setAction(ServicioCaza.ACCION_DETENER))
        return "Desconectando a todos…"
    }

    override fun jugarAMano(clave: String): String? {
        val x = personaje(clave) ?: return "No lo encuentro."
        pantalla?.jugarAMano(x.quien, x.ranura)
        return null
    }

    override fun verEnVivo(clave: String): String? {
        val x = personaje(clave) ?: return "No lo encuentro."
        pantalla?.verEnVivo(x.quien, x.ranura)
        return null
    }

    override fun volverAlAutomatico(ranura: Int?): String? {
        pantalla?.pedirPermisos()
        ServicioCaza.volverAlAutomatico(act, ranura)
        val nombre = aManoVista(Caza.aMano(act.almacenes)).firstOrNull { it.ranura == ranura }?.nombre ?: nombreDelLugar(ranura?.plus(1) ?: 0)
        manejador.postDelayed({ refrescarYa() }, 500)
        return "La app retoma a $nombre; si sigue abierto en el navegador, el juego lo desconecta allí."
    }

    override fun agregarCuenta(): String? {
        if (TusCuentas.lugarLibre(act) == null) return LLENA
        pantalla?.dialogoCuenta(null)
        return null
    }

    override fun cargarPerfil(id: String): String? {
        val guardados = Credenciales.perfiles(act)
        val p = guardados.firstOrNull { it.nombre == id } ?: return "Ese perfil ya no está."
        pantalla?.cargarPerfil(p, Credenciales.equipoActual(act), guardados)
        return null
    }

    override fun canjearCupon(codigo: String): String? {
        val c = codigo.filter { !it.isWhitespace() && it != '-' }
        if (c.length !in 4..32) return "El código debe tener de 4 a 32 letras o números."
        val cuantas = (if (Caza.ranurasIndividuales == null && Registro.paso == Paso.CAZANDO) 1 else 0) + Acompanantes.cazando().size
        if (cuantas == 0 || !Caza.canjearCuponEnTodas(c)) return "Conéctate primero."
        return "Canjeando en ${if (cuantas == 1) "la cuenta" else "las $cuantas cuentas"}; el resultado sale en el Registro."
    }

    // ── Los paneles de antes ─────────────────────────────────────────────────────────────────────

    private var panel: Pair<Avanzado, LinearLayout>? = null
    private var panelPintado = 0L
    /** Lo que mostraba el panel abierto al armarlo ([MainActivity.firmaPanel]): si no cambió, no se rearma. */
    private var panelFirma = ""

    @Composable
    override fun PanelAvanzado(a: Avanzado) {
        val donde = pantalla ?: return
        AndroidView(factory = { _ ->
            val (vista, col) = donde.crearPanel(a)
            panel = a to col
            panelPintado = System.currentTimeMillis()
            panelFirma = firmaDe(a)
            vista
        }, modifier = Modifier.fillMaxSize(), onRelease = { if (panel?.first == a) panel = null })
    }

    /** Vuelve a armar el panel abierto (lo piden sus botones al cambiar algo, como antes «mostrar»). */
    fun repintarPanel() {
        val (a, col) = panel ?: return
        col.removeAllViews()
        pantalla?.llenarPanel(a, col)
        panelPintado = System.currentTimeMillis()
        panelFirma = firmaDe(a)
    }

    /**
     * El panel abierto se rearma solo cuando cambió lo que muestra: como mucho cada 3 s, nunca mientras lo tocas o deslizas (el
     * toque se perdería) ni mientras escribes en uno de sus campos. Como antes la pestaña Bot.
     */
    private fun repintarPanelSiToca() {
        val a = panel?.first ?: return
        val donde = pantalla ?: return
        val ahora = System.currentTimeMillis()
        if (ahora - panelPintado < 3000 || ahora - donde.ultimoToque < 1200 || donde.currentFocus is EditText) return
        if (firmaDe(a) == panelFirma) return
        repintarPanel()
    }

    private fun firmaDe(a: Avanzado): String = runCatching { pantalla?.firmaPanel(a) }.getOrNull() ?: ""

    // ── El otro teléfono del grupo, en el que lo lleva (v1.386) ───────────────────────────────

    /** El número del grupo de los dos teléfonos, si lo lleva este. */
    private fun grupoEnDos(): Int? {
        val r = Preferencias.reparto(act)
        val n = r.lugar(0)
        return n.takeIf { r.grupo(it).codigo != null && !r.grupo(it).loLlevaElOtro }
    }

    /**
     * Los personajes del otro teléfono: sus fichas, con lo que se les cambió aquí y todavía no contestan. Si hace rato que no se comunican, ninguna: lo último que
     * contó ya no es como están.
     */
    private fun losDelOtroTelefono(): List<VistaPersonaje> {
        val hay = MandoEntreTelefonos.alla == MandoEntreTelefonos.Alla.LISTO || MandoEntreTelefonos.alla == MandoEntreTelefonos.Alla.CORTADO
        if (!Registro.activo || !hay || LosDeAlla.fichas.isEmpty()) return emptyList()
        return losDeAlla.vistas(grupoEnDos() ?: return emptyList(), { Preferencias.general(act, it) })
    }

    private fun deAlla(clave: String?): VistaPersonaje? = estado.deAlla.firstOrNull { it.clave == clave }

    /** Sus números, su build y su mochila, como los contó su teléfono para cazar juntos ([ConOtroTelefono.compartidas]): con eso se calcula aquí lo de sus builds. */
    private fun conLoQueConto(v: VistaPersonaje): PersonajeAcompanante? =
        ConOtroTelefono.compartidas.firstOrNull { it.nombre.trim().equals(v.nombre.trim(), ignoreCase = true) }?.let { PersonajeAcompanante(it) }

    /** Lo que se toca en la ficha [clave], de uno del otro teléfono: [cosa] y [como], lo que se ve cambiado mientras contesta ([LosDeAlla.pedirle]). */
    private fun alOtro(clave: String?, p: PedidoDeFicha, cosa: String? = null, como: ((VistaPersonaje) -> VistaPersonaje)? = null): String? {
        return losDeAlla.pedirle(deAlla(clave) ?: return YA_NO_ESTA, p, cosa, como)
    }

    /** Qué decir arriba de las opciones generales si el grupo va en dos teléfonos: mandan las del que lo lleva. */
    private fun opcionesDeLosDos(alla: List<VistaPersonaje>): OpcionesDeLosDos? = when {
        MandoEntreTelefonos.loPoneElOtro -> OpcionesDeLosDos(true, "Mandan las del teléfono que lleva el grupo: cámbialas ahí y valen en los dos. Las de este vuelven cuando dejen de ir juntos.")
        MandoEntreTelefonos.alla == MandoEntreTelefonos.Alla.LISTO || MandoEntreTelefonos.alla == MandoEntreTelefonos.Alla.CORTADO ->
            OpcionesDeLosDos(false, "Valen en los dos teléfonos" + (if (alla.isEmpty()) "." else ": también para ${unir(alla.map { it.nombre })}."))
        else -> null
    }

    /** Por qué no se ven aquí los del otro teléfono, si es por la versión de alguna de las dos apps. */
    private fun porActualizar(): NotaDelGrupo? = when {
        MandoEntreTelefonos.alla == MandoEntreTelefonos.Alla.APP_DE_ANTES ->
            NotaDelGrupo("Para manejar desde aquí a los del otro teléfono, actualiza RO Idle en él.", problema = true)
        LosDeAlla.sinLeer -> NotaDelGrupo("Las dos apps no son de la misma versión: actualiza RO Idle en los dos teléfonos para manejar desde aquí a los del otro.", problema = true)
        else -> null
    }

    // ── En el que sigue al otro (v1.386): lo suyo para el que lleva el grupo ([MandoEnLaApp]) ──

    /** Los de aquí que van en el grupo de los dos teléfonos, con su ficha recién armada: los únicos que se ven y se manejan desde el otro. */
    private fun losDelGrupoEnDos(): List<Pair<Personaje, VistaPersonaje>> {
        val (r, _) = repartoAhora()
        val n = r.lugar(0)
        if (!r.grupo(n).loLlevaElOtro) return emptyList()
        val m = Caza.aMano(act.almacenes)
        val orden = ordenDeLugares()
        compras.clear()
        return personajes().filter { r.lugar(it.lugar) == n }.sortedBy { orden.indexOf(it.lugar) }.map { x ->
            val sigue = papelDe(x) is roidle.nucleo.TusGrupos.Papel.Sigue
            val v = vistaDe(x, m)
            x to v.copy(soloApoyo = if (sigue) Credenciales.soloApoyoDelLugar(act, x.lugar) else null, pausado = x.pausadoPorTi(act.almacenes),
                haceSolo = v.haceSolo.map { i -> i.copy(ultimo = Registro.ultimaDe(i.clave)?.takeIf { it.quien.trim().equals(x.nombre.trim(), ignoreCase = true) }
                    ?.let { roidle.app.ui.UltimoHecho(it.en, it.texto) }) })
        }
    }

    fun fichasParaElOtro(): List<VistaPersonaje> = losDelGrupoEnDos().map { it.second }

    /**
     * Hace lo que se tocó en la ficha de [quien] en el teléfono que lleva el grupo, igual que si se tocara aquí. Se fía de lo que ve este teléfono, no de lo que dice el
     * pedido: que el personaje sea del grupo y que la build, la misión o la pieza sigan ahí. [alFinal]: cómo terminó un refino, cuando vuelve de la forja.
     */
    fun hacerDesdeElOtro(quien: String, p: PedidoDeFicha, alFinal: (Respuesta) -> Unit): Respuesta {
        val (x, v) = losDelGrupoEnDos().firstOrNull { it.second.nombre.trim().equals(quien.trim(), ignoreCase = true) } ?: return Respuesta(false, "$quien ya no está en el otro teléfono.")
        fun no(texto: String) = Respuesta(false, texto)
        fun hecho(texto: String?) = Respuesta(true, texto.orEmpty())
        fun pieza(indice: Int, item: Int) = v.equipo.firstOrNull { it.indice == indice && it.itemId == item }
        val r = when (p) {
            is PedidoDeFicha.Solo -> hecho(haceSoloDe(x.clave, p.parte, p.hacer))
            is PedidoDeFicha.Apoyo -> hecho(soloApoyo(x.lugar, p.si))
            is PedidoDeFicha.Sigue -> hecho(aQuienSigue(x.clave, p.a))
            is PedidoDeFicha.Build -> if (builds(x.clave).any { it.id == p.id }) hecho(elegirBuild(x.clave, p.id)) else no("$quien no puede seguir esa build.")
            is PedidoDeFicha.Piloto -> hecho(pausarPiloto(x.clave, p.pausar))
            is PedidoDeFicha.Mision -> ((v.misiones + v.paraEmpezar).firstOrNull { it.id == p.id }
                ?: MisionVista(p.id, "Historia", "Historia", 0, 1, false).takeIf { p.id == roidle.nucleo.PilotoDeMisiones.HISTORIA })
                ?.let { hecho(misionEnPiloto(x.clave, it, p.hacer)) } ?: no("Esa misión ya no está.")
            is PedidoDeFicha.Entregar -> v.misiones.firstOrNull { it.id == p.id }?.let { hecho(entregarMision(x.clave, it)) } ?: no("Esa misión ya no está.")
            is PedidoDeFicha.Aviso -> if (p.accion in AVISOS_DE_ALLA) hecho(resolverAviso(x.clave, p.accion)) else no("Eso se hace en su teléfono.")
            is PedidoDeFicha.Refinar -> {
                val f = pieza(p.indice, p.item) ?: return no("Esa pieza ya no la lleva: mira su ficha otra vez.")
                if (f.refino != p.refino) return no("${f.nombre} ya va por +${f.refino}: mira su ficha otra vez.")
                val porQueNo = intentarRefino(x.clave, f) { alFinal(Respuesta(true, comoSeLeeAlla(it.texto), JSONObject().put("logrado", it.logrado).put("refino", it.nuevo))) }
                if (porQueNo == null) Respuesta(true, "", sigue = true) else no(porQueNo)
            }
            is PedidoDeFicha.Limite -> pieza(p.indice, p.item)?.let { cambiarLimite(x.clave, it, p.limite); hecho(null) } ?: no("Esa pieza ya no la lleva: mira su ficha otra vez.")
            is PedidoDeFicha.Poner -> v.equipo.firstOrNull { it.clave == p.fila && it.mejor?.itemId == p.item }?.let { hecho(comprarYPoner(x.clave, it)) } ?: no(YA_NO_VALE)
            is PedidoDeFicha.Municion -> hecho(comprarMunicion(x))
            is PedidoDeFicha.Bot -> guardarCambiosDelBot(x, p.cambios)
            is PedidoDeFicha.BotOriginal -> if (v.botJuego?.hayOriginal == true) hecho(volverAConfigOriginal(x.clave)) else no("No hay una config de antes.")
            is PedidoDeFicha.Pausar -> if (pausar(x, p.si)) hecho(if (p.si) "Pausé a ${v.nombre}. Sigue conectado." else "¡De vuelta a cazar!") else no(TODAVIA_NO_ENTRA)
        }
        if (r.salio) Registro.anotar("[${v.nombre}] Desde el teléfono que lleva el grupo: ${r.texto.ifBlank { p.enPalabras(v) }}")
        Registro.avisarPantalla()
        return Respuesta(r.salio, comoSeLeeAlla(r.texto), r.datos, r.sigue)
    }

    /** Lo que esta app le dice a quien la tiene en la mano, dicho para el que está en el otro teléfono. */
    private fun comoSeLeeAlla(t: String) = t.replace("Primero conéctate y espera a entrar al mapa.", TODAVIA_NO_ENTRA).replace("Mira el Registro", "Mira Actividad en su teléfono")

    /** Lo que se cambió en su bot del juego desde el otro teléfono, sobre su config de ahora. */
    private fun guardarCambiosDelBot(x: Personaje, c: CambiosDelBot): Respuesta {
        var b = EditarConfig.copiar(configDe(x) ?: return Respuesta(false, "Su config llega del juego al conectar."))
        c.modo?.let { b = EditarConfig.modoDeAtaque(b, MODOS.getOrElse(it) { MODOS[1] }) }
        fun pociones(cual: String, tocadas: Map<Int, Boolean>, bajo: Int?) {
            val (items, umbral) = EditarConfig.pocionesDe(b, cual)
            if (tocadas.isNotEmpty() || bajo != null) b = EditarConfig.pociones(b, cual, conLasTocadas(items, tocadas), bajo?.coerceIn(5, 100) ?: umbral)
        }
        pociones("pocoesHp", c.pocionesHp, c.umbralHp)
        pociones("pocoesSp", c.pocionesSp, c.umbralSp)
        c.skills?.let { elegidas ->
            // Las de su rotación que no salen en la ficha (no sé cuáles son) se quedan.
            val sabe = x.skills.map { it.id }.toSet()
            b = EditarConfig.skills(b, (elegidas.filter { it in sabe } + EditarConfig.skillsDe(b).filter { it !in sabe }).distinct().take(5))
        }
        EditarConfig.recogerDe(b).let { (si, radio) ->
            if (c.recoger != null || c.radio != null) b = EditarConfig.recoger(b, c.recoger ?: si, c.radio?.coerceIn(1, 20) ?: radio)
        }
        val evitar = c.evitar.mapNotNull { (id, si) -> id.toIntOrNull()?.let { it to si } }.toMap()
        if (evitar.isNotEmpty()) b = EditarConfig.evitar(b, conLasTocadas(EditarConfig.evitadosDe(b), evitar))
        if (!conSesion(x) { it.guardarConfig(b) }) return Respuesta(false, TODAVIA_NO_ENTRA)
        return Respuesta(true, (listOf("Guardando el bot de ${x.quien} en el juego…") + evitar.filterValues { it }.keys.mapNotNull { avisoAlIgnorar(x, it) }).joinToString(" "))
    }

    /** [ids] con las [tocadas]: las que se encendieron, al final; sin las que se apagaron. */
    private fun conLasTocadas(ids: List<Int>, tocadas: Map<Int, Boolean>): List<Int> = ids.filter { tocadas[it] != false } + tocadas.filter { (id, si) -> si && id !in ids }.keys

    // ── Formatos ─────────────────────────────────────────────────────────────────────────────────

    private fun nombreMapa(id: String): String? {
        if (id.isBlank()) return null
        val b = roidle.nucleo.Lugar.base(id)
        return Registro.datos.mapas[b]?.nombre ?: b
    }

    private fun riesgoUi(r: roidle.nucleo.Riesgo?): Riesgo? = when (r) {
        roidle.nucleo.Riesgo.SEGURO -> Riesgo.SEGURO
        roidle.nucleo.Riesgo.POCIONES -> Riesgo.POCIONES
        roidle.nucleo.Riesgo.ARRIESGADO -> Riesgo.ARRIESGADO
        roidle.nucleo.Riesgo.MORTAL -> Riesgo.MORTAL
        null -> null
    }

    private fun riesgoDe(s: Recomendador.Sugerencia): Riesgo = riesgoUi(s.grupo?.riesgo ?: s.rendimiento?.riesgo) ?: when (s.dificultad) {
        "muy fácil", "parejo" -> Riesgo.SEGURO
        "exigente" -> Riesgo.ARRIESGADO
        else -> Riesgo.MORTAL
    }

    companion object {

        // Lo de los dos teléfonos de un grupo (v1.386).
        /** Las seis ocupadas (v1.393). */
        internal val LLENA = "Ya tienes ${roidle.nucleo.TusGrupos.CUENTAS} cuentas en la app: en Cuentas y grupos, toca una y «Cambiar por otra», o quita una."
        private const val YA_NO_ESTA = "Ya no está en la lista: vuelve a abrir su ficha."
        private const val YA_NO_VALE = "Esa compra ya no está en el plan (se recalcula)."
        private const val TODAVIA_NO_ENTRA = "Todavía no está en un mapa: espera a que entre."
        /** Lo que se resuelve desde el otro teléfono con el botón del aviso. */
        private val AVISOS_DE_ALLA = setOf(AccionAviso.COMPRAR_MUNICION, AccionAviso.IR_A_LA_TIENDA, AccionAviso.ENCENDER_BOT)

        /** «1,24 M», «980 k», «12,5 k», «640». */
        fun compacto(v: Double): String {
            val a = abs(v)
            val s = when {
                a >= 100_000_000 -> String.format(Locale.US, "%.0f M", a / 1e6)
                a >= 10_000_000 -> String.format(Locale.US, "%.1f M", a / 1e6)
                a >= 1_000_000 -> String.format(Locale.US, "%.2f M", a / 1e6)
                a >= 10_000 -> String.format(Locale.US, "%.0f k", a / 1e3)
                a >= 1_000 -> String.format(Locale.US, "%.1f k", a / 1e3)
                else -> String.format(Locale.US, "%.0f", a)
            }.replace('.', ',')
            return (if (v < 0) "−" else "") + s
        }

        /** «2 h 10», «45 min», «3 días». */
        fun horasCortas(h: Double): String = when {
            !h.isFinite() || h < 0 -> "—"
            h < 1 / 60.0 -> "1 min"
            h < 1 -> "${(h * 60).toInt()} min"
            h < 48 -> String.format(Locale.US, "%d h %02d", h.toInt(), (h * 60).toInt() % 60)
            else -> "${(h / 24).toInt()} días"
        }

        /** «6 h», «40 min», «2 días». */
        fun horasRedondas(h: Double): String = when {
            !h.isFinite() || h < 0 -> "—"
            h < 1 -> "${(h * 60).toInt().coerceAtLeast(1)} min"
            h < 48 -> "${Math.round(h)} h"
            else -> "${(h / 24).toInt()} días"
        }

        /** «1.204.330». */
        // Lo usan también las pantallas que no pasan por el controlador ([GuiaParaPantalla]).
        fun miles(v: Long): String = String.format(Locale.US, "%,d", v).replace(',', '.')

        /** «A», «A y B», «A, B y C». */
        fun unir(l: List<String>): String = if (l.size <= 1) l.joinToString() else l.dropLast(1).joinToString(", ") + " y " + l.last()

        /** El icono de su clase (Lucide). */
        fun iconoDeClase(id: Int?): String = when (id?.let { roidle.nucleo.SeguirBuild.CLASES[it] }) {
            "Swordman", "Knight", "Crusader" -> "sword"
            "Mage", "Wizard", "Sage" -> "wand-sparkles"
            "Archer", "Hunter" -> "target"
            "Bard", "Dancer" -> "music"
            "Acolyte", "Priest" -> "cross"
            "Monk" -> "hand"
            "Merchant" -> "store"
            "Blacksmith" -> "hammer"
            "Alchemist" -> "flask-conical"
            "Thief", "Assassin", "Rogue" -> "venetian-mask"
            "Gunslinger" -> "crosshair"
            "Ninja" -> "swords"
            "Taekwon", "Star_Gladiator", "Soul_Linker" -> "star"
            "Supernovice" -> "sparkles"
            else -> "user"
        }
    }
}
