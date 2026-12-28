package roidle.app

import roidle.caza.Almacenes

/** Lo que la app recuerda entre sesiones (no secreto): la build elegida. */
object Preferencias {
    private const val ARCHIVO = "preferencias"

    /** «-» guardado = el jugador eligió no seguir build (no se elige una sola). */
    const val SIN_BUILD = "-"

    /**
     * La build que sigue [personaje] (cada personaje la suya). La elección de versiones viejas (una para
     * toda la app) pasa al primer personaje que entra. Devuelve: id, «-» (eligió ninguna) o null (nada guardado).
     * Una build que se quitó de la app (v1.263: las del Ensemble) pasa a la que la reemplaza ([roidle.nucleo.SeguirBuild.QUITADAS]),
     * elegida igual que antes (por ti o por la app); al entrar se anota una vez ([resolverBuild]).
     */
    fun buildGuardada(c: Almacenes, personaje: String): String? {
        if (personaje.isBlank()) return null
        val x = c.guardado(ARCHIVO)
        val clave = "build:" + personaje.trim().lowercase()
        val guardada = x.getString(clave, null) ?: run {
            val vieja = x.getString("build", null) ?: return null
            x.edit().putString(clave, vieja).remove("build").apply()
            vieja
        }
        val vigente = roidle.nucleo.SeguirBuild.idVigente(guardada)
        if (vigente != guardada) x.edit().putString(clave, vigente).putString("build_quitada:" + personaje.trim().lowercase(), guardada).apply()
        return vigente
    }

    /**
     * Si la build guardada de [personaje] la elegiste tú (no la escogió la app sola): el cambio de clase solo sigue esa,
     * porque es definitivo.
     */
    fun buildElegidaPorTi(c: Almacenes, personaje: String): Boolean {
        val g = buildGuardada(c, personaje) ?: return false
        if (g == SIN_BUILD) return false
        return !c.guardado(ARCHIVO).getBoolean("build_auto:" + personaje.trim().lowercase(), false)
    }

    /** La build del personaje (null = ninguna o nada guardado). */
    fun build(c: Almacenes, personaje: String): String? = buildGuardada(c, personaje)?.takeIf { it != SIN_BUILD }

    fun guardarBuild(c: Almacenes, personaje: String, id: String?) {
        if (personaje.isBlank()) return
        // Elegida por ti (desde BOT): ya no cuenta como elegida sola por la app.
        c.guardado(ARCHIVO).edit().putString("build:" + personaje.trim().lowercase(), id ?: SIN_BUILD)
            .remove("build_auto:" + personaje.trim().lowercase()).remove("build_quitada:" + personaje.trim().lowercase()).apply()
    }

    /**
     * La build para [personaje] al entrar y, si la app la eligió o cambió ahora, qué anotar.
     * - La guardada, si su camino pasa por la clase actual.
     * - Si no hay nada guardado (o la guardada es de otro camino: subió a una clase que no es la de esa build), la de su
     *   clase que más se parece a sus atributos, y se guarda para que siga la misma.
     * - Un Novicio no se elige solo: todas las builds empiezan en Novice y el camino depende de la clase que tome (solo
     *   sigue la que tú le hayas elegido).
     * Null = no sigue build.
     */
    fun resolverBuild(c: Almacenes, personaje: String, clase: String?, nivel: Int, atr: roidle.nucleo.Atributos?): Pair<roidle.nucleo.Build?, String?> {
        val d = Registro.datos
        val g = buildGuardada(c, personaje)
        if (g == SIN_BUILD) return null to null
        val x = c.guardado(ARCHIVO)
        val claveAuto = "build_auto:" + personaje.trim().lowercase()
        // De las de la app o de las oficiales del juego (v1.385); sola, la app solo elige de las suyas, que están medidas.
        val guardada = d.build(g)
        // La que seguía y se quitó (v1.263): ya pasó a la que la reemplaza ([buildGuardada]); se anota una vez.
        val claveQuitada = "build_quitada:" + personaje.trim().lowercase()
        val quitada = x.getString(claveQuitada, null)?.also { x.edit().remove(claveQuitada).apply() }
        if (clase == "Novice") {
            val tuya = guardada?.takeUnless { x.getBoolean(claveAuto, false) }
            return tuya to (if (tuya == null) "Build: $personaje es Principiante; no le elijo build sola (depende de la clase que tome). Elígesela en Ajustes › Guía de builds." else null)
        }
        if (guardada != null && (clase == null || clase in guardada.camino)) return guardada to quitada?.let { vieja ->
            "Build: «${roidle.nucleo.SeguirBuild.QUITADAS[vieja]?.nombre ?: vieja}» ya no está en la app; $personaje sigue «${guardada.nombre}», " +
                "la que la reemplaza. Lo que ya aprendió no se reinicia."
        }
        val b = roidle.nucleo.SeguirBuild.mejorPara(d.builds, clase, nivel, atr) ?: run {
            // El Maestro de Taekwon y el Vinculador de Almas no tienen una de la app: las oficiales no se eligen solas, pero se dice que están (v1.385).
            val oficiales = d.oficiales.filter { clase != null && clase in it.camino }
            val hay = if (oficiales.isEmpty()) "" else "En la Guía de builds (Ajustes) puedes elegirle una oficial del juego: ${oficiales.joinToString(" o ") { "«${it.nombre}»" }}."
            return null to (guardada?.let { "Build: «${it.nombre}» no es del camino de $personaje ($clase) y no hice una de su clase; no sigue ninguna. $hay".trim() }
                ?: hay.takeIf { it.isNotEmpty() }?.let { "Build: no hice una de la clase de $personaje ($clase). $it" })
        }
        guardarBuild(c, personaje, b.id)
        x.edit().putBoolean(claveAuto, true).apply()
        return b to (if (guardada != null) "Build: $personaje ahora es $clase y «${guardada.nombre}» no es de su camino; elegí «${b.nombre}», la de su clase más parecida a sus atributos (cámbiala en Ajustes › Guía de builds si quieres)."
            else "Build: $personaje no tenía build; elegí «${b.nombre}», la de su clase más parecida a sus atributos (cámbiala en Ajustes › Guía de builds si quieres).")
    }

    fun calibracion(c: Almacenes): Double = c.guardado(ARCHIVO).getFloat("calibracion", 1f).toDouble()

    fun guardarCalibracion(c: Almacenes, v: Double) {
        c.guardado(ARCHIVO).edit().putFloat("calibracion", v.toFloat()).apply()
    }

    /**
     * Qué no vender en la tienda (claves de [Registro.ReglasDeVenta]), además de lo que se guarda siempre (lo de su build elegida y lo
     * que usa su bot). Por omisión (v1.203, Angel: «solo eran las de refinamiento y la build seleccionada»): solo el refino. Las
     * claves nuevas («_v1203») hacen que valga ya para todos, aunque antes hubieras tocado los chips; si los vuelves a tocar, manda lo tuyo.
     */
    fun reglasDeVenta(c: Almacenes): Registro.ReglasDeVenta {
        val p = c.guardado(ARCHIVO)
        val d = Registro.ReglasDeVenta()
        return Registro.ReglasDeVenta(p.getBoolean("nv_cartas_v1203", d.guardarCartas), p.getBoolean("nv_raros_v1203", d.guardarRaros),
            p.getBoolean("nv_refino_v1203", d.guardarRefino), p.getBoolean("nv_misiones_v1203", d.guardarParaMisiones),
            p.getBoolean("nv_valiosos_v1203", d.guardarValiosos), p.getBoolean("v_equipo_v1203", d.venderEquipoSinBuild))
    }

