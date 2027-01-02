package roidle.app.ui

/**
 * Lo que las pantallas le piden a la app (v1.201; v1.204: las actualizaciones). Las órdenes devuelven el aviso corto que se muestra (null = ninguno). La app lo
 * implementa con el servicio de caza ([roidle.app.ControladorUi]); las capturas de verificación, con los datos de ejemplo.
 */
interface ControlUi {
    /** Lo que se ve ahora (en la app, un estado de Compose que se actualiza solo). */
    val vista: VistaApp
    /** Lo que contestó el otro teléfono a algo que se tocó en la ficha de uno de los suyos (v1.386): llega después de tocar y se muestra entonces. */
    val avisoTardio: AvisoTardio? get() = null

    // ── Consultas ─────────────────────────────────────────────────────────────────────────────
    /** El ranking de mapas para [clave] (o el grupo) con [meta]; puede volver «calculando» y llegar después. */
    fun mapas(clave: String?, meta: MetaMapa): VistaMapas
    /** Dónde cazan ahora [clave] (o el grupo), arriba de Mapas (v1.257); null si no está cazando. */
    fun ahoraMapa(clave: String?): AhoraMapa? = null
    fun buscarObjetos(texto: String): List<ObjetoBuscable>
    fun faltantes(): List<Faltante>
    fun objeto(id: Int, clave: String?): VistaObjeto
    fun builds(clave: String): List<OpcionBuild>
    /**
     * «Builds que van juntas» del grupo [grupo] (1 a 3; v1.295): la build de cada cuenta para que se complementen en todos los mapas. Puede
     * volver «calculando» y llegar después. Null si el grupo no tiene 2 cuentas o más.
     */
    fun buildsQueVanJuntas(grupo: Int): VistaBuildsJuntas? = null
    /**
     * Cómo va cada build de [clave] con las que siguen las demás de su grupo (v1.296), para ordenar «Elegir build». Puede volver
     * «calculando» y llegar después. Null si juega sola o no se sabe su clase.
     */
    fun buildsConSuGrupo(clave: String): VistaConSuGrupo? = null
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
    /** «Fijar aquí» (v1.257): van a [mapa] y se quedan ahí hasta soltarlo; el autopiloto no los mueve. */
    fun fijarMapa(clave: String?, mapa: FilaMapa): String? = null
    /** Suelta el mapa fijado (v1.257): el autopiloto vuelve a elegir. */
    fun soltarMapa(): String? = null
    /** Suelta el mapa fijado de [clave] (v1.269: el de una cuenta que juega sola; si no, el del grupo que lleva el autopiloto). */
    fun soltarMapa(clave: String?): String? = soltarMapa()
    fun cazarObjeto(clave: String?, objeto: ObjetoBuscable, mapa: FilaObjetoMapa): String?
    fun entregarMision(clave: String, mision: MisionVista): String?

