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

    /** Mapas que vale la pena mirar en [nivel]: abiertos y con monstruos de nivel razonable. */
    fun mapasPara(nivel: Int, datos: DatosDelJuego, catalogo: Catalogo?): List<String> =
        datos.mapas.filter { (id, m) ->
            val abre = catalogo?.mapa(id)?.nivelQueAbre ?: m.abre ?: 1
            val niveles = m.spawn.mapNotNull { datos.monstruos[it.first]?.takeIf { x -> !x.jefe }?.nivel }
            abre <= nivel && niveles.isNotEmpty() && niveles.average() in (nivel - 45.0)..(nivel + 20.0)
        }.keys.toList()

    fun planear(
        yo: Luchador, clase: String?, genero: String?, equipado: List<EnMochila>, zeny: Long, reserva: Long,
        datos: DatosDelJuego, catalogo: Catalogo?, build: Build?, calibracion: Double, pocion: Pocion,
        expAhora: Long = 0, paso: Int = 3, hasta: Int = 99, topeHorasCompra: Double = 10.0,
        evaluarCompras: Boolean = true,
    ): Ruta {
        val tramos = ArrayList<Tramo>()
        val notas = ArrayList<String>()
        var eq = equipado
        var lu = yo
        var z = zeny.toDouble()
        var horasTotal = 0.0
        var nivel = yo.nivel
        var ultimaCompra = -100
        if (datos.expBase.size < hasta) notas += "Sin la tabla de EXP de la wiki: los tiempos no se pueden calcular."
        while (nivel < hasta && datos.expBase.size >= hasta) {
            val fin = min(hasta, nivel + paso)
            val atr = atributosEn(yo.atributos, yo.nivel, nivel, build, datos)
            val proy = Proyeccion.subir(lu.copy(nivel = lu.nivel), clase, nivel, atr).let { if (nivel == yo.nivel) lu else it }
            val compras = ArrayList<String>()
            var actual = proy
            // Equipo: cada 10 niveles, la mejor compra que ya alcanza y se paga rápido.
            if (evaluarCompras && nivel - ultimaCompra >= 10) {
                val mapas = mapasPara(nivel, datos, catalogo).mapNotNull { MotorDeCaza.rendimiento(it, actual, datos, catalogo, emptySet(), pocion, calibracion) }
                    .filter { it.riesgo.orden <= Riesgo.POCIONES.orden }.sortedByDescending { it.expHora }.take(6).map { it.mapa }
                val rec = AsesorDeEquipo.recomendar(actual, eq, datos, catalogo, clase, genero, z.toLong(), reserva, mapas, pocion = pocion,
                    calibracion = calibracion, topeHoras = topeHorasCompra, valor = { it.expHora })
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
            val todos = mapasPara(nivel, datos, catalogo).mapNotNull { MotorDeCaza.rendimiento(it, actual, datos, catalogo, emptySet(), pocion, calibracion) }
            val mejor = todos.filter { it.riesgo.orden <= Riesgo.POCIONES.orden }.maxByOrNull { it.expHora }
                ?: todos.filter { it.riesgo == Riesgo.ARRIESGADO }.maxByOrNull { it.expHora }?.also {
                    if (notas.none { n -> n.startsWith("Desde el nivel") }) notas += "Desde el nivel $nivel no hay mapa seguro con tu equipo: la ruta usa el menos riesgoso (mejora la armadura)."
                }
            if (mejor == null || mejor.expHora <= 0) { notas += "Nivel $nivel: ningún mapa sin riesgo de muerte con tu equipo; la ruta se corta aquí."; break }
            var exp = (nivel until fin).sumOf { datos.expBase.getOrElse(it) { 0L } }.toDouble()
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
        return Ruta(tramos, horasTotal, z.toLong(), notas)
    }
}
