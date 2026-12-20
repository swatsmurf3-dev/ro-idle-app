package roidle.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * El estilo de los paneles de antes que siguen en Ajustes › Más ajustes, con los colores y las letras del diseño «Tablero» (v1.265;
 * antes «noche y oro», v1.201): fondo casi negro, acento violeta, cifras y títulos en Space Grotesk y el texto en Inter. Las pantallas
 * nuevas son de Compose (paquete ui); aquí viven las piezas que arma MainActivity.
 */
object Hud {
    val FONDO = Color.parseColor("#0E1016")
    val FONDO_NAV = Color.parseColor("#12141B")
    val PANEL = Color.parseColor("#171A23")
    val LINEA = Color.parseColor("#2A2F3D")
    val LINEA2 = Color.parseColor("#3A4050")
    val TINTA = Color.parseColor("#EEF0F6")
    val TENUE = Color.parseColor("#AEB4C3")
    val APAGADO = Color.parseColor("#7C8396")
    /** El acento (se llamaba cian en el estilo de antes): el violeta del diseño «Tablero» (v1.265; antes, el dorado). */
    val CIAN = Color.parseColor("#A493FF")
    /** El texto sobre el acento. */
    val CIAN_OSCURO = Color.parseColor("#0E1016")
    val AMBAR = Color.parseColor("#F3B54A")
    val AMBAR_OSCURO = Color.parseColor("#2E2614")
    val ROJO = Color.parseColor("#F36F68")
    val ROJO_SUAVE = Color.parseColor("#F4A19B")
    val ROJO_FONDO = Color.parseColor("#35191B")
    val AZUL = Color.parseColor("#6FA8FF")
    /** Los de los tiers (v1.298), como en Compose (RoColores): verde SSS a S, ámbar A y B, naranja C y D, rojo F. */
    val VERDE = Color.parseColor("#5AD58C")
    val NARANJA = Color.parseColor("#F59A5B")

    fun colorDeTier(tier: String?): Int = when (tier) {
        "SSS", "SS", "S" -> VERDE
        "A", "B" -> AMBAR
        "C", "D" -> NARANJA
        "F" -> ROJO
        else -> APAGADO
    }

    private var titulos: Typeface? = null
    private var titulosMedio: Typeface? = null
    private var mono: Typeface? = null
    private var monoNegrita: Typeface? = null
    /** Píxeles por dp (para el radio de las esquinas de [Recorte]). */
    var densidad = 2.75f
        private set

    fun cargar(c: Context) {
        densidad = c.resources.displayMetrics.density
        if (titulos != null) return
        fun f(id: Int, r: Typeface) = try { c.resources.getFont(id) } catch (e: Exception) { r }
        titulos = f(R.font.space_grotesk_semibold, Typeface.DEFAULT_BOLD)
        titulosMedio = f(R.font.inter_medium, Typeface.DEFAULT)
        mono = f(R.font.inter_semibold, Typeface.DEFAULT_BOLD)
        monoNegrita = f(R.font.space_grotesk_bold, Typeface.DEFAULT_BOLD)
    }

    /** Títulos: Space Grotesk 600. */
    fun titulo() = titulos ?: Typeface.DEFAULT_BOLD
    /** Texto: Inter 500. */
    fun medio() = titulosMedio ?: Typeface.DEFAULT
    /** Rótulos y botones: Inter 600 (se llamaba «mono» en el estilo de antes). */
    fun mono() = mono ?: Typeface.DEFAULT_BOLD
    /** Números: Space Grotesk 700. */
    fun monoNegrita() = monoNegrita ?: Typeface.DEFAULT_BOLD
}

/**
 * El fondo de una pieza: rectángulo de esquinas redondeadas ([radio] en dp; 14 por defecto), relleno y borde opcional. [corte],
 * [arriba] y [abajo] eran las esquinas cortadas del estilo de antes: ya no se usan.
 */
