package roidle.nucleo

import org.json.JSONObject

/** Paquetes del grupo (los del juego clásico y los propios del servidor, como el cliente del navegador). */
object GrupoPaquetes {
    const val CZ_RAGIDLE_GRUPO_ACAO = 4043   // {acao: convidar|chamar|responder-chamada|regras|preferencias}
    const val ZC_RAGIDLE_GRUPO = 4044        // estado: {eu:{souLider}, grupo:{membros:[…], exp, itens}}
    const val CZ_RAGIDLE_PEDIR_GRUPO = 4045
    const val CZ_RAGIDLE_LFG_ACAO = 4074     // {acao: teleportar} lleva hasta el líder
    const val ZC_RAGIDLE_CHAMADA = 4112      // el líder llama al grupo a su mapa
    const val CZ_MAKE_GROUP2 = 0x01e8
    const val CZ_PARTY_JOIN_REQ = 0x02c4
    const val ZC_PARTY_JOIN_REQ = 0x02c6     // invitación: GRID u32 + nombre del grupo (24)
    const val CZ_PARTY_JOIN_REQ_ACK = 0x02c7
    /** La respuesta del juego a una invitación, a quien invitó: nombre (24) + respuesta u32 ([RespuestaAInvitacion]). */
    const val ZC_RESPUESTA_INVITACION = 0x02c5
    /** La misma, en el paquete clásico: nombre (24) + respuesta u8. */
    const val ZC_RESPUESTA_INVITACION_CLASICA = 0x00fd
    /** Si este personaje rechaza las invitaciones por nombre: u8 (1 = las rechaza). */
    const val ZC_CONFIG_INVITACIONES = 0x02c9
    /** Lo que contesta el juego al crear un grupo con el paquete clásico: resultado u8 ([RespuestaAlCrear]; v1.285). */
    const val ZC_ACK_MAKE_GROUP = 0x00fa

    private fun json(id: Int, o: JSONObject): ByteArray {
        val b = o.toString().toByteArray(Charsets.UTF_8)
        val e = Escritor(4 + b.size).u16(id).u16(4 + b.size)
        b.forEach { e.u8(it.toInt() and 0xff) }
        return e.bytes()
    }

    fun pedirEstado(): ByteArray = Escritor(2).u16(CZ_RAGIDLE_PEDIR_GRUPO).bytes()
    fun accion(o: JSONObject): ByteArray = json(CZ_RAGIDLE_GRUPO_ACAO, o)
    fun invitar(nombre: String): ByteArray = accion(JSONObject().put("acao", "convidar").put("nome", nombre))
    fun llamar(): ByteArray = accion(JSONObject().put("acao", "chamar"))
    fun responderLlamada(pedido: Int, voy: Boolean): ByteArray = accion(JSONObject().put("acao", "responder-chamada").put("pedido", pedido).put("vai", voy))
    fun reglaExp(repartir: Boolean): ByteArray = accion(JSONObject().put("acao", "regras").put("exp", if (repartir) 1 else 0))
    /** Botín: 0 = quien lo recoge se lo queda · 1 = bolsa común. */
    fun reglaBotin(comun: Boolean): ByteArray = accion(JSONObject().put("acao", "regras").put("itens", if (comun) 1 else 0))
    /** El juego llama al grupo solo cuando el líder viaja. */
    fun reglaLlamarAlViajar(si: Boolean): ByteArray = accion(JSONObject().put("acao", "regras").put("chamaAoViajar", si))
    fun reglaDiferencia(niveles: Int): ByteArray = accion(JSONObject().put("acao", "regras").put("diferenca", niveles))
    /**
     * «Convites» de la ventana Grupo del juego (Ajustes): «Receber convites» o «Não receber». Con las invitaciones apagadas nadie puede
     * invitar a este personaje por nombre: quien lo intenta recibe el rechazo (v1.210).
     */
    fun recibirInvitaciones(si: Boolean): ByteArray = accion(JSONObject().put("acao", "preferencias").put("convites", si))
    /**
     * Crear grupo como la ventana de grupo del juego (privado, con contraseña: solo entran los invitados). Sin nombre, como el juego: no lo
     * manda y el juego usa el del personaje (v1.285).
     */
    fun crearComoElJuego(nombre: String, senha: String, diferencia: Int = 15): ByteArray =
        json(CZ_RAGIDLE_LFG_ACAO, JSONObject().put("acao", "criar").put("privado", true).put("senha", senha).put("diferenca", diferencia)
            .apply { NombreDelGrupo.limpio(nombre).takeIf { it.isNotEmpty() }?.let { put("nome", it) } })
    fun irAlLider(): ByteArray = json(CZ_RAGIDLE_LFG_ACAO, JSONObject().put("acao", "teleportar"))
    /** Ponerle contraseña al grupo (privado), como el candado de la ventana de grupos del juego. */
    fun contrasena(senha: String): ByteArray = json(CZ_RAGIDLE_LFG_ACAO, JSONObject().put("acao", "privacidade").put("privado", true).put("senha", senha))
    /** «Cerrado» (v1.379): el grupo sale del Buscador de Grupos y solo entra quien invita su líder por el nombre. */
    fun cerrar(): ByteArray = json(CZ_RAGIDLE_LFG_ACAO, JSONObject().put("acao", "fechar-anuncio"))
    /**
     * Pedir la lista de grupos (trae «meu.grupoId»). [filtros] (v1.385), los de la ventana del juego: el servidor los aplica antes de cortar la
     * lista («+N grupos fuera de la lista»), así que con ellos entran otros.
     */
    fun listarGrupos(filtros: Collection<String> = emptyList()): ByteArray = json(CZ_RAGIDLE_LFG_ACAO, JSONObject().put("acao", "listar")
        .apply { if (filtros.isNotEmpty()) put("filtros", JSONObject().also { f -> filtros.forEach { f.put(it, true) } }) })
    /** Entrar a un grupo con su número y su contraseña, como «Entrar» en la ventana de grupos (sin contraseña si es público). */
    fun entrar(grupoId: Long, senha: String): ByteArray =
        json(CZ_RAGIDLE_LFG_ACAO, JSONObject().put("acao", "entrar").put("grupoId", grupoId).apply { if (senha.isNotEmpty()) put("senha", senha) })
    /** Crear grupo: nombre (24), recoger cada quien (0) y reparto de objetos (0 = cada quien). */
    fun crear(nombre: String): ByteArray = Escritor(28).u16(CZ_MAKE_GROUP2).cadena(nombre.take(23), 24).u8(0).u8(0).bytes()
    /** Pasar la corona del grupo a la cuenta [aid] (CZ_CHANGE_GROUP_MASTER). */
    fun pasarCorona(aid: Long): ByteArray = Escritor(6).u16(2010).u32(aid).bytes()
    /**
     * Pedir la corona (v1.385), como el botón de la ventana Grupo cuando el líder falta: el juego lo deja si lleva 15 minutos fuera, les pregunta
     * a los demás (10 s; callar es que sí) y lo anula si el líder vuelve.
     */
    fun pedirCorona(): ByteArray = accion(JSONObject().put("acao", "pedir-coroa"))
    /** Sacar del grupo a la cuenta [aid] (CZ_REQ_EXPEL_GROUP_MEMBER: AID + nombre de 24). */
    fun expulsar(aid: Long, nombre: String): ByteArray = Escritor(30).u16(259).u32(aid).cadena(nombre.take(23), 24).bytes()
    /** Salir del grupo (CZ_REQ_LEAVE_GROUP), como el botón «Sair» del juego. */
    fun salir(): ByteArray = Escritor(2).u16(256).bytes()
    fun aceptar(grid: Long, si: Boolean): ByteArray = Escritor(7).u16(CZ_PARTY_JOIN_REQ_ACK).u32(grid).u8(if (si) 1 else 0).bytes()
}

/**
 * Un grupo de la ventana de grupos del juego (ZC_RAGIDLE_LFG_LISTA 4073: `grupos[]`, como la lista del cliente):
 * número, nombre (vacío = el juego usa el del líder), líder, si pide contraseña, si está cerrado y quiénes están. Desde la v1.385, también lo que
 * dice el juego de si este personaje puede entrar: [puede] (null = no lo dijo) y, si no, [recusa] (`fora-da-faixa`, `cheio`, `lider-offline`…);
 * [expulsado], si el líder lo sacó; [liderConectado], [lugares] libres (null = no lo dijo), los niveles que acepta y el [mapa] del líder.
 */
data class GrupoDeLaLista(val grupoId: Long, val nombre: String, val lider: String, val privado: Boolean, val cerrado: Boolean, val miembros: List<String>,
                          val puede: Boolean? = null, val recusa: String = "", val expulsado: Boolean = false, val liderConectado: Boolean = true,
                          val lugares: Int? = null, val nivelMin: Int? = null, val nivelMax: Int? = null, val mapa: String = "") {
    fun esDe(personaje: String) = personaje.isNotBlank() && (lider.equals(personaje.trim(), true) || miembros.any { it.equals(personaje.trim(), true) })

    companion object {
        fun leer(t: String): List<GrupoDeLaLista> = try {
            val a = JSONObject(t).optJSONArray("grupos")
            fun texto(o: JSONObject, k: String) = o.optString(k).takeIf { it.isNotBlank() && it != "null" }.orEmpty()
            (0 until (a?.length() ?: 0)).mapNotNull { a!!.optJSONObject(it) }.mapNotNull { g ->
                val id = g.optLong("grupoId", 0).takeIf { it > 0 } ?: return@mapNotNull null
                val ms = g.optJSONArray("membros")
                val faixa = g.optJSONObject("faixa")
                fun numero(o: JSONObject?, k: String) = o?.takeIf { it.has(k) && !it.isNull(k) }?.optInt(k, -1)?.takeIf { it >= 0 }
                GrupoDeLaLista(id, texto(g, "nome"), texto(g, "liderNome"), g.optBoolean("privado", false),
                    g.has("anunciado") && !g.optBoolean("anunciado", true),
                    (0 until (ms?.length() ?: 0)).mapNotNull { ms!!.optJSONObject(it)?.let { m -> texto(m, "nome").ifBlank { null } } },
                    if (g.has("podeEntrar") && !g.isNull("podeEntrar")) g.optBoolean("podeEntrar", true) else null, texto(g, "recusa"),
                    g.optBoolean("expulso", false), g.optBoolean("liderOnline", true), numero(g, "vagas"), numero(faixa, "minimo"), numero(faixa, "maximo"),
                    texto(g, "mapa"))
            }
        } catch (e: Exception) { emptyList() }
    }
}

/** La lista de grupos entera (v1.385): [omitidos], los que el juego dejó fuera porque no caben («+N grupos fuera de la lista»). */
data class ListaDeGrupos(val grupos: List<GrupoDeLaLista>, val omitidos: Int = 0) {
    companion object {
        fun leer(t: String): ListaDeGrupos =
            ListaDeGrupos(GrupoDeLaLista.leer(t), try { JSONObject(t).optInt("omitidos", 0).coerceAtLeast(0) } catch (e: Exception) { 0 })
    }
}

data class MiembroDeGrupo(val nombre: String, val mapa: String, val online: Boolean, val vivo: Boolean, val lider: Boolean, val yo: Boolean, val cuenta: Long = 0, val nivel: Int = 0, val canal: Int = 0,
    /** El personaje (`personagemId`): con él se reconoce su línea en el medidor del grupo (v1.208). 0 = el juego no lo dijo. */
    val personajeId: Long = 0,
    /** Su clase (`classe`, el número del juego: [SeguirBuild.CLASES]) y su HP máximo (`hpMaximo`), v1.385: lo que se sabe de quien juega en otro teléfono. */
    val clase: Int = 0, val hpMax: Int = 0) {
    /** Mapa y canal («prt_fild08@c2»): la EXP del grupo solo se reparte en el mismo mapa y el mismo canal. */
    val lugar: String get() = Lugar.de(mapa, canal)
}

/**
 * Quién tiene que poder entrar a un mapa para ir a cazarlo en grupo. Los mapas abren por nivel de base y el juego no
 * deja pasar al que no llega: el líder se iba (Santuario de Rachel 3 abre en el 65) y los demás se quedaban atrás.
 */
object AccesoDelGrupo {
    /**
     * El nivel del que menos tiene entre tú, tus acompañantes conectados ([companeros]: su nivel aunque en este momento
     * estén en otro mapa, caídos o reconectando) y los del grupo del juego que están en línea. Antes solo contaban los
     * que estaban en tu mismo mapa en ese instante, y bastaba que uno se atrasara para que se eligiera un mapa cerrado para él.
     */
    fun nivel(propio: Int, companeros: Collection<Int>, grupo: EstadoDeGrupo?): Int =
        (listOf(propio) + companeros + (grupo?.takeIf { it.enGrupo }?.miembros?.filter { !it.yo && it.online }?.map { it.nivel } ?: emptyList()))
            .filter { it > 0 }.minOrNull() ?: propio

    /** En qué nivel abre [mapa]: lo que diga el catálogo del servidor; si no, la wiki; si nadie lo sabe, 1. */
    fun abre(mapa: String, datos: DatosDelJuego, catalogo: Catalogo?): Int =
        catalogo?.mapa(mapa)?.nivelQueAbre?.takeIf { it > 0 } ?: datos.mapas[mapa]?.abre ?: 1

    fun entran(mapa: String, nivel: Int, datos: DatosDelJuego, catalogo: Catalogo?): Boolean = abre(mapa, datos, catalogo) <= nivel
}

/**
 * El apoyo puro que quedó fuera del reparto de EXP del grupo (v1.177, Angel: «el soporte no puede subir nivel como los demás en la plaza
 * de exp porque no hace daño, los demás lo dejan muy atrás»). Como no mata, con el grupo y sin reparto no gana nada y se atrasa cada vez
 * más (espadachín 49, magos 33 y 30, acólito 25). Caza por su cuenta, con Curar contra no muertos si lo tiene, hasta volver al rango.
 */
object ApoyoAtrasado {
    /**
     * Vuelve con el grupo al quedar a esto o menos del más alto: un nivel menos que [CoordinadorDeGrupo.DIFERENCIA_MAX], para no ir y venir
     * (v1.244: antes 12; con el reparto, el de abajo sube mucho más rápido que el de arriba: necesita mucha menos EXP por nivel).
     */
    const val VUELVE_A = 14

    /**
     * Si [nivel] quedó fuera del reparto: más de [CoordinadorDeGrupo.DIFERENCIA_MAX] por debajo del más alto de [delGrupo]. Entra solo
     * el apoyo puro ([apoyoPuro]); el que ya estaba ([estaba]) sigue hasta quedar a [VUELVE_A] o menos (al cazar solo su papel cambia).
     */
    fun atrasado(estaba: Boolean, apoyoPuro: Boolean, nivel: Int, delGrupo: List<Int>): Boolean {
        if (nivel <= 0) return estaba
        val mayor = delGrupo.filter { it > 0 }.maxOrNull() ?: return false
        val dif = mayor - nivel
        // Muy atrás (más de [MUY_ATRAS]: el que acaba de renacer, v1.185) sube aparte aunque ataque: si no, el grupo entero bajaba a los
        // mapas de nivel 1.
        return if (estaba) dif > VUELVE_A else dif > CoordinadorDeGrupo.DIFERENCIA_MAX && (apoyoPuro || dif > MUY_ATRAS)
    }

    /** Más de esto por debajo del más alto, cualquiera (no solo el apoyo) sube por su cuenta. */
    const val MUY_ATRAS = 30

    /**
     * Otro de tus personajes, para [nivelesDelReparto]: su nivel y si va con el grupo. [muyArriba]: va muy por encima de quien lleva el grupo
     * y sigue con él, apoyando ([Arriba.APOYA]) o sin saberse todavía si mata ([Arriba.ESPERA]), v1.314.
     */
    data class Otro(val nivel: Int?, val aparte: Boolean = false, val porSuCuenta: Boolean = false, val detenido: Boolean = false, val muyArriba: Boolean = false)

