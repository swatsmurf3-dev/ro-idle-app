package roidle.app

import android.content.Context
import roidle.nucleo.Cuenta
import roidle.nucleo.TusGrupos

/**
 * Agregar, cambiar y quitar cuentas (v1.292), igual para todas: desde la pantalla de inicio, desde Ajustes › Cuentas y grupos y con «Crear
 * cuenta». Antes la primera cuenta era «la principal» (la de la pantalla de inicio) y las demás, «acompañantes» en las ranuras de abajo; ahora
 * cada una va al primer lugar libre y juega donde la pongas ([TusGrupos]).
 */
object TusCuentas {
    /** El primer lugar libre (sin usuario), del 0 al 5; null si están los 6. */
    fun lugarLibre(c: Context): Int? = (0 until TusGrupos.CUENTAS).firstOrNull { Credenciales.cuenta(c, it).usuario.isBlank() }

    /** El lugar de la cuenta [usuario] (una cuenta del juego se conecta en un solo lugar a la vez); null si no está guardada. */
    fun lugarDe(c: Context, usuario: String): Int? {
        val u = usuario.trim()
        if (u.isEmpty()) return null
        return (0 until TusGrupos.CUENTAS).firstOrNull { Credenciales.cuenta(c, it).usuario.trim().equals(u, ignoreCase = true) }
    }

    /**
     * El grupo para una cuenta nueva: el primero que ya tiene cuentas (así juega con las tuyas); si no, el primero que creaste (v1.301: puede
     * estar vacío, con su nombre); sin grupos, el 1.
     */
    fun grupoParaNueva(r: TusGrupos.Reparto, cuentas: Collection<Int>): Int =
        (1..TusGrupos.GRUPOS).firstOrNull { r.miembros(it, cuentas).isNotEmpty() } ?: r.existentes(cuentas).firstOrNull() ?: 1

    /**
     * Guarda [cuenta]: si ya está guardada, en su lugar (con la contraseña y el personaje nuevos); si no, en el primer lugar libre y en tu primer
     * grupo ([grupoParaNueva]). Devuelve su lugar y si es nueva; null si ya hay 6 y es otra.
     */
    fun guardarOAgregar(c: Context, cuenta: Cuenta): Pair<Int, Boolean>? {
        lugarDe(c, cuenta.usuario)?.let { l -> cambiarDatos(c, l, cuenta); return l to false }
        val l = lugarLibre(c) ?: return null
        // El lugar libre, sin lo de la cuenta que estuvo ahí (v1.311): si no, la nueva quedaba de líder elegido de su grupo.
        val r = Preferencias.reparto(c).sinCuenta(l)
        val antes = Credenciales.lugaresGuardados(c)
        val guardada = Credenciales.guardadas(c).firstOrNull { it.cuenta.usuario.equals(cuenta.usuario.trim(), ignoreCase = true) }
        Credenciales.guardarCuenta(c, l, cuenta)
        Caza.olvidarLoDelLugar(c.almacenes, l)
        Preferencias.guardarReparto(c, r.conLugar(l, grupoParaNueva(r, antes)))
        // Vuelve de las guardadas (v1.393): con su «Solo apoyo», y deja de estar entre las que no usas.
        if (guardada != null) {
            if (guardada.soloApoyo) Credenciales.guardarSoloApoyoDelLugar(c, l, true)
            Credenciales.quitarDeGuardadas(c, cuenta.usuario)
        }
        return l to true
    }

    /**
     * Los datos nuevos de la cuenta del lugar [lugar] («Editar datos», o «Entrar con» otro personaje suyo). Si el usuario es otro, es otra cuenta: la de
     * antes, si ya entró alguna vez, queda guardada sin usar (v1.393; antes se perdía).
     */
    fun cambiarDatos(c: Context, lugar: Int, cuenta: Cuenta) {
        val antes = Credenciales.cuenta(c, lugar)
        val otra = !antes.usuario.trim().equals(cuenta.usuario.trim(), ignoreCase = true)
        if (otra && antes.usuario.isNotBlank() && !Credenciales.quienEs(c, antes).porUsuario) Credenciales.apartar(c, antes, Credenciales.soloApoyoDelLugar(c, lugar))
        Credenciales.guardarCuenta(c, lugar, cuenta)
        if (otra || !antes.personaje.trim().equals(cuenta.personaje.trim(), ignoreCase = true)) Caza.olvidarLoDelLugar(c.almacenes, lugar)
        if (otra) Credenciales.quitarDeGuardadas(c, cuenta.usuario)
    }

