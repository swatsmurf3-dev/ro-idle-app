package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min

/** El papel de un personaje en la caza (y la postura del bot del juego que le corresponde). */
enum class Rol(val texto: String, val postura: String, val avanza: Boolean) {
    TANQUE("tanque", "tank", true),
    CUERPO("daño cuerpo a cuerpo", "melee-dps", true),
    DISTANCIA("daño a distancia", "ranged-dps", false),
    MAGO("magia a distancia", "ranged-dps", false),
    APOYO_ATAQUE("apoyo y ataque", "ranged-buff-ataque", false),
    APOYO("solo apoyo", "ranged-buff", false),
}

/** Lo que se sabe de un personaje para decidir: clase, nivel, atributos, HP, arma y habilidades aprendidas. */
data class PerfilDeCombate(
    val nombre: String,
    val claseId: Int?,
    val nivel: Int,
    val atributos: Atributos?,
    val hpMax: Int,
    val armaTipo: String,
    /** id → nivel aprendido. */
    val habilidades: Map<Int, Int>,
    /** Lo que el juego dice de sus habilidades de apoyo: id → (tipo, llega al grupo). */
    val apoyosDelJuego: Map<Int, Pair<String, Boolean>> = emptyMap(),
    /** Nombres que da el juego a sus habilidades (para mostrarlos). */
    val nombres: Map<Int, String> = emptyMap(),
    val soloApoyo: Boolean = false,
    /** Selección explícita del usuario: no convertir una build de daño en apoyo puro. */
    val buildId: String? = null,
    /** Ataques que el servidor admite en el bot, separados de los que el simulador conoce. */
    val ataquesDelJuego: Set<Int> = emptySet(),
    /** Apoyos que el juego solo deja usar en otro del grupo (`soGrupo`). */
    val soloGrupo: Set<Int> = emptySet(),
) {
    val clase: String? get() = claseId?.let { SeguirBuild.CLASES[it] }
    fun tiene(id: Int) = (habilidades[id] ?: 0) > 0
    /** Qué tanto aguanta: HP con el peso de la VIT (DEF de VIT y regeneración). */
    val aguante: Double get() = hpMax * (1 + (atributos?.vit ?: 1) / 100.0)
}

/** Una habilidad de apoyo: qué es y si llega al grupo. */
data class HabilidadDeApoyo(val id: Int, val nombre: String, val tipo: String, val alGrupo: Boolean, val paraTanque: Boolean = false)

object CatalogoDeApoyo {
    /** tipo: «cura» (gatillo hp), «buff» (mantener), «limpeza» (estados), «ressurreicao» (caídos). */
    val TABLA: Map<Int, HabilidadDeApoyo> = listOf(
        HabilidadDeApoyo(28, "Curar", "cura", true),
        HabilidadDeApoyo(70, "Santuario", "cura", true),
        HabilidadDeApoyo(34, "Bendición", "buff", true),
        HabilidadDeApoyo(29, "Aumentar Agilidad", "buff", true),
        HabilidadDeApoyo(33, "Angelus", "buff", true),
        HabilidadDeApoyo(73, "Kyrie Eleison", "buff", true),
        HabilidadDeApoyo(74, "Magnificat", "buff", true),
        HabilidadDeApoyo(75, "Gloria", "buff", true),
        HabilidadDeApoyo(66, "Impositio Manus", "buff", true),
        HabilidadDeApoyo(67, "Suffragium", "buff", true),
        HabilidadDeApoyo(35, "Cura de estados", "limpeza", true),
        HabilidadDeApoyo(72, "Recuperar estado", "limpeza", true),
        HabilidadDeApoyo(54, "Resurrección", "ressurreicao", true),
        HabilidadDeApoyo(8, "Aguante", "buff", false, paraTanque = true),
        HabilidadDeApoyo(249, "Guardia automática", "buff", false, paraTanque = true),
        HabilidadDeApoyo(255, "Devoción", "buff", true, paraTanque = true),
        HabilidadDeApoyo(60, "Rapidez con Dos Manos", "buff", false),
        HabilidadDeApoyo(111, "Adrenalina Pura", "buff", true),
        HabilidadDeApoyo(112, "Manejo Perfecto", "buff", true),
        HabilidadDeApoyo(113, "Fuerza Violenta", "buff", true),
        HabilidadDeApoyo(155, "Grito de Guerra", "buff", false),
        HabilidadDeApoyo(45, "Concentración", "buff", false),
        HabilidadDeApoyo(157, "Capa de Energía", "buff", false),
        HabilidadDeApoyo(319, "Silbido", "buff", true),
        HabilidadDeApoyo(320, "Crepúsculo Sangriento", "buff", true),
        HabilidadDeApoyo(321, "Poema de Bragi", "buff", true),
        HabilidadDeApoyo(322, "Manzanas de Idun", "buff", true),
        HabilidadDeApoyo(327, "Sibilo", "buff", true),
        HabilidadDeApoyo(329, "Beso de la Suerte", "buff", true),
        HabilidadDeApoyo(330, "Danza Gitana", "buff", true),
    ).associateBy { it.id }
}

