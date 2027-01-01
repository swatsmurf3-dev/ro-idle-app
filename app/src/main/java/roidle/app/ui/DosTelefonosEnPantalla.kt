package roidle.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import roidle.nucleo.CodigoDelGrupo
import roidle.nucleo.ContrasenaDelGrupo
import roidle.nucleo.TusGrupos.OtroTelefono

/*
 * Un grupo en dos teléfonos (v1.385; Angel: «conectar un grupo en 2 teléfonos diferente […] y mi cel no sufra tanto», «poner un código en las dos app para que se
 * sincronicen entre ellas»), en Cuentas y grupos. En el teléfono que lo lleva se enciende en la hoja del grupo y sale su código («Los Pibes#482913»); en el otro se
 * pone en «Unirme con un código». La tarjeta del grupo dice quién lo lleva, las cuentas del otro teléfono, si los dos pilotos van sincronizados y qué falta.
 */

private const val COPIADO = "Copiado el código del grupo: ponlo en el otro teléfono, en «Unirme con un código»."

/** En la tarjeta del grupo: que va en dos teléfonos, quién lo lleva, si van sincronizados, su código (hasta que lo estén) y cómo va. */
@Composable
internal fun FranjaDeDosTelefonos(d: DosTelefonosVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icono("smartphone", c.acento, 18f)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Texto("En dos teléfonos", letra(14f, 600, c.tinta), lineas = 1)
                Texto(if (d.lleva) "Lo lleva este" else "Lo lleva el otro", letra(12.5f, 500, c.tinta3), lineas = 1)
            }
            if (d.juntos) PildoraTexto("Sincronizados", c.verde) else if (d.alla.isNotEmpty()) PildoraTexto("Por turnos", c.ambar)
        }
        if (d.lleva && !d.juntos) CajaDelCodigo(d.codigo, control, nav)
        if (d.notas.isEmpty()) Texto(if (d.lleva) "En el otro teléfono, en Cuentas y grupos, toca «Unirme con un código» y pon este."
            else "Al conectar, las de aquí entran a ese grupo y siguen a su líder.", letra(12.5f, 500, c.tinta3, alto = 1.35f))
        d.notas.forEach { NotaDeDosTelefonos(it, d.juntos) }
        d.plan?.let { PlanRemoto(it) }
    }
}

/** Recomendación que llegó por el enlace; es informativa y no modifica el juego por sí sola. */
@Composable
private fun PlanRemoto(p: PlanRemotoVista) {
    val c = ro
    TarjetaLista {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icono("target", c.acento, 16f)
                Texto("Plan del teléfono principal", letra(13.5f, 700, c.tinta), Modifier.weight(1f), lineas = 1)
                PildoraTexto("Recibido", c.verde)
            }
            Texto("${p.personaje} · ${p.clase} · Nv ${p.nivel}", letra(13f, 600, c.tinta2), lineas = 2)
            Texto("Mapa recomendado: ${p.mapa}", letra(13f, 600, c.tinta), lineas = 2)
            if (p.atributos.isNotEmpty()) Texto("Atributos: " + p.atributos.joinToString(" · ") { "${it.first} ${it.second}" },
                letra(12f, 500, c.tinta3, alto = 1.35f))
            if (p.habilidades.isNotEmpty()) Texto("Habilidades: " + p.habilidades.joinToString(" · ") { "${it.first} ${it.second}" },
                letra(12f, 500, c.tinta3, alto = 1.35f))
            Texto("Solo es una recomendación sincronizada; todavía no aplica cambios en Chrome.", letra(11.5f, 500, c.tinta3, alto = 1.3f))
        }
    }
}

/** Una nota de cómo va el grupo en dos teléfonos: en ámbar si hay algo que arreglar. */
@Composable
internal fun NotaDeDosTelefonos(n: NotaDelGrupo, juntos: Boolean, lineas: Int = Int.MAX_VALUE) {
    val c = ro
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icono(if (n.problema) "triangle-alert" else "wifi", if (n.problema) c.ambar else if (juntos) c.verde else c.tinta3, 14f, Modifier.padding(top = 2.dp))
        Texto(n.texto, letra(12.5f, 500, if (n.problema) c.ambar else c.tinta2, alto = 1.35f), Modifier.weight(1f), lineas = lineas)
    }
}

