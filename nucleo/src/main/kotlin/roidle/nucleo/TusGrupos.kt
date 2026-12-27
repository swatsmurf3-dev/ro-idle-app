package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * Tus cuentas y tus grupos (v1.292; Angel: «No trates a la primer cuenta como cuenta principal. Se deberá poder hacer más de un grupo, por si
 * decido ir en 2 grupos diferentes y poder seleccionar a qué grupo pertenece cada uno»).
 *
 * Todas las cuentas guardadas (hasta [CUENTAS], cada una en su lugar, del 0 al 5) son iguales: cada una juega en un grupo (del 1 al [GRUPOS]),
 * [SOLA] (elige su mapa, hace sus misiones y va sola a la tienda) o no se conecta ([APAGADA]). Cada grupo tiene su nombre, su líder (cualquiera
 * de sus cuentas; sin elegir, la primera) y sus reglas: la EXP en partes iguales y el botín en bolsa común. Un grupo se arma en el juego con 2
 * cuentas o más; con una sola, esa cuenta juega sola hasta que le agregues otra.
 *
 * La app lleva por dentro una de las cuentas con el autopiloto completo (el que elige el mapa, las pociones y las habilidades de su grupo y lleva
 * las misiones del grupo por turnos): la [conductora]. Es el líder del primer grupo armado y, sin grupos, la primera cuenta que se conecta. No es
 * «la principal»: la elige la app con lo que decides tú y cambia sola cuando cambias el líder o los grupos. Los demás grupos los lleva su líder
 * (elige el mapa del grupo con lo que rinde cada uno, [CazaEnGrupo]) y las cuentas solas, cada una lo suyo ([MapaPropio]).
 *
 * Desde la v1.385 un grupo puede ir repartido en dos teléfonos ([OtroTelefono]): cada uno conecta sus cuentas y en el juego van todas en el mismo.
 */
object TusGrupos {
    /** Cuántas cuentas se guardan: la app conecta hasta 6 a la vez. */
    const val CUENTAS = 6
    /** Cuántos grupos se pueden armar a la vez (con 6 cuentas, 3 de a 2). */
    const val GRUPOS = 3
    /** La cuenta no se conecta (queda guardada). */
    const val APAGADA = 0
    /** La cuenta juega sola: su mapa, sus misiones, su tienda. */
    const val SOLA = -1

    /**
     * Un grupo en dos teléfonos (v1.385; Angel: «poder conectar un grupo en 2 teléfonos diferente, añadiendo el nombre del grupo y su contraseña
     * etc, para poder usar 2 cuentas en uno y otras 2 en otro en un solo grupo, y mi cel no sufra tanto»). En los dos se pone el mismo nombre y la
     * misma contraseña, que son los del grupo en el juego, y en cada uno, quién lo lleva.
     */
    enum class OtroTelefono(val clave: String) {
        /** Todas sus cuentas van en este teléfono (lo de siempre). */
        NO(""),
        /** Lo lleva este: su líder es una de las cuentas de aquí, y las del otro teléfono entran con el nombre y la contraseña. */
        LLEVA("lleva"),
        /** Lo lleva el otro: las cuentas de aquí entran a su grupo con el nombre y la contraseña, y siguen a su líder. */
        SE_UNE("une");

        companion object { fun de(clave: String?): OtroTelefono = entries.firstOrNull { it.clave == clave?.trim().orEmpty() } ?: NO }
    }

