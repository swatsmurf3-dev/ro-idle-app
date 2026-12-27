# Notas para Claude · RO Idle

## La información nueva del juego

La copia del cliente del juego y de su wiki interna vive en la rama `cliente-del-juego`. La actualiza sola el workflow
«Copia del cliente del juego» (`.github/workflows/cliente-del-juego.yml`, cada 6 h si cambió la versión del cliente, la de la
wiki, las notas de parche o lo que el cliente baja aparte; se puede correr a mano desde Actions). Antes de tocar el protocolo,
el Codex, las misiones o los datos del juego:

```
git fetch origin cliente-del-juego && rm -rf /tmp/cliente && mkdir -p /tmp/cliente && git archive FETCH_HEAD | tar -x -C /tmp/cliente
```

- `HISTORIAL.md`: qué cambió entre copias (paquetes propios con su número, acciones `acao`, tipos de mensaje, atributos del
  Codex, conteos de la wiki, guías, novedades y notas de parche). Leerlo primero.
- `RESUMEN.md`, `protocolo.json`, `wiki-resumen.json`: lo de la copia de ahora.
- `cliente/Online.js.gz` (el juego) y `cliente-anterior/Online.js.gz` (la versión anterior): `zcat … | grep -o "…"`.
- `wiki/`: guías y sistemas (`editorial.json`), notas de parche, monstruos, ítems, mapas, habilidades, clases y tablas.
- Lo que el cliente baja aparte (desde la v1.237): `datos/` (las fichas de los ítems con peso, rareza, mejor chance de drop, tipo
  y trabas; qué clases usan cada ítem; las áreas de las habilidades), `i18n/es/catalogo.json.gz` (la traducción oficial del juego
  al español: los nombres de ítems, monstruos, mapas, clases y textos como los ve el jugador en español; `i18n/en/`, al inglés),
  `wiki/exemplos.json` (personajes de ejemplo del motor) y `wiki/motor.json` (la revisión del código del motor).
- `novidades/notas.json` (`.gz` si crece): las notas de parche del servidor, las que el jugador ve en «Novidades» (las de la wiki se
  quedaron en septiembre). Cada una con `versao`, `data`, `titulo`, `resumo`, `html` y `secoes`. Si `HISTORIAL.md` dice «Nota de
  parche nueva», leerla entera: ahí salen los nombres nuevos de los NPC, los precios y las reglas que la app imita.
- `wiki/motor-dados.json.gz` y `wiki/motor.js.gz`: el motor de combate del juego (el mismo de su servidor). De ahí salen el bono
  de clase, las tablas de HP, SP y EXP de clase, el balance de cada habilidad por clase y lo que hace cada pieza y carta. Si
  `HISTORIAL.md` dice que cambió el motor (o hay abierto el issue «El motor del juego cambió y la app sigue con el anterior», que
  abre y cierra solo el workflow de la copia), poner la app al día con la copia tal cual:
  ```
  python3 herramientas/wiki-oficial.py /tmp/cliente/wiki
  python3 herramientas/equipo-de-builds.py /tmp/cliente/wiki
  python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json
  python3 herramientas/pesos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz
  ```
  (monstruos con su botín, mapas con su población y su reaparición, «dónde cae» cada objeto, % y factor por clase de cada habilidad,
  efectos —los que dependen del refino, la clase o los atributos, con su texto: `GuionDeEfectos`, v1.354—, pesos y, desde la v1.346, quién se pone cada pieza —los trabajos, el nivel, el género, el lugar y si es solo para clases
  trascendidas— a `juego.json`; la versión del motor queda en su clave `motor`). `wiki-oficial.py` también pone los nombres como
  en el juego en español (objetos, monstruos, mapas, habilidades, tiendas, clases y `nombresHabilidades` para las builds) con
  `i18n/es/catalogo.json.gz`, el de la copia junto a `wiki/` (`herramientas/catalogo_oficial.py` lo usa como el cliente), y deja ese
  catálogo en `nucleo/src/main/resources/roidle/nucleo/catalogo-es.json`: con él el teléfono traduce lo que manda el servidor
  (`CatalogoOficial`). Después, las pruebas que fijan números del balance (y las de los drops: `GuaridaV238Test`,
  `MaterialesMejoraTest`, las listas de farmeo; si cambia quién se pone una pieza, `QuienSePoneQueV346Test`; y si cambian los nombres,
  las que los citan: `NombresOficialesV240Test`, `NombresDelJuegoV242Test`, las listas de farmeo; si cambia el de una clase, también la tabla
  `Registro.CLASES_ES`: `CuentasPorPersonajeV377Test`, en la caza; si cambia el catálogo, los casos de `CatalogoOficialV242Test`:
  `python3 -I herramientas/casos-del-catalogo.py`). Si cambian los drops citados en las guías calculadas, corregir el % en
  `herramientas/builds-calculadas/salida/*.json` y volver a pasarlas a `juego.json`:
  `python3 herramientas/builds-calculadas.py herramientas/builds-calculadas/salida`.