/** Las cuentas del grupo que juegan en el otro teléfono, debajo de las de este. Las que tienen aquí su ficha ([fichas], v1.386) la abren, para ver cómo van y cambiar lo suyo. */
@Composable
internal fun LasDelOtroTelefono(d: DosTelefonosVista, fichas: List<VistaPersonaje>, nav: EstadoNav) {
    if (d.alla.isEmpty() && fichas.isEmpty()) return
    val c = ro
    Separador()
    Column(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Texto("En el otro teléfono", letra(12.5f, 600, c.tinta2), Modifier.padding(horizontal = 14.dp), lineas = 1)
        fichas.forEach { p ->
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).filaTocable { nav.verPersonaje(p.clave) }.padding(horizontal = 14.dp, vertical = 6.dp)
                .semantics { contentDescription = "Ver la ficha de ${p.nombre}, en el otro teléfono" },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(34.dp).background(c.acento.al(0.14f), redondo(9f)), contentAlignment = Alignment.Center) { Icono(p.icono, c.acento, 17f) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Texto(p.nombre, letra(15f, 600, c.tinta), lineas = 1)
                    Texto(listOfNotNull(p.claseNombre.ifBlank { null }, p.nivelBase?.let { "Nv $it" }, "solo apoyo".takeIf { p.soloApoyo == true }).joinToString(" · "),
                        letra(12.5f, 500, c.tinta3), lineas = 1)
                }
                Icono("chevron-right", c.tinta3, 16f)
            }
        }
        // De las demás solo se sabe quiénes son: entraron al grupo, pero su app todavía no cuenta cómo están.
        val solas = d.alla.filter { x -> fichas.none { it.nombre.trim().equals(x.nombre.trim(), ignoreCase = true) } }
        if (solas.isNotEmpty()) RenglonesDeCuentas(solas, Modifier.padding(horizontal = 14.dp))
    }
}

/** El código, que se copia con un toque. Entero siempre: uno cortado no sirve. */
@Composable
private fun CajaDelCodigo(codigo: String, control: ControlUi, nav: EstadoNav) {
    val c = ro
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).presionable(0.98f) { nav.aviso.mostrar(control.copiarDato(codigo, COPIADO)) }
        .background(c.superficieAlta, redondo(12f)).marco(c.acento.al(0.45f), redondo(12f)).padding(horizontal = 14.dp, vertical = 8.dp)
        .semantics { contentDescription = "Copiar el código del grupo" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Texto(codigo, letra(16f, 700, c.tinta), Modifier.weight(1f), lineas = 3)
        Icono("copy", c.enlace, 15f)
        Texto("Copiar", letra(13.5f, 600, c.enlace), lineas = 1)
    }
}

/**
 * «En dos teléfonos» en la hoja de un grupo: encenderlo, el código para el otro y la contraseña del grupo en el juego (la que quieras, o la que pone la app). En el
 * que se unió, el código con que lo hizo y «Poner otro código». [ocupado]: el grupo que ya va en dos teléfonos (se puede con uno a la vez).
 */
