# Diseñar builds calculadas para RO Classic Idle

Carpeta: `/tmp/claude-0/-home-user/4b3ed1f0-12ea-53a4-8096-a1f2d07fa817/scratchpad/builds` (llamada aquí `BUILDS/`).
Trabaja solo dentro de `BUILDS/` (tus scripts y tu salida). No toques el repositorio de la app: la integración la hace quien te encargó esto.

## El juego y la app

RO Classic Idle es un Ragnarok clásico (pre-renovación, con ajustes propios de balance) donde el personaje caza solo durante horas con el bot del servidor. La app «RO Idle» decide por el jugador:
- reparte los puntos de atributo hacia las metas de la **fase** de su nivel (nunca baja nada: lo gastado no se devuelve);
- aprende habilidades en el **orden** de la build (primero las «etapas» parciales, luego la lista);
- compra y se pone el **equipo de la build** por fase y ranura (compra solo en tiendas del mapa `prontera`, la plaza; lo demás lo usa si lo tiene o queda como objetivo);
- elige mapas por su cuenta (no hace falta ruta).

Por eso una buena build aquí: mata rápido **durante horas** (SP sostenible, sin depender de comprar mil pociones), no muere (HP/VIT/FLEE suficientes para los monstruos de su nivel) y se puede seguir con lo que se consigue (tienda de Prontera al principio, drops alcanzables después).

Modelo de calidad: la build de rifle del Pistolero (`ejemplo-rifle.json`): fases que caben exactas en los puntos de cada nivel, orden de habilidades pensado (el ataque principal antes que las pasivas), arma por fase y textos con los números del motor (daño por disparo, por qué tanta INT, qué cambia en cada fase). Tú haces lo mismo para tu clase, y además el equipo completo por ranura.

## Herramientas (todas probadas)

`BUILDS/base.mjs` — importa con la ruta absoluta:
```js
import * as B from '/tmp/claude-0/-home-user/4b3ed1f0-12ea-53a4-8096-a1f2d07fa817/scratchpad/builds/base.mjs';
```
- Datos: `B.D` (tablas del motor), `B.ITEM` (ítems del motor por id), `B.WIKI` (ítems de la wiki oficial: `nome, slotChave, duasMaos, encaixes, nivelMin, classesChave, bonus, fontes{lojas,drops,missoes,caixas}`, en cartas `encaixaEmChaves`), `B.CLASES`, `B.SKILLS` (por código), `B.SKILL_ID` (código → id numérico) y `B.SKILL_COD`, `B.MONS`, `B.MAPAS` (por id de mapa: `rotulo, nivelQueAbre, monstros`), `B.OFICIALES` (las 27 builds oficiales del juego, con skills, equipo, cartas, rutas y consejos: buen punto de partida, pero **mejóralas calculando**), `B.DE_LA_APP` (las builds que tiene la app hoy).
- Puntos: `B.puntos(n)` (puntos de atributo al nivel base n), `B.costo(atr)`, `B.cabe(atr, n)`, `B.sobran(atr, n)`, `B.porPrioridad(n, [[atr, hasta], …], resto)`, `B.bonoDeJob(job, nivelJob)`.
- Clases: `B.camino('Knight')` → `['Novice','Swordman','Knight']`, `B.arbol(clase)` (habilidades del camino con `nivelMax`, `preReq` y `deMissao`), `B.puntosDeHabilidad(clase)`.
- Motor (simulación del propio juego, la de su calculadora):
  - `B.personaje({job, nivel, jobNivel, atr:[STR,AGI,VIT,INT,DEX,LUK], equipo:[{id, refino, cartas:[ids]}], municion, skills:{CODIGO: nivel}})` → personaje.
  - `B.basico(p, idMonstruo, status)` → `{media, ataquesPorSegundo, dps, acerto, critico, segundosParaMatar, stats}` (stats: hp, sp, atq, matq, def, hit, flee, aspd…).
  - `B.habilidad(p, idMonstruo, 'KN_BOWLINGBASH', 10, status)` → `{media (daño por uso), golpes, dps, usosPorSegundo, acerto, tempoPorUso, segundosParaMatar}`.
  - `B.sostenido(p, idMonstruo, skill|null, nivel|null, status)` → 60 s de caza: `{dps, abatesPorMinuto, segundosPorAbate, sp{gastoPorMinuto, regeneradoPorMinuto, acabaAos}, soBasico, valeLigar}`.
  - `B.ficha(id)` (nivel, HP, raza, elemento, tamaño, DEF, HIT, FLEE, `hitPara100`, `fleePara95`), `B.hitPara100(id)`, `B.fleePara95(id)`, `B.BUFFS_SACERDOTE` (status de un sacerdote de apoyo, para builds de grupo).
  - Para todo lo demás: `B.motor` (exporta también `compararConfiguracoes`, `sugerirMelhorias`, `buffsDeItem`, `pocoesDeCura`).
