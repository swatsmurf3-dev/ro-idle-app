package roidle.app

import roidle.nucleo.EditarConfig
import roidle.nucleo.PlanDeFarmeo

/**
 * «Farmear el equipo» (v1.223): la salida que lleva el servicio de caza y lo que leen el autopiloto (quién caza solo, para lo que valen
 * sus runas de defensa) y la config de cada acompañante (su «No grupo»: «Farmar por conta própria» o «Seguir o líder»).
 */
object FarmeoDeEquipo {
    /** Los topes por día que se pueden elegir, en minutos. */
    val MINUTOS = listOf(30, 60, 120, 240)

    /** La salida de ahora (null = ninguna). */
    @Volatile var salida: PlanDeFarmeo.Salida? = null
    /** El líder ya llegó al mapa de la salida: hasta entonces todos siguen al líder. */
    @Volatile var enElMapa = false
    /** Los de la salida que usan lo que sube el botín al llegar (v1.232; [roidle.nucleo.BonoDeDrop.quienes]): los que pegan, en minúsculas. */
    @Volatile var usanBonoDeDrop: Set<String> = emptySet()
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
     * Lo que se lleva de una salida para su informe (v1.226): a qué mapa y desde cuándo, cómo estaba cada uno al salir
     * ([PlanDeFarmeo.Foto]), la EXP por hora del grupo antes de salir, las piezas que buscó (las de todas sus elecciones en ese mapa) y el
     * tiempo en el mapa. La EXP de cada uno se suma en cada vuelta: la que cuenta el juego vuelve a 0 al reconectar, y la resta del final
     * perdía lo de antes.
     */
    class Seguimiento(val mapa: String, private val desde: Long, private val antes: List<PlanDeFarmeo.Foto>, private val expHoraAntes: Double?) {
        private val buscadas = ArrayList<PlanDeFarmeo.Pieza>()
        private val exp = HashMap<String, Double>()
        private val ultima = HashMap<String, Double>()
        /** El tiempo en el mapa de la salida (el mismo que cuenta para el tope del día). */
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

    /** Los que la app pasó a «Farmar»: vuelven a «Seguir» aunque se apague el modo. */
    private val porRestaurar: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    private fun clave(nombre: String) = nombre.trim().lowercase()

    /** Farmea su zona ahora: le pegan solo a él (para lo que valen sus runas de defensa). */
    fun cazaSolo(nombre: String): Boolean = enElMapa && PlanDeFarmeo.modoDe(nombre, salida, true) == EditarConfig.FARMAR

    /**
     * Lo que va en «No grupo» del bot de [nombre]: «farmar» si farmea en la salida y el líder ya llegó; «seguir» con el modo encendido
     * ([activo]) o si la app lo había pasado a «Farmar». Null = no se toca (lo que hayas puesto tú en el juego se respeta).
     */
    fun modoDe(nombre: String, activo: Boolean): String? {
        val m = PlanDeFarmeo.modoDe(nombre, salida, enElMapa)
        if (m == EditarConfig.FARMAR) { porRestaurar += clave(nombre); return m }
        return if (activo || clave(nombre) in porRestaurar) m else null
    }

    /** Ya quedó en «Seguir»: deja de vigilarlo. */
    fun restaurado(nombre: String) { porRestaurar -= clave(nombre) }

    /**
     * Lo que ignora el bot de [nombre] mientras farmea su zona (v1.228): todo el mapa menos los monstruos que sueltan sus piezas
     * ([PlanDeFarmeo.ignorarDe]). Null si ahora no farmea (lo de siempre).
     */
    fun filtroDe(nombre: String): List<Int>? = if (cazaSolo(nombre)) PlanDeFarmeo.ignorarDe(nombre, salida) else null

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

    /** «30 min», «1 h», «2 h»… */
    fun textoMinutos(m: Int): String = if (m < 60) "$m min" else "${m / 60} h"
}
