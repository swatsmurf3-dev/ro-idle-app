package roidle.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import roidle.nucleo.Cuenta
import roidle.nucleo.EditarConfig
import roidle.nucleo.Paso
import roidle.nucleo.Recomendador

/**
 * Versión 2: control. Cuatro pestañas:
 *  · Estado: conectar, el bot en vivo, encender/apagar, lo que llevas en la sesión.
 *  · Cazar: eliges qué buscas (EXP, zeny o un objeto) y la app propone mapas; «Ir y cazar».
 *  · Bot: modo de ataque, pociones, recoger, skills y monstruos a evitar; guardar o volver a la de antes.
 *  · Equipo: lo que llevas puesto; al tocar una pieza, qué pide su siguiente refino y dónde
 *    conseguir el material a tu nivel sin morir («Ir a conseguirlo» configura el bot y viaja).
 *  · Bitácora.
 */
class MainActivity : Activity() {
    private enum class Pestana(val titulo: String) { ESTADO("Estado"), CAZAR("Cazar"), EQUIPO("Equipo"), BOT("Bot"), MISIONES("Misiones"), BITACORA("Bitácora") }

    // Colores (oscuro, como la wiki)
    private val fondo = Color.parseColor("#0E1116")
    private val panel = Color.parseColor("#161B22")
    private val linea = Color.parseColor("#2A3340")
    private val tinta = Color.parseColor("#E9EDF3")
    private val tinta2 = Color.parseColor("#A7B0BE")
    private val ambar = Color.parseColor("#F5B83D")
    private val turquesa = Color.parseColor("#4FD1C5")
    private val coral = Color.parseColor("#FF9B80")

    private var pestana = Pestana.ESTADO
    private lateinit var barra: LinearLayout
    private lateinit var contenido: FrameLayout

    // Estado
    private var usuario: EditText? = null
    private var contrasena: EditText? = null
    private var personaje: EditText? = null

    // Cazar
    private var meta = Recomendador.Meta.EXP
    private var objetoElegido: Int? = null
    private var textoObjeto = ""
    private var firmaCazarPintada = ""
    private fun firmaCazar() = "${System.identityHashCode(Registro.catalogo)}-${Registro.parametro("Nivel base")}-${Registro.atributos}-${Registro.parametro("ATK")}-${Registro.parametro("ASPD")}-${Registro.parametro("HP máximo")}-${Registro.mochila.count { it.equipado }}-${Registro.calibracion}"

    // Equipo
    private var piezaElegida: Int? = null
    private var firmaEquipoPintada = ""
    private fun firmaEquipo() = "${System.identityHashCode(Registro.mochila)}-${System.identityHashCode(Registro.catalogo)}-${Registro.parametro("Nivel base")}"

