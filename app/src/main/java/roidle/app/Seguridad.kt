package roidle.app

import android.content.Context
import android.content.pm.ApplicationInfo
import org.json.JSONArray
import org.json.JSONObject
import roidle.app.ui.AlertaVista
import roidle.app.ui.SeguridadVista
import roidle.nucleo.AlertasDeCuenta
import roidle.nucleo.Evento
import roidle.nucleo.LlaveDeGitHub
import roidle.nucleo.TipoDeAlerta
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * La seguridad de tus cuentas y de la app, del lado del teléfono (v1.267). Lo que el juego dijo de una cuenta (alguien entró con ella
 * desde otro lugar, la contraseña ya no sirve, la bloqueó o la suspendió, un administrador la desconectó) queda en Ajustes › Seguridad
 * (las últimas [MAX]) y se avisa en el teléfono: lo mismo de la misma cuenta, como mucho cada 6 h. Ajustes › Seguridad también dice si
 * las cuentas están cifradas, si la app instalada se puede depurar y qué puede hacer la llave de GitHub.
 */
object Seguridad {
    private const val ARCHIVO = "seguridad"
    const val MAX = 20
    /** Lo mismo de la misma cuenta no se vuelve a avisar en el teléfono antes de esto (queda en la lista igual). */
    const val CADA = 6 * 60 * 60_000L

    data class Alerta(val cuando: Long, val tipo: TipoDeAlerta, val quien: String, val codigo: Int, val hasta: String = "")

    @Volatile private var leidas: List<Alerta>? = null
    /** La llave de GitHub ya leída (abrir lo cifrado cuesta y Ajustes se repinta seguido). null: todavía no se leyó. */
    @Volatile private var llaveLeida: LlaveLeida? = null
    /** [estado] null: no hay llave. */
    private class LlaveLeida(val estado: LlaveDeGitHub.Estado?)

    private fun prefs(c: Context) = (c.applicationContext ?: c).getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    /** Lo que dijo el juego de tus cuentas, lo último primero. */
    @Synchronized
    fun alertas(c: Context): List<Alerta> = leidas ?: leer(prefs(c).getString("alertas", null)).also { leidas = it }

    /**
     * Anota la alerta [e] de [quien] (el personaje, o el usuario tapado si todavía no se sabe). Devuelve el título y el texto del aviso para
     * el teléfono, o null si lo mismo de [quien] ya se avisó hace menos de 6 h.
     */
    @Synchronized
    fun anotar(c: Context, e: Evento.AlertaDeCuenta, quien: String, ahora: Long = System.currentTimeMillis()): Pair<String, String>? {
        val lista = (listOf(Alerta(ahora, e.tipo, quien, e.codigo, e.hasta)) + alertas(c)).take(MAX)
        leidas = lista
        val p = prefs(c)
        val clave = "avisada:${e.tipo.name}:${quien.trim().lowercase()}"
        val antes = p.getLong(clave, 0L)
        val avisar = ahora - antes >= CADA || ahora < antes
        val ed = p.edit().putString("alertas", escribir(lista))
        if (avisar) ed.putLong(clave, ahora)
        ed.apply()
        Registro.seguridad = resumen(c)
        return if (avisar) AlertasDeCuenta.titulo(e.tipo, quien) to AlertasDeCuenta.consejo(e.tipo, e.hasta) else null
    }

    /** «Borrar la lista» (ya lo viste). Los avisos no vuelven a sonar antes de tiempo por eso. */
    @Synchronized
    fun borrar(c: Context) {
        leidas = emptyList()
        prefs(c).edit().remove("alertas").apply()
        Registro.seguridad = resumen(c)
    }

    // ── La llave de GitHub ──────────────────────────────────────────────────────────────────────

    /**
     * Lo que GitHub dijo de la llave al buscar versiones ([Actualizador]): sus permisos (la cabecera `X-OAuth-Scopes`, que solo traen las
     * clásicas y las de OAuth) y cuándo vence (`github-authentication-token-expiration`). Se guarda con la huella de la llave (no la llave).
     */
    fun llaveRevisada(c: Context, llave: String, scopes: String?, vence: String?) {
        prefs(c).edit().putString("llave_huella", huella(llave)).putString("llave_scopes", scopes.orEmpty())
            .putString("llave_vence", vence.orEmpty()).apply()
        llaveLeida = null
    }

    /** Se guardó otra llave: se vuelve a leer. */
    fun olvidarLlave() { llaveLeida = null }

