package roidle.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import okhttp3.OkHttpClient
import okhttp3.Request
import roidle.nucleo.VersionesPublicadas
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * La app se actualiza sola (v1.204). Cada versión que se publica en Releases del repositorio (la compila el merge a main) se ve en
 * Ajustes › App › Actualizaciones: con «Actualizar sola» se baja apenas sale y se instala en un momento tranquilo; si no, queda el botón
 * «Actualizar a v…».
 *
 * El repositorio es privado: para leer Releases hace falta una llave de GitHub de solo lectura (fine-grained, solo este repositorio,
 * «Contents: Read-only»), guardada cifrada como la cuenta del juego; solo viaja a api.github.com. Android deja que una app que se
 * actualiza a sí misma lo haga sin preguntar (Android 12 en adelante) si tiene «Instalar apps desconocidas», que se da una vez; en
 * Android 8–11, o si el sistema lo pide igual, sale su ventana de «¿Instalar?» (con la app cerrada, un aviso para tocar). Antes de
 * instalar se revisa que el APK sea de esta app, más nuevo y con la misma firma. Al instalarse, Android cierra la app; si estaba
 * conectada, se vuelve a conectar sola en la versión nueva ([AlActualizarse]).
 */
object Actualizador {
    const val REPO = "swatsmurf3-dev/ro-idle-app"
    private const val API = "https://api.github.com/repos/$REPO"
    /** Donde se crea la llave (fine-grained). */
    const val CREAR_LLAVE = "https://github.com/settings/personal-access-tokens/new"
    /** Cada cuánto busca sola. */
    private const val CADA = 3 * 60 * 60_000L
    /** Tras un corte o un error de GitHub, en cuánto vuelve a probar. */
    private const val REINTENTO = 30 * 60_000L
    private const val CANAL = "actualizaciones"
    private const val AVISO_LISTA = 20
    private const val AVISO_HECHA = 21
    private const val SIN_LLAVE = "Sin la llave de GitHub no veo las versiones nuevas (el repositorio de la app es privado)."

    /** La versión nueva que se vio (null = ninguna o todavía no se buscó). */
    @Volatile var nueva: VersionesPublicadas.Version? = null
        private set
    /** Lo que pasa, en una frase (Ajustes › App › Actualizaciones). */
    @Volatile var estado = ""
        private set
    /** Buscando, bajando o pasándosela a Android. */
    @Volatile var ocupada = false
        private set
    /** La pantalla principal de la app a la vista: mientras la miras no se instala sola (se cerraría en tus manos). */
    @Volatile var enPantalla = false
    /**
     * Cuántas pantallas de la app están empezadas (entre onStart y onStop; se cuentan en el hilo de la pantalla). Al pasar de la principal
     * al motor o al girar el teléfono, la principal se detiene un momento: antes eso ya era «salir» y se instalaba en tus manos (v1.211).
     */
    @Volatile var pantallasVisibles = 0
    /** Búsquedas o bajadas fallidas seguidas: cada una espera el doble para volver a probar (30 min, 1 h, 2 h, 3 h). */
    @Volatile private var fallosSeguidos = 0

    /** El APK bajado no sirve para instalarlo encima (otra app, otra firma, no más nuevo): no se vuelve a bajar (v1.211). */
    private class ApkQueNoSirve(motivo: String) : IOException(motivo)

    /** El APK de [nueva], ya bajado y revisado. */
    @Volatile private var bajado: File? = null
    @Volatile private var buscadoEn = 0L
    /** Hasta cuándo no se intenta instalar sola (cancelaste la ventana de Android o falló). */
    @Volatile private var noAntesDe = 0L
    /** Cuándo se le pasó a Android (esperando su respuesta). */
    @Volatile private var instalandoDesde = 0L
    /** Si hay llave guardada (se lee una vez: abrir lo cifrado cuesta). */
    @Volatile private var hayLlave: Boolean? = null

