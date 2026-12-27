package roidle.app

import org.json.JSONObject
import roidle.nucleo.AQuienSigue
import roidle.nucleo.BuffsDelGrupo
import roidle.nucleo.EditarConfig
import roidle.nucleo.EstadoBot
import roidle.nucleo.EstadoDeGrupo
import roidle.nucleo.MiembroDeGrupo
import roidle.nucleo.MiembroDelBot
import roidle.nucleo.Paso
import roidle.nucleo.Rol
import roidle.nucleo.RondaDeBuffs

/**
 * Los que solo apoyan y los buffs del grupo (v1.392): a quién sigue cada uno (el líder, uno que elijas o la ronda, [RondaDeBuffs]) y qué buffs tiene puestos y le
 * faltan a cada personaje, para su ficha. Mira a todas tus cuentas del grupo, también a las del otro teléfono mientras sus pilotos van juntos
 * ([ConOtroTelefono.compartidas]): de ellas también se saben los estados.
 *
 * Solo lee y decide; quien le escribe al Bot es la caza ([Caza]), en el hilo de las sesiones.
 */
object ApoyoDelGrupo {
    /** Una cuenta tuya que está cazando, con lo que hace falta de ella. [arma] se calcula solo si hace falta. */
    private class Tuya(val nombre: String, val estados: Map<Int, Int>, val config: JSONObject?, val niveles: Map<Int, Int>, val soloApoya: Boolean, val arma: () -> String)

    private fun mismo(a: String, b: String) = a.trim().equals(b.trim(), ignoreCase = true)

    private fun tuyas(): List<Tuya> {
        val l = ArrayList<Tuya>()
        if (Registro.paso == Paso.CAZANDO && Registro.nombrePersonaje.isNotBlank()) l += Tuya(Registro.nombrePersonaje, Registro.estados, Registro.config,
            Registro.skills.associate { it.id to it.nivel }, Autopiloto.roles[Registro.nombrePersonaje]?.rol == Rol.APOYO) { Registro.luchadorBase()?.armaTipo.orEmpty() }
        for (a in Acompanantes.cazando() + ConOtroTelefono.compartidas.filter { it.paso == Paso.CAZANDO }) if (a.nombre.isNotBlank())
            l += Tuya(a.nombre, a.estados, a.config, a.skills.associate { it.id to it.nivel }, a.esApoyoPuro()) { a.luchadorBase(Registro.datos)?.armaTipo.orEmpty() }
        return l.distinctBy { it.nombre.trim().lowercase() }
    }

    // ── Los buffs de cada uno ──────────────────────────────────────────────────────

    /**
     * Los de un personaje: los que tiene [puestos], los que le [faltan] de los que le dan los de su grupo, y quién se los da ([de]; vacío: nadie de tus cuentas
     * le da buffs).
     */
    data class Buffs(val puestos: List<String>, val faltan: List<String>, val de: List<String>) {
        /** Para el informe. */
        fun texto(): String = "Buffs puestos: ${puestos.joinToString().ifEmpty { "ninguno" }}" +
            (if (de.isEmpty()) "" else " · le faltan: ${faltan.joinToString().ifEmpty { "ninguno" }} (se los da ${de.joinToString(" y ")})")
    }

    /** Los de [quien], con su [grupo] del juego; null si ahora no está cazando. */
    fun buffsDe(quien: String, grupo: EstadoDeGrupo?): Buffs? {
        val todas = tuyas()
        val yo = todas.firstOrNull { mismo(it.nombre, quien) } ?: return null
        val puestos = BuffsDelGrupo.puestos(yo.estados.keys).map { BuffsDelGrupo.nombre(it) }
        val soy = grupo?.takeIf { it.enGrupo }?.miembros?.firstOrNull { mismo(it.nombre, quien) } ?: return Buffs(puestos, emptyList(), emptyList())
        val faltan = LinkedHashSet<Int>(); val de = ArrayList<String>()
        for (x in todas) if (grupo.miembros.any { mismo(it.nombre, x.nombre) }) {
            val da = BuffsDelGrupo.queDa(x.config, x.niveles).filter { it.para(uno(soy, da = it.id, yo.arma), propio = x === yo) }
            if (da.isEmpty()) continue
            de += x.nombre.trim()
            da.forEach { if (BuffsDelGrupo.ICONOS.getValue(it.id) !in yo.estados) faltan += it.id }
        }
        return Buffs(puestos, faltan.map { BuffsDelGrupo.nombre(it) }, de)
    }