    // ── Cuentas y grupos (v1.292) ─────────────────────────────────────────────────────────────
    /** La cuenta del lugar [lugar] va en el grupo [grupo] (1 a 3), sola ([TusGruposVista.SOLA]) o no se conecta ([TusGruposVista.APAGADA]). */
    fun grupoDeCuenta(lugar: Int, grupo: Int): String? = null
    /** La cuenta del lugar [lugar] lleva su grupo: elige el mapa, lo arma en el juego e invita a las demás. */
    fun liderDeGrupo(lugar: Int): String? = null
    /** El nombre del grupo [numero] (vacío = el de su líder). */
    fun nombreDeGrupo(numero: Int, nombre: String): String? = null
    /** Las reglas del grupo [numero]: 0 EXP en partes iguales · 1 botín en bolsa común. */
    fun reglaDeGrupo(numero: Int, regla: Int, si: Boolean): String? = null
    /**
     * Crea un grupo ([numero] null: el próximo libre) o cambia el [numero] con lo que dejaste en su hoja (v1.301): nombre, cuentas, líder y
     * reglas, todo de una vez.
     */
    fun guardarGrupo(numero: Int?, g: GrupoEditado): String? = null
    /**
     * «Unirme con un código» (v1.385): las cuentas de los lugares [cuentas] entran al grupo del otro teléfono, el de [codigo] («Los Pibes#482913»), y siguen a
     * su líder.
     */
    fun unirseConCodigo(codigo: String, cuentas: Set<Int>): String? = null
    /** El código de un grupo que haya en lo copiado (v1.385); null si no hay ninguno. */
    fun codigoCopiado(): String? = null
    /** Quita el grupo [numero] (v1.301): sus cuentas juegan solas. */
    fun quitarGrupo(numero: Int): String? = null
    /** «Solo apoyo» de la cuenta del lugar [lugar] (la que sigue al líder): usa habilidades de apoyo y se queda atrás. */
    fun soloApoyo(lugar: Int, si: Boolean): String? = null
    /** A quién sigue [clave] cuando solo apoya (v1.392): una de las opciones de su ficha ([SigueVista.opciones]). */
    fun aQuienSigue(clave: String, eleccion: String): String? = null
    /** Cambia el usuario, la contraseña o el personaje de la cuenta del lugar [lugar] (un diálogo). */
    fun cambiarCuenta(lugar: Int): String? = null
    /** Quita la cuenta del lugar [lugar] de la app (pregunta antes). */
    fun quitarCuenta(lugar: Int): String? = null

    /** «Ir»: la cuenta que juega sola va ya al mapa que le conviene. */
    fun irAlMapaPropuesto(clave: String): String? = null
    /** Pausa o reanuda el piloto de misiones de [clave]. */
    fun pausarPiloto(clave: String, pausar: Boolean): String? = null
    /** Pone ([hacer]) o quita [mision] del piloto de misiones de [clave] («historia»: su Historia). */
    fun misionEnPiloto(clave: String, mision: MisionVista, hacer: Boolean): String? = null
    /** La build [id] para [clave] (null = no seguir ninguna). Desde la v1.385 también con el lugar de una cuenta sin conectar: «l3». */
    fun elegirBuild(clave: String, id: String?): String?
    /** Ajustes › Guía de builds (v1.385): la build que sigue cada una de tus cuentas, conectada o no, en el orden de Cuentas y grupos. */
    fun quienesSiguenBuild(): List<QuienSigueBuild> = emptyList()
    /** Todas las builds, las hechas para él y las oficiales por separado; null mientras se leen los datos del juego. */
    fun guia(): GuiaVista? = null
    /** La build [id] entera; [renacida]: su parte de después de renacer (null: la suya, si empieza ahí). */
    fun fichaDeBuild(id: String, renacida: Boolean?): FichaDeBuild? = null
    /** «Usar estas builds» (v1.295): cada cuenta del grupo [grupo] sigue la que le sugiere «Builds que van juntas». */
    fun usarBuildsQueVanJuntas(grupo: Int): String? = null

    fun todoAutomatico(encender: Boolean): String?
    fun parteAutomatica(clave: String, encender: Boolean): String?
    /** La opción [opcion] de la fila [fila] del interruptor [clave] ([ParteAutomatica.opciones]; v1.223). */
    fun opcionAutomatica(clave: String, fila: Int, opcion: Int): String? = null
    /** El número del interruptor [clave] ([ParteAutomatica.numero]; v1.383): se guarda mientras lo cambias. */
    fun numeroAutomatico(clave: String, valor: Int) {}
    /** Desde la ficha de [clave] (v1.281): un interruptor de lo que hace solo ([parte]) encendido ([hacer]) o apagado solo para él. */
    fun haceSoloDe(clave: String, parte: String, hacer: Boolean): String? = null
    /** El modo del mapa, las pociones y las habilidades (0 Apagado · 1 Me pregunta · 2 Automático). */
    fun modoAutopiloto(modo: Int): String?
    /** «Cómo caza el grupo» (v1.375): 0 en grupo · 1 «Farmear por mi cuenta», para todo lo que caza. */
    fun comoCazaElGrupo(opcion: Int): String? = null
    /** «Hazlo» en una propuesta del autopiloto ([PropuestaVista.clave]; v1.258). */
    fun hacerPropuesta(clave: String): String? = null
    /** «Ahora no»: no la vuelve a proponer en 1 h (v1.258). */
    fun posponerPropuesta(clave: String): String? = null

