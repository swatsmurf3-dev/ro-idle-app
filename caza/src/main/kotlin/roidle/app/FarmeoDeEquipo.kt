package roidle.app

import roidle.nucleo.EditarConfig
import roidle.nucleo.PlanDeFarmeo

/**
 * «Farmear el equipo» (v1.223): la salida que lleva el servicio de caza y lo que leen el autopiloto (quién caza solo, para lo que valen
 * sus runas de defensa) y la config de cada acompañante (su «No grupo»: «Farmar por conta própria» o «Seguir o líder»).
 */
object FarmeoDeEquipo {
    /** Una salida dura lo que haga falta (v1.352): su informe sale al terminar, al cambiar de mapa y cada 24 h. */
    const val INFORME_CADA_MS = 24 * 60 * 60_000L

    /** La salida de ahora (null = ninguna). */
    @Volatile var salida: PlanDeFarmeo.Salida? = null
    /** El líder ya llegó al mapa de la salida: hasta entonces todos siguen al líder. */
    @Volatile var enElMapa = false
    /** Los contados en la salida (v1.353; [roidle.nucleo.BonoDeDrop.contados]): los que pegan usan lo que sube el botín en su mapa (v1.232). */
    @Volatile var contados = roidle.nucleo.BonoDeDrop.Contados()

    /** La salida se vuelve a elegir cada 15 min. */
    const val ELEGIR_CADA_MS = 15 * 60_000L
    /** Y al minuto si llegó alguien que no contó. */
    const val ELEGIR_CON_OTRO_MS = 60_000L

    /**
     * Si toca elegir la salida otra vez (v1.353), [desde] la última: a los 15 min, o al minuto si entre los [listos] hay alguien que en la última no
     * estaba ([habia]). Solo cuenta quien está conectado, vivo y en el mapa del líder: al arrancar la app, o en la tienda justo en ese momento, uno
     * quedaba fuera 15 minutos, sin usar su bono y sin que se buscaran sus piezas (Angel, con la v306: solo contó el líder).
     */
    fun tocaElegir(desde: Long, habia: Set<String>, listos: () -> Set<String>): Boolean =
        desde >= ELEGIR_CADA_MS || desde >= ELEGIR_CON_OTRO_MS && listos().any { it !in habia }
    /** Lo que se muestra: la salida, o por qué no hay. */
    @Volatile var texto = ""
    /** Lo que haría si lo enciendes (v1.226): a dónde saldría, qué busca cada uno y cada cuánto le cae, y lo que cuesta en EXP. */
    @Volatile var vistaPrevia = ""
    /** Cuándo se calculó (con la pantalla abierta, cada 15 min; al cambiar sus opciones, ya). 0 = hay que calcularla. */
    @Volatile var vistaPreviaEn = 0L
    /** Lo que dejó la última salida (v1.226; [PlanDeFarmeo.Informe]). */
    @Volatile var ultimoInforme = ""
    /** La salida de ahora, para su informe (v1.226). */
    @Volatile var seguimiento: Seguimiento? = null
    /**
     * La recogida en la salida de ahora, para el informe (v1.372): quién recoge, a quién se le apagó, a quién no se le pudo apagar y lo que se
     * está midiendo que le llega a cada uno. Vacío si recogen todos.
     */
    @Volatile var recogida = ""
    /** Cuándo se miró por última vez ([recogida]): pasados 2 min sin mirarse (nadie caza) no se muestra. */
    @Volatile var recogidaEn = 0L
    /** Lo último que se midió entero (v1.372): lo que le llegó a cada uno y si el juego salta el turno de quien tiene la recogida apagada. */
    @Volatile var recogidaMedida = ""
    /**
     * Lo último que se midió con cada una de las otras formas de quitar la recogida (v1.373: con lo que sueltan los monstruos en los «Objetos
     * ignorados»), por el nombre de la forma.
     */
    @Volatile var recogidaMedidaCon: Map<String, String> = emptyMap()

