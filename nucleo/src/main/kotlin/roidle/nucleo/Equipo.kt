package roidle.nucleo

import org.json.JSONObject

/** Un objeto de la mochila tal como lo manda el servidor. [puesto] ≠ 0 = lo lleva puesto (bits de ranura). */
data class EnMochila(
    val indice: Int,
    val itemId: Int,
    val tipo: Int,
    val cantidad: Int,
    val puesto: Long,
    val refino: Int,
    val cartas: List<Int> = emptyList(),
    /** Las runas de la pieza (v1.185): solo el equipo que cayó de monstruos las trae. */
    val runas: List<Runa> = emptyList(),
    /**
     * Rota (v1.218; juego 1.0.6, «equipamento que quebra»): la marca `IsDamaged` de las listas del equipo. El juego la quita y no
     * deja volver a ponérsela hasta repararla con el NPC «Conserto» o con el Consertar Arma de un Ferreiro.
     */
    val danada: Boolean = false,
    /**
     * El NPC no la compra (v1.363; juego 1.2.7): trae una runa Legendaria o 4 runas y esa protección está encendida ([Mochila.reglasDeRuna]).
     * No sale en la lista de venta del servidor.
     */
    val protegidaDelNpc: Boolean = false,
) {
    val equipado: Boolean get() = puesto != 0L
    /**
     * Las cartas que de verdad lleva, sin los huecos vacíos: «sin cartas» llega como [] (lo recibido de a uno) o como [0, 0, 0, 0]
     * (la lista de la mochila). Para reconocer una pieza se compara esto: con la lista exacta, la forja dejaba de reconocer una
     * pieza recibida en cuanto llegaba la lista al entrar a Prontera, y el viaje se perdía.
     */
    val cartasPuestas: List<Int> get() = cartas.filter { it > 0 }
    /**
     * Si las cuatro palabras de las cartas son una firma y no cartas (v1.318): con la primera en 255 (forjada: las estrellas y el elemento
     * en la segunda, el personaje que la hizo en la tercera y la cuarta), 254 (hecha por alguien: pociones, comida) o 65280 (huevo de
     * mascota), como las lee el cliente del juego, que no muestra sus huecos; el motor lleva la forja aparte de las cartas.
     */
    val firmada: Boolean get() = cartas.firstOrNull()?.let { it in FIRMAS } == true
    /**
     * Las cartas que suman lo suyo (v1.318): las puestas, ninguna si está [firmada]. Antes un arma forjada con dos estrellas (2560 en la
     * segunda palabra) sumaba lo del Manto del Grupo del Edén I (10 % menos de daño neutro), y el número del herrero, lo del objeto con ese id.
     */
    val cartasConEfecto: List<Int> get() = if (firmada) emptyList() else cartasPuestas

    companion object {
        /** La primera palabra de las cartas de lo forjado (255), lo hecho por alguien (254) y los huevos de mascota (65280). */
        val FIRMAS = setOf(255, 254, 65280)
    }
}

/**
 * La mochila del personaje: se llena con las listas que manda el servidor al entrar a un mapa
 * (SPLIT_SEND_ITEMLIST_NORMAL / EQUIP / EQUIP2) y se mantiene con lo que recoge, usa, se pone o refina.
 */
class Mochila {
    private val porIndice = LinkedHashMap<Int, EnMochila>()

    /** Las protecciones de runas de la lista «Nunca vender» (v1.363). Vienen encendidas; el servidor dice si el jugador las apagó. */
    private var reglasDeRuna: Set<String> = Runas.PROTECCIONES

    private fun marcar(o: EnMochila): EnMochila = Runas.protegida(o.runas, reglasDeRuna).let { if (it == o.protegidaDelNpc) o else o.copy(protegidaDelNpc = it) }

    /** Las protecciones que dice el servidor; true si cambió alguna. */
    fun reglasDeRuna(nuevas: Set<String>): Boolean {
        if (nuevas == reglasDeRuna) return false
        reglasDeRuna = nuevas
        porIndice.replaceAll { _, o -> marcar(o) }
        return true
    }

    fun vaciar() = porIndice.clear()
    fun todo(): List<EnMochila> = porIndice.values.toList()
    fun equipado(): List<EnMochila> = porIndice.values.filter { it.equipado }.sortedBy { Ranura.orden(it.puesto) }
    fun cantidad(itemId: Int): Int = porIndice.values.filter { it.itemId == itemId }.sumOf { it.cantidad }
    fun objeto(indice: Int): EnMochila? = porIndice[indice]

    fun poner(lista: List<EnMochila>) = lista.forEach { porIndice[it.indice] = marcar(it) }

    fun recogido(indice: Int, itemId: Int, cantidad: Int, tipo: Int, refino: Int, cartas: List<Int> = emptyList(), runas: List<Runa> = emptyList()) {
        val ya = porIndice[indice]
        porIndice[indice] = if (ya != null && ya.itemId == itemId) ya.copy(cantidad = ya.cantidad + cantidad)
        else marcar(EnMochila(indice, itemId, tipo, cantidad, 0, refino, cartas, runas))
    }