    fun guardarReglasDeVenta(c: Almacenes, r: Registro.ReglasDeVenta) {
        c.guardado(ARCHIVO).edit().putBoolean("nv_cartas_v1203", r.guardarCartas).putBoolean("nv_raros_v1203", r.guardarRaros)
            .putBoolean("nv_refino_v1203", r.guardarRefino).putBoolean("nv_misiones_v1203", r.guardarParaMisiones)
            .putBoolean("nv_valiosos_v1203", r.guardarValiosos).putBoolean("v_equipo_v1203", r.venderEquipoSinBuild).apply()
    }

    private fun p(c: Almacenes) = c.guardado(ARCHIVO)

    /**
     * El bot que apagaste tú, por personaje: sobrevive a que Android reinicie el servicio (antes la sesión nueva lo
     * encendía sola en segundos).
     */
    fun pausado(c: Almacenes, nombre: String): Boolean = nombre.isNotBlank() && p(c).getBoolean("pausado:" + nombre.trim().lowercase(), false)
    fun guardarPausado(c: Almacenes, nombre: String, v: Boolean) { if (nombre.isNotBlank()) p(c).edit().putBoolean("pausado:" + nombre.trim().lowercase(), v).apply() }

    /**
     * Hasta qué refino lleva sola la forja el objeto [itemId] de [nombre] (v1.201, la hoja de detalle del equipo); null = sin límite
     * propio (hasta el tope del juego, «todo a +10 por igual»).
     */
    fun limiteRefino(c: Almacenes, nombre: String, itemId: Int): Int? =
        if (nombre.isBlank()) null else p(c).getInt("refino_hasta:" + nombre.trim().lowercase() + ":" + itemId, -1).takeIf { it >= 0 }
    /** Hasta qué refino lleva sola la forja [pieza]: lo que elegiste para ese objeto o, sin elegir, lo que aguantan sus cartas (v1.337). */
    fun hastaQueRefino(c: Almacenes, nombre: String, pieza: roidle.nucleo.EnMochila): Int =
        limiteRefino(c, nombre, pieza.itemId) ?: roidle.nucleo.CartasQuePierden.limite(pieza)
    fun guardarLimiteRefino(c: Almacenes, nombre: String, itemId: Int, hasta: Int?) {
        if (nombre.isBlank()) return
        val k = "refino_hasta:" + nombre.trim().lowercase() + ":" + itemId
        p(c).edit().apply { if (hasta == null) remove(k) else putInt(k, hasta) }.apply()
    }

    /** Pase de Batalla: hacer las misiones de cazar con el grupo. */
    /** Encendido de entrada desde la v164 (va dentro de «Todo automático»); si lo apagaste tú, se queda apagado. */
    fun paseActivo(c: Almacenes): Boolean = p(c).getBoolean("pase_activo", true)
    fun guardarPaseActivo(c: Almacenes, si: Boolean) { p(c).edit().putBoolean("pase_activo", si).apply() }
    /**
     * Cómo caza el grupo (v1.375; Angel, 26-dic: «un interruptor para todo que pueda elegir entre grupo o farmear por su cuenta», «me refiero
     * a cuando automáticamente van cambiando de mapa que el bot calcula»): en grupo (todos con quien lo lleva, «Seguir o líder») o «Farmear por
     * mi cuenta» (en el mapa del grupo, cada uno caza su zona con «Farmar por conta própria», siempre: v1.378). Vale para todo lo que caza el
     * grupo: la caza de siempre por la EXP y el zeny en el mapa que elige el autopiloto, las piezas de «Farmear el equipo», las cartas, el
     * Pase de Batalla y las misiones.
     *
     * Hasta la v1.373 eran tres opciones, una en cada interruptor («Farmear el equipo», v1.223: `farmeo_solo`; el pase y las misiones,
     * v1.371: `pase_en_zonas`, `misiones_en_zonas`), y la caza de siempre y las cartas iban siempre en grupo. Quien tenía alguna de las tres en
     * «Cada uno en su zona» sigue con «Farmear por mi cuenta»; los demás, en grupo.
     */
    fun porSuCuenta(c: Almacenes): Boolean = p(c).let { x ->
        if (x.contains("por_su_cuenta")) x.getBoolean("por_su_cuenta", false)
        else x.getBoolean("farmeo_solo", false) || x.getBoolean("pase_en_zonas", false) || x.getBoolean("misiones_en_zonas", false)
    }.also { porSuCuentaCache = it }
    fun guardarPorSuCuenta(c: Almacenes, si: Boolean) { p(c).edit().putBoolean("por_su_cuenta", si).apply(); porSuCuentaCache = si }
    /**
     * Las opciones generales de este teléfono mientras valen las del que lleva el grupo de los dos (v1.386, [AjustesDelGrupo]): vuelven cuando el grupo deja de
     * ir en dos teléfonos. Null: las de aquí son las suyas.
     */
    fun ajustesPropios(c: Almacenes): String? = p(c).getString("ajustes_propios", null)
    fun guardarAjustesPropios(c: Almacenes, t: String?) { p(c).edit().apply { if (t == null) remove("ajustes_propios") else putString("ajustes_propios", t) }.apply() }
    /**
     * Lo medido dice que el juego no salta el turno de la Bolsa común de quien tiene la recogida apagada (v1.372, [roidle.nucleo.RecogidaDirigida.Vigia]):
     * las piezas se cuentan entre todos. La recogida se apaga igual. (Lo que guardó la v1.371, «recogida_no_dirige», ya no se lee: con eso
     * todos volvían a recoger.)
     */
    fun turnoNoSalta(c: Almacenes): Boolean = p(c).getBoolean("turno_no_salta", false)
    fun guardarTurnoNoSalta(c: Almacenes, si: Boolean) { p(c).edit().putBoolean("turno_no_salta", si).apply() }
    /**
     * Lo que ya se midió de cada forma de quitarle la recogida a quien no le toca (v1.373, [roidle.nucleo.RecogidaDirigida.aTexto]). Lo que
     * guardó la v1.372 («el juego no salta el turno de quien la tiene apagada») vale para la primera: no se mide de cero. Desde la v1.375 la
     * app no lo lee al arrancar: vale lo medido en el juego ([roidle.nucleo.RecogidaDirigida.MEDIDO]) y no se vuelve a probar.
     */
    fun formasDeRecogida(c: Almacenes): String = p(c).getString("formas_de_recogida", null) ?: if (turnoNoSalta(c)) "APAGADA=NO_CAMBIA" else ""
    fun guardarFormasDeRecogida(c: Almacenes, texto: String) { p(c).edit().putString("formas_de_recogida", texto).apply() }
    /**
     * Lo que la app le puso en sus «Objetos ignorados» a [personaje] (quien lleva el grupo) en una salida (v1.373): al terminar se le quita
     * eso y nada más (lo que ignoraba él por su cuenta se queda).
     */
    fun filtroPuestoPorLaApp(c: Almacenes, personaje: String): Set<Int> = if (personaje.isBlank()) emptySet() else
        p(c).getString("filtro_puesto:" + personaje.lowercase(), null)?.split(',')?.mapNotNull { it.trim().toIntOrNull() }?.toSet() ?: emptySet()
    fun guardarFiltroPuestoPorLaApp(c: Almacenes, personaje: String, ids: Set<Int>) {
        if (personaje.isBlank()) return
        p(c).edit().apply { if (ids.isEmpty()) remove("filtro_puesto:" + personaje.lowercase()) else putString("filtro_puesto:" + personaje.lowercase(), ids.sorted().joinToString(",")) }.apply()
    }
    /** La app le apagó la recogida a [personaje] (quien lleva el grupo) en una salida (v1.371): al terminar se la vuelve a encender; si la apagaste tú, no. */
    fun recogidaApagadaPorLaApp(c: Almacenes, personaje: String): Boolean = personaje.isNotBlank() && p(c).getBoolean("recogida_apagada:" + personaje.lowercase(), false)
    fun guardarRecogidaApagadaPorLaApp(c: Almacenes, personaje: String, si: Boolean) {
        if (personaje.isBlank()) return
        p(c).edit().apply { if (si) putBoolean("recogida_apagada:" + personaje.lowercase(), true) else remove("recogida_apagada:" + personaje.lowercase()) }.apply()
    }
    /**
     * La app le encendió «Copiar la caza del líder» a [personaje] mientras el otro teléfono lleva el grupo (v1.385): cuando lo lleva este, se la apaga; si
     * la encendiste tú, no se toca.
     */
    fun copiaPuestaPorLaApp(c: Almacenes, personaje: String): Boolean = personaje.isNotBlank() && p(c).getBoolean("copia_puesta:" + personaje.trim().lowercase(), false)
    fun guardarCopiaPuestaPorLaApp(c: Almacenes, personaje: String, si: Boolean) {
        if (personaje.isBlank()) return
        p(c).edit().apply { if (si) putBoolean("copia_puesta:" + personaje.trim().lowercase(), true) else remove("copia_puesta:" + personaje.trim().lowercase()) }.apply()
    }
    // ── A quién sigue quien solo apoya (v1.392) ─────────────────────────────────────────────────

