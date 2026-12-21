package roidle.servidor

import roidle.app.Credenciales
import roidle.app.Preferencias
import roidle.caza.Almacenes
import roidle.nucleo.Cuenta
import roidle.nucleo.ListaDeCuentas
import roidle.nucleo.Tapar
import roidle.nucleo.TusGrupos

/**
 * Tus cuentas en el servidor (v1.311; decisión 18 del plan, la primera manera). Llegan a mano: en el celular, Ajustes › «Guardar tus
 * cuentas» (v1.261), «Como lista» o «Como tabla», y se pegan en el programa con «cuentas» (instalado, `roidle cuentas`). Las contraseñas solo están en el celular y en
 * la máquina: no pasan por ningún otro lado. Se guardan donde la caza las lee ([Credenciales]), en un archivo que solo lee el usuario del
 * programa.
 *
 * **Hasta 4.** El juego deja 4 cuentas por persona («Limite de 4 contas por pessoa atingido»), contando las que duermen. El servidor no
 * juega con más, y entre el celular y el servidor también son 4: una cuenta juega en uno de los dos lados.
 */
object CuentasDelServidor {
    /** Las que deja el juego por persona. */
    const val MAXIMO = 4

    /** Cómo se ponen sin el programa instalado; instalado (v1.313), con `roidle cuentas`. */
    const val PONERLAS = "java -jar roidle-servidor.jar cuentas"

    sealed class Resultado {
        data class Puestas(val cuentas: List<Cuenta>) : Resultado()
        data class NoSePuede(val motivo: String) : Resultado()
    }

    /**
     * Pone en el servidor las cuentas de [texto] (lo copiado con «Guardar tus cuentas»; también entiende lo demás de `ListaDeCuentas.leer`),
     * en el orden en que vienen. Reemplazan a las de antes. Juegan juntas en un grupo (lo lleva la primera); los demás lugares quedan
     * apagados. Con más de [MAXIMO], o sin ninguna, no cambia nada.
     */
    fun poner(almacenes: Almacenes, texto: String): Resultado {
        val leidas = ListaDeCuentas.leer(texto)
        if (leidas.isEmpty()) return Resultado.NoSePuede(
            "No encontré ninguna cuenta en lo pegado. En el celular: Ajustes › «Guardar tus cuentas», «Como lista» o «Como tabla». " +
                "Pega solo las que van al servidor (hasta $MAXIMO).")
        if (leidas.size > MAXIMO) return Resultado.NoSePuede(
            "En lo pegado hay ${leidas.size} cuentas y el juego deja $MAXIMO por persona. Deja solo las que van al servidor (hasta $MAXIMO) " +
                "y vuelve a pegarlas.")
        val cuentas = leidas.map { Cuenta(it.usuario, it.contrasena, it.personaje) }
        for (l in cuentas.size until TusGrupos.CUENTAS) Credenciales.borrarCuenta(almacenes, l)
        cuentas.forEachIndexed { l, c -> Credenciales.guardarCuenta(almacenes, l, c) }
        Preferencias.guardarReparto(almacenes, TusGrupos.Reparto(List(TusGrupos.CUENTAS) { if (it < cuentas.size) 1 else TusGrupos.APAGADA }))
        return Resultado.Puestas(cuentas)
    }

    /**
     * Lo que impide cazar con lo guardado (null: nada): no hay cuentas, todas están apagadas o hay más de [MAXIMO] encendidas. [ponerlas]:
     * cómo se ponen ([PONERLAS] o, con el programa instalado, `roidle cuentas`).
     */
    fun problema(almacenes: Almacenes, ponerlas: String = PONERLAS): String? {
        val lugares = Credenciales.lugaresGuardados(almacenes)
        if (lugares.isEmpty()) return "No hay cuentas en el servidor. Ponlas con: $ponerlas"
        val r = Preferencias.reparto(almacenes)
        val encendidas = lugares.count { r.lugar(it) != TusGrupos.APAGADA }
        if (encendidas == 0) return "Todas las cuentas del servidor están apagadas. Vuelve a ponerlas con: $ponerlas"
        if (encendidas > MAXIMO) return "Hay $encendidas cuentas encendidas en el servidor y el juego deja $MAXIMO por persona. Vuelve a " +
            "ponerlas con: $ponerlas (hasta $MAXIMO)."
        return null
    }

    /** Las cuentas del servidor, sin las contraseñas: el personaje, el usuario tapado y dónde juega. [ponerlas]: como en [problema]. */
    fun resumen(almacenes: Almacenes, ponerlas: String = PONERLAS): String {
        val lugares = Credenciales.lugaresGuardados(almacenes)
        if (lugares.isEmpty()) return "No hay cuentas en el servidor. Ponlas con: $ponerlas"
        val r = Preferencias.reparto(almacenes)
        val encendidas = lugares.count { r.lugar(it) != TusGrupos.APAGADA }
        return buildString {
            append("Cuentas en el servidor ($encendidas de $MAXIMO):")
            for (l in lugares) {
                val c = Credenciales.cuenta(almacenes, l)
                append("\n  ${l + 1}. ").append(c.personaje.trim().ifEmpty { "(el primer personaje de la cuenta)" })
                append(" · usuario ").append(Tapar.usuario(c.usuario)).append(" · ").append(uso(r, lugares, l))
            }
        }
    }

    private fun uso(r: TusGrupos.Reparto, lugares: List<Int>, l: Int): String = when (val n = r.lugar(l)) {
        TusGrupos.APAGADA -> "apagada"
        TusGrupos.SOLA -> "juega sola"
        else -> if (!r.armado(n, lugares)) "juega sola (única de ${TusGrupos.nombre(r, n)})"
            else TusGrupos.nombre(r, n) + if (r.lider(n, lugares) == l) ", lo lleva" else ""
    }
}