- Las builds oficiales del juego (v1.385, `buildsOficiales` en `juego.json`): enteras, como las da la wiki, y se siguen igual que las de la app. Las pone `herramientas/equipo-de-builds.py`, que corre
  dentro de `adaptar.py --aplicar` después de `wiki-oficial.py`. Si traen un texto nuevo, la herramienta lo dice: se traduce a mano en `herramientas/oficiales-es.json` y se corre otra vez. No se miden
  (Angel: «no ocupas medirlas, son las oficiales») y la app no las elige sola. En el código: `DatosDelJuego.builds` son las hechas para él (las únicas con tier), `.oficiales` las del juego, `.build(id)` cualquiera.
  La del Maestro de Taekwon deja su primera clase en el nivel de clase 50 y no en el 40 (v1.388, `cambiaEn`; `CAMBIA_EN_EL_50` en la herramienta).
  La Guía de builds (`GuiaDeBuilds.kt`; lo que dice, `GuiaParaPantalla.kt`) las muestra por separado: si se agrega una build o una clase, mirar `GuiaDeBuildsV385Test` y `BuildsOficialesV385Test`.
- Las patadas del Taekwon y del Maestro de Taekwon (v1.388, `PatadasDeTaekwon`) no van en la lista de ataques del Bot: con su postura salen solas de los puñetazos, si el Bot no está en «Solo ataque básico» y hay
  SP. Si cambia el motor o el bloque `taekwon` de la config del Bot, mirar `MaestroDeTaekwonV388Test`: sus números salen de correr `wiki/motor.js` con el Maestro de Taekwon 99/50 de `wiki/montagens.json`.
  La lista de habilidades del Bot no las trae, solo sus posturas (v1.391): las pone la sesión con el árbol (`EstadoBot.conPatadas`). Una prueba con una lista del Bot va como la manda el servidor, sin ellas.
- Los tiers de las builds (`nucleo/src/main/resources/roidle/nucleo/tiers-de-builds.json`, v1.298: Sola, En pareja y En grupo, los
  de la Guía de builds; v1.300: con sus variantes y las mejores combinaciones) salen de cazar con cada build en la mitad de los mapas de
  su nivel donde mejor le va: si cambian los datos o cómo caza la app, `TiersDeBuildsV298Test` falla y se rehacen con
  `gradle -p nucleo tiersDeBuilds` (unos 15 minutos; `--args=--si-cambiaron`, solo si hace falta, como lo corre `adaptar.py --aplicar`).
- El equipo medido de cada build (v1.350, `equipoMedido` en `juego.json`, `EquipoMedido`: va delante de lo de la guía): sale del motor y de la medida
  de la app. Si cambian los objetos, los drops, el balance o las guías: `bash herramientas/equipo-medido/rehacer.sh /tmp/cliente/wiki <carpeta vacía>`
  (unos 45 minutos; `IDS=una,otra` solo esas) y después los tiers. `EquipoMedidoV350Test` avisa si una pieza ya no se consigue o no la puede llevar su
  clase. Las pruebas de reglas que citan piezas de las guías usan `GuiaSinMedir.datos` (las guías sin lo medido). Desde la v1.364 mide dos veces (con lo
  de los monstruos comunes y también con lo de los mini jefes y la Guarida de los Jefes) y prueba los conjuntos enteros con la medida de caza de la app:
  un conjunto va entero o no va (`ConjuntosEnterosV364Test`).
