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
}
