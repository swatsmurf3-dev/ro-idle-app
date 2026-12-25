package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * El equipo según el mapa (v1.236; PLAN 8.7). La build y su revisión eligen lo que rinde más en general (con pesos medidos en el mapa
 * de ese momento); pero una pieza que tiene en la mochila puede rendir más en un mapa: el Escudo con la Carta Sapo de Thara donde casi
 * todo es humanoide, la Cota con la Carta Pupa donde pegan fuerte. Aquí se prueba con el motor, en el mapa donde caza, cada pieza de la
 * mochila que se puede poner (con su refino, sus cartas y sus runas; [Proyeccion.conPiezaPropia]) en lugar de lo que lleva en esa ranura,
 * y se elige la que:
 * - sube la EXP por hora un [MINIMO_PCT] % o más sin subir el riesgo; o
 * - para quien recibe los golpes (el tanque o el que caza solo), baja el riesgo, o gasta al menos un 15 % menos de pociones, sin que la
 *   EXP por hora baje más de medio por ciento.
 * Lo elegido se recuerda por personaje y mapa ([Memoria]): mientras caza en ese mapa, la revisión de la build no se la quita (el servicio
 * se lo dice a [DeLaMochila] con [Memoria.fijas]); en otro mapa vuelve lo de la build. Lo que se guarda para un mapa no se vende ni va al
 * armazém mientras quepa en el peso ([Memoria.guardar]). Sin armas (las elige el cálculo de armas) ni munición; el que solo apoya no se
 * simula (el motor no mide sus curas).
 */
object EquipoDelMapa {
    /** Lo que tiene que subir la EXP por hora para cambiar una pieza por la del mapa (la cuenta del motor tiene redondeos). */
    const val MINIMO_PCT = 3.0

    /** Lo que tienen que bajar las pociones por hora, para quien recibe los golpes. */
    const val MENOS_POCIONES_PCT = 15.0

    /** Una ranura no se vuelve a cambiar en el mismo mapa antes de esto: la proyección y los números del servidor pueden no coincidir. */
    const val PAUSA_MS = 30 * 60_000L

    /** Lo que se recuerda una pieza elegida para un mapa sin volver a usarla. */
    const val DIAS = 7

    /** Lo que pueden pesar, juntas, las piezas que se guardan para los mapas (% del peso máximo). */
    const val PARTE_DEL_PESO = 10

    /** Una pieza de la mochila que en [mapa] rinde más que lo que ocupa su lugar ([salen]). [donde]: la ranura donde se pone. */
    data class Eleccion(
        val pieza: EnMochila, val donde: Int, val mapa: String, val salen: List<EnMochila>,
        val antes: Rendimiento, val despues: Rendimiento,
    ) {
        val expPct: Double get() = if (antes.expHora > 0) 100 * (despues.expHora / antes.expHora - 1) else 0.0
        val pocionesPct: Double get() = if (antes.pocionesHora > 0) 100 * (despues.pocionesHora / antes.pocionesHora - 1) else 0.0

        /** «Escudo [1] con la Carta Sapo de Thara en lugar de Escudo: +4,0 % de EXP por hora y 20 % menos pociones». */
        fun texto(datos: DatosDelJuego): String {
            val partes = ArrayList<String>()
            if (despues.riesgo.orden < antes.riesgo.orden) partes += "riesgo ${antes.riesgo.texto} → ${despues.riesgo.texto}"
            if (kotlin.math.abs(expPct) >= 0.05) partes += "${if (expPct >= 0) "+" else ""}${Despensa.horasEnTexto(expPct)} % de EXP por hora"
            if (pocionesPct <= -1) partes += "${Despensa.horasEnTexto(-pocionesPct)} % menos pociones"
            val sale = salen.joinToString(" y ") { nombre(it, datos) }.ifBlank { "nada (ranura vacía)" }
            return "${nombre(pieza, datos)} en lugar de $sale" + (if (partes.isEmpty()) "" else ": " + partes.joinToString(", "))
        }
    }

    /** «Escudo [1] +4 con la Carta Sapo de Thara». */
    fun nombre(o: EnMochila, datos: DatosDelJuego): String {
        val base = EquipoDeBuild.nombreConRanuras(datos.objeto(o.itemId), o.itemId) + (if (o.refino > 0) " +${o.refino}" else "")
        val cartas = o.cartasPuestas.mapNotNull { datos.objeto(it)?.nombre }
        return if (cartas.isEmpty()) base else "$base con la ${cartas.joinToString(" y la ")}"
    }

