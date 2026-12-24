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
    /** Buffs en los que el juego deja elegir a quién del grupo dárselos (`escolheDestinatario`). */
    val eligeDestinatario: Set<Int> = emptySet(),
    /** Lo que dice el servidor de cada habilidad (arma que pide, combo, costo…), por id. */
    val delJuego: Map<Int, SkillDelBot> = emptyMap(),
    /** Encantos de arma que en el mapa donde va a cazar NO convienen ([Encantos.queNoConvienen]): no se mantienen. */
    val sinEncantar: Set<Int> = emptySet(),
    /**
     * Las opciones de «Habilidades con costo» encendidas en su bot ([HabilidadesDeCosto.encendidas]): la habilidad de costo con la
     * suya apagada no sale, ni de golpe ni de apoyo (v1.303).
     */
    val costosEncendidos: Set<String> = HabilidadesDeCosto.DE_FABRICA,
    /**
     * Las habilidades que gastan un objeto que no lleva en la mochila, con el nombre de lo que les falta (v1.304): las trampas del
     * Cazador sin Trampa, la Barrera de Protección sin Gema Azul… El servidor no las deja salir, así que no van ni de ataque ni de apoyo
     * (GrinSluner tenía la Trampa Congelante en su lista de ataques sin llevar ninguna Trampa). Vacío = lleva todo, o no se sabe.
     */
    val sinObjeto: Map<Int, String> = emptyMap(),
) {
    val clase: String? get() = claseId?.let { SeguirBuild.CLASES[it] }
    fun tiene(id: Int) = (habilidades[id] ?: 0) > 0
    /** Qué tanto aguanta: HP con el peso de la VIT (DEF de VIT y regeneración). */
    val aguante: Double get() = hpMax * (1 + (atributos?.vit ?: 1) / 100.0)
}

/** Una habilidad de apoyo: qué es y si llega al grupo. */
data class HabilidadDeApoyo(val id: Int, val nombre: String, val tipo: String, val alGrupo: Boolean, val paraTanque: Boolean = false)

/** El grupo como lo ve el bot de quien apoya, con el papel de cada uno (null = no es de tus cuentas: no se sabe). */
data class GrupoDeApoyo(val miembros: List<Miembro>, val liderExterno: Boolean = false) {
    data class Miembro(val id: Long, val nombre: String, val yo: Boolean, val lider: Boolean, val rol: Rol?)
    fun nombres(ids: List<Long>): String = ids.map { id -> miembros.firstOrNull { it.id == id }?.nombre?.ifBlank { null } ?: "#$id" }.joinToString(" y ")
}

/**
 * Encantos de arma: cambian el elemento de TODOS los golpes físicos de quien lo recibe. Sirven o estorban según los
 * monstruos del mapa: Envenenar Arma contra no-muertos deja los golpes en casi nada (en gl_prison el asesino sacaba
 * 0 en 14 de 39 golpes, y el resto, cien de daño).
 */
object Encantos {
    /** Habilidad → elemento que le pone al arma (1 agua, 2 tierra, 3 fuego, 4 viento, 5 veneno, 6 sagrado). */
    val ELEMENTO = mapOf(138 to 5, 68 to 6, 280 to 3, 281 to 1, 282 to 4, 283 to 2)

    /**
     * Cuánto rinde pegar con [elemento] en vez de neutro en [mapa], promediado por cuántos hay de cada monstruo que se
     * caza (1 = igual; 1,25 = un 25 % más). Null si no se sabe qué hay en el mapa.
     */
    fun rinde(elemento: Int, mapa: String, d: DatosDelJuego, evitar: Set<Int> = emptySet()): Double? {
        val t = d.combate ?: return null
        var suma = 0.0; var peso = 0.0
        for ((id, n) in d.mapas[mapa]?.spawn ?: return null) {
            val m = d.monstruos[id] ?: continue
            if (m.jefe || id in evitar) continue
            suma += n * t.elemento(elemento, m.elemento, m.elementoNivel) / maxOf(1.0, t.elemento(0, m.elemento, m.elementoNivel).toDouble())
            peso += n
        }
        return if (peso <= 0) null else suma / peso
    }

    /** Los encantos que no hay que mantener en [mapa]: los que no ganan al menos un 5 % (o no se sabe qué hay). */
    fun queNoConvienen(mapa: String, d: DatosDelJuego, evitar: Set<Int> = emptySet()): Set<Int> =
        ELEMENTO.filter { (_, e) -> (rinde(e, mapa, d, evitar) ?: 0.0) < 1.05 }.keys
}

object CatalogoDeApoyo {
    /**
     * Lo que el juego ofrece como «apoyo» pero no se mantiene solo: esconderse (un personaje escondido no pelea ni
     * sigue al líder), revelar (gasta SP cada 10 s sin nada que revelar) y Santuario (gasta una Gema Azul cada vez).
     * Si lo quieres, se enciende a mano en el bot. Tampoco Berserk (359) ni Sacrificio del Mártir (368) de las trascendidas
     * (v1.239): el bot del juego las trae apagadas.
     */
    val NO_AUTOMATICOS = setOf(51, 135, 389, 24, 10, 70, 359, 368)

    /**
     * Por qué una habilidad aprendida NO está en el bot a propósito (null = no hay una razón fija: mirar el mapa o el rol).
     * Es lo que se muestra en pantalla, para que no parezca un olvido.
     */
    fun porQueNoVa(id: Int): String? = when (id) {
        51, 135, 389 -> "no se usa sola: escondido no pelea ni sigue al grupo"
        24, 10 -> "no se usa sola: gasta SP sin nada que revelar"
        70 -> "no se usa sola: gasta una Gema Azul cada vez"
        359 -> "no se usa sola: no deja beber pociones y al terminar deja el HP al mínimo"
        368 -> "no se usa sola: cada golpe cuesta HP"
        73 -> "con Assumptio no se pone: el juego quita una al poner la otra"
        137 -> "no se usa sola: solo sale estando escondido"
        67 -> "solo para magos: se da si hay uno en el grupo"
        500 -> "monedas: desde el nivel 4 se enciende sola si algo las gasta"
        506 -> "se mantiene sola con Cara o Cruz 4 o más"
        504, 505 -> "gasta monedas: se enciende a mano en el bot"
        in Encantos.ELEMENTO.keys -> "encanto de arma: solo en mapas donde ayuda"
        else -> null
    }

    /**
     * El bot recorre la lista de apoyo en orden (1, 2, 3…) y usa lo primero que toque: lo de arriba manda. Primero
     * curar, luego revivir y quitar estados, y al final los buffs, de más a menos importante.
     */
    private val ORDEN_BUFFS = listOf(34, 29, 74, 33, 73, 361, 66, 75, 67)
    fun prioridad(tipo: String, id: Int): Int = when (tipo) {
        "cura" -> if (id == 28) 0 else 1
        "ressurreicao" -> 10
        "limpeza" -> 20
        else -> 30 + (ORDEN_BUFFS.indexOf(id).takeIf { it >= 0 } ?: ORDEN_BUFFS.size)
    }
    /** Buffs que se pueden dejar de dar un rato si el SP está por acabarse (curar y Magnificat, nunca). */
    val PRESCINDIBLES = setOf(73, 361, 66, 75, 67, 33)

    /** A quién se le da un buff. */
    sealed class Destino {
        object Todos : Destino()
        object Nadie : Destino()
        object Lider : Destino()
        data class Nominal(val ids: List<Long>) : Destino()
    }

    /**
     * A quién le sirve cada buff: Kyrie al tanque (o al líder que juegas tú); Aumentar Agilidad a los que pelean;
     * Impositio a los que pegan con arma; Suffragium solo a magos. Lo demás, a todo el grupo.
     */
    fun destinoDe(id: Int, g: GrupoDeApoyo?): Destino {
        val m = g?.miembros.orEmpty()
        if (m.count { !it.yo } == 0) return Destino.Todos
        fun nominal(l: List<GrupoDeApoyo.Miembro>): Destino = when {
            l.isEmpty() -> Destino.Nadie
            l.size == m.size -> Destino.Todos
            else -> Destino.Nominal(l.map { it.id }.sorted())
        }
        return when (id) {
            73, 361 -> {
                val tanques = m.filter { it.rol == Rol.TANQUE && !it.yo }
                val cuerpo = m.filter { it.rol == Rol.CUERPO && !it.yo }
                when {
                    tanques.isNotEmpty() -> nominal(tanques)
                    g!!.liderExterno && m.any { it.lider && !it.yo } -> Destino.Lider
                    cuerpo.isNotEmpty() -> nominal(cuerpo)
                    else -> Destino.Todos
                }
            }
            29 -> nominal(m.filter { it.rol != Rol.APOYO })
            66 -> nominal(m.filter { it.rol != Rol.APOYO && it.rol != Rol.MAGO })
            67 -> nominal(m.filter { !it.yo && it.rol == Rol.MAGO })
            else -> Destino.Todos
        }
    }