    /**
     * Los niveles con los que el juego mide la regla de los 15 niveles para un acompañante (v1.287): la principal ([principal]) y los otros
     * acompañantes que van con el grupo ([otros], sin él). No cuentan los que ya cazan aparte por el nivel ([Otro.aparte]), los que juegan
     * por su cuenta ([Otro.porSuCuenta]: salen del grupo del juego) ni los desconectados. Antes contaba el que juega por su cuenta: con la
     * principal en 44 y otro por su cuenta en 56, la Acólita de 38, solo apoyo, salía del grupo «18 niveles abajo» (eran 6) y cazaba sola,
     * atacando. Tampoco el que apoya desde muy arriba ([Otro.muyArriba], v1.314): no reparte con nadie, y con él contado los demás, a más de
     * 30 abajo, salían a cazar aparte.
     */
    fun nivelesDelReparto(principal: Int, otros: List<Otro>): List<Int> =
        listOf(principal) + otros.filter { !it.aparte && !it.porSuCuenta && !it.detenido && !it.muyArriba }.mapNotNull { it.nivel }

    /**
     * Por qué caza aparte un acompañante que juega con el grupo (v1.287), para su tarjeta: [estado], lo que hace (seguido del mapa), y
     * [mapa], quién eligió su mapa. Cazando aparte ataca aunque en el grupo solo apoye: antes su tarjeta decía «Apoyando al grupo» y su mapa,
     * «con el grupo», mientras cazaba sola atacando.
     */
    enum class Aparte(val estado: String, val mapa: String) {
        /** Fuera del reparto por el nivel: sube hasta quedar a [VUELVE_A] o menos del más alto. */
        ATRASADO("Sube aparte", "sube aparte por el nivel"),
        /** Muy por encima de quien lleva el grupo, que renació o es nuevo ([adelantado]). */
        ADELANTADO("Caza a su nivel", "a su nivel: quien lleva el grupo va muy abajo"),
        /** El mapa del grupo no le abre (su nivel no alcanza). */
        MAPA_CERRADO("Caza aparte", "el del grupo no le abre"),
    }

    /** Por qué caza aparte ([Aparte]); null si va con el grupo. [adelantado] también es [atrasado] (sale del grupo). */
    fun aparte(atrasado: Boolean, adelantado: Boolean, mapaCerrado: Boolean): Aparte? = when {
        adelantado -> Aparte.ADELANTADO
        atrasado -> Aparte.ATRASADO
        mapaCerrado -> Aparte.MAPA_CERRADO
        else -> null
    }

    /**
     * Si [nivel] (un acompañante) quedó muy por encima de la principal ([principal]): la principal renació (v1.200). Con ella a más de
     * [MUY_ATRAS] niveles abajo, el grupo bajaba con ella a los mapas de nivel 1 y nadie ganaba nada (sin reparto, los altos matan todo y
     * ella casi no sube). Caza por su cuenta en su nivel hasta que ella quede a [VUELVE_A] o menos ([estaba]: ya cazaba aparte). Desde la
     * v1.314, el que solo apoya se queda ([arriba]): no mata, y la principal se lleva la EXP entera de lo que mata.
     */
    fun adelantado(estaba: Boolean, nivel: Int, principal: Int): Boolean {
        if (nivel <= 0 || principal <= 0) return estaba
        val dif = nivel - principal
        return if (estaba) dif > VUELVE_A else dif > MUY_ATRAS
    }

    /**
     * Quien va muy por encima de quien lleva el grupo ([adelantado]) y qué hace (v1.314, [arriba]). Angel: «cree un personaje nuevo y de
     * acompañante le puse al bardo nivel 60 … el objetivo es que lo apoye (sin experiencia compartida, que el más nuevo mate y gane exp)
     * hasta tener su nivel». Antes todos salían a cazar a su nivel ([SALE]), también el que solo apoya. El que solo apoya no mata, y sin
     * reparto la EXP entera va para quien da el golpe final («Quem abate, leva», dice el juego): se queda apoyando ([APOYA]).
     */
    enum class Arriba {
        /** No va tan arriba: va con el grupo como cualquiera. */
        NO,
        /**
         * Todavía no se sabe si con el grupo solo apoya: sin su papel (al conectarse) o con el de quien caza sola (quien lleva el grupo está en
         * su plaza, o él en su prueba de clase). Sigue con el grupo, como [APOYA], hasta saberlo.
         */
        ESPERA,
        /** Solo apoya: sigue con el grupo. No cuenta para el reparto de los demás ([Otro.muyArriba]). */
        APOYA,
        /** Sale del grupo y caza a su nivel hasta quedar a [VUELVE_A] o menos ([adelantado]). */
        SALE,
    }

    /**
     * Qué hace [nivel] (un acompañante) con quien lleva el grupo en [principal] (v1.314, [Arriba]). A más de [MUY_ATRAS] por encima (o, si ya
     * estaba arriba, [estaba], hasta quedar a [VUELVE_A] o menos): el que con el grupo solo apoya ([soloApoya]; null = todavía no se sabe)
     * se queda, y el que mata sale. Sale también el que apoya si con él adentro los demás ([delGrupo], sin él) dejan de repartir la EXP
     * ([cortaElReparto]).
     */
    fun arriba(estaba: Arriba, soloApoya: Boolean?, expRepartida: Boolean, nivel: Int, principal: Int, delGrupo: List<Int>): Arriba {
        if (!adelantado(estaba != Arriba.NO, nivel, principal)) return Arriba.NO
        if (cortaElReparto(expRepartida, delGrupo)) return Arriba.SALE
        return when (soloApoya) {
            true -> Arriba.APOYA
            false -> Arriba.SALE
            null -> if (estaba == Arriba.NO) Arriba.ESPERA else estaba
        }
    }

    /**
     * Si con uno más, muy por encima, los de [delGrupo] dejan de repartir la EXP (v1.314): con la EXP repartida ([expRepartida]), dos o más a
     * [CoordinadorDeGrupo.DIFERENCIA_MAX] niveles o menos entre ellos. Uno solo, o a más de 15 entre ellos, no la reparten igual.
     */
    fun cortaElReparto(expRepartida: Boolean, delGrupo: List<Int>): Boolean {
        if (!expRepartida) return false
        val n = delGrupo.filter { it > 0 }
        return n.size >= 2 && n.max() - n.min() <= CoordinadorDeGrupo.DIFERENCIA_MAX
    }

    /** Qué parte de los monstruos de [mapa] (sin jefes, por cuántos hay) son no muertos: 0..1. Curar como ataque los hiere. */
    fun parteNoMuertos(mapa: String, datos: DatosDelJuego): Double {
        val sp = datos.mapas[mapa]?.spawn.orEmpty().mapNotNull { (id, n) -> datos.monstruos[id]?.takeIf { !it.jefe }?.let { it to n } }
        val total = sp.sumOf { it.second }
        return if (total <= 0) 0.0 else sp.filter { it.first.elemento == 9 }.sumOf { it.second }.toDouble() / total
    }

    /**
     * Dónde caza para subir, de [candidatos] (los mapas de su nivel que le abren y son seguros, en su orden): con Curar ([curar]) el que más
     * no muertos tiene, si al menos el 40 % lo son (ahí su bot usa Curar como ataque); si no, el primero.
     */
    fun mapaParaSubir(candidatos: List<String>, curar: Boolean, datos: DatosDelJuego): String? {
        if (curar) candidatos.filter { parteNoMuertos(it, datos) >= 0.4 }.maxByOrNull { parteNoMuertos(it, datos) }?.let { return it }
        return candidatos.firstOrNull()
    }
}

/**
 * Lo que el juego contesta a quien invitó a alguien al grupo ([GrupoPaquetes.ZC_RESPUESTA_INVITACION]); los números son los del juego
 * (los mismos textos que muestra su ventana de amigos). Antes de la v1.210 la app no lo leía: si la invitación rebotaba, el líder seguía
 * invitando cada 45 s sin saber por qué ese personaje no entraba nunca.
 */
object RespuestaAInvitacion {
    /** Ya está en otro grupo o tiene otra invitación esperando respuesta. */
    const val EN_OTRO_GRUPO = 0
    const val NO_ACEPTO = 1
    const val ENTRO = 2
    const val GRUPO_LLENO = 3
    const val MISMA_CUENTA = 4
    /** Tiene apagadas las invitaciones («Não receber» en la ventana Grupo del juego). */
    const val INVITACIONES_APAGADAS = 5
    const val NO_ESTA_EN_LINEA = 7
    const val MAPA_NO_DEJA = 8
    const val MI_MAPA_NO_DEJA = 9

    fun texto(codigo: Int, nombre: String): String = when (codigo) {
        EN_OTRO_GRUPO -> "$nombre ya está en otro grupo o tiene otra invitación esperando respuesta"
        NO_ACEPTO -> "$nombre no aceptó la invitación"
        ENTRO -> "$nombre entró al grupo"
        GRUPO_LLENO -> "el grupo está lleno"
        MISMA_CUENTA -> "$nombre es de la misma cuenta que alguien del grupo"
        INVITACIONES_APAGADAS -> "$nombre tiene apagadas las invitaciones de grupo del juego («No recibir»)"
        NO_ESTA_EN_LINEA -> "$nombre no está en línea"
        MAPA_NO_DEJA -> "en el mapa de $nombre no se puede invitar"
        MI_MAPA_NO_DEJA -> "en el mapa del líder no se puede invitar"
        else -> "el juego contestó $codigo a la invitación de $nombre"
    }

    /** Lee el paquete: el nombre y el número; null si no es uno de los dos paquetes de respuesta. */
    fun leer(p: Fragmento.Paquete): Pair<String, Int>? = try {
        val r = p.lector(variable = false)
        when (p.id) {
            GrupoPaquetes.ZC_RESPUESTA_INVITACION -> r.cadena(24).trim() to r.i32()
            GrupoPaquetes.ZC_RESPUESTA_INVITACION_CLASICA -> r.cadena(24).trim() to r.u8()
            else -> null
        }
    } catch (e: Exception) { null }
}

/**
 * Lo que contesta el juego al crear un grupo (v1.285). Con el paquete clásico, [GrupoPaquetes.ZC_ACK_MAKE_GROUP] con un número (los del cliente
 * del juego: 0 creado, 1 ya hay un grupo con ese nombre, 2 ya está en un grupo, 3 en ese mapa no se puede); como la ventana de grupos del juego,
 * ZC_RAGIDLE_LFG_RESULTADO (4072) con `acao: criar`, `ok` y, si no se pudo, el `motivo` en portugués. Antes la app no lo leía: con el nombre en
 * uso (los nombres de grupo no se repiten, y un grupo sigue hasta 24 h aunque no quede nadie conectado) el líder lo volvía a pedir cada 30 s con
 * el mismo nombre y el grupo no se armaba nunca.
 */
object RespuestaAlCrear {
    const val CREADO = 0
    const val NOMBRE_EN_USO = 1
    const val YA_EN_UN_GRUPO = 2
    const val MAPA_NO_DEJA = 3

    fun texto(codigo: Int): String = when (codigo) {
        CREADO -> "grupo creado"
        NOMBRE_EN_USO -> "ya existe un grupo con ese nombre"
        YA_EN_UN_GRUPO -> "ya estoy en un grupo"
        MAPA_NO_DEJA -> "en este mapa no se puede crear un grupo"
        else -> "el juego contestó $codigo"
    }

    /** El número del paquete clásico; null si no se puede leer. */
    fun leer(p: Fragmento.Paquete): Int? = try { p.lector(variable = false).u8() } catch (e: Exception) { null }

    /** Lo que contestó la ventana de grupos al crear: [ok] y, si no, el [motivo] tal como lo dice el juego. */
    data class DeLaVentana(val ok: Boolean, val motivo: String)

    /** ZC_RAGIDLE_LFG_RESULTADO: lo que contestó a `criar`, o null si es la respuesta a otra cosa. */
    fun deLaVentana(json: String): DeLaVentana? = try {
        val o = JSONObject(json)
        if (o.optString("acao") != "criar") null
        else DeLaVentana(o.optBoolean("ok", true), listOf("motivo", "texto").map { o.optString(it).trim() }.firstOrNull { it.isNotEmpty() && it != "null" }.orEmpty())
    } catch (e: Exception) { null }

    private val YA_EN_GRUPO = Regex("j[aá]\\s+(est[aá]|faz\\s+parte|tem|participa|pertence)[^.]{0,24}grupo", RegexOption.IGNORE_CASE)
    private val POR_EL_NOMBRE = Regex("\\bnome\\b|j[aá]\\s+existe|em\\s+uso|ofens|inv[aá]lid|proibid|impr[oó]pri|n[aã]o\\s+permitid|outro\\s+nome", RegexOption.IGNORE_CASE)

    /** ¿El motivo dice que ya está en un grupo? («Você já está em um grupo.») */
    fun porEstarEnGrupo(motivo: String): Boolean = YA_EN_GRUPO.containsMatchIn(motivo)

    /** ¿El motivo es el nombre? (en uso, ofensivo, inválido…; el juego lo dice en portugués) */
    fun porElNombre(motivo: String): Boolean = !porEstarEnGrupo(motivo) && POR_EL_NOMBRE.containsMatchIn(motivo)
}

/**
 * «Visibilidad en el Buscador de Grupos» (Grupo › Ajustes del juego, `grupo.visibilidade`; v1.379). El juego lo explica así: «Público: cualquiera
 * entra por el Buscador de Grupos», «Privado», quien tenga la contraseña, y «Cerrado: el grupo sale del Buscador de Grupos, y solo entra quien
 * invites por nombre. Cambiar no deshace el grupo. Solo el líder puede cambiarlo».
 */
object VisibilidadDelGrupo {
    const val PUBLICO = "publico"
    const val PRIVADO = "privado"
    const val CERRADO = "fechado"

    /** Lo que mandó el juego, si es una de las tres; si no, vacío (no lo dijo). */
    fun leer(t: String): String = t.trim().lowercase().takeIf { it == PUBLICO || it == PRIVADO || it == CERRADO }.orEmpty()

    /** Como lo dice el juego en español; vacío si no lo dijo. */
    fun texto(visibilidad: String): String = when (visibilidad) { PUBLICO -> "Público"; PRIVADO -> "Privado"; CERRADO -> "Cerrado"; else -> "" }

    /** Quién puede entrar solo con cada una. */
    fun quienEntra(visibilidad: String): String = when (visibilidad) {
        PUBLICO -> "entra cualquiera por el Buscador de Grupos"
        PRIVADO -> "entra quien tenga la contraseña o quien invite su líder"
        CERRADO -> "solo entra quien invite su líder"
        else -> ""
    }
}

/** El lugar de un personaje es mapa + canal: el juego escribe el canal en el mapa («@c2») o en un campo aparte. */
object Lugar {
    fun base(mapa: String) = mapa.removeSuffix(".gat").substringBefore('@').lowercase()
    fun canal(mapa: String, canal: Int = 0): Int =
        Regex("@c([1-9]\\d*)").find(mapa.removeSuffix(".gat"))?.groupValues?.get(1)?.toIntOrNull() ?: canal.takeIf { it > 0 } ?: 1
    fun de(mapa: String, canal: Int = 0): String = if (base(mapa).isBlank()) "" else base(mapa) + "@c" + canal(mapa, canal)
}

