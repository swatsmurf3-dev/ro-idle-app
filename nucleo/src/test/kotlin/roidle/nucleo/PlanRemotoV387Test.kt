package roidle.nucleo

import org.json.JSONObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** El plan de build y mapa se comparte por el enlace existente sin enviar acciones de interfaz. */
class PlanRemotoV387Test {
    private fun viaje(o: JSONObject) = JSONObject(o.toString())
    private fun saludo() = Compartido().saludo("1.387").put("m", MandoDelGrupo.ENTIENDE)

    private fun plan() = MandoDelGrupo.Plan(
        personaje = "Maumaaris",
        clase = "Principiante",
        nivel = 4,
        mapaId = "prt_fild08",
        mapaNombre = "Campo de Prontera",
        atributos = mapOf("fuerza" to 10, "agilidad" to 15, "vitalidad" to 5),
        habilidades = mapOf("golpe" to 3),
        revision = 7,
    )

    @Test fun `el lider comparte el plan y el otro lo recibe una sola vez`() {
        val lider = MandoDelGrupo(lleva = true)
        val otro = MandoDelGrupo(lleva = false)
        lider.recibir(viaje(saludo()))
        otro.recibir(viaje(saludo()))

        val mensaje = assertNotNull(lider.plan(plan()))
        assertEquals("plan", mensaje.getString("t"))
        assertEquals(MandoDelGrupo.Llego.Cambio, otro.recibir(viaje(mensaje)))
        assertEquals(plan(), otro.planActual)
        assertEquals(MandoDelGrupo.Llego.Nada, otro.recibir(viaje(mensaje)))
        assertNull(lider.plan(plan()), "no reenvía un plan que no cambió")
    }

    @Test fun `un plan invalido no se publica ni se acepta`() {
        val lider = MandoDelGrupo(lleva = true)
        val otro = MandoDelGrupo(lleva = false)
        lider.recibir(viaje(saludo()))
        otro.recibir(viaje(saludo()))
        val invalido = plan().copy(nivel = 0)
        assertNull(lider.plan(invalido))

        val corrupto = JSONObject().put("t", "plan").put("p",
            plan().aJson().put("nivel", 0))
        assertEquals(MandoDelGrupo.Llego.Nada, otro.recibir(viaje(corrupto)))
        assertNull(otro.planActual)
        assertFalse(plan().copy(mapaId = "").valido())
    }

    @Test fun `el plan viejo no se conserva al iniciar una nueva sesion`() {
        val otro = MandoDelGrupo(lleva = false)
        otro.recibir(viaje(saludo()))
        val mensaje = JSONObject().put("t", "plan").put("p", plan().aJson())
        assertIs<MandoDelGrupo.Llego.Cambio>(otro.recibir(viaje(mensaje)))
        otro.recibir(viaje(saludo()))
        assertNull(otro.planActual)
    }
}