    /** Cuántas piezas de la mochila se prueban como mucho en cada vuelta (cada una es una cuenta del motor por mapa). */
    const val MAXIMO_CANDIDATAS = 10

    /**
     * Las piezas de la mochila que se pueden probar: sin poner, sanas, una por cantidad, de las ranuras de siempre (sin armas, munición ni
     * visuales), que su clase y su nivel pueden usar. Como mucho [MAXIMO_CANDIDATAS]: primero las que tienen cartas y después las que más
     * valen (con su refino, sus runas y sus cartas). [solo] (v1.356): con «Solo la build», las piezas de su build ([EquipoDeBuild.deAhoraEnAdelante]);
     * null = todas.
     */
    fun candidatas(mochila: List<EnMochila>, datos: DatosDelJuego, clase: String?, nivel: Int, solo: Set<Int>? = null): List<EnMochila> =
        mochila.filter { o ->
            if (o.equipado || o.danada || o.cantidad != 1 || solo != null && o.itemId !in solo) return@filter false
            val e = datos.objeto(o.itemId)?.equipo ?: return@filter false
            e.grupo == "Armor" && e.donde != 0 && e.donde and 0x3FF.inv() == 0 && e.donde and 2 == 0 && e.donde != Municion.RANURA &&
                e.nivelMinimo <= nivel && DirectorDeEquipo.claseValida(e, clase, nivel)
        }.sortedWith(compareBy<EnMochila>({ if (it.cartasPuestas.isEmpty()) 1 else 0 },
            { -(EquipoDeBuild.valorDe(it, datos) + it.cartasPuestas.sumOf { c -> EquipoDeBuild.valorDeCarta(datos.objeto(c)) }) }))
            .take(MAXIMO_CANDIDATAS)

    /** Las ranuras donde probar una pieza que va en [donde]: las dos de un accesorio, o la suya. */
    private fun ranuras(donde: Int): List<Int> = if (donde == 136) listOf(8, 128) else listOf(donde)

    /**
     * La mejor pieza de [candidatas] para [mapa] con lo que lleva puesto ([mochila]), o null. [bloqueadas]: las ranuras que no se tocan
     * ahora (las que cambió hace poco en este mapa, [Memoria.enPausa]). [recibeGolpes]: el tanque, o el que caza solo.
     */
    fun elegir(
        yo: Luchador, mochila: List<EnMochila>, datos: DatosDelJuego, catalogo: Catalogo?, mapa: String, evitar: Set<Int>, pocion: Pocion,
        calibracion: Double, habilidades: List<HabilidadOfensiva>?, spMax: Int, recibeGolpes: Boolean, candidatas: List<EnMochila>,
        bloqueadas: Int = 0,
    ): Eleccion? {
        if (candidatas.isEmpty() || mapa !in datos.mapas) return null
        val antes = MotorDeCaza.rendimiento(mapa, yo, datos, catalogo, evitar, pocion, calibracion, null, habilidades, spMax) ?: return null
        val puestas = mochila.filter { it.equipado }
        val opciones = ArrayList<Eleccion>()
        for (p in candidatas) {
            val e = datos.objeto(p.itemId)?.equipo ?: continue
            for (r in ranuras(e.donde)) {
                if (r and bloqueadas != 0) continue
                val salen = Proyeccion.quita(puestas, r).let { if (r == 136) it.take(1) else it }
                // Lo mismo que ya lleva (otra copia igual, sin nada distinto) no se prueba.
                if (salen.any { it.itemId == p.itemId && it.refino == p.refino && it.cartasPuestas == p.cartasPuestas && it.runas == p.runas }) continue
                val l = Proyeccion.conPiezaPropia(yo, mochila, p, datos, r, spMax) ?: continue
                val despues = MotorDeCaza.rendimiento(mapa, l, datos, catalogo, evitar, pocion, calibracion, null, habilidades, spMax) ?: continue
                if (despues.riesgo.orden > antes.riesgo.orden) continue
                val masExp = despues.expHora >= antes.expHora * (1 + MINIMO_PCT / 100) && despues.expHora > antes.expHora + 0.5
                val protege = recibeGolpes && despues.expHora >= antes.expHora * 0.995 && (despues.riesgo.orden < antes.riesgo.orden ||
                    (antes.pocionesHora - despues.pocionesHora >= 1.0 && despues.pocionesHora <= antes.pocionesHora * (1 - MENOS_POCIONES_PCT / 100)))
                if (masExp || protege) opciones += Eleccion(p, r, mapa, salen, antes, despues)
            }
        }
        // Primero lo que baja el riesgo; después, la que más EXP por hora da; con lo mismo, la que gasta menos pociones.
        return opciones.minWithOrNull(compareBy<Eleccion>({ it.despues.riesgo.orden }, { -it.despues.expHora }, { it.despues.pocionesHora }))
    }