    /**
     * Un grupo: [numero] del 1 al [GRUPOS]; [nombre], el que ven los demás jugadores en la lista de grupos del juego (vacío = el de su líder,
     * como la ventana «Criar grupo»; [NombreDelGrupo]); [lider], el lugar de la cuenta que lo lleva (−1 o una que no está en el grupo = la
     * primera de sus cuentas); [expRepartida] y [botinComun], las reglas que el líder le pide al juego. [creado] (v1.301): lo creaste o tuvo
     * cuentas; sigue en Cuentas y grupos aunque se quede sin ninguna, hasta que lo quites ([Reparto.sinGrupo]). Antes un grupo solo existía
     * mientras tenía cuentas: no se podía crear ni ponerle nombre antes de mover una ahí. [otroTelefono] y [contrasena] (v1.385): si va repartido
     * en dos teléfonos, quién lo lleva y la contraseña del grupo en el juego ([ContrasenaDelGrupo]).
     */
    data class Grupo(val numero: Int, val nombre: String = "", val lider: Int = -1, val expRepartida: Boolean = true, val botinComun: Boolean = true,
                     val creado: Boolean = false, val otroTelefono: OtroTelefono = OtroTelefono.NO, val contrasena: String = "") {
        /** Si va repartido en dos teléfonos (v1.385): lo elegiste y tiene nombre y contraseña (sin ellos, el otro no lo encuentra). */
        val enDosTelefonos: Boolean get() = otroTelefono != OtroTelefono.NO && nombre.isNotBlank() && contrasena.isNotBlank()
        /** Si lo lleva el otro teléfono (v1.385): las cuentas de aquí siguen a su líder. */
        val loLlevaElOtro: Boolean get() = enDosTelefonos && otroTelefono == OtroTelefono.SE_UNE
        /** Lo que se pone en el otro teléfono para que se una ([CodigoDelGrupo]); null si no va en dos. */
        val codigo: String? get() = if (enDosTelefonos) CodigoDelGrupo.de(nombre, contrasena) else null

        /** Sin la contraseña a la vista (el registro y los avisos nunca la muestran). */
        override fun toString(): String = "Grupo($numero, «$nombre», lider=$lider, exp=$expRepartida, botin=$botinComun, creado=$creado, otroTelefono=$otroTelefono)"
    }

    /**
     * Dónde juega cada cuenta: [lugares] por lugar de cuenta (del 0 al 5): [APAGADA], [SOLA] o el número de su grupo. [grupos], uno por número.
     * Lo que no se entiende (un número de grupo que no existe) cuenta como [SOLA].
     */
    data class Reparto(val lugares: List<Int> = List(CUENTAS) { 1 }, val grupos: List<Grupo> = (1..GRUPOS).map { Grupo(it) }) {
        /** Dónde juega la cuenta [cuenta]. */
        fun lugar(cuenta: Int): Int = lugares.getOrNull(cuenta)?.takeIf { it == APAGADA || it == SOLA || it in 1..GRUPOS } ?: SOLA

        /** El grupo [n] (con lo de siempre si no se guardó). */
        fun grupo(n: Int): Grupo = grupos.firstOrNull { it.numero == n } ?: Grupo(n)

        /** Otro grupo que ya elegiste llevar en dos teléfonos (v1.385), si no es [n]: se puede con uno a la vez. Null si ninguno. */
        fun otroEnDosTelefonos(n: Int): Int? = grupos.firstOrNull { it.numero != n && it.otroTelefono != OtroTelefono.NO }?.numero

        /** Las cuentas del grupo [n] entre [cuentas] (las guardadas), en orden. */
        fun miembros(n: Int, cuentas: Collection<Int>): List<Int> = cuentas.distinct().sorted().filter { lugar(it) == n }

        /** El líder del grupo [n]: el elegido si está en el grupo; si no, su primera cuenta. Null sin cuentas. */
        fun lider(n: Int, cuentas: Collection<Int>): Int? {
            val m = miembros(n, cuentas)
            return grupo(n).lider.takeIf { it in m } ?: m.firstOrNull()
        }

        /** Si el grupo [n] se arma en el juego: con 2 cuentas o más; repartido en dos teléfonos (v1.385), con 1 aquí alcanza. */
        fun armado(n: Int, cuentas: Collection<Int>): Boolean = miembros(n, cuentas).size >= (if (grupo(n).enDosTelefonos) 1 else 2)