/**
 * Detecta el papel de cada personaje y lo reparte en el grupo:
 * - por clase (Acólito/Sacerdote apoyan; Mago/Hechicero/Sabio son magos; Arquero/Cazador/Pistolero, a
 *   distancia; Bardo/Bailarina, apoyo y ataque; Espadachín/Caballero/Cruzado, cuerpo a cuerpo o tanque);
 * - por atributos (VIT dominante = tanque; INT dominante con Curar = apoyo puro; STR en un Sacerdote =
 *   de batalla, apoyo y ataque) y por arma (arco o arma de fuego = a distancia);
 * - en grupo: un solo tanque (el que más aguanta, si hay alguien a distancia o apoyo que proteger, o
 *   son 3 o más), y un apoyo puro solo si hay quien mate; solo, nadie es apoyo puro.
 */
object DecisorDeRoles {
    private val CLASES_TANQUE = setOf("Swordman", "Knight", "Crusader")
    private val DISTANCIA_ARMAS = setOf("Bow", "Revolver", "Rifle", "Gatling", "Shotgun", "Grenade", "Musical", "Whip")

    fun rolNatural(p: PerfilDeCombate): Pair<Rol, String> {
        val a = p.atributos ?: Atributos(1, 1, 1, 1, 1, 1)
        val mayor = maxOf(a.str, a.agi, a.dex, a.int)
        val clase = p.clase ?: "Novice"
        if (p.armaTipo in DISTANCIA_ARMAS && clase !in setOf("Bard", "Dancer")) return Rol.DISTANCIA to "usa arma a distancia (${p.armaTipo})"
        val build = p.buildId
        if (clase == "Priest" && build in setOf("sacerdote-tu", "sacerdote-magnus", "sacerdote-batalha", "sacerdote-critico"))
            return Rol.APOYO_ATAQUE to "especialización de daño seleccionada"
        if (clase in setOf("Bard", "Dancer") && build in setOf("bardo-bragi", "bardo-defensivo", "bardo-ensemble", "odalisca-sp", "odalisca-control", "odalisca-ensemble"))
            return Rol.APOYO to "especialización de apoyo seleccionada"
        return when (clase) {
            "Acolyte", "Priest" -> when {
                a.int >= a.str && p.tiene(28) && a.int >= 1.3 * max(a.str, a.agi) -> Rol.APOYO to "clase de apoyo con INT alta y Curar"
                else -> Rol.APOYO_ATAQUE to "clase de apoyo que también pega (STR ${a.str}, INT ${a.int})"
            }
            "Mage", "Wizard" -> Rol.MAGO to "clase mágica"
            "Sage" -> if (a.str > a.int) Rol.CUERPO to "Sabio de batalla (STR > INT)" else Rol.MAGO to "clase mágica"
            "Archer", "Hunter", "Gunslinger" -> Rol.DISTANCIA to "clase a distancia"
            "Bard", "Dancer" -> Rol.APOYO_ATAQUE to "canciones de apoyo y ataque a distancia"
            "Swordman", "Knight", "Crusader" -> when {
                a.vit >= mayor || (clase == "Crusader" && a.vit >= 0.8 * mayor) -> Rol.TANQUE to "VIT ${a.vit} es su atributo fuerte"
                else -> Rol.CUERPO to "pega cuerpo a cuerpo (STR ${a.str})"
            }
            "Ninja" -> if (a.int >= a.str) Rol.MAGO to "Ninja de magia (INT alta)" else Rol.CUERPO to "Ninja de golpe"
            "Rogue" -> if (a.dex > a.str && p.armaTipo == "Bow") Rol.DISTANCIA to "Pícaro con arco" else Rol.CUERPO to "cuerpo a cuerpo"
            else -> if (a.vit >= mayor && a.vit >= 40) Rol.TANQUE to "VIT ${a.vit} es su atributo fuerte" else Rol.CUERPO to "cuerpo a cuerpo"
        }
    }

    data class Asignacion(val rol: Rol, val razon: String)