    /**
     * Cambia la cuenta del lugar [lugar] por [cuenta] (v1.393; Angel: «si son varias cuentas […] es muy revuelto quitar una y luego otra a veces se
     * confunde»): la nueva entra en su mismo lugar, con lo que hacía la otra en tus grupos (también llevar el suyo), y la que sale queda guardada sin
     * usar. Lo de la que sale (el mapa fijado, a mano) no pasa a la nueva; [soloApoyo], el de la nueva.
     */
    fun cambiarPorOtra(c: Context, lugar: Int, cuenta: Cuenta, soloApoyo: Boolean = false) {
        val antes = Credenciales.cuenta(c, lugar)
        Credenciales.apartar(c, antes, Credenciales.soloApoyoDelLugar(c, lugar))
        Credenciales.guardarCuenta(c, lugar, cuenta)
        if (soloApoyo) Credenciales.guardarSoloApoyoDelLugar(c, lugar, true)
        Caza.olvidarLoDelLugar(c.almacenes, lugar)
        Credenciales.quitarDeGuardadas(c, cuenta.usuario)
    }

    /**
     * Quita la cuenta del lugar [lugar] (sus datos y lo suyo); su lugar queda libre para otra, fuera de los grupos y sin ser el líder elegido de
     * ninguno (v1.311, [TusGrupos.Reparto.sinCuenta]). Con [guardarla] (v1.393), queda guardada sin usar.
     */
    fun quitar(c: Context, lugar: Int, guardarla: Boolean = false) {
        if (lugar !in 0 until TusGrupos.CUENTAS) return
        val r = Preferencias.reparto(c)
        val antes = Credenciales.cuenta(c, lugar)
        if (guardarla) Credenciales.apartar(c, antes, Credenciales.soloApoyoDelLugar(c, lugar))
        Credenciales.borrarCuenta(c, lugar)
        // «Borrarla del teléfono»: tampoco queda entre las guardadas.
        if (!guardarla) Credenciales.quitarDeGuardadas(c, antes.usuario)
        Preferencias.guardarReparto(c, r.sinCuenta(lugar))
        Caza.olvidarLoDelLugar(c.almacenes, lugar)
    }

    /** Una cuenta que la app conoce y no usa: de dónde sale ([origen]) y si se puede borrar desde ahí ([borrable]: las que guardaste al sacarlas). */
    data class SinUsar(val cuenta: Cuenta, val origen: String, val soloApoyo: Boolean = false, val borrable: Boolean = false)

    /**
     * Las cuentas que no están en la app y se pueden poner con un toque (v1.393), una por usuario: las que guardaste al sacarlas, las [creadas] con la
     * app que ya tienen personaje y las de los perfiles.
     */
    fun sinUsar(c: Context, creadas: List<Cuenta>): List<SinUsar> {
        val todas = Credenciales.guardadas(c).map { SinUsar(it.cuenta, "", it.soloApoyo, borrable = true) } + creadas.map { SinUsar(it, "creada con la app") } +
            Credenciales.perfiles(c).flatMap { pf -> pf.cuentas.filter { it.usuario.isNotBlank() && it.contrasena.isNotBlank() }.map { SinUsar(it, "del perfil «${pf.nombre}»") } }
        if (todas.isEmpty()) return emptyList()
        val enLaApp = Credenciales.usuariosEnLaApp(c).map { it.lowercase() }.toSet()
        return todas.filter { it.cuenta.usuario.trim().lowercase() !in enLaApp }.distinctBy { it.cuenta.usuario.trim().lowercase() }
    }

    /** Dónde más está guardada la cuenta [usuario], para decirlo al borrarla («en el perfil «Noche»», «entre las creadas con la app»); null si en ningún lado. */
    fun tambienEn(c: Context, usuario: String): String? {
        val es = { u: String -> u.trim().equals(usuario.trim(), ignoreCase = true) }
        return listOfNotNull(Credenciales.perfiles(c).filter { pf -> pf.cuentas.any { es(it.usuario) } }.map { "«${it.nombre}»" }
                .ifEmpty { null }?.let { (if (it.size == 1) "en el perfil " else "en los perfiles ") + ControladorUi.unir(it) },
            "entre las creadas con la app".takeIf { Credenciales.cuentasNuevas(c).any { it.creada > 0L && es(it.usuario) } })
            .ifEmpty { null }?.joinToString(" y ")
    }

    /** Dónde juega la cuenta [usuario] en palabras («Grupo 1», «Los de Payon», «Sola», «Apagada»); null si no está guardada. */
    fun dondeJuega(c: Context, usuario: String): String? {
        val l = lugarDe(c, usuario) ?: return null
        val r = Preferencias.reparto(c)
        return TusGrupos.textoDeLugar(r, r.lugar(l))
    }

    /** Con quiénes juega la cuenta nueva del lugar [lugar], para el aviso: «en Grupo 1 con Arkan y Bruma», «sola». */
    fun conQuienes(c: Context, lugar: Int, nombre: (Int) -> String): String {
        val r = Preferencias.reparto(c)
        val cuentas = Credenciales.lugaresGuardados(c)
        val n = r.lugar(lugar)
        if (n !in 1..TusGrupos.GRUPOS) return if (n == TusGrupos.APAGADA) "apagada" else "sola"
        val otras = r.miembros(n, cuentas).filter { it != lugar }.map(nombre)
        return "en ${TusGrupos.nombre(r, n)}" + if (otras.isEmpty()) " (sola por ahora: con una sola cuenta no se arma)" else " con " + ControladorUi.unir(otras)
    }
}
