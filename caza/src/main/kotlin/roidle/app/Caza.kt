package roidle.app

import roidle.caza.Almacenes
import roidle.caza.Guardado
import roidle.caza.LadoDeLaCaza
import roidle.caza.RedOkHttp
import roidle.nucleo.ConfigDelJuego
import roidle.nucleo.ConfigServidor
import roidle.nucleo.EditarConfig
import roidle.nucleo.EnVivo
import roidle.nucleo.Evento
import roidle.nucleo.Mirada
import roidle.nucleo.Paso
import roidle.nucleo.Sesion
import roidle.nucleo.SubidaDeTorre
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.VersionDelCliente
import roidle.nucleo.VigilanciaAtaque
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * La caza (v1.309, fase 11.1 del plan): mantiene la conexión de tus cuentas con el juego y lleva el autopiloto, las misiones, la tienda y
 * el refino. Un solo hilo maneja las sesiones: red, reloj y órdenes.
 *
 * No usa Android: lo guardado va por [almacenes] (también se la puede pasar como [Almacenes]) y lo que se ve fuera de la app (el aviso
 * fijo, los avisos, mantenerse despierto, cerrarse) por [lado]. En el celular el lado es el servicio de Android ([ServicioCaza]); en el
 * servidor, el programa sin pantalla. Hasta la v1.308 todo esto era el servicio.
 */
class Caza(private val almacenes: Almacenes, private val lado: LadoDeLaCaza) : Almacenes by almacenes {
    @Volatile private var hilo: ScheduledExecutorService? = null
    private var sesion: Sesion? = null
    private var red: RedOkHttp? = null
    private var casillas: CasillasDelJuego? = null
    // La segunda cuenta del grupo (acompañante): su propia conexión, en el mismo hilo.
    /** Una cuenta acompañante corriendo: su sesión, su conexión y lo que el servicio recuerda de ella. */
    private class Companero(val a: Acompanante, val sesion: Sesion, val red: RedOkHttp, val cuenta: roidle.nucleo.Cuenta) {
        /** Su prueba de cambio de clase (id) mientras la hace: el grupo no lo mueve. */
        @Volatile var pruebaDeClase: String? = null
        var pilotoClase: roidle.nucleo.PilotoDeMisiones? = null
        var pruebaUltimo = 0L
        var pruebaAccion = ""
        var pruebaAccionEn = 0L
        var esperaClaseDesde = 0L
        /** Su prueba solo esperaba (un NPC, que el servidor la marque lista, un rechazo…): vuelve con el grupo hasta esta hora. */
        var pruebaPausadaHasta = 0L
        /** La prueba de la que ya se avisó (un aviso por prueba). */
        var pruebaAvisada = ""
        /** Rechazos del servidor a sus acciones de misión (id → cuántos y el último): no insistir con lo que no deja. */
        val rechazosMision = HashMap<String, Pair<Int, Long>>()
        /** Los monstruos que ignora en su prueba (todos menos los de la prueba): su config de prueba los conserva. */
        var ignorarPrueba: List<Int>? = null
        /** Para qué se armó su config: «solo» (su prueba, sin el grupo), «grupo» (su prueba con el grupo) o «» (lo normal). */
        var modoConfigPrueba = ""
        /** Su prueba de clase la caza el grupo junto, como sus cursos del Eden (el id de la prueba); null = la hace solo o no tiene. */
        var pruebaEnGrupo: String? = null
        /** La prueba en la que el grupo no le sumó (20 min sin avance): esa la hace solo. */
        var pruebaSinAyuda: String? = null
        /** Lo que llevaba su prueba (suma de los objetivos), el tiempo cazándola con el grupo sin que suba y la última revisión ahí. */
        var progresoPrueba = -1L
        var pruebaSinAvanceMs = 0L
        var pruebaUltimaRevision = 0L
        /** El tiempo con el grupo «cazando» su prueba sin que le toque el turno en el piloto de la principal. */
        var pruebaSinTurnoMs = 0L
        /** La prueba que le toca (aunque ahora esté en pausa o esperando): mientras haya una, no acepta cursos del Eden nuevos. */
        var pruebaPendiente: String? = null
        /** Sus muertes en su prueba de clase (hora de cada una): a las 3 en una hora, la deja un rato. */
        val muertesPrueba = ArrayList<Long>()
        /** Cazando aparte (v1.200): sus muertes por mapa (la última hora) y los mapas que deja hasta cuándo (dos muertes en una hora: 6 h). */
        val muertesAparte = HashMap<String, ArrayList<Long>>()
        val mapasVetados = HashMap<String, Long>()
        /** Ya avisó que no encontró un mapa seguro para subir (en este nivel). */
        var avisoSinMapaParaSubir = 0
        /** La última vez que se le vio en el mapa (CAZANDO): un salto de servidor de unos segundos no lo saca del grupo. */
        var vistoCazandoEn = 0L
        /**
         * El mapa del líder cuando no le abre (su nivel no alcanza): mientras tanto caza por su cuenta, como en su prueba de clase sola,
         * y vuelve con el grupo cuando el líder vuelve a un mapa que le abra. Antes intentaba seguirlo y se quedaba parado.
         */
        @Volatile var mapaCerrado: String? = null
        /** El último mapa de caza donde estuvo (para volver a cazar ahí si el del líder no le abre). */
        var ultimoMapaDeCaza: String? = null
        /** El mapa cerrado del que ya se avisó (un aviso por mapa). */
        var avisoCerrado = ""
        /**
         * Apoyo puro fuera del reparto de EXP del grupo (más de 15 niveles por debajo del más alto): caza por su cuenta para subir, con
         * Curar contra no muertos si lo tiene, hasta quedar a 14 o menos (ver [roidle.nucleo.ApoyoAtrasado]). El de la línea del Acólito,
         * con el espacio de pelea de las builds de puntos (v1.244, [roidle.nucleo.VagaDePelea]).
         */
        @Volatile var atrasado = false
        /**
         * Si va muy por encima de quien lleva el grupo (renació o es nuevo) y qué hace (v1.314, [roidle.nucleo.ApoyoAtrasado.arriba]): sale a
         * cazar a su nivel ([adelantado]), se queda apoyando o, sin saberse todavía si con el grupo solo apoya, sigue con el grupo.
         */
        @Volatile var arriba = roidle.nucleo.ApoyoAtrasado.Arriba.NO
        /**
         * Caza aparte porque quedó muy por encima de quien lleva el grupo (v1.200; [roidle.nucleo.ApoyoAtrasado.adelantado]). También
         * cuenta como [atrasado] (caza por su cuenta y sale del grupo del juego).
         */
        val adelantado: Boolean get() = arriba == roidle.nucleo.ApoyoAtrasado.Arriba.SALE
        /** Era apoyo puro al quedar aparte (en las praças se le sigue tratando así aunque al cazar solo su papel cambie). v1.200. */
        @Volatile var apoyoAparte = false
        /** Dónde caza para subir, calculado para su nivel (se rehace al subir). */
        var mapaParaSubir: Pair<Int, String?>? = null
        /** Con qué atributos eligió [mapaParaSubir]: true = el espacio de pelea (v1.244; sin Curar como ataque). */
        var subeConPelea: Boolean? = null
        /** Los cursos del Eden: cuándo se revisaron y a cuál ya se le avisó que elijas el arma. */
        var edenRevisadoEn = 0L
        /** Lo que su piloto toma solo (v1.275, por su cuenta): cuándo se revisó. */
        var planRevisadoEn = 0L
        var edenAviso = ""
        /** La última acción del Eden (entregar o aceptar, con el curso) y cuándo: no se repite mientras la lista no se actualiza. */
        var edenAccion = ""
        var edenAccionEn = 0L
        /**
         * Su piloto de misiones (v1.264, [Acompanante.piloto]): lo que se le puso igual que a la principal (sale cuando ella lo deja), cuándo
         * se revisó, cada acción (aceptar, entregar, una escena…) con cuándo se mandó (no se repite mientras la lista no vuelve con el cambio),
         * las escenas pedidas (a la tercera se dan por vistas) y los avisos ya dados (uno por misión).
         */
        val espejadas = HashSet<String>()
        var misionesRevisadasEn = 0L
        val accionesMision = HashMap<String, Long>()
        val intentosEscena = HashMap<String, Int>()
        val avisosMision = HashSet<String>()
        var ultimoSeguir = 0L
        var destinoSeguido = ""
        /** Intentos seguidos de llegar con el líder al mismo lugar sin lograrlo. */
        var intentosSeguir = 0
        /** La última recogida pedida (firma) y cuántas veces seguidas: a la tercera igual, se deja de insistir. */
        var firmaRecogida = 0
        var vecesRecogida = 0
        var ultimaConfig = 0L
        /** Cuándo se le mandó por última vez su «No grupo» (v1.223, [ponerModoNoGrupo]). */
        var ultimoModoNoGrupo = 0L
        /** El «No grupo» que se le pide y cuántas veces seguidas sin que el servidor lo conserve (a la tercera, no se insiste). */
        var modoNoGrupoPedido = ""
        var vecesModoNoGrupo = 0
        var restaurarRol = false
        @Volatile var configurarPronto = false
        var ultimoTexto = ""
        var ultimaFalta = ""
        var firmaArma = ""
        var ultimoEncender = 0L
        var firmaConfigEnviada = 0
        /** Cuándo se le cambiaron por última vez solo los ataques (v1.194: como mucho cada 15 min). */
        var ultimoCambioAtaques = 0L
        var vecesMismaConfig = 0
        var ultimoEnvioConfig = 0L
        var claveAtaquePase = ""
        /** Lo que caza en su zona (v1.228; [FarmeoDeEquipo.filtroDe]): al cambiar, su config se arma enseguida. */
        var claveZona = ""
        var desdeAtaquePase = 0L
        var impactosPase = -1L
        var ensayoAtaquePase = false
        var recuperacionesPase = 0
        val vigilanciaAtaque = VigilanciaAtaque()
        var contextoEnsayo = ""
        var ensayoNormalHasta = 0L
        var ensayoNormalUsado = false
        /** Para volver a mandar su preferencia (adelantarse / mantener distancia) si cambia el grupo. */
        var firmaPreferencia = ""
        val municion = EstadoMunicion()
        var ultimaRecogida = 0L
        var ultimaTiendaPropia = 0L
        var avisoRecogida = 0L
        // ── Por su cuenta (v1.269, [Acompanante.independiente]) ──
        /** Su mapa propio: cuándo y con qué nivel se eligió por última vez, y si hay un cálculo en marcha (fuera del hilo de las sesiones). */
        var mapaPropioEn = 0L
        var mapaPropioNivel = 0
        @Volatile var calculandoMapa = false
        /**
         * La última vez que cambió de mapa (sola o con «Ir»): la elección no la vuelve a mover antes de 30 min (10, si el otro rinde mucho más; v1.357,
         * [roidle.nucleo.EleccionDeMapa.espera]), salvo urgencia. [cambioAMano]: la mandaste tú, y ahí son siempre los 30.
         */
        @Volatile var cambioPropioEn = 0L
        @Volatile var cambioAMano = false
        /** Desde cuándo puede ir sola al mapa que le conviene ([Acompanante.mapaPropuesto]). */
        var cambiaDesde = 0L
        /** El mapa adonde tiene que ir en cuanto esté libre (lo decidió su elección de mapa o lo pediste), con por qué. */
        var moverA: Pair<String, String>? = null
        /** El mapa que eligió por la EXP (con un bono de EXP para aprovechar): ahí usa sus objetos de EXP ([mapaParaLaExp]). */
        @Volatile var mapaPorExp: String? = null
        /** El mapa adonde va o donde caza por su cuenta (lo elegido): los demás de tus personajes lo cuentan como ocupado. */
        @Volatile var destinoPropio: String? = null
        /** Los mapas de la última elección, del mejor al peor (para volver a otro tras morir dos veces en uno). */
        @Volatile var opcionesPropias: List<String> = emptyList()
        /** El mapa adonde la mandó su piloto de misiones (mientras caza lo de una misión, su mapa propio espera; la pantalla lo ve en [Acompanante.mapaDeSuMision]). */
        var mapaDelPiloto: String? = null
            set(v) { field = v; a.mapaDeSuMision = v }
        /** Llevando un grupo: lo que su piloto junta ahora para una misión, y quiénes lo recogen (v1.371, [juntaDeLaMision]). */
        @Volatile var junta: roidle.nucleo.RecogidaDirigida.Junta? = null
        /** La caza de su piloto que ya se mandó (misión, objetivo y mapa) y cuándo: no se repite mientras sigue siendo la misma. */
        var cazaPiloto = ""
        var cazaPilotoEn = 0L
        /** Los monstruos que ignora cazando lo de su piloto (todos menos el de la misión) o, al terminar, los suyos de antes. */
        @Volatile var ignorarMision: List<Int>? = null
        /** Sus muertes en el mapa de una misión (hora de cada una): a las 3 en una hora, su piloto se pausa. */
        val muertesMision = ArrayList<Long>()
        /** Los cursos del Eden que la app le puso en su piloto (al volver con el grupo, salen). */
        val edenEnSuPiloto = HashSet<String>()
        /** La propuesta de mapa de la que ya se avisó (un aviso por mapa). */
        var propuestaAvisada = ""
        // ── Su equipo, sus cartas y su pase por su cuenta (v1.274, [roidle.nucleo.CazaPorSuCuenta]) ──
        /** Lo que caza por su cuenta antes que su mapa (null = nada) y cuándo y con qué nivel se eligió; si hay un cálculo en marcha. */
        @Volatile var objetivo: roidle.nucleo.CazaPorSuCuenta.Objetivo? = null
        var objetivoEn = 0L
        var objetivoNivel = 0
        @Volatile var calculandoObjetivo = false
        /** Las piezas que busca lo de ahora (v1.356): cuando una le cae a su dueño, se vuelve a elegir. */
        var piezasBuscadas: roidle.nucleo.PiezasBuscadas? = null
        /**
         * Con qué se valoraban las piezas de las que las buscan al elegir lo de ahora (v1.358, [Autopiloto.comoSeValoran]): cuando cambia (la primera
         * medida después de conectar, otro papel en su grupo), se vuelve a elegir. Null: sin «Farmear el equipo».
         */
        var valoradas: Map<String, Autopiloto.Medida>? = null
        /**
         * Las de su grupo con que se eligió lo de ahora (v1.294: llevando otro de tus grupos, lo del pase, las cartas y el equipo es de todas;
         * si cambian, se vuelve a elegir). Vacío: ella sola.
         */
        var firmaDeSuObjetivo = ""
        /** Las de su grupo que usan su Goma de Mascar buscando las piezas del grupo (v1.294: las que pegan, en minúsculas). */
        @Volatile var contadosDelGrupo = roidle.nucleo.BonoDeDrop.Contados()
        /** Los monstruos que deja hasta cuándo (sin mapa seguro para él, no compensa, no avanza o no llegó al mapa). */
        val objetivosDejados = HashMap<Int, Long>()
        /** Si cazando lo de su pase no baja lo que falta (20 min en su mapa sin avance: se deja). */
        val avanceDelPase = roidle.nucleo.CazaPorSuCuenta.Avance()
        /** El viaje a su mapa: qué objetivo, cuándo se pidió y cuántos terminaron sin llegar (a los 3, ese mapa se deja 6 h). */
        var claveObjetivo = ""
        var viajeObjetivoEn = 0L
        var viajesObjetivo = 0
        /** El último motivo anotado de por qué no caza nada de lo suyo (se anota una vez por cambio). */
        var objetivoMotivoAnotado = ""
    }
    /** Lo que se recuerda de la munición de cada personaje (para no repetir órdenes ni avisos). */
    private class EstadoMunicion {
        var ultimaRevision = 0L; var ultimaCompra = 0L; var ultimoPonerse = 0L; var ultimoPonerseId = 0; var ultimoAviso = ""
        /** Lo que gasta de verdad (la cuenta de la mochila entre revisiones). */
        val consumo = roidle.nucleo.Municion.Consumo()
        /** Cómo va su munición, en una frase (el diagnóstico la muestra). */
        @Volatile var estado = ""
        /**
         * Por qué no puede comprarla sola (v1.270: sin tienda que la venda, sin una que hiera aquí, sin zeny o sin peso); null = puede (o ya
         * va). Solo entonces la pantalla pide tu atención: antes «Se quedó sin balas» salía apenas llegaba a 0, aunque ya fuera a comprarlas.
         */
        @Volatile var bloqueo: String? = null
        /** La familia de munición de la última revisión (al cambiar de arma, lo medido no vale). */
        var familia = ""
        /** Minutos de praça para los que pidió munición la revisión de praças (0 = ninguno) y cuándo lo pidió. */
        @Volatile var paraPraca = 0L
        @Volatile var paraPracaEn = 0L
        /** El ritmo (tiros por hora) usado en la última revisión. */
        @Volatile var ritmo = 0.0
        /** Desde cuándo está sin munición adentro de una praça. */
        var sinMunicionDesde = 0L
    }
    private val municionPrincipal = EstadoMunicion()
    /** Lo mismo para la principal. */
    private var firmaPreferenciaPrincipal = ""

    /** Los miembros del grupo y la preferencia: si cambia algo, el juego pudo olvidarla (salió y volvió a entrar). */
    private fun firmaDe(g: roidle.nucleo.EstadoDeGrupo?, avanza: Boolean) =
        (g?.takeIf { it.enGrupo }?.miembros?.map { it.nombre.lowercase() }?.sorted()?.joinToString(",") ?: "") + "|" + avanza
    private val companeros = java.util.concurrent.CopyOnWriteArrayList<Companero>()
    private var ranurasExternas: Set<Int>? = null
    private var liderExterno = ""
    private var nombrePrincipal = ""
    /** La config del servidor leída al arrancar (para reconectar a quien vuelve de jugarse a mano). */
    @Volatile private var configServidor: ConfigServidor? = null
    @Volatile private var configLeidaEn = 0L
    /** Quién se juega a mano en el navegador: la app lo soltó y no lo reconecta hasta «Volver al automático». */
    @Volatile private var aMano = Preferencias.AMano("", emptySet())

    /** Si está andando (con su hilo). */
    val andando: Boolean get() = hilo != null

    /** Desconectaste: una versión nueva que instales después no vuelve a conectar sola (v1.211). */
    fun detenerPorTi() {
        Preferencias.guardarReanudar(this, 0)
        detenerTodo("Detenida por ti.")
    }

    /**
     * Cambiaste tus grupos (v1.292): si la cuenta que lleva el autopiloto ya no es la que debe, se reconecta todo; si no, se aplica ya. También si en
     * su lugar ahora hay otra cuenta (v1.393: la cambiaste por otra o la quitaste); sin ninguna que conectar, se detiene.
     */
    fun reacomodar() {
        if (hilo == null) return
        val r = Preferencias.reparto(this)
        val x = roidle.nucleo.TusGrupos.conductora(r, Credenciales.lugaresGuardados(this))
        val conLaPrincipal = ranurasExternas == null && aMano.nadie
        val otra = cuentaPrincipal.let { it != null && it != Credenciales.leer(this) }
        when {
            conLaPrincipal && x == null -> { Preferencias.guardarReanudar(this, 0); detenerTodo("Ya no hay cuentas para conectar.") }
            conLaPrincipal && (x != 0 || otra) -> reiniciar()
            else -> aplicarGrupoYa()
        }
    }

    /**
     * Conecta tus cuentas, si no está andando. [externo]: el líder que juegas en el navegador y las cuentas que la app lleva con él (null:
     * como siempre, con la que lleva el autopiloto).
     */
    fun arrancarSiNoAnda(externo: Pair<String, Set<Int>>?) {
        if (hilo != null) return
        externo?.let { (lider, ranuras) -> ranurasExternas = ranuras; liderExterno = lider }
        arrancar()
    }

    /** El lado se cierra ([motivo]: por qué, si estaba cazando). */
    fun alCerrar(motivo: String) {
        if (hilo != null) detenerTodo(motivo)
        calculoPropio.shutdownNow()
    }

    private fun arrancar() {
        val h = Executors.newSingleThreadScheduledExecutor()
        hilo = h
        instancia = this
        // El mapa fijado de la principal se guarda al cambiar (v1.274) y vuelve al conectar con ella ([recuperarMapaFijado]).
        val app = almacenes
        Autopiloto.alCambiarFijado = { Preferencias.guardarMapaFijadoPrincipal(app) }
        // La recogida dirigida (v1.372): si lo medido dice que el juego no salta el turno de quien la tiene apagada, las piezas se cuentan
        // entre todos. La recogida se apaga igual a quien no busca nada ahí (lo guardado por la v1.371, que la volvía a encender, no se lee).
        // Desde la v1.373, lo que ya se midió de cada forma de quitársela (apagada, con lo de los monstruos ignorado). Con esa versión quedaron
        // medidas las tres en el juego y ninguna le pasa a uno lo de otro: desde la v1.375 (Angel, 26-dic: «déjalo así normal») vale eso, la
        // recogida no se dirige y no se vuelve a probar. A quien la app se la había apagado se le vuelve a encender ([recogidaAcompanante],
        // [recogidaPrincipal]).
        roidle.nucleo.RecogidaDirigida.sabido = roidle.nucleo.RecogidaDirigida.MEDIDO
        roidle.nucleo.PlanDeFarmeo.saltaElTurno = roidle.nucleo.RecogidaDirigida.vaAQuienRecoge()
        // Cómo caza el grupo (v1.375), para el autopiloto desde su primer cálculo.
        Preferencias.porSuCuenta(app)
        FarmeoDeEquipo.olvidarZonas()
        fijadoMiradoDe = ""
        Registro.activo = true
        Registro.nuevaSesion()
        lado.despierto(true)

        val r = RedOkHttp(
            hilo = h,
            alAbrir = { sesion?.alAbrir(it) },
            alRecibir = { id, datos -> sesion?.alRecibir(id, datos) },
            alCerrar = { id, codigo, razon -> sesion?.alCerrar(id, codigo, razon) },
        )
        red = r

        h.execute {
            try {
                // Al arrancar se lee siempre (nada de lo de una conexión anterior).
                configLeidaEn = 0L
                val config = configReciente(r)
                // Detenida mientras leía la config del juego (hasta ~24 s sin red): no conecta nada (v1.211: antes seguía y dejaba una sesión
                // suelta, sin hilo, con la cuenta conectada).
                if (hilo !== h) return@execute
                aMano = Preferencias.aMano(this)
                // En el lugar 0 hay otra cuenta (v1.393): el mapa fijado, lo que buscaba y las misiones de la de antes no pasan a la nueva.
                if (otraEnElPrimero) {
                    otraEnElPrimero = false
                    Autopiloto.mapaFijado = null; Registro.objetoBuscado = null
                    Registro.piloto.copiarDe(roidle.nucleo.PilotoDeMisiones())
                }
                // Tus grupos (v1.292): la cuenta que lleva el autopiloto (el líder de tu primer grupo; sin grupos, la primera que se conecta) va
                // al lugar 0. Con el «líder en navegador» o una cuenta a mano, no se mueve nada.
                if (ranurasExternas == null && aMano.nadie) ponerConductoraEnSuLugar()
                roidle.nucleo.RefinoServidor.cargarTasas(Preferencias.tasasRefino(this))
                roidle.nucleo.RefinoServidor.alAnotar = { Preferencias.guardarTasasRefino(this, roidle.nucleo.RefinoServidor.tasasTexto()) }
                casillas = CasillasDelJuego(almacenes, r)
                Preferencias.cargarCodex(this)
                Preferencias.cargarAutopiloto(this)
                // Lo que el autopiloto guarda y lee de cada personaje, también sin la principal en la app (v1.278: antes solo al arrancarla, y
                // el plan de equipo de los acompañantes sin ella no veía el límite de refino que elegiste para cada pieza).
                Autopiloto.alGuardarMemoria = { Preferencias.guardarMemoria(this) }
                Autopiloto.alGuardarMedidor = { nombre, m -> Preferencias.guardarMedidor(this, nombre, m.aTexto()) }
                Autopiloto.alCargarMedidor = { nombre -> Preferencias.medidor(this, nombre) }
                Autopiloto.limiteDeRefino = { nombre, itemId -> Preferencias.limiteRefino(this, nombre, itemId) }
                Registro.alGuardarAutopiloto = { Preferencias.guardarAutopiloto(this) }
                // El piloto de misiones de cada uno junta cada objeto donde cae más (v1.200), con el botín del Codex si llegó (si no, el de la
                // wiki); también el de los acompañantes sin la principal en la app (v1.278).
                roidle.nucleo.PilotoDeMisiones.probabilidadDeDrop = { mob, item -> (Registro.datos.monstruos[mob]?.drops?.filter { it.first == item }?.maxOfOrNull { it.second } ?: 0) / 10_000.0 }
                Registro.historial.cargar(guardado("historial-combate").getString("datos",null))
                Registro.runasCaidas.cargar(guardado("historial-combate").getString("runas",null))
                Registro.progreso.cargar(guardado("historial-combate").getString("progreso",null))
                Registro.equipoDelMapa.cargar(guardado("historial-combate").getString("mapas",null))
                Registro.recienQuitadas.cargar(guardado("historial-combate").getString("quitadas",null))
                // Los hallazgos (v1.369), con el historial; de los que hay que mirar sí o sí, un aviso.
                Registro.hallazgos.cargar(guardado("historial-combate").getString("hallazgos",null))
                hallazgosGuardados = Registro.hallazgos.version
                // Las flechas que quedaron anotadas de antes de la v1.376, fuera (y así se guarda).
                Registro.sinMunicionEnHallazgos()
                Registro.alHallazgo = { h -> avisarHallazgo(h) }
                runasGuardadas = Registro.runasCaidas.version
                mapasGuardados = Registro.equipoDelMapa.version
                quitadasGuardadas = Registro.recienQuitadas.version
                if (ranurasExternas != null) {
                    require(liderExterno.isNotBlank()) { "Falta el nombre del líder en el navegador." }
                    arrancarAcompanantes(config)
                    require(companeros.isNotEmpty()) { "Faltan las cuentas acompañantes seleccionadas." }
                    lado.enCurso("${cuentasEnTexto(companeros.size)} · líder: $liderExterno")
                } else if (aMano.principal.isNotBlank()) {
                    // Android reinició el servicio con tu principal a mano en el navegador: siguen solo los acompañantes,
                    // con ella de líder (como «líder en navegador»).
                    liderExterno = aMano.principal
                    // Las que juegan solas o en otro de tus grupos también siguen, cada una con lo suyo; las apagadas, no (v1.292).
                    val r = Preferencias.reparto(this)
                    ranurasExternas = Credenciales.acompanantes(this).map { it.first }.filter { it !in aMano.acompanantes && r.lugar(it + 1) != roidle.nucleo.TusGrupos.APAGADA }.toSet()
                    arrancarAcompanantes(config)
                    if (companeros.isEmpty()) { detenerTodo("${aMano.principal} está a mano en el navegador; toca «Conectar» para que la app la retome."); return@execute }
                    lado.enCurso("${cuentasEnTexto(companeros.size)} · ${aMano.principal} a mano en el navegador")
                } else {
                    iniciarPrincipal(r, config)
                }
                Registro.calibracion = Preferencias.calibracion(this)
                Registro.reglasDeVenta = Preferencias.reglasDeVenta(this)
                Registro.culinariaActiva = Preferencias.culinariaAutomatica(this)
                Registro.alCalibrar = { v -> Preferencias.guardarCalibracion(this, v) }
            } catch (e: Exception) {
                detenerTodo("No pude arrancar: ${e.javaClass.simpleName} · ${e.message}")
                return@execute
            }
            iniciarReloj(h)
        }
    }

    /**
     * Tus grupos (v1.292): la cuenta que lleva el autopiloto completo ([roidle.nucleo.TusGrupos.conductora]: el líder de tu primer grupo o, sin
     * grupos, la primera que se conecta) pasa al lugar 0, con lo suyo (su mapa fijado, su piloto de misiones); la que estaba ahí, a su lugar.
     * Dónde juega cada una no cambia. Antes la cuenta del lugar 0 era siempre «la principal» y llevaba el grupo.
     */
    private fun ponerConductoraEnSuLugar() {
        val r = Preferencias.reparto(this)
        val cuentas = Credenciales.lugaresGuardados(this)
        val x = roidle.nucleo.TusGrupos.conductora(r, cuentas) ?: return
        if (x == 0 || x !in 1 until roidle.nucleo.TusGrupos.CUENTAS) return
        val antes = Credenciales.cuenta(this, 0)
        val nueva = Credenciales.cuenta(this, x)
        // Lo de cada una: el mapa fijado (el del lugar 0 se guarda aparte, con su personaje) y su piloto de misiones.
        val fijado0 = Preferencias.mapaFijadoPrincipal(this)?.takeIf { (de, _, _) -> de.equals(antes.personaje.trim(), ignoreCase = true) }?.second
        val fijadoX = mapasFijados[x - 1] ?: Credenciales.mapaFijadoDelLugar(this, x)
        val clave = { c: roidle.nucleo.Cuenta -> c.usuario.trim().lowercase() + "|" + c.personaje.trim().lowercase() }
        val pilotoX = pilotosGuardados[x - 1]?.takeIf { it.first == clave(nueva) }?.second
        Credenciales.intercambiar(this, 0, x)
        Preferencias.guardarReparto(this, roidle.nucleo.TusGrupos.intercambiar(r, 0, x))
        // El mapa fijado de la que pasa al lugar 0 queda como el de ese lugar; el de la otra, en su nuevo lugar.
        Credenciales.guardarMapaFijadoDelLugar(this, 0, null)
        if (fijado0 != null) { Credenciales.guardarMapaFijadoDelLugar(this, x, fijado0); mapasFijados[x - 1] = fijado0 } else mapasFijados.remove(x - 1)
        if (fijadoX != null && nueva.personaje.isNotBlank()) Preferencias.ponerMapaFijadoPrincipal(this, nueva.personaje, fijadoX) else Preferencias.olvidarMapaFijadoPrincipal(this)
        Autopiloto.mapaFijado = null; Registro.objetoBuscado = null; fijadoMiradoDe = ""
        // Los pilotos de misiones: el del lugar 0 pasa a su nuevo lugar y el de la que llega, al lugar 0.
        pilotosGuardados[x - 1] = clave(antes) to roidle.nucleo.PilotoDeMisiones().also { it.copiarDe(Registro.piloto) }
        Registro.piloto.copiarDe(pilotoX ?: roidle.nucleo.PilotoDeMisiones())
        val quien = { c: roidle.nucleo.Cuenta -> c.personaje.ifBlank { roidle.nucleo.Tapar.usuario(c.usuario) } }
        Registro.anotar("Tus grupos: ${quien(nueva)} lleva " + (roidle.nucleo.TusGrupos.grupoDeLaConductora(r, cuentas)?.let { roidle.nucleo.TusGrupos.nombre(r, it) } ?: "su juego") +
            " con el autopiloto completo; ${quien(antes)} pasa a la cuenta ${x + 1} (sigue donde la pusiste).")
    }

    /**
     * Vuelve a conectar todas las cuentas (v1.292): cambiaste tus grupos y la cuenta que lleva el autopiloto ya no es la que debe. Se desconecta
     * todo y, a los segundos, la app pone a cada cuenta en su lugar ([ponerConductoraEnSuLugar]) y conecta de nuevo.
     */
    private fun reiniciar() {
        val h = hilo ?: return
        h.execute {
            if (hilo !== h) return@execute
            Registro.anotar("Tus grupos: cambió la cuenta que lleva el autopiloto; reconecto las cuentas para que cada una tome su lugar.")
            mirada?.let { m -> mirada = null; m.terminar("La app está reconectando tus cuentas para reacomodar tus grupos. Ábrelo de nuevo en unos segundos.") }
            if (historialSinGuardar) try { guardarHistorial() } catch (e: Exception) { }
            detenerAcompanantes("Reacomodo tus grupos.")
            val s = sesion
            sesion = null
            olvidarElOtroTelefono()
            hilo = null
            try { if (s != null && s.paso != Paso.DETENIDO) s.detener("Reacomodo tus grupos.") } catch (e: Exception) { }
            casillas?.cerrar(); casillas = null
            lado.despierto(false)
            h.shutdown()
            roidle.caza.Plataforma.pantalla.despues(4_000L) {
                if (instancia === this && hilo == null && Registro.activo) try { arrancar() } catch (e: Exception) { detenerTodo("No pude volver a conectar: ${e.message}") }
            }
        }
    }

    private fun iniciarPrincipal(r: RedOkHttp, config: ConfigServidor) {
        val tabla = TablaDeTamanos.delRecurso()
        val s = Sesion(r, tabla, refrescarConfig = { configReciente(r) }) { e -> alEvento(e) }
        sesion = s
        // Versión rechazada (código 5): la próxima entrada vuelve a leerla del juego, aunque la última lectura sea reciente.
        s.alRechazarVersion = { configLeidaEn = 0L }
        // Qué mapas son ciudad (como con los acompañantes): sin esto, a la principal se le podía mandar a una praça estando
        // en la ciudad y al salir volvía a la ciudad.
        s.esMapaDeCaza = { m -> Registro.esMapaDeCaza(m) ?: true }
        // La principal pide al Codex el botín de cada monstruo una vez por conexión (puede cambiar con eventos).
        s.quiereCodex = true
        // Cada 15 min, cazando (también con misiones o el pase), mira si otro canal de su mapa tiene bastante más gente (v1.366: ahí el
        // juego pone más monstruos; en la Guarida de los Jefes, bastante menos); el grupo la sigue. Si está en el grupo de otro líder,
        // no (ese líder elige).
        s.revisarCanales = true
        s.tardanEnVolver = { m -> Registro.tardanEnVolver(m) }
        s.quierePase = Preferencias.paseActivo(this)
        s.albumAutomatico = Preferencias.albumAutomatico(this)
        s.datosDelJuego = Registro.datos
        // Encajar las cartas de la build va con el interruptor del equipo, con cualquier modo (v1.204: antes solo en «Automático»).
        s.encajarCartas = { haceSolo("equipo", Registro.nombrePersonaje) }
        // La del arma la elige el motor (v1.342), salvo con «Solo la build».
        s.armaConMotor = { Autopiloto.fueraDeLaBuild }
        // La de la build, en un arma de paso (v1.382), no mientras el Director le vaya a cambiar el arma.
        s.armaPorCambiar = { Autopiloto.armaPorCambiar(Registro.nombrePersonaje) }
        // La Despensa del homúnculo (v1.221): lo que piden las misiones aceptadas se queda en la mochila (guardado ahí, no cuenta).
        s.paraMisiones = { id -> Registro.pedidoPorMisiones(id, Registro.misiones) }
        // La Torre sem Fim (v1.222): la subida gratis de cada día (v1.249; o de cada semana, si el juego la da así) con los 4. El día hecho
        // se guarda: tras reiniciarse, no vuelve a Alberta hasta el día siguiente.
        s.torreAutomatica = Preferencias.usarTorre(this)
        val app = almacenes
        Preferencias.torrePeriodo(app).let { if (it > SubidaDeTorre.periodoHecho) SubidaDeTorre.periodoHecho = it }
        SubidaDeTorre.alHacerElPeriodo = { Preferencias.guardarTorrePeriodo(app, it) }
        Registro.albumPrincipal = s.album
        // Los puntos del Codex: según su papel de ahora (lo decide el autopiloto) y si su clase pega con magia.
        s.codexAutomatico = Preferencias.codexAutomatico(this)
        // Con el Acierto y la Esquiva contra los monstruos de su mapa (v1.185).
        s.pesosCodex = { roidle.nucleo.PuntosDelCodex.conAciertoYEsquiva(roidle.nucleo.PuntosDelCodex.pesos(Autopiloto.roles[Registro.nombrePersonaje]?.rol,
            roidle.nucleo.PuntosDelCodex.claseMagica(Registro.clase)), Registro.luchador(), monstruosDe(Registro.mapaActual, Registro.config)) }
        s.fuenteDeCasillas = casillas
        val cuenta = Credenciales.leer(this)
        if (cuenta.usuario.isBlank() || cuenta.contrasena.isBlank()) {
            error("Falta el usuario o la contraseña.")
        }
        Registro.anotar("Conectando a ${config.url(config.direccion, config.puerto)} (packetver ${config.packetver}).")
        cuentaPrincipal = cuenta
        s.iniciar(cuenta, config, System.currentTimeMillis())
        // Con el piloto de misiones o el pase decidiendo el mapa, ellos eligen (si no, se peleaban: el autopiloto lo sacaba
        // del mapa al revivir y el piloto o el pase lo volvían a mandar ahí).
        // El pase solo manda mientras tiene mapa: si al morir lo dejó (2 muertes ahí), el autopiloto elige uno más seguro en vez
        // de volver a donde murió.
        s.destinoTrasMorir = { m -> destinoTrasMorirPrincipal(m, s) }
        s.configTrasMorir = { Autopiloto.configTrasMorir() }
        aplicarGrupo()
        arrancarAcompanantes(config)
    }

    /**
     * A dónde vuelve la principal tras morir en [m] (null = al mismo). Con el pase decidiendo, al mismo. Con el piloto de misiones, al mapa
     * donde caza ahora (v1.289: si lo cambió mientras estaba muerta, va directo ahí) y, si ahora solo espera, a [m], salvo que [m] no abra para
     * alguien que caza con ella: entonces lo que diga el autopiloto ([Autopiloto.destinoTrasMorir], solo por eso). Sin piloto ni pase, el
     * autopiloto (que desde la v1.289 tampoco vuelve a un mapa que no abre para todo el grupo). Antes, con el piloto activo, volvía siempre a
     * donde murió: el líder iba solo a un mapa donde el apoyo, un nivel abajo, no entraba, y moría otra vez sin curas.
     */
    private fun destinoTrasMorirPrincipal(m: String, s: Sesion): String? {
        // Con el grupo que lleva el otro teléfono (v1.385): vuelve con él, no a un mapa que elija este.
        if (ConOtroTelefono.sigue && !s.noSeguirAlLider) return null
        if (paseEnCurso && paseMapa != null) return null
        if (!Registro.piloto.activo) return Autopiloto.destinoTrasMorir(m, s)
        mapaDelPiloto?.let { return it.takeIf { x -> x != roidle.nucleo.Lugar.base(m) } }
        return Autopiloto.destinoTrasMorir(m, s, soloSiNoAbre = true)
    }

    private fun iniciarReloj(h: ScheduledExecutorService) {
        // Ventanas comparables persistidas localmente, sin tráfico extra y fuera de la UI.
        h.scheduleWithFixedDelay({
            try {
                val ahora = roidle.caza.Plataforma.ahora()
                if (Registro.capturarHistorial(ahora)) historialSinGuardar = true
                // El progreso del día de cada personaje (v1.235), con el historial.
                if (Registro.anotarProgreso()) historialSinGuardar = true
                // Como mucho cada 5 min y al detenerse (v1.211): son unos 300 KB y antes se reescribían enteros cada 15–60 s.
                if (Registro.runasCaidas.version != runasGuardadas) historialSinGuardar = true
                // Lo elegido por el mapa (v1.236), con el historial.
                if (Registro.equipoDelMapa.version != mapasGuardados) historialSinGuardar = true
                // Lo que la app le quitó a cada uno (v1.356), igual.
                if (Registro.recienQuitadas.version != quitadasGuardadas) historialSinGuardar = true
                // Los hallazgos (v1.369), igual.
                if (Registro.hallazgos.version != hallazgosGuardados) historialSinGuardar = true
                if (historialSinGuardar && ahora - historialGuardadoEn >= 5 * 60_000L) guardarHistorial()
            } catch (e: Throwable) { Registro.anotar("Historial: ${e.message}") }
        }, 15, 15, TimeUnit.SECONDS)
        // El autopiloto: el primer cálculo al minuto y luego cada 3 min (antes 90 s y 5 min: las decisiones tardaban en
        // aplicarse). Siempre programado: si la principal vuelve de jugarse a mano, el autopiloto retoma solo.
        h.scheduleWithFixedDelay({ try { revisarAutopiloto() } catch (e: Throwable) { Registro.anotar("Autopiloto: ${e.message}") } }, 60, 180, TimeUnit.SECONDS)
        // La forja (refino y purificación), cada minuto y por personaje: ya no espera la vuelta del autopiloto (v1.181).
        h.scheduleWithFixedDelay({ try { revisarForja(sesion) } catch (e: Throwable) { Registro.anotar("Forja: ${e.message}") } }, 90, 60, TimeUnit.SECONDS)
        // El armazém de la Kafra (v1.207), cada minuto y por personaje, después de la forja (usa lo que la forja vio que le falta).
        h.scheduleWithFixedDelay({ try { revisarArmazem(sesion) } catch (e: Throwable) { Registro.anotar("Almacén: ${e.message}") } }, 105, 60, TimeUnit.SECONDS)
        // La Culinária (v1.209): cada 30 s, qué come y cocina cada personaje (los atributos de su build); lo hace su sesión en su tic.
        h.scheduleWithFixedDelay({ try { revisarCulinaria() } catch (e: Throwable) { Registro.anotar("Cocina: ${e.message}") } }, 20, 30, TimeUnit.SECONDS)
        // Las pociones de velocidad (v1.341): cada 30 s se mira qué toma cada uno (el cálculo se guarda 10 min por mapa); las toma su sesión.
        h.scheduleWithFixedDelay({ try { revisarVelocidad() } catch (e: Throwable) { Registro.anotar("Velocidad: ${e.message}") } }, 40, 30, TimeUnit.SECONDS)
        // Las de SP de quien ataca (v1.380): cada 30 s se mira la cuenta de cada uno en su mapa (se guarda 10 min); se compran en el viaje a la tienda.
        h.scheduleWithFixedDelay({ try { revisarPocionesDeSp() } catch (e: Throwable) { Registro.anotar("Pociones de SP: ${e.message}") } }, 50, 30, TimeUnit.SECONDS)
        h.scheduleWithFixedDelay({ try { revisarCartasDeArma() } catch (e: Throwable) { Registro.anotar("Cartas de arma: ${e.message}") } }, 25, 20, TimeUnit.SECONDS)
        // Las cartas de la build de cada uno (v1.384), con «Farmear cartas»: cada 10 s se mira si cambió algo (su build, su equipo, su nivel).
        h.scheduleWithFixedDelay({ try { revisarCartasDeBuild() } catch (e: Throwable) { Registro.anotar("Cartas de la build: ${e.message}") } }, 5, 10, TimeUnit.SECONDS)
        // Las versiones nuevas de la app (v1.204): busca cada 3 h y, con «Actualizar sola», se instala en un momento tranquilo.
        h.scheduleWithFixedDelay({ try { lado.alReloj(momentoTranquilo()) } catch (e: Throwable) { Registro.anotar("Actualización: ${e.message}") } }, 120, 60, TimeUnit.SECONDS)
        // Farmear cartas: el piloto del pase se mueve con los avisos del pase y los cambios de mapa; con el pase apagado no llegarían.
        // También con una carta todavía puesta de objetivo tras apagarlo: si el pase no avanza, sus avisos no llegan y quedaba puesta.
        // Y con algo que pide una cuenta del otro teléfono (v1.385).
        h.scheduleWithFixedDelay({ try {
            if (Preferencias.farmearCartas(this) || Registro.objetivoDeCarta || Preferencias.farmearEquipo(this) || FarmeoDeEquipo.salida != null || pidenAlla()) sesion?.let { pasear(it) }
        } catch (e: Throwable) { Registro.anotar("Cartas: ${e.message}") } }, 30, 30, TimeUnit.SECONDS)
        h.scheduleWithFixedDelay({
            for (c in companeros) {
                // Cada paso con su propio try: antes uno solo para todos, y un error en uno de los primeros (el cambio de clase, el
                // Eden) se saltaba cada segundo seguir al líder, su config y lo demás de ese acompañante.
                fun paso(que: String, f: () -> Unit) = pasoDelReloj("[${c.a.quien()}] ", que, f)
                paso("su sesión") {
                    c.sesion.tic(System.currentTimeMillis())
                    if (c.a.paso == Paso.CAZANDO) {
                        c.vistoCazandoEn = System.currentTimeMillis()
                        if (!c.sesion.viajando && !c.sesion.enMandado) roidle.nucleo.Lugar.base(c.sesion.mapaConCanal).takeIf { Registro.esMapaDeCaza(it) == true }?.let { c.ultimoMapaDeCaza = it }
                    }
                }
                paso("su estado") { c.a.ocupacion = ocupacionDe(c.sesion, c) }
                paso("el cambio de clase") { cambioDeClaseAcompanante(c) }
                // Jugando por su cuenta (v1.269) o llevando otro de tus grupos (v1.292), sus cursos del Eden y sus misiones los hace su piloto
                // (también lo de cazar). La que sigue a otra de tus acompañantes, como con el grupo de la app: su líder los caza con ella.
                paso("el Eden") { if (c.a.eligeSuMapa) edenPorSuCuenta(c) else edenAcompanante(c) }
                // Por su cuenta, lo que su piloto toma solo (v1.275); con el grupo, lo de su líder ([misionesAcompanante]).
                paso("sus misiones solas") { if (c.a.eligeSuMapa) planDeMisionesPorSuCuenta(c) }
                paso("sus misiones") {
                    val suyo = suLider(c)
                    if (suyo != null) misionesAcompanante(c, suyo) else if (c.a.liderAMano != null) misionesConLiderAMano(c)
                    else if (c.a.independiente) misionesPorSuCuenta(c) else misionesAcompanante(c)
                }
                paso("lo que se hace solo") { misionesSolas(c.sesion, c.a.misiones, c.a.paso, "[${c.a.quien()}] ", c.a.piloto.cola) }
                paso("seguir al líder") {
                    // Dónde juega (v1.292, Ajustes › Cuentas y grupos): con el grupo de la cuenta del lugar 0, sola, llevando otro de tus grupos
                    // o siguiendo a la que lo lleva. Sola o llevando su grupo: elige su mapa ([cazarPorSuCuenta]; el de su grupo, con lo que rinde
                    // el grupo) y repone sola. La que sigue a otra de tus acompañantes va con ella ([seguirASuLider]).
                    val indep = juegaPorSuCuenta(c)
                    val otroPapel = actualizarPapel(c)
                    if (indep != c.a.independiente) cambioPorSuCuenta(c, indep) else if (otroPapel) cambioDeGrupo(c)
                    suLider(c)?.let { l -> seguirASuLider(c, l); return@paso }
                    // La que lleva su grupo la juegas a mano (v1.306): la sigue como a la principal en el navegador, sin salir del grupo.
                    if (c.a.liderAMano != null) { seguirALiderAMano(c); return@paso }
                    if (indep) {
                        c.a.porSuCuenta = true
                        c.a.aparte = null
                        c.atrasado = false; c.arriba = roidle.nucleo.ApoyoAtrasado.Arriba.NO; c.mapaCerrado = null
                        val enSuPrueba = enSuPruebaSolo(c)
                        c.sesion.noSeguirAlLider = true
                        // Caza sola: el apoyo puro de la línea del Acólito, con el espacio de pelea de las builds de puntos (v1.244). Desde la
                        // v1.290 también sin «Solo apoyo»: la que con el grupo solo apoya ([apoyaConElGrupo]). La que lleva su grupo, con su grupo
                        // presente, el de apoyo (v1.292).
                        val conLosSuyos = c.a.lideraGrupo && seguidoras(c).isNotEmpty()
                        elegirVaga(c.sesion, c.a.claseId, apoyaConElGrupo(c), if (conLosSuyos) null else roidle.nucleo.VagaDePelea.Sola.POR_SU_CUENTA)
                        c.sesion.porQueNoSigo = if (enSuPrueba) "estoy en mi prueba de clase" else if (c.a.lideraGrupo) "llevo mi grupo" else "juego por mi cuenta"
                        cazarPorSuCuenta(c)
                        return@paso
                    }
                    // Fuera del rango de nivel del grupo (el apoyo atrasado, el que renació o los que quedaron muy por encima de la principal
                    // que renació): caza por su cuenta y sale del grupo del juego (si no, nadie recibe la EXP repartida).
                    val antes = c.atrasado
                    c.atrasado = atrasadoParaElReparto(c)
                    c.a.porSuCuenta = c.atrasado
                    if (c.atrasado != antes) aplicarGrupo()
                    // El mapa del líder no le abre (su nivel no alcanza): caza por su cuenta hasta que el líder vuelva a uno que le abra.
                    c.mapaCerrado = if (c.atrasado) null else mapaDelLiderCerrado(c)
                    // Por qué caza aparte, para su tarjeta (v1.287): ahí ataca aunque en el grupo solo apoye.
                    c.a.aparte = roidle.nucleo.ApoyoAtrasado.aparte(c.atrasado, c.adelantado, c.mapaCerrado != null)
                    // En su prueba de clase sola, o con el mapa del líder cerrado para él, su sesión tampoco se va con el líder (el
                    // teletransporte del grupo del juego, su llamada, al revivir): antes la sacaba del mapa de la prueba a los 25 s, o
                    // intentaba entrar a un mapa que no le abre y se quedaba parado. Con el Mestre no hace falta: va en un mandado.
                    val enSuPrueba = c.pilotoClase != null && c.pruebaDeClase.let { it != null && it != "mestre" } && c.pruebaEnGrupo == null
                    // (Fuera del grupo de los dos teléfonos por su nivel no hay a quién seguir; al entrar, va con él: v1.385.)
                    c.sesion.noSeguirAlLider = enSuPrueba || c.mapaCerrado != null || c.atrasado && !ConOtroTelefono.enDos
                    // El espacio de las builds de puntos (v1.244): el apoyo puro de la línea del Acólito caza sola (fuera del reparto o con el
                    // mapa del líder cerrado para ella) con el de pelea (FUE, DES, AGI) y con el grupo vuelve al de apoyo. Con los atributos de
                    // apoyo casi no mata y el grupo la dejaba atrás. Si es el apoyo lo dice [apoyaConElGrupo] (v1.290), no su papel de ahora: cazando
                    // sola es «apoyo y ataque» y, sin «Solo apoyo», no pasaba al de pelea o al minuto volvía al de apoyo.
                    elegirVaga(c.sesion, c.a.claseId, apoyaConElGrupo(c), when {
                        c.atrasado -> roidle.nucleo.VagaDePelea.Sola.ATRASADA
                        c.mapaCerrado != null -> roidle.nucleo.VagaDePelea.Sola.MAPA_CERRADO
                        else -> null
                    })
                    c.sesion.porQueNoSigo = when {
                        enSuPrueba -> "estoy en mi prueba de clase"
                        c.atrasado -> "cazo aparte por el nivel"
                        c.mapaCerrado != null -> "el mapa del líder (${c.mapaCerrado}) no me abre"
                        else -> ""
                    }
                    sincronizarGrupo(c)
                }
                paso("su config") { configurarAcompanante(c) }
                paso("a quién sigue") { aQuienSigue(c) }
                paso("la recogida") { recogidaAcompanante(c) }
                paso("la munición") { municionAcompanante(c) }
                paso("la plaza") { pracaAcompanante(c) }
                paso("ponerse lo de la mochila") { ponerseDeLaMochila(c.sesion, c.a) }
                paso("los objetos de EXP") { c.sesion.mapaDeMasExp = mapaParaLaExp(c) }
                paso("el Peco Peco") { c.sesion.habilidadesDelBot = roidle.nucleo.Maestrias.queUsaElBot(c.a.config) }
                paso("lo que hace solo") { loDeCadaUnoEnSuSesion(c.sesion, c.a.nombre) }
                paso("el baúl") { abrirBaul(c.sesion, c.a.mochila, c.a.nombre, "[${c.a.quien()}] ") }
                paso("soltar la pausa") { soltarPausaSiCaza(c.sesion, c.a.nombre, c.a.botLigado == true) }
            }
            // La principal, también cada paso con su propio try (v1.200: antes uno para todos, y un error en el cambio de clase o el Eden se
            // saltaba cada segundo la praça, ponerse lo de la mochila, el baúl, vigilar el bot y soltar la pausa).
            fun paso(que: String, f: () -> Unit) = pasoDelReloj("", que, f)
            paso("el reloj de la sesión") {
                sesion?.tic(System.currentTimeMillis())
                if (Registro.paso == Paso.CAZANDO) principalVistaCazandoEn = System.currentTimeMillis()
            }
            // Sin los ensayos del pase que separaban al grupo (formación 2+2, otro canal, cacería independiente): siempre juntos.
            sesion?.let { s ->
                paso("el otro teléfono") { revisarOtroTelefono(s) }
                paso("el cambio de clase") { cambioDeClasePrincipal(s) }
                paso("el Eden") { edenPrincipal(s) }
                paso("las misiones solas") { planDeMisionesPrincipal(s) }
                paso("lo que se hace solo") { misionesSolas(s, Registro.misiones, Registro.paso, "", Registro.piloto.cola) }
                paso("la munición") { municionPrincipal(s) }
                paso("la recogida") { recogidaPrincipal(s) }
                paso("las zonas de la caza") { zonasDeLaCaza() }
                paso("las zonas de la misión") { marcarZonasDelPase() }
                paso("los ensayos del pase") { quitarEnsayosDelPase(s) }
                paso("la verificación del pase") { revisarVerificacionPase(s) }
                paso("la plaza") { pracaPrincipal(s) }
                paso("ponerse lo de la mochila") { ponerseDeLaMochila(s, null) }
                paso("los objetos de EXP") { s.mapaDeMasExp = mapaParaLaExp(null) }
                paso("el Peco Peco") { s.habilidadesDelBot = roidle.nucleo.Maestrias.queUsaElBot(Registro.config) }
                paso("lo que hace solo") { loDeCadaUnoEnSuSesion(s, Registro.nombrePersonaje) }
                paso("el baúl") { abrirBaul(s, Registro.mochila, Registro.nombrePersonaje, "") }
                paso("vigilar el bot") { vigilarBotPrincipal(s) }
                paso("el mapa fijado guardado") { recuperarMapaFijado(s) }
                paso("soltar la pausa") { soltarPausaSiCaza(s, Registro.nombrePersonaje, Registro.bot?.ligado == true) }
                if (!paseEnCurso) paso("devolver lo evitado por el pase") { devolverEvitadosDelPase(s) }
            }
            paso("ver en vivo") { atenderMirada() }
        }, 1, 1, TimeUnit.SECONDS)
    }

    // ── Ver en vivo (v1.348) ────────────────────────────────────────────────────────────────────
    // La pantalla del juego mira la conexión de un personaje por un espejo ([roidle.nucleo.Espejo]): la conexión sigue siendo de la app,
    // la caza no cambia y de la pantalla al servidor no pasa nada.

    /** La pantalla «Ver en vivo» abierta (una a la vez) y a quién mira. */
    @Volatile private var mirada: Mirada? = null

    /** Empieza a mirar al personaje de [ranura] (-1 = el del lugar 0). Si ya miraba otra pantalla, esa se cierra. */
    private fun mirar(ranura: Int, pantalla: EnVivo.Pantalla) {
        mirada?.let { m ->
            if (m.pantalla === pantalla && m.ranura == ranura) return
            if (m.pantalla === pantalla) m.soltar() else m.terminar("Abriste «Ver en vivo» con otro personaje.")
        }
        mirada = Mirada(ranura, pantalla, TablaDeTamanos.delRecurso())
        Registro.anotar("Ver en vivo: miras a ${deLaMirada(ranura).second.ifBlank { "tu personaje" }}. La app sigue llevándolo; la pantalla del juego solo muestra.")
        atenderMirada()
    }

    private fun dejarDeMirar(pantalla: EnVivo.Pantalla) {
        val m = mirada?.takeIf { it.pantalla === pantalla } ?: return
        m.soltar()
        mirada = null
        Registro.anotar("Ver en vivo: cerraste la pantalla del juego. La caza sigue igual.")
    }

    /** La sesión que hoy lleva al personaje de [ranura], su nombre y si la app lo soltó (a mano, o el líder va en el navegador). */
    private fun deLaMirada(ranura: Int): Triple<Sesion?, String, Boolean> =
        if (ranura < 0) Triple(sesion?.takeIf { ranurasExternas == null }, nombrePrincipal.ifBlank { Registro.nombrePersonaje }.trim(), aMano.principal.isNotBlank() || ranurasExternas != null)
        else companeros.firstOrNull { it.a.ranura == ranura }.let { c ->
            Triple(c?.sesion, (c?.a?.nombre ?: Credenciales.leerAcompanante(this, ranura).personaje).trim(), ranura in aMano.acompanantes)
        }

    /** Cada segundo y con cada aviso de la página: el espejo en la sesión de ahora, la reentrada si la pantalla la espera y en qué va. */
    private fun atenderMirada() {
        val m = mirada ?: return
        val (s, nombre, soltado) = deLaMirada(m.ranura)
        val sigue = try { m.atender(s, nombre, soltado) { Registro.anotar(it) } } catch (e: Exception) {
            // Un error aquí no debe tocar la caza: se deja de mirar y se dice.
            Registro.anotar("Ver en vivo: falló (${e.javaClass.simpleName} · ${e.message}); dejo de mirar y la caza sigue.")
            m.terminar("Ver en vivo falló: ${e.javaClass.simpleName}. La caza sigue igual; el detalle queda en la bitácora.")
            false
        }
        if (!sigue && mirada === m) mirada = null
    }

    /** La principal con que ya se miró el mapa fijado guardado (v1.274; una vez por principal y conexión). */
    private var fijadoMiradoDe = ""

    /**
     * El mapa que fijaste a la principal antes de cerrar la app (v1.274): al conectar con la misma principal, sigue fijado (y, si buscaba un
     * objeto ahí, lo sigue buscando: lo que ignoraba para eso lo guarda el servidor en su config). Si no está ahí (murió, fue a la tienda), va.
     * Si ya fijaste otro, manda ese. Antes se perdía al cerrar la app y el autopiloto volvía a elegir.
     */
    private fun recuperarMapaFijado(s: Sesion) {
        val nombre = Registro.nombrePersonaje.trim()
        if (nombre.isEmpty() || Registro.paso != Paso.CAZANDO || nombre.equals(fijadoMiradoDe, ignoreCase = true)) return
        if (s.enMandado || s.viajando || s.muerto) return
        fijadoMiradoDe = nombre
        if (Autopiloto.mapaFijado != null) return
        val (de, mapa, objeto) = Preferencias.mapaFijadoPrincipal(this) ?: return
        if (!de.equals(nombre, ignoreCase = true)) return
        val d = Registro.datos
        // Un mapa que ya no está en los datos del juego no se fija (se olvida).
        if (d.mapas[mapa] == null) { Preferencias.guardarMapaFijadoPrincipal(this); return }
        Registro.objetoBuscado = objeto
        Autopiloto.mapaFijado = mapa
        val ahi = roidle.nucleo.Lugar.base(s.mapaConCanal) == mapa
        Registro.anotar("Mapa: sigue fijado ${d.mapas[mapa]?.nombre ?: mapa}" + (objeto?.let { " buscando ${d.objeto(it)?.nombre ?: "el objeto $it"}" } ?: "") +
            " (lo fijaste antes de cerrar la app)" + (if (ahi) "" else "; voy para allá") + ". Se suelta en Mapas.")
        if (!ahi) { Autopiloto.marcarViajeManual(); s.viajarYCazar(mapa, null) }
        Registro.avisarPantalla()
    }

    /** Hay ventanas del historial de combate que todavía no se guardaron, y cuándo se guardó (elapsedRealtime). */
    @Volatile private var historialSinGuardar = false
    @Volatile private var historialGuardadoEn = 0L

    /** La versión del registro de runas que ya se guardó (v1.223). */
    @Volatile private var runasGuardadas = 0
    @Volatile private var mapasGuardados = 0
    @Volatile private var quitadasGuardadas = 0
    @Volatile private var hallazgosGuardados = 0

    private fun guardarHistorial() {
        historialSinGuardar = false
        historialGuardadoEn = roidle.caza.Plataforma.ahora()
        val runas = Registro.runasCaidas.version
        val mapas = Registro.equipoDelMapa.version
        val quitadas = Registro.recienQuitadas.version
        val hallazgos = Registro.hallazgos.version
        guardado("historial-combate").edit().putString("datos", Registro.historial.aTexto())
            .putString("progreso", Registro.progreso.aTexto()).putString("mapas", Registro.equipoDelMapa.aTexto())
            .putString("quitadas", Registro.recienQuitadas.aTexto())
            .apply { if (runas != runasGuardadas) putString("runas", Registro.runasCaidas.aTexto()) }
            .apply { if (hallazgos != hallazgosGuardados) putString("hallazgos", Registro.hallazgos.aTexto()) }.apply()
        runasGuardadas = runas
        hallazgosGuardados = hallazgos
        mapasGuardados = mapas
        quitadasGuardadas = quitadas
    }

    /** El último error anotado de cada paso del reloj (quién|paso → texto, cuándo): la misma línea no se repite cada segundo. */
    private val erroresDelReloj = HashMap<String, Pair<String, Long>>()

    /** Un paso del reloj con su propio try: un error se anota (el mismo, como mucho una vez por minuto) y los demás pasos siguen. */
    private fun pasoDelReloj(quien: String, que: String, f: () -> Unit) {
        // Throwable (v1.211): un Error (StackOverflowError, NotImplementedError…) que salía de aquí paraba el reloj para siempre (una tarea
        // programada que lanza no vuelve a correr): sin el tic de cada segundo, ni reconexión ni nada.
        try { f() } catch (e: Throwable) {
            val t = "${e.javaClass.simpleName} · ${e.message}"
            val k = "$quien|$que"
            val ahora = System.currentTimeMillis()
            val antes = erroresDelReloj[k]
            if (antes == null || antes.first != t || ahora - antes.second > 60_000) {
                erroresDelReloj[k] = t to ahora
                Registro.anotar("${quien}Error en $que: $t")
            }
        }
    }

    /**
     * La dirección del puente y la versión del cliente se leen del juego cada vez: cambian con sus
     * actualizaciones. Si no se pueden leer, queda lo conocido y se avisa.
     */
    /**
     * La config del juego para reconectar: todas las sesiones la comparten y se vuelve a leer como mucho cada 2 min
     * (cada lectura puede tardar hasta 24 s en el hilo de las sesiones; con seis cuentas reconectando a la vez, las
     * dejaría calladas a todas y el servidor las daría por muertas).
     */
    private fun configReciente(r: RedOkHttp): ConfigServidor {
        val c = configServidor
        val ahora = System.currentTimeMillis()
        if (c != null && ahora - configLeidaEn < 120_000) return c
        val leida = leerConfig(r)
        val buena = configBuena
        // Lo que no se pudo leer sale de la última lectura buena (no de los valores de fábrica, que el servidor rechaza).
        val base = leida.base ?: buena ?: ConfigServidor()
        val version = leida.version ?: buena?.version
        val config = if (version != null) base.copy(version = version) else base
        if (leida.base == null && buena != null || leida.version == null && buena?.version != null)
            Registro.anotar("Sigo con lo último que leí del juego (versión ${config.version}).")
        val completa = leida.base != null && leida.version != null
        if (completa) configBuena = config
        configServidor = config
        // Una lectura a medias no se guarda 2 min: se vuelve a intentar a los 20 s (las sesiones que reconectan a la vez
        // la comparten; si no, un fallo de red dejaba la versión vieja aunque el servidor la rechazara). Con la hora de
        // después de leer: una lectura que falló tras 24 s ya salía vencida y la siguiente cuenta volvía a leer, otros 24 s
        // con el hilo de las sesiones parado.
        val despues = System.currentTimeMillis()
        configLeidaEn = if (completa) despues else despues - 100_000
        return config
    }

    /** La última config del juego leída completa (dirección y versión). */
    @Volatile private var configBuena: ConfigServidor? = null

    private class LecturaDelJuego(val base: ConfigServidor?, val version: Long?)

    private fun leerConfig(r: RedOkHttp): LecturaDelJuego {
        val base = try {
            val leido = ConfigDelJuego.leer(r.texto(ConfigDelJuego.URL))
            leido.avisos.forEach { Registro.anotar(it) }
            leido.config
        } catch (e: Exception) {
            Registro.anotar("No pude leer Config.local.js del juego (${e.message}); uso la dirección conocida.")
            null
        }
        val version = try {
            VersionDelCliente.leer(r.texto(VersionDelCliente.URL))
                ?: run { Registro.anotar("versao-do-cliente.json no trae la versión."); null }
        } catch (e: Exception) {
            Registro.anotar("No pude leer la versión del juego (${e.message}).")
            null
        }
        if (version == null) Registro.anotar("Sin la versión del juego, el servidor probablemente rechace la entrada (código 5).")
        else Registro.anotar("Versión del juego: $version.")
        return LecturaDelJuego(base, version)
    }

    // ── Grupo entre tus cuentas ─────────────────────────────────────────────────────────────────

    /**
     * La config de grupo de cada sesión (v1.292: una por grupo). El grupo de la cuenta del lugar 0 lo lleva ella (o el líder en el navegador);
     * cada uno de los otros, la acompañante que lo lleva, con su nombre y sus reglas. Las de otro de tus grupos no se invitan ni se llaman (van en
     * «aparte» y en [roidle.nucleo.ConfigDeGrupo.enOtroGrupo]) y la invitación de un grupo de ellas no se acepta; las que juegan solas salen
     * del grupo del juego si están con otra de tus cuentas.
     */
    private fun aplicarGrupo() {
        AjustesDelGrupo.revisar(this)
        val g = Preferencias.grupo(this)
        val r = Preferencias.reparto(this)
        // Primero los nombres que dio el juego (mandan sobre lo escrito en las ranuras: mayúsculas, espacios de más; v1.210).
        val reales = listOf(nombrePrincipal) + companeros.map { it.a.nombre }
        val escritos = companeros.map { c -> Credenciales.leerAcompanante(this, c.a.ranura).personaje } + Credenciales.acompanantes(this).map { it.second.personaje }
        // Los que juegas a mano: el líder no los invita ni los llama, y siguen siendo tuyos (nunca se les saca del grupo). Con el nombre
        // que tenían al soltarlos: si la ranura está guardada con número o vacía, el de la ranura no sirve (antes, al soltar a uno así,
        // el líder lo veía desconectado y «no tuyo» y lo sacaba del grupo).
        val aManoNombres = (listOf(aMano.principal) + aMano.acompanantes.flatMap { r -> listOf(Credenciales.leerAcompanante(this, r).personaje, Preferencias.nombreAMano(this, r)) })
            .map { it.trim() }.filter { it.isNotBlank() && it.toIntOrNull() == null }.toSet()
        // Solo nombres de personaje: «1», «2»… son ranuras (el personaje que se elige por número), no nombres. Cada uno una vez.
        val mios = roidle.nucleo.ConfigDeGrupo.unirNombres(reales, listOf(liderExterno), g.otrosNombres, escritos, aManoNombres)
        val lider = liderExterno.ifBlank { g.lider.ifBlank { nombrePrincipal } }
        // El personaje con que entró cada cuenta la última vez (v1.379): con su lugar en blanco o con un número, al arrancar no se sabía su nombre y
        // el líder lo tomaba por ajeno. No se invita por estar aquí ([roidle.nucleo.ConfigDeGrupo.vistos]).
        val vistos = Credenciales.lugaresGuardados(this).map { Credenciales.quienEs(this, Credenciales.cuenta(this, it)) }.filter { !it.porUsuario }.map { it.nombre.trim() }.toSet()
        fun nombres(l: Collection<Companero>) = l.map { it.a.nombre.trim() }.filter { it.isNotBlank() }.toSet()
        // Los grupos que lleva una de tus acompañantes (v1.292), por líder: ella y las que la siguen.
        val otrosGrupos = companeros.filter { it.a.lideraGrupo }.associateWith { l -> listOf(l) + seguidoras(l) }
        // Quiénes van en el grupo de la cuenta del lugar 0 (ella o el líder en el navegador, y las que la siguen).
        val delPrimero = if (g.activo || ranurasExternas != null) setOf(lider.trim()).filter { it.isNotBlank() }.toSet() + nombres(companeros.filter { !it.a.independiente })
            else emptySet()
        // En dos teléfonos (v1.385): con el nombre y la contraseña lo encuentran las de aquí, y quien va delante lo lleva o sigue a quien lo lleva allá.
        val enDos = enDosTelefonos(g.activo, r)
        fun roidle.nucleo.ConfigDeGrupo.conElOtro() = if (enDos == null) this else
            copy(otroTelefono = enDos.grupo.otroTelefono, contrasena = enDos.grupo.contrasena, deAqui = enDos.deAqui, cabeza = nombrePrincipal.trim(),
                sacados = Preferencias.sacadosDelGrupo(this@Caza))
        // Los que cazan aparte por el nivel (v1.200) y los que juegan por su cuenta o en otro de tus grupos (v1.269, v1.292): salen del grupo y
        // el líder no los invita ni los llama (hasta que vuelvan al rango o con el grupo).
        // En dos teléfonos, a quien no entra por su nivel no se lo deja aparte: sigue probando ([fueraPorSuNivel]).
        val aparte = companeros.filter { it.atrasado && enDos == null || it.a.independiente }.map { it.a.nombre.trim() }.filter { it.isNotBlank() && !it.equals(lider, true) }.toSet()
        // Las que siguen a una líder de otro de tus grupos que juegas a mano (v1.306): siguen en ese grupo (como las de la principal en el
        // navegador). Por cada una, el número de su grupo y el nombre de su líder.
        val conLiderAMano = companeros.mapNotNull { c -> suLiderAMano(c)?.let { c to it } }.toMap()
        val enGruposAMano = conLiderAMano.entries.flatMap { (c, l) -> listOf(c.a.nombre.trim(), l.second) }.filter { it.isNotBlank() }.toSet()
        // De ellos, los que juegan solos (v1.287): en el diagnóstico, «juega por su cuenta» y no «caza aparte por el nivel».
        val porSuCuenta = companeros.filter { it.a.independiente && !it.a.enOtroGrupo && it !in conLiderAMano }.map { it.a.nombre.trim() }.filter { it.isNotBlank() }.toSet()
        val enOtros = otrosGrupos.values.flatMap { nombres(it) }.toSet() + enGruposAMano
        // El nombre del grupo que elegiste (v1.282): con él lo crea el líder y lo reconocen los demás.
        sesion?.configDeGrupo = roidle.nucleo.ConfigDeGrupo(g.activo, g.lider, mios, g.expRepartida, g.botinComun, diferenciaEntrada = g.diferenciaEntrada, aMano = aManoNombres, aparte = aparte,
            nombre = g.nombre, porSuCuenta = porSuCuenta, enOtroGrupo = enOtros, vistos = vistos).conElOtro()
        // Los acompañantes solo actúan cuando ya se sabe quién es el líder. El que juega por su cuenta (v1.269), con su propia config: no sigue
        // ni invita, y sale del grupo si está con otro de tus personajes ([roidle.nucleo.ConfigDeGrupo.independiente]).
        companeros.forEach { c ->
            val quienLleva = if (c.a.lideraGrupo) c else suLider(c)?.takeIf { it.a.lideraGrupo }
            val suyos = quienLleva?.let { otrosGrupos[it] }
            val suyaAMano = conLiderAMano[c]
            c.sesion.configDeGrupo = when {
                // En un grupo que lleva una de tus acompañantes (v1.292): el líder es ella, con el nombre y las reglas de ese grupo. Las tuyas de
                // fuera del grupo, aparte; las de los demás grupos, en otro grupo.
                quienLleva != null && suyos != null -> {
                    val gr = quienLleva.a.numeroDeGrupo?.let { r.grupo(it) } ?: roidle.nucleo.TusGrupos.Grupo(0)
                    val estos = nombres(suyos)
                    val suNombre = quienLleva.a.nombre.trim()
                    val fuera = mios.filter { m -> estos.none { it.equals(m, ignoreCase = true) } } + nombres(suyos.filter { it.atrasado })
                    roidle.nucleo.ConfigDeGrupo(suNombre.isNotBlank(), suNombre, mios, gr.expRepartida, gr.botinComun, diferenciaEntrada = g.diferenciaEntrada,
                        aMano = aManoNombres - suNombre, aparte = fuera.filter { !it.equals(suNombre, true) }.toSet(), nombre = gr.nombre,
                        porSuCuenta = porSuCuenta, enOtroGrupo = delPrimero + (enOtros - estos), vistos = vistos)
                }
                // La que lleva su grupo la juegas a mano (v1.306): la siguen como a la principal en el navegador ([ConfigDeGrupo.liderExterno]: su
                // coordinador las lleva a su mapa y canal, y no salen del grupo), con el nombre y las reglas de ese grupo. Antes jugaban solas y
                // salían del grupo del juego («juego por mi cuenta y estoy en un grupo con…»): el grupo se deshacía.
                suyaAMano != null -> {
                    val (numero, suNombre) = suyaAMano
                    val gr = r.grupo(numero)
                    val estos = (conLiderAMano.filterValues { it.second.equals(suNombre, ignoreCase = true) }.keys.map { it.a.nombre.trim() } + suNombre)
                        .filter { it.isNotBlank() }.toSet()
                    roidle.nucleo.ConfigDeGrupo.conLiderAMano(suNombre, mios, gr.expRepartida, gr.botinComun, gr.nombre, estos, aManoNombres, delPrimero, enOtros,
                        porSuCuenta, g.diferenciaEntrada)
                }
                c.a.independiente -> roidle.nucleo.ConfigDeGrupo(false, lider, mios, g.expRepartida, g.botinComun, diferenciaEntrada = g.diferenciaEntrada, aMano = aManoNombres - lider,
                    aparte = aparte, independiente = true, nombre = g.nombre, porSuCuenta = porSuCuenta, enOtroGrupo = enOtros)
                else -> roidle.nucleo.ConfigDeGrupo((g.activo || ranurasExternas != null) && lider.isNotBlank(), lider, mios, g.expRepartida, g.botinComun,
                    liderExterno = ranurasExternas != null, diferenciaEntrada = g.diferenciaEntrada, aMano = aManoNombres - lider, aparte = aparte, nombre = g.nombre,
                    porSuCuenta = porSuCuenta, enOtroGrupo = enOtros, vistos = vistos).conElOtro()
            }
        }
        if (enDos == null) olvidarElOtroTelefono()
        // Sin saber aún quién es la principal (no se conectó en la app: a mano, el líder en el navegador), no es «del grupo de otro» (v1.278):
        // antes cualquier líder escrito, aunque fuera ella misma, la dejaba así y frenaba el almacén y la forja de todos.
        Registro.grupoMiembro = roidle.nucleo.LoDeCadaUno.enGrupoDeOtroLider(g.activo, g.lider, nombrePrincipal)
        if (!g.activo && ranurasExternas == null) { Registro.faltanEnGrupo = emptyList(); Registro.grupoSinArmar = "" }
        // Cambió el grupo (p. ej. la bolsa común): reconfigurar ya a los acompañantes (recoger o no).
        companeros.forEach { it.configurarPronto = true }
    }

    // ── El grupo en dos teléfonos (v1.385, [roidle.nucleo.EntreTelefonos], [ConOtroTelefono]) ──────────────────
    // Cada teléfono lleva sus cuentas y los junta el juego. Aquí va lo que cambia para la caza de este: quién lleva el grupo ahora, qué espera su turno y
    // cómo cazan las de aquí mientras lo lleva el otro.

    /** El grupo de la cuenta del lugar 0 que va también en otro teléfono, y los personajes que juegan en él desde este. */
    private class EnDos(val grupo: roidle.nucleo.TusGrupos.Grupo, val deAqui: Set<String>)

    /** [EnDos] si el grupo de la cuenta del lugar 0 va en dos teléfonos; null si no, o si a esa cuenta la juegas a mano (ahí el mapa lo eliges tú). */
    private fun enDosTelefonos(activo: Boolean, r: roidle.nucleo.TusGrupos.Reparto): EnDos? {
        if (!activo || ranurasExternas != null) return null
        val n = r.lugar(0)
        val gr = r.grupo(n).takeIf { it.enDosTelefonos } ?: return null
        // Cada una por el nombre que dio el juego y por el de la última vez que entró (v1.379): la que todavía no conectó también es de este teléfono.
        val suyos = r.miembros(n, Credenciales.lugaresGuardados(this)).flatMap { l ->
            listOf(if (l == 0) nombrePrincipal else companeros.firstOrNull { it.a.ranura == l - 1 }?.a?.nombre.orEmpty(),
                Credenciales.quienEs(this, Credenciales.cuenta(this, l)).takeIf { !it.porUsuario }?.nombre.orEmpty())
        }
        return EnDos(gr, roidle.nucleo.ConfigDeGrupo.unirNombres(suyos))
    }

    /** El grupo ya no va en dos teléfonos (o quien va delante aquí salió de la app): todo vuelve a decidirse en este. */
    private fun olvidarElOtroTelefono() {
        val esperaba = ConOtroTelefono.enDos && !Registro.eligeElMapa
        FarmeoDeEquipo.alSeguir = null; conAlgoSuyo = false; vivasDeAlla.clear()
        sincronia.olvidar(); MandoEntreTelefonos.olvidar(); contadas.clear(); dichoDelEnlace.clear()
        if (!ConOtroTelefono.enDos) return
        ConOtroTelefono.olvidar()
        if (esperaba && sesion != null) revisarAutopiloto()
    }

    /**
     * Las del otro teléfono con las que este caza lo de cada una (v1.385): los dos pilotos van juntos ([Sincronia]) y el grupo lo lleva este. En el que sigue
     * al otro, ninguna: lo decide él.
     */
    private fun lasDeAlla(): List<Acompanante> = if (ConOtroTelefono.sigue) emptyList() else ConOtroTelefono.conElGrupo()

    /** Alguna de ellas pide el pase, sus cartas o su equipo: el grupo sale por eso aunque aquí esté apagado (los interruptores de allá mandan en las suyas). */
    private fun pidenAlla(): Boolean = lasDeAlla().any { it.compartida?.saleAlgo == true }

    /** Si el grupo sale por el Pase de Batalla, por una carta o por una pieza: porque lo hace alguna de aquí (v1.281) o porque lo pide una del otro teléfono. */
    private fun haceElPase(): Boolean = Preferencias.paseActivo(this) && alguienDelGrupo("pase") || lasDeAlla().any { it.compartida?.pase != null }
    private fun farmeaCartas(): Boolean = Preferencias.farmearCartas(this) && alguienDelGrupo("cartas") || lasDeAlla().any { it.compartida?.cartas != null }
    private fun farmeaEquipo(): Boolean = Preferencias.farmearEquipo(this) && alguienDelGrupo("farmeo") || lasDeAlla().any { it.compartida?.piezas != null }

    /** El grupo caza algo del pase, una carta o una pieza: a la plaza, de a uno. Si lo lleva el otro teléfono con los pilotos juntos, lo dice él. */
    private fun conObjetivoDelGrupo(): Boolean = Registro.paseObjetivo != null || ConOtroTelefono.decision?.conObjetivo == true
    /** A quiénes les hace falta lo que caza el grupo ahora ([conObjetivoDelGrupo]); null si todavía no se sabe. */
    private fun quienesLoNecesitan(): Set<String>? = ConOtroTelefono.decision?.takeIf { it.conObjetivo }?.quienes ?: paseQuienes
    /** Una del otro teléfono está en su plaza: con los pilotos juntos, de a una entre las de los dos. */
    private fun otraEnSuPlazaAlla(): Boolean = ConOtroTelefono.compartidas.any { it.compartida?.numeros?.enSuPlaza == true }

    /** Lo que busca ahora el grupo que lleva este teléfono y dónde («hace misiones en …»); null: el mapa de siempre (o el piloto espera). */
    private fun queBuscaElGrupo(): String? {
        fun en(mapa: String) = "en ${Registro.datos.mapas[mapa]?.nombre ?: mapa}"
        FarmeoDeEquipo.salida?.let { return "busca equipo ${en(it.mapa)}" }
        if (paseEnCurso && Registro.paseObjetivo != null)
            return (if (Registro.objetivoDeCarta) "farmea cartas" else "hace el Pase de Batalla") + (paseMapa?.let { " " + en(it.mapa) } ?: "")
        return if (Registro.piloto.activo) mapaDelPiloto?.let { "hace misiones ${en(it)}" } else null
    }

    /** Lo que decidió este teléfono para las cuentas del otro, con los pilotos juntos y el grupo aquí ([DecisionCompartida]). */
    private fun decisionDeAhora(): roidle.nucleo.DecisionCompartida {
        val suyas = ConOtroTelefono.compartidas
        val enSuZona = suyas.map { it.quien() }.filter { FarmeoDeEquipo.cazaSolo(it) }.toSet()
        val salida = FarmeoDeEquipo.salida
        // La misión que caza el piloto, si es de una de ellas («grupo:ranura:misión»).
        val mision = Registro.piloto.actual?.takeIf { Registro.piloto.activo && mapaDelPiloto != null }
        val suDuena = roidle.nucleo.PilotoDeMisiones.ranuraDelGrupo(mision.orEmpty())?.let { ConOtroTelefono.de(it) }
        return roidle.nucleo.DecisionCompartida(
            texto = queBuscaElGrupo().orEmpty(),
            // Las misiones no frenan las plazas; lo demás, solo a quien lo necesita (como con las de aquí).
            quienes = if (paseEnCurso && Registro.paseObjetivo != null) paseQuienes.orEmpty() else emptySet(),
            conObjetivo = paseEnCurso && Registro.paseObjetivo != null,
            mapa = if (enSuZona.isEmpty()) null else FarmeoDeEquipo.mapaDeLaZona(), enSuZona = enSuZona,
            // Buscando piezas, cada uno a los monstruos de las suyas; en lo demás, a los que caza quien lleva el grupo.
            ignoran = if (salida == null) emptyMap() else enSuZona.mapNotNull { q -> FarmeoDeEquipo.filtroDe(q)?.let { q to it } }.toMap(),
            salida = salida?.mapa, contados = FarmeoDeEquipo.contados, papeles = Autopiloto.roles, porSuCuenta = Preferencias.porSuCuenta(this),
            mision = if (suDuena == null) "" else mision!!.split(':', limit = 3).getOrElse(2) { "" }, misionDe = suDuena?.quien().orEmpty())
    }

    /** Con el grupo aquí, a las de este teléfono les falta algo de lo que va por turnos ([loSuyoAhora]). */
    private var conAlgoSuyo = false

    /**
     * Quién lleva ahora el grupo de los dos teléfonos (cada segundo, en el hilo de las sesiones): lo dice la sesión de quien va delante aquí. Mientras lo
     * lleva este, la caza le cuenta si a las suyas les falta algo ([loSuyoAhora]); con eso se sabe cuándo pasarle el turno al otro.
     */
    private fun revisarOtroTelefono(s: Sesion) {
        val ahora = System.currentTimeMillis()
        sincronizar(s, ahora)
        // Reconectando: vale lo último que se supo (las de aquí siguen donde están).
        if (s.paso != Paso.CAZANDO) return
        val toca = s.queLeToca()
        if (toca != null || ConOtroTelefono.enDos) {
            val otras = s.losDelOtroTelefono()
            val recien = !ConOtroTelefono.enDos
            val cambio = ConOtroTelefono.ver(toca, s.liderDelOtroTelefono().orEmpty(), otras, s.notaDelOtroTelefono(), ahora)
            s.reglasDelOtroTelefono().let { ConOtroTelefono.reglas(it?.first, it?.second) }
            // Volvió la que esta app había sacado: ya no hay que invitarla.
            if (otras.any { m -> s.configDeGrupo.sacados.any { it.equals(m.nombre, true) } }) {
                Preferencias.olvidarSacados(this, otras.map { it.nombre }); aplicarGrupo()
            }
            if (cambio) cambioDeTurno(s, toca, recien)
            susMuertes(s, toca, otras)
            if (toca?.lleva == true) loSuyoAhora(s, ahora)?.let { (que, hace) -> conAlgoSuyo = que == roidle.nucleo.LoSuyo.ALGO; s.loSuyoEntreTelefonos(que, hace) }
            else conAlgoSuyo = false
        }
        suZonaAlSeguir(ahora)
        botDeQuienVaDelante(s, ahora)
        loQueDecidioElOtro(s, ahora)
    }

    // ── Los dos pilotos juntos por el wifi ([Sincronia]) ──

    private val sincronia = Sincronia()
    /** Lo que ya se anotó del enlace, y cuándo: si va y viene, no se repite. */
    private val dichoDelEnlace = HashMap<Sincronia.Estado, Long>()

    /**
     * Publica el resultado real del autopiloto para el teléfono que sigue al líder.
     * No inventa destino: solo comparte cuando EleccionDeMapa ya produjo una decisión.
     */
    private fun compartirPlanCalculado(s: Sesion) {
        val cfg = s.configDeGrupo
        if (!cfg.compartido || cfg.loLlevaElOtro || ConOtroTelefono.sigue || Registro.grupoMiembro) return
        val decision = Autopiloto.decisionMapa ?: return
        val mapaId = decision.mapa
        val mapaNombre = Registro.datos.mapas[mapaId]?.nombre
            ?: Registro.catalogo?.mapa(mapaId)?.nombre
            ?: return
        val nivel = Registro.parametro("Nivel base")?.toInt()?.takeIf { it in 1..999 } ?: return
        val clase = Registro.clase?.let { Registro.claseNombre(it) }?.takeIf { it.isNotBlank() } ?: return
        val build = Autopiloto.build?.paraClase(Registro.clase)
        val objetivo = build?.fase(nivel)?.objetivo
        val atributos = objetivo?.let { a ->
            roidle.nucleo.Atributos.NOMBRES_DEL_JUEGO.zip(a.lista()).toMap()
        }.orEmpty()
        val habilidades = build?.habilidades.orEmpty()
            .filter { it.nombre.isNotBlank() }
            .associate { it.nombre.take(40) to it.nivel.coerceIn(0, 999) }
            .entries.take(24).associate { it.toPair() }
        val personaje = Autopiloto.nombrePrincipal().take(48).ifBlank { return }
        val firma = listOf(personaje, clase, nivel, mapaId, atributos.toSortedMap(), habilidades.toSortedMap()).toString()
        val revision = firma.hashCode().toLong() and 0x7fffffffL
        val plan = roidle.nucleo.MandoDelGrupo.Plan(
            personaje = personaje,
            clase = clase.take(48),
            nivel = nivel,
            mapaId = mapaId.take(80),
            mapaNombre = mapaNombre.take(80),
            atributos = atributos,
            habilidades = habilidades,
            revision = revision,
        )
        sincronia.compartirPlan(plan)
    }

    /**
     * Lo de este segundo del enlace con el otro teléfono (v1.385, [Sincronia]): se cuentan cómo están las cuentas de cada uno y qué quieren cazar y, el que
     * lleva el grupo, qué decidió. Con los dos pilotos juntos, la sesión de cada cuenta de aquí sabe que no hay turnos.
     */
    private fun sincronizar(s: Sesion, ahora: Long) {
        val cfg = s.configDeGrupo
        val codigo = roidle.nucleo.CodigoDelGrupo.Leido(cfg.nombre, cfg.contrasena).takeIf { cfg.compartido }
        val cambio = sincronia.tic(codigo, lleva = !cfg.loLlevaElOtro, ahora, { lasDeAqui(s, ahora) }, { AjustesDelGrupo.leer(this) }) {
            if (ConOtroTelefono.sigue) null else decisionDeAhora() }
        // Con los dos juntos, las opciones generales de los dos son las del que lleva el grupo (v1.386), y desde ese se ven y se cambian los personajes del otro.
        val otras = sincronia.ajustesDelOtro?.let { AjustesDelGrupo.usar(this, it) } == true
        if (MandoEntreTelefonos.ver(sincronia.tieneDeAlla, sincronia.ajustesDelOtro != null) || otras) Registro.avisarPantalla()
        val v = sincronia.vista
        if (v.estado != ConOtroTelefono.enlace.estado) {
            val deSiempre = v.estado == Sincronia.Estado.APAGADA || v.estado == Sincronia.Estado.BUSCA || v.estado == Sincronia.Estado.SE_PRESENTAN
            if (!deSiempre && ahora - (dichoDelEnlace[v.estado] ?: 0L) >= 30 * 60_000L) { dichoDelEnlace[v.estado] = ahora; Registro.anotar("Grupo en dos teléfonos: ${v.texto}") }
            Registro.avisarPantalla()
        }
        ConOtroTelefono.enlace = v
        val quien = sincronia.quien
        s.sincronizadaCon(quien)
        companeros.forEach { it.sesion.sincronizadaCon(quien) }
        ConOtroTelefono.contar(quien != null, sincronia.alla, sincronia.suDecision, cfg.deAqui + laPrincipal() + companeros.map { it.a.nombre })
        // El tic de enlace ocurre cada segundo; el protocolo solo transmite cuando cambió el plan.
        compartirPlanCalculado(s)
        if (!cambio) return
        // Empiezan a ir juntos (o dejan de ir): lo que depende de con quién se cuenta se mira ya.
        companeros.forEach { it.configurarPronto = true; it.misionesRevisadasEn = 0L }
        farmeoEvaluadoEn = 0L; cartaEvaluadaEn = 0L; paseMapaDe = null; ultimaAccion = ""
    }

    /** Lo último que se le contó al otro teléfono de una cuenta de aquí: lo que no cambió va con el mismo objeto y no se vuelve a escribir. */
    private class Contada {
        var numeros: roidle.nucleo.CuentaCompartida.Numeros? = null
        var numerosEn = 0L
        var configDe: org.json.JSONObject? = null
        var config = ""
        var mochila: List<roidle.nucleo.EnMochila> = emptyList()
        var mochilaEn = 0L
        var cazas: List<roidle.nucleo.CuentaCompartida.CazaPedida> = emptyList()
        var cartas: roidle.nucleo.CuentaCompartida.CartasPedidas? = null
        var cartasEn = 0L
        var piezas: List<roidle.nucleo.PlanDeFarmeo.Pieza>? = null
        var piezasCon: Any? = null
        var piezasEn = 0L
    }
    private val contadas = HashMap<String, Contada>()
    private fun contadaDe(nombre: String) = contadas.getOrPut(nombre.trim().lowercase()) { Contada() }
    private var calculandoPiezas = false

    /**
     * Las cuentas de este teléfono que van en el grupo de los dos, como se las cuenta al otro ([roidle.nucleo.CuentaCompartida]): quien va delante, primero. Lo que
     * quieren cazar solo lo dice el que sigue al otro: en el que lleva el grupo ya lo decide su piloto. Sin sus números todavía (recién conectada), no va.
     */
    private fun lasDeAqui(s: Sesion, ahora: Long): List<roidle.nucleo.CuentaCompartida> {
        val pide = s.configDeGrupo.loLlevaElOtro && ranurasExternas == null
        val cazas = if (pide) cazasDeAqui(ahora) else emptyMap()
        if (pide) piezasDeAqui(ahora)
        val van = listOf<Triple<Personaje, Companero?, Sesion>>(Triple(PersonajePrincipal(almacenes), null, s)) +
            companeros.filter { !it.a.independiente }.map { Triple(PersonajeAcompanante(it.a), it, it.sesion) }
        return van.mapNotNull { (p, c, ss) ->
            val nombre = p.nombre.trim().ifEmpty { return@mapNotNull null }
            val x = contadaDe(nombre)
            val album = (if (c != null) c.a.album else Registro.albumPrincipal)?.takeIf { it.disponible && it.conEstado }
            roidle.nucleo.CuentaCompartida(nombre, susNumeros(x, p, c, ss, ahora) ?: return@mapNotNull null, p.skills, suConfig(x, p.config), suMochila(x, p.mochila, ahora),
                album?.bonos.orEmpty(), cazas[c?.a?.ranura].orEmpty().let { l -> if (l != x.cazas) x.cazas = l; x.cazas },
                if (pide && Preferencias.paseActivo(this) && haceSolo("pase", nombre)) p.pase else null,
                if (pide && Preferencias.farmearCartas(this) && haceSolo("cartas", nombre)) cartasDeAqui(x, if (c != null) suBuild(c.a) else suBuild(), album, ahora) else null,
                if (pide && Preferencias.farmearEquipo(this) && haceSolo("farmeo", nombre)) x.piezas else null)
        }
    }

    /** Quien va delante aquí caza con el grupo: en el mapa, y no en su plaza, en la Torre sin Fin, con el Maestro de la clase ni en su prueba sola ([conElGrupo], para las demás). */
    private fun vaConElGrupo(s: Sesion): Boolean = principalPresente() && s.regresoDeLaVisita == null && s.torreActiva?.terminado != false &&
        s.claseActiva?.terminado != false && !s.noSeguirAlLider

    /** Los números de una cuenta de aquí. Lo que cambia con cada monstruo (su EXP, su zeny, su peso) o es una cuenta larga, cada 30 s. */
    private fun susNumeros(x: Contada, p: Personaje, c: Companero?, ss: Sesion, ahora: Long): roidle.nucleo.CuentaCompartida.Numeros? {
        val a = c?.a
        val nivel = p.nivel?.toInt() ?: return null
        val hpMax = (if (a != null) a.hpMax else p.parametro("HP máximo"))?.toInt() ?: return null
        val atributos = (if (a != null) a.atributos else Registro.atributos) ?: return null
        val antes = x.numeros
        val seguido = antes == null || ahora - x.numerosEn >= SUS_NUMEROS_MS
        val estados = if (a != null) a.estados else Registro.estados
        val parametros = (a?.parametrosCopia() ?: Registro.parametrosCopia()) - roidle.nucleo.CuentaCompartida.NO_VIAJAN
        val clase = roidle.nucleo.DirectorDeEquipo.claseDe(p.claseId)
        val nuevos = roidle.nucleo.CuentaCompartida.Numeros(p.lugar, p.claseId, nivel, hpMax, atributos,
            if (seguido) parametros else parametros + antes!!.parametros.filterKeys { it in CAMBIAN_SEGUIDO }, HashMap(estados),
            conElGrupo = if (c != null) conElGrupo(c) else vaConElGrupo(ss), soloApoyo = a?.soloApoyo == true, build = p.build?.id,
            farmarPorConta = if (a != null) a.farmarPorConta == true else Registro.bot?.farmarPorConta == true,
            medidos = HashMap((a?.medidor ?: Registro.medidor).factores),
            pesoLibre = if (!seguido) antes!!.pesoLibre else Registro.pesoParaPociones(p.parametro("Peso"), p.parametro("Peso máximo"), p.mochila,
                { Registro.cuantoVender(it, p.misiones) }) { p.sePuedeVender(it) },
            botin = if (!seguido) antes!!.botin else roidle.nucleo.BonoDeDrop.cuenta(estados, p.mochila, !p.esApoyoPuro() && !roidle.nucleo.PlanDeFarmeo.esSacerdote(clase),
                ss.bonoDeDropPuesto, ss.bonosDeDropPausados(ahora), roidle.nucleo.EventoDeBotin.porcentaje),
            expGanada = if (seguido) p.expGanada else antes!!.expGanada, enSuPlaza = enSuPraca(ss),
            expHora = if (seguido) p.expHora()?.first?.let { Math.rint(it) } else antes!!.expHora)
        if (seguido) x.numerosEn = ahora
        if (nuevos != antes) x.numeros = nuevos
        return x.numeros
    }

    /** La config de su bot como texto, escrita otra vez solo si cambió. */
    private fun suConfig(x: Contada, cfg: org.json.JSONObject?): String {
        if (cfg !== x.configDe) { x.configDe = cfg; cfg?.toString().orEmpty().let { if (it != x.config) x.config = it } }
        return x.config
    }

    /** Su mochila: al ponerse o quitarse algo, ya; lo demás (lo que cae, lo que gasta), cada 30 s. */
    private fun suMochila(x: Contada, m: List<roidle.nucleo.EnMochila>, ahora: Long): List<roidle.nucleo.EnMochila> {
        // Sin la cantidad: la munición baja con cada tiro.
        fun puesto(l: List<roidle.nucleo.EnMochila>) = l.filter { it.equipado }.map { it.copy(cantidad = 1) }
        if (x.mochila.isEmpty() || ahora - x.mochilaEn >= SUS_NUMEROS_MS || puesto(m) != puesto(x.mochila)) { x.mochilaEn = ahora; if (m != x.mochila) x.mochila = m.toList() }
        return x.mochila
    }

    /** Lo que piden cazar las misiones de cada cuenta de aquí (por su ranura; null, quien va delante), en el orden de su piloto. */
    private fun cazasDeAqui(ahora: Long): Map<Int?, List<roidle.nucleo.CuentaCompartida.CazaPedida>> {
        val p = Registro.piloto
        val lista = conLasDelGrupo(p, Registro.misiones ?: return emptyMap())
        val cazas = p.cazas(lista, Registro.catalogo, Registro.mapaActual, Registro.historia, Registro.escena, ahora)
        return roidle.nucleo.MisionesDelGrupo.pedidas(cazas, lista.misiones, Registro.historia?.actual?.titulo)
            // La prueba de clase de quien va delante la hace sola, como en el grupo de otro líder.
            .filter { (de, c) -> de != null || c.que != roidle.nucleo.CuentaCompartida.CazaPedida.Que.PRUEBA }
            .groupBy({ it.first }, { it.second })
    }

    /** Las cartas que busca una cuenta de aquí ([susCartas]), cada 30 s; null mientras no se sabe. */
    private fun cartasDeAqui(x: Contada, u: SuBuild, album: roidle.nucleo.AlbumDeCartas?, ahora: Long): roidle.nucleo.CuentaCompartida.CartasPedidas? {
        if (faltaCalcular(u, ahora) || x.cartas != null && ahora - x.cartasEn < SUS_NUMEROS_MS) return x.cartas
        x.cartasEn = ahora
        val suyas = susCartas(u, album)
        val nuevas = if (suyas.todas == null) null else roidle.nucleo.CuentaCompartida.CartasPedidas(suyas.equipo, suyas.album)
        if (nuevas != x.cartas) x.cartas = nuevas
        return x.cartas
    }

    /**
     * Las piezas de su build que le faltan a cada cuenta de aquí y caen ([roidle.nucleo.PlanDeFarmeo.piezas]), para que el grupo las busque también. Es una cuenta
     * larga: va aparte, al cambiar lo que tiene (como mucho una vez por minuto) y cada 15 minutos.
     */
    private fun piezasDeAqui(ahora: Long) {
        if (calculandoPiezas || !Preferencias.farmearEquipo(this)) return
        val d = Registro.datos
        val yo = Registro.luchador() ?: return
        fun con(i: roidle.nucleo.PlanDeFarmeo.Integrante) = listOf(i.build?.id, i.yo.nivel, i.clase, i.apoyo, roidle.nucleo.PesosDeRunas.de(i.build?.id ?: "") != null,
            i.mochila.filter { d.objeto(it.itemId).let { o -> o?.equipo != null || o?.tipo == "Carta" } }.map { listOf(it.itemId, it.refino, it.cartas, it.equipado) })
        // Mirarlo ya cuesta: cada 10 s.
        if (ahora - piezasMiradasEn < 10_000L) return
        piezasMiradasEn = ahora
        val grupo = Autopiloto.grupoParaFarmear(yo, presentes = false)?.second.orEmpty()
        val pegan = grupo.count { !it.apoyo }
        val faltan = grupo.filter { i -> !ConOtroTelefono.esDeAlla(i.nombre) && i.buscaPiezas && haceSolo("farmeo", i.nombre) && !Autopiloto.faltaMedir(listOf(i.build)) }
            .map { it to con(it) }
            .filter { (i, k) -> contadaDe(i.nombre).let { x -> x.piezas == null || (x.piezasCon != k && ahora - x.piezasEn >= 60_000L) || ahora - x.piezasEn >= 15 * 60_000L } }
        if (faltan.isEmpty()) return
        fun calcular() = faltan.map { (i, k) -> Triple(i.nombre, k, try { roidle.nucleo.PlanDeFarmeo.piezas(i, d, pegan) } catch (e: Exception) { null }) }
        fun aplicar(l: List<Triple<String, Any, List<roidle.nucleo.PlanDeFarmeo.Pieza>?>>) {
            calculandoPiezas = false
            for ((quien, k, piezas) in l) contadaDe(quien).let { x -> x.piezasEn = ahora; x.piezasCon = k; if (piezas != null && piezas != x.piezas) x.piezas = piezas }
        }
        val h = hilo ?: return aplicar(calcular())
        calculandoPiezas = true
        try { calculoPropio.execute { val l = calcular(); if (!alHilo(h) { aplicar(l) }) calculandoPiezas = false } }
        catch (e: java.util.concurrent.RejectedExecutionException) { calculandoPiezas = false }
    }
    private var piezasMiradasEn = 0L

    /** La última decisión del otro teléfono que se aplicó aquí, y cuándo se miró lo que depende de ella. */
    private var decisionAplicada: roidle.nucleo.DecisionCompartida? = null
    private var decisionMiradaEn = 0L

    /** Con el grupo en el otro teléfono y los pilotos juntos: lo que cambia aquí cuando él decide otra cosa (los papeles, el bono de botín en su salida, los textos). */
    private fun loQueDecidioElOtro(s: Sesion, ahora: Long) {
        val d = ConOtroTelefono.decision
        val antes = decisionAplicada
        if (d == null && antes == null) return
        val otra = d != antes
        if (!otra && ahora - decisionMiradaEn < 10_000L) return
        decisionAplicada = d; decisionMiradaEn = ahora
        marcarBonoDeDrop(s)
        if (!otra) return
        if (d?.papeles != antes?.papeles) companeros.forEach { it.configurarPronto = true }
        if (d?.texto != antes?.texto || d?.mision != antes?.mision || d?.misionDe != antes?.misionDe) {
            companeros.forEach { it.misionesRevisadasEn = 0L }
            pasear(s); pilotear(s)
            Registro.avisarPantalla()
        }
    }

    /** Cambió qué le toca a este teléfono: lo que depende de eso se mira ya, en vez de en la próxima vuelta de cada cosa. [recien]: al empezar, no es un turno. */
    private fun cambioDeTurno(s: Sesion, toca: roidle.nucleo.QueLeToca?, recien: Boolean) {
        Registro.anotar("Grupo en dos teléfonos: " + when (toca) {
            roidle.nucleo.QueLeToca.SEGUIR -> "lo lleva ${ConOtroTelefono.quien}, en el otro teléfono; las cuentas de aquí siguen a su grupo."
            roidle.nucleo.QueLeToca.LO_SUYO -> "es el turno de este teléfono; miro qué les falta a las cuentas de aquí (misiones, Pase de Batalla, equipo y cartas)."
            roidle.nucleo.QueLeToca.TODO -> "lo lleva este teléfono."
            roidle.nucleo.QueLeToca.ESPERAR -> "busco el grupo del otro teléfono."
            roidle.nucleo.QueLeToca.DEVOLVER -> "la corona quedó en este teléfono; se la devuelvo a ${ConOtroTelefono.quien}, que lleva el grupo de los dos."
            null -> "ya no va en dos teléfonos."
        })
        conAlgoSuyo = false
        companeros.forEach { it.configurarPronto = true; it.misionesRevisadasEn = 0L }
        // Lo que se pidió antes del cambio ya no vale (la caza de la misma misión se manda otra vez) y el grupo puede ser otro.
        planRevisadoEn = 0L; edenRevisadoEn = 0L; farmeoEvaluadoEn = 0L; cartaEvaluadaEn = 0L; paseMapaDe = null; ultimaAccion = ""
        planDeMisionesPrincipal(s)
        pasear(s)
        pilotear(s)
        // Al conectar todavía no llegó todo: el autopiloto calcula a su hora.
        if (!recien) revisarAutopiloto()
        Registro.avisarPantalla()
    }

    /**
     * Lo que les falta a las cuentas de este teléfono de lo que va por turnos ([roidle.nucleo.LoSuyo]), con el grupo aquí: una pieza, el Pase de Batalla, una carta
     * o una misión que cazar. Null: ahora no se puede decir (compra, viaja, todavía calcula) y sigue valiendo lo último que se dijo.
     */
    private fun loSuyoAhora(s: Sesion, ahora: Long): Pair<roidle.nucleo.LoSuyo, String>? {
        // En su plaza, en la Torre sin Fin o con el Maestro de la clase no lleva a nadie: mientras tanto, que lo lleve el otro.
        if (s.regresoDeLaVisita != null || s.torreActiva?.terminado == false || s.claseActiva?.terminado == false) return roidle.nucleo.LoSuyo.SIN_SABER to ""
        if (s.enMandado || s.viajando || s.muerto) return null
        queBuscaElGrupo()?.let { return roidle.nucleo.LoSuyo.ALGO to it }
        if (Registro.piloto.activo) return null
        // Nada, si nada de eso está encendido o si ya se miró todo y nadie calcula (al empezar el turno tarda un poco).
        val porTurnos = Registro.piloto.cola.isNotEmpty() || alguienDelGrupo("misiones") || Preferencias.paseActivo(this) || Preferencias.farmearCartas(this) || Preferencias.farmearEquipo(this)
        val lleva = ahora - ConOtroTelefono.desde
        if (porTurnos && (lleva < MIRAR_LO_SUYO_MS || lleva < 4 * 60_000L && todaviaMira())) return null
        return roidle.nucleo.LoSuyo.NADA to ""
    }

    /** El pase, las cartas o el farmeo del equipo todavía esperan datos o calculan: no dicen si falta algo (se los espera hasta 4 minutos de turno). */
    private fun todaviaMira(): Boolean =
        Preferencias.farmearEquipo(this) && FarmeoDeEquipo.texto.let { it == roidle.nucleo.PlanDeFarmeo.TODAVIA_MIDO || it.startsWith("Esperando") } ||
            (Preferencias.paseActivo(this) || Preferencias.farmearCartas(this)) &&
            Registro.paseTexto.let { it == PIDIENDO_PASE || it == MIRANDO_CARTAS || it.startsWith("Esperando") }

    /** Las del otro teléfono que se vieron vivas ([susMuertes]). */
    private val vivasDeAlla = HashSet<String>()

    /** La muerte de una del otro teléfono en el mapa adonde este llevó al grupo cuenta como la de una de aquí ([alMorirAcompanante]): allá no saben qué se caza. */
    private fun susMuertes(s: Sesion, toca: roidle.nucleo.QueLeToca?, otras: List<roidle.nucleo.MiembroDeGrupo>) {
        for (m in otras) {
            val k = m.nombre.trim().lowercase()
            if (m.vivo) { vivasDeAlla += k; continue }
            if (!vivasDeAlla.remove(k) || !m.online || toca?.lleva != true) continue
            val mapa = roidle.nucleo.Lugar.base(m.mapa)
            if (mapa.isBlank() || mapa != roidle.nucleo.Lugar.base(s.mapaConCanal)) continue
            if (paseEnCurso && paseMapa?.mapa == mapa) muerteEnElPase(mapa, m.nombre)
            else if (Registro.piloto.activo && Registro.piloto.enRelleno && Registro.mapaActual == mapa) muerteEnElRelleno(mapa, m.nombre)
        }
    }

    /** Cuándo se vio al líder del otro teléfono en un mapa de caza, y cuándo se miró quién de aquí caza su zona ahí. */
    private var suLiderCazandoEn = 0L
    private var suZonaMiradaEn = 0L

    /**
     * «Farmear por mi cuenta» mientras el grupo lo lleva el otro teléfono ([FarmeoDeEquipo.SuZonaAlSeguir]): los de aquí que pueden, por su papel
     * ([quienesCazanSuZona]), cazan su zona del mapa que eligió. Si su líder sale de ese mapa (la tienda, su plaza), siguen en su zona 3 minutos.
     */
    private fun suZonaAlSeguir(ahora: Long) {
        val antes = FarmeoDeEquipo.alSeguir
        // Con los dos pilotos juntos lo dice el que lleva el grupo: quiénes, dónde y, buscando piezas, a qué monstruos.
        ConOtroTelefono.decision?.let { d ->
            val suyas = d.enSuZona.filter { !ConOtroTelefono.esDeAlla(it) }.toSet()
            return ponerSuZona(antes, d.mapa?.takeIf { suyas.isNotEmpty() }?.let { m ->
                antes?.takeIf { it.mapa == m && it.farmean == suyas && it.ignoran == d.ignoran } ?: FarmeoDeEquipo.SuZonaAlSeguir(m, suyas, d.ignoran) })
        }
        val con = ConOtroTelefono.leToca == roidle.nucleo.QueLeToca.SEGUIR && Preferencias.porSuCuenta(this)
        if (!con && antes == null) return
        // En el turno de este, hasta saber si les falta algo (si no, lo devuelve enseguida): siguen en su zona, que es la del mapa donde ya están todos.
        if (ConOtroTelefono.soloLoSuyo && !conAlgoSuyo && Preferencias.porSuCuenta(this)) return
        val mapa = if (!con) null else ConOtroTelefono.alla.firstOrNull { it.nombre.equals(ConOtroTelefono.lider, ignoreCase = true) && it.online && it.vivo }
            ?.mapa?.takeIf { !roidle.nucleo.CoordinadorDeGrupo.esSoloSuyo(it) }?.let { roidle.nucleo.Lugar.base(it) }?.takeIf { Registro.esMapaDeCaza(it) == true }
        if (mapa != null) suLiderCazandoEn = ahora
        val nueva = when {
            !con -> null
            mapa == null -> antes?.takeIf { ahora - suLiderCazandoEn < 3 * 60_000L }
            antes?.mapa == mapa && ahora - suZonaMiradaEn < 60_000L -> antes
            else -> { suZonaMiradaEn = ahora; FarmeoDeEquipo.SuZonaAlSeguir(mapa, quienesCazanSuZona()) }
        }
        ponerSuZona(antes, nueva)
    }

    private fun ponerSuZona(antes: FarmeoDeEquipo.SuZonaAlSeguir?, nueva: FarmeoDeEquipo.SuZonaAlSeguir?) {
        if (nueva === antes) return
        FarmeoDeEquipo.alSeguir = nueva
        if (nueva?.mapa != antes?.mapa || nueva?.farmean != antes?.farmean || nueva?.ignoran.orEmpty() != antes?.ignoran.orEmpty()) companeros.forEach { it.configurarPronto = true }
    }

    /** Quiénes de aquí pueden cazar su zona en el mapa del otro teléfono: por su papel, como en un solo teléfono ([roidle.nucleo.PilotoDelPase.papeles]). */
    private fun quienesCazanSuZona(): Set<String> {
        val yo = Registro.luchador() ?: return emptySet()
        val laDeAqui = laPrincipal()
        val todos = Autopiloto.grupoParaFarmear(yo, presentes = false)?.second.orEmpty().map { i ->
            i.copy(lider = i.nombre.equals(ConOtroTelefono.lider, ignoreCase = true),
                farmarPorConta = if (i.nombre.equals(laDeAqui, ignoreCase = true)) Registro.bot?.farmarPorConta == true else i.farmarPorConta)
        }
        // De quien lo lleva allá puede no saberse la clase: entonces cazan su zona los que no apoyan.
        val pueden = if (todos.any { it.lider }) roidle.nucleo.PilotoDelPase.papeles(todos).pueden else todos.filter { !it.apoyo && it.farmarPorConta }
        return pueden.map { it.nombre.trim() }.filter { !ConOtroTelefono.esDeAlla(it) }.toSet()
    }

    /** Un cambio que se le pide al bot de una cuenta y que el servidor puede no conservar: uno cada 30 s y, a la tercera, se deja hasta que se quiera otra cosa. */
    private class Pedido {
        private var que = ""
        private var veces = 0
        private var ultimo = 0L
        fun toca(otro: String, ahora: Long): Boolean {
            if (otro != que) { que = otro; veces = 0; ultimo = 0L }
            if (veces >= 3 || ahora - ultimo < 30_000L) return false
            veces++; ultimo = ahora
            return true
        }
        fun hecho() { veces = 0 }
    }
    private val pedidosDeCopia = HashMap<String, Pedido>()
    private val pedidoDeZona = Pedido()

    /**
     * Si a las de aquí les toca «Copiar la caza del líder»: mientras lo lleva el otro teléfono, sí (lo que busca, una pieza, una carta o una misión, está en la lista
     * de su líder y aquí no se sabe); con el grupo aquí para algo o en el mapa de siempre, no. Null: entre una cosa y la otra se deja como está, para no cambiarla
     * en un turno que se devuelve enseguida (el que solo mira si le falta algo dura unos 2 minutos).
     */
    private fun tocaCopiar(ahora: Long): Boolean? = when (ConOtroTelefono.leToca) {
        roidle.nucleo.QueLeToca.SEGUIR -> true.takeIf { ConOtroTelefono.sincronizados || ahora - ConOtroTelefono.desde >= SIGUE_DE_VERDAD_MS }
        roidle.nucleo.QueLeToca.TODO, null -> false
        roidle.nucleo.QueLeToca.LO_SUYO -> false.takeIf { conAlgoSuyo }
        roidle.nucleo.QueLeToca.ESPERAR, roidle.nucleo.QueLeToca.DEVOLVER -> null
    }

    /** La config de [quien] con «Copiar la caza del líder» como toca ([tocaCopiar]); null si ya está así, si la encendiste tú o si todavía no se le pide otra vez. */
    private fun conSuCopia(quien: String, cfg: org.json.JSONObject, delGrupo: Boolean, ahora: Long): org.json.JSONObject? {
        if (quien.isBlank()) return null
        val laPuso = Preferencias.copiaPuestaPorLaApp(this, quien)
        // Buscando piezas en su zona (con los pilotos juntos) caza a los monstruos de las suyas: con la copia encendida, el juego no mira su lista.
        val conLaSuya = FarmeoDeEquipo.cazaSoloAlSeguir(quien) && FarmeoDeEquipo.filtroDe(quien) != null
        val quiere = if (delGrupo && !conLaSuya) tocaCopiar(ahora) ?: return null else false
        if (!quiere && !laPuso) return null
        val pedido = pedidosDeCopia.getOrPut(quien.trim().lowercase()) { Pedido() }
        if (EditarConfig.copiaLaCazaDelLider(cfg) == quiere) {
            if (!quiere) Preferencias.guardarCopiaPuestaPorLaApp(this, quien, false)
            pedido.hecho()
            return null
        }
        if (!pedido.toca("$quiere", ahora)) return null
        if (quiere) Preferencias.guardarCopiaPuestaPorLaApp(this, quien, true)
        Registro.anotar("[$quien] Grupo en dos teléfonos: " + if (quiere) "caza lo mismo que ${ConOtroTelefono.quien} («Copiar la caza del líder»)."
            else "vuelve a su propia lista de monstruos («Copiar la caza del líder», apagada).")
        return EditarConfig.copiarLaCazaDelLider(cfg, quiere)
    }

    /** «Copiar la caza del líder» en el bot de una de las que van con quien lleva el grupo aquí ([conSuCopia]). True si mandó la config. */
    private fun ponerLaCopia(c: Companero): Boolean {
        val otra = conSuCopia(c.a.nombre, c.a.config ?: return false, !c.a.independiente, System.currentTimeMillis()) ?: return false
        c.sesion.guardarConfig(otra)
        return true
    }

    /**
     * El bot de quien va delante aquí, como el de los demás: mientras lo lleva el otro teléfono, copia la caza de su líder y, con «Farmear por mi cuenta», caza su
     * zona. Llevando el grupo no lleva «No grupo» (el juego no lo mira en el líder): se le devuelve el que tenía.
     */
    private fun botDeQuienVaDelante(s: Sesion, ahora: Long) {
        if (s.enMandado || s.viajando || s.muerto || s.configuracionPendiente || s.regresoDeLaVisita != null) return
        val cfg = Registro.config ?: return
        val quien = Registro.nombrePersonaje.trim().ifEmpty { return }
        val otra = conSuCopia(quien, cfg, delGrupo = true, ahora) ?: conSuZona(quien, cfg, ahora) ?: conSuFiltro(quien, cfg, ahora)
        if (otra != null) { s.guardarConfig(otra); return }
        // Si va delante aquí pero el grupo lo lleva el otro teléfono y su papel es solo apoyar, también elige a quién sigue (v1.392).
        aQuienSigue(quien, s, cfg, Registro.bot, Registro.eligeAQuienSeguir, Registro.grupo, Registro.grupoDelBot, Registro.parametro("SP"), ahora)
    }

    /**
     * A quién sigue quien solo apoya (v1.392; Angel: «seleccionar específicamente a quién siga, o … que él se dedique a recorrer el mapa dando buff»): cada
     * segundo, lo que decide [ApoyoDelGrupo] se le escribe a su Bot si cambió («Seguir a alguien», en la pestaña Postura del juego).
     */
    private fun aQuienSigue(c: Companero) {
        val s2 = c.sesion; val a = c.a
        if (a.paso != Paso.CAZANDO || a.nombre.isBlank()) { s2.sigueA = null; return }
        if (s2.enMandado || s2.muerto || s2.viajando || s2.configuracionPendiente || s2.regresoDeLaVisita != null || s2.pruebaCanalPase) return
        aQuienSigue(a.nombre.trim(), s2, a.config ?: return, a.bot, a.eligeAQuienSeguir, a.grupo, a.grupoDelBot, a.parametro("SP"), System.currentTimeMillis())
    }

    private fun aQuienSigue(quien: String, s: Sesion, cfg: org.json.JSONObject, bot: roidle.nucleo.EstadoBot?, deja: Boolean?, grupo: roidle.nucleo.EstadoDeGrupo?,
                            ids: List<roidle.nucleo.MiembroDelBot>, sp: Long?, ahora: Long) {
        val orden = ApoyoDelGrupo.revisar(quien, cfg, bot, deja, grupo, ids, Preferencias.aQuienSigue(this, quien), Preferencias.siguePuestoPorLaApp(this, quien),
            s.mapaConCanal, s::aCuantasCeldas, sp, ahora)
        s.sigueA = ApoyoDelGrupo.conQuienVa(quien)
        orden ?: return
        orden.aviso?.let { Registro.anotar("[$quien] Apoyo: $it") }
        orden.puesto?.let { Preferencias.guardarSiguePuestoPorLaApp(this, quien, it) }
        if (orden.escribir && s.seguirA(cfg, orden.a)) ApoyoDelGrupo.pedido(quien, orden.a, ahora)
    }

    private val pedidoDeFiltro = Pedido()
    private var filtroDevueltoEn = 0L

    /**
     * Buscando piezas en su zona del mapa que eligió el otro teléfono (con los pilotos juntos), quien va delante aquí caza solo a los monstruos de las suyas,
     * como los demás ([configurarAcompanante]). Lo que ignoraba se guarda y vuelve al terminar; si este ya lleva el grupo y caza algo, lo guardó eso.
     */
    private fun conSuFiltro(quien: String, cfg: org.json.JSONObject, ahora: Long): org.json.JSONObject? {
        val antes = Preferencias.evitarAntesDeSuZona(this, quien)
        val filtro = if (!FarmeoDeEquipo.cazaSoloAlSeguir(quien) || EditarConfig.modoNoGrupoDe(cfg) != EditarConfig.FARMAR ||
            roidle.nucleo.Lugar.base(Registro.mapaActual) != FarmeoDeEquipo.mapaDeLaZona()) null else FarmeoDeEquipo.filtroDe(quien)
        val ahoraIgnora = EditarConfig.evitadosDe(cfg)
        if (filtro != null) {
            if (ahoraIgnora.toSet() == filtro.toSet()) { pedidoDeFiltro.hecho(); return null }
            if (!pedidoDeFiltro.toca(filtro.sorted().joinToString(","), ahora)) return null
            if (antes == null) Preferencias.guardarEvitarAntesDeSuZona(this, quien, evitadosDeSiempre() ?: ahoraIgnora)
            Registro.anotar("[$quien] Equipo: en su zona caza solo a los monstruos de sus piezas; lo demás del mapa, ignorado.")
            return EditarConfig.evitar(cfg, filtro)
        }
        if (antes == null) return null
        if (evitadosAntesDelPase() != null || evitadosAntesDelPiloto() != null || ahoraIgnora.toSet() == antes.toSet()) {
            Preferencias.guardarEvitarAntesDeSuZona(this, quien, null); pedidoDeFiltro.hecho()
            return null
        }
        if (ahora - filtroDevueltoEn < 30_000L) return null
        filtroDevueltoEn = ahora
        return EditarConfig.evitar(cfg, antes)
    }

    /** Lo que ignora siempre quien va delante aquí: sin lo de ahora para el pase, una pieza, una carta, una misión o su zona. */
    private fun evitadosDeSiempre(): List<Int>? = evitadosAntesDelPase() ?: evitadosAntesDelPiloto() ?:
        Preferencias.evitarAntesDeSuZona(this, principalDeLosEvitados()) ?: Registro.config?.let { EditarConfig.evitadosDe(it) }

    private fun conSuZona(quien: String, cfg: org.json.JSONObject, ahora: Long): org.json.JSONObject? {
        if (!ConOtroTelefono.enDos && !FarmeoDeEquipo.porVolver(quien)) return null
        val quiere = FarmeoDeEquipo.modoDe(quien, activo = ConOtroTelefono.sigue && zonasEncendidas()) ?: return null
        val farmar = quiere == EditarConfig.FARMAR
        if (EditarConfig.modoNoGrupoDe(cfg) == quiere) { if (!farmar) FarmeoDeEquipo.restaurado(quien); pedidoDeZona.hecho(); return null }
        if (farmar && Registro.bot?.farmarPorConta != true || !pedidoDeZona.toca(quiere, ahora)) return null
        Registro.anotar("[$quien] Caza: " + if (farmar) "farmea su zona del mapa («Farmear por mi cuenta»)." else "vuelve a «Seguir al líder».")
        return EditarConfig.modoNoGrupo(cfg, farmar)
    }

    /** El grupo para los cálculos de lo que sale a cazar; null si la principal caza sola. Con las del otro teléfono hay grupo aunque de aquí no vaya nadie más. */
    private fun grupoPara(yo: roidle.nucleo.Luchador, comps: List<Companero>): List<roidle.nucleo.CazaEnGrupo.Miembro>? =
        if (comps.isNotEmpty() || ConOtroTelefono.hay) Autopiloto.miembrosDelGrupo(yo) else null

    /**
     * En dos teléfonos, quién entra lo dice el juego por el rango de niveles del grupo: [c] caza aparte solo si no la deja entrar por su nivel, y vuelve cuando entra
     * (lo sigue probando cada 5 minutos; entre un intento y otro sigue aparte).
     */
    private fun fueraPorSuNivel(c: Companero): Boolean {
        val fuera = c.sesion.fueraDelGrupoPorNivel() || c.atrasado && c.a.grupo?.enGrupo != true
        c.arriba = roidle.nucleo.ApoyoAtrasado.Arriba.NO
        if (fuera != c.atrasado) {
            Registro.anotar("[${c.a.quien()}] " + if (fuera) "El grupo de los dos teléfonos no acepta su nivel: caza por su cuenta y lo sigue probando."
                else "Ya entró al grupo de los dos teléfonos: caza con él.")
            c.mapaParaSubir = null
            c.apoyoAparte = fuera && c.a.esApoyoPuro()
        }
        if (!fuera) c.apoyoAparte = false
        return fuera
    }

    /**
     * Conecta las cuentas acompañantes guardadas que aún no están corriendo (y suelta las que ya no están). Si cambiaste la cuenta
     * o el personaje de una ranura, la reconecta con la nueva; y con [reintentarDetenidas] (desde la pantalla), vuelve a intentar
     * la que se detuvo del todo (contraseña, PIN, personaje que no está). Antes las dos seguían igual hasta reiniciar todo. Sola no
     * se reintenta: con los mismos datos fallaría igual, y repetir una contraseña mala puede bloquear la cuenta.
     */
    private fun arrancarAcompanantes(config: roidle.nucleo.ConfigServidor, reintentarDetenidas: Boolean = false) {
        // Las que no apagaste (v1.292, Ajustes › Cuentas y grupos): en un grupo o solas, cada una con lo suyo.
        val r = Preferencias.reparto(this)
        val guardadas = Credenciales.acompanantes(this).filter { (ranura, _) ->
            ranura !in aMano.acompanantes && (ranurasExternas?.let { ranura in it } ?: (r.lugar(ranura + 1) != roidle.nucleo.TusGrupos.APAGADA))
        }
        companeros.filter { c -> guardadas.none { it.first == c.a.ranura } }.forEach { detenerAcompanante(it, "Ya no está en el grupo.") }
        for ((ranura, cuenta) in guardadas) {
            val c = companeros.firstOrNull { it.a.ranura == ranura } ?: continue
            val cambio = c.cuenta != cuenta
            if (!cambio && !(reintentarDetenidas && c.sesion.paso == Paso.DETENIDO && !c.sesion.expulsadaDesdeOtroLugar)) continue
            Registro.anotar("Grupo: " + (if (cambio) "cambió la cuenta ${ranura + 2}; la reconecto con la nueva."
                else "la cuenta ${ranura + 2} estaba detenida; la vuelvo a intentar."))
            detenerAcompanante(c, if (cambio) "Cambió la cuenta de esta ranura." else "Se vuelve a intentar.")
        }
        for ((ranura, cuenta) in guardadas) if (companeros.none { it.a.ranura == ranura }) arrancarAcompanante(ranura, cuenta, config)
        aplicarGrupo()
    }

    private fun arrancarAcompanante(ranura: Int, cuenta: roidle.nucleo.Cuenta, config: roidle.nucleo.ConfigServidor) {
        val h = hilo ?: return
        if (ranurasExternas != null) {
            require(!cuenta.usuario.equals(Credenciales.leer(this).usuario, true)) { "Esa cuenta es la misma que la que lleva el grupo." }
        }
        cuenta.personaje.trim().takeIf { it.isNotEmpty() && it.toIntOrNull() == null }?.let {
            roidle.nucleo.CoordinadorDeGrupo.anotarListo(it, -1)
        }
        val a = Acompanante(ranura).apply {
            soloApoyo = Credenciales.soloApoyo(this@Caza, ranura)
            marcadoPorSuCuenta = Credenciales.porSuCuenta(this@Caza, ranura)
            // El mapa que le fijaste sigue al reconectarse (v1.269) y, desde la v1.274, al volver a abrir la app.
            mapaFijado = mapasFijados[ranura] ?: Credenciales.mapaFijado(this@Caza, ranura)?.also { mapasFijados[ranura] = it }
            // Su piloto de misiones, el de antes si es la misma cuenta y personaje (v1.278), como el de la principal.
            val clavePiloto = cuenta.usuario.trim().lowercase() + "|" + cuenta.personaje.trim().lowercase()
            pilotosGuardados[ranura]?.takeIf { it.first == clavePiloto }?.let { piloto = it.second }
            pilotosGuardados[ranura] = clavePiloto to piloto
        }
        Acompanantes.lista.removeAll { it.ranura == ranura }; Acompanantes.lista += a
        Acompanantes.lista.sortBy { it.ranura }
        var yo: Companero? = null
        val r = RedOkHttp(hilo = h, alAbrir = { yo?.sesion?.alAbrir(it) }, alRecibir = { id, d -> yo?.sesion?.alRecibir(id, d) }, alCerrar = { id, c, m -> yo?.sesion?.alCerrar(id, c, m) })
        val s2 = Sesion(r, roidle.nucleo.TablaDeTamanos.delRecurso(), refrescarConfig = { configReciente(r) }) { e ->
            a.aplicar(e)
            anotarQuienEs(cuenta, a.nombre, e)
            val c = yo
            when (e) {
                is Evento.Ficha -> { c?.let { if (Preferencias.pausado(this, e.personaje.nombre)) it.sesion.pausadoPorTi = true }
                    aplicarGrupo(); c?.let { aplicarBuild(it.sesion, e.personaje, null, a) } }
                // Al entrar al mapa con el bot apagado, lo enciende (el acompañante caza solo).
                is Evento.Bot -> {
                    // Solo en un mapa de caza (en la ciudad el juego lo rechaza y vuelve a mandar «apagado»: era un ciclo),
                    // sin estar viajando (al llegar se enciende solo) y como mucho cada 20 s.
                    val ahoraB = System.currentTimeMillis()
                    val deCaza = Registro.esMapaDeCaza(a.mapa) == true
                    // En su prueba de clase caza solo (con otra postura): su bot se enciende igual.
                    val enSuPrueba = c != null && c.pruebaDeClase.let { it != null && it != "mestre" } && c.pilotoClase != null
                    // Igual con el mapa del líder cerrado para él: caza por su cuenta (con la config de quien caza solo).
                    // Y jugando por su cuenta (v1.269): caza solo.
                    val listoParaApoyar = !a.soloApoyo || enSuPrueba || c?.mapaCerrado != null || c?.atrasado == true || (a.independiente && (c == null || suGrupo(c) == null)) ||
                        a.config?.optJSONObject("postura")?.optString("tipo") == roidle.nucleo.Rol.APOYO.postura
                    // Nunca con una config sin guardar o pendiente, ni probando un canal (como a la principal, v1.278): cazaría con la vieja (la
                    // de adentro de la praça, sin sus ignorados).
                    if (listoParaApoyar && ensayoManual?.ranura != a.ranura && ! (pruebaCanal?.let { it.ranura == a.ranura && it.fase >= 2 } == true) && e.estado.ligado == false && a.paso == Paso.CAZANDO && c != null && !c.sesion.pausadoPorTi && deCaza && !c.sesion.viajando && !c.sesion.enMandado &&
                        !c.sesion.muerto && c.sesion.configSinGuardar == null && !c.sesion.configuracionPendiente && !c.sesion.pruebaCanalPase &&
                        ahoraB - c.ultimoEncender >= 20_000) { c.ultimoEncender = ahoraB; c.sesion.encenderBot() }
                    // Llegaron sus habilidades o su config por primera vez: configurar enseguida.
                    if ((e.estado.skills != null || e.estado.config != null) && c != null && c.ultimoTexto.isEmpty()) c.configurarPronto = true
                }
                is Evento.Mochila -> c?.let {
                    val firma = e.objetos.filter { o -> o.equipado && o.puesto and 0x02L != 0L }.joinToString(",") { o -> "${o.itemId}:${o.puesto}" }
                    if (firma != it.firmaArma) { it.firmaArma = firma; it.configurarPronto = true }
                }
                is Evento.CatalogoListo -> if (ranurasExternas != null) Registro.catalogo = Registro.tr.catalogo(e.catalogo)
                is Evento.MapaActual -> c?.let { it.configurarPronto = true; it.firmaPreferencia = "" }
                is Evento.SacadoDelGrupo -> Preferencias.guardarSacado(this, e.nombre)
                is Evento.Grupo -> c?.let {
                    // Si el líder elegido es este acompañante: quién falta en su grupo y por qué, para el diagnóstico (v1.210), o por qué todavía
                    // no lo tiene (v1.285). Si lleva otro de tus grupos (v1.292), lo de ese grupo queda con ella.
                    if (a.lideraGrupo) {
                        it.sesion.quienFaltaEnElGrupo()?.let { f -> a.faltanEnSuGrupo = f }
                        a.porQueNoHaySuGrupo = it.sesion.porQueNoHayGrupo() ?: ""
                    } else {
                        it.sesion.quienFaltaEnElGrupo()?.let { f -> Registro.faltanEnGrupo = f }
                        it.sesion.porQueNoHayGrupo()?.let { t -> Registro.grupoSinArmar = t }
                    }
                    if (!e.estado.enGrupo) it.firmaPreferencia = ""
                    // Fuera de su prueba de clase (en ella su papel puede adelantarse y lo manda su config; antes esto la devolvía a
                    // «mantener distancia» cada pocos segundos y la config la volvía a «adelantarse» cada minuto).
                    if (a.soloApoyo && it.modoConfigPrueba.isEmpty() && e.estado.enGrupo && it.firmaPreferencia != firmaDe(e.estado, false) && a.paso == Paso.CAZANDO) {
                        it.sesion.preferenciaDeGrupo(false)
                        it.firmaPreferencia = firmaDe(e.estado, false)
                    }
                }
                is Evento.Abate -> c?.let { verificarEventoPase(a.nombre,it.sesion,e) }
                is Evento.Pase -> {
                    c?.let { verificarEventoPase(a.nombre,it.sesion,e) }
                    // Quien juega por su cuenta sin nada que cazar (v1.274): con misiones nuevas en su pase (las del día), lo suyo se vuelve a
                    // elegir; como mucho cada minuto (el pase llega con cada avance).
                    c?.takeIf { it.a.independiente && it.objetivo == null && System.currentTimeMillis() - it.objetivoEn >= 60_000L }?.let { it.objetivoEn = 0L }
                    sesion?.let { pasear(it) }
                }
                // Su curso del Eden avanzó o cambió: el piloto de la principal (que lleva al grupo) lo ve enseguida, sin esperar a
                // que le llegue su propia lista (hasta 30 s o 2 min).
                is Evento.Misiones -> if (!e.nuevas) { c?.misionesRevisadasEn = 0L; sesion?.let { pilotear(it) } }
                // Su Historia cambió (v1.264): su piloto la revisa en el próximo segundo (el paso nuevo de cazar va enseguida al grupo).
                is Evento.Historia -> c?.let { it.misionesRevisadasEn = 0L }
                // El servidor no dejó aceptar o entregar algo (sin vaga, nivel, peso…): su prueba, su Eden y su piloto dejan de insistir un rato.
                is Evento.MisionRechazada -> c?.let {
                    val ahoraR = System.currentTimeMillis()
                    val (n, ultimo) = it.rechazosMision[e.id] ?: (0 to 0L)
                    it.rechazosMision[e.id] = (if (ahoraR - ultimo > roidle.nucleo.PilotoDeMisiones.RECHAZOS_MS) 1 else n + 1) to ahoraR
                    it.pilotoClase?.rechazada(e.id, e.motivo, ahoraR)
                    a.piloto.rechazada(e.id, e.motivo, ahoraR)
                    solaRechazada(it.sesion, e.id)
                }
                // Murió en su prueba de clase: a la tercera en una hora la deja 1 h y avisa. Antes no había tope: revivía, el piloto de
                // la prueba lo mandaba otra vez al mismo mapa y volvía a morir (perdiendo EXP cada vez).
                is Evento.Muerte -> c?.let { cc ->
                    if (cc.pruebaDeClase != null && cc.pruebaDeClase != "mestre" && cc.pilotoClase != null) {
                        val ahoraM = System.currentTimeMillis()
                        cc.muertesPrueba.removeAll { t -> ahoraM - t > 60 * 60_000L }
                        cc.muertesPrueba += ahoraM
                        if (cc.muertesPrueba.size >= 3) {
                            cc.muertesPrueba.clear()
                            soltarPrueba(cc); cc.pruebaPausadaHasta = ahoraM + 60 * 60_000L
                            val mapaNombre = Registro.datos.mapas[e.mapa]?.nombre ?: e.mapa
                            Registro.anotar("[${a.quien()}] Cambio de clase: murió 3 veces en una hora en su prueba ($mapaNombre); la dejo 1 h y sigue " +
                                (if (a.eligeSuMapa) "con lo suyo." else "con el grupo."))
                            avisar(AVISO_CLASE, "${a.nombre}: prueba en pausa", "Murió 3 veces en una hora en $mapaNombre haciendo su prueba de clase. La retoma en 1 h.")
                        }
                    } else try { alMorirAcompanante(cc, e.mapa) } catch (x: Exception) { Registro.anotar("[${a.quien()}] Muerte: ${x.message}") }
                }
                // Lo que el juego dijo de su cuenta (v1.267), como con la principal.
                is Evento.AlertaDeCuenta -> if (e.tipo != roidle.nucleo.TipoDeAlerta.OTRO_LUGAR || a.ranura !in aMano.acompanantes)
                    alertaDeCuenta(e, quienDe(a.nombre, cuenta), a.ranura)
                // Entraste con este acompañante desde el navegador: queda a mano (la app no lo reconecta ni pelea la cuenta).
                is Evento.Detenida -> if (c != null && c.sesion.expulsadaDesdeOtroLugar) h.execute {
                    Registro.anotar("[${a.quien()}] Entraste con esta cuenta desde otro lugar: la dejo a mano hasta «Volver al automático».")
                    soltarAcompanante(a.ranura)
                }
                else -> Unit
            }
        }
        s2.esMapaDeCaza = { m -> Registro.esMapaDeCaza(m) ?: true }
        // Jugando por su cuenta (v1.269), al revivir no vuelve a un mapa donde murió dos veces en una hora (ni al de una misión que su piloto
        // dejó por las muertes): va al siguiente de su última elección de mapa. Si no, adonde murió (lo de siempre).
        s2.destinoTrasMorir = { m -> yo?.takeIf { a.eligeSuMapa }?.let { cc -> destinoPropioTrasMorir(cc, m) } }
        // El canal lo elige el líder; el acompañante solo cuando caza por su cuenta (su prueba de clase sola o sin grupo).
        s2.revisarCanales = true
        s2.tardanEnVolver = { m -> Registro.tardanEnVolver(m) }
        s2.alRechazarVersion = { configLeidaEn = 0L }
        s2.quierePase = Preferencias.paseActivo(this)
        s2.albumAutomatico = Preferencias.albumAutomatico(this)
        s2.datosDelJuego = Registro.datos
        s2.encajarCartas = { haceSolo("equipo", a.nombre) }
        s2.armaConMotor = { Autopiloto.fueraDeLaBuild }
        s2.armaPorCambiar = { Autopiloto.armaPorCambiar(a.nombre) }
        s2.paraMisiones = { id -> Registro.pedidoPorMisiones(id, a.misiones) }
        s2.torreAutomatica = Preferencias.usarTorre(this)
        a.album = s2.album
        s2.codexAutomatico = Preferencias.codexAutomatico(this)
        s2.pesosCodex = { roidle.nucleo.PuntosDelCodex.conAciertoYEsquiva(roidle.nucleo.PuntosDelCodex.pesos(a.rol?.rol, roidle.nucleo.PuntosDelCodex.claseMagica(a.claseId)),
            a.luchador(Registro.datos), monstruosDe(a.mapa, a.config)) }
        // El mapa de casillas para caminar hasta el NPC de la tienda (el mismo que usa la principal). Sin él, caminaba a
        // ciegas en tramos cortos y se rendía («no encontré camino hasta el NPC»): no vendía ni compraba.
        s2.fuenteDeCasillas = casillas
        val comp = Companero(a, s2, r, cuenta)
        yo = comp
        companeros += comp
        Registro.anotar("Grupo: conecto también la cuenta ${ranura + 2} (${cuenta.personaje.ifBlank { roidle.nucleo.Tapar.usuario(cuenta.usuario) }}).")
        s2.iniciar(cuenta, config, System.currentTimeMillis())
    }

    // ── Builds: cada personaje la suya ──────────────────────────────────────────────────────────

    /** La build de [p] (guardada para ese personaje; si no hay, la más parecida a sus atributos). [a] = acompañante; null = principal. */
    /** Lo que ya se anotó de las builds (una vez por personaje y mensaje en cada arranque, no en cada reconexión). */
    private val avisosDeBuild = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private fun aplicarBuild(s: Sesion, p: roidle.nucleo.Personaje, principal: Boolean?, a: Acompanante? = null) {
        val clase = roidle.nucleo.SeguirBuild.CLASES[p.clase]
        val (b, aviso) = Preferencias.resolverBuild(this, p.nombre, clase, p.nivelBase, roidle.nucleo.Atributos(p.str, p.agi, p.vit, p.int, p.dex, p.luk))
        if (aviso != null && avisosDeBuild.add(p.nombre.lowercase() + "|" + aviso)) Registro.anotar(aviso)
        s.seguirBuild(b)
        // Ya renacido, la parte trascendida de la build si la trae (v1.239): sus habilidades y atributos para el bot y la pantalla.
        val sigue = b?.paraClase(p.clase)
        if (a == null) Autopiloto.build = sigue else a.build = sigue
    }

    // ── Moverse juntos ──────────────────────────────────────────────────────────────────────────

    /**
     * Cada acompañante va a donde está el líder, apenas el líder llega (o cada segundo si quedó atrás):
     * con el grupo del juego se teletransporta a él (mismo mapa y canal); si no hay grupo, viaja al mapa.
     * No lo mueve mientras alguno compra, muere o el líder todavía viaja.
     */
    private fun sincronizarGrupo(c: Companero, forzar: Boolean = false) {
        val s2 = c.sesion; val a = c.a
        // Quien juega por su cuenta (v1.269) no sigue a nadie: lo mueve [cazarPorSuCuenta].
        if (a.independiente) return
        // Haciendo su prueba de cambio de clase solo (o con el Mestre): el grupo no lo mueve; solo su tienda. Si el grupo la caza
        // con él, va con el grupo como siempre.
        // Fuera del reparto de EXP: caza por su cuenta para subir (y repone).
        if (c.atrasado) {
            if (a.paso == Paso.CAZANDO && !s2.enMandado && !s2.muerto && !s2.viajando && !irATiendaSiHaceFalta(c)) cazarParaSubir(c)
            return
        }
        // El mapa del líder no le abre: caza por su cuenta (sigue ahí si es de caza y le abre; si no, va a uno que le abra) y repone.
        c.mapaCerrado?.let { cerrado ->
            if (a.paso == Paso.CAZANDO && !s2.enMandado && !s2.muerto && !s2.viajando && !irATiendaSiHaceFalta(c)) cazarDondePueda(c, cerrado)
            return
        }
        if ((c.pruebaDeClase != null && c.pruebaEnGrupo == null) || s2.claseActiva?.terminado == false) {
            if (a.paso == Paso.CAZANDO && !s2.enMandado && !s2.muerto && !s2.viajando) irATiendaSiHaceFalta(c)
            return
        }
        // Con tu principal en el navegador no hay sesión principal: a tu líder lo sigue su coordinador de grupo; aquí
        // solo su tienda (si no, nunca reponía pociones: un sacerdote de apoyo se quedaba sin SP para curar).
        // Sin líder en la app (tu principal en el navegador, el grupo apagado o el líder es otro): aquí solo su tienda, y vuelve
        // sola a cazar. Antes, con el grupo apagado o con otro líder, los acompañantes no iban nunca solos a la tienda.
        val s = sesion
        if (ranurasExternas != null || s == null || !Preferencias.grupo(this).activo || Registro.grupoMiembro) {
            if (a.paso == Paso.CAZANDO && !s2.pruebaCanalPase && !s2.enMandado && !s2.muerto && !s2.viajando) irATiendaSiHaceFalta(c)
            return
        }
        // Con turno en la fila de su praça (dura 1 min), el grupo no lo mueve.
        if (s2.pruebaCanalPase || s2.turnoDePraca != null) return
        if (a.paso != Paso.CAZANDO) return
        // Con la principal reconectando, igual repone (antes se volvía aquí antes de mirar la tienda y nadie compraba pociones).
        if (s.paso != Paso.CAZANDO) { if (!s2.enMandado && !s2.muerto && !s2.viajando) irATiendaSiHaceFalta(c); return }
        // Con el líder en su praça (30–60 min; el grupo no entra), los acompañantes siguen con lo suyo: tienda, munición y
        // volver a cazar adonde vuelve el líder (antes todo esto esperaba a que saliera, y uno que fue a comprar se quedaba
        // en la ciudad con el bot apagado).
        val liderEnPraca = s.regresoDeLaVisita
        if (s2.enMandado || s2.muerto || s2.viajando) return
        // Con el líder ocupado (tienda, refino, viaje), los acompañantes igual reponen: si el refino del líder quedaba trabado,
        // no iban nunca.
        if (liderEnPraca == null && (s.enMandado || s.muerto || s.viajando)) { irATiendaSiHaceFalta(c); return }
        // Si un acompañante necesita tienda, va él solo (vende, compra y vuelve con el líder); el grupo sigue cazando.
        val ahora = System.currentTimeMillis()
        if (irATiendaSiHaceFalta(c)) return
        // Mismo mapa y mismo canal: la EXP del grupo solo se reparte así.
        val lugar = liderEnPraca ?: s.mapaConCanal
        val destino = roidle.nucleo.Lugar.base(lugar)
        if (destino.isBlank() || lugar == s2.mapaConCanal || '@' !in lugar && roidle.nucleo.Lugar.base(s2.mapaConCanal) == destino) { c.intentosSeguir = 0; return }
        // Solo a un mapa de caza: en una ciudad su bot no se puede encender.
        if (Registro.esMapaDeCaza(destino) == false) return
        // Tras 4 intentos sin llegar al mismo lugar (un mapa que su nivel no abre, un canal lleno), cada 5 min en vez de cada 20 s, como
        // el coordinador del grupo de la sesión (antes se reintentaba cada 20 s para siempre).
        if (lugar != c.destinoSeguido) c.intentosSeguir = 0
        if (!forzar && lugar == c.destinoSeguido && ahora - c.ultimoSeguir < (if (c.intentosSeguir >= 4) 300_000L else 20_000L)) return
        c.intentosSeguir++
        if (c.intentosSeguir == 4) Registro.anotar("[${a.quien()}] No logro llegar con el líder a ${Registro.datos.mapas[destino]?.nombre ?: destino} (4 intentos); lo reintento cada 5 min.")
        c.ultimoSeguir = ahora; c.destinoSeguido = lugar
        // El teletransporte lleva al líder del juego: solo sirve si ese es tu personaje principal; si no (p. ej. aún no
        // se pasa la corona), se viaja al mapa directamente.
        val liderDelJuego = (a.grupo ?: Registro.grupo)?.takeIf { it.enGrupo }?.lider?.nombre
        if (liderEnPraca == null && liderDelJuego != null && liderDelJuego.equals(nombrePrincipal, ignoreCase = true)) s2.irAlLiderYa(destino) else s2.viajarYCazar(lugar, null)
    }

    /**
     * Si [c] es el apoyo que quedó fuera del reparto de EXP del grupo (ver [roidle.nucleo.ApoyoAtrasado]): más de 15 niveles por debajo del
     * más alto de los que van con el grupo, con la EXP repartida. O si va muy por encima de quien lleva el grupo y mata ([Companero.arriba]; el
     * que solo apoya se queda, v1.314). Lo dice en el registro al entrar y al volver.
     */
    private fun atrasadoParaElReparto(c: Companero, l: Companero? = null): Boolean {
        // Con su grupo: el de la cuenta del lugar 0 o, desde la v1.292, el que lleva otra de tus acompañantes ([l]), con sus reglas.
        val principal: Int
        val delGrupo: List<Int>
        val expRepartida: Boolean
        val quien: String
        if (l == null) {
            val g = Preferencias.grupo(this)
            if (ConOtroTelefono.enDos && sesion != null && ranurasExternas == null) return fueraPorSuNivel(c)
            if (sesion == null || ranurasExternas != null || !g.activo || Registro.grupoMiembro) { c.arriba = roidle.nucleo.ApoyoAtrasado.Arriba.NO; c.apoyoAparte = false; return false }
            principal = nivelPrincipal()
            // Solo los que van con el grupo del juego (v1.287): sin el que juega por su cuenta ni el desconectado. Antes, con uno por su cuenta
            // 18 niveles arriba, la Acólita que solo apoya salía del grupo y cazaba sola, atacando, a 6 niveles de la principal.
            delGrupo = roidle.nucleo.ApoyoAtrasado.nivelesDelReparto(principal, companeros.filter { it !== c }.map {
                roidle.nucleo.ApoyoAtrasado.Otro(it.a.nivel?.toInt(), it.atrasado, it.a.independiente || juegaPorSuCuenta(it), it.a.paso == Paso.DETENIDO,
                    muyArriba = it.arriba != roidle.nucleo.ApoyoAtrasado.Arriba.NO) })
            expRepartida = g.expRepartida
            quien = nombrePrincipal.ifBlank { "Su líder" }
        } else {
            principal = l.a.nivel?.toInt() ?: return c.atrasado
            delGrupo = roidle.nucleo.ApoyoAtrasado.nivelesDelReparto(principal, seguidoras(l).filter { it !== c }.map {
                roidle.nucleo.ApoyoAtrasado.Otro(it.a.nivel?.toInt(), it.atrasado, false, it.a.paso == Paso.DETENIDO, muyArriba = it.arriba != roidle.nucleo.ApoyoAtrasado.Arriba.NO) })
            expRepartida = l.a.numeroDeGrupo?.let { Preferencias.reparto(this).grupo(it).expRepartida } ?: true
            quien = l.a.quien()
        }
        val nivel = c.a.nivel?.toInt() ?: return c.atrasado
        // El apoyo puro sale con más de 15 abajo solo con la EXP repartida (v1.177). Cualquiera, con más de 30 abajo (el que renació), también
        // con la EXP para quien mata (v1.200: antes esa regla quedaba dentro de la EXP repartida). Con más de 30 por encima de quien lleva el
        // grupo (renació o es nuevo) sale el que mata: en los mapas de nivel 1 mataba todo y nadie ganaba nada. El que solo apoya se queda
        // (v1.314, Angel: «el objetivo es que lo apoye (sin experiencia compartida, que el más nuevo mate y gane exp) hasta tener su nivel»).
        val apoyo = c.a.esApoyoPuro() && expRepartida
        val abajo = roidle.nucleo.ApoyoAtrasado.atrasado(c.atrasado && !c.adelantado, apoyo, nivel, delGrupo)
        val antes = c.arriba
        val sobre = if (abajo) roidle.nucleo.ApoyoAtrasado.Arriba.NO
            else roidle.nucleo.ApoyoAtrasado.arriba(antes, soloApoyaConElGrupo(c, l), expRepartida, nivel, principal, delGrupo)
        val arriba = sobre == roidle.nucleo.ApoyoAtrasado.Arriba.SALE
        val ahora = abajo || arriba
        if (ahora != c.atrasado || arriba != c.adelantado) {
            val mayor = delGrupo.max()
            Registro.anotar("[${c.a.quien()}] " + when {
                arriba -> "$quien, que lleva el grupo, está ${nivel - principal} niveles por debajo (Nv $principal): " +
                    (if (roidle.nucleo.ApoyoAtrasado.cortaElReparto(expRepartida, delGrupo))
                        "conmigo en el grupo el juego deja de repartir la EXP entre los demás (más de ${roidle.nucleo.CoordinadorDeGrupo.DIFERENCIA_MAX} niveles de diferencia)"
                    else "yo también mato, y en sus mapas me llevaría la EXP de lo que necesita para subir (con «Solo apoyo» me quedo apoyando)") +
                    ". Salgo del grupo y cazo en mi nivel hasta quedar a ${roidle.nucleo.ApoyoAtrasado.VUELVE_A} o menos."
                abajo -> "Quedó ${mayor - nivel} niveles por debajo del más alto del grupo (Nv $mayor): fuera del reparto de EXP" +
                    (if (apoyo && mayor - nivel <= roidle.nucleo.ApoyoAtrasado.MUY_ATRAS) ", y como apoyo no mata" else "") +
                    ". Salgo del grupo y cazo por mi cuenta para subir hasta quedar a ${roidle.nucleo.ApoyoAtrasado.VUELVE_A} o menos."
                c.adelantado && sobre == roidle.nucleo.ApoyoAtrasado.Arriba.APOYA -> "Solo apoyo: vuelvo con el grupo aunque $quien, que lo lleva, esté ${nivel - principal} niveles por debajo. No mato, y la EXP de lo que mata es toda suya."
                c.adelantado -> "$quien, que lleva el grupo, ya está a ${nivel - principal} niveles: vuelvo con el grupo."
                else -> "Ya estoy a ${mayor - nivel} niveles del más alto del grupo: vuelvo con el grupo."
            })
            c.mapaParaSubir = null
            // Si era apoyo puro al salir, en las praças se le sigue tratando así (al cazar solo su papel cambia).
            c.apoyoAparte = ahora && (if (c.atrasado) c.apoyoAparte else c.a.esApoyoPuro())
        } else if (sobre == roidle.nucleo.ApoyoAtrasado.Arriba.APOYA && antes != roidle.nucleo.ApoyoAtrasado.Arriba.APOYA)
            Registro.anotar("[${c.a.quien()}] Voy ${nivel - principal} niveles por encima de $quien, que lleva el grupo (Nv $principal), pero solo apoyo: me quedo con el grupo. No mato, y la EXP de lo que mata $quien es toda suya.")
        c.arriba = sobre
        if (!ahora) c.apoyoAparte = false
        return ahora
    }

    /**
     * Si [c] solo apoya con el grupo, para quedarse cuando va muy por encima de quien lo lleva (v1.314, [roidle.nucleo.ApoyoAtrasado.arriba]):
     * lo que dice [apoyaConElGrupo] («Solo apoyo», su papel, de la línea del Acólito su build, o lo era al salir del grupo). Null si todavía no
     * se sabe: sin su papel (al conectarse) o con el de quien caza sola, con quien lleva el grupo ([l]; null = la principal) en su plaza (los
     * papeles se reparten sin ella) o él en su prueba de clase sola. Si no, el Bardo que solo apoya por su build salía del grupo cada vez que
     * la principal entraba a su plaza.
     */
    private fun soloApoyaConElGrupo(c: Companero, l: Companero?): Boolean? {
        if (apoyaConElGrupo(c)) return true
        if (c.atrasado) return false
        val liderEnSuPlaza = if (l != null) l.sesion.regresoDeLaVisita != null else liderEnSuPlazaAhora()
        val pruebaSola = c.pilotoClase != null && c.pruebaDeClase.let { it != null && it != "mestre" } && c.pruebaEnGrupo == null
        return if (c.a.rol == null || liderEnSuPlaza || pruebaSola) null else false
    }

    /**
     * El espacio de las builds de puntos que quiere [s] (v1.244, [roidle.nucleo.VagaDePelea]): el apoyo puro de la línea del Acólito, el de
     * pelea cuando caza sola (por lo que dice [sola]; null = con el grupo) y el de apoyo con el grupo; los demás, ninguno (la app no toca sus
     * espacios). Lo hace su sesión: pausa el bot, cambia (gratis, el juego lo deja una vez por minuto) y vuelve a cazar; los puntos del
     * espacio de pelea, con su build.
     */
    private fun elegirVaga(s: Sesion, clase: Int?, apoyoPuro: Boolean, sola: roidle.nucleo.VagaDePelea.Sola?) {
        val v = roidle.nucleo.VagaDePelea.quiere(clase, apoyoPuro, sola != null)
        s.buildDePelea = if (v != null) roidle.nucleo.VagaDePelea.build else null
        s.porQueLaVaga = roidle.nucleo.VagaDePelea.porQue(v, sola)
        s.vagaQueQuiero = v
    }

    /**
     * Si [c] es el apoyo del grupo, para su espacio de las builds de puntos y su plaza (v1.290, [roidle.nucleo.VagaDePelea.esApoyo]): «Solo
     * apoyo», su papel de ahora o, de la línea del Acólito, su build; o lo era al salir del grupo ([Companero.apoyoAparte]). No depende solo de
     * su papel de ahora, que cazando aparte, por su cuenta o con la principal en su plaza es el de quien caza sola («apoyo y ataque»).
     */
    private fun apoyaConElGrupo(c: Companero): Boolean = c.apoyoAparte ||
        roidle.nucleo.VagaDePelea.esApoyo(c.a.claseId, c.a.build?.id, c.a.soloApoyo, c.a.rol?.rol == roidle.nucleo.Rol.APOYO)

    /**
     * El nombre del mapa donde [c] (null = la principal) usa sus objetos de EXP ahora (v1.264, [Sesion.mapaDeMasExp]); null = no está en él.
     * Con el grupo, el que el autopiloto eligió por la EXP ([Autopiloto.mapaMasExp], de su última vuelta: si es de hace más de 10 min o el
     * autopiloto está apagado, ninguno); el que caza aparte para subir, el suyo ([Companero.mapaParaSubir]); el que juega por su cuenta
     * (v1.269), el que eligió por la EXP ([Companero.mapaPorExp]). La Plaza de EXP la ve la sesión.
     */
    private fun mapaParaLaExp(c: Companero?): String? {
        val actual = roidle.nucleo.Lugar.base(c?.sesion?.mapaConCanal ?: sesion?.mapaConCanal ?: return null)
        if (actual.isBlank()) return null
        val nombre = { m: String -> Registro.datos.mapas[m]?.nombre ?: m }
        if (c != null && c.atrasado) return c.mapaParaSubir?.second?.takeIf { it == actual }?.let(nombre)
        if (c != null && c.a.independiente) return c.mapaPorExp?.takeIf { it == actual && c.mapaDelPiloto == null }?.let(nombre)
        if (c != null && !conElGrupo(c)) return null
        // En el grupo de otro líder o sin la principal en la app, el mapa no lo eligió el autopiloto: ni ella ni los del grupo (v1.278: antes
        // los del grupo seguían con el de la última vuelta). Con el que lleva el otro teléfono (v1.385), sí: si ahí se gana casi tanta como en el mejor.
        if (Registro.grupoMiembro && !ConOtroTelefono.sigue || ranurasExternas != null) return null
        if (Autopiloto.modo == Autopiloto.Modo.APAGADO || System.currentTimeMillis() - Autopiloto.calculadoEn > 10 * 60_000L) return null
        return Autopiloto.mapaMasExp?.takeIf { it == actual }?.let(nombre)
    }

    /**
     * El apoyo atrasado caza por su cuenta para subir: en el mapa de su nivel que le abre y es seguro, con Curar contra no muertos si lo
     * tiene (su config es la de quien caza solo: el que solo apoya también ataca, y con no muertos usa Curar como ataque). Se elige de nuevo
     * al subir de nivel.
     */
    private fun cazarParaSubir(c: Companero) {
        val a = c.a; val s2 = c.sesion
        val nivel = a.nivel?.toInt() ?: return
        val d = Registro.datos; val cat = Registro.catalogo
        // Con el espacio de pelea de las builds de puntos (v1.244) pega con la maza: Curar con INT 1 casi no hiere. El mapa se elige con los
        // atributos que tiene (v1.246): con el cambio al de pelea por hacerse ahí mismo (unos segundos), espera; si ahora no se puede, elige
        // con los de apoyo y otra vez al terminar el cambio. Antes quedaba elegido con los de apoyo hasta el nivel siguiente.
        val pelea = s2.vagaQueQuiero == roidle.nucleo.VagasDeAtributos.PELEA && s2.vagas?.let { roidle.nucleo.VagaDePelea.puedeManejar(it) } == true
        val conPelea = pelea && s2.vagas?.activa == roidle.nucleo.VagasDeAtributos.PELEA
        if (pelea && !conPelea && s2.cambiandoDeEspacio) return
        if (c.subeConPelea != conPelea) { c.subeConPelea = conPelea; c.mapaParaSubir = null }
        val curar = a.skills.any { it.id == 28 && it.nivel > 0 } && !conPelea
        val destino = c.mapaParaSubir?.takeIf { it.first == nivel && it.second?.let { m -> vetado(c, m) } != true }?.second ?: run {
            val yo = a.luchador(d)
            // Sin los mapas donde murió dos veces en una hora (v1.200).
            val abren = roidle.nucleo.PlanificadorDeRuta.mapasPara(nivel, d, cat)
                .filter { roidle.nucleo.AccesoDelGrupo.entran(it, nivel, d, cat) && Registro.esMapaDeCaza(it) == true && !vetado(c, it) }
            val seguros = if (yo == null) emptyList() else abren
                .filter { m -> roidle.nucleo.MotorDeCaza.rendimiento(m, a.enElMapa(yo, m, d), d, cat)?.riesgo?.let { it.orden <= roidle.nucleo.Riesgo.POCIONES.orden } == true }
            // Sin ninguno seguro (v1.200: antes se quedaba quieto donde estuviera, a veces en la ciudad tras revivir): el que abre más bajo,
            // con un aviso por nivel.
            (roidle.nucleo.ApoyoAtrasado.mapaParaSubir(seguros, curar, d) ?: abren.minByOrNull { roidle.nucleo.AccesoDelGrupo.abre(it, d, cat) }?.also {
                if (c.avisoSinMapaParaSubir != nivel) {
                    c.avisoSinMapaParaSubir = nivel
                    Registro.anotar("[${a.quien()}] No encontré un mapa seguro para su nivel ($nivel): cazo en ${d.mapas[it]?.nombre ?: it}, el que abre más bajo.")
                }
            }).also { c.mapaParaSubir = nivel to it }
        } ?: return
        if (roidle.nucleo.Lugar.base(s2.mapaConCanal) == destino) return
        val ahora = System.currentTimeMillis()
        if (ahora - c.ultimoSeguir < 60_000) return
        c.ultimoSeguir = ahora
        val conCurar = curar && roidle.nucleo.ApoyoAtrasado.parteNoMuertos(destino, d) >= 0.4
        Registro.anotar("[${a.quien()}] Para alcanzar al grupo cazo en ${d.mapas[destino]?.nombre ?: destino}" +
            (if (conCurar) " (Curar como ataque contra los no muertos)." else if (conPelea) " (con el espacio de pelea: FUE, DES y AGI, a golpes)." else "."))
        s2.viajarYCazar(destino, null)
    }

    /**
     * El mapa donde está el grupo (el del líder, o adonde vuelve si está en su praça) cuando no abre para el nivel de [c]; null si le abre
     * o si el grupo no lo lleva la app (otro líder, tu principal en el navegador, el grupo apagado).
     */
    private fun mapaDelLiderCerrado(c: Companero, l: Companero? = null): String? {
        // El de su líder: la cuenta del lugar 0 o, desde la v1.292, la acompañante que lleva su grupo ([l]).
        val s = if (l != null) l.sesion else {
            val s0 = sesion ?: return null
            if (ranurasExternas != null || !Preferencias.grupo(this).activo || Registro.grupoMiembro) return null
            s0
        }
        val nivel = c.a.nivel?.toInt() ?: return null
        val lugar = s.regresoDeLaVisita ?: s.mapaConCanal
        val base = roidle.nucleo.Lugar.base(lugar)
        if (base.isBlank() || Registro.esMapaDeCaza(base) != true) return null
        return base.takeIf { roidle.nucleo.AccesoDelGrupo.abre(it, Registro.datos, Registro.catalogo) > nivel }
    }

    /**
     * El mapa del líder no le abre a [c]: caza por su cuenta. Si ya está en un mapa de caza que le abre, sigue ahí (su bot caza solo, con la
     * config de quien caza solo); si no (en la ciudad, tras revivir o un viaje que no llegó), va al último mapa de caza donde estuvo si le
     * abre, o al más seguro para su nivel. Antes intentaba seguir al líder, no entraba y se quedaba parado (sin EXP: así se atrasaba más).
     */
    private fun cazarDondePueda(c: Companero, cerrado: String) {
        val a = c.a; val s2 = c.sesion
        val nivel = a.nivel?.toInt() ?: return
        val d = Registro.datos; val cat = Registro.catalogo
        val aqui = roidle.nucleo.Lugar.base(s2.mapaConCanal)
        val cazaAqui = Registro.esMapaDeCaza(aqui) == true && roidle.nucleo.AccesoDelGrupo.entran(aqui, nivel, d, cat) && !vetado(c, aqui)
        if (c.avisoCerrado != cerrado) {
            c.avisoCerrado = cerrado
            Registro.anotar("[${a.quien()}] No entro a ${d.mapas[cerrado]?.nombre ?: cerrado} con el grupo (abre en Nv ${roidle.nucleo.AccesoDelGrupo.abre(cerrado, d, cat)} y tengo $nivel): " +
                (if (cazaAqui) "sigo cazando aquí" else "voy a cazar donde puedo") + " hasta que el grupo vuelva a un mapa que me abra.")
        }
        if (cazaAqui) return
        val ahora = System.currentTimeMillis()
        if (ahora - c.ultimoSeguir < 60_000) return
        c.ultimoSeguir = ahora
        val ir = c.ultimoMapaDeCaza?.takeIf { it != cerrado && roidle.nucleo.AccesoDelGrupo.entran(it, nivel, d, cat) && !vetado(c, it) }
            ?: a.luchador(d)?.let { yo ->
                roidle.nucleo.PlanificadorDeRuta.mapasPara(nivel, d, cat).filter { roidle.nucleo.AccesoDelGrupo.entran(it, nivel, d, cat) && Registro.esMapaDeCaza(it) == true && !vetado(c, it) }
                    .firstOrNull { m -> roidle.nucleo.MotorDeCaza.rendimiento(m, a.enElMapa(yo, m, d), d, cat)?.riesgo?.let { it.orden <= roidle.nucleo.Riesgo.POCIONES.orden } == true }
            } ?: return
        Registro.anotar("[${a.quien()}] Voy a cazar a ${d.mapas[ir]?.nombre ?: ir} mientras el grupo está en un mapa que no me abre.")
        s2.viajarYCazar(ir, null)
    }

    // ── Por su cuenta (v1.269) ──────────────────────────────────────────────────────────────────

    // ── Tus grupos (v1.292) ─────────────────────────────────────────────────────────────────────
    // Cada cuenta juega en un grupo, sola o no se conecta (Ajustes › Cuentas y grupos, [roidle.nucleo.TusGrupos]). La cuenta del lugar 0 es la
    // que la app lleva con el autopiloto completo: al conectar, la app pone ahí al líder de tu primer grupo ([ponerConductoraEnSuLugar]). Las
    // de su grupo la siguen como siempre ([sincronizarGrupo]); las solas juegan por su cuenta ([cazarPorSuCuenta]); cada uno de los otros grupos
    // lo lleva su líder (elige el mapa con lo que rinde su grupo, [elegirMapaDelGrupo], y caza lo de las misiones de los suyos) y los demás de
    // ese grupo la siguen ([seguirASuLider]).

    /** Con el «líder en navegador» que pediste al conectar (no tu cuenta del lugar 0 a mano): todas van con él, menos las que juegan solas. */
    private fun liderPedido(): Boolean = ranurasExternas != null && !(aMano.principal.isNotBlank() && liderExterno.equals(aMano.principal, ignoreCase = true))

    /** El papel de la cuenta del lugar [lugar] con lo que elegiste en Ajustes › Cuentas y grupos ([roidle.nucleo.TusGrupos.papel]). */
    private fun papelDe(lugar: Int): roidle.nucleo.TusGrupos.Papel =
        roidle.nucleo.TusGrupos.papel(Preferencias.reparto(this), lugar, Credenciales.lugaresGuardados(this))

    /**
     * Cómo juegan tus cuentas ahora, en las palabras de antes de la v1.292 (lo que queda de la pantalla de antes): juntas si hay un grupo, cada
     * una sola si se conectan varias sin grupo, y una sola cuenta si se conecta una.
     */
    private fun modoDeJuego(): roidle.nucleo.ModoDeJuego {
        if (liderPedido()) return roidle.nucleo.ModoDeJuego.JUNTOS
        val r = Preferencias.reparto(this); val cuentas = Credenciales.lugaresGuardados(this)
        return when {
            r.armados(cuentas).isNotEmpty() -> roidle.nucleo.ModoDeJuego.JUNTOS
            r.conectan(cuentas).size > 1 -> roidle.nucleo.ModoDeJuego.CADA_UNO
            else -> roidle.nucleo.ModoDeJuego.SOLO_PRINCIPAL
        }
    }

    /**
     * Si [c] no va con el grupo de la cuenta del lugar 0 (v1.292): juega sola, lleva otro de tus grupos o sigue a la que lo lleva. Con el
     * «líder en navegador» que pediste, todas van con él menos las que pusiste a jugar solas.
     */
    private fun juegaPorSuCuenta(c: Companero): Boolean {
        val lugar = c.a.ranura + 1
        if (liderPedido()) return Preferencias.reparto(this).lugar(lugar) == roidle.nucleo.TusGrupos.SOLA
        val p = papelDe(lugar)
        return !(p is roidle.nucleo.TusGrupos.Papel.Sigue && p.lider == 0)
    }

    /**
     * Pone en [c] su lugar en tus grupos (v1.292): su grupo, si lo lleva ella y a quién sigue. Si la que lo lleva la juegas a mano, la sigue igual
     * sin salir del grupo ([Acompanante.liderAMano], v1.306); si no está conectada en la app por otra cosa, juega sola hasta que vuelva. True si
     * cambió.
     */
    private fun actualizarPapel(c: Companero): Boolean {
        val a = c.a
        var n: Int? = null; var lidera = false; var sigue: Int? = null; var suyaAMano: String? = null
        if (!liderPedido()) when (val p = papelDe(a.ranura + 1)) {
            is roidle.nucleo.TusGrupos.Papel.Lider -> { n = p.grupo; lidera = true }
            // La que lo lleva, conectada en la app: la sigue. La que juegas a mano (v1.306): la sigue igual, como a la principal en el navegador.
            is roidle.nucleo.TusGrupos.Papel.Sigue -> if (p.lider == 0) n = p.grupo
                else companeros.firstOrNull { it.a.ranura == p.lider - 1 && it.a.paso != Paso.DETENIDO }?.let { n = p.grupo; sigue = it.a.ranura }
                    ?: liderAManoDe(p.lider - 1)?.let { n = p.grupo; suyaAMano = it }
            else -> Unit
        }
        if (n == a.numeroDeGrupo && lidera == a.lideraGrupo && sigue == a.sigueA && suyaAMano == a.liderAMano) return false
        a.numeroDeGrupo = n; a.lideraGrupo = lidera; a.sigueA = sigue; a.liderAMano = suyaAMano
        return true
    }

    /**
     * El nombre de la acompañante del lugar [ranura] si la juegas a mano (v1.306): la soltaste o entraste con su cuenta desde otro lugar (el
     * juego la sacó de la app y está por soltarse). Null si la app la lleva o no se sabe su nombre.
     */
    private fun liderAManoDe(ranura: Int): String? {
        val suya = companeros.firstOrNull { it.a.ranura == ranura }
        if (ranura !in aMano.acompanantes && suya?.sesion?.expulsadaDesdeOtroLugar != true) return null
        // El que dio el juego; si ya no está en la app, el de cuando la soltaste; y si no, el de su ranura (solo entonces: se pregunta cada
        // segundo y descifrar la cuenta es lento).
        fun real(n: String?) = n?.trim()?.takeIf { it.isNotBlank() && it.toIntOrNull() == null }
        return real(suya?.a?.nombre) ?: real(Preferencias.nombreAMano(this, ranura)) ?: real(Credenciales.leerAcompanante(this, ranura).personaje)
    }

    /**
     * El grupo y el nombre de la líder de [c] cuando es una de tus acompañantes y la juegas a mano (v1.306), con lo que elegiste en Cuentas y
     * grupos (no con lo que [actualizarPapel] puso en [c]: así vale también justo al soltarla). Null si no.
     */
    private fun suLiderAMano(c: Companero): Pair<Int, String>? {
        if (liderPedido()) return null
        val p = papelDe(c.a.ranura + 1) as? roidle.nucleo.TusGrupos.Papel.Sigue ?: return null
        if (p.lider == 0 || companeros.any { it.a.ranura == p.lider - 1 && it.a.paso != Paso.DETENIDO }) return null
        return liderAManoDe(p.lider - 1)?.let { p.grupo to it }
    }

    /**
     * [c] sigue a la líder de su grupo, que juegas a mano (v1.306, [Acompanante.liderAMano]). Como con la principal en el navegador, a su mapa
     * y canal la lleva su coordinador de grupo ([roidle.nucleo.ConfigDeGrupo.liderExterno]) y el grupo del juego no se toca. Aquí: el espacio
     * de las builds de puntos del grupo (el apoyo, el de apoyo) y su tienda. No elige mapa ni hace sus misiones: el mapa lo eliges tú con
     * la líder. Antes jugaba sola y salía del grupo del juego, y el grupo se deshacía.
     */
    private fun seguirALiderAMano(c: Companero) {
        val a = c.a; val s2 = c.sesion
        // No va con el grupo de la principal: no limita sus mapas ([Acompanante.porSuCuenta]), como la que sigue a otra de tus acompañantes.
        a.porSuCuenta = true; a.aparte = null
        c.atrasado = false; c.arriba = roidle.nucleo.ApoyoAtrasado.Arriba.NO; c.mapaCerrado = null
        val enSuPrueba = enSuPruebaSolo(c)
        s2.noSeguirAlLider = enSuPrueba
        s2.porQueNoSigo = if (enSuPrueba) "estoy en mi prueba de clase" else ""
        elegirVaga(s2, a.claseId, apoyaConElGrupo(c), if (enSuPrueba) roidle.nucleo.VagaDePelea.Sola.POR_SU_CUENTA else null)
        if (a.paso == Paso.CAZANDO && !s2.pruebaCanalPase && !s2.enMandado && !s2.muerto && !s2.viajando) irATiendaSiHaceFalta(c)
    }

    /**
     * Con la líder de su grupo a mano (v1.306): su piloto espera, como el de las que siguen a la principal en el navegador (lo de cazar lo
     * caza el grupo donde lo lleves tú).
     */
    private fun misionesConLiderAMano(c: Companero) {
        val a = c.a
        if (a.cazasDelGrupo.isNotEmpty()) a.cazasDelGrupo = emptyList()
        a.pilotoTextos = emptyMap()
        a.pilotoTexto = if (a.piloto.cola.isEmpty()) "" else "Su piloto espera: a su grupo lo lleva ${a.liderAMano}, que juegas a mano; para que haga lo suyo, ponla a jugar sola."
    }

    /** La que lleva el grupo de [c] cuando es una de tus acompañantes (v1.292); null si no sigue a ninguna. */
    private fun suLider(c: Companero): Companero? = c.a.sigueA?.let { r -> companeros.firstOrNull { it.a.ranura == r && it !== c } }

    /** Las que siguen a [l] (v1.292): conectadas, aunque ahora estén aparte (su plaza, su prueba, cazando aparte por el nivel). */
    private fun seguidoras(l: Companero): List<Companero> =
        if (!l.a.lideraGrupo) emptyList() else companeros.filter { it !== l && it.a.sigueA == l.a.ranura && it.a.paso != Paso.DETENIDO }.sortedBy { it.a.ranura }

    /**
     * El grupo de [c] cuando lo lleva una de tus acompañantes (v1.292): su líder primero y las que la siguen sin cazar aparte por el nivel ni
     * por un mapa que no les abre (las que cuentan para los papeles, los buffs y el mapa del grupo). Null si no va en uno de esos o si queda
     * sola en él.
     */
    private fun suGrupo(c: Companero): List<Companero>? {
        val l = if (c.a.lideraGrupo) c else suLider(c) ?: return null
        val todas = listOf(l) + seguidoras(l).filter { !it.atrasado && it.mapaCerrado == null }
        return todas.takeIf { it.size >= 2 && todas.any { it === c } }
    }

    /** Lo que ignora el grupo que lleva [l] (v1.292): lo de su misión si caza una; si no, lo de su config (como la cuenta del lugar 0 para el suyo). */
    private fun ignoradosDelGrupo(l: Companero): List<Int>? = l.ignorarMision ?: l.a.config?.let { EditarConfig.evitadosDe(it) }

    /**
     * [c] cambió de grupo o de líder sin dejar de jugar aparte del grupo de la cuenta del lugar 0 (v1.292): lo dice en el registro, suelta lo
     * de antes (cazar aparte por el nivel, el mapa elegido, lo que el grupo cazaba para ella y, v1.294, lo del pase, las cartas y el equipo que
     * cazaba) y rehace su config y la de los grupos.
     */
    private fun cambioDeGrupo(c: Companero) {
        val a = c.a
        c.atrasado = false; c.arriba = roidle.nucleo.ApoyoAtrasado.Arriba.NO; c.mapaCerrado = null; c.mapaParaSubir = null; c.avisoCerrado = ""
        c.mapaPropioEn = 0L; c.mapaPropioNivel = 0; c.moverA = null; c.opcionesPropias = emptyList(); c.mapaPorExp = null
        a.mapaPropuesto = null; c.propuestaAvisada = ""
        c.ultimoSeguir = 0L; c.intentosSeguir = 0; c.destinoSeguido = ""
        c.configurarPronto = true; c.firmaPreferencia = ""
        a.cazasDelGrupo = emptyList(); c.espejadas.clear()
        // Lo del pase, las cartas y el equipo que cazaba (para ella o para su grupo de antes, v1.294) se vuelve a elegir con el de ahora; su
        // Goma de Mascar, apagada (la que pasa a seguir a otra ya no pasa por [cazarPorSuCuenta], que la apagaba).
        soltarObjetivo(c, null); c.firmaDeSuObjetivo = ""
        c.sesion.sinBonoDeDrop()
        Registro.anotar("[${a.quien()}] " + queHaceAhora(c) + ".")
        aplicarGrupo()
        companeros.forEach { it.misionesRevisadasEn = 0L }
    }

    /** Lo que hace [c] en tus grupos, para el registro (v1.292). */
    private fun queHaceAhora(c: Companero): String {
        val a = c.a
        val grupo = a.numeroDeGrupo?.let { roidle.nucleo.TusGrupos.nombre(Preferencias.reparto(this), it) }
        return when {
            a.lideraGrupo -> "Llevo $grupo: elijo el mapa del grupo y las demás me siguen"
            a.sigueA != null -> "Voy en $grupo: sigo a ${suLider(c)?.a?.quien() ?: "su líder"}"
            a.liderAMano != null -> "Voy en $grupo: sigo a ${a.liderAMano}, que juegas a mano (sin salir del grupo del juego)"
            !a.independiente -> "Voy en ${grupo ?: "el grupo"}: sigo a ${nombrePrincipal.ifBlank { "su líder" }}"
            a.numeroDeGrupo == null && papelDe(a.ranura + 1).let { it is roidle.nucleo.TusGrupos.Papel.Sigue } ->
                "Juego sola: la que lleva mi grupo no está conectada en la app"
            else -> "Juego sola: elijo mi mapa, hago mis misiones y voy sola a la tienda"
        }
    }

    /**
     * [c] va en un grupo que lleva otra de tus acompañantes ([l], v1.292). Como con el grupo de la cuenta del lugar 0 ([sincronizarGrupo]): va
     * adonde está su líder (mismo mapa y canal: la EXP del grupo solo se reparte así), repone sola en la tienda, caza aparte si quedó fuera
     * del reparto de EXP ([cazarParaSubir]) o si el mapa de su líder no le abre ([cazarDondePueda]) y hace sola su prueba de clase.
     */
    private fun seguirASuLider(c: Companero, l: Companero) {
        val a = c.a; val s2 = c.sesion; val ls = l.sesion
        a.porSuCuenta = true
        val antes = c.atrasado
        c.atrasado = atrasadoParaElReparto(c, l)
        if (c.atrasado != antes) aplicarGrupo()
        c.mapaCerrado = if (c.atrasado) null else mapaDelLiderCerrado(c, l)
        a.aparte = roidle.nucleo.ApoyoAtrasado.aparte(c.atrasado, c.adelantado, c.mapaCerrado != null)
        val enSuPrueba = enSuPruebaSolo(c)
        s2.noSeguirAlLider = enSuPrueba || c.mapaCerrado != null || c.atrasado
        elegirVaga(s2, a.claseId, apoyaConElGrupo(c), when {
            c.atrasado -> roidle.nucleo.VagaDePelea.Sola.ATRASADA
            c.mapaCerrado != null -> roidle.nucleo.VagaDePelea.Sola.MAPA_CERRADO
            else -> null
        })
        s2.porQueNoSigo = when {
            enSuPrueba -> "estoy en mi prueba de clase"
            c.atrasado -> "cazo aparte por el nivel"
            c.mapaCerrado != null -> "el mapa de ${l.a.quien()} (${c.mapaCerrado}) no me abre"
            else -> ""
        }
        // Lo que sube el botín (v1.294): con su grupo buscando las piezas de todas, en el mapa de la salida, lo usan las que pegan (como en el
        // grupo del autopiloto).
        marcarElBono(s2, a.nombre, a.quien(), salidaPropia(l), l.contadosDelGrupo,
            conSuGrupo = a.paso == Paso.CAZANDO && !c.atrasado && c.mapaCerrado == null && !enSuPrueba, nivel = nivelParaLaPlaza(c))
        if (a.paso != Paso.CAZANDO || s2.pruebaCanalPase || s2.turnoDePraca != null) return
        val libre = !s2.enMandado && !s2.muerto && !s2.viajando
        if (c.atrasado) { if (libre && !irATiendaSiHaceFalta(c)) cazarParaSubir(c); return }
        c.mapaCerrado?.let { cerrado -> if (libre && !irATiendaSiHaceFalta(c)) cazarDondePueda(c, cerrado); return }
        if (enSuPrueba || s2.claseActiva?.terminado == false || s2.regresoDeLaVisita != null) { if (libre) irATiendaSiHaceFalta(c); return }
        if (!libre) return
        // Su líder reconectando, muerta, de viaje o en un mandado (fuera de su plaza): repone si hace falta y espera.
        val liderEnPraca = ls.regresoDeLaVisita
        if (l.a.paso != Paso.CAZANDO || (liderEnPraca == null && (ls.enMandado || ls.muerto || ls.viajando))) { irATiendaSiHaceFalta(c); return }
        if (irATiendaSiHaceFalta(c)) return
        val lugar = liderEnPraca ?: ls.mapaConCanal
        val destino = roidle.nucleo.Lugar.base(lugar)
        if (destino.isBlank() || lugar == s2.mapaConCanal || '@' !in lugar && roidle.nucleo.Lugar.base(s2.mapaConCanal) == destino) { c.intentosSeguir = 0; return }
        if (Registro.esMapaDeCaza(destino) == false) return
        val ahora = System.currentTimeMillis()
        if (lugar != c.destinoSeguido) c.intentosSeguir = 0
        if (lugar == c.destinoSeguido && ahora - c.ultimoSeguir < (if (c.intentosSeguir >= 4) 300_000L else 20_000L)) return
        c.intentosSeguir++
        if (c.intentosSeguir == 4) Registro.anotar("[${a.quien()}] No logro llegar con ${l.a.quien()} a ${Registro.datos.mapas[destino]?.nombre ?: destino} (4 intentos); lo reintento cada 5 min.")
        c.ultimoSeguir = ahora; c.destinoSeguido = lugar
        // El teletransporte lleva al líder del grupo del juego: solo si es ella.
        val liderDelJuego = a.grupo?.takeIf { it.enGrupo }?.lider?.nombre
        if (liderEnPraca == null && liderDelJuego != null && liderDelJuego.equals(l.a.nombre, ignoreCase = true)) s2.irAlLiderYa(destino) else s2.viajarYCazar(lugar, null)
    }

    /** Si [c] hace ahora su prueba de cambio de clase él solo (no con el grupo, ni el Maestro de la clase). */
    private fun enSuPruebaSolo(c: Companero): Boolean = c.pilotoClase != null && c.pruebaDeClase.let { it != null && it != "mestre" } && c.pruebaEnGrupo == null

    /**
     * [c] pasa a jugar por su cuenta (v1.269) o vuelve con el grupo: lo dice en el registro, suelta lo del grupo (lo que el grupo cazaba para
     * él, el apoyo atrasado, el mapa cerrado) o lo de jugar solo (sus cursos del Eden en su piloto, lo que ignoraba por sus misiones), y rehace
     * su config y la del grupo.
     */
    private fun cambioPorSuCuenta(c: Companero, indep: Boolean) {
        val a = c.a
        a.independiente = indep
        a.porSuCuenta = indep
        c.atrasado = false; c.arriba = roidle.nucleo.ApoyoAtrasado.Arriba.NO; c.mapaCerrado = null; c.mapaParaSubir = null; c.avisoCerrado = ""
        c.apoyoAparte = indep && (a.esApoyoPuro() || c.apoyoAparte)
        c.mapaPropioEn = 0L; c.mapaPropioNivel = 0; c.moverA = null; c.destinoPropio = null; c.opcionesPropias = emptyList(); c.mapaPorExp = null
        a.mapaPropuesto = null; a.mapaPropioTexto = ""; c.propuestaAvisada = ""
        c.mapaDelPiloto = null; c.cazaPiloto = ""
        // Lo suyo (v1.274: su equipo, sus cartas, su pase) se vuelve a elegir; con el grupo, lo caza el piloto de la principal.
        olvidarObjetivo(c); c.firmaDeSuObjetivo = ""
        c.ultimoSeguir = 0L; c.intentosSeguir = 0; c.destinoSeguido = ""
        c.configurarPronto = true; c.firmaPreferencia = ""
        if (indep) {
            // Sola, llevando otro de tus grupos o siguiendo a la que lo lleva (v1.292).
            Registro.anotar("[${a.quien()}] ${queHaceAhora(c)}.")
            // Lo suyo que cazaba el grupo deja el piloto de la principal (ahora lo caza él) y su prueba de clase la hace solo.
            c.pruebaEnGrupo = null
            a.cazasDelGrupo = emptyList()
            // Lo que su piloto hacía junto con la principal sigue en su piloto, ahora como suyo: ya no sale cuando ella lo deja.
            c.espejadas.clear()
        } else {
            Registro.anotar("[${a.quien()}] Vuelvo con el grupo: sigo a ${nombrePrincipal.ifBlank { "su líder" }} y el grupo caza conmigo lo de mis misiones.")
            // Sus cursos del Eden vuelven a ir con el grupo (la principal lo lleva a cazarlos): salen de su piloto.
            c.edenEnSuPiloto.forEach { a.piloto.quitar(it) }; c.edenEnSuPiloto.clear()
            // Con el grupo, su config se arma con lo que ignora la principal: lo que ignoraba por sus misiones ya no se devuelve.
            if (a.nombre.isNotBlank()) Preferencias.guardarEvitarAntesDelPiloto(this, a.nombre, null)
            c.ignorarMision = null
            c.muertesMision.clear()
        }
        aplicarGrupo()
        sesion?.let { pilotear(it) }
    }

    /**
     * Quien juega por su cuenta (v1.269) caza en su mapa: el que le fijaste, el de su misión (lo mueve su piloto) o el que elige la app para
     * él ([elegirMapaPropio]): cada 10 min, al subir de nivel y en seguida si está en una ciudad, en un mapa que no le abre o donde murió dos
     * veces en una hora. Con el autopiloto en «Automático» se cambia sola (no antes de media hora en un mapa, o de 10 min si el otro rinde mucho
     * más, salvo esas urgencias); en «Me
     * pregunta» o apagado lo propone en su ficha («Ir»), y sola solo sale de una urgencia. Antes de cazar, repone sola en la tienda. Desde la
     * v1.274, antes que su mapa caza lo suyo ([cazarSuObjetivo]): las piezas de su build, las cartas que le faltan y su pase.
     */
    private fun cazarPorSuCuenta(c: Companero) {
        val a = c.a; val s2 = c.sesion
        // Su Goma de Mascar (v1.274) solo buscando sus piezas en su mapa: fuera de ahí (de viaje, en la tienda, muerto) o sin piezas que
        // buscar, no (v1.294: así tampoco queda encendida la del grupo que seguía).
        val buscando = c.objetivo
        if (buscando == null || buscando.tipo != roidle.nucleo.CazaPorSuCuenta.Tipo.EQUIPO || a.paso != Paso.CAZANDO ||
            roidle.nucleo.Lugar.base(s2.mapaConCanal) != buscando.mapa.mapa) s2.sinBonoDeDrop()
        if (a.paso != Paso.CAZANDO || s2.enMandado || s2.muerto || s2.viajando || s2.pruebaCanalPase || s2.turnoDePraca != null) return
        if (s2.regresoDeLaVisita != null || s2.claseActiva?.terminado == false) return
        if (irATiendaSiHaceFalta(c)) { pausarObjetivo(c); return }
        val d = Registro.datos
        fun nombre(m: String) = d.mapas[m]?.nombre ?: m
        // Su prueba de clase (la hace solo) y lo que caza su piloto de misiones mandan sobre su mapa (y sobre lo suyo, que espera).
        if (enSuPruebaSolo(c)) { pausarObjetivo(c); a.mapaPropioTexto = "Hace su prueba de clase; después vuelve a su mapa."; return }
        // Llevando un grupo con las suyas conectadas, lo del pase, las cartas y el equipo es de todo su grupo (v1.294; en la v1.292 esperaba):
        // si cambian las que van con ella, se vuelve a elegir.
        val conSuGrupo = a.lideraGrupo && seguidoras(c).isNotEmpty()
        val firma = conQuienesLoSuyo(c).drop(1).joinToString(",") { it.a.ranura.toString() }
        if (firma != c.firmaDeSuObjetivo) {
            c.firmaDeSuObjetivo = firma
            if (c.objetivo != null) soltarObjetivo(c, if (firma.isEmpty()) "ya no lleva a nadie: lo vuelvo a elegir para ella sola"
                else "cambiaron las de su grupo: lo vuelvo a elegir para todas") else c.objetivoEn = 0L
        }
        c.mapaDelPiloto?.let { m ->
            // Lo de relleno de su piloto (v1.276: su Jornada, sus contratos repetidos) cede a lo suyo: si tiene su equipo o su pase por cazar, va
            // primero (su piloto lo ve en su vuelta y espera). Sus cartas no (v1.277): van aparte, después de sus misiones, y esperan; lo suyo se
            // sigue revisando (si le aparece algo del pase, va antes que lo de relleno).
            if (!a.piloto.ocupado && a.piloto.enRelleno) {
                val ahora = System.currentTimeMillis()
                if (c.objetivo?.tipo?.antesQueElRelleno == false) revisarSuObjetivo(c, ahora)
                else if (cazarSuObjetivo(c, roidle.nucleo.Lugar.base(s2.mapaConCanal), ahora) && c.objetivo != null) return
            }
            pausarObjetivo(c); a.mapaPropioTexto = "Caza lo de su misión en ${nombre(m)}; después vuelve a su mapa."; return
        }
        val ahora = System.currentTimeMillis()
        val aqui = roidle.nucleo.Lugar.base(s2.mapaConCanal)
        a.mapaFijado?.let { f ->
            // Lo fijaste: tampoco lo mueven su equipo, sus cartas ni su pase (v1.274).
            if (c.objetivo != null) soltarObjetivo(c, "le fijaste ${nombre(f)}")
            a.mapaPropuesto = null; c.moverA = null; c.destinoPropio = f
            val esperan = when {
                conQuienesLoSuyo(c).none { o -> haceSolo("pase", o.a.nombre) || haceSolo("cartas", o.a.nombre) || haceSolo("farmeo", o.a.nombre) } -> ""
                c.firmaDeSuObjetivo.isNotEmpty() -> " Lo de su grupo (el pase, las cartas, el equipo) espera."
                else -> " Lo suyo (su pase, sus cartas, su equipo) espera."
            }
            a.mapaPropioTexto = "Lo fijaste: se queda en ${nombre(f)} hasta que lo sueltes.$esperan"
            // Sus objetos de EXP, en el mapa que le fijaste si tiene un bono que aprovechar (v1.278: antes, con el mapa fijado, no se usaban).
            c.mapaPorExp = f.takeIf { roidle.nucleo.BonoDeExp.quiereMasExp(a.mochila, a.estados.keys,
                roidle.nucleo.BonoDeExp.baseSirve(a.parametro("EXP base siguiente"), a.nivel?.toInt()), roidle.nucleo.BonoDeExp.claseSirve(a.parametro("EXP de clase siguiente"))) }
            if (aqui != f && ahora - c.ultimoSeguir >= 90_000) {
                c.ultimoSeguir = ahora
                Registro.anotar("[${a.quien()}] Voy a ${nombre(f)}, el mapa que le fijaste.")
                s2.viajarYCazar(f, null)
            }
            return
        }
        // Su equipo, su pase y sus cartas (v1.274; desde la v1.277 las cartas al final; v1.294: llevando un grupo, los de todas), antes que su mapa.
        if (cazarSuObjetivo(c, aqui, ahora)) return
        // Sin nada de eso ni una misión que cazar, lo que ignoraba vuelve a como estaba (si lo cambió lo suyo).
        if (!a.piloto.activo) devolverEvitadosAcompanante(c)
        c.moverA?.let { (m, razon) ->
            c.moverA = null
            if (m != aqui) { irAMapaPropio(c, m, razon); return }
        }
        val nivel = a.nivel?.toInt() ?: return
        // Con su grupo (v1.292), el mapa tiene que abrirle también a la de menor nivel; se vuelve a elegir cuando sube cualquiera.
        val delGrupo = if (conSuGrupo) seguidoras(c).filter { !it.atrasado }.mapNotNull { it.a.nivel?.toInt() } else emptyList()
        val nivelMin = (delGrupo + nivel).min()
        val firmaNiveles = (delGrupo + nivel).sum() * 100 + delGrupo.size
        val urgente = Registro.esMapaDeCaza(aqui) != true || vetado(c, aqui) || !roidle.nucleo.AccesoDelGrupo.entran(aqui, nivelMin, d, Registro.catalogo)
        // También en cuanto se cumple lo que espera para ir al que le conviene (v1.357: iba en la cuenta siguiente, hasta 10 min después).
        val yaPuedeIr = a.mapaPropuesto != null && Autopiloto.modo == Autopiloto.Modo.AUTO && ahora >= c.cambiaDesde
        val toca = c.mapaPropioEn == 0L || firmaNiveles != c.mapaPropioNivel || ahora - c.mapaPropioEn >= 10 * 60_000L ||
            ((urgente || yaPuedeIr) && ahora - c.mapaPropioEn >= 60_000L)
        if (!toca || c.calculandoMapa) return
        c.mapaPropioEn = ahora; c.mapaPropioNivel = firmaNiveles
        pedirMapaPropio(c, aqui, urgente)
    }

    /** El cálculo del mapa de quien juega por su cuenta (v1.269): de a uno y fuera del hilo de las sesiones (simular los mapas tarda). */
    private val calculoPropio = Executors.newSingleThreadExecutor { r -> Thread(r, "mapa-propio").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } }

    /**
     * Pide la elección de mapa de [c] ([elegirMapaPropio]): lo de él se lee aquí, en el hilo de las sesiones; la simulación corre aparte y lo
     * elegido vuelve a este hilo ([aplicarMapaPropio]).
     */
    private fun pedirMapaPropio(c: Companero, aqui: String, urgente: Boolean) {
        val a = c.a
        val d = Registro.datos
        val yo = a.luchador(d) ?: run { a.mapaPropioTexto = "Elige su mapa cuando lleguen sus números (nivel, atributos y HP)."; return }
        val cfg = a.config
        // Lo que ignora él (lo de antes de su piloto, si lo está cambiando una misión).
        val evitar = (a.nombre.takeIf { it.isNotBlank() }?.let { Preferencias.evitarAntesDelPiloto(this, it) } ?: cfg?.let { EditarConfig.evitadosDe(it) }.orEmpty()).toSet()
        val pocion = roidle.nucleo.Pociones.de(cfg?.let { EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty(), d)
        val hab = a.habilidades(d)
        val sp = a.spMax()
        val porExp = roidle.nucleo.BonoDeExp.quiereMasExp(a.mochila, a.estados.keys,
            roidle.nucleo.BonoDeExp.baseSirve(a.parametro("EXP base siguiente"), yo.nivel), roidle.nucleo.BonoDeExp.claseSirve(a.parametro("EXP de clase siguiente")))
        val misiones = a.misiones
        val mochila = a.mochila
        val zeny = a.parametro("Zeny")
        val ahora = System.currentTimeMillis()
        val vetados = c.mapasVetados.filterValues { it > ahora }.keys.toSet()
        // Llevando un grupo (v1.292): el mapa del grupo, con lo que rinde el grupo entero (sus números, sus papeles y los buffs que se dan) y
        // que abre para todas las suyas (también la que ahora está en su plaza o en su prueba: va a volver). Sin los números de ninguna, el suyo.
        val suyas = if (a.lideraGrupo) seguidoras(c).filter { !it.atrasado } else emptyList()
        val miembros = if (suyas.isEmpty()) null else Autopiloto.miembrosDe(a, suyas.map { it.a })
        val delGrupo = miembros?.let { m ->
            ParaElMapaDelGrupo(m, (suyas.mapNotNull { it.a.nivel?.toInt() } + yo.nivel).min(),
                a.numeroDeGrupo?.let { Preferencias.reparto(this).grupo(it).expRepartida } ?: true,
                listOf(misiones) + suyas.map { it.a.misiones },
                (listOf(a.nombre) + suyas.map { it.a.nombre }).mapNotNull { Autopiloto.precioZenyDe(it) }.takeIf { it.isNotEmpty() }?.average(),
                suyas.toSet())
        }
        val h = hilo ?: return
        c.calculandoMapa = true
        val pedido = Runnable {
            if (delGrupo == null) Autopiloto.otrosGruposAqui.remove(c.a.ranura)
            val r = try { if (delGrupo != null) elegirMapaDelGrupo(c, delGrupo, evitar, vetados, aqui, urgente)
                    else elegirMapaPropio(c, yo, evitar, pocion, hab, sp, porExp, misiones, vetados, aqui, urgente, mochila, zeny) }
                catch (e: Throwable) { MapaElegido(null, emptyList(), "no pude elegir su mapa (${e.javaClass.simpleName})", false) }
            if (!alHilo(h) { c.calculandoMapa = false; if (c in companeros) aplicarMapaPropio(c, r, urgente) }) c.calculandoMapa = false
        }
        try { calculoPropio.execute(pedido) } catch (e: java.util.concurrent.RejectedExecutionException) { c.calculandoMapa = false }
    }

    /**
     * Lo que eligió [elegirMapaPropio]: el mapa (null = ninguno conviene), los mapas del mejor al peor, por qué, si fue por la EXP y lo que tiene que
     * llevar en el de ahora para cambiarlo ([roidle.nucleo.EleccionDeMapa.espera]).
     */
    private class MapaElegido(val mapa: String?, val ranking: List<String>, val texto: String, val porExp: Boolean,
                              val espera: Long = roidle.nucleo.EleccionDeMapa.ENTRE_CAMBIOS_MS)

    /**
     * El mapa para [c], que juega por su cuenta (v1.269, [roidle.nucleo.MapaPropio]): como el autopiloto con la principal sola, con lo que
     * rinde él (sus números, sus habilidades, sus pociones, lo que ignora) en los mapas de su nivel que le abren, sin los de riesgo ni donde
     * murió dos veces en la última hora, con su Jornada y, si tiene un bono de EXP, por la EXP. Un mapa donde ya caza (o va) otro de tus
     * personajes vale menos (se repartirían los monstruos). Corre fuera del hilo de las sesiones: no toca la sesión.
     */
    private fun elegirMapaPropio(c: Companero, yo: roidle.nucleo.Luchador, evitar: Set<Int>, pocion: roidle.nucleo.Pocion, hab: List<roidle.nucleo.HabilidadOfensiva>,
                                 sp: Int, porExp: Boolean, misiones: roidle.nucleo.ListaDeMisiones?, vetados: Set<String>, aqui: String, urgente: Boolean,
                                 mochila: List<roidle.nucleo.EnMochila>, zeny: Long?): MapaElegido {
        val d = Registro.datos; val cat = Registro.catalogo; val cal = Registro.calibracion
        val nivel = yo.nivel
        fun nivelDelMapa(m: String): Int? = cat?.mapa(m)?.nivelMedio?.takeIf { it > 0 }?.toInt() ?: d.mapas[m]?.abre
        val jornada = roidle.nucleo.Jornada.pendientes(misiones) { nivelDelMapa(it) }
        val aquiCaza = aqui.isNotBlank() && Registro.esMapaDeCaza(aqui) == true
        val mapas = (roidle.nucleo.PlanificadorDeRuta.mapasPara(nivel, d, cat) + listOfNotNull(aqui.takeIf { aquiCaza })).distinct()
            .filter { it !in vetados && Registro.esMapaDeCaza(it) == true && roidle.nucleo.AccesoDelGrupo.entran(it, nivel, d, cat) }
        // En cada mapa, con la munición que la app le pondría ahí (v1.357).
        val solo = roidle.nucleo.CazaEnGrupo.Miembro(c.a.quien(), yo, habilidades = hab, spMax = sp, pocion = pocion, mochila = mochila, zeny = zeny)
        fun yoEn(m: String) = solo.en(m, d, evitar).yo
        val rends = mapas.mapNotNull { m -> roidle.nucleo.MotorDeCaza.rendimiento(m, yoEn(m), d, cat, evitar, pocion, cal, null, hab, sp) }
            .filter { it.riesgo.orden <= roidle.nucleo.Riesgo.POCIONES.orden }
        fun jornadaHora(r: roidle.nucleo.Rendimiento): Double {
            val spawn = d.mapas[r.mapa]?.spawn.orEmpty().mapNotNull { (id, n) -> d.monstruo(id, r.mapa)?.let { it to n } }
            return roidle.nucleo.Jornada.expHora(jornada[r.mapa], r.abatesHora, roidle.nucleo.Jornada.partes(spawn, evitar))
        }
        // El zeny, a lo que vale en su plan a largo plazo (v1.272; sin plan, lo de siempre).
        val expPorZeny = Autopiloto.precioZenyDe(c.a.nombre)
        val valorados = rends.map { r -> r to roidle.nucleo.BonoDeExp.valorDelMapa(r.zenyHora, r.expHora, jornadaHora(r), 0.0, porExp, expPorZeny) }
            .sortedByDescending { it.second }.let { l -> roidle.nucleo.EleccionDeMapa.conLaDeAhora(l, aqui) { it.first.mapa } }
        val candidatos = valorados.map { (r, v) ->
            roidle.nucleo.MapaPropio.Candidato(r.mapa, v, roidle.nucleo.SimuladorDeRiesgo.simular(r, yoEn(r.mapa), d, pocion, 50, horas = 6.0)?.muertesPorHora ?: 0.0)
        }
        val otros = otrosMios(c)
        val dec = roidle.nucleo.MapaPropio.elegir(candidatos, aqui.takeIf { aquiCaza && it !in vetados }, otros)
            ?: return MapaElegido(null, emptyList(), if (rends.isEmpty()) "no encontré un mapa seguro para su nivel ($nivel)" else "ningún mapa le conviene ahora", porExp)
        val ranking = dec.opciones.sortedByDescending { it.valor }.map { it.mapa }
        val r = valorados.first { it.first.mapa == dec.mapa }.first
        val extra = listOfNotNull(
            if (porExp) "por la EXP: tiene un bono de EXP para aprovechar" else null,
            jornada[dec.mapa]?.let { roidle.nucleo.Jornada.texto(it) },
            otros[dec.mapa]?.takeIf { it > 0 }?.let { "con $it de tus personajes ahí" },
            if (urgente && !aquiCaza) "estaba fuera de un mapa de caza" else null,
        )
        val texto = "≈ ${"%,d".format(r.expHora.toLong())} EXP y ${"%,d".format(r.zenyHora.toLong())} z por hora" +
            (if (extra.isEmpty()) "" else " (" + extra.joinToString("; ") + ")")
        return MapaElegido(dec.mapa, ranking, texto, porExp, roidle.nucleo.EleccionDeMapa.espera(dec, aqui))
    }

    /** Lo del grupo que lleva una acompañante para elegir su mapa (v1.292), leído en el hilo de las sesiones. */
    private class ParaElMapaDelGrupo(val miembros: List<roidle.nucleo.CazaEnGrupo.Miembro>, val nivelMin: Int, val expRepartida: Boolean,
                                     val misiones: List<roidle.nucleo.ListaDeMisiones?>, val expPorZeny: Double?, val suyas: Set<Companero>)

    /**
     * El mapa del grupo que lleva [c] (v1.292): como el autopiloto elige el del grupo de la cuenta del lugar 0, con lo que rinde el grupo
     * entero ([roidle.nucleo.CazaEnGrupo]: la EXP de cada uno, repartida con el bono del grupo si nadie está a más de 15 niveles, el zeny y el
     * riesgo con el tanque y las curas), la Jornada de todas y lo que ignora su líder, en los mapas que abren para la de menor nivel. Un mapa
     * donde ya caza otro de tus personajes de fuera del grupo vale menos. Corre fuera del hilo de las sesiones.
     */
    private fun elegirMapaDelGrupo(c: Companero, g: ParaElMapaDelGrupo, evitar: Set<Int>, vetados: Set<String>, aqui: String, urgente: Boolean): MapaElegido {
        val d = Registro.datos; val cat = Registro.catalogo; val cal = Registro.calibracion
        fun nivelDelMapa(m: String): Int? = cat?.mapa(m)?.nivelMedio?.takeIf { it > 0 }?.toInt() ?: d.mapas[m]?.abre
        val jornadas = g.misiones.map { roidle.nucleo.Jornada.pendientes(it) { m -> nivelDelMapa(m) } }
        val aquiCaza = aqui.isNotBlank() && Registro.esMapaDeCaza(aqui) == true
        val niveles = g.miembros.map { it.yo.nivel }
        val mapas = (roidle.nucleo.PlanificadorDeRuta.mapasPara(niveles.min(), d, cat) + roidle.nucleo.PlanificadorDeRuta.mapasPara(niveles.max(), d, cat) +
            listOfNotNull(aqui.takeIf { aquiCaza })).distinct()
            .filter { it !in vetados && Registro.esMapaDeCaza(it) == true && roidle.nucleo.AccesoDelGrupo.entran(it, g.nivelMin, d, cat) }
        fun jornadaHora(r: roidle.nucleo.CazaEnGrupo.Resultado): Double {
            val spawn = d.mapas[r.mapa]?.spawn.orEmpty().mapNotNull { (id, n) -> d.monstruo(id, r.mapa)?.let { it to n } }
            val partes = roidle.nucleo.Jornada.partes(spawn, evitar)
            return jornadas.sumOf { roidle.nucleo.Jornada.expHora(it[r.mapa], r.abatesHora, partes) }
        }
        val todos = mapas.mapNotNull { m -> roidle.nucleo.CazaEnGrupo.rendimiento(m, g.miembros, d, cat, g.expRepartida, cal, evitar) }
        // Lo que le toca a cada una aquí, para la pantalla (como el grupo de la cuenta del lugar 0; con cualquier riesgo).
        val aquiRinde = if (aquiCaza) todos.firstOrNull { it.mapa == aqui } ?: roidle.nucleo.CazaEnGrupo.rendimiento(aqui, g.miembros, d, cat, g.expRepartida, cal, evitar) else null
        if (aquiRinde != null) Autopiloto.otrosGruposAqui[c.a.ranura] = aquiRinde to System.currentTimeMillis() else Autopiloto.otrosGruposAqui.remove(c.a.ranura)
        val rends = todos.filter { it.riesgo.orden <= roidle.nucleo.Riesgo.POCIONES.orden }
        val valorados = rends.map { r -> r to roidle.nucleo.BonoDeExp.valorDelMapa(r.zenyHoraGrupo, r.expHora.values.sum(), jornadaHora(r), 0.0, false, g.expPorZeny) }
            .sortedByDescending { it.second }.let { l -> roidle.nucleo.EleccionDeMapa.conLaDeAhora(l, aqui) { it.first.mapa } }
        val candidatos = valorados.map { (r, v) -> roidle.nucleo.MapaPropio.Candidato(r.mapa, v) }
        val otros = otrosMios(c, g.suyas)
        val dec = roidle.nucleo.MapaPropio.elegir(candidatos, aqui.takeIf { aquiCaza && it !in vetados }, otros)
            ?: return MapaElegido(null, emptyList(), if (rends.isEmpty()) "no encontré un mapa seguro para su grupo (la de menor nivel: ${g.nivelMin})"
                else "ningún mapa le conviene ahora al grupo", false)
        val ranking = dec.opciones.sortedByDescending { it.valor }.map { it.mapa }
        val r = valorados.first { it.first.mapa == dec.mapa }.first
        val cuantas = g.miembros.size
        val extra = listOfNotNull(
            if (r.repartida) "EXP repartida" else if (g.expRepartida) "sin repartir: se llevan más de ${roidle.nucleo.CoordinadorDeGrupo.DIFERENCIA_MAX} niveles" else null,
            otros[dec.mapa]?.takeIf { it > 0 }?.let { "con $it de tus personajes de fuera del grupo ahí" },
            if (urgente && !aquiCaza) "estaba fuera de un mapa de caza" else null,
        )
        val texto = "≈ ${"%,d".format(r.expHora.values.sum().toLong())} EXP y ${"%,d".format(r.zenyHoraGrupo.toLong())} z por hora entre las $cuantas del grupo" +
            (if (extra.isEmpty()) "" else " (" + extra.joinToString("; ") + ")")
        return MapaElegido(dec.mapa, ranking, texto, false, roidle.nucleo.EleccionDeMapa.espera(dec, aqui))
    }

    /**
     * Cuántos de tus otros personajes cazan (o van a cazar) en cada mapa, sin [c] ni [sin] (v1.292: las de su grupo, que van con ella): la
     * cuenta del lugar 0 y las demás acompañantes conectadas (la que juega por su cuenta, en el mapa que eligió). Lee solo lo que se puede leer
     * desde otro hilo.
     */
    private fun otrosMios(c: Companero, sin: Set<Companero> = emptySet()): Map<String, Int> {
        val l = ArrayList<String>()
        if (sesion != null && Registro.paso == Paso.CAZANDO) l += roidle.nucleo.Lugar.base(Registro.mapaActual)
        for (o in companeros) {
            if (o === c || o in sin || o.a.paso == Paso.DETENIDO) continue
            l += (if (o.a.independiente) o.destinoPropio else null) ?: roidle.nucleo.Lugar.base(o.a.mapa)
        }
        return l.filter { it.isNotBlank() && Registro.esMapaDeCaza(it) == true }.groupingBy { it }.eachCount()
    }

    /**
     * Lo que eligió [elegirMapaPropio] para [c] (en el hilo de las sesiones): se queda, se cambia (en cuanto esté libre: [cazarPorSuCuenta])
     * o lo propone. Con el autopiloto en «Me pregunta», un aviso por mapa propuesto.
     */
    private fun aplicarMapaPropio(c: Companero, r: MapaElegido, urgente: Boolean) {
        val a = c.a
        if (!a.independiente || a.mapaFijado != null || c.mapaDelPiloto != null || enSuPruebaSolo(c)) return
        val nombre = { m: String -> Registro.datos.mapas[m]?.nombre ?: m }
        c.opcionesPropias = r.ranking
        // Cazando lo suyo (v1.274: su equipo, una carta, su pase), su mapa espera; el ranking queda para comparar lo del pase.
        if (c.objetivo != null) return
        c.mapaPorExp = r.mapa?.takeIf { r.porExp }
        val aqui = roidle.nucleo.Lugar.base(c.sesion.mapaConCanal)
        val m = r.mapa
        if (m == null) { a.mapaPropuesto = null; a.mapaPropioTexto = r.texto.replaceFirstChar { it.uppercase() } + "."; return }
        if (m == aqui) { a.mapaPropuesto = null; c.destinoPropio = m; a.mapaPropioTexto = "Caza en ${nombre(m)}: ${r.texto}."; return }
        // Media hora en cada mapa; 10 min si el otro rinde mucho más (v1.357), menos en el que le pusiste tú.
        val espera = if (c.cambioAMano) roidle.nucleo.EleccionDeMapa.ENTRE_CAMBIOS_MS else r.espera
        if (urgente || (Autopiloto.modo == Autopiloto.Modo.AUTO && System.currentTimeMillis() - c.cambioPropioEn >= espera)) {
            c.moverA = m to r.texto
            return
        }
        c.cambiaDesde = c.cambioPropioEn + espera
        a.mapaPropuesto = m
        c.destinoPropio = aqui.takeIf { Registro.esMapaDeCaza(it) == true }
        a.mapaPropioTexto = if (Autopiloto.modo == Autopiloto.Modo.AUTO)
            "Le conviene ${nombre(m)} (${r.texto}): se cambia sola cuando lleve ${if (espera < roidle.nucleo.EleccionDeMapa.ENTRE_CAMBIOS_MS)
                "${espera / 60_000} min" else "media hora"} en este mapa."
            else "Le conviene ${nombre(m)}: ${r.texto}. Llévala con «Ir»."
        if (Autopiloto.modo == Autopiloto.Modo.CONFIRMAR && c.propuestaAvisada != m) {
            c.propuestaAvisada = m
            avisar(AVISO_MAPA_PROPIO + a.ranura, "${a.quien()}: otro mapa", "Le conviene ${nombre(m)} (${r.texto}). Llévala con «Ir» en su ficha.")
        }
    }

    /** [c] va a [mapa] (su elección de mapa o lo pediste) y caza ahí; [razon], para el registro y su ficha. */
    private fun irAMapaPropio(c: Companero, mapa: String, razon: String) {
        val a = c.a
        val nombre = Registro.datos.mapas[mapa]?.nombre ?: mapa
        c.cambioPropioEn = System.currentTimeMillis(); c.cambioAMano = false; c.destinoPropio = mapa
        a.mapaPropuesto = null; c.propuestaAvisada = ""
        a.mapaPropioTexto = "Caza en $nombre: $razon."
        Registro.anotar("[${a.quien()}] " + (if (a.lideraGrupo && seguidoras(c).isNotEmpty()) "Llevo mi grupo a $nombre" else "Por mi cuenta: voy a $nombre") + " ($razon).")
        c.sesion.viajarYCazar(mapa, null)
    }

    /**
     * Adónde vuelve al revivir quien juega por su cuenta (v1.269); null = adonde murió (lo de siempre). Cazando lo de su misión, ahí; con un
     * mapa que le fijaste, a ese; si murió dos veces en una hora en ese mapa (queda vetado 6 h) o su piloto dejó la misión de ahí por las
     * muertes, al siguiente de su última elección de mapa.
     */
    private fun destinoPropioTrasMorir(c: Companero, m: String): String? {
        val base = roidle.nucleo.Lugar.base(m)
        if (c.mapaDelPiloto == base && c.a.piloto.activo && !vetado(c, base)) return null
        c.a.mapaFijado?.let { return it.takeIf { f -> f != base } }
        if (!vetado(c, base)) return null
        return c.opcionesPropias.firstOrNull { it != base && !vetado(c, it) } ?: c.destinoPropio?.takeIf { it != base && !vetado(c, it) }
    }

    // ── Su equipo, sus cartas y su pase por su cuenta (v1.274) ──────────────────────────────────

    /**
     * Lo suyo, para quien juega por su cuenta (v1.274, [roidle.nucleo.CazaPorSuCuenta]): con «Farmear el equipo», las piezas de su build; con «Farmear cartas», las cartas de la build que le elegiste
     * y, después, las comunes que le faltan al Álbum de su cuenta (v1.384); con el piloto del pase, las misiones de cazar de su pase. Lo mismo que la principal con su grupo, en el mismo orden, él solo y con sus números: antes solo lo hacían
     * la principal y los que iban con ella. Cada segundo se mira si lo de ahora sigue (terminó lo del pase, le cayó la carta,
     * apagaste el interruptor, murió dos veces ahí); la elección corre aparte ([pedirObjetivo]) cada 15 min, al subir de nivel y al terminar
     * lo de antes. Lo caza como lo de su piloto de misiones: va al mapa con la config de quien caza solo, ignorando a los demás monstruos, y al
     * terminar vuelve a su mapa y a lo que ignoraba. True mientras manda (su mapa propio espera).
     */
    private fun cazarSuObjetivo(c: Companero, aqui: String, ahora: Long): Boolean {
        val a = c.a
        if (!revisarSuObjetivo(c, ahora)) return false
        val o = c.objetivo
        if (o == null) {
            // Eligiendo lo primero (o lo siguiente al terminar lo de antes) con su mapa por elegir: se queda donde está, sin ir a su mapa
            // para después volver.
            if (!c.calculandoObjetivo || c.mapaPropioEn != 0L) return false
            a.mapaPropioTexto = if (c.firmaDeSuObjetivo.isNotEmpty()) "Mira qué le toca cazar ahora a su grupo (el equipo, el pase, las cartas)."
                else "Mira qué le toca cazar ahora (su equipo, su pase, sus cartas)."
            return true
        }
        return cazarSuObjetivoYa(c, o, aqui, ahora)
    }

    /**
     * Con quiénes elige y caza lo del pase, las cartas y el equipo (v1.294): llevando otro de tus grupos, ella primero y las que la siguen sin
     * cazar aparte por el nivel; si no, ella sola.
     */
    private fun conQuienesLoSuyo(c: Companero): List<Companero> =
        if (c.a.lideraGrupo) listOf(c) + seguidoras(c).filter { !it.atrasado } else listOf(c)

    /**
     * Si lo suyo de ahora sigue (terminó lo del pase, le cayó la carta, apagaste el interruptor, murió dos veces ahí: si no,
     * lo suelta) y, cada 15 min, al subir de nivel, al caer una pieza que buscan (v1.356) o sin nada elegido, pide elegir otra vez ([pedirObjetivo]). False con los tres interruptores
     * apagados. Aparte de [cazarSuObjetivo] desde la v1.277: con su piloto cazando lo de relleno y sus cartas esperando, se sigue revisando.
     */
    private fun revisarSuObjetivo(c: Companero, ahora: Long): Boolean {
        val a = c.a
        val d = Registro.datos
        // Llevando otro de tus grupos (v1.294), lo de todas las suyas: lo hace si alguna lo hace.
        val todas = conQuienesLoSuyo(c)
        val enGrupo = todas.size > 1
        // Con el interruptor de Ajustes y el suyo (v1.281: se apaga para él en su ficha).
        val conEquipo = todas.any { haceSolo("farmeo", it.a.nombre) }
        val conCartas = todas.any { haceSolo("cartas", it.a.nombre) }
        val conPase = todas.any { haceSolo("pase", it.a.nombre) }
        fun nombreMapa(m: String) = d.mapas[m]?.nombre ?: m
        fun apagaste(parte: String, texto: String) = when {
            todas.all { parte in Preferencias.apagadasDe(this, it.a.nombre) } -> if (enGrupo) "le apagaste «$texto» en su ficha a todas las de su grupo" else "le apagaste «$texto» en su ficha"
            else -> "apagaste «$texto»"
        }
        c.objetivo?.let { o ->
            val sigue = when {
                !enGrupo -> roidle.nucleo.CazaPorSuCuenta.sigue(o, a.pase,
                    if (o.tipo == roidle.nucleo.CazaPorSuCuenta.Tipo.CARTAS) susCartas(a).paraSeguirCon(o.carta) else null)
                else -> roidle.nucleo.CazaPorSuCuenta.sigueEnGrupo(o, todas.filter { haceSolo("pase", it.a.nombre) }.map { it.a.pase },
                    if (o.tipo == roidle.nucleo.CazaPorSuCuenta.Tipo.CARTAS) todas.filter { haceSolo("cartas", it.a.nombre) }.map { susCartas(it.a).paraSeguirCon(o.carta) } else emptyList())
            }
            val motivo = when {
                o.tipo == roidle.nucleo.CazaPorSuCuenta.Tipo.EQUIPO && !conEquipo -> apagaste("farmeo", "Farmear el equipo")
                o.tipo == roidle.nucleo.CazaPorSuCuenta.Tipo.CARTAS && !conCartas -> apagaste("cartas", roidle.nucleo.LoQueHaceCadaUno.texto("cartas"))
                o.tipo == roidle.nucleo.CazaPorSuCuenta.Tipo.PASE && !conPase -> apagaste("pase", "Misiones del Pase de Batalla")
                vetado(c, o.mapa.mapa) -> "murió 2 veces en una hora en ${nombreMapa(o.mapa.mapa)}"
                !sigue -> when (o.tipo) {
                    roidle.nucleo.CazaPorSuCuenta.Tipo.PASE -> (if (enGrupo) "a ninguna de su grupo le falta ya" else "ya no le falta nada de") +
                        " ${d.monstruos[o.mob]?.nombre ?: "ese monstruo"} en su pase"
                    roidle.nucleo.CazaPorSuCuenta.Tipo.CARTAS -> {
                        val carta = o.carta
                        val nombreCarta = carta?.let { d.objeto(it)?.nombre } ?: "esa carta"
                        // Le cayó (o ya la registró su Álbum) o, sin tenerla, dejó de buscarla (v1.384: con otra build u otro equipo ya no se la pondría).
                        val laTienen = carta != null && todas.any { haceSolo("cartas", it.a.nombre) &&
                            (roidle.nucleo.CartasDeBuild.cuantasTiene(carta, it.a.mochila) > 0 || it.a.album?.registradas?.contains(carta) == true) }
                        when {
                            laTienen -> (if (enGrupo) "ya la tienen todas las que la buscaban:" else "ya tiene") + " $nombreCarta"
                            enGrupo -> "ya no la busca ninguna de su grupo: $nombreCarta (cambió la build o el equipo de quien la quería)"
                            else -> "ya no busca $nombreCarta (cambió su build o su equipo)"
                        }
                    }
                    roidle.nucleo.CazaPorSuCuenta.Tipo.EQUIPO -> "ya no busca piezas"
                }
                else -> null
            }
            if (motivo != null) soltarObjetivo(c, motivo)
        }
        // Se vuelve a elegir cada 15 min o cuando sube de nivel cualquiera de las que lo hacen.
        val niveles = todas.map { it.a.nivel?.toInt() ?: 0 }
        val nivel = if (niveles.any { it <= 0 }) 0 else if (enGrupo) niveles.sum() * 100 + niveles.size else niveles.first()
        if (!conEquipo && !conCartas && !conPase) { a.objetivoMotivo = ""; return false }
        // Y en cuanto le cae a su dueño una de las piezas que buscan (v1.356): si no, seguían hasta 15 min con la que ya tiene.
        if (!c.calculandoObjetivo) c.piezasBuscadas?.cayeron { q -> todas.firstOrNull { it.a.quien().equals(q, ignoreCase = true) }?.a?.mochila }
            ?.takeIf { it.isNotEmpty() }?.let {
                Registro.anotar("[${a.quien()}] Equipo: ${roidle.nucleo.PiezasBuscadas.texto(it)}")
                c.piezasBuscadas = null; c.objetivoEn = 0L
            }
        // Y cuando cambia con qué se valoran sus piezas (v1.358): la primera elección va segundos después de conectar y la primera medida, al
        // minuto; hasta la v1.357 lo elegido sin medir («a ninguna de su grupo le falta una pieza…») se quedaba 15 minutos.
        if (!c.calculandoObjetivo && otraMedida(c.valoradas, comoSeValoran(todas))) c.objetivoEn = 0L
        if (!c.calculandoObjetivo && nivel > 0 && (c.objetivoEn == 0L || nivel != c.objetivoNivel || ahora - c.objetivoEn >= 15 * 60_000L))
            if (enGrupo) pedirObjetivoDelGrupo(c, todas, nivel, ahora) else pedirObjetivo(c, nivel, ahora)
        return true
    }

    /** Con qué se valoran ahora las piezas de las de [cs] que las buscan (v1.358). */
    private fun comoSeValoran(cs: List<Companero>) = Autopiloto.comoSeValoran(cs.map { it.a.nombre }.filter { haceSolo("farmeo", it) })

    /** Si después de elegir ([antes]) se midió lo que valen las piezas de alguna, o se midió con otra build u otro papel (v1.358). La que ya no está no cuenta. */
    private fun <T> otraMedida(antes: Map<String, T>?, ahora: Map<String, T>) = antes != null && ahora.any { (quien, medida) -> antes[quien] != medida }

    /**
     * Caza [o], lo suyo de ahora (en [cazarSuObjetivo]): va a su mapa, ignora a los demás y cuenta su avance. True mientras manda.
     * Llevando otro de tus grupos (v1.294), va con su grupo: las que la siguen van con ella e ignoran lo mismo ([ignoradosDelGrupo]).
     */
    private fun cazarSuObjetivoYa(c: Companero, o: roidle.nucleo.CazaPorSuCuenta.Objetivo, aqui: String, ahora: Long): Boolean {
        val a = c.a
        val d = Registro.datos
        fun nombreMapa(m: String) = d.mapas[m]?.nombre ?: m
        val conElla = conQuienesLoSuyo(c)
        val enGrupo = c.firmaDeSuObjetivo.isNotEmpty()
        // Lo que ignora cazándolo (todos menos el suyo): lo suyo de siempre se guarda para devolverlo al terminar (lo mismo que su piloto).
        if (a.nombre.isNotBlank() && Preferencias.evitarAntesDelPiloto(this, a.nombre) == null)
            a.config?.let { cfg -> Preferencias.guardarEvitarAntesDelPiloto(this, a.nombre, EditarConfig.evitadosDe(cfg)) }
        if (o.mapa.ignorar != c.ignorarMision) {
            c.ignorarMision = o.mapa.ignorar; c.configurarPronto = true
            // Las que la siguen toman lo que ignora ella: su config, enseguida.
            conElla.drop(1).forEach { it.configurarPronto = true }
        }
        a.mapaPropuesto = null; c.moverA = null; c.destinoPropio = o.mapa.mapa
        a.mapaDeSuObjetivo = o.mapa.mapa; a.tipoDeSuObjetivo = o.tipo.name; a.mobDeSuObjetivo = o.mob; a.objetivoMotivo = ""
        val ahi = aqui == o.mapa.mapa
        a.mapaPropioTexto = o.texto + (if (ahi) "." else " (va para allá).")
        // Lo del pase sin avance en 20 min en su mapa (el servidor no lo cuenta, o casi no sale): se deja 6 h y sigue con otra cosa. Con su
        // grupo, lo que les falta a todas las que hacen el pase.
        val faltan = if (!enGrupo) roidle.nucleo.CazaPorSuCuenta.faltanDe(a.pase, o.mob)
            else conElla.filter { haceSolo("pase", it.a.nombre) }.sumOf { roidle.nucleo.CazaPorSuCuenta.faltanDe(it.a.pase, o.mob) }
        if (o.tipo == roidle.nucleo.CazaPorSuCuenta.Tipo.PASE && c.avanceDelPase.tic(o.mob, faltan, ahi, ahora)) {
            dejarMonstruo(c, o.mob, roidle.nucleo.CazaPorSuCuenta.HORAS_SIN_MAPA)
            soltarObjetivo(c, "${roidle.nucleo.CazaPorSuCuenta.MIN_SIN_AVANCE} min en ${nombreMapa(o.mapa.mapa)} sin que avance su misión; lo dejo 6 h")
            return true
        }
        // Buscando sus piezas en su mapa usa lo que sube el botín (v1.232, como la salida del grupo): lo que cae es suyo. Con su grupo, si pega
        // (las que la siguen, en [seguirASuLider]).
        marcarElBono(c.sesion, a.nombre, a.quien(), salidaPropia(c),
            if (enGrupo) c.contadosDelGrupo else roidle.nucleo.BonoDeDrop.Contados(pegan = setOf(a.quien().trim().lowercase())), conSuGrupo = true, nivel = nivelParaLaPlaza(c))
        if (ahi) { c.viajesObjetivo = 0; c.viajeObjetivoEn = 0L; return true }
        // Al mapa una vez (y otra si a los 90 s no llegó); a la cuarta sin llegar, ese mapa se deja 6 h y se elige otra cosa.
        if (o.clave != c.claveObjetivo) { c.claveObjetivo = o.clave; c.viajesObjetivo = 0; c.viajeObjetivoEn = 0L }
        if (ahora - c.viajeObjetivoEn < 90_000L) return true
        c.viajesObjetivo++
        if (c.viajesObjetivo > 3) {
            c.mapasVetados[o.mapa.mapa] = ahora + 6 * 60 * 60_000L
            soltarObjetivo(c, "pedí 3 veces el viaje a ${nombreMapa(o.mapa.mapa)} y no llegó; dejo ese mapa 6 h")
            return true
        }
        c.viajeObjetivoEn = ahora
        // Con una config que caza (la de quien caza solo, ignorando a los demás; llevando su grupo, la de su papel en el grupo, como lo de su
        // piloto); si no se puede armar, la suya con eso ignorado.
        val grupoAhora = if (enGrupo) suGrupo(c) else null
        val config = try {
            (if (grupoAhora != null) Autopiloto.calcularAcompanante(a, conSuGrupo = grupoAhora.map { it.a }, ignorarDelLider = o.mapa.ignorar)
                else Autopiloto.calcularAcompanante(a, enPrueba = true, ignorarPrueba = o.mapa.ignorar))?.config
        } catch (e: Exception) { null } ?: a.config?.let { EditarConfig.evitar(it, o.mapa.ignorar) }
        val ritmo = if (o.tipo == roidle.nucleo.CazaPorSuCuenta.Tipo.PASE) " (~${o.mapa.abatesHora.toInt()} por hora)" else ""
        Registro.anotar("[${a.quien()}] ${o.texto}$ritmo: " + if (enGrupo) "voy para allá con mi grupo; después volvemos a nuestro mapa." else "voy para allá; después vuelve a su mapa.")
        c.sesion.viajarYCazar(o.mapa.mapa, config)
        return true
    }

    /**
     * Lo suyo espera (v1.274: su prueba de clase, una misión de su piloto o la tienda van antes): sin gastar lo que sube el botín;
     * al volver, sigue con lo mismo.
     */
    private fun pausarObjetivo(c: Companero) {
        if (c.objetivo == null) return
        c.sesion.sinBonoDeDrop()
        // Los viajes que no llegaron por eso no cuentan para dejar su mapa.
        c.viajeObjetivoEn = 0L; c.viajesObjetivo = 0
    }

    /**
     * Las cartas que busca uno con «Farmear cartas» (v1.384). [equipo]: las que le faltan para su equipo, con en qué pieza irían: las de la build que
     * le elegiste y la que el motor eligió para su arma ([Registro.cartasParaSuEquipo]), aunque su Álbum ya las tenga. [album]: las comunes que le
     * faltan al Álbum de su cuenta y se registrarían al caer; null sin el estado de su Álbum todavía (si no, parecería que le faltan todas).
     */
    private class SusCartas(val equipo: Map<Int, roidle.nucleo.CartasDeBuild.Una>, val album: Set<Int>?) {
        /** Las dos juntas; null si todavía no se sabe de ninguna. */
        val todas: Set<Int>? = if (album == null && equipo.isEmpty()) null else album.orEmpty() + equipo.keys
        /** Para saber si [carta] le sigue sirviendo: null si solo lo sabe su Álbum y su estado no llegó. */
        fun paraSeguirCon(carta: Int?): Set<Int>? = todas?.takeIf { album != null || carta in equipo }
    }

    private fun susCartas(u: SuBuild, album: roidle.nucleo.AlbumDeCartas?): SusCartas {
        val suyo = album?.takeIf { it.disponible && it.conEstado }
        // El catálogo es el mismo para todas las cuentas: el suyo o el de otra que ya lo tenga.
        val catalogo = if (suyo == null) null else (sequenceOf(suyo, Registro.albumPrincipal) + companeros.asSequence().map { it.a.album })
            .firstNotNullOfOrNull { o -> o?.catalogo?.takeIf { it.isNotEmpty() } }
        return SusCartas(Registro.cartasParaSuEquipo(u.nombre, u.mochila), if (suyo == null || catalogo == null) null else roidle.nucleo.CartasDeBuild.delAlbum(
            roidle.nucleo.PilotoDeCartas.faltan(catalogo, suyo.registradas, u.mochila), u.build, u.nivel, u.mochila, Registro.datos))
    }
    private fun susCartas(a: Acompanante): SusCartas = susCartas(suBuild(a), a.album)

    /** [mob] se deja [horas] h para [c] (lo suyo no lo vuelve a elegir mientras tanto). */
    private fun dejarMonstruo(c: Companero, mob: Int, horas: Double) {
        c.objetivosDejados[mob] = System.currentTimeMillis() + (horas * 3_600_000L).toLong()
    }

    /**
     * Deja lo que cazaba (v1.274) y, con [motivo], lo anota: su mapa propio se vuelve a elegir y, si su piloto no caza lo de una misión, lo que
     * ignoraba vuelve a como estaba. Lo siguiente se elige enseguida.
     */
    private fun soltarObjetivo(c: Companero, motivo: String?) {
        val a = c.a
        val o = c.objetivo ?: return
        olvidarObjetivo(c)
        c.mapaPropioEn = 0L
        if (motivo != null) Registro.anotar("[${a.quien()}] ${o.tipo.etiqueta}: dejo ${Registro.datos.monstruos[o.mob]?.nombre ?: "monstruo ${o.mob}"}: $motivo.")
        if (c.mapaDelPiloto == null) devolverEvitadosAcompanante(c)
        // Las de su grupo (v1.294) ignoraban lo mismo que ella: su config, enseguida.
        seguidoras(c).forEach { it.configurarPronto = true }
    }

    /** Lo suyo, sin nada elegido (se vuelve a elegir en la vuelta siguiente). */
    private fun olvidarObjetivo(c: Companero) {
        val a = c.a
        c.objetivo = null; c.objetivoEn = 0L; c.claveObjetivo = ""; c.viajesObjetivo = 0; c.viajeObjetivoEn = 0L
        c.contadosDelGrupo = roidle.nucleo.BonoDeDrop.Contados()
        c.piezasBuscadas = null
        c.avanceDelPase.reiniciar()
        c.sesion.sinBonoDeDrop()
        a.mapaDeSuObjetivo = null; a.tipoDeSuObjetivo = ""; a.mobDeSuObjetivo = null; a.objetivoDelGrupo = false
    }

    /**
     * Lo que eligió [elegirObjetivo] (o [elegirObjetivoDelGrupo]): la elección y, del mapa elegido, lo decidido con los monstruos que ignora
     * (para el registro). Con su grupo (v1.294), las que la siguen con que se eligió ([firma]: si cambian mientras se calcula, no vale) y las
     * que usan lo que sube el botín buscando las piezas ([contados]).
     */
    private class ObjetivoElegido(val e: roidle.nucleo.CazaPorSuCuenta.Eleccion, val juicio: roidle.nucleo.Ignorados.Juicio? = null,
                                  val firma: String = "", val contados: roidle.nucleo.BonoDeDrop.Contados = roidle.nucleo.BonoDeDrop.Contados(),
                                  /** Con quiénes se eligió (él solo o los de su grupo), con lo que llevaban (v1.353, [buscanAhora]; v1.356). */
                                  val integrantes: List<roidle.nucleo.PlanDeFarmeo.Integrante> = emptyList())

    /**
     * Pide la elección de lo suyo para [c] ([elegirObjetivo]): lo de él se lee aquí, en el hilo de las sesiones; la simulación corre aparte, en
     * el mismo hilo que su elección de mapa, y lo elegido vuelve a este hilo ([aplicarObjetivo]).
     */
    private fun pedirObjetivo(c: Companero, nivel: Int, ahora: Long) {
        val a = c.a
        val d = Registro.datos
        val conEquipo = haceSolo("farmeo", a.nombre)
        c.objetivoEn = ahora; c.objetivoNivel = nivel; c.valoradas = if (conEquipo) comoSeValoran(listOf(c)) else null
        val yo = a.luchador(d) ?: run { c.objetivoEn = ahora - 14 * 60_000L; return }
        val cfg = a.config
        val evitar = (a.nombre.takeIf { it.isNotBlank() }?.let { Preferencias.evitarAntesDelPiloto(this, it) } ?: cfg?.let { EditarConfig.evitadosDe(it) }.orEmpty()).toSet()
        val pocion = roidle.nucleo.Pociones.de(cfg?.let { EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty(), d)
        val hab = a.habilidades(d)
        val sp = a.spMax()
        val quien = a.quien()
        // La clase que tiene de verdad (v1.346): lo que es solo para trascendidas no se farmea para la clase normal.
        val clase = roidle.nucleo.DirectorDeEquipo.claseDe(a.claseId)
        // Él solo, como un grupo de uno que ataca: lo que cae es suyo (su build, su mochila, sus pociones, su zeny y el peso que le queda). En cada
        // mapa, con la munición que la app le pondría ahí (v1.357).
        val solo = roidle.nucleo.CazaEnGrupo.Miembro(quien, yo, habilidades = hab, spMax = sp, pocion = pocion, mochila = a.mochila, zeny = a.parametro("Zeny"))
        val equipo = if (!conEquipo) null else roidle.nucleo.CazaPorSuCuenta.Equipo(
            roidle.nucleo.PlanDeFarmeo.Integrante(quien, yo, clase, a.build, a.mochila, lider = true,
                apoyo = a.esApoyoPuro() || roidle.nucleo.PlanDeFarmeo.esSacerdote(clase), habilidades = hab, spMax = sp, pocion = pocion,
                evitar = evitar, fueraDeLaBuild = Autopiloto.fueraDeLaBuild, zeny = a.parametro("Zeny"),
                pesoLibre = Registro.pesoParaPociones(a.parametro("Peso"), a.parametro("Peso máximo"), a.mochila,
                    { Registro.cuantoVender(it, a.misiones) }) { a.sePuedeVender(it) }),
            solo, sinMedir = Autopiloto.faltaMedir(listOf(a.build)))
            .let { it.copy(integrante = conSuBotin(listOf(it.integrante)).first()) }
        // Sus cartas (v1.384), las de su build y las de su Álbum. Las de su build se calculan aparte: mientras no llegan (recién conectado), las cartas
        // esperan; si no, saldría por una del Álbum y enseguida a otra. Al llegar se vuelve a elegir ([reelegirCartas]).
        val suyas = if (haceSolo("cartas", a.nombre) && !faltaCalcular(suBuild(a), ahora)) susCartas(a) else null
        val cartas = suyas?.todas
        val paraSuEquipo = suyas?.equipo.orEmpty()
        val pase = if (haceSolo("pase", a.nombre)) a.pase else null
        if (equipo == null && cartas == null && pase == null) {
            // Encendido, pero todavía sin el estado de su Álbum o de su pase: se vuelve a mirar al minuto.
            a.objetivoMotivo = "Esperando el estado de su Álbum y de su pase."
            c.objetivoEn = ahora - 14 * 60_000L
            return
        }
        c.objetivosDejados.entries.removeIf { it.value <= ahora }
        val dejados = c.objetivosDejados.keys.toSet()
        val vetados = c.mapasVetados.filterValues { it > ahora }.keys.toSet()
        val actual = c.objetivo
        val mejores = c.opcionesPropias.take(3)
        val nombre = a.nombre
        val h = hilo ?: return
        c.calculandoObjetivo = true
        val pedido = Runnable {
            val r = try { elegirObjetivo(nombre, nivel, solo, evitar, equipo, cartas, pase, actual, dejados, vetados, mejores, paraSuEquipo) }
                catch (e: Throwable) { ObjetivoElegido(roidle.nucleo.CazaPorSuCuenta.Eleccion(null, "No pude elegir qué cazar (${e.javaClass.simpleName}).")) }
            if (!alHilo(h) { c.calculandoObjetivo = false; if (c in companeros) aplicarObjetivo(c, r) }) c.calculandoObjetivo = false
        }
        try { calculoPropio.execute(pedido) } catch (e: java.util.concurrent.RejectedExecutionException) { c.calculandoObjetivo = false }
    }

    /**
     * Lo suyo para quien juega por su cuenta (v1.274, [roidle.nucleo.CazaPorSuCuenta.elegir]), con lo que rinde él solo (sus números, sus
     * habilidades, sus pociones) en los mapas de su nivel, sin los que dejó ([vetados]: murió dos veces en una hora o no llegó), con los
     * agresivos que vence protegidos. Lo del pase se compara con su mejor mapa ([mejores], los de su última elección de mapa) con la EXP y el
     * zeny a lo que valen en su plan (v1.272), como el pase de la principal. Corre fuera del hilo de las sesiones: no toca la sesión.
     */
    private fun elegirObjetivo(nombre: String, nivel: Int, yo: roidle.nucleo.CazaEnGrupo.Miembro, evitar: Set<Int>, equipo: roidle.nucleo.CazaPorSuCuenta.Equipo?,
                               cartas: Set<Int>?, pase: roidle.nucleo.EstadoDelPase?, actual: roidle.nucleo.CazaPorSuCuenta.Objetivo?, dejados: Set<Int>,
                               vetados: Set<String>, mejores: List<String>, paraSuEquipo: Map<Int, roidle.nucleo.CartasDeBuild.Una>): ObjetivoElegido {
        val d = Registro.datos; val cat = Registro.catalogo; val cal = Registro.calibracion
        val solo = listOf(yo)
        fun rend(m: String, ignorar: Set<Int>) = roidle.nucleo.MotorDeCaza.rendimiento(m, yo.en(m, d, ignorar).yo, d, cat, ignorar,
            yo.pocion ?: roidle.nucleo.Pociones.de(emptyList(), d), cal, null, yo.habilidades, yo.spMax)
        val epz = Autopiloto.precioZenyDe(nombre)
        fun valor(m: String, ignorar: Set<Int>): Double? = rend(m, ignorar)?.takeIf { it.riesgo.orden <= roidle.nucleo.Riesgo.POCIONES.orden }
            ?.let { roidle.nucleo.BonoDeExp.valorDelMapa(it.zenyHora, it.expHora, 0.0, 0.0, false, epz) }
        // Su mejor mapa: los de su última elección de mapa o, si todavía no eligió (recién conectado), los de su nivel.
        val dondeComparar = mejores.ifEmpty {
            roidle.nucleo.PlanificadorDeRuta.mapasPara(nivel, d, cat).filter { Registro.esMapaDeCaza(it) == true && roidle.nucleo.AccesoDelGrupo.entran(it, nivel, d, cat) }
        }
            .filter { it !in vetados }
        val valorMejor = dondeComparar.mapNotNull { valor(it, evitar) }.maxOrNull()
        // La EXP que deja de ganar mientras busca una pieza (v1.357).
        val expMejor = if (equipo == null) null else roidle.nucleo.PlanDeFarmeo.expDelMejorMapa(dondeComparar, solo, d, cat, false, cal, evitar)
        val juicios = ArrayList<Pair<String, roidle.nucleo.Ignorados.Juicio>>()
        val e = roidle.nucleo.CazaPorSuCuenta.elegir(yo.nombre, nivel, d, cat, equipo, cartas, pase, actual, dejados, vetados, cal,
            proteger = { m, l -> roidle.nucleo.Ignorados.proteger(l, m, solo, d).also { synchronized(juicios) { juicios += m to it } }.ignorar.toSet() },
            valor = { m, i -> valor(m, i) }, valorMejor = valorMejor, paraSuEquipo = { paraSuEquipo }, expMejor = expMejor) { m, ignorar ->
                rend(m, ignorar)?.let { it.abatesHora to it.riesgo } }
        val o = e.objetivo
        val juicio = o?.let { x -> synchronized(juicios) { juicios.lastOrNull { (m, j) -> m == x.mapa.mapa && (j.ignorar.toSet() - x.mob) == x.mapa.ignorar.toSet() }?.second } }
        return ObjetivoElegido(e, juicio, integrantes = listOfNotNull(equipo?.integrante))
    }

    /** Lo del grupo que lleva una de tus cuentas para elegir qué caza (v1.294), leído en el hilo de las sesiones. */
    private class ParaLoDelGrupo(val nivelMin: Int, val miembros: List<roidle.nucleo.CazaEnGrupo.Miembro>, val equipo: roidle.nucleo.CazaPorSuCuenta.EquipoDelGrupo?,
                                 val cartas: Map<String, Set<Int>>, val pases: Map<String, roidle.nucleo.EstadoDelPase?>, val expRepartida: Boolean,
                                 val expPorZeny: Double?, val evitar: Set<Int>,
                                 /** De [cartas], las que cada una quiere para su equipo (v1.384). */
                                 val paraSuEquipo: Map<String, Map<Int, roidle.nucleo.CartasDeBuild.Una>>)

    /**
     * Como [pedirObjetivo], para el grupo que lleva [c] (v1.294): [todas], ella primero y las que la siguen sin cazar aparte por el nivel. De
     * cada una, lo que tiene encendido: sus piezas ([Autopiloto.grupoParaFarmearDe]: con sus papeles y los buffs que se dan), las cartas que le
     * faltan y su pase. [firmaNiveles]: la de los niveles de todas (se vuelve a elegir cuando sube cualquiera).
     */
    private fun pedirObjetivoDelGrupo(c: Companero, todas: List<Companero>, firmaNiveles: Int, ahora: Long) {
        val a = c.a
        val buscan = todas.filter { haceSolo("farmeo", it.a.nombre) }
        c.objetivoEn = ahora; c.objetivoNivel = firmaNiveles; c.valoradas = if (buscan.isEmpty()) null else comoSeValoran(todas)
        val delGrupo = Autopiloto.grupoParaFarmearDe(a, todas.drop(1).map { it.a })
        if (delGrupo == null) {
            // Sin los números de alguna (nivel, atributos y HP): se vuelve a mirar al minuto.
            a.objetivoMotivo = "Esperando los números de las de su grupo (nivel, atributos y HP)."
            c.objetivoEn = ahora - 14 * 60_000L
            return
        }
        val (miembros, integrantes) = delGrupo
        val reglas = a.numeroDeGrupo?.let { Preferencias.reparto(this).grupo(it) }
        val equipo = if (buscan.isEmpty()) null
            else roidle.nucleo.CazaPorSuCuenta.EquipoDelGrupo(conSuBotin(integrantes), miembros, reglas?.botinComun ?: true, loEmpezado(integrantes, "[${a.quien()}] "),
                sinMedir = Autopiloto.faltaMedir(buscan.map { it.a.build }))
        // Por su nombre en el grupo (el de las piezas y los papeles): «la necesitan: …», «Pase: … · Arkan 3/10».
        // Las cartas, con las de la build de todas ya calculadas (v1.384; como en [pedirObjetivo]).
        val conCartas = todas.filter { haceSolo("cartas", it.a.nombre) }
        val suyas = if (conCartas.any { faltaCalcular(suBuild(it.a), ahora) }) emptyMap() else conCartas.associate { it.a.quien() to susCartas(it.a) }
        val cartas = suyas.mapNotNull { (q, l) -> l.todas?.let { q to it } }.toMap()
        val pases = todas.filter { haceSolo("pase", it.a.nombre) }.mapNotNull { o -> o.a.pase?.let { o.a.quien() to it } }.toMap()
        if (equipo == null && cartas.isEmpty() && pases.isEmpty()) {
            // Encendido, pero todavía sin el estado de su Álbum o de su pase: se vuelve a mirar al minuto.
            a.objetivoMotivo = "Esperando el estado del Álbum y del pase de las de su grupo."
            c.objetivoEn = ahora - 14 * 60_000L
            return
        }
        c.objetivosDejados.entries.removeIf { it.value <= ahora }
        val dejados = c.objetivosDejados.keys.toSet()
        val vetados = c.mapasVetados.filterValues { it > ahora }.keys.toSet()
        val actual = c.objetivo
        // Su mejor mapa: los de la última elección del mapa del grupo, con lo que ignora ella (lo que ignora su grupo).
        val mejores = c.opcionesPropias.take(3)
        val evitar = (a.nombre.takeIf { it.isNotBlank() }?.let { Preferencias.evitarAntesDelPiloto(this, it) } ?: a.config?.let { EditarConfig.evitadosDe(it) }.orEmpty()).toSet()
        val g = ParaLoDelGrupo(todas.minOf { it.a.nivel?.toInt() ?: 0 }, miembros, equipo, cartas, pases, reglas?.expRepartida ?: true,
            todas.mapNotNull { Autopiloto.precioZenyDe(it.a.nombre) }.takeIf { it.isNotEmpty() }?.average(), evitar,
            suyas.mapValues { it.value.equipo })
        val firma = c.firmaDeSuObjetivo
        val contados = roidle.nucleo.BonoDeDrop.contados(integrantes)
        val h = hilo ?: return
        c.calculandoObjetivo = true
        val pedido = Runnable {
            val r = try { elegirObjetivoDelGrupo(g, actual, dejados, vetados, mejores, firma, contados, integrantes) }
                catch (e: Throwable) { ObjetivoElegido(roidle.nucleo.CazaPorSuCuenta.Eleccion(null, "No pude elegir qué cazar con su grupo (${e.javaClass.simpleName})."), firma = firma) }
            if (!alHilo(h) { c.calculandoObjetivo = false; if (c in companeros) aplicarObjetivo(c, r) }) c.calculandoObjetivo = false
        }
        try { calculoPropio.execute(pedido) } catch (e: java.util.concurrent.RejectedExecutionException) { c.calculandoObjetivo = false }
    }

    /**
     * Lo del grupo que lleva una de tus cuentas (v1.294, [roidle.nucleo.CazaPorSuCuenta.elegirEnGrupo]), con lo que rinde el grupo entero
     * ([roidle.nucleo.CazaEnGrupo]: sus papeles, los buffs que se dan y la regla de EXP de su grupo) en los mapas que le abren a la de menos
     * nivel, sin los que dejó ([vetados]), con los agresivos que el grupo vence protegidos. Lo del pase se compara con su mejor mapa
     * ([mejores]), con la EXP de todas y el zeny a lo que valen en sus planes. Corre fuera del hilo de las sesiones: no toca la sesión.
     */
    private fun elegirObjetivoDelGrupo(g: ParaLoDelGrupo, actual: roidle.nucleo.CazaPorSuCuenta.Objetivo?, dejados: Set<Int>, vetados: Set<String>,
                                       mejores: List<String>, firma: String, contados: roidle.nucleo.BonoDeDrop.Contados, quienes: List<roidle.nucleo.PlanDeFarmeo.Integrante>): ObjetivoElegido {
        val d = Registro.datos; val cat = Registro.catalogo; val cal = Registro.calibracion
        fun rend(m: String, ignorar: Set<Int>) = roidle.nucleo.CazaEnGrupo.rendimiento(m, g.miembros, d, cat, g.expRepartida, cal, ignorar)
        fun valor(m: String, ignorar: Set<Int>): Double? = rend(m, ignorar)?.takeIf { it.riesgo.orden <= roidle.nucleo.Riesgo.POCIONES.orden }
            ?.let { roidle.nucleo.BonoDeExp.valorDelMapa(it.zenyHoraGrupo, it.expHora.values.sum(), 0.0, 0.0, false, g.expPorZeny) }
        // Su mejor mapa: los de la última elección del mapa del grupo o, si todavía no eligió, los que le abren a la de menos nivel.
        val dondeComparar = mejores.ifEmpty {
            roidle.nucleo.PlanificadorDeRuta.mapasPara(g.nivelMin, d, cat).filter { Registro.esMapaDeCaza(it) == true && roidle.nucleo.AccesoDelGrupo.entran(it, g.nivelMin, d, cat) }
        }
            .filter { it !in vetados }
        val valorMejor = dondeComparar.mapNotNull { valor(it, g.evitar) }.maxOrNull()
        // La EXP que deja de ganar el grupo mientras busca una pieza (v1.357).
        val expMejor = if (g.equipo == null) null else roidle.nucleo.PlanDeFarmeo.expDelMejorMapa(dondeComparar, g.miembros, d, cat, g.expRepartida, cal, g.evitar)
        val juicios = ArrayList<Pair<String, roidle.nucleo.Ignorados.Juicio>>()
        val e = roidle.nucleo.CazaPorSuCuenta.elegirEnGrupo(g.nivelMin, d, cat, g.equipo, g.cartas, g.pases, g.expRepartida, actual, dejados, vetados, cal,
            proteger = { m, l -> roidle.nucleo.Ignorados.proteger(l, m, g.miembros, d).also { synchronized(juicios) { juicios += m to it } }.ignorar.toSet() },
            valor = { m, i -> valor(m, i) }, valorMejor = valorMejor, paraSuEquipo = { g.paraSuEquipo[it].orEmpty() }, expMejor = expMejor) { m, ignorar ->
                rend(m, ignorar)?.let { it.abatesHora to it.riesgo } }
        val o = e.objetivo
        val juicio = o?.let { x -> synchronized(juicios) { juicios.lastOrNull { (m, j) -> m == x.mapa.mapa && (j.ignorar.toSet() - x.mob) == x.mapa.ignorar.toSet() }?.second } }
        return ObjetivoElegido(e, juicio, firma, contados, quienes)
    }

    /**
     * Lo elegido por [elegirObjetivo] para [c] (en el hilo de las sesiones): lo que se dejó (al registro, una vez por monstruo mientras dure),
     * lo nuevo que caza (al registro, con lo decidido con los ignorados) o, sin nada, por qué (en su ficha y una vez por cambio al registro).
     */
    private fun aplicarObjetivo(c: Companero, r: ObjetivoElegido) {
        val a = c.a
        if (!a.independiente || a.mapaFijado != null) return
        // Elegido para otras de su grupo (cambiaron mientras se calculaba): no vale; se vuelve a elegir enseguida.
        if (r.firma != c.firmaDeSuObjetivo) { c.objetivoEn = 0L; return }
        val conGrupo = r.firma.isNotEmpty()
        val ahora = System.currentTimeMillis()
        for (x in r.e.descartes) {
            val nuevo = (c.objetivosDejados[x.mob] ?: 0L) <= ahora
            dejarMonstruo(c, x.mob, x.horas)
            if (nuevo) Registro.anotar("[${a.quien()}] Pase: dejo ${x.motivo} (${if (x.horas >= 2) "${x.horas.toInt()} h" else "1 h"}); sigo con otra cosa.")
        }
        lasQueEsperan(a.quien(), r.e.saltadas, conNombres = conGrupo)
        val o = r.e.objetivo
        val antes = c.objetivo
        if (o == null) {
            a.objetivoMotivo = r.e.motivo
            if (r.e.motivo.isNotBlank() && r.e.motivo != c.objetivoMotivoAnotado) {
                c.objetivoMotivoAnotado = r.e.motivo
                Registro.anotar("[${a.quien()}] " + (if (conGrupo) "Lo de su grupo" else "Lo suyo") + " (equipo, cartas, pase): nada que cazar ahora. ${r.e.motivo}")
            }
            if (antes != null) {
                val objetivoEn = c.objetivoEn
                soltarObjetivo(c, "ya no le conviene")
                c.objetivoEn = objetivoEn
            }
            return
        }
        a.objetivoMotivo = ""; c.objetivoMotivoAnotado = ""
        if (antes?.clave != o.clave) {
            // Con su etiqueta delante («Pase: …», «Cartas: busca …», «Equipo: busca …»): en Ajustes, lo último de cada interruptor dice quién.
            val deAntes = antes?.let { x -> "; antes: ${x.tipo.etiqueta.lowercase()}, ${Registro.datos.monstruos[x.mob]?.nombre ?: "monstruo ${x.mob}"}" } ?: ""
            Registro.anotar("[${a.quien()}] ${o.texto} (" + (if (conGrupo) "con su grupo" else "por su cuenta") + "$deAntes).")
            r.juicio?.let { Autopiloto.anotarIgnorados(a.quien(), o.mapa.mapa, it) }
            c.claveObjetivo = ""; c.viajesObjetivo = 0; c.viajeObjetivoEn = 0L
            if (antes == null || antes.tipo != o.tipo || antes.mob != o.mob) c.avanceDelPase.reiniciar()
        }
        c.objetivo = o
        c.contadosDelGrupo = r.contados
        val buscan = if (o.tipo == roidle.nucleo.CazaPorSuCuenta.Tipo.EQUIPO) o.piezas.map { it.pieza } else null
        c.piezasBuscadas = buscan?.let { roidle.nucleo.PiezasBuscadas(it, r.integrantes) }
        if (conGrupo && buscan != null) buscanAhora(r.integrantes.map { it.nombre }, buscan)
        a.mapaDeSuObjetivo = o.mapa.mapa; a.tipoDeSuObjetivo = o.tipo.name; a.mobDeSuObjetivo = o.mob; a.objetivoDelGrupo = conGrupo
    }

    /**
     * Si el acompañante necesita tienda (pociones, SP, peso), va él solo y vuelve; como mucho cada 10 min. En una salida «arriesgada» solo por
     * las pociones, si caza con el líder, va todo el grupo del líder y vuelve junto ([tiendaConElGrupo], v1.255).
     */
    private fun irATiendaSiHaceFalta(c: Companero): Boolean {
        val a = c.a; val s2 = c.sesion
        val ahora = System.currentTimeMillis()
        // Lo barato primero: necesitaTienda() simula su mapa y esto corre cada segundo.
        if (!s2.protocoloEstable || a.botLigado != true || s2.configuracionPendiente || s2.turnoDePraca != null || ahora - c.ultimaTiendaPropia < 600_000) return false
        if (Registro.esMapaDeCaza(a.mapa) == false) return false
        val motivo = a.necesitaTienda()
            ?: (if (vaPorVelocidad(a.nombre, a.parametro("Zeny"), a.mochila, a.estados.keys, ahora)) "sin pociones de velocidad" else null) ?: return false
        // Se marca antes: si no hay tienda, no se repite cada segundo.
        c.ultimaTiendaPropia = ahora
        if (tiendaConElGrupo(c, motivo)) return true
        // Vuelve sola a su mapa y canal (sin líder en la app que la traiga se quedaba en Prontera con el bot apagado).
        val plan = Registro.planDeTiendaAcompanante(a, null, s2.mapaParaVolver.ifBlank { null })
        if (plan == null) Registro.anotar("[${a.quien()}] Necesita tienda ($motivo) pero no pude armar su viaje.")
        else { Registro.anotar("[${a.quien()}] Necesita tienda ($motivo): va sola y vuelve a cazar."); s2.irDeCompras(plan) }
        return true
    }

    /**
     * La salida «arriesgada» solo por las pociones con el líder en su mapa (v1.255): el grupo del líder va junto a la tienda y vuelve junto
     * ([roidle.nucleo.TiendaEnGrupo]). Null si no hay, o con el grupo apagado.
     */
    private fun salidaArriesgada(): roidle.nucleo.PlanDeFarmeo.Salida? =
        FarmeoDeEquipo.salida?.takeIf { roidle.nucleo.TiendaEnGrupo.vanJuntos(it, FarmeoDeEquipo.enElMapa) && Preferencias.grupo(this).activo }

    /** Si [c] caza con el líder en [salida] (no solo en su zona, ni aparte por su nivel, su prueba o su praça). */
    private fun conElLiderEnLaSalida(c: Companero, salida: roidle.nucleo.PlanDeFarmeo.Salida): Boolean =
        conElGrupo(c) && roidle.nucleo.TiendaEnGrupo.conElLider(salida, c.a.quien())

    /**
     * [c] necesita la tienda en una salida «arriesgada» solo por las pociones y caza con el líder (v1.255): no va sola. La principal sale a la
     * tienda, lleva a todo el grupo del líder ([acompananteATienda]) y vuelven juntos. Antes el tanque iba solo y los demás seguían cazando sin
     * él en el mapa del mini jefe. False si la principal no puede ir ahora (está ocupada, en pausa o en otro mapa): entonces va sola.
     */
    private fun tiendaConElGrupo(c: Companero, motivo: String): Boolean {
        val s = sesion ?: return false
        val salida = salidaArriesgada() ?: return false
        if (!conElLiderEnLaSalida(c, salida) || Registro.mapaActual != salida.mapa) return false
        if (s.pausadoPorTi || Registro.bot?.ligado != true || s.turnoDePraca != null) return false
        return revisarTienda(s, juntos = true, porQue = "${c.a.quien()} necesita tienda ($motivo)")
    }

    private fun sincronizarTodos(forzar: Boolean) = companeros.forEach { sincronizarGrupo(it, forzar) }

    // ── Quién recoge el botín ───────────────────────────────────────────────────────────────────

    /**
     * Sin bolsa común («Quien recoge, gana») el juego le da el botín directo a quien más daño le hizo al monstruo (sin recogerlo): apagar la
     * recogida de un acompañante no lo pasa a tu principal, solo deja en el suelo lo que no le llega solo. Por eso su recogida va encendida
     * (la v68 la apagaba sin bolsa común; aquí se vuelve a encender). Se revisa cada 15 s.
     *
     * Con la bolsa común es distinto (v1.371; el asistente del juego, 25-dic): lo de cada baja va por turnos a uno del grupo y el turno salta
     * al que tiene la recogida apagada. Buscando una pieza, recogen solo los que la buscan ([roidle.nucleo.PlanDeFarmeo.quienesRecogen]) y lo
     * que mata cualquiera les toca a ellos: a los demás se les apaga mientras dura, y [vigiaDeLaRecogida] mide lo que le llega a cada uno. Lo
     * medido no la vuelve a encender (v1.372), y la config de su papel tampoco ([Autopiloto.calcularAcompanante] la deja como esté: hasta la
     * v1.371 la encendía en cada guardado y, a la tercera vez que esta la apagaba, quedaba encendida).
     *
     * Con la v1.372 se midió en el grupo de Angel que apagarla no cambia a quién le llega. Desde la v1.373 se prueban las otras formas que
     * tiene el Bot ([roidle.nucleo.RecogidaDirigida.Forma]: con lo que sueltan los monstruos en sus «Objetos ignorados», apagada o encendida),
     * y la búsqueda sigue aunque quien lleva el grupo no esté, mientras cace ahí alguno de los que recogen ([hayQuienRecoja]).
     */
    private fun recogidaAcompanante(c: Companero) {
        val a = c.a
        val cfg = a.config ?: return
        val ahora = System.currentTimeMillis()
        // Con otra config en camino se armaría sobre la vieja y, al llegar después, desharía la nueva (ataques, apoyo, pociones).
        if (a.paso != Paso.CAZANDO || c.sesion.muerto || c.sesion.pruebaCanalPase || c.sesion.enMandado || c.sesion.configuracionPendiente || ahora - c.ultimaRecogida < 15_000) return
        // Solo en un mapa de caza: en una ciudad o un mapa sin datos la lista de lo que sueltan salía vacía y se guardaba igual.
        if (Registro.esMapaDeCaza(a.mapa) != true) return
        c.ultimaRecogida = ahora
        var nueva: org.json.JSONObject? = null
        // Prueba (sin bolsa común): ignorar lo que sueltan los monstruos del mapa, por si su bot recoge lo de sus presas
        // aunque la recogida esté apagada; así caería al suelo y lo recogería quien lleva el grupo. Con bolsa común, nada ignorado.
        // Cazando aparte (v1.200: su prueba de clase, el mapa del líder cerrado, el nivel) quien lleva el grupo no está para recogerlo: recoge
        // lo suyo. Con ella en su plaza (30–60 min) tampoco: no está en el mapa para recogerlo (v1.278).
        // Su grupo (v1.292): el de la cuenta del lugar 0 o el que lleva otra de tus cuentas, con la regla de ese grupo (antes, la del primero
        // para todas, y la que seguía a otra líder recogía igual).
        val suya = suLider(c)
        val conSuGrupo = if (suya != null) conSuLider(c) && suya.a.paso == Paso.CAZANDO && suya.sesion.regresoDeLaVisita == null
            else conElGrupo(c) && sesion?.paso == Paso.CAZANDO && ranurasExternas == null && !principalEnPracaAhora()
        val comun = if (suya != null) suya.a.numeroDeGrupo?.let { Preferencias.reparto(this).grupo(it).botinComun } ?: true else Preferencias.botinComunCache
        val recoge = suya?.a?.quien() ?: nombrePrincipal.ifBlank { "quien lleva el grupo" }
        // Quién recoge (v1.371): en la búsqueda de piezas de su grupo (el de la cuenta del lugar 0, el que lleva otra de tus cuentas o el suyo
        // si lo lleva ella), con la regla de ese grupo.
        val enEquipo = roidle.nucleo.CazaPorSuCuenta.Tipo.EQUIPO
        // Con los suyos (v1.373): en el mapa de la búsqueda con su grupo, esté o no quien lo lleva. Hasta la v1.372 hacía falta que quien lleva
        // el grupo estuviera cazando: con él a mano en el juego, reconectándose o en su plaza se les volvía a encender la recogida a todos.
        val (deEquipo, conLosSuyos, suComun) = when {
            suya != null -> Triple(suya.objetivo?.takeIf { it.tipo == enEquipo && a.mapa == it.mapa.mapa }?.recogen, conSuLider(c), comun)
            a.lideraGrupo -> Triple(c.objetivo?.takeIf { it.tipo == enEquipo && a.mapa == it.mapa.mapa }?.recogen, true,
                a.numeroDeGrupo?.let { Preferencias.reparto(this).grupo(it).botinComun } ?: true)
            a.independiente -> Triple(null, false, comun)
            else -> Triple(FarmeoDeEquipo.salida?.takeIf { FarmeoDeEquipo.enElMapa && a.mapa == it.mapa && farmeaEquipo() }?.recogen, conElGrupo(c), comun)
        }
        // Lo mismo con lo que su grupo junta para una misión (v1.371; la búsqueda de piezas va primero): recogen solo los que lo juntan.
        val junta = (if (deEquipo != null) null else when {
            suya != null -> juntaDe(suya)
            a.lideraGrupo -> juntaDe(c)
            a.independiente -> null
            else -> juntaDeAhora()
        })?.takeIf { a.mapa == it.mapa }
        val recogen = deEquipo ?: junta?.recogen
        val por = if (junta != null) FarmeoDeEquipo.MISION else FarmeoDeEquipo.EQUIPO
        // Solo si la recogida se dirige (v1.375, [roidle.nucleo.RecogidaDirigida.dirige]): con lo medido en el juego, no; recogen todos.
        val dirigida = conLosSuyos && !recogen.isNullOrEmpty() && suComun && roidle.nucleo.RecogidaDirigida.dirige() && hayQuienRecoja(recogen, a.mapa, ahora)
        val leToca = roidle.nucleo.RecogidaDirigida.enciende(a.quien(), recogen, dirigida, suComun)
        // Cómo se le quita lo de los monstruos a quien no le toca (v1.373): la forma que se usa o se prueba ahora. Null = recoge como siempre.
        val forma = if (leToca) null else roidle.nucleo.RecogidaDirigida.forma(partidaDeLaRecogida?.first == a.mapa)
        val enciende = forma?.apaga != true
        val delMapa = roidle.nucleo.ConfigDeRol.botinDelMapa(a.mapa, Registro.datos)
        val ligada = roidle.nucleo.EditarConfig.recogerDe(cfg).first
        val conFiltro = delMapa.isNotEmpty() && roidle.nucleo.ConfigDeRol.ignoradosDe(cfg) == roidle.nucleo.ConfigDeRol.losQueCaben(delMapa)
        vigilarLaRecogida(a.quien(), dirigida, !ligada, leToca, c.a.botin, a.mapa, ahora, por, conFiltro, forma, a.abatesSesion?.toLong())
        // Lo que se anota, solo si se manda (v1.372: antes se anotaba cada 15 s aunque ya se hubiera dejado de insistir).
        val notas = ArrayList<String>()
        val quienes = recogen.orEmpty().joinToString(" y ")
        roidle.nucleo.ConfigDeRol.recogida(cfg, enciende)?.let {
            nueva = it
            notas.add("[${a.quien()}] " + (if (enciende && forma != null) "$por: vuelvo a encender su recogida: ahora pruebo con ella encendida y lo que sueltan los monstruos en sus «Objetos ignorados»."
                else if (enciende) "Vuelvo a encender su recogida."
                else if (junta != null) "Misión: apago su recogida mientras el grupo junta ${objetoDe(junta)} para «${junta.mision}»: con la Bolsa común, " +
                    "lo que mate le toca a quien lo junta ($quienes)."
                else "Equipo: apago su recogida mientras dura la búsqueda: con la Bolsa común, lo que mate le toca a quien recoge ($quienes)."))
        }
        // Lo que ignora al recoger. En la búsqueda con la Bolsa común (v1.373), si la forma de ahora lo pide, lo que sueltan los monstruos del
        // mapa. Cazando su propia zona («Farmar por conta própria», v1.351), también lo suyo: quien lleva el grupo no está ahí.
        val ids = if (forma?.ignora == true) delMapa
            else roidle.nucleo.ConfigDeRol.botinQueDeja(cfg, comun, conSuGrupo && !(suya == null && a.independiente), a.mapa, Registro.datos)
        roidle.nucleo.ConfigDeRol.ignorarAlRecoger(nueva ?: cfg, ids)?.let {
            nueva = it
            notas.add("[${a.quien()}] " + (if (forma?.ignora == true) "$por: pongo en sus «Objetos ignorados» lo que sueltan los monstruos de ${a.mapa} (${ids.size} objetos): " +
                    "prueba para que lo que mate le toque a quien recoge ($quienes). Al terminar se los quito."
                else if (comun) "Con bolsa común: no ignora ningún objeto al recoger."
                else if (ids.isEmpty()) "Caza aparte de quien lleva el grupo: no ignora nada al recoger (nadie más lo recogería)."
                else "Sin bolsa común: ignora al recoger lo que sueltan los monstruos de ${a.mapa} (${ids.size} objetos), para que lo recoja $recoge (prueba)."))
        }
        // Ya está como se pidió: el servidor lo dejó así, y la cuenta de intentos seguidos vuelve a cero (v1.372). Antes no volvía nunca: si otra
        // cosa la cambiaba después (tú en el juego, o la config de su papel, que hasta la v1.371 la encendía), a la tercera se dejaba de insistir.
        if (nueva == null) c.vecesRecogida = 0
        nueva?.let {
            // Lo mismo, 3 veces seguidas, y el servidor no lo deja así: se deja de insistir hasta que cambie (antes, cada 15 s para siempre).
            val ignorar = it.optJSONObject("coleta")?.optJSONArray("ignorar")?.let { l -> (0 until l.length()).map { i -> l.opt(i).toString() }.sorted() }
            val firma = (roidle.nucleo.EditarConfig.recogerDe(it).toString() + ignorar).hashCode()
            if (firma != c.firmaRecogida) { c.firmaRecogida = firma; c.vecesRecogida = 0 }
            if (c.vecesRecogida >= 3) return
            c.vecesRecogida++
            notas.forEach { n -> Registro.anotar(n) }
            c.sesion.guardarConfig(it)
        }
    }

    /** Sin nadie que recoja en el mapa más que esto (v1.373), vuelven a recoger todos; menos (un mandado: la tienda, el refino), no se toca nada. */
    private val SIN_QUIEN_RECOJA_MS = 3 * 60_000L
    /** Por mapa, la última vez que uno de los que recogen cazaba ahí. */
    private val seRecogeEn = HashMap<String, Long>()

    /**
     * Si alguno de [recogen] caza ahora en [mapa], o salió hace poco (v1.373). Mientras lo haya, a los demás no se les devuelve la recogida
     * aunque quien lleva el grupo no esté (Angel, 26-dic: «un soporte salió a refinar y al regresar al mapa no desactivó la recogida y le
     * empezaron a llegar items»: llevaba a Draus a mano en el juego, y con él fuera la app daba la búsqueda por interrumpida). Sin nadie que
     * recoja, lo de los monstruos no se queda sin dueño: a los [SIN_QUIEN_RECOJA_MS] vuelven a recoger todos.
     */
    private fun hayQuienRecoja(recogen: Set<String>, mapa: String, ahora: Long): Boolean {
        val aqui = companeros.any { o -> o.a.paso == Paso.CAZANDO && !o.sesion.muerto && o.a.mapa == mapa && roidle.nucleo.PlanDeFarmeo.recoge(o.a.quien(), recogen) } ||
            (sesion?.let { it.paso == Paso.CAZANDO && !it.muerto } == true && Registro.mapaActual == mapa && roidle.nucleo.PlanDeFarmeo.recoge(Autopiloto.nombrePrincipal(), recogen))
        if (aqui) seRecogeEn[mapa] = ahora
        return aqui || ahora - (seRecogeEn[mapa] ?: 0L) < SIN_QUIEN_RECOJA_MS
    }

    /** Mide lo que le llega a cada uno en una salida donde no recogen todos (v1.372; en la v1.371, solo a los de la recogida apagada). */
    private val vigiaDeLaRecogida = roidle.nucleo.RecogidaDirigida.Vigia()
    /** Lo último que se concluyó de esas medidas y ya se anotó (v1.372; desde la v1.373, de qué forma): se anota otra vez solo si cambia. */
    private var veredictoDeLaRecogida: Pair<roidle.nucleo.RecogidaDirigida.Forma, roidle.nucleo.RecogidaDirigida.Veredicto>? = null
    /**
     * El punto de partida (v1.373), con su mapa: lo que le llega a quien recoge mientras a los demás les sigue llegando. Con él se prueban
     * las otras formas de quitarles la recogida y se ve si lo suyo le pasa a quien recoge o se pierde. Se mide en cada arranque de la app.
     */
    private var partidaDeLaRecogida: Pair<String, roidle.nucleo.RecogidaDirigida.Partida>? = null
    /**
     * Cómo está cada uno en la salida de ahora, para el informe (v1.372): si su recogida está apagada, si le toca recoger y cuándo se miró.
     * Desde la v1.373, también si tiene lo de los monstruos ignorado, cómo debe quedar ([forma]; null = recoge) y desde cuándo no está así.
     */
    private class EstadoDeRecogida(val quien: String, val apagada: Boolean, val recoge: Boolean, val en: Long, val ignora: Boolean,
                                   val forma: roidle.nucleo.RecogidaDirigida.Forma?, val malDesde: Long) {
        val comoDebe: Boolean get() = malDesde == 0L
    }
    private val estadoDeLaRecogida = java.util.concurrent.ConcurrentHashMap<String, EstadoDeRecogida>()
    /** Lo que tarda en quedar un cambio de la recogida (se manda cada 15 s): más que esto sin quedar como debe, se avisa en el informe. */
    private val CAMBIO_DE_RECOGIDA_MS = 45_000L

    /**
     * La medida en vivo de la recogida dirigida (v1.372): el asistente del juego avisa que puede equivocarse. [quien] está en una salida (o
     * juntando lo de una misión) con la bolsa común donde recogen solo algunos ([dirigida]), con la recogida [apagada] en su bot o encendida, y
     * le toca recoger o no ([recoge]). Se mide lo que le llega de los monstruos de [mapa] y se compara con los demás
     * ([roidle.nucleo.RecogidaDirigida.Vigia.concluir]). Lo que se concluye va al registro, queda guardado y cambia entre cuántos se cuentan las
     * piezas ([roidle.nucleo.PlanDeFarmeo.saltaElTurno]); la recogida de nadie se vuelve a encender por esto (en la v1.371, con 10 objetos
     * recibidos todos volvían a recoger y no se probaba más: Angel, 26-dic, «no desactivan la opción de recoger ítems a quien no le corresponde»).
     *
     * Desde la v1.373 (Angel, 26-dic: «a pesar de estar apagado recogen los ítems… trata de que también ignoren los ítems»): [ignora] si
     * tiene lo de los monstruos en sus «Objetos ignorados», [forma] cómo debe quedar (null = recoge) y los [monstruos] que lleva contados.
     * Se concluye solo con todos como deben estar, y lo concluido decide la forma que sigue ([loConcluidoDeLaRecogida]).
     */
    private fun vigilarLaRecogida(quien: String, dirigida: Boolean, apagada: Boolean, recoge: Boolean, botin: roidle.nucleo.Botin, mapa: String, ahora: Long,
                                  por: String, ignora: Boolean, forma: roidle.nucleo.RecogidaDirigida.Forma?, monstruos: Long?) {
        val k = quien.lowercase()
        if (!dirigida) {
            vigiaDeLaRecogida.dejar(quien)
            if (estadoDeLaRecogida.remove(k) != null) anotarLaRecogida(ahora)
            return
        }
        val comoDebe = roidle.nucleo.RecogidaDirigida.Forma.de(apagada, ignora) == forma
        val previo = estadoDeLaRecogida[k]
        // A uno le cambió la recogida: lo que les llega a todos se mide desde ahora, que no mezcle cómo estaban con cómo quedaron.
        if (previo != null && (previo.apagada != apagada || previo.ignora != ignora)) vigiaDeLaRecogida.deNuevo(ahora)
        estadoDeLaRecogida[k] = EstadoDeRecogida(quien, apagada, recoge, ahora, ignora, forma, if (comoDebe) 0L else previo?.malDesde?.takeIf { it > 0L } ?: ahora)
        vigiaDeLaRecogida.mirar(quien, mapa, apagada, botin.de(roidle.nucleo.ConfigDeRol.botinDelMapa(mapa, Registro.datos)), ahora, ignora, monstruos)
        // Mientras a alguno se le está cambiando la recogida, lo medido mezcla una forma con otra: no se concluye.
        if (estadoDeLaRecogida.values.all { it.comoDebe })
            vigiaDeLaRecogida.concluir(partidaDeLaRecogida?.takeIf { it.first == mapa }?.second)?.let { loConcluidoDeLaRecogida(it, mapa, ahora, por) }
        anotarLaRecogida(ahora)
    }

    /**
     * Lo que sigue a una medida entera (v1.373). Queda guardado lo que da esa forma ([roidle.nucleo.RecogidaDirigida.sabido]); si a los que
     * no recogen les sigue llegando, lo que le llega a quien recoge es el punto de partida para probar la forma siguiente; y si con una no
     * les llega, se sabe por ese punto de partida si lo suyo le pasa a quien recoge (se queda) o no le llega a nadie (se deshace). Las
     * piezas se cuentan solo entre los que recogen cuando una forma pasa ([roidle.nucleo.PlanDeFarmeo.saltaElTurno]).
     */
    private fun loConcluidoDeLaRecogida(c: roidle.nucleo.RecogidaDirigida.Conclusion, mapa: String, ahora: Long, por: String) {
        val rd = roidle.nucleo.RecogidaDirigida
        val antes = rd.forma(partidaDeLaRecogida?.first == mapa)
        var faltaPartida = false
        if (c.veredicto == roidle.nucleo.RecogidaDirigida.Veredicto.NO_SALTA && c.esperado >= rd.ESPERADO_MIN) {
            if (c.recoge.objetos >= rd.UMBRAL_DE_PARTIDA) partidaDeLaRecogida = mapa to roidle.nucleo.RecogidaDirigida.Partida(c.recoge.porCien, c.recoge.ritmo, c.esperado)
            // A quien recoge todavía le llegó poco para comparar después: se sigue midiendo sobre lo mismo.
            else faltaPartida = partidaDeLaRecogida?.first != mapa && rd.porProbar().any { it != c.forma }
        }
        val sabido = rd.sabido + (c.forma to c.resultado)
        if (sabido != rd.sabido) { rd.sabido = sabido; Preferencias.guardarFormasDeRecogida(this, rd.aTexto(sabido)) }
        val sigue = rd.forma(partidaDeLaRecogida?.first == mapa)
        val medido = rd.textoDe(vigiaDeLaRecogida.medidas()) + " → " + when (c.veredicto) {
            roidle.nucleo.RecogidaDirigida.Veredicto.NO_SALTA -> if (c.forma == roidle.nucleo.RecogidaDirigida.Forma.APAGADA) "el juego no salta el turno de quien la tiene apagada" else "les sigue llegando igual"
            roidle.nucleo.RecogidaDirigida.Veredicto.SALTA -> if (c.forma == roidle.nucleo.RecogidaDirigida.Forma.APAGADA) "el juego salta el turno de quien la tiene apagada" else "no les llega lo de los monstruos"
            roidle.nucleo.RecogidaDirigida.Veredicto.PASA -> "no les llega lo de los monstruos y a quien recoge le llega más (${c.comparado()}): lo suyo le pasa a quien recoge"
            roidle.nucleo.RecogidaDirigida.Veredicto.SE_PIERDE -> "no les llega lo de los monstruos, pero a quien recoge tampoco le llega más (${c.comparado()}): lo suyo no le llega a nadie"
        } + " (medido a las ${java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date(ahora))})"
        if (c.forma == roidle.nucleo.RecogidaDirigida.Forma.APAGADA) FarmeoDeEquipo.recogidaMedida = medido else FarmeoDeEquipo.recogidaMedidaCon = FarmeoDeEquipo.recogidaMedidaCon + (c.forma.nombre to medido)
        // Se mide de nuevo desde aquí: lo de después no se mezcla con lo ya concluido.
        if (!faltaPartida) vigiaDeLaRecogida.olvidar()
        val dicho = c.forma to c.veredicto
        if (dicho != veredictoDeLaRecogida || sigue != antes) {
            veredictoDeLaRecogida = dicho
            Registro.anotar("$por: ${c.texto()}" + when {
                sigue == antes -> if (c.resultado == roidle.nucleo.RecogidaDirigida.Resultado.PASA && c.forma != roidle.nucleo.RecogidaDirigida.Forma.APAGADA) " Queda así." else ""
                sigue == null -> " Vuelven a recoger todos."
                sigue.ordinal > c.forma.ordinal -> " Ahora pruebo ${sigue.nombre}: en unos minutos se sabe si así lo suyo le llega a quien recoge."
                c.resultado == roidle.nucleo.RecogidaDirigida.Resultado.SE_PIERDE -> " Lo deshago: quedan ${sigue.nombre}."
                else -> " Ya probé todas las formas que tiene el Bot y con ninguna cambia a quién le llega: quedan ${sigue.nombre}."
            })
        }
        val salta = rd.vaAQuienRecoge()
        if (salta != roidle.nucleo.PlanDeFarmeo.saltaElTurno) {
            roidle.nucleo.PlanDeFarmeo.saltaElTurno = salta
            // Las piezas se cuentan de otra manera: la salida se elige otra vez.
            farmeoEvaluadoEn = 0L
            reelegirLoSuyo()
        }
    }

    /** Para el informe (v1.372): quién recoge ahora, a quién se le apagó, a quién no se le pudo apagar y lo que le llega a cada uno. */
    private fun anotarLaRecogida(ahora: Long) {
        // El que dejó de mirarse (se desconectó, ya no caza): fuera a los 2 min.
        estadoDeLaRecogida.values.removeIf { ahora - it.en > 120_000L }
        val estado = estadoDeLaRecogida.values.sortedBy { it.quien.lowercase() }
        FarmeoDeEquipo.recogidaEn = ahora
        val rd = roidle.nucleo.RecogidaDirigida
        fun nombres(f: (EstadoDeRecogida) -> Boolean) = estado.filter(f).map { it.quien }.takeIf { it.isNotEmpty() }?.joinToString(", ")
        // El que no está como debe: recién cambiado (el guardado tarda), no es un aviso todavía.
        fun mal(e: EstadoDeRecogida) = !e.comoDebe && ahora - e.malDesde >= CAMBIO_DE_RECOGIDA_MS
        val midiendo = rd.textoDe(vigiaDeLaRecogida.medidas())
        FarmeoDeEquipo.recogida = if (estado.isEmpty()) "" else listOfNotNull(
            nombres { it.comoDebe && it.forma == null }?.let { "recoge${if (", " in it) "n" else ""} $it" },
            nombres { it.comoDebe && it.forma == roidle.nucleo.RecogidaDirigida.Forma.APAGADA }?.let { "apagada a $it" },
            nombres { it.comoDebe && it.forma == roidle.nucleo.RecogidaDirigida.Forma.APAGADA_Y_FILTRO }?.let { "apagada y con lo de los monstruos en sus «Objetos ignorados» a $it" },
            nombres { it.comoDebe && it.forma == roidle.nucleo.RecogidaDirigida.Forma.FILTRO }?.let { "encendida y con lo de los monstruos en sus «Objetos ignorados» a $it" },
            nombres { !it.comoDebe && !mal(it) }?.let { "cambiando la de $it" },
            nombres { mal(it) && !it.apagada && it.forma?.apaga == true }?.let { "OJO, sigue encendida y debía quedar apagada: $it" },
            nombres { mal(it) && it.apagada && it.forma?.apaga != true }?.let { "OJO, sigue apagada y ${if (estado.any { e -> mal(e) && e.apagada && e.forma == null }) "le toca recoger" else "debía quedar encendida"}: $it" },
            nombres { mal(it) && it.apagada == (it.forma?.apaga == true) }?.let { "OJO, sus «Objetos ignorados» no quedaron como debían: $it" },
            midiendo.takeIf { it.isNotEmpty() }?.let { "midiendo lo que les llega — $it" },
        ).joinToString(" · ")
    }

    private var ultimaRecogidaPrincipal = 0L
    /** Lo último que se le pidió a su recogida (encendida o apagada, y sus «Objetos ignorados»): el tope de 3 intentos es por pedido. */
    private var recogidaPrincipalPedida: String? = null
    /** Por qué la app le apagó la recogida a quien lleva el grupo: «Equipo» o «Misión» (para decirlo al devolvérsela). */
    private var recogidaPrincipalPor = FarmeoDeEquipo.EQUIPO
    private var vecesRecogidaPrincipal = 0

    /** El objeto que junta una misión, con su nombre. */
    private fun objetoDe(j: roidle.nucleo.RecogidaDirigida.Junta): String = Registro.datos.objeto(j.itemId)?.nombre ?: "el objeto ${j.itemId}"

    /** Lo que el grupo de quien lleva el autopiloto junta ahora para una misión (v1.371), si su piloto sigue en eso (lo mira cada 30 s). */
    private fun juntaDeAhora(): roidle.nucleo.RecogidaDirigida.Junta? = FarmeoDeEquipo.junta?.takeIf {
        Registro.piloto.activo && mapaDelPiloto == roidle.nucleo.Lugar.base(it.mapa) && !Registro.grupoMiembro && ranurasExternas == null &&
            System.currentTimeMillis() - loDeLaMisionEn < 5 * 60_000L
    }

    /** Lo que junta para una misión el grupo que lleva [l] (v1.371), si su piloto sigue en eso. */
    private fun juntaDe(l: Companero): roidle.nucleo.RecogidaDirigida.Junta? = l.junta?.takeIf { l.a.piloto.activo && l.mapaDelPiloto == it.mapa }

    /**
     * Quién junta lo que pide [paso] en el grupo de [lider] (null = el de quien lleva el autopiloto) con [suyas] (v1.371,
     * [roidle.nucleo.RecogidaDirigida.paraJuntar]): el dueño de la misión (el curso del Eden de un acompañante es «grupo:ranura:curso»), los que
     * tienen a medias una que pide lo mismo y el que anda corto de zeny. Null si no pide juntar nada, sin nadie más o sin la bolsa común
     * ([comun]): con «Quien recoge, gana» el objeto es de quien más daño le hizo al monstruo, y apagar la recogida no lo cambia.
     */
    private fun juntaDeLaMision(paso: roidle.nucleo.PasoPiloto.Cazar, titulo: String, lider: Companero?, suyas: List<Companero>, comun: Boolean): roidle.nucleo.RecogidaDirigida.Junta? {
        val item = paso.itemId ?: return null
        if (!comun || suyas.isEmpty()) return null
        val elLider = lider?.a?.quien() ?: Autopiloto.nombrePrincipal()
        if (elLider.isBlank()) return null
        val grupo = listOf(elLider to (if (lider != null) lider.a.parametro("Zeny") else Registro.parametro("Zeny"))) + suyas.map { it.a.quien() to it.a.parametro("Zeny") }
        val misiones = mapOf(elLider to (if (lider != null) lider.a.misiones else Registro.misiones)?.misiones.orEmpty()) +
            suyas.associate { it.a.quien() to it.a.misiones?.misiones.orEmpty() }
        val ranura = roidle.nucleo.PilotoDeMisiones.ranuraDelGrupo(paso.mision)
        val dueno = if (ranura == null) elLider else (suyas.firstOrNull { it.a.ranura == ranura }?.a ?: ConOtroTelefono.de(ranura))?.quien().orEmpty()
        return roidle.nucleo.RecogidaDirigida.Junta(titulo, dueno, paso.mapa, item, roidle.nucleo.RecogidaDirigida.paraJuntar(item, dueno, misiones, grupo))
    }

    private fun anotarJunta(prefijo: String, j: roidle.nucleo.RecogidaDirigida.Junta?) {
        if (j == null || j.recogen.isEmpty()) return
        val varios = j.recogen.size > 1
        Registro.anotar("${prefijo}Misión «${j.mision}»: con la Bolsa común recoge${if (varios) "n" else ""} solo ${j.recogen.joinToString(" y ")} mientras el grupo junta " +
            "${objetoDe(j)}: lo que mata cualquiera del grupo le${if (varios) "s" else ""} toca a ${if (varios) "ellos" else "quien lo junta"}.")
    }

    /** Cuándo miró el piloto por última vez lo de la misión que caza con el grupo ([reglaDeLaMision]). */
    @Volatile private var loDeLaMisionEn = 0L
    private var misionZonasDe = ""
    private var misionZonasEn = 0L

    /**
     * La regla de «Farmear el equipo», también para las misiones que caza el grupo (v1.371; Angel, 26-dic: «Aplica la misma regla para misiones
     * en grupo y para cuando uno tenga que hacer sus misiones del eden»). Mientras el piloto caza [paso] con el grupo:
     * - si pide juntar un objeto, con la bolsa común lo recogen solo los que lo juntan ([juntaDeLaMision]; [recogidaAcompanante] y
     *   [recogidaPrincipal] apagan la de los demás y la devuelven al terminar): lo que mata cualquiera del grupo les toca a ellos. Desde la
     *   v1.375 esto no se hace: medido en el juego, no les toca más ([roidle.nucleo.RecogidaDirigida.dirige]) y recogen todos;
     * - y si elegiste «Farmear por mi cuenta» para el grupo (v1.375; antes, una opción de «Hacer las misiones solas»), cada uno caza su zona del
     *   mismo mapa ([zonasDeLaMision]). La wiki del juego («Jogar em grupo»): «o abate feito no mesmo mapa conta para as missões e a Jornada dos membros,
     *   em qualquer canal».
     * [paso] null = el piloto no caza nada con el grupo ahora: se suelta.
     */
    private fun reglaDeLaMision(paso: roidle.nucleo.PasoPiloto.Cazar?, titulo: String?) {
        loDeLaMisionEn = System.currentTimeMillis()
        val comps = if (paso == null) emptyList() else companeros.filter { conElGrupo(it) }
        val junta = paso?.let { juntaDeLaMision(it, titulo ?: it.mision, null, comps, Preferencias.botinComunCache) }
        val antes = FarmeoDeEquipo.junta
        FarmeoDeEquipo.junta = junta
        if (junta?.recogen != antes?.recogen || junta?.itemId != antes?.itemId) {
            anotarJunta("", junta)
            // La recogida de cada uno se mira ya, sin esperar sus 15 s.
            ultimaRecogidaPrincipal = 0L; companeros.forEach { it.ultimaRecogida = 0L }
        }
        if (paso == null) soltarZonasDelPase(FarmeoDeEquipo.MISION) else zonasDeLaMision(paso, titulo ?: paso.mision, comps)
        marcarZonasDelPase()
    }

    /** Lo que da [repartoDe]: quiénes cazan su zona y si ya se contó a todos los que van con el grupo ([completo]; si no, se mira otra vez en un minuto). */
    private class RepartoDeAhora(val reparto: roidle.nucleo.PilotoDelPase.Reparto, val completo: Boolean)

    /**
     * Quiénes cazan su zona de [mapa] con «Farmear por mi cuenta» (v1.378; [roidle.nucleo.PilotoDelPase.repartir]): la misma cuenta para la caza de
     * siempre, el pase, las cartas y las misiones. Cuentan todos los que cazan con el grupo, también el que en ese momento vuelve de la tienda o revive
     * (hasta la v1.377, en el pase, las cartas y las misiones ese podía quedarse con el líder hasta la cuenta siguiente, 15 min). [junto]: lo que rinde
     * ahí el grupo junto, si ya se sabe. Null si todavía faltan los números del grupo.
     */
    private fun repartoDe(mob: Int?, mapa: String, ignorar: List<Int>, comps: List<Companero>, yo: roidle.nucleo.Luchador,
                          junto: roidle.nucleo.PilotoDelPase.Mapa? = null): RepartoDeAhora? {
        val d = Registro.datos
        val (grupo, integrantes) = Autopiloto.grupoParaFarmear(yo, presentes = false) ?: return null
        // Donde no se puede calcular nada, cada uno caza su zona igual (sin decir números).
        val m = junto ?: roidle.nucleo.PilotoDelPase.juntos(mob, mapa, ignorar, grupo, d, Registro.catalogo, Preferencias.expRepartidaCache, Registro.calibracion)
            ?: roidle.nucleo.PilotoDelPase.Mapa(mapa, 0.0, ignorar.sorted(), roidle.nucleo.Riesgo.SEGURO)
        return RepartoDeAhora(
            roidle.nucleo.PilotoDelPase.repartir(mob, m, integrantes, grupo, d, Registro.catalogo, Preferencias.expRepartidaCache, Registro.calibracion),
            (comps.map { it.a } + lasDeAlla()).all { a -> a.farmarPorConta != null && integrantes.any { it.nombre.equals(a.quien(), ignoreCase = true) } })
    }

    /** Desde cuándo vale una cuenta de [repartoDe] hecha en [ahora]: se repite a los 15 min, o al minuto si faltaban los números de alguien. */
    private fun contadoEn(r: RepartoDeAhora?, ahora: Long): Long = if (r?.completo == true) ahora else ahora - 14 * 60_000L

    /**
     * «Bruma, Vesper cazan su zona de Desierto Sograt (03) con «Farmear por mi cuenta» (≈ 1983 monstruos por hora entre todos; juntos, ≈ 1079)», para el
     * registro ([que]: a quién matan); sin los números donde no se puede calcular (v1.378).
     */
    private fun cazanSuZona(z: roidle.nucleo.PilotoDelPase.Zonas, mapa: String, que: String): String =
        "${z.farmean.joinToString(", ")} caza${if (z.farmean.size > 1) "n" else ""} su zona de $mapa con «Farmear por mi cuenta»" +
            (if (z.abatesHora > 0 && z.juntos > 0) " (≈ ${z.abatesHora.toInt()} $que por hora entre todos; juntos, ≈ ${z.juntos.toInt()})" else "")

    /** A quién le cuesta ese mapa, según el cálculo (v1.378; caza su zona igual): « Según el cálculo, Vesper toma ahí ≈ 747 pociones por hora.», o nada. */
    private fun aQuienLeCuesta(z: roidle.nucleo.PilotoDelPase.Zonas): String =
        if (z.justos.isEmpty()) "" else " Según el cálculo, ${z.justos.joinToString("; ") { it.texto() }}."

    /**
     * La misión que caza el piloto con cada uno en su zona (v1.371, si lo elegiste), como [zonasDelPase]: en el mapa de la misión y con lo que
     * ignora el líder para ella. Lo que pide juntar un objeto, solo con la bolsa común: sin ella el objeto es de quien más daño le hace al monstruo,
     * y lo que mate otro en su zona no le llega a quien lo junta.
     */
    private fun zonasDeLaMision(paso: roidle.nucleo.PasoPiloto.Cazar, titulo: String, comps: List<Companero>) {
        val actual = FarmeoDeEquipo.zonasDelPase
        val ignorar = paso.ignorar
        val yo = Registro.luchador()
        if (!Preferencias.porSuCuenta(this) || comps.isEmpty() && lasDeAlla().isEmpty() || ignorar == null || yo == null || FarmeoDeEquipo.salida != null ||
            (paso.itemId != null && !Preferencias.botinComunCache)) { soltarZonasDelPase(FarmeoDeEquipo.MISION); return }
        // El pase espera mientras el piloto caza: lo suyo se suelta (y lo de una carta o lo de la caza de siempre, v1.375).
        if (actual != null && actual.de != FarmeoDeEquipo.MISION) soltarZonasDelPase(actual.de)
        val mob = paso.objetivo.monstruo
        val clave = "${paso.mision}|$mob|${paso.mapa}|${comps.map { it.a.quien() }.sorted().joinToString(",")}${ConOtroTelefono.quienes}|${ignorar.sorted().hashCode()}"
        val ahora = System.currentTimeMillis()
        if (clave == misionZonasDe && ahora - misionZonasEn < 15 * 60_000L) return
        val d = Registro.datos
        val suya = FarmeoDeEquipo.zonasDelPase?.takeIf { it.de == FarmeoDeEquipo.MISION }
        val antes = suya?.takeIf { it.mision == paso.mision && it.mapa == paso.mapa }?.zonas?.farmean
        val cuenta = repartoDe(mob, paso.mapa, ignorar, comps, yo)
        misionZonasDe = clave; misionZonasEn = contadoEn(cuenta, ahora)
        // Sin los números del grupo por un momento: siguen como estaban.
        if (cuenta == null && antes != null) return
        val r = cuenta?.reparto
        val z = r?.zonas
        if (z == null && suya != null) soltarZonasDelPase(FarmeoDeEquipo.MISION).also { misionZonasDe = clave }
        if (z != null) FarmeoDeEquipo.zonasDelPase = FarmeoDeEquipo.ZonasDelPase(mob, paso.mapa, z, FarmeoDeEquipo.MISION, paso.mision, ignorar)
        if (z?.farmean != antes) {
            companeros.forEach { it.configurarPronto = true }
            val que = mob?.let { d.monstruos[it]?.nombre } ?: "monstruos"
            if (z != null) Registro.anotar("Misión «$titulo»: cada uno en su zona — ${cazanSuZona(z, d.mapas[paso.mapa]?.nombre ?: paso.mapa, que)}: " +
                "lo que se mata en el mismo mapa cuenta para las misiones de todos.${aQuienLeCuesta(z)}")
            else if (antes != null) Registro.anotar("Misión «$titulo»: vuelven a cazar juntos: ${r?.porQueJuntos.orEmpty()}.")
        }
    }

    /** Lo que dice el piloto de la misión que caza, además: quién recoge y quién caza su zona (v1.371). */
    private fun textoDeLaRegla(): String {
        val j = juntaDeAhora()?.takeIf { it.recogen.isNotEmpty() }
        val z = FarmeoDeEquipo.zonasDelPase?.takeIf { it.de == FarmeoDeEquipo.MISION }
        return (j?.let { " · recoge${if (it.recogen.size > 1) "n" else ""} solo ${it.recogen.joinToString(" y ")}" } ?: "") +
            (z?.let { " · cada uno en su zona: ${it.zonas.farmean.joinToString(", ")}" } ?: "")
    }

    /**
     * La recogida de quien lleva el grupo (v1.371): en una búsqueda de piezas (o juntando lo que pide la misión de otro) con la bolsa común donde recogen solo otros, se le apaga
     * mientras dura (lo que mata les toca a ellos) y al terminar se le vuelve a encender; si busca una pieza y la tenía apagada, se le
     * enciende (con la bolsa común no le tocaría nunca). Fuera de eso no se toca: si la apagaste tú, queda apagada. Cada 15 s, y lo mismo
     * hasta 3 veces seguidas.
     *
     * Desde la v1.373, de la forma que toque ([roidle.nucleo.RecogidaDirigida.forma]): apagada, apagada y con lo que sueltan los monstruos
     * del mapa en sus «Objetos ignorados», o encendida con eso ignorado. Lo que la app le pone en los ignorados queda anotado
     * ([Preferencias.filtroPuestoPorLaApp]) y al terminar le quita eso y nada más. Y solo mientras alguno de los que recogen cace ahí.
     */
    private fun recogidaPrincipal(s: Sesion) {
        val cfg = Registro.config ?: return
        // Con el nombre con que va en la salida ([Autopiloto.grupoParaFarmear]).
        val nombre = Autopiloto.nombrePrincipal()
        val ahora = System.currentTimeMillis()
        if (nombre.isBlank() || Registro.paso != Paso.CAZANDO || s.muerto || s.enMandado || s.viajando || s.configuracionPendiente || ahora - ultimaRecogidaPrincipal < 15_000) return
        ultimaRecogidaPrincipal = ahora
        val salida = FarmeoDeEquipo.salida?.takeIf { !Registro.grupoMiembro && farmeaEquipo() }
        // Lo que el grupo junta para una misión (v1.371), sin una búsqueda de piezas (va primero).
        val junta = if (salida != null) null else juntaDeAhora()?.takeIf { Registro.mapaActual == it.mapa }
        val aqui = junta != null || (salida != null && FarmeoDeEquipo.enElMapa && Registro.mapaActual == salida.mapa)
        val recogen = if (salida != null) salida.recogen else junta?.recogen
        val por = if (junta != null) FarmeoDeEquipo.MISION else FarmeoDeEquipo.EQUIPO
        val mapa = Registro.mapaActual
        // Con la bolsa común y alguno de los que recogen cazando ahí (v1.373: sin nadie que recoja, lo suyo no se le quita a nadie).
        // Y solo si la recogida se dirige (v1.375): con lo medido en el juego, no; recogen todos y se le devuelve la que le apagó la app.
        val dirigida = aqui && !recogen.isNullOrEmpty() && Preferencias.botinComunCache && roidle.nucleo.RecogidaDirigida.dirige() && hayQuienRecoja(recogen, mapa, ahora)
        val leToca = roidle.nucleo.RecogidaDirigida.enciende(nombre, recogen, dirigida, Preferencias.botinComunCache)
        // Cómo se le quita lo de los monstruos (v1.373): la forma que se usa o se prueba ahora. Null = recoge como siempre.
        val forma = if (leToca) null else roidle.nucleo.RecogidaDirigida.forma(partidaDeLaRecogida?.first == mapa)
        val ligada = roidle.nucleo.EditarConfig.recogerDe(cfg).first
        // Sus «Objetos ignorados»: los suyos se quedan como están; lo de los monstruos del mapa lo pone y lo quita la app, y queda anotado cuáles puso.
        val delMapa = roidle.nucleo.ConfigDeRol.botinDelMapa(mapa, Registro.datos)
        val ignorados = roidle.nucleo.ConfigDeRol.ignoradosDe(cfg)
        val puestos = Preferencias.filtroPuestoPorLaApp(this, nombre)
        val suyos = ignorados - puestos
        // Lo que la app agrega a lo suyo (lo del mapa que él no ignoraba ya, hasta donde quepa).
        val agrega = roidle.nucleo.ConfigDeRol.losQueCaben(delMapa, suyos)
        val conFiltro = delMapa.isNotEmpty() && ignorados.containsAll(agrega) && (agrega.isNotEmpty() || suyos.containsAll(delMapa))
        vigilarLaRecogida(nombre, dirigida, !ligada, leToca, Registro.botin, mapa, ahora, por, conFiltro, forma, Registro.abatesSesion?.toLong())
        val porLaApp = Preferencias.recogidaApagadaPorLaApp(this, nombre)
        // La recogida: apagada si la forma lo pide. Encendida si la apagó la app en una salida (vuelve) o si le toca tenerla así en esta: busca
        // una pieza (con la bolsa común no le tocaría nunca) o se prueba con ella encendida. Fuera de eso no se toca: si la apagaste tú, queda.
        val quiere: Boolean? = when {
            forma?.apaga == true -> false
            porLaApp || dirigida -> true
            else -> null
        }
        // Lo ignorado: con la forma que lo pide, lo de los monstruos del mapa además de lo suyo; si no, fuera lo que puso la app.
        val ignorar: Set<Int>? = when {
            forma?.ignora == true -> suyos + agrega
            puestos.isNotEmpty() -> suyos
            else -> null
        }
        var nueva: org.json.JSONObject? = null
        if (quiere != null && quiere != ligada) nueva = roidle.nucleo.ConfigDeRol.recogida(cfg, quiere)
        val cambiaLoIgnorado = ignorar != null && ignorar != ignorados
        if (cambiaLoIgnorado) nueva = roidle.nucleo.ConfigDeRol.ignorarAlRecoger(nueva ?: cfg, ignorar!!) ?: nueva
        if (nueva == null) {
            // Ya está como se pidió: lo que la app tenía anotado de más se olvida.
            if (quiere == true && porLaApp) Preferencias.guardarRecogidaApagadaPorLaApp(this, nombre, false)
            if (forma?.ignora != true && puestos.isNotEmpty()) Preferencias.guardarFiltroPuestoPorLaApp(this, nombre, emptySet())
            vecesRecogidaPrincipal = 0; return
        }
        val pedido = "$quiere|${ignorar?.sorted()}"
        if (recogidaPrincipalPedida != pedido) { recogidaPrincipalPedida = pedido; vecesRecogidaPrincipal = 0 }
        if (vecesRecogidaPrincipal >= 3) return
        vecesRecogidaPrincipal++
        val quienes = recogen.orEmpty().joinToString(" y ")
        if (quiere != null && quiere != ligada) {
            if (!quiere) { Preferencias.guardarRecogidaApagadaPorLaApp(this, nombre, true); recogidaPrincipalPor = por }
            Registro.anotar(when {
                !quiere && junta != null -> "Misión: apago la recogida de $nombre mientras el grupo junta ${objetoDe(junta)} para «${junta.mision}»: con la Bolsa común, " +
                    "lo que mate le toca a quien lo junta ($quienes). Al terminar se la vuelvo a encender."
                !quiere -> "Equipo: apago la recogida de $nombre mientras dura la búsqueda: con la Bolsa común, lo que mate le toca a quien recoge (" +
                    "$quienes). Al terminar se la vuelvo a encender."
                forma != null -> "$por: vuelvo a encender la recogida de $nombre: ahora pruebo con ella encendida y lo que sueltan los monstruos en sus «Objetos ignorados»."
                porLaApp -> "$recogidaPrincipalPor: vuelvo a encender la recogida de $nombre."
                junta != null -> "Misión: enciendo la recogida de $nombre: junta ${objetoDe(junta)} para «${junta.mision}» y, con la Bolsa común, a quien la tiene apagada no le toca nada."
                else -> "Equipo: enciendo la recogida de $nombre: busca una pieza y, con la Bolsa común, a quien la tiene apagada no le toca nada."
            })
        }
        if (cambiaLoIgnorado) {
            if (forma?.ignora == true) {
                Preferencias.guardarFiltroPuestoPorLaApp(this, nombre, ignorar!! - suyos)
                Registro.anotar("$por: pongo en los «Objetos ignorados» de $nombre lo que sueltan los monstruos de $mapa (${(ignorar - suyos).size} objetos): " +
                    "prueba para que lo que mate le toque a quien recoge ($quienes). Al terminar se los quito.")
            } else Registro.anotar("$por: quito de los «Objetos ignorados» de $nombre lo que le puso la app (${puestos.size} objetos).")
        }
        s.guardarConfig(nueva)
    }

    // ── Praças de EXP y Zeny ────────────────────────────────────────────────────────────────────

    /** Última revisión de praças por personaje y hasta cuándo no se insiste con una (nombre:praça → hora). */
    private val pracaRevisada = HashMap<String, Long>()
    private val pracaEsperaHasta = HashMap<String, Long>()
    private val pracaVista = HashMap<String, roidle.nucleo.MandadoDePraca>()
    /** La visita que ya quedó guardada para retomarla (v1.244: la que entra tras cambiar de espacio se guarda al empezar). */
    private val pracaGuardada = HashMap<String, roidle.nucleo.MandadoDePraca>()
    private val pracaVistaFase = HashMap<String, roidle.nucleo.MandadoDePraca.Fase>()
    private val pracaSeDetuvo = HashMap<String, Int>()
    /** Visitas seguidas en que el bot no cazó adentro, por personaje y praça: la espera crece (2 h, 6 h, 18 h, 24 h). */
    private val pracaSinCazar = HashMap<String, Int>()
    /** Sesiones a las que ya se les revisó la visita a medias guardada (una vez por conexión nueva). */
    private val pracaRetomada = HashSet<String>()

    private fun pracaPrincipal(s: Sesion) {
        val nombre = Registro.nombrePersonaje
        alTerminarPraca(s, nombre, "")
        val nivelPropio = Registro.parametro("Nivel base")?.toInt() ?: Registro.luchador()?.nivel
        alTerminarMoneda(s, nombre, "", nivelPropio, Registro.mochila)
        retomarPracaPendiente(s, nombre, "")
        salirDeLaPracaSiSeAleja(s, nivelPropio)
        // La principal de apoyo puro de la línea del Acólito (v1.244): con el grupo, su espacio de apoyo; a su praça entra con el de pelea.
        // Por su build también cuando su papel de ahora es el de quien caza sola (v1.290): si no, entraba con sus atributos de apoyo.
        val apoyoPuro = roidle.nucleo.VagaDePelea.esApoyo(Registro.clase, Autopiloto.build?.id, false, Autopiloto.roles[nombre]?.rol == roidle.nucleo.Rol.APOYO)
        elegirVaga(s, Registro.clase, apoyoPuro, sola = null)
        // La principal: con el pase o el farmeo de cartas también va, de a uno (v1.190): el tiempo de la praça es del día y se pierde, la
        // misión del pase sigue mañana. Antes, como el pase casi nunca para, la principal no
        // entraba nunca y, con ella cazando, el apoyo puro tampoco (InvictoSkuner y Tamiris con sus 30 + 30 min libres al final del día).
        // Con cualquier modo del autopiloto, como los acompañantes (v1.204: antes solo en «Automático», aunque el interruptor de las
        // praças estuviera encendido).
        // Con el piloto de misiones activo también va (v1.280), como los acompañantes: la misión sigue al volver. Solo una prueba de cambio de
        // clase (la suya o la de uno del grupo que caza con ella) va primero. Antes no entraba nunca mientras el piloto tenía algo.
        val otroEnSuPraca = companeros.any { o -> cuentaParaPracaDelPase(o) && enSuPraca(o) } || otraEnSuPlazaAlla()
        val delPiloto = roidle.nucleo.LoDeCadaUno.pilotoYLaPlaza(Registro.piloto.activo, pruebaEnElPiloto())
        val quienDecide = when {
            delPiloto != null -> delPiloto
            // La salida arriesgada (v1.255): la principal es el líder; sin ella el grupo se queda en el mapa del mini jefe.
            salidaArriesgada() != null -> roidle.nucleo.PracaDuranteElPase.SALIDA_ARRIESGADA
            // Con el grupo que lleva el otro teléfono y los pilotos juntos (v1.385), quien va delante aquí es una más: como las demás.
            ConOtroTelefono.decision?.conObjetivo == true -> roidle.nucleo.PracaDuranteElPase.motivo(nombre, quienesLoNecesitan(), otroEnSuPraca)
            Registro.paseObjetivo != null && otroEnSuPraca -> "otro del grupo está en su plaza (durante el pase, de a uno)"
            else -> null
        }
        if (quienDecide != null) {
            if (s.turnoDePraca != null) { Registro.anotar("Plaza de EXP: me tocó en la fila, pero $quienDecide; suelto el lugar."); s.salirDeLaFilaDePraca() }
            return
        }
        val apoya = apoyoPuro
        revisarPraca(s, nombre, "", Registro.clase, Registro.config, apoya, Registro.habilidades().orEmpty().any { it.id == 28 } || (Registro.skills.firstOrNull { it.id == 28 }?.nivel ?: 0) > 0,
            Registro.parametro("HP"), Registro.parametro("HP máximo"), nivel = nivelPropio, pelea = conPelea(s, Registro.clase, apoya)) { min -> municionParaPraca(municionPrincipal, Registro.luchador(), Registro.mochila, Registro.config, apoya, min) }
        // La Moneda de MVP (v1.335): después de la plaza (su tiempo es del día; la moneda no vence), con las mismas esperas por el grupo.
        revisarMoneda(s, nombre, "", Registro.config, Registro.luchador(), nivelPropio, Registro.habilidades(), Registro.spMax(), Registro.pocion(), Registro.mochila, apoya,
            Registro.parametro("HP"), Registro.parametro("HP máximo")) { min -> municionParaPraca(municionPrincipal, Registro.luchador(), Registro.mochila, Registro.config, apoya, min) }
    }

    /**
     * De quién es la prueba de cambio de clase que caza ahora el piloto de la principal (v1.280): "" la suya (del Marco de Classe), el nombre
     * del acompañante si el grupo caza la de él; null si caza otra cosa.
     */
    private fun pruebaEnElPiloto(): String? {
        val actual = Registro.piloto.actual ?: return null
        delGrupoEnElPiloto(actual)?.let { (ranura, que) -> return if (que == DelGrupo.PRUEBA) Acompanantes.quienEs(ranura) ?: "un acompañante" else null }
        return "".takeIf { Registro.misiones?.misiones?.firstOrNull { it.id == actual }?.origen == "marco" }
    }

    private fun pracaAcompanante(c: Companero) {
        val a = c.a
        alTerminarPraca(c.sesion, a.nombre, "[${a.quien()}] ")
        alTerminarMoneda(c.sesion, a.nombre, "[${a.quien()}] ", a.nivel?.toInt(), a.mochila)
        retomarPracaPendiente(c.sesion, a.nombre, "[${a.quien()}] ")
        // Quien juega por su cuenta (v1.269) no espera a nadie ni lo esperan: entra a la suya cuando la tiene libre, como cazando solo.
        val indep = a.independiente
        // El que va muy por encima de quien lleva el grupo (renació o es nuevo) no cuenta con el grupo (no está en [nivelesDelGrupo]): no
        // espera a nadie para la de EXP (v1.278: antes no entraba nunca y, si estaba adentro, lo sacaban). Tampoco el que se queda apoyando
        // (v1.314): no reparte con nadie.
        val nivelConElGrupo = nivelParaLaPlaza(c)
        salirDeLaPracaSiSeAleja(c.sesion, nivelConElGrupo)
        if (a.paso != Paso.CAZANDO) return
        // Con el pase cazando: de a uno y solo si el monstruo no es de su misión; los demás siguen con el pase (que recalcula su mapa
        // sin él). Antes ninguno iba y, como el pase casi nunca para, sus praças se perdían cada día.
        // El que caza aparte del grupo (su nivel, el mapa cerrado, su prueba sola) tampoco espera al pase del grupo (v1.278).
        if (ranurasExternas == null && conObjetivoDelGrupo() && cuentaParaPracaDelPase(c)) {
            // (Siguiendo al otro teléfono, v1.385, también cuenta quien va delante aquí: es una más.)
            val otroEnSuPraca = companeros.any { o -> o !== c && cuentaParaPracaDelPase(o) && enSuPraca(o) } || otraEnSuPlazaAlla() ||
                ConOtroTelefono.sigue && sesion?.let { enSuPraca(it) } == true
            // En una salida arriesgada (v1.255) nadie del grupo del líder se va: el tanque y las curas hacen falta en el mapa del mini jefe.
            val arriesgada = salidaArriesgada()?.let { conElLiderEnLaSalida(c, it) } == true
            val motivo = roidle.nucleo.PracaDuranteElPase.motivo(a.quien(), quienesLoNecesitan(), otroEnSuPraca, arriesgada)
            if (motivo != null) {
                if (c.sesion.turnoDePraca != null) { Registro.anotar("[${a.quien()}] Plaza de EXP: me tocó en la fila, pero $motivo; suelto el lugar."); c.sesion.salirDeLaFilaDePraca() }
                return
            }
        }
        // En su prueba de clase (sola o con el grupo cazándola) no entra a su praça: el cambio de clase va primero. Antes podía irse
        // 30–60 min a mitad de la prueba, con el grupo esperándolo en el mapa de la prueba (y sin curas).
        if (c.pruebaDeClase != null && c.pruebaDeClase != "mestre") {
            if (c.sesion.turnoDePraca != null) { Registro.anotar("[${a.quien()}] Plaza de EXP: me tocó en la fila, pero estoy en mi prueba de clase; suelto el lugar."); c.sesion.salirDeLaFilaDePraca() }
            return
        }
        // Un apoyo puro va a su praça cuando nadie necesita su apoyo: con la principal en la suya, sin principal cazando en la
        // app (en el navegador o desconectada) o con el grupo apagado.
        // Igual cuando caza por su cuenta (fuera del reparto o con el mapa del líder cerrado): el grupo no cuenta con él. Y el apoyo
        // atrasado sigue entrando a la de mortos-vivos con Curar (en la común no hace daño), aunque al cazar solo su papel cambie.
        // En un grupo que lleva otra de tus acompañantes (v1.292), lo mismo con ella: con su líder en su plaza o desconectada.
        val suyo = suLider(c)
        val apoyoLibre = if (suyo != null) suyo.sesion.regresoDeLaVisita != null || suyo.a.paso != Paso.CAZANDO || c.atrasado || c.mapaCerrado != null
            else liderEnSuPlazaAhora() || !ConOtroTelefono.sigue && sesion?.paso != Paso.CAZANDO || ranurasExternas != null || !Preferencias.grupo(this).activo ||
                c.atrasado || c.mapaCerrado != null || indep
        // El apoyo, aunque su papel de ahora sea el de quien caza sola (v1.290: así entraba a su plaza con sus atributos de apoyo, sin el espacio
        // de pelea): con la principal en su plaza, aparte o por su cuenta.
        val apoyo = apoyaConElGrupo(c)
        revisarPraca(c.sesion, a.nombre, "[${a.quien()}] ", a.claseId, a.config, apoyo, a.skills.any { it.id == 28 && it.nivel > 0 },
            a.parametro("HP"), a.parametro("HP máximo"), apoyoLibre, nivel = nivelConElGrupo, pelea = conPelea(c.sesion, a.claseId, apoyo)) { min -> municionParaPraca(c.municion, a.luchador(Registro.datos), a.mochila, a.config, a.esApoyoPuro(), min) }
        // La Moneda de MVP (v1.335): cada uno las suyas. El apoyo no va (no pelea solo con un MVP).
        revisarMoneda(c.sesion, a.nombre, "[${a.quien()}] ", a.config, a.luchador(Registro.datos), a.nivel?.toInt(), a.habilidades(Registro.datos), a.spMax(),
            roidle.nucleo.Pociones.de(a.config?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty(), Registro.datos), a.mochila, apoyo,
            a.parametro("HP"), a.parametro("HP máximo")) { min -> municionParaPraca(c.municion, a.luchador(Registro.datos), a.mochila, a.config, a.esApoyoPuro(), min) }
    }

    /**
     * Lo que pasó en la última visita (una vez): la espera para volver a intentarla depende de cómo terminó (llena, un corte,
     * tu pausa o una muerte: 10 min; no entró: 2 h; el bot no cazó adentro: 2 h, 6 h, 18 h y luego 24 h, para no gastar
     * 3 min del tiempo de hoy en cada intento), y la visita a medias guardada se borra.
     */
    private fun principalEnPracaAhora(): Boolean = sesion?.regresoDeLaVisita != null
    /** Quien lleva el grupo de la cuenta del lugar 0 está en su plaza: ella o, con el grupo en el otro teléfono (v1.385), quien lo lleva allá. */
    private fun liderEnSuPlazaAhora(): Boolean =
        if (ConOtroTelefono.sigue) roidle.nucleo.CoordinadorDeGrupo.esSoloSuyo(ConOtroTelefono.mapaDelLider) else principalEnPracaAhora()

    /** Si [o] está en su praça (o en la Sala de MVP, v1.335), en la fila o con el turno. */
    private fun enSuPraca(o: Companero): Boolean = enSuPraca(o.sesion)
    private fun enSuPraca(s: Sesion): Boolean = s.regresoDeLaVisita != null || s.filaDePraca != null || s.turnoDePraca != null

    /**
     * Si [o] cuenta para «de a uno» con el pase del grupo: el que caza con el grupo o está en su praça (que lo saca un rato). El que juega por
     * su cuenta, caza aparte por el nivel o porque no entra al mapa, o hace su prueba de clase solo, no (v1.278): antes frenaba la praça de
     * la principal y de los del grupo, y lo frenaban a él.
     */
    private fun cuentaParaPracaDelPase(o: Companero): Boolean = roidle.nucleo.LoDeCadaUno.cuentaParaLaPlazaDelPase(o.a.independiente, o.atrasado,
        o.mapaCerrado != null, o.pruebaDeClase != null && o.pruebaDeClase != "mestre" && o.pruebaEnGrupo == null)

    /**
     * Si el apoyo puro de [s] entra a su praça con el espacio de pelea de las builds de puntos (v1.244): de la línea del Acólito y con los
     * espacios que la app puede manejar (el 2 vacío o de pelea).
     */
    private fun conPelea(s: Sesion, clase: Int?, apoyoPuro: Boolean): Boolean =
        roidle.nucleo.VagaDePelea.quiere(clase, apoyoPuro, sola = true) == roidle.nucleo.VagasDeAtributos.PELEA &&
            s.vagas?.let { roidle.nucleo.VagaDePelea.puedeManejar(it) } == true

    /**
     * Adentro de la Praça de EXP, en grupo (v1.244): quien queda 10 niveles o más arriba del de menor nivel sale y vuelve con el grupo. Antes
     * solo se miraba al entrar y adentro se subían muchos niveles de una (la principal 18 min, los arqueros 12), y el de apoyo quedaba fuera
     * del reparto de EXP. Lo que le queda de hoy lo usa cuando el de abajo lo alcance (el tiempo solo corre adentro).
     */
    private fun salirDeLaPracaSiSeAleja(s: Sesion, nivel: Int?) {
        if (nivel == null || !Preferencias.grupo(this).activo) return
        val v = s.pracaActiva?.takeIf { it.fase == roidle.nucleo.MandadoDePraca.Fase.DENTRO && it.praca.id == "exp" } ?: return
        roidle.nucleo.PracaDeExpEnGrupo.motivo(nivel, nivelesDelGrupo())?.let { motivo -> if (v.fase == roidle.nucleo.MandadoDePraca.Fase.DENTRO) s.salirDePracaPorElGrupo(motivo) }
    }

    private fun alTerminarPraca(s: Sesion, nombre: String, quien: String) {
        if (nombre.isBlank()) return
        // El servidor la metió desde la fila (v1.200): la visita sigue adentro y se vuelve a guardar a dónde vuelve y con qué config (al
        // quedar en la fila se borró; si la app se reiniciaba adentro, no sabía volver ni devolver la config de afuera).
        s.pracaActiva?.takeIf { !it.terminado && it === pracaVista[nombre] && pracaVistaFase[nombre] == roidle.nucleo.MandadoDePraca.Fase.FILA }?.let { v ->
            pracaVistaFase[nombre] = v.fase
            Preferencias.guardarPracaPendiente(this, nombre, Preferencias.PracaPendiente(v.regreso, v.configAlVolver?.toString(), System.currentTimeMillis()))
        }
        // La que empezó después de cambiar de espacio (v1.244: entra apenas el juego confirma el de pelea, no al pedirla): a dónde vuelve y con
        // qué config, como al entrar.
        s.pracaActiva?.takeIf { !it.terminado && it !== pracaVista[nombre] && it !== pracaGuardada[nombre] }?.let { v ->
            pracaGuardada[nombre] = v
            Preferencias.guardarPracaPendiente(this, nombre, Preferencias.PracaPendiente(v.regreso, v.configAlVolver?.toString(), System.currentTimeMillis()))
        }
        // La misma visita vuelve a terminar si el servidor la metió desde la fila (estaba en FILA y salió en LISTO).
        val v = s.pracaActiva?.takeIf { it.terminado && (it !== pracaVista[nombre] || it.fase != pracaVistaFase[nombre]) } ?: return
        pracaVista[nombre] = v; pracaVistaFase[nombre] = v.fase
        Preferencias.guardarPracaPendiente(this, nombre, null)
        val k = "$nombre:${v.praca.id}"
        val espera = when (v.resultado) {
            // Quedó en la fila: sin espera, y sin borrar la cuenta de visitas que no cazaron (no hubo visita).
            null -> { if (v.fase != roidle.nucleo.MandadoDePraca.Fase.FILA) { pracaSinCazar.remove(k); pracaSeDetuvo.remove(k) }; 0L }
            roidle.nucleo.MandadoDePraca.Resultado.BIEN -> { pracaSinCazar.remove(k); pracaSeDetuvo.remove(k); pracaMuertes.remove(k); 0L }
            roidle.nucleo.MandadoDePraca.Resultado.LLENA, roidle.nucleo.MandadoDePraca.Resultado.CORTE,
            roidle.nucleo.MandadoDePraca.Resultado.PAUSA -> 10 * 60_000L
            // Morir adentro (v1.192): adentro caza solo, sin curas ni tanque. La primera vez, 30 min; si vuelve a morir en esa praça, hasta
            // mañana (INTERDIK, VIT 4, murió en la de EXP y la siguiente visita iba a ser igual).
            roidle.nucleo.MandadoDePraca.Resultado.MUERTE -> {
                val n = (pracaMuertes[k] ?: 0) + 1
                pracaMuertes[k] = n
                if (n >= 2) 20 * 60 * 60_000L else 30 * 60_000L
            }
            // Dejó de cazar adentro: 10 min, luego 30 min y 2 h si se repite (cada vuelta gastaba 3 min del día sin cazar).
            roidle.nucleo.MandadoDePraca.Resultado.SE_DETUVO -> {
                val n = (pracaSeDetuvo[k] ?: 0) + 1
                pracaSeDetuvo[k] = n
                listOf(10, 30, 120)[minOf(n, 3) - 1] * 60_000L
            }
            // Salió a comprar munición: vuelve apenas la tenga (la revisión de praças no entra sin munición para la visita).
            roidle.nucleo.MandadoDePraca.Resultado.SIN_MUNICION -> 2 * 60_000L
            // La Guardiã no ofrece la de mortos-vivos al apoyo puro: la de EXP, mañana (la de Zeny sí la puede hacer).
            roidle.nucleo.MandadoDePraca.Resultado.SIN_VARIANTE -> 24 * 60 * 60_000L
            // Salió por el grupo (v1.244): vuelve a entrar cuando el de menor nivel lo alcance (la regla de la entrada lo espera).
            roidle.nucleo.MandadoDePraca.Resultado.GRUPO -> 0L
            roidle.nucleo.MandadoDePraca.Resultado.NO_ENTRO -> when {
                // Usó el boleto y no llegó a entrar (v1.334): sus 30 min ya están en la cuenta; entra en cuanto llegue el catálogo nuevo.
                v.boletoUsado -> 2 * 60_000L
                // La Guardiana no ofreció usarlo: hoy no se intenta otra con boleto (diría lo mismo); la visita gratis de mañana, sí.
                else -> { if (v.boletoSinOferta) pracaConBoleto.noMasHoy(nombre, System.currentTimeMillis()); 2 * 60 * 60_000L }
            }
            roidle.nucleo.MandadoDePraca.Resultado.NO_CAZA -> {
                val n = (pracaSinCazar[k] ?: 0) + 1
                pracaSinCazar[k] = n
                2 * 60 * 60_000L * listOf(1, 3, 9, 12)[minOf(n, 4) - 1]
            }
        }
        if (espera > 0) pracaEsperaHasta[k] = System.currentTimeMillis() + espera
        v.fallo?.takeIf { v.resultado != roidle.nucleo.MandadoDePraca.Resultado.GRUPO }?.let { f -> Registro.anotar("${quien}${v.praca.nombre}: no salió ($f); la vuelvo a intentar en ${roidle.nucleo.Textos.duracion(espera / 1000)}.") }
    }

    /**
     * La app se cerró (o lo soltaste para jugarlo a mano) con una visita a medias: al volver a cazar se devuelve la config de
     * antes de entrar y vuelve a su mapa (una vez por conexión nueva; lo de más de 3 h ya no vale).
     */
    private fun retomarPracaPendiente(s: Sesion, nombre: String, quien: String) {
        if (nombre.isBlank() || s.paso != Paso.CAZANDO || !s.protocoloEstable || s.pracaActiva != null || s.monedaActiva != null) return
        if (!pracaRetomada.add(nombre.lowercase() + "@" + System.identityHashCode(s))) return
        val p = Preferencias.pracaPendiente(this, nombre) ?: return
        Preferencias.guardarPracaPendiente(this, nombre, null)
        if (System.currentTimeMillis() - p.desde > 3 * 60 * 60_000L) return
        val cfg = p.config?.let { try { org.json.JSONObject(it) } catch (e: Exception) { null } }
        Registro.anotar("${quien}La última visita a la plaza o a la Sala de MVP quedó a medias (se cerró la app o lo jugaste a mano): vuelvo a ${roidle.nucleo.Lugar.base(p.regreso)}" +
            (if (cfg != null) " con la config de antes de entrar." else "."))
        s.retomarVuelta(p.regreso, cfg)
    }

    /** La plaza a la que entraría ahora, de [cuales] y en ese orden: una con tiempo de hoy o, sin ninguna, la de EXP con un boleto que ya tiene (v1.334; true). */
    private fun plazaQueLeToca(lista: List<roidle.nucleo.Praca>, nombre: String, cuales: List<String>, ahora: Long): Pair<roidle.nucleo.Praca, Boolean>? =
        cuales.mapNotNull { id -> lista.firstOrNull { it.id == id } }.firstOrNull { p ->
            p.libre && (p.restanteMs ?: Long.MAX_VALUE) > 120_000 && ahora >= (pracaEsperaHasta["$nombre:${p.id}"] ?: 0L) &&
                (p.tesouro?.let { (v, t) -> v < t } ?: true)
        }?.let { it to false } ?: pracaConBoleto.plaza(lista, nombre, "exp" in cuales, ahora, pracaEsperaHasta["$nombre:exp"] ?: 0L)?.let { it to true }

    /** Por qué quien tiene [nivel] espera para la Plaza de EXP: va muy por encima del de menor nivel de su grupo (null = no espera). */
    private fun esperaDeLaDeExp(nivel: Int?): String? =
        if (Preferencias.grupo(this).activo && nivel != null) roidle.nucleo.PracaDeExpEnGrupo.motivo(nivel, nivelesDelGrupo()) else null

    /** El nivel de [c] que cuenta para la Plaza de EXP en grupo; null si no espera a nadie (juega por su cuenta o va muy por encima, v1.278). */
    private fun nivelParaLaPlaza(c: Companero): Int? =
        c.a.nivel?.toInt()?.takeIf { !c.a.independiente && c.arriba == roidle.nucleo.ApoyoAtrasado.Arriba.NO }

    /**
     * Si a [nombre], que pega, le toca ir ahora a una de sus plazas (v1.353, para no empezar un bono de botín justo antes): con las mismas reglas que
     * [revisarPraca]. Mientras el servidor no manda sus plazas, también (llegan al entrar al mapa).
     */
    private fun leTocaSuPlaza(s: Sesion, nombre: String, nivel: Int?): Boolean {
        if (nombre.isBlank() || !haceSolo("pracas", nombre) || s.pausadoPorTi || s.regresoDeLaVisita != null || salidaArriesgada() != null) return false
        val lista = s.pracas ?: return true
        return plazaQueLeToca(lista, nombre, if (esperaDeLaDeExp(nivel) == null) listOf("exp", "zeny") else listOf("zeny"), System.currentTimeMillis()) != null
    }

    /**
     * Cada minuto: si [s] tiene libre hoy su Praça de EXP (primero) o la de Zeny, va sola (cada personaje la suya: el grupo
     * no entra). El apoyo puro solo si es de la línea del Acólito y tiene Curar (la de mortos-vivos, con
     * Curar como ataque); si no, no caza solo y no va. Con turno en la fila de la de EXP se revisa cada segundo (el lugar se
     * guarda poco tiempo) con las mismas reglas y la config de ahora; si apagaste las praças o el bot, sale de la fila.
     *
     * Con boleto (v1.334, Angel: «La número 6 me interesa»): sin ninguna libre, si en la de EXP se acabó el tiempo de hoy y el personaje
     * tiene Boletos de la Plaza de EXP (los de la Tienda de Campanas llegan por el correo), entra con uno: 30 min más, con las mismas
     * reglas (el grupo, el apoyo puro, la munición). Hasta [roidle.nucleo.Praca.VISITAS_CON_BOLETO_POR_DIA] visitas con boleto por día, las que deja el juego.
     */
    private fun revisarPraca(s: Sesion, nombre: String, quien: String, claseId: Int?, config: org.json.JSONObject?, apoyoPuro: Boolean, tieneCurar: Boolean, hp: Long?, hpMax: Long?,
                             apoyoLibre: Boolean = true, nivel: Int? = null, pelea: Boolean = false, municion: ((Long) -> String?)? = null) {
        if (nombre.isBlank()) return
        // Cada uno con el suyo (v1.281): apagadas en su ficha, él no va.
        if (!haceSolo("pracas", nombre) || s.pausadoPorTi) {
            if (s.filaDePraca != null || s.turnoDePraca != null) {
                Registro.anotar("${quien}Plaza de EXP: dejo la fila (${if (s.pausadoPorTi) "apagaste el bot" else if (!Preferencias.usarPracas(this)) "apagaste las plazas"
                    else "le apagaste las plazas en su ficha"}).")
                s.salirDeLaFilaDePraca()
            }
            return
        }
        val ahora = System.currentTimeMillis()
        val turno = s.turnoDePraca != null
        if (!turno) {
            if (ahora - (pracaRevisada[nombre] ?: 0L) < 60_000) return
            pracaRevisada[nombre] = ahora
        }
        // Con turno (dura 1 min) no se exige la conexión asentada 60 s: tras pasar a otro servidor de mapa, se perdía el lugar.
        if (s.paso != Paso.CAZANDO || (!turno && !s.protocoloEstable) || s.enMandado || s.viajando || s.muerto || s.configuracionPendiente || s.pruebaCanalPase) return
        if (!turno && s.filaDePraca != null) return // en la fila: entra cuando le toque
        if (hp != null && hpMax != null && hpMax > 0 && hp * 100 < hpMax * 50) return
        // La de mortos-vivos con Curar como ataque, solo el apoyo puro de la línea del Acólito: un Monje o un sacerdote que pega
        // caza con sus ataques en la común (con Curar 1 gastaba SP en curas débiles).
        // Con el espacio de pelea de las builds de puntos ([pelea], v1.244) entra a la común como quien pega: a golpes con FUE y DES.
        val acolito = roidle.nucleo.MandadoDePraca.lineaAcolito(claseId) && tieneCurar && apoyoPuro && !pelea
        if (apoyoPuro) {
            // Mientras el grupo lo necesita (la principal cazando), un apoyo puro no se va: sin él no hay curas ni buffs.
            if (!apoyoLibre) {
                if (turno) { Registro.anotar("${quien}Plaza de EXP: me tocó en la fila, pero ${nombrePrincipal.ifBlank { "mi líder" }} está cazando y necesita mi apoyo; suelto el lugar."); s.salirDeLaFilaDePraca() }
                return
            }
            // Con turno de la de EXP: solo la de mortos-vivos sirve a un apoyo puro.
            if (turno && !acolito && !pelea) { Registro.anotar("${quien}Plaza de EXP: me tocó en la fila, pero como apoyo puro no caza en la común; suelto el lugar."); s.salirDeLaFilaDePraca(); return }
        }
        // Adentro: sin los monstruos ignorados de este mapa (la praça tiene otros: en la de Zeny son Porings) y, en la de
        // mortos-vivos, Curar como ataque; al volver, la config de ahora.
        fun adentroPara(id: String) = config?.let { c ->
            roidle.nucleo.EditarConfig.evitar(roidle.nucleo.EditarConfig.copiar(c), emptyList()).put("cacar", true).also { x ->
                // Una pausa de la reserva de SP no entra a la praça: adentro nadie toca la config y pasaba la visita a golpes.
                if (roidle.nucleo.EditarConfig.modo(x) == "apenas-basico" && !apoyoPuro && roidle.nucleo.LecturaCombate.ataques(x, incluirPausados = true).isNotEmpty())
                    x.put("modoDeAtaque", "skills-e-basico")
                if (acolito && id == "exp") {
                    x.put("curaComoAtaque", true)
                    x.optJSONObject("postura")?.takeIf { it.optString("tipo") == roidle.nucleo.Rol.APOYO.postura }?.put("tipo", roidle.nucleo.Rol.APOYO_ATAQUE.postura)
                } else if (apoyoPuro) {
                    // En la de Zeny un apoyo puro caza los Porings a golpes (son débiles): cuerpo a cuerpo y solo ataque básico. Con el espacio
                    // de pelea (v1.244), igual en la de EXP.
                    x.put("curaComoAtaque", false).put("modoDeAtaque", "apenas-basico")
                    x.put("postura", (x.optJSONObject("postura") ?: org.json.JSONObject()).put("tipo", roidle.nucleo.Rol.CUERPO.postura))
                }
            }
        }
        val alVolver = config?.let { roidle.nucleo.EditarConfig.copiar(it) }
        // Solo una visita que ya empezó (v1.244: con el cambio de espacio antes, todavía no hay visita nueva y la de antes está terminada).
        fun guardarVisita() = s.pracaActiva?.takeIf { !it.terminado }?.let { v ->
            pracaGuardada[nombre] = v
            Preferencias.guardarPracaPendiente(this, nombre, Preferencias.PracaPendiente(v.regreso, alVolver?.toString(), ahora))
        }
        // En grupo, el que va 10 niveles o más arriba del de menor nivel no entra a la de EXP (la de Zeny sí): ahí cada uno caza solo y se
        // abría la brecha que dejaba al de apoyo fuera del reparto de EXP. Angel: «se deben ayudar entre sí para no dejarlos atrás».
        val esperaExp = esperaDeLaDeExp(nivel)
        if (esperaExp == null) pracaAvisoGrupo.remove(nombre)
        if (turno && esperaExp != null) {
            Registro.anotar("${quien}Plaza de EXP: me tocó en la fila, pero $esperaExp; suelto el lugar para no dejarlo fuera del reparto de EXP.")
            s.salirDeLaFilaDePraca(); return
        }
        if (turno) {
            // Con boleto también (v1.334): la fila a la que entró con uno, si el juego todavía no se lo cobró.
            if (s.irAPracaConTurno(acolito, adentroPara("exp"), alVolver, vagaAdentro = if (pelea) roidle.nucleo.VagasDeAtributos.PELEA else null, conBoleto = true)) {
                guardarVisita()
                Registro.anotar("${quien}Plaza de EXP: me tocó en la fila; entro${if (acolito) " (la de no muertos, con Curar)" else if (pelea) " (con el espacio de pelea de las builds de puntos)" else ""}.")
            }
            return
        }
        val lista = s.pracas ?: return
        // Un apoyo puro: la de EXP solo si es de la línea del Acólito con Curar (la de mortos-vivos); la de Zeny, todos.
        val cuales = (if (apoyoPuro && !acolito && !pelea) listOf("zeny") else listOf("exp", "zeny")).filter { it != "exp" || esperaExp == null }
        // La de EXP espera por la diferencia con el de menor nivel: se dice una vez (mientras siga igual).
        if (esperaExp != null && lista.any { it.id == "exp" && it.libre && (it.restanteMs ?: Long.MAX_VALUE) > 120_000 } && pracaAvisoGrupo[nombre] != esperaExp) {
            pracaAvisoGrupo[nombre] = esperaExp
            Registro.anotar("${quien}Plaza de EXP: espero, $esperaExp; adentro cada uno caza solo y lo dejaría fuera del reparto de EXP. La de Zeny sí.")
        }
        val (p, conBoleto) = plazaQueLeToca(lista, nombre, cuales, ahora) ?: return
        // Quien usa munición entra solo con munición para toda la visita: adentro no se compra.
        municion?.invoke(if (conBoleto) 30L else ((p.restanteMs ?: 30 * 60_000L) / 60_000L).coerceIn(1L, 60L))?.let { motivo ->
            if (pracaAvisoMunicion[nombre] != motivo.substringBefore(':')) { pracaAvisoMunicion[nombre] = motivo.substringBefore(':'); Registro.anotar("${quien}${p.nombre}: $motivo.") }
            return
        }
        pracaAvisoMunicion.remove(nombre)
        val mortos = acolito && p.id == "exp"
        if (s.irAPraca(p, mortosVivos = mortos, configAdentro = adentroPara(p.id), configAlVolver = alVolver, vagaAdentro = if (pelea) roidle.nucleo.VagasDeAtributos.PELEA else null,
                conBoleto = conBoleto)) {
            guardarVisita()
            if (conBoleto) pracaConBoleto.anotar(nombre, ahora)
            Registro.anotar("${quien}${p.nombre}: " + (if (conBoleto) "se acabó el tiempo de hoy y tiene ${p.bilhetes} ${if (p.bilhetes == 1) "boleto" else "boletos"}; voy sola con uno (30 min más)"
                else "tiene tiempo libre hoy (${p.texto()}); voy sola") +
                (if (mortos) " (la de no muertos, con Curar)" else if (pelea) " (con el espacio de pelea de las builds de puntos: FUE, DES y AGI, a golpes)"
                else if (apoyoPuro) " (como apoyo puro, a golpes contra los Porings)" else "") +
                ". El grupo no entra: los demás siguen cazando.")
        }
    }


    // ── La Moneda de MVP (v1.335) ───────────────────────────────────────────────────────────────────────────────────────────
    private val monedaRevisada = HashMap<String, Long>()
    private val monedaEsperaHasta = HashMap<String, Long>()
    /** El último aviso de por qué guarda la moneda (para no repetirlo mientras siga igual). */
    private val monedaAviso = HashMap<String, String>()
    /** La última visita a la Sala ya anotada de cada uno. */
    private val monedaVista = HashMap<String, roidle.nucleo.MandadoDeMoneda>()

    private fun avisoDeMoneda(nombre: String, quien: String, texto: String) {
        if (monedaAviso[nombre] == texto) return
        monedaAviso[nombre] = texto
        Registro.anotar("${quien}Sala de MVP: $texto")
    }

    /**
     * Lo que pasó en la última visita a la Sala de MVP (una vez): queda en la memoria del personaje (con el MVP que lo mató o que no alcanzó
     * a vencer, y con los que le resultan más difíciles, no vuelve a gastar una moneda hasta subir 5 niveles) y decide cuándo se mira de nuevo.
     */
    private fun alTerminarMoneda(s: Sesion, nombre: String, quien: String, nivel: Int?, mochila: List<roidle.nucleo.EnMochila>) {
        if (nombre.isBlank()) return
        val v = s.monedaActiva?.takeIf { it.terminado && it !== monedaVista[nombre] } ?: return
        monedaVista[nombre] = v
        val monedas = mochila.filter { it.itemId == roidle.nucleo.Praca.MONEDA_DE_MVP }.sumOf { it.cantidad }
        Preferencias.guardarPracaPendiente(this, nombre, null)
        val ahora = System.currentTimeMillis()
        val r = v.resultado
        val jefe = v.elegido?.jefe
        if (jefe != null && r != null && r != roidle.nucleo.MandadoDeMoneda.Resultado.NO_ENTRO && r != roidle.nucleo.MandadoDeMoneda.Resultado.CORTE) {
            val m = Preferencias.salaDeMvp(this, nombre)
            m.anotar(jefe.id, roidle.nucleo.SalaDeMvp.Memoria.Paso(r.name, nivel ?: 0, v.segundosAdentro, ahora, v.elegido?.dificultad ?: 0.0, jefe.nombre))
            Preferencias.guardarSalaDeMvp(this, nombre, m)
        }
        monedaEsperaHasta[nombre] = ahora + when (r) {
            roidle.nucleo.MandadoDeMoneda.Resultado.VENCIO, roidle.nucleo.MandadoDeMoneda.Resultado.SALIO -> 5 * 60_000L
            roidle.nucleo.MandadoDeMoneda.Resultado.MUERTE, roidle.nucleo.MandadoDeMoneda.Resultado.TIEMPO -> 60 * 60_000L
            roidle.nucleo.MandadoDeMoneda.Resultado.CORTE -> 10 * 60_000L
            // El menú no ofreció ninguno que sirva: hasta que cambien los MVP de la semana (o 6 h, por si sube de nivel).
            roidle.nucleo.MandadoDeMoneda.Resultado.SIN_JEFE -> minOf(6 * 60 * 60_000L, roidle.nucleo.SalaDeMvp.proximoCambio(ahora) - ahora + 5 * 60_000L)
            roidle.nucleo.MandadoDeMoneda.Resultado.NO_ABRIO, roidle.nucleo.MandadoDeMoneda.Resultado.NO_ENTRO,
            roidle.nucleo.MandadoDeMoneda.Resultado.NO_CAZA, null -> 6 * 60 * 60_000L
        }
        monedaAviso.remove(nombre)
        val gastada = monedas < v.monedasAntes
        Registro.anotar("${quien}Sala de MVP: ${v.detalle ?: "terminó"}. " + (if (gastada) "Gasté una Moneda de MVP" else "No gasté la moneda") +
            " (${if (monedas == 1) "queda 1" else "quedan $monedas"})." +
            (if (v.adentroDesde > 0 && jefe != null) " La pelea con ${jefe.nombre} duró ${roidle.nucleo.SalaDeMvp.duracion(v.segundosAdentro.toDouble())}; con su vida del campo la app" +
                " calculaba ${roidle.nucleo.SalaDeMvp.duracion(v.elegido?.segundosCampo ?: Double.NaN)}." else ""))
    }

    /**
     * Cada minuto: si [nombre] tiene una Moneda de MVP y le conviene usarla esta semana, va a la Sala de MVP (v1.335, Angel: «que usen las
     * monedas y seleccionen el mvp»). Elige con el motor de combate ([roidle.nucleo.SalaDeMvp.juzgar]) entre los 5 MVP de la semana; si
     * ninguno sirve, guarda la moneda (no vence) y lo dice una vez. Con las reglas de la plaza para el grupo: los demás siguen cazando.
     */
    private fun revisarMoneda(s: Sesion, nombre: String, quien: String, config: org.json.JSONObject?, yo: roidle.nucleo.Luchador?, nivel: Int?,
                              habilidades: List<roidle.nucleo.HabilidadOfensiva>?, spMax: Int, pocion: roidle.nucleo.Pocion, mochila: List<roidle.nucleo.EnMochila>,
                              apoyo: Boolean, hp: Long?, hpMax: Long?, municion: ((Long) -> String?)? = null) {
        if (nombre.isBlank()) return
        val monedas = mochila.filter { it.itemId == roidle.nucleo.Praca.MONEDA_DE_MVP }.sumOf { it.cantidad }
        if (!haceSolo("monedas", nombre) || s.pausadoPorTi) return
        val ahora = System.currentTimeMillis()
        if (ahora - (monedaRevisada[nombre] ?: 0L) < 60_000) return
        monedaRevisada[nombre] = ahora
        if (monedas <= 0) { monedaAviso.remove(nombre); return }
        if (ahora < (monedaEsperaHasta[nombre] ?: 0L)) return
        if (s.paso != Paso.CAZANDO || !s.protocoloEstable || s.enMandado || s.viajando || s.muerto || s.configuracionPendiente || s.pruebaCanalPase) return
        if (s.filaDePraca != null || s.turnoDePraca != null) return
        yo ?: return
        nivel ?: return
        val datos = Registro.datos
        val cuantas = if (monedas == 1) "1 Moneda de MVP" else "$monedas Monedas de MVP"
        val memoria = Preferencias.salaDeMvp(this, nombre)
        val juzgar: (roidle.nucleo.MonstruoInfo) -> roidle.nucleo.SalaDeMvp.Juicio = { m ->
            roidle.nucleo.SalaDeMvp.juzgar(yo, nivel, m, datos, Registro.catalogo, habilidades, spMax, pocion, apoyo).let { j ->
                if (!j.puede) j else memoria.motivo(m.id, nivel, j.dificultad)?.let { j.copy(porque = it) } ?: j
            }
        }
        // Los MVP de esta semana (los manda el catálogo de las plazas): si ninguno sirve, no viaja.
        val semana = roidle.nucleo.SalaDeMvp.deLaSemana(s.pracas?.firstOrNull { it.id == "mvp" }?.jefes.orEmpty(), datos)
        val pienso = if (semana.isEmpty()) null else {
            val juicios = semana.map(juzgar)
            val mejor = roidle.nucleo.SalaDeMvp.elegir(juicios)
            if (mejor == null) {
                avisoDeMoneda(nombre, quien, "tengo $cuantas y esta semana la guardo (no vence): ${juicios.joinToString("; ") { it.texto() }}.")
                return
            }
            mejor
        }
        // Sin la lista de la semana solo va quien ya tiene el nivel de la Sala: el menú dirá cuáles hay.
        if (pienso == null && (nivel < roidle.nucleo.SalaDeMvp.NIVEL || apoyo)) return
        if (hp != null && hpMax != null && hpMax > 0 && hp * 100 < hpMax * 80) return
        val pociones = mochila.filter { it.itemId in roidle.nucleo.Pociones.CURA && !it.equipado }.sumOf { it.cantidad }
        if (pociones < roidle.nucleo.SalaDeMvp.POCIONES) {
            avisoDeMoneda(nombre, quien, "tengo $cuantas${pienso?.let { " y pienso usarla con ${it.nombre}" } ?: ""}; espero a tener al menos ${roidle.nucleo.SalaDeMvp.POCIONES} pociones (llevo $pociones).")
            return
        }
        municion?.invoke(30L)?.let { motivo -> avisoDeMoneda(nombre, quien, "tengo $cuantas; $motivo."); return }
        // Adentro: a cazar, sin monstruos ignorados (el MVP no puede quedar entre ellos) y con sus habilidades si las tenía en pausa.
        val adentro = config?.let { c ->
            roidle.nucleo.EditarConfig.evitar(roidle.nucleo.EditarConfig.copiar(c), emptyList()).put("cacar", true).also { x ->
                if (roidle.nucleo.EditarConfig.modo(x) == "apenas-basico" && roidle.nucleo.LecturaCombate.ataques(x, incluirPausados = true).isNotEmpty())
                    x.put("modoDeAtaque", "skills-e-basico")
            }
        }
        val alVolver = config?.let { roidle.nucleo.EditarConfig.copiar(it) }
        if (s.irALaSalaDeMvp(datos, juzgar, adentro, alVolver)) {
            s.monedaActiva?.let { v -> Preferencias.guardarPracaPendiente(this, nombre, Preferencias.PracaPendiente(v.regreso, alVolver?.toString(), ahora)) }
            monedaAviso.remove(nombre)
            Registro.anotar("${quien}Sala de MVP: tengo $cuantas y voy a usar una" +
                (if (pienso != null) ". De los MVP de esta semana, ${semana.map(juzgar).joinToString("; ") { it.texto() }}; pienso elegir a ${pienso.nombre}" +
                    " (le quito unos ${pienso.dps.toLong()} por segundo${pienso.con?.let { " con $it" } ?: " a golpes"})"
                else " (el menú de la moneda dirá qué MVP hay esta semana)") +
                ". Llevo $pociones pociones. El grupo no entra: los demás siguen cazando.")
        }
    }

    private val pracaAvisoMunicion = HashMap<String, String>()
    /** Las visitas con boleto de cada personaje en el día (v1.334). */
    private val pracaConBoleto = roidle.nucleo.VisitasConBoleto()
    /** Muertes adentro de cada praça por personaje (nombre:praça), para no volver a morir el mismo día (v1.192). */
    private val pracaMuertes = HashMap<String, Int>()
    /** La espera por la diferencia de niveles de la que ya se avisó (por personaje). */
    private val pracaAvisoGrupo = HashMap<String, String>()

    /**
     * Los niveles de todos los del grupo: la principal (si está en la app y se sabe su nivel), cada acompañante conectado (también el que
     * caza aparte para subir: hay que esperarlo; no el que juega por su cuenta, v1.269: no va con el grupo) y los del grupo del juego en línea
     * (los que juegas a mano).
     */
    private fun nivelesDelGrupo(): List<Int> {
        val propios = (if (sesion != null) listOfNotNull(Registro.parametro("Nivel base")?.toInt() ?: Registro.luchador()?.nivel) else emptyList()) +
            companeros.filter { it.a.paso != Paso.DETENIDO && !it.a.independiente }.mapNotNull { it.a.nivel?.toInt() } +
            (Registro.grupo?.takeIf { it.enGrupo }?.miembros?.filter { m -> !m.yo && m.online &&
                companeros.none { it.a.independiente && it.a.nombre.isNotBlank() && it.a.nombre.equals(m.nombre, ignoreCase = true) } }?.map { it.nivel } ?: emptyList())
        // Sin el detenido (contraseña, expulsión: no está cazando), ni el que renació (más de 30 abajo) o caza en su nivel muy por encima de la
        // principal renacida (v1.200): esperarlos no los mete al reparto y dejaba a todos días sin la praça de EXP. El apoyo atrasado de 15 a 30
        // niveles sí se espera (Angel, v1.178). Tampoco el que se queda apoyando muy por encima de quien lleva el grupo (v1.314).
        val mayor = propios.maxOrNull() ?: return propios
        val lejos = companeros.filter { it.arriba != roidle.nucleo.ApoyoAtrasado.Arriba.NO || (it.atrasado && (it.a.nivel?.toInt()?.let { n -> mayor - n > roidle.nucleo.ApoyoAtrasado.MUY_ATRAS } == true)) }
            .mapNotNull { it.a.nivel?.toInt() }.toMutableList()
        return propios.filter { n -> if (n in lejos) { lejos.remove(n); false } else true }
    }

    private val pausaConBotEncendido = HashMap<String, Long>()

    /**
     * El bot que apagaste tú, pero encendido un minuto seguido (lo encendiste en el juego, jugando a mano): la pausa se quita.
     * Si no, la app seguía sin comprarle pociones ni munición ni llevarlo a la praça, y la pantalla decía «EN CAZA».
     */
    private fun soltarPausaSiCaza(s: Sesion, nombre: String, encendido: Boolean) {
        if (nombre.isBlank() || !s.pausadoPorTi || !encendido || s.paso != Paso.CAZANDO) { pausaConBotEncendido.remove(nombre); return }
        val ahora = System.currentTimeMillis()
        val desde = pausaConBotEncendido.getOrPut(nombre) { ahora }
        if (ahora - desde < 60_000) return
        pausaConBotEncendido.remove(nombre)
        s.pausadoPorTi = false
        Preferencias.guardarPausado(this, nombre, false)
        Registro.anotar("$nombre: su bot está encendido desde hace un minuto (lo encendiste en el juego): la app vuelve a manejarlo.")
    }

    private var botPrincipalApagadoDesde = 0L
    private var ultimoEncenderPrincipal = 0L

    /**
     * La principal en su mapa de caza con el bot apagado sin que lo apagaras tú, y sin nada que la ocupe: lo enciende tras
     * 45 s (como a los acompañantes). Si el guardado de la config fallaba al llegar (choque de revisión, sin respuesta),
     * quedaba parada hasta el siguiente viaje (media hora o más).
     */
    private fun vigilarBotPrincipal(s: Sesion) {
        val ahora = System.currentTimeMillis()
        // (Nunca con una config sin guardar: cazaría con la vieja, p. ej. la de adentro de la praça sin tus ignorados.)
        val quieta = Registro.bot?.ligado == false && s.configSinGuardar == null && s.paso == Paso.CAZANDO && s.protocoloEstable && !s.pausadoPorTi && !s.enMandado &&
            !s.viajando && !s.muerto && !s.configuracionPendiente && !s.pruebaCanalPase && ensayoManual == null && pruebaCanal == null &&
            Registro.esMapaDeCaza(Registro.mapaActual) == true
        if (!quieta) { botPrincipalApagadoDesde = 0L; return }
        if (botPrincipalApagadoDesde == 0L) { botPrincipalApagadoDesde = ahora; return }
        if (ahora - botPrincipalApagadoDesde < 45_000 || ahora - ultimoEncenderPrincipal < 60_000) return
        ultimoEncenderPrincipal = ahora
        Registro.anotar("El bot de ${Registro.nombrePersonaje.ifBlank { "la que lleva el grupo" }} quedó apagado en ${roidle.nucleo.Lugar.base(Registro.mapaActual)} sin que lo apagaras: lo enciendo.")
        s.encenderBot()
    }

    /** Intentos de abrir el baú por personaje: cuándo, cuántos seguidos sin que bajara la cuenta y cuántos había. */
    private val baulIntentos = HashMap<String, Triple<Long, Int, Int>>()

    /**
     * El Baú Secreto do Rei Poring (lo raro de la Praça de Zeny: «Use para abrir e ganhar zeny») se abre solo mientras caza:
     * el NPC no paga nada por él y se quedaba en la mochila. Uno cada 15 s; si tras 3 intentos sigue ahí, espera 1 h.
     */
    private fun abrirBaul(s: Sesion, mochila: List<roidle.nucleo.EnMochila>, nombre: String, quien: String) {
        if (nombre.isBlank() || s.paso != Paso.CAZANDO || !s.protocoloEstable || s.enMandado || s.viajando || s.muerto || s.pausadoPorTi) return
        val baul = mochila.firstOrNull { it.itemId == roidle.nucleo.Praca.BAUL && it.cantidad > 0 && !it.equipado } ?: run { baulIntentos.remove(nombre); return }
        val ahora = System.currentTimeMillis()
        val (cuando, veces0, habia) = baulIntentos[nombre] ?: Triple(0L, 0, 0)
        // Si bajó la cuenta desde el último intento, se abrió: la cuenta de fallos vuelve a cero.
        val veces = if (habia > 0 && baul.cantidad < habia) 0 else veces0
        if (ahora - cuando < (if (veces >= 3) 3_600_000L else 15_000L)) return
        if (s.usarObjeto(baul.indice)) {
            baulIntentos[nombre] = Triple(ahora, (if (veces >= 3) 0 else veces) + 1, baul.cantidad)
            Registro.anotar("${quien}Abro el Cofre secreto del Rey Poring de la Plaza de Zeny (da zeny; tiene ${baul.cantidad}).")
        }
    }

    /**
     * ¿Le alcanza la munición para [minutos] de praça (+5)? Adentro no se compra y, sin munición, el bot se queda parado
     * mientras corre el tiempo de hoy. Si no alcanza, pide a la revisión de munición que compre para la visita y dice por qué.
     * Null = puede entrar (o no usa munición).
     */
    private fun municionParaPraca(st: EstadoMunicion, l: roidle.nucleo.Luchador?, mochila: List<roidle.nucleo.EnMochila>, config: org.json.JSONObject?,
                                  apoyoPuro: Boolean, minutos: Long): String? {
        l ?: return null
        val fam = roidle.nucleo.Municion.familia(l.armaTipo) ?: return null
        if (l.armaTipo in setOf("Musical", "Whip") && (apoyoPuro ||
                roidle.nucleo.LecturaCombate.ataques(config, true).none { it in roidle.nucleo.Municion.HABILIDADES_CON_FLECHA })) return null
        val total = roidle.nucleo.Municion.quedan(mochila, fam.keys)
        val ritmo = st.consumo.porHora() ?: st.ritmo.takeIf { it > 0 } ?: 600.0
        val necesita = (ritmo * (minutos + 5) / 60.0).toLong()
        if (total >= necesita) return null
        st.paraPraca = minutos; st.paraPracaEn = System.currentTimeMillis()
        return "espero a comprar munición: llevo $total ${roidle.nucleo.Municion.nombreFamilia(l.armaTipo)} y para $minutos min a ≈ ${ritmo.toInt()}/h hacen falta $necesita (adentro no se compra)"
    }

    /**
     * Lo que hace fuera de la caza, para la pantalla: con el Mestre, en su prueba de clase, en la tienda, el refinador o su praça,
     * muerto o viajando (vacío = cazando o sin nada). [c] = el acompañante (null = la principal).
     */
    private fun ocupacionDe(s: Sesion, c: Companero?): String = when {
        s.claseActiva?.terminado == false -> "con el Maestro"
        c?.pruebaDeClase != null && c.pruebaDeClase != "mestre" -> if (c.pruebaEnGrupo != null) "en su prueba de clase, con el grupo" else "en su prueba de clase"
        else -> s.ocupacion().orEmpty()
    }

    // ── Ponerse lo de la mochila (en paralelo con todo) ─────────────────────────────────────────

    /** Cuándo se revisó la mochila de cada personaje y los intentos de ponerse cada pieza («nombre:objeto:ranura» → veces y cuándo). */
    private val mochilaRevisadaEn = HashMap<String, Long>()
    private val intentosDePonerse = HashMap<String, Pair<Int, Long>>()

    /**
     * Lo que ya está en la mochila y rinde más que lo puesto se lo pone en el momento, también en plena misión o con el pase:
     * ponérselo no lo mueve ni interrumpe la caza. Cada 8 s por personaje (antes pasaba por la vuelta de 3 min del autopiloto, que
     * se posponía con cada cambio de mapa, viaje, HP bajo o compañero ocupado). La misma pieza se reintenta a los 2 min si el
     * servidor no la puso, y tras 3 intentos, a la hora; si el servidor sigue contestando que no (v1.346), cada vez más tarde: 2 h, 4 h…
     * hasta una vez al día ([Sesion.esperaTrasRechazos]).
     */
    private fun ponerseDeLaMochila(s: Sesion, a: Acompanante?) {
        // Con el interruptor del equipo, con cualquier modo del autopiloto (v1.204: antes solo en «Automático»).
        if (!Autopiloto.progresionEquipo) return
        val nombre = a?.nombre ?: Registro.nombrePersonaje
        if (nombre.isBlank()) return
        // Con «Comprar y refinar equipo» apagado en su ficha (v1.281), tampoco se pone lo de la mochila.
        if (!haceSolo("equipo", nombre)) return
        val ahora = System.currentTimeMillis()
        if (ahora - (mochilaRevisadaEn[nombre] ?: 0L) < 8_000) return
        mochilaRevisadaEn[nombre] = ahora
        // Solo lo que de verdad lo impide: no estar en el mapa, muerto, viajando o en un mandado con NPC (tienda, forja, praça, Mestre).
        if (s.paso != Paso.CAZANDO || !s.protocoloEstable || s.muerto || s.viajando || s.enMandado || s.pausadoPorTi) return
        val mo = a?.mochila ?: Registro.mochila
        if (mo.isEmpty()) return
        val nivel = (if (a != null) a.nivel else Registro.parametro("Nivel base"))?.toInt() ?: return
        // La clase que tiene de verdad, con la trascendida por su nombre (v1.346): lo que es solo para trascendidas (la Malla Mejorada)
        // no se lo pone un Cazador, y sí un Francotirador.
        val clase = roidle.nucleo.DirectorDeEquipo.claseDe(if (a != null) a.claseId else Registro.clase)
        val build = if (a != null) a.build else Autopiloto.build
        val zeny = (if (a != null) a.parametro("Zeny") else Registro.parametro("Zeny")) ?: 0L
        // Lo que ya quedó puesto deja de contar como intento.
        val puestos = mo.filter { it.equipado }
        intentosDePonerse.keys.removeAll { k ->
            // Por su lugar (v1.385): la otra igual que ya lleva (la daga de la derecha, el otro anillo) no cuenta como esta puesta.
            val (id, en) = k.takeIf { it.startsWith("$nombre:") }?.removePrefix("$nombre:")?.split(':')?.map { it.toIntOrNull() ?: 0 }?.let { it[0] to (it.getOrNull(1) ?: 0) }
                ?: return@removeAll false
            puestos.any { it.itemId == id && (en == 0 || it.puesto.toInt() and en != 0) }
        }
        fun reciente(id: Int, ponerEn: Int): Boolean {
            // Lo que el servidor ya contestó que no tres veces seguidas o más (v1.346) espera cada vez más: se pasa a la siguiente pieza.
            if (s.rechazadoAlPonerse(id, ahora)) return true
            val (n, en) = intentosDePonerse["$nombre:$id:$ponerEn"] ?: return false
            return ahora - en < (if (n >= 3) 3_600_000L else 120_000L)
        }
        // Lo que pide una misión aceptada no se lo pone (v1.213): la misión cuenta lo que hay en la mochila y, puesto, ya no contaba (el
        // piloto lo volvía a comprar). Lo que sobra de lo que pide, sí.
        val misiones = if (a != null) a.misiones else Registro.misiones
        val sueltos = mo.filter { !it.equipado }.groupBy { it.itemId }.mapValues { (_, l) -> l.sumOf { it.cantidad } }
        // La pieza rota no entra hasta repararla (v1.218): se elige la siguiente sana, y no queda el hueco esperando a la rota.
        val ponibles = mo.filter { o -> o.equipado || (!o.danada && (sueltos[o.itemId] ?: 0) > Registro.pedidoPorMisiones(o.itemId, misiones)) }
        // El equipo según el mapa (v1.236): lo que el autopiloto eligió para el mapa donde caza (rinde más ahí, medido con el motor), si sigue
        // en ese mapa y con esa pieza en la mochila. Mientras cace ahí, la revisión de la build no se lo quita (las ranuras fijas).
        val mapa = (if (a != null) a.mapa else Registro.mapaActual).substringBefore('@').removeSuffix(".gat")
        Registro.equipoDelMapa.usar(nombre, mapa, mo, ahora)
        Autopiloto.equipoDelMapa[nombre]?.let { e ->
            val o = ponibles.firstOrNull { it.indice == e.pieza.indice && it.itemId == e.pieza.itemId && !it.equipado }
            if (e.mapa != mapa || o == null) { Autopiloto.equipoDelMapa.remove(nombre); return@let }
            val ponerEn = roidle.nucleo.DirectorDeEquipo.lugarDeIntento(Registro.datos.objeto(o.itemId)?.equipo, e.donde)
            if (reciente(o.itemId, ponerEn)) return@let
            val k = "$nombre:${o.itemId}:$ponerEn"
            val (n, _) = intentosDePonerse[k] ?: (0 to 0L)
            intentosDePonerse[k] = (n + 1) to ahora
            Autopiloto.equipoDelMapa.remove(nombre)
            Registro.equipoDelMapa.anotar(nombre, e, ahora, puesta = true)
            val texto = e.texto(Registro.datos)
            Registro.anotar((if (a != null) "[${a.quien()}] " else "") + "Equipo según el mapa (${Registro.datos.mapas[mapa]?.nombre ?: mapa}): me pongo $texto.")
            Autopiloto.estadoProgresion = "Última acción: $nombre se puso, por el mapa, $texto."
            s.ponerse(o.indice, e.donde)
            return
        }
        val fijas = Registro.equipoDelMapa.fijas(nombre, mapa, mo)
        val p = roidle.nucleo.DeLaMochila.siguiente(build, nivel, clase, ponibles, Registro.datos, zeny,
            roidle.nucleo.DirectorDeEquipo.reservaReal(zeny, Autopiloto.reserva), roidle.nucleo.DirectorDeEquipo.forjaAutomaticaValidada,
            Autopiloto.planesEquipo[nombre]?.plan, roidle.nucleo.DirectorDeEquipo.firma(nombre, nivel, clase, build, "", mo), fijas, mapa,
            // La que la app le quitó hace poco para ponerle otra no vuelve en 24 h (v1.356); el arma ya la miró el cálculo.
            todaviaNo = { o -> (Registro.datos.objeto(o.itemId)?.equipo?.donde ?: 0) and 2 == 0 && Registro.quitadaHasta(nombre, o, mo, build, nivel) != null },
            recientes = ::reciente) ?: return
        val k = "$nombre:${p.objeto}:${roidle.nucleo.DirectorDeEquipo.lugarDeIntento(Registro.datos.objeto(p.objeto)?.equipo, p.donde)}"
        val (n, _) = intentosDePonerse[k] ?: (0 to 0L)
        intentosDePonerse[k] = (n + 1) to ahora
        val o = Registro.datos.objeto(p.objeto)?.nombre ?: "objeto ${p.objeto}"
        Registro.anotar((if (a != null) "[${a.quien()}] " else "") + "Equipo: me pongo $o — ${p.texto.trimEnd('.')}.")
        Autopiloto.estadoProgresion = "Última acción: $nombre se puso $o (estaba en su mochila)."
        if (!p.soloAqui) Registro.recienQuitadas.anotar(nombre, mo, p.donde, build, nivel, ahora)
        s.ponerse(p.indice, p.donde)
    }

    // ── Munición (flechas, balas, esferas) ──────────────────────────────────────────────────────

    private fun municionPrincipal(s: Sesion) {
        // Con el bot apagado por ti, la app no se lo lleva a comprar (al volver lo encendería).
        if (Registro.paso != Paso.CAZANDO || s.pausadoPorTi) return
        val l = Registro.luchador() ?: return
        // Con instrumento o látigo el golpe normal no gasta flecha: solo si alguna habilidad suya la usa (como el acompañante).
        if (l.armaTipo in setOf("Musical", "Whip") && (Autopiloto.roles[Registro.nombrePersonaje]?.rol == roidle.nucleo.Rol.APOYO ||
                roidle.nucleo.LecturaCombate.ataques(Registro.config, true).none { it in roidle.nucleo.Municion.HABILIDADES_CON_FLECHA })) { municionPrincipal.estado = ""; municionPrincipal.bloqueo = null; return }
        val evitar = Registro.config?.let { EditarConfig.evitadosDe(it).toSet() } ?: emptySet()
        val peso = Registro.parametro("Peso"); val pm = Registro.parametro("Peso máximo")
        revisarMunicion(s, municionPrincipal, "", l, Registro.mochila, Registro.mapaActual, { Registro.rendimientoActual() },
            Registro.parametro("Zeny") ?: 0, pesoLibreParaMunicion(peso, pm), evitar,
            { Registro.sePuedeVender(it) }, volverA = s.mapaParaVolver.ifBlank { Registro.mapaActual }) { Registro.cuantoVender(it, Registro.misiones) }
    }

    /**
     * El peso libre para la munición: hasta el 85 % (al 90 % el juego deja de usar habilidades y de recoger). La munición pesa poco (300 flechas son
     * el 1–2 % de un arquero) y sin ella no caza; con el 60 % de antes, una mochila llena de lo que guardas no compraba nunca.
     */
    private fun pesoLibreParaMunicion(peso: Long?, pm: Long?): Long = if (peso != null && pm != null && pm > 0) pm * 85 / 100 - peso else Long.MAX_VALUE

    private fun municionAcompanante(c: Companero) {
        val a = c.a
        if (a.paso != Paso.CAZANDO || c.sesion.pruebaCanalPase || c.sesion.pausadoPorTi) return
        val l = a.luchador(Registro.datos) ?: return
        val cfg = a.config
        if(l.armaTipo in setOf("Musical","Whip") &&
            (a.esApoyoPuro() || roidle.nucleo.LecturaCombate.ataques(cfg,true).none{it in roidle.nucleo.Municion.HABILIDADES_CON_FLECHA})) { c.municion.estado = ""; c.municion.bloqueo = null; return }
        val evitar = cfg?.let { EditarConfig.evitadosDe(it).toSet() } ?: emptySet()
        val peso = a.parametro("Peso"); val pm = a.parametro("Peso máximo")
        // Vuelve sola a su mapa (con su canal): sin líder en la app que la traiga (principal en el navegador, desconectada o
        // muerta), se quedaba en Prontera con el bot apagado toda la noche. Si el líder se movió, el grupo la lleva después.
        revisarMunicion(c.sesion, c.municion, "[${a.quien()}] ", l, a.mochila, a.mapa, { a.rendimiento(Registro.datos) },
            a.parametro("Zeny") ?: 0, pesoLibreParaMunicion(peso, pm), evitar,
            { a.sePuedeVender(it) }, volverA = c.sesion.mapaParaVolver.ifBlank { null }) { Registro.cuantoVender(it, a.misiones) }
    }

    /**
     * Quien usa munición (arco, arma de fuego, lanzagranadas): cada 30 s mira cuál hiere más a los monstruos de su mapa,
     * se la pone si la lleva, y si le queda para menos de 20 min (o la que tiene casi no hiere aquí) va a comprarla a la
     * tienda de munición (vende su botín de paso). [volverA]: el mapa al que vuelve (null = lo lleva el grupo con el líder).
     */
    private fun revisarMunicion(
        s: Sesion, st: EstadoMunicion, quien: String, l: roidle.nucleo.Luchador, mochila: List<roidle.nucleo.EnMochila>, mapa: String,
        rend: () -> roidle.nucleo.Rendimiento?, zeny: Long, pesoLibre: Long, evitar: Set<Int>, vender: (roidle.nucleo.EnMochila) -> Boolean, volverA: String?,
        cuanto: (roidle.nucleo.EnMochila) -> Int = { it.cantidad },
    ) {
        val ahora = System.currentTimeMillis()
        val fam = roidle.nucleo.Municion.familia(l.armaTipo) ?: run { st.estado = ""; st.bloqueo = null; return }
        if (ahora - st.ultimaRevision < 30_000) return
        val que = roidle.nucleo.Municion.nombreFamilia(l.armaTipo)
        val ids = fam.keys
        val total = roidle.nucleo.Municion.quedan(mochila, ids)
        // Adentro de una praça no se compra, pero sin munición el bot se queda parado y el tiempo de hoy corre: con dos
        // revisiones seguidas sin nada (30 s), sale a comprar y vuelve (el tiempo de la praça solo corre adentro).
        if (s.pracaActiva?.fase == roidle.nucleo.MandadoDePraca.Fase.DENTRO) {
            st.ultimaRevision = ahora
            // Con instrumento o látigo el golpe normal no gasta flecha: sin flechas sigue cazando adentro.
            if (l.armaTipo in setOf("Musical", "Whip")) { st.estado = "$total $que · adentro de la plaza"; return }
            if (total > 0) { st.sinMunicionDesde = 0L; st.estado = "$total $que · adentro de la plaza"; return }
            if (st.sinMunicionDesde == 0L) { st.sinMunicionDesde = ahora; st.estado = "0 $que · adentro de la plaza: si sigue sin nada, salgo a comprar"; return }
            if (s.salirDePracaSinMunicion()) { st.sinMunicionDesde = 0L; st.paraPraca = 0L; Registro.anotar("${quien}Munición: se acabó adentro de la plaza; salgo a comprar y vuelvo.") }
            return
        }
        st.sinMunicionDesde = 0L
        // Al cambiar de arma (arco → instrumento, rifle → lanzagranadas), lo medido con la otra no vale.
        if (st.familia != l.armaTipo) { st.familia = l.armaTipo; st.consumo.olvidar() }
        // El pedido de munición para una praça vence a los 20 min (si apagaste las praças, no queda pegado).
        if (st.paraPraca > 0 && ahora - st.paraPracaEn > 20 * 60_000L) st.paraPraca = 0L
        val ocupada = when {
            s.turnoDePraca != null -> "con turno en la fila de la plaza (dura 1 min)"
            !s.protocoloEstable -> "esperando que la conexión se asiente"
            s.enMandado -> "en un mandado"
            s.viajando -> "viajando"
            s.muerto -> "muerta"
            mochila.isEmpty() -> "sin datos de la mochila"
            Registro.esMapaDeCaza(mapa) != true -> "fuera de un mapa de caza"
            else -> null
        }
        if (ocupada != null) { st.consumo.reiniciar(); st.estado = "$total $que · la reviso al volver a cazar ($ocupada)"; return }
        st.ultimaRevision = ahora
        st.consumo.observar(total, ahora)
        val d = Registro.datos
        val puesta = roidle.nucleo.Municion.puesta(mochila, ids)
        val nombre = { id: Int -> d.objeto(id)?.nombre ?: "objeto $id" }
        val puntos = fam.mapValues { (_, t) -> roidle.nucleo.Municion.puntaje(t, mapa, l, d, evitar, mochila) }
        val puntaje = { id: Int -> puntos[id] ?: 0.0 }
        val puntajePuesta = puesta?.let { puntaje(it.itemId) } ?: 0.0
        val mejorQueLleva = roidle.nucleo.Municion.mejorDisponible(mochila, ids, puntaje)
        // A una pila chica (menos de 30) no se cambia si ya lleva otra puesta: «me pongo Flecha Envenenada (3)» duraba 1 s.
        val ponerse = mejorQueLleva?.takeIf {
            !it.equipado && (puesta == null || (it.cantidad >= 30 && puntajePuesta < puntaje(it.itemId) * 0.95))
        }
        // La misma no se vuelve a pedir en 5 min (si el juego no contestó, no se insiste cada 20 s).
        if (ponerse != null && ahora - st.ultimoPonerse >= 20_000 && (ponerse.itemId != st.ultimoPonerseId || ahora - st.ultimoPonerse >= 300_000)) {
            st.ultimoPonerse = ahora; st.ultimoPonerseId = ponerse.itemId
            st.estado = "$total $que · me pongo ${nombre(ponerse.itemId)}"
            Registro.anotar("${quien}Munición: me pongo ${nombre(ponerse.itemId)} (${ponerse.cantidad}).")
            s.ponerse(ponerse.indice, roidle.nucleo.Municion.RANURA)
            return // esperar inventario actualizado antes de iniciar un mandado
        }
        val tienda = Registro.tiendaDeMunicion(l.armaTipo) ?: run {
            st.estado = "$total $que · no conozco una tienda que venda $que"
            st.bloqueo = "no conozco una tienda que venda $que"
            if (st.ultimoAviso != "sin-tienda") { st.ultimoAviso = "sin-tienda"; Registro.anotar("${quien}Munición: no conozco una tienda que venda $que.") }
            return
        }
        // El mismo viaje vende primero todo lo vendible: ese zeny y el peso que libera cuentan para comprar. Antes se
        // miraba solo el zeny y el peso de ese momento: con la mochila arriba del 60 % (o casi sin zeny) daba 0, no iba
        // nunca, y sin munición no caza, así que nada cambiaba (la tienda normal espera al 70 %).
        val vendible = mochila.filter { !it.equipado && it.cantidad > 0 && vender(it) }
        val zenyVenta = vendible.sumOf { (d.objeto(it.itemId)?.ventaNpc ?: 0).toLong() * minOf(it.cantidad, cuanto(it)) }
        val pesoVenta = vendible.sumOf { (d.objeto(it.itemId)?.peso ?: 0).toLong() * minOf(it.cantidad, cuanto(it)) }
        val medido = st.consumo.porHora()
        // Con instrumento o látigo solo se llega aquí si una habilidad con flecha está configurada (el Ataque Musical del bardo, que
        // el plan usa contra casi todo). Antes se suponían 120/h hasta medir, y STRILE gasta ~4.500/h: la primera compra trajo 240
        // flechas (3 min). Desde la v1.304 el cálculo cuenta los usos de la habilidad y los golpes normales que de verdad hace (con
        // instrumento o látigo esos no gastan): antes contaba los golpes que pedía cada monstruo sin la habilidad y daba 5 o 6 veces
        // más (6.325/h el Cazador que gastaba ~1.000).
        val estimado = roidle.nucleo.Municion.tirosHora(rend(), l.armaTipo).takeIf { it.isFinite() && it > 0 }
        // Lo que gasta de verdad manda si es más (el simulador se quedaba corto varias veces con el arco).
        val tiros = maxOf(medido ?: 0.0, estimado ?: 0.0).takeIf { it > 0 } ?: 600.0
        st.ritmo = tiros
        // La revisión de praças pidió munición para la visita (adentro no se compra): para eso alcance, con 10 min de más.
        val paraPraca = st.paraPraca
        val ritmo = "gasta ≈ ${tiros.toInt()}/h" + if (medido != null && medido >= (estimado ?: 0.0)) " (medido)" else " (calculado)"
        // Sin munición que hiera no caza ni gana nada: puede gastar hasta 3/4 de lo que tendrá (si no, un tercio).
        val sinNada = mejorQueLleva == null
        val dinero = zeny + zenyVenta
        val gastoMax = if (sinNada) dinero * 3 / 4 else dinero / 3
        val objetivo = maxOf(100.0, tiros * 2, tiros * (paraPraca + 10) / 60.0).toInt()
        val e = roidle.nucleo.Municion.elegir(tienda, l.armaTipo, mapa, l, d, evitar, gastoMax, objetivo, mochila) ?: run {
            st.estado = "$total $que · ${tienda.nombre} no vende $que que hieran a los monstruos de aquí"
            st.bloqueo = "${tienda.nombre} no vende $que que hieran aquí"
            if (st.ultimoAviso != "no-hiere") { st.ultimoAviso = "no-hiere"; Registro.anotar("${quien}Munición: ${tienda.nombre} no vende $que que hieran a los monstruos de $mapa.") }
            return
        }
        val deEsa = roidle.nucleo.Municion.quedan(mochila, setOf(e.tipo.id))
        val necesita = maxOf(50.0, tiros / 3, if (paraPraca > 0) tiros * (paraPraca + 5) / 60.0 else 0.0).toInt()
        // No contar pilas que no hieren: el total de la familia puede ocultar la falta de munición útil.
        val utiles = roidle.nucleo.Municion.quedan(mochila, ids.filter { puntaje(it) >= e.puntaje * roidle.nucleo.Municion.CAMBIA_POR_DEBAJO })
        val pocas = utiles < necesita
        val malas = deEsa < necesita && (mejorQueLleva?.let { puntaje(it.itemId) } ?: 0.0) < e.puntaje * roidle.nucleo.Municion.CAMBIA_POR_DEBAJO
        if (!pocas && !malas) {
            st.ultimoAviso = ""; st.paraPraca = 0L; st.bloqueo = null
            st.estado = "$total $que" + (puesta?.let { " (${nombre(it.itemId)} puesta)" } ?: "") +
                " · alcanza para ≈ ${roidle.nucleo.Textos.duracion((utiles / tiros * 3600).toLong())} · $ritmo"
            return
        }
        // Sin munición que hiera (o con la praça esperando) vuelve a intentar a los 2 min (antes 10: sin ella el bot se queda parado).
        val pausa = if (sinNada || paraPraca > 0) 120_000L else 600_000L
        if (ahora - st.ultimaCompra < pausa) {
            st.estado = "$total $que · vuelvo a la tienda en ${roidle.nucleo.Textos.duracion((pausa - (ahora - st.ultimaCompra)) / 1000)} · $ritmo"
            return
        }
        val n = roidle.nucleo.Municion.cantidad(tiros, e.precio, roidle.nucleo.Municion.PESO, dinero,
            if (pesoLibre == Long.MAX_VALUE) pesoLibre else pesoLibre + pesoVenta, gastoMax = gastoMax,
            partePeso = if (sinNada || paraPraca > 0) 1 else 4)
        if (n < (if (sinNada) 10 else 30)) {
            st.estado = "$total $que · no alcanza el zeny ($zeny z y ≈ $zenyVenta z de lo que vendería) o el peso para ${nombre(e.tipo.id)}"
            st.bloqueo = "le falta zeny o peso para comprar ${nombre(e.tipo.id)}"
            if (st.ultimoAviso != "sin-zeny") { st.ultimoAviso = "sin-zeny"; Registro.anotar("${quien}Munición: quedan $total $que y no alcanza el zeny ($zeny z y ≈ $zenyVenta z de lo que vendería) o el peso para comprar ${nombre(e.tipo.id)}.") }
            return
        }
        st.ultimaCompra = ahora; st.bloqueo = null
        st.estado = "$total $que · voy a comprar $n ${nombre(e.tipo.id)} · $ritmo"
        Registro.anotar("${quien}Munición: " + (if (pocas) "quedan $total $que" else "lo que llevo casi no hiere aquí") +
            "; voy a comprar $n ${nombre(e.tipo.id)} a ${e.precio} z (${e.razon}; $ritmo) en ${tienda.nombre}.")
        // El tope de gasto es lo que se planeó (no un tercio del zeny de antes de vender, que con poco zeny compraba
        // 30 flechas: medio minuto de caza); la reserva de siempre queda aparte.
        s.irDeCompras(roidle.nucleo.MandadoDeTienda(tienda, vender, listOf(e.tipo.id to (deEsa + n)), maxOf(200L, n.toLong() * e.precio + 10L * e.precio), volverA, null,
            { id -> if (id in ids) roidle.nucleo.Municion.PESO else d.objeto(id)?.peso ?: 0 }, pesoLibre, nombreDe = nombre, equipar = listOf(e.tipo.id to roidle.nucleo.Municion.RANURA),
            reservaZeny = roidle.nucleo.DirectorDeEquipo.reservaOperativa(zeny), cuantoVender = cuanto))
    }

    // ── El bot de cada acompañante: rol, apoyo y habilidades ────────────────────────────────────

    /** Cada minuto (o apenas llegan su config y sus habilidades) arma y guarda la config del bot del acompañante. */
    private fun configurarAcompanante(c: Companero) {
        val s2 = c.sesion; val a = c.a
        val apoya = a.esApoyoPuro()
        s2.puestoDeApoyo = a.ranura.takeIf { apoya }
        if (a.paso != Paso.CAZANDO || s2.enMandado || s2.muerto || s2.viajando || s2.pruebaCanalPase || s2.configuracionPendiente) return
        // «Farmear el equipo» (v1.223): su «No grupo» va primero, con o sin autopiloto; la config de rol, en la vuelta siguiente. Quien juega
        // por su cuenta (v1.269) no va a las salidas del grupo.
        if (!a.independiente && ponerModoNoGrupo(c)) return
        // Con el grupo que lleva el otro teléfono (v1.385), caza lo mismo que su líder.
        if (ponerLaCopia(c)) return
        // Haciendo su prueba de cambio de clase (solo, el grupo no lo mueve): su config es la de alguien que caza solo, aunque en el
        // grupo solo apoye. Al entrar o salir de la prueba se vuelve a armar enseguida.
        // Con el grupo cazando su prueba, sigue en el grupo pero también ataca (para sus objetos y lo que pida matar él).
        val pruebaConGrupo = c.pruebaEnGrupo != null && c.pilotoClase != null
        val enPrueba = c.pilotoClase != null && c.pruebaDeClase != null && c.pruebaDeClase != "mestre" && !pruebaConGrupo
        // Con el mapa del líder cerrado para él (su nivel no alcanza) caza por su cuenta: su config es la de quien caza solo, como en su
        // prueba sola (el que solo apoya también ataca). Al volver con el grupo, la de siempre. Quien juega por su cuenta (v1.269), siempre
        // la de quien caza solo, con lo que ignora él (o, cazando lo de su piloto de misiones, todo menos el monstruo de la misión).
        // En un grupo que lleva una de tus acompañantes (v1.292), la de su papel en ese grupo: los papeles y los buffs entre ellas.
        val grupoPropio = suGrupo(c)
        // Con la líder de su grupo a mano (v1.306): las de ese grupo que la app lleva, para los papeles (sin ella, como la principal en el
        // navegador: el apoyo sigue de apoyo y le da Kyrie a la líder). Antes la config era la de quien caza sola y el apoyo atacaba.
        val conLiderAMano = a.liderAMano?.let { l -> companeros.filter { it.a.liderAMano.equals(l, ignoreCase = true) && !it.atrasado && it.mapaCerrado == null } }
        val separado = (c.mapaCerrado != null || c.atrasado || (a.independiente && grupoPropio == null && conLiderAMano == null)) && !enPrueba && !pruebaConGrupo
        val solo = enPrueba || separado
        val modoPrueba = if (solo) "solo" else if (pruebaConGrupo) "grupo" else ""
        // Al salir de la prueba se vuelve a armar su config de siempre una vez aunque el autopiloto esté apagado (si no, se quedaba
        // con la de la prueba: ignorando todo menos el monstruo de la prueba).
        if (modoPrueba != c.modoConfigPrueba) { if (modoPrueba.isEmpty()) c.restaurarRol = true; c.modoConfigPrueba = modoPrueba; c.configurarPronto = true; if (!enPrueba) c.ignorarPrueba = null }
        // La salida a farmear el equipo en grupo usa el filtro del pase (solo a los monstruos de las piezas). Cada uno en su zona, el
        // suyo (v1.228; antes cazaba su zona entera con lo que ignora siempre): el que farmea, ya en «Farmar» y en el mapa de la salida,
        // caza solo a los monstruos que sueltan sus piezas. Su lista de antes se guarda como la del pase y vuelve al terminar.
        val paseActivo = (Preferencias.paseActivo(this) || Preferencias.farmearCartas(this) || Preferencias.farmearEquipo(this) || pidenAlla()) && paseEnCurso && Registro.paseObjetivo != null &&
            !Registro.grupoMiembro && !Registro.piloto.activo && ranurasExternas == null && Preferencias.grupo(this).activo &&
            // Cada uno en su zona con la bolsa común (v1.371): los que siguen con el líder cazan también solo a los monstruos de las piezas.
            FarmeoDeEquipo.salida.let { it == null || it.modo != roidle.nucleo.PlanDeFarmeo.Modo.SOLO || it.enBolsaComun }
        // Lo del pase y del farmeo del equipo es del grupo de la cuenta del lugar 0: no de las que van solas o en otro de tus grupos (v1.292).
        val filtroPase = paseMapa?.takeIf { paseActivo && !solo && !a.independiente && a.mapa == it.mapa && sesion?.mapaConCanal == s2.mapaConCanal }?.ignorar
        // Cazando su zona por una misión del piloto (v1.371), lo de esa misión: lo mismo que ignora el líder.
        val zonaDeMision = FarmeoDeEquipo.cazaSoloPorLaMision(a.quien())
        // Con el grupo en el otro teléfono (v1.385), lo que dijo él, aunque aquí esté apagado; llevándolo este, también si sale solo por las de allá.
        val zonaDeAlla = FarmeoDeEquipo.cazaSoloAlSeguir(a.quien())
        val filtroZona = FarmeoDeEquipo.filtroDe(a.quien())?.takeIf {
            !solo && !a.independiente && (zonaDeAlla || if (zonaDeMision) Preferencias.porSuCuenta(this) else Preferencias.farmearEquipo(this) || pidenAlla()) &&
                a.config?.let { cfg -> EditarConfig.modoNoGrupoDe(cfg) } == EditarConfig.FARMAR && a.mapa == FarmeoDeEquipo.mapaDeLaZona()
        }
        // El que farmea su zona, con el suyo; los demás, con el del grupo.
        val filtro = filtroZona ?: filtroPase
        val claveZona = filtroZona?.joinToString(",") ?: ""
        if (claveZona != c.claveZona) {
            c.claveZona = claveZona; c.configurarPronto = true
            if (filtroZona != null && zonaDeMision) Registro.anotar("[${a.quien()}] Misión: en su zona caza solo lo de la misión" +
                (FarmeoDeEquipo.zonasDelPase?.mob?.let { Registro.datos.monstruos[it]?.nombre }?.let { " ($it)" } ?: "") + "; lo demás del mapa, ignorado.")
            else if (filtroZona != null) Registro.anotar("[${a.quien()}] Equipo: en su zona caza solo " +
                (FarmeoDeEquipo.salida?.objetivosDe?.entries?.firstOrNull { it.key.equals(a.quien(), ignoreCase = true) }?.value.orEmpty()
                    .mapNotNull { Registro.datos.monstruos[it]?.nombre }.distinct().joinToString(", ").ifBlank { "a los monstruos de sus piezas" }) +
                " (los que sueltan sus piezas); lo demás del mapa, ignorado.")
        }
        val original = a.nombre.takeIf { it.isNotBlank() }?.let { Preferencias.evitarAntesDelPase(this,it) }
        // Quien juega por su cuenta (v1.269) también recupera aquí lo que ignoraba antes de una salida del pase o del equipo con el grupo.
        if (!paseActivo && filtroZona == null && original != null && a.config != null && (!solo || (a.independiente && !enPrueba))) {
            if (EditarConfig.evitadosDe(a.config!!).toSet() == original.toSet()) {
                Preferencias.guardarEvitarAntesDelPase(this,a.nombre,null)
                c.configurarPronto = true
            } else if (System.currentTimeMillis() - c.ultimaConfig >= 15_000) {
                c.ultimaConfig = System.currentTimeMillis()
                s2.guardarConfig(EditarConfig.evitar(a.config!!,original))
            }
            return
        }
        // (Con el pase en otro mapa no se tocaba su config, tampoco en su prueba: se quedaba con la de apoyo y no mataba nada.)
        if (paseActivo && filtro == null && !solo && !a.independiente) return
        if (!paseActivo && filtroZona == null && Autopiloto.modo == Autopiloto.Modo.APAGADO && !a.soloApoyo && ranurasExternas == null && !c.restaurarRol && !solo && !pruebaConGrupo) return
        if (filtro != null && original == null && a.nombre.isNotBlank() && a.config != null)
            Preferencias.guardarEvitarAntesDelPase(this,a.nombre,EditarConfig.evitadosDe(a.config!!))
        val ahora = System.currentTimeMillis()
        val claveAtaque = if (filtroPase != null) "${Registro.paseObjetivo}:${s2.mapaConCanal}:${a.rol?.rol}" else ""
        if (claveAtaque != c.claveAtaquePase) {
            c.claveAtaquePase = claveAtaque; c.desdeAtaquePase = ahora; c.impactosPase = -1L
            c.ensayoAtaquePase = false; c.recuperacionesPase = 0
        }
        if (filtroPase != null && a.rol != null && !a.esApoyoPuro() && a.botLigado == true) {
            val impactos = a.resumenObservado()?.positivos
            if (impactos != null) {
                if (impactos != c.impactosPase) { c.impactosPase = impactos; c.desdeAtaquePase = ahora }
                if (ahora-c.desdeAtaquePase >= 120_000 && c.recuperacionesPase < 2) {
                    c.recuperacionesPase++; c.desdeAtaquePase = ahora; c.configurarPronto = true; c.firmaPreferencia = ""
                    if (a.rol?.rol == roidle.nucleo.Rol.APOYO_ATAQUE && (a.parametro("SP") ?: 0) >= a.spMax()*0.5)
                        c.ensayoAtaquePase = true
                    Registro.anotar("Pase [${a.quien()}]: 120 s sin impactos propios; reenvío preferencia ofensiva y reviso habilidad compatible (intento ${c.recuperacionesPase}/2).")
                }
            }
        }
        val configActual = a.config
        val contexto = "${a.nombre}|${s2.mapaConCanal}|${a.build?.id}"
        if(contexto != c.contextoEnsayo){
            c.contextoEnsayo=contexto; c.ensayoNormalHasta=0; c.ensayoNormalUsado=false
            c.vigilanciaAtaque.reiniciar()
        }
        if (filtroPase == null && Autopiloto.modo == Autopiloto.Modo.AUTO && !a.esApoyoPuro() &&
            a.botLigado == true && s2.protocoloEstable && configActual != null) {
            val ids = roidle.nucleo.LecturaCombate.ataques(configActual)
            val aviso = c.vigilanciaAtaque.observar(ahora,contexto,configActual,a.combateObservado,a.mapa,
                a.parametro("SP"),a.spMax(),a.parametro("HP"),a.parametro("HP máximo"))
            if(aviso.isNotEmpty()){
                // Con los nombres, y la munición o las monedas solo si las usa (v1.195: salía en todos, también en un Cruzado).
                val usaMunicion = a.luchador(Registro.datos)?.armaTipo in roidle.nucleo.Luchador.CON_MUNICION
                val usaMonedas = a.skills.any { it.id == 500 && it.nivel > 0 }
                Registro.anotar("[${a.quien()}] Habilidades configuradas sin actividad observada en 120 s: " +
                    aviso.joinToString { id -> a.skills.firstOrNull { it.id == id }?.nombre ?: "#$id" } + ". Reviso su rotación" +
                    (if (usaMunicion) " y la munición" else "") + (if (usaMonedas) "; las de monedas dependen de Cara o Cruz" else "") + ".")
                val flechas = roidle.nucleo.Municion.puesta(a.mochila,roidle.nucleo.Municion.FLECHAS.keys)
                if(!c.ensayoNormalUsado && a.rol?.rol==roidle.nucleo.Rol.APOYO_ATAQUE && flechas!=null &&
                    aviso.any { it in setOf(316,324) } && ids.any { it in setOf(316,324) }){
                    c.ensayoNormalUsado=true;c.ensayoNormalHasta=ahora+120_000;c.configurarPronto=true
                    Registro.anotar("[${a.quien()}] Ensayo ofensivo de 120 s, conserva canciones y rol.")
                }
            }
        } else c.vigilanciaAtaque.reiniciar()
        if(c.ensayoNormalHasta in 1..ahora){c.ensayoNormalHasta=0;c.configurarPronto=true;Registro.anotar("[${a.quien()}] Fin del ensayo; restauro decisión normal.")}
        if (!c.configurarPronto && ahora - c.ultimaConfig < 60_000) return
        val forzado = c.configurarPronto
        c.configurarPronto = false; c.ultimaConfig = ahora
        val quien = a.quien()
        val conSuGrupo = grupoPropio?.takeIf { !solo }
        val conLaDeAMano = conLiderAMano?.takeIf { !solo && conSuGrupo == null }
        val r = try { Autopiloto.calcularAcompanante(a, (ranurasExternas != null && conSuGrupo == null) || conLaDeAMano != null, filtro,c.ensayoAtaquePase && filtroPase != null,Registro.paseObjetivo, c.ensayoNormalHasta > ahora,
            enPrueba = solo, ignorarPrueba = if (enPrueba) c.ignorarPrueba else if (a.independiente && conLaDeAMano == null) c.ignorarMision else null, atacaEnGrupo = pruebaConGrupo,
            conSuGrupo = conSuGrupo?.map { it.a } ?: conLaDeAMano?.map { it.a }, ignorarDelLider = conSuGrupo?.let { ignoradosDelGrupo(it.first()) }) } catch (e: Exception) { Registro.anotar("[$quien] No pude armar su config: ${e.javaClass.simpleName} · ${e.message}"); return }
        if (r == null) {
            if (a.falta != c.ultimaFalta) { c.ultimaFalta = a.falta; Registro.anotar("[$quien] Todavía no configuro su bot: ${a.falta}.") }
            return
        }
        r.aviso?.let { if (it != c.ultimaFalta) { c.ultimaFalta = it; Registro.anotar("[$quien] $it") } }
        s2.puestoDeApoyo = a.ranura.takeIf { a.esApoyoPuro() }
        // Con su «No grupo» como lo pide el farmeo del equipo: si no, esta config (armada de la de antes) se lo devolvía.
        val cfg = r.config?.let { x -> FarmeoDeEquipo.modoDe(a.quien(), zonasEncendidas())?.let { EditarConfig.modoNoGrupo(x, it == EditarConfig.FARMAR) } ?: x }
        var enviada = false
        if (cfg != null) {
            // Si el servidor acepta la config pero no conserva algo de ella, se pediría lo mismo cada minuto para siempre:
            // a la tercera vez seguida con la misma config se deja de insistir (hasta que cambie lo que se quiere).
            // Por lo que importa (la firma de la config y sus pociones), no por el texto: si el servidor reordena o agrega campos, con
            // el texto el tope de 3 no llegaba nunca y se volvía a mandar cada minuto.
            val firma = (roidle.nucleo.ConfigDeRol.firma(cfg) + "|" + roidle.nucleo.EditarConfig.pocionesDe(cfg, "pocoesHp") + "|" +
                roidle.nucleo.EditarConfig.pocionesDe(cfg, "pocoesSp")).hashCode()
            if (firma != c.firmaConfigEnviada) { c.firmaConfigEnviada = firma; c.vecesMismaConfig = 0; c.ultimoEnvioConfig = 0 }
            // Si solo cambia qué ataque usa contra cada monstruo, como mucho cada 15 min (v1.194): con el SP de ese momento y lo medido, el
            // plan iba y venía entre dos casi iguales (Redingo: «Cabra: golpe normal» y al minuto «Rocoso: golpe normal») y se guardaba cada vez.
            // Lo que pide un cambio de verdad (rol, apoyo, mapa, el pase, pociones) va enseguida.
            val difs = roidle.nucleo.ConfigDeRol.diferencias(a.config, cfg)
            val soloAtaques = filtro == null && !forzado && difs.isNotEmpty() && difs.all { it.startsWith("ataques por monstruo") || it.startsWith("ataques generales") } &&
                roidle.nucleo.EditarConfig.pocionesDe(cfg, "pocoesHp") == a.config?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp") } &&
                roidle.nucleo.EditarConfig.pocionesDe(cfg, "pocoesSp") == a.config?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesSp") }
            when {
                soloAtaques && ahora - c.ultimoCambioAtaques < 15 * 60_000L -> Unit
                // Recién enviada: el servidor todavía no contestó con ella puesta. En la v129 esto contaba como un
                // intento fallido y en 2 segundos ya daba el aviso de «no la deja igual» sin que fuera cierto.
                ahora - c.ultimoEnvioConfig < 20_000 -> Unit
                c.vecesMismaConfig < 3 -> {
                    c.vecesMismaConfig++; c.ultimoEnvioConfig = ahora
                    Registro.anotar("[$quien] Configuro su bot: ${r.texto}.")
                    if (soloAtaques) c.ultimoCambioAtaques = ahora
                    s2.guardarConfig(cfg)
                    enviada = true
                }
                c.vecesMismaConfig == 3 -> {
                    c.vecesMismaConfig = 4
                    Registro.anotar("[$quien] El servidor guarda su config pero no la deja igual a la pedida (3 intentos); dejo de insistir con esta misma. Queda distinto → " +
                        roidle.nucleo.ConfigDeRol.diferencias(a.config, cfg).joinToString(" · ").take(500))
                }
            }
        } else {
            c.firmaConfigEnviada = 0; c.vecesMismaConfig = 0; c.ultimoEnvioConfig = 0
            if (r.texto != c.ultimoTexto) Registro.anotar("[$quien] Su bot ya está así: ${r.texto}.")
        }
        // En grupo: el apoyo se queda atrás (mantener distancia); el que pega, adelante. Se manda al mandar la config o al cambiar
        // el grupo (al salir y volver a entrar, el juego la pierde). Antes también cada minuto con una config que ya no se mandaba.
        val firma = firmaDe(a.grupo, r.avanza)
        if (a.grupo?.enGrupo == true && (enviada || firma != c.firmaPreferencia)) { c.firmaPreferencia = firma; s2.preferenciaDeGrupo(r.avanza) }
        c.restaurarRol = false
        c.ultimoTexto = r.texto
        Registro.avisarPantalla()
    }

    /**
     * «No grupo» del bot del acompañante (v1.223): «Farmar por conta própria» si farmea su zona en la salida de «Farmear el equipo» (y su
     * bot lo ofrece), «Seguir o líder» si no. El juego lo vuelve a «Seguir» cada vez que entra a un grupo: se revisa en cada vuelta. True
     * si mandó la config (la de rol espera a la respuesta del servidor).
     */
    private fun ponerModoNoGrupo(c: Companero): Boolean {
        val a = c.a
        val cfg = a.config ?: return false
        val quiere = FarmeoDeEquipo.modoDe(a.quien(), zonasEncendidas()) ?: return false
        // Por qué farmea (o farmeaba) su zona: «Equipo» o «Pase» (v1.371).
        val etiqueta = FarmeoDeEquipo.porQueFarmea(a.quien())
        if (quiere != c.modoNoGrupoPedido) { c.modoNoGrupoPedido = quiere; c.vecesModoNoGrupo = 0 }
        if (EditarConfig.modoNoGrupoDe(cfg) == quiere) { c.vecesModoNoGrupo = 0; if (quiere == EditarConfig.SEGUIR) FarmeoDeEquipo.restaurado(a.quien()); return false }
        if (quiere == EditarConfig.FARMAR && a.farmarPorConta != true) return false
        val ahora = System.currentTimeMillis()
        if (ahora - c.ultimoModoNoGrupo < 30_000) return false
        // Si el servidor lo acepta pero no lo conserva, se pediría cada 30 s para siempre: a la tercera vez seguida se deja (hasta que
        // cambie lo que se quiere o lo tome).
        if (c.vecesModoNoGrupo >= 3) {
            if (c.vecesModoNoGrupo == 3) { c.vecesModoNoGrupo++; Registro.anotar("[${a.quien()}] $etiqueta: su bot no se queda con «" +
                (if (quiere == EditarConfig.FARMAR) "Farmear por mi cuenta" else "Seguir al líder") + "» (lo pedí 3 veces); dejo de insistir.") }
            return false
        }
        c.vecesModoNoGrupo++
        c.ultimoModoNoGrupo = ahora
        Registro.anotar("[${a.quien()}] $etiqueta: " + if (quiere == EditarConfig.FARMAR) "farmea su zona del mapa («Farmear por mi cuenta»)."
            else "vuelve a seguir al líder («Seguir al líder»).")
        c.sesion.guardarConfig(EditarConfig.modoNoGrupo(cfg, quiere == EditarConfig.FARMAR))
        return true
    }

    /**
     * Si la app lleva el «No grupo» de los acompañantes: con «Farmear el equipo» o con «Farmear por mi cuenta» elegido para el grupo (v1.375;
     * desde la v1.371, con el pase o las misiones de cada uno en su zona). Con los pilotos de los dos teléfonos juntos (v1.385), también si lo eligió el que
     * lleva el grupo.
     */
    private fun zonasEncendidas() = Preferencias.farmearEquipo(this) || Preferencias.porSuCuenta(this) ||
        ConOtroTelefono.decision?.let { it.porSuCuenta || it.salida != null || it.enSuZona.isNotEmpty() } == true

    /** Hasta cuándo un viaje a la tienda pedido a mano lleva a todos los acompañantes ([acompananteATienda]). */
    @Volatile private var tiendaATodosHasta = 0L
    /**
     * El viaje del grupo del líder a la tienda en una salida arriesgada (v1.255; [revisarTienda]): quiénes van, para volver juntos. Hasta
     * [tiendaJuntosHasta] el viaje de la principal lleva a los acompañantes que cazan con ella ([acompananteATienda]).
     */
    private var tiendaEnGrupo: roidle.nucleo.TiendaEnGrupo? = null
    @Volatile private var tiendaJuntosHasta = 0L
    /** La última vez que se volvió a mirar a los del grupo del líder que no salieron con los demás (v1.255; [acompananteATienda]). */
    private var tiendaJuntosMirado = 0L
    /** Las pociones de HP que más se le vieron a la principal (para saber si las gasta; [revisarTienda]). */
    @Volatile private var pocionesMaxPrincipal = 0

    /**
     * La principal sale a una tienda: van a la misma los acompañantes que la necesitan o aprovechan el viaje, todos si lo pediste a mano y,
     * en una salida arriesgada, los que cazan con el líder, que vuelven juntos (v1.255). [soloJuntos]: se vuelve a mirar a los del grupo del
     * líder que no pudieron salir con los demás (una config a medio guardar), mientras dura la ventana del viaje.
     */
    private fun acompananteATienda(s: Sesion, soloJuntos: Boolean = false) {
        if (!Preferencias.grupo(this).activo) return
        val ahora = System.currentTimeMillis()
        val todos = !soloJuntos && ahora < tiendaATodosHasta
        // La salida arriesgada (v1.255): los que cazan con el líder van todos y vuelven juntos (los que farmean solos en su zona, no).
        val viaje = tiendaEnGrupo?.takeIf { ahora < tiendaJuntosHasta }
        val salida = if (viaje != null) salidaArriesgada() else null
        if (soloJuntos && salida == null) return
        for (c in companeros) {
            // Quien juega por su cuenta (v1.269) va a la tienda cuando le hace falta a él, no con la principal. El que caza aparte (su nivel, el
            // mapa cerrado, su prueba sola, su praça) tampoco deja su mapa por el viaje de ella, salvo el que pediste para todos (v1.278).
            if (c.a.independiente || (!todos && !conElGrupo(c))) continue
            if (soloJuntos && viaje?.quienes?.any { it.equals(c.a.quien(), ignoreCase = true) } == true) continue
            if (c.a.paso != Paso.CAZANDO || c.sesion.enMandado || c.sesion.muerto || c.sesion.viajando || c.sesion.pruebaCanalPase || c.a.botLigado != true || c.sesion.turnoDePraca != null) continue
            // Una compra de equipo o munición del líder no arrastra a todo el grupo; sí un viaje pedido a mano, y el que ya va a
            // quedarse corto de pociones aprovecha el viaje (v1.190: antes iba solo si ya le faltaban y al rato volvía por su cuenta).
            if (!c.sesion.protocoloEstable || c.sesion.configuracionPendiente) continue
            val juntos = viaje != null && salida != null && conElLiderEnLaSalida(c, salida)
            if (soloJuntos && !juntos) continue
            if (!todos && !juntos && c.a.necesitaTienda() == null && !c.a.aprovechaViaje()) continue
            val plan = Registro.planDeTiendaAcompanante(c.a, null, c.sesion.mapaParaVolver.ifBlank { null })
            if (plan == null) { if (!soloJuntos) Registro.anotar("[${c.a.quien()}] no pude armar su viaje a la tienda."); continue }
            val q = c.a.quien()
            if (juntos && viaje != null) plan.esperarA = { viaje.aQuienEspera(q) }
            Registro.anotar("Grupo: $q va también a la tienda" + (if (juntos) " (vuelven juntos)" else "") + ".")
            if (c.sesion.irDeCompras(plan) && juntos && viaje != null) {
                viaje.sumar(q) { c.sesion.comprandoEnTienda }
                // Acaba de reponer: su propia cuenta de 10 min empieza aquí (si no, al volver podía pedir otro viaje del grupo).
                c.ultimaTiendaPropia = ahora
            }
        }
    }

    private fun detenerAcompanante(c: Companero, motivo: String) {
        companeros.remove(c)
        try { if (c.sesion.paso != Paso.DETENIDO) c.sesion.detener(motivo) } catch (e: Exception) { }
        c.a.paso = Paso.DETENIDO
        Acompanantes.lista.remove(c.a)
    }

    private fun detenerAcompanantes(motivo: String) = companeros.toList().forEach { detenerAcompanante(it, motivo) }

    // ── Jugar a mano en el navegador ────────────────────────────────────────────────────────────
    // Una cuenta solo puede estar conectada en un lugar: para jugar un personaje en el navegador la app lo suelta (con
    // aviso al servidor, para que entre ya) y no lo reconecta hasta «Volver al automático». Su bot del servidor sigue
    // cazando con la config que le dejó la app; los demás siguen con la app.

    private fun guardarAMano() = Preferencias.guardarAMano(this, aMano)

    /**
     * Suelta a la principal. Con acompañantes conectados, siguen con la app y la siguen como líder (el modo «líder en
     * navegador»); sin ellos, la app se detiene. [yaDesconectada]: el servidor ya la sacó (entraste desde el navegador).
     */
    private fun soltarPrincipal(yaDesconectada: Boolean = false) {
        val s = sesion
        // Una prueba del pase en curso no queda a medias: sus acompañantes quedarían sin seguir al líder ni encender.
        if (s != null && pruebaCanal != null) terminarPruebaCanal(s, "la soltaste para jugarla a mano")
        if (ensayoManual != null) terminarManualPase("la soltaste para jugarla a mano")
        val nombre = nombrePrincipal.ifBlank { Registro.nombrePersonaje }.trim()
        aMano = aMano.copy(principal = nombre.ifBlank { "La que lleva el grupo" })
        guardarAMano()
        sesion = null
        olvidarElOtroTelefono()
        if (!yaDesconectada && s != null && s.paso != Paso.DETENIDO) s.detener("A mano en el juego: la app la soltó.")
        val siguen = companeros.filter { it.a.ranura !in aMano.acompanantes }
        if (siguen.isEmpty() || nombre.isBlank() || nombre.toIntOrNull() != null) {
            detenerTodo("${aMano.principal} está a mano en el navegador; toca «Conectar» para que la app la retome.")
            return
        }
        liderExterno = nombre
        ranurasExternas = siguen.map { it.a.ranura }.toSet()
        // Lo que decía la sesión de la principal del grupo ya no vale: el grupo lo arma ella en el navegador (v1.285).
        Registro.faltanEnGrupo = emptyList(); Registro.grupoSinArmar = ""
        aplicarGrupo()
        Registro.anotar("A mano: $nombre se juega en el navegador; ${cuentasEnTexto(siguen.size)} la siguen como líder.")
        lado.enCurso("${cuentasEnTexto(siguen.size)} · $nombre a mano en el navegador")
    }

    /** La principal vuelve al automático: la app la reconecta (si sigue abierta en el navegador, el juego la saca de allí). */
    private fun retomarPrincipal() {
        if (aMano.principal.isBlank()) return
        val r = red ?: return
        val config = configReciente(r)
        Registro.anotar("Vuelve al automático: reconecto a ${aMano.principal}.")
        aMano = aMano.copy(principal = "")
        guardarAMano()
        liderExterno = ""
        ranurasExternas = null
        Registro.motivoDeParada = ""
        iniciarPrincipal(r, config)
    }

    /** Suelta a un acompañante (los demás y la principal siguen con la app). */
    private fun soltarAcompanante(ranura: Int) {
        if (ensayoManual?.ranura == ranura) terminarManualPase("se soltó esa cuenta para jugarla a mano")
        if (pruebaCanal?.ranura == ranura) sesion?.let { terminarPruebaCanal(it, "se soltó esa cuenta para jugarla a mano") }
        // Su nombre de ahora, antes de soltarlo: sigue siendo tuyo en el grupo aunque la ranura esté guardada con número o vacía. Sin ella
        // conectada, el de su ranura (v1.306: si no, quedaba el de la última vez, aunque hayas cambiado de personaje, y las de su grupo
        // habrían seguido a ese).
        listOf(companeros.firstOrNull { it.a.ranura == ranura }?.a?.nombre.orEmpty(), Credenciales.leerAcompanante(this, ranura).personaje)
            .map { it.trim() }.firstOrNull { it.isNotBlank() && it.toIntOrNull() == null }?.let { Preferencias.guardarNombreAMano(this, ranura, it) }
        aMano = aMano.copy(acompanantes = aMano.acompanantes + ranura)
        guardarAMano()
        companeros.firstOrNull { it.a.ranura == ranura }?.let { c ->
            val quien = c.a.quien()
            detenerAcompanante(c, "A mano en el juego: la app la soltó.")
            Registro.anotar("A mano: $quien se juega en el juego; la app no la reconecta hasta «Volver al automático».")
        }
        ranurasExternas?.let { ranurasExternas = it - ranura }
        // Las de su grupo, si lo llevaba ella, la siguen igual (v1.306): su papel cambia ya, no en el segundo siguiente.
        companeros.forEach { if (actualizarPapel(it)) cambioDeGrupo(it) }
        aplicarGrupo()
        if (sesion == null && companeros.isEmpty()) detenerTodo("Todos tus personajes están a mano en el navegador; toca «Conectar» para que la app los retome.")
    }

    /** Un acompañante vuelve al automático. */
    private fun retomarAcompanante(ranura: Int) {
        if (ranura !in aMano.acompanantes) return
        aMano = aMano.copy(acompanantes = aMano.acompanantes - ranura)
        guardarAMano()
        Preferencias.guardarNombreAMano(this, ranura, "")
        val cuenta = Credenciales.acompanantes(this).firstOrNull { it.first == ranura }?.second ?: return
        val config = red?.let { configReciente(it) } ?: return
        ranurasExternas?.let { ranurasExternas = it + ranura }
        Registro.anotar("Vuelve al automático: reconecto a ${cuenta.personaje.ifBlank { "la cuenta ${ranura + 1}" }}.")
        if (companeros.none { it.a.ranura == ranura }) arrancarAcompanante(ranura, cuenta, config)
        // Las de su grupo vuelven a seguirla en la app (v1.306): su papel cambia ya.
        companeros.forEach { if (actualizarPapel(it)) cambioDeGrupo(it) }
        aplicarGrupo()
    }

    // ── Autopiloto ──────────────────────────────────────────────────────────────────────────────
    private val sugeridas = HashSet<String>()
    private var nivelVisto = 0L

    /** Calcula (en el hilo del autopiloto) y luego, en el de la sesión, actúa o avisa según el modo. */
    // ── Pase de batalla: las misiones de cazar, una por una, con todo el grupo ─────────────────────

    private var paseMob: Int? = null
    private var paseMapa: roidle.nucleo.PilotoDelPase.Mapa? = null
    /** Para qué se calculó [paseMapa]: el monstruo, el nivel menor y quiénes van (si uno se va a su praça, se recalcula sin él). */
    private var paseMapaDe: Triple<Int, Int, String>? = null
    /** Quiénes necesitan el monstruo que caza el pase (como los nombra el pase); null = todavía no se sabe. */
    @Volatile private var paseQuienes: Set<String>? = null
    /** Monstruos que no se pueden cazar ahora (sin mapa seguro y abierto para todos), con el motivo. */
    private val paseDescartados = LinkedHashMap<Int, String>()
    /** Viajes al mapa del objetivo del pase o de las cartas que terminaron sin llegar («mob|mapa» → cuántos; v1.200). */
    private val paseViajesSinLlegar = HashMap<String, Int>()
    private var paseNivelDescartes = 0
    private var paseUltimaOrden = ""
    private var paseUltimaOrdenEn = 0L
    private var paseEnCurso = false
    private data class EnsayoManual(val ranura: Int, val nombre: String, val mob: Int, val lugar: String,
        val inicio: Long, val verificador: roidle.nucleo.VerificadorDelPase,
        var apagadoDesde: Long = 0, var bajas: Int = 0, var compartidas: Int = 0, var consulta: Long = 0)
    private var ensayoManual: EnsayoManual? = null

    private fun eventoManualPase(ss: Sesion, e: Evento) {
        val x = ensayoManual ?: return
        if (x.apagadoDesde == 0L || companeros.none { it.a.ranura == x.ranura && it.sesion === ss } ||
            ss.mapaConCanal != x.lugar) return
        val ahora = roidle.caza.Plataforma.ahora()
        when (e) {
            is Evento.Abate -> if (e.mobId == x.mob.toLong()) {
                if (e.compartido) x.compartidas++ else x.bajas++
            }
            is Evento.Pase -> x.verificador.pase(x.nombre,x.lugar,e.estado,ahora)
            else -> Unit
        }
    }
    private fun terminarManualPase(motivo: String) {
        val x = ensayoManual ?: return
        ensayoManual = null
        val evidencia = companeros.firstOrNull { it.a.ranura == x.ranura }?.sesion?.evidenciaManual() ?: "sesión no disponible"
        companeros.firstOrNull { it.a.ranura == x.ranura }?.let { c ->
            c.sesion.pruebaCanalPase=false; c.sesion.reiniciarCazaManual()
            c.configurarPronto=true; c.ultimoSeguir=0
            if (c.sesion.paso == Paso.CAZANDO && !c.sesion.muerto && !c.sesion.enMandado && !c.sesion.viajando)
                c.sesion.encenderBot()
        }
        Preferencias.guardarPruebaManualPase(this,false)
        val avance = x.verificador.informe(x.nombre,roidle.caza.Plataforma.ahora(),true,null,null,false).avance
        Registro.paseManualDiagnostico = "${x.nombre}: $motivo · propias ${x.bajas}, compartidas ${x.compartidas}, crédito observado +$avance · $evidencia; retorno al bot nativo solicitado"
        Registro.anotar("Caza independiente: ${Registro.paseManualDiagnostico}")
        Registro.avisarPantalla()
    }
    private fun revisarManualPase(s: Sesion) {
        val ahora=roidle.caza.Plataforma.ahora()
        val x=ensayoManual
        val mob=Registro.objetivoDelPase()
        val lugar=lugarConfirmado(s)
        val habilitada=Preferencias.pruebaManualPase(this) && Preferencias.paseActivo(this) && paseEnCurso &&
            !Registro.piloto.activo && !Registro.grupoMiembro && Preferencias.grupo(this).activo && ranurasExternas==null &&
            pruebaCanal==null && mob!=null && lugar!=null && s.paso==Paso.CAZANDO && !s.muerto && !s.viajando && !s.enMandado
        fun listo(c: Companero): Boolean = c.sesion.paso==Paso.CAZANDO && !c.sesion.muerto && !c.sesion.viajando &&
            !c.sesion.enMandado && lugarConfirmado(c.sesion)==lugar && c.a.hpMax?.let { it>0 && (c.a.hp ?: 0L)>=it*0.80 }==true
        if (x!=null) {
            val c=companeros.firstOrNull { it.a.ranura==x.ranura }
            if (!habilitada || mob!=x.mob || lugar!=x.lugar || c==null || !listo(c)) {
                terminarManualPase("cancelada por cambio de contexto o salud"); return
            }
            if (x.apagadoDesde==0L) {
                if (c.a.botLigado==false) {
                    x.apagadoDesde=ahora
                    c.a.pase?.let { x.verificador.pase(x.nombre,x.lugar,it,ahora) }
                    c.sesion.pedirPase()
                } else if (ahora-x.inicio>=15_000) { terminarManualPase("apagado del bot no confirmado"); return }
                else { Registro.paseManualDiagnostico="${x.nombre}: esperando apagado confirmado"; return }
            }
            if (c.a.botLigado!=false) { terminarManualPase("el bot nativo volvió a encenderse"); return }
            val duracion=ahora-x.apagadoDesde
            if (duracion>=90_000) { terminarManualPase(if(x.bajas>0) "ataque manual con bajas propias notificadas" else "sin bajas propias comprobadas"); return }
            if (duracion>=65_000 && x.consulta==0L) { x.consulta=ahora; c.sesion.pedirPase() }
            val estado=c.sesion.cazarManualPase(x.lugar,x.mob)
            Registro.paseManualDiagnostico="${x.nombre}: $estado · ${duracion/1000}s · propias ${x.bajas}, compartidas ${x.compartidas} · ${c.sesion.evidenciaManual()}"
            return
        }
        if (!Preferencias.pruebaManualPase(this)) return
        if (!habilitada || Preferencias.pruebaCanalPase(this) || mob==null || lugar==null) {
            Registro.paseManualDiagnostico="esperando pase activo y canal confirmado (desactivar prueba de otro canal)"; return
        }
        val c=companeros.filter { listo(it) && !it.a.esApoyoPuro() && it.a.botLigado==true &&
            it.a.rol?.rol == roidle.nucleo.Rol.TANQUE &&
            it.a.pase?.misiones?.any { m -> m.mobId==mob && m.paga && m.pendiente }==true &&
            it.a.rendimiento(Registro.datos)?.riesgo?.orden?.let { it < roidle.nucleo.Riesgo.POCIONES.orden }==true
        }.maxByOrNull { it.a.hpMax ?: 0L }
        if (c==null) { Registro.paseManualDiagnostico="esperando tanque sano con misión activa y mapa seguro"; return }
        ensayoManual=EnsayoManual(c.a.ranura,c.a.nombre,mob,lugar,ahora,roidle.nucleo.VerificadorDelPase(mob,lugar,ahora))
        limpiarFormacionPase()
        c.sesion.pruebaCanalPase=true
        c.sesion.reiniciarCazaManual()
        c.sesion.apagarBot()
        Registro.anotar("Caza independiente: inicio de prueba con ${c.a.nombre}.")
    }

    private data class EnsayoCanal(val ranura: Int,val nombre: String,val mob: Int,val origen: String,val destino: String,
        var fase: Int,val inicio: Long,var desde: Long,val credito: roidle.nucleo.PruebaCreditoCanal,var bajas: Int = 0,
        val caza: roidle.nucleo.VerificadorDelPase = roidle.nucleo.VerificadorDelPase(mob,destino,inicio),var avanceCaza: Int = 0)
    private var pruebaCanal: EnsayoCanal? = null
    private var canalPedidoPrueba = 0L
    private var canalUltimoTic = 0L

    private fun lugarConfirmado(s: Sesion): String? =
        s.estadoGrupo?.miembros?.firstOrNull { it.yo && it.online && it.vivo && (it.canal > 0 || "@c" in it.mapa) }?.lugar

    private fun terminarPruebaCanal(s: Sesion, resultado: String) {
        val x = pruebaCanal
        pruebaCanal = null
        s.pruebaCanalPase = false
        companeros.forEach { c ->
            val era = c.sesion.pruebaCanalPase
            c.sesion.pruebaCanalPase = false
            if (era) {
                c.configurarPronto = true; c.ultimoSeguir = 0
                // Restablecer la caza incluso si la vuelta la realiza el coordinador normal.
                if (!c.sesion.muerto && !c.sesion.enMandado && !c.sesion.viajando && c.sesion.paso == Paso.CAZANDO) {
                    if (c.sesion.mapaConCanal == s.mapaConCanal) c.sesion.encenderBot()
                    else if (!s.viajando && !s.muerto && !s.enMandado) c.sesion.viajarYCazar(s.mapaConCanal,c.a.config)
                }
            }
        }
        Preferencias.guardarPruebaCanalPase(this,false)
        canalPedidoPrueba = 0L
        Registro.paseCanalDiagnostico = resultado + (x?.let { " · ${it.nombre}: ${it.bajas} bajas en ${it.destino}, +${it.avanceCaza} crédito observado al cazar; retorno al seguimiento normal" } ?: "")
        Registro.anotar("Pase canal: ${Registro.paseCanalDiagnostico}")
        Registro.avisarPantalla()
    }

    private fun eventoPruebaCanal(nombre: String, ss: Sesion, e: Evento) {
        val x = pruebaCanal ?: return
        val c = companeros.firstOrNull { it.a.ranura == x.ranura } ?: return
        val propio = ss === c.sesion
        val lugar = lugarConfirmado(ss)
        if (ss.viajando || ss.muerto || ss.enMandado || (if (propio) lugar != x.destino else lugar != x.origen)) return
        if (e is Evento.Abate && !e.compartido) {
            if (propio && e.mobId == x.mob.toLong() && x.fase <= 1) x.bajas++
            if (x.fase == 3) x.credito.abate(e.mobId,propio)
        }
        if (e is Evento.Pase && propio && x.fase <= 1) {
            val ahora = roidle.caza.Plataforma.ahora()
            x.caza.pase(nombre,x.destino,e.estado,ahora)
            x.avanceCaza = x.caza.informe(nombre,ahora,true,true,true,false).avance
        }
        if (e is Evento.Pase && propio && x.fase == 3 && c.a.botLigado == false)
            x.credito.pase(nombre,e.estado,roidle.caza.Plataforma.ahora())
    }

    private fun revisarPruebaCanal(s: Sesion) {
        if (ensayoManual != null) return
        val ahora = roidle.caza.Plataforma.ahora()
        if (ahora-canalUltimoTic < 5_000) return
        canalUltimoTic = ahora
        val x = pruebaCanal
        val mob = Registro.objetivoDelPase()
        val lugar = lugarConfirmado(s)
        val m = paseMapa
        val habilitada = Preferencias.pruebaCanalPase(this) && Preferencias.paseActivo(this) && paseEnCurso &&
            mob != null && m != null && !Registro.piloto.activo && !Registro.grupoMiembro &&
            Preferencias.grupo(this).activo && ranurasExternas == null
        fun sana(hp: Long?, max: Long?) = hp != null && max != null && max > 0 && hp >= max*0.75
        fun lista(ss: Sesion) = ss.paso == Paso.CAZANDO && !ss.viajando && !ss.muerto && !ss.enMandado
        val cs = companeros.toList()
        val grupo = Registro.grupo
        val seguro = lista(s) && sana(Registro.parametro("HP"),Registro.parametro("HP máximo")) &&
            grupo?.soyLider == true && grupo.miembros.size == cs.size+1 &&
            cs.all { c -> grupo.miembros.any { it.nombre.equals(c.a.nombre,true) && it.online && it.vivo } &&
                sana(c.a.hp,c.a.hpMax) && !c.sesion.muerto && !c.sesion.enMandado }
        if (x != null) {
            val c = cs.firstOrNull { it.a.ranura == x.ranura }
            if (!habilitada || !seguro || c == null || mob != x.mob || lugar != x.origen ||
                ahora-x.inicio >= 360_000 || cs.filter { it !== c }.any { !lista(it.sesion) || lugarConfirmado(it.sesion) != x.origen }) {
                terminarPruebaCanal(s,"no concluyente: cancelada por seguridad, cambio de objetivo, grupo o tiempo"); return
            }
            if (x.fase == 0) {
                if (lista(c.sesion) && lugarConfirmado(c.sesion) == x.destino && c.a.botLigado == true) {
                    x.fase = 1; x.desde = ahora
                } else if (ahora-x.desde >= 60_000) { terminarPruebaCanal(s,"no concluyente: canal alterno no confirmado"); return }
            } else {
                if (!lista(c.sesion) || lugarConfirmado(c.sesion) != x.destino ||
                    c.a.config?.let { EditarConfig.evitadosDe(it).toSet() == m!!.ignorar.toSet() } != true) {
                    terminarPruebaCanal(s,"no concluyente: participante dejó el canal o cambió filtros"); return
                }
                if (x.fase == 1 && ahora-x.desde >= 60_000) {
                    if (x.bajas == 0) { terminarPruebaCanal(s,"no concluyente: no hubo bajas propias en el canal alterno"); return }
                    x.fase = 2; x.desde = ahora; c.sesion.apagarBot()
                } else if (x.fase == 2) {
                    if (c.a.botLigado == false && ahora-x.desde >= 30_000) {
                        x.fase = 3; x.desde = ahora; c.sesion.pedirPase()
                    } else if (ahora-x.desde >= 60_000) { terminarPruebaCanal(s,"no concluyente: pausa de ataque no confirmada"); return }
                } else if (x.fase == 3) {
                    if (c.a.botLigado != false) { terminarPruebaCanal(s,"no concluyente: el participante volvió a atacar"); return }
                    val r = x.credito.resultado(ahora)
                    if (r != null) { terminarPruebaCanal(s,r); return }
                    if (ahora-x.desde >= 180_000) { terminarPruebaCanal(s,"no concluyente: ${x.credito.texto()}"); return }
                }
            }
            Registro.paseCanalDiagnostico = "${x.nombre}: ${x.origen} → ${x.destino} · " +
                listOf("viajando","cazando solo","pausa de ataque","observando crédito remoto")[x.fase] +
                " · ${x.bajas} bajas en destino · +${x.avanceCaza} crédito observado al cazar · ${x.credito.texto()}"
            return
        }
        if (!habilitada) { canalPedidoPrueba = 0L; return }
        if (!seguro || lugar == null || m == null || mob == null || roidle.nucleo.Lugar.base(lugar) != m.mapa ||
            cs.size < 2 || cs.any { !lista(it.sesion) || lugarConfirmado(it.sesion) != lugar } ||
            Registro.bot?.ligado != true || cs.any { it.a.botLigado != true }) {
            val motivos = ArrayList<String>()
            if (!seguro) motivos += "salud/grupo: " + (listOf(nombrePrincipal to (Registro.parametro("HP") to Registro.parametro("HP máximo"))) +
                cs.map { it.a.nombre to (it.a.hp to it.a.hpMax) }).joinToString { (n,h) -> "$n ${h.first ?: "?"}/${h.second ?: "?"}" }
            if (lugar == null) motivos += "canal del líder sin confirmar"
            if (m != null && lugar != null && roidle.nucleo.Lugar.base(lugar) != m.mapa) motivos += "líder fuera del mapa objetivo"
            cs.forEach { c -> if (!lista(c.sesion) || lugarConfirmado(c.sesion) != lugar || c.a.botLigado != true)
                motivos += "${c.a.nombre}: canal ${lugarConfirmado(c.sesion) ?: "?"}, bot ${c.a.botLigado}, ${c.a.paso.texto}" }
            if (Registro.bot?.ligado != true) motivos += "bot del líder no confirmado"
            Registro.paseCanalDiagnostico = "esperando: " + motivos.joinToString("; "); return
        }
        val candidato = cs.filter { c -> !c.a.esApoyoPuro() && c.a.rol != null &&
            c.a.config?.let { EditarConfig.evitadosDe(it).toSet() == m.ignorar.toSet() && it.optBoolean("cacar",false) } == true &&
            (c.a.pase?.misiones?.filter { it.mobId == mob && it.paga && it.pendiente }?.sumOf { it.faltan } ?: 0) >= 30 &&
            c.a.rendimiento(Registro.datos)?.riesgo?.orden?.let { it < roidle.nucleo.Riesgo.POCIONES.orden } == true
        }.maxByOrNull { it.a.hpMax ?: 0L }
        if (candidato == null) { Registro.paseCanalDiagnostico = "esperando atacante con misión suficiente y mapa seguro sin apoyo"; return }
        if (canalPedidoPrueba == 0L) { canalPedidoPrueba = ahora; s.pedirCanalesPase(); Registro.paseCanalDiagnostico = "consultando canales del mapa"; return }
        val canales = s.canalesPase?.takeIf { it.first == m.mapa }?.second
        if (canales == null) {
            if (ahora-canalPedidoPrueba >= 15_000) terminarPruebaCanal(s,"no concluyente: el servidor no confirmó canales")
            return
        }
        val alterno = roidle.nucleo.Canales.elegir(canales.filter { it.n != roidle.nucleo.Lugar.canal(lugar) }, masGente = false)
        if (alterno == null) { terminarPruebaCanal(s,"no hay otro canal disponible"); return }
        val destino = "${m.mapa}@c${alterno.n}"
        pruebaCanal = EnsayoCanal(candidato.a.ranura,candidato.a.nombre,mob,lugar,destino,0,ahora,ahora,roidle.nucleo.PruebaCreditoCanal(mob))
        s.pruebaCanalPase = true; candidato.sesion.pruebaCanalPase = true
        limpiarFormacionPase()
        candidato.sesion.viajarYCazar(destino,candidato.a.config)
        Registro.anotar("Pase canal: ensayo voluntario con ${candidato.a.nombre} en $destino")
    }

    private var verificadorPase: roidle.nucleo.VerificadorDelPase? = null
    private var verificadorUltimoTic = 0L
    private var verificadorAvisos = emptyMap<String,String>()

    private fun verificarContextoPase(s: Sesion): roidle.nucleo.VerificadorDelPase? {
        // Con una carta del álbum de objetivo no hay misión que verificar, ni con las piezas de «Farmear el equipo» (v1.355): lo que matan no cuenta
        // para el pase, y el informe decía «baja ajena al objetivo» de cada uno.
        val mob = Registro.objetivoDelPase()
        val lugar = s.mapaConCanal
        if (!Preferencias.paseActivo(this) || !paseEnCurso || mob == null || Registro.piloto.activo ||
            s.paso != Paso.CAZANDO || s.muerto || s.enMandado || s.viajando ||
            roidle.nucleo.Lugar.base(lugar) != paseMapa?.mapa) return null
        val anterior = verificadorPase
        if (anterior != null && anterior.mob == mob && anterior.lugar == lugar) return anterior
        verificadorAvisos = emptyMap()
        return roidle.nucleo.VerificadorDelPase(mob,lugar,roidle.caza.Plataforma.ahora()).also { verificadorPase = it }
    }
    private fun verificarEventoPase(nombre: String, ss: Sesion, e: Evento) {
        eventoManualPase(ss,e)
        eventoPruebaCanal(nombre,ss,e)
        val s = sesion ?: return
        val v = verificarContextoPase(s) ?: return
        if (ss.paso != Paso.CAZANDO || ss.enMandado || ss.muerto || ss.viajando) return
        val ahora = roidle.caza.Plataforma.ahora()
        when (e) {
            is Evento.Abate -> if (!e.compartido && (e.mobId == v.mob.toLong() || (e.mobId in 1..Int.MAX_VALUE.toLong() && Registro.datos.monstruos.containsKey(e.mobId.toInt())))) v.abate(nombre,ss.mapaConCanal,e.mobId,ahora)
            is Evento.Pase -> v.pase(nombre,ss.mapaConCanal,e.estado,ahora)
            else -> Unit
        }
    }
    private fun revisarVerificacionPase(s: Sesion) {
        val ahora = roidle.caza.Plataforma.ahora()
        if (ahora-verificadorUltimoTic < 5_000) return
        verificadorUltimoTic = ahora
        val v = verificarContextoPase(s)
        if (v == null) {
            verificadorPase = null; verificadorAvisos = emptyMap(); Registro.paseVerificacion = ""
            return
        }
        val filtro = paseMapa?.ignorar?.toSet() ?: return
        val avisos = LinkedHashMap<String,String>()
        val lineas = ArrayList<String>()
        fun cuenta(nombre: String, ss: Sesion, config: org.json.JSONObject?, ligado: Boolean?, apoyo: Boolean) {
            if (nombre.isBlank()) return
            val mismo = ss.mapaConCanal == v.lugar && ss.paso == Paso.CAZANDO && !ss.muerto && !ss.enMandado && !ss.viajando
            // Con la config todavía sin confirmar (recién llegado, recién guardada) no se juzga el filtro: salía «filtros incorrectos»
            // justo después de guardarla (v1.185).
            val filtros = if (ss.configuracionPendiente || ahora - v.desde < 30_000) null
                else config?.let { EditarConfig.evitadosDe(it).toSet() == filtro && v.mob !in filtro }
            val r = v.informe(nombre,ahora,mismo,filtros,ligado,apoyo)
            val otro = r.otraEspecie?.let { id -> Registro.datos.monstruos[id.toInt()]?.nombre ?: "#$id" }
            val c = companeros.firstOrNull { it.sesion === ss }
            val medida = if (ss === s) Registro.resumenObservado() else c?.a?.resumenObservado()
            val botEstado = if (ss === s) Registro.bot else c?.a?.bot
            val total = if (ss === s) Registro.abatesSesion else c?.a?.abatesSesion
            val xy = ss.posicionPase?.let { "${it.first},${it.second}" } ?: "?"
            lineas += "$nombre: ${r.estadoCaza}; objetivo ${r.correctos}, otros ${r.otros}" +
                "; canal ${lugarConfirmado(ss) ?: "sin confirmar"}, xy $xy, bot ${botEstado?.frase() ?: "?"}, monstruos en general ${total ?: "?"}, impactos propios ${medida?.positivos ?: "?"}, ${ss.evidenciaAbates}" +
                (otro?.let { " (último: $it)" } ?: "") + "; ${r.estadoCredito}, +${r.avance} crédito observado, faltan ${r.pendientes ?: "?"}"
            val problema = listOf(r.estadoCaza,r.estadoCredito).filter {
                it in setOf("filtros incorrectos","baja ajena al objetivo detectada","sin avance reciente","sin bajas propias recientes")
            }.joinToString("; ")
            if (problema.isNotBlank()) {
                avisos[nombre] = problema
                if (verificadorAvisos[nombre] != problema) Registro.anotar("Pase verificación [$nombre]: $problema")
            }
        }
        cuenta(nombrePrincipal,s,Registro.config,Registro.bot?.ligado,Registro.config?.optJSONObject("postura")?.optString("tipo") == "ranged-buff")
        companeros.forEach { c -> cuenta(c.a.nombre,c.sesion,c.a.config,c.a.botLigado,c.a.esApoyoPuro() || c.a.config?.optJSONObject("postura")?.optString("tipo") == "ranged-buff") }
        verificadorAvisos = avisos
        val objetivo = Registro.datos.monstruos[v.mob]?.nombre ?: "#${v.mob}"
        Registro.paseVerificacion = "$objetivo (#${v.mob}) · ${v.lugar} · desde hace ${(ahora-v.desde)/1000}s\n" + lineas.joinToString("\n")
    }

    private var formacionPaseTexto = ""
    private var formacionClave = ""
    private var formacionFase = 0 // 0 = medir juntos; 1 = ensayo; 2 = mantener; 3 = volver al grupo
    private var formacionDesde = 0L
    private var formacionUltimoTic = 0L
    private var formacionUltimoMovimiento = 0L
    private var formacionSeparadas = 0
    private var formacionMuestras = 0
    private var formacionInicio = emptyMap<roidle.nucleo.FormacionDelPase.Contador,Int>()
    private var formacionBase = emptyMap<String,Int>()
    private var formacionParejas: roidle.nucleo.FormacionDelPase.Parejas? = null

    private fun limpiarFormacionPase() {
        formacionClave = ""; formacionFase = 0; formacionDesde = 0L; formacionUltimoMovimiento = 0L
        formacionSeparadas = 0; formacionMuestras = 0; formacionInicio = emptyMap()
        formacionBase = emptyMap(); formacionParejas = null; formacionPaseTexto = ""
        Registro.paseFormacionDiagnostico = ""
    }
    private fun cancelarFormacionPase(motivo: String) {
        if (formacionFase == 3) return
        formacionFase = 3
        formacionDesde = System.currentTimeMillis()
        formacionPaseTexto = "grupo normal: $motivo"
        Registro.paseFormacionDiagnostico = formacionPaseTexto
        Registro.anotar("Pase 2+2: $motivo; se retoman las preferencias normales del grupo.")
    }

    /** Conserva líder, grupo, mapa, canal y objetivo. No cambia filtros ni envía comandos de zona desconocidos. */
    /**
     * Los ensayos del pase que separaban al grupo para ver si avanzaba más rápido o si contaban los abates (la formación 2+2, la
     * prueba en otro canal y la cacería independiente) se quitaron: solo lo hacían más lento. Si alguno quedó a medias o con su
     * interruptor encendido de antes, se termina y vuelven todos al grupo.
     */
    private var ensayosQuitados = false
    private fun quitarEnsayosDelPase(s: Sesion) {
        if (pruebaCanal != null) terminarPruebaCanal(s, "los ensayos que separan al grupo se quitaron")
        if (ensayoManual != null) terminarManualPase("los ensayos que separan al grupo se quitaron")
        if (ensayosQuitados) return
        ensayosQuitados = true
        limpiarFormacionPase()
        Preferencias.guardarPruebaCanalPase(this, false); Preferencias.guardarPruebaManualPase(this, false)
    }

    private fun revisarFormacionPase(s: Sesion) {
        val ahora = System.currentTimeMillis()
        if (ahora-formacionUltimoTic < 5_000) return
        formacionUltimoTic = ahora
        if (pruebaCanal != null || ensayoManual != null) return
        val mob = Registro.paseObjetivo
        if (!Preferencias.paseActivo(this) || !paseEnCurso || mob == null || Registro.objetivoDeCarta || Registro.piloto.activo ||
            Registro.grupoMiembro || !Preferencias.grupo(this).activo) {
            limpiarFormacionPase(); return
        }
        val cs = companeros.toList()
        val lugar = s.mapaConCanal
        val mapa = paseMapa?.mapa ?: return
        if (roidle.nucleo.Lugar.base(lugar) != mapa) return
        val clave = "$lugar:$mob:${(listOf(nombrePrincipal)+cs.map { it.a.nombre }).joinToString(",")}"
        if (clave != formacionClave) { limpiarFormacionPase(); formacionClave = clave }
        if (formacionFase == 3) {
            if (ahora-formacionDesde < 180_000) return
            limpiarFormacionPase(); formacionClave = clave
        }
        val filtro = paseMapa?.ignorar?.toSet() ?: return
        val filtrosListos = Registro.config?.let { EditarConfig.evitadosDe(it).toSet() == filtro } == true &&
            cs.all { it.a.config?.let { cfg -> EditarConfig.evitadosDe(cfg).toSet() == filtro } == true }
        if (!filtrosListos) {
            if (formacionFase in 1..2) cancelarFormacionPase("filtros cambiaron")
            else { formacionDesde = 0L; formacionInicio = emptyMap(); Registro.paseFormacionDiagnostico = "esperando filtros confirmados de las cuatro cuentas" }
            return
        }
        val sesiones = listOf(s) + cs.map { it.sesion }
        val grupo = Registro.grupo
        val nombres = listOf(nombrePrincipal) + cs.map { it.a.nombre }
        val saludable = cs.size == 3 && nombres.all { it.isNotBlank() } && grupo?.soyLider == true &&
            cs.all { grupo.apoyoDisponible(it.a.nombre) && it.a.botLigado == true } &&
            Registro.bot?.ligado == true && sesiones.all { it.paso == Paso.CAZANDO && !it.enMandado && !it.muerto && !it.viajando && it.mapaConCanal == lugar } &&
            (Registro.parametro("HP") ?: 0) * 100 >= (Registro.parametro("HP máximo") ?: Long.MAX_VALUE/100) * 75 &&
            cs.all { (it.a.hp ?: 0) * 100 >= (it.a.hpMax ?: Long.MAX_VALUE/100) * 75 }
        if (!saludable) {
            if (formacionFase in 1..2) cancelarFormacionPase("salud, viaje o grupo no confirmado")
            else { formacionDesde = 0; formacionInicio = emptyMap(); Registro.paseFormacionDiagnostico = "esperando cuatro cuentas sanas, mismo grupo, mapa y canal" }
            return
        }
        val roles = Autopiloto.rolesDelPase()
        fun persona(nombre: String, cfg: org.json.JSONObject?, rol: roidle.nucleo.Rol?, apoyo: Boolean): roidle.nucleo.FormacionDelPase.Persona {
            val listo = rol != null && cfg?.optJSONObject("postura")?.optString("tipo") == rol.postura
            return roidle.nucleo.FormacionDelPase.Persona(nombre, listo && !apoyo && rol != roidle.nucleo.Rol.APOYO && cfg?.optBoolean("cacar",false) == true, apoyo)
        }
        val principalRol = roles[nombrePrincipal]?.rol
        val personas = listOf(persona(nombrePrincipal,Registro.config,principalRol,principalRol == roidle.nucleo.Rol.APOYO)) +
            cs.map { c -> persona(c.a.nombre,c.a.config,c.a.rol?.rol,c.a.esApoyoPuro()) }
        val p = roidle.nucleo.FormacionDelPase.parejas(personas) ?: run {
            if (formacionFase in 1..2) cancelarFormacionPase("roles o posturas cambiaron")
            else { formacionDesde = 0L; formacionInicio = emptyMap(); Registro.paseFormacionDiagnostico = "esperando roles/posturas ofensivas: " + personas.joinToString { "${it.nombre}=${if (it.apoyo) "apoyo" else if (it.atacante) "ataque" else "pendiente"}" } }
            return
        }
        if (formacionParejas != null && formacionParejas != p) { cancelarFormacionPase("cambiaron los roles"); return }
        formacionParejas = p
        val estados = (listOf(nombrePrincipal to Registro.pase) + cs.map { it.a.nombre to it.a.pase }).toMap()
        val muestra = roidle.nucleo.FormacionDelPase.muestra(estados,mob) ?: run { Registro.paseFormacionDiagnostico = "esperando contadores del pase"; return }
        val posiciones = sesiones.mapNotNull { x -> x.posicionPase?.let { x.miNombre to it } }.toMap()
        Registro.paseFormacionDiagnostico = "$lugar · fase $formacionFase · A: ${p.a.joinToString(" + ")} · B: ${p.b.joinToString(" + ")} · " +
            nombres.joinToString(" | ") { n -> "$n ${posiciones[n]?.let { "${it.first},${it.second}" } ?: "posición sin confirmar"} · " +
                muestra.filterKeys { it.persona == n }.entries.joinToString(",") { "${it.value}/${it.key.total}" } } +
            " · distancia mínima entre dúos " + (if ((p.a+p.b).all { it in posiciones })
                p.a.minOf { x -> p.b.minOf { y -> roidle.nucleo.FormacionDelPase.distancia(posiciones.getValue(x),posiciones.getValue(y)) } }.toString()
                else "sin confirmar") + " · separados $formacionSeparadas/$formacionMuestras"
        if (formacionDesde == 0L) {
            if (roidle.nucleo.FormacionDelPase.activos(muestra).isEmpty()) return
            formacionDesde = ahora; formacionInicio = muestra; formacionPaseTexto = "midiendo grupo normal"
            return
        }
        if (formacionFase in 1..2) {
            formacionMuestras++
            if (roidle.nucleo.FormacionDelPase.separados(p,posiciones)) formacionSeparadas++
            if (ahora-formacionUltimoMovimiento >= 30_000 && posiciones.keys.containsAll(nombres)) {
                val centro = posiciones.getValue(nombrePrincipal)
                val parejaB = cs.filter { it.a.nombre in p.b }
                val buscando = setOf("procurando","procurando-alvo","sem-alvo-valido")
                // No interrumpir ataques ni curaciones. Solo desplazamientos cortos al buscar objetivo.
                if (parejaB.size == 2 && parejaB.all { it.a.bot?.estado in buscando && it.a.rol?.rol != roidle.nucleo.Rol.APOYO } &&
                    parejaB.all { roidle.nucleo.FormacionDelPase.distancia(posiciones.getValue(it.a.nombre),centro) <= 3 }) {
                    val lados = listOf(1 to 0,-1 to 0,0 to 1,0 to -1)
                    for ((dx,dy) in lados) {
                        val d1 = (centro.first+dx*5) to (centro.second+dy*5)
                        val d2 = (d1.first-dy) to (d1.second+dx)
                        if (parejaB[0].sesion.puedeMoverPase(lugar,d1) && parejaB[1].sesion.puedeMoverPase(lugar,d2)) {
                            formacionUltimoMovimiento = ahora
                            parejaB[0].sesion.moverPase(lugar,d1); parejaB[1].sesion.moverPase(lugar,d2)
                            break
                        }
                    }
                }
            }
        }
        // El servidor entrega el pase aproximadamente cada minuto: ventanas de dos minutos.
        if (ahora-formacionDesde < 120_000) return
        val activas = roidle.nucleo.FormacionDelPase.activos(formacionInicio)
        val avance = roidle.nucleo.FormacionDelPase.avance(formacionInicio,muestra,activas)
        if (avance == null || avance.values.sum() == 0 || activas.any { muestra.getValue(it) >= it.total }) {
            cancelarFormacionPase("muestra sin progreso comparable o misión terminada"); return
        }
        if (formacionFase == 0) {
            if (avance.size < 2 || avance.values.any { it == 0 }) { cancelarFormacionPase("sin progreso compartido comprobable"); return }
            formacionBase = avance; formacionFase = 1
            formacionPaseTexto = "ensayo 2+2"
            Registro.anotar("Pase 2+2: ensayo en $lugar: ${p.a.joinToString(" + ")} / ${p.b.joinToString(" + ")}; base $avance.")
        } else {
            if (formacionMuestras < 4 || formacionSeparadas * 2 < formacionMuestras ||
                !roidle.nucleo.FormacionDelPase.mejora(formacionBase,avance)) {
                cancelarFormacionPase("separación o mejora de progreso no comprobada"); return
            }
            formacionFase = 2; formacionPaseTexto = "2+2 validado por progreso"
            Registro.anotar("Pase 2+2: progreso comparado $avance frente a $formacionBase; mantengo ensayo.")
        }
        formacionInicio = muestra; formacionDesde = ahora; formacionMuestras = 0; formacionSeparadas = 0
    }

    /** Intentos de dejar la config del pase en la principal, por mapa, monstruo y lo que se pide. */
    private val paseConfigIntentos = HashMap<String, Int>()
    /** El monstruo del pase que se caza, cuánto faltaba y cuánto tiempo lleva en su mapa sin que baje (y la última revisión ahí). */
    private var paseAvanceMob = -1
    private var paseAvanceFaltan = Int.MAX_VALUE
    private var paseSinAvanceMs = 0L
    private var paseUltimoTic = 0L
    /**
     * Monstruos del pase que se dejan un rato porque cazarlos cuesta demasiada EXP (v1.192): el pase da su propia XP, pero si en su mapa el
     * grupo gana menos de [PASE_EXP_MINIMA] de lo que ganaría en el mejor mapa del autopiloto, se deja 1 h y sigue con otra misión.
     */
    private val paseCaros = HashMap<Int, Long>()
    private var paseCostoRevisado = 0L
    private fun paseApartados(): Set<Int> { val ahora = System.currentTimeMillis(); paseCaros.values.removeAll { it <= ahora }; return paseDescartados.keys + paseCaros.keys }

    private fun paseOrden(clave: String, espera: Long, f: () -> Unit) {
        val ahora = System.currentTimeMillis()
        if (clave != paseUltimaOrden || ahora - paseUltimaOrdenEn > espera) { paseUltimaOrden = clave; paseUltimaOrdenEn = ahora; f() }
    }

    /**
     * Cambió un interruptor de lo suyo (el pase, las cartas o el equipo): quien juega por su cuenta (v1.274) vuelve a elegir qué cazar
     * enseguida (lo que ya no está encendido lo deja en la vuelta siguiente: [cazarSuObjetivo]).
     */
    private fun reelegirLoSuyo() { companeros.forEach { if (it.a.independiente) { it.objetivoEn = 0L; it.objetivoMotivoAnotado = "" } } }

    /**
     * La principal si se juega en la app (null = a mano, el líder en el navegador o sin conectar): los interruptores de lo que hace solo
     * llegan igual a los acompañantes (v1.278); lo de ella, solo con ella.
     */
    private fun principalEnLaApp(): Sesion? = sesion?.takeIf { ranurasExternas == null }

    /**
     * Si [nombre] hace solo [parte] (v1.281, Angel: «Aunque la principal esté en la app, necesito poder seleccionar entre cada uno que haga
     * automáticamente»): el interruptor de Ajustes encendido y el suyo, en su ficha, también ([Preferencias.haceSolo]).
     */
    private fun haceSolo(parte: String, nombre: String): Boolean = Preferencias.haceSolo(this, parte, nombre)

    /** Si alguien del grupo de la principal (ella o los que cazan con ella) hace [parte] (v1.281): si nadie, el grupo no sale por eso. */
    private fun alguienDelGrupo(parte: String): Boolean =
        haceSolo(parte, laPrincipal()) || (Preferencias.grupo(this).activo && companeros.any { conElGrupo(it) && haceSolo(parte, it.a.nombre) })

    /** El nombre de la principal (el de su ficha; si todavía no llegó, el de su cuenta). */
    private fun laPrincipal(): String = nombrePrincipal.ifBlank { Registro.nombrePersonaje }

    /** [loDeCadaUnoEnSuSesion] en todas las sesiones, ya (al cambiar un interruptor). */
    private fun loDeCadaUnoEnTodas() {
        sesion?.let { loDeCadaUnoEnSuSesion(it, Registro.nombrePersonaje) }
        companeros.forEach { loDeCadaUnoEnSuSesion(it.sesion, it.a.nombre) }
    }

    /**
     * Lo que hace solo [nombre] en su sesión (v1.281): registrar las cartas del álbum, gastar los puntos del Codex, subirse al Peco Peco y
     * pedir el pase seguido, con el interruptor de Ajustes y el suyo. Cada segundo, así lo que cambias en su ficha llega enseguida (también al
     * conectar: su nombre llega después de crear la sesión).
     */
    private fun loDeCadaUnoEnSuSesion(s: Sesion, nombre: String) {
        s.albumAutomatico = haceSolo("album", nombre)
        s.codexAutomatico = haceSolo("codex", nombre)
        s.montarSolo = haceSolo("montura", nombre)
        val pase = haceSolo("pase", nombre)
        if (pase != s.quierePase) { s.quierePase = pase; if (pase) s.pedirPase() }
    }

    /**
     * Desde la ficha de [nombre] (v1.281): [parte] encendida ([hacer]) o apagada solo para él. Lo de su sesión (álbum, Codex, Peco Peco, pedir
     * el pase) cambia ya; el pase, las cartas y el farmeo del equipo se vuelven a elegir con lo de cada uno; sus misiones solas salen de su
     * piloto (o, encendidas, olvida lo que le habías quitado); la Cocina se revisa. Lo demás (equipo, plazas, almacén), en la vuelta siguiente.
     */
    private fun aplicarDeCadaUno(nombre: String, parte: String, hacer: Boolean) {
        loDeCadaUnoEnTodas()
        val s = principalEnLaApp()
        when (parte) {
            "pase", "cartas", "farmeo" -> {
                if (parte == "cartas") revisarCartasDeBuild()
                reelegirLoSuyo()
                when (parte) {
                    "cartas" -> { cartaActual = null; cartaEvaluadaEn = 0L; cartaMotivo = "" }
                    "farmeo" -> { farmeoEvaluadoEn = 0L; farmeoMapasDescartados.olvidar() }
                    else -> { paseMapaDe = null; paseDescartados.clear() }
                }
                companeros.forEach { it.configurarPronto = true }
                s?.let { pasear(it) }
            }
            "misiones" -> aplicarPlanDeMisiones(hacer, nombre)
            "culinaria" -> revisarCulinaria()
            "velocidad" -> revisarVelocidad()
            "equipo" -> revisarCartasDeArma()
        }
        Registro.anotar("$nombre: «${roidle.nucleo.LoQueHaceCadaUno.texto(parte)}» ${if (hacer) "encendido" else "apagado"} en su ficha" +
            (if (hacer && !Preferencias.general(this, parte)) " (en Ajustes sigue apagado: no lo hace nadie)" else "") + ".")
        Registro.avisarPantalla()
    }

    /** Encender o apagar el farmeo de cartas (desde la pantalla): se vuelve a elegir la carta y el piloto se mueve ya. */
    private fun aplicarCartas(s: Sesion?) {
        cartaActual = null; cartaEvaluadaEn = 0L; cartaMotivo = ""
        revisarCartasDeBuild()
        reelegirLoSuyo()
        if (Preferencias.farmearCartas(this)) Registro.anotar("Cartas: farmeo con el grupo, primero las de la build que le elegiste a cada personaje (para su " +
            "equipo) y después las comunes que le faltan al Álbum de alguno, aparte de las misiones: cuando ni el pase ni el piloto de misiones tienen nada que cazar.")
        else { paseMob = null; paseMapa = null; paseMapaDe = null; if (!Preferencias.paseActivo(this) && s != null) terminarPase(s, null) }
        companeros.forEach { it.configurarPronto = true }
        s?.let { pasear(it) }
        Registro.avisarPantalla()
    }

    /**
     * Cambió cómo caza el grupo (v1.375, desde la pantalla: en grupo o «Farmear por mi cuenta»): lo que se caza ahora (la caza de siempre, una
     * pieza, una carta, el pase, una misión) se calcula otra vez con lo elegido.
     */
    private fun aplicarComoCazan(s: Sesion?) {
        val si = Preferencias.porSuCuenta(this)
        paseZonasDe = ""; misionZonasDe = ""; cazaZonasDe = ""; cazaZonasMiradas = 0L; juntosPorDicho = ""
        farmeoEvaluadoEn = 0L
        // El mapa de una carta y el del pase tampoco son los mismos de una forma y de la otra (v1.378): se eligen otra vez.
        paseMapaDe = null; cartaEvaluadaEn = 0L
        reelegirLoSuyo()
        Registro.anotar(if (si) "Grupo: «Farmear por mi cuenta» — en el mapa del grupo cada uno caza su zona, siempre, en todo lo que caza el grupo: por la " +
            "EXP y el zeny (el mapa que elige el autopiloto), buscando piezas, cartas, en el Pase de Batalla y en las misiones. Quien lleva el grupo " +
            "no se separa y quien solo apoya va con él."
            else "Grupo: en grupo — todos cazan juntos, con quien lleva el grupo («Seguir al líder»).")
        // Lo que ya no vale se suelta ya (si no, en la vuelta siguiente del reloj).
        marcarZonasDelPase()
        companeros.forEach { it.configurarPronto = true }
        s?.let { pasear(it); if (Registro.piloto.activo) pilotear(it); zonasDeLaCaza() }
        if (!Preferencias.farmearEquipo(this)) vistaPreviaEquipo() else FarmeoDeEquipo.vistaPreviaEn = 0L
        // El mapa de la caza de siempre no es el mismo de una forma y de la otra: se elige ya con lo de ahora, sin esperar lo que le faltaba a este.
        Autopiloto.cambioComoCazan()
        recalcularYa()
        Registro.avisarPantalla()
    }

    /** Encender o apagar el piloto del pase (desde la pantalla): todas las sesiones piden (o dejan de pedir) su pase. */
    private fun aplicarPase(s: Sesion?) {
        val si = Preferencias.paseActivo(this)
        reelegirLoSuyo()
        // Cada uno con el suyo (v1.281): el que tiene el pase apagado en su ficha no lo pide seguido.
        s?.let { loDeCadaUnoEnSuSesion(it, Registro.nombrePersonaje); if (it.quierePase) it.pedirPase() }
        companeros.forEach { c -> loDeCadaUnoEnSuSesion(c.sesion, c.a.nombre); if (c.sesion.quierePase) c.sesion.pedirPase() }
        companeros.forEach { it.configurarPronto = true }
        paseDescartados.clear()
        // Las zonas (v1.371) se calculan otra vez con lo elegido ahora.
        paseZonasDe = ""
        if (si) { if (!Registro.objetivoDeCarta) Registro.paseTexto = "Pidiendo las misiones del pase…"; Registro.anotar("Pase: hago las misiones de cazar del pase de batalla con el grupo" +
            (if (Preferencias.porSuCuenta(this)) ", cada uno en su zona (la baja de uno le cuenta a todos los que están en el mismo mapa y canal)." else ".")) }
        // Con el farmeo de cartas cazando su carta, apagar el pase no lo interrumpe; si cazaba una misión del pase, las cartas siguen ya.
        else if (s != null && !(Preferencias.farmearCartas(this) && Registro.objetivoDeCarta && Registro.paseObjetivo != null)) { terminarPase(s, null); if (Preferencias.farmearCartas(this)) pasear(s) }
        Registro.avisarPantalla()
    }

    /**
     * El piloto del pase: junta las misiones de matar de la principal y de los acompañantes que cazan con ella, elige
     * un monstruo (el que más personajes necesitan; se sigue con él hasta que nadie lo necesite), lleva al grupo al mapa
     * donde más rápido lo matan sin riesgo y el bot caza solo a ese (los acompañantes copian los ignorados de la principal).
     * También el farmeo del equipo y el de cartas, en este orden (v1.277): el equipo, el pase y, aparte de las
     * misiones, las cartas (cuando ni el pase ni el piloto de misiones tienen nada que cazar).
     */
    private fun pasear(s: Sesion) {
        // Cada uno con lo suyo (v1.281): si nadie del grupo lo hace (apagado en su ficha), el grupo no sale por eso.
        // Con los dos teléfonos juntos (v1.385), también lo que piden las del otro: el grupo sale por lo de las cuatro, sin turnos.
        val conPase = haceElPase()
        // Farmear cartas (v1.179): con este mismo piloto. Hasta la v1.276, antes que el pase (había evento y caían más rápido); desde la v1.277 van
        // aparte de las misiones: después del pase y de lo que caza el piloto de misiones (también lo de relleno).
        val conCartas = farmeaCartas()
        // Farmear el equipo (v1.223): sus salidas, antes que el pase y las cartas.
        val conEquipo = farmeaEquipo()
        if (!conEquipo && FarmeoDeEquipo.salida != null) terminarSalida(s, when {
            Preferencias.farmearEquipo(this) -> "nadie del grupo farmea su equipo (apagado en su ficha)."
            ConOtroTelefono.enDos -> "aquí está apagado «Farmear el equipo» y ninguna cuenta del otro teléfono busca piezas ahora."
            else -> "apagaste «Farmear el equipo»."
        })
        // Con el objetivo del pase todavía puesto (de antes de reiniciar el servicio) también se termina: si no, el autopiloto
        // y el equipo seguían frenados «por el pase» sin pase.
        if (!conPase && !conCartas && !conEquipo) { if (paseEnCurso || evitadosAntesDelPase() != null || Registro.paseObjetivo != null) terminarPase(s, null) else Registro.objetivoDeCarta = false; return }
        // Hasta que el líder llega al mapa de la salida (o si sale de él más de 3 min: la Torre, una praça), todos lo siguen.
        marcarEnElMapa(s)
        marcarZonasDelPase()
        if (Registro.paso != Paso.CAZANDO || s.enMandado || s.viajando || s.muerto) return
        if (Registro.grupoMiembro) {
            // Con el grupo en dos teléfonos (v1.385) esto va por turnos: sigue cuando el grupo lo lleve este.
            val turno = ConOtroTelefono.espera
            if (FarmeoDeEquipo.salida != null) terminarSalida(s, turno?.replaceFirstChar { it.lowercase() } ?: "estás en el grupo de otro líder.")
            else if (turno != null && conEquipo) FarmeoDeEquipo.texto = turno
            // En el grupo de otro líder el pase no manda: se deja (devuelve tus ignorados y suelta al autopiloto).
            if (paseEnCurso || Registro.paseObjetivo != null) terminarPase(s, null)
            if (turno == null) Registro.paseTexto = "Estás en el grupo de otro líder: él decide el mapa."
            else { Registro.objetivoDeCarta = conCartas && !conPase; Registro.paseTexto = if (conPase || conCartas) turno else "" }
            return
        }
        // Lo de relleno del piloto (v1.276: la Jornada, los contratos repetidos) no lo frena: le cede el mapa ([cedeRellenoA]).
        if (Registro.piloto.ocupado) { Registro.paseTexto = "Espero a que termine el piloto de misiones."; return }
        val d = Registro.datos
        // Los que están con el grupo: un salto de servidor de mapa de unos segundos no los saca (antes cambiaba el nivel mínimo, se
        // borraban los descartes y el grupo podía ir a un mapa donde ese acompañante no entra).
        val comps = if (Preferencias.grupo(this).activo) companeros.filter { conElGrupo(it) } else emptyList()
        val yo = Registro.luchador() ?: return
        // El mapa tiene que abrir para todos los que van a cazar con el grupo, también el que ahora está aparte (su praça, otro mapa): al
        // volver tiene que poder entrar. Antes solo contaban los que estaban con el grupo y el de menor nivel podía quedarse afuera.
        val nivelMin = Autopiloto.nivelDeAcceso(yo.nivel)
        // Al subir de nivel se abren mapas: lo descartado se vuelve a probar. Solo al subir: al bajar (entra uno de menor nivel) lo
        // descartado sigue descartado (antes se borraba también, y un monstruo dejado por 2 muertes se volvía a probar).
        if (nivelMin > paseNivelDescartes) paseDescartados.clear()
        paseNivelDescartes = nivelMin
        // La salida a farmear el equipo, primero; mientras dura (sin límite de tiempo desde la v1.352), el pase y las cartas esperan.
        if (conEquipo && farmearEquipo(s, comps, yo, nivelMin)) return
        if (!conPase && !conCartas) { if (paseEnCurso || Registro.paseObjetivo != null || evitadosAntesDelPase() != null) terminarPase(s, null); return }
        // El pase antes que las cartas (v1.277, Angel: «Las cartas deben ser aparte, no en misiones»): son misiones. Hasta la v1.276 iban las
        // cartas primero y, como casi siempre falta alguna, con las dos encendidas el pase no tenía turno.
        val sinPase = if (conPase) (cazarElPase(s, comps, yo, nivelMin) ?: return) else null
        // El estado del pase llega unos segundos después de entrar: hasta entonces se espera (si no, el grupo iba al mapa de una carta y enseguida
        // al del pase). Si en 2 min no llega, las cartas no lo esperan más.
        if (sinPase == PIDIENDO_PASE && (!conCartas || System.currentTimeMillis() - Registro.conectadoDesde < 2 * 60_000L)) {
            if (Registro.paseTexto != PIDIENDO_PASE) { Registro.paseTexto = PIDIENDO_PASE; Registro.avisarPantalla() }
            return
        }
        if (conCartas) {
            // Lo del pase se terminó (no queda misión que cazar): se suelta primero, así el piloto de misiones ve si tiene algo que cazar.
            if (sinPase != null && sinPase != PIDIENDO_PASE && paseEnCurso && !Registro.objetivoDeCarta) terminarPase(s, sinPase)
            // Las cartas, aparte de las misiones (v1.277): solo cuando el piloto de misiones no caza nada, tampoco lo de relleno (la Jornada, los
            // contratos que se repiten). Hasta la v1.276 lo de relleno les cedía el mapa y, como casi siempre falta una carta, no avanzaba.
            if (Registro.piloto.activo) { cartasEsperanAlPiloto(s); return }
            cartasEsperando = false
            // Las de la build de cada uno se calculan aparte, segundos después de entrar (v1.384): hasta entonces no se elige (si no, el grupo iba por una
            // del Álbum y enseguida por otra). Lo que ya se caza, sigue.
            if (esperaSusCartas(comps)) {
                if (Registro.paseObjetivo == null && Registro.paseTexto != MIRANDO_CARTAS) { Registro.objetivoDeCarta = true; Registro.paseTexto = MIRANDO_CARTAS; Registro.avisarPantalla() }
                return
            }
            // La carta que toca, cazando solo a su monstruo: primero las de sus builds, para su equipo; después, las comunes del Álbum.
            elegirCarta(comps, yo, nivelMin)?.let { (o, m) ->
                val nombreCarta = d.objeto(o.carta)?.nombre ?: "carta ${o.carta}"
                val nombreMob = d.monstruos[o.mobId]?.nombre ?: "monstruo ${o.mobId}"
                val mapaNombreC = d.mapas[m.mapa]?.nombre ?: m.mapa
                // El mapa y el monstruo como los del pase: los acompañantes toman su filtro y una muerte repetida lo descarta.
                if (paseMob != o.mobId) { paseMob = o.mobId; paseMapaDe = null }
                paseMapa = m
                // Cada uno en su zona (v1.375, si elegiste «Farmear por mi cuenta»): más monstruos por hora, más cartas.
                val zonas = zonasDelPase(o.mobId, m, comps, yo, comps.map { it.a.ranura }.sorted().joinToString(",") + ConOtroTelefono.quienes, FarmeoDeEquipo.CARTAS)
                cazarObjetivo(s, comps, o.mobId, m, "Cartas",
                    "$nombreCarta de $nombreMob en $mapaNombreC · ${roidle.nucleo.PilotoDeCartas.laNecesitan(o, d)}" +
                        (zonas?.let { " · cada uno en su zona: ${it.farmean.joinToString(", ")}" } ?: ""),
                    o.quienes.toSet(), "por su carta $nombreCarta; ${roidle.nucleo.PilotoDeCartas.laNecesitan(o, d)}")
                marcarZonasDelPase()
                return
            }
        }
        // Nada que cazar: ni misión del pase ni carta (con las cartas encendidas, su porqué; el del pase quedó en el registro al terminarlo).
        val aviso = if (conCartas) cartaMotivo.ifBlank { "Sin carta que farmear." } else sinPase ?: return
        val etiqueta = if (conCartas) "Cartas" else "Pase"
        if (paseEnCurso || Registro.paseObjetivo != null || evitadosAntesDelPase() != null) terminarPase(s, aviso, etiqueta)
        else if (Registro.paseTexto != aviso) { Registro.objetivoDeCarta = conCartas; Registro.paseTexto = aviso; Registro.avisarPantalla() }
    }

    /** Con las cartas esperando al piloto de misiones (v1.277): una línea en el registro al empezar a esperar, no en cada vuelta. */
    private var cartasEsperando = false

    /**
     * Las cartas esperan al piloto de misiones (v1.277, Angel: «Las cartas deben ser aparte, no en misiones»): caza lo de relleno (la Jornada,
     * un contrato que se repite). Si cazaban una carta, la sueltan y el piloto se queda con el mapa y con lo que ignorabas; siguen cuando no
     * tenga nada que cazar.
     */
    private fun cartasEsperanAlPiloto(s: Sesion) {
        val cazaba = paseEnCurso && Registro.objetivoDeCarta
        val carta = cartaActual?.first?.let { Registro.datos.objeto(it.carta)?.nombre }
        if (cazaba) terminarPase(s, null)
        if (!cartasEsperando || cazaba) {
            cartasEsperando = true
            Registro.anotar("Cartas: " + (if (cazaba && carta != null) "dejo $carta por ahora" else "espero") + ": las misiones van antes (el piloto " +
                "de misiones caza la Jornada o un contrato que se repite); sigo cuando no tenga nada que cazar.")
        }
        val aviso = "Las misiones van antes: sigo cuando el piloto de misiones no tenga nada que cazar."
        if (Registro.paseTexto != aviso) { Registro.objetivoDeCarta = true; Registro.paseTexto = aviso; Registro.avisarPantalla() }
    }

    /**
     * Las misiones de cazar del Pase de Batalla, en [pasear] (v1.277: antes que las cartas): elige el monstruo que más personajes necesitan y
     * el mapa donde más rápido lo matan sin riesgo, y lo caza. Null si caza (o si dejó un monstruo y elige otro en la vuelta siguiente); si no
     * hay nada del pase que cazar, el porqué ([PIDIENDO_PASE] mientras no llega su estado).
     */
    private fun cazarElPase(s: Sesion, comps: List<Companero>, yo: roidle.nucleo.Luchador, nivelMin: Int): String? {
        val d = Registro.datos
        val porPersonaje = LinkedHashMap<String, roidle.nucleo.EstadoDelPase?>()
        // Solo los que hacen las misiones del pase (v1.281: se apaga para uno en su ficha); los demás cazan con el grupo igual.
        // Cada teléfono con sus interruptores (v1.385): las de aquí, si aquí está encendido; las del otro, las que lo piden.
        if (Preferencias.paseActivo(this)) {
            if (haceSolo("pase", laPrincipal())) porPersonaje[nombrePrincipal.ifBlank { "Tu cuenta" }] = Registro.pase
            comps.forEach { if (haceSolo("pase", it.a.nombre)) porPersonaje[it.a.quien()] = it.a.pase }
        }
        lasDeAlla().forEach { a -> a.compartida?.pase?.let { porPersonaje[a.quien()] = it } }
        if (porPersonaje.isEmpty()) return "Nadie del grupo hace las misiones del pase (apagadas en su ficha)."
        if (porPersonaje.values.all { it == null }) return PIDIENDO_PASE
        var obj = roidle.nucleo.PilotoDelPase.elegir(porPersonaje, paseMob, paseApartados(), d)
        // Quiénes cazan: si uno se va a su praça (de a uno, durante el pase), el mapa se recalcula para los que quedan (sin el tanque
        // puede convenir otro) y al volver, con él.
        val firmaGrupo = comps.map { it.a.ranura }.sorted().joinToString(",") + ConOtroTelefono.quienes
        while (obj != null) {
            if (obj.mobId != paseMob) { paseMob = obj.mobId; paseMapa = null }
            if (paseMapa != null && paseMapaDe == Triple(obj.mobId, nivelMin, firmaGrupo)) break
            val grupo = grupoPara(yo, comps)
            // Sin los agresivos que hacen daño y el grupo vence (v1.271): el bot también los mata para que no se junten.
            val juicios = HashMap<String, roidle.nucleo.Ignorados.Juicio>()
            // Con «Farmear por mi cuenta», el mapa donde mejor les va cada uno en su zona (v1.378).
            val m = roidle.nucleo.PilotoDelPase.mapaPara(obj.mobId, nivelMin, d, Registro.catalogo,
                proteger = { mapa, l -> Autopiloto.juicioIgnorados(mapa, l, anotar = false).also { juicios[mapa] = it }.ignorar.toSet() },
                enZonas = if (grupo != null) enSusZonas(obj.mobId, yo) else null) { mapa, ignorar ->
                if (grupo != null) roidle.nucleo.CazaEnGrupo.rendimiento(mapa, grupo, d, Registro.catalogo, Preferencias.expRepartidaCache, Registro.calibracion, ignorar)?.let { it.abatesHora to it.riesgo }
                else roidle.nucleo.MotorDeCaza.rendimiento(mapa, Registro.enElMapa(yo, mapa, ignorar), d, Registro.catalogo, ignorar, Registro.pocion(), Registro.calibracion, null, Registro.habilidades(), Registro.spMax())?.let { it.abatesHora to it.riesgo }
            }
            if (m != null) {
                juicios[m.mapa]?.let { Autopiloto.anotarIgnorados(null, m.mapa, it) }
                paseMapa = m; paseMapaDe = Triple(obj.mobId, nivelMin, firmaGrupo); break
            }
            val motivo = "${d.monstruos[obj.mobId]?.nombre ?: "monstruo ${obj.mobId}"}: ningún mapa abierto para nivel $nivelMin donde ${if (grupo != null) "el grupo lo cace" else "lo caces"} sin riesgo"
            paseDescartados[obj.mobId] = motivo
            Registro.anotar("Pase: $motivo; sigo con otra misión.")
            paseMob = null; paseMapa = null
            obj = roidle.nucleo.PilotoDelPase.elegir(porPersonaje, null, paseApartados(), d)
        }
        if (obj == null) {
            val faltanOtras = paseDescartados.values.joinToString("; ")
            return "No quedan misiones de cazar del pase que sumen XP" + (if (faltanOtras.isNotEmpty()) " (sin mapa seguro: $faltanOtras)" else "") + "."
        }
        val m = paseMapa ?: return null
        // Sin avance: si cazando en su mapa no baja lo que falta en 20 min (el servidor no lo cuenta, o casi no sale), ese monstruo
        // se deja y sigue con otra misión (o, si no hay, el autopiloto vuelve a elegir mapa). Antes se quedaba ahí para siempre.
        val ahoraP = System.currentTimeMillis()
        // Cualquier cambio en lo que falta cuenta como un punto de partida nuevo: si baja, avanzó; si sube, volvió alguien con lo suyo
        // pendiente (antes solo contaba si bajaba del mínimo visto: al volver un acompañante parecía que no avanzaba y se dejaba).
        if (obj.mobId != paseAvanceMob || obj.faltan != paseAvanceFaltan) { paseAvanceMob = obj.mobId; paseAvanceFaltan = obj.faltan; paseSinAvanceMs = 0L }
        val enSuMapa = Registro.mapaActual == m.mapa
        if (enSuMapa && paseUltimoTic > 0L) paseSinAvanceMs += minOf(ahoraP - paseUltimoTic, 120_000L).coerceAtLeast(0L)
        paseUltimoTic = if (enSuMapa) ahoraP else 0L
        if (paseSinAvanceMs > 20 * 60_000L) {
            val nombreMob = d.monstruos[obj.mobId]?.nombre ?: "monstruo ${obj.mobId}"
            val mapaNombreP = d.mapas[m.mapa]?.nombre ?: m.mapa
            paseDescartados[obj.mobId] = "$nombreMob: 20 min en $mapaNombreP sin que avance la misión"
            Registro.anotar("Pase: 20 min cazando $nombreMob en $mapaNombreP sin que avance la misión; lo dejo y sigo con otra.")
            paseMob = null; paseMapa = null; paseMapaDe = null; paseAvanceMob = -1; paseSinAvanceMs = 0L; paseUltimoTic = 0L
            return null
        }
        // ¿Compensa? (v1.192) Cada 10 min: la EXP por hora del grupo en el mapa del pase contra la del mejor mapa del autopiloto. Solo con el
        // pase (el farmeo de cartas ya elige por cartas por hora).
        val mejorMapa = Autopiloto.decisionMapa?.opciones?.maxByOrNull { it.esperado }?.mapa
        if (mejorMapa != null && mejorMapa != m.mapa && ahoraP - paseCostoRevisado >= 10 * 60_000L) {
            paseCostoRevisado = ahoraP
            val grupoC = grupoPara(yo, comps)
            val evitarFuera = (evitadosAntesDelPase() ?: emptyList()).toSet()
            // El valor de una hora, como lo mide el autopiloto (v1.193; antes solo la EXP): desde la v1.272, la EXP y el zeny a lo que vale en
            // el plan a largo plazo con que se eligió el mapa (sin plan, zeny + EXP × 0,1).
            val epz = Autopiloto.expPorZenyElegido
            fun valor(z: Double, e: Double) = roidle.nucleo.BonoDeExp.valorDelMapa(z, e, 0.0, 0.0, false, epz)
            fun expHora(mapa: String, ignorar: Set<Int>): Double? =
                if (grupoC != null) roidle.nucleo.CazaEnGrupo.rendimiento(mapa, grupoC, d, Registro.catalogo, Preferencias.expRepartidaCache, Registro.calibracion, ignorar)?.let { valor(it.zenyHoraGrupo, it.expHora.values.sum()) }
                else roidle.nucleo.MotorDeCaza.rendimiento(mapa, Registro.enElMapa(yo, mapa, ignorar), d, Registro.catalogo, ignorar, Registro.pocion(), Registro.calibracion, null, Registro.habilidades(), Registro.spMax())?.let { valor(it.zenyHora, it.expHora) }
            val enPase = expHora(m.mapa, m.ignorar.toSet())
            val fuera = expHora(mejorMapa, evitarFuera)
            if (enPase != null && fuera != null && fuera > 0 && enPase < fuera * PASE_EXP_MINIMA) {
                val nombreMob = d.monstruos[obj.mobId]?.nombre ?: "monstruo ${obj.mobId}"
                paseCaros[obj.mobId] = ahoraP + 60 * 60_000L
                val como = epz?.let { "EXP + zeny × ${"%.2f".format(maxOf(it, roidle.nucleo.PlanALargoPlazo.EXP_POR_ZENY_MIN))}, lo que vale el zeny en tu plan" } ?: "zeny + EXP × 0,1"
                Registro.anotar("Pase: cazar $nombreMob rinde %,.0f por hora ($como) y en ${d.mapas[mejorMapa]?.nombre ?: mejorMapa} %,.0f (menos del %d %%): lo dejo 1 h y sigo con otra misión.".format(enPase, fuera, (PASE_EXP_MINIMA * 100).toInt()))
                paseMob = null; paseMapa = null; paseMapaDe = null; paseAvanceMob = -1; paseSinAvanceMs = 0L; paseUltimoTic = 0L
                return null
            }
        }
        val faltanPase = obj.pendientes.joinToString(" · ") { "${it.quien} ${it.mision.progreso}/${it.mision.alvo}" }
        val zonas = zonasDelPase(obj.mobId, m, comps, yo, firmaGrupo)
        cazarObjetivo(s, comps, obj.mobId, m, "Pase", "${d.monstruos[obj.mobId]?.nombre ?: "monstruo ${obj.mobId}"} en ${d.mapas[m.mapa]?.nombre ?: m.mapa} · $faltanPase" +
            (zonas?.let { " · cada uno en su zona: ${it.farmean.joinToString(", ")}" } ?: ""),
            obj.pendientes.map { it.quien }.toSet(), "van: $faltanPase")
        marcarZonasDelPase()
        return null
    }

    /** Para qué misión, mapa y grupo se calcularon las zonas del pase, y cuándo (se vuelven a calcular cada 15 min). */
    private var paseZonasDe = ""
    private var paseZonasEn = 0L
    private var paseZonasFueraDesde = 0L

    /**
     * Cómo cazan a [mob] en un mapa cada uno en su zona (v1.378), para elegir entre los mapas de ese monstruo ([roidle.nucleo.PilotoDelPase.mapaPara]).
     * Null con «En grupo» elegido, o sin los números del grupo: el mapa donde más matan juntos.
     */
    private fun enSusZonas(mob: Int, yo: roidle.nucleo.Luchador): ((roidle.nucleo.PilotoDelPase.Mapa) -> roidle.nucleo.PilotoDelPase.Zonas?)? {
        if (!Preferencias.porSuCuenta(this)) return null
        val (grupo, integrantes) = Autopiloto.grupoParaFarmear(yo, presentes = false) ?: return null
        return { m -> roidle.nucleo.PilotoDelPase.enZonas(mob, m, integrantes, grupo, Registro.datos, Registro.catalogo, Preferencias.expRepartidaCache, Registro.calibracion) }
    }

    /**
     * Las misiones del pase con cada uno en su zona (v1.371, si elegiste «Farmear por mi cuenta» para el grupo;
     * [roidle.nucleo.PilotoDelPase.enZonas]): en el mapa de la misión cazan su zona con «Farmar por conta própria», porque la baja de uno le cuenta a
     * todos los que están en el mismo mapa y canal. Null = van juntos (nadie puede separarse).
     *
     * Desde la v1.375, lo mismo con una carta del Álbum ([de] = [FarmeoDeEquipo.CARTAS]): separados matan más de su monstruo, y con más
     * monstruos por hora caen más cartas (hasta la v1.373 las cartas iban siempre en grupo).
     */
    private fun zonasDelPase(mob: Int, m: roidle.nucleo.PilotoDelPase.Mapa, comps: List<Companero>, yo: roidle.nucleo.Luchador, firmaGrupo: String,
                             de: String = FarmeoDeEquipo.PASE): roidle.nucleo.PilotoDelPase.Zonas? {
        if (!Preferencias.porSuCuenta(this) || comps.isEmpty() && lasDeAlla().isEmpty()) { soltarZonasDelPase(de); return null }
        // Lo de la caza de siempre se suelta: ahora el grupo caza esto.
        if (FarmeoDeEquipo.zonasDelPase?.de == FarmeoDeEquipo.CAZA) soltarZonasDelPase(FarmeoDeEquipo.CAZA)
        val actual = FarmeoDeEquipo.zonasDelPase?.takeIf { it.de == de }
        val clave = "$de|$mob|${m.mapa}|$firmaGrupo|${m.ignorar.hashCode()}"
        val ahora = System.currentTimeMillis()
        if (clave == paseZonasDe && ahora - paseZonasEn < 15 * 60_000L) return actual?.zonas
        val d = Registro.datos
        val antes = actual?.takeIf { it.mob == mob && it.mapa == m.mapa }?.zonas?.farmean
        val cuenta = repartoDe(mob, m.mapa, m.ignorar, comps, yo, m)
        paseZonasDe = clave; paseZonasEn = contadoEn(cuenta, ahora)
        // Sin los números del grupo por un momento: siguen como estaban.
        if (cuenta == null && antes != null) return actual.zonas
        val r = cuenta?.reparto
        val z = r?.zonas
        FarmeoDeEquipo.zonasDelPase = z?.let { FarmeoDeEquipo.ZonasDelPase(mob, m.mapa, it, de) }
        val nombre = d.monstruos[mob]?.nombre ?: "monstruo $mob"
        val mapaNombre = d.mapas[m.mapa]?.nombre ?: m.mapa
        if (z?.farmean != antes) {
            companeros.forEach { it.configurarPronto = true }
            if (z != null) Registro.anotar("$de: cada uno en su zona — ${cazanSuZona(z, mapaNombre, nombre)}: " +
                (if (de == FarmeoDeEquipo.CARTAS) "con más monstruos por hora caen más cartas." else "las bajas le cuentan a todos los que están en el mismo mapa y canal.") +
                aQuienLeCuesta(z))
            else if (antes != null) Registro.anotar("$de: vuelven a cazar juntos en $mapaNombre: ${r?.porQueJuntos.orEmpty()}.")
        }
        // Por qué van juntos con «Farmear por mi cuenta» elegido (v1.375): una vez por monstruo, mapa y porqué.
        val porQue = if (z == null) r?.porQueJuntos.orEmpty() else ""
        val dicho = if (porQue.isEmpty()) "" else "$de|$mob|${m.mapa}|$porQue"
        if (dicho.isNotEmpty() && antes == null && dicho != juntosPorDicho) Registro.anotar("$de: en $mapaNombre van juntos: $porQue.")
        juntosPorDicho = dicho
        return z
    }

    /** El último porqué de ir juntos que se anotó ([zonasDelPase], [zonasDeLaCaza]): no se repite. */
    private var juntosPorDicho = ""

    /**
     * Suelta las zonas de [de] (las del pase o las de una misión del piloto, v1.371; las de una carta o las de la caza de siempre, v1.375): las
     * de otro no se tocan. Las del pase y las de una carta van juntas: las lleva el mismo piloto ([pasear]), una cosa o la otra.
     */
    private fun soltarZonasDelPase(de: String = FarmeoDeEquipo.PASE) {
        fun delPiloto(x: String) = x == FarmeoDeEquipo.PASE || x == FarmeoDeEquipo.CARTAS
        when { de == FarmeoDeEquipo.MISION -> misionZonasDe = ""; de == FarmeoDeEquipo.CAZA -> cazaZonasDe = ""; else -> paseZonasDe = "" }
        val z = FarmeoDeEquipo.zonasDelPase
        if (z != null && z.de != de && !(delPiloto(z.de) && delPiloto(de))) return
        if (z != null || FarmeoDeEquipo.paseEnElMapa) companeros.forEach { it.configurarPronto = true }
        FarmeoDeEquipo.zonasDelPase = null; FarmeoDeEquipo.paseEnElMapa = false; paseZonasFueraDesde = 0L
    }

    /**
     * Para qué mapa, grupo y filtro se calcularon las zonas de la caza de siempre, desde cuándo se calculan otra vez y la última vez que se miró
     * ([zonasDeLaCaza]).
     */
    private var cazaZonasDe = ""
    private var cazaZonasEn = 0L
    private var cazaZonasMiradas = 0L

    /**
     * La caza de siempre del grupo que lleva la app (v1.375): sin el pase, una carta, una salida a buscar piezas ni una misión del piloto. Es lo
     * que hace el autopiloto por la EXP y el zeny, en el mapa que calcula y va cambiando. (En dos teléfonos, solo en el que lo calcula: v1.385.)
     */
    private fun cazaDeSiempre(): Boolean = Preferencias.porSuCuenta(this) && Preferencias.grupo(this).activo && Registro.eligeElMapa && ranurasExternas == null &&
        !paseEnCurso && Registro.paseObjetivo == null && FarmeoDeEquipo.salida == null && !Registro.piloto.activo

    /**
     * La caza de siempre con cada uno en su zona (v1.375; Angel, 26-dic: «también en autopiloto normal cuando van a cazar solo por experiencia o
     * zeny… un interruptor para todo que pueda elegir entre grupo o farmear por su cuenta», «me refiero a cuando automáticamente van cambiando de
     * mapa que el bot calcula»). Hasta la v1.373 solo se separaban buscando piezas, en el pase o en una misión; por la EXP y el zeny iban
     * siempre juntos.
     *
     * En el mapa donde caza el grupo (el que eligió el autopiloto contando con esto, [Autopiloto.formasDeCazar], o el que pusiste tú) y con lo que
     * ignora quien lo lleva, cazan su zona con «Farmar por conta própria» todos menos quien lleva el grupo y quien solo apoya, siempre (v1.378;
     * [roidle.nucleo.PilotoDelPase.repartir]): hasta la v1.377, quien no aguantaba solo según el cálculo o moría ahí dos veces en una hora volvía con el
     * líder (Angel, 26-dic: «Quita lo de si no aguantan sigan al líder»). Sus muertes cuentan como las del grupo: el autopiloto deja ese mapa. Al cambiar
     * de mapa se calcula para el nuevo; con quien lleva el grupo fuera más de 3 min (la tienda, su plaza, la Torre), todos lo siguen
     * ([marcarZonasDelPase]). Se mira cada 15 s y se calcula cada 15 min, o al cambiar el mapa, el grupo o lo que se ignora (esto último, como mucho una
     * vez por minuto).
     */
    private fun zonasDeLaCaza() {
        val ahora = System.currentTimeMillis()
        if (ahora - cazaZonasMiradas < 15_000L) return
        cazaZonasMiradas = ahora
        val suya = FarmeoDeEquipo.zonasDelPase?.takeIf { it.de == FarmeoDeEquipo.CAZA }
        if (!Preferencias.porSuCuenta(this)) { FarmeoDeEquipo.comoCazan = ""; if (suya != null) soltarZonasDelPase(FarmeoDeEquipo.CAZA); return }
        if (!cazaDeSiempre()) {
            if (suya != null) soltarZonasDelPase(FarmeoDeEquipo.CAZA)
            // Lo que caza ahora el grupo (una pieza, el pase, una carta, una misión) dice lo suyo en su línea.
            FarmeoDeEquipo.comoCazan = ""
            return
        }
        // Lo de otro (una misión que acaba de terminar) lo suelta quien lo puso ([marcarZonasDelPase]).
        if (FarmeoDeEquipo.zonasDelPase != null && suya == null) return
        val s = sesion ?: return
        val mapa = roidle.nucleo.Lugar.base(Registro.mapaActual)
        val cfg = Registro.config
        // Solo con quien lleva el grupo cazando en un mapa de caza: en la tienda, de viaje, en su plaza, en la Torre o en su prueba de clase no
        // se calcula nada (si tarda, [marcarZonasDelPase] los junta).
        if (Registro.paso != Paso.CAZANDO || Registro.bot?.ligado != true || s.enMandado || s.viajando || s.muerto || cfg == null || mapa.isBlank() ||
            Registro.esMapaDeCaza(mapa) != true || roidle.nucleo.Torre.esMapaDeLaTorre(mapa) || principalEnPracaAhora() || s.claseActiva?.terminado == false) return
        val comps = companeros.filter { conElGrupo(it) }
        val otras = lasDeAlla()
        val d = Registro.datos
        val mapaNombre = d.mapas[mapa]?.nombre ?: mapa
        val lleva = nombrePrincipal.ifBlank { "quien lleva el grupo" }
        if (comps.isEmpty() && otras.isEmpty()) {
            if (suya != null) soltarZonasDelPase(FarmeoDeEquipo.CAZA)
            FarmeoDeEquipo.comoCazan = if (ConOtroTelefono.hay) "aquí no hay otra cuenta que separar de $lleva; las del otro teléfono, como lo elegiste allá"
                else "no hay otras cuentas cazando con $lleva"
            return
        }
        val yo = Registro.luchador() ?: return
        val ignorar = EditarConfig.evitadosDe(cfg)
        // Con quién se cuenta: los que cazan con el grupo (aunque ahora vuelvan de la tienda) y si su Bot ofrece «Farmear por mi cuenta».
        val grupoDe = (comps.map { it.a }.filter { it.paso == Paso.CAZANDO && it.config != null } + otras)
            .map { "${it.ranura}${if (it.farmarPorConta == true) "+" else ""}" }.sorted().joinToString(",")
        val clave = "$mapa|$grupoDe|${ignorar.sorted().hashCode()}"
        // Lo mismo que la última vez: cada 15 min. Otro mapa u otro grupo: ya. Solo cambió lo que se ignora: como mucho una vez por minuto.
        val soloLoIgnorado = cazaZonasDe.substringBeforeLast('|') == clave.substringBeforeLast('|')
        if (ahora - cazaZonasEn < (if (clave == cazaZonasDe) 15 * 60_000L else if (soloLoIgnorado) 60_000L else 0L)) return
        val antes = suya?.takeIf { it.mapa == mapa }?.zonas?.farmean
        val cuenta = repartoDe(null, mapa, ignorar, comps, yo)
        // Si todavía faltan los números de alguien, otra vez en un minuto; mientras, siguen como estaban.
        cazaZonasDe = clave; cazaZonasEn = contadoEn(cuenta, ahora)
        if (cuenta == null && antes != null) return
        val r = cuenta?.reparto
        val z = r?.zonas
        if (z == null && suya != null) soltarZonasDelPase(FarmeoDeEquipo.CAZA).also { cazaZonasDe = clave }
        if (z != null) FarmeoDeEquipo.zonasDelPase = FarmeoDeEquipo.ZonasDelPase(null, mapa, z, FarmeoDeEquipo.CAZA)
        if (z?.farmean != antes) {
            companeros.forEach { it.configurarPronto = true }
            // Quien se queda con quien lleva el grupo: el que solo apoya (o el que pega, con el Sacerdote de líder).
            val quedan = z != null && (comps.map { it.a } + otras).any { a -> z.farmean.none { it.equals(a.quien(), ignoreCase = true) } }
            if (z != null) Registro.anotar("Caza: cada uno en su zona — ${cazanSuZona(z, mapaNombre, "monstruos")}." +
                (if (quedan) " Los demás siguen con $lleva." else "") + aQuienLeCuesta(z))
            else if (antes != null) Registro.anotar("Caza: vuelven a cazar juntos en $mapaNombre: ${r?.porQueJuntos.orEmpty()}.")
        }
        // Por qué van juntos: una vez por mapa y porqué.
        val porQue = if (z == null) r?.porQueJuntos ?: "todavía faltan los números del grupo" else ""
        val dicho = if (porQue.isEmpty() || r == null) "" else "${FarmeoDeEquipo.CAZA}|$mapa|$porQue"
        if (dicho.isNotEmpty() && antes == null && dicho != juntosPorDicho) Registro.anotar("Caza: en $mapaNombre van juntos: $porQue.")
        if (r != null) juntosPorDicho = dicho
        FarmeoDeEquipo.comoCazan = (if (z != null) "en $mapaNombre, cada uno en su zona: ${z.farmean.joinToString(", ")}" +
            (if (z.abatesHora > 0 && z.juntos > 0) " (≈ ${roidle.nucleo.PlanDeFarmeo.miles(z.abatesHora)} monstruos por hora entre todos; juntos, ≈ " +
                "${roidle.nucleo.PlanDeFarmeo.miles(z.juntos)})" else "") + z.justos.joinToString("") { " · ${it.texto()}" }
            else "en $mapaNombre van juntos: $porQue") +
            // La Asa de Mosca automática de quien lleva el grupo se los lleva a todos (como en una salida a buscar piezas): se avisa.
            (z?.let { roidle.nucleo.PlanDeFarmeo.avisoAsaEnZonas(it.farmean, lleva, EditarConfig.asaAutomatica(cfg), Registro.asaVip) }?.let { " · $it" } ?: "")
        marcarZonasDelPase()
        Registro.avisarPantalla()
    }

    /**
     * El líder está en el mapa de la misión que se caza con cada uno en su zona (como [marcarEnElMapa]): hasta que llega, todos lo siguen; si sale
     * más de 3 min, vuelven a seguirlo. Si esa misión ya no es la de ahora (terminó, otra, una carta, una salida a buscar piezas), se sueltan.
     */
    private fun marcarZonasDelPase() {
        val z = FarmeoDeEquipo.zonasDelPase ?: run { if (FarmeoDeEquipo.paseEnElMapa) soltarZonasDelPase(); return }
        val ahora = System.currentTimeMillis()
        val vale = when (z.de) {
            // Las de una misión del piloto (v1.371): mientras siga cazando eso ahí (lo mira cada 30 s) y no se haya apagado.
            FarmeoDeEquipo.MISION -> Preferencias.porSuCuenta(this) && Registro.piloto.activo && mapaDelPiloto == roidle.nucleo.Lugar.base(z.mapa) && FarmeoDeEquipo.salida == null &&
                !Registro.grupoMiembro && ranurasExternas == null && ahora - loDeLaMisionEn < 5 * 60_000L
            // Las de la caza de siempre (v1.375): mientras el grupo no cace otra cosa (una pieza, el pase, una carta, una misión).
            FarmeoDeEquipo.CAZA -> cazaDeSiempre()
            // Las de una carta (v1.375): mientras esa carta sea la de ahora. Con el piloto de misiones cazando, las cartas esperan.
            FarmeoDeEquipo.CARTAS -> paseEnCurso && Registro.paseObjetivo == z.mob && Registro.objetivoDeCarta && FarmeoDeEquipo.salida == null && paseMapa?.mapa == z.mapa &&
                Preferencias.porSuCuenta(this) && (Preferencias.farmearCartas(this) || pidenAlla()) && !Registro.piloto.activo
            // Las del pase: mientras esa misión sea la de ahora. Con el piloto de misiones cazando, el pase espera: todos con el líder.
            else -> paseEnCurso && Registro.paseObjetivo == z.mob && !Registro.objetivoDeCarta && FarmeoDeEquipo.salida == null && paseMapa?.mapa == z.mapa &&
                Preferencias.porSuCuenta(this) && (Preferencias.paseActivo(this) || pidenAlla()) && !Registro.piloto.ocupado
        }
        if (!vale) { soltarZonasDelPase(z.de); return }
        val aqui = Registro.mapaActual == z.mapa
        if (aqui) paseZonasFueraDesde = 0L else if (FarmeoDeEquipo.paseEnElMapa && paseZonasFueraDesde == 0L) paseZonasFueraDesde = ahora
        val en = aqui || (FarmeoDeEquipo.paseEnElMapa && ahora - paseZonasFueraDesde < 3 * 60_000L)
        if (en != FarmeoDeEquipo.paseEnElMapa) { FarmeoDeEquipo.paseEnElMapa = en; companeros.forEach { it.configurarPronto = true } }
    }

    /**
     * Lleva al grupo a cazar [mob] en [m], solo a ese monstruo: lo usan el pase y el farmeo de cartas ([etiqueta], para el registro). [texto]
     * va a la pantalla; [quienes], los que lo necesitan (los demás pueden ir a su praça de a uno); [para], al anotar el viaje.
     */
    private fun cazarObjetivo(s: Sesion, comps: List<Companero>, mob: Int, m: roidle.nucleo.PilotoDelPase.Mapa, etiqueta: String, texto: String,
                              quienes: Set<String>, para: String) {
        val d = Registro.datos
        val cambioObjetivo = Registro.paseObjetivo != mob
        Registro.paseObjetivo = mob
        Registro.objetivoDeCarta = etiqueta == "Cartas"
        paseQuienes = quienes
        paseEnCurso = true
        // Lo de relleno del piloto de misiones (v1.276) le cede el mapa ya (al pase y al equipo; a las cartas no: ellas lo esperan, v1.277).
        Registro.piloto.cedeA = cedeRellenoA()
        if (cambioObjetivo) { if (pruebaCanal != null) terminarPruebaCanal(s,"no concluyente: cambió la misión"); limpiarFormacionPase(); comps.forEach { it.configurarPronto = true } }
        val nombre = d.monstruos[mob]?.nombre ?: "monstruo $mob"
        val mapaNombre = d.mapas[m.mapa]?.nombre ?: m.mapa
        Registro.paseTexto = texto + formacionPaseTexto.let { if (it.isBlank()) "" else " · $it" }
        // Lo que ignorabas, para devolverlo al terminar. Si lo guardaba el piloto de misiones (cazaba lo de relleno, v1.276), lo tuyo es eso:
        // lo de ahora es el filtro de su misión.
        if (evitadosAntesDelPase() == null) evitadosDeSiempre()?.let { guardarEvitadosAntesDelPase(it) }
        val claveViaje = "$mob|${m.mapa}"
        if (Registro.mapaActual != m.mapa) {
            paseOrden("v:${m.mapa}:$mob", 90_000) {
                // Tres viajes que terminaron sin llegar (v1.200): ese objetivo se deja. Antes se pedía el viaje cada 90 s para siempre a un
                // mapa al que no se llegaba. Mientras un viaje sigue en camino no cuenta.
                val n = if (s.viajando) paseViajesSinLlegar[claveViaje] ?: 0 else (paseViajesSinLlegar[claveViaje] ?: 0) + 1
                paseViajesSinLlegar[claveViaje] = n
                if (n > 3) {
                    paseViajesSinLlegar.remove(claveViaje)
                    paseDescartados[mob] = "$nombre: no llegué a $mapaNombre (3 viajes)"
                    Registro.anotar("$etiqueta: pedí 3 veces el viaje a $mapaNombre y no llegué; dejo $nombre y sigo con otro.")
                    paseMob = null; paseMapa = null; paseMapaDe = null
                    if (etiqueta == "Cartas") cartaActual = null
                    return@paseOrden
                }
                Registro.anotar("$etiqueta: voy${if (comps.isNotEmpty() || ConOtroTelefono.hay) " con el grupo" else ""} a $mapaNombre a cazar $nombre (~${m.abatesHora.toInt()} por hora; $para).")
                Autopiloto.viajarYCazar(s, m.mapa, m.ignorar)
            }
        } else {
            paseViajesSinLlegar.remove(claveViaje)
            val cfg = Autopiloto.configPrincipalPase(m.ignorar,m.mapa)
            // Los intentos se cuentan por lo que se pide (no solo por mapa y monstruo): si cambia lo que se quiere (otro rol,
            // otro grupo), se vuelve a intentar; y si ya quedó como se pidió, la cuenta empieza de nuevo.
            val claveCfg = "i:${m.mapa}:$mob:" + (cfg?.let { roidle.nucleo.ConfigDeRol.firma(it).hashCode() } ?: 0)
            if (cfg != null && !roidle.nucleo.ConfigDeRol.distinta(Registro.config,cfg)) paseConfigIntentos.clear()
            if (cfg != null && roidle.nucleo.ConfigDeRol.distinta(Registro.config,cfg)) paseOrden(claveCfg, 60_000) {
                // Si el servidor la acepta pero no la deja igual, no se reenvía cada minuto para siempre (como con los
                // acompañantes): tras 3 intentos se sigue con lo que quedó y se anota qué quedó distinto.
                val n = (paseConfigIntentos[claveCfg] ?: 0) + 1
                paseConfigIntentos[claveCfg] = n
                if (n <= 3) {
                    Registro.anotar("$etiqueta: configuro roles y filtro para $nombre.")
                    s.guardarConfig(cfg)
                    comps.forEach { it.configurarPronto = true }
                } else if (n == 4) {
                    Registro.anotar("$etiqueta: el servidor guarda la config pero no la deja igual a la pedida (3 intentos); sigo con la que quedó. Queda distinto → " +
                        roidle.nucleo.ConfigDeRol.diferencias(Registro.config, cfg).joinToString(" · ").take(400))
                }
            }
        }
        Registro.avisarPantalla()
    }

    // ── Farmear el equipo (v1.223) ───────────────────────────────────────────────────────────────

    /** Cuándo se eligió la salida por última vez ([FarmeoDeEquipo.tocaElegir]), quiénes contaron, y el último tic en su mapa (para su informe). */
    private var farmeoEvaluadoEn = 0L
    private var farmeoListos: Set<String> = emptySet()
    /** Las piezas que busca la salida de ahora (v1.356): cuando una le cae a su dueño, se vuelve a elegir. */
    private var farmeoBuscadas: roidle.nucleo.PiezasBuscadas? = null
    /** La build con que se valoraban las piezas de cada uno al elegirla (v1.358, como [Companero.valoradas], sin el papel). */
    private var farmeoValoradas: Map<String, String>? = null
    /** Las piezas que buscaban las del otro teléfono al elegirla (v1.385). */
    private var farmeoDeAlla = ""
    private var farmeoUltimoTic = 0L

    /** Encender, apagar o cambiar las opciones de «Farmear el equipo» (desde la pantalla): se vuelve a elegir ya. */
    private fun aplicarEquipo(s: Sesion?) {
        farmeoEvaluadoEn = 0L
        reelegirLoSuyo()
        farmeoMapasDescartados.olvidar()
        if (Preferencias.farmearEquipo(this)) Registro.anotar("Equipo: farmeo las piezas de la build que le faltan a cada uno, " +
            (if (Preferencias.porSuCuenta(this)) "cada uno en su zona (quien solo apoya, con quien lleva el grupo)" else "con el grupo junto") +
            ", sin límite de tiempo. Recogen todos: con la Bolsa común, lo de cada baja va por turnos entre los del grupo.")
        else if (FarmeoDeEquipo.salida != null && s != null) terminarSalida(s, "apagaste «Farmear el equipo».")
        else FarmeoDeEquipo.texto = ""
        companeros.forEach { it.configurarPronto = true }
        s?.let { pasear(it) }
        // La vista previa (v1.226), con las opciones de ahora: apagado se calcula ya; encendido no se muestra (al apagarlo se vuelve a calcular).
        if (!Preferencias.farmearEquipo(this)) vistaPreviaEquipo() else FarmeoDeEquipo.vistaPreviaEn = 0L
        Registro.avisarPantalla()
    }

    /**
     * La vista previa de «Farmear el equipo» (v1.226): con el interruptor apagado, la salida que elegiría ahora con sus opciones (la misma
     * cuenta que al encenderlo) y lo que costaría en EXP frente a cazar como ahora (la del grupo en el mapa de ahora, con el mismo modelo).
     * Mientras no se puede calcular (no está cazando, faltan los datos del grupo), se vuelve a probar al minuto.
     */
    private fun vistaPreviaEquipo() {
        val ahora = System.currentTimeMillis()
        FarmeoDeEquipo.vistaPreviaEn = ahora
        if (Preferencias.farmearEquipo(this)) return
        // Sin texto, se queda la de antes (un mandado, un reinicio de mapa): se vuelve a probar al minuto.
        fun reintentar(t: String? = null) { if (t != null) FarmeoDeEquipo.vistaPrevia = t; FarmeoDeEquipo.vistaPreviaEn = ahora - 14 * 60_000L; Registro.avisarPantalla() }
        if (Registro.paso != Paso.CAZANDO) return reintentar()
        // Con el grupo en dos teléfonos (v1.385) sale en el turno de este: lo que buscaría se puede ver también en el del otro.
        if (Registro.grupoMiembro && !ConOtroTelefono.sigue) return reintentar("Si lo enciendes, no saldría: estás en el grupo de otro líder, él decide el mapa.")
        val comps = if (Preferencias.grupo(this).activo) companeros.filter { conElGrupo(it) } else emptyList()
        if (comps.isEmpty() && !ConOtroTelefono.hay) return reintentar("Si lo enciendes, no saldría: es con el grupo, y no hay otras cuentas cazando con ${nombrePrincipal.ifBlank { "quien lleva el grupo" }}.")
        val yo = Registro.luchador() ?: return reintentar()
        val delGrupo = Autopiloto.grupoParaFarmear(yo) ?: return reintentar()
        val d = Registro.datos
        val modo = if (Preferencias.porSuCuenta(this)) roidle.nucleo.PlanDeFarmeo.Modo.SOLO else roidle.nucleo.PlanDeFarmeo.Modo.GRUPO
        val integrantes = conSuBotin(delGrupo.second)
        // Sin salida, lo más que le caería a cada uno y dónde (v1.227; antes, solo que ningún mapa llegaba).
        val evitar = Registro.config?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() }.orEmpty()
        val acceso = Autopiloto.nivelDeAcceso(yo.nivel)
        val e = roidle.nucleo.PlanDeFarmeo.evaluar(integrantes, delGrupo.first, modo, enBolsaComun(),
            acceso, d, Registro.catalogo, Preferencias.expRepartidaCache, Registro.calibracion, expMejor = Autopiloto.expDelMejorMapa(delGrupo.first, acceso, evitar),
            enDosTelefonos = ConOtroTelefono.hay)
        val salida = e.salida
        val expAhora = roidle.nucleo.CazaEnGrupo.rendimiento(Registro.mapaActual, delGrupo.first, d, Registro.catalogo, Preferencias.expRepartidaCache,
            Registro.calibracion, evitar)?.expHora?.values?.sum()
        FarmeoDeEquipo.vistaPrevia = roidle.nucleo.PlanDeFarmeo.vistaPrevia(salida,
            if (salida == null) roidle.nucleo.PlanDeFarmeo.porQueNo(e, integrantes, d) else "", expAhora, d,
            FarmeoDeEquipo.avisos(salida)) + when {
                !ConOtroTelefono.enDos -> ""
                !ConOtroTelefono.sincronizados -> " Con el grupo en dos teléfonos, sale cuando es el turno de este."
                ConOtroTelefono.sigue -> " Con los dos teléfonos juntos, la salida la elige el que lleva el grupo, con las piezas que faltan a todas las cuentas."
                else -> ""
            }
        Registro.avisarPantalla()
    }

    /**
     * La EXP base por hora del grupo antes de salir (v1.226, para comparar en el informe): la de verdad de cada uno desde que entró (con
     * 10 min o más), si no la del motor en su mapa. Solo los de su grupo ([Autopiloto.deSuGrupo], v1.357).
     */
    private fun expHoraDelGrupo(): Double? =
        ((listOf<Personaje>(PersonajePrincipal(almacenes)) + Autopiloto.deSuGrupo().map { PersonajeAcompanante(it) }).mapNotNull { it.expHora()?.first } +
            ConOtroTelefono.compartidas.mapNotNull { it.compartida?.numeros?.expHora }).takeIf { it.isNotEmpty() }?.sum()

    /**
     * Cierra el informe de la salida (v1.226): lo que cayó y a quién, lo que se puso, las cartas encajadas, la EXP y el zeny; al registro y a
     * la pantalla. Si no llegó a estar ni un minuto en el mapa, no hay nada que contar (el registro ya dice por qué terminó).
     */
    private fun cerrarInforme() {
        val seg = FarmeoDeEquipo.seguimiento ?: return
        FarmeoDeEquipo.seguimiento = null
        if (seg.enElMapaMs < 60_000L) return
        val t = seg.informe(Autopiloto.fotosDelGrupo(), System.currentTimeMillis()).texto(Registro.datos)
        FarmeoDeEquipo.ultimoInforme = t
        Registro.anotar("Equipo: informe de la salida a $t")
    }

    /**
     * Cada uno de [l] con lo que sube su botín (v1.352; [roidle.nucleo.BonoDeDrop.cuenta]): el VIP, los votos y Twitch que tiene puestos, el objeto que
     * usaría en la salida, y el Evento de Botín. Antes la salida se planeaba con la chance pelada.
     */
    private fun conSuBotin(l: List<roidle.nucleo.PlanDeFarmeo.Integrante>): List<roidle.nucleo.PlanDeFarmeo.Integrante> {
        val ahora = System.currentTimeMillis()
        return l.map { i ->
            // De las del otro teléfono (v1.385) se sabe si él lo cuenta por el enlace, y ya viene en sus números; si no, nada.
            if (ConOtroTelefono.esDeAlla(i.nombre)) return@map i
            val c = companeros.firstOrNull { it.a.quien().equals(i.nombre, ignoreCase = true) }
            val suya = if (c != null) c.sesion else sesion
            i.copy(botin = roidle.nucleo.BonoDeDrop.cuenta(if (c != null) c.a.estados else Registro.estados, i.mochila,
                !i.apoyo, suya?.bonoDeDropPuesto, suya?.bonosDeDropPausados(ahora).orEmpty(),
                roidle.nucleo.EventoDeBotin.porcentaje))
        }
    }

    /** Desde cuándo el líder está fuera del mapa de la salida (0 = está). */
    private var farmeoFueraDesde = 0L

    /**
     * El líder está en el mapa de la salida: hasta que llega, todos lo siguen. Si sale más de 3 min (la Torre, una praça, el final de la
     * salida), vuelven a seguirlo; un mandado corto (la tienda, el refino) no los junta: si no, cada viaje les cambiaba la config dos veces.
     * En la tienda, 90 s más (v1.255: en la salida arriesgada espera a los demás para volver juntos).
     */
    private fun marcarEnElMapa(s: Sesion) {
        val salida = FarmeoDeEquipo.salida
        val ahora = System.currentTimeMillis()
        val aqui = salida != null && Registro.mapaActual == salida.mapa
        if (aqui) farmeoFueraDesde = 0L else if (FarmeoDeEquipo.enElMapa && farmeoFueraDesde == 0L) farmeoFueraDesde = ahora
        // En la tienda, también lo que espera a los demás para volver juntos (v1.255: hasta 90 s más).
        val tolerancia = 3 * 60_000L + (if (s.tiendaDelMandado != null) roidle.nucleo.TiendaEnGrupo.ESPERA_MAX_MS else 0L)
        val en = salida != null && (aqui || (FarmeoDeEquipo.enElMapa && ahora - farmeoFueraDesde < tolerancia))
        if (en != FarmeoDeEquipo.enElMapa) { FarmeoDeEquipo.enElMapa = en; companeros.forEach { it.configurarPronto = true } }
        // Cada uno en su zona sin la bolsa común: «Quien recoge, gana» mientras dura. Con la bolsa común (v1.371) la regla se queda: lo de
        // cada baja va por turnos a los que recogen.
        s.botinParaQuienLoRecoge = en && salida?.modo == roidle.nucleo.PlanDeFarmeo.Modo.SOLO && !salida.enBolsaComun
        marcarBonoDeDrop(s)
    }

    /**
     * Lo que sube el botín (v1.232, [roidle.nucleo.BonoDeDrop]): lo usan los que pegan que cazan en el mapa de la salida, cada sesión el suyo si lo tiene y
     * no hay ya un bono puesto. Cada uno por el mapa donde está él (v1.353): con el líder en su plaza, los demás siguen cazando en la salida. Quien
     * juega por su cuenta (v1.274) lo usa buscando sus piezas ([cazarSuObjetivoYa]).
     */
    private fun marcarBonoDeDrop(s: Sesion) {
        // Con el grupo en el otro teléfono y los pilotos juntos (v1.385), la salida y quiénes contaron los dice él.
        val delOtro = ConOtroTelefono.decision
        val mapa = if (delOtro != null) delOtro.salida else FarmeoDeEquipo.salida?.mapa
        val contados = delOtro?.contados ?: FarmeoDeEquipo.contados
        marcarElBono(s, Registro.nombrePersonaje, Autopiloto.nombrePrincipal().ifBlank { "principal" }, mapa, contados, conSuGrupo = true,
            nivel = Registro.parametro("Nivel base")?.toInt())
        companeros.forEach { if (!it.a.independiente) marcarElBono(it.sesion, it.a.nombre, it.a.quien(), mapa, contados, conElGrupo(it), nivelParaLaPlaza(it)) }
    }

    /** El mapa de lo suyo si [c] busca piezas (juega por su cuenta o lleva otro de tus grupos); null si no. */
    private fun salidaPropia(c: Companero): String? = c.objetivo?.takeIf { it.tipo == roidle.nucleo.CazaPorSuCuenta.Tipo.EQUIPO }?.mapa?.mapa

    /** Los que tienen su plaza por delante (v1.353): no empiezan un bono para gastarlo adentro. */
    private val esperaDeLaPlaza = roidle.nucleo.BonoDeDrop.EsperaDeLaPlaza()

    /** Si la sesión de [quien] usa ahora lo que sube el botín en [salida] ([roidle.nucleo.BonoDeDrop.freno]); si no, por qué (va al informe). */
    private fun marcarElBono(s: Sesion, nombre: String, quien: String, salida: String?, contados: roidle.nucleo.BonoDeDrop.Contados, conSuGrupo: Boolean, nivel: Int?) {
        val espera = esperaDeLaPlaza.espera(quien, salida != null && leTocaSuPlaza(s, nombre, nivel), System.currentTimeMillis())
        s.frenoDelBono = roidle.nucleo.BonoDeDrop.freno(quien, salida, roidle.nucleo.Lugar.base(s.mapaConCanal), contados, conSuGrupo, s.regresoDeLaVisita != null, espera)
        s.quiereBonoDeDrop = s.frenoDelBono == null
    }

    /**
     * La salida a farmear el equipo ([roidle.nucleo.PlanDeFarmeo]), sin límite de tiempo (v1.352): el mapa donde más piezas de la build les
     * caen a los que las necesitan, en grupo o cada uno en su zona (lo que elegiste). Se vuelve a elegir cada 15 min y, desde la v1.356, en cuanto cae
     * una de las que buscan (sale de la lista). El viaje y el filtro, los del farmeo de cartas ([cazarObjetivo]). True mientras la salida manda.
     */
    private fun farmearEquipo(s: Sesion, comps: List<Companero>, yo: roidle.nucleo.Luchador, nivelMin: Int): Boolean {
        val d = Registro.datos
        val ahora = System.currentTimeMillis()
        val actual = FarmeoDeEquipo.salida
        // El tiempo en el mapa de la salida, para su informe (los saltos largos, como un reinicio, no cuentan más de 2 min).
        if (actual != null && FarmeoDeEquipo.enElMapa && farmeoUltimoTic > 0L) {
            val tramo = minOf(ahora - farmeoUltimoTic, 120_000L).coerceAtLeast(0L)
            FarmeoDeEquipo.seguimiento?.let { it.enElMapaMs += tramo }
        }
        farmeoUltimoTic = if (actual != null && FarmeoDeEquipo.enElMapa) ahora else 0L
        // La EXP de cada uno para el informe (v1.226), sumada en cada vuelta: la del juego vuelve a 0 al reconectar.
        val fotos = if (actual != null) Autopiloto.fotosDelGrupo() else emptyList()
        if (actual != null) FarmeoDeEquipo.seguimiento?.sumarExp(fotos)
        // Le cayó a su dueño una de las que buscan (v1.356): se elige otra vez, con los mismos que contaron (si uno está en la tienda, a su vuelta).
        val cayeron = if (actual == null) emptyList() else farmeoBuscadas?.cayeron { q -> fotos.firstOrNull { it.quien.equals(q, ignoreCase = true) }?.mochila }
            .orEmpty().takeIf { it.isNotEmpty() && Autopiloto.listosParaFarmear().containsAll(farmeoListos) }.orEmpty()
        if (cayeron.isNotEmpty()) { Registro.anotar("Equipo: ${roidle.nucleo.PiezasBuscadas.texto(cayeron)}"); farmeoBuscadas = null }
        // La primera medida de lo que valen sus piezas, después de conectar (v1.358), u otra build. El papel no: la salida misma lo cambia (en su
        // zona cada uno caza solo) y el grupo iría y volvería.
        // Las de aquí, si aquí está encendido (v1.385: el grupo puede salir solo por las del otro teléfono).
        val aqui = Preferencias.farmearEquipo(this)
        val valoradas = if (!aqui) emptyMap() else
            (comoSeValoran(comps) + (if (haceSolo("farmeo", laPrincipal())) Autopiloto.comoSeValoran(listOf(Registro.nombrePersonaje)) else emptyMap()))
                .mapValues { it.value.build }
        val seMidieron = otraMedida(farmeoValoradas, valoradas) && Autopiloto.listosParaFarmear().containsAll(farmeoListos)
        // Las que buscan las del otro teléfono (v1.385), como las cuenta él: si cambian, se elige otra vez, como mucho una vez por minuto.
        val deAlla = lasDeAlla().mapNotNull { a -> a.compartida?.piezas?.let { l -> a.quien() + l.map { it.itemId }.sorted() } }.sorted().joinToString("|")
        val otrasPiezas = deAlla != farmeoDeAlla && ahora - farmeoEvaluadoEn >= 60_000L
        if (cayeron.isEmpty() && !seMidieron && !otrasPiezas && !FarmeoDeEquipo.tocaElegir(ahora - farmeoEvaluadoEn, farmeoListos) { Autopiloto.listosParaFarmear() }) {
            if (actual == null) return false
            seguirSalida(s, comps, actual)
            return true
        }
        farmeoEvaluadoEn = ahora; farmeoValoradas = valoradas; farmeoDeAlla = deAlla
        farmeoListos = Autopiloto.listosParaFarmear()
        val solaDelTodo = comps.isEmpty() && !ConOtroTelefono.hay
        val delGrupo = if (solaDelTodo) null else Autopiloto.grupoParaFarmear(yo)?.let { (g, l) ->
            g to conSuBotin(l).map { if (aqui || !it.buscaPiezas || ConOtroTelefono.esDeAlla(it.nombre)) it else it.copy(buscaPiezas = false) }
        }
        val modo = if (Preferencias.porSuCuenta(this)) roidle.nucleo.PlanDeFarmeo.Modo.SOLO else roidle.nucleo.PlanDeFarmeo.Modo.GRUPO
        val salida: roidle.nucleo.PlanDeFarmeo.Salida? = when {
            solaDelTodo -> { FarmeoDeEquipo.texto = "Es con el grupo: no hay otras cuentas cazando con ${nombrePrincipal.ifBlank { "quien lleva el grupo" }}."; null }
            delGrupo == null -> { FarmeoDeEquipo.texto = "Esperando los datos del grupo."; null }
            // Sin salida, lo más que le caería a cada uno y dónde (v1.227).
            // Lo que cuesta cada una (v1.357): contra el mapa adonde iría si no saliera, con lo que ignora siempre (no el filtro de esta salida).
            else -> roidle.nucleo.PlanDeFarmeo.evaluar(delGrupo.second, delGrupo.first, modo, enBolsaComun(), nivelMin, d,
                Registro.catalogo, Preferencias.expRepartidaCache, Registro.calibracion, actual = actual?.mapa, descartados = farmeoMapasDescartados.vigentes(ahora),
                empezadas = loEmpezado(delGrupo.second), expMejor = Autopiloto.expDelMejorMapa(delGrupo.first, nivelMin,
                    evitadosDeSiempre().orEmpty().toSet()),
                // En dos teléfonos (v1.385) cada uno compra lo de los suyos: a un mini jefe que pide ir juntos a la tienda no se sale.
                enDosTelefonos = ConOtroTelefono.hay)
                .let { e -> e.salida ?: run {
                    FarmeoDeEquipo.texto = if (e.listas.values.all { it.isEmpty() } && Autopiloto.faltaMedir(delGrupo.second.filter { it.buscaPiezas && it.yaMiradas == null }.map { it.build }))
                        roidle.nucleo.PlanDeFarmeo.TODAVIA_MIDO else roidle.nucleo.PlanDeFarmeo.porQueNo(e, delGrupo.second, d)
                    null
                } }
        }
        if (salida == null) {
            if (actual != null) terminarSalida(s, FarmeoDeEquipo.texto)
            return false
        }
        if (actual?.mapa != salida.mapa || actual.modo != salida.modo || actual.farmean != salida.farmean || actual.recogen != salida.recogen ||
            actual.enBolsaComun != salida.enBolsaComun) {
            Registro.anotar("Equipo: salgo a ${salida.texto(d)} (≈ ${"%.2f".format(salida.piezasHora)} piezas por hora entre todos).")
            // Por qué cada pieza (v1.224): la que recibe una carta que ya tiene, la que rinde más que lo que lleva.
            Registro.anotar("Equipo: por qué esas piezas — ${roidle.nucleo.PlanDeFarmeo.porQue(salida.aportes)}.")
        }
        // El informe (v1.226): uno por mapa (al cambiar de mapa se cierra el de antes) y, desde la v1.352, cada 24 h si sigue en el mismo; cómo estaba cada uno al salir y lo que busca, que
        // suma lo de cada elección (lo que ya cayó sale de la lista).
        if (FarmeoDeEquipo.seguimiento.let { it == null || it.mapa != salida.mapa || ahora - it.desde >= FarmeoDeEquipo.INFORME_CADA_MS }) {
            cerrarInforme()
            FarmeoDeEquipo.seguimiento = FarmeoDeEquipo.Seguimiento(salida.mapa, ahora, Autopiloto.fotosDelGrupo(), expHoraDelGrupo())
        }
        FarmeoDeEquipo.seguimiento?.buscar(salida.aportes.map { it.pieza })
        buscanAhora(delGrupo?.second.orEmpty().map { it.nombre }, salida.aportes.map { it.pieza })
        farmeoBuscadas = roidle.nucleo.PiezasBuscadas(salida.aportes.map { it.pieza }, delGrupo?.second.orEmpty())
        FarmeoDeEquipo.salida = salida
        FarmeoDeEquipo.contados = roidle.nucleo.BonoDeDrop.contados(delGrupo?.second.orEmpty())
        companeros.forEach { it.configurarPronto = true }
        seguirSalida(s, comps, salida)
        return true
    }

    /** Las piezas que buscaban varios y ya le cayeron a uno (v1.353): se siguen hasta que las tengan todos. Null hasta leer lo guardado. */
    private var piezasEmpezadas: roidle.nucleo.PiezasEmpezadas? = null
    private fun piezasEmpezadas() = piezasEmpezadas ?: roidle.nucleo.PiezasEmpezadas().also { it.cargar(Preferencias.piezasEmpezadas(this)); piezasEmpezadas = it }

    /** Lo empezado para los de un grupo, antes de volver a elegir su salida; lo nuevo va al registro ([deQuien]: el que lleva su propio grupo). */
    private fun loEmpezado(integrantes: List<roidle.nucleo.PlanDeFarmeo.Integrante>, deQuien: String = ""): Set<roidle.nucleo.PiezasEmpezadas.Una> {
        val p = piezasEmpezadas()
        val l = p.revisar(integrantes) { item, tienen, faltan ->
            Registro.anotar("${deQuien}Equipo: ${tienen.joinToString(" y ")} ya tiene${if (tienen.size > 1) "n" else ""} " +
                "${Registro.datos.objeto(item)?.nombre ?: "la pieza $item"}; sigo hasta que también le caiga a ${faltan.joinToString(" y ")}.")
        }
        guardarEmpezadas(p)
        return l
    }

    /** Lo que buscan ahora los de un grupo, para saber en la próxima elección a quién le cayó y a quién no. */
    private fun buscanAhora(integrantes: List<String>, piezas: List<roidle.nucleo.PlanDeFarmeo.Pieza>) =
        piezasEmpezadas().let { it.elegida(integrantes, piezas); guardarEmpezadas(it) }

    private fun guardarEmpezadas(p: roidle.nucleo.PiezasEmpezadas) {
        val t = p.guardar()
        if (t != Preferencias.piezasEmpezadas(this)) Preferencias.guardarPiezasEmpezadas(this, t)
    }

    /**
     * Los mapas a los que no se llegó (3 viajes) o donde se murió en la salida (v1.248, [muerteEnLaSalida]), para no volver a elegirlos por 6 h
     * (v1.360: antes, hasta que se cambiara el interruptor o sus opciones, y la pieza que solo cae ahí ya no se buscaba más).
     */
    private val farmeoMapasDescartados = roidle.nucleo.MapasDejados()

    /** Los avisos de la salida que ya se anotaron (v1.228; [FarmeoDeEquipo.avisos]): se anotan otra vez solo si cambian. */
    private var avisosSalida = ""

    /** Lleva o deja al grupo en el mapa de la salida, con el filtro y el viaje del farmeo de cartas. */
    private fun seguirSalida(s: Sesion, comps: List<Companero>, salida: roidle.nucleo.PlanDeFarmeo.Salida) {
        val d = Registro.datos
        if (paseMob != salida.objetivo) { paseMob = salida.objetivo; paseMapaDe = null }
        val m = roidle.nucleo.PilotoDelPase.Mapa(salida.mapa, salida.abatesHora, salida.ignorar, salida.riesgo)
        paseMapa = m
        val texto = salida.texto(d)
        // Los avisos de cada uno en su zona (v1.228): la Asa automática del líder, «Copiar caçada do líder». En la pantalla mientras
        // dure; al registro, cuando cambian.
        val avisos = FarmeoDeEquipo.avisos(salida)
        val firma = avisos.joinToString("|")
        if (firma != avisosSalida) { avisosSalida = firma; avisos.forEach { Registro.anotar("Equipo: $it") } }
        FarmeoDeEquipo.texto = texto + avisos.joinToString("") { " · $it" }
        cazarObjetivo(s, comps, salida.objetivo, m, "Equipo", texto, salida.aportes.map { it.pieza.quien }.toSet(),
            "para el equipo: " + salida.aportes.map { it.pieza.quien }.distinct().joinToString(", "))
        // Si no se llegó al mapa (3 viajes), [cazarObjetivo] deja el objetivo: se descarta el mapa y se elige otro ya.
        if (paseMob == null && paseMapa == null) {
            farmeoMapasDescartados.dejar(salida.mapa, System.currentTimeMillis())
            terminarSalida(s, "no llegué a ${d.mapas[salida.mapa]?.nombre ?: salida.mapa}; elijo otro.")
            farmeoEvaluadoEn = 0L
        }
        marcarEnElMapa(s)
    }

    /** Si el botín del grupo va a la bolsa común: lo que elegiste o, si las reglas las pone el otro teléfono (v1.385), lo que dice el juego. */
    private fun enBolsaComun(): Boolean = ConOtroTelefono.botinComun ?: Preferencias.grupo(this).botinComun

    /** Termina la salida: todos vuelven a seguir al líder, el botín a tu regla y el autopiloto vuelve a elegir el mapa. */
    private fun terminarSalida(s: Sesion, motivo: String) {
        val estaba = FarmeoDeEquipo.salida
        FarmeoDeEquipo.salida = null; FarmeoDeEquipo.enElMapa = false; farmeoUltimoTic = 0L; farmeoFueraDesde = 0L; avisosSalida = ""
        s.botinParaQuienLoRecoge = false
        marcarBonoDeDrop(s)
        FarmeoDeEquipo.texto = motivo.replaceFirstChar { it.uppercase() }
        companeros.forEach { it.configurarPronto = true }
        if (estaba != null) Registro.anotar("Equipo: termina la salida a ${Registro.datos.mapas[estaba.mapa]?.nombre ?: estaba.mapa}: $motivo")
        cerrarInforme()
        if (paseEnCurso || Registro.paseObjetivo != null) terminarPase(s, null, "Equipo")
        if (estaba != null) revisarAutopiloto()
        Registro.avisarPantalla()
    }

    /** La carta que se farmea y dónde (ver [roidle.nucleo.PilotoDeCartas]), lo que rinde, cuándo se eligió y, si no hay ninguna, por qué. */
    private var cartaActual: Pair<roidle.nucleo.PilotoDeCartas.Objetivo, roidle.nucleo.PilotoDelPase.Mapa>? = null
    private var cartaRinde = 0.0
    private var cartaEvaluadaEn = 0L
    private var cartaMotivo = ""
    /** Lo que buscaba cada uno para su equipo al elegir la de ahora (v1.384): si cambia, se elige otra vez ya. */
    private var cartaFirma = ""
    /** Desde cuándo se espera el cálculo de las cartas de la build de alguno del grupo ([esperaSusCartas]); 0 = de nadie. */
    private var esperaCartasDesde = 0L

    /** Si a alguno del grupo que farmea sus cartas todavía no se le calcularon las de su build (v1.384). Como mucho 2 min: después se sigue sin ellas. */
    private fun esperaSusCartas(comps: List<Companero>): Boolean {
        val ahora = System.currentTimeMillis()
        val falta = Preferencias.farmearCartas(this) &&
            ((haceSolo("cartas", laPrincipal()) && faltaCalcular(suBuild(), ahora)) || comps.any { haceSolo("cartas", it.a.nombre) && faltaCalcular(suBuild(it.a), ahora) })
        if (!falta) { esperaCartasDesde = 0L; return false }
        if (esperaCartasDesde == 0L) esperaCartasDesde = ahora
        return ahora - esperaCartasDesde < 2 * 60_000L
    }

    /**
     * La carta a farmear (v1.384, [roidle.nucleo.PilotoDeCartas.elegir]): primero las de la build que le elegiste a cada uno, para su equipo; después,
     * las comunes que le faltan al Álbum de alguno (ni registradas en su cuenta ni en su mochila). De las de un mismo paso, la que más rinde por hora
     * (probabilidad × abates por hora del grupo en el mejor mapa seguro y abierto para todos × a cuántos les sirve). Se sigue con la de ahora mientras
     * alguien la necesite; cada 15 min, o en cuanto cambia lo que alguno busca para su equipo, se mira si otra rinde al menos 1,5 veces más.
     */
    private fun elegirCarta(comps: List<Companero>, yo: roidle.nucleo.Luchador, nivelMin: Int): Pair<roidle.nucleo.PilotoDeCartas.Objetivo, roidle.nucleo.PilotoDelPase.Mapa>? {
        val d = Registro.datos
        // Solo los que farmean sus cartas (v1.281: se apaga para uno en su ficha); los demás cazan con el grupo igual.
        // Cada teléfono con sus interruptores (v1.385): las de aquí, si aquí está encendido; las del otro, las que lo piden.
        val aqui = Preferencias.farmearCartas(this)
        val principalCarta = aqui && haceSolo("cartas", laPrincipal())
        val compsCarta = if (aqui) comps.filter { haceSolo("cartas", it.a.nombre) } else emptyList()
        val deAlla = lasDeAlla().filter { it.compartida?.cartas != null }
        if (!principalCarta && compsCarta.isEmpty() && deAlla.isEmpty()) { cartaMotivo = "Nadie del grupo farmea sus cartas (apagado en su ficha)."; cartaActual = null; return null }
        val suyas = LinkedHashMap<String, SusCartas>()
        if (principalCarta) suyas[nombrePrincipal.ifBlank { "Tu cuenta" }] = susCartas(suBuild(), Registro.albumPrincipal)
        compsCarta.forEach { suyas[it.a.quien()] = susCartas(it.a) }
        deAlla.forEach { a -> a.compartida?.cartas?.let { suyas[a.quien()] = SusCartas(it.equipo, it.album) } }
        val porPersonaje = LinkedHashMap<String, Set<Int>>()
        suyas.forEach { (q, l) -> l.todas?.let { porPersonaje[q] = it } }
        if (porPersonaje.isEmpty()) {
            cartaMotivo = if ((sequenceOf(Registro.albumPrincipal) + comps.asSequence().map { it.a.album }).all { it?.catalogo.isNullOrEmpty() }) "Esperando el catálogo del Álbum de Cartas."
                else "Esperando el estado del Álbum de las cuentas."
            return null
        }
        if (porPersonaje.values.all { it.isEmpty() }) { cartaMotivo = "A nadie del grupo le falta ya una carta para su equipo ni una común para su Álbum."; cartaActual = null; return null }
        val usos: (String) -> Map<Int, roidle.nucleo.CartasDeBuild.Una> = { suyas[it]?.equipo.orEmpty() }
        val firma = suyas.entries.joinToString("|") { (q, l) -> "$q:" + l.equipo.values.sortedBy { it.carta }.joinToString(",") { "${it.carta}/${it.peso}" } }
        val ahora = System.currentTimeMillis()
        cartaActual?.let { (o, m) ->
            val quienes = porPersonaje.filterValues { o.carta in it }.keys.toList()
            if (quienes.isNotEmpty() && o.mobId !in paseDescartados && firma == cartaFirma && ahora - cartaEvaluadaEn < 15 * 60_000L)
                return o.copy(quienes = quienes, usos = quienes.mapNotNull { q -> usos(q)[o.carta]?.let { q to it } }.toMap()) to m
        }
        val grupo = grupoPara(yo, comps)
        // Todas las de un mismo paso: las cartas comunes caen casi todas con la misma probabilidad, así que lo que decide es cuántos de su monstruo
        // mata el grupo por hora, y eso solo lo dice la simulación (todas juntas tardan menos de 0,1 s en la PC; se hace cada 15 min).
        // Sin los agresivos que hacen daño y el grupo vence (v1.271): el bot también los mata; de lo que mata, al de la carta le toca su parte.
        val juicios = HashMap<String, roidle.nucleo.Ignorados.Juicio>()
        fun mapaDe(mob: Int, enZonas: ((roidle.nucleo.PilotoDelPase.Mapa) -> roidle.nucleo.PilotoDelPase.Zonas?)? = null) =
            roidle.nucleo.PilotoDelPase.mapaPara(mob, nivelMin, d, Registro.catalogo,
                proteger = { mapa, l -> Autopiloto.juicioIgnorados(mapa, l, anotar = false).also { juicios["$mob|$mapa"] = it }.ignorar.toSet() }, enZonas = enZonas) { mapa, ignorar ->
                if (grupo != null) roidle.nucleo.CazaEnGrupo.rendimiento(mapa, grupo, d, Registro.catalogo, Preferencias.expRepartidaCache, Registro.calibracion, ignorar)?.let { it.abatesHora to it.riesgo }
                else roidle.nucleo.MotorDeCaza.rendimiento(mapa, Registro.enElMapa(yo, mapa, ignorar), d, Registro.catalogo, ignorar, Registro.pocion(), Registro.calibracion, null, Registro.habilidades(), Registro.spMax())?.let { it.abatesHora to it.riesgo }
            }
        val eleccion = roidle.nucleo.PilotoDeCartas.elegir(porPersonaje, usos, nivelMin, d, Registro.catalogo, paseDescartados.keys, cartaActual?.first?.carta) { mapaDe(it) }
        cartaEvaluadaEn = ahora; cartaFirma = firma
        lasQueEsperan("", eleccion.saltadas)
        val o = eleccion.elegida?.objetivo
        if (o == null) { cartaActual = null; cartaMotivo = "Ninguna de las cartas que faltan tiene un mapa seguro que abra para todo el grupo."; return null }
        // La carta se elige con lo que matan juntos (en todos los mapas de todos los monstruos); con «Farmear por mi cuenta» (v1.378), de los mapas de su
        // monstruo, el que mejor les va cada uno en su zona.
        val enZonas = if (grupo != null) enSusZonas(o.mobId, yo) else null
        val elegida = o to ((if (enZonas != null) mapaDe(o.mobId, enZonas) else null) ?: eleccion.elegida!!.mapa)
        val rinde = roidle.nucleo.PilotoDeCartas.rinde(o, elegida.second.abatesHora, porPersonaje.size)
        if (cartaActual?.first?.carta != o.carta) {
            Registro.anotar("Cartas: farmeo ${d.objeto(o.carta)?.nombre ?: "la carta ${o.carta}"} de ${d.monstruos[o.mobId]?.nombre ?: "monstruo ${o.mobId}"} " +
                "(${"%.4f".format(roidle.nucleo.PilotoDeCartas.probabilidad(o.chance) / 100.0)} % por monstruo; ≈ una útil cada ${roidle.nucleo.PlanDeFarmeo.cada(rinde)}; ${roidle.nucleo.PilotoDeCartas.laNecesitan(o, d)}).")
        }
        juicios["${o.mobId}|${elegida.second.mapa}"]?.let { Autopiloto.anotarIgnorados(null, elegida.second.mapa, it) }
        cartaActual = elegida
        cartaRinde = rinde
        cartaMotivo = ""
        return cartaActual
    }

    /** Deja el pase: devuelve los monstruos ignorados como estaban y el autopiloto vuelve a elegir mapa. */
    private fun terminarPase(s: Sesion, aviso: String?, etiqueta: String = "Pase") {
        val estaba = paseEnCurso
        if (pruebaCanal != null) terminarPruebaCanal(s,"no concluyente: terminó el objetivo del pase")
        limpiarFormacionPase()
        paseEnCurso = false; paseMob = null; paseMapa = null; paseMapaDe = null
        paseAvanceMob = -1; paseSinAvanceMs = 0L; paseUltimoTic = 0L
        Registro.paseObjetivo = null; paseQuienes = null
        soltarZonasDelPase()
        verificadorPase = null; verificadorAvisos = emptyMap(); Registro.paseVerificacion = ""
        companeros.forEach { it.configurarPronto = true }
        paseConfigIntentos.clear()
        // Lo de relleno del piloto (v1.276) vuelve antes de devolver lo que ignorabas: si caza, se lo queda él y pide su caza otra vez.
        Registro.piloto.cedeA = cedeRellenoA()
        if (estaba) ultimaAccion = ""
        devolverEvitadosDelPase(s)
        Registro.objetivoDeCarta = etiqueta == "Cartas" && aviso != null
        Registro.paseTexto = aviso ?: ""
        if (estaba && aviso != null) {
            Registro.anotar("$etiqueta: $aviso")
            avisar(AVISO_PASE, when (etiqueta) { "Pase" -> "Pase de Batalla"; "Equipo" -> "Farmear el equipo"; else -> "Farmear cartas" }, aviso)
            revisarAutopiloto()
        }
        Registro.avisarPantalla()
        if (estaba && Registro.piloto.relleno.isNotEmpty()) pilotear(s)
    }

    /**
     * Lo que ignoraba la principal antes del pase y antes del piloto, con la llave de su nombre (v1.200: era una sola y, al cambiar de
     * perfil con un pase o el piloto a medias, al principal nuevo se le ponía lo que ignoraba el anterior). Sin su ficha todavía, nada.
     */
    private fun principalDeLosEvitados() = nombrePrincipal.ifBlank { Registro.nombrePersonaje }.trim()
    private fun evitadosAntesDelPase(): List<Int>? = Preferencias.evitarAntesDelPase(this, principalDeLosEvitados(), principal = true)
    private fun guardarEvitadosAntesDelPase(l: List<Int>?) = Preferencias.guardarEvitarAntesDelPase(this, principalDeLosEvitados(), l)
    private fun evitadosAntesDelPiloto(): List<Int>? = Preferencias.evitarAntesDelPiloto(this, principalDeLosEvitados())
    private fun guardarEvitadosAntesDelPiloto(l: List<Int>?) = Preferencias.guardarEvitarAntesDelPiloto(this, principalDeLosEvitados(), l)

    /**
     * Devuelve lo que ignorabas antes del pase. En la tienda o viajando no: al volver, el mandado guarda la config que
     * llevaba (con el filtro del pase) y se perdería lo tuyo; queda guardado y el reloj lo reintenta cada segundo, ya
     * cazando (antes esperaba a la próxima revisión del pase, que con el pase apagado podía no llegar nunca). Sin la config
     * del servidor todavía no se puede: también se reintenta.
     */
    private fun devolverEvitadosDelPase(s: Sesion) {
        val antes = evitadosAntesDelPase() ?: return
        if (Registro.piloto.activo) {
            // El piloto de misiones manda ahora en el filtro: lo tuyo (de antes del pase) lo devuelve él al terminar.
            guardarEvitadosAntesDelPiloto(antes)
            guardarEvitadosAntesDelPase(null)
            return
        }
        val c = Registro.config ?: return
        if (s.enMandado || s.viajando || s.muerto || Registro.paso != Paso.CAZANDO) return
        if (EditarConfig.evitadosDe(c).toSet() != antes.toSet()) s.guardarConfig(EditarConfig.evitar(c, antes))
        guardarEvitadosAntesDelPase(null)
        Registro.anotar("Pase: los monstruos ignorados vuelven a como estaban.")
    }

    /** El Codex del servidor mandó el botín de cada monstruo: los cálculos lo usan en vez de la wiki. */
    private fun alCodex(e: Evento.Codex) {
        val m = roidle.nucleo.DropsDelServidor.leerEspecies(e.especies)
        if (m.isEmpty()) { Registro.anotar("El Codex llegó sin botín; sigo con las probabilidades de la wiki."); return }
        val d = Registro.datos
        roidle.nucleo.DropsDelServidor.poner(m, d)
        val cambio = Preferencias.guardarCodex(this, roidle.nucleo.DropsDelServidor.aTexto())
        val dif = roidle.nucleo.DropsDelServidor.diferencias(d)
        val pct = { v: Int -> "%.2f".format(v / 100.0).trimEnd('0').trimEnd('.', ',') + " %" }
        val ejemplos = dif.take(3).joinToString("; ") { x ->
            "${d.objeto(x.item)?.nombre ?: "objeto ${x.item}"} de ${d.monstruos[x.monstruo]?.nombre ?: "monstruo ${x.monstruo}"}: wiki ${if (x.wiki > 0) pct(x.wiki) else "no"} → servidor ${pct(x.servidor)}"
        }
        Registro.anotar("Codex del servidor: botín de ${m.size} monstruos. Los cálculos (zeny, objetos, materiales, peso) ya usan sus probabilidades. " +
            if (dif.isEmpty()) "Coinciden con la wiki." else "${dif.size} cambian mucho contra la wiki; por ejemplo: $ejemplos.")
        // Si cambió contra lo que ya tenía, el autopiloto vuelve a mirar el mapa con los números nuevos.
        if (cambio) revisarAutopiloto()
    }

    /**
     * Por qué la progresión de equipo no puede actuar ahora (null = puede revisar los planes). El piloto de misiones y el pase no la
     * frenan: sus viajes (la tienda, la forja) duran segundos, como los de la munición, y vuelven al mapa de la misión. El modo del
     * autopiloto tampoco (v1.204): decide el mapa, las pociones y las habilidades; el equipo va con su interruptor.
     */
    private fun porQueNoProgresa(): String? =
        if (!Autopiloto.progresionEquipo) "Apagada (Ajustes › Lo que hace solo › Comprar y refinar equipo)." else null

    /** Cómo está [ss] para salir por su equipo (v1.278, [roidle.nucleo.EquipoDeCadaUno]). */
    private fun estadoParaEquipo(ss: Sesion, bot: Boolean) = roidle.nucleo.EquipoDeCadaUno.Estado(
        cazando = ss.paso == Paso.CAZANDO && ss.protocoloEstable, ocupado = ss.enMandado || ss.viajando || ss.muerto || ss.pruebaCanalPase,
        configPendiente = ss.configuracionPendiente, turnoDePraca = ss.turnoDePraca != null, bot = bot)

    /**
     * Si un acompañante que caza con el grupo está en un mandado, de viaje, muerto o con la config pendiente: eso frena el equipo de la principal
     * y de los que van con ella (el grupo no se separa a comprar mientras tanto). Uno adentro de su praça (30–60 min) o que caza aparte (su
     * prueba de clase, el mapa del líder cerrado, el nivel, por su cuenta) no frena a nadie (v1.200, v1.278).
     */
    private fun grupoOcupadoParaEquipo(): Boolean = companeros.any { it.sesion.paso == Paso.CAZANDO && conElGrupo(it) &&
        (it.sesion.enMandado || it.sesion.muerto || it.sesion.viajando || it.sesion.configuracionPendiente) }

    /** Una compra de equipo en curso: de quién, las claves de «ya intentada» y las piezas (objeto, ranura). */
    private class CompraDeEquipo(val personaje: String, val claves: List<String>, val piezas: List<Pair<Int, Int>>, val desde: Long)
    private val comprasDeEquipo = java.util.concurrent.ConcurrentHashMap<roidle.nucleo.MandadoDeTienda, CompraDeEquipo>()

    /**
     * Las compras de equipo que terminaron (v1.200): si fallaron (se cortó la conexión, el NPC no abrió la tienda, se tardó o un viaje la
     * dejó), sus piezas se reintentan en 1 h y no en 24 h. Si terminó bien, o el NPC no la vendió al precio, siguen las 24 h.
     */
    private fun revisarComprasDeEquipo(pref: Guardado, ahora: Long) {
        val it = comprasDeEquipo.entries.iterator()
        while (it.hasNext()) {
            val (m, c) = it.next()
            val fallo = m.fase == roidle.nucleo.MandadoDeTienda.Fase.FALLO
            if (!m.terminado && ahora - c.desde < 2 * 60 * 60_000L) continue
            it.remove()
            if (!fallo && m.terminado) continue
            val antes = ahora - 23 * 60 * 60_000L
            pref.edit().apply { c.claves.forEach { k -> if (pref.getLong(k, 0) > antes) putLong(k, antes) } }.apply()
            c.piezas.forEach { (id, donde) -> Autopiloto.anotarIntento(c.personaje, id, donde, antes) }
            Registro.anotar("Progresión [${c.personaje}]: la compra no terminó; la vuelvo a intentar en 1 h.")
        }
    }

    private fun progresarEquipo(s: Sesion?): Boolean {
        // Con misiones o el pase cazando también: comprar y refinar son viajes de segundos a la plaza de Prontera (como los de la
        // munición, que ya iban) y vuelven al mapa de la misión. Antes, con misiones o el pase, solo se ponía lo de la mochila; como
        // el pase y los cursos del Eden casi nunca paran, el refino a +10 y las piezas de la build no llegaban nunca (el Broquel listo
        // para +1 al 100 % sin refinar; Stravline sin sus tres piezas de la build, con zeny de sobra).
        val ahora = System.currentTimeMillis()
        val pref = guardado("progresion-equipo")
        revisarComprasDeEquipo(pref, ahora)
        porQueNoProgresa()?.let { Autopiloto.estadoProgresion = it; return false }
        // Cada uno espera solo por lo suyo (v1.278, [roidle.nucleo.EquipoDeCadaUno]): antes, con la principal de viaje, muerta, en la tienda,
        // en el grupo de otro líder o jugándose a mano, nadie compraba ni se ponía nada, tampoco los que juegan por su cuenta.
        val conPrincipal = s != null && ranurasExternas == null && Registro.paso == Paso.CAZANDO
        val estadoPrincipal = if (conPrincipal && s != null) estadoParaEquipo(s, Registro.bot?.ligado == true) else null
        val grupoOcupado = conPrincipal && grupoOcupadoParaEquipo()
        // Lo de la mochila (piezas de la build y lo que rinde más) lo pone [ponerseDeLaMochila] en el momento: aquí, compras y armas.
        val planes = Autopiloto.planesEquipo.values.mapNotNull { it.plan }.filter { !(it.deLaBuild && it.indice != null && !it.cambioDeBuild) }
            .sortedWith(compareBy({it.precio != 0},{-it.mejora}))
        val motivos = ArrayList<String>()
        for (plan in planes) {
            // Con «Comprar y refinar equipo» apagado en su ficha (v1.281), lo suyo no.
            if (!haceSolo("equipo", plan.personaje)) { motivos += "${plan.personaje}: apagado en su ficha"; continue }
            val principal = plan.personaje == Registro.nombrePersonaje && companeros.none { it.a.nombre == plan.personaje }
            if (principal && (s == null || !conPrincipal)) { motivos += "${plan.personaje}: no está cazando en la app"; continue }
            val c = if (principal) null else companeros.firstOrNull { it.a.nombre == plan.personaje } ?: run { motivos += "${plan.personaje}: no está conectado"; null } ?: continue
            val a = c?.a
            val ss = c?.sesion ?: s ?: continue
            // Para ponerse lo de su mochila no hace falta que esté contigo (no se mueve); para comprar o refinar, sí, si va con el grupo. Quien
            // caza aparte (por su cuenta, su nivel, su mapa, su prueba) o sin la principal en la app va solo y vuelve a su mapa: le basta su bot.
            val donde = when {
                c == null -> roidle.nucleo.EquipoDeCadaUno.Donde.PRINCIPAL
                conElGrupo(c) -> roidle.nucleo.EquipoDeCadaUno.Donde.CON_EL_GRUPO
                else -> roidle.nucleo.EquipoDeCadaUno.Donde.APARTE
            }
            val espera = roidle.nucleo.EquipoDeCadaUno.porQueNo(plan.personaje, donde, estadoParaEquipo(ss, if (a != null) a.botLigado == true else Registro.bot?.ligado == true),
                estadoPrincipal, Registro.enGrupoAjeno, grupoOcupado, a != null && Registro.grupo?.apoyoDisponible(a.nombre) == true, plan.indice != null)
            if (espera != null) { motivos += espera; continue }
            val hp = (if (a != null) a.parametro("HP") else Registro.parametro("HP")) ?: continue
            val hpMax = (if (a != null) a.parametro("HP máximo") else Registro.parametro("HP máximo")) ?: continue
            if (hpMax <= 0 || hp*100 < hpMax*70) { motivos += "${plan.personaje}: HP bajo el 70 %"; continue }
            val mo = a?.mochila ?: Registro.mochila
            val cfg = if (a != null) a.config else Registro.config
            if (plan.precio > 0 && Registro.necesitaSp(a, ahora)) { motivos += "${plan.personaje}: primero repone pociones de SP"; continue }
            if (plan.precio > 0 && a?.necesitaTienda() != null) { motivos += "${plan.personaje}: primero va a la tienda"; continue }
            val nivel = (if (a != null) a.nivel else Registro.parametro("Nivel base"))?.toInt() ?: continue
            val clase = roidle.nucleo.DirectorDeEquipo.claseDe(if (a != null) a.claseId else Registro.clase)
            val build = if (a != null) a.build else Autopiloto.build
            val mapa = a?.mapa ?: Registro.mapaActual
            val d = Registro.datos
            val e = plan.objeto.equipo ?: continue
            // Las piezas de la build (accesorios incluidos) se validan con su propia revisión: la firma dice si cambió el equipo.
            val piezas = listOf(roidle.nucleo.DirectorDeEquipo.Compra(plan.objeto, plan.precio, plan.ponerEn, plan.ponerse)) + plan.lote
            if (plan.firma != roidle.nucleo.DirectorDeEquipo.firma(plan.personaje,nivel,clase,build,mapa,mo) ||
                piezas.any { p -> p.objeto.equipo?.let { roidle.nucleo.DirectorDeEquipo.claseValida(it,clase,nivel) } != true } ||
                (!plan.deLaBuild && !roidle.nucleo.DirectorDeEquipo.reemplazoSeguro(plan.objeto,mo,d,plan.indice,plan.cambioDeBuild,
                    fija = { roidle.nucleo.Encaje.fija(build, nivel, it, d) }))) { motivos += "${plan.personaje}: el plan quedó viejo (cambió mapa o equipo); se recalcula"; continue }
            // La clave lleva la ranura del accesorio: dos iguales (dos Cinturones) son dos piezas, no una ya intentada.
            fun claveDe(p: roidle.nucleo.DirectorDeEquipo.Compra) = "${plan.personaje}:${p.objeto.id}" + (if (roidle.nucleo.DirectorDeEquipo.conSuLugar(p.ponerEn)) ":${p.ponerEn}" else "")
            val clave = claveDe(piezas.first())
            // Entre mejoras, 30 min; entre piezas de la build, 3 (son varias ranuras y cada una es poco gasto); entre piezas que ya
            // están en la mochila, 30 s (ponérselas es gratis: el equipo del Eden son varias piezas juntas).
            val esperaMejora = if (plan.indice != null) 30_000L else if (plan.deLaBuild) 3*60_000L else 30*60_000L
            if (ahora - pref.getLong("cuenta:${plan.personaje}",0) < esperaMejora) { motivos += "${plan.personaje}: espera ${esperaMejora/60_000} min entre mejoras"; continue }
            // Cada pieza, una vez cada 24 h (si un intento falló, no se repite en cada vuelta); del viaje se quitan las ya intentadas.
            val recientes = piezas.filter { p -> ahora - pref.getLong(claveDe(p),0) < 24*60*60_000 }
            if (recientes.size == piezas.size) {
                // El plan no lo vuelve a proponer: pasa a lo siguiente (una pieza que el servidor no deja poner frenaba todo).
                recientes.forEach { p -> Autopiloto.anotarIntento(plan.personaje, p.objeto.id, p.ponerEn, pref.getLong(claveDe(p), ahora)) }
                motivos += "${plan.personaje}: ya intentó ${plan.objeto.nombre} hoy (una vez cada 24 h)"; continue
            }
            val enViaje = piezas.filter { it !in recientes }
            val zeny = (if (a != null) a.parametro("Zeny") else Registro.parametro("Zeny")) ?: continue
            val indice = plan.indice
            if (indice != null) {
                // De la build, una pieza con cartas también se pone (es lo que conviene); en lo genérico, no.
                if (mo.none { it.indice == indice && it.itemId == plan.objeto.id && !it.equipado && (plan.deLaBuild || it.cartas.none { c -> c > 0 }) }) continue
                pref.edit().putLong(clave,ahora).putLong("cuenta:${plan.personaje}",ahora).apply()
                Autopiloto.anotarIntento(plan.personaje, plan.objeto.id, plan.ponerEn, ahora)
                Autopiloto.estadoProgresion = "Última acción: equipar a ${plan.personaje} — ${plan.razon}."
                Registro.anotar("Progresión [${plan.personaje}]: solicito equipar ${plan.razon}; pendiente respuesta del servidor.")
                val ranuras = plan.ponerEn.takeIf { it != 0 } ?: e.donde
                if (plan.soloEn.isBlank()) Registro.recienQuitadas.anotar(plan.personaje, mo, ranuras, build, nivel, ahora)
                ss.ponerse(indice,ranuras)
                // La siguiente pieza de la mochila (si hay) en 45 s, sin esperar la vuelta de 3 min del autopiloto.
                hilo?.schedule({ try { revisarAutopiloto() } catch (x: Exception) { Registro.anotar("Autopiloto: ${x.message}") } }, 45, TimeUnit.SECONDS)
                return true
            }
            val t = plan.tienda ?: continue
            // Una que ya está en la mochila sin poner no se compra otra vez (la de la build se pone; lo genérico, ni eso): sale del
            // viaje y las demás siguen (antes una sola rechazaba el viaje entero, todas las piezas de esa tienda).
            val aComprar = enViaje.filter { p -> mo.none { it.itemId == p.objeto.id && (!plan.deLaBuild || !it.equipado) } }
            if (aComprar.isEmpty()) { motivos += "${plan.personaje}: ya tiene esa pieza en la mochila"; continue }
            val reserva = roidle.nucleo.DirectorDeEquipo.reservaReal(zeny,Autopiloto.reserva)
            val total = aComprar.sumOf { it.precio }
            if (total <= 0 || zeny - total < reserva || total > zeny * 6 / 10) { motivos += "${plan.personaje}: no le alcanza sin tocar su reserva de zeny"; continue }
            // El tope del apoyo, con la misma definición que usó el plan (apoyo puro): con otra, el plan elegía un arma que la
            // compra rechazaba en cada vuelta y lo demás nunca se intentaba.
            val apoyoPuro = if (a != null) a.esApoyoPuro() else Autopiloto.roles[plan.personaje]?.rol == roidle.nucleo.Rol.APOYO
            if (!plan.deLaBuild && apoyoPuro && plan.precio > minOf(25_000L,zeny/10)) { motivos += "${plan.personaje}: apoyo: compra máx. 10 % del zeny"; continue }
            val peso = if (a != null) a.parametro("Peso") else Registro.parametro("Peso")
            val pesoMax = if (a != null) a.parametro("Peso máximo") else Registro.parametro("Peso máximo")
            // El mismo viaje vende primero el botín: el peso que libera cuenta (antes, arriba del 60 % no avanzaba la build).
            val vender: (roidle.nucleo.EnMochila) -> Boolean = if (a != null) { o -> a.sePuedeVender(o) } else { o -> Registro.sePuedeVender(o) }
            val pesoVenta = Registro.pesoVendible(mo, { o -> Registro.cuantoVender(o, if (a != null) a.misiones else Registro.misiones) }, vender)
            // El tope es el mismo 70 % con el que va a vender: con el 60 % de antes quedaba una franja muerta (SWATSKN, 69 % casi todo
            // pociones: no compraba por pasar del 60 % y no iba a vender por no llegar al 70 % con algo que vender).
            if (peso == null || pesoMax == null || pesoMax <= 0 || peso - pesoVenta + aComprar.sumOf { it.objeto.peso } > pesoMax*70/100) {
                // Con las cifras: cuánto lleva, cuánto libera lo que vendería, cuánto pesan las piezas y lo que más pesa sin venderse.
                motivos += if (peso == null || pesoMax == null || pesoMax <= 0) "${plan.personaje}: sin datos de su peso"
                    else {
                        val pesados = mo.filter { !it.equipado && !vender(it) }.map { it to (Registro.datos.objeto(it.itemId)?.peso ?: 0).toLong() * it.cantidad }
                            .filter { it.second > 0 }.sortedByDescending { it.second }.take(3)
                            .joinToString(", ") { (o, w) -> "${Registro.datos.objeto(o.itemId)?.nombre ?: o.itemId} ×${o.cantidad} (${w * 100 / pesoMax} %)" }
                        "${plan.personaje}: lleva demasiado peso (${peso * 100 / pesoMax} %; lo que vendería libera ${pesoVenta * 100 / pesoMax} % y las piezas pesan ${aComprar.sumOf { it.objeto.peso } * 100 / pesoMax} %: pasaría del 70 %)" +
                            (if (pesados.isNotEmpty()) "; lo que más pesa y no se vende: $pesados" else "")
                    }
                continue
            }
            // Dos iguales de la build (dos Cinturones): se pide tener lo que ya hay más las que se compran (la tienda cuenta también
            // el puesto: con «tener 1» el segundo nunca se compraba).
            val pedido = aComprar.groupBy { it.objeto.id }.map { (id, ps) -> id to (mo.filter { it.itemId == id }.sumOf { it.cantidad } + ps.size) }
            val mandado = roidle.nucleo.MandadoDeTienda(t,vender,pedido,total.toLong(),
                if (principal) ss.mapaParaVolver.ifBlank { mapa } else ss.mapaParaVolver.ifBlank { null },if (principal) Registro.config else a?.config,
                { id -> d.objeto(id)?.peso ?: 0 },pesoMax*70/100-peso,
                nombreDe = { id -> d.objeto(id)?.nombre ?: "objeto $id" },
                // Lo que se compra para prepararlo (refinarlo en la mochila hasta superar a la puesta) no se pone al salir (v1.184).
                equipar = aComprar.filter { it.ponerse }.map { p -> p.objeto.id to (p.ponerEn.takeIf { it != 0 } ?: p.objeto.equipo?.donde ?: e.donde) },
                reservaZeny = reserva,preciosMaximos = aComprar.associate { it.objeto.id to it.precio },
                cuantoVender = { o -> Registro.cuantoVender(o, if (a != null) a.misiones else Registro.misiones) })
            if (!ss.irDeCompras(mandado)) { motivos += "${plan.personaje}: no pudo salir de compras (ocupado)"; continue }
            pref.edit().apply { aComprar.forEach { p -> putLong(claveDe(p),ahora) } }.putLong(clave,ahora).putLong("cuenta:${plan.personaje}",ahora).apply()
            aComprar.forEach { p -> Autopiloto.anotarIntento(plan.personaje, p.objeto.id, p.ponerEn, ahora) }
            comprasDeEquipo[mandado] = CompraDeEquipo(plan.personaje, (aComprar.map { claveDe(it) } + clave).distinct(), aComprar.map { it.objeto.id to it.ponerEn }, ahora)
            Autopiloto.estadoProgresion = "Última acción: comprar para ${plan.personaje} — ${plan.razon}."
            Registro.anotar("Progresión [${plan.personaje}]: compro solo si el NPC confirma precio y reserva — ${plan.razon}.")
            return true
        }
        val compras = if (planes.isEmpty()) "ninguna compra ni cambio de equipo cumple las reglas (mira las notas de cada personaje)"
            else "compras sin actuar: " + motivos.distinct().take(4).joinToString("; ")
        Autopiloto.estadoProgresion = "Revisado: $compras."
        return false
    }

    /**
     * El refino y la purificación, con su propio reloj (cada minuto) y por personaje (v1.181): cada uno va en cuanto está libre, sin esperar a los demás
     * ni a la vuelta del autopiloto.
     *
     * Va cuando junta el mínimo de minerales que elegiste ([Autopiloto.minMinerales]) y el zeny le alcanza ([roidle.nucleo.ReglasDeForja.salida]), y en un
     * solo viaje hace todo ([roidle.nucleo.ViajeALaForja]): pasa por la Kafra si ahí guarda minerales, purifica y refina pieza tras pieza. Antes de la
     * v1.383 salía con 2 minerales o con 5 brutos, purificar era un viaje y refinar otro, y cada visita era de una sola pieza (Angel: «que no vaya cuando
     * tenga exactamente las cantidades para hacerlo 1 vez»).
     *
     * Todo lo puesto hasta +10, por igual: empieza por la pieza que más abajo está (los pasos seguros, primero) y sube lo que alcance con el material y el
     * zeny de la cuenta, también arriba del nivel seguro (fallar no rompe: como mucho baja un nivel). Entre viajes, 10 min; lo que la forja no dejó ni
     * intentar, en 1 h; purificar, si no salió, en 1 h (3 seguidas sin purificar, 24 h). Lo que lo impide se dice en «Forja:».
     */
    private fun revisarForja(s: Sesion?) {
        // La principal, solo con su sesión cazando en la app; los acompañantes, también con la principal a mano, en el navegador o
        // reconectando (v1.200: antes nadie refinaba mientras tanto).
        val conPrincipal = s != null && ranurasExternas == null && Registro.paso == Paso.CAZANDO
        if (!conPrincipal && companeros.isEmpty()) return
        val global = when {
            !roidle.nucleo.DirectorDeEquipo.forjaAutomaticaValidada -> "El refino automático está desactivado."
            !Autopiloto.progresionEquipo -> "Apagado (Ajustes › Lo que hace solo › Comprar y refinar equipo)."
            else -> null
        }
        if (global != null) { Autopiloto.estadoForja = global; reglasDeForja.clear(); return }
        val ahora = System.currentTimeMillis()
        val pref = guardado("progresion-equipo")
        val d = Registro.datos
        val minimo = Autopiloto.minMinerales
        val motivos = ArrayList<String>(); val sinMinerales = ArrayList<String>(); val sinPiezas = ArrayList<String>()
        // La principal y los acompañantes conectados (antes, solo los que tenían plan de equipo calculado).
        val nombres = (if (conPrincipal) listOf(Registro.nombrePersonaje) else emptyList()) + companeros.map { it.a.nombre }
        for (nombre in nombres.filter { it.isNotBlank() }.distinct()) {
            val principal = conPrincipal && nombre == Registro.nombrePersonaje
            val c = if (principal) null else companeros.firstOrNull { it.a.nombre == nombre } ?: continue
            val ss = c?.sesion ?: s ?: continue
            val ac = c?.a
            // En el grupo de otro líder, solo la principal espera (él decide el mapa); los acompañantes refinan igual (v1.278: antes nadie).
            if (principal && Registro.enGrupoAjeno) { motivos += "$nombre: estás en el grupo de otro líder"; continue }
            // Con «Comprar y refinar equipo» apagado en su ficha (v1.281), no refina ni junta materiales del almacén.
            if (!haceSolo("equipo", nombre)) { motivos += "$nombre: apagado en su ficha"; reglasDeForja.remove(nombre); continue }
            // A mitad de un viaje la mochila no dice nada: la pieza está fuera y los minerales, a medio gastar.
            if (ss.enViajeALaForja) continue
            anotarLaForja(nombre, ss, pref, ahora)
            val z = (if (ac != null) ac.parametro("Zeny") else Registro.parametro("Zeny")) ?: continue
            val mo = ac?.mochila ?: Registro.mochila
            val reglas = susReglasDeForja(nombre, ac, mo, z, pref, ahora)
            // Para el armazém (v1.207): lo que usa su forja se queda en la mochila.
            reglasDeForja[nombre] = reglas
            val purifica = puedePurificar(nombre, pref, ahora)
            val kafra = visitaALaKafra(nombre, ss, ac, ahora)
            val salida = reglas.salida(mo, z, minimo, purifica, kafra?.guardado.orEmpty(),
                kafra?.pesoLibre(reglas.quiere(mo, kafra.guardado, z, minimo, purifica)) ?: 0L, kafra?.impide)
            fun pieza(p: roidle.nucleo.PlanDeRefino.Paso) = "${d.objeto(p.itemId)?.nombre ?: "#${p.itemId}"} +${p.paso.de} → +${p.paso.a}" +
                (if (p.ranura == 0L) " (en la mochila, para ponérsela al superar a la puesta)" else "")
            if (salida == null) {
                // Sin piezas que refinar; o con minerales para una que ahora no se puede intentar, y se dice por qué.
                val pasos = reglas.pasos(mo, z)
                val espera = pasos.firstOrNull { it.estado == roidle.nucleo.PlanDeRefino.Estado.LISTO || it.estado == roidle.nucleo.PlanDeRefino.Estado.PURIFICAR }
                if (espera == null) (if (pasos.isEmpty()) sinPiezas else sinMinerales) += nombre
                else motivos += "$nombre: ${pieza(espera)} listo, pero " + (if (roidle.nucleo.PlanDeRefino.repetida(espera.indice, mo)) Sesion.REPETIDA
                    else "ya se intentó hace poco; vuelve a intentarlo en ${(HORA_MS - (ahora - pref.getLong(claveDelPaso(nombre, espera), 0))) / 60_000 + 1} min (mira «Forja» en el registro)")
                continue
            }
            if (salida.porque != null) {
                if (reglas.enLaMochila(kafra?.guardado.orEmpty() + mo, reglas.materiales(mo, z)).isBlank()) sinMinerales += nombre
                else motivos += "$nombre: ${salida.porque}"
                continue
            }
            // Va: si algo lo frena ahora, se dice.
            // Con un mínimo alto puede no caberle todo lo de la Kafra: va con lo que le cabe.
            val lleva = salida.decision.let { "${it.minerales} ${if (it.minerales < minimo) "de sus ${it.hay} " else ""}minerales " +
                "(${reglas.enLaMochila(salida.mochila, it.lleva.keys, purifica)})" }
            fun no(m: String) { motivos += "$nombre: tiene para la forja $lleva, pero $m" }
            if (ac != null && ac.botLigado != true) { no("su bot está apagado"); continue }
            if (ac?.necesitaTienda() != null) { no("primero va a la tienda"); continue }
            val hp = (if (ac != null) ac.parametro("HP") else Registro.parametro("HP")) ?: continue
            val hpMax = (if (ac != null) ac.parametro("HP máximo") else Registro.parametro("HP máximo")) ?: continue
            if (hpMax <= 0 || hp * 100 < hpMax * 70) { no("espera a tener el HP sobre el 70 %"); continue }
            if (Registro.necesitaSp(ac, ahora)) { no("primero repone pociones de SP"); continue }
            val desde = ahora - pref.getLong("forja:$nombre", 0)
            if (desde < ENTRE_VIAJES_A_LA_FORJA_MS) { no("espera ${(ENTRE_VIAJES_A_LA_FORJA_MS - desde) / 60_000 + 1} min entre viajes a la forja"); continue }
            val impide = ss.porQueNoVaALaForja()
            if (impide != null) { no(impide); continue }
            val viaje = viajeALaForja(reglas, purifica)
            val porKafra = kafra?.takeIf { salida.porKafra }
            if (!(porKafra?.empezar(viaje) ?: ss.irALaForja(viaje))) { no("no pude empezar el viaje"); continue }
            pref.edit().putLong("forja:$nombre", ahora).apply()
            val utiles = reglas.utiles(salida.mochila, z)
            val primera = (utiles.firstOrNull { it.estado == roidle.nucleo.PlanDeRefino.Estado.LISTO } ?: utiles.firstOrNull { it.estado == roidle.nucleo.PlanDeRefino.Estado.PURIFICAR })
                ?.let { ", primero ${pieza(it)}" }.orEmpty()
            Autopiloto.estadoForja = "Última acción: $nombre va a la forja con $lleva."
            Registro.anotar("Forja [${ac?.quien() ?: nombre}]: voy ${if (porKafra != null) "por la Kafra y llego a la forja " else ""}con $lleva" +
                ". En un solo viaje " + (if (purifica && utiles.any { it.brutos >= roidle.nucleo.PlanDeRefino.PROPORCION }) "purifico y " else "") + "refino lo que alcance$primera.")
            return
        }
        Autopiloto.estadoForja = when {
            motivos.isNotEmpty() -> motivos.distinct().take(4).joinToString("; ") + "."
            Autopiloto.estadoForja.startsWith("Última acción") -> Autopiloto.estadoForja
            else -> listOfNotNull("Nada que refinar ni purificar",
                sinMinerales.takeIf { it.isNotEmpty() }?.let { "Sin minerales de los que usan sus piezas (va con $minimo o más): ${it.joinToString(", ")}" },
                sinPiezas.takeIf { it.isNotEmpty() }?.let { "Sin nada que se refine: ${it.joinToString(", ")}" }).joinToString(". ") + "."
        }
    }

    /** Lo que dejó el último viaje a la forja de [nombre]: si purificó, y lo que la forja no dejó ni intentar (eso espera 1 h). */
    private fun anotarLaForja(nombre: String, ss: Sesion, pref: Guardado, ahora: Long) {
        ss.tomarResultadoDePurificacion()?.let { ok ->
            pref.edit().putInt("purificarSeguidos:$nombre", if (ok) 0 else pref.getInt("purificarSeguidos:$nombre", 0) + 1).putLong("purificar:$nombre", ahora).apply()
        }
        ss.tomarViajeALaForja()?.let { v ->
            val e = pref.edit()
            v.sinIntentar.forEach { (id, de) -> e.putLong("refino:$nombre:$id:$de", ahora) }
            // Los 10 min entre viajes, desde que terminó; el que solo pasó por la Kafra (la mochila pesada) y no hizo nada en la forja no cuenta.
            if (v.intentos > 0 || v.purifico != null) e.putLong("forja:$nombre", ahora)
            e.apply()
        }
    }

    private fun claveDelPaso(nombre: String, p: roidle.nucleo.PlanDeRefino.Paso) = "refino:$nombre:${p.itemId}:${p.paso.de}"

    /** ¿Puede [nombre] volver a purificar? Si la última vez no salió, espera ([roidle.nucleo.EsperaDePurificacion]). */
    private fun puedePurificar(nombre: String, pref: Guardado, ahora: Long): Boolean =
        roidle.nucleo.EsperaDePurificacion.puede(ahora - pref.getLong("purificar:$nombre", 0), pref.getInt("purificarSeguidos:$nombre", 0))

    private fun viajeALaForja(reglas: roidle.nucleo.ReglasDeForja, purifica: Boolean, dePaso: Boolean = false) =
        roidle.nucleo.ViajeALaForja(reglas, Autopiloto.minMinerales, purifica, Registro.datos.refino?.refinadorPos ?: (163 to 193), dePaso)

    /** Con qué reglas refina la forja a [nombre] ahora (v1.383: en un solo lugar para decidir si va, qué trae de la Kafra y qué hace allí). */
    private fun susReglasDeForja(nombre: String, ac: Acompanante?, mo: List<roidle.nucleo.EnMochila>, z: Long, pref: Guardado, ahora: Long): roidle.nucleo.ReglasDeForja {
        val d = Registro.datos
        val build = if (ac != null) ac.build else Autopiloto.build
        // Para la forja, «apoyo» es el apoyo puro: con el mismo refino, su arma no va primero (todo se refina igual, hasta +10).
        val apoyoPuro = if (ac == null) Autopiloto.roles[nombre]?.rol == roidle.nucleo.Rol.APOYO else ac.esApoyoPuro()
        val res = roidle.nucleo.DirectorDeEquipo.reservaReal(z, Autopiloto.reserva)
        // La pieza de la build que rinde menos que la puesta pero la supera refinada se prepara en la mochila (pasos seguros) y,
        // al superarla, se pone; lo puesto en esa ranura ya no se refina (se va a cambiar) (v1.184).
        val nivelB = (if (ac != null) ac.nivel else Registro.parametro("Nivel base"))?.toInt()
        val claseB = roidle.nucleo.DirectorDeEquipo.claseDe(if (ac != null) ac.claseId else Registro.clase)
        // Lo que una compra de la build va a cambiar pronto tampoco se refina (v1.200): con la progresión en automático, si le alcanza
        // (las mismas reglas de la compra), no se intentó en las últimas 24 h y puede ir a comprar (un acompañante, contigo y con su bot).
        val intentadas = Autopiloto.intentadasDe(nombre)
        val puedeComprar = ac == null || ((ac.independiente || Registro.grupo?.apoyoDisponible(ac.nombre) == true) && ac.botLigado == true)
        val compraria: (roidle.nucleo.EquipoDeBuild.Linea) -> Boolean = { l ->
            puedeComprar && l.precio > 0 && z - l.precio >= res && l.precio <= z * 6 / 10 &&
                roidle.nucleo.DirectorDeEquipo.claveDeIntento(l.objeto, l.ponerEn) !in intentadas
        }
        val prep0 = nivelB?.let { roidle.nucleo.EquipoDeBuild.preparacion(roidle.nucleo.EquipoDeBuild.revisar(build, it, claseB, mo, d, z, res, true), d, compraria) }
            ?: roidle.nucleo.EquipoDeBuild.Preparacion(emptyMap(), 0L)
        // Lo puesto por el mapa que no es de su build no se refina (v1.236): es de un solo mapa, y en la forja ya no está en ese mapa.
        // Y el arma de su build que cayó y que refinada le gana a la puesta, según la última revisión del Director (v1.349).
        val prepArma = roidle.nucleo.ArmaQueCae.con(prep0, Autopiloto.planesEquipo[nombre]?.armaPorPreparar, mo, d)
        val reemplazar = prepArma.reemplazar or Registro.equipoDelMapa.sinRefinar(nombre, mo, Registro.piezasDeLaBuild(build))
        return roidle.nucleo.ReglasDeForja(d, mo, apoyoPuro, prepArma.piezas, reemplazar,
            // El límite que elegiste para cada objeto en su detalle (v1.201); sin él, hasta el tope o lo que aguantan sus cartas (v1.337).
            limite = { p -> Preferencias.hastaQueRefino(this, nombre, p) },
            // El turno del refino arriesgado (v1.233): el arma y lo definitivo de su build primero, salvo «Refino: todo por igual».
            primero = if (Autopiloto.refinoPorIgual) null else nivelB?.let { roidle.nucleo.EquipoDeBuild.refinoPrimero(build, it, apoyoPuro, d) },
            reserva = { roidle.nucleo.DirectorDeEquipo.reservaReal(it, Autopiloto.reserva) },
            evitar = { p -> ahora - pref.getLong(claveDelPaso(nombre, p), 0) < HORA_MS })
    }

    /** Con qué reglas refina la forja a cada personaje, de su última revisión: dicen qué materiales usa (v1.207) y si de la Kafra sigue a la forja (v1.383). */
    private val reglasDeForja = java.util.concurrent.ConcurrentHashMap<String, roidle.nucleo.ReglasDeForja>()

    /** Lo que había en el armazém de [nombre] la última vez que lo abrió (objeto → cantidad); vacío si nunca. */
    private fun contenidoArmazem(pref: Guardado, nombre: String): Map<Int, Int> =
        pref.getString("contenido:$nombre", null)?.let { t ->
            runCatching { org.json.JSONObject(t).let { o -> o.keys().asSequence().associate { it.toInt() to o.getInt(it) } } }.getOrNull()
        } ?: emptyMap()

    /** «hace 12 min: listo (guardé 5; …) · adentro: 120 Elunium, 40 Mineral de Elunium y 6 más»; null si nunca fue. */
    private fun textoDelArmazem(pref: Guardado, nombre: String, ahora: Long): String? {
        val visita = pref.getLong("visita:$nombre", 0)
        if (visita == 0L) return null
        fun hace(t: Long) = ((ahora - t) / 60_000).let { if (it < 1) "hace menos de 1 min" else if (it < 120) "hace $it min" else "hace ${it / 60} h" }
        // «en curso» solo mientras puede seguir (15 min): si la app se reinició en medio, la visita se perdió sin resultado.
        val ultimaEn = pref.getLong("ultimaEn:$nombre", 0)
        val dijo = pref.getString("ultima:$nombre", null)?.takeIf { it.isNotBlank() }
        val ultima = when {
            ultimaEn >= visita || (ultimaEn == 0L && dijo != null) -> dijo ?: "sin resultado"
            ahora - visita < 15 * 60_000L -> "en curso"
            else -> "sin resultado"
        }
        val visto = contenidoArmazem(pref, nombre).entries.sortedByDescending { it.value }
        val adentro = if (visto.isEmpty()) null else "adentro (${hace(pref.getLong("contenidoEn:$nombre", 0))}): " +
            visto.take(3).joinToString(", ") { (id, n) -> "$n ${Registro.datos.objeto(id)?.nombre ?: "objeto $id"}" } +
            (if (visto.size > 3) " y ${visto.size - 3} más" else "")
        return listOfNotNull("última visita ${hace(visita)}: $ultima", adentro).joinToString(" · ")
    }

    /**
     * Una visita de [nombre] a la Kafra con lo de ahora (v1.383): qué se la impide, qué vio adentro la última vez, cuánto le cabe y el mandado ya armado.
     * La usan los dos relojes: el del almacén (la mochila pesada) y el de la forja (de paso, por los minerales que guarda ahí).
     */
    private inner class VisitaALaKafra(private val nombre: String, private val ss: Sesion, private val ac: Acompanante?, private val ahora: Long,
                                       private val zeny: Long, private val peso: Long, private val pesoMax: Long, private val mochila: List<roidle.nucleo.EnMochila>) {
        private val pref = guardado("armazem")
        private val d = Registro.datos
        private fun par(n: String) = if (ac != null) ac.parametro(n) else Registro.parametro(n)

        /** Lo que había adentro la última vez que lo abrió. */
        val guardado: List<roidle.nucleo.EnMochila> = contenidoArmazem(pref, nombre).entries.mapIndexed { i, (id, n) -> roidle.nucleo.EnMochila(i, id, 3, n, 0L, 0) }

        /** Por qué ahora no puede ir, en palabras; null = puede. Como mucho cada 30 min; tras 3 visitas seguidas sin abrirlo, cada 24 h. */
        val impide: String? = run {
            val desde = ahora - pref.getLong("visita:$nombre", 0)
            val espera = if (pref.getInt("fallos:$nombre", 0) >= 3) 24 * HORA_MS else HORA_MS / 2
            when {
                // Cada uno con el suyo (v1.281): apagado en su ficha, él no va.
                !haceSolo("armazem", nombre) -> "«Guardar en el almacén de la Kafra» está apagado"
                // En el grupo de otro líder, solo la principal no va (v1.278: antes tampoco iban los acompañantes).
                ac == null && Registro.enGrupoAjeno -> "estás en el grupo de otro líder"
                ss.pausadoPorTi -> "apagaste su bot"
                desde < espera -> "a la Kafra puede volver en " + ((espera - desde) / 60_000 + 1).let { if (it < 120) "$it min" else "${it / 60} h" }
                Registro.esMapaDeCaza(if (ac == null) Registro.mapaActual else ac.mapa) == false -> "no está en un mapa de caza"
                ac?.necesitaTienda() != null -> "primero va a la tienda"
                // Para la tarifa de la Kafra (la dice al abrir; sin zeny no abre y la visita se pierde).
                zeny < 1_000 -> "no tiene el zeny que cobra la Kafra"
                else -> ss.porQueNoVaAlArmazem()
            }
        }

        /** Lo que usa su forja se queda en la mochila (y lo de un paso de lo puesto que hoy no toca). */
        private val usa: Set<Int> by lazy { reglasDeForja[nombre]?.materiales(mochila, zeny).orEmpty() +
            roidle.nucleo.RefinoDelArmazem.enUso(mochila, d) { p -> Preferencias.hastaQueRefino(this@Caza, nombre, p) } }
        private val noGuardan: Set<Int> = if (ahora - pref.getLong("noGuardablesEn:$nombre", 0) < 24 * HORA_MS)
            pref.getString("noGuardables:$nombre", "").orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() }.toSet() else emptySet()

        /** Cuántos de la pila [o] guarda. [quiere]: los minerales que se lleva a la forja en este viaje. */
        private fun cuanto(o: roidle.nucleo.EnMochila, m: List<roidle.nucleo.EnMochila>, quiere: Map<Int, Int>): Int =
            if (o.itemId in noGuardan) 0 else if (ac != null) ac.paraElArmazem(o, usa, m, quiere) else Registro.paraElArmazem(o, usa, m, quiere)
        private fun guardable(quiere: Map<Int, Int> = emptyMap()): Long = Registro.pesoParaElArmazem(mochila) { cuanto(it, mochila, quiere) }

        /** Con la mochila al 60 % o más y lo que se puede guardar pesando el 10 % o más, va: por qué, en palabras; null = no hace falta. */
        val porPeso: String? get() {
            if (peso * 100 / pesoMax < 60) return null
            return (guardable() * 100 / pesoMax).takeIf { it >= 10 }?.let { "mochila al ${peso * 100 / pesoMax}%, $it% en lo que se guarda" }
        }

        /** El peso que puede traer sin pasar del 70 %, después de guardar. */
        fun pesoLibre(quiere: Map<Int, Int>): Long = (pesoMax * 70 / 100 - peso + guardable(quiere)).coerceAtLeast(0)

        /** Empieza la visita; con [viaje], al salir de la Kafra sigue a la forja si con lo que lleva entonces vale la pena. */
        fun empezar(viaje: roidle.nucleo.ViajeALaForja?): Boolean {
            // Con lo que de verdad hay adentro, ya abierto.
            fun quiere(m: List<roidle.nucleo.EnMochila>) = viaje?.quiere(m, ss.armazem.todo(), par("Zeny") ?: zeny).orEmpty()
            val mandado = roidle.nucleo.MandadoDeArmazem(ss.mapaParaVolver,
                guardarDe = { m -> val q = quiere(m); m.mapNotNull { o -> cuanto(o, m, q).takeIf { it > 0 }?.let { o.indice to minOf(it, o.cantidad) } } },
                // Lo que le falta a la forja, sin pasar del 70 % del peso (con lo que pesa ya en la Kafra).
                retirarDe = { m, arm ->
                    if (!haceSolo("equipo", nombre)) emptyList()
                    else quiere(m).let { q -> roidle.nucleo.RefinoDelArmazem.retirar(m, arm, usa + q.keys, d, (pesoMax * 70 / 100 - (par("Peso") ?: peso)).coerceAtLeast(0), q,
                        conBrutos = viaje?.purifica ?: true) }
                },
                nombreDe = { d.objeto(it)?.nombre ?: "objeto $it" })
            if (!ss.iniciarArmazem(mandado, viaje)) return false
            pref.edit().putLong("visita:$nombre", ahora).apply()
            return true
        }
    }

    /** null si todavía no se sabe cuánto lleva (recién conectado). */
    private fun visitaALaKafra(nombre: String, ss: Sesion, ac: Acompanante?, ahora: Long): VisitaALaKafra? {
        fun par(n: String) = if (ac != null) ac.parametro(n) else Registro.parametro(n)
        val mo = (ac?.mochila ?: Registro.mochila).takeIf { it.isNotEmpty() } ?: return null
        return VisitaALaKafra(nombre, ss, ac, ahora, par("Zeny") ?: return null, par("Peso") ?: return null, par("Peso máximo")?.takeIf { it > 0 } ?: return null, mo)
    }

    /**
     * El armazém de la Kafra (v1.207), cada minuto y por personaje. Va si la mochila está al 60 % o más y lo que se puede guardar
     * ([Registro.paraElArmazem]: el refino que sobra y lo que se guarda sin usarse) pesa el 10 % o más. Guarda en lote, retira lo que le falta a la
     * forja (con la progresión de equipo) y, si con eso junta lo que pide para ir (v1.383), sigue a la forja, que está al lado; si no, vuelve a su
     * mapa. Antes de la tienda (al 70 %): si no, la tienda ganaba siempre y lo guardado se quedaba en la mochila. A buscar minerales para la forja va
     * [revisarForja] (v1.383: antes iba aparte, aunque trajera 2).
     */
    private fun revisarArmazem(s: Sesion?) {
        val conPrincipal = s != null && ranurasExternas == null && Registro.paso == Paso.CAZANDO
        if (!conPrincipal && companeros.isEmpty()) return
        val pref = guardado("armazem")
        val ahora = System.currentTimeMillis()
        val nombres = (if (conPrincipal) listOf(Registro.nombrePersonaje) else emptyList()) + companeros.map { it.a.nombre }
        for (nombre in nombres.filter { it.isNotBlank() }.distinct()) {
            val principal = conPrincipal && nombre == Registro.nombrePersonaje
            val c = if (principal) null else companeros.firstOrNull { it.a.nombre == nombre } ?: continue
            val ss = c?.sesion ?: s ?: continue
            val ac = c?.a
            // Lo que hizo la última visita: lo visto adentro queda para la próxima; si no lo abrió, cuenta como fallida.
            ss.tomarResultadoDelArmazem()?.let { r ->
                val e = pref.edit()
                if (r.abrio) {
                    val o = org.json.JSONObject(); ss.armazem.resumen().forEach { (id, n) -> o.put(id.toString(), n) }
                    e.putString("contenido:$nombre", o.toString()).putLong("contenidoEn:$nombre", ahora)
                    // Lo que el servidor no deja guardar, por 24 h: no cuenta para volver (v1.211). Una visita que abrió y no hizo nada
                    // cuenta como fallida (con 3, espera 24 h); antes cada 30 min a lo mismo.
                    e.putString("noGuardables:$nombre", r.noGuardables.joinToString(",")).putLong("noGuardablesEn:$nombre", ahora)
                    e.putInt("fallos:$nombre", if (r.guardados > 0 || r.retirados > 0) 0 else pref.getInt("fallos:$nombre", 0) + 1)
                } else if (!r.cortada) e.putInt("fallos:$nombre", pref.getInt("fallos:$nombre", 0) + 1)
                val hizo = listOfNotNull("guardó ${r.guardados}".takeIf { r.guardados > 0 }, "retiró ${r.retirados}".takeIf { r.retirados > 0 })
                e.putString("ultima:$nombre", r.motivo + (if (hizo.isNotEmpty()) " (${hizo.joinToString(", ")})" else "")).putLong("ultimaEn:$nombre", ahora).apply()
            }
            // Lo que se ve en su panel (v1.208): la última visita y lo que vio adentro.
            textoDelArmazem(pref, nombre, ahora)?.let { Registro.armazemTexto[nombre] = it }
            val visita = visitaALaKafra(nombre, ss, ac, ahora)?.takeIf { it.impide == null } ?: continue
            val porPeso = visita.porPeso ?: continue
            if (!visita.empezar(forjaDePaso(nombre, ahora))) continue
            Registro.anotar("Almacén [${ac?.quien() ?: nombre}]: voy a la Kafra de Prontera ($porPeso).")
            return
        }
    }

    /** El viaje a la forja con el que sigue [nombre] al salir de la Kafra si ahí junta lo que pide para ir; null si ahora no toca. */
    private fun forjaDePaso(nombre: String, ahora: Long): roidle.nucleo.ViajeALaForja? {
        val reglas = reglasDeForja[nombre]?.takeIf { Autopiloto.progresionEquipo && haceSolo("equipo", nombre) } ?: return null
        val pref = guardado("progresion-equipo")
        if (ahora - pref.getLong("forja:$nombre", 0) < ENTRE_VIAJES_A_LA_FORJA_MS) return null
        return viajeALaForja(reglas, puedePurificar(nombre, pref, ahora), dePaso = true)
    }

    /**
     * La Culinária (v1.209): a la sesión de cada personaje le dice qué atributos come y cocina (los de su build, como las reglas de
     * venta: [Registro.comeDeLaCulinaria]), las recetas del juego y lo que usa su bot (de eso cocina solo con reserva); con el
     * interruptor apagado, nada: no come ni cocina. Comer y cocinar lo hace la sesión en su tic.
     */
    private fun revisarCulinaria() {
        val activa = Preferencias.culinariaAutomatica(this)
        Registro.culinariaActiva = activa
        val d = Registro.datos
        val nombreDe: (Int) -> String = Registro::nombreDeCocina
        // Cada uno con el suyo (v1.281): apagada en su ficha, él no come ni cocina.
        fun deLaCocina(nombre: String, build: roidle.nucleo.Build?, configDelBot: org.json.JSONObject?): roidle.nucleo.Culinaria.Config? =
            if (!activa || !haceSolo("culinaria", nombre)) null
            else roidle.nucleo.Culinaria.Config(Registro.comeDeLaCulinaria(build), d.recetas, Registro.objetosDelBot(configDelBot), nombreDe)
        sesion?.let { s -> s.culinaria = if (ranurasExternas == null) deLaCocina(Registro.nombrePersonaje, Autopiloto.build, Registro.config) else null }
        companeros.forEach { c -> c.sesion.culinaria = deLaCocina(c.a.nombre, c.a.build, c.a.config) }
    }

    /** Con qué se calculó la carta del arma de cada uno (v1.342; por nombre) y cuándo. */
    private val armaCalculada = HashMap<String, Pair<List<Any?>, Long>>()
    private var calculandoArma = false

    /**
     * La carta del arma de cada personaje (v1.342, [roidle.nucleo.CartasDeArma.elegir]): las que más EXP le dan en los mapas de su nivel, con
     * sus números. Se calcula al cambiar de arma, de carta, de refino, de nivel, de clase o de build, y cada 6 h, de a uno y fuera de este hilo
     * (el del cálculo de los mapas). La usan su sesión (la que encaja y las que no registra en el álbum), las ventas y el farmeo de cartas. Con
     * «Solo la build», con «Mejorar el equipo» apagado o sin un arma definitiva con un encaje libre, ninguna.
     */
    private fun revisarCartasDeArma() {
        val ahora = System.currentTimeMillis()
        val d = Registro.datos
        class Uno(val nombre: String, val s: Sesion, val build: roidle.nucleo.Build?, val nivel: Int, val clase: Int?, val mochila: List<roidle.nucleo.EnMochila>,
                  val luchador: () -> roidle.nucleo.Luchador?, val evitar: () -> Set<Int>, val pocion: () -> roidle.nucleo.Pocion,
                  val hab: () -> List<roidle.nucleo.HabilidadOfensiva>?, val sp: () -> Int, val zeny: () -> Long?)
        // Lo que ignora él, no lo del piloto del pase o de las cartas.
        fun evitados(nombre: String, cfg: org.json.JSONObject?): Set<Int> =
            (nombre.takeIf { it.isNotBlank() }?.let { Preferencias.evitarAntesDelPiloto(this, it) } ?: cfg?.let { EditarConfig.evitadosDe(it) }.orEmpty()).toSet()
        val todos = listOfNotNull(sesion?.takeIf { ranurasExternas == null }?.let { s ->
            Uno(Registro.nombrePersonaje, s, Autopiloto.build, Registro.parametro("Nivel base")?.toInt() ?: 0, Registro.clase, Registro.mochila, { Registro.luchador() },
                { evitados(Registro.nombrePersonaje, Registro.config) }, { Registro.pocion() }, { Registro.habilidades() }, { Registro.spMax() },
                { Registro.parametro("Zeny") })
        }) + companeros.map { c -> val a = c.a
            Uno(a.nombre, c.sesion, a.build, a.nivel?.toInt() ?: 0, a.claseId, a.mochila, { a.luchador(d) },
                { evitados(a.nombre, a.config) },
                { roidle.nucleo.Pociones.de(a.config?.let { EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty(), d) }, { a.habilidades(d) }, { a.spMax() },
                { a.parametro("Zeny") })
        }
        for (u in todos) {
            val k = u.nombre.trim().lowercase()
            if (k.isEmpty() || u.nivel <= 0) continue
            if (!Autopiloto.fueraDeLaBuild || !haceSolo("equipo", u.nombre) || !roidle.nucleo.CartasDeArma.tiene(u.build, u.nivel, u.mochila, d)) {
                Registro.cartasDeArma.remove(k); armaCalculada.remove(k); u.s.cartasDeArma = null; continue
            }
            u.s.cartasDeArma = Registro.cartasDeArma[k]
            // Guardada por ahora (otra arma para este mapa): sigue lo elegido, para no gastar ni vender su carta.
            val arma = roidle.nucleo.CartasDeArma.arma(u.build, u.nivel, u.mochila, d) ?: continue
            val clave = listOf<Any?>(arma.itemId, arma.cartasPuestas.sorted(), arma.refino, u.nivel, u.clase, u.build?.id)
            val antes = armaCalculada[k]
            if (calculandoArma || (antes != null && antes.first == clave && ahora - antes.second in 0L until 6 * 3_600_000L)) continue
            val yo = u.luchador() ?: continue
            val h = hilo ?: return
            val cat = Registro.catalogo; val cal = Registro.calibracion
            val evitar = u.evitar(); val pocion = u.pocion(); val hab = u.hab(); val sp = u.sp(); val zeny = u.zeny()
            calculandoArma = true
            val pedido = Runnable {
                val e = try {
                    val mapas = roidle.nucleo.PlanificadorDeRuta.mapasPara(u.nivel, d, cat).filter { Registro.esMapaDeCaza(it) == true }
                    // En cada mapa, con la munición que la app le pondría ahí (v1.357).
                    roidle.nucleo.CartasDeArma.elegir(u.build, u.nivel, yo, u.mochila, d, cat, mapas, sp) { m, l ->
                        roidle.nucleo.MotorDeCaza.rendimiento(m, roidle.nucleo.ArmaQueCae.conSuMunicion(l, u.mochila, u.mochila, m, d, evitar, zeny).first,
                            d, cat, evitar, pocion, cal, null, hab, sp) }
                } catch (x: Throwable) {
                    Registro.anotar("[${u.nombre}] Cartas: no pude calcular la de su arma (${x.javaClass.simpleName}); siguen las de su build.")
                    roidle.nucleo.CartasDeArma.ninguna(arma, d)
                }
                if (!alHilo(h) { calculandoArma = false; aplicarCartasDeArma(k, u.nombre, u.s, clave, e) }) calculandoArma = false
            }
            try { calculoPropio.execute(pedido) } catch (x: java.util.concurrent.RejectedExecutionException) { calculandoArma = false }
        }
    }

    /** Lo calculado por [revisarCartasDeArma], en el hilo de las sesiones; al registro, solo cuando cambia. */
    private fun aplicarCartasDeArma(k: String, nombre: String, s: Sesion, clave: List<Any?>, e: roidle.nucleo.CartasDeArma.Eleccion?) {
        armaCalculada[k] = clave to System.currentTimeMillis()
        val antes = Registro.cartasDeArma[k]
        if (e == null) Registro.cartasDeArma.remove(k) else Registro.cartasDeArma[k] = e
        s.cartasDeArma = e
        if (e != null && !(antes?.arma == e.arma && antes.puestas == e.puestas && antes.cartas == e.cartas)) {
            val d = Registro.datos
            val arma = roidle.nucleo.EquipoDeBuild.nombreConRanuras(d.objeto(e.arma), e.arma)
            Registro.anotar("[$nombre] Cartas: para su $arma, " + if (e.sirven.isEmpty()) "ninguna carta común le suma en sus mapas; sigue la de la build."
                else "las que más le suman a la EXP por hora en sus mapas son ${e.texto(d)}" + (if (e.buscar.isNotEmpty()) "; al farmear cartas, van con las primeras." else "."))
        }
        // Lo que busca para su arma cambió: la carta que se farmea se elige otra vez (v1.384).
        if (antes?.buscar.orEmpty() != e?.buscar.orEmpty()) reelegirCartas(setOf(k))
    }

    // ── Las cartas de su build (v1.384) ─────────────────────────────────────────────────────────

    /** Un personaje con la build que se le eligió, para saber qué cartas busca. [desde]: cuándo entró. */
    private class SuBuild(val nombre: String, val build: roidle.nucleo.Build?, val nivel: Int, val clase: Int?, val mochila: List<roidle.nucleo.EnMochila>, val desde: Long) {
        val clave = nombre.trim().lowercase()
    }
    /** La principal. */
    private fun suBuild() = SuBuild(laPrincipal(), Autopiloto.build, Registro.parametro("Nivel base")?.toInt() ?: 0, Registro.clase, Registro.mochila, Registro.conectadoDesde)
    private fun suBuild(a: Acompanante) = SuBuild(a.nombre, a.build, a.nivel?.toInt() ?: 0, a.claseId, a.mochila, a.conectadoDesde)

    /** Con qué se calcularon las cartas de la build de cada uno (por nombre; lo primero, su build) y cuándo. */
    private val cartasDeBuildCon = HashMap<String, Pair<List<Any?>, Long>>()
    private var calculandoCartasDeBuild = false
    /** Lo ya anotado de las cartas de cada uno: si la cuenta va y vuelve, no se repite. */
    private val cartasDichas = HashSet<String>()

    /** Lo que hay que calcular de uno, leído en el hilo de las sesiones. */
    private class CuentaDeCartas(val de: SuBuild, val build: roidle.nucleo.Build, val con: List<Any?>, val armaConMotor: Boolean, val armaPorCambiar: Boolean, val en: Long)

    /** Si a [u], que farmea sus cartas, le falta el cálculo de las de su build. Con la mochila sin llegar, solo en sus primeros 2 min. */
    private fun faltaCalcular(u: SuBuild, ahora: Long): Boolean =
        u.build != null && u.clave.isNotEmpty() && !Registro.cartasDeBuild.containsKey(u.clave) && (u.mochila.isNotEmpty() || ahora - u.desde < 2 * 60_000L)

    /**
     * Las cartas de la build que se le eligió a cada personaje y acabarían puestas (v1.384, [roidle.nucleo.CartasDeBuild]; Angel: «Para que busquen de
     * acuerdo a la build [que] se selecciono a cada personaje»), con «Farmear cartas» encendido para él. Se miran cada 10 s y se calculan, fuera de
     * este hilo, al cambiar su build, su nivel, su clase, lo que lleva o lo que guarda de su build, y cada 10 min (lo que vale cada bono se va
     * midiendo). Sin su mochila todavía no: parecería que le faltan todas.
     */
    private fun revisarCartasDeBuild() {
        val ahora = System.currentTimeMillis()
        val d = Registro.datos
        soltarLasQueEsperan()
        val faltan = ArrayList<CuentaDeCartas>()
        for (u in listOfNotNull(principalEnLaApp()?.let { suBuild() }) + companeros.map { suBuild(it.a) }) {
            if (u.clave.isEmpty()) continue
            val build = u.build
            if (build == null || !haceSolo("cartas", u.nombre)) { Registro.cartasDeBuild.remove(u.clave); cartasDeBuildCon.remove(u.clave); continue }
            if (u.nivel <= 0 || u.mochila.isEmpty()) continue
            // La del arma que ya no cambia la elige el motor ([revisarCartasDeArma]); si dijo que ninguna le suma, la de la build.
            val armaConMotor = Autopiloto.fueraDeLaBuild && haceSolo("equipo", u.nombre) && Registro.cartasDeArma[u.clave]?.sirven?.isEmpty() != true
            // Con «Comprar y refinar equipo» apagado para él nadie le cambia el arma: la que lleva se queda.
            val armaPorCambiar = haceSolo("equipo", u.nombre) && Autopiloto.armaPorCambiar(u.nombre)
            val piezas = roidle.nucleo.EquipoDeBuild.deAhoraEnAdelante(build, u.nivel)
            val cartas = build.equipoCompleto.flatMap { f -> f.cartas.map { it.item } }.toSet()
            // Sin la munición: baja con cada tiro.
            val lleva = u.mochila.filter { if (it.equipado) it.puesto != roidle.nucleo.RanuraDeBuild.MUNICION.mascara.toLong() else it.itemId in piezas || it.itemId in cartas }
                .map { listOf(it.itemId, if (it.itemId in cartas) it.cantidad else 1, it.refino, it.cartasPuestas, if (it.equipado) it.puesto else 0L) }
            val con = listOf<Any?>(build.id, u.nivel, u.clase, armaConMotor, armaPorCambiar, lleva)
            val antes = cartasDeBuildCon[u.clave]
            if (antes == null || antes.first != con || ahora - antes.second !in 0L until CARTAS_DE_BUILD_MS) faltan += CuentaDeCartas(u, build, con, armaConMotor, armaPorCambiar, ahora)
        }
        if (faltan.isEmpty() || calculandoCartasDeBuild) return
        val h = hilo ?: return
        calculandoCartasDeBuild = true
        val pedido = Runnable {
            val hechas = faltan.map { x ->
                x to try {
                    roidle.nucleo.CartasDeBuild.elegir(x.build, x.de.nivel, roidle.nucleo.DirectorDeEquipo.claseDe(x.de.clase), x.de.mochila, d, x.armaConMotor, x.armaPorCambiar, x.en)
                } catch (e: Throwable) {
                    Registro.anotar("[${x.de.nombre}] Cartas: no pude calcular las de su build (${e.javaClass.simpleName}); por ahora, las del Álbum.")
                    roidle.nucleo.CartasDeBuild.Eleccion()
                }
            }
            if (!alHilo(h) { calculandoCartasDeBuild = false; aplicarCartasDeBuild(hechas) }) calculandoCartasDeBuild = false
        }
        try { calculoPropio.execute(pedido) } catch (e: java.util.concurrent.RejectedExecutionException) { calculandoCartasDeBuild = false }
    }

    /**
     * Lo calculado por [revisarCartasDeBuild], en el hilo de las sesiones. La que se caza ahora no se suelta porque la cuenta nueva la quite por poco
     * ([roidle.nucleo.CartasDeBuild.Eleccion.sinSoltar]), salvo con otra build. Al registro, solo cuando cambia lo que busca; y se vuelve a elegir la carta.
     */
    private fun aplicarCartasDeBuild(hechas: List<Pair<CuentaDeCartas, roidle.nucleo.CartasDeBuild.Eleccion>>) {
        val d = Registro.datos
        val seCazan = setOfNotNull(cartaActual?.first?.carta) + companeros.mapNotNull { it.objetivo?.carta }
        val cambiaron = HashSet<String>()
        fun loQueBusca(e: roidle.nucleo.CartasDeBuild.Eleccion?) = e?.buscar?.mapValues { (_, u) -> Triple(u.etapa, u.pieza, u.desde) }
        for ((x, e) in hechas) {
            val k = x.de.clave
            val antes = Registro.cartasDeBuild[k]?.takeIf { cartasDeBuildCon[k]?.first?.firstOrNull() == x.build.id }
            val nueva = e.sinSoltar(antes, seCazan, roidle.nucleo.CartasDeBuild.lePide(x.build, x.de.nivel, x.de.mochila, d), x.de.mochila, x.en)
            cartasDeBuildCon[k] = x.con to x.en
            Registro.cartasDeBuild[k] = nueva
            if (loQueBusca(antes) == loQueBusca(nueva)) continue
            cambiaron += k
            if (nueva.buscar.isEmpty()) continue
            val texto = "[${x.de.nombre}] Cartas: de su build, ${roidle.nucleo.CartasDeBuild.texto(nueva.buscar.values, emptyMap(), d)}."
            if (cartasDichas.add(texto)) Registro.anotar(texto)
        }
        reelegirCartas(cambiaron)
    }

    /**
     * Cambió lo que buscan [cuales] (por nombre en minúsculas) para su equipo: se elige otra vez la carta, ya; el grupo, el grupo aparte de una de ellas o
     * ella sola. Lo que caza antes que las cartas (el equipo, el pase) sigue.
     */
    private fun reelegirCartas(cuales: Set<String>) {
        if (cuales.isEmpty()) return
        fun es(c: Companero) = c.a.nombre.trim().lowercase() in cuales
        companeros.filter { it.a.independiente && conQuienesLoSuyo(it).any { c -> es(c) } }.forEach { c ->
            if ((c.objetivo?.tipo ?: roidle.nucleo.CazaPorSuCuenta.Tipo.CARTAS) == roidle.nucleo.CazaPorSuCuenta.Tipo.CARTAS) c.objetivoEn = 0L
        }
        if (laPrincipal().trim().lowercase() in cuales || companeros.any { conElGrupo(it) && es(it) }) principalEnLaApp()?.let { pasear(it) }
    }

    /** Quien ya no farmea cartas (lo apagaste, o no elige él dónde cazar) no tiene ninguna esperando ([Registro.cartasQueEsperan]). */
    private fun soltarLasQueEsperan() {
        if (Registro.cartasQueEsperan.isEmpty()) return
        val eligen = companeros.filter { it.a.independiente && conQuienesLoSuyo(it).any { c -> haceSolo("cartas", c.a.nombre) } }.map { it.a.quien() }.toMutableSet()
        if (principalEnLaApp() != null && alguienDelGrupo("cartas")) eligen += ""
        Registro.cartasQueEsperan.keys.retainAll(eligen)
    }

    /** Las cartas de la build de alguno que ya se dijo que no se pueden buscar todavía. */
    private val cartasQueEsperanDichas = HashSet<String>()

    /**
     * Las de la build que irían antes que la elegida y todavía no se pueden buscar, y por qué: en el informe y, la primera vez de cada una, al registro.
     * [quien]: quien elige por su cuenta (él solo o con su grupo); vacío, el grupo de la principal.
     */
    private fun lasQueEsperan(quien: String, saltadas: List<roidle.nucleo.PilotoDeCartas.Saltada>, conNombres: Boolean = true) {
        val d = Registro.datos
        if (saltadas.isEmpty()) Registro.cartasQueEsperan.remove(quien) else Registro.cartasQueEsperan[quien] = roidle.nucleo.PilotoDeCartas.porQueNo(saltadas, d, conNombres)
        val nuevas = saltadas.filter { cartasQueEsperanDichas.add("$quien|${it.carta}") }
        if (nuevas.isNotEmpty()) Registro.anotar((if (quien.isEmpty()) "" else "[$quien] ") + "Cartas: " + roidle.nucleo.PilotoDeCartas.porQueNo(nuevas, d, conNombres).replaceFirstChar { it.lowercase() })
    }

    /** Lo que se calculó de las pociones de velocidad de cada uno: con qué (mapa, nivel, arma), cuándo y qué salió. */
    private val velocidadCalculada = java.util.concurrent.ConcurrentHashMap<String, Triple<List<Any?>, Long, roidle.nucleo.PocionesDeVelocidad.Eleccion?>>()

    /**
     * Las pociones de velocidad (v1.341): a la sesión de cada personaje le dice cuáles le convienen en su mapa ([PocionesDeVelocidad.elegir],
     * con el motor de caza y lo que vale su zeny). Se vuelve a calcular al cambiar de mapa, de nivel o de arma, y cada 10 min. En la ciudad
     * sigue lo último: así se compran en el viaje a la tienda. Quien solo apoya y con el interruptor apagado, ninguna.
     */
    private fun revisarVelocidad() {
        val ahora = System.currentTimeMillis()
        val d = Registro.datos
        val precios = Registro.tiendaDelMandado()?.items.orEmpty()
        fun elegir(s: Sesion, nombre: String, mapa: String, clase: Int?, apoya: Boolean, luchador: () -> roidle.nucleo.Luchador?,
                   medir: (roidle.nucleo.Luchador) -> roidle.nucleo.Rendimiento?): roidle.nucleo.PocionesDeVelocidad.Eleccion? {
            val k = nombre.trim().lowercase()
            if (k.isEmpty()) return null
            if (apoya || !haceSolo("velocidad", nombre)) { Registro.velocidades.remove(k); velocidadCalculada.remove(k); return null }
            // La que el juego dijo que no puede tomar (v1.345) no cuenta más: se elige otra vez en su mapa y, hasta entonces, no compra ninguna.
            val noSirven = s.velocidadQueNoSirve
            if (Registro.quitarVelocidadQueNoPuede(nombre, noSirven)) velocidadCalculada.remove(k)
            val antes = velocidadCalculada[k]
            if (Registro.esMapaDeCaza(mapa) != true) return antes?.third
            val l = luchador() ?: return antes?.third
            val clave = listOf<Any?>(mapa.substringBefore('@'), l.nivel, l.armaTipo, l.clase, noSirven)
            if (antes != null && antes.first == clave && ahora - antes.second in 0L until 600_000L) return antes.third
            val e = roidle.nucleo.PocionesDeVelocidad.elegir(l, roidle.nucleo.AjustesDelJuego.clase(clase), Autopiloto.precioZenyDe(nombre), { precios[it] }, noSirven, medir)
            velocidadCalculada[k] = Triple(clave, ahora, e)
            if (e != null) Registro.velocidades[k] = e else Registro.velocidades.remove(k)
            if (e?.comprar?.id != antes?.third?.comprar?.id) Registro.anotar("[$nombre] Velocidad: " +
                if (e != null) "en ${d.mapas[clave[0]]?.nombre ?: mapa} le conviene la ${e.texto}." else "ninguna poción se paga sola en ${d.mapas[clave[0]]?.nombre ?: mapa}.")
            return e
        }
        sesion?.let { s ->
            s.velocidad = if (ranurasExternas != null) null else elegir(s, Registro.nombrePersonaje, Registro.mapaActual, Registro.clase,
                Autopiloto.roles[Registro.nombrePersonaje]?.rol == roidle.nucleo.Rol.APOYO, { Registro.luchador() }, { Registro.rendimientoCon(it) })
        }
        companeros.forEach { c -> c.sesion.velocidad = elegir(c.sesion, c.a.nombre, c.a.mapa, c.a.claseId, c.a.esApoyoPuro(), { c.a.luchador(d) }, { c.a.rendimientoCon(it, d) }) }
    }

    /** Con qué y cuándo se hizo la última cuenta de SP de cada uno (v1.380). */
    private val spCalculado = java.util.concurrent.ConcurrentHashMap<String, Pair<List<Any?>, Long>>()

    /**
     * Las pociones de SP de quien ataca (v1.380): la cuenta de cada uno en su mapa ([roidle.nucleo.PocionesDeSp.cuenta], con el motor de caza y lo que vale su
     * zeny), para saber cuántas comprar y si vale el viaje. Se rehace al cambiar de mapa, de nivel, de arma, de INT o de habilidades, y cada 10 min; en la
     * ciudad sigue la última: así se compran en el viaje a la tienda. Quien apoya no tiene: compra para curar, como siempre.
     */
    private fun revisarPocionesDeSp() {
        val ahora = System.currentTimeMillis()
        val d = Registro.datos
        val tienda = Registro.tiendaDelMandado()
        fun nombreDe(id: Int) = d.objeto(id)?.nombre ?: "Objeto $id"
        fun una(nombre: String, mapa: String, apoya: Boolean, spMax: Int, mochila: List<roidle.nucleo.EnMochila>, luchador: () -> roidle.nucleo.Luchador?,
                habilidades: () -> List<roidle.nucleo.HabilidadOfensiva>, medir: (roidle.nucleo.Luchador, Double) -> roidle.nucleo.Rendimiento?) {
            val k = nombre.trim().lowercase()
            if (k.isEmpty()) return
            if (apoya) { Registro.cuentasDeSp.remove(k); Registro.sinCuentaDeSp.remove(k); spCalculado.remove(k); return }
            if (spMax <= 0 || Registro.esMapaDeCaza(mapa) != true) return
            val l = luchador() ?: return
            val hab = habilidades()
            val clave = listOf<Any?>(mapa.substringBefore('@'), l.nivel, l.armaTipo, l.clase, l.atributos.int, spMax, hab.map { it.id to it.nivel }.sortedBy { it.first },
                // Las patadas del Taekwon (v1.388): las que le salen y las Protecciones que mantiene.
                l.taekwon?.let { t -> t.patadas.map { (_, h) -> h.id to h.nivel } to t.protecciones })
            val antes = spCalculado[k]
            if (antes != null && antes.first == clave && ahora - antes.second in 0L until 600_000L) return
            val id = tienda?.let { roidle.nucleo.CompraDePociones.spJusta(it, spMax) }
            val c = roidle.nucleo.PocionesDeSp.cuenta(l, hab, spMax, id, id?.let { tienda.items[it] }, Autopiloto.precioZenyDe(nombre), ::nombreDe) { sp -> medir(l, sp) }
            val previa = Registro.cuentasDeSp[k]
            spCalculado[k] = clave to ahora
            if (c == null) { Registro.cuentasDeSp.remove(k); Registro.sinCuentaDeSp += k; return }
            Registro.cuentasDeSp[k] = c; Registro.sinCuentaDeSp -= k
            if (previa == null || previa.habilidad != c.habilidad || (previa.compra == null) != (c.compra == null))
                Registro.anotar("[$nombre] SP en ${d.mapas[clave[0]]?.nombre ?: mapa}: ${roidle.nucleo.PocionesDeSp.resumen(c, mochila, ::nombreDe)}.")
        }
        if (sesion != null && ranurasExternas == null) una(Registro.nombrePersonaje, Registro.mapaActual, Autopiloto.roles[Registro.nombrePersonaje]?.rol?.let { roidle.nucleo.ConfigDeRol.apoya(it) } == true,
            Registro.spMax(), Registro.mochila, { Registro.luchador() }, { Registro.habilidadesConfiguradas().orEmpty() }) { l, sp -> Registro.rendimientoCon(l, sp) }
        companeros.forEach { c -> val a = c.a
            una(a.nombre, a.mapa, a.esApoyoPuro() || a.rol?.rol?.let { roidle.nucleo.ConfigDeRol.apoya(it) } == true, a.spMax(), a.mochila, { a.luchador(d) },
                { val usa = roidle.nucleo.LecturaCombate.ataques(a.config); a.habilidades(d).filter { it.id in usa } }) { l, sp -> a.rendimientoCon(l, d, sp) }
        }
    }

    /** Cuándo fue cada uno a la tienda solo por las pociones de velocidad (v1.341; por nombre). */
    private val viajePorVelocidad = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** ¿Va [nombre] a la tienda solo por ellas? Sin ninguna, con zeny de sobra, cada 2 h como mucho y nunca en una salida del grupo. */
    private fun vaPorVelocidad(nombre: String, zeny: Long?, mochila: List<roidle.nucleo.EnMochila>, puestos: Set<Int>, ahora: Long): Boolean {
        val k = nombre.trim().lowercase()
        if (ahora - (viajePorVelocidad[k] ?: 0L) < roidle.nucleo.PocionesDeVelocidad.PAUSA_DEL_VIAJE_MS) return false
        if (FarmeoDeEquipo.salida != null || !Registro.faltaVelocidad(nombre, zeny, mochila, puestos)) return false
        viajePorVelocidad[k] = ahora
        return true
    }

    /** Un intento de refino pedido a mano (v1.201): null si salió a la forja; si no, por qué no (en palabras). */
    private fun refinarAMano(ranura: Int?, indice: Int): String? {
        val c = if (ranura == null) null else companeros.firstOrNull { it.a.ranura == ranura } ?: return "no está conectado"
        val ss = c?.sesion ?: sesion?.takeIf { ranurasExternas == null } ?: return "no está conectada"
        val a = c?.a
        val mo = a?.mochila ?: Registro.mochila
        val z = (if (a != null) a.parametro("Zeny") else Registro.parametro("Zeny")) ?: return "todavía no sé cuánto zeny tiene"
        val d = Registro.datos
        val reserva = roidle.nucleo.DirectorDeEquipo.reservaReal(z, Autopiloto.reserva)
        val paso = roidle.nucleo.PlanDeRefino.aMano(indice, mo, d, z, reserva) ?: return "esa pieza ya no se refina más"
        val material = d.objeto(paso.paso.material)?.nombre ?: "el material"
        when (paso.estado) {
            roidle.nucleo.PlanDeRefino.Estado.FALTA_MATERIAL -> return "le falta $material"
            roidle.nucleo.PlanDeRefino.Estado.PURIFICAR -> return "tiene $material bruto: primero hay que purificarlo con el NPC Purificar Mineral"
            roidle.nucleo.PlanDeRefino.Estado.FALTA_ZENY -> return "no le alcanza el zeny sin tocar su reserva"
            roidle.nucleo.PlanDeRefino.Estado.LISTO -> Unit
        }
        ss.porQueNoRefina(paso)?.let { return it }
        if (!ss.iniciarRefino(paso, reserva, null, d.refino?.refinadorPos)) return "no pude empezar la visita a la forja"
        Registro.anotar("Forja [${a?.quien() ?: Registro.nombrePersonaje}]: voy a intentar ${d.objeto(paso.itemId)?.nombre ?: "#${paso.itemId}"} +${paso.paso.de} → +${paso.paso.a} (lo pediste).")
        return null
    }

    /** «Comprar y poner» pedido a mano (v1.201): una pieza en una tienda, con las reglas de la compra sola. */
    private fun comprarPieza(ranura: Int?, objeto: Int, ponerEn: Int, t: roidle.nucleo.Tienda, precio: Int) {
        val principal = ranura == null
        val c = if (principal) null else companeros.firstOrNull { it.a.ranura == ranura } ?: run { Registro.anotar("Compra: esa cuenta no está conectada."); return }
        val a = c?.a
        val ss = c?.sesion ?: sesion?.takeIf { ranurasExternas == null } ?: return
        val quien = a?.quien() ?: Registro.nombrePersonaje.ifBlank { "la que lleva el grupo" }
        val d = Registro.datos
        val nombre = d.objeto(objeto)?.nombre ?: "objeto $objeto"
        fun no(m: String) = Registro.anotar("Compra [$quien]: no compro $nombre: $m.")
        if (ss.paso != Paso.CAZANDO || !ss.protocoloEstable || ss.enMandado || ss.muerto || ss.viajando) { no("está ocupado (viajando, en otro mandado o recién conectado)"); return }
        val mo = a?.mochila ?: Registro.mochila
        val donde = ponerEn.takeIf { it != 0 } ?: d.objeto(objeto)?.equipo?.donde ?: 0
        // Si ya la tiene en la mochila, se la pone y listo.
        mo.firstOrNull { it.itemId == objeto && !it.equipado }?.let { o ->
            Registro.anotar("Compra [$quien]: ya tiene $nombre en la mochila; me la pongo.")
            ss.ponerse(o.indice, donde); return
        }
        val zeny = (if (a != null) a.parametro("Zeny") else Registro.parametro("Zeny")) ?: run { no("sin datos de su zeny"); return }
        val reserva = roidle.nucleo.DirectorDeEquipo.reservaReal(zeny, Autopiloto.reserva)
        if (precio <= 0 || zeny - precio < reserva) { no("tocaría su reserva de zeny"); return }
        val peso = if (a != null) a.parametro("Peso") else Registro.parametro("Peso")
        val pesoMax = if (a != null) a.parametro("Peso máximo") else Registro.parametro("Peso máximo")
        if (peso == null || pesoMax == null || pesoMax <= 0) { no("sin datos de su peso"); return }
        val vender: (roidle.nucleo.EnMochila) -> Boolean = if (a != null) { o -> a.sePuedeVender(o) } else { o -> Registro.sePuedeVender(o) }
        val cuanto: (roidle.nucleo.EnMochila) -> Int = { o -> Registro.cuantoVender(o, if (a != null) a.misiones else Registro.misiones) }
        val pesoVenta = Registro.pesoVendible(mo, cuanto, vender)
        if (peso - pesoVenta + (d.objeto(objeto)?.peso ?: 0) > pesoMax * 70 / 100) { no("lleva demasiado peso (pasaría del 70 %)"); return }
        val mapa = a?.mapa ?: Registro.mapaActual
        val mandado = roidle.nucleo.MandadoDeTienda(t, vender, listOf(objeto to (mo.filter { it.itemId == objeto }.sumOf { it.cantidad } + 1)), precio.toLong(),
            if (principal) ss.mapaParaVolver.ifBlank { mapa } else ss.mapaParaVolver.ifBlank { null }, if (principal) Registro.config else a?.config,
            { id -> d.objeto(id)?.peso ?: 0 }, pesoMax * 70 / 100 - peso,
            nombreDe = { id -> d.objeto(id)?.nombre ?: "objeto $id" },
            equipar = listOf(objeto to donde), reservaZeny = reserva, preciosMaximos = mapOf(objeto to precio), cuantoVender = cuanto)
        if (!ss.irDeCompras(mandado)) { no("no pudo salir de compras (ocupado)"); return }
        Registro.anotar("Compra [$quien]: voy a comprar $nombre en ${t.nombre} y me la pongo (lo pediste).")
    }

    /**
     * Para instalar sola una versión nueva (v1.204): nadie en un mandado (tienda, forja, purificación, praça, encaje, cambio de clase),
     * viajando ni en la fila de una praça. Al instalarse, Android cierra la app y la conexión se corta un momento.
     */
    private fun momentoTranquilo(): Boolean = (listOfNotNull(sesion) + companeros.map { it.sesion })
        .none { it.enMandado || it.viajando || it.turnoDePraca != null || it.filaDePraca != null }

    /** Vueltas seguidas del autopiloto que aplicaron config de combate (la siguiente le da el turno al mapa). */
    private var vueltasConConfig = 0

    /** Calcula ya, pedido desde la pantalla: con el autopiloto y el equipo apagados, solo lo que se muestra; si no, la vuelta entera. */
    private fun recalcularYa() { if (Autopiloto.modo == Autopiloto.Modo.APAGADO && !Autopiloto.progresionEquipo) Autopiloto.calcular() else revisarAutopiloto() }

    /**
     * Cada 3 min cazando: el cálculo y lo que el modo deja hacer con él. El modo decide el mapa, las pociones y las habilidades; las
     * compras de equipo van con su interruptor, con cualquier modo (v1.204: antes, fuera de «Automático», no se compraba nada aunque el
     * interruptor estuviera encendido). Con el modo apagado y el equipo apagado no se calcula solo («Recalcular ahora» sí).
     */
    private fun revisarAutopiloto() {
        if (Autopiloto.modo == Autopiloto.Modo.APAGADO && !Autopiloto.progresionEquipo) return
        // Sin la principal cazando en la app (a mano, el líder en el navegador, reconectando o detenida), el equipo de los acompañantes sigue
        // (v1.278): su plan se calcula sin ella y cada uno sale solo. Antes nadie compraba ni se ponía nada mientras tanto.
        if (Registro.paso != Paso.CAZANDO || ranurasExternas != null || sesion == null) {
            if (!Autopiloto.progresionEquipo || companeros.none { it.a.paso == Paso.CAZANDO }) return
            val h = hilo ?: return
            // Reconectando (v1.358): los de su grupo siguen con el papel que tienen con ella.
            Autopiloto.calcularSinPrincipal(vuelve = ranurasExternas == null && sesion != null && Registro.paso != Paso.DETENIDO) {
                alHilo(h) { try { progresarEquipo(if (ranurasExternas == null) sesion else null) } catch (e: Exception) { Registro.anotar("Autopiloto: ${e.message}") } }
            }
            return
        }
        Autopiloto.calcular {
            ejecutar { s ->
                if (Autopiloto.modo == Autopiloto.Modo.AUTO) {
                    if (!Autopiloto.decisionVigente() || s.configuracionPendiente || s.enMandado || s.muerto || s.viajando || s.pruebaCanalPase) {
                        // El mapa y la config de combate esperan a la vuelta siguiente (3 min); el equipo de cada uno, no (v1.278): la principal
                        // ocupada frena lo suyo y lo de los que van con ella, no lo de los que cazan aparte.
                        progresarEquipo(s)
                        return@ejecutar
                    }
                    // Uno adentro de su praça (30–60 min) no frena el cambio de mapa: está aparte (como en porQueNoProgresa). Antes
                    // la praça contaba como «ocupado» y frenaba el mapa de la principal toda la visita.
                    // Los que cazan aparte (praça, prueba de clase, mapa cerrado, nivel) no frenan el cambio de mapa del grupo (v1.200).
                    fun grupoLibre() = companeros.none { it.sesion.paso == Paso.CAZANDO && conElGrupo(it) &&
                        (it.sesion.enMandado || it.sesion.viajando || it.sesion.muerto || it.sesion.configuracionPendiente) }
                    // La vuelta anterior aplicó config: si hay un cambio de mapa pendiente, ahora va él primero (el mapa nuevo trae su
                    // propia config). Antes, una config que cambia en cada vuelta (un apoyo que pausa y reanuda sus ataques según el
                    // SP, una poción que el servidor no conserva) se aplicaba siempre primero y el mapa no cambiaba nunca.
                    if (vueltasConConfig > 0 && grupoLibre() && Autopiloto.mapaPendiente(s) && Autopiloto.automatico(s, soloMapa = true)) {
                        vueltasConConfig = 0
                        return@ejecutar
                    }
                    // Lo mismo con el equipo (compras y ponerse piezas): la vuelta siguiente a una que aplicó config le da su turno antes de
                    // otra config. Con el piloto de misiones activo el mapa no cambia, y una config que cambiaba en cada vuelta dejaba las
                    // compras sin turno toda la noche (v1.181).
                    if (vueltasConConfig > 0 && progresarEquipo(s)) { vueltasConConfig = 0; return@ejecutar }
                    // La configuración de combate precede a equipo y a cambios de mapa.
                    val combate = Autopiloto.automatico(s, soloCombate = true)
                    if (combate) {
                        vueltasConConfig++
                        // El equipo y el mapa no esperan la vuelta entera: otra revisión en 45 s (cuando la config ya se confirmó).
                        Autopiloto.estadoProgresion = "Esta vuelta aplicó primero la config de combate; el equipo y el mapa se revisan en 45 s."
                        hilo?.schedule({ try { revisarAutopiloto() } catch (e: Exception) { Registro.anotar("Autopiloto: ${e.message}") } }, 45, TimeUnit.SECONDS)
                    } else {
                        vueltasConConfig = 0
                        // El equipo ya no frena el mapa: ponerse algo no lo mueve, y un viaje a la tienda lo deja ocupado (entonces el
                        // mapa espera solo). Antes, con compras o refinos de cuatro personajes, el mapa casi nunca tenía su vuelta.
                        progresarEquipo(s)
                        if (grupoLibre()) Autopiloto.automatico(s, soloMapa = true)
                    }
                }
                else {
                    // El equipo, con su interruptor (las compras y el arma; lo demás de la mochila se lo pone ponerseDeLaMochila). Cada plan se
                    // revisa con lo suyo (su firma, su estado): la principal probando un canal frena lo suyo y lo de su grupo, no lo de los demás.
                    progresarEquipo(s)
                    // «Me pregunta»: una sugerencia nueva por vuelta, y solo esa queda como avisada: antes `filter { sugeridas.add(…) }`
                    // marcaba todas como avisadas y solo avisaba la primera (las demás no se avisaban nunca). Apagado no avisa.
                    if (Autopiloto.modo == Autopiloto.Modo.CONFIRMAR) Autopiloto.acciones.firstOrNull { it.clave !in sugeridas }?.let { a ->
                        sugeridas.add(a.clave)
                        avisar(AVISO_AUTOPILOTO, "El autopiloto sugiere algo", a.texto + " — está arriba en Inicio: tócale «Hazlo» o «Ahora no».")
                    }
                }
            }
        }
    }

    private var ultimaTienda = 0L
    private var viajeDesde = 0L

    /** Vender y reponer pociones solo: mochila ≥ 70 % o pocas pociones mientras gasta. Cada 10 min como mucho. */
    private var avisoMochilaGuardada = 0L
    private var avisoSinLugarPociones = 0L

    /**
     * Si la principal necesita la tienda (pociones, SP, peso, monedas), va y vuelve; como mucho cada 10 min. [aMano]: lo pediste («Ir a la
     * tienda»: van todos). [juntos]: lo pidió un acompañante del grupo del líder en una salida arriesgada ([tiendaConElGrupo], v1.255; [porQue],
     * lo que necesita). En una salida «arriesgada» solo por las pociones, el grupo del líder va junto y vuelve junto. True si salió.
     */
    private fun revisarTienda(s: Sesion, aMano: Boolean = false, juntos: Boolean = false, porQue: String? = null): Boolean {
        if (Registro.paso != Paso.CAZANDO || !s.protocoloEstable || s.enMandado || s.muerto || s.viajando || s.pruebaCanalPase || s.configuracionPendiente) return false
        val ahora = System.currentTimeMillis()
        if (!aMano && !juntos) {
            if (Registro.bot?.ligado != true || s.pausadoPorTi || ahora - ultimaTienda < 600_000) return false
            // Solo desde un mapa de caza (si el bot del juego va a la ciudad, la app no le corta la ida ni lo «devuelve» ahí) y
            // nunca con turno en la fila de la praça (dura 1 min: se perdía el lugar).
            if (Registro.esMapaDeCaza(Registro.mapaActual) == false || s.turnoDePraca != null) return false
            val peso = Registro.parametro("Peso"); val max = Registro.parametro("Peso máximo")
            val lleno = peso != null && max != null && max > 0 && peso * 100 / max >= 70
            val (_, quedan) = Registro.pocionesQuedan()
            if (quedan > pocionesMaxPrincipal) pocionesMaxPrincipal = quedan
            // Las gasta (v1.190, como los acompañantes): se le vieron más, el cálculo dice que bebe 1 o más por hora, o ya no le queda
            // ninguna con pociones en su lista. Antes solo contaba el cálculo (3 por hora, de ella sola): en grupo, con curas, salía
            // menos y se quedaba sin pociones sin ir nunca a reponer.
            val porHora = Registro.rendimientoActual()?.pocionesHora ?: 0.0
            val conLista = Registro.config?.let { roidle.nucleo.EditarConfig.pocionesDe(it, "pocoesHp").first.isNotEmpty() } == true
            val gasta = pocionesMaxPrincipal > quedan || porHora >= 1 || (quedan == 0 && conLista)
            // Antes de quedarse sin nada: lo de 20 min de caza (mínimo 8).
            val umbralPociones = maxOf(8, (porHora / 3).toInt())
            // Con lo que vende primero en el mismo viaje; sin zeny ni nada que vender no va (iba cada 10 min y volvía sin nada).
            // (Lo vendible se calcula solo si hace falta: esto corre con cada evento.)
            val alcanza by lazy { (Registro.parametro("Zeny") ?: 0) + Registro.valorVendible(Registro.mochila, { Registro.cuantoVender(it, Registro.misiones) }) { Registro.sePuedeVender(it) } >= 400 }
            val pocas = gasta && quedan < umbralPociones && Registro.mochila.isNotEmpty() && alcanza
            val faltaSp = Registro.necesitaSp(null, ahora) && alcanza
            // Llena de lo que guardas (cartas, materiales, lo del álbum): ir a la tienda no la vacía y se repetía cada 10 min.
            val vendible = if (lleno) Registro.pesoVendible(Registro.mochila, { Registro.cuantoVender(it, Registro.misiones) }) { Registro.sePuedeVender(it) } else 0L
            val llenoUtil = lleno && vendible * 100 / max!! >= 10
            // Las monedas de la Praça de Zeny pesan 0: sin esto se quedaban en la mochila (la noche de STRILE: 38.750 z en
            // monedas y 0 zeny para flechas).
            val monedas = roidle.nucleo.Praca.valorMonedas(Registro.mochila, Registro.datos)
            val vendeMonedas = monedas >= roidle.nucleo.Praca.VENDER_MONEDAS_DESDE
            if (lleno && !llenoUtil && ahora - avisoMochilaGuardada > 1_800_000) {
                avisoMochilaGuardada = ahora
                Registro.anotar("Mochila al ${peso!! * 100 / max!!}%, pero lo que se puede vender pesa solo el ${vendible * 100 / max}%: no voy a la tienda por eso (lo demás lo guardas; revisa en BOT qué guardar" +
                    (if (Preferencias.armazemAutomatico(this)) "; lo que no usa lo lleva al almacén de la Kafra" else "") + ").")
            }
            val rapidas = !llenoUtil && !pocas && !faltaSp && !vendeMonedas && !lleno &&
                vaPorVelocidad(Registro.nombrePersonaje, Registro.parametro("Zeny"), Registro.mochila, Registro.estados.keys, ahora)
            if (!llenoUtil && !pocas && !faltaSp && !vendeMonedas && !rapidas) return false
            // Solo por pociones y sin lugar para una tanda útil ni vendiendo lo vendible: no va (volvía sin nada cada 10 min).
            if (!llenoUtil && !vendeMonedas && !rapidas) {
                val vendiblePeso = if (lleno) vendible else Registro.pesoVendible(Registro.mochila, { Registro.cuantoVender(it, Registro.misiones) }) { Registro.sePuedeVender(it) }
                if (!Registro.cabenPociones(peso, max, vendiblePeso, if (pocas) Registro.pocionesQuedan().first else 505)) {
                    if (ahora - avisoSinLugarPociones > 1_800_000) {
                        avisoSinLugarPociones = ahora
                        Registro.anotar("Me quedan pocas pociones, pero con la mochila al ${peso!! * 100 / max!!}% (casi todo lo que guardas) no cabe una tanda: no voy a la tienda por eso. Revisa en BOT qué guardar.")
                    }
                    return false
                }
            }
            Registro.anotar(if (llenoUtil) "Mochila al ${peso!! * 100 / max!!}%: voy a vender y a reponer pociones." else if (pocas) "Quedan $quedan pociones: voy a reponer."
                else if (faltaSp) "Me quedan pocas pociones de SP: voy a reponer."
                else if (rapidas) "Sin pociones de velocidad: voy por ${Registro.velocidadDe(Registro.nombrePersonaje)?.comprar?.nombre}." else "Llevo ≈ ${"%,d".format(monedas)} z en monedas de la Plaza de Zeny: voy a venderlas (y a reponer pociones).")
        }
        val plan = Registro.planDeTienda(volverA = s.mapaParaVolver) ?: run { ultimaTienda = ahora; Registro.anotar("No encontré una tienda para las pociones."); return false }
        ultimaTienda = ahora
        // Pedido a mano («Ir a la tienda»): van todos los del grupo, no solo los que ya la necesitan (v1.190).
        if (aMano) tiendaATodosHasta = ahora + 60_000
        // En una salida «arriesgada» solo por las pociones (v1.255) el grupo del líder va junto y vuelve junto: cada uno, al terminar de
        // comprar, espera junto al NPC a los que siguen comprando. Antes el tanque iba solo y los demás seguían cazando sin él.
        val salida = salidaArriesgada()?.takeIf { sa -> Registro.mapaActual == sa.mapa && companeros.any { conElLiderEnLaSalida(it, sa) } }
        val viaje = salida?.let { roidle.nucleo.TiendaEnGrupo() }
        if (viaje != null) {
            val yo = nombrePrincipal.ifBlank { "la que lleva el grupo" }
            viaje.sumar(yo) { s.comprandoEnTienda }
            plan.esperarA = { viaje.aQuienEspera(yo) }
        }
        tiendaEnGrupo = viaje
        tiendaJuntosHasta = if (viaje != null) ahora + 60_000 else 0L
        if (salida != null) Registro.anotar(roidle.nucleo.TiendaEnGrupo.texto(salida, Registro.datos, porQue))
        if (!s.irDeCompras(plan)) { tiendaEnGrupo = null; tiendaJuntosHasta = 0L; return false }
        return true
    }

    /** Con qué cuenta entró la principal (v1.377: la guardada en su lugar puede cambiar mientras sigue conectada). */
    @Volatile private var cuentaPrincipal: roidle.nucleo.Cuenta? = null

    /**
     * Lo que el juego dice de los personajes de [cuenta] (v1.377; juega [nombre]), guardado con ella: así se la ve por su personaje, su clase y su nivel
     * también sin conectar, en Cuentas y grupos, en los perfiles y en la lista para copiar ([Credenciales.quienEs]).
     */
    private fun anotarQuienEs(cuenta: roidle.nucleo.Cuenta?, nombre: String, e: Evento) {
        val u = cuenta?.usuario?.ifBlank { null } ?: return
        try {
            when (e) {
                is Evento.Personajes -> Credenciales.anotarPersonajes(this) { it.conLista(u, e.lista, e.entera) }
                is Evento.Ficha -> Credenciales.anotarPersonajes(this) { it.conFicha(u, e.personaje) }
                is Evento.Parametro -> if (e.nombre == "Nivel base") Credenciales.anotarPersonajes(this) { it.conNivel(u, nombre, e.valor.toInt()) }
                else -> Unit
            }
        } catch (x: Exception) { Registro.anotar("Cuentas: no pude guardar quién es ${nombre.ifBlank { "una cuenta" }} (${x.javaClass.simpleName}).") }
    }

    private fun alEvento(e: Evento) {
        Registro.aplicar(e)
        anotarQuienEs(cuentaPrincipal, Registro.nombrePersonaje, e)
        if (e is Evento.Ficha) { nombrePrincipal = e.personaje.nombre; sesion?.let { if (Preferencias.pausado(this, e.personaje.nombre)) it.pausadoPorTi = true }
            // Las muertes aprendidas por mapa son de quien caza (v1.200): con otro principal (otro perfil), se olvidan.
            if (e.personaje.nombre.trim().toIntOrNull() == null && Preferencias.duenoDeLaMemoria(this, e.personaje.nombre.trim())) {
                Registro.anotar("Ahora lleva el grupo ${e.personaje.nombre}: olvido las muertes por mapa de la anterior (eran de su nivel y su equipo); lo medido de EXP, botín y ritmo se queda.")
                revisarAutopiloto()
            }
            aplicarGrupo(); sesion?.let { aplicarBuild(it, e.personaje, true) } }
        sesion?.let { s ->
            // Cuánto tarda de verdad cada viaje a la tienda (para descontarlo en los cálculos).
            val ahora = System.currentTimeMillis()
            // Solo los viajes a la tienda (no el refinador ni la purificación): miden cuánto tarda reponer.
            if (s.tiendaDelMandado != null && viajeDesde == 0L) { viajeDesde = ahora; acompananteATienda(s) }
            // El viaje del grupo en la salida arriesgada (v1.255): el del grupo del líder que no pudo salir con los demás (una config a medio
            // guardar) sale apenas puede, mirándolo cada 5 s durante el primer minuto.
            else if (s.tiendaDelMandado != null && tiendaEnGrupo != null && ahora < tiendaJuntosHasta && ahora - tiendaJuntosMirado >= 5_000L) {
                tiendaJuntosMirado = ahora; acompananteATienda(s, soloJuntos = true)
            }
            if (!s.enMandado && Registro.tiendaEnCurso && viajeDesde > 0) { Autopiloto.registrarViaje((ahora - viajeDesde) / 1000.0); Preferencias.guardarAutopiloto(this); viajeDesde = 0 }
            Registro.tiendaEnCurso = s.enMandado
            Registro.mandadoTexto = ocupacionDe(s, null)
            if (e is Evento.Parametro || e is Evento.Mochila) revisarTienda(s)
        }
        when (e) {
            is Evento.CambioDePaso -> lado.enCurso(textoDeNotificacion())
            is Evento.Abate -> { sesion?.let { verificarEventoPase(nombrePrincipal,it,e) }; if (e.total % 10 == 0) lado.enCurso(textoDeNotificacion()) }
            is Evento.Bot -> {
                // Cambió la config de la principal (p. ej. los monstruos ignorados): reconfigurar a los acompañantes ya.
                if (e.estado.config != null) companeros.forEach { it.configurarPronto = true }
                if (e.estado.tipo == "resposta") lado.enCurso(textoDeNotificacion())
                vigilarBot(e.estado)
            }
            is Evento.Recogido -> Registro.objetoBuscado?.takeIf { it == e.itemId }?.let {
                // Como mucho un aviso cada 5 min por objeto: juntando 30 de una misión sonaba con cada uno.
                val ahoraO = System.currentTimeMillis()
                if (ahoraO - (avisoObjetoEn[it] ?: 0L) < 5 * 60_000L) return@let
                avisoObjetoEn[it] = ahoraO
                val nombre = Registro.datos.objeto(it)?.nombre ?: "el objeto"
                avisar(AVISO_OBJETO, "¡Cayó $nombre!", "Lo recogió el bot en ${Registro.mapaActual}. Llevas ${Registro.lineasBotin().firstOrNull { l -> l.itemId == it }?.cantidad ?: e.cantidad}.")
            }
            is Evento.Parametro -> {
                vigilarParametros()
                // Al subir de nivel, el autopiloto vuelve a mirar mapa, equipo y ruta.
                if (e.nombre == "Nivel base") { if (nivelVisto in 1 until e.valor) revisarAutopiloto(); nivelVisto = e.valor }
            }
            is Evento.Misiones -> if (!e.nuevas) sesion?.let { pilotear(it) }
            is Evento.MisionRechazada -> { Registro.piloto.rechazada(e.id, e.motivo, System.currentTimeMillis()); solaRechazada(sesion, e.id) }
            is Evento.Muerte -> sesion?.let { alMorir(it, e.mapa) }
            is Evento.SacadoDelGrupo -> Preferencias.guardarSacado(this, e.nombre)
            is Evento.Codex -> alCodex(e)
            is Evento.Pase -> sesion?.let { verificarEventoPase(nombrePrincipal,it,e); pasear(it) }
            is Evento.MapaActual -> sesion?.let { pilotear(it); sincronizarTodos(forzar = true); pasear(it) }
            // La principal: su preferencia en el grupo según su papel, de nuevo si cambió el grupo.
            is Evento.Grupo -> sesion?.let { s ->
                // La principal líder: quién falta en su grupo y por qué, para el diagnóstico (v1.210), o por qué todavía no lo tiene (v1.285).
                s.quienFaltaEnElGrupo()?.let { f -> Registro.faltanEnGrupo = f }
                s.porQueNoHayGrupo()?.let { t -> Registro.grupoSinArmar = t }
                val rol = Autopiloto.roles[Registro.nombrePersonaje]?.rol ?: return@let
                val firma = firmaDe(e.estado, rol.avanza)
                if (e.estado.enGrupo && firma != firmaPreferenciaPrincipal) { firmaPreferenciaPrincipal = firma; s.preferenciaDeGrupo(rol.avanza) }
            }
            is Evento.Historia -> sesion?.let { pilotear(it) }
            // Lo que el juego dijo de la cuenta (v1.267): otro entró con ella, la contraseña ya no sirve, la bloqueó… Jugándola a mano, que
            // otro entre con ella es lo esperado (eres tú).
            is Evento.AlertaDeCuenta -> if (e.tipo != roidle.nucleo.TipoDeAlerta.OTRO_LUGAR || aMano.principal.isBlank())
                alertaDeCuenta(e, quienDe(nombrePrincipal, Credenciales.leer(this)), null)
            is Evento.Detenida -> when {
                // La soltó «Jugar a mano»: los acompañantes siguen.
                aMano.principal.isNotBlank() -> Unit
                // Entraste con ella desde el navegador sin tocar el botón: queda a mano igual (no se insiste ni se para todo).
                sesion?.expulsadaDesdeOtroLugar == true -> {
                    Registro.anotar("Entraste con ${Registro.nombrePersonaje.ifBlank { "la que lleva el grupo" }} desde otro lugar: la dejo a mano; toca «Volver al automático» cuando termines.")
                    soltarPrincipal(yaDesconectada = true)
                }
                else -> detenerTodo(null)
            }
            else -> Unit
        }
    }

    // ── Cambio de clase ─────────────────────────────────────────────────────────────────────────

    private val proximaRevisionClase = HashMap<String, Long>()
    private val avisosDeClase = HashMap<String, String>()
    private val mandadosDeClaseVistos = java.util.Collections.newSetFromMap(java.util.WeakHashMap<roidle.nucleo.MandadoDeClase, Boolean>())

    /**
     * Lo que toca para que [nombre] llegue a la clase siguiente de su build (solo la que elegiste tú: el cambio es definitivo).
     * Se revisa cada 30 s; null si no tocaba revisar ahora o si ya está con el Mestre.
     */
    private fun pasoDeClase(s: Sesion, nombre: String, build: roidle.nucleo.Build?): roidle.nucleo.PasoDeClase? {
        if (s.paso != Paso.CAZANDO || nombre.isBlank()) return null
        val ahora = System.currentTimeMillis()
        val clave = nombre.lowercase()
        // Cómo terminó la visita al Mestre: se avisa una vez.
        s.claseActiva?.takeIf { it.terminado && mandadosDeClaseVistos.add(it) }?.let { m ->
            if (m.exito) { avisar(AVISO_CLASE, "$nombre ahora es ${m.destino.nombreEs}", "Cambió de clase con el Maestro y sigue con su build."); Registro.cambioDeClase[clave] = "Ya es ${m.destino.nombreEs}." }
            else {
                // Lo que dijo el Maestro, en el aviso mismo (v1.284; antes solo en el diagnóstico).
                val dijo = dijoElMaestro(m)
                avisar(AVISO_CLASE, "$nombre no cambió de clase", m.motivo.replaceFirstChar { it.uppercase() } + "." +
                    (if (dijo.isNotBlank()) " El Maestro dijo: «$dijo»." else "") + " Lo vuelvo a intentar más tarde.")
                Registro.cambioDeClase[clave] = "No cambió: ${m.motivo}." + (if (dijo.isNotBlank()) " El Maestro dijo: «$dijo»." else "")
            }
        }
        s.claseActiva?.takeIf { !it.terminado }?.let { Registro.cambioDeClase[clave] = "Con el Maestro para ser ${it.destino.nombreEs}."; return null }
        if (ahora < (proximaRevisionClase[clave] ?: 0L)) return null
        proximaRevisionClase[clave] = ahora + 30_000
        // La clase real (v1.185: con las trascendidas por su nombre, para el renacimiento y el camino trascendido).
        val clase = roidle.nucleo.Trascendidas.nombre(s.claseActual)
        val tuya = build != null && Preferencias.build(this, nombre) == build.id && Preferencias.buildElegidaPorTi(this, nombre)
        // Con los puntos de habilidad sin gastar (v1.284), si el cambio los pide, espera a gastarlos antes de ir con el Maestro.
        val paso = roidle.nucleo.PlanDeClase.decidir(build, tuya, clase, s.nivelClase, s.nivelBaseActual, s.marcoDeClase(), Registro.datos.clases, s.destinosDeClase,
            s.puntosDeHabilidad)
        // Las segundas clases (y el Justiceiro y el Ninja) piden gastar todos los puntos de habilidad: con el nivel de clase listo,
        // la sesión gasta los que la build ya no pide (si no, el Mestre no la cambiaba y se esperaba para siempre). v1.284: también si lo
        // pide el Marco del servidor.
        s.gastarPuntosParaCambio = tuya && roidle.nucleo.PlanDeClase.pideGastarPuntos(build, clase, s.nivelClase, Registro.datos.clases, s.marcoDeClase())
        // En la última clase de la build que elegiste, los puntos de habilidad que la build ya no pide van a las útiles (v1.200).
        s.gastarPuntosSobrantes = tuya && roidle.nucleo.PlanDeClase.esLaUltima(build, clase)
        // Mientras hace la prueba o va con el Mestre, la sesión sabe a qué clase va: si el servidor abre solo el diálogo del Mestre
        // (al entregar la prueba lleva con él), lo contesta. Antes ese diálogo se quedaba abierto y había que entrar a aceptar.
        s.claseEsperada = when (paso) {
            is roidle.nucleo.PasoDeClase.IrAlMestre -> paso
            is roidle.nucleo.PasoDeClase.Prueba -> esperadaDe(build, clase)
            else -> null
        }
        s.claseOtras = if (clase != null && s.claseEsperada != null) roidle.nucleo.PlanDeClase.otras(clase, s.claseEsperada!!.destino.id, Registro.datos.clases) else emptyList()
        Registro.cambioDeClase[clave] = when (paso) {
            is roidle.nucleo.PasoDeClase.Nada -> if (Registro.cambioDeClase[clave]?.startsWith("Ya es ") == true) Registro.cambioDeClase[clave]!! else ""
            is roidle.nucleo.PasoDeClase.FaltaBuild -> paso.texto
            is roidle.nucleo.PasoDeClase.Esperar -> paso.texto
            is roidle.nucleo.PasoDeClase.Prueba -> Registro.cambioDeClase[clave]?.takeIf { it.startsWith("Prueba") } ?: "Prueba para ${paso.destino}: «${Registro.tr.texto(paso.titulo)}»."
            is roidle.nucleo.PasoDeClase.IrAlMestre -> "Prueba lista: toca ir con el Maestro para ser ${paso.destino.nombreEs}."
        }
        if (paso is roidle.nucleo.PasoDeClase.FaltaBuild && avisosDeClase[clave] != paso.texto) {
            avisosDeClase[clave] = paso.texto; avisar(AVISO_CLASE, "$nombre: elige su build", paso.texto)
        }
        // Va a renacer (v1.279): mientras tanto no se sube al Peco Peco (el juego pide bajarse antes). Solo si el renacimiento ya está
        // disponible y la build que elegiste sigue por él (si no, se queda montada en su última clase).
        s.noMontar = tuya && paso !is roidle.nucleo.PasoDeClase.Nada && paso !is roidle.nucleo.PasoDeClase.FaltaBuild &&
            s.marcoDeClase()?.troca?.let { it.renacer && it.estado == "disponivel" } == true
        // Para renacer el servidor pide bajarse del Peco (v1.200): se baja sola, como con el botón «Desmontar» del juego (cada 2 min
        // como mucho). El carro y el halcón no: quitarlos obliga a volver a alquilarlos; eso lo dice la espera y lo decides tú.
        if (paso is roidle.nucleo.PasoDeClase.Esperar && tuya) s.marcoDeClase()?.troca?.takeIf { t -> t.renacer && t.faltas.any { f -> pideDesmontar(f) } }?.let {
            if (ahora - (desmontadoEn[clave] ?: 0L) >= 120_000) { desmontadoEn[clave] = ahora; s.desmontar(); Registro.anotar("[$nombre] Para renacer: me bajo del Peco Peco.") }
        }
        return paso
    }

    /** Lo último que dijo el Maestro en la visita [m] (y su menú o la pregunta del juego), como en el juego en español (v1.284). */
    private fun dijoElMaestro(m: roidle.nucleo.MandadoDeClase): String = m.dialogo.takeLast(3).joinToString(" / ") { l ->
        val (pre, t) = listOf("Menú: ", "Pregunta: ").firstOrNull { l.startsWith(it) }?.let { it to l.removePrefix(it) } ?: ("" to l)
        pre + (if (pre == "Menú: ") t.split(" | ").joinToString(" | ") { Registro.tr.texto(it) } else Registro.tr.texto(t))
    }

    /** Cuándo se pidió bajarse del Peco para renacer, por personaje. */
    private val desmontadoEn = java.util.concurrent.ConcurrentHashMap<String, Long>()
    /**
     * Una falta del renacimiento que pide bajarse de la montura («Desmonte do Peco Peco», «Saia da montaria»…). No si también habla del
     * carro o del halcón: sin Peco, ese mismo pedido quita el carro.
     */
    private fun pideDesmontar(falta: String): Boolean = roidle.nucleo.sinAcentos(falta).let { f ->
        ("peco" in f || "montaria" in f || "montad" in f || "desmont" in f) && "carr" !in f && "falc" !in f
    }

    /** El cambio que espera con la prueba en curso: la clase siguiente de la build, con su Mestre (de la enciclopedia del juego). */
    private fun esperadaDe(build: roidle.nucleo.Build?, clase: String?): roidle.nucleo.PasoDeClase.IrAlMestre? {
        build ?: return null; clase ?: return null
        val sig = roidle.nucleo.PlanDeClase.siguiente(build, clase) ?: return null
        val d = Registro.datos.clases.values.firstOrNull { roidle.nucleo.PlanDeClase.igual(it.id, sig) } ?: return null
        val m = d.troca?.mestre ?: return null
        return roidle.nucleo.PasoDeClase.IrAlMestre(d, d.nombre, m, m.nombre, m.mapa, null)
    }

    /**
     * Empieza la visita al Mestre (tras un intento fallido espera 30 min, 1 h, 2 h; tras tres seguidos, 6 h). Devuelve false
     * mientras espera por un fallo (el acompañante vuelve con el grupo mientras tanto).
     */
    private fun irAlMestre(s: Sesion, nombre: String, paso: roidle.nucleo.PasoDeClase.IrAlMestre): Boolean {
        val ahora = System.currentTimeMillis()
        if (s.claseFallos > 0) {
            // 10 min tras el primer intento fallido (antes 30), luego 30 y 60; desde el cuarto, cada 6 h.
            val espera = when (s.claseFallos) { 1 -> 10 * 60_000L; 2 -> 30 * 60_000L; 3 -> 60 * 60_000L; else -> 6 * 3_600_000L }
            if (ahora - s.claseFalloEn < espera) {
                val dijo = s.claseActiva?.let { dijoElMaestro(it) }.orEmpty()
                Registro.cambioDeClase[nombre.lowercase()] = "No cambió de clase (${s.claseActiva?.motivo ?: "sin motivo"}" + (if (dijo.isNotBlank()) "; el Maestro dijo: «$dijo»" else "") +
                    "); lo vuelvo a intentar en ${(espera - (ahora - s.claseFalloEn)) / 60_000 + 1} min."
                return false
            }
        }
        val clase = roidle.nucleo.Trascendidas.nombre(s.claseActual) ?: return true
        val otras = roidle.nucleo.PlanDeClase.otras(clase, paso.destino.id, Registro.datos.clases)
        val porQue = s.iniciarCambioDeClase(paso, otras)
        if (porQue == null) { Registro.cambioDeClase[nombre.lowercase()] = "Con el Maestro para ser ${paso.destino.nombreEs}."; avisar(AVISO_CLASE, "$nombre va con el Maestro", "Va a ser ${paso.destino.nombreEs} (la clase de su build).") }
        else Registro.cambioDeClase[nombre.lowercase()] = "Listo para ser ${paso.destino.nombreEs}; espero ($porQue)."
        return true
    }

    /** Los monstruos que viven en [mapa] (con o sin canal) y cuántos de cada uno, sin los que ignora su bot ([config]). */
    private fun monstruosDe(mapa: String, config: org.json.JSONObject?): List<Pair<roidle.nucleo.MonstruoInfo, Int>> {
        val evitar = config?.let { roidle.nucleo.EditarConfig.evitadosDe(it).toSet() } ?: emptySet()
        return Registro.datos.mapas[roidle.nucleo.Lugar.base(mapa)]?.spawn.orEmpty()
            .mapNotNull { (id, n) -> Registro.datos.monstruo(id, mapa)?.takeIf { id !in evitar }?.let { it to n } }
    }

    // ── Lo que se hace solo: la Jornada, los contratos listos del tablero y las páginas del Álbum (v1.185, v1.214) ────────────

    /** (sesión, acción, misión) → cuándo se pidió: la misma, una vez cada 2 min. */
    private val solasPedidas = java.util.concurrent.ConcurrentHashMap<String, Long>()
    /** (sesión, acción, misión) → cuántas veces seguidas el servidor no la dejó: la espera se duplica (30 min, 1 h… hasta 6 h). */
    private val solasRechazos = java.util.concurrent.ConcurrentHashMap<String, Int>()

    private fun claveSola(s: Sesion, acao: String, id: String) = "${System.identityHashCode(s)}:$acao:$id"

    /**
     * El servidor rechazó [id] en la sesión [s]: si era algo que se hace solo (recibir la Jornada o un contrato, aceptar o finalizar una
     * página del Álbum), no se vuelve a pedir enseguida (v1.212: antes se pedía cada 2 min para siempre, con dos líneas en el registro
     * cada vez, si el servidor la seguía dando por lista).
     */
    private fun solaRechazada(s: Sesion?, id: String) {
        s ?: return
        for (acao in listOf("receber", "aceitar")) {
            val k = claveSola(s, acao, id)
            if (solasPedidas.containsKey(k)) solasRechazos.merge(k, 1, Int::plus)
        }
    }

    /**
     * Lo que se hace solo, sin pasar por el piloto de misiones ([roidle.nucleo.MisionesSolas]): recibir los contratos del tablero listos
     * (siguen ocupando su vaga hasta recibirlos; con «Upar com o Quadro» el juego acepta el siguiente) y las páginas del Álbum de Memorias
     * (aceptarlas en cuanto caen y finalizarlas). Lo que está en la cola del piloto lo hace el piloto. La Jornada ya no (v1.275): la paga el
     * juego al completarla y el servidor rechazaba «receber».
     */
    private fun misionesSolas(s: Sesion, lista: roidle.nucleo.ListaDeMisiones?, paso: Paso, prefijo: String, cola: Collection<String>) {
        if (paso != Paso.CAZANDO || s.enMandado) return
        val ahora = System.currentTimeMillis()
        val pendientes = roidle.nucleo.MisionesSolas.pendientes(lista, cola)
        // Lo que ya no está pendiente (se recibió o se aceptó) olvida sus rechazos.
        val prefijoSesion = "${System.identityHashCode(s)}:"
        solasRechazos.keys.removeIf { k -> k.startsWith(prefijoSesion) && pendientes.none { (acao, m) -> claveSola(s, acao, m.id) == k } }
        fun espera(k: String) = solasRechazos[k]?.let { n -> minOf(30 * 60_000L shl (n - 1).coerceAtMost(4), 6 * 60 * 60_000L) } ?: 120_000L
        val (acao, m) = pendientes.firstOrNull { (acao, m) -> val k = claveSola(s, acao, m.id); (solasPedidas[k] ?: 0L) < ahora - espera(k) } ?: return
        solasPedidas[claveSola(s, acao, m.id)] = ahora
        Registro.anotar(prefijo + roidle.nucleo.MisionesSolas.texto(acao, m))
        s.misionV2(acao, m.id)
    }

    // ── Cursos del Eden ─────────────────────────────────────────────────────────────────────────

    private var edenRevisadoEn = 0L

    /** La principal: los cursos del Eden que tocan (listos, en curso o el sugerido para su nivel) van al piloto de misiones. */
    private fun edenPrincipal(s: Sesion) {
        val ahora = System.currentTimeMillis()
        // Cada 15 s (antes 60): entre un curso y el siguiente no se pierde el minuto.
        if (s.paso != Paso.CAZANDO || ahora - edenRevisadoEn < 15_000) return
        edenRevisadoEn = ahora
        val lista = Registro.misiones ?: return
        val p = Registro.piloto
        for (id in roidle.nucleo.PlanDeEden.cola(lista)) if (id !in p.cola) {
            p.agregar(id); automaticasEnCola += id
            Registro.anotar("Eden: «${lista.misiones.firstOrNull { it.id == id }?.nombre ?: id}» va al piloto de misiones.")
        }
        // Después, el de cada acompañante (en orden): la principal lleva al grupo a cazarlo; nadie lo hace solo.
        for (m in edenDelGrupo()) if (m.id !in p.cola) { p.agregar(m.id); Registro.anotar("Eden: el grupo caza «${m.nombre}».") }
    }

    // ── Las misiones que el piloto toma solo (v1.275) ──────────────────────────────────────────

    private var planRevisadoEn = 0L

    /** «la Historia» o «Geleia para a Academia» entre comillas, para el registro. */
    private fun nombreParaElPlan(id: String, lista: roidle.nucleo.ListaDeMisiones) =
        if (id == roidle.nucleo.PilotoDeMisiones.HISTORIA) "la Historia" else "«${lista.misiones.firstOrNull { it.id == id }?.nombre ?: id}»"

    /**
     * Por qué suelta lo que había tomado solo: el estilo «Só itens» (la Historia), que con el nivel de [quien] ya no se puede hacer (v1.289:
     * con el grupo, su mapa no abre para el de menor nivel) o que ya no se puede aceptar.
     */
    private fun porQueSuelta(id: String, lista: roidle.nucleo.ListaDeMisiones? = null, quien: roidle.nucleo.PlanDeMisiones.Quien? = null): String {
        if (id == roidle.nucleo.PilotoDeMisiones.HISTORIA) return "tus misiones están en el estilo «Solo objetos» (así lo elegiste)"
        val m = lista?.misiones?.firstOrNull { it.id == id }
        if (m != null && quien != null && !roidle.nucleo.PlanDeMisiones.factible(m, quien, enOtroMapa = true))
            return "con el nivel ${quien.nivel} ya no se puede hacer: su mapa no abre para todo el grupo"
        return "ya no se puede aceptar"
    }

    /**
     * La principal (v1.275): lo que el piloto de misiones toma solo ([roidle.nucleo.PlanDeMisiones]): el Prólogo, la Historia, los contratos
     * del tablero que puede hacer (hasta llenar sus vagas), las misiones de habilidad y las páginas del Álbum y, de relleno (v1.276), la Jornada
     * de Midgard un mapa a la vez y los contratos que se repiten, detrás de lo que elegiste tú; y lo que tomó solo y ya no se puede aceptar
     * sale de la cola. Cada 15 s, como el Eden. En el grupo de otro líder (él decide el mapa), solo el Prólogo y la Historia. Con «Hacer las
     * misiones solas» apagado, nada. Antes el piloto solo hacía lo que le ponías (y la Historia con «Hacer la Historia»).
     */
    private fun planDeMisionesPrincipal(s: Sesion) {
        val ahora = System.currentTimeMillis()
        if (s.paso != Paso.CAZANDO || ahora - planRevisadoEn < 15_000) return
        planRevisadoEn = ahora
        // Con el suyo apagado en su ficha (v1.281), tampoco.
        if (!haceSolo("misiones", Registro.nombrePersonaje)) return
        val lista = Registro.misiones ?: return
        val p = Registro.piloto
        val historia = Registro.historia
        // Con el grupo, el nivel del de menor nivel (el mapa tiene que abrirles a todos), como el piloto.
        val nivel = Registro.luchador()?.nivel?.let { yo -> if (Preferencias.grupo(this).activo && ranurasExternas == null) Autopiloto.nivelDeAcceso(yo) else yo } ?: 0
        val armazem: Map<Int, Int> = if (Registro.enGrupoAjeno || ranurasExternas != null) emptyMap()
            else contenidoArmazem(guardado("armazem"), Registro.nombrePersonaje)
        val quien = roidle.nucleo.PlanDeMisiones.Quien(nivel, Registro.catalogo, Registro.datos.tiendas,
            enMochila = { id -> Registro.mochila.filter { it.itemId == id && !it.equipado }.sumOf { it.cantidad } },
            enArmazem = armazem.takeIf { it.isNotEmpty() }?.let { c -> { id: Int -> c[id] ?: 0 } },
            mapaActual = Registro.mapaActual,
            // Lo de relleno (v1.276), solo donde el grupo (o ella sola) caza sin riesgo, como el pase; los MVP no (el bot no los ataca).
            seguro = { mapa -> mapaSeguroParaElRelleno(mapa, ahora) }, esMvp = { esMvp(it) })
        // Lo que tomó solo y ya no puede hacer con el nivel de ahora también sale (v1.289: lo tomó mientras el de menor nivel no contaba).
        for (id in roidle.nucleo.PlanDeMisiones.soltar(lista, historia, p, quien.takeIf { nivel > 0 })) {
            p.quitar(id)
            Registro.anotar("Misiones solas: dejo ${nombreParaElPlan(id, lista)} (${porQueSuelta(id, lista, quien)}).")
        }
        val jornada = LinkedHashMap<String, Int>()
        for (t in roidle.nucleo.PlanDeMisiones.tomar(lista, historia, p, quien, ahora)) {
            // En el grupo de otro líder lo que se caza no: el mapa lo decide él (lo que no se caza de la Historia y el Prólogo, sí). Con el que va en dos
            // teléfonos (v1.385), sí: espera el turno de este.
            if (Registro.grupoMiembro && !ConOtroTelefono.sigue && t.id != roidle.nucleo.PilotoDeMisiones.HISTORIA && t.id !in roidle.nucleo.ListaDeMisiones.PROLOGO) continue
            if (!p.agregarSola(t.id, ahora, t.relleno)) continue
            // La Jornada, una línea por mapa (son muchas).
            val mapaJ = t.mapa
            if (mapaJ != null) jornada[mapaJ] = (jornada[mapaJ] ?: 0) + 1
            else Registro.anotar("Misiones solas: ${t.texto} va al piloto de misiones" + (if (t.relleno) "; lo hace cuando no hay otra cosa que cazar." else "."))
        }
        jornada.forEach { (mapa, n) -> Registro.anotar("Misiones solas: la Jornada en $mapa (${if (n == 1) "1 misión" else "$n misiones"}) va al piloto de " +
            "misiones; la hace cuando no hay otra cosa que cazar (el pase, las cartas y el farmeo del equipo van antes).") }
    }

    /**
     * Si [mapa] se caza sin riesgo para lo de relleno del piloto de la principal (v1.276): el motor de caza, con el grupo si va con ella (como el
     * pase: «con pociones» como mucho). Se recuerda 30 min por mapa, nivel y grupo (simular tarda).
     */
    private val seguroDelRelleno = HashMap<String, Pair<Long, Boolean>>()
    private fun mapaSeguroParaElRelleno(mapa: String, ahora: Long): Boolean {
        val yo = Registro.luchador() ?: return false
        val comps = if (Preferencias.grupo(this).activo && ranurasExternas == null) companeros.filter { conElGrupo(it) } else emptyList()
        val clave = "$mapa|${yo.nivel}|" + comps.map { "${it.a.ranura}:${it.a.nivel}" }.sorted().joinToString(",") + ConOtroTelefono.quienes
        seguroDelRelleno[clave]?.let { (en, si) -> if (ahora - en < 30 * 60_000L) return si }
        if (seguroDelRelleno.size > 300) seguroDelRelleno.clear()
        val d = Registro.datos
        val grupo = grupoPara(yo, comps)
        val riesgo = try {
            if (grupo != null) roidle.nucleo.CazaEnGrupo.rendimiento(mapa, grupo, d, Registro.catalogo, Preferencias.expRepartidaCache, Registro.calibracion, emptySet())?.riesgo
            else roidle.nucleo.MotorDeCaza.rendimiento(mapa, Registro.enElMapa(yo, mapa), d, Registro.catalogo, emptySet(), Registro.pocion(), Registro.calibracion, null, Registro.habilidades(), Registro.spMax())?.riesgo
        } catch (e: Exception) { null }
        val si = riesgo != null && riesgo.orden <= roidle.nucleo.Riesgo.POCIONES.orden
        seguroDelRelleno[clave] = ahora to si
        return si
    }

    /** El MVP (no el mini jefe): el bot no lo ataca, así que su misión de la Jornada no se toma (v1.276). */
    private fun esMvp(mob: Int) = Registro.datos.monstruos[mob]?.jefe == true

    /**
     * A qué cede lo de relleno del piloto de la principal (v1.276, [roidle.nucleo.PilotoDeMisiones.cedeA]): lo que cazan ahora el farmeo del
     * equipo o el pase. Null si no cazan nada o si cazan una carta: desde la v1.277 las cartas van aparte, después de las misiones.
     */
    private fun cedeRellenoA(): String? {
        if (!paseEnCurso) return null
        val tipo = when {
            FarmeoDeEquipo.salida != null -> roidle.nucleo.CazaPorSuCuenta.Tipo.EQUIPO
            Registro.objetivoDeCarta -> roidle.nucleo.CazaPorSuCuenta.Tipo.CARTAS
            else -> roidle.nucleo.CazaPorSuCuenta.Tipo.PASE
        }
        // Las cartas van aparte, después de las misiones (v1.277): lo de relleno no les cede; ellas esperan ([cartasEsperanAlPiloto]).
        if (!tipo.antesQueElRelleno) return null
        return if (tipo == roidle.nucleo.CazaPorSuCuenta.Tipo.EQUIPO) "el farmeo del equipo" else "el Pase de Batalla"
    }

    /**
     * Quien juega por su cuenta (v1.275): lo que su piloto toma solo, como el de la principal ([planDeMisionesPrincipal]), con su nivel, su
     * mochila y su mapa (el almacén no: lo abre la principal). Con su prueba de clase pendiente no toma nada nuevo (la prueba va primero).
     */
    private fun planDeMisionesPorSuCuenta(c: Companero) {
        val a = c.a
        val ahora = System.currentTimeMillis()
        if (a.paso != Paso.CAZANDO || ahora - c.planRevisadoEn < 15_000) return
        c.planRevisadoEn = ahora
        if (!haceSolo("misiones", a.nombre)) return
        val lista = a.misiones ?: return
        val p = a.piloto
        val prefijo = "[${a.quien()}] "
        for (id in roidle.nucleo.PlanDeMisiones.soltar(lista, a.historia, p)) {
            p.quitar(id); c.edenEnSuPiloto -= id
            Registro.anotar(prefijo + "Misiones solas: dejo ${nombreParaElPlan(id, lista)} (${porQueSuelta(id)}).")
        }
        if (c.pruebaDeClase != null || c.pruebaPendiente != null) return
        val quien = roidle.nucleo.PlanDeMisiones.Quien(a.nivel?.toInt() ?: c.sesion.nivelBaseActual, Registro.catalogo, Registro.datos.tiendas,
            enMochila = { id -> a.mochila.filter { it.itemId == id && !it.equipado }.sumOf { it.cantidad } }, mapaActual = a.mapa,
            // Lo de relleno (v1.276): donde caza solo sin riesgo (y no un mapa donde murió 2 veces en una hora); los MVP no.
            seguro = { mapa -> !vetado(c, mapa) && mapaSeguroPorSuCuenta(c, mapa, ahora) }, esMvp = { esMvp(it) })
        val jornada = LinkedHashMap<String, Int>()
        for (t in roidle.nucleo.PlanDeMisiones.tomar(lista, a.historia, p, quien, ahora)) {
            if (!p.agregarSola(t.id, ahora, t.relleno)) continue
            val mapaJ = t.mapa
            if (mapaJ != null) jornada[mapaJ] = (jornada[mapaJ] ?: 0) + 1
            else Registro.anotar(prefijo + "Misiones solas: ${t.texto} va a su piloto de misiones" + (if (t.relleno) "; lo hace cuando no hay otra cosa." else "."))
        }
        jornada.forEach { (mapa, n) -> Registro.anotar(prefijo + "Misiones solas: la Jornada en $mapa (${if (n == 1) "1 misión" else "$n misiones"}) va a su " +
            "piloto de misiones; la hace cuando no hay otra cosa (su pase, sus cartas y su equipo van antes).") }
    }

    /** Si [mapa] se caza sin riesgo para lo de relleno de quien juega por su cuenta (v1.276): el motor de caza con sus números; 30 min por mapa. */
    private fun mapaSeguroPorSuCuenta(c: Companero, mapa: String, ahora: Long): Boolean {
        val a = c.a
        val d = Registro.datos
        val yo = a.luchador(d) ?: return false
        val clave = "${a.ranura}|$mapa|${yo.nivel}"
        seguroDelRelleno[clave]?.let { (en, si) -> if (ahora - en < 30 * 60_000L) return si }
        if (seguroDelRelleno.size > 300) seguroDelRelleno.clear()
        val cfg = a.config
        val pocion = roidle.nucleo.Pociones.de(cfg?.let { EditarConfig.pocionesDe(it, "pocoesHp").first }.orEmpty(), d)
        val riesgo = try {
            roidle.nucleo.MotorDeCaza.rendimiento(mapa, a.enElMapa(yo, mapa, d), d, Registro.catalogo, emptySet(), pocion, Registro.calibracion, null, a.habilidades(d), a.spMax())?.riesgo
        } catch (e: Exception) { null }
        val si = riesgo != null && riesgo.orden <= roidle.nucleo.Riesgo.POCIONES.orden
        seguroDelRelleno[clave] = ahora to si
        return si
    }

    /**
     * «Hacer las misiones solas» también para los que van con el grupo (v1.278): su piloto toma lo suyo como el de la principal (su Prólogo,
     * su Historia, sus contratos del Tablón, sus misiones de habilidad y sus páginas del Álbum; lo de relleno, no), con el nivel del de menor
     * nivel del grupo (el mapa tiene que abrirles a todos), su mochila y el mapa del grupo; lo de cazar lo caza el grupo con el piloto de la
     * principal ([Acompanante.cazasDelGrupo]). Antes solo copiaban lo de ella: lo suyo que ella no tenía (su Historia más atrás, sus
     * contratos, las misiones de habilidad de su clase) no se hacía.
     * Lo copiado de ella sale con ella ([roidle.nucleo.MisionesDelGrupo.sincronizar]), no aquí.
     */
    private fun planDeMisionesConElGrupo(c: Companero, lista: roidle.nucleo.ListaDeMisiones, nivelMin: Int, mapaDelGrupo: String) {
        val a = c.a
        val ahora = System.currentTimeMillis()
        if (ahora - c.planRevisadoEn < 15_000) return
        c.planRevisadoEn = ahora
        if (!haceSolo("misiones", a.nombre)) return
        val p = a.piloto
        val prefijo = "[${a.quien()}] "
        // Lo de relleno (v1.276: la Jornada, los contratos repetidos) no: su Jornada avanza con lo que caza el grupo y, en su piloto, entraría
        // al de la principal como algo del grupo, que frena al pase (lo mismo que no se le copia de ella en [MisionesDelGrupo.sincronizar]).
        val quien = roidle.nucleo.PlanDeMisiones.Quien(nivelMin, Registro.catalogo, Registro.datos.tiendas,
            enMochila = { id -> a.mochila.filter { it.itemId == id && !it.equipado }.sumOf { it.cantidad } }, mapaActual = mapaDelGrupo,
            seguro = { false }, esMvp = { esMvp(it) })
        // Con el nivel del de menor nivel del grupo, como lo tomó (v1.289): lo que ya no puede hacer con el de ahora también sale.
        for (id in roidle.nucleo.PlanDeMisiones.soltar(lista, a.historia, p, quien.takeIf { it.nivel > 0 })) {
            if (id in c.espejadas) continue
            p.quitar(id); c.edenEnSuPiloto -= id
            Registro.anotar(prefijo + "Misiones solas: dejo ${nombreParaElPlan(id, lista)} (${porQueSuelta(id, lista, quien)}).")
        }
        if (c.pruebaDeClase != null || c.pruebaPendiente != null) return
        for (t in roidle.nucleo.PlanDeMisiones.tomar(lista, a.historia, p, quien, ahora)) {
            if (t.relleno) continue
            if (p.agregarSola(t.id, ahora)) Registro.anotar(prefijo + "Misiones solas: ${t.texto} va a su piloto de misiones (lo caza el grupo).")
        }
    }

    /**
     * «Hacer las misiones solas» apagado (v1.275): lo que tomó solo sale de cada piloto, una vez; encendido, olvida lo que habías quitado. Con
     * [soloDe] (v1.281), solo el de ese personaje (su interruptor en su ficha); sin él, el de cada uno que lo hace (o lo hacía).
     */
    private fun aplicarPlanDeMisiones(encender: Boolean, soloDe: String? = null) {
        val pilotos = ArrayList<Pair<Companero?, roidle.nucleo.PilotoDeMisiones>>()
        fun entra(nombre: String) = soloDe == null || roidle.nucleo.LoQueHaceCadaUno.clave(nombre) == roidle.nucleo.LoQueHaceCadaUno.clave(soloDe)
        if (entra(Registro.nombrePersonaje)) pilotos += Pair(null, Registro.piloto)
        companeros.forEach { if (entra(it.a.nombre)) pilotos += Pair(it, it.a.piloto) }
        for ((c, p) in pilotos) {
            if (encender) { p.quitadasPorTi.clear(); c?.planRevisadoEn = 0L; continue }
            val solas = p.solas.filter { it in p.cola }
            if (solas.isEmpty()) continue
            solas.forEach { p.quitar(it); c?.edenEnSuPiloto?.remove(it) }
            Registro.anotar((c?.let { "[${it.a.quien()}] " } ?: "") + "Misiones solas: apagado; saco de " +
                (if (c == null) "la cola del piloto" else "su piloto") + " lo que había tomado solo (${solas.size}).")
        }
        if (encender) planRevisadoEn = 0L
    }

    /**
     * El curso del Eden en curso de cada acompañante que caza con la principal (en el grupo del juego), como una misión de la
     * principal («grupo:ranura:curso»): su piloto lleva al grupo al mapa del objetivo y el acompañante suma lo que cazan juntos.
     * Uno tras otro, después de los de la principal. Si el objetivo no dice el mapa, el más bajo del catálogo donde vive el monstruo
     * y que abre para el nivel de todos. Cuando el curso queda listo, sale de aquí y lo entrega el acompañante.
     */
    private fun edenDelGrupo(): List<roidle.nucleo.Mision> {
        if (!Preferencias.grupo(this).activo || ranurasExternas != null || Registro.grupoMiembro && !ConOtroTelefono.sigue) return emptyList()
        // Los que están con el grupo (un salto de servidor de mapa no los saca; su praça, el Mestre o su prueba hecha solo, sí).
        val comps = companeros.filter { conElGrupo(it) && it.a.misiones != null }
        if (comps.isEmpty()) return emptyList()
        return edenDe(comps, nivelMinimoDelGrupo())
    }

    /** Los cursos del Eden en curso de [comps], como misiones del piloto de su líder, con los mapas que abren para [nivelMin]. */
    private fun edenDe(comps: List<Companero>, nivelMin: Int): List<roidle.nucleo.Mision> {
        val cat = Registro.catalogo
        return comps.filter { it.a.misiones != null }.sortedBy { it.a.ranura }.mapNotNull { c ->
            val m = c.a.misiones?.misiones?.firstOrNull { it.origen == "eden" && it.aceptada && !it.lista } ?: return@mapNotNull null
            val obs = m.objetivos.map { o ->
                val mob = o.monstruo
                if (!o.mapa.isNullOrBlank() || mob == null) o
                else cat?.mapas?.filter { mp -> mp.monstruos.any { it.id == mob } && mp.nivelMedio > 0 && mp.nivelQueAbre <= nivelMin }?.minByOrNull { it.nivelMedio }
                    ?.let { mp -> o.copy(mapa = mp.id, mapaNombre = mp.nombre) } ?: o
            }
            // Aunque ahora no tenga un objetivo con mapa (el siguiente aún no llega, o ya cumplió todos y falta que el servidor lo
            // marque listo), se queda: el piloto espera en vez de darla por terminada, avisar «Misiones terminadas» y retomarla
            // en la siguiente vuelta.
            m.copy(id = "grupo:${c.a.ranura}:${m.id}", nombre = "${m.nombre} (de ${c.a.quien()})", tipo = "eden-grupo", objetivos = obs,
                armas = emptyList(), aceptada = true, lista = false, estado = "em-andamento")
        }
    }

    /**
     * Un acompañante: entrega su curso listo con el arma de su build y acepta el mismo curso que hace la principal (sigue con el
     * grupo: el curso avanza con lo que cazan juntos en ese mapa). No sale solo a cazar para el Eden.
     */
    private fun edenAcompanante(c: Companero) {
        val a = c.a; val s = c.sesion
        val ahora = System.currentTimeMillis()
        if (a.paso != Paso.CAZANDO || s.enMandado || ahora - c.edenRevisadoEn < 15_000) return
        c.edenRevisadoEn = ahora
        val lista = a.misiones ?: return
        val eden = lista.misiones.filter { it.origen == "eden" }
        // La misma acción sobre el mismo curso, una vez cada 45 s (la lista tarda en volver con el cambio).
        fun una(clave: String): Boolean { if (clave == c.edenAccion && ahora - c.edenAccionEn < 45_000) return false; c.edenAccion = clave; c.edenAccionEn = ahora; return true }
        // Lo que el servidor rechazó dos veces en 10 min no se vuelve a mandar hasta que pasen (antes se reintentaba cada 45 s).
        fun rechazado(id: String) = c.rechazosMision[id]?.let { (n, ultimo) ->
            n >= roidle.nucleo.PilotoDeMisiones.RECHAZOS_MAX && ahora - ultimo <= roidle.nucleo.PilotoDeMisiones.RECHAZOS_MS } == true
        eden.firstOrNull { it.lista && !rechazado(it.id) }?.let { m ->
            if (m.armas.size > 1) {
                val arma = roidle.nucleo.ArmaDeRecompensa.elegir(m.armas, a.build, s.nivelBaseActual, Registro.datos,
                    roidle.nucleo.ArmaDeRecompensa.clases(roidle.nucleo.DirectorDeEquipo.claseDe(a.claseId), a.build), a.mochila)
                if (arma != null) {
                    if (una("e:${m.id}")) {
                        Registro.anotar("[${a.quien()}] Eden: entrego «${m.nombre}» con ${m.armas.firstOrNull { it.first == arma }?.second ?: arma} (el tipo de arma de su build).")
                        s.misionV2("receber", m.id, arma)
                    }
                } else if (c.edenAviso != m.id) {
                    c.edenAviso = m.id
                    avisar(AVISO_MISION, "${a.nombre}: elige su arma", "«${m.nombre}» está lista y ninguna arma es del tipo de su build: elígela en el juego.")
                }
            } else if (una("e:${m.id}")) { Registro.anotar("[${a.quien()}] Eden: entrego «${m.nombre}»."); s.mision("finalizar", m.id) }
            return
        }
        // Con su prueba de clase pendiente no acepta un curso nuevo: le quitaría el lugar para aceptarla (y la prueba va primero). También
        // mientras la prueba está en pausa (antes, en esos 10 min sí aceptaba).
        if (c.pruebaDeClase != null || c.pruebaPendiente != null) return
        // Su curso sugerido (si no tiene otro en curso): lo acepta y el grupo lo caza con él cuando le toque.
        roidle.nucleo.PlanDeEden.cola(lista).firstOrNull { id -> !rechazado(id) && eden.any { it.id == id && !it.aceptada } }?.let { id ->
            val m = eden.first { it.id == id }
            if (una("a:${m.id}")) {
                Registro.anotar("[${a.quien()}] Eden: acepto «${m.nombre}»; el grupo lo caza junto cuando le toque.")
                s.mision("iniciar", m.id)
            }
        }
    }

    /** La última vez que la prueba de la principal volvió al frente de la cola tras quedar atrás por esperar. */
    private var pruebaAlFrenteEn = 0L

    /** La principal: su prueba la hace el piloto de misiones (primera en su cola); el Mestre, la sesión. */
    private fun cambioDeClasePrincipal(s: Sesion) {
        val paso = pasoDeClase(s, Registro.nombrePersonaje, Autopiloto.build) ?: return
        when (paso) {
            is roidle.nucleo.PasoDeClase.Prueba -> {
                val p = Registro.piloto
                automaticasEnCola += paso.id
                if (paso.id !in p.cola) {
                    p.cola.add(0, paso.id)
                    Registro.anotar("Cambio de clase: «${Registro.tr.texto(paso.titulo)}» va primero en el piloto de misiones (para ser ${paso.destino}).")
                    // Un aviso por prueba (antes salía cada 30 s: el piloto manda al final de la cola lo que solo espera hace más
                    // de 2 min, y esto la volvía a poner primera con otro aviso).
                    if (avisosDeClase[Registro.nombrePersonaje.lowercase()] != "prueba:" + paso.id) {
                        avisosDeClase[Registro.nombrePersonaje.lowercase()] = "prueba:" + paso.id
                        avisar(AVISO_CLASE, "${Registro.nombrePersonaje}: prueba de clase", "Hace «${Registro.tr.texto(paso.titulo)}» para ser ${paso.destino}.")
                    }
                    pilotear(s)
                } else if (p.cola.firstOrNull() != paso.id && (!p.esperando(paso.id) || System.currentTimeMillis() - pruebaAlFrenteEn >= 10 * 60_000L)) {
                    // Primera otra vez, sin aviso, si puede avanzar: si solo espera (un NPC, que el servidor la marque lista), las demás
                    // de la cola tienen su turno mientras tanto, y cada 10 min se le da otro (antes la marca de espera no se borraba y
                    // se quedaba detrás de todo aunque ya pudiera avanzar).
                    pruebaAlFrenteEn = System.currentTimeMillis()
                    p.alFrente(paso.id)
                    pilotear(s)
                }
            }
            is roidle.nucleo.PasoDeClase.IrAlMestre -> if (!s.enMandado) irAlMestre(s, Registro.nombrePersonaje, paso)
            else -> Unit
        }
    }

    /** Deja la prueba del acompañante (terminó, solo espera o va con el Mestre): vuelve con el grupo y a su config de siempre. */
    private fun soltarPrueba(c: Companero, mestre: Boolean = false) {
        c.pruebaDeClase = if (mestre) "mestre" else null; c.pilotoClase = null; c.pruebaEnGrupo = null
        c.ignorarPrueba = null; c.progresoPrueba = -1L; c.pruebaSinAvanceMs = 0L; c.pruebaUltimaRevision = 0L; c.pruebaSinTurnoMs = 0L
    }

    /** La última vez que se vio a la principal en el mapa (CAZANDO). */
    @Volatile private var principalVistaCazandoEn = 0L
    /** Cuánto se tolera que no esté en el mapa (un salto de servidor de mapa, una reconexión corta) sin sacarla del grupo. */
    private val TOLERANCIA_FUERA_MS = 60_000L

    /** La principal está (o estuvo hace menos de un minuto) en el mapa. */
    private fun principalPresente(): Boolean =
        Registro.paso == Paso.CAZANDO || System.currentTimeMillis() - principalVistaCazandoEn < TOLERANCIA_FUERA_MS

    /**
     * El acompañante está con el grupo para cazar lo suyo: en el mapa (o hace menos de un minuto: un salto de servidor de mapa no
     * lo saca; antes su prueba o su curso salían del piloto de la principal y perdían el turno) y no está en otra cosa larga: su
     * praça, el Mestre o su prueba hecha solo (antes el grupo seguía cazando para él sin que estuviera).
     */
    private fun conElGrupo(c: Companero): Boolean = !c.a.independiente && estaConSuGrupo(c)

    /** Si [c] sigue a otra de tus acompañantes (v1.292) y está con ella ([estaConSuGrupo]): lo suyo lo caza su grupo. */
    private fun conSuLider(c: Companero): Boolean = c.a.sigueA != null && estaConSuGrupo(c)

    /** Si [c] está cazando con su grupo: en el mapa (o fuera hace poco) y no en su plaza, en su prueba sola, aparte por el nivel o por el mapa. */
    private fun estaConSuGrupo(c: Companero): Boolean {
        val enElMapa = c.a.paso == Paso.CAZANDO || (c.a.paso != Paso.DETENIDO && System.currentTimeMillis() - c.vistoCazandoEn < TOLERANCIA_FUERA_MS)
        val fuera = c.sesion.regresoDeLaVisita != null || c.sesion.claseActiva?.terminado == false ||
            (c.pruebaDeClase != null && c.pruebaDeClase != "mestre" && c.pruebaEnGrupo == null) || c.mapaCerrado != null || c.atrasado
        return enElMapa && !fuera
    }

    /** El menor nivel del grupo que lleva [l] (v1.292): ella y las que la siguen sin cazar aparte por el nivel (el mapa tiene que abrirles). */
    private fun nivelMinimoDeSuGrupo(l: Companero): Int =
        (seguidoras(l).filter { !it.atrasado }.mapNotNull { it.a.nivel?.toInt() } + (l.a.nivel?.toInt() ?: l.sesion.nivelBaseActual)).min()

    /**
     * Lo que cazan las que siguen a [l] (v1.292), como misiones de su piloto («grupo:ranura:id», con su dueña en el nombre): lo de sus pilotos
     * (su Historia y sus misiones) y sus cursos del Eden, como el grupo de la cuenta del lugar 0 con los suyos. Solo de las que están con el grupo
     * y con el piloto de [l] sin pausa.
     */
    private fun misionesDeSuGrupo(l: Companero): Pair<List<roidle.nucleo.Mision>, List<roidle.nucleo.Mision>> {
        if (!l.a.lideraGrupo || l.a.piloto.pausado) return emptyList<roidle.nucleo.Mision>() to emptyList()
        val con = seguidoras(l).filter { conSuLider(it) }
        if (con.isEmpty()) return emptyList<roidle.nucleo.Mision>() to emptyList()
        val misiones = con.flatMap { f -> f.a.cazasDelGrupo.map { it.copy(nombre = "${it.nombre} (de ${f.a.quien()})") } }
        return misiones to edenDe(con, nivelMinimoDeSuGrupo(l))
    }

    /** Las que pone la app sola en el piloto de [l], que lleva un grupo (v1.292): lo de su grupo, sus cursos del Eden y su prueba de clase. */
    private fun esAutomaticaDe(l: Companero, id: String, lista: roidle.nucleo.ListaDeMisiones): Boolean =
        id.startsWith("grupo:") || id in l.edenEnSuPiloto ||
            lista.misiones.firstOrNull { it.id == id }?.origen?.let { it == "eden" || it == "marco" || it == "eden-grupo" } == true

    /** El nivel de la principal: el que se lee del servidor y, si aún no llega, el estimado (antes «1» si faltaba el dato). */
    private fun nivelPrincipal(): Int = Registro.parametro("Nivel base")?.toInt() ?: Registro.luchador()?.nivel ?: 1

    /** El menor nivel del grupo que va a cazar: la principal y los acompañantes con el grupo. */
    /**
     * El menor nivel de los que tienen que poder entrar al mapa: la principal, todos los acompañantes conectados (también el que ahora
     * está en su praça o en otro mapa: va a volver) y los del grupo del juego en línea. Antes solo contaban los que estaban con el grupo
     * en ese momento: si el sacerdote se apartaba un rato, el mapa siguiente podía no abrirle y al volver se quedaba afuera.
     */
    private fun nivelMinimoDelGrupo(): Int = Autopiloto.nivelDeAcceso(nivelPrincipal())

    /**
     * Quién del grupo tiene [nivel], el que limita los mapas (v1.289, para el piloto: «abre en el nivel 40 y X tiene 39»); null si es la
     * principal o no coincide (se dice sin nombre).
     */
    private fun elDeMenorNivel(nivel: Int): String? = Autopiloto.elMenorDelGrupo(nivelPrincipal())?.takeIf { it.second == nivel }?.first

    /**
     * El grupo de la app caza junto la prueba de clase de cada acompañante, como sus cursos del Eden: la principal lleva al grupo
     * al mapa de la prueba y el acompañante suma lo que cazan juntos (aceptarla y entregarla lo hace él). Sin grupo de la app (otro
     * líder, el grupo apagado, tu principal en el navegador) o con el piloto en pausa, la hace solo.
     */
    private fun grupoAyudaPruebas(): Boolean = grupoHaceMisiones() && (!Registro.grupoMiembro || lasCazaElOtro())

    /** El grupo de los dos teléfonos lo lleva el otro y los pilotos van juntos (v1.385): lo que hay que cazar para las de aquí lo caza él. */
    private fun lasCazaElOtro(): Boolean = ConOtroTelefono.sincronizados && ConOtroTelefono.sigue

    /**
     * El grupo de la app hace las misiones de todos, con el piloto de la principal. Con el grupo en dos teléfonos (v1.385), también mientras lo lleva el
     * otro: cada uno acepta, entrega y compra lo suyo, y lo de cazar espera el turno de este o, con los pilotos juntos, lo caza él.
     */
    private fun grupoHaceMisiones(): Boolean = sesion != null && Preferencias.grupo(this).activo && ranurasExternas == null &&
        (!Registro.grupoMiembro || ConOtroTelefono.sigue) && !Registro.piloto.pausado &&
        // Con la principal en su praça (30–60 min) el grupo no caza: mientras tanto la hace solo. (Si lo lleva el otro teléfono, da igual dónde esté la de aquí.)
        (lasCazaElOtro() || principalPresente() && !principalEnPracaAhora())

    /** El objetivo [o] con el mapa más bajo del catálogo donde vive su monstruo y que abre para [nivelMin], si no trae mapa. */
    private fun conMapaParaElGrupo(o: roidle.nucleo.Objetivo, nivelMin: Int): roidle.nucleo.Objetivo {
        val mob = o.monstruo
        if (!o.mapa.isNullOrBlank() || mob == null) return o
        return Registro.catalogo?.mapas?.filter { mp -> mp.monstruos.any { it.id == mob } && mp.nivelMedio > 0 && mp.nivelQueAbre <= nivelMin }?.minByOrNull { it.nivelMedio }
            ?.let { mp -> o.copy(mapa = mp.id, mapaNombre = mp.nombre) } ?: o
    }

    /**
     * La prueba de clase de cada acompañante que el grupo caza junto, como una misión de la principal («grupo:ranura:prueba»), con
     * los mapas que abren para el de menor nivel. Cuando la prueba queda lista, sale de aquí y la entrega el acompañante.
     */
    private fun pruebasDelGrupo(): List<roidle.nucleo.Mision> {
        if (!grupoAyudaPruebas()) return emptyList()
        val comps = companeros.filter { conElGrupo(it) && it.pruebaEnGrupo != null && it.a.misiones != null }.sortedBy { it.a.ranura }
        if (comps.isEmpty()) return emptyList()
        val nivelMin = nivelMinimoDelGrupo()
        return comps.mapNotNull { c ->
            val m = c.a.misiones?.misiones?.firstOrNull { it.id == c.pruebaEnGrupo && it.aceptada && !it.lista } ?: return@mapNotNull null
            m.copy(id = "grupo:${c.a.ranura}:${m.id}", nombre = "${m.nombre} (de ${c.a.quien()})", tipo = "prueba-grupo",
                objetivos = m.objetivos.map { conMapaParaElGrupo(it, nivelMin) }, armas = emptyList(), aceptada = true, lista = false, estado = "em-andamento")
        }
    }

    /**
     * Lo de cada acompañante que hay que cazar (v1.264: su Historia y sus misiones, de su propio piloto), como misiones de la principal
     * («grupo:ranura:id»), con su dueño en el nombre: su piloto ya eligió un mapa que abre para todos. Con las condiciones de su prueba con
     * el grupo (el grupo de la app, el piloto sin pausa, la principal presente) y solo de los que están con el grupo.
     */
    private fun misionesDelGrupo(): List<roidle.nucleo.Mision> {
        if (!grupoHaceMisiones()) return emptyList()
        return companeros.filter { conElGrupo(it) }.sortedBy { it.a.ranura }.flatMap { c ->
            c.a.cazasDelGrupo.map { it.copy(nombre = "${it.nombre} (de ${c.a.quien()})") }
        }
    }

    /**
     * Un acompañante: su prueba la caza con el grupo (como sus cursos del Eden) o, sin grupo de la app, él solo; luego va con el
     * Mestre.
     */
    private fun cambioDeClaseAcompanante(c: Companero) {
        val a = c.a; val s = c.sesion
        val paso = pasoDeClase(s, a.nombre, a.build)
        if (paso is roidle.nucleo.PasoDeClase.Prueba || paso is roidle.nucleo.PasoDeClase.IrAlMestre) c.esperaClaseDesde = 0L
        // La prueba que le toca, aunque ahora esté en pausa (para no aceptar cursos del Eden nuevos mientras tanto).
        when (paso) {
            is roidle.nucleo.PasoDeClase.Prueba -> c.pruebaPendiente = paso.id
            null, is roidle.nucleo.PasoDeClase.Esperar -> Unit
            else -> c.pruebaPendiente = null
        }
        when (paso) {
            null -> Unit
            is roidle.nucleo.PasoDeClase.Prueba -> {
                val ahora = System.currentTimeMillis()
                val p = c.pilotoClase
                when {
                    // Su prueba solo esperaba: sigue con el grupo un rato y luego lo vuelve a intentar.
                    c.pruebaDeClase != paso.id && ahora < c.pruebaPausadaHasta -> Unit
                    c.pruebaDeClase != paso.id -> {
                        soltarPrueba(c)
                        c.pruebaDeClase = paso.id; c.pilotoClase = roidle.nucleo.PilotoDeMisiones().also { it.agregar(paso.id) }; c.pruebaAccion = ""
                        Registro.anotar("[${a.quien()}] Cambio de clase: hago «${Registro.tr.texto(paso.titulo)}» para ser ${paso.destino}" +
                            (if (a.eligeSuMapa) " (sola, como juego por mi cuenta)." else if (!a.independiente && grupoAyudaPruebas()) " (el grupo la caza conmigo)." else " (solo: el grupo no me mueve mientras tanto)."))
                        if (c.pruebaAvisada != paso.id) { c.pruebaAvisada = paso.id; avisar(AVISO_CLASE, "${a.nombre}: prueba de clase", "Hace «${Registro.tr.texto(paso.titulo)}» para ser ${paso.destino}.") }
                    }
                    // Su piloto se quedó sin la prueba (una lista a medias la quitó): se vuelve a poner. Antes quedaba sin nada que
                    // hacer y fuera del grupo para siempre (sin seguir al líder: un apoyo dejaba al grupo sin curas).
                    p == null || p.cola.isEmpty() -> c.pilotoClase = roidle.nucleo.PilotoDeMisiones().also { it.agregar(paso.id) }
                    // Solo espera hace más de 2 min (un NPC, que el servidor la marque lista, dos rechazos, un arma que elegir):
                    // vuelve con el grupo 10 min y luego lo reintenta.
                    p.soloEspera -> {
                        soltarPrueba(c); c.pruebaPausadaHasta = ahora + 10 * 60_000L
                        Registro.anotar("[${a.quien()}] Cambio de clase: «${paso.titulo}» no avanza (${Registro.cambioDeClase[a.nombre.lowercase()]?.removePrefix("Prueba: ") ?: "espera"}); " +
                            (if (a.eligeSuMapa) "sigo con lo mío" else "vuelvo con el grupo") + " 10 min y lo reintento.")
                    }
                }
            }
            is roidle.nucleo.PasoDeClase.IrAlMestre -> {
                // Esperando tras un intento fallido: con el grupo mientras tanto (y la próxima vez sale de donde esté).
                if (!s.enMandado && !irAlMestre(s, a.nombre, paso)) soltarPrueba(c) else soltarPrueba(c, mestre = true)
            }
            // Espera al servidor (el Marco tras cambiar de mapa, la prueba bloqueada): sigue en lo suyo hasta 3 min y luego vuelve con el grupo.
            is roidle.nucleo.PasoDeClase.Esperar -> if (c.pruebaDeClase != null) {
                val ahora = System.currentTimeMillis()
                if (c.esperaClaseDesde == 0L) c.esperaClaseDesde = ahora
                else if (ahora - c.esperaClaseDesde > 180_000) { soltarPrueba(c); c.esperaClaseDesde = 0L; Registro.anotar("[${a.quien()}] Cambio de clase: ${paso.texto} " +
                    (if (a.eligeSuMapa) "Sigo con lo mío mientras tanto." else "Vuelvo con el grupo mientras tanto.")) }
            }
            // Terminó o ya no toca: vuelve con el grupo.
            else -> if (c.pruebaDeClase != null) { soltarPrueba(c); Registro.anotar("[${a.quien()}] Cambio de clase: " + (if (a.eligeSuMapa) "sigo con lo mío." else "vuelvo con el grupo.")) }
        }
        if (c.pilotoClase != null) pilotearPruebaAcompanante(c)
    }

    /** La prueba del acompañante con su propio piloto (como el de misiones de la principal): aceptar, cazar y entregar. */
    private fun pilotearPruebaAcompanante(c: Companero) {
        val p = c.pilotoClase ?: return
        val a = c.a; val s = c.sesion
        val ahora = System.currentTimeMillis()
        if (a.paso != Paso.CAZANDO || s.enMandado || s.muerto || s.viajando || ahora - c.pruebaUltimo < 10_000) return
        c.pruebaUltimo = ahora
        val lista = a.misiones ?: run { s.pedirMisiones(); return }
        p.nivelPersonaje = s.nivelBaseActual
        // Viaja ella: lo que no le abre o adonde el viaje no llega, espera (v1.305).
        p.nivelPropio = s.nivelBaseActual; p.mapasSinViaje = s.mapasSinViaje()
        // Caza sola: los agresivos que le hacen daño y vence no se ignoran (v1.271).
        p.protegerIgnorados = { m, l -> Autopiloto.protegerIgnoradosDe(a, m, l) }
        fun una(clave: String, espera: Long, f: () -> Unit) { if (clave != c.pruebaAccion || ahora - c.pruebaAccionEn > espera) { c.pruebaAccion = clave; c.pruebaAccionEn = ahora; f() } }
        val clave = a.nombre.lowercase()
        /** Al entregar: deja el modo grupo (si no, el grupo lo llevaba con el líder antes de ir con el Mestre) y revisa ya lo que sigue. */
        fun alEntregar() {
            if (c.pruebaEnGrupo != null) { c.pruebaEnGrupo = null; c.configurarPronto = true }
            proximaRevisionClase.remove(clave)
        }
        prepararCompras(p, a)
        when (val paso = p.decidir(lista, Registro.catalogo, a.mapa, null, null, ahora)) {
            is roidle.nucleo.PasoPiloto.Aceptar -> una("a:${paso.mision}", 60_000) { s.mision("iniciar", paso.mision) }
            // Lo que su prueba pide entregar y vende una tienda (v1.213): sale a comprarlo solo y vuelve.
            is roidle.nucleo.PasoPiloto.Comprar -> {
                val nombreMision = lista.misiones.firstOrNull { it.id == paso.mision }?.nombre ?: paso.mision
                val claveCompra = "compra:${paso.mision}:" + paso.compras.joinToString(",") { "${it.itemId}" }
                if (claveCompra != c.pruebaAccion || ahora - c.pruebaAccionEn > 180_000) {
                    val porQueNo = comprarParaMision(c, paso, nombreMision)
                    if (porQueNo == null) { c.pruebaAccion = claveCompra; c.pruebaAccionEn = ahora; p.compraPedida(paso, ahora) }
                    else if (porQueNo.isNotEmpty()) {
                        c.pruebaAccion = claveCompra; c.pruebaAccionEn = ahora
                        Registro.anotar("[${a.quien()}] Misión «$nombreMision»: no salgo a comprar: $porQueNo.")
                        paso.compras.forEach { p.compraFallida(paso.mision, it.itemId, ahora) }
                    }
                }
                Registro.cambioDeClase[clave] = "Prueba: compro " + paso.compras.joinToString(", ") { "${it.cantidad} × ${Registro.datos.objeto(it.itemId)?.nombre ?: it.itemId}" } + " en ${paso.tienda.nombre}"
            }
            is roidle.nucleo.PasoPiloto.Entregar -> { alEntregar(); una("e:${paso.mision}", 60_000) { s.mision("finalizar", paso.mision) } }
            is roidle.nucleo.PasoPiloto.Cazar -> {
                // Con el grupo de la app, la caza el grupo junto (como sus cursos del Eden): el acompañante sigue al líder y la
                // principal la pone en su piloto. Si con el grupo cazándola en su mapa no sube en 20 min, el grupo no le suma: la
                // hace solo (lo de abajo).
                // El grupo solo la puede cazar si es de cazar (lo que cae es de quien mata: juntar objetos lo hace solo) y si hay un
                // mapa con su monstruo que abra para el de menor nivel. Si no, la hace solo: antes se quedaba siguiendo al grupo para
                // siempre (la principal no encontraba mapa, la dejaba esperando y los 20 min nunca empezaban a contar).
                val nivelMin = nivelMinimoDelGrupo()
                val objetivo = lista.misiones.firstOrNull { it.id == paso.mision }?.objetivos?.firstOrNull { it.id == paso.objetivo.id } ?: paso.objetivo
                val mapaGrupo = conMapaParaElGrupo(objetivo, nivelMin).mapa?.substringBefore('@')
                val elGrupoPuede = paso.itemId == null && !mapaGrupo.isNullOrBlank() &&
                    (Registro.catalogo?.mapas?.firstOrNull { it.id == mapaGrupo }?.nivelQueAbre ?: 0) <= nivelMin
                // Quien juega por su cuenta (v1.269) la caza sola, siempre.
                if (!a.independiente && grupoAyudaPruebas() && elGrupoPuede && c.pruebaSinAyuda != paso.mision) {
                    if (c.pruebaEnGrupo != paso.mision) {
                        c.pruebaEnGrupo = paso.mision; c.progresoPrueba = -1L; c.pruebaSinAvanceMs = 0L; c.pruebaUltimaRevision = 0L; c.pruebaSinTurnoMs = 0L
                        c.ignorarPrueba = null; c.configurarPronto = true
                        Registro.anotar("[${a.quien()}] Prueba de clase: la cazamos con el grupo (${paso.objetivo.texto}).")
                        sesion?.let { pilotear(it) }
                    }
                    val prog = lista.misiones.firstOrNull { it.id == paso.mision }?.objetivos?.sumOf { it.actual ?: 0L } ?: -1L
                    if (prog != c.progresoPrueba) { c.progresoPrueba = prog; c.pruebaSinAvanceMs = 0L }
                    // Con el grupo cazando la suya y él en ese mismo mapa, cuenta el tiempo sin avance; si no, el tiempo esperando su turno.
                    val cazandoLaSuya = a.mapa.isNotBlank() && if (lasCazaElOtro()) ConOtroTelefono.cazaAhora(a.quien(), paso.mision) && a.mapa == ConOtroTelefono.mapaDelLider
                        else Registro.pilotoMision == "grupo:${a.ranura}:${paso.mision}" && a.mapa == Registro.mapaActual
                    val dt = if (c.pruebaUltimaRevision > 0L) minOf(ahora - c.pruebaUltimaRevision, 60_000L).coerceAtLeast(0L) else 0L
                    if (cazandoLaSuya) { c.pruebaSinAvanceMs += dt; c.pruebaSinTurnoMs = 0L } else c.pruebaSinTurnoMs += dt
                    c.pruebaUltimaRevision = ahora
                    if (c.pruebaSinAvanceMs > 20 * 60_000L) {
                        c.pruebaSinAyuda = paso.mision; c.pruebaEnGrupo = null; c.configurarPronto = true
                        Registro.anotar("[${a.quien()}] Prueba de clase: 20 min cazándola con el grupo sin que me sume; la hago solo.")
                        return
                    }
                    // 30 min sin que le toque en el piloto de la principal (otras misiones delante): la hace solo.
                    if (c.pruebaSinTurnoMs > 30 * 60_000L) {
                        c.pruebaSinAyuda = paso.mision; c.pruebaEnGrupo = null; c.configurarPronto = true
                        Registro.anotar("[${a.quien()}] Prueba de clase: 30 min esperando que el grupo la cace; la hago solo.")
                        return
                    }
                    Registro.cambioDeClase[clave] = "Prueba con el grupo: ${paso.objetivo.texto} ${paso.objetivo.progreso()}" +
                        (if (cazandoLaSuya) "" else " (cuando le toque en el piloto de quien lleva el grupo)")
                    return
                }
                if (c.pruebaEnGrupo != null) { c.pruebaEnGrupo = null; c.configurarPronto = true }
                val base = a.config
                val ignorar = paso.ignorar ?: base?.let { cfg -> roidle.nucleo.EditarConfig.evitadosDe(cfg).filter { it != paso.objetivo.monstruo } }
                // Su config de prueba los conserva (antes la del grupo, cada minuto, ponía los ignorados de la principal).
                if (ignorar != null && ignorar != c.ignorarPrueba) { c.ignorarPrueba = ignorar; c.configurarPronto = true }
                if (a.mapa != paso.mapa) una("c:${paso.objetivo.id}:${paso.mapa}", 90_000) {
                    // Con una config que caza: en su prueba va solo, y con la del grupo (un Acólito o Sacerdote solo apoya) no
                    // mataba a ninguno de la prueba. Si ya está así (o no se puede armar), la que tiene con los ignorados de la prueba.
                    val dePrueba = try { Autopiloto.calcularAcompanante(a, enPrueba = true, ignorarPrueba = ignorar)?.config } catch (e: Exception) { null }
                    val config = dePrueba ?: base?.let { cfg -> if (ignorar != null) roidle.nucleo.EditarConfig.evitar(cfg, ignorar) else cfg }
                    Registro.anotar("[${a.quien()}] Prueba de clase: ${paso.objetivo.texto} en ${Registro.datos.mapas[paso.mapa]?.nombre ?: paso.mapa}" +
                        (a.rol?.let { " (como ${it.rol.texto}: en su prueba caza solo)" } ?: "") + ".")
                    s.viajarYCazar(paso.mapa, config)
                }
                Registro.cambioDeClase[clave] = "Prueba: ${paso.objetivo.texto} ${paso.objetivo.progreso()} · ${paso.objetivo.mapaNombre ?: Registro.datos.mapas[paso.mapa]?.nombre ?: paso.mapa}"
            }
            is roidle.nucleo.PasoPiloto.ElegirArma -> {
                val arma = roidle.nucleo.ArmaDeRecompensa.elegir(paso.armas, a.build, s.nivelBaseActual, Registro.datos,
                    roidle.nucleo.ArmaDeRecompensa.clases(roidle.nucleo.DirectorDeEquipo.claseDe(a.claseId), a.build), a.mochila)
                if (arma != null) una("ea:${paso.mision}", 60_000) {
                    Registro.anotar("[${a.quien()}] Prueba de clase: la entrego con ${paso.armas.firstOrNull { it.first == arma }?.second ?: arma}.")
                    s.misionV2("receber", paso.mision, arma)
                }
            }
            is roidle.nucleo.PasoPiloto.Npc -> Registro.cambioDeClase[clave] = "Prueba: ${paso.texto}"
            is roidle.nucleo.PasoPiloto.Esperar -> Registro.cambioDeClase[clave] = "Prueba: ${paso.texto}"
            else -> Unit
        }
    }

    /**
     * El piloto de misiones de un acompañante (v1.264, [Acompanante.piloto]): lo que hace la principal, él también (su Historia mientras ella
     * hace la suya y, de lo que elegiste para ella, lo que él también tiene: [roidle.nucleo.MisionesDelGrupo.sincronizar]). Acepta, entrega,
     * abre y cierra sus escenas, elige el arma del premio y compra lo que piden él, una cosa a la vez; lo que hay que cazar lo caza el grupo
     * con la principal ([Acompanante.cazasDelGrupo]: el piloto de ella lo pone en su cola y lleva a todos a ese mapa). Nadie lo hace solo.
     * Antes su Historia no avanzaba nunca y sus misiones había que hacerlas a mano, cada una por su cuenta. Con las mismas condiciones que su
     * prueba de clase con el grupo: sin el grupo de la app, con el piloto de la principal en pausa o él aparte, espera.
     */
    private fun misionesAcompanante(c: Companero, lider: Companero? = null) {
        val a = c.a; val s = c.sesion; val p = a.piloto
        val ahora = System.currentTimeMillis()
        if (ahora - c.misionesRevisadasEn < 5_000) return
        c.misionesRevisadasEn = ahora
        // Lo de su líder: la cuenta del lugar 0 o, desde la v1.292, la acompañante que lleva su grupo ([lider]).
        val suPiloto = lider?.a?.piloto ?: Registro.piloto
        val quienLleva = lider?.a?.quien() ?: nombrePrincipal.ifBlank { "su líder" }
        /** Lo de cazar cambió: su líder lo ve ya. */
        fun avisarAlLider() { if (lider != null) lider.misionesRevisadasEn = 0L else sesion?.let { pilotear(it) } }
        /** Lo suyo deja de estar en el piloto de su líder (enseguida, sin esperar su vuelta). */
        fun soltarCazas() { if (a.cazasDelGrupo.isNotEmpty()) { a.cazasDelGrupo = emptyList(); avisarAlLider() } }
        val porQueNo = if (lider != null) when {
            lider.a.paso == Paso.DETENIDO -> "$quienLleva, que lleva su grupo, no está conectada"
            lider.a.piloto.pausado -> "el piloto de $quienLleva, que lleva su grupo, está en pausa"
            !conSuLider(c) -> "está aparte del grupo"
            else -> null
        } else when {
            // Con la cuenta del lugar 0 fuera de la app, al grupo lo lleva el líder del juego: lo suyo, solo si juega sola (v1.278: antes no
            // decía cómo).
            ranurasExternas != null || sesion == null -> "al grupo lo lleva $quienLleva desde fuera de la app; para que haga lo suyo, ponla a jugar sola"
            !grupoHaceMisiones() -> "sin el grupo de la app cazando (o con el piloto de $quienLleva en pausa)"
            !conElGrupo(c) -> "está aparte del grupo"
            else -> null
        }
        if (porQueNo != null) {
            soltarCazas()
            a.pilotoTextos = emptyMap()
            a.pilotoTexto = if (p.cola.isEmpty()) "" else "Su piloto espera: $porQueNo."
            return
        }
        if (a.paso != Paso.CAZANDO || s.enMandado || s.muerto || s.viajando) return
        val lista = a.misiones ?: run { s.pedirMisiones(); return }
        // Lo que hace su líder, él también. Lo que la app pone sola en la cola de ella (sus cursos, su prueba, lo del grupo), no.
        val deElla = if (lider != null) lider.a.misiones else Registro.misiones
        val historiaTerminada = (if (lider != null) lider.a.historia else Registro.historia)?.terminada == true
        // Si ella llegó al fin de las Crónicas, la Historia de él sigue (su piloto la quitó de la cola por eso, no porque la dejaras).
        // Lo de relleno de ella (v1.276: la Jornada, los contratos repetidos) tampoco: la Jornada de cada uno avanza con lo que caza el grupo en
        // ese mapa, y lo de relleno no frena al pase (puesto en el piloto de él, entraba en el de ella como algo del grupo, que sí lo frena).
        val cambio = roidle.nucleo.MisionesDelGrupo.sincronizar(suPiloto.cola.toList(), lista, p.cola.toList(), c.espejadas,
            historiaTerminada) { id -> id in suPiloto.relleno || when {
                deElla == null -> id in automaticasEnCola || id.startsWith("grupo:")
                lider != null -> esAutomaticaDe(lider, id, deElla)
                else -> esAutomatica(id, deElla)
            } }
        for (id in cambio.agregar) {
            // Lo que le quitaste a su piloto no vuelve (v1.275: antes volvía a los 5 s). Lo que su líder tomó sola es solo también para él:
            // con su Historia en el estilo «Só itens», no la sigue (no se cambia su estilo por eso).
            if (id in p.quitadasPorTi) continue
            if (id in suPiloto.solas) {
                // Con «Hacer las misiones solas» apagado en su ficha (v1.281), lo que ella tomó sola no se le copia.
                if (!haceSolo("misiones", a.nombre)) continue
                if (id == roidle.nucleo.PilotoDeMisiones.HISTORIA && a.historia?.pausada == true) continue
                if (!p.agregarSola(id, ahora)) continue
            } else p.agregar(id)
            c.espejadas += id
            Registro.anotar("[${a.quien()}] Piloto de misiones: " + (if (id == roidle.nucleo.PilotoDeMisiones.HISTORIA) "sigo mi Historia"
                else "hago «${lista.misiones.firstOrNull { it.id == id }?.nombre ?: id}»") + " con el grupo, como $quienLleva.")
        }
        for (id in cambio.quitar) { p.quitar(id); c.espejadas -= id }
        c.espejadas.retainAll(p.cola.toSet())
        // El mapa de lo que caza tiene que abrir para todo el grupo (como el piloto de su líder).
        val nivelMin = if (lider != null) nivelMinimoDeSuGrupo(lider) else nivelMinimoDelGrupo()
        planDeMisionesConElGrupo(c, lista, nivelMin, if (lider != null) roidle.nucleo.Lugar.base(lider.sesion.mapaConCanal) else Registro.mapaActual)
        if (p.cola.isEmpty()) { a.pilotoTexto = ""; a.pilotoTextos = emptyMap(); soltarCazas(); return }
        p.nivelPersonaje = nivelMin
        // Lo caza el grupo con su líder, pero él tiene que estar ahí para que cuente: lo que no le abre a él espera (v1.305).
        p.nivelPropio = a.nivel?.toInt() ?: s.nivelBaseActual
        p.elDeMenorNivel = if (lider != null) null else elDeMenorNivel(p.nivelPersonaje)
        // Lo caza el grupo con la lista del piloto de la principal (que se protege con todo el grupo, v1.271): aquí no se toca.
        p.protegerIgnorados = null
        prepararCompras(p, a)
        val pasos = p.decidirCada(lista, Registro.catalogo, a.mapa, a.historia, a.escena, ahora)
        val quien = "[${a.quien()}] "
        val nombre = { id: String -> if (id == roidle.nucleo.PilotoDeMisiones.HISTORIA) "Historia" else lista.misiones.firstOrNull { it.id == id }?.nombre ?: id }
        // Cada acción una vez cada 20 s (la lista tarda en volver con el cambio); lo anotado hace más de 10 min se olvida.
        c.accionesMision.entries.removeIf { ahora - it.value > 10 * 60_000L }
        var hizo = false
        fun una(clave: String, espera: Long = 20_000L, f: () -> Unit) {
            if (hizo || ahora - (c.accionesMision[clave] ?: 0L) < espera) return
            c.accionesMision[clave] = ahora; hizo = true; f()
        }
        fun avisoUnaVez(clave: String, titulo: String, texto: String) { if (c.avisosMision.add(clave)) avisar(AVISO_MISION, titulo, texto) }
        val cazas = ArrayList<roidle.nucleo.Mision>()
        val textos = LinkedHashMap<String, String>()
        for ((id, paso) in pasos) textos[id] = when (paso) {
            is roidle.nucleo.PasoPiloto.Cazar -> {
                val titulo = if (id == roidle.nucleo.PilotoDeMisiones.HISTORIA) a.historia?.actual?.titulo ?: paso.objetivo.texto else nombre(id)
                cazas += roidle.nucleo.MisionesDelGrupo.deCaza(a.ranura, id, paso, titulo)
                val donde = paso.objetivo.mapaNombre ?: Registro.datos.mapas[paso.mapa]?.nombre ?: paso.mapa
                "«${if (id == roidle.nucleo.PilotoDeMisiones.HISTORIA) "Historia: $titulo" else titulo}»: ${paso.objetivo.texto} ${paso.objetivo.progreso()} · lo caza el grupo en $donde" +
                    (if (lider == null && ConOtroTelefono.sigue) " ${cuandoSeCaza(a.quien(), id)}" else "")
            }
            is roidle.nucleo.PasoPiloto.AccionHistoria -> {
                una("h:${paso.acao}:${paso.id}") { s.misionV2(paso.acao, paso.id) }
                "Historia: ${if (paso.acao == "aceitar") "acepta" else "recibe"} «${paso.titulo}»."
            }
            is roidle.nucleo.PasoPiloto.PedirEscena -> {
                // El servidor a veces no manda los diálogos: tras dos intentos, se da por vista.
                una("pe:${paso.cena}") {
                    val n = (c.intentosEscena[paso.cena] ?: 0) + 1; c.intentosEscena[paso.cena] = n
                    if (n <= 2) s.pedirEscena(paso.cena) else s.verEscena(paso.cena, null)
                }
                "Historia: abre la escena."
            }
            is roidle.nucleo.PasoPiloto.CerrarEscena -> { una("ce:${paso.cena}") { s.verEscena(paso.cena, null) }; "Historia: escucha la escena." }
            is roidle.nucleo.PasoPiloto.Escoger -> {
                una("es:${paso.cena}") {
                    Registro.anotar("${quien}Historia: ${paso.pregunta?.let { "«$it»" } ?: "la escena pregunta algo"} → elijo «${paso.rotulo}».")
                    p.escogida(paso.cena, ahora)
                    s.verEscena(paso.cena, paso.opcion)
                }
                "Historia: elige «${paso.rotulo}»."
            }
            roidle.nucleo.PasoPiloto.EstiloAventura -> {
                una("estilo", 60_000L) {
                    Registro.anotar("${quien}Misiones: estaban en el estilo «Solo objetos» y así la Historia no anda; las paso a «Aventura completa».")
                    p.estiloPedido(ahora)
                    s.estiloMisiones("aventura")
                }
                "Historia: pasa sus misiones a «Aventura completa» para seguirla."
            }
            is roidle.nucleo.PasoPiloto.Aceptar -> { una("a:${paso.mision}") { s.mision("iniciar", paso.mision) }; "Acepta «${nombre(paso.mision)}»." }
            is roidle.nucleo.PasoPiloto.Entregar -> { una("e:${paso.mision}") { s.mision("finalizar", paso.mision) }; "Entrega «${nombre(paso.mision)}»." }
            is roidle.nucleo.PasoPiloto.ElegirArma -> {
                // El arma del tipo de su build; si ninguna lo es, la eliges tú (un aviso por misión).
                val arma = roidle.nucleo.ArmaDeRecompensa.elegir(paso.armas, a.build, s.nivelBaseActual, Registro.datos,
                    roidle.nucleo.ArmaDeRecompensa.clases(roidle.nucleo.DirectorDeEquipo.claseDe(a.claseId), a.build), a.mochila)
                if (arma != null) {
                    val cual = paso.armas.firstOrNull { it.first == arma }?.second ?: "el arma $arma"
                    una("ea:${paso.mision}") {
                        Registro.anotar("$quien«${nombre(paso.mision)}»: elijo $cual (el tipo de arma de su build).")
                        s.misionV2("receber", paso.mision, arma)
                    }
                    "Entrega «${nombre(paso.mision)}» con $cual (el arma de su build)."
                } else {
                    avisoUnaVez("arma:${paso.mision}", "${a.nombre}: elige su arma", "«${nombre(paso.mision)}» está lista y ninguna arma es del tipo de su build: elígela en el juego.")
                    "«${nombre(paso.mision)}» lista: elige el arma de premio en el juego."
                }
            }
            is roidle.nucleo.PasoPiloto.Comprar -> {
                val queCosa = paso.compras.joinToString(", ") { "${it.cantidad} × ${Registro.datos.objeto(it.itemId)?.nombre ?: "objeto ${it.itemId}"}" }
                // Una salida por compra (la misma, cada 3 min como mucho): si no sumó nada, su piloto la cuenta como fallida.
                una("compra:${paso.mision}:" + paso.compras.joinToString(",") { "${it.itemId}" }, 180_000L) {
                    val porQue = comprarParaMision(c, paso, nombre(paso.mision))
                    when {
                        porQue == null -> p.compraPedida(paso, ahora)
                        porQue.isNotEmpty() -> {
                            Registro.anotar("${quien}Misión «${nombre(paso.mision)}»: no salgo a comprar $queCosa: $porQue.")
                            paso.compras.forEach { p.compraFallida(paso.mision, it.itemId, ahora) }
                        }
                        // Ahora no puede (viajando, en otro mandado): en la vuelta siguiente.
                        else -> c.accionesMision.remove("compra:${paso.mision}:" + paso.compras.joinToString(",") { "${it.itemId}" })
                    }
                }
                "«${nombre(paso.mision)}»: compra $queCosa en ${paso.tienda.nombre}."
            }
            is roidle.nucleo.PasoPiloto.Npc -> {
                avisoUnaVez("npc:${paso.mision}", "${a.nombre}: falta algo dentro del juego", paso.texto)
                paso.texto
            }
            is roidle.nucleo.PasoPiloto.Esperar -> paso.texto
            // Lo del almacén es solo de la principal; «Listo» no sale de aquí.
            is roidle.nucleo.PasoPiloto.Retirar, roidle.nucleo.PasoPiloto.Listo -> ""
        }
        a.pilotoTextos = textos
        a.pilotoTexto = textos.values.firstOrNull { it.isNotBlank() }.orEmpty()
        // Lo de cazar va al piloto de su líder: si cambió (otro paso, otro mapa), ella lo ve ya.
        val firma = { l: List<roidle.nucleo.Mision> -> l.map { m -> Triple(m.id, m.objetivos.firstOrNull()?.id, m.objetivos.firstOrNull()?.mapa) } }
        val antes = firma(a.cazasDelGrupo)
        a.cazasDelGrupo = cazas
        if (firma(cazas) != antes) avisarAlLider()
    }

    /**
     * El piloto de misiones de quien juega por su cuenta (v1.269, [Acompanante.piloto]): como el de la principal, una cosa a la vez, y lo de
     * cazar lo caza él: va al mapa de la misión con una config que caza (también si en el grupo solo apoya), ignorando a los demás monstruos
     * del mapa, y al terminar vuelve a su mapa y a lo que ignoraba. Lo que hace lo eliges tú en su ficha (sus cursos del Eden van solos). Su
     * prueba de clase va primero. Antes un acompañante solo podía hacer sus misiones con el grupo y la principal.
     */
    private fun misionesPorSuCuenta(c: Companero) {
        val a = c.a; val s = c.sesion; val p = a.piloto
        val ahora = System.currentTimeMillis()
        if (ahora - c.misionesRevisadasEn < 5_000) return
        c.misionesRevisadasEn = ahora
        // Lo de relleno de su piloto (v1.276) cede a lo suyo: su farmeo del equipo y su pase. A sus cartas no (v1.277): van aparte, después de
        // sus misiones. Al volver, su caza se pide de nuevo.
        val cede = c.objetivo?.takeIf { it.tipo.antesQueElRelleno }?.let { o -> when (o.tipo) {
            roidle.nucleo.CazaPorSuCuenta.Tipo.EQUIPO -> "su farmeo del equipo"
            roidle.nucleo.CazaPorSuCuenta.Tipo.CARTAS -> "sus cartas"
            roidle.nucleo.CazaPorSuCuenta.Tipo.PASE -> "su Pase de Batalla"
        } }
        if (p.cedeA != null && cede == null) c.cazaPiloto = ""
        p.cedeA = cede
        s.intervaloMisiones = if (p.activo) 30_000L else 120_000L
        // Lo que el grupo cazaba para él (de cuando iba con el grupo) deja el piloto de la principal.
        if (a.cazasDelGrupo.isNotEmpty()) { a.cazasDelGrupo = emptyList(); sesion?.let { pilotear(it) } }
        c.edenEnSuPiloto.retainAll(p.cola.toSet())
        // Llevando un grupo (v1.292): lo que las suyas tienen para cazar entra a su piloto, como al de la cuenta del lugar 0 con el suyo: sus
        // cursos del Eden al final y lo de sus pilotos detrás de la misma suya (lo que cazan juntas cuenta para todas) o al final.
        val (deSuGrupo, edenDeSuGrupo) = misionesDeSuGrupo(c)
        for (m in edenDeSuGrupo) if (m.id !in p.cola) { p.agregar(m.id); Registro.anotar("[${a.quien()}] Eden: el grupo caza «${m.nombre}».") }
        for (m in deSuGrupo) if (m.id !in p.cola) {
            roidle.nucleo.MisionesDelGrupo.insertar(p.cola, m.id)
            Registro.anotar("[${a.quien()}] Piloto: el grupo caza «${m.nombre}» cuando le toque.")
        }
        /** Deja de cazar lo de una misión: su mapa propio se vuelve a elegir enseguida. */
        fun sinCaza() { c.junta = null; if (c.mapaDelPiloto != null) { c.mapaDelPiloto = null; c.cazaPiloto = ""; c.mapaPropioEn = 0L } }
        if (p.cola.isEmpty() || p.pausado) {
            sinCaza(); devolverEvitadosAcompanante(c)
            a.pilotoTextos = emptyMap()
            a.pilotoTexto = if (p.pausado && p.cola.isNotEmpty()) "Su piloto está en pausa: caza en su mapa." else ""
            return
        }
        if (a.paso != Paso.CAZANDO || s.enMandado || s.muerto || s.viajando) return
        if (enSuPruebaSolo(c)) { sinCaza(); a.pilotoTexto = "Su piloto espera: primero su prueba de clase."; a.pilotoTextos = emptyMap(); return }
        val propia = a.misiones ?: run { s.pedirMisiones(); return }
        val extra = deSuGrupo + edenDeSuGrupo
        val lista = if (extra.isEmpty()) propia else propia.copy(misiones = propia.misiones + extra)
        // El mapa de lo que caza tiene que abrirle a él o, llevando un grupo con las suyas conectadas (v1.292), a la de menor nivel del grupo.
        p.nivelPersonaje = if (a.lideraGrupo && seguidoras(c).isNotEmpty()) nivelMinimoDeSuGrupo(c) else a.nivel?.toInt() ?: s.nivelBaseActual
        // Viaja él: lo que no le abre o adonde el viaje no llega, espera (v1.305).
        p.nivelPropio = a.nivel?.toInt() ?: s.nivelBaseActual; p.mapasSinViaje = s.mapasSinViaje()
        // Caza solo: los agresivos que le hacen daño y vence no se ignoran (v1.271).
        p.protegerIgnorados = { m, l -> Autopiloto.protegerIgnoradosDe(a, m, l) }
        prepararCompras(p, a)
        val paso = p.decidir(lista, Registro.catalogo, a.mapa, a.historia, a.escena, ahora)
        val quien = "[${a.quien()}] "
        while (true) { val av = p.avisos.poll() ?: break; Registro.anotar("${quien}Piloto: $av") }
        val nombre = { id: String -> if (id == roidle.nucleo.PilotoDeMisiones.HISTORIA) "Historia" else lista.misiones.firstOrNull { it.id == id }?.nombre ?: id }
        // Cada acción una vez cada 20 s (la lista tarda en volver con el cambio); lo anotado hace más de 10 min se olvida.
        c.accionesMision.entries.removeIf { ahora - it.value > 10 * 60_000L }
        fun una(clave: String, espera: Long = 20_000L, f: () -> Unit) {
            if (ahora - (c.accionesMision[clave] ?: 0L) < espera) return
            c.accionesMision[clave] = ahora; f()
        }
        fun avisoUnaVez(clave: String, titulo: String, texto: String) { if (c.avisosMision.add(clave)) avisar(AVISO_MISION, titulo, texto) }
        if (paso !is roidle.nucleo.PasoPiloto.Cazar) sinCaza()
        val texto = when (paso) {
            is roidle.nucleo.PasoPiloto.Cazar -> {
                val titulo = if (paso.mision == roidle.nucleo.PilotoDeMisiones.HISTORIA) "Historia: " + (a.historia?.actual?.titulo ?: paso.objetivo.texto) else nombre(paso.mision)
                val donde = paso.objetivo.mapaNombre ?: Registro.datos.mapas[paso.mapa]?.nombre ?: paso.mapa
                c.mapaDelPiloto = paso.mapa
                // Llevando un grupo (v1.371): lo que la misión pide juntar lo recogen solo las que lo juntan, con la regla de ese grupo.
                val junta = if (!a.lideraGrupo) null else seguidoras(c).filter { conSuLider(it) }.takeIf { it.isNotEmpty() }?.let { suyas ->
                    juntaDeLaMision(paso, titulo, c, suyas, a.numeroDeGrupo?.let { Preferencias.reparto(this).grupo(it).botinComun } ?: true)
                }
                if (junta?.recogen != c.junta?.recogen || junta?.itemId != c.junta?.itemId) {
                    anotarJunta(quien, junta)
                    c.ultimaRecogida = 0L; seguidoras(c).forEach { it.ultimaRecogida = 0L }
                }
                c.junta = junta
                // Lo que ignora siempre, para devolverlo al terminar (como la principal): se guarda antes de la primera caza.
                if (a.nombre.isNotBlank() && Preferencias.evitarAntesDelPiloto(this, a.nombre) == null)
                    a.config?.let { cfg -> Preferencias.guardarEvitarAntesDelPiloto(this, a.nombre, EditarConfig.evitadosDe(cfg)) }
                val suyos = a.nombre.takeIf { it.isNotBlank() }?.let { Preferencias.evitarAntesDelPiloto(this, it) } ?: a.config?.let { EditarConfig.evitadosDe(it) }.orEmpty()
                // Sin saber quién hay en el mapa, lo que ignora se queda, menos el monstruo de la misión. Su config ([configurarAcompanante]) lo usa.
                val ignorar = paso.ignorar ?: suyos.filter { it != paso.objetivo.monstruo }
                if (ignorar != c.ignorarMision) { c.ignorarMision = ignorar; c.configurarPronto = true }
                val ahi = roidle.nucleo.Lugar.base(s.mapaConCanal) == paso.mapa
                val clave = "c:${paso.mision}:${paso.objetivo.id}:${paso.mapa}"
                // Al mapa de la misión una vez (y otra si a los 90 s no llegó); ya ahí, nada más.
                if (!ahi && (clave != c.cazaPiloto || ahora - c.cazaPilotoEn > 90_000L)) {
                    c.cazaPiloto = clave; c.cazaPilotoEn = ahora
                    // Con una config que caza (la de quien caza solo, con los ignorados de la misión; llevando un grupo, la de su papel en el grupo,
                    // v1.292); si no se puede armar, la suya con ellos.
                    val suGrupoAhora = suGrupo(c)
                    val config = try {
                        (if (suGrupoAhora != null) Autopiloto.calcularAcompanante(a, conSuGrupo = suGrupoAhora.map { it.a }, ignorarDelLider = ignorar)
                            else Autopiloto.calcularAcompanante(a, enPrueba = true, ignorarPrueba = ignorar))?.config
                    } catch (e: Exception) { null } ?: a.config?.let { EditarConfig.evitar(it, ignorar) }
                    Registro.anotar("${quien}Misión «$titulo»: ${paso.objetivo.texto} en $donde.")
                    s.viajarYCazar(paso.mapa, config)
                } else if (ahi) c.cazaPiloto = clave
                "«$titulo»: ${paso.objetivo.texto} ${paso.objetivo.progreso()} · lo caza en $donde"
            }
            is roidle.nucleo.PasoPiloto.AccionHistoria -> {
                una("h:${paso.acao}:${paso.id}") { s.misionV2(paso.acao, paso.id) }
                "Historia: ${if (paso.acao == "aceitar") "acepta" else "recibe"} «${paso.titulo}»."
            }
            is roidle.nucleo.PasoPiloto.PedirEscena -> {
                // El servidor a veces no manda los diálogos: tras dos intentos, se da por vista.
                una("pe:${paso.cena}") {
                    val n = (c.intentosEscena[paso.cena] ?: 0) + 1; c.intentosEscena[paso.cena] = n
                    if (n <= 2) s.pedirEscena(paso.cena) else s.verEscena(paso.cena, null)
                }
                "Historia: abre la escena."
            }
            is roidle.nucleo.PasoPiloto.CerrarEscena -> { una("ce:${paso.cena}") { s.verEscena(paso.cena, null) }; "Historia: escucha la escena." }
            is roidle.nucleo.PasoPiloto.Escoger -> {
                una("es:${paso.cena}") {
                    Registro.anotar("${quien}Historia: ${paso.pregunta?.let { "«$it»" } ?: "la escena pregunta algo"} → elijo «${paso.rotulo}».")
                    p.escogida(paso.cena, ahora)
                    s.verEscena(paso.cena, paso.opcion)
                }
                "Historia: elige «${paso.rotulo}»."
            }
            roidle.nucleo.PasoPiloto.EstiloAventura -> {
                una("estilo", 60_000L) {
                    Registro.anotar("${quien}Misiones: estaban en el estilo «Solo objetos» y así la Historia no anda; las paso a «Aventura completa».")
                    p.estiloPedido(ahora)
                    s.estiloMisiones("aventura")
                }
                "Historia: pasa sus misiones a «Aventura completa» para seguirla."
            }
            is roidle.nucleo.PasoPiloto.Aceptar -> { una("a:${paso.mision}") { s.mision("iniciar", paso.mision) }; "Acepta «${nombre(paso.mision)}»." }
            is roidle.nucleo.PasoPiloto.Entregar -> { una("e:${paso.mision}") { s.mision("finalizar", paso.mision) }; "Entrega «${nombre(paso.mision)}»." }
            is roidle.nucleo.PasoPiloto.ElegirArma -> {
                // El arma del tipo de su build; si ninguna lo es, la eliges tú (un aviso por misión).
                val arma = roidle.nucleo.ArmaDeRecompensa.elegir(paso.armas, a.build, s.nivelBaseActual, Registro.datos,
                    roidle.nucleo.ArmaDeRecompensa.clases(roidle.nucleo.DirectorDeEquipo.claseDe(a.claseId), a.build), a.mochila)
                if (arma != null) {
                    val cual = paso.armas.firstOrNull { it.first == arma }?.second ?: "el arma $arma"
                    una("ea:${paso.mision}") {
                        Registro.anotar("$quien«${nombre(paso.mision)}»: elijo $cual (el tipo de arma de su build).")
                        s.misionV2("receber", paso.mision, arma)
                    }
                    "Entrega «${nombre(paso.mision)}» con $cual (el arma de su build)."
                } else {
                    avisoUnaVez("arma:${paso.mision}", "${a.nombre}: elige su arma", "«${nombre(paso.mision)}» está lista y ninguna arma es del tipo de su build: elígela en el juego.")
                    "«${nombre(paso.mision)}» lista: elige el arma de premio en el juego."
                }
            }
            is roidle.nucleo.PasoPiloto.Comprar -> {
                val queCosa = paso.compras.joinToString(", ") { "${it.cantidad} × ${Registro.datos.objeto(it.itemId)?.nombre ?: "objeto ${it.itemId}"}" }
                // Una salida por compra (la misma, cada 3 min como mucho): si no sumó nada, su piloto la cuenta como fallida.
                val clave = "compra:${paso.mision}:" + paso.compras.joinToString(",") { "${it.itemId}" }
                una(clave, 180_000L) {
                    val porQue = comprarParaMision(c, paso, nombre(paso.mision))
                    when {
                        porQue == null -> p.compraPedida(paso, ahora)
                        porQue.isNotEmpty() -> {
                            Registro.anotar("${quien}Misión «${nombre(paso.mision)}»: no salgo a comprar $queCosa: $porQue.")
                            paso.compras.forEach { p.compraFallida(paso.mision, it.itemId, ahora) }
                        }
                        // Ahora no puede (viajando, en otro mandado): en la vuelta siguiente.
                        else -> c.accionesMision.remove(clave)
                    }
                }
                "«${nombre(paso.mision)}»: compra $queCosa en ${paso.tienda.nombre}."
            }
            is roidle.nucleo.PasoPiloto.Npc -> {
                avisoUnaVez("npc:${paso.mision}", "${a.nombre}: falta algo dentro del juego", paso.texto)
                paso.texto
            }
            is roidle.nucleo.PasoPiloto.Esperar -> paso.texto
            // Lo del almacén es solo de la principal.
            is roidle.nucleo.PasoPiloto.Retirar -> ""
            roidle.nucleo.PasoPiloto.Listo -> ""
        }
        // Sin nada que pueda hacer ahora (solo espera): lo que ignoraba vuelve a como estaba.
        if (!p.activo && paso !is roidle.nucleo.PasoPiloto.Cazar) devolverEvitadosAcompanante(c)
        val deQue = when (paso) {
            is roidle.nucleo.PasoPiloto.Cazar -> paso.mision
            is roidle.nucleo.PasoPiloto.Aceptar -> paso.mision
            is roidle.nucleo.PasoPiloto.Entregar -> paso.mision
            is roidle.nucleo.PasoPiloto.ElegirArma -> paso.mision
            is roidle.nucleo.PasoPiloto.Comprar -> paso.mision
            is roidle.nucleo.PasoPiloto.Npc -> paso.mision
            is roidle.nucleo.PasoPiloto.AccionHistoria, is roidle.nucleo.PasoPiloto.PedirEscena, is roidle.nucleo.PasoPiloto.CerrarEscena,
            is roidle.nucleo.PasoPiloto.Escoger, roidle.nucleo.PasoPiloto.EstiloAventura -> roidle.nucleo.PilotoDeMisiones.HISTORIA
            else -> p.actual
        }
        a.pilotoTexto = texto
        a.pilotoTextos = if (deQue != null && texto.isNotBlank()) mapOf(deQue to texto) else emptyMap()
    }

    /**
     * Quien juega por su cuenta terminó (o pausó) su piloto (v1.269): los monstruos que ignoraba vuelven a como estaban antes de su primera
     * caza de una misión. Su config (la de quien caza solo) se arma con ellos hasta que el servidor la tenga así; entonces se olvidan.
     */
    private fun devolverEvitadosAcompanante(c: Companero) {
        val a = c.a
        // Cazando lo suyo (v1.274: su equipo, una carta, su pase), lo que ignora es lo de eso; al dejarlo, vuelve ([soltarObjetivo]).
        if (c.objetivo != null) return
        val antes = a.nombre.takeIf { it.isNotBlank() }?.let { Preferencias.evitarAntesDelPiloto(this, it) }
        if (antes == null) { c.ignorarMision = null; return }
        val cfg = a.config ?: return
        if (EditarConfig.evitadosDe(cfg).toSet() == antes.toSet()) {
            Preferencias.guardarEvitarAntesDelPiloto(this, a.nombre, null)
            c.ignorarMision = null
            Registro.anotar("[${a.quien()}] Piloto: los monstruos que ignoraba vuelven a como estaban.")
            return
        }
        if (c.ignorarMision != antes) { c.ignorarMision = antes; c.configurarPronto = true }
    }

    /**
     * Los cursos del Eden de quien juega por su cuenta (v1.269): como los de la principal, los que tocan (listos, en curso o el sugerido para su
     * nivel) van a su piloto, que los acepta, los caza y los entrega con el arma de su build. Con su prueba de clase pendiente, solo los que ya
     * aceptó (la prueba va primero: un curso nuevo le quitaría el lugar para aceptarla).
     */
    private fun edenPorSuCuenta(c: Companero) {
        val a = c.a
        val ahora = System.currentTimeMillis()
        if (a.paso != Paso.CAZANDO || c.sesion.enMandado || ahora - c.edenRevisadoEn < 15_000) return
        c.edenRevisadoEn = ahora
        val lista = a.misiones ?: return
        val p = a.piloto
        val conPrueba = c.pruebaDeClase != null || c.pruebaPendiente != null
        for (id in roidle.nucleo.PlanDeEden.cola(lista)) {
            if (id in p.cola) continue
            val m = lista.misiones.firstOrNull { it.id == id }
            if (conPrueba && m?.aceptada != true && m?.lista != true) continue
            p.agregar(id); c.edenEnSuPiloto += id
            Registro.anotar("[${a.quien()}] Eden: «${m?.nombre ?: id}» va a su piloto de misiones.")
        }
    }

    // ── Piloto de misiones ──────────────────────────────────────────────────────────────────────
    private var ultimaAccion = ""
    private var ultimaAccionEn = 0L
    private var avisoNpc = ""
    private val intentosEscena = HashMap<String, Int>()
    private var pilotoEstabaActivo = false
    /**
     * El mapa donde la última decisión del piloto mandó a cazar a la principal (v1.289); null si la última no fue cazar (espera, entrega…).
     * Para la vuelta tras morir ([destinoTrasMorirPrincipal]).
     */
    @Volatile private var mapaDelPiloto: String? = null
    /** Cuántas misiones que elegiste tú (no cursos del Eden ni pruebas de clase) había en la cola la última vez. */
    private var elegidasEnCola = 0
    /** El objeto que puso el piloto para avisar cuando cae (el de una misión de juntar): se quita al terminar con ella. */
    private var objetoDelPiloto: Int? = null
    /** Último aviso «¡Cayó…!» por objeto. */
    private val avisoObjetoEn = HashMap<Int, Long>()
    /** Los avisos de los hallazgos (v1.369): solo de los que hay que mirar y uno cada 10 min. */
    private val avisosDeHallazgos = roidle.nucleo.Hallazgos.Avisos()

    /**
     * El aviso de un hallazgo (v1.369): lo que le sirve a quien lo recogió o trae una runa Legendaria. Lo que buscabas y recogió tu principal
     * ya suena con «¡Cayó…!». Llega desde el hilo de quien lo recogió.
     */
    private fun avisarHallazgo(h: roidle.nucleo.Hallazgos.Hallazgo) {
        if (h.buscado && h.quien == Registro.nombrePersonaje) return
        val nombre = Registro.datos.objeto(h.itemId)?.let { roidle.nucleo.EquipoDeBuild.nombreConRanuras(it, h.itemId) } ?: return
        val mapa = Registro.datos.mapas[roidle.nucleo.Lugar.base(h.mapa)]?.nombre ?: h.mapa
        avisosDeHallazgos.de(h, nombre, mapa, System.currentTimeMillis())?.let { (titulo, texto) -> lado.avisar(AVISO_HALLAZGO, titulo, texto) }
    }

    /**
     * Ids que puso la app sola en la cola (cursos del Eden, pruebas de clase): aunque falten un momento de la lista (tras un
     * viaje llega por partes) no cuentan como misiones que elegiste tú. Solo en el hilo de las sesiones.
     */
    private val automaticasEnCola = HashSet<String>()

    /** Las que pone la app sola: los cursos del Eden (de la principal y del grupo) y las pruebas de clase. */
    private fun esAutomatica(id: String, lista: roidle.nucleo.ListaDeMisiones): Boolean =
        id in automaticasEnCola || id.startsWith("grupo:") ||
            lista.misiones.firstOrNull { it.id == id }?.origen?.let { it == "eden" || it == "marco" || it == "eden-grupo" } == true

    /**
     * La principal en el grupo de otro líder hace sola [mision] (su prueba de clase o una misión que elegiste tú): no se va con el
     * líder (ni con el teletransporte del grupo, ni a su llamada, ni al revivir) hasta terminarla, como un acompañante en su prueba
     * (v1.212). null = sigue al líder.
     */
    private fun principalSola(s: Sesion, mision: String?) {
        s.noSeguirAlLider = mision != null
        s.porQueNoSigo = mision?.let { "estoy cazando «$it»" } ?: ""
    }

    /**
     * Lo que el piloto necesita para comprar lo que piden las misiones (v1.213): las tiendas que conoce la app, el zeny que puede
     * gastar y cuántos de cada objeto hay en su mochila (sin lo puesto). [a] null = la principal. El zeny: el que tiene más lo que vende
     * en el mismo viaje, menos el 10 % que guarda siempre, como las pociones (la reserva de «Zeny que nunca se gasta en equipo» es la del
     * equipo: con los 50.000 z de siempre, un personaje nuevo no compraba ni 10 Hierbas Verdes de 10 z y la misión paraba igual).
     */
    private fun prepararCompras(p: roidle.nucleo.PilotoDeMisiones, a: Acompanante?) {
        p.tiendas = Registro.datos.tiendas
        p.zenyLibre = zenyParaMisiones(a)
        p.enMochila = { id -> (a?.mochila ?: Registro.mochila).filter { it.itemId == id && !it.equipado }.sumOf { it.cantidad } }
        // Los cursos del Eden de los acompañantes que caza el grupo (v1.216): lo que piden cuenta en la mochila de cada uno y lo compra él.
        p.bolsaDelGrupo = if (a != null) null else { ranura: Int ->
            companeros.firstOrNull { it.a.ranura == ranura }?.a?.let { ac ->
                roidle.nucleo.PilotoDeMisiones.Bolsa({ id -> ac.mochila.filter { it.itemId == id && !it.equipado }.sumOf { it.cantidad } }, zenyParaMisiones(ac))
            }
        }
        // Lo que se vio en el armazém de la Kafra (v1.215): lo que pide una misión y tienes guardado se saca de ahí. Solo la principal fuera
        // del grupo de otro líder (la visita la saca del grupo, como el armazém automático).
        p.enArmazem = if (a != null || Registro.enGrupoAjeno || ranurasExternas != null) null else
            contenidoArmazem(guardado("armazem"), Registro.nombrePersonaje).takeIf { it.isNotEmpty() }?.let { c -> { id: Int -> c[id] ?: 0 } }
    }

    /**
     * El zeny que [a] (null = la principal) puede gastar en lo que piden sus misiones: el que tiene más lo que vende en el mismo viaje,
     * menos el 10 % que guarda siempre; null = todavía no se sabe.
     */
    private fun zenyParaMisiones(a: Acompanante?): Long? {
        val z = (if (a != null) a.parametro("Zeny") else Registro.parametro("Zeny")) ?: return null
        val vender: (roidle.nucleo.EnMochila) -> Boolean = if (a != null) { o -> a.sePuedeVender(o) } else { o -> Registro.sePuedeVender(o) }
        val vendible = Registro.valorVendible(a?.mochila ?: Registro.mochila, { o -> Registro.cuantoVender(o, if (a != null) a.misiones else Registro.misiones) }, vender)
        return z + vendible - roidle.nucleo.DirectorDeEquipo.reservaOperativa(z)
    }

    /**
     * Sale al armazém de la Kafra a sacar lo que pide una misión ([paso], v1.215), con la visita de siempre ([roidle.nucleo.MandadoDeArmazem]):
     * solo retira (sin pasar del 80 % del peso) y vuelve a cazar donde estaba. null = salió; «» = ahora no puede (viajando, en otro
     * mandado, recién conectado): se intenta en la vuelta siguiente; otro texto = por qué no (cuenta como visita fallida).
     */
    private fun retirarParaMision(s: Sesion, paso: roidle.nucleo.PasoPiloto.Retirar, nombreMision: String): String? {
        if (s.paso != Paso.CAZANDO || !s.protocoloEstable || s.enMandado || s.muerto || s.viajando) return ""
        s.porQueNoVaAlArmazem()?.let { return it }
        // Para la tarifa de la Kafra (la dice al abrir; sin zeny no abre y la visita se pierde).
        if ((Registro.parametro("Zeny") ?: 0L) < 1_000) return "no tiene zeny para la tarifa de la Kafra"
        val pesoMax = Registro.parametro("Peso máximo")?.takeIf { it > 0 } ?: return "todavía no sé cuánto peso lleva"
        val d = Registro.datos
        val nombre = { id: Int -> d.objeto(id)?.nombre ?: "objeto $id" }
        // Sin lugar ni para uno (hasta el 80 % del peso), el viaje no traería nada: cuenta como fallida y el piloto compra o caza.
        if (pesoMax * 80 / 100 - (Registro.parametro("Peso") ?: pesoMax) < paso.retiros.minOf { (d.objeto(it.itemId)?.peso ?: 0).toLong() })
            return "lleva demasiado peso (pasaría del 80 %)"
        val retirar: (List<roidle.nucleo.EnMochila>, List<roidle.nucleo.EnMochila>) -> List<Pair<Int, Int>> = { _, arm ->
            var libre = (pesoMax * 80 / 100 - (Registro.parametro("Peso") ?: pesoMax)).coerceAtLeast(0)
            paso.retiros.flatMap { r ->
                val peso = (d.objeto(r.itemId)?.peso ?: 0).toLong()
                var quedan = r.cantidad
                // Las pilas sueltas (sin refino ni cartas: esas no cuentan para entregar).
                arm.filter { it.itemId == r.itemId && it.cantidad > 0 && it.refino == 0 && it.cartas.none { c -> c > 0 } }.sortedBy { it.indice }.mapNotNull { pila ->
                    val porPeso = if (peso > 0) (libre / peso).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() else Int.MAX_VALUE
                    val n = minOf(quedan, pila.cantidad, porPeso)
                    if (n <= 0) null else { quedan -= n; libre -= n * peso; pila.indice to n }
                }
            }
        }
        val m = roidle.nucleo.MandadoDeArmazem(s.mapaParaVolver, { emptyList() }, retirar, nombreDe = nombre)
        if (!s.iniciarArmazem(m)) return s.porQueNoVaAlArmazem() ?: ""
        guardado("armazem").edit().putLong("visita:${Registro.nombrePersonaje}", System.currentTimeMillis()).apply()
        Registro.anotar("Misión «$nombreMision»: voy al almacén de la Kafra a sacar " + paso.retiros.joinToString(", ") { "${it.cantidad} × ${nombre(it.itemId)}" } + " (lo pide para entregar).")
        return null
    }

    /**
     * Sale a comprar lo que una misión pide entregar ([paso], v1.213), con el mandado de tienda de siempre: vende primero lo que se vende,
     * compra hasta tener lo que pide la misión (guardando el 10 % del zeny, como las pociones, y sin pasar del 70 % del peso) y vuelve a cazar. [c] null = la
     * principal. null = salió; «» = ahora no puede (viajando, en otro mandado, recién conectado): se intenta en la vuelta siguiente; otro
     * texto = por qué no (cuenta como compra fallida).
     */
    private fun comprarParaMision(c: Companero?, paso: roidle.nucleo.PasoPiloto.Comprar, nombreMision: String): String? {
        val a = c?.a
        val ss = c?.sesion ?: sesion?.takeIf { ranurasExternas == null } ?: return ""
        if (ss.paso != Paso.CAZANDO || !ss.protocoloEstable || ss.enMandado || ss.muerto || ss.viajando) return ""
        val d = Registro.datos
        val mo = a?.mochila ?: Registro.mochila
        val zeny = (if (a != null) a.parametro("Zeny") else Registro.parametro("Zeny")) ?: return "todavía no sé cuánto zeny tiene"
        val peso = if (a != null) a.parametro("Peso") else Registro.parametro("Peso")
        val pesoMax = if (a != null) a.parametro("Peso máximo") else Registro.parametro("Peso máximo")
        if (peso == null || pesoMax == null || pesoMax <= 0) return "todavía no sé cuánto peso lleva"
        val vender: (roidle.nucleo.EnMochila) -> Boolean = if (a != null) { o -> a.sePuedeVender(o) } else { o -> Registro.sePuedeVender(o) }
        val cuanto: (roidle.nucleo.EnMochila) -> Int = { o -> Registro.cuantoVender(o, if (a != null) a.misiones else Registro.misiones) }
        // Hasta el 70 % del peso, contando lo que vende en el mismo viaje (como «Comprar y poner»).
        val libre = pesoMax * 70 / 100 - peso
        if (libre + Registro.pesoVendible(mo, cuanto, vender) < paso.compras.minOf { d.objeto(it.itemId)?.peso ?: 0 }) return "lleva demasiado peso (pasaría del 70 %)"
        val reserva = roidle.nucleo.DirectorDeEquipo.reservaOperativa(zeny)
        // Vuelve a cazar donde estaba (con su canal); si ya está en la ciudad de la tienda, se queda y el piloto lo manda al siguiente mapa.
        val volver = (ss.mapaParaVolver.ifBlank { a?.mapa ?: Registro.mapaActual }).ifBlank { null }?.takeIf { it.substringBefore('@') != paso.tienda.mapa }
        val nombre = { id: Int -> d.objeto(id)?.nombre ?: "objeto $id" }
        val mandado = roidle.nucleo.MandadoDeTienda(paso.tienda, vender, paso.compras.map { it.itemId to it.hasta },
            // El precio de la wiki puede no ser el de la tienda: hasta el doble se paga (el 10 % del zeny no se toca nunca).
            paso.gasto * 2, volver, if (a != null) a.config else Registro.config, { id -> d.objeto(id)?.peso ?: 0 }, libre,
            nombreDe = nombre, reservaZeny = reserva,
            preciosMaximos = paso.compras.associate { it.itemId to (it.precio.toLong() * 2).coerceAtMost(Int.MAX_VALUE.toLong()).toInt() },
            cuantoVender = cuanto)
        if (!ss.irDeCompras(mandado)) return ""
        val quien = a?.let { "[${it.quien()}] " } ?: ""
        Registro.anotar("${quien}Misión «$nombreMision»: voy a ${paso.tienda.nombre} a comprar " +
            paso.compras.joinToString(", ") { "${it.cantidad} × ${nombre(it.itemId)}" } + " (≈ ${"%,d".format(paso.gasto)} z; lo pide para entregar).")
        return null
    }

    /**
     * Las misiones de quien va delante aquí ([base]) con las de las demás cuentas del grupo, que su piloto [p] caza como suyas; las que aparecen entran en su
     * cola, cada una en su sitio. Los cursos del Eden y las pruebas de clase de los acompañantes: el grupo los caza junto. Desde v1.264 también lo que su
     * piloto de misiones tiene para cazar (su Historia y sus misiones). Con los dos teléfonos juntos (v1.385), en el que lleva el grupo también lo que piden
     * cazar las del otro ([roidle.nucleo.CuentaCompartida.cazas]); en el que lo sigue, las de aquí, que es lo que él pide.
     */
    private fun conLasDelGrupo(p: roidle.nucleo.PilotoDeMisiones, base: roidle.nucleo.ListaDeMisiones): roidle.nucleo.ListaDeMisiones {
        val deAlla = if (!grupoHaceMisiones()) emptyList() else lasDeAlla().flatMap { a ->
            a.compartida?.cazas.orEmpty().map { roidle.nucleo.MisionesDelGrupo.delOtroTelefono(a.ranura, it, a.quien()) } }
        val cursos = edenDelGrupo()
        val pruebas = pruebasDelGrupo() + deAlla.filter { it.tipo == roidle.nucleo.MisionesDelGrupo.PRUEBA }
        val misiones = misionesDelGrupo() + deAlla.filter { it.tipo != roidle.nucleo.MisionesDelGrupo.PRUEBA }
        val extra = cursos + pruebas + misiones
        if (extra.isEmpty()) return base
        val lista = base.copy(misiones = base.misiones + extra)
        // El curso de un acompañante entra a la cola apenas aparece (antes, solo en la revisión del Eden de cada minuto).
        for (m in cursos) if (m.id !in p.cola) { p.agregar(m.id); Registro.anotar("Eden: el grupo caza «${m.nombre}».") }
        // Su Historia y sus misiones (v1.264): detrás de la misma de la principal (lo que cazan juntos cuenta para todos); lo que solo
        // tiene él, al final.
        for (m in misiones) if (m.id !in p.cola) {
            roidle.nucleo.MisionesDelGrupo.insertar(p.cola, m.id)
            Registro.anotar("Piloto: el grupo caza «${m.nombre}» cuando le toque.")
        }
        // La prueba de clase de un acompañante va antes que los cursos del Eden (después de la prueba de la principal, si hay):
        // cambiar de clase es lo que más le sube.
        for (m in pruebas) if (m.id !in p.cola) {
            val i = if (p.cola.firstOrNull()?.let { id -> lista.misiones.firstOrNull { it.id == id }?.origen == "marco" } == true) 1 else 0
            p.cola.add(minOf(i, p.cola.size), m.id)
            Registro.anotar("Cambio de clase: el grupo caza «${m.nombre}» con él.")
        }
        return lista
    }

    /** El paso de su Historia que pedía cazar cada una del otro teléfono, por su ranura ([turnosDeAlla]). */
    private val historiaDeAlla = HashMap<Int, String>()

    /**
     * Los turnos de las misiones con las del otro teléfono (v1.385), como entre las de uno solo (v1.283): la que entregó un paso de su Historia (ahora pide
     * otro) pasa detrás de las demás. Las misiones que entrega salen de lo que pide, y el piloto ya le da el turno a la siguiente.
     */
    private fun turnosDeAlla(p: roidle.nucleo.PilotoDeMisiones, lista: roidle.nucleo.ListaDeMisiones) {
        if (!ConOtroTelefono.sincronizados) { historiaDeAlla.clear(); return }
        for (a in lasDeAlla()) {
            val paso = a.compartida?.cazas?.firstOrNull { it.que == roidle.nucleo.CuentaCompartida.CazaPedida.Que.HISTORIA }?.nombre ?: continue
            val antes = historiaDeAlla.put(a.ranura, paso)
            if (antes != null && antes != paso) p.cederTurno("${a.ranura}", lista)?.let {
                Registro.anotar("[${a.quien()}] Historia: entregó su paso; por turnos en el grupo, ahora le toca a $it.")
            }
        }
    }

    /** De quién es [id], de la cola de quien va delante aquí, y cuál es para su dueña. */
    private fun duenaYMision(id: String): Pair<String, String> {
        val suya = roidle.nucleo.MisionesDelGrupo.suya(id) ?: return laPrincipal() to id
        return roidle.nucleo.PilotoDeMisiones.ranuraDelGrupo(id)?.let { Acompanantes.quienEs(it) }.orEmpty() to suya
    }

    /** Cuándo se caza [mision] de [quien], de este teléfono, mientras el grupo lo lleva el otro (v1.385), para los textos. */
    private fun cuandoSeCaza(quien: String, mision: String): String = when {
        !ConOtroTelefono.sincronizados -> "cuando sea el turno de este teléfono (ahora el grupo lo lleva ${ConOtroTelefono.quien})"
        ConOtroTelefono.cazaAhora(quien, mision) -> "ahora (el grupo lo lleva ${ConOtroTelefono.quien}, en el otro teléfono)"
        else -> "cuando le toque (el grupo lo lleva ${ConOtroTelefono.quien}, en el otro teléfono)"
    }

    /** Hace lo que decide el piloto (en el hilo de la sesión), sin repetir la misma orden seguido. */
    private fun pilotear(s: Sesion) {
        val p = Registro.piloto
        // Lo de relleno (v1.276) cede a lo que cazan el pase o el farmeo del equipo (a las cartas no, v1.277); al volver, su caza se pide de nuevo.
        val cede = cedeRellenoA()
        if (p.cedeA != null && cede == null) ultimaAccion = ""
        p.cedeA = cede
        s.intervaloMisiones = if (p.activo) 30_000L else 120_000L
        // Fuera del grupo de otro líder (o al dejarlo), la principal vuelve a seguir al líder como siempre (ver [principalSola]).
        if (!Registro.grupoMiembro) principalSola(s, null)
        if (Registro.paso != Paso.CAZANDO || s.enMandado) return
        val base = Registro.misiones ?: return
        val lista = conLasDelGrupo(p, base)
        turnosDeAlla(p, lista)
        if (p.cola.isEmpty() && !pilotoEstabaActivo) { principalSola(s, null); devolverEvitadosDelPiloto(s); Registro.pilotoTexto = ""; Registro.pilotoMision = null; mapaDelPiloto = null; reglaDeLaMision(null, null); return }
        val ahora = System.currentTimeMillis()
        fun una(clave: String, espera: Long, f: () -> Unit) {
            if (clave != ultimaAccion || ahora - ultimaAccionEn > espera) { ultimaAccion = clave; ultimaAccionEn = ahora; f() }
        }
        val nombre = { id: String -> lista.misiones.firstOrNull { it.id == id }?.nombre ?: id }
        // Con el grupo, el nivel del menor de todos los conectados: el mapa de cada misión tiene que abrirles (si el suyo no, el piloto
        // caza en otro donde vive el mismo monstruo). Antes solo para los monstruos sin mapa, y con los que estaban cazando en ese momento.
        val conGrupo = Preferencias.grupo(this).activo && ranurasExternas == null
        p.nivelPersonaje = Registro.luchador()?.nivel?.let { yo -> if (conGrupo) Autopiloto.nivelDeAcceso(yo) else yo } ?: 0
        // Quien viaja es ella (v1.305): un mapa que no le abre a ella, o adonde el viaje no llegó varias veces, espera sin el turno. Antes lo
        // que elegiste tú iba igual y el viaje se pedía cada 90 s para siempre, con el bot apagado en la ciudad.
        p.nivelPropio = Registro.luchador()?.nivel ?: 0
        p.mapasSinViaje = s.mapasSinViaje()
        // Por quién espera un mapa que no abre para todo el grupo (v1.289).
        p.elDeMenorNivel = if (conGrupo) elDeMenorNivel(p.nivelPersonaje) else null
        // Los agresivos que hacen daño y el grupo vence no se ignoran (v1.271): el bot también los mata, para que no se junten.
        p.protegerIgnorados = { m, l -> Autopiloto.protegerIgnorados(m, l) }
        prepararCompras(p, null)
        val decidido = p.decidir(lista, Registro.catalogo, Registro.mapaActual, Registro.historia, Registro.escena, ahora, mapaDeOtro = ConOtroTelefono.sigue)
        // Lo que el piloto dejó por su cuenta (v1.276: un mapa de relleno donde no avanzaba).
        while (true) { val av = p.avisos.poll() ?: break; Registro.anotar("Piloto: $av") }
        // En el grupo de otro líder (uno de tus personajes, que el grupo sigue): los cursos del Eden no la sacan del grupo, el líder
        // decide el mapa; su prueba de clase y lo que elegiste tú, sí: va sola y vuelve con el líder al terminar (v1.212: el piloto la
        // mandaba al mapa de la misión cada 90 s y el grupo la traía de vuelta con el líder a los 25 s de llegar, sin fin).
        // Lo que tomó solo (v1.275), como los cursos: tampoco la saca del grupo; el líder decide el mapa.
        // Con el grupo en dos teléfonos (v1.385), mientras lo lleva el otro, todo lo de cazar espera el turno de este (también lo que elegiste tú; su prueba de
        // clase no: va sola, como siempre) y se adelanta lo que no mueve al grupo: aceptar, entregar, una escena, comprar.
        val conElLider = { id: String -> lista.misiones.firstOrNull { it.id == id }?.origen.let { it == "eden" || ConOtroTelefono.sigue && it != "marco" } || id in p.solas }
        val esperaAlLider = Registro.grupoMiembro && decidido is roidle.nucleo.PasoPiloto.Cazar && conElLider(decidido.mision)
        val paso = if (esperaAlLider && ConOtroTelefono.sigue)
            p.sinCazar(lista, Registro.catalogo, Registro.mapaActual, Registro.historia, Registro.escena, ahora) ?: decidido else decidido
        val edenConLider = esperaAlLider && paso === decidido
        val esperaTurno = edenConLider && ConOtroTelefono.sigue
        mapaDelPiloto = (paso as? roidle.nucleo.PasoPiloto.Cazar)?.takeIf { !esperaTurno }?.mapa?.let { roidle.nucleo.Lugar.base(it) }
        principalSola(s, p.actual?.takeIf { Registro.grupoMiembro && p.activo && paso !is roidle.nucleo.PasoPiloto.Listo && !conElLider(it) }?.let { nombre(it) })
        // v1.371: lo que la misión pide juntar lo recogen solo los que lo juntan y, si lo elegiste, cada uno caza su zona ([reglaDeLaMision]).
        (paso as? roidle.nucleo.PasoPiloto.Cazar)?.takeIf { conGrupo && !Registro.grupoMiembro }.let { reglaDeLaMision(it, it?.let { c -> nombre(c.mision) }) }
        // ¿Queda en la cola algo que elegiste tú? Los cursos del Eden y las pruebas de clase los pone la app: al terminarlos no
        // hay aviso de «Misiones terminadas», aunque queden cursos en la cola. Se cuenta después de decidir (lo entregado ya
        // salió de la cola) y con lo que puso la app recordado aparte: una misión que faltaba un momento de la lista contaba
        // como tuya y avisaba «Misiones terminadas» sin que hubieras elegido ninguna.
        automaticasEnCola.retainAll(p.cola.toSet())
        // Lo que toma solo (v1.275) tampoco: el aviso es de lo que elegiste tú.
        val elegidasAhora = p.cola.count { id -> !esAutomatica(id, lista) && id !in p.solas }
        if (elegidasEnCola > 0 && elegidasAhora == 0) avisar(AVISO_MISION, "Misiones terminadas", "El piloto entregó las misiones que elegiste. El bot sigue con lo suyo (cursos del Eden, si hay).")
        elegidasEnCola = elegidasAhora
        // Sin nada que hacer (terminó, pausado o solo espera, también el turno de este teléfono): lo que ignorabas vuelve a como estaba.
        if (!p.activo || esperaTurno) devolverEvitadosDelPiloto(s)
        // El objeto de la misión de juntar: mientras la caza, se avisa cuando cae; al pasar a otra cosa, ya no (antes quedaba
        // puesto para siempre y avisaba de cada uno que recogía, en cualquier mapa).
        val buscado = (paso as? roidle.nucleo.PasoPiloto.Cazar)?.takeIf { !esperaTurno }?.itemId
        if (buscado != null) { Registro.objetoBuscado = buscado; objetoDelPiloto = buscado }
        else objetoDelPiloto?.let { o -> if (Registro.objetoBuscado == o) Registro.objetoBuscado = null; objetoDelPiloto = null }
        val texto = when (paso) {
            is roidle.nucleo.PasoPiloto.AccionHistoria -> { una("h:${paso.acao}:${paso.id}", 20_000) { s.misionV2(paso.acao, paso.id) }; "Historia: ${if (paso.acao == "aceitar") "acepto" else "recibo"} «${paso.titulo}»." }
            is roidle.nucleo.PasoPiloto.PedirEscena -> {
                // El servidor a veces no manda los diálogos: tras dos intentos, se da por vista directamente.
                una("pe:${paso.cena}", 20_000) {
                    val n = (intentosEscena[paso.cena] ?: 0) + 1; intentosEscena[paso.cena] = n
                    if (n <= 2) s.pedirEscena(paso.cena) else s.verEscena(paso.cena, null)
                }
                "Historia: abriendo la escena."
            }
            is roidle.nucleo.PasoPiloto.CerrarEscena -> { una("ce:${paso.cena}", 20_000) { s.verEscena(paso.cena, null) }; "Historia: escuchando la escena." }
            is roidle.nucleo.PasoPiloto.ElegirArma -> {
                // El arma del tipo de su build (Eden, misiones de arma); si ninguna lo es, la eliges tú.
                val nivel = Registro.parametro("Nivel base")?.toInt() ?: 1
                val arma = roidle.nucleo.ArmaDeRecompensa.elegir(paso.armas, Autopiloto.build, nivel, Registro.datos,
                    roidle.nucleo.ArmaDeRecompensa.clases(roidle.nucleo.DirectorDeEquipo.claseDe(Registro.clase), Autopiloto.build), Registro.mochila)
                if (arma != null) {
                    val cual = paso.armas.firstOrNull { it.first == arma }?.second ?: "el arma $arma"
                    una("ea:${paso.mision}", 20_000) { Registro.anotar("«${nombre(paso.mision)}»: elijo $cual (el tipo de arma de su build)."); s.misionV2("receber", paso.mision, arma) }
                    "Entregando «${nombre(paso.mision)}» con $cual (el arma de su build)."
                } else {
                    if (avisoNpc != "a:" + paso.mision) { avisoNpc = "a:" + paso.mision; avisar(AVISO_MISION, "Elige tu arma de recompensa", "«${nombre(paso.mision)}» está lista y ninguna arma es del tipo de su build: elígela en Misiones.") }
                    "«${nombre(paso.mision)}» lista: elige el arma de recompensa abajo."
                }
            }
            is roidle.nucleo.PasoPiloto.Escoger -> {
                // La escena pregunta algo (el camino del capítulo): el piloto elige la primera opción (v1.215; antes esperaba al jugador).
                una("es:${paso.cena}", 20_000) {
                    Registro.anotar("Historia: ${paso.pregunta?.let { "«$it»" } ?: "la escena pregunta algo"} → elijo «${paso.rotulo}».")
                    p.escogida(paso.cena, ahora)
                    s.verEscena(paso.cena, paso.opcion)
                }
                "Historia: elijo «${paso.rotulo}»."
            }
            roidle.nucleo.PasoPiloto.EstiloAventura -> {
                // La Historia (o el Prólogo) no anda en el estilo «Só itens»: se pasa a «Aventura completa» (v1.215), como el botón de arriba
                // de la ventana Misiones. El progreso de la Historia queda guardado.
                una("estilo", 60_000) {
                    Registro.anotar("Misiones: estaban en el estilo «Solo objetos» y así la Historia no anda; las paso a «Aventura completa».")
                    p.estiloPedido(ahora)
                    s.estiloMisiones("aventura")
                }
                "Historia: paso tus misiones a «Aventura completa» para seguirla."
            }
            is roidle.nucleo.PasoPiloto.Aceptar -> { una("a:${paso.mision}", 20_000) { s.mision("iniciar", paso.mision) }; "Aceptando «${nombre(paso.mision)}»." }
            is roidle.nucleo.PasoPiloto.Entregar -> { una("e:${paso.mision}", 20_000) { s.mision("finalizar", paso.mision) }; "Entregando «${nombre(paso.mision)}»." }
            is roidle.nucleo.PasoPiloto.Cazar -> if (edenConLider) {
                // El curso avanza si el líder caza donde vive su monstruo; si no está ahí, lo que haya detrás en la cola tiene su turno.
                val ahi = Registro.mapaActual == paso.mapa
                // (Con el grupo en dos teléfonos no: espera su turno y la cola sigue en su orden.)
                if (!ahi && !esperaTurno && p.cola.size > 1 && p.cola.remove(paso.mision)) p.cola.add(paso.mision)
                val donde = paso.objetivo.mapaNombre ?: Registro.datos.mapas[paso.mapa]?.nombre ?: paso.mapa
                "«${nombre(paso.mision)}»: ${paso.objetivo.texto} ${paso.objetivo.progreso()} · " +
                    when {
                        ahi -> "lo caza con el grupo en $donde"
                        esperaTurno -> "lo caza el grupo en $donde ${duenaYMision(paso.mision).let { (q, m) -> cuandoSeCaza(q, m) }}"
                        else -> "lo caza si el líder de tu grupo va a $donde (él decide el mapa)"
                    }
            } else {
                val ahi = Registro.mapaActual == paso.mapa
                // Con la lista de ignorados (v1.271): si cambia (murió ahí y se cuida de más, subió de nivel), se manda la config otra vez.
                una("c:${paso.mision}:${paso.objetivo.id}:${paso.mapa}:${paso.ignorar?.sorted()?.hashCode() ?: 0}", if (ahi) Long.MAX_VALUE else 90_000) {
                    Registro.objetoBuscado = paso.itemId
                    // Lo que ignorabas, para devolverlo al terminar (como el pase).
                    // Con el pase a medias, lo tuyo es lo de antes del pase (lo de ahora es su filtro).
                    if (evitadosAntesDelPiloto() == null)
                        evitadosDeSiempre()?.let { guardarEvitadosAntesDelPiloto(it) }
                    // Sin saber quién hay en el mapa, lo que ignoras se queda, menos el monstruo de la misión.
                    val ignorar = paso.ignorar ?: Registro.config?.let { c -> EditarConfig.evitadosDe(c).filter { it != paso.objetivo.monstruo } }
                    val estrategia = Registro.luchador()?.let { yo ->
                        roidle.nucleo.MotorDeCaza.rendimiento(paso.mapa, Registro.enElMapa(yo, paso.mapa, ignorar.orEmpty().toSet()), Registro.datos, Registro.catalogo, ignorar.orEmpty().toSet(), Registro.pocion(), Registro.calibracion, paso.itemId, Registro.habilidades(), Registro.spMax())?.estrategia
                    }
                    estrategia?.let { Registro.anotar("Motor: ${it.razon}") }
                    val config = Registro.configPara(Registro.config, ignorar, estrategia)
                    Registro.anotar("Misión «${nombre(paso.mision)}»: ${paso.objetivo.texto} en ${Registro.datos.mapas[paso.mapa]?.nombre ?: paso.mapa}.")
                    s.viajarYCazar(paso.mapa, config)
                }
                "«${nombre(paso.mision)}»: ${paso.objetivo.texto} ${paso.objetivo.progreso()} · ${paso.objetivo.mapaNombre ?: Registro.datos.mapas[paso.mapa]?.nombre ?: paso.mapa}" +
                    textoDeLaRegla()
            }
            is roidle.nucleo.PasoPiloto.Comprar -> {
                val queCosa = paso.compras.joinToString(", ") { "${it.cantidad} × ${Registro.datos.objeto(it.itemId)?.nombre ?: "objeto ${it.itemId}"}" }
                // El curso del Eden de un acompañante (v1.216): lo compra él, que es quien lo entrega (cuenta en su mochila).
                val ranura = roidle.nucleo.PilotoDeMisiones.ranuraDelGrupo(paso.mision)
                val comp = ranura?.let { r -> companeros.firstOrNull { it.a.ranura == r } }
                // Una salida por compra (la misma no se repite en 3 min): si no sumó nada, el piloto la cuenta como fallida.
                val clave = "compra:${paso.mision}:" + paso.compras.joinToString(",") { "${it.itemId}" }
                if (clave != ultimaAccion || ahora - ultimaAccionEn > 180_000) {
                    val porQueNo = if (ranura != null && comp == null) "su acompañante no está conectado" else comprarParaMision(comp, paso, nombre(paso.mision))
                    when {
                        porQueNo == null -> { ultimaAccion = clave; ultimaAccionEn = ahora; p.compraPedida(paso, ahora) }
                        porQueNo.isNotEmpty() -> {
                            ultimaAccion = clave; ultimaAccionEn = ahora
                            Registro.anotar("${comp?.let { "[${it.a.quien()}] " } ?: ""}Misión «${nombre(paso.mision)}»: no salgo a comprar $queCosa: $porQueNo.")
                            paso.compras.forEach { p.compraFallida(paso.mision, it.itemId, ahora) }
                        }
                    }
                }
                if (comp != null) "«${nombre(paso.mision)}»: ${comp.a.quien()} compra $queCosa en ${paso.tienda.nombre}."
                else "«${nombre(paso.mision)}»: compro $queCosa en ${paso.tienda.nombre}."
            }
            is roidle.nucleo.PasoPiloto.Retirar -> {
                val queCosa = paso.retiros.joinToString(", ") { "${it.cantidad} × ${Registro.datos.objeto(it.itemId)?.nombre ?: "objeto ${it.itemId}"}" }
                // Una salida por visita (la misma no se repite en 6 min): si no sumó nada, el piloto la cuenta como fallida.
                val clave = "retiro:${paso.mision}:" + paso.retiros.joinToString(",") { "${it.itemId}" }
                if (clave != ultimaAccion || ahora - ultimaAccionEn > 360_000) {
                    val porQueNo = retirarParaMision(s, paso, nombre(paso.mision))
                    when {
                        porQueNo == null -> { ultimaAccion = clave; ultimaAccionEn = ahora; p.retiroPedido(paso, ahora) }
                        porQueNo.isNotEmpty() -> {
                            ultimaAccion = clave; ultimaAccionEn = ahora
                            Registro.anotar("Misión «${nombre(paso.mision)}»: no voy al almacén por $queCosa: $porQueNo.")
                            paso.retiros.forEach { p.retiroFallido(paso.mision, it.itemId, ahora) }
                        }
                    }
                }
                "«${nombre(paso.mision)}»: saco $queCosa del almacén de la Kafra."
            }
            is roidle.nucleo.PasoPiloto.Npc -> {
                if (avisoNpc != paso.mision) { avisoNpc = paso.mision; avisar(AVISO_MISION, "Misión: falta algo dentro del juego", paso.texto) }
                paso.texto
            }
            is roidle.nucleo.PasoPiloto.Esperar -> paso.texto
            roidle.nucleo.PasoPiloto.Listo -> {
                if (pilotoEstabaActivo) Registro.anotar("Piloto: por ahora no queda misión ni curso por cazar; el bot sigue donde está y el siguiente entra solo.")
                ""
            }
        }
        // Entregó un paso de su Historia (v1.264): ahora les toca a los acompañantes, por turnos (si no, la de ella, que siempre tiene un paso
        // más, no les dejaba turno nunca). Desde la v1.283, lo de todos: lo suyo pasa detrás de lo de ellos ([roidle.nucleo.PilotoDeMisiones.
        // cederTurno]); lo que entrega como misión, al salir de la cola. El paso puede ser una misión de la lista (se entrega como misión).
        val pasoDeSuHistoria = Registro.historia?.actual?.id
        val entregaSuHistoria = when (paso) {
            is roidle.nucleo.PasoPiloto.AccionHistoria -> paso.acao == "receber"
            is roidle.nucleo.PasoPiloto.Entregar -> paso.mision == pasoDeSuHistoria
            is roidle.nucleo.PasoPiloto.ElegirArma -> paso.mision == pasoDeSuHistoria
            else -> false
        }
        if (entregaSuHistoria) p.cederTurno(roidle.nucleo.MisionesDelGrupo.PRINCIPAL, lista)?.let {
            Registro.anotar("Historia: entregué mi paso; por turnos en el grupo, ahora le toca a $it y después sigue lo mío.")
        }
        pilotoEstabaActivo = p.cola.isNotEmpty()
        Registro.pilotoMision = when (paso) {
            is roidle.nucleo.PasoPiloto.Cazar -> paso.mision
            is roidle.nucleo.PasoPiloto.Aceptar -> paso.mision
            is roidle.nucleo.PasoPiloto.Entregar -> paso.mision
            is roidle.nucleo.PasoPiloto.ElegirArma -> paso.mision
            is roidle.nucleo.PasoPiloto.Comprar -> paso.mision
            is roidle.nucleo.PasoPiloto.Retirar -> paso.mision
            is roidle.nucleo.PasoPiloto.Npc -> paso.mision
            roidle.nucleo.PasoPiloto.Listo -> null
            else -> p.actual
        }
        Registro.pilotoTexto = texto
        Registro.avisarPantalla()
    }

    /**
     * Muertes de la principal por mapa mientras el pase o el piloto la mandan ahí («mob|mapa» o «piloto|mapa»), con su hora:
     * cuentan las de la última hora (dos muertes con días de diferencia no son un mapa peligroso).
     */
    private val muertesDirigidas = HashMap<String, ArrayList<Long>>()
    private fun contarMuerte(k: String): Int {
        val ahora = System.currentTimeMillis()
        val l = muertesDirigidas.getOrPut(k) { ArrayList() }
        l.removeAll { ahora - it > 60 * 60_000 }
        l += ahora
        return l.size
    }

    /**
     * La principal murió en [mapa]. Si el pase la tiene ahí y ya murió 2 veces cazando lo mismo, ese monstruo se deja
     * (otra misión, o el autopiloto); si es el piloto de misiones y van 3, el piloto se pausa y avisa. Sin esto la
     * mandaban de vuelta una y otra vez, perdiendo EXP en cada muerte.
     */
    private fun alMorir(s: Sesion, mapa: String) {
        // Con el grupo que lleva el otro teléfono (v1.385), al mapa no la mandó nada de aquí.
        if (ConOtroTelefono.sigue && !s.noSeguirAlLider) return
        val p = Registro.piloto
        if (paseEnCurso && paseMapa?.mapa == mapa) { muerteEnElPase(mapa, null); return }
        if (p.activo && p.enRelleno && Registro.mapaActual.ifBlank { mapa } == mapa) { muerteEnElRelleno(mapa, null); return }
        if (p.activo && Registro.mapaActual.ifBlank { mapa } == mapa) {
            val k = "piloto|$mapa"
            val n = contarMuerte(k)
            if (n >= 3) {
                p.pausado = true
                muertesDirigidas.remove(k)
                val mapaNombre = Registro.datos.mapas[mapa]?.nombre ?: mapa
                Registro.anotar("Piloto: moriste $n veces en $mapaNombre; lo pauso (reanúdalo en Misiones cuando quieras).")
                avisar(AVISO_MISION, "Piloto de misiones en pausa", "Moriste $n veces en $mapaNombre haciendo la misión. Reanúdalo en Misiones cuando estés listo.")
                Registro.pilotoTexto = "En pausa: moriste $n veces en $mapaNombre."
            }
        }
    }

    /**
     * Alguien murió en el mapa donde el piloto caza lo de relleno (v1.276: la Jornada, un contrato repetido; [quien] null = tu principal): a la
     * segunda muerte en una hora ahí, lo de relleno deja ese mapa 6 h ([roidle.nucleo.PilotoDeMisiones.vetarRelleno]) y el plan elige otro. Lo
     * demás del piloto sigue (antes, a la tercera, se pausaba el piloto entero, también la Historia).
     */
    private fun muerteEnElRelleno(mapa: String, quien: String?) {
        val k = "relleno|$mapa"
        val n = contarMuerte(k)
        if (n < 2) return
        muertesDirigidas.remove(k)
        Registro.piloto.vetarRelleno(mapa, System.currentTimeMillis(), Registro.misiones)
        val mapaNombre = Registro.datos.mapas[mapa]?.nombre ?: mapa
        val murieron = if (quien == null) "moriste" else "el grupo murió (la última, $quien)"
        Registro.anotar("Piloto: $murieron $n veces en una hora en $mapaNombre haciendo lo de relleno (la Jornada, un contrato repetido); dejo ese " +
            "mapa ${roidle.nucleo.PilotoDeMisiones.RELLENO_VETO_MS / 3_600_000} h y sigo en otro.")
    }

    /**
     * Alguien murió en el mapa al que el pase (o el farmeo de cartas) manda al grupo: a la segunda muerte en una hora cazando lo mismo, ese
     * monstruo se deja. [quien] null = tu principal; si no, el acompañante (v1.200: antes solo contaban las de la principal y el grupo
     * volvía una y otra vez al mapa donde moría un acompañante).
     */
    private fun muerteEnElPase(mapa: String, quien: String?) {
        // La salida a farmear el equipo lleva su propia cuenta (v1.248): si no, el pase dejaba el monstruo y la salida lo volvía a poner.
        FarmeoDeEquipo.salida?.takeIf { it.mapa == mapa }?.let { muerteEnLaSalida(it, quien); return }
        val mob = paseMob ?: return
        val k = "$mob|$mapa"
        val n = contarMuerte(k)
        if (n < 2) return
        val nombre = Registro.datos.monstruos[mob]?.nombre ?: "monstruo $mob"
        val mapaNombre = Registro.datos.mapas[mapa]?.nombre ?: mapa
        val murieron = if (quien == null) "moriste" else "el grupo murió (la última, $quien)"
        paseDescartados[mob] = "$nombre: $murieron $n veces en $mapaNombre"
        Registro.anotar(if (Registro.objetivoDeCarta) "Cartas: $murieron $n veces en $mapaNombre cazando $nombre; dejo su carta y sigo con otra."
            else "Pase: $murieron $n veces en $mapaNombre cazando $nombre; lo dejo y sigo con otra misión.")
        paseMob = null; paseMapa = null; paseMapaDe = null
        muertesDirigidas.remove(k)
    }

    /**
     * Alguien del grupo murió en el mapa de la salida a farmear el equipo (v1.248; [quien] null = tu principal). Con la salida «arriesgada»
     * solo por las pociones (contra un mini jefe: [roidle.nucleo.PlanDeFarmeo.Salida.gasto]) la termina la primera muerte; si no, la segunda
     * en una hora, como el pase. Ese mapa se deja, como uno al que no se llega, y se elige otra salida. Antes la contaba el pase, que dejaba
     * el monstruo, pero la salida lo volvía a poner a los 30 s y el grupo seguía en el mapa donde moría.
     */
    private fun muerteEnLaSalida(salida: roidle.nucleo.PlanDeFarmeo.Salida, quien: String?) {
        val k = "equipo|${salida.mapa}"
        val n = contarMuerte(k)
        if (n < (if (salida.gasto != null) 1 else 2)) return
        muertesDirigidas.remove(k)
        val mapaNombre = Registro.datos.mapas[salida.mapa]?.nombre ?: salida.mapa
        val murio = when {
            n > 1 -> "el grupo murió $n veces en una hora en $mapaNombre (la última, ${quien ?: nombrePrincipal.ifBlank { "la que lleva el grupo" }})"
            quien == null -> "moriste en $mapaNombre"
            else -> "murió $quien en $mapaNombre"
        }
        farmeoMapasDescartados.dejar(salida.mapa, System.currentTimeMillis())
        farmeoEvaluadoEn = 0L
        sesion?.let { terminarSalida(it, "$murio; dejo ese mapa ${roidle.nucleo.MapasDejados.HORAS} h y elijo otra salida.") }
    }

    /**
     * Murió un acompañante (fuera de su prueba de clase, que tiene su propio tope). Con el grupo en el mapa del pase o del farmeo de cartas,
     * cuenta para dejar ese monstruo. Cazando aparte (v1.200), a la segunda muerte en una hora en el mismo mapa lo deja 6 h y elige otro:
     * antes volvía al mismo mapa cada vez que revivía.
     */
    private fun alMorirAcompanante(c: Companero, mapa: String) {
        if (mapa.isBlank()) return
        if (conElGrupo(c)) {
            if (paseEnCurso && paseMapa?.mapa == mapa && roidle.nucleo.Lugar.base(sesion?.mapaConCanal ?: "") == mapa) muerteEnElPase(mapa, c.a.quien())
            else if (Registro.piloto.activo && Registro.piloto.enRelleno && Registro.mapaActual == mapa && !Registro.grupoMiembro) muerteEnElRelleno(mapa, c.a.quien())
            return
        }
        // Con un grupo que lleva otra de tus acompañantes (v1.292): cuenta como una muerte del grupo en el mapa de su líder (el que lo elige).
        if (conSuLider(c)) { suLider(c)?.let { l -> muertePorSuCuenta(l, roidle.nucleo.Lugar.base(mapa), c) }; return }
        if (c.a.eligeSuMapa) { muertePorSuCuenta(c, roidle.nucleo.Lugar.base(mapa)); return }
        if (!c.atrasado && c.mapaCerrado == null) return
        val ahora = System.currentTimeMillis()
        val l = c.muertesAparte.getOrPut(mapa) { ArrayList() }
        l.removeAll { ahora - it > 60 * 60_000L }
        l += ahora
        if (l.size < 2) return
        l.clear()
        c.mapasVetados[mapa] = ahora + 6 * 60 * 60_000L
        c.mapaParaSubir = null
        if (c.ultimoMapaDeCaza == mapa) c.ultimoMapaDeCaza = null
        val mapaNombre = Registro.datos.mapas[mapa]?.nombre ?: mapa
        Registro.anotar("[${c.a.quien()}] Murió 2 veces en una hora en $mapaNombre cazando aparte: lo dejo 6 h y busco otro mapa para su nivel.")
    }

    /**
     * Murió [c], que juega por su cuenta (v1.269). Cazando lo de su piloto de misiones, como la principal: a la tercera muerte en una hora en
     * ese mapa su piloto se pausa (con un aviso; lo reanudas en su ficha) y el mapa queda 6 h fuera. Si no, como cazando aparte: a la segunda
     * en una hora en el mismo mapa, lo deja 6 h y elige otro (al revivir ya va al siguiente: [destinoPropioTrasMorir]).
     */
    private fun muertePorSuCuenta(c: Companero, mapa: String, deSuGrupo: Companero? = null) {
        val a = c.a
        val ahora = System.currentTimeMillis()
        val mapaNombre = Registro.datos.mapas[mapa]?.nombre ?: mapa
        // La de una de las suyas (v1.292): solo cuenta si [c], que lleva el grupo, caza ahí.
        if (deSuGrupo != null && roidle.nucleo.Lugar.base(c.sesion.mapaConCanal) != mapa) return
        val murio = if (deSuGrupo != null) "Su grupo tuvo" else "Murió"
        val muertes = { n: Int -> if (deSuGrupo != null) "$n muertes" else "$n veces" }
        if (c.mapaDelPiloto == mapa && a.piloto.activo && a.piloto.enRelleno) {
            // Lo de relleno (v1.276: su Jornada, un contrato repetido): a la segunda muerte en una hora deja ese mapa 6 h y sigue en otro; su
            // piloto no se pausa.
            c.muertesMision.removeAll { ahora - it > 60 * 60_000L }
            c.muertesMision += ahora
            if (c.muertesMision.size < 2) return
            c.muertesMision.clear()
            a.piloto.vetarRelleno(mapa, ahora, a.misiones)
            c.mapasVetados[mapa] = ahora + 6 * 60 * 60_000L
            c.mapaPropioEn = 0L
            Registro.anotar("[${a.quien()}] Piloto: ${murio.lowercase()} ${muertes(2)} en una hora en $mapaNombre haciendo lo de relleno (su Jornada, un contrato repetido); " +
                "dejo ese mapa 6 h y sigo en otro.")
            return
        }
        if (c.mapaDelPiloto == mapa && a.piloto.activo) {
            c.muertesMision.removeAll { ahora - it > 60 * 60_000L }
            c.muertesMision += ahora
            if (c.muertesMision.size < 3) return
            c.muertesMision.clear()
            a.piloto.pausado = true
            c.mapasVetados[mapa] = ahora + 6 * 60 * 60_000L
            c.mapaPropioEn = 0L
            Registro.anotar("[${a.quien()}] Piloto: ${murio.lowercase()} ${muertes(3)} en una hora en $mapaNombre haciendo una misión; lo pauso (reanúdalo en su ficha) y dejo ese mapa 6 h.")
            avisar(AVISO_MISION, "${a.quien()}: piloto en pausa", "$murio ${muertes(3)} en una hora en $mapaNombre haciendo una misión. Reanúdalo en su ficha cuando quieras.")
            return
        }
        val l = c.muertesAparte.getOrPut(mapa) { ArrayList() }
        l.removeAll { ahora - it > 60 * 60_000L }
        l += ahora
        if (l.size < 2) return
        l.clear()
        c.mapasVetados[mapa] = ahora + 6 * 60 * 60_000L
        c.mapaPropioEn = 0L
        if (c.ultimoMapaDeCaza == mapa) c.ultimoMapaDeCaza = null
        Registro.anotar("[${a.quien()}] $murio ${muertes(2)} en una hora en $mapaNombre" + (deSuGrupo?.let { " (la última, ${it.a.quien()})" } ?: "") + ": " +
            (if (a.mapaFijado == mapa) "es el mapa que le fijaste y sigue ahí (suéltalo en su ficha para que elija otro)."
                else if (deSuGrupo != null) "lo dejo 6 h y busco otro mapa para el grupo." else "lo dejo 6 h y busco otro mapa para su nivel."))
    }

    /** Si [mapa] está vetado para [c] (murió ahí dos veces en una hora cazando aparte). */
    private fun vetado(c: Companero, mapa: String): Boolean {
        val hasta = c.mapasVetados[mapa] ?: return false
        if (System.currentTimeMillis() < hasta) return true
        c.mapasVetados.remove(mapa); return false
    }

    /** Al terminar (o pausar) el piloto: los monstruos ignorados vuelven a como estaban antes de su primera caza. */
    private fun devolverEvitadosDelPiloto(s: Sesion) {
        val antes = evitadosAntesDelPiloto() ?: return
        // Con el pase en curso, lo de antes del piloto era el filtro del pase: el pase pone el suyo y, al terminar, devuelve
        // lo que ignorabas antes del pase (que es lo tuyo).
        if (paseEnCurso) { guardarEvitadosAntesDelPiloto(null); return }
        val c = Registro.config ?: return
        if (s.enMandado || s.viajando) return
        if (EditarConfig.evitadosDe(c).toSet() != antes.toSet()) s.guardarConfig(EditarConfig.evitar(c, antes))
        guardarEvitadosAntesDelPiloto(null)
        Registro.anotar("Piloto: los monstruos ignorados vuelven a como estaban.")
    }

    /** «1 cuenta en la app», «3 cuentas en la app» (la notificación con el líder o una cuenta en el navegador). */
    private fun cuentasEnTexto(n: Int): String = if (n == 1) "1 cuenta en la app" else "$n cuentas en la app"

    private fun textoDeNotificacion(): String {
        ranurasExternas?.let { return "${Acompanantes.conectados().size}/${it.size} cuentas conectadas · líder: $liderExterno" }
        val paso = Registro.paso
        if (paso != Paso.CAZANDO) return paso.texto
        return listOfNotNull(Registro.bot?.frase(), Registro.mapaActual.ifBlank { null }, Registro.abatesSesion?.let { "$it monstruos" }).joinToString(" · ")
    }

    /** [motivo] null = la sesión ya avisó por qué se detuvo. */
    private fun detenerTodo(motivo: String?) {
        val s = sesion
        val h = hilo
        sesion = null
        hilo = null
        // «Ver en vivo» (v1.348): sin la caza no hay conexión que mirar.
        mirada?.let { m -> mirada = null; m.terminar("La app se detuvo" + (motivo?.let { ": ${it.trimEnd('.')}" } ?: "") + ".") }
        // Lo que queda de un servicio anterior (su hilo termina tras arrancar uno nuevo) no toca el estado del de ahora (v1.211).
        val actual = instancia === this || instancia == null
        if (actual) { Registro.faltanEnGrupo = emptyList(); Registro.grupoSinArmar = ""; olvidarElOtroTelefono() }
        if (historialSinGuardar) try { guardarHistorial() } catch (e: Exception) { }
        casillas?.cerrar(); casillas = null
        h?.execute { detenerAcompanantes(motivo ?: "Se detuvo la que lleva el grupo.") } ?: detenerAcompanantes(motivo ?: "Se detuvo la que lleva el grupo.")
        if (motivo != null) {
            if (s != null && s.paso != Paso.DETENIDO) {
                h?.execute { s.detener(motivo) } ?: Registro.anotar("Detenida: $motivo")
            } else {
                if (actual) Registro.motivoDeParada = motivo
                Registro.anotar("Detenida: $motivo")
            }
        }
        if (actual) {
            Registro.activo = false
            Registro.paso = Paso.DETENIDO
        }
        if (instancia === this) instancia = null
        h?.execute { h.shutdown() }
        lado.despierto(false)
        lado.termino()
    }

    /** Ejecuta [accion] en el hilo de la sesión (la sesión nunca se toca desde dos hilos). */
    fun ejecutar(accion: (Sesion) -> Unit) {
        val h = hilo ?: return
        alHilo(h) {
            val s = sesion ?: return@alHilo
            try { accion(s) } catch (e: Exception) { Registro.anotar("No pude hacer eso: ${e.javaClass.simpleName} · ${e.message}") }
        }
    }

    // ── Avisos ─────────────────────────────────────────────────────────────────────────────────

    private var murio = false
    private var pesoAvisado = false
    private var sinObjetivoDesde = 0L
    private var sinObjetivoAvisado = false

    /** Muerte y «sin objetivo» varios minutos, según lo que cuenta el bot. */
    private fun vigilarBot(b: roidle.nucleo.EstadoBot) {
        if (b.estado == "morto" && !murio) {
            murio = true
            avisar(AVISO_MUERTE, "Spacing murió".replace("Spacing", Registro.ficha.substringBefore(" ·").ifBlank { "Tu personaje" }), "En ${Registro.mapaActual}. El juego lo regresa a la ciudad: revisa el mapa y las pociones.")
        }
        if (b.estado != null && b.estado != "morto") murio = false
        if (b.estado == "sem-alvo-valido") {
            val ahora = System.currentTimeMillis()
            if (sinObjetivoDesde == 0L) sinObjetivoDesde = ahora
            if (!sinObjetivoAvisado && ahora - sinObjetivoDesde > 3 * 60_000) {
                sinObjetivoAvisado = true
                avisar(AVISO_SIN_OBJETIVO, "El bot lleva 3 min sin objetivo", "En ${Registro.mapaActual}. Puede que ignores a casi todos los monstruos o que el mapa esté lleno: elige otro mapa en «Cazar».")
            }
        } else if (b.estado != null) { sinObjetivoDesde = 0L; sinObjetivoAvisado = false }
    }

    /** Peso al 70%: el personaje deja de regenerar (al 90% deja de usar habilidades). */
    private fun vigilarParametros() {
        val p = Registro.parametro("Peso") ?: return
        val pm = Registro.parametro("Peso máximo")?.takeIf { it > 0 } ?: return
        val pct = p * 100 / pm
        if (pct >= 70 && !pesoAvisado) {
            pesoAvisado = true
            avisar(AVISO_PESO, "Mochila al $pct%", "Con 70% de peso deja de regenerar y con 90% deja de usar habilidades. Vende o guarda en la Kafra.")
        } else if (pct < 65) pesoAvisado = false
        if (Registro.parametro("HP") == 0L && !murio) {
            murio = true
            avisar(AVISO_MUERTE, "Tu personaje murió", "En ${Registro.mapaActual}. Revisa el mapa y las pociones.")
        }
    }

    /**
     * Lo que el juego dijo de una cuenta (v1.267): queda en Ajustes › Seguridad y en el registro, y se avisa en el teléfono (lo mismo de la
     * misma cuenta, como mucho cada 6 h). [ranura]: la del acompañante (null = la principal); cada cuenta tiene su aviso.
     */
    private fun alertaDeCuenta(e: Evento.AlertaDeCuenta, quien: String, ranura: Int?) {
        val aviso = try { lado.alertaDeCuenta(e, quien) }
            catch (x: Exception) { roidle.nucleo.AlertasDeCuenta.titulo(e.tipo, quien) to roidle.nucleo.AlertasDeCuenta.consejo(e.tipo, e.hasta) }
        if (aviso != null) avisar(AVISO_SEGURIDAD + (ranura?.plus(1) ?: 0), aviso.first, aviso.second)
        else Registro.anotar("Seguridad: ${roidle.nucleo.AlertasDeCuenta.titulo(e.tipo, quien)} (ya lo avisé hace menos de 6 h).")
    }

    /** Quién es, para los avisos: el personaje (el que entró o el guardado) o, si todavía no se sabe, el usuario tapado. */
    private fun quienDe(nombre: String, cuenta: roidle.nucleo.Cuenta): String = nombre.trim().ifBlank {
        cuenta.personaje.trim().takeIf { it.isNotEmpty() && it.toIntOrNull() == null } ?: roidle.nucleo.Tapar.usuario(cuenta.usuario)
    }

    private fun avisar(id: Int, titulo: String, texto: String) {
        Registro.anotar("Aviso: $titulo")
        lado.avisar(id, titulo, texto)
    }

    companion object {
        private const val HORA_MS = 3_600_000L
        private const val ENTRE_VIAJES_A_LA_FORJA_MS = 10 * 60_000L
        @Volatile private var instancia: Caza? = null

        /** Desde la pantalla: una orden a la sesión, si hay una conectada. Devuelve false si no hay. */
        /** Desde la pantalla: ir ya a vender y comprar. */
        fun irDeCompras(): Boolean = orden { s -> instancia?.revisarTienda(s, aMano = true) }

        /** Desde la pantalla: que el piloto revise ya lo que toca hacer. */
        fun pilotear(): Boolean = orden { s -> instancia?.pilotear(s) }

        /** Desde la pantalla: encender o apagar el piloto del pase de batalla. */
        fun aplicarPaseYa(): Boolean = enServicio { i -> i.aplicarPase(i.principalEnLaApp()) }

        /**
         * Desde la pantalla del teléfono que lleva el grupo (v1.386): algo que se toca en la ficha de [quien], un personaje del otro teléfono ([Sincronia.pedir]). False si
         * ahora no se le puede pedir. [alContestar] se llama desde otro hilo.
         */
        fun pedirAlOtroTelefono(quien: String, que: String, datos: org.json.JSONObject, alContestar: (roidle.nucleo.MandoDelGrupo.Respuesta) -> Unit): Boolean =
            instancia?.sincronia?.pedir(quien, que, datos, alContestar) ?: false

        /** El plan estructurado del teléfono líder; null si este teléfono no lo sigue o el enlace ya no es válido. */
        fun planDelTelefonoPrincipal(): roidle.nucleo.MandoDelGrupo.Plan? =
            try { instancia?.sincronia?.planRecibido } catch (e: Exception) { null }


        /** Desde la pantalla (v1.375): cambió cómo caza el grupo, en grupo o «Farmear por mi cuenta». */
        fun aplicarComoCazanYa(): Boolean = enServicio { i -> i.aplicarComoCazan(i.principalEnLaApp()) }

        /** Desde la pantalla: encender o apagar el farmeo de cartas (las de su build y las del Álbum). */
        fun aplicarCartasYa(): Boolean = enServicio { i -> i.aplicarCartas(i.principalEnLaApp()) }

        /** Desde la pantalla: encender, apagar o cambiar «Farmear el equipo» (v1.223). */
        fun aplicarEquipoYa(): Boolean = enServicio { i -> i.aplicarEquipo(i.principalEnLaApp()) }

        /** Desde la pantalla (v1.226): calcular ya la vista previa de «Farmear el equipo» (con el interruptor apagado). */
        fun vistaPreviaEquipoYa(): Boolean = orden { _ -> instancia?.vistaPreviaEquipo() }

        /** Desde la pantalla: comer y cocinar (o dejar de hacerlo) ya, en cada personaje conectado (v1.209). */
        fun aplicarCulinariaYa(): Boolean = enServicio { i -> i.revisarCulinaria() }

        /** Desde la pantalla: tomar las pociones de velocidad (o dejar de tomarlas) ya, en cada personaje conectado (v1.341). */
        fun aplicarVelocidadYa(): Boolean = enServicio { i -> i.revisarVelocidad() }

        /** Lo que comió y cocinó cada personaje conectado (v1.209, para el diagnóstico); sin nada todavía no sale. */
        fun estadoCulinaria(): List<Pair<String, String>> = try {
            val i = instancia
            val ahora = System.currentTimeMillis()
            val nombre: (Int) -> String = Registro::nombreDeCocina
            if (i == null) emptyList() else
                (listOf(Registro.nombrePersonaje.ifBlank { "Tu cuenta" } to i.sesion?.cocina?.texto(ahora, nombre)) +
                    i.companeros.toList().map { c -> c.a.quien() to c.sesion.cocina.texto(ahora, nombre) })
                    .mapNotNull { (n, t) -> t?.let { n to it } }
        } catch (e: Exception) { emptyList() }

        /** Desde la pantalla: aplicar los cambios del grupo (conecta las cuentas nuevas y suelta las quitadas). */
        fun aplicarGrupoYa(): Boolean = enServicio { i ->
            i.arrancarAcompanantes(i.configReciente(i.red ?: return@enServicio), reintentarDetenidas = true)
            i.companeros.forEach { c ->
                val elegido = Credenciales.soloApoyo(i, c.a.ranura)
                if (c.a.soloApoyo && !elegido) c.restaurarRol = true
                c.a.soloApoyo = elegido
                // «Por su cuenta» (v1.269): el cambio lo hace su reloj ([cambioPorSuCuenta]) en la vuelta siguiente.
                c.a.marcadoPorSuCuenta = Credenciales.porSuCuenta(i, c.a.ranura)
                c.configurarPronto = true
            }
            if (i.ranurasExternas != null && i.companeros.isEmpty()) i.detenerTodo("Se quitó la cuenta.")
        }

        fun actualizarRol(ranura: Int, soloApoyo: Boolean) = enServicio { i ->
            i.companeros.firstOrNull { it.a.ranura == ranura }?.let { c ->
                c.restaurarRol = c.a.soloApoyo && !soloApoyo
                c.a.soloApoyo = soloApoyo
                c.configurarPronto = true
            }
        }

        private fun enServicio(accion: (Caza) -> Unit): Boolean {
            val i = instancia ?: return false
            val h = i.hilo ?: return false
            return alHilo(h) { try { accion(i) } catch (e: Exception) { Registro.anotar("Grupo: ${e.message}") } }
        }

        /** Manda [f] al hilo de las sesiones; false si ya se cerró (la app se estaba deteniendo: antes cerraba la app). */
        private fun alHilo(h: ScheduledExecutorService, f: () -> Unit): Boolean =
            try { h.execute { f() }; true } catch (e: java.util.concurrent.RejectedExecutionException) { false }

        /**
         * Si el acompañante de [ranura] está conectado ahora: las órdenes desde su ficha dicen «No está conectado» en vez de dar por hecho lo
         * que no llegó a nadie (v1.278: antes respondían que sí aunque estuviera desconectado o reconectando).
         */
        private fun hayAcompanante(ranura: Int): Boolean = instancia?.companeros?.any { it.a.ranura == ranura } == true

        /**
         * El líder que decide el mapa del acompañante de [ranura] (v1.278): el de su grupo si lo sigue (no juega por su cuenta); null si elige
         * él. «Ir a cazar aquí» y «Cazar este objeto» no lo sacan de ahí: el grupo lo vuelve a llevar con el líder.
         */
        fun liderQueLoMueve(ranura: Int): String? = instancia?.companeros?.firstOrNull { it.a.ranura == ranura }
            ?.takeIf { c -> !c.a.eligeSuMapa }?.sesion?.configDeGrupo?.takeIf { it.activo && it.lider.isNotBlank() }?.lider

        /** Desde la pantalla: una orden a un acompañante (en el hilo de las sesiones). Devuelve false si no está. */
        fun ordenAcompanante(ranura: Int, accion: (Sesion) -> Unit): Boolean {
            val c = instancia?.companeros?.firstOrNull { it.a.ranura == ranura } ?: return false
            return enServicio { i -> if (c in i.companeros) accion(c.sesion) }
        }

        /** Desde la pantalla: la build de un acompañante (se guarda para su personaje). */
        fun elegirBuildAcompanante(ranura: Int, b: roidle.nucleo.Build?): Boolean = hayAcompanante(ranura) && enServicio { i ->
            i.companeros.firstOrNull { it.a.ranura == ranura }?.let { c -> Preferencias.guardarBuild(i, c.a.nombre, b?.id); c.sesion.seguirBuild(b); c.a.build = b?.paraClase(c.sesion.claseActual) }
        }

        /** Desde la pantalla: canjear un cupón en la principal y en cada acompañante conectado (uno cada 2 s). */
        fun canjearCuponEnTodas(codigo: String): Boolean {
            val i = instancia ?: return false
            Registro.cupones.clear()
            val sesiones = listOfNotNull(i.sesion) + i.companeros.map { it.sesion }
            sesiones.forEachIndexed { n, s ->
                try { i.hilo?.schedule({ try { s.canjearCupon(codigo)?.let { Registro.anotar("Cupón: no lo canjeé en una cuenta: $it.") } } catch (e: Exception) { } }, n * 2L, TimeUnit.SECONDS) }
                catch (e: java.util.concurrent.RejectedExecutionException) { return false }
            }
            return true
        }

        /** Desde la pantalla: hacer una acción del autopiloto («Hazlo»). */
        fun hacer(a: Autopiloto.Accion): Boolean = orden { s -> Autopiloto.hacer(a, s) }

        /** Desde la pantalla (v1.201, «Comprar balas»): revisar ya la munición de [ranura] (null = la principal); si le falta, va a comprarla. */
        fun comprarMunicionYa(ranura: Int?): Boolean = (ranura == null || hayAcompanante(ranura)) && enServicio { i ->
            if (ranura == null) {
                val s = i.sesion ?: return@enServicio
                i.municionPrincipal.ultimaRevision = 0L; i.municionPrincipal.ultimaCompra = 0L
                i.municionPrincipal(s)
            } else {
                val c = i.companeros.firstOrNull { it.a.ranura == ranura } ?: return@enServicio
                c.municion.ultimaRevision = 0L; c.municion.ultimaCompra = 0L
                i.municionAcompanante(c)
            }
        }

        // ── Por su cuenta (v1.269): desde la pantalla ──

        /** Cómo juegan tus cuentas ahora (v1.269): lo que elegiste o, con el «líder en navegador» que pediste al conectar, juntos; null sin conectar. */
        fun modoDeJuegoAhora(): roidle.nucleo.ModoDeJuego? = try { instancia?.modoDeJuego() } catch (e: Exception) { null }

        /**
         * Los mapas que fijaste a quien juega por su cuenta, por ranura: siguen al reconectarse; desde la v1.274 también al volver a abrir la
         * app (los guarda la pantalla en su ranura, [Credenciales.guardarMapaFijado], y vuelven al conectar).
         */
        private val mapasFijados = java.util.concurrent.ConcurrentHashMap<Int, String>()

        /** El piloto de misiones de cada ranura con su cuenta y personaje (v1.278): sigue al reconectarse ([arrancarAcompanante]). */
        private val pilotosGuardados = java.util.concurrent.ConcurrentHashMap<Int, Pair<String, roidle.nucleo.PilotoDeMisiones>>()

        /** El lugar 0 cambió de cuenta desde la última conexión (v1.393): lo suyo se olvida al conectar ([arrancar]). */
        @Volatile private var otraEnElPrimero = false

        /**
         * El lugar [lugar] cambió de cuenta o quedó libre (v1.393): lo que la app recuerda por lugar no pasa a la nueva. El mapa fijado seguía en
         * memoria (la nueva se iba al de la anterior) y, si la de antes se jugaba a mano en el navegador, la nueva no se conectaba.
         */
        fun olvidarLoDelLugar(c: Almacenes, lugar: Int) {
            if (lugar == 0) {
                otraEnElPrimero = true
                Preferencias.olvidarMapaFijadoPrincipal(c)
                return
            }
            val ranura = lugar - 1
            mapasFijados.remove(ranura)
            Preferencias.guardarNombreAMano(c, ranura, "")
            val m = Preferencias.aMano(c)
            if (ranura in m.acompanantes) Preferencias.guardarAMano(c, m.copy(acompanantes = m.acompanantes - ranura))
            enServicio { i -> if (ranura in i.aMano.acompanantes) { i.aMano = i.aMano.copy(acompanantes = i.aMano.acompanantes - ranura); i.guardarAMano() } }
        }

        /** El mapa que le fijaste al acompañante de [ranura] (v1.269); null = ninguno. */
        fun mapaFijadoDe(ranura: Int): String? = mapasFijados[ranura]

        /**
         * Desde la pantalla (v1.269): fija [mapa] a quien juega por su cuenta en [ranura] (va y se queda ahí hasta que lo sueltes); null lo
         * suelta y la app vuelve a elegir su mapa. False si la app no está conectada.
         */
        fun fijarMapaAcompanante(ranura: Int, mapa: String?): Boolean {
            if (mapa == null) mapasFijados.remove(ranura) else mapasFijados[ranura] = mapa
            return enServicio { i ->
                val c = i.companeros.firstOrNull { it.a.ranura == ranura } ?: return@enServicio
                val antes = c.a.mapaFijado
                if (antes == mapa) return@enServicio
                c.a.mapaFijado = mapa
                c.a.mapaPropuesto = null; c.moverA = null; c.ultimoSeguir = 0L; c.propuestaAvisada = ""
                val nombre = { m: String -> Registro.datos.mapas[m]?.nombre ?: m }
                if (mapa != null) Registro.anotar("[${c.a.quien()}] Le fijaste ${nombre(mapa)}: se queda ahí hasta que lo sueltes.")
                else if (antes != null) {
                    c.mapaPropioEn = 0L; c.destinoPropio = null
                    c.a.mapaPropioTexto = "Soltaste ${nombre(antes)}: elige su mapa enseguida."
                    Registro.anotar("[${c.a.quien()}] Soltaste ${nombre(antes)}: vuelvo a elegir mi mapa.")
                }
            }
        }

        /** Desde la pantalla (v1.269, «Ir»): quien juega por su cuenta en [ranura] va ya al mapa que le conviene ([Acompanante.mapaPropuesto]). */
        fun irAlMapaPropuesto(ranura: Int): Boolean = hayAcompanante(ranura) && enServicio { i ->
            val c = i.companeros.firstOrNull { it.a.ranura == ranura } ?: return@enServicio
            val m = c.a.mapaPropuesto ?: return@enServicio
            c.a.mapaPropuesto = null
            c.moverA = m to "lo pediste con «Ir»"
        }

        /**
         * Desde la pantalla (v1.269): mandaste a quien juega por su cuenta en [ranura] a cazar en [mapa] («Ir a cazar» en Mapas): su elección
         * de mapa no lo mueve de ahí antes de media hora (como un viaje a mano de la principal) y los demás lo cuentan como ocupado.
         */
        fun viajeManualAcompanante(ranura: Int, mapa: String): Boolean = hayAcompanante(ranura) && enServicio { i ->
            val c = i.companeros.firstOrNull { it.a.ranura == ranura } ?: return@enServicio
            if (!c.a.eligeSuMapa) return@enServicio
            c.cambioPropioEn = System.currentTimeMillis(); c.cambioAMano = true; c.destinoPropio = mapa
            c.a.mapaPropuesto = null; c.moverA = null; c.propuestaAvisada = ""
            c.a.mapaPropioTexto = "Caza en ${Registro.datos.mapas[mapa]?.nombre ?: mapa}: lo mandaste tú (la app no lo cambia antes de media hora)."
        }

        /** Desde la pantalla (v1.269): pausa ([pausar]) o reanuda el piloto de misiones del acompañante de [ranura]. */
        fun pausarPilotoAcompanante(ranura: Int, pausar: Boolean): Boolean = hayAcompanante(ranura) && enServicio { i ->
            val c = i.companeros.firstOrNull { it.a.ranura == ranura } ?: return@enServicio
            val p = c.a.piloto
            if (p.pausado == pausar) return@enServicio
            p.pausado = pausar
            if (!pausar) c.muertesMision.clear()
            c.misionesRevisadasEn = 0L
            Registro.anotar("[${c.a.quien()}] Piloto de misiones: " + if (pausar) "en pausa (lo pausaste)." else "sigue (lo reanudaste).")
        }

        /**
         * Desde la pantalla (v1.269): pone ([hacer]) o quita la misión [id] del piloto de misiones del acompañante de [ranura]
         * ([roidle.nucleo.PilotoDeMisiones.HISTORIA]: su Historia). Lo que le pones queda suyo (no sale cuando la principal lo deja).
         */
        fun misionAcompanante(ranura: Int, id: String, hacer: Boolean): Boolean = hayAcompanante(ranura) && enServicio { i ->
            val c = i.companeros.firstOrNull { it.a.ranura == ranura } ?: return@enServicio
            val a = c.a; val p = a.piloto
            val nombre = if (id == roidle.nucleo.PilotoDeMisiones.HISTORIA) "mi Historia"
                else "«${a.misiones?.misiones?.firstOrNull { it.id == id }?.nombre ?: id}»"
            if (hacer) {
                if (id in p.cola && id !in p.solas) return@enServicio
                // v1.275: lo pides tú (si lo había tomado solo, ahora es tuyo; si lo habías quitado, vuelve).
                p.agregarPorTi(id)
                // Como con la principal: lo que le pones lo hace ya (si su piloto estaba en pausa, sigue).
                if (p.pausado) { p.pausado = false; c.muertesMision.clear() }
            } else {
                if (id !in p.cola) return@enServicio
                // v1.275: lo quitas tú: no lo vuelve a tomar solo ni a copiar de la principal.
                p.quitarPorTi(id); c.edenEnSuPiloto -= id
            }
            c.espejadas -= id
            c.misionesRevisadasEn = 0L
            Registro.anotar("[${a.quien()}] Piloto de misiones: " + (if (hacer) "hago $nombre (lo pediste)." else "dejo $nombre (lo quitaste)."))
        }

        /** Desde la pantalla (v1.201): un acompañante va ya a la tienda (vende y repone pociones) y vuelve a cazar. */
        fun tiendaAcompananteYa(ranura: Int): Boolean = hayAcompanante(ranura) && enServicio { i ->
            val c = i.companeros.firstOrNull { it.a.ranura == ranura } ?: return@enServicio
            val s2 = c.sesion
            if (c.a.paso != Paso.CAZANDO || !s2.protocoloEstable || s2.enMandado || s2.muerto || s2.viajando) {
                Registro.anotar("[${c.a.quien()}] Ahora no puede ir a la tienda (viajando, en otro mandado o recién conectada)."); return@enServicio
            }
            val plan = Registro.planDeTiendaAcompanante(c.a, null, s2.mapaParaVolver.ifBlank { null })
            if (plan == null) { Registro.anotar("[${c.a.quien()}] No pude armar su viaje a la tienda."); return@enServicio }
            c.ultimaTiendaPropia = System.currentTimeMillis()
            Registro.anotar("[${c.a.quien()}] Va a la tienda (lo pediste) y vuelve a cazar.")
            s2.irDeCompras(plan)
        }

        /**
         * Desde la pantalla (v1.201, «Intentar» en el detalle de la pieza): una visita a la forja para subir un nivel la pieza puesta
         * [indice] de [ranura] (null = la principal), solo ese intento. [respuesta] llega en el hilo de las sesiones: null si salió a la
         * forja; si no, por qué no.
         */
        fun refinarAMano(ranura: Int?, indice: Int, respuesta: (String?) -> Unit): Boolean =
            enServicio { i -> respuesta(try { i.refinarAMano(ranura, indice) } catch (e: Exception) { "no pude (${e.javaClass.simpleName})" }) }

        /**
         * Desde la pantalla (v1.201, «Comprar y poner»): comprar [objeto] en [tienda] para [ranura] (null = la principal) y ponérselo en
         * [ponerEn]. Las reglas de la compra sola: sin tocar la reserva de zeny ni pasar del 70 % de peso; vende el botín de paso.
         */
        fun comprarPiezaYa(ranura: Int?, objeto: Int, ponerEn: Int, tienda: roidle.nucleo.Tienda, precio: Int): Boolean =
            enServicio { i -> i.comprarPieza(ranura, objeto, ponerEn, tienda, precio) }

        /** Desde la pantalla: recalcular ya. */
        // Sin la principal en la app también (v1.278): el equipo de los acompañantes se calcula sin ella ([revisarAutopiloto]).
        fun recalcularAutopiloto(): Boolean = enServicio { i -> i.recalcularYa() }

        fun orden(accion: (Sesion) -> Unit): Boolean {
            val s = instancia ?: return false
            if (s.ranurasExternas != null) return false
            s.ejecutar(accion)
            return true
        }

        val ranurasIndividuales: Set<Int>? get() = instancia?.ranurasExternas

        /** Quién se juega a mano en el navegador ahora (con el servicio parado, lo guardado). */
        fun aMano(c: Almacenes): Preferencias.AMano = instancia?.aMano ?: Preferencias.aMano(c)

        /**
         * Desde la pantalla «Ver en vivo» (v1.348): empezar a mirar al personaje de [ranura] (-1 = el del lugar 0). false = la caza no
         * está corriendo. Lo que pase después llega a [pantalla] en el hilo de las sesiones.
         */
        fun mirar(ranura: Int, pantalla: EnVivo.Pantalla): Boolean = enServicio { i -> i.mirar(ranura, pantalla) }
        /** Desde la pantalla «Ver en vivo»: se cerró. */
        fun dejarDeMirar(pantalla: EnVivo.Pantalla): Boolean = enServicio { i -> i.dejarDeMirar(pantalla) }
        /**
         * Desde la pantalla «Ver en vivo»: algo que hizo la página (abrió, mandó o cerró un canal; se cargó de nuevo), para el espejo de
         * [pantalla], en el hilo de las sesiones. Nada de eso llega al servidor.
         */
        fun deLaPagina(pantalla: EnVivo.Pantalla, f: (roidle.nucleo.Espejo) -> Unit): Boolean = enServicio { i ->
            i.mirada?.takeIf { it.pantalla === pantalla }?.let { f(it.espejo); i.atenderMirada() }
        }
        /** Si la app lleva ahora al personaje de [ranura] (-1 = el del lugar 0): se le puede ofrecer «Ver en vivo». */
        fun loLlevaLaApp(ranura: Int): Boolean = try {
            val i = instancia
            val s = if (ranura < 0) i?.sesion?.takeIf { i.ranurasExternas == null } else i?.companeros?.firstOrNull { it.a.ranura == ranura }?.sesion
            i?.hilo != null && s != null && s.paso != Paso.DETENIDO
        } catch (e: Exception) { false }
        /** En qué va el espejo de «Ver en vivo» (para el diagnóstico); null si no hay nadie mirando. */
        fun estadoEnVivo(): String? = try {
            instancia?.mirada?.let { m ->
                "mira a ${if (m.ranura < 0) "la cuenta 1" else "la cuenta ${m.ranura + 2}"} · ${m.espejo.resumen()}" +
                    m.pantalla.diagnostico().let { if (it.isEmpty()) "" else " · la página: $it" }
            }
        } catch (e: Exception) { null }

        /** Desde la pantalla: soltar a la principal para jugarla a mano. */
        fun soltarPrincipal(): Boolean = enServicio { i -> if (i.sesion != null) i.soltarPrincipal() }
        /** Desde la pantalla: la principal vuelve al automático. */
        fun retomarPrincipal(): Boolean = enServicio { i -> i.retomarPrincipal() }
        /** Desde la pantalla: soltar a un acompañante para jugarlo a mano. */
        fun soltarAcompanante(ranura: Int): Boolean = enServicio { i -> i.soltarAcompanante(ranura) }
        /** Desde la pantalla: un acompañante vuelve al automático. */
        fun retomarAcompanante(ranura: Int): Boolean = enServicio { i -> i.retomarAcompanante(ranura) }
        /** Desde la pantalla: encender o apagar el registro solo de cartas en el álbum (en todas las cuentas conectadas). */
        fun aplicarAlbum(activo: Boolean): Boolean = enServicio { i -> i.loDeCadaUnoEnTodas() }
        /** Desde la ficha de [nombre] (v1.281): [parte] encendida o apagada solo para él (ya guardado en [Preferencias.guardarDeCadaUno]). */
        fun aplicarDeCadaUno(nombre: String, parte: String, hacer: Boolean): Boolean = enServicio { i -> i.aplicarDeCadaUno(nombre, parte, hacer) }
        /** Desde la pantalla (v1.275): «Hacer las misiones solas» encendido o apagado. */
        fun aplicarMisionesSolas(activo: Boolean): Boolean = enServicio { i -> i.aplicarPlanDeMisiones(activo) }
        /** Desde la pantalla: subir sola (o no) la Torre sem Fim cada semana (v1.222). Apagada, quien va de camino vuelve a cazar. */
        fun aplicarTorre(activo: Boolean): Boolean = enServicio { i ->
            i.sesion?.torreAutomatica = activo
            i.companeros.forEach { it.sesion.torreAutomatica = activo }
        }
        /** Desde la pantalla: gastar solos (o no) los puntos del Codex de cada personaje. */
        fun aplicarCodex(activo: Boolean): Boolean = enServicio { i -> i.loDeCadaUnoEnTodas() }
        /** Cuántas veces se guardó la config de cada personaje en la última hora y qué cambió (para el diagnóstico; v1.185). */
        fun estadoGuardadosConfig(): List<Pair<String, String>> = try {
            val i = instancia
            if (i == null) emptyList() else
                listOfNotNull(i.sesion?.let { s -> Registro.nombrePersonaje.ifBlank { "Tu cuenta" } to s.resumenGuardadosDeConfig }) +
                    i.companeros.toList().map { c -> c.a.quien() to c.sesion.resumenGuardadosDeConfig }
        } catch (e: Exception) { emptyList() }
        /** La sesión del personaje [nombre] (la principal o un acompañante conectado); null si no está. */
        fun sesionDe(nombre: String): Sesion? = try {
            val i = instancia
            when {
                i == null || nombre.isBlank() -> null
                nombre.equals(Registro.nombrePersonaje, true) -> i.sesion
                else -> i.companeros.toList().firstOrNull { it.a.nombre.equals(nombre, true) }?.sesion
            }
        } catch (e: Exception) { null }
        /** El historial de la forja de cada personaje conectado (v1.185, para el diagnóstico); sin intentos no sale. */
        fun estadoHistorialForja(): List<Pair<String, String>> = try {
            val i = instancia
            fun nombre(id: Int) = Registro.datos.objeto(id)?.nombre ?: "objeto $id"
            if (i == null) emptyList() else
                (listOfNotNull(i.sesion?.let { s -> Registro.nombrePersonaje.ifBlank { "Tu cuenta" } to s.historialForja.resumen(::nombre) }) +
                    i.companeros.toList().map { c -> c.a.quien() to c.sesion.historialForja.resumen(::nombre) }).filter { it.second.isNotBlank() }
        } catch (e: Exception) { emptyList() }
        /** Los puntos y los atributos del Codex de cada personaje conectado (para el diagnóstico). */
        fun estadoCodex(): List<Pair<String, String>> = try {
            val i = instancia
            if (i == null) emptyList() else
                listOfNotNull(i.sesion?.let { s -> Registro.nombrePersonaje.ifBlank { "Tu cuenta" } to (s.puntosDelCodex?.let { roidle.nucleo.PuntosDelCodex.resumen(it) } ?: "todavía sin leer") }) +
                    i.companeros.toList().map { c -> c.a.quien() to (c.sesion.puntosDelCodex?.let { roidle.nucleo.PuntosDelCodex.resumen(it) } ?: "todavía sin leer") }
        } catch (e: Exception) { emptyList() }
        /** Cómo están las praças de cada personaje conectado (para BOT y el diagnóstico). */
        /** Lo que ignoraba quien va delante antes de cazar su zona para el otro teléfono (v1.385, [conSuFiltro]): eso vale para los demás. Null = no la caza. */
        fun ignoradosAntesDeSuZona(): List<Int>? = try { instancia?.let { Preferencias.evitarAntesDeSuZona(it, it.principalDeLosEvitados()) } } catch (e: Exception) { null }

        /** La config de la principal de antes de entrar a su praça (adentro la suya no tiene tus ignorados); null = no está en una. */
        fun configDeAntesDePraca(): org.json.JSONObject? = try {
            // También la de una visita que cortó una caída, mientras su vuelta siga pendiente (v1.200).
            instancia?.sesion?.let { s -> s.configAlVolverDeLaVisita ?: s.configDeLaVueltaPendiente() }
        } catch (e: Exception) { null }
        /** La principal está adentro (o yendo) a su praça o a la Sala de MVP (v1.335): el grupo sigue sin ella. */
        fun principalEnPraca(): Boolean = try { instancia?.sesion?.regresoDeLaVisita != null } catch (e: Exception) { false }

        /** Lo último del correo, de la Presença y de los eventos de cada conectado (v1.211, para el diagnóstico). */
        fun estadoRecogidas(): List<Pair<String, String>> = try {
            val i = instancia
            if (i == null) emptyList() else
                (listOfNotNull(i.sesion?.let { s -> Registro.nombrePersonaje.ifBlank { "Tu cuenta" } to s.recogidas }) +
                    i.companeros.toList().map { c -> c.a.quien() to c.sesion.recogidas })
                    .flatMap { (n, l) -> l.map { n to it } }
        } catch (e: Exception) { emptyList() }

        /**
         * Por qué la principal ([ranura] null) o el acompañante de [ranura] no puede comprar su munición sola (v1.270); null = puede, ya va o
         * no se sabe (sin conectar).
         */
        fun municionBloqueada(ranura: Int?): String? = try {
            val i = instancia
            when {
                i == null -> null
                ranura == null -> i.municionPrincipal.bloqueo
                else -> i.companeros.toList().firstOrNull { it.a.ranura == ranura }?.municion?.bloqueo
            }
        } catch (e: Exception) { null }

        /** Lo que sube el botín de cada uno (v1.353), con «Farmear el equipo» encendido: el que tiene puesto, o por qué no usa lo que lleva. */
        fun estadoDelBono(): List<Pair<String, String>> = try {
            val i = instancia
            if (i == null || !Preferencias.farmearEquipo(i.almacenes)) emptyList() else
                (listOfNotNull(i.sesion?.let { Registro.nombrePersonaje.ifBlank { "Tu cuenta" } to it.textoDelBono }) +
                    i.companeros.toList().map { c -> c.a.quien() to c.sesion.textoDelBono }).filter { it.second.isNotBlank() }
        } catch (e: Exception) { emptyList() }

        /** La poción de velocidad de cada uno (v1.345): la que toma, cuántas lleva, si la tiene puesta y lo que el juego dijo de ella. */
        fun estadoVelocidad(): List<Pair<String, String>> = try {
            val i = instancia
            fun de(nombre: String, s: Sesion, mochila: List<roidle.nucleo.EnMochila>, estados: Set<Int>) =
                roidle.nucleo.PocionesDeVelocidad.resumen(Registro.velocidadDe(nombre), mochila, estados) { s.velocidadSirve(it) }
            if (i == null) emptyList() else
                (listOfNotNull(i.sesion?.let { Registro.nombrePersonaje.ifBlank { "Tu cuenta" } to de(Registro.nombrePersonaje, it, Registro.mochila, Registro.estados.keys) }) +
                    i.companeros.toList().map { c -> c.a.quien() to de(c.a.nombre, c.sesion, c.a.mochila, c.a.estados.keys) }).filter { it.second.isNotBlank() }
        } catch (e: Exception) { emptyList() }

        /** El SP de quien ataca (v1.380): lo que gasta su habilidad, lo que recupera, las pociones que se le pagan solas y las que lleva. */
        fun estadoSp(): List<Pair<String, String>> = try {
            val i = instancia
            fun de(nombre: String, mochila: List<roidle.nucleo.EnMochila>) =
                roidle.nucleo.PocionesDeSp.resumen(Registro.cuentaDeSp(nombre), mochila) { id -> Registro.datos.objeto(id)?.nombre ?: "Objeto $id" }
            if (i == null) emptyList() else
                (listOfNotNull(i.sesion?.let { Registro.nombrePersonaje.ifBlank { "Tu cuenta" } to de(Registro.nombrePersonaje, Registro.mochila) }) +
                    i.companeros.toList().map { c -> c.a.quien() to de(c.a.nombre, c.a.mochila) }).filter { it.second.isNotBlank() }
        } catch (e: Exception) { emptyList() }

        /** La munición de quien la usa (principal y acompañantes), en una frase cada uno. */
        fun estadoMunicion(): List<Pair<String, String>> = try {
            val i = instancia
            if (i == null) emptyList() else
                (listOf(Registro.nombrePersonaje.ifBlank { "Tu cuenta" } to i.municionPrincipal.estado) +
                    i.companeros.toList().map { c -> c.a.quien() to c.municion.estado }).filter { it.second.isNotBlank() }
        } catch (e: Exception) { emptyList() }

        /** Lo de los MVP de cada conectado (v1.334): la Plaza de MVP con los jefes de la semana, sus boletos y sus Monedas de MVP. */
        fun estadoMvp(): List<Pair<String, String>> = try {
            val i = instancia
            if (i == null) emptyList() else
                (listOfNotNull(i.sesion?.let { Registro.nombrePersonaje.ifBlank { "Tu cuenta" } to it.resumenDeMvp }) +
                    i.companeros.toList().map { c -> c.a.quien() to c.sesion.resumenDeMvp }).filter { it.second.isNotBlank() }
        } catch (e: Exception) { emptyList() }

        fun estadoPracas(): List<Pair<String, String>> = try {
            val i = instancia
            if (i == null) emptyList() else
                // Lo armado en el hilo de cada sesión (leer sus campos desde la pantalla podía dar una línea a medias).
                listOfNotNull(i.sesion?.let { Registro.nombrePersonaje.ifBlank { "Tu cuenta" } to it.resumenDePracas.ifBlank { "esperando datos de las plazas" } }) +
                    i.companeros.toList().map { c -> c.a.quien() to c.sesion.resumenDePracas.ifBlank { "esperando datos de las plazas" } }
        } catch (e: Exception) { emptyList() }

        /** Al conectar desde la pantalla, la app retoma a todos. */
        fun olvidarAMano(c: Almacenes) = Preferencias.guardarAMano(c, Preferencias.AMano("", emptySet()))

        /** Si hay una caza andando (la pantalla, antes de pedirle algo al servicio). */
        val hayCaza: Boolean get() = instancia != null

        private const val AVISO_OBJETO = 10
        private const val AVISO_MUERTE = 11
        private const val AVISO_PESO = 12
        private const val AVISO_SIN_OBJETIVO = 13
        private const val AVISO_MISION = 14
        private const val AVISO_AUTOPILOTO = 15
        private const val AVISO_PASE = 16
        private const val AVISO_CLASE = 17
        /** Android cerró la app y no la dejó volver a conectarse sola (lo avisa el servicio, [ServicioCaza]). */
        const val AVISO_REINICIO = 18
        /** Un hallazgo que hay que mirar (v1.369). */
        private const val AVISO_HALLAZGO = 19
        /** La propuesta de mapa de quien juega por su cuenta (v1.269): 40 a 44, uno por acompañante. */
        private const val AVISO_MAPA_PROPIO = 40
        /** Lo que el juego dijo de una cuenta (v1.267): 30 la principal, 31 a 35 los acompañantes. */
        private const val AVISO_SEGURIDAD = 30

        /** El acompañante de [ranura] está fuera del grupo: adentro (o yendo) a su praça, haciendo su prueba de clase solo o jugando por su cuenta. */
        fun acompananteFuera(ranura: Int): Boolean = try {
            instancia?.companeros?.firstOrNull { it.a.ranura == ranura }?.let { c ->
                c.sesion.regresoDeLaVisita != null || c.mapaCerrado != null || c.atrasado || c.a.independiente ||
                    (c.pilotoClase != null && c.pruebaDeClase.let { it != null && it != "mestre" } && c.pruebaEnGrupo == null)
            } == true
        } catch (e: Exception) { false }
    }
}

/** El pase cede si en su mapa el grupo gana menos de esta parte de la EXP del mejor mapa (v1.192). */
private const val PASE_EXP_MINIMA = 0.4
/** Lo que dice el piloto del pase mientras no llega el estado del pase (v1.277: las cartas lo esperan hasta 2 min, [Caza.pasear]). */
private const val PIDIENDO_PASE = "Pidiendo las misiones del pase…"
/** Al empezar el turno de este teléfono con el grupo en dos (v1.385): lo que tardan sus misiones, el pase, el equipo y las cartas en elegir qué cazar. */
private const val MIRAR_LO_SUYO_MS = 90_000L
/** Siguiendo al otro teléfono hace más que esto, no es uno de sus turnos que solo miran si les falta algo. */
private const val SIGUE_DE_VERDAD_MS = 150_000L
/** Con los dos pilotos juntos: cada cuánto se le cuenta al otro teléfono lo que cambia con cada monstruo, y qué parámetros son. */
private const val SUS_NUMEROS_MS = 30_000L
private val CAMBIAN_SEGUIDO = setOf("Peso", "Zeny")
/** Lo que dice el farmeo de cartas mientras se calculan las de la build de cada uno (v1.384). */
private const val MIRANDO_CARTAS = "Mirando qué cartas de su build le faltan a cada uno…"
/** Cada cuánto se vuelven a calcular las cartas de la build de alguien aunque no haya cambiado nada (v1.384). */
private const val CARTAS_DE_BUILD_MS = 10 * 60_000L
