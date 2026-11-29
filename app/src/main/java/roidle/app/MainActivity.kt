package roidle.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import org.json.JSONObject
import roidle.nucleo.Cuenta
import roidle.nucleo.EditarConfig
import roidle.nucleo.Paso
import roidle.nucleo.Recomendador
import roidle.nucleo.Riesgo

/**
 * La app con el estilo «HUD táctico» (opción B del lienzo de diseño). Seis pestañas abajo:
 *  · Estado: conectar, anillos de HP/SP, el bot en vivo, riesgo y telemetría del mapa actual.
 *  · Cazar: simulación de cada mapa con tus números; ranking con barras y «Desplegar bot aquí».
 *  · Equipo: lo puesto, el refino como medidor y dónde conseguir el material sin morir.
 *  · Bot: modo de ataque, pociones (medidor tocable), skills, recoger, evitar, build; guardar; perfiles de equipo (cuentas y grupo).
 *  · Misiones: en curso / disponibles / hechas, con progreso y acciones del juego.
 *  · Registro: la bitácora con colores y filtros, y «Copiar».
 */
/** El juego en el navegador (para jugar a mano). */
private const val URL_JUEGO = "https://play.roclassicidle.com.br"

class MainActivity : Activity() {
    private enum class Pestana(val titulo: String, val icono: String) {
        ESTADO("Estado", "estado"), CAZAR("Cazar", "cazar"), EQUIPO("Equipo", "equipo"),
        BOT("Bot", "bot"), MISIONES("Misiones", "misiones"), REGISTRO("Registro", "registro"),
    }

    private lateinit var k: Piezas
    private var pestana = Pestana.ESTADO
    private lateinit var nav: LinearLayout
    private lateinit var contenido: FrameLayout
    private lateinit var pie: FrameLayout

    // Estado
    private var usuario: EditText? = null
    private var contrasena: EditText? = null
    private var personaje: EditText? = null

    // Cazar
    private var meta = Recomendador.Meta.EXP
    private var objetoElegido: Int? = null
    private var textoObjeto = ""
    private var mapaAbierto: String? = null
    private var firmaCazarPintada = ""
    private fun firmaCazar() = "${Acompanantes.cazando().joinToString { it.nombre + it.nivel }}-${System.identityHashCode(Registro.catalogo)}-${Registro.parametro("Nivel base")}-${Registro.atributos}-${Registro.parametro("ATK")}-${Registro.parametro("ASPD")}-${Registro.parametro("HP máximo")}-${Registro.mochila.count { it.equipado }}-${Registro.calibracion}-${roidle.nucleo.DropsDelServidor.version}"

    // Equipo
    private var piezaElegida: Int? = null
    private var firmaEquipoPintada = ""
    private fun firmaEquipo() = "${System.identityHashCode(Registro.mochila)}-${System.identityHashCode(Registro.catalogo)}-${Registro.parametro("Nivel base")}"

    // Guía de builds (en Equipo)
    private var vistaEquipo = 0
    private var buildAbierta: String? = null
    private var objetoAbierto: Int? = null

    // Bot
    private var borrador: JSONObject? = null
    private var borradorVersion = -1

