# Motor adaptativo: conocimiento, observación y asesoría

## Fuente
Se inspeccionaron README, tools/build_db.py, tools/prereq.js, app/calc.js y el volcado de código de Ragnarokwiki (1717e603ac8c58ef2776cee52883e1097fb0fb10). El DB completo no fue legible por el conector por tamaño. La compilación descarga únicamente el archivo de datos de la revisión fijada y lo parsea como JSON (no evalúa JavaScript). Importa ID, nombre, código, máximo, sello de combate y requisitos resolubles por árbol. Si falla la descarga o importación, el APK sigue usando su catálogo local; no se afirma que estén importadas 548 fichas hasta ver el registro de CI. Los requisitos no resueltos conservan texto original. El sello es histórico, no autoridad sobre el servidor actual.

## Integración
- Diagnóstico de habilidades añade sello de wiki; las acciones siguen usando habilidades aprendidas y metadata del servidor.
- Telemetría independiente por cuenta: abates confirmados, muertes, variaciones netas de HP/SP y tiempo observado de estados. Identificadores desconocidos no tienen fórmula inventada. Ventanas se invalidan al cambiar mapa, configuración, equipo, nivel o habilidades.
- La calibración de caza en solitario no mezcla configuraciones diferentes. Sigue sin aprender de un grupo como si fuera una sola cuenta. El cálculo de mapas en grupo ahora también recibe ataques aprendidos y SP, además de la ruta anterior.
- Asesor de builds ordena por inversión de puntos irreversible y requisitos ausentes; informa afinidad, no DPS medido, y nunca reasigna ni reinicia puntos automáticamente.

## Aún no confirmado
Los paquetes disponibles muestran estados, abates y parámetros; no identifican necesariamente quién lanzó qué habilidad ni qué impacto produjo. No se atribuyen subidas de HP a Curar, bajadas de SP a un lanzamiento, ni se suman porcentajes clásicos de canciones al personaje sin confirmación. Faltan telemetría individual de lanzamientos, coordinación real de dúos, simulación espacial de área y aprendizaje persistente por habilidad. Para verificar, comparar ventanas del mismo personaje/mapa/configuración y contrastar con el juego. Los datos se obtienen de una fuente pública; no se tocan credenciales ni se agregan paquetes de ataque.
