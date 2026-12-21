package roidle.nucleo

import org.json.JSONObject

/**
 * Observación pasiva del protocolo clásico. No confunde un impacto con una ejecución:
 * una habilidad de área puede producir varios avisos y un ataque periódico no es otro lanzamiento.
 * Los valores visuales del protocolo no prueban el HP efectivo ni el SP consumido.
 */
class CombateObservado {
    companion object {
        const val TIPO = "combate-observado-v1"
    }
    private data class Clave(val mapa: String, val skill: Int, val nivel: Int, val sentido: String)
    private class Cuenta {
        var inicios = 0L
        var suelo = 0L
        var impactos = 0L
        var positivos = 0L
        var ceros = 0L
        var negativos = 0L
        var dano = 0L
        var maxDano = 0L
        var golpes = 0L
        var efectos = 0L
        var fallos = 0L
        var curacionMostrada = 0L
        var curaciones = 0L
        val objetivos = HashSet<Long>()
        val causas = sortedMapOf<Int, Long>()
        var delayMax = 0L
    }
    private class Estado {
        var altas = 0L
        var refrescos = 0L
        var bajas = 0L
        var cortes = 0L
        var ms = 0L
        var desde: Long? = null
        var valor = 0
    }
    private val cuentas = linkedMapOf<Clave, Cuenta>()
    private val estados = sortedMapOf<Int, Estado>()
    private val paquetes = sortedMapOf<Int, Long>()
    private val sinFormato = sortedMapOf<Int, Long>()
    private val candidatos = setOf(0x0110,0x0114,0x0115,0x0117,0x011a,0x013e,0x01de,0x07fb,0x0b1a,0x09cb,0x08c8)
    private var fuera = 0L
    private var omitidos = 0L
    private var inicio: Long? = null
    private var revision = 0L
    private var revisionPublicada = -1L
    private var publicada = 0L

    fun limpiar() {
        cuentas.clear(); estados.clear(); paquetes.clear(); sinFormato.clear()
        fuera = 0; omitidos = 0; inicio = null; revision = 0; revisionPublicada = -1; publicada = 0
    }
    private fun sumar(m: MutableMap<Int, Long>, id: Int) {
        if (id in m || m.size < 512) m[id] = (m[id] ?: 0) + 1
    }
    private fun cuenta(mapa: String, skill: Int, nivel: Int, sentido: String): Cuenta? {
        if (skill <= 0 && sentido != "ataque básico propio" && sentido != "ataque básico recibido") return null
        val k = Clave(mapa, skill, nivel, sentido)
        cuentas[k]?.let { return it }
        if (cuentas.size >= 256) {
            // Lleno (v1.313): deja lugar el mapa más viejo que no es este. La observación dura lo que la sesión (las reconexiones no la
            // borran) y la app cambia de mapa: antes, llenas las 256 filas, los mapas nuevos ya no se medían en el resto de la sesión (lo
            // que aprende del golpe y de las habilidades, el vigía del ataque).
            val viejo = cuentas.keys.firstOrNull { it.mapa != mapa }?.mapa
            if (viejo == null) { omitidos++; return null }
            cuentas.keys.removeAll { it.mapa == viejo }
        }
        return Cuenta().also { cuentas[k] = it }
    }