    fun asignar(grupo: List<PerfilDeCombate>, liderExterno: Boolean = false): Map<String, Asignacion> {
        val nat = grupo.associate { it.nombre to rolNatural(it) }.toMutableMap()
        val out = LinkedHashMap<String, Asignacion>()
        grupo.forEach { out[it.nombre] = if (it.soloApoyo) Asignacion(Rol.APOYO, "elegido por ti") else Asignacion(nat[it.nombre]!!.first, nat[it.nombre]!!.second) }
        if (grupo.size <= 1 && !liderExterno) {
            // Solo: nadie se queda sin matar.
            grupo.firstOrNull()?.let { p -> out[p.nombre]?.takeIf { it.rol == Rol.APOYO && !p.soloApoyo }?.let { out[p.nombre] = Asignacion(Rol.APOYO_ATAQUE, "${it.razon}; solo, también tiene que matar") } }
            out.entries.forEach { (k, v) -> if (v.rol == Rol.TANQUE) out[k] = Asignacion(Rol.CUERPO, "${v.razon}; solo no hay a quién proteger") }
            return out
        }
        // En grupo, el Acólito/Sacerdote solo apoya: cura y da buffs desde atrás, nunca ataca (si pega, recibe golpes y
        // se cura a sí mismo en vez de al tanque).
        grupo.filter { it.clase in setOf("Acolyte", "Priest") && it.buildId !in setOf("sacerdote-tu", "sacerdote-magnus", "sacerdote-batalha", "sacerdote-critico") }.forEach { p ->
            out[p.nombre]?.takeIf { it.rol != Rol.APOYO }?.let { out[p.nombre] = Asignacion(Rol.APOYO, "sacerdote en grupo: solo cura y da buffs, no ataca") }
        }
        val danoSinApoyo = out.values.count { it.rol != Rol.APOYO }
        if (danoSinApoyo == 0 && !liderExterno) grupo.filterNot { it.soloApoyo }.maxByOrNull { it.atributos?.str ?: 0 }?.let { p -> out[p.nombre] = Asignacion(Rol.APOYO_ATAQUE, "nadie más mata: apoya y ataca") }
        // Un solo tanque: el que más aguanta.
        val tanques = grupo.filter { out[it.nombre]!!.rol == Rol.TANQUE }
        val protegibles = out.values.any { it.rol in setOf(Rol.DISTANCIA, Rol.MAGO, Rol.APOYO, Rol.APOYO_ATAQUE) } || grupo.size >= 3
        if (tanques.size > 1) {
            val elegido = tanques.maxBy { it.aguante }
            tanques.filter { it != elegido }.forEach { out[it.nombre] = Asignacion(Rol.CUERPO, "otro tanque aguanta más; este pega") }
        } else if (tanques.isEmpty() && protegibles) {
            // Una clase de tanque (Espadachín, Caballero, Cruzado) que pega cuerpo a cuerpo: el que más aguanta de ellas.
            val deTanque = grupo.filter { out[it.nombre]!!.rol == Rol.CUERPO && it.clase in CLASES_TANQUE }.maxByOrNull { it.aguante }
            if (deTanque != null) {
                out[deTanque.nombre] = Asignacion(Rol.TANQUE, "clase de tanque y el que más aguanta de ellas (${deTanque.hpMax} HP, VIT ${deTanque.atributos?.vit ?: "?"}): se queda adelante y protege")
                return out
            }
            // Otra clase, solo si de verdad aguanta más que todos los demás (un ladrón con poco HP no es tanque).
            grupo.filter { out[it.nombre]!!.rol == Rol.CUERPO }.maxByOrNull { it.aguante }
                ?.takeIf { c -> grupo.filter { it != c }.all { c.aguante > it.aguante * 1.2 } }?.let { p ->
                out[p.nombre] = Asignacion(Rol.TANQUE, "el que más aguanta del grupo (${p.hpMax} HP, VIT ${p.atributos?.vit ?: "?"}): se queda adelante y protege")
            }
        }
        return out
    }
}

/**
 * La mejor habilidad contra cada monstruo del mapa (la lista «por monstruo» del bot): para cada uno,
 * cuánto tarda con golpe normal y con cada habilidad (elemento, lanzamiento, aciertos), y se reparte el
 * SP que regeneras a los monstruos donde más tiempo ahorra cada punto de SP. Los que caen en 1–2 golpes
 * o donde no conviene, con golpe normal.
 */
object HabilidadesPorMonstruo {
    data class Plan(val porMonstruo: Map<Int, HabilidadOfensiva?>, val ahorroPct: Double, val razon: String)