    // ── Actualizaciones (v1.204) ──────────────────────────────────────────────────────────────
    /** «Actualizar sola»: bajar e instalar cada versión nueva apenas sale. */
    fun actualizarSola(encender: Boolean): String?
    fun buscarActualizacion(): String?
    /** Bajar e instalar la versión nueva que ya se vio. */
    fun instalarActualizacion(): String?
    /** Poner o cambiar la llave de GitHub (un diálogo). */
    fun llaveDeGitHub(): String?

    // ── Hallazgos (v1.369) ────────────────────────────────────────────────────────────────────
    /** Ya viste los hallazgos (al abrir su lista): dejan de salir como nuevos. */
    fun hallazgosVistos() {}

    // ── Seguridad (v1.267) ────────────────────────────────────────────────────────────────────
    /** Borra la lista de lo que el juego dijo de tus cuentas (ya la viste). */
    fun borrarAlertas(): String? = null

    /** El borrador del bot del juego de [clave] (lo que se ve en su ficha › Bot del juego). */
    fun editarBotJuego(clave: String, cambio: CambioBot): String?
    fun guardarBotJuego(clave: String): String?
    fun deshacerBotJuego(clave: String): String?
    fun volverAConfigOriginal(clave: String): String?

    /** El resumen para pegar en un chat («Copiar informe» en Actividad, Ajustes y la ficha). */
    fun copiarRegistro(): String?

    fun conectar(usuario: String, contrasena: String, personaje: String): String?

    // ── Cambiar una cuenta por otra (v1.393) ────────────────────────────────────────────────────
    /**
     * La cuenta [entra] (su usuario: una sin usar, [VistaApp.sinUsar], u otra de la app que juega en otro lado) toma el lugar de [sale]
     * ([CuentaEnGruposVista.id]) en tus grupos. La que sale queda guardada sin usar o, si las dos están en la app, donde estaba la otra.
     */
    fun cambiarPorOtra(sale: String, entra: String): String? = null
    /** Escribir (o pegar) la cuenta que va en lugar de [sale]. */
    fun escribirOtra(sale: String): String? = null
    /** Pone en la app una de las sin usar, en el primer lugar libre. */
    fun usarGuardada(usuario: String): String? = null
    /** Borra del teléfono una de las que guardaste al sacarlas (pregunta antes). */
    fun borrarGuardada(usuario: String): String? = null

    // ── Crear cuenta y personaje (v1.256; paso a paso, v1.393) ───────────────────────────
    /** Cómo va «Crear personaje» (en la app, un estado de Compose). */
    val creacion: CreacionVista get() = CreacionVista()
    /** Un nombre de personaje inventado (v1.393), con las reglas del juego. */
    fun inventarNombre(): String = roidle.nucleo.CuentasNuevas.nombreDePersonaje(roidle.nucleo.AzarSeguro.random)
    /** Null si [nombre] sirve para un personaje; si no, por qué (las reglas y los textos del juego). */
    fun revisarNombre(nombre: String): String? = null
    /** Entra a la cuenta [usuario] solo para crear [nuevo] y sale; cómo va llega en [creacion]. */
    fun crearPersonaje(usuario: String, contrasena: String, nuevo: NuevoPersonajeVista): String? = null
    /** Deja «Crear personaje» como al principio (o lo corta si está creando). */
    fun olvidarCreacion() {}

