# Motor de habilidades: primera ampliación integral

Esta revisión separa semántica, elección de habilidades y ejecución (la hace el bot del servidor).

- Reglas por arma, raza/propiedad, jefe y tipo de habilidad.
- Turn Undead: modelo probabilístico clásico con daño de fallo; Magnus: objetivo demonio o propiedad no-muerto. No aplicar una fórmula de DPS directo a minas, control, monedas, dúos o debuffs sin evidencia.
- Recarga separada del retraso tras habilidad; respetar ambas y lanzamiento fijo.
- Planificación de grupo incorpora habilidades simulables de sus atacantes y SP; acompañantes confirmados reciben los buffs estimados del grupo.
- Respeta builds de daño o apoyo elegidas; la elección explícita solo apoyo sigue mandando. Kyrie no exige que exista un tanque.
- Canciones individuales: configuración si el servidor anuncia apoyo, grupo y arma compatible. Se informa beneficio clásico, pero no se suma a HP/ASPD/SP o tiempos sin corroborar estados y fórmula local.
- Se limpian configuraciones obsoletas gestionadas por la app, se mantienen entradas manuales desconocidas. Se compara contenido de la lista general, no solo cantidad.
- Diagnóstico de cada habilidad aprendida y estados que llegaron del servidor. La memoria de mapas y medición de abates anterior siguen siendo aprendizaje agregado, no aprendizaje por lanzamiento.

## Referencias
- https://ratemyserver.net/index.php?page=skill_db&skid=77 (Turn Undead, Pre-Re)
- https://ratemyserver.net/index.php?page=skill_db&skid=79 (Magnus)
- https://ratemyserver.net/index.php?page=skill_db&skid=321 (Bragi)
- https://ratemyserver.net/index.php?page=skill_db&skid=320 (Crepúsculo)
- https://ratemyserver.net/index.php?page=skill_db&skid=330 (Danza Gitana)
- Catálogo y metadata del servidor RO Classic Idle.

## Pendientes que requieren observación real
Efectos y duración de canciones/duetos, cooldown y alcance local, consumibles especiales, número de impactos/objetivos simultáneos, priorización por HP individual, secuencia Lex + golpe, monedas/minas, telemetría de cada lanzamiento/impacto y aprendizaje por habilidad. No se inventan paquetes ni se afirma que una entrada de configuración implique que se lanzó la habilidad. Las proyecciones clásicas deben contrastarse con registros de combate reales.