    /** A quién sigue [personaje] cuando solo apoya, elegido en su ficha ([roidle.nucleo.AQuienSigue]); sin elegir, lo decide la app. */
    fun aQuienSigue(c: Almacenes, personaje: String): roidle.nucleo.AQuienSigue =
        if (personaje.isBlank()) roidle.nucleo.AQuienSigue.LoMejor else roidle.nucleo.AQuienSigue.de(p(c).getString("a_quien_sigue:" + personaje.trim().lowercase(), null))
    fun guardarAQuienSigue(c: Almacenes, personaje: String, q: roidle.nucleo.AQuienSigue) {
        if (personaje.isBlank()) return
        val k = "a_quien_sigue:" + personaje.trim().lowercase()
        p(c).edit().apply { if (q == roidle.nucleo.AQuienSigue.LoMejor) remove(k) else putString(k, q.clave) }.apply()
    }
    /** La app puso a [personaje] a seguir a alguien: sin elegir y sin ronda, se le devuelve al líder; lo que hayas elegido tú en el juego no se toca. */
    fun siguePuestoPorLaApp(c: Almacenes, personaje: String): Boolean = personaje.isNotBlank() && p(c).getBoolean("sigue_puesto:" + personaje.trim().lowercase(), false)
    fun guardarSiguePuestoPorLaApp(c: Almacenes, personaje: String, si: Boolean) {
        if (personaje.isBlank()) return
        p(c).edit().apply { ("sigue_puesto:" + personaje.trim().lowercase()).let { k -> if (si) putBoolean(k, true) else remove(k) } }.apply()
    }

    /**
     * A quiénes sacó la app del grupo en los últimos 30 días porque ya no eran de este teléfono y seguían en él desconectados (v1.385). Si después el grupo
     * va en dos teléfonos y juegan en el otro, el juego no los deja entrar con la contraseña: el que lo lleva los invita
     * ([roidle.nucleo.ConfigDeGrupo.sacados]) hasta que vuelven ([olvidarSacados]).
     */
    fun sacadosDelGrupo(c: Almacenes, ahora: Long = System.currentTimeMillis()): Set<String> = p(c).getString("sacados_del_grupo", "")!!.split('\n')
        .mapNotNull { l -> l.substringAfter('\t', "").takeIf { it.isNotBlank() && ahora - (l.substringBefore('\t').toLongOrNull() ?: 0L) < 30 * 86_400_000L } }.toSet()
    fun guardarSacado(c: Almacenes, nombre: String, ahora: Long = System.currentTimeMillis()) {
        if (nombre.isBlank()) return
        val antes = p(c).getString("sacados_del_grupo", "")!!.split('\n').filter { it.isNotBlank() && !it.substringAfter('\t', "").equals(nombre.trim(), true) }
        p(c).edit().putString("sacados_del_grupo", (antes + "$ahora\t${nombre.trim()}").takeLast(12).joinToString("\n")).apply()
    }
    fun olvidarSacados(c: Almacenes, nombres: Collection<String>) {
        val antes = p(c).getString("sacados_del_grupo", "")!!.split('\n').filter { it.isNotBlank() }
        val quedan = antes.filter { l -> nombres.none { it.trim().equals(l.substringAfter('\t', ""), true) } }
        if (quedan.size < antes.size) p(c).edit().putString("sacados_del_grupo", quedan.joinToString("\n")).apply()
    }
    /**
     * Farmear cartas con el piloto del pase (por omisión, no): desde la v1.384, primero las de la build de cada personaje, para su equipo, y después
     * las comunes que le faltan al Álbum de alguno. Desde la v1.277, aparte de las misiones: después del pase y de lo que caza el piloto de misiones.
     */
    fun farmearCartas(c: Almacenes): Boolean = p(c).getBoolean("farmear_cartas", false)
    fun guardarFarmearCartas(c: Almacenes, si: Boolean) { p(c).edit().putBoolean("farmear_cartas", si).apply() }
    /**
     * «Farmear el equipo» (v1.223): salidas (sin límite de tiempo desde la v1.352) a donde caen las piezas de la build que le faltan a cada uno. Por
     * omisión, no; «Todo automático» no lo enciende (cuesta EXP).
     */
    fun farmearEquipo(c: Almacenes): Boolean = p(c).getBoolean("farmear_equipo", false)
    fun guardarFarmearEquipo(c: Almacenes, si: Boolean) { p(c).edit().putBoolean("farmear_equipo", si).apply() }
    /** Las piezas que ya le cayeron a uno y a otro no (v1.353, [roidle.nucleo.PiezasEmpezadas]): siguen al reiniciar la app. */
    fun piezasEmpezadas(c: Almacenes): String? = p(c).getString("farmeo_empezadas", null)
    fun guardarPiezasEmpezadas(c: Almacenes, t: String) { p(c).edit().putString("farmeo_empezadas", t).apply() }
    /**
     * El mapa que fijaste a la principal (v1.274), con su nombre y el objeto que buscaba ahí («Cazar aquí»; null = solo fijado): al volver a
     * abrir la app con la misma principal, sigue fijado. Null = ninguno.
     */
    fun mapaFijadoPrincipal(c: Almacenes): Triple<String, String, Int?>? {
        val t = p(c).getString("mapa_fijado_principal", null)?.split('|') ?: return null
        val mapa = t.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
        return Triple(t[0], mapa, t.getOrNull(2)?.toIntOrNull())
    }
    /** Olvida el mapa fijado de la cuenta del lugar 0 (v1.292: pasó a otro lugar, o el perfil trae otra cuenta). */
    fun olvidarMapaFijadoPrincipal(c: Almacenes) { p(c).edit().remove("mapa_fijado_principal").apply() }

