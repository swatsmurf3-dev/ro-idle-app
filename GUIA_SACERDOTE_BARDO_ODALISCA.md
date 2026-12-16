# Guías de Sacerdote, Bardo y Odalisca

14 especializaciones independientes, no diseñadas para un único personaje principal. Se conservan los cinco identificadores de preferencias anteriores. El catálogo total contiene 52 builds (incluyendo las 8 de Pistolero).

## Referencias verificadas
- RO Classic Idle: https://roclassicidle.com.br/ — contexto de clases, grupo y canciones conjuntas.
- Sacerdote, pre-renovación y requisitos: https://ratemyserver.net/index.php?jid=8&page=skill_db ; https://ratemyserver.net/skill_sim.php?jid=8
- Guía de exorcistas: https://write.ratemyserver.net/ragnoark-online-character-guides/requiem-aeternam/
- Bardo: https://ratemyserver.net/index.php?jid=19&page=skill_db ; https://ratemyserver.net/skill_sim.php?jid=19
- Odalisca: https://ratemyserver.net/index.php?jid=20&page=skill_db ; https://ratemyserver.net/skill_sim.php?jid=20
- Catálogo propio juego.json: equipo, niveles de acceso de mapas, monstruos y presupuesto de atributos.

## Objetivos base al nivel 99
| Build | STR | AGI | VIT | INT | DEX | LUK | Puntos clase 1 | Puntos clase 2 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| sacerdote-suporte | 1 | 1 | 80 | 99 | 40 | 1 | 49 | 49 |
| sacerdote-tu | 1 | 1 | 50 | 90 | 65 | 40 | 49 | 49 |
| sacerdote-magnus | 1 | 1 | 25 | 99 | 90 | 1 | 49 | 49 |
| sacerdote-batalha | 80 | 75 | 36 | 20 | 61 | 1 | 49 | 49 |
| sacerdote-critico | 75 | 75 | 25 | 15 | 35 | 60 | 49 | 49 |
| sacerdote-fastcast | 1 | 1 | 50 | 85 | 90 | 1 | 49 | 49 |
| bardo-bragi | 1 | 1 | 60 | 85 | 90 | 1 | 49 | 49 |
| bardo-aspd | 1 | 90 | 10 | 40 | 91 | 1 | 49 | 49 |
| bardo-suporte | 1 | 80 | 35 | 30 | 90 | 1 | 49 | 49 |
| bardo-defensivo | 1 | 30 | 80 | 60 | 70 | 1 | 49 | 49 |
| odalisca-sp | 1 | 1 | 60 | 99 | 60 | 1 | 49 | 49 |
| odalisca-battle | 1 | 85 | 1 | 40 | 99 | 1 | 49 | 49 |
| odalisca-suporte | 1 | 50 | 35 | 70 | 90 | 1 | 49 | 49 |
| odalisca-control | 1 | 40 | 80 | 65 | 60 | 1 | 49 | 49 |

La pareja del Ensemble (`bardo-ensemble` y `odalisca-ensemble`) se quitó en la v1.263: la reemplaza la de Tambor Ensordecedor
(`bardo-tambor` y `odalisca-tambor`, en `herramientas/builds-calculadas/salida/tambor.json`), y quien la seguía pasa a esa.

Las fases se generan dentro del presupuesto de cada nivel (25/39/55/70/85/99). Los presupuestos se separan por clase, sin contar las habilidades de Aprendiz. Se conserva el orden por etapas para desbloquear los ataques o buffs prioritarios. Los nombres del catálogo se conservan cuando existen. Los mapas son candidatos del catálogo, no resultados de EXP/h: filtrar por nivel, monstruos válidos, elemento, riesgo, equipo y recursos. Los mapas de muertos vivientes son especialmente importantes para Turn Undead; Esfinge 4 no se recomienda como mapa de Anubis porque el catálogo no lo lista allí.

## Límites y medición
- Las guías clásicas son referencias, no afirmaciones de que el servidor reproduzca todas sus fórmulas. Las estadísticas finales son propuestas factibles, no óptimos medidos.
- No se reinician atributos ni habilidades ya invertidos. El servidor decide qué habilidades existen y acepta.
- No se cambian las reglas automáticas de canciones/duetos, soporte, control, Gemas Azules, Resurrección ni Lex Aeterna sin verificar su comportamiento. Aprender una habilidad no significa activarla automáticamente.
- Para comparar builds: EXP base/job por hora, abates, muertes, SP, consumibles y zeny neto; mismo mapa y equipo comparable. Para apoyo: medir uptime real y supervivencia del grupo.
- No se añaden transclases en esta revisión: requieren árboles y reglas propias.