    /** tipo: «cura» (gatillo hp), «buff» (mantener), «limpeza» (estados), «ressurreicao» (caídos). */
    val TABLA: Map<Int, HabilidadDeApoyo> = listOf(
        HabilidadDeApoyo(28, "Curar", "cura", true),
        HabilidadDeApoyo(70, "Santuario", "cura", true),
        HabilidadDeApoyo(34, "Bendición", "buff", true),
        HabilidadDeApoyo(29, "Aumentar AGI", "buff", true),
        HabilidadDeApoyo(33, "Ángelus", "buff", true),
        HabilidadDeApoyo(73, "Kyrie Eleison", "buff", true),
        HabilidadDeApoyo(74, "Magníficat", "buff", true),
        HabilidadDeApoyo(75, "Gloria", "buff", true),
        HabilidadDeApoyo(66, "Impositio Manus", "buff", true),
        HabilidadDeApoyo(67, "Suffragium", "buff", true),
        HabilidadDeApoyo(35, "Medicar", "limpeza", true),
        HabilidadDeApoyo(72, "Recuperación", "limpeza", true),
        HabilidadDeApoyo(54, "Resucitar", "ressurreicao", true),
        HabilidadDeApoyo(8, "Aguante", "buff", false, paraTanque = true),
        HabilidadDeApoyo(249, "Guardia", "buff", false, paraTanque = true),
        HabilidadDeApoyo(255, "Devoción", "buff", true, paraTanque = true),
        HabilidadDeApoyo(60, "Mandoble Acelerado", "buff", false),
        HabilidadDeApoyo(111, "Ráfaga de Adrenalina", "buff", true),
        HabilidadDeApoyo(112, "Perfección de Arma", "buff", true),
        HabilidadDeApoyo(113, "Propulsión Máxima", "buff", true),
        HabilidadDeApoyo(155, "Rugido de Batalla", "buff", false),
        HabilidadDeApoyo(45, "Mejorar Concentración", "buff", false),
        HabilidadDeApoyo(157, "Protección Arcana", "buff", false),
        HabilidadDeApoyo(319, "Tablatura Perfecta", "buff", true),
        HabilidadDeApoyo(320, "Asesino del Desierto", "buff", true),
        HabilidadDeApoyo(321, "Poema de Bragi", "buff", true),
        HabilidadDeApoyo(322, "Manzanas de Idun", "buff", true),
        HabilidadDeApoyo(327, "Ballet en Foco", "buff", true),
        HabilidadDeApoyo(329, "Beso de Diosa", "buff", true),
        HabilidadDeApoyo(330, "Servicio para Ti", "buff", true),
        // Las de las builds trascendidas (v1.239), por si el juego no las anuncia como apoyo: Aura de Espada del Lord Caballero,
        // Escudo Reflectante del Paladín, Visión Total del Francotirador (las tres, propias) y Assumptio del Sumo Sacerdote (al
        // tanque, como Kyrie: [destinoDe]).
        HabilidadDeApoyo(355, "Aura de Espada", "buff", false),
        HabilidadDeApoyo(252, "Escudo Reflectante", "buff", false),
        HabilidadDeApoyo(380, "Visión Total", "buff", false),
        HabilidadDeApoyo(361, "Assumptio", "buff", true),
    ).associateBy { it.id }

    /** Kyrie Eleison y Assumptio se quitan una a la otra en el juego: con Assumptio en la lista, Kyrie no va (v1.239). */
    const val KYRIE = 73
    const val ASSUMPTIO = 361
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
    /** Las builds de daño del Sacerdote: con ellas también ataca en grupo. */
    val BUILDS_DE_DANO = setOf("sacerdote-tu", "sacerdote-magnus", "sacerdote-batalha", "sacerdote-critico")

    /**
     * Si en grupo solo apoya, como lo decide [asignar]: el Acólito o el Sacerdote (o sus transclases) sin una build de daño
     * ([BUILDS_DE_DANO]). Solo, también ataca; para su espacio de las builds de puntos sigue siendo el apoyo (v1.290, [VagaDePelea.esApoyo]).
     */
    fun soloApoyaEnGrupo(clase: String?, buildId: String?): Boolean = clase in setOf("Acolyte", "Priest") && buildId !in BUILDS_DE_DANO
    private val DISTANCIA_ARMAS = setOf("Bow", "Revolver", "Rifle", "Gatling", "Shotgun", "Grenade", "Musical", "Whip")

    fun rolNatural(p: PerfilDeCombate): Pair<Rol, String> {
        val a = p.atributos ?: Atributos(1, 1, 1, 1, 1, 1)
        val mayor = maxOf(a.str, a.agi, a.dex, a.int)
        val clase = p.clase ?: "Novice"
        if (p.armaTipo in DISTANCIA_ARMAS && clase !in setOf("Bard", "Dancer")) return Rol.DISTANCIA to "usa arma a distancia (${p.armaTipo})"
        val build = p.buildId
        if (clase == "Priest" && build in BUILDS_DE_DANO)
            return Rol.APOYO_ATAQUE to "especialización de daño seleccionada"
        if (clase in setOf("Bard", "Dancer") && build in setOf("bardo-bragi", "bardo-defensivo", "odalisca-sp", "odalisca-control"))
            return Rol.APOYO to "especialización de apoyo seleccionada"
        return when (clase) {
            "Acolyte", "Priest" -> when {
                a.int >= a.str && p.tiene(28) && a.int >= 1.3 * max(a.str, a.agi) -> Rol.APOYO to "clase de apoyo con INT alta y Curar"
                else -> Rol.APOYO_ATAQUE to "clase de apoyo que también pega (FUE ${a.str}, INT ${a.int})"
            }
            "Mage", "Wizard" -> Rol.MAGO to "clase mágica"
            "Sage" -> if (a.str > a.int) Rol.CUERPO to "Sabio de batalla (FUE > INT)" else Rol.MAGO to "clase mágica"
            "Archer", "Hunter", "Gunslinger" -> Rol.DISTANCIA to "clase a distancia"
            "Bard", "Dancer" -> Rol.APOYO_ATAQUE to "canciones de apoyo y ataque a distancia"
            "Swordman", "Knight", "Crusader" -> when {
                a.vit >= mayor || (clase == "Crusader" && a.vit >= 0.8 * mayor) -> Rol.TANQUE to "VIT ${a.vit} es su atributo fuerte"
                else -> Rol.CUERPO to "pega cuerpo a cuerpo (FUE ${a.str})"
            }
            "Ninja" -> if (a.int >= a.str) Rol.MAGO to "Ninja de magia (INT alta)" else Rol.CUERPO to "Ninja de golpe"
            "Rogue" -> if (a.dex > a.str && p.armaTipo == "Bow") Rol.DISTANCIA to "Pícaro con arco" else Rol.CUERPO to "cuerpo a cuerpo"
            else -> if (a.vit >= mayor && a.vit >= 40) Rol.TANQUE to "VIT ${a.vit} es su atributo fuerte" else Rol.CUERPO to "cuerpo a cuerpo"
        }
    }

    /** [duo]: el dúo que toca en el grupo (v1.254; solo el Bardo o Ministril que lo empieza: su pareja no lo lleva en el bot). */
    data class Asignacion(val rol: Rol, val razon: String, val duo: Int? = null)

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
        grupo.filter { soloApoyaEnGrupo(it.clase, it.buildId) }.forEach { p ->
            out[p.nombre]?.takeIf { it.rol != Rol.APOYO }?.let { out[p.nombre] = Asignacion(Rol.APOYO, "sacerdote en grupo: solo cura y da buffs, no ataca") }
        }
        // El dúo (v1.254): con la pareja en el grupo lo toca el Bardo o el Ministril, como el perfil «Percepción Mental» del bot del juego
        // (la Bailarina o la Gitana solo le sirve de pareja). Si va en la rotación de ataque, el que era solo apoyo también ataca: el dúo
        // nace junto al monstruo y en «solo apoyo» el bot no usa la lista de ataque.
        Actuaciones.duoDelBot(grupo)?.let { d ->
            val a = out[d.bardo] ?: return@let
            val nota = "toca ${Actuaciones.NOMBRES[d.id] ?: "el dúo"} ${d.nivel} con ${d.pareja}"
            out[d.bardo] = if (d.enAtaque && a.rol == Rol.APOYO) Asignacion(Rol.APOYO_ATAQUE, "$nota: el dúo nace junto al monstruo, así que también ataca", d.id)
            else Asignacion(a.rol, "${a.razon}; $nota", d.id)
        }
        val danoSinApoyo = out.values.count { it.rol != Rol.APOYO }
        if (danoSinApoyo == 0 && !liderExterno) grupo.filterNot { it.soloApoyo }.maxByOrNull { it.atributos?.str ?: 0 }?.let { p -> out[p.nombre] = Asignacion(Rol.APOYO_ATAQUE, "nadie más mata: apoya y ataca", out[p.nombre]?.duo) }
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
    data class Plan(
        val porMonstruo: Map<Int, HabilidadOfensiva?>, val ahorroPct: Double, val razon: String,
        /** Para la lista general del bot (monstruos que no están en el plan): las que más tiempo ahorran en el mapa, en orden. */
        val general: List<HabilidadOfensiva> = emptyList(),
        /**
         * La de área que conviene cuando pelean 2 o más con el personaje, y contra qué monstruos (v1.337; vacío = ninguna). Va primera en
         * la lista de cada uno con la condición del bot del juego «Inimigos em luta com você: no mínimo 2» ([ConfigDeRol.aplicar]).
         */
        val enArea: Map<Int, HabilidadOfensiva> = emptyMap(),
    )

    /**
     * Cuánto más de vida se le cuenta al monstruo para aceptar un nivel menor ([nivelQueBasta]): el daño de cada uso va y viene (el ATQ
     * del arma, el MATQ entre su mínimo y su máximo), y un nivel que alcanza «justo» en promedio falla la mitad de las veces.
     */
    const val MARGEN_DE_NIVEL = 1.2

    /**
     * El nivel de [h] que basta contra el monstruo de [p] (v1.337): el menor gasto de SP con el que lo mata igual de rápido que con el
     * nivel aprendido (y, con [MARGEN_DE_NIVEL] más de vida, en los mismos usos). El bot del juego deja fijar el nivel de cada habilidad
     * en la lista de cada monstruo («Nível fixo»); con «aprendido», el Mago le lanza las Lanzas de Fuego 10 (30 de SP y 7 s de
     * lanzamiento) al que cae con las del 4 (18 de SP y 2,8 s). A igual gasto, el nivel más alto (más margen y más precisión).
     */
    fun nivelQueBasta(yo: Luchador, p: Pelea, h: HabilidadOfensiva, datos: DatosDelJuego, t: TablasDeCombate): HabilidadOfensiva {
        if (h.nivel <= 1) return h
        val entero = EstrategiaDeHabilidades.peleaCon(yo, p, h, t)
        if (!entero.segundos.isFinite() || !entero.sp.isFinite()) return h
        val duro = p.copy(monstruo = p.monstruo.copy(hp = kotlin.math.ceil(p.monstruo.hp * MARGEN_DE_NIVEL).toInt()))
        var mejor = h
        var sp = entero.sp
        for (n in h.nivel - 1 downTo 1) {
            val menor = datos.habilidad(h.id, n, h.nombre, h.clave) ?: continue
            val con = EstrategiaDeHabilidades.peleaCon(yo, p, menor, t)
            if (!con.segundos.isFinite() || con.segundos > entero.segundos + 1e-6 || con.sp > sp - 1e-6) continue
            if (EstrategiaDeHabilidades.peleaCon(yo, duro, menor, t).usos > entero.usos + 1e-6) continue
            mejor = menor; sp = con.sp
        }
        return mejor
    }

