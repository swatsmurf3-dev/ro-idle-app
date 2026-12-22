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
        lugarDe(c, cuenta.usuario)?.let { l -> Credenciales.guardarCuenta(c, l, cuenta); return l to false }
        val l = lugarLibre(c) ?: return null
        // El lugar libre, sin lo de la cuenta que estuvo ahí (v1.311): si no, la nueva quedaba de líder elegido de su grupo.
        val r = Preferencias.reparto(c).sinCuenta(l)
        // Ni a mano (v1.324): si quitaste una que jugabas a mano, la nueva en su lugar no se conectaba.
        Preferencias.olvidarAManoDelLugar(c, l)
        val antes = Credenciales.lugaresGuardados(c)
        Credenciales.guardarCuenta(c, l, cuenta)
        Preferencias.guardarReparto(c, r.conLugar(l, grupoParaNueva(r, antes)))
        return l to true
    }

    /**
     * Quita la cuenta del lugar [lugar] (sus datos y lo suyo); su lugar queda libre para otra, fuera de los grupos y sin ser el líder elegido de
     * ninguno (v1.311, [TusGrupos.Reparto.sinCuenta]) ni a mano (v1.324).
     */
    fun quitar(c: Context, lugar: Int) {
        if (lugar !in 0 until TusGrupos.CUENTAS) return
        val r = Preferencias.reparto(c)
        Credenciales.borrarCuenta(c, lugar)
        Preferencias.guardarReparto(c, r.sinCuenta(lugar))
        Preferencias.olvidarAManoDelLugar(c, lugar)
        if (lugar == 0) Preferencias.olvidarMapaFijadoPrincipal(c)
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
