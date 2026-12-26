package roidle.nucleo

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.exp
import kotlin.math.ln

/**
 * El arma de la build que solo cae de monstruos, para el que pega (v1.349). La que se vende la elige y la compra el Director con el cálculo de
 * EXP por hora ([DirectorDeEquipo.evaluar]); la que cae no la buscaba nadie: la lista de farmeo solo miraba el arma del que apoya o pega con
 * magia, y el Cazador se quedaba con el Arco del Edén III, que no se refina ni hace conjunto, con el Arco de Arquero orco en su build.
 *
 * Aquí se mide con el motor, en los mapas de su nivel donde más caza ([MAPAS]): el arma que cae refinada con pasos seguros, frente a la que lleva,
 * cada una con la munición que la app le pone en ese mapa ([Municion.laDelMapa]: cuenta el conjunto del arco con su flecha). Si sube la EXP por
 * hora al menos [MEJORA_MINIMA] % de media, se busca ([PlanDeFarmeo.piezas]); cuando cae, se refina en la mochila si a +0 todavía no le gana ([porPreparar]) y el Director se la pone.
 */
object ArmaQueCae {
    /** Lo que tiene que subir la EXP por hora de media para salir a buscarla: un arma tarda horas en caer y hay que refinarla. */
    const val MEJORA_MINIMA = 5.0
    /** En cuántos mapas de su nivel se mide: los que más EXP le dan con lo que lleva, sin los mortales si hay otros. */
    const val MAPAS = 6
    /** Lo más que cuenta un mapa en la media: uno donde el arma de ahora casi no pega no decide por los demás. */
    const val TOPE_POR_MAPA = 50.0
    /** Lo que tiene que rendir de más un arma de la mochila en el mapa de ahora para ponérsela solo por ese mapa (v1.356; [deMedia]). */
    const val MUCHO_AQUI = 10.0
    /** Lo que tiene que rendir de más de media en los mapas de su nivel, si no rinde [MUCHO_AQUI] en el de ahora (v1.356). */
    const val ALGO_DE_MEDIA = 1.0
    /** Un mapa que da menos de esto (% de lo que da el mejor) no cuenta en la media (v1.356): no hiere a casi nadie, y ahí toda arma da lo mismo. */
    const val CASI_NADA = 5.0
    /** Con lo mismo puesto se vuelve a medir cada media hora (el motor aprende de lo medido cazando). */
    private const val VIGENCIA_MS = 30 * 60_000L

    /** El arma por buscar: cuánto sube la EXP por hora de media ([mejoraPct]) a +[refino], y con qué munición hace conjunto (0 = ninguna). */
    data class Mejor(val itemId: Int, val mejoraPct: Double, val refino: Int, val municion: Int, val mapas: Int)

    private val guardados = ConcurrentHashMap<String, Triple<String, Long, Mejor?>>()

    /** El refino al que se lleva un arma sin riesgo: los pasos del 100 % seguidos desde +0. */
    fun refinoSeguro(e: DatosDelJuego.Equipo, itemId: Int, datos: DatosDelJuego): Int {
        val tabla = datos.refino ?: return 0
        var n = 0
        while (n < 20) {
            val p = tabla.siguiente(e, n)?.let { RefinoServidor.conCostoVisto(itemId, it) } ?: break
            if (!p.esSeguro || (RefinoServidor.tasaVista(itemId, n) ?: 10000) < 10000) break
            n = maxOf(n + 1, p.a)
        }
        return n
    }

    /**
     * [yo] con el arma [o] a +[refino] y la munición que la app le pondría con ella en [mapa] ([conSuMunicion]; 0 = la que ya lleva). null si no
     * se puede poner.
     */
    fun conArma(yo: Luchador, mochila: List<EnMochila>, o: DatosDelJuego.Objeto, refino: Int, runas: List<Runa>, mapa: String, datos: DatosDelJuego,
                evitar: Set<Int> = emptySet(), zeny: Long? = null): Pair<Luchador, Int>? {
        val l = Proyeccion.conPieza(yo, mochila, o, datos, runas, refino)?.conRefinoDelArma(0, refino) ?: return null
        return conSuMunicion(l, Proyeccion.conEsaArma(mochila, o, refino), mochila, mapa, datos, evitar, zeny)
    }

    /** [yo], con lo que lleva ([puesto]), y la munición que la app le pondría en [mapa] ([Municion.laDelMapa]); 0 si sigue con la de ahora. */
    fun conSuMunicion(yo: Luchador, puesto: List<EnMochila>, mochila: List<EnMochila>, mapa: String, datos: DatosDelJuego, evitar: Set<Int>,
                      zeny: Long?): Pair<Luchador, Int> =
        Municion.laDelMapa(yo, puesto, mochila, mapa, datos, evitar, zeny)?.let { t -> Proyeccion.conMunicion(yo, puesto, t, datos) to t.id } ?: (yo to 0)

