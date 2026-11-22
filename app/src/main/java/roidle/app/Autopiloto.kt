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
 * Con [Modo.AUTO] lo hace solo, con los límites (reserva de zeny, horas para pagarse); con
 * [Modo.CONFIRMAR] deja cada acción lista con su botón «Hazlo».
 */
object Autopiloto {
    enum class Modo(val texto: String) { APAGADO("apagado"), CONFIRMAR("me pregunta (Hazlo)"), AUTO("automático") }

    @Volatile var modo = Modo.AUTO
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
        class Mapa(val mapa: String, val explorar: Boolean, texto: String) : Accion("m:$mapa", texto)
        class Comprar(val rec: AsesorDeEquipo.Recomendacion) : Accion("c:${rec.objeto.id}", rec.razon)
        class Farmear(val rec: AsesorDeEquipo.Recomendacion) : Accion("f:${rec.objeto.id}", rec.razon)
    }

    // Lo último calculado (lo lee la pantalla).
    @Volatile var riesgo: SimuladorDeRiesgo.Eleccion? = null
    @Volatile var riesgoMapa: String = ""
    @Volatile var decisionMapa: EleccionDeMapa.Decision? = null
    @Volatile var recomendaciones: List<AsesorDeEquipo.Recomendacion> = emptyList()
    @Volatile var ruta: PlanificadorDeRuta.Ruta? = null
    @Volatile var acciones: List<Accion> = emptyList()
    @Volatile var calculadoEn = 0L
    @Volatile var calculando = false
    @Volatile var ultimoError = ""
    /** Desde cuándo se explora un mapa (se le da 15 min antes de volver a decidir). */
    @Volatile var explorandoDesde = 0L
    @Volatile var ultimoCambioDeMapa = 0L

    private val hilo = Executors.newSingleThreadExecutor()

    fun alCanal(mapa: String, jugadores: Int) { synchronized(jugadoresPorMapa) { jugadoresPorMapa[mapa] = jugadores } }
    fun jugadores(mapa: String): Int = synchronized(jugadoresPorMapa) { jugadoresPorMapa[mapa] } ?: Registro.catalogo?.jugadores?.get(mapa) ?: 0

    /** Una medida de 5 min (la llama Registro.medir): abates reales contra los calculados sin calibrar. */
    fun medir(mapa: String, abatesReales: Double, abatesCalculadosSinCalibrar: Double, minutos: Double) {
        memoria.medir(mapa, abatesReales, abatesCalculadosSinCalibrar, jugadores(mapa), minutos)
        alGuardarMemoria?.invoke()
    }

    fun murio(mapa: String) { memoria.murio(mapa); alGuardarMemoria?.invoke() }

    @Volatile var alGuardarMemoria: (() -> Unit)? = null

    /** A dónde volver tras morir en [mapa]: si ahí se muere seguido, al mejor mapa seguro calculado. */
    fun destinoTrasMorir(mapa: String): String? {
        val d = memoria.de(mapa) ?: return null
        val simulado = if (riesgoMapa == mapa) riesgo?.mejor?.muertesPorHora ?: 0.0 else 0.0
        val porHora = memoria.muertesPorHora(mapa, simulado)
        if (d.muertes < 2 || porHora < 0.05) return null
        return decisionMapa?.opciones?.filter { it.mapa != mapa }?.maxByOrNull { it.esperado }?.mapa
    }

    /** Pociones que se pueden usar: las que vende la tienda de pociones y las que trae la mochila. */
    private fun pocionesPosibles(): List<Pocion> {
        val d = Registro.datos
        val ids = (Registro.tiendaDelMandado()?.items?.keys.orEmpty().filter { it in Pociones.CURA && it < 9_000_000 } +
            Registro.mochila.map { it.itemId }.filter { it in Pociones.CURA }).distinct()
        return ids.map { Pociones.de(listOf(it), d) }.ifEmpty { listOf(Registro.pocion()) }
    }

    /** Calcula todo en su hilo; [listo] corre después (en ese mismo hilo). */
    fun calcular(listo: () -> Unit = {}) {
        if (calculando) return
        calculando = true
        hilo.execute {
            try { calcularYa() } catch (e: Exception) {
                ultimoError = "${e.javaClass.simpleName} · ${e.message}"
                Registro.anotar("Autopiloto: no pude calcular ($ultimoError).")
            } finally { calculando = false; calculadoEn = System.currentTimeMillis(); Registro.avisarPantalla() }
            try { listo() } catch (e: Exception) { Registro.anotar("Autopiloto: ${e.message}") }
        }
    }

    private fun calcularYa() {
        val d = Registro.datos
        val yo = Registro.luchador() ?: run { ultimoError = "faltan tus números (nivel, atributos o HP)"; return }
        val cat = Registro.catalogo
        val mapa = Registro.mapaActual
        val cfg = Registro.config
        val evitar = cfg?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() } ?: emptySet()
        val cal = Registro.calibracion
        val clase = Registro.clase?.let { roidle.nucleo.SeguirBuild.CLASES[it] }
        val zeny = Registro.parametro("Zeny") ?: 0
        val nuevas = ArrayList<Accion>()

        // 1) Riesgo y pociones en el mapa actual.
        if (mapa.isNotBlank() && d.mapas.containsKey(mapa)) {
            val e = SimuladorDeRiesgo.elegir(mapa, yo, d, cat, evitar, pocionesPosibles(), calibracion = cal, horas = 12.0, habilidades = Registro.habilidades(), spMax = Registro.spMax())
            riesgo = e; riesgoMapa = mapa
            val (actuales, umbralActual) = cfg?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp") } ?: (emptyList<Int>() to 50)
            if (e != null && (kotlin.math.abs(e.mejor.umbral - umbralActual) >= 10 || actuales.firstOrNull() != e.mejor.pocion.id))
                nuevas += Accion.Pociones(e.mejor.pocion, e.mejor.umbral, "Pociones: ${e.razon} (ahora: al $umbralActual%)")
        }

        // 2) Mapa: lo calculado × lo aprendido, con la gente de cada mapa y su riesgo simulado.
        val pocion = Registro.pocion()
        val candidatos = PlanificadorDeRuta.mapasPara(yo.nivel, d, cat)
        val rends = candidatos.mapNotNull { MotorDeCaza.rendimiento(it, yo, d, cat, emptySet(), pocion, cal, null, Registro.habilidades(), Registro.spMax()) }
            .filter { it.riesgo.orden <= Riesgo.POCIONES.orden }.sortedByDescending { it.zenyHora + it.expHora * 0.1 }.take(12)
        val opciones = rends.map { r ->
            val sim = SimuladorDeRiesgo.simular(r.mapa, yo, d, cat, emptySet(), pocion, 50, horas = 6.0)?.muertesPorHora ?: 0.0
            EleccionDeMapa.Opcion(r.mapa, r.zenyHora + r.expHora * 0.1, memoria.creencia(r.mapa, jugadores(r.mapa), cal), jugadores(r.mapa), memoria.muertesPorHora(r.mapa, sim))
        }
        val dm = EleccionDeMapa.decidir(opciones, mapa.ifBlank { null })
        decisionMapa = dm
        val enPiloto = Registro.piloto.activo
        val explorandoTodavia = explorandoDesde > 0 && System.currentTimeMillis() - explorandoDesde < 15 * 60_000
        // En grupo como miembro, el mapa lo decide el líder.
        if (dm != null && dm.mapa != mapa && !enPiloto && !explorandoTodavia && !Registro.grupoMiembro)
            nuevas += Accion.Mapa(dm.mapa, dm.explorar, "Mapa: ${d.mapas[dm.mapa]?.nombre ?: dm.mapa} — ${dm.razon}")

        // 3) Equipo: probado en tus mejores mapas de hoy.
        val mejoresMapas = rends.take(6).map { it.mapa }.ifEmpty { listOfNotNull(mapa.ifBlank { null }) }
        val recs = AsesorDeEquipo.recomendar(yo, Registro.mochila, d, cat, clase, null, zeny, reserva, mejoresMapas, evitar, pocion, cal, topeHoras, descartadas)
        recomendaciones = recs
        recs.firstOrNull { it.tienda != null && it.alcanza && it.automatica }?.let { nuevas += Accion.Comprar(it) }
        recs.firstOrNull { it.tienda == null && (it.horasRetorno ?: 99.0) <= topeHoras * 2 }?.let { nuevas += Accion.Farmear(it) }

        // 4) La ruta al 99 (cada vez, con tus números de hoy).
        ruta = PlanificadorDeRuta.planear(yo, clase, null, Registro.mochila, zeny, reserva, d, cat, build, cal, pocion,
            expAhora = Registro.parametro("EXP base") ?: 0, topeHorasCompra = topeHoras)
        acciones = nuevas
    }

    /** Lo que se hace con una acción (en el hilo de la sesión). */
    fun hacer(a: Accion, s: roidle.nucleo.Sesion) {
        val d = Registro.datos
        when (a) {
            is Accion.Pociones -> {
                val cfg = Registro.config ?: return
                val (act, _) = roidle.nucleo.EditarConfig.pocionesDe(cfg, "pocoesHp")
                Registro.anotar("Autopiloto: ${a.texto}.")
                s.guardarConfig(roidle.nucleo.EditarConfig.pociones(cfg, "pocoesHp", (listOf(a.pocion.id) + act).distinct(), a.umbral))
            }
            is Accion.Mapa -> {
                if (a.explorar) explorandoDesde = System.currentTimeMillis() else explorandoDesde = 0
                ultimoCambioDeMapa = System.currentTimeMillis()
                Registro.anotar("Autopiloto: ${a.texto}.")
                val estrategia = Registro.luchador()?.let { yo -> MotorDeCaza.rendimiento(a.mapa, yo, d, Registro.catalogo, emptySet(), Registro.pocion(), Registro.calibracion, null, Registro.habilidades(), Registro.spMax())?.estrategia }
                s.viajarYCazar(a.mapa, Registro.configPara(Registro.config, null, estrategia))
            }
            is Accion.Comprar -> {
                val r = a.rec
                val t = r.tienda ?: return
                Registro.anotar("Autopiloto: compro ${r.objeto.nombre} — ${r.razon}.")
                val m = Registro.planDeTienda(extra = Triple(t, r.objeto.id, r.objeto.equipo!!.donde), gastoExtra = r.precio.toLong())
                if (m == null) { Registro.anotar("Autopiloto: no pude armar el viaje a ${t.nombre}."); return }
                s.irDeCompras(m)
            }
            is Accion.Farmear -> {
                val r = a.rec
                val mapa = r.mapaDrop ?: return
                Registro.objetoBuscado = r.objeto.id
                Registro.anotar("Autopiloto: voy a farmear ${r.objeto.nombre} en ${d.mapas[mapa]?.nombre ?: mapa}.")
                s.viajarYCazar(mapa, null)
            }
        }
        acciones = acciones.filter { it.clave != a.clave }
        Registro.avisarPantalla()
    }

    /** Qué hace solo en modo automático: una acción a la vez, con pausas para no ir y venir. */
    fun automatico(s: roidle.nucleo.Sesion) {
        if (modo != Modo.AUTO || s.enMandado) return
        val ahora = System.currentTimeMillis()
        val a = acciones.firstOrNull { it is Accion.Pociones }
            ?: acciones.firstOrNull { it is Accion.Comprar }
            ?: acciones.firstOrNull { it is Accion.Mapa && ahora - ultimoCambioDeMapa > 30 * 60_000 }
            ?: return
        hacer(a, s)
    }

    fun texto(r: PlanificadorDeRuta.Ruta?): String {
        r ?: return "Calculando la ruta…"
        if (r.tramos.isEmpty()) return r.notas.joinToString(" ")
        val h = r.horasTotal
        return "Al 99: ~${if (h >= 48) "%.0f h (%.1f días de caza)".format(h, h / 24) else "%.0f h".format(h)} con tu clase actual"
    }
}