    // Bot: lo que el usuario está editando (sobre la config del servidor)
    private var borrador: JSONObject? = null
    private var borradorVersion = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BuildConfigLite.version = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" }
        window.statusBarColor = fondo
        window.navigationBarColor = fondo
        val raiz = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(fondo) }
        barra = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(8), dp(8), dp(8), dp(4)) }
        contenido = FrameLayout(this)
        raiz.addView(barra)
        raiz.addView(contenido, LinearLayout.LayoutParams(-1, 0, 1f))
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
    private fun refrescar() {
        when (pestana) {
            Pestana.ESTADO, Pestana.BITACORA, Pestana.MISIONES -> mostrar(pestana)
            Pestana.BOT -> if (Registro.versionConfig != borradorVersion) mostrar(pestana)
            Pestana.CAZAR -> if (firmaCazar() != firmaCazarPintada) mostrar(pestana)
            Pestana.EQUIPO -> if (firmaEquipo() != firmaEquipoPintada) mostrar(pestana)
        }
    }

    private fun mostrar(p: Pestana) {
        // Antes de rearmar Estado, guarda lo escrito en la cuenta.
        if (pestana == Pestana.ESTADO && usuario != null) leerCampos()
        pestana = p
        barra.removeAllViews()
        Pestana.values().forEach { t ->
            barra.addView(boton(t.titulo, if (t == p) ambar else panel, if (t == p) Color.parseColor("#1A1406") else tinta2) { mostrar(t) }
                .apply { textSize = 12f; setPadding(0, 0, 0, 0); minWidth = 0; minimumWidth = 0; maxLines = 1 },
                LinearLayout.LayoutParams(0, dp(48), 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(10), dp(16), dp(32)) }
        when (p) {
            Pestana.ESTADO -> armarEstado(col)
            Pestana.CAZAR -> armarCazar(col)
            Pestana.EQUIPO -> armarEquipo(col)
            Pestana.BOT -> armarBot(col)
            Pestana.MISIONES -> armarMisiones(col)
            Pestana.BITACORA -> armarBitacora(col)
        }
        scroll.addView(col)
        val y = (contenido.getChildAt(0) as? ScrollView)?.scrollY ?: 0
        contenido.removeAllViews()
        contenido.addView(scroll)
        if (p == Pestana.ESTADO || p == Pestana.BITACORA || p == Pestana.MISIONES || p == Pestana.EQUIPO) scroll.post { scroll.scrollTo(0, y) }
    }

    // ── Estado ──────────────────────────────────────────────────────────────────────────────────

    private fun armarEstado(col: LinearLayout) {
        val activo = Registro.activo
        col.addView(titulo("RO Idle"))
        col.addView(texto("versión ${BuildConfigLite.version}", tinta2, 12f))

        if (!activo) {
            val c = Credenciales.leer(this)
            usuario = campo("Usuario del juego", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, c.usuario)
            contrasena = campo("Contraseña", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, c.contrasena)
            personaje = campo("Personaje: nombre o ranura (vacío = el primero)", InputType.TYPE_CLASS_TEXT, c.personaje)
            col.addView(usuario); col.addView(contrasena); col.addView(personaje)
        } else { usuario = null; contrasena = null; personaje = null }

        col.addView(boton(if (activo) "Desconectar" else "Conectar", if (activo) panel else ambar, if (activo) tinta else Color.parseColor("#1A1406")) { conectar() }, alto(56))

        val tarjeta = tarjeta(col)
        tarjeta.addView(texto(Registro.paso.texto, if (Registro.paso == Paso.CAZANDO) turquesa else tinta, 15f, true))
        val b = Registro.bot
        if (Registro.paso == Paso.CAZANDO) {
            tarjeta.addView(texto(b?.frase() ?: "Leyendo el bot…", if (b?.ligado == true) ambar else tinta2, 22f, true))
            val mapa = listOfNotNull(b?.mapaNombre, Registro.mapaActual.ifBlank { null }).distinct().joinToString(" · ")
            if (mapa.isNotEmpty()) tarjeta.addView(texto(mapa, tinta2, 14f))
            Registro.ritmoReal.takeIf { it.isNotBlank() }?.let { tarjeta.addView(texto(it, tinta2, 13f)) }
            val fila = fila(tarjeta)
            fila.addView(boton("Encender bot", turquesa, Color.parseColor("#06201E")) { orden("Encender") { it.encenderBot() } }, peso())
            fila.addView(boton("Apagar bot", panel, tinta) { orden("Apagar") { it.apagarBot() } }, peso())
        }
        if (!activo && Registro.motivoDeParada.isNotEmpty()) tarjeta.addView(texto("Detenida: ${Registro.motivoDeParada}", coral, 14f))

        val r = Registro.resumenSesion()
        if (r.isNotEmpty()) { val t = tarjeta(col); t.addView(texto("Esta sesión", tinta2, 12f)); t.addView(texto(r, tinta, 15f)) }
        armarBotin(col)
        if (Registro.ficha.isNotEmpty()) { val t = tarjeta(col); t.addView(texto(Registro.ficha, tinta, 14f)) }

        col.addView(texto("La app mantiene la conexión con la pantalla apagada. El bot del juego caza en el servidor mientras esté conectada. Para elegir mapa usa «Cazar»; para cambiar pociones, skills o qué recoger, «Bot».", tinta2, 13f).apply { setPadding(0, dp(14), 0, 0) })
    }

    /** Lo recogido en la sesión, con su valor vendido al NPC. */
    private fun armarBotin(col: LinearLayout) {
        val lineas = Registro.lineasBotin()
        if (lineas.isEmpty()) return
        val t = tarjeta(col)
        val total = lineas.sumOf { it.total }
        t.addView(texto("Botín de la sesión", tinta2, 12f))
        t.addView(texto("≈ %,d z".format(total), ambar, 22f, true))
        t.addView(texto("${lineas.sumOf { it.cantidad }} objetos recogidos · precio de venta al NPC", tinta2, 12f))
        lineas.take(25).forEach { l ->
            val f = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(3), 0, dp(3)) }
            f.addView(texto("${l.nombre} ×${l.cantidad}", tinta, 14f), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            f.addView(texto(if (l.precio > 0) "%,d z".format(l.total) else "sin precio", if (l.precio > 0) tinta else tinta2, 14f))
            t.addView(f)
        }
        if (lineas.size > 25) t.addView(texto("y ${lineas.size - 25} objetos más", tinta2, 12f))
        t.addView(texto("No incluye lo que el bot usa (pociones) ni la venta con Superfaturar.", tinta2, 11f))
    }

    private fun leerCampos(): Cuenta? {
        val u = usuario ?: return null
        return Cuenta(u.text.toString().trim(), contrasena!!.text.toString(), personaje!!.text.toString().trim())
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
        startForegroundService(Intent(this, ServicioCaza::class.java))
        Registro.activo = true
        mostrar(Pestana.ESTADO)
    }

    // ── Cazar ───────────────────────────────────────────────────────────────────────────────────

    private fun armarCazar(col: LinearLayout) {
        firmaCazarPintada = firmaCazar()
        col.addView(titulo("¿Qué buscas?"))
        val nivel = Registro.parametro("Nivel base")?.toInt() ?: Registro.catalogo?.nivel
        col.addView(texto(if (nivel != null) "Tu nivel: $nivel. Te muestro los mapas que ya tienes abiertos." else "Conéctate para saber tu nivel y los mapas abiertos.", tinta2, 14f))

        val fila = fila(col)
        listOf(Recomendador.Meta.EXP to "EXP", Recomendador.Meta.ZENY to "Zeny", Recomendador.Meta.OBJETO to "Un objeto").forEach { (m, t) ->
            fila.addView(boton(t, if (meta == m) turquesa else panel, if (meta == m) Color.parseColor("#06201E") else tinta) { meta = m; mostrar(Pestana.CAZAR) }, peso())
        }

        if (meta == Recomendador.Meta.OBJETO) {
            val busca = campo("Nombre del objeto o carta (español o portugués)", InputType.TYPE_CLASS_TEXT, textoObjeto)
            col.addView(busca)
            val resultados = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(resultados)
            fun pintarResultados() {
                resultados.removeAllViews()
                Registro.datos.buscar(textoObjeto, 8).forEach { o ->
                    val elegido = o.id == objetoElegido
                    resultados.addView(boton("${o.nombre}${if (o.nombrePt != o.nombre) " · ${o.nombrePt}" else ""}  (${o.tipo})", if (elegido) ambar else panel, if (elegido) Color.parseColor("#1A1406") else tinta) {
                        objetoElegido = o.id; mostrar(Pestana.CAZAR)
                    }.apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL; isAllCaps = false }, alto(48))
                }
            }
            busca.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { textoObjeto = s.toString(); objetoElegido = null; pintarResultados() }
            })
            if (objetoElegido == null) pintarResultados()
            objetoElegido?.let { id -> Registro.datos.objetos.firstOrNull { it.id == id }?.let { col.addView(texto("Buscando: ${it.nombre}", ambar, 16f, true).apply { setPadding(0, dp(8), 0, 0) }) } }
        }

        val cat = Registro.catalogo
        if (cat == null || nivel == null) {
            col.addView(texto("El catálogo de mapas lo manda el servidor al conectar. Conéctate en «Estado».", tinta2, 14f).apply { setPadding(0, dp(16), 0, 0) })
            return
        }
        val yo = Registro.luchador()
        val pocion = Registro.pocion()
        if (yo != null) {
            val t = tarjeta(col, linea)
            t.addView(texto("Tus números (${if (yo.fuente == "servidor") "del servidor" else "estimados con tus atributos y equipo"})", ambar, 14f, true))
            t.addView(texto("ATK ${yo.atkStatus} + ${yo.atkArma + yo.atkRefino} · HIT ${yo.hit} · ASPD ${yo.aspd} (${"%.2f".format(yo.intervaloSeg)} s por golpe) · Crítico ${"%.0f".format(yo.criticoPct)}%", tinta, 13f))
            t.addView(texto("DEF ${yo.defEquipo} + ${yo.defVit} · FLEE ${yo.flee} · HP ${yo.hpMax} · Arma: ${yo.armaTipo} · Poción: ${pocion.nombre}", tinta, 13f))
            t.addView(texto("Con esto simulo cada pelea: cuántos golpes necesitas, cuánto daño recibes y cuánto rinde cada mapa por hora." +
                if (Registro.calibracion != 1.0) " Ajustado con tu caza real (×${"%.2f".format(Registro.calibracion)} en el tiempo entre abates)." else " Se ajusta solo con lo que mida cazando.", tinta2, 12f))
        } else col.addView(texto("Aún no tengo tus números de combate (atributos, HP): mientras, ordeno por nivel.", tinta2, 13f))
        if (meta == Recomendador.Meta.OBJETO && objetoElegido == null) return
        val lista = Recomendador.sugerir(meta, nivel, cat, Registro.datos, objetoElegido, 10, yo, pocion, Registro.calibracion)
        if (lista.isEmpty()) {
            col.addView(texto(if (meta == Recomendador.Meta.OBJETO) "Ningún mapa que ya tengas abierto lo suelta. Sube de nivel o elige otro objeto." else "No hay mapas abiertos con datos.", coral, 14f).apply { setPadding(0, dp(16), 0, 0) })
            return
        }
        lista.forEachIndexed { i, s ->
            val t = tarjeta(col, if (i == 0) ambar else linea)
            t.addView(texto("${i + 1}. ${s.nombre}", tinta, 17f, true))
            t.addView(texto(s.valor, ambar, 15f, true))
            val r = s.rendimiento
            if (r == null) t.addView(texto("${s.detalle} · ${s.dificultad} · ${s.jugadores} jugadores ahora", tinta2, 13f))
            else {
                t.addView(texto(s.detalle + " · ${s.jugadores} jugadores ahora", tinta2, 13f))
                t.addView(texto("Riesgo: ${s.dificultad}", when (r.riesgo) { roidle.nucleo.Riesgo.SEGURO -> turquesa; roidle.nucleo.Riesgo.POCIONES -> tinta; else -> coral }, 13f, true))
                r.peleas.sortedByDescending { it.segundos }.take(3).forEach { p ->
                    t.addView(texto("· ${p.monstruo.nombre} (Nv ${p.monstruo.nivel}, ${p.monstruo.hp} HP): ${"%.1f".format(p.golpes)} golpes, ${"%.1f".format(p.segundos)} s, aciertas ${"%.0f".format(p.aciertoPct)}%, te quita ~${p.danoRecibido.toInt()} HP", tinta2, 12f))
                }
                r.notas.forEach { n -> t.addView(texto(n, coral, 12f)) }
            }
            // Qué hará el bot ahí: para un objeto, solo los que lo sueltan; para EXP o zeny, todos.
            val base = Registro.config
            val configNueva: JSONObject?
            val boton: String
            if (meta == Recomendador.Meta.OBJETO && objetoElegido != null) {
                val (atacar, ignorar) = Recomendador.quienLoSuelta(cat, s.mapa, objetoElegido!!)
                t.addView(texto("Ataca: " + atacar.joinToString(", ") { it.nombre }.ifBlank { "—" }, turquesa, 13f))
                if (ignorar.isNotEmpty()) t.addView(texto("Ignora: " + ignorar.joinToString(", ") { it.nombre }, tinta2, 13f))
                configNueva = base?.let { EditarConfig.evitar(it, ignorar.map { m -> m.id }) }
                boton = if (ignorar.isEmpty()) "Ir y cazar aquí" else "Ir y cazar solo los que lo sueltan"
            } else {
                configNueva = base?.let { if (EditarConfig.evitadosDe(it).isEmpty()) null else EditarConfig.evitar(it, emptyList()) }
                if (configNueva != null) t.addView(texto("Quita tu lista de monstruos a evitar: caza todos.", tinta2, 12f))
                boton = "Ir y cazar aquí"
            }
            t.addView(boton(boton, if (i == 0) ambar else Color.parseColor("#1F2631"), if (i == 0) Color.parseColor("#1A1406") else tinta) {
                Registro.objetoBuscado = if (meta == Recomendador.Meta.OBJETO) objetoElegido else null
                orden("Viajar a ${s.nombre}") { it.viajarYCazar(s.mapa, configNueva) }
                mostrar(Pestana.ESTADO)
            }, alto(48))
        }
        col.addView(texto(if (meta == Recomendador.Meta.OBJETO) "Al tocar el botón, el bot ignora a los monstruos que no sueltan el objeto (los pone en «monstruos a evitar») y se enciende al llegar. Para volver a cazar todo, usa EXP o Zeny, o cambia la lista en «Bot»." else (if (yo != null) "Cálculo pre-renovación con tus números: daño por golpe (ATK, tamaño del monstruo, elemento, su DEF y VIT), acierto (tu HIT contra su FLEE), críticos, tu ASPD, el daño que te hace (su ATK contra tu DEF y FLEE), tu regeneración y las pociones. No cuenta skills ni cartas. " else "") + (if (meta == Recomendador.Meta.ZENY) "En este servidor los monstruos no sueltan zeny (la wiki marca «Zeny direto 0–0» en todos): el zeny sale de vender lo que sueltan al NPC, y eso es lo que suma cada mapa, con la probabilidad de cada objeto. Los legendarios no cuentan. " else "") + "Orden: EXP (o zeny del botín vendido al NPC) frente al HP de los monstruos, con la tabla de EXP por nivel del servidor; baja los mapas difíciles y los muy llenos. No toma en cuenta tu equipo.", tinta2, 12f).apply { setPadding(0, dp(10), 0, 0) })
    }

    // ── Equipo ──────────────────────────────────────────────────────────────────────────────────

    private fun nombreDe(id: Int) = Registro.datos.objeto(id)?.nombre ?: "Objeto $id"

    private fun armarEquipo(col: LinearLayout) {
        firmaEquipoPintada = firmaEquipo()
        col.addView(titulo("Tu equipo"))
        val puesto = Registro.mochila.filter { it.equipado }.sortedBy { roidle.nucleo.Ranura.orden(it.puesto) }
        if (puesto.isEmpty()) {
            col.addView(texto(if (Registro.paso == Paso.CAZANDO) "El servidor manda tu mochila al entrar a un mapa. Si no aparece, viaja a otro mapa o reconecta." else "Conéctate en «Estado»: el servidor manda lo que llevas puesto al entrar al mapa.", tinta2, 14f))
            return
        }
        Registro.ficha.lineSequence().firstOrNull()?.let { col.addView(texto(it, tinta2, 14f)) }
        col.addView(texto("Toca una pieza para ver qué pide subirla y dónde conseguirlo.", tinta2, 13f))
        val tabla = Registro.datos.refino
        puesto.forEach { o ->
            val obj = Registro.datos.objeto(o.itemId)
            val elegida = piezaElegida == o.indice
            val t = tarjeta(col, if (elegida) ambar else linea)
            val cartas = o.cartas.count { it != 0 }
            t.addView(texto(roidle.nucleo.Ranura.nombre(o.puesto), tinta2, 12f))
            t.addView(texto((if (o.refino > 0) "+${o.refino} " else "") + nombreDe(o.itemId) + if (cartas > 0) "  · $cartas carta${if (cartas > 1) "s" else ""}" else "", tinta, 17f, true))
            val paso = obj?.equipo?.let { tabla?.siguiente(it, o.refino) }
            t.addView(texto(when {
                obj?.equipo == null -> "No se refina."
                !obj.equipo!!.refinable -> "Esta pieza no se refina."
                paso == null -> "Ya está en el máximo (+${tabla?.tope ?: 10})."
                else -> "Siguiente: +${paso.a} con ${nombreDe(paso.material)}" + if (paso.esSeguro) " · seguro" else " · ${fmtPct(paso.chancePct)} de éxito"
            }, if (paso == null) tinta2 else if (paso.esSeguro) turquesa else coral, 14f))
            t.setOnClickListener { piezaElegida = if (elegida) null else o.indice; mostrar(Pestana.EQUIPO) }
            if (elegida && paso != null && obj?.equipo != null) detallePieza(t, o, obj.equipo!!, paso)
        }
    }

    private fun fmtPct(v: Double) = if (v % 1.0 == 0.0) "${v.toInt()}%" else "%.1f%%".format(v)

    private fun detallePieza(t: LinearLayout, o: roidle.nucleo.EnMochila, eq: roidle.nucleo.DatosDelJuego.Equipo, paso: roidle.nucleo.TablaDeRefino.Paso) {
        val tabla = Registro.datos.refino ?: return
        val mat = paso.material
        val tiene = Registro.mochila.filter { it.itemId == mat }.sumOf { it.cantidad }
        val bruto = tabla.brutos[mat]
        val tieneBruto = bruto?.let { b -> Registro.mochila.filter { it.itemId == b }.sumOf { it.cantidad } } ?: 0
        t.addView(texto("Para +${paso.a}", ambar, 15f, true).apply { setPadding(0, dp(10), 0, 0) })
        t.addView(texto("• 1 ${nombreDe(mat)} por intento (tienes $tiene${if (bruto != null && tieneBruto > 0) " y $tieneBruto ${nombreDe(bruto)}: 5 hacen 1" else ""})", tinta, 14f))
        if (mat in tabla.dobles) t.addView(texto("  El servidor marca ${nombreDe(mat)} como «material en doble»: junta 2 por si acaso.", tinta2, 12f))
        t.addView(texto("• ${"%,d".format(paso.zeny)} z al refinador", tinta, 14f))
        t.addView(texto(if (paso.esSeguro) "• Éxito seguro (esta pieza es segura hasta +${paso.seguroHasta})"
            else "• ${fmtPct(paso.chancePct)} de éxito" + (if (paso.bajaPct > 0) "; si falla, ${fmtPct(paso.bajaPct)} de bajar un nivel" else "") + ". Segura hasta +${paso.seguroHasta}.", if (paso.esSeguro) turquesa else coral, 14f))
        // Lo que falta hasta el seguro (o solo el siguiente, si ya pasó el seguro).
        val hasta = maxOf(paso.a, paso.seguroHasta)
        var n = o.refino; var piezas = 0; var zeny = 0
        val mats = LinkedHashMap<Int, Int>()
        while (n < hasta) { val p = tabla.siguiente(eq, n) ?: break; mats[p.material] = (mats[p.material] ?: 0) + 1; zeny += p.zeny; piezas++; n++ }
        if (piezas > 1) t.addView(texto("Hasta +$hasta (lo seguro): " + mats.entries.joinToString(" + ") { "${it.value} ${nombreDe(it.key)}" } + " · ${"%,d".format(zeny)} z", tinta2, 13f))
        if (tabla.refinador.isNotBlank()) t.addView(texto("Refinador: ${tabla.refinador}", tinta2, 13f))

        val falta = (mats[mat] ?: 1) - tiene - tieneBruto / 5
        t.addView(texto(if (falta > 0) "Te faltan $falta ${nombreDe(mat)}." else "Ya tienes el material. Ve con el refinador.", if (falta > 0) ambar else turquesa, 14f, true).apply { setPadding(0, dp(8), 0, 0) })
        Registro.datos.objeto(mat)?.tiendas?.takeIf { it.isNotEmpty() }?.let { t.addView(texto("Se compra en: " + it.joinToString(" · "), tinta2, 13f)) }

        val nivel = Registro.parametro("Nivel base")?.toInt() ?: Registro.catalogo?.nivel
        val cat = Registro.catalogo
        if (cat == null || nivel == null) { t.addView(texto("Conéctate para saber dónde cazarlo a tu nivel.", tinta2, 13f)); return }
        val r = roidle.nucleo.ConseguirMaterial.buscar(mat, nivel, cat, Registro.datos, 4, Registro.luchador(), Registro.pocion(), Registro.calibracion)
        t.addView(texto("Dónde conseguirlo sin morir (Nv $nivel)", ambar, 15f, true).apply { setPadding(0, dp(12), 0, 0) })
        r.aviso?.let { t.addView(texto(it, coral, 13f)) }
        r.opciones.forEachIndexed { i, op ->
            val s = op.sugerencia
            val (atacar, ignorar) = Recomendador.quienLoSuelta(cat, s.mapa, op.objetoId)
            t.addView(texto("${i + 1}. ${s.nombre} · ${s.dificultad}", tinta, 15f, true).apply { setPadding(0, dp(8), 0, 0) })
            t.addView(texto("${if (op.bruto) nombreDe(op.objetoId) + ": " else ""}${s.valor}", ambar, 13f))
            t.addView(texto("${s.detalle} · ${s.jugadores} jugadores", tinta2, 12f))
            t.addView(texto("Ataca: " + atacar.joinToString(", ") { it.nombre }.ifBlank { "—" }, turquesa, 12f))
            if (ignorar.isNotEmpty()) t.addView(texto("Ignora: " + ignorar.joinToString(", ") { it.nombre }, tinta2, 12f))
            val configNueva = Registro.config?.let { EditarConfig.evitar(it, ignorar.map { m -> m.id }) }
            t.addView(boton(if (i == 0) "Ir a conseguirlo aquí" else "Ir aquí", if (i == 0) ambar else Color.parseColor("#1F2631"), if (i == 0) Color.parseColor("#1A1406") else tinta) {
                Registro.objetoBuscado = op.objetoId
                orden("Conseguir ${nombreDe(op.objetoId)} en ${s.nombre}") { it.viajarYCazar(s.mapa, configNueva) }
                mostrar(Pestana.ESTADO)
            }, alto(48))
        }
        if (r.opciones.isNotEmpty()) t.addView(texto("El bot viaja, ataca solo a los que lo sueltan (los demás quedan en «monstruos a evitar») y te avisa cuando cae. Solo propongo mapas donde, con tus números, no pierdes más HP del que recuperas con pociones; si no hay, aviso.", tinta2, 12f).apply { setPadding(0, dp(8), 0, 0) })
    }

    // ── Bot ─────────────────────────────────────────────────────────────────────────────────────

    private fun armarBot(col: LinearLayout) {
        col.addView(titulo("Configuración del bot"))
        val servidor = Registro.config
        if (servidor == null) {
            col.addView(texto("La config la manda el servidor al conectar. Conéctate en «Estado».", tinta2, 14f))
            return
        }
        if (borrador == null || borradorVersion != Registro.versionConfig) { borrador = EditarConfig.copiar(servidor); borradorVersion = Registro.versionConfig }
        val c = borrador!!

        // Modo de ataque
        seccion(col, "Cómo atacar")
        val grupo = RadioGroup(this)
        listOf("apenas-basico" to "Solo ataque básico", "skills-e-basico" to "Habilidades y ataque básico", "apenas-skills" to "Solo habilidades").forEach { (v, t) ->
            grupo.addView(radio(t, EditarConfig.modo(c) == v) { borrador = EditarConfig.modoDeAtaque(borrador!!, v) })
        }
        col.addView(grupo)

        // Skills
        seccion(col, "Habilidades que usa (hasta 5, en orden)")
        val atacables = Registro.skills.filter { it.sirveParaAtacar }
        if (atacables.isEmpty()) col.addView(texto("Tu personaje todavía no tiene habilidades de ataque que el bot sepa usar.", tinta2, 13f))
        atacables.forEach { s ->
            col.addView(casilla("${s.nombre} (nivel ${s.nivel})", s.id in EditarConfig.skillsDe(c)) { si ->
                val actual = EditarConfig.skillsDe(borrador!!).toMutableList()
                if (si) { if (actual.size >= 5) { aviso("Máximo 5 habilidades."); return@casilla false }; actual += s.id } else actual -= s.id
                borrador = EditarConfig.skills(borrador!!, actual); true
            })
        }

        // Pociones
        listOf(Triple("pocoesHp", "Pociones de HP", true), Triple("pocoesSp", "Pociones de SP", false)).forEach { (cual, nombre, esHp) ->
            seccion(col, nombre)
            val (items, umbral) = EditarConfig.pocionesDe(c, cual)
            val disponibles = Registro.pociones.filter { if (esHp) it.hp else it.sp }
            if (disponibles.isEmpty()) col.addView(texto("No tienes pociones de este tipo en la mochila.", tinta2, 13f))
            disponibles.forEach { p ->
                col.addView(casilla("${p.nombre} (${p.cantidad})", p.id in items) { si ->
                    val (act, um) = EditarConfig.pocionesDe(borrador!!, cual)
                    borrador = EditarConfig.pociones(borrador!!, cual, if (si) act + p.id else act - p.id, um); true
                })
            }
            col.addView(numero("Tomar cuando el ${if (esHp) "HP" else "SP"} baje de (%)", umbral) { v ->
                val (act, _) = EditarConfig.pocionesDe(borrador!!, cual)
                borrador = EditarConfig.pociones(borrador!!, cual, act, v)
            })
        }

        // Recoger
        seccion(col, "Recoger objetos")
        val (recoge, radioRec) = EditarConfig.recogerDe(c)
        col.addView(casilla("Recoger lo que cae", recoge) { si -> borrador = EditarConfig.recoger(borrador!!, si, EditarConfig.recogerDe(borrador!!).second); true })
        col.addView(numero("Distancia para recoger (1 a 20)", radioRec) { v -> borrador = EditarConfig.recoger(borrador!!, EditarConfig.recogerDe(borrador!!).first, v) })

        // Monstruos a evitar
        seccion(col, "Monstruos a evitar en este mapa")
        val evitados = EditarConfig.evitadosDe(c)
        val delMapa = Registro.monstruos
        if (delMapa.isEmpty()) col.addView(texto("Aparecen cuando estás en un mapa de caza (ahora: ${Registro.mapaActual.ifBlank { "?" }}).", tinta2, 13f))
        delMapa.forEach { m ->
            col.addView(casilla(m.nombre + if (!m.enElMapa) " (otro mapa)" else "", m.especie in evitados) { si ->
                val l = EditarConfig.evitadosDe(borrador!!)
                borrador = EditarConfig.evitar(borrador!!, if (si) l + m.especie else l - m.especie); true
            })
        }

        // Build
        armarBuild(col)

        // Acciones
        val acc = tarjeta(col)
        acc.addView(boton("Guardar en el bot", ambar, Color.parseColor("#1A1406")) {
            val b = borrador ?: return@boton
            orden("Guardar config") { it.guardarConfig(b) }
            aviso("Guardando… el resultado sale en la bitácora.")
        }, alto(52))
        val f2 = fila(acc)
        f2.addView(boton("Deshacer cambios", panel, tinta) { borrador = null; mostrar(Pestana.BOT) }, peso())
        f2.addView(boton("Volver a la de antes", panel, tinta) {
            val o = Registro.configOriginal ?: return@boton
            orden("Volver a la config de antes") { it.guardarConfig(o) }
            aviso("Vuelvo a la primera config que vio la app.")
        }, peso())
        acc.addView(texto("«Volver a la de antes» pone la config que tenía el bot la primera vez que la app se conectó.", tinta2, 12f))
    }

    /** Qué build sigue la app para repartir los puntos al subir de nivel. */
    private fun armarBuild(col: LinearLayout) {
        seccion(col, "Seguir una build (reparte los puntos solo)")
        val clase = Registro.clase?.let { roidle.nucleo.SeguirBuild.CLASES[it] }
        val elegida = Preferencias.build(this)
        val builds = roidle.nucleo.SeguirBuild.buildsPara(Registro.datos.builds, clase)
        col.addView(texto(if (clase != null) "Builds para tu clase (${clase}):" else "Builds de la wiki:", tinta2, 13f))
        val grupo = RadioGroup(this)
        grupo.addView(radio("No seguir build (reparto yo)", elegida == null) { elegirBuild(null) })
        builds.forEach { b -> grupo.addView(radio(b.nombre, b.id == elegida) { elegirBuild(b) }) }
        col.addView(grupo)
        val b = builds.firstOrNull { it.id == elegida } ?: Registro.datos.builds.firstOrNull { it.id == elegida }
        if (b != null) {
            val nivel = Registro.parametro("Nivel base")?.toInt() ?: 1
            val f = b.fase(nivel)
            val a = Registro.atributos
            if (f != null) {
                val obj = f.objetivo.lista()
                val act = a?.lista()
                col.addView(texto("Objetivo hasta Nv ${f.hasta}: " + roidle.nucleo.Atributos.NOMBRES.indices.joinToString(" · ") { i ->
                    "${roidle.nucleo.Atributos.NOMBRES[i]} ${act?.get(i)?.let { "$it/" } ?: ""}${obj[i]}"
                }, tinta, 13f))
            }
            col.addView(texto("Puntos libres: ${Registro.puntosAtributo} de atributo · ${Registro.puntosHabilidad} de habilidad. Se reparten solos mientras esté conectada.", tinta2, 12f))
        }
    }

    private fun elegirBuild(b: roidle.nucleo.Build?) {
        if (b?.id == Preferencias.build(this)) return
        Preferencias.guardarBuild(this, b?.id)
        ServicioCaza.orden { it.seguirBuild(b) }
    }

    // ── Misiones ────────────────────────────────────────────────────────────────────────────────

    private fun armarMisiones(col: LinearLayout) {
        col.addView(titulo("Misiones"))
        val datos = Registro.misiones
        if (datos == null) {
            col.addView(texto(if (Registro.paso == Paso.CAZANDO) "Pidiendo tus misiones al servidor…" else "Las misiones las manda el servidor al conectar. Conéctate en «Estado».", tinta2, 14f))
            if (Registro.paso == Paso.CAZANDO) col.addView(boton("Volver a pedir", panel, tinta) { orden("Pedir misiones") { it.pedirMisiones() } }, alto(48))
            return
        }
        val lista = datos.misiones
        col.addView(texto("Aceptadas: ${datos.aceptadas}${datos.maximoAceptadas?.let { " de $it" } ?: ""} · se actualizan solas cada 2 minutos.", tinta2, 13f))
        col.addView(boton("Actualizar ahora", panel, tinta) { orden("Pedir misiones") { it.pedirMisiones() } }, alto(44))
        if (lista.isEmpty()) { col.addView(texto("No tienes misiones.", tinta2, 14f)); return }
        listOf("Listas para entregar", "En curso", "Disponibles", "Bloqueadas", "Terminadas").forEach { g ->
            val del = lista.filter { it.grupo == g }
            if (del.isEmpty()) return@forEach
            seccion(col, "$g (${del.size})")
            del.take(if (g == "Terminadas") 10 else 60).forEach { m ->
                val t = tarjeta(col, if (g == "Listas para entregar") ambar else linea)
                t.addView(texto(m.nombre, tinta, 16f, true))
                val sub = listOfNotNull(m.dificultad.takeIf { it.isNotBlank() }?.let { "dificultad $it" }, m.npc?.let { "NPC: $it" }).joinToString(" · ")
                if (sub.isNotEmpty()) t.addView(texto(sub, tinta2, 12f))
                m.objetivos.forEach { o ->
                    val donde = o.mapaNombre?.let { " · $it" } ?: ""
                    t.addView(texto((if (o.completo) "✓ " else "• ") + o.texto + (if (o.progreso().isNotEmpty()) "  ${o.progreso()}" else "") + donde, if (o.completo) turquesa else tinta, 14f))
                }
                if (m.recompensas.isNotEmpty()) t.addView(texto("Recompensa: " + m.recompensas.joinToString(", "), ambar, 13f))

                // Botones (los mismos que la ventana de misiones del juego)
                val f = fila(t)
                when {
                    m.lista -> f.addView(boton("Entregar", ambar, Color.parseColor("#1A1406")) { orden("Entregar") { it.mision("finalizar", m.id) } }, peso())
                    m.sePuedeAceptar && !datos.sinVaga -> f.addView(boton("Aceptar", turquesa, Color.parseColor("#06201E")) { orden("Aceptar") { it.mision("iniciar", m.id) } }, peso())
                    m.sePuedeAceptar && datos.sinVaga -> t.addView(texto("Sin vaga: entrega o abandona otra para aceptarla.", tinta2, 12f))
                    !m.aceptada && !m.ejecutable && m.estado == "disponivel" -> t.addView(texto("Se hace hablando con el NPC dentro del juego.", tinta2, 12f))
                }
                val destino = m.destino
                if (m.aceptada && destino != null) {
                    val (atacar, ignorar) = roidle.nucleo.LectorDeMisiones.aQuienAtacar(destino, Registro.catalogo)
                    f.addView(boton("Ir a cazar", Color.parseColor("#1F2631"), tinta) {
                        val base = Registro.config
                        val config = base?.let { EditarConfig.evitar(it, ignorar.map { x -> x.id }) }
                        Registro.objetoBuscado = destino.itemId
                        orden("Ir a cazar para «${m.nombre}»") { it.viajarYCazar(destino.mapa!!, config) }
                        mostrar(Pestana.ESTADO)
                    }, peso())
                    if (atacar.isNotEmpty() && ignorar.isNotEmpty()) t.addView(texto("Al ir: ataca ${atacar.joinToString(", ") { it.nombre }} · ignora ${ignorar.joinToString(", ") { it.nombre }}", tinta2, 12f))
                }
                if (m.aceptada) f.addView(boton("Abandonar", panel, tinta2) { orden("Abandonar") { it.mision("abandonar", m.id) } }, peso())
            }
        }
    }

    // ── Bitácora ────────────────────────────────────────────────────────────────────────────────

    private fun armarBitacora(col: LinearLayout) {
        col.addView(boton("Copiar todo (para mandarlo)", ambar, Color.parseColor("#1A1406")) {
            val pp = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            pp.setPrimaryClip(ClipData.newPlainText("RO Idle", Registro.todo()))
            aviso("Copiado. Pégalo en el chat.")
        }, alto(52))
        col.addView(TextView(this).apply {
            text = Registro.bitacora(200).ifEmpty { "Aún no hay nada en la bitácora." }
            typeface = Typeface.MONOSPACE; textSize = 12f; setTextColor(tinta2); setTextIsSelectable(true)
            setPadding(0, dp(12), 0, 0)
        })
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

    // ── Piezas de pantalla ──────────────────────────────────────────────────────────────────────

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun alto(h: Int) = LinearLayout.LayoutParams(-1, dp(h)).apply { topMargin = dp(8) }
    private fun peso() = LinearLayout.LayoutParams(0, dp(48), 1f).apply { setMargins(dp(3), 0, dp(3), 0) }
    private fun aviso(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    private fun fondoRedondo(color: Int, borde: Int? = null) = GradientDrawable().apply {
        cornerRadius = dp(12).toFloat(); setColor(color); borde?.let { setStroke(dp(1), it) }
    }

    private fun titulo(t: String) = texto(t, tinta, 26f, true).apply { setPadding(0, dp(6), 0, dp(4)) }

    private fun texto(t: String, color: Int, tam: Float, negrita: Boolean = false) = TextView(this).apply {
        text = t; setTextColor(color); textSize = tam; if (negrita) setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(2), 0, dp(2))
    }

    private fun seccion(col: LinearLayout, t: String) = col.addView(texto(t, ambar, 15f, true).apply { setPadding(0, dp(18), 0, dp(4)) })

    private fun boton(t: String, fondoC: Int, tintaC: Int, alTocar: () -> Unit) = Button(this).apply {
        text = t; setTextColor(tintaC); isAllCaps = false; textSize = 15f
        background = fondoRedondo(fondoC); minHeight = dp(44); minimumHeight = dp(44)
        setOnClickListener { alTocar() }
    }

    private fun campo(pista: String, tipo: Int, valor: String) = EditText(this).apply {
        hint = pista; inputType = tipo; setSingleLine(true); setText(valor)
        setTextColor(tinta); setHintTextColor(tinta2); background = fondoRedondo(panel, linea)
        setPadding(dp(14), 0, dp(14), 0); minHeight = dp(52)
        layoutParams = LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(8) }
    }

    private fun numero(etiqueta: String, valor: Int, alCambiar: (Int) -> Unit): View {
        val fila = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(4), 0, dp(4)) }
        fila.addView(texto(etiqueta, tinta, 14f), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        fila.addView(EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER; setText(valor.toString()); setTextColor(tinta); gravity = Gravity.CENTER
            background = fondoRedondo(panel, linea)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { s.toString().toIntOrNull()?.let(alCambiar) }
            })
        }, LinearLayout.LayoutParams(dp(84), dp(48)))
        return fila
    }

    private fun casilla(t: String, marcada: Boolean, alCambiar: (Boolean) -> Boolean) = CheckBox(this).apply {
        text = t; isChecked = marcada; setTextColor(tinta); textSize = 15f; minHeight = dp(48)
        buttonTintList = ColorStateList.valueOf(ambar)
        setOnCheckedChangeListener { v, si -> if (!alCambiar(si)) v.isChecked = !si }
    }

    private fun radio(t: String, marcado: Boolean, alElegir: () -> Unit) = RadioButton(this).apply {
        text = t; isChecked = marcado; setTextColor(tinta); textSize = 15f; minHeight = dp(48); id = View.generateViewId()
        buttonTintList = ColorStateList.valueOf(ambar)
        setOnCheckedChangeListener { _, si -> if (si) alElegir() }
    }

    private fun tarjeta(col: LinearLayout, borde: Int = linea) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; background = fondoRedondo(panel, borde); setPadding(dp(14), dp(12), dp(14), dp(12))
        col.addView(this, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })
    }

    private fun fila(padre: LinearLayout) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        padre.addView(this, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
    }

}
