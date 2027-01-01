package roidle.app

import roidle.caza.BuildConfigLite
import android.Manifest
import android.annotation.SuppressLint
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
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import roidle.nucleo.Cuenta
import roidle.nucleo.ListaDeCuentas
import roidle.nucleo.EditarConfig
import roidle.nucleo.Paso

/**
 * La app (v1.201, diseño «noche y oro»): las pantallas son de Compose ([roidle.app.ui.RoApp]) y las llena [ControladorUi] con lo que
 * pasa de verdad. Aquí quedan el arranque, los diálogos (jugar a mano, líder en el navegador, agregar cuenta, cargar perfil) y los
 * paneles de antes que todavía no tienen diseño nuevo: se abren en Ajustes › Más ajustes ([crearPanel]).
 */
/** El juego en el navegador (para jugar a mano). */
private const val URL_JUEGO = "https://play.roclassicidle.com.br"

class MainActivity : ComponentActivity() {
    private lateinit var k: Piezas
    /** Las pantallas nuevas con los datos reales (también arma y repinta los paneles de «Más ajustes»). */
    internal lateinit var controlador: ControladorUi
        private set

    // Misiones
    private var grupoMisiones = 0

    /** Cuándo tocaste o deslizaste un panel de antes: mientras tanto no se repinta solo (el toque se perdería). */
    @Volatile internal var ultimoToque = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Hud.cargar(this)
        k = Piezas(this)
        Registro.reglasDeVenta = Preferencias.reglasDeVenta(this)
        Registro.culinariaActiva = Preferencias.culinariaAutomatica(this)
        // Lo guardado del autopiloto (reserva de zeny, horas, mejora mínima…) antes de la primera conexión: si no, un toque en Bot
        // (como «Todo automático») guardaba los valores de fábrica encima de los tuyos.
        if (!Autopiloto.cargado) try { Preferencias.cargarAutopiloto(this) } catch (e: Exception) { }
        // El mapa fijado de la principal se guarda al cambiar (v1.274): sigue fijado al volver a abrir la app.
        val app = applicationContext
        Autopiloto.alCambiarFijado = { Preferencias.guardarMapaFijadoPrincipal(app) }
        Thread { try { Preferencias.cargarCodex(applicationContext) } catch (e: Exception) { } }.start()
        roidle.nucleo.CatalogoOficial.precargar()
        BuildConfigLite.version = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" }
        window.statusBarColor = Hud.FONDO
        window.navigationBarColor = Hud.FONDO_NAV
        controlador = ControladorUi(this)
        controlador.refrescarYa()
        setContent { roidle.app.ui.RoTheme { roidle.app.ui.RoApp(controlador) } }
    }

    override fun onResume() {
        super.onResume()
        Registro.escuchar { controlador.refrescar() }
        controlador.refrescarYa()
        // «Crear cuenta» (v1.259): al volver de la página de registro, la app sigue con el personaje.
        controlador.alVolver()
        // Las versiones nuevas (v1.204): al abrirla, si pasaron 3 h desde la última búsqueda. Mientras la miras no se instala sola.
        Actualizador.enPantalla = true
        Actualizador.buscar(this)
    }

    override fun onPause() {
        Registro.escuchar(null)
        Actualizador.enPantalla = false
        super.onPause()
    }

    override fun onStart() {
        super.onStart()
        Actualizador.pantallasVisibles++
        // Llevando un grupo en dos teléfonos (v1.386), mientras esto se ve el otro cuenta cómo están los suyos.
        MandoEntreTelefonos.aLaVista = true
    }

    override fun onStop() {
        super.onStop()
        Actualizador.pantallasVisibles--
        MandoEntreTelefonos.aLaVista = false
        // Sin el bot conectado no hay nada que interrumpir: si la versión nueva ya está bajada, se instala al salir. Al girar el teléfono
        // o al abrir el motor no es salir (v1.211: antes se instalaba y la app se cerraba en tus manos).
        if (!isChangingConfigurations) Actualizador.alSalir(this)
    }

    // ── Los paneles de «Más ajustes» ─────────────────────────────────────────────────────────────

    /** Un panel de antes para la hoja de «Más ajustes»: su ScrollView y la columna donde se arma. */
    internal fun crearPanel(a: roidle.app.ui.Avanzado): Pair<View, LinearLayout> {
        val scroll = ScrollView(this).apply {
            isFillViewport = true; isVerticalScrollBarEnabled = false
            // Mientras lo tocas o deslizas, no se repinta solo (se repinta un momento después de soltarlo).
            setOnTouchListener { _, _ -> ultimoToque = System.currentTimeMillis(); false }
            setOnScrollChangeListener { _, _, _, _, _ -> ultimoToque = System.currentTimeMillis() }
        }
        val col = k.columna(10).apply { setPadding(k.dp(16), k.dp(4), k.dp(16), k.dp(28)) }
        llenarPanel(a, col)
        scroll.addView(col)
        return scroll to col
    }

    internal fun llenarPanel(a: roidle.app.ui.Avanzado, col: LinearLayout) {
        try {
            when (a) {
                roidle.app.ui.Avanzado.GRUPO -> armarGrupo(col)
                roidle.app.ui.Avanzado.AUTOPILOTO -> { armarComoVa(col); armarLoQueConviene(col); armarAjustesAutopiloto(col); armarPase(col) }
                roidle.app.ui.Avanzado.MISIONES -> armarMisiones(col)
                roidle.app.ui.Avanzado.PROGRESION -> armarProgresion(col)
                // Tiene su pantalla (v1.385, [roidle.app.ui.GuiaDeBuilds]).
                roidle.app.ui.Avanzado.BUILDS -> Unit
                roidle.app.ui.Avanzado.VENTA -> armarVenta(col)
                roidle.app.ui.Avanzado.PERFILES -> armarPerfiles(col)
                roidle.app.ui.Avanzado.DIAGNOSTICO -> armarDiagnostico(col)
            }
        } catch (e: Exception) {
            Registro.anotar("Pantalla: no pude armar «${a.titulo}» (${e.javaClass.simpleName}: ${e.message}).")
            vacio(col, "No pude mostrar esto ahora. Lo anoté en el Registro.")
        }
    }

    /** Lo que cambia lo que muestra cada panel: si cambió, se repinta solo (como mucho cada 3 s y nunca mientras lo tocas o escribes). */
    internal fun firmaPanel(a: roidle.app.ui.Avanzado): String = when (a) {
        roidle.app.ui.Avanzado.GRUPO -> grupoFirma()
        roidle.app.ui.Avanzado.AUTOPILOTO -> "${AjustesDelGrupo.porQueNo}|${Autopiloto.calculadoEn}|${Autopiloto.calculando}|${Autopiloto.acciones.size}|${Autopiloto.estadoMapa}|" +
            "${Autopiloto.estadoProgresion}|${Autopiloto.estadoForja}|${Autopiloto.ultimoError}|${Autopiloto.mapaFijado}|" + paseFirma()
        roidle.app.ui.Avanzado.MISIONES -> "${System.identityHashCode(Registro.misiones)}|${Registro.pilotoTexto}|${Registro.piloto.cola}|${Registro.piloto.pausado}|" +
            "${System.identityHashCode(Registro.historia)}|${System.identityHashCode(Registro.escena)}|${Registro.paso}"
        roidle.app.ui.Avanzado.VENTA -> "${AjustesDelGrupo.porQueNo}|${Registro.tiendaEnCurso}|${Registro.mandadoTexto}|${Registro.mochila.size}|${Registro.paso}"
        roidle.app.ui.Avanzado.PERFILES, roidle.app.ui.Avanzado.BUILDS -> ""
        roidle.app.ui.Avanzado.PROGRESION, roidle.app.ui.Avanzado.DIAGNOSTICO -> (System.currentTimeMillis() / 3000).toString()
    }

    /** Lo que antes repintaba la pestaña: ahora el panel abierto y las pantallas nuevas. */
    private fun repintar() {
        controlador.repintarPanel()
        controlador.refrescarYa()
    }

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

    private fun miles(v: Double) = "%,.0f".format(v)
    private fun miles(v: Long) = "%,d".format(v)
    private fun nombreDe(id: Int) = Registro.datos.objeto(id)?.nombre ?: "Objeto $id"

    // ── Objetivos, progresión y combate observado ───────────────────────────────────────────────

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

    /** Sus objetivos: cambio de clase, cursos del Eden, pase de batalla, praças y álbum (solo lo que tenga). */
    private fun bloqueObjetivos(col: LinearLayout, x: Personaje) {
        val lineas = ArrayList<Triple<String, String, Int>>()
        // Lo que caza ahora el piloto de la principal (que lleva al grupo) y para quién: lo de un acompañante es «grupo:ranura:misión»
        // (su curso del Eden, su prueba de clase y, desde v1.264, su Historia y sus misiones).
        val actual = Registro.pilotoMision?.takeIf { Registro.paso == Paso.CAZANDO && Caza.ranurasIndividuales == null }
        val delGrupo = delGrupoEnElPiloto(actual)
        val deRanura = delGrupo?.first
        val que = delGrupo?.second ?: DelGrupo.EDEN
        val queCaza = Registro.pilotoTexto
        val nombreActual = queCaza.substringAfter('«', "").substringBefore('»', "").ifBlank { null }
        when {
            x.ranura == null && deRanura != null && queCaza.isNotBlank() ->
                lineas += Triple("EL GRUPO CAZA ${que.mayusculas} DE ${(Acompanantes.quienEs(deRanura) ?: "otra de tus cuentas").uppercase()}", queCaza, Hud.CIAN)
            x.ranura != null && deRanura == x.ranura && queCaza.isNotBlank() ->
                lineas += Triple("EL GRUPO CAZA ${que.suyo.uppercase()} AHORA", queCaza, Hud.CIAN)
            x.ranura != null && x.eden().first.isNotEmpty() && actual != null ->
                lineas += Triple("SU CURSO ESPERA TURNO", "Ahora el grupo hace " + (nombreActual?.let { "«$it»" } ?: "otra misión") + "; después sigue el suyo.", Hud.TENUE)
        }
        // Su piloto de misiones (v1.264): su Historia y lo que hace igual que la principal.
        (x as? PersonajeAcompanante)?.a?.pilotoTexto?.takeIf { it.isNotBlank() }?.let { lineas += Triple("SU PILOTO DE MISIONES", it, Hud.TINTA) }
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
                (if (e.premiosListos > 0) " · ${e.premiosListos} premio${if (e.premiosListos == 1) "" else "s"} liberado${if (e.premiosListos == 1) "" else "s"}: los recojo" else ""), if (e.premiosListos > 0) Hud.AMBAR else Hud.TINTA)
        }
        Caza.estadoPracas().firstOrNull { it.first.equals(x.quien, true) }?.let { lineas += Triple("PLAZAS", it.second, Hud.TINTA) }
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

    /** El panel «Progresión» (v1.185): lo siguiente de cada parte del progreso del personaje y qué lo frena. */
    private fun bloqueProgresion(col: LinearLayout, x: Personaje) {
        val lineas = try { Registro.progresion(x, almacenes) } catch (e: Exception) { return }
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

    /** Lo técnico del combate (impactos, golpes, SP) de cada personaje: vive en el Registro, con «Ver técnico». */
    private fun armarObservados(col: LinearLayout) {
        if (Registro.activo && Caza.ranurasIndividuales == null)
            panelObservado(col, Registro.resumenObservado(), Registro.telemetria.ultimo(), Autopiloto.build, Registro.luchador()?.armaTipo, false, Registro.parametro("SP"), Registro.parametro("SP máximo"), Registro.nombrePersonaje)
        Acompanantes.conectados().forEach { a ->
            panelObservado(col, a.resumenObservado(), a.telemetria.ultimo(), a.build, a.luchador(Registro.datos)?.armaTipo, a.esApoyoPuro(), a.parametro("SP"), a.parametro("SP máximo"), a.quien())
        }
    }

    /**
     * «Líder en navegador» (v1.292: con todas tus cuentas): eliges las que conecta la app y escribes el personaje que juegas tú en el navegador;
     * las elegidas lo siguen. Así la app conecta hasta 5 (el lugar 0 es el de la que juegas tú): si eliges la de ese lugar, cambia de lugar con
     * una que no elegiste. Antes solo se podían elegir «acompañantes».
     */
    internal fun elegirAcompanantes() {
        val lugares = Credenciales.lugaresGuardados(this)
        if (lugares.isEmpty()) { aviso("Primero agrega una cuenta en Ajustes › Cuentas y grupos."); return }
        val r = Preferencias.reparto(this)
        // Cada una por su personaje, con su clase y su nivel (v1.377).
        val etiquetas = lugares.map { l -> quienEs(l).renglon + " · " + roidle.nucleo.TusGrupos.textoDeLugar(r, r.lugar(l)) }.toTypedArray()
        val marcadas = BooleanArray(lugares.size) { lugares.size == 1 }
        val selector = android.app.AlertDialog.Builder(this).setTitle("Cuentas que conecta la app")
            .setMultiChoiceItems(etiquetas, marcadas) { _, i, si -> marcadas[i] = si }
            .setNegativeButton("Cancelar", null).setPositiveButton("Continuar", null).show()
        selector.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            var seleccion = lugares.filterIndexed { i, _ -> marcadas[i] }
            if (seleccion.isEmpty()) { aviso("Elige al menos una cuenta."); return@setOnClickListener }
            if (seleccion.size > Acompanantes.MAX) { aviso("Elige hasta ${Acompanantes.MAX}: la que juegas en el navegador no la conecta la app."); return@setOnClickListener }
            selector.dismiss()
            if (0 in seleccion) {
                val libre = (1 until roidle.nucleo.TusGrupos.CUENTAS).first { it !in seleccion }
                Credenciales.intercambiar(this, 0, libre)
                Preferencias.guardarReparto(this, roidle.nucleo.TusGrupos.intercambiar(Preferencias.reparto(this), 0, libre))
                seleccion = seleccion.map { if (it == 0) libre else it }
            }
            // La que no elegiste, la primera: seguro la juegas tú.
            val sugerido = Credenciales.lugaresGuardados(this).firstOrNull { it !in seleccion }?.let { l -> quienEs(l) }?.takeIf { !it.porUsuario }?.nombre.orEmpty()
            elegirLiderExterno(seleccion.map { it - 1 }, sugerido)
        }
    }

    /** Quién es la cuenta del lugar [lugar]: su personaje, su clase y su nivel de la última vez que entró (v1.377). */
    private fun quienEs(lugar: Int): roidle.nucleo.QuienEs = Credenciales.quienEs(this, Credenciales.cuenta(this, lugar))

    private fun elegirLiderExterno(ranuras: List<Int>, sugerido: String) {
        val campo = k.campo("Nombre del personaje en el navegador", InputType.TYPE_CLASS_TEXT, sugerido)
        val elegidas = ranuras.map { quienEs(it + 1) }.filter { !it.porUsuario }.map { it.nombre }
        val dialogo = android.app.AlertDialog.Builder(this).setTitle("Líder del grupo")
            .setMessage("Abre en el navegador el personaje que vas a jugar y crea tu grupo. Si es público, tus cuentas entran solas; si es privado o cerrado, invítalas y aceptan (aunque el grupo se llame como sea).")
            .setView(campo).setNegativeButton("Cancelar", null).setPositiveButton("Conectar", null).show()
        dialogo.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val lider = campo.text.toString().trim()
            if (lider.isBlank() || lider.toIntOrNull() != null || elegidas.any { lider.equals(it, true) }) {
                campo.error = "Escribe el nombre del líder que jugarás en el navegador."
            } else {
                dialogo.dismiss()
                pedirPermisos()
                Caza.olvidarAMano(almacenes)
                Preferencias.guardarModoExterno(this, lider, ranuras.toSet())
                startForegroundService(Intent(this, ServicioCaza::class.java).setAction(ServicioCaza.ACCION_ACOMPANANTE)
                    .putExtra("ranuras", ranuras.toIntArray()).putExtra("lider", lider))
                Registro.activo = true
                repintar()
            }
        }
    }

    // ── Jugar a mano en el navegador ─────────────────────────────────────────────────────────────

    /**
     * Abre el sitio en una aplicación de navegador instalada. ACTION_VIEW entrega la URL al navegador
     * externo: el sitio se ejecuta con su motor, perfil y políticas reales, no dentro del WebView de RO Idle.
     * Android conserva la selección del usuario; el chooser permite elegir Chrome u otro navegador.
     */
    private fun abrirJuego() {
        val web = Intent(Intent.ACTION_VIEW, Uri.parse(URL_JUEGO)).addCategory(Intent.CATEGORY_BROWSABLE)
        try {
            startActivity(Intent.createChooser(web, "Abrir RO Classic Idle con"))
        } catch (e: android.content.ActivityNotFoundException) {
            aviso("No encontré un navegador instalado para abrir $URL_JUEGO.")
        } catch (e: Exception) {
            Registro.anotar("Navegador externo: no pude abrir el juego (${e.javaClass.simpleName}: ${e.message}).")
            aviso("No pude abrir el navegador. Revisa que tengas uno instalado.")
        }
    }

    /** Si la cuenta de [ranura] lleva uno de tus grupos con alguna otra cuenta (v1.306): al jugarla a mano, las de su grupo la siguen. */
    private fun lideraUnGrupo(ranura: Int): Boolean =
        roidle.nucleo.TusGrupos.papel(Preferencias.reparto(this), ranura + 1, Credenciales.lugaresGuardados(this)) is roidle.nucleo.TusGrupos.Papel.Lider

    /**
     * Confirma y suelta a [nombre] ([ranura] null = la del lugar 0, la que lleva el autopiloto) para jugarlo a mano: en la pantalla del juego de la app
     * entra directo a ese personaje con su misma sesión; en el navegador del teléfono hay que entrar con la cuenta.
     */
    internal fun jugarAMano(nombre: String, ranura: Int?) {
        val usuario = if (ranura == null) Credenciales.leer(this).usuario else Credenciales.leerAcompanante(this, ranura).usuario
        val demas = if (ranura == null) {
            if (Acompanantes.conectados().isNotEmpty()) "Tus otras cuentas siguen con la app: las de su grupo te siguen como líder (las verás a tu lado, apoyando y cazando) y las demás siguen con lo suyo."
            else "No hay otras cuentas conectadas: la app se detiene hasta que vuelvas."
        } else if (lideraUnGrupo(ranura)) "Tus otras cuentas siguen con la app: las de su grupo te siguen como líder sin salir del grupo del juego (las verás a tu lado, apoyando y cazando) y las demás siguen con lo suyo."
        else "Tus otras cuentas siguen con la app."
        android.app.AlertDialog.Builder(this).setTitle("Jugar a mano: $nombre")
            .setMessage("Una cuenta solo puede estar conectada en un lugar: la app suelta a $nombre y no lo reconecta hasta que toques «Volver al automático».\n\n" +
                "Su bot del servidor sigue cazando con lo que le dejó la app (si iba a la tienda o al refinador, queda apagado en la ciudad). Puedes pausarlo, moverte, aceptar misiones o cambiar lo que quieras. $demas\n\n" +
                "«Entrar al juego» abre el juego aquí, entra solo con la cuenta de $nombre, lo elige y te lo muestra ya en el mapa. «En el navegador» abre tu navegador; ahí entras tú con la cuenta ${usuario.ifBlank { "de $nombre" }}.")
            .setNegativeButton("Cancelar", null)
            .setNeutralButton("En el navegador") { _, _ ->
                val ok = if (ranura == null) Caza.soltarPrincipal() else Caza.soltarAcompanante(ranura)
                if (!ok) aviso("La app no está conectada; abro el juego igual.")
                abrirJuego()
                repintar()
            }
            .setPositiveButton("Entrar al juego") { _, _ ->
                // La app lo suelta (avisando al servidor) y la pantalla del juego entra sola con su cuenta y lo elige.
                val m = Caza.aMano(almacenes)
                val loTeniaLaApp = Registro.activo && (if (ranura == null) m.principal.isBlank() else ranura !in m.acompanantes)
                if (ranura == null) Caza.soltarPrincipal() else Caza.soltarAcompanante(ranura)
                JuegoActivity.abrir(this, nombre, ranura, recargar = loTeniaLaApp)
                repintar()
            }.show()
    }

    /**
     * «Ver en vivo» (v1.348): abre el juego para mirar a [nombre] ([ranura] null = la del lugar 0) mientras la app lo sigue llevando. No
     * suelta nada: la pantalla del juego no se conecta, muestra lo que le llega a la app ([EnVivoActivity]).
     */
    internal fun verEnVivo(nombre: String, ranura: Int?) {
        if (!Caza.loLlevaLaApp(ranura ?: -1)) { aviso("La app no tiene conectado a $nombre ahora: no hay nada que mirar."); return }
        if (!EnVivoActivity.soportado()) { aviso(EnVivoActivity.FALTA_WEBVIEW); return }
        android.app.AlertDialog.Builder(this).setTitle("Ver en vivo: $nombre")
            .setMessage("Abre el juego aquí para mirar a $nombre mientras la app lo sigue llevando: el autopiloto no cambia nada.\n\n" +
                "El juego deja una sola conexión por cuenta, así que esta pantalla no se conecta: muestra lo que el servidor le manda a la app. " +
                "Para que el servidor lo mande todo desde el principio, la app vuelve a entrar al mapa una vez (unos segundos, como una reconexión corta; el bot del juego sigue cazando). " +
                "Si $nombre está a medias de algo (una compra, un viaje, una Plaza, la Torre sin Fin), espera a que termine.\n\n" +
                "Es solo para mirar: puedes mover la cámara y abrir ventanas, pero lo que toques no llega al servidor. Para jugarlo tú, «Jugar a mano».")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Ver en vivo") { _, _ -> EnVivoActivity.abrir(this, nombre, ranura) }
            .show()
    }

    /** Lo que cambia el panel del grupo: nada que se mueva cada segundo (la vida o el peso), si no se rearmaba sin parar y se trababa. */
    private fun grupoFirma() = Registro.cupones.toString() + Acompanantes.lista.joinToString {
        it.nombre + it.paso + it.nivel + roidle.nucleo.Lugar.base(it.mapa) + it.botLigado + it.rol?.rol + it.build?.id + it.config?.toString()?.hashCode() + it.falta + it.avisoEntrada + it.grupo?.enGrupo
    } + "|" + Registro.grupo?.elegibles + "|" + Registro.grupo?.exp + Registro.grupo?.diferenciaEntrada + Registro.grupo?.itens + "|" + Registro.grupo?.miembros?.joinToString { it.nombre + roidle.nucleo.Lugar.base(it.mapa) + it.online }

    private fun paseFirma() = Registro.paseTexto + "|" + FarmeoDeEquipo.texto + "|" + Registro.paseCanalDiagnostico + "|" + Registro.paseManualDiagnostico + "|" + Preferencias.pruebaManualPase(this) + "|" + Preferencias.pruebaCanalPase(this) + "|" + Registro.pase?.hashCode() + "|" + Acompanantes.lista.joinToString { it.nombre + it.pase?.hashCode() }

    /** Las misiones del pase de batalla de cada personaje y cuál caza el grupo ahora (su interruptor está en Ajustes › Lo que hace solo). */
    private fun armarPase(col: LinearLayout) {
        val activo = Preferencias.paseActivo(this)
        val d = Registro.datos
        val personajes = listOf(Registro.nombrePersonaje.ifBlank { "Tu cuenta" } to Registro.pase) + Acompanantes.lista.filter { it.pase != null }.map { it.quien() to it.pase }
        val p = k.panel(gap = 8)
        val cab = k.fila()
        k.poner(cab, k.rotulo("PASE DE BATALLA · SUS MISIONES"), peso = 1f)
        k.poner(cab, k.rotulo(if (activo) "● LAS HACE EL GRUPO" else "● APAGADO", if (activo) Hud.CIAN else Hud.APAGADO, 10f), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, cab)
        // Con «Farmear el equipo» encendido y sin salida ahora, por qué (v1.223).
        if (Registro.paseTexto.isNotBlank()) k.poner(p, k.texto((if (FarmeoDeEquipo.salida != null) "Ahora, el equipo: " else if (Registro.objetivoDeCarta) "Ahora, una carta: " else "") + Registro.paseTexto, Hud.CIAN, 13f))
        else if (Preferencias.farmearEquipo(this) && FarmeoDeEquipo.texto.isNotBlank()) k.poner(p, k.texto("Farmear el equipo: " + FarmeoDeEquipo.texto, Hud.TENUE, 12.5f))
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
            // La app los recoge sola (v1.211, como «Coletar todos» de la Temporada), cazando y no más de una vez cada 10 min.
            if (e.premiosListos > 0) k.poner(p, k.texto("${e.premiosListos} premio${if (e.premiosListos == 1) "" else "s"} del pase listo${if (e.premiosListos == 1) "" else "s"}: la app los recoge sola mientras caza (como «Recoger todos» de la Temporada).", Hud.AMBAR, 11.5f))
        }
        if (personajes.all { it.second == null }) k.poner(p, k.texto(if (!activo) "Enciende «Misiones del Pase de Batalla» en Ajustes › Lo que hace solo para que hagan sus misiones de cazar." else if (Registro.paso == Paso.CAZANDO) "Pidiendo las misiones al servidor…" else "Conéctate para leer las misiones.", Hud.TENUE, 12f))
        k.poner(col, p)
    }

    // ── «¿Cómo funciona?» ─────────────────────────────────────────────────────────────────────

    /** Los «¿por qué?» abiertos. */
    private val porQueAbiertos = HashSet<String>()
    /** Un texto largo que solo se lee si lo pides: «¿Por qué?» lo abre y lo cierra. */
    private fun porQue(p: LinearLayout, clave: String, texto: String) {
        val abierto = clave in porQueAbiertos
        k.poner(p, k.rotulo(if (abierto) "▾ OCULTAR EXPLICACIÓN" else "▸ ¿CÓMO FUNCIONA?", Hud.CIAN, 10f).apply {
            minHeight = k.dp(40); gravity = Gravity.CENTER_VERTICAL; isClickable = true
            setOnClickListener { if (!porQueAbiertos.remove(clave)) porQueAbiertos += clave; repintar() }
        })
        if (abierto) k.poner(p, k.texto(texto, Hud.TENUE, 12f))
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
                if (!Caza.hacer(a)) toast("Conéctate primero.") else repintar()
            })
        }
        k.poner(col, pa)
    }

    // ── Autopiloto: cómo va y límites ─────────────────────────────────────────────────────────────

    /**
     * Los límites del autopiloto y «Recalcular ahora». Desde la v1.204 aquí ya no están el modo ni los interruptores (equipo, álbum,
     * Codex, praças, pase, cartas): eran una copia de los de Bot › Lo que hace la app, con otros nombres, y se veían contradecirse.
     */
    private fun armarAjustesAutopiloto(col: LinearLayout) {
        val pm = k.panel(gap = 10)
        k.poner(pm, k.rotulo("LÍMITES"))
        k.poner(pm, k.texto("Mapa, pociones y habilidades: ${Autopiloto.modo.texto}. El modo y cada interruptor se cambian en Ajustes › Lo que hace solo.", Hud.TENUE, 12.5f))
        // En un grupo en dos teléfonos (v1.386) valen los del que lo lleva: en el otro se ven, y se cambian allá.
        val fijos = AjustesDelGrupo.porQueNo
        fijos?.let { k.poner(pm, k.texto(it, Hud.AMBAR, 12.5f)) }
        fun numero(valor: Int, poner: (Int) -> Unit) = if (fijos != null) k.texto(valor.toString(), Hud.TENUE, 15f)
            else k.numeroEntrada(valor) { v -> if (AjustesDelGrupo.alTocarlas(almacenes) == null) { poner(v); Preferencias.guardarAutopiloto(this) } }
        val lim = k.fila(10)
        val cr = k.columna(2); k.poner(cr, k.rotulo("RESERVA DE ZENY (MILES)"))
        k.poner(cr, numero((Autopiloto.reserva / 1000).toInt()) { v -> Autopiloto.reserva = v.coerceAtLeast(0) * 1000L })
        val ct = k.columna(2); k.poner(ct, k.rotulo("SE PAGA EN MÁX. (HORAS)"))
        k.poner(ct, numero(Autopiloto.topeHoras.toInt()) { v -> Autopiloto.topeHoras = v.coerceIn(1, 200).toDouble() })
        val cm = k.columna(2); k.poner(cm, k.rotulo("MEJORA MÍN. (%)"))
        k.poner(cm, numero(Autopiloto.mejoraEquipoPct) { v -> Autopiloto.mejoraEquipoPct = v.coerceIn(2, 30) })
        k.poner(lim, cr, 0, peso = 1f); k.poner(lim, ct, 0, peso = 1f); k.poner(lim, cm, 0, peso = 1f)
        k.poner(pm, lim)
        // v1.356 (Angel: «no sé cómo configurar ese cálculo y puse eso»): para qué son y con qué quedarse, a la vista.
        k.poner(pm, k.texto("Son para lo que compra, no para lo que ya está en la mochila. Si no sabes qué poner, deja 50, 10 y 5.", Hud.TENUE, 12.5f))
        porQue(pm, "limites", "Reserva: el zeny que no toca al comprar ni al refinar, en miles; por cuenta vale la mayor entre ésta y el 25 % de su saldo.\n\n" +
            "Se paga en máx. y mejora mín.: un arma se compra sola si se paga en menos de esas horas de caza y le sube al menos ese % de EXP por hora (a quien " +
            "no sigue una build, también lo demás del equipo). Con un % muy bajo compra por mejoras que casi no se notan.\n\n" +
            "Lo demás de su build lo compra cuando le alcanza sin tocar la reserva. Lo que ya tiene en la mochila se lo pone gratis, sin mirar estos números.")
        k.poner(pm, k.botonLinea(if (Autopiloto.calculando) "Calculando…" else "Recalcular ahora", alto = 44) {
            if (!Caza.recalcularAutopiloto()) Autopiloto.calcular()
            repintar()
        })
        k.poner(col, pm)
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
            k.poner(pa2, k.texto("Viaje a vender: ~%.0f s · calibración del ritmo: %.2f · en el canal con más gente suele estar el %.0f%% de la gente del mapa".format(Autopiloto.segundosPorViaje, Registro.calibracion, mem.parteConMasGente * 100), Hud.TENUE, 12f))
            Registro.luchador()?.notasHabilidades?.takeIf { it.isNotEmpty() }?.let { k.poner(pa2, k.texto("Habilidades en el cálculo: " + it.joinToString(", "), Hud.TENUE, 12f)) }
            // Lo calcula el autopiloto en su hilo (v1.193): antes se recalculaba aquí, en el de la pantalla, y el diagnóstico tardaba en abrir.
            Autopiloto.notasBuffsGrupo.takeIf { it.isNotBlank() }?.let { k.poner(pa2, k.texto("Buffs del grupo en el cálculo — $it", Hud.TENUE, 12f)) }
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

        // Las runas (v1.223): lo que vale cada una para cada uno (medido con el motor) y lo medido de lo que cae.
        run {
            val pesos = roidle.nucleo.PesosDeRunas.medidos()
            val res = Registro.runasCaidas.resumen()
            if (pesos.isEmpty() && res.piezas == 0) return@run
            val pr = k.panel(gap = 6)
            k.poner(pr, k.rotulo("RUNAS Y ATRIBUTOS · LO QUE VALEN PARA CADA UNO Y LO QUE CAE"))
            pesos.forEach { (nombre, p) ->
                val t = roidle.nucleo.PesosDeRunas.texto(p).split(" · ").take(4).joinToString(" · ")
                if (t.isNotBlank()) k.poner(pr, k.texto("$nombre: $t", Hud.TENUE, 12f))
                // v1.225: lo que vale un punto de cada atributo en sus piezas y cartas.
                val a = roidle.nucleo.PesosDeRunas.textoAtributos(p).split(" · ").take(4).joinToString(" · ")
                if (a.isNotBlank()) k.poner(pr, k.texto("$nombre, un punto de: $a", Hud.TENUE, 12f))
            }
            if (pesos.isNotEmpty()) k.poner(pr, k.texto("Cuánto le sube la EXP por hora (en %) una runa Legendaria y un punto de cada atributo; la defensa, en puntos de DEF (entera para quien recibe los golpes). Con esto elige qué copia ponerse, qué pieza y qué carta, y qué vender.", Hud.APAGADO, 11f))
            res.lineas().forEach { k.poner(pr, k.texto(it, Hud.TENUE, 12f)) }
            k.poner(col, pr)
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
            Autopiloto.ruta?.takeIf { it.horasTotal > 0 }?.let { solo -> k.poner(pg, k.texto("Sin grupo, ${Registro.nombrePersonaje.ifBlank { "quien lo lleva" }}: ~%.0f h".format(Autopiloto.horasAl99(solo)), Hud.TENUE, 12f)) }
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
                // Lo que se compra y refina en el tramo (v1.272): el del plan a largo plazo, con la progresión de equipo; sin ella, lo del asesor.
                val compras = t.compras + Autopiloto.comprasDelPlan(t).let { l -> if (l.size > 4) l.take(4) + "${l.size - 4} más" else l }
                k.poner(pru, k.texto("Nv ${t.desde}–${t.hasta + 1}: ${t.nombreMapa} · ${if (t.horas >= 1) "%.0f h".format(t.horas) else "%.0f min".format(t.horas * 60)} · %,.0f EXP/h".format(t.expHora) +
                    (if (compras.isNotEmpty()) " · comprar " + compras.joinToString(", ") else ""), Hud.TINTA, 12f))
            }
            // Lo que vale el zeny en su plan (v1.272): con eso se elige el mapa.
            Autopiloto.precioZeny?.let { k.poner(pru, k.texto("Plan: " + it.texto().replaceFirstChar { c -> c.uppercase() } + ".", Hud.TENUE, 11.5f)) }
            if (r.tramos.size > 8) k.poner(pru, k.texto("… y ${r.tramos.size - 8} tramos más.", Hud.TENUE, 11.5f))
            r.notas.forEach { k.poner(pru, k.texto(it, Hud.APAGADO, 11f)) }
            k.poner(col, pru)
        }
    }

    private fun toast(t: String) = android.widget.Toast.makeText(this, t, android.widget.Toast.LENGTH_SHORT).show()

    /** Cómo está un grupo en el juego (lo que ve quien lo lleva): sus miembros, dónde está cada uno, el reparto y quiénes cuentan para el bono. */
    private fun textoDelGrupoEnElJuego(e: roidle.nucleo.EstadoDeGrupo?): String = when {
        e == null -> "Sin datos todavía (se pide cada 10–30 s con el grupo armado)."
        !e.enGrupo -> "No está en un grupo del juego."
        else -> e.miembros.joinToString("\n") { m -> "${if (m.lider) "★ " else "· "}${m.nombre} — ${if (!m.online) "desconectado" else (Registro.datos.mapas[m.mapa.substringBefore('@')]?.nombre ?: m.mapa) + " · canal " + roidle.nucleo.Lugar.canal(m.mapa, m.canal)}${if (!m.vivo) " (caído)" else ""}" } +
            "\nEXP: " + (when (e.exp) { 1 -> "partes iguales"; 0 -> "quien mata"; else -> "sin dato" }) + " · Botín: " + (when (e.itens) { 1 -> "bolsa común"; 0 -> "quien lo recoge"; else -> "sin dato" }) +
            (e.llamaAlViajar?.let { " · llamar al viajar: " + if (it) "sí" else "no" } ?: "") +
            // Quién puede entrar solo (v1.379).
            roidle.nucleo.VisibilidadDelGrupo.texto(e.visibilidad).let { if (it.isEmpty()) "" else "\nEn el Buscador de Grupos: «$it» (${roidle.nucleo.VisibilidadDelGrupo.quienEntra(e.visibilidad)})" } +
            (e.elegibles?.let { el -> "\nCuentan para el reparto: $el de ${e.miembros.size} (bono +${e.bonoPorElegibles[el] ?: roidle.nucleo.CazaEnGrupo.bonoDe(el)}%)" } ?: "")
    }

    /**
     * Grupo en el juego: detalles (v1.292; antes «Grupo y acompañantes», con las cuentas, el líder y las reglas: eso se elige ahora en
     * Ajustes › Cuentas y grupos). Aquí: lo de todos tus grupos (los otros personajes tuyos, la diferencia de nivel para entrar), cómo está
     * cada grupo en el juego y la ficha de cada cuenta que conecta la app.
     */
    private fun armarGrupo(col: LinearLayout) {
        val g = Preferencias.grupo(this)
        val r = Preferencias.reparto(this)
        val cuentas = Credenciales.lugaresGuardados(this)
        val armados = r.armados(cuentas)
        cabecera(col, "GRUPO EN EL JUEGO", "Detalles", k.rotulo("● " + when (armados.size) { 0 -> "SIN GRUPOS"; 1 -> "1 GRUPO"; else -> "${armados.size} GRUPOS" },
            if (armados.isEmpty()) Hud.APAGADO else Hud.CIAN, 11f))
        val p = k.panel(gap = 10)
        k.poner(p, k.texto("En qué grupo va cada cuenta, quién lo lleva, su nombre y sus reglas (EXP, botín) se eligen en Ajustes › Cuentas y grupos. " +
            "Quien lleva cada grupo lo crea, invita a las suyas, pide las reglas al juego y lo llama cuando cambia de mapa; las demás aceptan solo invitaciones y llamadas de tus personajes.", Hud.TENUE, 12f))
        k.poner(p, k.rotulo("DE TODOS TUS GRUPOS"))
        val otros = k.campo("Otros personajes tuyos, separados por coma", InputType.TYPE_CLASS_TEXT, g.otros)
        k.poner(p, otros, alto = k.dp(50))
        k.poner(p, k.texto("Personajes tuyos que la app no conecta (los que juegas en otro lado): tus cuentas aceptan sus invitaciones y sus llamadas, y no los sacan del grupo.", Hud.TENUE, 12f))
        k.poner(p, k.texto("Diferencia de entrada (independiente de la EXP)", Hud.TINTA, 13.5f))
        val diferencia = k.campo("Vacío = rango del juego (15 al crear)", InputType.TYPE_CLASS_NUMBER, g.diferenciaEntrada?.toString() ?: "")
        k.poner(p, diferencia, alto = k.dp(50))
        k.poner(p, k.texto("La pide quien lleva cada grupo. El servidor decide qué valores admite; no cambia el reparto de EXP, y si no confirma el rango, la app no lo da por aplicado.", Hud.TENUE, 12f))
        k.poner(p, k.boton("Guardar") {
            val textoDiferencia = diferencia.text.toString().trim()
            val rango = textoDiferencia.toIntOrNull()?.takeIf { it in 1..99 }
            if (textoDiferencia.isNotEmpty() && rango == null) { toast("Escribe una diferencia de 1 a 99 o déjala vacía."); return@boton }
            Preferencias.guardarDeTodosLosGrupos(this, otros.text.toString().trim(), rango)
            if (!Caza.aplicarGrupoYa()) toast("Guardado. Se aplica al conectar.") else toast("Guardado y aplicado.")
            repintar()
        })
        k.poner(col, p)

        // Cada grupo armado, como lo ve quien lo lleva en el juego.
        armados.forEach { n ->
            val l = r.lider(n, cuentas) ?: return@forEach
            val e = if (l == 0) Registro.grupo else Acompanantes.de(l - 1)?.grupo
            val pg = k.panel(gap = 6)
            k.poner(pg, k.rotulo(roidle.nucleo.TusGrupos.nombre(r, n).uppercase() + " EN EL JUEGO"))
            k.poner(pg, k.texto(textoDelGrupoEnElJuego(e), Hud.TINTA, 12.5f))
            k.poner(pg, k.texto("Diferencia de entrada: " + (e?.diferenciaEntrada?.let { "$it niveles (confirmado)" } ?: "sin confirmar") + (g.diferenciaEntrada?.let { " · pedido: $it" } ?: ""), Hud.TENUE, 12f))
            k.poner(col, pg)
        }

        // La ficha de cada cuenta que conecta la app fuera del lugar 0 (la del lugar 0 tiene la suya en su pantalla).
        Acompanantes.lista.forEach { a -> armarFichaAcompanante(col, a) }
    }

    private fun armarFichaAcompanante(col: LinearLayout, a: Acompanante) {
        val p = k.panel(gap = 6)
        val r = Preferencias.reparto(this)
        k.poner(p, k.rotulo(a.quien().uppercase() + " · " + roidle.nucleo.TusGrupos.textoDeLugar(r, r.lugar(a.ranura + 1)).uppercase()))
        k.poner(p, k.texto(a.resumen(), if (a.paso == roidle.nucleo.Paso.CAZANDO) Hud.CIAN else Hud.TENUE, 13f))
        val sola = a.independiente && !a.lideraGrupo && a.sigueA == null && a.liderAMano == null
        val estadoGrupo = when {
            a.avisoEntrada.isNotBlank() -> a.avisoEntrada
            sola -> "Juega sola: su mapa, sus misiones"
            a.grupo?.enGrupo == true -> if (a.lideraGrupo) "Lleva su grupo en el juego" else "Dentro del grupo del juego"
            a.paso == roidle.nucleo.Paso.CAZANDO -> "Conectada; esperando entrada al grupo"
            else -> "Todavía no está lista para el grupo"
        }
        k.poner(p, k.texto(estadoGrupo, if (sola || a.grupo?.enGrupo == true) Hud.CIAN else Hud.AMBAR, 12f))
        a.rol?.let { k.poner(p, k.texto("Rol: ${it.rol.texto.uppercase()} — ${it.razon}", Hud.TINTA, 12.5f)) }
        a.config?.let { cfg -> k.poner(p, k.texto("Recoge objetos del suelo: " + (if (roidle.nucleo.EditarConfig.recogerDe(cfg).first) "sí" else "no"), Hud.TENUE, 12f)) }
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

    /**
     * Los perfiles de equipo (v1.186): guardar el equipo de ahora con un nombre (tus cuentas con su contraseña, su personaje y «solo
     * apoyo», y tus grupos) y cargar otro sin volver a escribir sus cuentas. Cada cuenta, en su renglón: su personaje, su clase y su nivel (v1.377).
     */
    private fun armarPerfiles(col: LinearLayout) {
        val quien = { c: Cuenta -> Credenciales.quienEs(this, c) }
        val actual = Credenciales.equipoActual(this)
        val perfiles = Credenciales.perfiles(this)
        val guardadoComo = perfiles.firstOrNull { roidle.nucleo.Perfiles.igual(it, actual) }?.nombre
        val p = k.panel(gap = 8)
        k.poner(p, k.texto("Un perfil guarda tus cuentas de ahora (con su contraseña, su personaje y «solo apoyo») y tus grupos (en cuál va " +
            "cada una, quién lo lleva, sus reglas y los otros personajes tuyos), cifrados en el teléfono como las cuentas. Al cargar otro perfil, " +
            "ese equipo toma el lugar del de ahora.", Hud.TENUE, 12f))
        k.poner(p, k.rotulo("EQUIPO DE AHORA"))
        if (actual.lugares.isNotEmpty()) k.poner(p, k.texto(actual.renglones(quien), Hud.TINTA, 13f))
        k.poner(p, k.texto(actual.reparte() + when {
            guardadoComo != null -> " · guardado como «$guardadoComo»"
            actual.lugares.isEmpty() -> ""
            else -> " · sin guardar en un perfil"
        }, Hud.TENUE, 12.5f))
        val nombre = k.campo("Nombre del perfil", InputType.TYPE_CLASS_TEXT, guardadoComo ?: Credenciales.perfilActivo(this))
        k.poner(p, nombre, alto = k.dp(50))
        k.poner(p, k.boton("Guardar el equipo de ahora") {
            val n = roidle.nucleo.Perfiles.nombreValido(nombre.text.toString()) ?: run { toast("Escribe un nombre para el perfil."); return@boton }
            if (actual.lugares.isEmpty()) { toast("Primero agrega una cuenta."); return@boton }
            val existe = perfiles.firstOrNull { roidle.nucleo.Perfiles.mismo(it.nombre, n) }
            fun guardarYa() {
                if (Credenciales.guardarPerfil(this, n) == null) toast("Ya hay ${roidle.nucleo.Perfiles.MAX_PERFILES} perfiles: borra uno para guardar otro.")
                else toast(if (existe != null) "Perfil «$n» actualizado con el equipo de ahora." else "Perfil «$n» guardado.")
                repintar()
            }
            if (existe != null && !roidle.nucleo.Perfiles.igual(existe, actual)) android.app.AlertDialog.Builder(this).setTitle("Reemplazar «${existe.nombre}»")
                .setMessage("Ya hay un perfil con ese nombre (${existe.reparte()}):\n${existe.renglones(quien)}\n\nSe reemplaza por el equipo de ahora (${actual.reparte()}):\n${actual.renglones(quien)}")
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
            k.poner(pp, k.texto(perfil.renglones(quien), Hud.TINTA, 13f))
            k.poner(pp, k.texto(perfil.reparte(), Hud.TENUE, 12.5f))
            val b = k.fila(8)
            k.poner(b, k.botonLinea("Cargar", alto = 44) { cargarPerfil(perfil, actual, perfiles) }, 0, peso = 1f)
            k.poner(b, k.botonLinea("Borrar", Hud.LINEA, Hud.ROJO, 44) {
                android.app.AlertDialog.Builder(this).setTitle("Borrar «${perfil.nombre}»")
                    .setMessage("Se borra el perfil (${perfil.reparte()}):\n${perfil.renglones(quien)}\n\nLas cuentas que estés usando ahora no cambian.")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Borrar") { _, _ -> Credenciales.borrarPerfil(this, perfil.nombre); toast("Perfil «${perfil.nombre}» borrado."); repintar() }.show()
            }, 0, peso = 1f)
            k.poner(pp, b)
            k.poner(col, pp)
        }
    }

    /** Carga [perfil]: sus cuentas y su grupo toman el lugar de los de ahora (con la app conectada, primero se desconecta). */
    internal fun cargarPerfil(perfil: roidle.nucleo.Perfiles.Perfil, actual: roidle.nucleo.Perfiles.Perfil, guardados: List<roidle.nucleo.Perfiles.Perfil>) {
        if (roidle.nucleo.Perfiles.igual(perfil, actual)) { toast("«${perfil.nombre}» ya es el equipo de ahora."); return }
        val conectada = Registro.activo
        val quien = { c: Cuenta -> Credenciales.quienEs(this, c) }
        val sinGuardar = actual.lugares.isNotEmpty() && guardados.none { roidle.nucleo.Perfiles.igual(it, actual) }
        android.app.AlertDialog.Builder(this).setTitle("Cargar «${perfil.nombre}»")
            .setMessage("${perfil.reparte()}:\n${perfil.renglones(quien)}\n\nSus cuentas y sus grupos toman el lugar de los de ahora." +
                (if (sinGuardar) "\n\nOjo: el equipo de ahora no está guardado en ningún perfil. Guárdalo antes si lo vas a querer:\n${actual.renglones(quien)}" else "") +
                (if (conectada) "\n\nLa app está conectada: se desconecta para cambiar de equipo. Después toca «Conectar»." else ""))
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Cargar") { _, _ ->
                if (Registro.activo) startService(Intent(this, ServicioCaza::class.java).setAction(ServicioCaza.ACCION_DETENER))
                // Lo que estaba «a mano» en el navegador era del equipo de antes.
                Caza.olvidarAMano(almacenes)
                Preferencias.guardarModoExterno(this, "", emptySet())
                val antes = (0 until roidle.nucleo.TusGrupos.CUENTAS).map { Credenciales.cuenta(this, it) to Credenciales.soloApoyoDelLugar(this, it) }
                Credenciales.cargarPerfil(this, perfil)
                // Las que salen y no están en ningún perfil quedan guardadas sin usar (v1.393), y lo de cada lugar no pasa a la cuenta nueva.
                antes.forEachIndexed { l, (cuenta, apoyo) ->
                    if (Credenciales.cuenta(this, l).let { it.usuario != cuenta.usuario || it.personaje != cuenta.personaje }) Caza.olvidarLoDelLugar(almacenes, l)
                    if (cuenta.usuario.isNotBlank() && TusCuentas.lugarDe(this, cuenta.usuario) == null && TusCuentas.tambienEn(this, cuenta.usuario) == null)
                        Credenciales.apartar(this, cuenta, apoyo)
                }
                toast("Equipo «${perfil.nombre}» cargado." + if (conectada) " Toca «Conectar» cuando la app termine de desconectarse." else " Toca «Conectar».")
                repintar()
            }.show()
    }

    private fun armarMisiones(col: LinearLayout) {
        val datos = Registro.misiones
        val actualizar = k.botonLinea("Actualizar", Hud.CIAN, Hud.CIAN, 40) { orden("Pedir misiones") { it.pedirMisiones() } }
        if (datos == null) {
            cabecera(col, "CONTRATOS", "Misiones", actualizar)
            vacio(col, if (Registro.paso == Paso.CAZANDO) "Pidiendo tus misiones al servidor…" else "Las misiones las manda el servidor al conectar. Conéctate primero.")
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
        k.poner(col, k.segmentos(grupos.map { "${it.first} ${it.second.size}" }, grupoMisiones) { grupoMisiones = it; repintar() })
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
        // v1.214: sin paso (capítulo terminado, el siguiente abre en un nivel, parada por el estilo «Só itens» o el fin), el porqué; y
        // «Hacer la historia» sigue ahí para que el piloto haga el capítulo siguiente cuando abra.
        if (pasoH == null || h.pausada) {
            k.poner(p, k.texto(h.espera ?: "Capítulo terminado. Espera el siguiente.", Hud.TENUE, 13f))
            if (!h.terminada) {
                // v1.215: parada por el estilo, el piloto pasa las misiones a «Aventura completa» y la sigue.
                // v1.275: la que tomó solo no cambia el estilo (sale de la cola); para eso, «Hacer la historia».
                val tomadaSola = PilotoDeMisionesId in Registro.piloto.solas
                if (PilotoDeMisionesId in Registro.piloto.cola && !(h.pausada && tomadaSola)) k.poner(p, k.rotulo(if (h.pausada) "EL PILOTO PASA TUS MISIONES A «AVENTURA COMPLETA» Y SIGUE LA HISTORIA"
                    else "EL PILOTO SIGUE LA HISTORIA: HACE EL CAPÍTULO SIGUIENTE CUANDO ABRA", Hud.CIAN, 10.5f))
                else {
                    // v1.216: qué hace el botón con la Historia parada por el estilo (antes no se decía).
                    if (h.pausada) k.poner(p, k.rotulo("CON «HACER LA HISTORIA», EL PILOTO PASA TUS MISIONES A «AVENTURA COMPLETA» Y LA SIGUE", Hud.TENUE, 10f))
                    k.poner(p, k.boton("Hacer la historia", Hud.AMBAR, Hud.AMBAR_OSCURO, 46) { hacer(PilotoDeMisionesId) })
                }
            }
            k.poner(col, p); return
        }
        val l = k.fila()
        k.poner(l, k.texto(pasoH.titulo, Hud.TINTA, 16.5f, Hud.titulo()), peso = 1f)
        if (pasoH.total != null && pasoH.total!! > 0) k.poner(l, k.texto("${pasoH.actual ?: 0}/${pasoH.total}", Hud.AMBAR, 14f, Hud.monoNegrita()), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, l)
        k.poner(p, k.rotulo(when (pasoH.tipo) { "cena" -> "ESCENA: DIÁLOGO CON UN NPC"; "cacar" -> "CAZAR" + (pasoH.mapaNombre?.let { " · $it" } ?: ""); "obter" -> "CONSEGUIR"; "missao" -> "MISIÓN"; else -> pasoH.tipo.uppercase() }, Hud.TENUE, 10f))
        // v1.213: el motivo viene en palabras (antes, el JSON del servidor tal cual); también si su mapa todavía no abre.
        listOfNotNull(pasoH.recusa, pasoH.recusaViaje).forEach { k.poner(p, k.texto(it.trimEnd('.').replaceFirstChar { c -> c.uppercase() } + ".", Hud.ROJO_SUAVE, 12.5f)) }
        val esc = Registro.escena
        if (esc != null && esc.id == pasoH.cenaId && !esc.vista) {
            if (esc.npc.isNotBlank()) k.poner(p, k.rotulo(esc.npc, Hud.AMBAR, 10.5f))
            esc.falas.takeLast(2).forEach { k.poner(p, k.texto("«$it»", Hud.TINTA, 13f)) }
            if (esc.pideEleccion) {
                k.poner(p, k.texto(esc.pregunta ?: "Elige:", Hud.AMBAR, 14f, Hud.titulo()))
                // v1.215: con la Historia en la cola, el piloto elige solo la primera opción; aquí se puede tocar otra antes.
                if (PilotoDeMisionesId in Registro.piloto.cola) k.poner(p, k.rotulo("EL PILOTO ELIGE LA PRIMERA OPCIÓN; SI PREFIERES OTRA, TÓCALA ANTES", Hud.CIAN, 10f))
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
        // La de un acompañante («grupo:ranura:misión») sale con su nombre y su progreso (v1.216; antes, su id).
        val actual = piloto.actual?.let { id -> datos.misiones.firstOrNull { it.id == id } ?: misionDelGrupo(id)?.second }
        val titulo = piloto.actual?.let { id -> if (id == PilotoDeMisionesId) "Historia · ${Registro.historia?.capitulo ?: ""}" else nombreEnElPiloto(id, datos) } ?: ""
        k.poner(p, k.texto(titulo, Hud.TINTA, 20f, Hud.titulo()))
        if (Registro.pilotoTexto.isNotBlank()) k.poner(p, k.texto(Registro.pilotoTexto, Hud.CIAN, 13f, Hud.mono()))
        actual?.let { m ->
            val total = m.objetivos.mapNotNull { it.total }.sum()
            val hecho = m.objetivos.mapNotNull { o -> o.actual?.let { minOf(it, o.total ?: it) } }.sum()
            if (total > 0) {
                val l = k.fila(); k.poner(l, k.rotulo("PROGRESO"), peso = 1f); k.poner(l, k.rotulo("$hecho/$total", Hud.TINTA), ViewGroup.LayoutParams.WRAP_CONTENT)
                k.poner(p, l); k.poner(p, k.barra(hecho.toFloat() / total, Hud.CIAN, 6))
            }
        }
        val siguen = piloto.cola.drop(1).map { id -> nombreEnElPiloto(id, datos) }
        if (siguen.isNotEmpty()) k.poner(p, k.rotulo("SIGUEN: " + siguen.joinToString(" · "), Hud.TENUE, 10f))
        val acc = k.fila(6)
        k.poner(acc, k.botonLinea(if (piloto.pausado) "Reanudar" else "Pausar", Hud.CIAN, Hud.CIAN, 44) {
            piloto.pausado = !piloto.pausado; Caza.pilotear(); repintar()
        }, peso = 1f)
        k.poner(acc, k.botonLinea("Detener", Color.parseColor("#5A2A2A"), Hud.ROJO_SUAVE, 44) {
            piloto.limpiar(); Registro.pilotoTexto = ""
            // También el de cada acompañante (v1.264): si no, lo que ya aceptó igual que la principal volvía a la cola de ella.
            Acompanantes.lista.forEach { a -> a.piloto.limpiar(); a.cazasDelGrupo = emptyList(); a.pilotoTexto = ""; a.pilotoTextos = emptyMap() }
            Caza.pilotear(); repintar()
        }, peso = 1f)
        k.poner(p, acc)
        k.poner(col, p)
    }

    private fun hacer(id: String) {
        // Lo pides tú (v1.275): si lo había tomado solo, ahora es tuyo; si lo habías quitado, vuelve.
        Registro.piloto.agregarPorTi(id)
        Registro.piloto.pausado = false
        if (!Caza.pilotear()) aviso("Conéctate primero: el piloto trabaja mientras la app está conectada.")
        repintar()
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
            "arma" -> "MISIÓN DE ARMA"; "taekwon" -> "MISIÓN TAEKWON"; "marco" -> "PRUEBA DE CLASE"; "album" -> "ÁLBUM DE MEMORIAS · SIN VAGA"; else -> null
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
        // v1.214: por qué el servidor no deja aceptarla ahora (sin vaga, nivel, recarga…).
        m.rechazo?.takeIf { !m.aceptada && !m.lista }?.let { k.poner(p, k.texto(it.trimEnd('.').replaceFirstChar { c -> c.uppercase() } + ".", Hud.AMBAR, 12.5f)) }

        // El piloto: «Hacer» la deja en sus manos (aceptar, cazar cada objetivo y entregar).
        val enCola = Registro.piloto.cola.indexOf(m.id)
        // También la que hoy no se puede aceptar (sin vaga, recarga): el piloto espera y la acepta cuando el servidor la deje (v1.214).
        val sePuedeHacer = !bloqueada && (m.lista || m.aceptada || m.sePuedeAceptar || ((!m.ejecutable || m.rechazo != null) && m.estado == "disponivel"))
        if (enCola >= 0) {
            val l = k.fila(6)
            k.poner(l, k.rotulo(if (enCola == 0) "EL PILOTO LA ESTÁ HACIENDO" else "EN LA COLA DEL PILOTO · #${enCola + 1}", Hud.CIAN, 10.5f), peso = 1f)
            k.poner(l, k.botonLinea("Quitar", Hud.LINEA2, Hud.TENUE, 40) { Registro.piloto.quitarPorTi(m.id); Caza.pilotear(); repintar() }, ViewGroup.LayoutParams.WRAP_CONTENT)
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
                        // Sin los agresivos que hacen daño y el grupo vence (v1.271): el bot también los mata, para que no se junten.
                        val config = Registro.config?.let { EditarConfig.evitar(it, Autopiloto.protegerIgnorados(destino.mapa!!, ignorar.map { x -> x.id })) }
                        Registro.objetoBuscado = destino.itemId
                        orden("Ir a cazar para «${m.nombre}»") { Autopiloto.marcarViajeManual(); it.viajarYCazar(destino.mapa!!, config) }
                        repintar()
                    }.apply { maxLines = 1 }, peso = 2f)
                }
                k.poner(acc, k.botonLinea("Abandonar", Color.parseColor("#5A2A2A"), Hud.ROJO_SUAVE) { orden("Abandonar") { it.mision("abandonar", m.id) } }, peso = 1f)
                k.poner(p, acc)
            }
            m.sePuedeAceptar && !datos.sinVagaPara(m) -> k.poner(p, k.boton("Aceptar") { orden("Aceptar") { it.mision("iniciar", m.id) } })
            m.sePuedeAceptar && datos.sinVagaPara(m) -> k.poner(p, k.rotulo("SIN VAGA: ENTREGA O ABANDONA OTRA DE SU TIPO PARA ACEPTARLA", Hud.AMBAR, 10f))
            // v1.215: la prueba de clase la da el Mestre y la hace el cambio de clase de la app; las demás se empiezan con su NPC.
            !m.aceptada && !m.ejecutable && m.rechazo == null && m.estado == "disponivel" && (m.tipo == "marco" || m.tipo == "prueba-grupo") ->
                k.poner(p, k.rotulo("LA DA EL MAESTRO DE LA CLASE: LA HACE EL CAMBIO DE CLASE DE LA APP", Hud.TENUE, 10f))
            !m.aceptada && !m.ejecutable && m.rechazo == null && m.estado == "disponivel" ->
                k.poner(p, k.rotulo("SE EMPIEZA HABLANDO CON " + (m.npc?.uppercase() ?: "SU NPC") + " DENTRO DEL JUEGO; ACEPTADA, EL PILOTO LA SIGUE SOLO", Hud.TENUE, 10f))
        }
        k.poner(col, p)
    }

    // ── Paneles nuevos de «Más ajustes» (con lo de las pestañas de antes) ─────────────────────────

    /** Cómo va lo automático: el mapa, el equipo y la forja en una línea cada uno, y el último problema. */
    private fun armarComoVa(col: LinearLayout) {
        val estado = listOfNotNull(
            Autopiloto.estadoMapa?.takeIf { it.isNotBlank() } ?: Autopiloto.textoMapa().takeIf { Autopiloto.modo != Autopiloto.Modo.APAGADO && it.isNotBlank() },
            Autopiloto.estadoProgresion.takeIf { it.isNotBlank() }?.let { "Equipo: $it" },
            Autopiloto.estadoForja.takeIf { it.isNotBlank() }?.let { "Forja: ${Autopiloto.textoForja()}" },
        )
        if (estado.isEmpty() && Autopiloto.ultimoError.isEmpty() && !Autopiloto.calculando) return
        val p = k.panel(gap = 6)
        k.poner(p, k.rotulo("CÓMO VA"))
        estado.forEach { k.poner(p, k.texto(it, Hud.TINTA, 12.5f)) }
        if (Autopiloto.ultimoError.isNotEmpty()) k.poner(p, k.texto("Último problema: ${Autopiloto.ultimoError}", Hud.ROJO, 12f))
        if (Autopiloto.calculando) k.poner(p, k.rotulo("● CALCULANDO…", Hud.CIAN, 10f))
        k.poner(col, p)
    }

    /** Qué persigue cada personaje (cambio de clase, cursos del Eden, pase, praças, álbum) y qué frena su progresión. */
    private fun armarProgresion(col: LinearLayout) {
        val lista = (if (Registro.activo && Caza.ranurasIndividuales == null) listOf<Personaje>(PersonajePrincipal(almacenes)) else emptyList()) +
            Acompanantes.conectados().map { PersonajeAcompanante(it) }
        if (lista.isEmpty()) { vacio(col, "Conéctate para ver qué persigue cada personaje."); return }
        lista.forEach { x ->
            cabecera(col, (x.claseNombre ?: "Personaje").uppercase(), x.quien)
            val antes = col.childCount
            bloqueObjetivos(col, x)
            bloqueProgresion(col, x)
            if (col.childCount == antes) vacio(col, "Nada pendiente por ahora.")
        }
    }

    /** Qué guarda y qué vende cada personaje en la tienda (las reglas valen para todos) y la tienda de la principal ahora. */
    private fun armarVenta(col: LinearLayout) {
        val tp = k.panel(gap = 6)
        k.poner(tp, k.rotulo("QUÉ GUARDAR (TOCA PARA CAMBIAR)", Hud.TENUE, 10f))
        val rv = Registro.reglasDeVenta
        // En un grupo en dos teléfonos (v1.386) valen las del que lo lleva.
        AjustesDelGrupo.porQueNo?.let { k.poner(tp, k.texto(it, Hud.AMBAR, 12.5f)) }
        fun cambiar(n: Registro.ReglasDeVenta) {
            AjustesDelGrupo.alTocarlas(almacenes)?.let { aviso(it); return }
            Registro.reglasDeVenta = n; Preferencias.guardarReglasDeVenta(this, n); repintar()
        }
        k.poner(tp, k.envolver(listOf(
            Triple("Cartas", rv.guardarCartas) { cambiar(rv.copy(guardarCartas = !rv.guardarCartas)) },
            Triple("Raros (<1 %)", rv.guardarRaros) { cambiar(rv.copy(guardarRaros = !rv.guardarRaros)) },
            Triple("Refino: Oridecon y Elunium", rv.guardarRefino) { cambiar(rv.copy(guardarRefino = !rv.guardarRefino)) },
            Triple("Lo que piden misiones", rv.guardarParaMisiones) { cambiar(rv.copy(guardarParaMisiones = !rv.guardarParaMisiones)) },
            Triple("Materiales ≥ ${Registro.PRECIO_VALIOSO} z", rv.guardarValiosos) { cambiar(rv.copy(guardarValiosos = !rv.guardarValiosos)) },
            Triple("Equipo sin build", !rv.venderEquipoSinBuild) { cambiar(rv.copy(venderEquipoSinBuild = !rv.venderEquipoSinBuild)) },
        ).map { (t, guardar, f) -> k.ficha((if (guardar) "✓ " else "✕ ") + t, if (guardar) Hud.CIAN else Hud.LINEA2, if (guardar) Hud.TINTA else Hud.TENUE) { f() } }))
        k.poner(tp, k.rotulo("✓ = LO GUARDA. SIEMPRE GUARDA LO DE SU BUILD ELEGIDA (EQUIPO Y CARTAS) Y LO QUE USA SU BOT: LAS POCIONES Y CONSUMIBLES DE SU CONFIG, LA MUNICIÓN DE SU ARMA, LAS GEMAS Y CATALIZADORES QUE GASTAN SUS HABILIDADES Y LA COMIDA DEL HOMÚNCULO. TAMBIÉN LAS CARTAS QUE LE FALTAN AL ÁLBUM, LO PUESTO, REFINADO O CON CARTAS, Y LO QUE PIDEN SUS MISIONES ACEPTADAS HASTA ENTREGARLAS. LO DEMÁS SE VENDE", Hud.APAGADO, 9.5f))
        k.poner(tp, k.texto("Va a la tienda solo al 70 % de peso o con pocas pociones, sin pasar del 68 % de peso ni de la mitad de su zeny (contando lo que vende en el viaje).", Hud.TENUE, 12f))
        k.poner(col, tp)
        if (Registro.paso != Paso.CAZANDO || Caza.ranurasIndividuales != null) return
        val (pocion, quedan) = Registro.pocionesQuedan()
        val vendibles = Registro.mochila.filter { Registro.sePuedeVender(it) }
        val valor = vendibles.sumOf { (Registro.datos.objeto(it.itemId)?.ventaNpc ?: 0).toLong() * it.cantidad }
        val p = k.panel(gap = 6)
        val lt = k.fila()
        k.poner(lt, k.rotulo("TIENDA DE " + Registro.nombrePersonaje.ifBlank { "tu cuenta" }.uppercase()), peso = 1f)
        // «EN CAMINO» solo si va a la tienda; en una praça o el refinador, dónde está.
        if (Registro.tiendaEnCurso) k.poner(lt, k.rotulo(Registro.mandadoTexto.takeIf { it.isNotBlank() && it != "en la tienda" }?.uppercase() ?: "EN CAMINO", Hud.AMBAR), ViewGroup.LayoutParams.WRAP_CONTENT)
        k.poner(p, lt)
        k.poner(p, k.texto("Vendibles: ${vendibles.sumOf { it.cantidad }} objetos ≈ ${miles(valor)} z · ${nombreDe(pocion)}: $quedan", Hud.TINTA, 13f))
        Registro.tiendaDelMandado()?.let { t ->
            Registro.comprasDePociones(t).forEach { cp -> k.poner(p, k.texto("Comprará hasta ${cp.cantidad} · ${cp.razon}", Hud.TENUE, 12f)) }
        }
        if (!Registro.tiendaEnCurso) k.poner(p, k.botonLinea("Vender y comprar pociones ahora", Hud.AMBAR, Hud.AMBAR, 46) {
            if (!Caza.irDeCompras()) aviso("Conéctate primero.") else { aviso("Voy a la tienda; lo ves en el Registro."); repintar() }
        })
        k.poner(col, p)
    }

    /** Lo técnico: copiar el diagnóstico, el motor matemático, el combate observado y lo que calcula el motor. */
    private fun armarDiagnostico(col: LinearLayout) {
        val acc = k.fila(8)
        k.poner(acc, k.botonLinea("Copiar diagnóstico", alto = 44) {
            val pp = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            pp.setPrimaryClip(ClipData.newPlainText("RO Idle diagnóstico", Registro.todo(detallado = true)))
            aviso("Diagnóstico técnico copiado.")
        }, peso = 1f)
        k.poner(acc, k.botonLinea("Motor matemático", alto = 44) { startActivity(Intent(this, MotorWikiActivity::class.java)) }, peso = 1f)
        k.poner(col, acc)
        k.poner(col, k.botonLinea("Diagnóstico del navegador / WebView", alto = 46) {
            startActivity(Intent(this, DiagnosticoNavegadorActivity::class.java))
        })
        k.poner(col, k.botonLinea("Inspeccionar el juego en Chrome", alto = 46) {
            startActivity(Intent(this, InspeccionChromeActivity::class.java))
        })
        armarObservados(col)
        armarDiagnosticoMotor(col)
    }

    /**
     * Agregar una cuenta ([lugar] null: va al primer lugar libre y a tu primer grupo, [TusCuentas]) o cambiar los datos de la del lugar [lugar]
     * (su usuario, su contraseña o su personaje). v1.292: antes «+ Agregar cuenta» ponía una acompañante de tu principal y sus datos se
     * cambiaban en Más ajustes › Grupo y acompañantes. [enSuLugar] (v1.393): otra cuenta en el lugar de esa («Cambiar por otra» › «Otra cuenta»).
     */
    internal fun dialogoCuenta(lugar: Int?, enSuLugar: Boolean = false) {
        val deAhora = lugar?.let { Credenciales.cuenta(this, it) }
        // Lo que ya está escrito: nada si es otra cuenta.
        val antes = deAhora?.takeIf { !enSuLugar }
        if (lugar == null && TusCuentas.lugarLibre(this) == null) { aviso(ControladorUi.LLENA); return }
        val col = k.columna(8).apply { setPadding(k.dp(20), k.dp(8), k.dp(20), 0) }
        val u = k.campo("Usuario", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, antes?.usuario ?: "")
        val c = k.campo("Contraseña", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, antes?.contrasena ?: "")
        val pj = k.campo("Personaje (vacío = el primero)", InputType.TYPE_CLASS_TEXT, antes?.personaje ?: "")
        listOf(u, c, pj).forEach { k.poner(col, it, alto = k.dp(50)) }
        // Lo que dice «Pegar» (v1.261): cuál de lo copiado puso y si hay más.
        val pegada = k.texto("", Hud.CIAN, 12f).apply { visibility = View.GONE }
        k.poner(col, pegada)
        val r = Preferencias.reparto(this)
        val guardadas = Credenciales.lugaresGuardados(this)
        k.poner(col, k.texto(if (lugar == null) "Va en ${roidle.nucleo.TusGrupos.nombre(r, TusCuentas.grupoParaNueva(r, guardadas))} con tus otras cuentas; " +
            "en Ajustes › Cuentas y grupos la cambias de grupo, la dejas sola o la apagas."
            else if (enSuLugar) "Entra en su mismo lugar y en su mismo grupo. La de ahora queda guardada sin usar: vuelves a ponerla con un toque."
            else "Si cambias el usuario o el personaje, lo de antes de esta cuenta (solo apoyo, su mapa fijado) se olvida.", Hud.TENUE, 12f))
        val quien = deAhora?.let { x -> Credenciales.quienEs(this, x).nombre }
        val dialogo = android.app.AlertDialog.Builder(this).setTitle(if (lugar == null) "Agregar cuenta" else if (enSuLugar) "Otra en lugar de $quien" else "Cambiar $quien")
            .setView(col).apply { if (antes == null) setNeutralButton("Pegar", null) }.setNegativeButton("Cancelar", null)
            .setPositiveButton(if (lugar == null) "Agregar" else if (enSuLugar) "Cambiar" else "Guardar", null).show()
        // «Pegar»: las cuentas de lo copiado que todavía no están en la app; cada toque pone la siguiente.
        var copiadas = emptyList<ListaDeCuentas.Leida>()
        var siguiente = 0
        dialogo.getButton(android.app.AlertDialog.BUTTON_NEUTRAL)?.setOnClickListener {
            if (siguiente >= copiadas.size) {
                val ya = (0 until roidle.nucleo.TusGrupos.CUENTAS).map { Credenciales.cuenta(this, it).usuario.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
                copiadas = ListaDeCuentas.leer(CuentasEnTexto.copiado(this)).filter { it.usuario.lowercase() !in ya }
                siguiente = 0
            }
            pegada.visibility = View.VISIBLE
            if (copiadas.isEmpty()) {
                pegada.text = "No encontré en lo copiado una cuenta que no esté ya en la app (con «Usuario:» y «Contraseña:», o «usuario:contraseña»)."
                return@setOnClickListener
            }
            val x = copiadas[siguiente]
            u.setText(x.usuario); c.setText(x.contrasena); pj.setText(x.personaje)
            u.error = null; c.error = null
            // Por su personaje, si se sabe (v1.377): «Arkan (Caballero Nv 58)»; el usuario ya queda escrito arriba.
            val cual = Credenciales.quienEs(this, Cuenta(x.usuario, "", x.personaje)).enFrase
            pegada.text = if (copiadas.size == 1) "Pegada de lo copiado: $cual."
                else "Pegada la ${siguiente + 1} de ${copiadas.size} de lo copiado: $cual. Toca «Pegar» otra vez para la siguiente."
            siguiente++
        }
        dialogo.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val usuario = u.text.toString().trim()
            val contrasena = c.text.toString()
            // El lugar de la cuenta que se tocó, ahora (v1.393): al reconectar, la app puede haberla pasado a otro mientras el diálogo estaba abierto.
            val suyo = deAhora?.let { TusCuentas.lugarDe(this, it.usuario) }
            val otra = TusCuentas.lugarDe(this, usuario)?.takeIf { it != suyo || enSuLugar }
            when {
                usuario.isEmpty() -> u.error = "Escribe el usuario."
                contrasena.isEmpty() -> c.error = "Escribe la contraseña."
                otra != null -> u.error = "Esa cuenta ya está en la app."
                lugar != null && suyo == null -> { dialogo.dismiss(); aviso("$quien ya no está en la app.") }
                else -> {
                    dialogo.dismiss()
                    val cuenta = Cuenta(usuario, contrasena, pj.text.toString().trim())
                    val nombre = Credenciales.quienEs(this, cuenta).nombre
                    if (suyo != null && enSuLugar) aviso(controlador.ponerEnLugarDe(suyo, cuenta, soloApoyo = false))
                    else if (suyo != null) {
                        TusCuentas.cambiarDatos(this, suyo, cuenta)
                        ServicioCaza.reacomodar(this)
                        aviso("Guardado." + if (Registro.activo) " $nombre se vuelve a conectar con los datos nuevos." else "")
                    } else {
                        val l = TusCuentas.guardarOAgregar(this, cuenta)?.first
                        if (l == null) { aviso(ControladorUi.LLENA); return@setOnClickListener }
                        ServicioCaza.reacomodar(this)
                        val con = TusCuentas.conQuienes(this, l) { x -> quienEs(x).nombre }
                        aviso("Agregué a $nombre $con: " + if (Registro.activo) "se está conectando." else "se conecta al tocar «Conectar».")
                    }
                    repintar()
                }
            }
        }
    }

    /**
     * Quitar de la app la cuenta del lugar [lugar] ([nombre]): pregunta antes. Su lugar queda libre. Queda guardada sin usar (v1.393, para volver a
     * ponerla con un toque) o se borra del teléfono.
     */
    internal fun dialogoQuitarCuenta(lugar: Int, nombre: String) {
        // Por su usuario (v1.393): al reconectar, la app puede cambiarla de lugar con el diálogo abierto, y antes se quitaba la que había quedado ahí.
        val usuario = Credenciales.cuenta(this, lugar).usuario
        fun quitar(guardarla: Boolean) {
            val l = TusCuentas.lugarDe(this, usuario)
            if (l == null) { aviso("$nombre ya no está en la app."); return }
            TusCuentas.quitar(this, l, guardarla)
            ServicioCaza.reacomodar(this)
            aviso(if (guardarla) "Saqué a $nombre de la app: queda guardada, sin usar." else "Quité a $nombre de la app.")
            repintar()
        }
        val tambien = TusCuentas.tambienEn(this, usuario)
        android.app.AlertDialog.Builder(this).setTitle("Quitar a $nombre")
            .setMessage("Deja de conectarse y su lugar queda libre. En el juego no cambia nada.\n\nSi la guardas, queda en «Guardadas, sin usar» y la vuelves a " +
                "poner con un toque. Si la borras, se van del teléfono su usuario y su contraseña" + (if (tambien == null) "." else " (sigue $tambien)."))
            .setNegativeButton("Cancelar", null)
            .setNeutralButton("Borrarla") { _, _ -> quitar(guardarla = false) }
            .setPositiveButton("Guardarla") { _, _ -> quitar(guardarla = true) }.show()
    }

    /** Borrar del teléfono una de las guardadas sin usar (v1.393): pregunta antes. */
    internal fun dialogoBorrarGuardada(usuario: String, nombre: String) {
        val tambien = TusCuentas.tambienEn(this, usuario)
        android.app.AlertDialog.Builder(this).setTitle("Borrar a $nombre")
            .setMessage("Se borran del teléfono su usuario y su contraseña" + (if (tambien == null) "" else " (sigue $tambien)") + ". En el juego no cambia nada.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Borrar") { _, _ ->
                Credenciales.quitarDeGuardadas(this, usuario)
                aviso("Borré a $nombre del teléfono.")
                repintar()
            }.show()
    }

    // ── Actualizaciones (v1.204) ─────────────────────────────────────────────────────────────────

    /**
     * La llave de GitHub para ver las versiones nuevas: el repositorio de la app es privado y sin ella Releases no contesta. Una llave
     * «fine-grained» de solo lectura, solo para este repositorio; se guarda cifrada y solo viaja a GitHub.
     */
    internal fun dialogoLlaveGitHub() {
        val col = k.columna(8).apply { setPadding(k.dp(20), k.dp(8), k.dp(20), 0) }
        k.poner(col, k.texto("El repositorio de la app es privado: para ver las versiones nuevas hace falta una llave de GitHub de solo " +
            "lectura. Se guarda cifrada en el teléfono y solo viaja a GitHub.", Hud.TENUE, 12.5f))
        k.poner(col, k.texto("En GitHub (con tu cuenta, la dueña del repositorio): «Abrir GitHub» › Token name: RO Idle › Expiration: la " +
            "más larga › Repository access: «Only select repositories» › ${Actualizador.REPO.substringAfter('/')} › Permissions › Contents: " +
            "«Read-only» › Generate token. Copia la llave (empieza con github_pat_) y pégala aquí.", Hud.TINTA, 12.5f))
        val campo = k.campo("github_pat_…", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, "")
        k.poner(col, campo, alto = k.dp(50))
        val dialogo = android.app.AlertDialog.Builder(this).setTitle("Llave de GitHub").setView(col)
            .setNeutralButton("Abrir GitHub", null).setNegativeButton("Cancelar", null).setPositiveButton("Guardar", null).show()
        dialogo.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Actualizador.CREAR_LLAVE))) }
            catch (e: Exception) { aviso("No encontré un navegador: abre ${Actualizador.CREAR_LLAVE}") }
        }
        dialogo.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val llave = campo.text.toString().trim()
            when {
                llave.isEmpty() -> campo.error = "Pega la llave."
                llave.any { it.isWhitespace() } || llave.length < 20 || !(llave.startsWith("github_pat_") || llave.startsWith("ghp_")) ->
                    campo.error = "No parece una llave de GitHub (empieza con github_pat_ o ghp_)."
                else -> {
                    dialogo.dismiss()
                    Actualizador.guardarLlave(this, llave)
                    // Para que después se instale sin preguntar: «Instalar apps desconocidas» para RO Idle, una vez.
                    val pidio = Preferencias.actualizarSola(this) && pedirPermisoDeInstalar()
                    aviso(if (pidio) "Llave guardada. Ahora permite «Instalar apps desconocidas» para RO Idle: así se actualiza sola."
                        else "Llave guardada: busco la versión nueva (míralo en Ajustes › App).")
                    repintar()
                }
            }
        }
    }

    /**
     * «Instalar apps desconocidas» para RO Idle (una vez): sin ese permiso Android no deja que la app se instale su versión nueva. Si
     * falta, abre la pantalla de Android donde se da y devuelve true.
     */
    internal fun pedirPermisoDeInstalar(): Boolean {
        if (packageManager.canRequestPackageInstalls()) return false
        try { startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))) }
        catch (e: Exception) { aviso("Ábrelo a mano: Ajustes › Apps › RO Idle › Instalar apps desconocidas.") }
        return true
    }

    // ── Órdenes ─────────────────────────────────────────────────────────────────────────────────

    private fun orden(que: String, accion: (roidle.nucleo.Sesion) -> Unit) {
        if (Registro.paso != Paso.CAZANDO || !Caza.orden(accion)) aviso("$que: primero conéctate y espera a entrar al mapa.")
    }

    @SuppressLint("BatteryLife")
    internal fun pedirPermisos() {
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