    fun elegir(
        mapa: String, yo: Luchador, datos: DatosDelJuego, catalogo: Catalogo?, evitar: Set<Int>,
        habilidades: List<HabilidadOfensiva>, spMax: Int, calibracion: Double = 1.0, spReservadoPct: Double = 0.0,
    ): Plan? {
        val t = datos.combate ?: return null
        val r = MotorDeCaza.rendimiento(mapa, yo, datos, catalogo, evitar, Pociones.de(emptyList(), datos), calibracion, corregir = false) ?: return null
        val cuantos = datos.mapas[mapa]?.spawn?.toMap() ?: return null
        val total = r.peleas.sumOf { (cuantos[it.monstruo.id] ?: 1).toDouble() }.coerceAtLeast(1.0)
        val abatesHora = r.abatesHora
        val usables = habilidades.filter { EstrategiaDeHabilidades.utilizable(yo, it, spMax) }
        // Presupuesto de SP por hora: lo que regeneras, menos lo que se guarda para apoyo.
        var presupuesto = EstrategiaDeHabilidades.regenSp(spMax, yo.atributos.int) * yo.regenSpMult * 3600 * (1 - spReservadoPct)
        data class Opcion(val mob: Int, val h: HabilidadOfensiva, val ahorroHora: Double, val spHora: Double)
        val opciones = ArrayList<Opcion>()
        var segBasicoHora = 0.0
        for (p in r.peleas) {
            val frac = (cuantos[p.monstruo.id] ?: 1) / total
            val porHora = abatesHora * frac
            segBasicoHora += p.segundos * porHora
            if (p.golpes <= 2.2) continue
            val mejor = usables.map { h -> val (seg, sp) = EstrategiaDeHabilidades.pelea(yo, p, h, t); Triple(h, seg, sp) }
                .filter { it.second < p.segundos * 0.97 }
                .maxByOrNull { (p.segundos - it.second) / max(1.0, it.third) } ?: continue
            opciones += Opcion(p.monstruo.id, mejor.first, (p.segundos - mejor.second) * porHora, mejor.third * porHora)
        }
        val elegido = HashMap<Int, HabilidadOfensiva?>()
        r.peleas.forEach { elegido[it.monstruo.id] = null }
        var ahorro = 0.0
        // Del más rentable al menos rentable, hasta gastar el SP que regenera. El último entra aunque no alcance para
        // todos sus encuentros: con «skills-e-basico» el bot usa la habilidad mientras tenga SP y si no, golpea normal.
        // (Sin esto, si la mejor opción ya costaba más que lo que regenera, ningún monstruo tenía habilidad y el
        // personaje quedaba en solo golpe básico: un espadachín de INT baja nunca usaba Golpe Fuerte.)
        for (o in opciones.sortedByDescending { it.ahorroHora / max(1.0, it.spHora) }) {
            if (presupuesto <= 0) break
            elegido[o.mob] = o.h
            ahorro += o.ahorroHora * min(1.0, presupuesto / max(1.0, o.spHora))
            presupuesto -= o.spHora
        }
        val pct = if (segBasicoHora > 0) ahorro / segBasicoHora * 100 else 0.0
        val nombre = { id: Int -> datos.monstruos[id]?.nombre ?: "#$id" }
        val razon = if (elegido.values.all { it == null })
            when {
                habilidades.isEmpty() -> "golpe normal: no hay ataques aprendidos que el motor pueda simular"
                usables.isEmpty() -> "golpe normal: las habilidades no son compatibles con el arma, SP máximo o MATK"
                opciones.isEmpty() -> "golpe normal: las habilidades no ahorran tiempo en este mapa"
                else -> "golpe normal: no queda presupuesto de SP para atacar"
            }
        else elegido.entries.sortedBy { nombre(it.key) }.joinToString(" · ") { (id, h) -> "${nombre(id)}: ${h?.let { "${it.nombre} Nv ${it.nivel}" } ?: "golpe normal"}" } +
            " (reducción estimada del tiempo de combate ${"%.0f".format(pct)}%)"
        return Plan(elegido, pct, razon)
    }
}

