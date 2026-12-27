package roidle.app

import roidle.nucleo.AsesorDeEquipo
import roidle.nucleo.EleccionDeMapa
import roidle.nucleo.MemoriaDeMapas
import roidle.nucleo.MotorDeCaza
import roidle.nucleo.PlanificadorDeRuta
import roidle.nucleo.Pocion
import roidle.nucleo.Pociones
import roidle.nucleo.Riesgo
import roidle.nucleo.SimuladorDeRiesgo
import java.util.concurrent.Executors

/**
 * El autopiloto: cada pocos minutos (en su propio hilo, sin frenar la conexión) calcula
 * - el riesgo de morir por hora en el mapa actual y la poción y el umbral más baratos que lo mantienen bajo 1 %;
 * - el mejor mapa con lo aprendido de cada uno (y si conviene probar uno sin medir);
 * - qué equipo conviene comprar y en cuántas horas se paga;
 * - la ruta al 99.
 * El modo decide el mapa, las pociones y las habilidades: con [Modo.AUTO] lo hace solo; con [Modo.CONFIRMAR] deja cada acción
 * lista con su botón «Hazlo». El equipo (compras, ponerse, encajar y refinar) va con [progresionEquipo], con cualquier modo
 * (v1.204), y con los límites (reserva de zeny, horas para pagarse).
 */
object Autopiloto {
    enum class Modo(val texto: String) { APAGADO("apagado"), CONFIRMAR("me pregunta (Hazlo)"), AUTO("automático") }

    @Volatile var modo = Modo.AUTO
    /** Ya se leyó lo guardado (reserva, horas, mejora mínima, viajes…). Antes de eso los valores son los de fábrica. */
    @Volatile var cargado = false
    /** Lo que tarda de verdad un viaje a vender y volver (se aprende de cada mandado). */
    @Volatile var segundosPorViaje = 150.0

    fun registrarViaje(seg: Double) {
        if (seg !in 20.0..1200.0) return
        segundosPorViaje = segundosPorViaje * 0.6 + seg * 0.4
        Registro.anotar("Motor: el viaje a la tienda tomó ${"%.0f".format(seg)} s; uso ${"%.0f".format(segundosPorViaje)} s por viaje en los cálculos.")
        Registro.actualizarViajes()
    }
    /** Zeny que nunca se gasta en equipo. */
    @Volatile var reserva = 50_000L
    /** Una compra solo se hace sola si se paga en menos de estas horas de caza. */
    @Volatile var topeHoras = 10.0
    @Volatile var progresionEquipo = true
    /**
     * «Lo que rinda más» (v1.230; la opción de «Comprar y refinar equipo»): también compra y farmea lo de fuera de la build que rinde
     * claramente más que lo que la build le da en esa ranura ([roidle.nucleo.EquipoDeBuild.revisar]); false = «Solo la build», que desde la v1.356
     * también manda en lo que se pone de la mochila ([roidle.nucleo.EquipoDeBuild.soloLaBuild]).
     */
    @Volatile var fueraDeLaBuild = true
        set(v) { field = v; roidle.nucleo.EquipoDeBuild.soloLaBuild = !v }
    /**
     * «Todo por igual» (v1.233; la segunda opción de «Comprar y refinar equipo»): el refino arriesgado sin turno, como antes. false = primero
     * el arma y lo definitivo de su build ([roidle.nucleo.EquipoDeBuild.refinoPrimero]).
     */
    @Volatile var refinoPorIgual = false
    /**
     * «Mínimo de minerales para ir a la forja» (v1.383; Angel: «Agrega una opción para yo poner cuántos minerales mínimo se ocupan para ir»): con cuántos
     * va a purificar y refinar, sumando los que usan sus piezas (5 brutos cuentan como 1). Manda también en lo que compra para refinarlo
     * ([roidle.nucleo.PlanDeRefino.alcanza]).
     */
    var minMinerales: Int
        get() = roidle.nucleo.PlanDeRefino.minimoParaIr
        set(v) { roidle.nucleo.PlanDeRefino.minimoParaIr = v.coerceIn(roidle.nucleo.PlanDeRefino.MINIMOS) }
    @Volatile var mejoraEquipoPct = 5
    @Volatile var planesEquipo: Map<String, roidle.nucleo.DirectorDeEquipo.Informe> = emptyMap()
    /**
     * ¿Le van a cambiar el arma a [nombre]? (v1.382) Lo que diga su plan; mientras se calcula (o recién conectado), sí: la carta que se encaja en
     * un arma no sale ([roidle.nucleo.Sesion.armaPorCambiar]).
     */
    fun armaPorCambiar(nombre: String): Boolean {
        val i = planesEquipo[nombre] ?: return true
        fun esArma(o: roidle.nucleo.DatosDelJuego.Objeto) = (o.equipo?.donde ?: 0) and 2 != 0
        return i.armaPorPreparar != null || i.plan?.let { p -> esArma(p.objeto) || p.lote.any { esArma(it.objeto) } } == true
    }
    /** Por qué la progresión de equipo actuó o no en la última revisión (lo lee la pantalla). */
    @Volatile var estadoProgresion: String = ""
    /** Lo que hizo o lo que frena el refino y la purificación (su propio reloj, cada minuto; lo lee la pantalla). */
    @Volatile var estadoForja: String = ""
        set(v) { field = v; estadoForjaEn = System.currentTimeMillis() }
    @Volatile var estadoForjaEn = 0L
    /** La línea «Forja» con su antigüedad si pasó más de medio minuto (v1.185: decía «HP bajo el 70 %» con el HP ya repuesto). */
    fun textoForja(): String {
        val s = (System.currentTimeMillis() - estadoForjaEn) / 1000
        return estadoForja + if (estadoForja.isNotBlank() && s >= 30) " (hace ${if (s < 120) "$s s" else "${s / 60} min"})" else ""
    }
    @Volatile var memoria = MemoriaDeMapas()
    /** Piezas que el servidor no dejó ponerse: no se vuelven a recomendar. */
    @Volatile var descartadas: Set<Int> = emptySet()
    /** La build que sigue el personaje (para la ruta). */
    @Volatile var build: roidle.nucleo.Build? = null
    /** Jugadores en el canal donde se caza (lo dice el servidor al elegir canal). */
    private val jugadoresPorMapa = HashMap<String, Int>()

    /** Algo que el autopiloto quiere hacer. */
    sealed class Accion(val clave: String, val texto: String) {
        class Pociones(val pocion: Pocion, val umbral: Int, texto: String) : Accion("p:${pocion.id}:$umbral", texto)
        /**
         * [urgente]: alguien del grupo no puede entrar al mapa donde estás; el modo automático no espera la pausa de 30 min entre
         * cambios de mapa. Antes solo se saltaba la espera de 15 min de la exploración, que siempre cae dentro de esa pausa: nunca
         * adelantaba nada. [espera]: esa pausa, más corta si el otro rinde mucho más (v1.357; [EleccionDeMapa.espera]).
         */
        class Mapa(val mapa: String, val explorar: Boolean, texto: String, val urgente: Boolean = false, val espera: Long = EleccionDeMapa.ENTRE_CAMBIOS_MS) :
            Accion("m:$mapa", texto)
        class Comprar(val rec: AsesorDeEquipo.Recomendacion) : Accion("c:${rec.objeto.id}", rec.razon)
        class Farmear(val rec: AsesorDeEquipo.Recomendacion) : Accion("f:${rec.objeto.id}", rec.razon)
        /**
         * Rol y habilidades por situación: la config nueva de la principal y/o del acompañante. Su clave sale de lo que pide la config
         * (antes, del texto, que cambia en casi cada cálculo: «Me pregunta» la volvía a avisar como nueva).
         */
        class Rol(val principal: org.json.JSONObject?, val acompanante: org.json.JSONObject?, val avanzaPrincipal: Boolean, val avanzaAcompanante: Boolean, texto: String) :
            Accion("r:" + (principal?.let { roidle.nucleo.ConfigDeRol.firmaConPociones(it) } ?: texto).hashCode(), texto)
    }

    // Roles (lo lee la pantalla).
    @Volatile var roles: Map<String, roidle.nucleo.DecisorDeRoles.Asignacion> = emptyMap()
    @Volatile var planPrincipal: roidle.nucleo.HabilidadesPorMonstruo.Plan? = null
    /** Para guardar la config del acompañante y su preferencia de grupo (lo pone el servicio). */

    fun nombrePrincipal() = Registro.nombrePersonaje.ifBlank { Registro.ficha.substringBefore(" ·").trim() }

    private fun apoyosDe(l: List<roidle.nucleo.SkillDelBot>) = l.filter { it.suporte.isNotBlank() }.associate { it.id to (it.suporte to it.alGrupo) }

    private fun perfilPrincipal(yo: roidle.nucleo.Luchador) = roidle.nucleo.PerfilDeCombate(nombrePrincipal().ifBlank { "principal" }, Registro.clase, yo.nivel, yo.atributos, yo.hpMax, yo.armaTipo,
        Registro.skills.associate { it.id to it.nivel }, apoyosDe(Registro.skills), Registro.skills.associate { it.id to it.nombre }, buildId = build?.id, ataquesDelJuego = Registro.skills.filter { it.sirveParaAtacar }.map { it.id }.toSet(),
        soloGrupo = Registro.skills.filter { it.soloGrupo }.map { it.id }.toSet(),
        eligeDestinatario = Registro.skills.filter { it.eligeDestinatario }.map { it.id }.toSet(), delJuego = Registro.skills.associateBy { it.id },
        costosEncendidos = roidle.nucleo.HabilidadesDeCosto.encendidas(Registro.config),
        sinObjeto = Registro.sinObjetoPara(Registro.skills.associate { it.id to it.nivel }, Registro.mochila))

    /** El grupo como lo ve el bot de un personaje, con el papel de cada miembro (por nombre), para dirigir sus buffs. */
    private fun grupoDeApoyo(miembros: List<roidle.nucleo.MiembroDelBot>, asign: Map<String, roidle.nucleo.DecisorDeRoles.Asignacion>, liderExterno: Boolean = false): roidle.nucleo.GrupoDeApoyo? =
        miembros.takeIf { it.size > 1 }?.let { l ->
            roidle.nucleo.GrupoDeApoyo(l.map { m -> roidle.nucleo.GrupoDeApoyo.Miembro(m.personajeId, m.nombre, m.yo, m.lider,
                asign.entries.firstOrNull { it.key.equals(m.nombre, true) }?.value?.rol) }, liderExterno)
        }
    private fun grupoPrincipal(asign: Map<String, roidle.nucleo.DecisorDeRoles.Asignacion> = roles) = grupoDeApoyo(Registro.grupoDelBot, asign)
    private fun topeGeneral(limites: Map<String, Int>) = (limites["skillsNaListaGeral"] ?: 5).coerceIn(1, 5)

    private fun perfilAcompanante(a: Acompanante, d: roidle.nucleo.DatosDelJuego): Pair<roidle.nucleo.PerfilDeCombate, roidle.nucleo.Luchador>? =
        if (a.paso != roidle.nucleo.Paso.CAZANDO) null else perfilConSusNumeros(a, d)

    /** Como [perfilAcompanante], esté donde esté (también viajando o reconectando); null sin su nivel, sus atributos o su HP. */
    private fun perfilConSusNumeros(a: Acompanante, d: roidle.nucleo.DatosDelJuego): Pair<roidle.nucleo.PerfilDeCombate, roidle.nucleo.Luchador>? {
        val l = a.luchador(d) ?: return null
        return roidle.nucleo.PerfilDeCombate(a.quien(), a.claseId, l.nivel, l.atributos, l.hpMax, l.armaTipo,
            a.skills.associate { it.id to it.nivel }, apoyosDe(a.skills), a.skills.associate { it.id to it.nombre }, a.soloApoyo, a.build?.id, a.skills.filter { it.sirveParaAtacar }.map { it.id }.toSet(),
            a.skills.filter { it.soloGrupo }.map { it.id }.toSet(),
            a.skills.filter { it.eligeDestinatario }.map { it.id }.toSet(), a.skills.associateBy { it.id },
            costosEncendidos = roidle.nucleo.HabilidadesDeCosto.encendidas(a.config),
            sinObjeto = Registro.sinObjetoPara(a.skills.associate { it.id to it.nivel }, a.mochila)) to l
    }

    /**
     * Los acompañantes conectados con sus números (para roles, mapa y ruta del grupo). Sin los que están fuera del grupo (adentro
     * de su praça o haciendo su prueba de clase solos), como la principal en su praça: antes contaban al repartir los papeles y,
     * con el tanque en su praça, Kyrie y Assumptio iban solo a él. [aparte]: el que se está configurando, que cuenta igual. Con los pilotos de los
     * dos teléfonos juntos (v1.385), también las del otro, detrás de las de aquí ([ConOtroTelefono.conElGrupo]).
     */
    private fun perfilesAcompanantes(d: roidle.nucleo.DatosDelJuego, confirmados: Boolean = true, aparte: Acompanante? = null): List<Triple<Acompanante, roidle.nucleo.PerfilDeCombate, roidle.nucleo.Luchador>> =
        (Acompanantes.cazando().filter { a -> (!confirmados || Registro.grupo?.apoyoDisponible(a.nombre) == true) && (a === aparte || !Caza.acompananteFuera(a.ranura)) } +
            ConOtroTelefono.conElGrupo(presentes = confirmados))
            .mapNotNull { a -> perfilAcompanante(a, d)?.let { (p, l) -> Triple(a, p, l) } }

    /** La principal para los cálculos de grupo: el tanque marcado, el que solo apoya no suma daño y, en cada mapa, su munición de ahí (v1.357). */
    private fun miembroPrincipal(nombre: String, yo: roidle.nucleo.Luchador, rol: roidle.nucleo.Rol?) = roidle.nucleo.CazaEnGrupo.Miembro(nombre, yo,
        rol == roidle.nucleo.Rol.TANQUE, rol != roidle.nucleo.Rol.APOYO, Registro.habilidades().orEmpty(), Registro.spMax(), Registro.pocion(), Registro.mochila,
        Registro.parametro("Zeny"))

    /** Lo mismo para [a]. */
    private fun miembro(a: Acompanante, nombre: String, l: roidle.nucleo.Luchador, rol: roidle.nucleo.Rol?, d: roidle.nucleo.DatosDelJuego) =
        roidle.nucleo.CazaEnGrupo.Miembro(nombre, l, rol == roidle.nucleo.Rol.TANQUE, rol != roidle.nucleo.Rol.APOYO, a.habilidades(d), a.spMax(), pocionDe(a, d),
            a.mochila, a.parametro("Zeny"))

    /** La poción de HP del bot de un acompañante (v1.247: la del tanque cuenta para lo que aguanta el grupo). */
    private fun pocionDe(a: Acompanante, d: roidle.nucleo.DatosDelJuego): roidle.nucleo.Pocion =
        roidle.nucleo.Pociones.de(a.config?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty(), d)

    /** Los buffs que se dan unos a otros (Bendición, Aumentar Agilidad, Kyrie, Adrenalina…) sobre los números de cada uno. */
    private fun conBuffsDelGrupo(lista: List<roidle.nucleo.CazaEnGrupo.Miembro>, comps: List<Triple<Acompanante, roidle.nucleo.PerfilDeCombate, roidle.nucleo.Luchador>>,
                                 otras: List<roidle.nucleo.DelOtroTelefono.Supuesta> = emptyList()): List<roidle.nucleo.CazaEnGrupo.Miembro> {
        if (lista.size < 2) return lista
        val gente = lista.mapIndexed { i, m ->
            val a = if (i == 0) null else comps.firstOrNull { it.second.nombre == m.nombre }?.first
            if (i > 0 && a == null) otras.firstOrNull { it.nombre == m.nombre }?.let { return@mapIndexed it.paraBuffs(m.yo, m.tanque) }
            roidle.nucleo.Buffs.Persona(m.nombre, m.yo, if (i == 0) Registro.buffsQueDa() else a?.buffsQueDa() ?: emptyMap(),
                if (i == 0) Registro.estados else a?.estados ?: emptyMap(), m.tanque, if (i == 0) Registro.spMax() else a?.spMax() ?: 0,
                // Sus habilidades (v1.188): las lecciones de quien canta, los dúos y los espíritus del Espiritualista.
                if (i == 0) Registro.skills.associate { it.id to it.nivel } else a?.skills?.associate { it.id to it.nivel } ?: emptyMap())
        }
        val r = roidle.nucleo.Buffs.deGrupo(gente)
        return lista.map { it.copy(yo = r[it.nombre] ?: it.yo) }
    }

    /** Tu grupo conectado para cazar junto (tú primero, con el tanque marcado); null si no hay nadie más en el grupo. */
    fun miembrosDelGrupo(yo: roidle.nucleo.Luchador): List<roidle.nucleo.CazaEnGrupo.Miembro>? = miembrosCon(yo, perfilesAcompanantes(Registro.datos), delOtroTelefono(presentes = true))

    /**
     * Las cuentas del grupo que van en el otro teléfono (v1.385, [ConOtroTelefono]), para contar con ellas como con las de aquí; vacío si el grupo no va en
     * dos. [presentes]: solo las que están ahora en el mapa y el canal de la principal, vivas, como las de aquí en [perfilesAcompanantes]. Las que cuenta el
     * otro teléfono por el enlace no están aquí: van con las de aquí, con sus números de verdad.
     */
    private fun delOtroTelefono(presentes: Boolean = false): List<roidle.nucleo.DelOtroTelefono.Supuesta> =
        ConOtroTelefono.supuestas(Registro.datos).filter { !presentes || Registro.grupo?.apoyoDisponible(it.nombre) == true }

    private fun miembrosCon(yo: roidle.nucleo.Luchador, comps: List<Triple<Acompanante, roidle.nucleo.PerfilDeCombate, roidle.nucleo.Luchador>>,
                            otras: List<roidle.nucleo.DelOtroTelefono.Supuesta>): List<roidle.nucleo.CazaEnGrupo.Miembro>? {
        if (comps.isEmpty() && otras.isEmpty()) return null
        val pp = perfilPrincipal(yo)
        val asign = roles.ifEmpty { ConOtroTelefono.papeles(listOf(pp) + comps.map { it.second }) }
        return todosJuntos(yo, pp, comps, otras, asign)
    }

    /** La principal, las de aquí y las del otro teléfono (v1.385), cada una con su papel y con los buffs que se dan entre todas. */
    private fun todosJuntos(yo: roidle.nucleo.Luchador, pp: roidle.nucleo.PerfilDeCombate, comps: List<Triple<Acompanante, roidle.nucleo.PerfilDeCombate, roidle.nucleo.Luchador>>,
                            otras: List<roidle.nucleo.DelOtroTelefono.Supuesta>, asign: Map<String, roidle.nucleo.DecisorDeRoles.Asignacion>): List<roidle.nucleo.CazaEnGrupo.Miembro> =
        conBuffsDelGrupo(listOf(miembroPrincipal(pp.nombre, yo, asign[pp.nombre]?.rol)) +
            comps.map { (a, pa, la) -> miembro(a, pa.nombre, la, asign[pa.nombre]?.rol, Registro.datos) } +
            otras.map { it.paraCazar(asign[it.nombre]?.rol, Registro.pocion()) }, comps, otras)

    /**
     * Un grupo que lleva una de tus acompañantes (v1.292, [roidle.nucleo.TusGrupos]): sus miembros para los cálculos de grupo
     * ([roidle.nucleo.CazaEnGrupo]), [lider] primero, con el papel de cada uno entre ellos y los buffs que se dan. Cuentan los que tienen sus
     * números (nivel, atributos y HP), estén donde estén: el mapa tiene que servirles a todos. Null si quedan menos de dos.
     */
    fun miembrosDe(lider: Acompanante, otros: List<Acompanante>): List<roidle.nucleo.CazaEnGrupo.Miembro>? {
        val d = Registro.datos
        val comps = (listOf(lider) + otros.filter { it !== lider }).mapNotNull { a -> perfilConSusNumeros(a, d)?.let { (p, l) -> Triple(a, p, l) } }
        if (comps.size < 2) return null
        val asign = roidle.nucleo.DecisorDeRoles.asignar(comps.map { it.second })
        val lista = comps.map { (a, pa, la) -> miembro(a, pa.nombre, la, asign[pa.nombre]?.rol, d) }
        val gente = lista.map { m ->
            val a = comps.first { it.second.nombre == m.nombre }.first
            roidle.nucleo.Buffs.Persona(m.nombre, m.yo, a.buffsQueDa(), a.estados, m.tanque, a.spMax(), a.skills.associate { it.id to it.nivel })
        }
        val r = roidle.nucleo.Buffs.deGrupo(gente)
        return lista.map { it.copy(yo = r[it.nombre] ?: it.yo) }
    }

    /** Con quiénes caza una acompañante que no entra en la cuenta del grupo del autopiloto (v1.358): [todas], ella incluida, y cuántos más van con ellas. */
    private class LosSuyos(val todas: List<Acompanante>, val fuera: Int)

    /**
     * Con quiénes caza [a] de verdad (v1.358), para el papel con que se valora su equipo ([papelDe]): el grupo que lleva una de tus acompañantes
     * (su líder primero, como en [Caza]), las que siguen a la que juegas a mano o, sin la principal en la app, los de su grupo del juego que
     * están conectados. Null si caza sola: juega por su cuenta, va aparte (su nivel, un mapa que no le abre) o no hay nadie más con ella.
     */
    private fun conQuienesVa(a: Acompanante): LosSuyos? {
        if (a.aparte != null) return null
        val conectadas = Acompanantes.conectados()
        val todas = conectadas.filter { it === a || it.aparte == null }
        a.liderAMano?.let { l -> return LosSuyos(todas.filter { it.liderAMano.equals(l, ignoreCase = true) }, fuera = 1) }
        val lider = if (a.lideraGrupo) a else a.sigueA?.let { r -> todas.firstOrNull { it.ranura == r } }
        if (lider != null) return LosSuyos(listOf(lider) + todas.filter { it !== lider && it.sigueA == lider.ranura }, fuera = 0).takeIf { it.todas.size > 1 }
        if (a.independiente || Caza.acompananteFuera(a.ranura)) return null
        val otros = a.grupo?.takeIf { it.enGrupo }?.miembros.orEmpty().filter { !it.yo && it.online }
        fun esta(x: Acompanante) = otros.any { it.nombre.equals(x.nombre, ignoreCase = true) }
        val mias = todas.filter { it !== a && esta(it) && !it.independiente && !Caza.acompananteFuera(it.ranura) }
        val fuera = otros.count { m -> conectadas.none { it.nombre.equals(m.nombre, ignoreCase = true) } }
        return LosSuyos(listOf(a) + mias, fuera).takeIf { mias.isNotEmpty() || fuera > 0 }
    }

