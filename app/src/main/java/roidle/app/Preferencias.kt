package roidle.app

import android.content.Context

/** Lo que la app recuerda entre sesiones (no secreto): la build elegida. */
object Preferencias {
    private const val ARCHIVO = "preferencias"

    /** «-» guardado = el jugador eligió no seguir build (no se elige una sola). */
    const val SIN_BUILD = "-"

    /**
     * La build que sigue [personaje] (cada personaje la suya). La elección de versiones viejas (una para
     * toda la app) pasa al primer personaje que entra. Devuelve: id, «-» (eligió ninguna) o null (nada guardado).
     */
    fun buildGuardada(c: Context, personaje: String): String? {
        if (personaje.isBlank()) return null
        val x = c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)
        val clave = "build:" + personaje.trim().lowercase()
        x.getString(clave, null)?.let { return it }
        val vieja = x.getString("build", null) ?: return null
        x.edit().putString(clave, vieja).remove("build").apply()
        return vieja
    }

    /** La build del personaje (null = ninguna o nada guardado). */
    fun build(c: Context, personaje: String): String? = buildGuardada(c, personaje)?.takeIf { it != SIN_BUILD }

    fun guardarBuild(c: Context, personaje: String, id: String?) {
        if (personaje.isBlank()) return
        c.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).edit().putString("build:" + personaje.trim().lowercase(), id ?: SIN_BUILD).apply()
    }

    /**
     * La build para [personaje] al entrar: la guardada; si no hay nada guardado, la de su clase que más se
     * parece a sus atributos (y se guarda, para que siga la misma). Null = no sigue build.
     */
    fun resolverBuild(c: Context, personaje: String, clase: String?, nivel: Int, atr: roidle.nucleo.Atributos?): Pair<roidle.nucleo.Build?, Boolean> {
        val d = Registro.datos
        when (val g = buildGuardada(c, personaje)) {
            SIN_BUILD -> return null to false
            null -> {
                val b = roidle.nucleo.SeguirBuild.mejorPara(d.builds, clase, nivel, atr) ?: return null to false
                guardarBuild(c, personaje, b.id)
                return b to true
            }
            else -> return (d.builds.firstOrNull { it.id == g }) to false
        }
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

    /** Pase de batalla: hacer las misiones de cazar con el grupo. */
    fun paseActivo(c: Context): Boolean = p(c).getBoolean("pase_activo", false)
    fun guardarPaseActivo(c: Context, si: Boolean) { p(c).edit().putBoolean("pase_activo", si).apply() }

    /** Prueba voluntaria de un solo uso; apagada por defecto. */
    fun pruebaCanalPase(c: Context): Boolean = p(c).getBoolean("pase_prueba_canal",false)
    fun guardarPruebaCanalPase(c: Context, si: Boolean) { p(c).edit().putBoolean("pase_prueba_canal",si).apply() }
    fun pruebaManualPase(c: Context): Boolean = p(c).getBoolean("pase_prueba_manual",false)
    fun guardarPruebaManualPase(c: Context, si: Boolean) { p(c).edit().putBoolean("pase_prueba_manual",si).apply() }

    /** Los monstruos que ignorabas antes de que el pase los cambiara (null = no los cambió). */
    fun evitarAntesDelPase(c: Context): List<Int>? = p(c).getString("pase_evitar", null)?.let { t -> t.split(',').mapNotNull { it.trim().toIntOrNull() } }
    fun guardarEvitarAntesDelPase(c: Context, l: List<Int>?) {
        p(c).edit().apply { if (l == null) remove("pase_evitar") else putString("pase_evitar", l.joinToString(",")) }.apply()
    }

    /** Filtro original de cada acompañante; sobrevive a una desconexión. */
    fun evitarAntesDelPase(c: Context, personaje: String): List<Int>? =
        p(c).getString("pase_evitar:" + personaje.lowercase(), null)?.split(',')?.mapNotNull { it.toIntOrNull() }
    fun guardarEvitarAntesDelPase(c: Context, personaje: String, l: List<Int>?) {
        if (personaje.isBlank()) return
        val k = "pase_evitar:" + personaje.lowercase()
        p(c).edit().apply { if (l == null) remove(k) else putString(k,l.joinToString(",")) }.apply()
    }

    /** El botín de cada monstruo según el Codex del servidor (archivo aparte: son unos cientos de KB). */
    private fun archivoCodex(c: Context) = java.io.File(c.filesDir, "codex-botin.json")

    /** Carga el Codex guardado (si no se cargó ya) para que los cálculos lo usen desde el arranque. */
    fun cargarCodex(c: Context) {
        if (roidle.nucleo.DropsDelServidor.cuantos > 0) return
        val t = try { archivoCodex(c).takeIf { it.exists() }?.readText() } catch (e: Exception) { null } ?: return
        val m = roidle.nucleo.DropsDelServidor.desdeTexto(t)
        if (m.isNotEmpty() && roidle.nucleo.DropsDelServidor.cuantos == 0) roidle.nucleo.DropsDelServidor.poner(m, Registro.datos)
    }

    /** Guarda el Codex; devuelve si cambió contra lo guardado. */
    fun guardarCodex(c: Context, texto: String): Boolean = try {
        val f = archivoCodex(c)
        val antes = if (f.exists()) f.readText() else null
        if (antes != texto) { f.writeText(texto); true } else false
    } catch (e: Exception) { true }

    /** Autopiloto: modo, reserva de zeny, tope de horas para que una compra se pague, memoria de mapas y piezas que no se pudo poner. */
    fun cargarAutopiloto(c: Context) {
        val x = p(c)
        // v37: el automático pasa a ser lo normal (también para quien ya tenía «Me pregunta» guardado).
        if (!x.getBoolean("ap_v37", false)) x.edit().putString("ap_modo", Autopiloto.Modo.AUTO.name).putBoolean("ap_v37", true).apply()
        Autopiloto.modo = runCatching { Autopiloto.Modo.valueOf(x.getString("ap_modo", "AUTO")!!) }.getOrDefault(Autopiloto.Modo.AUTO)
        Autopiloto.segundosPorViaje = x.getFloat("ap_viaje", 150f).toDouble()
        Autopiloto.reserva = x.getLong("ap_reserva", 50_000)
        Autopiloto.topeHoras = x.getFloat("ap_tope", 10f).toDouble()
        Autopiloto.progresionEquipo = x.getBoolean("ap_progresion_equipo",true)
        Autopiloto.mejoraEquipoPct = x.getInt("ap_equipo_mejora",5).coerceIn(2,30)
        Autopiloto.memoria = roidle.nucleo.MemoriaDeMapas.leer(x.getString("ap_memoria", null))
        // v75: el zeny cuenta solo lo que se vende y el botín aprendido venía en parte de cazar en grupo: se borra una vez.
        if (!x.getBoolean("ap_botin_v75", false)) {
            Autopiloto.memoria.olvidar(roidle.nucleo.MemoriaDeMapas.Medida.BOTIN)
            x.edit().putString("ap_memoria", Autopiloto.memoria.aTexto()).putBoolean("ap_botin_v75", true).apply()
        }
        // Las fórmulas pasaron a ser las del motor del juego (golpe, velocidad, habilidades): lo aprendido cazando eran
        // correcciones sobre las fórmulas viejas y ya no valen. Se borra una vez y se vuelve a aprender.
        // (La v131 separó mal el ATK del servidor durante unas horas: lo que aprendió con ella tampoco vale; por eso la marca es nueva.)
        if (!x.getBoolean("ap_motor_real3", false)) {
            Autopiloto.memoria = roidle.nucleo.MemoriaDeMapas()
            x.edit().putString("ap_memoria", Autopiloto.memoria.aTexto()).putFloat("calibracion", 1f).putBoolean("ap_motor_real3", true).apply()
        }
        roidle.nucleo.MotorDeCaza.correccion = Autopiloto.memoria
        Autopiloto.descartadas = x.getString("ap_descartadas", "")!!.split(',').mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun guardarAutopiloto(c: Context) {
        p(c).edit().putString("ap_modo", Autopiloto.modo.name).putLong("ap_reserva", Autopiloto.reserva)
            .putBoolean("ap_progresion_equipo",Autopiloto.progresionEquipo).putInt("ap_equipo_mejora",Autopiloto.mejoraEquipoPct)
            .putFloat("ap_tope", Autopiloto.topeHoras.toFloat()).putFloat("ap_viaje", Autopiloto.segundosPorViaje.toFloat()).putString("ap_descartadas", Autopiloto.descartadas.joinToString(",")).apply()
    }

    fun guardarMemoria(c: Context) { p(c).edit().putString("ap_memoria", Autopiloto.memoria.aTexto()).apply() }

    /**
     * Quién se está jugando a mano en el navegador (la app no lo reconecta): el nombre de la principal (vacío = la
     * principal sigue con la app) y las ranuras de los acompañantes. Se guarda por si Android reinicia el servicio.
     */
    data class AMano(val principal: String, val acompanantes: Set<Int>) {
        val nadie: Boolean get() = principal.isBlank() && acompanantes.isEmpty()
    }
    /** Álbum de Cartas: registrar solas las comunes que falten y reclamar los hitos (por omisión, sí). */
    fun albumAutomatico(c: Context): Boolean = p(c).getBoolean("album_automatico", true)
    fun guardarAlbumAutomatico(c: Context, v: Boolean) { p(c).edit().putBoolean("album_automatico", v).apply() }

    fun aMano(c: Context): AMano = p(c).let { x ->
        AMano(x.getString("a_mano_principal", "")!!, x.getString("a_mano_acompanantes", "")!!.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet())
    }
    fun guardarAMano(c: Context, m: AMano) {
        p(c).edit().putString("a_mano_principal", m.principal).putString("a_mano_acompanantes", m.acompanantes.sorted().joinToString(",")).apply()
    }

    /** Grupo entre tus cuentas: activo, líder (vacío = el personaje principal), otros personajes tuyos y reparto de EXP. */
    fun grupo(c: Context): Grupo = p(c).let { x ->
        Grupo(x.getBoolean("g_activo", false), x.getString("g_lider", "")!!, x.getString("g_otros", "")!!, x.getBoolean("g_exp", true), x.getBoolean("g_botin", true), x.getInt("g_diferencia", 0).takeIf { it > 0 }).also { expRepartidaCache = it.expRepartida; botinComunCache = it.botinComun }
    }

    /** Lo último leído de «EXP en partes iguales» (para cálculos fuera de la pantalla). */
    @Volatile var expRepartidaCache = true
    /** Sin bolsa común, el botín lo recoge solo tu principal (los acompañantes no recogen). */
    @Volatile var botinComunCache = true

    fun guardarGrupo(c: Context, g: Grupo) {
        p(c).edit().putBoolean("g_activo", g.activo).putString("g_lider", g.lider).putString("g_otros", g.otros).putBoolean("g_exp", g.expRepartida).putBoolean("g_botin", g.botinComun).putInt("g_diferencia", g.diferenciaEntrada ?: 0).apply()
    }

    data class Grupo(val activo: Boolean, val lider: String, val otros: String, val expRepartida: Boolean, val botinComun: Boolean = true, val diferenciaEntrada: Int? = null) {
        val otrosNombres: Set<String> get() = otros.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }
}