        /** Los grupos que se arman, en orden. */
        fun armados(cuentas: Collection<Int>): List<Int> = (1..GRUPOS).filter { armado(it, cuentas) }

        /** Las cuentas que se conectan: las guardadas que no están apagadas. */
        fun conectan(cuentas: Collection<Int>): List<Int> = cuentas.distinct().sorted().filter { lugar(it) != APAGADA }

        /**
         * Con [cuenta] en [lugar]. Si era el líder elegido de su grupo y se va, el grupo vuelve a su primera cuenta. El grupo de donde sale y el
         * de adonde va quedan [Grupo.creado] (v1.301): siguen en Cuentas y grupos aunque se queden sin cuentas.
         */
        fun conLugar(cuenta: Int, lugar: Int): Reparto {
            if (cuenta !in 0 until CUENTAS) return this
            val nuevo = if (lugar == APAGADA || lugar == SOLA || lugar in 1..GRUPOS) lugar else SOLA
            val antes = lugar(cuenta)
            val l = completos().toMutableList().also { it[cuenta] = nuevo }
            val gs = todos().map { g ->
                val sinLider = if (g.numero == antes && g.lider == cuenta && nuevo != antes) g.copy(lider = -1) else g
                if (g.numero == antes || g.numero == nuevo) sinLider.copy(creado = true) else sinLider
            }
            return Reparto(l, gs)
        }

        /** Si el grupo [n] está en Cuentas y grupos (v1.301): lo creaste, tuvo cuentas o tiene alguna de [cuentas]. */
        fun existe(n: Int, cuentas: Collection<Int>): Boolean = n in 1..GRUPOS && (grupo(n).creado || miembros(n, cuentas).isNotEmpty())

        /** Los grupos que están en Cuentas y grupos, en orden (v1.301). */
        fun existentes(cuentas: Collection<Int>): List<Int> = (1..GRUPOS).filter { existe(it, cuentas) }

        /** El número que lleva el próximo grupo que crees (v1.301): el primero libre; null si ya están los [GRUPOS]. */
        fun paraCrear(cuentas: Collection<Int>): Int? = (1..GRUPOS).firstOrNull { !existe(it, cuentas) }

        /**
         * El grupo [n] como quedó en su hoja (v1.301, Cuentas y grupos › Crear grupo o Editar): su [nombre], sus cuentas ([miembros], de las
         * guardadas [cuentas]; las que estaban y ya no, juegan solas; las que vienen de otro grupo salen de él), su [lider] (si no es una de
         * ellas, la primera) y sus reglas. Todo de una vez: la app se acomoda (o reconecta) una sola vez. Si va en dos teléfonos
         * ([otroTelefono], [contrasena]; v1.385), como quedó en la hoja o, sin decirlo, como estaba; con otro grupo que ya va en dos, no. Las que
         * salen de uno en dos teléfonos no se conectan aquí: van en el otro, y el juego deja una sola conexión por cuenta. El que dejas de unir al
         * de otro teléfono queda sin nombre: ese es el del otro, que en el juego sigue armado.
         */
        fun conEdicion(n: Int, nombre: String, miembros: Collection<Int>, lider: Int?, expRepartida: Boolean, botinComun: Boolean,
                       cuentas: Collection<Int>, otroTelefono: OtroTelefono = grupo(n).otroTelefono, contrasena: String = grupo(n).contrasena): Reparto {
            if (n !in 1..GRUPOS) return this
            val guardadas = cuentas.filter { it in 0 until CUENTAS }.toSet()
            val dentro = miembros.filter { it in guardadas }.toSet()
            var r = this
            val antes = grupo(n)
            val conOtro = if (otroEnDosTelefonos(n) == null) otroTelefono else OtroTelefono.NO
            // Las que salen juegan solas (o no se conectan, si van en el otro teléfono); las que entran vienen de donde estén (y dejan de ser el líder
            // elegido de su grupo de antes).
            for (c in guardadas.sorted()) {
                val esta = r.lugar(c) == n
                if (esta && c !in dentro) r = r.conLugar(c, if (conOtro == OtroTelefono.NO) SOLA else APAGADA)
                if (!esta && c in dentro) r = r.conLugar(c, n)
            }
            val suNombre = NombreDelGrupo.limpio(nombre).takeIf { conOtro != OtroTelefono.NO || antes.otroTelefono != OtroTelefono.SE_UNE || it != antes.nombre }.orEmpty()
            val g = Grupo(n, suNombre, lider?.takeIf { it in dentro } ?: -1, expRepartida, botinComun, creado = true, otroTelefono = conOtro,
                contrasena = ContrasenaDelGrupo.limpia(contrasena))
            return r.copy(lugares = r.completos(), grupos = r.todos().map { if (it.numero == n) g else it })
        }