    /** [m] para saber si un buff es para él; su arma, solo si ese buff ([da]) la mira. */
    private fun uno(m: MiembroDeGrupo, da: Int, arma: () -> String) =
        BuffsDelGrupo.Uno(m.personajeId, m.lider, if (da == roidle.nucleo.Maestrias.ADRENALINA) arma() else "")

    // ── A quién sigue cada uno ─────────────────────────────────────────────────────

    /** Lo que hay que hacer: decirle al Bot que siga [a] ese personaje (null = al líder) si [escribir]; recordar que lo puso la app ([puesto]) y anotarlo ([aviso]). */
    class Orden(val a: Long?, val escribir: Boolean, val puesto: Boolean? = null, val aviso: String? = null)

    /** Cómo va uno que solo apoya, para su ficha: si [ronda] y en una frase. */
    data class Vista(val ronda: Boolean, val texto: String)

    private class Suyo {
        val ronda = RondaDeBuffs()
        var modo = ""
        var con: String? = null
        var vista = Vista(false, "")
        /** Lo último que se le pidió al Bot, cuándo y cuántas veces seguidas no se quedó con lo pedido. */
        var pedido: Long? = null
        var pedidoEn = 0L
        var porVer = false
        var fallos = 0
        var descansaHasta = 0L
    }
    private val suyos = java.util.concurrent.ConcurrentHashMap<String, Suyo>()

    fun olvidar() = suyos.clear()

    /** Con quién va [quien] ahora si no es con el líder, para que su sesión guarde con él la distancia. */
    fun conQuienVa(quien: String): String? = suyos[quien.trim().lowercase()]?.con

    /** Cómo va [quien], si ahora solo apoya en un grupo; null si no. */
    fun vista(quien: String): Vista? = suyos[quien.trim().lowercase()]?.vista?.takeIf { it.texto.isNotEmpty() }

    /** Se le pidió al Bot de [quien] que siga [a] ese. */
    fun pedido(quien: String, a: Long?, ahora: Long) { suyos[quien.trim().lowercase()]?.let { it.pedido = a; it.pedidoEn = ahora; it.porVer = true } }

