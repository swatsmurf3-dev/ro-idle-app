package roidle.servidor

import java.io.File
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.time.DateTimeException
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * El programa como servicio del sistema (v1.313): `sudo java -jar roidle-servidor-vNNN.jar instalar --zona America/Mexico_City`. Lo
 * instala y, con un `.jar` nuevo, lo actualiza: el mismo `instalar` lo reemplaza y, si cazaba, vuelve a arrancar la caza. `desinstalar` lo
 * quita todo. Los pasos están en `SERVIDOR.md`.
 *
 * Deja en la [maquina]:
 * - el usuario del sistema [USUARIO], sin contraseña ni entrada: solo corre el programa;
 * - el programa, en [PROGRAMA];
 * - su carpeta, [CARPETA] (tus cuentas, lo guardado y el registro), que solo lee ese usuario;
 * - el servicio, [SERVICIO]: arranca con la máquina, vuelve si algo falla y no vuelve si la caza se detuvo;
 * - la orden `roidle` ([ORDEN]): `roidle cuentas`, `roidle` (cómo va), `roidle registro`, `roidle parar`, `roidle arrancar`…
 */
class Instalacion(private val maquina: Maquina, private val salida: PrintStream) {

    /** Instala (o actualiza) con el programa de [jar]. [zona]: la zona horaria de la máquina; null, la que tiene. */
    fun instalar(jar: File, zona: String?): Int {
        if (!maquina.esRoot) {
            salida.println("Para instalarlo hace falta sudo: sudo java -jar ${jar.name} instalar --zona America/Mexico_City (con tu zona).")
            return Programa.FALTA_ALGO
        }
        if (!jar.isFile || !jar.name.endsWith(".jar")) {
            salida.println("Se instala desde el archivo del programa (roidle-servidor-vNNN.jar), no desde $jar.")
            return Programa.FALTA_ALGO
        }
        if (zona != null && !zonaValida(zona)) {
            salida.println("No conozco la zona «$zona». Son como America/Mexico_City o America/Bogota; la lista: timedatectl list-timezones")
            return Programa.FALTA_ALGO
        }
        val actualiza = maquina.archivo(PROGRAMA).isFile
        val andaba = maquina.servicio() in ANDANDO
        // El usuario del programa, sin contraseña ni entrada.
        if (maquina.leer(listOf("id", "-u", USUARIO)) == null && !paso("crear el usuario $USUARIO",
                listOf("useradd", "--system", "--user-group", "--home-dir", CARPETA, "--no-create-home", "--shell", "/usr/sbin/nologin", USUARIO))
        ) return Programa.FALLA
        // El programa, de root y que todos pueden leer. Se reemplaza de una vez: el que corre sigue con el suyo hasta que vuelva a arrancar.
        val programa = maquina.archivo(PROGRAMA)
        programa.parentFile.mkdirs()
        permisos(programa.parentFile, "rwxr-xr-x")
        val nuevo = File(programa.path + ".nuevo")
        jar.copyTo(nuevo, overwrite = true)
        permisos(nuevo, "rw-r--r--")
        Files.move(nuevo.toPath(), programa.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        // Su carpeta, solo de su usuario (tiene tus contraseñas).
        if (!paso("preparar $CARPETA", listOf("install", "-d", "-o", USUARIO, "-g", USUARIO, "-m", "700", CARPETA))) return Programa.FALLA
        val java = java()
        escribir(SERVICIO, servicio(java), "rw-r--r--")
        escribir(ORDEN, orden(java), "rwxr-xr-x")
        if (zona != null && !paso("poner la zona $zona", listOf("timedatectl", "set-timezone", zona))) return Programa.FALLA
        if (!paso("avisarle al sistema del servicio", listOf("systemctl", "daemon-reload"))) return Programa.FALLA
        if (!paso("que arranque con la máquina", listOf("systemctl", "enable", "--quiet", UNIDAD))) return Programa.FALLA
        salida.println(if (actualiza) "Listo: el programa quedó actualizado." else "Listo: el programa quedó instalado como servicio del sistema.")
        // Sin leer lo guardado (como root, leerlo puede escribirlo, y el servicio ya no podría): si cazaba, vuelve a arrancar con el
        // programa nuevo (las cuentas se despiden del juego y vuelven a entrar); si no, queda como estaba.
        when {
            andaba -> {
                maquina.leer(listOf("systemctl", "reset-failed", UNIDAD))
                if (!paso("volver a arrancar la caza", listOf("systemctl", "restart", UNIDAD))) return Programa.FALLA
                salida.println("La caza volvió a arrancar con el programa nuevo. Para ver cómo va: roidle")
            }
            !maquina.archivo("$CARPETA/secreto/cuentas.json").isFile ->
                salida.println("Ahora pon tus cuentas: roidle cuentas (pegas lo que copiaste en el celular y terminas con Ctrl+D). Ahí arranca la caza.")
            else -> salida.println("La caza está parada; para que siga: roidle arrancar")
        }
        if (jar.canonicalFile != programa.canonicalFile) salida.println("${jar.name} ya no hace falta: el programa quedó en $PROGRAMA.")
        if (zona == null && (maquina.zona() ?: "UTC").let(::esUtc)) salida.println(SIN_ZONA)
        return Programa.LISTO
    }

    /** Quita todo lo que dejó [instalar], también la carpeta con tus cuentas. */
    fun desinstalar(): Int {
        if (!maquina.esRoot) {
            salida.println("Para quitarlo hace falta sudo: sudo java -jar $PROGRAMA desinstalar")
            return Programa.FALTA_ALGO
        }
        if (listOf(SERVICIO, ORDEN, PROGRAMA, CARPETA).none { maquina.archivo(it).exists() }) {
            salida.println("No estaba instalado.")
            return Programa.LISTO
        }
        // Al pararlo, las cuentas se despiden del juego.
        maquina.correr(listOf("systemctl", "disable", "--now", "--quiet", UNIDAD))
        for (camino in listOf(SERVICIO, ORDEN, PROGRAMA)) maquina.archivo(camino).delete()
        maquina.archivo(PROGRAMA).parentFile.delete()
        maquina.correr(listOf("systemctl", "daemon-reload"))
        maquina.leer(listOf("systemctl", "reset-failed", UNIDAD))
        maquina.archivo(CARPETA).deleteRecursively()
        maquina.leer(listOf("userdel", USUARIO))
        salida.println("Listo: se quitaron el servicio, el programa, la orden roidle y la carpeta con tus cuentas ($CARPETA).")
        return Programa.LISTO
    }

    /** Corre un paso de la instalación; si falla, dice cuál. */
    private fun paso(que: String, orden: List<String>): Boolean {
        val sale = maquina.correr(orden)
        if (sale != 0) salida.println("No pude $que (${orden.joinToString(" ")} terminó con $sale).")
        return sale == 0
    }

    private fun escribir(camino: String, texto: String, permisos: String) {
        val f = maquina.archivo(camino)
        f.parentFile.mkdirs()
        val nuevo = File(f.path + ".nuevo")
        nuevo.writeText(texto)
        permisos(nuevo, permisos)
        Files.move(nuevo.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    private fun permisos(f: File, p: String) {
        try { Files.setPosixFilePermissions(f.toPath(), PosixFilePermissions.fromString(p)) } catch (e: Exception) { }
    }

    /** El Java de la máquina: el del sistema (`/usr/bin/java`, el que pone apt y sigue a sus actualizaciones) o el que corre esto. */
    private fun java(): String =
        if (maquina.archivo("/usr/bin/java").exists()) "/usr/bin/java" else File(System.getProperty("java.home"), "bin/java").path

    companion object {
        const val USUARIO = "roidle"
        /** El nombre del servicio (`systemctl status roidle`). */
        const val UNIDAD = "roidle"
        const val PROGRAMA = "/opt/roidle/roidle-servidor.jar"
        const val CARPETA = "/var/lib/roidle"
        const val SERVICIO = "/etc/systemd/system/roidle.service"
        const val ORDEN = "/usr/local/bin/roidle"

        /** Cómo está el servicio cuando caza (o está por hacerlo: entre una falla y la vuelta). */
        val ANDANDO = setOf("active", "activating", "reloading")

        /** Lo que se dice cuando la máquina va con la hora de Greenwich. */
        const val SIN_ZONA = "La máquina va con la hora de Greenwich (UTC), y con ella los días de la caza (el tope de «Farmear el equipo», " +
            "el progreso de cada día) y las horas del registro. Para que vayan con la tuya: sudo timedatectl set-timezone America/Mexico_City " +
            "(con tu zona) y después roidle reiniciar."

        /** Una zona horaria como las del sistema («America/Mexico_City»), no una hora fija («-06:00»). */
        fun zonaValida(zona: String): Boolean = zona.contains('/') && try { ZoneId.of(zona); true } catch (e: DateTimeException) { false }

        /** Si [zona] es la hora de Greenwich todo el año («Etc/UTC», «UTC»…). */
        fun esUtc(zona: String): Boolean = try { ZoneId.of(zona).normalized() == ZoneOffset.UTC } catch (e: DateTimeException) { false }

        /**
         * El servicio del sistema, con el Java de [java]. Cómo termina el programa le dice si lo vuelve a arrancar: con 0 (la caza se detuvo)
         * no, como el celular no vuelve a conectar sin «Conectar»; con 1 (algo falló) sí, al minuto; con 2 (falta algo) no.
         */
        fun servicio(java: String): String = """
            |# RO Idle · el programa del servidor (lo puso «instalar», v1.313). Lo cambia el próximo «instalar»: no lo edites.
            |[Unit]
            |Description=RO Idle · el programa del servidor
            |Wants=network-online.target
            |After=network-online.target
            |# Si falla 5 veces en media hora, deja de intentar: una falla al arrancar no entra al juego una y otra vez.
            |# (roidle arrancar lo vuelve a intentar.)
            |StartLimitIntervalSec=1800
            |StartLimitBurst=5
            |
            |[Service]
            |Type=simple
            |User=$USUARIO
            |Group=$USUARIO
            |# Su carpeta (el programa la toma de STATE_DIRECTORY): tus cuentas, lo guardado y el registro, solo de su usuario.
            |StateDirectory=roidle
            |StateDirectoryMode=0700
            |WorkingDirectory=$CARPETA
            |UMask=0077
            |ExecStart=$java ${Programa.OPCIONES_DE_JAVA.joinToString(" ")} -jar $PROGRAMA
            |SyslogIdentifier=roidle
            |# 0: la caza se detuvo (no vuelve); 1: algo falló (vuelve al minuto); 2: falta algo (no vuelve).
            |Restart=on-failure
            |RestartSec=60
            |RestartPreventExitStatus=2
            |# Java sale con 143 cuando el sistema lo cierra: está bien.
            |SuccessExitStatus=143
            |# Al cerrarlo, las cuentas se despiden del juego (hasta 5 s).
            |TimeoutStopSec=30
            |# Todo el servicio, con Java, hasta 600 MB de la máquina (ocupa unos 150).
            |MemoryMax=600M
            |# Solo su carpeta: no puede tocar nada más del sistema ni de los usuarios.
            |NoNewPrivileges=yes
            |ProtectSystem=strict
            |ProtectHome=yes
            |PrivateTmp=yes
            |PrivateDevices=yes
            |ProtectKernelTunables=yes
            |ProtectKernelModules=yes
            |ProtectControlGroups=yes
            |RestrictSUIDSGID=yes
            |LockPersonality=yes
            |
            |[Install]
            |WantedBy=multi-user.target
            |""".trimMargin()

        /**
         * La orden `roidle`: lo de todos los días con el programa instalado. Las órdenes del programa corren con su usuario y su carpeta;
         * arrancar, parar y el registro van al servicio. Sin nada, `estado`. Cazar lo hace solo el servicio: dos cazas con las mismas
         * cuentas harían que el juego las eche. Para poner las cuentas, la caza se para antes: al cerrarse guarda lo suyo, y guardaría las
         * cuentas de antes encima de las nuevas. El archivo de las cuentas lo lee la orden, con tu usuario (el del programa no entra a tu
         * carpeta), y se lo pasa al programa.
         */
        fun orden(java: String): String = """
            |#!/bin/sh
            |# La orden «roidle» del programa del servidor de RO Idle (la puso «instalar», v1.313). Qué hace: roidle ayuda
            |programa() { sudo -u $USUARIO $java -Dfile.encoding=UTF-8 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -jar $PROGRAMA --carpeta $CARPETA "${'$'}@"; }
            |[ ${'$'}# -eq 0 ] && set -- estado
            |case "${'$'}1" in
            |  arrancar)
            |    sudo systemctl reset-failed $UNIDAD 2>/dev/null
            |    sudo systemctl start $UNIDAD && echo "La caza arrancó. Para ver cómo va: roidle" ;;
            |  parar)
            |    sudo systemctl stop $UNIDAD && echo "La caza se detuvo y las cuentas se despidieron del juego. Para que vuelva: roidle arrancar" ;;
            |  reiniciar)
            |    sudo systemctl reset-failed $UNIDAD 2>/dev/null
            |    sudo systemctl restart $UNIDAD && echo "La caza volvió a arrancar. Para ver cómo va: roidle" ;;
            |  registro)
            |    echo "(Ctrl+C para dejar de verlo)"
            |    exec sudo -u $USUARIO tail -n 40 -F $CARPETA/${Programa.REGISTRO} ;;
            |  cazar)
            |    echo "La caza la lleva el servicio del sistema: roidle arrancar (y roidle parar)."
            |    exit 2 ;;
            |  cuentas)
            |    if [ ${'$'}# -gt 1 ] && [ ! -r "${'$'}2" ]; then echo "No puedo leer ${'$'}2."; exit 2; fi
            |    andaba=${'$'}(systemctl show $UNIDAD --property=ActiveState --value 2>/dev/null)
            |    case "${'$'}andaba" in active|activating|reloading) echo "Paro la caza mientras pones las cuentas." ;; esac
            |    sudo systemctl stop $UNIDAD
            |    if [ ${'$'}# -gt 1 ]; then programa cuentas < "${'$'}2"; else programa cuentas; fi
            |    sale=${'$'}?
            |    if [ ${'$'}sale -ne 0 ]; then
            |      case "${'$'}andaba" in active|activating|reloading) sudo systemctl start $UNIDAD && echo "La caza sigue con las cuentas de antes." ;; esac
            |      exit ${'$'}sale
            |    fi
            |    [ ${'$'}# -gt 1 ] && echo "Ya quedaron guardadas. Borra ${'$'}2: tiene las contraseñas."
            |    sudo systemctl reset-failed $UNIDAD 2>/dev/null
            |    sudo systemctl start $UNIDAD && echo "La caza arrancó con ellas. Para ver cómo va: roidle" ;;
            |  *) programa "${'$'}@" ;;
            |esac
            |""".trimMargin()
    }
}
