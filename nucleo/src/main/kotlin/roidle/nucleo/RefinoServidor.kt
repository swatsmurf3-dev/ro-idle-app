package roidle.nucleo

import org.json.JSONObject

/**
 * Protocolo del cliente Online.js, packetver 20211103. Solo lectura y validación.
 * La tasa del servidor se expresa en centésimas de porcentaje (10000 = 100%).
 */
object RefinoServidor {
    const val ABRIR = 2720
    const val LISTA = 2722
    const val FICHA = 4051
    data class Material(val id: Long, val chance: Int, val zeny: Long)
    data class Lista(val indice: Int, val materiales: List<Material>) {
        /**
         * Lo que se anota al recibirla (v1.346): la pieza ([itemId], la que está en ese índice de la mochila) y cada material por su
         * nombre. Antes salían sus números («para índice 5: #985: 2000 z»).
         */
        fun texto(itemId: Int?, datos: DatosDelJuego?): String =
            "Refino: materiales del servidor para ${itemId?.let { nombreDe(it, datos) } ?: "índice $indice"}: " +
                materiales.joinToString(" · ") { "${nombreDe(it.id.toInt(), datos)}: ${it.zeny} z" }
    }

    /** El nombre del juego de [id]; sin datos (o si no lo traen), su número. */
    private fun nombreDe(id: Int, datos: DatosDelJuego?): String = datos?.objeto(id)?.nombre?.takeIf { it.isNotBlank() } ?: "#$id"
    fun lista(p: Fragmento.Paquete): Lista? {
        if (p.id != LISTA || p.datos.size < 7 || (p.datos.size - 7) % 9 != 0) return null
        val r = p.lector(true)
        val indice = r.u16()
        r.u8() // blacksmith blessing, no se usa
        val materiales = List((p.datos.size - 7) / 9) {
            Material(r.u32(),r.u8(),r.u32())
        }
        return Lista(indice,materiales)
    }

    /**
     * [sinPaso] (v1.320): llegó sin el paso siguiente (`degrau`), como en un rechazo («ya está en el tope», «no acepta refino»); su
     * material, cuántos, precio y tasa van en 0 y no se saben.
     */
    data class Ficha(val indice: Int, val itemId: Int, val refino: Int, val motivo: String,
        val material: Int, val cantidad: Int, val disponibles: Int, val precio: Long,
        val tasa: Int, val pierde: Int?, val retroceso: Int?, val zeny: Long?, val balcao: Boolean, val sinPaso: Boolean = false) {
        /** Lo que se anota al recibirla. Con [datos], la pieza y el material por su nombre (v1.346: antes salían sus números). */
        fun texto(datos: DatosDelJuego? = null): String = if (sinPaso) "Refino servidor: ${nombreDe(itemId, datos)} índice $indice +$refino · sin paso siguiente · $motivo"
            else "Refino servidor: ${nombreDe(itemId, datos)} índice $indice +$refino · material ${nombreDe(material, datos)} $disponibles/$cantidad · $precio z · tasa ${tasa / 100.0}% · $motivo"
    }
    fun leer(texto: String): Ficha? = runCatching {
        val o = JSONObject(texto)
        if (o.getInt("v") != 1) return null
        val indice = o.getInt("indice"); val itemId = o.getInt("itemId"); val refino = o.getInt("refino"); val motivo = o.getString("motivo")
        val zeny = if(o.has("zeny") && !o.isNull("zeny")) o.getLong("zeny") else null
        val balcao = o.has("balcao") && !o.isNull("balcao")
        val conPaso = o.optJSONObject("degrau")?.let { p -> runCatching {
            Ficha(indice,itemId,refino,motivo,
                p.getInt("materialId"),p.getInt("materialPrecisa"),p.getInt("materialTem"),p.getLong("preco"),
                p.getInt("taxa"),if(p.has("niveisPerdidosNaFalha") && !p.isNull("niveisPerdidosNaFalha")) p.getInt("niveisPerdidosNaFalha") else null,
                if(p.has("chanceDeRegredir") && !p.isNull("chanceDeRegredir")) p.getInt("chanceDeRegredir") else null,
                zeny, balcao)
        }.getOrNull() }?.takeIf { it.indice in 0..65535 && it.itemId > 0 && it.refino >= 0 && it.material > 0 &&
            it.cantidad > 0 && it.disponibles >= 0 && it.precio >= 0 && it.tasa in 0..10000 }
        if (conPaso != null) return conPaso
        // Sin el paso (o incompleto): el cliente la toma igual (`onFichaDeRefino`) y muestra el rechazo antes de mirar el paso
        // (`recusaDoRefino`). Antes la app la descartaba y el rechazo no quedaba anotado: volvía a la forja por esa pieza cada hora (v1.320).
        // Sin rechazo no autoriza nada, como antes.
        if (motivo == "pode") return null
        Ficha(indice, itemId, refino, motivo, 0, 0, 0, 0, 0, null, null, zeny, balcao, sinPaso = true)
            .takeIf { it.indice in 0..65535 && it.itemId > 0 && it.refino >= 0 }
    }.getOrNull()