/** Arma la config del bot para un papel: postura, lista de apoyo, habilidad por monstruo y curar como ataque. */
object ConfigDeRol {
    /** Resumen legible de la lista de apoyo armada (para el Registro). */
    fun resumenApoyo(lista: List<JSONObject>, p: PerfilDeCombate): String = lista.joinToString(", ") { o ->
        val id = o.optInt("skillId")
        val n = p.nombres[id] ?: CatalogoDeApoyo.TABLA[id]?.nombre ?: "#$id"
        n + " → " + (if (o.optString("destino") == "grupo") "grupo" else "él mismo") + when (o.optString("gatilho")) {
            "hp" -> " al ${o.optInt("limiar")}% de HP"; "status" -> " (estados)"; "morto" -> " (caídos)"; else -> " (mantener)"
        }
    }

    /** Las habilidades de apoyo aprendidas que convienen para [rol]. */
    fun apoyos(p: PerfilDeCombate, rol: Rol, enGrupo: Boolean, hayTanque: Boolean): List<JSONObject> {
        val out = ArrayList<JSONObject>()
        for ((id, nivel) in p.habilidades) {
            if (nivel <= 0) continue
            // No automatizar un buff exclusivo de otra arma ni Resistência Final, que puede inmovilizar.
            if (!ReglasHabilidades.compatibleArma(id, p.armaTipo) || id == 504) continue
            if (id in ReglasHabilidades.duos || id in ReglasHabilidades.control) continue
            // El servidor rechazó suporte.lista del pistolero en v109. Monedas y precisión
            // pertenecen a la gestión especial nativa, no a la lista genérica de buffs.
            if (id in ReglasHabilidades.monedasNativas) continue
            // Las canciones se programan solo si el juego anuncia soporte, con grupo e instrumento/látigo.
            if (id in ReglasHabilidades.canciones && (!enGrupo || p.apoyosDelJuego[id]?.first != "buff")) continue
            // Lo que dice el juego de la habilidad manda; la tabla propia completa lo que no diga (p. ej. si es para el tanque).
            val propia = CatalogoDeApoyo.TABLA[id]
            val juego = p.apoyosDelJuego[id]?.takeIf { it.first in setOf("buff", "cura", "limpeza", "ressurreicao") }
            // A quién se puede dar la decide el juego, como el cliente (`destinosDaSkill`): «grupo» solo si la anuncia
            // para el grupo. Antes la tabla propia podía forzar «grupo» y el servidor rechazaba la config entera.
            val h = when {
                juego != null -> HabilidadDeApoyo(id, p.nombres[id] ?: propia?.nombre ?: "#$id", juego.first, juego.second, propia?.paraTanque ?: false)
                propia != null -> propia
                else -> continue
            }
            val soloGrupo = id in p.soloGrupo
            if (soloGrupo && !enGrupo) continue
            // Las de tanque solo en el tanque (o en el apoyo, si hay tanque a quien dárselas: Kyrie, Devoción).
            if (h.paraTanque && rol != Rol.TANQUE && !(h.alGrupo && enGrupo && hayTanque && rol in setOf(Rol.APOYO, Rol.APOYO_ATAQUE))) continue
            if (h.tipo == "ressurreicao" && !enGrupo) continue
            val destino = if (soloGrupo || (h.alGrupo && enGrupo)) "grupo" else "eu"
            val gatillo = when (h.tipo) { "cura" -> "hp"; "limpeza" -> "status"; "ressurreicao" -> "morto"; else -> "manter" }
            val o = JSONObject().put("skillId", id).put("nivel", "aprendido").put("destino", destino).put("gatilho", gatillo)
                // Con tanque en el grupo se cura antes: el tanque recibe los golpes de todos y baja rápido.
                .put("limiar", if (h.tipo == "cura") limiarDeCura(rol, enGrupo && hayTanque) else 0)
            // «Todo el grupo» lo da el destino «grupo»: el juego solo acepta destinatarios lider/ambos/nominal.
            out += o
        }
        return out
    }

    /** A qué % de HP cura el apoyo: antes con un tanque que proteger. */
    fun limiarDeCura(rol: Rol, conTanque: Boolean): Int = when {
        rol == Rol.APOYO -> if (conTanque) 80 else 70
        else -> if (conTanque) 70 else 50
    }

    /** % de HP mínimo al que se toma poción: el tanque, aunque tenga quien lo cure (el apoyo puede estar sin SP o lejos). */
    fun umbralMinimoDePocion(rol: Rol, enGrupo: Boolean): Int = when {
        rol == Rol.TANQUE && enGrupo -> 50
        rol == Rol.TANQUE -> 45
        enGrupo -> 35
        else -> 0
    }

