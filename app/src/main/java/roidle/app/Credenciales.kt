package roidle.app

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import roidle.nucleo.Cuenta

/**
 * Usuario, contraseña y personaje, cifrados en el teléfono. Solo viajan al servidor del juego. También la llave de GitHub para ver las
 * versiones nuevas de la app (v1.204), que solo viaja a api.github.com, y los datos de las cuentas hechas desde la app (v1.259), que
 * solo van a la página de registro del juego.
 */
object Credenciales {
    private const val ARCHIVO = "cuenta"

    /**
     * Las preferencias cifradas, abiertas una sola vez por proceso (v1.200). Abrirlas pasa por el almacén de llaves del teléfono y el
     * grupo las abría varias veces seguidas (una por acompañante); además, si el almacén fallaba una vez y la siguiente no, se leía y
     * escribía en archivos distintos.
     */
    @Volatile private var abiertas: SharedPreferences? = null
    /**
     * Las sin cifrar, mientras el almacén de llaves falla, y cuándo falló. v1.211: antes un fallo pasajero quedaba para todo el proceso
     * (días, con el servicio andando): se leían las sin cifrar, vacías, y la app decía que faltaba la cuenta. Ahora se vuelve a probar al
     * minuto.
     */
    @Volatile private var simples: SharedPreferences? = null
    @Volatile private var fallaEn = 0L

    private fun prefs(contexto: Context): SharedPreferences = abiertas ?: synchronized(this) {
        abiertas ?: run {
            val ctx = contexto.applicationContext ?: contexto
            simples?.takeIf { System.currentTimeMillis() - fallaEn < 60_000L }
                ?: abrir(ctx)?.also { abiertas = it; simples = null; lugaresLeidos = null }
                ?: ctx.getSharedPreferences(ARCHIVO + "_simple", Context.MODE_PRIVATE).also { simples = it; fallaEn = System.currentTimeMillis() }
        }
    }

    private fun abrir(contexto: Context): SharedPreferences? = try {
        val llave = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
        EncryptedSharedPreferences.create(
            ARCHIVO,
            llave,
            contexto,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        ).also { pasarLoSinCifrar(contexto, it) }
    } catch (e: Exception) {
        // Algunos equipos tienen el almacén de llaves roto. Mejor guardarla sin cifrar que no poder entrar.
        if (simples == null) Registro.anotar("No se pudo cifrar la cuenta en este teléfono (${e.javaClass.simpleName}); se guarda sin cifrar.")
        null
    }

    /**
     * Lo que se guardó sin cifrar mientras el almacén de llaves fallaba pasa a lo cifrado, si allí no hay cuenta (v1.211: si no, al volver a
     * andar el almacén la cuenta guardada «desaparecía»).
     */
    private fun pasarLoSinCifrar(contexto: Context, cifradas: SharedPreferences) {
        val simple = contexto.getSharedPreferences(ARCHIVO + "_simple", Context.MODE_PRIVATE)
        val todo = simple.all
        if (todo.isEmpty() || !cifradas.getString("usuario", "").isNullOrBlank()) return
        val e = cifradas.edit()
        for ((k, v) in todo) when (v) {
            is String -> e.putString(k, v)
            is Boolean -> e.putBoolean(k, v)
            is Int -> e.putInt(k, v)
            is Long -> e.putLong(k, v)
            is Float -> e.putFloat(k, v)
            is Set<*> -> e.putStringSet(k, v.filterIsInstance<String>().toSet())
        }
        if (e.commit()) simple.edit().clear().apply()
    }

    /**
     * Si las cuentas se guardan cifradas (v1.267). False: el almacén de llaves del teléfono falla y van sin cifrar (Ajustes › Seguridad lo
     * dice). Pasa, por ejemplo, si se copiaron de otro teléfono: la llave no viaja con ellas.
     */
    fun cifradas(contexto: Context): Boolean { prefs(contexto); return abiertas != null }

    fun leer(contexto: Context): Cuenta {
        val p = prefs(contexto)
        return Cuenta(
            usuario = p.getString("usuario", "") ?: "",
            contrasena = p.getString("contrasena", "") ?: "",
            personaje = p.getString("personaje", "") ?: "",
        )
    }