    /**
     * Lo que rinde [l], con [puesto], en cada mapa de su nivel, con la munición que la app le pondría en cada uno (v1.356): con la que lleva en el
     * suyo (de fuego, contra monstruos de fuego) el arco de ahora no pegaba nada y cualquier otro parecía mucho mejor.
     */
    fun enSusMapas(l: Luchador, puesto: List<EnMochila>, mochila: List<EnMochila>, datos: DatosDelJuego, habilidades: List<HabilidadOfensiva>?, spMax: Int,
                   pocion: Pocion, evitar: Set<Int>, zeny: Long?): Map<String, Rendimiento> = MotorDeCaza.aparte {
        BuildsQueVanJuntas.mapasDelNivel(l.nivel, datos).mapNotNull { m ->
            MotorDeCaza.rendimiento(m, conSuMunicion(l, puesto, mochila, m, datos, evitar, zeny).first, datos, null, evitar, pocion, 1.0, null, habilidades, spMax)
                ?.takeIf { it.expHora > 0 }?.let { m to it }
        }.toMap()
    }

    /** Los [MAPAS] de [r] que más EXP por hora dan, sin los mortales si hay otros (y sin los que dan [CASI_NADA], que no son otros donde cazar). */
    private fun mejores(r: Map<String, Rendimiento>): List<String> {
        val minimo = (r.values.maxOfOrNull { it.expHora } ?: return emptyList()) * CASI_NADA / 100
        return r.entries.filter { it.value.expHora >= minimo }.let { l -> l.filter { it.value.riesgo != Riesgo.MORTAL }.ifEmpty { l } }
            .sortedByDescending { it.value.expHora }.take(MAPAS).map { it.key }
    }

    /**
     * Cuánta EXP por hora más (%) da [b] que [a] de media en los mapas de su nivel ([enSusMapas]): los que más dan con una y con la otra (v1.356). Es
     * la media de las proporciones, cada mapa cuenta hasta [TOPE_POR_MAPA] a los dos lados y donde una queda con más riesgo no gana: mirado desde la
     * otra sale lo mismo con el signo cambiado, y así dos armas no se quitan el lugar una a la otra. null si no hay dónde medir.
     */
    fun deMedia(a: Map<String, Rendimiento>, b: Map<String, Rendimiento>): Double? {
        val tope = ln(1 + TOPE_POR_MAPA / 100)
        val l = (mejores(a) + mejores(b)).distinct().map { m ->
            val x = a[m]; val y = b[m]
            if (x == null || y == null) if (y == null) -tope else tope
            else ln(y.expHora / x.expHora).coerceIn(-tope, tope).let { p ->
                if (y.riesgo.orden > x.riesgo.orden) minOf(p, 0.0) else if (y.riesgo.orden < x.riesgo.orden) maxOf(p, 0.0) else p }
        }
        return if (l.isEmpty()) null else (exp(l.average()) - 1) * 100
    }

    /**
     * El arma de la build de este personaje que cae de monstruos comunes, que no tiene y que más le sube la EXP por hora; null si ninguna
     * llega a [MEJORA_MINIMA]. Solo de su mismo tipo (la de otro tipo cambia las habilidades) y si la puesta no se queda por sus cartas
     * ([Encaje.fija]: esa no se cambia sola). La que se vende en Prontera no se busca: se compra.
     */
    fun buscar(yo: Luchador, clase: String?, build: Build?, mochila: List<EnMochila>, datos: DatosDelJuego, habilidades: List<HabilidadOfensiva>? = null,
               spMax: Int = 0, pocion: Pocion? = null, evitar: Set<Int> = emptySet(), zeny: Long? = null): Mejor? {
        build ?: return null
        val fase = build.equipoEn(yo.nivel) ?: return null
        val puesta = mochila.firstOrNull { it.equipado && it.puesto and 2L != 0L } ?: return null
        if (Encaje.fija(build, yo.nivel, puesta, datos)) return null
        val candidatas = build.equipoCompleto.filter { it.desde >= fase.desde }.flatMap { f -> f.piezas.filter { it.ranura == RanuraDeBuild.ARMA }.flatMap { it.todas } }
            .distinct().mapNotNull { datos.objeto(it) }.filter { o ->
                val e = o.equipo
                e != null && e.armaTipo == yo.armaTipo && e.nivelMinimo <= yo.nivel && DirectorDeEquipo.claseValida(e, clase, yo.nivel) &&
                    !datos.armaEsReferencia(o.id) && EquipoDeBuild.tiendaEnProntera(o.id, datos) == null && mochila.none { it.itemId == o.id && it.cantidad > 0 } &&
                    datos.caeDeComunes(o.id) && o.dondeCae.any { !it.legendario && it.por100 > 0 && (datos.mapas[it.mapa]?.abre ?: Int.MAX_VALUE) <= yo.nivel }
            }
        if (candidatas.isEmpty()) return null
        val bebe = pocion ?: Pociones.de(emptyList(), datos)
        fun rinde(mapa: String, l: Luchador) = MotorDeCaza.rendimiento(mapa, l, datos, null, evitar, bebe, 1.0, null, habilidades, spMax)
        return MotorDeCaza.aparte {
            // Lo de ahora, con la munición que la app le pone en cada mapa.
            val conLoSuyo = enSusMapas(yo, mochila, mochila, datos, habilidades, spMax, bebe, evitar, zeny)
            val ahora = mejores(conLoSuyo).map { it to conLoSuyo.getValue(it) }
            if (ahora.isEmpty()) return@aparte null
            candidatas.mapNotNull { o ->
                val refino = refinoSeguro(o.equipo!!, o.id, datos)
                val municiones = ArrayList<Int>()
                val mejoras = ahora.mapNotNull { (m, base) ->
                    val (l, municion) = conArma(yo, mochila, o, refino, emptyList(), m, datos, evitar, zeny) ?: return@mapNotNull null
                    val r = rinde(m, l) ?: return@mapNotNull null
                    if (municion != 0 && Municion.conjunto(municion, l, Proyeccion.conEsaArma(mochila, o, refino), datos) > 1.0) municiones += municion
                    // En un mapa donde queda con más riesgo no la llevaría: ahí sigue con la de ahora.
                    if (r.riesgo.orden > base.riesgo.orden) 0.0 else ((r.expHora / base.expHora - 1) * 100).coerceAtMost(TOPE_POR_MAPA)
                }
                if (mejoras.isEmpty()) null else Mejor(o.id, mejoras.average(), refino, municiones.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 0, mejoras.size)
            }.filter { it.mejoraPct >= MEJORA_MINIMA }.maxByOrNull { it.mejoraPct }
        }
    }