    fun observar(p: Fragmento.Paquete, aid: Long, mapa: String, ahora: Long) {
        if (inicio == null) inicio = ahora
        sumar(paquetes,p.id); revision++
        if (p.id !in candidatos) return
        if (aid <= 0) { fuera++; return }
        val r = p.lector(variable = false)
        fun direccion(src: Long, dst: Long): String? = when {
            src == aid -> "propio"
            dst == aid -> "recibido"
            else -> { fuera++; null }
        }
        fun registrarDano(c: Cuenta, dano: Long, golpes: Int, dst: Long) {
            c.impactos++
            if (dano > 0) { c.positivos++; c.dano += dano; c.maxDano = maxOf(c.maxDano, dano) }
            else if (dano == 0L) c.ceros++ else c.negativos++
            c.golpes += golpes.coerceAtLeast(0)
            if (dst > 0 && c.objetivos.size < 4096) c.objetivos.add(dst)
        }
        when (p.id) {
            0x0114, 0x0115, 0x01de -> {
                val esperado = when (p.id) { 0x0114 -> 31; 0x0115 -> 35; else -> 33 }
                if (p.datos.size != esperado) { sumar(sinFormato,p.id); return }
                val skill = r.u16(); val src = r.u32(); val dst = r.u32()
                r.saltar(12)
                if (p.id == 0x0115) r.saltar(4)
                val dano = if (p.id == 0x01de) r.i32().toLong() else r.u16().toShort().toLong()
                val nivel = r.u16().toShort().toInt(); val golpes = r.u16().toShort().toInt()
                val sentido = direccion(src,dst) ?: return
                val c = cuenta(mapa,skill,nivel,sentido) ?: return
                registrarDano(c,dano,golpes,dst)
            }
            0x011a, 0x09cb -> {
                val esperado = if (p.id == 0x09cb) 17 else 15
                if (p.datos.size != esperado) { sumar(sinFormato,p.id); return }
                val skill = r.u16()
                val valor = if (p.id == 0x09cb) r.i32() else r.u16().toShort().toInt()
                val dst = r.u32(); val src = r.u32(); val ok = r.u8()
                if (ok !in 0..1) { sumar(sinFormato,p.id); return }
                val sentido = direccion(src,dst) ?: return
                val c = cuenta(mapa,skill,-1,sentido) ?: return
                if (ok == 1) {
                    c.efectos++
                    // AL_HEAL y NV_FIRSTAID: campo visual de curación, no HP efectivo.
                    if (skill in setOf(28,142) && valor > 0) { c.curaciones++; c.curacionMostrada += valor }
                    if (dst > 0 && c.objetivos.size < 4096) c.objetivos.add(dst)
                } else c.fallos++
            }
            0x0117 -> {
                if (p.datos.size != 18) { sumar(sinFormato,p.id); return }
                val skill = r.u16(); val src = r.u32(); val nivel = r.u16().toShort().toInt()
                if (src != aid) { fuera++; return }
                cuenta(mapa,skill,nivel,"propio")?.let { it.suelo++ }
            }
            0x013e, 0x07fb, 0x0b1a -> {
                val esperado = when(p.id) { 0x013e -> 24; 0x07fb -> 25; else -> 29 }
                if (p.datos.size != esperado) { sumar(sinFormato,p.id); return }
                val src = r.u32(); val dst = r.u32(); r.saltar(4)
                val skill = r.u16(); r.saltar(4); val delay = r.u32()
                val sentido = direccion(src,dst) ?: return
                cuenta(mapa,skill,-1,sentido)?.let { it.inicios++; it.delayMax = maxOf(it.delayMax,delay) }
            }
            0x0110 -> {
                // ACK local de skill (14 bytes en 20211103, 10 en el formato clásico).
                if (p.datos.size !in setOf(10,14)) { sumar(sinFormato,p.id); return }
                val skill = r.u16(); r.saltar(p.datos.size - 6)
                val flag = r.u8(); val causa = r.u8()
                if (flag !in 0..1) { sumar(sinFormato,p.id); return }
                if (flag == 0) cuenta(mapa,skill,-1,"propio")?.let { it.fallos++; it.causas[causa] = (it.causas[causa] ?: 0)+1 }
            }
            0x08c8 -> {
                if (p.datos.size != 34) { sumar(sinFormato,p.id); return }
                val src = r.u32(); val dst = r.u32(); r.saltar(12)
                val dano = r.i32().toLong(); val sp = r.u8(); val golpes = r.u16(); val accion = r.u8()
                val segundo = r.i32().toLong()
                if (sp != 0 || accion !in setOf(0,8,9,10,11,13)) return
                val sentido = direccion(src,dst) ?: return
                val c = cuenta(mapa,0,-1,if (sentido == "propio") "ataque básico propio" else "ataque básico recibido") ?: return
                registrarDano(c,if (dano >= 0 && segundo >= 0) dano + segundo else -1,golpes,dst)
            }
            else -> sumar(sinFormato,p.id)
        }
    }

    fun estado(id: Int, on: Boolean, valor: Int, ahora: Long) {
        if (id !in 0..4095) return
        val e = estados.getOrPut(id) { Estado() }
        revision++
        if (on) {
            if (e.desde == null) { e.altas++; e.desde = ahora } else e.refrescos++
            e.valor = valor
        } else {
            e.bajas++
            e.desde?.let { e.ms += (ahora-it).coerceAtLeast(0) }
            e.desde = null
        }
    }

    /** Un corte de conexión no prueba que el estado haya expirado. */
    fun cortarEstados(ahora: Long) {
        estados.values.forEach { e -> e.desde?.let {
            e.ms += (ahora-it).coerceAtLeast(0); e.desde = null; e.cortes++; revision++
        } }
    }