- Los conjuntos de cada personaje (v1.368, `ConjuntosMedidos`): al revisar su equipo, el Director mide con el motor de caza lo que le sube cada conjunto entero de su build
  (con su grupo, en los mapas de su nivel), y la guía y la lista de farmeo deciden con esa medida y no con los pesos. Se guarda en memoria por build y personaje: las pruebas que
  revisan el equipo limpian con `ConjuntosMedidos.olvidar()` (o pasan `conjuntos = …`). Si cambian los objetos, los drops o el balance, mirar `ConjuntosMedidosV368Test` (con el equipo
  del informe de Angel: lo que mide el motor a cada uno).
- Las cartas que busca cada personaje (v1.384, `CartasDeBuild`): «Farmear cartas» va primero por las de la build que se le eligió y después por las del Álbum. Qué cartas acabarían puestas lo dice la
  guía del equipo (con el equipo medido, los drops y las ranuras): si cambian los objetos, los drops, las builds o el equipo medido, mirar `CartasDeBuildV384Test` (núcleo) y `CartasDeSuBuildV384Test`
  (caza), que citan cartas y piezas.
- A quién sigue quien solo apoya (v1.392: `RondaDeBuffs` y `BuffsDelGrupo` en el núcleo, `ApoyoDelGrupo` en la caza): se escribe en la config de su Bot (`quemSeguir`, solo con la postura de apoyo). Los buffs puestos se
  leen por el icono de estado (`BuffsDelGrupo.ICONOS`): si el cliente cambia esos números o `capacidades.quemSeguir`, mirar `AQuienSigueV392Test`. La caza y la ficha de esto quedaron sin pruebas propias (Angel pidió probarlas él en el juego).
- `herramientas/adaptar.py` (v1.273) hace lo mismo y dice qué cambió: `python3 -I herramientas/adaptar.py --bajar` (qué hay de nuevo
  desde la última adaptación: historial, notas de parche enteras, motor, wiki, traducción, paquetes que rompen la conexión, lo nuevo
  del protocolo y si la app lo usa, las mecánicas del motor que entraron y salieron), `--aplicar` (las tres herramientas y los casos
  del catálogo, con el resumen de `juego.json`), `--pruebas` (el núcleo y, desde la v1.310, la caza) e `--informe ARCHIVO`. Al
  terminar una adaptación, `--marcar` (deja la copia en `herramientas/adaptacion/`; `AdaptacionV273Test` falla si los datos son de otra
  copia).

La herramienta que la arma: `herramientas/cliente-del-juego.py`. Desde una sesión también se puede bajar directo:
`python3 herramientas/cliente-del-juego.py <carpeta-vacía> <carpeta-nueva>`.

## Los nombres del juego