    /**
     * El papel con que se valora el equipo de [a] entre [suyas] (v1.358). Si falta alguien (la líder que juegas a mano, una reconectando sin sus
     * números), sigue siendo un grupo: nadie pasa por eso a valorarse como quien caza solo.
     */
    private fun papelDe(a: Acompanante, suyas: LosSuyos?, d: roidle.nucleo.DatosDelJuego): roidle.nucleo.PapelParaElEquipo {
        if (suyas == null) return roidle.nucleo.PapelParaElEquipo.SOLO
        val perfiles = suyas.todas.map { it to perfilConSusNumeros(it, d)?.first }
        val sinNumeros = perfiles.filter { it.second == null }.map { it.first }
        val asign = roidle.nucleo.DecisorDeRoles.asignar(perfiles.mapNotNull { it.second }, liderExterno = suyas.fuera > 0 || sinNumeros.isNotEmpty())
        return roidle.nucleo.PapelParaElEquipo.enGrupo(a.quien(), asign, sinNumeros.count { !it.soloApoyo } + suyas.fuera)
    }

    /**
     * El papel de [quien] en el grupo de la principal, con el de cada uno en la última vuelta ([roles]); sin grupo, o si suele cazar su zona
     * ([FarmeoDeEquipo.seValoraSolo]), caza solo.
     */
    private fun papelEnElGrupo(quien: String): roidle.nucleo.PapelParaElEquipo =
        if (!enGrupoConMas() || FarmeoDeEquipo.seValoraSolo(quien)) roidle.nucleo.PapelParaElEquipo.SOLO else roidle.nucleo.PapelParaElEquipo.enGrupo(quien, roles)

    /**
     * [papelEnElGrupo] de [a] si va con la principal; null si lleva o sigue otro de tus grupos, caza aparte o no está en su grupo del juego. Vale
     * también cuando en este momento no está a su lado (en la tienda, llegando): hasta la v1.357 pasaba a valorarse como quien caza solo hasta la
     * vuelta siguiente (v1.358).
     */
    private fun papelConLaPrincipal(a: Acompanante): roidle.nucleo.PapelParaElEquipo? =
        if (a.independiente || Caza.acompananteFuera(a.ranura) || a.quien() !in roles || !enGrupoConMas() ||
            Registro.grupo?.miembros?.any { it.nombre.equals(a.nombre, ignoreCase = true) } != true) null
        else papelEnElGrupo(a.quien())

    /** Los acompañantes que contarían ahora en la salida (v1.353; los de [grupoParaFarmear]), en minúsculas. */
    fun listosParaFarmear(): Set<String> = perfilesAcompanantes(Registro.datos).map { it.first.quien().trim().lowercase() }.toSet()

    /**
     * El grupo para «Farmear el equipo» (v1.223): los mismos miembros con que se elige el mapa del grupo (con los buffs que se dan) y, de
     * cada uno, lo que necesita [roidle.nucleo.PlanDeFarmeo]: su build, su mochila, sus pociones, lo que ignora su bot, si ofrece «Farmar» y
     * su zeny y el peso que le queda para pociones (v1.248: contra un mini jefe, el que más pociones toma tiene que poder pagarlas y cargar las de
     * cada viaje). Para cazar solo, sin los buffs de los demás (no le llegan lejos del grupo). La principal, el líder, primero.
     *
     * [presentes] en false (v1.375, la caza de siempre con cada uno en su zona): también los que cazan con el grupo y ahora no están a su lado (en
     * la tienda, llegando al mapa nuevo), como al elegir el mapa.
     */
    fun grupoParaFarmear(yo: roidle.nucleo.Luchador, presentes: Boolean = true): Pair<List<roidle.nucleo.CazaEnGrupo.Miembro>, List<roidle.nucleo.PlanDeFarmeo.Integrante>>? {
        val comps = perfilesAcompanantes(Registro.datos, confirmados = presentes)
        val otras = delOtroTelefono(presentes)
        val grupo = miembrosCon(yo, comps, otras) ?: return null
        return grupo to integrantesDe(grupo, yo, comps, otras)
    }