data class EstadoDeGrupo(
    val enGrupo: Boolean, val soyLider: Boolean, val miembros: List<MiembroDeGrupo>, val exp: Int?, val itens: Int?,
    val llamaAlViajar: Boolean? = null, val recado: String = "", val problemas: List<String> = emptyList(),
    /** Cuántos cuentan ahora para el reparto de EXP (null = el juego no lo dijo). */
    val elegibles: Int? = null,
    /** El bono del juego por número de elegibles (2 → 16 %…). */
    val bonoPorElegibles: Map<Int, Int> = emptyMap(),
    /** Rango de admisión, distinto del reparto de EXP; null si el servidor no lo informa. */
    val diferenciaEntrada: Int? = null,
    /** «Convites» de este personaje en la ventana Grupo del juego: false = nadie lo puede invitar por nombre; null = el juego no lo dijo. */
    val aceptaInvitaciones: Boolean? = null,
    /** Cómo se llama el grupo (`grupo.nome`, el título de la ventana Grupo del juego; v1.282). Vacío = el juego no lo dijo. */
    val nombre: String = "",
    /** Quién puede entrar solo al grupo ([VisibilidadDelGrupo], `grupo.visibilidade`; v1.379). Vacío = el juego no lo dijo. */
    val visibilidad: String = "",
    /** Si se puede pedir la corona del líder que falta (`grupo.coroa`; v1.385). Null = el juego no lo dijo (el líder está o la tiene este). */
    val corona: PedidoDeCorona? = null,
) {
    val lider: MiembroDeGrupo? get() = miembros.firstOrNull { it.lider }
    /** Diferencia de nivel entre el más alto y el más bajo (0 si el juego no dio niveles). */
    val diferenciaDeNivel: Int get() = miembros.map { it.nivel }.filter { it > 0 }.let { if (it.size < 2) 0 else it.max() - it.min() }

    /** Apoyo disponible solo entre miembros vivos, conectados y en el mismo mapa/canal confirmado. */
    fun apoyoDisponible(nombre: String): Boolean {
        val yo = miembros.firstOrNull { it.yo && it.online && it.vivo } ?: return false
        return enGrupo && yo.lugar.isNotBlank() && miembros.any { !it.yo && it.nombre.equals(nombre, true) && it.online && it.vivo && it.lugar == yo.lugar }
    }

    /** Cuántos más de su grupo están con este personaje: vivos, conectados y en su mapa y canal (v1.388; los que cuentan para Kihop). */
    val juntoAMi: Int get() {
        val yo = miembros.firstOrNull { it.yo && it.online && it.vivo } ?: return 0
        return if (!enGrupo || yo.lugar.isBlank()) 0 else miembros.count { !it.yo && it.online && it.vivo && it.lugar == yo.lugar }
    }

    companion object {
        fun leer(t: String): EstadoDeGrupo? = try {
            val o = JSONObject(t)
            val g = o.optJSONObject("grupo")
            val ms = g?.optJSONArray("membros")
            val miembros = (0 until (ms?.length() ?: 0)).mapNotNull { ms!!.optJSONObject(it) }.map { m ->
                MiembroDeGrupo(m.optString("nome"), m.optString("mapa"), m.optBoolean("online", true), m.optBoolean("vivo", true),
                    m.optBoolean("ehLider"), m.optBoolean("souEu"), m.optLong("contaId", m.optLong("aid", 0)),
                    m.optInt("nivel", m.optInt("nivelBase", 0)), m.optInt("canal", 0), m.optLong("personagemId", 0), m.optInt("classe", 0), m.optInt("hpMaximo", 0))
            }
            val chama = listOf(g, o.optJSONObject("regras"), g?.optJSONObject("regras")).firstOrNull { it != null && it.has("chamaAoViajar") }?.optBoolean("chamaAoViajar")
            val diferencia = listOf(g, g?.optJSONObject("regras"), o.optJSONObject("regras"), o).firstOrNull { it != null && it.has("diferenca") && !it.isNull("diferenca") }?.optInt("diferenca", -1)?.takeIf { it >= 0 }
            val probs = o.optJSONArray("problemas")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } } ?: emptyList()
            val rateio = o.optJSONObject("rateio") ?: g?.optJSONObject("rateio")
            val tabla = (o.optJSONArray("tabela") ?: g?.optJSONArray("tabela"))?.let { a ->
                (0 until a.length()).mapNotNull { a.optJSONObject(it) }.associate { it.optInt("elegiveis") to it.optInt("premio", it.optInt("bono")) }
            } ?: emptyMap()
            val eu = o.optJSONObject("eu")
            EstadoDeGrupo(g != null && miembros.isNotEmpty(), eu?.optBoolean("souLider") ?: miembros.any { it.yo && it.lider },
                miembros, g?.takeIf { it.has("exp") }?.optInt("exp"), g?.takeIf { it.has("itens") }?.optInt("itens"),
                chama, o.optString("recado").takeIf { it != "null" } ?: "", probs,
                rateio?.takeIf { it.has("elegiveis") }?.optInt("elegiveis"), tabla, diferencia,
                eu?.takeIf { it.has("aceitaConvites") && !it.isNull("aceitaConvites") }?.optBoolean("aceitaConvites"),
                g?.takeIf { it.has("nome") && !it.isNull("nome") }?.optString("nome")?.trim().orEmpty(),
                VisibilidadDelGrupo.leer(g?.optString("visibilidade").orEmpty()), PedidoDeCorona.leer(g?.optJSONObject("coroa")))
        } catch (e: Exception) { null }
    }
}

/**
 * Lo que dice el juego de pedir la corona cuando el líder falta (`grupo.coroa`; v1.385): lo ofrece ([ofrece]), cuánto lleva fuera y cuánto le falta
 * para poder pedirla (hacen falta 15 minutos), y si ya hay un pedido en curso.
 */
data class PedidoDeCorona(val ofrece: Boolean, val fueraMs: Long = 0, val faltaMs: Long = 0, val enCurso: Boolean = false) {
    /** Se puede pedir ahora. */
    val sePuede: Boolean get() = ofrece && faltaMs <= 0 && !enCurso

    companion object {
        fun leer(o: JSONObject?): PedidoDeCorona? = o?.let {
            PedidoDeCorona(it.optBoolean("mostrar", false), it.optLong("liderForaMs", 0), it.optLong("faltaMs", 0), it.optBoolean("emCurso", false))
        }
    }
}

/**
 * El nombre del grupo (v1.282, Angel: «quisiera poder seleccionar el nombre del grupo»). Como la ventana «Criar grupo» del juego: «Nome do
 * grupo», hasta [MAX] letras, y vacío usa el nombre del personaje que lo crea. El juego no deja cambiarle el nombre a un grupo ya armado (no
 * hay acción para eso): el líder lo rehace ([CoordinadorDeGrupo]).
 */
object NombreDelGrupo {
    /** Lo que deja escribir el juego («maxlength=23» en «Nome do grupo»). */
    const val MAX = 23

    /** Sin espacios de más y cortado como lo corta el juego. */
    fun limpio(nombre: String): String = nombre.trim().replace(Regex("\\s+"), " ").take(MAX).trim()

    /** [nombre] con « 2» y con « 3», que caben en lo que deja el juego: los que siguen si ese ya está en uso. */
    fun conNumero(nombre: String): List<String> = (2..3).map { n -> " $n".let { suf -> limpio(nombre.take(MAX - suf.length)) + suf } }

    /** El nombre con que se crea: el [elegido] o, vacío, el del [lider]. */
    fun para(elegido: String, lider: String): String = limpio(elegido).ifEmpty { limpio(lider) }

    /**
     * ¿El grupo que en el juego se llama [tiene] ya está como lo pediste? (v1.301) Con un nombre [elegido], si se llama así. Sin él (el del
     * líder, como la ventana «Criar grupo»), si se llama como alguno de tus [personajes] (al cambiar de líder el grupo no se rehace solo por
     * eso), con « 2» o « 3» (los que usa la app cuando ese está en uso: [CoordinadorDeGrupo.nombresParaCrear]) o como los de antes de la v1.268
     * («RO Idle …»). Otro nombre (el que borraste en la app, o uno puesto en el juego) no sirve: el líder lo rehace con el suyo.
     */
    fun sirve(tiene: String, elegido: String, personajes: Collection<String>): Boolean {
        val t = tiene.trim()
        if (t.isEmpty()) return true
        val e = limpio(elegido)
        if (e.isNotEmpty()) return t == e
        return personajes.map { limpio(it) }.filter { it.isNotEmpty() }
            .any { p -> (listOf(p, "RO Idle $p".take(MAX)) + conNumero(p)).any { it.trim().equals(t, ignoreCase = true) } }
    }
}

/** Grupo entre tus cuentas: quién es el líder (nombre de su personaje) y quiénes son los tuyos. */
data class ConfigDeGrupo(
    val activo: Boolean = false,
    val lider: String = "",
    val misPersonajes: Set<String> = emptySet(),
    /** EXP en partes iguales (lo pone el líder). */
    val expRepartida: Boolean = true,
    /** Botín en bolsa común (lo pone el líder). */
    val botinComun: Boolean = true,
    val liderExterno: Boolean = false,
    val diferenciaEntrada: Int? = null,
    /**
     * Los tuyos que juegas a mano (la app los soltó): siguen siendo tuyos (nunca se les saca del grupo), pero el líder no
     * los invita ni los llama; los mueves tú.
     */
    val aMano: Set<String> = emptySet(),
    /**
     * Los tuyos que cazan aparte por el nivel (v1.200): el apoyo que quedó más de 15 niveles abajo, el que renació, o los que quedaron
     * muy por encima de la principal que renació. Mientras alguien del grupo esté a más de 15 niveles del más alto, el juego no reparte
     * la EXP a nadie («ninguém divide nada»): salen del grupo, el líder no los invita ni los llama, y vuelven al quedar cerca.
     */
    val aparte: Set<String> = emptySet(),
    /**
     * Juega por su cuenta (v1.269, «Cada uno por su cuenta» o el acompañante marcado «Por su cuenta»): no sigue a nadie, no invita ni
     * acepta invitaciones, y sale del grupo del juego si está en uno con otro de tus personajes (el de cuando jugaban juntos: en grupo, el
     * bot del juego se va con el líder). Con un grupo de otros jugadores no se mete. Va con [activo] en false.
     */
    val independiente: Boolean = false,
    /**
     * El nombre del grupo que elegiste en la app (v1.282; desde la v1.292, Cuentas y grupos); vacío = el del líder, como la ventana «Criar grupo» del juego
     * («Vazio usa o nome do seu personagem»). Ver [NombreDelGrupo].
     */
    val nombre: String = "",
    /**
     * De los de [aparte], los que juegan por su cuenta (v1.287): para decir por qué faltan en el grupo («juega por su cuenta», no «caza aparte
     * por el nivel»).
     */
    val porSuCuenta: Set<String> = emptySet(),
    /**
     * Tus personajes que van en otro de tus grupos (v1.292, [TusGrupos]): el líder no los invita (van en [aparte]) ni los cuenta entre los que
     * faltan, y la invitación o la llamada de un grupo de ellos no se acepta (cada uno va con su líder).
     */
    val enOtroGrupo: Set<String> = emptySet(),
    /**
     * El personaje con que entró cada cuenta guardada la última vez (v1.379): es tuyo aunque su lugar esté en blanco o con un número y todavía no se
     * haya conectado. No se invita por estar aquí: solo sirve para no tomarlo por ajeno ([CoordinadorDeGrupo.ajenos]).
     */
    val vistos: Set<String> = emptySet(),
    /** El grupo va en dos teléfonos (v1.385, [TusGrupos.OtroTelefono]) y quién lo lleva, con su [contrasena], la misma en los dos. */
    val otroTelefono: TusGrupos.OtroTelefono = TusGrupos.OtroTelefono.NO,
    val contrasena: String = "",
    /**
     * Con el grupo en dos teléfonos, los personajes de este que van en él: los demás del grupo son del otro. Y [cabeza], el que va delante de los de
     * aquí: lleva el grupo cuando le toca a este teléfono ([lider] es a quien se sigue ahora, que puede ser del otro).
     */
    val deAqui: Set<String> = emptySet(),
    val cabeza: String = "",
    /**
     * A quiénes sacó la app del grupo cuando no iba en dos teléfonos (v1.385): los que ya no eran de aquí y seguían en él desconectados, como las cuentas
     * que pasaste al otro. El juego no los deja volver con la contraseña, solo invitados: los invita el que lo lleva.
     */
    val sacados: Set<String> = emptySet(),
) {
    /** El grupo va en dos teléfonos (v1.385): lo elegiste y tiene nombre y contraseña. */
    val compartido: Boolean get() = activo && otroTelefono != TusGrupos.OtroTelefono.NO && nombre.isNotBlank() && contrasena.isNotBlank()
    val loLlevaElOtro: Boolean get() = compartido && otroTelefono == TusGrupos.OtroTelefono.SE_UNE
    fun esDeAqui(nombre: String) = nombre.isNotBlank() && deAqui.any { it.equals(nombre.trim(), ignoreCase = true) }
    /**
     * La diferencia de nivel que admite el grupo de los dos teléfonos: la que pusiste o, sin ponerla, 15 con la EXP repartida (más, el juego no la
     * reparte) y todas con la EXP de quien mata, para que nadie quede fuera por su nivel.
     */
    val rangoEntreDos: Int get() = diferenciaEntrada ?: if (expRepartida) CoordinadorDeGrupo.DIFERENCIA_MAX else 98
    fun esCabeza(miNombre: String) = miNombre.isNotBlank() && cabeza.ifBlank { lider }.trim().equals(miNombre.trim(), ignoreCase = true)

    /** Sin la contraseña a la vista. */
    override fun toString(): String = "ConfigDeGrupo(activo=$activo, lider=$lider, nombre=«$nombre», mios=$misPersonajes, exp=$expRepartida, botin=$botinComun, " +
        "liderExterno=$liderExterno, diferencia=$diferenciaEntrada, aMano=$aMano, aparte=$aparte, independiente=$independiente, enOtroGrupo=$enOtroGrupo, " +
        "otroTelefono=$otroTelefono, deAqui=$deAqui, cabeza=$cabeza)"

    /** ¿Es uno de tus personajes, juegue como juegue? (v1.379: con el grupo, a mano, en otro de tus grupos o de una cuenta sin conectar.) */
    fun esConocido(nombre: String) = nombre.isNotBlank() && (esMio(nombre) || esAMano(nombre) || estaEnOtroGrupo(nombre) || esAparte(nombre) ||
        nombre.trim().equals(lider.trim(), ignoreCase = true) || vistos.any { it.trim().equals(nombre.trim(), ignoreCase = true) })
    fun esMio(nombre: String) = nombre.isNotBlank() && misPersonajes.any { it.equals(nombre.trim(), ignoreCase = true) }
    fun estaEnOtroGrupo(nombre: String) = nombre.isNotBlank() && enOtroGrupo.any { it.equals(nombre.trim(), ignoreCase = true) }
    fun juegaPorSuCuenta(nombre: String) = nombre.isNotBlank() && porSuCuenta.any { it.equals(nombre.trim(), ignoreCase = true) }
    fun esAMano(nombre: String) = nombre.isNotBlank() && aMano.any { it.equals(nombre.trim(), ignoreCase = true) }
    fun esAparte(nombre: String) = nombre.isNotBlank() && aparte.any { it.equals(nombre.trim(), ignoreCase = true) }
    fun soyLider(miNombre: String) = lider.isNotBlank() && lider.equals(miNombre.trim(), ignoreCase = true)

    companion object {
        /**
         * Nombres de personaje sin repetir: sin espacios de más y sin distinguir mayúsculas, y manda el primero que aparece (van primero
         * los que dio el juego). «1», «2»… son ranuras, no nombres. v1.210: el nombre escrito en una ranura («stravline », con el espacio
         * que deja el teclado) contaba aparte del que dio el juego; el líder podía invitar al mal escrito, el juego contestaba que no está
         * en línea y eso dejaba 10 min sin invitar al bueno.
         */
        fun unirNombres(vararg listas: Iterable<String>): Set<String> {
            val m = LinkedHashMap<String, String>()
            for (l in listas) for (n in l) { val t = n.trim(); if (t.isNotEmpty() && t.toIntOrNull() == null) m.putIfAbsent(t.lowercase(), t) }
            return LinkedHashSet(m.values)
        }

        /**
         * La config de la que sigue a [lider], la líder de otro de tus grupos, cuando la juegas a mano (v1.306; Angel: «si entro a una cuenta
         * manualmente del grupo 2, se disuelve el grupo»). La sigue como a la principal en el navegador ([liderExterno]: va a su mapa y su canal,
         * le devuelve la corona y entra a su grupo por la lista de grupos o su invitación) con el nombre ([nombre]) y las reglas de ese grupo, y
         * no sale de él. [estos]: las de ese grupo, la líder incluida; tus demás personajes, aparte y en otro grupo ([enOtros], [delPrimero]: el
         * de la cuenta del lugar 0). Antes jugaba sola ([independiente]) y salía del grupo del juego por estar con otra de tus cuentas: el grupo se
         * deshacía.
         */
        fun conLiderAMano(lider: String, mios: Set<String>, expRepartida: Boolean, botinComun: Boolean, nombre: String, estos: Set<String>,
                          aMano: Set<String>, delPrimero: Set<String>, enOtros: Set<String>, porSuCuenta: Set<String>, diferenciaEntrada: Int? = null): ConfigDeGrupo {
            fun dentro(n: String) = estos.any { it.trim().equals(n.trim(), ignoreCase = true) } || n.trim().equals(lider.trim(), ignoreCase = true)
            val suNombre = lider.trim()
            return ConfigDeGrupo(suNombre.isNotBlank(), suNombre, mios, expRepartida, botinComun, liderExterno = true, diferenciaEntrada = diferenciaEntrada,
                aMano = aMano.filter { !it.trim().equals(suNombre, ignoreCase = true) }.toSet(), aparte = mios.filter { !dentro(it) }.toSet(), nombre = nombre,
                porSuCuenta = porSuCuenta, enOtroGrupo = (delPrimero + enOtros).filter { !dentro(it) }.toSet())
        }
    }
}

