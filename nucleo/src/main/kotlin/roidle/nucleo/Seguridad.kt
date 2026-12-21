package roidle.nucleo

import java.net.URI
import java.security.SecureRandom
import kotlin.random.Random
import kotlin.random.asKotlinRandom

// La seguridad de la app y de tus cuentas (v1.267): lo que tiene que ser secreto sale de un azar que no se adivina, la contraseña solo viaja
// al juego por una conexión cifrada, y lo que el juego dice de tus cuentas (otro entró, la contraseña cambió, la bloqueó) se anota y se
// avisa. Nada de esto cambia cómo se ve la app ante el juego.

/**
 * El azar de lo que tiene que ser secreto: el criptográfico del sistema. Antes las contraseñas de las cuentas nuevas salían del mismo
 * generador común (sembrado con la hora del teléfono) que inventaba el nombre del personaje, que cualquiera ve en el juego.
 */
object AzarSeguro {
    val random: Random = SecureRandom().asKotlinRandom()
}

/**
 * El puente del juego (`socketProxy` de Config.local.js): por ahí viajan el usuario y la contraseña (`CA_LOGIN`, como en la página del
 * juego), así que solo sirve uno cifrado (`wss://`) del dominio del juego. Si la página trajera otro, la contraseña no va ahí.
 */
object PuenteDelJuego {
    const val DOMINIO = "roclassicidle.com.br"

    fun valido(url: String): Boolean {
        val u = try { URI(url.trim()) } catch (e: Exception) { return false }
        if (!u.scheme.equals("wss", ignoreCase = true)) return false
        if (u.rawUserInfo != null || u.rawQuery != null || u.rawFragment != null) return false
        if (u.port != -1 && u.port != 443) return false
        val host = u.host?.lowercase()?.trimEnd('.') ?: return false
        return host == DOMINIO || host.endsWith(".$DOMINIO")
    }
}

/** Lo que el juego dijo de una cuenta y que el jugador tiene que saber: puede ser que otro la use o que el juego la haya frenado. */
enum class TipoDeAlerta(val grave: Boolean) {
    /** Alguien entró con la cuenta desde otro lugar (el juego sacó a la app, código 2). */
    OTRO_LUGAR(true),
    /** La contraseña guardada ya no sirve (código 1). */
    CONTRASENA(true),
    /** El juego bloqueó la cuenta (códigos 4 y 9). */
    BLOQUEADA(true),
    /**
     * El juego la suspendió por un tiempo (el código 6 del RO de siempre). En este juego el 6 es el mantenimiento (v1.311): ya no se avisa; queda
     * para las alertas que se guardaron antes.
     */
    SUSPENDIDA(true),
    /** Un administrador del juego desconectó al personaje (código 15). */
    ADMINISTRADOR(false),
}

object AlertasDeCuenta {
    /**
     * El rechazo de la entrada que es una alerta (null: los demás, como el servidor lleno, en mantenimiento o la versión vieja). El 6 no (v1.311):
     * en este juego es el mantenimiento, y su cliente lo dice así («O servidor está em manutenção»), no como una suspensión.
     */
    fun deRechazo(codigo: Int): TipoDeAlerta? = when (codigo) {
        1 -> TipoDeAlerta.CONTRASENA
        4, 9 -> TipoDeAlerta.BLOQUEADA
        else -> null
    }

    /** La expulsión que es una alerta (null: las pasajeras, como el servidor saturado o la cuenta que seguía conectada). */
    fun deExpulsion(codigo: Int): TipoDeAlerta? = when (codigo) {
        2 -> TipoDeAlerta.OTRO_LUGAR
        15 -> TipoDeAlerta.ADMINISTRADOR
        else -> null
    }

    /** El título del aviso, con [quien] (el personaje o la cuenta). */
    fun titulo(t: TipoDeAlerta, quien: String): String = when (t) {
        TipoDeAlerta.OTRO_LUGAR -> "Alguien entró con $quien desde otro lugar"
        TipoDeAlerta.CONTRASENA -> "La contraseña de $quien ya no sirve"
        TipoDeAlerta.BLOQUEADA -> "El juego bloqueó la cuenta de $quien"
        TipoDeAlerta.SUSPENDIDA -> "El juego suspendió la cuenta de $quien"
        TipoDeAlerta.ADMINISTRADOR -> "Un administrador del juego desconectó a $quien"
    }

