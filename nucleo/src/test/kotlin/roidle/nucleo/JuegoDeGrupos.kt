package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject

/**
 * El juego, en lo que hace falta para un grupo en dos teléfonos (v1.385, [EntreTelefonos]): varias cuentas conectadas a la vez con su [Sesion] de verdad,
 * el Buscador de Grupos (con su nombre, su contraseña y sus filtros), la corona, las reglas, los viajes con su canal y quien se desconecta. Cada
 * [Telefono] corre su app aparte: lo que las cuentas de un teléfono se cuentan entre ellas ([EntreTelefonos.conocidos]) no lo ve el otro.
 */
class JuegoDeGrupos {
    inner class Personaje(val nombre: String, val nivel: Int, val clase: Int, val hpMax: Int, val telefono: Telefono) {
        val aid = 2_000_000L + (++cuantos); val gid = 150_000L + cuantos
        var mapa = "prt_fild01"; var canal = 1
        var conectada = false
        var fueraDesde = 0L
        var sacadaDe = 0L
        var viaje: Pair<String, Long>? = null
        var viajes = 0
        val red = RedFalsa()
        var leidos = 0
        val eventos = ArrayList<Evento>()
        var sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }
        fun lineas() = eventos.filterIsInstance<Evento.Linea>().joinToString("\n") { it.texto }
        val lugar get() = "$mapa@c$canal"
        fun recibe(vararg p: ByteArray) = telefono.adentro { sesion.alRecibir(red.ultima, p.fold(ByteArray(0)) { a, b -> a + b }) }
    }

    /** Un teléfono con la app: sus cuentas ([gente]; la primera va delante) y lo que su caza dice cada segundo de lo que les falta ([leFalta]). */
    inner class Telefono(val nombre: String, var otro: TusGrupos.OtroTelefono) {
        val gente = ArrayList<Personaje>()
        private val conocidos = java.util.concurrent.ConcurrentHashMap<String, EntreTelefonos.Conocido>()
        var elGrupo = "Los Pibes"; var contrasena = "445566"
        /** No se acuerda de a quiénes sacó del grupo (los sacó otro, o desde el juego). */
        var olvidadizo = false
        /** Lo que la caza de ese teléfono ve que les falta a las suyas, con la corona allí: qué y a qué mapa las lleva. Null = todavía no lo sabe. */
        var leFalta: () -> Pair<LoSuyo, String>? = { LoSuyo.NADA to "" }
        /** El mapa de siempre que calcula este teléfono. */
        var mapaNormal = "pay_fild10"
        /** El otro teléfono, si van enlazados por el wifi ([EnlaceDeTelefonos]): los pilotos se sincronizan y el que lleva sabe qué les falta a las de allá. */
        var enlazadoCon: Telefono? = null
        var encendido = false
        /** Con la app en marcha: lo que cada cuenta anota para las suyas queda en su teléfono. */
        fun <T> adentro(b: () -> T): T {
            val antes = EntreTelefonos.conocidos
            EntreTelefonos.conocidos = conocidos
            try { return b() } finally { EntreTelefonos.conocidos = antes }
        }
        val primera get() = gente.first()
        val leToca get() = adentro { primera.sesion.queLeToca() }
        val nota get() = adentro { primera.sesion.notaDelOtroTelefono() }
        fun configurar() {
            val suyos = gente.map { it.nombre }.toSet()
            val sacados = if (olvidadizo) emptySet() else gente.flatMap { it.eventos }.filterIsInstance<Evento.SacadoDelGrupo>().map { it.nombre }.toSet()
            gente.forEach { p -> p.sesion.configDeGrupo = ConfigDeGrupo(true, primera.nombre, suyos, nombre = elGrupo, otroTelefono = otro, contrasena = contrasena, deAqui = suyos,
                cabeza = primera.nombre, sacados = sacados) }
        }
        fun encender() { encendido = true; configurar(); gente.forEach { entrar(it) } }
        /** El teléfono se queda sin señal o sin batería. */
        fun apagar() { encendido = false; gente.forEach { it.conectada = false; it.fueraDesde = reloj; it.viaje = null }; conocidos.clear() }
        fun reiniciar() {
            gente.forEach { p -> p.sesion = Sesion(p.red, TablaDeTamanos.delRecurso()) { p.eventos += it } }
            encender()
        }
        fun lineas() = gente.joinToString("\n") { "── ${it.nombre}\n${it.lineas()}" }
    }

    class Grupo(val id: Long, val nombre: String, var senha: String?, var lider: Personaje, var diferencia: Int = 15) {
        val miembros = arrayListOf(lider)
        var exp = 0; var itens = 0; var llama = false; var cerrado = false
        val expulsados = HashSet<String>()
        val privado get() = senha != null
    }

    private var cuantos = 0
    var reloj = 1_000_000L
        private set
    val telefonos = ArrayList<Telefono>()
    val grupos = ArrayList<Grupo>()
    private var siguienteGrupo = 700L
    /** Si el Buscador de Grupos corta la lista: cuántos grupos de otra gente salen antes que los demás. */
    var ajenosDelante = 0
    /** Grupos que ese personaje todavía no ve en la lista (el juego los dejó fuera). */
    var noVe: (Personaje, Grupo) -> Boolean = { _, _ -> false }
    private val errores = HashMap<Long, Int>()

    fun telefono(nombre: String, otro: TusGrupos.OtroTelefono, vararg gente: Triple<String, Int, Int>, hp: Map<String, Int> = emptyMap()): Telefono =
        Telefono(nombre, otro).also { t -> gente.forEach { (n, nivel, clase) -> t.gente += Personaje(n, nivel, clase, hp[n] ?: 3000, t) }; telefonos += t }

    private val todos get() = telefonos.flatMap { it.gente }
    fun grupoDe(p: Personaje) = grupos.firstOrNull { p in it.miembros }
    /** Los que están en el grupo del que lleva la corona [p]. */
    fun conQuien(p: Personaje) = grupoDe(p)?.miembros?.map { it.nombre }?.toSet().orEmpty()

    private fun entrar(p: Personaje) {
        p.conectada = true; p.fueraDesde = 0L; p.viaje = null
        p.sesion.esMapaDeCaza = { "fild" in it || "dun" in it }
        p.telefono.adentro { p.sesion.iniciar(Cuenta("c_${p.nombre}", "secreta", ""), ConfigServidor(), reloj); p.sesion.alAbrir(p.red.ultima) }
        p.recibe(ServidorFalso.loginAceptado3(p.aid, 99, 1, "127.0.0.1", 6121)); p.telefono.adentro { p.sesion.alAbrir(p.red.ultima) }
        p.recibe(Escritor(4).u32(p.aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        p.recibe(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(p.gid, 0, p.nombre, p.nivel, p.clase, p.mapa)), ServidorFalso.estadoDelPin(0, p.aid))
        p.recibe(ServidorFalso.mapaAsignado(p.gid, p.mapa, "127.0.0.1", 5121)); p.telefono.adentro { p.sesion.alAbrir(p.red.ultima) }
        p.recibe(ServidorFalso.entradaAceptada3())
        check(p.sesion.paso == Paso.CAZANDO) { "${p.nombre}: ${p.sesion.paso}" }
        p.leidos = p.red.enviados.size
        avisar(grupoDe(p))
    }

    // ── El servidor ────────────────────────────────────────────────────────────────

    private fun estado(p: Personaje, recado: String = ""): ByteArray {
        val g = grupoDe(p)
        val o = JSONObject().put("eu", JSONObject().put("souLider", g?.lider === p).put("aceitaConvites", true)).put("recado", recado)
        if (g != null) {
            val fuera = if (g.lider.conectada) 0L else reloj - g.lider.fueraDesde
            o.put("grupo", JSONObject().put("nome", g.nombre).put("exp", g.exp).put("itens", g.itens).put("chamaAoViajar", g.llama).put("diferenca", g.diferencia)
                .put("visibilidade", if (g.cerrado) "fechado" else if (g.privado) "privado" else "publico")
                .put("coroa", JSONObject().put("mostrar", !g.lider.conectada && g.lider !== p).put("liderForaMs", fuera).put("faltaMs", (15 * 60_000L - fuera).coerceAtLeast(0)).put("emCurso", false))
                .put("membros", JSONArray(g.miembros.map { m ->
                    JSONObject().put("nome", m.nombre).put("contaId", m.aid).put("personagemId", m.gid).put("classe", m.clase).put("nivel", m.nivel).put("hp", m.hpMax).put("hpMaximo", m.hpMax)
                        .put("online", m.conectada).put("vivo", true).put("mapa", if (m.conectada) m.mapa else "").put("canal", m.canal).put("ehLider", g.lider === m).put("souEu", m === p)
                })))
        }
        return ServidorFalso.json(GrupoPaquetes.ZC_RAGIDLE_GRUPO, o.toString())
    }

    private fun avisar(g: Grupo?) { g?.miembros?.filter { it.conectada }?.forEach { it.recibe(estado(it)) } }

    private fun lista(p: Personaje, filtros: JSONObject): ByteArray {
        val mio = grupoDe(p)
        fun json(g: Grupo): JSONObject {
            val min = g.miembros.maxOf { it.nivel } - g.diferencia; val max = g.miembros.minOf { it.nivel } + g.diferencia
            val porque = when { mio != null -> "ja-tem-grupo"; !g.lider.conectada -> "lider-offline"; g.miembros.size >= 10 -> "cheio"; p.nivel !in min..max -> "fora-da-faixa"; else -> "" }
            return JSONObject().put("grupoId", g.id).put("nome", g.nombre).put("liderNome", g.lider.nombre).put("liderOnline", g.lider.conectada).put("vagas", 10 - g.miembros.size)
                .put("limite", 10).put("faixa", JSONObject().put("minimo", min).put("maximo", max)).put("mapa", g.lider.mapa).put("privado", g.privado).put("anunciado", !g.cerrado).put("temSenha", g.privado)
                .put("podeEntrar", porque.isEmpty()).apply { if (porque.isNotEmpty()) put("recusa", porque) }.put("expulso", p.nombre in g.expulsados)
                .put("membros", JSONArray(g.miembros.map { JSONObject().put("nome", it.nombre) }))
        }
        // Los de otra gente son de otro nivel: con «Ocultar fuera del rango» no salen.
        val ajenos = if (filtros.optBoolean("ocultarForaDaFaixa")) 0 else ajenosDelante
        val caben = (200 - ajenos).coerceAtLeast(0)
        val salen = grupos.filter { !it.cerrado && !noVe(p, it) }.take(caben)
        val o = JSONObject().put("grupos", JSONArray(salen.map { json(it) })).put("omitidos", (grupos.size - salen.size).coerceAtLeast(0) + (if (ajenos > 200) ajenos - 200 else 0))
        if (mio != null) o.put("meu", JSONObject().put("grupoId", mio.id).put("souLider", mio.lider === p))
        return ServidorFalso.json(4073, o.toString())
    }

    private fun resultado(p: Personaje, acao: String, motivo: String? = null) =
        p.recibe(ServidorFalso.json(4072, JSONObject().put("acao", acao).put("ok", motivo == null).apply { if (motivo != null) put("motivo", motivo) }.toString()))

    fun sale(p: Personaje) {
        val g = grupoDe(p) ?: return
        g.miembros -= p
        if (g.miembros.isEmpty()) grupos -= g else if (g.lider === p) g.lider = g.miembros.firstOrNull { it.conectada } ?: g.miembros.first()
        if (p.conectada) p.recibe(estado(p)); avisar(g)
    }

    private fun lleva(p: Personaje, a: Personaje) { p.viaje = a.lugar to reloj + 2_000 }

    private fun lfg(p: Personaje, o: JSONObject) {
        val g = grupoDe(p)
        when (val acao = o.optString("acao")) {
            "listar" -> p.recibe(lista(p, o.optJSONObject("filtros") ?: JSONObject()))
            "criar" -> {
                val nombre = o.optString("nome").ifBlank { p.nombre }
                when {
                    g != null -> resultado(p, acao, "Você já está em um grupo.")
                    grupos.any { it.nombre.equals(nombre, true) } -> resultado(p, acao, "Já existe um grupo com esse nome.")
                    else -> { val nuevo = Grupo(siguienteGrupo++, nombre, o.optString("senha").ifBlank { null }, p, o.optInt("diferenca", 15)); grupos += nuevo; resultado(p, acao); avisar(nuevo) }
                }
            }
            "entrar" -> {
                val a = grupos.firstOrNull { it.id == o.optLong("grupoId") }
                val motivo = when {
                    g != null -> "Você já está em um grupo."
                    a == null -> "Esse grupo não existe mais."
                    p.nombre in a.expulsados -> "O líder te removeu deste grupo. Só um convite dele te traz de volta."
                    !a.lider.conectada -> "O líder está offline."
                    (errores[p.aid] ?: 0) >= 5 -> "Muitas senhas erradas. Espere alguns minutos."
                    a.senha != null && a.senha != o.optString("senha") -> "Senha incorreta.".also { errores.merge(p.aid, 1, Int::plus) }
                    a.miembros.size >= 10 -> "O grupo está cheio."
                    p.nivel !in (a.miembros.maxOf { it.nivel } - a.diferencia)..(a.miembros.minOf { it.nivel } + a.diferencia) ->
                        "O seu nível ${p.nivel} passa do teto do grupo: aceita nível ${a.miembros.maxOf { it.nivel } - a.diferencia} a ${a.miembros.minOf { it.nivel } + a.diferencia}."
                    else -> null
                }
                if (motivo == null) { a!!.miembros += p; lleva(p, a.lider) }
                resultado(p, acao, motivo); if (motivo == null) avisar(a)
            }
            "privacidade" -> if (g?.lider === p) { g.senha = o.optString("senha").ifBlank { null }; g.cerrado = false; resultado(p, acao); avisar(g) } else resultado(p, acao, "Só o líder.")
            "fechar-anuncio" -> if (g?.lider === p) { g.cerrado = true; resultado(p, acao); avisar(g) }
            "teleportar" -> if (g != null && g.lider !== p && g.lider.conectada) { resultado(p, acao); lleva(p, g.lider) } else resultado(p, acao, "Não é possível teleportar para o líder.")
        }
    }

    private fun accion(p: Personaje, o: JSONObject) {
        val g = grupoDe(p)
        when (o.optString("acao")) {
            "regras" -> if (g?.lider === p) {
                if (o.has("exp")) g.exp = if (o.optInt("exp") == 1 && g.miembros.filter { it.conectada }.let { m -> m.maxOf { it.nivel } - m.minOf { it.nivel } } > 15) 0 else o.optInt("exp")
                if (o.has("itens")) g.itens = o.optInt("itens")
                if (o.has("chamaAoViajar")) g.llama = o.optBoolean("chamaAoViajar")
                if (o.has("diferenca")) g.diferencia = o.optInt("diferenca")
                avisar(g)
            }
            "convidar" -> todos.firstOrNull { it.nombre.equals(o.optString("nome"), true) && it.conectada }?.let { a ->
                if (g?.lider === p && grupoDe(a) == null) a.recibe(ServidorFalso.fijo(GrupoPaquetes.ZC_PARTY_JOIN_REQ, Escritor(28).u32(g.id).cadena(g.nombre, 24).bytes()))
            }
            "chamar" -> if (g?.lider === p) llamar(p, g)
            "pedir-coroa" -> if (g != null && !g.lider.conectada && reloj - g.lider.fueraDesde >= 15 * 60_000L) { g.lider = p; avisar(g) }
        }
    }

    private var pedido = 0
    private fun llamar(p: Personaje, g: Grupo) = g.miembros.filter { it !== p && it.conectada && it.lugar != p.lugar }.forEach {
        it.recibe(ServidorFalso.json(GrupoPaquetes.ZC_RAGIDLE_CHAMADA, JSONObject().put("fase", "aberto").put("pedido", ++pedido).put("lider", p.nombre).put("mapa", p.lugar).toString()))
    }

    private fun atender(p: Personaje, b: ByteArray) {
        fun json() = JSONObject(String(b, 4, b.size - 4, Charsets.UTF_8))
        val g = grupoDe(p)
        when (Lector(b).u16()) {
            GrupoPaquetes.CZ_RAGIDLE_PEDIR_GRUPO -> p.recibe(estado(p))
            GrupoPaquetes.CZ_RAGIDLE_LFG_ACAO -> lfg(p, json())
            GrupoPaquetes.CZ_RAGIDLE_GRUPO_ACAO -> {
                val o = json()
                if (o.optString("acao") == "responder-chamada") { if (o.optBoolean("vai") && g != null) lleva(p, g.lider) } else accion(p, o)
            }
            GrupoPaquetes.CZ_PARTY_JOIN_REQ_ACK -> { val id = Lector(b, 2).u32(); if (b[6].toInt() == 1 && g == null) grupos.firstOrNull { it.id == id }?.let { it.miembros += p; avisar(it) } }
            2010 -> { val aid = Lector(b, 2).u32(); if (g?.lider === p) g.miembros.firstOrNull { it.aid == aid && it.conectada }?.let { g.lider = it; coronas += "${p.nombre}→${it.nombre}"; avisar(g) } }
            256 -> sale(p)
            259 -> { val aid = Lector(b, 2).u32(); if (g?.lider === p) g.miembros.firstOrNull { it.aid == aid }?.let { expulsiones += it.nombre; g.expulsados += it.nombre; sale(it) } }
            Id.CZ_RAGIDLE_VIAJAR -> p.viaje = Lector(b, 2).cadena(16) to reloj + 2_000
            Id.CZ_RAGIDLE_PEDIR_MONSTROS -> Unit
        }
    }
    /** Cada vez que la corona cambió de mano a propósito, y a quién se sacó del grupo. */
    val coronas = ArrayList<String>()
    val expulsiones = ArrayList<String>()

    // ── El tiempo ─────────────────────────────────────────────────────────────────

    /** Lo que hace la caza de cada teléfono con lo que le toca: dice qué les falta a las suyas y elige el mapa. */
    private fun caza(t: Telefono) {
        val s = t.primera.sesion
        t.adentro { t.gente.forEach { it.sesion.sincronizadaCon(t.enlazadoCon?.primera?.nombre) } }
        val toca = t.adentro { s.queLeToca() } ?: return
        if (!toca.lleva || !t.primera.conectada) return
        val f = t.leFalta().let { f -> if (f?.first == LoSuyo.ALGO) f else t.enlazadoCon?.leFalta?.invoke() ?: f }
        if (f != null) t.adentro { s.loSuyoEntreTelefonos(f.first, f.second) }
        val quiero = when { f?.first == LoSuyo.ALGO -> f.second; toca == QueLeToca.TODO && f != null -> t.mapaNormal; else -> return }
        if (Lugar.base(t.primera.mapa) != quiero && t.primera.viaje == null && !s.viajando) t.adentro { s.viajarYCazar("$quiero@c1") }
    }

    fun pasar(ms: Long, cadaSegundo: () -> Unit = {}) {
        val fin = reloj + ms
        while (reloj < fin) {
            reloj += 1000
            for (p in todos.filter { it.conectada }) {
                p.viaje?.takeIf { reloj >= it.second }?.let { (a, _) ->
                    p.viaje = null; p.mapa = Lugar.base(a); p.canal = Lugar.canal(a); p.viajes++
                    p.recibe(ServidorFalso.cambioDeMapa(p.mapa + ".gat")); grupoDe(p)?.let { g -> if (g.lider === p && g.llama) llamar(p, g); avisar(g) }
                }
                p.telefono.adentro { p.sesion.tic(reloj) }
                while (p.leidos < p.red.enviados.size) atender(p, p.red.enviados[p.leidos++].second)
            }
            telefonos.filter { it.encendido }.forEach { caza(it) }
            for (p in todos.filter { it.conectada }) { if (reloj % 5000 == 0L) p.recibe(ServidorFalso.pingLive()); while (p.leidos < p.red.enviados.size) atender(p, p.red.enviados[p.leidos++].second) }
            cadaSegundo()
        }
    }
    /** Pasa el tiempo hasta que [se] cumpla; cuánto tardó, o null si no se cumplió en [ms]. */
    fun hasta(ms: Long, se: () -> Boolean): Long? { val desde = reloj; while (reloj < desde + ms) { if (se()) return reloj - desde; pasar(1000) }; return if (se()) reloj - desde else null }
}