    /** El mapa fijado de la cuenta del lugar 0 como lo guarda [guardarMapaFijadoPrincipal], para [personaje] (v1.292: viene de otro lugar). */
    fun ponerMapaFijadoPrincipal(c: Almacenes, personaje: String, mapa: String) {
        p(c).edit().putString("mapa_fijado_principal", "${personaje.trim()}|$mapa|").apply()
    }

    /** Guarda el mapa fijado de la principal como está ahora ([Autopiloto.mapaFijado], [Registro.objetoBuscado]). */
    fun guardarMapaFijadoPrincipal(c: Almacenes) {
        val mapa = Autopiloto.mapaFijado
        p(c).edit().apply {
            if (mapa == null) remove("mapa_fijado_principal")
            else putString("mapa_fijado_principal", "${Registro.nombrePersonaje.trim()}|$mapa|${Registro.objetoBuscado ?: ""}")
        }.apply()
    }

    /** Prueba voluntaria de un solo uso; apagada por defecto. */
    fun pruebaCanalPase(c: Almacenes): Boolean = p(c).getBoolean("pase_prueba_canal",false)
    fun guardarPruebaCanalPase(c: Almacenes, si: Boolean) { p(c).edit().putBoolean("pase_prueba_canal",si).apply() }
    fun pruebaManualPase(c: Almacenes): Boolean = p(c).getBoolean("pase_prueba_manual",false)
    fun guardarPruebaManualPase(c: Almacenes, si: Boolean) { p(c).edit().putBoolean("pase_prueba_manual",si).apply() }

    /**
     * Los monstruos que ignoraba la principal [personaje] antes de que el piloto de misiones los cambiara (null = no los cambió).
     * Por personaje (v1.200): era una sola llave y, al cambiar de perfil con el piloto a medias, al principal nuevo se le ponía lo
     * que ignoraba el anterior. La llave vieja (sin nombre) pasa al primer principal que la lee: era de quien jugaba entonces.
     */
    fun evitarAntesDelPiloto(c: Almacenes, personaje: String): List<Int>? {
        if (personaje.isBlank()) return null
        heredarLlaveVieja(c, "piloto_evitar", personaje)
        return p(c).getString("piloto_evitar:" + personaje.lowercase(), null)?.split(',')?.mapNotNull { it.trim().toIntOrNull() }
    }
    fun guardarEvitarAntesDelPiloto(c: Almacenes, personaje: String, l: List<Int>?) {
        if (personaje.isBlank()) return
        val k = "piloto_evitar:" + personaje.lowercase()
        p(c).edit().apply { if (l == null) remove(k) else putString(k, l.joinToString(",")) }.apply()
    }

    /** La llave de antes de la v1.200 (sin nombre), si quedó con algo: pasa a la de [personaje] si esa está vacía. */
    private fun heredarLlaveVieja(c: Almacenes, llave: String, personaje: String) {
        val x = p(c)
        val vieja = x.getString(llave, null) ?: return
        val k = llave + ":" + personaje.lowercase()
        x.edit().apply { if (!x.contains(k)) putString(k, vieja) }.remove(llave).apply()
    }

    /**
     * Las muertes por mapa son del personaje que caza (v1.200): con otro principal (otro perfil), se olvidan; lo demás aprendido (el
     * ritmo, la EXP, el botín y las pociones) corrige el cálculo, que ya cuenta al personaje, y se queda. true = las olvidó.
     */
    fun duenoDeLaMemoria(c: Almacenes, nombre: String): Boolean {
        if (nombre.isBlank()) return false
        val x = p(c)
        val antes = x.getString("ap_memoria_de", null)
        if (antes.equals(nombre, ignoreCase = true)) return false
        val olvida = antes != null
        if (olvida) Autopiloto.memoria.olvidarMuertes()
        x.edit().putString("ap_memoria_de", nombre).apply { if (olvida) putString("ap_memoria", Autopiloto.memoria.aTexto()) }.apply()
        return olvida
    }

    /**
     * Filtro original de cada personaje antes del pase (null = el pase no lo cambió); sobrevive a una desconexión. La principal usa la
     * misma llave desde la v1.200 (antes tenía una sola, sin nombre: al cambiar de perfil con un pase a medias, al principal nuevo se
     * le ponía lo que ignoraba el anterior). Si ese personaje vuelve como acompañante, se le devuelve igual.
     */
    fun evitarAntesDelPase(c: Almacenes, personaje: String, principal: Boolean = false): List<Int>? {
        if (personaje.isBlank()) return null
        // La llave vieja era de la principal: solo ella la hereda.
        if (principal) heredarLlaveVieja(c, "pase_evitar", personaje)
        return p(c).getString("pase_evitar:" + personaje.lowercase(), null)?.split(',')?.mapNotNull { it.trim().toIntOrNull() }
    }
    /**
     * Lo que ignoraba quien va delante en este teléfono antes de cazar su zona de una salida que lleva el otro (v1.385). Aparte de [evitarAntesDelPase], que se
     * devuelve cada segundo mientras este no caza nada.
     */
    fun evitarAntesDeSuZona(c: Almacenes, personaje: String): List<Int>? = if (personaje.isBlank()) null else
        p(c).getString("zona_evitar:" + personaje.trim().lowercase(), null)?.split(',')?.mapNotNull { it.trim().toIntOrNull() }
    fun guardarEvitarAntesDeSuZona(c: Almacenes, personaje: String, l: List<Int>?) {
        if (personaje.isBlank()) return
        val k = "zona_evitar:" + personaje.trim().lowercase()
        p(c).edit().apply { if (l == null) remove(k) else putString(k, l.joinToString(",")) }.apply()
    }

    fun guardarEvitarAntesDelPase(c: Almacenes, personaje: String, l: List<Int>?) {
        if (personaje.isBlank()) return
        val k = "pase_evitar:" + personaje.lowercase()
        p(c).edit().apply { if (l == null) remove(k) else putString(k,l.joinToString(",")) }.apply()
    }

    /**
     * Una visita a una praça a medias, por personaje: adónde vuelve, con qué config (la de antes de entrar) y desde cuándo.
     * Si la app se cierra (o lo sueltas para jugarlo a mano) adentro, al volver se devuelve lo de antes.
     */
    data class PracaPendiente(val regreso: String, val config: String?, val desde: Long)
    fun pracaPendiente(c: Almacenes, personaje: String): PracaPendiente? {
        if (personaje.isBlank()) return null
        val t = p(c).getString("praca_pendiente:" + personaje.lowercase(), null) ?: return null
        return try {
            val o = org.json.JSONObject(t)
            PracaPendiente(o.getString("regreso"), o.optString("config").takeIf { o.has("config") && !o.isNull("config") && it.isNotBlank() }, o.optLong("desde"))
        } catch (e: Exception) { null }
    }
    fun guardarPracaPendiente(c: Almacenes, personaje: String, v: PracaPendiente?) {
        if (personaje.isBlank()) return
        val k = "praca_pendiente:" + personaje.lowercase()
        p(c).edit().apply {
            if (v == null) remove(k)
            else putString(k, org.json.JSONObject().put("regreso", v.regreso).put("config", v.config ?: org.json.JSONObject.NULL).put("desde", v.desde).toString())
        }.apply()
    }