    private val hilo = Executors.newSingleThreadExecutor { r -> Thread(r, "actualizador").apply { isDaemon = true } }
    /** El cliente para GitHub (las pruebas ponen uno que contesta sin red, v1.333). */
    @Volatile internal var red: OkHttpClient = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()

    fun conLlave(c: Context): Boolean = hayLlave ?: Credenciales.llaveGitHub(c).isNotBlank().also { hayLlave = it }

    fun vista(c: Context) = roidle.app.ui.ActualizacionVista(
        estado = estado.ifBlank { if (conLlave(c)) "" else SIN_LLAVE }, nueva = nueva?.nombre, sola = Preferencias.actualizarSola(c),
        conLlave = conLlave(c), ocupada = ocupada)

    /** La versión instalada: su versionCode, el número de la corrida que la compiló (el mismo de la etiqueta «vN» de Releases). */
    fun instalada(c: Context): Long = try { codigo(c.packageManager.getPackageInfo(c.packageName, 0)) } catch (e: Exception) { 0L }

    private fun nombreInstalada(c: Context): String = try { c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" }

    private fun codigo(i: PackageInfo): Long = if (Build.VERSION.SDK_INT >= 28) i.longVersionCode else @Suppress("DEPRECATION") i.versionCode.toLong()

    /** Guarda la llave y busca enseguida (el resultado sale en Ajustes › App › Actualizaciones). */
    fun guardarLlave(c: Context, llave: String) {
        Credenciales.guardarLlaveGitHub(c, llave)
        Seguridad.olvidarLlave()
        hayLlave = llave.isNotBlank()
        estado = ""
        buscar(c, aMano = true)
    }

    /**
     * Busca en Releases si hay una versión más nueva: sola, cada 3 h; con [aMano] (lo pediste, o se acaba de guardar la llave), ya. Con
     * «Actualizar sola», la que encuentra la baja enseguida; se instala después, en un momento tranquilo ([alReloj], [alSalir]).
     */
    fun buscar(c: Context, aMano: Boolean = false) {
        val ctx = c.applicationContext ?: c
        val ahora = System.currentTimeMillis()
        if (ocupada || (!aMano && ahora - buscadoEn < CADA)) return
        buscadoEn = ahora
        if (!conLlave(ctx)) { estado = SIN_LLAVE; pantalla(); return }
        ocupada = true
        estado = "Buscando versiones nuevas…"
        pantalla()
        hilo.execute {
            try { buscarYa(ctx) }
            catch (e: ApkQueNoSirve) {
                estado = noSirve(nueva?.nombre, e.message)
                Registro.anotar("Actualización: $estado")
            }
            catch (e: Exception) {
                val min = reintentar() / 60_000
                estado = "No pude ${if (nueva != null) "bajar la v${nueva?.nombre}" else "buscar versiones"} (${e.message ?: e.javaClass.simpleName}); vuelvo a probar en $min min."
            }
            finally { ocupada = false; pantalla() }
        }
    }

    /** Vuelve a buscar dentro de un rato, más largo con cada fallo seguido. Devuelve cuánto espera. */
    private fun reintentar(): Long {
        val espera = (REINTENTO shl fallosSeguidos.coerceAtMost(3)).coerceAtMost(CADA)
        fallosSeguidos++
        buscadoEn = System.currentTimeMillis() - CADA + espera
        return espera
    }

    private fun noSirve(version: String?, motivo: String?) =
        "La v${version ?: "nueva"} no sirve para instalarla encima de esta ($motivo): espero la siguiente o bájala a mano desde Releases."

    private fun pedido(url: String, llave: String, acepta: String) = Request.Builder().url(url)
        .header("Authorization", "Bearer $llave").header("Accept", acepta).header("X-GitHub-Api-Version", "2022-11-28")
        .header("User-Agent", "RO-Idle").build()

    private fun buscarYa(c: Context) {
        val llave = Credenciales.llaveGitHub(c)
        val json = red.newCall(pedido("$API/releases?per_page=10", llave, "application/vnd.github+json")).execute().use { r ->
            if (r.code != 200) {
                val min = if (r.code != 401 && r.code != 404) reintentar() / 60_000 else 0L
                estado = porQue(r.code, r.header("x-ratelimit-remaining"), min)
                return
            }
            // Qué puede la llave y cuándo vence (v1.267), para Ajustes › Seguridad: lo dice GitHub en cada respuesta.
            Seguridad.llaveRevisada(c, llave, r.header("X-OAuth-Scopes"), r.header("github-authentication-token-expiration"))
            r.body?.string().orEmpty()
        }
        // Los fallos seguidos vuelven a cero solo cuando termina bien (v1.333: también al llegar la lista, antes de bajar: una bajada que
        // fallaba siempre volvía a probar a los 30 min, con el APK entero cada vez, en vez de esperar el doble).
        val v = VersionesPublicadas.masNueva(json, instalada(c))
        if (v == null) {
            fallosSeguidos = 0
            nueva = null; bajado = null
            estado = "Tienes la última (v${nombreInstalada(c)}) · revisado a las ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())}."
            return
        }
        if (nueva?.numero != v.numero) { bajado = null; noAntesDe = 0L; Registro.anotar("Actualización: salió la v${v.nombre} (tienes la v${nombreInstalada(c)}).") }
        nueva = v
        if (!Preferencias.actualizarSola(c)) { fallosSeguidos = 0; estado = "Hay una nueva, la v${v.nombre}: toca «Actualizar a v${v.nombre}»."; return }
        // La que ya se bajó y no servía no se vuelve a bajar sola (antes, cada 30 min para siempre: muchos MB de datos).
        Preferencias.apkRechazado(c)?.takeIf { it.first == v.apkId }?.let { fallosSeguidos = 0; estado = noSirve(v.nombre, it.second); return }
        bajar(c, v, llave)
        fallosSeguidos = 0
        estado = "Lista la v${v.nombre}: se instala sola en un momento tranquilo (nadie comprando, en la forja ni en una plaza, y la app " +
            "cerrada), o ya si tocas «Actualizar»."
    }

    private fun porQue(codigo: Int, restantes: String?, min: Long): String = when (codigo) {
        401 -> "La llave de GitHub no sirve (venció, se borró o está mal copiada): pon una nueva."
        403, 429 -> if (codigo == 429 || restantes == "0") "GitHub frenó las consultas un rato; vuelvo a probar en $min min."
            else "La llave no puede leer el repositorio: al crearla, en «Permissions» pon «Contents: Read-only»."
        404 -> "La llave no ve el repositorio: al crearla, en «Repository access» elige ${REPO.substringAfter('/')}."
        else -> "GitHub contestó $codigo; vuelvo a probar en $min min."
    }

    /** Baja el APK de [v] (si ya está bajado, nada) y lo revisa antes de darlo por bueno ([revisar]). */
    private fun bajar(c: Context, v: VersionesPublicadas.Version, llave: String): File {
        bajado?.takeIf { it.exists() && it.name == v.archivo }?.let { return it }
        val dir = File(c.cacheDir, "actualizacion").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val parcial = File(dir, v.archivo + ".parcial")
        estado = "Bajando la v${v.nombre}…"
        pantalla()
        // GitHub contesta con un desvío a su almacén; OkHttp lo sigue sin mandarle la llave (otro dominio). Si se corta, lo bajado a medias
        // no queda ocupando lugar hasta la próxima (v1.333).
        try { red.newCall(pedido("$API/releases/assets/${v.apkId}", llave, "application/octet-stream")).execute().use { r ->
            if (!r.isSuccessful) throw IOException("GitHub contestó ${r.code}")
            val cuerpo = r.body ?: throw IOException("llegó vacía")
            val total = cuerpo.contentLength().takeIf { it > 0 } ?: v.tamano
            var llevo = 0L
            var decena = -1
            cuerpo.byteStream().use { ent ->
                parcial.outputStream().use { sal ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = ent.read(buf)
                        if (n < 0) break
                        sal.write(buf, 0, n)
                        llevo += n
                        val pct = if (total > 0) (llevo * 100 / total).toInt().coerceIn(0, 100) else 0
                        if (pct / 10 != decena) { decena = pct / 10; estado = "Bajando la v${v.nombre}… $pct %"; pantalla() }
                    }
                }
            }
        } } catch (e: Exception) { parcial.delete(); throw e }
        if (v.tamano > 0 && parcial.length() != v.tamano) {
            val l = parcial.length(); parcial.delete()
            throw IOException("llegó incompleta: $l de ${v.tamano} bytes")
        }
        revisar(c, parcial)?.let { parcial.delete(); Preferencias.guardarApkRechazado(c, v.apkId, it); throw ApkQueNoSirve(it) }
        val apk = File(dir, v.archivo)
        if (!parcial.renameTo(apk)) throw IOException("no pude guardarla")
        bajado = apk
        return apk
    }

