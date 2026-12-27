package roidle.app

import android.content.Context
import roidle.nucleo.Cuenta

// Tus cuentas con el Context de Android (v1.308, fase 11.1 del plan): [Credenciales] usa [roidle.caza.Almacenes.secreto], que en el
// celular son las preferencias cifradas de siempre ([CuentasCifradas]). Estas son las mismas funciones con el Context, para que la
// pantalla y el servicio las sigan llamando igual que antes. Las escribe herramientas/con-context.py: una por cada una, con los mismos
// nombres.

fun Credenciales.cifradas(contexto: Context) = cifradas(contexto.almacenes)
fun Credenciales.leer(contexto: Context) = leer(contexto.almacenes)
fun Credenciales.guardar(contexto: Context, cuenta: Cuenta) = guardar(contexto.almacenes, cuenta)
fun Credenciales.cuenta(contexto: Context, lugar: Int) = cuenta(contexto.almacenes, lugar)
fun Credenciales.guardarCuenta(contexto: Context, lugar: Int, cuenta: Cuenta) = guardarCuenta(contexto.almacenes, lugar, cuenta)
fun Credenciales.usuariosEnLaApp(contexto: Context) = usuariosEnLaApp(contexto.almacenes)
fun Credenciales.lugaresGuardados(contexto: Context) = lugaresGuardados(contexto.almacenes)
fun Credenciales.intercambiar(contexto: Context, a: Int, b: Int) = intercambiar(contexto.almacenes, a, b)
fun Credenciales.soloApoyoDelLugar(contexto: Context, lugar: Int) = soloApoyoDelLugar(contexto.almacenes, lugar)
fun Credenciales.guardarSoloApoyoDelLugar(contexto: Context, lugar: Int, valor: Boolean) = guardarSoloApoyoDelLugar(contexto.almacenes, lugar, valor)
fun Credenciales.mapaFijadoDelLugar(contexto: Context, lugar: Int) = mapaFijadoDelLugar(contexto.almacenes, lugar)
fun Credenciales.guardarMapaFijadoDelLugar(contexto: Context, lugar: Int, mapa: String?) = guardarMapaFijadoDelLugar(contexto.almacenes, lugar, mapa)
fun Credenciales.borrarCuenta(contexto: Context, lugar: Int) = borrarCuenta(contexto.almacenes, lugar)
fun Credenciales.personajesVistos(contexto: Context) = personajesVistos(contexto.almacenes)
fun Credenciales.anotarPersonajes(contexto: Context, cambio: (roidle.nucleo.PersonajesVistos) -> roidle.nucleo.PersonajesVistos) = anotarPersonajes(contexto.almacenes, cambio)
fun Credenciales.quienEs(contexto: Context, cuenta: Cuenta) = quienEs(contexto.almacenes, cuenta)
fun Credenciales.leerAcompanante(contexto: Context, ranura: Int = 0) = leerAcompanante(contexto.almacenes, ranura)
fun Credenciales.guardarAcompanante(contexto: Context, ranura: Int, cuenta: Cuenta) = guardarAcompanante(contexto.almacenes, ranura, cuenta)
fun Credenciales.soloApoyo(contexto: Context, ranura: Int) = soloApoyo(contexto.almacenes, ranura)
fun Credenciales.guardarSoloApoyo(contexto: Context, ranura: Int, valor: Boolean) = guardarSoloApoyo(contexto.almacenes, ranura, valor)
fun Credenciales.porSuCuenta(contexto: Context, ranura: Int) = porSuCuenta(contexto.almacenes, ranura)
fun Credenciales.guardarPorSuCuenta(contexto: Context, ranura: Int, valor: Boolean) = guardarPorSuCuenta(contexto.almacenes, ranura, valor)
fun Credenciales.mapaFijado(contexto: Context, ranura: Int) = mapaFijado(contexto.almacenes, ranura)
fun Credenciales.guardarMapaFijado(contexto: Context, ranura: Int, mapa: String?) = guardarMapaFijado(contexto.almacenes, ranura, mapa)
fun Credenciales.acompanantes(contexto: Context) = acompanantes(contexto.almacenes)
fun Credenciales.guardadas(contexto: Context) = guardadas(contexto.almacenes)
fun Credenciales.apartar(contexto: Context, cuenta: Cuenta, soloApoyo: Boolean = false) = apartar(contexto.almacenes, cuenta, soloApoyo)
fun Credenciales.quitarDeGuardadas(contexto: Context, usuario: String) = quitarDeGuardadas(contexto.almacenes, usuario)
fun Credenciales.cuentasNuevas(contexto: Context) = cuentasNuevas(contexto.almacenes)
fun Credenciales.guardarCuentasNuevas(contexto: Context, lista: List<roidle.nucleo.CuentaNueva>) = guardarCuentasNuevas(contexto.almacenes, lista)
fun Credenciales.cambiarCuentaNueva(contexto: Context, c: roidle.nucleo.CuentaNueva) = cambiarCuentaNueva(contexto.almacenes, c)
fun Credenciales.cuentaNuevaActual(contexto: Context) = cuentaNuevaActual(contexto.almacenes)
fun Credenciales.guardarCuentaNuevaActual(contexto: Context, id: Long) = guardarCuentaNuevaActual(contexto.almacenes, id)
fun Credenciales.correoPropio(contexto: Context) = correoPropio(contexto.almacenes)
fun Credenciales.guardarCorreoPropio(contexto: Context, correo: String) = guardarCorreoPropio(contexto.almacenes, correo)
fun Credenciales.llaveGitHub(contexto: Context) = llaveGitHub(contexto.almacenes)
fun Credenciales.guardarLlaveGitHub(contexto: Context, llave: String) = guardarLlaveGitHub(contexto.almacenes, llave)
fun Credenciales.perfiles(contexto: Context) = perfiles(contexto.almacenes)
fun Credenciales.perfilActivo(contexto: Context) = perfilActivo(contexto.almacenes)
fun Credenciales.equipoActual(contexto: Context, nombre: String = "") = equipoActual(contexto.almacenes, nombre)
fun Credenciales.guardarPerfil(contexto: Context, nombre: String) = guardarPerfil(contexto.almacenes, nombre)
fun Credenciales.cargarPerfil(contexto: Context, perfil: roidle.nucleo.Perfiles.Perfil) = cargarPerfil(contexto.almacenes, perfil)
fun Credenciales.borrarPerfil(contexto: Context, nombre: String) = borrarPerfil(contexto.almacenes, nombre)