    /**
     * Pociones de HP del bot: las que ya tiene la config más las que lleva en la mochila (si se acaba una, toma
     * otra), y el % mínimo de su papel. Null si ya está así o no tiene pociones.
     */
    fun pociones(c: JSONObject, rol: Rol, enGrupo: Boolean, mochila: List<Int>, hpMax: Int = 0, vit: Int = 1, precio: (Int) -> Int? = { null }): JSONObject? {
        val (act, umbral) = EditarConfig.pocionesDe(c, "pocoesHp")
        val enMochila = mochila.filter { it in Pociones.CURA }.distinct()
        // En el orden en que debe tomarlas: primero las del tamaño justo para su HP (el bot toma la primera que tenga).
        val bono = 1 + vit * 0.02
        val items = Pociones.ordenar((act + enMochila).distinct(), hpMax, { (Pociones.CURA[it] ?: 0) * bono }, precio = precio).take(6)
        if (items.isEmpty()) return null
        val u = maxOf(umbral, umbralMinimoDePocion(rol, enGrupo))
        if (items == act && u == umbral) return null
        return EditarConfig.pociones(c, "pocoesHp", items, u)
    }

    /**
     * Recoger objetos sí o no (el radio se queda). Sin bolsa común en el grupo, el botín es de quien lo recoge: los
     * acompañantes no recogen y tu principal sí, así todo termina en él. Null si ya está así.
     */
    fun recogida(c: JSONObject, recoge: Boolean): JSONObject? {
        val (ligada, radio) = EditarConfig.recogerDe(c)
        return if (ligada == recoge) null else EditarConfig.recoger(c, recoge, radio)
    }

    /** Lo que sueltan los monstruos (no jefes) de [mapa]. */
    fun botinDelMapa(mapa: String, datos: DatosDelJuego): Set<Int> =
        datos.mapas[mapa.substringBefore('@').removeSuffix(".gat")]?.spawn.orEmpty()
            .mapNotNull { (id, _) -> datos.monstruos[id]?.takeIf { !it.jefe } }.flatMap { m -> m.drops.map { it.first } }.filter { it > 0 }.toSet()

    /** Los objetos que el bot no recoge ([ids], hasta 300 como el juego). Null si ya está así. */
    fun ignorarAlRecoger(c: JSONObject, ids: Set<Int>): JSONObject? {
        val col = c.optJSONObject("coleta")
        val antes = col?.optJSONArray("ignorar")?.let { a -> (0 until a.length()).map { a.optInt(it) }.toSet() } ?: emptySet()
        val quiere = ids.sorted().take(300)
        if (antes == quiere.toSet()) return null
        val n = EditarConfig.copiar(c)
        val nc = n.optJSONObject("coleta") ?: JSONObject().put("ligada", true).put("raio", 20)
        nc.put("ignorar", JSONArray(quiere))
        return n.put("coleta", nc)
    }

    /** ¿Su papel gasta SP en curar y buffs? */
    fun apoya(rol: Rol) = rol == Rol.APOYO || rol == Rol.APOYO_ATAQUE

    /**
     * Pociones de SP del bot de quien apoya: las de su mochila en la lista (antes quedaba vacía y no las tomaba aunque las
     * llevara), al 30 % de SP como mínimo. Null si ya está así, no apoya o no lleva.
     */
    fun pocionesSp(c: JSONObject, rol: Rol, mochila: List<Int>, spMax: Int = 0, precio: (Int) -> Int? = { null }): JSONObject? {
        val (act, umbral) = EditarConfig.pocionesDe(c, "pocoesSp")
        // Quien no apoya: solo se ordena lo que ya tiene (las compra si sus habilidades de ataque no alcanzan con su SP).
        if (!apoya(rol) && LecturaCombate.ataques(c, incluirPausados = true).isEmpty() && !c.optBoolean("curaComoAtaque")) {
            if (act.size < 2) return null
            val orden = Pociones.ordenar(act, spMax, { (Pociones.SP[it] ?: 0).toDouble() }, precio = precio)
            return if (orden == act) null else EditarConfig.pociones(c, "pocoesSp", orden, umbral)
        }
        val enMochila = mochila.filter { it in Pociones.SP }.distinct()
        val items = Pociones.ordenar((act + enMochila).distinct(), spMax, { (Pociones.SP[it] ?: 0).toDouble() }, precio = precio).take(6)
        if (items.isEmpty()) return null
        val u = maxOf(umbral, if (apoya(rol)) 40 else 30)
        if (items == act && u == umbral) return null
        return EditarConfig.pociones(c, "pocoesSp", items, u)
    }