    /**
     * Lo elegido para cada mapa, por personaje (v1.236): para no quitárselo mientras caza ahí ([fijas]), no volver a cambiar la misma ranura
     * enseguida ([enPausa]) y no venderlo ni llevarlo al armazém ([guardar]). Se guarda con el historial de combate ([aTexto]/[cargar]).
     */
    class Memoria {
        /**
         * [itemId] en la ranura [donde] para [personaje] en [mapa], en lugar de [sale] (0: ranura vacía), con [expPct] de EXP por hora de
         * más. [elegida]: cuándo se la puso por el mapa (0 = se guarda para cuando cace ahí); [usada]: la última vez que se la vio puesta en
         * ese mapa (o se eligió).
         */
        data class Uso(val personaje: String, val mapa: String, val itemId: Int, val donde: Int, val sale: Int, val expPct: Double,
                       val elegida: Long, val usada: Long)

        private val usos = ArrayList<Uso>()

        /** Sube con cada cambio (para saber cuándo guardar). */
        @Volatile var version = 0
            private set

        private fun quien(p: String) = p.trim().lowercase()
        private fun mapaDe(m: String) = m.substringBefore('@').removeSuffix(".gat")

        /**
         * Anota [e] para [personaje]: [puesta] true si se la pone ahora (cuenta para la pausa de esa ranura); false si solo se guarda para
         * cuando cace en ese mapa. Reemplaza lo anotado antes en esa ranura de ese mapa.
         */
        @Synchronized fun anotar(personaje: String, e: Eleccion, ahora: Long, puesta: Boolean) {
            val p = quien(personaje); val m = mapaDe(e.mapa)
            val previa = usos.firstOrNull { it.personaje == p && it.mapa == m && it.itemId == e.pieza.itemId && it.donde == e.donde }
            // Lo mismo que ya estaba guardado para ese mapa: se renueva (como mucho una vez por minuto) sin perder cuándo se la puso ahí.
            if (!puesta && previa != null) {
                if (ahora - previa.usada < 60_000L) return
                usos[usos.indexOf(previa)] = previa.copy(expPct = e.expPct, usada = ahora)
                version++
                return
            }
            usos.removeAll { it.personaje == p && it.mapa == m && it.donde and e.donde != 0 }
            usos += Uso(p, m, e.pieza.itemId, e.donde, e.salen.firstOrNull()?.itemId ?: 0, e.expPct, if (puesta) ahora else 0L, ahora)
            olvidar(ahora)
            version++
        }

        /** Marca como usado lo anotado para [mapa] que [personaje] lleva puesto ([mochila]). true si cambió algo. */
        @Synchronized fun usar(personaje: String, mapa: String, mochila: List<EnMochila>, ahora: Long): Boolean {
            val p = quien(personaje); val m = mapaDe(mapa)
            var cambio = false
            for (i in usos.indices) {
                val u = usos[i]
                if (u.personaje != p || u.mapa != m || ahora - u.usada < 60_000L) continue
                if (mochila.any { it.equipado && it.itemId == u.itemId && it.puesto.toInt() and u.donde != 0 }) { usos[i] = u.copy(usada = ahora); cambio = true }
            }
            if (cambio) version++
            return cambio
        }

        /** Las ranuras (máscara) que [personaje] lleva fijas en [mapa]: las de lo anotado para ese mapa que tiene puesto ahí. */
        @Synchronized fun fijas(personaje: String, mapa: String, mochila: List<EnMochila>): Int {
            val p = quien(personaje); val m = mapaDe(mapa)
            return usos.filter { it.personaje == p && it.mapa == m }.fold(0) { acc, u ->
                val puesta = mochila.firstOrNull { it.equipado && it.itemId == u.itemId && it.puesto.toInt() and u.donde != 0 }
                if (puesta != null) acc or (puesta.puesto.toInt() and 0x3FF) else acc
            }
        }

        /** Las ranuras (máscara) que [personaje] cambió por el mapa en [mapa] hace menos de [PAUSA_MS]: no se vuelven a cambiar todavía. */
        @Synchronized fun enPausa(personaje: String, mapa: String, ahora: Long): Int {
            val p = quien(personaje); val m = mapaDe(mapa)
            return usos.filter { it.personaje == p && it.mapa == m && it.elegida > 0 && ahora - it.elegida < PAUSA_MS }.fold(0) { acc, u -> acc or u.donde }
        }