    /** [buscar] para [nombre], guardado media hora mientras no cambie su nivel, su build, lo puesto o si ya tiene una de esas armas. */
    fun buscarGuardado(nombre: String, clave: String, ahora: Long = System.currentTimeMillis(), buscar: () -> Mejor?): Mejor? {
        guardados[nombre]?.takeIf { it.first == clave && ahora - it.second < VIGENCIA_MS }?.let { return it.third }
        return buscar().also { guardados[nombre] = Triple(clave, ahora, it) }
    }

    fun olvidar() = guardados.clear()

    /** Por qué se busca, para la pantalla y el registro. */
    fun razon(m: Mejor, puesta: EnMochila?, datos: DatosDelJuego): String {
        fun nombre(id: Int) = EquipoDeBuild.nombreConRanuras(datos.objeto(id), id)
        return "a +${m.refino}" + (if (m.municion != 0) " y con ${datos.objeto(m.municion)?.nombre ?: "#${m.municion}"} (hacen conjunto)" else "") +
            " sube la EXP por hora un ${"%.0f".format(m.mejoraPct)} % de media en ${m.mapas} mapas de su nivel" +
            (puesta?.let { " frente a ${nombre(it.itemId)}${if (it.refino > 0) " +${it.refino}" else ""} (puesta)" } ?: "")
    }

    /** Un arma de la mochila que se refina ahí con pasos seguros hasta +[hasta] porque así le gana a la puesta (v1.349). */
    data class PorPreparar(val indice: Int, val itemId: Int, val hasta: Int, val mejoraPct: Double)

    /**
     * La ranura cuya pieza puesta ya no se refina (el arma, 2) si tiene todo el material para llevar [p] hasta su refino; 0 si le falta: mientras
     * lo junta, la puesta se sigue refinando.
     */
    fun reemplaza(p: PorPreparar, mochila: List<EnMochila>, datos: DatosDelJuego): Long {
        val tabla = datos.refino ?: return 0L
        val pieza = mochila.firstOrNull { it.indice == p.indice && it.itemId == p.itemId } ?: return 0L
        val e = datos.objeto(p.itemId)?.equipo ?: return 0L
        val material = HashMap<Int, Int>()
        for (n in pieza.refino until p.hasta) {
            val paso = tabla.siguiente(e, n)?.let { RefinoServidor.conCostoVisto(p.itemId, it) } ?: return 0L
            material[paso.material] = (material[paso.material] ?: 0) + paso.porIntento
        }
        return if (PlanDeRefino.alcanza(mochila, material, datos)) 2L else 0L
    }

    /** [prep] con el arma que se prepara en la mochila ([DirectorDeEquipo.Informe.armaPorPreparar]), si sigue ahí. */
    fun con(prep: EquipoDeBuild.Preparacion, p: PorPreparar?, mochila: List<EnMochila>, datos: DatosDelJuego): EquipoDeBuild.Preparacion {
        val a = vigente(p, mochila) ?: return prep
        return EquipoDeBuild.Preparacion(prep.piezas + (a.indice to a.hasta), prep.reemplazar or reemplaza(a, mochila, datos))
    }

    /** [p] si esa arma sigue en ese lugar de [mochila], sin ponerse y sin llegar a su refino. */
    fun vigente(p: PorPreparar?, mochila: List<EnMochila>): PorPreparar? =
        p?.takeIf { mochila.any { o -> o.indice == it.indice && o.itemId == it.itemId && !o.equipado && o.refino < it.hasta } }
}
