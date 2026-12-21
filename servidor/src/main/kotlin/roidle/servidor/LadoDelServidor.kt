package roidle.servidor

import roidle.caza.Almacenes
import roidle.caza.LadoDeLaCaza
import roidle.nucleo.Evento
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * El lado de la caza en el servidor (v1.311, fase 11.2 del plan): lo que en el celular hace el servicio de Android.
 * - **El estado** (en el celular, la notificación fija): queda en [archivoDeEstado], con la hora.
 * - **Los avisos**: la caza ya anota «Aviso: …» en el registro; aquí va también el detalle. En la fase 11.3 irán además al celular.
 * - **Mantenerse despierto**: nada, la máquina no se duerme.
 * - **Terminar**: el programa sale. Se detuvo la caza (la contraseña ya no sirve, el juego la bloqueó…), no se cayó el programa: el sistema
 *   no lo vuelve a arrancar solo, como el celular no vuelve a conectar sin «Conectar».
 * - **Las versiones nuevas**: todavía no (decisión 19 del plan).
 * - **Las alertas de una cuenta**: con las reglas del celular ([AlertasDelServidor]).
 */
class LadoDelServidor(
    private val almacenes: Almacenes,
    private val registro: RegistroDelServidor,
    private val archivoDeEstado: File,
    private val reloj: () -> Long = System::currentTimeMillis,
    zona: ZoneId = ZoneId.systemDefault(),
) : LadoDeLaCaza {
    private val formato = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(zona)
    private val fin = CountDownLatch(1)

    /** Lo último que dijo la caza de sí misma («2 cuentas en la app · Cazando…»). */
    @Volatile var estado: String = ""
        private set

    /** Si la caza ya terminó. */
    val terminada: Boolean get() = fin.count == 0L

    /** Espera a que la caza termine; con [ms], como mucho eso (true si terminó). */
    fun esperarQueTermine(ms: Long? = null): Boolean = if (ms == null) { fin.await(); true } else fin.await(ms, TimeUnit.MILLISECONDS)

    override fun enCurso(texto: String): Boolean {
        if (texto != estado) {
            estado = texto
            try {
                val nuevo = File(archivoDeEstado.path + ".nuevo")
                nuevo.writeText(formato.format(Instant.ofEpochMilli(reloj())) + "  " + texto + "\n")
                Files.move(nuevo.toPath(), archivoDeEstado.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (e: Exception) { }
        }
        return true
    }

    override fun avisar(id: Int, titulo: String, texto: String) = registro.linea("  $texto")

    override fun despierto(si: Boolean) = Unit

    override fun termino() = fin.countDown()

    override fun alReloj(tranquilo: Boolean) = Unit

    override fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>? =
        AlertasDelServidor.anotar(almacenes.guardado("seguridad"), e, quien, reloj())
}