Lo que ve el jugador va con los nombres del juego en español. Los textos de las guías (`juego.json` y las escritas en la app) se
corrigen al cargarse (`NombresDelJuego`: los nombres viejos de habilidades y clases, y en los cálculos los códigos y los
monstruos). Lo que escribe la app (notas del combate y de los buffs, mensajes) va ya con el nombre del juego (`Maestrias.NOMBRES`,
`Actuaciones.NOMBRES`, `CatalogoDeApoyo.TABLA`, `ClaseDelJuego.nombreEs`). Los atributos, como los abrevia el juego (FUE, AGI,
VIT, INT, DES, SUE): en las guías los corrige `NombresDelJuego.ATRIBUTOS`; lo que escribe la app usa `Atributos.NOMBRES_DEL_JUEGO`
o `EquipoDeBuild.nombreDeBono` (`Atributos.NOMBRES`, STR…LUK, es solo la clave del parámetro «STR extra»). El ataque, ATQ, MATQ
y MDEF (`NombresDelJuego.ATAQUE` en las guías; «ATK», «ATK arma» y «MATK mín/máx» son las claves de los parámetros). Los sistemas, como
en el juego: Torre sin Fin, Plaza de EXP, almacén, Cocina, Asistencia, Maestro de la clase, Pase de Batalla, «Recoger todos»; lo del
grupo, igual (v1.371): «Bolsa común», «Quien recoge, gana», «Farmear por mi cuenta», «Seguir al líder»; lo del Bot (v1.373): «Recoger objetos del suelo», «Objetos ignorados»;
«Cómo caza el grupo» (v1.375), el interruptor de todo lo que caza el grupo: «En grupo» o «Farmear por mi cuenta»;
«Derrotas» en el medidor y «monstruos» (no «abates») en lo demás; lo que se recoge del servidor pasa por el catálogo
(`Recogidas.comoEnElJuego`). Las claves y lo que se compara con lo que manda el servidor siguen en portugués. Un nombre de
habilidad o de clase que no sea el del juego va a `NombresDelJuego.HABILIDADES` o `CLASES` (y a `GENERO` el nuevo, si lleva
artículo delante): `NombresDelJuegoV242Test` avisa. Las pruebas que citan textos de la app usan el nombre del juego. Los
monstruos, objetos y mapas dentro de la prosa de las guías no se tocan: las cartas no se llaman como el monstruo («Carta Rana
Thara», el monstruo «Thara Frog»).

## Las builds de la comunidad

Desde el parche 1.2.5 la wiki del juego tiene, en Builds, el apartado «Builds da comunidade»: lo que llevan puesto los personajes de
verdad (atributos, equipo y cartas por espacio, runas, habilidades y lo del Bot), por clase, en dos bandas (90 a 99 y 40 o más) y sin
contar las piezas del Edén. La copia trae solo el índice (`wiki/comunidade.json`); las fichas por clase se bajan aparte:
`https://play.roclassicidle.com.br/ragidle/wiki/comunidade-<Clase>.json?rev=<revArquivo>` (el nombre y la revisión, del índice).

`BUILDS_DE_LA_COMUNIDAD.md` (25-dic-2026) es el estudio de esos datos: cómo enfoca la comunidad cada clase y por qué, con lo que hace
cada pieza según el motor. Leerlo antes de tocar las guías, el equipo de las builds o la lista de farmeo. Lo que enseña, en corto: la
habilidad del Bot decide los atributos y el arma; dos atributos al máximo y un tercero según el golpe (AGI si pega con ataque normal,
DES si lanza, VIT si recibe); el arma vale por lo que le suma a la habilidad o por sus ranuras; el cuerpo se viste con conjuntos; y el
accesorio y lo de abajo y el medio de la cabeza se llenan con piezas sin efecto que caen seguido, por sus runas. Es una estadística de
lo que la gente consiguió, no una lista de lo mejor.

`REVISION_DE_BUILDS.md` (26-dic-2026) es la revisión de las 54 builds de la app con ese criterio y con el motor del juego: los
atributos y el equipo están bien; lo mejorable es concreto («Mammonita» y su zeny, el Cruzado con lanza de dos manos, «Luz Sagrada»,
el Ninja con Kunai) y lo grande está en la estimación (el riesgo de quien pega en área, la Poción Azul que no cuenta, el golpe de área
que se estima de una forma y se manda de otra). Su punto 5.1 (segunda pasada) es lo que le sube el daño a una habilidad: «daño de
la habilidad» sube solo esa y «daño a distancia» sube todo golpe dado de lejos, habilidades incluidas; una pieza con ese bono no es
mejor sin medirla con sus ranuras («Guante de Combo», «Asalto del Halcón»); y la munición se mide una por mapa, con la regla de compra
de la app (`Municion.kt`). Solo está hecha la parte de Gran Hechicero (v1.374, `herramientas/builds-trascendidas/hechicero.mjs`): su punto 8 son las propuestas y las decisiones de Angel. Leerlo antes de tocar las
builds, los tiers o cómo estima la caza.

## El plan vigente

`PLAN_PROGRESION.md`: las fases de mejora (errores, runas, cartas, Jornada, peso, MVP) y las decisiones pendientes de Angel. Al
terminar un punto, marcarlo ahí con su versión.