    /**
     * A quién debe seguir ahora [quien] según lo que elegiste ([elige]); null si no hay que tocar nada. [cfg] y [bot]: su config y lo último que dijo su Bot;
     * [deja]: el servidor deja elegir; [grupo] e [ids]: su grupo del juego y los ids con que su Bot lo conoce; [laPuso]: a quien sigue ahora lo puso la app; [lugar]:
     * su mapa y canal; [lejos]: a cuántas celdas está uno; [sp]: el suyo.
     */
    fun revisar(quien: String, cfg: JSONObject, bot: EstadoBot?, deja: Boolean?, grupo: EstadoDeGrupo?, ids: List<MiembroDelBot>, elige: AQuienSigue, laPuso: Boolean,
                lugar: String, lejos: (String) -> Int?, sp: Long?, ahora: Long): Orden? {
        val k = quien.trim().lowercase()
        // Solo quien solo apoya, en un grupo que lleva otro: el juego no lo mira en las demás posturas, y al líder lo siguen a él.
        if (!EditarConfig.sigueAAlguien(cfg) || grupo?.enGrupo != true || ids.none { !it.yo } || ids.any { it.yo && it.lider }) { suyos.remove(k); return null }
        val x = suyos.getOrPut(k) { Suyo() }
        if (deja != true) {
            x.con = null
            x.vista = Vista(false, if (deja == null) "" else "El servidor no deja elegir a quién sigue: va con el líder.")
            return null
        }
        val todas = tuyas()
        fun delGrupo(n: String) = grupo.miembros.any { mismo(it.nombre, n) }
        val enSuZona = todas.any { !mismo(it.nombre, quien) && delGrupo(it.nombre) && it.config?.let { c -> EditarConfig.modoNoGrupoDe(c) } == EditarConfig.FARMAR }
        val ronda = elige == AQuienSigue.Rondar || elige == AQuienSigue.LoMejor && enSuZona && BuffsDelGrupo.apoyaAlGrupo(cfg)
        val hoy = EditarConfig.aQuienSigueDe(cfg)
        val fuera = bot?.elegidoFuera?.takeIf { it.personajeId == hoy }
        var destino: RondaDeBuffs.Destino? = null
        val quiere: MiembroDelBot? = when {
            ronda -> {
                if (fuera != null && ahora - x.pedidoEn > RECIEN_MS) x.ronda.noPuede(fuera.personajeId, ahora)
                destino = x.ronda.siguiente(gente(quien, cfg, grupo, ids, todas, lugar, lejos), ahora, conSp = sp == null || sp >= SP_PARA_BUFFS)
                destino?.let { q -> ids.firstOrNull { it.personajeId == q.id } }
            }
            elige is AQuienSigue.A -> ids.firstOrNull { !it.yo && mismo(it.nombre, elige.nombre) }
            else -> null
        }
        val a = quiere?.takeIf { !it.lider }?.personajeId
        // ¿Se quedó con lo último que se le pidió? (La respuesta trae su config.)
        if (x.porVer && ahora - x.pedidoEn > RECIEN_MS) { x.porVer = false; if (hoy == x.pedido) x.fallos = 0 else x.fallos++ }
        val lider = ids.firstOrNull { it.lider }?.nombre?.trim().orEmpty().ifEmpty { "el líder" }
        val modo = if (ronda) "ronda" else elige.clave
        val aviso = if (modo == x.modo) null else {
            val antes = x.modo; x.modo = modo
            when {
                ronda -> "ronda al grupo dando sus buffs, primero a quien se le acabaron" + (if (elige == AQuienSigue.LoMejor) " (cazan por su cuenta)." else ".")
                elige is AQuienSigue.A -> "sigue a ${elige.nombre}."
                antes.isNotEmpty() || a != hoy -> "vuelve a seguir al líder."
                else -> null
            }
        }
        x.vista = Vista(ronda, when {
            x.fallos >= FALLOS -> "Su Bot no se queda con a quién seguir (se lo pedí $FALLOS veces): por ahora va con el líder."
            destino != null -> "Ronda al grupo: ${destino.texto()}."
            ronda -> "Ronda al grupo: ahora no hay nadie en su mapa y va con el líder."
            elige is AQuienSigue.A && quiere == null -> "${elige.nombre} no está en el grupo: mientras tanto va con el líder."
            elige is AQuienSigue.A && fuera != null -> "${elige.nombre} ${porQue(fuera.motivo)}: mientras tanto va con el líder."
            elige is AQuienSigue.A -> "Sigue a ${elige.nombre}."
            hoy != null && !laPuso && elige == AQuienSigue.LoMejor -> "Sigue a ${ids.firstOrNull { it.personajeId == hoy }?.nombre ?: "quien elegiste en el juego"}, como lo pusiste en el juego."
            else -> "Sigue al líder" + (if (lider == "el líder") "." else ", $lider.")
        })
        x.con = ids.firstOrNull { it.personajeId == hoy && !it.lider }?.nombre?.takeIf { fuera == null }
        // Sin elegir y sin ronda no se toca nada, salvo devolver al líder a quien la app puso a rondar.
        if (elige == AQuienSigue.LoMejor && !ronda && !laPuso) return aviso?.let { Orden(null, false, aviso = it) }
        val yaEsta = if (a == null) EditarConfig.sigueAlLider(cfg) else hoy == a
        val puesto = (elige != AQuienSigue.LoMejor || ronda || !yaEsta).takeIf { it != laPuso }
        if (yaEsta) return if (aviso != null || puesto != null) Orden(a, false, puesto, aviso) else null
        // Si no se queda con lo que se le pide, se deja un rato: pedirlo cada vez no cambia nada y son guardados de más.
        if (x.fallos >= FALLOS) {
            if (x.descansaHasta == 0L) { x.descansaHasta = ahora + DESCANSO_MS; return Orden(a, false, aviso = "su Bot no se queda con a quién seguir (se lo pedí $FALLOS veces); lo dejo un rato.") }
            if (ahora < x.descansaHasta) return null
            x.fallos = 0; x.descansaHasta = 0L
        }
        val espera = if (x.pedidoEn == 0L) 0L else if (a == x.pedido) OTRA_VEZ_MS else RondaDeBuffs.CAMBIO_MS
        val toca = ahora - x.pedidoEn >= espera
        return if (toca || aviso != null || puesto != null) Orden(a, toca, puesto, aviso) else null
    }

