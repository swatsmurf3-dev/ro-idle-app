package roidle.caza

import roidle.nucleo.Evento

/**
 * Lo que la caza le pide al lado donde corre (v1.309, fase 11.1 del plan): en el celular, el servicio de Android (`ServicioCaza`, en la
 * app); en el servidor, el programa sin pantalla (fase 11.2). La caza decide qué y cuándo; el lado, cómo se ve y cómo se mantiene viva.
 */
interface LadoDeLaCaza {
    /**
     * El aviso fijo mientras caza, con [texto] («2 cuentas · Cazando en …»). En el celular, la notificación del servicio en primer plano;
     * false si Android no dejó ponerla (al reiniciarse sola en segundo plano, por ejemplo).
     */
    fun enCurso(texto: String): Boolean

    /** Un aviso aparte (la muerte, el peso, una misión…). Uno nuevo con el mismo [id] reemplaza al anterior. */
    fun avisar(id: Int, titulo: String, texto: String)

    /** Mantenerse despierto mientras caza ([si]) o dejar de hacerlo: en el celular, el wake lock; en el servidor, nada. */
    fun despierto(si: Boolean)

    /** La caza se detuvo del todo: en el celular, el servicio quita su aviso fijo y se cierra. */
    fun termino()

    /** Cada minuto, con [tranquilo] si es un buen momento para reiniciarse: en el celular, la actualización de la app. */
    fun alReloj(tranquilo: Boolean)

    /**
     * Lo que el juego dijo de una cuenta ([quien]): el lado lo anota (en el celular, en Ajustes › Seguridad) y dice el aviso, título y
     * texto. Null: ya se avisó lo mismo hace poco.
     */
    fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String): Pair<String, String>?
}
