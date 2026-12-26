package roidle.nucleo

import kotlin.math.max
import kotlin.math.min

/**
 * La ruta más rápida al nivel 99 con tu clase: por tramos de niveles, tus atributos proyectados (los de
 * tu build si sigues una; si no, los puntos nuevos repartidos como los tienes ahora), el mejor mapa
 * seguro para EXP en cada tramo, el tiempo con la EXP que pide cada nivel, y las compras de equipo
 * cuando ya alcanza el zeny ganado y se pagan en pocas horas. Se recalcula con tus datos reales.
 */
object PlanificadorDeRuta {
    data class Tramo(
        val desde: Int, val hasta: Int, val mapa: String, val nombreMapa: String,
        val expHora: Double, val zenyHora: Double, val horas: Double, val riesgo: Riesgo,
        val compras: List<String>,
    )

    data class Ruta(val tramos: List<Tramo>, val horasTotal: Double, val zenyFinal: Long, val notas: List<String>) {
        /** El tramo de [nivel] (null si ya llegó). */
        fun tramoDe(nivel: Int): Tramo? = tramos.firstOrNull { nivel in it.desde..it.hasta }
    }

    /** Atributos en [nivel2]: la build interpolada dentro de su fase, o los puntos nuevos repartidos como hoy. */
    fun atributosEn(actual: Atributos, nivel: Int, nivel2: Int, build: Build?, datos: DatosDelJuego): Atributos {
        if (nivel2 <= nivel) return actual
        if (build != null) {
            val f = build.fase(nivel2)
            if (f != null) {
                val previa = build.fases.lastOrNull { it.hasta < f.desde }?.objetivo
                val desde = previa ?: actual
                val avance = ((nivel2 - f.desde + 1).toDouble() / max(1, f.hasta - f.desde + 1)).coerceIn(0.0, 1.0)
                val l = desde.lista().zip(f.objetivo.lista()) { a, b -> (a + (b - a) * avance).toInt() }
                return Atributos(max(actual.str, l[0]), max(actual.agi, l[1]), max(actual.vit, l[2]), max(actual.int, l[3]), max(actual.dex, l[4]), max(actual.luk, l[5]))
            }
        }
        // Sin build: los puntos de los niveles que vienen, a los atributos en la proporción de hoy.
        var puntos = (nivel + 1..nivel2).sumOf { datos.puntosPorNivel.getOrElse(it) { 5 + it / 5 } }
        val v = actual.lista().toMutableList()
        val pesos = v.map { (it - 1).coerceAtLeast(0).toDouble() }.let { p -> if (p.sum() <= 0) List(6) { 1.0 } else p }
        var vueltas = 0
        while (puntos > 0 && vueltas++ < 2000) {
            // El que más le falta respecto a su peso, entre los que alcanzan los puntos.
            val i = (0 until 6).filter { pesos[it] > 0 && v[it] < 99 && SeguirBuild.costo(v[it]) <= puntos }
                .minByOrNull { v[it] / pesos[it] } ?: break
            puntos -= max(1, SeguirBuild.costo(v[i])); v[i]++
        }
        return Atributos(v[0], v[1], v[2], v[3], v[4], v[5])
    }

    /**
     * El nivel medio de los monstruos (sin jefes) de cada mapa que tiene, de los últimos [DatosDelJuego] (v1.186: antes se rehacía para
     * cada mapa en cada consulta, y la ruta consulta en cada tramo).
     */
    @Volatile private var medios: Pair<DatosDelJuego, Map<String, Double>>? = null

    private fun nivelesMedios(datos: DatosDelJuego): Map<String, Double> = medios?.takeIf { it.first === datos }?.second
        ?: HashMap<String, Double>(datos.mapas.size * 2).also { m ->
            for ((id, info) in datos.mapas) {
                val niveles = info.spawn.mapNotNull { datos.monstruos[it.first]?.takeIf { x -> !x.jefe }?.nivel }
                if (niveles.isNotEmpty()) m[id] = niveles.average()
            }
            medios = datos to m
        }

    /** Mapas que vale la pena mirar en [nivel]: abiertos y con monstruos de nivel razonable. */
    fun mapasPara(nivel: Int, datos: DatosDelJuego, catalogo: Catalogo?): List<String> {
        val medio = nivelesMedios(datos)
        return datos.mapas.keys.filter { id ->
            val prom = medio[id] ?: return@filter false
            (catalogo?.mapa(id)?.nivelQueAbre ?: datos.mapas[id]?.abre ?: 1) <= nivel && prom in (nivel - 45.0)..(nivel + 20.0)
        }
    }

