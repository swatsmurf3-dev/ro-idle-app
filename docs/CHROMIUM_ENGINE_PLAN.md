# Plan de integración de Chromium propio

Estado: fase de viabilidad; no sustituye todavía ninguna WebView de producción.

## Objetivo

Evaluar un motor Chromium compilado y mantenido por RO Idle, integrado en el mismo APK mediante una capa Android/JNI. La integración debe conservar las funciones legítimas de navegación y las funciones propias de la app, sin falsear identidad del navegador ni intentar eludir controles de seguridad de sitios o juegos.

## Auditoría del estado actual

- Android application module: `:app`.
- Android Gradle Plugin 8.5.2; Kotlin 2.0.21; Java 17; Gradle 8.9 en CI.
- `compileSdk = 34`, `targetSdk = 34`, `minSdk = 26`.
- No existe actualmente módulo Chromium, código JNI/C++, configuración GN/Ninja ni toolchain Android NDK fijada.
- Cuatro pantallas usan Android System WebView: `JuegoActivity`, `CrearCuentaActivity`, `MotorWikiActivity` y `EnVivoActivity`.
- `EnVivoActivity` depende de AndroidX WebKit para ejecutar un script al inicio del documento y establecer un canal de mensajes restringido por origen. No es una migración mecánica.
- `MotorDePaginas` administra fallos del proceso de renderizado de WebView; el motor propio requerirá un modelo equivalente de ciclo de vida, fallos y recuperación.
- La app mantiene un servicio de primer plano y lógica de juego separada. El fallo del motor visual no debe detener ese servicio ni la lógica de cuentas.
- La CI actual compila y prueba el proyecto Android, pero no construye Chromium desde sus fuentes.

## Decisión técnica preliminar

La ruta que corresponde a «Chromium propio» es un embedder Android basado en Chromium Content, con integración nativa C++/JNI. Android WebView ya usa Chromium, pero el proveedor del motor y sus actualizaciones son gestionados por Android; cambiar el User-Agent no convierte WebView en un navegador independiente.

No se debe tratar Content Shell como una biblioteca de producción ni asumir que existe un AAR oficial, pequeño y listo para integrar. El código fuente Chromium, su toolchain y su proceso de actualización deben quedar fijados y reproducibles.

## Fase 0 — prueba de viabilidad (bloqueante)

Antes de tocar las pantallas existentes:

1. Elegir una revisión estable de Chromium y registrar su hash exacto.
2. Fijar versión de depot_tools, GN, Ninja, Android NDK y SDK compatibles con esa revisión.
3. Confirmar los ABI que se van a distribuir. Primera prueba recomendada: arm64-v8a; no declarar soporte para otros ABI hasta compilar y probarlos.
4. Construir un embedder mínimo fuera del flujo Android principal y empaquetar una biblioteca nativa de prueba.
5. Crear una Activity experimental aislada que pueda:
   - crear y destruir una sesión;
   - abrir una URL HTTPS de prueba;
   - ejecutar JavaScript normal;
   - renderizar contenido y navegar atrás/adelante;
   - informar errores y cierre del proceso;
   - liberar memoria al cerrar.
6. Verificar teclado, selección/copia, cookies, almacenamiento, descargas y permisos antes de considerar el piloto.
7. Medir tamaño final del APK, RAM, CPU, batería y tiempo de arranque en un dispositivo real.

**Criterio de salida:** build reproducible y prueba funcional en dispositivo real, sin modificar las cuatro Activities actuales. Si no se consigue, detener la migración y revisar viabilidad/coste.

## Fase 1 — módulo aislado

Crear `:chromium-engine` como módulo Android con una API Kotlin pequeña. La implementación nativa quedaría separada y versionada:

- `ChromiumEngine`: inicialización única y comprobación de compatibilidad.
- `ChromiumSession`: ciclo de vida de una instancia de navegador.
- `ChromiumView`: superficie de renderizado Android.
- `ChromiumNavigation`: carga, historial, recarga y navegación.
- `ChromiumStorage`: cookies y datos web con política explícita.
- `ChromiumEvents`: navegación, errores, permisos y terminación del renderer.

No exponer puentes JavaScript genéricos. Cualquier puente debe limitarse a orígenes exactos, métodos concretos y datos validados.

## Fase 2 — piloto sin riesgo para producción

Añadir una pantalla experimental no enlazada por defecto en el menú normal. Mantenerla separada de la caza y del servicio. Añadir pruebas de ciclo de vida, rotación, segundo plano, falta de memoria y cierre inesperado.

## Fase 3 — migración gradual

Orden propuesto:

1. `CrearCuentaActivity`: flujo web relativamente acotado.
2. `MotorWikiActivity`: revisar carga e interceptación de recursos.
3. `JuegoActivity`: comprobar sesiones, cookies y compatibilidad de navegación.
4. `EnVivoActivity`: último, porque requiere reemplazar cuidadosamente document-start script y mensajería por origen.

Cada pantalla debe tener pruebas de regresión y posibilidad de volver a WebView hasta que el nuevo motor sea estable.

## Fase 4 — mantenimiento y distribución

- Actualizaciones de Chromium con calendario de seguridad y revisión de CVE.
- Builds reproducibles por ABI y validación de bibliotecas nativas.
- CI separada para el motor pesado; no descargar ni compilar todo Chromium en cada build normal de la app.
- Verificar licencias y avisos de terceros.
- Publicar primero una versión experimental separada de la versión estable.
- Documentar el proceso de rollback y migración de cookies/datos.

## Riesgos y bloqueos

| Riesgo | Consecuencia | Control |
|---|---|---|
| Chromium es muy grande y complejo | Compilaciones largas y consumo alto de almacenamiento | Pipeline dedicado y revisión de viabilidad |
| Binarios nativos por ABI | APK/AAB más pesado | Definir ABI y medir antes de migrar |
| Parches de seguridad frecuentes | Motor vulnerable si se abandona | Política de actualización obligatoria |
| Renderer y proceso de app | Un fallo puede afectar a la interfaz | Aislamiento, recuperación y pruebas |
| Cookies y almacenamiento | Cierre de sesión o pérdida de datos | Política de migración y pruebas |
| APIs WebKit exclusivas | «En vivo» puede dejar de funcionar | Diseñar API equivalente antes de migrar |
| Firma de la app | Riesgo de impedir actualizaciones instaladas | No tocar configuración de firma durante esta fase |

## Fuera de alcance

- No se modificará el User-Agent para fingir que el motor es otro navegador.
- No se implementarán técnicas para ocultar automatización ni eludir anti-bot, autenticación, límites o controles del sitio.
- No se reemplazará la WebView estable hasta superar los criterios de aceptación.
- No se cambiará la firma de la aplicación ni se publicará una versión de producción desde esta rama.

## Siguiente paso técnico

Preparar el entorno de compilación de Chromium y validar el primer embedder Android mínimo. La elección de ABI y el dispositivo real de prueba deben confirmarse antes de fijar los argumentos GN definitivos.
