package roidle.app

import org.json.JSONObject
import roidle.caza.Almacenes

/**
 * Las opciones generales de un grupo en dos teléfonos (v1.386; Angel: «que al conectarlo así, las opciones del otro teléfono de misiones etc se desabiliten y pueda
 * modificar o usar las configuraciones mías»): con los dos sincronizados valen en los dos las del que lleva el grupo. El otro guarda las suyas aparte, caza con esas y,
 * cuando el grupo deja de ir en los dos teléfonos (o pasa a llevarlo él), vuelve a las suyas.
 *
 * Son las de Ajustes › Lo que hace solo (el modo, cómo caza el grupo, cada interruptor y lo que se elige debajo), los límites de las compras y qué guardar al vender.
 * No viaja lo de cada personaje (se cambia en su ficha), lo que midió la app, el mapa fijado (lo elige quien lleva el grupo) ni «Actualizar sola», que es del teléfono.
 */
object AjustesDelGrupo {
    /** Los interruptores de Ajustes › Lo que hace solo, también el que «Todo automático» no enciende. */
    private val INTERRUPTORES = LoQueHaceLaApp.CLAVES + "farmeo"

    /** Una opción que no es un interruptor: cómo se lee y cómo se pone si es otra (y vale). [nombre], para el Registro. */
    private class Opcion(val clave: String, val nombre: String, val leer: (Almacenes) -> Any, val poner: (Almacenes, JSONObject) -> Unit)

    private fun delAutopiloto(clave: String, nombre: String, leer: () -> Any, poner: (JSONObject) -> Unit) =
        Opcion(clave, nombre, { leer() }) { c, a -> poner(a); Preferencias.guardarAutopiloto(c) }

    /** Qué guardar al vender: se guarda junto. */
    private fun venta(clave: String, nombre: String, leer: (Registro.ReglasDeVenta) -> Boolean, con: (Registro.ReglasDeVenta, Boolean) -> Registro.ReglasDeVenta) =
        Opcion("v_$clave", nombre, { leer(Registro.reglasDeVenta) }) { c, a ->
            Registro.reglasDeVenta = con(Registro.reglasDeVenta, a.optBoolean("v_$clave")); Preferencias.guardarReglasDeVenta(c, Registro.reglasDeVenta)
        }

    private val OPCIONES = listOf(
        delAutopiloto("modo", "Mapa, pociones y habilidades", { Autopiloto.modo.name }) { a ->
            Autopiloto.Modo.values().firstOrNull { it.name == a.optString("modo") }?.let { Autopiloto.modo = it } },
        Opcion("zonas", "Cómo caza el grupo", { Preferencias.porSuCuenta(it) }) { c, a -> Preferencias.guardarPorSuCuenta(c, a.optBoolean("zonas")); Caza.aplicarComoCazanYa() },
        delAutopiloto("fuera", "Qué equipo buscar", { Autopiloto.fueraDeLaBuild }) { Autopiloto.fueraDeLaBuild = it.optBoolean("fuera") },
        delAutopiloto("igual", "Refino", { Autopiloto.refinoPorIgual }) { Autopiloto.refinoPorIgual = it.optBoolean("igual") },
        delAutopiloto("minerales", "Mínimo de minerales para ir a la forja", { Autopiloto.minMinerales }) { a -> a.optInt("minerales").takeIf { it > 0 }?.let { Autopiloto.minMinerales = it } },
        delAutopiloto("reserva", "Reserva de zeny", { Autopiloto.reserva }) { a -> Autopiloto.reserva = a.optLong("reserva").coerceAtLeast(0) },
        delAutopiloto("horas", "Se paga en máx.", { Autopiloto.topeHoras }) { a -> a.optDouble("horas", 0.0).takeIf { it > 0 }?.let { Autopiloto.topeHoras = it.coerceAtMost(200.0) } },
        delAutopiloto("mejora", "Mejora mín.", { Autopiloto.mejoraEquipoPct }) { a -> a.optInt("mejora").takeIf { it > 0 }?.let { Autopiloto.mejoraEquipoPct = it.coerceIn(2, 30) } },
        venta("cartas", "Guardar las cartas", { it.guardarCartas }) { r, si -> r.copy(guardarCartas = si) },
        venta("raros", "Guardar los raros", { it.guardarRaros }) { r, si -> r.copy(guardarRaros = si) },
        venta("refino", "Guardar Oridecon y Elunium", { it.guardarRefino }) { r, si -> r.copy(guardarRefino = si) },
        venta("misiones", "Guardar lo que piden misiones", { it.guardarParaMisiones }) { r, si -> r.copy(guardarParaMisiones = si) },
        venta("valiosos", "Guardar los materiales valiosos", { it.guardarValiosos }) { r, si -> r.copy(guardarValiosos = si) },
        venta("equipo", "Vender el equipo sin build", { it.venderEquipoSinBuild }) { r, si -> r.copy(venderEquipoSinBuild = si) },
    )