/**
 * Lógica pura del grupo entre tus cuentas. El líder crea el grupo, invita a tus personajes que falten,
 * pone el reparto de EXP y, cuando se mueve de mapa, llama al grupo. Un miembro acepta solo
 * invitaciones de un grupo de tu líder y llamadas de tus personajes, y si el líder caza en otro mapa
 * se teletransporta hasta él. Nunca acepta nada de personajes que no sean tuyos.
 *
 * Con el grupo en dos teléfonos (v1.385, [ConfigDeGrupo.compartido]), parte del grupo vive en el otro: [enDosTelefonos].
 */
class CoordinadorDeGrupo(var config: ConfigDeGrupo = ConfigDeGrupo()) {
    sealed class Accion {
        object PedirEstado : Accion()
        /**
         * Crear el grupo con [nombre]: [comoElJuego], como la ventana de grupos del juego (privado, con contraseña); si no, con el paquete
         * clásico. Con cada nombre, el primer pedido como el juego y el siguiente con el clásico (v1.285: antes, tras dos pedidos, el clásico
         * para siempre).
         */
        data class Crear(val nombre: String, val comoElJuego: Boolean = true) : Accion()
        /** [otraVez]: es la misma invitación de hace un momento (v1.385, [ConfigDeGrupo.sacados]); no se dice en el registro. */
        data class Invitar(val nombre: String, val otraVez: Boolean = false) : Accion()
        data class ReglaExp(val repartir: Boolean) : Accion()
        data class ReglaDiferencia(val niveles: Int) : Accion()
        data class ReglaBotin(val comun: Boolean) : Accion()
        object LlamarAlViajar : Accion()
        object Llamar : Accion()
        data class PasarCorona(val cuenta: Long, val nombre: String) : Accion()
        data class IrAlLider(val mapa: String) : Accion()
        /** El teletransporte al líder falla: viajar a su mapa y canal directamente. */
        data class ViajarAlLider(val lugar: String) : Accion()
        data class Aviso(val texto: String) : Accion()
        /** Sacar a quien no es tuyo; [paraQue], lo que se gana (para el registro). [entroSolo]: nadie lo invitó, entró con el grupo en «Público». */
        data class Expulsar(val cuenta: Long, val nombre: String, val porque: String, val paraQue: String = "así vuelve la EXP repartida", val entroSolo: Boolean = false) : Accion()
        data class AvisoNivel(val texto: String) : Accion()
        /**
         * Estoy en un grupo donde no está tu líder (p. ej. el de un líder anterior): salir para entrar al suyo. [alDelLider] = false: no es
         * para entrar al de tu líder (caza aparte por el nivel, crea el suyo o juega por su cuenta; v1.269).
         */
        data class SalirDelGrupo(val porque: String, val alDelLider: Boolean = true) : Accion()
        /**
         * El líder le pone contraseña a su grupo para que los tuyos entren directo (sin depender de la invitación). [porPublico] (v1.379): porque
         * está en «Público» y así entra cualquiera.
         */
        data class PonerContrasena(val senha: String, val porPublico: Boolean = false) : Accion()
        /** «Cerrado» (v1.379): el juego no lo dejó en «Privado» y sigue en «Público». */
        object CerrarGrupo : Accion()
        object PedirListaDeGrupos : Accion()
        /** Buscar en el Buscador de Grupos el de los dos teléfonos, con estos filtros del juego (v1.385, [EntreTelefonos]). */
        data class BuscarElGrupo(val filtros: List<String>) : Accion()
        /** Pedir la corona: quien la tiene, del otro teléfono, lleva 15 minutos fuera del juego (v1.385). */
        data class PedirCorona(val de: String) : Accion()
        /** Entrar directo al grupo de tu líder (su número y su contraseña, que dejó en la app). */
        data class EntrarAlGrupo(val grupoId: Long, val senha: String, val lider: String) : Accion()
        /** Encender «Receber convites» en el juego: con las invitaciones apagadas, la de tu líder rebota sin llegar (v1.210). */
        object RecibirInvitaciones : Accion()
        /**
         * Contestar la invitación que quedó sin respuesta en el juego (se perdió en un cambio de mapa), que hace rebotar las nuevas con
         * «ya tiene una invitación esperando respuesta» (v1.210). [aceptar]: la del grupo de tu líder ([grid]), si se sabe cuál es.
         */
        data class SoltarInvitacion(val grid: Long, val aceptar: Boolean) : Accion()
    }

    companion object {
        const val DIFERENCIA_MAX = 15
        /** Por qué falta en el grupo quien lo juegas a mano y quien juega por su cuenta ([quienFalta]): lo elegiste tú, no es un problema. */
        const val FALTA_A_MANO = "la juegas a mano (no la invito)"
        const val FALTA_POR_SU_CUENTA = "juega por su cuenta (no la invito)"

        /**
         * Si [linea] (una de [quienFalta]) falta porque lo elegiste (v1.287): la juegas a mano o juega por su cuenta. Ajustes › Tu grupo no la
         * muestra como algo que falta; el diagnóstico, sí.
         */
        fun faltaPorEleccion(linea: String): Boolean = linea.endsWith(": $FALTA_A_MANO") || linea.endsWith(": $FALTA_POR_SU_CUENTA")
        /** Invitaciones que mandó tu líder (todas las cuentas viven en la misma app): nombre → cuándo. */
        fun invitacionReciente(nombre: String, ahora: Long) = invitados[nombre.trim().lowercase()]?.let { ahora - it in 0..15_000 } == true
        private val invitados = java.util.concurrent.ConcurrentHashMap<String, Long>()
        fun anotarInvitacion(nombre: String, ahora: Long) { invitados[nombre.trim().lowercase()] = ahora }
        fun meInvitoTuLider(miNombre: String, ahora: Long): Boolean = invitados[miNombre.trim().lowercase()]?.let { ahora - it in 0..90_000 } == true

        /**
         * Tus personajes que acaban de entrar directo al grupo (con la contraseña): el líder no los invita encima mientras tanto (v1.185;
         * el juego contestaba «essa pessoa já está num grupo»). Nombre → cuándo.
         */
        private val entradasDirectas = java.util.concurrent.ConcurrentHashMap<String, Long>()
        fun anotarEntradaDirecta(nombre: String, ahora: Long) { if (nombre.isNotBlank()) entradasDirectas[nombre.trim().lowercase()] = ahora }
        fun entrandoDirecto(nombre: String, ahora: Long): Boolean = entradasDirectas[nombre.trim().lowercase()]?.let { ahora - it in 0..30_000 } == true

        /** El grupo de tu líder para entrar directo: lo deja el líder (misma app), lo usan los demás. */
        data class Entrada(val lider: String, val grupoId: Long, val senha: String, val cuando: Long)

        /**
         * Las entradas publicadas, una por líder (v1.292: con dos grupos a la vez, cada líder deja la suya y los de su grupo entran a la de
         * su líder; antes había una sola y el segundo líder pisaba la del primero).
         */
        private val entradas = java.util.concurrent.ConcurrentHashMap<String, Entrada>()
        fun entradaDe(lider: String): Entrada? = if (lider.isBlank()) null else entradas[lider.trim().lowercase()]
        fun publicarEntrada(e: Entrada) { if (e.lider.isNotBlank()) entradas[e.lider.trim().lowercase()] = e }
        fun quitarEntrada(lider: String) { if (lider.isNotBlank()) entradas.remove(lider.trim().lowercase()) }

        /** La última entrada publicada (la de cualquier líder). Asignar una la publica para su líder; asignar null las borra todas. */
        var entrada: Entrada?
            get() = entradas.values.maxByOrNull { it.cuando }
            set(v) { if (v == null) entradas.clear() else publicarEntrada(v) }

        /**
         * Tus personajes que están adentro de una praça (cada praça es solo de quien entró): no se les sigue, ni llama, ni
         * invita mientras tanto; el grupo sigue cazando donde está y ellos vuelven solos al salir.
         */
        private val enPraca = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        fun anotarEnPraca(nombre: String, adentro: Boolean) { if (nombre.isNotBlank()) { if (adentro) enPraca += nombre.trim().lowercase() else enPraca -= nombre.trim().lowercase() } }
        fun estaEnPraca(nombre: String): Boolean = nombre.isNotBlank() && nombre.trim().lowercase() in enPraca
        /** Un mapa donde solo está quien entró: su plaza («praca_exp01») o un piso de la Torre sin Fin. */
        fun esSoloSuyo(mapa: String): Boolean = Lugar.base(mapa).startsWith("praca") || Torre.esMapaDeLaTorre(mapa)

        /** Quién está quieto en un mapa (listo para una invitación): nombre → desde cuándo; −1 = viajando o cambiando de servidor. */
        private val listos = java.util.concurrent.ConcurrentHashMap<String, Long>()
        fun anotarListo(nombre: String, desde: Long) { if (nombre.isNotBlank()) listos[nombre.trim().lowercase()] = desde }
        /** ¿Se le puede invitar ya? Si la app no sabe de él (no es una de sus cuentas), sí. */
        fun listoParaInvitar(nombre: String, ahora: Long): Boolean = listos[nombre.trim().lowercase()]?.let { it >= 0 && ahora - it >= 3_000 } ?: true

        /**
         * Cazando, sin viaje pendiente: lista para una invitación aunque el último viaje no haya llegado a ningún mapa (v1.210). Un viaje
         * que el juego rechazaba (canal lleno, teletransporte que no se pudo) la dejaba «viajando» para el líder, que no la invitaba más
         * hasta que cambiara de mapa por otra razón.
         */
        fun anotarQuieto(nombre: String, ahora: Long) {
            if (nombre.isBlank()) return
            val k = nombre.trim().lowercase()
            if ((listos[k] ?: return) < 0) listos[k] = ahora
        }

        /**
         * Lo último que el juego contestó a una invitación a cada uno de tus personajes ([RespuestaAInvitacion]): lo recibe el líder y,
         * como todas las cuentas viven en la misma app, el invitado se entera de qué le pasa (v1.210). Nombre → (número, cuándo).
         */
        private val respuestas = java.util.concurrent.ConcurrentHashMap<String, Pair<Int, Long>>()
        fun anotarRespuesta(nombre: String, codigo: Int, ahora: Long) { if (nombre.isNotBlank()) respuestas[nombre.trim().lowercase()] = codigo to ahora }
        fun respuesta(nombre: String): Pair<Int, Long>? = respuestas[nombre.trim().lowercase()]

        /** El número (GRID) del grupo de tu líder, de la última invitación suya que aceptó alguno de los tuyos: líder → número. */
        private val gruposDelLider = java.util.concurrent.ConcurrentHashMap<String, Long>()
        fun anotarGrupoDelLider(lider: String, grid: Long) { if (lider.isNotBlank() && grid > 0) gruposDelLider[lider.trim().lowercase()] = grid }
        fun grupoDelLiderConocido(lider: String): Long? = gruposDelLider[lider.trim().lowercase()]
    }

    /** Lo que dijo el juego al entrar ([GrupoPaquetes.ZC_CONFIG_INVITACIONES]): true = este personaje rechaza las invitaciones por nombre. */
    var rechazaInvitaciones: Boolean? = null
    private var ultimaPeticionInvitaciones = Long.MIN_VALUE / 2
    private var ultimaInvitacionSoltada = Long.MIN_VALUE / 2

    /** La contraseña que puso este líder (la de crear el grupo o la de [Accion.PonerContrasena]). */
    private var senhaPropia: String? = null
    private var ultimaContrasena = Long.MIN_VALUE / 2
    private var ultimaLista = Long.MIN_VALUE / 2
    private var ultimaEntrada = Long.MIN_VALUE / 2
    private var ultimoGrupoSolicitado: Long? = null
    private var reintentarEntradaDesde = 0L
    fun entradaRechazadaPorNivel(ahora: Long) {
        reintentarEntradaDesde = maxOf(reintentarEntradaDesde, ahora + 300_000)
    }
    /** Entradas directas seguidas que el juego no dejó ([entradaFallida]). */
    private var entradasFallidas = 0
    /**
     * El juego no dejó entrar al grupo de tu líder con su número y contraseña (ya no existe, cambió la contraseña, está lleno…): la
     * siguiente, en 1 min, 2, 4… hasta 30 (v1.212: antes, salvo por el nivel, cada 30 s mientras la entrada publicada valiera, hasta
     * 6 h, con dos líneas en el registro cada vez; p. ej. con la sesión del líder caída y su grupo deshecho).
     */
    fun entradaFallida(ahora: Long) {
        entradasFallidas++
        reintentarEntradaDesde = maxOf(reintentarEntradaDesde, ahora + minOf(60_000L shl (entradasFallidas - 1).coerceAtMost(5), 30 * 60_000L))
    }
    fun entradaLograda() { entradasFallidas = 0; reintentarEntradaDesde = 0L }
    private var faltanDesde = 0L
    private var diferenciaSolicitada: Int? = null

    /** Una contraseña nueva para el grupo (v1.379: con el azar criptográfico, como la de crearlo). */
    private fun contrasenaNueva() = (100000..999999).random(AzarSeguro.random).toString()

    /**
     * El grupo en «Público» (v1.379): cuántas veces seguidas se pidió cerrarlo y cuándo, si el último estado lo mostraba así, y los que no son
     * tuyos y estaban adentro mientras lo estuvo (entraron solos por el Buscador de Grupos), por cuenta.
     */
    private var vecesCerrado = 0
    private var ultimoCierre = Long.MIN_VALUE / 2
    private var estabaPublico = false
    private val entraronSolos = HashSet<Long>()

    /** ¿No es ninguno de tus personajes? (El líder del grupo no cuenta: si no es tuyo, se sale de su grupo.) */
    private fun noEsTuyo(m: MiembroDeGrupo) = !m.yo && !m.lider && m.nombre.isNotBlank() && !config.esConocido(m.nombre)

    /**
     * El grupo de tus cuentas no queda en «Público» (v1.379; Angel: «busca porque entraron 2 ajenos al grupo»). La app lo crea «Privado», con
     * contraseña, pero uno creado a mano en el juego («Público» viene marcado) o con el paquete clásico queda en «Público», y ahí entra
     * cualquiera de tu nivel por el Buscador de Grupos, sin invitación. Antes no se miraba: solo se le ponía contraseña si faltaba uno de los tuyos.
     *
     * Con contraseña (los tuyos entran con ella); si el juego lo sigue mostrando «Público», a la tercera, «Cerrado». La primera vez enseguida
     * y las siguientes a los 30 s, 1 min… hasta 10 min. El que ya está «Privado» o «Cerrado» no se toca. Y anota quiénes no son tuyos y entraron
     * mientras tanto (también los del primer estado ya cerrado: entraron justo antes): salen ([tic]). A quien invites tú con el grupo cerrado, no.
     */
    private fun cerrarElPublico(ahora: Long, estado: EstadoDeGrupo): Accion? {
        val dice = estado.visibilidad
        val publico = dice == VisibilidadDelGrupo.PUBLICO
        if (publico || (estabaPublico && dice.isNotEmpty())) estado.miembros.filter { noEsTuyo(it) && it.cuenta > 0 }.forEach { entraronSolos += it.cuenta }
        entraronSolos.retainAll(estado.miembros.map { it.cuenta }.toSet())
        if (dice.isEmpty()) return null
        estabaPublico = publico
        if (!publico) { vecesCerrado = 0; return null }
        val espera = if (vecesCerrado == 0) 0L else minOf(30_000L shl (vecesCerrado - 1).coerceAtMost(5), 600_000L)
        if (ahora - ultimoCierre < espera) return null
        vecesCerrado++; ultimoCierre = ahora; ultimaContrasena = ahora
        return if (vecesCerrado % 3 == 0) Accion.CerrarGrupo else Accion.PonerContrasena(senhaPropia ?: contrasenaNueva(), porPublico = true)
    }

