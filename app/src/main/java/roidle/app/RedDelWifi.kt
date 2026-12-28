package roidle.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.SystemClock
import roidle.nucleo.RedDelEquipo
import roidle.nucleo.RedLocal
import java.io.IOException
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.Socket

/**
 * El wifi del celular, para encontrar al otro teléfono de un grupo en dos (v1.385, [RedLocal]). Las direcciones son las de cualquier equipo
 * ([RedDelEquipo]: el wifi o, si uno le comparte internet al otro, su punto de acceso); de Android hacen falta dos cosas:
 *
 * - Que lo mande por el wifi. Si el wifi no tiene internet (o hay una VPN), Android saca todo por los datos y el otro teléfono no se entera.
 * - Que le deje pasar lo que va a todos los del wifi mientras lo busca: con la pantalla apagada muchos celulares lo descartan para ahorrar batería.
 *
 * Nada de esto pide permiso al usar la app (son permisos normales). Si algún día la app apunta a Android 17 o más, para hablar con la red de la casa hará
 * falta pedir el suyo.
 */
class RedDelWifi(contexto: Context) : RedLocal {
    private val app = contexto.applicationContext
    private val redes: ConnectivityManager? get() = app.getSystemService(ConnectivityManager::class.java)
    private val candado: WifiManager.MulticastLock? by lazy {
        try {
            app.getSystemService(WifiManager::class.java)?.createMulticastLock("RO Idle: el otro teléfono")?.apply { setReferenceCounted(false) }
        } catch (e: RuntimeException) { null }
    }

    override fun difusion(): List<InetAddress> = RedDelEquipo.difusion()
    override fun vecinas(): List<InetAddress> = RedDelEquipo.vecinas()

    override fun preparar(s: DatagramSocket) { porElWifi { it.bindSocket(s) } }
    override fun preparar(s: Socket) { porElWifi { it.bindSocket(s) } }

    override fun buscando(si: Boolean) {
        try { candado?.let { if (si != it.isHeld) if (si) it.acquire() else it.release() } } catch (_: RuntimeException) {}
    }

    /** Si una VPN no deja salirse de ella (o el wifi se fue justo ahora), sigue como va todo lo demás. */
    private fun porElWifi(hace: (Network) -> Unit) { try { wifiAparte()?.let(hace) } catch (_: IOException) {} catch (_: RuntimeException) {} }

    /** El wifi, si el celular no manda ya todo por ahí; null: no hace falta (o no está en uno). */
    internal fun wifiAparte(): Network? {
        val r = redes ?: return null
        val deSiempre = r.activeNetwork
        if (deSiempre != null && esWifi(r, deSiempre)) return null
        @Suppress("DEPRECATION") return r.allNetworks.firstOrNull { it != deSiempre && esWifi(r, it) }
    }

    private fun esWifi(r: ConnectivityManager, n: Network): Boolean =
        r.getNetworkCapabilities(n)?.let { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && !it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) } == true
}

/**
 * La VPN del celular, si hay una encendida y lleva lo de esta app (v1.394, [roidle.nucleo.RedPrivada]): con una como Tailscale en los dos teléfonos, se encuentran
 * aunque no estén en el mismo wifi. Aquí solo se mira qué dirección le da a este; no se enciende ni se cambia nada, y no pide permiso.
 */
class VpnDelCelular(contexto: Context) {
    private val app = contexto.applicationContext
    private class Leido(val en: Long, val direcciones: List<InetAddress>)
    @Volatile private var leido: Leido? = null

    /** Las que le da a este teléfono; vacío sin VPN, o si la VPN deja afuera a la app. Lo miran la pantalla y la caza cada segundo: se recuerda [RECUERDA_MS]. */
    fun direcciones(): List<InetAddress> {
        val ahora = SystemClock.elapsedRealtime()
        leido?.takeIf { ahora - it.en in 0 until RECUERDA_MS }?.let { return it.direcciones }
        return leer().also { leido = Leido(ahora, it) }
    }

    /** Con una VPN que lleve lo de la app, Android la da como su red de siempre, aunque por ella no salga todo lo de internet. */
    internal fun leer(): List<InetAddress> = try {
        val r = app.getSystemService(ConnectivityManager::class.java)
        r?.activeNetwork?.takeIf { r.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
            ?.let { r.getLinkProperties(it) }?.linkAddresses.orEmpty().map { it.address }.filterIsInstance<Inet4Address>()
    } catch (_: RuntimeException) { emptyList() }

    private companion object { const val RECUERDA_MS = 3_000L }
}