    /** El botín de cada monstruo según el Codex del servidor (archivo aparte: son unos cientos de KB). */
    private fun archivoCodex(c: Almacenes) = java.io.File(c.carpeta, "codex-botin.json")

    /** Carga el Codex guardado (si no se cargó ya) para que los cálculos lo usen desde el arranque. */
    fun cargarCodex(c: Almacenes) {
        if (roidle.nucleo.DropsDelServidor.cuantos > 0) return
        val t = try { archivoCodex(c).takeIf { it.exists() }?.readText() } catch (e: Exception) { null } ?: return
        val m = roidle.nucleo.DropsDelServidor.desdeTexto(t)
        if (m.isNotEmpty() && roidle.nucleo.DropsDelServidor.cuantos == 0) roidle.nucleo.DropsDelServidor.poner(m, Registro.datos)
    }

    /** Guarda el Codex; devuelve si cambió contra lo guardado. */
    fun guardarCodex(c: Almacenes, texto: String): Boolean = try {
        val f = archivoCodex(c)
        val antes = if (f.exists()) f.readText() else null
        if (antes != texto) { f.writeText(texto); true } else false
    } catch (e: Exception) { true }

    /** Autopiloto: modo, reserva de zeny, tope de horas para que una compra se pague, memoria de mapas y piezas que no se pudo poner. */
    fun cargarAutopiloto(c: Almacenes) {
        val x = p(c)
        // v37: el automático pasa a ser lo normal (también para quien ya tenía «Me pregunta» guardado).
        if (!x.getBoolean("ap_v37", false)) x.edit().putString("ap_modo", Autopiloto.Modo.AUTO.name).putBoolean("ap_v37", true).apply()
        Autopiloto.modo = runCatching { Autopiloto.Modo.valueOf(x.getString("ap_modo", "AUTO")!!) }.getOrDefault(Autopiloto.Modo.AUTO)
        Autopiloto.segundosPorViaje = x.getFloat("ap_viaje", 150f).toDouble()
        Autopiloto.reserva = x.getLong("ap_reserva", 50_000)
        Autopiloto.topeHoras = x.getFloat("ap_tope", 10f).toDouble()
        Autopiloto.progresionEquipo = x.getBoolean("ap_progresion_equipo",true)
        apagadasCache = roidle.nucleo.LoQueHaceCadaUno.leer(x.getString("lo_de_cada_uno", null))
        Autopiloto.fueraDeLaBuild = x.getBoolean("ap_fuera_de_la_build", true)
        Autopiloto.refinoPorIgual = x.getBoolean("ap_refino_por_igual", false)
        Autopiloto.minMinerales = x.getInt("ap_min_minerales", roidle.nucleo.PlanDeRefino.MINIMO_DE_FABRICA)
        Autopiloto.mejoraEquipoPct = x.getInt("ap_equipo_mejora",5).coerceIn(2,30)
        Autopiloto.memoria = roidle.nucleo.MemoriaDeMapas.leer(x.getString("ap_memoria", null))
        // v75: el zeny cuenta solo lo que se vende y el botín aprendido venía en parte de cazar en grupo: se borra una vez.
        if (!x.getBoolean("ap_botin_v75", false)) {
            Autopiloto.memoria.olvidar(roidle.nucleo.MemoriaDeMapas.Medida.BOTIN)
            x.edit().putString("ap_memoria", Autopiloto.memoria.aTexto()).putBoolean("ap_botin_v75", true).apply()
        }
        // Las fórmulas pasaron a ser las del motor del juego (golpe, velocidad, habilidades): lo aprendido cazando eran
        // correcciones sobre las fórmulas viejas y ya no valen. Se borra una vez y se vuelve a aprender.
        // (La v131 separó mal el ATK del servidor durante unas horas: lo que aprendió con ella tampoco vale; por eso la marca es nueva.)
        if (!x.getBoolean("ap_motor_real3", false)) {
            Autopiloto.memoria = roidle.nucleo.MemoriaDeMapas()
            x.edit().putString("ap_memoria", Autopiloto.memoria.aTexto()).putFloat("calibracion", 1f).putBoolean("ap_motor_real3", true).apply()
        }
        // v164: la competencia pasó a ser la del canal al que entra (no la de todo el mapa) y el riesgo cuenta a los agresivos y
        // el peso: el ritmo y las pociones medidas eran correcciones del cálculo viejo. Se olvidan una vez (las muertes, las
        // horas, la EXP y el botín medidos se quedan).
        if (!x.getBoolean("ap_canal_v164", false)) {
            Autopiloto.memoria.olvidarRitmo()
            Autopiloto.memoria.olvidar(roidle.nucleo.MemoriaDeMapas.Medida.POCIONES)
            x.edit().putString("ap_memoria", Autopiloto.memoria.aTexto()).putBoolean("ap_canal_v164", true).apply()
        }
        // v166: la calibración general del ritmo también se aprendió con la competencia vieja (de todo el mapa) y en grupo no se
        // vuelve a medir: se pone en 1 una vez (solo se reaprende en 3 a 5 medidas de 5 min).
        if (!x.getBoolean("ap_calibracion_v166", false)) x.edit().putFloat("calibracion", 1f).putBoolean("ap_calibracion_v166", true).apply()
        // v1.186: el motor ya cuenta las etapas de EXP, el golpe básico y la velocidad de cada clase, las esperas de las magias, los
        // Elite y la regeneración hasta el 70 % de peso: lo aprendido de EXP, ritmo y pociones eran correcciones del cálculo viejo
        // (la EXP medida ya traía la etapa: contarla dos veces la dejaba en menos de la mitad). Se olvidan una vez y se vuelven a
        // aprender (las muertes, las horas y el botín se quedan).
        if (!x.getBoolean("ap_motor_v186", false)) {
            Autopiloto.memoria.olvidar(roidle.nucleo.MemoriaDeMapas.Medida.EXP)
            Autopiloto.memoria.olvidar(roidle.nucleo.MemoriaDeMapas.Medida.POCIONES)
            Autopiloto.memoria.olvidarRitmo()
            x.edit().putString("ap_memoria", Autopiloto.memoria.aTexto()).putFloat("calibracion", 1f).putBoolean("ap_motor_v186", true).apply()
        }
        // v1.217: el motor se puso al día con el del juego (contenido 271): sin ajuste de golpe básico ni de velocidad por clase,
        // la esquiva, el intervalo, el recorte de daño y las variantes por mapa de cada monstruo, la defensa por VIT al recibir,
        // las oleadas de las habilidades de suelo y el ritmo del bot. Lo medido de ritmo y pociones de cada mapa, la calibración y
        // los factores de daño de cada personaje eran correcciones del cálculo viejo: se olvidan una vez (las muertes, las horas,
        // la EXP y el botín por abate se quedan).
        if (!x.getBoolean("ap_motor_v217", false)) {
            Autopiloto.memoria.olvidar(roidle.nucleo.MemoriaDeMapas.Medida.POCIONES)
            Autopiloto.memoria.olvidarRitmo()
            val e = x.edit()
            x.all.keys.filter { it.startsWith("medidor_") }.forEach { e.remove(it) }
            e.putString("ap_memoria", Autopiloto.memoria.aTexto()).putFloat("calibracion", 1f).putBoolean("ap_motor_v217", true).apply()
        }
        roidle.nucleo.MotorDeCaza.correccion = Autopiloto.memoria
        roidle.nucleo.MotorDeCaza.jugadoresDe = { Autopiloto.jugadores(it) }
        Autopiloto.descartadas = x.getString("ap_descartadas", "")!!.split(',').mapNotNull { it.toIntOrNull() }.toSet()
        Autopiloto.cargado = true
    }