    // Misiones y registro
    private var grupoMisiones = 0
    private var filtroRegistro = "TODO"
    private var registroTecnico = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Hud.cargar(this)
        k = Piezas(this)
        Registro.reglasDeVenta = Preferencias.reglasDeVenta(this)
        // Lo guardado del autopiloto (reserva de zeny, horas, mejora mínima…) antes de la primera conexión: si no, un toque en BOT
        // (como «Todo automático») guardaba los valores de fábrica encima de los tuyos.
        if (!Autopiloto.cargado) try { Preferencias.cargarAutopiloto(this) } catch (e: Exception) { }
        Thread { try { Preferencias.cargarCodex(applicationContext) } catch (e: Exception) { } }.start()
        BuildConfigLite.version = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" }
        window.statusBarColor = Hud.FONDO
        window.navigationBarColor = Hud.FONDO_NAV
        val raiz = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Hud.FONDO) }
        contenido = FrameLayout(this)
        pie = FrameLayout(this)
        nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; setBackgroundColor(Hud.FONDO_NAV)
            setPadding(k.dp(2), 0, k.dp(2), k.dp(6))
        }
        raiz.addView(contenido, LinearLayout.LayoutParams(-1, 0, 1f))
        raiz.addView(pie, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
        raiz.addView(View(this).apply { setBackgroundColor(Hud.LINEA) }, LinearLayout.LayoutParams(-1, k.dp(1)))
        raiz.addView(nav, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(raiz)
        mostrar(Pestana.ESTADO)
    }

    override fun onResume() {
        super.onResume()
        Registro.escuchar { refrescar() }
        refrescar()
    }

    override fun onPause() {
        Registro.escuchar(null)
        super.onPause()
    }

    /** Lo que llega del servicio repinta solo lo que no se está editando. */
    private var ultimoRepintado = 0L
    /** Cazar: lo último calculado (clave → lista) y lo que se está calculando. */
    private var cazarCalculado: Pair<String, List<Recomendador.Sugerencia>>? = null
    private var cazarCalculando: String? = null
    private val calculador = java.util.concurrent.Executors.newSingleThreadExecutor()
    private var repintadoPendiente = false
    private val manejador = android.os.Handler(android.os.Looper.getMainLooper())

    @Volatile private var ultimoToque = 0L
    private var firmaEstadoPintada = ""

    /** Lo que se ve en Estado: si no cambió nada de esto, no se repinta. */
    private fun firmaEstado(): String = buildString {
        append(Registro.paso); append(ServicioCaza.ranurasIndividuales); append(Registro.activo); append(vistaEstado)
        listOf("HP", "HP máximo", "SP", "SP máximo", "Zeny", "Peso", "Peso máximo", "Nivel base", "Nivel de clase", "EXP base", "EXP de clase", "EXP base siguiente", "EXP de clase siguiente").forEach { append(Registro.parametro(it)); append('|') }
        append(Registro.bot?.frase()); append(Registro.bot?.ligado); append(Registro.mapaActual); append(Registro.pilotoTexto); append(Registro.paseTexto); append(Registro.faltas.size)
        append(Registro.abatesSesion); append(Registro.botin.objetos); append(Registro.tiendaEnCurso); append(Registro.mandadoTexto); append(Registro.puntosAtributo); append(Registro.puntosHabilidad)
        append(Registro.mochila.size); append(Registro.motivoDeParada); append(Registro.abatesHoraReal); append(Registro.reglasDeVenta)
        append((System.currentTimeMillis() - Registro.conectadoDesde) / 60000)
        append(Registro.cambioDeClase.toString()); append(System.identityHashCode(Registro.misiones)); append(Registro.pase?.hashCode()); append(System.identityHashCode(Autopiloto.planesEquipo)); append(Registro.albumTexto)
        Acompanantes.conectados().forEach { a -> append(a.ocupacion); append(System.identityHashCode(a.misiones)); append(a.pase?.hashCode()); append(a.build?.id); append(a.faltas.size); append(a.mochila.size); append(a.albumTexto) }
        Acompanantes.conectados().forEach { a -> append(a.resumen()); append(a.avisoEntrada); append(a.botin.objetos); append(a.abatesSesion); listOf("Nivel base", "Nivel de clase", "EXP base", "EXP de clase", "EXP base siguiente", "EXP de clase siguiente").forEach { append(a.parametro(it)); append('|') }; append(a.parametro("SP")); append(a.parametro("Zeny")); append(a.rol?.rol) }
    }

    /** Repintar como mucho una vez por segundo (al usar habilidades llegan muchos avisos seguidos). */
    private fun repintarLimitado(p: Pestana, cadaMs: Long = 1000) {
        val ahora = System.currentTimeMillis()
        if (p == Pestana.ESTADO && usuario != null) return // escribiendo usuario y contraseña
        if (p == Pestana.ESTADO && firmaEstado() == firmaEstadoPintada) return
        if (p == Pestana.BOT && currentFocus is EditText) return // escribiendo en un campo de la pestaña BOT
        // Si la estás tocando o deslizando, esperar a que la sueltes.
        val tocando = 1200 - (ahora - ultimoToque)
        if (tocando > 0) {
            if (!repintadoPendiente) { repintadoPendiente = true; manejador.postDelayed({ repintadoPendiente = false; if (pestana == p) repintarLimitado(p, cadaMs) }, tocando) }
            return
        }
        val espera = cadaMs - (ahora - ultimoRepintado)
        if (espera <= 0) { ultimoRepintado = ahora; mostrar(p); return }
        if (repintadoPendiente) return
        repintadoPendiente = true
        manejador.postDelayed({ repintadoPendiente = false; if (pestana == p && !(p == Pestana.BOT && currentFocus is EditText)) { ultimoRepintado = System.currentTimeMillis(); mostrar(p) } }, espera)
    }

    private fun refrescar() {
        when (pestana) {
            Pestana.ESTADO, Pestana.REGISTRO, Pestana.MISIONES -> repintarLimitado(pestana)
            // No se repinta mientras escribes en un campo.
            // Como mucho cada 3 s y nunca mientras la tocas (si no, el toque se pierde al rearmarse).
            Pestana.BOT -> if (currentFocus !is EditText && (Registro.versionConfig != configPintada || Autopiloto.calculadoEn != autopilotoPintado || grupoFirma() != grupoPintado || paseFirma() != pasePintado)) repintarLimitado(pestana, 3000)
            Pestana.CAZAR -> if (firmaCazar() != firmaCazarPintada) mostrar(pestana)
            Pestana.EQUIPO -> if (firmaEquipo() != firmaEquipoPintada) mostrar(pestana)
        }
    }

    private fun mostrar(p: Pestana) {
        if (pestana == Pestana.ESTADO && usuario != null) leerCampos()
        val misma = p == pestana
        pestana = p
        armarNav()
        pie.removeAllViews()
        val scroll = ScrollView(this).apply {
            isFillViewport = true; isVerticalScrollBarEnabled = false
            // Mientras la tocas o deslizas, no se repinta (se repinta un momento después de soltarla).
            setOnTouchListener { _, _ -> ultimoToque = System.currentTimeMillis(); false }
            setOnScrollChangeListener { _, _, _, _, _ -> ultimoToque = System.currentTimeMillis() }
        }
        val col = k.columna(10).apply { setPadding(k.dp(16), k.dp(14), k.dp(16), k.dp(24)) }
        when (p) {
            Pestana.ESTADO -> armarEstado(col)
            Pestana.CAZAR -> armarCazar(col)
            Pestana.EQUIPO -> armarEquipo(col)
            Pestana.BOT -> armarBot(col)
            Pestana.MISIONES -> armarMisiones(col)
            Pestana.REGISTRO -> armarRegistro(col)
        }
        scroll.addView(col)
        val y = (contenido.getChildAt(0) as? ScrollView)?.scrollY ?: 0
        contenido.removeAllViews()
        contenido.addView(scroll)
        if (misma) scroll.post { scroll.scrollTo(0, y) }
    }

    private fun armarNav() {
        nav.removeAllViews()
        Pestana.values().forEach { t ->
            val activa = t == pestana
            val color = if (activa) Hud.CIAN else Hud.TENUE
            val b = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                minimumHeight = k.dp(58); isClickable = true; contentDescription = t.titulo
                setOnClickListener { mostrar(t) }
            }
            b.addView(View(this).apply { setBackgroundColor(if (activa) Hud.CIAN else Color.TRANSPARENT) }, LinearLayout.LayoutParams(-1, k.dp(2)))
            b.addView(Icono(this, t.icono).apply { this.color = color }, LinearLayout.LayoutParams(k.dp(20), k.dp(20)).apply { topMargin = k.dp(8) })
            b.addView(k.rotulo(t.titulo, color, 9.5f).apply { gravity = Gravity.CENTER; maxLines = 1 }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = k.dp(4) })
            nav.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

    // ── Piezas comunes ──────────────────────────────────────────────────────────────────────────

    private fun cabecera(col: LinearLayout, rot: String, titulo: String, derecha: View? = null) {
        val f = k.fila(8).apply { gravity = Gravity.BOTTOM }
        val izq = k.columna(2)
        k.poner(izq, k.rotulo(rot, Hud.TENUE, 11f))
        k.poner(izq, k.titulo(titulo))
        k.poner(f, izq, peso = 1f)
        derecha?.let { k.poner(f, it, ViewGroup.LayoutParams.WRAP_CONTENT) }
        k.poner(col, f)
    }

    private fun vacio(col: LinearLayout, t: String) {
        val p = k.panel()
        k.poner(p, k.texto(t, Hud.TENUE, 14f))
        k.poner(col, p)
    }

    private fun colorRiesgo(r: Riesgo) = when (r) { Riesgo.SEGURO, Riesgo.POCIONES -> Hud.CIAN; Riesgo.ARRIESGADO -> Hud.AMBAR; Riesgo.MORTAL -> Hud.ROJO }
    private fun textoRiesgo(r: Riesgo) = when (r) { Riesgo.SEGURO -> "SEGURO"; Riesgo.POCIONES -> "CON POCIONES"; Riesgo.ARRIESGADO -> "ARRIESGADO"; Riesgo.MORTAL -> "TE PUEDE MATAR" }
    private fun miles(v: Double) = "%,.0f".format(v)
    private fun miles(v: Long) = "%,d".format(v)
    private fun nombreDe(id: Int) = Registro.datos.objeto(id)?.nombre ?: "Objeto $id"
    private fun nombreMapa(id: String) = Registro.datos.mapas[id]?.nombre ?: id

    // ── Estado ──────────────────────────────────────────────────────────────────────────────────

    /** 0 = el personaje principal, 1 = el acompañante. */
    private var vistaEstado = 0

    /**
     * Progreso del nivel actual; usar la meta que manda el servidor, no una tabla de clase supuesta. Con [x], cuánto tarda en
     * subir a su ritmo (la EXP por hora real o la calculada).
     */
    private fun ponerProgresoExp(p: LinearLayout, nb: Long?, nc: Long?, parametro: (String) -> Long?, x: Personaje? = null) {
        fun barra(titulo: String, exp: Long?, meta: Long?, estimada: Boolean, base: Boolean) {
            val fila = k.fila()
            k.poner(fila, k.rotulo(titulo, Hud.TENUE, 10f), peso = 1f)
            val fraccion = if (exp != null && exp >= 0 && meta != null && meta > 0)
                (exp.toDouble() / meta).coerceIn(0.0, 1.0) else null
            val porcentaje = fraccion?.let { (if (estimada) "≈" else "") + "%.1f%%".format(it * 100) } ?: "—"
            k.poner(fila, k.rotulo(porcentaje, Hud.CIAN, 10f), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(p, fila)
            if (fraccion != null && exp != null && meta != null) {
                k.poner(p, k.barra(fraccion.toFloat(), Hud.CIAN))
                val eta = x?.faltaNivel(base)?.second?.let { " · sube en ~${tiempoCorto(it)}" } ?: ""
                k.poner(p, k.texto("${miles(exp)} / ${miles(meta)} · faltan ${miles((meta - exp).coerceAtLeast(0L))}" + (if (estimada) " (wiki)" else "") + eta, Hud.TENUE, 10.5f))
            } else {
                val detalle = when {
                    meta == 0L -> "Sin siguiente nivel informado"
                    exp != null -> "${miles(exp)} EXP · esperando meta"
                    else -> "Esperando datos de EXP"
                }
                k.poner(p, k.texto(detalle, Hud.TENUE, 10.5f))
            }
        }
        val metaBase = parametro("EXP base siguiente")?.takeIf { it >= 0 }
        val tablaBase = nb?.toInt()?.let { Registro.datos.curvaDe(Registro.clase?.let { c -> roidle.nucleo.Trascendidas.CLASES.containsKey(c) } == true).getOrNull(it) }?.takeIf { it > 0 }
        barra("BASE" + (nb?.let { " NV $it → ${it + 1}" } ?: ""), parametro("EXP base"), metaBase ?: tablaBase, metaBase == null && tablaBase != null, true)
        barra("JOB" + (nc?.let { " NV $it → ${it + 1}" } ?: ""), parametro("EXP de clase"), parametro("EXP de clase siguiente")?.takeIf { it >= 0 }, false, false)
    }

    /** El progreso del acompañante: lo mismo que el de la principal, con sus datos. */
    private fun panelObservado(col: android.widget.LinearLayout, m: roidle.nucleo.LecturaCombate.Medida?, t: roidle.nucleo.TelemetriaCombate.Resumen?, build: roidle.nucleo.Build?, arma: String?, apoyo: Boolean, sp: Long?, spMax: Long?, nombre: String) {
        val p = k.panel(gap = 6)
        k.poner(p,k.rotulo((if(apoyo) "APOYO OBSERVADO" else "COMBATE OBSERVADO") + nombre.ifBlank { null }?.let { " · ${it.uppercase()}" }.orEmpty()))
        if(m != null) {
            k.poner(p,k.texto(m.texto(),Hud.TINTA,13f))
            if(m.impactos > 0) k.poner(p,k.texto("Daño positivo: ${m.positivos}/${m.impactos} avisos (cero no equivale a fallo)",Hud.TENUE,11f))
        } else k.poner(p,k.texto("Aún sin muestra de combate",Hud.TENUE,12f))
        t?.let { k.poner(p,k.texto("SP: balance %+d en %.0f s · muertes %d".format(it.spSube-it.spBaja,it.segundos,it.muertes),Hud.TENUE,12f)) }
        roidle.nucleo.LecturaCombate.avisos(build,arma,apoyo,t,sp,spMax).forEach { k.poner(p,k.texto(it,Hud.AMBAR,12f)) }
        val h = Registro.historial.resumen(nombre).take(3)
        if(h.isNotEmpty()) {
            k.poner(p,k.rotulo("HISTORIAL LOCAL"))
            h.forEach { k.poner(p,k.texto(it,Hud.TENUE,11.5f)) }
        }
        k.poner(col,p)
    }

    /** 1.006.000 → «1.01 M»; 774.000 → «774 k». */
    private fun compacto(v: Double): String = when {
        v >= 1e6 -> "%.2f M".format(v / 1e6)
        v >= 1e4 -> "%.0f k".format(v / 1e3)
        else -> "%,.0f".format(v)
    }

    private fun colorSemaforo(s: Semaforo) = when (s) { Semaforo.BIEN -> Hud.CIAN; Semaforo.ATENCION -> Hud.AMBAR; Semaforo.DETENIDO -> Hud.ROJO }

    private fun fraccion(exp: Long?, meta: Long?): Float = if (exp != null && meta != null && meta > 0) (exp.toDouble() / meta).coerceIn(0.0, 1.0).toFloat() else 0f

    /**
     * El resumen del grupo: un renglón por personaje con su color (bien, necesita algo, detenido), clase y nivel con las barras de
     * base y de clase, qué hace, su aviso más importante y su EXP por hora. Tocar un renglón muestra su ficha debajo.
     */
    private fun armarResumenGrupo(col: LinearLayout, lista: List<Personaje>) {
        val p = k.panel(pad = 0, gap = 0)
        val cab = k.fila(8).apply { setPadding(k.dp(12), k.dp(10), k.dp(12), k.dp(6)) }
        k.poner(cab, k.rotulo("TU GRUPO · ${lista.size} PERSONAJES · TOCA PARA VER SU FICHA"), peso = 1f)
        // Una sola lectura por personaje y repintado (los avisos y la EXP por hora consultan la simulación de su mapa).
        class Foto(val avisos: List<AvisoDePersonaje>, val actividad: Pair<String, Semaforo>, val expHora: Pair<Double, Boolean>?) {
            val semaforo: Semaforo get() = (listOf(actividad.second) + avisos.map { it.nivel }).maxBy { it.ordinal }
        }
        val fotos = lista.map { x -> Foto(x.avisos(this), x.actividad(), x.expHora()) }
        val total = fotos.mapNotNull { it.expHora?.first }.sum()
        if (total > 0) k.poner(cab, k.rotulo("${compacto(total)} EXP/H", Hud.CIAN, 10f), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, cab)
        lista.forEachIndexed { i, x ->
            val foto = fotos[i]
            val elegido = i == vistaEstado
            val sem = foto.semaforo
            val color = colorSemaforo(sem)
            val fila = k.fila(10).apply {
                setPadding(k.dp(12), k.dp(9), k.dp(12), k.dp(9)); minimumHeight = k.dp(60)
                background = Recorte(if (elegido) Hud.FONDO else Color.TRANSPARENT, if (elegido) Hud.CIAN else null, 0f, false, false, k.dpf(1f))
                isClickable = true; contentDescription = "Ver la ficha de ${x.quien}"
                setOnClickListener { vistaEstado = i; mostrar(Pestana.ESTADO) }
            }
            k.poner(fila, View(this).apply { setBackgroundColor(color) }, k.dp(4), k.dp(46))
            val centro = k.columna(4)
            val l1 = k.fila(6)
            k.poner(l1, k.texto(x.quien, Hud.TINTA, 15f, Hud.titulo()).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }, ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(l1, k.rotulo(listOfNotNull(x.claseNombre, x.nivel?.let { "NV $it" + (x.nivelClase?.let { c -> "/$c" } ?: "") }).joinToString(" · "), Hud.TENUE, 10f).apply { maxLines = 1 }, peso = 1f)
            k.poner(centro, l1)
            val barras = k.fila(4)
            k.poner(barras, k.barra(fraccion(x.parametro("EXP base"), x.parametro("EXP base siguiente") ?: x.nivel?.toInt()?.let { Registro.datos.curvaDe(x.esTrans).getOrNull(it) }), Hud.CIAN, 3), peso = 1f)
            k.poner(barras, k.barra(fraccion(x.parametro("EXP de clase"), x.parametro("EXP de clase siguiente")), Hud.AZUL, 3), peso = 1f)
            k.poner(centro, barras)
            val (act, semAct) = foto.actividad
            k.poner(centro, k.texto(act, if (semAct == Semaforo.BIEN) Hud.TENUE else colorSemaforo(semAct), 12f).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
            foto.avisos.firstOrNull { it.texto != act }?.let { av ->
                k.poner(centro, k.texto("⚠ " + av.texto, colorSemaforo(av.nivel), 11.5f).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
            }
            k.poner(fila, centro, peso = 1f)
            val der = k.columna(2).apply { gravity = Gravity.END }
            val eh = foto.expHora
            k.poner(der, k.texto(eh?.let { compacto(it.first) } ?: "—", Hud.TINTA, 16f, Hud.monoNegrita()).apply { gravity = Gravity.END }, ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(der, k.rotulo(when { eh == null -> "EXP/H"; eh.second -> "EXP/H REAL"; else -> "EXP/H CALC." }, Hud.TENUE, 9f).apply { gravity = Gravity.END }, ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(fila, der, ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(p, fila)
        }
        k.poner(p, k.rotulo("■ VA BIEN   ■ NECESITA ALGO   ■ DETENIDO", Hud.APAGADO, 9f).apply {
            setPadding(k.dp(12), k.dp(4), k.dp(12), k.dp(10))
            text = SpannableStringBuilder().apply {
                fun parte(t: String, c: Int) { val i = length; append(t); setSpan(ForegroundColorSpan(c), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
                parte("■ VA BIEN   ", Hud.CIAN); parte("■ NECESITA ALGO   ", Hud.AMBAR); parte("■ DETENIDO", Hud.ROJO)
            }
        })
        k.poner(col, p)
    }

    /** Lo que necesita atención de [x], lo más grave primero (nada si va bien). */
    private fun bloqueAvisos(col: LinearLayout, x: Personaje) {
        val l = x.avisos(this)
        if (l.isEmpty()) return
        val grave = l.first().nivel
        val p = k.panel(borde = colorSemaforo(grave), relleno = if (grave == Semaforo.DETENIDO) Hud.ROJO_FONDO else Hud.AMBAR_OSCURO, gap = 4)
        k.poner(p, k.rotulo(if (grave == Semaforo.DETENIDO) "DETENIDO" else "NECESITA ATENCIÓN", colorSemaforo(grave)))
        l.forEach { k.poner(p, k.texto("• " + it.texto, colorSemaforo(it.nivel), 12.5f)) }
        k.poner(col, p)
    }

    /** Sus objetivos: cambio de clase, cursos del Eden, pase de batalla, praças y álbum (solo lo que tenga). */
    private fun bloqueObjetivos(col: LinearLayout, x: Personaje) {
        val lineas = ArrayList<Triple<String, String, Int>>()
        // Lo que caza ahora el piloto de la principal (que lleva al grupo) y para quién: lo de un acompañante es «grupo:ranura:misión»
        // (su curso del Eden o su prueba de clase).
        val actual = Registro.pilotoMision?.takeIf { Registro.paso == Paso.CAZANDO && ServicioCaza.ranurasIndividuales == null }
        val delGrupo = delGrupoEnElPiloto(actual)
        val deRanura = delGrupo?.first
        val esPrueba = delGrupo?.second == true
        val queCaza = Registro.pilotoTexto
        val nombreActual = queCaza.substringAfter('«', "").substringBefore('»', "").ifBlank { null }
        when {
            x.ranura == null && deRanura != null && queCaza.isNotBlank() ->
                lineas += Triple("EL GRUPO CAZA ${if (esPrueba) "LA PRUEBA DE CLASE" else "EL CURSO"} DE ${(Acompanantes.de(deRanura)?.quien() ?: "un acompañante").uppercase()}", queCaza, Hud.CIAN)
            x.ranura != null && deRanura == x.ranura && queCaza.isNotBlank() ->
                lineas += Triple(if (esPrueba) "EL GRUPO CAZA SU PRUEBA DE CLASE AHORA" else "EL GRUPO CAZA SU CURSO AHORA", queCaza, Hud.CIAN)
            x.ranura != null && x.eden().first.isNotEmpty() && actual != null ->
                lineas += Triple("SU CURSO ESPERA TURNO", "Ahora el grupo hace " + (nombreActual?.let { "«$it»" } ?: "otra misión") + "; después sigue el suyo.", Hud.TENUE)
        }
        x.textoClase().takeIf { it.isNotBlank() }?.let { t ->
            lineas += Triple("CAMBIO DE CLASE", t, if ("elige su build" in t || "confirma su build" in t) Hud.AMBAR else if (t.startsWith("Ya es")) Hud.CIAN else Hud.TINTA)
        }
        val (enCurso, listos) = x.eden()
        if (enCurso.isNotEmpty() || listos.isNotEmpty()) {
            val partes = enCurso.map { m -> m.nombre + (m.objetivos.firstOrNull { !it.completo }?.progreso()?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "") }.toMutableList()
            if (listos.isNotEmpty()) partes += "${listos.size} listo${if (listos.size == 1) "" else "s"} para entregar (lo hace sola)"
            lineas += Triple("CURSOS DEL EDEN", partes.joinToString(" · "), Hud.TINTA)
        }
        x.pase?.let { e ->
            val pendientes = e.misiones.count { it.pendiente && it.paga && !it.concluida }
            lineas += Triple("PASE DE BATALLA", "Nivel ${e.nivel} de ${e.niveles}" + (if (pendientes > 0) " · $pendientes misiones por hacer" else " · sin misiones pendientes") +
                (if (e.premiosListos > 0) " · ${e.premiosListos} premio${if (e.premiosListos == 1) "" else "s"} para recoger en el juego" else ""), if (e.premiosListos > 0) Hud.AMBAR else Hud.TINTA)
        }
        ServicioCaza.estadoPracas().firstOrNull { it.first.equals(x.quien, true) }?.let { lineas += Triple("PRAÇAS", it.second, Hud.TINTA) }
        x.albumTexto.takeIf { it.isNotBlank() }?.let { lineas += Triple("ÁLBUM DE CARTAS", it, Hud.TINTA) }
        if (lineas.isEmpty()) return
        val p = k.panel(gap = 8)
        k.poner(p, k.rotulo("SUS OBJETIVOS"))
        lineas.forEach { (r, t, c) ->
            val f = k.columna(2)
            k.poner(f, k.rotulo(r, Hud.TENUE, 9.5f)); k.poner(f, k.texto(t, c, 12.5f))
            k.poner(p, f)
        }
        k.poner(col, p)
    }

    /** Lo que tiene: su equipo ranura por ranura contra su build, las pociones y la munición (para cuánto alcanzan), zeny y botín por vender. */
    private fun bloqueTiene(col: LinearLayout, x: Personaje) {
        val d = Registro.datos
        val p = k.panel(gap = 6)
        k.poner(p, k.rotulo("LO QUE TIENE"))
        val plan = Autopiloto.planesEquipo[x.nombre]?.build
        if (plan != null) {
            k.poner(p, k.texto("Equipo de su build (fase ${plan.fase.nombre}): " + if (plan.faltan == 0) "completo" else "faltan ${plan.faltan} piezas", if (plan.faltan == 0) Hud.CIAN else Hud.AMBAR, 12.5f))
            plan.lineas.forEach { l ->
                val (marca, color) = when (l.estado) {
                    roidle.nucleo.EquipoDeBuild.Estado.PUESTO, roidle.nucleo.EquipoDeBuild.Estado.SE_QUEDA, roidle.nucleo.EquipoDeBuild.Estado.LO_DECIDE_EL_ARMA -> "✓" to Hud.CIAN
                    roidle.nucleo.EquipoDeBuild.Estado.EN_MOCHILA, roidle.nucleo.EquipoDeBuild.Estado.COMPRAR, roidle.nucleo.EquipoDeBuild.Estado.PREPARAR -> "→" to Hud.AMBAR
                    else -> "○" to Hud.TENUE
                }
                val f = k.fila(8).apply { gravity = Gravity.TOP }
                k.poner(f, k.texto(marca, color, 12.5f, Hud.monoNegrita()), k.dp(14))
                k.poner(f, k.rotulo(l.ranura.nombre, Hud.TENUE, 9.5f), k.dp(92))
                k.poner(f, k.texto(l.texto, if (color == Hud.TENUE) Hud.TENUE else Hud.TINTA, 12f), peso = 1f)
                k.poner(p, f)
            }
            k.poner(p, k.rotulo("✓ PUESTO (O UNO MEJOR, COMO EL DEL EDEN) · → SE LO PONE O LO COMPRA SOLO · ○ PENDIENTE (CAE DE MONSTRUOS O PIDE NIVEL)", Hud.APAGADO, 9f))
        } else {
            val puestos = x.mochila.filter { it.equipado }
            if (puestos.isEmpty()) k.poner(p, k.texto(if (x.mochila.isEmpty()) "Equipo: esperando la mochila." else "Sin equipo puesto.", Hud.TENUE, 12f))
            puestos.sortedByDescending { it.puesto }.forEach { o ->
                val nombre = d.objeto(o.itemId)?.nombre ?: "Objeto #${o.itemId}"
                val cartas = o.cartas.count { it > 0 }
                k.poner(p, k.texto((if (o.refino > 0) "+${o.refino} " else "") + nombre + (if (cartas > 0) " · $cartas carta${if (cartas == 1) "" else "s"}" else ""), Hud.TINTA, 12f))
            }
            if (x.build == null) k.poner(p, k.texto("Elige su build para ver qué le falta por ranura.", Hud.TENUE, 11.5f))
        }
        k.poner(p, View(this).apply { setBackgroundColor(Hud.LINEA) }, alto = k.dp(1))
        val pociones = x.pocionesHp()
        val horas = x.horasDePociones()
        k.poner(p, k.texto("Pociones de HP: $pociones" + when {
            horas != null -> " · alcanzan para ~${tiempoCorto(horas)}"
            x.mochila.isEmpty() -> ""
            else -> " · casi no gasta aquí"
        }, if (horas != null && horas < 0.4) Hud.AMBAR else Hud.TINTA, 12.5f))
        ServicioCaza.estadoMunicion().firstOrNull { it.first.equals(x.quien, true) }?.let { k.poner(p, k.texto("Munición: ${it.second}", Hud.TINTA, 12.5f)) }
        val z = x.parametro("Zeny")
        val vendibles = x.mochila.filter { !it.equipado && x.sePuedeVender(it) }
        val valor = vendibles.sumOf { (d.objeto(it.itemId)?.ventaNpc ?: 0).toLong() * it.cantidad }
        k.poner(p, k.texto("Zeny: " + (z?.let { miles(it) + (x.zenyInicial?.let { i -> if (it != i) " (%+,d en la sesión)".format(it - i) else "" } ?: "") } ?: "—") +
            " · por vender ≈ ${miles(valor)} z (${vendibles.sumOf { it.cantidad }} objetos)", Hud.TINTA, 12.5f))
        k.poner(col, p)
    }

    /** El panel «Progresión» (v1.185): lo siguiente de cada parte del progreso del personaje y qué lo frena. */
    private fun bloqueProgresion(col: LinearLayout, x: Personaje) {
        val lineas = try { Registro.progresion(x) } catch (e: Exception) { return }
        if (lineas.isEmpty()) return
        val p = k.panel(gap = 6)
        k.poner(p, k.rotulo("PROGRESIÓN · LO QUE SIGUE Y QUÉ LO FRENA"))
        lineas.forEach { (que, texto) ->
            val sb = SpannableStringBuilder("${que.uppercase()}  ")
            sb.setSpan(ForegroundColorSpan(Hud.CIAN), 0, sb.length, 0)
            sb.append(texto)
            k.poner(p, k.texto(sb, Hud.TINTA, 12.5f))
        }
        k.poner(col, p)
    }

    /** Su build: la fase de ahora con los atributos que pide (cuánto lleva) y la habilidad que sigue. */
    private fun bloqueBuild(col: LinearLayout, x: Personaje) {
        val b = x.build
        val p = k.panel(gap = 6)
        val f = k.fila()
        k.poner(f, k.rotulo("SU BUILD"), peso = 1f)
        val sinAPropósito = b == null && x.sinBuildPorTi(this)
        k.poner(f, k.rotulo(if (sinAPropósito) "NO SIGUE BUILD" else if (b == null) "SIN ELEGIR" else if (x.buildPorTi(this)) "ELEGIDA POR TI" else "ELEGIDA POR LA APP", if (b == null && !sinAPropósito) Hud.AMBAR else Hud.TENUE, 10f), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, f)
        if (b == null) {
            k.poner(p, k.texto(if (sinAPropósito) "Elegiste que no siga build: repartes tú los puntos y el cambio de clase no se hace solo."
                else "Sin build: elígela en BOT (sin ella no reparte puntos ni cambia de clase).", if (sinAPropósito) Hud.TENUE else Hud.AMBAR, 12.5f))
            k.poner(col, p); return
        }
        k.poner(p, k.texto(b.nombre, Hud.TINTA, 14f, Hud.titulo()))
        val nivel = x.nivel?.toInt() ?: 1
        val atr = when (x) { is PersonajeAcompanante -> x.a.atributos; else -> Registro.atributos }
        b.fase(nivel)?.let { fa ->
            val obj = fa.objetivo.lista(); val act = atr?.lista()
            val tira = k.fila(4)
            roidle.nucleo.Atributos.NOMBRES.indices.forEach { i ->
                val llego = act != null && act[i] >= obj[i]
                k.poner(tira, k.miniDato(roidle.nucleo.Atributos.NOMBRES[i], "${act?.get(i)?.let { "$it/" } ?: ""}${obj[i]}", if (llego) Hud.CIAN else Hud.TINTA).apply { setBackgroundColor(Hud.FONDO) }, peso = 1f)
            }
            k.poner(p, k.rotulo("ATRIBUTOS · TIENE/OBJETIVO HASTA NV ${fa.hasta}", Hud.TENUE, 9.5f)); k.poner(p, tira)
        }
        roidle.nucleo.SeguirBuild.siguienteHabilidad(b, x.skills.associate { it.id to it.nivel })?.let { sig ->
            k.poner(p, k.texto("Habilidad que sigue: ${sig.nombre} (hasta Nv ${sig.nivel}, tiene ${x.skills.firstOrNull { it.id == sig.id }?.nivel ?: 0})", Hud.TENUE, 12f))
        }
        if (x.puntosAtributo + x.puntosHabilidad > 0) k.poner(p, k.rotulo("LIBRES: ${x.puntosAtributo} ATRIB · ${x.puntosHabilidad} HAB · SE REPARTEN SOLOS", Hud.TENUE, 9.5f))
        k.poner(col, p)
    }

    /** Lo técnico del combate (impactos, golpes, SP) de cada personaje: vive en el Registro, con «Ver técnico». */
    private fun armarObservados(col: LinearLayout) {
        if (Registro.activo && ServicioCaza.ranurasIndividuales == null)
            panelObservado(col, Registro.resumenObservado(), Registro.telemetria.ultimo(), Autopiloto.build, Registro.luchador()?.armaTipo, false, Registro.parametro("SP"), Registro.parametro("SP máximo"), Registro.nombrePersonaje)
        Acompanantes.conectados().forEach { a ->
            panelObservado(col, a.resumenObservado(), a.telemetria.ultimo(), a.build, a.luchador(Registro.datos)?.armaTipo, a.esApoyoPuro(), a.parametro("SP"), a.parametro("SP máximo"), a.quien())
        }
    }

    private fun armarEstadoAcompanante(col: LinearLayout, a: Acompanante) {
        val d = Registro.datos
        val x = PersonajeAcompanante(a)
        val cazando = a.paso == Paso.CAZANDO
        val min = if (a.conectadoDesde > 0) (System.currentTimeMillis() - a.conectadoDesde) / 60000 else 0
        val per = k.fila(14)
        val anillos = Anillos(this).apply {
            hp = a.hp?.toInt() ?: 0; hpMax = a.hpMax?.toInt()?.coerceAtLeast(1) ?: 1
            spMax = a.spMax().coerceAtLeast(1); sp = (a.parametro("SP")?.toInt() ?: 0).coerceIn(0,spMax)
            contentDescription = "HP $hp de $hpMax"
        }
        k.poner(per, anillos, k.dp(112), k.dp(112))
        val dp = k.columna(4)
        k.poner(dp, k.titulo(a.nombre.ifBlank { "Acompañante" }, 24f))
        if (a.avisoEntrada.isNotBlank()) k.poner(dp, k.texto(a.avisoEntrada, Hud.AMBAR, 12f))
        val nb = a.nivel; val nc = a.parametro("Nivel de clase")
        k.poner(dp, k.rotulo(listOfNotNull(a.claseId?.let { Registro.claseNombre(it) }, nb?.let { "NV $it" + (nc?.let { c -> " / $c" } ?: "") + (a.nivelInicial?.let { i -> if (it > i) " (+${it - i})" else "" } ?: "") }).joinToString(" · "), Hud.TENUE, 11.5f))
        ponerProgresoExp(dp, nb, nc, a::parametro, x)
        val peso = a.parametro("Peso"); val pesoMax = a.parametro("Peso máximo")
        if (peso != null && pesoMax != null && pesoMax > 0) {
            val f = peso.toFloat() / pesoMax
            val l = k.fila(); k.poner(l, k.rotulo("PESO", Hud.TENUE, 10f), peso = 1f); k.poner(l, k.rotulo("${(f * 100).toInt()}%", if (f >= 0.7f) Hud.AMBAR else Hud.TINTA, 10f), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(dp, l); k.poner(dp, k.barra(f, if (f >= 0.7f) Hud.AMBAR else Hud.CIAN))
        }
        a.parametro("Zeny")?.let { z ->
            val l = k.fila(); k.poner(l, k.rotulo("ZENY", Hud.TENUE, 10f), peso = 1f)
            k.poner(l, k.texto(miles(z) + (a.zenyInicial?.let { i -> if (z != i) " (%+,d)".format(z - i) else "" } ?: ""), Hud.TINTA, 13f, Hud.monoNegrita()), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(dp, l)
        }
        if (a.puntosAtributo + a.puntosHabilidad > 0) k.poner(dp, k.rotulo("LIBRES: ${a.puntosAtributo} ATRIB · ${a.puntosHabilidad} HAB", Hud.AMBAR, 10f))
        k.poner(per, dp, peso = 1f)
        k.poner(col, per)
        bloqueAvisos(col, x)

        // Su bot.
        val b = a.bot
        val p = k.panel(corte = true, pad = 14, gap = 10)
        val cab = k.fila()
        k.poner(cab, k.rotulo("BOT // ${if (cazando) "$min MIN CONECTADO" else a.paso.texto.uppercase()}"), peso = 1f)
        val enCaza = a.botLigado == true
        k.poner(cab, k.rotulo(if (!cazando) "SIN MAPA" else if (enCaza) "EN CAZA" else "APAGADO", if (enCaza) Hud.CIAN else Hud.AMBAR), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, cab)
        val frase = if (cazando) (b?.frase() ?: "Leyendo el bot…") else (a.motivo.ifBlank { a.paso.texto })
        k.poner(p, k.texto(frase.uppercase(), Hud.TINTA, 22f, Hud.titulo()))
        val mapa = listOfNotNull(a.mapa.ifBlank { null }?.let { d.mapas[it]?.nombre ?: it }, b?.mapaNombre).distinct().joinToString(" · ")
        if (mapa.isNotEmpty()) k.poner(p, k.rotulo(mapa, Hud.TENUE, 11.5f))
        a.rol?.let { k.poner(p, k.rotulo("ROL: ${it.rol.texto.uppercase()}", Hud.CIAN, 11f)) }
        a.config?.let { cfg -> k.poner(p, k.rotulo("RECOGE OBJETOS DEL SUELO: " + (if (roidle.nucleo.EditarConfig.recogerDe(cfg).first) "SÍ" else "NO"), Hud.TENUE, 10.5f)) }
        k.poner(col, p)
        bloqueObjetivos(col, x)

        // Telemetría: lo real y lo calculado.
        val yo = a.luchador(d)
        val apoyoPuro = a.esApoyoPuro()
        val r = if (apoyoPuro) null else a.rendimiento(d)
        // La misma regla que el resumen del grupo (real desde los 10 min): antes eran 3 min aquí y 10 allá.
        val expReal = x.expHora()?.takeIf { it.second }?.first
        val g1 = k.fila(8); val g2 = k.fila(8)
        k.poner(g1, k.dato("EXP/H", if (expReal != null || r != null) miles(expReal ?: r?.expHora ?: 0.0) else "—", if (expReal != null) "real" else if (apoyoPuro) "solo apoyo" else if (r != null) "calculado" else "—",
            colorSub = if (expReal != null) Hud.CIAN else Hud.TENUE), peso = 1f)
        k.poner(g1, k.dato("ABATES", a.abatesSesion?.let { miles(it.toDouble()) } ?: "—", if (apoyoPuro) "solo apoyo" else r?.let { "calc. ${miles(it.abatesHora)}/h" }), peso = 1f)
        val lb = a.botin.lineas(d)
        k.poner(g2, k.dato("ZENY/H", r?.let { miles(it.zenyHora) } ?: "—", if (apoyoPuro) "solo apoyo" else "calculado"), peso = 1f)
        k.poner(g2, k.dato("BOTÍN", "${miles(lb.sumOf { it.total })} z", "${lb.sumOf { it.cantidad }} objetos", colorSub = Hud.AMBAR), peso = 1f)
        k.poner(col, g1); k.poner(col, g2)
        bloqueTiene(col, x)
        bloqueBuild(col, x)
        bloqueProgresion(col, x)

        if (cazando) {
            val acc = k.fila(8)
            // La pausa se guarda solo si la orden llegó a su sesión (si no está conectado, no queda una pausa escondida).
            k.poner(acc, if (enCaza) k.boton("Apagar su bot", alto = 52) { if (!ServicioCaza.ordenAcompanante(a.ranura) { it.pausadoPorTi = true; it.apagarBot(); Preferencias.guardarPausado(applicationContext, a.nombre, true) }) toast("No está conectado.") }
                else k.boton("Encender su bot", alto = 52) { if (!ServicioCaza.ordenAcompanante(a.ranura) { it.pausadoPorTi = false; it.encenderBot(); Preferencias.guardarPausado(applicationContext, a.nombre, false) }) toast("No está conectado.") }, peso = 1f)
            k.poner(acc, k.botonLinea("Su config", alto = 52) { mostrar(Pestana.BOT) }, peso = 1f)
            k.poner(col, acc)
        }

        if (lb.isNotEmpty()) {
            val bp = k.panel(gap = 6)
            val l = k.fila(); k.poner(l, k.rotulo("SU BOTÍN DE LA SESIÓN"), peso = 1f); k.poner(l, k.rotulo("PRECIO AL NPC"), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(bp, l)
            lb.take(12).forEach { x ->
                val f = k.fila()
                k.poner(f, k.texto("${x.nombre} ×${x.cantidad}", Hud.TINTA, 13.5f), peso = 1f)
                k.poner(f, k.texto(if (x.precio > 0) "${miles(x.total)} z" else "—", if (x.precio > 0) Hud.TINTA else Hud.APAGADO, 13f, Hud.mono()), ViewGroup.LayoutParams.WRAP_CONTENT)
                k.poner(bp, f)
            }
            k.poner(col, bp)
        }

        // Sus habilidades y qué hace cada una en el bot.
        val aprendidas = a.skills.filter { it.nivel > 0 && it.id != 1 }
        if (aprendidas.isNotEmpty()) {
            val hp = k.panel(gap = 4)
            k.poner(hp, k.rotulo("SUS HABILIDADES Y QUÉ HACE EL BOT CON ELLAS"))
            val enApoyo = a.config?.optJSONObject("suporte")?.optJSONArray("lista")?.let { l -> (0 until l.length()).mapNotNull { l.optJSONObject(it)?.optInt("skillId") }.toSet() } ?: emptySet()
            val enAtaque = a.config?.let { roidle.nucleo.EditarConfig.skillsDe(it).toSet() } ?: emptySet()
            val arma = a.luchador(d)?.armaTipo
            val mano = a.mochila.firstOrNull { it.equipado && it.puesto and 0x02L != 0L }
            if (arma != null) k.poner(hp, k.texto("Arma: " + (mano?.let { d.objeto(it.itemId)?.nombre ?: "Objeto #${it.itemId}" } ?: if (a.mochila.isEmpty()) "inventario pendiente" else "sin arma reconocida") + " · $arma", Hud.TENUE, 12f))
            val pasivas = setOf(2, 3, 22, 23, 48, 55, 65, 105, 107, 134, 259, 4, 9, 39, 36, 37, 38)
            aprendidas.sortedBy { it.nombre }.forEach { h ->
                val que = when {
                    h.id in enApoyo -> "en su bot: apoyo" to Hud.CIAN
                    h.id in enAtaque -> "en su bot: ataque" to Hud.CIAN
                    h.id in roidle.nucleo.ReglasHabilidades.canciones -> when {
                        arma == null || a.mochila.isEmpty() -> "pendiente de inventario" to Hud.AMBAR
                        arma == "Unknown" -> "arma fuera del catálogo" to Hud.AMBAR
                        !roidle.nucleo.ReglasHabilidades.compatibleArma(h.id, arma) -> "requiere instrumento compatible" to Hud.AMBAR
                        h.suporte != "buff" -> "buff no anunciado por el juego" to Hud.AMBAR
                        !a.soloApoyo && a.rol == null -> "rol pendiente" to Hud.AMBAR
                        else -> "buff pendiente de configurar" to Hud.AMBAR
                    }
                    // Lo que está fuera del bot a propósito lleva su porqué, para que no parezca un olvido.
                    roidle.nucleo.CatalogoDeApoyo.porQueNoVa(h.id) != null -> roidle.nucleo.CatalogoDeApoyo.porQueNoVa(h.id)!! to Hud.TENUE
                    h.id in pasivas || h.id in d.pasivas -> "pasiva: funciona siempre, sin configurar" to Hud.TENUE
                    h.suporte.isNotBlank() -> "apoyo (${h.suporte}) no configurado" to Hud.AMBAR
                    h.sirveParaAtacar -> "de ataque; no conviene en este mapa" to Hud.TENUE
                    else -> "sin uso en el bot" to Hud.APAGADO
                }
                val f = k.fila(8)
                k.poner(f, k.texto("${h.nombre} Nv ${h.nivel}", Hud.TINTA, 12.5f), 0, peso = 1f)
                k.poner(f, k.texto(que.first, que.second, 11f), ViewGroup.LayoutParams.WRAP_CONTENT)
                k.poner(hp, f)
            }
            // La que sigue según su build.
            a.build?.let { b ->
                val niveles = a.skills.associate { it.id to it.nivel }
                roidle.nucleo.SeguirBuild.siguienteHabilidad(b, niveles)?.let { sig ->
                    k.poner(hp, k.texto("Siguiente en su build: ${sig.nombre} (hasta Nv ${sig.nivel}, tiene ${niveles[sig.id] ?: 0})", Hud.TENUE, 11.5f))
                }
            }
            k.poner(col, hp)
        }

        val lineas = Registro.lineasCon("[${a.nombre.ifBlank { "acompañante" }}]", 10)
        if (lineas.isNotEmpty()) {
            val lp = k.panel(gap = 4)
            k.poner(lp, k.rotulo("LO ÚLTIMO DE ${a.nombre.uppercase()}"))
            lineas.forEach { k.poner(lp, k.texto(it.replace("[${a.nombre}] ", ""), Hud.TENUE, 11.5f, Hud.mono())) }
            k.poner(col, lp)
        }
    }

    private fun armarEstado(col: LinearLayout) {
        firmaEstadoPintada = firmaEstado()
        val activo = Registro.activo
        val cazando = Registro.paso == Paso.CAZANDO
        val min = if (Registro.conectadoDesde > 0) (System.currentTimeMillis() - Registro.conectadoDesde) / 60000 else 0
        val seleccion = ServicioCaza.ranurasIndividuales
        if (activo && seleccion != null) {
            usuario = null; contrasena = null; personaje = null
            cabecera(col, "LÍDER EN EL NAVEGADOR", "Acompañantes")
            panelAMano(col)
            val ranuras = seleccion.sorted()
            if (ranuras.isNotEmpty()) {
                val presentes = ranuras.mapNotNull { Acompanantes.de(it) }
                vistaEstado = if (presentes.isEmpty()) 0 else vistaEstado.coerceIn(presentes.indices)
                if (presentes.size > 1) armarResumenGrupo(col, presentes.map { PersonajeAcompanante(it) })
                val a = presentes.getOrNull(vistaEstado)
                if (a == null) vacio(col, "Conectando…") else {
                    k.poner(col, k.texto(a.resumen(), Hud.TENUE, 13f))
                    armarEstadoAcompanante(col, a)
                    k.poner(col, k.botonLinea("Jugar a mano: ${a.quien()}", alto = 48) { jugarAMano(a.quien(), a.ranura) })
                }
            }
            k.poner(col, k.botonLinea("Desconectar acompañantes", alto = 48) { conectar() })
            return
        }
        val linea = k.fila()
        k.poner(linea, k.rotulo("RO·IDLE // ${if (cazando) "ENLACE ACTIVO" else Registro.paso.texto}", Hud.TENUE, 11f), peso = 1f)
        k.poner(linea, k.rotulo(if (cazando) "● $min MIN" else "v${BuildConfigLite.version}", if (cazando) Hud.CIAN else Hud.APAGADO, 11f), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(col, linea)

        if (!activo) {
            val p = k.panel(corte = true, pad = 14, gap = 10)
            k.poner(p, k.rotulo("ACCESO A LA CUENTA"))
            val c = Credenciales.leer(this)
            usuario = k.campo("Usuario del juego", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, c.usuario)
            contrasena = k.campo("Contraseña", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, c.contrasena)
            personaje = k.campo("Personaje: nombre o ranura (vacío = el primero)", InputType.TYPE_CLASS_TEXT, c.personaje)
            listOf(usuario!!, contrasena!!, personaje!!).forEach { k.poner(p, it, alto = k.dp(52)) }
            k.poner(p, k.boton("Conectar", alto = 52) { conectar() })
            val cuentas = Credenciales.acompanantes(this)
            if (cuentas.isNotEmpty()) {
                k.poner(p, k.botonLinea("Conectar acompañantes · líder en navegador", alto = 48) { elegirAcompanantes(cuentas) })
            }
            if (Registro.motivoDeParada.isNotEmpty()) k.poner(p, k.rotulo("DETENIDA: ${Registro.motivoDeParada}", Hud.ROJO_SUAVE, 11f))
            ServicioCaza.aMano(this).takeUnless { it.nadie }?.let { m ->
                val nombres = listOfNotNull(m.principal.ifBlank { null }) + m.acompanantes.sorted().map { r -> Credenciales.leerAcompanante(this, r).personaje.ifBlank { "Cuenta ${r + 1}" } }
                k.poner(p, k.texto("A mano en el navegador: ${nombres.joinToString(", ")}. Al tocar «Conectar», la app los retoma a todos.", Hud.AMBAR, 12.5f))
            }
            k.poner(p, k.texto("La app mantiene la conexión con la pantalla apagada; el bot del juego caza en el servidor mientras esté conectada.", Hud.TENUE, 12.5f))
            k.poner(col, p)
            return
        }
        usuario = null; contrasena = null; personaje = null

        // Con acompañantes conectados: el resumen del grupo arriba y, debajo, la ficha del que toques (ninguno se desconecta).
        val conectados = Acompanantes.conectados()
        if (conectados.isNotEmpty()) {
            if (vistaEstado > conectados.size) vistaEstado = 0
            panelAMano(col)
            armarResumenGrupo(col, listOf<Personaje>(PersonajePrincipal(this)) + conectados.map { PersonajeAcompanante(it) })
            if (vistaEstado >= 1) {
                val a = conectados[vistaEstado - 1]
                armarEstadoAcompanante(col, a)
                k.poner(col, k.botonLinea("Jugar a mano: ${a.quien()}", alto = 48) { jugarAMano(a.quien(), a.ranura) })
                return
            }
        } else { vistaEstado = 0; panelAMano(col) }

        // Personaje: anillos de HP/SP y datos
        val x = PersonajePrincipal(this)
        val fichaNombre = Registro.ficha.substringBefore(" · ").ifBlank { "Personaje" }
        val per = k.fila(14)
        val anillos = Anillos(this).apply {
            hp = Registro.parametro("HP")?.toInt() ?: 0; hpMax = Registro.parametro("HP máximo")?.toInt() ?: 1
            spMax = (Registro.parametro("SP máximo")?.toInt() ?: 1).coerceAtLeast(1); sp = (Registro.parametro("SP")?.toInt() ?: 0).coerceIn(0,spMax)
            contentDescription = "HP $hp de $hpMax"
        }
        k.poner(per, anillos, k.dp(112), k.dp(112))
        val datosPer = k.columna(4)
        k.poner(datosPer, k.titulo(fichaNombre, 24f))
        val nb = Registro.parametro("Nivel base"); val nc = Registro.parametro("Nivel de clase")
        k.poner(datosPer, k.rotulo(listOfNotNull(Registro.claseNombre(), nb?.let { "NV $it" + (nc?.let { c -> " / $c" } ?: "") + (Registro.nivelInicial?.let { i -> if (it > i) " (+${it - i})" else "" } ?: "") }).joinToString(" · "), Hud.TENUE, 11.5f))
        ponerProgresoExp(datosPer, nb, nc, Registro::parametro, x)
        val peso = Registro.parametro("Peso"); val pesoMax = Registro.parametro("Peso máximo")
        if (peso != null && pesoMax != null && pesoMax > 0) {
            val f = (peso.toFloat() / pesoMax)
            val l = k.fila(); k.poner(l, k.rotulo("PESO", Hud.TENUE, 10f), peso = 1f); k.poner(l, k.rotulo("${(f * 100).toInt()}%", if (f >= 0.7f) Hud.AMBAR else Hud.TINTA, 10f), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(datosPer, l); k.poner(datosPer, k.barra(f, if (f >= 0.7f) Hud.AMBAR else Hud.CIAN))
        }
        Registro.parametro("Zeny")?.let { z ->
            val l = k.fila(); k.poner(l, k.rotulo("ZENY", Hud.TENUE, 10f), peso = 1f); k.poner(l, k.texto(miles(z), Hud.TINTA, 13f, Hud.monoNegrita()), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(datosPer, l)
        }
        val libres = Registro.puntosAtributo + Registro.puntosHabilidad
        if (libres > 0) k.poner(datosPer, k.rotulo("LIBRES: ${Registro.puntosAtributo} ATRIB · ${Registro.puntosHabilidad} HAB", Hud.AMBAR, 10f))
        k.poner(per, datosPer, peso = 1f)
        k.poner(col, per)
        bloqueAvisos(col, x)

        // El bot
        val b = Registro.bot
        val r = Registro.rendimientoActual()
        val p = k.panel(corte = true, pad = 14, gap = 10)
        val cab = k.fila()
        k.poner(cab, k.rotulo("BOT // OBJETIVO"), peso = 1f)
        val enCaza = b?.ligado == true
        k.poner(cab, k.rotulo(if (!cazando) "SIN MAPA" else if (enCaza) "EN CAZA" else "APAGADO", if (enCaza) Hud.CIAN else Hud.AMBAR), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, cab)
        val frase = if (cazando) (b?.frase() ?: "Leyendo el bot…") else Registro.paso.texto
        val primera = frase.substringBefore(' ').uppercase()
        val resto = frase.substringAfter(' ', "").uppercase()
        val sb = SpannableStringBuilder(primera)
        if (resto.isNotEmpty()) { sb.append("\n"); val i = sb.length; sb.append(resto); sb.setSpan(ForegroundColorSpan(Hud.CIAN), i, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        k.poner(p, k.texto(sb, Hud.TINTA, 26f, Hud.titulo()))
        val mapa = listOfNotNull(Registro.mapaActual.ifBlank { null }, b?.mapaNombre).distinct().joinToString(" · ")
        if (Registro.pilotoTexto.isNotBlank()) k.poner(p, k.rotulo("MISIÓN · ${Registro.pilotoTexto}", Hud.CIAN, 11f))
        if (Registro.paseTexto.isNotBlank() && (Preferencias.paseActivo(this) || Preferencias.farmearCartas(this)))
            k.poner(p, k.rotulo("${if (Registro.objetivoDeCarta) "CARTAS" else "PASE"} · ${Registro.paseTexto}", Hud.CIAN, 11f))
        if (mapa.isNotEmpty()) {
            // La gente con la que compite: la de su canal (la que vio al elegirlo o la parte que suele tocar) y la de todo el mapa.
            val gente = Registro.catalogo?.jugadores?.get(Registro.mapaActual)
            val canal = Registro.mapaActual.ifBlank { null }?.let { Autopiloto.jugadores(it) }
            k.poner(p, k.rotulo(mapa + (gente?.let { " · ${canal?.let { c -> "~$c EN TU CANAL, " } ?: ""}$it EN EL MAPA" } ?: ""), Hud.TENUE, 11.5f))
        }
        if (r != null) {
            val l = k.fila(); k.poner(l, k.rotulo("RIESGO"), peso = 1f); k.poner(l, k.rotulo(textoRiesgo(r.riesgo), colorRiesgo(r.riesgo)), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(p, l)
            val llenos = when (r.riesgo) { Riesgo.SEGURO -> 2; Riesgo.POCIONES -> 4; Riesgo.ARRIESGADO -> 7; Riesgo.MORTAL -> 10 }
            k.poner(p, k.medidor(10, color = { i -> if (i >= llenos) null else if (i < 3) Hud.CIAN else if (i < 7) Hud.AMBAR else Hud.ROJO }))
            r.notas.take(2).forEach { k.poner(p, k.texto(it, Hud.ROJO_SUAVE, 12.5f)) }
        }
        k.poner(col, p)
        bloqueObjetivos(col, x)

        // Telemetría
        val real = Registro.abatesHoraReal
        val g1 = k.fila(8); val g2 = k.fila(8)
        k.poner(g1, k.dato("ABATES/H", miles(real ?: r?.abatesHora ?: 0.0),
            if (real != null) "calc. ${miles(Registro.abatesHoraCalculado ?: 0.0)} · ×${"%.2f".format(Registro.calibracion)}" else if (r != null) "calculado" else "—",
            colorSub = if (real != null) Hud.CIAN else Hud.TENUE), peso = 1f)
        val eh = x.expHora()
        k.poner(g1, k.dato("EXP/H", eh?.let { miles(it.first) } ?: "—", if (eh?.second == true) "real · clase ~${miles(x.expClaseHora() ?: 0.0)}" else r?.let { "calculado · clase ${miles(it.expClaseHora)}" },
            colorSub = if (eh?.second == true) Hud.CIAN else Hud.TENUE), peso = 1f)
        val zeny = r?.zenyHora
        k.poner(g2, k.dato("ZENY/H NETO", zeny?.let { (if (it < 0) "−" else "") + miles(Math.abs(it)) } ?: "—",
            r?.let { if (it.costoPocionesHora >= 1) "−${miles(it.costoPocionesHora)} en pociones" else "sin pociones" }, if ((zeny ?: 0.0) < 0) Hud.ROJO else Hud.TINTA), peso = 1f)
        val botin = Registro.lineasBotin()
        k.poner(g2, k.dato("BOTÍN", "${miles(botin.sumOf { it.total })} z", "${botin.sumOf { it.cantidad }} objetos", colorSub = Hud.AMBAR), peso = 1f)
        k.poner(col, g1); k.poner(col, g2)
        bloqueTiene(col, x)
        bloqueBuild(col, x)
        bloqueProgresion(col, x)

        // Acciones
        if (cazando) {
            val acc = k.fila(8)
            k.poner(acc, if (enCaza) k.boton("Apagar bot", alto = 52) { orden("Apagar") { it.pausadoPorTi = true; it.apagarBot(); Preferencias.guardarPausado(applicationContext, Registro.nombrePersonaje, true) } }
                else k.boton("Encender bot", alto = 52) { orden("Encender") { it.pausadoPorTi = false; it.encenderBot(); Preferencias.guardarPausado(applicationContext, Registro.nombrePersonaje, false) } }, peso = 1f)
            k.poner(acc, k.botonLinea("Cambiar mapa", alto = 52) { mostrar(Pestana.CAZAR) }, peso = 1f)
            k.poner(col, acc)
            val nombreP = Registro.nombrePersonaje.ifBlank { Registro.ficha.substringBefore(" · ") }.ifBlank { "tu principal" }
            k.poner(col, k.botonLinea("Jugar a mano: $nombreP", alto = 48) { jugarAMano(nombreP, null) })
            val (pocion, quedan) = Registro.pocionesQuedan()
            val vendibles = Registro.mochila.filter { Registro.sePuedeVender(it) }
            val valor = vendibles.sumOf { (Registro.datos.objeto(it.itemId)?.ventaNpc ?: 0).toLong() * it.cantidad }
            val tp = k.panel(gap = 6)
            val lt = k.fila(); k.poner(lt, k.rotulo("TIENDA · SOLO AL 70 % DE PESO O CON POCAS POCIONES"), peso = 1f)
            // «EN CAMINO» solo si va a la tienda; en una praça o el refinador, dónde está.
            if (Registro.tiendaEnCurso) k.poner(lt, k.rotulo(Registro.mandadoTexto.takeIf { it.isNotBlank() && it != "en la tienda" }?.uppercase() ?: "EN CAMINO", Hud.AMBAR), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(tp, lt)
            k.poner(tp, k.texto("Vendibles: ${vendibles.sumOf { it.cantidad }} objetos ≈ ${miles(valor)} z · ${nombreDe(pocion)}: $quedan", Hud.TINTA, 13f))
            Registro.tiendaDelMandado()?.let { t ->
                Registro.comprasDePociones(t).forEach { cp -> k.poner(tp, k.texto("Comprará hasta ${cp.cantidad} · ${cp.razon}", Hud.TENUE, 12f)) }
            }
            k.poner(tp, k.rotulo("SIN PASAR DEL 68 % DE PESO NI DE LA MITAD DE TU ZENY (CONTANDO LO QUE VENDE EN EL VIAJE)", Hud.APAGADO, 9.5f))
            k.poner(tp, k.rotulo("QUÉ GUARDAR (TOCA PARA CAMBIAR)", Hud.TENUE, 10f))
            val rv = Registro.reglasDeVenta
            fun cambiar(n: Registro.ReglasDeVenta) { Registro.reglasDeVenta = n; Preferencias.guardarReglasDeVenta(this, n); mostrar(Pestana.ESTADO) }
            k.poner(tp, k.envolver(listOf(
                Triple("Cartas", rv.guardarCartas) { cambiar(rv.copy(guardarCartas = !rv.guardarCartas)) },
                Triple("Raros (<1 %)", rv.guardarRaros) { cambiar(rv.copy(guardarRaros = !rv.guardarRaros)) },
                Triple("Mejora de equipo: Eden, forja, refino", rv.guardarRefino) { cambiar(rv.copy(guardarRefino = !rv.guardarRefino)) },
                Triple("Lo que piden misiones", rv.guardarParaMisiones) { cambiar(rv.copy(guardarParaMisiones = !rv.guardarParaMisiones)) },
                Triple("Materiales ≥ ${Registro.PRECIO_VALIOSO} z", rv.guardarValiosos) { cambiar(rv.copy(guardarValiosos = !rv.guardarValiosos)) },
                Triple("Equipo sin build", !rv.venderEquipoSinBuild) { cambiar(rv.copy(venderEquipoSinBuild = !rv.venderEquipoSinBuild)) },
            ).map { (t, guardar, f) -> k.ficha((if (guardar) "✓ " else "✕ ") + t, if (guardar) Hud.CIAN else Hud.LINEA2, if (guardar) Hud.TINTA else Hud.TENUE) { f() } }))
            k.poner(tp, k.rotulo("✓ = LO GUARDA. SIEMPRE GUARDA LO DE BUILDS, LAS POCIONES DEL BOT, MUNICIÓN, GEMAS Y CATALIZADORES, Y LO QUE PIDEN TUS MISIONES ACEPTADAS HASTA ENTREGARLAS. CON LA PROGRESIÓN DE EQUIPO, EL EQUIPO DE TU CLASE", Hud.APAGADO, 9.5f))
            if (!Registro.tiendaEnCurso) k.poner(tp, k.botonLinea("Vender y comprar pociones ahora", Hud.AMBAR, Hud.AMBAR, 46) {
                if (!ServicioCaza.irDeCompras()) aviso("Conéctate primero.") else aviso("Voy a la tienda; lo ves en el Registro.")
            })
            k.poner(col, tp)
        }

        // Botín detallado
        if (botin.isNotEmpty()) {
            val bp = k.panel(gap = 6)
            val l = k.fila(); k.poner(l, k.rotulo("BOTÍN DE LA SESIÓN"), peso = 1f); k.poner(l, k.rotulo("PRECIO AL NPC"), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(bp, l)
            val etiquetados = botin.map { it to etiquetasBotin(it.itemId) }.sortedByDescending { (_, e) -> e.size }
            val especiales = etiquetados.count { it.second.isNotEmpty() }
            if (especiales > 0) k.poner(bp, k.rotulo("$especiales ESPECIALES: CARTAS, EQUIPO DE BUILDS O RAROS", Hud.AMBAR, 10f))
            etiquetados.take(14).forEach { (x, etiquetas) ->
                val c = k.columna(2)
                val f = k.fila()
                val especial = etiquetas.isNotEmpty()
                k.poner(f, k.texto("${x.nombre} ×${x.cantidad}", etiquetas.firstOrNull()?.second ?: Hud.TINTA, 13.5f, if (especial) Hud.titulo() else Hud.medio()), peso = 1f)
                k.poner(f, k.texto(if (x.precio > 0) "${miles(x.total)} z" else "—", if (x.precio > 0) Hud.TINTA else Hud.APAGADO, 13f, Hud.mono()), ViewGroup.LayoutParams.WRAP_CONTENT)
                k.poner(c, f)
                if (especial) k.poner(c, k.rotulo(etiquetas.joinToString(" · ") { it.first }, etiquetas.first().second, 9.5f))
                if (especial) { c.setPadding(k.dp(8), k.dp(6), k.dp(8), k.dp(6)); c.background = Recorte(Hud.FONDO, etiquetas.first().second, 0f, false, false, k.dpf(1f)) }
                k.poner(bp, c)
            }
            if (botin.size > 14) k.poner(bp, k.rotulo("Y ${botin.size - 14} MÁS"))
            k.poner(col, bp)
        }
        k.poner(col, k.botonLinea("Desconectar", Hud.LINEA, Hud.TENUE, 44) { conectar() })
    }

    /** Qué tiene de especial un objeto del botín: carta, de tu build, de alguna build, equipo, raro. El primero da el color. */
    private fun etiquetasBotin(id: Int): List<Pair<String, Int>> {
        val d = Registro.datos
        val o = d.objeto(id)
        val l = ArrayList<Pair<String, Int>>()
        val esCarta = id in 4001..4999 || o?.tipo?.contains("Carta", true) == true
        if (esCarta) l += "CARTA" to Hud.AMBAR
        val tuBuild = Preferencias.build(this, Registro.nombrePersonaje)?.let { b -> d.builds.firstOrNull { it.id == b } }
        when {
            tuBuild != null && (tuBuild.equipo.any { id in it.objetos } || tuBuild.cartas.any { it.id == id }) -> l += "DE TU BUILD" to Hud.CIAN
            id in d.objetosDeBuilds -> l += "EN UNA BUILD" to Hud.CIAN
        }
        if (!esCarta && o?.equipo != null) l += (if (o.equipo!!.grupo == "Weapon") "ARMA" else "EQUIPO") to Hud.AZUL
        val p = d.mejorProbabilidad(id)
        if (!esCarta && p != null && p < 0.01) l += "RARO ${if (p < 0.001) "%.2f".format(p * 100) else "%.1f".format(p * 100)}%" to Hud.AMBAR
        return l
    }

    private fun leerCampos(): Cuenta? {
        val u = usuario ?: return null
        return Cuenta(u.text.toString().trim(), contrasena!!.text.toString(), personaje!!.text.toString().trim())
    }

    private fun elegirAcompanantes(guardadas: List<Pair<Int, Cuenta>>) {
        val principal = Credenciales.leer(this).usuario
        val cuentas = guardadas.filterNot { it.second.usuario.equals(principal, true) }
        if (cuentas.isEmpty()) { aviso("Guarda otra cuenta en BOT › Grupo."); return }
        val etiquetas = cuentas.map { (i, c) -> c.personaje.ifBlank { "Cuenta ${i + 1}" } }.toTypedArray()
        val marcadas = BooleanArray(cuentas.size) { cuentas.size == 1 }
        val selector = android.app.AlertDialog.Builder(this).setTitle("Acompañantes que se conectarán")
            .setMultiChoiceItems(etiquetas, marcadas) { _, i, si -> marcadas[i] = si }
            .setNegativeButton("Cancelar", null).setPositiveButton("Continuar", null).show()
        selector.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val seleccion = cuentas.filterIndexed { i, _ -> marcadas[i] }
            if (seleccion.isEmpty()) { aviso("Selecciona al menos un acompañante."); return@setOnClickListener }
            if (seleccion.distinctBy { it.second.usuario.trim().lowercase() }.size != seleccion.size) {
                aviso("Elige un solo personaje por cuenta."); return@setOnClickListener
            }
            selector.dismiss()
            elegirLiderExterno(seleccion)
        }
    }

    private fun elegirLiderExterno(seleccion: List<Pair<Int, Cuenta>>) {
        val sugerido = Preferencias.grupo(this).lider.ifBlank { personaje?.text?.toString().orEmpty().trim() }
        val campo = k.campo("Nombre del personaje en el navegador", InputType.TYPE_CLASS_TEXT,
            sugerido.takeUnless { it.toIntOrNull() != null }.orEmpty())
        val dialogo = android.app.AlertDialog.Builder(this).setTitle("Líder del grupo")
            .setMessage("Abre tu principal en el navegador y crea tu grupo. Si es público, tus acompañantes entran solos; si es privado o cerrado, invítalos y aceptan (aunque el grupo se llame como sea).")
            .setView(campo).setNegativeButton("Cancelar", null).setPositiveButton("Conectar", null).show()
        dialogo.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val lider = campo.text.toString().trim()
            if (lider.isBlank() || lider.toIntOrNull() != null || seleccion.any { lider.equals(it.second.personaje, true) }) {
                campo.error = "Escribe el nombre del líder que jugarás en el navegador."
            } else {
                dialogo.dismiss()
                pedirPermisos()
                ServicioCaza.olvidarAMano(this)
                Preferencias.guardarModoExterno(this, lider, seleccion.map { it.first }.toSet())
                startForegroundService(Intent(this, ServicioCaza::class.java).setAction(ServicioCaza.ACCION_ACOMPANANTE)
                    .putExtra("ranuras", seleccion.map { it.first }.toIntArray()).putExtra("lider", lider))
                Registro.activo = true
                mostrar(Pestana.ESTADO)
            }
        }
    }

    // ── Jugar a mano en el navegador ─────────────────────────────────────────────────────────────

    private fun abrirJuego() {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(URL_JUEGO))) }
        catch (e: Exception) { aviso("No encontré un navegador para abrir $URL_JUEGO.") }
    }

    /**
     * Confirma y suelta a [nombre] ([ranura] null = la principal) para jugarlo a mano: en la pantalla del juego de la app
     * entra directo a ese personaje con su misma sesión; en el navegador del teléfono hay que entrar con la cuenta.
     */
    private fun jugarAMano(nombre: String, ranura: Int?) {
        val usuario = if (ranura == null) Credenciales.leer(this).usuario else Credenciales.leerAcompanante(this, ranura).usuario
        val demas = if (ranura == null) {
            if (Acompanantes.conectados().isNotEmpty()) "Tus acompañantes siguen con la app y te siguen como líder: los verás a tu lado, apoyando y cazando."
            else "No hay acompañantes conectados: la app se detiene hasta que vuelvas."
        } else "Tu principal y los demás acompañantes siguen con la app."
        android.app.AlertDialog.Builder(this).setTitle("Jugar a mano: $nombre")
            .setMessage("Una cuenta solo puede estar conectada en un lugar: la app suelta a $nombre y no lo reconecta hasta que toques «Volver al automático».\n\n" +
                "Su bot del servidor sigue cazando con lo que le dejó la app (si iba a la tienda o al refinador, queda apagado en la ciudad). Puedes pausarlo, moverte, aceptar misiones o cambiar lo que quieras. $demas\n\n" +
                "«Entrar al juego» abre el juego aquí, entra solo con la cuenta de $nombre, lo elige y te lo muestra ya en el mapa. «En el navegador» abre tu navegador; ahí entras tú con la cuenta ${usuario.ifBlank { "de $nombre" }}.")
            .setNegativeButton("Cancelar", null)
            .setNeutralButton("En el navegador") { _, _ ->
                val ok = if (ranura == null) ServicioCaza.soltarPrincipal() else ServicioCaza.soltarAcompanante(ranura)
                if (!ok) aviso("La app no está conectada; abro el juego igual.")
                abrirJuego()
                mostrar(Pestana.ESTADO)
            }
            .setPositiveButton("Entrar al juego") { _, _ ->
                // La app lo suelta (avisando al servidor) y la pantalla del juego entra sola con su cuenta y lo elige.
                val m = ServicioCaza.aMano(this)
                val loTeniaLaApp = Registro.activo && (if (ranura == null) m.principal.isBlank() else ranura !in m.acompanantes)
                if (ranura == null) ServicioCaza.soltarPrincipal() else ServicioCaza.soltarAcompanante(ranura)
                JuegoActivity.abrir(this, nombre, ranura, recargar = loTeniaLaApp)
                mostrar(Pestana.ESTADO)
            }.show()
    }

    /** Quién está a mano en el navegador, cada uno con su «Volver al automático». */
    private fun panelAMano(col: LinearLayout) {
        val m = ServicioCaza.aMano(this)
        if (m.nadie) return
        val p = k.panel(gap = 8)
        k.poner(p, k.rotulo("A MANO EN EL NAVEGADOR", Hud.AMBAR))
        fun fila(nombre: String, ranura: Int?) {
            val f = k.fila(8)
            k.poner(f, k.texto(nombre, Hud.TINTA, 13.5f), 0, peso = 1f)
            k.poner(f, k.botonLinea("Volver al automático", Hud.CIAN, Hud.CIAN, 44) {
                pedirPermisos()
                ServicioCaza.volverAlAutomatico(this, ranura)
                aviso("La app retoma a $nombre; si sigue abierto en el navegador, el juego lo desconecta allí.")
                mostrar(Pestana.ESTADO)
            }, ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(p, f)
        }
        if (m.principal.isNotBlank()) fila("${m.principal} · principal", null)
        m.acompanantes.sorted().forEach { r ->
            val nombre = Credenciales.leerAcompanante(this, r).personaje.trim().takeUnless { it.isEmpty() || it.toIntOrNull() != null } ?: "Cuenta ${r + 1}"
            fila(nombre, r)
        }
        k.poner(p, k.texto("Mientras está a mano, la app no le cambia mapa, config, compras ni refino. Su bot del servidor sigue cazando hasta que lo pauses en el navegador.", Hud.TENUE, 11.5f))
        k.poner(col, p)
    }

    private fun conectar() {
        if (Registro.activo) {
            startService(Intent(this, ServicioCaza::class.java).setAction(ServicioCaza.ACCION_DETENER))
            return
        }
        val c = leerCampos() ?: return
        if (c.usuario.isEmpty() || c.contrasena.isEmpty()) { aviso("Escribe el usuario y la contraseña del juego."); return }
        Credenciales.guardar(this, c)
        pedirPermisos()
        // Conectar = la app retoma a todos (también a los que estaban a mano en el navegador).
        ServicioCaza.olvidarAMano(this)
        Preferencias.guardarModoExterno(this, "", emptySet())
        startForegroundService(Intent(this, ServicioCaza::class.java))
        Registro.activo = true
        mostrar(Pestana.ESTADO)
    }

    // ── Cazar ───────────────────────────────────────────────────────────────────────────────────

    private fun armarCazar(col: LinearLayout) {
        firmaCazarPintada = firmaCazar()
        val nivel = Registro.parametro("Nivel base")?.toInt() ?: Registro.catalogo?.nivel
        val cat = Registro.catalogo
        // Con el grupo, solo cuentan los mapas donde entran todos: manda el de menor nivel.
        val acceso = nivel?.let { Autopiloto.nivelDeAcceso(it) }
        val abiertos = if (cat != null && acceso != null) cat.mapas.count { it.nivelQueAbre <= acceso && it.monstruos.isNotEmpty() } else 0
        cabecera(col, if (cat != null) "SIMULACIÓN · $abiertos MAPAS ABIERTOS" else "SIMULACIÓN", "Elegir zona de caza")
        if (nivel != null) Autopiloto.elMenorDelGrupo(nivel)?.let { (quien, nv) ->
            k.poner(col, k.texto("Solo mapas donde entra todo el grupo: $quien es nivel $nv y los mapas abren por nivel.", Hud.TENUE, 12f))
        }
        val metas = listOf(Recomendador.Meta.EXP, Recomendador.Meta.ZENY, Recomendador.Meta.OBJETO, Recomendador.Meta.MEJORA)
        k.poner(col, k.segmentos(listOf("EXP", "ZENY", "OBJETO", "MEJORA"), metas.indexOf(meta)) { meta = metas[it]; mapaAbierto = null; mostrar(Pestana.CAZAR) })
        if (meta == Recomendador.Meta.MEJORA) k.poner(col, k.texto("Materiales para mejorar equipo: refino (Elunium, Oridecon y sus minerales, Fracon, Emveretarcon), Eden y forja (piedras elementales, hierro, acero, carbón, fragmentos estelares…). Ordenados por lo que valen al NPC por hora.", Hud.TENUE, 12f))

        val yo = Registro.luchador()
        val pocion = Registro.pocion()
        if (yo != null) {
            val tira = k.fila(4)
            listOf("ATK" to "${yo.atkStatus}+${yo.atkArma + yo.atkRefino}", "HIT" to "${yo.hit}", "ASPD" to "${yo.aspd}", "FLEE" to "${yo.flee}", "HP" to "${yo.hpMax}")
                .forEach { (a, b) -> k.poner(tira, k.miniDato(a, b), peso = 1f) }
            k.poner(col, tira)
            k.poner(col, k.rotulo((if (yo.fuente.startsWith("servidor")) "NÚMEROS DEL SERVIDOR" else "NÚMEROS ESTIMADOS (ATRIBUTOS Y EQUIPO)") +
                " · ${yo.armaTipo} · ${pocion.nombre}" + if (Registro.calibracion != 1.0) " · AJUSTE ×${"%.2f".format(Registro.calibracion)}" else "", Hud.APAGADO, 10f))
        }

        if (meta == Recomendador.Meta.OBJETO) armarBuscador(col)

        if (cat == null || nivel == null) { vacio(col, "El catálogo de mapas lo manda el servidor al conectar. Conéctate en «Estado»."); return }
        if (meta == Recomendador.Meta.OBJETO && objetoElegido == null) return
        // Con acompañantes conectados en el grupo: los mapas se ordenan por lo que rinde el grupo junto.
        val grupoCaza = yo?.let { Autopiloto.miembrosDelGrupo(it) }
        // El cálculo de todos los mapas va en segundo plano (con el grupo pesa); se guarda mientras nada cambie.
        val clave = "${firmaCazarPintada}|$meta|$objetoElegido|$acceso|${grupoCaza?.joinToString { it.nombre + it.yo.nivel + it.tanque }}"
        val listo = cazarCalculado?.takeIf { it.first == clave }?.second
        if (listo == null) {
            if (cazarCalculando != clave) {
                cazarCalculando = clave
                val expRep = Preferencias.grupo(this).expRepartida
                val hab = Registro.habilidades(); val sp = Registro.spMax(); val cal = Registro.calibracion; val obj = objetoElegido; val m = meta
                calculador.execute {
                    val l = try { Recomendador.sugerir(m, nivel, cat, Registro.datos, obj, 10, yo, pocion, cal, hab, sp, grupoCaza, expRep,
                        Registro.config?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() } ?: emptySet(), acceso ?: nivel) } catch (e: Exception) { emptyList() }
                    manejador.post { cazarCalculado = clave to l; if (cazarCalculando == clave) cazarCalculando = null; if (pestana == Pestana.CAZAR) mostrar(Pestana.CAZAR) }
                }
            }
            vacio(col, "Calculando los mapas" + (if (grupoCaza != null) " para el grupo" else "") + "…")
            return
        }
        val lista = listo
        if (grupoCaza != null) k.poner(col, k.rotulo("CALCULADO PARA EL GRUPO: " + grupoCaza.joinToString(" · ") { it.nombre + if (it.tanque) " (tanque)" else "" }, Hud.CIAN, 10.5f))
        if (lista.isEmpty()) { vacio(col, if (meta == Recomendador.Meta.OBJETO) "Ningún mapa que ya tengas abierto lo suelta. Sube de nivel o elige otro objeto." else "No hay mapas abiertos con datos."); return }

        val cab = k.fila(); k.poner(cab, k.rotulo("MAPA"), peso = 1f)
        k.poner(cab, k.rotulo(when (meta) { Recomendador.Meta.EXP -> "EXP/H · RIESGO"; Recomendador.Meta.ZENY -> "ZENY/H · RIESGO"; Recomendador.Meta.OBJETO -> "POR HORA · RIESGO"; Recomendador.Meta.MEJORA -> "MATERIALES Z/H · RIESGO" }), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(col, cab)
        fun valor(s: Recomendador.Sugerencia) = if (meta == Recomendador.Meta.MEJORA) s.valorMateriales else s.grupo?.let { g -> when (meta) { Recomendador.Meta.EXP -> g.expHora.values.sum(); Recomendador.Meta.ZENY -> g.zenyHoraGrupo
                Recomendador.Meta.OBJETO -> s.rendimiento?.let { r -> if (r.abatesHora > 0) r.objetoHora * g.abatesHora / r.abatesHora else 0.0 } ?: 0.0
                Recomendador.Meta.MEJORA -> s.valorMateriales } }
            ?: s.rendimiento?.let { r -> when (meta) { Recomendador.Meta.EXP -> r.expHora; Recomendador.Meta.ZENY -> r.zenyHora; Recomendador.Meta.OBJETO -> r.objetoHora; Recomendador.Meta.MEJORA -> s.valorMateriales } } ?: s.puntaje
        val tope = lista.maxOf { valor(it) }.coerceAtLeast(0.0001)
        lista.forEachIndexed { i, s -> tarjetaMapa(col, i, s, valor(s), tope, cat) }
        k.poner(col, k.texto("Cálculo pre-renovación con tus números: daño por golpe (ATK, tamaño, elemento, DEF y VIT del monstruo), acierto (HIT contra su FLEE), críticos, ASPD, el daño que te hace (su ATK contra tu DEF y FLEE), tu regeneración y las pociones. No cuenta skills ni cartas." +
            if (meta == Recomendador.Meta.ZENY) " En este servidor los monstruos no sueltan zeny: sale de vender el botín al NPC." else "", Hud.APAGADO, 11.5f))
    }

    private fun armarBuscador(col: LinearLayout) {
        val busca = k.campo("Nombre del objeto o carta (español o portugués)", InputType.TYPE_CLASS_TEXT, textoObjeto)
        k.poner(col, busca, alto = k.dp(52))
        val resultados = k.columna(4)
        k.poner(col, resultados)
        fun pintar() {
            resultados.removeAllViews()
            Registro.datos.buscar(textoObjeto, 8).forEach { o ->
                val elegido = o.id == objetoElegido
                val f = k.fila(8).apply {
                    setPadding(k.dp(12), 0, k.dp(12), 0); minimumHeight = k.dp(48)
                    background = Recorte(Hud.PANEL, if (elegido) Hud.CIAN else Hud.LINEA, 0f, false, false, k.dpf(1f))
                    isClickable = true; setOnClickListener { objetoElegido = o.id; mapaAbierto = null; mostrar(Pestana.CAZAR) }
                }
                k.poner(f, k.texto(o.nombre, Hud.TINTA, 14.5f), peso = 1f)
                k.poner(f, k.rotulo(o.tipo, Hud.TENUE, 10f), ViewGroup.LayoutParams.WRAP_CONTENT)
                k.poner(resultados, f)
            }
        }
        busca.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { textoObjeto = s.toString(); objetoElegido = null; pintar() }
        })
        if (objetoElegido == null) pintar()
        objetoElegido?.let { id -> k.poner(col, k.rotulo("BUSCANDO: ${nombreDe(id)}", Hud.CIAN, 11.5f)) }
    }

    private fun tarjetaMapa(col: LinearLayout, i: Int, s: Recomendador.Sugerencia, valor: Double, tope: Double, cat: roidle.nucleo.Catalogo) {
        val r = s.rendimiento
        val abierta = if (mapaAbierto == null) i == 0 else mapaAbierto == s.mapa
        val riesgoColor = (s.grupo?.riesgo ?: r?.riesgo)?.let { colorRiesgo(it) } ?: Hud.CIAN
        val p = k.panel(if (abierta) Hud.CIAN else Hud.LINEA, gap = 8)
        p.isClickable = true; p.setOnClickListener { mapaAbierto = s.mapa; mostrar(Pestana.CAZAR) }
        val f = k.fila(8)
        val nombre = SpannableStringBuilder("%02d ".format(i + 1)).apply { setSpan(ForegroundColorSpan(if (i == 0) Hud.CIAN else Hud.TENUE), 0, length, 0) }.append(s.nombre)
        k.poner(f, k.texto(nombre, Hud.TINTA, if (i == 0) 17f else 16f, Hud.titulo()).apply { maxLines = 2 }, peso = 1f)
        val num = when (meta) {
            Recomendador.Meta.OBJETO -> if (valor >= 10) miles(valor) else "%.1f".format(valor)
            else -> (if (valor < 0) "−" else "") + miles(Math.abs(valor))
        }
        k.poner(f, k.texto(num, if (valor < 0) Hud.ROJO else Hud.TINTA, if (i == 0) 17f else 16f, Hud.monoNegrita()), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, f)
        k.poner(p, k.barra((valor / tope).toFloat(), riesgoColor, 6))
        val linea = k.fila()
        val g = s.grupo
        if (g != null) {
            k.poner(linea, k.rotulo("${miles(g.abatesHora)} AB/H EN GRUPO · ${miles(g.zenyHoraGrupo)} Z/H", Hud.TENUE, 10.5f), peso = 1f)
            k.poner(linea, k.rotulo(textoRiesgo(g.riesgo) + " (TANQUE)", riesgoColor, 10.5f), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(p, linea)
            k.poner(p, k.texto("EXP/h de cada uno: " + g.expHora.entries.joinToString(" · ") { "${it.key} ${miles(it.value)}" } + if (g.repartida) " (repartida con bono)" else " (por daño: más de 15 niveles de diferencia)", Hud.TINTA, 12f))
        } else {
            k.poner(linea, k.rotulo(r?.let { "${miles(it.abatesHora)} AB/H · ${"%.1f".format(it.segPorAbate)} S" + if (meta != Recomendador.Meta.ZENY) " · ${miles(it.zenyHora)} Z/H" else " · ${miles(it.expHora)} EXP/H" } ?: s.detalle, Hud.TENUE, 10.5f), peso = 1f)
            k.poner(linea, k.rotulo(r?.let { textoRiesgo(it.riesgo) + if (it.pocionesHora >= 1) " · ${miles(it.pocionesHora)} POC/H" else "" } ?: s.dificultad, riesgoColor, 10.5f), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(p, linea)
        }
        // Mejora: cuántos de cada material por hora.
        if (meta == Recomendador.Meta.MEJORA && s.materiales.isNotEmpty()) {
            val l = s.materiales.take(if (abierta) 8 else 3)
            k.poner(p, k.texto("Por hora: " + l.joinToString(" · ") { (id, n) -> "${nombreDe(id)} ${if (n >= 10) miles(n) else "%.1f".format(n)}" }, Hud.TINTA, 12.5f))
        }
        r?.estrategia?.let { e ->
            k.poner(p, k.rotulo("ATAQUE: " + (e.habilidad?.takeIf { e.usarHabilidades }?.let { "${it.nombre} NV ${it.nivel} + BÁSICO" } ?: "SOLO BÁSICO"), if (e.usarHabilidades) Hud.AMBAR else Hud.CIAN, 10.5f))
            if (abierta) k.poner(p, k.texto(e.razon, Hud.TENUE, 12.5f))
        }
        if (abierta) {
            r?.peleas?.sortedByDescending { it.segundos }?.take(3)?.forEach { pe ->
                val l = k.fila()
                k.poner(l, k.texto("${pe.monstruo.nombre} · Nv ${pe.monstruo.nivel}", Hud.TINTA, 13f), peso = 1f)
                k.poner(l, k.rotulo("${"%.1f".format(pe.golpes)} GOLPES · ${"%.1f".format(pe.segundos)} S · −${pe.danoRecibido.toInt()} HP", Hud.TENUE, 10f), ViewGroup.LayoutParams.WRAP_CONTENT)
                k.poner(p, l)
            }
            r?.notas?.forEach { k.poner(p, k.texto(it, Hud.ROJO_SUAVE, 12.5f)) }
            val base = Registro.config
            val configNueva: JSONObject?
            if (meta == Recomendador.Meta.OBJETO && objetoElegido != null) {
                val (atacar, ignorar) = Recomendador.quienLoSuelta(cat, s.mapa, objetoElegido!!)
                k.poner(p, k.rotulo("ATACA: " + atacar.joinToString(", ") { it.nombre }.ifBlank { "—" }, Hud.CIAN, 10.5f))
                if (ignorar.isNotEmpty()) k.poner(p, k.rotulo("IGNORA: " + ignorar.joinToString(", ") { it.nombre }, Hud.TENUE, 10.5f))
                configNueva = Registro.configPara(base, ignorar.map { m -> m.id }, r?.estrategia)
            } else {
                val quitar = base?.let { EditarConfig.evitadosDe(it).isNotEmpty() } == true
                configNueva = Registro.configPara(base, if (quitar) emptyList() else null, r?.estrategia)
                if (quitar) k.poner(p, k.rotulo("QUITA TU LISTA DE MONSTRUOS A EVITAR: CAZA TODOS", Hud.TENUE, 10f))
            }
            k.poner(p, k.boton(if (i == 0) "Desplegar bot aquí" else "Ir y cazar aquí") {
                Registro.objetoBuscado = if (meta == Recomendador.Meta.OBJETO) objetoElegido else null
                orden("Viajar a ${s.nombre}") { Autopiloto.marcarViajeManual(); it.viajarYCazar(s.mapa, configNueva) }
                mostrar(Pestana.ESTADO)
            })
        }
        k.poner(col, p)
    }

    // ── Equipo ──────────────────────────────────────────────────────────────────────────────────

    private fun armarEquipo(col: LinearLayout) {
        firmaEquipoPintada = firmaEquipo()
        val puesto = Registro.mochila.filter { it.equipado }.sortedBy { roidle.nucleo.Ranura.orden(it.puesto) }
        cabecera(col, if (vistaEquipo == 0) "EQUIPO PUESTO · ${puesto.size} PIEZAS" else "EQUIPO Y CARTAS QUE RECOMIENDA CADA BUILD", if (vistaEquipo == 0) "Arsenal" else "Guía de builds")
        k.poner(col, k.botonLinea("Motor matemático · simulador y catálogo", Hud.CIAN, Hud.CIAN, 44) { startActivity(Intent(this, MotorWikiActivity::class.java)) })
        k.poner(col, k.segmentos(listOf("PUESTO", "BUILDS"), vistaEquipo) { vistaEquipo = it; mostrar(Pestana.EQUIPO) })
        if (vistaEquipo == 1) { armarGuiaBuilds(col); return }
        if (puesto.isEmpty()) {
            vacio(col, if (Registro.paso == Paso.CAZANDO) "El servidor manda tu mochila al entrar a un mapa. Si no aparece, viaja a otro mapa o reconecta." else "Conéctate en «Estado»: el servidor manda lo que llevas puesto al entrar al mapa.")
            return
        }
        if (piezaElegida == null) piezaElegida = puesto.firstOrNull { it.puesto and 0x02L != 0L }?.indice
        val tabla = Registro.datos.refino
        puesto.forEach { o ->
            val obj = Registro.datos.objeto(o.itemId)
            val eq = obj?.equipo
            val paso = eq?.let { tabla?.siguiente(it, o.refino) }
            val elegida = piezaElegida == o.indice
            val p = k.panel(if (elegida) Hud.CIAN else Hud.LINEA, gap = 10)
            p.isClickable = true; p.setOnClickListener { piezaElegida = if (elegida) null else o.indice; mostrar(Pestana.EQUIPO) }
            val f = k.fila()
            val izq = k.columna(2)
            k.poner(izq, k.rotulo(roidle.nucleo.Ranura.nombre(o.puesto) + (eq?.takeIf { it.grupo == "Weapon" }?.let { " · NV ${it.nivel}" } ?: "")))
            val nom = SpannableStringBuilder()
            if (o.refino > 0) { nom.append("+${o.refino} "); nom.setSpan(ForegroundColorSpan(Hud.CIAN), 0, nom.length, 0) }
            nom.append(nombreDe(o.itemId))
            k.poner(izq, k.texto(nom, Hud.TINTA, if (elegida) 19f else 16f, Hud.titulo()))
            k.poner(f, izq, peso = 1f)
            val cartas = o.cartas.count { it != 0 }
            val derecha = when {
                eq == null || !eq.refinable -> "NO SE REFINA"
                paso == null -> "+${tabla?.tope ?: 10} MÁXIMO"
                paso.esSeguro -> "+${paso.a} SEGURO"
                else -> "+${paso.a} · ${"%.0f".format(paso.chancePct)}%"
            }
            k.poner(f, k.rotulo(if (elegida && eq != null) "${if (eq.atk > 0) "ATK ${eq.atk}" else "DEF ${eq.def}"}${if (cartas > 0) " · $cartas CARTA${if (cartas > 1) "S" else ""}" else ""}" else derecha,
                if (paso == null) Hud.TENUE else if (paso.esSeguro) Hud.CIAN else Hud.AMBAR), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(p, f)
            // Sus runas (v1.185), con el color de su rareza: así se ve por qué una pieza que cayó le gana a la de tienda.
            if (o.runas.isNotEmpty()) {
                val r = SpannableStringBuilder()
                o.runas.forEachIndexed { i, ru ->
                    if (i > 0) r.append("  ·  ")
                    val desde = r.length
                    r.append("${roidle.nucleo.Runas.texto(ru)} (${roidle.nucleo.Runas.rareza(ru.rareza)})")
                    r.setSpan(ForegroundColorSpan(when (ru.rareza) { 3 -> Hud.AMBAR; 2 -> Hud.AZUL; 1 -> Hud.CIAN; else -> Hud.TENUE }), desde, r.length, 0)
                }
                k.poner(p, k.texto(r, Hud.TENUE, 12f))
            }
            if (elegida && paso != null && eq != null) detallePieza(p, o, eq, paso)
            k.poner(col, p)
        }
    }

    // ── Guía de builds ──────────────────────────────────────────────────────────────────────────

    private fun armarGuiaBuilds(col: LinearLayout) {
        val todas = Registro.datos.builds
        val abierta = buildAbierta?.let { id -> todas.firstOrNull { it.id == id } }
        if (abierta == null) {
            val clase = Registro.clase?.let { roidle.nucleo.SeguirBuild.CLASES[it] }
            val tuyas = roidle.nucleo.SeguirBuild.buildsPara(todas, clase)
            val sigues = Preferencias.build(this, Registro.nombrePersonaje)
            k.poner(col, k.rotulo(if (clase != null && tuyas.size < todas.size) "BUILDS PARA TU CAMINO (${Registro.claseNombre()?.uppercase() ?: clase}) · ${tuyas.size}" else "${todas.size} BUILDS DE LA WIKI", Hud.TENUE, 10.5f))
            (tuyas + (todas - tuyas.toSet())).forEach { b ->
                val p = k.panel(if (b.id == sigues) Hud.CIAN else Hud.LINEA, gap = 4)
                p.isClickable = true; p.setOnClickListener { buildAbierta = b.id; objetoAbierto = null; mostrar(Pestana.EQUIPO) }
                val f = k.fila()
                k.poner(f, k.texto(b.nombre, if (b in tuyas) Hud.TINTA else Hud.TENUE, 15f, Hud.titulo()), peso = 1f)
                if (b.id == sigues) k.poner(f, k.rotulo("LA SIGUES", Hud.CIAN, 10f), ViewGroup.LayoutParams.WRAP_CONTENT)
                k.poner(p, f)
                k.poner(p, k.rotulo(b.camino.joinToString(" › ") + (if (b.calculada) " · CALCULADA CON EL MOTOR DEL JUEGO" else "") + (if (b.equipoCompleto.isNotEmpty()) " · EQUIPO COMPLETO EN ${b.equipoCompleto.size} FASES · ${b.equipoCompleto.sumOf { it.cartas.size }} CARTAS"
                    else " · ${b.equipo.sumOf { it.objetos.size }} PIEZAS · ${b.cartas.size} CARTAS"), Hud.TENUE, 9.5f))
                k.poner(col, p)
            }
            return
        }
        k.poner(col, k.botonLinea("‹ Todas las builds", Hud.LINEA2, Hud.TENUE, 40) { buildAbierta = null; objetoAbierto = null; mostrar(Pestana.EQUIPO) })
        val cab = k.panel(Hud.CIAN, corte = true, pad = 14, gap = 8)
        k.poner(cab, k.rotulo(abierta.camino.joinToString(" › ")))
        k.poner(cab, k.texto(abierta.nombre, Hud.TINTA, 19f, Hud.titulo()))
        if (abierta.resumen.isNotBlank()) k.poner(cab, k.texto(abierta.resumen, Hud.TENUE, 13f))
        abierta.porque.take(3).forEach { k.poner(cab, k.texto("· $it", Hud.TINTA, 12.5f)) }
        k.poner(col, cab)
        if (abierta.calculada || "Gunslinger" in abierta.camino || roidle.nucleo.BuildsClases.puntos(abierta.id) != null) {
            val atributos = k.panel(gap = 6)
            k.poner(atributos, k.rotulo("PROGRESIÓN DE ATRIBUTOS · OBJETIVOS POR NIVEL", Hud.AMBAR, 11f))
            abierta.fases.forEach { f ->
                k.poner(atributos, k.texto("Nv ${f.hasta} · " + roidle.nucleo.Atributos.NOMBRES.zip(f.objetivo.lista()).joinToString(" · ") { (n, v) -> "$n $v" }, Hud.TINTA, 12f))
            }
            k.poner(col, atributos)
            val hab = k.panel(gap = 6)
            val porId = abierta.habilidades.associateBy { it.id }
            fun mostrarEtapas(titulo: String, etapas: List<Pair<Int, Int>>) {
                k.poner(hab, k.rotulo(titulo, Hud.AMBAR, 11f))
                etapas.filter { it.first != 1 }.forEachIndexed { i, (id, nv) ->
                    k.poner(hab, k.texto("${i + 1}. ${porId[id]?.nombre ?: "#$id"} → Nv $nv", Hud.TINTA, 12f))
                }
            }
            val presupuesto = roidle.nucleo.BuildsClases.puntos(abierta.id)
            if (abierta.calculada) {
                // El orden real en que la app las aprende (las etapas parciales primero), con los puntos que usa.
                val orden = roidle.nucleo.SeguirBuild.ordenDeAprendizaje(abierta).filter { it.first.id != 1 }
                val puntos = abierta.habilidades.filter { it.id != 1 }.sumOf { it.nivel }
                k.poner(hab, k.rotulo("ORDEN DE HABILIDADES · $puntos PUNTOS JOB", Hud.AMBAR, 11f))
                orden.forEachIndexed { i, (h, nv) -> k.poner(hab, k.texto("${i + 1}. ${h.nombre} → Nv $nv", Hud.TINTA, 12f)) }
            } else if (presupuesto == null) {
                val puntos = abierta.habilidades.filter { it.id != 1 }.sumOf { it.nivel }
                mostrarEtapas("ORDEN DE HABILIDADES · $puntos/69 PUNTOS JOB", roidle.nucleo.BuildsPistolero.etapas(abierta.id))
            } else {
                mostrarEtapas("PRIMERA CLASE · ${presupuesto.first}/49 PUNTOS JOB", roidle.nucleo.BuildsClases.etapasPrimera(abierta.id))
                mostrarEtapas("SEGUNDA CLASE · ${presupuesto.second}/49 PUNTOS JOB", roidle.nucleo.BuildsClases.etapasSegunda(abierta.id))
            }
            k.poner(hab, k.texto("Son metas de entrenamiento; el servidor decide qué se puede aprender. Los puntos ya usados no se reinician.", Hud.TENUE, 11.5f))
            k.poner(col, hab)
        }
        // El equipo completo por fase y ranura (de la build oficial del juego de su clase); sin él, las piezas sueltas de la guía.
        abierta.equipoCompleto.forEach { fase ->
            val p = k.panel(gap = 8)
            k.poner(p, k.rotulo("EQUIPO COMPLETO · ${fase.nombre.uppercase()} · NV ${fase.desde}–${fase.hasta}", Hud.AMBAR, 11f))
            fase.piezas.forEach { pieza ->
                val o = Registro.datos.objeto(pieza.item)
                val alternativas = pieza.alternativas.mapNotNull { id -> Registro.datos.objeto(id)?.let { roidle.nucleo.EquipoDeBuild.nombreConRanuras(it) } }.distinct()
                val detalle = listOfNotNull(roidle.nucleo.EquipoDeBuild.bonosTexto(o).ifBlank { null }, pieza.porque.ifBlank { null },
                    alternativas.takeIf { it.isNotEmpty() }?.let { "Si no: ${it.joinToString(", ")}." }).joinToString(" ")
                filaObjetoDeBuild(p, pieza.item, pieza.ranura.nombre, detalle)
            }
            fase.cartas.forEach { c -> filaObjetoDeBuild(p, c.item, "Carta · ${c.ranura.nombre}", listOfNotNull(roidle.nucleo.EquipoDeBuild.bonosTexto(Registro.datos.objeto(c.item)).ifBlank { null }, c.porque.ifBlank { null }).joinToString(" ")) }
            k.poner(col, p)
        }
        if (abierta.equipoCompleto.isNotEmpty()) k.poner(col, k.rotulo((if (abierta.calculada) "EQUIPO ELEGIDO CON EL MOTOR DEL JUEGO PARA ESTA BUILD."
            else "EQUIPO SEGÚN LA BUILD OFICIAL DEL JUEGO PARA SU CLASE (${abierta.buildOficial ?: ""}).") + " LA APP PONE LO DE LA MOCHILA Y COMPRA EN LA PLAZA DE PRONTERA; LO QUE CAE DE MONSTRUOS QUEDA DE OBJETIVO.", Hud.APAGADO, 9.5f))
        if (abierta.equipoCompleto.isEmpty()) abierta.equipo.forEach { fase ->
            val p = k.panel(gap = 8)
            k.poner(p, k.rotulo("EQUIPO · ${fase.nombre}", Hud.AMBAR, 11f))
            if (fase.porque.isNotBlank()) k.poner(p, k.texto(fase.porque, Hud.TENUE, 12.5f))
            fase.objetos.forEach { id -> filaObjetoDeBuild(p, id, null, null) }
            k.poner(col, p)
        }
        if (abierta.equipoCompleto.isEmpty() && abierta.cartas.isNotEmpty()) {
            val p = k.panel(gap = 8)
            k.poner(p, k.rotulo("CARTAS", Hud.AMBAR, 11f))
            abierta.cartas.forEach { c -> filaObjetoDeBuild(p, c.id, c.ranura, c.porque) }
            k.poner(col, p)
        }
        if (abierta.calculos.isNotEmpty()) {
            // Lo que calculó el motor de combate del juego con esta build (daño, velocidad, abates por minuto).
            val p = k.panel(gap = 6)
            k.poner(p, k.rotulo("CÁLCULOS DEL MOTOR DEL JUEGO", Hud.AMBAR, 11f))
            abierta.calculos.forEach { k.poner(p, k.texto("· $it", Hud.TINTA, 12f)) }
            k.poner(col, p)
        }
        if (abierta.cuidados.isNotEmpty()) {
            val p = k.panel(gap = 6)
            k.poner(p, k.rotulo("CUIDADOS"))
            abierta.cuidados.forEach { k.poner(p, k.texto("· $it", Hud.TINTA, 12.5f)) }
            k.poner(col, p)
        }
        k.poner(col, k.rotulo("ELIGE EN «BOT» LA BUILD QUE REPARTE TUS PUNTOS. LAS GUÍAS NO REINICIAN ATRIBUTOS NI HABILIDADES.", Hud.APAGADO, 9.5f))
    }

    /** Una pieza o carta de la guía: cómo se consigue y, si cae de monstruos, «Farmear». */
    private fun filaObjetoDeBuild(p: LinearLayout, id: Int, ranura: String?, porque: String?) {
        val o = Registro.datos.objeto(id)
        val tiene = Registro.mochila.filter { it.itemId == id }.sumOf { it.cantidad }
        val puesto = Registro.mochila.any { it.itemId == id && it.equipado }
        val cae = o?.dondeCae?.filter { !it.legendario } ?: emptyList()
        val legendario = o?.dondeCae?.any { it.legendario } == true
        val tiendas = o?.tiendas ?: emptyList()
        val abierto = objetoAbierto == id
        val fila = k.columna(4).apply {
            setPadding(k.dp(10), k.dp(8), k.dp(10), k.dp(8))
            background = Recorte(Hud.FONDO, if (abierto) Hud.AMBAR else Hud.LINEA, 0f, false, false, k.dpf(1f))
            isClickable = true; setOnClickListener { objetoAbierto = if (abierto) null else id; mostrar(Pestana.EQUIPO) }
        }
        val f = k.fila()
        k.poner(f, k.texto((ranura?.let { "$it · " } ?: "") + (if (o != null) roidle.nucleo.EquipoDeBuild.nombreConRanuras(o) else "Objeto $id"), Hud.TINTA, 14f, Hud.titulo()), peso = 1f)
        k.poner(f, k.rotulo(when {
            puesto -> "LO LLEVAS PUESTO"; tiene > 0 -> "TIENES $tiene"
            cae.isNotEmpty() -> (if (cae.all { it.estimado }) "CARTA · " else "DROP · ") + "${cae.size} MAPAS"; tiendas.isNotEmpty() -> "TIENDA"; legendario -> "LEGENDARIO"; else -> "—"
        }, if (puesto || tiene > 0) Hud.CIAN else if (cae.isNotEmpty()) Hud.AMBAR else Hud.TENUE, 10f), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(fila, f)
        porque?.takeIf { it.isNotBlank() }?.let { k.poner(fila, k.texto(it, Hud.TENUE, 12f)) }
        if (abierto) {
            o?.equipo?.let { e -> k.poner(fila, k.rotulo(listOfNotNull(e.atk.takeIf { it > 0 }?.let { "ATK $it" }, e.def.takeIf { it > 0 }?.let { "DEF $it" }, e.armaTipo.ifBlank { null }, if (e.grupo == "Weapon") "ARMA NV ${e.nivel}" else null).joinToString(" · "), Hud.TENUE, 10f)) }
            if (tiendas.isNotEmpty()) k.poner(fila, k.texto("Se compra en: " + tiendas.take(3).joinToString(" · ") + o?.precioCompra?.takeIf { it > 0 }?.let { " (≈ ${miles(it.toLong())} z)" }.orEmpty(), Hud.TINTA, 12.5f))
            if (cae.isNotEmpty()) {
                if (cae.all { it.estimado }) k.poner(fila, k.texto("El juego no publica la probabilidad de las cartas: calculo con la de pre-renovación, 1 de cada 10 000 abates de ese monstruo.", Hud.TENUE, 12f))
                k.poner(fila, k.rotulo("CAE EN: " + cae.take(3).joinToString(" · ") { nombreMapa(it.mapa) + if (it.estimado) "" else " (${"%.2f".format(it.por100)}/100)" }, Hud.TENUE, 10f))
                farmear(fila, id)
            } else if (legendario) k.poner(fila, k.texto("Solo cae como drop legendario (muy raro): no vale la pena farmearla con el bot.", Hud.TENUE, 12f))
            else if (tiendas.isEmpty()) k.poner(fila, k.texto("No cae de monstruos ni se vende en tienda según la wiki (cofre, MVP, misión o evento).", Hud.TENUE, 12f))
        }
        k.poner(p, fila)
    }

    /** El mejor mapa para farmear [id] sin morir, con el botón que despliega el bot ahí. */
    private fun farmear(p: LinearLayout, id: Int) {
        val nivel = Registro.parametro("Nivel base")?.toInt() ?: Registro.catalogo?.nivel
        val cat = Registro.catalogo
        if (cat == null || nivel == null) { k.poner(p, k.texto("Conéctate para saber dónde farmearla a tu nivel.", Hud.TENUE, 12f)); return }
        val r = roidle.nucleo.ConseguirMaterial.buscar(id, nivel, cat, Registro.datos, 2, Registro.luchador(), Registro.pocion(), Registro.calibracion, Registro.habilidades(), Registro.spMax())
        r.aviso?.let { k.poner(p, k.texto(it, Hud.AMBAR, 12.5f)) }
        // Si no hay mapa seguro, igual se puede ir: el más rendidor de los que tu nivel abre, avisando del riesgo.
        val opciones = r.opciones.ifEmpty {
            Recomendador.sugerir(Recomendador.Meta.OBJETO, nivel, cat, Registro.datos, id, 2, Registro.luchador(), Registro.pocion(), Registro.calibracion, Registro.habilidades(), Registro.spMax())
                .map { roidle.nucleo.ConseguirMaterial.Opcion(it, id, false) }
        }
        val arriesgado = r.opciones.isEmpty() && opciones.isNotEmpty()
        if (opciones.isEmpty()) {
            val mapas = Registro.datos.objeto(id)?.dondeCae?.mapNotNull { dc -> cat.mapa(dc.mapa) } ?: emptyList()
            mapas.minByOrNull { it.nivelQueAbre }?.let { m ->
                k.poner(p, k.texto("Cae en mapas que aún no tienes abiertos: ${mapas.sortedBy { it.nivelQueAbre }.take(3).joinToString(", ") { "${nombreMapa(it.id)} (Nv ${it.nivelQueAbre})" }}. El primero se abre en Nv ${m.nivelQueAbre}.", Hud.AMBAR, 12.5f))
            }
        }
        opciones.forEachIndexed { i, op ->
            val s = op.sugerencia
            val (_, ignorar) = Recomendador.quienLoSuelta(cat, s.mapa, op.objetoId)
            val porHora = s.rendimiento?.objetoHora
            k.poner(p, k.rotulo("${s.nombre} · " + (porHora?.takeIf { it > 0 }?.let { if (it >= 1) "${"%.1f".format(it)} POR HORA" else "UNA CADA ~${(60 / it).toInt()} MIN" } ?: s.valor.uppercase()) +
                (s.rendimiento?.riesgo?.let { " · ${textoRiesgo(it)}" } ?: ""), if (i == 0) Hud.CIAN else Hud.TENUE, 10.5f))
            val config = Registro.configPara(Registro.config, ignorar.map { m -> m.id }, s.rendimiento?.estrategia)
            val ir = {
                Registro.objetoBuscado = op.objetoId
                orden("Farmear ${nombreDe(op.objetoId)} en ${s.nombre}") { Autopiloto.marcarViajeManual(); it.viajarYCazar(s.mapa, config) }
                mostrar(Pestana.ESTADO)
            }
            k.poner(p, when {
                arriesgado && i == 0 -> k.boton("Ir de todos modos (riesgo)", Hud.ROJO, Color.parseColor("#1A0505"), 46) { ir() }
                i == 0 -> k.boton("Farmearla aquí", Hud.AMBAR, Hud.AMBAR_OSCURO, 46) { ir() }
                else -> k.botonLinea("O aquí", alto = 42) { ir() }
            })
        }
    }

    private fun detallePieza(p: LinearLayout, o: roidle.nucleo.EnMochila, eq: roidle.nucleo.DatosDelJuego.Equipo, paso: roidle.nucleo.TablaDeRefino.Paso) {
        val tabla = Registro.datos.refino ?: return
        val tope = tabla.tope
        val cab = k.fila(); k.poner(cab, k.rotulo("REFINO"), peso = 1f); k.poner(cab, k.rotulo("SEGURO HASTA +${paso.seguroHasta}"), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, cab)
        val med = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (i in 0 until tope) {
            val lleno = i < o.refino
            val color = when { i < paso.seguroHasta -> Hud.CIAN; i < tope - 1 -> Hud.AMBAR; else -> Hud.ROJO }
            med.addView(View(this).apply { background = Recorte(if (lleno) color else Color.TRANSPARENT, if (lleno) null else color, 0f, false, false, k.dpf(1f)) },
                LinearLayout.LayoutParams(0, k.dp(10), 1f).apply { if (i > 0) leftMargin = k.dp(3) })
        }
        k.poner(p, med)
        val mat = paso.material
        val tira = k.fila(4)
        k.poner(tira, k.miniDato("PARA +${paso.a}", "1 ${nombreDe(mat)}").apply { setBackgroundColor(Hud.FONDO) }, peso = 1f)
        k.poner(tira, k.miniDato("COSTO", "${miles(paso.zeny.toLong())} z").apply { setBackgroundColor(Hud.FONDO) }, peso = 1f)
        k.poner(tira, k.miniDato("ÉXITO", "${"%.0f".format(paso.chancePct)}%", if (paso.esSeguro) Hud.CIAN else Hud.AMBAR).apply { setBackgroundColor(Hud.FONDO) }, peso = 1f)
        k.poner(p, tira)
        if (!paso.esSeguro && paso.bajaPct > 0) k.poner(p, k.rotulo("SI FALLA: ${"%.0f".format(paso.bajaPct)}% DE BAJAR UN NIVEL", Hud.AMBAR, 10.5f))

        val tiene = Registro.mochila.filter { it.itemId == mat }.sumOf { it.cantidad }
        val bruto = tabla.brutos[mat]
        val tieneBruto = bruto?.let { b -> Registro.mochila.filter { it.itemId == b }.sumOf { it.cantidad } } ?: 0
        val hasta = maxOf(paso.a, paso.seguroHasta)
        var n = o.refino; var zeny = 0
        val mats = LinkedHashMap<Int, Int>()
        while (n < hasta) { val x = tabla.siguiente(eq, n) ?: break; mats[x.material] = (mats[x.material] ?: 0) + 1; zeny += x.zeny; n++ }
        val falta = (mats[mat] ?: 1) - tiene - tieneBruto / 5
        k.poner(p, k.rotulo("TIENES $tiene" + (if (tieneBruto > 0 && bruto != null) " + $tieneBruto BRUTO" else "") +
            if (falta > 0) " · FALTAN $falta HASTA +$hasta" else " · YA TIENES EL MATERIAL", if (falta > 0) Hud.AMBAR else Hud.CIAN, 11f))
        if (mat in tabla.dobles) k.poner(p, k.texto("El servidor marca ${nombreDe(mat)} como «material en doble»: junta 2 por si acaso.", Hud.TENUE, 12f))
        if (tabla.refinador.isNotBlank()) k.poner(p, k.rotulo("REFINADOR: ${tabla.refinador}", Hud.TENUE, 10f))
        Registro.datos.objeto(mat)?.tiendas?.takeIf { it.isNotEmpty() }?.let { k.poner(p, k.texto("Se compra en: " + it.joinToString(" · "), Hud.TENUE, 12f)) }

        val nivel = Registro.parametro("Nivel base")?.toInt() ?: Registro.catalogo?.nivel
        val cat = Registro.catalogo
        val sep = View(this).apply { setBackgroundColor(Hud.LINEA) }
        k.poner(p, sep, alto = k.dp(1))
        k.poner(p, k.rotulo("DÓNDE CONSEGUIRLO SIN MORIR"))
        if (cat == null || nivel == null) { k.poner(p, k.texto("Conéctate para saber dónde cazarlo a tu nivel.", Hud.TENUE, 13f)); return }
        val r = roidle.nucleo.ConseguirMaterial.buscar(mat, nivel, cat, Registro.datos, 3, Registro.luchador(), Registro.pocion(), Registro.calibracion, Registro.habilidades(), Registro.spMax())
        r.aviso?.let { k.poner(p, k.texto(it, Hud.AMBAR, 12.5f)) }
        r.opciones.forEachIndexed { i, op ->
            val s = op.sugerencia
            val (atacar, ignorar) = Recomendador.quienLoSuelta(cat, s.mapa, op.objetoId)
            val l = k.fila()
            k.poner(l, k.texto(s.nombre, Hud.TINTA, 15f, Hud.titulo()), peso = 1f)
            val porHora = s.rendimiento?.objetoHora
            k.poner(l, k.rotulo(porHora?.takeIf { it > 0 }?.let { if (it >= 1) "${"%.1f".format(it)}/H" else "1 / ${(60 / it).toInt()} MIN" } ?: s.dificultad.uppercase(), Hud.CIAN, 11f), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(p, l)
            k.poner(p, k.rotulo((if (op.bruto) "${nombreDe(op.objetoId)} (BRUTO) · " else "") + "ATACA: " + atacar.joinToString(", ") { it.nombre }.ifBlank { "—" } + if (ignorar.isNotEmpty()) " · IGNORA ${ignorar.size}" else "", Hud.TENUE, 10f))
            val configNueva = Registro.configPara(Registro.config, ignorar.map { m -> m.id }, s.rendimiento?.estrategia)
            s.rendimiento?.estrategia?.let { e -> k.poner(p, k.rotulo("ATAQUE: " + (e.habilidad?.takeIf { e.usarHabilidades }?.let { "${it.nombre} + BÁSICO" } ?: "SOLO BÁSICO"), Hud.TENUE, 10f)) }
            val accion = {
                Registro.objetoBuscado = op.objetoId
                orden("Conseguir ${nombreDe(op.objetoId)} en ${s.nombre}") { Autopiloto.marcarViajeManual(); it.viajarYCazar(s.mapa, configNueva) }
                mostrar(Pestana.ESTADO)
            }
            k.poner(p, if (i == 0) k.boton("Ir a conseguirlo", alto = 46) { accion() } else k.botonLinea("Ir aquí", alto = 44) { accion() })
        }
    }

    // ── Bot ─────────────────────────────────────────────────────────────────────────────────────

    private var autopilotoPintado = 0L
    private var grupoPintado = ""
    /** La versión de la config del juego que se pintó en BOT (aunque su sección esté cerrada). */
    private var configPintada = -1
    /** Lo que cambia la pestaña BOT: nada que se mueva cada segundo (la vida o el peso), si no se rearmaba sin parar y se trababa. */
    private fun grupoFirma() = Registro.cupones.toString() + Acompanantes.lista.joinToString {
        it.nombre + it.paso + it.nivel + roidle.nucleo.Lugar.base(it.mapa) + it.botLigado + it.rol?.rol + it.build?.id + it.config?.toString()?.hashCode() + it.falta + it.avisoEntrada + it.grupo?.enGrupo
    } + "|" + Registro.grupo?.elegibles + "|" + Registro.grupo?.exp + Registro.grupo?.diferenciaEntrada + Registro.grupo?.itens + "|" + Registro.grupo?.miembros?.joinToString { it.nombre + roidle.nucleo.Lugar.base(it.mapa) + it.online }

    private var pasePintado = ""
    private fun paseFirma() = Registro.paseTexto + "|" + Registro.paseCanalDiagnostico + "|" + Registro.paseManualDiagnostico + "|" + Preferencias.pruebaManualPase(this) + "|" + Preferencias.pruebaCanalPase(this) + "|" + Registro.pase?.hashCode() + "|" + Acompanantes.lista.joinToString { it.nombre + it.pase?.hashCode() }

    /** Las misiones del pase de batalla de cada personaje y cuál caza el grupo ahora (el interruptor está en «Ajustes avanzados»). */
    private fun armarPase(col: LinearLayout) {
        pasePintado = paseFirma()
        val activo = Preferencias.paseActivo(this)
        val d = Registro.datos
        val personajes = listOf(Registro.nombrePersonaje.ifBlank { "Principal" } to Registro.pase) + Acompanantes.lista.filter { it.pase != null }.map { it.quien() to it.pase }
        val p = k.panel(gap = 8)
        val cab = k.fila()
        k.poner(cab, k.rotulo("PASE DE BATALLA · SUS MISIONES"), peso = 1f)
        k.poner(cab, k.rotulo(if (activo) "● LAS HACE EL GRUPO" else "● APAGADO", if (activo) Hud.CIAN else Hud.APAGADO, 10f), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, cab)
        if (Registro.paseTexto.isNotBlank()) k.poner(p, k.texto((if (Registro.objetivoDeCarta) "Ahora, cartas del álbum: " else "") + Registro.paseTexto, Hud.CIAN, 13f))
        for ((quien, e) in personajes) {
            e ?: continue
            k.poner(p, k.rotulo("${quien.uppercase()} · NIVEL DEL PASE ${e.nivel}/${e.niveles}" +
                (e.diarias?.let { " · DIARIAS ${it.first}/${it.second}" } ?: "") + (e.semanales?.let { " · SEMANALES ${it.first}/${it.second}" } ?: ""), Hud.TENUE, 10.5f))
            for (m in e.misiones) {
                val nombre = m.mobId?.let { d.monstruos[it]?.nombre }
                val texto = (Registro.tr.texto(m.texto).ifBlank { null } ?: nombre ?: "Misión").let { if (m.semanal) "$it (semanal)" else it }
                val estado = when {
                    m.concluida || !m.pendiente -> "✓"
                    !m.paga -> "${m.progreso}/${m.alvo} · no suma XP"
                    m.mobId == null -> "${m.progreso}/${m.alvo} · no es de cazar"
                    d.monstruos[m.mobId]?.jefe == true -> "${m.progreso}/${m.alvo} · jefe: no lo caza el bot"
                    else -> "${m.progreso}/${m.alvo}"
                }
                val l = k.fila(8)
                k.poner(l, k.texto(texto, if (m.concluida) Hud.APAGADO else Hud.TINTA, 12.5f), 0, peso = 1f)
                k.poner(l, k.rotulo(estado, if (m.concluida || !m.pendiente) Hud.CIAN else if (m.mobId == Registro.paseObjetivo) Hud.AMBAR else Hud.TENUE, 11f), ViewGroup.LayoutParams.WRAP_CONTENT)
                k.poner(p, l)
            }
            if (e.premiosListos > 0) k.poner(p, k.texto("${e.premiosListos} premio${if (e.premiosListos == 1) "" else "s"} del pase listo${if (e.premiosListos == 1) "" else "s"} para recoger en el juego (Temporada › Pase › Coletar todos).", Hud.AMBAR, 11.5f))
        }
        if (personajes.all { it.second == null }) k.poner(p, k.texto(if (!activo) "Enciende el pase en los interruptores de arriba para que el grupo haga sus misiones." else if (Registro.paso == Paso.CAZANDO) "Pidiendo las misiones al servidor…" else "Conéctate para leer las misiones.", Hud.TENUE, 12f))
        k.poner(col, p)
    }

    // ── Piezas de la pestaña BOT: secciones plegables y «¿por qué?» ─────────────────────────────

    /** Las secciones de BOT abiertas (todas cerradas al abrir la app, salvo las cuentas si aún no hay ninguna guardada). */
    private val seccionesAbiertas = HashSet<String>()
    /** Los «¿por qué?» abiertos. */
    private val porQueAbiertos = HashSet<String>()
    /** De quién está abierta la lista de builds en su tarjeta (null = de nadie). */
    private var buildAbiertaDe: String? = null

    /** Un encabezado que abre y cierra [contenido] (cerrado no se arma: no gasta nada). */
    private fun seccion(col: LinearLayout, clave: String, titulo: String, resumen: String, colorResumen: Int = Hud.TENUE, contenido: (LinearLayout) -> Unit) {
        val abierta = clave in seccionesAbiertas
        val f = k.fila(10).apply {
            minimumHeight = k.dp(52); setPadding(k.dp(12), k.dp(8), k.dp(12), k.dp(8))
            background = Recorte(Hud.PANEL, if (abierta) Hud.CIAN else Hud.LINEA, 0f, false, false, k.dpf(1f))
            isClickable = true; contentDescription = (if (abierta) "Cerrar " else "Abrir ") + titulo
            setOnClickListener { if (!seccionesAbiertas.remove(clave)) seccionesAbiertas += clave; mostrar(Pestana.BOT) }
        }
        val izq = k.columna(2)
        k.poner(izq, k.texto(titulo.uppercase(), Hud.TINTA, 14f, Hud.titulo()))
        if (resumen.isNotBlank()) k.poner(izq, k.texto(resumen, colorResumen, 11.5f).apply { maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
        k.poner(f, izq, peso = 1f)
        k.poner(f, k.texto(if (abierta) "▾" else "▸", if (abierta) Hud.CIAN else Hud.TENUE, 18f, Hud.titulo()), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(col, f)
        if (abierta) contenido(col)
    }

    /** Un texto largo que solo se lee si lo pides: «¿Por qué?» lo abre y lo cierra. */
    private fun porQue(p: LinearLayout, clave: String, texto: String) {
        val abierto = clave in porQueAbiertos
        k.poner(p, k.rotulo(if (abierto) "▾ OCULTAR EXPLICACIÓN" else "▸ ¿CÓMO FUNCIONA?", Hud.CIAN, 10f).apply {
            minHeight = k.dp(40); gravity = Gravity.CENTER_VERTICAL; isClickable = true
            setOnClickListener { if (!porQueAbiertos.remove(clave)) porQueAbiertos += clave; mostrar(Pestana.BOT) }
        })
        if (abierto) k.poner(p, k.texto(texto, Hud.TENUE, 12f))
    }

    // ── «Todo automático» ──────────────────────────────────────────────────────────────────────

    /** Lo que junta «Todo automático»: (nombre, encendido). Los cursos del Eden y el cambio de clase van siempre. */
    private fun partesAutomaticas(): List<Pair<String, Boolean>> = listOf(
        "Elegir mapa, habilidades y pociones (autopiloto en Automático)" to (Autopiloto.modo == Autopiloto.Modo.AUTO),
        "Comprar, refinar y comparar el equipo con el del Eden" to Autopiloto.progresionEquipo,
        "Registrar las cartas del álbum" to Preferencias.albumAutomatico(this),
        "Gastar los puntos del Codex" to Preferencias.codexAutomatico(this),
        "Usar las praças de EXP y Zeny" to Preferencias.usarPracas(this),
        "Hacer el pase de batalla, siempre en grupo" to Preferencias.paseActivo(this),
    )

    /** Enciende o apaga todo junto. Apagado deja el autopiloto en «Me pregunta» (calcula y te deja cada cambio con «Hazlo»). */
    private fun ponerTodoAutomatico(si: Boolean) {
        Autopiloto.modo = if (si) Autopiloto.Modo.AUTO else Autopiloto.Modo.CONFIRMAR
        Autopiloto.progresionEquipo = si
        Preferencias.guardarAutopiloto(this)
        Preferencias.guardarAlbumAutomatico(this, si); ServicioCaza.aplicarAlbum(si)
        Preferencias.guardarCodexAutomatico(this, si); ServicioCaza.aplicarCodex(si)
        Preferencias.guardarUsarPracas(this, si)
        Preferencias.guardarPaseActivo(this, si); ServicioCaza.aplicarPaseYa()
    }

    /** El interruptor de arriba: todo lo que la app hace sola, en uno; y en una línea cada cosa y cómo va. */
    private fun armarTodoAutomatico(col: LinearLayout) {
        val partes = partesAutomaticas()
        val todo = partes.all { it.second }
        val nada = partes.none { it.second }
        val p = k.panel(corte = true, pad = 14, gap = 8, borde = if (todo) Hud.CIAN else Hud.LINEA)
        val f = k.fila(10)
        val izq = k.columna(2)
        k.poner(izq, k.rotulo(if (todo) "● ENCENDIDO" else if (nada) "● APAGADO" else "● PERSONALIZADO", if (todo) Hud.CIAN else Hud.AMBAR, 10.5f))
        k.poner(izq, k.texto("TODO AUTOMÁTICO", Hud.TINTA, 22f, Hud.titulo()))
        k.poner(f, izq, peso = 1f)
        k.poner(f, k.interruptor(todo) { si -> ponerTodoAutomatico(si); mostrar(Pestana.BOT) }, ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, f)
        k.poner(p, k.texto(if (todo) "La app juega sola. Lo único que necesita de ti es la build de cada personaje (abajo)."
            else if (nada) "Encendido, la app hace todo esto sola. Apagado, calcula y te deja cada cambio con «Hazlo»."
            else "Hay cosas apagadas (en «Ajustes avanzados»). Tócalo para encender todo.", Hud.TENUE, 12.5f))
        (partes + ("Cursos del Eden y cambio de clase (siempre)" to true)).forEach { (t, si) ->
            val l = k.fila(8)
            k.poner(l, k.texto(if (si) "✓" else "✕", if (si) Hud.CIAN else Hud.APAGADO, 13f, Hud.monoNegrita()), k.dp(16))
            k.poner(l, k.texto(t, if (si) Hud.TINTA else Hud.TENUE, 12.5f), peso = 1f)
            k.poner(p, l)
        }
        val estado = listOfNotNull(
            Autopiloto.estadoMapa?.takeIf { it.isNotBlank() } ?: Autopiloto.textoMapa().takeIf { Autopiloto.modo != Autopiloto.Modo.APAGADO && it.isNotBlank() },
            Autopiloto.estadoProgresion.takeIf { it.isNotBlank() }?.let { "Equipo: $it" },
            Autopiloto.estadoForja.takeIf { it.isNotBlank() }?.let { "Forja: ${Autopiloto.textoForja()}" },
        )
        if (estado.isNotEmpty() || Autopiloto.ultimoError.isNotEmpty()) k.poner(p, View(this).apply { setBackgroundColor(Hud.LINEA) }, alto = k.dp(1))
        estado.forEach { k.poner(p, k.texto(it, Hud.TENUE, 12f).apply { maxLines = 3; ellipsize = android.text.TextUtils.TruncateAt.END }) }
        if (Autopiloto.ultimoError.isNotEmpty()) k.poner(p, k.texto("Último problema: ${Autopiloto.ultimoError}", Hud.ROJO, 12f))
        if (Autopiloto.calculando) k.poner(p, k.rotulo("● CALCULANDO…", Hud.CIAN, 10f))
        k.poner(col, p)
    }

    // ── Una tarjeta por personaje ───────────────────────────────────────────────────────────────

    /** Lo que hace después: su cambio de clase, su curso del Eden o entregarlo (null si nada pendiente). */
    private fun siguientePaso(x: Personaje): String? {
        x.textoClase().takeIf { it.isNotBlank() && !it.startsWith("Ya es") }?.let { return it }
        val (enCurso, listos) = x.eden()
        if (listos.isNotEmpty()) return "Entregar ${if (listos.size == 1) "su curso del Eden" else "${listos.size} cursos del Eden"} (lo hace sola)."
        enCurso.firstOrNull()?.let { m -> return "Curso del Eden: ${m.nombre}" + (m.objetivos.firstOrNull { !it.completo }?.progreso()?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "") + "." }
        return null
    }

    /** Las tarjetas de tus personajes conectados: qué hace, qué sigue, su build (con «Cambiar») y si solo apoya. */
    private fun armarTarjetasPersonajes(col: LinearLayout) {
        val conPrincipal = Registro.activo && ServicioCaza.ranurasIndividuales == null && Registro.nombrePersonaje.isNotBlank()
        val lista = (if (conPrincipal) listOf<Personaje>(PersonajePrincipal(this)) else emptyList()) + Acompanantes.conectados().filter { it.nombre.isNotBlank() }.map { PersonajeAcompanante(it) }
        if (lista.isEmpty()) {
            vacio(col, "Conéctate en «Estado» para ver a tus personajes y elegir la build de cada uno.")
            return
        }
        k.poner(col, k.rotulo("TUS PERSONAJES · TOCA EL NOMBRE PARA VER SU FICHA"))
        lista.forEachIndexed { i, x ->
            val p = k.panel(gap = 8)
            val sem = x.semaforo(this)
            val cab = k.fila(10).apply {
                minimumHeight = k.dp(48); isClickable = true; contentDescription = "Ver la ficha de ${x.quien}"
                // En Estado, la principal es la 0 y cada acompañante va en el orden de los conectados.
                setOnClickListener { vistaEstado = when (x) { is PersonajeAcompanante -> 1 + Acompanantes.conectados().indexOf(x.a); else -> 0 }.coerceAtLeast(0); mostrar(Pestana.ESTADO) }
            }
            k.poner(cab, View(this).apply { setBackgroundColor(colorSemaforo(sem)) }, k.dp(4), k.dp(40))
            val izq = k.columna(2)
            k.poner(izq, k.texto(x.quien, Hud.TINTA, 16f, Hud.titulo()))
            k.poner(izq, k.rotulo(listOfNotNull(x.claseNombre, x.nivel?.let { "NV $it" + (x.nivelClase?.let { c -> "/$c" } ?: "") }).joinToString(" · ").ifBlank { "CONECTANDO" }, Hud.TENUE, 10f))
            k.poner(cab, izq, peso = 1f)
            val eh = x.expHora()
            val der = k.columna(2).apply { gravity = Gravity.END }
            k.poner(der, k.texto(eh?.let { compacto(it.first) } ?: "—", Hud.TINTA, 15f, Hud.monoNegrita()).apply { gravity = Gravity.END }, ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(der, k.rotulo("EXP/H", Hud.TENUE, 9f).apply { gravity = Gravity.END }, ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(cab, der, ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(p, cab)
            val (act, semAct) = x.actividad()
            k.poner(p, k.texto("Ahora: $act", if (semAct == Semaforo.BIEN) Hud.TINTA else colorSemaforo(semAct), 12.5f))
            siguientePaso(x)?.let { k.poner(p, k.texto("Sigue: $it", Hud.TENUE, 12.5f)) }
            x.avisos(this).filter { it.texto != act && !it.texto.startsWith("Sin build") }.take(2).forEach { k.poner(p, k.texto("⚠ ${it.texto}", colorSemaforo(it.nivel), 12f)) }

            // Su build: la única decisión que le toca al jugador.
            val b = x.build
            val porTi = x.buildPorTi(this)
            val abierta = buildAbiertaDe == x.clave
            val fb = k.fila(8)
            val cb = k.columna(2)
            val sinAPropósito = b == null && x.sinBuildPorTi(this)
            k.poner(cb, k.rotulo(if (sinAPropósito) "BUILD · NO SIGUE (REPARTES TÚ)" else if (b == null) "BUILD · SIN ELEGIR" else if (porTi) "BUILD" else "BUILD · LA ELIGIÓ LA APP",
                if ((b == null && !sinAPropósito) || (b != null && !porTi)) Hud.AMBAR else Hud.TENUE, 9.5f))
            k.poner(cb, k.texto(b?.nombre ?: if (sinAPropósito) "Sin build: repartes tú" else "Elige una para que reparta puntos y cambie de clase",
                if (b == null && !sinAPropósito) Hud.AMBAR else Hud.TINTA, 13.5f, if (b == null) Hud.medio() else Hud.titulo()))
            k.poner(fb, cb, peso = 1f)
            k.poner(fb, k.botonLinea(if (abierta) "Cerrar" else if (b == null && !sinAPropósito) "Elegir" else "Cambiar", if (b == null && !sinAPropósito) Hud.AMBAR else Hud.LINEA2, if (b == null && !sinAPropósito) Hud.AMBAR else Hud.TINTA, 44) {
                buildAbiertaDe = if (abierta) null else x.clave; mostrar(Pestana.BOT)
            }, ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(p, fb)
            if (b != null && !porTi && !abierta) k.poner(p, k.botonLinea("Confirmar «${b.nombre}» como mía", Hud.CIAN, Hud.CIAN, 44) {
                elegirBuildDe(x, b); mostrar(Pestana.BOT)
            })
            if (abierta) {
                val clase = x.claseId?.let { roidle.nucleo.SeguirBuild.CLASES[it] }
                val builds = roidle.nucleo.SeguirBuild.buildsPara(Registro.datos.builds, clase)
                val atr = when (x) { is PersonajeAcompanante -> x.a.atributos; else -> Registro.atributos }
                atr?.let { a -> roidle.nucleo.AsesorDeBuild.ordenar(builds, x.claseId, x.nivel?.toInt() ?: 1, a, x.skills.associate { it.id to it.nivel }) }?.firstOrNull()?.let { e ->
                    k.poner(p, k.texto("Más afín a sus puntos de ahora: ${e.build.nombre} (${e.puntosFuera} pts de atributo y ${e.puntosSkillFuera} de habilidad fuera de su guía). No es un ranking de daño.", Hud.TENUE, 11.5f))
                }
                val opciones = listOf<roidle.nucleo.Build?>(null) + builds
                opciones.forEach { o ->
                    val si = o?.id == b?.id && (o != null || b == null)
                    val fila = k.fila(8).apply {
                        minimumHeight = k.dp(46); setPadding(k.dp(10), 0, k.dp(10), 0)
                        background = Recorte(if (si) Hud.CIAN else Color.TRANSPARENT, if (si) null else Hud.LINEA, 0f, false, false, k.dpf(1f))
                        isClickable = true; contentDescription = o?.nombre ?: "Sin build"
                        setOnClickListener { elegirBuildDe(x, o); buildAbiertaDe = null; mostrar(Pestana.BOT) }
                    }
                    k.poner(fila, k.texto(o?.nombre ?: "No seguir build (reparto yo)", if (si) Hud.CIAN_OSCURO else Hud.TINTA, 13.5f, if (si) Hud.titulo() else Hud.medio()), peso = 1f)
                    k.poner(p, fila)
                }
                k.poner(p, k.texto("El cambio de clase solo sigue la build que elijas tú (es definitivo).", Hud.TENUE, 11.5f))
            }
            if (x is PersonajeAcompanante) controlSoloApoyo(p, x.a.ranura)
            k.poner(col, p)
        }
    }

    /** Elegir (o confirmar) la build de [x]: la principal por su preferencia, un acompañante por su sesión. */
    private fun elegirBuildDe(x: Personaje, b: roidle.nucleo.Build?) {
        when (x) {
            // Se guarda aquí mismo (además de en el servicio) para que la tarjeta lo muestre al repintar: si no, «Confirmar» parecía
            // no hacer nada hasta la siguiente vuelta.
            is PersonajeAcompanante -> {
                if (x.a.nombre.isNotBlank()) Preferencias.guardarBuild(this, x.a.nombre, b?.id)
                if (!ServicioCaza.elegirBuildAcompanante(x.a.ranura, b)) toast("Conéctate primero.")
            }
            else -> elegirBuild(b)
        }
    }

    /** Lo que el autopiloto quiere hacer y no hizo solo (con «Me pregunta», o algo que espera): cada cosa con «Hazlo». */
    private fun armarLoQueConviene(col: LinearLayout) {
        val acc = Autopiloto.acciones
        if (acc.isEmpty()) return
        val pa = k.panel(gap = 8)
        k.poner(pa, k.rotulo("LO QUE CONVIENE AHORA"))
        acc.forEach { a ->
            k.poner(pa, k.texto(a.texto, Hud.TINTA, 13f))
            k.poner(pa, k.boton(when (a) { is Autopiloto.Accion.Comprar -> "Hazlo: ir a comprar"; is Autopiloto.Accion.Mapa -> "Hazlo: cambiar de mapa"
                is Autopiloto.Accion.Pociones -> "Hazlo: ajustar pociones"; is Autopiloto.Accion.Farmear -> "Hazlo: ir a farmearla"
                is Autopiloto.Accion.Rol -> "Hazlo: aplicar roles y habilidades" }, alto = 44) {
                if (!ServicioCaza.hacer(a)) toast("Conéctate primero en «Estado».") else mostrar(Pestana.BOT)
            })
        }
        k.poner(col, pa)
    }

    // ── Ajustes avanzados ──────────────────────────────────────────────────────────────────────

    /** Cada cosa de «Todo automático» por separado, con su explicación (cerrada), y los límites del autopiloto. */
    private fun armarAjustesAutopiloto(col: LinearLayout) {
        autopilotoPintado = Autopiloto.calculadoEn
        val pm = k.panel(gap = 10)
        k.poner(pm, k.rotulo("AUTOPILOTO"))
        val modos = Autopiloto.Modo.values()
        k.poner(pm, k.segmentos(listOf("Apagado", "Me pregunta", "Automático"), modos.indexOf(Autopiloto.modo)) { i ->
            Autopiloto.modo = modos[i]; Preferencias.guardarAutopiloto(this); mostrar(Pestana.BOT)
        })
        k.poner(pm, k.texto(when (Autopiloto.modo) {
            Autopiloto.Modo.APAGADO -> "No calcula ni hace nada."
            Autopiloto.Modo.CONFIRMAR -> "Calcula cada 3 min y te deja cada acción con «Hazlo»."
            Autopiloto.Modo.AUTO -> "Ajusta pociones y habilidades y cambia de mapa cuando conviene."
        }, Hud.TENUE, 12.5f))
        porQue(pm, "modo", "Automático ajusta pociones y habilidades, cambia de mapa cuando conviene y, con la progresión de equipo activa, compra o se pone mejoras verificables (también el arma que pide la build), purifica minerales y refina hasta +10 con lo que tengas (fallar no rompe: puede bajar un nivel). Nunca inserta cartas.")
        val lim = k.fila(10)
        val cr = k.columna(2); k.poner(cr, k.rotulo("RESERVA DE ZENY (MILES)"))
        k.poner(cr, k.numeroEntrada((Autopiloto.reserva / 1000).toInt()) { v -> Autopiloto.reserva = v.coerceAtLeast(0) * 1000L; Preferencias.guardarAutopiloto(this) })
        val ct = k.columna(2); k.poner(ct, k.rotulo("SE PAGA EN MÁX. (HORAS)"))
        k.poner(ct, k.numeroEntrada(Autopiloto.topeHoras.toInt()) { v -> Autopiloto.topeHoras = v.coerceIn(1, 200).toDouble(); Preferencias.guardarAutopiloto(this) })
        val cm = k.columna(2); k.poner(cm, k.rotulo("MEJORA MÍN. (%)"))
        k.poner(cm, k.numeroEntrada(Autopiloto.mejoraEquipoPct) { v -> Autopiloto.mejoraEquipoPct = v.coerceIn(2, 30); Preferencias.guardarAutopiloto(this) })
        k.poner(lim, cr, 0, peso = 1f); k.poner(lim, ct, 0, peso = 1f); k.poner(lim, cm, 0, peso = 1f)
        k.poner(pm, lim)
        k.poner(pm, k.botonLinea(if (Autopiloto.calculando) "Calculando…" else "Recalcular ahora", alto = 44) {
            if (!ServicioCaza.recalcularAutopiloto()) Autopiloto.calcular()
            mostrar(Pestana.BOT)
        })
        k.poner(col, pm)

        // Cada interruptor por separado (lo mismo que junta «Todo automático»).
        val pi = k.panel(gap = 8)
        k.poner(pi, k.rotulo("CADA COSA POR SEPARADO"))
        fun interruptor(titulo: String, encendido: Boolean, clave: String, explicacion: String, alCambiar: (Boolean) -> Unit) {
            val f = k.fila(10)
            k.poner(f, k.texto(titulo, Hud.TINTA, 13.5f), 0, peso = 1f)
            k.poner(f, k.interruptor(encendido) { si -> alCambiar(si); mostrar(Pestana.BOT) }, ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(pi, f)
            porQue(pi, clave, explicacion)
        }
        interruptor("Progresión de equipo", Autopiloto.progresionEquipo, "progresion",
            "Completa cada ranura según la fase de su build (cascos, armadura, escudo, capa, calzado y los dos accesorios): se pone lo que ya tengas, compra en la plaza de Prontera lo que falte (varias piezas en un viaje, sin tocar la reserva) y lo que cae de monstruos queda de objetivo. Compara con el equipo del Eden: si la pieza de la tienda refinada con pasos seguros le gana, la refina y se la pone. No cambia una pieza con cartas ni una que rinda más. Refina en la forja de Hollgrehenn hasta +10 con materiales que ya tengas (arriba de +4 en armadura o +7/+6/+5/+4 en arma puede fallar y bajar un nivel; nunca se rompe) y purifica los minerales brutos con Dietrich. Solo actúa con el autopiloto en Automático; reserva por cuenta: la mayor entre la reserva configurada y el 25 % del saldo.") { si ->
            Autopiloto.progresionEquipo = si; Preferencias.guardarAutopiloto(this)
        }
        interruptor("Álbum de cartas", Preferencias.albumAutomatico(this), "album",
            "Cada cuenta registra en su álbum 1 copia de cada carta común que todavía no tenga (sale de la mochila y no vuelve; el bono vale para todos los personajes de esa cuenta, para siempre) y reclama los premios de los hitos. Las de MVP y mini jefe nunca las gasta: te avisa y las registras tú.") { si ->
            Preferencias.guardarAlbumAutomatico(this, si); ServicioCaza.aplicarAlbum(si)
        }
        interruptor("Puntos del Codex", Preferencias.codexAutomatico(this), "codex",
            "Cada 20 min, cada personaje abre su Codex y gasta los puntos que ganó (entradas cumplidas, nivel, desafíos) en los atributos que sirven a su papel: el que pega con armas, Ataque físico y Velocidad de ataque; el de magia, Ataque mágico, Reducción de recarga y SP máximo; el tanque, HP máximo y Defensa física; el de apoyo, SP y HP máximos, defensas y Reducción de recarga. Cada punto va donde más rinde: como cada nivel cuesta más que el anterior, reparte entre esos atributos en vez de subir uno solo al 20, y si el que más conviene cuesta más de lo que tiene, guarda los puntos. Lo gastado no se recupera.") { si ->
            Preferencias.guardarCodexAutomatico(this, si); ServicioCaza.aplicarCodex(si)
        }
        interruptor("Praças de EXP y Zeny", Preferencias.usarPracas(this), "pracas",
            "Cuando un personaje tiene tiempo libre hoy en su Praça de EXP (primero) o en la de Zeny, va solo (cada uno a la suya: el grupo no puede entrar), caza adentro hasta que el servidor termine su tiempo y vuelve a su mapa; los demás siguen cazando. Nunca usa tickets. La principal, solo con el autopiloto en Automático; un apoyo puro solo si es de la línea del Acólito (va a la de mortos-vivos y cura como ataque).") { si ->
            Preferencias.guardarUsarPracas(this, si)
        }
        interruptor("Pase de batalla con el grupo", Preferencias.paseActivo(this), "pase",
            "Junta las misiones de matar monstruos de todos tus personajes conectados y las hace una por una: primero el monstruo que más personajes necesitan. El grupo va al mapa donde más rápido lo matan sin riesgo y el bot caza solo a ese monstruo; cuando nadie lo necesita, sigue con el siguiente. Solo las misiones que suman XP. Al terminar, los monstruos ignorados vuelven a como estaban y el autopiloto elige mapa otra vez. El grupo siempre caza junto.") { si ->
            Preferencias.guardarPaseActivo(this, si)
            if (!ServicioCaza.aplicarPaseYa() && si) toast("Se empieza al conectar.")
        }
        interruptor("Farmear cartas del álbum", Preferencias.farmearCartas(this), "cartas",
            "Busca las cartas comunes del álbum que le faltan a alguno de tus personajes conectados (ni registradas en su cuenta ni en su mochila) y elige la que más cartas útiles da por hora: la probabilidad de la carta con las tasas del servidor, cuántos de ese monstruo mata el grupo por hora en el mapa más rápido y seguro donde entran todos, y cuántos la necesitan. El grupo va a ese mapa y el bot caza solo a ese monstruo. Sigue con esa carta hasta que ya nadie la necesite; cada 15 min mira si otra rinde al menos 1,5 veces más. Las de jefes no las busca. Va antes que el pase: con los dos encendidos, el pase sigue cuando no queda carta. Con «Álbum de cartas» encendido, cada carta que cae se registra sola.") { si ->
            Preferencias.guardarFarmearCartas(this, si)
            if (!ServicioCaza.aplicarCartasYa() && si) toast("Se empieza al conectar.")
        }
        k.poner(pi, k.texto("Los cursos del Eden y el cambio de clase siempre van solos (el cambio de clase, con la build que elijas tú).", Hud.APAGADO, 11f))
        k.poner(col, pi)
    }

    /** Lo que calcula el motor: lo aprendido cazando, roles, riesgo, mapas, equipo y las rutas al 99. */
    private fun armarDiagnosticoMotor(col: LinearLayout) {
        val d = Registro.datos
        // Lo que el motor aprendió cazando.
        run {
            val mem = Autopiloto.memoria
            val mapa = Registro.mapaActual
            val pa2 = k.panel(gap = 6)
            k.poner(pa2, k.rotulo("LO QUE EL MOTOR APRENDIÓ CAZANDO"))
            val partes = roidle.nucleo.MemoriaDeMapas.Medida.values().map { md ->
                val (f, n) = mem.factor(mapa, md)
                if (n == 0) "${md.nombre}: sin medir" else "${md.nombre} ×%.2f (%d medidas)".format(f, n)
            }
            k.poner(pa2, k.texto(partes.joinToString(" · "), Hud.TINTA, 12.5f))
            k.poner(pa2, k.texto("Viaje a vender: ~%.0f s · calibración del ritmo: %.2f · en el canal suele tocar el %.0f%% de la gente del mapa".format(Autopiloto.segundosPorViaje, Registro.calibracion, mem.parteDelCanal * 100), Hud.TENUE, 12f))
            Registro.luchador()?.notasHabilidades?.takeIf { it.isNotEmpty() }?.let { k.poner(pa2, k.texto("Habilidades en el cálculo: " + it.joinToString(", "), Hud.TENUE, 12f)) }
            try { Registro.luchador()?.let { yo -> Autopiloto.miembrosDelGrupo(yo) } } catch (e: Exception) { null }?.mapNotNull { m ->
                m.yo.notasHabilidades.filter { "del grupo" in it }.takeIf { it.isNotEmpty() }?.let { "${m.nombre}: " + it.joinToString(", ") }
            }?.takeIf { it.isNotEmpty() }?.let { k.poner(pa2, k.texto("Buffs del grupo en el cálculo — " + it.joinToString(" · "), Hud.TENUE, 12f)) }
            k.poner(pa2, k.texto("Cada 5 min con el bot encendido compara EXP, botín y pociones reales contra el cálculo y corrige este mapa; los que aún no mide usan el promedio de los medidos.", Hud.APAGADO, 11f))
            k.poner(col, pa2)
        }

        // Rol y habilidad contra cada monstruo.
        if (Autopiloto.roles.isNotEmpty() || Autopiloto.planPrincipal != null) {
            val pr = k.panel(gap = 6)
            k.poner(pr, k.rotulo("ROL Y HABILIDADES SEGÚN LA SITUACIÓN"))
            Autopiloto.roles.forEach { (n, a) -> k.poner(pr, k.texto("$n: ${a.rol.texto.uppercase()} — ${a.razon}", Hud.TINTA, 12.5f)) }
            Autopiloto.planPrincipal?.let { k.poner(pr, k.texto("Contra cada monstruo: ${it.razon}", Hud.TENUE, 12f)) }
            k.poner(pr, k.texto("La postura del bot, su lista de apoyo (curas, buffs, quitar estados, resucitar), la habilidad por monstruo y si cura como ataque contra no-muertos se ajustan solos.", Hud.APAGADO, 11f))
            k.poner(col, pr)
        }

        // Riesgo simulado.
        Autopiloto.riesgo?.let { e ->
            val pr = k.panel(gap = 6)
            k.poner(pr, k.rotulo("RIESGO EN ${(d.mapas[Autopiloto.riesgoMapa]?.nombre ?: Autopiloto.riesgoMapa).uppercase()} (SIMULADO)"))
            val m = e.mejor
            k.poner(pr, k.texto("%.2f%% de morir por hora · %.1f pociones/h (%,.0f z/h)".format(m.pctMorirHora, m.pocionesHora, m.costoHora),
                if (m.pctMorirHora < 1) Hud.CIAN else if (m.pctMorirHora < 5) Hud.AMBAR else Hud.ROJO, 14f, Hud.monoNegrita()))
            k.poner(pr, k.texto(e.razon.replaceFirstChar { it.uppercase() } + ".", Hud.TENUE, 12f))
            k.poner(col, pr)
        }

        // Notas de la progresión de equipo (el equipo de cada uno, ranura por ranura, está en su ficha de Estado).
        if (Autopiloto.planesEquipo.isNotEmpty()) {
            val pe = k.panel(gap = 6)
            k.poner(pe, k.rotulo("PROGRESIÓN DE EQUIPO · NOTAS"))
            Autopiloto.planesEquipo.forEach { (nombre, informe) ->
                val notas = informe.notas.filter { n -> informe.build == null || !n.startsWith("Build ") }.take(4)
                if (notas.isEmpty()) return@forEach
                k.poner(pe, k.rotulo(nombre, Hud.TENUE, 10f))
                notas.forEach { k.poner(pe, k.texto(it, Hud.TENUE, 12f)) }
            }
            k.poner(col, pe)
        }

        // Equipo que convendría según el asesor anterior.
        val recs = Autopiloto.recomendaciones
        if (recs.isNotEmpty()) {
            val pe = k.panel(gap = 6)
            k.poner(pe, k.rotulo("EQUIPO QUE CONVIENE (PROBADO EN EL MOTOR)"))
            recs.take(5).forEach { r -> k.poner(pe, k.texto(r.razon, if (r.alcanza && r.tienda != null) Hud.TINTA else Hud.TENUE, 12.5f)) }
            k.poner(pe, k.texto("Estimaciones del asesor anterior; el director de progresión aplica sus propios controles antes de comprar.", Hud.APAGADO, 11f))
            k.poner(col, pe)
        }

        // Mapas aprendidos.
        Autopiloto.decisionMapa?.let { dm ->
            val pmap = k.panel(gap = 6)
            k.poner(pmap, k.rotulo("MAPAS: CÁLCULO × LO QUE RINDEN DE VERDAD"))
            dm.opciones.sortedByDescending { it.esperado }.take(6).forEach { o ->
                val f = k.fila(8)
                val nombre = d.mapas[o.mapa]?.nombre ?: o.mapa
                k.poner(f, k.texto(nombre + if (o.mapa == Registro.mapaActual) " ◀" else "", Hud.TINTA, 12.5f), 0, peso = 1f)
                k.poner(f, k.texto(if (o.creencia.muestras == 0) "sin medir" else "×%.2f ±%.0f%% (%d)".format(o.creencia.ratio, o.creencia.duda * 100, o.creencia.muestras), Hud.TENUE, 11f, Hud.mono()), ViewGroup.LayoutParams.WRAP_CONTENT)
                k.poner(pmap, f)
            }
            k.poner(pmap, k.texto(dm.razon.replaceFirstChar { it.uppercase() } + ". Por jugador en el canal: −%.1f%%.".format(Autopiloto.memoria.porJugador * 100), Hud.TENUE, 11.5f))
            k.poner(col, pmap)
        }

        // Ruta al 99 del grupo.
        Autopiloto.rutaGrupo?.let { r ->
            val pg = k.panel(gap = 6)
            k.poner(pg, k.rotulo("RUTA AL 99 DEL GRUPO (CONECTADOS EN EL BOT)"))
            k.poner(pg, k.texto(Autopiloto.textoGrupo(r), Hud.CIAN, 14f, Hud.monoNegrita()))
            Autopiloto.ruta?.takeIf { it.horasTotal > 0 }?.let { solo -> k.poner(pg, k.texto("Solo, tu personaje principal: ~%.0f h".format(solo.horasTotal), Hud.TENUE, 12f)) }
            r.tramos.take(8).forEach { t ->
                k.poner(pg, k.texto(t.niveles.entries.joinToString(", ") { "${it.key} ${it.value.first}→${it.value.second}" } + ": ${t.nombreMapa} · " +
                    (if (t.horas >= 1) "%.0f h".format(t.horas) else "%.0f min".format(t.horas * 60)) + (if (t.repartida) " · EXP repartida" else " · EXP por daño"), Hud.TINTA, 12f))
            }
            if (r.tramos.size > 8) k.poner(pg, k.texto("… y ${r.tramos.size - 8} tramos más.", Hud.TENUE, 11.5f))
            r.notas.forEach { k.poner(pg, k.texto(it, Hud.APAGADO, 11f)) }
            k.poner(col, pg)
        }

        // Ruta al 99.
        Autopiloto.ruta?.let { r ->
            val pru = k.panel(gap = 6)
            k.poner(pru, k.rotulo("RUTA MÁS RÁPIDA AL 99"))
            k.poner(pru, k.texto(Autopiloto.texto(r), Hud.CIAN, 15f, Hud.monoNegrita()))
            r.tramos.take(8).forEach { t ->
                k.poner(pru, k.texto("Nv ${t.desde}–${t.hasta + 1}: ${t.nombreMapa} · ${if (t.horas >= 1) "%.0f h".format(t.horas) else "%.0f min".format(t.horas * 60)} · %,.0f EXP/h".format(t.expHora) +
                    (if (t.compras.isNotEmpty()) " · comprar " + t.compras.joinToString(", ") else ""), Hud.TINTA, 12f))
            }
            if (r.tramos.size > 8) k.poner(pru, k.texto("… y ${r.tramos.size - 8} tramos más.", Hud.TENUE, 11.5f))
            r.notas.forEach { k.poner(pru, k.texto(it, Hud.APAGADO, 11f)) }
            k.poner(col, pru)
        }
    }

    private fun toast(t: String) = android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_SHORT).show()

    /** Cuántas fichas de cuenta acompañante se muestran (las guardadas y las que agregues). */
    private var ranurasVisibles = 0

    private fun controlSoloApoyo(p: LinearLayout, i: Int) {
        val papel = k.fila(10)
        k.poner(papel, k.texto("Solo apoyo", Hud.TINTA, 14f), 0, peso = 1f)
        k.poner(papel, k.interruptor(Credenciales.soloApoyo(this, i)) { si ->
            Credenciales.guardarSoloApoyo(this, i, si)
            ServicioCaza.actualizarRol(i, si)
        }, ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, papel)
        k.poner(p, k.texto("Activado: usa habilidades de apoyo y mantiene distancia. Apagado: rol automático.", Hud.TENUE, 12f))
    }

    /** Grupo entre tus cuentas: las cuentas acompañantes (hasta 5), quién lidera y el estado del grupo. */
    private fun armarGrupo(col: LinearLayout) {
        grupoPintado = grupoFirma()
        val g = Preferencias.grupo(this)
        cabecera(col, "GRUPO", "Entre tus cuentas", k.rotulo(if (g.activo) "● ACTIVO" else "● APAGADO", if (g.activo) Hud.CIAN else Hud.APAGADO, 11f))
        val p = k.panel(gap = 10)
        val f = k.fila(10)
        k.poner(f, k.texto("Hacer grupo entre mis cuentas", Hud.TINTA, 14f), 0, peso = 1f)
        k.poner(f, k.interruptor(g.activo) { si -> Preferencias.guardarGrupo(this, g.copy(activo = si)); ServicioCaza.aplicarGrupoYa(); mostrar(Pestana.BOT) }, ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, f)
        k.poner(p, k.texto("El líder (tu cuenta principal, salvo que pongas otro nombre) crea el grupo, invita a tus personajes, reparte la EXP y llama al grupo cuando cambia de mapa. " +
            "Los demás aceptan solo invitaciones y llamadas de tus personajes y van con el líder. Hasta ${Acompanantes.MAX} cuentas acompañantes, cada una con su build, su rol y su bot.", Hud.TENUE, 12f))
        // Las cuentas acompañantes.
        val guardadas = (0 until Acompanantes.MAX).map { Credenciales.leerAcompanante(this, it) }
        val ultimaUsada = guardadas.indexOfLast { it.usuario.isNotBlank() }
        ranurasVisibles = maxOf(ranurasVisibles, ultimaUsada + 1, 1).coerceAtMost(Acompanantes.MAX)
        val campos = ArrayList<Triple<EditText, EditText, EditText>>()
        for (i in 0 until ranurasVisibles) {
            val cu = guardadas[i]
            val fila = k.fila(8)
            k.poner(fila, k.rotulo("CUENTA ACOMPAÑANTE ${i + 1}" + (Acompanantes.de(i)?.nombre?.takeIf { it.isNotBlank() }?.let { " · ${it.uppercase()}" } ?: "")), peso = 1f)
            if (cu.usuario.isNotBlank()) k.poner(fila, k.rotulo("QUITAR", Hud.ROJO, 10.5f).apply {
                isClickable = true; minHeight = k.dp(40); gravity = android.view.Gravity.CENTER_VERTICAL
                setOnClickListener { Credenciales.guardarAcompanante(this@MainActivity, i, Cuenta("", "", "")); ServicioCaza.aplicarGrupoYa(); toast("Cuenta ${i + 1} quitada."); mostrar(Pestana.BOT) }
            }, ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(p, fila)
            val u = k.campo("Usuario", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, cu.usuario)
            val c = k.campo("Contraseña", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, cu.contrasena)
            val pj = k.campo("Personaje (vacío = el primero)", InputType.TYPE_CLASS_TEXT, cu.personaje)
            listOf(u, c, pj).forEach { k.poner(p, it, alto = k.dp(50)) }
            campos += Triple(u, c, pj)
            if (cu.usuario.isNotBlank()) {
                controlSoloApoyo(p, i)
            }
        }
        if (ranurasVisibles < Acompanantes.MAX) k.poner(p, k.botonLinea("+ Agregar otra cuenta", alto = 44) { ranurasVisibles++; mostrar(Pestana.BOT) })
        k.poner(p, k.rotulo("LÍDER Y OTROS PERSONAJES TUYOS"))
        val lider = k.campo("Líder (vacío = tu personaje principal)", InputType.TYPE_CLASS_TEXT, g.lider)
        val otros = k.campo("Otros personajes tuyos, separados por coma", InputType.TYPE_CLASS_TEXT, g.otros)
        k.poner(p, lider, alto = k.dp(50)); k.poner(p, otros, alto = k.dp(50))
        val fe = k.fila(10)
        k.poner(fe, k.texto("EXP en partes iguales", Hud.TINTA, 13.5f), 0, peso = 1f)
        var exp = g.expRepartida
        // Se guarda y se aplica al tocarlo (el líder se lo pide al juego en la siguiente revisión del grupo).
        k.poner(fe, k.interruptor(exp) { si ->
            exp = si
            Preferencias.guardarGrupo(this, Preferencias.grupo(this).copy(expRepartida = si))
            ServicioCaza.aplicarGrupoYa()
            toast(if (si) "EXP en partes iguales: el líder se lo pide al juego." else "EXP para quien mata: el líder se lo pide al juego.")
        }, ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, fe)
        k.poner(p, k.texto("Diferencia de entrada (independiente de la EXP)", Hud.TINTA, 13.5f))
        val diferencia = k.campo("Vacío = rango del juego (15 al crear)", InputType.TYPE_CLASS_NUMBER, g.diferenciaEntrada?.toString() ?: "")
        k.poner(p, diferencia, alto = k.dp(50))
        k.poner(p, k.texto("El servidor decide qué valores admite. No cambia el reparto de EXP; si no confirma el rango, la app no lo da por aplicado.", Hud.TENUE, 12f))
        val fb = k.fila(10)
        k.poner(fb, k.texto("Botín en bolsa común", Hud.TINTA, 13.5f), 0, peso = 1f)
        var botin = g.botinComun
        k.poner(fb, k.interruptor(botin) { si ->
            botin = si
            Preferencias.guardarGrupo(this, Preferencias.grupo(this).copy(botinComun = si))
            ServicioCaza.aplicarGrupoYa()
            toast(if (si) "Botín en bolsa común: el líder se lo pide al juego." else "Sin bolsa común: cada uno se queda con lo que mata.")
        }, ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, fb)
        k.poner(p, k.texto("Encendida: lo que cae va por turnos a cada uno (el peso se reparte). Apagada: cada uno se queda con lo que suelta el monstruo que mata (el juego se lo da directo). Sin intercambio entre personajes, el botín no se puede pasar a tu principal; cada acompañante vende lo suyo en la tienda.", Hud.TENUE, 11.5f))
        k.poner(p, k.boton("Guardar grupo") {
            val textoDiferencia = diferencia.text.toString().trim()
            val rango = textoDiferencia.toIntOrNull()?.takeIf { it in 1..99 }
            if (textoDiferencia.isNotEmpty() && rango == null) { toast("Escribe una diferencia de 1 a 99 o déjala vacía."); return@boton }
            campos.forEachIndexed { i, (u, c, pj) -> Credenciales.guardarAcompanante(this, i, Cuenta(u.text.toString().trim(), c.text.toString(), pj.text.toString().trim())) }
            Preferencias.guardarGrupo(this, Preferencias.Grupo(Preferencias.grupo(this).activo, lider.text.toString().trim(), otros.text.toString().trim(), exp, botin, rango))
            if (!ServicioCaza.aplicarGrupoYa()) toast("Guardado. Se aplica al conectar.") else toast("Guardado y aplicado.")
            mostrar(Pestana.BOT)
        })
        k.poner(col, p)

        // Cada acompañante: estado, rol, build y la config de su bot.
        Acompanantes.lista.forEach { a -> armarFichaAcompanante(col, a, conBuild = false) }

        val e = Registro.grupo
        val pg = k.panel(gap = 6)
        k.poner(pg, k.rotulo("GRUPO EN EL JUEGO"))
        k.poner(pg, k.texto(when {
            e == null -> "Sin datos todavía (se pide cada 10–30 s con el grupo activo)."
            !e.enGrupo -> "No estás en un grupo."
            else -> e.miembros.joinToString("\n") { m -> "${if (m.lider) "★ " else "· "}${m.nombre} — ${if (!m.online) "desconectado" else (Registro.datos.mapas[m.mapa.substringBefore('@')]?.nombre ?: m.mapa) + " · canal " + roidle.nucleo.Lugar.canal(m.mapa, m.canal)}${if (!m.vivo) " (caído)" else ""}" } +
                "\nEXP: " + (when (e.exp) { 1 -> "partes iguales"; 0 -> "quien mata"; else -> "sin dato" }) + " · Botín: " + (when (e.itens) { 1 -> "bolsa común"; 0 -> "quien lo recoge"; else -> "sin dato" }) +
                (e.llamaAlViajar?.let { " · llamar al viajar: " + if (it) "sí" else "no" } ?: "") +
                (e.elegibles?.let { el -> "\nCuentan para el reparto: $el de ${e.miembros.size} (bono +${e.bonoPorElegibles[el] ?: roidle.nucleo.CazaEnGrupo.bonoDe(el)}%)" } ?: "")
        }, Hud.TINTA, 12.5f))
        k.poner(pg, k.texto("Diferencia de entrada: " + (e?.diferenciaEntrada?.let { "$it niveles (confirmado)" } ?: "sin confirmar") + (g.diferenciaEntrada?.let { " · solicitado: $it" } ?: ""), Hud.TENUE, 12f))
        k.poner(col, pg)
    }

    /** [conBuild] = false cuando su build ya se elige en su tarjeta de arriba (la pestaña BOT normal). */
    private fun armarFichaAcompanante(col: LinearLayout, a: Acompanante, conBuild: Boolean = true) {
        val p = k.panel(gap = 6)
        k.poner(p, k.rotulo("ACOMPAÑANTE ${a.ranura + 1}" + (a.nombre.takeIf { it.isNotBlank() }?.let { " · ${it.uppercase()}" } ?: "")))
        k.poner(p, k.texto(a.resumen(), if (a.paso == roidle.nucleo.Paso.CAZANDO) Hud.CIAN else Hud.TENUE, 13f))
        val estadoGrupo = when {
            a.avisoEntrada.isNotBlank() -> a.avisoEntrada
            a.grupo?.enGrupo == true -> "Dentro del grupo del juego"
            a.paso == roidle.nucleo.Paso.CAZANDO -> "Conectado; esperando entrada al grupo"
            else -> "Todavía no está listo para el grupo"
        }
        k.poner(p, k.texto(estadoGrupo, if (a.grupo?.enGrupo == true) Hud.CIAN else Hud.AMBAR, 12f))
        a.rol?.let { k.poner(p, k.texto("Rol: ${it.rol.texto.uppercase()} — ${it.razon}", Hud.TINTA, 12.5f)) }
        a.config?.let { cfg -> k.poner(p, k.texto("Recoge objetos del suelo: " + (if (roidle.nucleo.EditarConfig.recogerDe(cfg).first) "sí" else "no"), Hud.TENUE, 12f)) }
        if (a.nombre.isNotBlank() && conBuild) {
            val claseA = a.claseId?.let { roidle.nucleo.SeguirBuild.CLASES[it] }
            k.poner(p, k.rotulo("BUILD DE ${a.nombre.uppercase()} (REPARTE SUS PUNTOS)"))
            val opciones = listOf<roidle.nucleo.Build?>(null) + roidle.nucleo.SeguirBuild.buildsPara(Registro.datos.builds, claseA)
            k.poner(p, k.envolver(opciones.map { b ->
                val si = b?.id == a.build?.id
                k.ficha(b?.nombre ?: "Sin build", if (si) Hud.CIAN else Hud.LINEA2, if (si) Hud.TINTA else Hud.TENUE) {
                    if (!ServicioCaza.elegirBuildAcompanante(a.ranura, b)) toast("Conéctate primero.") else mostrar(Pestana.BOT)
                }
            }))
            Registro.cambioDeClase[a.nombre.lowercase()]?.takeIf { it.isNotBlank() }?.let { t ->
                k.poner(p, k.rotulo("CAMBIO DE CLASE", Hud.AMBAR, 10.5f)); k.poner(p, k.texto(t, Hud.TINTA, 12.5f))
            }
        }
        if (a.planTexto.isNotBlank()) k.poner(p, k.texto("Contra cada monstruo: ${a.planTexto}", Hud.TENUE, 12f))
        a.config?.let { cfgA ->
            val nombres = a.skills.associate { it.id to it.nombre }
            val sup = cfgA.optJSONObject("suporte")?.optJSONArray("lista")
            val lista = (0 until (sup?.length() ?: 0)).mapNotNull { sup!!.optJSONObject(it) }.joinToString(", ") { o ->
                (nombres[o.optInt("skillId")] ?: "#${o.optInt("skillId")}") + if (o.optString("destino") == "grupo") " (grupo)" else ""
            }
            val geral = roidle.nucleo.EditarConfig.skillsDe(cfgA).joinToString(", ") { nombres[it] ?: "#$it" }
            val pm = cfgA.optJSONObject("skills")?.optJSONObject("porMonstro")?.length() ?: 0
            k.poner(p, k.rotulo("CONFIG DE SU BOT (EN EL JUEGO)"))
            k.poner(p, k.texto("Postura: ${cfgA.optJSONObject("postura")?.optString("tipo") ?: "?"} · Ataque: ${roidle.nucleo.EditarConfig.modo(cfgA)}" +
                "\nHabilidades: ${geral.ifBlank { "ninguna" }}" + (if (pm > 0) " · lista propia para $pm monstruos" else "") +
                "\nApoyo: ${lista.ifBlank { "ninguno" }}" + (if (cfgA.optBoolean("curaComoAtaque")) "\nCura como ataque contra no-muertos" else ""), Hud.TINTA, 12f))
        }
        if (a.falta.isNotBlank()) k.poner(p, k.texto("Aún no configuro su bot: ${a.falta}.", Hud.AMBAR, 12f))
        k.poner(col, p)
    }

    private var codigoCupon = ""

    /** Canjear un cupón en todas las cuentas conectadas (la principal y cada acompañante). */
    private fun armarCupon(col: LinearLayout) {
        val p = k.panel(gap = 8)
        k.poner(p, k.rotulo("CUPÓN · SE CANJEA EN TODAS LAS CUENTAS CONECTADAS"))
        val campo = k.campo("Código del cupón", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS, codigoCupon)
        campo.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) { codigoCupon = s.toString() }
        })
        k.poner(p, campo, alto = k.dp(50))
        val cuantas = 1 + Acompanantes.cazando().size
        k.poner(p, k.boton("Canjear en ${if (cuantas == 1) "la cuenta" else "las $cuantas cuentas"}", alto = 46) {
            val c = codigoCupon.filter { !it.isWhitespace() && it != '-' }
            if (c.length !in 4..32) { toast("El código debe tener de 4 a 32 letras o números."); return@boton }
            if (!ServicioCaza.canjearCuponEnTodas(c)) toast("Conéctate primero.") else { toast("Canjeando en $cuantas cuenta(s); el resultado sale aquí y en el Registro."); mostrar(Pestana.BOT) }
        })
        if (Registro.cupones.isNotEmpty()) Registro.cupones.forEach { (n, r) -> k.poner(p, k.texto("$n: $r", if (r.startsWith("✓")) Hud.CIAN else Hud.ROJO_SUAVE, 12.5f)) }
        k.poner(col, p)
    }

    private fun armarBot(col: LinearLayout) {
        configPintada = Registro.versionConfig
        ServicioCaza.ranurasIndividuales?.let { seleccion ->
            // Todo lo que mira «refrescar» (si no, la pestaña se rearmaba cada 3 s en este modo).
            grupoPintado = grupoFirma(); pasePintado = paseFirma(); autopilotoPintado = Autopiloto.calculadoEn
            for (ranura in seleccion.sorted()) {
                val a = Acompanantes.de(ranura)
                cabecera(col, "ACOMPAÑANTE", a?.quien() ?: "Cuenta ${ranura + 1}")
                val panel = k.panel(gap = 8)
                controlSoloApoyo(panel, ranura)
                k.poner(col, panel)
                a?.let { armarFichaAcompanante(col, it) }
            }
            return
        }
        grupoPintado = grupoFirma(); pasePintado = paseFirma(); autopilotoPintado = Autopiloto.calculadoEn
        armarTodoAutomatico(col)
        armarTarjetasPersonajes(col)
        armarLoQueConviene(col)
        // Los perfiles de equipo: cambiar de equipo sin volver a escribir las cuentas (v1.186).
        val perfiles = Credenciales.perfiles(this)
        val perfilCargado = Credenciales.perfilActivo(this)
        seccion(col, "perfiles", "Perfiles", if (perfiles.isEmpty()) "Guarda las cuentas de tu equipo para cambiar de equipo sin volver a escribirlas"
            else "${perfiles.size} perfil${if (perfiles.size == 1) "" else "es"}" + (perfilCargado.ifBlank { null }?.let { " · el último cargado: $it" } ?: "")) { armarPerfiles(it) }
        // Las cuentas acompañantes se abren solas la primera vez si aún no hay ninguna guardada.
        val guardadas = (0 until Acompanantes.MAX).count { Credenciales.leerAcompanante(this, it).usuario.isNotBlank() }
        if (guardadas == 0 && "grupo:visto" !in seccionesAbiertas) { seccionesAbiertas += "grupo"; seccionesAbiertas += "grupo:visto" }
        val g = Preferencias.grupo(this)
        seccion(col, "grupo", "Cuentas y grupo", (if (guardadas == 0) "Sin cuentas acompañantes: agrega hasta ${Acompanantes.MAX}" else "$guardadas cuenta${if (guardadas == 1) "" else "s"} acompañante${if (guardadas == 1) "" else "s"}") +
            " · grupo " + (if (g.activo) "activo" else "apagado") + " · EXP " + (if (g.expRepartida) "en partes iguales" else "para quien mata")) { armarGrupo(it) }
        seccion(col, "cupon", "Cupón", if (Registro.cupones.isEmpty()) "Se canjea en todas las cuentas conectadas" else Registro.cupones.entries.joinToString(" · ") { "${it.key}: ${it.value}" }) { armarCupon(it) }
        // Solo cuenta si el borrador es de la config de ahora: si el autopiloto o el piloto la cambiaron después, ese borrador ya no
        // vale (se reemplaza al abrir la sección) y no son cambios tuyos sin guardar.
        val sinGuardar = borradorVersion == Registro.versionConfig && borrador?.let { b -> Registro.config?.let { b.toString() != it.toString() } } == true
        seccion(col, "avanzado", "Ajustes avanzados", if (sinGuardar) "● La config del juego tiene cambios sin guardar"
            else "Autopiloto, cada interruptor por separado, pase, config del bot del juego y lo que calcula el motor", if (sinGuardar) Hud.AMBAR else Hud.TENUE) { c ->
            armarAjustesAutopiloto(c)
            armarPase(c)
            seccion(c, "config", "Config del bot del juego", if (sinGuardar) "● Sin guardar" else "Modo de ataque, pociones, habilidades, recoger y evitar", if (sinGuardar) Hud.AMBAR else Hud.TENUE) { armarConfigDelJuego(it) }
            seccion(c, "motor", "Lo que calcula el motor", "Lo aprendido cazando, roles, riesgo, mapas y rutas al 99") { armarDiagnosticoMotor(it) }
        }
    }

    /**
     * Los perfiles de equipo (v1.186): guardar el equipo de ahora con un nombre (la principal, las acompañantes con su contraseña, su
     * personaje y «solo apoyo», y el grupo) y cargar otro sin volver a escribir sus cuentas.
     */
    private fun armarPerfiles(col: LinearLayout) {
        val actual = Credenciales.equipoActual(this)
        val perfiles = Credenciales.perfiles(this)
        val guardadoComo = perfiles.firstOrNull { roidle.nucleo.Perfiles.igual(it, actual) }?.nombre
        val p = k.panel(gap = 8)
        k.poner(p, k.texto("Un perfil guarda las cuentas del equipo de ahora (la principal y las acompañantes, con su contraseña, su personaje y " +
            "«solo apoyo») y el grupo (líder, otros personajes y reparto), cifrados en el teléfono como las cuentas. Al cargar otro perfil, " +
            "ese equipo toma el lugar del de ahora.", Hud.TENUE, 12f))
        k.poner(p, k.rotulo("EQUIPO DE AHORA"))
        k.poner(p, k.texto(actual.resumen() + when {
            guardadoComo != null -> " · guardado como «$guardadoComo»"
            actual.principal.usuario.isBlank() -> ""
            else -> " · sin guardar en un perfil"
        }, Hud.TINTA, 13f))
        val nombre = k.campo("Nombre del perfil", InputType.TYPE_CLASS_TEXT, guardadoComo ?: Credenciales.perfilActivo(this))
        k.poner(p, nombre, alto = k.dp(50))
        k.poner(p, k.boton("Guardar el equipo de ahora") {
            val n = roidle.nucleo.Perfiles.nombreValido(nombre.text.toString()) ?: run { toast("Escribe un nombre para el perfil."); return@boton }
            if (actual.principal.usuario.isBlank() || actual.principal.contrasena.isBlank()) { toast("Primero escribe la cuenta principal en «Estado»."); return@boton }
            val existe = perfiles.firstOrNull { roidle.nucleo.Perfiles.mismo(it.nombre, n) }
            fun guardarYa() {
                if (Credenciales.guardarPerfil(this, n) == null) toast("Ya hay ${roidle.nucleo.Perfiles.MAX_PERFILES} perfiles: borra uno para guardar otro.")
                else toast(if (existe != null) "Perfil «$n» actualizado con el equipo de ahora." else "Perfil «$n» guardado.")
                mostrar(Pestana.BOT)
            }
            if (existe != null && !roidle.nucleo.Perfiles.igual(existe, actual)) android.app.AlertDialog.Builder(this).setTitle("Reemplazar «${existe.nombre}»")
                .setMessage("Ya hay un perfil con ese nombre: ${existe.resumen()}.\n\nSe reemplaza por el equipo de ahora: ${actual.resumen()}.")
                .setNegativeButton("Cancelar", null).setPositiveButton("Reemplazar") { _, _ -> guardarYa() }.show()
            else guardarYa()
        })
        k.poner(col, p)
        for (perfil in perfiles) {
            val pp = k.panel(gap = 6)
            val f = k.fila(8)
            k.poner(f, k.texto(perfil.nombre, Hud.TINTA, 15f, Hud.titulo()), 0, peso = 1f)
            if (roidle.nucleo.Perfiles.igual(perfil, actual)) k.poner(f, k.rotulo("● EN USO", Hud.CIAN), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(pp, f)
            k.poner(pp, k.texto(perfil.resumen(), Hud.TENUE, 12.5f))
            val b = k.fila(8)
            k.poner(b, k.botonLinea("Cargar", alto = 44) { cargarPerfil(perfil, actual, perfiles) }, 0, peso = 1f)
            k.poner(b, k.botonLinea("Borrar", Hud.LINEA, Hud.ROJO, 44) {
                android.app.AlertDialog.Builder(this).setTitle("Borrar «${perfil.nombre}»")
                    .setMessage("Se borra el perfil (${perfil.resumen()}). Las cuentas que estés usando ahora no cambian.")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Borrar") { _, _ -> Credenciales.borrarPerfil(this, perfil.nombre); toast("Perfil «${perfil.nombre}» borrado."); mostrar(Pestana.BOT) }.show()
            }, 0, peso = 1f)
            k.poner(pp, b)
            k.poner(col, pp)
        }
    }

    /** Carga [perfil]: sus cuentas y su grupo toman el lugar de los de ahora (con la app conectada, primero se desconecta). */
    private fun cargarPerfil(perfil: roidle.nucleo.Perfiles.Perfil, actual: roidle.nucleo.Perfiles.Perfil, guardados: List<roidle.nucleo.Perfiles.Perfil>) {
        if (roidle.nucleo.Perfiles.igual(perfil, actual)) { toast("«${perfil.nombre}» ya es el equipo de ahora."); return }
        val conectada = Registro.activo
        val sinGuardar = actual.principal.usuario.isNotBlank() && guardados.none { roidle.nucleo.Perfiles.igual(it, actual) }
        android.app.AlertDialog.Builder(this).setTitle("Cargar «${perfil.nombre}»")
            .setMessage("${perfil.resumen()}.\n\nSus cuentas y su grupo toman el lugar de los de ahora." +
                (if (sinGuardar) "\n\nOjo: el equipo de ahora no está guardado en ningún perfil (${actual.resumen()}). Guárdalo antes si lo vas a querer." else "") +
                (if (conectada) "\n\nLa app está conectada: se desconecta para cambiar de equipo. Después toca «Conectar» en «Estado»." else ""))
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Cargar") { _, _ ->
                if (Registro.activo) startService(Intent(this, ServicioCaza::class.java).setAction(ServicioCaza.ACCION_DETENER))
                // Lo que estaba «a mano» en el navegador era del equipo de antes.
                ServicioCaza.olvidarAMano(this)
                Preferencias.guardarModoExterno(this, "", emptySet())
                Credenciales.cargarPerfil(this, perfil)
                ranurasVisibles = 1
                toast("Equipo «${perfil.nombre}» cargado." + if (conectada) " Toca «Conectar» cuando la app termine de desconectarse." else " Toca «Conectar».")
                mostrar(Pestana.ESTADO)
            }.show()
    }

    /** La config del bot del juego (la del servidor): modo de ataque, pociones, habilidades, recoger y evitar, con «Guardar en el juego». */
    private fun armarConfigDelJuego(col: LinearLayout) {
        val servidor = Registro.config
        if (servidor == null) {
            vacio(col, "La config la manda el servidor al conectar. Conéctate en «Estado».")
            return
        }
        if (borrador == null || borradorVersion != Registro.versionConfig) { borrador = EditarConfig.copiar(servidor); borradorVersion = Registro.versionConfig }
        val c = borrador!!
        val cambios = c.toString() != servidor.toString()
        k.poner(col, k.rotulo(if (cambios) "● SIN GUARDAR: TOCA «GUARDAR EN EL JUEGO» ABAJO" else "● GUARDADA EN EL JUEGO", if (cambios) Hud.AMBAR else Hud.CIAN, 10.5f))

        // Modo de ataque
        val modos = listOf("apenas-basico" to "Básico", "skills-e-basico" to "Skills + básico", "apenas-skills" to "Solo skills")
        val pm = k.panel()
        k.poner(pm, k.rotulo("MODO DE ATAQUE"))
        k.poner(pm, k.segmentos(modos.map { it.second }, modos.indexOfFirst { it.first == EditarConfig.modo(c) }.coerceAtLeast(0)) { i ->
            borrador = EditarConfig.modoDeAtaque(borrador!!, modos[i].first); mostrar(Pestana.BOT)
        })
        k.poner(col, pm)

        // Pociones
        val pp = k.panel(gap = 10)
        listOf(Triple("pocoesHp", "HP", Hud.ROJO), Triple("pocoesSp", "SP", Hud.AZUL)).forEach { (cual, nombre, color) ->
            val (items, umbral) = EditarConfig.pocionesDe(c, cual)
            val disponibles = Registro.pociones.filter { if (nombre == "HP") it.hp else it.sp }
            val usadas = disponibles.filter { it.id in items }
            val l = k.fila()
            k.poner(l, k.rotulo("POCIÓN DE $nombre" + (usadas.firstOrNull()?.let { " · ${it.nombre} ×${it.cantidad}" } ?: "")), peso = 1f)
            k.poner(l, k.rotulo("BEBE BAJO $umbral%", color), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(pp, l)
            k.poner(pp, k.medidor(20, 16, 2, color = { i -> if (i < umbral / 5) color else null }) { i ->
                val (act, _) = EditarConfig.pocionesDe(borrador!!, cual)
                borrador = EditarConfig.pociones(borrador!!, cual, act, (i + 1) * 5); mostrar(Pestana.BOT)
            })
            if (disponibles.isEmpty()) k.poner(pp, k.rotulo("NO TIENES POCIONES DE $nombre EN LA MOCHILA", Hud.APAGADO, 10f))
            else k.poner(pp, k.envolver(disponibles.map { po ->
                val si = po.id in items
                k.ficha("${po.nombre} ×${po.cantidad}", if (si) color else Hud.LINEA2, if (si) Hud.TINTA else Hud.TENUE) {
                    val (act, um) = EditarConfig.pocionesDe(borrador!!, cual)
                    borrador = EditarConfig.pociones(borrador!!, cual, if (si) act - po.id else act + po.id, um); mostrar(Pestana.BOT)
                }
            }))
        }
        k.poner(pp, k.rotulo("TOCA LA BARRA PARA CAMBIAR EL % · LAS FICHAS ELIGEN QUÉ POCIÓN", Hud.APAGADO, 9.5f))
        k.poner(col, pp)

        // Skills
        val ps = k.panel()
        val elegidas = EditarConfig.skillsDe(c)
        val atacables = Registro.skills.filter { it.sirveParaAtacar }
        val ls = k.fila(); k.poner(ls, k.rotulo("SKILLS EN ROTACIÓN"), peso = 1f); k.poner(ls, k.rotulo("${elegidas.size} / 5"), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(ps, ls)
        val ranuras = k.fila(4)
        for (i in 0 until 5) {
            val s = elegidas.getOrNull(i)?.let { id -> Registro.skills.firstOrNull { it.id == id } }
            val v = k.columna(2).apply {
                gravity = Gravity.CENTER; minimumHeight = k.dp(52)
                background = Recorte(Color.TRANSPARENT, if (s != null) Hud.CIAN else Hud.LINEA2, 0f, false, false, k.dpf(1f))
                setPadding(k.dp(2), k.dp(4), k.dp(2), k.dp(4))
                if (s != null) { isClickable = true; contentDescription = "Quitar ${s.nombre}"; setOnClickListener { borrador = EditarConfig.skills(borrador!!, elegidas - s.id); mostrar(Pestana.BOT) } }
            }
            if (s != null) {
                k.poner(v, k.texto(s.nombre, Hud.TINTA, 11.5f, Hud.titulo()).apply { gravity = Gravity.CENTER; maxLines = 2 })
                k.poner(v, k.rotulo("NV ${s.nivel}", Hud.TENUE, 9f).apply { gravity = Gravity.CENTER })
            } else k.poner(v, k.texto("+", Hud.APAGADO, 18f).apply { gravity = Gravity.CENTER })
            k.poner(ranuras, v, alto = k.dp(56), peso = 1f)
        }
        k.poner(ps, ranuras)
        val faltan = atacables.filter { it.id !in elegidas }
        if (atacables.isEmpty()) k.poner(ps, k.rotulo("AÚN NO TIENES SKILLS DE ATAQUE QUE EL BOT SEPA USAR", Hud.APAGADO, 10f))
        else if (faltan.isNotEmpty()) k.poner(ps, k.envolver(faltan.map { s ->
            k.ficha("+ ${s.nombre} ${s.nivel}", discontinua = true, tinta = Hud.TENUE) {
                if (elegidas.size >= 5) aviso("Máximo 5 skills.") else { borrador = EditarConfig.skills(borrador!!, elegidas + s.id); mostrar(Pestana.BOT) }
            }
        }))
        k.poner(col, ps)

        // Recoger y evitar
        val pr = k.panel(gap = 10)
        val (recoge, radio) = EditarConfig.recogerDe(c)
        val lr = k.fila()
        k.poner(lr, k.rotulo("RECOGER BOTÍN · RADIO"), peso = 1f)
        k.poner(lr, k.numeroEntrada(radio) { v -> borrador = EditarConfig.recoger(borrador!!, EditarConfig.recogerDe(borrador!!).first, v.coerceIn(1, 20)) }, k.dp(64), k.dp(40))
        k.poner(lr, k.interruptor(recoge) { si -> borrador = EditarConfig.recoger(borrador!!, si, EditarConfig.recogerDe(borrador!!).second); mostrar(Pestana.BOT) }, k.dp(48), k.dp(28))
        k.poner(pr, lr)
        k.poner(pr, k.rotulo("EVITAR EN ESTE MAPA"))
        val evitados = EditarConfig.evitadosDe(c)
        val delMapa = Registro.monstruos
        if (delMapa.isEmpty()) k.poner(pr, k.rotulo("APARECEN EN UN MAPA DE CAZA (AHORA: ${Registro.mapaActual.ifBlank { "?" }})", Hud.APAGADO, 10f))
        else k.poner(pr, k.envolver(delMapa.map { m ->
            val si = m.especie in evitados
            k.ficha(m.nombre + if (si) " ✕" else "", if (si) Hud.ROJO else Hud.LINEA2, if (si) Hud.ROJO_SUAVE else Hud.TINTA) {
                val l = EditarConfig.evitadosDe(borrador!!)
                borrador = EditarConfig.evitar(borrador!!, if (si) l - m.especie else l + m.especie); mostrar(Pestana.BOT)
            }
        }))
        k.poner(pr, k.rotulo("TOCA UN MONSTRUO PARA EVITARLO O VOLVER A CAZARLO", Hud.APAGADO, 9.5f))
        k.poner(col, pr)

        // Acciones fijas abajo
        val barra = k.fila(8).apply { setPadding(k.dp(16), k.dp(8), k.dp(16), k.dp(8)); setBackgroundColor(Hud.FONDO) }
        k.poner(barra, k.boton("Guardar en el juego", alto = 50) {
            val b = borrador ?: return@boton
            orden("Guardar config") { it.guardarConfig(b) }
            aviso("Guardando… el resultado sale en el registro.")
        }, peso = 2f)
        k.poner(barra, k.botonLinea("Deshacer", alto = 50) { borrador = null; mostrar(Pestana.BOT) }, peso = 1f)
        pie.addView(barra)
        k.poner(col, k.botonLinea("Volver a la config de la primera conexión", Hud.LINEA, Hud.TENUE, 44) {
            val o = Registro.configOriginal ?: return@botonLinea
            orden("Volver a la config de antes") { it.guardarConfig(o) }
            aviso("Vuelvo a la primera config que vio la app.")
        })
    }

    private fun elegirBuild(b: roidle.nucleo.Build?) {
        val yo = Registro.nombrePersonaje
        if (yo.isBlank()) { toast("Conéctate primero: la build se guarda para cada personaje."); return }
        // La misma build: si la había elegido la app sola, tocarla la confirma como tuya (el cambio de clase solo sigue la tuya).
        if (b?.id == Preferencias.build(this, yo) && b != null && Preferencias.buildElegidaPorTi(this, yo)) return
        Preferencias.guardarBuild(this, yo, b?.id)
        ServicioCaza.orden { it.seguirBuild(b) }; Autopiloto.build = b
    }

    // ── Misiones ────────────────────────────────────────────────────────────────────────────────

    private fun armarMisiones(col: LinearLayout) {
        val datos = Registro.misiones
        val actualizar = k.botonLinea("Actualizar", Hud.CIAN, Hud.CIAN, 40) { orden("Pedir misiones") { it.pedirMisiones() } }
        if (datos == null) {
            cabecera(col, "CONTRATOS", "Misiones", actualizar)
            vacio(col, if (Registro.paso == Paso.CAZANDO) "Pidiendo tus misiones al servidor…" else "Las misiones las manda el servidor al conectar. Conéctate en «Estado».")
            return
        }
        cabecera(col, "CONTRATOS · ${datos.aceptadas}${datos.maximoAceptadas?.let { " DE $it" } ?: ""} ACEPTADOS", "Misiones", actualizar)
        val lista = datos.misiones
        val grupos = listOf(
            "EN CURSO" to lista.filter { it.grupo == "Listas para entregar" || it.grupo == "En curso" }.sortedBy { if (it.lista) 0 else 1 },
            "DISPONIBLES" to lista.filter { it.grupo == "Disponibles" || it.grupo == "Bloqueadas" }.sortedBy { if (it.grupo == "Bloqueadas") 1 else 0 },
            "HECHAS" to lista.filter { it.grupo == "Terminadas" },
        )
        panelHistoria(col)
        panelPiloto(col, datos)
        k.poner(col, k.segmentos(grupos.map { "${it.first} ${it.second.size}" }, grupoMisiones) { grupoMisiones = it; mostrar(Pestana.MISIONES) })
        val del = grupos[grupoMisiones].second
        if (del.isEmpty()) { vacio(col, when (grupoMisiones) { 0 -> "No tienes misiones en curso. Mira las disponibles."; 1 -> "No hay misiones disponibles ahora."; else -> "Aún no terminas misiones." }); return }
        del.take(if (grupoMisiones == 2) 15 else 60).forEach { m -> tarjetaMision(col, m, datos) }
    }

    /** La Historia del juego: el paso actual, «Hacer la historia» y la pregunta de la escena si la hay. */
    private fun panelHistoria(col: LinearLayout) {
        val h = Registro.historia ?: return
        val pasoH = h.actual
        val p = k.panel(Hud.AMBAR, gap = 8)
        val cab = k.fila()
        k.poner(cab, k.rotulo("HISTORIA · ${h.capitulo}"), peso = 1f)
        k.poner(cab, k.rotulo("${h.pasos.count { it.estado == "feito" }}/${h.pasos.size} PASOS", Hud.AMBAR), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, cab)
        if (pasoH == null) { k.poner(p, k.texto("Capítulo terminado. Espera el siguiente.", Hud.TENUE, 13f)); k.poner(col, p); return }
        val l = k.fila()
        k.poner(l, k.texto(pasoH.titulo, Hud.TINTA, 16.5f, Hud.titulo()), peso = 1f)
        if (pasoH.total != null && pasoH.total!! > 0) k.poner(l, k.texto("${pasoH.actual ?: 0}/${pasoH.total}", Hud.AMBAR, 14f, Hud.monoNegrita()), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, l)
        k.poner(p, k.rotulo(when (pasoH.tipo) { "cena" -> "ESCENA: DIÁLOGO CON UN NPC"; "cacar" -> "CAZAR" + (pasoH.mapaNombre?.let { " · $it" } ?: ""); "obter" -> "CONSEGUIR"; "missao" -> "MISIÓN"; else -> pasoH.tipo.uppercase() }, Hud.TENUE, 10f))
        pasoH.recusa?.let { k.poner(p, k.texto(it, Hud.ROJO_SUAVE, 12.5f)) }
        val esc = Registro.escena
        if (esc != null && esc.id == pasoH.cenaId && !esc.vista) {
            if (esc.npc.isNotBlank()) k.poner(p, k.rotulo(esc.npc, Hud.AMBAR, 10.5f))
            esc.falas.takeLast(2).forEach { k.poner(p, k.texto("«$it»", Hud.TINTA, 13f)) }
            if (esc.pideEleccion) {
                k.poner(p, k.texto(esc.pregunta ?: "Elige:", Hud.AMBAR, 14f, Hud.titulo()))
                esc.opciones.forEach { (id, rotulo) ->
                    k.poner(p, k.botonLinea(rotulo, Hud.AMBAR, Hud.TINTA, 46) { orden("Elegir") { it.verEscena(esc.id, id) }; aviso("Elegiste: $rotulo") })
                }
            }
        }
        val enCola = PilotoDeMisionesId in Registro.piloto.cola
        if (enCola) k.poner(p, k.rotulo("EL PILOTO HACE LA HISTORIA: ESCENAS, PASOS Y CACERÍAS", Hud.CIAN, 10.5f))
        else k.poner(p, k.boton("Hacer la historia", Hud.AMBAR, Hud.AMBAR_OSCURO, 46) { hacer(PilotoDeMisionesId) })
        k.poner(col, p)
    }

    private val PilotoDeMisionesId = roidle.nucleo.PilotoDeMisiones.HISTORIA

    /** El piloto: qué misión está haciendo, en qué paso va y las que siguen. */
    private fun panelPiloto(col: LinearLayout, datos: roidle.nucleo.ListaDeMisiones) {
        val piloto = Registro.piloto
        if (piloto.cola.isEmpty()) {
            k.poner(col, k.rotulo("TOCA «HACER» EN UNA O VARIAS MISIONES: LA APP LAS ACEPTA, CAZA CADA OBJETIVO Y LAS ENTREGA SOLA", Hud.APAGADO, 10f))
            return
        }
        val p = k.panel(Hud.CIAN, corte = true, pad = 14, gap = 8)
        val cab = k.fila()
        k.poner(cab, k.rotulo("PILOTO DE MISIONES"), peso = 1f)
        k.poner(cab, k.rotulo(if (piloto.pausado) "EN PAUSA" else "EN MARCHA", if (piloto.pausado) Hud.AMBAR else Hud.CIAN), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, cab)
        val actual = piloto.actual?.let { id -> datos.misiones.firstOrNull { it.id == id } }
        k.poner(p, k.texto(actual?.nombre ?: if (piloto.actual == PilotoDeMisionesId) "Historia · ${Registro.historia?.capitulo ?: ""}" else piloto.actual ?: "", Hud.TINTA, 20f, Hud.titulo()))
        if (Registro.pilotoTexto.isNotBlank()) k.poner(p, k.texto(Registro.pilotoTexto, Hud.CIAN, 13f, Hud.mono()))
        actual?.let { m ->
            val total = m.objetivos.mapNotNull { it.total }.sum()
            val hecho = m.objetivos.mapNotNull { o -> o.actual?.let { minOf(it, o.total ?: it) } }.sum()
            if (total > 0) {
                val l = k.fila(); k.poner(l, k.rotulo("PROGRESO"), peso = 1f); k.poner(l, k.rotulo("$hecho/$total", Hud.TINTA), ViewGroup.LayoutParams.WRAP_CONTENT)
                k.poner(p, l); k.poner(p, k.barra(hecho.toFloat() / total, Hud.CIAN, 6))
            }
        }
        val siguen = piloto.cola.drop(1).map { id -> if (id == PilotoDeMisionesId) "Historia" else datos.misiones.firstOrNull { it.id == id }?.nombre ?: id }
        if (siguen.isNotEmpty()) k.poner(p, k.rotulo("SIGUEN: " + siguen.joinToString(" · "), Hud.TENUE, 10f))
        val acc = k.fila(6)
        k.poner(acc, k.botonLinea(if (piloto.pausado) "Reanudar" else "Pausar", Hud.CIAN, Hud.CIAN, 44) {
            piloto.pausado = !piloto.pausado; ServicioCaza.pilotear(); mostrar(Pestana.MISIONES)
        }, peso = 1f)
        k.poner(acc, k.botonLinea("Detener", Color.parseColor("#5A2A2A"), Hud.ROJO_SUAVE, 44) {
            piloto.limpiar(); Registro.pilotoTexto = ""; ServicioCaza.pilotear(); mostrar(Pestana.MISIONES)
        }, peso = 1f)
        k.poner(p, acc)
        k.poner(col, p)
    }

    private fun hacer(id: String) {
        Registro.piloto.agregar(id)
        Registro.piloto.pausado = false
        if (!ServicioCaza.pilotear()) aviso("Conéctate primero: el piloto trabaja mientras la app está conectada.")
        mostrar(Pestana.MISIONES)
    }

    private fun tarjetaMision(col: LinearLayout, m: roidle.nucleo.Mision, datos: roidle.nucleo.ListaDeMisiones) {
        val bloqueada = m.grupo == "Bloqueadas"
        val borde = when { m.lista -> Hud.AMBAR; m.aceptada -> Hud.CIAN; else -> Hud.LINEA }
        val p = k.panel(borde, gap = 8)
        if (bloqueada) p.alpha = 0.75f
        val f = k.fila()
        k.poner(f, k.texto(m.nombre, Hud.TINTA, 16.5f, Hud.titulo()), peso = 1f)
        val total = m.objetivos.mapNotNull { it.total }.sum(); val hecho = m.objetivos.mapNotNull { o -> o.actual?.let { minOf(it, o.total ?: it) } }.sum()
        when {
            m.lista -> k.poner(f, k.rotulo("LISTA", Hud.AMBAR, 11f), ViewGroup.LayoutParams.WRAP_CONTENT)
            bloqueada -> k.poner(f, Icono(this, "candado").apply { color = Hud.TENUE }, k.dp(20), k.dp(20))
            total > 0 -> k.poner(f, k.texto("$hecho/$total", if (m.aceptada) Hud.CIAN else Hud.TENUE, 14f, Hud.monoNegrita()), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        k.poner(p, f)
        when (m.tipo) {
            "tablero" -> "TABLERO DE MISIONES"; "eden" -> "EDEN · EQUIPAMIENTO"; "jornada" -> "JORNADA DE MIDGARD"
            "arma" -> "MISIÓN DE ARMA"; "taekwon" -> "MISIÓN TAEKWON"; else -> null
        }?.let { k.poner(p, k.rotulo(it + (m.descripcion.takeIf { d -> m.tipo == "eden" && d.isNotBlank() }?.let { d -> " · ${d.uppercase()}" } ?: ""), Hud.AMBAR, 10f)) }
        if (bloqueada) { m.descripcion.takeIf { it.isNotBlank() }?.let { k.poner(p, k.texto(it, Hud.TENUE, 12.5f).apply { maxLines = 3 }) } }
        m.objetivos.forEach { o ->
            val c = k.columna(3)
            val l = k.fila()
            k.poner(l, k.texto(o.texto, if (o.completo) Hud.CIAN else Hud.TINTA, 13f), peso = 1f)
            if (o.progreso().isNotEmpty()) k.poner(l, k.rotulo(o.progreso(), Hud.TENUE, 11f), ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(c, l)
            if (o.total != null && o.total!! > 0 && m.aceptada) k.poner(c, k.barra(((o.actual ?: 0).toFloat() / o.total!!), Hud.CIAN))
            k.poner(p, c)
        }
        if (m.recompensas.isNotEmpty()) k.poner(p, k.rotulo("RECOMPENSA: " + m.recompensas.joinToString(" · "), Hud.TENUE, 10f))

        // El piloto: «Hacer» la deja en sus manos (aceptar, cazar cada objetivo y entregar).
        val enCola = Registro.piloto.cola.indexOf(m.id)
        val sePuedeHacer = !bloqueada && (m.lista || m.aceptada || m.sePuedeAceptar || (!m.ejecutable && m.estado == "disponivel"))
        if (enCola >= 0) {
            val l = k.fila(6)
            k.poner(l, k.rotulo(if (enCola == 0) "EL PILOTO LA ESTÁ HACIENDO" else "EN LA COLA DEL PILOTO · #${enCola + 1}", Hud.CIAN, 10.5f), peso = 1f)
            k.poner(l, k.botonLinea("Quitar", Hud.LINEA2, Hud.TENUE, 40) { Registro.piloto.quitar(m.id); ServicioCaza.pilotear(); mostrar(Pestana.MISIONES) }, ViewGroup.LayoutParams.WRAP_CONTENT)
            k.poner(p, l)
        } else if (sePuedeHacer) {
            k.poner(p, k.boton("Hacer: aceptar, cazar y entregar sola", alto = 46) { hacer(m.id) })
        }

        val destino = m.destino
        when {
            m.lista && m.armas.size > 1 -> {
                k.poner(p, k.texto("Elige el arma de recompensa:", Hud.AMBAR, 14f, Hud.titulo()))
                m.armas.forEach { (item, nombreArma) ->
                    k.poner(p, k.botonLinea(nombreArma, Hud.AMBAR, Hud.TINTA, 46) { orden("Recibir") { it.misionV2("receber", m.id, item) }; aviso("Recibes: $nombreArma") })
                }
            }
            m.lista -> k.poner(p, k.boton("Entregar" + (m.recompensas.firstOrNull()?.let { " · $it" } ?: ""), Hud.AMBAR, Hud.AMBAR_OSCURO) { orden("Entregar") { it.mision("finalizar", m.id) } })
            m.aceptada -> {
                val acc = k.fila(6)
                if (destino != null) {
                    val (_, ignorar) = roidle.nucleo.LectorDeMisiones.aQuienAtacar(destino, Registro.catalogo)
                    k.poner(acc, k.boton("Ir a cazar · ${destino.mapaNombre ?: destino.mapa}") {
                        val config = Registro.config?.let { EditarConfig.evitar(it, ignorar.map { x -> x.id }) }
                        Registro.objetoBuscado = destino.itemId
                        orden("Ir a cazar para «${m.nombre}»") { Autopiloto.marcarViajeManual(); it.viajarYCazar(destino.mapa!!, config) }
                        mostrar(Pestana.ESTADO)
                    }.apply { maxLines = 1 }, peso = 2f)
                }
                k.poner(acc, k.botonLinea("Abandonar", Color.parseColor("#5A2A2A"), Hud.ROJO_SUAVE) { orden("Abandonar") { it.mision("abandonar", m.id) } }, peso = 1f)
                k.poner(p, acc)
            }
            m.sePuedeAceptar && !datos.sinVaga -> k.poner(p, k.boton("Aceptar") { orden("Aceptar") { it.mision("iniciar", m.id) } })
            m.sePuedeAceptar && datos.sinVaga -> k.poner(p, k.rotulo("SIN VAGA: ENTREGA O ABANDONA OTRA PARA ACEPTARLA", Hud.AMBAR, 10f))
            !m.aceptada && !m.ejecutable && m.estado == "disponivel" -> k.poner(p, k.rotulo("SE HACE HABLANDO CON EL NPC DENTRO DEL JUEGO", Hud.TENUE, 10f))
        }
        k.poner(col, p)
    }

    // ── Registro ────────────────────────────────────────────────────────────────────────────────

    private fun tipoDeLinea(t: String): Pair<String, Int> = when {
        t.startsWith("Build:") -> "BUILD" to Hud.CIAN
        Regex("Detenida|falló|falla|no aceptó|no dejó|error|murió|Muerte|lleva 35 s|rechaz", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "ALERTA" to Hud.ROJO
        Regex("Cayó|recog|Refino", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "BOTÍN" to Hud.AMBAR
        Regex("Viajo|Llegué|Cambio de mapa|Canales|Entré al mapa", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "MAPA" to Hud.AZUL
        Regex("bot|config|Motor", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "BOT" to Hud.AZUL
        Regex("Misión|Misiones", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "MISIÓN" to Hud.CIAN
        else -> "RED" to Hud.TENUE
    }

    private fun armarRegistro(col: LinearLayout) {
        val crudas = Registro.bitacora(300).lines().filter { it.isNotBlank() }
        val todas = if (registroTecnico) crudas else roidle.nucleo.BitacoraCompacta.seleccionar(crudas, 100)
        val copiar = k.botonLinea("Copiar resumen", Hud.CIAN, Hud.CIAN, 40) {
            val pp = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            pp.setPrimaryClip(ClipData.newPlainText("RO Idle", Registro.todo()))
            aviso("Copiado. Pégalo en el chat.")
        }
        cabecera(col, "${todas.size} EVENTOS", "Registro", copiar)
        val controles = k.fila(8)
        k.poner(controles, k.botonLinea(if (registroTecnico) "Ver resumen" else "Ver técnico", Hud.LINEA, Hud.TENUE, 36) {
            registroTecnico = !registroTecnico; mostrar(Pestana.REGISTRO)
        }, peso = 1f)
        k.poner(controles, k.botonLinea("Copiar diagnóstico", Hud.LINEA, Hud.TENUE, 36) {
            val pp = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            pp.setPrimaryClip(ClipData.newPlainText("RO Idle diagnóstico", Registro.todo(detallado = true)))
            aviso("Diagnóstico técnico copiado.")
        }, peso = 1f)
        k.poner(col, controles)
        if (registroTecnico) armarObservados(col)
        val tipos = todas.map { it to tipoDeLinea(it.substringAfter("  ")) }
        val alertas = tipos.count { it.second.first == "ALERTA" }
        val filtros = listOf("TODO", "BOT", "MAPA", "BOTÍN", "BUILD", "ALERTA")
        k.poner(col, k.envolver(filtros.map { f ->
            val si = f == filtroRegistro
            val etiqueta = if (f == "ALERTA") "ALERTAS $alertas" else f
            k.ficha(etiqueta, if (f == "ALERTA") Color.parseColor("#5A2A2A") else Hud.LINEA2, if (si) Hud.CIAN_OSCURO else if (f == "ALERTA") Hud.ROJO_SUAVE else Hud.TINTA,
                if (si) Hud.CIAN else Color.TRANSPARENT) { filtroRegistro = f; mostrar(Pestana.REGISTRO) }.apply { typeface = Hud.mono(); textSize = 11f }
        }))
        val caja = k.columna(0).apply {
            background = Recorte(Hud.FONDO_NAV, Hud.LINEA, 0f, false, false, k.dpf(1f))
            setPadding(0, k.dp(8), 0, k.dp(8))
        }
        val visibles = tipos.filter { filtroRegistro == "TODO" || it.second.first == filtroRegistro }.takeLast(150).reversed()
        if (visibles.isEmpty()) k.poner(caja, k.texto("  Aún no hay nada aquí.", Hud.TENUE, 12f, Hud.mono()))
        visibles.forEach { (linea, tipo) ->
            val hora = linea.substringBefore("  ")
            val txt = linea.substringAfter("  ")
            val sb = SpannableStringBuilder()
            sb.append(tipo.first); sb.setSpan(ForegroundColorSpan(tipo.second), 0, sb.length, 0)
            sb.append(" "); sb.append(txt)
            val f = k.fila(8).apply {
                setPadding(k.dp(10), k.dp(3), k.dp(10), k.dp(3)); gravity = Gravity.TOP
                if (tipo.first == "ALERTA") setBackgroundColor(Hud.ROJO_FONDO)
            }
            k.poner(f, k.texto(hora, Hud.APAGADO, 11.5f, Hud.mono()), k.dp(62))
            k.poner(f, k.texto(sb, Hud.TINTA, 11.5f, Hud.mono()).apply { setTextIsSelectable(true) }, peso = 1f)
            k.poner(caja, f)
        }
        k.poner(col, caja)
    }

    // ── Órdenes ─────────────────────────────────────────────────────────────────────────────────

    private fun orden(que: String, accion: (roidle.nucleo.Sesion) -> Unit) {
        if (Registro.paso != Paso.CAZANDO || !ServicioCaza.orden(accion)) aviso("$que: primero conéctate y espera a entrar al mapa.")
    }

    @SuppressLint("BatteryLife")
    private fun pedirPermisos() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        val energia = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!energia.isIgnoringBatteryOptimizations(packageName)) {
            try { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) }
            catch (e: Exception) { Registro.anotar("No pude pedir que la app quede fuera del ahorro de batería (${e.javaClass.simpleName}). Hazlo a mano en Ajustes › Batería.") }
        }
    }

    private fun aviso(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
}
