package roidle.app

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import roidle.nucleo.ListaDeCuentas

/**
 * Las cuentas que conoce la app, para copiarlas en orden y pegarlas de vuelta (v1.261), y el portapapeles. Lo que lleva una contraseña
 * va marcado como sensible: el teléfono no lo muestra en la vista previa del portapapeles.
 */
object CuentasEnTexto {

    /**
     * Todas, una por usuario y en este orden: la principal, las acompañantes (por su número), [creadas] (las de «Cuentas creadas con la
     * app», de la más vieja a la más nueva) y las de los perfiles guardados. De una creada que está en uso, la fila de arriba toma su
     * correo, su nombre, su teléfono y el día.
     */
    fun todas(contexto: Context, creadas: List<ListaDeCuentas.Fila>): List<ListaDeCuentas.Fila> {
        val filas = ArrayList<ListaDeCuentas.Fila>()
        val p = Credenciales.leer(contexto)
        if (p.usuario.isNotBlank()) {
            // El nombre del personaje conectado, si está conectada; si no, lo que dice el campo (un nombre, un número de espacio o nada).
            val nombre = Registro.nombrePersonaje.takeIf { Registro.activo }.orEmpty()
            filas += ListaDeCuentas.Fila(p.usuario, p.contrasena, nombre.ifBlank { p.personaje.trim() }, "Tu principal")
        }
        Credenciales.acompanantes(contexto).forEach { (r, c) ->
            val nombre = Acompanantes.de(r)?.nombre.orEmpty()
            filas += ListaDeCuentas.Fila(c.usuario, c.contrasena, nombre.ifBlank { c.personaje.trim() }, "Acompañante ${r + 1}")
        }
        filas += creadas
        Credenciales.perfiles(contexto).forEach { pf ->
            (listOf(pf.principal) + pf.acompanantes).forEach { c ->
                filas += ListaDeCuentas.Fila(c.usuario, c.contrasena, c.personaje.trim(), "En el perfil «${pf.nombre}»")
            }
        }
        return ListaDeCuentas.juntar(filas)
    }

    /** «6 cuentas: tu principal, 2 acompañantes y 3 sin usar» ("" si no hay ninguna). */
    fun resumen(filas: List<ListaDeCuentas.Fila>): String {
        if (filas.isEmpty()) return ""
        val principal = filas.count { it.uso == "Tu principal" }
        val acompanantes = filas.count { it.uso.startsWith("Acompañante") }
        val otras = filas.size - principal - acompanantes
        val partes = buildList {
            if (principal > 0) add("tu principal")
            if (acompanantes > 0) add(if (acompanantes == 1) "1 acompañante" else "$acompanantes acompañantes")
            if (otras > 0) add("$otras sin usar")
        }
        val juntas = if (partes.size == 1) partes[0] else partes.dropLast(1).joinToString(", ") + " y " + partes.last()
        return (if (filas.size == 1) "1 cuenta: " else "${filas.size} cuentas: ") + juntas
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