        /**
         * En qué grupo de aquí van [miembros] al unirse con un código (v1.385): el que ya va en dos teléfonos, el que más tiene de ellos, uno libre o, sin
         * ninguno, uno sin cuentas. Null si los [GRUPOS] están ocupados con otras.
         */
        fun paraUnirse(miembros: Collection<Int>, cuentas: Collection<Int>): Int? {
            grupos.firstOrNull { it.otroTelefono != OtroTelefono.NO }?.let { return it.numero }
            val suyas = { n: Int -> miembros(n, cuentas).count { it in miembros } }
            return (1..GRUPOS).filter { suyas(it) > 0 }.maxByOrNull { suyas(it) } ?: paraCrear(cuentas) ?: (1..GRUPOS).firstOrNull { miembros(it, cuentas).isEmpty() }
        }

        /**
         * Con [miembros] unidos al grupo del otro teléfono con su [codigo] (v1.385, «Unirme con un código»): su nombre y su contraseña son los del grupo en el
         * juego y lo lleva el otro. Las que estaban en ese grupo de aquí y no van, no se conectan en este teléfono ([conEdicion]). Null si no hay dónde ponerlo.
         */
        fun conCodigo(codigo: CodigoDelGrupo.Leido, miembros: Collection<Int>, cuentas: Collection<Int>): Reparto? {
            val n = paraUnirse(miembros, cuentas) ?: return null
            val g = grupo(n)
            return conEdicion(n, codigo.nombre, miembros, g.lider, g.expRepartida, g.botinComun, cuentas, OtroTelefono.SE_UNE, codigo.contrasena)
        }

        /** Sin el grupo [n] (v1.301, «Quitar grupo»): sus cuentas juegan solas y el número queda libre, sin nombre ni reglas. */
        fun sinGrupo(n: Int): Reparto {
            if (n !in 1..GRUPOS) return this
            val l = completos().map { if (it == n) SOLA else it }
            return Reparto(l, todos().map { if (it.numero == n) Grupo(n) else it })
        }

        /**
         * Sin la cuenta del lugar [cuenta] (v1.311: la quitaste de la app, o su lugar está libre para otra): el lugar queda [SOLA] y ningún grupo la
         * tiene de líder elegido. Antes su lugar seguía en su grupo y de líder: la próxima cuenta que agregabas caía ahí y llevaba el grupo (y la
         * app) sin que la eligieras, y un grupo de antes de la v1.301 que se había quedado sin cuentas volvía a aparecer al agregarla.
         */
        fun sinCuenta(cuenta: Int): Reparto {
            if (cuenta !in 0 until CUENTAS) return this
            val l = completos().toMutableList().also { it[cuenta] = SOLA }
            return Reparto(l, todos().map { g -> if (g.lider == cuenta) g.copy(lider = -1) else g })
        }

        /** Con [cuenta] de líder de su grupo (si está en uno). */
        fun conLider(cuenta: Int): Reparto {
            val n = lugar(cuenta)
            if (n !in 1..GRUPOS) return this
            return copy(lugares = completos(), grupos = todos().map { if (it.numero == n) it.copy(lider = cuenta) else it })
        }