    /**
     * Lo que se lleva de una salida para su informe (v1.226): a qué mapa y desde cuándo, cómo estaba cada uno al salir
     * ([PlanDeFarmeo.Foto]), la EXP por hora del grupo antes de salir, las piezas que buscó (las de todas sus elecciones en ese mapa) y el
     * tiempo en el mapa. La EXP de cada uno se suma en cada vuelta: la que cuenta el juego vuelve a 0 al reconectar, y la resta del final
     * perdía lo de antes.
     */
    class Seguimiento(val mapa: String, val desde: Long, private val antes: List<PlanDeFarmeo.Foto>, private val expHoraAntes: Double?) {
        private val buscadas = ArrayList<PlanDeFarmeo.Pieza>()
        private val exp = HashMap<String, Double>()
        private val ultima = HashMap<String, Double>()
        /** El tiempo en el mapa de la salida. */
        @Volatile var enElMapaMs = 0L

        init { sumarExp(antes) }

        @Synchronized fun buscar(piezas: List<PlanDeFarmeo.Pieza>) {
            for (p in piezas) if (buscadas.none { it.itemId == p.itemId && it.quien.equals(p.quien, ignoreCase = true) }) buscadas += p
        }

        @Synchronized fun sumarExp(fotos: List<PlanDeFarmeo.Foto>) {
            for (f in fotos) {
                val k = f.quien.lowercase()
                val u = ultima[k]
                if (u != null) exp[k] = (exp[k] ?: 0.0) + (if (f.expGanada >= u) f.expGanada - u else f.expGanada)
                ultima[k] = f.expGanada
            }
        }

        @Synchronized fun informe(despues: List<PlanDeFarmeo.Foto>, ahora: Long): PlanDeFarmeo.Informe {
            sumarExp(despues)
            return PlanDeFarmeo.informe(mapa, buscadas.toList(), antes.map { it.copy(expGanada = 0.0) },
                despues.map { it.copy(expGanada = exp[it.quien.lowercase()] ?: 0.0) }, (ahora - desde) / 60_000L, enElMapaMs / 60_000L, expHoraAntes)
        }
    }

    /** Los que la app pasó a «Farmar» (y por qué: «Equipo», «Pase», «Misión», «Cartas» o «Caza»): vuelven a «Seguir» aunque se apague el modo. */
    private val porRestaurar = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun clave(nombre: String) = nombre.trim().lowercase()

    const val PASE = "Pase"
    const val MISION = "Misión"
    const val EQUIPO = "Equipo"
    /** Una carta del Álbum (v1.375): como el pase, con su monstruo y su mapa. */
    const val CARTAS = "Cartas"
    /** La caza de siempre (v1.375): por la EXP y el zeny, en el mapa que elige el autopiloto. */
    const val CAZA = "Caza"

    /**
     * La misión del pase con cada uno en su zona (v1.371; [roidle.nucleo.PilotoDelPase.enZonas]): el monstruo, su mapa y quiénes cazan su zona. La pone
     * el piloto del pase mientras caza esa misión; null = todos juntos. Lo mismo ([de] = [MISION]) con una misión que el piloto de misiones
     * caza con el grupo: [mision] es la suya, [mob] su monstruo (null si pide juntar algo que cae de varios) e [ignorar], lo que ignora el
     * bot del que caza su zona (lo mismo que el líder: todo el mapa menos lo de la misión).
     *
     * Desde la v1.375 («Farmear por mi cuenta» para todo), también una carta del Álbum ([de] = [CARTAS], con su monstruo) y la caza de
     * siempre ([de] = [CAZA], [mob] null: todo lo que el grupo no ignora en el mapa que eligió el autopiloto).
     */
    class ZonasDelPase(val mob: Int?, val mapa: String, val zonas: roidle.nucleo.PilotoDelPase.Zonas, val de: String = PASE, val mision: String? = null,
                       val ignorar: List<Int>? = null)
    @Volatile var zonasDelPase: ZonasDelPase? = null
    /**
     * Lo que el grupo de quien lleva el autopiloto junta ahora para una misión (v1.371; [roidle.nucleo.RecogidaDirigida.Junta]): con la bolsa común
     * lo recogen solo los que lo juntan. Lo pone su piloto de misiones mientras caza eso; null = nada.
     */
    @Volatile var junta: roidle.nucleo.RecogidaDirigida.Junta? = null
    /** El líder ya está en el mapa de esa misión (hasta entonces, y si sale más de 3 min, todos lo siguen). */
    @Volatile var paseEnElMapa = false
    /**
     * Cómo va la caza de siempre con «Farmear por mi cuenta» (v1.375), para la pantalla y el informe: quiénes cazan su zona del mapa, o por qué van
     * juntos. Vacío con «En grupo» elegido, o mientras el grupo caza otra cosa (una pieza, el pase, una carta, una misión: lo dice su línea).
     */
    @Volatile var comoCazan = ""

