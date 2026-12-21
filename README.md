# RO Idle App

App Android que mantiene conectado un personaje de RO Classic Idle con la pantalla apagada, para que
el bot del juego (que corre en el servidor) siga cazando. Qué hace y hacia dónde va:
[`ESPECIFICACION.md`](ESPECIFICACION.md).

> Los Términos de Uso del juego prohíben herramientas que automaticen más allá de lo que el juego
> ofrece. La cuenta se puede perder: usa una cuenta de prueba.

## Versión 1 (solo lectura)

1. Instala el APK de [Releases](../../releases) (cada push a `main` publica uno).
2. Escribe usuario, contraseña y personaje (nombre o ranura; vacío = el primero) y toca **Conectar**.
3. Acepta las notificaciones y que la app quede fuera del ahorro de batería.
4. La bitácora dice paso a paso dónde va. Al llegar al mapa pide la config del bot y el catálogo de
   mapas y los muestra tal como llegan. **No cambia nada.**
5. Si algo falla, **Copiar todo** y pégalo en el chat.

## Estructura

| Carpeta | Qué |
|---|---|
| `nucleo/` | Protocolo y sesión en Kotlin puro, con pruebas: `gradle -p nucleo test` |
| `caza/` | Lo que conecta y juega las cuentas, sin Android (para el celular y el servidor): la conexión, la caza, el autopiloto, el registro, lo guardado y tus cuentas (v1.310). `gradle -p caza test` |
| `servidor/` | El programa del servidor (v1.311): la misma caza, sin pantalla, en una máquina gratis de Oracle Cloud (v1.314; antes, Google Cloud). Un solo archivo, `roidle-servidor.jar` (en cada Release, junto al APK): `java -jar roidle-servidor.jar ayuda`. Sus pruebas cazan con 4 cuentas contra un juego de mentira y miden lo que ocupa (v1.312). Se instala como servicio del sistema, con la orden `roidle` (v1.313): los pasos, en [`SERVIDOR.md`](SERVIDOR.md), para Oracle Cloud (v1.314). `gradle -p servidor test` |
| `app/` | La app Android: la pantalla y el servicio en primer plano, que corre la caza en el celular |
| `herramientas/generar-tamanos.py` | Regenera la tabla de tamaños de paquetes desde el cliente del juego |
| `herramientas/con-context.py` | Escribe las funciones de lo guardado con el `Context` de Android, para la pantalla (v1.308) |
| `.github/workflows/build-apk.yml` | Pruebas + APK + Release con cada push a `main` |

Compilar aquí: Java 17 y el SDK de Android (`sdk.dir` en `local.properties`), luego
`gradle :app:assembleDebug`.
