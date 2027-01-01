package roidle.app

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Puente explícito y opt-in para el juego abierto en Chrome.
 *
 * No pulsa por su cuenta ni usa coordenadas. La app solo puede pedir una acción
 * cuando el usuario habilitó este servicio y el texto visible coincide exactamente.
 */
class ServicioAccesibilidadJuego : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instancia = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // No automatizar eventos. Las consultas y acciones son siempre explícitas.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instancia === this) instancia = null
        super.onDestroy()
    }

    /** Textos visibles de la ventana de Chrome, para inspeccionar la interfaz antes de mapear acciones. */
    fun textosVisibles(): List<String> {
        val root = rootInActiveWindow ?: return emptyList()
        if (root.packageName?.toString() != PAQUETE_CHROME) return emptyList()
        val salida = LinkedHashSet<String>()
        recolectar(root, salida, 0)
        return salida.toList()
    }

    /**
     * Pulsa un control visible solo si su texto o descripción coincide exactamente.
     * Devuelve false si Chrome no está al frente o el control no es inequívoco.
     */
    fun pulsarTextoExacto(texto: String): Boolean {
        val buscado = texto.trim()
        if (buscado.isEmpty()) return false
        val root = rootInActiveWindow ?: return false
        if (root.packageName?.toString() != PAQUETE_CHROME) return false
        val coincidencias = root.findAccessibilityNodeInfosByText(buscado)
            .filter { nodo ->
                nodo.isVisibleToUser &&
                    (nodo.text?.toString()?.trim() == buscado ||
                     nodo.contentDescription?.toString()?.trim() == buscado)
            }
        if (coincidencias.size != 1) return false
        var nodo: AccessibilityNodeInfo? = coincidencias.single()
        repeat(7) {
            val actual = nodo ?: return false
            if (actual.isClickable) return actual.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            nodo = actual.parent
        }
        return false
    }

    private fun recolectar(nodo: AccessibilityNodeInfo, salida: MutableSet<String>, profundidad: Int) {
        if (profundidad > MAX_PROFUNDIDAD || salida.size >= MAX_TEXTOS || !nodo.isVisibleToUser) return
        nodo.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let(salida::add)
        nodo.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let(salida::add)
        for (i in 0 until nodo.childCount) {
            nodo.getChild(i)?.let { recolectar(it, salida, profundidad + 1) }
        }
    }

    companion object {
        private const val PAQUETE_CHROME = "com.android.chrome"
        private const val MAX_PROFUNDIDAD = 24
        private const val MAX_TEXTOS = 250
        @Volatile private var instancia: ServicioAccesibilidadJuego? = null

        fun disponible(): Boolean = instancia != null

        /** Null significa que el servicio no está conectado o Chrome no tiene la ventana activa. */
        fun inspeccionarChrome(): List<String>? {
            val servicio = instancia ?: return null
            return servicio.textosVisibles()
        }

        /** Acción explícita; no se ejecuta en respuesta a eventos ni al recibir un plan. */
        fun pulsarEnChrome(textoExacto: String): Boolean =
            instancia?.pulsarTextoExacto(textoExacto) == true
    }
}