    fun guardar(contexto: Context, cuenta: Cuenta) {
        val p = prefs(contexto)
        // Como en los demás lugares (v1.292): lo de la cuenta (solo apoyo, su mapa fijado) se olvida al cambiar la cuenta o el personaje.
        val cambio = cuenta.usuario != p.getString("usuario", "") || cuenta.personaje != p.getString("personaje", "")
        p.edit()
            .apply { if (cambio) { remove("soloApoyo"); remove("porSuCuenta"); remove("mapaFijado") } }
            .putString("usuario", cuenta.usuario)
            .putString("contrasena", cuenta.contrasena)
            .putString("personaje", cuenta.personaje)
            .apply()
        cambiaron()
    }

    /** Prefijo de cada cuenta acompañante: la primera conserva el de antes («a_»). */
    private fun pre(ranura: Int) = if (ranura == 0) "a_" else "a${ranura}_"

    // ── Las cuentas, todas iguales (v1.292) ──────────────────────────────────────────────────────────
    // Seis lugares (del 0 al 5): el 0 con las claves de siempre (sin prefijo) y del 1 al 5 los de las acompañantes de antes (la ranura es el
    // lugar menos uno). Por dentro, la cuenta que lleva el autopiloto va en el lugar 0 ([roidle.nucleo.TusGrupos.conductora]); cuál es lo
    // decides tú con los grupos, y la app la pone ahí al conectar ([intercambiar]).

    /** El prefijo de las claves del lugar [lugar]. */
    private fun prefijo(lugar: Int) = if (lugar == 0) "" else pre(lugar - 1)

    /** La cuenta del lugar [lugar] (0 a 5). */
    fun cuenta(contexto: Context, lugar: Int): Cuenta = if (lugar == 0) leer(contexto) else leerAcompanante(contexto, lugar - 1)

    /** Guarda la cuenta del lugar [lugar] (lo de la cuenta se olvida si cambia la cuenta o el personaje). */
    fun guardarCuenta(contexto: Context, lugar: Int, cuenta: Cuenta) {
        if (lugar == 0) guardar(contexto, cuenta) else if (lugar in 1 until roidle.nucleo.TusGrupos.CUENTAS) guardarAcompanante(contexto, lugar - 1, cuenta)
    }

    /** Lo último de [lugaresGuardados] (descifrar las 6 cuentas cada vez es lento y se pregunta cada segundo); se olvida al guardar. */
    @Volatile private var lugaresLeidos: List<Int>? = null
    private fun cambiaron() { lugaresLeidos = null }

    /** Los lugares con usuario y contraseña guardados, en orden. */
    fun lugaresGuardados(contexto: Context): List<Int> = lugaresLeidos ?: (0 until roidle.nucleo.TusGrupos.CUENTAS).filter { l ->
        cuenta(contexto, l).let { it.usuario.isNotBlank() && it.contrasena.isNotBlank() }
    }.also { if (abiertas != null) lugaresLeidos = it }

    /**
     * Las cuentas de los lugares [a] y [b] cambian de lugar, con lo de cada una (solo apoyo, por su cuenta, el mapa fijado). Se escribe ya
     * (commit): enseguida se conecta con ellas.
     */
    fun intercambiar(contexto: Context, a: Int, b: Int) {
        if (a == b || a !in 0 until roidle.nucleo.TusGrupos.CUENTAS || b !in 0 until roidle.nucleo.TusGrupos.CUENTAS) return
        val p = prefs(contexto); val xa = prefijo(a); val xb = prefijo(b)
        val e = p.edit()
        for (k in listOf("usuario", "contrasena", "personaje", "mapaFijado")) {
            val va = p.getString(xa + k, null); val vb = p.getString(xb + k, null)
            if (vb == null) e.remove(xa + k) else e.putString(xa + k, vb)
            if (va == null) e.remove(xb + k) else e.putString(xb + k, va)
        }
        for (k in listOf("soloApoyo", "porSuCuenta")) {
            val va = p.getBoolean(xa + k, false); val vb = p.getBoolean(xb + k, false)
            e.putBoolean(xa + k, vb).putBoolean(xb + k, va)
        }
        e.commit()
        cambiaron()
    }

