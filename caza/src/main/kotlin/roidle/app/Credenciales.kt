package roidle.app

import roidle.caza.Almacenes
import roidle.nucleo.Cuenta

/**
 * Usuario, contraseña y personaje, cifrados en el teléfono. Solo viajan al servidor del juego. También la llave de GitHub para ver las
 * versiones nuevas de la app (v1.204), que solo viaja a api.github.com, y los datos de las cuentas hechas desde la app (v1.259), que
 * solo van a la página de registro del juego.
 */
object Credenciales {
    /**
     * Donde van (v1.308): [Almacenes.secreto]. En el celular son las preferencias cifradas por Android de siempre ([CuentasCifradas]: se
     * abren una vez y, mientras el almacén de llaves del teléfono falla, van sin cifrar); en el servidor, un archivo que solo lee su usuario.
     */
    private fun prefs(almacenes: Almacenes) = almacenes.secreto()

    /**
     * Si las cuentas se guardan cifradas (v1.267). False: el almacén de llaves del teléfono falla y van sin cifrar (Ajustes › Seguridad lo
     * dice). Pasa, por ejemplo, si se copiaron de otro teléfono: la llave no viaja con ellas.
     */
    fun cifradas(almacenes: Almacenes): Boolean = almacenes.cifrado

    fun leer(almacenes: Almacenes): Cuenta {
        val p = prefs(almacenes)
        return Cuenta(
            usuario = p.getString("usuario", "") ?: "",
            contrasena = p.getString("contrasena", "") ?: "",
            personaje = p.getString("personaje", "") ?: "",
        )
    }