## Entrega

- Cada versión: `ESPECIFICACION.md` con su sección, commit `v1.NNN: …`, push a `version-1` y a `main`. El merge a `main`
  compila el APK y lo publica en Releases (la versión es el número de la corrida) solo si pasan las pruebas del núcleo, las de la caza
  (`caza/`, v1.307; desde la v1.310, la caza entera: lo que el celular y el servidor comparten, sin Android) y las de la app (pantallas,
  Robolectric). Lo que solo cambia `.md` o la copia del cliente no compila APK. Si «Pruebas» ya pasó en la rama con
  el mismo código (después solo cambian `.md`), `main` no las repite (v1.297).
- El repositorio es privado: GitHub da gratis 2.000 minutos y 500 MB de almacenamiento al mes. Al acabarse, no arranca ningún trabajo
  («recent account payments have failed or your spending limit needs to be increased») hasta el mes siguiente. Nada grande como
  artefacto: el APK va solo en Releases y las capturas se guardan un día.
- La caza (`caza/`, v1.310: la conexión, el autopiloto, el registro, lo guardado y tus cuentas) se compila y se prueba sin el SDK de
  Android: `gradle -p caza test`.
- La sesión no trae el SDK de Android, pero se puede bajar (v1.307, unos 2 minutos) y así compilar y probar la app aquí:
  ```
  SDK=<scratchpad>/android-sdk; mkdir -p $SDK && cd $SDK
  curl -sSo clt.zip https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip
  unzip -q clt.zip && mv cmdline-tools latest && mkdir cmdline-tools && mv latest cmdline-tools/ && rm clt.zip
  yes | cmdline-tools/latest/bin/sdkmanager --sdk_root=$SDK --licenses >/dev/null
  cmdline-tools/latest/bin/sdkmanager --sdk_root=$SDK "platforms;android-34" "build-tools;34.0.0"
  echo "sdk.dir=$SDK" > <repo>/local.properties   # local.properties no se sube (.gitignore)
  ```
  Después `gradle :app:testDebugUnitTest` y `gradle :app:assembleRelease`. Maven Central a veces contesta 429 (demasiados pedidos):
  repetir, o si sigue, por el espejo de Google (v1.371; también lo que baja Robolectric al probar):
  `gradle --init-script herramientas/espejo-de-maven.gradle :app:testDebugUnitTest`. Igual, el push a una rama `claude/**` corre el workflow «Pruebas» (núcleo, caza y app, sin publicar nada): mirarlo antes de
  pasar a `main`, porque los teléfonos se actualizan solos desde Releases.

## Un grupo en dos teléfonos

Desde la v1.385 un grupo se puede repartir en dos teléfonos («Parte del grupo en otro teléfono» y «Unirme con un código»). El grupo es uno solo en el juego (`EntreTelefonos`, por el Buscador de Grupos) y las dos
apps se hablan directo por el wifi (`EnlaceDeTelefonos`): cada una cuenta cómo están sus cuentas y qué buscan (`CuentaCompartida`) y la que lleva el grupo decide por todas (`DecisionCompartida`); sin wifi, por turnos.

- Nunca viaja un usuario ni una contraseña de cuenta, y la contraseña del grupo no se anota en el Registro ni en los informes (`DosTelefonosEnPantallaV385Test` lo mira).
- Los dos teléfonos pueden tener versiones distintas unos días: lo que se agrega a `CuentaCompartida` o `DecisionCompartida` va opcional, con lo de antes si falta. Si no se puede, subir `CuentaCompartida.CONTRATO`: con contratos
  distintos no se sincronizan y van por turnos.
- Algo nuevo que decida el piloto del grupo tiene que contar con las cuentas del otro teléfono (`ConOtroTelefono.compartidas` y `.supuestas`) y no decidirse en el que sigue (`ConOtroTelefono.sigue`): las pruebas son
  `DosTelefonosEnLaCazaV385Test` y `SincroniaEnLaCazaV385Test`.