    /** Los del grupo a los que puede ir: en su mapa y canal, conectados y vivos, y que no solo apoyen también (dos que se siguen entre sí no van a ningún lado). */
    private fun gente(quien: String, cfg: JSONObject, grupo: EstadoDeGrupo, ids: List<MiembroDelBot>, todas: List<Tuya>, lugar: String, lejos: (String) -> Int?): List<RondaDeBuffs.Compa> {
        val niveles = todas.firstOrNull { mismo(it.nombre, quien) }?.niveles.orEmpty()
        val da = BuffsDelGrupo.queDa(cfg, niveles)
        return ids.filter { !it.yo }.mapNotNull { m ->
            val g = grupo.miembros.firstOrNull { it.personajeId == m.personajeId && it.personajeId > 0 } ?: grupo.miembros.firstOrNull { mismo(it.nombre, m.nombre) } ?: return@mapNotNull null
            if (g.yo || !g.online || !g.vivo || g.lugar != lugar) return@mapNotNull null
            val t = todas.firstOrNull { mismo(it.nombre, m.nombre) }
            if (t?.soloApoya == true) return@mapNotNull null
            val faltan = t?.let { da.filter { b -> b.para(BuffsDelGrupo.Uno(m.personajeId, m.lider, if (b.id == roidle.nucleo.Maestrias.ADRENALINA) t.arma() else "")) &&
                BuffsDelGrupo.ICONOS.getValue(b.id) !in t.estados }.map { b -> b.id } }
            RondaDeBuffs.Compa(m.personajeId, m.nombre.trim(), m.lider, faltan, lejos(m.nombre))
        }
    }

    private fun porQue(motivo: String): String = when (motivo) {
        "outro-mapa" -> "está en otro mapa"; "outro-canal" -> "está en otro canal"; "offline" -> "no está conectado"; "fora-do-grupo" -> "salió del grupo"
        "volta" -> "también solo apoya y lo sigue a él"; else -> "está durmiendo"
    }

    /** Lo que tarda como mucho en verse la respuesta del servidor. */
    private const val RECIEN_MS = 6_000L
    private const val OTRA_VEZ_MS = 30_000L
    private const val FALLOS = 3
    private const val DESCANSO_MS = 600_000L
    /** Con menos SP no le alcanza para casi ningún buff (Bendición Nv 10 cuesta 64 y Assumptio Nv 5, 60). */
    private const val SP_PARA_BUFFS = 65L
}