    fun planear(
        yo: Luchador, clase: String?, genero: String?, equipado: List<EnMochila>, zeny: Long, reserva: Long,
        datos: DatosDelJuego, catalogo: Catalogo?, build: Build?, calibracion: Double, pocion: Pocion,
        expAhora: Long = 0, paso: Int = 3, hasta: Int = 99, topeHorasCompra: Double = 10.0,
        evaluarCompras: Boolean = true,
        /**
         * Sus habilidades de ataque, su SP y los monstruos que ignora (v1.186): sin ellas la ruta calculaba a golpe normal (un mago, a
         * bastonazos) y contra monstruos que el bot no ataca, y no coincidía con la elección de mapa. Las de hoy en toda la ruta.
         */
        habilidades: List<HabilidadOfensiva>? = null, spMax: Int = 0, evitar: Set<Int> = emptySet(),
        /** Trascendido (v1.188): su curva de EXP es la de la transclase (desde el 50, 4 veces la original). */
        trans: Boolean = false,
    ): Ruta = MotorDeCaza.aparte {
        val curva = datos.curvaDe(trans)
        val tramos = ArrayList<Tramo>()
        val notas = ArrayList<String>()
        var eq = equipado
        var lu = yo
        var z = zeny.toDouble()
        var horasTotal = 0.0
        var nivel = yo.nivel
        var ultimaCompra = -100
        if (curva.size < hasta) notas += "Sin la tabla de EXP de la wiki: los tiempos no se pueden calcular."
        // En cada mapa, con la munición que la app le pondría ahí (v1.357).
        fun enMapa(l: Luchador, m: String, sp: Int) = MotorDeCaza.rendimiento(m, ArmaQueCae.conSuMunicion(l, eq, eq, m, datos, evitar, z.toLong()).first, datos,
            catalogo, evitar, pocion, calibracion, null, habilidades, sp)
        while (nivel < hasta && curva.size >= hasta) {
            val fin = min(hasta, nivel + paso)
            val atr = atributosEn(yo.atributos, yo.nivel, nivel, build, datos)
            val proy = Proyeccion.subir(lu.copy(nivel = lu.nivel), clase, nivel, atr).let { if (nivel == yo.nivel) lu else it }
            // Su SP en ese nivel (v1.186: antes el de hoy hasta el 99).
            val spMax = if (nivel == yo.nivel) spMax else SpDeClase.proyectar(clase, spMax, yo.nivel, yo.atributos.int, nivel, atr.int)
            val compras = ArrayList<String>()
            var actual = proy
            // Equipo: cada 10 niveles, la mejor compra que ya alcanza y se paga rápido.
            if (evaluarCompras && nivel - ultimaCompra >= 10) {
                val mapas = mapasPara(nivel, datos, catalogo).mapNotNull { enMapa(actual, it, spMax) }
                    .filter { it.riesgo.orden <= Riesgo.POCIONES.orden }.sortedByDescending { it.expHora }.take(6).map { it.mapa }
                val rec = AsesorDeEquipo.recomendar(actual, eq, datos, catalogo, clase, genero, z.toLong(), reserva, mapas, evitar = evitar, pocion = pocion,
                    calibracion = calibracion, topeHoras = topeHorasCompra, valor = { it.expHora }, habilidades = habilidades, spMax = spMax)
                    .firstOrNull { it.tienda != null && it.alcanza && (it.deltaExpPct >= 5 || (it.horasRetorno ?: 99.0) <= topeHorasCompra) }
                if (rec != null) {
                    ultimaCompra = nivel
                    z -= rec.precio - rec.ventaViejo
                    val donde = rec.objeto.equipo!!.donde
                    eq = eq.filter { it !in rec.reemplaza } + EnMochila(-1 - eq.size, rec.objeto.id, 5, 1, donde.toLong(), 0)
                    actual = Proyeccion.conPieza(actual, equipado = eq.filter { it.itemId != rec.objeto.id } + rec.reemplaza, obj = rec.objeto, datos = datos) ?: actual
                    compras += "${rec.objeto.nombre} (${"%,d".format(rec.precio)} z, " + (if (rec.deltaExpPct >= 1) "+${"%.0f".format(rec.deltaExpPct)}% EXP/h" else "+${"%,.0f".format(rec.deltaZeny)} z/h") + ")"
                }
            }
            lu = actual
            val todos = mapasPara(nivel, datos, catalogo).mapNotNull { enMapa(actual, it, spMax) }
            val mejor = todos.filter { it.riesgo.orden <= Riesgo.POCIONES.orden }.maxByOrNull { it.expHora }
                ?: todos.filter { it.riesgo == Riesgo.ARRIESGADO }.maxByOrNull { it.expHora }?.also {
                    if (notas.none { n -> n.startsWith("Desde el nivel") }) notas += "Desde el nivel $nivel no hay mapa seguro con tu equipo: la ruta usa el menos riesgoso (mejora la armadura)."
                }
            if (mejor == null || mejor.expHora <= 0) { notas += "Nivel $nivel: ningún mapa sin riesgo de muerte con tu equipo; la ruta se corta aquí."; break }
            var exp = (nivel until fin).sumOf { curva.getOrElse(it) { 0L } }.toDouble()
            if (nivel == yo.nivel) exp = max(0.0, exp - expAhora)
            val horas = exp / mejor.expHora
            horasTotal += horas
            z += mejor.zenyHora * horas
            val previo = tramos.lastOrNull()
            if (previo != null && previo.mapa == mejor.mapa && compras.isEmpty())
                tramos[tramos.size - 1] = previo.copy(hasta = fin - 1, horas = previo.horas + horas, expHora = mejor.expHora, zenyHora = mejor.zenyHora)
            else tramos += Tramo(nivel, fin - 1, mejor.mapa, datos.mapas[mejor.mapa]?.nombre ?: mejor.mapa, mejor.expHora, mejor.zenyHora, horas, mejor.riesgo, compras)
            nivel = fin
        }
        notas += "Supone tu clase de ahora; al cambiar de clase la ruta se recalcula."
        Ruta(tramos, horasTotal, z.toLong(), notas)
    }
}

