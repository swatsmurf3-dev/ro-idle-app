# Builds trascendidas

Lo que sigue cada build después del renacimiento (v1.239): atributos con los 52 puntos de más de la trascendencia y las
habilidades del Aprendiz T (9 puntos), la 1ª clase T hasta el job 40 (39 puntos) y la 2ª trascendida (69 puntos), con el mismo
camino y el mismo equipo que la build base. Calculadas con el motor de combate del juego, como las de `builds-calculadas/`.

Hoy: `cavaleiro-lanca` (Lord Caballero), `templario-crux` (Paladín), `sacerdote-suporte` (Sumo Sacerdote), `cacador-dex`
(Francotirador), desde la v1.241 `bardo-suporte` (Ministril, el Bardo de grupo) y desde la v1.245 `odalisca-suporte` (Gitana, la
Bailarina de grupo), desde la v1.254 la pareja de Percepción Mental: `bardo-njord` (Ministril) y `odalisca-njord` (Gitana), y desde la v1.262 la de Tambor Ensordecedor: `bardo-tambor` (Ministril) y `odalisca-tambor` (Gitana). El informe con los números está en `salida/trascendidas.md`.

Desde la v1.374, las dos de Hechicero: `bruxo-aoe` y `bruxo-jupitel` (Gran Hechicero). Van aparte, en `hechicero.mjs`, porque se miden por mapas
enteros y con las habilidades de suelo pegando a varios; salen a `salida/hechicero.json` y `.md`, con los números en `salida/numeros-hechicero.json`.

## Cómo llega a la app

`python3 herramientas/builds-trascendidas.py herramientas/builds-trascendidas/salida` escribe `juego.json › buildsTrascendidas`.
El núcleo (`BuildsTrascendidas`) engancha cada una en `Build.trascendida` de la build con su mismo id, si su `clase` es la
trascendida de la última clase de la base (Lord_Knight → Knight). Con un personaje ya renacido (Aprendiz T, 1ª clase T o 2ª
trascendida) la sesión y el bot siguen esa parte (`Build.paraClase`); antes del renacimiento, la base como siempre.

## Formato (`salida/trascendidas.json`)

`{"grupo": "trascendidas", "builds": [...]}`; cada build: `id` (el de la base), `clase` (la 2ª trascendida), `camino`
(`["Novice_High", 1ª clase T, clase]`, solo para validar: la app se queda con el de la base), `nombre`, `resumen`, `fases`
`[[desde, hasta, STR, AGI, VIT, INT, DEX, LUK]]` (que quepan en `puntos(n) + 52`), `habilidades` `[[id, nivel, nombre, código]]`,
`etapas` `[[id, nivel]]` (el orden completo, desde `NV_BASIC` 9), `porque`, `cuidados` y `calculos` (ya en palabras). Sin equipo:
lo hereda de la base.

## Rehacerlas o hacer otras

```
python3 herramientas/builds-trascendidas/preparar.py /tmp/cliente /tmp/trans   # la copia del cliente (ver CLAUDE.md)
cd /tmp/trans/trans
node variantes.mjs lorde        # (y paladino, atirador, menestrel, gitana; uno por vez, tarda) números del motor → salida/numeros.json
node disenar.mjs                # textos y builds → salida/trascendidas.json y .md
node validar.mjs salida/trascendidas.json   # 0 errores para entregar

node hechicero.mjs medir                    # las de Hechicero: los cuatro niveles a la vez (unos 10 segundos)
node hechicero.mjs escribir                 # textos y builds → salida/hechicero.json y .md
node validar.mjs salida/hechicero.json
```

- `arnes.mjs`: puntos con los 52 de más, la medida «hora» del motor (monstruo pegando, Poción Blanca al 50 % del HP) y el SP de los
  buffs propios cobrado aparte. Con `montado` (v1.279), en el Peco Peco: el Lord Caballero desde el 70 y su base, el Caballero, en
  todos los niveles (los dos con Montar Peco Peco y Maestría de Caballería 5).
- `numeros.mjs`: las fases de cada build y de su base, cómo reparte la app los puntos nivel por nivel (`atributosAl`), el nivel de
  clase supuesto (`JOB_T`, `JOB_N`) y los casos (monstruos, equipo, habilidades por nivel).
- `variantes.mjs`: todos los números que citan los textos (la build contra su base, y las variantes probadas: Perforar en Espiral,
  Lanza Dínamo, el Lord Caballero a pie (v1.279), Crux Magnum, Escudo Reflectante 4, Visión Total 4, Caminante del Viento, DEX o
  AGI primero en el Ministril y la Gitana, la LUK de la Gitana para Beso de Diosa…).
  `verificar.mjs` los imprime para revisar.
- `hechicero.mjs`: las fases (salen de las de la base, en `builds-calculadas/salida/hechicero.json`), el orden de habilidades, la medida por mapas y los textos de las dos de
  Hechicero. La Amplificación Mística dura 240 s en el juego (la tabla del motor dice 30): se cuenta aparte lo que cuesta mantenerla. La
  Protección Arcana es de misión: va en los cuidados, no en las habilidades.
- `nivel-de-clase.mjs`: el nivel de clase por nivel base con la ruta de caza del juego, normal y trascendido.
- `validar.mjs`: lo que el juego no permite o la app no puede seguir (árbol y requisitos del camino trascendido, los 39 puntos de
  la 1ª clase T antes de la 2ª, 117 en total, fases que caben y nunca bajan, Berserk prohibida, el equipo de la base usable por la
  trascendida, nombres en español).

Nombres: los de la app donde los tiene en español. Los nuevos, y los que la app tiene a medias en portugués (Castigo Divina, Escudo
Bumerangue, Escudo Reflector, Tiro Necesario, Vigor), salen de la traducción oficial del juego (`i18n/es/catalogo.json.gz`). Por
ejemplo: Aura de Espada, Escudo Reflectante, Visión Total, Golpe de Escudo, Escudo Bumerán, Tiro Certero, Asalto del Halcón,
Lanza Bumerán, Aguante, Ministril y Tarot del Destino. La Gitana (v1.245) ya va entera con los nombres del juego
(`juego.json › nombresHabilidades`: Ojo de Búho, Mejorar Concentración, Servicio para Ti, Beso de Diosa, Ballet en Foco…), y
`validar.mjs` acepta el nombre del juego de cada habilidad además del de la app.