    /** Si para [personaje] elegiste tú «No seguir build» (no es lo mismo que no haber elegido nada). */
    fun sinBuildPorTi(c: Almacenes, personaje: String): Boolean = personaje.isNotBlank() && buildGuardada(c, personaje) == SIN_BUILD

    fun guardarAutopiloto(c: Almacenes) {
        // Con «ap_v37»: un modo guardado ahora ya es el elegido con el automático por omisión (v1.206). Sin la marca, la primera carga
        // lo pasaba a Automático (la prueba de la v1.204 lo vio: «Me pregunta» guardado volvía como Automático).
        p(c).edit().putString("ap_modo", Autopiloto.modo.name).putBoolean("ap_v37", true).putLong("ap_reserva", Autopiloto.reserva)
            .putBoolean("ap_progresion_equipo",Autopiloto.progresionEquipo).putBoolean("ap_fuera_de_la_build", Autopiloto.fueraDeLaBuild).putBoolean("ap_refino_por_igual", Autopiloto.refinoPorIgual)
            .putInt("ap_min_minerales", Autopiloto.minMinerales).putInt("ap_equipo_mejora",Autopiloto.mejoraEquipoPct)
            .putFloat("ap_tope", Autopiloto.topeHoras.toFloat()).putFloat("ap_viaje", Autopiloto.segundosPorViaje.toFloat()).putString("ap_descartadas", Autopiloto.descartadas.joinToString(",")).apply()
    }

    /** Lo medido en el juego de cada personaje (v1.193; [roidle.nucleo.MedidorDeCombate]). */
    fun medidor(c: Almacenes, nombre: String): String? = p(c).getString("medidor_" + nombre.lowercase(), null)
    fun guardarMedidor(c: Almacenes, nombre: String, texto: String) { if (nombre.isNotBlank()) p(c).edit().putString("medidor_" + nombre.lowercase(), texto).apply() }

    fun guardarMemoria(c: Almacenes) { p(c).edit().putString("ap_memoria", Autopiloto.memoria.aTexto()).apply() }

    /**
     * Quién se está jugando a mano en el navegador (la app no lo reconecta): el nombre de la principal (vacío = la
     * principal sigue con la app) y las ranuras de los acompañantes. Se guarda por si Android reinicia el servicio.
     */
    data class AMano(val principal: String, val acompanantes: Set<Int>) {
        val nadie: Boolean get() = principal.isBlank() && acompanantes.isEmpty()
    }
    /** Las probabilidades de refino que dio el servidor (objeto:refino=tasa), para no planear lo que no es seguro. */
    fun tasasRefino(c: Almacenes): String? = p(c).getString("tasas_refino", null)
    fun guardarTasasRefino(c: Almacenes, t: String) { p(c).edit().putString("tasas_refino", t).apply() }

    /** Praças de EXP y Zeny: entrar solas cuando haya tiempo libre hoy (por omisión, sí). */
    fun usarPracas(c: Almacenes): Boolean = p(c).getBoolean("usar_pracas", true)
    fun guardarUsarPracas(c: Almacenes, v: Boolean) { p(c).edit().putBoolean("usar_pracas", v).apply() }

    /** La Torre sem Fim (v1.222): subir sola la subida gratis de cada día (v1.249; antes, de cada semana) con los 4 (por omisión, sí; nunca paga). */
    fun usarTorre(c: Almacenes): Boolean = p(c).getBoolean("usar_torre", true)
    fun guardarUsarTorre(c: Almacenes, v: Boolean) { p(c).edit().putBoolean("usar_torre", v).apply() }

    /**
     * Usar solas las Monedas de MVP (v1.335; Angel: «que usen las monedas y seleccionen el mvp»): por omisión, sí. Nunca paga por revivir
     * adentro ni compra monedas.
     */
    fun usarMonedas(c: Almacenes): Boolean = p(c).getBoolean("usar_monedas_mvp", true)
    fun guardarUsarMonedas(c: Almacenes, v: Boolean) { p(c).edit().putBoolean("usar_monedas_mvp", v).apply() }

    /** Lo que ya le pasó a [personaje] con cada MVP en la Sala (v1.335, [roidle.nucleo.SalaDeMvp.Memoria]): no repite con el que le ganó. */
    fun salaDeMvp(c: Almacenes, personaje: String): roidle.nucleo.SalaDeMvp.Memoria =
        roidle.nucleo.SalaDeMvp.Memoria.leer(if (personaje.isBlank()) null else p(c).getString("sala_de_mvp:" + personaje.lowercase(), null))
    fun guardarSalaDeMvp(c: Almacenes, personaje: String, m: roidle.nucleo.SalaDeMvp.Memoria) {
        if (personaje.isNotBlank()) p(c).edit().putString("sala_de_mvp:" + personaje.lowercase(), m.texto()).apply()
    }

    /**
     * Las misiones que el piloto toma solo (v1.275, [roidle.nucleo.PlanDeMisiones]): la Historia, el Prólogo, los contratos del tablero y las
     * misiones de habilidad que puede hacer (por omisión, sí). Apagado, solo lo que eliges tú (y los cursos del Eden y la prueba de clase).
     */
    fun misionesSolas(c: Almacenes): Boolean = p(c).getBoolean("misiones_solas", true)
    fun guardarMisionesSolas(c: Almacenes, v: Boolean) { p(c).edit().putBoolean("misiones_solas", v).apply() }
    /**
     * El día (o la semana) de la Torre ya hecho (`Torre.periodo`): tras reiniciarse, la app no vuelve a Alberta hasta el día siguiente. La
     * clave sigue siendo la de la semana (v1.222): el número del día y el de la semana no se confunden.
     */
    fun torrePeriodo(c: Almacenes): Long = p(c).getLong("torre_semana", Long.MIN_VALUE)
    fun guardarTorrePeriodo(c: Almacenes, v: Long) { p(c).edit().putLong("torre_semana", v).apply() }

    /** Álbum de Cartas: registrar solas las comunes que falten y reclamar los hitos (por omisión, sí). */
    fun albumAutomatico(c: Almacenes): Boolean = p(c).getBoolean("album_automatico", true)
    fun guardarAlbumAutomatico(c: Almacenes, v: Boolean) { p(c).edit().putBoolean("album_automatico", v).apply() }