/**
 * Cazar en grupo: el tiempo para matar a cada monstruo es su HP entre el daño por segundo de todos
 * juntos; la EXP se reparte en partes iguales (si la diferencia de nivel es de 15 o menos, como en el
 * juego clásico) o según el daño de cada uno; el daño lo recibe el tanque (o el que más aguanta).
 */
object CazaEnGrupo {
    /** Bono de grupo del juego por número de elegibles (lo muestra la pestaña Reparto); se usa el que mande el servidor si llega. */
    /** La tabla del anuncio (igual en todos los niveles). */
    val TABLA: Map<Int, Int> = mapOf(1 to 0, 2 to 26, 3 to 40, 4 to 50, 5 to 60, 6 to 70, 7 to 76, 8 to 84, 9 to 90, 10 to 100)
    @Volatile var bono: Map<Int, Int> = TABLA
    /** Bono de [n] elegibles: el del servidor o la tabla nueva (igual en todos los niveles; 10 o más, +100 %). */
    fun bonoDe(n: Int): Int = if (n <= 1) 0 else bono[n] ?: bono[bono.keys.filter { it <= n }.maxOrNull() ?: 1] ?: 0

    /** EXP de más por cada atacante extra que hizo al menos el 5 % del daño (wiki, «Bônus de quem ajuda no abate»). */
    const val BONO_POR_ATACANTE = 0.25

    /**
     * [ataca] = false: solo apoya (el sacerdote en grupo), no suma daño. [pocion]: la de HP de su bot (null: la Roja); la del tanque cuenta
     * para lo que aguanta (v1.247). [mochila] y [zeny] (v1.357): con ellos, en cada mapa cuenta con la munición que la app le pondría ahí ([en]).
     */
    data class Miembro(val nombre: String, val yo: Luchador, val tanque: Boolean = false, val ataca: Boolean = true,
        val habilidades: List<HabilidadOfensiva> = emptyList(), val spMax: Int = 0, val pocion: Pocion? = null,
        val mochila: List<EnMochila>? = null, val zeny: Long? = null) {
        /**
         * Él cazando en [mapa], con la munición que la app le pondría ahí (v1.357; [ArmaQueCae.conSuMunicion]). Con la que lleva puesta, un mapa se
         * medía con la flecha del anterior: a GrinSluner, con la de sombra, el Monasterio maldito (3) le salía en 31 de EXP por hora (con la suya,
         * más de 3 millones), y su grupo tardó media hora en ir.
         */
        fun en(mapa: String, datos: DatosDelJuego, evitar: Set<Int> = emptySet()): Miembro = if (mochila == null) this else
            copy(yo = if (ataca) ArmaQueCae.conSuMunicion(yo, mochila, mochila, mapa, datos, evitar, zeny).first else yo, mochila = null)
    }
    data class Resultado(
        val mapa: String, val abatesHora: Double,
        /** EXP por hora de cada uno (por nombre). */
        val expHora: Map<String, Double>, val zenyHoraGrupo: Double,
        val riesgo: Riesgo, val repartida: Boolean,
        /** Lo que vale lo que cae y se guarda (no se vende). */
        val guardadoHoraGrupo: Double = 0.0,
        /** Cuántos de cada monstruo mata el grupo por hora (v1.223: para las piezas que caen; [PlanDeFarmeo]). */
        val abatesPorMonstruo: Map<Int, Double> = emptyMap(),
        /**
         * El tanque (el que recibe los golpes) y las HP por segundo que le quitan, en promedio con la búsqueda, antes de lo que le curan y
         * de lo que recupera solo (v1.231: lo que tiene que curar el que apoya; [necesidadDeCura]).
         */
        val tanque: String? = null,
        val danoTanqueSeg: Double = 0.0,
        /** Las pociones por hora del tanque (v1.248; con la de su bot, o la Roja): las que cuentan para «con pociones» y «arriesgado». */
        val pocionesHora: Double = 0.0,
        /**
         * El tanque aguanta cada pelea (v1.248): según el cálculo ([Aguante.Nivel.AGUANTA] en todas) o porque el grupo ya cazó aquí
         * [MemoriaDeMapas.HORAS_SIN_MORIR] o más sin morir. Si el riesgo es «arriesgado», es solo por lo que gasta en pociones.
         */
        val aguanta: Boolean = true,
        /**
         * La parte del daño que le hace cada uno a cada monstruo (v1.371; nombre → monstruo → de 0 a 1; el que solo apoya, 0). Con «Quien
         * recoge, gana» el juego le da lo que suelta al que más daño le hizo ([PlanDeFarmeo.juntos]).
         */
        val parteDelDano: Map<String, Map<Int, Double>> = emptyMap(),
    ) {
        /** «Arriesgado» solo por las pociones (v1.248): el tanque aguanta cada pelea, pero gasta más de 400 por hora. */
        val arriesgadoPorPociones: Boolean get() = riesgo == Riesgo.ARRIESGADO && aguanta
    }