        /** Con el grupo [g] (su nombre y sus reglas) en lugar del de su número. */
        fun conGrupo(g: Grupo): Reparto {
            if (g.numero !in 1..GRUPOS) return this
            val limpio = g.copy(nombre = NombreDelGrupo.limpio(g.nombre), contrasena = ContrasenaDelGrupo.limpia(g.contrasena),
                otroTelefono = if (otroEnDosTelefonos(g.numero) == null) g.otroTelefono else OtroTelefono.NO)
            return copy(lugares = completos(), grupos = todos().map { if (it.numero == g.numero) limpio else it })
        }

        /** Los [CUENTAS] lugares (lo que falta, [SOLA]). */
        fun completos(): List<Int> = (0 until CUENTAS).map { lugar(it) }

        /** Los [GRUPOS] grupos, en orden. */
        fun todos(): List<Grupo> = (1..GRUPOS).map { grupo(it) }
    }

    /** Qué hace una cuenta en la sesión. */
    sealed class Papel {
        /** No se conecta. */
        object Apagada : Papel()
        /** Juega sola (también la que quedó sola en su grupo). */
        object Sola : Papel()
        /**
         * Lleva el grupo [grupo]: lo crea en el juego, invita a los suyos, elige el mapa y lleva sus misiones. En uno que lleva el otro teléfono
         * (v1.385, [Grupo.loLlevaElOtro]) va delante de las de aquí: sigue al líder del otro y lleva el grupo solo mientras ese falta.
         */
        data class Lider(val grupo: Int) : Papel()
        /** Va en el grupo [grupo] y sigue a su líder (la cuenta [lider]). */
        data class Sigue(val grupo: Int, val lider: Int) : Papel()
    }

    /** El papel de [cuenta] con [r], entre las cuentas guardadas [cuentas]. */
    fun papel(r: Reparto, cuenta: Int, cuentas: Collection<Int>): Papel {
        if (cuenta !in cuentas) return Papel.Apagada
        val n = r.lugar(cuenta)
        return when {
            n == APAGADA -> Papel.Apagada
            n == SOLA || !r.armado(n, cuentas) -> Papel.Sola
            else -> {
                val lider = r.lider(n, cuentas) ?: return Papel.Sola
                if (lider == cuenta) Papel.Lider(n) else Papel.Sigue(n, lider)
            }
        }
    }

    /**
     * La cuenta que la app lleva por dentro con el autopiloto completo: el líder del primer grupo armado; sin grupos, la primera que se conecta.
     * Null si no se conecta ninguna. Con un grupo en dos teléfonos (v1.385), el suyo: los turnos con el otro los lleva el autopiloto completo.
     */
    fun conductora(r: Reparto, cuentas: Collection<Int>): Int? {
        val armados = r.armados(cuentas)
        val n = armados.firstOrNull { r.grupo(it).enDosTelefonos } ?: armados.firstOrNull() ?: return r.conectan(cuentas).firstOrNull()
        return r.lider(n, cuentas)
    }

    /** El grupo de la conductora (null: juega sola). */
    fun grupoDeLaConductora(r: Reparto, cuentas: Collection<Int>): Int? =
        conductora(r, cuentas)?.let { c -> r.lugar(c).takeIf { it in 1..GRUPOS && r.armado(it, cuentas) } }

    /**
     * Lo mismo con las cuentas de los lugares [a] y [b] intercambiadas: su lugar de juego y, en cada grupo, el líder elegido. Así la app pone a
     * la conductora en el lugar 0 sin cambiar dónde juega nadie.
     */
    fun intercambiar(r: Reparto, a: Int, b: Int): Reparto {
        if (a == b || a !in 0 until CUENTAS || b !in 0 until CUENTAS) return r
        val l = r.completos().toMutableList()
        val x = l[a]; l[a] = l[b]; l[b] = x
        val gs = r.todos().map { g -> when (g.lider) { a -> g.copy(lider = b); b -> g.copy(lider = a); else -> g } }
        return Reparto(l, gs)
    }