    /** Las de este teléfono ahora, para el otro. */
    fun leer(c: Almacenes): JSONObject = JSONObject().apply {
        INTERRUPTORES.forEach { put(it, LoQueHaceLaApp.encendida(c, it)) }
        OPCIONES.forEach { put(it.clave, it.leer(c)) }
    }

    /** Pone las de [a] que son otras (las que no trae, las deja), como si se cambiaran en la pantalla. Devuelve cuáles cambiaron, por su nombre. */
    fun poner(c: Almacenes, a: JSONObject): List<String> {
        val cambian = ArrayList<String>()
        val interruptores = INTERRUPTORES.filter { a.has(it) && a.optBoolean(it) != LoQueHaceLaApp.encendida(c, it) }
        LoQueHaceLaApp.cambiar(c, interruptores.associateWith { a.optBoolean(it) })
        interruptores.mapTo(cambian) { "«${LoQueHaceLaApp.nombre(it)}» ${if (a.optBoolean(it)) "encendido" else "apagado"}" }
        for (o in OPCIONES) {
            if (!a.has(o.clave)) continue
            val antes = o.leer(c)
            // Lo que viajó como número vuelve como otro tipo de número: se compara escrito.
            if (igual(antes, a.opt(o.clave))) continue
            o.poner(c, a)
            if (o.leer(c) != antes) cambian += "«${o.nombre}»"
        }
        return cambian
    }

    private fun igual(a: Any?, b: Any?): Boolean = if (a is Number && b is Number) a.toDouble() == b.toDouble() else a == b

    // ── En el teléfono que sigue al otro ──

    /** Este teléfono caza con las [suyas], del que lleva el grupo. La primera vez guarda aparte las de aquí. Devuelve si cambió algo. */
    fun usar(c: Almacenes, suyas: JSONObject): Boolean {
        val primera = Preferencias.ajustesPropios(c) == null
        if (primera) Preferencias.guardarAjustesPropios(c, leer(c).toString())
        val cambian = poner(c, suyas)
        if (primera) Registro.anotar("Grupo en dos teléfonos: aquí valen ahora las opciones del teléfono que lleva el grupo; las de este vuelven cuando dejen de ir juntos." +
            (if (cambian.isEmpty()) "" else " Cambian: ${cambian.joinToString(", ")}."))
        else if (cambian.isNotEmpty()) Registro.anotar("Desde el teléfono que lleva el grupo: ${cambian.joinToString(", ")}.")
        return primera || cambian.isNotEmpty()
    }

    /** Si el grupo de aquí ya no lo lleva el otro teléfono, vuelven las opciones que tenía este. */
    fun revisar(c: Almacenes) {
        val propias = Preferencias.ajustesPropios(c) ?: return
        val r = Preferencias.reparto(c)
        if (r.grupo(r.lugar(0)).loLlevaElOtro) return
        Preferencias.guardarAjustesPropios(c, null)
        val cambian = try { poner(c, JSONObject(propias)) } catch (e: org.json.JSONException) { emptyList() }
        Registro.anotar("Grupo en dos teléfonos: vuelven las opciones de este teléfono" + (if (cambian.isEmpty()) "." else ": ${cambian.joinToString(", ")}."))
    }

    /** Por qué no se cambian aquí ahora; null si se puede. */
    val porQueNo: String? get() = if (MandoEntreTelefonos.loPoneElOtro) "Las opciones las pone el teléfono que lleva el grupo: cámbialas ahí y valen en los dos." else null

    /**
     * Van a cambiar una opción en la pantalla de este teléfono. Si las pone el otro, no se puede: devuelve por qué. Si no (llevan un rato sin encontrarse), lo que se
     * elija aquí pasa a ser lo suyo: ya no vuelven las de antes.
     */
    fun alTocarlas(c: Almacenes): String? = porQueNo ?: null.also { if (Preferencias.ajustesPropios(c) != null) Preferencias.guardarAjustesPropios(c, null) }
}