    fun rendimiento(mapa: String, miembros: List<Miembro>, datos: DatosDelJuego, catalogo: Catalogo?, expRepartida: Boolean, calibracion: Double = 1.0,
                    /** Los monstruos que el bot no ataca (los que ignoras en BOT). */
                    evitar: Set<Int> = emptySet()): Resultado? {
        if (miembros.isEmpty()) return null
        // Cada uno con la munición que la app le pondría en este mapa (v1.357).
        if (miembros.any { it.mochila != null }) return rendimiento(mapa, miembros.map { it.en(mapa, datos, evitar) }, datos, catalogo, expRepartida, calibracion, evitar)
        fun solo(m: Miembro, saltarInmunes: Boolean) = MotorDeCaza.rendimiento(mapa, m.yo, datos, catalogo, evitar, Pociones.de(emptyList(), datos), calibracion,
            habilidades = m.habilidades.takeIf { m.ataca }, spMax = m.spMax, saltarInmunes = saltarInmunes)
        val solos = miembros.map { m -> m to (solo(m, false) ?: return null) }
        val cuantos = datos.mapas[mapa]?.spawn?.toMap() ?: return null
        val lider = solos.first().second
        val porId = solos.map { (m, r) -> m to r.peleas.associateBy { it.monstruo.id } }
        val ids = lider.peleas.map { it.monstruo.id }
        // Los que ninguno de los que pegan puede herir (v1.356, [MotorDeCaza.hiere]): el bot busca otro. Uno que hiere alguien del grupo sí se mata.
        datos.combate?.let { t ->
            val nadie = lider.peleas.map { it.monstruo }.filter { mo -> miembros.none { it.ataca && MotorDeCaza.hiere(it.yo, mo, it.habilidades, it.spMax, t) } }
            if (nadie.isNotEmpty() && nadie.size < ids.size && miembros.any { it.ataca })
                return rendimiento(mapa, miembros, datos, catalogo, expRepartida, calibracion, evitar + nadie.map { it.id })
        }
        val pesos = ids.map { (cuantos[it] ?: 1).toDouble() }
        val total = pesos.sum().coerceAtLeast(1.0)
        // Lo que tarda en encontrar al siguiente (lo del líder: su ciclo menos sus peleas). Su ciclo es el de una pelea: con una de área,
        // cada pelea da varios abates (v1.188; antes se restaba la pelea entera del tiempo de un abate y la búsqueda quedaba en 0,5 s).
        // Sin la espera de la Guarida (v1.238): esa va aparte, abajo. Sin los que él no hiere (v1.356): los mata otro, y con la pelea de él, que no
        // termina, la búsqueda salía de horas.
        val delLider = solo(miembros.first(), true) ?: lider
        val pesosLider = delLider.peleas.map { (cuantos[it.monstruo.id] ?: 1).toDouble() }
        val busqueda = max(0.5, (delLider.segPorAbate - delLider.segEspera) * delLider.abatesPorPelea -
            delLider.peleas.indices.sumOf { i -> delLider.peleas[i].segundos * pesosLider[i] } / pesosLider.sum().coerceAtLeast(1.0) * MotorDeCaza.ELITE_PROMEDIO)
        // En una pelea de área te pegan varios a la vez (hasta 3), los de la pelea en que se usa: lo mismo que en el cálculo de uno solo.
        val atacantesArea = solos.filter { it.second.abatesPorPelea > 1.0001 }.maxOfOrNull { it.second.estrategia?.atacantesEnArea ?: 1.0 } ?: 1.0
        val niveles = miembros.map { it.yo.nivel }
        val repartida = expRepartida && (niveles.max() - niveles.min()) <= 15
        if (miembros.none { it.ataca }) return null
        val tanque = miembros.firstOrNull { it.tanque } ?: miembros.filter { it.ataca }.maxBy { it.yo.hpMax }
        var ciclo = 0.0
        val expAbate = HashMap<String, Double>()
        var zenyAbate = 0.0
        // Lo que pierde el tanque por abate, antes de su regeneración natural.
        var pierdeAbate = 0.0
        // Lo que le quitan al tanque sin contar lo que le curan, y el tiempo de cada pelea con su búsqueda (v1.231).
        var brutoTanque = 0.0
        var segPeleas = 0.0
        // Cada pelea del tanque (v1.247, [Aguante]): lo que le quitan por segundo, lo que dura y el golpe más fuerte del monstruo.
        val dpsTanque = DoubleArray(ids.size)
        val segTanque = DoubleArray(ids.size)
        val golpeTanque = DoubleArray(ids.size)
        // La parte del daño de cada uno en cada monstruo (v1.371): de quién es lo que suelta con «Quien recoge, gana».
        val parteDelDano = miembros.associate { it.nombre to HashMap<Int, Double>() }
        for (i in ids.indices) {
            val id = ids[i]; val w = pesos[i] / total
            val ps = porId.map { (m, mp) -> m to mp[id] }
            // Quien solo apoya no pega: no suma daño (sí recibe su parte de EXP si es repartida).
            val dps = ps.map { (m, p) -> if (!m.ataca || p == null || p.segundos <= 0) 0.0 else p.monstruo.hp / p.segundos }
            val suma = dps.sum().coerceAtLeast(0.0001)
            ps.forEachIndexed { j, (m, _) -> parteDelDano.getValue(m.nombre)[id] = dps[j] / suma }
            // Lo que tarda el grupo en una pelea normal; con los Elite (1 de cada 100, triple de vida), un 2 % más en promedio.
            val seg = ps.firstNotNullOf { it.second }.monstruo.hp / suma
            // Daño en área (v1.188): lo que pega cada uno con su habilidad de área también les llega a los que están juntos; caen
            // 1 + Σ (su parte del daño × los de más que mata por pelea).
            val extra = solos.indices.sumOf { j -> if (dps[j] <= 0) 0.0 else dps[j] / suma * (solos[j].second.abatesPorPelea - 1).coerceAtLeast(0.0) }
            val porPelea = 1 + extra
            ciclo += (seg * MotorDeCaza.ELITE_PROMEDIO + busqueda) * w / porPelea
            segPeleas += (seg * MotorDeCaza.ELITE_PROMEDIO + busqueda) * w
            // El monstruo que apanha de más de uno da +25 % de EXP por cada atacante de más que hizo al menos el 5 % del daño (v1.186;
            // wiki, «Bônus de quem ajuda no abate»): con todos pegando, 3 atacantes son ×1,5. Los que caen por el área solo los pegan
            // los de área (v1.188).
            val atacantes = dps.count { it > 0 && it / suma >= 0.05 }
            val bonoAtacantes = 1 + BONO_POR_ATACANTE * max(0, atacantes - 1)
            val deArea = solos.indices.count { j -> dps[j] > 0 && dps[j] / suma >= 0.05 && solos[j].second.abatesPorPelea > 1.0001 }
            val bonoExtra = 1 + BONO_POR_ATACANTE * max(0, deArea - 1)
            val bonoPromedio = (bonoAtacantes + extra * bonoExtra) / porPelea
            // Con la EXP repartida, la misma parte para todos (v1.266; el juego: «Todos no grupo recebem a mesma parte da XP», sea cual sea
            // el nivel de cada uno): la EXP del monstruo según quién lo mata (la de cada atacante por su parte del daño). Antes cada uno la
            // contaba con su nivel, y el de menos nivel salía con otra cifra.
            val expDelMonstruo = ps.indices.sumOf { j -> (ps[j].second?.exp ?: 0.0) * dps[j] / suma }
                .takeIf { it > 0 } ?: ps.firstNotNullOf { it.second }.exp
            ps.forEachIndexed { j, (m, p) ->
                p ?: return@forEachIndexed
                // Reparto igual del juego: el fondo entre los elegibles y luego el bono de grupo sobre esa parte.
                val parte = if (repartida) (1.0 / miembros.size) * (1 + bonoDe(miembros.size) / 100.0) else dps[j] / suma
                val exp = if (repartida) expDelMonstruo else p.exp
                expAbate[m.nombre] = (expAbate[m.nombre] ?: 0.0) + exp * parte * w * bonoPromedio * MotorDeCaza.ELITE_PROMEDIO
            }
            zenyAbate += (ps.firstNotNullOf { it.second }.zeny) * w * MotorDeCaza.ELITE_PROMEDIO
            val pt = porId.first { it.first == tanque }.second[id]
            // Lo que recibe el tanque en la pelea (el monstruo y, en promedio, los agresivos que se suman) menos lo que le curan
            // mientras (sacerdote, Kyrie, recuperación).
            if (pt != null && pt.segundos > 0) {
                val bruto = (pt.danoRecibido + pt.extraAgresivos) * seg / pt.segundos
                brutoTanque += bruto * w * MotorDeCaza.ELITE_PROMEDIO
                val recibe = max(0.0, bruto - tanque.yo.curaExtraSeg * seg)
                pierdeAbate += recibe * w * MotorDeCaza.ELITE_PROMEDIO
                // En una pelea de área le pegan varios a la vez (hasta 3; v1.188): para lo que aguanta.
                dpsTanque[i] = (pt.danoRecibido + pt.extraAgresivos) / pt.segundos * (if (porPelea > 1.0001) atacantesArea else 1.0)
                segTanque[i] = seg
                golpeTanque[i] = Aguante.golpeMax(tanque.yo, pt.monstruo)
            }
        }
        // Los agresivos ignorados que el tanque tiene encima (v1.271, [Rendimiento.ignoradosEncima]) también le pegan mientras se busca al
        // siguiente (en la pelea ya van en lo que recibe).
        val pilaTanque = solos.first { it.first == tanque }.second.ignoradosEncima.dps
        if (pilaTanque > 0) {
            brutoTanque += pilaTanque * busqueda
            pierdeAbate += max(0.0, pilaTanque - tanque.yo.curaExtraSeg) * busqueda
        }
        // En la Guarida de los Jefes no se matan más de los que vuelven (v1.238; [MotorDeCaza.conReaparicion]), y en la espera también se regenera.
        // Con otros jugadores en el canal, al grupo le toca su parte de los que vuelven (v1.240).
        val abates = MotorDeCaza.conReaparicion(3600.0 / ciclo, datos.mapas[mapa]?.reaparicionSeg ?: 0, total, MotorDeCaza.otrosEnElCanal(mapa, catalogo))
        val segPorAbate = 3600.0 / abates
        // Pociones del tanque por hora (con la de su bot; sin ella, la Roja), contra su regeneración natural: «con pociones» como en el
        // cálculo de uno solo, con más de media por hora. v1.186: antes cualquier daño lo marcaba y los mapas en grupo perdían contra los
        // de uno solo.
        val pocion = tanque.pocion ?: Pociones.de(emptyList(), datos)
        val cura = pocion.curaProm * tanque.yo.multPocion
        val regenNatural = max(0.0, MotorDeCaza.regenSeg(tanque.yo) - tanque.yo.curaExtraSeg)
        val pocionesTanque = max(0.0, pierdeAbate - regenNatural * segPorAbate) / cura * abates
        // Lo que aguanta el tanque en cada pelea, como en el cálculo de uno solo (v1.247, [Aguante]): con lo que recupera solo, lo que le
        // curan y un trago cada 0,8 s bajo el 50 %; también la del Elite (triple de vida) si sale al menos una vez por hora (v1.186).
        // Antes se comparaba lo que le quitan en la pelea con su vida, sin pociones: una pelea larga salía mortal.
        val regen = MotorDeCaza.regenSeg(tanque.yo)
        val empiezaLlena = pocionesTanque <= 0.0
        var peor: Aguante.Resultado? = null
        for (i in ids.indices) {
            if (segTanque[i] <= 0) continue
            val elite = abates * pesos[i] / total * MotorDeCaza.PROB_ELITE >= 1.0
            val a = Aguante.pelea(tanque.yo.hpMax.toDouble(), dpsTanque[i], segTanque[i] * (if (elite) MotorDeCaza.VIDA_ELITE else 1.0), golpeTanque[i],
                regen, cura, Aguante.UMBRAL, empiezaLlena)
            if (peor == null || a.nivel > peor.nivel) peor = a
        }
        val calculado = when {
            peor?.nivel == Aguante.Nivel.CAE -> Riesgo.MORTAL
            peor?.nivel == Aguante.Nivel.JUSTO || pocionesTanque > 400 -> Riesgo.ARRIESGADO
            pocionesTanque > 0.5 -> Riesgo.POCIONES
            else -> Riesgo.SEGURO
        }
        // Lo medido manda (v1.247): donde el grupo ya cazó una hora o más sin morir, no sale «te puede matar».
        val sinMorir = (MotorDeCaza.correccion?.horasSinMorir(mapa) ?: 0.0) >= MemoriaDeMapas.HORAS_SIN_MORIR
        val riesgo = if (calculado == Riesgo.MORTAL && sinMorir) Riesgo.ARRIESGADO else calculado
        // Lo guardado por abate, como el del líder (su cálculo ya lo trae por hora).
        val guardadoAbate = if (lider.abatesHora > 0) lider.guardadoHora / lider.abatesHora else 0.0
        return Resultado(mapa, abates, expAbate.mapValues { it.value * abates }, zenyAbate * abates, riesgo, repartida, guardadoAbate * abates,
            ids.indices.associate { i -> ids[i] to abates * pesos[i] / total }, tanque.nombre, if (segPeleas > 0) brutoTanque / segPeleas else 0.0,
            pocionesTanque, peor == null || peor.nivel == Aguante.Nivel.AGUANTA || sinMorir, parteDelDano)
    }