    // ── Crear cuenta con datos inventados (v1.259) ─────────────────────────────────────────────
    /** La cuenta de «Crear cuenta» (null = ninguna: al abrirla, se inventa una). */
    val cuentaNueva: CuentaNuevaVista? get() = null
    /** Las que la app ya creó en el juego, con sus datos; la más nueva primero. */
    val cuentasCreadas: List<CuentaCreadaVista> get() = emptyList()
    /** Datos nuevos, inventados (el nombre de la persona va con el sexo del personaje); quedan guardados en el teléfono. */
    fun generarCuenta(femenino: Boolean): String? = null
    /** Lo que cambias a mano en los datos de la cuenta (se guarda al momento). */
    fun cambiarCuentaNueva(c: CuentaNuevaVista) {}
    /** Null si la página del juego la aceptaría; si no, por qué (con el texto de la página). */
    fun revisarCuentaNueva(c: CuentaNuevaVista): String? = null
    /** Abre la página oficial del juego con los datos ya escritos; al crearse, la app crea el personaje y la pone en uso sola. */
    fun crearCuenta(): String? = null
    /** Crea (o vuelve a intentar) el personaje de la cuenta [id], ya creada; con [otroNombre], le inventa otro antes. */
    fun crearPersonajeDeCuentaNueva(id: Long, otroNombre: Boolean = false): String? = null
    /** Corta la creación del personaje en curso (v1.260): la cuenta queda en la lista, para crearlo después. */
    fun cancelarCreacionDeCuentaNueva() {}
    /** Cierra lo terminado de «Crear cuenta» (la cuenta queda en la lista; el borrador, guardado). */
    fun cerrarCuentaNueva() {}
    /** Copia todos los datos de la cuenta creada [id] (para guardarlos donde quieras). */
    fun copiarCuentaCreada(id: Long): String? = null

    // ── Copiar y pegar las cuentas (v1.261) ──────────────────────────────────────────────────────
    /** Copia [texto] (un dato) y devuelve [aviso]; [sensible]: lleva una contraseña (el portapapeles no la muestra). */
    fun copiarDato(texto: String, aviso: String, sensible: Boolean = false): String? = aviso
    /** Copia todas las cuentas que conoce la app, ordenadas: [tabla] para una hoja de cálculo; si no, la lista para las notas. */
    fun copiarCuentas(tabla: Boolean): String? = null
    /** Cuántas cuentas conoce la app y cuáles («6 cuentas: 3 en la app y 3 sin usar»); "" = ninguna. */
    fun resumenDeCuentas(): String = ""
    /** Las que copia [copiarCuentas], cada una por su personaje (v1.377); las que no están en la app dicen dónde están. */
    fun cuentasParaCopiar(): List<QuienVista> = emptyList()
    /** Quién es la cuenta [usuario] con [personaje] (su nombre, el número de su espacio o vacío = el primero), con su clase y su nivel si ya entró (v1.377). */
    fun quienEs(usuario: String, personaje: String): QuienVista = QuienVista(personaje.trim().takeIf { it.isNotEmpty() && it.toIntOrNull() == null } ?: usuario)
    /** Las cuentas que hay en lo copiado (en el portapapeles), para ponerlas en los campos; vacía si no hay ninguna. */
    fun cuentasCopiadas(): List<CredencialVista> = emptyList()
    /** Las cuentas que hay en [texto] (lo que pegaste en un campo). */
    fun leerCuentas(texto: String): List<CredencialVista> = emptyList()
    /** El usuario, la contraseña y el personaje guardados de [clave] («p», «a0»…), para verlos y copiarlos en Cuentas. */
    fun credencialesDe(clave: String): CredencialVista? = null
    /** Abre la pantalla para vincular una tablet por Depuración inalámbrica ADB. */
    fun abrirRoTablet(): String? = null
    fun conectarConLiderEnNavegador(): String?
    fun desconectar(): String?
    fun jugarAMano(clave: String): String?
    /** «Ver en vivo» (v1.348): abre el juego para mirar a [clave] mientras la app lo sigue llevando. */
    fun verEnVivo(clave: String): String? = null
    fun volverAlAutomatico(ranura: Int?): String?
    fun agregarCuenta(): String?
    fun cargarPerfil(id: String): String?
    fun canjearCupon(codigo: String): String?
    /** Lo de antes que todavía no tiene diseño (grupo, ajustes finos, diagnóstico): su panel, dentro de una hoja. */
    @androidx.compose.runtime.Composable
    fun PanelAvanzado(a: Avanzado)
}
