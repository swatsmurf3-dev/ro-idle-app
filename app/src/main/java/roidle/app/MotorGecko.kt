package roidle.app

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension

/**
 * Punto único de acceso al motor Gecko integrado en RO Idle.
 *
 * El runtime vive mientras vive el proceso; cada pantalla conserva su propia sesión y navegación.
 * Las sesiones del mismo runtime pueden compartir cookies y almacenamiento del perfil Gecko.
 */
internal object MotorGecko {
    private const val EXTENSION_ID = "roidle-bridge@local"
    private const val EXTENSION_URI = "resource://android/assets/roidle-bridge/"
    private const val NATIVE_APP = "roidle.bridge"

    @Volatile private var runtime: GeckoRuntime? = null

    fun runtime(context: Context): GeckoRuntime =
        runtime ?: synchronized(this) {
            runtime ?: GeckoRuntime.create(context.applicationContext).also { runtime = it }
        }

    fun nuevaSesion(context: Context): GeckoSession =
        GeckoSession().also { it.open(runtime(context)) }

    /**
     * Instala el puente empaquetado y conecta únicamente esta sesión.
     * El contenido web se considera no confiable: solo se aceptan mensajes JSON
     * de tipo page-ready y se devuelve un acuse sin datos de cuenta.
     */
    fun conectarPuente(
        context: Context,
        session: GeckoSession,
        alAbrirPagina: (String) -> Unit,
        alInstalar: () -> Unit,
        alFallar: (Throwable) -> Unit
    ) {
        runtime(context).webExtensionController
            .ensureBuiltIn(EXTENSION_URI, EXTENSION_ID)
            .accept(
                { extension ->
                    val instalada = extension ?: run {
                        alFallar(IllegalStateException("GeckoView no devolvió la extensión instalada"))
                        return@accept
                    }
                    session.webExtensionController.setMessageDelegate(
                        instalada,
                        object : WebExtension.MessageDelegate {
                            override fun onConnect(port: WebExtension.Port) {
                                // Rechazar puertos que no procedan de una página del juego.
                                val origen = Uri.parse(port.sender.url).host.orEmpty()
                                if (!JuegoActivity.delJuego(origen)) {
                                    port.disconnect()
                                    return
                                }
                                port.setDelegate(object : WebExtension.PortDelegate {
                                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                        val json = message as? JSONObject ?: return
                                        if (json.optString("type") != "page-ready") return
                                        val href = json.optString("href")
                                        val pagina = Uri.parse(href)
                                        val origenPagina = pagina.host.orEmpty()
                                        if (pagina.scheme != "https" ||
                                            !JuegoActivity.delJuego(origenPagina) ||
                                            origenPagina != origen) return
                                        val diagnostico = buildString {
                                            append(href)
                                            append(" · frame=")
                                            append(if (json.optBoolean("topFrame")) "principal" else "marco")
                                            append(" · wrappedJSObject=")
                                            append(json.optBoolean("hasWrappedJSObject"))
                                            append(" · exportFunction=")
                                            append(json.optBoolean("hasExportFunction"))
                                            append(" · cloneInto=")
                                            append(json.optBoolean("hasCloneInto"))
                                        }
                                        alAbrirPagina(diagnostico)
                                        port.postMessage(JSONObject().put("type", "ack"))
                                    }
                                })
                            }
                        },
                        NATIVE_APP
                    )
                    alInstalar()
                },
                { error -> alFallar(error ?: IllegalStateException("GeckoView no pudo instalar la extensión")) }
            )
    }
}