    /**
     * La EXP por hora de cada uno con algunos cazando su zona en el mapa del grupo ([propia]: la de cada uno de ellos, sola) y los demás con quien
     * lo lleva ([rq], de [quedan]), como la reparte el juego (v1.228; guía «Jogar em grupo», «Rateio igual»): es elegible quien está vivo en el
     * mapa y el canal del abate, y los que cazan su zona están en los del líder. Lo que matan todos va a un fondo (lo del grupo del líder sin su
     * bono, con el de los que ayudan en el abate) que se divide entre todos, con el bono de todos. Antes al que farmea le quedaba la suya entera,
     * sin dividir ni bono, y lo del líder se dividía solo entre los suyos: con 4, la vista previa quedaba de 11 a 24 % abajo.
     *
     * [rq] null (v1.378): los del líder no matan nada ahí (o no se puede calcular); lo de los que cazan su zona se reparte igual, si [repartida].
     */
    fun expEnZonas(propia: Map<String, Double>, rq: Resultado?, quedan: List<String>, repartida: Boolean = rq?.repartida == true): Map<String, Double> {
        val delLider = rq?.expHora.orEmpty()
        if (!repartida) return propia + delLider
        val fondo = propia.values.sum() + delLider.values.sum() / (1 + bonoDe(quedan.size) / 100.0)
        val todos = propia.keys.toList() + quedan
        val parte = fondo / todos.size * (1 + bonoDe(todos.size) / 100.0)
        return todos.associateWith { parte }
    }

