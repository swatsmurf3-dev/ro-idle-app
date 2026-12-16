package roidle.nucleo

import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Los arreglos de la revisión de la v1.211 que pasan por la sesión. */
class RevisionV211Test {
    private val datos = DatosDelJuego.delRecurso()
    private val red = RedFalsa()
    private val eventos = ArrayList<Evento>()
    private var reloj = 5_000_000L
    private val sesion = Sesion(red, TablaDeTamanos.delRecurso()) { eventos += it }

    @After fun limpiar() { CoordinadorDeGrupo.entrada = null }

    private fun llega(vararg b: ByteArray) = sesion.alRecibir(red.ultima, b.fold(ByteArray(0)) { a, x -> a + x })
    private fun lineas() = eventos.filterIsInstance<Evento.Linea>().map { it.texto }
    private fun enviados(id: Int) = red.enviados.map { it.second }.filter { it.size >= 2 && Lector(it).u16() == id }

    private fun cazandoCon(nombre: String) {
        val aid = 2000201L; val gid = 150201L
        sesion.iniciar(Cuenta("cuenta", "secreta", ""), ConfigServidor(), reloj)
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.loginAceptado3(aid, 99, 1, "127.0.0.1", 6121))
        sesion.alAbrir(red.ultima)
        llega(Escritor(4).u32(aid).bytes(), ServidorFalso.cabeceraDePersonajes(), ServidorFalso.paginas(1))
        llega(ServidorFalso.listaDePersonajes(ServidorFalso.bloquePersonaje(gid, 0, nombre, 10, 0, "izlude_in")), ServidorFalso.estadoDelPin(0, aid))
        llega(ServidorFalso.mapaAsignado(gid, "izlude_in", "127.0.0.1", 5121))
        sesion.alAbrir(red.ultima)
        llega(ServidorFalso.entradaAceptada3())
        assertEquals(Paso.CAZANDO, sesion.paso)
    }

    @Test fun `durante la visita al Mestre un viaje de la pantalla no la deshace`() {
        cazandoCon("ClaseA")
        val esp = datos.clases.getValue("Swordman")
        val no = sesion.iniciarCambioDeClase(PasoDeClase.IrAlMestre(esp, "Espadachim", esp.troca?.mestre, "Mestre dos Espadachins", "izlude_in", null),
            PlanDeClase.otras("Novice", "Swordman", datos.clases))
        assertEquals(null, no)
        fun pideCanalesDe(mapa: String) = enviados(Id.CZ_RAGIDLE_PEDIR_MONSTROS).count { String(it, 2, 16, Charsets.ISO_8859_1).trimEnd('\u0000') == "$mapa@c" }
        sesion.viajarYCazar("pay_fild04")
        assertEquals(0, pideCanalesDe("pay_fild04"), "no pide los canales de otro mapa")
        assertTrue(lineas().any { "No viajo a pay_fild04" in it && "Maestro" in it }, lineas().toString())
        // Terminada la visita, el viaje sí sale.
        sesion.claseActiva?.interrumpir()
        sesion.viajarYCazar("pay_fild04")
        assertEquals(1, pideCanalesDe("pay_fild04"))
    }
}