    /**
     * «Farmear por mi cuenta» mientras el otro teléfono lleva el grupo (v1.385, [ConOtroTelefono]): el mapa lo elige él y los de aquí que pueden
     * ([farmean]) cazan su zona de ese mapa. Qué monstruos, los que caza su líder («Copiar la caza del líder») o, con los pilotos juntos y buscando piezas,
     * los de las suyas: lo que ignora cada uno, en [ignoran]. Null si el grupo lo lleva este.
     */
    class SuZonaAlSeguir(val mapa: String, val farmean: Set<String>, val ignoran: Map<String, List<Int>> = emptyMap())
    @Volatile var alSeguir: SuZonaAlSeguir? = null

    /** Caza su zona en el mapa que eligió el otro teléfono ([alSeguir]). */
    fun cazaSoloAlSeguir(nombre: String): Boolean = alSeguir?.farmean?.any { it.trim().equals(nombre.trim(), ignoreCase = true) } == true

    /** La última vez que se vio a cada uno cazando su zona ([seValoraSolo]). */
    private val enSuZonaVisto = java.util.concurrent.ConcurrentHashMap<String, Long>()
    /** Hasta cuánto después de dejar su zona se lo sigue valorando como a quien caza solo. */
    const val PAPEL_SOLO_MS = 60 * 60_000L

    /** [nombre] caza su zona, o la cazará en el mapa que eligió el autopiloto (v1.375). */
    fun vistoEnSuZona(nombre: String, ahora: Long = System.currentTimeMillis()) { enSuZonaVisto[clave(nombre)] = ahora }

    /**
     * Si el equipo de [nombre] se valora como el de quien caza solo (v1.375): caza su zona ahora o, con «Farmear por mi cuenta», la cazaba hace
     * menos de [PAPEL_SOLO_MS]. Con eso elegido es lo de siempre, y todos vuelven con quien lleva el grupo cada vez que sale un rato (su plaza,
     * la tienda) o cambia de mapa: sin esto, en cada ida y vuelta se lo valoraba de una forma y de la otra, y se le cambiaban las piezas.
     */
    fun seValoraSolo(nombre: String, ahora: Long = System.currentTimeMillis()): Boolean {
        if (cazaSolo(nombre)) { vistoEnSuZona(nombre, ahora); return true }
        val visto = enSuZonaVisto[clave(nombre)] ?: return false
        return Preferencias.porSuCuentaCache && ahora - visto < PAPEL_SOLO_MS
    }

    /** Sin lo que se vio de quién caza su zona (al empezar a cazar; las pruebas). */
    fun olvidarZonas() = enSuZonaVisto.clear()

    /** Caza su zona por la misión del pase o del piloto de misiones (v1.371): sin una salida a buscar piezas, que va primero. */
    fun cazaSoloPorElPase(nombre: String): Boolean = paseEnElMapa && salida == null &&
        zonasDelPase?.zonas?.farmean?.any { it.equals(nombre.trim(), ignoreCase = true) } == true

    /** Farmea su zona ahora: le pegan solo a él (para lo que valen sus runas de defensa). */
    fun cazaSolo(nombre: String): Boolean =
        (enElMapa && PlanDeFarmeo.modoDe(nombre, salida, true) == EditarConfig.FARMAR) || cazaSoloPorElPase(nombre) || cazaSoloAlSeguir(nombre)