- Los dos teléfonos se manejan desde el que lleva el grupo (v1.386, `MandoDelGrupo`): sus opciones generales valen en los dos (`AjustesDelGrupo`: una opción general nueva va ahí también, o en el otro teléfono no
  cambia) y las fichas de los del otro llegan enteras (`VistaPersonaje`, `FichaEntreTelefonos`). Lo que se agregue a la ficha va con valor por omisión (si no, una app de otra versión no la lee) y sin nada de las
  cuentas; lo que se toque en ella, como `PedidoDeFicha`, y si no se puede desde el otro teléfono, escondido con `deAlla`. En la pantalla, lo que se ve de todos usa `VistaApp.todos`; `personajes` son los de aquí.
  Pruebas: `AjustesDelGrupoV386Test` y `MandoEnLaCazaV386Test` (caza), `FichasEntreTelefonosV386Test` y `ManejarLosDosV386Test` (app).
- Los hallazgos de los del otro teléfono llegan al que lleva el grupo por el mismo enlace, mientras tiene la app a la vista (v1.387, `Registro.hallazgosDeAlla`: solo para verlos; los guarda y los avisa el suyo). Pruebas:
  `HallazgosV387Test` (núcleo, caza y app).

## Ver en vivo

«Ver en vivo» (v1.348) muestra el juego oficial dentro de la app mientras la app sigue llevando al personaje. El juego deja una sola
conexión por cuenta, así que su página no se conecta: `nucleo/src/main/resources/roidle/nucleo/ver-en-vivo.js` le cambia el `WebSocket` por
uno que habla con la app, y la app le da lo que el servidor le manda a su sesión (`Espejo`, `Mirada`, `PuenteEnVivo`, `EnVivoActivity`;
`Sesion.reentrar` para que el servidor mande todo desde el principio). Dos reglas que no se rompen: de la página al servidor no pasa nada (el
espejo no conoce la red) y la página nunca abre una conexión de verdad. Si cambia el cliente del juego (su página, su marco `quadro.html`,
cómo vuelve a entrar tras recargarse, cómo abre su conexión) o se toca algo de esto, probar la página real del juego contra el arnés
(`ArnesEnVivo`, en las pruebas del núcleo):

```
node herramientas/en-vivo/probar.js basico      # también mapa, corte, recarga y espera; --puente=todos|nuevo|arriba|soloarriba|mudo
```

Sale con 0 si la página llegó al mapa y no abrió ninguna conexión de verdad. Usa Playwright con su Chromium, Java y gradle; no toca el
servidor del juego (de su sitio solo baja la página).

Las pantallas con una página (`WebView`) corren en el proceso de la caza y comparten un solo motor. Si Android lo cierra (falta de memoria) y
una sola pantalla no atiende el aviso, cierra la app entera: toda pantalla con una `WebView` lleva en su `WebViewClient`
`onRenderProcessGone` con `MotorDePaginas.seCerro` (v1.348; `VerEnVivoV348Test`, en la app).

## La sesión automática

Desde la v1.273 una tarea programada de Claude («RO Idle · la app al día con el juego», cada 6 h, a las :47 de 1, 7, 13 y 19 UTC:
1 h y media después de la copia del cliente) despierta la sesión de Claude Code del mismo nombre, que tiene este repositorio. Esa
sesión adapta la app cuando cambia el juego y deja un PR para Angel. Es siempre la misma sesión: no archivarla ni borrarla. Una
sesión nueva en cada corrida no sirve: la que abre la tarea no trae el repositorio. Se cambia o se para desde la app de Claude
(tareas programadas), o pidiéndolo en una sesión. Lo que hace esa sesión:

1. `python3 -I herramientas/adaptar.py --bajar`. Si sale con 0 («Nada que adaptar») y no hay un PR de adaptación abierto con algo
   pendiente, termina ahí: sin commits, sin PR, sin issues.
2. Una adaptación abierta a la vez: si hay un PR abierto desde una rama `claude/adaptar-…`, sigue en esa rama con `main` adentro
   (`git merge origin/main`; si su versión ya la usó `main`, la pasa a la siguiente). Si no, la rama nueva sale de `main`:
   `claude/adaptar-AAAA-MM-DD` (la fecha de la copia).