    /**
     * ¿Puede el bot usar [h] de verdad? Lo dice el servidor de cada habilidad: el arma que pide, si tiene costo (esas
     * solo salen con su opción encendida a mano), si es un combo que nace de otra habilidad, si pide un estado activo, y
     * las de moneda del pistolero sin «Cara o Cruz» al nivel 4. Configurar una que no puede salir deja al personaje
     * «con habilidades» que nunca gastan SP.
     */
    fun permitida(h: HabilidadOfensiva, arma: String, perfil: PerfilDeCombate?, apagadas: Set<Int> = emptySet()): Boolean {
        if (h.id in apagadas) return false
        // La que gasta un objeto que no lleva (la Trampa Congelante sin Trampa) no sale: el servidor no la deja (v1.304).
        if (perfil != null && h.id in perfil.sinObjeto) return false
        if (h.id in ReglasHabilidades.gastanMoneda && perfil != null && (perfil.habilidades[500] ?: 0) < 4) return false
        // Las de costo (Intimidación, Tarot del Destino, Despojo Total…) solo salen con su opción encendida en el bot (v1.303).
        if (perfil != null && HabilidadesDeCosto.apagada(h.id, perfil.delJuego[h.id], perfil.costosEncendidos)) return false
        val sk = perfil?.delJuego?.get(h.id) ?: return true
        if (!sk.saleConArmaConocida(arma) || sk.opcional.isNotBlank() || sk.pideEstado.isNotBlank()) return false
        // Combos: solo los que nacen del golpe básico (los demás piden la habilidad anterior en la lista).
        if (sk.comboPide.isNotEmpty() && "MO_TRIPLEATTACK" !in sk.comboPide) return false
        return true
    }

    fun elegir(
        mapa: String, yo: Luchador, datos: DatosDelJuego, catalogo: Catalogo?, evitar: Set<Int>,
        habilidades: List<HabilidadOfensiva>, spMax: Int, calibracion: Double = 1.0, spReservadoPct: Double = 0.0,
        /** Lo que dice el servidor de sus habilidades (null = no se sabe: no se filtra). */
        perfil: PerfilDeCombate? = null,
        /** Las que el jugador apagó en el bot («Por habilidad»): el bot las salta, no se eligen. */
        apagadas: Set<Int> = emptySet(),
    ): Plan? {
        val t = datos.combate ?: return null
        val r = MotorDeCaza.rendimiento(mapa, yo, datos, catalogo, evitar, Pociones.de(emptyList(), datos), calibracion, corregir = false) ?: return null
        val cuantos = datos.mapas[mapa]?.spawn?.toMap() ?: return null
        val total = r.peleas.sumOf { (cuantos[it.monstruo.id] ?: 1).toDouble() }.coerceAtLeast(1.0)
        val abatesHora = r.abatesHora
        val simulables = habilidades.filter { EstrategiaDeHabilidades.utilizable(yo, it, spMax) }
        val usables = simulables.filter { permitida(it, yo.armaTipo, perfil, apagadas) }
        // Presupuesto de SP por hora: lo que regeneras (y la Recuperación de SP mientras pelea, como en el motor: v1.186), menos lo que
        // se guarda para apoyo.
        val segPeleaHora = r.peleas.sumOf { p -> p.segundos * abatesHora * (cuantos[p.monstruo.id] ?: 1) / total }
        var presupuesto = (EstrategiaDeHabilidades.regenSp(spMax, yo.atributos.int) * yo.multRegenSp * 3600 +
            EstrategiaDeHabilidades.regenSpHabilidad(yo.nivelRecuperarSp, spMax) * segPeleaHora) * (1 - spReservadoPct)
        /** [h]: la que más ahorra por punto de SP; [rapida]: la que más rápido mata (si es otra). */
        data class Opcion(val mob: Int, val h: HabilidadOfensiva, val ahorroHora: Double, val spHora: Double,
            val rapida: HabilidadOfensiva, val ahorroRapida: Double, val spRapida: Double)
        val opciones = ArrayList<Opcion>()
        val ahorroPorHabilidad = HashMap<Int, Double>()
        var segBasicoHora = 0.0
        for (p in r.peleas) {
            val frac = (cuantos[p.monstruo.id] ?: 1) / total
            val porHora = abatesHora * frac
            segBasicoHora += p.segundos * porHora
            if (p.golpes <= 2.2) continue
            val evals = usables.filter { h -> ReglasHabilidades.sirveContra(perfil?.delJuego?.get(h.id)?.soloContra.orEmpty(), p.monstruo) }
                .map { h -> val (seg, sp) = EstrategiaDeHabilidades.pelea(yo, p, h, t); Triple(h, seg, sp) }
                .filter { it.second < p.segundos * 0.97 }
            if (evals.isEmpty()) continue
            evals.forEach { (h, seg, _) -> ahorroPorHabilidad[h.id] = (ahorroPorHabilidad[h.id] ?: 0.0) + (p.segundos - seg) * porHora }
            val mejor = evals.maxBy { (p.segundos - it.second) / max(1.0, it.third) }
            val rapida = evals.minBy { it.second }
            opciones += Opcion(p.monstruo.id, mejor.first, (p.segundos - mejor.second) * porHora, mejor.third * porHora,
                rapida.first, (p.segundos - rapida.second) * porHora, rapida.third * porHora)
        }
        val elegido = HashMap<Int, HabilidadOfensiva?>()
        r.peleas.forEach { elegido[it.monstruo.id] = null }
        var ahorro = 0.0
        // Del más rentable al menos rentable, hasta gastar el SP que regenera. El último entra aunque no alcance para
        // todos sus encuentros: con «skills-e-basico» el bot usa la habilidad mientras tenga SP y si no, golpea normal.
        // (Sin esto, si la mejor opción ya costaba más que lo que regenera, ningún monstruo tenía habilidad y el
        // personaje quedaba en solo golpe básico: un espadachín de INT baja nunca usaba Golpe Fuerte.)
        val dadas = ArrayList<Opcion>()
        for (o in opciones.sortedByDescending { it.ahorroHora / max(1.0, it.spHora) }) {
            if (presupuesto <= 0) break
            elegido[o.mob] = o.h
            ahorro += o.ahorroHora * min(1.0, presupuesto / max(1.0, o.spHora))
            presupuesto -= o.spHora
            dadas += o
        }
        // Si sobra SP, se cambia a la que más rápido mata donde la diferencia de SP todavía cabe (el SP sin usar se pierde).
        for (o in dadas.filter { it.rapida.id != it.h.id && it.ahorroRapida > it.ahorroHora }.sortedByDescending { it.ahorroRapida - it.ahorroHora }) {
            val extra = o.spRapida - o.spHora
            if (presupuesto <= 0 || extra > presupuesto) continue
            elegido[o.mob] = o.rapida
            ahorro += o.ahorroRapida - o.ahorroHora
            presupuesto -= extra
        }
        // v1.337: contra cada uno, el nivel que basta (mismo tiempo, menos SP). La elección de arriba no cambia: solo gasta menos.
        val peleaDe = r.peleas.associateBy { it.monstruo.id }
        val aprendido = usables.associate { it.id to it.nivel }
        elegido.keys.toList().forEach { mob -> elegido[mob]?.let { h -> peleaDe[mob]?.let { p -> elegido[mob] = nivelQueBasta(yo, p, h, datos, t) } } }
        // v1.337: la de área, para cuando pelean 2 o más con él. Solo una que no sea ya la elegida contra alguno a solas (el Golpe
        // Expansivo del Caballero se queda como está: siempre). Con λ otros alrededor en promedio ([DanoEnArea.otros]), 2 o más se juntan en
        // la parte 1 − e^−λ de las peleas y ahí son 1 + λ/(1 − e^−λ): conviene contra el monstruo al que, uno por uno, se tarda más que
        // en tumbarlos juntos con ella. Juntos: cada uso le pega a todos, y los golpes normales de entre un uso y otro, a uno solo (se
        // reparten). Con el SP justo (ya no queda presupuesto), además tiene que rendir por punto de SP al menos lo que la de a solas (o,
        // donde va golpe normal, lo que la que menos rinde del plan).
        fun rinde(p: Pelea, h: HabilidadOfensiva): Double =
            EstrategiaDeHabilidades.pelea(yo, p, h, t).let { (seg, sp) -> if (seg.isFinite() && sp.isFinite()) (p.segundos - seg) / max(1.0, sp) else 0.0 }
        val solas = elegido.values.filterNotNull().map { it.id }.toSet()
        val pisoDeSp = if (presupuesto > 0) 0.0 else elegido.entries.mapNotNull { (mob, h) -> h?.let { peleaDe[mob]?.let { p -> rinde(p, it) } } }.minOrNull() ?: 0.0
        var enArea: Map<Int, HabilidadOfensiva> = emptyMap()
        var ahorroArea = 0.0
        val pSuma = MotorDeCaza.agresivos(mapa, datos).pSuma
        for (a in usables.filter { DanoEnArea.deArea(yo, it) && it.id !in solas }) {
            val lambda = DanoEnArea.otros(a, mapa, datos, pSuma)
            if (lambda < 0.05) continue
            val p2 = 1 - kotlin.math.exp(-lambda)
            val juntos = 1 + lambda / p2
            val ritmo = EstrategiaDeHabilidades.ritmo(yo, a)
            val spUso = EstrategiaDeHabilidades.spDe(yo, a)
            val contra = HashMap<Int, HabilidadOfensiva>()
            var gana = 0.0
            for (p in r.peleas) {
                if (!ReglasHabilidades.sirveContra(perfil?.delJuego?.get(a.id)?.soloContra.orEmpty(), p.monstruo)) continue
                if (!EstrategiaDeHabilidades.pelea(yo, p, a, t).first.isFinite()) continue
                val porUso = EstrategiaDeHabilidades.danoPorUso(yo, p, a, t)
                if (porUso <= 0.0) continue
                val usos = kotlin.math.ceil(p.monstruo.hp / (porUso + ritmo.basicos * p.danoPorGolpe / juntos))
                // El último uso no espera si la habilidad sola ya los tumba; si hacen falta los golpes de después, el ciclo entero.
                val segJuntos = if (usos * porUso >= p.monstruo.hp) (usos - 1) * ritmo.ciclo + min(ritmo.ciclo, max(ritmo.lanzamiento, yo.intervaloSeg)) else usos * ritmo.ciclo
                val sola = elegido[p.monstruo.id]
                val aSolas = sola?.let { EstrategiaDeHabilidades.pelea(yo, p, it, t).first }?.takeIf { it.isFinite() && it < p.segundos } ?: p.segundos
                if (segJuntos >= aSolas * juntos * 0.97) continue
                if (presupuesto <= 0 && (p.segundos * juntos - segJuntos) / max(1.0, usos * spUso) < (sola?.let { rinde(p, it) } ?: pisoDeSp)) continue
                contra[p.monstruo.id] = a
                gana += p2 * (aSolas * juntos - segJuntos) / juntos * abatesHora * (cuantos[p.monstruo.id] ?: 1) / total
            }
            if (gana > ahorroArea) { ahorroArea = gana; enArea = contra }
        }
        ahorro += ahorroArea
        // La lista general (monstruos que no están en el plan): primero la más usada del plan, luego las que más ahorran.
        val usadas = elegido.values.filterNotNull().groupingBy { it.id }.eachCount()
        val orden = usables.filter { (ahorroPorHabilidad[it.id] ?: 0.0) > 0 }
            .sortedWith(compareBy<HabilidadOfensiva>({ -(usadas[it.id] ?: 0) }, { -(ahorroPorHabilidad[it.id] ?: 0.0) }))
        // Sin recarga propia, la mejor está siempre lista: meter más en la lista solo hace que el bot las «pruebe» contra
        // cada monstruo y se quede sin SP (en vivo el Cruzado gastó SP en 8 Escudos Bumerán de 250 de daño teniendo Crux
        // Divinum de 2.200, y quedó en 3 de SP). Entran más solo para llenar la recarga de la primera, y una de otro
        // elemento por si la primera no hiere a un monstruo que no estaba en el plan.
        val general = if (usadas.isEmpty()) emptyList() else orden.firstOrNull()?.let { p ->
            (listOf(p) + if (p.recarga > 0) orden.drop(1) else orden.drop(1).filter { it.elemento != p.elemento }.take(1)).take(5)
        } ?: emptyList()
        val pct = if (segBasicoHora > 0) ahorro / segBasicoHora * 100 else 0.0
        val nombre = { id: Int -> datos.monstruos[id]?.nombre ?: "#$id" }
        // «Nv 4 de 10»: el nivel que basta, cuando no es el aprendido.
        val nv = { h: HabilidadOfensiva -> "Nv ${h.nivel}" + (aprendido[h.id]?.takeIf { it > h.nivel }?.let { " de $it" } ?: "") }
        val conArea = enArea.values.firstOrNull()?.let { a -> " · con 2 o más enemigos, ${a.nombre} ${nv(a)}" +
            (if (enArea.size < elegido.size) " (${enArea.keys.map(nombre).sorted().joinToString(", ")})" else "") }.orEmpty()
        val razon = if (elegido.values.all { it == null } && enArea.isEmpty())
            when {
                habilidades.isEmpty() -> "golpe normal: no hay ataques aprendidos que el motor pueda simular"
                simulables.isEmpty() -> "golpe normal: las habilidades no son compatibles con el arma, SP máximo o MATQ"
                usables.isEmpty() -> "golpe normal: el bot no puede usar sus ataques ahora (" + simulables.joinToString(", ") { "${it.nombre}: ${porQueNo(it, yo.armaTipo, perfil, apagadas)}" } + ")"
                opciones.isEmpty() -> "golpe normal: las habilidades no ahorran tiempo en este mapa"
                else -> "golpe normal: no queda presupuesto de SP para atacar"
            }
        else elegido.entries.sortedBy { nombre(it.key) }.joinToString(" · ") { (id, h) -> "${nombre(id)}: ${h?.let { "${it.nombre} ${nv(it)}" } ?: "golpe normal"}" } + conArea +
            " (reducción estimada del tiempo de combate ${"%.0f".format(pct)}%)"
        return Plan(elegido, pct, razon, general, enArea)
    }