    /**
     * Lo que tiene que curar [quien] (el que apoya, con Curar en [nivelCurar]) cazando con [miembros] en [mapa] (v1.231): lo que le quitan al
     * tanque por segundo, lo que recupera solo y lo que le curan los demás (lo suyo, que [Buffs.deGrupo] ya le cuenta al tanque, se resta).
     * null si el grupo no caza ahí.
     */
    fun necesidadDeCura(mapa: String, miembros: List<Miembro>, quien: String, nivelCurar: Int, datos: DatosDelJuego, catalogo: Catalogo?,
                        calibracion: Double = 1.0, evitar: Set<Int> = emptySet()): NecesidadDeCura? {
        val r = rendimiento(mapa, miembros, datos, catalogo, false, calibracion, evitar) ?: return null
        val t = miembros.firstOrNull { it.nombre == r.tanque } ?: return null
        val suya = miembros.firstOrNull { it.nombre == quien && it !== t }?.let { Buffs.curaPorSegundo(it.yo, nivelCurar, it.spMax) * Buffs.PARTE_AL_TANQUE } ?: 0.0
        return NecesidadDeCura(mapa, t.nombre, r.danoTanqueSeg, max(0.0, MotorDeCaza.regenSeg(t.yo) - t.yo.curaExtraSeg), max(0.0, t.yo.curaExtraSeg - suya))
    }
}