@Composable
internal fun SeccionDosTelefonos(otro: OtroTelefono, nombre: String, contrasena: String, ocupado: String?, control: ControlUi, nav: EstadoNav,
                                 alCambiar: (Boolean) -> Unit, alCambiarContrasena: (String) -> Unit) {
    val c = ro
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Texto("EN DOS TELÉFONOS", rotulo(), lineas = 1)
        if (ocupado != null) {
            Texto("«$ocupado» ya va en dos teléfonos: se puede con un grupo a la vez.", letra(12.5f, 500, c.tinta3, alto = 1.4f))
            return@Column
        }
        TarjetaLista {
            FilaInterruptor("Parte del grupo en otro teléfono", otro != OtroTelefono.NO, alCambiar = alCambiar)
            if (otro != OtroTelefono.NO) {
                Separador()
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val codigo = CodigoDelGrupo.de(nombre, contrasena)
                    Texto(if (otro == OtroTelefono.LLEVA) "Su código, para el otro teléfono" else "Se unió con el código del otro teléfono", letra(12.5f, 600, c.tinta2), lineas = 1)
                    if (codigo != null) CajaDelCodigo(codigo, control, nav)
                    else Texto(if (nombre.isBlank()) "Ponle un nombre al grupo y sale aquí." else "Ponle una contraseña al grupo y sale aquí.", letra(13f, 500, c.ambar, alto = 1.35f))
                    if (otro == OtroTelefono.LLEVA) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icono("key-round", c.tinta3, 15f)
                        Texto("Contraseña", letra(13f, 500, c.tinta3), lineas = 1)
                        Box(Modifier.weight(1f).heightIn(min = 40.dp).background(c.superficieAlta, redondo(10f)).marco(c.bordeFuerte, redondo(10f)).padding(horizontal = 11.dp),
                            contentAlignment = Alignment.CenterStart) {
                            CampoDeTexto(contrasena, "6 números", Modifier.fillMaxWidth().semantics { contentDescription = "Contraseña del grupo" }, letra(14.5f, 600, c.tinta)) { t ->
                                alCambiarContrasena(t.filter { it != CodigoDelGrupo.SEPARADOR && !it.isISOControl() }.take(ContrasenaDelGrupo.MAX))
                            }
                        }
                        BotonSecundario("Otra", Modifier.semantics { contentDescription = "Poner otra contraseña" }, alto = 38f, relleno = PaddingValues(horizontal = 11.dp, vertical = 7.dp),
                            icono = "refresh-cw") { alCambiarContrasena(ContrasenaDelGrupo.nueva()) }
                    }
                    else BotonSecundario("Poner otro código", Modifier.fillMaxWidth(), alto = 42f, icono = "key-round") { nav.grupoAbierto = null; nav.nuevoCon = null; nav.uniendome = true }
                }
            }
        }
        val juntos = "En el mismo wifi, los dos pilotos van sincronizados; si no, se turnan para las misiones, el pase, el equipo y las cartas."
        val mando = "Sincronizados, valen en los dos tus opciones de este teléfono, y aquí ves y configuras a los personajes del otro."
        Texto(when (otro) {
            OtroTelefono.NO -> "Para repartir tus cuentas: unas juegan aquí y otras en otro teléfono, todas en el mismo grupo. Cada teléfono trabaja menos."
            OtroTelefono.LLEVA -> "En el otro teléfono, en Cuentas y grupos, toca «Unirme con un código», pon este y marca las que jueguen ahí. $juntos $mando"
            OtroTelefono.SE_UNE -> "El grupo lo lleva el otro teléfono: aquí se llama y tiene las reglas de allá. $juntos Sincronizados, las opciones de «Lo que hace solo» se cambian allá, " +
                "y desde allá también se configuran los personajes de este."
        }, letra(12f, 500, c.tinta3, alto = 1.4f))
    }
}

/**
 * «Unirme con un código»: el del otro teléfono (escrito o pegado) y las cuentas que juegan en este. Vienen marcadas las del grupo que ya va en dos teléfonos o, sin
 * él, las del primero de tus grupos; las que estaban en ese grupo y no marques no se conectan aquí.
 */
