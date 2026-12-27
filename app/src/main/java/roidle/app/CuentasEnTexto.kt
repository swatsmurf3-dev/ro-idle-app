package roidle.app

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import roidle.nucleo.Cuenta
import roidle.nucleo.ListaDeCuentas
import roidle.nucleo.TusGrupos

/**
 * Las cuentas que conoce la app, para copiarlas en orden y pegarlas de vuelta (v1.261), y el portapapeles. Lo que lleva una contraseña
 * va marcado como sensible: el teléfono no lo muestra en la vista previa del portapapeles.
 */
object CuentasEnTexto {

    /**
     * Todas, una por usuario y en este orden: las de la app (por su lugar, v1.292: «Cuenta 2 · Grupo 1»), [creadas] (las de «Cuentas
     * creadas con la app», de la más vieja a la más nueva), las guardadas sin usar (v1.393) y las de los perfiles guardados. De una creada que está en uso, la fila de arriba
     * toma su correo, su nombre, su teléfono y el día. Cada una con su personaje, su clase y su nivel de la última vez que entró (v1.377).
     */
    fun todas(contexto: Context, creadas: List<ListaDeCuentas.Fila>): List<ListaDeCuentas.Fila> {
        val filas = ArrayList<ListaDeCuentas.Fila>()
        val r = Preferencias.reparto(contexto)
        Credenciales.lugaresGuardados(contexto).forEach { l ->
            val f = fila(contexto, Credenciales.cuenta(contexto, l), uso(r, l))
            filas += f.copy(personaje = nombre(l, f.personaje))
        }
        filas += creadas
        Credenciales.guardadas(contexto).forEach { g -> filas += fila(contexto, g.cuenta, "Sin usar") }
        Credenciales.perfiles(contexto).forEach { pf ->
            pf.cuentas.forEach { c -> filas += fila(contexto, c, "En el perfil «${pf.nombre}»") }
        }
        return ListaDeCuentas.juntar(filas)
    }

    /** [c] con lo que se sabe de su personaje ([Credenciales.quienEs]); si el juego todavía no lo mostró, lo escrito en «Personaje» (un nombre, un espacio o nada). */
    fun fila(contexto: Context, c: Cuenta, uso: String): ListaDeCuentas.Fila {
        val q = Credenciales.quienEs(contexto, c)
        return ListaDeCuentas.Fila(c.usuario, c.contrasena, if (q.porUsuario) c.personaje.trim() else q.nombre, uso, clase = q.claseNombre, nivel = q.nivel ?: 0)
    }

    /**
     * El personaje de la cuenta del lugar [lugar]: el que dio el juego, si está conectada (y es el mismo que el guardado, o el guardado es un
     * número de espacio); si no, lo que dice el campo (un nombre, un número de espacio o nada).
     */
    private fun nombre(lugar: Int, guardado: String): String {
        val enJuego = (if (lugar == 0) Registro.nombrePersonaje.takeIf { Registro.activo && Caza.ranurasIndividuales == null }
            else Acompanantes.de(lugar - 1)?.nombre)?.trim().orEmpty()
        val sirve = enJuego.isNotEmpty() && (guardado.isEmpty() || guardado.toIntOrNull() != null || enJuego.equals(guardado, ignoreCase = true))
        return if (sirve) enJuego else guardado
    }

    /** Dónde la usa la app: «Cuenta 1 · Grupo 1», «Cuenta 3 · sola», «Cuenta 4 · apagada». */
    fun uso(r: TusGrupos.Reparto, lugar: Int): String = "$CUENTA${lugar + 1} · " + when (val n = r.lugar(lugar)) {
        TusGrupos.SOLA -> "sola"
        TusGrupos.APAGADA -> "apagada"
        else -> TusGrupos.nombre(r, n)
    }

    private const val CUENTA = "Cuenta "

    /** ¿Es una de las que la app conecta? (Las otras son creadas con la app sin usar o de un perfil.) */
    fun enLaApp(f: ListaDeCuentas.Fila): Boolean = f.uso.startsWith(CUENTA)

    /** «5 cuentas: 3 en la app y 2 sin usar», «2 cuentas en la app» ("" si no hay ninguna). */
    fun resumen(filas: List<ListaDeCuentas.Fila>): String {
        if (filas.isEmpty()) return ""
        val enLaApp = filas.count(::enLaApp)
        val otras = filas.size - enLaApp
        val cuantas = if (filas.size == 1) "1 cuenta" else "${filas.size} cuentas"
        return when {
            otras == 0 -> "$cuantas en la app"
            enLaApp == 0 -> "$cuantas sin usar"
            else -> "$cuantas: $enLaApp en la app y $otras sin usar"
        }
    }

    /** Pone [texto] en el portapapeles; con [sensible] (lleva una contraseña), marcado como tal. */
    fun copiar(contexto: Context, texto: String, sensible: Boolean) {
        val clip = ClipData.newPlainText("RO Idle", texto)
        if (sensible && Build.VERSION.SDK_INT >= 33) {
            clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        }
        (contexto.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
    }

    /** Lo que hay en el portapapeles, como texto ("" si no hay nada). */
    fun copiado(contexto: Context): String {
        val clip = (contexto.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip ?: return ""
        return (0 until clip.itemCount).joinToString("\n") { clip.getItemAt(it).coerceToText(contexto)?.toString().orEmpty() }
    }
}