    private fun llave(c: Context): LlaveDeGitHub.Estado? {
        llaveLeida?.let { return it.estado }
        val l = Credenciales.llaveGitHub(c)
        val p = prefs(c)
        val e = if (l.isBlank()) null else {
            val revisada = p.getString("llave_huella", null) == huella(l)
            LlaveDeGitHub.estado(l, if (revisada) p.getString("llave_scopes", null) else null, if (revisada) p.getString("llave_vence", null) else null, revisada)
        }
        llaveLeida = LlaveLeida(e)
        return e
    }

    private fun huella(llave: String): String =
        MessageDigest.getInstance("SHA-256").digest(llave.trim().toByteArray()).take(8).joinToString("") { "%02x".format(it) }

    // ── Lo que se ve ────────────────────────────────────────────────────────────────────────────

    /** La app instalada se puede depurar (una compilación de prueba): con un cable, cualquiera lee sus datos, las cuentas incluidas. */
    fun depurable(c: Context): Boolean = (c.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    /** Ajustes › Seguridad. */
    fun vista(c: Context): SeguridadVista {
        val llave = llave(c)
        val hora = SimpleDateFormat("dd/MM HH:mm", Locale.US)
        return SeguridadVista(
            cifradas = Credenciales.cifradas(c),
            depurable = depurable(c),
            llave = llave?.texto(),
            llaveConAviso = llave?.conAviso == true,
            alertas = alertas(c).map {
                AlertaVista(AlertasDeCuenta.titulo(it.tipo, it.quien), AlertasDeCuenta.consejo(it.tipo, it.hasta), hora.format(Date(it.cuando)), it.tipo.grave)
            },
        ).also { Registro.seguridad = resumen(c, it) }
    }

    /** La línea del informe: «Seguridad: cuentas cifradas · app final · llave fine-grained (vence el …) · nada raro del juego». */
    private fun resumen(c: Context, v: SeguridadVista? = null): String {
        val cifradas = v?.cifradas ?: Credenciales.cifradas(c)
        val depurable = v?.depurable ?: depurable(c)
        val llave = llave(c)
        val lista = alertas(c)
        val hora = SimpleDateFormat("dd/MM HH:mm", Locale.US)
        val partes = listOf(
            if (cifradas) "cuentas cifradas" else "CUENTAS SIN CIFRAR (falla el almacén de llaves)",
            if (depurable) "app de prueba (depurable)" else "app final",
            when {
                llave == null -> "sin llave de GitHub"
                else -> "llave " + when (llave.tipo) {
                    LlaveDeGitHub.Tipo.FINA -> "fine-grained"
                    LlaveDeGitHub.Tipo.CLASICA -> "clásica (puede cambiar todos tus repositorios)"
                    LlaveDeGitHub.Tipo.OAUTH -> "OAuth"
                    LlaveDeGitHub.Tipo.DE_APP -> "de app"
                    LlaveDeGitHub.Tipo.OTRA -> "de otro tipo"
                } + (llave.vence?.let { " (vence el $it)" } ?: if (llave.revisada) " (no vence)" else "")
            },
            if (lista.isEmpty()) "nada raro del juego"
            else "${lista.size} alerta(s), la última: ${AlertasDeCuenta.titulo(lista[0].tipo, lista[0].quien)} (${hora.format(Date(lista[0].cuando))})",
        )
        return "Seguridad: " + partes.joinToString(" · ")
    }

    // ── El archivo ──────────────────────────────────────────────────────────────────────────────

    internal fun leer(texto: String?): List<Alerta> = try {
        val a = JSONArray(texto ?: return emptyList())
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val tipo = TipoDeAlerta.entries.firstOrNull { it.name == o.optString("tipo") } ?: return@mapNotNull null
            Alerta(o.optLong("cuando"), tipo, o.optString("quien"), o.optInt("codigo"), o.optString("hasta"))
        }.take(MAX)
    } catch (e: Exception) { emptyList() }

    internal fun escribir(lista: List<Alerta>): String = JSONArray().apply {
        for (a in lista) put(JSONObject().put("cuando", a.cuando).put("tipo", a.tipo.name).put("quien", a.quien).put("codigo", a.codigo).put("hasta", a.hasta))
    }.toString()

    /** Para las pruebas: olvida lo leído (el archivo queda). */
    internal fun olvidar() { leidas = null; llaveLeida = null }
}