    /** Guardar en el armazém de la Kafra el sobrante del refino y lo que se guarda sin usarse (v1.207; encendido de entrada). */
    fun armazemAutomatico(c: Almacenes): Boolean = p(c).getBoolean("armazem_automatico", true)
    fun guardarArmazemAutomatico(c: Almacenes, v: Boolean) { p(c).edit().putBoolean("armazem_automatico", v).apply() }
    /** La Culinária: comer las comidas de atributo de su build y cocinarlas con lo que lleva (v1.209; encendido de entrada). */
    fun culinariaAutomatica(c: Almacenes): Boolean = p(c).getBoolean("culinaria_automatica", true)
    fun guardarCulinariaAutomatica(c: Almacenes, v: Boolean) { p(c).edit().putBoolean("culinaria_automatica", v).apply() }
    /** Comprar y tomar las pociones de velocidad de ataque que se pagan solas (v1.341; encendido de entrada). */
    fun velocidadAutomatica(c: Almacenes): Boolean = p(c).getBoolean("velocidad_automatica", true)
    fun guardarVelocidadAutomatica(c: Almacenes, v: Boolean) { p(c).edit().putBoolean("velocidad_automatica", v).apply() }
    /** Subirse solo al Peco Peco cuando conviene (v1.279; encendido de entrada). */
    fun montarSolo(c: Almacenes): Boolean = p(c).getBoolean("montar_solo", true)
    fun guardarMontarSolo(c: Almacenes, v: Boolean) { p(c).edit().putBoolean("montar_solo", v).apply() }
    /** Gastar solos los puntos del Codex en los atributos que sirven al papel de cada personaje (v1.182; por omisión, sí). */
    fun codexAutomatico(c: Almacenes): Boolean = p(c).getBoolean("codex_automatico", true)
    fun guardarCodexAutomatico(c: Almacenes, v: Boolean) { p(c).edit().putBoolean("codex_automatico", v).apply() }

    // ── Lo que hace solo cada uno (v1.281) ───────────────────────────────────────────────────────────

    /**
     * Lo que apagaste a cada personaje en su ficha (v1.281, [roidle.nucleo.LoQueHaceCadaUno]): nombre → interruptores. Se lee una vez y queda
     * aquí (el servicio lo mira cada segundo y el autopiloto no tiene un Context).
     */
    @Volatile var apagadasCache: Map<String, Set<String>>? = null
        private set
    private fun apagadas(c: Almacenes?): Map<String, Set<String>> = apagadasCache
        ?: c?.let { roidle.nucleo.LoQueHaceCadaUno.leer(p(it).getString("lo_de_cada_uno", null)).also { m -> apagadasCache = m } }.orEmpty()
    /** Lo que apagaste a [nombre] en su ficha (vacío = hace todo lo que está encendido en Ajustes). */
    fun apagadasDe(c: Almacenes?, nombre: String): Set<String> = apagadas(c)[roidle.nucleo.LoQueHaceCadaUno.clave(nombre)].orEmpty()
    /** Todo lo apagado por personaje (para decir debajo de cada interruptor de Ajustes a quién se le apagó). */
    fun apagadasDeTodos(c: Almacenes?): Map<String, Set<String>> = apagadas(c)
    /** Enciende ([hacer]) o apaga [parte] solo para [nombre]. */
    @Synchronized fun guardarDeCadaUno(c: Almacenes, nombre: String, parte: String, hacer: Boolean) {
        val m = roidle.nucleo.LoQueHaceCadaUno.cambiar(apagadas(c), nombre, parte, hacer)
        p(c).edit().putString("lo_de_cada_uno", roidle.nucleo.LoQueHaceCadaUno.escribir(m)).apply()
        apagadasCache = m
    }

    /** El interruptor [parte] de Ajustes › Lo que hace solo, el de todos ([LoQueHaceLaApp.encendida]). */
    fun general(c: Almacenes, parte: String): Boolean = LoQueHaceLaApp.encendida(c, parte)

    /**
     * Si [nombre] hace solo [parte] (v1.281): encendido en Ajustes y no apagado en su ficha. Sin nombre todavía (no conectó), lo de Ajustes.
     */
    fun haceSolo(c: Almacenes, parte: String, nombre: String): Boolean =
        roidle.nucleo.LoQueHaceCadaUno.hace(general(c, parte), apagadasDe(c, nombre), parte)

    // ── Actualizaciones de la app (v1.204) ───────────────────────────────────────────────────────────

    /** «Actualizar sola»: bajar cada versión nueva apenas sale e instalarla en un momento tranquilo (por omisión, sí). */
    fun actualizarSola(c: Almacenes): Boolean = p(c).getBoolean("actualizar_sola", true)
    fun guardarActualizarSola(c: Almacenes, v: Boolean) { p(c).edit().putBoolean("actualizar_sola", v).apply() }

    /** El APK de Releases que se bajó y no servía para instalarlo encima (su id y por qué): no se vuelve a bajar solo (v1.211). */
    fun apkRechazado(c: Almacenes): Pair<Long, String>? = p(c).let { x ->
        x.getLong("apk_rechazado", 0L).takeIf { it != 0L }?.let { it to x.getString("apk_rechazado_motivo", "").orEmpty() }
    }
    fun guardarApkRechazado(c: Almacenes, id: Long, motivo: String) {
        p(c).edit().putLong("apk_rechazado", id).putString("apk_rechazado_motivo", motivo).apply()
    }

    /** La versión que se instaló con el bot conectado (0 = ninguna) y cuándo: al estar, se vuelve a conectar sola. */
    fun reanudar(c: Almacenes): Pair<Int, Long> = p(c).let { it.getInt("reanudar_version", 0) to it.getLong("reanudar_en", 0L) }
    /** Se escribe ya (commit): enseguida Android cierra la app para instalar la versión nueva. */
    fun guardarReanudar(c: Almacenes, version: Int) {
        p(c).edit().putInt("reanudar_version", version).putLong("reanudar_en", System.currentTimeMillis()).commit()
    }

    /**
     * Cómo arrancaste la app la última vez: con «líder en navegador» (el nombre del líder y las cuentas elegidas) o con
     * la principal (null). Para que «Volver al automático» con la app parada arranque igual que antes.
     */
    fun modoExterno(c: Almacenes): Pair<String, Set<Int>>? = p(c).let { x ->
        x.getString("externo_lider", "")!!.takeIf { it.isNotBlank() }
            ?.let { it to x.getString("externo_ranuras", "")!!.split(',').mapNotNull { r -> r.trim().toIntOrNull() }.toSet() }
    }
    fun guardarModoExterno(c: Almacenes, lider: String, ranuras: Set<Int>) {
        p(c).edit().putString("externo_lider", lider).putString("externo_ranuras", ranuras.sorted().joinToString(",")).apply()
    }

    /**
     * El nombre del acompañante de [ranura] al soltarlo para jugarlo a mano. La ranura puede estar guardada con número o vacía (el
     * personaje se elige por su lugar): sin esto, al soltarlo su nombre dejaba de figurar entre los tuyos y el líder lo sacaba del grupo.
     */
    fun nombreAMano(c: Almacenes, ranura: Int): String = p(c).getString("a_mano_nombre_$ranura", "")!!
    fun guardarNombreAMano(c: Almacenes, ranura: Int, nombre: String) { p(c).edit().putString("a_mano_nombre_$ranura", nombre.trim()).apply() }

    fun aMano(c: Almacenes): AMano = p(c).let { x ->
        AMano(x.getString("a_mano_principal", "")!!, x.getString("a_mano_acompanantes", "")!!.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet())
    }
    fun guardarAMano(c: Almacenes, m: AMano) {
        p(c).edit().putString("a_mano_principal", m.principal).putString("a_mano_acompanantes", m.acompanantes.sorted().joinToString(",")).apply()
    }