    fun guardar(almacenes: Almacenes, cuenta: Cuenta) {
        val p = prefs(almacenes)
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
    fun cuenta(almacenes: Almacenes, lugar: Int): Cuenta = if (lugar == 0) leer(almacenes) else leerAcompanante(almacenes, lugar - 1)

    /** Guarda la cuenta del lugar [lugar] (lo de la cuenta se olvida si cambia la cuenta o el personaje). */
    fun guardarCuenta(almacenes: Almacenes, lugar: Int, cuenta: Cuenta) {
        if (lugar == 0) guardar(almacenes, cuenta) else if (lugar in 1 until roidle.nucleo.TusGrupos.CUENTAS) guardarAcompanante(almacenes, lugar - 1, cuenta)
    }

    /** Lo último de [lugaresGuardados] (descifrar las 6 cuentas cada vez es lento y se pregunta cada segundo); se olvida al guardar. */
    @Volatile private var lugaresLeidos: List<Int>? = null
    /** Cuántas veces cambiaron las cuentas guardadas (v1.336): lo que una pantalla leyó de ellas se vuelve a leer cuando cambia. */
    private val cambios = java.util.concurrent.atomic.AtomicInteger()
    private fun cambiaron() { lugaresLeidos = null; cambios.incrementAndGet() }

    /** [cambios] ahora (cambia con cada cuenta guardada, quitada, cambiada de lugar o cargada de un perfil). */
    fun version(): Int = cambios.get()

    /** Los lugares con usuario y contraseña guardados, en orden. */
    fun lugaresGuardados(almacenes: Almacenes): List<Int> = lugaresLeidos ?: (0 until roidle.nucleo.TusGrupos.CUENTAS).filter { l ->
        cuenta(almacenes, l).let { it.usuario.isNotBlank() && it.contrasena.isNotBlank() }
    }.also { if (almacenes.cifrado) lugaresLeidos = it }

    /**
     * Las cuentas de los lugares [a] y [b] cambian de lugar, con lo de cada una (solo apoyo, por su cuenta, el mapa fijado). Se escribe ya
     * (commit): enseguida se conecta con ellas.
     */
    fun intercambiar(almacenes: Almacenes, a: Int, b: Int) {
        if (a == b || a !in 0 until roidle.nucleo.TusGrupos.CUENTAS || b !in 0 until roidle.nucleo.TusGrupos.CUENTAS) return
        val p = prefs(almacenes); val xa = prefijo(a); val xb = prefijo(b)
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
    fun soloApoyoDelLugar(almacenes: Almacenes, lugar: Int): Boolean =
        lugar in 0 until roidle.nucleo.TusGrupos.CUENTAS && prefs(almacenes).getBoolean(prefijo(lugar) + "soloApoyo", false)

    fun guardarSoloApoyoDelLugar(almacenes: Almacenes, lugar: Int, valor: Boolean) {
        if (lugar in 0 until roidle.nucleo.TusGrupos.CUENTAS) prefs(almacenes).edit().putBoolean(prefijo(lugar) + "soloApoyo", valor).apply()
    }

    /** El mapa fijado guardado en el lugar [lugar] (el del lugar 0 lo usa la app solo al cambiar de lugar las cuentas). */
    fun mapaFijadoDelLugar(almacenes: Almacenes, lugar: Int): String? = prefs(almacenes).getString(prefijo(lugar) + "mapaFijado", null)?.takeIf { it.isNotBlank() }

    fun guardarMapaFijadoDelLugar(almacenes: Almacenes, lugar: Int, mapa: String?) {
        prefs(almacenes).edit().apply { if (mapa == null) remove(prefijo(lugar) + "mapaFijado") else putString(prefijo(lugar) + "mapaFijado", mapa) }.apply()
    }

    /** Borra la cuenta del lugar [lugar] (y lo suyo). */
    fun borrarCuenta(almacenes: Almacenes, lugar: Int) {
        if (lugar !in 0 until roidle.nucleo.TusGrupos.CUENTAS) return
        val x = prefijo(lugar)
        prefs(almacenes).edit().apply { for (k in listOf("usuario", "contrasena", "personaje", "mapaFijado", "soloApoyo", "porSuCuenta")) remove(x + k) }.apply()
        cambiaron()
    }

    /** Una cuenta acompañante del grupo (ranura 0…4), con las mismas reglas que la principal. */
    fun leerAcompanante(almacenes: Almacenes, ranura: Int = 0): Cuenta {
        val p = prefs(almacenes); val x = pre(ranura)
        return Cuenta(p.getString(x + "usuario", "") ?: "", p.getString(x + "contrasena", "") ?: "", p.getString(x + "personaje", "") ?: "")
    }

    fun guardarAcompanante(almacenes: Almacenes, ranura: Int, cuenta: Cuenta) {
        val x = pre(ranura)
        val p = prefs(almacenes)
        val cambio = cuenta.usuario != p.getString(x + "usuario", "") || cuenta.personaje != p.getString(x + "personaje", "")
        p.edit().apply { if (cambio) { remove(x + "soloApoyo"); remove(x + "porSuCuenta"); remove(x + "mapaFijado") } }.putString(x + "usuario", cuenta.usuario).putString(x + "contrasena", cuenta.contrasena).putString(x + "personaje", cuenta.personaje).apply()
        cambiaron()
    }

    fun soloApoyo(almacenes: Almacenes, ranura: Int) = prefs(almacenes).getBoolean(pre(ranura) + "soloApoyo", false)

    fun guardarSoloApoyo(almacenes: Almacenes, ranura: Int, valor: Boolean) {
        prefs(almacenes).edit().putBoolean(pre(ranura) + "soloApoyo", valor).apply()
    }

    /**
     * Con el grupo, este acompañante juega por su cuenta (v1.269): no entra al grupo ni sigue al líder; elige su mapa y hace sus misiones. Como
     * «solo apoyo», se olvida al cambiar la cuenta o el personaje de la ranura.
     */
    fun porSuCuenta(almacenes: Almacenes, ranura: Int) = prefs(almacenes).getBoolean(pre(ranura) + "porSuCuenta", false)

    fun guardarPorSuCuenta(almacenes: Almacenes, ranura: Int, valor: Boolean) {
        prefs(almacenes).edit().putBoolean(pre(ranura) + "porSuCuenta", valor).apply()
    }

    /**
     * El mapa que le fijaste mientras juega por su cuenta (v1.274; null = ninguno): sigue al volver a abrir la app. Como «Por su cuenta», se
     * olvida al cambiar la cuenta o el personaje de la ranura.
     */
    fun mapaFijado(almacenes: Almacenes, ranura: Int): String? = prefs(almacenes).getString(pre(ranura) + "mapaFijado", null)?.takeIf { it.isNotBlank() }

    fun guardarMapaFijado(almacenes: Almacenes, ranura: Int, mapa: String?) {
        prefs(almacenes).edit().apply { if (mapa == null) remove(pre(ranura) + "mapaFijado") else putString(pre(ranura) + "mapaFijado", mapa) }.apply()
    }

    /** Las ranuras con usuario y contraseña guardados. */
    fun acompanantes(almacenes: Almacenes): List<Pair<Int, Cuenta>> =
        (0 until Acompanantes.MAX).map { it to leerAcompanante(almacenes, it) }.filter { it.second.usuario.isNotBlank() && it.second.contrasena.isNotBlank() }

    // ── Las cuentas hechas desde la app (v1.259) ───────────────────────────────────────────────────────

    /** Todas, con sus datos (nombre, teléfono, correo, usuario, contraseña y personaje): las creadas y la que se está armando. */
    fun cuentasNuevas(almacenes: Almacenes): List<roidle.nucleo.CuentaNueva> =
        roidle.nucleo.CuentasNuevas.leer(prefs(almacenes).getString("cuentas_nuevas", null))

    fun guardarCuentasNuevas(almacenes: Almacenes, lista: List<roidle.nucleo.CuentaNueva>) {
        // apply: lo de memoria cambia ya (la página y la app leen las mismas preferencias); el archivo, enseguida.
        prefs(almacenes).edit().putString("cuentas_nuevas", roidle.nucleo.CuentasNuevas.escribir(lista)).apply()
    }

    /** [c] en lugar de la que tiene su mismo «generada» (un borrador nuevo reemplaza al de antes). */
    fun cambiarCuentaNueva(almacenes: Almacenes, c: roidle.nucleo.CuentaNueva) = synchronized(this) {
        guardarCuentasNuevas(almacenes, roidle.nucleo.CuentasNuevas.con(cuentasNuevas(almacenes), c))
    }

    /** La que muestra «Crear cuenta» (su «generada»; 0 = ninguna). */
    fun cuentaNuevaActual(almacenes: Almacenes): Long = prefs(almacenes).getLong("cuenta_nueva_actual", 0L)

    fun guardarCuentaNuevaActual(almacenes: Almacenes, id: Long) {
        prefs(almacenes).edit().putLong("cuenta_nueva_actual", id).apply()
    }

    /** El correo del jugador para las cuentas que crea la app (el juego pide uno de verdad; va el mismo en todas). Vacío: todavía no. */
    fun correoPropio(almacenes: Almacenes): String = prefs(almacenes).getString("correo_propio", null).orEmpty()

    fun guardarCorreoPropio(almacenes: Almacenes, correo: String) {
        prefs(almacenes).edit().putString("correo_propio", correo.trim()).apply()
    }

    // ── La llave de GitHub (v1.204) ─────────────────────────────────────────────────────────────────

    /** De solo lectura, para leer Releases del repositorio privado de la app ([Actualizador]). "" = no hay. */
    fun llaveGitHub(almacenes: Almacenes): String = prefs(almacenes).getString("llave_github", "") ?: ""
    fun guardarLlaveGitHub(almacenes: Almacenes, llave: String) { prefs(almacenes).edit().putString("llave_github", llave.trim()).apply() }

    // ── Perfiles de equipo (v1.186) ─────────────────────────────────────────────────────────────────
    // Las cuentas de un equipo y su grupo, con un nombre, en el mismo archivo cifrado que las cuentas. Se guardan en memoria al leerlos
    // (Ajustes los pide al repintar y abrir el archivo cifrado es lento), solo si se leyeron cifrados, como [lugaresGuardados]. v1.333: con el
    // almacén de llaves fallando un minuto se leía el archivo sin cifrar (sin perfiles) y esa lista vacía quedaba para todo el proceso;
    // «Guardar perfil» la escribía después en el cifrado y se perdían los perfiles guardados.

    @Volatile private var perfilesLeidos: List<roidle.nucleo.Perfiles.Perfil>? = null

    fun perfiles(almacenes: Almacenes): List<roidle.nucleo.Perfiles.Perfil> = perfilesLeidos ?: run {
        val cifrados = almacenes.cifrado
        roidle.nucleo.Perfiles.leer(prefs(almacenes).getString("perfiles", null)).also { if (cifrados) perfilesLeidos = it }
    }

    @Volatile private var activoLeido: String? = null

    /** El nombre del último perfil guardado o cargado ("" si ninguno). */
    fun perfilActivo(almacenes: Almacenes): String = activoLeido ?: run {
        val cifrados = almacenes.cifrado
        (prefs(almacenes).getString("perfil_activo", "") ?: "").also { if (cifrados) activoLeido = it }
    }

    /** Lo de los perfiles en memoria, después de escribirlos: solo si van cifrados; si no, se vuelven a leer. */
    private fun recordarPerfiles(almacenes: Almacenes, lista: List<roidle.nucleo.Perfiles.Perfil>?, activo: String?) {
        if (!almacenes.cifrado) { perfilesLeidos = null; activoLeido = null; return }
        lista?.let { perfilesLeidos = it }
        activo?.let { activoLeido = it }
    }

    /** El equipo de ahora: las 6 cuentas con su «solo apoyo», dónde juega cada una y sus grupos (v1.292), con [nombre]. */
    fun equipoActual(almacenes: Almacenes, nombre: String = ""): roidle.nucleo.Perfiles.Perfil {
        val p = prefs(almacenes)
        fun cuenta(x: String) = Cuenta(p.getString(x + "usuario", "") ?: "", p.getString(x + "contrasena", "") ?: "", p.getString(x + "personaje", "") ?: "")
        val g = Preferencias.grupo(almacenes)
        return roidle.nucleo.Perfiles.Perfil(nombre, cuenta(""), (0 until Acompanantes.MAX).map { cuenta(pre(it)) },
            (0 until Acompanantes.MAX).map { p.getBoolean(pre(it) + "soloApoyo", false) },
            roidle.nucleo.Perfiles.Grupo(g.activo, g.lider, g.otros, g.expRepartida, g.botinComun, g.diferenciaEntrada, g.independientes, g.nombre),
            (0 until Acompanantes.MAX).map { p.getBoolean(pre(it) + "porSuCuenta", false) }, Preferencias.reparto(almacenes))
    }

    /** Guarda el equipo de ahora como [nombre] (reemplaza al del mismo nombre). Null si el nombre está vacío o ya hay demasiados. */
    fun guardarPerfil(almacenes: Almacenes, nombre: String): roidle.nucleo.Perfiles.Perfil? {
        val n = roidle.nucleo.Perfiles.nombreValido(nombre) ?: return null
        val perfil = equipoActual(almacenes, n)
        val lista = roidle.nucleo.Perfiles.conGuardado(perfiles(almacenes), perfil) ?: return null
        prefs(almacenes).edit().putString("perfiles", roidle.nucleo.Perfiles.aTexto(lista)).putString("perfil_activo", n).apply()
        recordarPerfiles(almacenes, lista, n)
        return perfil
    }

    /** Pone las cuentas y los grupos de [perfil] en lugar de los de ahora. */
    fun cargarPerfil(almacenes: Almacenes, perfil: roidle.nucleo.Perfiles.Perfil) {
        val p = prefs(almacenes)
        val e = p.edit()
        // Otra cuenta en el lugar 0: lo de la de antes (su mapa fijado) no pasa a la nueva (v1.292).
        if (perfil.principal.usuario != p.getString("usuario", "") || perfil.principal.personaje != p.getString("personaje", "")) {
            e.remove("soloApoyo").remove("porSuCuenta").remove("mapaFijado")
            Preferencias.olvidarMapaFijadoPrincipal(almacenes)
        }
        e.putString("usuario", perfil.principal.usuario).putString("contrasena", perfil.principal.contrasena).putString("personaje", perfil.principal.personaje)
        for (i in 0 until Acompanantes.MAX) {
            val c = perfil.acompanantes.getOrNull(i) ?: Cuenta("", "", "")
            val x = pre(i)
            // Otra cuenta en la ranura: su mapa fijado no pasa a la nueva, como en el lugar 0 y en [guardarAcompanante] (v1.333: se quedaba).
            if (c.usuario != p.getString(x + "usuario", "") || c.personaje != p.getString(x + "personaje", "")) e.remove(x + "mapaFijado")
            e.putString(x + "usuario", c.usuario).putString(x + "contrasena", c.contrasena).putString(x + "personaje", c.personaje)
                .putBoolean(x + "soloApoyo", c.usuario.isNotBlank() && perfil.soloApoyo.getOrNull(i) == true)
                .putBoolean(x + "porSuCuenta", c.usuario.isNotBlank() && perfil.porSuCuenta.getOrNull(i) == true)
        }
        e.putString("perfil_activo", perfil.nombre).apply()
        cambiaron()
        recordarPerfiles(almacenes, null, perfil.nombre)
        perfil.grupo?.let { g -> Preferencias.guardarGrupo(almacenes, Preferencias.Grupo(g.activo, g.lider, g.otros, g.expRepartida, g.botinComun, g.diferenciaEntrada, g.independientes, g.nombre)) }
        // Dónde juega cada una y los grupos (v1.292; el de un perfil de antes sale de su grupo).
        Preferencias.guardarReparto(almacenes, perfil.repartoOAntes())
    }

    /** Borra el perfil [nombre]. */
    fun borrarPerfil(almacenes: Almacenes, nombre: String) {
        val lista = roidle.nucleo.Perfiles.sin(perfiles(almacenes), nombre)
        val p = prefs(almacenes)
        val eraActivo = roidle.nucleo.Perfiles.mismo(p.getString("perfil_activo", "") ?: "", nombre)
        p.edit().putString("perfiles", roidle.nucleo.Perfiles.aTexto(lista)).apply { if (eraActivo) remove("perfil_activo") }.apply()
        recordarPerfiles(almacenes, lista, if (eraActivo) "" else null)
    }
}