    /**
     * Lo que necesita [roidle.nucleo.PlanDeFarmeo] de cada uno de [grupo], los de [comps] y la principal, primero ([grupoParaFarmear]). Los del otro teléfono
     * ([otras], v1.385) cazan con todos y tienen su turno en la bolsa común, pero sus piezas las busca el suyo; si cazan su zona lo decide su «Cómo caza el
     * grupo», que se supone como el de aquí. De los que cuenta el otro teléfono (en [comps], [Acompanante.compartida]), también se buscan sus piezas: las que
     * les faltan ya las midió él.
     */
    private fun integrantesDe(grupo: List<roidle.nucleo.CazaEnGrupo.Miembro>, yo: roidle.nucleo.Luchador,
                              comps: List<Triple<Acompanante, roidle.nucleo.PerfilDeCombate, roidle.nucleo.Luchador>>,
                              otras: List<roidle.nucleo.DelOtroTelefono.Supuesta>): List<roidle.nucleo.PlanDeFarmeo.Integrante> {
        val d = Registro.datos
        val principal = grupo.first()
        // La clase que cada uno tiene de verdad (v1.346), para lo que se farmea: lo que es solo para trascendidas, solo para ellas.
        val claseP = roidle.nucleo.DirectorDeEquipo.claseDe(Registro.clase)
        fun evitados(c: org.json.JSONObject?) = c?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() }.orEmpty()
        return listOf(roidle.nucleo.PlanDeFarmeo.Integrante(principal.nombre, yo, claseP, build, Registro.mochila, lider = true,
            apoyo = !principal.ataca || roidle.nucleo.PlanDeFarmeo.esSacerdote(claseP), tanque = principal.tanque,
            habilidades = Registro.habilidades().orEmpty(), spMax = Registro.spMax(), pocion = Registro.pocion(), evitar = evitados(Registro.config),
            fueraDeLaBuild = fueraDeLaBuild, zeny = Registro.parametro("Zeny"),
            pesoLibre = Registro.pesoParaPociones(Registro.parametro("Peso"), Registro.parametro("Peso máximo"), Registro.mochila,
                { Registro.cuantoVender(it, Registro.misiones) }) { Registro.sePuedeVender(it) },
            // «Farmear el equipo» apagado en su ficha (v1.281): caza con el grupo, pero sus piezas no se buscan.
            buscaPiezas = buscaSusPiezas(principal.nombre))) +
            comps.mapNotNull { (a, pa, la) ->
                val m = grupo.firstOrNull { it.nombre == pa.nombre } ?: return@mapNotNull null
                val clase = roidle.nucleo.DirectorDeEquipo.claseDe(a.claseId)
                val pocion = roidle.nucleo.Pociones.de(a.config?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty(), d)
                val deAlla = a.compartida
                roidle.nucleo.PlanDeFarmeo.Integrante(pa.nombre, la, clase, a.build, a.mochila,
                    apoyo = a.esApoyoPuro() || !m.ataca || roidle.nucleo.PlanDeFarmeo.esSacerdote(clase), tanque = m.tanque,
                    habilidades = a.habilidades(d), spMax = a.spMax(), pocion = pocion, evitar = evitados(a.config), farmarPorConta = a.farmarPorConta == true,
                    fueraDeLaBuild = fueraDeLaBuild, zeny = a.parametro("Zeny"),
                    pesoLibre = if (deAlla != null) deAlla.numeros.pesoLibre else Registro.pesoParaPociones(a.parametro("Peso"), a.parametro("Peso máximo"), a.mochila,
                        { Registro.cuantoVender(it, a.misiones) }) { a.sePuedeVender(it) },
                    buscaPiezas = if (deAlla != null) deAlla.piezas != null else buscaSusPiezas(pa.nombre),
                    botin = deAlla?.numeros?.botin ?: roidle.nucleo.BonosDeBotin(), yaMiradas = deAlla?.piezas)
            } +
            otras.mapNotNull { o -> grupo.firstOrNull { it.nombre == o.nombre }?.let { o.paraFarmear(it, enSuZona = Preferencias.porSuCuentaCache) } }
    }

    /**
     * El grupo para buscar las piezas de un grupo que lleva una de tus cuentas aparte del grupo del autopiloto (v1.294): como
     * [grupoParaFarmear], con los miembros de [miembrosDe] ([lider] primero, con el papel de cada una entre ellas y los buffs que se dan) y, de
     * cada una, su build, su mochila, sus pociones, lo que ignora su bot, su zeny y el peso que le queda. Null si quedan menos de dos.
     */
    fun grupoParaFarmearDe(lider: Acompanante, otros: List<Acompanante>): Pair<List<roidle.nucleo.CazaEnGrupo.Miembro>, List<roidle.nucleo.PlanDeFarmeo.Integrante>>? {
        val d = Registro.datos
        val grupo = miembrosDe(lider, otros) ?: return null
        val todas = listOf(lider) + otros.filter { it !== lider }
        fun evitados(c: org.json.JSONObject?) = c?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() }.orEmpty()
        val lista = grupo.mapNotNull { m ->
            val a = todas.firstOrNull { it.quien() == m.nombre } ?: return@mapNotNull null
            val clase = roidle.nucleo.DirectorDeEquipo.claseDe(a.claseId)
            roidle.nucleo.PlanDeFarmeo.Integrante(m.nombre, a.luchador(d) ?: return@mapNotNull null, clase, a.build, a.mochila, lider = a === lider,
                apoyo = a.esApoyoPuro() || !m.ataca || roidle.nucleo.PlanDeFarmeo.esSacerdote(clase), tanque = m.tanque,
                habilidades = a.habilidades(d), spMax = a.spMax(), pocion = pocionDe(a, d), evitar = evitados(a.config), farmarPorConta = a.farmarPorConta == true,
                fueraDeLaBuild = fueraDeLaBuild, zeny = a.parametro("Zeny"),
                pesoLibre = Registro.pesoParaPociones(a.parametro("Peso"), a.parametro("Peso máximo"), a.mochila,
                    { Registro.cuantoVender(it, a.misiones) }) { a.sePuedeVender(it) },
                // «Farmear el equipo» apagado en su ficha: caza con su grupo, pero sus piezas no se buscan.
                buscaPiezas = buscaSusPiezas(a.nombre))
        }
        return if (lista.size == grupo.size) grupo to lista else null
    }

    /** Si se buscan las piezas de [nombre] al farmear el equipo (v1.281): no, con «Farmear el equipo» apagado en su ficha. */
    private fun buscaSusPiezas(nombre: String) = roidle.nucleo.LoQueHaceCadaUno.hace(true, Preferencias.apagadasDe(null, nombre), "farmeo")

    /**
     * Cómo está cada uno ahora (v1.226), con los nombres de [grupoParaFarmear] (los de las piezas que buscan): su EXP base ganada desde que
     * conectó, su zeny y su mochila con lo puesto. Para el informe de cada salida de «Farmear el equipo»: los de su grupo ([deSuGrupo]).
     */
    fun fotosDelGrupo(): List<roidle.nucleo.PlanDeFarmeo.Foto> =
        listOf(roidle.nucleo.PlanDeFarmeo.Foto(nombrePrincipal().ifBlank { "principal" }, Registro.expGanada, Registro.parametro("Zeny"), Registro.mochila)) +
            (deSuGrupo() + ConOtroTelefono.compartidas).map { roidle.nucleo.PlanDeFarmeo.Foto(it.quien(), it.expGanada, it.parametro("Zeny"), it.mochila) }

    /**
     * Los que van con la principal, cacen o no en este momento: sin los que juegan por su cuenta ni los de otro de tus grupos (v1.357; el informe de una
     * salida de Draus y SandSliner sumaba también lo que ganaban GrinSluner y MordeSlime en otro mapa, y decía que no se perdía nada).
     */
    fun deSuGrupo(): List<Acompanante> = Acompanantes.conectados().filter { !it.independiente }

    /**
     * La EXP base por hora del [grupo] en el mapa adonde iría si no saliera a buscar piezas (v1.357), para lo que cuesta cada salida
     * ([roidle.nucleo.PlanDeFarmeo.evaluar]): el mejor de la última elección de mapa que aguanta ahora o, si todavía no hay ninguna (al abrir la app), el
     * mejor de los de su nivel que abren para todos ([acceso]). [evitar]: lo que ignora siempre, no el filtro de la salida. Null si no aguanta ninguno.
     */
    fun expDelMejorMapa(grupo: List<roidle.nucleo.CazaEnGrupo.Miembro>, acceso: Int, evitar: Set<Int>): Double? {
        val d = Registro.datos; val cat = Registro.catalogo
        fun exp(mapas: List<String>) =
            roidle.nucleo.PlanDeFarmeo.expDelMejorMapa(mapas, grupo, d, cat, Preferencias.expRepartidaCache, Registro.calibracion, evitar)
        decisionMapa?.opciones.orEmpty().sortedByDescending { it.esperado }.firstNotNullOfOrNull { exp(listOf(it.mapa)) }?.let { return it }
        val niveles = grupo.map { it.yo.nivel }.ifEmpty { return null }
        return exp((PlanificadorDeRuta.mapasPara(niveles.min(), d, cat) + PlanificadorDeRuta.mapasPara(niveles.max(), d, cat)).distinct()
            .filter { Registro.esMapaDeCaza(it) == true && roidle.nucleo.AccesoDelGrupo.entran(it, minOf(acceso, niveles.min()), d, cat) })
    }

    /** Lo último que se miró de [sirveParaLaExp]: el mapa con el grupo, cuándo y si sirve. */
    @Volatile private var expAlSeguir: Triple<String, Long, Boolean>? = null

    /**
     * Con el grupo que lleva el otro teléfono (v1.385), si [mapa] (el que eligió) sirve para gastar los objetos de EXP de las de aquí: da al menos el 85 %
     * de la EXP del mejor de su nivel. Es una cuenta larga: se hace al cambiar el mapa o el grupo, y cada media hora.
     */
    private fun sirveParaLaExp(mapa: String, grupo: List<roidle.nucleo.CazaEnGrupo.Miembro>, acceso: Int, evitar: Set<Int>, ahora: Long): Boolean {
        val clave = "$mapa|" + grupo.map { "${it.nombre}:${it.yo.nivel}" }.sorted().joinToString(",")
        expAlSeguir?.takeIf { it.first == clave && ahora - it.second < 30 * 60_000L }?.let { return it.third }
        val aqui = if (Registro.esMapaDeCaza(mapa) != true) null else roidle.nucleo.PlanDeFarmeo.expDelMejorMapa(listOf(mapa), grupo, Registro.datos, Registro.catalogo,
            Preferencias.expRepartidaCache, Registro.calibracion, evitar)
        val sirve = aqui != null && aqui >= 0.85 * (expDelMejorMapa(grupo, acceso, evitar) ?: aqui)
        expAlSeguir = Triple(clave, ahora, sirve)
        return sirve
    }

    /** En grupo: el del juego con más de uno, o tus acompañantes cazando contigo (lo mismo que cuentan ellos). */
    private fun enGrupoConMas() = Registro.grupo?.let { it.enGrupo && it.miembros.size > 1 } == true

    /**
     * El equipo según el mapa (v1.236; [roidle.nucleo.EquipoDelMapa]): lo que cada uno se pondría ahora en su mapa, por nombre. Lo calcula la
     * vuelta del autopiloto y lo pone la caza ([Caza]) si sigue en ese mapa y con esa pieza en la mochila.
     */
    val equipoDelMapa = java.util.concurrent.ConcurrentHashMap<String, roidle.nucleo.EquipoDelMapa.Eleccion>()

    /**
     * Lo de la mochila de [nombre] que en [mapa] rinde más que lo puesto, medido con el motor (sin lo que piden sus misiones aceptadas), y lo
     * que rinde más en los otros dos mapas donde más caza ([roidle.nucleo.ProgresoDiario.mapasFrecuentes]): eso se guarda para cuando vuelva
     * (no se vende mientras quepa en el peso).
     */
    private fun elegirPorMapa(nombre: String, yo: roidle.nucleo.Luchador, clase: String?, build: roidle.nucleo.Build?, mochila: List<roidle.nucleo.EnMochila>, mapa: String,
                              misiones: roidle.nucleo.ListaDeMisiones?, evitar: Set<Int>, pocion: roidle.nucleo.Pocion, cal: Double,
                              hab: List<roidle.nucleo.HabilidadOfensiva>?, spMax: Int, recibeGolpes: Boolean) {
        if (nombre.isBlank()) return
        val d = Registro.datos
        val cat = Registro.catalogo
        val ahora = System.currentTimeMillis()
        val sueltos = mochila.filter { !it.equipado }.groupBy { it.itemId }.mapValues { (_, l) -> l.sumOf { it.cantidad } }
        // Con «Solo la build» (v1.356), solo entre las piezas de su build.
        val candidatas = roidle.nucleo.EquipoDelMapa.candidatas(mochila, d, clase, yo.nivel,
                build?.takeIf { !fueraDeLaBuild }?.let { roidle.nucleo.EquipoDeBuild.deAhoraEnAdelante(it, yo.nivel) })
            .filter { (sueltos[it.itemId] ?: 0) > Registro.pedidoPorMisiones(it.itemId, misiones) }
        val aqui = mapa.substringBefore('@').removeSuffix(".gat")
        // Con dos dagas (v1.385; [roidle.nucleo.DosArmas]), en la mano izquierda no se prueba un escudo.
        val deLaIzquierda = if (yo.segundaArma != null || roidle.nucleo.DosArmas.enLugarDelEscudo(build?.equipoEn(yo.nivel), clase, mochila, d)) roidle.nucleo.DosArmas.IZQUIERDA else 0
        val e = roidle.nucleo.EquipoDelMapa.elegir(yo, mochila, d, cat, aqui, evitar, pocion, cal, hab, spMax, recibeGolpes, candidatas,
            Registro.equipoDelMapa.enPausa(nombre, aqui, ahora) or deLaIzquierda)
        if (e != null) equipoDelMapa[nombre] = e else equipoDelMapa.remove(nombre)
        if (candidatas.isEmpty()) return
        // Los otros mapas, solo si cambió lo que se prueba (o cada 30 min): son varias cuentas del motor por pieza.
        val otros = Registro.progreso.mapasFrecuentes(nombre).filter { it != aqui }.take(2)
        if (otros.isEmpty()) return
        val firma = (candidatas.map { "${it.indice}:${it.itemId}+${it.refino}:${it.cartasPuestas}" } + otros + yo.nivel.toString() +
            mochila.filter { it.equipado }.map { "${it.itemId}+${it.refino}@${it.puesto}" }.sorted()).joinToString("|")
        val (antes, en) = otrosMapasEn[nombre] ?: ("" to 0L)
        if (firma == antes && ahora - en < 30 * 60_000L) return
        otrosMapasEn[nombre] = firma to ahora
        for (otro in otros)
            roidle.nucleo.EquipoDelMapa.elegir(yo, mochila, d, cat, otro, evitar, pocion, cal, hab, spMax, recibeGolpes, candidatas, deLaIzquierda)
                ?.let { Registro.equipoDelMapa.anotar(nombre, it, ahora, puesta = false) }
    }

    /** Cuándo y con qué se probaron por última vez los otros mapas de cada uno ([elegirPorMapa]). */
    private val otrosMapasEn = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Long>>()

    /**
     * El nivel del que menos tiene entre los que cazan contigo: tus acompañantes conectados (estén donde estén en este
     * momento) y los del grupo del juego en línea. Ningún mapa que abra por encima se propone ni se elige.
     */
    fun nivelDeAcceso(propio: Int): Int {
        // Sin el apoyo atrasado que caza por su cuenta (no va con el grupo hasta alcanzarlo): si no, el grupo bajaba a sus mapas.
        val aparte = Acompanantes.conectados().filter { it.porSuCuenta }.map { it.nombre.lowercase() }.filter { it.isNotBlank() }.toSet()
        val grupo = Registro.grupo?.let { g -> if (aparte.isEmpty()) g else g.copy(miembros = g.miembros.filter { it.nombre.lowercase() !in aparte }) }
        return roidle.nucleo.AccesoDelGrupo.nivel(propio, Acompanantes.conectados().filter { !it.porSuCuenta }.mapNotNull { it.nivel?.toInt() }, grupo)
    }

    /** Quién es el de menor nivel (para decirlo en pantalla); null si eres tú o no hay grupo. */
    fun elMenorDelGrupo(propio: Int): Pair<String, Int>? {
        // Sin los que cazan por su cuenta (el apoyo atrasado y, v1.269, los que juegan por su cuenta), como [nivelDeAcceso].
        val aparte = Acompanantes.conectados().filter { it.porSuCuenta }.map { it.nombre.lowercase() }.filter { it.isNotBlank() }.toSet()
        return (Acompanantes.conectados().filter { !it.porSuCuenta }.mapNotNull { a -> a.nivel?.toInt()?.let { a.quien() to it } } +
            (Registro.grupo?.takeIf { it.enGrupo }?.miembros?.filter { !it.yo && it.online && it.nivel > 0 && it.nombre.lowercase() !in aparte }
                ?.map { it.nombre to it.nivel } ?: emptyList()))
            .minByOrNull { it.second }?.takeIf { it.second < propio }
    }


    /** Lo que se decidió para el bot del acompañante. */
    data class ParaAcompanante(val config: org.json.JSONObject?, val avanza: Boolean, val texto: String, val aviso: String?)

    /**
     * El bot del acompañante: su papel (con el grupo de ahora), su lista de apoyo con lo que dice el
     * juego de sus habilidades, y su habilidad contra cada monstruo. [ParaAcompanante.config] es null si
     * ya lo tiene así. Null si aún faltan sus datos (lo dice [faltaAcompanante]).
     */
    /**
     * [enPrueba]: está haciendo su prueba de cambio de clase, solo (el grupo no lo mueve): su papel es el de alguien solo (un
     * Acólito o Sacerdote que en el grupo solo apoya, o uno marcado «solo apoyo», también ataca) y los ignorados son los de la
     * prueba ([ignorarPrueba]). Antes iba a su prueba con la config del grupo, sin atacar, y nunca mataba a los de la prueba.
     */
    fun calcularAcompanante(acomp: Acompanante, liderExterno: Boolean = false, filtroPase: List<Int>? = null, ensayoAtaque: Boolean = false, objetivoPase: Int? = null, ensayoNormal:Boolean=false,
                            enPrueba: Boolean = false, ignorarPrueba: List<Int>? = null,
                            /** El grupo caza su prueba de clase con él: sigue en el grupo (cura a todos) pero también ataca. */
                            atacaEnGrupo: Boolean = false,
                            /**
                             * v1.292: los de su grupo cuando lo lleva una de tus acompañantes (él incluido): los papeles se reparten entre ellos, sin la
                             * cuenta del lugar 0. Null: el grupo de la app (lo de siempre).
                             */
                            conSuGrupo: List<Acompanante>? = null,
                            /** v1.292: lo que ignora el líder de su grupo (vale para todo su grupo, como lo de la cuenta del lugar 0 para el de la app). */
                            ignorarDelLider: List<Int>? = null): ParaAcompanante? {
        val d = Registro.datos
        if (acomp.config == null) { acomp.falta = "su bot aún no mandó la config"; return null }
        if (acomp.skills.isEmpty()) { acomp.falta = "su bot aún no mandó sus habilidades"; return null }
        val (pa0, la) = perfilAcompanante(acomp, d) ?: run { acomp.falta = "faltan su nivel, atributos o HP"; return null }
        acomp.falta = ""
        val pa = if (enPrueba || atacaEnGrupo) pa0.copy(soloApoyo = false) else pa0
        // Un acompañante solo existe para ir en grupo: cuenta como grupo aunque el estado del juego aún no haya llegado.
        // Con la principal en su praça (30–60 min), los papeles se reparten entre los que quedan afuera: si no, un apoyo se
        // quedaba esa media hora apoyando a quien no está.
        val yo = if (conSuGrupo != null || liderExterno || enPrueba || Caza.principalEnPraca()) null else Registro.luchador()
        val perfiles = if (enPrueba) listOf(pa)
            else if (conSuGrupo != null) (listOf(pa) + conSuGrupo.filter { it !== acomp }.mapNotNull { perfilAcompanante(it, d)?.first })
            else listOfNotNull(yo?.let { perfilPrincipal(it) }) + perfilesAcompanantes(d, confirmados = false, aparte = acomp).map { it.second }.ifEmpty { listOf(pa) }
        // Con las del otro teléfono si el grupo va en dos (v1.385): ella va en el de la cuenta del lugar 0, salvo que la lleve otra o haga su prueba sola.
        val asign = if (enPrueba || conSuGrupo != null || liderExterno) roidle.nucleo.DecisorDeRoles.asignar(perfiles.distinctBy { it.nombre }, liderExterno && !enPrueba)
            else ConOtroTelefono.papeles(perfiles.distinctBy { it.nombre }, d)
        val a0 = asign[pa.nombre] ?: roidle.nucleo.DecisorDeRoles.rolNatural(pa).let { roidle.nucleo.DecisorDeRoles.Asignacion(it.first, it.second) }
        // Con el grupo cazando su prueba: el que solo apoya también ataca (los objetos que pide la prueba caen de lo que mata él) y
        // sigue curando al grupo.
        val a = if (atacaEnGrupo && a0.rol == roidle.nucleo.Rol.APOYO)
            roidle.nucleo.DecisorDeRoles.Asignacion(roidle.nucleo.Rol.APOYO_ATAQUE, "el grupo caza su prueba de clase: también ataca y sigue curando") else a0
        acomp.rol = a
        // El dúo con su pareja del grupo (v1.254): en su prueba de clase va solo, sin dúo.
        val duo = if (enPrueba) null else a0.duo
        val hayTanque = !enPrueba && asign.values.any { it.rol == roidle.nucleo.Rol.TANQUE }
        val mapa = acomp.mapa.ifBlank { Registro.mapaActual }
        // Lo que ignoras en BOT (la config de tu personaje principal) vale para todo el grupo.
        // Con la principal en su praça, sus ignorados son los de antes de entrar (la config de adentro va sin ellos y los
        // acompañantes de afuera atacaban lo que ignorabas). En su prueba, los de la prueba.
        val cfgPrincipal = Caza.configDeAntesDePraca() ?: Registro.config
        val vetados = (if (enPrueba) ignorarPrueba ?: roidle.nucleo.EditarConfig.evitadosDe(acomp.config!!) else null) ?: filtroPase
            ?: (if (conSuGrupo != null) ignorarDelLider ?: roidle.nucleo.EditarConfig.evitadosDe(acomp.config!!) else null)
            ?: cfgPrincipal?.takeUnless { liderExterno }?.let { Caza.ignoradosAntesDeSuZona() ?: roidle.nucleo.EditarConfig.evitadosDe(it) }
            ?: roidle.nucleo.EditarConfig.evitadosDe(acomp.config!!)
        val baseA = roidle.nucleo.EditarConfig.evitar(acomp.config!!, vetados)
        // Con los buffs que se dan en su grupo: el de la app o, si lo lleva una de tus acompañantes (v1.292), el suyo.
        val conGrupo = if (enPrueba) la else if (conSuGrupo != null) miembrosDe(conSuGrupo.first(), conSuGrupo.drop(1))?.firstOrNull { m -> m.nombre == pa.nombre }?.yo ?: la
            else yo?.let { miembrosDelGrupo(it)?.firstOrNull { m -> m.nombre == pa.nombre }?.yo } ?: la
        val grupoA = if (enPrueba) null else grupoDeApoyo(acomp.grupoDelBot, asign, liderExterno)
        val (c0, plan) = configDeRol(baseA, pa, conGrupo, acomp.habilidades(d), acomp.spMax(), mapa, a.rol, !enPrueba, hayTanque, acomp.parametro("SP")?.toInt(), grupoA, topeGeneral(acomp.limitesDelBot), duo)
        // En su prueba (sola o con el grupo) caza: el que solo apoya trae «cacar» apagado y así no mataba a ninguno de la prueba.
        // Fuera de la prueba, el que solo apoya vuelve a «cacar» apagado: la prueba lo encendía y nada lo volvía a apagar (la config
        // de después se arma con la copia del servidor, que lo seguía teniendo encendido), y el apoyo puro seguía cazando.
        // Y todo papel que ataca caza: antes, el apoyo que se quedaba solo pasaba a «apoyo y ataque» con la caza todavía apagada (parado).
        c0.put("cacar", roidle.nucleo.ConfigDeRol.caza(a.rol, enPrueba, atacaEnGrupo))
        if (filtroPase != null && a.rol != roidle.nucleo.Rol.APOYO) {
            c0.put("cacar",true)
            // Ensayo conservador del híbrido con habilidad ya aprendida y compatible. No cambia arma ni build.
            if (ensayoAtaque && objetivoPase != null && a.rol == roidle.nucleo.Rol.APOYO_ATAQUE &&
                roidle.nucleo.LecturaCombate.ataques(c0).isEmpty()) {
                val h = acomp.habilidades(d).filter { it.id in setOf(316,324) &&
                    roidle.nucleo.EstrategiaDeHabilidades.utilizable(la,it,acomp.spMax()) && it.sp in 1..acomp.spMax() }
                    .minByOrNull { it.sp }
                if (h != null) {
                    val skill = org.json.JSONObject().put("skillId",h.id).put("nivel","aprendido")
                    val skills = c0.optJSONObject("skills") ?: org.json.JSONObject()
                    skills.put("geral",org.json.JSONArray().put(skill))
                    skills.put("porMonstro",org.json.JSONObject().put(objetivoPase.toString(),org.json.JSONObject().put("herdar",false).put("lista",org.json.JSONArray().put(skill))))
                    c0.put("skills",skills).put("modoDeAtaque","skills-e-basico")
                }
            }
        }
        // Ensayo normal: solo habilidad aprendida, admitida y compatible; no elimina canciones.
        if(ensayoNormal && filtroPase==null && a.rol==roidle.nucleo.Rol.APOYO_ATAQUE){
            val h=acomp.habilidades(d).filter { it.id in setOf(316,324) && it.id in pa.ataquesDelJuego &&
                roidle.nucleo.EstrategiaDeHabilidades.utilizable(la,it,acomp.spMax()) && it.sp in 1..acomp.spMax() }.minByOrNull{it.sp}
            if(h!=null){
                val lista=org.json.JSONArray().put(org.json.JSONObject().put("skillId",h.id).put("nivel","aprendido"))
                val skills=c0.optJSONObject("skills")?:org.json.JSONObject()
                val por=skills.optJSONObject("porMonstro")?:org.json.JSONObject()
                por.keys().asSequence().toList().forEach { k ->
                    val o=por.optJSONObject(k)?:return@forEach
                    if(o.optJSONArray("lista")?.length()==0)o.put("lista",org.json.JSONArray(lista.toString()))
                }
                skills.put("geral",lista).put("porMonstro",por)
                c0.put("skills",skills).put("modoDeAtaque","skills-e-basico").put("cacar",true)
            }
        }
        // La prueba ofensiva del pase tampoco debe saltarse la reserva de SP.
        roidle.nucleo.ConfigDeRol.reservarSp(c0, baseA, acomp.parametro("SP")?.toInt(), acomp.spMax(), reanudar = false)
        // Sus pociones: las de su mochila, y el tanque al 50 %.
        val conPoc = roidle.nucleo.ConfigDeRol.pociones(c0, a.rol, true, acomp.mochila.map { it.itemId }, la.hpMax, la.atributos.vit, precioPocion, la.curaPocionPct)
            .let { x -> roidle.nucleo.ConfigDeRol.pocionesSp(x ?: c0, a.rol, acomp.mochila.map { it.itemId }, acomp.spMax(), precioPocion,
                roidle.nucleo.PatadasDeTaekwon.tomaPociones(c0, pa, acomp.spMax())) ?: x }
        // Su recogida queda como está en su bot (v1.372): la lleva [Caza.recogidaAcompanante], que la enciende o, en una salida con la bolsa
        // común donde recogen solo otros, la apaga. Hasta la v1.371 aquí se encendía siempre: cada guardado de su config deshacía lo apagado,
        // y a la tercera vez seguida la app dejaba de insistir y quedaba encendida (Angel, 26-dic: a MordeSlime, 3 apagadas y 3 encendidas).
        val c = conPoc ?: c0
        acomp.planTexto = plan?.razon ?: ""
        // Lo que quedó de verdad en su lista (en su orden, con a quién va cada buff y lo que está en pausa por SP).
        val idsApoyo = roidle.nucleo.ConfigDeRol.apoyos(pa, a.rol, true, hayTanque, grupoA, duo).map { it.optInt("skillId") }.toSet()
        val apoyo = c.optJSONObject("suporte")?.optJSONArray("lista")?.let { l -> (0 until l.length()).mapNotNull { l.optJSONObject(it) }.filter { it.optInt("skillId") in idsApoyo } } ?: emptyList()
        val noSalen = roidle.nucleo.AvisosDelBot.deLaConfig(c, acomp.skills, la.armaTipo, acomp.grupoDelBot.count { !it.yo })
        val texto = "rol ${a.rol.texto} (${a.razon}) · apoyo: " + (if (apoyo.isEmpty()) "ninguno" else roidle.nucleo.ConfigDeRol.resumenApoyo(apoyo, pa, grupoA)) +
            (plan?.let { " · contra cada monstruo: ${it.razon}" } ?: "") +
            (if (noSalen.isEmpty()) "" else " · OJO, no van a salir: " + noSalen.joinToString("; "))
        val aviso = if (apoyo.isEmpty() && a.rol in setOf(roidle.nucleo.Rol.APOYO, roidle.nucleo.Rol.APOYO_ATAQUE))
            "no veo habilidades de apoyo en lo que manda su bot: llegaron ${acomp.skills.size} (" +
                acomp.skills.filter { it.nivel > 0 }.take(12).joinToString(", ") { "${it.nombre} Nv ${it.nivel}" + (if (it.suporte.isNotBlank()) " [${it.suporte}]" else "") } + ")"
        else null
        return ParaAcompanante(c.takeIf { conPoc != null || roidle.nucleo.ConfigDeRol.distinta(acomp.config, it) }, if (filtroPase != null && a.rol != roidle.nucleo.Rol.APOYO) true else a.rol.avanza, texto, aviso)
    }

    /** El pase también calcula roles sin encender el autopiloto general. */
    fun rolesDelPase(): Map<String, roidle.nucleo.DecisorDeRoles.Asignacion> {
        val yo = Registro.luchador() ?: return emptyMap()
        return ConOtroTelefono.papeles((listOf(perfilPrincipal(yo)) +
            perfilesAcompanantes(Registro.datos, confirmados = false).map { it.second }).distinctBy { it.nombre })
    }

    /** Recalcula ataques compatibles y el filtro de la principal para el objetivo actual. */
    fun configPrincipalPase(ignorar: List<Int>, mapa: String): org.json.JSONObject? {
        val base = Registro.config ?: return null
        val yo = Registro.luchador() ?: return roidle.nucleo.EditarConfig.evitar(base,ignorar)
        val p = perfilPrincipal(yo)
        val asign = rolesDelPase()
        val rol = asign[p.nombre]?.rol ?: return roidle.nucleo.EditarConfig.evitar(base,ignorar)
        // Con los buffs del grupo, como el cálculo del autopiloto (v1.190): con números distintos los dos elegían otras habilidades
        // contra el objetivo y se pisaban la config (InvictoSkuner: 23 guardados por hora, «skills» 14 veces).
        val yoConGrupo = miembrosDelGrupo(yo)?.firstOrNull()?.yo ?: yo
        val cfg = configDeRol(roidle.nucleo.EditarConfig.evitar(base,ignorar),p,yoConGrupo,Registro.habilidades().orEmpty(),
            Registro.spMax(),mapa,rol,enGrupoConMas(),asign.values.any { it.rol == roidle.nucleo.Rol.TANQUE }, Registro.parametro("SP")?.toInt(),
            grupoPrincipal(asign), topeGeneral(Registro.limitesDelBot), asign[p.nombre]?.duo).first
        return cfg
    }

    /** ¿Hay no-muertos en el mapa (para Curar como ataque)? */
    private fun conNoMuertos(mapa: String, d: roidle.nucleo.DatosDelJuego): Boolean {
        val sp = d.mapas[mapa]?.spawn ?: return false
        val tot = sp.sumOf { it.second }.coerceAtLeast(1)
        return sp.sumOf { (id, n) -> d.monstruos[id]?.let { if (it.elemento == 9) n else 0 } ?: 0 } >= tot * 0.3
    }

    /** La config de rol para un personaje en [mapa]: su papel, su habilidad contra cada monstruo y su apoyo. */
    fun configDeRol(base: org.json.JSONObject, perfil: roidle.nucleo.PerfilDeCombate, yo: roidle.nucleo.Luchador, habilidades: List<roidle.nucleo.HabilidadOfensiva>, spMax: Int,
                    mapa: String, rol: roidle.nucleo.Rol, enGrupo: Boolean, hayTanque: Boolean, spActual: Int? = null,
                    grupo: roidle.nucleo.GrupoDeApoyo? = null, topeGeneral: Int = 5,
                    /** El dúo que le toca tocar en el grupo (v1.254, [roidle.nucleo.DecisorDeRoles.Asignacion.duo]). */
                    duo: Int? = null): Pair<org.json.JSONObject, roidle.nucleo.HabilidadesPorMonstruo.Plan?> {
        val d = Registro.datos
        val evitar = roidle.nucleo.EditarConfig.evitadosDe(base).toSet()
        // Los encantos de arma (Envenenar Arma…) solo donde ayudan contra los monstruos de este mapa.
        @Suppress("NAME_SHADOWING") val perfil = perfil.copy(sinEncantar = roidle.nucleo.Encantos.queNoConvienen(mapa, d, evitar))
        // El SP de los buffs que mantiene no está para atacar: ~10 % por buff, hasta la mitad.
        val apoyos = roidle.nucleo.ConfigDeRol.apoyos(perfil, rol, enGrupo, hayTanque, grupo, duo)
        val buffs = apoyos.count { it.optString("gatilho") == "manter" }
        // Quien no cura usa su habilidad con todos mientras tenga SP (v1.380); quien cura, solo con lo que paga el SP que recupera.
        val cuidaSuSp = roidle.nucleo.ConfigDeRol.cuidaSuSp(rol, apoyos)
        val plan = if (rol != roidle.nucleo.Rol.APOYO && d.mapas.containsKey(mapa)) roidle.nucleo.HabilidadesPorMonstruo.elegir(mapa, yo, d, Registro.catalogo, evitar, habilidades, spMax, Registro.calibracion, minOf(0.5, buffs * 0.1),
            perfil, roidle.nucleo.EditarConfig.skillsApagadas(base), mientrasTengaSp = !cuidaSuSp) else null
        val cfg = roidle.nucleo.ConfigDeRol.aplicar(base, perfil, rol, enGrupo, hayTanque, plan, conNoMuertos(mapa, d), grupo, topeGeneral, duo)
        // …y el propio bot le guarda SP para los buffs que mantiene.
        if (plan != null && !cuidaSuSp) roidle.nucleo.ConfigDeRol.guardarSp(cfg, { id -> perfil.delJuego[id]?.sp ?: 0 }, spMax)
        val reserva = roidle.nucleo.ConfigDeRol.reservarSp(cfg, base, spActual, spMax, reanudar = plan == null)
        // Quien cura: con poco SP, los buffs prescindibles esperan (el SP es para curar).
        roidle.nucleo.ConfigDeRol.reservarApoyo(cfg, base, spActual, spMax)
        val informe = if (reserva) plan?.copy(razon = "Reserva de SP: ataques activos en pausa hasta recuperar 45% (apoyos conservados)")
        else if (roidle.nucleo.ConfigDeRol.tripleNativo(perfil, rol)) plan?.copy(
            razon = plan.razon + " · Acción Triple: rotación nativa por monedas, sin estimación de DPS"
        ) else plan
        return cfg to informe
    }

    /**
     * Piezas de equipo ya intentadas (personaje|pieza → cuándo), para que el plan pase a la siguiente en vez de proponer cada
     * vuelta la misma que el servidor no dejó poner o que ya se compró hoy. Vale 24 h; se olvida al cerrar la app.
     */
    val intentosEquipo = java.util.concurrent.ConcurrentHashMap<String, Long>()
    fun anotarIntento(personaje: String, objeto: Int, ponerEn: Int, ahora: Long) {
        intentosEquipo[personaje.lowercase() + "|" + roidle.nucleo.DirectorDeEquipo.claveDeIntento(objeto, ponerEn)] = ahora
    }
    fun intentadasDe(personaje: String, ahora: Long = System.currentTimeMillis()): Set<String> {
        val pre = personaje.lowercase() + "|"
        return intentosEquipo.filter { (k, t) -> k.startsWith(pre) && ahora - t < 24 * 60 * 60_000L }.keys.map { it.removePrefix(pre) }.toSet()
    }

    // Lo último calculado (lo lee la pantalla).
    @Volatile var riesgo: SimuladorDeRiesgo.Eleccion? = null
    @Volatile var riesgoMapa: String = ""
    @Volatile var decisionMapa: EleccionDeMapa.Decision? = null
    /** Lo que falta de la Jornada de Midgard de la principal, por mapa (v1.185; lo calcula la elección de mapa, lo lee el diagnóstico). */
    @Volatile var jornadaPendiente: Map<String, roidle.nucleo.Jornada.Pendiente> = emptyMap()
    @Volatile var recomendaciones: List<AsesorDeEquipo.Recomendacion> = emptyList()
    @Volatile var ruta: PlanificadorDeRuta.Ruta? = null
    /**
     * El plan a largo plazo de cada personaje (v1.272; [roidle.nucleo.PlanALargoPlazo]): lo que vale su zeny en EXP (lo que adelanta su
     * ruta al 99 lo que la app compra y refina con él), lo que espera zeny y cuándo se compra cada cosa. Por nombre (en minúsculas): la
     * principal, los del grupo y los que juegan por su cuenta (su elección de mapa lo lee con [precioZenyDe]). Sin plan (nivel 99, sin
     * ruta, el que solo apoya), no está, y el mapa se valora como siempre.
     */
    @Volatile var preciosZeny: Map<String, roidle.nucleo.PlanALargoPlazo.Precio> = emptyMap()
    /** El de la principal (la pantalla y el diagnóstico). */
    val precioZeny: roidle.nucleo.PlanALargoPlazo.Precio? get() = preciosZeny[Registro.nombrePersonaje.lowercase()]
    /** Lo que vale el zeny en EXP para [nombre]; null sin plan. */
    fun precioZenyDe(nombre: String): Double? = preciosZeny[nombre.lowercase()]?.expPorZeny
    /** Lo que valió el zeny en la última elección de mapa (en grupo, el promedio; null = sin plan, como siempre): lo usa el pase de batalla. */
    @Volatile var expPorZenyElegido: Double? = null
    @Volatile var acciones: List<Accion> = emptyList()
    /**
     * Lo que dejaste para después con «Ahora no» en Bot (v1.258): la clave de la acción y hasta cuándo no se vuelve a proponer (1 h).
     * Solo la esconde de Bot: «Automático» hace lo suyo igual, y en Límites › Lo que propone sigue estando.
     */
    val pospuestas = java.util.concurrent.ConcurrentHashMap<String, Long>()
    fun pospuesta(clave: String, ahora: Long = System.currentTimeMillis()): Boolean = (pospuestas[clave] ?: 0L) > ahora
    fun posponer(clave: String, ahora: Long = System.currentTimeMillis()) {
        pospuestas.entries.removeIf { it.value <= ahora }
        pospuestas[clave] = ahora + POSPONER_MS
    }
    const val POSPONER_MS = 60 * 60_000L
    @Volatile var calculadoEn = 0L
    @Volatile var calculando = false
    @Volatile var ultimoError = ""
    /** Desde cuándo se explora un mapa (se le da 15 min antes de volver a decidir). */
    @Volatile var explorandoDesde = 0L
    @Volatile var ultimoCambioDeMapa = 0L
    /** El último cambio de mapa lo hiciste tú ([marcarViajeManual]): ahí se queda su media hora aunque otro rinda mucho más (v1.357). */
    @Volatile var cambioAMano = false
    /** Cambió de mapa: desde ahora se cuenta lo que se queda en él ([faltaParaCambiar]). */
    private fun cambioDeMapa(aMano: Boolean = false) { ultimoCambioDeMapa = System.currentTimeMillis(); cambioAMano = aMano }
    /** Lo que se queda en este mapa antes de ir solo al de [a]. */
    private fun esperaPara(a: Accion.Mapa): Long = if (cambioAMano) EleccionDeMapa.ENTRE_CAMBIOS_MS else a.espera
    /** Cuánto falta para que el modo automático vaya al mapa de [a] (0 o menos: en la próxima revisión). */
    fun faltaParaCambiar(a: Accion.Mapa, ahora: Long = System.currentTimeMillis()): Long = if (a.urgente) 0L else esperaPara(a) - (ahora - ultimoCambioDeMapa)
    /**
     * El mapa que elegiste para cazar un objeto («Cazar aquí», v1.201): el grupo se queda ahí hasta que elijas otro mapa o pongas
     * todo en automático. Mientras tanto el autopiloto no cambia de mapa (salvo un cambio urgente, que lo suelta).
     */
    @Volatile var mapaFijado: String? = null
        set(v) { field = v; alCambiarFijado?.invoke() }
    /**
     * Quien guarda [mapaFijado] (v1.274: con el nombre de la principal y el objeto que buscaba ahí, [Preferencias.guardarMapaFijadoPrincipal]):
     * lo ponen la pantalla y el servicio al empezar. Antes vivía solo en memoria y se perdía al cerrar la app.
     */
    @Volatile var alCambiarFijado: (() -> Unit)? = null
    /** Por qué no cambia de mapa ahora (null si hay un cambio en la lista). */
    @Volatile var estadoMapa: String? = null
    /**
     * El mapa que más EXP le da al grupo (v1.264), elegido por la EXP porque alguien tiene un bono de EXP para aprovechar ([porQueExp]: de
     * quién); null = el mapa no se eligió por la EXP. Cazando ahí (y en la Plaza de EXP) cada uno usa sus objetos de EXP
     * ([roidle.nucleo.Sesion.mapaDeMasExp], lo pone el servicio).
     */
    @Volatile var mapaMasExp: String? = null
    @Volatile var porQueExp: String? = null

    /**
     * El grupo cazando junto en el mapa de la principal (v1.266): la EXP por hora de cada uno como la reparte el juego (con la EXP repartida,
     * la misma parte para todos, también para el que solo apoya; sin ella, según el daño). La calcula la elección de mapa; null sin
     * acompañantes cazando con la principal.
     */
    @Volatile var grupoAqui: roidle.nucleo.CazaEnGrupo.Resultado? = null
    @Volatile var grupoAquiEn = 0L

    /**
     * La EXP por hora de [nombre] cazando con el grupo en [mapa] (v1.266; [grupoAqui]): null si no está en ese cálculo, si está en otro mapa
     * o si el cálculo tiene más de 15 min. Es lo que muestra la pantalla mientras no hay lo ganado de verdad: antes, lo que ganaría cada uno
     * cazando solo (cada uno con otra cifra, aunque el juego les da lo mismo) y el que solo apoya, «sin EXP».
     */
    fun expEnGrupo(nombre: String, mapa: String, ahora: Long = System.currentTimeMillis()): Double? {
        if (nombre.isBlank()) return null
        // También los grupos que llevan otras de tus cuentas (v1.292), mientras su líder lo siga llevando: antes, la de otro grupo salía con lo
        // que ganaría cazando sola.
        val grupos = listOfNotNull(grupoAqui?.let { it to grupoAquiEn }) +
            otrosGruposAqui.filterKeys { Acompanantes.de(it)?.lideraGrupo == true }.values
        for ((g, en) in grupos) {
            if (ahora - en > 15 * 60_000L || roidle.nucleo.Lugar.base(mapa) != roidle.nucleo.Lugar.base(g.mapa)) continue
            g.expHora.entries.firstOrNull { it.key.trim().equals(nombre.trim(), ignoreCase = true) }?.value?.takeIf { it > 0 && it.isFinite() }?.let { return it }
        }
        return null
    }

    /**
     * Lo que rinde aquí cada grupo que lleva otra de tus cuentas (v1.292), por la ranura de su líder y con cuándo se calculó: lo deja su
     * elección de mapa ([Caza]) con el mapa donde está. Para [expEnGrupo].
     */
    val otrosGruposAqui = java.util.concurrent.ConcurrentHashMap<Int, Pair<roidle.nucleo.CazaEnGrupo.Resultado, Long>>()

    /**
     * Lo que rendiría el grupo de cada forma en su mejor mapa (v1.375; [roidle.nucleo.ComoCazaElGrupo]), para elegir entre «En grupo» y «Farmear por
     * mi cuenta». Con «Farmear por mi cuenta», en cada vuelta; con «En grupo», cada [COMPARAR_CADA_MS]. Null sin grupo o sin calcular.
     */
    @Volatile var formasDeCazar: roidle.nucleo.ComoCazaElGrupo.Comparacion? = null
    @Volatile private var formasEn = 0L
    private const val COMPARAR_CADA_MS = 30 * 60_000L

    /** Cambiaste cómo caza el grupo (v1.375): el mapa se elige otra vez ya, sin esperar lo que le falte a este (también si fuiste tú a él). */
    fun cambioComoCazan() { ultimoCambioDeMapa = 0L; cambioAMano = false; explorandoDesde = 0L; formasEn = 0L }

    /**
     * Los mapas de [juntos] (lo que rinde el grupo junto en cada uno) con cada uno cazando su zona (v1.375, «Farmear por mi cuenta»;
     * [roidle.nucleo.PilotoDelPase.repartir], la misma cuenta con que después se separan ahí: [Caza]) y lo que rinde el grupo así. Desde la v1.378,
     * sin los mapas donde a alguien lo pueden matar en su zona, si hay otros. Vacío si nadie puede separarse.
     */
    private fun enSuZona(juntos: List<roidle.nucleo.CazaEnGrupo.Resultado>, grupo: List<roidle.nucleo.CazaEnGrupo.Miembro>,
                         integrantes: List<roidle.nucleo.PlanDeFarmeo.Integrante>, evitar: Set<Int>, cal: Double): Map<String, roidle.nucleo.PilotoDelPase.Zonas> {
        val ignorar = evitar.sorted()
        val r = juntos.mapNotNull { g ->
            roidle.nucleo.PilotoDelPase.repartir(null, roidle.nucleo.PilotoDelPase.Mapa(g.mapa, g.abatesHora, ignorar, g.riesgo), integrantes, grupo,
                Registro.datos, Registro.catalogo, Preferencias.expRepartidaCache, cal).zonas?.let { g.mapa to it }
        }
        return roidle.nucleo.PilotoDelPase.sinMuertes(r).toMap()
    }

    /**
     * Quién tiene un bono de EXP puesto que todavía suma, o un objeto de EXP para usar (v1.264, [roidle.nucleo.BonoDeExp.quiereMasExp]): la
     * principal o uno de [comps] (los que cazan con el grupo). En palabras («bonos de EXP de Ana»), o null si nadie.
     */
    private fun quienQuiereExp(comps: List<Acompanante>): String? {
        val yo = roidle.nucleo.BonoDeExp.quiereMasExp(Registro.mochila, Registro.estados.keys,
            roidle.nucleo.BonoDeExp.baseSirve(Registro.parametro("EXP base siguiente"), Registro.parametro("Nivel base")?.toInt()),
            roidle.nucleo.BonoDeExp.claseSirve(Registro.parametro("EXP de clase siguiente")))
        val ellos = comps.filter { a ->
            roidle.nucleo.BonoDeExp.quiereMasExp(a.mochila, a.estados.keys,
                roidle.nucleo.BonoDeExp.baseSirve(a.parametro("EXP base siguiente"), a.nivel?.toInt()),
                roidle.nucleo.BonoDeExp.claseSirve(a.parametro("EXP de clase siguiente")))
        }.map { it.quien() }
        val quienes = (if (yo) listOf(nombrePrincipal().ifBlank { "la cuenta que lleva el grupo" }) else emptyList()) + ellos
        if (quienes.isEmpty()) return null
        return "bonos de EXP de " + quienes.joinToString(", ")
    }

    /** El cambio de mapa en una frase: qué conviene, si lo hace solo y cuándo (lo lee la pantalla y el diagnóstico). */
    fun textoMapa(): String {
        if (calculadoEn == 0L) return "Mapa: aún no calcula (conéctate y espera ~2 min)."
        estadoMapa?.let { return it }
        mapaFijado?.let { f ->
            val porque = if (Registro.objetoBuscado != null) "lo elegiste para cazar un objeto" else "lo fijaste en Mapas"
            return "Mapa: se queda en ${Registro.datos.mapas[f]?.nombre ?: f} ($porque) hasta que elijas otro o lo sueltes."
        }
        val a = acciones.filterIsInstance<Accion.Mapa>().firstOrNull() ?: return "Mapa: sin cambios pendientes."
        val nombre = Registro.datos.mapas[a.mapa]?.nombre ?: a.mapa
        return when (modo) {
            Modo.APAGADO -> "Mapa: convendría $nombre (el autopiloto está apagado)."
            Modo.CONFIRMAR -> "Mapa: conviene $nombre — tócalo en «Hazlo» (modo «Me pregunta»)."
            Modo.AUTO -> {
                val falta = faltaParaCambiar(a)
                if (falta > 0) "Mapa: cambio solo a $nombre en ~${falta / 60_000 + 1} min (cambio de mapa como mucho cada ${esperaPara(a) / 60_000} min" +
                    (if (esperaPara(a) < EleccionDeMapa.ENTRE_CAMBIOS_MS) ": ahí rinde mucho más" else "") + ")."
                else "Mapa: cambio solo a $nombre en la próxima revisión (cada 3 min, después de la config de combate y del equipo)."
            }
        }
    }

    /**
     * Su hilo, con prioridad de fondo (v1.186): el cálculo no es urgente y así no le quita CPU a la conexión ni a la pantalla (en
     * los celulares con núcleos grandes y chicos, lo de fondo va a los que gastan menos batería).
     */
    private val hilo = Executors.newSingleThreadExecutor { tarea ->
        Thread({
            try { roidle.caza.Plataforma.deFondo() } catch (_: Throwable) {}
            tarea.run()
        }, "autopiloto").apply { isDaemon = true }
    }

    /**
     * Al elegir canal: los del canal al que fue y, para aprender qué parte del mapa suele tocar, los de todos sus canales. [masGente]
     * (v1.366): si fue al de más gente (lo normal) o al más vacío (la Guarida de los Jefes).
     */
    fun alCanal(mapa: String, jugadores: Int, total: Int = 0, masGente: Boolean = true) {
        synchronized(jugadoresPorMapa) { jugadoresPorMapa[mapa] = jugadores }
        if (total > 0) { memoria.canal(jugadores, total, masGente); alGuardarMemoria?.invoke() }
    }

    /**
     * Con cuántos compites en [mapa]: los del canal al que fue (si ya fue en esta sesión) o, si no, la parte del total del mapa que
     * suele tener el canal al que entra la app (no el total): desde la v1.366, el de más gente que no esté lleno (ahí el juego pone más
     * monstruos); donde los monstruos tardan en volver (la Guarida de los Jefes), el más vacío, como antes.
     */
    fun jugadores(mapa: String): Int = synchronized(jugadoresPorMapa) { jugadoresPorMapa[mapa] }
        ?: otrosDelCatalogo(mapa).let { total ->
            if (Registro.tardanEnVolver(mapa)) roidle.nucleo.Competencia.enCanal(total, memoria.parteDelCanal)
            else roidle.nucleo.Competencia.conMasGente(total, memoria.parteConMasGente)
        }

    /**
     * Los del mapa según el catálogo, sin los nuestros (v1.240): en el mapa donde ya está (al abrir la app cazando ahí, antes de
     * ver los canales), el total del catálogo lo cuenta a él y a los del grupo que están ahí. En la Guarida de los Jefes los que
     * vuelven se reparten con los demás ([roidle.nucleo.MotorDeCaza.conReaparicion]): contándose a sí mismo, se repartía consigo.
     */
    private fun otrosDelCatalogo(mapa: String): Int {
        val total = Registro.catalogo?.jugadores?.get(mapa) ?: 0
        val base = roidle.nucleo.Lugar.base(mapa)
        if (total <= 0 || roidle.nucleo.Lugar.base(Registro.mapaActual) != base) return total
        val delGrupo = Registro.grupo?.takeIf { it.enGrupo }?.miembros?.count { !it.yo && it.online && roidle.nucleo.Lugar.base(it.mapa) == base } ?: 0
        return (total - 1 - delGrupo).coerceAtLeast(0)
    }

    /** Una medida de 5 min (la llama Registro.medir): abates reales contra los calculados sin calibrar. */
    fun medir(mapa: String, abatesReales: Double, abatesCalculadosSinCalibrar: Double, minutos: Double) {
        memoria.medir(mapa, abatesReales, abatesCalculadosSinCalibrar, jugadores(mapa), minutos)
        alGuardarMemoria?.invoke()
    }

    /**
     * Una medida de 5 min del reparto en la Guarida (v1.243; la llama Registro.medir): cuánto se llevó cada uno de los demás del canal
     * respecto de ti, o null si la medida no dice nada del reparto (entonces va a [medir]).
     */
    fun medirReparto(mapa: String, abatesReales: Double, capacidad: Double, oferta: Double, otros: Int, minutos: Double): Double? =
        memoria.medirReparto(mapa, abatesReales, capacidad, oferta, otros, minutos)?.also { alGuardarMemoria?.invoke() }

    fun murio(mapa: String) { memoria.murio(mapa); alGuardarMemoria?.invoke() }

    /**
     * Quiénes cazan con la lista de ignorados de la principal (v1.271): su grupo, que la copia ([miembrosDelGrupo]), o ella sola. Su nombre,
     * el mismo de las muertes ([murioIgnorando]).
     */
    private fun conLaPrincipal(yo: roidle.nucleo.Luchador): List<roidle.nucleo.CazaEnGrupo.Miembro> =
        miembrosDelGrupo(yo) ?: listOf(miembroPrincipal(nombrePrincipal().ifBlank { "principal" }, yo, null))

    /**
     * Lo que de verdad ignora el bot de la principal (y el de su grupo, que copia la lista) al cazar a uno solo en [mapa] (v1.271,
     * [roidle.nucleo.Ignorados.proteger]): [ignorar] sin los agresivos que hacen daño y el grupo vence; el bot también los mata para que no se
     * le junten. Sin sus números, la lista tal cual. [anotar]: lo decidido va al registro (una vez por cambio); no al probar mapas.
     */
    fun juicioIgnorados(mapa: String, ignorar: Collection<Int>, anotar: Boolean = true): roidle.nucleo.Ignorados.Juicio {
        val yo = Registro.luchador() ?: return roidle.nucleo.Ignorados.Juicio(ignorar.distinct())
        val j = roidle.nucleo.Ignorados.proteger(ignorar, mapa, conLaPrincipal(yo), Registro.datos)
        if (anotar) anotarIgnorados(null, mapa, j)
        return j
    }

    fun protegerIgnorados(mapa: String, ignorar: Collection<Int>): List<Int> = juicioIgnorados(mapa, ignorar).ignorar

    /** Lo mismo para [a] cuando caza solo (su prueba de clase, o por su cuenta), con sus números. */
    fun protegerIgnoradosDe(a: Acompanante, mapa: String, ignorar: Collection<Int>): List<Int> {
        val d = Registro.datos
        val yo = a.luchador(d) ?: return ignorar.distinct()
        val j = roidle.nucleo.Ignorados.proteger(ignorar, mapa, listOf(miembro(a, a.quien(), yo, null, d)), d)
        anotarIgnorados(a.quien(), mapa, j)
        return j.ignorar
    }

    /** Lo último anotado de cada uno en cada mapa ([anotarIgnorados]): la firma de lo decidido. */
    private val ignoradosAnotados = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** Lo decidido que hay que contar, por «quién|mapa» (para el diagnóstico): «Campo de Geffen (02): el bot también mata a…». */
    val ignoradosDecididos = java.util.concurrent.ConcurrentHashMap<String, String>()

    /** Anota lo decidido con los ignorados de [quien] (null = la principal) en [mapa], solo si cambió. */
    fun anotarIgnorados(quien: String?, mapa: String, j: roidle.nucleo.Ignorados.Juicio) {
        val clave = (quien ?: nombrePrincipal().ifBlank { "Tu cuenta" }) + "|" + roidle.nucleo.Lugar.base(mapa)
        if (ignoradosAnotados.put(clave, j.firma) == j.firma) return
        val donde = Registro.datos.mapas[roidle.nucleo.Lugar.base(mapa)]?.nombre ?: mapa
        val texto = j.texto() ?: run { ignoradosDecididos.remove(clave); return }
        ignoradosDecididos[clave] = "$donde: $texto"
        Registro.anotar((quien?.let { "[$it] " } ?: "") + "Ignorados en $donde: $texto.")
    }

    /**
     * [quien] murió en [mapa] con [config] en su bot (v1.271): si ignoraba agresivos de ese mapa, durante 6 h ahí se cuida de más
     * ([roidle.nucleo.Ignorados.murio]) y se anota.
     */
    fun murioIgnorando(quien: String, mapa: String, config: org.json.JSONObject?) {
        val c = config ?: return
        if (!roidle.nucleo.Ignorados.murio(quien, mapa, roidle.nucleo.EditarConfig.evitadosDe(c), Registro.datos)) return
        val donde = Registro.datos.mapas[roidle.nucleo.Lugar.base(mapa)]?.nombre ?: mapa
        Registro.anotar("[$quien] Murió en $donde ignorando monstruos agresivos: ahí el bot se defiende de más durante 6 h (también de los que pegan poco).")
    }

    @Volatile var alGuardarMemoria: (() -> Unit)? = null

    /**
     * A dónde volver tras morir en [mapa]: si ahí se muere seguido, al mejor mapa seguro calculado. Solo en «Automático», con el bot
     * de [s] sin apagar por ti y sin estar en el grupo de otro líder (antes se movía también con el autopiloto apagado o en «Me
     * pregunta», con el bot que apagaste o siguiendo a otro), y el cambio cuenta para la pausa de 30 min entre cambios de mapa
     * (antes no: el autopiloto lo podía volver a mover enseguida).
     */
    fun destinoTrasMorir(mapa: String, s: roidle.nucleo.Sesion, soloSiNoAbre: Boolean = false): String? {
        configDeLaVuelta = null
        if (modo != Modo.AUTO || s.pausadoPorTi || !Registro.eligeElMapa) return null
        // Un mapa que no abre para alguien que caza contigo (v1.289: lo eligió el piloto de misiones mientras ese no contaba, porque lo jugabas a
        // mano o estaba desconectado) no se repite: el mejor de los calculados que abre para todos, el mismo al que el autopiloto la movería.
        // Antes volvía ahí y el apoyo, que no entraba, cazaba aparte.
        val destino = otroQueAbreParaTodos(mapa) ?: run {
            if (soloSiNoAbre) return null
            val simulado = if (riesgoMapa == mapa) riesgo?.mejor?.muertesPorHora ?: 0.0 else 0.0
            // Las muertes se olvidan con el tiempo: dos seguidas suman casi 2. El tope por hora es el de la elección de mapa.
            if (!memoria.peligroso(mapa, simulado)) return null
            decisionMapa?.opciones?.filter { it.mapa != mapa }?.maxByOrNull { it.esperado }?.mapa ?: return null
        }
        cambioDeMapa(); explorandoDesde = 0
        // Morir seguido en el mapa que elegiste para cazar un objeto lo suelta, con los monstruos que ignoraba ahí (v1.212: antes
        // seguía «fijado»: la pantalla decía que se quedaba en ese mapa, el autopiloto no lo movía más y en el mapa nuevo el bot
        // seguía ignorando a los monstruos del otro, que pueden ser todos los de aquí).
        configDeLaVuelta = if (soltarFijado(destino)) Registro.configPara(Registro.config, emptyList(), null) else null
        return destino
    }

    /**
     * Si [mapa] no abre para alguien que caza contigo ([nivelDeAcceso], v1.289), el mejor de los mapas que calculó el autopiloto que abren para
     * todos; null si abre, si lo fijaste tú o si no hay otro.
     */
    private fun otroQueAbreParaTodos(mapa: String): String? {
        val yo = Registro.luchador() ?: return null
        if (mapaFijado == mapa) return null
        val d = Registro.datos; val cat = Registro.catalogo
        val acceso = nivelDeAcceso(yo.nivel)
        if (roidle.nucleo.AccesoDelGrupo.entran(mapa, acceso, d, cat)) return null
        return decisionMapa?.opciones?.filter { it.mapa != mapa && roidle.nucleo.AccesoDelGrupo.entran(it.mapa, acceso, d, cat) }?.maxByOrNull { it.esperado }?.mapa
    }

    /** La config con que vuelve a cazar tras morir en el mapa que dio [destinoTrasMorir] (la pide la sesión enseguida; null = la de ahora). */
    @Volatile private var configDeLaVuelta: org.json.JSONObject? = null

    fun configTrasMorir(): org.json.JSONObject? = configDeLaVuelta.also { configDeLaVuelta = null }

    /**
     * Suelta el mapa que elegiste para cazar un objeto («Cazar aquí») al irse a [destino], otro mapa: true si estaba fijado (sus
     * monstruos ignorados eran los de ese mapa: quien llama los quita).
     */
    private fun soltarFijado(destino: String): Boolean {
        val f = mapaFijado ?: return false
        if (f == destino) return false
        mapaFijado = null; Registro.objetoBuscado = null
        return true
    }

    /** Pociones que se pueden usar: las que vende la tienda de pociones y las que trae la mochila. */
    /** Precio de una poción (0 la de la cuenta; si no se sabe, null). */
    private val precioPocion: (Int) -> Int? = { id -> if (id >= 9_000_000) 0 else Registro.datos.objeto(id)?.precioCompra?.takeIf { it > 0 } }

    private fun pocionesPosibles(): List<Pocion> {
        val d = Registro.datos
        val ids = (Registro.tiendaDelMandado()?.items?.keys.orEmpty().filter { it in Pociones.CURA && it < 9_000_000 } +
            Registro.mochila.map { it.itemId }.filter { it in Pociones.CURA }).distinct()
        // Sin las muy chicas para su HP (una roja casi no cura a quien tiene mucha vida), si hay de otras.
        val yo = Registro.luchador()
        val bono = 1 + (yo?.atributos?.vit ?: 1) * 0.02
        val todas = ids.map { Pociones.de(listOf(it), d) }
        val justas = todas.filter { p -> yo == null || !Pociones.muyChica(p.curaProm * bono, yo.hpMax) }
        return justas.ifEmpty { todas }.ifEmpty { listOf(Registro.pocion()) }
    }

    /** Calcula todo en su hilo; [listo] corre después (en ese mismo hilo). */
    @Volatile private var firmaDecision: String? = null
    // Lo que hace viejo un cálculo: el mapa, tu perfil (nivel, atributos, equipo, papel y ataques), quiénes están en el
    // grupo (por nombre: no el perfil de cada uno, que cambia con cada viaje o reconexión y dejaba el cálculo siempre viejo),
    // la conexión, quién decide el mapa (piloto, pase, otro líder) y cómo caza el grupo (en grupo o «Farmear por mi cuenta», v1.375).
    private fun contextoDecision(): String = listOf(Registro.mapaActual,Registro.perfilHistorial(),
        Registro.grupo?.takeIf { it.enGrupo }?.miembros?.filter { it.online }?.map { it.nombre.lowercase() }?.sorted()?.joinToString(","),
        Registro.paso, Registro.piloto.activo, Registro.paseObjetivo?.toString(), Registro.grupoMiembro, ConOtroTelefono.leToca, Preferencias.porSuCuentaCache).joinToString("|")
    fun decisionVigente(): Boolean = firmaDecision != null && firmaDecision == contextoDecision()

    /** Se pidió calcular mientras ya se calculaba (p. ej. al subir de nivel): al terminar se vuelve a calcular con lo nuevo. */
    @Volatile private var otraVuelta: (() -> Unit)? = null

    @Synchronized fun calcular(listo: () -> Unit = {}) {
        // Dos pedidos mientras se calcula: se hacen los dos al terminar (antes el segundo borraba al primero).
        if (calculando) { val antes = otraVuelta; otraVuelta = if (antes == null) listo else ({ antes(); listo() }); return }
        calculando = true
        hilo.execute {
            var valido = false
            try {
                firmaDecision = null; acciones = emptyList(); planesEquipo = emptyMap(); estadoMapa = null
                ultimoError = ""
                val firma = contextoDecision()
                calcularYa()
                valido = ultimoError.isBlank() && firma == contextoDecision()
                if (valido) firmaDecision = firma
                // Lo de la principal vale solo con su contexto; el plan de cada acompañante se queda para su ficha (v1.278).
                else { acciones = emptyList(); planesEquipo = planesEquipo.filterKeys { !it.equals(Registro.nombrePersonaje, true) } }
            } catch (e: Exception) {
                firmaDecision = null; acciones = emptyList(); planesEquipo = emptyMap()
                ultimoError = "${e.javaClass.simpleName} · ${e.message}"
                Registro.anotar("Autopiloto: no pude calcular ($ultimoError).")
            } finally { calculando = false; calculadoEn = System.currentTimeMillis(); Registro.avisarPantalla() }
            if (valido) try { listo() } catch (e: Exception) { Registro.anotar("Autopiloto: ${e.message}") }
            // Lo que se pidió mientras tanto: una vuelta más, con los datos de ahora (antes se perdía hasta la siguiente en 5 min).
            val siguiente = synchronized(this) { otraVuelta.also { otraVuelta = null } }
            siguiente?.let { calcular(it) }
        }
    }

    /**
     * Sin la principal cazando en la app (a mano, el líder en el navegador, reconectando o detenida: v1.278): el plan de equipo y lo que vale
     * el zeny de cada acompañante que caza, con el papel que tiene donde caza (v1.358, [planAparte]). [vuelve]: la app la está reconectando; los
     * de su grupo siguen con el papel que tienen con ella. Lo de la principal (el mapa, su config, sus compras) no se toca. Antes no
     * se calculaba nada mientras tanto: ninguno compraba, refinaba con su plan ni se ponía lo que rinde más en su mapa.
     * [listo] corre después, en el hilo del cálculo; si ya se está calculando, espera a la vuelta siguiente (3 min).
     */
    @Synchronized fun calcularSinPrincipal(vuelve: Boolean = false, listo: () -> Unit = {}) {
        if (calculando) return
        calculando = true
        hilo.execute {
            var bien = false
            try { calcularAcompanantes(vuelve); bien = true }
            catch (e: Exception) { Registro.anotar("Autopiloto: no pude calcular el equipo de las otras cuentas (${e.javaClass.simpleName} · ${e.message}).") }
            finally { calculando = false; calculadoEn = System.currentTimeMillis(); Registro.avisarPantalla() }
            if (bien) try { listo() } catch (e: Exception) { Registro.anotar("Autopiloto: ${e.message}") }
            val siguiente = synchronized(this) { otraVuelta.also { otraVuelta = null } }
            siguiente?.let { calcular(it) }
        }
    }

    private fun calcularAcompanantes(vuelve: Boolean = false) {
        MotorDeCaza.nuevaVuelta()
        // Sin la principal, el mapa del grupo no lo elige el autopiloto: el «mapa por la EXP» de la última vuelta ya no vale.
        mapaMasExp = null
        val d = Registro.datos
        medirHabilidades(d, conPrincipal = false)
        val cal = Registro.calibracion
        val ahora = System.currentTimeMillis()
        val cazando = Acompanantes.cazando()
        val precios = HashMap<String, roidle.nucleo.PlanALargoPlazo.Precio>()
        for (a in cazando) precioSolo(a, d, cal, precios, ahora)
        preciosZeny = precios
        basesDelPlan.keys.retainAll(precios.keys + Registro.nombrePersonaje.lowercase())
        val planes = LinkedHashMap<String, roidle.nucleo.DirectorDeEquipo.Informe>()
        if (progresionEquipo) {
            val refinoAhora = roidle.nucleo.DirectorDeEquipo.forjaAutomaticaValidada
            for (a in cazando) planAparte(a, d, cal, refinoAhora, planes, if (vuelve) papelConLaPrincipal(a) else null)
        } else equipoDelMapa.clear()
        planesEquipo = planes
    }

    /** Lo que vale el zeny de [a] con su plan a largo plazo, si aún no está en [precios] (quien caza solo: v1.269, v1.278). */
    private fun precioSolo(a: Acompanante, d: roidle.nucleo.DatosDelJuego, cal: Double, precios: MutableMap<String, roidle.nucleo.PlanALargoPlazo.Precio>, ahora: Long) {
        if (a.nombre.isBlank() || a.nombre.lowercase() in precios) return
        val la = a.luchador(d) ?: return
        val cfgA = a.config
        val hab = a.habilidades(d).let { todas -> cfgA?.let { c -> todas.filter { it.id in roidle.nucleo.LecturaCombate.ataques(c) } } ?: todas }
        planDe(a.nombre, la, a.claseId?.let { roidle.nucleo.SeguirBuild.CLASES[it] }, roidle.nucleo.DirectorDeEquipo.claseDe(a.claseId), a.build, a.mochila, a.parametro("Zeny") ?: 0,
            cfgA?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() } ?: emptySet(), pocionDe(a, d), cal, hab, a.spMax(), a.parametro("EXP base") ?: 0,
            a.claseId?.let { c -> roidle.nucleo.Trascendidas.CLASES.containsKey(c) } == true, a.esApoyoPuro(), emptyList(), null, ahora)
            ?.let { precios[a.nombre.lowercase()] = it }
    }

    /**
     * El plan de equipo de [a] y su equipo del mapa, si tiene su config y su bot, de quien no entró en la cuenta del grupo del autopiloto: quien
     * juega por su cuenta (v1.269), el que caza aparte del grupo y, sin la principal en la app o sin el grupo formado, todos (v1.278). Con el
     * papel que tiene donde caza (v1.358): [papelDelGrupo], el del grupo de la principal, si va con ella; si no, el que tiene entre los suyos
     * ([conQuienesVa]), y solo quien de verdad caza sola se valora como quien recibe los golpes y mata sola. Hasta la v1.357 todas se
     * valoraban así, también las de un grupo que lleva otra de tus cuentas: a un Cazador le pesaba más una runa de DEF +3 que la Dactilera, y
     * «Farmear el equipo» decía que a nadie de su grupo le faltaba una pieza.
     */
    private fun planAparte(a: Acompanante, d: roidle.nucleo.DatosDelJuego, cal: Double, refinoAhora: Boolean,
                           planes: MutableMap<String, roidle.nucleo.DirectorDeEquipo.Informe>, papelDelGrupo: roidle.nucleo.PapelParaElEquipo? = null) {
        val cfgPropia = a.config
        if (cfgPropia == null || a.botLigado != true || a.nombre.isBlank() || a.nombre in planes) return
        val la = a.luchador(d) ?: return
        val suyas = if (papelDelGrupo == null) conQuienesVa(a) else null
        val papel = papelDelGrupo ?: papelDe(a, suyas, d)
        val clasePropia = roidle.nucleo.DirectorDeEquipo.claseDe(a.claseId)
        val evitarPropio = roidle.nucleo.EditarConfig.evitadosDe(cfgPropia).toSet()
        val pc = Pociones.de(roidle.nucleo.EditarConfig.pocionesDe(cfgPropia,"pocoesHp").first,d)
        val todas = a.habilidades(d)
        val hab = todas.filter { it.id in roidle.nucleo.LecturaCombate.ataques(cfgPropia) }
        // Lo que tiene que curar la que solo apoya, en el grupo que lleva otra de tus cuentas (v1.358, como en el del autopiloto). Con alguien que no
        // lleva la app no se sabe lo que le quitan.
        val curar = a.skills.firstOrNull { it.id == roidle.nucleo.Buffs.CURAR }?.nivel ?: 0
        val necesidad = if (curar <= 0 || !a.esApoyoPuro() || a.mapa.isBlank() || suyas == null || suyas.fuera > 0) null
            else miembrosDe(suyas.todas.first(), suyas.todas.drop(1))
                ?.let { roidle.nucleo.CazaEnGrupo.necesidadDeCura(a.mapa, it, a.quien(), curar, d, Registro.catalogo, cal, evitarPropio) }
        // Con quiénes caza, para medir con el motor de caza los conjuntos de su build (v1.368; [roidle.nucleo.ConjuntosMedidos]): el grupo que lleva
        // otra de tus cuentas, o ella sola. Con la principal pero lejos de ella ahora, con alguien que no lleva la app o sin los números de alguno
        // no se mide de nuevo: vale lo último medido con su grupo.
        val grupo = when {
            papelDelGrupo != null -> null
            suyas == null -> listOf(miembro(a, a.nombre, la, null, d))
            suyas.fuera > 0 -> null
            else -> miembrosDe(suyas.todas.first(), suyas.todas.drop(1))?.takeIf { it.size == suyas.todas.size }
        }
        planes[a.nombre] = midiendo(a.nombre, a.build, papel) { roidle.nucleo.DirectorDeEquipo.evaluar(a.nombre,la,clasePropia,a.build,a.esApoyoPuro(),a.mapa,a.mochila,d,Registro.catalogo,a.parametro("Zeny") ?: 0,reserva,topeHoras,mejoraEquipoPct,evitarPropio,pc,cal,hab,a.spMax(),
            aprendidas = todas, intentadas = intentadasDe(a.nombre), refinoAhora = refinoAhora,
            recibeGolpes = papel.recibeGolpes, atacantes = papel.atacantes, guardarPesos = true, grupo = grupo,
            fueraDeLaBuild = fueraDeLaBuild, nivelCurar = curar, necesidadDeCura = necesidad,
            refinoPorIgual = refinoPorIgual, ganancias = gananciasDelPlan(a.nombre),
            recienQuitada = { o -> Registro.quitadaHasta(a.nombre, o, a.mochila, a.build, la.nivel) != null }) }
        if (a.esApoyoPuro()) equipoDelMapa.remove(a.nombre)
        else elegirPorMapa(a.nombre, la, clasePropia, a.build, a.mochila, a.mapa, a.misiones, evitarPropio, pc, cal, hab, a.spMax(), papel.recibeGolpes)
    }

    /** Con qué se midió lo que valen las piezas de alguien (v1.358): su build y su papel. */
    data class Medida(val build: String, val papel: roidle.nucleo.PapelParaElEquipo)

    /** La última medida de cada uno, por su nombre en minúsculas. */
    private val medidas = java.util.concurrent.ConcurrentHashMap<String, Medida>()

    /**
     * El plan de equipo de [nombre] ([evaluar]) con [papel]; si midió lo que valen sus piezas, anota con qué. En la ciudad o de viaje no se mide
     * (siguen los pesos de antes, los mismos): lo anotado tampoco cambia.
     */
    private inline fun midiendo(nombre: String, build: roidle.nucleo.Build?, papel: roidle.nucleo.PapelParaElEquipo,
                                evaluar: () -> roidle.nucleo.DirectorDeEquipo.Informe): roidle.nucleo.DirectorDeEquipo.Informe {
        val antes = roidle.nucleo.PesosDeRunas.de(build?.id)
        return evaluar().also {
            val ahora = roidle.nucleo.PesosDeRunas.de(build?.id)
            if (build != null && ahora != null && ahora !== antes) medidas[nombre.trim().lowercase()] = Medida(build.id, papel)
        }
    }

    /**
     * Con qué se valoran ahora las piezas de [quienes] (v1.358; sin los que aún no se miden): si cambió desde que se eligió lo que busca «Farmear
     * el equipo», se elige otra vez. La primera elección va segundos después de conectar y la primera medida, al minuto: hasta la v1.357 lo
     * elegido con los pesos de siempre (los de quien recibe los golpes) se quedaba 15 minutos.
     */
    fun comoSeValoran(quienes: Collection<String>): Map<String, Medida> =
        quienes.map { it.trim().lowercase() }.mapNotNull { n -> medidas[n]?.let { n to it } }.toMap()

    /** Si falta medir lo que valen las piezas de alguna de [builds] (v1.358). Se miden con el plan de equipo: con «Comprar y refinar equipo» apagado, nunca. */
    fun faltaMedir(builds: Collection<roidle.nucleo.Build?>): Boolean =
        progresionEquipo && builds.any { b -> b != null && roidle.nucleo.PesosDeRunas.de(b.id) == null }

    private fun calcularYa() {
        // Lo calculado en la vuelta anterior que ya venció se suelta (lo vigente se reutiliza: v1.186).
        MotorDeCaza.nuevaVuelta()
        val d = Registro.datos
        medirHabilidades(d)
        val yo = Registro.luchador() ?: run { ultimoError = "faltan tus números (nivel, atributos o HP)"; return }
        val cat = Registro.catalogo
        val mapa = Registro.mapaActual
        val cfg = Registro.config
        val evitar = cfg?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() } ?: emptySet()
        val cal = Registro.calibracion
        val clase = Registro.clase?.let { roidle.nucleo.SeguirBuild.CLASES[it] }
        // La que tiene de verdad, con la trascendida por su nombre (v1.346): con ella se decide el equipo (lo que es solo para
        // trascendidas no entra para la clase normal); [clase], la base, sigue para la ruta y las tablas.
        val claseEq = roidle.nucleo.DirectorDeEquipo.claseDe(Registro.clase)
        val zeny = Registro.parametro("Zeny") ?: 0
        val nuevas = ArrayList<Accion>()

        // 1) Riesgo y pociones en el mapa actual.
        if (mapa.isNotBlank() && d.mapas.containsKey(mapa)) {
            val e = SimuladorDeRiesgo.elegir(mapa, yo, d, cat, evitar, pocionesPosibles(), calibracion = cal, horas = 12.0, habilidades = Registro.habilidades(), spMax = Registro.spMax())
            riesgo = e; riesgoMapa = mapa
            val (actuales, umbralActual) = cfg?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp") } ?: (emptyList<Int>() to 50)
            // El mínimo de su papel (el tanque en grupo bebe al 50 % aunque la simulación diga menos): si no, las dos
            // reglas se contradicen y la config se «cambia» cada 5 min sin cambiar nada.
            // Los papeles, con los mismos acompañantes con los que se calculan los suyos (los que cazan, aunque uno esté un
            // rato en otro mapa): si no, la principal y un acompañante podían tomar los dos el papel de tanque, o ninguno.
            val perf0 = listOf(perfilPrincipal(yo)) + perfilesAcompanantes(d, confirmados = false).map { it.second }
            val rol0 = ConOtroTelefono.papeles(perf0, d)[perf0.first().nombre]?.rol ?: roidle.nucleo.Rol.CUERPO
            val piso = roidle.nucleo.ConfigDeRol.umbralMinimoDePocion(rol0, enGrupoConMas())
            if (e != null) {
                val objetivo = maxOf(e.mejor.umbral, piso)
                // Solo si falta esa poción en la lista o el % cambia: el orden lo pone el tamaño justo (ConfigDeRol.pociones). Subir
                // el % va siempre; bajarlo, con 10 o más de diferencia (antes los dos pedían 10: de 35 a 40 no subía nunca).
                // Bajar el % solo si la simulación lo pide 3 vueltas seguidas (v1.194): variaba entre 60 y 70 de una vuelta a otra y la
                // config se guardaba cada pocos minutos («sobrevivencia» 5 veces en una hora).
                val bajar = objetivo < umbralActual && roidle.nucleo.ConfigDeRol.cambiarUmbral(umbralActual, objetivo)
                if (bajar) { if (bajarUmbralA == objetivo) bajarUmbralVeces++ else { bajarUmbralA = objetivo; bajarUmbralVeces = 1 } } else bajarUmbralVeces = 0
                val cambiaUmbral = objetivo > umbralActual || (bajar && bajarUmbralVeces >= 3)
                if (cambiaUmbral || e.mejor.pocion.id !in actuales)
                    nuevas += Accion.Pociones(e.mejor.pocion, if (cambiaUmbral) objetivo else umbralActual, "Pociones: ${e.razon}" + (if (objetivo > e.mejor.umbral) "; al $objetivo% por ser ${rol0.texto}" else "") + " (ahora: al $umbralActual%)")
            }
        }

        // 1b) Roles: quién es tanque, quién pega, quién apoya; y la habilidad contra cada monstruo.
        run {
            val pPrin = perfilPrincipal(yo)
            val enGrupo = enGrupoConMas()
            val perfiles = listOf(pPrin) + perfilesAcompanantes(d, confirmados = false).map { it.second }
            val asign = ConOtroTelefono.papeles(perfiles, d)
            roles = asign
            val hayTanque = asign.values.any { it.rol == roidle.nucleo.Rol.TANQUE }
            val rolP = asign[pPrin.nombre]?.rol ?: roidle.nucleo.Rol.CUERPO
            var cfgP: org.json.JSONObject? = null
            if (cfg != null && mapa.isNotBlank()) {
                val yoConGrupo = miembrosDelGrupo(yo)?.firstOrNull()?.yo ?: yo
                val (c, plan) = configDeRol(cfg, pPrin, yoConGrupo, Registro.habilidades().orEmpty(), Registro.spMax(), mapa, rolP, enGrupo, hayTanque, Registro.parametro("SP")?.toInt(),
                    grupoPrincipal(asign), topeGeneral(Registro.limitesDelBot), asign[pPrin.nombre]?.duo)
                planPrincipal = plan
                // Las pociones elegidas por el riesgo simulado van en la misma config.
                var c2 = c
                nuevas.filterIsInstance<Accion.Pociones>().firstOrNull()?.let { pa ->
                    val (act, _) = roidle.nucleo.EditarConfig.pocionesDe(c2, "pocoesHp")
                    c2 = roidle.nucleo.EditarConfig.pociones(c2, "pocoesHp", (listOf(pa.pocion.id) + act).distinct(), pa.umbral)
                }
                // Pociones de su papel: el tanque bebe al 50 % aunque haya quien lo cure, con todas las que lleva.
                val conPoc = roidle.nucleo.ConfigDeRol.pociones(c2, rolP, enGrupo, Registro.mochila.map { it.itemId }, yo.hpMax, yo.atributos.vit, precioPocion, yo.curaPocionPct)
                    .let { x -> roidle.nucleo.ConfigDeRol.pocionesSp(x ?: c2, rolP, Registro.mochila.map { it.itemId }, Registro.spMax(), precioPocion,
                        roidle.nucleo.PatadasDeTaekwon.tomaPociones(c2, pPrin, Registro.spMax())) ?: x }
                if (conPoc != null) c2 = conPoc
                // Solo si de verdad cambia algo (también las pociones): la poción del riesgo y el orden del papel podían dejarla igual a la
                // que ya tiene, y se volvía a guardar la misma config en cada cálculo.
                if (roidle.nucleo.ConfigDeRol.distinta(cfg, c2) || roidle.nucleo.ConfigDeRol.firmaConPociones(cfg) != roidle.nucleo.ConfigDeRol.firmaConPociones(c2)) cfgP = c2
                // Ya quedó como se quería: la cuenta de intentos empieza de nuevo (si no, una config aceptada solo se podía
                // volver a mandar 2 veces en toda la sesión, aunque luego algo la cambiara).
                else { firmaRolPrincipal = ""; vecesRolPrincipal = 0 }
            }
            // El acompañante se configura aparte (Caza.configurarAcompanante), cada minuto.
            val cfgA: org.json.JSONObject? = null
            val rolA: roidle.nucleo.Rol? = null
            if (cfgP != null || cfgA != null) {
                val noSalen = cfgP?.let { roidle.nucleo.AvisosDelBot.deLaConfig(it, Registro.skills, yo.armaTipo, Registro.grupoDelBot.count { m -> !m.yo }) }.orEmpty()
                val texto = "Roles: " + asign.entries.joinToString(" · ") { "${it.key} = ${it.value.rol.texto} (${it.value.razon})" } +
                    (planPrincipal?.let { " — habilidades: ${it.razon}" } ?: "") +
                    (if (noSalen.isEmpty()) "" else " — OJO, no van a salir: " + noSalen.joinToString("; "))
                nuevas.removeAll { it is Accion.Pociones && cfgP != null }
                nuevas.add(0, Accion.Rol(cfgP, cfgA, rolP.avanza, rolA?.avanza ?: true, texto))
            }
        }

        // 1c) La ruta al 99, con tus números de hoy: se rehace al cambiar tu nivel, atributos, equipo, clase, build, calibración o poción, o
        // cada 30 min (v1.186; antes en cada vuelta, y era lo que más tardaba). Con la progresión de equipo (v1.272), sin las compras del asesor:
        // lo que se compra por el camino es lo del plan a largo plazo (las piezas de la build y el refino, lo que la app hace de verdad), y con
        // ella se valora el zeny al elegir el mapa.
        val ahoraRuta = System.currentTimeMillis()
        val habRuta = Registro.habilidades()
        // El zeny, por escalones (cada vez el doble): las compras de la ruta dependen de lo que alcanza, no de cada moneda.
        fun escalon(z: Long) = 63 - java.lang.Long.numberOfLeadingZeros(maxOf(1L, z))
        val pocion0 = Registro.pocion()
        val firmaR = listOf(yo.nivel, yo.atributos, clase, build?.id, Registro.medidor.factores.toSortedMap().toString(), "%.2f".format(cal), pocion0.id, evitar.sorted(), Registro.spMax(),
            habRuta?.map { "${it.id}:${it.nivel}" }?.sorted(), if (progresionEquipo) -1 else escalon(zeny), reserva, topeHoras, progresionEquipo,
            Registro.mochila.filter { it.equipado }.map { "${it.itemId}+${it.refino}@${it.puesto}" }.sorted()).joinToString("|")
        if (ruta == null || firmaR != firmaRuta || ahoraRuta - rutaEn >= RUTA_VALE_MS) {
            // Con tus habilidades, tu SP y lo que ignoras, como la elección de mapa (v1.186: antes a golpe normal y contra todos).
            ruta = PlanificadorDeRuta.planear(yo, clase, null, Registro.mochila, zeny, reserva, d, cat, build, cal, pocion0,
                expAhora = Registro.parametro("EXP base") ?: 0, topeHorasCompra = topeHoras, evaluarCompras = !progresionEquipo, habilidades = habRuta, spMax = Registro.spMax(), evitar = evitar,
                trans = Registro.clase?.let { c -> roidle.nucleo.Trascendidas.CLASES.containsKey(c) } == true)
            firmaRuta = firmaR; rutaEn = ahoraRuta
        }
        // 1d) El plan a largo plazo de la principal (v1.272): lo que vale su zeny en EXP, con su ruta y lo que falta pagar.
        val nombreP = Registro.nombrePersonaje
        val precios = HashMap<String, roidle.nucleo.PlanALargoPlazo.Precio>()
        val planP = planDe(nombreP, yo, clase, claseEq, build, Registro.mochila, zeny, evitar, pocion0, cal, habRuta, Registro.spMax(), Registro.parametro("EXP base") ?: 0,
            Registro.clase?.let { c -> roidle.nucleo.Trascendidas.CLASES.containsKey(c) } == true, roles[perfilPrincipal(yo).nombre]?.rol == roidle.nucleo.Rol.APOYO,
            recomendaciones, ruta.takeIf { progresionEquipo }, ahoraRuta)
        planP?.let { precios[nombreP.lowercase()] = it }

        // 2) Mapa: lo calculado × lo aprendido, con la gente de cada mapa y su riesgo simulado.
        val pocion = Registro.pocion()
        // Con gente cazando contigo, solo mapas donde entran todos (aunque alguno esté ahora en otro mapa o reconectando).
        val acceso = nivelDeAcceso(yo.nivel)
        val candidatos = PlanificadorDeRuta.mapasPara(yo.nivel, d, cat).filter { roidle.nucleo.AccesoDelGrupo.entran(it, acceso, d, cat) }
        // La Jornada de Midgard (v1.185): lo que falta en cada mapa suma EXP, repartida en lo que tarda en completarse.
        fun nivelDelMapa(m: String): Int? = cat?.mapa(m)?.nivelMedio?.takeIf { it > 0 }?.toInt() ?: d.mapas[m]?.abre
        val jornadaPrincipal = roidle.nucleo.Jornada.pendientes(Registro.misiones) { nivelDelMapa(it) }
        jornadaPendiente = jornadaPrincipal
        // Los monstruos que caza en cada mapa (sin jefes ni los que ignora), con qué parte de los abates es cada uno.
        val spawnDe = HashMap<String, List<Pair<roidle.nucleo.MonstruoInfo, Int>>>()
        fun spawn(m: String) = spawnDe.getOrPut(m) { d.mapas[m]?.spawn.orEmpty().mapNotNull { (id, n) -> d.monstruo(id, m)?.let { it to n } } }
        val partesDe = HashMap<String, (Int?) -> Double>()
        fun partes(m: String) = partesDe.getOrPut(m) { roidle.nucleo.Jornada.partes(spawn(m), evitar) }
        fun jornadaHora(m: String, abates: Double) = roidle.nucleo.Jornada.expHora(jornadaPrincipal[m], abates, partes(m))
        // Las piezas de la build que solo caen de monstruos (v1.185, con la progresión de equipo): en los mapas donde caen suman lo que
        // valen (media hora de la EXP de ese mapa por pieza, hasta 2 por hora), para ir a buscarlas cuando los mapas rinden parejo. Solo
        // de los monstruos que caza (los que ignora o los jefes no las sueltan para él).
        val faltanQueCaen = if (!progresionEquipo) emptyList() else roidle.nucleo.EquipoDeBuild.revisar(build, yo.nivel, claseEq, Registro.mochila, d)
            ?.lineas?.filter { it.estado == roidle.nucleo.EquipoDeBuild.Estado.CAE }.orEmpty()
        fun piezasPorHora(m: String, abates: Double): List<Pair<String, Double>> {
            if (faltanQueCaen.isEmpty()) return emptyList()
            val parte = partes(m)
            return faltanQueCaen.mapNotNull { l ->
                val porAbate = spawn(m).sumOf { (mo, _) -> parte(mo.id) * (mo.drops.firstOrNull { it.first == l.objeto }?.second ?: 0) / 10000.0 }
                if (porAbate <= 0) null else roidle.nucleo.EquipoDeBuild.nombreConRanuras(d.objeto(l.objeto), l.objeto) to porAbate * abates
            }
        }
        fun farmeoHora(m: String, abates: Double, expHora: Double) = minOf(piezasPorHora(m, abates).sumOf { it.second }, 2.0) * 0.5 * expHora
        // En cada mapa, con la munición que la app le pondría ahí (v1.357; con la que lleva puesta, un mapa se medía con la flecha del anterior).
        fun yoEn(m: String) = Registro.enElMapa(yo, m, evitar)
        val seguros = candidatos.mapNotNull { MotorDeCaza.rendimiento(it, yoEn(it), d, cat, evitar, pocion, cal, null, Registro.habilidades(), Registro.spMax()) }
            .filter { it.riesgo.orden <= Riesgo.POCIONES.orden }
        // El zeny a lo que vale en su plan a largo plazo (v1.272; sin plan, 1 zeny = 10 EXP como siempre).
        val expPorZenyP = planP?.expPorZeny
        fun valorSolo(r: roidle.nucleo.Rendimiento, porExp: Boolean = false) = roidle.nucleo.BonoDeExp.valorDelMapa(r.zenyHora, r.expHora, jornadaHora(r.mapa, r.abatesHora),
            if (porExp) 0.0 else farmeoHora(r.mapa, r.abatesHora, r.expHora), porExp, expPorZenyP)
        val rends = EleccionDeMapa.conLaDeAhora(seguros.sortedByDescending { valorSolo(it) }, mapa) { it.mapa }
        // En grupo (acompañante conectado), el valor y el riesgo de cada mapa son los del grupo cazando junto: los mapas
        // salen de los niveles de todos y no se descartan por lo que aguantarías solo (el tanque y las curas cuentan).
        // Con todos los que cazan con el grupo aunque en este momento no estén en tu mapa (v1.200: como los roles; antes, con uno en la
        // tienda o reconectando el mapa se valoraba como si no estuviera y el líder podía irse a otro mapa por eso). Los que van aparte
        // (praça, prueba de clase, mapa cerrado, nivel) no cuentan.
        val comps = if (enGrupoConMas()) perfilesAcompanantes(d, confirmados = false) else emptyList()
        // Y las del otro teléfono si el grupo va en dos (v1.385): el mapa tiene que servirles a todas, lo elija el teléfono que lo elija.
        val otras = if (enGrupoConMas()) delOtroTelefono() else emptyList()
        val miembrosGrupo = if (comps.isEmpty() && otras.isEmpty()) null else todosJuntos(yo, perfilPrincipal(yo), comps, otras, roles)
        notasBuffsGrupo = miembrosGrupo?.mapNotNull { m ->
            m.yo.notasHabilidades.filter { "del grupo" in it }.takeIf { it.isNotEmpty() }?.let { "${m.nombre}: " + it.joinToString(", ") }
        }?.joinToString(" · ").orEmpty()
        // Lo que le toca a cada uno cazando juntos aquí (v1.266), para la pantalla: con cualquier riesgo (la lista de abajo deja fuera los
        // arriesgados).
        grupoAqui = miembrosGrupo?.takeIf { mapa.isNotBlank() }?.let {
            roidle.nucleo.CazaEnGrupo.rendimiento(roidle.nucleo.Lugar.base(mapa), it, d, cat, Preferencias.expRepartidaCache, cal, evitar)
        }?.let { g ->
            // Cada uno en su zona ahora (v1.375): lo que les toca así.
            FarmeoDeEquipo.zonasDelPase?.takeIf { it.mapa == g.mapa && FarmeoDeEquipo.paseEnElMapa && FarmeoDeEquipo.salida == null && it.zonas.expHora.isNotEmpty() }?.zonas
                ?.let { z -> g.copy(expHora = z.expHora, abatesHora = z.abatesHora, zenyHoraGrupo = z.zenyHora) } ?: g
        }
        grupoAquiEn = System.currentTimeMillis()
        // Los objetos de EXP (v1.264, [roidle.nucleo.BonoDeExp]): si alguien del grupo tiene un bono de EXP puesto que todavía suma o un objeto
        // de EXP para usar, el mapa se elige por la EXP (la de todos, con la Jornada; el zeny solo desempata) y ahí se usan.
        val quiereExp = quienQuiereExp(if (miembrosGrupo != null) comps.map { it.first } else emptyList())
        val porExp = quiereExp != null
        // El plan de cada uno del grupo (v1.272): en grupo, el zeny vale el promedio de lo que vale para cada uno de los que pegan.
        for ((a, pa, la) in comps) {
            val cfgA = a.config
            val hab = a.habilidades(d).let { todas -> cfgA?.let { c -> todas.filter { it.id in roidle.nucleo.LecturaCombate.ataques(c) } } ?: todas }
            planDe(a.nombre, la, pa.clase, roidle.nucleo.DirectorDeEquipo.claseDe(a.claseId), a.build, a.mochila, a.parametro("Zeny") ?: 0, cfgA?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() } ?: emptySet(),
                pocionDe(a, d), cal, hab, a.spMax(), a.parametro("EXP base") ?: 0, a.claseId?.let { c -> roidle.nucleo.Trascendidas.CLASES.containsKey(c) } == true,
                a.esApoyoPuro() || roles[pa.nombre]?.rol == roidle.nucleo.Rol.APOYO, emptyList(), null, ahoraRuta)?.let { precios[a.nombre.lowercase()] = it }
        }
        val expPorZenyGrupo = roidle.nucleo.PlanALargoPlazo.expPorZenyDelGrupo(listOf(planP) + comps.map { (a, _, _) -> precios[a.nombre.lowercase()] })
        // Los mapas donde el grupo caza cada uno en su zona, con «Farmear por mi cuenta» (v1.375); vacío: juntos.
        var separadosEn = emptyMap<String, roidle.nucleo.PilotoDelPase.Zonas>()
        // El mapa de siempre lo calcula un solo teléfono (v1.385; Angel: «El mapa del equipo igual con que 1 teléfono lo calculé estaría bien»): el que sigue
        // al otro, o lleva el grupo solo a lo suyo, no lo compara (es la cuenta más larga de la vuelta).
        val loCalculaElOtro = ConOtroTelefono.sigue || ConOtroTelefono.soloLoSuyo
        val opciones = if (loCalculaElOtro) { formasDeCazar = null; emptyList() } else if (miembrosGrupo != null) {
            // La Jornada de cada uno: el abate de cualquiera del grupo en el mapa cuenta para todos.
            val jornadas = listOf(jornadaPrincipal) + comps.map { (a, _, _) -> roidle.nucleo.Jornada.pendientes(a.misiones) { nivelDelMapa(it) } }
            fun jornadaGrupo(m: String, abates: Double) = jornadas.sumOf { roidle.nucleo.Jornada.expHora(it[m], abates, partes(m)) }
            val niveles = miembrosGrupo.map { it.yo.nivel }
            // Solo mapas que el de menor nivel ya puede abrir (si no, él no entra).
            val deGrupo = (PlanificadorDeRuta.mapasPara(niveles.min(), d, cat) + PlanificadorDeRuta.mapasPara(niveles.max(), d, cat) + candidatos).distinct()
                .filter { m -> roidle.nucleo.AccesoDelGrupo.entran(m, minOf(acceso, niveles.min()), d, cat) }
            val perfilMedido = Registro.perfilDelGrupo()
            fun valorDe(m: String, zeny: Double, exp: Double, abates: Double) =
                roidle.nucleo.BonoDeExp.valorDelMapa(zeny, exp, jornadaGrupo(m, abates), 0.0, porExp, expPorZenyGrupo)
            fun valor(g: roidle.nucleo.CazaEnGrupo.Resultado) = valorDe(g.mapa, g.zenyHoraGrupo, g.expHora.values.sum(), g.abatesHora)
            val juntos = deGrupo.mapNotNull { m -> roidle.nucleo.CazaEnGrupo.rendimiento(m, miembrosGrupo, d, cat, Preferencias.expRepartidaCache, cal, evitar) }
                .filter { it.riesgo.orden <= Riesgo.POCIONES.orden }
            // «Farmear por mi cuenta» (v1.375; Angel, 26-dic: «me refiero a cuando automáticamente van cambiando de mapa que el bot calcula»): el mapa
            // se elige por lo que rinden ahí cada uno en su zona, no por lo que rinden juntos. Desde la v1.378 cazan su zona todos, siempre («Quita lo
            // de si no aguantan sigan al líder»), así que lo de cada uno cuenta según su riesgo ahí ([roidle.nucleo.PilotoDelPase.Zonas.cuenta]): sin eso
            // iban a los mapas que más dan juntos, donde solos gastan más de 1.000 pociones por hora. Sin nadie que pueda separarse, como siempre.
            val porSuCuenta = Preferencias.porSuCuentaCache && !Registro.grupoMiembro
            val zonas = if (porSuCuenta || ahoraRuta - formasEn >= COMPARAR_CADA_MS) enSuZona(juntos, miembrosGrupo, integrantesDe(miembrosGrupo, yo, comps, otras), evitar, cal) else null
            fun valorEnZonas(m: String, z: roidle.nucleo.PilotoDelPase.Zonas) = z.cuenta.let { c -> valorDe(m, c.zenyHora, c.expHora, c.abatesHora) }
            if (zonas != null) {
                formasDeCazar = juntos.maxByOrNull { valor(it) }?.let { g ->
                    roidle.nucleo.ComoCazaElGrupo.Comparacion(roidle.nucleo.ComoCazaElGrupo.Forma(g.mapa, g.expHora.values.sum(), g.abatesHora),
                        zonas.entries.maxByOrNull { (m, z) -> valorEnZonas(m, z) }
                            ?.let { (m, z) -> roidle.nucleo.ComoCazaElGrupo.Forma(m, z.expHora.values.sum(), z.abatesHora, z.farmean) })
                }
                formasEn = ahoraRuta
            }
            separadosEn = if (porSuCuenta) zonas.orEmpty() else emptyMap()
            juntos.filter { separadosEn.isEmpty() || it.mapa in separadosEn }
                .map { g -> Triple(g.mapa, separadosEn[g.mapa]?.let { valorEnZonas(g.mapa, it) } ?: valor(g), separadosEn[g.mapa]?.abatesHora ?: g.abatesHora) }
                .sortedByDescending { it.second }.let { l -> EleccionDeMapa.conLaDeAhora(l, mapa) { it.first } }
                .map { (m, vale, abates) ->
                    // Sin un perfil de grupo medible (alguien en otro mapa, reconectando…) no hay con qué comparar: sin la
                    // duda de «sin medir», que hacía explorar otro mapa en cada vuelta.
                    // Si el mapa ya se probó lo dicen las ventanas del grupo en ese mapa con cualquier perfil (subir de nivel o
                    // los ataques por monstruo de otro mapa cambian el perfil); el ajuste, solo con el perfil de ahora (y, v1.375, con los mismos
                    // cazando su zona).
                    val creencia = if (perfilMedido == null) roidle.nucleo.MemoriaDeMapas.Creencia(1.0, 0.0, 2)
                        else Registro.historial.creencia(roidle.nucleo.HistorialRendimiento.conZonas(perfilMedido, separadosEn[m]?.farmean.orEmpty()), m, abates,
                            corriente = roidle.nucleo.HistorialRendimiento.GRUPO)
                    EleccionDeMapa.Opcion(m, vale * creencia.ratio, creencia, jugadores(m), memoria.muertesParaElegir(m, 0.0))
                }
        } else {
            formasDeCazar = null
            // Sin acompañantes cazando contigo pero con alguien más en línea en el grupo del juego, el ritmo no se mide
            // (Registro.medir): como en grupo sin perfil medible, sin la duda de «sin medir». Antes dos mapas que nunca se iban a
            // medir se exploraban uno al otro cada 30 min. Lo ya aprendido de cada mapa vale igual.
            val sinMedir = Registro.sinMedidaSolo()
            // Por la EXP (v1.264), los mejores por la EXP (sin el farmeo de la build).
            val porValor = if (!porExp) rends else EleccionDeMapa.conLaDeAhora(seguros.sortedByDescending { valorSolo(it, porExp = true) }, mapa) { it.mapa }
            porValor.map { r ->
                // Con el mismo cálculo del mapa (tus habilidades y tu calibración); antes se volvía a calcular sin ellas.
                val sim = SimuladorDeRiesgo.simular(r, yoEn(r.mapa), d, pocion, 50, horas = 6.0)?.muertesPorHora ?: 0.0
                val creencia = memoria.creencia(r.mapa, jugadores(r.mapa), cal).let { c -> if (sinMedir) roidle.nucleo.MemoriaDeMapas.Creencia(c.ratio, 0.0, 2) else c }
                EleccionDeMapa.Opcion(r.mapa, valorSolo(r, porExp), creencia, jugadores(r.mapa), memoria.muertesParaElegir(r.mapa, sim))
            }
        }
        val dm = EleccionDeMapa.decidir(opciones, mapa.ifBlank { null })
        decisionMapa = dm
        // Los que cazarán su zona en ese mapa (v1.375): desde ya, su equipo se valora como el de quien caza solo ([FarmeoDeEquipo.seValoraSolo]).
        // Mientras el grupo caza otra cosa (una pieza, el pase, una carta, una misión), el mapa no lo elige esto y cuenta lo que hacen ahí.
        if (dm != null && !Registro.piloto.activo && Registro.paseObjetivo == null && FarmeoDeEquipo.salida == null)
            separadosEn[dm.mapa]?.farmean?.forEach { FarmeoDeEquipo.vistoEnSuZona(it) }
        expPorZenyElegido = if (porExp) null else if (miembrosGrupo != null) expPorZenyGrupo else expPorZenyP
        // Donde se usan los objetos de EXP (v1.264): el mapa que eligió la EXP (no uno que solo se está probando). La sesión los usa al cazar ahí.
        porQueExp = quiereExp
        mapaMasExp = if (ConOtroTelefono.leToca == roidle.nucleo.QueLeToca.SEGUIR)
            mapa.takeIf { m -> porExp && m.isNotBlank() && miembrosGrupo != null && sirveParaLaExp(m, miembrosGrupo, acceso, evitar, ahoraRuta) }
            else dm?.takeIf { porExp && !it.explorar }?.mapa
        val notaExp = (quiereExp?.let { " · por la EXP ($it)" } ?: (if (miembrosGrupo != null) expPorZenyGrupo else expPorZenyP)?.let { " · " + roidle.nucleo.PlanALargoPlazo.textoCorto(it) } ?: "") +
            // Con «Farmear por mi cuenta» (v1.375): quiénes cazan su zona en ese mapa.
            (dm?.let { separadosEn[it.mapa] }?.let { z -> " · cada uno en su zona: ${z.farmean.joinToString(", ")}" } ?: "")
        val enPiloto = Registro.piloto.activo
        val explorandoTodavia = explorandoDesde > 0 && System.currentTimeMillis() - explorandoDesde < 15 * 60_000
        // En grupo como miembro, el mapa lo decide el líder.
        // Con el piloto del pase de batalla, el mapa lo decide él.
        // Si alguien del grupo no puede entrar al mapa donde estás (abre por encima de su nivel), no se espera a terminar de explorarlo.
        val cerradoParaAlguien = mapa.isNotBlank() && !roidle.nucleo.AccesoDelGrupo.entran(mapa, acceso, d, cat)
        // En una ciudad (v1.305) no se caza: lo que se esté midiendo no cuenta ([paradaEnCiudad] decide si va ya).
        val enCiudad = esCiudad(mapa)
        if (dm != null && dm.mapa != mapa && !enPiloto && (!explorandoTodavia || cerradoParaAlguien || enCiudad) && Registro.eligeElMapa && Registro.paseObjetivo == null)
            nuevas += Accion.Mapa(dm.mapa, dm.explorar, "Mapa: ${d.mapas[dm.mapa]?.nombre ?: dm.mapa} — " +
                (if (cerradoParaAlguien) "aquí no entra todo el grupo (abre en Nv ${roidle.nucleo.AccesoDelGrupo.abre(mapa, d, cat)} y el menor es Nv $acceso) · "
                else if (enCiudad) "aquí no se caza (es una ciudad) · " else "") + dm.razon + notaExp +
                (jornadaPrincipal[dm.mapa]?.let { " · ${roidle.nucleo.Jornada.texto(it)}" } ?: "") +
                // El farmeo de la build solo entra en la cuenta cazando solo (v1.200: en grupo salía en el texto sin haber contado).
                (rends.takeIf { miembrosGrupo == null }?.firstOrNull { it.mapa == dm.mapa }?.let { r -> piezasPorHora(dm.mapa, r.abatesHora) }?.takeIf { it.isNotEmpty() }
                    ?.let { l -> " · farmeo de la build: " + l.joinToString(", ") { (n, h) -> "$n (≈${"%.2f".format(h)} por hora)" } } ?: ""),
                urgente = cerradoParaAlguien, espera = EleccionDeMapa.espera(dm, mapa))
        // Por qué cambia o no de mapa (lo lee la pantalla); null = hay un cambio en la lista (textoMapa dice cuándo).
        val conviene = dm?.let { d.mapas[it.mapa]?.nombre ?: it.mapa }
        estadoMapa = when {
            // En dos teléfonos (v1.385): lo calcula el que lo lleva.
            ConOtroTelefono.leToca == roidle.nucleo.QueLeToca.ESPERAR -> "Mapa: lo elige el otro teléfono; estoy buscando su grupo."
            ConOtroTelefono.sigue -> "Mapa: lo elige ${ConOtroTelefono.quien}, en el otro teléfono."
            loCalculaElOtro && !enPiloto && Registro.paseObjetivo == null && FarmeoDeEquipo.salida == null ->
                "Mapa: el de siempre lo calcula el otro teléfono; este lleva al grupo solo a sus misiones, su pase, su equipo y sus cartas."
            loCalculaElOtro -> "Mapa: es el turno de este teléfono y lleva al grupo a lo suyo; el mapa de siempre lo calcula el otro."
            dm == null -> "Mapa: no encontré un mapa seguro que convenga con tus números de ahora; sigues donde estás."
            dm.mapa == mapa -> "Mapa: te quedas aquí — ${dm.razon}$notaExp."
            enPiloto -> "Mapa: convendría $conviene, pero el piloto de misiones decide el mapa mientras está activo."
            FarmeoDeEquipo.salida != null -> "Mapa: convendría $conviene, pero «Farmear el equipo» está en una salida (${FarmeoDeEquipo.texto.substringBefore(" · ")})."
            Registro.paseObjetivo != null -> "Mapa: convendría $conviene, pero " + (if (Registro.objetivoDeCarta) "el farmeo de cartas está buscando una." else "el pase de batalla está cazando una misión.")
            Registro.grupoMiembro -> "Mapa: lo decide el líder de tu grupo."
            explorandoTodavia && !cerradoParaAlguien -> "Mapa: estoy midiendo este mapa (15 min) antes de decidir otra vez."
            else -> null
        }

        // Los que no entraron con el grupo (por su cuenta, aparte de él o sin grupo formado: v1.278), con su plan solo.
        for (a in Acompanantes.cazando()) precioSolo(a, d, cal, precios, ahoraRuta)
        preciosZeny = precios
        // Lo de quien ya no está se suelta.
        basesDelPlan.keys.retainAll(precios.keys + nombreP.lowercase())

        // 3) Equipo: probado en tus mejores mapas de hoy.
        val mejoresMapas = rends.take(6).map { it.mapa }.ifEmpty { listOfNotNull(mapa.ifBlank { null }) }
        val preferidas = roidle.nucleo.LecturaCombate.armasPreferidas(build,false)
        val recs = AsesorDeEquipo.recomendar(yo, Registro.mochila, d, cat, claseEq, null, zeny, reserva, mejoresMapas, evitar, pocion, cal, topeHoras, descartadas,
            habilidades = Registro.habilidades(), spMax = Registro.spMax(), armasPreferidas = preferidas)
        recomendaciones = recs
        val planes = LinkedHashMap<String, roidle.nucleo.DirectorDeEquipo.Informe>()
        if (progresionEquipo) {
            val nombre = Registro.nombrePersonaje
            // La forja también va con misiones o el pase cazando (viajes de segundos): se cuenta con refinar una pieza para superar a
            // la del Eden siempre que el refino automático esté encendido.
            val refinoAhora = roidle.nucleo.DirectorDeEquipo.forjaAutomaticaValidada
            // Lo que vale cada runa (v1.223): la Defesa, la Esquiva y el HP, para quien recibe los golpes (el tanque, o el que caza solo);
            // la EXP que suben las demás, como su parte de la del grupo (entre los que pegan): [papelEnElGrupo].
            val papelMio = papelEnElGrupo(nombre)
            // El que apoya y cura (v1.231): su Curar y lo que tiene que curarle al tanque del grupo en su mapa (con los mismos del grupo con que
            // se elige el mapa); con eso se mide lo que valen su INT, su curación y lo de su SP.
            fun curarDe(skills: List<roidle.nucleo.SkillDelBot>) = skills.firstOrNull { it.id == roidle.nucleo.Buffs.CURAR }?.nivel ?: 0
            fun necesidad(quien: String, nivel: Int, enMapa: String) = if (nivel <= 0 || enMapa.isBlank()) null
                else miembrosGrupo?.let { roidle.nucleo.CazaEnGrupo.necesidadDeCura(enMapa, it, quien, nivel, d, cat, cal, evitar) }
            // Con quiénes caza, para medir con el motor de caza los conjuntos de su build (v1.368; [roidle.nucleo.ConjuntosMedidos]): su grupo (los
            // mismos con que se elige el mapa), o él solo si no tiene. En un grupo del que no se saben los números no se mide de nuevo: vale lo
            // último medido con su grupo.
            val grupoMio = when {
                FarmeoDeEquipo.cazaSolo(nombre) -> null
                miembrosGrupo != null -> miembrosGrupo.mapIndexed { i, m -> if (i == 0) m.copy(nombre = nombre) else m }
                enGrupoConMas() -> null
                else -> listOf(miembroPrincipal(nombre, yo, null))
            }
            if (cfg != null && Registro.bot?.ligado == true) planes[nombre] = midiendo(nombre, build, papelMio) { roidle.nucleo.DirectorDeEquipo.evaluar(nombre,yo,claseEq,build,roles[nombre]?.rol == roidle.nucleo.Rol.APOYO,mapa,Registro.mochila,d,cat,zeny,reserva,topeHoras,mejoraEquipoPct,evitar,pocion,cal,Registro.habilidadesConfiguradas(),Registro.spMax(),
                aprendidas = Registro.habilidades(), intentadas = intentadasDe(nombre), refinoAhora = refinoAhora,
                recibeGolpes = papelMio.recibeGolpes, atacantes = papelMio.atacantes, guardarPesos = true, grupo = grupoMio, fueraDeLaBuild = fueraDeLaBuild, refinoPorIgual = refinoPorIgual,
                nivelCurar = curarDe(Registro.skills), necesidadDeCura = necesidad(perfilPrincipal(yo).nombre, curarDe(Registro.skills), mapa),
                ganancias = gananciasDelPlan(nombre), recienQuitada = { o -> Registro.quitadaHasta(nombre, o, Registro.mochila, build, yo.nivel) != null }) }
            for ((a,pa,la) in comps) {
                if (a.config == null || a.botLigado != true) continue
                val papel = papelEnElGrupo(a.quien())
                val pc = Pociones.de(a.config?.let { roidle.nucleo.EditarConfig.pocionesDe(it,"pocoesHp").first }.orEmpty(),d)
                val todas = a.habilidades(d)
                val hab = todas.filter { it.id in roidle.nucleo.LecturaCombate.ataques(a.config) }
                planes[a.nombre] = midiendo(a.nombre, a.build, papel) { roidle.nucleo.DirectorDeEquipo.evaluar(a.nombre,la,roidle.nucleo.DirectorDeEquipo.claseDe(a.claseId),a.build,a.esApoyoPuro(),a.mapa,a.mochila,d,cat,a.parametro("Zeny") ?: 0,reserva,topeHoras,mejoraEquipoPct,roidle.nucleo.EditarConfig.evitadosDe(a.config!!).toSet(),pc,cal,hab,a.spMax(),
                    aprendidas = todas, intentadas = intentadasDe(a.nombre), refinoAhora = refinoAhora,
                    recibeGolpes = papel.recibeGolpes, atacantes = papel.atacantes, guardarPesos = true,
                    // Quien caza su zona por su cuenta (v1.375), él solo: es como caza de costumbre con «Farmear por mi cuenta», y sin medirlo de nuevo
                    // un conjunto que terminaba de juntar no se lo ponía nunca. Hasta la v1.373 valía lo último medido con su grupo.
                    grupo = if (FarmeoDeEquipo.seValoraSolo(a.quien())) listOf(miembro(a, a.nombre, la, null, d)) else miembrosGrupo,
                    fueraDeLaBuild = fueraDeLaBuild, nivelCurar = curarDe(a.skills), necesidadDeCura = necesidad(pa.nombre, curarDe(a.skills), a.mapa),
                    refinoPorIgual = refinoPorIgual, ganancias = gananciasDelPlan(a.nombre),
                    recienQuitada = { o -> Registro.quitadaHasta(a.nombre, o, a.mochila, a.build, la.nivel) != null }) }
            }
            // El equipo según el mapa (v1.236): lo de la mochila que en su mapa rinde más que lo puesto (lo pone el servicio). El que solo
            // apoya no (el motor no mide sus curas).
            if (cfg != null && Registro.bot?.ligado == true && roles[nombre]?.rol != roidle.nucleo.Rol.APOYO)
                elegirPorMapa(nombre, yo, claseEq, build, Registro.mochila, mapa, Registro.misiones, evitar, pocion, cal, Registro.habilidadesConfiguradas(),
                    Registro.spMax(), papelMio.recibeGolpes)
            else equipoDelMapa.remove(nombre)
            for ((a,_,la) in comps) {
                if (a.config == null || a.botLigado != true || a.esApoyoPuro()) { equipoDelMapa.remove(a.nombre); continue }
                val pc = Pociones.de(a.config?.let { roidle.nucleo.EditarConfig.pocionesDe(it,"pocoesHp").first }.orEmpty(),d)
                val hab = a.habilidades(d).filter { it.id in roidle.nucleo.LecturaCombate.ataques(a.config) }
                elegirPorMapa(a.nombre, la, roidle.nucleo.DirectorDeEquipo.claseDe(a.claseId), a.build, a.mochila, a.mapa, a.misiones,
                    roidle.nucleo.EditarConfig.evitadosDe(a.config!!).toSet(), pc, cal, hab, a.spMax(), papelEnElGrupo(a.quien()).recibeGolpes)
            }
            // Quien juega por su cuenta (v1.269) o en otro de tus grupos, el que caza aparte del grupo (su nivel, el mapa cerrado, su prueba de
            // clase) y todos sin el grupo formado (v1.278): su plan de equipo y su equipo del mapa, con el papel que tiene donde caza (v1.358).
            for (a in Acompanantes.cazando()) if (a.nombre !in planes) planAparte(a, d, cal, refinoAhora, planes, papelConLaPrincipal(a))
        } else equipoDelMapa.clear()
        planesEquipo = planes
        if (!progresionEquipo) recs.firstOrNull { it.tienda != null && it.alcanza && it.automatica }?.let { nuevas += Accion.Comprar(it) }
        recs.firstOrNull { it.tienda == null && (it.horasRetorno ?: 99.0) <= topeHoras * 2 }?.let { nuevas += Accion.Farmear(it) }

        // 5) La ruta del grupo, si el acompañante está conectado y en el grupo (igual: al cambiar quiénes, sus niveles, clases,
        // papeles o builds, o cada 30 min).
        // Los ataques de cada uno (los mismos con que se eligió el mapa del grupo).
        val ataquesDe: Map<String, Pair<List<roidle.nucleo.HabilidadOfensiva>, Int>> = miembrosGrupo?.associate { it.nombre to (it.habilidades to it.spMax) }
            ?: (listOf(perfilPrincipal(yo).nombre to (Registro.habilidades().orEmpty() to Registro.spMax())) + comps.map { (a, pa, _) -> pa.nombre to (a.habilidades(d) to a.spMax()) }).toMap()
        val firmaG = comps.takeIf { it.isNotEmpty() || otras.isNotEmpty() }?.let { lista ->
            val yoNombre = perfilPrincipal(yo).nombre
            fun puesto(m: List<roidle.nucleo.EnMochila>) = m.filter { it.equipado }.map { "${it.itemId}+${it.refino}@${it.puesto}" }.sorted()
            (listOf(listOf(yoNombre, yo.nivel, yo.atributos, clase, build?.id, roles[yoNombre]?.rol, puesto(Registro.mochila))) +
                lista.map { (a, pa, la) -> listOf(pa.nombre, la.nivel, la.atributos, pa.clase, a.build?.id, roles[pa.nombre]?.rol, puesto(a.mochila)) } +
                otras.map { listOf(it.nombre, it.miembro.nivel, it.miembro.clase, it.armado.build.id, roles[it.nombre]?.rol) }).toString() +
                "|${"%.2f".format(cal)}|${Preferencias.expRepartidaCache}|${evitar.sorted()}|" +
                ataquesDe.entries.sortedBy { it.key }.joinToString(";") { (n, h) -> n + ":" + h.first.map { "${it.id}:${it.nivel}" }.sorted() + ":" + h.second }
        }
        if (firmaG == null) { rutaGrupo = null; firmaRutaGrupo = null }
        else if (rutaGrupo == null || firmaG != firmaRutaGrupo || ahoraRuta - rutaGrupoEn >= RUTA_VALE_MS) rutaGrupo = comps.let { lista ->
            val pp = perfilPrincipal(yo)
            // Con los buffs que se dan entre ellos.
            val conB = (miembrosGrupo ?: todosJuntos(yo, pp, lista, otras, roles)).associate { it.nombre to it.yo }
            roidle.nucleo.RutaDeGrupo.planear(listOf(
                roidle.nucleo.RutaDeGrupo.Integrante(pp.nombre, conB[pp.nombre] ?: yo, clase, build, Registro.parametro("EXP base") ?: 0, roles[pp.nombre]?.rol == roidle.nucleo.Rol.TANQUE, roles[pp.nombre]?.rol != roidle.nucleo.Rol.APOYO,
                    ataquesDe[pp.nombre]?.first.orEmpty(), ataquesDe[pp.nombre]?.second ?: 0,
                    trans = Registro.clase?.let { c -> roidle.nucleo.Trascendidas.CLASES.containsKey(c) } == true, mochila = Registro.mochila, zeny = zeny),
            ) + lista.map { (a, pa, la) -> roidle.nucleo.RutaDeGrupo.Integrante(pa.nombre, conB[pa.nombre] ?: la, pa.clase, a.build, a.parametro("EXP base") ?: 0, roles[pa.nombre]?.rol == roidle.nucleo.Rol.TANQUE, roles[pa.nombre]?.rol != roidle.nucleo.Rol.APOYO,
                    ataquesDe[pa.nombre]?.first.orEmpty(), ataquesDe[pa.nombre]?.second ?: 0,
                    trans = a.claseId?.let { c -> roidle.nucleo.Trascendidas.CLASES.containsKey(c) } == true, mochila = a.mochila, zeny = a.parametro("Zeny")) } +
                otras.map { o -> roidle.nucleo.RutaDeGrupo.Integrante(o.nombre, conB[o.nombre] ?: o.yo, o.perfil.clase, o.armado.build, 0, roles[o.nombre]?.rol == roidle.nucleo.Rol.TANQUE,
                    roles[o.nombre]?.rol != roidle.nucleo.Rol.APOYO, o.armado.habilidades, o.armado.sp, trans = roidle.nucleo.Trascendidas.CLASES.containsKey(o.miembro.clase),
                    mochila = o.armado.equipo) },
                d, cat, Preferencias.expRepartidaCache, cal, evitar = evitar)
                // Cuánto les falta a las del otro teléfono lo sabe el suyo (v1.385): cuentan para la EXP de las de aquí y no se dicen.
                .let { r -> (otras.map { it.nombre } + lista.filter { it.first.compartida != null }.map { it.second.nombre }).let { deAlla ->
                    if (deAlla.isEmpty()) r else r.copy(horasAl99 = r.horasAl99.filterKeys { n -> n !in deAlla }) } }
                // Se anota de qué se calculó solo si salió (si fallara, la vuelta siguiente lo vuelve a intentar).
                .also { firmaRutaGrupo = firmaG; rutaGrupoEn = ahoraRuta }
        }
        acciones = nuevas
    }

    /**
     * El daño de cada habilidad con lo que se ve en el juego (v1.192): en el mapa de ahora, de la principal y de cada acompañante. Lo que
     * se aprendió se queda (se actualiza al haber muestra nueva suficiente) y lo usan todos los cálculos.
     */
    private fun medirHabilidades(d: roidle.nucleo.DatosDelJuego, conPrincipal: Boolean = true) {
        fun nombre(id: Int) = Registro.skills.firstOrNull { it.id == id }?.nombre ?: d.habilidadesWiki[id]?.nombre ?: "#$id"
        // Lo medido en conexiones anteriores, una vez por personaje (y por objeto: al reconectar un acompañante es otro).
        fun cargar(n: String, m: roidle.nucleo.MedidorDeCombate, clase: Int?) {
            if (n.isBlank() || !medidoresCargados.add(n.lowercase() + "@" + System.identityHashCode(m))) return
            if (m.factores.isEmpty()) m.desdeTexto(alCargarMedidor?.invoke(n), roidle.nucleo.MedidorDeCombate.valeDesde(roidle.nucleo.AjustesDelJuego.clase(clase)))
        }
        // Otra principal: lo medido de la anterior no le sirve.
        if (conPrincipal) {
            if (!Registro.nombrePersonaje.equals(Registro.medidorDe, true)) { Registro.medidor = roidle.nucleo.MedidorDeCombate(); Registro.medidorDe = Registro.nombrePersonaje }
            cargar(Registro.nombrePersonaje, Registro.medidor, Registro.clase)
        }
        Acompanantes.cazando().forEach { cargar(it.nombre, it.medidor, it.claseId) }
        if (conPrincipal) Registro.luchadorComoEsta()?.let { yo ->
            val evitar = Registro.config?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() } ?: emptySet()
            if (Registro.medidor.actualizar(yo, Registro.habilidades().orEmpty(), Registro.combateObservado, Registro.mapaActual, d, evitar, ::nombre))
                alGuardarMedidor?.invoke(Registro.nombrePersonaje, Registro.medidor)
        }
        for (a in Acompanantes.cazando()) {
            val yo = a.luchadorComoEsta(d) ?: continue
            val evitar = a.config?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() } ?: emptySet()
            if (a.medidor.actualizar(yo, a.habilidades(d), a.combateObservado, a.mapa, d, evitar) { id -> a.skills.firstOrNull { it.id == id }?.nombre ?: nombre(id) })
                alGuardarMedidor?.invoke(a.nombre, a.medidor)
        }
    }

    @Volatile var alCargarMedidor: ((String) -> String?)? = null
    @Volatile private var bajarUmbralA = -1
    @Volatile private var bajarUmbralVeces = 0
    /** Los buffs del grupo que entran en el cálculo de cada uno (para el diagnóstico; v1.193). */
    @Volatile var notasBuffsGrupo: String = ""
    private val medidoresCargados = java.util.Collections.synchronizedSet(HashSet<String>())

    /** Lo pone el servicio: guardar lo medido de un personaje (por nombre) para la próxima conexión. */
    @Volatile var alGuardarMedidor: ((String, roidle.nucleo.MedidorDeCombate) -> Unit)? = null

    @Volatile var rutaGrupo: roidle.nucleo.RutaDeGrupo.Ruta? = null
    /** De qué se calcularon la ruta y la del grupo, y cuándo (para no rehacerlas en cada vuelta: v1.186). */
    @Volatile private var firmaRuta: String? = null
    @Volatile private var rutaEn = 0L
    @Volatile private var firmaRutaGrupo: String? = null
    @Volatile private var rutaGrupoEn = 0L
    private const val RUTA_VALE_MS = 30 * 60_000L

    /** Lo pone el servicio: el refino máximo que elegiste para una pieza de un personaje (v1.201; null = hasta el tope). */
    @Volatile var limiteDeRefino: ((String, Int) -> Int?)? = null

    /** Lo pesado del plan de cada uno (v1.272): la ruta sin compras, lo que falta pagar y lo que rinde ahora, de qué y cuándo se calculó. */
    private class BaseDelPlan(val firma: String, val en: Long, val tramos: List<roidle.nucleo.PlanALargoPlazo.Tramo>,
                              val inversiones: List<roidle.nucleo.PlanALargoPlazo.Inversion>, val expRef: Double, val zenyRef: Double)
    private val basesDelPlan = java.util.concurrent.ConcurrentHashMap<String, BaseDelPlan>()
    /** Lo último que no dejó calcular el plan de cada uno (v1.273): se anota una vez por error, no en cada vuelta. */
    private val erroresDelPlan = java.util.concurrent.ConcurrentHashMap<String, String>()

    /**
     * El plan a largo plazo de [nombre] (v1.272; [roidle.nucleo.PlanALargoPlazo]): su ruta al 99 sin compras ([rutaHecha], la de la
     * principal ya calculada; si no, una nueva), lo que falta pagar con lo que sube su EXP por hora en el mejor mapa seguro de su nivel y, con
     * su zeny de ahora, lo que vale el zeny. Lo pesado se rehace al cambiar su nivel, atributos, equipo puesto, clase, build, calibración,
     * poción, habilidades o la progresión de equipo, o cada 30 min; lo que vale el zeny, en cada vuelta. null para el que solo apoya, en el 99
     * o sin ruta. Si algo falla al calcularlo (v1.273), null también: ese personaje sigue con la tasa de antes y la vuelta no se pierde.
     */
    private fun planDe(nombre: String, yo: roidle.nucleo.Luchador, clase: String?, claseEq: String?, build: roidle.nucleo.Build?, mochila: List<roidle.nucleo.EnMochila>,
                       zeny: Long, evitar: Set<Int>, pocion: roidle.nucleo.Pocion, cal: Double, hab: List<roidle.nucleo.HabilidadOfensiva>?, spMax: Int,
                       expAhora: Long, trans: Boolean, apoyo: Boolean, recs: List<AsesorDeEquipo.Recomendacion>, rutaHecha: PlanificadorDeRuta.Ruta?,
                       ahora: Long): roidle.nucleo.PlanALargoPlazo.Precio? {
        val clave = nombre.lowercase()
        if (apoyo || yo.nivel >= 99) { basesDelPlan.remove(clave); return null }
        return try {
            planDeSinCuidar(clave, nombre, yo, clase, claseEq, build, mochila, zeny, evitar, pocion, cal, hab, spMax, expAhora, trans, recs, rutaHecha, ahora)
                .also { erroresDelPlan.remove(clave) }
        } catch (e: Exception) {
            basesDelPlan.remove(clave)
            val error = "${e.javaClass.simpleName}: ${e.message}"
            if (erroresDelPlan.put(clave, error) != error)
                Registro.anotar("Plan a largo plazo de $nombre: no lo pude calcular ($error); su zeny vale como antes (1 zeny = 10 EXP).")
            null
        }
    }

    private fun planDeSinCuidar(clave: String, nombre: String, yo: roidle.nucleo.Luchador, clase: String?, claseEq: String?, build: roidle.nucleo.Build?,
                                mochila: List<roidle.nucleo.EnMochila>, zeny: Long, evitar: Set<Int>, pocion: roidle.nucleo.Pocion, cal: Double,
                                hab: List<roidle.nucleo.HabilidadOfensiva>?, spMax: Int, expAhora: Long, trans: Boolean,
                                recs: List<AsesorDeEquipo.Recomendacion>, rutaHecha: PlanificadorDeRuta.Ruta?,
                                ahora: Long): roidle.nucleo.PlanALargoPlazo.Precio? {
        val d = Registro.datos; val cat = Registro.catalogo
        val firma = listOf(yo.nivel, yo.atributos, clase, build?.id, "%.2f".format(cal), pocion.id, evitar.sorted(), spMax, hab?.map { "${it.id}:${it.nivel}" }?.sorted(),
            progresionEquipo, rutaHecha?.let { System.identityHashCode(it) },
            // Lo del asesor solo cuenta sin equipo de build o sin la progresión de equipo.
            if (build?.equipoCompleto.isNullOrEmpty() || !progresionEquipo) recs.map { it.objeto.id }.sorted() else null,
            mochila.filter { it.equipado }.map { "${it.itemId}+${it.refino}@${it.puesto}" }.sorted()).joinToString("|")
        val base = basesDelPlan[clave]?.takeIf { it.firma == firma && ahora - it.en < RUTA_VALE_MS } ?: run {
            val r = rutaHecha ?: PlanificadorDeRuta.planear(yo, clase, null, mochila, zeny, reserva, d, cat, build, cal, pocion, expAhora = expAhora,
                topeHorasCompra = topeHoras, evaluarCompras = false, habilidades = hab, spMax = spMax, evitar = evitar, trans = trans)
            val mapas = PlanificadorDeRuta.mapasPara(yo.nivel, d, cat)
            val ahoraRinde = roidle.nucleo.PlanALargoPlazo.mejor(yo, mapas, d, cat, evitar, pocion, cal, hab, spMax)
            val limite: (roidle.nucleo.EnMochila) -> Int = { p -> limiteDeRefino?.invoke(nombre, p.itemId) ?: roidle.nucleo.CartasQuePierden.limite(p) }
            val inv = roidle.nucleo.PlanALargoPlazo.inversiones(yo, mapas, build, claseEq, mochila, d, cat, evitar, pocion, cal, hab, spMax,
                recomendaciones = recs, limiteRefino = limite, progresion = progresionEquipo)
            BaseDelPlan(firma, ahora, roidle.nucleo.PlanALargoPlazo.tramos(r), inv, ahoraRinde?.expHora ?: 0.0, ahoraRinde?.zenyHora ?: 0.0)
                .also { basesDelPlan[clave] = it }
        }
        return roidle.nucleo.PlanALargoPlazo.precio(base.tramos, zeny, reserva, base.inversiones, base.expRef, base.zenyRef)
    }

    /** Lo que sube la EXP por hora cada pieza por comprar de [nombre], según su plan (v1.272): el orden en que se compra. */
    private fun gananciasDelPlan(nombre: String): Map<Int, Double> =
        basesDelPlan[nombre.lowercase()]?.let { roidle.nucleo.PlanALargoPlazo.ganancias(it.inversiones) }.orEmpty()

    /** Lo que se compra por el camino en el tramo [t] de la ruta de la principal, según su plan (v1.272). */
    fun comprasDelPlan(t: PlanificadorDeRuta.Tramo): List<String> =
        precioZeny?.takeIf { progresionEquipo }?.compras?.filter { it.nivel.toInt() in t.desde..t.hasta }?.map { it.inversion.nombre }.orEmpty()

    fun textoGrupo(r: roidle.nucleo.RutaDeGrupo.Ruta): String {
        fun h(x: Double) = if (x >= 48) "%.0f h (%.1f días)".format(x, x / 24) else "%.0f h".format(x)
        val llegan = r.horasAl99.entries.joinToString(" · ") { "${it.key} al 99 en ~${h(it.value)}" }
        return if (llegan.isNotEmpty()) "En grupo: $llegan" else "En grupo: ${h(r.horasTotal)} de ruta calculada"
    }

    /**
     * Lo que se hace con una acción (en el hilo de la sesión). Devuelve si de verdad la hizo. También desde «Hazlo»: nunca
     * con un cálculo viejo (cambió el mapa, el equipo o el grupo) ni con tu principal ocupada (comprando, viajando, muerta).
     */
    fun hacer(a: Accion, s: roidle.nucleo.Sesion): Boolean {
        val d = Registro.datos
        if (!decisionVigente()) {
            Registro.anotar("Autopiloto: «${a.texto.take(60)}» quedó de un cálculo viejo (cambió el mapa, el equipo o el grupo); lo recalculo.")
            acciones = emptyList(); Registro.avisarPantalla()
            calcular()
            return false
        }
        if (s.enMandado || s.viajando || s.muerto || s.configuracionPendiente || s.pruebaCanalPase) {
            Registro.anotar("Autopiloto: ahora no (${nombrePrincipal().ifBlank { "la cuenta que lo lleva" }} está comprando, viajando, muerta o con la config pendiente); lo intento en la próxima vuelta.")
            return false
        }
        when (a) {
            is Accion.Pociones -> {
                val cfg = Registro.config ?: return false
                val (act, _) = roidle.nucleo.EditarConfig.pocionesDe(cfg, "pocoesHp")
                Registro.anotar("Autopiloto: ${a.texto}.")
                // En el orden del tamaño justo para su HP (el bot toma la primera que tenga).
                val yo = Registro.luchador()
                val bono = 1 + (yo?.atributos?.vit ?: 1) * 0.02
                val orden = roidle.nucleo.Pociones.ordenar((act + a.pocion.id).distinct(), yo?.hpMax ?: 0, { (roidle.nucleo.Pociones.CURA[it] ?: 0) * bono }, precio = precioPocion)
                s.guardarConfig(roidle.nucleo.EditarConfig.pociones(cfg, "pocoesHp", orden, a.umbral))
            }
            is Accion.Mapa -> {
                if (a.explorar) explorandoDesde = System.currentTimeMillis() else explorandoDesde = 0
                cambioDeMapa()
                Registro.anotar("Autopiloto: ${a.texto}.")
                // Ir a otro mapa (un cambio urgente en «Automático», o tú con «Hazlo») suelta el que elegiste para cazar un objeto y
                // los monstruos que ignoraba ahí (v1.212: con «Hazlo» seguía fijado, y en el mapa nuevo el bot seguía ignorándolos).
                viajarYCazar(s, a.mapa, if (soltarFijado(a.mapa)) emptyList() else null)
            }
            is Accion.Rol -> {
                val c = a.principal ?: return false
                Registro.anotar("Autopiloto: ${a.texto}.")
                // Con los monstruos ignorados de ahora (los pudo cambiar el piloto del pase o tú después de calcular).
                s.guardarConfig(Registro.config?.let { now -> roidle.nucleo.EditarConfig.evitar(c, roidle.nucleo.EditarConfig.evitadosDe(now)) } ?: c)
                if (enGrupoConMas()) s.preferenciaDeGrupo(a.avanzaPrincipal)
            }
            is Accion.Comprar -> {
                val r = a.rec
                val t = r.tienda ?: return false
                if ((Registro.parametro("Zeny") ?: 0) - r.precio < roidle.nucleo.DirectorDeEquipo.reservaReal(Registro.parametro("Zeny") ?: 0,reserva) || Registro.mochila.any { it.itemId == r.objeto.id }) {
                    Registro.anotar("Autopiloto: no compro ${r.objeto.nombre}: ya la tienes o tocaría tu reserva de zeny.")
                    acciones = acciones.filter { it.clave != a.clave }; Registro.avisarPantalla()
                    return false
                }
                Registro.anotar("Autopiloto: compro ${r.objeto.nombre} — ${r.razon}.")
                val m = Registro.planDeTienda(extra = Triple(t, r.objeto.id, r.objeto.equipo!!.donde), gastoExtra = r.precio.toLong(), volverA = s.mapaParaVolver)
                if (m == null) { Registro.anotar("Autopiloto: no pude armar el viaje a ${t.nombre}."); return false }
                s.irDeCompras(m)
            }
            is Accion.Farmear -> {
                val r = a.rec
                val mapa = r.mapaDrop ?: return false
                cambioDeMapa()
                val soltar = soltarFijado(mapa)
                Registro.objetoBuscado = r.objeto.id
                Registro.anotar("Autopiloto: voy a farmear ${r.objeto.nombre} en ${d.mapas[mapa]?.nombre ?: mapa}.")
                s.viajarYCazar(mapa, if (soltar) Registro.configPara(Registro.config, emptyList(), null) else null)
            }
        }
        acciones = acciones.filter { it.clave != a.clave }
        Registro.avisarPantalla()
        return true
    }

    /** Fuiste tú a otro mapa (desde CAZAR, una misión o un objeto): el autopiloto espera sus 30 min antes de moverte. */
    fun marcarViajeManual() { cambioDeMapa(aMano = true); explorandoDesde = 0 }

    /**
     * Viaja a [mapa] y caza ahí, ya con la habilidad contra cada monstruo de ese mapa y su papel. [ignorar] (si no es
     * null) reemplaza a los monstruos que el bot ignora (el piloto del pase: solo el de la misión).
     */
    fun viajarYCazar(s: roidle.nucleo.Sesion, mapa: String, ignorar: List<Int>?) {
        val d = Registro.datos
        val yo = Registro.luchador()
        val estrategia = yo?.let { MotorDeCaza.rendimiento(mapa, it, d, Registro.catalogo, ignorar?.toSet() ?: emptySet(), Registro.pocion(), Registro.calibracion, null, Registro.habilidades(), Registro.spMax())?.estrategia }
        var cfg = Registro.configPara(Registro.config, ignorar, estrategia)
        if (cfg != null && yo != null) {
            val p = perfilPrincipal(yo)
            // Los papeles ya calculados; si aún no los hay (recién conectado, o el piloto o el pase viajan antes del primer
            // cálculo), se reparten aquí como en [rolesDelPase]. Antes caía en su papel natural: una build de apoyo (un Bardo de
            // Bragi) quedaba «solo apoyo» aunque cazara sola y viajaba sin atacar.
            val asign = roles.takeIf { p.nombre in it } ?: rolesDelPase()
            val rol = asign[p.nombre]?.rol ?: roidle.nucleo.DecisorDeRoles.rolNatural(p).first
            val yoConGrupo = miembrosDelGrupo(yo)?.firstOrNull()?.yo ?: yo
            cfg = configDeRol(cfg, p, yoConGrupo, Registro.habilidades().orEmpty(), Registro.spMax(), mapa, rol,
                enGrupoConMas(), asign.values.any { it.rol == roidle.nucleo.Rol.TANQUE }, Registro.parametro("SP")?.toInt(),
                grupoPrincipal(asign), topeGeneral(Registro.limitesDelBot), asign[p.nombre]?.duo).first
        }
        s.viajarYCazar(mapa, cfg)
    }

    /**
     * Qué hace solo en modo automático: una acción a la vez, con pausas para no ir y venir. [soloCombate]: la config (papel,
     * habilidades y pociones); [soloMapa]: el cambio de mapa (va aparte para que una config que cambia en cada vuelta no lo deje
     * sin turno para siempre).
     */
    fun automatico(s: roidle.nucleo.Sesion, soloCombate: Boolean = false, soloMapa: Boolean = false): Boolean {
        // Con el bot que apagaste tú, nada (como la tienda, la mochila y las praças): antes lo cambiaba de mapa igual.
        if (modo != Modo.AUTO || s.pausadoPorTi || s.enMandado || s.muerto || s.viajando || s.configuracionPendiente ||
            s.pruebaCanalPase || s.turnoDePraca != null || Registro.paseObjetivo != null || !decisionVigente()) return false
        val ahora = System.currentTimeMillis()
        val enCiudad = paradaEnCiudad(s)
        val a = (if (soloMapa) null else acciones.firstOrNull { it is Accion.Rol && rolSePuedeRepetir(it) }
            ?: acciones.firstOrNull { it is Accion.Pociones && pocionesSePuedenRepetir(it) })
            ?: acciones.firstOrNull { !soloCombate && it is Accion.Mapa && Registro.eligeElMapa &&
                !Registro.piloto.activo && (it.urgente || enCiudad || (mapaFijado == null && faltaParaCambiar(it, ahora) < 0)) }
            ?: return false
        // Un cambio urgente (el mapa fijado ya no sirve: muere, no rinde) suelta el mapa que elegiste (lo hace [hacer] al viajar: si
        // ahora no puede, sigue fijado).
        return hacer(a, s)
    }

    /** ¿Hay un cambio de mapa que el modo automático haría ahora? (para que vaya antes que otra vuelta de config). */
    fun mapaPendiente(s: roidle.nucleo.Sesion? = null): Boolean = modo == Modo.AUTO && Registro.eligeElMapa && !Registro.piloto.activo && Registro.paseObjetivo == null &&
        acciones.any { it is Accion.Mapa && (it.urgente || (s != null && paradaEnCiudad(s)) || (mapaFijado == null && faltaParaCambiar(it) < 0)) }

    /**
     * La principal está parada en una ciudad (v1.305): el bot apagado sin que lo apagaras tú, sin una vuelta pendiente (la sesión la
     * reintenta sola) y sin un mapa que fijaste. Ahí no se caza: el cambio de mapa del autopiloto va ya, sin los 30 min entre cambios. Antes un
     * viaje que el juego no dejaba (el piloto la mandaba a un mapa que no abría para su nivel) la dejaba en Kunlun con el bot apagado.
     */
    fun paradaEnCiudad(s: roidle.nucleo.Sesion): Boolean =
        esCiudad(Registro.mapaActual) && Registro.bot?.ligado == false && !s.pausadoPorTi && !s.vueltaPendiente && mapaFijado == null

    /**
     * [mapa] es una ciudad: lo dice el juego del mapa donde está el bot (`contexto.ehCidade`, lo que el juego usa para no cazar ahí), es una
     * de las del juego ([roidle.nucleo.Praca.CIUDADES]) o el catálogo del servidor no lo tiene para cazar.
     */
    private fun esCiudad(mapa: String): Boolean {
        if (mapa.isBlank()) return false
        val base = roidle.nucleo.Lugar.base(mapa)
        if (Registro.bot?.takeIf { b -> b.mapa?.let { roidle.nucleo.Lugar.base(it) } == base }?.esCiudad == true) return true
        return base in roidle.nucleo.Praca.CIUDADES || Registro.esMapaDeCaza(mapa) == false
    }

    // Las pociones de la principal que se mandaron y cuántas veces seguidas (las mismas).
    @Volatile private var firmaPociones = ""
    @Volatile private var vecesPociones = 0

    /**
     * Como con la config: las mismas pociones van como mucho 2 veces. Si el servidor no las deja en la config (una que no lleva en
     * la mochila, p. ej.), se mandaban en cada vuelta y, como la config va antes que el mapa, nunca cambiaba de mapa.
     */
    private fun pocionesSePuedenRepetir(a: Accion): Boolean {
        val p = a as? Accion.Pociones ?: return true
        if (p.clave != firmaPociones) { firmaPociones = p.clave; vecesPociones = 0 }
        if (vecesPociones >= 2) {
            if (vecesPociones == 2) {
                vecesPociones++
                Registro.anotar("Autopiloto: la config no conserva la poción ${p.pocion.nombre} al ${p.umbral}% (2 intentos); dejo de insistir y sigo con equipo y mapa.")
            }
            return false
        }
        vecesPociones++
        return true
    }

    // La config de la principal que se mandó y cuántas veces seguidas (la misma).
    @Volatile private var firmaRolPrincipal = ""
    @Volatile private var vecesRolPrincipal = 0

    /**
     * Si el servidor guarda la config de la principal pero no la deja igual a la pedida (quita un apoyo que rechaza, cambia
     * «grupo» por «eu»…), se pediría lo mismo cada 5 min para siempre, y como la config de combate va primero, nunca llegaba
     * el turno del equipo ni del mapa. Como con los acompañantes: la misma config va como mucho 2 veces; después se avisa
     * una vez qué queda distinto y se sigue con lo demás. «La misma» incluye sus pociones: antes no, y una subida de pociones
     * (que viaja en esta config) llegaba con la firma de la config ya descartada y no se mandaba nunca.
     */
    private fun rolSePuedeRepetir(a: Accion): Boolean {
        val r = a as? Accion.Rol ?: return true
        val firma = r.principal?.let { roidle.nucleo.ConfigDeRol.firmaConPociones(it) }.orEmpty()
        if (firma != firmaRolPrincipal) { firmaRolPrincipal = firma; vecesRolPrincipal = 0 }
        if (vecesRolPrincipal >= 2) {
            if (vecesRolPrincipal == 2) {
                vecesRolPrincipal++
                Registro.anotar("Autopiloto: el servidor guarda la config de ${nombrePrincipal().ifBlank { "la cuenta que lo lleva" }} pero no la deja igual a la pedida (2 intentos); dejo de insistir con esta y sigo con equipo y mapa. Queda distinto → " +
                    (r.principal?.let { roidle.nucleo.ConfigDeRol.diferencias(Registro.config, it).joinToString(" · ").take(400) } ?: "—"))
            }
            return false
        }
        vecesRolPrincipal++
        return true
    }

    fun texto(r: PlanificadorDeRuta.Ruta?): String {
        r ?: return "Calculando la ruta…"
        if (r.tramos.isEmpty()) return r.notas.joinToString(" ")
        fun h(x: Double) = if (x >= 48) "%.0f h (%.1f días de caza)".format(x, x / 24) else "%.0f h".format(x)
        // Con la progresión de equipo (v1.272), las horas con lo que la app compra y refina por el camino (las del plan a largo plazo).
        val plan = precioZeny?.takeIf { progresionEquipo && it.compras.isNotEmpty() && it.horas > 0 }
        return if (plan != null) "Al 99: ~${h(plan.horas)} con tu clase actual y lo que se compra y refina por el camino (sin comprar nada, ~${h(r.horasTotal)})"
            else "Al 99: ~${h(r.horasTotal)} con tu clase actual"
    }

    /** Las horas al 99 de la principal sola: con lo que compra por el camino si hay plan (v1.272). */
    fun horasAl99(r: PlanificadorDeRuta.Ruta): Double =
        precioZeny?.takeIf { progresionEquipo && it.compras.isNotEmpty() && it.horas > 0 }?.horas ?: r.horasTotal
}