    /**
     * El grupo que lleva la app por dentro (v1.292): el de la cuenta del lugar 0, que al conectar es el líder de tu primer grupo armado
     * ([roidle.nucleo.TusGrupos.conductora]). [Grupo.activo]: ese grupo se arma (2 cuentas o más); el nombre y las reglas son las suyas. [Grupo.lider]
     * va vacío: lo lleva ella. Los otros personajes tuyos y la diferencia de nivel para entrar son de todos los grupos. Lo de cada grupo está
     * en [reparto].
     */
    fun grupo(c: Almacenes): Grupo = p(c).let { x ->
        val r = reparto(c)
        val cuentas = Credenciales.lugaresGuardados(c)
        val n = r.lugar(0).takeIf { it in 1..roidle.nucleo.TusGrupos.GRUPOS && r.armado(it, cuentas) }
        val g = r.grupo(n ?: 1)
        Grupo(n != null, "", x.getString("g_otros", "")!!, g.expRepartida, g.botinComun, x.getInt("g_diferencia", 0).takeIf { it > 0 }, false, g.nombre)
            .also { expRepartidaCache = it.expRepartida; botinComunCache = it.botinComun }
    }

    /** Lo de antes de la v1.292 (Cómo juegan tus cuentas, Tu grupo), tal como se guardó: para pasarlo a [reparto] una vez. */
    private fun grupoDeAntes(c: Almacenes): Grupo = p(c).let { x ->
        Grupo(x.getBoolean("g_activo", false), x.getString("g_lider", "")!!, x.getString("g_otros", "")!!, x.getBoolean("g_exp", true), x.getBoolean("g_botin", true),
            x.getInt("g_diferencia", 0).takeIf { it > 0 }, x.getBoolean("g_independientes", false), x.getString("g_nombre", "")!!)
    }

    // ── Tus cuentas y tus grupos (v1.292) ──────────────────────────────────────────────────────────

    /** Lo último leído de [reparto] (el texto guardado y lo que dice): se lee cada segundo y el texto solo cambia desde Ajustes. */
    @Volatile private var repartoLeido: Pair<String, roidle.nucleo.TusGrupos.Reparto>? = null

    /**
     * Dónde juega cada cuenta (en un grupo, sola o apagada) y el nombre, el líder y las reglas de cada grupo ([roidle.nucleo.TusGrupos]). La
     * primera vez sale de lo de antes: «Juntos en grupo» pone a todas en el grupo 1 (las «Por su cuenta», solas), «Cada uno por su cuenta» a
     * todas solas y «Solo la principal» a la del lugar 0 sola y a las demás apagadas. Con la app recién instalada, todas en el grupo 1.
     */
    fun reparto(c: Almacenes): roidle.nucleo.TusGrupos.Reparto {
        val x = p(c)
        val t = x.getString("tg_reparto", null)
        if (t != null) {
            repartoLeido?.let { (texto, r) -> if (texto == t) return r }
            roidle.nucleo.TusGrupos.leer(t)?.let { r -> repartoLeido = t to r; return r }
        }
        val r = repartoDeAntes(c)
        guardarReparto(c, r)
        return r
    }

    private fun repartoDeAntes(c: Almacenes): roidle.nucleo.TusGrupos.Reparto {
        val x = p(c)
        val cuentas = Credenciales.lugaresGuardados(c)
        if (!x.contains("g_activo") && cuentas.all { it == 0 }) return roidle.nucleo.TusGrupos.Reparto()
        val g = grupoDeAntes(c)
        val nombres = (0 until roidle.nucleo.TusGrupos.CUENTAS).map { Credenciales.cuenta(c, it).personaje }
        val suya = listOf(false) + (0 until roidle.nucleo.TusGrupos.CUENTAS - 1).map { Credenciales.porSuCuenta(c, it) }
        return roidle.nucleo.TusGrupos.desdeAntes(g.activo, g.independientes, g.lider, nombres, suya, g.nombre, g.expRepartida, g.botinComun)
    }

    fun guardarReparto(c: Almacenes, r: roidle.nucleo.TusGrupos.Reparto) {
        val t = roidle.nucleo.TusGrupos.aTexto(r)
        repartoLeido = t to r
        p(c).edit().putString("tg_reparto", t).apply()
        grupo(c)
    }

    /** La dirección del otro teléfono de un grupo en dos en la red privada (v1.394, [roidle.nucleo.RedPrivada]); vacía si no se sabe. */
    fun direccionDelOtro(c: Almacenes): String = p(c).getString("tg_direccion_del_otro", "").orEmpty()
    fun guardarDireccionDelOtro(c: Almacenes, direccion: String) { p(c).edit().putString("tg_direccion_del_otro", direccion.trim()).apply() }

    /** Lo de todos los grupos (los otros personajes tuyos, la diferencia de nivel para entrar). */
    fun guardarDeTodosLosGrupos(c: Almacenes, otros: String, diferenciaEntrada: Int?) {
        p(c).edit().putString("g_otros", otros).putInt("g_diferencia", diferenciaEntrada ?: 0).apply()
    }

    @Volatile private var expRepartidaLeida = true
    @Volatile private var botinComunLeida = true
    /**
     * Lo último leído de «EXP en partes iguales» (para cálculos fuera de la pantalla). Con el grupo en dos teléfonos y las reglas puestas por el otro
     * (v1.385), las que dice el juego ([ConOtroTelefono.reglas]).
     */
    var expRepartidaCache: Boolean
        get() = ConOtroTelefono.expRepartida ?: expRepartidaLeida
        set(v) { expRepartidaLeida = v }
    /** Sin bolsa común, el botín lo recoge solo tu principal (los acompañantes no recogen). Con las reglas del otro teléfono, las del juego. */
    var botinComunCache: Boolean
        get() = ConOtroTelefono.botinComun ?: botinComunLeida
        set(v) { botinComunLeida = v }
    /** Lo último leído de [porSuCuenta] (v1.375), para el autopiloto. */
    @Volatile var porSuCuentaCache = false

    fun guardarGrupo(c: Almacenes, g: Grupo) {
        p(c).edit().putBoolean("g_activo", g.activo).putString("g_lider", g.lider).putString("g_otros", g.otros).putBoolean("g_exp", g.expRepartida).putBoolean("g_botin", g.botinComun).putInt("g_diferencia", g.diferenciaEntrada ?: 0)
            .putBoolean("g_independientes", g.independientes).putString("g_nombre", roidle.nucleo.NombreDelGrupo.limpio(g.nombre)).apply()
    }

    /**
     * [independientes] (v1.269): con el grupo apagado, los acompañantes igual se conectan y cada uno juega por su cuenta («Cada uno por su
     * cuenta»); con el grupo encendido no cuenta. [nombre] (v1.282, Ajustes › Tu grupo): el nombre del grupo; vacío = el del líder.
     */
    data class Grupo(val activo: Boolean, val lider: String, val otros: String, val expRepartida: Boolean, val botinComun: Boolean = true, val diferenciaEntrada: Int? = null,
                     val independientes: Boolean = false, val nombre: String = "") {
        val otrosNombres: Set<String> get() = otros.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        /** Cómo juegan tus cuentas (v1.269). */
        val modo: roidle.nucleo.ModoDeJuego get() = roidle.nucleo.CadaUno.modo(activo, independientes)
        /** Lo mismo con otro modo (el líder, los otros y el reparto quedan). */
        fun conModo(m: roidle.nucleo.ModoDeJuego) = copy(activo = m == roidle.nucleo.ModoDeJuego.JUNTOS, independientes = m == roidle.nucleo.ModoDeJuego.CADA_UNO)
    }
}