    /**
     * La probabilidad que dio el servidor para cada pieza y nivel (objeto, refino actual → centésimas de %). La guía del
     * juego puede decir 100 % y el servidor otra cosa: entonces manda el servidor y ese paso deja de planearse.
     */
    private val tasasVistas = java.util.concurrent.ConcurrentHashMap<Pair<Int, Int>, Int>()
    /** La app guarda lo visto (para no volver a la forja por un paso que el servidor ya dijo que no es seguro). */
    @Volatile var alAnotar: (() -> Unit)? = null
    /**
     * Los rechazos que no cambian con el tiempo (`recusaDoRefino` del cliente: «nao-refinavel», la pieza no acepta refino; «no-teto»,
     * ya está en el tope) se guardan como 0 %: así no se vuelve a la forja por esa pieza (antes se reintentaba cada hora, con un
     * viaje a Prontera cada vez). «esta-vestida» no cuenta: la app se la quita antes.
     */
    private val RECHAZO_FIJO = setOf("nao-refinavel", "no-teto")
    fun anotarTasa(f: Ficha) {
        // Sin el paso no se sabe la tasa: solo se anotan los rechazos que no cambian (v1.320).
        if (f.sinPaso && f.motivo !in RECHAZO_FIJO) return
        val tasa = if (f.motivo in RECHAZO_FIJO) 0 else f.tasa
        if (tasasVistas.put(f.itemId to f.refino, tasa) != tasa) alAnotar?.invoke()
        // Lo que cobra de verdad (material, cuántos y precio): si no cuadra con la guía, el plan usa lo del servidor (v1.200: antes cada hora
        // un viaje a Prontera que terminaba en «coste o material distinto», sin refinar nunca).
        if (f.motivo == "pode" && !f.balcao) costosVistos[f.itemId to f.refino] = Triple(f.material, f.cantidad, f.precio)
    }
    fun tasaVista(itemId: Int, refino: Int): Int? = tasasVistas[itemId to refino]

    /** Lo que cobró el servidor por cada pieza y nivel (objeto, refino actual → material, cuántos, precio). Solo en memoria. */
    private val costosVistos = java.util.concurrent.ConcurrentHashMap<Pair<Int, Int>, Triple<Int, Int, Long>>()

    /**
     * [p] (el paso de la guía) con lo que cobra de verdad el servidor si ya lo dijo: su cantidad y su precio; su material, salvo que sea el
     * «de la Cuenta» del mismo mineral (el plan ya cuenta los dos).
     */
    fun conCostoVisto(itemId: Int, p: TablaDeRefino.Paso): TablaDeRefino.Paso {
        val (material, cantidad, precio) = costosVistos[itemId to p.de] ?: return p
        val mismo = material == p.material || material == PlanDeRefino.deLaCuenta(p.material)
        return p.copy(material = if (mismo) p.material else material, porIntento = cantidad, zeny = precio.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt())
    }
    fun olvidarTasas() { tasasVistas.clear(); costosVistos.clear() }
    /** «objeto:refino=tasa» separados por comas. */
    fun tasasTexto(): String = tasasVistas.entries.joinToString(",") { (k, v) -> "${k.first}:${k.second}=$v" }
    fun cargarTasas(t: String?) {
        t?.split(',')?.forEach { e ->
            val (k, v) = e.split('=').takeIf { it.size == 2 } ?: return@forEach
            val (i, r) = k.split(':').takeIf { it.size == 2 } ?: return@forEach
            val item = i.toIntOrNull(); val ref = r.toIntOrNull(); val tasa = v.toIntOrNull()
            if (item != null && ref != null && tasa != null && tasa in 0..10000) tasasVistas[item to ref] = tasa
        }
    }

    /** Una ficha no autoriza el envío por sí sola: debe coincidir con la operación planificada. */
    fun impedimento(f: Ficha, plan: PlanDeRefino.Paso, pieza: EnMochila?, mochila: List<EnMochila>,
        zeny: Long, reserva: Long): String? {
        if (pieza == null || pieza.indice != plan.indice || pieza.itemId != plan.itemId ||
            pieza.refino != plan.paso.de || pieza.cantidad != 1 || pieza.equipado) return "instancia no confirmada o equipada"
        if (f.indice != pieza.indice || f.itemId != pieza.itemId || f.refino != pieza.refino) return "ficha de otra pieza"
        if (f.motivo != "pode" || f.balcao) return "refinador no autorizado o rechazo"
        // Por encima del nivel seguro también: en este juego fallar nunca rompe la pieza, como mucho baja un nivel (Angel lo
        // aceptó). Solo no se intenta lo que el servidor da en 0 %.
        if (f.tasa <= 0) return "el servidor da 0 % de éxito para +${f.refino} → +${f.refino + 1}"
        // El servidor gasta primero el Oridecon/Elunium «de la Cuenta» si lo tienes: vale como el común.
        val material = f.material == plan.paso.material || f.material == PlanDeRefino.deLaCuenta(plan.paso.material)
        if (!material || f.cantidad != plan.paso.porIntento || f.precio > plan.paso.zeny.toLong()) return "coste o material distinto"
        // El común y el de la cuenta, como los cuenta el plan (antes solo el que nombraba el servidor: con uno de cada, el plan decía
        // «listo» y aquí siempre faltaba; un viaje a la forja por hora para nada). Lo que diga el servidor ([Ficha.disponibles]) manda.
        val validos = setOfNotNull(plan.paso.material, PlanDeRefino.deLaCuenta(plan.paso.material))
        val propios = mochila.filter { it.itemId in validos && !it.equipado }.sumOf { it.cantidad.coerceAtLeast(0).toLong() }
        if (propios < f.cantidad || f.disponibles < f.cantidad) return "material insuficiente"
        val saldo = minOf(zeny, f.zeny ?: return "saldo del servidor no confirmado")
        if (saldo < 0 || f.precio > (saldo - reserva.coerceAtLeast(0)).coerceAtLeast(0)) return "reserva protegida"
        return null
    }
}
