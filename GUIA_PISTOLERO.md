# Pistolero — catálogo ampliado

> Al día (v1.385): esta guía es la primera versión del catálogo y su tabla ya no es la de la app. Los atributos, las habilidades y el equipo de hoy se ven en Ajustes › Guía de builds
> y están en `juego.json`. Desde la v1.385 las dos builds de rifle no llevan Desperado, Acción en Cadena, Secuencia Frenética ni Metralleta en Frenesí (no salen con rifle): 47 puntos de habilidad.
> La recomendada es `justiceiro-rifle-crit`, «Rifle AGI/DES» (AGI 95, VIT 23 y DES 99 al nivel 99; el crítico se probó y pierde).

Ocho guías de desarrollo para RO Classic Idle: revólver híbrido, autoataque AGI/DEX, Desperado, rifle Tracking, rifle crítico, Gatling, escopeta y lanzagranadas. Se conservan los identificadores existentes. Los objetivos por fase se calculan dentro del presupuesto del catálogo local, y los niveles de habilidades no superan 69 puntos de job (sin contar Aprendiz).

## Fuentes y límites

- Catálogo local `juego.json` (armas, niveles, disponibilidad, precios, munición y puntos): autoridad para las recomendaciones de equipo.
- [RO Classic Idle](https://roclassicidle.com.br/): notas oficiales; el bot reserva monedas para Aumentar Precisión antes de Ataque Triple. No extrapolar ajustes de otros servidores.
- [iRO Wiki Classic — Gunslinger](https://irowiki.org/classic/Gunslinger): arquetipos clásicos y límites de cada estilo.
- [RateMyServer — Gunslinger](https://ratemyserver.net/index.php?jid=24&page=skill_db): contraste de arma, habilidad y requisitos pre-renovación.
- [Gravity — guía de habilidades](https://renewal.playragnarok.com/gameguide/classes_skill.aspx?c=36): prerrequisitos clásicos, costes y restricciones; algunas versiones difieren, por eso la progresión incluye dependencias conservadoras.
- [bROWiki archivo](https://arquivo.browiki.org/wiki/Justiceiros): comparación de estilos y desventajas.

Los atributos son propuestas originales factibles, no un óptimo medido. No se restablecen puntos. El árbol que entrega el juego, los puntos libres y los rechazos del servidor siguen mandando. La estimación de Reacción en Cadena se limita al revólver y no multiplica habilidades. No se inventa número de blancos/impactos de Desperado ni bonificaciones de crítico. Las monedas, minas, ASPD de Gatling y efectos específicos de cartas requieren validación dentro del servidor. Resistência Final no se configura de forma automática por el riesgo de inmovilización. Las builds de lanzagranadas y rifle crítico son experimentales; no se promete rendimiento superior.

## Presupuesto final

| Build | STR | AGI | VIT | INT | DEX | LUK | Puntos job |
|---|---:|---:|---:|---:|---:|---:|---:|
| justiceiro-pistola | 1 | 65 | 40 | 40 | 99 | 10 | 69 |
| justiceiro-autoataque | 1 | 99 | 1 | 9 | 99 | 1 | 63 |
| justiceiro-desperado | 1 | 10 | 75 | 60 | 90 | 1 | 59 |
| justiceiro-rifle | 1 | 45 | 45 | 45 | 99 | 10 | 64 |
| justiceiro-rifle-crit | 1 | 80 | 25 | 15 | 90 | 40 | 59 |
| justiceiro-gatling | 1 | 90 | 30 | 25 | 90 | 1 | 68 |
| justiceiro-escopeta | 1 | 10 | 70 | 60 | 95 | 1 | 68 |
| justiceiro-granadas | 10 | 50 | 40 | 40 | 90 | 10 | 66 |

## Prueba de campo

Compara sesiones del mismo mapa, equipo, canal, rol y acompañantes: abates/h, EXP base/job, SP, munición, pociones, muertes y zeny neto. No uses estimaciones como resultados reales. El catálogo ampliado no cambia de arma ni de build sin una selección del usuario.