    /** null si [apk] sirve para actualizar esta app: de este paquete, más nuevo que el instalado y con la misma firma. Si no, por qué. */
    private fun revisar(c: Context, apk: File): String? {
        val pm = c.packageManager
        @Suppress("DEPRECATION")
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val suya = pm.getPackageArchiveInfo(apk.path, flags) ?: return "lo bajado no es un APK"
        if (suya.packageName != c.packageName) return "el APK es de otra app (${suya.packageName})"
        val mia = pm.getPackageInfo(c.packageName, flags)
        if (codigo(suya) <= codigo(mia)) return "el APK no es más nuevo que el instalado"
        // Si Android no deja leer la firma del archivo, la revisa él al instalar (nunca instala encima una con otra firma).
        val f = firmas(suya)
        if (f.isNotEmpty() && f != firmas(mia)) return "el APK tiene otra firma (Android no lo instalaría encima)"
        return null
    }

    private fun firmas(i: PackageInfo): Set<String> =
        if (Build.VERSION.SDK_INT >= 28) i.signingInfo?.apkContentsSigners.orEmpty().map { it.toCharsString() }.toSet()
        else @Suppress("DEPRECATION") i.signatures.orEmpty().map { it.toCharsString() }.toSet()

    /**
     * Instala la versión nueva: la baja si falta y se la pasa a Android. [aMano] = tocaste «Actualizar a v…» (va ya); sola, la llama
     * [alReloj] o [alSalir] en un momento tranquilo. Si el bot está conectado, al terminar se vuelve a conectar solo.
     */
    fun instalar(c: Context, aMano: Boolean) {
        val ctx = c.applicationContext ?: c
        val v = nueva ?: return
        if (ocupada || (!aMano && System.currentTimeMillis() - instalandoDesde < 10 * 60_000L)) return
        ocupada = true
        pantalla()
        hilo.execute {
            try {
                val apk = bajar(ctx, v, Credenciales.llaveGitHub(ctx))
                estado = "Instalando la v${v.nombre}: la app se cierra un momento" + (if (Registro.activo) " y se vuelve a conectar sola." else ".")
                Registro.anotar("Actualización: instalo la v${v.nombre}" + (if (aMano) " (lo pediste)." else " sola, en un momento tranquilo."))
                pantalla()
                Preferencias.guardarReanudar(ctx, if (Registro.activo) v.numero else 0)
                instalandoDesde = System.currentTimeMillis()
                pasarAAndroid(ctx, apk)
            } catch (e: Exception) {
                estado = if (e is ApkQueNoSirve) noSirve(v.nombre, e.message)
                    else "No pude instalar la v${v.nombre} (${e.message ?: e.javaClass.simpleName}); vuelvo a probar en 6 h o cuando toques «Actualizar»."
                noAntesDe = System.currentTimeMillis() + 6 * 60 * 60_000L
                instalandoDesde = 0L
                Preferencias.guardarReanudar(ctx, 0)
                Registro.anotar("Actualización: $estado")
            } finally { ocupada = false; pantalla() }
        }
    }