    /** «Solo apoyo» de la cuenta del lugar [lugar] (el del lugar 0 viaja con su cuenta al cambiar de lugar: [intercambiar]). */
    fun soloApoyoDelLugar(contexto: Context, lugar: Int): Boolean =
        lugar in 0 until roidle.nucleo.TusGrupos.CUENTAS && prefs(contexto).getBoolean(prefijo(lugar) + "soloApoyo", false)

    fun guardarSoloApoyoDelLugar(contexto: Context, lugar: Int, valor: Boolean) {
        if (lugar in 0 until roidle.nucleo.TusGrupos.CUENTAS) prefs(contexto).edit().putBoolean(prefijo(lugar) + "soloApoyo", valor).apply()
    }

    /** El mapa fijado guardado en el lugar [lugar] (el del lugar 0 lo usa la app solo al cambiar de lugar las cuentas). */
    fun mapaFijadoDelLugar(contexto: Context, lugar: Int): String? = prefs(contexto).getString(prefijo(lugar) + "mapaFijado", null)?.takeIf { it.isNotBlank() }

    fun guardarMapaFijadoDelLugar(contexto: Context, lugar: Int, mapa: String?) {
        prefs(contexto).edit().apply { if (mapa == null) remove(prefijo(lugar) + "mapaFijado") else putString(prefijo(lugar) + "mapaFijado", mapa) }.apply()
    }

    /** Borra la cuenta del lugar [lugar] (y lo suyo). */
    fun borrarCuenta(contexto: Context, lugar: Int) {
        if (lugar !in 0 until roidle.nucleo.TusGrupos.CUENTAS) return
        val x = prefijo(lugar)
        prefs(contexto).edit().apply { for (k in listOf("usuario", "contrasena", "personaje", "mapaFijado", "soloApoyo", "porSuCuenta")) remove(x + k) }.apply()
        cambiaron()
    }

    /** Una cuenta acompañante del grupo (ranura 0…4), con las mismas reglas que la principal. */
    fun leerAcompanante(contexto: Context, ranura: Int = 0): Cuenta {
        val p = prefs(contexto); val x = pre(ranura)
        return Cuenta(p.getString(x + "usuario", "") ?: "", p.getString(x + "contrasena", "") ?: "", p.getString(x + "personaje", "") ?: "")
    }

    fun guardarAcompanante(contexto: Context, ranura: Int, cuenta: Cuenta) {
        val x = pre(ranura)
        val p = prefs(contexto)
        val cambio = cuenta.usuario != p.getString(x + "usuario", "") || cuenta.personaje != p.getString(x + "personaje", "")
        p.edit().apply { if (cambio) { remove(x + "soloApoyo"); remove(x + "porSuCuenta"); remove(x + "mapaFijado") } }.putString(x + "usuario", cuenta.usuario).putString(x + "contrasena", cuenta.contrasena).putString(x + "personaje", cuenta.personaje).apply()
        cambiaron()
    }

    fun soloApoyo(contexto: Context, ranura: Int) = prefs(contexto).getBoolean(pre(ranura) + "soloApoyo", false)

    fun guardarSoloApoyo(contexto: Context, ranura: Int, valor: Boolean) {
        prefs(contexto).edit().putBoolean(pre(ranura) + "soloApoyo", valor).apply()
    }

    /**
     * Con el grupo, este acompañante juega por su cuenta (v1.269): no entra al grupo ni sigue al líder; elige su mapa y hace sus misiones. Como
     * «solo apoyo», se olvida al cambiar la cuenta o el personaje de la ranura.
     */
    fun porSuCuenta(contexto: Context, ranura: Int) = prefs(contexto).getBoolean(pre(ranura) + "porSuCuenta", false)

    fun guardarPorSuCuenta(contexto: Context, ranura: Int, valor: Boolean) {
        prefs(contexto).edit().putBoolean(pre(ranura) + "porSuCuenta", valor).apply()
    }

    /**
     * El mapa que le fijaste mientras juega por su cuenta (v1.274; null = ninguno): sigue al volver a abrir la app. Como «Por su cuenta», se
     * olvida al cambiar la cuenta o el personaje de la ranura.
     */
    fun mapaFijado(contexto: Context, ranura: Int): String? = prefs(contexto).getString(pre(ranura) + "mapaFijado", null)?.takeIf { it.isNotBlank() }

