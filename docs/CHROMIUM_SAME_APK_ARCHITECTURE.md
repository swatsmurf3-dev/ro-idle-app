# Arquitectura: Chromium integrado en el APK de RO Idle

Estado: decisión de empaquetado confirmada; implementación nativa aún no iniciada.

## Decisión

El usuario eligió distribuir Chromium dentro del mismo APK de RO Idle. No habrá una segunda app de motor ni dependencia del navegador instalado en el teléfono.

## Restricción técnica confirmada

Chromium no publica un AAR Android genérico y estable para que una app Gradle convencional lo consuma como una dependencia. El Android Content Shell oficial es una aplicación de prueba que usa el módulo `//content`; no es una biblioteca lista para producción. El equipo de Chromium también advierte que no hay API estable ni target autocontenido AAR para integrar directamente en una app externa, y que un embedder propio debe escribir su capa de interacción con Chromium y adoptar el sistema de build GN del proyecto.

Referencias:
- https://chromium.googlesource.com/chromium/src/+/main/docs/android_build_instructions.md
- https://groups.google.com/a/chromium.org/g/chromium-dev/c/7oa3OoEt-7w
- https://www.chromium.org/developers/content-module/

## Arquitectura elegida

Producto final:
- Un solo paquete Android: `roidle.app`.
- Chromium y sus bibliotecas nativas empaquetados dentro de ese APK.
- Interfaz, lógica de RO Idle y servicio actual conservados en Kotlin/Android.
- Adaptador propio Kotlin/JNI que comunica la app con el embedder Chromium.
- Sin cambiar la firma, applicationId ni datos de producción durante la fase experimental.

Flujo de compilación propuesto:
1. Checkout fijado de Chromium en un entorno Linux dedicado.
2. Herramientas y dependencias Chromium fijadas por versión/revisión.
3. Embedder propio Android bajo el árbol de Chromium, compilado con GN/Ninja junto con las dependencias internas necesarias.
4. Generar artefactos nativos y Java requeridos por el embedder.
5. Exportar un paquete de integración versionado (bibliotecas .so, recursos, clases Java/Kotlin generadas y metadatos de ABI).
6. Consumir ese paquete desde `:app` mediante una tarea Gradle controlada, o integrar el build de la app dentro del árbol GN si los límites de dependencias lo hacen necesario.
7. Empaquetar un único APK final y comprobar que contiene todos los recursos y bibliotecas requeridos.
8. Ejecutar pruebas en dispositivo real.

**No asumir** que un AAR convencional bastará: la forma final de integración debe probarse con el primer embedder mínimo. La prioridad es mantener una salida reproducible y verificable.

## División de responsabilidades

### RO Idle (Gradle/Kotlin)
- UI y navegación propia de la app.
- Ciclo de vida de Activities.
- Lógica de cuentas, caza y servicio de primer plano.
- Permisos Android y decisiones de abrir enlaces externos.
- Adaptadores de alto nivel para sesiones, eventos y almacenamiento.

### Embedder Chromium (GN/C++/Java)
- Inicialización del runtime Chromium.
- Creación y destrucción de BrowserContext y WebContents.
- Superficie de renderizado Android.
- Navegación, historial y eventos del renderer.
- Integración de teclado, foco, selección, accesibilidad y ciclo de vida.
- Descargas, permisos y almacenamiento, con políticas explícitas.
- Puentes JavaScript limitados a orígenes permitidos.

No se copiarán las APIs de Android WebView como si fueran intercambiables. Las cuatro Activities deberán migrarse a la nueva interfaz propia.

## Alcance inicial del POC

Solo arm64-v8a inicialmente, sujeto a confirmar el ABI real del dispositivo objetivo.

El POC no tendrá acceso al servicio de caza ni a datos de cuentas. Será una Activity experimental que abrirá una página HTTPS de prueba y mostrará:
- versión/revisión del motor que se compiló;
- ABI y bibliotecas cargadas;
- navegación e historial básicos;
- ejecución JavaScript normal;
- errores de carga y estado del renderer;
- cierre limpio de la sesión.

Pruebas de seguridad mínimas:
- HTTPS y errores de certificado sin aceptar certificados inválidos.
- Bloqueo de esquemas y navegación no permitidos según política.
- Sin acceso indiscriminado a archivos locales.
- Sin interfaces JavaScript genéricas expuestas a cualquier origen.
- Cookies y almacenamiento aislados por perfil/contexto.
- Permisos solicitados solo cuando una función los necesita.

## Condiciones de aceptación antes de integrar en pantallas reales

1. Checkout y compilación reproducibles desde una revisión fijada.
2. APK único de RO Idle instalable, con el motor dentro y sin requerir otro APK.
3. Página HTTPS de prueba renderizada en dispositivo físico.
4. Inicio/cierre repetido sin fugas evidentes ni crashes.
5. Renderer caído o terminado: la Activity experimental se recupera o se cierra sin tumbar el servicio de RO Idle.
6. Medición real del tamaño del APK y uso de RAM.
7. Licencias y avisos de Chromium y dependencias incluidos.
8. Proceso definido para actualizaciones de seguridad del motor.

## Orden de migración tras aprobar el POC

1. CrearCuentaActivity.
2. MotorWikiActivity.
3. JuegoActivity.
4. EnVivoActivity (última: su script document-start y mensajería con origen limitado requieren una API equivalente propia).

La WebView actual permanecerá disponible como fallback experimental hasta que cada pantalla pase sus pruebas. No se eliminará el helper común ni se alterará la configuración de producción antes de completar la migración.

## Infraestructura y límites prácticos

- El checkout y build completo de Chromium no es razonable en Termux ni en un teléfono Android corriente. Se necesita Linux x86-64 con almacenamiento amplio, RAM suficiente y capacidad de compilación nativa; puede ser una estación de trabajo o runner dedicado.
- La CI actual de RO Idle no debe compilar todo Chromium en cada build normal. Se propone pipeline separado que construya el motor al cambiar la revisión/configuración y publique artefactos inmutables con hash, ABI y revisión de Chromium.
- Cada actualización de Chromium debe reconstruir y probar el motor. No se puede dejar congelado indefinidamente por el coste de compilación.
- El APK aumentará significativamente de tamaño; no se fija una estimación hasta generar el primer artefacto real.

## No hacer

- No modificar `main`.
- No sustituir Android System WebView antes de aprobar el POC.
- No alterar firma, applicationId ni migrar datos.
- No falsear User-Agent, huellas o identidad de navegador.
- No implementar evasión de anti-bot ni de controles del sitio/juego.