    /** Quedan [restante] (uso de objeto) o se quitaron [menos] (tirar, borrar). */
    fun quedan(indice: Int, restante: Int) {
        val ya = porIndice[indice] ?: return
        if (restante <= 0) porIndice.remove(indice) else porIndice[indice] = ya.copy(cantidad = restante)
    }

    fun quitar(indice: Int, menos: Int) {
        val ya = porIndice[indice] ?: return
        quedan(indice, ya.cantidad - menos)
    }

    fun puesto(indice: Int, ranura: Long) {
        val ya = porIndice[indice] ?: return
        if (ranura != 0L) porIndice.replaceAll { _, o -> if (o.indice != indice && o.puesto and ranura != 0L) o.copy(puesto = o.puesto and ranura.inv()) else o }
        porIndice[indice] = ya.copy(puesto = ranura)
    }

    /** Una carta encajada en [indice]: ocupa el primer encaje libre (como lo hace el cliente al recibir la confirmación). */
    fun cartaEncajada(indice: Int, carta: Int) {
        val ya = porIndice[indice] ?: return
        val c = ya.cartas.toMutableList()
        while (c.size < 4) c += 0
        val libre = c.indexOfFirst { it <= 0 }
        if (libre < 0) return
        c[libre] = carta
        porIndice[indice] = ya.copy(cartas = c)
    }

    fun refinado(indice: Int, nivel: Int) {
        val ya = porIndice[indice] ?: return
        porIndice[indice] = ya.copy(refino = nivel)
    }
}

/** Ranuras de equipo (bits EQP_* del juego). */
object Ranura {
    private val NOMBRES = listOf(
        0x0002L to "Arma", 0x0020L to "Escudo", 0x0010L to "Armadura", 0x0004L to "Capa", 0x0040L to "Zapatos",
        0x0100L to "Cabeza (arriba)", 0x0200L to "Cabeza (medio)", 0x0001L to "Cabeza (abajo)",
        0x0008L to "Accesorio izq.", 0x0080L to "Accesorio der.", 0x8000L to "Munición",
    )

    fun nombre(bits: Long): String = when {
        bits and 0x22L == 0x22L -> "Arma (dos manos)"
        bits and 0x301L == 0x301L -> "Cabeza (completa)"
        bits and 0x300L == 0x300L -> "Cabeza (arriba y medio)"
        else -> NOMBRES.firstOrNull { bits and it.first != 0L }?.second ?: "Visual"
    }

    fun orden(bits: Long): Int = NOMBRES.indexOfFirst { bits and it.first != 0L }.let { if (it < 0) 99 else it }
}

/** La tabla de refino del servidor (wiki: tools.refine y tools.refineRules). */
class TablaDeRefino(
    private val filas: Map<String, List<Fila>>,
    val tope: Int,
    private val seguro: Map<String, Int>,
    private val regresion: Map<Int, Int>,
    val dobles: Set<Int>,
    val brutos: Map<Int, Int>,
    val refinador: String,
    /** Dónde está el refinador (casilla en su mapa); null si los datos no lo dicen. */
    val refinadorPos: Pair<Int, Int>? = null,
) {
    data class Fila(val nivel: Int, val chance: Int, val zeny: Int, val material: Int, val bajaAlFallar: Int)

    /** Lo que pide el siguiente refino; null si no se refina o ya está en el tope. */
    data class Paso(
        val de: Int,
        val a: Int,
        val material: Int,
        val porIntento: Int,
        val zeny: Int,
        val chancePct: Double,
        val seguroHasta: Int,
        val bajaPct: Double,
    ) {
        val esSeguro: Boolean get() = chancePct == 100.0 && (seguroHasta == 0 || a <= seguroHasta)
    }

    fun siguiente(equipo: DatosDelJuego.Equipo, actual: Int): Paso? {
        if (!equipo.refinable || actual < 0 || actual >= tope) return null
        val clave = "${equipo.grupo}:${equipo.nivel}"
        val f = filas[clave]?.firstOrNull { it.nivel == actual + 1 } ?: return null
        return Paso(
            de = actual, a = actual + 1, material = f.material, porIntento = if (f.material in dobles) 2 else 1, zeny = f.zeny,
            chancePct = f.chance / 100.0, seguroHasta = seguro[clave] ?: 0,
            bajaPct = if (f.chance == 10000) 0.0 else (regresion[actual + 1] ?: 0) / 100.0,
        )
    }

    /** Lo que se espera gastar en subir un nivel ([esperado]): los intentos, el zeny y las unidades del material. */
    data class Esperado(val intentos: Double, val zeny: Double, val material: Double)

    /**
     * Lo que se espera gastar en llevar [itemId] ([equipo]) de +[de] a +([de] + 1), contando lo que cuesta volver a subir cada nivel que baja
     * al fallar (v1.337): K = (c + (1 − p)·b·K anterior) / p, con c lo de un intento, p la probabilidad, b la de bajar un nivel y K anterior lo
     * mismo del nivel de abajo, desde +0. Con lo que ya dijo el servidor de esa pieza ([RefinoServidor]). Un arma de nivel 4, de +8 a +9: unos
     * 178 intentos y 5,4 millones de zeny; el intento entre la probabilidad (lo de antes) daba 6 intentos y 212.500 z. null si no se refina más.
     */
    fun esperado(equipo: DatosDelJuego.Equipo, itemId: Int, de: Int): Esperado? {
        var k = Esperado(0.0, 0.0, 0.0)
        for (n in 0..de) {
            val p = siguiente(equipo, n)?.let { RefinoServidor.conCostoVisto(itemId, it) } ?: return null
            val chance = (RefinoServidor.tasaVista(itemId, n)?.div(100.0) ?: p.chancePct).coerceAtMost(100.0) / 100.0
            if (chance <= 0.0 || p.porIntento <= 0 || p.zeny < 0) return null
            val baja = (1 - chance) * p.bajaPct / 100.0
            k = Esperado((1 + baja * k.intentos) / chance, (p.zeny + baja * k.zeny) / chance, (p.porIntento + baja * k.material) / chance)
        }
        return k
    }

    companion object {
        fun leer(o: JSONObject?): TablaDeRefino? {
            o ?: return null
            val t = o.getJSONObject("tabla")
            val filas = t.keys().asSequence().associateWith { k ->
                val a = t.getJSONArray(k)
                (0 until a.length()).map { i -> a.getJSONArray(i).let { Fila(it.getInt(0), it.getInt(1), it.getInt(2), it.getInt(3), it.optInt(4)) } }
            }
            val seguro = o.optJSONObject("seguro")?.let { s -> s.keys().asSequence().associateWith { s.getInt(it) } } ?: emptyMap()
            val reg = o.optJSONObject("regresion")?.let { s -> s.keys().asSequence().associate { it.toInt() to s.getInt(it) } } ?: emptyMap()
            val dobles = o.optJSONArray("dobles")?.let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() } ?: emptySet()
            val brutos = o.optJSONObject("brutos")?.let { s -> s.keys().asSequence().associate { it.toInt() to s.getInt(it) } } ?: emptyMap()
            val r = o.optJSONObject("refinador")
            val refinador = r?.let { "${it.optString("nome")} (${it.optString("mapa")} ${it.optInt("x")},${it.optInt("y")})" } ?: ""
            val pos = r?.takeIf { it.optInt("x") > 0 && it.optInt("y") > 0 }?.let { it.optInt("x") to it.optInt("y") }
            return TablaDeRefino(filas, o.optInt("teto", 10), seguro, reg, dobles, brutos, refinador, pos)
        }
    }
}