    /**
     * Desde lo de antes de la v1.292 (una principal en el lugar 0 y hasta 5 acompañantes): «Juntos en grupo» pone a todos en el grupo 1, salvo
     * los acompañantes marcados «Por su cuenta» ([porSuCuenta], por lugar), que juegan solos; «Cada uno por su cuenta», a todos solos; «Solo la
     * principal», a la principal sola y a los acompañantes apagados. El líder escrito ([lider], un nombre de personaje) lleva el grupo 1 si es
     * una de tus cuentas ([nombres], por lugar); si no (vacío, o un personaje de fuera de la app), la principal. El nombre del grupo y las reglas
     * pasan al grupo 1.
     */
    fun desdeAntes(activo: Boolean, independientes: Boolean, lider: String, nombres: List<String>, porSuCuenta: List<Boolean>, nombre: String,
                   expRepartida: Boolean, botinComun: Boolean): Reparto {
        val modo = CadaUno.modo(activo, independientes)
        val lugares = (0 until CUENTAS).map { i ->
            when (modo) {
                ModoDeJuego.JUNTOS -> if (i > 0 && porSuCuenta.getOrNull(i) == true) SOLA else 1
                ModoDeJuego.CADA_UNO -> SOLA
                ModoDeJuego.SOLO_PRINCIPAL -> if (i == 0) SOLA else APAGADA
            }
        }
        val l = lider.trim()
        val elegido = if (l.isEmpty()) 0 else nombres.indexOfFirst { it.trim().isNotEmpty() && it.trim().equals(l, ignoreCase = true) }
            .takeIf { it >= 0 && lugares[it] == 1 } ?: 0
        val g1 = Grupo(1, NombreDelGrupo.limpio(nombre), elegido, expRepartida, botinComun)
        return Reparto(lugares, listOf(g1) + (2..GRUPOS).map { Grupo(it) })
    }

    /** El nombre de un grupo para la pantalla: el que elegiste o «Grupo N». */
    fun nombre(r: Reparto, n: Int): String = r.grupo(n).nombre.trim().ifEmpty { "Grupo $n" }

    /** Dónde juega una cuenta, en palabras: «Grupo 1», «Los de Payon», «Sola», «Apagada». */
    fun textoDeLugar(r: Reparto, lugar: Int): String = when (lugar) {
        APAGADA -> "Apagada"
        SOLA -> "Sola"
        else -> nombre(r, lugar)
    }

    /**
     * Lo que hace cada cuenta, en palabras, para su fila en Ajustes › Cuentas y grupos: «Lidera Grupo 1 · elige el mapa», «Grupo 1 · sigue a
     * Arkan», «Juega sola», «En Grupo 2, sola: agrega otra cuenta para armarlo», «No se conecta». [nombres]: el personaje de cada lugar. En un
     * grupo que lleva el otro teléfono (v1.385), «Los Pibes · sigue al otro teléfono».
     */
    fun queHace(r: Reparto, cuenta: Int, cuentas: Collection<Int>, nombres: (Int) -> String): String {
        val n = r.lugar(cuenta)
        val p = papel(r, cuenta, cuentas)
        if ((p is Papel.Lider || p is Papel.Sigue) && r.grupo(n).loLlevaElOtro) return "${nombre(r, n)} · sigue al otro teléfono"
        return when (p) {
            Papel.Apagada -> "No se conecta"
            is Papel.Lider -> "Lidera ${nombre(r, p.grupo)} · elige el mapa"
            is Papel.Sigue -> "${nombre(r, p.grupo)} · sigue a ${nombres(p.lider)}"
            Papel.Sola -> if (n in 1..GRUPOS) "En ${nombre(r, n)}, sola: agrega otra cuenta para armarlo" else "Juega sola: su mapa, sus misiones"
        }
    }