- Equipo: `B.equipoPara(clase, nivel, ranura)` (lo que puede usar, con stats, bonos, `prontera` y `fuente`), `B.cartasPara(ranura)`, `B.fuente(id)`, `B.enProntera(id)`, `B.monstruosDe(mapa)`.
- Nombres en español (como los muestra la app): `B.nombreObjeto(id)`, `B.nombreHabilidad(codigo)` (si sale en portugués, tradúcelo).

`BUILDS/validar.mjs` — `node validar.mjs salida/TU-GRUPO.json`: dice ERRORES (lo que el juego no permite o la app no puede seguir) y avisos. **Tu archivo tiene que terminar con 0 errores**; los avisos, corrígelos o explica en el informe por qué se quedan.

## Reglas del juego (verificadas en sus datos)

- Atributos base empiezan en 1. Subir de v a v+1 cuesta `floor((v−1)/10)+2`. Puntos por nivel: `B.puntos(n)` (48 al 1, 1273 al 99). El bono del job lo suma el motor aparte (las metas son atributos BASE).
- Puntos de habilidad: Novice 9 (solo `NV_BASIC` 9); primera clase 49 (Pistolero y Ninja 69; Superaprendiz 98); segunda clase 49. El cambio a segunda clase pide nivel de clase 40 y **todos** los puntos de la primera gastados: planea los 49 de la primera antes de cualquier habilidad de la segunda. Con los puntos de la segunda se pueden subir habilidades de la primera.
- Prerrequisitos: los de `B.arbol(clase)`; el validador los comprueba en tu orden. Las habilidades de misión (`deMissao`) no gastan puntos y la app no hace esas misiones: no las pongas.
- El nivel de clase avanza más rápido que el base: para simular, usa supuestos razonables y dilos (p. ej. primera clase job 40–50 hacia el base 40–45; segunda clase job ~20 al 60, ~40 al 80, 50 al 90+). Pistolero/Ninja: job 70 hacia el 99.
- Equipo: una pieza va en la ranura de su `slotChave`; tiene que poder usarla la clase que tiene el personaje en esa fase (si la fase empieza en primera clase, ponle `"clase": "Swordman"` y elige piezas que ambas usen, o parte la fase); `nivelMin` ≤ el último nivel de la fase (mejor ≤ el primero, o pon antes una alternativa que sí se use); arma de dos manos ⇒ sin escudo; hasta 2 accesorios.
- Cartas: la de cada ranura (`B.cartasPara`); la app no las inserta sola (son objetivo), así que elige las que más rinden y di dónde caen.

## Lo que tienes que calcular (no suponer)

