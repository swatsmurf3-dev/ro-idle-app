package roidle.app

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import roidle.nucleo.TusGrupos.OtroTelefono

/**
 * v1.386 (Angel: «que al conectarlo así, las opciones del otro teléfono de misiones etc se desabiliten y pueda modificar o usar las configuraciones mías»): las
 * opciones generales del que lleva el grupo valen en los dos teléfonos.
 */
class AjustesDelGrupoV386Test : DosTelefonos() {
    private val antes = listOf<Any>(Autopiloto.reserva, Autopiloto.topeHoras, Autopiloto.mejoraEquipoPct, Autopiloto.minMinerales, Autopiloto.refinoPorIgual)
    @Before fun deFabrica() { Registro.reglasDeVenta = Registro.ReglasDeVenta(); MandoEntreTelefonos.olvidar() }
    @After fun comoEstaban() {
        Autopiloto.reserva = antes[0] as Long; Autopiloto.topeHoras = antes[1] as Double; Autopiloto.mejoraEquipoPct = antes[2] as Int; Autopiloto.minMinerales = antes[3] as Int
        Autopiloto.refinoPorIgual = antes[4] as Boolean; Autopiloto.modo = Autopiloto.Modo.AUTO; Registro.reglasDeVenta = Registro.ReglasDeVenta(); Registro.culinariaActiva = true
        MandoEntreTelefonos.olvidar()
    }
    /** Como viaja: escrito como texto y leído otra vez. */
    private fun viaja(o: JSONObject) = JSONObject(o.toString())
    private val todas = LoQueHaceLaApp.CLAVES + "farmeo"
    /** Todo al revés de como está. */
    private fun alReves(o: JSONObject) = viaja(o).apply {
        for (k in keySet().toList()) if (opt(k) is Boolean) put(k, !getBoolean(k))
        put("modo", "CONFIRMAR"); put("reserva", 123_000); put("horas", 25); put("mejora", 12); put("minerales", 40)
    }

    @Test fun `van todas las opciones generales, y al ponerlas quedan iguales`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        val suyas = AjustesDelGrupo.leer(t.caza)
        assertEquals("falta una opción: si se agrega un interruptor o un límite, va también aquí", todas.size + 14, suyas.length())
        assertEquals(emptyList<String>(), AjustesDelGrupo.poner(t.caza, viaja(suyas)))
        val otras = alReves(suyas)
        val cambian = AjustesDelGrupo.poner(t.caza, otras)
        assertEquals(suyas.length(), cambian.size); assertTrue(cambian.toString(), "«Misiones del Pase de Batalla» apagado" in cambian || "«Misiones del Pase de Batalla» encendido" in cambian)
        assertTrue(viaja(AjustesDelGrupo.leer(t.caza)).similar(otras))
        assertEquals(Autopiloto.Modo.CONFIRMAR, Autopiloto.modo); assertEquals(123_000L, Autopiloto.reserva); assertEquals(25.0, Autopiloto.topeHoras, 0.0)
        assertEquals(12, Autopiloto.mejoraEquipoPct); assertEquals(40, Autopiloto.minMinerales); assertTrue(Registro.reglasDeVenta.guardarCartas)
        // Y quedan guardadas: al abrir la app otra vez son esas.
        Autopiloto.reserva = 0; Autopiloto.modo = Autopiloto.Modo.AUTO; Registro.reglasDeVenta = Registro.ReglasDeVenta()
        Preferencias.cargarAutopiloto(t.caza); Registro.reglasDeVenta = Preferencias.reglasDeVenta(t.caza)
        assertTrue(viaja(AjustesDelGrupo.leer(t.caza)).similar(otras))
    }

    @Test fun `lo que no trae o no vale se deja como esta`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        val eran = viaja(AjustesDelGrupo.leer(t.caza))
        // Una app más nueva manda cosas que esta no conoce, o le faltan algunas.
        assertEquals(emptyList<String>(), AjustesDelGrupo.poner(t.caza, JSONObject("""{"modo":"OTRO","minerales":0,"horas":-3,"mejora":"x","algoNuevo":true}""")))
        assertTrue(eran.similar(viaja(AjustesDelGrupo.leer(t.caza))))
        assertEquals(listOf("«Mejora mín.»"), AjustesDelGrupo.poner(t.caza, JSONObject("""{"mejora":99}"""))); assertEquals(30, Autopiloto.mejoraEquipoPct)
    }

    @Test fun `el que sigue usa las del otro, y al dejar de ir juntos vuelven las suyas`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        val mias = viaja(AjustesDelGrupo.leer(t.caza)); val delOtro = alReves(mias)
        assertTrue(AjustesDelGrupo.usar(t.caza, delOtro)); assertTrue(viaja(AjustesDelGrupo.leer(t.caza)).similar(delOtro))
        assertTrue(registro(), "aquí valen ahora las opciones del teléfono que lleva el grupo" in registro())
        assertFalse("ya las tiene", AjustesDelGrupo.usar(t.caza, delOtro))
        // El otro cambió una: solo esa, y las de aquí siguen siendo las de antes de empezar.
        assertTrue(AjustesDelGrupo.usar(t.caza, viaja(delOtro).put("torre", mias.getBoolean("torre"))))
        assertTrue(registro(), "Desde el teléfono que lleva el grupo: «Subir la Torre sin Fin (gratis)»" in registro())
        AjustesDelGrupo.revisar(t.caza); assertFalse("el grupo sigue en los dos", viaja(AjustesDelGrupo.leer(t.caza)).similar(mias))
        // Ahora lo lleva este (o dejó de ir en dos teléfonos): la caza lo ve al armar el grupo.
        t.repartir(OtroTelefono.LLEVA); t.caza.llamar("aplicarGrupo")
        assertTrue(viaja(AjustesDelGrupo.leer(t.caza)).similar(mias)); assertNull(Preferencias.ajustesPropios(t.caza))
        assertTrue(registro(), "vuelven las opciones de este teléfono" in registro())
    }

    @Test fun `mientras las pone el otro no se tocan aqui, y si no aparece lo que se elija pasa a ser lo suyo`() {
        val t = Telefono(OtroTelefono.SE_UNE)
        assertNull(AjustesDelGrupo.alTocarlas(t.caza))
        AjustesDelGrupo.usar(t.caza, alReves(AjustesDelGrupo.leer(t.caza)))
        MandoEntreTelefonos.ver(MandoEntreTelefonos.Alla.NADA, puestas = true)
        assertTrue(AjustesDelGrupo.alTocarlas(t.caza)!!.contains("cámbialas ahí")); assertNotNull(Preferencias.ajustesPropios(t.caza))
        // Llevan un rato sin encontrarse: aquí se pueden cambiar.
        MandoEntreTelefonos.ver(MandoEntreTelefonos.Alla.NADA, puestas = false)
        assertNull(AjustesDelGrupo.alTocarlas(t.caza)); assertNull(Preferencias.ajustesPropios(t.caza))
        LoQueHaceLaApp.cambiar(t.caza, "pase", true)
        t.repartir(OtroTelefono.NO); t.caza.llamar("aplicarGrupo"); assertTrue(Preferencias.paseActivo(t.caza))
    }
}