    fun guardarMapaFijado(contexto: Context, ranura: Int, mapa: String?) {
        prefs(contexto).edit().apply { if (mapa == null) remove(pre(ranura) + "mapaFijado") else putString(pre(ranura) + "mapaFijado", mapa) }.apply()
    }

    /** Las ranuras con usuario y contraseña guardados. */
    fun acompanantes(contexto: Context): List<Pair<Int, Cuenta>> =
        (0 until Acompanantes.MAX).map { it to leerAcompanante(contexto, it) }.filter { it.second.usuario.isNotBlank() && it.second.contrasena.isNotBlank() }

    // ── Las cuentas hechas desde la app (v1.259) ───────────────────────────────────────────────────────

    /** Todas, con sus datos (nombre, teléfono, correo, usuario, contraseña y personaje): las creadas y la que se está armando. */
    fun cuentasNuevas(contexto: Context): List<roidle.nucleo.CuentaNueva> =
        roidle.nucleo.CuentasNuevas.leer(prefs(contexto).getString("cuentas_nuevas", null))

    fun guardarCuentasNuevas(contexto: Context, lista: List<roidle.nucleo.CuentaNueva>) {
        // apply: lo de memoria cambia ya (la página y la app leen las mismas preferencias); el archivo, enseguida.
        prefs(contexto).edit().putString("cuentas_nuevas", roidle.nucleo.CuentasNuevas.escribir(lista)).apply()
    }

    /** [c] en lugar de la que tiene su mismo «generada» (un borrador nuevo reemplaza al de antes). */
    fun cambiarCuentaNueva(contexto: Context, c: roidle.nucleo.CuentaNueva) = synchronized(this) {
        guardarCuentasNuevas(contexto, roidle.nucleo.CuentasNuevas.con(cuentasNuevas(contexto), c))
    }

    /** La que muestra «Crear cuenta» (su «generada»; 0 = ninguna). */
    fun cuentaNuevaActual(contexto: Context): Long = prefs(contexto).getLong("cuenta_nueva_actual", 0L)

    fun guardarCuentaNuevaActual(contexto: Context, id: Long) {
        prefs(contexto).edit().putLong("cuenta_nueva_actual", id).apply()
    }

    /** El correo del jugador para las cuentas que crea la app (el juego pide uno de verdad; va el mismo en todas). Vacío: todavía no. */
    fun correoPropio(contexto: Context): String = prefs(contexto).getString("correo_propio", null).orEmpty()

    fun guardarCorreoPropio(contexto: Context, correo: String) {
        prefs(contexto).edit().putString("correo_propio", correo.trim()).apply()
    }

    // ── La llave de GitHub (v1.204) ─────────────────────────────────────────────────────────────────

    /** De solo lectura, para leer Releases del repositorio privado de la app ([Actualizador]). "" = no hay. */
    fun llaveGitHub(contexto: Context): String = prefs(contexto).getString("llave_github", "") ?: ""
    fun guardarLlaveGitHub(contexto: Context, llave: String) { prefs(contexto).edit().putString("llave_github", llave.trim()).apply() }

    // ── Perfiles de equipo (v1.186) ─────────────────────────────────────────────────────────────────
    // Las cuentas de un equipo y su grupo, con un nombre, en el mismo archivo cifrado que las cuentas. Se guardan en memoria al leerlos
    // (Ajustes los pide al repintar y abrir el archivo cifrado es lento).

    @Volatile private var perfilesLeidos: List<roidle.nucleo.Perfiles.Perfil>? = null

    fun perfiles(contexto: Context): List<roidle.nucleo.Perfiles.Perfil> =
        perfilesLeidos ?: roidle.nucleo.Perfiles.leer(prefs(contexto).getString("perfiles", null)).also { perfilesLeidos = it }

    @Volatile private var activoLeido: String? = null

    /** El nombre del último perfil guardado o cargado ("" si ninguno). */
    fun perfilActivo(contexto: Context): String = activoLeido ?: (prefs(contexto).getString("perfil_activo", "") ?: "").also { activoLeido = it }