    fun publicar(ahora: Long, forzar: Boolean = false): JSONObject? {
        if (inicio == null || revision == revisionPublicada || (!forzar && ahora-publicada < 15000)) return null
        revisionPublicada = revision; publicada = ahora
        val encabezado = "Observación acumulada: " + ((ahora-(inicio ?: ahora)).coerceAtLeast(0)/1000) + " s · " +
            paquetes.values.sum() + " paquetes · " + fuera + " avisos sin atribución propia · SP por skill no observado"
        val filas = cuentas.entries.sortedByDescending { (_,c) -> c.impactos+c.efectos+c.inicios+c.suelo+c.fallos }.map { (k,c) ->
            val n = if (k.skill == 0) k.sentido else "Skill #${k.skill}" + (if(k.nivel > 0) " Nv ${k.nivel}" else "") + " ${k.sentido}"
            val partes = mutableListOf("$n @${k.mapa}")
            if (c.inicios > 0) partes += "inicios ${c.inicios} (delay máx ${c.delayMax} ms)"
            if (c.suelo > 0) partes += "avisos suelo ${c.suelo}"
            if (c.impactos > 0) partes += "impactos ${c.impactos} · positivos ${c.positivos} · daño mostrado ${c.dano} · máx ${c.maxDano} · cero ${c.ceros} · negativos ${c.negativos} · golpes indicados ${c.golpes}"
            if (c.efectos > 0) partes += "avisos de efecto OK ${c.efectos}"
            if (c.curaciones > 0) partes += "curación mostrada ${c.curacionMostrada} (${c.curaciones} avisos)"
            if (c.fallos > 0) partes += "avisos de fallo ${c.fallos}" + if (c.causas.isEmpty()) "" else " causas ${c.causas}"
            if (c.objetivos.isNotEmpty()) partes += "IDs objetivo distintos observados ${c.objetivos.size}"
            partes.joinToString(" · ")
        }
        val efs = estados.map { (id,e) ->
            val ms = e.ms + (e.desde?.let { (ahora-it).coerceAtLeast(0) } ?: 0)
            "#$id: +${e.altas}/ref ${e.refrescos}/-${e.bajas}/corte ${e.cortes}, ${ms/1000}s vistos, valor ${e.valor}"
        }
        val cob = candidatos.sorted().joinToString(" ") { "%04x=%d".format(it,paquetes[it] ?: 0L) }
        val sin = sinFormato.entries.joinToString(" ") { "%04x=%d".format(it.key,it.value) }
        val base = encabezado + "\n" + (if(filas.isEmpty()) "Sin eventos de habilidad atribuibles en los formatos reconocidos." else filas.take(18).joinToString("\n")) +
            (if (filas.size > 18) "\n… ${filas.size-18} filas más en diagnóstico" else "") +
            (if (efs.isEmpty()) "" else "\nEstados observados: " + efs.take(18).joinToString(" · ")) +
            "\nCobertura combate: $cob" + (if (sin.isEmpty()) "" else " · pendientes: $sin")
        val extra = encabezado + "\n" + filas.joinToString("\n") + "\nEstados:\n" + efs.joinToString("\n") +
            "\nCobertura combate: $cob\nFormatos pendientes: $sin\nFilas omitidas por límite: $omitidos" +
            "\nInventario de paquetes (id=cuenta): " + paquetes.entries.joinToString(" ") { "%04x=%d".format(it.key,it.value) }
        // Datos estructurados para el panel y el historial. No se guardan IDs de actores.
        val registros = org.json.JSONArray()
        cuentas.forEach { (k,c) -> registros.put(JSONObject()
            .put("mapa",k.mapa.substringBefore('@').removeSuffix(".gat"))
            .put("id",k.skill).put("nivel",k.nivel).put("sentido",k.sentido)
            .put("inicios",c.inicios).put("impactos",c.impactos).put("positivos",c.positivos)
            .put("ceros",c.ceros).put("negativos",c.negativos).put("golpes",c.golpes)
            .put("dano",c.dano).put("maxDano",c.maxDano).put("efectos",c.efectos)
            .put("curacion",c.curacionMostrada).put("curaciones",c.curaciones)
            .put("fallos",c.fallos).put("suelo",c.suelo)) }
        val estadosDatos = JSONObject()
        estados.forEach { (id,e) -> estadosDatos.put(id.toString(),JSONObject()
            .put("ms",e.ms+(e.desde?.let { (ahora-it).coerceAtLeast(0) } ?: 0))
            .put("activo",e.desde != null).put("altas",e.altas).put("bajas",e.bajas)) }
        return JSONObject().put("resumen",base).put("diagnostico",extra)
            .put("filas",registros).put("estados",estadosDatos)
            .put("segundos",(ahora-(inicio ?: ahora)).coerceAtLeast(0)/1000)
    }
}