    /** Por qué el bot no puede usar [h] (para el Registro). */
    fun porQueNo(h: HabilidadOfensiva, arma: String, perfil: PerfilDeCombate?, apagadas: Set<Int> = emptySet()): String {
        val sk = perfil?.delJuego?.get(h.id)
        return when {
            h.id in apagadas -> "la apagaste en el bot"
            perfil != null && h.id in perfil.sinObjeto -> "gasta ${perfil.sinObjeto[h.id]} y no lleva"
            h.id in ReglasHabilidades.gastanMoneda && perfil != null && (perfil.habilidades[500] ?: 0) < 4 -> "gasta monedas y Cara o Cruz está bajo el nivel 4"
            sk != null && sk.armaNoSirve -> "no sale con el arma equipada"
            perfil != null && HabilidadesDeCosto.apagada(h.id, sk, perfil.costosEncendidos) -> HabilidadesDeCosto.AVISO
            sk != null && !sk.saleConArmaConocida(arma) -> "pide ${sk.armas.joinToString(" o ")} y lleva $arma"
            sk != null && sk.opcional.isNotBlank() -> "tiene costo: se enciende a mano en el bot"
            sk != null && sk.pideEstado.isNotBlank() -> "pide el estado ${sk.pideEstado} activo"
            sk != null && sk.comboPide.isNotEmpty() -> "es un combo que sale después de ${sk.comboPide.joinToString(" o ") { c ->
                perfil.delJuego.values.firstOrNull { it.clave == c }?.nombre?.let(Recogidas::comoEnElJuego) ?: c }}"
            else -> "sin motivo conocido"
        }
    }
}

/** Arma la config del bot para un papel: postura, lista de apoyo, habilidad por monstruo y curar como ataque. */
object ConfigDeRol {
    /** Resumen legible de la lista de apoyo armada (para el Registro). */
    fun resumenApoyo(lista: List<JSONObject>, p: PerfilDeCombate, grupo: GrupoDeApoyo? = null): String = lista.joinToString(", ") { o ->
        val id = o.optInt("skillId")
        val n = p.nombres[id] ?: CatalogoDeApoyo.TABLA[id]?.nombre ?: "#$id"
        val d = o.optJSONObject("destinatarios")
        val quien = when {
            o.optString("destino") != "grupo" -> "él mismo"
            d?.optString("modo") == "lider" -> "el líder"
            d?.optString("modo") == "ambos" -> "él y el líder"
            d?.optString("modo") == "nominal" -> d.optJSONArray("membros")?.let { a -> (0 until a.length()).map { a.optLong(it) } }?.let { ids -> grupo?.nombres(ids) ?: "${ids.size} elegidos" } ?: "elegidos"
            else -> "grupo"
        }
        n + " → " + quien + (if (!o.optBoolean("ativa", true)) " [en pausa por SP]" else "") + when (o.optString("gatilho")) {
            "hp" -> " al ${o.optInt("limiar")}% de HP"; "status" -> " (estados)"; "morto" -> " (caídos)"
            "sp" -> " (intercambio de SP: el aliado bajo el ${o.optInt("limiar")}% y tu SP sobre el ${o.optInt("meuSpAcima", 80)}%)"
            "contra-mvp" -> " (contra MVP)"; "parado-lutando" -> " (quieto luchando hace 5 s)"; "entre-alvos" -> " (solo entre objetivos)"
            else -> if (o.optBoolean("semprePedir")) " (siempre que falte)" else " (mantener)"
        }
    }

    /** Los tipos de apoyo del juego (`eU` de su menú): buff, cura, limpieza, resurrección y SP (v1.303). */
    val TIPOS = setOf("buff", "cura", "limpeza", "ressurreicao", "sp")

    /**
     * El gatillo con que el menú del juego pone un apoyo (`adicionarSuporte`, v1.303): curar al bajar el HP, estados, caídos, SP del
     * aliado; los buffs se mantienen, salvo los campos del Sabio (Volcán, Diluvio, Vendaval y Área de Protección: «contra MVP», no
     * gastar gemas en cada vuelta) y los de sigilo («solo entre objetivos»: al ir al siguiente; el primer golpe lo quita).
     */
    fun gatilloDelJuego(tipo: String, sk: SkillDelBot?): String = when (tipo) {
        "cura" -> "hp"; "limpeza" -> "status"; "ressurreicao" -> "morto"; "sp" -> "sp"
        else -> when {
            sk?.campoDelSabio == "elemental" || sk?.campoDelSabio == "terreno" -> "contra-mvp"
            sk?.sigilo == true -> "entre-alvos"
            else -> "manter"
        }
    }