class Recorte(
    private val relleno: Int,
    private val borde: Int? = null,
    @Suppress("unused") private val corte: Float = 0f,
    @Suppress("unused") private val arriba: Boolean = true,
    @Suppress("unused") private val abajo: Boolean = true,
    private val grosor: Float = 2f,
    private val radio: Float = 14f,
) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(c: Canvas) {
        val r = RectF(bounds)
        val g = if (borde != null) grosor / 2 else 0f
        r.inset(g, g)
        val rr = (radio * Hud.densidad).coerceAtMost(minOf(r.width(), r.height()) / 2)
        p.style = Paint.Style.FILL; p.color = relleno
        if (Color.alpha(relleno) > 0) c.drawRoundRect(r, rr, rr, p)
        borde?.let { p.style = Paint.Style.STROKE; p.strokeWidth = grosor; p.color = it; c.drawRoundRect(r, rr, rr, p) }
    }

    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(cf: android.graphics.ColorFilter?) { p.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** Iconos de trazo de las pestañas (24×24, como en el diseño). */
class Icono(c: Context, private val cual: String) : View(c) {
    var color = Hud.TENUE
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

    override fun onDraw(c: Canvas) {
        val s = width / 24f
        p.color = color; p.strokeWidth = 1.8f * s
        c.save(); c.scale(s, s)
        val q = Path()
        when (cual) {
            "estado" -> { c.drawCircle(12f, 12f, 8f, p.also { it.strokeWidth = 1.8f }); q.moveTo(12f, 2f); q.lineTo(12f, 6f); q.moveTo(12f, 18f); q.lineTo(12f, 22f); q.moveTo(2f, 12f); q.lineTo(6f, 12f); q.moveTo(18f, 12f); q.lineTo(22f, 12f) }
            "cazar" -> { q.moveTo(3f, 6f); q.lineTo(9f, 3f); q.lineTo(15f, 6f); q.lineTo(21f, 3f); q.lineTo(21f, 18f); q.lineTo(15f, 21f); q.lineTo(9f, 18f); q.lineTo(3f, 21f); q.close(); q.moveTo(9f, 3f); q.lineTo(9f, 18f); q.moveTo(15f, 6f); q.lineTo(15f, 21f) }
            "equipo" -> { q.moveTo(8f, 3f); q.lineTo(16f, 3f); q.lineTo(17f, 8f); q.lineTo(12f, 21f); q.lineTo(7f, 8f); q.close(); q.moveTo(7f, 8f); q.lineTo(17f, 8f) }
            "bot" -> { c.drawRoundRect(RectF(5f, 7f, 19f, 18f), 2f, 2f, p.also { it.strokeWidth = 1.8f }); q.moveTo(12f, 3f); q.lineTo(12f, 7f); c.drawCircle(9f, 12f, 0.8f, p); c.drawCircle(15f, 12f, 0.8f, p) }
            "misiones" -> { q.moveTo(4f, 6f); q.lineTo(20f, 6f); q.moveTo(4f, 12f); q.lineTo(20f, 12f); q.moveTo(4f, 18f); q.lineTo(14f, 18f) }
            "registro" -> { q.moveTo(4f, 17f); q.lineTo(10f, 11f); q.lineTo(4f, 5f); q.moveTo(12f, 19f); q.lineTo(20f, 19f) }
            "candado" -> { c.drawRect(5f, 11f, 19f, 20f, p.also { it.strokeWidth = 1.8f }); q.moveTo(8f, 11f); q.lineTo(8f, 8f); q.arcTo(RectF(8f, 4f, 16f, 12f), 180f, 180f); q.lineTo(16f, 11f) }
        }
        p.strokeWidth = 1.8f
        c.drawPath(q, p)
        c.restore()
    }
}

/** Constructor de piezas con las medidas del diseño. */
class Piezas(private val c: Context) {
    fun dp(v: Int): Int = (v * c.resources.displayMetrics.density).toInt()
    fun dpf(v: Float): Float = v * c.resources.displayMetrics.density

    fun texto(t: CharSequence, color: Int = Hud.TINTA, tam: Float = 14f, fuente: Typeface = Hud.medio()) = TextView(c).apply {
        text = t; setTextColor(color); textSize = tam; typeface = fuente; includeFontPadding = false
        setLineSpacing(dpf(2f), 1f)
    }

    /** Rótulo pequeño en mayúsculas (Inter 600), como «PASE DE BATALLA». */
    fun rotulo(t: String, color: Int = Hud.TENUE, tam: Float = 10.5f) = texto(t.uppercase(), color, tam, Hud.mono()).apply { letterSpacing = 0.07f }

    fun numero(t: String, color: Int = Hud.TINTA, tam: Float = 22f) = texto(t, color, tam, Hud.monoNegrita())

    fun titulo(t: String, tam: Float = 24f) = texto(t, Hud.TINTA, tam, Hud.titulo())

    fun columna(gap: Int = 8) = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; tag = gap }
    fun fila(gap: Int = 8) = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; tag = gap }

    /** Agrega [v] a [padre] respetando el espacio entre hijos guardado en el tag del padre. */
    fun poner(padre: LinearLayout, v: View, ancho: Int = ViewGroup.LayoutParams.MATCH_PARENT, alto: Int = ViewGroup.LayoutParams.WRAP_CONTENT, peso: Float = 0f): View {
        val gap = (padre.tag as? Int) ?: 0
        val lp = LinearLayout.LayoutParams(if (peso > 0 && padre.orientation == LinearLayout.HORIZONTAL) 0 else ancho, alto, peso)
        if (padre.childCount > 0) { if (padre.orientation == LinearLayout.VERTICAL) lp.topMargin = dp(gap) else lp.leftMargin = dp(gap) }
        padre.addView(v, lp)
        return v
    }

    fun panel(borde: Int = Hud.LINEA, corte: Boolean = false, relleno: Int = Hud.PANEL, pad: Int = 12, gap: Int = 8) = columna(gap).apply {
        background = Recorte(relleno, borde, 0f, false, false, dpf(1f), if (corte) 18f else 16f)
        setPadding(dp(pad + 2), dp(pad), dp(pad + 2), dp(pad))
    }

    /** Botón principal relleno (dorado). */
    fun boton(t: String, relleno: Int = Hud.CIAN, tinta: Int = Hud.CIAN_OSCURO, alto: Int = 48, alTocar: () -> Unit) = texto(t, tinta, 14.5f, Hud.mono()).apply {
        gravity = Gravity.CENTER; minHeight = dp(alto); setPadding(dp(12), 0, dp(12), 0)
        background = Recorte(relleno, null, 0f, false, false)
        isClickable = true; isFocusable = true; contentDescription = t
        setOnClickListener { alTocar() }
    }

    /** Botón de contorno. */
    fun botonLinea(t: String, borde: Int = Hud.LINEA2, tinta: Int = Hud.TINTA, alto: Int = 48, alTocar: () -> Unit) = texto(t, tinta, 14f, Hud.mono()).apply {
        gravity = Gravity.CENTER; minHeight = dp(alto); setPadding(dp(12), 0, dp(12), 0)
        background = Recorte(Color.TRANSPARENT, borde, 0f, false, false, dpf(1f))
        isClickable = true; isFocusable = true; contentDescription = t
        setOnClickListener { alTocar() }
    }

    /** Una insignia de tier (v1.298): «SSS» en su color, sobre su color tenue. */
    fun insignia(t: String, color: Int, tam: Float = 11f) = texto(t, color, tam, Hud.mono()).apply {
        gravity = Gravity.CENTER; maxLines = 1; minWidth = dp(30)
        setPadding(dp(7), dp(3), dp(7), dp(3))
        background = Recorte(Color.argb(0x1F, Color.red(color), Color.green(color), Color.blue(color)), null, 0f, false, false, radio = 10f)
    }

    /** Control segmentado (EXP / ZENY / OBJETO). */
    fun segmentos(opciones: List<String>, elegido: Int, alElegir: (Int) -> Unit) = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        background = Recorte(Color.TRANSPARENT, Hud.LINEA2, 0f, false, false, dpf(1f))
        setPadding(dp(1), dp(1), dp(1), dp(1))
        opciones.forEachIndexed { i, o ->
            val si = i == elegido
            addView(texto(o, if (si) Hud.CIAN_OSCURO else Hud.TINTA, 13.5f, Hud.mono()).apply {
                gravity = Gravity.CENTER; minHeight = dp(44); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                background = Recorte(if (si) Hud.CIAN else Color.TRANSPARENT, null, 0f, false, false, radio = 12f)
                isClickable = true; contentDescription = o
                setOnClickListener { alElegir(i) }
            }, LinearLayout.LayoutParams(0, dp(44), 1f))
        }
    }

    /** Medidor por segmentos: [llenos] de [total], con color por segmento. */
    fun medidor(total: Int, alto: Int = 8, gap: Int = 3, color: (Int) -> Int?, alTocar: ((Int) -> Unit)? = null) = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        for (i in 0 until total) {
            val col = color(i)
            addView(View(c).apply {
                if (col != null) setBackgroundColor(col) else setBackgroundColor(Hud.LINEA)
                alTocar?.let { f -> isClickable = true; setOnClickListener { f(i) } }
            }, LinearLayout.LayoutParams(0, dp(alto), 1f).apply { if (i > 0) leftMargin = dp(gap) })
        }
    }

    /** Barra fina de progreso. */
    fun barra(fraccion: Float, color: Int, alto: Int = 4) = FrameLayout(c).apply {
        background = Recorte(Hud.LINEA, null, 0f, false, false, radio = alto / 2f)
        addView(View(c).apply { background = Recorte(color, null, 0f, false, false, radio = alto / 2f) }, FrameLayout.LayoutParams(0, dp(alto)))
        post {
            val v = getChildAt(0)
            v.layoutParams = FrameLayout.LayoutParams((width * fraccion.coerceIn(0f, 1f)).toInt(), dp(alto))
        }
        minimumHeight = dp(alto)
    }

    /** Recuadro de telemetría: rótulo, número grande y una línea abajo. */
    fun dato(rot: String, valor: String, sub: String? = null, colorValor: Int = Hud.TINTA, colorSub: Int = Hud.TENUE) = columna(2).apply {
        setBackgroundColor(Hud.PANEL); setPadding(dp(12), dp(10), dp(12), dp(10))
        background = Recorte(Hud.PANEL, Hud.LINEA, 0f, false, false, dpf(1f))
        poner(this, rotulo(rot)); poner(this, numero(valor, colorValor, 22f))
        sub?.let { poner(this, rotulo(it, colorSub, 10f)) }
    }

    /** Mini dato centrado para tiras de estadísticas. */
    fun miniDato(rot: String, valor: String, colorValor: Int = Hud.TINTA) = columna(2).apply {
        gravity = Gravity.CENTER_HORIZONTAL; setBackgroundColor(Hud.PANEL); setPadding(0, dp(6), 0, dp(6))
        poner(this, rotulo(rot, Hud.TENUE, 9f).apply { gravity = Gravity.CENTER }, ViewGroup.LayoutParams.WRAP_CONTENT)
        poner(this, texto(valor, colorValor, 13f, Hud.monoNegrita()).apply { gravity = Gravity.CENTER }, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    /** Ficha (chip) que se puede tocar. */
    fun ficha(t: String, borde: Int = Hud.LINEA2, tinta: Int = Hud.TINTA, relleno: Int = Color.TRANSPARENT, discontinua: Boolean = false, alTocar: (() -> Unit)? = null) =
        texto(t, tinta, 13f, Hud.medio()).apply {
            gravity = Gravity.CENTER_VERTICAL; minHeight = dp(40); setPadding(dp(14), 0, dp(14), 0)
            background = Recorte(relleno, if (discontinua) Hud.LINEA else borde, 0f, false, false, dpf(1f), radio = 20f)
            alTocar?.let { f -> isClickable = true; contentDescription = t; setOnClickListener { f() } }
        }

    /** Fila que se reparte en renglones (para fichas). */
    fun envolver(vistas: List<View>, gap: Int = 6): View {
        val col = columna(gap)
        var actual = fila(gap); poner(col, actual)
        var usado = 0
        val ancho = c.resources.displayMetrics.widthPixels - dp(32 + 24)
        vistas.forEach { v ->
            v.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
            val w = v.measuredWidth + dp(gap)
            if (usado > 0 && usado + w > ancho) { actual = fila(gap); poner(col, actual); usado = 0 }
            poner(actual, v, ViewGroup.LayoutParams.WRAP_CONTENT); usado += w
        }
        return col
    }

    fun campo(pista: String, tipo: Int, valor: String) = EditText(c).apply {
        hint = pista; inputType = tipo; setSingleLine(true); setText(valor)
        setTextColor(Hud.TINTA); setHintTextColor(Hud.APAGADO); typeface = Hud.medio(); textSize = 14.5f
        background = Recorte(Hud.PANEL, Hud.LINEA2, 0f, false, false, dpf(1f))
        setPadding(dp(14), 0, dp(14), 0); minHeight = dp(52)
    }

    /** Interruptor (encendido = dorado) que se redibuja solo al tocarlo (no depende de que la pantalla se rearme). */
    fun interruptor(encendido: Boolean, alCambiar: (Boolean) -> Unit) = FrameLayout(c).apply {
        var estado = encendido
        val perilla = View(c)
        fun pintar() {
            background = Recorte(if (estado) Hud.CIAN else Hud.LINEA2, null, 0f, false, false, radio = 14f)
            perilla.background = Recorte(if (estado) Hud.CIAN_OSCURO else Hud.TENUE, null, 0f, false, false, radio = 9f)
            perilla.layoutParams = FrameLayout.LayoutParams(dp(18), dp(18), if (estado) Gravity.END else Gravity.START)
            contentDescription = if (estado) "Encendido" else "Apagado"
        }
        setPadding(dp(3), dp(3), dp(3), dp(3))
        addView(perilla, FrameLayout.LayoutParams(dp(18), dp(18), if (estado) Gravity.END else Gravity.START))
        pintar()
        isClickable = true
        setOnClickListener { estado = !estado; pintar(); alCambiar(estado) }
        minimumWidth = dp(48); minimumHeight = dp(28)
    }

    fun numeroEntrada(valor: Int, alCambiar: (Int) -> Unit) = EditText(c).apply {
        inputType = InputType.TYPE_CLASS_NUMBER; setText(valor.toString()); setTextColor(Hud.TINTA); gravity = Gravity.CENTER
        typeface = Hud.mono(); textSize = 15f
        background = Recorte(Hud.FONDO, Hud.LINEA2, 0f, false, false, dpf(1f), radio = 12f)
        addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, cc: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, cc: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { s.toString().toIntOrNull()?.let(alCambiar) }
        })
    }
}