    /** Qué hizo la app y qué conviene hacer. [hasta]: la fecha que manda el juego con la suspensión ("" si no la manda). */
    fun consejo(t: TipoDeAlerta, hasta: String = ""): String = when (t) {
        TipoDeAlerta.OTRO_LUGAR -> "Si fuiste tú (en el navegador o en otro teléfono), está bien: la app la deja a mano hasta «Volver al " +
            "automático». Si no fuiste tú, cambia la contraseña ya en la página del juego («Olvidé mi contraseña» llega a tu correo)."
        TipoDeAlerta.CONTRASENA -> "El juego la rechazó y la app no vuelve a probar. Si la cambiaste tú, escribe la nueva en Cuentas. Si no " +
            "fuiste tú, alguien pudo tomar la cuenta: recupérala con «Olvidé mi contraseña» en la página del juego."
        TipoDeAlerta.BLOQUEADA -> "La app no vuelve a intentar con esa cuenta. Si crees que es un error, escribe al soporte del juego."
        TipoDeAlerta.SUSPENDIDA -> (if (hasta.isNotBlank()) "Hasta el $hasta. " else "") +
            "La app no vuelve a intentar con esa cuenta. Si crees que es un error, escribe al soporte del juego."
        TipoDeAlerta.ADMINISTRADOR -> "La app no la vuelve a conectar sola: cuando quieras seguir, toca «Conectar»."
    }
}

/** Lo que se anota en el registro, que se copia y se pega en el chat: el usuario de una cuenta, tapado en el medio. */
object Tapar {
    fun usuario(u: String): String {
        val t = u.trim()
        return when {
            t.isEmpty() -> "la cuenta"
            t.length <= 4 -> t.take(1) + "•••"
            else -> t.take(2) + "•••" + t.takeLast(2)
        }
    }
}

/**
 * La llave de GitHub con que la app lee sus versiones nuevas (v1.204). Basta una «fine-grained» de solo este repositorio con
 * «Contents: Read-only». Una clásica que lee repositorios privados necesita el permiso «repo», que también deja cambiarlos (y todos los
 * demás repositorios de la persona): si se la llevaran del teléfono, servirían para mucho más que leer versiones.
 */
object LlaveDeGitHub {
    enum class Tipo { FINA, CLASICA, OAUTH, DE_APP, OTRA }

    fun tipo(llave: String): Tipo {
        val l = llave.trim()
        return when {
            l.startsWith("github_pat_") -> Tipo.FINA
            l.startsWith("ghp_") -> Tipo.CLASICA
            l.startsWith("gho_") -> Tipo.OAUTH
            l.startsWith("ghu_") || l.startsWith("ghs_") -> Tipo.DE_APP
            else -> Tipo.OTRA
        }
    }

    /**
     * De [scopes] (la cabecera `X-OAuth-Scopes` que GitHub manda con las llaves clásicas y las de OAuth), los que dejan escribir, borrar
     * o administrar. Los de solo lectura no cuentan.
     */
    fun permisosDeMas(scopes: String?): List<String> = scopes.orEmpty().split(',').map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("read:") && it != "user:email" }

    /** Lo que se sabe de la llave guardada: su tipo, sus permisos de más (si GitHub los dijo) y cuándo vence. */
    data class Estado(val tipo: Tipo, val deMas: List<String>, val vence: String?, val revisada: Boolean) {
        /** Para mostrarla con un aviso: puede más de lo que la app necesita, o no vence nunca. */
        val conAviso: Boolean get() = tipo == Tipo.CLASICA || tipo == Tipo.OAUTH || deMas.isNotEmpty() || (revisada && vence == null)

        fun texto(): String {
            val base = when (tipo) {
                Tipo.FINA -> "De un solo repositorio (fine-grained)"
                Tipo.CLASICA -> "Clásica" + (if (deMas.isNotEmpty()) " con «${deMas.joinToString("», «")}»" else "") +
                    ": deja leer y cambiar todos tus repositorios. Crea una fine-grained (solo este, «Contents: Read-only»), ponla aquí y borra " +
                    "la clásica en GitHub"
                Tipo.OAUTH -> "De una sesión de GitHub (OAuth)" + (if (deMas.isNotEmpty()) " con «${deMas.joinToString("», «")}»" else "") +
                    ": puede más de lo que la app necesita. Mejor una fine-grained de solo este repositorio"
                Tipo.DE_APP -> "De una app de GitHub"
                Tipo.OTRA -> "De un tipo que la app no reconoce"
            }
            val vencimiento = when {
                !revisada -> " · se revisa la próxima vez que busque versiones"
                vence != null -> " · vence el $vence"
                tipo == Tipo.FINA -> " · no vence nunca: si el teléfono se pierde, sirve para siempre. Al crear la próxima, ponle vencimiento"
                else -> ""
            }
            return base + vencimiento + "."
        }
    }

    /** [vence]: la cabecera `github-authentication-token-expiration` ("2027-03-01 12:00:00 UTC"), solo con la fecha. */
    fun estado(llave: String, scopes: String?, vence: String?, revisada: Boolean): Estado =
        Estado(tipo(llave), permisosDeMas(scopes), vence?.trim()?.takeIf { it.isNotEmpty() }?.substringBefore(' '), revisada)
}