    private fun pasarAAndroid(c: Context, apk: File) {
        val instalador = c.packageManager.packageInstaller
        // Lo que quedó de un intento anterior (sin confirmar o fallado) se descarta.
        instalador.mySessions.forEach { s -> try { instalador.abandonSession(s.sessionId) } catch (e: Exception) { } }
        val p = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(c.packageName)
            setSize(apk.length())
            // Android 12 en adelante: la app que se actualiza a sí misma no necesita que toques nada (con «Instalar apps desconocidas»).
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = instalador.createSession(p)
        instalador.openSession(id).use { s ->
            apk.inputStream().use { ent -> s.openWrite("ro-idle.apk", 0, apk.length()).use { sal -> ent.copyTo(sal); s.fsync(sal) } }
            val respuesta = Intent(c, ResultadoDeInstalacion::class.java)
            // Mutable: Android le agrega el resultado.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            s.commit(PendingIntent.getBroadcast(c, 7, respuesta, flags).intentSender)
        }
    }

    /** Lo que contestó Android ([ResultadoDeInstalacion]). Si salió bien, casi nunca llega: Android ya cerró la app para instalarla. */
    internal fun alResultado(c: Context, i: Intent) {
        val v = nueva?.nombre?.let { "la v$it" } ?: "la versión nueva"
        val st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (st) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirmar = (if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    else i.getParcelableExtra(Intent.EXTRA_INTENT)) ?: run { estado = "Android pidió confirmar, pero no mandó su ventana."; pantalla(); return }
                confirmar.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (enPantalla && runCatching { c.startActivity(confirmar) }.isSuccess) {
                    estado = "Confirma en la ventana de Android la instalación de $v."
                } else {
                    estado = "Lista $v: toca el aviso para instalarla (Android pide que lo confirmes)."
                    notificar(c, AVISO_LISTA, "RO Idle: $v lista", "Toca para instalarla: Android pide que lo confirmes.",
                        PendingIntent.getActivity(c, AVISO_LISTA, confirmar, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
                }
                // Mientras espera tu confirmación no se vuelve a pasar sola.
                noAntesDe = System.currentTimeMillis() + 6 * 60 * 60_000L
            }
            PackageInstaller.STATUS_SUCCESS -> estado = "Instalada $v."
            else -> {
                Preferencias.guardarReanudar(c, 0)
                instalandoDesde = 0L
                val mensaje = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                estado = when (st) {
                    PackageInstaller.STATUS_FAILURE_ABORTED -> "Instalación cancelada; cuando quieras, toca «Actualizar»."
                    PackageInstaller.STATUS_FAILURE_BLOCKED -> "Android bloqueó la instalación: permite «Instalar apps desconocidas» para RO Idle (o lo impide una política del teléfono)."
                    PackageInstaller.STATUS_FAILURE_CONFLICT, PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                        "Android no deja instalar $v encima de esta (otra firma u otra versión): bájala a mano desde Releases."
                    PackageInstaller.STATUS_FAILURE_STORAGE -> "No hay espacio para instalar $v: libera espacio y toca «Actualizar»."
                    PackageInstaller.STATUS_FAILURE_INVALID -> { bajado?.delete(); bajado = null; "Lo bajado no sirvió; la bajo de nuevo en el próximo intento." }
                    else -> "No se pudo instalar $v" + (mensaje?.let { " ($it)" } ?: "") + "."
                }
                noAntesDe = System.currentTimeMillis() + 6 * 60 * 60_000L
                Registro.anotar("Actualización: $estado")
            }
        }
        pantalla()
    }