        /**
         * Las piezas (objeto) que [personaje] guarda para sus mapas: lo anotado en los últimos [DIAS] días que tiene en la mochila sin poner,
         * de lo más reciente a lo más viejo, mientras quepa en el [PARTE_DEL_PESO] % de [pesoMaximo] (el peso como lo cuenta el servidor). Sin
         * el peso máximo, nada (no se sabe si cabe).
         */
        @Synchronized fun guardar(personaje: String, mochila: List<EnMochila>, datos: DatosDelJuego, pesoMaximo: Long?, ahora: Long): Set<Int> {
            if (pesoMaximo == null || pesoMaximo <= 0) return emptySet()
            val p = quien(personaje)
            val tope = pesoMaximo * PARTE_DEL_PESO / 100
            var peso = 0L
            val r = LinkedHashSet<Int>()
            for (u in usos.filter { it.personaje == p && ahora - it.usada < DIAS * 86_400_000L }.sortedByDescending { it.usada }) {
                if (u.itemId in r || mochila.none { !it.equipado && it.itemId == u.itemId }) continue
                val pesa = (datos.objeto(u.itemId)?.peso ?: 0).toLong()
                if (peso + pesa > tope) continue
                peso += pesa
                r += u.itemId
            }
            return r
        }

        /**
         * Las ranuras (máscara) de lo que [personaje] lleva puesto por algún mapa y no es de su build ([deLaBuild]): la forja no lo refina
         * (en la ciudad ya no está en ese mapa; refinar una pieza de un solo mapa es gastar material en lo que no se queda).
         */
        @Synchronized fun sinRefinar(personaje: String, mochila: List<EnMochila>, deLaBuild: Set<Int>): Long {
            val p = quien(personaje)
            val ids = usos.filter { it.personaje == p && it.itemId !in deLaBuild }.map { it.itemId }.toSet()
            return mochila.filter { it.equipado && it.itemId in ids }.fold(0L) { m, x -> m or (x.puesto and 0x3FFL) }
        }

        /** Lo anotado de [personaje], del más reciente al más viejo (para el panel). */
        @Synchronized fun de(personaje: String): List<Uso> = usos.filter { it.personaje == quien(personaje) }.sortedByDescending { it.usada }

        /** Lo de más de [DIAS] días sin usar se olvida (y, como mucho, 200 anotaciones). */
        private fun olvidar(ahora: Long) {
            usos.removeAll { ahora - it.usada >= DIAS * 86_400_000L }
            while (usos.size > 200) usos.remove(usos.minByOrNull { it.usada })
        }

        @Synchronized fun aTexto(): String = JSONArray().apply {
            for (u in usos) put(JSONObject().put("p", u.personaje).put("m", u.mapa).put("i", u.itemId).put("d", u.donde).put("s", u.sale)
                .put("x", u.expPct).put("e", u.elegida).put("u", u.usada))
        }.toString()

        @Synchronized fun cargar(t: String?) {
            if (t.isNullOrBlank()) return
            val a = try { JSONArray(t) } catch (_: Exception) { return }
            usos.clear()
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val p = o.optString("p"); val m = o.optString("m"); val id = o.optInt("i")
                if (p.isBlank() || m.isBlank() || id <= 0) continue
                usos += Uso(p, m, id, o.optInt("d"), o.optInt("s"), o.optDouble("x", 0.0), o.optLong("e"), o.optLong("u"))
            }
            version++
        }

        /** En el panel: «en Campos de Prontera: Escudo con la Carta Sapo de Thara en lugar de Escudo (+4,0 % de EXP por hora)». */
        fun texto(personaje: String, datos: DatosDelJuego, mochila: List<EnMochila>): String? {
            val l = de(personaje).take(5)
            if (l.isEmpty()) return null
            return l.joinToString(" · ") { u ->
                val pieza = mochila.firstOrNull { it.itemId == u.itemId }?.let { nombre(it, datos) }
                    ?: EquipoDeBuild.nombreConRanuras(datos.objeto(u.itemId), u.itemId)
                val sale = if (u.sale > 0) " en lugar de ${EquipoDeBuild.nombreConRanuras(datos.objeto(u.sale), u.sale)}" else ""
                val gana = if (u.expPct >= 0.05) " (+${Despensa.horasEnTexto(u.expPct)} % de EXP por hora)" else " (protege más)"
                val donde = datos.mapas[u.mapa]?.nombre ?: u.mapa
                "en $donde: $pieza$sale$gana" + (if (u.elegida == 0L) ", se guarda para cuando cace ahí" else "")
            }
        }
    }
}