    /** «2 grupos · 1 sola», «1 grupo de 4», «1 grupo en 2 teléfonos» (v1.385), «Cada una sola», «Ninguna se conecta». */
    fun resumen(r: Reparto, cuentas: Collection<Int>): String {
        val armados = r.armados(cuentas)
        val solas = cuentas.count { papel(r, it, cuentas) == Papel.Sola }
        val apagadas = cuentas.count { papel(r, it, cuentas) == Papel.Apagada }
        if (armados.isEmpty()) return when {
            solas == 0 -> "Ninguna se conecta"
            solas == 1 && cuentas.size == 1 -> "Una cuenta, sola"
            else -> (if (solas == 1) "1 sola" else "Cada una sola") + (if (apagadas > 0) " · $apagadas apagada" + (if (apagadas == 1) "" else "s") else "")
        }
        val partes = ArrayList<String>()
        partes += if (armados.size > 1) "${armados.size} grupos"
            else if (r.grupo(armados[0]).enDosTelefonos) "1 grupo en 2 teléfonos (${r.miembros(armados[0], cuentas).size} aquí)"
            else "1 grupo de ${r.miembros(armados[0], cuentas).size}"
        if (solas > 0) partes += "$solas sola" + if (solas == 1) "" else "s"
        if (apagadas > 0) partes += "$apagadas apagada" + if (apagadas == 1) "" else "s"
        return partes.joinToString(" · ")
    }

    // ── En texto (para guardarlo y para los perfiles) ─────────────────────────────────────────────

    fun aJson(r: Reparto): JSONObject = JSONObject()
        .put("lugares", JSONArray().apply { r.completos().forEach { put(it) } })
        .put("grupos", JSONArray().apply {
            r.todos().forEach { g ->
                put(JSONObject().put("n", g.numero).put("nombre", g.nombre).put("lider", g.lider).put("exp", g.expRepartida).put("botin", g.botinComun)
                    .put("creado", g.creado).apply {
                        // En dos teléfonos (v1.385), solo si se eligió.
                        if (g.otroTelefono != OtroTelefono.NO) put("otro", g.otroTelefono.clave)
                        if (g.contrasena.isNotEmpty()) put("contrasena", g.contrasena)
                    })
            }
        })

    fun aTexto(r: Reparto): String = aJson(r).toString()

    /** Lo guardado con [aJson]; null si no hay o no se entiende (nunca falla). */
    fun deJson(o: JSONObject?): Reparto? {
        o ?: return null
        val l = o.optJSONArray("lugares") ?: return null
        val lugares = (0 until CUENTAS).map { i -> if (i < l.length()) l.optInt(i, SOLA) else SOLA }
        val ga = o.optJSONArray("grupos") ?: JSONArray()
        val grupos = (1..GRUPOS).map { n ->
            val g = (0 until ga.length()).mapNotNull { ga.optJSONObject(it) }.firstOrNull { it.optInt("n") == n }
            if (g == null) Grupo(n) else Grupo(n, NombreDelGrupo.limpio(g.optString("nombre")), g.optInt("lider", -1), g.optBoolean("exp", true), g.optBoolean("botin", true),
                g.optBoolean("creado", false), OtroTelefono.de(g.optString("otro")), ContrasenaDelGrupo.limpia(g.optString("contrasena")))
        }
        // En dos teléfonos, uno solo (el primero).
        val enDos = grupos.firstOrNull { it.otroTelefono != OtroTelefono.NO }?.numero
        return Reparto(lugares, grupos.map { if (it.numero == enDos) it else it.copy(otroTelefono = OtroTelefono.NO) }).let { it.copy(lugares = it.completos()) }
    }

    fun leer(t: String?): Reparto? = if (t.isNullOrBlank()) null else try { deJson(JSONObject(t)) } catch (e: Exception) { null }
}
