package roidle.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import roidle.nucleo.ConfigDelJuego
import roidle.nucleo.ConfigServidor
import roidle.nucleo.EditarConfig
import roidle.nucleo.Evento
import roidle.nucleo.Paso
import roidle.nucleo.Sesion
import roidle.nucleo.TablaDeTamanos
import roidle.nucleo.VersionDelCliente
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * Mantiene la conexión con el juego con la pantalla apagada. Android no corta un servicio en primer
 * plano; la notificación fija es el precio. Un solo hilo maneja la sesión: red, reloj y órdenes.
 */
class ServicioCaza : Service() {
    private var hilo: ScheduledExecutorService? = null
    private var sesion: Sesion? = null
    private var red: RedOkHttp? = null
    private var candado: PowerManager.WakeLock? = null
    private var casillas: CasillasDelJuego? = null
    // La segunda cuenta del grupo (acompañante): su propia conexión, en el mismo hilo.
    private var sesion2: Sesion? = null
    private var red2: RedOkHttp? = null
    private var nombrePrincipal = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACCION_DETENER) {
            detenerTodo("Detenida por ti.")
            return START_NOT_STICKY
        }
        ponerEnPrimerPlano("Arrancando…")
        if (hilo == null) arrancar()
        return START_STICKY
    }

    private fun arrancar() {
        val h = Executors.newSingleThreadScheduledExecutor()
        hilo = h
        instancia = this
        Registro.activo = true
        Registro.nuevaSesion()
        candado = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "roidle:caza")
            .apply { setReferenceCounted(false); acquire() }

        val r = RedOkHttp(
            hilo = h,
            alAbrir = { sesion?.alAbrir(it) },
            alRecibir = { id, datos -> sesion?.alRecibir(id, datos) },
            alCerrar = { id, codigo, razon -> sesion?.alCerrar(id, codigo, razon) },
        )
        red = r

        h.execute {
            try {
                val tabla = TablaDeTamanos.delRecurso()
                val s = Sesion(r, tabla, refrescarConfig = { leerConfig(r) }) { e -> alEvento(e) }
                sesion = s
                s.fuenteDeCasillas = CasillasDelJuego(this, r).also { casillas = it }
                val config = leerConfig(r)
                val cuenta = Credenciales.leer(this)
                if (cuenta.usuario.isBlank() || cuenta.contrasena.isBlank()) {
                    detenerTodo("Falta el usuario o la contraseña.")
                    return@execute
                }
                Registro.anotar("Conectando a ${config.url(config.direccion, config.puerto)} (packetver ${config.packetver}).")
                s.iniciar(cuenta, config, System.currentTimeMillis())
                Preferencias.cargarAutopiloto(this)
                Autopiloto.alGuardarMemoria = { Preferencias.guardarMemoria(this) }
                Registro.alGuardarAutopiloto = { Preferencias.guardarAutopiloto(this) }
                s.destinoTrasMorir = { Autopiloto.destinoTrasMorir(it) }
                aplicarGrupo()
                arrancarAcompanante(config)
                Autopiloto.alConfigAcompanante = { c, avanza ->
                    sesion2?.let { s2 -> s2.guardarConfig(c); if (Acompanante.grupo?.enGrupo == true) s2.preferenciaDeGrupo(avanza) }
                }
                Registro.calibracion = Preferencias.calibracion(this)
                Registro.reglasDeVenta = Preferencias.reglasDeVenta(this)
                Registro.alCalibrar = { v -> Preferencias.guardarCalibracion(this, v) }
            } catch (e: Exception) {
                detenerTodo("No pude arrancar: ${e.javaClass.simpleName} · ${e.message}")
                return@execute
            }
            // El autopiloto: el primer cálculo a los 90 s y luego cada 5 min.
            h.scheduleWithFixedDelay({ try { revisarAutopiloto() } catch (e: Exception) { Registro.anotar("Autopiloto: ${e.message}") } }, 90, 300, TimeUnit.SECONDS)
            h.scheduleWithFixedDelay({
                try { sesion2?.tic(System.currentTimeMillis()); sincronizarGrupo(); configurarAcompanante() } catch (e: Exception) { Registro.anotar("[acompañante] Error en el reloj: ${e.javaClass.simpleName} · ${e.message}") }
                try {
                    sesion?.tic(System.currentTimeMillis())
                } catch (e: Exception) {
                    Registro.anotar("Error en el reloj de la sesión: ${e.javaClass.simpleName} · ${e.message}")
                }
            }, 1, 1, TimeUnit.SECONDS)
        }
    }

    /**
     * La dirección del puente y la versión del cliente se leen del juego cada vez: cambian con sus
     * actualizaciones. Si no se pueden leer, queda lo conocido y se avisa.
     */
    private fun leerConfig(r: RedOkHttp): ConfigServidor {
        val base = try {
            val leido = ConfigDelJuego.leer(r.texto(ConfigDelJuego.URL))
            leido.avisos.forEach { Registro.anotar(it) }
            leido.config
        } catch (e: Exception) {
            Registro.anotar("No pude leer Config.local.js del juego (${e.message}); uso la dirección conocida.")
            ConfigServidor()
        }
        val version = try {
            VersionDelCliente.leer(r.texto(VersionDelCliente.URL))
                ?: run { Registro.anotar("versao-do-cliente.json no trae la versión."); null }
        } catch (e: Exception) {
            Registro.anotar("No pude leer la versión del juego (${e.message}).")
            null
        }
        if (version == null) {
            Registro.anotar("Sin la versión del juego, el servidor probablemente rechace la entrada (código 5).")
            return base
        }
        Registro.anotar("Versión del juego: $version.")
        return base.copy(version = version)
    }

    // ── Grupo entre tus cuentas ─────────────────────────────────────────────────────────────────

    /** La config de grupo para cada sesión: el líder es el personaje principal (o el que pongas), los tuyos, los dos. */
    private fun aplicarGrupo() {
        val g = Preferencias.grupo(this)
        val acomp = Credenciales.leerAcompanante(this)
        val nombre2 = Acompanante.nombre.ifBlank { acomp.personaje }
        val mios = (g.otrosNombres + nombrePrincipal + nombre2).filter { it.isNotBlank() }.toSet()
        val lider = g.lider.ifBlank { nombrePrincipal }
        sesion?.configDeGrupo = roidle.nucleo.ConfigDeGrupo(g.activo, g.lider, mios, g.expRepartida, g.botinComun)
        // El acompañante solo actúa cuando ya se sabe quién es el líder.
        sesion2?.configDeGrupo = roidle.nucleo.ConfigDeGrupo(g.activo && lider.isNotBlank(), lider, mios, g.expRepartida, g.botinComun)
        Registro.grupoMiembro = g.activo && g.lider.isNotBlank() && !g.lider.equals(nombrePrincipal, true)
    }

    private fun arrancarAcompanante(config: roidle.nucleo.ConfigServidor) {
        if (sesion2 != null) return
        val g = Preferencias.grupo(this)
        val cuenta = Credenciales.leerAcompanante(this)
        if (!g.activo || cuenta.usuario.isBlank() || cuenta.contrasena.isBlank()) return
        val h = hilo ?: return
        Acompanante.reiniciar()
        val r = RedOkHttp(hilo = h, alAbrir = { sesion2?.alAbrir(it) }, alRecibir = { id, d -> sesion2?.alRecibir(id, d) }, alCerrar = { id, c, m -> sesion2?.alCerrar(id, c, m) })
        red2 = r
        val s2 = Sesion(r, roidle.nucleo.TablaDeTamanos.delRecurso(), refrescarConfig = { leerConfig(r) }) { e ->
            Acompanante.aplicar(e)
            when (e) {
                is Evento.Ficha -> { aplicarGrupo(); sesion2?.let { aplicarBuild(it, e.personaje, principal = false) } }
                // Al entrar al mapa con el bot apagado, lo enciende (el acompañante caza solo).
                is Evento.Bot -> {
                    if (e.estado.ligado == false && Acompanante.paso == Paso.CAZANDO) sesion2?.encenderBot()
                    // Llegaron sus habilidades o su config por primera vez: configurar enseguida.
                    if ((e.estado.skills != null || e.estado.config != null) && ultimoTextoAcompanante.isEmpty()) configurarPronto = true
                }
                is Evento.MapaActual -> configurarPronto = true
                else -> Unit
            }
        }
        sesion2 = s2
        Registro.anotar("Grupo: conecto también la cuenta acompañante (${cuenta.personaje.ifBlank { cuenta.usuario }}).")
        s2.iniciar(cuenta, config, System.currentTimeMillis())
        aplicarGrupo()
    }

    // ── Builds: cada personaje la suya ──────────────────────────────────────────────────────────

    /** La build de [p] (guardada para ese personaje; si no hay, la más parecida a sus atributos). */
    private fun aplicarBuild(s: Sesion, p: roidle.nucleo.Personaje, principal: Boolean) {
        val clase = roidle.nucleo.SeguirBuild.CLASES[p.clase]
        val (b, elegidaAhora) = Preferencias.resolverBuild(this, p.nombre, clase, p.nivelBase, roidle.nucleo.Atributos(p.str, p.agi, p.vit, p.int, p.dex, p.luk))
        if (elegidaAhora && b != null) Registro.anotar("Build: ${p.nombre} no tenía build; elegí «${b.nombre}», la de su clase más parecida a sus atributos (cámbiala en BOT si quieres).")
        s.seguirBuild(b)
        if (principal) Autopiloto.build = b else Acompanante.build = b
    }

    // ── Moverse juntos ──────────────────────────────────────────────────────────────────────────
    private var ultimoSeguir = 0L
    private var destinoSeguido = ""

    /**
     * El acompañante va a donde está el líder, apenas el líder llega (o cada segundo si quedó atrás):
     * con el grupo del juego se teletransporta a él (mismo mapa y canal); si no hay grupo, viaja al mapa.
     * No lo mueve mientras alguno compra, muere o el líder todavía viaja.
     */
    private fun sincronizarGrupo(forzar: Boolean = false) {
        val s = sesion ?: return
        val s2 = sesion2 ?: return
        if (!Preferencias.grupo(this).activo || Registro.grupoMiembro) return
        if (s.paso != Paso.CAZANDO || Acompanante.paso != Paso.CAZANDO) return
        if (s.enMandado || s2.enMandado || s.muerto || s2.muerto || s.viajando || s2.viajando) return
        // Si el acompañante necesita tienda, va todo el grupo.
        val ahora = System.currentTimeMillis()
        Acompanante.necesitaTienda()?.let { motivo ->
            if (ahora - ultimaTienda >= 600_000 && Registro.bot?.ligado == true) {
                Registro.anotar("Grupo: ${Acompanante.nombre.ifBlank { "el acompañante" }} necesita tienda ($motivo): vamos todos.")
                revisarTienda(s, aMano = true); return
            }
        }
        val destino = Registro.mapaActual.substringBefore('@')
        if (destino.isBlank() || destino == Acompanante.mapa.substringBefore('@')) return
        if (!forzar && destino == destinoSeguido && ahora - ultimoSeguir < 20_000) return
        ultimoSeguir = ahora; destinoSeguido = destino
        if (Acompanante.grupo?.enGrupo == true) s2.irAlLiderYa(destino) else s2.viajarYCazar(destino, null)
    }

    // ── El bot del acompañante: rol, apoyo y habilidades ────────────────────────────────────────
    private var ultimaConfigAcompanante = 0L
    @Volatile private var configurarPronto = false
    private var ultimoTextoAcompanante = ""
    private var ultimaFaltaAnotada = ""

    /** Cada minuto (o apenas llegan su config y sus habilidades) arma y guarda la config del bot del acompañante. */
    private fun configurarAcompanante() {
        val s2 = sesion2 ?: return
        if (Autopiloto.modo == Autopiloto.Modo.APAGADO || Acompanante.paso != Paso.CAZANDO || s2.enMandado) return
        val ahora = System.currentTimeMillis()
        if (!configurarPronto && ahora - ultimaConfigAcompanante < 60_000) return
        configurarPronto = false; ultimaConfigAcompanante = ahora
        val quien = Acompanante.nombre.ifBlank { "acompañante" }
        val r = try { Autopiloto.calcularAcompanante() } catch (e: Exception) { Registro.anotar("[$quien] No pude armar su config: ${e.javaClass.simpleName} · ${e.message}"); return }
        if (r == null) {
            if (Autopiloto.faltaAcompanante != ultimaFaltaAnotada) { ultimaFaltaAnotada = Autopiloto.faltaAcompanante; Registro.anotar("[$quien] Todavía no configuro su bot: ${Autopiloto.faltaAcompanante}.") }
            return
        }
        r.aviso?.let { if (it != ultimaFaltaAnotada) { ultimaFaltaAnotada = it; Registro.anotar("[$quien] $it") } }
        val c = r.config
        if (c != null) {
            Registro.anotar("[$quien] Configuro su bot: ${r.texto}.")
            s2.guardarConfig(c)
            // En grupo: el apoyo se queda atrás (mantener distancia); el que pega, adelante.
            s2.preferenciaDeGrupo(r.avanza)
        } else if (r.texto != ultimoTextoAcompanante) Registro.anotar("[$quien] Su bot ya está así: ${r.texto}.")
        ultimoTextoAcompanante = r.texto
        Registro.avisarPantalla()
    }

    /** La principal sale a una tienda: el acompañante va a la misma, vende lo suyo y repone pociones. */
    private fun acompananteATienda(s: Sesion) {
        val s2 = sesion2 ?: return
        if (!Preferencias.grupo(this).activo || Acompanante.paso != Paso.CAZANDO || s2.enMandado) return
        val plan = Registro.planDeTiendaAcompanante(s.tiendaDelMandado) ?: run { Registro.anotar("[${Acompanante.nombre}] no pude armar su viaje a la tienda."); return }
        Registro.anotar("Grupo: ${Acompanante.nombre.ifBlank { "el acompañante" }} va también a la tienda.")
        s2.irDeCompras(plan)
    }

    private fun detenerAcompanante(motivo: String) {
        val s2 = sesion2 ?: return
        sesion2 = null; red2 = null
        try { if (s2.paso != Paso.DETENIDO) s2.detener(motivo) } catch (e: Exception) { }
        Acompanante.paso = Paso.DETENIDO
    }

    // ── Autopiloto ──────────────────────────────────────────────────────────────────────────────
    private val sugeridas = HashSet<String>()
    private var nivelVisto = 0L

    /** Calcula (en el hilo del autopiloto) y luego, en el de la sesión, actúa o avisa según el modo. */
    private fun revisarAutopiloto() {
        if (Autopiloto.modo == Autopiloto.Modo.APAGADO || Registro.paso != Paso.CAZANDO) return
        Autopiloto.calcular {
            ejecutar { s ->
                if (Autopiloto.modo == Autopiloto.Modo.AUTO) Autopiloto.automatico(s)
                else Autopiloto.acciones.filter { sugeridas.add(it.clave) }.firstOrNull()?.let { a ->
                    avisar(AVISO_AUTOPILOTO, "El autopiloto sugiere algo", a.texto + " — tócalo en BOT › Autopiloto › «Hazlo».")
                }
            }
        }
    }

    private var ultimaTienda = 0L
    private var viajeDesde = 0L

    /** Vender y reponer pociones solo: mochila ≥ 70 % o pocas pociones mientras gasta. Cada 10 min como mucho. */
    private fun revisarTienda(s: Sesion, aMano: Boolean = false) {
        if (Registro.paso != Paso.CAZANDO || s.enMandado) return
        val ahora = System.currentTimeMillis()
        if (!aMano) {
            if (Registro.bot?.ligado != true || ahora - ultimaTienda < 600_000) return
            val peso = Registro.parametro("Peso"); val max = Registro.parametro("Peso máximo")
            val lleno = peso != null && max != null && max > 0 && peso * 100 / max >= 70
            val (_, quedan) = Registro.pocionesQuedan()
            val gasta = (Registro.rendimientoActual()?.pocionesHora ?: 0.0) >= 3
            val pocas = gasta && quedan < 8 && Registro.mochila.isNotEmpty()
            if (!lleno && !pocas) return
            Registro.anotar(if (lleno) "Mochila al ${peso!! * 100 / max!!}%: voy a vender y a reponer pociones." else "Quedan $quedan pociones: voy a reponer.")
        }
        val plan = Registro.planDeTienda() ?: run { Registro.anotar("No encontré una tienda para las pociones."); return }
        ultimaTienda = ahora
        s.irDeCompras(plan)
    }

    private fun alEvento(e: Evento) {
        Registro.aplicar(e)
        if (e is Evento.Ficha) { nombrePrincipal = e.personaje.nombre; aplicarGrupo(); sesion?.let { aplicarBuild(it, e.personaje, principal = true) } }
        sesion?.let { s ->
            // Cuánto tarda de verdad cada viaje a la tienda (para descontarlo en los cálculos).
            val ahora = System.currentTimeMillis()
            if (s.enMandado && !Registro.tiendaEnCurso) { viajeDesde = ahora; acompananteATienda(s) }
            if (!s.enMandado && Registro.tiendaEnCurso && viajeDesde > 0) { Autopiloto.registrarViaje((ahora - viajeDesde) / 1000.0); Preferencias.guardarAutopiloto(this); viajeDesde = 0 }
            Registro.tiendaEnCurso = s.enMandado
            if (e is Evento.Parametro || e is Evento.Mochila) revisarTienda(s)
        }
        when (e) {
            is Evento.CambioDePaso -> ponerEnPrimerPlano(textoDeNotificacion())
            is Evento.Abate -> if (e.total % 10 == 0) ponerEnPrimerPlano(textoDeNotificacion())
            is Evento.Bot -> {
                if (e.estado.tipo == "resposta") ponerEnPrimerPlano(textoDeNotificacion())
                vigilarBot(e.estado)
            }
            is Evento.Recogido -> Registro.objetoBuscado?.takeIf { it == e.itemId }?.let {
                val nombre = Registro.datos.objeto(it)?.nombre ?: "el objeto"
                avisar(AVISO_OBJETO, "¡Cayó $nombre!", "Lo recogió el bot en ${Registro.mapaActual}. Llevas ${Registro.lineasBotin().firstOrNull { l -> l.itemId == it }?.cantidad ?: e.cantidad}.")
            }
            is Evento.Parametro -> {
                vigilarParametros()
                // Al subir de nivel, el autopiloto vuelve a mirar mapa, equipo y ruta.
                if (e.nombre == "Nivel base") { if (nivelVisto in 1 until e.valor) revisarAutopiloto(); nivelVisto = e.valor }
            }
            is Evento.Misiones -> if (!e.nuevas) sesion?.let { pilotear(it) }
            is Evento.MapaActual -> sesion?.let { pilotear(it); sincronizarGrupo(forzar = true) }
            is Evento.Historia -> sesion?.let { pilotear(it) }
            is Evento.Detenida -> detenerTodo(null)
            else -> Unit
        }
    }

    // ── Piloto de misiones ──────────────────────────────────────────────────────────────────────
    private var ultimaAccion = ""
    private var ultimaAccionEn = 0L
    private var avisoNpc = ""
    private val intentosEscena = HashMap<String, Int>()
    private var pilotoEstabaActivo = false

    /** Hace lo que decide el piloto (en el hilo de la sesión), sin repetir la misma orden seguido. */
    private fun pilotear(s: Sesion) {
        val p = Registro.piloto
        s.intervaloMisiones = if (p.activo) 30_000L else 120_000L
        if (Registro.paso != Paso.CAZANDO || s.enMandado) return
        val lista = Registro.misiones ?: return
        if (p.cola.isEmpty() && !pilotoEstabaActivo) { Registro.pilotoTexto = ""; return }
        val ahora = System.currentTimeMillis()
        fun una(clave: String, espera: Long, f: () -> Unit) {
            if (clave != ultimaAccion || ahora - ultimaAccionEn > espera) { ultimaAccion = clave; ultimaAccionEn = ahora; f() }
        }
        val nombre = { id: String -> lista.misiones.firstOrNull { it.id == id }?.nombre ?: id }
        val texto = when (val paso = p.decidir(lista, Registro.catalogo, Registro.mapaActual, Registro.historia, Registro.escena)) {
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
                if (avisoNpc != "a:" + paso.mision) { avisoNpc = "a:" + paso.mision; avisar(AVISO_MISION, "Elige tu arma de recompensa", "«${nombre(paso.mision)}» está lista: elige el arma en Misiones.") }
                "«${nombre(paso.mision)}» lista: elige el arma de recompensa abajo."
            }
            is roidle.nucleo.PasoPiloto.Elegir -> {
                if (avisoNpc != "e:" + paso.escena.id) { avisoNpc = "e:" + paso.escena.id; avisar(AVISO_MISION, "La historia te pregunta algo", (paso.escena.pregunta ?: "Elige una opción") + " — elígelo en Misiones.") }
                "Historia: ${paso.escena.pregunta ?: "elige una opción"} (elígelo abajo)."
            }
            is roidle.nucleo.PasoPiloto.Aceptar -> { una("a:${paso.mision}", 20_000) { s.mision("iniciar", paso.mision) }; "Aceptando «${nombre(paso.mision)}»." }
            is roidle.nucleo.PasoPiloto.Entregar -> { una("e:${paso.mision}", 20_000) { s.mision("finalizar", paso.mision) }; "Entregando «${nombre(paso.mision)}»." }
            is roidle.nucleo.PasoPiloto.Cazar -> {
                val ahi = Registro.mapaActual == paso.mapa
                una("c:${paso.mision}:${paso.objetivo.id}:${paso.mapa}", if (ahi) Long.MAX_VALUE else 90_000) {
                    Registro.objetoBuscado = paso.itemId
                    val estrategia = Registro.luchador()?.let { yo ->
                        roidle.nucleo.MotorDeCaza.rendimiento(paso.mapa, yo, Registro.datos, Registro.catalogo, paso.ignorar.toSet(), Registro.pocion(), Registro.calibracion, paso.itemId, Registro.habilidades(), Registro.spMax())?.estrategia
                    }
                    estrategia?.let { Registro.anotar("Motor: ${it.razon}") }
                    val config = Registro.configPara(Registro.config, paso.ignorar, estrategia)
                    Registro.anotar("Misión «${nombre(paso.mision)}»: ${paso.objetivo.texto} en ${Registro.datos.mapas[paso.mapa]?.nombre ?: paso.mapa}.")
                    s.viajarYCazar(paso.mapa, config)
                }
                "${paso.objetivo.texto} ${paso.objetivo.progreso()} · ${paso.objetivo.mapaNombre ?: paso.mapa}"
            }
            is roidle.nucleo.PasoPiloto.Npc -> {
                if (avisoNpc != paso.mision) { avisoNpc = paso.mision; avisar(AVISO_MISION, "Misión: falta algo dentro del juego", paso.texto) }
                paso.texto
            }
            is roidle.nucleo.PasoPiloto.Esperar -> paso.texto
            roidle.nucleo.PasoPiloto.Listo -> {
                if (pilotoEstabaActivo) avisar(AVISO_MISION, "Misiones terminadas", "El piloto entregó todas las misiones que elegiste. El bot sigue cazando donde está.")
                ""
            }
        }
        pilotoEstabaActivo = p.cola.isNotEmpty()
        Registro.pilotoTexto = texto
        Registro.avisarPantalla()
    }

    private fun textoDeNotificacion(): String {
        val paso = Registro.paso
        if (paso != Paso.CAZANDO) return paso.texto
        return listOfNotNull(Registro.bot?.frase(), Registro.mapaActual.ifBlank { null }, Registro.abatesSesion?.let { "$it abates" }).joinToString(" · ")
    }

    /** [motivo] null = la sesión ya avisó por qué se detuvo. */
    private fun detenerTodo(motivo: String?) {
        val s = sesion
        val h = hilo
        sesion = null
        hilo = null
        casillas?.cerrar(); casillas = null
        h?.execute { detenerAcompanante(motivo ?: "Se detuvo la principal.") } ?: detenerAcompanante(motivo ?: "Se detuvo la principal.")
        if (motivo != null) {
            if (s != null && s.paso != Paso.DETENIDO) {
                h?.execute { s.detener(motivo) } ?: Registro.anotar("Detenida: $motivo")
            } else {
                Registro.motivoDeParada = motivo
                Registro.anotar("Detenida: $motivo")
            }
        }
        Registro.activo = false
        Registro.paso = Paso.DETENIDO
        if (instancia === this) instancia = null
        h?.execute { h.shutdown() }
        candado?.let { if (it.isHeld) it.release() }
        candado = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    /** Ejecuta [accion] en el hilo de la sesión (la sesión nunca se toca desde dos hilos). */
    fun ejecutar(accion: (Sesion) -> Unit) {
        val h = hilo ?: return
        h.execute {
            val s = sesion ?: return@execute
            try { accion(s) } catch (e: Exception) { Registro.anotar("No pude hacer eso: ${e.javaClass.simpleName} · ${e.message}") }
        }
    }

    override fun onDestroy() {
        if (hilo != null) detenerTodo("Android cerró el servicio.")
        super.onDestroy()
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

    private fun avisar(id: Int, titulo: String, texto: String) {
        Registro.anotar("Aviso: $titulo")
        val gestor = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (gestor.getNotificationChannel(CANAL_AVISOS) == null) {
            gestor.createNotificationChannel(NotificationChannel(CANAL_AVISOS, "Avisos de la caza", NotificationManager.IMPORTANCE_HIGH))
        }
        val abrir = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CANAL_AVISOS)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(Notification.BigTextStyle().bigText(texto))
            .setAutoCancel(true)
            .setContentIntent(abrir)
            .build()
        try { gestor.notify(id, n) } catch (e: SecurityException) { Registro.anotar("Sin permiso de notificaciones: «$titulo» no se mostró.") }
    }

    private fun ponerEnPrimerPlano(texto: String) {
        val gestor = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (gestor.getNotificationChannel(CANAL) == null) {
            gestor.createNotificationChannel(NotificationChannel(CANAL, "Caza en curso", NotificationManager.IMPORTANCE_LOW))
        }
        val abrir = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val detener = PendingIntent.getService(
            this, 1, Intent(this, ServicioCaza::class.java).setAction(ACCION_DETENER), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(this, CANAL)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("RO Idle")
            .setContentText(texto)
            .setOngoing(true)
            .setContentIntent(abrir)
            .addAction(Notification.Action.Builder(null, "Detener", detener).build())
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICACION, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICACION, n)
        }
    }

    companion object {
        @Volatile private var instancia: ServicioCaza? = null

        /** Desde la pantalla: una orden a la sesión, si hay una conectada. Devuelve false si no hay. */
        /** Desde la pantalla: ir ya a vender y comprar. */
        fun irDeCompras(): Boolean = orden { s -> instancia?.revisarTienda(s, aMano = true) }

        /** Desde la pantalla: que el piloto revise ya lo que toca hacer. */
        fun pilotear(): Boolean = orden { s -> instancia?.pilotear(s) }

        /** Desde la pantalla: aplicar los cambios del grupo (y conectar o desconectar el acompañante). */
        fun aplicarGrupoYa(): Boolean = orden { _ ->
            instancia?.let { i ->
                val g = Preferencias.grupo(i)
                if (!g.activo || Credenciales.leerAcompanante(i).usuario.isBlank()) i.detenerAcompanante("Grupo apagado.")
                else if (i.sesion2 == null) i.arrancarAcompanante(i.leerConfig(i.red ?: return@let))
                i.aplicarGrupo()
            }
        }

        /** Desde la pantalla: una orden al acompañante (en el hilo de las sesiones). Devuelve false si no está. */
        fun ordenAcompanante(accion: (Sesion) -> Unit): Boolean = orden { _ -> instancia?.sesion2?.let(accion) } && instancia?.sesion2 != null

        /** Desde la pantalla: la build del acompañante (se guarda para su personaje). */
        fun elegirBuildAcompanante(b: roidle.nucleo.Build?): Boolean = orden { _ ->
            instancia?.let { i -> Preferencias.guardarBuild(i, Acompanante.nombre, b?.id); i.sesion2?.seguirBuild(b); Acompanante.build = b }
        }

        /** Desde la pantalla: hacer una acción del autopiloto («Hazlo»). */
        fun hacer(a: Autopiloto.Accion): Boolean = orden { s -> Autopiloto.hacer(a, s) }

        /** Desde la pantalla: recalcular ya. */
        fun recalcularAutopiloto(): Boolean = orden { _ -> instancia?.let { i -> if (Autopiloto.modo == Autopiloto.Modo.APAGADO) Autopiloto.calcular() else i.revisarAutopiloto() } }

        fun orden(accion: (Sesion) -> Unit): Boolean {
            val s = instancia ?: return false
            s.ejecutar(accion)
            return true
        }

        const val ACCION_DETENER = "roidle.app.DETENER"
        private const val CANAL = "caza"
        private const val CANAL_AVISOS = "avisos"
        private const val AVISO_OBJETO = 10
        private const val AVISO_MUERTE = 11
        private const val AVISO_PESO = 12
        private const val AVISO_SIN_OBJETIVO = 13
        private const val AVISO_MISION = 14
        private const val AVISO_AUTOPILOTO = 15
        private const val NOTIFICACION = 1
    }
}