/**
 * Dónde conseguir un material de refino sin morir: los mapas que tu nivel abre donde cae el material
 * (o su mineral bruto, 5 por 1), solo de dificultad «muy fácil» o «parejo»; si no hay ninguno, los
 * «exigentes», avisando. Nunca los «difíciles».
 */
object ConseguirMaterial {
    data class Opcion(val sugerencia: Recomendador.Sugerencia, val objetoId: Int, val bruto: Boolean)
    data class Resultado(val opciones: List<Opcion>, val aviso: String?)

    fun buscar(material: Int, nivel: Int, catalogo: Catalogo, datos: DatosDelJuego, max: Int = 6, yo: Luchador? = null, pocion: Pocion? = null, calibracion: Double = 1.0,
               habilidades: List<HabilidadOfensiva>? = null, spMax: Int = 0): Resultado {
        val bruto = datos.refino?.brutos?.get(material)
        val todas = Recomendador.sugerir(Recomendador.Meta.OBJETO, nivel, catalogo, datos, material, 20, yo, pocion, calibracion, habilidades, spMax).map { Opcion(it, material, false) } +
            (bruto?.let { b ->
                Recomendador.sugerir(Recomendador.Meta.OBJETO, nivel, catalogo, datos, b, 20, yo, pocion, calibracion, habilidades, spMax)
                    .map { Opcion(it.copy(puntaje = it.puntaje / 5, valor = it.valor + " (bruto: 5 = 1)"), b, true) }
            } ?: emptyList())
        val seguras = todas.filter { it.sugerencia.sinRiesgo }
        if (seguras.isNotEmpty()) return Resultado(seguras.sortedByDescending { it.sugerencia.puntaje }.take(max), null)
        val exigentes = todas.filter { it.sugerencia.dificultad == "exigente" || it.sugerencia.rendimiento?.riesgo == Riesgo.ARRIESGADO }
        if (exigentes.isNotEmpty()) return Resultado(
            exigentes.sortedByDescending { it.sugerencia.puntaje }.take(max),
            "No hay mapa parejo para tu nivel donde caiga; estos son exigentes: vigila las pociones.",
        )
        val tiendas = datos.objeto(material)?.tiendas.orEmpty()
        val aviso = when {
            tiendas.isNotEmpty() -> "No se caza a tu nivel sin riesgo. Se compra en: ${tiendas.joinToString(" · ")}"
            todas.isNotEmpty() -> "Solo cae en mapas difíciles para tu nivel (Nv $nivel). Sube unos niveles antes."
            else -> "Ningún mapa que tu nivel abre lo suelta, según el catálogo del servidor."
        }
        return Resultado(emptyList(), aviso)
    }
}
