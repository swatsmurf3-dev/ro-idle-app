# La revisión de las builds, otra vez

Los programas de `REVISION_DE_BUILDS.md` (dic-2026): las builds de la app medidas con el motor del juego y comparadas con lo que lleva la
comunidad. Solo miden: no cambian `juego.json` ni nada de la app. Sirven cuando cambian el motor, el balance, los objetos o las builds.

```
bash herramientas/revision-de-builds/rehacer.sh /tmp/cliente/wiki <carpeta de trabajo>
```

La copia del cliente se baja como dice `CLAUDE.md`. Con 4 núcleos tarda unos 5 minutos. Lo que sale: `<carpeta>/resumen.txt`. `IDS=una,otra` mide solo esas builds;
`SOLO=preparar|medir|equipo|resumen` corre un solo paso. Si Maven contesta 429, repetir (o `GRADLE_OPCIONES`, lo que haya que pasarle a gradle).

| Archivo | Qué hace |
|---|---|
| `preparar.py` | El motor y sus datos, y las fichas de «Builds da comunidade», que baja del sitio del juego |
| `RevisarBuilds.kt` (en las pruebas del núcleo) | Lo que calcula la app para cada build: atributos, equipo y EXP por mapa |
| `medir.mjs` | Cada golpe de cada build, sin y con Poción Azul, con sus atributos y con los de la comunidad |
| `equipo.mjs` | Cada pieza de la app contra las dos más usadas por la comunidad en ese espacio, y las runas típicas |
| `resumen.py` | Las tablas. `python3 -I resumen.py <carpeta> monge-combo`: el detalle de una build, golpe por golpe |
| `bonos.py` | Todo lo que le sube el daño a una habilidad, qué builds lo llevan y de dónde sale: `python3 -I bonos.py <carpeta>` |
| `un-golpe.mjs` | El daño de un solo uso contra un monstruo |
| `comun.mjs` | Lo compartido: los mapas, los buffs, el refino y la regla de compra de munición de la app |

## Las medidas aparte (punto 5.1)

Desde la carpeta de trabajo, después de `rehacer.sh`. Quedan en `sale/<ETIQ><build>.json` y se leen con
`resumen.py <carpeta> <ETIQ><build>`.

```
N="node --permission --allow-fs-read=* --allow-fs-write=$PWD/"; set -f
# Las cartas que suben una habilidad y el «Guante de Combo»
ETIQ=cartas_ VARIANTES=variantes/cartas-y-guante.json $N medir.mjs 0 1 sabio-bolt,sabio-suporte,sacerdote-suporte,templario-crux
# El combo entero del Monje, con «Remate Furioso»
ETIQ=combo_ LISTAS='{"MO_COMBOFINISH":[["MO_CHAINCOMBO",5],["MO_CALLSPIRITS",5]]}' VARIANTES=variantes/combo-monje.json $N medir.mjs 0 1 monge-combo
# Las armas del Ninja de lanzamiento
ETIQ=narma_ GOLPES=NJ_KUNAI,NJ_SYURIKEN VARIANTES=variantes/armas-ninja.json $N medir.mjs 0 1 ninja-arremesso
# Los arcos del Francotirador, mapa por mapa, y en un solo golpe contra un Draco
ETIQ=arcos_ BUILD=variantes/francotirador.json JOBNIVEL=60 GOLPES=AC_DOUBLE,SN_SHARPSHOOTING VARIANTES=variantes/arcos-francotirador.json \
  MAPAS=nyd_dun01,spl_fild02,abbey03,schg_dun01,thor_v01,thor_v03 $N medir.mjs 0 1 cacador-dex
BUILD=variantes/francotirador.json JOBNIVEL=60 VARIANTES=variantes/un-golpe-arcos.json $N un-golpe.mjs 0 1 cacador-dex 2013 AC_DOUBLE:10,SN_SHARPSHOOTING:5
```

Una variante (`variantes/*.json`) dice qué piezas se quitan (`quita`) y cuáles se ponen (`pone`, con `refino` y `cartas`), y si va con una
munición fija (`flecha`) u otros atributos (`atr`). Si la build ya no lleva la pieza que se quita, la medida para y lo dice.

## Lo que hay que saber

- Lo que mide y lo que no, en el punto 9 de `REVISION_DE_BUILDS.md`. Menos de 5 % de diferencia es ruido; en los mapas duros, menos de 10 %.
- La regla de munición imita `Municion.kt`, y el refino, `herramientas/equipo-medido`: si cambian allá, cambiarlos en `comun.mjs`.
- `variantes/francotirador.json` es una foto de dic-2026 de la parte trascendida de `cacador-dex` con el equipo del Cazador.
- Los nombres de los buffs del motor van con mayúscula solo al principio (`Truesight`). `Concentrate` es «Mejorar Concentración» (Arquero) y
  `Concentration`, «Lanza Dínamo» (Lord Caballero).
- El motor es código bajado del sitio del juego: correrlo siempre con `--permission`, como arriba.