    /**
     * Las habilidades de apoyo aprendidas que convienen para [rol]. [duo]: el dúo que le toca tocar en el grupo
     * ([DecisorDeRoles.Asignacion.duo]); va aquí si su servidor lo anuncia como apoyo (si lo acepta como ataque, va en la rotación).
     */
    fun apoyos(p: PerfilDeCombate, rol: Rol, enGrupo: Boolean, hayTanque: Boolean, grupo: GrupoDeApoyo? = null, duo: Int? = null): List<JSONObject> {
        val out = ArrayList<Pair<Int, JSONObject>>()
        for ((id, nivel) in p.habilidades) {
            if (nivel <= 0) continue
            // No automatizar un buff exclusivo de otra arma ni Resistência Final, que puede inmovilizar.
            if (!ReglasHabilidades.compatibleArma(id, p.armaTipo) || id == 504) continue
            // Lo que el servidor dice que no sale con esta arma, o que tiene costo (se enciende a mano), tampoco.
            val delJuego = p.delJuego[id]
            if (delJuego != null && (!delJuego.saleConArmaConocida(p.armaTipo) || delJuego.opcional.isNotBlank())) continue
            // Las «Habilidades con costo» (v1.303): con su opción apagada el bot del juego no las usa y su menú no las ofrece; con ella
            // encendida (la enciendes tú: vienen apagadas, salvo los espíritus y Kaizel) van como las pondría el menú, aunque la app no
            // las ponga sola (Berserk, Sacrificio del Mártir, Sigilo).
            val opcion = HabilidadesDeCosto.opcionDe(id, delJuego)
            if (opcion != null && opcion !in p.costosEncendidos) continue
            if (id in ReglasHabilidades.duos || id in ReglasHabilidades.control) continue
            // Tampoco la que gasta un objeto que no lleva (v1.304): el servidor no la deja salir.
            if ((id in CatalogoDeApoyo.NO_AUTOMATICOS && opcion == null) || id in p.sinEncantar || id in p.sinObjeto) continue
            // El servidor rechazó suporte.lista del pistolero en v109. Monedas y precisión
            // pertenecen a la gestión especial nativa, no a la lista genérica de buffs.
            if (id in ReglasHabilidades.monedasNativas) continue
            // Las canciones se programan solo si el juego anuncia soporte, con grupo e instrumento/látigo.
            if (id in ReglasHabilidades.canciones && (!enGrupo || p.apoyosDelJuego[id]?.first != "buff")) continue
            // Lo que dice el juego de la habilidad manda; la tabla propia completa lo que no diga (p. ej. si es para el tanque).
            val propia = CatalogoDeApoyo.TABLA[id]
            val juego = p.apoyosDelJuego[id]?.takeIf { it.first in TIPOS }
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
            // «Intercambio de SP» (Exhalación del Alma, nota 1.1.3): solo en el grupo, con el aliado que gana con el cambio.
            if (h.tipo == "sp" && !enGrupo) continue
            val destino = if (soloGrupo || h.tipo == "sp" || (h.alGrupo && enGrupo)) "grupo" else "eu"
            val gatillo = gatilloDelJuego(h.tipo, delJuego)
            val o = JSONObject().put("skillId", id).put("nivel", "aprendido").put("destino", destino).put("gatilho", gatillo)
                // Con tanque en el grupo se cura antes: el tanque recibe los golpes de todos y baja rápido. El de SP, como el juego: el
                // aliado bajo el 30 % y tu SP sobre el 80 %.
                .put("limiar", when (h.tipo) { "cura" -> limiarDeCura(rol, enGrupo && hayTanque); "sp" -> 30; else -> 0 })
            if (h.tipo == "sp") o.put("meuSpAcima", 80)
            // «Todo el grupo» lo da el destino «grupo»; con «destinatarios» el juego deja elegir líder, ambos o por nombre
            // (solo en los buffs que él marca): así no se gasta SP ni tiempo en quien no lo aprovecha.
            if (destino == "grupo" && h.tipo == "buff" && id in p.eligeDestinatario) {
                when (val d = CatalogoDeApoyo.destinoDe(id, grupo)) {
                    CatalogoDeApoyo.Destino.Nadie -> continue
                    CatalogoDeApoyo.Destino.Lider -> o.put("destinatarios", JSONObject().put("modo", "lider"))
                    is CatalogoDeApoyo.Destino.Nominal -> o.put("destinatarios", JSONObject().put("modo", "nominal").put("membros", JSONArray(d.ids)))
                    CatalogoDeApoyo.Destino.Todos -> Unit
                }
            }
            out += CatalogoDeApoyo.prioridad(h.tipo, id) to o
        }
        // El dúo del grupo (v1.254), si su servidor lo anuncia como apoyo: se mantiene, a quien diga el juego.
        if (duo != null && enGrupo && (p.habilidades[duo] ?: 0) > 0 && Actuaciones.lugarEnElBot(p, duo) == false) {
            val alGrupo = p.delJuego[duo]?.alGrupo == true
            out += CatalogoDeApoyo.prioridad("buff", duo) to JSONObject().put("skillId", duo).put("nivel", "aprendido")
                .put("destino", if (alGrupo) "grupo" else "eu").put("gatilho", "manter").put("limiar", 0)
        }
        // Kyrie y Assumptio se quitan una a la otra (v1.239): con Assumptio puesta, Kyrie fuera (si no, cada vuelta quitaba la otra y se
        // iba el SP). Assumptio reduce a la mitad todo el daño; Kyrie solo para unos golpes.
        if (out.any { it.second.optInt("skillId") == CatalogoDeApoyo.ASSUMPTIO }) out.removeAll { it.second.optInt("skillId") == CatalogoDeApoyo.KYRIE }
        // En el orden en que el bot debe usarlas (sortedBy es estable: a igual prioridad, el orden del servidor).
        return out.sortedBy { it.first }.map { it.second }
    }

    /** Los gatillos que el menú del juego deja cambiar en los campos del Sabio («contra MVP» o «quieto luchando hace 5 s»). */
    private val GATILLOS_DE_CAMPO = setOf("contra-mvp", "parado-lutando")

    /**
     * Lo que elegiste en el menú del juego para [o] y la app no decide (v1.303): cuándo va un campo del Sabio (y «solo con el elemento
     * correcto»), cuándo el sigilo («solo entre objetivos» o «siempre que falte») y los % del intercambio de SP. La app los pone como el
     * menú al agregarlos y después no los toca.
     */
    private fun conservarEleccion(o: JSONObject, antes: JSONObject) {
        val g = o.optString("gatilho")
        val gAntes = antes.optString("gatilho")
        when {
            g in GATILLOS_DE_CAMPO && gAntes in GATILLOS_DE_CAMPO -> {
                o.put("gatilho", gAntes)
                if (antes.has("elementoCerto")) o.put("elementoCerto", antes.opt("elementoCerto"))
            }
            g == "entre-alvos" && gAntes == "manter" && antes.optBoolean("semprePedir") -> o.put("gatilho", "manter").put("semprePedir", true)
            g == "sp" && gAntes == "sp" -> {
                o.put("limiar", antes.optInt("limiar", o.optInt("limiar")))
                if (antes.has("meuSpAcima")) o.put("meuSpAcima", antes.optInt("meuSpAcima", 80))
            }
        }
    }