/**
 * Lo que necesita curar el que apoya (v1.231; [CazaEnGrupo.necesidadDeCura]): las HP por segundo que le quitan a [tanque] en [mapa] cazando
 * con el grupo ([danoSeg]: los monstruos y los agresivos que se suman, en promedio con la búsqueda), lo que recupera solo ([regenSeg]) y lo
 * que le curan los demás ([otrasSeg]: Kyrie, el Curar de otros, la Canción de Kaahi…).
 */
data class NecesidadDeCura(val mapa: String, val tanque: String, val danoSeg: Double, val regenSeg: Double, val otrasSeg: Double) {
    /** Lo que le queda por curar al que apoya (HP/s). */
    val falta: Double get() = max(0.0, danoSeg - regenSeg - otrasSeg)
}

/** La ruta al 99 del grupo: cada uno con su clase, build y EXP; se elige el mapa donde el grupo avanza más. */
object RutaDeGrupo {
    /** [habilidades] y [spMax]: sus ataques (v1.186: la ruta del grupo calculaba a todos a golpe normal; la elección de mapa, no). */
    data class Integrante(val nombre: String, val yo: Luchador, val clase: String?, val build: Build?, val expAhora: Long = 0, val tanque: Boolean = false, val ataca: Boolean = true,
                          val habilidades: List<HabilidadOfensiva> = emptyList(), val spMax: Int = 0,
                          /** Trascendido (v1.188): su curva de EXP es la de la transclase. */
                          val trans: Boolean = false,
                          /** Su mochila y su zeny (v1.357): en cada mapa, con la munición que la app le pondría ahí ([CazaEnGrupo.Miembro.en]). */
                          val mochila: List<EnMochila>? = null, val zeny: Long? = null)
    data class Tramo(val niveles: Map<String, Pair<Int, Int>>, val mapa: String, val nombreMapa: String, val horas: Double, val expHora: Map<String, Double>, val repartida: Boolean)
    data class Ruta(val tramos: List<Tramo>, val horasAl99: Map<String, Double>, val horasTotal: Double, val notas: List<String>)

    fun planear(grupo: List<Integrante>, datos: DatosDelJuego, catalogo: Catalogo?, expRepartida: Boolean, calibracion: Double, hasta: Int = 99, maxPasos: Int = 400,
                /** Los monstruos que el bot no ataca (como en la elección de mapa). */
                evitar: Set<Int> = emptySet()): Ruta {
        if (grupo.size < 2) return Ruta(emptyList(), emptyMap(), 0.0, listOf("Para la ruta de grupo hacen falta al menos 2 personajes conectados."))
        if (datos.expBase.size < hasta) return Ruta(emptyList(), emptyMap(), 0.0, listOf("Sin la tabla de EXP de la wiki."))
        return MotorDeCaza.aparte { planearYa(grupo, datos, catalogo, expRepartida, calibracion, hasta, maxPasos, evitar) }
    }

