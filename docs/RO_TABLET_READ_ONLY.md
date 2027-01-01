# RO Tablet: inspección de Chrome en otro Android

Esta etapa permite que el teléfono con RO Idle se empareje con la tablet mediante **Depuración inalámbrica de Android (ADB)** y lea el estado que el juego transmite por la conexión WebSocket de la pestaña de Chrome.

## Preparación

1. Conecta ambos dispositivos a la misma red Wi-Fi.
2. En la tablet activa Opciones de desarrollador y Depuración inalámbrica.
3. Entra en «Vincular dispositivo con código». La pantalla muestra la IP, el puerto de vinculación y el código temporal.
4. En el teléfono abre la pantalla «RO Tablet», introduce esos datos y pulsa «Emparejar».
5. Regresa a la pantalla principal de Depuración inalámbrica en la tablet. Usa el puerto de conexión que aparece allí (es distinto del puerto de vinculación), introdúcelo en RO Tablet y pulsa «Conectar».
6. Deja RO Classic Idle abierto en Chrome. Si la sesión WebSocket del juego ya estaba activa al conectar, recarga la pestaña para que el inspector pueda observar los mensajes desde el inicio.

## Qué hace esta versión

- Se empareja con ADB inalámbrico usando la autorización explícita de Android.
- Localiza la pestaña del juego en Chrome y habilita la observación de eventos de red de DevTools.
- Interpreta los mensajes que el juego envía y muestra personaje, mapa, niveles, HP/SP, zeny, atributos, puntos libres y datos de configuración del bot cuando el servidor los transmite.

## Qué no hace todavía

**Es una fase de solo lectura.** No pulsa controles del juego, no reparte atributos ni habilidades, no cambia mapa y no aplica configuración del bot. Tampoco sustituye ni inicia la sesión del juego. El motor todavía debe recibir esta lectura y, en una fase posterior, enviar instrucciones verificables al dispositivo remoto.

La conexión ADB otorga acceso de depuración al dispositivo emparejado. Empareja únicamente tus propios dispositivos y revoca la autorización desde los ajustes de Depuración inalámbrica cuando ya no la necesites.

> La compilación, el emparejamiento ADB y la lectura en una tablet real deben validarse por separado; añadir el código al repositorio no demuestra que el flujo ya funcione en el dispositivo físico.