    /**
     * Para el diagnóstico y Cuentas y grupos (v1.379): quiénes del grupo que lleva este personaje no son tuyos y qué pasa con ellos, y si está en
     * «Público». Null si está todo bien, si no es el líder o si no tiene grupo.
     */
    fun ajenos(miNombre: String, estado: EstadoDeGrupo?): String? {
        val c = config
        // (En dos teléfonos, los que no son de aquí son los del otro: lo dice [EntreTelefonos.nota]; v1.385.)
        if (!c.activo || c.compartido || miNombre.isBlank() || !c.soyLider(miNombre) || estado?.enGrupo != true || !estado.soyLider) return null
        val suyos = estado.miembros.filter { noEsTuyo(it) }
        val publico = estado.visibilidad == VisibilidadDelGrupo.PUBLICO
        if (suyos.isEmpty()) return if (publico) "está en «Público» y así entra cualquiera por el Buscador de Grupos: lo paso a «Privado», con contraseña" else null
        val quienes = suyos.map { it.nombre }.let { l -> if (l.size == 1) l[0] else l.dropLast(1).joinToString(", ") + " y " + l.last() }
        val salen = suyos.all { it.cuenta in entraronSolos }
        return "hay ${suyos.size} que no ${if (suyos.size == 1) "es tuyo" else "son tuyos"} ($quienes)" + when {
            salen -> ": ${if (suyos.size == 1) "entró" else "entraron"} por el Buscador de Grupos con el grupo en «Público»; ${if (suyos.size == 1) "lo saco" else "los saco"}" +
                if (publico) " y paso el grupo a «Privado», con contraseña" else ""
            else -> VisibilidadDelGrupo.texto(estado.visibilidad).takeIf { it.isNotEmpty() }?.let { "; el grupo está en «$it»: ${VisibilidadDelGrupo.quienEntra(estado.visibilidad)}" }.orEmpty()
        }
    }

    /** El grupo de tu líder en el navegador según la última lista de grupos del juego, y cuándo se vio. */
    var grupoDelLider: GrupoDeLaLista? = null
        private set
    private var grupoDelLiderVisto = Long.MIN_VALUE / 2
    private var ultimaListaExterna = Long.MIN_VALUE / 2
    private var intentosEntradaExterna = 0
    private var ultimoAvisoPrivado = Long.MIN_VALUE / 2

    /** Llegó la lista de grupos: con tu líder en el navegador, se busca su grupo (por su líder o porque él está dentro). */
    fun alVerGrupos(grupos: List<GrupoDeLaLista>, ahora: Long) {
        val c = config
        if (!c.liderExterno || c.lider.isBlank()) return
        grupoDelLider = grupos.firstOrNull { it.lider.equals(c.lider.trim(), true) } ?: grupos.firstOrNull { it.esDe(c.lider) }
        grupoDelLiderVisto = ahora
    }

    /** El líder creó su grupo con esta contraseña. */
    fun creadoConContrasena(senha: String) { senhaPropia = senha }
    fun contrasenaPuesta(senha: String) { senhaPropia = senha }

    /** Llegó «meu.grupoId» de la lista de grupos: si soy el líder elegido y sé la contraseña, la dejo para los míos. */
    fun alSaberMiGrupo(grupoId: Long, miNombre: String, soyLiderDelJuego: Boolean, ahora: Long) {
        val s = senhaPropia ?: return
        if (grupoId <= 0 || !soyLiderDelJuego || !config.soyLider(miNombre) || config.compartido) return
        publicarEntrada(Entrada(miNombre, grupoId, s, ahora))
    }

    private var ultimoPedido = 0L
    private var ultimoCrear = 0L
    private val ultimaInvitacion = HashMap<String, Long>()
    private var ultimaRegla = 0L
    private var ultimaReglaBotin = 0L
    private var ultimaLlamadaAlViajar = Long.MIN_VALUE / 2
    /** Nombres que el juego dijo que no están en línea: no se les invita por un rato. */
    private val desconectados = HashMap<String, Long>()

    /** El juego dijo que [nombre] no está en línea: no invitarlo en 10 min (y no retrasar a los demás). */
    fun noEstaEnLinea(nombre: String, ahora: Long) { desconectados[nombre.trim().lowercase()] = ahora }
    /** Cuántas veces seguidas se pidió crear el grupo, con cualquier nombre (vuelve a cero al estar en uno). */
    var intentosCrear = 0
        private set
    /**
     * Los nombres con que el juego no dejó crear el grupo (v1.285: ya hay uno con ese nombre, no lo acepta, o dos pedidos sin respuesta) y desde
     * cuándo: el líder prueba con el siguiente de [nombresParaCrear] y no vuelve a ese en 30 min (el grupo que lo tenía pudo deshacerse).
     */
    private val nombresRechazados = LinkedHashMap<String, Long>()
    /** El nombre del último pedido de crear el grupo, cuántas veces seguidas se pidió con él y cuántas el juego no contestó nada. */
    private var creandoCon = ""
    private var pedidosConEseNombre = 0
    private var sinRespuesta = 0
    /** El juego dijo «ya está en un grupo» sin que su estado lo muestre: cuántas veces seguidas y cuándo se salió de ese grupo la última vez. */
    private var yaEnGrupoSinVerlo = 0
    private var ultimaSalidaFantasma = Long.MIN_VALUE / 2
    /** Lo último que contestó el juego al pedir crear el grupo, en palabras, a qué nombre y cuándo (para el diagnóstico y Tu grupo; v1.285). */
    var respuestaAlCrear: String = ""
        private set
    private var respuestaAlCrearCon = ""
    private var respuestaAlCrearEn = Long.MIN_VALUE / 2
    /** Se dejó un nombre porque el juego no contestó a dos pedidos con él (hasta que conteste algo). */
    private var callado = false
    private var ultimaLlamada = Long.MIN_VALUE / 2
    private var mapaLlamado: String? = null
    private var destinoExterno = ""
    private var intentosExternos = 0
    private var siguienteViajeExterno = 0L
    private var ultimoIr = 0L
    private var ultimaCorona = 0L
    private val ultimaExpulsion = HashMap<Long, Long>()
    private var miembrosVistos: Set<String> = emptySet()
    private var expVista: Boolean? = null
    private var botinVisto: Boolean? = null
    private var ultimoAvisoNivel = Long.MIN_VALUE / 2
    private var ultimaSalida = Long.MIN_VALUE / 2
    private var fallosIr = 0
    private var esperarIrHasta = 0L
    /** El nombre que elegiste con que ya se intentó rehacer el grupo, cuántas veces y cuándo la última (v1.282). */
    private var rehacerCon = ""
    private var rehechos = 0
    private var ultimoRehacer = Long.MIN_VALUE / 2

    /** El juego no dejó teletransportarse al líder («não é possível teleportar…»). */
    fun falloIrAlLider(ahora: Long) { fallosIr++; if (fallosIr >= 4) { fallosIr = 0; esperarIrHasta = ahora + 300_000; avisoIr = true } }
    private var avisoIr = false

    /** Acaba de llegar a un mapa (con el líder): no seguirlo otra vez con un estado del grupo que aún es el de antes. */
    fun acabaDeLlegar(ahora: Long) { ultimoIr = ahora }

    /** El líder acaba de llegar a un mapa: la próxima revisión llama al grupo sin esperar. */
    fun forzarLlamada() { ultimaLlamada = Long.MIN_VALUE / 2; mapaLlamado = null; ultimoPedido = 0 }

    /**
     * Nombre con el que el líder crea el grupo: el que elegiste en la app (v1.282, [ConfigDeGrupo.nombre]) o, sin elegir, el de su personaje,
     * así los miembros reconocen la invitación (v1.268: antes «RO Idle Nombre», que los demás jugadores ven en la lista de grupos; esos se
     * siguen reconociendo, [nombreViejo]).
     */
    fun nombreDelGrupo(miNombre: String) = NombreDelGrupo.para(config.nombre, miNombre)

    /** Cómo se llama el grupo que la app crea a nombre de [quien], sin nombre elegido (el de su personaje, cortado como lo corta el juego). */
    private fun nombreDe(quien: String) = NombreDelGrupo.limpio(quien)

    /**
     * Con qué nombres prueba el líder crear el grupo, en orden (v1.285): el que elegiste (o, sin elegir, el de su personaje), el de su personaje y
     * el primero con « 2» y « 3». Los nombres de grupo no se repiten en el juego: si uno ya está en uso (un grupo viejo dura hasta 24 h aunque no
     * quede nadie conectado, o es de otro jugador) o el juego no lo acepta, va el siguiente. Cada uno cabe en lo que deja el juego ([NombreDelGrupo.MAX]).
     */
    fun nombresParaCrear(miNombre: String): List<String> {
        // En dos teléfonos (v1.385), solo los que el otro sabe buscar: el elegido y ese con « 2» y « 3».
        if (config.compartido) return EntreTelefonos.nombres(config.nombre)
        val base = nombreDelGrupo(miNombre)
        return (listOf(base, nombreDe(miNombre)) + NombreDelGrupo.conNumero(base)).filter { it.isNotBlank() }.distinctBy { it.lowercase() }
    }

    /** ¿El juego no dejó crear el grupo con [nombre] hace menos de 30 min? */
    private fun rechazado(nombre: String, ahora: Long) = nombresRechazados[nombre.trim().lowercase()]?.let { ahora - it < 30 * 60_000L } == true

    /** El próximo pedido de crear el grupo (v1.285): el primer nombre de [nombresParaCrear] que el juego no rechazó; si los rechazó todos, desde el primero. */
    private fun pedidoDeCrear(ahora: Long, miNombre: String): Accion.Crear {
        // Dos pedidos con el mismo nombre sin que el juego conteste nada (ni como la ventana del juego ni con el clásico): ese no sirve por ahora.
        if (creandoCon.isNotEmpty() && sinRespuesta >= 2 && !rechazado(creandoCon, ahora)) { nombresRechazados[creandoCon.lowercase()] = ahora; callado = true }
        nombresRechazados.entries.removeAll { ahora - it.value >= 30 * 60_000L }
        val candidatos = nombresParaCrear(miNombre)
        val nombre = candidatos.firstOrNull { !rechazado(it, ahora) } ?: run { nombresRechazados.clear(); candidatos.first() }
        if (!nombre.equals(creandoCon, true)) { creandoCon = nombre; pedidosConEseNombre = 0; sinRespuesta = 0 }
        creandoConDe = miNombre
        pedidosConEseNombre++; sinRespuesta++; intentosCrear++
        return Accion.Crear(nombre, comoElJuego = pedidosConEseNombre % 2 == 1)
    }

    /**
     * Lo que contestó el juego al pedido de crear el grupo (v1.285), con el paquete clásico ([RespuestaAlCrear]) o como la ventana de grupos
     * ([creado], [porElNombre], [yaEnGrupo] y el [motivo] en palabras). Si fue por el nombre, el siguiente pedido va enseguida con otro; si dice
     * que ya está en un grupo, se pide el estado. Devuelve qué hacer (o nada) y qué decir en el registro.
     */
    fun alCrear(ahora: Long, creado: Boolean, porElNombre: Boolean, yaEnGrupo: Boolean, motivo: String): Pair<List<Accion>, String> {
        val con = creandoCon
        // La misma respuesta por los dos caminos (la ventana de grupos y el paquete clásico) cuenta una vez.
        val clave = "$con|" + when { creado -> "creado"; yaEnGrupo -> "en-grupo"; porElNombre -> "nombre"; else -> "otro" }
        if (clave == claveAlCrear && ahora - respuestaAlCrearEn in 0..3_000) return emptyList<Accion>() to ""
        claveAlCrear = clave
        sinRespuesta = 0; callado = false
        val dijo = motivo.trim().trimEnd('.', ' ').ifBlank { "el juego no lo creó" }
        respuestaAlCrear = if (creado) "" else dijo
        respuestaAlCrearCon = con
        respuestaAlCrearEn = ahora
        if (creado) return listOf<Accion>(Accion.PedirEstado) to "Grupo: el juego creó el grupo" + (if (con.isNotEmpty()) " «$con»." else ".")
        if (yaEnGrupo) {
            yaEnGrupoSinVerlo++
            return listOf<Accion>(Accion.PedirEstado) to "Grupo: el juego no creó el grupo ($dijo). Pido el estado del grupo."
        }
        if (porElNombre && con.isNotEmpty()) {
            nombresRechazados[con.lowercase()] = ahora
            val otro = nombresParaCrear(creandoConDe).firstOrNull { !rechazado(it, ahora) }
            // Con otro nombre, el siguiente pedido va en unos segundos (no en los 30 s de entre pedidos).
            if (otro != null) ultimoCrear = minOf(ultimoCrear, ahora - 25_000)
            // En dos teléfonos (v1.385) ese nombre puede ser el del grupo que acaba de crear el otro: se mira la lista antes de armar otro.
            if (config.compartido) { enOtro.volverABuscar(); return emptyList<Accion>() to "Grupo: el juego no dejó crear el grupo con «$con» ($dijo); miro si lo creó el otro teléfono" +
                (if (otro != null) " y, si no, lo creo con «$otro»." else ".") }
            return emptyList<Accion>() to "Grupo: el juego no dejó crear el grupo con «$con» ($dijo); " +
                (if (otro != null) "lo creo con «$otro»." else "no dejó ninguno de los nombres que pruebo; los vuelvo a probar en 30 s. Puedes ponerle otro en Cuentas y grupos.")
        }
        return emptyList<Accion>() to "Grupo: el juego no creó el grupo" + (if (con.isNotEmpty()) " «$con»" else "") + " ($dijo). Lo vuelvo a pedir en 30 s."
    }
    /** El personaje del líder con que se armaron los nombres del último pedido (para elegir el siguiente al contestar el juego). */
    private var creandoConDe = ""
    private var claveAlCrear = ""

    /**
     * Para el diagnóstico y Tu grupo (v1.285): por qué el líder todavía no tiene grupo, o null si no es el líder, si tiene grupo o si aún no lo
     * pidió.
     */
    fun sinGrupo(ahora: Long, miNombre: String, estado: EstadoDeGrupo?): String? {
        val c = config
        if (!c.activo || miNombre.isBlank() || !c.soyLider(miNombre) || estado?.enGrupo == true || creandoCon.isEmpty()) return null
        val rechazados = nombresRechazados.filter { ahora - it.value < 30 * 60_000L }.keys
        // Lo que contestó a este nombre (lo de los anteriores ya lo dice «probó antes con»).
        val dijo = respuestaAlCrear.takeIf { it.isNotEmpty() && respuestaAlCrearCon.equals(creandoCon, true) && ahora - respuestaAlCrearEn < 10 * 60_000L }
        val antes = nombresParaCrear(miNombre).filter { it.lowercase() in rechazados && !it.equals(creandoCon, true) }
        return "todavía sin grupo: el líder lo pide con «$creandoCon» (" + (if (intentosCrear == 1) "1 pedido" else "$intentosCrear pedidos") + ")" +
            (if (dijo != null) "; el juego contestó: $dijo" else if (callado || sinRespuesta >= 2) "; el juego no contesta" else "") +
            (if (antes.isNotEmpty()) "; probó antes con " + antes.joinToString(", ") { "«$it»" } else "")
    }