    private fun planearYa(grupo: List<Integrante>, datos: DatosDelJuego, catalogo: Catalogo?, expRepartida: Boolean, calibracion: Double, hasta: Int, maxPasos: Int,
                          evitar: Set<Int>): Ruta {
        val notas = ArrayList<String>()
        // La curva de EXP de cada uno (v1.188: la de la transclase para los renacidos).
        val curvas = grupo.associate { it.nombre to datos.curvaDe(it.trans) }
        val nivel = grupo.associate { it.nombre to it.yo.nivel }.toMutableMap()
        val falta = grupo.associate { it.nombre to max(0.0, curvas.getValue(it.nombre).getOrElse(it.yo.nivel) { 0L } - it.expAhora.toDouble()) }.toMutableMap()
        val lu = grupo.associate { it.nombre to it.yo }.toMutableMap()
        // El SP de cada uno en su nivel (v1.186).
        val sp = grupo.associate { it.nombre to it.spMax }.toMutableMap()
        val llego = HashMap<String, Double>()
        val tramos = ArrayList<Tramo>()
        var t = 0.0
        var mapaElegido: String? = null
        var nivelesAlElegir = emptyMap<String, Int>()
        var pasos = 0
        while (pasos++ < maxPasos && grupo.any { nivel[it.nombre]!! < hasta }) {
            val activos = grupo.filter { nivel[it.nombre]!! < hasta }
            // Elegir mapa de nuevo cuando alguien subió 3 niveles desde la última vez.
            val reelegir = mapaElegido == null || activos.any { (nivel[it.nombre]!! - (nivelesAlElegir[it.nombre] ?: 0)) >= 3 }
            val miembros = grupo.map { CazaEnGrupo.Miembro(it.nombre, lu[it.nombre]!!, it.tanque, it.ataca, it.habilidades, sp[it.nombre] ?: it.spMax,
                mochila = it.mochila, zeny = it.zeny) }
            var res: CazaEnGrupo.Resultado? = null
            if (reelegir) {
                val minimo = activos.minOf { nivel[it.nombre]!! }
                val elMenor = grupo.minOf { nivel[it.nombre]!! }
                // Solo mapas que el de menor nivel ya puede abrir (si no, él no entra).
                val candidatos = (PlanificadorDeRuta.mapasPara(minimo, datos, catalogo) + PlanificadorDeRuta.mapasPara(activos.maxOf { nivel[it.nombre]!! }, datos, catalogo)).distinct()
                    .filter { m -> (catalogo?.mapa(m)?.nivelQueAbre ?: datos.mapas[m]?.abre ?: 1) <= elMenor }
                // Lo que más niveles por hora da al grupo (suma de lo que avanza cada uno en su nivel).
                val todos = candidatos.mapNotNull { CazaEnGrupo.rendimiento(it, miembros, datos, catalogo, expRepartida, calibracion, evitar) }
                val avance = { r: CazaEnGrupo.Resultado -> activos.sumOf { a -> (r.expHora[a.nombre] ?: 0.0) / max(1.0, curvas.getValue(a.nombre).getOrElse(nivel[a.nombre]!!) { 1L }.toDouble()) } }
                res = todos.filter { it.riesgo.orden <= Riesgo.POCIONES.orden }.maxByOrNull(avance)
                    ?: todos.filter { it.riesgo == Riesgo.ARRIESGADO }.maxByOrNull(avance)?.also {
                        if (notas.none { n -> n.startsWith("Desde") }) notas += "Desde los niveles ${activos.joinToString { "${it.nombre} ${nivel[it.nombre]}" }} no hay mapa seguro para el grupo: usa el menos riesgoso (mejoren la armadura)."
                    }
                mapaElegido = res?.mapa; nivelesAlElegir = HashMap(nivel)
            } else res = mapaElegido?.let { CazaEnGrupo.rendimiento(it, miembros, datos, catalogo, expRepartida, calibracion, evitar) }
            if (res == null) { notas += "Con los niveles ${activos.joinToString { "${it.nombre} ${nivel[it.nombre]}" }} no encontré un mapa seguro para el grupo; la ruta se corta aquí."; break }
            // Quien no gana EXP (solo apoya y la EXP no se reparte) no avanza nunca: la ruta se corta con aviso.
            if (activos.all { (res.expHora[it.nombre] ?: 0.0) < 1e-3 }) {
                notas += "${activos.joinToString { it.nombre }} no gana EXP aquí (solo apoya y la EXP no se reparte): con EXP repartida sí avanza."
                break
            }
            // Avanzar hasta que el próximo suba de nivel.
            val dt = activos.minOf { a -> falta[a.nombre]!! / max(1e-6, res.expHora[a.nombre] ?: 0.0) }.coerceAtLeast(1e-4)
            val antes = HashMap(nivel)
            for (a in activos) {
                var f = falta[a.nombre]!! - (res.expHora[a.nombre] ?: 0.0) * dt
                while (f <= 1e-6 && nivel[a.nombre]!! < hasta) {
                    nivel[a.nombre] = nivel[a.nombre]!! + 1
                    f += curvas.getValue(a.nombre).getOrElse(nivel[a.nombre]!!) { 0L }.toDouble()
                }
                falta[a.nombre] = max(0.0, f)
                if (nivel[a.nombre]!! >= hasta && a.nombre !in llego) llego[a.nombre] = t + dt
                if (nivel[a.nombre] != antes[a.nombre]) {
                    val atr = PlanificadorDeRuta.atributosEn(a.yo.atributos, a.yo.nivel, nivel[a.nombre]!!, a.build, datos)
                    lu[a.nombre] = Proyeccion.subir(lu[a.nombre]!!, a.clase, nivel[a.nombre]!!, atr)
                    sp[a.nombre] = SpDeClase.proyectar(a.clase, a.spMax, a.yo.nivel, a.yo.atributos.int, nivel[a.nombre]!!, atr.int)
                }
            }
            t += dt
            val previo = tramos.lastOrNull()
            if (previo != null && previo.mapa == res.mapa)
                tramos[tramos.size - 1] = previo.copy(niveles = previo.niveles.mapValues { (n, d) -> d.first to nivel[n]!! }, horas = previo.horas + dt, expHora = res.expHora)
            else tramos += Tramo(grupo.associate { it.nombre to (antes[it.nombre]!! to nivel[it.nombre]!!) }, res.mapa, datos.mapas[res.mapa]?.nombre ?: res.mapa, dt, res.expHora, res.repartida)
        }
        if (tramos.any { !it.repartida } && expRepartida) notas += "Cuando la diferencia de nivel pasa de 15, el juego no deja repartir la EXP en partes iguales: se reparte según el daño."
        notas += "Supone sus clases de ahora y sin compras de equipo; se recalcula con sus datos reales."
        return Ruta(tramos, llego, t, notas)
    }
}
