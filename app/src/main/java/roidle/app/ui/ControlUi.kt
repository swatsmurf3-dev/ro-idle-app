package roidle.app.ui

/**
 * Lo que las pantallas le piden a la app (v1.201; v1.204: las actualizaciones). Las órdenes devuelven el aviso corto que se muestra (null = ninguno). La app lo
 * implementa con el servicio de caza ([roidle.app.ControladorUi]); las capturas de verificación, con los datos de ejemplo.
 */
interface ControlUi {
    /** Lo que se ve ahora (en la app, un estado de Compose que se actualiza solo). */
    val vista: VistaApp

    // ── Consultas ─────────────────────────────────────────────────────────────────────────────
    /** El ranking de mapas para [clave] (o el grupo) con [meta]; puede volver «calculando» y llegar después. */
    fun mapas(clave: String?, meta: MetaMapa): VistaMapas
    /** Dónde cazan ahora [clave] (o el grupo), arriba de Mapas (v1.253); null si no está cazando. */
    fun ahoraMapa(clave: String?): AhoraMapa? = null
    fun buscarObjetos(texto: String): List<ObjetoBuscable>
    fun faltantes(): List<Faltante>
    fun objeto(id: Int, clave: String?): VistaObjeto
    fun builds(clave: String): List<OpcionBuild>
    fun datosDeConexion(): DatosDeConexion

    // ── Órdenes ───────────────────────────────────────────────────────────────────────────────
    fun pausarTodo(pausar: Boolean): String?
    fun resolverAviso(clave: String, accion: AccionAviso): String?
    /** Un intento de refino a mano de [fila]; [listo] llega cuando la forja contesta. */
    fun intentarRefino(clave: String, fila: FilaEquipo, listo: (ResultadoRefino) -> Unit): String?
    fun cambiarLimite(clave: String, fila: FilaEquipo, limite: Int)
    fun comprarYPoner(clave: String, fila: FilaEquipo): String?
    fun comprar(clave: String, fila: FilaEquipo): String?
    fun irACazar(clave: String?, mapa: FilaMapa): String?
    /** «Fijar aquí» (v1.253): van a [mapa] y se quedan ahí hasta soltarlo; el autopiloto no los mueve. */
    fun fijarMapa(clave: String?, mapa: FilaMapa): String? = null
    /** Suelta el mapa fijado (v1.253): el autopiloto vuelve a elegir. */
    fun soltarMapa(): String? = null
    fun cazarObjeto(clave: String?, objeto: ObjetoBuscable, mapa: FilaObjetoMapa): String?
    fun entregarMision(clave: String, mision: MisionVista): String?
    fun elegirBuild(clave: String, id: String?): String?

    fun todoAutomatico(encender: Boolean): String?
    fun parteAutomatica(clave: String, encender: Boolean): String?
    /** La opción [opcion] de la fila [fila] del interruptor [clave] ([ParteAutomatica.opciones]; v1.223). */
    fun opcionAutomatica(clave: String, fila: Int, opcion: Int): String? = null
    /** El modo del mapa, las pociones y las habilidades (0 Apagado · 1 Me pregunta · 2 Automático). */
    fun modoAutopiloto(modo: Int): String?
    /** «Hazlo» en una propuesta del autopiloto ([PropuestaVista.clave]; v1.254). */
    fun hacerPropuesta(clave: String): String? = null
    /** «Ahora no»: no la vuelve a proponer en 1 h (v1.254). */
    fun posponerPropuesta(clave: String): String? = null

    // ── Actualizaciones (v1.204) ──────────────────────────────────────────────────────────────
    /** «Actualizar sola»: bajar e instalar cada versión nueva apenas sale. */
    fun actualizarSola(encender: Boolean): String?
    fun buscarActualizacion(): String?
    /** Bajar e instalar la versión nueva que ya se vio. */
    fun instalarActualizacion(): String?
    /** Poner o cambiar la llave de GitHub (un diálogo). */
    fun llaveDeGitHub(): String?

    /** El borrador del bot del juego de [clave] (lo que se ve en Bot › Bot del juego). */
    fun editarBotJuego(clave: String, cambio: CambioBot): String?
    fun guardarBotJuego(clave: String): String?
    fun deshacerBotJuego(clave: String): String?
    fun volverAConfigOriginal(clave: String): String?

    /** El resumen para pegar en un chat (Registro › Copiar). */
    fun copiarRegistro(): String?

    fun conectar(usuario: String, contrasena: String, personaje: String): String?

    // ── Crear cuenta y personaje, en la pantalla de inicio (v1.252) ───────────────────────────
    /** Cómo va «Crear personaje» (en la app, un estado de Compose). */
    val creacion: CreacionVista get() = CreacionVista()
    /** Null si [nombre] sirve para un personaje; si no, por qué (las reglas y los textos del juego). */
    fun revisarNombre(nombre: String): String? = null
    /** Entra a la cuenta [usuario] solo para crear [nuevo] y sale; cómo va llega en [creacion]. */
    fun crearPersonaje(usuario: String, contrasena: String, nuevo: NuevoPersonajeVista): String? = null
    /** Deja «Crear personaje» como al principio (o lo corta si está creando). */
    fun olvidarCreacion() {}
    /** La página oficial del juego para crear una cuenta, dentro de la app. */
    fun crearCuenta(): String? = null
    fun conectarConLiderEnNavegador(): String?
    fun desconectar(): String?
    fun jugarAMano(clave: String): String?
    fun volverAlAutomatico(ranura: Int?): String?
    fun agregarCuenta(): String?
    fun cargarPerfil(id: String): String?
    fun canjearCupon(codigo: String): String?
    /** Lo de antes que todavía no tiene diseño (grupo, ajustes finos, diagnóstico): su panel, dentro de una hoja. */
    @androidx.compose.runtime.Composable
    fun PanelAvanzado(a: Avanzado)
}