Para cada build:
1. **Atributos**: compara con el motor 2–4 repartos razonables en niveles clave (40, 55, 70, 85, 99) contra monstruos representativos de mapas de ese rango (`B.MAPAS` con su `nivelQueAbre`; mira también la ruta de la oficial). Elige por daño sostenido (abates/min de `B.sostenido`) sin descuidar la supervivencia (HP con la VIT elegida frente al daño de esos monstruos; FLEE frente a `fleePara95`; HIT frente a `hitPara100`). Las fases (5–7) tienen que **caber** en los puntos del nivel final de cada fase, sin sobrar más de ~25, y nunca bajar.
2. **Habilidades**: el orden que da poder antes (el ataque principal pronto, prerrequisitos en orden, pasivas después), con todos los puntos usados. Usa «etapas» para niveles parciales (p. ej. `[[5, 5]]` = Golpe Fulminante a 5 antes de todo lo demás).
3. **Equipo por fase** (3 fases como las oficiales, p. ej. 1–40, 41–70, 71–99, o las que convengan): todas las ranuras (`arma, topo, armadura, capa, calcado, acessorio` obligatorias; `meio, baixo, escudo, municao` cuando correspondan), cada una con alternativas en orden: primero lo que se compra en la plaza de Prontera o ya se tiene (fases tempranas), después drops alcanzables (mapa que abre ≤ nivel). Compara armas con el motor (daño sostenido con tu build) antes de elegir.
4. **Cartas** por ranura, comparadas con el motor cuando suman daño (p. ej. Hidra vs Esqueleto Obrero contra los monstruos del rango).
5. **Textos** en español (de tú): `resumen` (1–2 frases), `porque` (3–5 frases con los números del motor: daño por uso, golpes/s, dps, abates/min, por qué ese reparto gana y por cuánto), `cuidados` (riesgos reales: SP, monstruos que la matan, lo que depende de drops), y `calculos` (al menos 3 niveles con objetivo, habilidad, arma, daño, dps, abates/min).
6. Un **informe** `salida/TU-GRUPO.md`: por build, qué comparaste, qué ganó y por cuánto (tablas cortas), supuestos de nivel de clase y lo que no se pudo simular.

## Formato de salida (`salida/TU-GRUPO.json`)

```json
{
  "grupo": "caballero",
  "builds": [
    {
      "id": "cavaleiro-tyr",
      "reemplaza": true,
      "nombre": "Caballero — Impacto de Tyr (espada de dos manos)",
      "camino": ["Novice", "Swordman", "Knight"],
      "resumen": "…",
      "fases": [[1, 20, 20, 5, 10, 1, 10, 1], [21, 40, …], …, […, 99, …]],
      "habilidades": [[1, 9, "Habilidades Básicas", "NV_BASIC"], [5, 10, "Golpe Fulminante", "SM_BASH"], …],
      "etapas": [[5, 5]],
      "equipo": [
        {"nombre": "Inicio", "desde": 1, "hasta": 40, "clase": "Swordman",
         "piezas": [["arma", 1116, [1154], "por qué"], ["topo", 2220, [2222], "…"], ["armadura", 2314, [], "…"],
                    ["capa", 2501, [], "…"], ["calcado", 2401, [], "…"], ["acessorio", 2627, [2608], "…"]],
         "cartas": [["arma", 4092, "por qué"], ["armadura", 4031, "…"]]},
        …
      ],
      "cuidados": ["…"],
      "porque": ["…"],
      "calculos": [{"nivel": 40, "objetivo": "Guerreiro Orc (1023)", "skill": "KN_BOWLINGBASH 10", "arma": "…", "danoPorUso": 0, "dps": 0, "abatesPorMinuto": 0, "notas": "atributos …, job …"}]
    }
  ]
}
```
- `id`: si reemplazas una build de la app del mismo estilo, usa **su mismo id** y `"reemplaza": true` (los personajes que ya la siguen siguen con la tuya). Estilo nuevo: id nuevo en minúsculas con el prefijo de su clase (los de la app: `cavaleiro-, templario-, bruxo-, sabio-, cacador-, bardo-, odalisca-, sacerdote-, monge-, ferreiro-, alquimista-, assassino-, arruaceiro-, superaprendiz-, justiceiro-, ninja-, taekwon-`; Mestre Taekwon `gladiador-`, Espiritualista `espiritualista-`) y `"reemplaza": false`.
- Ids de habilidad: el numérico del juego (`B.SKILL_ID.get('SM_BASH')` = 5). `habilidades` sin repetidos (nivel final); los parciales, en `etapas`.
- `justiceiro-rifle` no se toca.

Al terminar, valida (`node validar.mjs salida/TU-GRUPO.json` → 0 errores) y devuelve un resumen corto: archivo, builds (id, nombre, reemplaza) y el resultado del validador.
