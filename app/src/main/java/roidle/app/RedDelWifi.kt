package roidle.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import roidle.nucleo.RedDelEquipo
import roidle.nucleo.RedLocal
import java.io.IOException
import java.net.DatagramSocket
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