    /**
     * Lo que va en «No grupo» del bot de [nombre]: «farmar» si farmea en la salida (o en la misión del pase, v1.371) y el líder ya llegó;
     * «seguir» con el modo encendido ([activo]) o si la app lo había pasado a «Farmar». Null = no se toca (lo que hayas puesto tú en el juego
     * se respeta).
     */
    fun modoDe(nombre: String, activo: Boolean): String? {
        val porElPase = cazaSoloPorElPase(nombre)
        val alSeguir = cazaSoloAlSeguir(nombre)
        val m = if (porElPase || alSeguir) EditarConfig.FARMAR else PlanDeFarmeo.modoDe(nombre, salida, enElMapa)
        if (m == EditarConfig.FARMAR) { porRestaurar[clave(nombre)] = if (alSeguir) CAZA else if (porElPase) zonasDelPase?.de ?: PASE else EQUIPO; return m }
        return if (activo || porRestaurar.containsKey(clave(nombre))) m else null
    }

    /** Por qué la app pasó a [nombre] a «Farmar» (para el registro): «Pase», «Misión», «Cartas», «Caza» o «Equipo». */
    fun porQueFarmea(nombre: String): String = porRestaurar[clave(nombre)] ?: EQUIPO

    /** Ya quedó en «Seguir»: deja de vigilarlo. */
    fun restaurado(nombre: String) { porRestaurar.remove(clave(nombre)) }

    /**
     * Lo que ignora el bot de [nombre] mientras farmea su zona (v1.228): todo el mapa menos los monstruos que sueltan sus piezas
     * ([PlanDeFarmeo.ignorarDe]). Cazando su zona por una misión (v1.371), lo que ignora el líder para esa misión; por el pase, null: su
     * filtro es el del grupo (el del pase). Null si ahora no farmea (lo de siempre).
     */
    fun filtroDe(nombre: String): List<Int>? = when {
        cazaSoloAlSeguir(nombre) -> alSeguir?.ignoran?.entries?.firstOrNull { it.key.trim().equals(nombre.trim(), ignoreCase = true) }?.value
        cazaSoloPorElPase(nombre) -> zonasDelPase?.takeIf { it.de == MISION }?.ignorar
        cazaSolo(nombre) -> PlanDeFarmeo.ignorarDe(nombre, salida)
        else -> null
    }

    /** Caza su zona por una misión del piloto (v1.371). */
    fun cazaSoloPorLaMision(nombre: String): Boolean = zonasDelPase?.de == MISION && cazaSoloPorElPase(nombre)

    /** El mapa donde cada uno caza su zona: el que eligió el otro teléfono (v1.385), el de la salida o, sin ella, el de la misión (del pase o del piloto). */
    fun mapaDeLaZona(): String? = alSeguir?.mapa ?: salida?.mapa ?: zonasDelPase?.mapa

    /** Si la app pasó a [nombre] a «Farmear por mi cuenta» y todavía no volvió a «Seguir al líder». */
    fun porVolver(nombre: String): Boolean = porRestaurar.containsKey(clave(nombre))

    /**
     * Los avisos de una salida de cada uno en su zona (v1.228): la Asa de Mosca automática del líder (la principal) encendida y los que
     * farmean con «Copiar caçada do líder» encendida. La app no cambia ninguna de las dos: avisa (Angel decide).
     */
    fun avisos(salida: PlanDeFarmeo.Salida?): List<String> {
        if (salida?.modo != PlanDeFarmeo.Modo.SOLO) return emptyList()
        val lider = Autopiloto.nombrePrincipal().ifBlank { "quien lleva el grupo" }
        val copian = Acompanantes.conectados().filter { a -> a.config?.let { EditarConfig.copiaLaCazaDelLider(it) } == true }.map { it.quien() }
        return listOfNotNull(
            Registro.config?.let { PlanDeFarmeo.avisoAsa(salida, lider, EditarConfig.asaAutomatica(it), Registro.asaVip) },
            PlanDeFarmeo.avisoCopiar(salida, copian),
        )
    }
}