    /** Reserva de SP: parar ataques activos al 20%, reanudar al 45%; no quitar buffs ni curación. */
    fun reservarSp(c: JSONObject, anterior: JSONObject, sp: Int?, max: Int): Boolean {
        if (sp == null || max <= 0 || sp < 0 || sp > max) return false
        val ataqueActivo = EditarConfig.modo(c) != "apenas-basico" || c.optBoolean("curaComoAtaque")
        if (!ataqueActivo) return false
        val pct = 100.0 * sp / max
        val pausa = pct <= 20 || (pct < 45 && EditarConfig.modo(anterior) == "apenas-basico" && !anterior.optBoolean("curaComoAtaque"))
        if (pausa) c.put("modoDeAtaque", "apenas-basico").put("curaComoAtaque", false)
        return pausa
    }

    /** Ataque con monedas: delegar su disponibilidad y reserva al bot nativo, no al simulador de DPS. */
    fun tripleNativo(p: PerfilDeCombate, rol: Rol): Boolean =
        rol != Rol.APOYO && (p.habilidades[500] ?: 0) >= 4 && p.tiene(502) && 502 in p.ataquesDelJuego &&
            ReglasHabilidades.compatibleArma(502, p.armaTipo)

    private fun agregarTriple(lista: JSONArray): JSONArray {
        if ((0 until lista.length()).any { lista.optJSONObject(it)?.optInt("skillId") == 502 } || lista.length() >= 5) return lista
        return lista.put(JSONObject().put("skillId", 502).put("nivel", "aprendido"))
    }

