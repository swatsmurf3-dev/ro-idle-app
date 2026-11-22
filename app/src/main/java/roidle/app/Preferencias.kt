package roidle.app

import android.content.Context

/** Lo que la app recuerda entre sesiones (no secreto): la build elegida. */
object Preferencias {
    private const val ARCHIVO = "preferencias"

    fun build(c: Context): String? = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).getString("build", null)

    fun guardarBuild(c: Context, id: String?) {
        c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).edit().apply { if (id == null) remove("build") else putString("build", id) }.apply()
    }

    fun calibracion(c: Context): Double = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).getFloat("calibracion", 1f).toDouble()

    fun guardarCalibracion(c: Context, v: Double) {
        c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).edit().putFloat("calibracion", v.toFloat()).apply()
    }

    /** Qué no vender en la tienda (claves de [Registro.ReglasDeVenta]); por omisión, todo protegido salvo el equipo sin build. */
    fun reglasDeVenta(c: Context): Registro.ReglasDeVenta {
        val p = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)
        return Registro.ReglasDeVenta(p.getBoolean("nv_cartas", true), p.getBoolean("nv_raros", true), p.getBoolean("nv_refino", true),
            p.getBoolean("nv_misiones", false), p.getBoolean("nv_valiosos", true), p.getBoolean("v_equipo", false))
    }

    fun guardarReglasDeVenta(c: Context, r: Registro.ReglasDeVenta) {
        c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).edit().putBoolean("nv_cartas", r.guardarCartas).putBoolean("nv_raros", r.guardarRaros)
            .putBoolean("nv_refino", r.guardarRefino).putBoolean("nv_misiones", r.guardarParaMisiones).putBoolean("nv_valiosos", r.guardarValiosos).putBoolean("v_equipo", r.venderEquipoSinBuild).apply()
    }

    private fun p(c: Context) = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    /** Autopiloto: modo, reserva de zeny, tope de horas para que una compra se pague, memoria de mapas y piezas que no se pudo poner. */
    fun cargarAutopiloto(c: Context) {
        val x = p(c)
        // v37: el automático pasa a ser lo normal (también para quien ya tenía «Me pregunta» guardado).
        if (!x.getBoolean("ap_v37", false)) x.edit().putString("ap_modo", Autopiloto.Modo.AUTO.name).putBoolean("ap_v37", true).apply()
        Autopiloto.modo = runCatching { Autopiloto.Modo.valueOf(x.getString("ap_modo", "AUTO")!!) }.getOrDefault(Autopiloto.Modo.AUTO)
        Autopiloto.segundosPorViaje = x.getFloat("ap_viaje", 150f).toDouble()
        Autopiloto.reserva = x.getLong("ap_reserva", 50_000)
        Autopiloto.topeHoras = x.getFloat("ap_tope", 10f).toDouble()
        Autopiloto.memoria = roidle.nucleo.MemoriaDeMapas.leer(x.getString("ap_memoria", null))
        roidle.nucleo.MotorDeCaza.correccion = Autopiloto.memoria
        Autopiloto.descartadas = x.getString("ap_descartadas", "")!!.split(',').mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun guardarAutopiloto(c: Context) {
        p(c).edit().putString("ap_modo", Autopiloto.modo.name).putLong("ap_reserva", Autopiloto.reserva)
            .putFloat("ap_tope", Autopiloto.topeHoras.toFloat()).putFloat("ap_viaje", Autopiloto.segundosPorViaje.toFloat()).putString("ap_descartadas", Autopiloto.descartadas.joinToString(",")).apply()
    }

    fun guardarMemoria(c: Context) { p(c).edit().putString("ap_memoria", Autopiloto.memoria.aTexto()).apply() }

    /** Grupo entre tus cuentas: activo, líder (vacío = el personaje principal), otros personajes tuyos y reparto de EXP. */
    fun grupo(c: Context): Grupo = p(c).let { x ->
        Grupo(x.getBoolean("g_activo", false), x.getString("g_lider", "")!!, x.getString("g_otros", "")!!, x.getBoolean("g_exp", true)).also { expRepartidaCache = it.expRepartida }
    }

    /** Lo último leído de «EXP en partes iguales» (para cálculos fuera de la pantalla). */
    @Volatile var expRepartidaCache = true

    fun guardarGrupo(c: Context, g: Grupo) {
        p(c).edit().putBoolean("g_activo", g.activo).putString("g_lider", g.lider).putString("g_otros", g.otros).putBoolean("g_exp", g.expRepartida).apply()
    }

    data class Grupo(val activo: Boolean, val lider: String, val otros: String, val expRepartida: Boolean) {
        val otrosNombres: Set<String> get() = otros.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
}