@Composable
internal fun HojaParaUnirse(t: TusGruposVista, control: ControlUi, nav: EstadoNav) {
    val c = ro
    val foco = LocalFocusManager.current
    val este = remember { t.grupos.firstOrNull { it.dosTelefonos != null } ?: t.grupos.firstOrNull { t.deGrupo(it.numero).isNotEmpty() } }
    var codigo by remember { mutableStateOf("") }
    var cuentas by remember {
        mutableStateOf((este?.let { t.deGrupo(it.numero) }?.ifEmpty { null } ?: t.cuentas.filter { it.grupo != TusGruposVista.APAGADA }).map { t.claveEnLaHoja(it) }.toSet())
    }
    val leido = CodigoDelGrupo.leer(codigo)
    val marcadas = t.cuentas.filter { t.claveEnLaHoja(it) in cuentas }
    fun poner(x: String) {
        // Pegado con más texto (de un chat), solo el código.
        val de = CodigoDelGrupo.leer(x).takeIf { '\n' in x }
        codigo = de?.let { CodigoDelGrupo.de(it.nombre, it.contrasena) } ?: x.replace('\n', ' ')
    }
    CuerpoDeHoja {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).background(c.acento.al(0.14f), redondo(12f)), contentAlignment = Alignment.Center) { Icono("smartphone", c.acento, 21f) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Texto("Unirme con un código", letra(18f, 700, c.tinta), lineas = 1)
                Texto("Al grupo que lleva tu otro teléfono", letra(12.5f, 500, c.tinta3), lineas = 1)
            }
            BotonIcono("x", descripcion = "Cerrar") { nav.uniendome = false }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Texto("CÓDIGO DEL GRUPO", rotulo(), lineas = 1)
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).background(c.superficieAlta, redondo(12f)).marco(c.acento.al(0.45f), redondo(12f))
                .padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoDeTexto(codigo, "Los Pibes#482913", Modifier.weight(1f).semantics { contentDescription = "Código del grupo" }, letra(16f, 600, c.tinta)) { poner(it) }
                Row(Modifier.heightIn(min = 44.dp).presionable(0.94f) {
                    control.codigoCopiado()?.let { poner(it) } ?: nav.aviso.mostrar("En lo copiado no hay un código de grupo. Cópialo en el otro teléfono y pásalo a este, o escríbelo.")
                }.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icono("clipboard-paste", c.acento, 16f)
                    Texto("Pegar", letra(13.5f, 600, c.acento), lineas = 1)
                }
            }
            when {
                codigo.isBlank() -> Texto("Lo muestra el otro teléfono en Cuentas y grupos, en la tarjeta del grupo o en «Editar».", letra(12f, 500, c.tinta3, alto = 1.4f))
                leido == null -> Texto("Le falta algo: es el nombre del grupo, un # y su contraseña, como «Los Pibes#482913».", letra(12f, 500, c.ambar, alto = 1.4f))
                else -> Texto("Es el grupo «${leido.nombre}».", letra(12f, 600, c.verde, alto = 1.4f))
            }
            Texto("Con los dos en el mismo wifi, el teléfono que lleva el grupo pone las opciones de los dos y desde ahí se configuran también los personajes de este. " +
                "Tus cuentas y contraseñas no salen de aquí.", letra(12f, 500, c.tinta3, alto = 1.4f))
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Texto("LAS QUE JUEGAN EN ESTE TELÉFONO", rotulo(), Modifier.weight(1f), lineas = 1)
                Texto("${marcadas.size} de ${t.cuentas.size}", letra(12f, 600, c.tinta3, cifras = true), lineas = 1)
            }
            TarjetaLista {
                t.cuentas.forEachIndexed { i, cu ->
                    if (i > 0) Separador()
                    val clave = t.claveEnLaHoja(cu)
                    CasillaDeCuenta(cu, clave in cuentas, dondeEsta(cu, t, null)) { si -> cuentas = if (si) cuentas + clave else cuentas - clave }
                }
            }
            val fuera = este?.let { g -> t.deGrupo(g.numero).filter { t.claveEnLaHoja(it) !in cuentas } }.orEmpty()
            Texto("El juego deja una sola conexión por cuenta: marca aquí solo las que no jueguen en el otro teléfono." +
                (if (fuera.isEmpty()) "" else " ${fuera.joinToString(", ") { it.nombre }} no se ${if (fuera.size == 1) "conecta" else "conectan"} aquí."),
                letra(12f, 500, c.tinta3, alto = 1.4f))
        }
        BotonPrincipal("Unirme al grupo", Modifier.fillMaxWidth(), alto = 50f, tam = 15f, activo = leido != null && marcadas.isNotEmpty()) {
            foco.clearFocus()
            nav.aviso.mostrar(control.unirseConCodigo(codigo, marcadas.map { it.lugar }.toSet()))
            nav.uniendome = false
        }
    }
}