    /**
     * El grupo armado se llama distinto del nombre que elegiste ([ConfigDeGrupo.nombre]; v1.282): el juego no deja cambiárselo, así que el líder
     * sale (los tuyos salen solos de un grupo sin él), lo crea con ese nombre y los vuelve a invitar. Dos veces como mucho por nombre y cada
     * 5 min (si el juego lo guarda de otra manera, no queda saliendo y entrando); no en medio de un mandado ni con el grupo trabado (yendo a la
     * Torre sin Fin o adentro: [tic] con `trabado`).
     *
     * Sin nombre elegido (v1.301), el del líder, como la ventana «Criar grupo»: si el grupo se llama de otra manera (el nombre que borraste en
     * la app), lo rehace con el suyo. Hasta la v1.298 no hacía nada y el grupo se quedaba con el nombre de antes. Sirven igual el nombre de
     * cualquiera de tus personajes (al cambiar de líder, el grupo no se rehace solo por eso), con « 2» o « 3» (los que usa cuando ese está
     * en uso) y el de antes de la v1.268 («RO Idle …»).
     */
    private fun rehacerPorElNombre(ahora: Long, estado: EstadoDeGrupo, ocupado: Boolean, miNombre: String): Accion? {
        val elegido = NombreDelGrupo.limpio(config.nombre)
        val tiene = estado.nombre.trim()
        if (tiene.isEmpty() || ocupado || !estado.soyLider) return null
        if (NombreDelGrupo.sirve(tiene, elegido, config.misPersonajes + config.lider + miNombre)) return null
        val quiero = elegido.ifEmpty { nombreDe(miNombre) }
        if (quiero.isEmpty() || tiene == quiero) return null
        // El juego no dejó crearlo con ese nombre hace poco (v1.285): salir sería quedarse sin grupo para volver a crearlo con otro.
        if (rechazado(quiero, ahora)) return null
        if (rehacerCon != quiero) { rehacerCon = quiero; rehechos = 0 }
        if (rehechos >= 2 || ahora - ultimoRehacer < 300_000) return null
        rehechos++; ultimoRehacer = ahora; ultimaSalida = ahora; ultimoCrear = 0
        val porque = if (elegido.isEmpty()) "el grupo se llama «$tiene» y en la app va sin nombre (el de su líder, «$quiero»)"
            else "el grupo se llama «$tiene» y elegiste «$quiero»"
        return Accion.SalirDelGrupo("$porque; el juego no deja cambiarle el nombre, así que lo vuelvo a crear", alDelLider = false)
    }

    /**
     * Para Cuentas y grupos y el diagnóstico (v1.301; Angel: «el principal quedó con el mismo nombre»): si el líder tiene grupo y no se llama como
     * lo pediste ([NombreDelGrupo.sirve]), qué pasa con el nombre: que lo vuelve a crear, que el juego no dejó crearlo con ese nombre hace poco
     * (ya hay otro grupo que se llama así: uno viejo dura hasta 24 h aunque no quede nadie, o es de otro jugador) y cuándo lo vuelve a probar,
     * o que ya lo volvió a crear dos veces y el juego lo deja con otro. Antes no se decía nada y el grupo seguía con el nombre de antes. Null si
     * no es el líder, si no tiene grupo o si el nombre ya sirve.
     */
    fun nombrePendiente(ahora: Long, miNombre: String, estado: EstadoDeGrupo?): String? {
        val c = config
        if (!c.activo || miNombre.isBlank() || !c.soyLider(miNombre) || estado?.enGrupo != true || !estado.soyLider) return null
        val tiene = estado.nombre.trim()
        val elegido = NombreDelGrupo.limpio(c.nombre)
        // En dos teléfonos (v1.385), con « 2» o « 3» sirve igual: el otro también lo busca así.
        if (c.compartido) return EntreTelefonos.variante(tiene, elegido)?.takeIf { it > 0 }?.let { "en el juego se llama «$tiene» (ya había otro grupo «$elegido»); el otro teléfono lo encuentra igual" }
        if (NombreDelGrupo.sirve(tiene, elegido, c.misPersonajes + c.lider + miNombre)) return null
        val quiero = elegido.ifEmpty { nombreDe(miNombre) }
        if (quiero.isEmpty() || tiene == quiero) return null
        val desde = "en el juego se llama «$tiene» y " + (if (elegido.isEmpty()) "en la app va sin nombre (el de su líder, «$quiero»)" else "le pusiste «$quiero»")
        nombresRechazados[quiero.lowercase()]?.takeIf { ahora - it < 30 * 60_000L }?.let { en ->
            val min = ((30 * 60_000L - (ahora - en) + 59_999L) / 60_000L).coerceAtLeast(1)
            return "$desde: el juego no dejó crearlo con ese nombre (puede que ya haya otro grupo que se llama así); lo vuelve a probar en $min min"
        }
        if (rehacerCon == quiero && rehechos >= 2) return "$desde: ya lo volvió a crear 2 veces y el juego lo deja con otro nombre; prueba con otro"
        return "$desde: el juego no deja cambiarle el nombre a un grupo armado, así que su líder lo vuelve a crear (las demás entran solas)"
    }

    /** Cómo se llamaba el grupo de la app hasta la v1.267, cortado como lo corta el juego: el que ya está armado sigue sirviendo. */
    private fun nombreViejo(nombre: String) = "RO Idle $nombre".take(23)

    /**
     * Por su cuenta (v1.269, [ConfigDeGrupo.independiente]): pide el estado del grupo cada minuto y, si está en un grupo con otro de tus
     * personajes, sale (como mucho una vez por minuto, y no en medio de un mandado). Antes, al dejar de jugar juntos, seguían en el grupo del
     * juego y el bot de cada uno se iba con el líder.
     */
    private fun porSuCuenta(ahora: Long, miNombre: String, estado: EstadoDeGrupo?, ocupado: Boolean): List<Accion> {
        if (miNombre.isBlank()) return emptyList()
        val out = ArrayList<Accion>()
        if (ahora - ultimoPedido >= 60_000) { ultimoPedido = ahora; out += Accion.PedirEstado }
        val mios = estado?.takeIf { it.enGrupo }?.miembros?.filter { !it.yo && config.esMio(it.nombre) }.orEmpty()
        if (mios.isNotEmpty() && !ocupado && ahora - ultimaSalida >= 60_000) {
            ultimaSalida = ahora
            out += Accion.SalirDelGrupo("juego por mi cuenta y estoy en un grupo con " + mios.joinToString(", ") { it.nombre }, alDelLider = false)
        }
        return out
    }

    /**
     * [seguirAlLider] = false: no se va con el líder (ni con el teletransporte ni viajando), p. ej. mientras hace sola su prueba
     * de clase; lo demás del grupo sigue igual. Así sus cuentas (intentos, esperas) no cambian y al volver lo sigue enseguida.
     * [trabado] (v1.282): el grupo no puede cambiar (la Torre sin Fin): no se rehace por el nombre.
     */
    fun tic(ahora: Long, miNombre: String, mapa: String, estado: EstadoDeGrupo?, ocupado: Boolean, seguirAlLider: Boolean = true,
            trabado: Boolean = false): List<Accion> {
        val c = config
        if (c.independiente) return porSuCuenta(ahora, miNombre, estado, ocupado)
        if (!c.activo || miNombre.isBlank()) return emptyList()
        if (c.compartido) enOtro.alVer(c, estado, ahora)
        val out = ArrayList<Accion>()
        // Más seguido en grupo (para moverse juntos enseguida).
        if (ahora - ultimoPedido >= (if (estado?.enGrupo == true) 10_000 else 30_000)) { ultimoPedido = ahora; out += Accion.PedirEstado }
        estado ?: return out
        // El mapa de la sesión se actualiza antes que la lista de miembros.
        // El líder elegido en el navegador puede ser miembro sin llevar la corona.
        if (c.liderExterno) {
            val jefe = estado.miembros.firstOrNull { !it.yo && it.nombre.equals(c.lider, true) }
            val destino = jefe?.takeIf { it.online && it.vivo }?.lugar.orEmpty()
            if (destino != destinoExterno) {
                destinoExterno = destino
                intentosExternos = 0
                siguienteViajeExterno = 0
            }
            if (destino.isNotEmpty() && mapa.isNotBlank() && destino != Lugar.de(mapa)) {
                if (seguirAlLider && !ocupado && ahora >= siguienteViajeExterno) {
                    val usarTraslado = jefe?.lider == true && intentosExternos == 0
                    out += if (usarTraslado) Accion.IrAlLider(Lugar.base(destino)) else Accion.ViajarAlLider(destino)
                    intentosExternos++
                    siguienteViajeExterno = ahora + if (intentosExternos >= 3) 120_000L else 15_000L
                }
                return out
            }
            if (destino.isNotEmpty()) {
                intentosExternos = 0
                siguienteViajeExterno = 0
            }
        }
        val base = Lugar.base(mapa)
        // Dónde estoy (mapa + canal): mejor lo que dice el juego de mí que lo que sé yo.
        val aqui = estado.miembros.firstOrNull { it.yo && it.online }?.lugar?.takeIf { it.isNotBlank() } ?: Lugar.de(mapa)
        // Caza aparte por el nivel (v1.200): fuera del grupo (si no, nadie recibe la EXP repartida) y sin seguir a nadie. Va antes que la
        // corona: si el juego se la dio a él, al salir pasa al siguiente miembro.
        if (c.esAparte(miNombre) && !c.soyLider(miNombre)) {
            if (estado.enGrupo && !ocupado && ahora - ultimaSalida >= 60_000) {
                ultimaSalida = ahora
                out += Accion.SalirDelGrupo("cazo aparte por el nivel: con más de $DIFERENCIA_MAX niveles de diferencia el juego no reparte la EXP a nadie del grupo", alDelLider = false)
            }
            return out
        }
        // El grupo en dos teléfonos (v1.385): la corona y el líder pueden estar en el otro, que esta app no ve.
        if (c.compartido) { enDosTelefonos(ahora, miNombre, base, aqui, estado, ocupado, seguirAlLider, trabado, out); return out }
        // El juego tiene de líder a este personaje, pero el líder elegido es otro de los tuyos: pasarle la corona. Esté donde esté, si
        // está conectado (la wiki: «a qualquer membro online, mesmo que ele esteja em outro mapa ou em outro canal»; v1.200: antes se
        // esperaba a que llegara al mismo mapa y canal, y si la corona caía en uno que caza aparte no se devolvía nunca).
        if (estado.enGrupo && estado.soyLider && !c.soyLider(miNombre)) {
            val nuevo = estado.miembros.firstOrNull { !it.yo && it.nombre.equals(c.lider, ignoreCase = true) }
            // Tu líder ni está en este grupo (es uno viejo que quedó a mi nombre): salir, para entrar al suyo.
            if (nuevo == null && c.lider.isNotBlank() && !ocupado && ahora - ultimaSalida >= 60_000) {
                ultimaSalida = ahora
                out += Accion.SalirDelGrupo("mando un grupo viejo donde no está tu líder ${c.lider}")
                return out
            }
            if (nuevo != null && nuevo.online && nuevo.cuenta > 0 && ahora - ultimaCorona >= 30_000) {
                ultimaCorona = ahora; out += Accion.PasarCorona(nuevo.cuenta, nuevo.nombre)
            }
            return out
        }
        if (c.soyLider(miNombre)) {
            if (!estado.enGrupo) {
                // Sin grupo: la contraseña y la entrada publicadas eran del anterior.
                senhaPropia = null
                diferenciaSolicitada = null
                quitarEntrada(miNombre)
                if (salirDelQueNoSeVe(ahora, ocupado, "para crear el mío", out)) return out
                if (ahora - ultimoCrear >= 30_000) { ultimoCrear = ahora; out += pedidoDeCrear(ahora, miNombre) }
                return out
            }
            // Ya hay grupo: el próximo que se cree vuelve a probar primero como la ventana del juego (con contraseña), con el primer nombre que el
            // juego no rechazó. Antes los intentos no volvían a cero y, tras dos grupos creados, todos salían con el paquete clásico.
            yaTieneGrupo()
            // Estoy en un grupo que manda otro que ya no va a pasar la corona (desconectado, no es tuyo o, v1.292, lleva otro de tus grupos): salir
            // y crear el mío.
            val jefe = estado.lider
            if (!estado.soyLider && jefe != null && !jefe.yo && (!jefe.online || !c.esMio(jefe.nombre) || c.estaEnOtroGrupo(jefe.nombre)) && !ocupado &&
                ahora - ultimaSalida >= 60_000) {
                ultimaSalida = ahora; ultimoCrear = 0
                out += Accion.SalirDelGrupo("el grupo lo manda ${jefe.nombre}, " + (if (!jefe.online) "que está desconectado" else if (!c.esMio(jefe.nombre)) "que no es tuyo"
                    else "que lleva otro de tus grupos") + "; creo el mío", alDelLider = false)
                return out
            }
            // Se llama distinto del nombre que elegiste (v1.282): rehacerlo con ese nombre.
            rehacerPorElNombre(ahora, estado, ocupado || trabado, miNombre)?.let { out += it; return out }
            // En «Público» entra cualquiera (v1.379): se le pone contraseña. Yendo a la Torre sin Fin o adentro, no (el grupo no puede cambiar).
            if (estado.soyLider && !trabado) cerrarElPublico(ahora, estado)?.let { out += it }
            rangoDeEntrada(estado, out)
            val dentro = quienesEstan(estado)
            // Quien ya no es tuyo y estorba el reparto (desconectado, o fuera del rango de nivel) se saca del grupo:
            // mientras siga dentro, aunque esté desconectado, el juego no deja la EXP repartida.
            if (estado.soyLider) {
                val niveles = estado.miembros.filter { (c.esMio(it.nombre) || it.yo) && !c.esAparte(it.nombre) }.map { it.nivel }.filter { it > 0 }
                // Al que juegas a mano tampoco: al soltarlo queda unos segundos desconectado (hasta que entras con él en el navegador)
                // y antes el líder lo sacaba del grupo ahí mismo si no figuraba entre los tuyos.
                estado.miembros.filter { !it.yo && !it.lider && !c.esMio(it.nombre) && !c.esAMano(it.nombre) && it.cuenta > 0 }.forEach { m ->
                    val fueraDeRango = m.nivel > 0 && niveles.isNotEmpty() && (niveles.any { kotlin.math.abs(it - m.nivel) > DIFERENCIA_MAX })
                    // El que entró solo con el grupo en «Público» (v1.379): sale, aunque esté conectado y en rango.
                    val entroSolo = m.cuenta in entraronSolos
                    val porque = when { entroSolo -> "no es tuyo: entró por el Buscador de Grupos con el grupo en «Público»"
                        !m.online -> "ya no está en la app y sigue en el grupo desconectado"; fueraDeRango && c.expRepartida -> "está a más de $DIFERENCIA_MAX niveles"; else -> null }
                    if (porque != null && ahora - (ultimaExpulsion[m.cuenta] ?: 0L) >= 30_000) {
                        ultimaExpulsion[m.cuenta] = ahora
                        out += if (entroSolo) Accion.Expulsar(m.cuenta, m.nombre, porque, "así la EXP y el botín quedan entre los tuyos", entroSolo = true) else Accion.Expulsar(m.cuenta, m.nombre, porque)
                    }
                }
                // Entre los tuyos (al que no es tuyo ya se le saca arriba; el que caza aparte ya está saliendo).
                avisarDiferencia(estado.miembros.filter { (it.yo || c.esMio(it.nombre)) && it.nivel > 0 && !c.esAparte(it.nombre) }, ahora, out)
            }
            // Invitar a los tuyos que falten (cada 45 s: si estaban en otro grupo, salen y entran pronto), menos a los que
            // el juego dijo que no están en línea (10 min).
            // (Cada nombre una vez, como lo dio el juego: ver [ConfigDeGrupo.unirNombres].)
            val faltan = c.misPersonajes.map { it.trim() }.distinctBy { it.lowercase() }
                .filter { it.isNotEmpty() && !it.equals(miNombre, true) && it.lowercase() !in dentro && !c.esAMano(it) && !c.esAparte(it) }
            invitar(faltan, ahora, out)
            // Entrada directa (por si la invitación se pierde): contraseña conocida y el número del grupo, para los tuyos.
            if (estado.soyLider && faltan.isNotEmpty()) {
                if (faltanDesde == 0L) faltanDesde = ahora
                val e = entradaDe(miNombre)
                val publicada = e != null && senhaPropia == e.senha
                if (!publicada && ahora - faltanDesde >= 20_000) {
                    if (senhaPropia == null && ahora - ultimaContrasena >= 300_000) {
                        ultimaContrasena = ahora
                        out += Accion.PonerContrasena(contrasenaNueva())
                    } else if (senhaPropia != null && ahora - ultimaLista >= 30_000) {
                        ultimaLista = ahora; out += Accion.PedirListaDeGrupos
                    }
                }
            } else faltanDesde = 0L
            // (Los niveles, solo entre los tuyos: al que no es tuyo y estorba se le saca del grupo en este mismo paso.)
            pedirReglas(estado, estado.miembros.filter { (it.yo || c.esMio(it.nombre)) && !c.esAparte(it.nombre) }.map { it.nivel }.filter { it > 0 }, ahora, out)
            llamarAlViajar(estado, ahora, out)
            // Llama cuando hay alguno de los tuyos conectado en otro mapa (una vez por mapa, y no seguido).
            // Si el juego ya llama al grupo al viajar, no se llama a mano (el juego pide esperar 30 s entre llamadas).
            // (No al que está en su praça: ahí entra solo y el grupo no lo saca.)
            llamar(estado, estado.miembros.any { !it.yo && it.online && c.esMio(it.nombre) && !c.esAMano(it.nombre) && !c.esAparte(it.nombre) && it.lugar != aqui && !estaEnPraca(it.nombre) },
                base, ocupado, ahora, out)
        } else {
            // Lo que el juego contestó a la última invitación de tu líder (la recibe él; todas las cuentas viven en esta app). v1.210.
            if (!estado.enGrupo) poderSerInvitada(ahora, miNombre, estado, out)
            // Sin grupo: entrar directo al de tu líder si dejó su número y contraseña en la app (cada 30 s).
            val e = entradaDe(c.lider)
            if (!estado.enGrupo && e != null && ahora - e.cuando < 6 * 3_600_000L && !ocupado && !invitacionReciente(miNombre, ahora) && ahora - ultimaEntrada >= 30_000 &&
                (e.grupoId != ultimoGrupoSolicitado || ahora >= reintentarEntradaDesde)) {
                if (e.grupoId != ultimoGrupoSolicitado) { reintentarEntradaDesde = 0; entradasFallidas = 0 }
                ultimoGrupoSolicitado = e.grupoId
                ultimaEntrada = ahora
                out += Accion.EntrarAlGrupo(e.grupoId, e.senha, e.lider)
                return out
            }
            // En un grupo sin tu líder (el de un líder anterior que quedó dentro, o uno ajeno): salir, así su invitación
            // entra (el juego no deja estar en dos grupos) y quedan en el mismo grupo para curar, buffs y EXP.
            if (estado.enGrupo && c.lider.isNotBlank() && estado.miembros.none { it.nombre.equals(c.lider, ignoreCase = true) } &&
                !ocupado && ahora - ultimaSalida >= 60_000) {
                ultimaSalida = ahora
                val de = estado.lider?.nombre?.let { " de $it" } ?: ""
                out += Accion.SalirDelGrupo("estoy en el grupo$de y tu líder ${c.lider} no está ahí")
                return out
            }
            if (c.liderExterno) {
                if (estado.enGrupo) { intentosEntradaExterna = 0; return out }
                if (ocupado) return out
                // Sin grupo: buscar el de tu líder en la lista de grupos del juego (cada 30 s). Si es público se entra
                // directo, como «Entrar no grupo»; si pide contraseña o está cerrado, que te invite (se acepta su grupo
                // aunque se llame como sea). Tras 3 intentos sin entrar (p. ej. el nivel no le alcanza), cada 5 min.
                val g = grupoDelLider?.takeIf { ahora - grupoDelLiderVisto < 60_000 }
                if (g != null && !g.privado && !g.cerrado && ahora >= reintentarEntradaDesde &&
                    ahora - ultimaEntrada >= (if (intentosEntradaExterna >= 3) 300_000L else 30_000L)) {
                    ultimaEntrada = ahora; intentosEntradaExterna++
                    out += Accion.EntrarAlGrupo(g.grupoId, "", c.lider)
                } else if (g != null && (g.privado || g.cerrado) && ahora - ultimoAvisoPrivado >= 600_000) {
                    ultimoAvisoPrivado = ahora
                    out += Accion.Aviso("el grupo de ${c.lider} es ${if (g.cerrado) "cerrado" else "privado"}: invítame desde el navegador (acepto la invitación de su grupo).")
                }
                if (ahora - ultimaListaExterna >= 30_000) { ultimaListaExterna = ahora; out += Accion.PedirListaDeGrupos }
                return out
            }
            val l = estado.lider ?: return out
            // Solo se teletransporta al líder del juego si es el líder elegido (si no, iría con el equivocado).
            if (estado.enGrupo && c.esMio(l.nombre) && l.nombre.equals(c.lider, ignoreCase = true) && l.online && !l.yo) seguirA(l, aqui, ahora, ocupado, seguirAlLider, out)
        }
        return out
    }

