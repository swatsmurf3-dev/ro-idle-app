# RO Idle App

App Android que mantiene conectado un personaje de RO Classic Idle con la pantalla apagada, para que
el bot del juego (que corre en el servidor) siga cazando. Qué hace y hacia dónde va:
[`ESPECIFICACION.md`](ESPECIFICACION.md).

> Los Términos de Uso del juego prohíben herramientas que automaticen más allá de lo que el juego
> ofrece. La cuenta se puede perder: usa una cuenta de prueba.

## Primeros pasos

1. Instala el APK de [Releases](../../releases) (cada push a `main` publica uno).
2. Escribe usuario, contraseña y personaje (nombre o ranura; vacío = el primero) y toca **Conectar**.
3. Acepta las notificaciones y que la app quede fuera del ahorro de batería.
4. En **BOT → Autopiloto**, elige **Me pregunta** para revisar cada sugerencia y aplicarla con **Hazlo**, o **Automático** para que ajuste la caza. Puedes priorizar EXP, zeny o equilibrio al elegir mapa. La bitácora muestra las decisiones del bot.
5. Si algo falla, **Copiar todo** y pégalo en el chat.

## Estructura

| Carpeta | Qué |
|---|---|
| `nucleo/` | Protocolo y sesión en Kotlin puro, con pruebas: `gradle -p nucleo test` |
| `app/` | La app Android: pantalla, servicio en primer plano, WebSocket |
| `herramientas/generar-tamanos.py` | Regenera la tabla de tamaños de paquetes desde el cliente del juego |
| `.github/workflows/build-apk.yml` | Pruebas + APK + Release con cada push a `main` |

Compilar aquí: Java 17 y el SDK de Android (`sdk.dir` en `local.properties`), luego
`gradle :app:assembleDebug`.