    /** El equipo de ahora: las 6 cuentas con su «solo apoyo», dónde juega cada una y sus grupos (v1.292), con [nombre]. */
    fun equipoActual(contexto: Context, nombre: String = ""): roidle.nucleo.Perfiles.Perfil {
        val p = prefs(contexto)
        fun cuenta(x: String) = Cuenta(p.getString(x + "usuario", "") ?: "", p.getString(x + "contrasena", "") ?: "", p.getString(x + "personaje", "") ?: "")
        val g = Preferencias.grupo(contexto)
        return roidle.nucleo.Perfiles.Perfil(nombre, cuenta(""), (0 until Acompanantes.MAX).map { cuenta(pre(it)) },
            (0 until Acompanantes.MAX).map { p.getBoolean(pre(it) + "soloApoyo", false) },
            roidle.nucleo.Perfiles.Grupo(g.activo, g.lider, g.otros, g.expRepartida, g.botinComun, g.diferenciaEntrada, g.independientes, g.nombre),
            (0 until Acompanantes.MAX).map { p.getBoolean(pre(it) + "porSuCuenta", false) }, Preferencias.reparto(contexto))
    }

    /** Guarda el equipo de ahora como [nombre] (reemplaza al del mismo nombre). Null si el nombre está vacío o ya hay demasiados. */
    fun guardarPerfil(contexto: Context, nombre: String): roidle.nucleo.Perfiles.Perfil? {
        val n = roidle.nucleo.Perfiles.nombreValido(nombre) ?: return null
        val perfil = equipoActual(contexto, n)
        val lista = roidle.nucleo.Perfiles.conGuardado(perfiles(contexto), perfil) ?: return null
        prefs(contexto).edit().putString("perfiles", roidle.nucleo.Perfiles.aTexto(lista)).putString("perfil_activo", n).apply()
        perfilesLeidos = lista; activoLeido = n
        return perfil
    }

    /** Pone las cuentas y los grupos de [perfil] en lugar de los de ahora. */
    fun cargarPerfil(contexto: Context, perfil: roidle.nucleo.Perfiles.Perfil) {
        val p = prefs(contexto)
        val e = p.edit()
        // Otra cuenta en el lugar 0: lo de la de antes (su mapa fijado) no pasa a la nueva (v1.292).
        if (perfil.principal.usuario != p.getString("usuario", "") || perfil.principal.personaje != p.getString("personaje", "")) {
            e.remove("soloApoyo").remove("porSuCuenta").remove("mapaFijado")
            Preferencias.olvidarMapaFijadoPrincipal(contexto)
        }
        e.putString("usuario", perfil.principal.usuario).putString("contrasena", perfil.principal.contrasena).putString("personaje", perfil.principal.personaje)
        for (i in 0 until Acompanantes.MAX) {
            val c = perfil.acompanantes.getOrNull(i) ?: Cuenta("", "", "")
            val x = pre(i)
            e.putString(x + "usuario", c.usuario).putString(x + "contrasena", c.contrasena).putString(x + "personaje", c.personaje)
                .putBoolean(x + "soloApoyo", c.usuario.isNotBlank() && perfil.soloApoyo.getOrNull(i) == true)
                .putBoolean(x + "porSuCuenta", c.usuario.isNotBlank() && perfil.porSuCuenta.getOrNull(i) == true)
        }
        e.putString("perfil_activo", perfil.nombre).apply()
        cambiaron()
        activoLeido = perfil.nombre
        perfil.grupo?.let { g -> Preferencias.guardarGrupo(contexto, Preferencias.Grupo(g.activo, g.lider, g.otros, g.expRepartida, g.botinComun, g.diferenciaEntrada, g.independientes, g.nombre)) }
        // Dónde juega cada una y los grupos (v1.292; el de un perfil de antes sale de su grupo).
        Preferencias.guardarReparto(contexto, perfil.repartoOAntes())
    }

    /** Borra el perfil [nombre]. */
    fun borrarPerfil(contexto: Context, nombre: String) {
        val lista = roidle.nucleo.Perfiles.sin(perfiles(contexto), nombre)
        val p = prefs(contexto)
        val eraActivo = roidle.nucleo.Perfiles.mismo(p.getString("perfil_activo", "") ?: "", nombre)
        p.edit().putString("perfiles", roidle.nucleo.Perfiles.aTexto(lista)).apply { if (eraActivo) remove("perfil_activo") }.apply()
        perfilesLeidos = lista
        if (eraActivo) activoLeido = ""
    }
}