    /**
     * Reserva de SP de quien apoya: con 25 % o menos deja en pausa los buffs prescindibles (Kyrie, Impositio, Gloria,
     * Suffragium, Angelus) para que el SP alcance para curar; vuelven al pasar de 50 %. Devuelve si quedó en pausa.
     */
    fun reservarApoyo(c: JSONObject, anterior: JSONObject?, sp: Int?, max: Int): Boolean {
        val lista = c.optJSONObject("suporte")?.optJSONArray("lista") ?: return false
        val entradas = (0 until lista.length()).mapNotNull { lista.optJSONObject(it) }
        val curo = entradas.any { it.optString("gatilho") == "hp" && it.optString("destino") == "grupo" }
        val prescindibles = entradas.filter { it.optString("gatilho") == "manter" && it.optInt("skillId") in CatalogoDeApoyo.PRESCINDIBLES }
        if (!curo || prescindibles.isEmpty() || sp == null || max <= 0 || sp < 0 || sp > max) return false
        val pct = 100.0 * sp / max
        val estabaEnPausa = anterior?.optJSONObject("suporte")?.optJSONArray("lista")?.let { a ->
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.any { it.optInt("skillId") in CatalogoDeApoyo.PRESCINDIBLES && !it.optBoolean("ativa", true) }
        } == true
        val pausa = pct <= 25 || (pct < 50 && estabaEnPausa)
        if (pausa) prescindibles.forEach { it.put("ativa", false) }
        return pausa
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
     * ¿Se cambia el % de HP de la poción de [actual] a [objetivo]? Subirlo, siempre (aunque sea 5); bajarlo, solo con 10 o más de
     * diferencia (para no ir y venir). Antes los dos pedían 10 o más, y como los mínimos de cada papel son 35 y 45 % y la
     * simulación va de 10 en 10, una subida necesaria de 35 a 40 (o de 45 a 50) nunca se hacía.
     */
    fun cambiarUmbral(actual: Int, objetivo: Int): Boolean = objetivo > actual || actual - objetivo >= 10

    /**
     * Si el bot de un acompañante con papel [rol] caza («cacar»): todos menos el que solo apoya; en su prueba de clase (sola o con el
     * grupo cazándola) también ese. Antes solo se apagaba al de apoyo y nada lo volvía a encender: al quedarse solo (el líder en su praça,
     * o fuera del grupo) su papel pasaba a «apoyo y ataque» pero seguía con la caza apagada, parado y sin EXP (MageSmu en la Alcantarilla).
     */
    fun caza(rol: Rol?, enPrueba: Boolean, atacaEnGrupo: Boolean): Boolean = enPrueba || atacaEnGrupo || rol != Rol.APOYO

    /**
     * Pociones de HP del bot: las que ya tiene la config más las que lleva en la mochila (si se acaba una, toma
     * otra), y el % mínimo de su papel. Null si ya está así o no tiene pociones.
     */
    fun pociones(c: JSONObject, rol: Rol, enGrupo: Boolean, mochila: List<Int>, hpMax: Int = 0, vit: Int = 1, precio: (Int) -> Int? = { null },
                 extraPct: Int = 0): JSONObject? {
        val (act, umbral) = EditarConfig.pocionesDe(c, "pocoesHp")
        val enMochila = mochila.filter { it in Pociones.CURA }.distinct()
        // En el orden en que debe tomarlas: primero las del tamaño justo para su HP (el bot toma la primera que tenga).
        val bono = Pociones.bono(vit, extraPct)
        // La Compacta que ya no lleva sale de la lista (v1.220): la tienda la pone cuando la compra y no debe ocupar uno de los 6 lugares.
        val vigentes = act.filter { it !in Pociones.COMPACTA.values || it in enMochila }
        val items = Pociones.ordenar((vigentes + enMochila).distinct(), hpMax, { (Pociones.CURA[it] ?: 0) * bono }, precio = precio).take(6)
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

    /**
     * Reserva de SP: parar ataques activos al 20%, reanudar al 45%; no quitar buffs ni curación. Solo si hay para qué guardar
     * SP (apoyos que mantener o curar como ataque): quien solo ataca no la necesita —el bot del juego ya golpea normal cuando
     * se le acaba el SP— y la pausa lo dejaba hasta 5 min a golpes con el SP lleno (un pistolero con Rastrear el Objetivo
     * pega 17 veces más con la habilidad). [reanudar]: levantar una pausa vieja (cuando no hubo plan que reescribiera el modo).
     */
    fun reservarSp(c: JSONObject, anterior: JSONObject, sp: Int?, max: Int, reanudar: Boolean = true): Boolean {
        if (sp == null || max <= 0 || sp < 0 || sp > max) return false
        val pct = 100.0 * sp / max
        // Solo lo que sostiene a otros (o cura): un buff propio de quien pega (Concentrar del arquero) no vale frenar sus
        // ataques; con la pausa, el arquero de 67 de SP pasaba minutos sin Ráfaga de Flechas por guardar para Concentrar.
        val guardaPara = guardaPara(c)
        val ataqueActivo = EditarConfig.modo(c) != "apenas-basico" || c.optBoolean("curaComoAtaque")
        if (!ataqueActivo) {
            // Una pausa de la reserva la levanta [aplicar] al reescribir el modo con el plan; sin plan (mapa fuera de los datos,
            // todos ignorados) el modo pausado quedaba para siempre aunque el SP se llenara. Con las listas de ataque intactas
            // y SP de sobra (o sin nada para qué guardarlo), se vuelve a atacar.
            if (reanudar && (pct >= 45 || !guardaPara) && LecturaCombate.ataques(c, incluirPausados = true).isNotEmpty()) c.put("modoDeAtaque", "skills-e-basico")
            return false
        }
        if (!guardaPara) return false
        // v1.337: con «Guardar SP para os buffs» ya puesto en el servidor ([guardarSp]), lo hace el bot del juego al instante y esta
        // pausa sobra. Se queda para curar como ataque (no se sabe si el servidor la cuenta como ataque) y mientras el servidor no lo tenga.
        if (guardaSp(anterior) && !c.optBoolean("curaComoAtaque")) return false
        val pausa = pct <= 20 || (pct < 45 && EditarConfig.modo(anterior) == "apenas-basico" && !anterior.optBoolean("curaComoAtaque"))
        if (pausa) c.put("modoDeAtaque", "apenas-basico").put("curaComoAtaque", false)
        return pausa
    }

    /**
     * Ataque con monedas: delegar su disponibilidad y reserva al bot nativo, no al simulador de DPS. No con la Secuencia Frenética
     * aprendida (v1.303; nota 1.1.10 del juego: «O Ataque Triplo sai do kit, porque rende menos que a Rajada Certeira», y su menú avisa
     * «hace menos daño que la Secuencia Frenética y le quita el turno»).
     */
    fun tripleNativo(p: PerfilDeCombate, rol: Rol): Boolean =
        rol != Rol.APOYO && (p.habilidades[500] ?: 0) >= 4 && p.tiene(502) && 502 in p.ataquesDelJuego &&
            ReglasHabilidades.compatibleArma(502, p.armaTipo) && !p.tiene(SECUENCIA_FRENETICA)

    /** Secuencia Frenética (GS_RAPIDSHOWER). */
    const val SECUENCIA_FRENETICA = 515
    /** Puño Supremo de Asura (MO_EXTREMITYFIST): gasta todo el SP; la app nunca lo pone sola. */
    const val ASURA = 271
    /**
     * Qué eslabón va después de cada uno cuando hay más de uno (el kit del Maestro del juego, nota 1.0.12: Golpe Furioso Cuádruple →
     * Remate Furioso → Combo Demoledor «en un solo lugar»; el Puño Glaciar solo sin el Combo Demoledor).
     */
    private val ORDEN_DE_COMBOS = listOf("MO_COMBOFINISH", "CH_CHAINCRUSH", "CH_TIGERFIST")

    /**
     * El combo que el bot de [p] puede encadenar después de [clave] (null = ninguno; v1.303): aprendido, que el servidor admite en su
     * bot, no apagado, con el arma que lleva, sin estado que pedir y con su opción de costo, si la tiene. Nunca el Puño Supremo de Asura.
     */
    fun siguienteCombo(clave: String, p: PerfilDeCombate, apagadas: Set<Int> = emptySet()): SkillDelBot? =
        p.delJuego.values.filter { sk ->
            clave in sk.comboPide && sk.id != ASURA && p.tiene(sk.id) && sk.id in p.ataquesDelJuego && sk.id !in apagadas &&
                sk.pideEstado.isBlank() && sk.opcional.isBlank() && sk.saleConArmaConocida(p.armaTipo) &&
                !HabilidadesDeCosto.apagada(sk.id, sk, p.costosEncendidos)
        }.minWithOrNull(compareBy<SkillDelBot>({ ORDEN_DE_COMBOS.indexOf(it.clave).let { i -> if (i < 0) Int.MAX_VALUE else i } }, { it.id }))

    /**
     * [lista] con los combos que siguen a lo que ya tiene, hasta [tope] (v1.303). El bot del juego usa un combo solo justo después del
     * eslabón anterior, y solo si también está en la lista («Só sai depois da habilidade anterior do combo: ponha ela na lista»): antes la
     * app ponía el Golpe Furioso Cuádruple del Monje y nunca el Remate Furioso, que pega más por cada punto de SP.
     */
    fun conCombos(lista: JSONArray, p: PerfilDeCombate, apagadas: Set<Int>, tope: Int): JSONArray {
        val ids = (0 until lista.length()).mapNotNull { lista.optJSONObject(it)?.optInt("skillId")?.takeIf { id -> id > 0 } }.toMutableList()
        var i = 0
        while (i < ids.size && lista.length() < tope) {
            val sigue = p.delJuego[ids[i]]?.clave?.let { siguienteCombo(it, p, apagadas) }
            if (sigue != null && sigue.id !in ids) {
                ids += sigue.id
                lista.put(JSONObject().put("skillId", sigue.id).put("nivel", "aprendido"))
            }
            i++
        }
        return lista
    }

    private fun agregarTriple(lista: JSONArray): JSONArray {
        if ((0 until lista.length()).any { lista.optJSONObject(it)?.optInt("skillId") == 502 } || lista.length() >= 5) return lista
        return lista.put(JSONObject().put("skillId", 502).put("nivel", "aprendido"))
    }

    /** La condición del bot del juego «Inimigos em luta com você» (`skills.porSkill[id].condicoes`): «no mínimo» y «no máximo». */
    const val ENEMIGOS_MIN = "inimigosMin"
    const val ENEMIGOS_MAX = "inimigosMax"

    /**
     * Las condiciones de las habilidades del plan (v1.337), como las guarda el bot del juego («Por habilidade › Condições»): la de área
     * solo con 2 o más enemigos peleando con el personaje (el juego cuenta también a los que están junto al objetivo, con la vida al 70 % o
     * más), y la de a solas, solo con 1, cuando la de área la acompaña en todas las listas donde está (si no, se quedaría sin salir contra
     * 2 o más donde la de área no conviene). A la que el plan usa a solas contra algún monstruo se le quita esa condición si quedó de
     * otro mapa: con ella no saldría, como con la regla vieja «solo en estos monstruos». No toca las otras condiciones que pusiste (la vida
     * del objetivo, «solo cuando el efecto acabe») ni las de las habilidades que solo van en la lista general.
     */
    private fun condicionesDeArea(skills: JSONObject, plan: HabilidadesPorMonstruo.Plan, general: List<Int>) {
        val deArea = plan.enArea.values.map { it.id }.toSet()
        val aSolas = plan.porMonstruo.values.filterNotNull().map { it.id }.toSet() - deArea
        val soloConUno = aSolas.filter { id -> deArea.isNotEmpty() && plan.porMonstruo.all { (mob, h) -> h?.id != id || mob in plan.enArea } &&
            (id !in general || general.containsAll(deArea)) }.toSet()
        val manejadas = deArea + aSolas
        if (manejadas.isEmpty()) return
        val porSkill = skills.optJSONObject("porSkill") ?: JSONObject()
        for (id in manejadas) {
            val regla = porSkill.optJSONObject(id.toString())
            val cond = regla?.optJSONObject("condicoes")
            // Si ya la tenías «con 3 o más», se queda con lo tuyo.
            val quiere = when (id) { in deArea -> ENEMIGOS_MIN to max(2, cond?.optInt(ENEMIGOS_MIN, 2) ?: 2); in soloConUno -> ENEMIGOS_MAX to 1; else -> null }
            if (quiere == null && (cond == null || (!cond.has(ENEMIGOS_MIN) && !cond.has(ENEMIGOS_MAX)))) continue
            val nueva = cond ?: JSONObject()
            nueva.remove(ENEMIGOS_MIN); nueva.remove(ENEMIGOS_MAX)
            quiere?.let { (k, v) -> nueva.put(k, v) }
            val r = regla ?: JSONObject().put("ativa", true).put("especies", JSONObject.NULL)
            if (nueva.length() > 0) r.put("condicoes", nueva) else r.remove("condicoes")
            porSkill.put(id.toString(), r)
        }
        skills.put("porSkill", porSkill)
    }

    /** El % de SP por debajo del cual el bot del juego deja de usar ataques con «Guardar SP para os buffs» encendido por la app (el de fábrica del juego). */
    const val GUARDAR_SP_PCT = 30

    /** ¿Tiene [c] encendido «Guardar SP para os buffs» (`guardarSp.ligado`)? */
    fun guardaSp(c: JSONObject?): Boolean = c?.optJSONObject("guardarSp")?.optBoolean("ligado", false) == true

    /**
     * ¿Hay para qué guardar SP en [c]? Lo que sostiene a otros o cura (un apoyo que no va solo al propio personaje, o que se dispara por
     * vida, estado o muerte) o curar como ataque. Un buff propio de quien pega (Concentrar del arquero) no vale frenar sus ataques.
     */
    fun guardaPara(c: JSONObject): Boolean {
        val lista = c.optJSONObject("suporte")?.optJSONArray("lista")
        return (0 until (lista?.length() ?: 0)).any { i -> lista!!.optJSONObject(i)?.let { o ->
            o.optString("destino") != "eu" || o.optString("gatilho") in setOf("hp", "status", "morto") } == true } || c.optBoolean("curaComoAtaque")
    }

    /**
     * «Guardar SP para os buffs» del bot del juego (v1.337; nota 1.0.7: «Ligado, o Bot não usa habilidades de ataque com o SP abaixo do
     * limite: o SP fica para os buffs e as curas, que continuam normalmente»): encendido al [GUARDAR_SP_PCT] % para quien ataca con
     * habilidades y tiene para qué guardar ([guardaPara]). Lo hace el servidor al instante; la pausa de la app ([reservarSp]) llegaba
     * con el SP de hace un minuto y guardaba la config dos veces por cada bajón. Si ya lo tenías encendido, con tu %. Nunca lo apaga.
     */
    fun guardarSp(c: JSONObject, rol: Rol): JSONObject {
        if (rol == Rol.APOYO || guardaSp(c) || !guardaPara(c)) return c
        if (LecturaCombate.ataques(c, incluirPausados = true).isEmpty() && !c.optBoolean("curaComoAtaque")) return c
        val antes = c.optJSONObject("guardarSp")?.optInt("porcento", -1) ?: -1
        return c.put("guardarSp", JSONObject().put("ligado", true).put("porcento", if (antes in 5..95) antes else GUARDAR_SP_PCT))
    }

    fun aplicar(
        base: JSONObject, p: PerfilDeCombate, rol: Rol, enGrupo: Boolean, hayTanque: Boolean,
        plan: HabilidadesPorMonstruo.Plan?, mapaConNoMuertos: Boolean,
        /** El grupo como lo ve su bot, para dirigir los buffs (null = a todo el grupo, como antes). */
        grupo: GrupoDeApoyo? = null,
        /** Cuántas habilidades admite el servidor en la lista general de ataque. */
        topeGeneral: Int = 5,
        /** El dúo que le toca tocar en el grupo (v1.254, [DecisorDeRoles.Asignacion.duo]); null = ninguno. */
        duo: Int? = null,
    ): JSONObject {
        val c = EditarConfig.copiar(base)
        c.put("postura", (c.optJSONObject("postura") ?: JSONObject()).put("tipo", rol.postura).put("fallbackMelee", rol in setOf(Rol.MAGO, Rol.APOYO_ATAQUE, Rol.DISTANCIA)))
        // Apoyo: lo nuestro reemplaza lo de las mismas habilidades; lo demás que pusiste se queda (al final: lo nuestro
        // va en orden de prioridad y el bot recorre la lista de arriba abajo).
        val nuevos = apoyos(p, rol, enGrupo, hayTanque, grupo, duo)
        val antes = c.optJSONObject("suporte")?.optJSONArray("lista")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }.orEmpty()
        nuevos.forEach { o -> antes.firstOrNull { it.optInt("skillId") == o.optInt("skillId") && it.optString("destino") == o.optString("destino") }?.let { conservarEleccion(o, it) } }
        val ids = nuevos.map { it.getInt("skillId") }.toSet()
        val lista = JSONArray()
        nuevos.forEach { lista.put(it) }
        c.optJSONObject("suporte")?.optJSONArray("lista")?.let { a ->
            for (i in 0 until a.length()) a.optJSONObject(i)?.let { o ->
                val id = o.optInt("skillId")
                // No arrastrar un apoyo gestionado de otro rol/arma/grupo. Conserva entradas manuales desconocidas.
                // (Los que la app nunca pone, como Esconderse o Santuario, también salen: versiones viejas los dejaban en
                // «mantener» y el asesino se escondía en vez de pelear; v129.)
                val gestionada = id in CatalogoDeApoyo.TABLA || id in p.apoyosDelJuego || id in ReglasHabilidades.monedasNativas
                if (id !in ids && !gestionada && ReglasHabilidades.compatibleArma(id, p.armaTipo)) lista.put(o)
            }
        }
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
            // v1.337: con el nivel que basta contra cada uno («Nível fixo» del bot; el aprendido va como «aprendido») y, primera, la de
            // área para cuando pelean 2 o más con él.
            fun entrada(h: HabilidadOfensiva): JSONObject =
                JSONObject().put("skillId", h.id).put("nivel", if (h.nivel in 1 until (p.habilidades[h.id] ?: 0)) h.nivel else "aprendido")
            plan.porMonstruo.forEach { (mob, h) ->
                por.put(mob.toString(), JSONObject().put("herdar", false).put("lista", JSONArray().apply {
                    plan.enArea[mob]?.let { put(entrada(it)) }
                    h?.let { put(entrada(it)) }
                }))
            }
            skills.put("porMonstro", por)
            // La lista general (monstruos que no están en el plan): el bot rota por ella en orden. Primero la que más se
            // usa en el plan y luego las demás que ahorran tiempo en el mapa, hasta el tope del servidor.
            // v1.337: con la de área detrás si cabe (con su condición solo sale con 2 o más; así la de a solas que va «solo con 1» no
            // queda sola contra los que no están en el plan).
            val general = (plan.general.map { it.id }.ifEmpty {
                listOfNotNull(plan.porMonstruo.values.filterNotNull().groupingBy { it.id }.eachCount().maxByOrNull { it.value }?.key)
            } + plan.enArea.values.map { it.id }).distinct().take(topeGeneral.coerceIn(1, 5))
            skills.put("geral", JSONArray().apply { general.forEach { put(JSONObject().put("skillId", it).put("nivel", "aprendido")) } })
            // Una regla vieja «solo en estos monstruos» de una habilidad que ahora maneja la app la dejaría sin salir.
            skills.optJSONObject("porSkill")?.let { ps ->
                (general + plan.porMonstruo.values.filterNotNull().map { it.id }).distinct().forEach { id ->
                    ps.optJSONObject(id.toString())?.let { regla -> if (regla.has("especies") && !regla.isNull("especies")) regla.put("especies", JSONObject.NULL) }
                }
            }
            condicionesDeArea(skills, plan, general)
            c.put("skills", skills)
            c.put("modoDeAtaque", if (plan.porMonstruo.values.any { it != null } || plan.enArea.isNotEmpty()) "skills-e-basico" else "apenas-basico")
            // Los combos que siguen a lo elegido (v1.303), en la general y en cada lista propia.
            val apagadas = EditarConfig.skillsApagadas(base)
            skills.put("geral", conCombos(skills.optJSONArray("geral") ?: JSONArray(), p, apagadas, topeGeneral.coerceIn(1, 5)))
            por.keys().forEach { k -> por.optJSONObject(k)?.let { o -> o.put("lista", conCombos(o.optJSONArray("lista") ?: JSONArray(), p, apagadas, 5)) } }
        }
        // Online.js: Cara ou Coroa automático desde nivel 4, máximo 12/min; configuración nativa
        // separada de suporte.lista. No activar posturas que compitan por monedas durante Ataque Triple.
        if (p.tiene(500) && p.armaTipo in setOf("Revolver","Rifle","Gatling","Shotgun","Grenade")) {
            val j = c.optJSONObject("justiceiro") ?: JSONObject()
            val triple = tripleNativo(p,rol)
            // Cualquier ataque de moneda que quedó en las listas (Bala Mágica…) necesita «Cara o Cruz» encendido: antes solo
            // se encendía con Ataque Triple y esos ataques quedaban configurados sin poder salir nunca.
            val conMoneda = LecturaCombate.ataques(c, incluirPausados = true).any { it in ReglasHabilidades.gastanMoneda } && (p.habilidades[500] ?: 0) >= 4
            val listo = triple || conMoneda
            // Aumentar Precisión (+4 AGI, +4 DEX y +20 de precisión por 4 monedas; +7 % de daño con Rastrear el Objetivo): si la
            // aprendió y Cara o Cruz ya junta monedas (nivel 4 en adelante) y ninguna habilidad de la lista las gasta, el bot la
            // mantiene sola. Antes quedaba siempre apagada y esos puntos no hacían nada.
            val precision = !listo && (p.habilidades[506] ?: 0) >= 1 && (p.habilidades[500] ?: 0) >= 4
            // Los que encendiste a mano (Pánico, Resistencia Final, Ataque Gatling) necesitan monedas: con ellos encendidos,
            // Cara o Cruz también. Solo el Ataque Triple se queda con las monedas y los apaga.
            val manual = !triple && listOf("panico", "resistenciaFinal", "ataqueGatling").any { j.optBoolean(it, false) }
            j.put("caraOuCoroa", listo || precision || manual).put("moedasMinimas", if (listo || precision || manual) 4 else 0)
            // El servidor exige los cuatro interruptores como verdadero o falso aunque no se usen: si faltan rechaza la
            // config ENTERA («justiceiro.panico · esperava verdadeiro ou falso») y el pistolero se queda con la vieja,
            // sin el filtro de monstruos ni el modo de ataque que se le pidió.
            // Aumentar Precisión la maneja la app (se apaga si un ataque de la lista gasta monedas); los otros tres son tuyos.
            if (listo || j.opt("aumentarPrecisao") !is Boolean) j.put("aumentarPrecisao", false)
            for (k in listOf("panico", "resistenciaFinal", "ataqueGatling")) if (triple || j.opt(k) !is Boolean) j.put(k, false)
            if (precision) j.put("aumentarPrecisao", true)
            c.put("justiceiro",j)
            // Con monedas no disponibles, no conservar un ataque que depende de ellas.
            if(!triple) {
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
        // El dúo en la rotación (v1.254): primero en la lista general y en cada lista propia por monstruo, como el perfil «Percepción
        // Mental» del bot del juego (el dúo con la pareja al lado y el ataque en el resto). No si lo apagaste en el bot.
        val duoEnAtaque = duo != null && enGrupo && (p.habilidades[duo] ?: 0) > 0 && Actuaciones.lugarEnElBot(p, duo) == true &&
            duo !in EditarConfig.skillsApagadas(base)
        if (duoEnAtaque) {
            val skills = c.optJSONObject("skills") ?: JSONObject()
            fun conDuo(l: JSONArray?, tope: Int): JSONArray {
                val nueva = JSONArray().put(JSONObject().put("skillId", duo).put("nivel", "aprendido"))
                if (l != null) for (i in 0 until l.length()) {
                    val o = l.optJSONObject(i) ?: continue
                    if (o.optInt("skillId") != duo && nueva.length() < tope) nueva.put(o)
                }
                return nueva
            }
            skills.put("geral", conDuo(skills.optJSONArray("geral"), topeGeneral.coerceIn(1, 5)))
            skills.optJSONObject("porMonstro")?.let { por ->
                por.keys().forEach { k -> por.optJSONObject(k)?.takeIf { !it.optBoolean("herdar", true) }?.let { o -> o.put("lista", conDuo(o.optJSONArray("lista"), 5)) } }
            }
            // Una regla vieja «solo en estos monstruos» del dúo lo dejaría sin tocar contra los demás (como con las del plan).
            skills.optJSONObject("porSkill")?.optJSONObject(duo.toString())?.let { regla -> if (regla.has("especies") && !regla.isNull("especies")) regla.put("especies", JSONObject.NULL) }
            c.put("skills", skills)
            if (EditarConfig.modo(c) == "apenas-basico") c.put("modoDeAtaque", "skills-e-basico")
            // «Preferir la que más daña» lo dejaría sin tocar: el dúo no hiere y el bot elegiría siempre el ataque.
            c.put("preferirMaisDano", false)
            return c
        }
        // Con dos o más ataques en alguna lista: que el bot use el que más hiere a cada monstruo (prueba cada uno una
        // vez) en vez de rotarlos a ciegas. Es una opción del propio bot del juego («Preferir a habilidade que dá mais dano»).
        c.optJSONObject("skills")?.let { sk ->
            // v1.337: la de área con su condición no cuenta: no compite con la de a solas (cada una sale en su momento), y con
            // «preferir» el bot dejaría la de área por la que más hiere a uno solo.
            val deArea = plan?.enArea?.values?.map { it.id }?.toSet().orEmpty()
            fun largo(l: JSONArray?): Int? = l?.let { a -> (0 until a.length()).count { a.optJSONObject(it)?.optInt("skillId") !in deArea } }
            val largos = listOfNotNull(largo(sk.optJSONArray("geral"))) +
                (sk.optJSONObject("porMonstro")?.let { por -> por.keys().asSequence().mapNotNull { k -> largo(por.optJSONObject(k)?.optJSONArray("lista")) }.toList() } ?: emptyList())
            if (largos.any { it >= 2 }) c.put("preferirMaisDano", true)
            else if (deArea.isNotEmpty()) c.put("preferirMaisDano", false)
        }
        return c
    }

    /**
     * ¿Cambió algo de lo que decide la app? Se compara lo esencial y en orden fijo (el servidor puede
     * reordenar o agregar campos), para no guardar la config cada 5 min sin motivo.
     */
    fun distinta(a: JSONObject?, b: JSONObject): Boolean = diferencias(a, b).isNotEmpty()

    /** En qué se diferencia la config que [a] tiene de la que se quiere ([b]), parte por parte (para saber qué no conserva el servidor). */
    fun diferencias(a: JSONObject?, b: JSONObject): List<String> {
        a ?: return listOf("todavía no hay config")
        return partes(a).zip(partes(b)).filter { (x, y) -> x.second != y.second }.map { (x, y) -> "${x.first}: tiene ${x.second} y se pidió ${y.second}" }
    }

    /**
     * Lo esencial de [c] en orden fijo: dos configs con la misma firma deciden lo mismo aunque el servidor reordene o
     * agregue campos (para contar los intentos de guardar una config por lo que pide, no por su texto).
     */
    fun firma(c: JSONObject): String = partes(c).joinToString("|") { "${it.first}=${it.second}" }

    /**
     * [firma] más las pociones de HP y de SP (cuáles, en su orden, y a qué %): para contar los reenvíos de la config de la
     * principal, que también lleva las pociones. Antes se contaban con [firma], que no las mira: tras 2 reenvíos de una config
     * que el servidor reescribe, toda subida de pociones posterior tenía la misma firma y se descartaba sin aviso.
     */
    fun firmaConPociones(c: JSONObject): String = firma(c) + "|" + listOf("pocoesHp", "pocoesSp").joinToString("|") { k ->
        EditarConfig.pocionesDe(c, k).let { (items, umbral) -> "$k=$items@$umbral" }
    }

    private fun partes(c: JSONObject): List<Pair<String, Any?>> {
        // En su orden (el bot recorre la lista de arriba abajo), con a quién va cada buff y si está en pausa.
        fun apoyo(c: JSONObject) = c.optJSONObject("suporte")?.optJSONArray("lista")?.let { l ->
            (0 until l.length()).mapNotNull { l.optJSONObject(it) }.map { o ->
                val d = o.optJSONObject("destinatarios")
                val quien = d?.let { it.optString("modo") + (it.optJSONArray("membros")?.let { a -> (0 until a.length()).map { i -> a.optLong(i) }.sorted() } ?: "") } ?: ""
                // El servidor cambia «mantener» por el momento que le toca a ciertas habilidades (guardó Furtividade como
                // «entre-alvos»): es lo mismo que se pidió, no una diferencia que haya que volver a mandar cada minuto.
                val cuando = o.optString("gatilho").let { if (it in setOf("entre-alvos", "parado-lutando", "contra-mvp")) "manter" else it }
                "${o.optInt("skillId")}:${o.optString("destino")}:$cuando:${o.optInt("limiar")}:$quien:${o.optBoolean("ativa", true)}"
            }
        } ?: emptyList()
        // v1.337: con su nivel fijo («5@3»: la 5 al nivel 3); con «aprendido», solo la habilidad, como antes.
        fun conNivel(o: JSONObject?): Any? = o?.let { e -> (e.opt("nivel") as? Number)?.let { n -> "${e.optInt("skillId")}@${n.toInt()}" } ?: e.optInt("skillId") }
        fun porMonstruo(c: JSONObject) = c.optJSONObject("skills")?.optJSONObject("porMonstro")?.let { pm ->
            pm.keys().asSequence().map { k -> k + "=" + (pm.optJSONObject(k)?.optJSONArray("lista")?.let { l -> (0 until l.length()).map { conNivel(l.optJSONObject(it)) } } ?: emptyList<Any?>()) }.sorted().toList()
        } ?: emptyList()
        // v1.337: con cuántos enemigos sale cada habilidad (lo que maneja la app; las otras condiciones son tuyas).
        fun condiciones(c: JSONObject) = c.optJSONObject("skills")?.optJSONObject("porSkill")?.let { ps ->
            ps.keys().asSequence().mapNotNull { k -> ps.optJSONObject(k)?.optJSONObject("condicoes")?.let { cond ->
                listOfNotNull(cond.takeIf { it.has(ENEMIGOS_MIN) }?.let { "con ${it.optInt(ENEMIGOS_MIN)} o más" }, cond.takeIf { it.has(ENEMIGOS_MAX) }?.let { "con ${it.optInt(ENEMIGOS_MAX)} o menos" })
                    .takeIf { it.isNotEmpty() }?.let { "$k: " + it.joinToString(" y ") } } }.sorted().toList()
        } ?: emptyList()
        fun vetados(c: JSONObject) = EditarConfig.evitadosDe(c).sorted()
        fun parte(c: JSONObject): List<Pair<String, Any?>> = listOf("cazar" to c.optBoolean("cacar",false), "postura" to c.optJSONObject("postura")?.optString("tipo"), "pegar de cerca si no hay con qué" to c.optJSONObject("postura")?.optBoolean("fallbackMelee"), "ataques generales" to (c.optJSONObject("skills")?.optJSONArray("geral")?.let { a -> (0 until a.length()).map { a.optJSONObject(it)?.optInt("skillId") } } ?: emptyList<Int?>()), "apoyos" to apoyo(c), "ataques por monstruo" to porMonstruo(c), "modo de ataque" to c.optString("modoDeAtaque"), "curar como ataque" to c.optBoolean("curaComoAtaque"), "preferir la que más daña" to c.optBoolean("preferirMaisDano"),
            "ataques con condición" to condiciones(c), "guardar SP" to c.optJSONObject("guardarSp")?.takeIf { it.optBoolean("ligado") }?.optInt("porcento"), "monstruos evitados" to vetados(c), "recogida" to EditarConfig.recogerDe(c).first,
            "en el grupo" to EditarConfig.modoNoGrupoDe(c),
            "pistolero" to c.optJSONObject("justiceiro")?.let { j -> listOf(j.optBoolean("caraOuCoroa",true), j.optInt("moedasMinimas",4),j.optBoolean("aumentarPrecisao"),j.optBoolean("panico"),j.optBoolean("resistenciaFinal"),j.optBoolean("ataqueGatling")) })
        return parte(c)
    }
}