    fun aplicar(
        base: JSONObject, p: PerfilDeCombate, rol: Rol, enGrupo: Boolean, hayTanque: Boolean,
        plan: HabilidadesPorMonstruo.Plan?, mapaConNoMuertos: Boolean,
    ): JSONObject {
        val c = EditarConfig.copiar(base)
        c.put("postura", (c.optJSONObject("postura") ?: JSONObject()).put("tipo", rol.postura).put("fallbackMelee", rol in setOf(Rol.MAGO, Rol.APOYO_ATAQUE, Rol.DISTANCIA)))
        // Apoyo: lo nuestro reemplaza lo de las mismas habilidades; lo demás que pusiste se queda.
        val nuevos = apoyos(p, rol, enGrupo, hayTanque)
        val ids = nuevos.map { it.getInt("skillId") }.toSet()
        val lista = JSONArray()
        c.optJSONObject("suporte")?.optJSONArray("lista")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { o ->
                val id = o.optInt("skillId")
                // No arrastrar un apoyo gestionado de otro rol/arma/grupo. Conserva entradas manuales desconocidas.
                val gestionada = id in CatalogoDeApoyo.TABLA || id in p.apoyosDelJuego || id in ReglasHabilidades.monedasNativas
                if (id !in ids && !gestionada && ReglasHabilidades.compatibleArma(id, p.armaTipo)) lista.put(o)
            }
        }
        nuevos.forEach { lista.put(it) }
        c.put("suporte", (c.optJSONObject("suporte") ?: JSONObject()).put("lista", lista))
        // Curar como ataque es atacar: solo para el que apoya y también pega. El apoyo puro nunca se expone.
        c.put("curaComoAtaque", p.tiene(28) && rol == Rol.APOYO_ATAQUE && mapaConNoMuertos)
        if (rol == Rol.APOYO) {
            c.put("curaComoAtaque", false)
            c.put("modoDeAtaque", "apenas-basico")
            // Sin lista de ataque: en «solo apoyo» el bot no ataca; además, nada que lo haga pegar si cambia la postura.
            val skills = c.optJSONObject("skills") ?: JSONObject()
            skills.put("porMonstro", JSONObject()).put("geral", JSONArray())
            c.put("skills", skills)
            return c
        }
        if (plan != null) {
            val skills = c.optJSONObject("skills") ?: JSONObject()
            val por = JSONObject()
            plan.porMonstruo.forEach { (mob, h) ->
                por.put(mob.toString(), JSONObject().put("herdar", false).put("lista", JSONArray().apply { h?.let { put(JSONObject().put("skillId", it.id).put("nivel", "aprendido")) } }))
            }
            skills.put("porMonstro", por)
            // La lista general: la habilidad que más se usa en el plan (para monstruos nuevos que aparezcan).
            val general = plan.porMonstruo.values.filterNotNull().groupingBy { it.id }.eachCount().maxByOrNull { it.value }?.key
            skills.put("geral", JSONArray().apply { general?.let { put(JSONObject().put("skillId", it).put("nivel", "aprendido")) } })
            c.put("skills", skills)
            c.put("modoDeAtaque", if (plan.porMonstruo.values.any { it != null }) "skills-e-basico" else "apenas-basico")
        }
        // Online.js: Cara ou Coroa automático desde nivel 4, máximo 12/min; configuración nativa
        // separada de suporte.lista. No activar posturas que compitan por monedas durante Ataque Triple.
        if (p.tiene(500) && p.armaTipo in setOf("Revolver","Rifle","Gatling","Shotgun","Grenade")) {
            val j = c.optJSONObject("justiceiro") ?: JSONObject()
            val listo = tripleNativo(p,rol)
            j.put("caraOuCoroa",listo).put("moedasMinimas",if(listo) 4 else 0)
            if(listo) j.put("aumentarPrecisao",false).put("panico",false).put("resistenciaFinal",false).put("ataqueGatling",false)
            c.put("justiceiro",j)
            // Con monedas no disponibles, no conservar un ataque que depende de ellas.
            if(!listo) {
                val sk = c.optJSONObject("skills")
                fun quitar(l:JSONArray?):JSONArray = JSONArray().apply {
                    if(l!=null) for(i in 0 until l.length()) l.optJSONObject(i)?.takeIf{it.optInt("skillId")!=502}?.let{put(it)}
                }
                if(sk!=null){
                    sk.put("geral",quitar(sk.optJSONArray("geral")))
                    sk.optJSONObject("porMonstro")?.let{por->por.keys().forEach{k->por.optJSONObject(k)?.let{o->o.put("lista",quitar(o.optJSONArray("lista")))}}}
                }
            }
        }
        // El servidor reserva monedas para Aumentar Precisión antes de Ataque Triple (notas 05/11/2026).
        // La lista por monstruo puede bloquear la general (herdar=false), por eso se añade a ambas.
        if (tripleNativo(p, rol)) {
            val skills = c.optJSONObject("skills") ?: JSONObject()
            skills.put("geral", agregarTriple(skills.optJSONArray("geral") ?: JSONArray()))
            val por = skills.optJSONObject("porMonstro") ?: JSONObject()
            por.keys().forEach { k ->
                por.optJSONObject(k)?.let { o ->
                    if (!o.optBoolean("herdar", true)) o.put("lista", agregarTriple(o.optJSONArray("lista") ?: JSONArray()))
                }
            }
            skills.put("porMonstro", por)
            c.put("skills", skills).put("modoDeAtaque", "skills-e-basico")
        }
        return c
    }

    /**
     * ¿Cambió algo de lo que decide la app? Se compara lo esencial y en orden fijo (el servidor puede
     * reordenar o agregar campos), para no guardar la config cada 5 min sin motivo.
     */
    fun distinta(a: JSONObject?, b: JSONObject): Boolean {
        a ?: return true
        fun apoyo(c: JSONObject) = c.optJSONObject("suporte")?.optJSONArray("lista")?.let { l ->
            (0 until l.length()).mapNotNull { l.optJSONObject(it) }.map { "${it.optInt("skillId")}:${it.optString("destino")}:${it.optString("gatilho")}:${it.optInt("limiar")}" }.sorted()
        } ?: emptyList()
        fun porMonstruo(c: JSONObject) = c.optJSONObject("skills")?.optJSONObject("porMonstro")?.let { pm ->
            pm.keys().asSequence().map { k -> k + "=" + (pm.optJSONObject(k)?.optJSONArray("lista")?.let { l -> (0 until l.length()).map { l.optJSONObject(it)?.optInt("skillId") } } ?: emptyList<Int?>()) }.sorted().toList()
        } ?: emptyList()
        fun vetados(c: JSONObject) = EditarConfig.evitadosDe(c).sorted()
        fun parte(c: JSONObject) = listOf(c.optBoolean("cacar",false), c.optJSONObject("postura")?.optString("tipo"), c.optJSONObject("postura")?.optBoolean("fallbackMelee"), c.optJSONObject("skills")?.optJSONArray("geral")?.let { a -> (0 until a.length()).map { a.optJSONObject(it)?.optInt("skillId") } } ?: emptyList<Int?>(), apoyo(c), porMonstruo(c), c.optString("modoDeAtaque"), c.optBoolean("curaComoAtaque"), vetados(c), EditarConfig.recogerDe(c).first,
            c.optJSONObject("justiceiro")?.let { j -> listOf(j.optBoolean("caraOuCoroa",true), j.optInt("moedasMinimas",4),j.optBoolean("aumentarPrecisao"),j.optBoolean("panico"),j.optBoolean("resistenciaFinal"),j.optBoolean("ataqueGatling")) })
        return parte(a) != parte(b)
    }
}