3. `python3 -I herramientas/adaptar.py --aplicar --pruebas --informe /tmp/informe.md`, y corrige las pruebas que fijan números del
   juego con los datos nuevos (las de «La información nueva del juego»). `AdaptacionV273Test` falla hasta `--marcar` (paso 5).
4. Lee entero lo nuevo (notas de parche, historial, protocolo, mecánicas del motor) y adapta la app a las reglas que imita: precios,
   tiempos, límites, cómo se le pide algo al servidor, lo que el bot del juego ya hace solo. Primero lo que rompe: un paquete con otro
   número, una acción o un tipo que ya no está y la app usa. Un sistema nuevo que la app podría aprovechar no lo hace sola: va en el
   PR como propuesta. Cada cambio con su prueba, los nombres como en «Los nombres del juego».
5. `python3 -I herramientas/adaptar.py --marcar`, la sección en `ESPECIFICACION.md` (la versión que dice la herramienta; qué cambió
   en el juego, qué cambió en la app, lo que queda para Angel), `PLAN_PROGRESION.md` si toca, commit `v1.NNN: …`, push a su rama y
   esperar «Pruebas» (núcleo, caza y app).
6. El PR a `main`: título `v1.NNN: …`, cuerpo con lo que cambió en el juego y en la app, lo que propone, el informe de la herramienta
   y el resultado de «Pruebas». Si «Pruebas» falla y no lo puede arreglar, lo deja como borrador diciendo qué falla.
7. Nunca: push a `main` ni a `version-1`, merge, aprobar, cerrar PRs o issues de otros, tocar los workflows ni la clave de GitHub de
   la app, pedir más permisos. Cuando Angel mergea, la sesión siguiente que entregue sube `main` a `version-1`.

## La revisión de errores

Desde la v1.311 otra tarea programada («RO Idle · buscar y corregir errores», cada 6 h, a las :26 de 0, 6, 12 y 18 UTC; Angel, el
20-dic: «Cada 6 hrs a partir de ahora, buscarás errores y los corregirás en la aplicación») despierta la sesión de Claude Code
«Corrección de errores aplicación», que tiene este repositorio. Como la de la adaptación, es siempre la misma sesión: no archivarla ni
borrarla. Hasta dónde llegó, la rotación de áreas y las sospechas sin corregir: `REVISION_DE_ERRORES.md`. Lo que hace cada corrida:

1. Su rama es `claude/beautiful-pasteur-95vbz7`, con un PR abierto a la vez. Con el PR abierto sigue en ella con `main` adentro (`git
   merge origin/main`; si su versión ya la usó `main`, la pasa a la siguiente). Mergeado, la rama vuelve a salir de `main` con los commits
   que no entraron encima.
2. Busca, en este orden: lo que pidió Angel (en la sesión, en su PR, en issues); «Pruebas» o «Compilar APK» en rojo; los commits de
   `main` desde el último revisado; el área que toca de la rotación. Corre `gradle -p nucleo test` y `gradle -p caza test`.
3. Corrige solo errores seguros: se cae, se traba, hace o calcula distinto de lo que dice su propio código o el cliente, el motor y la
   wiki del juego, una carrera entre hilos, algo que se pierde. Cada uno con una prueba que falla antes y pasa después, y los nombres como en «Los nombres
   del juego». Lo dudoso, o lo que cambiaría cómo juega, va a `REVISION_DE_ERRORES.md` como sospecha, sin tocar el código.
4. Con algo corregido: la sección en `ESPECIFICACION.md` (la versión siguiente a la mayor de `main` y de los PR abiertos), commit `v1.NNN:
   …`, un solo push de código por corrida, «Pruebas» (núcleo, caza y app) y el PR a `main` con qué estaba mal, cómo queda y cómo se probó. Sin
   nada corregido: solo `REVISION_DE_ERRORES.md` al día (un commit de `.md` no gasta minutos de GitHub).
5. Nunca: push a `main` ni a `version-1`, merge, aprobar, cerrar PRs o issues, tocar los workflows, la clave de GitHub de la app ni las
   tareas programadas.
