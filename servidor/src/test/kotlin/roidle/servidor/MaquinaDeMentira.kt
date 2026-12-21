package roidle.servidor

import java.io.File

/**
 * v1.313: una máquina de mentira para las pruebas de la instalación y del estado. Sus archivos del sistema están en [raiz] (una carpeta de
 * la prueba) y las órdenes no se corren: se anotan en [ordenes]. Las pruebas corren como root en las sesiones de Claude: con la de verdad,
 * `instalar` instalaría el servicio en la propia sesión.
 */
class MaquinaDeMentira(override val raiz: File, override var esRoot: Boolean = true) : Maquina {
    /** Las órdenes que se corrieron o se leyeron, en orden. */
    val ordenes = ArrayList<String>()

    /** Con qué terminan las órdenes que se corren y empiezan así (las demás, con 0). */
    val terminan = LinkedHashMap<String, Int>()

    /** Lo que dicen las órdenes que se leen (las demás no terminan bien: null). */
    val dicen = LinkedHashMap<String, String>()

    override fun correr(orden: List<String>): Int {
        val o = orden.joinToString(" ")
        ordenes += o
        return terminan.entries.firstOrNull { o.startsWith(it.key) }?.value ?: 0
    }

    override fun leer(orden: List<String>): String? {
        val o = orden.joinToString(" ")
        ordenes += o
        return dicen[o]
    }

    companion object {
        const val COMO_VA = "systemctl show roidle --property=ActiveState --value"
        const val ZONA = "timedatectl show --property=Timezone --value"
        const val ARQUITECTURA = "uname -m"
    }
}
