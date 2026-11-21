package roidle.nucleo

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import kotlin.test.assertEquals

class TraduccionCatalogoTest {
    @Test
    fun `traduce un catálogo con todos los mapas y monstruos sin fallar`() {
        val datos = DatosDelJuego.delRecurso()
        val mapas = JSONArray()
        datos.mapas.forEach { (id, m) ->
            val mons = JSONArray()
            m.spawn.forEach { (mid, _) -> datos.monstruos[mid]?.let { mons.put(JSONObject().put("mobId", mid).put("nome", it.nombrePt).put("drops", JSONArray())) } }
            mapas.put(JSONObject().put("mapa", id).put("rotulo", m.nombre + " (Pré)").put("regiao", "X").put("nivelQueAbre", 1).put("monstros", mons))
        }
        val cat = ArmadorDeCatalogo.armar(listOf(JSONObject().put("mapas", mapas)))
        val t0 = System.currentTimeMillis()
        val tr = TraducirServidor(datos).catalogo(cat)
        println("catálogo traducido en ${System.currentTimeMillis() - t0} ms")
        assertEquals(cat.mapas.size, tr.mapas.size)
        datos.monstruos.values.forEach { TraducirServidor(datos).texto(it.nombrePt) }
    }
}