    // ── Los pasos de [tic] y de [enDosTelefonos] ─────────────────────────────────────────────────

    /**
     * El juego dijo dos veces que ya está en un grupo y su estado no lo muestra (v1.285): salir de ese grupo que no se ve, [paraQue] (cada 5 min
     * como mucho).
     */
    private fun salirDelQueNoSeVe(ahora: Long, ocupado: Boolean, paraQue: String, out: MutableList<Accion>): Boolean {
        if (yaEnGrupoSinVerlo < 2 || ocupado || ahora - ultimaSalidaFantasma < 300_000) return false
        yaEnGrupoSinVerlo = 0; ultimaSalidaFantasma = ahora; ultimaSalida = ahora; ultimoCrear = ahora - 25_000
        out += Accion.SalirDelGrupo("el juego dice que ya estoy en un grupo, pero no me lo muestra; salgo de ese $paraQue", alDelLider = false)
        return true
    }

    private fun yaTieneGrupo() { intentosCrear = 0; creandoCon = ""; pedidosConEseNombre = 0; sinRespuesta = 0; yaEnGrupoSinVerlo = 0; respuestaAlCrear = "" }

    /** La diferencia de nivel que admite el grupo. Una solicitud por cambio: no insistir si el servidor rechaza o no confirma el rango. */
    private fun rangoDeEntrada(estado: EstadoDeGrupo, out: MutableList<Accion>) {
        val rango = if (config.compartido) config.rangoEntreDos else config.diferenciaEntrada
        if (!estado.soyLider || rango == diferenciaSolicitada) return
        diferenciaSolicitada = rango
        if (rango == null || rango == estado.diferenciaEntrada) return
        // En dos teléfonos (v1.385) no se achica si alguien queda fuera: el juego lo saca, y los del otro no volverían sin una invitación.
        if (config.compartido && rango < (estado.diferenciaEntrada ?: 0) && estado.diferenciaDeNivel > rango) return
        out += Accion.ReglaDiferencia(rango)
    }

    /** Los nombres de los que están. Si cambiaron ellos o las reglas que pusiste, las reglas se piden enseguida, sin esperar el minuto. */
    private fun quienesEstan(estado: EstadoDeGrupo): Set<String> {
        val dentro = estado.miembros.map { it.nombre.trim().lowercase() }.toSet()
        // Cambió quién está: si salió quien estorbaba, la EXP repartida vuelve ya.
        if (dentro != miembrosVistos) { miembrosVistos = dentro; ultimaRegla = 0; ultimaReglaBotin = 0 }
        if (config.expRepartida != expVista) { expVista = config.expRepartida; ultimaRegla = 0 }
        if (config.botinComun != botinVisto) { botinVisto = config.botinComun; ultimaReglaBotin = 0 }
        return dentro
    }

    /** Con la EXP repartida y más de 15 niveles entre [estos], el juego no la reparte: se avisa cada 5 min. */
    private fun avisarDiferencia(estos: List<MiembroDeGrupo>, ahora: Long, out: MutableList<Accion>) {
        val dif = if (estos.size < 2) 0 else estos.maxOf { it.nivel } - estos.minOf { it.nivel }
        if (!config.expRepartida || dif <= DIFERENCIA_MAX || ahora - ultimoAvisoNivel < 300_000) return
        ultimoAvisoNivel = ahora
        val alto = estos.maxBy { it.nivel }; val bajo = estos.minBy { it.nivel }
        out += Accion.AvisoNivel("${alto.nombre} (${alto.nivel}) y ${bajo.nombre} (${bajo.nivel}) se llevan $dif niveles: con más de $DIFERENCIA_MAX el juego no reparte la EXP. Saca a uno del grupo o sube al bajo.")
    }

    private fun invitar(faltan: List<String>, ahora: Long, out: MutableList<Accion>) = faltan.forEach { n ->
        val k = n.lowercase()
        val fallo = desconectados[k]
        if (fallo != null && ahora - fallo < 600_000) {
            if ((listos[k] ?: -1L) <= fallo || !listoParaInvitar(n, ahora)) return@forEach
            desconectados.remove(k)
            ultimaInvitacion.remove(k)
        }
        // No a quien está viajando o cambiando de servidor: la invitación se pierde y queda «pendiente» en el juego. Tampoco al que
        // está entrando directo con la contraseña.
        if (!listoParaInvitar(n, ahora) || entrandoDirecto(n, ahora)) return@forEach
        if (ahora - (ultimaInvitacion[k] ?: 0L) >= 45_000) { ultimaInvitacion[k] = ahora; out += Accion.Invitar(n) }
    }

    /**
     * Reglas: se piden hasta que el estado del juego las confirma (cada minuto como mucho). La EXP repartida no se pide si hay más de 15 niveles de
     * diferencia entre [niveles]: el juego no la deja (ya se avisa aparte).
     */
    private fun pedirReglas(estado: EstadoDeGrupo, niveles: List<Int>, ahora: Long, out: MutableList<Accion>) {
        if (!estado.soyLider) return
        val c = config
        val puedeRepartir = !c.expRepartida || niveles.size < 2 || niveles.max() - niveles.min() <= DIFERENCIA_MAX
        if (puedeRepartir && (estado.exp == null || (estado.exp == 1) != c.expRepartida) && ahora - ultimaRegla >= 60_000) {
            ultimaRegla = ahora; out += Accion.ReglaExp(c.expRepartida)
        }
        if ((estado.itens == null || (estado.itens == 1) != c.botinComun) && ahora - ultimaReglaBotin >= 60_000) {
            ultimaReglaBotin = ahora; out += Accion.ReglaBotin(c.botinComun)
        }
    }

    /** «Llamar al grupo al viajar»: se pide al crear el grupo y se vuelve a pedir cada 5 min mientras el juego diga que no. */
    private fun llamarAlViajar(estado: EstadoDeGrupo, ahora: Long, out: MutableList<Accion>) {
        if (estado.soyLider && estado.llamaAlViajar != true && ahora - ultimaLlamadaAlViajar >= (if (estado.llamaAlViajar == false) 300_000 else Long.MAX_VALUE / 4)) {
            ultimaLlamadaAlViajar = ahora; out += Accion.LlamarAlViajar
        }
    }

    private fun llamar(estado: EstadoDeGrupo, hayLejos: Boolean, base: String, ocupado: Boolean, ahora: Long, out: MutableList<Accion>) {
        val lejos = estado.soyLider && estado.llamaAlViajar != true && hayLejos
        if (lejos && !ocupado && base.isNotBlank() && ahora - ultimaLlamada >= 30_000 && (mapaLlamado != base || ahora - ultimaLlamada >= 120_000)) {
            ultimaLlamada = ahora; mapaLlamado = base; out += Accion.Llamar
        }
    }

    /** Sin grupo: que la invitación de su líder le pueda llegar. */
    private fun poderSerInvitada(ahora: Long, miNombre: String, estado: EstadoDeGrupo, out: MutableList<Accion>) {
        val r = respuesta(miNombre)
        // Las invitaciones apagadas en el juego («Não receber» en la ventana Grupo): nadie la puede invitar por nombre y la de tu
        // líder rebota sin llegar. Se encienden: la app igual acepta solo las de tu líder y las de los demás las rechaza.
        // El estado de la ventana Grupo manda cuando lo trae; el paquete del juego al entrar (0x02c9), solo si no (v1.211: una marca
        // vieja de ese paquete pedía encenderlas cada 2 min aunque el estado ya dijera que están encendidas).
        val apagadas = (estado.aceptaInvitaciones?.not() ?: (rechazaInvitaciones == true)) ||
            (r != null && r.first == RespuestaAInvitacion.INVITACIONES_APAGADAS && r.second > ultimaPeticionInvitaciones && ahora - r.second < 600_000)
        if (apagadas && ahora - ultimaPeticionInvitaciones >= 120_000) { ultimaPeticionInvitaciones = ahora; out += Accion.RecibirInvitaciones }
        // Una invitación quedó sin contestar en el juego (se perdió en un cambio de mapa) y el juego rebota las nuevas con «ya tiene
        // una invitación esperando respuesta»: se contesta. La de tu líder, si se sabe su grupo, se acepta; si no, se suelta.
        if (r != null && r.first == RespuestaAInvitacion.EN_OTRO_GRUPO && r.second > ultimaInvitacionSoltada && ahora - r.second < 120_000 &&
            ahora - ultimaInvitacionSoltada >= 60_000) {
            ultimaInvitacionSoltada = ahora
            val grid = grupoDelLiderConocido(config.lider)
            out += Accion.SoltarInvitacion(grid ?: 0L, grid != null)
        }
    }

    /**
     * Ir con [l], a quien sigue. Otro mapa u otro canal: el teletransporte al líder lleva a su canal (aunque esté lleno). Si falla dos veces, se viaja
     * directo a su mapa y canal; si sigue sin llegar, se espera 5 min. Sin la corona (v1.385: la tiene quien se desconectó en el otro teléfono) no hay
     * teletransporte que lleve hasta él: se viaja.
     */
    private fun seguirA(l: MiembroDeGrupo, aqui: String, ahora: Long, ocupado: Boolean, seguirAlLider: Boolean, out: MutableList<Accion>) {
        val suMapa = Lugar.base(l.mapa)
        if (l.lugar == aqui) { fallosIr = 0; esperarIrHasta = 0L }
        if (avisoIr) {
            avisoIr = false
            out += Accion.Aviso("no puedo llegar con el líder a $suMapa (el teletransporte y el viaje no funcionan; puede que el mapa pida más nivel). Lo intento otra vez en 5 min.")
        }
        if (seguirAlLider && suMapa.isNotBlank() && l.lugar != aqui && !ocupado && l.vivo && ahora >= esperarIrHasta && ahora - ultimoIr >= 25_000) {
            ultimoIr = ahora
            out += if (fallosIr >= 2 || !l.lider) { fallosIr++; if (fallosIr >= 4) { fallosIr = 0; esperarIrHasta = ahora + 300_000; avisoIr = true }; Accion.ViajarAlLider(l.lugar) } else Accion.IrAlLider(suMapa)
        }
    }

    // ── El grupo en dos teléfonos (v1.385) ───────────────────────────────────────────────────────

    /** A quién se sigue, quién tiene la corona y cómo se llega al grupo que va en dos teléfonos. */
    val enOtro = EntreTelefonos()