    /**
     * Cada minuto desde el servicio de caza: busca cada 3 h y, con «Actualizar sola» y la versión ya bajada, la instala en un momento
     * tranquilo: [tranquilo] (nadie comprando, en la forja, en una praça, encajando ni viajando), sin la app a la vista ni el juego
     * abierto a mano o en «Ver en vivo» (la app se cerraría en tus manos).
     */
    fun alReloj(c: Context, tranquilo: Boolean) {
        buscar(c)
        val v = nueva ?: return
        if (bajado == null || !Preferencias.actualizarSola(c) || System.currentTimeMillis() < noAntesDe) return
        if (!tranquilo || enPantalla || pantallasVisibles > 0 || JuegoActivity.hayAbiertas() || EnVivoActivity.hayAbierta()) return
        if (v.numero <= instalada(c)) return
        instalar(c, aMano = false)
    }

    /** Al dejar la app (sin el bot conectado no hay nada que interrumpir): si la versión nueva ya está bajada, se instala sola. */
    fun alSalir(c: Context) {
        if (!Registro.activo && pantallasVisibles <= 0) alReloj(c, tranquilo = true)
    }

    /**
     * Android avisa que ya está la versión nueva (MY_PACKAGE_REPLACED, [AlActualizarse]). Si la instaló la app con el bot conectado, se
     * vuelve a conectar como estaba (con la principal, o solo con los acompañantes si el líder iba en el navegador).
     */
    internal fun alActualizarse(c: Context) {
        File(c.cacheDir, "actualizacion").deleteRecursively()
        val (numero, en) = Preferencias.reanudar(c)
        Preferencias.guardarReanudar(c, 0)
        val version = nombreInstalada(c)
        Registro.anotar("Actualización: ya está la v$version.")
        var conectada = false
        if (numero > 0 && instalada(c) >= numero && System.currentTimeMillis() - en < 6 * 60 * 60_000L && !Registro.activo) {
            val i = Intent(c, ServicioCaza::class.java)
            Preferencias.modoExterno(c)?.let { (lider, ranuras) ->
                i.setAction(ServicioCaza.ACCION_ACOMPANANTE).putExtra("ranuras", ranuras.toIntArray()).putExtra("lider", lider)
            }
            Registro.activo = true
            conectada = try { c.startForegroundService(i); true } catch (e: Exception) {
                Registro.activo = false
                Registro.anotar("Actualización: no pude volver a conectar (${e.javaClass.simpleName}); toca «Conectar».")
                false
            }
        }
        notificar(c, AVISO_HECHA, "RO Idle se actualizó a la v$version", if (conectada) "Se volvió a conectar sola." else "Toca para abrirla.",
            PendingIntent.getActivity(c, AVISO_HECHA, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
    }

    private fun notificar(c: Context, id: Int, titulo: String, texto: String, toque: PendingIntent) {
        val g = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (g.getNotificationChannel(CANAL) == null) g.createNotificationChannel(NotificationChannel(CANAL, "Actualizaciones de la app", NotificationManager.IMPORTANCE_DEFAULT))
        val n = Notification.Builder(c, CANAL).setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(titulo).setContentText(texto)
            .setStyle(Notification.BigTextStyle().bigText(texto)).setAutoCancel(true).setContentIntent(toque).build()
        try { g.notify(id, n) } catch (e: SecurityException) { Registro.anotar("Sin permiso de notificaciones: «$titulo» no se mostró.") }
    }

    private fun pantalla() = Registro.avisarPantalla()
}

/** Lo que contesta Android al instalar la versión nueva (v1.204). */
class ResultadoDeInstalacion : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) = Actualizador.alResultado(c, i)
}

/** Android avisa que la app ya está en su versión nueva (v1.204): si estaba conectada, se vuelve a conectar. */
class AlActualizarse : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_MY_PACKAGE_REPLACED) Actualizador.alActualizarse(c)
    }
}