    /**
     * El grupo en dos teléfonos ([EntreTelefonos]). En el de siempre el líder es de los tuyos y a quien la app no conoce se le saca; aquí una parte vive
     * en el otro teléfono: no se saca a nadie (quien está entró con tu contraseña o con tu invitación, y al que se saca solo vuelve invitado), no se
     * sale porque falte el líder de aquí, y la corona puede estar en cualquiera de los dos.
     */
    private fun enDosTelefonos(ahora: Long, miNombre: String, base: String, aqui: String, estado: EstadoDeGrupo, ocupado: Boolean, seguirAlLider: Boolean,
                               trabado: Boolean, out: MutableList<Accion>) {
        val c = config
        val cabeza = c.esCabeza(miNombre)
        if (!estado.enGrupo) {
            // La contraseña puesta era la del grupo anterior (salvo que lo acabe de crear y el estado no haya llegado).
            if (ahora - ultimoCrear > 60_000) senhaPropia = null
            diferenciaSolicitada = null
            if (salirDelQueNoSeVe(ahora, ocupado, "para entrar al de los dos teléfonos", out)) return
            // A quien sacó el líder solo lo deja volver una invitación: que le pueda llegar.
            if (!cabeza || enOtro.motivo(c, ahora) == NoEntro.EXPULSADA) poderSerInvitada(ahora, miNombre, estado, out)
            when (val p = enOtro.buscar(c, miNombre, ahora, ocupado || invitacionReciente(miNombre, ahora))) {
                is EntreTelefonos.Paso.Listar -> out += Accion.BuscarElGrupo(p.filtros)
                is EntreTelefonos.Paso.Entrar -> out += Accion.EntrarAlGrupo(p.grupoId, c.contrasena, p.lider)
                EntreTelefonos.Paso.Crear -> if (ahora - ultimoCrear >= 30_000) { ultimoCrear = ahora; enOtro.creandolo(ahora); out += pedidoDeCrear(ahora, miNombre) }
                EntreTelefonos.Paso.Nada -> Unit
            }
            return
        }
        yaTieneGrupo()
        if (!trabado && !ocupado) {
            salirDelDeOtroNombre(ahora, estado)?.let { out += it; return }
            when (val p = enOtro.mudarse(c, estado, miNombre, ahora)) {
                is EntreTelefonos.Paso.Listar -> out += Accion.BuscarElGrupo(p.filtros)
                is EntreTelefonos.Paso.Entrar -> {
                    ultimaSalida = ahora
                    out += Accion.SalirDelGrupo("el otro teléfono está en otro grupo que se llama igual; me paso a ese", alDelLider = false)
                    return
                }
                else -> Unit
            }
        }
        val sigo = enOtro.sigueA(c, estado, ahora)
        if (estado.soyLider) {
            if (trabado) return
            // La corona cayó en otro de los de aquí: al que va delante, si está.
            val delante = if (cabeza) null else estado.miembros.firstOrNull { !it.yo && it.online && it.cuenta > 0 && c.esCabeza(it.nombre) }
            if (delante != null) {
                if (ahora - ultimaCorona >= 30_000) { ultimaCorona = ahora; out += Accion.PasarCorona(delante.cuenta, delante.nombre) }
                return
            }
            // Le toca al otro teléfono; o el que va delante aquí está fuera del juego y, sin él, aquí nadie elige el mapa (con un viaje o un mandado a medias, al
            // terminarlo).
            if (!ocupado) (if (cabeza || c.cabeza.isBlank()) enOtro.aQuienPasarla(c, estado, ahora) else enOtro.aQuienDevolverla(c, estado, ahora))
                ?.let { ultimaCorona = ahora; out += Accion.PasarCorona(it.cuenta, it.nombre); return }
            llevarElDeLosDos(ahora, miNombre, base, aqui, estado, ocupado, out)
            return
        }
        if (cabeza && !trabado && enOtro.tocaPedirla(estado, ahora)) out += Accion.PedirCorona(estado.lider?.nombre.orEmpty())
        // Con quien lo lleva en el otro teléfono; si ese falta o lo lleva este, los demás de aquí van con el que va delante.
        val aQuien = sigo ?: if (cabeza) return else c.cabeza.ifBlank { c.lider }
        val l = estado.miembros.firstOrNull { !it.yo && it.online && it.nombre.equals(aQuien, ignoreCase = true) } ?: return
        // En su plaza o en la Torre no se entra detrás: aquí se sigue cazando hasta que salga.
        if (!esSoloSuyo(l.mapa)) seguirA(l, aqui, ahora, ocupado, seguirAlLider, out)
    }

    /** Con la corona aquí: la contraseña elegida, las invitaciones a los de aquí que falten, las reglas y llamar al que quedó lejos. */
    private fun llevarElDeLosDos(ahora: Long, miNombre: String, base: String, aqui: String, estado: EstadoDeGrupo, ocupado: Boolean, out: MutableList<Accion>) {
        val c = config
        contrasenaDeLosDos(ahora, estado)?.let { out += it }
        val dentro = quienesEstan(estado)
        // Todos cuentan: los del otro teléfono reparten la EXP igual que los de aquí (el juego mide solo a los conectados).
        val estan = estado.miembros.filter { it.online && it.nivel > 0 && !c.esAparte(it.nombre) }
        avisarDiferencia(estan, ahora, out)
        invitar(c.deAqui.map { it.trim() }.filter { it.isNotEmpty() && !it.equals(miNombre, true) && it.lowercase() !in dentro && !c.esAMano(it) && !c.esAparte(it) }, ahora, out)
        if (!c.loLlevaElOtro) invitarALosSacados(dentro, ahora, out)
        // Las reglas son las del teléfono que lo lleva; el otro solo las pone si el grupo lo creó él.
        if (!c.loLlevaElOtro || enOtro.creadoAqui) { rangoDeEntrada(estado, out); pedirReglas(estado, estan.map { it.nivel }, ahora, out) }
        llamarAlViajar(estado, ahora, out)
        llamar(estado, estado.miembros.any { !it.yo && it.online && !c.esAMano(it.nombre) && !c.esAparte(it.nombre) && it.lugar != aqui && !estaEnPraca(it.nombre) && !esSoloSuyo(it.mapa) },
            base, ocupado, ahora, out)
    }

    /**
     * Los que esta app sacó del grupo ([ConfigDeGrupo.sacados]) y ahora pueden estar en el otro teléfono: cada 2 minutos hasta que entren; si el juego dice
     * que no aceptó o que ya está en otro grupo, cada 10.
     */
    private fun invitarALosSacados(dentro: Set<String>, ahora: Long, out: MutableList<Accion>) = config.sacados.map { it.trim() }.filter {
        it.isNotEmpty() && it.lowercase() !in dentro && !config.esDeAqui(it) && !config.esAMano(it) && !config.estaEnOtroGrupo(it) && !config.esAparte(it)
    }.forEach { n ->
        val k = n.lowercase()
        val noQuiso = respuesta(n)?.takeIf { it.first == RespuestaAInvitacion.NO_ACEPTO || it.first == RespuestaAInvitacion.EN_OTRO_GRUPO }?.second
        if (ahora - (ultimaInvitacion[k] ?: Long.MIN_VALUE / 2) < 120_000 || noQuiso != null && ahora - noQuiso < 600_000) return@forEach
        out += Accion.Invitar(n, otraVez = k in ultimaInvitacion); ultimaInvitacion[k] = ahora
    }

    /**
     * El grupo de los dos teléfonos va en «Privado» y con la contraseña elegida: con otra, en «Público» o en «Cerrado», las del otro no entran. Se pone una
     * vez (no se puede preguntar cuál tiene) y, si el juego no lo deja así, otra a los 30 s, 1 min… hasta 10 min.
     */
    private fun contrasenaDeLosDos(ahora: Long, estado: EstadoDeGrupo): Accion? {
        val dice = estado.visibilidad
        if (senhaPropia == config.contrasena && (dice.isEmpty() || dice == VisibilidadDelGrupo.PRIVADO)) { vecesCerrado = 0; return null }
        if (ahora - ultimoCierre < (if (vecesCerrado == 0) 0L else minOf(30_000L shl (vecesCerrado - 1).coerceAtMost(5), 600_000L))) return null
        vecesCerrado++; ultimoCierre = ahora; ultimaContrasena = ahora
        return Accion.PonerContrasena(config.contrasena, porPublico = dice == VisibilidadDelGrupo.PUBLICO)
    }

    /**
     * Está en un grupo que se llama de otra manera (el de antes de elegir este, o el de cuando no iba en dos teléfonos): sale para entrar al de los dos.
     * Dos veces como mucho por nombre y cada 5 min, como [rehacerPorElNombre].
     */
    private fun salirDelDeOtroNombre(ahora: Long, estado: EstadoDeGrupo): Accion? {
        val tiene = estado.nombre.trim(); val quiero = config.nombre
        if (tiene.isEmpty() || EntreTelefonos.variante(tiene, quiero) != null) return null
        if (rehacerCon != quiero) { rehacerCon = quiero; rehechos = 0 }
        if (rehechos >= 2 || ahora - ultimoRehacer < 300_000) return null
        rehechos++; ultimoRehacer = ahora; ultimaSalida = ahora; ultimoCrear = 0
        return Accion.SalirDelGrupo("el grupo se llama «$tiene» y el de los dos teléfonos, «$quiero»", alDelLider = false)
    }

    /** Lo que contestó el juego al entrar con el nombre y la contraseña (v1.385). */
    fun alEntrar(r: RespuestaAlEntrar, ahora: Long) {
        if (r.porque == NoEntro.YA_EN_GRUPO) yaEnGrupoSinVerlo++
        enOtro.alEntrar(config, r, ahora)
    }

    /**
     * Para el diagnóstico (v1.210): los tuyos que el líder quiere en el grupo y no están, cada uno con lo último que se sabe (lo que el
     * juego contestó a la invitación, si está viajando, si caza aparte…). Vacío si no soy el líder o todavía no hay grupo.
     */
    fun quienFalta(ahora: Long, miNombre: String, estado: EstadoDeGrupo?): List<String> {
        val c = config
        if (!c.activo || miNombre.isBlank() || !c.soyLider(miNombre) || estado?.enGrupo != true) return emptyList()
        val dentro = estado.miembros.map { it.nombre.trim().lowercase() }.toSet()
        return (if (c.compartido) c.deAqui else c.misPersonajes).map { it.trim() }.distinctBy { it.lowercase() }
            .filter { it.isNotEmpty() && !it.equals(miNombre, true) && it.lowercase() !in dentro && !c.estaEnOtroGrupo(it) }
            .map { n -> "$n: " + porQueFalta(n, ahora) }
    }

    private fun porQueFalta(n: String, ahora: Long): String {
        val c = config
        val k = n.lowercase()
        fun hace(t: Long) = ((ahora - t) / 1000).coerceAtLeast(0).let { s -> if (s < 90) "hace $s s" else "hace ${s / 60} min" }
        val r = respuestas[k]?.takeIf { it.first != RespuestaAInvitacion.ENTRO && ahora - it.second < 600_000 }
        val fuera = desconectados[k]?.takeIf { ahora - it < 600_000 }
        val invitada = ultimaInvitacion[k]
        return when {
            c.esAMano(n) -> FALTA_A_MANO
            c.juegaPorSuCuenta(n) -> FALTA_POR_SU_CUENTA
            c.esAparte(n) -> "caza aparte por el nivel (no la invito)"
            estaEnPraca(n) -> "en su plaza"
            r != null -> "el juego contestó a la invitación: " + RespuestaAInvitacion.texto(r.first, n) + " (" + hace(r.second) + ")"
            fuera != null -> "el juego dijo que no está en línea (" + hace(fuera) + "); la vuelvo a invitar en 10 min o al entrar a un mapa"
            listos[k]?.let { it < 0 } == true -> "viajando o cambiando de mapa: la invito al llegar"
            entrandoDirecto(n, ahora) -> "entrando directo con la contraseña"
            invitada != null -> "invitada " + hace(invitada) + ", sin respuesta del juego"
            else -> "todavía sin invitar"
        }
    }

    /** ¿Aceptar la invitación al grupo [nombreGrupo]? Solo si es el grupo de tu líder (o de uno de tus personajes). */
    fun aceptarInvitacion(nombreGrupo: String, miNombre: String, ahora: Long = System.currentTimeMillis()): Boolean {
        val c = config
        // En dos teléfonos (v1.385): la de uno de aquí o la del grupo que se llama como elegiste, también para el que va delante (el grupo puede
        // haberlo creado el otro). Salvo que ese no abra con tu contraseña: es de otra gente.
        if (c.compartido) return !c.esAparte(miNombre) && (meInvitoTuLider(miNombre, ahora) || EntreTelefonos.variante(nombreGrupo, c.nombre) != null && enOtro.motivo(c, ahora) != NoEntro.CONTRASENA)
        if (!c.activo || c.soyLider(miNombre) || c.esAparte(miNombre)) return false
        val n = nombreGrupo.trim()
        // Tu líder me acaba de invitar desde esta misma app (el grupo puede llamarse como sea).
        if (meInvitoTuLider(miNombre, ahora)) return true
        // Tu líder juega en el navegador: su grupo se reconoce por la lista de grupos del juego (su nombre puede ser cualquiera).
        if (c.liderExterno && grupoDelLider?.let { g -> g.nombre.isNotBlank() && g.nombre.trim().equals(n, true) } == true) return true
        // El nombre que elegiste para el grupo (v1.282), también con tu líder en el navegador (v1.285: ahí antes solo valía si el grupo salía en la
        // lista de grupos del juego, y la invitación del grupo «Los Pibes» que armaste tú se rechazaba).
        if (NombreDelGrupo.limpio(c.nombre).let { it.isNotEmpty() && it.equals(NombreDelGrupo.limpio(n), true) }) return true
        // El de tu líder, o el de otro de tus personajes de tu grupo; el de los de otro de tus grupos, no (v1.292: cada uno va con su líder).
        if (nombraA(n, c.lider)) return true
        if (c.enOtroGrupo.any { nombraA(n, it) }) return false
        return c.misPersonajes.any { !it.equals(miNombre, true) && !c.estaEnOtroGrupo(it) && nombraA(n, it) }
    }

    /**
     * Con tu líder en el navegador (v1.285), la invitación que no se reconoce por el nombre, ya con la lista de grupos del juego a la vista: se
     * acepta si el grupo de tu líder no sale en la lista (la del juego no los trae todos: «+N grupos fora da lista») o sale sin nombre, y se
     * rechaza si sale con otro nombre (es la de otro grupo). Si no era el suyo, sale solo enseguida (está en un grupo sin tu líder). Antes se
     * rechazaba siempre que no saliera en la lista, aunque el aviso de la app prometía aceptar la de su grupo «aunque se llame como sea».
     */
    fun aceptarSinReconocer(miNombre: String): Boolean {
        val c = config
        if (!c.activo || !c.liderExterno || c.soyLider(miNombre) || c.esAparte(miNombre)) return false
        val g = grupoDelLider ?: return true
        return g.nombre.isBlank()
    }

    /**
     * ¿El grupo [n] es de [quien]? El que crea la app (se llama como él; hasta la v1.267, «RO Idle Nombre», cortado como lo corta el
     * juego), el que se llama como él o uno que lo nombra entero (v1.212: antes bastaba con que el nombre lo contuviera: «Ana» estaba en
     * «Banana PT», y se entraba al grupo de un desconocido hasta que el coordinador lo hacía salir; y con un nombre de más de 15 letras el
     * de la app, cortado, no se reconocía).
     */
    private fun nombraA(n: String, quien: String): Boolean {
        val q = quien.trim()
        if (q.isEmpty()) return false
        if (n.equals(nombreDe(q), true) || n.equals(nombreViejo(q), true) || n.equals(q, true)) return true
        return Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(q) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE).containsMatchIn(n)
    }

    /** Qué contestar a una llamada: [noVoy] null = voy; si no, por qué no. [quien] la hizo. */
    data class RespuestaALlamada(val pedido: Int, val quien: String, val noVoy: String? = null)

    /**
     * La llamada al grupo: qué contestar, o null si no hay nada que contestar (no está abierta). Callar no sirve para no ir: al acabarse
     * el tiempo el juego lleva a todos los que no dijeron que no («Indo até o líder...»; la wiki: «viaja até ele, sem precisar aceitar»).
     * Por eso la que no hay que seguir se contesta que no (v1.200): solo se va con la de tu líder, y no el que caza aparte ni el líder
     * elegido (con la corona en otro de los tuyos, antes el líder se iba detrás de él). Nunca con la de quien no es tuyo.
     */
    fun contestarLlamada(json: String, miNombre: String): RespuestaALlamada? {
        val c = config
        if (!c.activo) return null
        return try {
            val o = JSONObject(json)
            if (o.optString("fase") != "aberto") return null
            val pedido = o.optInt("pedido").takeIf { it > 0 } ?: return null
            val quien = o.optString("lider").trim()
            val noVoy = when {
                // En dos teléfonos (v1.385) llama quien tiene la corona: si es del otro, se va; si es de aquí, solo con el que va delante.
                c.compartido -> when {
                    c.esAparte(miNombre) -> "cazo aparte por el nivel"
                    !c.esDeAqui(quien) -> null
                    c.esCabeza(miNombre) -> "aquí voy delante yo"
                    c.esCabeza(quien) -> null
                    else -> "$quien no lleva el grupo"
                }
                c.soyLider(miNombre) -> "el líder que elegiste soy yo"
                c.esAparte(miNombre) -> "cazo aparte por el nivel"
                c.lider.isNotBlank() && quien.equals(c.lider.trim(), ignoreCase = true) -> null
                c.lider.isBlank() && c.esMio(quien) -> null
                c.esMio(quien) -> "${quien.ifBlank { "quien llama" }} no es tu líder (${c.lider})"
                else -> "${quien.ifBlank { "quien llama" }} no es de tus personajes"
            }
            RespuestaALlamada(pedido, quien, noVoy)
        } catch (e: Exception) { null }
    }
}
