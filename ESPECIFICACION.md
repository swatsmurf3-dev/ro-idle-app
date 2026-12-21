# RO Idle App · Especificación

> Estado: **borrador para revisar**. Nada de código hasta que esto quede cerrado.
> Juego: RO Classic Idle (`play.roclassicidle.com.br`), servidor que abrió de cero el 20-nov-2026.

---

## 1. Qué es

Una app Android que juega RO Classic Idle **sin el navegador abierto**.

Tú eliges **qué buscas** (un ítem, una carta, subir de nivel o zeny) y **qué build sigue tu personaje**.
La app deduce el mejor mapa, configura el bot del juego, viaja y se queda cazando con la pantalla
apagada.

Por qué funciona: el bot del juego **corre en el servidor** mientras la conexión siga viva («O
personagem segue caçando em segundo plano de qualquer jeito»). El navegador del celular se detiene
porque Android le corta la conexión en segundo plano, no porque el bot viva en él. La app mantiene esa
conexión y habla con el servidor como lo hace el juego (ver anexo A).

**Riesgo aceptado por el dueño:** los Términos de Uso (sección 4) prohíben «programas de terceiros,
bots, macros ou qualquer ferramenta que automatize o jogo além do que ele já oferece». La cuenta se
puede perder. Por eso se recomienda una **cuenta de prueba** para las primeras versiones.

---

## 2. Lo que hace el jugador

1. **Una sola vez:** escribe usuario y contraseña del juego y elige el personaje.
2. **Elige el objetivo:**
   - **Ítem o carta:** lo escribe y elige de la lista (sale de la base de 1,897 ítems de la wiki).
   - **Subir de nivel.**
   - **Zeny.**
3. **Elige la build** de su clase, de las que trae la wiki. La app propone la que coincide con sus
   atributos actuales.
4. Toca **«Cazar»** y guarda el teléfono.

Nada más. No hay ajustes ni menús de opciones: si algo hubiera que configurarlo, la app lo decide.

---

## 3. Lo que hace la app

### 3.1 Leer al personaje
Al entrar, el servidor manda clase, nivel base y de clase, atributos, equipo, peso, inventario y
zeny. La app arma con eso la ficha del personaje.

### 3.2 Elegir el mapa
1. **Mapas abiertos:** los que su nivel ya libera (regla del juego: el tercio de monstruos comunes de
   mayor nivel; el catálogo del servidor dice cuál abre en qué nivel).
2. **Candidatos según el objetivo:**
   - **Ítem o carta:** mapas con algún monstruo que lo suelte.
   - **Subir:** todos los abiertos.
   - **Zeny:** todos los abiertos.
3. **Rendimiento por hora** de cada candidato, simulado con el **motor de combate del juego** (el que
   trae el volcado de la wiki) con los atributos y el equipo reales del personaje: abates por hora,
   daño recibido y pociones gastadas.
4. **Puntaje:**
   - Ítem: probabilidad de que caiga en una hora (abates por hora × probabilidad de drop de cada
     monstruo que lo suelta, según su proporción en el mapa).
   - Subir: EXP base por hora, aplicando el recorte del juego por nivel (100% hasta el 10, 50% del
     11 al 30, 20% del 31 en adelante).
   - Zeny: valor de venta al NPC por hora de todo lo que cae, menos el costo de las pociones.
5. **Descarta** los mapas donde la simulación dice que muere o se acaba las pociones antes de una
   hora.
6. Muestra el elegido con su razón en una línea, por ejemplo: «Campo de Payon 07 · 38% de que caiga
   en 1 h · 410 abates/h».

### 3.3 Configurar el bot
Con la config que ya tiene el servidor como base, cambia solo lo que la decisión pide:
- **Atacar:** los monstruos del mapa que la simulación aguanta. En «ítem», primero los que lo sueltan.
- **Recoger:** el objetivo, más lo que se vende bien al NPC; deja lo que pesa mucho y vale poco.
- **Poción:** el % de HP mínimo que la simulación da como seguro.
- **Skills:** las de la build que funcionan en combate, en el orden de la build.

Se manda con el verbo `aplicar` del bot (anexo A). Antes de la primera vez que la app escriba algo,
se guarda la config que había, para poder **volver a ella** con un toque.

**La ventana «Configuração do Bot» del juego** (capturas de Angel, 20-nov), que es lo que la app
tiene que llenar:

| Sección | Qué tiene |
|---|---|
| Auto Caça | Interruptor ON/OFF, «Você está em» (mapa actual), «Perfil atual» |
| Caçada | Mapas y monstruos |
| Ataque | «Como atacar»: solo ataque básico · habilidades y ataque básico · solo habilidades. Hasta 5 habilidades de ataque en rotación (1, 2, 3…), cada una con nivel y si está activa; salta la que está en recarga. «Flechas Elementais Automáticas» (VIP). |
| Suporte | Buffs y curas en orden; cada una con nivel y en quién («Em mim» / «No grupo»); la cura usa un umbral de HP |
| Sobrevivência | Pociones y HP/SP |
| Consumíveis | Pociones, bonos y Asa de Mosca |
| Coleta | Qué recoge |
| Grupo | Postura y cooperación |
| Perfis | Guardar y cargar |
| Avançado | Lo que el bot está haciendo |

El botón «Salvar» manda la config entera (`aplicar`); «Status em tempo real» muestra el objetivo
actual y la flecha equipada. En el HUD, los botones «Caçar» (elegir mapa) y «Cidade».

### 3.4 Viajar y cazar
Viaja al mapa (con canal), avisa «ya cargué» al servidor, enciende el bot y queda conectada con su
latido. Notificación fija: «Cazando en Payon 07 · 1 h 12 min · 403 abates».

### 3.5 Seguir la build
Al subir de nivel reparte los puntos de atributo y de skill según la fase de la build (órdenes
`DISTRIBUIR` y `APRENDER` del juego).

### 3.6 Avisar
Notificación cuando: cae el objetivo · muere · llega al 70% de peso (deja de regenerar) · se
desconecta y no vuelve. Cada aviso dice qué pasó y con qué dato: «Desconectado: el servidor cerró la
conexión (paso: mapa · código 3)».

### 3.7 Reconectar
Si se cae la conexión, reintenta con espera creciente. Si alguien entra a la cuenta desde el
navegador, el servidor saca a la app: la app **no** pelea la sesión; avisa y se detiene.

---

## 4. Pantallas

1. **Cuenta:** usuario, contraseña, personaje. Se ve solo la primera vez.
2. **Principal:** ficha del personaje (clase, nivel, mapa actual) · objetivo · build · botón
   **Cazar** / **Detener** · el mapa elegido con su razón.
3. **Bitácora:** cada paso con hora, con un botón **Copiar** para mandarla cuando algo falla.

---

## 5. De dónde salen los datos

| Dato | Fuente |
|---|---|
| Ítems, monstruos, drops, mapas, builds, motor de combate | Volcado de la wiki oficial en `github.com/Luscaswolf/Ragnarokwiki` (`data/ro-wiki-dump.json`, `data/ro-wiki-motor.json`, `app/builds-all.js`), reducido por un script a un JSON compacto dentro del APK |
| Qué mapas existen y cuáles tienes abiertos | Catálogo de caza que manda el servidor (manda sobre la wiki si no coinciden) |
| Personaje, inventario y config del bot | El servidor, en vivo |

Si la wiki cambia, se vuelve a correr el script y sale un APK nuevo.

---

## 6. Técnica

- **Kotlin nativo**, sin Capacitor. `minSdk 26`, `targetSdk 34`, Java 17.
- La conexión vive en un **servicio en primer plano** con notificación fija, para que Android no la
  corte con la pantalla apagada. La app pide que la excluyan del ahorro de batería.
- La contraseña se guarda **cifrada en el teléfono** y solo viaja al servidor del juego.
- **Compilación:** GitHub Actions con cada push a `main` → APK en Releases. Todo sale del teléfono.
- **Actualizarse** (v1.204): la app busca la versión nueva en Releases (el repositorio es privado: con una llave de GitHub de solo
  lectura) y, con «Actualizar sola», se instala en un momento tranquilo y vuelve a conectar.
- **La lógica pura** (protocolo, puntaje de mapas, armado de la config) lleva pruebas JUnit que corren
  en el CI; si divergen, el build falla.
- **La pantalla** (v1.201) está hecha con Jetpack Compose, con el diseño «noche y oro». Sus capturas de verificación corren con
  Robolectric (`gradle :app:testDebugUnitTest`).

---

## 7. Versiones

| Versión | Qué hace | Se da por buena cuando… |
|---|---|---|
| **1 · Conectar y leer** | Entra al juego, pasa la fila, elige personaje, llega al mapa y se queda conectada. Muestra la ficha del personaje, el catálogo de mapas y la config del bot **tal como llegan**. No cambia nada. | Con la pantalla apagada 1 hora, la bitácora muestra abates llegando del servidor. |
| **2 · Controlar** | Viajar a un mapa, encender/apagar el bot, aplicar una config armada por la app y volver a la anterior. | El bot caza en el mapa que eligió la app con la config de la app. |
| **3 · El cerebro** | Objetivo + build → mapa → config → viaje, en un botón. Sigue la build. Avisos. | Con un objetivo de ítem, la app elige un mapa donde cae y se queda cazando sola. |

---

### Estado (21-nov-2026)

- **v1 probada con el servidor:** entra, llega al mapa y se queda conectada; con el bot encendido el
  personaje subió de nivel 6 a 8 en 4 minutos sin navegador. El login usa la versión de
  `versao-do-cliente.json`; la conexión de personajes queda abierta hasta que el mapa acepta.
- **v2 (esta):** menú de cuatro pestañas (Estado, Cazar, Bot, Bitácora). Encender/apagar el bot;
  «Ir y cazar» viaja (`CZ_RAGIDLE_VIAJAR`) y enciende el bot al llegar; editar modo de ataque
  (`apenas-basico` / `skills-e-basico` / `apenas-skills`), hasta 5 skills, pociones de HP/SP con su %,
  recoger y su distancia, monstruos a evitar; guardar (`aplicar` con `baseRevision`) o volver a la
  primera config vista. «Cazar» recomienda mapas para EXP, zeny o un objeto con el catálogo del
  servidor (tabla `taxaDeExpPorDiferenca`, jugadores por mapa) y los datos de la wiki (`juego.json`).
- **v3 (21-nov):** misiones con botones (Aceptar `iniciar`, Entregar `finalizar`, Abandonar, «Ir a
  cazar»: viaja al mapa del objetivo y ataca solo al monstruo o a los que sueltan el objeto), en
  `CZ_RAGIDLE_MISSAO_ACAO` `{acao, id}` como la ventana del juego; botín de la sesión con su valor al
  NPC; avisos en el teléfono (cae el objeto buscado, muerte, peso ≥70%, 3 min sin objetivo); seguir una
  build de la wiki: con puntos libres sube de a uno (`CZ_STATUS_CHANGE`, espera `ZC_STATUS_CHANGE_ACK`)
  el atributo que más le falta para la fase de su nivel, y las habilidades en el orden de la build
  (`CZ_UPGRADE_SKILLLEVEL`; si el servidor no la sube en 4 s, la salta).
- El aviso `ZC_RAGIDLE_ABATE` no llega sin el menú del bot abierto: los abates salen de
  `diagnostico.sessao.abates`, que la app pide cada minuto.
- **v4 (21-nov): pestaña Equipo.** Lee la mochila de los paquetes del mapa (`0x0b09` normal, 34 bytes;
  `0x0b0a` equipo, 67; `0x0b39` equipo2, 68 con el refino al final; solo `invType` 0) y la mantiene con
  lo recogido, usado, tirado, puesto/quitado (`0x08d0`/`0x08d1`) y refinado (`0x0188`). Por pieza
  puesta: el siguiente refino según `tools.refine` de la wiki (material, zeny, éxito, seguro hasta +N,
  chance de bajar), lo que falta hasta lo seguro y cuánto material ya tienes (bruto 5 = 1). «Ir a
  conseguirlo»: mapas donde cae el material o su bruto, solo «muy fácil»/«parejo» para tu nivel
  (exigentes solo si no hay otro, con aviso; nunca difíciles); el bot ataca solo a los que lo sueltan.

## 8. Fuera de alcance

MVP, comercio, Market, Bazar, compras con RO Cash, chat, grupos y cualquier cosa que compita con
otros jugadores. Tampoco nada para esconderse de la moderación del juego.

---

## 9. Preguntas que responde la versión 1

1. ¿Qué campos tiene la config del bot y cómo se llaman?
2. ¿El catálogo de caza trae drops o solo monstruos y niveles?
3. ¿La cuenta pide PIN de personaje?
4. ¿Cómo se comporta la fila de entrada?
5. ¿Qué pasa si la app y el navegador entran a la vez?
6. ¿El servidor acepta un cliente que no es roBrowser? (Si no, todo el plan cambia.)

---

## Anexo A · Protocolo (leído del cliente el 20-nov-2026)

Cliente: roBrowser (JS + WebGL). Servidor: rAthena con paquetes propios.

**Conexión**
- WebSocket al puente `wss://ws.roclassicidle.com.br`, destino pedido `127.0.0.1:6900` (lo resuelve
  el puente). Paquetes RO binarios, little-endian.
- packetver `20211103` · version `55` · clienttype (langtype) `12` · renewal `true` · sin packetKeys.
- HTTP: `https://api.roclassicidle.com.br`. Assets: `https://assets.roclassicidle.com.br/`.
- Todo va por Cloudflare Tunnel desde la máquina del dueño del juego: las direcciones pueden cambiar.
  Se leen de `https://play.roclassicidle.com.br/Config.local.js` al arrancar, no se fijan en el APK.

**Flujo**
1. Login: `CA_LOGIN` (0x0064): ID(24), Passwd(24, texto plano), Version, clienttype. **Version no es
   el 55 de la config:** es el sello de la compilación del cliente, que cambia con cada actualización
   (`2.0.0-20261120030535` → `2611200305`); con otro, el servidor rechaza con código 5 (visto el
   20-nov). Se lee de `https://play.roclassicidle.com.br/versao-do-cliente.json` (campo `login`) antes
   de cada entrada. Fila propia
   (`CA_RAGIDLE_VOLTAR_A_FILA`, `CA_RAGIDLE_SAIR_DA_FILA`). Latido: `CA_CONNECT_INFO_CHANGED`.
2. Char: `CH_ENTER` (AID, AuthCode, userLevel, Sex, clientType) → `CH_CHARLIST_REQ` →
   `CH_SELECT_CHAR` (CharNum). Latido: `CZ_PING` con AID. Puede pedir PIN (`CH_PINCODE_*`).
3. Mapa: `CZ_ENTER2` (AID, GID, AuthCode, clientTime, Sex). Al cargar: `CZ_NOTIFY_ACTORINIT`.
   Latido: `CZ_REQUEST_TIME2` y `CZ_HBT`; a `PING_LIVE` se responde `CZ_PING_LIVE`. El cliente vigila
   el silencio de la conexión: el servidor espera tráfico.

**Paquetes propios** — marco `[id u16][len u16][JSON utf-8]` salvo los de tamaño fijo.
- Bot: `CZ_RAGIDLE_BOT_ACAO` / `ZC_RAGIDLE_BOT`. JSON `{v:1, requestId, verbo, …}`; verbos `pedir`,
  `ligar`, `desligar`, `aplicar {baseRevision, config}`, `perfil-salvar`, `perfil-aplicar`,
  `retomar-municao`, `menu`. La config vive en el servidor con número de revisión.
- Caza: `CZ_RAGIDLE_CACA_ACAO` (4058) con `{acao: "cacar", mobId}`, `{acao: "catalogo"}`,
  `{acao: "alternar-favorito", mapa}`; `CZ_RAGIDLE_PEDIR_CATALOGO` → `ZC_RAGIDLE_CATALOGO` (4081);
  `CZ_RAGIDLE_PEDIR_MONSTROS` (mapName) → `ZC_RAGIDLE_MONSTROS` (4064).
- Viajar: `CZ_RAGIDLE_VIAJAR` (4082, 18 bytes): mapName(16) con el canal incluido.
- Abate: `ZC_RAGIDLE_ABATE` (10 bytes): GID u32, mobId u32.
- Sueño: `CZ_RAGIDLE_SONO_ACAO` `{acao: "iniciar" | "acordar"}`. Dormir: sin luchar ni morir, 70% de
  la EXP, sin loot, hasta 4 h (8 h VIP).
- Otros: `ZC_RAGIDLE_RELATORIO_OFFLINE` (4092), `ZC_RAGIDLE_CONFIG` (4084), `ZC_RAGIDLE_ADMINS`
  (4048), `CZ_RAGIDLE_DISTRIBUIR`, `CZ_RAGIDLE_APRENDER`.

## Cómo funcionan las misiones (leído del cliente del juego, 21-nov-2026)

**Dos canales.** El viejo (ZC 4077, acciones CZ 4075 `{acao: iniciar|finalizar|abandonar, id}`) y el
nuevo («fio novo»): el viejo trae `fioNovo:1`; el cliente se declara con CZ 4105 `{v:1}` (más
`missoesDoCliente:{estilo, rastreadas}` la primera vez) y desde ahí todo llega por ZC 4111 y las
acciones van por CZ 4110 `{v:1, acao, id}`. Mensajes del 4111 (`tipo`):

| tipo | qué es |
|---|---|
| `estado` (en partes) / `delta` | las tarjetas: misiones con la misma forma del canal viejo; `execucao` {maximo, aceitas, vagas{historia, quadro, degrau}, limites{…}}: cada tipo con sus vagas (Historia 1, tablero 3, Eden 1; la troca de clase, las habilidades, la Jornada, Taekwon, eventos, armas y el Álbum no ocupan). Desde v1.214 la app lee de cada tarjeta `acaoPrincipal` {acao: iniciar\|aceitar\|finalizar\|receber} (sin ella, una `disponivel` no se acepta desde la ventana) y `recusa` («Em recarga: N s», «requer nivel N», sin vaga) |
| `recusa` | {id, motivo}: el servidor rechazó una acción (nivel, vaga, anterior, pausada…) |
| `quadro` / `quadro-delta` | el **tablero**: misiones `oferecida` (acao aceitar) → `em-curso` (atual/total, mapa) → `pronta`, o `recarga` / `em-breve`; id «quadro-N»; se aceptan con `aceitar` y se entregan con `receber`. Cada contrato: `alvoNome` y `mobId` (a quién cazar), `entrega` (`matar-e-entregar`: cazar y después entregar los `itens`; `toque`: llevar el encargo), `itens` [{id, quantidade, tem, nome}], `expBase`, `expClasse`, `premio` {id, quantidade}, `recusa` {motivo: nivel\|ja-aceita\|recarga\|uma-por-vez\|vagas}, `faltaMs`; el título lo arma el cliente («Caçar 20× Rocker e entregar os itens»). Con `vagas` {usadas, max}. «Upar com o Quadro» acepta solo el contrato siguiente cuando se recibe el anterior (v1.214) |
| `historia` / `historia-delta` | la **Historia**: capítulos y pasos `{tipo: cena|missao|cacar|obter, estado: atual|a-seguir|feito, acao: ver-cena|aceitar|receber, atual, total, mapa, cena:{id, vista}, partes:[{rotulo, atual, total}]}`. Sin `atual`: `proximo` {capitulo, nivel} (el siguiente abre en ese nivel); sin `atual` ni `proximo` y el último capítulo `concluido`: el fin. `pausada`: parada por el estilo «Só itens» (v1.214) |
| `cena` | diálogos de una escena `{id, npc, falas, escolha?:{pergunta, opcoes}}`; se pide con `historia-cena {cena}` y se cierra con `historia-cena-vista {cena, opcao?}` |
| `eden` / `eden-delta` | el **Eden** (equipamiento): `graus` 1–4 con `cursos` {id, nome, estado: disponivel/em-andamento/pronta/concluida/bloqueada, objetivos [{id, descricao, mob, mapa, progresso, alvo}] (los de entregar no traen el id del objeto: sale del texto, v1.216), acao {aceitar/receber}, armas [{item, nome}], premio}; aceptar/recibir con el id del curso; si hay varias armas, `receber` lleva `arma` (la elige el jugador); delta {curso, passos [{id, progresso}]} |
| `especiais` (en partes) / `especiais-delta` | **Jornada de Midgard** (`jornada.cartoes`, empieza al cazar un objetivo), **misiones de arma** (`armas`) y **Taekwon** (`taekwon`, acciones por el canal viejo) |
| `album` | el **Álbum de Memorias** (v1.214): `memorias` [{id, tipo: capitulo\|pagina, estado: oculta\|achada\|em-curso\|pronta\|guardada, titulo, dica, atual, total, acao: aceitar\|receber, premio {expBase, expClasse, zeny}}]. Las páginas rasgadas («pagina-rasgada-<monstruo>») caen cazando: cada una es una mini-misión sin vaga (cazar más de ese monstruo; cuenta lo cazado después de aceptarla); `aceitar` y `receber` con su id |
| `marco`, `recompensa`, `falas` | pruebas de clase, aviso de premio y diálogos |

**Estilo.** «aventura» (completo) o «itens» (solo objetos): con «itens» la Historia queda en pausa
(motivo `pausada`). Se cambia con `{acao: estilo, estilo}`. Con la Historia o el Prólogo en su cola, el
piloto lo pasa a «aventura» (v1.215).

**Entregar objetos** (`coletar-N`): el servidor descuenta los objetos al entregar con el botón; no hay
NPC. **Hablar con un NPC** en la Historia son escenas por mensajes, no diálogos de NPC. El cambio de
clase y la segunda profesión (`executavel:false`) los hace el cambio de clase de la app con el Mestre
(v1.185). **Comprar** lo que se entrega: el piloto va a la tienda del NPC que lo vende (v1.213), o lo saca
del armazém si ya lo tienes (v1.215).

**El piloto** (Piloto.kt): acepta, va al mapa del objetivo (o al mapa del catálogo donde cae el objeto),
ataca solo al monstruo del objetivo (`matar-N`, el que suelta el objeto, o el nombrado en el texto:
«Cazar 20 Rocker», «Hornet Hunting»), compra en una tienda lo que se entrega y no conviene cazar (v1.213),
entrega, abre y cierra escenas, y elige la primera opción cuando la escena pregunta (v1.215; antes la
pedía al jugador). Cada tipo con sus vagas, y el rechazo del
servidor se espera en vez de avisar que falta un NPC (v1.214). Sin pasar por el piloto se reciben solos la
Jornada, los contratos listos del tablero y las páginas del Álbum, y se aceptan las páginas que caen (v1.214).

## Autopiloto (v36)

Pestaña **BOT › Autopiloto**, con tres modos: *Apagado*, *Me pregunta* (cada acción con «Hazlo» y aviso) y *Automático*. Calcula cada 5 min y al subir de nivel, en su propio hilo.

| Pieza | Archivo | Qué hace |
|---|---|---|
| Riesgo simulado | `nucleo/Riesgo.kt` | Simula horas de caza abate por abate (azar de golpes, daño, agresivos que se suman, regeneración, pociones) → % de morir por hora; elige poción y umbral más baratos con < 1 %/h. |
| Memoria por mapa | `nucleo/Aprendizaje.kt` | ln(real/calculado) = a(mapa) − k·jugadores; a(mapa) normal-normal desde la calibración; k con todas las medidas; muertes por hora. Explora un mapa sin medir si en lo optimista supera al mejor medido por 10 %; cambia si gana 15 %. |
| Asesor de equipo | `nucleo/Asesor.kt` | Candidatas por clase, nivel, género y lugar (catálogo de la wiki: `locationMask`, `jobs`, `equipLevelMin`); prueba cada una en el motor; horas para pagarse; drops con su tiempo de farmeo. |
| Ruta al 99 | `nucleo/Ruta.kt` | Tramos de niveles con la build (o el reparto actual), HP por clase, EXP de la wiki (`expBase`), mejor mapa de EXP y compras que se pagan. |
| Comprar y ponerse | `nucleo/Tienda.kt` | Fase EQUIPAR: CZ_REQ_WEAR_EQUIP 0x0998 (índice, máscara u32); respuesta ZC_ACK_WEAR_EQUIP_V5 0x0999. Si no lo pone, se descarta para siempre. |
| Volver tras morir | `nucleo/Sesion.kt` | HP 0 → a los 8 s CZ_RESTART 0x00b2 tipo 0 → al revivir, a cazar (a otro mapa si en ese se muere seguido). |

Límites del automático: reserva de zeny, horas máximas para que una compra se pague, nunca quita piezas +5 o con cartas, no refina (luego se agregó el refino automático) ni cambia de clase por su cuenta (desde la v1.158 cambia a la clase de la build que elegiste tú), cambia de mapa como mucho cada 30 min.

## Motor que aprende (v37)

- **Medición real cada 5 min** (Registro.medir, contra el cálculo puro `corregir = false`): ritmo de abates, EXP por abate (con subidas de nivel por la tabla `expBase`), botín por abate (lo recogido a precio del NPC + zeny que cae fuera de la tienda) y pociones por hora.
- **Corrección jerárquica** (`MemoriaDeMapas.factor`): el promedio de todos los mapas, encogido hacia 1, es el punto de partida; lo medido en cada mapa lo mueve. `MotorDeCaza.correccion` la aplica en todos los cálculos (Cazar, autopiloto, equipo, ruta).
- **Viajes a vender** (`MotorDeCaza.viajes`): peso del botín por hora contra lo libre hasta el 70 % y los segundos por viaje medidos en cada mandado → se descuenta el tiempo fuera.
- **Maestrías y buffs** (`Maestrias.kt`): ATK de maestrías después de la DEF, Pericia en Armamento, Ataque Doble, Recuperación de HP; buffs (Rapidez con Dos Manos, Adrenalina, Fuerza Violenta, Manejo Perfecto, Grito de Guerra) solo si el bot los usa y sin contar dos veces el ASPD del servidor.
- El autopiloto viene en **automático**.

## Grupo entre tus cuentas (v38)

BOT › Grupo. Una **cuenta acompañante** se conecta junto con la principal (segunda `Sesion` con su `RedOkHttp`, mismo hilo; estado en `Acompanante`).

| Paquete | Id | Uso |
|---|---|---|
| CZ_RAGIDLE_PEDIR_GRUPO | 4045 | pedir el estado (cada 30 s) |
| ZC_RAGIDLE_GRUPO | 4044 | `{eu:{souLider}, grupo:{membros:[{nome,mapa,online,vivo,ehLider,souEu}], exp, itens}}` |
| CZ_RAGIDLE_GRUPO_ACAO | 4043 | `convidar {nome}`, `chamar`, `responder-chamada {pedido, vai}`, `regras {exp: 0 quien mata · 1 partes iguales}` |
| ZC_RAGIDLE_CHAMADA | 4112 | el líder llama: `{fase:"aberto", pedido, lider, mapa}` |
| CZ_RAGIDLE_LFG_ACAO | 4074 | `{acao:"teleportar"}` lleva al líder |
| CZ_MAKE_GROUP2 / ZC_PARTY_JOIN_REQ / CZ_PARTY_JOIN_REQ_ACK | 0x01e8 / 0x02c6 / 0x02c7 | crear, invitación (GRID + nombre del grupo), aceptar |

`CoordinadorDeGrupo` (lógica pura): el líder crea el grupo con el nombre de su personaje (hasta la v1.267, «RO Idle <nombre>»), invita a tus personajes que falten, pone el reparto de EXP y llama al grupo al cambiar de mapa; un miembro acepta solo invitaciones cuyo nombre lleva al líder o a tus personajes y llamadas de tus personajes, y se teletransporta al líder si caza en otro mapa (cada 3 min como mucho). Como miembro, el autopiloto no cambia de mapa.

## Roles y habilidades según la situación (v39)

`nucleo/Roles.kt`, aplicado por el autopiloto a la principal y al acompañante cada 5 min (y al cambiar de mapa):

- **Rol** (`DecisorDeRoles`): por clase (ids → `SeguirBuild.CLASES`), atributos dominantes y arma. Posturas del bot: `tank`, `melee-dps`, `ranged-dps`, `ranged-buff-ataque`, `ranged-buff`. En grupo: un solo tanque (el de más aguante, si hay a quién proteger o son 3+); apoyo puro solo si alguien más mata; solo, nadie es tanque ni apoyo puro.
- **Habilidad por monstruo** (`HabilidadesPorMonstruo`): `skills.porMonstro[id] = {herdar:false, lista:[{skillId}]}` (lista vacía = golpe normal). Reparte el SP por hora (regeneración menos ~10 % por buff mantenido) a los monstruos donde cada SP ahorra más tiempo.
- **Apoyo** (`ConfigDeRol.apoyos`): curas (`gatilho: hp`, `limiar` 70 apoyo puro / 50), buffs (`manter`), estados (`status`), resucitar (`morto`, solo en grupo); `destino: grupo` con `destinatarios: {modo: todos}` si llega al grupo. Kyrie/Devoción solo si hay tanque. Respeta las entradas que pusiste tú.
- **Curar como ataque** si el mapa tiene ≥30 % de no-muertos. **Preferencia de grupo** `aproximacao`: `avancar` (tanque, cuerpo a cuerpo) o `segurar`.

## Moverse juntos (v40)

- El acompañante sigue al líder apenas este llega a un mapa (`ServicioCaza.sincronizarGrupo`, en cada tic y al cambiar de mapa): con grupo del juego, `irAlLiderYa` (4074, mismo mapa y canal, enciende el bot al llegar); sin grupo, viaja al mapa. No se mueve mientras alguno compra, está muerto o el líder aún viaja.
- Tienda en grupo: cuando la principal sale a una tienda, el acompañante va a la misma (`Registro.planDeTiendaAcompanante`: mismas reglas de venta, pociones por su HP/daño/habilidades, sin volver solo; guarda su config al terminar). Si el acompañante necesita tienda (70 % de peso o < 8 pociones), va todo el grupo.
- Cuentas de fuera: el líder llama al grupo al llegar (`forzarLlamada`), estado del grupo cada 10 s, el miembro se teletransporta al líder cada 25 s si sigue lejos (no si el líder está caído).

## Ruta y mapa en grupo (v41)

- `CazaEnGrupo.rendimiento`: tiempo para matar = HP / suma del daño por segundo de todos; EXP en partes iguales si la diferencia de nivel es ≤ 15 (si no, por daño); el riesgo, el del tanque.
- `RutaDeGrupo.planear`: avanza hasta que el siguiente sube de nivel, proyecta sus atributos con su build y vuelve a elegir mapa cuando alguien sube 3 niveles (el mapa donde el grupo suma más niveles por hora). Dice cuándo llega cada uno al 99.
- Con el acompañante conectado y en el grupo, el autopiloto elige el mapa con el valor del grupo y muestra la ruta del grupo junto a la individual.

## Build por personaje (v42)

- `Preferencias.buildGuardada(personaje)`: clave `build:<nombre>`; `-` = eligió no seguir build. La elección vieja (una para toda la app) pasa al primer personaje que entra.
- Al llegar la ficha de cada sesión (principal y acompañante) se aplica su build; si no tiene nada guardado, `SeguirBuild.mejorPara` elige la de su clase más parecida a sus atributos (coseno) y se guarda.
- BOT › Grupo tiene el selector de build del acompañante; la ruta del grupo usa la build de cada uno.

## Reglas del grupo (v43)

- Crear: como la ventana de grupo del juego, `CZ_RAGIDLE_LFG_ACAO {acao:"criar", privado:true, senha, diferenca:15, nome}`; tras dos intentos sin grupo, `CZ_MAKE_GROUP2`.
- Reglas (`CZ_RAGIDLE_GRUPO_ACAO {acao:"regras", …}`): `exp` 0/1, `itens` 0 quien recoge · 1 bolsa común, `chamaAoViajar` (el juego llama al grupo cuando el líder viaja), `diferenca`. El líder las pide hasta que el estado (4044) las confirma; se anotan `recado`, `problemas` y la confirmación. `ZC_RAGIDLE_LFG_RESULTADO` (4072) se anota.

## Varias cuentas acompañantes (v50)

- Hasta `Acompanantes.MAX` (5) cuentas: credenciales por ranura (`a_` la primera, `a1_`…`a4_`), cada una con su `Sesion`, `RedOkHttp` y estado (`Acompanante(ranura)`), en el mismo hilo.
- Por cada una: seguir al líder, tienda en grupo, config del bot (rol/apoyo/habilidad por monstruo), build propia. Roles, elección de mapa y ruta del grupo cuentan a todos los conectados.
- BOT › Grupo: una ficha por cuenta (agregar/quitar) y la tarjeta de cada acompañante. Estado: una pestaña por personaje conectado.

## Revisión del grupo (v63)

- Canal: el juego no escribe el canal en el nombre de tu propio mapa. `Sesion.mapaConCanal` usa lo que dice el grupo de ti, luego el canal al que viajaste (o el del líder al teletransportarte o ir a su llamada), y si no, el 1.
- Grupo viejo: un acompañante sale del grupo si tu líder no está dentro, aunque él lo mande. El líder sale de un grupo que manda alguien desconectado o ajeno.
- Invitación: se acepta si tu líder la mandó desde la misma app en los últimos 90 s, aunque el grupo tenga otro nombre.
- Al revivir, un acompañante vuelve con el líder (teletransporte a su mapa y canal) en vez de ir por su cuenta.
- No va a la llamada del líder si está en la tienda, volviendo de morir o si el destino es una ciudad. Tampoco lo sigue a una ciudad.
- Encender el bot del acompañante: solo en mapas de caza, sin viajar, y como mucho cada 20 s (antes era un ciclo en la ciudad).
- Roles: en grupo, el Espadachín/Caballero/Cruzado que más aguanta es el tanque. El principal cuenta a los acompañantes conectados como grupo, igual que ellos.
- Pociones: la simulación de riesgo respeta el mínimo del papel (tanque en grupo, 50 %), sin pelearse con él.

## Segunda revisión (v64)

- Viaje que no llega en 60 s: se deja de esperar (antes la sesión quedaba «viajando» y el grupo no se volvía a mover).
- Al morir en grupo con alguien vivo en el mismo lugar, se esperan 25 s antes de pedir volver (el sacerdote puede resucitar). Si te reviven junto al líder, no hay teletransporte.
- Tienda: si un acompañante la necesita y no hay tienda, no se repite cada segundo. Un acompañante pide pociones solo si las gasta (se le vieron más, o el cálculo dice 3 o más por hora) y tiene zeny.
- Acompañantes: sus números llevan lo que suma el equipo («STR extra»…), como los del principal.
- En grupo no se mide el ritmo ni se corrige la memoria de mapas: los demás también matan y la EXP se reparte.
- Caza en grupo: quien solo apoya no suma daño. Al tanque se le restan las curas del grupo en el riesgo (Curar: ((nivel + INT) / 8) × (4 + 8·nv) por cura, como mucho una cada 1,5 s y lo que alcance su SP, al 70 %).
- Mapa en grupo: los candidatos salen de los niveles de todos y se juzgan con el riesgo del grupo, solo entre los que el de menor nivel ya puede abrir. Lo mismo en la ruta de grupo, que además se corta con aviso si nadie gana EXP.

## Tercera revisión del grupo (v65)

- La EXP repartida no se pide cada minuto si tus personajes se llevan más de 15 niveles (el juego no la da). El que no es tuyo no cuenta, porque se le saca del grupo; el aviso de niveles también cuenta solo a los tuyos.
- Invitaciones cada 45 s. No se invita por 10 min a quien el juego dijo que no está en línea.
- «Llamar al grupo al viajar» se vuelve a pedir cada 5 min mientras el juego diga que no.
- La preferencia en el grupo (adelantarse o mantener distancia) se vuelve a mandar cuando cambian los miembros, para el principal y para cada acompañante.
- El bono por miembros que manda el servidor se combina con la tabla del anuncio en vez de reemplazarla.

## Entrada directa al grupo (v66)

- El juego pierde la invitación si llega mientras el acompañante cambia de servidor de mapa, y la deja «pendiente» (las siguientes fallan).
- El líder no invita a quien está viajando o cambiando de servidor (lo anotan las sesiones de la app: `CoordinadorDeGrupo.anotarListo`).
- Si a los 20 s aún falta alguno de los tuyos, el líder le pone contraseña a su grupo (LFG «privacidade»), pide la lista de grupos (4073, `meu.grupoId`) y deja número y contraseña en la app (`CoordinadorDeGrupo.entrada`). El acompañante sin grupo entra directo (LFG «entrar» con `grupoId` y `senha`) cada 30 s.

## Botín para el principal (v68)

- Sin bolsa común («Quem pega, fica»), el objeto es de quien lo recoge: los acompañantes apagan su recogida (`coleta.ligada = false`) y el principal la tiene encendida, así todo el botín termina en él. Con bolsa común, todos recogen.
- Los interruptores de EXP y botín del grupo se guardan y se aplican al tocarlos; el líder pide la regla nueva enseguida.

## Munición (v69)

- Quién: arco → flechas (Arquero, Cazador; Bardo o Bailarina solo si usan arco), revólver/rifle/metralladora/escopeta → balas, lanzagranadas → esferas (`Municion.familia`).
- El bot del juego no compra munición, y cambiar de flecha por elemento es de VIP (sin VIP usa la puesta e ignora al monstruo que no hiere).
- Cada 30 s, para el principal y cada acompañante: elige la que más hiere a los monstruos del mapa (ATK propio + ATK de la munición × tabla de elementos, por cuántos hay; entre las de hasta 8 z) y se la pone si la lleva (CZ_REQ_WEAR_EQUIP en la ranura 0x8000; ZC_EQUIP_ARROW 316 confirma).
- Compra cuando le queda para menos de 20 min (tiros/h = abates/h × golpes, mínimo 50) o cuando lo que lleva hiere menos del 80 % que la buena: lo de 2 h (mínimo 100), sin pasar de un tercio del zeny ni de un cuarto del peso libre. Va a la tienda de munición (la de la plaza de Prontera), vende su botín de paso, compra y se la pone. Como mucho una compra cada 10 min. (v1.148 cambia el zeny, el peso, el ritmo y la espera: ver «El arquero que pasó la noche sin flechas».)

## Recogida del botín (v72)

- La recogida de cada acompañante (sin bolsa común: apagada; con bolsa común: encendida) se revisa cada 15 s aparte del cálculo de roles, que puede no correr (autopiloto apagado, faltan datos). Si queda distinta (por ejemplo, la tienda guardó una config vieja), se corrige y se anota.
- Si su bot está «Recogiendo» con la recogida apagada en la config, se anota una vez cada 10 min: lo hace el juego, no la app.
- Lo comprado en la tienda no cuenta como botín (el juego avisa la compra igual que lo recogido).
- Estado y BOT muestran «Recoge objetos: sí/no» de cada acompañante.

## Botín: lo da el juego a quien mata (v73)

- El juego le da el botín directo a quien mata al monstruo, sin recogerlo del suelo (ThomasLuk «Atacando Jakk» con la recogida apagada juntó 12 Zé-Linterna; el acólito, que no mata, nada). Con «Quem pega, fica» cada uno se queda con lo que mata.
- Sin intercambio entre personajes (es de VIP), el botín no se puede pasar al principal. Se retira lo de la v68 (apagar la recogida de los acompañantes): no lo pasaba y dejaba en el suelo lo que no llega solo. Su recogida vuelve a encenderse y se mantiene encendida.

## Prueba: ignorar el botín en los acompañantes (v74)

- Sin bolsa común, cada acompañante tiene en «Objetos ignorados» (`coleta.ignorar`, hasta 300) lo que sueltan los monstruos de su mapa; con bolsa común, la lista se vacía. Su recogida queda encendida. Si el juego lo respeta, el botín cae al suelo y lo recoge el principal (fuera de pelea, radio 20).
- Diagnóstico cada 5 min en grupo, por personaje: objetos que cayeron al suelo a la vista (ZC_ITEM_FALL_ENTRY 158/2123/2781) y los que le llegaron. Si al acompañante le siguen llegando con la lista puesta y casi nada cae al suelo, el juego se lo da directo al que mata.

## Zeny: solo lo que se vende (v75)

- Revisado: probabilidades (diezmilésimas del servidor), precio de venta al NPC (la mitad del de compra) y reparto por cuántos monstruos de cada uno hay: correctos.
- El fallo: el zeny por hora sumaba todo lo que cae, también lo que la app nunca vende con tus reglas (equipo, cartas, refino, valioso, raro). En moc_fild02, de 34,352 z/h, 26,862 eran Stiletto y Katar guardados.
- Ahora `MotorDeCaza.seVende` (la app la pone con `Registro.seVendeId`, tus reglas de venta) decide: el zeny por hora cuenta lo que se vende y `guardadoHora` lo que se guarda, aparte. Igual en grupo (`guardadoHoraGrupo`).
- El ranking de Cazar respeta los monstruos ignorados en BOT (antes contaba también los que el bot no ataca); el mapa del autopiloto en grupo también.
- La medición del botín real cuenta solo lo que se vende. Lo aprendido de botín se borra una vez (venía con la base vieja y en parte de cazar en grupo).

## Tienda de los acompañantes (v76)

- Los acompañantes no tenían el mapa de casillas (`Sesion.fuenteDeCasillas`): caminaban a ciegas hasta el NPC en tramos cortos y se rendían («no encontré camino hasta el NPC»), sin vender ni comprar. Ahora usan el mismo `CasillasDelJuego` que la principal.

## Pociones del grupo (v77)

- Quien apoya (sacerdote «solo apoyo» o «apoyo y ataque») gasta SP en curar y buffs: compra pociones de SP (`CompraDePociones.spApoyo`: ~8 veces su SP máximo, entre 40 y 150, la más barata) y su bot las tiene en la lista de SP al 30 % (`ConfigDeRol.pocionesSp`); antes la lista quedaba vacía.
- Un acompañante pide tienda con menos de lo de 20 min de pociones de HP (mínimo 8), o si apoya y le quedan menos de 10 de SP. Va él solo (vende, compra y vuelve con el líder); antes iba todo el grupo y solo si el bot de la principal estaba encendido.

## Tamaño de la poción (v78)

- La poción justa para cada personaje cura entre el 12 % y el 40 % de su HP máximo (con el bono de VIT, 2 % por punto) y al menos lo que le pegan en 2 s; entre esas, la de más vida por zeny (`Pociones.rango`). Lo mismo con el SP máximo para las de SP.
- Se usa al comprar (`CompraDePociones.hp`, `spApoyo`) y para el orden de la lista del bot, que toma la primera que tenga (`Pociones.ordenar`: las justas primero, luego las más grandes, al final las chicas).
- El autopiloto no considera las muy chicas para su HP (menos de la mitad de lo mínimo) y ya no pone «su» poción primero: solo la agrega si falta o cambia el %.
- (v79) La de SP para quien usa habilidades de ataque también va por tamaño (`CompraDePociones.spJusta`), y su lista de SP se ordena igual (sin agregarle pociones: las compra si su SP no alcanza para sus habilidades).

## Cazar · MEJORA (v80)

- Cuarta opción en Cazar: los mejores mapas para materiales de mejora de equipo (`Recomendador.materialesMejora`: los de refino, Eden y forja del juego, más Elunium/Oridecon enriquecidos y Carnium/Bradium).
- Por mapa: abates por hora (solos o en grupo) × la parte de cada monstruo (cuántos hay, sin jefes ni ignorados) × la probabilidad de cada material (`materialesPorHora`). Se ordena por lo que valen al NPC por hora y se muestra cuántos de cada uno.

## Probabilidades del Codex (v81)

- La sesión principal pide al Codex del servidor el botín de cada monstruo (CZ 4068 `{acao: especies}`, como el cliente al abrir el Codex) a los 15 s de entrar al mapa, una vez por conexión. Llega en páginas por el ZC 4067 (`v: 4`, `tipo: especies`, `parte`/`partes`/`versao`); `PaginasDelCodex` las junta. Si no contesta en 60 s, abre el Codex (`pedir`), pide y lo cierra (`fechar`); hasta 3 intentos.
- `DropsDelServidor`: con lo que mandó el servidor, `MonstruoInfo.drops` deja de ser la wiki (queda en `dropsWiki`) en todos los cálculos: zeny por hora, lo que se guarda, peso y viajes, objeto por hora, materiales de mejora y la mejor probabilidad del buscador. Lo «raro» (sin probabilidad publicada, como las cartas) se queda con la estimación de la wiki.
- «Dónde cae» de cada objeto (`Objeto.dondeCae`, lo de «CAE EN» y «más deja») se rehace con la población de cada mapa por la probabilidad del servidor; lo raro se queda como lo tenía la wiki.
- Se guarda en el teléfono (`codex-botin.json`) y se carga al abrir la app y al conectar, antes de que llegue el nuevo. Las cachés (rendimiento del mapa, Cazar, probabilidades, venta por mapa) se rehacen con `DropsDelServidor.version`.
- En el registro: cuántos monstruos llegaron y los objetos que cambian más de 1,5 veces contra la wiki (los 3 de mayor diferencia). Si cambió contra lo guardado, el autopiloto vuelve a revisar el mapa.

## Pase de batalla con el grupo (v82)

- El pase de batalla del juego viene con la temporada: se pide con CZ 4026 `{acao: pedir, base: rev}` y llega por el ZC 4027, completo (v 2 o 3, con `rev`) o con lo que cambió (v 4: `de`, `rev`, `trocas` = [[camino], valor], como `aplicarParcialDaTemporada` del cliente). Si el cambio no encaja con lo que tengo, se pide entero. `TemporadaDelServidor` lo guarda y `EstadoDelPase` lee `passe`: nivel, premios listos, y las misiones diarias y semanales (`objetivos`: `mobId`, `alvo`, `progresso`, `concluido`, `paga`).
- Interruptor en BOT › Pase de batalla. Encendido, la principal y cada acompañante piden su pase cada minuto (`Sesion.quierePase`).
- `PilotoDelPase.elegir`: junta las misiones de matar de todos los personajes conectados que cazan juntos, sin terminar, que suman XP (`paga`), sin jefes. Un monstruo a la vez: se sigue con el actual mientras alguien lo necesite; si no, el que más personajes necesitan, luego el de alguna diaria, luego el que menos falta.
- `PilotoDelPase.mapaPara`: los mapas donde aparece (catálogo del servidor y wiki) que el de menor nivel del grupo ya abre; se simula cazando solo a ese monstruo (los demás ignorados): en grupo `CazaEnGrupo`, solo `MotorDeCaza`. Gana el que más abates por hora da con riesgo hasta «con pociones». Sin ninguno seguro, ese monstruo se descarta (se vuelve a probar al subir de nivel).
- El líder viaja con su config de papel y los demás monstruos ignorados (los acompañantes copian los ignorados de la principal y lo siguen). Mientras tanto el autopiloto no cambia de mapa, y sus cambios de papel conservan los ignorados de ese momento.
- Al terminar (o al apagarlo), los monstruos ignorados vuelven a como estaban antes (`pase_evitar`), aviso, y el autopiloto vuelve a elegir mapa. Si estás en el grupo de otro líder o con el piloto de misiones encendido, espera.
- La pantalla muestra, por personaje, el nivel del pase, las misiones con su avance y los premios listos para recoger en el juego.

## Líder en el navegador: el acompañante entra solo y repone pociones (26-nov-2026)

Para jugar tu principal en el navegador y dejar en la app, por ejemplo, a tu sacerdote de apoyo («Conectar acompañantes · líder en navegador» en Estado; «Solo apoyo» en BOT).

- **Entrar al grupo de tu líder.** El juego no dice quién invita, solo el nombre del grupo (ZC_PARTY_JOIN_REQ 0x02c6). Antes solo se aceptaba si el nombre llevaba el de tu líder (es lo que pone el juego si el grupo se crea sin nombre). Ahora, sin grupo, el acompañante pide cada 30 s la lista de grupos del juego (CZ 4074 `{acao: listar}` → ZC 4073 `grupos[]`: `grupoId`, `nome`, `liderNome`, `privado`, `anunciado`, `membros[].nome`, comprobado con el cliente 2.0.0-20261124) y busca el de tu líder (`GrupoDeLaLista`, `CoordinadorDeGrupo.alVerGrupos`):
  - Público: entra directo, como «Entrar no grupo» (`{acao: entrar, grupoId}`, sin contraseña). Cada 30 s; tras 3 intentos sin entrar, cada 5 min; si el juego lo rechaza por nivel, espera 5 min.
  - Privado o cerrado: avisa (cada 10 min) que lo invites. Su invitación se acepta aunque el grupo se llame como sea, porque su nombre está en la lista.
  - Una invitación de un grupo cuyo nombre no lleva el de tu líder no se contesta enseguida: se pide la lista y se acepta si es la del grupo de tu líder; si no llega en 5 s o no es la suya, se rechaza. Si entra a un grupo donde no está tu líder, sale (como antes).
- **Tienda.** Sin la principal en la app, la revisión de tienda de los acompañantes no corría (dependía de la sesión principal): un sacerdote de apoyo se quedaba sin pociones de SP. Ahora cada acompañante va solo a la tienda cuando le hace falta (como mucho cada 10 min, con su bot encendido) y su coordinador lo devuelve con tu líder.

## Revisión de habilidades y equipo automático (26-nov-2026)

- **Habilidades de ataque (regresión).** `HabilidadesPorMonstruo` reparte el SP que regenera el personaje entre los monstruos donde la habilidad más tiempo ahorra por punto de SP. Un cambio posterior a la v82 dejó de dar la habilidad al monstruo cuyo gasto ya no cabía en el presupuesto; si la mejor opción ya costaba más de lo que regenera (lo normal con INT baja), ningún monstruo tenía habilidad y quedaba en `apenas-basico`. Comprobado: espadachín nivel 45, INT 1, 150 de SP, Golpe Fuerte 10, en moc_fild02, moc_fild12 y pay_dun00 daba «no queda presupuesto de SP para atacar». Vuelve el reparto de antes: del más rentable al menos rentable hasta gastar el presupuesto, y el último entra aunque no alcance para todos sus encuentros (con `skills-e-basico` el bot la usa mientras tenga SP). Prueba: `PresupuestoSpTest`.
- **Destino de los apoyos.** Como el cliente (`destinosDaSkill`): «grupo» solo si el juego anuncia la habilidad para el grupo (`alcancaGrupo` o `soGrupo`); si el juego la describe, su dato manda sobre la tabla propia (antes la tabla podía forzar «grupo», p. ej. Angelus, y el servidor podía rechazar la config entera). Lo que es solo para otro del grupo (`soGrupo`) no se pone sin grupo. Si aun así el servidor rechaza el destino «grupo» de una entrada, se aprende y esa habilidad va al propio personaje (`RechazosConfig`), en vez de dejar bloqueada la config. Un error de nivel sigue sin quitar la habilidad. Prueba: `ApoyoDestinoTest`.
- **Equipo automático: por qué no actúa.** El panel de «Progresión inteligente de equipo» muestra la razón de la última revisión: modo del autopiloto, pase de batalla o piloto de misiones activos, conexión aún no estable, alguien comprando o viajando, o por personaje (no está en tu mapa, HP bajo el 70 %, espera de 30 min entre mejoras o de 24 h por objeto, reserva de zeny, peso). Las reglas no cambian.
- **Mejora automática (refino y purificación):** sigue apagada en el código (`DirectorDeEquipo.forjaAutomaticaValidada = false`): nunca se validó contra el servidor real (gasta zeny y minerales; un fallo puede bajar el refino).

## Paquetes nuevos del juego: sin reconectar en ciclo (26-nov-2026)

- El juego se actualizó (cliente 2.0.0-20261125123353, versión 2611251233) con cuatro paquetes propios nuevos, todos de tamaño variable: 0x1018, 0x1019 (ZC_RAGIDLE_FAMILIA), 0x101a y 0x101b (ZC_RAGIDLE_ALBUM). El servidor manda 0x101b al entrar al mapa; la app no lo conocía y, desde que un cambio posterior a la v82 la hizo reconectar ante cualquier paquete desconocido, entraba en un ciclo: «Paquete desconocido 0x101b… encuadre perdido; reconecto», y nunca pasaba de ahí.
- Tabla de tamaños regenerada con `herramientas/generar-tamanos.py` sobre el cliente actual (1709 paquetes).
- Un paquete propio del juego (0x0FA0–0x10FF) que la tabla aún no traiga se salta por su largo (`[id][largo][JSON]`), sin interpretarlo, si trae un JSON completo o si el largo cuadra con el paquete que sigue. Así la próxima actualización no tumba la conexión.
- Un paquete desconocido de verdad hace lo del cliente (`processarPacotes`): se descarta el resto del bloque y se sigue. Lo económico (tienda, equipo, munición) espera 60 s de flujo confiable. Solo con 10 desconocidos en un minuto se reconecta, como mucho cada 10 min.

## El bot del juego bien usado y los cálculos del motor oficial (26-nov-2026)

Pedido: «Necesito que mejores todo, los cálculos, automatización, que las habilidades funcionen correctamente».

**Habilidades y apoyo: se usa todo lo que el servidor dice de cada habilidad**
- Del estado del bot ahora se leen: las armas con las que sale cada habilidad, contra qué sirve (solo no-muertos…), si es opcional, qué combo o estado pide, si deja elegir destinatario; los miembros del grupo, los límites (5 de ataque, 64 de apoyo), lo que le falta para usarla (`faltas`: gema, SP, nivel) y los avisos al aplicar la config.
- Apoyo: el bot recorre la lista en orden, así que va por prioridad (curar, revivir, limpiar y después los buffs del más al menos importante), lo nuestro primero y lo que puso el jugador a mano después. Los buffs que dejan elegir destinatario van dirigidos: Kyrie y Assumptio al tanque (o al líder si juega en el navegador), Agilidad a los que pegan, Impositio a los físicos, Suffragium solo a magos.
- Reserva de SP: con el SP al 25 % o menos apaga los buffs prescindibles para no quedarse sin curar; los vuelve a prender al 50 %.
- Ataque: una rotación de hasta 5 habilidades con «preferir la que más daña» (el bot prueba cada una y se queda con la que más hiere a ese monstruo), además de la lista por monstruo. No pone una habilidad que el servidor dice que no sale con el arma puesta. Pistolero: Cara o Cruz se prende si alguna habilidad de la lista gasta monedas.
- Avisos en Estado y en el diagnóstico: «Le falta: …» y «No va a salir: …». La misma config no se reenvía más de 3 veces seguidas.

**Datos oficiales** (`herramientas/wiki-oficial.py CARPETA`, con los JSON que sirve el propio juego)
- 89 monstruos corregidos (el ATK con separador de miles «1.145 ~ 1.585» se leía 1–585), 37 monstruos, 87 objetos y 20 mapas de caza nuevos.
- 117 habilidades de ataque con la % y los golpes oficiales por nivel, el ajuste final del juego (Ráfaga de Flechas ×0,85, Acorde Arrollador ×1,3), la espera y la recarga de la tabla del motor, y el **balance por clase** del juego (74 habilidades: Crux Divinum ×2 con Cruzado, Hojas Destructoras ×2 con Asesino, Golpe Fulminante ×1,75 con Caballero, Lanzas ×1,25 con Brujo…). Impacto de Tyr pega dos veces.

**Fórmulas: las del motor de combate del juego** (el de su calculadora oficial, que corre aquí en Node; `MotorRealTest` compara la app contra sus resultados con 3 % de margen)
- ATK: (corregido en la sección siguiente) la v129 tomó de la calculadora que el arma venía a la izquierda; el servidor la manda a la derecha, junto con el refino.
- Defensa por VIT de un monstruo: VIT + azar (0 a (VIT/20)² − 1), no la de un jugador. La app sobrestimaba el golpe del 10 al 35 %.
- Precisión: llega al 100 % (antes se cortaba en 95 %).
- Velocidad: cada golpe lleva un bono del juego que la ventana de estado no muestra (10 % más rápido; 30 % Taekwon y Gladiador Estelar; nada Pistolero, Ninja y Espiritualista). Intervalo = 2 × retraso × 0,9.
- A distancia (arco y armas de fuego): el mínimo del arma es mínimo × máximo / 100 y cada golpe suma la munición (0 a ATK − 1). ATK de munición corregido: Bala 10, Flecha de Caza 35, esferas 50, flechas de estado 1.
- Crítico de la rama del Ladrón ×1,5; el Aprendiz pega el doble.
- Habilidades: la % va antes de la DEF, y el refino y la maestría se suman una vez por golpe. Magia: MDEF en % y luego INT + VIT/2.
- Tiempo de una habilidad: el lanzamiento es el 60 % del clásico y se anula con DEX 130 (Sacerdote ×0,7, Sumo Sacerdote ×0,8, Sabio ×0,9); la recarga propia dura el 80 %; sin espera se usa cada «retraso del golpe + 0,1 s» (Golpe Fulminante 0,53 s, antes 0,96); y mientras espera, el bot mete golpes normales (Lanzas de Fuego 10: un uso cada 2,31 s con 2 golpes en medio). Coincide al centésimo con el motor en 13 de las 14 habilidades medidas (la otra, Blitz Beat, está abajo).
- Lo aprendido cazando (correcciones por mapa y la calibración general) se borra una vez: eran correcciones sobre las fórmulas viejas.

**Qué no se pudo comprobar aquí**
- Todo lo anterior está comprobado contra el motor de la calculadora del juego, no contra el servidor en vivo. Las formas nuevas de la config del bot (destinatarios, «preferir la que más daña», apagar buffs con poco SP) salen del cliente del 25-nov y no se han visto funcionar en vivo.
- Con buffs de velocidad puestos el bono real es algo mayor que el 10 % (no se modela). Blitz Beat da 1,07 s por uso en el motor y 1,13 en la app.
- El refino automático sigue apagado (`forjaAutomaticaValidada = false`) hasta hacer una prueba supervisada.

## Lo que mostró el primer diagnóstico de la v1.129 (26-nov-2026)

Diagnóstico del grupo (Cruzado, Sacerdote, Asesino, Pistolero) cazando para el pase en gef_fild04 tras venir de gl_prison.

- **Pistolero: el servidor rechazaba su config entera** («config-invalida · justiceiro.panico · esperava verdadeiro ou falso», y lo mismo con `resistenciaFinal`, `aumentarPrecisao` y `ataqueGatling`). Cuando no había ataques de moneda, la app mandaba `justiceiro` sin esos cuatro interruptores. Ahora van siempre como verdadero/falso (lo que el jugador encendió se respeta). Consecuencia que se arregla con esto: se quedaba con la config vieja, sin el filtro de monstruos del pase («filtros incorrectos», mataba 64 de otra especie y le quitaba Chonchon al que tenía la misión).
- **ATK del servidor: error de la v129.** El servidor manda a la izquierda solo el ATK de los atributos y a la derecha el arma con su refino (el Cruzado llegó con «116 + 160»). La calculadora del juego lo pinta al revés y la v129 la siguió: dejaba el ATK de atributos en 0 y las habilidades calculadas muy por debajo. Vuelve a separarse como manda el servidor; las fórmulas (defensa de monstruo, velocidad, tiempos, balance por clase) no cambian y `MotorRealTest` sigue coincidiendo con el motor. Lo aprendido por mapa durante la v129 se borra otra vez.
- **Apoyos que no se mantienen solos** (`CatalogoDeApoyo.NO_AUTOMATICOS`): esconderse (Esconderijo, Furtividade, Chase Walk), revelar (Revelação, Sight) y Santuario (gasta una Gema Azul cada vez). El juego los ofrece como «apoyo» y la app los ponía en «mantener»: el Asesino quedaba con Furtividade y pasó 185 s escondido; el Sacerdote, con Revelação y Santuário. Si ya estaban en la lista, salen.
- **Envenenar Arma (y los demás encantos de arma) solo donde ayudan** (`Encantos`): cambian el elemento de todos los golpes físicos de quien los recibe. Se mantiene si en ese mapa rinde al menos un 5 % más que neutro, promediando por cuántos hay de cada monstruo que se caza. En gl_prison (no-muertos) el Asesino sacó 0 en 14 de 39 golpes y cien de daño en el resto; contra Chonchon (viento) sí conviene (+25 %).
- **«El servidor no deja la config igual»**: el diagnóstico técnico mostró por qué. En el Pistolero era la config rechazada de arriba. En el Asesino, el servidor guardó Furtividade con el momento «entre-alvos» en vez de «mantener»: la app lo veía distinto y lo reenviaba cada minuto. Ahora ese cambio de momento (`entre-alvos`, `parado-lutando`, `contra-mvp`) no cuenta como diferencia; tras cada envío se esperan 20 s antes de juzgar, y si a los 3 intentos algo sigue distinto, el aviso dice qué parte (`ConfigDeRol.diferencias`: «cazar: tiene false y se pidió true»…).
- **Tocaia no se elige sola** (`ReglasHabilidades.pidenEsconderse`): solo sale estando escondido. En gl_prison el Asesino dio 40 Tocaias de nivel 2 y ningún golpe normal ni Hojas Destructoras.

**Confirmado en vivo con este diagnóstico**
- El servidor acepta y guarda los buffs dirigidos (`destinatarios` con `modo: nominal`): Agilidad e Impositio a los tres que pegan y Kyrie solo al Cruzado. También guarda `preferirMaisDano`.
- Crux Divinum 10 del Cruzado dio 4.532 de media por uso en gl_prison (máx 5.664), en línea con el ×2 de la tabla de balance.

**Sin tocar, para mirar con el próximo diagnóstico**
- El Asesino no pegó en gef_fild04: los Chonchon mueren de un golpe a distancia antes de que llegue, y venía escondido de la config anterior. Hay que ver si pega ya sin Furtividade ni Tocaia.
- El golpe real del Cruzado contra Chonchon (353 de media con los buffs del Sacerdote y el veneno del Asesino) no se puede comparar con el cálculo sin saber qué buffs tenía cuando el servidor mandó su ATK.

## Mapas donde entra todo el grupo, y el ATK del servidor bien leído (26-nov-2026)

Diagnóstico de la v1.131: el líder (Nv 65) solo en Santuario de Rachel 3 con 3 de SP y gastando pociones, el Sacerdote (64) en gl_step, «elegibles 1 de 4». Y el aviso «en la ventana Cazar propone mapas donde algunos no pueden entrar».

- **Los mapas abren por nivel de base** (ra_san03 en el 65, gl_sew02 en el 56) y el juego no deja pasar al que no llega. La app filtraba por «el de menor nivel», pero solo entre los acompañantes que en ese instante estaban en el mismo mapa que el líder, vivos y en línea: bastaba que uno se atrasara para que dejara de contar y se eligiera un mapa cerrado para él; después ya nunca volvía a contar. La pestaña Cazar ni siquiera eso: usaba el nivel del líder.
  - `AccesoDelGrupo.nivel`: el menor entre el líder, los acompañantes conectados (estén donde estén) y los del grupo del juego en línea. Lo usan el autopiloto (solo y en grupo) y la pestaña Cazar (`Recomendador.sugerir(nivelDeAcceso)`), que además dice quién limita: «Solo mapas donde entra todo el grupo: Stravline es nivel 55…».
  - Si el líder ya está en un mapa cerrado para alguien, cambia sin esperar los 15 min de exploración.
- **ATK del servidor: la v129 tenía razón y la v131 lo dio vuelta por error.** La línea «ATK 116+160» del diagnóstico no eran los dos números del servidor sino la separación ya hecha por la app (116 de atributos + 160 de arma); el servidor manda 276 a la izquierda (atributos + arma) y el refino a la derecha, como la calculadora. La v131 dejaba 276 como ATK fijo y el arma en 0: el golpe salía ~20 % de más y los mapas parecían más fáciles. Vuelve la separación de la v129, con una comprobación por si llegara al revés (quitada el arma tiene que quedar algo parecido al ATK de los atributos). El diagnóstico ahora escribe las tres partes y, aparte, lo que manda el servidor. Lo aprendido por mapa se borra una vez más.
- **Lista general de ataque**: sin recarga propia, la mejor habilidad está siempre lista; con 5 en la lista y «preferir la que más daña» el bot las probaba todas contra cada monstruo (8 Escudos Bumerán de 250 teniendo Crux Divinum de 2.200) y se quedaba sin SP. Ahora lleva la mejor; más solo para llenar su recarga, y una de otro elemento por si la primera no hiere.
- **Pantalla de habilidades del acompañante**: lo que está fuera del bot a propósito dice por qué (`CatalogoDeApoyo.porQueNoVa`: Santuario gasta gema, Revelación gasta SP, Suffragium solo para magos, monedas…) y las pasivas salen como pasivas con la lista del motor del juego (88; antes una lista corta a mano dejaba las del Pistolero como «sin uso en el bot»).

**Confirmado en vivo**: la config del Pistolero ya se guarda (v131) y usa Ráfaga Certera contra la Señora Orc.

## Build de rifle rehecha con el motor del juego (26-nov-2026)

Pedido: investigar a fondo las builds de Pistolero y la que más daño hace a distancia, sin partir del arma actual; después «ingresa una build de rifle».

**Investigación** (motor de combate de la calculadora del juego, en Node; scripts fuera del repo): las 21 armas de fuego, cada tipo con su mejor reparto de atributos buscado aparte, a los niveles 70, 85 y 99, solo, con sacerdote y con pociones azules; refino +0, seguro y +10; cartas y balas; y del 30 al 65 cada revólver y rifle disponible.
- Rastrear el Objetivo (Tracking) pega 2.400 % del ATK (el juego lo duplica para el Pistolero), dura 1,8 s fijos (no lo baja la DEX ni lo corta un golpe: la calculadora marca el lanzamiento del jugador como firme) y gasta 1 bala; con revólver también sale.
- Nivel 99 con sacerdote (sin / con pociones): Carabina +5 1.624 / 6.050 · Rifle de Alcance 1.524 / 5.710 · Rifle Calibre 12 1.434 / 5.473 · Desbravadora 1.301 / 5.813 · Leão-de-Chácara 1.029 / 3.385 · Retalhadora (Gatling) 747 · Inferno 352. El mismo orden al 70 y al 85.
- Antes del 70, el Ciclone de tienda empata o le gana al revólver de tienda (+30 % al 30, empate del 40 al 60, +5 % al 65); solo la Garrison (drop) o el Revólver III del Edén sacan ~10 %, y con pociones el revólver (Ráfaga instantánea) saca 5–40 %.
- Con 2 Cartas Esqueleto Arqueiro (+10 % a distancia cada una; caen 1 de cada 20.000): Rifle Calibre 12 [2] 1.720 con sacerdote, Desbravadora [2] 6.975 con pociones. La bala Sanguinária suma ~2 %.
- INT: sin pociones, la mitad del nivel en INT rinde hasta un 29 % más que todo a DEX; con pociones la DEX pura gana ~8 %. AGI no suma con Tracking hasta el 85.

**Build `justiceiro-rifle`** (mismo id, para que siga donde ya estaba elegida; ahora es la «recomendada»):
- Atributos por fase (fin de fase): 25 → DEX 43 INT 8 · 39 → DEX 57 INT 20 · 55 → DEX 77 INT 28 · 70 → DEX 96 INT 35 · 85 → DEX 99 INT 60 AGI 30 · 99 → DEX 99 INT 90 AGI 30 VIT 14. STR y LUK 1.
- Habilidades: Ataque Concentrado 5 → Rastrear el Objetivo 10 → Ataque Concentrado 10 → Ojos de Serpiente 10 → Cara o Cruz 4 → Aumentar Precisión 1 → Cara o Cruz 5 → Herir Objetivo 5; al final (67 de 69 puntos) Reacción en Cadena 3, Ráfaga 7, Desperado 5 y Ataque Gatling 10 solo como requisitos de Resistencia Final, que se enciende a mano. La vieja gastaba 10 puntos en Reacción en Cadena y 5 en Ráfaga (no sirven con rifle), dejaba la DEX en 77 hasta el 70 y ponía AGI 33–45: la nueva rinde un 6–22 % más sin pociones y hasta un 26 % más con pociones.
- Equipo: Pistola de Seis Tiros (10–23), Ciclone +6 de tienda (24–69; Crepúsculo si se consigue), Carabina +5 de tienda (70–99). Cartas: Esqueleto Arqueiro, Zerom, Andre.
- «Revólver híbrido» deja de llamarse recomendado.

**Aumentar Precisión** (+4 AGI, +4 DEX, +20 de precisión por 4 monedas; +7 % con Tracking): la app la dejaba siempre apagada. Ahora, si el Pistolero la aprendió, tiene Cara o Cruz 4 o más y ninguna habilidad de la lista gasta monedas (Ataque Triple), enciende Cara o Cruz (mantener 4 monedas) y la postura `aumentarPrecisao`. Con Ataque Triple, las monedas siguen siendo para él.

**Sin comprobar en vivo**: los números son del motor de la calculadora; en grupo un Tracking puede perderse si otro mata al monstruo durante la carga de 1,8 s, y eso el motor no lo mide.

## Automatización completa: mapas, compras, refino y purificación (26-nov-2026)

Pedido: «quiero que elija mapas automáticamente, compre sus ítems, refine etc».

**Lo que ya hacía solo y se confirma** (modo «Automático»): cada 5 min aplica primero la config de combate, después el director de equipo y, si nada de eso actuó, el cambio de mapa (como mucho uno cada 30 min, no si el piloto de misiones o el pase deciden, ni si estás en el grupo de otro líder). Vende el botín y repone pociones y munición sola.
- `Autopiloto.textoMapa()`: una frase en «Lo que conviene ahora» y en el diagnóstico que dice qué mapa conviene, si cambia solo y en cuánto, o por qué no (el piloto, el pase, el líder, midiendo el mapa, «me quedo aquí — …»). El diagnóstico suma el modo del autopiloto y la última acción del director de equipo.

**Velocidad de ataque por clase.** El juego arranca la cuenta del retraso de cada golpe desde una tabla por clase y tipo de arma (job_aspd del motor de la calculadora: un Cruzado con espada de una mano parte de 500, un Sacerdote con maza de 600); la app usaba una tabla genérica (700 para ambos) y le faltaban las armas de fuego (contaba 700 para la escopeta, que es 1.500). `Luchador.amotionBase(clase, tipo)` trae las 46 clases; la usan la estimación sin ASPD del servidor, la proyección de equipo (`Proyeccion.subir/conPieza`), las maestrías y los buffs. Al cambiar de arma de cuerpo a cuerpo a distancia (o al revés) el ATK de atributos sale de la otra cuenta (DEX en vez de FUE), y la munición puesta solo cuenta si el arma nueva usa la misma.

**Compras: el arma que pide la build.** El director solo miraba armas del mismo tipo que la puesta, así que un Pistolero con build de rifle y revólver nunca pasaba al rifle. Ahora, si el arma puesta no es del tipo de la build, también prueba las de ese tipo (`DirectorDeEquipo.evaluar(…, aprendidas)`): las proyecta con todas las habilidades aprendidas, porque con otra arma sirven otras (Rastrear el Objetivo con rifle; Ráfaga y Desperado solo con revólver), y compra si rinde más con las mismas reglas de siempre (reserva, ≤ ¼ del zeny, se paga en las horas configuradas, tienda de la plaza de Prontera). Solo en ese caso se puede dejar un arma identificada por referencia externa, como los revólveres del Edén (`reemplazoSeguro(…, cambioDeBuild)`); la vieja queda en la mochila. Después del cambio la config de combate se recalcula sola con el arma nueva. En la prueba con los números de Stravline (nivel 55, AGI 52, DEX 61, Rastrear aprendido) elige el Ciclone de la plaza (35.000 z) en lugar del Revólver II del Edén.

**Refino seguro y purificación, encendidos** (`DirectorDeEquipo.forjaAutomaticaValidada = true`). Protocolo comprobado contra el cliente 2.0.0-20261125: Hollgrehenn (plaza de Prontera 163,193, dato de la tabla de refino) abre la forja con 2720; se elige la pieza con 2721; el servidor manda la lista (2722) y la ficha (4051, motivo `pode`, tasa 10000 = 100 %); se refina con 2723 y el resultado llega en 392. Motivos de rechazo del cliente: `esta-vestida` («Tire a peça para poder refinar»), `no-teto`, `nao-refinavel`, `em-pilha`. Por eso la pieza se quita antes y se vuelve a poner.
- `MandadoDeRefino`: pausa el bot, viaja a Prontera, camina hacia la plaza si no ve al refinador, se quita la pieza, y en la misma visita sube todos los niveles de 100 % que alcancen (`PlanDeRefino.siguiente`: armadura hasta +4; arma de nivel 1/2/3/4 hasta +7/+6/+5/+4), cada uno solo con una ficha del servidor que coincide con el paso planeado (una ficha atrasada no cuenta) y sin repetir un pedido sin respuesta. Después cierra la forja, se pone la pieza (hasta 3 pedidos) y vuelve a cazar. Si algo no se confirma vuelve a cazar sin gastar; si no logra ponerse la pieza, el combate espera y sigue solo cuando te la pones.
- Presupuesto por paso: lo que sobra sobre la reserva y nunca más de ¼ del zeny (el que apoya: 10 %, hasta 25.000, y no refina armas). El Oridecon y el Elunium «de la Cuenta» valen como los comunes (el servidor los gasta primero).
- `MandadoDePurificacion` (Dietrich, opción «Purificar tudo»): solo cuando un refino necesita el mineral puro; tras elegir sigue el diálogo (le da «siguiente», nunca elige otra opción) y confirma por inventario.
- Ritmo: una visita a la forja cada 10 min como mucho; el mismo nivel de la misma pieza, una vez al día. Los materiales no se venden en ninguna tienda: salen de lo que cae cazando.

**No se hace solo, a propósito**: insertar cartas (irreversible) y refinar por encima de lo seguro (puede bajar de nivel).

**Sin comprobar en vivo**: la primera visita real a la forja y a Dietrich (lo verificado es el protocolo contra el cliente y el flujo en pruebas), y la compra del rifle con los números reales de Stravline.

## Jugar a mano en el navegador (26-nov-2026)

Pedido: «una opción para que de la misma aplicación se abra el navegador para ver en vivo y controlar manualmente a cada personaje… suspender el bot para moverme, aceptar misiones o modificar»; elegido «jugar a mano», «así si tengo otra conectada como soporte, puedo verla».

**Lo que pone el juego**: una cuenta solo puede estar conectada en un lugar; la que entra última saca a la otra con `SC_NOTIFY_BAN` código 2 (mensaje 5 del cliente). El bot que caza es del servidor y sigue cazando sin nadie conectado («sesión desatendida», con tope de tiempo; lo dice el «relatório offline» del cliente). Así que la app suelta al personaje (con `CZ_REQ_DISCONNECT`, para que el navegador entre ya) y no lo reconecta hasta que se lo pidas.
- Botón «Jugar a mano: <personaje>» en Estado, para la principal y para cada acompañante. Avisa qué pasa y con qué cuenta entrar, suelta solo a ese personaje y abre play.roclassicidle.com.br en el navegador.
- La principal a mano: si hay acompañantes, la app pasa en caliente al modo «líder en navegador» (siguen con la app, la siguen como líder y la apoyan); sin acompañantes, la app se detiene.
- Un acompañante a mano: la principal y los demás siguen con la app.
- Panel «A mano en el navegador» con «Volver al automático» por personaje: la app lo reconecta (si sigue abierto en el navegador, el juego lo saca de allí) y retoma; la principal vuelve con su autopiloto (ahora siempre programado; sin principal no hace nada). «Conectar» retoma a todos.
- Si entras al navegador con un personaje sin tocar el botón, la app lo detecta (código 2) y lo deja a mano en vez de detenerse toda (antes, si era la principal, se paraban también los acompañantes).
- El código 8 («la cuenta seguía conectada») ahora se reintenta: pasa al volver al automático mientras el navegador todavía la tiene.
- Lo que está a mano se guarda (`Preferencias.aMano`): si Android reinicia el servicio, no le quita el personaje al navegador.
- Mientras está a mano, la app no le cambia mapa, config, compras ni refino; su bot del servidor sigue con la config que le dejó la app hasta que lo pauses en el navegador.

**Sin comprobar en vivo**: el cambio en caliente a «líder en navegador» con los acompañantes ya conectados (lo comprobado es la sesión en pruebas: código 2 sin reintento, código 8 con reintento, aviso de salida al soltar).

## Álbum de Cartas (26-nov-2026)

Pedido: «al parecer ya no es necesario ponerlas en armas o armaduras» (anuncio del 24-nov: el álbum llega el 25-nov; cada carta registrada da su bono a todos los personajes de la cuenta, para siempre; 414 cartas; con 50, el título Colecionador de Cartas).

**Protocolo** (cliente 2.0.0-20261125): CZ 4122 / ZC 4123, `[id][largo][JSON]` con `v:1`.
- Del servidor (`tipo`): `oi` (el álbum está; registradas), `catalogo` (en partes `de`/`parte`/`versao`: id, nombre, rareza `comum`/mini jefe/`mvp`, bono `{tipo, valor}`), `estado` (tras «abrir»: registradas, en la mochila, bloqueadas —`travada`, `presa-ao-personagem`, `unica`—, bonos sumados e hitos `{cartas, estado, premio}`) y `resultado` (`acao`, `pedido`, `ok`, `registradas`, `recusas`, `causa`).
- Pedidos: «abrir», «fechar», «catalogo», «registrarVarias» (`itemIds`, hasta 30, con `pedido`) y «resgatar» (`marco`). El servidor rechaza si hay almacén, tienda o intercambio abiertos, si el personaje está muerto o si la carta está trabada o es del personaje (`recusas`); «freio» = esperar.
- Registrar gasta 1 unidad de la mochila y no se deshace. El bono de cada carta en el álbum es el que dice el servidor (no necesariamente el de encajarla).

**Lo que hace la app** (`AlbumDeCartas`, `Sesion.revisarAlbum`, cada 15 s cazando y sin mandados): con el `oi` pide el catálogo y el estado; registra solas, en cada cuenta, las cartas **comunes** sueltas en la mochila que su álbum aún no tiene (una respuesta a la vez; sin respuesta en 10 s, vuelve a mirar en 2 min); reclama los premios de los hitos; las de **MVP y mini jefe nunca** las gasta (como el propio juego, que las deja desmarcadas): avisa una vez. Sin nada que hacer, cierra el álbum («fechar»).
- Interruptor «Álbum de Cartas» en BOT › Autopiloto (activo por omisión), con el resumen de cada cuenta (registradas y bonos). El diagnóstico lo incluye.
- La tienda ya no vende una carta que el álbum de esa cuenta todavía no tiene, aunque en «qué guardar» se haya desmarcado «Cartas».
- Cada acompañante es otra cuenta: tiene su propio álbum.

**Pendiente**: sumar a los cálculos de daño los bonos del álbum que la ventana de estado no muestra (daño contra raza, tamaño o elemento, a distancia, crítico); ATK, HIT, FLEE, DEF y HP ya vienen sumados en los números del servidor. Se hará con los valores reales que muestre el diagnóstico.

**Sin comprobar en vivo**: que el servidor mande el `oi` solo al entrar (el cliente solo pide después de recibirlo) y el primer registro real.

### Entrar directo al personaje (26-nov-2026)

Pedido: «el abrir a mano solo es un acceso directo a la página, ¿no es posible que entre directamente al personaje ya conectado?».

El cliente del juego tiene tres formas de entrar sin la pantalla de cuenta (Online.js 2.0.0-20261125):
- `#entrada=usuario.passe` en la dirección (o `window.RAGIDLE_ENTRADA`): el «passe» no es la contraseña sino una ficha de 22 caracteres que da la web al registrarse (`/^([A-Za-z0-9_]{4,23})\.([A-Za-z0-9_-]{22})$/`); la app no la tiene.
- `Configs.autoLogin` (usuario y contraseña en la configuración del cliente): no se usa, para no poner la contraseña en ningún lado.
- **La retomada** (`sessionStorage` `ragidle:retomada`, o `Configs.retomada` desde una «casca»): lo que el juego guarda al cerrar o recargar la pestaña para volver a entrar — `{AID, AuthCode, UserLevel, Sex, WebToken, ServerName, servidorDeChar:{ip, port…}, gid, guardadaEm}` —, válida 5 min; con ella reconecta al servidor de personajes con esa sesión (CH_ENTER) y elige solo el personaje del `gid` (`armarSelecao`).

**Primera versión (v137, retomada)**: la pantalla del juego entraba con la sesión que soltaba la app escrita en `sessionStorage`. Se cambió en la misma tarde por lo que pidió Angel: «la app puede llenar los formularios con las credenciales de cada personaje y abrir… cuando entre el personaje al mapa». Con la retomada, si el servidor no aceptaba la sesión, el juego mostraba un error y había que entrar a mano; con la cuenta, entra siempre como un jugador. `Sesion.retomada` y `soltarParaRetomar` quedan (con sus pruebas) por si sirven.

**Lo que hace la app ahora**: «Jugar a mano» › «Entrar al juego» suelta al personaje (con aviso de salida) y abre `JuegoActivity`, el juego oficial en una pantalla de la app (WebView). Tapa la pantalla con «Entrando con <personaje>…» y un vigía que corre en la página cada segundo (hasta 2 min; busca las ventanas del juego dentro de su «shadow DOM» y del iframe del mismo sitio que usa la «casca»):
- llena la ventana «Entrar» (`#WinLogin`: `input.user`, `input.pass`) con el usuario y la contraseña de esa cuenta —los que ya usa la app— y toca «entrar» (`.connect`; como mucho 2 veces, por si la contraseña no es);
- en la lista de personajes (`#CharSelectV4`) toca al personaje por su nombre (`mousedown` en el lienzo de su `.char_canvas`; si la cuenta tiene uno solo, ese) y «Entrar em Midgard» (`.btn.ok`);
- cuando aparece su ventana de estado en el mapa (`#BasicInfo…`) avisa a la app (`RoIdleApp.enMapa`) y se quita la cortina; a los 90 s se quita igual, o tocándola.
- La contraseña vive solo dentro del vigía (no en variables del juego ni en el Intent: la pantalla la lee de lo guardado por ranura). No se usa `Configs.autoLogin`, que la dejaría en `window.ROConfig`.
- Atrás pregunta: «Volver al automático» (cierra el juego y la app lo reconecta; si el juego aún tenía la cuenta, el código 8 se reintenta), «Salir (sigue a mano)» o «Seguir jugando». «En el navegador» queda de respaldo (ahí hay que entrar con la cuenta: ninguna app puede escribir en las páginas de Chrome).
- Probado en Chromium con una página que imita esas ventanas (en shadow DOM y en un iframe): entra una vez con la cuenta (con comillas y barras en la contraseña), elige al personaje correcto entre varios, entra y avisa al llegar al mapa.

**Sin comprobar en vivo**: el juego real dentro de la app (que cargue y corra bien en la WebView del teléfono y que sus ventanas sigan llamándose así).

## Revisión a fondo del modo automático (26-nov-2026)

Pedido: «des las revisadas que hagan falta para que corrobores que el modo automático no tenga errores». Seis revisiones independientes (mandados, cálculos, autopiloto, roles y habilidades, grupo y ciclo de vida, builds/piloto/pase), cada hallazgo comprobado contra el código antes de arreglarlo. Lo que se corrigió:

**Ciclo de vida y jugar a mano**
- Al detener todo (también al soltar al único o al último personaje con «Jugar a mano»), el aviso de cierre del socket llegaba después de apagar el hilo de las sesiones y **cerraba la app entera** (RejectedExecutionException en el hilo de OkHttp). Ahora se descarta.
- Lectura de la config del juego con tiempo límite (12 s) y compartida entre sesiones (como mucho cada 2 min): antes podía dejar paradas a todas las cuentas y el servidor las daba por muertas.
- Vigía de 45 s en los pasos antes del mapa (cuenta, personajes, mapa, o la conexión que no llega a abrirse): antes una cuenta podía quedar «Entrando» para siempre. La fila de entrada ya conectada no (salir le haría perder el lugar).
- La contraseña solo se escribe en la página exacta del juego (`play.roclassicidle.com.br`), no en otra que termine igual.
- La pantalla del juego es su propia tarea (una tarjeta en «recientes» por cuenta): volver a la app desde el ícono o un aviso ya no la cierra.
- «Volver al automático» con la app parada (al soltar al único o al último) ahora la arranca con ese personaje (o solo con los acompañantes si arrancó con el líder en el navegador). También desde el panel de «Estado».
- «Apagar bot» (principal o acompañante) queda apagado: la app ya no lo vuelve a encender al llegar a un mapa, al guardar config ni al volver de la tienda, hasta que toques «Encender».
- El líder no invita ni llama a los que juegas a mano (siguen siendo tuyos: no se les saca del grupo). Soltar a un personaje termina las pruebas del pase que lo usaban.

**Builds, piloto de misiones y pase**
- Un Novicio ya no recibe solo una build cualquiera (todas empiezan en Novice: se elegía una al azar y se gastaban los puntos para siempre). Si la build guardada no es del camino de su clase actual (subió a otra clase), se elige otra y se avisa.
- Un atributo que el servidor rechaza (o no contesta en 4 s) se deja 5 min (antes se pedía cada medio segundo para siempre). Una habilidad cuenta como subida solo si su nivel sube; si sube tarde, vuelve a contar; con más puntos de habilidad se reintenta lo saltado.
- Build de rifle: la VIT ya no baja de una fase a otra (lo gastado no se devuelve); un punto menos de INT en tres fases para que cada fase quepa en los puntos de su nivel (prueba nueva para todas las builds del Pistolero).
- Piloto de misiones: una misión que solo espera (de NPC, bloqueada, elegir arma o escena) cede el turno a la siguiente tras 2 min, y si todo lo que queda solo espera, el piloto deja de frenar al pase, al autopiloto y al equipo. Dos rechazos del servidor a aceptar o entregar la misma misión: deja de insistir 10 min. Ya no borra tus monstruos ignorados: los guarda antes de su primera caza y los devuelve al terminar (sin el mapa en el catálogo no los toca, salvo el monstruo de la misión). Para juntar un objeto ya no elige un mapa cerrado para su nivel. Tres muertes en el mapa de la misión lo pausan con aviso. La cola es segura entre la pantalla y el servicio.
- Pase: dos muertes cazando el mismo monstruo en su mapa → deja esa misión (antes lo mandaba de vuelta a morir); tras 3 intentos de config que el servidor no deja igual, deja de reenviarla cada minuto; apagarlo durante una compra ya no pierde tus monstruos ignorados.
- Al revivir, con el piloto o el pase decidiendo el mapa, el autopiloto ya no lo saca a otro mapa (se peleaban).
- Las pociones del acompañante en la tienda se eligen con su daño recibido (antes con 0, compraba una más chica).

**Mandados (tienda, refino, álbum, munición)**
- Si la conexión se corta a mitad de una compra, refino, purificación o viaje, al reconectar vuelve a su mapa de caza (antes se quedaba en la ciudad con el bot apagado); si el viaje de vuelta no llega en 60 s, se reintenta (hasta 5 veces). Un viaje nuevo (autopiloto, pase, al revivir) manda sobre esa vuelta. Si la reconexión lo dejó ya en su mapa, solo enciende el bot. Desconectada no cuenta como «viajando» (un acompañante caído frenaba al autopiloto de la principal).
- Refino: si no pudo volver a ponerse la pieza, lo vuelve a pedir cada 30 s y reconoce la pieza puesta aunque el servidor marque otra ranura compatible (dos manos). El pedido de viaje a Prontera se repite cada 20 s (refino y purificación).
- La tienda solo le habla a un NPC (no a un jugador parado junto a ella). Al vender cuenta el precio con Overcharge, como el cliente.
- Con la mochila llena de lo que guardas (cartas, materiales), ya no va a la tienda cada 10 min sin poder vender: avisa. Las pociones caben hasta el 68 % del peso (antes 60 %: con lo guardado no le cabían).
- Vuelve de la tienda al mismo canal donde cazaba. La munición del acompañante ya no vende cartas que faltan en su álbum. Con el bot apagado por ti no se lo lleva a comprar.
- Álbum: un premio de hito rechazado espera 10 min (antes se pedía cada 15 s); una carta sin rareza en el catálogo no se registra sola (podría ser de MVP).
- El tiempo de los viajes a la tienda ya no cuenta los del refinador.

**Refino (lo que preguntaste con la captura)**: la línea naranja «ninguna mejora cumple las reglas» hablaba solo de comprar o cambiar equipo; el refino se revisaba después y, si no arrancaba, no decía por qué. Además, para la principal las notas y el refino usaban distinta regla de «apoyo» (un apoyo que también pega no refinaba el arma aunque la nota dijera «material y presupuesto disponibles»). Ahora usan la misma, se pide HP sobre el 70 % (antes 85 %, casi nunca cazando), ya no exige que el acompañante esté en tu mapa y canal, y la pantalla dice el motivo («ya se intentó en las últimas 24 h; vuelve a intentarlo en…», «lleva otra pieza igual en la mochila», «su bot está apagado», «espera N min entre visitas»…).

**Refino arriba del nivel seguro (Angel: «quita esa restricción, ya que no destruye, solo puede bajar de nivel»)**: ahora refina hasta +10 (el tope del juego), lo seguro primero, con los materiales que ya tenga y sin tocar la reserva de zeny. Si un intento falla, la pieza queda igual o baja un nivel (nunca se rompe) y la misma visita sigue intentando mientras alcancen el material y el zeny (hasta 12 intentos por visita); el mismo nivel de la misma pieza, una vez por hora. Las notas muestran la probabilidad (la del servidor, si ya la dio) y cuánto se arriesga a bajar.

**Compras: el Ciclón de Nimbe**: el asesor lo recomendaba (35 000 z, +22 % EXP/h, se paga en 7,8 h) y el director no lo compraba por dos reglas de más: no gastar más de 1/4 del saldo en una compra (con 104 763 z, el tope era 26 190) y no reemplazar nunca una pieza refinada (su Branch está +4). Ahora una compra puede llegar al 60 % del saldo, siempre que quede la reserva (la mayor entre la configurada y el 25 %), y una pieza refinada se puede reemplazar si la cuenta (que ya descuenta el refino que se pierde) dice que la nueva rinde más; la vieja se guarda. Con cartas, no se reemplaza.

**Decisiones más rápidas** («tarda mucho en aplicar las decisiones»): el autopiloto calcula al minuto de conectar y cada 3 min (antes 90 s y 5 min), y cuando una vuelta se va en la config de combate, el equipo y el mapa se revisan 45 s después (antes esperaban la vuelta entera).

**La probabilidad del refino es la del servidor**: las notas de BOT toman la de la guía del juego (la wiki: 100 % hasta +7 en un arma nivel 1), pero al refinar manda la ficha del refinador (4051, `degrau.taxa`, 10 000 = 100 %, como el cliente: «Degrau garantido» solo con 100). Angel vio 48 % donde la guía dice 100 %: la app lo guarda y lo muestra en la nota; con la decisión de arriba, ese paso también se intenta.

**Cálculos**
- La velocidad de ataque mínima es la del clásico (ASPD 190): las estimaciones topaban en 180.
- Lo aprendido de pociones se aplica igual que se mide (con medio frasco en los dos lados): un mapa donde el cálculo daba casi cero seguía en cero.
- La misma cuenta de jugadores al medir y al predecir el ritmo de un mapa.
- Al probar otra arma, las maestrías y el golpe doble son los del tipo de arma nuevo (un asesino probando una daga ya no conserva su Maestría en Katar); con dos manos, sin Guardia automática; con un tipo de arma desconocido no se proyecta.
- «servidor · arma de referencia» cuenta como números del servidor.
- El SP que alcanza para las habilidades, en equilibrio (antes se subestimaba).
- La memoria de lo aprendido ignora números inválidos (un NaN arruinaba la elección de mapa para siempre). Las muertes se olvidan con las horas cazando (la mitad cada 6 h); en grupo también cuentan las horas (antes una sola muerte en grupo dejaba el mapa descartado para siempre).
- Con un mapa que hoy deja zeny negativo, una pieza tiene que mejorar de verdad para recomendarse.

**Autopiloto**
- El perfil del historial ya no incluye lo que la app cambia por mapa (monstruos ignorados, encantos, la pausa de la reserva de SP): cada mapa tenía otro perfil y «exploraba» sin parar. Sin perfil de grupo medible, no explora.
- El cálculo queda viejo solo por lo que importa (mapa, tu perfil, quiénes están en el grupo, quién decide el mapa); un pedido de recálculo mientras calcula ya no se pierde.
- La principal y los acompañantes reparten los papeles con el mismo grupo (antes podían ser dos tanques o ninguno).
- «Hazlo» y el automático no actúan con un cálculo viejo ni con tu principal ocupada; una compra que ya no corresponde se quita de la lista. Tus viajes a mano (CAZAR, misiones, objetos) reinician la pausa de 30 min del autopiloto.
- Los acompañantes desconectados ya no frenan al autopiloto ni al equipo.
- **La reserva de SP ya no pausa a quien solo ataca** (el diagnóstico de la v1.138 lo mostró: Nimbe en «apenas-basico» con el SP lleno, 12 Rastrear el Objetivo contra 303 golpes; la habilidad pega unas 17 veces más). La pausa solo protege el SP de los apoyos que se mantienen o de curar como ataque; sin eso, el bot del juego ya golpea normal cuando se le acaba el SP, y una pausa vieja se levanta sola.
- Sigue lo de la sesión anterior: la config de combate de la principal que el servidor no deja igual va como mucho 2 veces (antes nunca llegaba el turno del equipo ni del mapa); la reserva de SP se reanuda sola con el SP lleno; las monedas del Pistolero y sus interruptores manuales.

**Comprobado**: 394 pruebas del núcleo (las nuevas cubren el vigía de conexión, la vuelta tras un mandado cortado, el bot apagado por ti, el atributo rechazado, la habilidad que no sube, el piloto que solo espera, los rechazos, el NPC de la tienda, el precio con Overcharge, la memoria con NaN y las muertes que se olvidan, el perfil sin lo del mapa y las plazas).

## Praças de EXP y Zeny, solas (26-nov-2026)

Pedido: «quiero que aprovechen siempre que tengan disponible el uso de las plazas (zeny y exp); aquí no pueden entrar en grupo».

**Cómo funcionan en el juego** (cliente 2.0.0-20261125 y sus textos): cada cuenta tiene, por día, 30 min en la Praça de EXP (60 con VIP; nivel 10+; un 50 % más de EXP en tu piso I–IV; sin botín; los monstruos no atacan; sin transclasse) y 30 min en la de Zeny (nivel 25+; solo zeny y el tesouro del día, tope 100 mil); el tiempo solo corre adentro y vuelve a medianoche. Un personaje de la cuenta por vez en cada praça; el grupo no puede entrar. El catálogo trae `pracas` (`motivo` null = puedes entrar). El botón «Viajar» manda CZ_RAGIDLE_CACA_ACAO (4058) `{acao:"praca", praca, passo:"ir"}` (te lleva a la Guardiã de tu ciudad guardada) y, al cargar el mapa, `{…passo:"chegou"}`: se abre la conversación de esa praça («es solo confirmar»). La de EXP puede estar llena: queda en una fila (ZC 4124: lugar; luego «vez» con un plazo para hablar con la Guardiã); en fila el tiempo no corre y se puede estar en cualquier mapa. La línea del Acólito tiene además las variantes con mortos-vivos (Curar los hiere).

**Lo que hace la app** (`Praca`, `MandadoDePraca`, `ServicioCaza.revisarPraca`, cada minuto por personaje):
- Si tiene libre hoy su Praça de EXP (primero) o la de Zeny (más de 2 min y tesouro sin completar), va sola: pausa el bot, «ir», al llegar «chegou», en el menú de la Guardiã elige el piso que le toca (el más alto abierto) o «Entrar na Praça de Zeny», **nunca una opción con ticket**; adentro enciende el bot hasta que el servidor la saque (se acabó el tiempo o el tesouro) y vuelve a su mapa de caza con su canal y su config.
- Adentro va sin los monstruos ignorados del mapa de caza (en la de Zeny son Porings) y se devuelven al volver. Mientras está adentro nada más lo mueve (tienda, autopiloto, pase, piloto, refino, grupo) y el grupo no la sigue ni la llama: los demás siguen cazando donde están; cada acompañante va a la suya cuando le toca (cada uno es otra cuenta).
- La de EXP llena: vuelve a cazar en fila; cuando le avisan su turno, la app revisa sus reglas cada segundo (praças encendidas, bot no apagado por ti, «Automático», sin piloto ni pase, HP) y entra con la config de ese momento y el piso del turno. Si está ocupada (tienda, viaje), reintenta hasta que venza el plazo. Si apagas las praças o el bot, sale de la fila.
- Un apoyo puro solo va si es de la línea del Acólito y tiene Curar: elige la de mortos-vivos y adentro cura como ataque (y vuelve a su papel al salir). Si en 3 min adentro no caza nada, sale para no gastar el tiempo del día; si el bot no enciende adentro, también.
- Si algo no sale, vuelve a cazar y esa praça espera según la causa: llena, un corte de conexión, tu pausa o una muerte, 10 min; no la dejó entrar, 2 h; el bot no cazó adentro, 2 h, luego 6 h, 18 h y 24 h (cada intento gastaba 3 min del tiempo del día). Al terminar cada visita pide de nuevo el estado de las praças (y cada 30 min), para no volver con el tiempo gastado.
- La principal, solo con el autopiloto en «Automático» y sin el piloto de misiones ni el pase decidiendo; nunca a mano ni con el bot apagado por ti.
- El menú real de la Guardiã (v1.147) trae el piso al principio, códigos de color y marca el tuyo: «Praça III · ^2E7D32+50% de EXP (sua)», «Praça II · ^B3611C+25% de EXP (inferior)». La app quita los colores, elige la opción marcada «(sua)» y, si no hay marca, la del piso que te toca en cualquier lugar del texto (I no se confunde con II ni III). Antes buscaba el piso al final y nunca entraba («no tiene una opción segura»). Con «tempo acabou» o tickets en la conversación sigue sin elegir nada.
- En BOT: «PRAÇAS DE EXP Y ZENY» (activas por omisión) con el estado de cada personaje (libre, tiempo de hoy, piso, adentro, en fila, la última visita). También en el diagnóstico.

**Comprobado**: lectura de las praças como el cliente, la elección en el menú (piso, mortos-vivos, nunca ticket) y el recorrido completo en la sesión con un servidor de prueba (ir, chegou, menú, entrar, bot, salir y volver a su mapa y canal; la fila y el turno; el menú solo con ticket).

**Sin comprobar en vivo**: el guion real de la conversación de la Guardiã (los textos exactos del menú: si no encuentra la opción, no entra y lo anota con las opciones que vio, para ajustarlo), que el bot cace adentro, cómo te saca el servidor al acabar el tiempo y cuánto pesa el tesouro de la de Zeny (el Baú do Rei Poring no se abre solo todavía).

## Dos revisiones más: las praças y el resto del modo automático (26-nov-2026)

Dos revisores independientes leyeron todo lo hecho desde la v139 (uno solo las praças, con pruebas que reproducían cada error). Cada hallazgo se comprobó contra el código antes de arreglarlo y quedó como prueba (`RevisionV144Test`).

**Praças**
- **Nunca un ticket por un «Sim»**: en el juego, si se acabó tu tiempo y tienes ticket, la Guardiã ofrece usarlo. Ahora la app guarda todo lo que dice la Guardiã en la visita: si dice que se acabó el tiempo, no elige nada (cancela); si habla de tickets, ninguna confirmación genérica («Sim», «OK», «Entrar»); y una confirmación genérica solo vale en el primer menú. Tampoco elige nunca «Sair da fila» ni «Sim, sair da fila».
- **Si se cae la conexión adentro**, al reconectar vuelve a su mapa con la config de antes de entrar (antes volvía con la de adentro: sin monstruos ignorados y, en un sacerdote, curando como ataque). Si la reconexión la deja ya en su mapa, igual pone esa config. Si la app se cierra o lo sueltas para jugarlo a mano estando adentro, la visita queda guardada en el teléfono y, al volver, se devuelve lo de antes (hasta 3 h).
- **La fila**: el servidor repite el aviso de lugar cada vez que avanza; antes cada aviso la volvía a mandar a su mapa viejo con la config vieja (aunque el autopiloto o el grupo ya la hubieran movido) y uno que llegaba durante la visita a la de Zeny la cortaba. Ahora solo cuenta en la conversación de la de EXP; ya en fila solo se anota el lugar.
- **El turno de la fila** ya no entra solo con datos viejos (podía entrar a la de Zeny si fue la última, saltándose tus reglas y tu pausa): lo decide la app con sus reglas (ver arriba) y se reintenta mientras dure el plazo; si se vence, lo dice.
- **Mientras el líder está en su praça** (30–60 min), los acompañantes siguen con lo suyo: van a la tienda o por munición y vuelven a cazar adonde vuelve el líder (antes todo esperaba a que saliera y uno que fue a comprar se quedaba en la ciudad con el bot apagado). Si uno muere y revive, ya no se teletransporta al líder adentro de la praça. El líder no llama a quien está en su praça, y a la praça del líder no se sigue desde que sale hacia la Guardiã.
- **Apagar el bot adentro** ya no termina la visita como «el bot no enciende» con 2 h de castigo: si sigue apagado 2 min, sale para no gastar el tiempo del día (y lo dice así).
- No empieza una visita con una vuelta a cazar pendiente ni estando en una ciudad (al salir se quedaba en la ciudad), ni con el bot apagado por ti.
- Si muere adentro y revive en la ciudad, vuelve a su mapa de caza (antes «Reviví: vuelvo a cazar en praca_exp01»). Si el servidor la mete sin menú, cuenta como adentro (antes salía a los 25 s).
- Al detener o soltar a un personaje adentro, deja de figurar en una praça (sus acompañantes no lo seguían).
- Textos: la tienda de la principal decía «EN CAMINO» durante la visita (ahora «EN LA PRAÇA DE EXP»); el progreso de equipo dice dónde está («en la Praça de EXP», «en el refinador»…) en vez de «comprando, viajando o muerta»; un acompañante adentro contesta «estoy en la Praça de EXP» (no «en la tienda»). El estado de las praças en pantalla se arma en el hilo de cada sesión.

**El resto del modo automático**
- La versión del juego leída a medias (sin red) ya no se queda guardada 2 min: se vuelve a intentar a los 20 s, se sigue con la última lectura buena, y si el servidor rechaza la versión (código 5) la próxima entrada la vuelve a leer de verdad.
- Pase: los 3 intentos de config se cuentan por lo que se pide (si cambia el rol o el grupo, se vuelve a intentar; si quedó igual, la cuenta empieza de nuevo). Lo que ignorabas antes del pase se devuelve aunque el pase se haya apagado en la tienda (el reloj lo reintenta cada segundo; antes esperaba una revisión del pase que con el pase apagado no llegaba). Si el piloto de misiones arranca con el pase a medias, guarda lo tuyo (no el filtro del pase), y si el pase termina con el piloto andando, lo tuyo lo devuelve el piloto. Al morir con el pase sin mapa (lo acababa de dejar), el autopiloto elige uno más seguro en vez de volver a donde murió.
- El historial de rendimiento no mezcla lo cazado con el pase o el piloto (solo un monstruo) con lo normal del mapa.
- La config de combate de la principal que el servidor sí aceptó se puede volver a mandar después (antes solo 2 veces en toda la sesión) y su cuenta no cambia porque el servidor reordene campos.
- Historia: un paso de cazar en un mapa con solo su monstruo ya no deja lo que ignorabas (si ignorabas a ese monstruo, la historia no avanzaba).
- La vuelta tras un mandado cortado: cada vuelta nueva tiene sus 5 intentos (antes se gastaban entre mandados), y se retoma también si la conexión se cae entrando a un mapa de otro servidor.
- Al volver de la tienda, el refinador o una praça sin saber el canal, vuelve al mapa y elige canal como en cualquier viaje (antes iba siempre al canal 1).
- «Apagar bot» manda también sobre las pruebas del pase (encenderBot respeta tu pausa).
- Muertes que dejan una misión del pase o pausan el piloto: cuentan las de la última hora.
- La pantalla del juego a mano: se cierra cuando la app retoma a ese personaje; si Android la recrea después, no vuelve a entrar sola (la app y el juego se quitaban la cuenta uno al otro); y si la app lo tenía conectado y lo sueltas otra vez, la pantalla que seguía abierta vuelve a entrar.
- Pedidos desde la pantalla con la app deteniéndose ya no la cierran.

**Comprobado**: 416 pruebas del núcleo (22 nuevas: cada error de las dos revisiones reproducido y ahora correcto).

**Sin comprobar en vivo**: el guion real de la Guardiã (por eso la protección del ticket es estricta: si habla de tickets, solo entra por un piso nombrado; si dice que se acabó el tiempo, no entra), si el servidor deja al personaje adentro tras una reconexión (la app vuelve a su mapa y entra otra vez después si queda tiempo) y la pantalla del juego al recrearse.

## Builds completas: equipo por ranura y fase (26-nov-2026)

Pedido: «¿Y qué hay de las armaduras, accesorios, etc.? Las builds deben ser completas».

**Lo que faltaba**: las builds de la app solo traían algunas piezas sueltas por fase (las del Pistolero, solo arma y balas), y el director de equipo solo cambiaba el arma o piezas que suben la defensa: los accesorios no los consideraba nunca (no tienen DEF) y no sabía de bonos como DES +2.

**De dónde sale el equipo completo**: la wiki oficial del juego (`builds.json` e `itens.json`, la misma que usa su página de builds) trae 27 builds, una o dos por clase, con el equipo de cada fase (Inicio, Medio y Final, con sus niveles) ranura por ranura: arma, munición, casco de arriba, del medio y de abajo, armadura, escudo, capa, calzado y los dos accesorios, cada uno con alternativas y por qué, más la carta de cada ranura. `herramientas/equipo-de-builds.py` lo agrega a `juego.json` (traducido; también el bono de cada objeto: 445 con bonos). Cada build de la app se asocia a la oficial de su clase y estilo (`BuildsOficiales`: el rifle del Pistolero con la de revólver, el Cruzado de Crux con la de escudo, el Sacerdote de apoyo con la exorcista…) y toma de ahí todas las ranuras; el arma sigue siendo la de su build si es de otro tipo (rifle, lanza, arco…), y la munición la elige la app según el arma.

**Lo que hace sola** (`EquipoDeBuild`, dentro de la progresión de equipo, con el autopiloto en «Automático»):
- Ranura por ranura, en la fase de su nivel: si ya lleva una pieza de esta fase o de una siguiente, se queda; si tiene en la mochila una de la build, se la pone (gratis, primero); si se vende en la plaza de Prontera (casi todo en el Maestro de las Armaduras), la compra.
- Las compras de la build van juntas en un solo viaje: las ranuras vacías primero y lo más barato antes, sin bajar de la reserva (la mayor entre la configurada y el 25 % del saldo) ni gastar más del 60 % del saldo. Entre acciones de la build espera 3 min (no 30: son varias ranuras de poco gasto); cada pieza, un intento cada 24 h.
- Accesorios en sus dos ranuras (8 y 128): lo que falta va a la libre o en lugar de un accesorio que no es de la build; dos iguales (dos Cinturones) se ponen cada uno en la suya.
- No empeora nada: una pieza con cartas no se quita; una pieza fuera de la build que rinde más (defensa con refino y bonos del juego) se queda; con arma de dos manos no hay escudo; lo que pide más nivel lo dice.
- Lo que solo cae de monstruos queda de objetivo con el mejor mapa abierto donde cae; las cartas se muestran con dónde caen y no se insertan solas (no se pueden sacar después).
- El arma la sigue eligiendo el cálculo de EXP/h (con el tipo de arma de la build); con la build completa, lo genérico ya no elige armaduras por defensa.

**En pantalla**: BOT › Progresión inteligente de equipo muestra, por personaje, la fase de su build y cada ranura (puesta, en la mochila, por comprar con su precio y tienda, o dónde cae) y sus cartas. EQUIPO › Guía de builds muestra el equipo completo de cada fase con alternativas, bonos y cartas.

**Comprobado**: 424 pruebas del núcleo (8 nuevas: todas las builds de la app traen el equipo completo; el rifle conserva sus rifles; un Pistolero de nivel 27 se pone el Rosario de la mochila y compra Sandalias, Roupa de Bajo, Capucha y Cuatro-Ojos en un viaje de 44 800 z; con poco zeny, solo lo que cabe; piezas con cartas y mejores se quedan; sin escudo con dos manos; objetivos de drop y de nivel; dos accesorios iguales en sus dos ranuras).

**Sin comprobar en vivo**: que el servidor ponga el accesorio en la ranura pedida (el cliente del juego manda la ranura exacta al arrastrar y la de las dos al hacer doble clic; la app manda la exacta) y los precios reales del NPC (se compra solo si el NPC confirma el precio).

## Builds calculadas con el motor del juego (26-nov-2026)

Pedido: «usa varios agentes para diseñar builds para cada profesión, detalladas y desarrolladas igual de bien, calculando todo». Se armó una caja de herramientas común (`herramientas/builds-calculadas/`: `base.mjs` con el motor de combate de la calculadora del propio juego, el árbol de habilidades de cada clase con sus requisitos, los puntos por nivel y los objetos con bonos y fuentes; `validar.mjs`, que rechaza lo que el juego no permite; `LEEME.md`, las reglas y el formato) y se lanzó un agente por clase o familia. Por falta de uso se detuvieron todos menos el del Bardo, y se terminó **el Bardo de apoyo** (`bardo-suporte`, reemplaza a la guía anterior con el mismo id).

**Bardo — Apoyo con instrumento (Flecha Melódica 1 y canciones)**: 7 fases de atributos (DEX primero; INT 42–50 en vez de AGI hasta el ~85; VIT 30 desde el 70), 49 + 49 puntos de habilidad en orden por etapas, equipo completo en 4 fases (dos de Arquero con arco y dos de Bardo con instrumento) con alternativas y cartas, y los cálculos del motor:
- Flecha Melódica se queda en nivel 1 (1 SP): en caza de una hora mata un 42–103 % más que la 5 (780 contra 385 abates/hora al 62).
- Contra la build oficial con el mismo equipo: 755 contra 280 abates/hora al 60 y 1.222 contra 526 al 90. Con VIT 15 caía en 12 de 16 simulaciones; con 30, en 4–5.
- Al grupo (motor, al 99): Crepúsculo Sangriento +24 % de velocidad de ataque; Manzanas de Idun +33 % de HP máximo y 146 HP cada 6 s; Asovio +23 de esquiva; Poema de Bragi −35 % de conjuración.
- El Laboratorio Biológico 2 es mal mapa para ella (la Egnigem Cenia la tumba y gasta muchas pociones).

**En la app**: `juego.json › buildsCalculadas` (de `herramientas/builds-calculadas.py`): una calculada reemplaza a la de su mismo id (quien la seguía sigue con la nueva) y trae su propio orden por etapas, su equipo completo por fase y los números del motor, que la guía muestra en «Cálculos del motor del juego». Las demás clases se pueden calcular con la misma caja cuando haya uso.

**Comprobado**: 428 pruebas del núcleo (nuevas: cada fase cabe en los puntos de su nivel y no baja nada; la app aprende todas sus habilidades en su orden, empezando por la primera etapa; el equipo existe, va en su ranura y lo usa la clase; la de rifle no se toca).

## El arquero que pasó la noche sin flechas (v1.148, 26-nov-2026)

**Lo que pasó**: STRILE (Arquero 25, build de bardo de apoyo) estuvo 7 h 22 min conectada y solo hizo 293 abates; en la última ventana, ya con flechas, hacía 5 en 32 s. Sin flechas el bot del juego se queda parado («falta SP o flecha»). La app tenía la compra de flechas, pero había cuatro trabas que, juntas, la dejaban casi siempre sin nada:
- **Zeny y peso de ese momento.** Antes de salir calculaba cuántas podía pagar y cargar con el zeny y el peso actuales, sin contar el botín que vende en el mismo viaje. Con la mochila arriba del 60 % daba 0 y no iba nunca (la tienda normal espera al 70 %), y sin flechas no caza, así que la mochila no cambiaba. Con poco zeny pasaba lo mismo (empezó la noche con 8 z).
- **Tope de gasto chico.** El viaje se armaba con un tope de un tercio del zeny de antes de vender: con 600 z, 200 z de flechas (≈ 30 de fuego, medio minuto de caza).
- **Ritmo calculado.** «Lo de 2 horas» salía del simulador; un arquero con ASPD 145 suelta más de una flecha por segundo mientras pelea y lo comprado alcanzaba minutos.
- **10 min entre compras**, aunque no le quedara ninguna.

**Lo que hace ahora** (`ServicioCaza.revisarMunicion`, `Municion`):
- Suma lo que vendería en el viaje (precio de venta al NPC de lo vendible) al zeny, y el peso que libera al peso libre.
- Sin munición que hiera puede gastar hasta 3/4 de ese zeny (antes un tercio), compra desde 10 (antes 30) y vuelve a intentar a los 2 min (antes 10). Con munición, como antes: un tercio y 10 min.
- El tope de gasto del viaje es lo planeado (cantidad × precio), con la reserva de siempre aparte.
- Mide lo que gasta de verdad (`Municion.Consumo`: la cuenta de la mochila entre revisiones mientras tiene con qué disparar; las compras y los tramos de mandado no cuentan; lo de hace más de una hora pesa la mitad) y usa lo que sea mayor, lo medido o lo calculado.
- Con poco zeny elige la flecha que más daño compra en total (`Municion.elegir` con presupuesto): 150 de 2 z antes que 50 de 6 z; con zeny de sobra, la que más hiere, como antes.
- El diagnóstico trae una línea «Munición · nombre:» con cuántas lleva, la puesta, para cuánto alcanza y su ritmo (medido o calculado), o por qué no compra (mandado, viaje, fuera de un mapa de caza, sin zeny ni peso aun vendiendo, cuándo vuelve a intentar). En el registro se anota una vez cada causa.

**La reserva de SP ya no frena al que solo se da un buff a sí mismo.** STRILE estaba en «Só ataque básico» con la Ráfaga de Flechas configurada: la reserva pausa los ataques al 20 % de SP para guardar para los apoyos, y su único apoyo era Concentrar sobre sí. Con 67 de SP pasaba minutos sin Ráfaga (el motor estimaba 17 % menos de tiempo por pelea con ella). Ahora la reserva solo cuenta los apoyos para otros o las curas (también la propia); un buff propio de quien pega no la activa (`ConfigDeRol.reservarSp`).

**Aviso de arma.** De Arquero con arco ya no dice «Build y arma no coinciden: Bow; objetivo Musical»: hasta ser Bardo (o Bailarina) no puede usar instrumento ni látigo, y su build pide arco en esa fase.

**Las monedas de la Praça de Zeny se venden (v1.149).** Lo que suelta la praça (Moneda de Poring 50 z, Bolsa de Monedas de Poring 500 z, Barra de Midgard 5.000 z; ids 9003000–9003002) la wiki lo da como «só para vender ao NPC». La app no vendía nada desde el id 9.000.000 (los objetos del servidor: tickets, pociones de la cuenta) y estas pesan 0, así que la tienda normal (al 70 % de peso) nunca iba: STRILE pasó la noche con 38.750 z en monedas y 0 zeny (las vendiste a mano). Ahora `sePuedeVender` las vende siempre (`Praca.MONEDAS`), cuentan en lo que vendería el viaje de munición, y la principal y cada acompañante van a la tienda cuando llevan 5.000 z o más en monedas (`Praca.valorMonedas`, `VENDER_MONEDAS_DESDE`), nunca desde adentro de la praça. El Baú Secreto do Rei Poring no se vende (el NPC no da nada por él).

**Comprobado**: pruebas de la elección con poco y mucho zeny, el tope de gasto, el gasto medido (compras, tiempo sin flechas y mandados fuera de la cuenta), la reserva con Concentrar, con Curar sobre sí y con apoyo al grupo, el aviso por clase y el valor de las monedas (435 pruebas). **No visto en vivo**: el viaje completo con los números nuevos ni la venta de las monedas al NPC.


## Cuatro revisiones del comercio, los ítems y las praças (v1.150, 26-nov-2026)

Cuatro revisiones independientes (la tienda, los ítems y el equipo, las praças, y qué se vende) contra el código, el cliente oficial (Online.js) y los datos del motor del juego. Lo que se corrigió:

**Qué se vende** (`Registro.sePuedeVender`, `ReglasDeVenta`):
- Por omisión ya no se guardan los materiales de 200 z o más: eran casi la mitad del valor del botín de los mapas de nivel 20–70 (la venta al NPC es la renta principal del juego) y llenaban la mochila. El chip «Materiales ≥ 200 z» sigue para guardarlos.
- Equipo: por omisión se vende el que no es de una build; con la progresión de equipo se guarda el que puede usar su clase o la que sigue en su build (un Arquero de bardo guarda lo de Arquero y lo de Bardo). Antes la progresión guardaba todo el equipo (el 31 % del peso del botín) y el chip «Equipo sin build» no hacía nada.
- Nuevas claves de preferencias (`_v150`) para que el cambio de omisión valga también si nunca tocaste esos chips.
- Lo que pide una misión aceptada se guarda hasta entregarla (antes, al juntar el número se vendía y la misión volvía a cero). Las no aceptadas, solo con «Lo que piden misiones». Los acompañantes ahora leen sus misiones (antes vendían lo de las suyas).
- Catalizadores nunca se venden: gemas (715–717), frascos del Alquimista (7135–7139), Trampa (1065) y piedras del Ninja (7521–7524).
- De curación se guarda lo que bebe el bot y lo caro (500 z o más); la comida barata (carne, raciones, pan) se vende.
- Sin el álbum todavía no se vende ninguna carta (no se sabe cuáles faltan). El accesorio de mascota («mascote») ya no se vende.
- Pesos de `juego.json` corregidos con el motor del juego (`herramientas/pesos-del-motor.py`, 48 objetos): flechas y balas 1 (no 2), esferas y shurikens 1 (no 5), kunai 1 (no 20), Garleta y Scell 1 (no 10), pociones de la cuenta 0.

**Tienda y pociones**:
- El zeny para decidir y el tope de gasto cuentan lo que el mismo viaje vende primero (como la munición en v1.148): un acompañante con 350 z y 8.000 de botín no iba; la principal con 200 z vendía 20.000 y gastaba 500. Sin zeny ni nada que vender, no va.
- Pociones de SP: se compra lo mayor entre la estrategia de ataque y la reserva (de apoyo o de reanudar habilidades). Si la estrategia pedía 4 y la reserva manda a la tienda con menos de 10, iba cada 10 min sin comprar nada y el director de equipo quedaba en «primero repone pociones de SP» (lo de SWATSKN). El plan del acompañante usa sus habilidades configuradas, no todas las aprendidas.
- Las pociones de la cuenta (Roja 9000120, Blanca 9000112, que ahora cura 365) cuentan como pociones que ya tiene.
- El acompañante vuelve solo a su mapa y canal tras la tienda o la munición: sin líder en la app (principal en el navegador, desconectada o muerta) se quedaba en Prontera con el bot apagado. Con el grupo apagado o con otro líder, los acompañantes también van solos a la tienda (antes nunca).
- La tienda no sale desde una ciudad (si el bot del juego va a la ciudad, no le corta la ida) ni con turno en la fila de la praça.
- Al terminar en la tienda se cierra el trato (CZ_NPC_TRADE_QUIT 0x09d4), como el cliente.

**Munición**:
- Se reconocen las Balas de la Cuenta (9000136, 9000137), el Proyectil Sanguinario (13202), la Flecha de Oridecon (1765, ATK 50) y las flechas de estado: antes compraba otras y les ponía encima las compradas.
- Peso libre hasta el 85 % (antes 60 %) y, sin munición, todo ese peso (antes un cuarto): una mochila llena de lo que guardas no compraba nunca. Toda la munición pesa 1.
- Con instrumento o látigo, la principal compra flechas solo si alguna habilidad suya las gasta (Flecha Melódica, Lanzar Flecha, Vulcão de Flechas), con lo medido o 120/h.
- Al cambiar de familia de munición (rifle → lanzagranadas) lo medido se reinicia.

**Praças**:
- Antes de entrar, quien usa munición necesita munición para todo el tiempo que le queda (+5 min); si no, espera a comprar para la visita (la revisión de munición compra para eso y reintenta a los 2 min). Adentro, sin munición dos revisiones seguidas, sale a comprar y vuelve (el tiempo de hoy solo corre adentro).
- El vigía de abates se reinicia con cada abate: si cazaba y paró 3 min, sale y vuelve en 10 min («dejó de cazar»); si nunca cazó, como antes («no sirve para el bot»).
- En la fila, si el servidor la mete sola al abrir una vaga, la visita sigue como adentro (con su config). Antes al acompañante el grupo lo sacaba al segundo.
- El turno de la fila (1 min) ya no exige la conexión asentada 60 s ni la lista de praças recién llegada.
- La de mortos-vivos con Curar como ataque, solo el apoyo puro de la línea del Acólito; un Monje o un sacerdote que pega caza con sus ataques.
- Una pausa de la reserva de SP no entra a la praça (adentro nadie toca la config).
- Con la principal en su praça, los acompañantes conservan tus monstruos ignorados (los de antes de entrar) y los papeles se reparten entre los de afuera.
- El Baú Secreto do Rei Poring se abre solo mientras caza (da zeny; el NPC paga 0).

**Equipo de la build**:
- Bardo y Odalisca se ponen el instrumento o el látigo de su fase (`DirectorDeEquipo.armaDeLaFase`): antes la regla de «misma ranura» impedía pasar del arco (dos manos) al instrumento (una) y el apoyo puro ni miraba armas, así que nunca cantaban. El cambio entre una y dos manos se permite solo cuando lo pide la build.
- Dos accesorios iguales (dos Cinturones) se compran juntos: el pedido es «tener lo que hay más las que se compran» y la espera de 24 h es por ranura.
- Lo que ya se intentó hoy (una pieza que el servidor no deja poner, o ya comprada) el plan no lo vuelve a proponer: pasa a lo siguiente (`Autopiloto.intentosEquipo`).
- El tope de compra del apoyo usa la misma definición que el plan (apoyo puro).
- El viaje de equipo vende el botín de paso (y ese peso cuenta) y vuelve con su canal.

**Comprobado**: 441 pruebas (las nuevas: la entrada sola desde la fila, salir sin munición, el vigía que distingue «dejó de cazar», el bardo del arco a la guitarra, los dos Cinturones, la munición de la cuenta y los pesos del motor). **No visto en vivo**: ninguna de estas conductas en el juego.

**Quedan anotados sin cambiar**: la config de antes de entrar a la praça puede perderse si la app muere justo tras un corte adentro; la config de vuelta pisa lo que cambies durante la visita; las esperas tras un fallo de praça viven solo en memoria; los materiales de «mejora de equipo» se guardan sin tope; el asesor cuenta como vendida la pieza que se quita.

### Segunda ronda: los cruces entre mandados (v1.151)

Una revisión de cómo se disputan un personaje la tienda, la munición, la praça, el refino, el equipo, el autopiloto, el grupo, la muerte y el bot apagado por ti, siguiendo el código tic por tic. Lo corregido:
- **Vuelta tras un corte**: en grupo, se le deja al grupo solo si el líder está conectado, vivo y en un mapa de caza; si no (tu principal en el navegador cerrado, desconectada o muerta), vuelve sola. Desde el tercer intento vuelve sin el canal (si se llenó, insistía y se quedaba en la ciudad).
- **Bot de la principal apagado sin querer**: si queda apagado 45 s en su mapa de caza sin que lo apagaras y sin nada que la ocupe, lo enciende (como a los acompañantes). Un guardado de config que choca por revisión se vuelve a mandar con la nueva (hasta 2 veces); antes se perdía y quedaba con la config de adentro de la praça, sin tus ignorados.
- **El bot que apagaste tú** se guarda por personaje: si Android reinicia el servicio, sigue apagado (antes la sesión nueva lo encendía en segundos).
- **Fila fantasma**: si en 30 min no llega ningún aviso de la fila, se da por terminada (si el servidor la metía sola mientras compraba, quedaba «en fila» para siempre y no volvía a ninguna praça ese día).
- **Muerte**: el pedido de volver al punto de guardado se repite cada 30 s (si se perdía, quedaba caída); un corte limpia la muerte (al reconectar se vuelve a ver); al revivir, a donde el líder solo si el líder está en un mapa de caza.
- **Adentro de la praça**, la cuenta de encendidos del bot vuelve a cero tras encender bien (si el servidor lo apagaba dos veces en la visita, a la tercera salía como «no caza solo ahí» con esperas de horas). «Dejó de cazar» escala: 10 min, 30 min y 2 h.
- **Esperas entre personajes**: un acompañante adentro de su praça ya no frena las compras de equipo de los demás; con el líder ocupado, los acompañantes igual van a reponer.
- **Un viaje tuyo (o del piloto) durante una compra** suelta la compra (antes la compra seguía y al terminar te devolvía al mapa viejo). La compra termina antes de volver a cazar.
- La munición para la praça cuenta lo mismo que la revisión de praças (+5 min): ya no se alternaban.

**Comprobado**: 443 pruebas (nuevas: soltar la compra sin volver, la compra terminada al volver, el bot apagado varias veces adentro). **No visto en vivo.**

### Segunda ronda: lo que metió la v1.150 (v1.152)

Una revisión del cambio de la v1.150 encontró errores propios del arreglo. Lo corregido:
- **Lo que usa el bot no se vende**: cualquier objeto de las listas de su config («sobrevivencia» y «consumiveis»: pociones, curar estados como la Poción Verde o la Panacea, comidas de evento, buffs). El Agua Bendita (523, la gasta Aspersio) va con los catalizadores. La comida del homúnculo (537, 910, 911, 912) la guarda la línea del Alquimista. La «Curación» se guarda entera otra vez (la v1.150 vendía la barata, pero ahí está la comida de las mascotas, que el bot les da solo).
- **Misiones**: se guarda lo que pide la misión aceptada y se vende solo lo que sobra (`MandadoDeTienda.cuantoVender`, `Registro.cuantoVender`): un acompañante sin piloto que no entrega juntaba cientos y llenaba la mochila.
- **Transclases**: sin saber el nombre de su clase (la app no nombra todavía los ids 4001–4021), con la progresión se guarda todo el equipo, como antes.
- **Munición**: al cambiar de arma (también de arco a instrumento, que comparten las flechas) se olvida lo medido (`Consumo.olvidar`: antes seguía el ritmo del arco y compraba de más). El pedido para la praça vence a los 20 min. Con instrumento o látigo, sin flechas sigue cazando adentro (el golpe normal no las gasta).
- **Entrada sola desde la fila**: además de no ser de caza, el mapa no puede ser una ciudad (`Praca.CIUDADES`, los 37 del cliente): si el servidor la mandaba a la ciudad estando en fila, la app la tomaba por la praça.
- **Vigía de abates**: si ya cazó, 5 min sin abates (sentarse a recuperar SP puede tardar); si nunca cazó, 3.
- **Turno de 1 min** protegido también en el equipo, el refino, el autopiloto, el grupo (no mueve al que tiene turno) y la tienda junto con la principal.
- **Baú**: cuenta fallos (si la cuenta no baja), no envíos.
- **Pociones de la cuenta del acompañante**: cuentan solo si su bot las bebe (están en su lista).
- **Intentos de equipo**: tras reiniciar, conservan la hora del intento (no se volvía a sellar 24 h).
- **Batería**: lo vendible se calcula solo cuando hace falta (antes, cada segundo por acompañante).

**Comprobado**: 446 pruebas (nuevas: venta parcial por misión, olvidar lo medido al cambiar de arma, ciudades). **No visto en vivo.**

### Tercera ronda: revisar los arreglos de la segunda (v1.153)

Una revisión del diff de la segunda ronda. Lo corregido:
- **Muerte**: se revierte que un corte borrara la muerte (si al reconectar seguía caída, contaba dos muertes y el pase soltaba la misión; si aparecía viva en la ciudad, se quedaba ahí). Queda el pedido de revivir cada 30 s, que ya cubría el pedido perdido.
- **Config sin guardar**: la que no se pudo guardar (al llegar a un mapa, al salir de la praça) se reintenta cada minuto, hasta 3 veces (`Sesion.configSinGuardar`), y mientras tanto el vigía no enciende el bot (cazaría con la de adentro de la praça, sin tus ignorados). Los choques por revisión vuelven a contarse desde cero a los 10 min.
- **Pausa guardada**: si el bot está encendido un minuto seguido estando en pausa (lo encendiste en el juego), la pausa se quita sola (antes la app no le compraba nada y la pantalla decía «EN CAZA»). Se guarda solo si la orden llegó a la sesión.
- **Fila sin avisos**: 90 min en vez de 30 (con la praça llena el lugar puede quedarse quieto más de media hora).
- **Transclases** (4001–4022): se nombran por su clase base para la venta (el Creador guarda la comida del homúnculo y el equipo de Alquimista); sin clase conocida, la comida del homúnculo se guarda.
- **Misiones**: lo vendible (peso y zeny) cuenta solo lo que sobra, como la venta.
- **Turno de 1 min**: el coordinador del grupo, la llamada del líder, el refino y la purificación tampoco lo mueven.
- **Esperas de praça**: quedar en la fila ya no reinicia la escalada de «no caza» y «dejó de cazar».
- `revisarRegreso` exige que el líder del juego sea tu líder.
- La prueba de «la compra termina antes de volver» ahora llega de verdad a VOLVER (antes pasaba siempre).

**Comprobado**: 447 pruebas. **No visto en vivo.**

**Quedan anotados sin cambiar** (bajos o dudosos): la entrada sola desde la fila usa la config de cuando entró a la fila; la config de vuelta de la praça pisa lo que cambies durante la visita; las esperas tras un fallo de praça viven en memoria; los materiales de «mejora de equipo» se guardan sin tope; el líder puede invitar a quien está en su praça.

### El apoyo puro también va a su praça (v1.154)

Un acompañante marcado «solo apoyo» (SWATSKN, sacerdote) se quedaba cazando mientras la principal iba a su praça, y cuando iba a la de EXP se equivocaba:
- Solo iba a la de EXP, por la variante de mortos-vivos (Curar hiere a los no-muertos). Si la Guardiã no la ofrecía (en su menú no aparecía), entraba igual a la común, donde Curar no hiere nada: salía a los 3 min «sin cazar» y esperaba 2, 6, 18 y 24 h. A la de Zeny no iba nunca.

Ahora:
- **Cuándo**: un apoyo puro va a su praça cuando nadie necesita su apoyo: con la principal en la suya (el momento natural: la principal se fue 30–60 min), sin principal cazando en la app (en el navegador o desconectada) o con el grupo apagado. Si la principal está cazando, se queda apoyando (y suelta un turno de la fila).
- **La de Zeny**: cualquier apoyo puro. Adentro caza los Porings a golpes (son débiles): postura cuerpo a cuerpo, solo ataque básico, sin Curar como ataque.
- **La de EXP**: solo el apoyo puro de la línea del Acólito con Curar, y solo en la de mortos-vivos. Si en el primer menú la Guardiã no la ofrece, no entra a la común: la de EXP espera hasta mañana (`Resultado.SIN_VARIANTE`) y va a la de Zeny.
- Los demás acompañantes (los que pegan) van solos a la suya como siempre, cada uno con su cuenta y su tiempo.

**Comprobado**: 447 pruebas (la elección del menú sin la de mortos-vivos). **No visto en vivo.**

### Lo que mostró el diagnóstico de la v1.154 (v1.155)

- **Las praças funcionaron**: STRILE hizo las dos; Nimbe entró a la de EXP (52 abates); SWATSKN probó la de EXP, la Guardiã no le ofreció la de mortos-vivos y quedó para mañana (su tesouro de Zeny ya estaba lleno ese día).
- **Flechas del bardo**: con instrumento la app suponía 120 flechas/h hasta medir; STRILE dispara la Flecha Melódica sin parar y gasta ~4.500/h (lo medido), así que la primera compra trajo 240 (3 min). Ahora, hasta medir, usa el cálculo de golpes por hora del motor (con instrumento solo se compra si una habilidad con flecha está configurada, y el plan la usa contra casi todo).
- **Pilas chicas**: no se cambia a una pila de menos de 30 si ya lleva otra puesta («me pongo Flecha Envenenada (3)» duraba un segundo).
- **Peso**: el diagnóstico muestra el peso de cada acompañante y cuánto de eso se vende; «lleva demasiado peso» dice las cifras (cuánto lleva, cuánto libera lo que vendería, cuánto pesan las piezas, tope 60 %). SWATSKN no compraba su build (183.000 z) por eso.

## Builds calculadas: Sacerdote, Bardo, Caballero, Cruzado y Hechicero (v1.156, 27-nov-2026)

Pedido: «Continúa con las builds de ayer donde se quedaron». Un agente por grupo retomó lo que quedó a medias el 26 en su carpeta de trabajo (misma caja: `herramientas/builds-calculadas/`). Cada grupo entregó su JSON validado (0 errores en `validar.mjs`) y su informe en `herramientas/builds-calculadas/salida/`. Los 19 reemplazan a las builds de su mismo id: quien seguía una, sigue con la nueva.

**Sacerdote** (6): apoyo de grupo, Esconjurar, Exorcista (Magnus), batalla con maza, batalla crítica y apoyo de lanzamiento rápido.
- El apoyo cura más del doble al 70–85 que la build anterior (479 y 704 HP/s contra 211 y 304), sobre todo por el orden: primero Aumentar Recuperación de SP 10, Gloria y Magnificat a 5, sin Santuario ni Lex (la app no los usa).
- SWATSKN (65) no pierde atributos. Si ya gastó puntos en Santuario, al final le faltan los últimos de la lista (Suffragium y parte de Angelus).
- Fallos del motor del juego que vio el agente y que no se usaron en los cálculos: Esconjurar se traba en la caza sostenida (se calculó con sus fórmulas); el golpe básico ×10 y Aspersio no se aplican al Sacerdote.

**Bardo** (4 nuevas; `bardo-suporte` intacta): AGI/DEX, Full Bragi, defensivo e Ensemble.
- Las cuatro cazan con Flecha Melódica 1 e instrumento. Del 70 al 99 matan entre 1,4 y 5 veces más que las anteriores, que no aprendían la Flecha y solo daban golpe normal.
- La VIT no ahorra pociones (quita AGI y esquiva): ninguna pasa de VIT 50.
- Los dúos del Ensemble los pone el jugador en el bot con la odalisca al lado; la app no los programa.

**Caballero** (3): Tyr, AGI y Lanza.
- Las de habilidad llevan INT para tener SP durante horas (Tyr: INT 35 al 70 y 55 desde el 85).
- Aumentar Recuperación de HP 10 va temprano: reduce a la mitad las pociones.
- La de lanza va a pie (la app no alquila el Peco Peco).
- La anterior, con el mismo equipo y los mismos monstruos, mataba entre el 43 % y el 89 % de lo que mata la nueva.

**Cruzado** (3): Crux Divinum con espada y escudo, Crux Magnum (INT/VIT) y lanza de dos manos.
- Matan +47 %, +42 % y +35 % frente a las anteriores.
- El Espadachín no puede usar la Flamberge: Tsurugi +5 hasta el 46.
- La de lanza muere contra Massacre al 77–80 (va en sus cuidados).

**Hechicero** (2): área (Ventisca / Meteoros) y objetivo único (Trueno de Júpiter).
- Orden de Mago: Lanzas de Fuego 4, Recuperación de SP 10 y luego las tres Lanzas a 10: 99,6 abates/min sumando del 14 al 40, contra 30,7 del orden anterior.
- En una hora las Lanzas ganan a Trueno (47 SP contra 30); Trueno solo gana cuando mata de un lanzamiento.

**Pendiente: la app aún no cuenta las habilidades de área como área.** El plan de habilidades (`HabilidadesPorMonstruo`) mide un monstruo a la vez, y `juego.json` da la Ventisca 10 como un golpe de 500 % del MATK. El motor del juego cuenta ~10 golpes a cada monstruo del área. Así la app elige Lanzas casi siempre y la build de área no rinde lo calculado; lo mismo pasa con la Ira de Thor y los Meteoros. Su primer cuidado dice que la Ventisca se pone a mano en el bot.

**Pruebas que cambiaron** (esperaban las builds anteriores):
- La del Cruzado ya no es la oficial «Crusader/fe»: es calculada, con escudo y cartas en cada fase.
- La Katana ya no sale en ninguna build: ahora se comprueba que todo el equipo de una build calculada cuenta como «de build».
- El Caballero sin INT ya no se parece más a Tyr que a AGI: ahora se prueba con INT → Tyr, con AGI → AGI y con mucha INT → Lanza.

**Comprobado**: 447 pruebas del núcleo, entre ellas las de las builds calculadas (fases que caben en sus puntos sin bajar, todas sus habilidades en su orden, equipo que existe, va en su ranura y lo usa la clase), y la compilación del APK. **No visto en vivo.**


### Pistolero, Sabio, Cazador, Odalisca y Monje (v1.157)

Dieciocho builds más con el mismo método (37 en total). Todas reemplazan a la de su mismo id.

**Pistolero** (7; `justiceiro-rifle` no se tocó): revólver híbrido, revólver AGI/DEX, Desperado de área, rifle de ataque sostenido, ametralladora, escopeta y lanzagranadas.
- Rinden de +5 % a +150 % más EXP por hora que las anteriores con el mismo equipo. En una caza de horas casi todo el daño es golpe normal: DEX y AGI ganan en casi todos los estilos.
- Desperado rinde más que Ráfaga Certera incluso contra un solo monstruo.
- `justiceiro-rifle-crit` pasa a «Rifle de ataque sostenido» (AGI en vez de LUK): el crítico no compensa con rifle.
- Ninguna aprende las habilidades que gastan monedas (la app apaga Aumentar Precisión cuando una entra en la lista del bot).
- Disparo Espalhado no sale con lanzagranadas, así que esa build caza con golpe normal.

**Sabio** (2): Lanzas de objetivo único y encantador de grupo.
- Recuperación de SP 10 temprano y una fase de DEX 60 del 71 al 79 (+28–30 % de abates).
- Columna de Piedra, Furia de la Tierra, Espíritus Ancianos, Lanzamiento Libre y Deseo Arcano no suman en el motor.

**Cazador** (3): DEX con Ráfaga y halcón, halcón automático (LUK) y trampero.
- Con INT baja la Ráfaga gasta el SP en 10–15 s: lo que pega el resto de la hora es el halcón automático, que sale según la LUK.
- Las tres llevan el halcón primero y algo de LUK. La de DEX hace al 99 un 59 % más que la oficial.
- Disparo Violento y Flecha Ilusoria son de misión y salen de las listas.

**Odalisca** (5): híbrida, battle AGI/DEX, Full SP, control y ensemble.
- Las cinco cazan con Tirachinas 1 (1 SP) y látigo. La battle deja el arco en el 45: con látigo mata un 23–34 % más por hora.
- Tres de las anteriores no aprendían la Tirachinas y solo daban golpe normal.
- Los dúos son los de `bardo-ensemble`, para que toquen juntas.

**Monje** (1): combo.
- Con la reserva de SP de la app (pausa al 20 %, reanuda al 45 %), +10 % a +27 % de abates frente a la oficial.
- Furia Interior queda fuera: en este juego corta el SP natural mientras dura.

**Lo que la app todavía no aprovecha** (lo encontraron los agentes; va en los cuidados de cada build):
- Las habilidades de área cuentan como un golpe a un monstruo (Ventisca, Meteoros, Ira de Thor; ver arriba).
- No usa las trampas de daño ni el Ataque Aéreo del halcón (faltan en su tabla de habilidades), y su estimación no cuenta el halcón automático.
- No pone El Último Dragón tras el Combo Encadenado (`permitida` descarta los combos que no nacen del golpe básico).
- No enciende Ataque Gatling ni programa los dúos, el control de la Odalisca ni los campos del Sabio.

**Pruebas que cambiaron**:
- Equipo de una calculada: hasta el nivel 10 cuenta también el Aprendiz (el Pistolero pasa directo de Aprendiz y usa Cuchillo del 1 al 9).
- Las etapas de un pistolero calculado son las suyas, no las de `BuildsPistolero`.

**Comprobado**: 447 pruebas del núcleo y la compilación del APK. **No visto en vivo.**

**En pausa** (pedido tuyo, 27-nov): Herrero y Alquimista (sus 5 builds quedaron listas sin el informe), Asesino y Pícaro, Superaprendiz y Ninja, y Taekwon. Su trabajo quedó en la carpeta temporal de la sesión.

## Cambio de clase automático (v1.158, 27-nov-2026)

Pedido: «al crear un personaje nuevo, que seleccione su build, haga la misión correspondiente a la vocación, la entregue y
seleccione la vocación». Antes la app no cambiaba de clase: la troca y la segunda profesión llegan como `executavel:false` y se
terminan hablando con un NPC dentro del juego.

**Quién elige la clase: tú.**
- Un Aprendiz empieza con todo en 1, así que la app no puede adivinar la clase, y el juego avisa que «a escolha é definitiva».
  La clase sale de la build que le elijas en BOT.
- La app nunca cambia de clase con una build que escogió sola (`build_auto`). Te avisa: «elige su build» o «confirma su build».
  Tocar la misma build la confirma; antes, tocar la que ya estaba no hacía nada.

**De dónde sale cada cosa** (leído del cliente del juego):
- **La tabla de cambios** viene de `classes.json`, la enciclopedia del cliente: nivel de clase (10 para la primera, 40 para la
  segunda), nivel base, si hay que gastar todos los puntos, el Mestre (nombre, nombre dentro del juego, mapa y posición) y la
  prueba. Se carga con `herramientas/clases-del-juego.py` en `juego.json › clases`.
- **El Marco de Classe** llega por el canal nuevo de misiones (ZC 4111 `tipo:"marco"`) y trae:
  - `troca`: id, estado (`disponivel` o `bloqueada`), recusa y faltas;
  - `ofertas`: por clase, su Mestre, mapa, `viagem` y la prueba que la bloquea (`bloqueadaPorId`);
  - `provas`: las pruebas de vocação o especialização, cada una con estado, acción, objetivos de cazar y juntar, y `levaAoMestre`.
- **Las pruebas se manejan como misiones del canal nuevo**: se aceptan con `aceitar` y se entregan con `receber`, con su id. Al
  entregarlas, el servidor te lleva al Mestre.
- **El aviso «Você já pode evoluir de classe»** es ZC 4078 `{destinos:[{nomePt, mestre, mapa, viagem}]}`. El viaje se pide con
  CZ 4082 `viagem` o `mapa`.

**Cómo sigue cada personaje**: cada 30 s, la principal y cada acompañante (`PlanDeClase`):
1. **La clase siguiente** sale del camino de su build. Si ya es la última, o si es un renacimiento, no hace nada (el renacimiento
   se hace a mano).
2. **Nivel de clase**: espera hasta tener el que pide el cambio (PAR 55; la ficha al entrar).
3. **La prueba**: hace solo la de esa clase, aunque haya otras a medias (Bardo y Odalisca comparten la suya).
   - La principal la pone primera en la cola del piloto de misiones, que la acepta, caza y la entrega. El autopiloto y el pase no
     la mueven mientras tanto.
   - Un acompañante la hace con su propio piloto. El grupo no lo mueve mientras tanto, salvo su tienda. Si el servidor tarda más de
     3 min, vuelve con el grupo.
4. **El Mestre** (`MandadoDeClase`), con la troca disponible:
   - apaga el bot, viaja (repite cada 20 s) y busca al Mestre por su nombre o el NPC en su posición;
   - camina hasta 3 casillas de él y le habla; pasa los «siguiente».
   - **En el menú solo elige la única opción que nombra la clase de su build y ninguna otra.**
   - Si ninguna opción nombra una clase, elige la única que confirma («Sim», «Quero»…), y solo si lo que dijo el Mestre habla de
     esa clase y de ninguna otra.
   - En cualquier otro caso no elige nada: cierra, avisa con lo que dijo el Mestre y su menú (va al registro y al diagnóstico) y
     vuelve a cazar.
   - Si falla, reintenta a los 30 min, 1 h y 2 h; tras tres fallos seguidos, cada 6 h.
5. **Hecho**: el servidor cambia la clase (ZC_SPRITE_CHANGE2 0x01d7, tipo 0, del propio personaje). La sesión manda una ficha
   nueva (clase nueva, nivel de clase 1), la build sigue y la app avisa «X ahora es Espadachim».

**En pantalla**: «Cambio de clase» bajo la build (principal y cada acompañante) y en el diagnóstico (`Cambio de clase · nombre:`).
Avisos: elige o confirma su build, empieza la prueba, va con el Mestre, ya cambió o no se pudo.

**Comprobado**: 455 pruebas del núcleo, con 8 nuevas:
- la tabla de clases;
- la lectura del Marco y del aviso;
- las pruebas como misiones del canal nuevo;
- la decisión: solo la prueba de su clase, solo con tu build, Cruzado al 40;
- el menú del Mestre con sus casos peligrosos;
- la visita completa con un servidor simulado.

**No visto en vivo**: el Marco real, los objetivos de cada prueba y sobre todo **el diálogo del Mestre** (lo escribe el servidor). Si
su menú no nombra la clase como espera la app, no elige nada y el diagnóstico trae sus textos para ajustarlo.

### El apoyo que no compraba su equipo (v1.159)

SWATSKN (sacerdote de apoyo) era el único que no compraba su equipo. Tenía zeny de sobra (1,4 millones contra 183.000), pero estaba
en 69 % de peso, y casi todo lo que cargaba no se vende (seguramente sus pociones). Quedaba atorado entre dos topes:
- **La compra de equipo** pedía quedar por debajo del 60 % después de vender: no compraba.
- **La tienda** solo va a vender desde el 70 %, y con algo que vender: no iba.

**Ahora** la compra de equipo y el límite de peso de su viaje usan el mismo 70 % que la tienda. Si aun así no alcanza, el aviso dice
qué pesa más y no se vende, por ejemplo «Poción Azul ×120 (25 %)», para ajustar justo eso.

**Comprobado**: 455 pruebas y la compilación. **No visto en vivo.**

## Cursos del Eden solos y el arma de la build (v1.160, 27-nov-2026)

Pedido: «hay misiones dependiendo del nivel que regalan equipamiento del Eden, y a veces dejan seleccionar un arma: que hagan esas
misiones al tenerlas disponibles y seleccionen la mejor arma para su build».

**Qué cursos hace** (`PlanDeEden`): el Eden llega por el canal nuevo (`graus` → `cursos`, cada uno con `sugerido`, que es el que
el servidor recomienda para su nivel). Toma, en orden:
1. los listos para entregar;
2. los que ya están en curso;
3. si no hay ninguno en curso y hay espacio, el primer curso sugerido.

No toma los que no se pueden cazar (sin mapa, ni monstruo, ni objeto).
- **La principal** los pone en la cola del piloto de misiones, detrás de la prueba de clase y de lo que tú elijas. El piloto acepta,
  caza y entrega.
- **Los acompañantes** aceptan el mismo curso que hace la principal y siguen con el grupo: el curso avanza con lo que cazan juntos en
  ese mapa. No salen solos a cazar para el Eden, para no dejar al grupo sin su apoyo. Cuando el suyo queda listo, lo entregan.

**El arma** (`ArmaDeRecompensa`): casi todas las armas del Eden faltan en el catálogo de la app, pero el nombre dice el tipo
(«Guitarra I do Grupo Éden» → instrumento, «Dicionário…» → libro, «Revólver Valhalla…» → revólver).
- Elige la del tipo de arma de su build en la fase que le toca y, si no hay, en las fases siguientes.
- Primero busca el tipo exacto y luego la misma familia: una espada de una mano para una build de dos, por ejemplo.
- Si ninguna sirve, no elige y te avisa, como antes.

Ejemplos con las builds de la app:
- bardo al 55 → guitarra; de arquero al 30 → arco;
- sacerdote de apoyo al 65 → libro; antes del 65 → bastón;
- caballero de dos manos → sabre, si no hay espada de dos manos.

**Comprobado**: 458 pruebas, con 3 nuevas (tipo por nombre, la elección por build y fase, qué cursos toma), y la compilación.
**No visto en vivo**: el Eden real del servidor y si los cursos de los acompañantes avanzan con lo que caza el grupo. Si no avanzan,
se quedan aceptados sin estorbar (no salen solos) y lo ajusto con el diagnóstico.

### El grupo hace los cursos por turnos, y el equipo del Eden contra el de la tienda (v1.161)

Pedido: «si están en grupo, que ayuden primero a uno y luego al otro, para que no las hagan en solitario» y «si ese equipo es mejor
que el de la tienda, que mejoren el de la tienda y se lo pongan hasta que sea mejor que el del Eden; que sea algo inteligente».

**Turnos en grupo** (`edenDelGrupo`): el curso en curso de cada acompañante que caza con la principal entra al piloto de la principal
como una misión más («grupo:ranura:curso»), después de los de ella y en orden de ranura. La principal lleva al grupo al mapa del
objetivo (si el curso no dice el mapa, el más bajo del catálogo donde vive el monstruo y que abre para el nivel de todos) y caza a
ese monstruo; el acompañante suma lo que cazan juntos. Cuando su curso queda listo, sale de la cola y él lo entrega con el arma de
su build. Cada acompañante acepta su propio curso sugerido; nadie sale solo.

**El equipo del Eden en el catálogo** (`herramientas/eden-del-motor.py`, del motor del juego):
- Las 12 armaduras, capas, calzado y cascos del Eden, con su DEF, nivel, clases, ranuras y bonos. Por ejemplo, la Armadura do Grupo
  Éden: DEF 7, nivel 60, +500 HP, +50 SP y +5 DEF mágica.
- Antes no estaban, así que la app les daba valor 0 y las cambiaba por cualquier pieza de la tienda. Ahora se comparan con la misma
  cuenta de siempre («rinde igual o más»).
- No se refinan y no se venden (venta 0).
- Las armas del Eden ya venían como armas de referencia, que solo se cambian por un arma del tipo de la build. Se quedan así.

**Refinar la de la tienda para superar al Eden** (`EquipoDeBuild.refinoParaSuperar`): la pieza del Eden no crece, la de la tienda sí.
- Si la pieza de la build rinde menos que la del Eden a +0, pero la supera refinada con pasos seguros (100 %) y el Elunium u
  Oridecon ya está en la mochila (contando el de la cuenta y los brutos que purifica Dietrich), la compra y se la pone. El refino
  automático la sube.
- Si ni así la supera, la del Eden se queda.
- Ejemplo: Botas Valhalla de Iniciante (DEF 2) contra Sandalias (DEF 1): las Sandalias +2 la superan.
- Por ahora solo para armaduras, capas, calzado y cascos. El arma la sigue eligiendo el cálculo de EXP por hora.

**Comprobado**: 461 pruebas (nuevas: el Eden en el catálogo; la armadura del Eden se queda frente al Manto Sagrado; las Sandalias se
compran para refinarlas a +2 si hay Elunium y, si no, se compran los Zapatos, que rinden igual) y la compilación.
**No visto en vivo.**

### El pase siempre en grupo (v1.162)

Pedido: «ChatGPT hizo que se empezaran a separar automáticamente para ver si se hacían más rápido o si contaban los abates; quita
eso, solo lo hace más lento: que siempre anden en grupo».

Se quitaron los tres ensayos del piloto del pase que separaban al grupo:
- **La formación 2+2**: era automática con cuatro cuentas; partía el grupo en dos pares y los movía para comparar el avance.
- **La prueba de crédito en otro canal**: mandaba a un atacante a otro canal.
- **La cacería independiente**: un tanque pausaba su bot y cazaba solo.

Sus dos interruptores salieron de la pantalla del pase. Si alguno quedó a medias o con su interruptor encendido, se termina al arrancar
y todos vuelven al grupo. La verificación de caza real (solo cuenta abates y crédito, sin dar órdenes) sigue. Detalle en
`PASE_FORMACION.md`.

**Comprobado**: 461 pruebas y la compilación. **No visto en vivo.**

### Cambio de clase y Eden sin tener que entrar a aceptar (v1.163)

Pedido: «con Acólito funcionó automáticamente, pero con Espadachín tuve que entrar para aceptar al terminar la misión; que tampoco
pase con las misiones del Eden».

Lo que podía dejarlo esperando, y cómo queda:
- **El diálogo que abre el servidor solo.** Al entregar la prueba, el servidor lleva al Mestre (`levaAoMestre`) y puede abrir su
  diálogo él mismo. La app empezaba la visita hasta 30 s después, así que ese diálogo quedaba abierto y su «hablar» ya no respondía.
  - Ahora, mientras hace la prueba o va con el Mestre, la sesión sabe a qué clase va (`claseEsperada`). Si llega un diálogo del
    Mestre (en su mapa o con su nombre), la visita lo toma (`MandadoDeClase.adoptar`) y lo contesta con la misma regla.
  - Un diálogo de otro NPC no se contesta.
- **El menú del Mestre sin el nombre de la clase.** La app solo confirmaba si el Mestre nombraba la clase. Un «¿Estás listo? Sim/Não»
  o un «Mudar de classe» no los contestaba.
  - Ahora, si ninguna opción nombra una clase, confirma la única que dice que sí. Ya está con el Mestre de su clase, porque la oferta
    del servidor la llevó ahí.
  - Reconoce más formas: «Mudar», «Troca», «Evoluir», «Aceitar», «Continuar»…
  - Sigue sin confirmar nunca si el menú o lo que dijo nombran otra clase de las que se pueden elegir, ni cuando dos opciones
    dicen que sí.
- **El arma de recompensa.**
  - El piloto de la prueba de un acompañante no sabía elegir arma y se quedaba parado. Ahora la elige.
  - Las pruebas que dejan elegir arma la traen a la app (`armas`).
  - Si ninguna arma es del tipo de su build, elige la que pueda usar su clase (o las de su build) con más ATK; si ninguna, la de más
    ATK. Ya no espera a que elijas tú (vale también para el Eden).

**Comprobado**: 462 pruebas (nuevas: confirmar sin el nombre de la clase, «Mudar de classe», tomar el diálogo que abrió el servidor y
no tomar el de otro NPC, el arma que puede usar su clase) y la compilación. **No visto en vivo.**

## Cazar mejor calculado, y Estado y BOT rediseñados (v1.164, 27-nov-2026)

Pedido: «Haz los dos en un arreglo»: los dos errores de Cazar que más mueven qué mapa elige el bot, y el rediseño de Estado y BOT
que propuse.

### Cazar: la gente del canal al que entra

Antes, el tiempo para encontrar al siguiente monstruo contaba a **todos los jugadores del mapa** (el total del catálogo), aunque la
app siempre entra al canal con menos gente. Un mapa con 300 jugadores repartidos en varios canales salía hasta 3 veces más lento, y
a los mapas buenos que nunca había visitado casi no los elegía.

Ahora (`Competencia.enCanal`, `MotorDeCaza.rendimiento`):
- Si ya fue al mapa en esta sesión, usa los jugadores del canal que eligió.
- Si no, estima el canal más vacío como una parte del total del mapa: el 20 % al empezar. Sale de los canales que el juego mostró
  al viajar: 9 de 44, 6 de 47, 12 de 55, 5 de 15 y 2 de 5.
- La parte se aprende sola: cada vez que elige canal, anota cuántos había en el elegido y en todos (`MemoriaDeMapas.canal`, se
  guarda con lo aprendido).
- La misma cuenta se usa para medir el ritmo y para consultarlo (si no, el ajuste por jugador se torcía).

### Cazar: el riesgo con los agresivos y con el peso

Antes, el riesgo solo contaba el daño del monstruo que mata, y la regeneración de HP aunque fuera arriba del 50 % de peso (en el
juego, ahí ya no se regenera).

Ahora:
- **Agresivos** (`MotorDeCaza.agresivos`, la misma cuenta del simulador de riesgo):
  - En promedio, cada pelea suma lo que pega un agresivo cualquiera del mapa, por la probabilidad de que se junte uno
    (`Pelea.extraAgresivos`). Eso sube las pociones por hora.
  - La peor pelea suma al agresivo que más pega, si esa combinación pasa al menos una vez por hora. Eso sube la etiqueta de
    riesgo (seguro, con pociones, arriesgado, te puede matar) en los mapas con agresivos.
  - En grupo, el tanque también los recibe.
  - Nota nueva en el mapa: «Agresivos: en ~N % de las peleas se te suma otro…».
- **Peso** (`Viajes.conRegen`, `MotorDeCaza.regenSeg`):
  - El peso sube parejo desde lo que no vende hasta el 70 %, cuando va a vender. Solo regenera el tiempo bajo el 50 %.
  - Si lo que no vende ya pasa del 50 %, no regenera nada. Las curas del sacerdote sí cuentan siempre.
  - Vale para el motor, el simulador de riesgo y las pociones medidas.
- Lo aprendido de ritmo y de pociones eran correcciones del cálculo viejo: se olvida una vez (marca `ap_canal_v164`). Las muertes, las
  horas, la EXP y el botín medidos se quedan.

Las habilidades de área (Ventisca, Magnus, Lluvia de Flechas…) siguen contando como un golpe a un monstruo. Es el siguiente arreglo
de Cazar, más grande.

### Estado: el resumen del grupo y la ficha de cada uno

- **Resumen del grupo** (con 2 o más personajes): un renglón por personaje con:
  - un color: cian si va bien, ámbar si necesita algo, rojo si está detenido;
  - nombre, clase y nivel, con barras de base y de clase;
  - qué hace: cazando en tal mapa, en la tienda, en su praça, con el Mestre, en su prueba de clase, muerto o con el bot apagado;
  - su aviso más importante;
  - su EXP por hora, real si ya lleva 10 min y, si no, la calculada.

  Tocar un renglón abre su ficha debajo (antes eran pestañas con el nombre).
- **La ficha**, en bloques:
  - **Progreso**: cuánto falta y en cuánto tiempo sube de nivel base y de clase a su ritmo, y los niveles ganados en la sesión.
  - **Necesita atención**: sin pociones o con pocas (con los minutos que le quedan), sin build o con la build que eligió la app
    cuando ya puede cambiar de clase, peso del 80 % o más, bot apagado, lo que le falta a sus habilidades, puntos sin repartir.
  - **Sus objetivos**: cambio de clase (en qué paso va), cursos del Eden (cuáles y cuánto llevan, y los listos para entregar),
    pase de batalla (nivel, misiones por hacer, premios por recoger), praças y álbum.
  - **Rendimiento**: lo de antes, con la EXP por hora real también para la principal.
  - **Lo que tiene**:
    - su equipo ranura por ranura contra la fase de su build: ✓ puesto o uno mejor, como el del Eden; → se lo pone o lo compra
      solo; ○ pendiente;
    - las pociones, con para cuánto tiempo alcanzan, y la munición;
    - el zeny con lo ganado en la sesión, y el botín por vender.
  - **Su build**: los atributos de la fase (tiene/objetivo) y la habilidad que sigue.
- Las líneas técnicas («Combate/Apoyo observado») pasaron al Registro, con «Ver técnico».
- La línea del mapa dice la gente de tu canal y la del mapa.

### BOT: «Todo automático», una tarjeta por personaje y lo demás plegado

- **«Todo automático»**: un interruptor que junta:
  - el autopiloto en Automático;
  - la progresión de equipo;
  - el álbum;
  - las praças;
  - el pase de batalla.

  Los cursos del Eden y el cambio de clase van siempre. Apagado deja el autopiloto en «Me pregunta». Dice en una línea cómo va el mapa
  y el equipo. El pase viene encendido de entrada (si lo apagaste tú, se queda apagado).
- **Una tarjeta por personaje** conectado:
  - qué hace, qué sigue (cambio de clase o curso del Eden) y sus avisos;
  - su build, con «Elegir/Cambiar» y «Confirmar como mía» (el cambio de clase solo sigue la que elijas tú), y la build más afín a
    sus puntos;
  - en los acompañantes, «Solo apoyo».

  Tocar el nombre abre su ficha en Estado.
- **«Lo que conviene ahora»**, solo si hay algo con «Hazlo».
- **Plegados**:
  - «Cuentas y grupo»: se abre solo si aún no hay cuentas.
  - «Cupón».
  - «Ajustes avanzados»: el autopiloto (modo, reserva, horas, mejora mínima, recalcular), cada interruptor por separado con
    «¿Cómo funciona?», las misiones del pase, la config del bot del juego (con «Guardar en el juego» abajo) y «Lo que calcula el
    motor».

No cambia cómo juega el bot: solo se ordenó la pantalla.

**Comprobado**: 472 pruebas, 10 nuevas:
- el canal más vacío y la parte aprendida;
- un mapa lleno ya no sale hasta 3 veces más lento;
- olvidar el ritmo sin perder muertes ni EXP;
- la regeneración con el peso;
- los agresivos en el riesgo, las pociones, el simulador y el grupo.

También compila el APK. **No visto en vivo**: el aspecto de las pantallas nuevas solo se ve en el teléfono.

### Eden: sin pausas entre objetivos, de quién es la misión y el equipo del Eden puesto (v1.165)

Pedido: «las misiones del Eden a veces tienen varios objetivos; cuando la acepta o termina un objetivo solo dice misiones
entregadas, después de un rato continúa con el otro»; «no sé qué misiones del compañero esté haciendo»; «tienen el equipo del Eden
en la mochila, han pasado 5 u 8 minutos y no se lo han equipado».

**La pausa entre objetivos**. Tenía tres causas:
- El avance del Eden (`eden-delta`) solo trae el progreso. El siguiente objetivo, o que el curso quedó listo, llega con el Eden
  completo, que la app pedía cada 30 s a 2 min. Ahora, al cumplirse un objetivo, se pide enseguida (`EstadoMisionesV2`, y en la
  sesión de cada acompañante también).
- El curso de un acompañante desaparecía de la cola del piloto mientras no tenía un objetivo con mapa (entre un objetivo y el
  siguiente). La cola quedaba vacía, el piloto avisaba «Misiones terminadas» y lo retomaba en la revisión del minuto siguiente.
  - Ahora se queda en la cola mientras esté aceptado y sin entregar: el piloto espera en vez de darlo por terminado.
  - El curso entra a la cola apenas aparece (desde el piloto mismo).
  - Cuando cambia la lista de un acompañante, el piloto de la principal lo ve en ese momento.
- Un objetivo con solo el monstruo (sin mapa) salía como «hazlo dentro del juego». Ahora se caza en el mapa más bajo del catálogo
  donde vive ese monstruo y que abre para su nivel. Los cursos del grupo ya traen un mapa que abre para todos y ese no se cambia.
- Las revisiones del Eden pasan de cada 60 s a cada 15 s, tanto en la principal como en los acompañantes. La misma acción sobre el
  mismo curso (entregar o aceptar) no se repite en 45 s.
- «Misiones terminadas» ya solo avisa cuando en la cola había misiones que elegiste tú. Si solo eran cursos del Eden o pruebas de
  clase, queda una línea en el Registro.

**De quién es la misión**:
- La línea del piloto dice el nombre del curso: «Armas do Eden I (de Nimbe)»: Caçar 30 Poporing 12/30 · Payon 04.
- En Estado, «Sus objetivos» dice:
  - en la principal: «El grupo caza el curso de Nimbe»;
  - en ese acompañante: «El grupo caza su curso ahora»;
  - en otro acompañante con curso pendiente: «Su curso espera turno».
- En el resumen del grupo, «Cazando · mapa · su curso del Eden».

**El equipo del Eden de la mochila**. También tenía dos causas:
- Con una build, la progresión de equipo solo miraba sus piezas y, de lo genérico, el arma: el Uniforme, la Capa, el Chapéu o las
  Botas del Eden nunca entraban en la cuenta. Ahora `EquipoDeBuild.revisar` también se pone lo de la mochila que no es de la build,
  si rinde más que lo puesto con la misma cuenta de siempre (DEF, refino y bonos):
  - vale también en las ranuras que la fase no pide (el casco del medio, la capa…);
  - no cambia una pieza con cartas;
  - no pisa una ranura con una pieza de la build o con cartas, aunque sea un casco de varias ranuras;
  - prefiere la pieza de la build si la tiene en la mochila y rinde igual o más;
  - deja puesta la de la build si, refinándola con pasos seguros y el material que ya tiene, supera a la del Eden (el refino
    automático la sube).
- Mientras el piloto de misiones o el pase cazaban, la progresión no hacía nada, y con los cursos del Eden casi siempre estaba
  activo. Ahora, con misiones en curso, se pone lo que ya está en la mochila, sin viajes a la tienda ni al refinador:
  - entre piezas espera 30 s (antes 3 min) y revisa la siguiente a los 45 s;
  - para un acompañante, ponerse lo suyo ya no exige que esté en tu mapa y canal.
- Las armas del Eden de referencia que ya están en la mochila se prueban con el cálculo de EXP por hora y se ponen si rinden más.
  No se compran a ciegas.
- El arma del Eden puesta se puede cambiar por otra mejor de su mismo tipo o por el tipo de la build. Las demás armas de referencia,
  solo por el tipo de la build, como antes.

**Comprobado**: 479 pruebas, 7 nuevas:
- pedir el estado al cumplir un objetivo;
- el monstruo sin mapa;
- el curso del grupo no va a un mapa que solo abre para la principal;
- el equipo del Eden de la mochila se pone, también en una ranura que la build no pide;
- la de la build se queda si refinándola la supera, y con cartas no se cambia;
- el arma del Eden de la mochila se puede poner pero no comprar.

También compila el APK. **No visto en vivo.**

## Cambio de clase que no encontraba al Mestre, y la revisión a fondo de la v164 y la v165 (v1.166, 27-nov-2026)

Pedido: «Revisa a fondo detallado para que no tenga errores; también no elige la clase, dice que no encuentra el NPC; la misión
te da la opción de teletransportarte al NPC; busca las causas a detalle de todo y de la última actualización también».

### El cambio de clase

**Por qué no encontraba al Mestre.**
- El botón «Ir até o NPC» del juego manda el pedido de viaje (CZ 4082) con la clave del Mestre (`viagem`, p. ej.
  `mestre-espadachim`); visto en el cliente del juego. La app manda el mismo pedido.
- Al llegar, la app buscaba al Mestre solo por su nombre de la enciclopedia o a 2 casillas de sus coordenadas. Si en este servidor
  el NPC se llama distinto (el Capitán de la Caballería no tiene nombre «en el juego» en la enciclopedia), no lo reconocía y a los
  60 s se rendía.
- Además, si ya estaba en el mapa del Mestre, no usaba la clave de viaje (que deja al lado de él).

**Ahora** (`MandadoDeClase`):
- Usa la clave de viaje aunque ya esté en el mapa, y espera a que el viaje la mueva.
- Reconoce al Mestre:
  - por su nombre;
  - si no, por pistas: palabras de su nombre o de la clase, las coordenadas de la enciclopedia (3 casillas) o el NPC más cercano
    a donde la dejó el viaje (7 casillas).
- No toma portales ni NPCs invisibles.
- Con un NPC encontrado por pistas, no confirma un «Sim» que no hable de la clase o del cambio. Si no contesta en 8 s o no era
  el Mestre, prueba otro (hasta 4).
- Si en 60 s no lo ve, viaja una vez más con la clave.
- Al rendirse, anota en el Registro los NPCs que veía, con su nombre y distancia, para saber cómo se llama en este servidor.
- Tras un intento fallido reintenta a los 10 min (antes 30), luego 30, 60 y cada 6 h.

**Los puntos de habilidad.**
- Las segundas clases (y el Justiceiro y el Ninja) piden gastar todos los puntos de habilidad (`pontosGastos`).
- Si la build ya no pedía más habilidades de esa clase, los puntos quedaban guardados y el Mestre nunca la cambiaba.
- Ahora, con el nivel de clase listo y la build elegida por ti, la sesión gasta los que sobran en habilidades que el servidor deja
  subir. Lee del árbol cuáles se pueden subir, con prioridad a las pasivas útiles (maestrías, recuperación, esquiva, Doble
  Ataque…).

### Lo que encontró la revisión de la v164 (Cazar)

- **Peso de cada uno.** Cada acompañante calcula su regeneración y sus pociones con su propio peso. Antes usaba el de la
  principal (`viajesPropios`).
- **Calibración.** La calibración general del ritmo se pone en 1 una vez (`ap_calibracion_v166`): se aprendió con la competencia
  vieja y en grupo no se vuelve a medir.
- **Nota del peor caso.** Si la peor pelea es con un agresivo encima, el mapa lo dice aunque en promedio sumen poco. Antes el
  riesgo podía subir sin explicación.
- **Mapas de un solo canal.** Se anota la gente de verdad, sin torcer la parte aprendida de los mapas con varios canales.
- **Simulador de riesgo.** El agresivo que se suma se elige según cuántos hay de cada uno, igual que en el motor.
- **Pruebas.** Las que no fallaban al quitar lo que probaban ahora sí fallan: el tanque en grupo, la peor pelea y la parte
  imposible del canal.

### Lo que encontró la revisión de la v165 (Eden y equipo)

- **Forja en plena misión.** Con misiones en curso ya no puede ir a la forja. Si lo de la mochila no actuaba, antes seguía hasta
  el refino.
- **Casco de dos ranuras.** Unas Gafas de la build (arriba y medio) se ponían y se quitaban sin fin. Ahora la pieza de la mochila
  se compara con todo lo que saca de su lugar, las piezas de la build no entran por ahí y una ranura ocupada por la build no se
  toca desde las ranuras que la fase no pide.
- **Piezas con cartas.** Una pieza de la mochila con cartas no se pone sola: puesta, ya no se cambiaba nunca.
- **Refinar para superar al Eden.** Solo se cuenta con eso si hay forja ahora (sin misiones) y el zeny alcanza dentro de lo que
  el refino se permite gastar. Si no, se pone la del Eden.
- **Mapa para un monstruo sin mapa.** Con el grupo, se elige uno que abra para el de menor nivel.
- **Arma del Eden puesta.** Solo se cambia por otra de la mochila: el ATK de referencia de algunas no es fiable (el Revlover I
  figura con 4).
- **«Misiones terminadas».** Avisa cuando se acaban las que elegiste tú, aunque queden cursos del Eden. Un curso del grupo sin
  mapa para todos espera, sin el aviso de «hazlo dentro del juego».

### Lo que encontró la revisión de la pantalla (v164)

- **«Todo automático».** La app lee lo guardado del autopiloto al abrir. Antes, tocarlo antes de conectar guardaba los valores de
  fábrica encima de tu reserva, horas y mejora mínima.
- **«Sin guardar» falso.** Ya no sale cuando el autopiloto cambió la config del bot.
- **«No seguir build».** Ya no sale como aviso ni en ámbar.
- **«Confirmar como mía».** En un acompañante se ve al momento.
- **Textos viejos del piloto.** Se borran al desconectar y no se muestran sin la principal cazando.
- **EXP por hora.** La misma regla en el resumen y en la ficha. A un apoyo puro no se le calcula la EXP de clase sin EXP real.
- **Pestaña BOT.** Ya no se rearma cada 3 s con el líder en el navegador.
- **Resumen del grupo.** Lee cada personaje una sola vez por repintado.

### Comprobado

- **Pruebas:** 493, 14 nuevas:
  - el Mestre por coordenadas, por pistas y por cercanía, probar otro NPC y no confirmar un «Sim» ajeno, el segundo viaje y el
    registro de NPCs;
  - gastar los puntos antes del cambio;
  - el casco de dos ranuras, la pieza con cartas, refinar sin forja o sin zeny, el arma del Eden;
  - el peso de cada personaje, la peor pelea y el tanque en grupo.
- **Prueba negativa:** con el código de antes, la del casco reproduce el pone-y-quita y la del tanque en grupo falla.
- **APK:** compila.
- **No visto en vivo.**

### Ponerse lo de la mochila en el momento, en paralelo con todo (v1.167)

Pedido: «sigue tardando demasiado en ponerse el equipo; da prioridad a las misiones o lo que sea que esté haciendo, ¿no puede
hacer varias cosas a la vez?».

**Por qué tardaba.** Ponerse algo de la mochila pasaba por la progresión de equipo, y esta solo actuaba en la vuelta del
autopiloto (cada 3 min). Además la vuelta se posponía:
- si el cálculo había quedado viejo (cambió el mapa, cosa constante con los cursos del Eden);
- si la principal o un acompañante estaba viajando, comprando o con la config pendiente;
- si alguien tenía menos del 70 % de HP;
- si el plan ya no coincidía con el mapa de ahora.

Entre una pieza y otra esperaba además 30 s y la siguiente vuelta. Con varias piezas del Eden podían pasar muchos minutos.

**Ahora** (`DeLaMochila`, `ServicioCaza.ponerseDeLaMochila`):
- Cada 8 s, cada personaje mira su mochila y se pone ya lo que rinde más que lo puesto:
  - la pieza de la build;
  - el equipo del Eden y lo que cayó, con las reglas de la v1.166 (sin cartas, sin pisar ranuras de la build ni el pone y quita);
  - el arma que el cálculo de EXP por hora del autopiloto ya eligió, si ese plan sigue valiendo con lo que lleva puesto, aunque
    haya cambiado de mapa (firma sin el mapa).
- Va en paralelo con las misiones, el pase y la caza: ponérselo no lo mueve ni interrumpe al bot.
- Solo lo frenan:
  - no estar en el mapa o tener la conexión aún inestable;
  - estar muerto o viajando;
  - un mandado con NPC (tienda, forja, praça, Mestre);
  - su bot apagado por ti.
- Necesita la progresión de equipo encendida y el autopiloto en Automático.
- Una pieza que el servidor no pone se reintenta a los 2 min; tras 3 intentos, a la hora.
- La progresión de antes queda para las compras, el refino y las armas.

**Comprobado**: 495 pruebas (nuevas: el equipo del Eden se pone de a una pieza y sin repetir lo recién intentado; el arma del
autopiloto se pone aunque cambie el mapa, pero no si cambió lo que lleva puesto) y la compilación. **No visto en vivo.**

### Ronda de errores (v1.168)

Pedido: «por ahora céntrate en buscar y corregir errores». Hubo cuatro revisiones en paralelo:
- el código de la v1.166 y la v1.167;
- la sesión y la conexión;
- la orquestación del servicio;
- la tienda, la venta, el refino y la munición.

Además hubo una propia (misiones, piloto, roles, fragmentador, lectura del bot, casillas y juego a mano). Cada hallazgo se
comprobó en el código antes de corregirlo.

**Misiones**
- **La cola del piloto se vaciaba en cada viaje o reconexión.** Al entrar a otro servidor de mapa se borraba lo del canal nuevo.
  La lista del canal viejo (sin el Eden, el tablero ni las pruebas) llegaba primero, y el piloto quitaba de su cola lo que no
  venía. Ahora:
  - lo del canal nuevo se queda hasta que llega el estado nuevo;
  - la lista vieja no reemplaza a la nueva si el servidor anuncia el canal nuevo (solo si este no contesta en 1 min);
  - una misión que falta en la lista, y que el piloto no mandó entregar, se espera 1 min antes de quitarla.
- **«Misiones terminadas» falso.** Se contaba antes de decidir, y una misión que faltaba de la lista contaba como tuya. Ahora se
  cuenta después, y lo que puso la app (Eden y pruebas) se recuerda aparte.
- **Aviso de prueba de clase cada 30 s.** El piloto manda al final lo que solo espera más de 2 min, y la app la volvía a poner
  primera con otro aviso. Ahora hay un aviso por prueba, y solo se adelanta si puede avanzar.
- **Acompañante fuera del grupo para siempre por su prueba.** Si su piloto se quedaba sin la prueba o solo esperaba, no volvía
  con el grupo: un apoyo dejaba al grupo sin curas. Ahora la prueba se vuelve a poner. Si solo espera más de 2 min, vuelve con el
  grupo 10 min y lo reintenta.
- **Rechazos de los acompañantes.** Su Eden y su prueba dejan de insistir tras dos rechazos en 10 min (antes, cada 45–60 s).
- **«¡Cayó…!» para siempre.** El objeto de una misión de juntar seguía buscado tras entregarla, y avisaba de cada uno que recogía.
  Ahora se quita al terminar, y como mucho hay un aviso cada 5 min por objeto.
- **El pase en el grupo de otro líder.** Ahora se termina: devuelve tus ignorados y suelta al autopiloto. También si quedó puesto
  de antes de reiniciar el servicio.

**Cambio de clase**
- **Una visita fallida al Mestre no contaba.** Si fallaba al leer su menú (un paquete), no sumaba el fallo y la app volvía a ir
  cada 30 s. Ahora cuenta, termine donde termine: espera 10 min, 30 min, 1 h y luego 6 h.
- **Tras cambiar de clase se quedaba en la ciudad del Mestre.** Al entregar la prueba el servidor la lleva con el Mestre, y la
  vuelta era esa ciudad sin bot. Ahora vuelve al último mapa donde cazó.
- **Búsqueda del Mestre.**
  - El orden es: su nombre, el NPC de las coordenadas de la enciclopedia, el más cercano con palabras de su nombre o de la clase,
    y el más cercano a donde dejó el viaje. Antes cuatro guardias «Cavaleiro de Prontera» tapaban al Capitão y se gastaban los
    intentos.
  - Un NPC al que no llega en 25 s se deja, y no cuenta entre los 4 intentos.
  - Si sale del mapa del Mestre, vuelve con la clave de viaje.
  - La llegada cuenta solo con un salto real, no con un paso del bot que se acaba de apagar.
- **Nunca un «Sim» para desistir.** Con un NPC encontrado por pistas, el diálogo tiene que hablar del cambio de clase con frases
  («mudar de classe», «tornar-se»…), ya no con «prova» o «troca» sueltas. A una pregunta para desistir, cancelar o perder algo no
  se le contesta con un «Sim» a secas, ni siquiera al Mestre.
- **Puntos de habilidad.** Si la respuesta del servidor tardaba más de 4 s, la habilidad de la build quedaba saltada y el punto se
  gastaba en un relleno (no vuelve). Ahora se reintenta la de la build hasta 3 veces antes del relleno. Al cambiar de build no se
  rellena hasta que la app lo vuelva a confirmar.

**Equipo y refino**
- **Una pieza de la mochila que no se pone frenaba todo.** El plan del autopiloto se quedaba en ella, y ese personaje no compraba
  nada ni cambiaba de arma. Ahora lo de la mochila lo pone solo `DeLaMochila`, y el plan queda para comprar y para el arma.
- **Pedía comprar otra vez lo que ya tenía.** Con el equipo del Eden puesto y la pieza de la build en la mochila, pedía comprarla
  de nuevo y se rechazaba el viaje entero. Ahora:
  - nunca se compra una pieza que ya está en la mochila;
  - la de la mochila se pone si el refino automático la sube por encima (con material, zeny y viajes a la forja); si no, lo
    puesto se queda;
  - en la tienda, lo que ya tiene sale del viaje y lo demás se compra.
- **Una copia de repuesto bloqueaba todo el refino del personaje.** Ahora se refina la siguiente pieza lista. Con otra igual en la
  mochila, no se cuenta con refinarla.
- **Material de la cuenta.** El Elunium y el Oridecon «de la Cuenta» se suman al común también al revisar la ficha de la forja.
  Lo que diga el servidor manda.

**Tienda y pociones**
- **Viajes que no podían comprar.** Con la mochila al 68 % o más de lo que guardas, iba por pociones cada 10 min y volvía sin
  nada. Mientras tanto, el acompañante no compraba equipo ni refinaba. Ahora:
  - una tanda mínima de 8 se compra hasta el 75 %; más no, porque con el botín que junta hasta el siguiente viaje podría pasar
    del 90 %, donde ya no ataca;
  - si ni así cabe, no va y lo anota en el registro (cada 30 min);
  - si el viaje es por SP, compra primero las de SP.

**Sesión**
- **Config que no se guarda.** El tope de 3 reintentos nunca aplicaba, porque la cuenta volvía a cero con cada copia, y el bot
  quedaba apagado. Ahora hay 3 reintentos y después sigue con la config que tiene el servidor.
- **Lectura de la config del juego.** Una lectura fallida ya no sale vencida. Antes se repetía al instante y paraba el hilo de
  las sesiones otros 24 s por cuenta.
- **Lista de equipo 0x0b0a.** Leía un byte de más por objeto. Hoy el servidor manda la otra lista.

**Pantalla**
- **Cierre de la app.** El botín se escribía en un hilo y la pantalla lo leía en otro sin candado. Al recoger algo nuevo mientras
  repintaba, la app se cerraba.

**Anotado, sin cambiar**
- El cálculo del grupo, los roles y la tienda del acompañante siguen con el peso de la principal.
- Los relojes de la sesión van con la hora del teléfono.

### Comprobado

- **Pruebas:** 513, 18 nuevas:
  - 15 en `RondaV168Test`;
  - 3 del piloto, que también comprueban que lo entregado y los cursos del grupo salen sin esperar.
- **Pruebas actualizadas:** 2, la de la misión que ya no existe y la del plan del director.
- **Prueba negativa:** con el código de antes fallan las 15 de `RondaV168Test` y las dos de la cola del piloto. Cada una falla con
  su síntoma: la cola vacía, los fallos del Mestre en 0, la vuelta a la ciudad, el «1 de 3» para siempre, la compra repetida, el
  material que «falta» y `ConcurrentModificationException`.
- **APK:** compila.
- **No visto en vivo.**

### El equipo del Eden de los cursos más altos y el cambio de mapa (v1.169)

Pedido: «no está cambiando de mapas automáticamente; aún hay equipo del Eden en la mochila: inicial, intermedio y más, y solo
se equipó una parte del intermedio».

**El equipo del Eden**
- **Causa.** El catálogo trae todas las piezas Valhalla y del Grupo Éden, salidas del motor del juego. Pero la herramienta que
  las agrega (`herramientas/eden-del-motor.py`) no leía tres cosas:
  - la regeneración de HP y SP: lo único que separa las Botas Valhalla de Iniciante (10 % y 2 %), Intermedias (12 % y 4 %) y
    Avanzadas (14 % y 6 %), las tres con DEF 2;
  - los atributos, que el motor trae aparte: la Armadura del Grupo Éden da STR, INT y DEX +1, y las Botas IV dan AGI y VIT +1;
  - el daño neutro que se quita: −10 % en las capas del Eden.
- Para la app, las tres botas valían lo mismo (2.0) y nunca se ponía las de un curso más alto. El uniforme sí cambiaba, porque
  su DEF y su HP ya se leían: por eso se puso «una parte del intermedio».
- **Ahora:**
  - la herramienta los lee y el catálogo los trae;
  - `EquipoDeBuild.valor` cuenta la regeneración (0,05 por punto) y el daño neutro (0,5 por punto, la mitad de lo que valdría en
    DEF, por prudencia);
  - se ve en la pantalla: «regeneración de HP %», «menos daño neutro %».
- Lo que pide más nivel sigue en la mochila hasta tenerlo: Intermedio desde el 26, Avanzado desde el 40 y el Grupo Éden desde el
  60. Lo de un curso anterior queda guardado (no se vende: vale 0 en la tienda).
- **Consecuencia:** unas Sandalias de la build superan a las Botas Valhalla de Iniciante a +3, ya no a +2. Con material y viajes
  a la forja se ponen y se suben; si no, se quedan las del Eden.

**El cambio de mapa**
- **La config de combate le quitaba el turno al mapa.** El autopiloto aplica primero la config (papel, habilidades y pociones), y
  ese mismo turno ya no cambia de mapa. Si la config cambiaba en cada vuelta, el mapa no cambiaba nunca. Pasaba con:
  - un apoyo que pausa y reanuda sus ataques según el SP;
  - una poción que el servidor no deja en la config (esa no tenía tope de reintentos).
- **Ahora:**
  - si la vuelta anterior aplicó config y hay un cambio de mapa pendiente, va primero el mapa (el mapa nuevo trae su config);
  - las mismas pociones se mandan como mucho 2 veces;
  - el equipo ya no frena el mapa: ponerse algo no lo mueve, y un viaje a la tienda lo deja ocupado (entonces el mapa espera
    solo).
- **El pase se quedaba para siempre en una misión que no avanza.** Si en 20 min cazando en su mapa no baja lo que falta (el
  servidor no lo cuenta, o casi no sale), deja ese monstruo y sigue con otra misión. Si no queda ninguna, el autopiloto vuelve a
  elegir el mapa. Al subir de nivel lo vuelve a probar.
- **Quién decide el mapa.** Mientras el piloto de misiones (los cursos del Eden) o el pase cazan algo, el mapa lo eligen ellos:
  el del objetivo, o el que más rápido mata a ese monstruo. El autopiloto elige el suyo cuando no hay ninguno de los dos. La
  línea «Mapa:» de «Todo automático» dice cuál decide ahora.

### Comprobado

- **Pruebas:** 518, 5 nuevas (`EdenEquipoV169Test`):
  - el catálogo con la regeneración, los atributos y el daño neutro;
  - cada bota de un curso más alto rinde más;
  - las Intermedias desde el nivel 26 y las Avanzadas desde el 40;
  - el uniforme Avanzado desde el 40;
  - la Capa Valhalla contra la capa de la tienda.
- **Pruebas actualizadas:** 4, las de Sandalias contra las Botas Valhalla: ahora +3 y con más Elunium.
- **Prueba negativa:** con el código y los datos de antes fallan las 3 de las botas (todas valían 2.0 y a nivel 30 no se ponía
  las Intermedias). Las del uniforme y la capa ya pasaban y quedan de guardia.
- **Sin prueba de unidad:** el orden del autopiloto y el vigilante del pase están en la app; compila.
- **APK:** compila.
- **No visto en vivo.**

### La prueba de clase del acompañante de apoyo (v1.170)

Pedido: «el acompañante tiene su misión de cambio de clase y solo se queda apoyando; no van a hacer la misión».

**Causa.** El acompañante hace su prueba solo: el grupo no lo mueve mientras tanto. Pero su config seguía siendo la del grupo, y
ahí un Acólito o un Sacerdote (o uno marcado «solo apoyo») solo cura y da buffs: postura de apoyo, sin ataques. Iba al mapa de su
prueba, o se quedaba, y nunca mataba a los monstruos de la prueba. Además:
- con el pase cazando en otro mapa, su config ni se recalculaba;
- cada minuto, la config del grupo le ponía los ignorados de la principal encima de los de la prueba;
- marcado «solo apoyo», su bot solo se encendía con la postura de solo apoyo.

**Ahora** (`Autopiloto.calcularAcompanante(enPrueba)`, `ServicioCaza.configurarAcompanante`):
- En su prueba, su papel es el de alguien que caza solo:
  - el Acólito o Sacerdote de apoyo pasa a apoyo y ataque, con su Curar para sí mismo;
  - la marca «solo apoyo» no cuenta mientras dura la prueba.
- Viaja a la prueba ya con esa config y con los ignorados de la prueba (todos menos los que pide), y la conserva aunque el pase
  esté en otro mapa.
- Su bot se enciende aunque esté marcado «solo apoyo».
- Al terminar la prueba (o si vuelve con el grupo porque solo espera), su config de grupo vuelve enseguida.

**Lo que tiene que estar:** la build del acompañante confirmada por ti («Confirmar como mía»). El cambio de clase es definitivo,
y con una build elegida por la app solo avisa. Si un paso de la prueba es hablar con un NPC, ese lo haces tú; mientras tanto
vuelve con el grupo y lo reintenta cada 10 min.

### Comprobado

- **Pruebas:** 520, 2 nuevas (`PruebaDelApoyoV170Test`):
  - en el grupo el Acólito de apoyo solo apoya; marcado «solo apoyo», ni solo ataca; en su prueba (solo y sin la marca) apoya y
    ataca;
  - con ese papel su postura ataca y su Curar va para sí mismo.
- **Prueba negativa:** no aplica. Esas dos pruebas describen la regla del núcleo, que no cambió. El arreglo (calcular su config
  como si cazara solo durante la prueba) está en la app.
- **APK:** compila.
- **No visto en vivo.**

### El grupo caza junto la prueba de clase del acompañante (v1.171)

Pedido: «Necesito que los del grupo lo ayuden, se ayuden entre sí».

**Antes.** Desde la v1.170 el acompañante hacía su prueba de clase solo: se separaba del grupo, iba al mapa de la prueba y cazaba
hasta terminarla. El grupo seguía en lo suyo sin él.

**Ahora** la caza el grupo junto, como los cursos del Eden de los acompañantes (`ServicioCaza.pruebasDelGrupo`,
`pilotearPruebaAcompanante`, `PilotoDeMisiones.delGrupo`):
- Con el grupo de la app (tu principal líder en la app, el grupo encendido, el piloto sin pausa), su prueba entra al piloto de
  misiones de la principal como «grupo:ranura:prueba» (tipo «prueba-grupo»):
  - va primero en la cola; si la principal tiene su propia prueba de clase, después de esa;
  - si el objetivo no trae mapa, el más bajo donde vive el monstruo y que abre para el de menor nivel del grupo;
  - la principal lleva al grupo ahí y todos cazan juntos;
  - el acompañante sigue al líder como siempre, y acepta y entrega su prueba él.
- En el grupo, el de apoyo también ataca: un Acólito o Sacerdote (o uno marcado «solo apoyo») pasa a apoyo y ataque mientras el
  grupo caza su prueba. Sus curas y buffs siguen yendo al grupo.
- Con la prueba pendiente no acepta un curso del Eden nuevo (el que ya está listo sí lo entrega).
- La hace solo, como en la v1.170:
  - sin grupo de la app (otro líder, el grupo apagado o tu principal en el navegador);
  - con el piloto en pausa, o con la principal en su praça;
  - si en 20 min cazándola con el grupo (en ese mapa y con él ahí) la prueba no sube nada: el grupo no le suma, y esa prueba la
    termina solo.
- Al salir de la prueba, su config de siempre vuelve aunque el autopiloto esté apagado. Antes se quedaba con la de la prueba,
  ignorando todo menos el monstruo de la prueba.
- La pantalla dice «El grupo caza la prueba de clase de …» (antes decía «el curso»). En el acompañante dice «en su prueba de
  clase, con el grupo».

**Lo que no se sabe todavía:** si el servidor le cuenta al acompañante lo que matan los demás del grupo. Con los cursos del Eden
el grupo ya caza así. Si no le cuenta, a los 20 min sin avance la hace solo.

### Comprobado

- **Pruebas:** 524, 4 nuevas (`PruebaConElGrupoV171Test`):
  - la prueba del grupo se caza en el mapa que trae, ignorando a los demás;
  - sin un mapa que abra para todo el grupo, espera: no la manda a un mapa que solo abre para la principal ni dice «hazlo dentro
    del juego»;
  - cuando queda lista sale enseguida de la cola de la principal;
  - con apoyo y ataque en el grupo, su postura ataca y su Curar sigue yendo al grupo.
- **Prueba negativa:** con el piloto de antes falla la de «sin un mapa, espera». El tipo «prueba-grupo» no se conocía: el piloto
  buscaba el mapa por su cuenta (la mandaba a Payon 04) en vez de esperar uno que abra para todo el grupo. Las otras tres ya
  pasaban y quedan de guardia.
- **Sin prueba de unidad:** la cola de la principal, el cambio de papel y el vigilante de 20 min están en la app; compila.
- **APK:** compila.
- **No visto en vivo.**

## Las armas del Eden: datos, premio, cuándo ponérselas y la build (v1.172, 28-nov-2026)

Pedido: «revisa a fondo los ítems del eden, que seleccione correctamente las armas, que se las ponga si son mejores etc que compare
con los ítems de build, necesito un sistema inteligente en todo aspecto».

### Lo que encontró la revisión

1. **Faltaban las armas.** De las 32 armas del Eden que trae el motor del juego, a la app le faltaban 17: las de Iniciante (nivel 26)
   e Intermedio (nivel 40) de casi todos los tipos (espada, sable, maza, bastón, arco, daga, revólver) y la Guitarra I. Las otras 15
   iban como «armas de referencia», sin el ATK mágico ni la INT de los bastones. Por eso:
   - nunca las comparaba ni se las ponía;
   - con una puesta, el tipo de arma salía «Unknown»: sin habilidades de arma, sin maestrías y sin cálculo de armas, y para elegir
     mapa contaba como un arma de 0 ATK.
2. **El premio.** Miraba solo el arma principal de cada fase de la build, no sus alternativas. Si el premio no traía el tipo de su
   build, tomaba la de más ATK conocido: al bardo le podía tocar el revólver, el único con ATK en los datos.
3. **Ponérsela.**
   - El de apoyo nunca cambiaba de arma.
   - El mínimo de mejora (5 %) valía también para lo gratis de la mochila.
   - La regla de tipos solo seguía a la build del pistolero, el bardo y la odalisca. Un Arquero con build de bardo no mejoraba ni su
     arco (la build pedía instrumento, que un Arquero no puede usar); un espadachín de build de dos manos no pasaba nunca a la espada
     de dos manos, ni dejaba el escudo.
4. **El cálculo.**
   - Los bonos del equipo no contaban: un arma con DEX +2 rendía igual que una sin nada, y no se veía la precisión −5 o −10 de los
     revólveres.
   - Al probar una espada de dos manos no contaba la Rapidez a Dos Manos del Caballero (30 % más rápido), así que salía peor que la
     de una mano.
5. **La forja.** Un rechazo permanente («esta pieza no acepta refino», «ya está en el tope») se reintentaba cada hora.

### Ahora

**Los datos** (`herramientas/eden-del-motor.py`): las 32 armas en el catálogo, con los números del motor:
- ATK, ATK mágico y la INT de los bastones (+2, +3 y +4);
- la precisión −5 de los revólveres;
- nivel (26, 40 o 60), clases, dónde va y género (la Guitarra I es de bardo y el Látigo I de odalisca).

No se venden ni se compran. Vienen refinadas de fábrica (la Guitarra I, a +5) y no se pueden refinar más: en el juego no da la opción.
La app lee de la mochila el refino que trae cada pieza y lo cuenta al compararla (la Guitarra I a +5 da 150 de ATK, más que la
Guitarra de la tienda a +0). Tampoco van a la forja los dos sombreros del Eden, que el motor marca como refinables y que antes la app
podía llevar.

**El premio** (`ArmaDeRecompensa.elegir`), en este orden:
1. el tipo de la fase que le toca (cualquiera de las armas que acepta) y el de las siguientes, primero exacto y luego de la familia;
2. el tipo del arma que lleva puesta;
3. el de sus fases de antes, de la más cercana;
4. una que pueda usar su clase, con su género;
5. cualquiera.

Entre las del mismo paso, la de más ATK; bastón y libro, por su ATK mágico e INT. Con las armas de Iniciante:
- espadachín al 30 → sable; caballero de dos manos al 50 → espada de dos manos;
- sacerdote de apoyo → bastón; sacerdote de batalla → maza;
- bardo al 50 (el premio no trae instrumento) → arco, no la daga de más ATK.

**Ponérsela** (`DirectorDeEquipo`):
- **El que caza:** decide el cálculo de EXP por hora, como antes.
  - Si es de la mochila (gratis), basta con que rinda 1 % más; el 5 % es para comprar.
  - Si es de su mismo tipo y no pierde nada (ATK, magia y bonos iguales o más), se la pone aunque en ese mapa rinda igual: en uno más
    difícil rinde más.
- **El de apoyo y el que caza con magia** (`armaSinPerder`): el arma de la mochila que rinde igual o más en todo y más en algo. Cuenta
  el ATK con refino, el ATK mágico (el fijo y el porcentaje en una sola cuenta), los atributos, HP, SP y los demás bonos. Va de su tipo
  o del que pide la build, y sin quitar un escudo. Por ejemplo, para el Acólito de apoyo:
  - con el Bastón se pone el Bastón Valhalla (ATK 15 → 60, ATK mágico +125, INT +2);
  - con el Bastón del Superviviente (DEX +2, HP +300) se queda con el suyo: el del Eden no tiene esos bonos.
- **El que caza con magia** no cambia a un arma de menos ATK mágico o INT (el cálculo de EXP no lo ve).
- **La regla de tipos sigue a la build en todas** (`armasDeLaBuild`), con los tipos que su clase ya puede usar. El Arquero de build de
  bardo mejora su arco hasta ser Bardo. La espada de dos manos que pide la build puede quitar el escudo si el riesgo no sube.
- **El arma del Eden nunca se compra.** La puesta se cambia por una de la tienda solo si el cálculo dice que rinde más. Antes no se
  cambiaba nunca, y el revólver de Iniciante tiene ATK 4: una Pistola de Seis Tiros rinde más.

**Contra la build:** con el arma del Eden puesta, la revisión de la build muestra las dos cuentas: «del Eden, ATK 147; la de la build,
ATK 130 a +0».

**El cálculo** (`Proyeccion.conPieza`):
- los bonos de la pieza que entra contra los de la que sale (STR, AGI, DEX, INT, LUK, precisión, esquiva, crítico, ATK y HP);
- la Rapidez a Dos Manos y la Adrenalina se quitan o se ponen según el tipo de arma (`Luchador.aceleraCon`).

**La forja:**
- Nada del Eden va a la forja: ya viene refinado y no se puede subir más.
- `RefinoServidor.anotarTasa`: «no acepta refino» y «ya está en el tope» quedan como 0 %, y no se vuelve por esa pieza (antes, un
  viaje a Prontera cada hora). «Quítate la pieza» no cuenta: la app se la quita antes.

**Lo que hay que saber:**
- A veces más ATK casi no cambia la EXP por hora: el arma no es lo que limita. De ahí la regla de «no pierde nada».
- El revólver de Iniciante sale con ATK 4 porque así lo dice el motor del juego.

### Comprobado

- **Medido con el cálculo de la app:**
  - espadachín al 30, de la Tsurugi (ATK 130) al Sable del Eden (147): de +1 a +4 % de EXP por hora, 0 % en mapas fáciles;
  - Caballero al 50, de la Tsurugi a la espada de dos manos del Eden, con sus maestrías y la Rapidez: de +34 a +42 %. Sin contar la
    Rapidez (como antes) habría salido apenas entre +5 y +10 %.
- **Pruebas:** 538, 14 nuevas (`EquipoDelEdenV172Test`):
  - las 32 armas con los números del motor; ninguna se compra; esDelEden reconoce las Valhalla;
  - con una puesta, el tipo y el ATK ya se saben;
  - el premio por la fase, por las fases de antes, por el arma puesta y por el género;
  - el espadachín se pone el sable del Eden; el Arquero de build de bardo mejora su arco; el Caballero pasa a la espada de dos manos;
  - el de apoyo se pone el bastón del Eden si no pierde nada, y no si pierde;
  - el revólver de Iniciante se deja por uno de la tienda y el Intermedio no;
  - los bonos cuentan al comparar; la revisión de la build muestra las dos cuentas;
  - la forja que dice «no acepta refino» ya no se vuelve a planear;
  - armaSinPerder no cambia un arma desconocida ni una con cartas.
- **Pruebas actualizadas:** 4, que daban por hecho que las armas del Eden eran de referencia. Ahora: se pueden poner de la mochila pero
  no comprar, y cambiarlas por una de la tienda lo decide el cálculo.
- **Prueba negativa:** con el código y los datos de antes fallan 11 de las 12 que se pueden correr allá. La que pasa, la del género, ya
  funcionaba.
- **APK:** compila.
- **No visto en vivo.**

### El refino, revisado a detalle (v1.172)

Pedido: «revisa a detalle si hay problemas con los refinamientos, todo debe estar correcto».

**Revisado y bien:**
- **La tabla:** seguro hasta +4 en armadura y +7, +6, +5 y +4 en armas de nivel 1 a 4; Phracon, Emveretarcon, Oridecon y Elunium
  según la pieza; 2 Oridecon o Elunium por intento; el costo en zeny y la probabilidad de cada nivel; arriba del nivel seguro puede
  bajar un nivel y nunca se rompe.
- **El plan** (`PlanDeRefino`):
  - solo lo puesto;
  - el de apoyo no refina su arma;
  - el Oridecon y el Elunium de la cuenta cuentan como los comunes;
  - un cuarto del saldo como tope (el de apoyo, el 10 % y hasta 25 000);
  - lo que el servidor dio en 0 % no se vuelve a planear.
- **La forja** (`MandadoDeRefino`):
  - va a Prontera, se quita la pieza y pide la ficha;
  - gasta solo si la ficha coincide con lo planeado (material, cantidad, precio y la reserva de zeny);
  - sigue con el nivel siguiente si alcanza;
  - se vuelve a poner la pieza y regresa a cazar.

  La mochila se actualiza con el nivel nuevo antes de decidir el siguiente paso.
- **La purificación** con Dietrich (5 brutos → 1 puro).
- **Las cuentas:** el ATK por refino según el nivel del arma (+2, +3, +5 y +7 por nivel) y ~0,7 de DEF por nivel en armadura.
- **La lectura del refino** en las dos listas de la mochila.

**Encontrado y corregido:**
1. **Lo recibido llegaba en +0.** El aviso de «recibiste un objeto» que usa este servidor (ZC_ITEM_PICKUP_ACK8) trae el refino al final,
   y la app lo leía siempre como +0. Un premio del Eden refinado de fábrica quedaba en +0 hasta la siguiente lista de la mochila:
   mientras tanto se comparaba mal, y si se planeaba refinarlo, el viaje a la forja salía perdido. Ahora se lee, y también sus
   cartas (una pieza con cartas recibida así parecía no tenerlas).
2. **La forja perdía la pieza.** Reconocía la pieza por la lista exacta de cartas: una pieza recibida de a uno no tenía lista y al
   entrar a Prontera llegaba con [0, 0, 0, 0]. La forja decía «la pieza cambió antes de refinar» y el viaje se perdía. Ahora compara
   solo las cartas de verdad (`EnMochila.cartasPuestas`).
3. **Refino viejo en la app.** Si la primera ficha de la forja trae otro refino del que creía la app, se corrige la mochila y se
   vuelve sin gastar. Antes esperaba 10 s y decía «la forja no mandó la ficha».
4. Antes, en esta misma versión: nada del Eden va a la forja, y «no acepta refino» y «ya está en el tope» se recuerdan como 0 %.

**Comprobado:**
- 4 pruebas nuevas (543 en total):
  - el aviso nuevo con el refino al final, y el viejo con el refino antes de las cartas;
  - la pieza recibida se reconoce cuando llega la lista;
  - con otro refino en la ficha, se corrige la mochila y no se gasta.
- Prueba negativa: con la lectura vieja y la comparación vieja de cartas fallan las dos primeras.

### Todo a +10, por igual (v1.172)

Pedido: «necesito que los refinamientos por igual todo sea a +10, es el objetivo».

**Antes:**
- el refino ya subía lo puesto hasta +10, pero el arma del de apoyo nunca se refinaba;
- su presupuesto era menor: el 10 % del saldo y como mucho 25 000 por paso, contra un cuarto del saldo para los demás;
- el orden iba por probabilidad, y en una visita una pieza podía llevarse los intentos arriesgados mientras otra se quedaba atrás.

**Ahora** (`PlanDeRefino`):
- **Todo lo puesto que se refina, hasta +10:** también el arma del de apoyo.
- **El mismo presupuesto para todos:** lo que sobra sobre la reserva, como mucho un cuarto del saldo por paso.
- **El orden:**
  - primero los pasos seguros (100 %), que salen siempre;
  - después, la pieza que más abajo está;
  - con el mismo refino, el arma primero para el que pega.
- **En la forja:** tras cada intento, un paso arriesgado no sigue si otra pieza puesta quedó más abajo y tiene su paso listo. La
  siguiente visita empieza por esa. Los pasos seguros siguen en la misma visita.

**Lo que no cambia:**
- Solo se refina lo puesto; lo que está en la mochila no se usa.
- Con los materiales que ya tiene (Oridecon, Elunium, Phracon y Emveretarcon, y los de la cuenta), que la app nunca vende. No hay tienda que
  los venda en los datos de la app.
- Arriba del nivel seguro puede fallar y bajar un nivel, nunca se rompe. Lo del Eden no se refina.

**Comprobado:** 4 pruebas nuevas (551 en total), con prueba negativa: con el plan anterior fallan las cuatro.
- el arma del de apoyo se refina;
- el de apoyo tiene el mismo presupuesto;
- primero los seguros y después la pieza de menor refino;
- en la forja, el paso arriesgado no sigue si otra pieza quedó más abajo, y el seguro sí.

### Ronda de errores del bot automático (v1.172)

Pedido: «después vuelve a pasar por el bot automático para detectar y corregir errores». Cuatro revisiones en paralelo: misiones,
Eden y cambio de clase; acompañantes y grupo; autopiloto; sesión. Cada hallazgo se verificó en el código antes de corregirlo.

**Misiones, Eden y cambio de clase:**
- **Dos cursos del Eden a la vez.** Con un curso aceptado que ya cumplió todo y faltaba que el servidor lo marcara listo, se aceptaba
  el siguiente en ese rato. Ahora, con uno aceptado sin entregar, no se acepta otro (`PlanDeEden`).
- **La prueba de la principal se quedaba detrás de todo.** La marca de espera solo se borraba cuando le tocaba por la cola. Ahora
  vuelve al frente en cuanto puede avanzar (`PilotoDeMisiones.alFrente`). Si solo espera (un NPC, que la marquen lista), las demás
  tienen su turno y cada 10 min se le da otro.
- **Morir en la prueba sin tope.** El acompañante revivía, volvía al mismo mapa y volvía a morir, perdiendo EXP cada vez. Ahora, a la
  tercera muerte en una hora, la deja 1 h, sigue con el grupo y avisa.
- **Cursos del Eden con la prueba pendiente.** Mientras la prueba estaba en pausa (10 min) sí aceptaba cursos, y le quitaban el lugar
  para aceptarla. Ahora, con una prueba pendiente, no acepta cursos nuevos.
- **Pruebas que el grupo no puede cazar.** Una de juntar objetos (lo que cae es de quien mata) o sin mapa que abra para el de menor
  nivel dejaba al acompañante siguiendo al grupo para siempre. Ahora esas las hace solo. Si el grupo la caza pero no le toca el turno
  en el piloto de la principal en 30 min (otras misiones delante), también la hace solo.
- **Al entregar la prueba** deja el modo grupo: antes el grupo lo llevaba con el líder antes de ir con el Mestre.
- **Su praça a mitad de la prueba.** Podía irse 30–60 min con el grupo esperándolo en el mapa de la prueba. Ahora en su prueba no entra
  a su praça; si le toca el turno, suelta el lugar.
- **Su papel en la prueba.** Fuera de la prueba, el de apoyo se queda atrás («mantener distancia»). En la prueba, su config lo manda
  adelante. Antes las dos órdenes se peleaban cada pocos segundos; ahora en la prueba manda su config.

**Acompañantes y grupo:**
- **Un error cortaba todo lo demás.** Los pasos de cada acompañante iban en un solo `try`. Un error en el cambio de clase o el Eden
  se saltaba cada segundo seguir al líder, su config y lo demás. Ahora cada paso tiene el suyo, y el error se anota con su nombre.
- **Un salto de servidor lo sacaba del grupo.** Unos segundos fuera del mapa cambiaban el nivel mínimo, borraban los descartes del
  pase y sacaban su prueba o su curso del piloto. Ahora cuenta con el grupo si estuvo en el mapa hace menos de un minuto; la principal
  igual. Su praça, el Mestre o su prueba hecha solo, sí lo sacan.
- **El nivel del grupo** es el del menor de los que van a cazar. La principal toma su nivel del servidor y, si aún no llega, el
  estimado (antes «1»).
- **Los descartes del pase** se vuelven a probar solo al subir de nivel; al bajar (entra uno de menor nivel), siguen descartados. Y
  cualquier cambio en lo que falta reinicia la cuenta sin avance: antes, al volver un acompañante con lo suyo pendiente, el pase
  parecía estancado y se dejaba.
- **Seguir al líder sin fin.** Se reintentaba cada 20 s para siempre (un mapa que su nivel no abre, un canal lleno). Ahora, tras 4
  intentos sin llegar al mismo lugar, cada 5 min, con un aviso en el registro.
- **Pociones con la principal reconectando.** Antes se volvía antes de mirar la tienda y nadie reponía. Ahora repone igual.
- **La recogida:**
  - solo en mapas de caza: en una ciudad la lista de lo que sueltan salía vacía y se guardaba igual;
  - lo mismo 3 veces seguidas sin que el servidor lo deje así, y deja de insistir hasta que cambie (antes, cada 15 s para siempre).
- **Su config cada minuto.** Se comparaba por el texto: si el servidor reordenaba campos, el tope de 3 envíos nunca llegaba. Ahora se
  compara por lo que importa (la firma de la config y sus pociones). Y la preferencia de grupo (adelante o atrás) solo se manda con la
  config o cuando cambia el grupo.
- **Cambiar la cuenta de una ranura no se aplicaba,** y un acompañante detenido del todo (contraseña, PIN, personaje que no está) no
  volvía hasta reiniciar todo. Ahora, al guardar el grupo, se reconecta la ranura que cambió y se vuelve a intentar la detenida. Sola
  no se reintenta: con los mismos datos fallaría igual, y repetir una contraseña mala puede bloquear la cuenta.

**Autopiloto de la principal:**
- **El grupo volvía a explorar lo que ya midió.** Si un mapa ya se probó lo decían solo las ventanas del perfil exacto, y el perfil
  cambia al subir de nivel o al pasar a un mapa con otros ataques por monstruo. Los demás mapas quedaban «sin medir», parecían rendir
  un 42 % más (contra un margen de 10 %) y el grupo cambiaba de mapa cada 30 min (A y B se exploraban uno al otro). Ahora lo dicen las
  ventanas del grupo en ese mapa con cualquier perfil (las que quedan en el historial); el ajuste sigue siendo del perfil exacto.
- **Las muertes por hora miran las horas recientes.** Las horas de cada mapa se olvidan igual que sus muertes (la mitad cada 6 h
  cazando; lo guardado por versiones de antes se recorta a ≈ 8,7 h). Antes eran las de siempre: dos muertes en la última hora en un
  mapa de 100 h daban menos de 0,02 por hora y el mapa seguía «seguro». Al revivir se cambia de mapa con el mismo tope (0,02 por hora)
  con que la elección lo descarta (antes pedía 0,05). Una muerte ahora pesa unas 15 h de caza en ese mapa.
- **Las subidas de pociones ya no se pierden.** Los reenvíos de la config de la principal se cuentan con su firma más sus pociones de
  HP y SP (cuáles y a qué %). Antes, tras 2 reenvíos de una config que el servidor reescribe, toda subida de pociones posterior se
  descartaba sin aviso.
- **El umbral de pociones sube de a 5.** Subirlo va siempre; bajarlo, con 10 o más de diferencia. Antes los dos pedían 10, y una
  subida necesaria de 35 a 40 % (o de 45 a 50) nunca se hacía.
- **Las muertes de los acompañantes cuentan.** Si uno muere en el mapa donde caza tu principal, cuenta como muerte de ese mapa al
  elegir mapa (antes solo se anotaba).
- **Sin explorar lo que no se puede medir.** En el grupo del juego con alguien más en línea pero sin acompañantes cazando contigo, el
  ritmo no se mide: el autopiloto ya no propone probar mapas (antes dos mapas sin medir se exploraban uno al otro cada 30 min).
- **Cambiar de mapa al revivir respeta el autopiloto.** Solo en «Automático», con el bot sin apagar por ti y sin estar en el grupo
  de otro líder; el cambio empieza la pausa de 30 min. Antes se movía también apagado o en «Me pregunta».
- **El modo automático no mueve a la principal con el bot que apagaste tú,** como ya hacían la tienda, la mochila y las praças.
- **Un acompañante en su praça no frena el cambio de mapa** de la principal (antes lo frenaba toda la visita, 30–60 min).
- **«Aquí no entra todo el grupo» no espera la pausa de 30 min.** Antes solo se saltaba la espera de 15 min de la exploración, que
  siempre cae dentro de esa pausa.
- **El viaje sin papeles calculados ataca.** Si aún no hay papeles (recién conectado, o el piloto o el pase viajan antes del primer
  cálculo), se reparten como en el pase. Antes caía en el papel natural: un Bardo de Bragi que cazaba sola viajaba como «solo apoyo»,
  sin atacar.
- **«Me pregunta» avisa cada sugerencia,** una por vuelta (antes las marcaba todas como avisadas y solo avisaba la primera). La de
  roles tiene una clave estable (la de su config), no la de su texto.
- **El apoyo puro deja de cazar después de su prueba de clase:** fuera de la prueba, «cacar» vuelve a apagado (antes la prueba lo
  encendía y nada lo volvía a apagar).
- **Los papeles se reparten sin los que no están:** los acompañantes adentro de su praça o en su prueba de clase solos no cuentan
  (como la principal en su praça). Antes, con el tanque en su praça, Kyrie y Assumptio iban solo a él.

**Sesión y mandados:**
- **Mochila:** la poción que usa otro jugador cerca ya no borra ni cambia lo que tengas en el mismo índice. El aviso de «usó un
  objeto» llega a todos los de alrededor; ahora solo cuenta el tuyo, como en el cliente del juego.
- **Config sin respuesta:**
  - un guardado que no tuvo respuesta se conserva mientras se pide la revisión actual;
  - si el servidor ya la tiene, se da por guardada y se enciende el bot;
  - si no, o si la revisión no llega, se reintenta en 1 min con la orden de encender. Antes se soltaba y la bitácora decía «la
    reintento en 1 min» sin que quedara nada que reintentar.
- **Config pendiente:** una caída o un cambio de servidor con un guardado pendiente lo deja para reintentar al volver al mapa; antes
  se perdía y el bot podía volver a cazar con la vieja.
- **Praças: solo cuenta como adentro un mapa que puede ser la praça.** Ni uno de caza, ni una ciudad, ni su mapa de vuelta; si no,
  la visita termina como «no entró». Antes, si el servidor la devolvía a cazar (la praça llena), la visita quedaba «adentro» en el
  campo y no terminaba nunca. Un mapa «praca…» (como praca_exp01) cuenta siempre: la app da por mapa de caza lo que todavía no
  conoce (antes de que llegue el catálogo).
- **Praças:** tras entrar sola desde la fila, al salir se vuelven a pedir las praças (antes quedaba la lista de antes de entrar).
- **Catálogo:** la parte 1 empieza uno nuevo; ya no se mezcla con las partes del anterior.
- **Botín:** lo recogido adentro de una praça cuenta. Lo comprado y lo que dan la forja, Dietrich o el Mestre, no.
- **Estados:** se sueltan al volver a entrar al mapa (antes quedaban como activos los que vencieron mientras estaba desconectada).
- **Personajes:** uno que está en otra página de la lista ya no detiene la sesión; espera las páginas anunciadas o 3 s sin otra.
- **Apagar el bot** suelta la orden de encender al guardar y el viaje que aún preguntaba los canales (antes el bot podía encenderse
  en la ciudad al llegar la respuesta del guardado).
- **Red:** un paquete corto que se repite se anota una vez y ya no frena la automatización (antes cada uno volvía a contar el minuto
  de red estable y se frenaban la forja, las praças y los reintentos).
- **Mestre:** una caída a mitad de la visita no cuenta como intento fallido (antes sumaba un fallo y esperaba 10 min), y vuelve a
  cazar.
- **Grupo, en su prueba de clase sola:** el acompañante no se va con el líder: ni con el teletransporte del grupo del juego, ni con su
  llamada, ni al revivir. Antes su coordinador lo sacaba del mapa de la prueba a los 25 s y la prueba no terminaba nunca.
- **Grupo:** seguir al líder ya no tira la config de un viaje en curso. El viaje de vuelta de la tienda o de la praça llega primero y
  guarda su config (antes las pociones compradas no llegaban a las listas del bot); después el grupo lo lleva con el líder.

**Comprobado:** 583 pruebas, todas bien (551 antes de esta ronda).
- 32 nuevas: 21 de la sesión (`SesionRevisionV172Test`), 7 del autopiloto (`AutopilotoRevisionV172Test`), 1 del Eden
  (`RecompensasTest`), 2 de la cola del piloto (`PilotoAlFrenteTest`) y 1 de la praça que cuenta aunque la app crea que todo es de
  caza.
- Prueba negativa: con el código de antes fallan las 21 de la sesión, las 5 del autopiloto que cubren un arreglo de lógica pura, la
  del Eden y la de la praça.
- Lo que solo vive en la app (los acompañantes, el servicio, el autopiloto de la pantalla) se comprobó compilando el APK. No se vio
  funcionar en vivo.

## Lo que mostró el diagnóstico de la v1.171 (v1.173, 28-nov-2026)

Diagnóstico técnico de la v1.171: el grupo (KnightSkuner, SarenixX, Redingo y Stravline) cazando la Pesadilla del pase en el
Calabozo de Geffen 2. Tres errores, comprobados en el código actual, y las praças durante el pase, que Angel preguntó y decidió.

**1. Con misiones o el pase, nunca se compraba ni se refinaba.**
- **Antes:** con el piloto de misiones o el pase cazando, la progresión de equipo solo se ponía lo de la mochila: ningún viaje a la
  tienda ni a la forja. Como el pase y los cursos del Eden casi nunca paran, eso era casi siempre. En el diagnóstico:
  - el refino estaba listo y no se hacía (Broquel +0 → +1 al 100 %, con material y zeny);
  - Stravline no compraba sus tres piezas de la build (120 mil zeny, con 391 mil);
  - KnightSkuner seguía con la Flamberge con 899 mil zeny.
- **Ahora:** las misiones y el pase ya no frenan las compras ni la forja. Son viajes de segundos a la plaza de Prontera, como los de
  la munición (que ya iban en pleno pase), y vuelven al mapa de la misión. Siguen las esperas entre viajes: 3 min entre piezas de la
  build, 30 min entre mejoras y 10 min entre visitas a la forja.

**2. El Caballero de build de lanza se quedaba con la espada.**
- **Antes:** un arma del tipo que pide la fase de la build (la lanza de dos manos) se medía con las habilidades configuradas ahora
  (Golpe Fulminante, que sirve con cualquier arma). Perforar no contaba, y con la lanza no llegaba al mínimo de mejora. Además
  Perforar figuraba como usable con cualquier arma.
- **Ahora:**
  - Un arma de otro tipo que pide la build se mide con todas las aprendidas, contra lo puesto también con todas. Así se ve lo que da
    su tipo (Perforar con lanza) sin inflar la ganancia: antes, cuando el papel fijaba el tipo (pistolero, bardo, odalisca), la nueva
    iba con todas y la puesta solo con las de ahora.
  - Perforar, Blandir Lanza, Estocada, Lanza Bumerangue y Perforar en Espiral valen solo con lanza. Hojas Destructoras y Emboscada,
    solo con katar; Disparo Violento, Tiro Necesario y Flecha Ilusoria, con arco; Volcán de Flechas, con instrumento o látigo;
    Lanzar Huuma, con huuma.
- Con lo de KnightSkuner al 61 (Flamberge +1 y Broquel, Golpe Fulminante, Perforar 10), el cálculo ya propone una lanza del Maestro
  Espada y Lanca de la plaza: según el mapa, de +6 % a +73 % de EXP por hora. En un mapa de fantasmas (la Pesadilla) no: ahí Perforar
  es neutro y no hiere, e Impacto Explosivo (fuego) sí.

**3. El cálculo daba todo el daño como neutro (Rajada Certeira «no ahorraba tiempo»).**
- **Antes:** el golpe normal y las habilidades «con el elemento del arma» salían siempre neutros. Con el Proyectil de Plata (sagrado)
  contra la Pesadilla (fantasma 3) el cálculo daba casi 0 de daño, y decía «las habilidades no ahorran tiempo en este mapa». En el
  juego, una Rajada Certeira ahí hizo 2.690 de daño, 9 veces un disparo normal, y Stravline cazaba con el SP lleno sin usarla.
- **Ahora:** el golpe normal y esas habilidades usan el elemento de la flecha o bala puesta, como en el juego. La munición ya se
  elegía por elemento (por eso compró Plata); ahora el cálculo de daño también lo cuenta.

**4. Las praças de los acompañantes durante el pase** (Angel: «Rendingo y strav no están usando plazas porque tengo las misiones de
pase activadas, ¿es un error?»; eligió «uno a la vez»).
- **Antes:** mientras el pase cazaba, ningún acompañante iba a su praça, para que el grupo no se separara. Como el pase casi nunca para,
  Redingo y Stravline tenían sus 30 min de la de EXP (+50 %) y la de Zeny (hasta 100 mil) sin usar.
- **Ahora** (`PracaDuranteElPase`):
  - Con el pase cazando, un acompañante va a su praça solo si el monstruo que se caza no es de su misión.
  - Va de a uno: si otro ya está en la suya o en su fila, espera.
  - El de apoyo puro sigue sin irse mientras la principal caza (sin él no hay curas ni buffs).
  - Los demás siguen con el pase. Su mapa se recalcula para los que quedan (sin el tanque puede convenir otro) y otra vez cuando vuelve.
  - La principal no cambia: su praça sigue esperando a que el pase no tenga nada que cazar.

**Comprobado:** 588 pruebas, todas bien (5 nuevas en `DiagnosticoV173Test`).
- Con el código de antes fallan las tres de cálculo: la bala, la lanza medida con Perforar y la ganancia sin inflar.
- La regla de las praças durante el pase tiene su prueba.
- Los viajes con misiones y la praça durante el pase viven en la app: se comprobaron compilando el APK.
- No visto en vivo.

### Jugar a mano con un acompañante ya no lo saca del grupo (v1.175)

Pedido: «si uso la opción de jugar manualmente con el líder, todo bien; pero si la uso con otro personaje del grupo, al entrar se
sale del grupo y deja de moverse».

- **Por qué pasaba:** al soltar a un acompañante para jugarlo en el navegador, la app guardaba solo su ranura. Su nombre salía del
  nombre guardado en la ranura, y si estaba guardada con número o vacía (se elige el personaje por su lugar), no había nombre. Además
  ya no estaba entre los que la app tiene conectados. Así dejaba de figurar entre «los tuyos». Entre que la app lo suelta y entras
  con él en el navegador queda unos segundos desconectado, y el líder saca cada 30 s del grupo a quien está desconectado y «no es
  tuyo». Con la principal no pasaba porque su nombre siempre figura.
- **Ahora:**
  - Al soltarlo se guarda el nombre que tiene en ese momento. Con él sigue siendo tuyo y figura como «a mano»: el líder no lo saca,
    no lo invita y no lo llama (lo mueves tú). El nombre se borra al «Volver al automático».
  - Además, el líder nunca saca del grupo a uno que juegas a mano, aunque no figure entre los tuyos.
- Si ya quedó fuera del grupo, «Volver al automático» lo reconecta y el líder lo invita de nuevo.

**Comprobado:** 589 pruebas, todas bien. La nueva (el líder no saca ni invita al que juegas a mano) falla con el código de antes. Lo
de guardar el nombre al soltarlo vive en la app: se comprobó compilando el APK. No visto en vivo.

### El canal se revisa cada 15 min, también con misiones y el pase (v1.176)

Pedido: «¿en el mapa el bot selecciona automáticamente el mejor canal donde hay menos jugadores?» y, al saber que solo elegía al
entrar, «sí, y quiero que funcione en todos aspectos, es decir haciendo misiones, pase, etc.».

- **Antes:** al viajar a un mapa se preguntaba cuánta gente hay en cada canal y se entraba al que tiene menos (sin contar los llenos).
  Si después el canal se llenaba, se quedaba ahí hasta el siguiente viaje.
- **Ahora** (`Sesion.revisarCanales`):
  - Cazando, cada 15 min pregunta otra vez por los canales de su mapa. La primera revisión es 15 min después de entrar, porque al
    entrar ya eligió el más vacío.
  - Se cambia si en otro hay bastante menos gente que en el suyo, sin contar a los del grupo que están con ella. Bastante es 2 o más
    de diferencia y como mucho la mitad: de 2 a 0, de 4 a 2 o de 10 a 5, sí; de 1 a 0 o de 5 a 3, no. Cambiar cuesta unos segundos.
  - Si se queda, lo que vio en su canal queda como con cuántos compite: el autopiloto lo usa al comparar mapas.
- **En todo:** también con el piloto de misiones, el pase y el autopiloto. Todos miran el mapa, no el canal, así que un cambio de canal
  no los hace volver a viajar.
- **Quién elige:**
  - La principal (o el líder), y el grupo la sigue: el canal es parte del lugar del líder.
  - El acompañante solo cuando caza por su cuenta: en su prueba de clase sola o sin grupo. El que sigue al líder va al canal del líder.
  - En el grupo de otro líder, elige ese líder.
- **No se mueve** con el bot que apagaste tú, en la ciudad, en una praça, en un mandado (tienda, forja, Mestre), muerto, viajando o
  con la config pendiente.

**Comprobado:** 593 pruebas, todas bien (4 nuevas en `CanalPeriodicoTest`). Con la revisión apagada fallan 3; la cuarta comprueba
que no se mueve con el bot apagado. No visto en vivo.

### El apoyo que se quedaba atrás (v1.177)

Pedido: «el grupo dejó muy abajo de nivel al sacerdote, entraron a mapas de nivel más alto y ya no pudo ingresar y se quedó parado»;
«todos empezaron al mismo tiempo… el soporte no puede subir nivel como los demás en la plaza de exp porque no hace daño» (espadachín
49, magos 33 y 30, acólito 25). En la captura, MageSmu (acólito) estaba solo en la Alcantarilla de Prontera con el papel «apoyo y
ataque» y «caza apagada en la config».

**Por qué pasaba:**
- En la praça de EXP cada uno caza solo: el apoyo casi no hace daño y los demás suben mucho más.
- Con más de 15 niveles de diferencia el juego ya no le reparte EXP del grupo, y como apoyo puro no mata: en el grupo gana casi 0.
- Al quedarse solo (los demás en sus praças, o fuera del grupo) su papel pasaba a «apoyo y ataque», pero la caza seguía apagada: desde la
  v1.172 se apagaba al de apoyo y nada la volvía a encender. Se quedaba parado.
- El grupo podía ir a mapas que no le abren:
  - las misiones de la principal iban al mapa de la misión aunque no abriera para el de menor nivel;
  - el pase y las misiones del grupo contaban solo a los que estaban con el grupo en ese momento.
- El que no podía entrar intentaba seguir al líder y se quedaba quieto.

**Ahora:**
- **Todo papel que ataca caza** (`ConfigDeRol.caza`): solo el que solo apoya va sin cazar, y en su prueba de clase también caza.
- **El apoyo fuera del reparto sube por su cuenta** (`ApoyoAtrasado`):
  - Cuando el apoyo puro queda más de 15 niveles por debajo del más alto del grupo (con la EXP repartida), caza solo, con la config de
    quien caza solo.
  - Elige un mapa de su nivel que le abre y es seguro. Si tiene Curar, el que más no muertos tiene (40 % o más), donde su bot usa Curar
    como ataque.
  - Vuelve con el grupo al quedar a 12 niveles o menos. Mientras tanto el grupo no baja sus mapas por él, y él puede ir a su praça (la de
    mortos-vivos con Curar).
- **El grupo va solo a mapas que abren para todos:**
  - el nivel de acceso cuenta a todos los acompañantes conectados (también el que está en su praça u otro mapa) y a los del grupo en
    línea;
  - la misión de la principal cuyo mapa no abre para el de menor nivel se caza en otro donde vive el mismo monstruo (o cae el objeto) que
    sí abre;
  - si ahí la misión no avanza en 10 min (sus abates no cuentan fuera de su mapa), vuelve al de la misión.
- **El que igual no puede entrar no se queda parado:** sigue cazando donde está si le abre; si no, va al último mapa de caza donde estuvo
  o al más seguro de su nivel. Vuelve con el grupo cuando el líder pasa a un mapa que le abre, y lo dice en el registro.

**Comprobado:** 599 pruebas, todas bien. Nuevas:
- 3 de `MapaParaTodosTest` (el mapa que abre para todos, la vuelta a los 10 min sin avance y sin otro mapa); con el código de antes fallan
  2, y la tercera (sin otro mapa, el de la misión) vale igual.
- 3 de `ApoyoAtrasadoTest` (cuándo sale y vuelve, el mapa con no muertos, y que todo papel que ataca caza).

Lo del servicio (separarse, cazar donde puede, la config de quien caza solo) se comprobó compilando el APK. No visto en vivo.

### La praça de EXP espera para no dejar a nadie fuera del reparto (v1.178)

Pedido: «¿cómo se te escapó esa brecha de niveles que dejaría atrás al soporte? Se supone que se deben ayudar entre sí para no dejarlos
atrás». Angel eligió «mantenerlos juntos».

- **Qué se escapó:** el grupo se diseñó para moverse y pelear junto, dando por hecho que el reparto de EXP los mantendría parejos. No se
  miró que en las praças cada uno caza solo, ni qué pasa al pasar de 15 niveles, cuando el juego deja de repartir. Había un aviso de la
  diferencia («saca a uno del grupo o sube al bajo»), pero no hacía nada. La v1.177 corrigió lo urgente; esto evita que la brecha se abra.
- **Qué abre la brecha:** la praça de EXP. En la captura de Angel, KnightFire hacía 687 mil EXP por hora ahí y el acólito unos 44 mil.
  Dentro de los 15 niveles, el reparto parejo sube rápido al de abajo: el acólito necesitaba 3.934 de EXP para pasar del 27 al 28.
- **Ahora** (`PracaDeExpEnGrupo`):
  - En grupo, el que va 10 niveles o más arriba del de menor nivel no entra a la praça de EXP: ni sola ni con turno de la fila, que suelta.
  - Espera a que el de abajo se acerque. La de Zeny no cambia (no da EXP).
  - El de menor nivel cuenta aunque esté cazando por su cuenta para alcanzar al grupo: justo a ese hay que esperarlo.
  - El de abajo sí entra a la suya.
  - Lo dice una vez en el registro: «Praça de EXP: espero, voy N niveles arriba del de menor nivel del grupo (Nv X)…».
- Sin grupo, nada cambia.

**Comprobado:** 600 pruebas, todas bien (la regla tiene su prueba). Lo de la praça vive en la app: se comprobó compilando el APK. No
visto en vivo.

### Farmear cartas del álbum (v1.179)

Pedido: «añade una opción para que farmen automáticamente las cartas, así como las misiones de pase, ya que ahorita hay evento y
dropean más rápido».

- **Dónde:** «Ajustes avanzados», interruptor «Farmear cartas del álbum», debajo del del pase. Viene apagado y no entra en «Todo
  automático» (es para el evento; se prende y se apaga a mano).
- **Qué carta** (`PilotoDeCartas`, en `Album.kt`):
  - las comunes del catálogo del álbum que a alguno del grupo le faltan: ni registradas en su cuenta ni en su mochila; solo cuentan las
    cuentas con el estado del álbum ya leído (sin él parecería que les faltan todas);
  - por cada carta, el monstruo que más la suelta, sin jefes, que vive en un mapa que abre para el de menor nivel del grupo;
  - para cada una, el piloto del pase busca el mapa donde el grupo mata más de ese monstruo por hora sin riesgo
    (`PilotoDelPase.mapaPara`, la misma simulación del pase);
  - gana la que da más cartas útiles por hora: probabilidad (la del Codex del servidor si llegó) × abates por hora × la parte del grupo
    que la necesita. Casi todas caen al 0,01 %, así que en la práctica gana el monstruo que el grupo mata más rápido; por eso se simulan
    todas (unos 50 ms en la PC) y no solo las primeras de la lista;
  - se sigue con esa carta mientras alguien la necesite; cada 15 min se vuelve a mirar y solo se cambia si otra rinde 1,5 veces más
    (las cartas caen sin memoria: insistir no acerca la siguiente).
- **Cómo caza:** igual que el pase (se reusa su parte de viajar y configurar, `cazarObjetivo`): el grupo va al mapa, el bot caza solo a
  ese monstruo, los acompañantes copian el filtro, el autopiloto no cambia el mapa y los demás pueden ir a su praça de a uno. Dos muertes
  ahí cazando lo mismo descartan ese monstruo.
- **Con el pase:** las cartas van primero. Con los dos encendidos, el pase sigue cuando no queda carta que farmear; con el pase apagado,
  el piloto se detiene, avisa por qué y los monstruos ignorados vuelven a como estaban. Como el piloto del pase se movía solo con los
  avisos del pase y los cambios de mapa, ahora también corre cada 30 s mientras el farmeo está encendido.
  Apagar el pase mientras se farmea una carta no corta el farmeo; apagar el farmeo devuelve el mando al pase (o al autopiloto) enseguida.
- **En pantalla:** «CARTAS · Carta de Monstruo en Mapa · la necesitan: …» en Estado (en vez de «PASE · …»), y el registro dice
  «Cartas: farmeo …» con su probabilidad, cuántas útiles por hora y quiénes la necesitan.
- Con «Álbum de cartas» encendido, cada carta que cae se registra sola (eso ya existía).

**Comprobado:** 604 pruebas, todas bien. Nuevas, 4 de `PilotoDeCartasTest`: qué le falta a cada uno, los candidatos (sin jefes, en
mapas que abren, quiénes la necesitan, sin descartados), lo que rinde y, de punta a punta con los datos del juego, que elige una carta
con mapa seguro que abre, con su monstruo sin ignorar, y que gana el monstruo que más rápido se mata. Lo del servicio (el reloj de 30 s,
la carta antes que el pase, la etiqueta) se comprobó compilando el APK. No visto en vivo.

### Farmear cartas: ajustes (v1.180)

- Con el pase también encendido, la verificación real del pase y la formación 2+2 ya no miden la carta como si fuera una misión (sus
  abates no cuentan para el pase): solo corren con una misión del pase de objetivo.
- Lo que dice cuando no hay carta va en una frase propia: «Esperando el estado del Álbum de las cuentas.» (al conectar), «Ya no le falta
  ninguna carta común a nadie del grupo.» o «Ninguna de las cartas que faltan tiene un mapa seguro que abra para todo el grupo.». Antes
  decía «no queda carta que farmear (…)» también mientras esperaba el álbum al conectar.

**Comprobado:** 604 pruebas, todas bien; compilando el APK. No visto en vivo.

### El refino ya no espera la vuelta del autopiloto (v1.181)

Pedido: «toda la noche y no ha refinado; debería refinar más seguido, no solo cuando va a la tienda». En el diagnóstico de la v1.180,
KnightSkuner tenía listo «Refino Lanza +4 → +5 … primero Dietrich» (1 Oridecon puro y 11 brutos) y la última vuelta decía «aplicó
primero la config de combate; el equipo y el mapa se revisan en 45 s».

**Por qué no refinaba:**
- El refino iba al final de la vuelta del autopiloto (cada 3 min), después de la config de combate y de las compras, y solo con la
  principal y todo el grupo libres a la vez. Una vuelta que aplicaba config, un acompañante con la config pendiente o una compra se lo
  saltaban. Con el piloto de misiones activo el mapa no cambia, así que nada le daba el turno al equipo después de una config.
- La purificación con Dietrich se intentaba una vez cada 24 h, pasara lo que pasara: si esa visita fallaba (no llegó a Prontera, no vio a
  Dietrich, el menú no salió), el refino que esperaba ese mineral quedaba un día entero sin hacerse.

**Ahora:**
- **La forja tiene su propio reloj:** cada minuto, por personaje (la principal y cada acompañante conectado). Cada uno va en cuanto
  él está libre (en su mapa, sin otro mandado, sin turno ni praça, con la config confirmada, bot encendido, HP sobre el 70 %), sin esperar
  a los demás ni la vuelta del autopiloto. Siguen igual: solo con el autopiloto en «Automático» y la progresión de equipo activa, 10 min
  entre visitas, el mismo nivel de la misma pieza una vez por hora, todo lo puesto hasta +10.
- **La purificación se reintenta en 1 h** (`EsperaDePurificacion`); tras 3 intentos seguidos que no purificaron, en 24 h. Se sabe que
  purificó porque bajan los brutos. Ya no cuenta como visita a la forja: el refino que esperaba ese mineral sale en cuanto vuelve.
- **Las compras también tienen su turno:** la vuelta siguiente a una que aplicó config revisa primero el equipo.
- **En pantalla y en el diagnóstico, una línea «Forja:»** con la última acción o lo que la frena por personaje («KnightSkuner: Lanza +4 →
  +5 listo, pero …»). El registro dice «Forja [nombre]: voy a refinar …» o «… a purificar …».

**Comprobado:** 606 pruebas, todas bien; 2 nuevas de `EsperaDePurificacionTest` (qué brutos cuentan; 1 h tras un intento que no purificó,
24 h tras tres, y vuelta a 1 h cuando purifica). Con la regla de antes (24 h siempre), la segunda falla. Lo del reloj de la forja vive en
la app: se comprobó compilando el APK. No visto en vivo.

### Los puntos del Codex se gastan solos (v1.182)

Pedido: «en el Codex hay puntos que te van dando cuando haces los requisitos; esos puntos puedes asignarlos también».

**Cómo es en el juego** (guía oficial): cada personaje gana puntos del Codex (6 por entrada cumplida, 2 por nivel base desde el 20, 4 cada
3.000 abates del desafío del día y 5 cada 35.000 del de la semana) y los gasta en atributos permanentes, cada uno hasta el nivel 20; cada
nivel cuesta más que el anterior (1, 2, 4, 6, 8… 436 puntos para llegar al 20). El Codex es de cada personaje y no se reinicia.

**El protocolo** (leído del cliente 2.0.0-20261125, igual en el del 20-nov): CZ 4068 `{acao: pedir, aberta: true, porCampo: true, base:
null}` abre el Codex y el servidor manda el retrato (ZC 4067, `v: 2`): `pontos.disponiveis`, `tetoDeNivel` y `eixos` (`eixo`, `nivel`,
`custoDoProximo`, `recusa` —null si se puede subir, «sem-ponto» o «eixo-no-teto»— y `porNivel` en centésimas de %). Los cambios llegan
en parciales (`v: 3`, `de`/`rev`, `campos`); uno fuera de orden se resuelve pidiendo el retrato. Un nivel se compra con `{acao: gastar,
eixo}`; el servidor contesta con el eje un nivel más arriba o lo rechaza (`avisoDeMarcacao`/`recusa`, o un retrato sin el nivel nuevo).
Se cierra con `{acao: fechar}`. Los ejes que conoce el cliente: Ataque físico y mágico, Defensa física y mágica, Recuperación de HP y SP,
HP y SP máximos, Velocidad de ataque, Reducción de recarga, Esquiva y Acierto (se usan los que mande el servidor).

**Ahora** (`PuntosDelCodex` y la sesión de cada personaje, la principal y cada acompañante):
- Cazando, cada 20 min (la primera, a los 2 min de entrar), abre el Codex, lee los puntos y gasta de a un nivel, esperando la
  confirmación de cada uno (hasta 60 por vuelta); al terminar lo cierra. Sin retrato en 15 s o sin confirmación en 10 s, lo cierra y
  vuelve en 20 min. La principal espera a tener el botín del Codex (que también lo abre y cierra).
- **Qué sube:** el nivel que más da por punto: el peso del atributo para su papel × lo que da por nivel ÷ lo que cuesta. Si el que más
  conviene cuesta más de lo que tiene, guarda los puntos (no compra otro que rinde menos). Como cada nivel cuesta más, reparte entre los
  atributos de su papel. Pesos por 1 % (o por punto de Acierto/Esquiva):
  - pega con armas (cuerpo a cuerpo o a distancia): Ataque físico 1, Velocidad de ataque 0,8, HP máximo y Defensa física 0,35, Reducción
    de recarga 0,25, Esquiva 0,2, Acierto y Defensa mágica 0,15, SP máximo 0,1, recuperaciones 0,03, Ataque mágico 0;
  - magia: Ataque mágico 1, Reducción de recarga 0,5, SP y HP máximos 0,35, defensas 0,3, Esquiva 0,15, Recuperación de SP 0,08;
  - tanque: HP máximo y Defensa física 1, Defensa mágica 0,5, Esquiva 0,4, Ataque físico 0,35, Velocidad de ataque 0,3;
  - apoyo: SP y HP máximos 0,8, Defensa física 0,6, Defensa mágica y Reducción de recarga 0,5, Esquiva 0,3, Recuperación de SP 0,15;
  - apoyo y ataque: mitad apoyo y mitad magia (línea del Mago, Acólito, Sacerdote y Soul Linker) o armas (las demás, el Monje incluido).
  El papel es el que decide el autopiloto para cada uno.
- Registro: «Codex: subo Ataque físico a Nv 3 (quedan 7 puntos).»; si guarda, «Codex: 5 puntos libres; el siguiente que más conviene,
  … Nv 6, cuesta 10: los guardo.» (una vez por situación). Diagnóstico: «Codex · nombre: 7 puntos libres · Ataque físico Nv 3 · …».
- Interruptor «Puntos del Codex» en Ajustes avanzados (por omisión, encendido) y en «Todo automático». Lo gastado no se recupera.
- No se reclaman las recompensas de EXP o Zeny de algunas entradas («Resgatar» en la guía): en el cliente no hay una acción del Codex para
  eso.

**Comprobado:** 612 pruebas, todas bien; 6 nuevas:
- 3 de `PuntosDelCodexTest`: leer el retrato y los parciales (y el fuera de orden); qué elige cada papel y que guarda si no alcanza; con
  120 puntos, el que pega con armas reparte en 4 atributos o más, con Ataque físico adelante y nada en Ataque mágico;
- 3 de `SesionCodexPuntosTest`: abre, gasta de a un nivel con su confirmación, guarda y cierra, y vuelve a los 20 min; cierra si el
  servidor rechaza el punto o no manda el retrato; apagado no abre el Codex.

Lo del servicio y la pantalla se comprobó compilando el APK. El protocolo sale del cliente; no se vio contra el servidor en vivo.

### La pieza nueva se refina en la mochila antes de ponérsela (v1.184)

Pedido: «creo que el refinamiento está refinando todo equipo de la mochila, incluso el que no le sirve». Con el diagnóstico de la
v1.183 y el código: el refino solo toma lo puesto (lo recogido entra como «no puesto» y la lista de equipo lee dónde está puesto, no
dónde se puede poner). Lo que sí pasaba: cuando la build pide otra pieza para una ranura y esa pieza a +0 rinde menos que la puesta pero
la supera con refinos seguros, la app se la ponía a +0 y la refinaba puesta. Un rato con una pieza peor, y la pieza vieja (ya refinada)
quedaba sin uso. KnightSkuner: Gafas de Protección +4 (v1.180) cambiadas por un Yelmo que hoy va en +5. Angel: «¿seguirá refinando la
pieza hasta que rinda más que la puesta? Eso es bueno».

**Ahora** (`EquipoDeBuild.Estado.PREPARAR`, `Linea.refinarA`, `EquipoDeBuild.preparacion`):
- Esa pieza se refina **en la mochila** hasta el nivel que la hace superar a la puesta (solo pasos seguros, 100 %, con el material que
  ya tiene; el mismo cálculo de antes), sin quitarse la puesta. Al superarla, «ponerse de la mochila» se la pone, y desde ahí sigue el
  refino de siempre hasta +10.
- Mientras se prepara, la pieza puesta en esa ranura ya no se refina (se va a cambiar: refinarla era tirar material).
- La que se compra para eso no se pone al salir de la tienda: se prepara en la mochila igual (`Compra.ponerse` / `Plan.ponerse`).
- En la forja, la de la mochila no se quita ni se vuelve a poner: va directo, sube hasta ese nivel y queda en la mochila («Refino: la
  pieza queda en la mochila, +N»). La lista «Refino …» del diagnóstico la marca «(en la mochila, antes de ponérsela)».
- Lo que no es de la build ni se prepara nunca se refina en la mochila.

**Comprobado:** 616 pruebas, todas bien; 4 nuevas de `PrepararEnLaMochilaTest` (se prepara y al superarla se pone; el plan de refino sube
la de la mochila con pasos seguros, para en el nivel justo y no refina la que se va a cambiar; lo comprado para prepararlo no se pone al
salir; en la forja no se quita ni se pone y quedan puestos los de antes). Una de la v1.168 que esperaba el comportamiento de antes
(ponerse las Sandalias a +0) ahora espera que se preparen hasta +3. Lo del servicio, compilando el APK. No visto en vivo.

### La progresión completa: runas, cartas, Jornada, peso, renacimiento y panel (v1.185)

Pedido: el plan de mejora de la progresión (`PLAN_PROGRESION.md`), todo junto: «que no gaste en runas, el renacimiento automático está
bien, haz todas las fases y antes de entregar haz una pasada para corregir errores». Una sola versión con las fases 1 a 5 y 7 del plan.

**Fase 1 · errores y huecos**
- *Guardados de la config:* cada sesión cuenta cuántas veces por hora guarda la config del bot y qué campos cambian entre una y otra; con
  12 o más en una hora lo anota una vez. Diagnóstico: «Config · nombre: N guardados en la última hora · cambió: campo (n)…».
- *Probabilidad de carta:* 0,5 % por cada 100 monstruos (1 de cada 20.000, la tasa de la wiki; antes 1 %) cuando el Codex no da la tasa,
  × 1,02 por los monstruos Elite (1 de cada 100 con triple de drop).
- *Atributos:* al cumplir lo que pide la fase de ahora sigue con la siguiente fase en orden; solo guarda si el siguiente punto cuesta más
  de lo que tiene (antes se quedaban puntos sin usar hasta entrar al nivel de la fase siguiente).
- *La línea «Forja:»* dice hace cuánto se escribió («hace N min») si es vieja.
- *Pase:* no se verifica con la config recién guardada (30 s) ni con una sin confirmar.
- *Invitación de más:* el que entra al grupo con la contraseña no recibe además una invitación (30 s).
- *Peso:* con 40 % o más, el diagnóstico dice qué es lo que más pesa y no se vende («Peso: … · lo que más pesa sin venderse: …»).

**Fase 2 · equipo**
- *Runas* (`Runas`, `EnMochila.runas`): se leen las 5 «opciones» de cada pieza en las listas de la mochila (EQUIP y EQUIP2), en lo
  recogido (ACK8) y en ZC_CHANGE_ITEM_OPTION (0x0b43), con el formato del cliente (`short index, short value, char param`; rareza = param:
  Común, Incomún, Rara, Legendaria; nombres de la tabla del cliente). Cuentan en el valor de la pieza con las mismas unidades (una runa de
  DEF +2 vale DEF +2; ATK mágico, conjuración y costo de SP para quien caza con magia; ATK %, daño crítico y a distancia para quien pega
  con el arma): una pieza que cayó con buenas runas le gana a la de tienda, de dos copias iguales se pone la de mejores runas y la
  proyección del cálculo de armas quita las runas de lo que sale y suma las de lo que entra (también la velocidad de ataque %). Lo que
  trae runas Raras o Legendarias no se vende. Se ven en la pestaña Equipo (con el color de su rareza) y en el diagnóstico («Runas · …»).
  **Nunca se resortean** (2.000.000 de zeny por giro).
- *Cartas de la build* (`Encaje`, `MandadoDeCarta`): la carta que pide la fase para una ranura se encaja sola en la pieza de la build
  puesta ahí, solo si es la definitiva (la misma en esta fase y en todas las siguientes) y tiene encaje libre; tantas de una carta como
  pida la fase. Como el cliente: se quita la pieza (el servidor solo encaja en la mochila), CZ_REQ_ITEMCOMPOSITION_LIST con la carta, la
  pieza tiene que estar en la lista que manda el servidor, CZ_REQ_ITEMCOMPOSITION, y se vuelve a poner; cada paso espera 10 s y, si algo
  falla, la pieza se vuelve a poner y esa carta en esa pieza espera 2 h. Va con la progresión de equipo. Las cartas que la build va a
  encajar no se registran en el álbum ni se venden (las que sobran, sí).
- *Piezas que solo caen:* las que faltan de la build suman, en los mapas donde caen, media hora de la EXP de ese mapa por cada una que se
  espera por hora (hasta 2): el autopiloto las va a buscar cuando los mapas rinden parejo («· farmeo de la build: X (≈N por hora)»).
- *Historial de la forja:* «Forja · nombre: 12 intentos: 10 logrados, 2 fallidos (bajó 1 nivel) · último: …».
- *Habilidades que no sirven con el arma de ahora* (maestrías, Rapidez con Dos Manos, Adrenalina, ataques de otra arma): se avisan en el
  diagnóstico; el reset nunca se hace solo.

**Fase 3 · renacimiento automático** (`Trascendidas`; Angel: «automático está bien»)
- El camino de la build sigue después de la 2ª clase: Aprendiz T (con la Valquiria, a Base 99 y Job 50), la 1ª clase T (Job 10) y la 2ª
  trascendida de su línea (Job 40): Caballero → Aprendiz T → Espadachín T → Lorde. Lo ofrece el Marco de Classe del servidor
  («renascimento», «troca-de-classe-t», «transcendencia») y lo hace la misma visita al Mestre de los otros cambios.
- Antes de renacer gasta los puntos de habilidad que sobran (el juego lo pide). Si falta otra cosa (el carrito, el Peco Peco), espera y lo
  dice. En el menú de la Valquiria elige «Renascer» (o el «Sim» de la pregunta aunque avise que recomienza); «desistir» o «cancelar» nunca.
- Renacido (nivel 1, el equipo en la mochila) va al Campo de Prontera, no al mapa de antes.
- Para todo lo demás una trascendida es su clase base (equipo, tablas, build): Lorde = Caballero.

**Fase 4 · EXP**
- *Jornada de Midgard* (`Jornada`): lo que falta en cada mapa suma a su EXP por hora (600, 3.000 o 9.000 de base por misión según el
  nivel del mapa), repartido en lo que tarda en juntar los abates que faltan (no menos de 20 min); en grupo, la de cada uno. Al
  completarse deja de sumar y el autopiloto rota. Las listas para recibir se reciben solas. «Mapa: … · 2 misiones de la Jornada …» y
  «Jornada: aquí … · con más pendiente: …».
- *Codex:* el Acierto y la Esquiva se pesan con sus números contra los monstruos del mapa (si ya acierta siempre, el Acierto no vale;
  si falla, vale ataque ÷ acierto; la Esquiva, solo contra los que pueden fallarle).

**Fase 5 · economía y mochila**
- *El almacén automático del bot del servidor* existe (estados «indo-ao-armazem», «guardando-itens»), pero el cliente lo borra de la
  config al aplicarla y no trae cómo configurarlo: la app tampoco lo toca. En su lugar, el **equipo de su clase que sobra** se vende
  (`Sobrante`): una armadura, casco, capa, calzado, escudo o accesorio que rinde igual o menos que lo puesto en su ranura (con refino y
  runas) y que la build no pide. Se guardan las armas, lo de la build, lo que rinde más y lo de una ranura vacía.
- *Para qué se guarda el zeny:* «Zeny: … · reserva … (la mayor entre tu mínimo y el 25 %) · el refino usa lo que sobra, hasta … por
  visita · runas y removedor de cartas: nunca».

**Fase 7 · pantalla:** panel «Progresión» en Estado (principal y cada acompañante): clase o renacimiento, equipo, cartas, refino, runas,
Codex, álbum, Jornada y peso, con lo que sigue y qué lo frena.

**No se hizo:** resortear runas (pedido); la Praça de MVP (fase 6, necesita VIP o tickets); los bonos de daño en porcentaje del álbum
(raza, tamaño) en el cálculo: los fijos (ATK, HIT, DEF… del álbum, del Codex, de las cartas y de las runas puestas) ya vienen en los
números del servidor que usa el cálculo; el «Resgatar» del Codex no existe en el cliente.

**Pasada de revisión antes de entregar** (tres revisiones independientes del cambio, contra el cliente del juego y los datos):
- *Cartas:* solo se encaja una carta que la build mantiene hasta el final en esa ranura y solo en la pieza principal (no en una
  alternativa): había 96 casos de fases que cambian la carta (la Sobrepeliz de la odalisca: Condor del 25 al 45, Raydric desde el 46). El
  álbum guarda solo las de la configuración final. Una confirmación tardía del encaje se toma; una reconexión a mitad vuelve a poner la
  pieza; no se viaja mientras se encaja; con el encaje apagado, las cartas van al álbum.
- *0x0b43* no se aplica a la mochila (el cliente lo usa solo para mostrar la ficha); lo recogido con el 7 también trae runas.
- *Arma:* las runas de ATK %, daño crítico y a distancia cuentan para quien pega con el arma (antes valían 0 ahí); el ATK mágico (fijo y %)
  de piezas y runas entra en la proyección (sin eso un mago podía alternar entre dos bastones).
- *Jornada y farmeo:* cada misión avanza solo con su monstruo, sin los que el bot ignora ni los jefes; antes una misión de un monstruo
  ignorado dejaba un premio fijo y el autopiloto podía quedarse en un mapa peor.
- *Sobrante:* no compara con una pieza que la clase siguiente no puede usar, ni con un casco que ocupa más ranuras; no vende visuales;
  sin build por fases no vende equipo.
- *Codex:* el Acierto y la Esquiva se pesan por monstruo (por cuántos hay y sin jefes): un jefe esquivo ya no infla el Acierto.
- *Grupo:* el que queda más de 30 niveles por debajo (el que renació) sube por su cuenta; antes llevaba a todos a mapas de nivel 1.
- *Clases:* las trascendidas en los ataques mágicos del Codex y en el aviso del arco; el Caballero y el Templario montados ya tienen
  clase; las tablas del juego siguen con el nombre trascendido (el balance lo distingue); en el mapa de la Valquiria no se confirma al
  guía de otra clase; si se cae justo al renacer, va al Campo de Prontera.
- *Habilidades que no sirven:* no se marca la que es requisito de otra aprendida (Golpe en Remolino pide Maestría en Dos Manos y Rapidez),
  ni nada sin arma.
- *Atributos:* lo que el servidor no dejó subir hace un momento no hace saltar a la fase siguiente.
- *Pantalla:* el panel «Progresión» se guarda 5 s y no calcula lo que pesa con menos del 40 %.

**Comprobado:** 647 pruebas, todas bien; 31 nuevas: `RunasTest` (10: las listas EQUIP y EQUIP2, lo recogido con el 7 y el 8, la ficha
0x0b43, el valor por perfil, las decisiones de equipo y la proyección), `EncajeTest` (8: qué carta va en qué pieza, fases que cambian la
carta, el álbum, el mandado entero, fallos, confirmación tardía y reconexión), `RenacimientoTest` (4), `JornadaTest` (2), `SobranteTest`
(3), `ForjaYHabilidadesTest` (4); y una de la v1.158 que ahora espera el renacimiento después del Caballero 99/50. Lo del servicio y la
pantalla, compilando el APK. El protocolo nuevo (runas, encaje de cartas, Valquiria) sale del cliente del juego; no se vio en vivo.

### El motor de cálculos: más rápido, más liviano y más preciso (v1.186)

Pedido: «centrar los recursos en el motor de cálculos: buscar y corregir todos sus problemas; un motor que calcule rápido, con más
precisión e inteligencia y que gaste lo menos posible del celular».

**Más rápido y liviano.** Medido con `MedirMotorTest` (una vuelta del autopiloto: Caballero 60, un catálogo del tamaño del real y un
grupo de 3; en la PC, la menor de 6 vueltas, cada una sin nada guardado; `MEDIR_MOTOR=1 gradle -p nucleo test --tests '*MedirMotorTest'`):

| Parte | v1.185 | v1.186 |
|---|---|---|
| Riesgo de pociones y umbrales | 13,9 ms | 10,6 ms |
| Mapas (rendimiento de todos) | 4,8 ms | 2,7 ms |
| Riesgo de los 12 mejores mapas | 7,6 ms | 5,6 ms |
| Ruta al 99 | 42,7 ms | 13,0 ms |
| Ruta del grupo | 147,8 ms | 46,6 ms |
| **Vuelta completa** | **220 ms** | **81 ms** |

Y como las dos rutas ya no se rehacen en cada vuelta, una vuelta normal del autopiloto pasa de unos 220 ms a unos 22 ms (en el celular
todo tarda varias veces más; el ahorro es el mismo en proporción). Además se quitaron dos gastos que solo había en el celular (abajo).
- *Lo ya calculado se reutiliza* (`MotorDeCaza.rendimiento`): una vuelta pedía muchas veces lo mismo (el mapa de ahora para cada arma y
  cada poción, los mismos mapas en la ruta de cada uno). Se guarda un minuto, con todo lo que cambia el resultado en la clave (el mapa, tus
  números, los datos, el catálogo, lo aprendido y su versión, tus reglas de venta y su versión, la gente, el botín del Codex…); cada
  vuelta suelta lo vencido. Las rutas guardan lo suyo aparte (`MotorDeCaza.aparte`, los últimos 400) y lo sueltan al terminar, para no
  desplazar lo que la vuelta siguiente reutiliza.
- *La ruta al 99 y la del grupo* solo se muestran: se rehacen al cambiar tu nivel, atributos, equipo, clase, build, habilidades, SP,
  calibración, poción, lo que ignoras o tu zeny (cada vez que se duplica; en grupo: quiénes, sus niveles, equipo, clases, papeles, builds
  y ataques), o cada 30 min.
- *El riesgo* (`SimuladorDeRiesgo`): el mapa se calcula una vez para todas las pociones y umbrales (antes una vez por combinación), y la
  pelea ya no crea listas en cada abate (el mismo resultado, comprobado en 3.480 simulaciones, en la mitad del tiempo). Se probó también
  cortar a las 2 h sin muertes y quedarse con el primer umbral seguro: la revisión mostró que en algunos mapas elegía una poción que mata
  más tarde (cuando aparece el agresivo raro) y se quitó.
- *El catálogo del servidor* busca cada mapa por su id: antes recorría la lista entera en cada consulta (cientos de mapas, miles de
  consultas por vuelta). *Los mapas de cada nivel* calculan el nivel medio de cada mapa una vez. *Lo aprendido de todos los mapas* (EXP,
  botín, pociones) se suma una vez hasta que cambie (antes, tres veces en cada cálculo).
- *Las notas de cada cálculo* («Pegan fuerte…», «Va a vender cada…») se arman solo si alguien las lee: casi ningún cálculo se muestra y
  darles formato era buena parte de lo que tardaba cada uno.
- *En el celular:* la regla de venta que el motor consulta por cada objeto de cada monstruo armaba un texto largo en cada consulta (cientos
  de miles por vuelta); ahora es un número. La pantalla convertía la config entera del bot a texto en cada repintado para saber si el
  cálculo del mapa seguía valiendo; ahora compara directo. El nombre de cada clase se normaliza una vez (se pedía en cada golpe). El hilo
  del autopiloto corre con prioridad de fondo (no le quita CPU a la conexión ni a la pantalla, y en los celulares con núcleos grandes y
  chicos va a los que gastan menos batería).

**Más preciso.** Una auditoría de las fórmulas contra la wiki oficial del juego (contenido 246, del 28-nov) y el cliente; cada punto
con su fuente:
- *Etapas de EXP* («Os estágios de EXP»): el juego multiplica toda la EXP por la etapa de tu nivel de base: ×3 hasta el 10, ×1 del 11
  al 30, ×0,8 del 31 al 49 y ×0,4 del 50 al 99. La EXP media del catálogo es «antes de bonos y penalidades» (lo dice el cliente) y la app
  no aplicaba la etapa: desde el 50 la EXP por hora salía 2,5 veces más alta (y la EXP pesaba de más contra el zeny al elegir mapa).
- *Golpe básico y velocidad de cada clase* («Neste jogo…» de la wiki): el golpe básico pega ×4,2 en el Aprendiz de Sacerdote (Noviço),
  ×10 en el Sacerdote y ×8,8 en el Sumo Sacerdote, ×6,3 en el Mercader, ×3,3 en el Templario y ×3,8 en el Paladín, ×1,95 en el Monje,
  ×2,05 en el Asesino, ×1,55 en el Pícaro, ×1,65 en el Super Aprendiz, ×1,6 en el Lorde, ×1,3 en el Cazador, ×4 en el Taekwon y ×2,9 en
  el Gladiador Estelar; y atacan más rápido el Templario y el Paladín (40 %), el Monje (35 %), el Sacerdote (30 %), el Sumo Sacerdote
  (25 %), el Super Aprendiz (20 %), el Pícaro y el Acosador (15 %). Antes un Templario salía matando en 9 golpes lo que el juego mata en 3.
- *Balance de las habilidades por clase*: Lâminas Destruidoras ×3 en el Asesino y ×0,95 en el Algoz; Crux Divinum ×2,5 en el Templario y
  ×2,2 en el Paladín; Crux Magnum ×2,5; Luz Divina y Magnus ×3 en el Sacerdote y el Sumo Sacerdote; Impacto Explosivo ×2,6 en el Super
  Aprendiz; Lança Bumerangue ×2,5 y Brandir Lança ×2,45 en el Lorde; Apunhalar y Ataque Surpresa del Pícaro y el Acosador; Destruidor de
  Almas ×3; Rajada Certeira ×2,3 y Desperado ×2,15; los chutes ×3 en el Gladiador Estelar; los combos del Monje; y en el Cazador, «contando
  tudo», Rajada de Flechas ≈1,35× y Chuva de Flechas ≈1,5× (con el ×0,85 que ya traen las del Arquero). El tope del balance pasó de ×2 a ×10.
- *Esperas de las magias del Bruxo y el Sábio*: las del Ragnarok original (las lanzas 0,8 + 0,2 s por nivel: 2,8 s en el 10, antes 1,5;
  Ventisca 5 s, Lluvia de Meteoros hasta 7, Ira de Thor 5). Un mago salía lanzando casi el doble de lo que lanza.
- *Daño mágico por golpe* («cadeia mágica»): MATK × la % del golpe, luego la MDEF y luego INT + VIT/2 del monstruo; antes la % se
  aplicaba después de la defensa (bien solo para las de 100 % por golpe): la Luz Divina salía un 18 a 30 % más baja.
- *La Fuerza Violenta suma a la % de la habilidad* (825 % y no 800 % × 1,25): en el golpe normal da lo mismo.
- *Con katar*, el golpe de la otra mano: 1 % + 2 % por nivel de Ataque Doble del daño de cada golpe básico (21 % en el 10); y Ataque Doble
  ya no sale como «no sirve» con katar.
- *Sobre-refino*: pasado el refino de siempre, cada nivel suma a la base del golpe un valor al azar (hasta 3, 5, 8 o 13 por nivel según el
  arma: un +7 de nivel 4, unos 20 de ATK que la % de la habilidad también multiplica).
- *Aumentar Recuperación de SP*: 6 + 0,4 % del SP por nivel cada 10 s quieto (mientras pelea): un Bruxo con 700 de SP recupera así
  cuatro veces lo natural y puede lanzar más.
- *La regeneración para al 70 % de peso* (no al 50 %): como el bot vende al 70 %, regenera siempre; antes contaba pociones de más.
- *Elite* (1 de cada 100: triple de vida, de EXP y de botín): cuentan en el promedio (un 2 % más) y en la peor pelea si salen al menos
  una vez por hora; la simulación de riesgo los incluye.
- *En grupo*: el monstruo que apanha de más de uno da +25 % de EXP por cada atacante de más que hizo al menos el 5 % del daño; y «con
  pociones» es con más de media poción por hora del tanque contra su regeneración (antes cualquier daño lo marcaba y los mapas en grupo
  perdían contra los de uno solo).
- *La ruta al 99* usa tus habilidades, tu SP y lo que ignoras (antes calculaba a golpe normal: un mago, a bastonazos), y en los niveles
  que vienen sube el ATK mágico con la INT y el SP con el nivel; la del grupo, igual con los ataques de cada uno.
- *La elección de mapa* simula el riesgo de cada mapa con el mismo cálculo (tus habilidades y tu calibración); antes lo volvía a calcular
  sin ellas.
- *A distancia*, el golpe que llega antes de que el monstruo se acerque no cuenta según la hora del golpe (antes, la del paso de 0,5 s).
- *La tabla de refino* es la oficial del 28-nov: todo refina al 100 % solo hasta +4; luego 48 %, 32 %, 32 %, 16 %, 16 % y 8 %, y desde
  el +6 cuesta más zeny. La app creía que un arma de nivel 1 era segura hasta +7. Al refinar sigue mandando la tasa que muestra el
  servidor (la forja la recuerda por pieza); la tabla cuenta hasta verla y para el «refino seguro» de la build.
- Lo aprendido de EXP, de ritmo y de pociones (y la calibración) se borra una vez y se vuelve a aprender: eran correcciones del cálculo
  viejo (la EXP medida ya traía la etapa: contarla dos veces la dejaba en menos de la mitad). Las muertes, las horas y el botín se quedan.

**No se hizo (sin fuente segura):** el crítico de la línea del Ladrón (la tabla del 28-nov dice ×1 y la guía ×1,5 con el doble de
probabilidad: queda ×1,5); el elemento de las armas (los datos de la app no lo traen); hasta 3 agresivos a la vez (el modelo suma uno);
la Recuperación de HP solo quieto; los bonos de regeneración del Codex; la Pericia en Armamento después del elemento. Si se vuelve a correr
`herramientas/wiki-oficial.py` con un `motor.js` viejo, pisaría el balance y las esperas de arriba.

**Pasada de revisión antes de entregar** (dos revisiones independientes del cambio, cada hallazgo comprobado y corregido):
- *Primera:* lo guardado no se enteraba de un cambio de tus reglas de venta (el zeny por hora podía quedar viejo en pantalla): ahora va su
  versión en la clave y la caducidad usa el reloj que no salta si cambia la hora. El corte temprano del riesgo y el quedarse con el primer
  umbral seguro elegían a veces una poción que mata más tarde (10 de 724 casos medidos): se quitó. Las firmas de las rutas no tenían el
  equipo de cada uno del grupo ni el zeny; lo aparte de las rutas guarda los últimos 400.
- *Segunda:* la regla del 70 % de peso no se activaba con lo que manda la app (siempre al menos 1 de espacio libre); la pelea con un Elite
  salía como nota de «Agresivos» en casi todos los mapas (ahora va aparte y solo si sube el riesgo); el plan de habilidades por monstruo
  no contaba la Recuperación de SP (configuraba al bot más lento de lo que calcula el motor); las peleas de cada monstruo quedan como las
  de uno normal y los Elite solo en los totales (el plan de habilidades, la munición y el grupo las comparaban con peleas normales); la
  EXP del recomendador de mapas ya lleva la etapa; dos textos del Pistolero decían refino seguro +5 y +6 (es +4).

**Comprobado:** 672 pruebas, todas bien; 25 nuevas: `MotorRapidoTest` (8: lo guardado, las reglas de venta, lo aparte, las notas, el
catálogo, los mapas de cada nivel, lo aprendido, la ruta con habilidades), `MotorPrecisoTest` (10: etapas, golpe básico y velocidad,
Fuerza Violenta, katar, magia, Recuperación de SP, grupo, Elite, sobre-refino, peso), `PerfilesTest` (6) y `MedirMotorTest` (mide, solo
con `MEDIR_MOTOR=1`); `MotorRealTest` con los números del contenido 246. Lo de la app, compilando el APK.

### Perfiles de equipo (v1.186)

Pedido: «añade en opciones algo llamado perfiles: que guarde las credenciales del equipo actual, así puedo cambiar entre varios equipos sin
tener que cambiar las credenciales de cada uno».

- En la pestaña **Bot**, una sección **«Perfiles»** (antes de «Cuentas y grupo»). «Guardar el equipo de ahora» con un nombre guarda la
  cuenta principal y las acompañantes (usuario, contraseña, personaje y «solo apoyo» de cada ranura) y el grupo (líder, otros personajes,
  EXP en partes iguales, bolsa común y diferencia de entrada). Se guardan cifrados en el teléfono, en el mismo archivo que las cuentas, y
  solo viajan al servidor del juego al conectar, como siempre. Hasta 20 perfiles; un nombre que ya existe se reemplaza (con aviso si es
  otro equipo).
- Cada perfil muestra quién va (la principal con su usuario y los personajes de las acompañantes; nunca la contraseña) y «● En uso» si
  es el equipo de ahora. **«Cargar»** pone sus cuentas y su grupo en lugar de los de ahora: si la app está conectada, se desconecta primero
  (después se toca «Conectar» en «Estado»); lo que estaba «a mano» en el navegador se olvida (era del equipo de antes). Si el equipo de
  ahora no está guardado en ningún perfil, el aviso lo dice antes de cargar. **«Borrar»** (con aviso) borra el perfil sin tocar las
  cuentas en uso.
- Las builds y lo demás de cada personaje ya se guardan por nombre de personaje: al volver a un equipo, cada uno sigue con lo suyo.
- `Perfiles` (núcleo): guardar, reemplazar, borrar, comparar equipos y pasar a texto (`PerfilesTest`, 6 pruebas); `Credenciales`: guardar y
  cargar cifrado; la pantalla, en `MainActivity.armarPerfiles`.


### Las piezas con runas que no le sirven se venden (v1.187)

Pedido (con la captura del panel de progresión: «en la mochila, 5 piezas con runas Raras o Legendarias (se guardan)»): «Si el equipo que
tiene runas no le sirve, ¿por qué las guarda? Solo es peso muerto, a menos que pueda usarlas».

- **Por qué las guardaba:** la v1.185 nunca vendía una pieza con runas Raras o Legendarias, sin mirar si su clase se la podía poner. Las
  runas no se pasan a otra pieza (el Mestre das Runas solo las resortea en la misma) y la app no usa el almacén de la Kafra para pasarla a
  otro personaje: una pieza que ninguna de sus clases usa era peso muerto.
- **Ahora:** una pieza con runas buenas se guarda solo si se la puede poner, con su clase de ahora o con alguna de las que le siguen en su
  build, a cualquier nivel (`Sobrante.leSirve`). Si no, se vende como el resto del equipo que no le sirve.
- Lo mismo con dos reglas que guardaban equipo de otras clases para siempre: lo que **alguna** build pide (la espada de un Caballero en la
  mochila de un Sacerdote) y la opción «Raros (<1 %)», que guardaba casi todo el equipo que cae (casi todo sale con menos del 1 %). Las dos
  siguen guardando lo que sí se puede poner.
- Sin cambios: «Equipo sin build» marcado sigue guardando todo el equipo; lo refinado, lo que trae cartas y lo puesto nunca se vende; sin
  saber su clase, o un Aprendiz sin build (no se sabe a qué clase va), se guarda todo como antes.
- El panel de progresión lo dice: «en la mochila, 5 piezas con runas Raras o Legendarias: 2 se guardan y 3 que no puede usar se venden»
  (una pieza con runas buenas que puede usar nunca se vende). También en el diagnóstico de cada personaje.

**Comprobado:** `SobranteTest` con la regla nueva (una espada de Caballero no le sirve a un Sacerdote ni a un Aprendiz que va a Sacerdote; a
uno que va a Caballero, sí; una pieza de Sacerdote le sirve al Acólito; sin clases, sin dato o sin build de Aprendiz, se guarda); el resto de
las pruebas del núcleo y la app compilando.

### El cálculo con todo: cartas, bono de clase, canciones, espíritus, área, camino completo y renacidos (v1.188)

Pedido: «Todo eso debe entrar en el cálculo» (lo que el cálculo del mejor equipo de 4 dejaba fuera: canciones y espíritus, daño en área,
equipo a +4 sin cartas ni bono de clase, solo del 70 al 99, la dependencia de la Abadía y la versión del juego).

**De dónde salen los datos.** La wiki no publica el bono de clase, la EXP de clase ni lo que hace cada carta; el motor de combate del propio
juego sí (`motor-dados.json`, el mismo que usa su servidor, contenido 246, rev 3005ec7a23). `herramientas/datos-del-motor.py` lo pasa a
juego.json: `clasesMotor` (por clase: nivel de clase máximo, transclase, bono de atributos de cada nivel de clase, EXP de cada nivel de clase,
HP y SP base de cada nivel), los efectos de 585 piezas y cartas (`objetos[i][11]`, los que el motor da por «aceito»; 141 dependen del refino
o del arma y quedan fuera), las casillas pisables de 227 mapas (de su `.gat`), `expBaseTrans` (la curva de EXP de la transclase, de la
tabla oficial de la wiki) y `motor` (la versión de donde salió todo).

**La versión del juego.** La copia automática del cliente (cada 6 h) ahora guarda también el motor (`wiki/motor-dados.json.gz` y
`wiki/motor.js.gz`), anota su versión en `versao.json` y, si cambió, lo dice en `HISTORIAL.md` con la línea para pasarlo a la app
(`datos-del-motor.py` acepta el `.gz`). Así el cálculo queda atado a la versión del juego y se ve cuándo hay que actualizarlo.

**Lo que entra en el motor (y en todos los cálculos de la app):**
- *Bono de clase* (`ClasesDelMotor`): la tabla clásica, idéntica en las 46 clases. El ejemplo de la guía «Como funciona o dano» (Espadachín
  de nivel de clase 10: golpe 46, crítico 115, acierto 83 %) sale exacto con ella. Lo que el servidor manda de un personaje conectado ya lo
  trae; esto es para lo proyectado (la ruta, el análisis de builds).
- *HP y SP* de las tablas del motor (base del nivel × (1 + VIT/100), × 1,25 en transclase); antes, una fórmula aproximada.
- *Cartas y equipo* (`Efectos`): % contra raza, tamaño, elemento y clase del monstruo (los del mismo tipo se suman, los de tipos distintos se
  multiplican, al final del golpe, refino incluido, como dice la guía), el de la magia contra raza, el % de cada habilidad, el daño crítico y a
  distancia, lo que ignora de la DEF, las reducciones del daño que recibes (por raza, tamaño, clase y elemento), la EXP extra por raza, el
  elemento del arma (antes toda arma salía neutra) y la Carta Drake. Atributos, ATK, MATK, HIT, FLEE, crítico, velocidad, DEF y HP fijos solo
  en lo proyectado (`Luchador.armar(sumarEquipo = true)`): el servidor ya los incluye. Al probar otra pieza (el asesor de equipo), se van los
  efectos de la que sale con sus cartas y entran los de la nueva. Antes el motor no sumaba ninguna carta: ni las de tus personajes.
- *Canciones, danzas, dúos y espíritus* (`Actuaciones`, con los números de la wiki de este servidor): cada artista toca todas sus canciones a
  la vez y quien toca no las recibe; solo con su arma (instrumento el Bardo, látigo la Odalisca); los dúos necesitan el par y quien empieza
  no lo recibe (el Banquete de Njord sí: es de los monstruos); los espíritus del Espiritualista según la clase de cada uno (Caballero,
  Herrero, Sacerdote, Cruzado, Asesino, Monje, Artistas, Transcendentales) y Kaahi al tanque. Las velocidades de ataque (Rapidez, Adrenalina,
  Crepúsculo Sangrento, los espíritus del Caballero y del Herrero) no se suman: vale la mayor, como en el juego. A un personaje conectado no
  se le suma otra vez lo que su servidor ya cuenta de una canción, dúo o enlace puesto (por su icono de estado). Antes las canciones solo se
  anotaban, «sin sumar».
- *Daño en área* (`DanoEnArea`): el bot usa una de área solo con 2 o más juntos y cada uso les pega a todos los que alcanza; los que alcanza
  salen de los agresivos que se suman y de la densidad del mapa (sus monstruos entre sus casillas pisables) por las casillas del área (tabla
  de áreas del motor del juego). Una pelea de área da varios abates por búsqueda; en grupo, según la parte del daño de cada uno; la peor pelea
  cuenta a los que te pegan a la vez (hasta 3).
- *Renacidos* (error de la app): la ruta, la EXP medida al subir de nivel y las barras usaban la curva normal también con un personaje
  trascendido. La de la transclase pide, desde el 50, 4 veces la curva original (la normal, el doble): ahora cada uno usa la suya.

**La revisión** (un agente revisó todo lo nuevo antes de entregar; se corrigieron los 8 errores que encontró y 3 de sus dudas):
- Con una habilidad de área, el grupo y el simulador de riesgo restaban la pelea entera del tiempo de un abate y la búsqueda quedaba en 0,5 s:
  salían de más los abates del grupo y las muertes del mapa. Ahora el ciclo es el de una pelea.
- La parte de las peleas en que se usa una de área se guardaba donde la compra de SP lee «lo que alcanza tu SP»: compraba hasta 200 pociones
  de SP a un mago con SP de sobra. Ahora van separadas (`Estrategia.uso` y `alcanzaSp`).
- La pelea de área tomaba el tiempo del golpe normal cuando la habilidad tarda más con uno solo, y lo repartía entre todos los que caen: la
  misma regla que al elegirla.
- Canciones, dúos y espíritus se sumaban otra vez sobre los números del servidor de un personaje que ya los tenía puestos.
- Las velocidades de ataque se multiplicaban (Adrenalina del grupo × Crepúsculo × espíritu); ahora vale la mayor.
- Al probar un arco tras una espada con elemento, el arco heredaba el elemento de la espada.
- Un Bardo con arco «tocaba» todas sus canciones; sin instrumento no hay canciones ni dúo.
- Un nombre con «%» rompía la nota de Kaahi.
- Además: el Crepúsculo Sangrento sí acelera con látigo e instrumento (solo no con arco ni armas de fuego); el simulador de riesgo descuenta
  lo que quitan las cartas del daño que recibes (como el motor); y la peor pelea de área del grupo cuenta a los atacantes igual que la de uno
  solo.

**El cálculo del equipo de 4** (análisis aparte, no cambia la app): 57 builds (las 52 de la app más Bardo y Odalisca con el
Banquete de Njord, dos Espiritualistas —el oficial de daño y uno de apoyo— y el Maestro Taekwon), los 487.635 equipos de 4 (con repetición),
del 1 al 99 cada 5 niveles y otra vez trascendidos (los 4 renacen), con el equipo y las cartas de cada fase de la build, el refino por tramo
(+4 hasta el 30, +6 hasta el 50, +7 hasta el 70, +8 hasta el 85 y +9 desde el 85; trascendidos, +8 hasta el 50 y +9 desde el 50), el nivel
de clase simulado con la EXP de clase de los monstruos (la segunda clase llega hacia el 55), las etapas de EXP del servidor (300 % hasta el
10, 100 % hasta el 30, 80 % hasta el 49 y 40 % desde el 50), canciones, dúos, espíritus, área, los bonos de grupo y de atacantes, y la
competencia en dos escenarios: sin nadie, y con los mapas de la ruta del juego casi llenos (25 por canal) y 5 en los demás. El cálculo
rápido se verifica contra `CazaEnGrupo` en cada corrida (13.850 muestras, desvío máximo 1e-15, el mismo riesgo en todas).
- *Todo el camino* (1→99, renacer y 1→99 trascendido): **Cruzado — Crux Divinum + 3 Sacerdote — Apoyo de lanzamiento rápido**, 691,5 h
  (106,5 + 585,0); con competencia, 730,1 h (112,0 + 618,1). Segundo, a menos de 1 h: 2 Cruzados Crux + 2 Sacerdotes de lanzamiento rápido.
- *Solo el primer camino*: Sacerdote Exorcista + 3 de lanzamiento rápido, 104,4 h (109,7 con competencia).
- *4 builds distintas*: Cruzado Crux + Bardo AGI/DEX + Sacerdote Exorcista + Sacerdote de lanzamiento rápido, 712,2 h (+3 %); con
  competencia gana Cruzado Crux + Sacerdote Exorcista + Sacerdote de lanzamiento rápido + Cruzado de lanza (752,8 h).
- *4 clases distintas*: Cruzado Crux + Odalisca de SP + Sacerdote de lanzamiento rápido + Alquimista de ácido, 763,6 h (+10 %).
- *Con dúo*: 783,9 h (+13 %); el Banquete de Njord (+50 % de EXP para todos) no compensa llevar dos artistas.
- *Con Espiritualista* (no renace): el mejor primer camino, 129,3 h (+24 %).
- La Abadía Maldita 3 manda desde el 90 (11 millones de EXP por hora por personaje); llena (25 por canal) baja a 10,3 y sigue siendo la
  mejor. Del 1 al 89: Alcantarilla de Prontera, Desierto de Sograt, Fábrica de Juguetes, Caballería de Glastheim, Santuario de Rachel,
  Abadía 1 y Lago Abismo 3.
- Con lo de la revisión corregido todo tarda casi el doble que en el primer cálculo (389,9 h): el error de la búsqueda con área les daba a
  los equipos de área muchos más abates de los que hacen.

**Comprobado:** `MotorDelJuegoTest` (7: las tablas de cada clase, la curva de la transclase y una ruta
trascendida más de 3 veces más larga, el ejemplo de la guía con la Carta Hidra y el nivel de clase, cartas que se suman y se multiplican, la
Carta Sapo de Thara, la magia contra raza y la Carta Salamandra, y la pieza que sale con sus cartas), `ActuacionesTest` (5: Crepúsculo,
danzas y todas las canciones a la vez, Bragi e Idun, el dúo y el Banquete de Njord, los espíritus), `DanoEnAreaTest` (3: el tamaño de cada
área, los vecinos por la densidad del mapa, el sacerdote con Magnus en la Abadía) y `RevisionV188Test` (7, lo de la revisión: un grupo de
uno con área da lo mismo que solo y la pelea dura lo que eligió la estrategia, la compra de SP, una canción puesta, las velocidades que no
se suman, sin instrumento no hay canciones y el Crepúsculo con látigo, un nombre con «%», el arco que no hereda el elemento y el riesgo con
la Carta Sapo de Thara). Todas las pruebas del núcleo, la app compilando, y `datos-del-motor.py` corrido sobre la copia del cliente (solo
agrega la clave `motor`).

### Las runas: cómo funcionan, la copia con mejores runas puesta y el refino con copias (v1.189)

Pedido: «¿También detecta las runas sueltas que tengo y sean las mejores opciones para el personaje y las ponga en el equipo? Aún no sé
cómo funciona lo de las runas realmente, ¿puedes investigar?»

**Cómo funcionan** (wiki del juego, sistema «Runas» del 27-nov-2026, y su cliente):
- Son bonos que nacen con el equipo que cae de monstruos: de 1 a 4 por pieza, solo en armas, armaduras y fantasías; el equipo de tienda no
  trae. Cada una tiene rareza (Común, Incomún, Rara, Legendaria) y cuanto más rara, más bono: HP +10–30 la Común y +220–400 la Legendaria,
  ATK +1–2 y +12–20, DEF, precisión y esquiva +1–2 y +10–15, crítico +1 y +7–10, ATK mágico +1–2 % y +8–10 %, recuperación de SP, SP
  máximo %, costo de SP, conjuración y velocidad de ataque. La misma puede salir más de una vez; las armas físicas tienden a sacar runas
  físicas y las mágicas, de magia.
- **No hay runas sueltas:** no se sacan de una pieza, no se pasan a otra ni se encajan como una carta. Lo único que las cambia es el
  Mestre das Runas (plaza de Prontera, 158 179, sus copias en Payon, Geffen, Morroc y Alberta, o «Runas» en el menú de arriba): resortea
  todas las de una pieza que está en la mochila por 2.000.000 de zeny o 5 RO Cash por giro, sin cambiar cuántas son; después se elige
  quedarse con las nuevas (gratis) o volver a las antiguas (250.000 zeny más). El Selo de Runa (tienda de RO Cash) deja una sin cambiar en
  el giro (al menos una queda sin sello). Refino, cartas y encajes no cambian. La app no resortea (Angel: «que no gaste en runas»).
- La «Runa da Escuridão» y la «Runa Sangrenta» que aparecen en la mochila son material que cae de monstruos (sin efecto; el NPC paga 1.263
  y 1.008 zeny), no runas de equipo.

**Lo que ya hacía la app** (v1.185): lee las runas de cada pieza, las muestra y las cuenta en lo que vale la pieza según cómo pega el
personaje (con magia, con el arma, a distancia); de lo que no es de la build se pone lo que más rinde con sus runas; de dos copias en la
mochila, la de mejores runas; y el cálculo de armas suma las runas de la que entra y quita las de la que sale.

**Lo que faltaba:**
- *Con la pieza de la build ya puesta*, otra copia igual que caía con mejores runas (o con más refino) se quedaba en la mochila para
  siempre. Ahora se pone (`EquipoDeBuild.mejorCopia`): armadura, cascos, escudo, capa, calzado y accesorios (el accesorio, en la misma
  ranura); la otra queda en la mochila. Con cartas en la puesta no se cambia (encajadas no salen). Las cuentas son las de siempre (cada
  refino 0,7; las runas en las mismas unidades): unas Botas +4 con HP +20 (7) no se cambian por otras +0 con DEF +2 (6); por unas con
  DEF +12 Legendaria (16), sí. Ya puesta la mejor, no vuelve a la otra.
- *El arma de un mago*: la copia con runas de magia (ATK mágico %) no pasaba el control de «reemplazo seguro», que solo contaba las runas
  del que pega con el arma; se quedaba con la de HP +20. Ahora una copia pasa si rinde más para alguien (con el arma, con magia o a
  distancia) y lo que conviene a cada uno lo decide el plan con su perfil (`DirectorDeEquipo.copiaMejorParaAlguien`).
- *El refino*: con otra pieza igual en la mochila, el refino automático no sabía cuál subir y no refinaba nunca («lleva otra pieza igual en
  la mochila»). Ahora las runas también distinguen las piezas: con runas distintas se refina la puesta, y la forja la reconoce por ellas si
  cambian los índices al reconectar (`Sesion.porQueNoRefina`, `MandadoDeRefino`, y la revisión de la build cuenta con ese refino). Dos
  iguales con las mismas runas (o sin ninguna) siguen sin refinarse, como antes.

**Comprobado:** `RunasPuestasTest` (5: la copia con DEF +6 Rara reemplaza a la puesta con HP +20 y el servicio se la pone; ya puesta no
vuelve; el refino de la puesta contra las runas de la otra y nada con cartas; el accesorio en su misma ranura; el arma de un mago por su
copia con ATK mágico +8 % y dos iguales sin diferencia no se cambian; dos copias con runas distintas ya no frenan el refino: se pone la de
la runa y se queda para refinarla en vez de ponerse las del Eden) y `MandadoDeRefinoTest` (+1: con otra copia de otras runas y los índices
cambiados al reconectar, la forja sigue con la suya). Todas las pruebas del núcleo y la app compilando.

## El Álbum de Cartas en los cálculos, y el piloto que olvidaba sus mapas alternativos (v1.190, 1-dic-2026)

- *El álbum en el daño y la defensa* (punto 1.11 del plan): los bonos en % del Álbum de Cartas de la cuenta (daño contra raza, tamaño
  y elemento, daño crítico y a distancia, y las reducciones por raza, tamaño, elemento y a distancia) entran en los cálculos de la
  principal y de cada acompañante, con su propio álbum (`AlbumDeCartas.efectos`, `Luchador.conAlbum`). Los fijos (ATK, HIT, HP…) no:
  ya vienen en los números del servidor. El álbum nombra la raza «DemiHuman» y el motor del juego «Demihuman»: se traduce. Al probar otra
  pieza el bono del álbum se conserva (`Luchador.album`; antes se cambiaban todos los efectos por los del equipo nuevo). La ruta al 99 parte de
  esos mismos números, así que también lo cuenta.
- *El piloto de misiones*: al vaciar la cola no se olvidaba qué mapa alternativo «no contó» para una misión, y esa misión ya no volvía a
  probar otro mapa aunque se volviera a poner en la cola. Ahora `limpiar` también borra eso y los motivos de rechazo.
- *La config de la principal guardada en cada cálculo*: el autopiloto la mandaba siempre que hubiera una acción de pociones o el papel
  devolviera su lista de pociones, aunque al final quedara igual a la que ya tenía (el orden del papel deshacía el de la poción del
  riesgo). Ahora solo se manda si cambia algo, pociones incluidas (`ConfigDeRol.firmaConPociones`).
- *El pase y el autopiloto se pisaban la config de la principal* (diagnóstico de la v1.186: InvictoSkuner, 23 guardados en una hora,
  «skills» 14 veces): el pase elegía las habilidades contra su objetivo con los números de la principal sin los buffs del grupo y el
  autopiloto con ellos; con otro daño estimado elegían otra habilidad (Crux Divinum o Golpe Fulminante) y cada uno volvía a guardar la
  suya. Ahora el pase usa los mismos números que el autopiloto (`Autopiloto.configPrincipalPase`).
- *Llamar al grupo*: al pasar a otro mapa el líder llamaba aunque hubiera llamado hacía menos de 30 s, y el juego lo rechaza. Ahora
  respeta siempre los 30 s (y 2 min si es el mismo mapa).

**Comprobado:** `GrupoTest` (la llamada a otro mapa a los 10 s no sale; a los 31 s sí) y `AlbumEfectosTest` (2: los bonos en % entran y los fijos no, con la raza traducida; el luchador suma el álbum y sin
álbum o sin su estado queda igual). Todas las pruebas del núcleo en verde. La app no se compiló aquí (sin SDK de Android).

## La tienda y las pociones, los puntos del Codex y las praças durante el pase (v1.191, 1-dic-2026)

Angel: «se tarda demasiado en llegar al 80 de capacidad y los personajes se quedan sin pociones; la opción de ir a tienda solo manda
al principal».

- *Reponer pociones sin esperar al peso*: la principal solo iba por pociones si el cálculo decía que bebe 3 o más por hora (ella sola);
  en grupo, con las curas, salía menos y no iba nunca aunque se quedara sin ninguna. Ahora, como los acompañantes, las gasta si se le
  vieron más, si el cálculo dice 1 o más por hora o si no le queda ninguna con pociones en su lista; y va antes de quedarse sin nada (lo
  de 20 min de caza, mínimo 8). Los acompañantes, con la misma regla (antes también 3 por hora).
- *El viaje a la tienda lleva al grupo*: cuando uno va, los demás aprovechan el viaje si les quedan menos del doble de su mínimo de
  pociones o llevan algo que vender que pese el 5 % o más (`Acompanante.aprovechaViaje`). El botón «Ir a la tienda» lleva a todos.
- *Puntos del Codex*: si el atributo que más conviene estaba trabado por algo que no son los puntos, se guardaban todos para él y no se
  gastaba ninguno (INTERDIK con 11 libres). Ahora se salta y se compra el siguiente (`PuntosDelCodex.siguiente`).
- *Praças durante el pase*: la principal no entraba nunca mientras el pase cazaba (casi siempre) y, con ella cazando, el apoyo puro
  tampoco: InvictoSkuner y Tamiris terminaban el día con sus 30 + 30 min libres. Ahora la principal va también con el pase, de a uno
  (si ningún acompañante está en la suya); el tiempo de la praça es del día y la misión del pase sigue después.

**Comprobado:** `PuntosDelCodexTest` (+1: el mejor trabado por otra regla se salta). Todas las pruebas del núcleo en verde. La app no se
compiló aquí (sin SDK de Android): la compila el CI al subir.

## El daño medido de cada habilidad, el pase que cede si cuesta demasiada EXP y las muertes en la praça (v1.192, 1-dic-2026)

- *El daño de cada habilidad con lo que se ve en el juego* (`AjusteMedido`): en cada cálculo del autopiloto, para la principal y cada
  acompañante, se compara en el mapa de ahora y contra los monstruos que caza el daño medio que muestra cada uso (la observación de
  combate) con el que calcula el motor para ese mismo uso. El cociente corrige esa habilidad en todos los cálculos (elección de
  habilidad, mapa, equipo, riesgo y ruta). Con cuidado: 30 usos como mínimo, se acerca a 1 con poca muestra y queda entre ×0,5 y ×2. Lo
  aprendido se queda durante la conexión. Esconjurar no se ajusta. En el diagnóstico: «Daño medido por habilidad: Crux Divinum ×… (medido
  … por uso contra … calculado, N usos)».
- *El pase cede si cuesta demasiada EXP*: cada 10 min compara la EXP por hora del grupo en el mapa del pase con la del mejor mapa del
  autopiloto. Si es menos del 40 %, deja ese monstruo 1 h y sigue con otra misión (o, sin otra, el autopiloto vuelve a elegir mapa).
- *Morir en la praça*: la primera vez se vuelve a intentar en 30 min (antes 10); si vuelve a morir en esa praça, hasta el día
  siguiente (adentro caza solo, sin curas: INTERDIK, VIT 4).

**Comprobado:** `AjusteMedidoTest` (3: sigue lo medido acotado y acercado a 1 con poca muestra; sin muestra, en otro mapa o de otra
habilidad no ajusta; el factor multiplica el daño de la habilidad). Todas las pruebas del núcleo en verde. La app la compila el CI.

## Lo medido también en el golpe básico y en el daño recibido, por ventanas y guardado (v1.193, 1-dic-2026)

- *El golpe básico y el daño recibido con lo que se ve en el juego*: como las habilidades (v1.192), con las filas «ataque básico propio»
  y «ataque básico recibido» de la observación de combate. El del golpe básico corrige el daño normal y el crítico
  (`Luchador.basicoMedido`); el recibido corrige lo que quita cada golpe de un monstruo (`Luchador.recibidoMedido`, en
  `MotorDeCaza.golpeSuyo`): con él el riesgo, las pociones y la elección de mapa usan lo que de verdad les pegan. En el diagnóstico,
  «Daño medido: … · Golpe básico ×… · Daño recibido ×…».
- *Por ventanas* (`MedidorDeCombate`): la observación se suma toda la conexión; ahora solo cuenta lo de después del último cambio de mapa o
  de monstruos ignorados (antes se mezclaban los monstruos de otro filtro, p. ej. al entrar o salir del pase).
- *Guardado por personaje*: lo aprendido se guarda y se carga al reconectar (antes se perdía).
- *Los espíritus del grupo* (Luz Divina ×5, Escudo Bumerangue ×2, Lâminas Destruidoras ×2) multiplican la corrección medida de esa
  habilidad en vez de reemplazarla.
- *La ruta al 99* se rehace cuando cambia lo medido.
- *El pase compara el valor de la hora* (zeny + EXP × 0,1, como el autopiloto), no solo la EXP.
- *El diagnóstico abre más rápido*: los buffs del grupo los calcula el autopiloto en su hilo; la pantalla ya no los recalcula al abrir.

**Comprobado:** `AjusteMedidoTest` (+1: el golpe básico se mide; otro filtro abre ventana nueva sin perder lo aprendido; se guarda y se
lee). Todas las pruebas del núcleo en verde. La app la compila el CI.

## Lo que mostró el diagnóstico de la v1.192: peso que no se vendía, pociones y ataques que iban y venían (v1.194, 1-dic-2026)

- *Peso que no se vendía*: SarenixX al 76 % con 326 Raciones para Bichito (18,6 %) y Stravline al 75 % con 166 Fracon y 156 Emveretarcon
  (23 %), con «vendible 0 %»: por eso la compra de la Carabina de Stravline quedaba frenada por peso. La Ración se guardaba como comida
  de mascota (la línea «Curación») y el Fracon y el Emveretarcon como material de refino, aunque sirven solo para armas de nivel 1 y 2.
  Ahora se guardan como mucho 30 Raciones (todas si es de la línea del Alquimista) y 10 de cada mineral (todos si lleva puesta un arma
  de ese nivel); lo de más se vende (`Registro.sobraDeLoGuardado`, `cuantoVender`).
- *El % de las pociones iba y venía*: la simulación del riesgo pedía 60 % en una vuelta y 70 % en otra, y la config de la principal se
  guardaba cada pocos minutos («sobrevivencia» 5 veces en una hora). Ahora subir va enseguida y bajar solo si lo pide 3 vueltas
  seguidas; y agregar una poción que falta ya no baja el % de paso.
- *Los ataques por monstruo de los acompañantes iban y venían*: con el SP de ese momento y lo medido, el plan cambiaba entre dos casi
  iguales (Redingo: «Cabra: golpe normal» y al minuto «Rocoso: golpe normal»). Si solo cambian los ataques, como mucho cada 15 min; un
  cambio de rol, apoyo, mapa, pase o pociones va enseguida.

**Comprobado:** todas las pruebas del núcleo en verde. La app la compila el CI.

## El aviso de «habilidades sin actividad» de un tanque (v1.195, 1-dic-2026)

- Redingo (Cruzado) recibía cada 2 min «Habilidades configuradas sin actividad observada en 120 s: 5. Verifico rotación y munición; #502
  depende de monedas nativas». Dos errores: Golpe Fulminante (#5) está en su lista general solo de reserva (contra cada monstruo usa
  Crux Divinum), así que es normal que no salga; y el texto hablaba de munición y monedas en todos, aunque eso es solo del Pistolero.
- Ahora la vigilancia solo espera las habilidades de las listas por monstruo (o la general entera si alguno la hereda), y el aviso dice el
  nombre de la habilidad y menciona la munición o las monedas solo si el personaje las usa.

**Comprobado:** `VigilanciaAtaqueTest` (+1: la de reserva no alerta). Todas las pruebas del núcleo en verde.

## Lo que seguía sin venderse (v1.196, 1-dic-2026)

Diagnóstico de la v1.194: SarenixX al 88 % de peso con «vendible 0 %» y 2 de SP; en la tienda «Poción Azul: no cabe en la mochila (peso
libre 0)», así que el sacerdote se quedaba sin pociones de SP. Lo que pesaba sin venderse:
- *Ración para Monstruos* (528; 326 = 18,6 %): no es la Ración para Bichito (537) de la v1.194, es otra comida de mascota.
- *Naturaleza Grandiosa* (997; 30 de peso cada una, 104–139 en cada mochila): pedra elemental que solo usa la forja del Herrero; se
  guardaba como material de mejora.
- *Botella Vacía* (713; 482–585): solo la usa el Alquimista.

Ahora se guardan como mucho 30 Raciones para Monstruos, 10 Naturalezas Grandiosas (todas si es Herrero o Mestre-Ferreiro) y ninguna
Botella Vacía (todas si es de la línea del Alquimista); lo demás se vende en el próximo viaje y deja lugar para las pociones de SP.

## «Mejora de equipo» guarda solo lo del refino (v1.197, 1-dic-2026)

Angel: «en mejora de equipo solo me interesa lo de refinamiento». El interruptor de qué guardar pasa a llamarse «Refino: Oridecon y
Elunium» y guarda solo esos materiales y sus minerales brutos (y el Fracon y el Emveretarcon, con el tope de la v1.194). Los materiales
del Eden y de la forja del Herrero (pedras elementales, Ferro, Aço…) ya no se guardan por esa regla: se venden, salvo que los pida una
misión aceptada o que otro interruptor los guarde.

## Fracon y Emveretarcon como el Oridecon y el Elunium (v1.198, 1-dic-2026)

Angel: «Fracon y Emveretarcon que los guarde como el Oridecon y Elunium, el resto que lo venda». El Fracon y el Emveretarcon dejan de
tener tope (la v1.194 guardaba 10): con «Refino» encendido se guardan todos. La Naturaleza Grandiosa pasa de guardar 10 a vender todas
(salvo un Herrero o Mestre-Ferreiro). La comida de mascota sigue con 30 y las Botellas Vacías se venden todas.

## Las habilidades con carga que se cortan (v1.199, 1-dic-2026)

Revisión del Pistolero de rifle (Stravline): su bot usa bien lo de la build (Rastrear el Objetivo contra todos los monstruos, Cara o
Cruz para las monedas, Aumentar Precisión, golpe normal cuando falta SP). Pero de 8.332 Rastrear el Objetivo empezados solo 3.377
pegaron: la carga dura 1,8 s y, en grupo, otro mata al monstruo antes (lo avisa la build). El motor contaba cada uso como si llegara.
Ahora lo medido (`AjusteMedido`) cuenta el daño por lanzamiento empezado (impactos ÷ inicios), así que contra los monstruos que el grupo
mata rápido el motor ve cuánto rinde de verdad y puede preferir el golpe normal. En el diagnóstico: «… · llegan N % de los
lanzamientos».

**Comprobado:** `AjusteMedidoTest` (+1: con la mitad de los lanzamientos cortados, el factor baja a la mitad). Todas las pruebas del
núcleo en verde.

## Revisión a fondo del bot automático (v1.200, 6-dic-2026)

Pedido: «Necesito que des una pasada al bot automático a fondo para corregir posibles errores y hacer mejoras».

Se revisó todo lo que hace solo: el grupo, el renacimiento y el cambio de clase, la sesión con sus mandados (tienda, forja,
purificación, encaje de cartas, praças), el autopiloto (mapas, compras, lo que se vende, puntos) y el servicio que los junta.

**Grupo**
- *Los que cazan aparte por el nivel salen del grupo.* Mientras alguien del grupo está a más de 15 niveles del más alto, el juego no
  reparte la EXP a nadie («ninguém divide nada»). Antes el que cazaba aparte (el apoyo que quedó más de 15 abajo, v1.177; el que renació)
  seguía dentro y nadie recibía el reparto. Ahora sale del grupo del juego, el líder no lo invita, no lo llama ni lo cuenta para pedir el
  reparto, y vuelve al quedar a 12 o menos (`ConfigDeGrupo.aparte`).
- *La principal renació.* Con ella en el nivel 1, el grupo entero bajaba a los mapas de nivel 1 y nadie ganaba nada. Ahora los que quedaron
  a más de 30 niveles por encima cazan aparte en su nivel hasta que ella quede a 12 o menos (`ApoyoAtrasado.adelantado`). Más de 30 abajo
  (el que renació) también caza aparte con la EXP «para quien mata» (antes solo con la repartida).
- *Las praças.* El que era apoyo puro al quedar aparte se sigue tratando como apoyo en las praças. La espera de la praça de EXP (Angel,
  v1.178: esperar al apoyo de 15 a 30 niveles atrás) ya no espera al detenido (contraseña, expulsión), al que renació ni al que caza muy por
  encima de la principal renacida: esperarlos no los mete al reparto y dejaba a todos días sin la praça.
- *La corona.* Si quedó en otro de los tuyos, se la pasa al líder elegido esté donde esté, si está conectado (la wiki: «a qualquer membro
  online, mesmo que ele esteja em outro mapa ou em outro canal»; el cliente tampoco lo impide). Antes esperaba a que llegara al mismo mapa
  y canal, y si caía en uno que caza aparte no se devolvía nunca; ese, ahora, sale del grupo y la corona pasa al siguiente.
- *La llamada.* En el juego, al acabarse el tiempo de la llamada van todos los que no dijeron que no («Indo até o líder...»; la wiki:
  «sem precisar aceitar»). Ahora toda llamada se contesta: «voy» solo a la de tu líder; «no voy», con el motivo en el registro, a la de
  otro de los tuyos que tenga la corona, a la de quien no es tuyo, al líder elegido y al que caza aparte (su prueba de clase, el nivel o el
  mapa del líder que no le abre). Antes la de otro de los tuyos arrastraba a todos (y el servicio los regresaba) y la de quien no es tuyo
  se dejaba correr (`CoordinadorDeGrupo.contestarLlamada`).
- *Crear el grupo.* Con grupo, los intentos vuelven a cero: antes, tras dos grupos creados, los siguientes salían con el paquete clásico,
  sin la contraseña para entrar directo.

**Renacimiento y clase**
- *Renacer con algo pendiente.* El juego da el renacimiento por «disponible» aunque falte algo (gastar los puntos de habilidad, bajarse
  del Peco Peco…) y esconde el botón de la Valquiria hasta cumplirlo. Antes se iba igual, no renacía y lo reintentaba cada 10 min. Ahora
  espera y la línea dice lo que falta.
- *El Peco Peco.* Si lo que falta es bajarse de él, se baja sola con el mismo pedido del botón «Desmontar» del juego (`CZ_REQ_CARTOFF`;
  con Peco ese pedido solo desmonta), cada 2 min como mucho. No si la falta habla también del carro o del halcón: sin Peco, ese mismo
  pedido quita el carro. El carro y el halcón no se quitan solos (hay que volver a alquilarlos): la espera lo dice y lo decides tú.
- *Lo que dice la Valquiria.* Al renacer avisa que «perderá» los niveles, que se «reinicia» o que «recomeça»: eso es lo que se busca y ya
  no frena (antes solo «recomeça»; con «perderá» o «reinicia» no confirmaba nunca). Se confirma si habla de renacer o si no nombra otra
  clase (sin contar «mestre», «professor» ni «criador»): antes la que contaba las trascendidas («podrá ser Lorde, Paladino…») no se
  contestaba nunca. Desistir, abandonar o cancelar siguen frenando.
- *Los puntos que sobran.* Con todas las fases de la build cumplidas, los puntos de atributo que sobran (la transclase da 52 más que la
  clase normal) van a los atributos de la última fase, en proporción a lo que pide y hasta 99 (los que deja en 1 no se tocan). En la última
  clase de la build, con todas sus habilidades en su nivel, los puntos de habilidad que sobran van a las útiles que se puedan subir. Antes
  los dos se guardaban para siempre.

**Mandados de la sesión**
- *La praça cortada.* Si una caída cortó una visita a la praça, la config de antes (con tus ignorados) se devuelve apenas está cazando.
  Antes cualquier viaje en el minuto de red estable (el pase, el autopiloto, al revivir) la soltaba y seguía con la de adentro, sin tus
  ignorados, también en los acompañantes. Si el servidor la metió desde la fila, la visita se vuelve a guardar (a dónde vuelve y con qué
  config).
- *La purificación.* La app toma el resultado del mandado (purificó o no). Antes lo deducía de los minerales brutos que quedaban, y una
  purificación buena contaba como fallida: a la tercera, 24 h sin refino.
- *El encaje de cartas.* Cortado por la conexión o una muerte, se reintenta en 10 min (no en 2 h). Al revivir primero se vuelve a poner la
  pieza y después vuelve a cazar (antes se quedaba en el punto de guardado). El tiempo para ponérsela cuenta desde que vuelve, con hasta
  60 s de espera a la mochila (antes, tras 15 s de reconexión, se rendía sin pedirlo). Tras reconectar busca la pieza por objeto, runas y
  cartas (antes, si el índice cambiaba, podía ponerse otra copia igual sin la carta). Con el HP bajo no se quita la pieza (un tanque sin
  escudo podía morir justo ahí). En «Me pregunta», la pieza quitada también vuelve a ponerse sola.
- *La forja.* La pieza que se prepara en la mochila solo sube con pasos seguros también para el servidor: si su ficha dice menos de 100 %,
  se vuelve sin gastar y la revisión de la build ya no cuenta con ese paso (antes quedaba «para preparar» para siempre y la puesta tampoco
  se refinaba). Si la forja cobra otro precio, otra cantidad u otro material que la guía, el plan usa lo del servidor (antes, un viaje a
  Prontera por hora que terminaba en «coste o material distinto»).
- *La red.* Un paquete desconocido que llega cada menos de 60 s ya no deja la red sin «asentar» para siempre (frenaba, sin decir por qué,
  todo lo que espera el minuto de red estable).
- *Expulsado por el servidor* con el motivo 0 (sin motivo) o 3 (tiempo o mucho retraso): es pasajero y se reintenta con las esperas
  normales. Antes la principal quedaba detenida y apagaba a todo el equipo hasta que lo vieras.
- *Una compra o venta cortada* con resultado incierto queda como fallida (antes, a medias para siempre: la app no sabía que no compró).

**Autopiloto**
- *Lo que sobra se vende.* «Lo de builds» y «Raros» guardaban casi todo el equipo que cae (casi todo está en alguna build o sale con menos
  del 1 %): el sobrante de la v1.185 casi nunca se vendía. Ahora lo que sobra con la progresión de equipo se decide antes. Una copia de una
  pieza de la build que ya lleva puesta sobra si no rinde más y sus runas no son mejores; con cartas o refino nunca se vende; el accesorio,
  solo con las dos ranuras ocupadas y si no rinde más que el peor; si la build pide dos iguales, se guarda hasta tener las dos puestas.
- *Las muertes por mapa.* Una sola muerte (un MVP, un tirón de la red) ya no saca un mapa de la elección unas 13 h: desde la segunda muerte
  reciente cuenta lo que pasó, como para dejarlo por peligroso. Las muertes son del personaje que caza: con otro principal (otro perfil)
  se olvidan; lo demás aprendido (ritmo, EXP, botín, pociones) se queda.
- *Lo ignorado antes del pase y del piloto*, por personaje: era una sola llave y, al cambiar de perfil con un pase o el piloto a medias, al
  principal nuevo se le ponía lo que ignoraba el anterior.
- *El piloto de misiones* junta cada objeto donde cae a buen ritmo: entre los mapas que lo dan al menos a la mitad de la mejor probabilidad
  (el botín del Codex si llegó; si no, el de la wiki), el de menor nivel. Antes, el de menor nivel donde alguno lo soltara, aunque fuera
  al 0,01 %.
- *El mapa del grupo* se valora con todos los que cazan con el grupo aunque en ese momento no estén en tu mapa (antes, con uno en la tienda
  o reconectando se valoraba sin él, y el líder podía irse a otro mapa por eso). Los que cazan aparte no cuentan, ni frenan el cambio de
  mapa ni las compras.
- *El farmeo de la build* solo entra en la cuenta cazando solo (en grupo salía en el texto sin haberse contado).
- *Las compras de equipo fallidas* (se cortó la conexión, el NPC no abrió la tienda, se tardó o un viaje la dejó) se reintentan en 1 h y no
  en 24 h.
- *No refina lo que va a cambiar:* lo puesto en la ranura de una compra ya decidida (le alcanza, no se intentó hoy y puede ir) no se sube
  minutos antes de cambiarlo.

**Servicio**
- *Las muertes de los acompañantes* cuentan para dejar el monstruo del pase o de las cartas (antes solo las de la principal, y el grupo
  volvía una y otra vez donde moría un acompañante). Cazando aparte, a la segunda muerte en una hora en el mismo mapa lo deja 6 h y elige
  otro; sin ninguno seguro, el que abre más bajo, con un aviso (antes se quedaba quieto, a veces en la ciudad tras revivir).
- *El pase y las cartas:* tres viajes que terminan sin llegar dejan ese objetivo (antes pedía el viaje cada 90 s para siempre).
- *El reloj de la principal:* cada paso con su propio try (un error en el cambio de clase o el Eden se saltaba cada segundo la praça,
  ponerse lo de la mochila, el baúl, vigilar el bot y soltar la pausa).
- *El botín:* cazando aparte, cada uno recoge lo suyo (la principal no está para recogerlo).
- *La forja de los acompañantes* también con la principal a mano, en el navegador o reconectando (antes nadie refinaba mientras tanto).
- *Las credenciales cifradas* se abren una sola vez por proceso (el grupo las abría una vez por acompañante y, si el almacén de llaves
  fallaba una vez y la siguiente no, se leía y escribía en archivos distintos).

**Lo que se miró y no se hizo**
- Que compre equipo el acompañante que caza aparte: es un estado pasajero, y una compra a medias al volver al grupo es más riesgo que
  ganancia.
- Vender lo demás que guarda «Curación» (los ingredientes de Culinária): se compra a propósito. La comida de mascota que pasa de 30 ya se
  vende desde la v1.194.
- Reclamar solos los premios del pase: sería una función nueva; el botón «Coletar todos» del juego los cobra de una vez.
- Entregar la prueba de clase de la principal sin esperar 30 s: el servidor tiene que actualizar su marco antes.
- Vagas de misiones por categoría: el rechazo ya espera 10 min y las vagas van por sección (história, quadro, degrau).
- Revisar el peso antes de renacer: lo cubren el viaje a la tienda y el aviso de peso.
- Retomar solo el piloto de misiones tras morir en su meta: ya se pausa a la tercera muerte en una hora y avisa; retomarlo solo lo
  volvería a mandar al mapa donde murió.
- Quitarse solo el carro o el halcón para renacer: obliga a volver a alquilarlos.

**Comprobado:** `RevisionV200Test` (13: la copia que no rinde más sobra y con mejores runas, refino o cartas se guarda; dos accesorios
iguales de la build se guardan hasta tener los dos; la ranura de una compra decidida no se refina; la compra cortada queda fallida; una
muerte sola no cambia la elección y otro principal olvida las muertes pero no lo medido; renacer con faltas espera y la última clase;
la Valquiria que avisa que pierde los niveles o nombra las trascendidas; el piloto por probabilidad; el adelantado de la principal
renacida; el que caza aparte sale del grupo y el líder no lo invita, no lo llama ni lo cuenta; la llamada de otro de los tuyos o al líder
elegido se contesta que no; el plan de refino con lo que cobra la forja; la revisión no prepara con un paso de menos de 100 %),
`EncajeTest` (+2: tras una reconexión larga con los índices cambiados se pone la suya y no otra copia; si el servidor encajó sin que
llegara la respuesta, la que trae la carta), `AutomatizacionTest` (el resultado de la purificación), `GrupoTest` (la corona en otro mapa
y la llamada de quien no es tuyo, que se contesta) y `TiendaTest`. Todas las pruebas del núcleo y la app compilando.

## La app nueva: diseño «noche y oro» (v1.201, 6-dic-2026)

Pedido: «Quisiera poder aplicar este diseño a la app», con el paquete de diseño `RO_Idle_app_rediseño_1.zip`: guía (README), prototipo
(`RO Idle.dc.html`), datos de ejemplo, iconos, notas y 15 capturas.

**Cómo está hecha**
- Jetpack Compose (Kotlin 2.0.21, BOM 2024.12.01, activity-compose 1.9.3). `MainActivity` pasa a `ComponentActivity` con `setContent`.
  Las medidas del diseño van tal cual: 1 px = 1 dp y, en el texto, 1 px = 1 sp.
- Colores: fondo #0A0F1E, paneles #121A2E, texto #F3E9D2, oro #E8BE6A, ámbar #F2A65A, rojo #EF6B63, azul #6EA8FF y verde #7DD3A0.
- Fuentes: Fredoka 600 para títulos y cifras, Nunito 600–900 para el texto (`res/font`). Iconos de Lucide como trazos
  (`ui/TrazosLucide.kt`). Las licencias (OFL e ISC) van en `assets/licencias/`. Se quitan Chakra Petch y JetBrains Mono.
- `ui/` tiene:
  - `Modelo.kt` (`VistaApp`): lo que se muestra, ya en palabras;
  - `ControlUi.kt`: lo que se puede pedir;
  - las pantallas y sus componentes.
- `ControladorUi.kt` (nuevo) arma la vista desde el Registro, los acompañantes, el autopiloto y las preferencias, y manda las órdenes al
  servicio. Se rearma con cada aviso del Registro, como mucho una vez por segundo.

**Lo que ves**
- **Retratos (arriba):** los de tus personajes, la principal y los acompañantes. Tocas uno y todo lo de abajo es de ese; todos muestran
  lo mismo.
- **Barra de abajo:** Personaje · Mapas · Pausar todo · Bot · Registro.
- **Personaje**
  - Arriba: el estado (cazando en…, se quedó sin balas, apoyando, en pausa, murió…) y un aviso cuando algo necesita de ti, con su botón:
    elegir build, comprar balas, ir a la tienda, encender el bot, volver al automático o ver el registro.
  - Después: HP y SP, la EXP por hora y cuándo sube.
  - Secciones: Resumen, Equipo, Build, Habilidades, Mochila y Misiones (las misiones ya no tienen pestaña propia).
  - *Resumen:* la poción y para cuánto alcanza, el peso, el zeny, el botín de hoy, la munición, el mapa y su riesgo. «Jugar a mano» abre
    el juego como antes.
  - *Equipo:* cada ranura con su pieza y su refino. El detalle de la pieza (la hoja de abajo) muestra:
    - el refino (seguro hasta +N) y lo que cuesta el siguiente nivel, con su chance y lo que pasa si falla;
    - «Intentar», «Refina sola hasta» y «Buscar dónde cae…»;
    - la mejor opción de compra, con «Comprar y poner», y lo que sobra.
- **Mapas:** dónde cazar por EXP, Zeny, Objeto o Mejora. Se calcula con el grupo o con los números del elegido, y se puede buscar un
  objeto.
  - «Ir a cazar» viaja a ese mapa.
  - «Cazar aquí», en un objeto, deja al grupo en ese mapa hasta que lo cambies. Lo sueltan «Ir a cazar» en otro mapa y encender «Todo
    automático».
- **Pausar todo:** pausa a todos sin desconectarlos; otro toque y vuelven a cazar.
- **Bot**
  - «Todo automático» y sus 7 partes: mapa y pociones, equipo, álbum, Codex, praças, pase y farmear cartas.
  - El modo del autopiloto: Apagado, Me pregunta o Automático.
  - El bot del juego: modo de ataque, habilidades, pociones, recoger y monstruos a evitar, con «Guardar en el juego» y «Deshacer».
- **Registro:** lo último primero, con filtros (Todo, Alertas, Botín, Viajes, Niveles) y «Copiar».
- **La rueda (arriba a la derecha):** Cuentas.
  - «Agregar cuenta» guarda un acompañante, enciende el grupo y lo conecta.
  - El cupón y «Desconectar a todos».
  - «Más ajustes», con los paneles de antes tal cual: Grupo y acompañantes, Ajustes del autopiloto, Misiones e historia, Objetivos y
    progresión, Guía de builds, Reglas de venta, Guardar y editar perfiles, y Diagnóstico.
  - Un panel abierto se rearma solo cuando cambia lo que muestra: como mucho cada 3 s, y nunca mientras lo tocas o escribes en él.
- **Igual que antes:** la pantalla de conectar (con el estilo nuevo), la notificación con la pantalla apagada, la lista para elegir build y
  «Jugar a mano».

**Lo nuevo del bot que trae la pantalla**
- *Límite de refino por pieza.*
  - Se elige con «Refina sola hasta +N» en el detalle de la pieza y se guarda por personaje y objeto (`Preferencias.limiteRefino`).
  - La forja sola no pasa de ahí: `PlanDeRefino.evaluar` y `siguiente` reciben `limite`.
  - En el tope vuelve a «sin límite»: todo a +10, como siempre.
- *Intentar a mano:* una visita a la forja para subir solo ese nivel (`ServicioCaza.refinarAMano`, `PlanDeRefino.aMano`).
  - Usa las mismas reglas de zeny que la forja sola (sin tocar la reserva) y solo el material que ya tiene.
  - El resultado sale en la hoja y en el registro.
- *Comprar y poner:* compra la pieza recomendada en su tienda y se la pone (`comprarPiezaYa`).
  - Sigue las reglas de la compra sola: no toca la reserva de zeny, no pasa del 70 % de peso y vende el botín de paso.
  - Si ya la tiene en la mochila, solo se la pone.
- *Comprar balas* revisa ya la munición y va a comprarla (`comprarMunicionYa`). *Ir a la tienda* manda a un acompañante a vender y a
  reponer pociones (`tiendaAcompananteYa`).
- *Mapa fijo:* mientras `Autopiloto.mapaFijado` está puesto, el autopiloto no cambia de mapa.
- «Todo automático» también enciende «Farmear cartas del álbum».
- En el Registro, las líneas con «no se pudo» o «no pude» cuentan como alertas.

**Comprobado**
- `CapturasTest` (20): capturas con datos de ejemplo, comparadas con las del diseño.
- `AppRealTest` (3): la app de verdad en Robolectric, con `ControladorUi` y el Registro, sin el servidor.
  - Sin conexión, muestra la pantalla de conectar.
  - Con una principal simulada:
    - los números, el equipo con su refino y la mochila sin lo puesto salen bien;
    - recorre pestañas, secciones, Cuentas y cada panel de «Más ajustes» sin errores.
  - Las órdenes, sin el servicio, solo contestan.
  - El límite se guarda y en el tope vuelve a «sin límite».
- `PlanDeRefinoTest` (+1): el límite y el intento a mano.
- Todas las pruebas del núcleo en verde y el APK compilando.
- Las capturas quedan en `app/build/capturas/` (`gradle :app:testDebugUnitTest`).

## La pantalla nueva no cargaba los datos (v1.202, 6-dic-2026)

Lo que mandó Angel: «No cargan los datos Pero si entran a cazar», con dos capturas de la v1.201 y el diagnóstico.
- En las capturas: HP 0/0, SP 0/0, sin EXP, peso ni zeny, «Cazando en Subsuelo de la Torre del Reloj (3)» (un mapa de antes) y
  «Todavía no veo su equipo.».
- El diagnóstico sí tenía los datos: HP 8155/9277, 12,813,302 z y el mapa treasure01.

**Qué pasaba**
- La vista se arma entera de una vez (`ControladorUi.armar`). En el equipo, cada pieza puesta se buscaba entre las ranuras de siempre
  con `RANURAS.first { … }`, que lanza si no encuentra ninguna.
- Las piezas visuales (ranuras 1024 en adelante: el Aura del Alfa, el Espíritu Olímpico…; el juego tiene 115) no son de ninguna de
  esas ranuras. Con una puesta, la vista no se armaba nunca más.
- La pantalla se quedaba con lo primero que armó al entrar, antes de que llegaran los datos del personaje. El bot sí cazaba: no depende
  de la pantalla.
- El aviso «Pantalla: no pude armar la vista (NoSuchElementException…)» sí se anotaba, pero en el Registro de esa misma vista, que
  tampoco se repintaba.

**Qué cambia**
- Las visuales ya no se buscan en las ranuras de siempre (`firstOrNull`): cada ranura sale con su pieza y las visuales no ocupan fila.
  Tampoco una pieza de una ranura que no se conoce.
- Cada parte de la vista se arma por separado (`parte`):
  - de cada personaje: lo que hace y su aviso, la munición, el SP, la clase, la EXP, el resumen, el equipo, la build, las habilidades,
    la mochila, las misiones, el pase y el bot del juego;
  - de la app: el registro, lo que hace la app, las cuentas, los perfiles y lo que juegas a mano.
  - Si una parte falla, se queda vacía (el resumen, con el peso, el zeny y el mapa) y lo demás se sigue viendo.
  - El Registro lo anota una vez por parte y tipo de error, con dónde saltó: «Pantalla: no pude mostrar el equipo de X
    (NoSuchElementException: … · ControladorUi.kt:<línea>).».
- Si la vista entera fallara, el Registro sí se repinta, con el aviso.
- La respuesta de la forja y el repintado del panel abierto corren después del armado, en el hilo principal; ya no pueden cerrar la app.
- El refresco espera como mucho 1 s, aunque el reloj del teléfono se atrase de golpe.
- El aviso del Registro a la pantalla (`avisoPendiente`) es `@Volatile`: se pone en el hilo del servicio y se suelta en el principal.
- Mapas: el catálogo se lee una sola vez. Antes se leía dos veces, y si se soltaba en medio la app podía cerrarse.

**Comprobado**
- `PantallaConVisualesTest` (3), con la app de verdad en Robolectric. La principal tiene cinco piezas de las de siempre (el arma a dos
  manos) y dos visuales puestas.
  - Con el código de la v1.201 fallan las tres. Las dos primeras, con el error de las capturas: «no pude armar la vista
    (NoSuchElementException: Collection contains no element matching the predicate.)».
  - Ahora:
    - se ven HP 8155/9277, el zeny y el 48 % de peso;
    - cada pieza está en su ranura con su refino, y ninguna visual ocupa una;
    - no hay errores de pantalla;
    - una pieza de una ranura desconocida no ocupa fila ni da error.
  - Con una mochila que falla al recorrerla:
    - la vida, el zeny y el peso se siguen viendo;
    - el error del equipo se anota una sola vez, con su archivo y línea, aunque la vista se rearme;
    - el aviso sale en el Registro de la pantalla.
- `AppRealTest` (3) y `CapturasTest` (20) siguen en verde, igual que las 725 pruebas del núcleo.

## Vender todo menos el refino y la build (v1.203, 7-dic-2026)

Lo que mandó Angel: una captura de la Mochila de Stravline con todo en «guardar» y «Hay demasiadas cosas que se guardan y solo eran
las de refinamiento y la build seleccionada».

**Qué pasaba**
- Se guardaba lo que pidiera cualquier build del juego (de otros estilos y otras clases, con sus alternativas), no la que tiene elegida
  ese personaje.
- Se guardaba todo lo de «Curación», «Usable», «Consumible» y «Munición»: hierbas, carne, manzanas, pergaminos, Analgésico, la comida
  de mascota (el juego no tiene mascotas) y todas las balas, flechas, esferas y shurikens.
- Las gemas, el Agua Bendita, las trampas del Cazador y los frascos del Alquimista se guardaban para todas las clases (la Gema
  Amarilla en la mochila de un Pistolero).
- «Cartas» y «Raros (<1 %)» venían marcadas: se guardaban todas las cartas y casi todo el equipo que cae.
- Con la progresión de equipo se guardaba todo el equipo que su clase se puede poner y las piezas con runas Raras o Legendarias.

**Qué cambia**
- Se guarda siempre:
  - lo de su build elegida (`Registro.deLaBuild`): el equipo de cada fase con sus alternativas y sus cartas, si se lo puede poner y no
    sobra (v1.200);
  - el refino: con «Refino», el Oridecon, el Elunium y sus minerales; con la progresión, lo que gasta el plan de la forja;
  - lo que usa su bot: las pociones y consumibles de su config (la app agrega ahí las que compra), la munición de su arma puesta y de
    las armas de su build, lo que gastan las habilidades de su build y de su config de ataque y de apoyo, y la comida del homúnculo
    (la línea del Alquimista);
  - las cartas que le faltan al álbum (el bot las registra), lo puesto, lo refinado o con cartas, lo de la cuenta y lo que piden sus
    misiones aceptadas, hasta entregarlo.
- Lo que gasta cada habilidad (`GASTAN`) salió de su descripción en la wiki del juego (contenido 252). En este servidor el Santuario,
  Magnus Exorcismus, el Portal y Resucitar no gastan gemas; el Pilar de Fuego gasta la Gema Azul solo desde el nivel 6.
- Con build elegida, el equipo que no es de ella se vende, aunque tenga runas Raras o Legendarias (Angel: solo la build). El que rinde
  más que lo puesto se lo pone el bot al caer, antes de ir a la tienda.
- Ya no hay topes: la comida de mascota, la Naturaleza Grandiosa y la Botella Vacía se venden enteras (el bot no forja ni prepara
  pociones; la comida del homúnculo la sigue guardando entera la línea del Alquimista).
- «Reglas de venta»: por omisión, solo «Refino». Las claves son nuevas (`_v1203`): vale ya para todos aunque antes hubieras tocado las
  casillas, y se pueden volver a marcar. La nota de la pantalla dice lo que se guarda siempre.
- Sin build elegida, el equipo, las gemas y la munición se guardan como antes; lo de «Curación» y la comida de mascota, no.
- El zeny que rinde cada mapa (`seVendeId`) cuenta lo que se vende con la build elegida de la principal.

**Comprobado**
- `VentaTest` (8), nuevo, con la app de verdad en Robolectric y el Pistolero de rifle (`justiceiro-rifle-crit`).
  - Con el código de la v1.202 fallan 6 de 8, con lo que se veía en la captura.
  - Ahora vende las hierbas, la carne, la manzana, el Analgésico, los pergaminos, el Ala de Mosca, las tres gemas, la Trampa, los
    frascos, la Arena Estelar, la comida de mascota, la Naturaleza Grandiosa, la Botella Vacía, las esferas, los shurikens, el equipo
    que su build no pide y las cartas que el álbum ya tiene.
  - Guarda el refino, las pociones de su config, sus balas, las piezas y cartas de su build y la carta que le falta al álbum. Lo puesto,
    lo refinado y lo que tiene cartas, nunca.
  - Las gemas y la munición, solo si su build las gasta: el Sacerdote guarda la Gema Azul y el Agua Bendita y vende la Amarilla; el
    Sabio guarda la Amarilla; el Cazador, la Trampa; el Ninja, los shurikens; el de granadas, sus esferas; el Alquimista, la comida
    del homúnculo. Una habilidad que el jugador puso en su config también cuenta.
  - Lo que pide una misión aceptada se guarda hasta entregarlo; lo de más se vende.
  - Sin build elegida, el equipo, las gemas y la munición como antes.
  - El zeny de los mapas cambia con la build elegida.
  - Las casillas siguen mandando, y las claves nuevas valen aunque antes las hubieras tocado.
- `AppRealTest` (3), `PantallaConVisualesTest` (3) y `CapturasTest` (20) siguen en verde. El núcleo no cambió (725 pruebas).
- El APK de depuración se arma.

## Un solo lugar para lo automático, y la app que se actualiza sola (v1.204, 7-dic-2026)

Lo que mandó Angel: «en las opciones de bot están las automatizaciones, pero mero arriba en la ranura o icono de opciones también
están ahí y se contradicen, o si desactivo una no hace nada hasta que desactive en los dos apartados»; y «una opción para cuando haya
una versión nueva de la aplicación se actualice».

**Qué pasaba**
- Los mismos controles estaban dos veces, con otros nombres: en Bot › Lo que hace la app y en la rueda › Más ajustes › «Ajustes del
  autopiloto» (el modo, «Progresión de equipo», álbum, Codex, praças, pase y cartas).
- En Bot, «Elegir mapa y pociones» era el mismo modo del autopiloto que el control de abajo: apagarlo lo dejaba en «Me pregunta».
- Fuera de «Automático», cinco cosas se frenaban sin decirlo aunque su interruptor siguiera encendido: comprar equipo, refinar y
  purificar, ponerse lo de la mochila, encajar las cartas de la build y la praça de la principal (los acompañantes sí iban). Para que
  hiciera caso había que mover el modo, que estaba en otro lado: «hasta que desactive en los dos apartados».
- El pase y el farmeo de cartas cazan, cada uno, un solo monstruo: apagando uno, el otro seguía y parecía que el interruptor no hacía
  nada.
- Para actualizar había que bajar el APK de Releases y instalarlo a mano.

**Qué cambia**
- Lo que se enciende y se apaga está en un solo lugar, Bot › Lo que hace la app (`LoQueHaceLaApp`): «Todo automático»; el modo de
  «Mapa, pociones y habilidades» (Apagado · Me pregunta · Automático) con una línea de lo que hace y su enlace («Lo que propone ›» o
  «Límites ›»); y seis interruptores: equipo, álbum, Codex, praças, pase y cartas. «¿Qué hace cada uno?» se abre con la explicación de
  cada uno.
- Cada interruptor manda solo en lo suyo, con cualquier modo, y al tocarlo se guarda y se aplica en todas las cuentas conectadas. El
  modo decide solo el mapa, las pociones y las habilidades.
  - El equipo (comprar, ponerse lo de la mochila, encajar las cartas de la build, refinar y purificar) va con su interruptor. Con el
    modo apagado y el equipo encendido, el cálculo sigue cada 3 min para las compras; con los dos apagados no calcula solo.
  - La praça de la principal va con el interruptor de las praças, como los acompañantes.
  - «El autopiloto sugiere algo» avisa solo con «Me pregunta» y lleva a Bot › «Lo que propone ›».
  - Apagar el pase con el farmeo de cartas encendido (o al revés) lo avisa: el grupo puede seguir cazando un solo monstruo por el otro.
- La rueda › Más ajustes › «Autopiloto: cómo va y límites» queda con lo que propone («Hazlo»), cómo va, la reserva de zeny, las horas
  para pagarse, la mejora mínima y «Recalcular ahora», más una franja «Ir a Bot». El panel del pase muestra sus misiones; se enciende
  en Bot.
- Cuentas › Actualizaciones (`Actualizador`): la versión instalada o la nueva, «Actualizar sola» (encendido de fábrica), la llave de
  GitHub y «Buscar ahora» o «Actualizar a v…».
  - El repositorio es privado: hace falta una llave de GitHub fine-grained de solo lectura (solo este repositorio, «Contents:
    Read-only»). Se guarda cifrada junto a la cuenta del juego y solo viaja a api.github.com. El diálogo dice cómo crearla y abre la
    página de GitHub.
  - Busca en Releases cada 3 h con el bot conectado y al abrir la app. El número sale de la etiqueta `vN`, que es el versionCode del
    APK (`VersionesPublicadas`).
  - Con «Actualizar sola», baja el APK apenas sale y revisa que sea de esta app, más nuevo y con la misma firma. Lo instala en un
    momento tranquilo: nadie en un mandado (tienda, forja, praça, encaje, cambio de clase), viajando ni en la fila de una praça, con la
    app cerrada y sin el juego abierto a mano. Sin el bot conectado, al salir de la app.
  - Desde Android 12 se instala sin preguntar (`USER_ACTION_NOT_REQUIRED`: la app se actualiza a sí misma) si tiene «Instalar apps
    desconocidas», que se da una vez (la app lleva a esa pantalla). En Android 8–11, o si el sistema lo pide igual, sale su ventana de
    confirmar; con la app cerrada, un aviso para tocar.
  - Al instalarse, Android cierra la app. Si el bot estaba conectado, `AlActualizarse` (MY_PACKAGE_REPLACED) lo vuelve a conectar como
    estaba (con la principal, o solo los acompañantes si el líder iba en el navegador) y avisa «RO Idle se actualizó a la v…».
  - Lo que falla se dice en una frase (llave vencida o sin permiso, sin espacio, cancelada, otra firma) y se reintenta en 30 min o 6 h.
  - Esta versión, la primera con el actualizador, se instala a mano; las siguientes, solas.

**Comprobado**
- `VersionesPublicadasTest` (3), nuevo: el número de la etiqueta (`v205`, `v1.205`), la más nueva con APK y mayor que la instalada, y
  que no toma borradores, pre-versiones ni releases sin APK subido. El núcleo, en verde (728 pruebas).
- El APK de depuración se arma y las pruebas de la app compilan, con dos nuevas en `AppRealTest`: `cadaInterruptorMandaSoloEnLoSuyo`
  (el modo no toca los interruptores; cada uno se apaga y se guarda con cualquier modo; «Todo automático»; el aviso del pase con las
  cartas; el panel de la rueda sin el modo ni los interruptores) y `actualizacionesSinLlave` (lo dice, no busca nada y pide la llave).
  La de la pantalla de conectar ahora pide los seis interruptores, cada uno con su explicación.
- Sin correr en esta sesión: las pruebas con Robolectric (`gradle :app:testDebugUnitTest`). Maven Central dejó de contestar a este
  entorno (429, `retry-after` de ~8 h) y faltaba bajar `nativeruntime-dist-compat`, que Robolectric necesita. Quedan para la próxima
  corrida.
- La instalación misma (Android, `PackageInstaller`, volver a conectar con MY_PACKAGE_REPLACED) solo se puede ver en el teléfono: con
  esta versión instalada a mano y la llave puesta, la siguiente que salga en Releases debería instalarse sola.

## El Mestre de los Espadachines entre otros que se llaman igual (v1.205, 10-dic-2026)

Pedido: «revisa un error al seleccionar la clase espadachín: va con otro NPC que se llama igual al que entregará la misión, pero hay
otro NPC casi enfrente y es el correcto».

**Qué pasaba**
- En izlude_in hay tres NPCs con el nombre del Mestre. La wiki del juego (`mapas.json`) los pone en 74,172 (el Mestre, según
  `classes.json`), 62,170 y 30,175. En el juego los tres se llaman «Swordman» (la app quita lo que va después del «#»).
- Al llegar, `MandadoDeClase.buscar` tomaba el primero de la lista con ese nombre. La lista sale de un `HashMap` de la sesión: el
  orden depende del número de cada NPC, así que salía siempre el mismo, y no siempre era el Mestre. La clave de viaje la deja junto al
  Mestre, y el de 62,170 queda a unas 12 casillas, a la vista: el «casi enfrente».
- Con un NPC que tiene el nombre del Mestre la app no probaba otro. Si la clase no cambiaba, la visita terminaba, y a los 10 min volvía
  con el mismo.

**Qué cambia** (`MandadoDeClase`)
- Entre los que tienen el nombre del Mestre, va con el más cercano a las coordenadas de la enciclopedia. Si esas coordenadas no son
  de ese mapa, con el más cercano a donde la dejó la clave de viaje.
- Si el que tiene su nombre está a más de 3 casillas de esas coordenadas y ella a más de 9, primero camina hasta ahí, hasta 20 s:
  puede ser otro que se llama igual y el Mestre todavía no se ve. Pasados los 20 s (una pared, otro piso), le habla igual.
- Uno con su nombre fuera de su lugar es «dudoso» (sin coordenadas: si hay otros con su nombre a la vista). Se prueba otro NPC, hasta
  4, como con los que se encuentran por pistas, si:
  - no contesta en 8 s;
  - su menú no nombra la clase;
  - le habla y la clase no cambia.

  Su «Sim» se contesta como el del Mestre, porque el Mestre del Espadachín no nombra la clase.
- Con el que está en su lugar no cambia nada: si con él la clase no cambia, la visita termina como antes y no habla con los otros.
- El Registro dice con cuál habla y dónde: «Cambio de clase: hablo con Swordman (74,172) para ser Espadachim.». Con uno dudoso, agrega
  que no está donde lo pone la enciclopedia.
- Vale para todos los Mestres. De los mapas de los Mestres, en la wiki solo izlude_in tiene varios NPCs con el nombre del Mestre (el
  Espadachim T va con el mismo Mestre). De algunos (la torre de Geffen, el de la Valquiria…) la wiki no trae la lista de NPCs.

**Comprobado**
- `CambioDeClaseTest`, 6 pruebas nuevas:
  - los tres «Swordman», con el de 62,170 primero en la lista: con el código de la v1.204 camina hacia 62,170 (falla). Ahora va al de
    74,172, le habla y confirma;
  - solo se ve el de 30,175: camina primero a 74,172 y, al ver al Mestre, le habla a él;
  - sin poder llegar al lugar, a los 20 s le habla al de 30,175 y, como no contesta, busca otro;
  - nadie en 74,172 y el Mestre unas casillas más allá: le habla y confirma;
  - nadie en 74,172 y dos «Swordman»: con el primero la clase no cambia, prueba el otro y cambia;
  - con el Mestre en su lugar y la clase sin cambiar, no habla con el de 62,170.
- El núcleo, en verde: 734 pruebas (728 + las 6 nuevas).
- El APK no se armó en esta sesión (no hay SDK de Android aquí). El cambio es interno de `MandadoDeClase` y la app no usa nada de lo
  que cambió; lo arma el CI al subir a `main`.
- **No visto en vivo.**

## El balance de las habilidades del motor de ahora, los objetos que faltaban y las pruebas de la app antes de publicar (v1.206, 10-dic-2026)

**Pedido** (Angel): «Haz todos los arreglos excepto el de donar zeny». Esta versión trae el primero, poner al día los datos del juego,
y el segundo, probar la app antes de publicar el APK.

**Qué pasaba**
- La app calculaba el daño de cada habilidad con el balance del contenido 246 del motor del juego (28-nov). El juego ya va por el
  265 (9-dic) y cambió mucho:
  - Magnus del Sacerdote: de ×3 a ×2.
  - Lâminas Destruidoras del Asesino: de ×3 a ×1,5.
  - Luz Divina del Sacerdote: de ×3 a ×1.
  - Crux Divinum del Templario: de ×2,5 a ×2.
  - Las magias del Bruxo, ×1,4; las del Arquimago, ×1,5.

  En las habilidades que usan las builds, 44 de 117 estaban mal.
- No se había actualizado porque `herramientas/wiki-oficial.py`, la que lee el balance de `motor.js`, se caía con el formato nuevo:
  sus tablas se arman con referencias (`{...zo, Mage:100}`, `Qr.High_Wizard`).
- La wiki cambió de formato: publica la % de cada nivel ya multiplicada por el factor de la clase cuando es el mismo en todas sus
  clases (Magnus: 200 % = 100 % × 2 del Sacerdote). Copiada tal cual, la app habría contado el balance dos veces.
- 68 objetos de la wiki no estaban en la app: las comidas y los libros de la Culinária, cartas, balas y un látigo. Sin el objeto,
  la app no sabe su nombre, su peso ni su precio, y nunca lo vende.
- El CI publicaba el APK sin correr las pruebas de la app (pantallas, Robolectric). Desde la v1.204 los teléfonos se actualizan
  solos desde Releases.
- Nada avisaba cuando el motor del juego cambiaba y la app no.

**Qué cambia**
- `wiki-oficial.py`:
  - lee las tablas del motor con sus referencias resueltas (`_LectorJS`);
  - con la wiki «verificada» (104 de las 112 habilidades de ataque), guarda la % base de cada nivel y aparte el factor de cada
    clase. Ese factor ya trae el balance y el ×0,85 que el juego aplica a casi todas: Disparo Duplo, Arqueiro 85 y Caçador 170;
    Chuva de Flechas del Caçador 157,25. Para las 8 sin verificar, el balance del motor, con su regla: hasta ×2, de 25 a 200 en
    pasos de 5;
  - lo que la wiki suma a la % según el blanco o tu nivel (9º dato de cada nivel):
    - Magnus: 130 % contra el elemento Muerto viviente o la raza Demonio, 50 % contra los demás;
    - Alma Espiritual: +5 % por nivel contra Muertos vivientes;
    - Esoterismo: +1 % por nivel de base;
    - Estin: +10 % por nivel contra pequeños, 1 % contra los demás;
  - el acierto extra de cada nivel (Magnum Break: +10 % por nivel, que la app no tenía) y los golpes de verdad (Golpe de Boliche, 2);
  - agrega todos los objetos de la wiki que faltan (antes, solo los que sueltan los monstruos): 75 nuevos, 2.103 en total;
  - lee la carpeta `wiki/` de la copia del cliente tal cual, con los `.gz`. `pesos-del-motor.py` también.
- `juego.json`: con eso, con `datos-del-motor.py` (motor contenido 265, rev b4ecede80c) y con `pesos-del-motor.py` (0 pesos
  distintos).
- Núcleo:
  - `HabilidadOfensiva.ajustes` pasa a decimales;
  - `ajuste(clase)` toma el factor tal cual;
  - `SumasDeRazon` y `factorContra(monstruo, nivel)`: `EstrategiaDeHabilidades.danoPorUso` multiplica con eso la % de cada golpe,
    tanto en la física como en la mágica.
- CI:
  - `build-apk.yml` corre `gradle :app:testDebugUnitTest` antes de compilar y publicar. Si falla, no hay APK y sube el informe
    como artefacto;
  - workflow nuevo «Pruebas»: núcleo y app en cada push a una rama `claude/**`, sin publicar nada;
  - la copia del cliente (cada 6 h) corre `herramientas/aviso-del-motor.py`. Si el motor del juego es otro que el de `juego.json`,
    abre un issue con los pasos para ponerla al día, o lo actualiza. Cuando la app lo alcanza, lo cierra.
- `CLAUDE.md`: los tres comandos para poner los datos al día con la copia y cómo probar la app desde una sesión.

**Comprobado**
- Con el `juego.json` de antes, el factor de cada clase por la % da lo mismo que el motor, salvo donde el motor cambió de verdad: 115
  pares de habilidad y clase, todos explicados por el balance nuevo.
- La herramienta da el mismo `juego.json` con los JSON sueltos que con la carpeta `wiki/` de la copia, comprimida.
- `aviso-del-motor.py` en seco: con el `juego.json` nuevo, «al día»; con el de la v1.205, «atrasada» (246 contra 265).
- Núcleo: 739 pruebas.
  - 5 actualizadas a los números del motor 265: Crux Divinum, Lâminas, Lanzas de Fuego del Bruxo, Luz Divina y Disparo Duplo.
  - 5 nuevas en `BalanceV206Test`:
    - el factor de la clase no se cuenta dos veces;
    - decimales, Golpe de Boliche y acierto de Magnum Break;
    - Magnus contra Zombi, Deviruchi y Poring, también en el daño;
    - Alma Espiritual, Esoterismo y Estin;
    - los objetos nuevos con su peso y su precio.
- App: las 36 pruebas corrieron por primera vez desde la v1.203, en el workflow «Pruebas» (aquí no hay SDK de Android). Falló una,
  de la v1.204: `cadaInterruptorMandaSoloEnLoSuyo`. «Me pregunta» guardado volvía como «Automático» al cargar las preferencias:
  la marca `ap_v37` (de cuando el automático pasó a ser lo normal) solo se ponía al cargar, y sin ella la carga pisaba el modo
  guardado. Ahora `guardarAutopiloto` también la pone. En el teléfono casi no pasaba (la app carga antes de guardar), pero era
  posible con las preferencias recién borradas.
- **No visto en vivo.**

## El armazém de la Kafra en lote: el refino que sobra y lo que se guarda sin usarse (v1.207, 10-dic-2026)

**Pedido** (Angel): «Haz todos los arreglos excepto el de donar zeny». Este es el tercero: «los materiales de refino y las cartas
pueden ir al almacén en vez de cargarlos o venderlos».

**Qué pasaba**
- Lo que se guarda y no se vende se quedaba en la mochila para siempre. El Oridecon, el Elunium y sus minerales brutos pesan 20 cada
  uno: 50 minerales son media mochila de un personaje sin fuerza. Stravline cazaba al 65 % de peso con el 1 % vendible y SarenixX al
  62 % con el 0 % (Fase 1.5). Ir a la tienda no la vaciaba: «Mochila al 70 %, pero lo que se puede vender pesa solo el 2 %: no voy a
  la tienda por eso».
- La Fase 5.1 quería usar el guardado del bot del servidor, pero el cliente lo borra de la config y no trae cómo configurarlo.
- El cliente de ahora (2.0.0-20261209) trae el armazém en lote: en la ventana del armazém, «Selecionar vários» guarda o retira hasta
  20 objetos con un solo pedido (paquete propio RAGIDLE_ARMAZEM_LOTE, 4132 / 4133, JSON v1).
- La tabla de tamaños de los paquetes llegaba hasta el 4127 (cliente del 25-nov). Un paquete propio que no está en la tabla el
  `Fragmentador` lo salta como «extensión» sin leerlo: la respuesta del armazém (4133) nunca habría llegado a la visita. Tampoco las
  del medidor (4159) ni de la despensa (4157). `generar-tamanos.py` ya no encontraba la tabla en el cliente: el arreglo pasó a llamarse
  `M`.

**Qué cambia**
- Núcleo, `Armazem.kt` (nuevo):
  - `Armazem`: lo que hay adentro, con las listas que manda el servidor al abrirlo (las mismas de la mochila con invType 2), su
    conteo (ZC_NOTIFY_STOREITEM_COUNTINFO) y lo que entra o sale con él abierto (ZC_ADD_ITEM_TO_STORE4, ZC_DELETE_ITEM_FROM_STORE).
    Antes, una lista del armazém no entraba a la mochila (`Leer.mochila` ya las descartaba), pero tampoco se guardaba en ningún lado.
  - `LoteDelArmazem`: el pedido como la ventana del juego. Primero pide los motivos de lo que no puede entrar o salir (lo de la
    cuenta, lo atado al personaje); después `guardar` (índices de la mochila) y `retirar` (índices del armazém), en pedazos del tope
    que diga el servidor (20 si no dice). «Ocupado»: repite el mismo pedazo a los 400 ms, hasta 5 veces. Cada envío lleva su número
    de pedido y una respuesta con otro número no cuenta.
  - `MandadoDeArmazem`, la visita: pausa el bot, «Viajar» a Prontera (gratis, deja junto a la Kafra), camina a la Kafra de la plaza
    (160,192: el NPC con «Kafra» en el nombre a 6 casillas o menos; si ninguno, el único a 1 casilla), elige «Usar o Armazém» (la
    única opción con «armazém» sin «família»; con varias, la que dice «usar»; si no la reconoce, no elige nada y se va), guarda, retira,
    cierra el armazém y el diálogo y vuelve a cazar a su mapa (con su canal). Un pedido sin respuesta en 10 s no se repite (pudo
    hacerse): cierra y lo deja para la próxima. Cada paso tiene su tiempo; el Registro dice qué guardó, qué retiró y qué no pudo
    («Armazém: listo (guardé 3; retiré 1; no pudieron: Jellopy: Travado)»).
  - `RefinoDelArmazem`: en la mochila quedan 10 de cada material que usa la forja (el del siguiente paso de lo puesto y de lo que
    prepara) y 10 de su mineral bruto, para Dietrich. Lo que pasa de 10 va al armazém, y lo que la forja no usa va entero. El material
    de la cuenta cuenta en los 10 (la forja lo gasta primero). Al volver, si a la forja le falta, retira hasta 10: primero el puro y el
    bruto solo si con el puro no llega, sin pasar del 70 % del peso.
  - `Sesion`: lleva el armazém aparte de la mochila, le pasa a la visita el menú y el diálogo de la Kafra y los paquetes del armazém,
    y no lo cuenta como botín. Nuevos: `porQueNoVaAlArmazem`, `iniciarArmazem`, `tomarResultadoDelArmazem`. Con la visita en curso,
    su ocupación es «en el armazém de la Kafra».
- `tamanos-20211103.txt`: regenerada del cliente de ahora, 1.721 paquetes. Los 1.709 de antes, iguales; nuevos: 4001, 4002, 4128 a
  4133 y 4156 a 4159 (todos variables). `generar-tamanos.py` lee el nombre del arreglo de la función en vez de suponerlo.
- App:
  - `Registro.paraElArmazem`: cuánto de cada pila va al armazém. El refino que sobra (arriba) y lo que se guarda solo por tus
    «Reglas de venta» (cartas que el álbum ya tiene, lo raro, lo valioso, lo de misiones no aceptadas, el equipo sin build) o porque
    el NPC no lo compra, menos lo que piden las misiones aceptadas. Nunca lo que se vende, lo puesto, lo refinado o con cartas, lo de
    la cuenta, las monedas de la praça ni lo que usa o necesita el personaje: lo de su build, lo que usa su bot, la munición, la
    comida del homúnculo y las cartas que le faltan al álbum (el álbum las registra desde la mochila). Para eso `sePuedeVender` mira
    también sin las reglas y sin el precio del NPC (por omisión, igual que antes).
  - `ServicioCaza.revisarArmazem`, cada minuto, por personaje (la principal y los acompañantes, como la forja). Va si:
    - la mochila está al 60 % o más y lo que se puede guardar pesa el 10 % o más. Antes que la tienda (al 70 %): si no, la tienda
      ganaba siempre y lo guardado se quedaba;
    - o, con la progresión de equipo, a su forja le falta un material que el armazém tenía en la última visita y, después de guardar,
      cabe al menos un intento (2 del material) sin pasar del 70 %.

    Solo desde un mapa de caza, con su bot encendido, sin pausa, sin otro mandado, sin necesitar la tienda, con 1.000 z o más (la
    tarifa de la Kafra) y nunca en el grupo de otro líder. Como mucho cada 30 min por personaje; tras 3 visitas seguidas sin abrirlo,
    cada 24 h (una conexión cortada no cuenta). Lo que vio adentro queda guardado para la próxima.
  - La forja anota lo que usa y lo que le falta a cada personaje en cada revisión.
  - Bot › Lo que hace la app: interruptor nuevo «Guardar en el armazém de la Kafra», encendido de entrada, con su «¿Qué hace?».
    «Todo automático» lo enciende y lo apaga con los demás.
  - El aviso de la tienda («no voy a la tienda por eso») dice que lo que no usa lo lleva al armazém.

**Comprobado**
- `ArmazemTest`, 10 pruebas nuevas:
  - la respuesta del lote llega como paquete y no se salta como extensión (con la tabla de antes, falla);
  - la opción del armazém de la cuenta y nunca la de la familia;
  - el pedido en lote byte a byte, como la ventana del juego;
  - la visita entera con una Kafra falsa junto a Hollgrehenn: pedazos de 2 (el tope que dijo el servidor), sin lo que no entra,
    retira y vuelve a cazar;
  - «ocupado» repite el mismo pedazo y uno sin respuesta no se repite;
  - sin la opción del armazém o sin nada que guardar no abre ni guarda;
  - la sesión con un servidor falso: las listas del armazém no entran a la mochila, lo que entra y sale con él abierto, y el cierre;
  - la forja usa el material del siguiente paso de lo puesto (ni en el tope, ni con su límite, ni sin ponérsela);
  - quedan 10 de lo que usa la forja, en las primeras pilas y contando el de la cuenta; lo demás va entero;
  - retira primero el puro, el bruto si no llega y sin pasar del peso.
- `ProtocoloTest`: la tabla trae 1.721 paquetes, con 4133, 4157 y 4159.
- El núcleo, en verde: 749 pruebas (739 + las 10 nuevas).
- La app (`AppRealTest`): siete interruptores, el del armazém encendido de entrada, se apaga solo y «Todo» apagado lo apaga. Todas
  las de la app pasan en el workflow «Pruebas» (aquí no hay SDK de Android).
- **No visto en vivo.** Del juego vienen el menú de la Kafra, los paquetes del armazém y el lote; la tarifa de la Kafra no se sabe.

## El medidor del grupo del juego en la app, y el armazém en el panel (v1.208, 10-dic-2026)

**Pedido** (Angel): «Haz todos los arreglos excepto el de donar zeny». Este es el cuarto: el medidor de daño del juego.

**Qué pasaba**
- La app calcula cuánto mata y cuánto daño hace cada personaje con su motor, pero nunca lo comparaba con lo que pasa de verdad:
  solo veía variaciones de HP y SP y los abates de su bot, sin saber de quién era cada golpe.
- El juego trae la ventana «Medidor do grupo» (RAGIDLE_MEDIDOR, 4158 / 4159): por personaje del grupo en el mismo mapa, el daño que
  de verdad le quitó a los monstruos (sin el exceso del golpe final), el daño mágico, el recibido (ya con las reducciones), la cura que
  de verdad entró por habilidad (la poción bebida no cuenta), los abates y las muertes. Lo del homúnculo, el mercenario, el halcón, las
  trampas y las invocaciones del Alquimista cuenta para su dueño. La sesión empieza cuando el grupo caza y termina tras 5 min sin
  luchar (así lo explica la wiki del juego, «O Medidor do Grupo»).
- Lo que la v1.207 guarda en el armazém no se veía en ningún lado, solo en el Registro.
- En CI, las 36 pruebas de la app de la v1.207 fallaron una vez sin que fuera el código: Robolectric no pudo bajar su Android de
  Maven Central (se baja en cada corrida, unos 150 MB). En «Compilar APK» eso deja a los teléfonos sin la versión nueva.

**Qué cambia**
- Núcleo, `Medidor.kt` (nuevo):
  - `Medidor.leer`: el retrato binario como `lerRetrato` del cliente (versión 1; entero o parcial; terminada; números de 7 bits por
    byte: sesión, duración, líneas y, por línea, el personaje, desde cuándo cuenta y sus 6 valores). `Medidor.pedir("abrir")`.
  - `EstadoDelMedidor`: como `aplicarRetrato` del cliente. El entero reemplaza todo (la sesión anterior queda guardada); el parcial
    solo cambia los valores de su misma sesión y conserva desde cuándo cuenta cada uno. La duración sigue corriendo hasta 5 min sin
    noticias. `texto`: «12.000 de daño (100/s, 25 % mágico) · recibió 600 · 9 abates (270/h) · 1 muerte · 2 min»; el daño por
    segundo cuenta desde que empezó a contar, como el DPS del juego.
  - `Sesion`: pide el medidor («abrir») con la conexión ya estable (1 min); otra vez al cambiar de mapa (como la ventana del
    cliente, que lo pide de nuevo al cargar cada mapa), en otro servidor de mapa y si en 10 min no llegó nada; lo olvida al
    cortarse la conexión. `miMedida()`: su línea, por su `personagemId` en el grupo (`MiembroDeGrupo.personajeId`, nuevo), o por su
    id si va solo.
- App:
  - El panel de cada personaje (Progresión) suma «Medidor del juego» con su línea de la sesión de caza y «Armazém»: la última visita
    («hace 12 min: listo (guardó 5)», o «en curso») y lo que vio adentro («120 Elunium, 40 Mineral de Elunium y 6 más»).
  - «en curso» solo los primeros 15 min de una visita: si la app se reinició en medio, la visita se perdió y dice «sin resultado».
  - El diagnóstico suma «Medidor del juego · nombre: …» y «Armazém · nombre: …» de cada conectado.
  - Nada de lo que decide la app cambia con el medidor: por ahora es para ver (y comparar en el diagnóstico) cuánto rinde de verdad.
- CI («Pruebas» y «Compilar APK»): el Android de Robolectric queda guardado entre corridas (`actions/cache`, `~/.m2/repository/org/robolectric`)
  y, si igual no se pudo bajar (las pruebas fallan en `MavenArtifactFetcher`), se prueban otra vez a los 30 s. Si falla una prueba de
  verdad, falla como antes.

**Comprobado**
- `MedidorTest`, 4 pruebas nuevas:
  - el retrato binario armado a mano (números de varios bytes) se lee como el cliente; otra versión, otro tipo o cortado no;
  - el pedido como la ventana del juego;
  - la sesión de caza: el parcial conserva desde cuándo cuenta, el de otra sesión no toca nada, la duración se para a los 5 min, el
    texto y la sesión anterior guardada;
  - la sesión con un servidor falso: no lo pide antes del minuto estable, lo pide una vez, reconoce su línea sola y en grupo (por su
    `personagemId`), lo vuelve a pedir tras 10 min sin noticias, enseguida al cambiar de mapa y, en otro servidor de mapa, cuando la
    conexión vuelve a estar estable.
- El núcleo, en verde: 753 pruebas (749 + las 4 nuevas).
- La app (panel, diagnóstico) y el CI nuevo, en «Pruebas».
- **No visto en vivo.** Que el servidor mande el medidor también a quien caza solo, sin grupo, sale del cliente (la ventana se abre
  igual), no de una prueba con el servidor de verdad.

## Comer y cocinar con la Culinária del juego (v1.209, 10-dic-2026)

**Pedido** (Angel): «Haz todos los arreglos excepto el de donar zeny». Este es el quinto y último: la Culinária.

**Qué pasaba**
- El juego tiene la Culinária (wiki «Culinária»): comidas que suben un atributo (+1 a +10, el nivel de su libro) por 20 minutos y
  curan el 5 % del HP. Se cocinan usando un kit (se gasta al abrir la lista de recetas, aunque se cancele), con el libro de la receta
  (no se gasta) y todos sus ingredientes en la mochila (se gastan, salga o no). La chance la dan el kit (Portátil, Caseiro,
  Profissional, Real; con el Fantástico siempre sale), el nivel de base, la DES y la SOR, menos el nivel del libro y los tipos de
  ingrediente. Los primeros kits y los libros 1 a 5 los da la quest del chef Charles Orleans (cocina del castillo de Prontera, nivel
  de base 50, no Aprendiz).
- La app no comía ni cocinaba. Peor: desde la v1.206 conoce las comidas, los kits y los libros (vienen en los datos del juego) y las
  reglas de venta se los vendían al NPC.

**Qué cambia**
- `herramientas/wiki-oficial.py` saca de la wiki las 60 recetas (de cada comida, su libro y sus ingredientes: `fontes.forja` con
  `sistema` «culinaria») a `juego.json`, clave `culinaria`. Lo demás de `juego.json` no cambia.
- Núcleo, `Culinaria.kt` (nuevo):
  - las 60 comidas (atributo y cuánto suma), los 5 kits, los 10 libros, el icono de estado de cada comida (FOOD_STR 241 … FOOD_LUK
    246, de la tabla del cliente) y la chance de la wiki (los dos sorteos en su punto medio, sin práctica). El Portátil y el Caseiro
    no vienen en la lista de objetos de la wiki: su nombre sale del motor del juego;
  - qué atributos usa: los de la última fase de su build que llegan a la mitad del más alto (un Bruxo de Júpiter: INT y DES; uno de
    AoE, con VIT 53, también VIT; un Caçador de DES: AGI y DES; un Sacerdote de apoyo: INT y VIT); sin build, todos;
  - qué come: de los libros 1 a 6 (hasta 10.000 z al NPC) y de los atributos que usa, la que más suma de las que no tiene puestas.
    Las de 20.000 z o más no las come: valen más vendidas;
  - qué cocina: solo con kit, libro y todos los ingredientes ya en la mochila, de una comida que come y de la que lleva menos de 2,
    con el kit más barato que dé 40 % o más (el Fantástico, el último). De lo que usa su bot (la Poção Vermelha también es
    ingrediente), solo si después le quedan 10;
  - la lista de la cocina (ZC_MAKINGITEM_LIST, 0x025a) y la elección (CZ_REQ_MAKINGITEM, 0x025b; −1 cancela), como el cliente.
- `Sesion`, en el tic de caza (con el bot encendido, la conexión estable, sin mandados ni viajes; una cosa cada 3 s):
  - come lo que le falta y espera su icono; si en 15 s no aparece, esa comida no la prueba en 30 min;
  - cocina como mucho cada 30 s: usa el kit, elige la receta de la lista y mira la mochila. Si aparece la comida, salió; si en 5 s se
    fueron los ingredientes, se quemó; si no, el servidor no la hizo (10 min sin cocinar). Si la lista no trae la receta, la cancela
    y no cocina en 1 h; si la lista no llega en 10 s, 10 min; tras 3 quemadas seguidas, 1 h. Lo cocinado no cuenta como botín;
  - al cortarse la conexión, la cocina en curso se da por perdida.
- App:
  - Bot › Lo que hace la app: interruptor nuevo «Comer y cocinar (Culinária)», encendido de entrada (y con «Todo automático»). Cada
    30 s le dice a la sesión de cada personaje qué atributos come (los de su build), las recetas y lo que usa su bot; apagado, no
    come ni cocina.
  - Reglas de venta (y el armazém, que mira lo mismo): con la Culinária encendida no se venden ni van a la Kafra los kits, los
    libros, las comidas que come ni los ingredientes de lo que tiene completo para cocinar (con la misma reserva de lo que usa su bot
    que la sesión). Las de 20.000 z o más y las de atributos que no usa se venden como siempre. Apagada, todo vuelve a las reglas de
    antes.
  - El panel de cada personaje suma «Culinária» («comió 3 · cocinó 1 de 2 · la última: Pernas de Gafanhoto Fritas, salió») y el
    diagnóstico, «Culinária · nombre: …».
- No hace la quest de Charles Orleans ni junta ingredientes: cocina con lo que ya lleva.

**Comprobado**
- `CulinariaTest`, 11 pruebas nuevas: las comidas, los kits y las 60 recetas; la chance como la tabla de la wiki; los atributos de
  cada build; qué come y qué cocina (el kit más barato que da la chance, la reserva de lo que usa su bot); lo que guarda de la
  venta (con la reserva de las Poções Vermelhas); la lista y la elección como el cliente; la sesión con un servidor falso: come lo que le falta y espera su efecto, cocina con
  lo que lleva y anota si salió; no insiste si se quema, si la receta no está en la lista (la cancela) o si la comida no pone su
  efecto; sin la Culinária o con el bot apagado no hace nada.
- `VentaTest` (app), 1 prueba nueva: lo que guarda y lo que vende, con la Culinária encendida y apagada, sin build y con la de un
  Bruxo de Júpiter. La primera vez falló en «Pruebas» porque esperaba que el Bruxo de AoE comiera solo INT y DES: la app usa su
  build calculada con el motor del juego, cuya última fase sube VIT a 53 (más de la mitad de INT 99), y también come VIT. `AppRealTest`: ocho interruptores; el de la Culinária se apaga, se guarda y «Todo automático» lo apaga.
- El núcleo, en verde: 764 pruebas (753 + las 11 nuevas).
- La app, en «Pruebas».
- **No visto en vivo.** Que el servidor del juego mande el icono de la comida (241 a 246) y la lista de la cocina como rAthena, y
  que un kit abra esa lista con la receta.

## Por qué una cuenta no entraba nunca al grupo, y el motor del juego de ahora (v1.210, 11-dic-2026)

**Pedido** (Angel): «Ya la instalé, revisa por qué Stravline no entra al grupo».

**Qué pasaba**
- En el diagnóstico, Stravline cazaba en el mapa del grupo con todos sus abates propios y ninguno compartido: el grupo del juego era
  de 3 (+40 %) en vez de 4 (+50 %). Ese diagnóstico era de la v1.203 y se cortó antes de las líneas del grupo, así que no dice cuál de
  estas fue; todas estaban en el código:
  - El juego le contesta a quien invita (ZC_PARTY_JOIN_REQ_ACK, 0x02c5, y el clásico 0x00fd) con un número: 0 ya está en otro grupo
    o tiene otra invitación esperando respuesta, 1 no aceptó, 2 entró, 3 grupo lleno, 4 misma cuenta, 5 tiene apagadas las
    invitaciones, 7 no está en línea, 8 y 9 el mapa no deja. La app no lo leía: si la invitación rebotaba, el líder seguía invitando
    cada 45 s y nadie sabía por qué.
  - La ventana Grupo del juego tiene «Convites: Receber convites / Não receber» (en su estado, `eu.aceitaConvites`). Apagado, nadie
    puede invitar a ese personaje por nombre. La app nunca lo miraba.
  - Una invitación que se pierde en un cambio de mapa queda esperando respuesta en el juego, que rebota las nuevas con el 0.
  - Un viaje que el juego rechazaba (canal lleno, teletransporte al líder que no se pudo) dejaba a la cuenta «viajando» para el líder
    (solo se limpiaba al entrar a un mapa), y el líder no la invitaba más.
  - El nombre escrito en una ranura, con otras mayúsculas o el espacio que deja el teclado, contaba aparte del que da el juego: el
    líder podía invitar al mal escrito, el juego contestaba que no está en línea y eso dejaba 10 min sin invitar al bueno.

**Qué cambia**
- El líder lee la respuesta a cada invitación y la dice en palabras («Grupo: el juego contesta a la invitación: Stravline tiene
  apagadas las invitaciones de grupo del juego («Não receber»). Su sesión las enciende y la vuelvo a invitar.»), una vez por cambio
  y cada 5 min si sigue igual. Con el 7 no la invita en 10 min, como con el aviso en texto. La respuesta queda anotada para el
  invitado (todas las cuentas viven en la app).
- El invitado, fuera de todo grupo y si no es el líder elegido:
  - con las invitaciones apagadas (lo dice su estado del grupo, el paquete del juego al entrar, ZC_PARTY_CONFIG 0x02c9, o el 5 que
    recibió el líder), las enciende con la misma preferencia que la ventana del juego (`preferencias`, `convites: true`), como mucho
    cada 2 min mientras sigan apagadas. La app igual acepta solo las invitaciones de tu líder y rechaza las de los demás;
  - con el 0 (tiene una invitación colgada), la contesta (CZ_PARTY_JOIN_REQ_ACK): si se sabe el número del grupo de tu líder (de una
    invitación suya que aceptó otro de los tuyos), la acepta; si no, la contesta para soltarla. Como mucho una vez por minuto. Si está
    en otro grupo, sale de él como antes.
- Cazando y sin viaje pendiente, la cuenta queda lista para la invitación aunque el último viaje no haya llegado a ningún mapa; el
  líder la invita 3 s después.
- Cada nombre cuenta una vez, sin espacios de más ni distinguir mayúsculas, y manda el que dio el juego (`ConfigDeGrupo.unirNombres`):
  el líder invita con ese.
- Diagnóstico: bajo la línea del grupo, una por cada uno de los tuyos que falta, con lo último que se sabe: «Grupo · falta Stravline:
  el juego contestó a la invitación: … (hace 20 s)», «viajando o cambiando de mapa», «el juego dijo que no está en línea», «la juegas
  a mano», «caza aparte por el nivel», «invitada hace 30 s, sin respuesta del juego» o «todavía sin invitar». Lo dice el líder
  elegido, sea la principal o un acompañante.
- El motor del juego de ahora (contenido 267, rev 8746de6231), con las tres herramientas de siempre: Ataque Total del Pistolero pasa
  de 110 % a 200 %; del Ninja, Pétalos Llameantes de 200 % a 265 % y Escudo de Llamas, Dragón Explosivo, Grande Floco de Nieve y
  Descarga Elétrica de 100 % a 150 %. Lo demás de `juego.json` no cambia.

**Comprobado**
- `InvitacionesDeGrupoTest`, 9 pruebas nuevas: las respuestas del juego (el paquete nuevo y el clásico) y la preferencia en el
  estado; el invitado que enciende sus invitaciones (por su estado, por el paquete del juego o por la respuesta que recibió el líder),
  cada 2 min como mucho, y el líder que no las toca; la invitación colgada, contestada (aceptada con el número del grupo del líder);
  el líder que vuelve a invitar a la que quedó «viajando»; los nombres repetidos; por qué falta cada uno; y con un servidor falso, la
  sesión del miembro que manda la preferencia y la del líder que lee las respuestas, las dice una vez y no invita en 10 min con el 7.
- `BalanceV206Test`: el contenido del motor pasa a 267 y una prueba nueva fija los números que cambiaron (Ataque Total ×2,0 del
  Pistolero; Pétalos Llameantes ×2,65 y las otras cuatro ×1,5 del Ninja). Era la única que falló con el motor nuevo.
- El núcleo, en verde: 774 pruebas (764 + las 9 del grupo + 1 del motor).
- La app, en «Pruebas».
- **No visto en vivo.** Que el servidor conteste la invitación por nombre (`convidar`) con ese paquete y que la preferencia
  `convites` encienda las invitaciones; que contestar la invitación colgada con el número del grupo la acepte.

## Recoger lo que el juego deja esperando, y los arreglos de una revisión a fondo (v1.211, 11-dic-2026)

**Pedido** (Angel): «Listo, quiero que sigas buscando a fondo posibles errores o mejoras».

### Lo que el juego deja esperando

**Qué pasaba**: el juego guarda premios hasta que alguien los recoge en su ventana, y la app no los recogía:
- el correo: los cupones que la app canjea en todas las cuentas («os itens e o zeny chegam pelo correio»), el kit de bienvenida,
  los dos minerales de la Kafra al cambiar de clase, lo que no cupo en la mochila y el zeny que devuelven el Cofre, la Sala de MVP o
  la Torre;
- la Presença de los meses con evento («basta recolher», un premio por día);
- los premios liberados del pase de batalla («fica esperando você resgatar na janela»), si el piloto del pase estaba apagado;
- las misiones del día y de la semana y los baúles de los eventos con fecha (pagan monedas del evento solo con «Resgatar»).

**Qué cambia**: cada personaje los recoge solo, con la conexión estable y escalonado para no mezclarse con lo que llega al entrar.
- **Correo.** Se recoge con el sobre de la barra (ZC_RODEX_ICON 0x09e7), 5 s después de que llega, a partir de 1 min de conexión
  estable. Lo hace «Coletar todos» (RAGIDLE_CORREIO_ACAO 4054); la respuesta (4055) dice cuántas cartas, cuánto zeny y qué quedó y
  por qué. Va como mucho cada 2 min, y a la hora si quedó algo. Con el 70 % de peso o más no retira nada, porque ahí el juego deja de
  regenerar: espera a que baje.
- **Presença.** Se pide el estado (4063 {acao: pedir}) al minuto y medio y cada 3 h, y se recoge si toca ({acao: recolher}). Dice lo
  que dio y si fue a la mochila o al correo.
- **Pase de batalla.** Con el piloto del pase apagado se pide el estado cada 30 min, desde los 3 min de cazar. Con premios
  liberados, «Coletar todos» (4026 {acao: resgatar-todos}), no más de una vez cada 10 min; si el juego no puede, espera 1 h.
- **Eventos.** El estado (RAGIDLE_EVENTO 4096/4097) se pide a los 2 min y cada 30 min. De un evento «ativo» se recogen las misiones
  cumplidas y los baúles listos: hasta 4 pedidos por vez, y nunca el mismo dos veces en 2 min.
- Diagnóstico: «Recogidas · <personaje>: …» con lo último de cada cosa. La pantalla del pase y «Lo que hace la app» dicen que la app
  recoge sola los premios. «Pausar todo» nombra a quien sí pausó.

### Arreglos de la revisión

**El juego y los mandados (núcleo)**
- **Menús que la app no contesta.** Los de la Kafra, el Mestre y Dietrich se cancelan como el cliente (CZ_CHOOSE_MENU con 255).
  Antes los cerraba con CZ_CLOSE_DIALOG, y con un menú abierto el servidor (rAthena) lo toma como la última opción.
- **El refino.**
  - La pieza puesta en cualquier lugar cuenta como puesta.
  - Si no encuentra la pieza en la mochila y no la mandó quitar, vuelve a cazar sin tocar nada.
  - La espera tras restaurar tiene plazo: 2 min sin la pieza, 10 como mucho. Antes podía quedar parado para siempre.
- **El armazém.**
  - La copia de lo guardado no se borra con cada cuenta de casillas (0x00f2): solo se rehace al abrirlo de nuevo.
  - Lo que el servidor no deja guardar (sus motivos y sus rechazos) queda anotado 24 h y no cuenta para volver. Antes, con la
    mochila pesada de algo que no entra, iba cada 30 min a no guardar nada.
  - Una visita que abrió y no guardó ni retiró nada cuenta como fallida (con 3, espera 24 h).
- **Viajar a mano** en medio del armazém o de la visita al Mestre no se hace; lo dice y, al terminar, vuelve a cazar solo.
- **La visita al Mestre**, en el camino, solo toma el diálogo de un NPC que puede ser él (en su mapa o con su nombre). Antes
  contestaba con la regla de la clase el diálogo de cualquiera y la visita contaba como fallida.
- **El aspecto del personaje** (0x01d7 tipo 0) cuenta como cambio de clase solo si es otra clase de verdad. Montado en el Peco (13,
  21, 4014, 4022) o con un traje del juego, antes ponía el nivel de clase en 1.
- **Invitaciones de grupo.** Lo que dice el estado del grupo manda sobre un «no recibe» viejo.
- **Culinária.**
  - Con el nivel, la DES y la SOR de quien cocina, solo se guardan los ingredientes de lo que cocinaría (algún kit suyo da el 40 %).
    Con el Kit Portátil de la quest casi nunca llega, y antes sus ingredientes se guardaban para siempre: ni se vendían ni iban al
    armazém.
  - Un intento sin resultado (no llegó la lista, no traía la receta, el servidor no la hizo) gasta el kit igual. Ahora cada uno
    seguido espera el triple (10 min, 30, 90… o 1 h, 3, 9; hasta 24 h); antes siempre 10 min o 1 h.

**El servicio y el teléfono (app)**
- **Reinicio en segundo plano.** Si Android reinicia el servicio y (desde Android 12, sin la batería «Sin restricciones») no lo deja
  ponerse en primer plano, avisa «RO Idle se detuvo… toca «Conectar»» en vez de cerrarse con error.
- **El servicio es siempre STICKY.** Con REDELIVER_INTENT («líder en navegador»), Android esperaba el doble del tiempo que llevaba
  andando para reiniciarlo: tras 3 h, 6 h sin cazar. Al reiniciarse sin la orden, el «líder en navegador» sale de lo guardado, para
  no entrar con la principal y sacarte del navegador.
- **Lo que queda de un servicio anterior** no pisa el estado del nuevo. Detenido mientras leía la config del juego, ya no conecta.
- **El reloj de cada segundo** y las demás tareas programadas atrapan cualquier error. Un Error, no una Exception, los paraba para
  siempre: sin el tic, ni reconexión ni nada.
- **El historial de combate** (unos 300 KB) se guarda como mucho cada 5 min y al detenerse; antes, entero cada 15–60 s.
- **El actualizador.**
  - El APK que no sirve para instalarlo encima (otra firma, otra app, no más nuevo) no se vuelve a bajar. Antes se bajaba cada
    30 min para siempre.
  - Los reintentos esperan el doble cada vez (30 min, 1 h, 2 h, 3 h).
  - No se instala al girar el teléfono ni con el motor abierto: eso no es salir de la app.
  - Desconectar borra la marca de volver a conectar tras instalar.
- **Credenciales.** Un fallo pasajero del almacén de llaves se vuelve a probar al minuto. Antes quedaba sin cifrar todo el proceso y
  la app decía que faltaba la cuenta. Lo guardado sin cifrar pasa a lo cifrado si allí no hay cuenta.
- **Las casillas de un mapa** que no bajaron se vuelven a probar (10 min, 20, 40… hasta 2 h; un 404, nunca). Antes ese mapa quedaba
  a ciegas hasta reiniciar la app.

**Lo que no cambia (para saberlo)**
- `versionCode` es el número de la corrida de «Compilar APK»: si alguna vez se recrea el workflow, el número vuelve a empezar y los
  teléfonos no se actualizan (Android no instala un código más bajo).
- Las compilaciones de prueba se firman con una llave cuyas claves están en el repositorio.
- La posición de la Kafra de Prontera (160, 192) no está comprobada en vivo; si la visita no la encuentra, cuenta como fallida.
- Con `targetSdk` 35 o más, Android corta a las 6 h los servicios «dataSync» como este: si se sube, cambiar el tipo antes.

**Comprobado**
- `RecogidasTest` (12 pruebas): el correo, la Presença, los eventos y el pase, con un servidor falso; que todo espera la conexión
  estable, escalonado, y que con el 70 % de peso el correo espera.
- Arreglos: `MandadoDeRefinoTest` (+4), `MandadoDePurificacionTest` (+2), `CambioDeClaseTest` (+1, la visita no toma el diálogo de
  otro NPC en el camino), `RondaV168Test` (+1, el Peco y el traje), `CulinariaTest` (+2), `RevisionV211Test` (+1, sin viajar a mano en
  medio de la visita); `ArmazemTest`, `InvitacionesDeGrupoTest` y las que esperaban cerrar el diálogo, al día. En la app,
  `VentaTest`: con quien cocina, el Portátil no guarda los ingredientes.
- El núcleo, en verde: 797 pruebas.
- La app, en «Pruebas».
- **No visto en vivo.**
  - Las respuestas del juego a «Coletar todos» del correo y del pase, a la Presença y a los eventos (salen del cliente).
  - Que el 255 cancele los menús en este servidor como en el cliente.
  - El reinicio del servicio en un Android 12+ sin la batería «Sin restricciones».

## Segunda revisión a fondo: el autopiloto, el grupo, las misiones y las praças (v1.212, 11-dic-2026)

**Pedido** (Angel): «Listo, quiero que sigas buscando a fondo posibles errores o mejoras» (segunda vuelta, sobre lo que no se miró en
la v1.211).

### El equipo y el mapa (autopiloto)

- **La pieza ya intentada hoy.**
  - *Qué pasaba:* una pieza que el servidor no deja ponerse queda «intentada» 24 h. Eso lo miraban la build y el arma de su fase, pero
    no lo genérico ni «el arma que no pierde nada». Una pieza gratis de la mochila que el servidor rechazaba salía primera en cada
    vuelta, la compra la saltaba («ya intentó … hoy») y nada más del equipo avanzaba: ni las compras de la build.
  - *Qué cambia:* las dos partes pasan de largo la intentada y el plan sigue con la siguiente.
- **El mapa de «Cazar aquí».**
  - *Qué pasaba:* al morir seguido ahí, la app volvía a otro mapa más seguro, pero el mapa seguía «fijado». La pantalla decía que se
    quedaba en el otro, el autopiloto ya no lo movía y en el mapa nuevo el bot seguía ignorando a los monstruos que se ignoraban para
    buscar el objeto (pueden ser todos los de ahí). Con «Hazlo» a otro mapa, también seguía fijado.
  - *Qué cambia:* ir a otro mapa (al revivir, con «Hazlo», con un cambio urgente o a farmear) suelta el mapa fijado y sus ignorados:
    el bot llega con la lista de ignorados vacía, como cuando eliges un mapa en CAZAR. Sin mapa fijado, los ignorados son tuyos y se
    quedan. El núcleo pide la config del mapa nuevo al revivir (`Sesion.configTrasMorir`).

### El grupo y las misiones

- **La principal en el grupo de otro de tus personajes.**
  - *Qué pasaba:* con el líder en otro de tus personajes, el piloto de misiones mandaba a la principal al mapa de un curso del Eden o
    de su prueba de clase. A los 25 s de llegar, el grupo la traía de vuelta con el líder, y a los 90 s el piloto la volvía a mandar,
    sin fin: el curso casi no avanzaba y casi nunca estaba con el grupo. El autopiloto y el pase ya dejaban decidir al líder; el
    piloto no.
  - *Qué cambia:*
    - Los cursos del Eden no la sacan del grupo: avanzan si el líder caza donde vive su monstruo, y el piloto lo dice («lo caza si el
      líder de tu grupo va a …»). Mientras no esté ahí, lo demás de la cola tiene su turno.
    - Su prueba de clase y lo que elegiste tú, sí: va sola y no sigue al líder (ni su teletransporte, ni su llamada, ni al revivir)
      hasta terminar, como un acompañante en su prueba. Al terminar vuelve con el líder.
- **La Jornada que el servidor no deja recibir.** Antes se pedía otra vez cada 2 min para siempre, con dos líneas en el registro cada
  vez. Ahora cada rechazo seguido espera el doble: 30 min, 1 h, 2 h… hasta 6 h. Cuando la recibe, lo olvida.
- **La entrada directa al grupo de tu líder.**
  - *Qué pasaba:* si fallaba por algo que no fuera el nivel (el grupo ya no existe, cambió la contraseña, está lleno), se volvía a
    probar cada 30 s mientras la entrada publicada valiera, hasta 6 h. Pasaba, por ejemplo, con la sesión del líder caída.
  - *Qué cambia:* con la respuesta del juego («acao» entrar, «ok» false, como la lee el cliente) la siguiente espera 1 min, 2, 4…
    hasta 30. Entrar, o que el líder publique otro grupo, lo vuelve a cero.
- **Las invitaciones de grupo.**
  - *Qué pasaba:* se aceptaba la de cualquier grupo cuyo nombre *contuviera* el de tu líder o el de uno de tus personajes: «Ana»
    está en «Banana PT». El personaje quedaba en el grupo de un desconocido hasta que el coordinador lo hacía salir. Al revés, con un
    nombre de más de 15 letras, el grupo de la app («RO Idle » y el nombre, cortado a 23 como lo corta el juego) no se reconocía.
  - *Qué cambia:* vale el grupo de la app (con el corte), el que se llama como él o uno que lo nombra entero («Grupo de Ana», «Ana's
    party», «PT [Leo]»). La invitación que manda tu líder desde la app se acepta como antes, se llame como se llame el grupo.

**Revisado sin hallazgos:** las praças (cada fase tiene plazo; el índice del menú cuenta solo las opciones con texto, como el
cliente), la lista de misiones, el piloto de misiones por dentro y el resto del pegamento del grupo y las praças.

**Lo que no cambia (para saberlo):** en los 90 s después de que tu líder invita desde la app se acepta cualquier invitación (el
grupo puede llamarse como sea). Un desconocido que invite justo en ese rato entra igual; el coordinador lo hace salir.

**Comprobado**
- `RevisionV212Test` (4 pruebas): la pieza intentada en lo genérico y en «el arma que no pierde nada» (las dos fallan sin el
  arreglo), la espera de la entrada directa (1 min, 2, el tope de 30, la vuelta a cero) y las invitaciones por el nombre entero.
- `MuerteTest`: al revivir en otro mapa, la sesión pide su config.
- En la app, `MapaFijadoTest` (3 pruebas): morir seguido en el mapa fijado lo suelta con sus ignorados; sin mapa fijado, los ignorados
  se quedan.
- El núcleo, en verde: 801 pruebas. La app, en «Pruebas».
- **No visto en vivo:** la respuesta del juego a una entrada directa que falla, y el piloto con la principal en el grupo de otro de
  tus personajes.

## Las misiones que piden algo de una tienda: el piloto lo compra solo (v1.213, 13-dic-2026)

**Pedido** (Angel): «Hay muchas misiones que piden comprar un item con algún NPC, o entregarlo etc y eso da error y para la
misión, necesito que se haga todo eso automáticamente, indaga a fondo».

### Lo que se encontró (copia del cliente y la wiki del 13-dic)

- **Entregar no era el problema.** En este servidor las misiones que piden objetos (`coletar-N`, los contratos del tablero con
  `itens`, los pasos «Misión» de la Historia) cuentan lo que hay en la mochila y se entregan con el botón (`finalizar` / `receber`),
  sin NPC. El piloto ya las entregaba solo al quedar listas. Lo que faltaba era **conseguir** el objeto cuando no se caza.
- **El piloto solo sabía cazar.**
  - Un objeto sin un mapa abierto donde caiga terminaba en «Falta … eso no es cazar; hazlo dentro del juego». Llegaba el aviso
    «Misión: falta algo dentro del juego» y la misión quedaba parada. Les pasaba a los que vende un NPC: Garleta, Scell, Zargônio,
    frascos, ingredientes…
  - Un objeto que el NPC vende barato pero cae al 0,4 % se cazaba horas: Cristal Azul, Sangre Escarlata, las gemas.
- **A las tiendas de la app les faltaban cosas.** La wiki del juego dice qué vende cada NPC y a qué precio (`fontes.lojas` de cada
  objeto). La tienda de consumibles de la plaza de Prontera vende Garleta, Scell y Zargônio, y la app no lo sabía. Faltaba también
  la tienda de ingredientes de Comodo.
- **Otros tropiezos del piloto con estas misiones:**
  - Un objetivo con el mapa de la ciudad donde se compra mandaba al bot a «cazar» en la ciudad.
  - Si el primer objetivo sin cumplir no tenía dónde cazarse, la misión paraba aunque el siguiente sí se pudiera cazar.
  - Lo que ya estaba en la mochila no contaba hasta que llegaba la lista nueva del servidor.
  - El ponerse solo lo de la mochila podía ponerse lo que la misión pide entregar: puesto, la app ya no lo cuenta en la mochila.
  - El rechazo de un paso de la Historia llega como objeto ({motivo, nivel}) y se mostraba el JSON tal cual: «Historia:
    {"motivo":"nivel","nivel":40}».
  - El aviso de que el mapa del paso todavía no abre (`recusaDaViagem`) no se leía: el piloto mandaba al bot a un mapa cerrado.

### Qué cambia

- **Las tiendas, de la wiki del juego.**
  - `herramientas/wiki-oficial.py` pasa a `juego.json` lo que vende cada NPC y su precio. Las tiendas que ya estaban se quedan con su
    nombre; las nuevas entran con el del juego.
  - Quedan 23 tiendas. La nueva es Ingredientes (Comodo): Pez Fresco y las tres salsas.
  - Lo que faltaba en las de la plaza de Prontera:
    - Consumibles: Garleta 40 z, Scell 160 z, Zargônio 480 z y la Piedra del Sabio.
    - Materiales: Cyfar, Botella de Veneno, las Piedras del Fuego, del Hielo y del Viento, y la Esfera de las Sombras.
    - Municiones: los cinco proyectiles. Mascotas: Flor Vital y Gema en Llamas. Armas de fuego: tres más.
  - Precios corregidos: Poción Amarilla 100 z, Poción Blanca 200 z, Pergamino en Blanco 2.000 z. Las pociones se compran igual que
    antes: el mandado paga el precio de la lista real de la tienda.
- **El piloto compra lo que la misión pide entregar** (paso nuevo `PasoPiloto.Comprar`):
  - *Cuándo compra en vez de cazar:* cuando una tienda conocida lo vende y cazarlo no conviene:
    - su mapa es el de la ciudad o no es de caza;
    - no hay un mapa abierto para su nivel donde caiga, o ahí no lo suelta nadie;
    - juntar lo que falta pide en promedio 30 abates o más, con la probabilidad del botín.
  - *Ejemplos:* 3 Cristales Azules al 0,4 % son 750 abates: se compran a 1.000 z. 10 Hierbas Verdes al 20 % son 50: se compran a
    10 z. 5 Scell al 60 % son 9: se cazan. Sin saber la probabilidad del botín, con el mapa que trae la misión se caza, como antes.
  - *Qué tienda:* la de la calle antes que las de adentro (el viaje lleva a la ciudad), la de Prontera y la más barata.
  - *Cuánto:* lo que falta, que es lo que pide menos lo que ya hay en la mochila (o lo que ya cuenta el servidor, si es más). Todo lo
    de la misma tienda va en un viaje.
  - *Con qué zeny:* el que tiene más lo que vende en el mismo viaje, menos el 10 % que guarda siempre, como las pociones. La reserva
    del equipo («Zeny que nunca se gasta en equipo», 50.000 z) no cuenta aquí: con ella, un personaje nuevo no compraba ni 10 Hierbas
    Verdes.
  - *La salida:* es el mandado de tienda de siempre.
    - Vende primero lo que se vende, nunca lo que piden tus misiones aceptadas.
    - Compra hasta tener lo que pide la misión. Paga hasta el doble del precio de la wiki y no pasa del 70 % del peso.
    - Vuelve a cazar donde estaba. Con todo en la mochila, el piloto la entrega como siempre.
    - En el registro: «Misión «…»: voy a <tienda> a comprar N × <objeto> (≈ G z; lo pide para entregar).»
  - *Si no sale bien:* una compra que en 2,5 min no sumó nada en la mochila cuenta como fallida. Tras dos seguidas, ese objeto se
    deja 30 min: se caza si se puede, o se espera con «no pude comprar «…» en <tienda>; lo vuelvo a intentar en unos minutos».
  - *Si no alcanza el zeny:* lo que se puede cazar se caza. Lo que no, espera juntando zeny y lo dice: «… se compra en <tienda>
    (P z c/u, faltan N); junto zeny: tienes Z z libres sobre tu reserva.» El bot sigue cazando y vendiendo mientras tanto.
  - *Los acompañantes:* en su prueba de clase compran con su zeny y su mochila. Las pruebas y cursos de otro personaje que caza la
    principal con el grupo no los compra la principal: lo comprado quedaría en su mochila, no en la del otro.
  - *Lo que no se compra:* un paso «Conseguir» (`obter`) de la Historia, que cuenta lo que cae después de aceptarlo.
- **Menos «hazlo dentro del juego».**
  - Queda solo para lo que de verdad no se puede: un objeto que no vende ninguna tienda conocida ni cae en un mapa del catálogo, o un
    objetivo que no es cazar ni comprar. El texto dice cuál de los dos es.
  - Si es cuestión de nivel, espera y lo dice: «… solo cae en mapas que abren desde el nivel N; sigo cuando llegues.» Igual con un
    monstruo que solo vive en mapas que abren más arriba.
- **Lo que ya está en la mochila cuenta.** Lo recién comprado o juntado no se sale a cazar mientras llega la lista nueva del servidor.
  Si el primer objetivo no tiene dónde cazarse, el piloto pasa al siguiente.
- **Lo que pide una misión aceptada no se lo pone.** El ponerse solo lo de la mochila deja lo que piden tus misiones (puesto, el
  piloto ya no lo contaba y lo volvía a comprar). Lo que sobra de lo que piden, sí se lo pone.
- **La Historia dice por qué espera.**
  - El rechazo, en palabras: «Historia: «O Mensageiro»: abre en el nivel 40.»
  - Si su mapa todavía no abre: «… Campo de Geffen 09 abre en el nivel 45; sigo cuando llegues.» El piloto ya no manda al bot ahí.
  - Los dos se ven también en la pantalla de la Historia.

### El motor del juego de ahora (contenido 271)

La copia del 13-dic trae el motor nuevo: contenido 270 y 271; la app tenía el 267. Se pasó con las tres herramientas de siempre.
Cambian 12 habilidades; los monstruos, los objetos y los pesos quedan igual.

| Habilidad | Antes | Ahora |
|---|---|---|
| Ráfaga de Flechas | Arquero 85 %; Cazador, Bardo, Danzarina, Pícaro y sus trans 170 % | 100 % y 200 % |
| Lluvia de Flechas | Arquero, Bardo, Danzarina y sus trans 85 %; Cazador y Francotirador 157,25 % | 100 % y 185 % |
| Disparo Violento, Flecha Ilusória, Trampa Congelante | 85 % | 100 % |
| Flecha Melódica | Bardo 149,5 % | 195 % |
| Tirachinas | Danzarina 180 %, Gitana 190 %; 1,5 s de casteo | 200 %; 0,5 s |
| Tiro Necesario | Francotirador 170 %; 0,8 s de espera | 200 %; 0,4 s |
| Volcán de Flechas | Payaso 110 %; 0,8 s de espera | 150 %; 0,5 s |
| Choque Rápido | Paladín 100 % | 200 % |
| Perforar | Lord Knight 185 % | 190 % |
| Perforar en Espiral | 1,2 a 2 s de espera | sin espera |

### Comprobado

- `CompraDeMisionTest` (15 pruebas):
  - Compra en vez de «hazlo dentro del juego». El botín raro se compra; el común, o sin saber la probabilidad, se caza.
  - Varias cosas de la misma tienda en un viaje, hasta donde alcanza el zeny.
  - Sin zeny: espera si no se puede cazar, caza si se puede.
  - Lo de la mochila cuenta: no compra dos veces, compra solo lo que falta y pasa al objetivo siguiente.
  - Los reintentos: uno, el bloqueo de 30 min y la vuelta. Una compra a medias no cuenta como fallida; las salidas repetidas sin
    sumar, sí.
  - El objetivo con el mapa de una ciudad se compra y no se caza en la ciudad.
  - Los textos de nivel y de «no lo vende nadie».
  - Los contratos del tablero. El paso «Conseguir» de la Historia no se compra; el paso «Misión», sí.
  - La tienda que se elige. La misión del grupo no la compra la principal.
  - Las tiendas de `juego.json`: Garleta, Scell, Zargônio, el Cristal Azul en Prontera, el Pez Fresco en Comodo.
- `HistoriaRecusaTest` (2 pruebas): el rechazo en palabras, en la pantalla y en el piloto, y el mapa que todavía no abre (espera y no
  va).
- `BalanceV206Test` y `MotorDeCazaTest`, al día con el motor 271.
- El núcleo, en verde: 818 pruebas. La app, en «Pruebas».
- **No visto en vivo:** una salida a comprar para una misión, con el NPC de verdad y el zeny que se descuenta. Tampoco el rechazo de
  la Historia con su texto nuevo.

## Todas las misiones del juego, tipo por tipo: que ninguna se escape ni se trabe (v1.214, 13-dic-2026)

**Pedido** (Angel): «Quiero que revises todas las misiones diferentes para que no se escape o tenga error ninguna».

### Los tipos de misión del juego y lo que hacía la app

Leído del cliente y la wiki del 13-dic (cliente 2.0.0-20261212125550, motor 271; sin cambios desde v1.213). Cada tipo, con su vaga en
el juego y lo que fallaba en la app:

| Tipo | Mensaje | Vaga | Lo que fallaba |
|---|---|---|---|
| Historia (Crónicas de Midgard) | `historia` | 1 | Al terminar un capítulo se quitaba de la cola: el siguiente no se hacía. «Só itens» y el nivel del capítulo siguiente no se decían. Un paso de cazar a varios monstruos (`partes`) no se usaba. |
| Prólogo (6 misiones) | tarjetas | la de la Historia | — |
| Tablero (contratos) | `quadro` | 3 | Ver abajo: la caza sin `mobId`, «cazar y entregar» sin la caza, títulos, EXP, rechazos y los listos sin recibir. |
| Eden (cursos) | `eden` | 1 | Tres contratos del tablero lo dejaban «sin vaga». Su rechazo avisaba que faltaba un NPC. |
| Pruebas de clase | `marco` | — | Su rechazo avisaba que faltaba un NPC. |
| Jornada de Midgard | `especiais` | — | Se recibía sola (v1.185). |
| Habilidades, Taekwon, armas, eventos | tarjetas, `especiais` | — | Con el total de aceptadas en el máximo, el piloto esperaba una vaga que no hacía falta. |
| Álbum de Memorias (páginas rasgadas) | `album` | — | No se leía. |

Lo que se encontró en cada uno:

- **El tablero.** El contrato nuevo no trae título: el juego lo arma con `alvoNome` y `total` («Caçar 20× Rocker»). La app leía
  `titulo` y mostraba «Tablero 5».
  - Sin el nombre ni el `mobId`, el piloto no sabía a quién atacar y atacaba a todo el mapa.
  - Un contrato «cazar y entregar» (`matar-e-entregar`) perdía la caza: con los objetos ya en la mochila, el piloto daba los
    objetivos por cumplidos y se quedaba esperando.
  - La EXP llega en `expBase` y `expClasse`, y el premio en un objeto: no se mostraban.
  - El rechazo del servidor (`recusa` {motivo: nivel, recarga, vagas, uma-por-vez…}) se tomaba por «se hace con un NPC». El piloto
    paraba y llegaba al teléfono «Misión: falta algo dentro del juego».
  - El contrato listo que aceptó «Upar com o Quadro» del juego (no el piloto) no se recibía nunca. Seguía ocupando su vaga, y Upar
    no aceptaba el siguiente.
- **Las vagas.** El juego cuenta las vagas por tipo: Historia 1, tablero 3 y Eden 1 (`execucao.vagas` y `limites`, más las `vagas` del
  tablero y del Eden). La app contaba el total de aceptadas contra un máximo. Tres contratos dejaban «sin vaga» a un curso del Eden, a
  una prueba de clase o a una misión de Taekwon, que no ocupan vaga del tablero.
- **Las tarjetas del canal nuevo** traen `acaoPrincipal`: si se aceptan (`iniciar`, `aceitar`) o no. Traen también `recusa`, el
  porqué, como texto: «Em recarga: 120 s», «requer nivel 30». La app no los leía. Una tarjeta en recarga o sin el nivel avisaba que
  faltaba un NPC.
- **La Historia sin paso actual.**
  - Con el capítulo terminado y el siguiente que abre en un nivel (`proximo` {capitulo, nivel}), la app decía «esperando la
    historia» o la sacaba de la cola. Al llegar al nivel, el capítulo siguiente no se hacía.
  - Parada por el estilo «Só itens» (`pausada`), no decía por qué.
  - Un paso que se cumple subiendo de nivel («Chegue ao nível 20») avisaba que faltaba algo dentro del juego.
- **El Álbum de Memorias.** Cazando a los monstruos de las Crónicas caen a veces páginas rasgadas. Cada una es una mini-misión sin vaga:
  cazar 30 más de ese monstruo, y solo cuenta lo cazado después de aceptarla. Paga EXP de base, de clase y zeny. Quedaban sin aceptar
  y sin recibir.

### Qué cambia

- **El tablero completo.**
  - El título, como el juego: «Cazar 20× Rocker», «Cazar 20× Rocker y entregar los objetos», «Entregar 5× Jellopy», «Entregar los
    objetos», «Llevar el encargo».
  - El piloto ataca solo al monstruo del contrato (`mobId`) en su mapa.
  - «Cazar y entregar» tiene las dos partes. Primero la caza; los objetos que faltan se cazan donde caen o se compran (v1.213).
  - La recompensa: EXP de base y de clase, y el objeto del premio.
  - El rechazo, en palabras: «Ya tienes 3 contratos en curso: recibe o abandona uno», «Ya la entregaste: vuelve en 2 h 10 min»,
    «Abre en el nivel 40».
- **Cada tipo con sus vagas** (`ListaDeMisiones.sinVagaPara`):
  - Sin vaga se espera solo si la vaga de ese tipo está llena.
  - Eden, pruebas, Jornada, Taekwon, armas, habilidades, eventos y Álbum no esperan por los contratos.
  - Sin las vagas por tipo (un servidor viejo) se cuenta el total como antes.
  - El plan del Eden también mira la vaga del Eden.
- **El rechazo se espera, no se avisa.**
  - Una misión que el servidor no deja aceptar (sin vaga, nivel, recarga, ya aceptada, una a la vez) queda en la cola del piloto con
    su porqué: ««Cazar 20× Rocker»: abre en el nivel 40; lo vuelvo a mirar cuando cambie.» Ya no manda el aviso de NPC.
  - La tarjeta lo muestra en ámbar y deja ponerla en la cola: el piloto la acepta cuando el servidor la deje.
  - «Se hace hablando con el NPC» queda solo para lo que de verdad no se acepta desde la ventana.
- **La Historia sigue sola de capítulo en capítulo.**
  - Con el capítulo terminado, el piloto espera en la cola. Dice «el capítulo 4 abre en el nivel 40; sigo cuando llegues» o «espero
    que el servidor abra el siguiente», y lo hace cuando abre.
  - Se quita de la cola solo al final de las Crónicas.
  - Parada por «Só itens», lo dice: hay que volver a «Aventura completa» en el juego.
  - El paso de cazar a varios monstruos ataca a los que faltan, por las `partes` («Lobo (3/10) · Esporo (0/5)»). El `historia-delta`
    actualiza esas cuentas.
  - Un paso de subir de nivel espera cazando: «… se cumple subiendo de nivel; el bot sigue cazando.» Igual un objetivo de misión que
    pide un nivel.
  - La pantalla de la Historia dice por qué espera y deja «Hacer la historia» aunque no haya paso, para que siga al abrir el siguiente.
- **El Álbum de Memorias.**
  - Las páginas halladas, en curso y listas son misiones («ÁLBUM DE MEMORIAS · SIN VAGA»), con su monstruo, su cuenta y su premio.
  - Se pueden poner en la cola del piloto: las acepta y caza su monstruo donde vive.
- **Lo que se hace solo** (`MisionesSolas`; antes, solo la Jornada). Mientras caza, cada personaje (la principal y los acompañantes):
  - recibe la Jornada lista, los contratos del tablero listos y las páginas del Álbum listas: «Tablero: recibo el contrato «Cazar 20×
    Rocker».» El contrato recibido libera la vaga, y «Upar com o Quadro» acepta el siguiente;
  - acepta las páginas del Álbum en cuanto caen, porque solo cuenta lo cazado después: «Álbum de Memorias: acepto la página «…»
    (cuenta lo que caces desde ahora).»
  - Lo que está en la cola del piloto lo hace el piloto. Lo que pide elegir un arma, lo elige el jugador.
  - Cada cosa se pide una vez cada 2 min. Si el servidor la rechaza, la espera se duplica: 30 min, 1 h… hasta 6 h (como la Jornada
    en v1.212).
- **Los motivos que faltaban**, en palabras: `vagas`, `ja-aceita`, `uma-por-vez` y «Em recarga: N s».

### Lo que sigue a mano

- **La elección de una escena de la Historia.** No se deshace: el piloto espera y la elige el jugador en la pantalla. (v1.215: ya
  la elige el piloto, la primera opción.)
- **El arma de la recompensa** (Eden, misiones de arma), cuando hay varias: la elige el jugador, como antes. (Corregido en v1.215:
  esto estaba mal. `ArmaDeRecompensa.elegir` ya la elegía siempre por la build y nunca esperaba al jugador.)
- **Las misiones de NPC fuera de la ventana de Misiones** (las recetas de la Culinária): se hacen hablando con el NPC dentro del juego.
- **La Torre sem Fim** no es una misión: es un modo aparte del juego.
- **Tomar la Historia o un contrato del tablero sin que se lo pidas.** El piloto hace lo que está en su cola o en «Hacer la historia».
  Para aceptar contratos solos está «Upar com o Quadro» del juego, y la app ahora los recibe.

### Comprobado

- `TodasLasMisionesTest` (15 pruebas):
  - `TableroCompletoTest` (4): el monstruo, el título y la EXP; cazar y entregar con sus dos partes; solo entrega, el encargo y la
    forma vieja; el rechazo en palabras y la espera en vez del aviso de NPC.
  - `VagasPorTipoTest` (2): tres contratos no dejan sin vaga al Eden ni a la prueba; las vagas por tipo y, sin ellas, el total.
  - `TarjetasDelCanalNuevoTest` (4): `acaoPrincipal` y `recusa`; el rechazo del Eden y de la prueba; los motivos en palabras; el
    objetivo de subir de nivel.
  - `HistoriaQueSigueTest` (3): el capítulo terminado espera el siguiente; el fin y «Só itens»; las partes y el delta.
  - `AlbumDeMemoriasTest` (2): las páginas como misiones sin vaga, aceptar y cazar su monstruo; lo que se hace solo, y lo de la cola
    del piloto queda para el piloto.
- En `MisionesTest`, la prueba de la Historia distingue ahora el capítulo terminado (espera) del fin (se quita).
- El núcleo, en verde: 833 pruebas. La app, en «Pruebas».
- **No visto en vivo:**
  - un contrato listo recibido solo y el siguiente que acepta «Upar com o Quadro»;
  - una página del Álbum aceptada al caer;
  - el capítulo siguiente de la Historia tomado al llegar a su nivel.

## Las misiones sin esperar al jugador: escenas, estilo, armazém y pruebas de clase (v1.215, 13-dic-2026)

**Pedido** (Angel, a las dos preguntas de v1.214): «La 1 pero quiero que pueda hacer todo tipo de misiones automáticamente, que
detecte que item debe comprar y a quien entregarlo, eso fue lo que pedí, que no haya problema con ninguna misión».
- «La 1»: que el piloto elija solo en las escenas de la Historia.
- La 2 (que el piloto tome la Historia y los contratos sin pedirlo) no se tomó.

### Cómo se compra y se entrega en el juego

- **Entregar.** Todas las misiones de la ventana Misiones se aceptan con «Aceitar» y se entregan con «Receber» o «Finalizar» en la
  misma ventana. El servidor cuenta los objetos de la mochila y los descuenta al entregar: no hay un NPC a quien llevarlos (wiki
  «Missões»). Eso ya lo hacía el piloto.
- **Qué objeto pide.** Viene en los objetivos de la misión (`itemId`, `alvo`). (v1.216: los del Eden no lo traen; sale del texto.)
- **Dónde se consigue.** Lo decide el piloto:
  - cazarlo donde cae;
  - comprarlo en la tienda del NPC que lo vende (v1.213);
  - desde v1.215, sacarlo del armazém si ya lo tienes.
- **Las escenas de la Historia** son mensajes del servidor, no diálogos con un NPC del mapa.

### Lo que todavía paraba una misión

Copia del cliente y la wiki del 13-dic, sin cambios desde v1.213.

- **La elección de una escena.** Hay una por capítulo de las Crónicas, y esperaba al jugador. El servidor manda solo `{id, rotulo}`
  de cada opción, sin lo que da cada una.
- **El estilo «Só itens».** Para la Historia (`pausada`) y el Prólogo (las misiones del Aprendiz). El piloto decía que había que
  volver a «Aventura completa» y esperaba. En el juego se cambia en cualquier momento, y el progreso de la Historia queda guardado
  (wiki «Missões»).
- **Lo que no vende ninguna tienda ni cae de los monstruos de los mapas de caza** (sale de cajas, de la Culinária o del mercado).
  Salía «consíguelo dentro del juego», aunque estuviera en el armazém.
- **Las pruebas de clase que da el Mestre** (sin «aceitar» en la ventana). Avisaban «se hace hablando con un NPC», pero las hace el
  cambio de clase de la app (v1.185).
- **El arma de la recompensa.** La v1.214 decía que la elegía el jugador, y no era así: `ArmaDeRecompensa.elegir` ya la elegía
  siempre por la build.

### Qué cambia

- **Las escenas que preguntan** (`PasoPiloto.Escoger`).
  - Con la Historia en la cola, el piloto elige la primera opción (`historia-cena-vista {cena, opcao}`) y lo anota: «Historia:
    «Quem você ajuda?» → elijo «A guarda de Payon».». Ya no cuenta como espera.
  - Si el servidor no la toma en 3 intentos (en 10 min), deja de mandarla y de pedir la escena, y lo dice.
  - En la pantalla de la Historia las opciones siguen ahí: «El piloto elige la primera opción; si prefieres otra, tócala antes».
- **El estilo** (`PasoPiloto.EstiloAventura`, `Sesion.estiloMisiones`).
  - Cuándo: la Historia de la cola está parada por «Só itens», o el servidor rechaza un paso o una misión del Prólogo por el estilo
    (`pausada`, «Só itens»).
  - Qué hace: el piloto pasa las misiones a «Aventura completa» (`{v:1, acao:"estilo", estilo:"aventura"}`) y espera 90 s a que el
    servidor lo aplique.
  - El rechazo por el estilo se olvida, y la misión se acepta enseguida.
  - Tras 3 pedidos sin efecto en 30 min, deja de insistir y dice que se cambie arriba de la ventana Misiones.
- **El armazém** (`PasoPiloto.Retirar`, `RetiroDeMision`).
  - Qué saca: lo que una misión pide entregar, que tienes guardado (lo visto en la última visita al armazém de la Kafra) y que no
    conviene cazar. Va antes que comprarlo.
  - Cómo: la visita de siempre (`MandadoDeArmazem`), que esta vez solo retira, hasta el 80 % del peso, y vuelve a cazar. Sin lugar
    ni para uno, no sale.
  - Si la mochila no suma en 6 min, cuenta como fallida. Tras 2, se deja 30 min y se compra o se caza.
  - Solo la principal, y fuera del grupo de otro líder.
- **Las pruebas de clase** (`tipo marco` y las tarjetas de troca, segunda profesión, renacimiento y trascendencia).
  - Sin «aceitar» en la ventana, el piloto espera y dice que la hace el cambio de clase de la app.
  - La tarjeta dice «La da el Mestre de la clase: la hace el cambio de clase de la app».
- **Los avisos que quedan, más claros.**
  - Lo que no se consigue solo: «Falta «X» en «Y»: no lo vende ninguna tienda de NPC, no cae de los monstruos de los mapas de caza y
    no lo vi en tu armazém (puede salir de cajas, de la Culinária o del mercado). Ponlo en la mochila y el piloto entrega la misión
    solo.»
  - Una misión que se empieza con un NPC fuera de la ventana lo nombra: «se empieza hablando con «Arquivista Selene» dentro del
    juego. Cuando la aceptes, el piloto la sigue solo».

### Lo que no se puede hacer solo

- **La quest de la Culinária.** La hacen el chef Charles Orleans (en la cocina del castillo de Prontera), Madeleine Chu y Chulsoo (en
  Payon).
  - Es un guion de NPC fuera de la ventana Misiones.
  - Dónde están sus NPC y qué contestarles no viene en nada que la app pueda leer: ni la wiki, ni el cliente, ni el motor, ni el
    servidor de archivos del juego (no tiene `navi_npc`).
  - Se hace a mano, una vez. Después, la Culinária de la app (v1.209) cocina sola con los kits y los libros.
- **Tomar la Historia o los contratos sin pedirlo** (la pregunta 2 de v1.214). No se tomó: el piloto hace lo que está en su cola o
  en «Hacer la historia».

### Comprobado

- `MisionesSinTrabasTest` (11 pruebas):
  - `EscenasYEstiloTest` (5): la primera opción; tres intentos sin avance; «Aventura completa» con su espera y su tope; la recusa
    `pausada` de un paso; el Prólogo rechazado por el estilo, que después se acepta enseguida.
  - `PruebasDeClaseYNpcTest` (3): la prueba del Mestre y la tarjeta de la troca esperan al cambio de clase; la misión de NPC lo
    nombra.
  - `RetiroDelArmazemTest` (3): lo que no cae ni se vende sale del armazém; lo guardado va antes que la tienda, y lo que se caza fácil
    se caza; tras dos visitas sin nada, la tienda, y con lo pedido en la mochila no se vuelve.
- En `MisionesTest` y `TodasLasMisionesTest`, la escena que pregunta y la Historia parada esperan ahora el paso nuevo.
- El núcleo, en verde: 844 pruebas. La app, en «Pruebas».
- **No visto en vivo:**
  - la elección de una escena real;
  - el cambio de estilo;
  - una visita al armazém por una misión.

## Los cursos del Eden del grupo: lo que piden de una tienda lo compra cada uno (v1.216, 13-dic-2026)

**Pedido** (Angel, con una captura de Misiones): el piloto decía «Mazmorra de Hielo (de SarenixX)»: no encuentro un mapa con
«Entregar 1 Salsa Dulce (compre en la tienda Ingredientes, en Comodo)» que abra para todo el grupo. Arriba del panel salía
«grupo:0:eden-eq-4-gelo» y en «Siguen», «grupo:2:eden-eq-4-gelo». Después: «Al arreglar todos los errores haz merge».

### Qué estaba mal

Copia del cliente y la wiki del 13-dic, sin cambios desde v1.215.

- **El curso del Eden de un acompañante no compraba nada.**
  - El piloto de la principal caza junto con el grupo el curso de cada acompañante («grupo:ranura:curso»). Para esos cursos se
    saltaba la compra.
  - Lo que una tienda vende y no cae de ningún monstruo, como la Salsa Dulce de Ingredientes en Comodo, terminaba en «no encuentro
    un mapa…» para siempre.
  - Además, lo que el curso pide entregar se contaba en la mochila de la principal, y el servidor lo cuenta en la del acompañante.
- **Los objetivos de entregar del Eden no traen el id del objeto.**
  - Cada objetivo trae solo `{id, descricao, mob, mapa, progresso, alvo}`. El texto dice «Entregar 1 Molho Doce (compre na loja
    Ingredientes, em Comodo)».
  - Sin el id, el curso de la principal tampoco compraba: terminaba en «hazlo dentro del juego».
  - Lo ya juntado para el curso (los 30 Cubos de Hielo) no quedaba reservado y la tienda podía venderlo.
- **El panel del piloto** mostraba el id de lo del grupo en vez de su nombre.

### Qué cambia

- **El objeto sale del texto** (`TraducirServidor.objetoDelTexto`).
  - Para cada objetivo sin id que dice «Entregar / Junte e entregue / Traga / Colete… N <objeto>», se busca el nombre del objeto
    en portugués, antes de traducir.
  - Se toma el nombre más largo que sea de un objeto («Cubo de Gelo para o Mestre» → Cubo de Gelo).
  - Con dos objetos del mismo nombre: el que vende una tienda; si no, el que no es equipo; si no, el de menor id.
  - Con el id, el objeto cuenta en la mochila, queda reservado (no se vende) y se compra o se caza donde cae, atacando solo a quien
    lo suelta.
- **El curso de un acompañante cuenta y compra con lo suyo** (`PilotoDeMisiones.Bolsa`, `bolsaDelGrupo`).
  - El servicio le pasa al piloto de la principal la mochila (sin lo puesto) y el zeny libre de cada acompañante. El zeny libre es lo
    que tiene, más lo que vende en el viaje, menos el 10 % que guarda.
  - Lo que su curso pide cuenta en su mochila. Si una tienda lo vende y cazarlo no conviene, el piloto decide comprarlo y el servicio
    manda a ese acompañante a la tienda: el mandado de siempre, que vende primero y vuelve con el grupo.
  - La principal sigue donde está. Se anota «[SarenixX] Misión «…»: voy a Ingredientes (Comodo) a comprar 1 × Salsa Dulce».
  - Si la mochila de él no suma en 2,5 min, cuenta como fallida. Tras 2, se deja 30 min y se dice «no pude comprar…».
  - Sin zeny que alcance: «junto zeny: tiene X z libres sobre su reserva».
  - Con lo comprado en su mochila, el curso espera que el servidor lo marque listo, y lo entrega él con el arma de su build (como
    antes).
  - Su prueba de clase la sigue comprando su propio piloto: el de la principal dice «lo compra él con su prueba».
- **Por qué espera un curso del grupo**, en vez de siempre «no encuentro un mapa…»: se compra en tal tienda, no pude comprar, solo
  cae en mapas que abren desde el nivel N. Lo que nadie vende ni cae avisa «Ponlo en su mochila».
- **El panel del piloto.**
  - El título y «Siguen» muestran el nombre con su dueño: «Mazmorra de Hielo (de SarenixX)». El progreso es el de su curso.
  - Con la Historia parada por «Só itens» y fuera de la cola: «Con «Hacer la historia», el piloto pasa tus misiones a «Aventura
    completa» y la sigue».

### Comprobado

- `CursosDelGrupoTest` (9 pruebas):
  - el objeto sale del texto, y el texto traducido es el de la captura;
  - el curso de la principal compra la Salsa en Comodo;
  - el del acompañante la compra él, aunque la principal tenga una;
  - con la Salsa en su mochila espera que el servidor lo marque listo;
  - sin zeny, junta zeny;
  - sin saber su mochila, no compra;
  - tras dos compras fallidas, espera;
  - su prueba la compra su propio piloto;
  - lo que nadie vende ni cae se pide en su mochila.
- El núcleo, en verde: 853 pruebas. La app, en «Pruebas».
- **No visto en vivo:** un acompañante saliendo a comprar para su curso mientras el grupo caza.

## El motor de la app, revisado contra el del juego (v1.217, 13-dic-2026)

**Pedido** (Angel): «Quiero que revises a fondo el motor, que realmente esté tomando las decisiones adecuadas, que esté haciendo todos
los cálculos bien.»

### Cómo se revisó

- Con la copia del cliente y la wiki del 13-dic (motor del juego, contenido 271, el mismo de su servidor).
- Cada fórmula de la app se comparó con el código del motor (`motor.js`) y con su wiki.
- Además, 25 personajes de prueba (de Aprendiz 10 a Caballero Lord 80; todas las ramas) se armaron igual en la app y en la calculadora
  del motor (`simularBasico`, `simularSkill`), contra los mismos monstruos.
- Se comparó golpe por golpe: ATQ, acierto, crítico, intervalo, regeneración, daño de cada habilidad, lanzamiento y ritmo del bot.
- Las decisiones (mapa por EXP/h y riesgo, habilidad por el SP que alcanza, riesgo por la peor pelea, roles y pociones) ya estaban
  bien armadas. Lo que fallaba eran los números que les llegaban.

### Qué estaba mal y qué cambia

**Los monstruos** (`juego.json`, clave nueva `monstruosMotor`, sale de `herramientas/datos-del-motor.py`):

- **Esquiva.** Es (nivel + AGI) × su factor de esquiva, que la wiki no publica (la Dríade, ×0,8). Un Caballero 60 le acierta el 92 %
  (el motor midió 92,3 %); la app decía 66 %.
- **Acierto** = nivel + DES del monstruo.
- **Intervalo de sus golpes**: el mayor entre su retraso (entre 0,1 y 8 s) y su animación (la Dríade, 2,52 s).
- **El corte de daño de la «escada alta»** (28 monstruos; la Kasa en thor_v03 pega el 2,27 %).
- **Lo que cambia por mapa** (22 monstruos): la Banshee tiene 28.088 HP en abbey01, y 14.044 y corte 0,15 en abbey03. El mapa
  elegido usa la variante de ese mapa (`DatosDelJuego.monstruo(id, mapa)`).

**Tus golpes:**

- **Sin ajuste de golpe básico por clase.** Las tablas de clase del motor están vacías: ninguna clase pega distinto. La app
  multiplicaba el básico de varias clases: un Templario 65 pega 176 a un Guerrero Orc y la app le contaba 587. El Acólito (×4,2) y
  el Mercader (×6,3) salían de una guía de noviembre, anterior al motor de ahora; el motor dio ×1 (Acólito 30, 55 al Lunático).
- **Velocidad por clase.** Taekwon y Gladiador Estelar ×1,5, Ninja y Soul Linker sin bono; las demás, incluido el Pistolero, igual.
- **HIT y FLEE sin el servidor** (la ruta y las builds): nivel × 1,35 + DES o AGI. La guía lo dice así: «HIT 40 (30 × 1,35) + 20 =
  60… 92 %».
- **Crítico**: (10 + SUE × 10/3)/10 %, ×2 con Katar. El Assassin Cross crita al 115 %.
- **Ataque Duplo**: 7 % por nivel en Pícaro y Desordeiro con daga; 5 % en los demás.
- **Perícia em Adaga** del Asesino y el Pícaro: + Ataque Duplo × 2,5 de ATQ con daga.
- **Flagelo del Mal** contra no muertos y demonios: nivel × (nivel base/20 + 3). **Odio a las Fieras** contra insectos y bestias:
  4 por nivel.

**Lo que te pegan:**

- **Tu defensa por VIT** como el motor: una parte fija (3·VIT/10 + VIT/2) y una al azar. Con VIT 49, 38 a 39.
- **Su ATQ** al azar entre el mínimo y el máximo − 1.
- **Su corte de daño y lo medido en el juego** también en el riesgo simulado (antes solo en el cálculo).
- **Regeneración**: VIT/5 + HP máx/200 (mínimo 1) cada 6 s.
- **Esquiva perfecta**: (SUE + 10)/1000.
- **Cada poción** cura 100 % + 2 % por VIT + 10 % por Aumentar Recuperación de HP + 5 % por Aprender Pociones. Antes solo la VIT:
  al Alquimista con las dos le contaba la mitad. Se usa en el riesgo, la compra, los roles y el grupo.

**Las habilidades:**

- **Lanzamiento.** Base × (1 − DES/150) × 0,6 × el factor de la clase (Sacerdote 0,7, Sumo Sacerdote 0,8, Sabio 0,9).
  - La Luz Divina tiene 1 s de base, como dice su wiki: «sai em 0,6 s com 0 de DES».
- **El ritmo del bot del juego.** Tras la habilidad, golpes normales cada intervalo, desde que termina de lanzar. El ciclo no se
  alarga. Un Bruxo 85 con Bolas de Fuego 10: 3,56 s y 4 golpes, como el motor.
- **Las de suelo pegan en oleadas** (`Oleadas`). El último uso espera solo las oleadas que lo terminan.
  - Tormenta de Hielo: 10; 7,75 contra lo que se congela.
  - Señor de los Truenos: 4.
  - Meteoros: 2 + nivel/2.
  - Muralla de Fuego: nivel + 4.
  - Magnus relanzado: 2 a 3.
  - Gran Cruz: 5,7.
- **Magnus** pega también a los que no son no muertos ni demonios (con su % menor). Antes la app no lo dejaba elegir contra ellos.
- **Terror Ácido.** (ATQ − VIT del monstruo) × la %, sin DEF, sin refino ni maestrías y sin fallar. Al Guerrero Orc: 552, como el
  motor (antes 986).
- **Demostración.** La bomba dura 40 s (60 en el nivel 5) y quema una vez por segundo. No se pone otra encima, así que el bot la
  pone una vez por monstruo y pega con el arma mientras arde.
  - Con el Alquimista 60 contra el Guerrero Orc: 431 por segundo, como el motor, y 10 SP por monstruo.
  - Antes la app contaba un golpe cada 0,6 s: 660 por segundo y 10 SP cada 0,6 s.
- **Gran Cruz.** Es híbrida: (ATQ tras la DEF + el refino + MATQ tras la DEF mágica) × la %, con el Sagrado dos veces (su wiki:
  «a tabela de elementos multiplica duas vezes»).
  - Antes era magia pura con un factor de clase ×2,5. Contra el Guerrero Orc daba casi lo mismo, pero contra los no muertos, donde
    más se usa, la mitad: al Zumbi, 9.580 contra 18.939 del motor. Ahora 19.036.

**La app (una vez):** lo aprendido de ritmo y pociones de cada mapa, la calibración y los factores medidos de cada personaje eran
correcciones del cálculo viejo. Se olvidan una vez (`ap_motor_v217`). Las muertes, las horas, la EXP y el botín por abate se quedan.

### Comprobado

- `MotorV217Test` (7 pruebas) con los números del motor del juego:
  - los monstruos (esquiva, acierto, intervalo, corte y variantes);
  - tu defensa, regeneración, esquiva perfecta, HIT y FLEE, crítico y pociones;
  - el básico de Sacerdote, Pícaro y Asesino, y el Sonic Blow;
  - las magias del Bruxo y su ritmo, y las oleadas de las de suelo;
  - Magnus, Luz Divina, Terror Ácido, Demostración y Gran Cruz.
- Las pruebas que fijaban el balance viejo, puestas al día (`MotorRealTest`, `MotorPrecisoTest`, `MotorDelJuegoTest`,
  `BalanceV206Test`, `ReglasHabilidadesTest`).
- El núcleo, en verde: 860 pruebas. La app, en «Pruebas».
- Contra el motor, en los 25 personajes:
  - básico ×0,98–1,03, acierto, intervalo y regeneración iguales;
  - cada habilidad ×1,00–1,02 por uso, con el mismo lanzamiento y ciclo.

### Lo que queda distinto

- **Gran Cruz contra blancos de mucha VIT e INT** (el Guerrero Orc): ×0,77–0,87. Contra no muertos, ×0,94–1,01.
- **Tormenta de Hielo relanzada sin parar**: el motor promedia 8,9 oleadas útiles y la app cuenta 7,75. Solo pesa contra
  monstruos de mucha vida que se congelan.
- **El HIT que el Pistolero estima sin el servidor** sale 10 de más (141 contra 131). Con el servidor, el de la ventana manda.
- **El HIT de más del Ataque Duplo** en los golpes dobles no se cuenta.
- **El Falcão (HT_BLITZBEAT)** no está en los datos de habilidades de la app.
- **No visto en vivo:** con el APK nuevo, que los mapas y habilidades elegidos y el riesgo de cada mapa coincidan con lo que pasa
  cazando. Lo medido se vuelve a aprender solo.

## El refinador se llama «Refino» y lo que piden las notas de parche del servidor (v1.218, 13-dic-2026)

**Pedido** (Angel): «Sigue leyendo las notas de más parches y después revisa el porque actualmente mis personajes no encuentran el
NPC para refinar». Después: «Cuando termines revisa si hay más notas pendientes, si hay haz las correcciones correspondientes y luego
haz merge».

### Qué estaba mal

Base: la copia del cliente y la wiki del 13-dic (cliente 2.0.0-20261212125550, wiki a7174a5621, motor 271) y las 25 notas de parche
del servidor (`ragidle/novidades/notas.json`, del 21-nov al 11-dic). Después no salió ninguna nota, ni cliente ni wiki nuevos.

- **No encontraban al refinador.**
  - Desde el juego 1.1.7 (07-dic, «NPCs das cidades — Balão com nome»), el servidor llama a los NPC de servicio por lo que hacen.
  - El refinador de la plaza de Prontera ahora es «Refino» (antes «Hollgrehenn»). El purificador de minerales es «Purificar Minério»
    (antes «Dietrich»).
  - La app buscaba el nombre exacto de antes. Llegaba a la plaza, no lo veía y a los 45 s volvía a cazar: «Refino: no pude llegar a
    Hollgrehenn» o «Purificación: Dietrich no visible o sin camino».
  - Ningún otro mandado busca por nombre: las tiendas y la Kafra van por posición, y los Mestres de clase por pistas.
- **Las cartas se ofrecían al NPC.**
  - Desde el 1.0.7 el NPC no compra cartas. Desde el 1.0.10, el equipo que cae de monstruos se vende a 15 z como mínimo.
  - `wiki-oficial.py` solo agregaba objetos nuevos. Los que ya estaban seguían con el precio de venta del volcado viejo:
    - 414 cartas a 10 z (la wiki dice 0);
    - unas 290 armas y piezas a 10 z (la wiki dice 15);
    - algunas pociones y materiales con otro precio.
  - Las cartas repetidas que el álbum ya tenía salían a la venta, y el NPC no las compraba.
- **El equipo que se rompe.**
  - Desde el 1.0.6, los monstruos vuelven a romper arma, armadura, elmo y escudo.
  - El juego quita la pieza rota y no deja ponérsela hasta repararla.
  - La app no leía esa marca en las listas del equipo, así que podía pedir ponérsela una y otra vez.
- **La copia del juego no traía estas notas.**
  - La pestaña de novedades del juego lee `ragidle/novidades/notas.json`.
  - La copia solo bajaba las notas de la wiki (`patch-notes.json`), que se quedaron en septiembre.

### Qué cambia

- **El refinador y el purificador, por su nombre de ahora o el de antes** (`NpcDeServicio`).
  - El refinador: «Refino», «Hollgrehenn» o «Ferreiro de Refino» (el nombre con que lo busca la wiki).
  - El purificador: «Purificar Minério» o «Dietrich».
  - No importan las mayúsculas ni las tildes. Si se ve más de uno, se elige el más cercano a donde suele estar (163,193).
  - Los textos usan el nombre nuevo:
    - «Refino: no pude llegar al NPC Refino (o no lo veo cerca de 163,193)»;
    - «Purificación: el NPC Purificar Minério no se ve…»;
    - «primero el NPC Purificar Minério»;
    - la ayuda de «Comprar y refinar equipo».
  - En `juego.json`, `refino.refinador.nome` pasa a «Refino».
- **El precio de venta al NPC sale de la wiki** (`wiki-oficial.py`).
  - Cambian 715 objetos, y la herramienta lo repite en cada corrida.
  - Cartas a 0: ya no se venden. La repetida que el álbum ya tiene y que su build no pide va al armazém de la cuenta, para el
    Mercado o el Bazar.
  - El equipo de monstruo, a 15 z.
  - El precio de compra no se toca: la wiki solo lo da para lo que vende una tienda.
- **La pieza rota** (`EnMochila.danada`).
  - Se lee la marca `IsDamaged` (el 2 de las marcas) de las listas EQUIP y EQUIP2, como hace el cliente.
  - La sesión no pide ponerse una pieza rota y lo avisa una vez: «X está rota (el juego la quitó y no deja ponérsela): repárala
    con el NPC Conserto o con el Consertar Arma de un Ferreiro».
  - Al elegir qué ponerse de la mochila, la app salta la rota y toma la siguiente sana.
  - Reparada, se puede poner otra vez.
  - La app todavía no la lleva a reparar sola (queda en el PLAN).
- **La copia del juego trae las notas del servidor** (`herramientas/cliente-del-juego.py`).
  - Guarda `novidades/notas.json`.
  - Si las notas cambian, copia aunque el cliente y la wiki sigan iguales.
  - `HISTORIAL.md` dice «Nota de parche nueva: …» o «Notas de parche corregidas: …».
  - `versao.json` guarda la fecha de las notas (`notas`).
  - La primera corrida después del merge hace una copia nueva solo para sumarlas.

### Lo que dicen las otras notas y no pide cambios

- **El HIT y la FLEE ×1,35 por nivel** (1.1.12) y **la DEX 150 que anula el lanzamiento**: los puso la v1.217 (el motor de la app
  revisado contra el del juego).
- **Ya estaban al día:**
  - los precios de las pociones del 1.1.2 (Amarela 100 z, Branca 200 z, en las tiendas de `juego.json`);
  - el refino +6 a +10 del 1.0.10 (3.400 z la armadura);
  - la carta de monstruo común al 0,005 %.
- **La app nunca vende:**
  - las prendas visuales (1.0.1): no están en sus datos;
  - lo refinado o con carta (1.1.2);
  - lo del Éden (1.0.4).
- **La lista «Nunca vender ao NPC»** (1.1.10): el servidor deja esos objetos fuera de la lista de venta que manda la tienda, y la app
  solo vende lo que esa lista trae.
- **El reparto de EXP del grupo** (1.0.11): ya se reparte dentro de la franja de nivel, que la app ya respeta.
- **La troca automática de flechas** (1.0.12, ponerse una a mano la pausa): es VIP y viene apagada. La app no la enciende, así que
  su cambio de munición no pausa nada.
- **El «update das runas» deshecho** (1.1.12): la app cuenta las runas y no las resortea.
- **El personaje sin bot vuelve a su punto de guardado a los 30 min** (1.1.10): la app tiene el bot prendido.
- **Para decidir** (`NOVEDADES_WIKI.md`, sección 13):
  - el reset de habilidades gratis hasta el 10/01/2027;
  - «Farmar por conta própria» en el grupo.
- **Va con la puesta al día de las builds, que está pendiente:** la Lança do Éden I y el MATK +15 % de los cajados del Éden (1.0.8
  y 1.0.9).

### Comprobado

- `NpcDeServicioTest` (5 pruebas):
  - el nombre de ahora y el de antes, sin mayúsculas ni tildes;
  - otro servicio o un jugador con el mismo nombre no cuentan;
  - con dos, el más cercano;
  - el refino llega al NPC «Refino» y abre la forja;
  - sin verlo, vuelve a cazar sin gastar y dice a quién buscaba;
  - la purificación le habla a «Purificar Minério» aunque «Refino» esté al lado.
- `EquipoRotoTest` (2 pruebas):
  - las dos listas marcan la pieza rota;
  - la sesión no pide ponerse la rota y avisa una vez;
  - la sana sí se la pone, y reparada otra vez también.
- `VentaTest` (app): las cartas no se venden al NPC, y la repetida va entera al armazém.
- `cliente-del-juego.py`, tres corridas contra la copia de hoy:
  - la primera, con las 25 notas;
  - otra igual: «Sin cambios»;
  - con la 1.1.12 quitada de la anterior: «Nota de parche nueva: … 1.1.12» y «corregidas: 1.1.11».
- El núcleo, en verde: 867 pruebas, con la v1.217 ya juntada. La app, en «Pruebas».
- **No visto en vivo:**
  - el NPC «Refino» en la plaza. Su posición se supone la de siempre (163,193): la Prontera de Natal del 1.1.4 conservó el suelo y
    el minimapa. Si estuviera en otro lado, la app camina hacia el que vea;
  - una pieza rota.

## Las 33 builds oficiales de la wiki y las armas del Éden como las da el motor (v1.219, 13-dic-2026)

**Pedido** (Angel): «4», el punto de la lista «Para decidir» de la v1.218: «poner al día las builds oficiales (33), la subida semanal
gratis de la Torre, las Pociones Compactas y la Despensa del homúnculo». Esta versión trae las builds. Lo demás va en las siguientes.

### Qué estaba mal

Base: la wiki y el motor de la copia del 13-dic (wiki a7174a5621, motor 271) y las notas de parche 1.0.8 y 1.0.9 del servidor.

- **La app tenía 27 builds oficiales, y la wiki de diciembre trae 33.**
  - Faltaban 7: `Wizard/conjuracao`, `Sniper/arco`, `Assassin_Cross/duas-adagas`, `Rogue/ataque-duplo`, `Supernovice/magia`,
    `Gunslinger/granadeiro` y `Ninja/arremesso`.
  - La wiki quitó `Rogue/adaga-critico`, y la app le asociaba el Arruaceiro (`arruaceiro-farm` y `arruaceiro-arco`).
  - El Super Aprendiz mago tomaba el equipo de la build de adaga, por el prefijo `superaprendiz`. El Ninja de arremesso tomaba el de
    la mágica, por el prefijo `ninja-`. No había oficial de su estilo.
  - Cuatro builds cambiaron textos: `Assassin/katar-critico`, `Assassin/laminas-destruidoras`, `Hunter/falcao` y `Rogue/apunhalar`.
    Por ejemplo, «Ya lo tienes de la misión» pasa a «La misma del Inicio».
- **La herramienta de las builds borraba bonos.** `herramientas/equipo-de-builds.py` reescribía el bono (índice 10) de todos los
  objetos con el de la wiki. La wiki no lista el equipo del Éden ni el del Valhalla, así que una corrida tal cual dejaba sin bono 24
  piezas: botas, capas, armaduras y armas.
- **Las armas del Éden, con el ATK mágico de antes del juego 1.0.8.**
  - Para elegir equipo, la app les daba un ATK mágico fijo:
    - los bastones, de +125 a +195;
    - el diccionario, +110;
    - las dagas, de +60 a +80;
    - la shuriken, +50.
  - Desde el 1.0.8 («Cajados do Éden agora dão ATQM +15 %… no lugar do MATK fixo»), y en el motor 271, es así:
    - los bastones y las colas de zorro dan ATK mágico +15 %, como el Bastón de la tienda, más su INT (y su DEX);
    - el diccionario, las dagas y la shuriken no dan ATK mágico (el motor solo se lo cuenta a las armas «renewal»).
  - El combate ya lo contaba bien: usa los efectos del motor (índice 11). Lo que estaba mal era la elección de equipo:
    - un bastón del Éden siempre le ganaba al de la tienda;
    - el diccionario y las dagas parecían dar ATK mágico.
- **`eden-del-motor.py` borraba los efectos del motor.** Al reescribir la fila de una pieza del Éden, perdía el índice 11 (los
  efectos que pone `datos-del-motor.py`).
- **Faltaba la Lanza del Edén I** (juego 1.0.9): de dos manos, ATK 165, para la línea del Espadachín desde el nivel 60.

### Qué cambia

- **`equipo-de-builds.py`**:
  - solo toca el bono de los objetos que la wiki lista; los demás quedan como están;
  - traduce los textos nuevos: «Início», «mesmas», «Lanzamiento Rápido», «Asesino Cruz»…
- **Corrida contra la wiki del 13-dic:**
  - 33 builds oficiales (814 piezas);
  - dos objetos ganan el bono que no tenían, el mismo que da el motor:
    - Guantes de Orleans: DEX +2 y ATK mágico +3 %;
    - Carta Huevo de Escarabajo-Ladrón: HP +400;
  - nada más cambia.
- **Asociaciones** (`BuildsOficiales.kt`):
  - `arruaceiro-farm` y `arruaceiro-arco` → `Rogue/ataque-duplo`;
  - `superaprendiz-mago` → `Supernovice/magia`;
  - `ninja-arremesso` → `Ninja/arremesso`.
  - El Bruxo sigue con `Wizard/area`: las dos del Hechicero solo difieren en el sombrero del final.
  - Las builds calculadas con el motor (Bardo, Caballero, Cazador, Templario, Bruxo, Monje, Odalisca, Justiciero, Sabio y Sacerdote)
    traen su propio equipo y no cambian.
- **`eden-del-motor.py`**:
  - conserva el índice 11 de cada fila;
  - corrida contra el motor 271: 44 piezas puestas al día y una nueva, la Lanza del Edén I;
  - de las 44, cambia solo el bono de 11 armas:
    - los 6 bastones: `matk%` 15 en vez del fijo;
    - el diccionario, las 3 dagas y la shuriken: sin ATK mágico.
  - Ahora la única pieza con ATK mágico fijo es la Carta Larva de Centopéia (+3).
- **Al elegir entre bastones** (`DirectorDeEquipo.magiaDeArma`), el del Éden y el de la tienda suman el mismo ATK mágico. Decide lo
  demás: la INT, la DEX y el ATK. El del Éden sigue ganándole al Bastón de la tienda cuando no se pierde nada, porque trae INT.

### Comprobado

- `BuildsOficialesV219Test` (5 pruebas):
  - las 33 builds, sin `Rogue/adaga-critico`, con arma en cada fase (menos la línea del Taekwon) y sin los textos en portugués;
  - las asociaciones nuevas, y el Super Aprendiz de adaga y el Ninja mágico donde estaban;
  - los bonos nuevos y el de la Armadura del Grupo Edén, intacto;
  - los 6 bastones con +15 % y su INT, sin fijo;
  - el diccionario, las dagas y la shuriken sin ATK mágico;
  - el Bastón de la tienda y el del Éden suman lo mismo;
  - la Lanza del Edén I: de dos manos, del Éden, sin refino y sin tienda.
- `EquipoDelEdenV172Test` y `EdenSinPausasTest`, puestas al día:
  - 33 armas del Éden y 45 piezas;
  - el bastón con +15 %;
  - el diccionario sin ATK mágico.
- El de apoyo se sigue poniendo el bastón del Éden en vez del de la tienda, y no en vez del Bastón del Superviviente.
- Las dos herramientas, corridas dos veces: el mismo resultado.
- El núcleo, en verde: 872 pruebas. La app, en «Pruebas».

## Las Pociones Compactas cuando el peso aprieta (v1.220, 13-dic-2026)

**Pedido** (Angel): «4», el mismo de la v1.219. Esta versión trae «las Pociones Compactas».

### Qué estaba mal

- La guía «Poções» del juego (2-dic) dice que las Compactas curan lo mismo que la poción normal y pesan mucho menos:

  | Poción | Precio en la plaza | Peso | La normal |
  |---|---|---|---|
  | Roja Compacta (545) | 150 z | 1 | 15 z, peso 5 |
  | Amarilla Compacta (546) | 600 z | 2 | 100 z, peso 8 |
  | Blanca Compacta (547) | 1.650 z | 2 | 200 z, peso 10 |

  «Vale a pena quando o peso é o problema.»
- La app compraba siempre la más barata por HP, así que nunca tomaba una Compacta. Con la mochila llena de lo que guarda (cartas,
  refino, lo de su build), solo le cabían unas pocas pociones normales y volvía a la tienda enseguida.
- Además, el bot del juego solo toma las 6 primeras pociones de su lista. Una Compacta comprada podía quedar afuera y no beberse.

### Cuándo conviene, en números

Las Compactas cuestan de 6 a 10 veces más por HP, y el viaje a la tienda es corto (unos 2,5 min). Ejemplo: un personaje que bebe 40
Amarillas por hora y tiene lugar para 8:

- Con normales, caza 12 min y vuelve a la tienda: caza el 83 % del tiempo y gasta unos 3.300 z por hora en pociones.
- Completando con Compactas hasta 30 min de caza (4 normales y 16 Compactas), caza el 92 % del tiempo y gasta unos 18.500 z por
  hora: un 11 % más de caza por unos 15.000 z más por hora.
- Llevar todo en Compactas para 1,5 h costaría 6 veces más en pociones.

Por eso la app no las usa siempre que el peso limita. Las usa solo cuando, con las normales que caben, volvería a la tienda en menos de
20 min de caza. Ahí es donde más se nota: con lugar para 3 pociones caza 4,5 min y viaja 2,5. Y no gasta en ellas lo que guarda para
el equipo y el refino.

### Qué cambia

- **La elección en la tienda** (`CompraDePociones.conCompactas`, en el mandado de la tienda, con los precios reales y el peso libre
  después de vender):
  - **Cuándo:** solo si la poción de HP elegida tiene Compacta (Roja, Amarilla o Blanca; la Naranja no) y la tienda la vende. Además,
    las normales que caben tienen que dar menos de 20 min de caza: menos de lo que la manda a la tienda, las de 20 min con 8 como
    mínimo (`umbralDeViaje`, el mismo de ServicioCaza).
  - **Cuántas:** completa hasta 30 min de caza, o lo que le falte si es menos. Usa la mezcla más barata: las Compactas justas para que
    el resto quepa en normales.
  - **Con qué zeny:** en Compactas gasta como mucho la mitad de lo que tiene para pociones, y nunca toca la reserva del equipo y del
    refino. Es la misma reserva que respeta la compra de equipo: la del autopiloto o la cuarta parte del zeny, la mayor. Si no alcanza,
    menos Compactas; sin zeny sobre la reserva, solo normales, como antes.
  - **Lo que dice:** «Tienda: con el peso libre no llevo Poción Amarilla ni para 20 min de caza: completo con 16 × Poción Amarilla
    Compacta (pesa 2.0 en vez de 8.0; 600 z en vez de 100 z).»
  - Vale para la principal y los acompañantes, también en el viaje que compra una pieza de equipo. Lo que esa pieza cuesta se descuenta
    antes de ver cuánto queda sobre la reserva.
- **La lista del bot** (`EditarConfig.conPocion`):
  - la Compacta comprada entra justo después de su normal. El bot toma la primera que tenga, así que bebe primero la normal, que pesa
    más;
  - cuando se acaban, la lógica de papeles la saca de la lista (`ConfigDeRol.pociones`), para que no ocupe uno de los 6 lugares.
- **Sin cambio:** la decisión de ir a la tienda y el peso libre para pociones (hasta el 68 %, y una tanda mínima hasta el 75 %).
  Cuando ni 8 normales caben, la app sigue sin ir. Con Compactas el margen sería solo del 72 al 74 % del peso, y el armazém de la Kafra
  (v1.207) ya baja la mochila antes.

### Lo que hay que saber

- **El peso que corta la regeneración es el 70 %**, no el 50 %: lo dicen la FAQ y el glosario de la wiki, y la app ya lo usa desde la
  v1.186. El estudio decía «cerca del 50 %»: ya está corregido.
- **Con un Alquimista con Lif en Cordial o más**, sus «Mãos Destiladas» curan al grupo con la mejor Compacta de la mochila del
  Alquimista y la gastan siempre. Si ese Alquimista compra Compactas, también las usará su Lif.

### Comprobado

- `PocionesCompactasTest` (9 pruebas):
  - las tres Compactas curan como su normal, pesan la cuarta parte o menos y las vende la plaza de Prontera;
  - con lugar para normales para 20 min, sin saber cuántas bebe, sin la Compacta en la tienda o sin nada que falte: no las compra;
  - con lugar para 8 Amarillas, a 40 por hora: 4 normales y 16 Compactas, que pesan exactamente lo libre;
  - con la Roja, a 60 por hora y lugar para 10: 5 normales y 25 Compactas;
  - si falta poco, solo lo que falta;
  - el tope de zeny las reduce (15 en vez de 20), y sin lugar en el tope, solo normales;
  - en la tienda:
    - compra la mezcla y la Compacta entra en la lista del bot después de la normal;
    - sin la reserva para Compactas, solo normales;
    - con 55.000 z y 50.000 de reserva, 8 Compactas en vez de 16;
    - sin zeny sobre la reserva, ninguna;
  - la Compacta sale de la lista cuando ya no la lleva.
- El núcleo, en verde: 881 pruebas. La app, en «Pruebas».

## La Despensa del homúnculo (v1.221, 13-dic-2026)

**Pedido** (Angel): «4», el mismo de la v1.219. Esta versión trae «la Despensa del homúnculo».

### Qué es (juego, 9-dic)

- Una reserva en la ventana del homúnculo, solo para sus comidas: Ração para Bichinho (537), Garleta (910), Scell (911), Zargônio
  (912) y Ração Alquímica (9002101). Está fuera de la mochila y **no pesa**. Caben 1.000 en total.
- La alimentación automática del servidor come **primero de la Despensa** y después de la mochila. Al despertar del Dormir pasa lo
  mismo, sin tocar la comida de la mochila que pide una misión aceptada.
- Lo guardado ahí **no cuenta para las misiones**. Es del personaje: queda aunque el homúnculo se vaya.
- Las comidas pesan 0,1 cada una: 200 Rações para Bichinho pesan 20.

### Qué estaba mal

La app no la usaba. La línea del Alquimista guarda entera la comida del homúnculo (no la vende), así que la cargaba en la mochila
y ocupaba peso de botín.

### Qué cambia

- **Quién:** la línea del Alquimista (Alquimista, Creador y Alquimista Bebé: clases 18, 4019 y 4041), la principal o un acompañante.
- **Si el juego la ofrece:** como el cliente, la app solo la abre si el servidor la anuncia. El anuncio viene en el estado entero
  de las habilidades (`despensaDoHomunculo: 1`, ZC 4090, a veces en pedazos). La app lo pide con el mismo paquete que manda el
  cliente al abrir la ventana de habilidades (CZ 4089), una vez por servidor de mapa.
- **Cada 30 min cazando**, con la conexión estable y sin mandado, viaje, muerte ni configuración pendiente:
  1. abre la Despensa (`abrir`) y escribe el panel del lazo, como mucho cada 6 h: «Homúnculo: intimidad 456/1000 (Neutro), Leal en
     ~3,5 h de juego, comida para ~12 h…»;
  2. **saca lo que piden las misiones** y está guardado pero no en la mochila. Guardado, la misión no lo cuenta;
  3. **guarda la comida del homúnculo que sobra**: deja en la mochila 10 y lo que piden las misiones. Las 10 son para preparar a mano
     la Ração Alquímica, que pide una de cada comida en la mochila. Guarda hasta lo que entra, y nada si sobran menos de 10;
  4. si la comida alcanza para menos de 2 h, avisa una vez cada 6 h. Sin comida y con mucha hambre, el bot del juego manda al
     homúnculo a descansar;
  5. cierra la Despensa (`fechar`).
- **Un pedido a la vez**, como la ventana del juego. Espera la respuesta hasta 10 s; sin respuesta o con un «no», cierra y vuelve en
  30 min. Como mucho 4 pedidos por vuelta, y nunca dos veces el mismo, aunque la mochila tarde en enterarse.
- **Lo que no toca:** las otras comidas (sirven para preparar la Ração Alquímica) y la Ração Alquímica misma (la alimentación
  automática solo la come con su casilla marcada).
- **Lo que dice:** «Despensa del homúnculo: guardé 190 Ración para Bichito; ahí no pesan (en la mochila dejo 10 y lo que piden las
  misiones). Ahora tiene 220/1000.»

### Lo que hay que saber

- **No compra comida:** la app nunca la compró. Si avisa que queda poca, hay que comprarla a mano. La Ração para Bichinho está en la
  plaza de Prontera (1.000 z). La Garleta, el Scell y el Zargônio, en Juno (Mercader de Herramientas) y en los interiores de Geffen
  (Negociante) y de Lighthalzen (Mercader).
- No se probó en vivo: el protocolo sale del cliente del juego (`criarDespensa` y `lerDespensa`) y de la página del Bot de la wiki.

### Comprobado

- `DespensaTest` (11 pruebas):
  - el estado como lo lee el cliente, con y sin homúnculo, ya Leal, el resultado de guardar y sacar, y lo que no vale;
  - los pedidos como la ventana, y el del estado de las habilidades (2 bytes);
  - cuánto guarda: de 200 deja 10; con una misión que pide 50, deja 60; solo lo que entra; nada si sobran menos de 10, con la
    Despensa llena, sin homúnculo o con una comida que no admite;
  - cuánto saca: lo que falta para las misiones, hasta lo guardado;
  - el anuncio, también en pedazos; un pedazo fuera de orden corta la secuencia;
  - en la sesión, un Alquimista: pide el anuncio con la conexión estable, abre, saca 20 Garletas para una misión, guarda 190, cierra
    y vuelve a los 30 min;
  - sin anuncio no abre, y lo vuelve a preguntar en otro servidor de mapa. Si no contesta en 10 s, cierra y avisa;
  - con poca comida, avisa; otra clase no pide nada.
- El núcleo, en verde: 892 pruebas. La app, en «Pruebas».

## La subida gratis de la Torre sem Fim (v1.222, 13-dic-2026)

**Pedido** (Angel): «4», el mismo de la v1.219. Esta versión trae «la subida semanal gratis de la Torre», la última de las cuatro.

### Qué es (juego, 11-dic)

- 50 pisos en un grupo de **exactamente 4**, de nivel 50 o más y de **4 líneas de clase distintas** («Uma classe por grupo»: la
  transclase, el montado y el bebé repiten; Cavaleiro y Templário son distintas). Los 4 tienen que estar en Alberta, con el Guardião
  da Torre. El viaje es gratis desde la pestaña Instâncias.
- Cada personaje tiene **1 entrada gratis por semana**, que vuelve el lunes a las 00:00 de Brasilia. Con ella se empieza siempre en
  el piso 1, con el nivel de amenaza 0.
- Lo que cuesta, y la app **nunca** usa:
  - los Tickets da Torre (RO Cash, hasta 2 entradas más por semana);
  - los niveles de amenaza 1 a 5 (de 50 a 250 millones de zeny por jugador, sin devolución);
  - saltar pisos (con ticket y 5 o 10 millones).
- Adentro:
  - el piso se pasa matando todos los monstruos, y a los 5 s el grupo sube solo;
  - hay 12 min por piso (si se acaban, el piso empieza de nuevo) y 4 h para toda la subida;
  - quien cae no vuelve al punto de guardado: espera a que lo levanten o a que termine el piso;
  - no hay teletransporte, Asa de Mosca ni Dormir, y el grupo queda trabado;
  - si se cae la conexión, al volver aparece en el piso del grupo.
- Premios:
  - la primera vez en los pisos 5, 10… 50, un premio para siempre, que hay que reclamar;
  - en los pisos 30, 40 y 50, cada semana, el Baú do Topo (si no se reclama, llega por correo el lunes).
- No se entra de 05:00 a 09:00 de Brasilia, por el Server Save.

### Qué cambia

- **Quién:** los 4 personajes de un grupo del juego cuyo líder es la principal o un acompañante, los 4 cazando en la app. Un líder
  fuera de la app (el navegador) no la inicia.
- **El interruptor:** «Subir la Torre sem Fim (gratis)», en Bot › Lo que hace la app, va al lado de las praças. Está encendido de
  entrada y «Todo automático» también lo enciende. Al apagarlo, quien va de camino vuelve a cazar y quien ya está adentro termina la
  subida.
- **Cada hora, el líder revisa lo que sabe la app:**
  - el grupo tiene 4 y todos están conectados;
  - los otros 3 están en la app y libres (cazando, sin mandado, viaje, muerte ni config a medias);
  - todos tienen nivel 50 o más y son de 4 líneas distintas;
  - la hora: no empieza de 01:00 a 09:00 de Brasilia, porque una subida dura hasta 4 h y a las 05:00 cierra el Server Save.

  Si falta algo, lo dice, el mismo aviso como mucho cada 6 h: «Torre sem Fim: no subo ahora: Sombra no está cazando en la app ahora
  (o tiene apagada la Torre).»
- **Después pregunta al juego desde donde caza** (`abrir`):
  - si alguno ya no tiene la entrada gratis, la semana queda hecha y no vuelve a preguntar hasta el lunes;
  - si los 4 pueden, van (de lejos no cuenta que no estén en Alberta);
  - si el juego no muestra la ventana de lejos en 1 min, van igual a Alberta a verla con el Guardião, como mucho una vez al día.
- **El viaje:**
  - cada uno pausa el bot, pide el viaje con el Guardião (`{acao:"torre", passo:"ir"}`) y, al llegar a Alberta, avisa que llegó
    (`chegou`);
  - los otros 3 toman el plan del líder en su tic;
  - si alguno no queda libre en 1 min, avisa y el líder la cancela.
- **El líder inicia** cuando la ventana muestra a los 4 en Alberta, con la entrada gratis y sin otros motivos: `iniciar` con nivel 0
  desde el piso 1 (la app no tiene otra forma de iniciar). Espera hasta 3 min a que lleguen, y abre la ventana cada 15 s.
- **La confirmación:** cada uno la acepta una vez, y solo si dice nivel 0, piso 1, gratis y 0 zeny. Cualquier otra la rechaza
  (`aceita: false`) y cancela la subida: los 4 vuelven a cazar.
- **Adentro:**
  - el bot va encendido (si lo apagaste tú, no);
  - la config va sin monstruos ignorados, porque uno ignorado dejaría el piso sin terminar; al volver, vuelve la de antes;
  - quien cae espera, sin pedir volver al punto de guardado;
  - no viaja (el viaje que pida el piloto espera) y no toca el grupo (solo pide su estado).

  Sale (`sair`) cuando:
  - terminó la subida (`resumo`) y en 70 s no salió;
  - lleva 30 min en el mismo piso;
  - lleva 10 min sin matar nada, si el servidor no manda los pisos;
  - pasaron 4 h 10 min.
- **Al salir:** abre la ventana y reclama los hitos alcanzados (`torre-resgatar-todos`) y cada Baú do Topo ganado
  (`torre-resgatar-bau`). Con la mochila llena, quedan para la próxima. Después vuelve a cazar donde estaba.
- **La semana hecha** se guarda: tras reiniciarse, la app no vuelve a Alberta. Si no subieron, el líder espera 6, 12 y 24 h antes de
  intentarlo otra vez; si se cortó la conexión antes de entrar, 10 min.
- **Si se reconecta adentro**, o se reinicia la app a mitad de la subida, la sigue y al terminar vuelve a donde cazaba.
- **Lo que dice:**
  - «Torre sem Fim: los 4 tienen la entrada gratis de la semana; vamos a Alberta a subir (nivel de amenaza 0, sin pagar nada).»
  - «Torre: piso 2 (vivos 4/4).»
  - «Torre: terminó la subida (se acabaron las 4 h): piso 12 en 4:00:00, 2 MVP, ¡récord personal!; títulos: Recruta da Torre.»
  - «Torre: reclamé los premios de los pisos 5, 10.»

### Lo que hay que saber

- **No se probó en vivo.** El protocolo sale del cliente del juego (RAGIDLE_TORRE, CZ 4130 y ZC 4131: `lerMensagemDaTorre`, los
  `pedidoDe*` y `lerTrilha`) y de la página de la Torre en la wiki.
- No se sabe si el juego muestra la ventana lejos del Guardião. Si no la muestra, la app va a Alberta a verla, una vez al día.
- Depende de lo que diga el servidor de cada uno (`motivos`): cualquier motivo que no sea estar lejos frena la subida.
- **Subir no garantiza pasar muchos pisos:** lo hace el bot del juego con la config de cada uno. Si cae el grupo entero, el piso
  empieza de nuevo; a los 30 min en el mismo piso, la app sale. La entrada de la semana igual se gasta, y los hitos alcanzados quedan.
- La app no muestra la Torre en el panel de cada personaje: lo que pasa sale en el registro.

### Comprobado

- `TorreTest` (17 pruebas):
  - la ventana como la lee el cliente (los 4, los lugares de la hora pico, los premios y las clases repetidas), lo que no vale y los
    pedidos;
  - las líneas de clase como `PPe` del cliente, la semana que cambia el lunes a las 00:00 de Brasilia y las horas del Server Save
    (también las que mande el servidor);
  - cuándo sube y cuándo no, con cada motivo. La semana queda hecha solo sin la entrada gratis, no si alguien está desconectado;
  - solo acepta la confirmación gratis: no con ticket, zeny, nivel 1 ni otro piso. Los premios por reclamar, y lo que revisa la app
    antes de preguntar;
  - las 4 sesiones juntas:
    - preguntan de lejos, viajan, esperan al que falta e inician con nivel 0 desde el piso 1;
    - aceptan una vez y entran con el bot, sin monstruos ignorados;
    - el líder cae sin pedir volver al punto de guardado;
    - salen, reclaman los hitos, vuelven a cazar con su config, y la semana queda hecha;
  - la confirmación que cobra se rechaza y todos vuelven. Sin la entrada gratis, nada hasta el lunes;
  - fuera de hora, o con uno que apagó la Torre, no pregunta. Al apagarla, quien va de camino vuelve;
  - si se reconecta adentro, la sigue. Si uno no puede ir, el líder la cancela.
- El núcleo, en verde: 909 pruebas. La app, en «Pruebas».

---

## Las runas con el motor y «Farmear el equipo» (v1.223, 13-dic-2026)

**Pedido** (Angel): «Si haz estos arreglos y lo anterior, que el farmeo tenga opcion de farmear en grupo o solo, (el sacerdote si debe
acompañar a un miembro)», y después «Al terminar haz merge». Lo pedido sale del estudio `FARMEO_DE_EQUIPO.md`:
- «estos arreglos»: los dos primeros puntos de las runas (sección 9.7): anotar las de cada pieza que cae y valorarlas con el motor,
  también las de SP;
- «lo anterior»: el error de las cartas (sección 6) y el interruptor para farmear el equipo (sección 5.2), apagado de fábrica;
- lo nuevo: el farmeo, en grupo o cada uno solo, y el Sacerdote siempre con alguien.

### Qué cambia

**1. La chance de las cartas** (sección 6 del estudio)
- La carta de un monstruo común cae 1 de cada 20.000 abates (0,5 por cada 10.000), como dice la wiki. Los datos la guardan con 1 por
  cada 10.000: el 0,5 redondeado, o la tasa estimada. La app la contaba el doble en:
  - las horas de farmeo del Asesor;
  - la meta «Objeto» de la pestaña Cazar (los objetos por hora del motor);
  - el «uno cada…» de la guía de la build y el «Dónde cae» de cada carta;
  - las chances del Codex del servidor.
- Ahora todos usan `DatosDelJuego.chancePorAbate`: la carta con 1 de un monstruo que no es jefe cuenta 0,5, la tasa del Álbum
  (`PilotoDeCartas.TASA_CARTA_COMUN`). Las de los jefes, lo que no es carta y las tasas publicadas no cambian.

**2. Las runas de SP cuentan en el motor** (sección 9.7, punto 2)
- **Lo puesto** (`Efectos.de`) suma lo de las runas que el servidor no muestra en los números del personaje (`Runas.efectos`):
  - la Recuperação de SP;
  - el Custo de SP y la Conjuração, hasta −30 % entre todas, como el motor del juego (`Runas.conTope`);
  - la espera tras lanzar, el daño crítico y a distancia, y la curación.
- **La recuperación natural de SP** multiplica Magnificat por la Recuperação de SP del equipo, sus cartas y sus runas
  (`Luchador.multRegenSp`, el `bSPrecovRate` del juego). Antes la del equipo no contaba: una Lendária de +50 % no cambiaba nada.
- **Al probar una pieza** (`Proyeccion.conPieza`) también cambia el SP máximo, el fijo y el %, de la pieza y de sus runas
  (`Luchador.spMaxExtra`). Antes no cambiaba.

**3. Lo que vale cada runa, medido con el motor** (sección 9.3)
- **Cómo se mide** (`PesosDeRunas.medir`):
  - para cada personaje, en su mapa, con sus habilidades y su SP: cuánto sube su EXP por hora una Lendária de cada uno de los 13
    efectos, con el valor del medio de la wiki;
  - un 1 % de EXP por hora vale 1, como un punto de DEF en el valor de las piezas;
  - en el grupo cuenta su parte de la EXP del grupo, repartida entre los que pegan. El que caza solo, o farmea su zona, cuenta entero.
- **La defensa:**
  - la Defesa, la Esquiva, el HP y la Defesa mágica casi no cambian la EXP;
  - valen lo de siempre para quien recibe los golpes (el tanque, o el que caza solo) y la cuarta parte para los demás.
- **El que solo apoya:** el motor no mide sus curas. Lleva pesos fijos que suben lo del SP (`PesosDeRunas.deApoyo`).
- **Cuándo se mide:** al revisar el equipo. Lo medido se guarda hasta 30 min, mientras no cambien lo puesto, el nivel, el mapa, el SP,
  las habilidades ni su papel en el grupo.
- **Para qué se usa:**
  - **qué copia probar:** el Director de equipo compara el ATK o la DEF que da el refino y las runas con sus pesos (`valorDeCopia`).
    Así, una copia +0 con una Lendária de Recuperação de SP puede ganarle a la puesta +4. Después, el motor decide si se la pone,
    con la pieza entera;
  - **qué se vende:** `Sobrante` y la guía de la build valoran las runas con los mismos pesos;
  - **el informe del equipo** dice: «Lo que vale una runa Legendaria (% de EXP por hora del grupo; la defensa, en DEF): Recuperação
    de SP +50 %: 5,0 · …».
- Sin medir todavía, o con un efecto que no se midió, se usan los pesos fijos de siempre.

**4. Las runas de cada pieza que cae** (secciones 9.2 y 9.7, punto 1)
- **Qué se anota** (`RegistroDeRunas`, hasta 8.000 piezas): cada pieza de equipo que recoge cazando cualquiera de los personajes, con
  - sus runas;
  - el mapa y la clase de quien la recogió;
  - si es arma, y su ranura.
- **Se guarda** con el historial de combate, como mucho cada 5 min, y sigue después de reiniciar la app.
- **Avanzado › Diagnóstico**, panel «RUNAS · LO QUE VALEN PARA CADA UNO Y LO QUE CAE», muestra:
  - de cada personaje, las 4 runas Legendarias que más le valen;
  - cuántas piezas cayeron y cuántas runas trae cada una;
  - qué tan seguido sale cada rareza, y cada efecto en armas y en lo demás;
  - las Legendarias vistas, con sus valores;
  - con pocas runas, cuánto puede alejarse cada % del real.
- No cambia cómo cazan.

**5. «Farmear el equipo»** (sección 5.2, con lo que pidió Angel)
- **El interruptor:** es nuevo, en Bot › Lo que hace la app, y viene **apagado**. Las salidas cuestan EXP, así que «Todo automático»
  no lo enciende y lo deja fuera de su cuenta: «Todo automático» se ve encendido aunque este esté apagado. Apagar «Todo automático»
  sí lo apaga.
- **Sus opciones,** debajo del interruptor encendido:
  - «En grupo» (de fábrica) o «Cada uno solo»;
  - el tope por día: 30 min, 1 h (de fábrica), 2 h o 4 h. Cuenta el tiempo con el líder en el mapa de la salida.
- **La lista de cada uno:** las piezas de la fase de su build que no tiene y caen de monstruos, las que su guía marca «cae». Las cartas
  no van.
- **El mapa** se elige entre los mapas donde cae alguna. Tiene que estar abierto para todos (cuenta el nivel más bajo) y el grupo tiene
  que aguantar ahí (riesgo hasta «con pociones»). Se elige el que más piezas útiles da por hora a los que las necesitan.
  - Se revisa cada 15 min y al cambiar las opciones; lo que ya cayó sale de la lista.
  - Solo cambia de mapa si otro da al menos 1,5 veces más.
  - Si ningún mapa da una pieza cada 5 h, no sale.
- **«En grupo»:**
  - van todos juntos detrás del líder y cazan solo a los monstruos que sueltan las piezas, con el mismo filtro del farmeo de cartas;
  - siguen las curas y el tanque;
  - el botín, con tu regla: en bolsa común, cada pieza le toca a uno del grupo por turnos.
- **«Cada uno solo»:**
  - farmea su zona del mapa, con «Farmar por conta própria», quien cumple las tres cosas:
    - tiene ahí alguna pieza de su lista;
    - aguanta solo, con riesgo hasta «con pociones»;
    - su bot ofrece ese modo (`capacidades.farmarPorConta`).

    Caza su zona entera, con lo que ignora siempre;
  - **el líder nunca se separa:** lleva al grupo;
  - **el Sacerdote siempre acompaña a alguien:** sigue al líder, como el que solo apoya. Si el Sacerdote es el líder, se queda con él
    el tanque, o el de más HP;
  - los demás siguen al líder y cazan el mapa entero;
  - mientras dura, el botín pasa a «Quem pega, fica»: lo que cae en la zona de cada uno es suyo;
  - si en ese mapa nadie aguanta solo, la salida es «En grupo».
- **El viaje:**
  - es el del farmeo de cartas, y hasta que el líder llega al mapa, todos lo siguen;
  - si el líder sale del mapa más de 3 min (la Torre, una praça), vuelven a seguirlo. Un mandado corto (la tienda, el refino) no
    los junta;
  - si en 3 viajes no llega, ese mapa queda descartado y se elige otro.
- **El «No grupo» de cada bot** (`modoNoGrupo`):
  - con el interruptor encendido, la app pone «farmar» solo al que farmea su zona, y solo cuando el líder ya llegó. A los demás les
    pone «seguir»;
  - el juego lo vuelve a «seguir» cada vez que alguien entra a un grupo, así que la app lo revisa en cada vuelta, como mucho una vez
    cada 30 s. Si el servidor no lo conserva tras 3 pedidos seguidos, deja de insistir y lo dice: «[X] Equipo: su bot no se queda con
    «Farmar por conta própria» (lo pedí 3 veces); dejo de insistir.»;
  - al líder no lo toca;
  - con el interruptor apagado, solo devuelve a «seguir» a quien ella había pasado a «farmar».
- **Mientras dura:**
  - las cartas y el pase esperan;
  - el autopiloto no cambia el mapa («Mapa: convendría …, pero «Farmear el equipo» está en una salida (…)»).
- **Al terminar** (se acabó el tope del día, lo apagaste, no quedan piezas que farmear o la principal está en el grupo de otro líder):
  - todos vuelven a seguir al líder;
  - el botín vuelve a tu regla, y lo ignorado, a lo de antes;
  - el autopiloto vuelve a elegir el mapa.
- **Cuando cae una pieza**, pasa lo de siempre: se la pone a quien le sirve, con sus runas, y lo que sobra se vende.
- **Lo que dice:**
  - «Equipo: salgo a Monte Mjolnir (1) · cada uno en su zona: Redingo · SarenixX va con KnightSkuner · Redingo: Sandálias [1] (una
    cada 32 min) · … (≈ 3,87 piezas por hora entre todos; quedan 60 min de hoy).»
  - «[Redingo] Equipo: farmea su zona del mapa («Farmar por conta própria»).» y, al terminar, «… vuelve a seguir al líder («Seguir o
    líder»).»
  - «Equipo: termina la salida a Monte Mjolnir (1): se acabó el tope de hoy (1 h).»
  - En Avanzado › Autopiloto, en el panel del pase:
    - durante una salida, «Ahora, el equipo: …»;
    - con el interruptor encendido y sin salida, «Farmear el equipo: …» y el porqué.

    En el resumen del registro sale como «Equipo: …».

### Lo que hay que saber

- **No se probó en vivo.** `modoNoGrupo` y `capacidades.farmarPorConta` salen del cliente del juego (NOVEDADES_WIKI, sección 14).
- **No se sabe qué tan grande es la zona de cada uno.** Las piezas por hora de quien farmea solo suponen que caza su zona como cazaría
  el mapa entero.
- **Las salidas cuestan EXP:** en los mapas fáciles se sube mucho menos. Por eso tienen tope por día y el interruptor viene apagado
  (v1.162: «que siempre anden en grupo»).
- **En «Cada uno solo», «Quem pega, fica» vale para todo el grupo,** también para los que van con el líder.
- **Un MVP o la Torre no cortan la salida.** El líder va, y si pasa más de 3 min fuera del mapa, todos vuelven a seguirlo. Un
  acompañante que está en un mandado mantiene su modo hasta volver.
- **Con pocas piezas, lo medido de las runas cambia mucho:** con 100 runas, cada % puede estar hasta 10 puntos lejos del real.
- **Lo que vale cada runa sale del modelo de la app** (`MotorDeCaza`), no de una medición.

### Comprobado

- `MotorDeCazaTest`:
  - la carta de un monstruo común cae al 0,005 %, no al doble;
  - las de los jefes, lo que no es carta y las tasas publicadas no cambian;
  - en el Campo 01, la Carta Lunático por hora es 0,5/12 de la Nariz de Payaso.
- `RunasConMotorTest` (6 pruebas):
  - las runas que el servidor no muestra entran en los efectos de lo puesto, con el tope del 30 %;
  - probar una pieza con runas de SP cambia el SP máximo, su recuperación y su costo;
  - a KnightSkuner, la Recuperação de SP le vale más que la Defesa; al tanque, la Defesa le vale lo de siempre;
  - con pesos medidos, las runas valen lo medido; lo que no se midió, lo de siempre;
  - una copia +0 con una Lendária de Recuperação de SP le gana a la puesta +4 si el motor lo dice;
  - los pesos se guardan mientras no cambie lo puesto, y el que solo apoya sube lo del SP.
- `RegistroDeRunasTest` (2 pruebas):
  - anota solo el equipo, lo guarda y lo resume;
  - sin piezas, lo dice.
- `PlanDeFarmeoTest` (5 pruebas):
  - la lista de cada uno: las Sandálias[1] para el Caballero; el Solidéu[1] y el Manto Sagrado[1] para el Sacerdote; si ya está en la
    mochila, no va;
  - «En grupo»: van todos juntos y cazan solo a los monstruos de las piezas;
  - «Cada uno solo», en el Monte Mjolnir (1):
    - farmea Redingo, y el líder no;
    - el Sacerdote va con el líder;
    - sin «Farmar» en el bot, no farmea nadie;
    - donde nadie aguanta solo, salen en grupo;
  - si el Sacerdote es el líder, se queda con él el tanque;
  - el modo de cada bot, el tope del día, la config del bot (`modoNoGrupo`), la diferencia que ve el rol y lo que manda el servidor.
- `AppRealTest`:
  - el interruptor nuevo va último y «Todo automático» no lo enciende;
  - «Todo automático» sigue encendido con él apagado, y al apagarse lo apaga;
  - sus opciones se guardan y se aplican.
- El núcleo, en verde: 923 pruebas. La app, en «Pruebas».

## La lista completa de cada uno (v1.224, 13-dic-2026)

**Pedido** (Angel): «Haz la 6, detallalo e investiga bien para que funcione perfecto». La 6 de las mejoras que propuse después de la
v1.223: completar la lista de lo que farmea cada uno. «Que funcione perfecto» es la cadena entera: la lista → la salida → cae → la guía
se la pone → la carta se encaja → no se vende.

### Qué cambia

**1. La lista de cada uno** (`EquipoDeBuild.paraFarmear`; `PlanDeFarmeo.piezas` la usa)
- **Antes:** solo lo que la guía de la build marcaba «cae». Casi nunca salía nada: la guía compra la alternativa de la plaza de Prontera,
  y la pieza que solo cae quedaba fuera.
- **Ahora,** por cada ranura de la fase, las piezas de la build que:
  - no tiene;
  - no se venden en la plaza de Prontera y caen de algún monstruo;
  - la guía se pondría si cayeran: rinden más que lo mejor que lleva, tiene o compraría para esa ranura.
- **También entran:**
  - las de una fase siguiente que ya se puede poner (las Botas de Vidar al 66, de la fase final);
  - las alternativas con encaje, solo si ya tiene la carta (el Solideo [1] con la Carta Sauce Anciano). El encaje vacío no cuenta: no
    se farmea una pieza por una ranura sin carta;
  - el arma principal de la fase, para quien no simula su arma (el que apoya o pega con magia): el Princípios da Magia del Sacerdote.
- **No entran:** lo que se compra, lo que no cae, lo que no mejora nada y la ranura con una pieza de fuera de la build que tiene cartas
  (la guía la deja).
- **Cada pieza dice por qué:** «con la Carta Raydric que ya tienes, rinde más que Manteau (puesta)».

**2. La guía se pone lo que cayó** (`EquipoDeBuild.revisar`)
- **Antes:** con una pieza de la build puesta, no la cambiaba nunca por otra de la build. Lo que caía se quedaba en la mochila.
- **Ahora** compara las piezas de la build entre sí (`Valoracion`):
  - lo que rinde cada una: con su refino, sus runas, sus cartas encajadas y las de la build que recibiría;
  - la preferencia de la build (`PREFERENCIA`): el orden de su lista, como un punto de DEF entre la primera y la última.
- **Así cambia:**
  - a la que cayó y rinde más (las Botas de Vidar sobre las Botas +7);
  - a la que recibe una carta que ya tiene (el Solideo [1] con la Sauce Anciano sobre el Solideo);
  - si rinden casi igual, a la que la build pone antes (la Maçã de Guilherme Tell sobre el Turbante a +0, no sobre uno refinado).
- **Una pieza con cartas, o de una fase siguiente,** solo se cambia por una que rinda más sin contar el orden de la lista. Encajada, la
  carta no sale. La Cota de Malla [1] que farmeó al 12 no se cambia al 35 por la Cota de Malla, que rinde igual.

**3. Las compras siguen el orden de la build**
- **Con una pieza de la build puesta,** la guía compra otra de la plaza solo si cumple las dos cosas:
  - la fase la pone antes que la puesta;
  - rinde más de verdad, a +0 y sin runas.
- **Ejemplos:**
  - el Caballero cambia al 35 los Zapatos por las Botas (no si los Zapatos están a +5);
  - al 20 no compra las Botas (36.000 z): la fase del Inicio pide Sandalias o Zapatos, y las Botas son desde el 30;
  - el Monje lleva el Sombrero del 10 al 26 y compra el Solideo al 27, cuando la build lo pone primero.
- **Lo que ya no se compra:**
  - una pieza con encaje sin su carta, para una ranura vacía. Sin la Espora, el Rosario; con ella, el Cinturón [1]. Antes compraba el
    Cinturón [1] y enseguida lo cambiaba por un Rosario: 40.000 z perdidos;
  - lo que solo gana por el orden de la lista:
    - 64.000 z en el Manteau, mientras el Manteau [1] que farmeó espera la Carta Raydric;
    - 108.000 z en el Manto Sagrado, para cambiar el Manto Sagrado [1].

  El orden de la lista solo decide una compra si la nueva recibe ahora una carta que ya tiene: el Cinturón [1] con la Zerom frente al
  Rosario.

**4. Los accesorios**
- **Cada lugar con su lista:** el Asesino lleva el Broche [1] solo, y el Broche o el Rosario. Un Rosario que cae va al lugar libre, no
  al del Broche [1].
- **Da lo mismo en qué lugar está cada uno (8 o 128).** Los accesorios puestos se emparejan con las piezas de la fase: las más piezas
  posibles con uno de su lista y, entre esas, cada uno donde la lista lo pone antes. Antes la primera pieza tomaba el primero de su lista:
  - el Caballero al 34 con el Cinturón [1] y el Rosario (las dos listas llevan el Cinturón [1]; el Rosario, solo la primera) compraba
    otro Rosario (30.000 z) o no, según cuál estuviera a la izquierda;
  - con unos Guantes y un Rosario puestos, el Broche [1] se quedaba con el Rosario y la otra pieza compraba otro Rosario.
- **Un accesorio de una fase siguiente va con la pieza de la que viene.** El Brinco del Alquimista al 28 (la fase del 46 lo pone con el
  Anillo) queda en el lugar del Anillo o el Cinturón [1], y el Broche [1] de la mochila va a la ranura libre. Antes compraba un Cinturón
  [1] (40.000 z) que el Broche [1] sacaba enseguida.
- **Una carta, un dueño:**
  - con dos Cinturones [1] puestos y una sola Espora, la Espora es de uno. El otro se compara sin ella y deja su lugar al Rosario;
  - en el mismo viaje, tampoco: con una sola Carta Zerom no se compran dos Cinturones [1] contando la misma carta;
  - la carta va primero en la pieza que la build pone antes en su lista (`Encaje.orden`; la guía cuenta igual). Antes iba en la primera
    de la mochila: el Superaprendiz al 75, con el Cinturón [1] antes que el Broche [1], compraba el Brazalete de Aprendiz [1] para
    recibir la carta, y la carta se encajaba después en el Broche [1].
- **La ranura libre, para la pieza que más rinde.** El Bardo al 28 compraba en el mismo viaje el Cinturón [1] para la libre (sin la
  Zerom rinde 0,5) y un Rosario para el lugar del Broche [1]; el Rosario iba a la libre y el Cinturón [1] quedaba en la mochila. Ahora
  el Rosario va a la libre y el Broche [1] se queda hasta que caigan los Guantes o llegue la carta.
- **No compra lo que otro lugar deja libre.** El Herrero al 28, con los Guantes, la Carta Tarou y una ranura libre, compraba un Cinturón
  [1] para cambiar los Guantes (por la carta) y otro para la libre; los Guantes pasaban a la libre y el segundo Cinturón [1] quedaba en la
  mochila. Ahora compra uno y los Guantes pasan a la libre.
- **Lo de la mochila que sirve a los dos lugares va al que más gana.** El Ninja al 72, con el Broche [1] y la Carta Kukre en un lugar y
  el Broche en el otro, se pone el Anillo Elemental Menor que cayó en lugar del Broche. Antes lo ponía en lugar del primero y la carta
  volvía a la mochila.
- **Un accesorio de las dos listas cambia de pieza si así se pone algo gratis.** El Ninja con el Anillo Elemental Menor y el Broche
  puestos, y el Broche [1] con la Carta Kukre en la mochila, se pone el Broche [1] en lugar del Broche (SP +10 más) y encaja la carta. Antes
  se quedaba todo como estaba. Solo si lo que queda puesto rinde más, no por el orden de las listas.

**5. Las cartas** (`Encaje`)
- **Antes:** solo en la pieza principal, si era la misma en todas las fases siguientes.
- **Ahora también en una alternativa** (las Sandalias [1] para la Eggyra, el Manteau [1] para la Raydric), si cumple las dos cosas:
  - está en la lista de esta fase y de todas las siguientes que piden esa ranura (`Encaje.definitivas`);
  - la guía se queda con ella: no la va a cambiar, ni a preparar otra para cambiarla, ni a comprar otra mejor para esa ranura. Con la
    duda, la carta espera.
- **El arma y la munición,** como antes: solo la principal.
- **Una carta de la build nunca resta en la cuenta** (`valorDeCarta` ≥ 0). La Carta Obispo Decadente (ATK mágico +10 %, SP −50 %)
  valía −20. La guía le sacaba al Superaprendiz los Zapatos del Aprendiz [1] que la build pone para ella, y la carta no se encajaba
  nunca. Lo que da para pegar (el ATK mágico %, el daño contra una raza) la cuenta no lo mide: esas cartas las elige la build.

**6. El arma principal del que apoya** (`DirectorDeEquipo.armaPrincipal`)
- **Ahora:** el Princípios da Magia [2] que cayó se pone en lugar del Bastón del Superviviente o el Cetro [1], que la build pone
  detrás.
- **Antes:** el Director no lo elegía, porque es de otro tipo y el Bastón trae HP +300.
- **Condiciones:** lo puesto tiene que ser otra arma de la lista de la fase, sin cartas. Un arma de fuera de la lista (la del Eden) la
  sigue decidiendo el Director como antes. Con la principal puesta, no vuelve a una de más atrás.

**7. Los textos**
- Al empezar una salida: «Equipo: por qué esas piezas — Apoyo: Botas de Vidar (rinde más que Zapatos (puesta)); …».
- Sin salida, por qué:
  - «Por farmear: … Pero ningún mapa donde caen deja al grupo a salvo…»;
  - o «Nadie tiene piezas de la build por farmear: lo que le falta a cada uno se compra en la plaza de Prontera, ya lo tiene o no rinde
    más que lo que lleva…».

### Lo que hay que saber

- **La cuenta vale cada atributo como un punto de DEF.** Cuando dos piezas casi empatan, decide el orden de la build:
  - el Sacerdote puede quedarse con dos Rosarios sin usar la Espora (Cinturón [1] + Espora rinde lo mismo que el Rosario);
  - el Cazador DEX se queda con dos Rosarios y no usa la Carta Zerom, aunque para él DES +3 vale más.
- **Una carta puede quedar en una pieza que después se cambia.** Pasa si cae otra que rinde más. Encajada, la carta no sale:
  - la Cota de Malla [1] con la PecoPeco sale por la Armadura de Goibne (14 frente a 13,5);
  - el Ninja, con el segundo Anillo Elemental Menor, deja en la mochila el Broche [1] con la Carta Kukre: todos los atributos +1 rinde
    más que AGI +2 y SP +10.
- **Una carta puede esperar para siempre:** el Asesino se queda con la Armadura de Goibne (14) y no con el Traje de Ladrón [1] con la
  PecoPeco (12,5 más el orden de la build).
- **Se farmean piezas de una fase siguiente** que ya se pueden poner (el Corsário y el Anillo Espiritual al 12). Si la salida conviene,
  lo deciden el mapa y el riesgo.
- **Cambios gratis entre fases:** por ejemplo, del Manto Sagrado [1] al Manto Sagrado y de vuelta. No cuestan zeny.
- **En grupo con «Bolsa comum», la pieza puede tocarle a otro** que no la usa. Es la mejora 3, que no se hizo.

### Comprobado

- `ListaCompletaV224Test` (16 pruebas, con las builds reales):
  - la lista del Sacerdote de apoyo, del Caballero y del Pistolero (lo que solo cae y rinde más; con la carta, la alternativa);
  - la guía se pone lo que cayó; una pieza con cartas se cambia solo por una que rinde más;
  - el Anillo Espiritual va en lugar de un Rosario, en su misma ranura;
  - las compras en el orden de la build (Botas al 35 y no al 20, el Solideo del Monje al 27, el Rosario o el Cinturón [1] según la
    Espora, el Manteau que no se compra);
  - los dos accesorios del Asesino, cada uno con lo suyo;
  - los mismos accesorios en el otro lugar dan lo mismo (el Caballero al 34; la carta del Superaprendiz al 75, en los dos lugares y en
    los dos órdenes de la mochila);
  - lo de la mochila que sirve a los dos accesorios va al lugar que más gana (el Anillo Elemental Menor del Ninja; el Broche [1] con la
    Kukre en lugar del Broche, y la carta se encaja); el Alquimista al 28 no compra el Cinturón [1];
  - la carta se encaja en la alternativa que la guía deja puesta, no en la que va a cambiar; encajada, la guía no vuelve a la otra;
  - la Carta Obispo Decadente no saca los Zapatos del Aprendiz [1] y se encaja en ellos;
  - el Sacerdote se pone el Princípios da Magia que cayó y no vuelve al Bastón;
  - lo que se farmea y lo que deja la guía no se vende;
  - la salida usa la lista completa y dice por qué.

  Cada una de las pruebas de los accesorios falla sin su arreglo.
- `RevisionV150Test`: con una sola carta para los accesorios no se compran dos Cinturones [1] en el mismo viaje (el Bardo al 30, con
  y sin la Zerom; el Templario con dos Rosarios y la Carta Louva-a-Dios). La de dos accesorios iguales pasa al Cazador DEX (dos
  Rosarios): el Bardo ahora compra el Rosario y el Cinturón [1], uno de cada.
- `EquipoDeBuildTest`: el viaje de compras del Pistolero al 27 lleva el Rosario y no el Cinturón [1] de 40.000 z (sin la Carta Zerom
  rinde 0,5).
- **Un recorrido de punta a punta de las 52 builds con equipo por fases** (estudio aparte, no queda en el repositorio):
  - **cómo:** del nivel 12 al 99, compra en un viaje todo lo que compra la guía (como la app), deja caer de a una lo que pide la lista y
    encaja las cartas de la fase;
  - **qué revisa:**
    - que la guía se ponga lo farmeado;
    - que nada vaya y vuelva;
    - que no compre algo que no se pone;
    - que no saque una pieza recién encajada;
    - que no deje una carta sin encajar teniendo la pieza para ella;
  - **resultado:** sin problemas, salvo la PecoPeco del Asesino de arriba. El recorrido encontró los errores que arregla esta versión:
    las compras fuera de orden, el Broche, una carta contada para dos accesorios, el Manteau y el Manto Sagrado, la Obispo Decadente y
    los Cinturones [1] que se compraban y no se ponían (el Bardo, el Herrero y el Alquimista al 28).
- **Los accesorios en los dos lugares** (otro estudio aparte): cada build y fase con dos accesorios, cada par de accesorios de sus
  listas puesto de las dos formas (8 y 128), sin nada más, con otra pieza de sus listas en la mochila y con la carta de la fase. Se deja
  que la guía cambie y encaje hasta que se queda quieta, y se comparan lo puesto, lo comprado y lo que se farmea. 7.014 casos: antes, 486
  daban distinto según el lugar; ahora, ninguno, y ninguno va y vuelve.
- El núcleo, en verde: 940 pruebas. La app, en «Pruebas».

## Las piezas y las cartas con el motor (v1.225, 13-dic-2026)

**Pedido** (Angel): «La 2 y 3», de las mejoras que propuse después de la v1.224. Esta versión es la 2: valorar las piezas como las runas,
con el motor. La 3 (la vista previa y el informe de cada salida) va en la siguiente.

### Qué cambia

**1. Lo que vale un punto de cada atributo, medido con el motor** (`PesosDeRunas.medir`)
- **Antes:** en el valor de una pieza (`EquipoDeBuild.valor`) un punto de cualquier atributo valía 1, como un punto de DEF, para todos.
  Al Cazador de DEX le valían lo mismo la DES, la SOR y la VIT.
- **Ahora** el Director mide, con las runas (v1.223), cada atributo: cuánto le sube a cada uno la EXP por hora, en su mapa, con sus
  habilidades y su SP, con 5, 10, 20 y 30 puntos de más. Cada atributo, con lo que sale de él (`Proyeccion.conAtributos`):
  - la FUE, la AGI, la DES, la INT y la SOR, como en las bendiciones (`Buffs.atributos`): el ATK, la precisión, la esquiva, la velocidad,
    el crítico y el ATK mágico;
  - la VIT, con su HP (+1 % por punto) y su defensa;
  - la INT, también con su SP (+1 % por punto).

  Un punto vale el promedio de lo que da con cada cantidad.
  - **Por qué el promedio:** el motor cuenta los golpes enteros para matar. Con una sola medida el resultado salta: al Caballero de
    nivel 50 de la prueba, +5 de FUE no le quitan ningún golpe (0 por punto) y +10 le quitan uno (0,75 por punto). Con el promedio,
    0,52.
  - **La VIT y la AGI** valen al menos lo que protegen: la VIT, 1 (el HP y la defensa, lo de siempre); la AGI, 0,3 (como la esquiva).
    Enteras para quien recibe los golpes, la cuarta parte para los demás.
  - **El que solo apoya** (el motor no mide sus curas): estimados con las mismas cuentas que sus runas (`PesosDeRunas.deApoyo`): INT
    0,6 (más SP, su recuperación y lo que cura), DES 0,25 (la conjuración), FUE y SOR 0,05; la VIT y la AGI, lo que protegen.
- **Ejemplos** (de las pruebas):
  - KnightSkuner al 70 (Caballero, en el grupo, detrás del tanque): INT 0,67 · STR 0,46 · DEX 0,31 · VIT 0,25 · AGI 0,08 · LUK 0,05.
    La INT le sostiene el SP de sus habilidades;
  - Redingo al 70 (Cruzado, el tanque): VIT 1,00 · STR 0,39 · INT 0,35 · AGI 0,30 · DEX 0,25 · LUK 0,04;
  - un Cazador de DEX al 50 en el Campo de Geffen 02: solo, DEX 1,32 · VIT 1,00 · INT 0,91 · AGI 0,30 · LUK 0,14 · STR 0,02; en el
    grupo, DEX 0,44 · INT 0,30 · VIT 0,25 …;
  - en las 52 builds, del 12 al 99: la FUE del Caballero, 0,52 a 0,58; la DES del Cazador, 1,0 a 1,65, y la del Pistolero, 1,0 a 2,2;
    la FUE del Asesino, 0,8 a 1,4.
- **Cuánto cuesta:** 24 corridas más del motor (6 atributos, 4 cantidades) cada vez que se mide, como mucho cada 30 min con lo mismo
  puesto. En la computadora de las pruebas, de 1 a 37 ms por personaje.

**2. Las piezas y las cartas valen eso** (`EquipoDeBuild.valor`, `valorDeCarta` y la `Valoracion` de la guía)
- **Cada bono** de una pieza o una carta vale lo medido para él. Lo que no se mide (la DEF mágica, el % de HP, la esquiva perfecta…)
  vale lo de siempre en puntos de su DEF.
- **Un punto de DEF** (`PerfilDeRunas.unidad`) vale lo medido de la Defesa: 1 para quien recibe los golpes, 0,25 para los demás. Valen
  eso:
  - la DEF de la pieza y su refino (0,7 por nivel, si no es arma);
  - cada encaje (0,5);
  - lo que una carta protege aparte (menos daño Neutro o de una raza);
  - la preferencia de la build entre sus piezas (`PREFERENCIA`).

  Antes, todo eso valía lo mismo para el tanque y para el que pega detrás.
- **El refino de un arma** vale el ATK que da (`Luchador.refinoArma`), con lo medido del ATK.
- **Los bonos con dos nombres:** la recuperación de SP y de HP y el daño crítico de las piezas y cartas («regenSp%», «regenHp%»,
  «danoCritico%») valen lo medido de las runas («spreg%», «hpreg%», «critDano%»; `Runas.alias`).
- **Las runas:** lo que no se midió de una runa vale lo de siempre en puntos de su DEF, como en las piezas (antes, lo de siempre
  entero).
- **Sin pesos medidos** (antes de la primera medición, o sin mapa), todo vale exactamente lo de antes.

**3. Dónde se usa**
- **El Director** mide y la guía de la build (`revisar`) usa lo recién medido en esa misma revisión. La app además lo guarda para la
  build de cada uno (`guardarPesos`). Con lo guardado valoran sus piezas:
  - el encaje de cartas (`Encaje`);
  - lo que se pone de la mochila;
  - la lista de «Farmear el equipo» (`paraFarmear`);
  - lo que se vende (`Sobrante`).

  Las pruebas no lo guardan: una no cambia lo que ve otra.
- **Lo que se vende** (`Sobrante`): sobra solo si sobra con lo medido **y** con la cuenta de siempre. Vender no tiene vuelta, y lo
  medido cambia con el mapa y el grupo: el que hoy no recibe los golpes puede cazar solo mañana. Unas Botas Negras (DEF 4, AGI +1) no se
  venden aunque, con una AGI medida en 0, rindan menos que las Botas puestas.
- **El informe del equipo** suma: «Lo que vale un punto de cada atributo de sus piezas y cartas (% de EXP por hora del grupo; la VIT y la
  AGI, al menos lo que protegen): DEX 0,44 · INT 0,30 · VIT 0,25 · …». Al que solo apoya: «(estimado: el motor no mide sus curas)».
- **Avanzado › Diagnóstico:** el panel pasa a «RUNAS Y ATRIBUTOS · LO QUE VALEN PARA CADA UNO Y LO QUE CAE», con una línea más por
  personaje: «KnightSkuner, un punto de: INT 0,67 · STR 0,46 · DEX 0,31 · VIT 0,25».

**4. Las compras: la pieza que recibe una carta que ya tiene** (`Valoracion.antesQue`)
- **Antes:** con una pieza de la build puesta, la guía compraba otra solo si la build la ponía antes (v1.224). El Cazador de DEX pone
  primero el Rosario y después el Cinturón [1]: con la Carta Zerom, el Cinturón [1] tenía que aparecer en la mochila.
- **Ahora** también se compra una que la build pone después, si cumple las tres cosas:
  - recibe ahora una carta de la build que ya tiene;
  - la puesta no tiene cartas;
  - rinde más de verdad, contando el orden de la build (`comprariaPara`).

  Con la cuenta fija, el Rosario sigue ganando (rinde lo mismo y la build lo pone primero): sin pesos medidos, no cambia nada.

**5. Los tres casos de la v1.224**
- **El Cazador de DEX** compra el Cinturón [1] (uno, para su carta), se lo pone en lugar de uno de sus dos Rosarios (LUK +2, DEF mágica
  +5) y encaja la Carta Zerom (DEX +3), solo y en el grupo. En el recorrido de las builds, al 35, cuando llega la carta.
- **El Sacerdote de apoyo** compra el Cinturón [1] y encaja la Carta Espora (VIT +2) en lugar del Rosario. Su build pone primero el
  Cinturón [1]: con la cuenta fija empataban y se quedaba el Rosario.
- **El Asesino se sigue quedando con la Armadura de Goibne** (DEF 7, VIT +2, HP +10 %) y no con el Traje de Ladrón [1] (DEF 6, AGI +1)
  con la PecoPeco (HP +10 %), aunque la build ponga primero el Traje. Para que ganara el Traje, un punto de AGI tendría que valer lo que
  1,5 de DEF: 1,5 cazando solo (le mide de 0,30 a 0,54) y 0,38 en el grupo (de 0,10 a 0,18). La carta espera.

**6. Un accesorio de la mochila para la ranura vacía** (`EquipoDeBuild.emparejar`; lo encontró el recorrido de las builds, también sin
pesos)
- **Antes:** el Ninja al 72, con el Anillo Elemental Menor puesto (de las dos listas de accesorios), la otra ranura vacía y el Broche [1]
  en la mochila, emparejaba el Anillo con la pieza del Broche [1]. La vacía esperaba un Broche que cayera: el Broche [1] no se ponía y la
  lista farmeaba el Broche.
- **Ahora,** si dos formas de emparejar empatan, gana la que deja sin pareja la pieza que se llena con lo de la mochila en una ranura
  vacía: el Anillo va con la pieza del Broche, y el Broche [1] a la vacía. La lista ya no pide el Broche, y sí otro Anillo (rinde más que
  el Broche [1]), que al caer se pone.
- **Sin ranura vacía no cambia nada:** lo que queda sin pareja va en lugar de uno de fuera de la build solo si rinde más, como antes. Que
  ahí decidiera la mochila (lo probé) hacía que la lista farmeara una pieza que la guía después no se ponía: el Asesino al 50, con el
  Rosario y los Guantes puestos y el Broche [1] en la mochila, farmeaba el Broche para el lugar de los Guantes y, con el Broche en la
  mochila, la guía volvía a emparejar los Guantes con la otra pieza.

### Lo que hay que saber

- **Lo que vale cada atributo sale del modelo de la app** (`MotorDeCaza`), no de una medición en el juego, como las runas.
- **Lo que no se mide vale lo de siempre:** la DEF mágica, el % de HP, la esquiva perfecta, el daño a distancia. Lo que da para pegar a
  una raza o un elemento lo siguen eligiendo las builds (las cartas de la build nunca restan).
- **Cambia con el mapa y el grupo:** lo medido de un mapa fácil vale poco (si de un golpe ya mata, la FUE no sube nada: el Monje al 66),
  y en el grupo, cada uno cuenta su parte. Por eso lo que se vende pide las dos cuentas.
- **Una carta puede esperar:** con lo medido, las Botas de Vidar le ganan a las Sandalias [1] con la Carta Sohee (el Cruzado de Crux
  Magnum, desde el 66) o con la Eggyra (el Caballero de Impacto de Tyr, en el grupo). La carta queda en la mochila mientras las Vidar
  rindan más.

### Comprobado

- `PesosDeAtributosV225Test` (11 pruebas, con las builds reales):
  - sin pesos medidos, las piezas y las cartas valen lo de siempre (todas las del juego);
  - lo que no se midió vale lo de siempre en puntos de su DEF (más de 300 piezas, las cartas, y cada runa con cada forma de pegar);
  - un punto de cada atributo con lo que sale de él;
  - cada atributo vale lo que mide el motor, y la VIT y la AGI al menos lo que protegen (KnightSkuner y Redingo);
  - al Cazador de DEX la Zerom en el Cinturón [1] le gana al Rosario (solo y en el grupo): se lo pone de la mochila o lo compra (uno), y
    la carta se encaja. Sin medir, no lo compra;
  - al Sacerdote de apoyo, la Espora en el Cinturón [1], también comprándolo;
  - al Asesino la Goibne le sigue ganando al Traje de Ladrón [1] con la PecoPeco;
  - lo que sobra solo con lo medido no se vende;
  - el Director usa lo medido en su revisión y solo lo guarda si la app lo pide;
  - con una ranura de accesorio vacía, lo de la mochila que le sirve va ahí y no se farmea otro (el Ninja, en los dos lugares);
  - sin ranura vacía, lo de la mochila no cambia con qué pieza va cada accesorio puesto (el Asesino con el Rosario y con el Anillo de
    Plata, en los dos lugares), y lo que se farmea se lo pone al caer.

  Las dos de los accesorios y la compra del Cazador fallan sin su arreglo.
- `RunasConMotorTest`: lo que no se midió de una runa vale lo de siempre en puntos de su DEF (a KnightSkuner, la cuarta parte).
- **El recorrido de las 52 builds** de la v1.224 (estudio aparte), del 12 al 99:
  - **sin pesos:** solo la PecoPeco del Asesino, del 58 al 99. El caso del Ninja al 72 ya no sale;
  - **con lo medido, cada uno solo:** también las Sandalias [1] con la Sohee del Cruzado de Crux Magnum (del 66 al 99);
  - **con lo medido, en el grupo:** también las Sandalias [1] con la Eggyra del Caballero de Impacto de Tyr (del 66 al 99).

  Las tres son cartas que esperan una pieza que rinde menos que la puesta, no errores.
- **Los accesorios en los dos lugares** (el estudio de la v1.224): de 7.014 casos, ninguno da distinto según el lugar.
- El núcleo, en verde: 951 pruebas. La app, en «Pruebas».

## La vista previa y el informe de cada salida (v1.226, 13-dic-2026)

**Pedido** (Angel): «La 2 y 3». Esta versión es la 3: ver lo que haría «Farmear el equipo» antes de encenderlo y, después de cada salida,
lo que dejó. El interruptor sigue apagado de fábrica (v1.162: «que siempre anden en grupo»).

### Qué cambia

**1. Lo que haría si lo enciendes** (`PlanDeFarmeo.vistaPrevia`)
- **Debajo de «Farmear el equipo»,** con el interruptor apagado:

  «Si lo enciendes, saldría a Depósito de la Fábrica de Juguetes · en grupo · KnightSkuner: Sandalias [1] (una cada 27 min) · Redingo:
  Sandalias [1] (una cada 27 min) · ≈ 4,44 piezas por hora entre todos (≈ 4,4 por día con 1 h al día) · la EXP del grupo, ≈ 157 k por
  hora mientras dura (cazando como ahora, ≈ 314 k: 50 % menos).»
- **Es la misma cuenta que al encenderlo** (`PlanDeFarmeo.elegir`), con las opciones elegidas: el mapa, en grupo o cada uno en su zona,
  qué busca cada uno y cada cuánto le cae, y las piezas por día con el tope.
- **Lo que cuesta:** la EXP base por hora del grupo mientras dura (`Salida.expHora`, nueva) frente a la del grupo en el mapa de ahora,
  con el mismo modelo (`CazaEnGrupo.rendimiento`). La de la salida:
  - en grupo, la del grupo cazando solo a los monstruos de las piezas;
  - cada uno en su zona, la de quien farmea solo y la del grupo que sigue al líder.
- **Sin salida, por qué:**
  - «Si lo enciendes, no saldría: nadie tiene piezas de la build por farmear» (o lo que diga `sinSalida`);
  - «… es con el grupo, y no hay acompañantes cazando con la principal»;
  - «… estás en el grupo de otro líder, él decide el mapa».
- **Las opciones se ven también apagado** (en grupo o cada uno solo, y el tope del día). Al cambiarlas, la vista previa se calcula ya.
- **Cuándo se calcula:** con la pantalla Bot abierta, cada 15 min (como la salida encendida), y al cambiar las opciones o apagarlo. Sin
  la app conectada no hay. Mientras no se puede calcular (no está cazando, faltan los datos del grupo), queda la de antes y se vuelve a
  probar al minuto.

**2. Lo que dejó cada salida** (`PlanDeFarmeo.informe`)
- **Al terminar** (el tope del día, apagarlo, el grupo de otro líder, no llegar al mapa) **o al cambiar de mapa**, va al registro
  («Equipo: informe de la salida a …») y debajo del interruptor («Última salida: …»):

  «Monte Mjolnir (1) (60 min en el mapa, 70 min desde que salió): cayó Sandálias [1] para KnightSkuner (ya puesta), Manto Sagrado [1] (la
  buscaba SarenixX y le tocó a Redingo) · siguen faltando Solidéu [1] (SarenixX) · encajó Carta Matyr en Sandalias [1] (KnightSkuner) ·
  EXP del grupo: +1,70 M (cazando como antes de salir, ≈ +3,50 M: 1,80 M menos) · zeny: +8.000.»
- **Lo que cayó:** de las piezas que buscó (las de todas sus elecciones en ese mapa: cada 15 min sale de la lista lo que ya cayó), lo que
  tiene cada uno de más, en la mochila o puesto, entre que salió y el final. Si le tocó a otro (en bolsa común), cuenta para quien la
  buscaba; primero, a quien la buscaba y le tocó.
- **Puesta:** si su dueño lleva puesta una más que al salir; si no, «en su mochila». Con un accesorio repetido, el que ya llevaba no
  cuenta.
- **Las cartas encajadas:** las que lleva puestas de más.
- **La EXP del grupo:** la que ganó cada uno, sumada en cada vuelta (la que cuenta el juego vuelve a 0 al reconectar, y la resta del final
  perdía lo de antes). Se compara con la de antes de salir por los minutos que duró: la de verdad de cada uno desde que entró (con 10 min
  o más; si no, la del motor en su mapa).
- **El zeny:** cuánto cambió el de todos (sin el de quien no se sabe).
- **Un informe por mapa:** al cambiar de mapa, se cierra el de antes. Si no llegó a estar un minuto en el mapa, no hay informe (el
  registro ya dice por qué terminó).
- **Solo cuentan los que estaban al salir y siguen.** Lo que tienen, solo con la mochila leída las dos veces: al reconectar, la mochila
  llega vacía un momento, y parecía que había perdido (o ganado) todo.

### Lo que hay que saber

- **La vista previa es del modelo** (`MotorDeCaza`, `CazaEnGrupo`), con las dos EXP del mismo: la diferencia vale más que cada número.
- **El informe es lo de verdad,** comparado con la EXP de verdad de antes de salir. Esa incluye lo que se pierde en la tienda y en los
  viajes, y las salidas anteriores de la sesión: es lo que se ganaba, no lo mejor que se podía.
- **Lo que cae es al azar:** «una cada 27 min» es lo esperado; en una hora pueden no caer ninguna o caer dos.
- **Ponérsela puede tardar** hasta la vuelta siguiente del autopiloto: una pieza que cayó al final puede decir «en su mochila» aunque se
  la ponga después.
- **El último informe vive en la memoria de la app:** al reiniciarla, queda el del registro.

### Comprobado

- `VistaPreviaEInformeV226Test` (4 pruebas):
  - la EXP de cada uno mientras dura la salida: en grupo, la del grupo con el filtro de la salida; cada uno en su zona, la de quien
    farmea solo y la del grupo que sigue al líder;
  - la vista previa: el mapa, cada pieza con cada cuánto cae, las piezas por hora y por día con el tope (30 min, 1 h, 2 h) y la EXP frente
    a la de ahora; sin salida, por qué;
  - el informe: lo que cayó y a quién (también en bolsa común), lo puesto, las cartas encajadas, la EXP, el zeny y su texto;
  - el informe no cuenta a quien entró a mitad ni una mochila sin leer, y lo puesto es lo que se puso de más (un Rosario repetido).
- `AppRealTest`: las opciones de «Farmear el equipo» se ven también apagado, y debajo va «Última salida: …».
- El núcleo, en verde: 955 pruebas. La app, en «Pruebas».

## Por qué no salen a farmear, pieza por pieza (v1.227, 14-dic-2026)

**Pedido** (Angel): «active la opción de que casen solos o por separado Pero todos siguen en el mismo mapa». El resumen de la app decía:
«Equipo: Por farmear: SarenixX: Anillo Espiritual · Stravline: Guantes. Pero ningún mapa donde caen deja al grupo a salvo (riesgo hasta
«con pociones») o da al menos una pieza cada 5 h.»

### Lo que pasaba

- **No había salida.** «Farmear el equipo» estaba encendido, pero ningún mapa llegaba al mínimo: una pieza cada 5 h entre todos
  (`PlanDeFarmeo.MINIMO_PIEZAS_HORA`). Sin salida, el grupo sigue en el mapa que elige el autopiloto.
- **El Anillo Espiritual solo cae de MVP:** el Ifrit (30 %, Volcán de Thor F3) y el Obispo Decadente (5 %, Abadía Maldita 2). El bot no
  ataca a los jefes (`MotorDeCaza.rendimiento`), así que nunca se farmea. Pero la lista (`EquipoDeBuild.paraFarmear`) y la guía de la
  build solo miraban que cayera en algún mapa: salía «por farmear» y, en la guía, «cae en Volcán de Thor (F3)».
- **Los Guantes de Stravline solo caen de la Momia** (3 de cada 10.000), en las Pirámides de Morocc F3 y F4. Con el motor, para un grupo
  como el de Angel (nivel 92 a 94):
  - en grupo, cazando solo a las Momias, ≈ una cada 4,4 h entre todos; en bolsa común le toca a cualquiera: ≈ una cada 17 h para
    Stravline;
  - Stravline en su zona (todo el mapa, con lo que ignora siempre), ≈ una cada 23 h (≈ 11 h si cazara solo a las Momias).

  Ninguna llega a una cada 5 h. KnightSkuner y Redingo no tienen nada por farmear.
- **«Cada uno solo» nunca los lleva a mapas distintos.** Es «Farmar por conta própria» del juego: cada uno caza una zona del mapa solo
  suya, en el canal del líder (`NOVEDADES_WIKI.md`, sección 14). El nombre hacía pensar otra cosa.

### Qué cambia

**1. Lo que solo sueltan los MVP no se farmea** (`DatosDelJuego.quienesLoSueltan`, `caeDeComunes`)
- Los monstruos que sueltan una pieza en los mapas donde cae: si son todos jefes, no se farmea.
- Son 105 de las 1.020 piezas que caen de monstruos: por ejemplo el Anillo Espiritual, el Sombrero de Corsário (el Drake), las Grevas,
  la Balista o la Gungnir. Ninguna pieza se queda sin monstruo: las demás siguen igual.
- Sale de la lista de cada uno (`EquipoDeBuild.paraFarmear`) y de «Por farmear». El Sacerdote de apoyo de la v1.224 ya no busca el
  Corsário ni el Anillo Espiritual.
- La guía de la build dice «Anillo Espiritual: solo cae de MVP (Ifrit, Obispo Decadente): no se farmea (objetivo).». Antes decía «cae
  en Volcán de Thor (F3)…». Lo mismo con las cartas de la build que solo sueltan los MVP.

**2. Sin salida, pieza por pieza** (`PlanDeFarmeo.evaluar`, `porQueNo`)
- `evaluar` es la cuenta de `elegir`, pero devuelve también cada mapa seguro que probó, aunque dé menos del mínimo.
- Con eso, cada pieza dice lo más que caería, dónde y cómo:

  «Por farmear: Stravline: Guantes (lo más, una cada 17,4 h: Pirámides de Morocc (F3), en grupo). Para salir, un mapa seguro (riesgo
  hasta «con pociones») tiene que dar al menos una pieza cada 5 h entre todos.»
- «En grupo» es con la regla del botín (en bolsa común, la parte de quien la busca); «en su zona», cazando solo en el mapa del líder.
- Si donde cae ningún mapa es seguro o abierto para todos: «Guantes (donde cae, el grupo no aguanta o no le abre a todos)».
- Sin nada por farmear, lo de antes: «Nadie tiene piezas de la build por farmear…».
- Se ve encendido («Ahora: …» y el resumen) y apagado (la vista previa: «Si lo enciendes, no saldría: …»).

**3. La opción se llama «Cada uno en su zona»** (antes «Cada uno solo»)
- Al elegirla: «Cada uno en su zona: en el mapa del líder, el que aguanta solo ahí caza su propia zona (así es «Farmar por conta própria»
  en el juego: no van a mapas distintos); el líder no se separa y el Sacerdote va con él. Donde nadie aguanta solo, van en grupo.»
- La ayuda de «Farmear el equipo» dice lo mismo, que lo de MVP no se busca y el mínimo para salir.

### Lo que hay que saber

- **En otro mapa no se divide la EXP.** En el juego, la EXP del grupo se divide entre los que están vivos, en el mismo mapa y en el
  mismo canal en el momento del abate. Lo dicen la ventana del grupo («Rateio igual»), la guía «Jogar em grupo» y la nota 1.0.11.
  - El que va a otro mapa sigue en el grupo, pero mientras está allá no da ni recibe EXP del grupo y no cuenta para el bono (con 4 que
    dividen, +50 % en cada parte; con 3, +40 %).
  - Por eso «Farmar por conta própria» es en el mapa del líder.
  - Mandarlo a otro mapa queda como decisión de Angel.
- **El mínimo sigue en una pieza cada 5 h** entre todos. Con piezas tan raras como los Guantes, la salida costaría EXP casi un día
  entero por pieza.
- **Las horas son del modelo** (`MotorDeCaza`, `CazaEnGrupo`): sirven para comparar; lo que cae es al azar.

### Comprobado

- `FarmeoSinSalidaV227Test` (6 pruebas, con un grupo como el de Angel: Knight 94, Sacerdote 92 y Cruzado 94):
  - el Anillo Espiritual solo lo sueltan el Ifrit y el Obispo Decadente; los Guantes, la Momia; la lista no trae el Anillo y sí los
    Guantes;
  - la guía: «solo cae de MVP (Ifrit, Obispo Decadente): no se farmea»; los Guantes siguen con «cae en Pirámides de Morocc (F3)»;
  - en grupo, sin salida: «Guantes (lo más, una cada 19,6 h: Pirámides de Morocc (F3), en grupo)», sin el Anillo;
  - cada uno en su zona: el Cruzado farmea su zona en la F3; lo más, el mejor de los mapas que se probaron, con «en su zona» o «en grupo»;
  - a nivel 30 (las Pirámides no abren): «donde cae, el grupo no aguanta o no le abre a todos»;
  - sin nada por farmear, lo de antes.
- `ListaCompletaV224Test`: la lista del Sacerdote de apoyo, sin el Corsário ni el Anillo Espiritual.
- El núcleo, en verde: 961 pruebas. La app, en «Pruebas».

## «Cada uno en su zona», como en el juego (v1.228, 14-dic-2026)

**Pedido** (Angel): «Haz los tres arreglos y al terminar haz merge». Son los tres primeros de la «Recomendación» de `NOVEDADES_WIKI.md`,
sección 14 (la cuenta del 14-dic). El cuarto, apagar «Copiar caçada do líder» a los que farmean, no se pidió.

### Lo que pasaba

- **La EXP de la vista previa quedaba abajo.**
  - Al que farmea le quedaba lo suyo entero, sin dividir ni bono, y lo del líder se dividía solo entre los suyos.
  - Pero en el juego los que farmean siguen en el mapa y el canal del líder, así que cuentan en cada abate («Rateio igual»: es elegible
    quien está vivo, en el mismo mapa y el mismo canal).
  - Con 4, quedaba de 11 a 13 % abajo con uno que farmea y de 22 a 24 % con dos. Y por cabeza, mal: en las Pirámides (F3) decía
    Stravline 133 k y los demás 245 k; en el juego, todos ≈ 247 k.
- **La Asa automática del líder se los lleva.** Lo dicen la guía «Asa de Mosca» (5-dic) y las notas 1.0.1 y 1.1.6:
  - la Asa del bot del líder se lleva a todos los del grupo vivos en su mapa y su canal (caen a 3 celdas de él), también a los que
    farmean por su cuenta;
  - la de «sin monstruos» espera hasta 30 s si alguno pelea o va hacia un monstruo, y después se los lleva igual, a media pelea;
  - las de escape (vida baja, rodeado, al ver un MVP) salen enseguida;
  - no se lleva al que pelea con un MVP, tiene la tienda abierta, está muerto o en otro mapa o canal;
  - la guía lo resuelve así: «Quem prefere caçar sozinho no mesmo mapa sai do grupo, ou o líder desliga a Asa automática». El bot la
    usa solo con VIP.
- **El que farmea cazaba todo el mapa.**
  - Cazaba con lo que ignora siempre, por miedo a quedarse sin nada que matar en una zona chica.
  - Pero el camino hasta el siguiente monstruo de su pieza es el mismo, y cazando todo además pelea con los que no la sueltan.
  - Los Guantes de Stravline en las Pirámides (F3): una cada 22,6 h; cazando solo a las Momias, una cada 10,8 h.

### Qué cambia

**1. La EXP, como la reparte el juego** (`PlanDeFarmeo.enSuZona`)
- Vale con la EXP repartida y no más de 15 niveles entre todos (los que farmean, incluidos).
- Lo que mata cada uno que farmea y lo del grupo del líder van a un fondo. Lo del líder entra sin su bono de grupo y con el de los que
  ayudan en el abate.
- Cada uno se lleva la misma parte, con el bono de todos (con 3, +40 %; con 4, +50 %).
- Sin EXP repartida o con más de 15 niveles, como antes: a cada uno lo suyo.
- Es la EXP que dice la vista previa: «la EXP del grupo, ≈ … por hora mientras dura».

**2. La Asa automática del líder, leída y avisada** (`EditarConfig.asaAutomatica`, `EstadoBot.asaVip`, `PlanDeFarmeo.avisoAsa`)
- La app lee la Asa del bot de la principal (`consumiveis.asa` de su config) como el menú del juego:
  - con «ligada» apagada no vale ningún gatillo;
  - sin el campo, 10 s sin monstruos;
  - los gatillos: sin monstruos, rodeado, vida baja y al ver un MVP.
- Lee también si la cuenta tiene VIP (`consumiveis.asa.vip` del mensaje del bot, aparte de la config). Sin VIP, el bot no la usa.
- Si la salida es de cada uno en su zona y la Asa está encendida, avisa en la vista previa, en «Ahora» mientras dura la salida y en el
  registro (una vez, y otra si cambia):

  «Ojo: el Bot de KnightSkuner tiene encendida la Asa de Mosca automática (sin monstruos 10 s), y en el juego la Asa del líder se lleva
  a todos los del grupo que están en su mapa, también a los que farmean su zona (Redingo): la de «sin monstruos» espera hasta 30 s si
  están peleando y después se los lleva igual, a media pelea. La guía del juego dice que el líder la apague. Para que farmeen sin
  cortes, apágala en el Bot de KnightSkuner mientras dura la salida (la app no la toca).»
- Sin saber si es VIP, agrega «si su cuenta tiene VIP (sin VIP el bot no la usa)». Sin VIP o apagada, nada.
- Con solo los gatillos de escape, el aviso no habla de la espera de 30 s.
- La app no la cambia: lo decide Angel.

**3. En su zona, solo a los monstruos de sus piezas**
- La cuenta (`PlanDeFarmeo.enSuZona`, `Salida.ignorarDe` y `objetivosDe`):
  - cada uno que farmea caza solo a los monstruos comunes del mapa que sueltan sus piezas, nunca a un jefe;
  - lo demás del mapa queda ignorado;
  - el riesgo, las piezas por hora y la EXP se cuentan con ese filtro;
  - los agresivos que ignora igual le pegan: están en su riesgo, como siempre.
- El bot (`FarmeoDeEquipo.filtroDe`, `ServicioCaza.configurarAcompanante`):
  - ya en «Farmar» y en el mapa de la salida, la app le pone esa lista, con o sin autopiloto;
  - su lista de antes se guarda, como la del pase, y vuelve al terminar la salida, si el líder sale más de 3 min del mapa o si deja de
    farmear;
  - el registro dice «[Redingo] Equipo: en su zona caza solo Momia (los que sueltan sus piezas); lo demás del mapa, ignorado.».
- El texto de la salida dice qué caza: «Pirámides de Morocc (F3) · cada uno en su zona: Redingo (solo Momia) · SarenixX va con
  KnightSkuner · Redingo: Guantes (una cada 11.7 h)».
- «Copiar caçada do líder» (`EditarConfig.copiaLaCazaDelLider`, `PlanDeFarmeo.avisoCopiar`):
  - con ella encendida, el bot de quien farmea ataca la lista del líder y no la suya, y el filtro no serviría. El juego lo explica así:
    «No grupo, o Bot ataca exatamente os monstros que o líder marcou na caçada dele, ignorando a sua lista. Vale enquanto o líder estiver
    neste mapa»;
  - la app avisa igual que con la Asa, sin cambiarla: «Ojo: Redingo tiene encendida «Copiar caçada do líder»: … apágala en su Bot
    (pestaña Caçada) mientras dura la salida (la app no la toca).».

### Lo que hay que saber

- **La app no toca las dos opciones del juego que se avisan.** Se apagan en el menú del Bot de cada uno:
  - la Asa, en «Consumíveis», en el de la principal;
  - «Copiar caçada do líder», en «Caçada», en el de quien farmea.
- **El mínimo para salir sigue en una pieza cada 5 h entre todos.**
  - Con un grupo como el de Angel, los Guantes en su zona quedan en una cada 11,7 h: todavía no sale.
  - Pero ahora «en su zona» es lo más: «Por farmear: Redingo: Guantes (lo más, una cada 11,7 h: Pirámides de Morocc (F3), en su zona)».
- **Las horas son del modelo** (`MotorDeCaza`, `CazaEnGrupo`): sirven para comparar; lo que cae es al azar.

### Comprobado

- `ZonaV228Test` (9 pruebas). El grupo es el de `FarmeoSinSalidaV227Test`, y Redingo busca los Guantes en las Pirámides (F3):
  - caza solo a la Momia (suelta los Guantes y no es jefe); lo demás del mapa queda ignorado y el líder sigue con lo de siempre;
  - el texto dice «Redingo (solo Momia)»;
  - `ignorarDe` no mira mayúsculas ni espacios, y da null para el líder, en grupo y sin salida;
  - los Guantes: una cada 11,7 h cazando solo a las Momias, contra una cada 25,1 h cazando todo el mapa; la salida cuenta lo primero;
  - la EXP: un fondo (lo de Redingo y lo del líder sin su +26 %) y un tercio para cada uno con +40 %, 296 k por hora el grupo (antes se
    contaba 242 k);
  - sin EXP repartida, o con el Sacerdote a nivel 70 (24 niveles menos), cada uno lo suyo;
  - la Asa se lee como en el menú del juego (apagada con «ligada» en false, 10 s de fábrica, los gatillos en el texto), y también el VIP
    del mensaje del bot y «Copiar caçada do líder»;
  - el aviso de la Asa: con la espera de 30 s solo si está la de «sin monstruos», «si su cuenta tiene VIP» si no se sabe, y nada sin VIP,
    apagada, en grupo o sin salida;
  - el aviso de Copiar sale solo para los que farmean;
  - la vista previa lleva los avisos al final.
- `VistaPreviaEInformeV226Test`: la EXP de cada uno en su zona, con el fondo.
- `FarmeoSinSalidaV227Test`: «en su zona», una cada 11,7 h.
- El núcleo, en verde: 970 pruebas. La app, en «Pruebas».

## El motor del contenido 273 y los conjuntos del juego (v1.229, 14-dic-2026)

**Pedido** (Angel): «¿Qué se debería hacer para que el bot pueda armar, escoger o saber dónde y cómo obtener los mejores equipos para su
build o su clase, y que progresivamente vayan mejorando?» y, con la lista de pasos, «Trabaja y arma todos los pasos a excepción de lo que
necesita VIP». Esta versión hace los dos primeros (el plan entero está en `PLAN_PROGRESION.md`, fase 8):

- **Paso 0:** poner la app al día con el motor del juego (el issue «El motor del juego cambió y la app sigue con el anterior»).
- **Paso 1:** los conjuntos del juego (los «combos» de su motor).

### Lo que pasaba

- **El motor de la app era el del contenido 271; el juego, el 273** (cliente del 13-dic). Con las tres herramientas de siempre, lo que
  cambia en la app es poco:
  - el número del motor (271 → 273);
  - 8 precios de venta al NPC que la wiki corrigió: Espejo de Cristal 7.500 → 4.500, Anillo de Diamante 22.500 → 15.000, Mastela
    4.250 → 3.850, Anillo de Oro 15.000 → 8.000, Jalea Real 3.500 → 3.150, Runa de la Oscuridad 1.263 → 800, Piedra del Sabio
    50.000 → 25.000 y Rosa Eterna 27.500 → 20.000.
  - Los efectos de las piezas y cartas, los monstruos y el balance de las habilidades no cambiaron.
- **La app no conocía los conjuntos.** El motor del juego trae 92: piezas o cartas que, puestas juntas, suman algo más. La app no los
  sumaba al pegar ni al proyectar, ni los contaba al elegir el equipo, ni farmeaba la pieza que falta. De los 92, 48 tocan alguna build de
  la app. Los que más le importan al grupo:
  - Bendición de Odin + Botas de Vidar + Manteau de Vali: VIT +5 y un 10 % más de regeneración de HP y de SP (las Botas de Vidar están en
    la build del Caballero de lanza y en la del Sacerdote de apoyo);
  - Armadura, Grebas, Hombreras y Yelmo de Goibne: VIT +5, HP +15 %, SP +5 %, DEF +5 y DEF mágica +15 (la Armadura de Goibne está en la
    build del Caballero de lanza y en la del Sacerdote de apoyo);
  - Armadura Acolchada + Talismana de la Armadura: HP +150 y DEF +5 (Caballero de lanza);
  - Carta PecoPeco + Carta Grand Peco: VIT +3 y DEF +3;
  - Rosario (o Broche) + Anillo Espiritual: regeneración de SP +9 %, Curar +50 % y Magnus Exorcismus +30 % (el Anillo solo cae de MVP).

### Qué cambia

**1. Los conjuntos, del motor a la app** (`herramientas/datos-del-motor.py` → juego.json `conjuntos`)
- Cada conjunto: sus piezas (por id) y lo que suma, con el mismo formato que los efectos de cada objeto.
- Los 71 que el motor da por «aceito» van con lo que el motor ya leyó.
- De los 21 que dependen de la clase, se leen del script los bonos simples que suman siempre y los que suman según la clase:
  - «BaseClass»: la 1ª clase. Por ejemplo, el Broquel de Piedra + Bendición de Odin + Sombrero de Magni da DEF +6 más a toda la línea
    del Espadachín.
  - «BaseJob»: la clase misma.
  - Lo que depende del refino o de un atributo queda fuera.
- Salen 78; los otros 14 solo lanzan habilidades o dependen del refino.

**2. Se suman al pegar y al proyectar** (`Conjuntos`, `Efectos.de`, `Proyeccion.conPieza`)
- Con todas sus piezas puestas, el conjunto suma lo suyo a los efectos de lo puesto. Las cartas cuentan encajadas en cualquier pieza
  puesta; sueltas, no.
- La trascendida cuenta como su clase base (el Paladín, como el Templario).
- **Personaje conectado:** los atributos, el HP y la DEF ya vienen en sus números del servidor. Lo que el servidor no muestra, sí entra:
  el daño contra una raza, la regeneración, el % por habilidad.
- **Proyección** (el Asesor, el cálculo de armas, la ruta):
  - la pieza que completa un conjunto suma lo suyo (VIT con su HP y su defensa, HP, DEF, precisión, velocidad…);
  - la que lo rompe lo quita.

**3. Cuentan al elegir el equipo** (`EquipoDeBuild`, la guía de la build y «Farmear el equipo»)
- Cada pieza vale también lo que suman los conjuntos de los que es parte y que se completan con lo que tiene: lo puesto (con sus cartas)
  y las piezas de la mochila que ya puede ponerse.
- Se valora con lo que vale cada bono para él (los pesos medidos con el motor, v1.225).
- Así, con las Botas de Vidar y el Manteau de Vali puestos, la Bendición de Odin de la mochila le gana al Manto Sagrado:
  - sola: DEF 6 frente a DEF 6 y DEF mágica +5;
  - con el conjunto: + VIT 5 y la regeneración.
- El Manteau de Vali puesto también vale su conjunto mientras la Bendición espera en la mochila: no se cambia por la capa de la tienda en
  la misma revisión en que se pone la Bendición.
- Sin las Botas de Vidar, la Bendición no gana: se queda en la mochila.

**4. La pieza que falta se farmea** (`EquipoDeBuild.paraFarmear`)
- Una pieza de la build que completa un conjunto lo dice en «Por farmear»: «completa el conjunto … (VIT +5 · …); …».
- También entra una pieza **de fuera de la build** si cumple todo esto:
  - es la única que le falta a un conjunto;
  - cae de un monstruo común;
  - ya se la puede poner;
  - con el conjunto, rinde más que lo que lleva en su lugar.
- Ejemplo: «Bendición de Odin: completa el conjunto Bendición de Odin + Botas de Vidar + Manteau de Vali (VIT +5 · regeneración de
  HP % +10 · regeneración de SP % +10) con lo que ya tienes; rinde más que Manto Sagrado (puesta)».
- El arma no: la elige el cálculo de EXP por hora.

**5. En el panel «Progresión»**, la línea «Conjuntos» (`Conjuntos.resumen`):
- los completos;
- los que se completan poniéndose lo que ya tiene en la mochila;
- aquellos a los que les falta una pieza que se consigue (cae de un monstruo común o se vende). El Anillo Espiritual del Rosario solo cae
  de MVP: no se nombra.

### Lo que hay que saber

- **Lo que dice la app de cada conjunto es lo del motor del juego** (contenido 273). Si el juego cambia un conjunto, la herramienta lo
  trae de nuevo con las otras.
- **Un conjunto que pide una carta suelta no cuenta hasta que la carta está encajada.** Las cartas se encajan solas solo si las pide la
  build (v1.185).

### Comprobado

- `ConjuntosV229Test` (6 pruebas):
  - los conjuntos llegan con lo que suman, también lo de la clase (DEF 11 para el Caballero, el Templario y el Paladín, 5 para el
    Sacerdote);
  - con todas las piezas puestas suman y con una menos no; las cartas, encajadas;
  - la proyección: la Bendición suma VIT +5 (con su defensa y su HP) y la regeneración; cambiarla con el conjunto completo los quita;
  - la guía se pone la Bendición de la mochila y deja puesto el Manteau de Vali; sin las Botas de Vidar, no;
  - «Por farmear» trae la Bendición de Odin (fuera de la build) con su razón; con una sola de las otras dos o antes del nivel 65, no;
  - el panel: completos, al alcance y a los que les falta una pieza que se consigue.
- `BalanceV206Test`: los datos son del motor del contenido 273.
- El núcleo, en verde. La app, en «Pruebas».

## Lo mejor alcanzable, también fuera de la build (v1.230, 14-dic-2026)

**Pedido** (Angel, el mismo de la v1.229): que el bot sepa dónde y cómo conseguir el mejor equipo para su build y que cada uno vaya
mejorando. Este es el paso 2 de la fase 8 (`PLAN_PROGRESION.md`): mirar todo lo que puede usar, de cualquier fuente, también fuera de la
lista de la build, y probar lo mejor con el motor.

### Lo que pasaba

- **Con build, la app solo buscaba las piezas de la build.** Lo de fuera de la build entraba solo si ya estaba en la mochila (el equipo del
  Eden, lo que cayó) y rendía más que lo puesto. No compraba ni farmeaba nada que la build no nombrara, aunque rindiera mucho más.
- **La proyección no sabía qué da una pieza sin ATK ni DEF** (un accesorio, un casco de abajo con bonos): devolvía «no sé». Y no contaba la
  VIT ni el HP en %: el Yelmo de Goibne (VIT +3) se proyectaba como un yelmo sin nada.

### Qué cambia

**1. Lo mejor de fuera de la build, ranura por ranura** (`EquipoDeBuild.revisar`, `Revision.fuera`, `Alcanzable`)
- Ranuras: armadura, calzado, capa, los tres cascos y el escudo (no con arma de dos manos). Los accesorios no: sus dos lugares siguen con
  la build. El arma tampoco: la elige el cálculo de EXP por hora.
- Candidatas: lo que se puede poner ya (clase y nivel), que no tiene y que:
  - se vende en la plaza de Prontera, o
  - cae de un monstruo común (no de un MVP) en un mapa que ya abre a su nivel, al menos 0,05 de cada 100 monstruos
    (`MINIMO_POR100_FUERA`). La Sapatilha de Cristal (0,01) no entra: no caería casi nunca.
- No pisa una ranura con una pieza de la build o con cartas: un casco de arriba y medio no saca las Gafas de la build. Lo puesto con
  cartas no se cambia.
- Vale lo que rinde para él: con lo que vale cada bono medido con el motor (v1.225), sin sus encajes (las cartas solo se encajan en las
  piezas de la build) y con los conjuntos que completa (v1.229).
- **Tiene que superar por un margen lo que la build le da en esa ranura** (`margenFuera`): un punto de su DEF o el 10 %, lo que sea más.
  - Lo que la build le da: lo puesto, o lo que la guía se pone o compra ahí, con la preferencia de la build (un punto).
  - Lo que cae, además, frente a lo de la build que cae en un mapa que ya abre: se farmea primero lo de la build.
  - Así la build desempata: lo que rinde casi igual no entra. Los Zapatos de Fricco (DEF 3, AGI +2) no le ganan a las Botas de la build.
- Si la pieza de la build puesta le gana refinándola con pasos seguros, tampoco: la guía la refina.
- **Solo con lo medido.** Con los pesos de siempre un punto de STR vale lo mismo para todos, y al Pistolero le salía el Sombrero de Magni
  (STR +2). El que apoya usa sus pesos de apoyo (`PesosDeRunas.deApoyo`).
- Una por fuente y ranura, la que más gana. Lo que cae, solo si gana más que lo que se compraría.

**2. La opción «Lo que rinda más»** (Bot › Lo que hace la app › «Comprar y refinar equipo»: «Solo la build» · «Lo que rinda más»)
- Viene en «Lo que rinda más». Con «Solo la build» queda como antes: compra y farmea solo lo de la build. Lo de fuera de la build que ya
  tenga y rinda más se lo sigue poniendo.
- **Lo de la plaza se compra** (`DirectorDeEquipo.evaluar`, `fueraDeLaBuild`):
  - va en el viaje de compra de la build, sin tocar la reserva;
  - si la guía ya se pone algo de la mochila en esa ranura, la compra espera a la próxima revisión;
  - antes, el motor la prueba en su mapa: la EXP por hora no puede bajar (más de medio por ciento) ni subir el riesgo. Si no pasa, la guía
    sigue con lo de la build. El que apoya no se simula: le basta lo que valen sus bonos;
  - el plan lo dice: «Botas (36.000 z, fuera de la build: rinde más)».
- **Lo que cae se farmea** (`EquipoDeBuild.paraFarmear`, `PlanDeFarmeo.Integrante.fueraDeLaBuild`): «Yelmo de Goibne: fuera de la build
  (VIT +3 · DEF mágica +3): rinde más que Yelmo (puesta)». Cuando cae, la guía se lo pone (lo de la mochila que rinde más que lo puesto).

**3. En el panel «Progresión»**, la línea «Fuera de la build» (`EquipoDeBuild.textoFuera`), con o sin la opción:
«Casco de arriba: Yelmo de Goibne (VIT +3 · DEF mágica +3) · cae en Guarida de los Jefes III, ~0,54 por cada 100 monstruos · rinde más
que Yelmo (puesta)». Con «Solo la build» agrega «(no lo busca…)».

**4. La proyección sabe más** (`Proyeccion.conPieza`; la usan el cálculo de armas, el Asesor y ahora la prueba de lo de fuera de la build)
- La pieza sin ATK ni DEF que solo trae bonos se proyecta: sus atributos, su HP, su SP, su precisión… (el Rosario sube la LUK y con ella
  el crítico).
- La VIT: +1 % de HP por punto y su defensa. El HP en %: el de lo que sale se quita y se pone el de la que entra.
- La DEF de los bonos de un arma (la Espada Ancha, DEF +5).

### Lo que hay que saber

- **Con las builds del grupo casi nada de la plaza le gana a lo de la build**: las builds ya traen lo mejor de la tienda. Lo que aparece
  es lo que cae: con pesos medidos, al nivel 85 el Yelmo de Goibne (VIT +3; Guarida de los Jefes III) para el Caballero, el Templario y el
  Sacerdote, y la Insignia del Caballero (AGI +2; Skellington) para el Templario. Al 50 y al 70, nada: la build ya es lo mejor alcanzable.
- **Lo que vale cada pieza sale de los pesos medidos** con el motor en su mapa (los guarda el director para su build). Un personaje
  recién conectado todavía no los tiene: hasta que se miden, no se busca nada de fuera de la build.

### Comprobado

- `FueraDeLaBuildV230Test` (5 pruebas):
  - la proyección: el Yelmo de Goibne suma VIT +3, su defensa y +3 % de HP; el Rosario (sin DEF) se proyecta y sube el crítico;
  - el Caballero al 85, con lo medido: el Yelmo de Goibne de la Guarida de los Jefes III frente al Yelmo con su preferencia, en el panel y
    en «Por farmear» con «Lo que rinda más»; con «Solo la build», no; en el plan de farmeo del grupo, también;
  - sin lo medido, al 70 (el mapa no abre), si cae muy poco (la Sapatilha) o si rinde casi igual (los Zapatos de Fricco), no;
  - con una build que solo pide la Camisa de Algodón, la guía compra la Armadura Metálica de la plaza con «Lo que rinda más»; con «Solo la
    build», no (pero la muestra); si la prueba con el motor no la ve mejor, tampoco; el plan de compra lo dice;
  - el director la compra si el motor no la ve peor en su mapa.
- El núcleo, en verde. La app, en «Pruebas».

## Lo que vale el equipo del que apoya, con sus curas (v1.231, 14-dic-2026)

**Pedido** (Angel, el mismo de la v1.229): paso 3 de la fase 8 (`PLAN_PROGRESION.md`). Que el que apoya (el Sacerdote) valore sus piezas,
cartas y runas por lo que curan y por su SP, frente al daño que recibe el grupo; y que la curación % cuente.

### Lo que pasaba

- **Sus pesos eran fijos y estimados** (`PesosDeRunas.deApoyo`): la INT 0,6, el costo de SP −0,4 y la curación % 0,025 (como para
  cualquiera, en puntos de su DEF). La Carta Lady Blanca (curación +30 %, costo de SP +15 %) sumaba −3 y no valía nada, aunque sube lo que
  cura.
- **Su Curar no contaba nada de lo puesto** (`Buffs.curaPorSegundo`): ni la curación % de piezas, cartas, runas y conjuntos, ni el costo
  de SP, ni el SP que suma lo que se prueba. En el grupo, lo que el Sacerdote le cura al tanque no cambiaba con su equipo.
- **Pesaban lo mismo en cualquier mapa**: donde el tanque casi no pierde HP y donde no le alcanza lo que cura.

### Qué cambia

**1. Lo que cura** (`Buffs.curas`), como el motor del juego:
- cada cura: (nivel + INT) / 8 × (4 + 8 × nivel de Curar), más la curación % (sin decimales);
- su costo: 10 + 3 × nivel de SP, con su costo de SP;
- el SP que recupera: con su SP máximo, la INT, la Recuperação de SP y Magnificat;
- lo que sostiene: como mucho una cura cada 1,5 s y lo que alcanza su SP. Casi siempre lo limita el SP. SarenixX al 70 con INT 80: 1.512 por
  cura, 40 SP, recupera 3 SP/s, unos 113 HP/s.

El grupo (`Buffs.deGrupo`) le cuenta al tanque el 70 % de esto, ahora con lo puesto.

**2. Lo que le hace falta al tanque** (`CazaEnGrupo.necesidadDeCura`, `NecesidadDeCura`). El cálculo del grupo ahora da el tanque y lo
que le quitan por segundo (`tanque`, `danoTanqueSeg`).
- Lo que le quitan cazando con el grupo en su mapa: los monstruos y los agresivos que se suman, en promedio con la búsqueda.
- Menos lo que recupera solo y lo que le curan los demás (Kyrie, el Curar de otro, Kaahi…).
- Con Redingo, KnightSkuner y SarenixX al 70: unos 151 HP/s en el Cementerio de Glast Heim, unos 105 en la Iglesia Abandonada y casi nada
  en la Cueva de Payon.

**3. Los pesos del que cura** (`PesosDeRunas.deApoyo` con su personaje, `PesosDeRunas.curar`)
- Se mide cuánto sube lo que sostiene su Curar con un poco más de INT, curación %, Recuperação de SP, SP % y SP, y cuánto baja con más
  costo de SP.
- Ese % de más se multiplica por la parte que le hace falta al tanque (`parteQueHaceFalta`): lo que le falta contra el 70 % de lo que cura.
  - Si le hace falta todo, vale 1: un 1 % más de curas vale como un 1 % más de EXP por hora para los que pegan.
  - Nunca menos de 0,2. Sin el tanque en su mapa, 0,5.
- Como lo limita el SP, un 10 % más de curación, un 10 % más de recuperación o un 10 % menos de costo suben casi lo mismo (alrededor de 1
  por punto). Un punto de INT da las dos cosas (alrededor de 1,9). El costo de SP se mide para los dos lados, porque lo que cura va con
  1 / el costo.
- Lo demás (la DEX, la VIT, la DEF…) sigue con los pesos fijos de siempre.
- Con estos pesos, si le hace falta todo:

  | Pieza o carta | Vale |
  |---|---|
  | Carta Faraón | 31 |
  | Carta Lady Blanca | 14 |
  | Princípios de la Magia | 13 |
  | Anillo de Diabolus | 8,5 |
  | Carta Sohee | 7,7 |
  | Botas Valhalla Avanzadas | 6,7 |
  | Rosario, Carta Espora | 0,5 cada uno |

  La Espora en el Cinturón [1] le sigue ganando al Rosario: ninguno de los dos se mide con Curar.
- **Se recuerda un día** (`parteRecordada`): cuenta la parte más alta de las últimas 24 h. Así un rato en un mapa fácil no baja lo que
  valen sus curas. Si bajara, la guía podría quitarse en el mapa fácil lo que compró para uno difícil, la venta lo vendería y al volver lo
  compraría otra vez.

**4. El director lo usa** (`DirectorDeEquipo.evaluar`, con `nivelCurar` y `necesidadDeCura`)
- `Autopiloto` le pasa el nivel de Curar y lo que necesita el tanque, con los mismos del grupo con que se elige el mapa.
- Al que apoya y tiene Curar lo mide así y guarda los pesos para su build. Con ellos valoran sus piezas la guía, el encaje, la lista de
  farmeo, lo de fuera de la build y la venta.
- Lo explica en dos notas:
  - «Curar: ~113 HP/s sostenidos (1.512 por cura, 40 SP; recupera 3,0 SP/s: lo limita el SP) · Redingo pierde ~105 HP/s en Iglesia
    Abandonada (Glast Heim) (después de lo que recupera solo y lo que le curan los demás): le hace falta el 100% de lo que le llega». En un
    mapa fácil agrega «; cuenta el 100% (lo más del último día: no cambia de equipo con cada mapa)».
  - «Lo que vale cada cosa de sus piezas, cartas y runas para su Curar (…): costo de SP % −1,04 · regeneración de SP % 1,00 · curación %
    1,00 · SP % 0,31 · SP 0,03».
- Sin Curar, usa los pesos fijos de siempre, ahora con la curación % en 0,1.

### Lo que hay que saber

- Lo que le cura al tanque se cuenta como sostenido, con lo que alcanza su SP. Con todo el SP puede curar más por un rato, en la pelea más
  dura. Por eso lo que cura nunca vale menos de 0,2, aunque sobre.
- La parte se recuerda en la memoria de la app: al reiniciarla, se vuelve a medir.

### Comprobado

- `CurasDelApoyoV231Test` (7 pruebas):
  - **Curar con lo puesto:**
    - 1.512 por cura y 40 SP, limitado por el SP;
    - la Lady Blanca: 1.965 por cura y 46 SP, un 13 % más sostenido;
    - el Anillo de Diabolus puesto: +5 %;
    - Magnificat: el doble;
    - sin Curar: nada.
  - **El grupo:** da a Redingo como tanque y lo que le quitan en el Cementerio. Lo del Sacerdote que ya le contaba se resta, y lo que le
    falta es lo que le quitan menos lo que recupera. En un mapa sin datos: nada.
  - **Los pesos:**
    - curación %, recuperación y costo de SP, alrededor de 1;
    - la INT, más de 1,5 veces la curación;
    - lo que no se mide, lo fijo;
    - con la mitad de la parte, la mitad;
    - la parte: 1, 0,5, lo mínimo y la mitad sin datos;
    - sin Curar: nada.
  - **La parte se recuerda 24 h**, por personaje.
  - **Lo que valen:** la Lady Blanca, de 0 a más de 10; el Anillo de Diabolus, más que el Rosario.
  - **La v1.225 se mantiene:** con los pesos medidos, la Espora en el Cinturón [1] le sigue ganando al Rosario.
  - **El director:** la nota de Curar, la de lo que vale cada cosa y los pesos guardados. En un mapa fácil sigue contando lo de antes y lo
    dice. Sin Curar, los fijos.
- El núcleo, en verde. La app, en «Pruebas».

## La Goma de Mascar en las salidas a farmear (v1.232, 14-dic-2026)

**Pedido** (Angel, el mismo de la v1.229): que el bot sepa dónde y cómo conseguir el mejor equipo. Este es el paso 4 de la fase 8
(`PLAN_PROGRESION.md`): las fuentes que faltaban.

### Lo que pasaba

- **La Goma de Mascar quedaba en la mochila.** La Torre sem Fim la da una vez por personaje en el piso 35 (con 2,5 millones de zeny),
  ligada a él. Da +100 % de drop, también en las cartas, y la app no la usaba nunca.

### Qué cambia

**1. La Goma, al llegar al mapa de la salida** (`BonoDeDrop`, `Sesion.quiereBonoDeDrop`)
- Cuando la salida de «Farmear el equipo» está en su mapa, cada uno que pega usa su Goma si:
  - la tiene en la mochila;
  - no tiene ya un bono de drop puesto (el estado 252 del juego, «Bônus de Drop (Goma ou Bênção)»: la Goma y la Bênção da Fortuna no se
    suman).
- **El que solo apoya no la usa:** no mata, y el bono no le serviría (`BonoDeDrop.quienes`: los integrantes de la salida que no son
  apoyo).
- Como la Culinária: con el bot cazando y la conexión estable, fuera de mandados, ni muerto ni de viaje, y 3 s después de usar otra cosa.
- **Espera a ver el bono puesto.** Si en 15 s no aparece:
  - si la Goma se gastó, no usa otra en 30 min (el bono puede estar con otro nombre);
  - si no se gastó, el juego no la dejó usar: lo intenta otra vez en 30 min.
- Con la salida todavía en su mapa y el bono ya terminado, usa otra si tiene. Al terminar la salida, ninguno la usa.
- El registro de cada uno lo dice: «Goma de Mascar: la uso para la salida a farmear (+100 % de drop; era la única)» y «bono de drop
  puesto».

**2. Lo que no se usa solo**
- **La Bênção da Fortuna** (el mismo bono, de la tienda de cash): se usa a mano.
- **El Cartão de Drop** (+10 % por 2 h) no es un objeto: es un bono de la tienda de votos y cuesta 5 votos. La app no gasta votos,
  porque con ellos se compra también el VIP.

### Lo que hay que saber

- **La carta de los pisos 40 y 50 de la Torre** sale sorteada entre los monstruos comunes de la Torre (nunca la misma en los dos). No se
  puede buscar una en particular; la Torre de la app ya la cobra con lo demás.
- **La Oficina de Chapéus todavía no se puede usar.** Es nueva (11-dic): es la ventana de los NPC de las misiones de sombreros (el
  Chapeleiro, el Abuelo, el Cherokee…), donde se hace el sombrero con la receta y, si se quiere, con runas. Pero:
  - sus sombreros (el de Vaquero, el Sombrero, el Gorro de Piel…) no están en el contenido del juego (ni en la wiki ni en los datos de la
    app);
  - no se sabe dónde está su NPC (ni el cliente, ni la wiki, ni las notas de parche lo dicen).
  
  Queda para cuando el juego la publique. Ya se sabe cómo se pide y qué contesta, y sería sin runas.
- No se sabe cuánto dura la Goma en este juego (en el original, 30 min). Si se acaba con la salida en su mapa y tiene otra, usa la otra.

### Comprobado

- `BonoDeDropV232Test` (4 pruebas):
  - la usa solo con la salida en su mapa y sin el bono puesto; la Bênção no se usa sola;
  - la usan los que pegan, no el que solo apoya;
  - espera el bono y no gasta otra si no lo ve; cuando el bono se acaba, usa la otra;
  - si el juego no la usa, lo dice y espera; si no se pudo mandar, no cuenta como usada.
- El núcleo, en verde. La app, en «Pruebas».

## El refino arriesgado primero en lo definitivo, y lo de la fase siguiente de antemano (v1.233, 14-dic-2026)

**Pedido** (Angel, el mismo de la v1.229): que vayan mejorando como personajes. Este es el paso 5 de la fase 8
(`PLAN_PROGRESION.md`), en parte: el turno del refino arriesgado y las compras de antemano. Lo que gana, cuesta y cuándo llega cada
mejora («Próximas mejoras») va en la siguiente.

### Lo que pasaba

- **El refino arriesgado iba por igual a todo lo puesto**, a la pieza de menor refino. Las piezas que se cambian pronto gastaban
  Elunium y zeny en niveles que se pierden al cambiarlas. Ejemplo: la Cota de Malla, el Broquel y la Sobrepeliz de Redingo, que en el
  47 cambian por la Armadura Metálica, el Escudo y el Manteau.
- **Lo de la fase siguiente se compraba al llegar a ella.** Al subir al 47 la plata tenía que alcanzar para todo de una vez, y mientras
  tanto lo nuevo seguía a +0.

### Qué cambia

**1. El turno del refino arriesgado** (`EquipoDeBuild.refinoPrimero`; `PlanDeRefino.evaluar` y `siguiente`, con `primero`)
- Los pasos seguros (100 %) siguen saliendo antes, en todas las piezas.
- De los arriesgados, van primero:
  - el arma del que pega (la del que solo apoya, no);
  - lo definitivo: lo que su build deja hasta el final. Es la pieza que está en la lista de su ranura en la última fase, siempre que
    ninguna de las que esa lista pone antes se venda en la plaza de Prontera (si se vende, la compra la cambia). También cuenta la
    pieza de una ranura que ninguna fase desde la de ahora pide.
- Lo que se cambia en una fase siguiente va después. En la forja, tras cada intento, un paso arriesgado se corta si una pieza con más
  turno tiene el suyo listo.
- Redingo en el 44:
  - primero, la Tsurugi y las Botas (las Botas de Vidar de la última fase no se venden);
  - después, el Broquel, las Gafas de Protección (la última fase pone antes el Yelmo, que se vende), la Cota de Malla y la Sobrepeliz.
- **«Refino: todo por igual»** lo deja como antes: a la pieza de menor refino. Es la segunda fila de opciones de «Comprar y refinar
  equipo»; por defecto está «Refino: el arma y lo definitivo primero».
- El informe del director lo dice: «Refino arriesgado: primero el arma y lo que su build deja hasta el final; después, lo que cambia en
  una fase siguiente (Broquel, Gafas de Protección, Cota de Malla, Sobrepeliz).»

**2. Lo de la fase siguiente, de antemano** (`Revision.adelanto`, `ADELANTO_NIVELES` = 3)
- A 3 niveles o menos de la fase siguiente, la revisión mira lo que esa fase pone en cada ranura que la de ahora ya resolvió (puesto o
  se queda). Compra de antemano lo que:
  - se vende en la plaza de Prontera;
  - ya se puede poner (nivel y clase);
  - rinde más que lo puesto (con lo que vale cada bono para él), con la preferencia de esa fase.
- No compra de antemano, y lo deja para cuando llegue a la fase:
  - las armas (las elige el cálculo de armas);
  - los accesorios;
  - lo que cambiaría otra ranura (un casco de arriba y medio);
  - lo que reemplaza una pieza puesta con cartas;
  - el escudo, con arma de dos manos.
- **El viaje a la tienda pone primero lo de la fase de ahora.** Con lo que sobre (hasta el 60 % del saldo, sin tocar la reserva),
  compra lo de antemano. Si de la fase de ahora no falta nada, el viaje es solo para lo de antemano.
- Al comprar la pieza, se la pone: ya rinde más. Puesta, se queda (es de una fase siguiente) y se refina como lo demás, con los pasos
  seguros primero (a +4).
- Si le alcanza para la compra, lo que va a cambiar ya no recibe refinos (como las compras de su fase, desde la v1.200).
- Redingo en el 44, con 600.000 z y 150.000 de reserva:
  - en este viaje, los dos Rosarios de su fase y, de antemano, el Manteau y el Escudo (236.000 z);
  - la Armadura Metálica (160.000 z), en el viaje siguiente.
- El panel «Progresión» lo muestra en la línea «De antemano», con la fase y su nivel.

### Lo que hay que saber

- Una pieza de la fase siguiente que todavía no se puede poner por nivel no se compra de antemano. En las builds del grupo casi no hay:
  la Armadura Metálica pide el 40, y lo demás de la plaza que no es arma ni accesorio no pide nivel.
- En la última fase no hay nada de antemano. En el 68, Redingo ya tiene todo lo que la fase final pone y se vende en la plaza; lo que
  esa fase pone antes (el Manteau [1], las Botas de Vidar) no se vende en la plaza.

### Comprobado

- `RefinoYAdelantoV233Test` (6 pruebas):
  - lo definitivo del Cruzado en el 44, y lo que cambia sin los datos de las tiendas, con el que apoya, en la última fase y sin build;
  - el orden del refino arriesgado con el turno y sin él, en la forja también; los pasos seguros, siempre antes;
  - lo de antemano en el 44, nada en el 43 ni en el 68;
  - lo comprado se queda puesto y no se vuelve a pedir;
  - el viaje a la tienda: primero lo de su fase, después lo de antemano; solo lo de antemano si su fase está completa; lo que se va a
    cambiar ya no se refina;
  - el informe del director dice el turno, y no lo dice con «todo por igual».
- El núcleo, en verde. La app, en «Pruebas».

## «Próximas mejoras»: lo que rinde, lo que cuesta y cuándo (v1.234, 14-dic-2026)

**Pedido** (Angel, el mismo de la v1.229): que vayan mejorando como personajes. Esto termina el paso 5 de la fase 8
(`PLAN_PROGRESION.md`).

### Lo que pasaba

- El panel «Progresión» decía lo siguiente de cada parte (el equipo, las cartas, el refino) por separado. No decía qué mejora rinde
  más, cuánto cuesta ni cuándo llega.

### Qué cambia

**«Próximas mejoras»**, una línea nueva del panel «Progresión» (`EquipoDeBuild.proximasMejoras`, `EquipoDeBuild.Mejora`)
- Junta:
  - lo que compra la guía: lo de su fase, lo de antemano y, con «Lo que rinda más», lo de fuera de la build;
  - lo que pide nivel y se vende en la plaza;
  - el siguiente nivel de refino de cada pieza puesta, como lo ve la forja (con el turno del refino, la reserva y el límite de cada
    pieza);
  - lo que cae: de la build, y de fuera con «Lo que rinda más».
- De cada una dice:
  - **lo que rinde de más para él**, con lo que vale cada bono para él. Medido con el motor, 1 ≈ 1 % de EXP por hora; la defensa vale
    lo que vale para él. Una compra se cuenta frente a lo que sale;
  - **lo que cuesta**: el precio, o lo que cuesta un nivel de refino en promedio (el intento entre la probabilidad, con el material a lo
    que paga el NPC por él);
  - **cuándo**:
    - «ya», si alcanza con lo que tiene;
    - «faltan N z» y, con lo que gana por hora en su mapa, las horas cazando;
    - «al nivel N»;
    - en el refino, el material que falta o «al purificar los minerales».
- **El orden:** lo que más rinde por zeny primero. El refino arriesgado descuenta lo que se pierde si falla y baja un nivel. Lo que cae
  no cuesta zeny: va al final, por lo que rinde.
- El panel muestra las 5 primeras.
- Las armas no entran: las elige el cálculo de armas.

### Lo que hay que saber

- El «cuándo» de una compra sigue la regla del viaje a la tienda: hasta el 60 % del saldo, sin bajar de la reserva (la de «Límites»
  o el 25 % del saldo, la mayor). Si varias alcanzan una por una pero no todas juntas, el viaje lleva primero lo de su fase.
- El «cuándo» de un refino sigue la regla de la forja: hasta un cuarto del saldo, sin bajar de la reserva.
- Sin los pesos medidos con el motor, lo que rinde va en puntos de DEF y el panel lo dice. En ese caso, un nivel de refino del arma
  vale lo mismo que uno de armadura; medido, vale el ATK que da.
- Las horas salen de lo que el motor calcula que gana por hora en su mapa. Para el que solo apoya no hay horas.
- Ejemplo, en las pruebas (Redingo en el 44, con 600.000 z, Elunium y Oridecon, sin los pesos medidos):
  1. los refinos seguros del Broquel, las Gafas de Protección y la Sobrepeliz;
  2. los dos Rosarios de su fase;
  3. la Tsurugi a +1;
  4. las Botas y la Cota de Malla de +4 a +5 (48 %);
  5. el Manteau y el Escudo, de antemano.

  Todo, «ya».

### Comprobado

- `ProximasMejorasV234Test` (3 pruebas):
  - junta compras y refinos con lo que rinden, lo que cuestan y cuándo, en orden; lo arriesgado rinde menos por zeny que lo seguro;
  - dice lo que falta para comprar (con las horas) y para refinar (el material);
  - sin nada que comprar ni refinar, no hay mejoras.
- El núcleo, en verde. La app, en «Pruebas».

## El progreso de cada día, y el equipo de ahora frente al anterior (v1.235, 14-dic-2026)

**Pedido** (Angel, el mismo de la v1.229): que vayan mejorando como personajes. Este es el paso 6 de la fase 8
(`PLAN_PROGRESION.md`): medir que mejoran.

### Lo que pasaba

- No había forma de ver si un cambio de equipo subió lo que rinde. El historial de combate guarda ventanas de un minuto con el daño y los
  abates, pero no la EXP, las muertes ni las pociones. Además, su perfil cambia al subir de nivel, así que no compara un equipo con otro.
- **La EXP ganada contaba mal las muertes.** Al morir, el juego quita el 1 % de la EXP que pide el nivel (lo dice su wiki). La app tomaba
  esa bajada como una subida de nivel y sumaba casi un nivel entero a la EXP ganada (y a la EXP por hora).

### Qué cambia

**1. El progreso de cada día** (`ProgresoDiario`; `Registro.anotarProgreso`, cada 15 s con el historial)
- Por personaje (la principal y los acompañantes), por día, mapa, equipo puesto y si caza en grupo, suma:
  - el tiempo cazando;
  - la EXP;
  - los abates propios;
  - las muertes;
  - las pociones de cura que bebe (las que compra no).
- Solo cuenta lo cazado: con el bot, en un mapa, sin tienda. Con el pase o el piloto de misiones no cuenta (cazan un solo monstruo).
- Una muerte cuenta aunque la foto siguiente ya lo vea en la ciudad. Ese tramo no suma nada más.
- Vuelve a contar desde ahí si un contador baja (otra sesión) o si pasan más de 95 s entre dos fotos.
- Se guardan los últimos 14 días, con el historial de combate (cada 5 min y al detenerse).
- El equipo de cada suma es lo puesto, con su refino y sus cartas. La munición y los trajes no cuentan: no cambian lo que rinde.

**2. En el panel «Progresión»**
- **«Hoy»:** el tiempo cazando, la EXP (y por hora), los abates (y por hora), las muertes y las pociones. También lo del último día
  anterior con datos.
- **«Con su equipo»:** en su mapa, y en las mismas condiciones (solo o en grupo), compara lo que rinde con el equipo de ahora y con el
  anterior. Cuenta lo de los 14 días y pide 30 min o más con cada uno. Muestra:
  - la EXP y los abates por hora de cada equipo, y cuánto cambió;
  - las muertes y las pociones por hora;
  - qué cambió del equipo: «Escudo en lugar de Broquel +4», «Botas +4 → +5», «Cota de Malla con la Carta…», «Cinturón [1] (antes,
    nada)», «sin Rosario».

**3. La EXP ganada, al morir** (`ExpGanada.entre`)
- Si la EXP baja como mucho el 2 % de lo que pide el nivel, murió: no se cuenta nada. Si baja más, subió de nivel: se cuenta lo que
  faltaba más lo de ahora, como antes.
- Vale para la principal y para los acompañantes.

### Lo que hay que saber

- En grupo, la EXP se reparte y los abates propios dependen de los demás. Por eso la comparación en grupo es solo con lo de grupo, en el
  mismo mapa.
- Lo que rinde un mapa también cambia con la gente en el canal y con el nivel. La comparación ayuda a ver la tendencia; no mide solo
  el equipo.

### Comprobado

- `ProgresoDiarioV235Test` (5 pruebas):
  - suma lo cazado entre fotos seguidas y vuelve a contar si un contador baja o hay un hueco; las pociones compradas no cuentan; la
    muerte, aunque la foto siguiente ya no lo vea cazando;
  - compara el mismo mapa con el equipo de ahora y el anterior (30 min o más con cada uno); no mezcla solo con grupo ni otro mapa;
  - dice lo que cambió del equipo; la munición y los trajes no cuentan;
  - al morir, la EXP que baja no cuenta como subir de nivel; el tramo con la muerte solo la suma;
  - guarda 14 días y se lee como se guardó.
- El núcleo, en verde. La app, en «Pruebas»: la primera vuelta no compiló (el progreso quedó declarado entre los abates propios y su
  `private set`); se corrigió en el commit siguiente, antes de pasar a `main`.

## El equipo según el mapa (v1.236, 14-dic-2026)

**Pedido** (Angel, el mismo de la v1.229): que vayan mejorando como personajes. Este es el paso 7 de la fase 8
(`PLAN_PROGRESION.md`): el equipo según el mapa.

### Lo que pasaba

- La build y su revisión eligen una pieza por ranura para todos los mapas. Una pieza de la mochila que rinde más en un mapa (el Escudo
  [1] con la Carta Sapo de Thara, donde casi todo es humanoide) no se ponía nunca. Si no era de la build, se vendía en el siguiente
  viaje a la tienda.
- La proyección de una pieza (`Proyeccion.conPieza`) la tomaba siempre como de tienda: a +0 y sin cartas. Lo que suman sus cartas (la
  Carta Pupa: HP +700) no contaba, y lo de las cartas de la que sale tampoco se quitaba.

### Qué cambia

**1. La pieza propia, proyectada con todo** (`Proyeccion.conPiezaPropia`)
- La DEF de su refino.
- Lo que suman sus cartas a lo que muestra el servidor (atributos, HP, DEF, precisión…). Lo de las cartas de lo que sale se quita (ya
  estaba en sus números).
- Lo que se aplica al pegar o al recibir (el % contra una raza, lo que quita el Sapo de Thara), en sus efectos.
- Un accesorio, en la ranura que se pida. Las armas no: las elige el cálculo de armas.

**2. La elección, con el motor, en el mapa donde caza** (`EquipoDelMapa.elegir`, en cada vuelta del autopiloto, con «Comprar y
refinar equipo»)
- Prueba cada pieza de la mochila que se puede poner en lugar de lo que lleva en esa ranura. Solo las sanas, de su clase y su nivel; sin
  armas, munición ni lo que piden sus misiones.
- La elige si:
  - sube la EXP por hora un 3 % o más sin subir el riesgo; o
  - para quien recibe los golpes (el tanque o el que caza solo): baja el riesgo, o gasta al menos un 15 % menos de pociones, sin que la
    EXP por hora baje más de medio por ciento.
- Primero lo que baja el riesgo; después, lo que más EXP da.
- Como mucho 10 piezas por vuelta (cada una es una cuenta del motor por mapa): primero las que tienen cartas.
- El que solo apoya no: el motor no mide sus curas.
- El servicio se la pone si sigue en ese mapa y con la pieza en la mochila, y lo anota: «Equipo según el mapa (Alrededores de Geffen
  (12)): me pongo Escudo [1] con la Carta Sapo de Thara en lugar de Escudo: 31 % menos pociones.»

**3. Lo elegido se recuerda por personaje y mapa** (`EquipoDelMapa.Memoria`, con el historial de combate)
- Mientras caza en ese mapa, la revisión de la build no se lo quita (`DeLaMochila` con las ranuras fijas). En otro mapa vuelve lo de la
  build.
- En ese mapa no se vuelve a cambiar la misma ranura antes de 30 min: la proyección y los números del servidor pueden no coincidir.
- Lo de la mochila también se prueba en los otros dos mapas donde más caza (1 h o más en los últimos 14 días;
  `ProgresoDiario.mapasFrecuentes`), solo si cambió lo que se prueba o cada 30 min. Lo que rinde más ahí se guarda para cuando vuelva.
- Lo guardado no se vende ni va al armazém mientras quepa en el 10 % de su peso máximo, lo más reciente primero. Se olvida a los 7 días
  sin usarlo.
- La forja no refina lo puesto por el mapa que no es de su build (es de un solo mapa, y en la forja ya no está en ese mapa). Tampoco
  sale en «Próximas mejoras».

**4. En el panel «Progresión»:** «Equipo según el mapa»: lo elegido en cada mapa, con lo que gana, y lo que se guarda para cuando cace
ahí.

### Lo que hay que saber

- Las cartas solo se encajan en las piezas de la build, y lo que cae de los monstruos no trae cartas. Una pieza con cartas en la
  mochila suele ser una que pusiste tú.
- Sin el peso máximo todavía (recién conectado), no se guarda nada aparte: se vende como antes.

### Comprobado

- `EquipoDelMapaV236Test` (4 pruebas):
  - la pieza propia se proyecta con su refino y sus cartas; lo de las cartas que salen se va; el Sapo de Thara va en sus efectos;
  - un Cruzado con el Escudo [1] con el Sapo de Thara en la mochila: con los Cobolds (todos humanoides) se lo pone (31 % menos
    pociones); en el Campo de Prontera (sin humanoides), no; con la ranura en pausa, tampoco; ni la rota ni la de otra clase o nivel;
    como mucho 10 piezas, primero las que tienen cartas;
  - lo elegido se recuerda por mapa; ahí la revisión no cambia esa ranura y sí las demás; la forja no refina lo que no es de la build;
    se guarda mientras quepa en el 10 % del peso; se olvida a los 7 días; se guarda y se lee igual;
  - los mapas donde más caza, de más a menos horas.
- El núcleo, en verde. La app, en «Pruebas».

## La copia del juego, completa (v1.237, 14-dic-2026)

**Pedido** (Angel): buscar, bajar e investigar la información más actualizada del juego, o un script que la baje completa.

### Lo que pasaba

- La copia del cliente (`herramientas/cliente-del-juego.py`, rama `cliente-del-juego`) bajaba el cliente, la wiki de su manifiesto,
  el motor y las notas de parche. El cliente pide además 8 archivos que no se copiaban (los mismos que usa `MotorWikiActivity`).
- Una copia por las notas, con el mismo cliente, perdía `cliente-anterior/`.

### Qué cambia

**1. Se copia todo lo que el cliente pide** (`EXTRAS`):
- `datos/fichas-de-item.json`: la ficha de cada ítem (2.325): peso, rareza, mejor chance de drop, tipo y trabas (no se tira, no se
  cambia, no se vende…);
- `datos/classes-dos-itens.json`: qué clases usan cada ítem (934);
- `datos/areas-de-skill.json`: el área de cada habilidad por nivel (39);
- `i18n/es/catalogo.json.gz` e `i18n/en/catalogo.json.gz`: la traducción oficial del juego al español (21.903 frases y 2.933
  modelos) y al inglés;
- `wiki/exemplos.json` (los personajes de ejemplo del motor), `wiki/motor.json` (el manifiesto del motor, con la revisión de su
  código) y `novidades/ultima.json` (la última nota).

Se bajan en cada vuelta (unos 5,5 MB; la copia entera tarda unos 10 s) y su huella (sha-256) va en `versao.json` (`extras`). Si
cambia alguno, se copia aunque el cliente, la wiki y las notas sigan iguales, y `HISTORIAL.md` dice cuál y cuánto trae. Si uno no
se puede bajar, queda el de la copia anterior con su huella, y el historial lo dice.

**2. La revisión del código del motor** (`revDoCodigo`) va en `versao.json` (`motor.codigo`). Si cambia, el historial lo dice.

**3. `cliente-anterior/` se conserva** cuando la copia es por otra cosa y el cliente sigue igual.

**4. `CLAUDE.md`** describe los archivos nuevos.

### Lo que encontró la copia nueva (pendiente para la app)

`wiki-oficial.py` con la copia de ahora no cambia nada: monstruos, objetos, precios, tiendas, habilidades y mapas están al día, y el
motor es el 273. Lo que no mira:
- **Los drops de los monstruos son los del volcado de noviembre** (`armar-juego.py`): `wiki-oficial.py` corrige los monstruos pero
  no sus drops.
  - El equipo que sueltan los monstruos comunes cae a 2/3 desde la 1.0.10 (28-nov): 538 drops.
  - En la Guarida de los Jefes todo cae a la mitad, y el equipo a un tercio: 300 drops. Por ejemplo, el Yelmo de Goibne cae al 10 %
    del Pesar de Thanatos; las guías calculadas dicen 15 %.
  - El Minério de Oridecon y el de Elunium caen de 219 monstruos (0,5 % cada uno). La app no lo sabe, aunque los cuenta como
    materiales de mejora (`materialesMejora`).
  - El Velho Álbum de Cartas y unos pocos materiales cambiaron.
- **3 mapas tienen otra población**: la Fábrica de Einbroch (2) tiene 100 Papel (la app, 50); la Guarida III suma al Líder Cobold y
  al ArchAngeling, y la IV a la Valkyrie. `wiki-oficial.py` solo agrega los mapas que faltan; no rehace los que ya están.
- **El respawn de la Guarida** (10 a 20 min) no está en el motor de caza: ahí calcula muchos más abates por hora de los que hay.
- **La traducción oficial al español** nombra distinto 1.364 de los 1.962 objetos que traduce, sin contar mayúsculas (la app dice
  «Avelana» y «Espina de Porco-Espina»; el juego, «Bellota» y «Púa de Puercoespín»). Traduce frases exactas: «Estilingue» es a la
  vez un material y una habilidad, y sale «Flecha Honda» (la habilidad) para los dos. De los monstruos traduce 271, y a 232 les deja
  el nombre en inglés.
- **La nota 1.1.13 (12-dic), la de los músicos, no se revisó.** La fuerza nueva de la Flecha Melódica, el Volcán de Flechas y el
  Tirachinas ya está (viene de la wiki: la Flecha Melódica del Bardo, ×1,95). Lo que la app imita a mano, no:
  - Lições de Música (con instrumento) y Lições de Dança (con látigo) suman +4 de ATQ por nivel (motor: `atkPorNivel: 4`), y
    `Maestrias.kt` no las cuenta;
  - quien toca o baila recibe el 10 % de su propia canción (toda, con Espírito dos Artistas). La app no se la suma, y su aviso dice
    «quien toca no recibe la canción» (`AvisosDelBot`).

### Comprobado

- Copia completa desde el juego (cliente 2.0.0-20261213115504, wiki 1d7ddfb014): los 8 archivos nuevos, con lo que trae cada uno en
  el historial.
- Segunda corrida contra esa copia: «Sin cambios … extras iguales» (cambio=no).
- Con un archivo que da 404: queda el de la copia anterior, con su huella, y el historial lo dice.
- Con el mismo cliente, `cliente-anterior/` sigue en la copia nueva.
- No toca la app ni el núcleo.

## El botín de la wiki, la Guarida de los Jefes y los músicos del parche 1.1.13 (v1.238, 14-dic-2026)

**Pedido** (Angel): «Sí, pásalo a main y empieza la v1.238, cuando termines haz merge». La v1.238 es lo que la v1.237 dejó pendiente
para la app.

### Lo que pasaba

- Los drops de los monstruos eran los del volcado de noviembre (`armar-juego.py`): sin los 2/3 del equipo del parche 1.0.10, sin la
  mitad de la Guarida y sin los minerales. «Dónde cae» venía de ese volcado: los mapas que `wiki-oficial.py` agregó después no estaban.
- `wiki-oficial.py` solo agregaba los mapas que faltaban; no rehacía la población de los que ya estaban.
- El motor de caza no sabía que en la Guarida los monstruos tardan de 10 a 20 min en volver, ni que ahí todo cae a la mitad.
- Las Lições de Música y de Dança no sumaban ATK, y a quien toca no le llegaba nada de su canción (desde el parche 1.1.13, el 10 %).

Con el teléfono conectado, el Codex del servidor ya mandaba sobre los drops de `juego.json` (`DropsDelServidor`, desde que llega a los
15 s de cazar). Lo de `juego.json` es lo que se usa antes de eso, en las pruebas y en las herramientas (las guías calculadas).

### Qué cambia

**1. El botín de la wiki** (`wiki-oficial.py`): el de los 456 monstruos, como lo da la wiki (387 cambian, en 1.318 objetos).
- El equipo que sueltan los monstruos comunes, a 2/3: la Faca del Poring, 3 % → 2 %.
- En la Guarida, lo de los que solo viven ahí, a la mitad: el Yelmo de Goibne del Pesar de Thanatos, 30 % → 10 %; el Broche [1] de la
  Libélula, 90 % → 30 %.
- Los minerales de Oridecon y de Elunium: los sueltan 279 y 288 monstruos (antes 60 y 69), casi todos al 0,5 %. Cuadra con las fichas
  de ítem del servidor (`datos/fichas-de-item.json`: la mejor chance de cada uno, 8 % y 10 %).
- Las cartas sin número en la wiki quedan con 1 en 10 000 (la estimada, como antes).

**2. La población de todos los mapas de caza** de la wiki (los de caza y los de la Guarida), no solo los que faltaban. Cambian 5: la
Fábrica de Einbroch 2 (100 Papel; antes 50), la Guarida III (el Líder Cobold y el ArchAngeling), la Guarida IV (la Valkyrie y el
Wounded Morocc) y los Campos de Rachel 03 y 04 (el Atroce, su MVP). El HP promedio y el zeny por 100 monstruos se rehacen con el botín nuevo (cambia
el zeny de 227 mapas; la mediana, −3 %). Lo que el juego dice de la reaparición va en cada mapa: `rs` (segundos, el promedio de
`respawnSeg` y `respawnAteSeg`; solo si pasa de 2 min) y `cv` (la Guarida).

**3. «Dónde cae» de todos los objetos**, rehecho con el botín y la población nuevos (808 cambian; 1.504 caen de algún monstruo). El Velo
de Morpheu (la Aliza, en la Fábrica de Robos 2) y el Anillo (la Isilla, en el Santuário de Rachel 1) no lo tenían, y ahora la lista de farmeo los busca: el Velo
para el Sacerdote de apoyo (rinde más que la Sobrepeliz), el Anillo para el Asesino (rinde más que el Anillo de Plata).

**4. La Guarida de los Jefes en el motor** («Covil dos Chefes: só mini-chefes, 2 de cada. Eles voltam de 10 a 20 minutos depois de
caídos e soltam itens com metade da chance», texto del juego):
- **No se matan más de los que vuelven** (`MotorDeCaza.conReaparicion`): con N monstruos que se atacan, que vuelven a los 15 min,
  como mucho N × 3.600 / (900 + segundos por abate) por hora. Un Caballero 94 contra 8 de la Guarida I: 31 abates por hora (antes
  200). Lo mismo en grupo (`CazaEnGrupo`). En la espera también se regenera: cuenta menos pociones. El rendimiento lo dice en sus
  notas («Aquí los monstruos tardan ~15 min en volver…») y lleva la espera aparte (`Rendimiento.segEspera`).
- **El botín, a la mitad para los que también viven fuera** (`DatosDelJuego.monstruo(id, mapa)` y `factorBotin`; `MonstruoInfo.factorBotin`):
  la wiki ya da a la mitad el de los que solo viven en la Guarida, pero no el de los demás (el Papel, la Mosca Cazadora, el Shinobi:
  15 de los 19 de la Guarida II). Vale en el motor de caza (zeny, peso, objetos por hora), el plan de farmeo, los materiales por hora,
  el autopiloto y «dónde cae» (de la wiki y del Codex). La carta estimada no cambia.
- **El Codex del servidor**: las fichas de ítem del servidor dan la chance entera de los que solo viven en la Guarida (el Yelmo de
  Goibne, 20 %), y la wiki, la mitad (10 %). Si el Codex también la da entera (en la mayoría de sus objetos, al menos 1,5 veces la de
  la wiki), la app la deja a la mitad, como la wiki (`DropsDelServidor.aLaMitadSiVienenEnteras`); si ya viene a la mitad, no la toca.

**5. Los músicos del parche 1.1.13** (12-dic):
- **Lições de Música y Lições de Dança: +4 de ATK por nivel** con instrumento o con látigo (`Maestrias`; el motor del juego las tiene en
  su tabla de maestrías, `atkPorNivel: 4`). Con otra arma no suman, y al probar otra arma se vuelven a contar (`Asesor`).
- De esa misma tabla, las dos que la app tampoco contaba: **Maestría en Hacha** (+3 por nivel, Alquimista) y **Estudio de Libros** (+5
  por nivel con libro, la regla de este servidor; 3 en el juego original).
- **A quien toca le llega el 10 % de su canción** («Canção solo: quem toca ou dança também recebe 10% do efeito da própria canção ou
  dança. Com Espírito dos Artistas, recebe o efeito completo»): las 7 canciones y danzas solo; cada número ×0,1, sin decimales, como
  el motor (`kr`). Con el Espíritu de los Artistas, entera. Como antes, el bot solo toca con alguien del grupo cerca: sola, ni la suya.
  Una Odalisca con Sibilo 10 da +35 de precisión al grupo y a ella le llegan +3.
- El aviso del bot, como el del juego: «solo suena con alguien del grupo cerca (quien toca recibe solo el 10 % del efecto; entero con
  el Espíritu de los Artistas)».

**6. Las guías calculadas** citan los drops nuevos (`herramientas/builds-calculadas/salida/*.json`): el set de Goibne, 15 % → 10 %;
el Broche de la Libélula, 45 % → 30 %; el equipo de los monstruos comunes, a 2/3 (0,15 % → 0,1 %…). Los de los MVP no cambian.

**7. `CLAUDE.md`**: `wiki-oficial.py` también trae el botín, la población y «dónde cae», y cómo corregir las guías si cambian sus drops.

### Lo que queda

- La traducción oficial al español (`i18n/es/catalogo.json.gz`) no se usa: la app sigue con sus nombres.
- La Maestría en Lanza montado en el Peco (+5 por nivel en el motor; la app cuenta 4) y Correr del Taekwon (+10 con el puño) no se
  cuentan.
- En la Guarida, el tope de abates es el de quien caza solo: con otros jugadores cazando ahí, se reparten.

### Comprobado

- `wiki-oficial.py` con la copia del 14-dic (wiki 1d7ddfb014): 387 monstruos con otro botín, 5 mapas con otra población, 808 objetos
  con otro «dónde cae». Corrido otra vez: sin cambios.
- Pruebas del núcleo: 1.021, todas bien. Nuevas: `GuaridaV238Test` (la reaparición y la marca de los 4 mapas, el tope de abates, la
  espera en el motor y en grupo, la mitad del botín, el Codex entero y a la mitad, el botín, la población y «dónde cae») y
  `BardosV238Test` (las lecciones, la hacha y el libro, la canción propia al 10 % y entera con el espíritu, sola sin nada, el aviso).
- Cambian 5 pruebas que fijaban lo de antes: la Nariz de Payaso (12 → 8 en 10 000), el Oridecon de moc_fild02 (ahora también lo
  sueltan el PecoPeco y el Porcellio), las dos listas de farmeo del Sacerdote (con el Velo de Morpheu), la del Asesino (con el
  Anillo) y el Crepúsculo del Bardo (a él, +2 %).
- La app, en «Pruebas».

## Las builds trascendidas (v1.239, 14-dic-2026)

**Pedido** (Angel): «Todavía falta detallar las builds para el renacimiento etc, correcto?»; y después: «Si agregala, haz las builds
que uso actualmente y una de arquero». Es la fase 9 de `PLAN_PROGRESION.md`.

### Lo que pasaba

- Desde la v1.185 el personaje renace solo (Base 99 y Job 50) y pasa por Aprendiz T, la 1ª clase T y la 2ª trascendida con el camino
  de su build. Pero seguía la build de su clase base:
  - las fases de atributos de la base no cuentan los 52 puntos de más de la trascendencia;
  - las habilidades de la 2ª trascendida (Aura de Espada, Escudo Reflectante, Assumptio, Visión Total…) no estaban en ninguna build,
    y los 20 puntos de habilidad de más del job 70 se iban de relleno.
- El bot solo conocía como apoyo esas habilidades si el juego las anunciaba como tales. Assumptio y Kyrie Eleison se quitan una a la
  otra en el juego, y nada impedía que el bot tuviera las dos.
- Berserk y Sacrificio del Mártir no estaban excluidas: si el juego las ofrecía como apoyo, entraban al bot, y se podían aprender de
  relleno.

### Qué cambia

**1. La parte trascendida de una build** (`Build.trascendida`, `juego.json › buildsTrascendidas`)
- Una build puede traer lo que sigue después del renacimiento:
  - nombre y resumen;
  - atributos por fase y habilidades con su orden (`etapas`);
  - porqué, cuidados y cálculos.
- El camino, el equipo y las cartas son los de la base.
- `BuildsTrascendidas.aplicar` (al leer los datos) la engancha en la build con su mismo id. Solo si su clase es la trascendida de la
  última clase de la base (Lord_Knight → Knight).
- `Build.paraClase(job)` da la parte trascendida si el personaje está en una clase trascendida (Aprendiz T en adelante, 4001–4022). Si
  no, da la base.

**2. La app la sigue sola**
- La sesión (`Sesion.seguirBuild`) reparte los puntos con la parte que vale para su clase.
- El servicio vuelve a aplicar la build con cada ficha nueva, también con la del cambio de clase: al renacer pasa sola a la parte
  trascendida. El registro dice: «Build: sigo «Lord Caballero — …», lo que sigue a «Caballero — …» después del renacimiento, con los
  puntos libres.»
- La build elegida sigue siendo la misma (mismo id). El cambio de clase sigue el mismo camino y pide lo mismo: que la build la hayas
  elegido tú.
- El autopiloto, los acompañantes y la pantalla usan la misma parte (`Autopiloto.build`, `Acompanante.build`,
  `PersonajePrincipal.build`).
- `AsesorDeBuild` compara a un renacido con la parte trascendida de cada build.

**3. En la pantalla**
- En la guía de builds, la lista marca «CON SU PARTE TRASCENDIDA».
- Dentro de la build, el selector «Antes de renacer / Trascendida». De entrada muestra la que sigue el personaje.
- La parte trascendida muestra:
  - su camino (Aprendiz T › 1ª clase T › 2ª trascendida);
  - sus atributos y habilidades;
  - su porqué, sus cuidados y sus cálculos.
- El equipo es el de la base.
- En BOT (la pantalla nueva), un renacido ve el nombre y las fases de la parte trascendida.

**4. Las habilidades trascendidas en el bot** (`CatalogoDeApoyo`, `ConfigDeRol`)
- Si el juego no las clasifica:
  - Aura de Espada (355), Escudo Reflectante (252) y Visión Total (380) van como apoyo propio;
  - Assumptio (361) va al grupo, al tanque como Kyrie.
- Con Assumptio en la lista, Kyrie Eleison no va: el juego quita una al poner la otra, y en cada vuelta se iría el SP. El diagnóstico
  dice: «con Assumptio no se pone: el juego quita una al poner la otra».
- Berserk (359) y Sacrificio del Mártir (368):
  - no van solas en el bot: se encienden a mano, como esconderse o Santuario;
  - no se aprenden de relleno (`Sesion.NUNCA_DE_RELLENO`).
- Bloqueo (249) sigue como antes: solo para el tanque del grupo. Sola, la app no lo pone.

**5. Las cuatro builds** (números del motor de combate del juego; abates por hora frente a la base al mismo nivel, del 55 al 99)
- `cavaleiro-lanca` → **Lord Caballero — Lanza, Perforar y Aura de Espada (a pie)**: Perforar 10 sostenido con INT, y Aura de
  Espada 5.
  - +20–35 % (al 70, Grand Orc y Kaho: 935 contra 777).
  - Sin Perforar en Espiral ni Lanza Dínamo (gastan el SP de Perforar), y sin Berserk.
- `templario-crux` → **Paladín — Crux Divinum y Escudo Reflectante**: Escudo Reflectante 10, que devuelve el 40 % del daño cuerpo a
  cuerpo. +14–57 %.
- `sacerdote-suporte` → **Sumo Sacerdote — Apoyo de grupo con Assumptio y Meditatio**: Assumptio 5 en lugar de Kyrie, y Meditatio 10.
  Al 99, frente al Sacerdote:
  - Curar, 2.721 por uso (2.184);
  - SP que recupera con Magnificat, 1.923 por minuto (1.323).
- `cacador-dex` → **Francotirador — DEX/AGI con Visión Total y halcón**: Visión Total 10. +31–42 %.
- Stravline (Justiceiro) no renace: el Justiceiro no tiene clase trascendida.

**6. Las herramientas**
- `herramientas/builds-trascendidas/`:
  - los scripts que las calculan con el motor del juego (`LEEME.md`);
  - `preparar.py`, que arma la carpeta de trabajo desde una copia del cliente;
  - la salida: `salida/trascendidas.json`, el informe `trascendidas.md` y `numeros.json`.
- `herramientas/builds-trascendidas.py` valida y escribe `juego.json › buildsTrascendidas`. Comprueba:
  - que exista la build base;
  - que la clase sea su trascendida;
  - que los cálculos estén en palabras.

### Lo que hay que saber

- Solo estas 4 tienen parte trascendida. Las otras 35 builds que pueden renacer siguen con la base después del renacimiento (fase 9.4
  del plan).
- El equipo es el de la build base. Al renacer, lo que pide nivel espera en la mochila: la Alabarda, el 33; la Armadura Metálica, el
  40. La Flamberge y el Arco de Caza esperan al cambio a la 2ª trascendida.
- El Paladín no tiene Bloqueo cuando caza solo: la app solo lo pone al tanque del grupo. Sus cálculos son con Bloqueo, como los del
  Cruzado.
- En el Francotirador, Tiro Certero (382) es relleno. Aun así, el planificador de ataque puede elegirla si estima que rinde más, como
  con cualquier habilidad aprendida.
- Nombres:
  - los textos de las trascendidas usan la traducción oficial del juego: Golpe de Escudo, Escudo Bumerán, Escudo Reflectante, Tiro
    Certero, Aguante;
  - algunas builds base tienen todavía los nombres de antes: Castigo Divina, Escudo Bumerangue, Escudo Reflector, Tiro Necesario,
    Vigor.

### Comprobado

- `BuildsTrascendidasV239Test` (7 pruebas):
  - las 4 builds de hoy traen su parte trascendida, con el camino, el equipo y las cartas de la base;
  - `paraClase` da la base hasta el renacimiento y la trascendida desde Aprendiz T;
  - las fases caben en `puntos(n) + 52`, sin huecos y sin bajar nada;
  - con el árbol de habilidades del servidor de cada clase, la app aprende 9, 39 y 69 puntos (117 en total) y llega a todas. El Lord
    Caballero empieza la 2ª trascendida con Pericia con Lanza y Perforar;
  - la sesión sigue la parte trascendida como Paladín (4015) y como Espadachín T (4002), y la base como Cruzado (14). El registro lo
    dice;
  - el asesor pone primero `cavaleiro-lanca` a un Lord Caballero y lo compara con su parte trascendida;
  - Assumptio deja fuera a Kyrie, también al mezclar con la configuración del servidor. Berserk y Sacrificio nunca van; Aura de
    Espada, Escudo Reflectante y Visión Total, sí.
- `node disenar.mjs` y `node validar.mjs`: 4 builds, 0 errores, 0 avisos.
- Con `preparar.py`, desde la copia del cliente (motor 11ea5eb585-b702269023, el mismo de `juego.json`) y con el `juego.json` de la
  v1.238, sale lo mismo, byte a byte.
- El núcleo (ya con lo de la v1.238): 184 archivos de prueba, 1.028 pruebas, todas bien. La app, en «Pruebas».

## La lanza montada, los nombres del juego en español y la Guarida con otros (v1.240, 14-dic-2026)

**Pedido** (Angel): «Continúa con lo restante»: lo que la v1.238 dejó en «Lo que queda». (La v1.239 fue la de las builds
trascendidas, de otra sesión del mismo día.)

### Lo que pasaba

- Montado en el Peco Peco, la Maestría de Lanza suma 5 de ATK por nivel (el motor del juego, `atkPorNivelMontado`); la app contaba 4.
  Montado con lanza, además, al mediano se le pega como al grande (100 % en vez de 75 %), y la app no lo sabía.
- Blandir Lanza (Brandir Lança) solo sale montado (`Requires.State: Riding`); a pie, la app la contaba igual.
- La Velocidad del Taekwon (Corrida) suma 10 de ATK por nivel sin arma, y no se contaba.
- Los nombres los ponía el traductor palabra por palabra de la app: «Lunático», «Velo de Morpheu», «Fábrica de Robos», «Maestro Espada
  y Lanca». El juego en español dice «Lunatic», «Manto de Morfeo», «Fábrica de Robots» y «Espadas y Lanzas». Algunas notas del combate
  seguían en portugués («Lições de Música», «Flagelo do Mal»).
- En la Guarida de los Jefes, el tope de abates de la v1.238 suponía que cazabas solo. Los monstruos que vuelven se reparten con los
  demás del canal.

### Qué cambia

**1. Montado en el Peco Peco** (el motor del juego, `pc_isriding`). La app lo sabe por el ícono de estado «Riding» (27) que manda el
juego, del principal y de los acompañantes (`Luchador.montado`). Si no lo sabe, cuenta como antes.
- **La Maestría de Lanza suma 5 por nivel montado** (battle.cpp:2349-2352): con nivel 10, +50 de ATK en vez de +40. La nota dice
  «Maestría en Lanza (montado) +50 ATK». También cuenta al probar otra arma (`Asesor`).
- **Con lanza, al mediano le pega como al grande** (status.cpp:4238-4244, `medioComoGrande`): contra los medianos, de 75 % a 100 %.
  Vale en los golpes, la Gran Cruz, el Terror Ácido y la pelea (`MotorDeCaza.castigoDeTamano`). La nota dice «montado con lanza: al
  mediano como al grande».
- **Blandir Lanza solo sale montado**: a pie, el bot no la elige (`EstrategiaDeHabilidades.compatible`). Si está en su lista, la nota
  avisa: «Blandir Lanza: solo sale montado en el Peco Peco».
- **La Velocidad del Taekwon suma 10 de ATK por nivel sin arma** (battle.cpp:2373-2375): con nivel 10, +100.

**2. Los nombres como en el juego en español**, de la traducción del propio juego (`i18n/es/catalogo.json.gz` de la copia del cliente):
- `herramientas/catalogo_oficial.py` usa el catálogo como el cliente. Primero busca el texto exacto. Después, los modelos con huecos
  (los de más letras primero). Por último, por segmentos y por lista. Lo que el catálogo no traduce, el juego lo muestra tal cual.
- `wiki-oficial.py` les pone ese nombre a los objetos (cambian 1.538), los monstruos (257), los mapas (175), las habilidades de ataque
  (89) y las tiendas (22). El nombre en portugués queda el de la wiki, que es el que manda el servidor: con él la app sigue traduciendo
  lo que dice el juego.
  - Los monstruos, en el juego en español, siguen en inglés: «Lunatic», «Savage Babe», «Fallen Bishop Hibram».
  - Objetos: «Manto de Morfeo» (antes Velo de Morpheu), «Clip [1]» (Broche [1]), «Bufanda» (Sobrepeliz), «Manto» (Manteau), «Toga del
    santo» (Manto Sagrado), «Calzado» (Zapatos), «Birreta» (Solideo), «Carta Rana Thara» (Carta Sapo de Thara).
  - Mapas: «Campo de Geffen (12)», «Interior de la pirámide (F3)», «Fábrica de Robots (2)». Los que el catálogo no traduce quedan con
    el rótulo de la wiki, que casi siempre es igual en los dos idiomas.
  - Tiendas, con su rótulo oficial: «Espadas y Lanzas (plaza de Prontera)» (antes «Maestro Espada y Lanca»). Las de la plaza no están
    en el catálogo y su rótulo lo traduce el traductor de la app. La tienda se sigue reconociendo por su NPC.
- **Las habilidades de las builds también**: `juego.json` trae `nombresHabilidades`, las 419 habilidades que el catálogo traduce.
  Cada build toma esos nombres al cargarse (`Build.conNombresOficiales`), incluidas las calculadas y las escritas en la app (las del
  Pistolero). También la parte trascendida de la v1.239: «Maestría de Lanza» (antes «Pericia con Lanza»), «Cruz Sagrada» (antes
  «Crux Divinum»), «Ojo de Buitre» (antes «Ojos de Águila»). Otros ejemplos: «Disparo Doble» (antes «Ráfaga de Flechas»), «Habilidad
  Básica». Las que se escriben igual en los dos idiomas («Curar», «Kyrie Eleison») quedan como estaban.
- **Las notas del combate que seguían en portugués**, en español: «Lecciones de Música», «Lecciones de Baile», «Flagelo del Demonio» y
  «Azote Bestial».
- Lo que el juego deja raro queda igual que en el juego: la tienda de armas de Prontera se llama «Espadas e Instrumentos», y la
  mochila de mascota, «Inventario».

**3. La Guarida con otros jugadores** (`MotorDeCaza.conReaparicion`): los monstruos que vuelven son para todos los del canal. Con N
jugadores más (los del canal, sin ti ni tu grupo: los del canal que la app vio al entrar o, si no lo vio, la parte del mapa que suele
tener el canal más vacío), a ti o a tu grupo te toca uno de cada N + 1.
- Un Caballero 94 contra 8 monstruos de la Guarida I: 31 abates por hora solo; con 3 jugadores más en el canal, 8.
- La nota lo dice: «Con 3 jugadores más en tu canal, te toca uno de cada 4 de los que vuelven».
- Vale en el motor, en grupo, en el autopiloto y en el plan de farmeo.
- Al abrir la app cazando en un mapa, antes de ver los canales, la cuenta del catálogo ya no te incluye a ti ni a los de tu grupo que
  están ahí (`Autopiloto.jugadores`). Antes, en la Guarida, te repartías contigo mismo.

**4. `CLAUDE.md`**: `wiki-oficial.py` también toma los nombres de `i18n/es/catalogo.json.gz`, que en la copia está junto a `wiki/`.

### Lo que queda

- Los textos escritos en la app siguen con sus nombres:
  - las clases: «Odalisca» y «Templário» (en el juego, «Bailarina» y «Cruzado»);
  - la mayoría de las notas del combate y de los buffs: «Maestría en Espada» y «Grito de Guerra» (en el juego, «Maestría de Espada»
    y «Rugido de Batalla»);
  - los textos de las guías: los «por qué» de las calculadas y las guías del Pistolero.
- Lo que manda el servidor (misiones, avisos) lo sigue traduciendo el traductor de la app. Los modelos del catálogo también traducen
  esos textos, pero el teléfono no los tiene.
- Montado, el ASPD y el peso son los que dice el servidor. Al probar otra arma, la app no recalcula la parte de la Maestría de
  Caballería.
- En la Guarida, el reparto supone que los demás matan tan rápido como tú y cazan los mismos monstruos.

### Comprobado

- `wiki-oficial.py` con la copia del 14-dic (el catálogo, con 21.903 textos y 2.933 modelos): cambian de nombre 1.538 objetos, 257
  monstruos, 175 mapas, 89 habilidades y 22 tiendas, y quedan 419 habilidades con nombre para las builds. Corrido otra vez: sin
  cambios.
- El núcleo, ya con lo de la v1.239: 187 archivos de prueba, 1.038 pruebas, todas bien. Las nuevas:
  - `MontadoV240Test`: la lanza montada a 5, al mediano como al grande, Blandir Lanza solo montado, la Velocidad sin arma;
  - `NombresOficialesV240Test`: los nombres de los datos, lo que nombra el servidor, las habilidades de las builds (también las de
    la parte trascendida);
  - `GuaridaConOtrosV240Test`: el reparto en el motor con su nota, en grupo, y sin cambios en el campo de siempre.
- Cambian 9 pruebas del núcleo y una de la app que fijaban los nombres de antes: la lista de farmeo, los conjuntos, el equipo del
  mapa, las mejoras, el refino, el progreso diario, los pesos, el traductor y la pantalla del personaje («Pilar», antes «Pilares»).
  También cambia la de los bardos: «Lecciones de Música +40 ATK».
- La app, en «Pruebas».

## La build trascendida del Bardo de grupo (v1.241, 14-dic-2026)

**Pedido** (Angel): «Para armar un grupo de 4 dónde quiero un espadachin y un arquero, que otros 2 serían los complementos
perfectos?». La respuesta fue Sacerdote y Hechicero, o Sacerdote y Bardo. Después pidió: «Detalla la builds del bardo entonces que
sería la faltante para el grupo». Es un punto más de la fase 9 de `PLAN_PROGRESION.md`. (La v1.240 fue la de la lanza
montada y los nombres del juego en español, de otra sesión del mismo día.)

### Lo que pasaba

- Desde la v1.239, tres de los cuatro del grupo ya tenían su build con parte trascendida: el espadachín (Caballero o Cruzado), el
  arquero (Cazador) y el Sacerdote. El Bardo no.
- Al renacer, el Ministril seguía «Bardo — Apoyo con instrumento (Flecha Melódica 1 y canciones)» tal cual:
  - sin los 52 puntos de atributo de más;
  - con Poema de Bragi en 4, porque al Bardo no le alcanzan los puntos para más;
  - con los 20 puntos de habilidad de más del job 70 gastados en relleno.

### Qué cambia

**1. La build** `bardo-suporte` → **Ministril — Apoyo con instrumento (Flecha Melódica 1 y Poema de Bragi 10)**
- El camino, el equipo y las cartas son los del Bardo: Guitarra +5, y desde el 70 Laúd Oriental +4.
- Habilidades, 117 puntos:
  - Aprendiz T: Habilidades Básicas 9.
  - Arquero T, 39 puntos hasta el job 40: Ojos de Búho 10, Concentrar 10, Ráfaga de Flechas 10 y Ojos de Águila 9.
  - Ministril, 69 puntos: las del Bardo con todo a 10, más Ojos de Águila 10 y el relleno.
    - Las del Bardo: Lecciones de Música 10, Flecha Melódica 1, Calentamiento 1, Disonancia 3, Crepúsculo Sangriento 10,
      Manzanas de Idun 10 y Asovio 10.
    - Poema de Bragi 10.
    - El relleno: Lluvia de Flechas 10 y Tarot del Destino 3.
- Atributos:
  - los puntos de más van a DEX hasta el 72 y a AGI desde el 73;
  - INT 50 y VIT 30, como el Bardo;
  - al 99: AGI 80, VIT 30, INT 50, DEX 97 y LUK 5 (el Bardo: 72/30/50/99/4).

**2. Lo que gana el grupo** (fórmulas del juego, con la ficha del motor al 99)

| Canción | Ministril | Bardo |
|---|---|---|
| Poema de Bragi | 10: −54 % de conjuración y −81 % de retraso tras la habilidad | 4: −36 % y −43 % |
| Crepúsculo Sangriento | +25 % de velocidad de ataque | +24 % |
| Manzanas de Idun | +33 % de HP máximo y 146 HP cada 6 s | lo mismo |
| Asovio | +25 de FLEE | +23 |

- Crepúsculo Sangriento no vale con arco ni con pistola.
- Sola, contra el Bardo de la misma build, en abates por hora: +24 % al 55, +26 % al 70, +10 % al 85 y +12 % al 99.
- HP al 99: 7.294 contra 5.879.

**3. Lo que no lleva, y por qué**
- **Volcán de Flechas:**
  - mientras canta, el juego solo deja usar Flecha Melódica, Calentamiento, Lanzar Flecha y Anhelo de Libertad (`AllowWhenPerforming`
    en el motor);
  - en grupo canta todo el tiempo;
  - el planificador de ataque de la app podría elegirla contra un monstruo, y el Ministril se quedaría sin pegarle.
- **Las otras del Ministril no sirven en este grupo:**
  - Anhelo de Libertad pide un dúo en curso con una Gitana;
  - Control de Marionetas no deja usar otra habilidad mientras dura;
  - Báculo de Hermode pide estar cerca de un Portal;
  - Dicha Protectora es un dúo.

**4. En el bot no cambia nada.** El Ministril (4020) es un Bardo para la app:
- su rol es apoyo con ataque;
- en grupo pone las cuatro canciones y tira la Flecha Melódica;
- solo, no canta.
- Lluvia de Flechas solo sale con arco: con instrumento, la app no la usa.
- Tarot del Destino va apagada en el bot del juego, y la app tampoco la usa.

**5. Las herramientas** (`herramientas/builds-trascendidas/`)
- `numeros.mjs`:
  - las fases del Ministril y del Bardo;
  - el equipo del Bardo por nivel;
  - las flechas del elemento de cada monstruo (`municion` puede ser una función del objetivo);
  - el caso `menestrel`.
- `node variantes.mjs menestrel`: los números de la build contra el Bardo, y las variantes probadas (DEX o AGI primero; AGI 77 y
  DEX 99 al 99).
- `disenar.mjs`: la build con sus textos y la línea de las canciones para el grupo.
- `validar.mjs`: conoce Tarot del Destino, de la traducción oficial del juego.
- Con el `juego.json` de la v1.240, `base.mjs` toma los nombres oficiales de las habilidades de ataque:
  - en las otras 4 builds cambia el nombre guardado de tres habilidades (Puñalada de Lanza, Cruz Sagrada y Disparo Doble), el mismo
    que la app ya les ponía al cargarlas. Sus textos no cambian;
  - en los cálculos del Ministril, las flechas llevan su nombre oficial («Flecha de cristal»).

### Lo que hay que saber

- Ahora hay 5 builds con parte trascendida. Faltan 34 de las 39 que pueden renacer (fase 9.4 del plan).
- Hasta el ~51 sigue siendo Arquero T, con arco y Ráfaga de Flechas:
  - la Guitarra y el Laúd Oriental (solo Bardo y Ministril) esperan al cambio de clase;
  - la Flecha Melódica espera a Lecciones de Música 3 (job 4).
- Ojos de Águila 10 llega hacia el 80 (job 57).
- Los cálculos son sola: Flecha Melódica y golpe normal. En grupo canta todo el tiempo y no da golpe normal: solo sale la Flecha
  Melódica, una por punto de SP.
- Flecha Melódica se queda en 1, como en el Bardo: cuesta 1 SP.
- Nombres:
  - en la lista de habilidades salen los del juego en español (v1.240). Los que cambian: Ataque Musical (Flecha Melódica), Asesino
    del Desierto (Crepúsculo Sangriento), Tablatura Perfecta (Asovio), Sutileza (Calentamiento), Ojo de Buitre (Ojos de Águila),
    Disparo Doble (Ráfaga de Flechas) y Mejorar Concentración (Concentrar). Volcán de Flechas es Volcán Flecha;
  - el nombre de la build y sus textos usan los de la app, como el Bardo y las demás guías (la v1.240 lo dejó en «Lo que queda»);
  - los monstruos de los cálculos llevan el nombre del motor (Orc Arqueiro, Archdam, Zakudam), como las demás builds calculadas.

### Comprobado

- `BuildsTrascendidasV241Test` (4 pruebas):
  - el Bardo de grupo trae su parte trascendida, con el camino, el equipo y las cartas del Bardo;
  - `paraClase` da el Bardo (19) hasta el renacimiento y el Ministril desde Aprendiz T (4001, 4004, 4020);
  - las cuatro canciones van a 10 y Flecha Melódica a 1 (el Bardo: Poema de Bragi 4);
  - Volcán de Flechas, Control de Marionetas, Báculo de Hermode, Anhelo de Libertad y Dicha Protectora no tienen puntos;
  - 117 puntos en total;
  - con instrumento, Lluvia de Flechas no se puede usar y Flecha Melódica sí. Un Ministril es Bardo para el bot (apoyo con
    ataque):
    - en grupo, las cuatro canciones entran como apoyo; sin grupo, ninguna;
    - Lluvia de Flechas, Tarot del Destino y la Flecha Melódica nunca van a la lista de apoyo;
  - la sesión de un Ministril sigue la parte trascendida, y el registro lo dice.
- `BuildsTrascendidasV239Test` incluye ahora al Bardo:
  - las fases caben en `puntos(n) + 52`;
  - con el árbol de habilidades del servidor, la app aprende 9, 39 y 69 puntos y llega a todas.
- `node disenar.mjs` y `node validar.mjs`, con el `juego.json` de la v1.240: 5 builds, 0 errores, 0 avisos.
- Con `preparar.py`, desde la copia del cliente (motor 11ea5eb585-b702269023, el mismo de `juego.json`), sale lo mismo byte a byte.
- El núcleo, ya con lo de la v1.240: 188 archivos de prueba, 1.042 pruebas, todas bien. La app, en «Pruebas».

## Los nombres del juego en lo que escribe la app y en lo que manda el servidor (v1.242, 14-dic-2026)

**Pedido** (Angel): «Continúa con lo restante»: lo que la v1.240 dejó en «Lo que queda». Esta versión hace los dos primeros puntos:
los nombres de los textos de la app y lo que manda el servidor. El ASPD montado al probar otra arma y el reparto de la Guarida van en
la v1.243. (La v1.241 fue la del Bardo de grupo, de otra sesión del mismo día.)

### Lo que pasaba

- Desde la v1.240, los datos (objetos, monstruos, mapas, tiendas) y la lista de habilidades de cada build ya tenían el nombre del
  juego en español. El resto de lo que escribe la app, no:
  - las clases, en portugués o con el nombre de la app: «Odalisca», «Templário», «Bruxo», «Aprendiz T» (en el juego, «Bailarina»,
    «Cruzado», «Hechicero», «Principiante T.»);
  - las notas del combate y de los buffs: «Maestría en Espada», «Grito de Guerra», «Manejo Perfecto», «Sibilo». Algunas, en
    portugués: «Assovio», «Beijo da Sorte», «Maçãs de Idun», «Rufar dos Tambores»;
  - los textos de las guías (nombre, resumen, por qué, cuidados, equipo y cálculos): «Odalisca — Híbrida (látigo, Tirachinas 1 y
    danzas)», «para la Flecha Melódica», «el Crux Magnum». En los cálculos, códigos como «AC_DOUBLE 10» y monstruos en portugués
    («Senhora Orc»).
- Lo que manda el servidor (misiones, la historia, los NPC, los avisos) lo traducía el traductor de la app, palabra por palabra:
  «Prueba de Vocación: Espadachim», «Cazar 20 Lunático». El catálogo del juego traduce esos textos con sus modelos, pero el teléfono no
  lo tenía.

### Qué cambia

**1. Las clases con el nombre del juego.** `wiki-oficial.py` guarda en `juego.json › clases` el nombre de cada clase en el catálogo
(`n`): 39 de las 46 cambian.
- Espadachim → Espadachín, Noviço → Acólito, Mercador → Comerciante, Gatuno → Ladrón, Templário → Cruzado, Odalisca → Bailarina,
  Arruaceiro → Pícaro, Justiceiro → Pistolero, Lorde → Lord Caballero, Mestre → Campeón, Professor → Erudito, Criador → Bioquímico,
  Aprendiz → Principiante.
- Lo usa todo lo que muestra una clase (`ClaseDelJuego.nombreEs`): la pantalla del personaje, el cambio de clase («Prueba para
  Espadachín: «Prueba de Vocación: Espadachín»») y el registro.
- Para reconocer la prueba y al NPC, la app sigue con el nombre en portugués, que es el que manda el servidor.

**2. Las notas del combate y de los buffs**, con el nombre de la habilidad en el juego (`Maestrias.NOMBRES`, `Actuaciones.NOMBRES` y
la tabla de apoyo, `CatalogoDeApoyo`):
- las maestrías: «Maestría de Espada +40 ATK» (antes «Maestría en Espada»), «Maestría de Mandoble» («Maestría a Dos Manos»),
  «Rugido de Batalla +4 STR» («Grito de Guerra»), «Doble Ataque» («Ataque Doble»), «Investigación de Armamento» («Pericia en
  Armamento»), «Estudio» («Estudio de Libros»), «Acción en Cadena (estimada)» («Reacción en Cadena»);
- lo del grupo: «Ráfaga de Adrenalina» («Adrenalina Pura»), «Perfección de Arma» («Manejo Perfecto»), «Propulsión Máxima» («Fuerza
  Violenta»), «Magníficat», «Guardia» («Guardia automática»), «Mejorar Concentración» («Concentración»);
- las canciones y danzas: «Tablatura Perfecta» (Assovio), «Asesino del Desierto» (Crepúsculo Sangrento), «Manzanas de Idun»,
  «Ballet en Foco» (Sibilo), «Beso de Diosa» (Beijo da Sorte), «Servicio para Ti» (Dança Cigana);
- los dúos: «Percepción Mental» (Banquete de Njord), «Ritmo Lento» (Ritmo Caótico), «Tambor Ensordecedor» (Rufar dos Tambores),
  «Fraseo Armónico» (Anel dos Nibelungos);
- los espíritus: «Espíritu de Caballero: Aceleración de Una Mano (+30%)» (antes «Espíritu del Caballero: Rapidez con Uma Mão»);
- la lista de apoyo del bot: «Aumentar AGI», «Ángelus», «Medicar», «Recuperación», «Resucitar», «Mandoble Acelerado», «Protección
  Arcana»;
- el autopiloto: «Acción Triple» (antes «Ataque Triple»).

**3. Los textos de las guías, al cargarse** (`NombresDelJuego`). Las guías de `juego.json` y las escritas en la app quedan como están
escritas; la app las corrige al leerlas:
- Los nombres viejos de las habilidades (274 en la tabla: los de la app y los portugueses, como «Tirachinas», «Crux Divinum»,
  «Asovio» o «Maçãs de Idun») y los de las clases pasan al del juego. El nombre del juego sale de `juego.json` (`nombresHabilidades` y
  las clases): si el juego lo cambia, la guía lo sigue.
- El artículo de delante sigue al nombre nuevo: «el Bloqueo» → «la Guardia», «del Crux Magnum» → «de la Gran Cruz». Los nombres que
  en el juego son un verbo van sin artículo: «el Concentrar» → «Mejorar Concentración», «del Afanar» → «de Robar Moneda».
- Lo que ya tiene el nombre del juego no se toca, ni sus pedazos: «Aumentar Recuperación de SP» no cambia por llevar adentro
  «Recuperación de SP».
- «Ráfaga» suelta es la de la build: el Disparo Doble del Arquero o la Secuencia Frenética del Pistolero.
- Las listas con barra, sin repetir lo común: «Encantar con Llama/Escarcha/Vendaval/Terremoto» → «Dotar
  Brasa/Tsunami/Tornado/Terremoto».
- «Redención» era la Devoción del Cruzado, pero en el juego «Redención» es otra habilidad (la del Sacerdote). La única frase que la
  usaba queda «Devoción y Providencia»; suelta, «Redención» no cambia.
- Los nombres de clase en portugués que también son otra cosa quedan: el «Mestre» del cambio de clase, monstruos como el «Orc
  Arqueiro».
- En los cálculos, los códigos pasan al nombre («AC_DOUBLE 10» → «Disparo Doble 10») y los monstruos al del juego, por su número
  («Senhora Orc (1273)» → «Orc Lady (1273)», y el mismo nombre más adelante en la línea).
- Ejemplos: «Bailarina — Híbrida (látigo, Flecha Honda 1 y danzas)», «para el Ataque Musical», «La Guardia solo funciona con
  escudo», «Maestría de Caballería y Montar Peco Peco» (antes «Pericia en Montura y Montura»), «Un Hechicero de nivel 80».
- Cambian 772 de los 8.515 textos: 134 nombres distintos, 1.178 veces. Los que más: Tirachinas → Flecha Honda (84), Aprendiz →
  Principiante (75), Flecha Melódica → Ataque Musical (73), Concentrar → Mejorar Concentración (67) y Crux Divinum → Cruz Sagrada
  (46). De las 194 líneas de cálculos, 135 traían códigos y 93 un monstruo con otro nombre.
- `nombresHabilidades` trae ahora las 539 habilidades del juego (antes 419). Las que el catálogo no traduce van con el nombre en
  portugués, que es el que muestra el juego («Kyrie Eleison», «Medicar»).

**4. Lo que manda el servidor, como en el juego en español** (`CatalogoOficial`):
- El teléfono trae el catálogo del juego: `roidle/nucleo/catalogo-es.json`, 2,8 MB con 21.903 textos y 2.933 modelos. Lo pone
  `wiki-oficial.py` desde la copia del cliente.
- `CatalogoOficial` lo usa como el cliente, igual que `herramientas/catalogo_oficial.py`: primero el texto exacto, después los modelos
  con huecos, por segmentos y por listas.
- `TraducirServidor` traduce primero con el catálogo. Lo que el juego deja en portugués lo sigue traduciendo el traductor de la app,
  como antes.
- Vale para las misiones (nombre, descripción, NPC, objetivos y recompensas), la historia, las pruebas de clase, los avisos y las
  habilidades del bot.
- Ejemplos: «Prueba de Vocación: Espadachín» (antes «… Espadachim»), «Cazar 20 Lunatic» (antes «Cazar 20 Lunático»: ahora el
  objetivo nombra al monstruo como el mapa), «5x Poción Roja», «Recolectar 12 Crisálida», «… Júntalo y entrégalo».
- Se lee en segundo plano al abrir la app y al arrancar el servicio de caza. En la pantalla, mientras no esté leído, traduce el
  traductor de la app.

**5. Las herramientas y `CLAUDE.md`**
- `herramientas/casos-del-catalogo.py` arma los casos de `CatalogoOficialV242Test` (507 textos) con `catalogo_oficial.py`. Si cambia
  el catálogo, se vuelven a armar.
- `CLAUDE.md`:
  - sección nueva, «Los nombres del juego»: dónde se corrigen las guías, qué tablas llevan los nombres de lo que escribe la app y qué
    hacer con un nombre nuevo;
  - `wiki-oficial.py` también deja el catálogo para el teléfono.

### Lo que queda

- Para la v1.243, lo que falta de la v1.240:
  - montado, el ASPD y el peso son los que dice el servidor: al probar otra arma, la app no recalcula la parte de la Maestría de
    Caballería;
  - en la Guarida, el reparto supone que los demás matan tan rápido como tú y cazan los mismos monstruos.
- En la prosa de las guías, los monstruos, objetos y mapas quedan como están escritos. Las cartas no se llaman como el monstruo
  («Carta Rana Thara», el monstruo «Thara Frog»), y un nombre suelto no dice cuál de los dos es.
- Quedan algunas formas cortas («Búho», «Águila», «Kyrie», «Magnus») y palabras en portugués del traductor viejo en algunas guías
  («no misture», «ajudan»).

### Comprobado

- `wiki-oficial.py` con la copia del 14-dic: 539 habilidades con nombre para las builds (120 más que antes) y el nombre de las 46
  clases. El catálogo, igual. Ningún nombre de la lista de habilidades de las builds cambia.
- En las guías se buscaron los nombres en portugués de las 539 habilidades y lo que hacía con ellos el traductor de la app. Todos los
  que aparecen están en la tabla. Solo sale «Barrera», que es parte del nombre del juego «Barrera de Hielo».
- `NombresDelJuegoV242Test` (7 pruebas):
  - las 539 habilidades y las clases del juego;
  - las notas de las maestrías, los buffs, las canciones y la tabla de apoyo son las del juego;
  - textos de ejemplo: el artículo, los verbos, lo que ya es del juego, «Ráfaga» según la build, las listas con barra y «Redención»;
  - los cálculos sin códigos y con el monstruo del juego;
  - ninguna guía cargada con nombres viejos;
  - cada nombre nuevo con artículo delante tiene su género;
  - las tablas apuntan a habilidades y clases que existen, y todo nombre de habilidad de las builds que no es el del juego está en la
    tabla.
- `CatalogoOficialV242Test` (3 pruebas): los 507 casos traducen igual que la herramienta en Python, lo que manda el servidor sale como
  en el juego, y lo que el juego deja en portugués va con el traductor de la app.
- Cambian 6 pruebas que fijaban los textos de antes:
  - la de las maestrías («Maestría de Mandoble»), la de los bardos («Ballet en Foco: precisión +3»), la de la lanza montada
    («Maestría de Lanza (montado) +50 ATK») y la del cambio de clase (el destino, «Espadachín»);
  - la del traductor («Júntalo y entrégalo») y la de los cursos del grupo («Salsa dulce (se compra en la tienda Ingredientes, en
    Comodo)»), como en el juego.
- El núcleo, ya con lo de la v1.241: 190 archivos de prueba, 1.052 pruebas, todas bien. La app, en «Pruebas».

## La velocidad de ataque como la suma el juego y lo que te toca en la Guarida (v1.243, 14-dic-2026)

**Pedido** (Angel): «Continúa con lo restante»: los dos puntos de la v1.240 que la v1.242 dejó para esta versión, el ASPD montado al
probar otra arma y el reparto de la Guarida.

### Lo que pasaba

- El juego hace una sola cuenta para la velocidad de ataque (motor del juego, `e3`): retraso = (la base de la clase con el arma − lo
  de AGI y DES) × (1000 + tasas) / 1000. Las tasas son milésimas y se suman:
  - la montura: montado en el Peco Peco, +500, y 100 menos por nivel de Maestría de Caballería (`bc`). Sin ella, el golpe tarda un
    50 % más; con el nivel 5, lo mismo que a pie;
  - el equipo: −10 por cada % de velocidad;
  - el mayor de los buffs que no se suman: −300 con Mandoble Acelerado (la «Rapidez» de abajo) o Ráfaga de Adrenalina, o lo que dé
    el grupo;
  - en cada golpe, además, el bono de la clase: −100 (−150 el Taekwon; `iC`).
- La app partía del retraso del servidor, que ya trae todo eso, y multiplicaba encima: la Rapidez por 0,7, el equipo por su %, el bono
  por 0,9. A pie y sin nada más da lo mismo, pero con otras tasas no:
  - montado sin la Maestría de Caballería, la Rapidez acortaba el golpe un 30 %; en el juego, un 20 % (de 1.500 a 1.200);
  - si el servidor ya traía la Rapidez, la app no lo notaba y la contaba dos veces: el golpe salía un 30 % más corto que en el juego.
    Para darla por puesta buscaba un retraso del 80 % del de a pie, y montado no llega;
  - al probar otra arma montado, la Rapidez se ponía o se quitaba con el mismo 0,7;
  - el bono de cada golpe: con la Rapidez, el golpe dura 600 de 700 milésimas, no el 90 % de 700. La app lo contaba un 5 % más lento;
  - la AGI y la DES (Aumentar AGI, Bendición, una pieza) quitaban lo suyo sin la tasa. Con la Rapidez, en el juego quitan el 70 % de
    eso.
- En la Guarida, desde la v1.240, con otros jugadores en el canal te tocaba uno de cada 1 + los otros de los que vuelven. Es decir,
  cada uno se llevaba lo mismo que tú:
  - con todos esperando a que vuelvan es lo esperable, porque el que mata más lento también pasa casi todo el tiempo esperando;
  - pero no siempre pasa: los del canal pueden estar en la ciudad, cazar otros monstruos o no poder con los de la Guarida.
- Lo que la app mide no lo arreglaba:
  - cada 5 min compara lo que mataste con el cálculo, pero en la Guarida esa medida corregía el ritmo del mapa y la calibración
    general, que son de lo que tardas en matar;
  - el ritmo corregido podía pasar de los monstruos que vuelven.

### Qué cambia

**1. La velocidad de ataque, sumada como en el juego** (`Luchador.tasaDelRetraso` y `retrasoConTasa`).
- La app sabe la suma de las tasas de cada personaje: 1000, más la montura (según la Maestría de Caballería), menos 10 por cada % de
  velocidad del equipo y del mayor de los buffs.
- La Rapidez, la Ráfaga de Adrenalina, la velocidad del grupo (los espíritus, el Asesino del Desierto) y la de las piezas entran en esa
  suma en vez de multiplicar el retraso:
  - montado sin la Maestría, la Rapidez lleva el golpe de 1.500 a 1.200 (20 % más rápido);
  - con la Maestría a 3, de 1.200 a 900 (25 %);
  - a pie o con la Maestría a 5, igual que antes (30 %).
- Las notas lo dicen: «ataque 20% más rápido (buff)» y, montado, «montado: golpe un 50% más lento (Maestría de Caballería Nv 0)».
- La Rapidez ya puesta (lo dice el servidor) se reconoce porque el golpe tarda 200 milésimas menos que sin ella, con la montura y el
  equipo en la cuenta. Ya no se cuenta dos veces.
- Al probar otra arma (la espada de dos manos, el hacha), la Rapidez o la Adrenalina entran o salen de la misma suma.
- El bono de cada golpe va en la misma suma: con la Rapidez, 600 de 700.
- Lo que quitan la AGI y la DES sale de la base de la clase y luego pasa por la suma de las tasas.
- A pie, sin piezas de velocidad ni buffs, todo da igual que antes.
- El peso: montado, el juego suma 1.000 al peso máximo (`KN_RIDING`). La app usa el peso máximo que manda el servidor, que ya lo trae.

**2. Lo que te toca en la Guarida, medido** (`MemoriaDeMapas.medirReparto` y `reparto`).
- Cuenta toda medida de 5 min cazando solo en la Guarida, con otros en el canal y matando menos del 80 % de lo que harías sin esperar.
  Sale cuánto se llevó cada uno de los demás respecto de ti, de lo que mataste y lo que volvió. Con 111 que vuelven por hora y 3 más en
  el canal:
  - si mataste 28, cada uno se llevó lo mismo que tú;
  - si mataste 55, cada uno, un tercio de lo tuyo.
- El cálculo cuenta a los demás por lo medido. Con 3 más que se llevan la mitad que tú, te toca 1 / (1 + 1,5) de los que vuelven
  (40 %), no uno de cada 4.
- El punto de partida sigue siendo «lo mismo que tú» y vale como 3 medidas: lo medido pesa más con cada medida.
- La nota lo dice: «Con 3 jugadores más en tu canal, te toca ~48% de los que vuelven: lo medido aquí, cada uno se lleva ~36% de lo que
  tú (12 medidas).» Sin medidas, como en la v1.240: «… te toca uno de cada 4 de los que vuelven.»
- Esa medida ya no corrige el ritmo del mapa ni la calibración general, porque no dice nada de lo que tardas en matar. El registro
  dice: «Guarida: 55 abates/h de los 111 que vuelven, con 3 más en el canal: cada uno se llevó ~34% de lo que tú.»
- El ritmo aprendido de un mapa ya no da más abates de los que vuelven.
- Lo medido se guarda con lo demás que la app aprende de cada mapa y se olvida junto con el ritmo.

### Lo que queda

- En la Guarida, lo que te toca se aprende cazando ahí. Antes de la primera vez sigue siendo uno de cada 1 + los otros.
- El juego pone más monstruos en los canales con gente (nota 1.0.6). La Guarida no cambió con la 1.1.0 y no se sabe si esa regla la
  toca. Si la toca, lo medido lo recoge, pero no más allá de lo que volvería estando solo en el canal.
- Otros cambios de velocidad (Berserk, los que frenan, como Canto de Batalla o Armadura Espiritual) no entran en la suma. Cuando están
  puestos, ya vienen en el retraso del servidor.
- De la v1.242 sigue lo de la prosa de las guías: los monstruos, objetos y mapas, como están escritos, y algunas formas cortas.

### Comprobado

- `VelocidadV243Test` (7 pruebas):
  - montado sin la Maestría, la Rapidez lleva 1.500 a 1.200 y lo dice;
  - si el servidor ya la trae, no se cuenta dos veces (también con la Maestría a 3);
  - con la Maestría a 5 o a pie, igual que antes; con la Maestría a 3, de 1.200 a 900;
  - montado, al probar la espada de dos manos la Rapidez entra en la suma, y al volver a la de una mano sale;
  - la velocidad del grupo, también con la montura;
  - el bono de cada golpe, en la misma suma;
  - la AGI, por la suma de las tasas.
- `GuaridaRepartoV243Test` (4 pruebas):
  - lo que dice cada medida, sus topes y las que no dicen nada del reparto;
  - cómo se junta con el punto de partida, y que se guarda, se lee (también lo de antes, sin reparto) y se olvida con el ritmo;
  - el cálculo con lo medido: con 3 más que se llevan un 36 % de lo tuyo, unos 15 abates por hora en vez de 7,8. Solo en el canal no
    cambia nada;
  - el ritmo aprendido no pasa de los que vuelven; en el campo de siempre, sí sube.
- Las pruebas de antes pasan sin cambios:
  - a pie y sin velocidad del equipo, la Rapidez, la Adrenalina y la del grupo dan lo mismo (`ActuacionesTest`, `AutopilotoTest`,
    `RevisionV188Test`, `MontadoV240Test`);
  - la Guarida sin medidas, igual que la v1.240 (`GuaridaConOtrosV240Test`).
- El núcleo: 192 archivos de prueba, 1.063 pruebas, todas bien. La app, en «Pruebas».

## El sacerdote que no alcanza al grupo: el espacio de pelea de las builds de puntos (v1.244, 14-dic-2026)

**Pedido** (Angel): «Volvieron a dejar muy atrás al sacerdote». «El problema es que no tomas en cuenta que el sacerdote no hace nada
de daño y tarda demasiado en matar, aún en la plaza de exp no es lo mismo». «Ya me sacan 20 niveles o más al sacerdote… Piensa en una
solución.»

### Lo que pasaba

- El grupo: Sarket (Espadachín 37, la principal), NimbeSliner (Cazador 36), Nifemm (Bardo 36) y Darilk (Acólito 20, de apoyo puro:
  FUE 1, AGI 1, VIT 12, INT 35, DES 2, SUE 1, con la Maza para principiantes).
- Con más de 15 niveles de diferencia el juego no reparte la EXP a nadie. Desde la v1.177 el apoyo que queda fuera caza por su cuenta
  hasta volver a 12. Pero con INT y VIT casi no mata. Medido con el motor del juego, a golpes con su maza:

  | Nivel | Con sus atributos de apoyo | Con FUE y DES (el espacio de pelea) |
  |---|---|---|
  | 20 | 14 mil EXP/h | 58 mil EXP/h |
  | 25 | 28 mil EXP/h | 153 mil EXP/h |
  | 32 | 25 mil EXP/h | 139 mil EXP/h |

  Cazando sola, sus 14 mil por hora no alcanzan a los de arriba, que siguen subiendo.
- En la Praça de EXP pasaba lo mismo: adentro cada uno caza solo y ella casi no mata. Su última visita terminó a los 3 min sin cazar.
- La regla de la v1.178 (la praça de EXP espera al que va 10 o más arriba del de menor nivel) solo se miraba al entrar. Con 9 de
  diferencia los demás entraban y adentro subían varios niveles de una (Sarket 18 min, los arqueros 12). Al salir, Darilk ya había
  quedado fuera del reparto.

### Qué cambia

**1. El espacio de pelea** (`VagasDeAtributos`, `VagaDePelea`, `MandadoDeVaga`).
- Las «Builds de puntos» del juego guardan hasta 5 repartos de los puntos de atributo por personaje («Espacio N de build de puntos»).
  El 1 (Principal) y el 2 son gratis; el 3 pide VIP; el 4 y el 5 se compran.
  - Cambiar de espacio es gratis: devuelve todos los puntos y aplica el reparto del otro al instante. Un espacio vacío deja todos los
    puntos libres. El que está en uso se actualiza solo al poner puntos.
  - Para cambiar hay que estar vivo, fuera de combate, con el bot apagado y a 1 min o más del último cambio. Solo cambian los 6
    atributos: las habilidades, el equipo y la config del bot quedan.
  - La app usa los mensajes del juego (`CZ_RAGIDLE_BUILDS_ACAO` 4010: pedir y cambiar; `ZC_RAGIDLE_BUILDS` 4009: el retrato de los 5
    espacios). Los lee con las mismas reglas que el cliente.
- El apoyo puro de la línea del Acólito (Acólito, Sacerdote y sus transclases) usa dos espacios:
  - el 1, con sus puntos de siempre, cuando va con el grupo (cura y da buffs);
  - el 2, el de pelea, cuando caza sola: fuera del reparto, con el mapa del líder cerrado para ella o en su praça.
- El espacio de pelea tiene su propia build: FUE primero, después DES y AGI, y nunca INT ni SUE.

  | Niveles | FUE | AGI | VIT | INT | DES | SUE |
  |---|---|---|---|---|---|---|
  | 1–25 | 40 | 1 | 1 | 1 | 20 | 1 |
  | 26–40 | 50 | 12 | 1 | 1 | 30 | 1 |
  | 41–55 | 60 | 30 | 10 | 1 | 35 | 1 |
  | 56–70 | 70 | 53 | 25 | 1 | 30 | 1 |
  | 71–85 | 85 | 63 | 30 | 1 | 38 | 1 |
  | 86–99 | 95 | 78 | 35 | 1 | 45 | 1 |

  - Con los puntos de Darilk: nivel 20, FUE 33 y DES 16; nivel 25, FUE 38 y DES 19; nivel 32, FUE 41, AGI 11 y DES 25.
  - Medido con el motor contra la build de batalla del sacerdote, con la Maza: entre 20 y 45 % más EXP por hora del nivel 15 al 50
    (nivel 20: 50 mil contra 40 mil; nivel 25: 127 mil contra 87 mil; nivel 40: 105 mil contra 73 mil).
- El cambio lo hace la sesión del personaje:
  - pausa el bot y, 3 s después, fuera de combate, pide el espacio. Si el juego dice que todavía está en combate, espera 3 s y pide de
    nuevo, hasta 3 veces;
  - con el cambio hecho vuelve a cazar donde estaba;
  - si el juego no deja cambiar, espera lo que pide el juego (o 2 min; tras 3 rechazos seguidos, 30 min) y vuelve a cazar;
  - pide el retrato de los espacios al conectar y cada 10 min. Si el juego no lo manda en 3 pedidos, reparte los puntos como siempre.
- Los puntos de atributo:
  - en el espacio de pelea, con su build; en el de apoyo, con la de siempre. Las habilidades siguen siempre la build de siempre;
  - mientras no sabe en qué espacio está, o en el de pelea con el grupo esperando que vuelva al de apoyo, los guarda: «Build: guardo N
    puntos de atributo hasta saber en qué espacio de las builds de puntos estoy (o hasta volver al de apoyo).»;
  - adentro de una praça también se reparten (v1.244; antes esperaban hasta salir, 30–60 min).
- Lo tuyo no se toca:
  - la app solo usa los espacios 1 y 2, y el 2 solo si está vacío o tiene un reparto de pelea (INT y SUE en 1);
  - con tus puntos guardados en el 2, o usando el 3, el 4 o el 5, lo dice una vez y no cambia nada: «Builds de puntos: no cambio de
    espacio porque el espacio 2 tiene tus puntos guardados (con INT o SUE); los dejo como están.»;
  - si la app la pasó al 2 y después deja de manejar sus espacios (por ejemplo, cambió su papel), la devuelve al 1.
- Cazando sola con el espacio de pelea pega con la maza: el mapa para subir se elige sin Curar contra los no muertos (con INT 1 casi
  no hiere) y con su fuerza de ahora. El registro: «Para alcanzar al grupo cazo en … (con el espacio de pelea: FUE, DES y AGI, a
  golpes).»

**2. Su praça, con el espacio de pelea.**
- El apoyo puro de la línea del Acólito entra a la Praça de EXP común (no a la de mortos-vivos con Curar) con el espacio de pelea, a
  golpes: «Praça de EXP: tiene tiempo libre hoy (…); voy sola (con el espacio de pelea de las builds de puntos: FUE, DES y AGI, a
  golpes).»
- Primero cambia de espacio y entra apenas el juego lo confirma. Si ahora no se puede cambiar (sin el retrato, con la espera del juego
  o con tus puntos en el 2), no entra: lo intenta en la revisión siguiente.
- Al salir vuelve a su mapa y, ahí, al espacio de apoyo si va con el grupo.

**3. La Praça de EXP, mirada todo el tiempo.** Adentro, en grupo, quien queda 10 niveles o más arriba del de menor nivel sale y vuelve
a cazar con el grupo (`MandadoDePraca.porElGrupo`, resultado `GRUPO`): «Praça de EXP: voy 10 niveles arriba del de menor nivel del
grupo (Nv 21): salgo para no dejarlo fuera del reparto de EXP (lo que me queda de hoy lo uso cuando me alcance).»
- El tiempo de hoy solo corre adentro: lo que queda lo usa cuando el de abajo lo alcance (la regla de la entrada lo espera).
- Vale para la principal y los acompañantes. La de Zeny no cambia.

**4. Vuelve con el grupo a 14 niveles** (`ApoyoAtrasado.VUELVE_A`, antes 12). Dentro del reparto el de abajo sube mucho más rápido
(necesita mucha menos EXP por nivel). Para salir sigue haciendo falta más de 15, como reparte el juego.

### Lo que queda

- El espacio de pelea es solo para el apoyo puro de la línea del Acólito. Otro apoyo puro (el Bardo con instrumento) mata con sus
  ataques y no lo necesita.
- Con el grupo, el sacerdote sigue con sus puntos de apoyo: en el reparto sube con los demás.
- Si cambias de espacio a mano en el juego, la app lo ve en el retrato siguiente (lo pide cada 10 min): con el 1 o el 2 vuelve al que
  quiere; con el 3, el 4 o el 5 no toca nada.
- Cada cambio pausa el bot de 3 a 12 s. Solo cambia al salir a cazar sola, al entrar a su praça y al volver al grupo.

### Comprobar en vivo

- En el registro de Darilk, cazando aparte: «Builds de puntos: paso al espacio 2 (cazo sola para alcanzar al grupo: con FUE y DES
  mato mucho más que con INT); pauso el bot para cambiar.» y «Builds de puntos: ya estoy en el espacio 2 (…).».
- En el juego, en Builds de puntos de Darilk: el espacio 2 en uso, con FUE y DES; el 1, con sus puntos de apoyo (INT 35).
- Sus abates por hora y su EXP por hora cazando sola: de 4 a 5 veces lo de antes.
- Al quedar a 14 niveles: «Ya estoy a 14 niveles del más alto del grupo: vuelvo con el grupo.» y «Builds de puntos: paso al espacio 1
  (con el grupo, con mis atributos de apoyo)…».
- En la Praça de EXP con el grupo: los de arriba salen al quedar 10 por encima de Darilk.

### Comprobado

- `EspacioDePeleaV244Test` (10 pruebas):
  - el retrato se lee como lo lee el cliente (y se descarta lo que el cliente descarta); los pedidos van como los arma el cliente;
  - qué espacio quiere cada uno: el apoyo puro del Acólito, el de pelea sola y el de apoyo con el grupo; los demás, ninguno;
  - el espacio 2 sirve vacío o de pelea; con tus puntos ahí o con otro espacio en uso, no se toca;
  - la build de pelea reparte FUE 33 y DES 16 a nivel 20, FUE 38 y DES 19 a nivel 25, y a nivel 99 sigue sin INT ni SUE;
  - el cambio: pausa, espera fuera de combate, pide, vuelve a cazar; en combate reintenta; otro rechazo termina con la espera del
    juego; sin respuesta en 10 s, termina; con la praça después, no vuelve a cazar; un corte no cuenta como rechazo;
  - la salida de la Praça de EXP por el grupo (y que la de Zeny y antes de entrar no cambian);
  - el regreso con el grupo a 14.
- `SesionTest` (4 pruebas nuevas), con la sesión completa:
  - cazando sola: pide los espacios, guarda los puntos hasta saber, pasa al 2, reparte FUE y DES, y si la app deja de manejarlos
    vuelve al 1 (después del minuto del juego);
  - con tus puntos en el 2 o con el espacio 3 en uso, no pide ningún cambio y los puntos siguen con la build de siempre;
  - a la praça: cambia primero, entra al confirmarse, adentro reparte FUE y DES, y al volver a su mapa pasa al espacio 1;
  - sin poder cambiar ahora, no entra; ya en el espacio de pelea, entra directo.
- `ApoyoAtrasadoTest` y `RevisionV200Test`, con el regreso a 14.
- El núcleo: 193 archivos de prueba, 1.077 pruebas, todas bien. La app, en «Pruebas».

## La build trascendida de la Bailarina de grupo (v1.245, 14-dic-2026)

**Pedido** (Angel): «Accidentalmente hice el personaje del bardo mujer y solo puedo seleccionar bailarina, funciona igual al grupo?».
La respuesta fue que sí, con «Bailarina — Híbrida (látigo, Flecha Honda 1 y danzas)» elegida antes del job 40. Después pidió: «Haz la
parte trascendida de la Bailarina (Gitana)». Es un punto más de la fase 9 de `PLAN_PROGRESION.md`, como el Ministril de la v1.241.

### Lo que pasaba

- Desde la v1.241, los cuatro del grupo nuevo tenían su build con parte trascendida: el espadachín, el arquero, el Sacerdote y el
  Bardo. Con el personaje mujer, la artista del grupo es la Bailarina, y esa build no tenía parte trascendida.
- Al renacer, la Gitana seguía «Bailarina — Híbrida (látigo, Flecha Honda 1 y danzas)» tal cual:
  - sin los 52 puntos de atributo de más;
  - con los 20 puntos de habilidad de más del job 70 gastados en relleno.

### Qué cambia

**1. La build** `odalisca-suporte` → **Gitana — Híbrida (látigo, Flecha Honda 1 y danzas)**
- El camino, el equipo y las cartas son los de la Bailarina: Látigo de Rante +5, y desde el 70 Látigo de la Reina +4.
- Habilidades, 117 puntos:
  - Aprendiz T: Habilidad Básica 9.
  - Arquero T, 39 puntos hasta el job 40: Ojo de Búho 10, Mejorar Concentración 10, Disparo Doble 10 y Ojo de Buitre 9.
  - Gitana, 69 puntos: las de la Bailarina, más Ojo de Buitre 10 y el relleno.
    - Las de la Bailarina: Lecciones de Baile 10, Flecha Honda 1, Sutileza 1, Baile Feo 3, Servicio para Ti 10, Beso de Diosa 10,
      Ballet en Foco 10 y Nomeolvides 4.
    - El relleno: Nomeolvides hasta 10, Lluvia de Flechas 10 y Tarot del Destino 3.
- Atributos:
  - los puntos de más van a DEX hasta el 58 y a AGI desde el 59;
  - INT 50 y VIT 30, como la Bailarina;
  - al 99: AGI 76, VIT 30, INT 50, DEX 99 y LUK 11 (la Bailarina: 72/30/50/99/4).

**2. Lo que gana el grupo, y lo que no** (fórmulas del juego, con la ficha del motor al 99)
- Las danzas no suben. La Bailarina ya tiene las tres a 10, y ninguna de las habilidades nuevas de la Gitana sirve en este grupo.

| Danza | Gitana | Bailarina |
|---|---|---|
| Servicio para Ti | +35 % de SP máximo y −60 % de SP por habilidad | lo mismo |
| Beso de Diosa | +26 de crítico | lo mismo |
| Ballet en Foco | +45 de precisión | +44 |

- La LUK 11 del 99 es para Beso de Diosa:
  - la clase de la Gitana da +2 de LUK al job 70 y la de la Bailarina, +8 al job 50;
  - con 10 o más en la ficha, Beso de Diosa da +26, como el de la Bailarina;
  - con LUK 7 y AGI 77 daría +25, por 1.287 abates por hora contra 1.285.
- Lo que gana la Gitana es lo suyo. Sola, contra la Bailarina de la misma build, en abates por hora:
  - +26 % al 55, +38 % al 70, +13 % al 85 y +21 % al 99;
  - HP, un 23–25 % más (al 99, 7.294 contra 5.879);
  - Kavach Icarus al 85: 31 Pociones Blancas por minuto (la Bailarina, 40).
- Por qué ese reparto de los puntos:
  - DEX primero hasta el 58: al 55 da 1.671 abates por hora, contra 1.623 con AGI primero;
  - AGI desde el 59: al 70 da 3.077, contra 3.037 con DEX hasta el 72 como el Ministril, y con menos Pociones Blancas (10,8 contra
    12,4 por minuto).

**3. Lo que no lleva, y por qué**
- **Volcán Flecha:**
  - mientras baila, el juego solo le deja usar Flecha Honda, Sutileza y Anhelo de Libertad (`AllowWhenPerforming` en el motor);
  - en grupo baila todo el tiempo;
  - el planificador de ataque de la app podría elegirla contra un monstruo, y la Gitana se quedaría sin pegarle.
- **Las otras de la Gitana no sirven en este grupo:**
  - Anhelo de Libertad pide un dúo en curso con un Bardo o un Ministril;
  - Control de Marionetas no deja usar otra habilidad mientras dura;
  - Báculo de Hermode pide estar cerca de un Portal;
  - Dicha Protectora es un dúo.

**4. En el bot no cambia nada.** La Gitana (4021) es una Bailarina para la app:
- su rol es apoyo con ataque;
- en grupo pone las tres danzas y tira la Flecha Honda;
- sola, no baila.
- Nomeolvides es de control: la app no la programa.
- Lluvia de Flechas solo sale con arco: con látigo, la app no la usa.
- Tarot del Destino va apagada en el bot del juego, y la app tampoco la usa.

**5. Las herramientas** (`herramientas/builds-trascendidas/`)
- `numeros.mjs`:
  - las fases de la Gitana y de la Bailarina;
  - el equipo de la Bailarina por nivel;
  - el caso `gitana`, con las flechas del elemento de cada monstruo, como el del Ministril.
- `node variantes.mjs gitana`: los números de la build contra la Bailarina, y las variantes probadas:
  - DEX hasta el final, AGI primero y DEX hasta el 72 como el Ministril;
  - al 99, LUK 7 y AGI 77.
- `disenar.mjs`:
  - la build con sus textos y la línea de las danzas para el grupo;
  - la Gitana ya va con los nombres del juego en español, de `juego.json › nombresHabilidades`: en la lista de habilidades, en el
    orden y en los textos;
  - el informe toma los nombres de la lista de habilidades de cada build.
- `validar.mjs`: acepta el nombre del juego de cada habilidad, además del de la app.

### Lo que hay que saber

- Ahora hay 6 builds con parte trascendida. Faltan 33 de las 39 que pueden renacer (fase 9.4 del plan).
- Hasta el ~51 sigue siendo Arquero T, con arco y Disparo Doble:
  - los látigos (solo Bailarina y Gitana) esperan al cambio de clase;
  - la Flecha Honda llega al job 5: pide Lecciones de Baile 3.
- Ojo de Buitre 10 llega hacia el 74 (job 51).
- Los cálculos son sola: Flecha Honda y golpe normal con el látigo. En grupo baila todo el tiempo y no da golpe normal: solo sale la
  Flecha Honda, una por punto de SP.
- Flecha Honda se queda en 1, como en la Bailarina: cuesta 1 SP.
- Sin un Bardo o un Ministril en el grupo no hay dúos: con una sola artista, la Gitana baila sus tres danzas y nada más.
- Nombres:
  - la Gitana es la primera build trascendida escrita con los nombres del juego en todo: Habilidad Básica, Ojo de Búho, Mejorar
    Concentración, Disparo Doble, Ojo de Buitre, Lecciones de Baile, Sutileza, Baile Feo, Servicio para Ti, Beso de Diosa, Ballet en
    Foco, Nomeolvides y Volcán Flecha;
  - las otras cinco siguen como estaban, con los nombres de la app, que se corrigen al cargarse (`NombresDelJuego`);
  - los monstruos de los cálculos llevan el nombre del motor (Orc Arqueiro, Archdam, Zakudam), como las demás builds calculadas.

### Comprobado

- `BuildsTrascendidasV245Test` (5 pruebas):
  - la Bailarina de grupo trae su parte trascendida, con el camino, el equipo y las cartas de la Bailarina;
  - `paraClase` da la Bailarina (20) hasta el renacimiento y la Gitana desde Aprendiz T (4001, 4004, 4021);
  - las tres danzas van a 10 (la Bailarina ya las tenía a 10) y Flecha Honda a 1;
  - Volcán Flecha, Anhelo de Libertad, Control de Marionetas, Báculo de Hermode y Dicha Protectora no tienen puntos;
  - el relleno: Nomeolvides 10, Lluvia de Flechas 10 y Tarot del Destino 3; 117 puntos en total, con los nombres del juego;
  - los puntos de más:
    - al 55, más DEX que la Bailarina; al 70, más AGI;
    - al 99, DEX 99, INT 50, VIT 30 y LUK 8 o más;
  - las danzas, con la ficha del motor de cada una: Servicio para Ti y Beso de Diosa dan lo mismo que las de la Bailarina, y Ballet
    en Foco uno más;
  - con látigo, Lluvia de Flechas no se puede usar y Flecha Honda sí. Una Gitana es Bailarina para el bot (apoyo con ataque):
    - en grupo, las tres danzas entran como apoyo; sin grupo, ninguna;
    - Lluvia de Flechas, Nomeolvides, Tarot del Destino y la Flecha Honda nunca van a la lista de apoyo;
  - la sesión de una Gitana sigue la parte trascendida, y el registro lo dice.
- `BuildsTrascendidasV239Test` incluye ahora a la Bailarina:
  - las fases caben en `puntos(n) + 52`;
  - con el árbol de habilidades del servidor, la app aprende 9, 39 y 69 puntos y llega a todas.
- `node disenar.mjs` y `node validar.mjs`: 6 builds, 0 errores, 0 avisos. Las otras cinco salen igual que antes.
- Con `preparar.py`, desde la copia del cliente (motor 11ea5eb585-b702269023, el mismo de `juego.json`), sale lo mismo byte a byte.
- El núcleo: 194 archivos de prueba, 1.082 pruebas, todas bien. La app, en «Pruebas».

## La revisión de las últimas versiones: el viaje durante el cambio de espacio, los puntos tras reiniciar y la traducción del 14/12 (v1.246, 15-dic-2026)

**Pedido** (Angel): «Da una revisión a fondo para verificar que las últimas actualizaciones de la app no causen problemas o tengan
errores». Con el informe: «Haz las correcciones».

### Lo que encontró la revisión

Se revisaron la v1.240 a la v1.245 contra el código, el motor del juego y la copia del cliente del 14/12 (1.1.14). Las fórmulas de la
v1.243 (velocidad de ataque), las maestrías y la lanza de la v1.240, el reparto de la Guarida, las builds trascendidas (6 builds, 0
errores con el validador del motor), los nombres oficiales de las habilidades, los 232 mapas de caza y los precios de venta de los 1.819
objetos de la wiki están bien. Quedaban tres errores del espacio de pelea (v1.244) y la traducción del juego vieja:

1. **Un viaje durante el cambio de espacio se deshacía.** El cambio pausa el bot y pide el espacio (de 3 a 22 s). Si en ese momento
   llegaba un viaje (tu botón, el piloto, el líder del grupo), el viaje salía igual: al llegar se encendía el bot, el juego no dejaba
   cambiar («en combate») y, al terminar, la sesión volvía al mapa de antes. El cambio se reintentaba a los 2 min.
2. **Tras reiniciar la app, la build de apoyo podía ir al espacio de pelea.** Quién puso el espacio 2 se guarda solo en la memoria de la
   sesión. Al abrir la app (al actualizarse, por ejemplo), si el personaje estaba en el 2 y la app todavía no decía qué espacio quería
   (o su papel ya no era de apoyo puro), los puntos libres se repartían con la build de siempre: un solo punto de INT y el espacio 2 ya
   no servía de espacio de pelea («el espacio 2 tiene tus puntos guardados»). Y no volvía al 1.
3. **El mapa para subir se elegía con los atributos de apoyo.** Al pasar a cazar sola, el mapa se elegía en el mismo momento en que se
   pedía el cambio, con los atributos de apoyo, y quedaba así hasta el nivel siguiente.
4. **La traducción oficial del juego** (`catalogo-es.json`) era la del 13/12: le faltaban 70 textos nuevos de la 1.1.14 (la fila de
   la Torre sem Fim, las tiendas), 12 habían cambiado («Ticket» → «Boleto») y tenía 11 modelos menos.

### Qué cambia

**1. El viaje espera al cambio** (`Sesion.viajarYCazar`, `MandadoDeVaga.viajarAlTerminar`).
- Durante un cambio de espacio, un viaje se hace al terminar el cambio (bien o mal), con su config, en vez de volver al mapa de antes:
  «Builds de puntos: estoy cambiando de espacio; viajo a pay_fild01 apenas termine (unos segundos).» (una vez por destino).
- Si el cambio es para entrar a la praça, como en la praça: el viaje no se toma: «No viajo a …: estoy pasando al espacio de pelea para
  entrar a la praça; al salir vuelvo a cazar solo.»
- Si se corta la conexión en medio, al volver va al destino nuevo.

**2. El espacio de pelea, cuidado aunque la app no lo pida** (`Sesion.buildDeAtributos`, `revisarVagas`).
- La línea del Acólito (Acólito, Sacerdote y sus transclases) con una build de siempre que pide INT o SUE en su nivel pide el retrato de
  los espacios aunque la app no pida ninguno. Hasta saber en cuál está, guarda los puntos.
- En el espacio de pelea (INT y SUE en 1) sin que la app lo pida, la build de siempre no se reparte ahí. Al minuto (lo que tarda la app
  en decir qué quiere al conectar) vuelve al espacio 1: «Builds de puntos: paso al espacio 1 (ya no cazo con el espacio de pelea: vuelvo
  a mis atributos de siempre)…». Si en ese minuto la app pide el de pelea, se queda.
- Una build de siempre sin INT ni SUE (la de batalla) cabe en el espacio de pelea: ahí no cambia nada. Las otras clases, tampoco.

**3. El mapa para subir, con los atributos del espacio en uso** (`ServicioCaza.cazarParaSubir`, `Sesion.cambiandoDeEspacio`).
- Con el cambio al de pelea por hacerse ahí mismo, espera unos segundos y elige después, con FUE y DES.
- Si ahora no se puede cambiar (la espera del juego tras un rechazo, en la ciudad tras revivir), elige con los de apoyo (con Curar
  contra los no muertos, que con INT sí hiere) y elige otra vez al terminar el cambio.

**4. La traducción del juego al día** (`herramientas/wiki-oficial.py` con la copia del 14/12): `catalogo-es.json` con 21.970 textos y
2.944 modelos; en las builds, Barreira se llama Barrera como en el juego. Los casos de `CatalogoOficialV242Test`, armados de nuevo
(`herramientas/casos-del-catalogo.py`: 507).

### Lo que queda

- La fila de la Torre sem Fim (1.1.14: `fila`, `fila-fim`, `encerrar-subida`): sin lugares libres, la app no se pone en la fila; lo
  dice y sigue cazando, como antes. Los finales nuevos (`falhas`, `encerrada`) se anotan como «salimos».
- La 1.1.14 ajustó el precio de venta al NPC de «alguns itens» sin decir cuáles; la wiki no cambió. El juego cobra el suyo al vender.

### Comprobar en vivo

- Darilk cazando aparte, con un viaje tuyo justo cuando pausa el bot para cambiar: «… viajo a … apenas termine» y, tras «ya estoy en el
  espacio 2», el viaje (no vuelve al mapa de antes).
- Al actualizarse la app con Darilk en el espacio 2: sus puntos no van a INT; si sigue cazando sola, sigue en el 2.

### Comprobado

- `SesionTest` (5 pruebas nuevas), con la sesión completa:
  - un viaje durante el cambio sale al terminar (una línea, el bot apagado hasta entonces) y no vuelve al mapa de antes;
  - con el cambio para entrar a la praça, el viaje no se toma y entra igual;
  - sin espacio pedido, en el de pelea no reparte la build de apoyo, espera el minuto y vuelve al 1, donde reparte;
  - si la app pide el de pelea dentro del minuto, se queda;
  - fuera de la línea del Acólito no pide el retrato ni guarda los puntos.
- El núcleo: 194 archivos de prueba, 1.087 pruebas, todas bien. La app, en «Pruebas».

## Las zonas de riesgo, con las pociones como las toma el juego (v1.247, 15-dic-2026)

**Pedido** (Angel): «… que el motor calcule bien las zonas de riesgos ya que actualmente hay zonas que dicen que morirán y mis
personajes aguantan sin problema si entran».

### Lo que pasaba

El riesgo de un mapa sumaba todo lo que te quitan en la peor pelea (con el agresivo que se suma o el Elite) y lo comparaba con tu vida:
- desde el 90 % de tu vida, «te puede matar»;
- desde el 45 %, «arriesgado».

No contaba las pociones que tomas durante la pelea, ni lo que recuperas solo, ni lo que te curan. Una pelea larga contra un monstruo que
pega poco (uno con mucha vida, un mini jefe, un personaje que tarda en matar) salía «te puede matar» aunque las pociones la aguantaran
de sobra. Igual en grupo, con el tanque. Con un Caballero 70 de prueba (Katana, Cota de malla, Capucha y Sandalias, con Poción Blanca),
de los 84 mapas a 20 niveles o menos del suyo, los 84 salían «te puede matar».

### Qué cambia

**1. Cada pelea, como la juega el ayudante automático del juego** (`Aguante`, nuevo). El motor del juego (su simulación sostenida):
«As poções saem do jeito do ajudante automático do jogo: um gole quando a barra fica abaixo do limite, com a espera entre um gole e
outro»; el límite, el 50 % de la vida, y la espera, 0,8 s. En cada pelea:
- la vida baja con lo que te quitan por segundo, menos lo que recuperas solo y lo que te curan (el Sacerdote, Kyrie, la recuperación);
- bajo el 50 %, un trago cada 0,8 s, con lo que cura tu poción con tu VIT y tus habilidades;
- si la caza gasta pociones, la vida se queda en el límite entre pelea y pelea: cada pelea empieza ahí. Si no, empieza llena.

**«Te puede matar»** solo si pasa una de estas dos:
- lo que te quitan pasa de lo que curan las pociones y la pelea dura lo bastante para vaciarte;
- el golpe más fuerte del monstruo (su ATK máximo, menos tu DEF y tu defensa por VIT) se lleva la vida que te queda en lo más bajo de la
  pelea.

**«Arriesgado»**:
- un golpe se lleva la mitad de lo que te queda en lo más bajo;
- o las pociones apenas alcanzan (te quitan más del 75 % de lo que curan);
- o, sin alcanzar, una pelea del doble te mataría;
- o, como antes, gastarías más de 400 pociones por hora.

«Con pociones» y «seguro», como antes. Se miran las mismas peleas que antes: cada monstruo, esa misma con el agresivo que se suma si pasa
al menos una vez por hora, la del Elite (el triple de vida) y, en una de área, los que te pegan a la vez. El peor golpe es uno solo, el
del que más pega: lo que suman los demás en el mismo rato ya va en lo que te quitan por segundo.

**2. Las notas dicen por qué** (`MotorDeCaza`):
- «Te puede matar: contra Lady Solace te quitan ~1.377 HP por segundo y Poción Blanca (un trago cada 0,8 s bajo el 50 % de vida) cura
  ~821 por segundo: en una pelea de ~186 s no alcanza.»
- «Te puede matar: Gryphon pega hasta ~704 de un golpe y en lo más bajo de la pelea te quedan ~12 HP.»
- «Arriesgado: contra Chimera te quitan ~641 HP por segundo y Poción Blanca (…) cura ~821 por segundo: alcanza apenas.»
- Arriesgado solo por lo que gasta (antes no se decía): «Arriesgado: aguantas cada pelea, pero gastas ~547 Poción Blanca por hora (más
  de 400).»

**3. En grupo, lo mismo con el tanque** (`CazaEnGrupo.rendimiento`): cada pelea del grupo (lo que tarda entre todos) con lo que le quitan
al tanque, lo que recupera solo, lo que le curan y un trago de su poción cada 0,8 s. Antes contaba siempre la Roja; ahora la de su bot
(`CazaEnGrupo.Miembro.pocion`, que `Autopiloto` lee de la config de cada uno; sin config, la Roja).

**4. Lo medido manda** (`MemoriaDeMapas.horasSinMorir`): donde ya cazaste una hora o más sin morir (las horas recientes, que se olvidan
como las muertes), el mapa no sale «te puede matar»: queda en «arriesgado», con la nota «Lo medido: ya cazaste aquí ~1,2 h sin morir;
queda en «arriesgado» aunque el cálculo diga «te puede matar».». Si mueres ahí, vuelve a lo calculado. Vale solo y en grupo.

### Cuánto cambia

Con personajes de prueba, en los mapas a 20 niveles o menos de los suyos (antes → ahora):

| Quién | «Te puede matar» | Pasan a «arriesgado» | Pasan a «con pociones» |
|---|---|---|---|
| Caballero 70 (Poción Blanca) | 84 → 25 | 58 | 1 (la Raíz de Yggdrasil 1) |
| Cazador 68 (Poción Blanca) | 89 → 53 | 36 | — |
| Espadachín 40 (Poción Roja) | 116 → 90 | 26 | — |
| Caballero 70 + Cazador 68, en grupo | 83 → 23 | 60 | 1 (la Raíz, que era «arriesgado») |

Los que siguen en «te puede matar» son mapas donde el que más pega quita más de lo que cura la poción (la Lady Solace en la Torre de
Thanatos, la Baroness en Karu, el Incarnation of Morocc en la Guarida IV) o peleas que no terminan (un monstruo Fantasma con un arma
neutral). Muchos pasan a «arriesgado» por las pociones por hora (más de 400): el autopiloto sigue sin elegirlos mientras haya uno «con
pociones» o «seguro», como antes.

### Lo que queda

- El cálculo usa el 50 %, el límite del juego. Si el bot toma las pociones con otro (el autopiloto lo elige entre el 30 y el 70 %), la
  cuenta no lo sigue.
- Supone que la mochila no se queda sin pociones (como la simulación del juego: «A mochila nunca acaba»).
- Las habilidades de los monstruos no se cuentan (como antes): solo su golpe normal.
- La simulación de muertes por hora del autopiloto (`SimuladorDeRiesgo`: con qué poción y a qué límite) no cambia.

### Comprobar en vivo

- En la lista de mapas, donde tus personajes aguantan: «arriesgado» o «con pociones», con la nota de por qué. «Te puede matar», solo
  con la nota de que la poción no alcanza o de un golpe que se lleva lo que queda.
- Tras una hora cazando en un mapa que salía «te puede matar» sin morir: «Lo medido: ya cazaste aquí ~… h sin morir…».

### Comprobado

- `RiesgoConPocionesV247Test` (15 pruebas):
  - la pelea: larga contra uno que pega poco, aguanta; si te quitan más de lo que cura la poción, cae (corta, no); un golpe que se lleva
    lo que queda, cae (la mitad, arriesgado); apenas alcanza, arriesgado; sin tiempo para pegarte o recuperando más, nada; sin pociones,
    cae; si la caza gasta pociones, empieza en el límite;
  - el mapa: el Caballero 70 en la Raíz de Yggdrasil 1, «con pociones» (antes «te puede matar»); en la Torre de Thanatos 10, «te puede
    matar» con su nota; en la Iglesia de Glast Heim, «arriesgado» por lo que gasta, con su nota; con la Roja el riesgo nunca baja;
  - lo medido: una hora sin morir, «arriesgado» con su nota; media hora, no; tras morir ahí, otra vez «te puede matar»;
  - en grupo: la Raíz «con pociones», la Torre del Reloj 1 «arriesgado»; sin la poción del tanque (la Roja), nunca menos riesgo; lo
    medido también.
- El núcleo: 195 archivos de prueba, 1.102 pruebas, todas bien. La app, en «Pruebas».

## Los mini jefes en el farmeo del equipo (v1.248, 15-dic-2026)

**Pedido** (Angel): «… necesito volver al plan de los mini jefes para que también busquen su equipo …».

### Lo que pasaba

- «Farmear el equipo» solo salía a mapas con riesgo hasta «con pociones». Donde hay un mini jefe la pelea es larga y el tanque toma
  muchas pociones: aunque aguantara cada pelea, el mapa salía «arriesgado» (más de 400 pociones por hora) y esa pieza no se buscaba
  nunca. El informe decía solo «donde cae, el grupo no aguanta o no le abre a todos».
- La app no distinguía a los mini jefes. El Arc Angeling y la Valquiria estaban marcados como MVP, y ningún mini jefe tenía la clase
  «Boss» que les da el motor del juego (la tienen los 44 mini jefes y los 37 MVP). Por eso:
  - las cartas y piezas que cuentan la clase del monstruo («Normal» o «Boss») se calculaban como contra uno común;
  - la Ventisca los congelaba (no se congelan);
  - Exorcizar mataba de una a un mini jefe no muerto.
- La Poción Blanca costaba 1.200 z en la app y 200 en la tienda del juego. Lo mismo con 210 objetos de tienda que tenían el precio de
  compra viejo.
- Contra un monstruo al que casi no le haces daño, la nota decía «en una pelea de ~8742000 s no alcanza».
- Una muerte en el mapa de la salida la contaba el pase: dejaba el monstruo, pero a los 30 s la salida lo volvía a poner y el grupo
  seguía en el mapa donde moría.

### Qué cambia

**1. Los mini jefes, con su clase** (`MonstruoInfo.mini` y `claseBoss`, de `herramientas/wiki-oficial.py`): de la wiki, «mini» (44) y
«mvp» (37); el Arc Angeling y la Valquiria, mini jefes. Para las cartas y piezas por clase cuentan como «Boss», igual que en el motor del
juego. La Ventisca no los congela (igual que a los MVP y a los no muertos) y Exorcizar no los mata de una.

**2. Contra un mini jefe, también «arriesgado» solo por las pociones** (`PlanDeFarmeo.noSale`). La salida puede ser «arriesgada» si:
- cada pelea se aguanta (el cálculo, o una hora medida sin morir);
- el que más toma (el tanque del grupo, o el que caza solo) las repone a tiempo. La app compra hasta 300 por viaje
  (`CompraDePociones.TANDA_MAX`) y va a la tienda como mucho cada 10 min: con el viaje, ~1.440 por hora. Si con su peso no carga 300
  (lo que le queda hasta el 68 % después de vender), menos;
- tiene el zeny para una hora de pociones, contando las que ya lleva (si se sabe su zeny);
- nadie murió ahí hace poco (`MemoriaDeMapas.murioHacePoco`: la muerte se olvida a la mitad cada 6 h cazando).

«Te puede matar» o «aguanta apenas» no sale nunca. Contra los comunes, como antes: hasta «con pociones». La salida dice lo que gasta:
«Santuario de Odín (3) · en grupo · … · arriesgado solo por las pociones: Redingo toma ~1.394 Poción Blanca por hora (≈ 279 k z)».

**3. El informe dice por qué no, mapa por mapa** (`PlanDeFarmeo.porQueNo`): de cada pieza sin salida, los dos mapas donde más cae y
por qué no sirven. Por ejemplo: «Diadema de Fricca (en Santuario de Odín (3): a Redingo no le alcanza el zeny para una hora de pociones
(~279 k z; tiene 10 k))». Las razones:
- «abre en el nivel N»;
- «el grupo no aguanta, te puede matar» o «el grupo aguanta apenas»;
- «Redingo tomaría ~2.376 Poción Blanca por hora, más de 400» (contra los comunes);
- «… más de las ~1.440 que se reponen a tiempo» o «… y con su peso carga ~200 por viaje (se reponen ~960 por hora)» (contra un mini
  jefe);
- «a Redingo no le alcanza el zeny…»;
- «ahí murió alguien hace poco y es arriesgado»;
- «se dejó: no se llegó o alguien murió ahí».

**4. Una muerte termina la salida** (`ServicioCaza.muerteEnLaSalida`). En una salida «arriesgada» por las pociones, la primera muerte; si
no, la segunda en una hora. Deja ese mapa y elige otra salida: «murió Redingo en Santuario de Odín (3); dejo ese mapa y elijo otra
salida.»

**5. Los precios de las tiendas** (`herramientas/wiki-oficial.py`): el precio de compra de lo que vende una tienda es el más barato de la
wiki. La Poción Blanca, 200 z (antes 1.200); la Roja, 15 (50); la Naranja, 50 (200); la Amarilla, 100 (550); la Azul, 50 (5.000). En
total, 210 objetos.

**6. Una pelea que no termina, dicha así** (`MotorDeCaza.duracionQueNoAlcanza`): «casi no le haces daño y la pelea no termina, así que no
alcanza.»; de 2 min para arriba, en minutos.

**7. La app le pasa al plan el zeny y el peso de cada uno** (`Autopiloto.grupoParaFarmear`, `Registro.pesoParaPociones`).

### Cuánto cambia

Con el grupo de prueba en el nivel 90 (Caballero de lanza de líder, Cruzado de tanque, Sacerdote de apoyo y Cazador; equipo de tienda
+4 y Poción Blanca):
- **Sale:** al Santuario de Odín (3) por la Diadema de Fricca (del Hydrolancer, mini jefe), en grupo. Da ~0,73 por hora: una cada
  ~2,8 h para el Sacerdote y otra para el Cazador. El tanque toma ~1.394 Pociones Blancas por hora (≈ 279 k z).
- **Sigue sin salir:**
  - la Guarida de los Jefes III: contra el Maero «el grupo no aguanta, te puede matar»;
  - la Torre de Thanatos (F3) y (F5): «el grupo aguanta apenas»;
  - la Fábrica de Robots (2): ~2.376 por hora contra los comunes;
  - el Sótano de la Torre del Reloj (3): ~627 por hora contra los comunes.

### Lo que queda

- La Armadura de Goibne (la Guarida III) necesita un grupo más fuerte que el de tienda +4.
- Cuando el tanque va a la tienda (cada ~10 min, unos 2,5 min), los demás siguen cazando sin él: si alguien muere, la salida termina.
- Las Pociones Compactas, que pesan menos, no se cuentan para el tope de peso: cuestan 8 veces más.
- Las cartas de los mini jefes, con su chance de siempre.

### Comprobar en vivo

- En «Farmear el equipo», una salida a un mapa con mini jefe con «arriesgado solo por las pociones: … toma ~… por hora (≈ … z)».
- Sin salida, el informe con la razón de cada mapa («abre en el nivel…», «… no le alcanza el zeny…», «… con su peso carga…»).
- Si alguien muere en esa salida: «murió … en …; dejo ese mapa y elijo otra salida.» y otra salida, sin volver a ese mapa.

### Comprobado

- `MiniJefesV248Test` (13 pruebas):
  - los datos: 37 MVP y 44 mini jefes; el Arc Angeling y la Valquiria, mini jefes;
  - la clase «Boss»: las cartas por clase contra la Dragon Fly (mini jefe) y el Poring; la Ventisca, las 10 oleadas enteras contra un
    mini jefe y 7,75 contra uno común (lo congela); Exorcizar contra el Zombie sí, contra el Necromancer no;
  - los precios: la Blanca 200, la Roja 15, la Azul 50;
  - la nota de la pelea que no termina;
  - lo medido (una hora y media sin morir) y las muertes de hace poco (a las 6 h todavía cuenta; a las 12, no);
  - el tope de 1.440, el del peso (200 por viaje con 20.000 libres, ~960 por hora) y el zeny;
  - la salida al Santuario de Odín (3) en grupo, con su gasto; sin zeny, no sale y lo dice; con una muerte, no; con el nivel, «abre en
    el nivel 89»; la Guarida III, «no aguanta»; la Fábrica de Robots (2), «más de 400».
- `FarmeoSinSalidaV227Test`: los textos nuevos del informe.
- El núcleo: 196 archivos de prueba, 1.115 pruebas, todas bien. La app, en «Pruebas».

## La Torre sem Fim por día, el motor 274 y los drops de la 1.1.17 (v1.249, 16-dic-2026)

**Pedido** (Angel): «Continua buscando y corrigiendo errores o mejorando».

### Lo que pasaba

La copia del cliente del 15/12 (2.0.0-20261215132400) trae tres notas de parche (1.1.15, 1.1.16 y 1.1.17) y el motor del contenido
274 (la app seguía con el 273: issue «El motor del juego cambió…»). Contra la app:

1. **La Torre sem Fim da la entrada gratis cada día** (1.1.16: «cada personagem tem 4: 1 grátis, 2 com o Ticket da Torre e 1 por 35
   milhões de zeny. Voltam à meia-noite»). La app subía una vez por semana: después de subir no volvía hasta el lunes y se perdían 6
   de cada 7 subidas gratis.
2. **La confirmación del día trae con qué entra cada uno** (`opcoes`: la gratis, el ticket y el zeny) y el cliente acepta diciendo
   con cuál (`pagaCom: "gratis"`). La app aceptaba sin decirlo y sin mirar las opciones.
3. **La subida dura 1 h** (1.1.16; antes 4 h) y **la entrada cierra solo de 08:00 a 09:00 de Brasilia** (1.1.17; antes de 05:00 a
   09:00). La app no empezaba de 01:00 a 09:00 y, adentro, salía sola recién a las 4 h y 10 min.
4. **Dos finales nuevos** (1.1.16): un piso que no avanza (90 s sin bajarle vida a los monstruos) recomienza y los fallos seguidos
   terminan la subida (`falhas`); el líder puede terminarla (`encerrada`). La app los leía como «el grupo dejó la torre» y escribía
   «salimos».
5. **Menos drop en 6 monstruos** (1.1.17), que la app no tenía:

   | Monstruo | Objeto | Antes | Ahora |
   |---|---|---|---|
   | Gryphon (Mazmorra de Amatsu (F3)) | Guisarme | 30 % | 15 % |
   | | Garra de Grifo | 25 % | 12,5 % |
   | | Brigan | 53,35 % | 26,67 % |
   | Incubus (Geffenia (2)) | Anillo de oro | 10 % | 7,5 % |
   | | Anillo de diamantes | 3 % | 2,24 % |
   | | Fruta de Mastela | 16,5 % | 12,37 % |
   | Succubus (Geffenia (2)) | Anillo de diamantes | 5 % | 3,74 % |
   | | Fruta de Mastela | 16,5 % | 12,37 % |
   | Violy (Geffenia (2)) | Jalea real | 15,4 % | 11,55 % |
   | Mavka | Espejo de cristal | 15 % | 10 % |
   | Lady Solace (Torre de Thanatos (F9), (F10) y (F12), Campo de Juno (11)) | Granate | 10 % | 5 % |

6. **La traducción del juego** (`catalogo-es.json`) tenía 8 textos viejos de la Torre (las entradas por semana, de 05:00 a 09:00).
7. **Pociones con VIT o INT negativa** (1.1.17): en el juego el bot se trababa; ahora la poción solo pierde el bono del atributo. La
   app ya la contaba así (`Pociones.bono` toma la VIT negativa como 0; las de SP no llevan bono de INT): no cambia nada.
8. **Arremessar Poção y Slim Pitcher** (1.1.16) usan ahora las pociones de la cuenta (Roja, Blanca y Azul). La app no configura esas
   habilidades: no cambia nada.

### Qué cambia

**1. Una subida por día** (`Torre.dia`, `Torre.periodo`, `SubidaDeTorre.diaria`, `periodoHecho`, `hecho`). La ventana de la Torre dice
si la entrada gratis va por día (`regras.gratisPorDia`, como `regrasDoDia` del cliente) o por semana (`gratisPorSemana`); hasta que lo
diga, por día. El día cambia a las 00:00 de Brasilia. El día hecho se guarda en el teléfono (la misma clave que la semana: el número del
día, ~20.400, y el de la semana, ~2.900, no se confunden): con la actualización, hoy también sube. Los textos:
- «Torre sem Fim: los 4 tienen la entrada gratis de hoy; vamos a Alberta a subir (nivel de amenaza 0, sin pagar nada).»;
- «Torre sem Fim: es la subida gratis del día; pauso el bot y voy con el Guardião da Torre (Alberta).»;
- «Torre sem Fim: Cura ya usó la entrada gratis de hoy (vuelve a medianoche); hasta mañana no subo.» (también con «limite-do-dia»:
  «… ya usó las entradas de hoy»);
- el resumen de la Torre: «la subida de hoy ya está hecha (piso 12)» o «esperando la subida gratis del día».

Si el juego vuelve a darla por semana, la app vuelve a subir una vez por semana, con los textos de antes («de esta semana», «hasta el
lunes»).

**2. La subida que pasa la medianoche cuenta para el día en que empezó** (`MandadoDeTorre.inicioDeLaSubida`: la hora del resumen menos
lo que duró; si no llega, cuando entró). Una que empieza a las 23:40 de Brasilia termina al día siguiente, y el día nuevo conserva su
entrada: a la hora siguiente el líder vuelve a preguntar.

**3. Acepta con la gratis** (`Torre.confirmacionSegura`, `Torre.responder`). Con las entradas por día, la gratis tiene que estar entre
las opciones, disponible y sin costo, y la app responde `{aceita: true, pagaCom: "gratis"}`, como el cliente. Si la gratis no está
(quedan el ticket o los 35 millones), tiene tasa o eligieron otra, rechaza: nunca usa tickets ni la entrada por zeny. Sigue exigiendo
nivel de amenaza 0, piso 1 y 0 zeny.

**4. La hora** (`Torre.SERVER_SAVE`, `Torre.DURACION_MAXIMA_MS`). La entrada cierra de 08:00 a 09:00 de Brasilia (11:00 a 12:00 UTC) y la
subida dura hasta 1 h: no empieza de 07:00 a 09:00 (antes, de 01:00 a 09:00). Con la ventana que mande el servidor
(`regras.serverSave`), esa; también en el texto «de 08:00 a 09:00 (Brasilia) no se entra, por el Server Save».

**5. El tiempo adentro** (`MandadoDeTorre`): sale sola si pasa lo que el servidor dijo que quedaba (`restanteDaTentativaMs`, la última
corrida) más 10 min; si nunca lo dijo, 1 h y 10 min: «Torre: pasó el tiempo de la subida…».

**6. Los finales** (`Torre.motivoDelFinal`, como `umDe` del cliente): «los fallos terminaron la subida» (`falhas`), «el líder terminó
la subida» (`encerrada`), «el grupo dejó la torre» (`abandono`) y «se acabó el tiempo de la subida» (`tempo`; antes «se acabaron las
4 h»). Por ejemplo: «Torre: terminó la subida (los fallos terminaron la subida): piso 4 en 0:25:00.»

**7. El motor 274 y los drops de la 1.1.17** (`juego.json`, con `wiki-oficial.py`, `datos-del-motor.py` y `pesos-del-motor.py`): los 11
drops de la tabla, «Dónde cae» de los 9 objetos y el botín de los 8 mapas donde viven esos monstruos (zeny cada 100 monstruos, vendido
al NPC): la Mazmorra de Amatsu (F3), de ~95.600 a ~60.300; Geffenia (2), de ~106.500 a ~85.900; el Sótano de la Torre del Reloj (3), de
~64.400 a ~56.000; la Torre de Thanatos (F9), de ~101.300 a ~93.400. Las clases, las habilidades y el combate del motor no cambiaron. Las
guías calculadas no citan esos drops (la de Principios de Magia cita la Mavka por otro objeto).

**8. La traducción** (`catalogo-es.json`): los 8 textos de la Torre del juego en español de hoy (2 boletos por día, de 08:00 a 09:00).

**9. La explicación del interruptor** («Subir la Torre sem Fim (gratis)»): «Una vez por día sube la Torre sem Fim con la entrada gratis
de tus 4 personajes (vuelve a medianoche de Brasilia…)», «…entra con la gratis: nunca usa tickets ni la entrada por zeny…» y «La
subida dura hasta 1 h: no empieza de 07:00 a 09:00 (Brasilia), porque la entrada cierra a las 08:00 por el Server Save».

### Lo que queda

- La app no usa el botón «Encerrar» del líder: el juego recomienza el piso que no avanza y los fallos terminan la subida solos, y como
  mucho dura 1 h.
- La carta que da la Torre ahora puede ir al Álbum (1.1.17): la app la registra sola si es común, como las demás.
- Con 50 salas la fila debería ser cero; si no hay lugar, el líder vuelve a preguntar a la hora.

### Comprobar en vivo

- Hoy, pasada la medianoche de Brasilia y fuera de 07:00–09:00: «Torre sem Fim: los 4 tienen la entrada gratis de hoy…», «Torre: acepto
  la subida (nivel 0, entrada gratis, sin zeny, desde el piso 1).» y, al final, «Torre: terminó la subida (…): piso N en H:MM:SS».
- Al día siguiente, otra vez. Entre una y otra, el resumen de la Torre: «la subida de hoy ya está hecha (piso N)».
- En «Dónde cae», la Garra de Grifo y el Guisarme en la Mazmorra de Amatsu (F3), la mitad que antes.

### Comprobado

- `TorreTest` (21 pruebas):
  - la ventana por día (`gratisPorDia`), por semana (`gratisPorSemana`) y sin reglas;
  - `responder`: con `pagaCom: "gratis"` solo al aceptar;
  - el día cambia a las 03:00 UTC (00:00 de Brasilia);
  - la hora: a las 09:59 UTC se empieza, de 10:00 a 11:59 no, a las 12:00 sí, y de madrugada también;
  - los motivos del día («… de hoy (vuelve a medianoche)», «limite-do-dia»);
  - la confirmación del día: con la gratis disponible sí; sin ella, con tasa, con el zeny elegido o sin opciones, no;
  - la subida completa por día (cada uno acepta con `gratis`; al día siguiente vuelve a preguntar), la que pasa la medianoche (cuenta
    el día en que empezó), la de por semana (hasta el lunes) y los finales.
- `BalanceV206Test`: los datos son del contenido 274.
- `MotorV217Test`: la poción con VIT negativa cura sin el bono.
- El núcleo: 196 archivos de prueba, 1.119 pruebas, todas bien. La app, en «Pruebas».

## Todo el grupo de un vistazo: misiones, objetivos y combate (v1.250, 16-dic-2026)

**Pedido** (Angel): «Necesito que mejores el diseño de la ui/ux de la aplicación, muchas cosas están muy confusas y la información es
escasa, para ver las misiones y su progreso en general hay que entrar a varios apartados y solo es el del personaje principal, para saber
que están cazando de la misión, cuánto y como va el progreso, entre otras cosas, el daño que están haciendo etc».

### Lo que pasaba

- La app abría en la ficha de un personaje. Para ver a los demás había que tocarlos uno por uno arriba y entrar en Misiones de cada uno.
- Cada misión era una sola barra con la suma de sus objetivos («34 / 50»). No decía qué había que cazar o juntar, cuánto de cada cosa,
  dónde, ni si el piloto la estaba haciendo. Las del pase iban mezcladas con las demás (cuatro como mucho, sin el monstruo).
- Lo que caza el grupo y para qué misión solo salía en Cuentas › Más ajustes › Misiones e historia, y solo de la principal.
- El daño, lo recibido, la cura, los abates y las muertes de cada uno (el «Medidor do grupo» que manda el juego) solo salían en el
  diagnóstico, en una línea de texto.

### Qué cambia

**1. La pestaña Grupo, la de inicio** (`PantallaGrupo.kt`). En la barra de abajo reemplaza a Personaje: Grupo, Mapas, Pausar todo, Bot y
Registro. Tiene tres partes:
- **Resumen:**
  - «Ahora»: lo que caza el grupo y para qué. La misión del piloto (de quién es, en qué mapa, cada objetivo con cuánto lleva y cuánto
    falta), la Historia, el monstruo del pase, de las cartas o del farmeo del equipo, el objeto que elegiste o la EXP. Con el riesgo del
    mapa y si el piloto está en pausa.
  - El grupo sumado: EXP por hora, daño por segundo y botín de hoy.
  - Una tarjeta por personaje: clase y nivel, lo que hace («Cazando en Bosque de Payon», «Atacando Wolf»), vida y SP, EXP, daño (o
    cura, el apoyo) y abates por hora, su misión de ahora con su barra, su pase y su aviso con el botón que lo arregla. Al tocarla, su
    ficha.
- **Misiones:** las de todos, o las de uno con los chips de arriba. Primero cuántas hay en curso, para entregar y del pase. Cada misión
  con su tipo, lo del piloto («La está haciendo el piloto», «Es la siguiente del piloto», «En la cola del piloto: 2 antes»), cada
  objetivo, por qué no se acepta todavía, el premio y «Entregar». El pase de cada uno con las misiones de cazar que le faltan (el
  monstruo y cuánto lleva), las diarias y semanales, y si el grupo caza ahora su monstruo.
- **Combate:** el daño por segundo del grupo y de cada uno, con una barra para compararlos. De cada uno, el daño total (con el % mágico),
  lo recibido, lo curado, los abates (y por hora) y las muertes de la sesión de caza. Sin el medidor del juego todavía, los abates por
  hora y los segundos por abate que calcula la app para su mapa, marcados «calculado».

**2. Cada objetivo de misión, entero** (`ObjetivoVista`):
- qué pide (cazar, juntar u otra cosa, con su ícono) y «34 / 50» con su barra;
- «en {mapa}» y, para juntar, «lo sueltan …»: los monstruos del mapa que lo sueltan, los mismos que ataca el piloto
  (`LectorDeMisiones.aQuienAtacar`);
- «faltan ≈ 12 min»: la app lo mide con lo que avanzó en los últimos 20 min. Si no avanzó en el último minuto, o el personaje no caza o
  está en pausa, no lo dice.

**3. La ficha de cada uno** (la pestaña Personaje, que en la barra de abajo va bajo «Grupo»):
- «‹ Grupo» arriba para volver (y atrás también vuelve a Grupo);
- en Resumen, la tarjeta «Combate» (lo medido o lo calculado);
- en Misiones, las mismas tarjetas de misión y el pase con sus objetivos.

Los retratos de arriba abren la ficha. En Mapas y Bot, como antes, solo eligen de quién es lo que muestra esa pestaña.

**4. Lo que arma la pantalla** (`ControladorUi`):
- `misionesDe`: los objetivos, lo del piloto (su cola: las de un acompañante van como «grupo:ranura:misión»), el premio y la nota; de la
  principal, también el paso de la Historia con sus partes. Las de la cola del piloto salen aunque todavía no estén aceptadas.
- `paseDe`: el pase con sus misiones de cazar, las pendientes primero.
- `combateDe`: lo del medidor del juego (`Sesion.miMedida`, `EstadoDelMedidor.segundos`); sin eso, lo calculado (`rendimiento()`).
- `ahora`: lo que hace el grupo. No repite el texto del piloto cuando es el mismo objetivo; si el piloto no tiene nada que hacer ahora,
  dice lo que caza el grupo (el pase, la EXP…).
- El monstruo que ataca cada bot, con su nombre del juego en español («Atacando Wolf»; el servidor lo manda en portugués).

### Lo que queda

- El «faltan ≈ …» se mide en el teléfono: tarda un minuto en aparecer después de abrir la app.
- El medidor del juego es el de la sesión de caza: tras 5 min sin pelear dice «sesión terminada».
- En Grupo › Resumen cada personaje muestra su primera misión («+2 más»); las demás, en Misiones.
- Abandonar una misión, elegir el arma de premio a mano y poner misiones en el piloto siguen en Cuentas › Más ajustes › Misiones e
  historia.

### Comprobar en vivo

- Al abrir la app: Grupo, con «Ahora · Misión» y la misión del piloto (de quién, dónde, «34 / 50» y, al rato, «faltan ≈ …»).
- En Grupo › Misiones, las de los acompañantes con sus objetivos, y «La está haciendo el piloto» en la que hace.
- En Grupo › Combate, tras unos minutos cazando, el daño por segundo de cada uno.
- Tocar un personaje abre su ficha; «‹ Grupo» o atrás vuelven.

### Comprobado

- `AppRealTest.misionesConSusObjetivosYElPiloto` (nueva), con la app de verdad y una principal simulada con dos misiones del tablero:
  - la del piloto primero, «La está haciendo el piloto», con su objetivo (cazar, 34 de 50, en Bosque de Payon) y su premio;
  - la lista para entregar, con su objetivo de juntar completo;
  - «Ahora»: la misión del piloto, de quién es, dónde y su objetivo, sin repetir el texto del piloto;
  - capturas de Grupo, Grupo › Misiones y la ficha › Misiones, sin errores de pantalla.
- `AppRealTest.principalSimuladaRecorreTodo`: abre en Grupo, recorre sus tres partes y abre la ficha.
- `CapturasTest`: 7 capturas nuevas: Grupo (resumen, entero, misiones, las de uno y combate), la ficha con el combate y la ficha en
  pausa. Las de la ficha, ahora con la pestaña Personaje.
- La app: 49 pruebas, todas bien (con el SDK de Android bajado en la sesión). El núcleo no cambia; las dos, en «Pruebas».

## El español de las guías, sus datos al día y los atributos como en el juego (v1.251, 16-dic-2026)

**Pedido** (Angel): «Continua buscando y corrigiendo errores o mejorando».

### Lo que pasaba

1. **Restos del traductor automático en lo que se ve de las guías.** Las 14 guías de la comunidad que la app todavía muestra (Herrero
   de zeny y de carrito, Alquimista de ácido, de homúnculo y potter, Asesino de katar y crítico, Pícaro de farmeo y de arco,
   Superprincipiante normal y mago, Ninja mágico y de arrojadizas, Taekwon de patadas) y el equipo completo de las guías oficiales
   traían frases a medio pasar del portugués: «usted apaña menos», «deixe-el regenerar», «solo vale se aparecer», «FOR +2», «Hasta el
   Asesino Cruz usted usa escudo», «los alcantarillas». Las guías calculadas del Caballero, el Monje y el Sacerdote decían «Carta
   Louva-a-Dios» (en el juego, Carta Mantis).
2. **Datos que ya no son ciertos** en esas guías:
   - el conjunto Angelical «cae al 30 % de monstruos débiles»: cae al 10 % de cinco mini jefes (Mastering, Eclipse, Toad, Vocal y
     Vagabond Wolf) que solo viven en la Guarida de los Jefes I (abre al 30) y vuelven de 10 a 20 minutos después de caer;
   - el Pure Potter «no tiene fuente» del Tubo de ensayo vacío: lo vende a 3 z el Mercader de Herramientas del interior de Geffen;
   - las dos dagas, «sin efecto en combate»: el motor del juego tiene Maestría de Mano Derecha/Izquierda (la derecha pega el 50 % y la
     izquierda el 30 %, +10 % por nivel cada una);
   - el Homúnculo «sin habilidades»: las usa, y con la intimidad cordial (751 a 910) tiene +5 % de HP máximo, ATQ, ATQM y DEF; leal
     (911 o más), +10 % (nota de parche 1.1.9);
   - la Maestría de Ninja «aumenta el daño mágico»: solo recupera SP;
   - el carrito, «confirme el alquiler»: se alquila en la Kafra, y sin él no hay Revolución Rodante;
   - el Pure Potter dejaba la SUE en 98 porque «las dos en 99 costarían 1.274 puntos»: DES 99 y SUE 99 cuestan 1.256 de los 1.273 que
     da el nivel 99, y con lo que sobra la VIT llega a 9.
3. **«Mercader de Herramientas» salía «Comerciante de Herramientas»**: el corrector de las guías tomaba «Mercader» por el nombre viejo
   de la clase.
4. **Los atributos, en tres idiomas.** El juego en español los abrevia FUE, AGI, VIT, INT, DES y SUE (su catálogo: «FOR» y «STR» →
   «FUE», «DEX» → «DES», «SOR» y «LUK» → «SUE»), y así los muestra la pantalla de la build. Pero las guías decían STR, DEX y LUK (y las
   oficiales, FOR, DES y SOR); en inglés también los bonos de las piezas («DEX +2»), las runas, la nota del Rugido de Batalla («+4
   STR»), el registro («Build: subí STR a 50.»), la ficha del personaje y las metas de la build en la pantalla clásica; y en portugués,
   las comidas de la Culinaria («+5 FOR», «+3 SOR»).

### Qué cambia

1. **El equipo de las oficiales** (`herramientas/equipo-de-builds.py`, `AJUSTES` de la v1.251): con la copia de la wiki de hoy,
   `buildsOficiales` sale con 114 textos corregidos (las frases enteras, en tú, con los nombres del juego) y con los atributos del
   juego (el último ajuste: FOR y STR → FUE, DEX → DES, SOR y LUK → SUE).
2. **Las guías calculadas**: «Carta Mantis» en las salidas del Caballero, el Monje y el Sacerdote, y `builds-calculadas.py` otra vez.
3. **Las 14 guías de la comunidad**: el resumen, el equipo, las cartas, los cuidados y el por qué, reescritos en `juego.json` con los
   datos de hoy (los del punto 2 de arriba). La fase final del Pure Potter (del 50 al 99) pasa a FUE 1 · AGI 1 · VIT 9 · INT 1 · DES
   99 · SUE 99 (antes VIT 6 y SUE 98).
4. **`NombresDelJuego.QUEDAN`**: las tiendas del juego que empiezan como la clase vieja (Mercader de Herramientas, de Flechas, de
   Principiantes y Sepulcral) quedan como están.
5. **Los atributos como en el juego**:
   - al cargar las guías (las de `juego.json`, las calculadas, las trascendidas, las del Pistolero y las de `BuildsClases`),
     `NombresDelJuego.ATRIBUTOS` cambia STR/FOR, DEX y LUK/SOR sueltos por FUE, DES y SUE, como los nombres viejos de habilidades;
   - lo que escribe la app: `Atributos.NOMBRES_DEL_JUEGO` (el registro al subir un atributo, la bitácora, las metas de la build en la
     pantalla clásica), `EquipoDeBuild.nombreDeBono` (los bonos de las piezas, los conjuntos, los pesos de las runas y la revisión del
     Director), las comidas, las runas, la nota del Rugido de Batalla, los roles y la ficha del personaje;
   - `Atributos.NOMBRES` (STR…LUK) queda como clave entre la sesión y la app (el parámetro «STR extra»).

### Lo que queda

- El ataque: el juego en español dice ATQ y MATQ; la app todavía escribe ATK y «ATK mágico» (y ATQM en la pantalla nueva).
- Los monstruos, objetos y mapas dentro de la prosa de las guías oficiales siguen como en la wiki (la regla de `CLAUDE.md`).
- Las guías viejas que la app ya no muestra (las reemplazaron las calculadas) conservan su texto en `juego.json`; las fuentes de las
  calculadas (`herramientas/builds-calculadas/salida`) siguen con STR, DEX y LUK: se corrigen al cargarse.

### Comprobar en vivo

- Guías › Superprincipiante: «El conjunto Angelical cae al 10 % de los mini jefes de la Guarida de los Jefes I…».
- Guías › Alquimista (potter): el Tubo de ensayo vacío en el Mercader de Herramientas del interior de Geffen; la meta final con DES 99
  y SUE 99.
- En las piezas de una guía: «DES +2» (Guantes), «SUE +2» (Rosario). En el registro, al subir un punto: «Build: subí FUE a 50.».

### Comprobado

- `GuiasEnEspanolV251Test` (7 pruebas):
  - ninguna guía que se ve (ni su parte trascendida) trae restos del portugués;
  - el conjunto Angelical: cada pieza al 10 % de su mini jefe, que solo vive en la Guarida de los Jefes I (abre al 30); solo para
    Principiante y Superprincipiante; HP +900 y SP +100 con las cinco;
  - el Pure Potter: la fase final, los 1.273 puntos del nivel 99 (628 por cada atributo a 99), el Tubo de ensayo a 3 z en Geffen y los
    precios que cita;
  - lo que cambió en el motor: las dos dagas, la Maestría de Ninja, el Homúnculo y el carrito;
  - los textos de las oficiales (también las que hoy ninguna guía usa), sin portugués ni atributos viejos; la Carta Mantis;
  - los atributos: ninguna guía con STR, DEX, LUK, FOR o SOR; el corrector deja «DESTREZA» y «SM_STR»; los bonos, las comidas y las
    runas;
  - las tiendas del Mercader no son la clase.
- `SesionTest`, `NombresDelJuegoV242Test`, `PesosDeAtributosV225Test` y `EquipoDeBuildTest`, con las abreviaturas del juego.
- El núcleo: 197 archivos de prueba, 1.126 pruebas, todas bien. La app, en «Pruebas».

## Los sistemas del juego con su nombre en español (v1.252, 16-dic-2026)

**Pedido** (16-dic): «Continúa buscando y corrigiendo errores o mejorando».

### Lo que pasaba

1. El registro, los avisos y Bot › Lo que hace la app nombraban los sistemas del juego en portugués: «Torre sem Fim» y su «Guardião
   da Torre», el «Baú do Topo», las «Praças» de EXP, Zeny y MVP y su «Guardiã», el «Armazém», la «Culinária», el «Mestre» de la
   clase, la «Presença», «Coletar todos», «Não receber», «Copiar caçada do líder» (pestaña «Caçada»), «Purificar Minério», el «NPC
   Refino», los «mortos-vivos» y el «tesouro». El juego en español dice Torre sin Fin, Guardián de la Torre, Cofre de la Cumbre,
   Plaza de EXP (de Zeny, de MVP), Guardiana de la Plaza, almacén, Cocina, Maestro, Asistencia, «Recoger todos», «No recibir»,
   «Copiar la caza del líder» (pestaña Caza), Purificar Mineral, NPC Refinado, no muertos y tesoro.
2. «Abates» (la palabra del servidor) en todo lo que escribe la app: «240 abates/h», «s por abate», «faltan 120 abates», y en la
   pantalla Grupo «Abates», «Abates por hora» y «Seg. por abate». El juego en español dice «Derrotas» en el Medidor del Grupo y
   «monstruos derrotados» en lo demás.
3. «Pase de batalla», con minúscula (el juego: «Pase de Batalla»).
4. Lo que manda el servidor al recoger llegaba en portugués: los objetos de la Asistencia («3× Poção Laranja»), los títulos de las
   cartas que quedan en el correo («Cupom NATAL») y las misiones de los eventos; y la app decía «el baúl del día» (el juego: «Cofre
   del día»).
5. El nombre de cada plaza venía del servidor en portugués («Praça de EXP»), y el del Maestro de la clase también.
6. La guía del Pistolero hablaba de la carta «Esqueleto Arqueiro» (en el juego, Carta Esqueleto Arquero).

### Qué cambia

1. **Los nombres de los sistemas**, en lo que escribe la app (el registro, los motivos de «por qué no viaja», el diagnóstico, los
   avisos, Bot › Lo que hace la app y sus explicaciones): `Torre.kt`, `Plazas.kt`, `Armazem.kt`, `Culinaria.kt`, `CambioDeClase.kt`,
   `Sesion.kt`, `Grupo.kt`, `Piloto.kt`, `PlanDeRefino.kt`, `MandadoDeRefino.kt`, `MandadoDePurificacion.kt`, `PlanDeFarmeo.kt`,
   `Recogidas.kt`, y en la app `LoQueHaceLaApp`, `ControladorUi`, `MainActivity`, `ServicioCaza`, `Registro`, `Acompanante` y
   `Actualizador`. El interruptor de la Cocina: «Comer y cocinar (la Cocina del juego)».
2. **Derrotas y monstruos**: el Medidor del Grupo dice «Derrotas» (Grupo › Combate, la tarjeta Combate de la ficha y su línea en el
   registro: «9 derrotas (270/h)»); lo demás dice «monstruos»: «240 monstruos/h», «s por monstruo», «faltan 120 monstruos»,
   «Monstruos por hora», «Seg. por monstruo» y, en la probabilidad de las cartas, «1 de cada 10 000 veces que derrotas a ese
   monstruo».
3. **Pase de Batalla**, como en el juego (la pestaña de misiones, el interruptor, el aviso y el registro).
4. **`Recogidas.comoEnElJuego`**: lo que manda el servidor al recoger pasa por el catálogo del juego (lo que el juego deja en
   portugués queda tal cual): «Asistencia: recogí el día 11: 3× Poción Naranja.», «1 quedó por el peso: Cupón NATAL», «la misión
   «Derrota 10 Lunatic» del día 3», «el cofre del día 3», «el cofre de la semana 2».
5. **Las plazas y el Maestro**: el nombre que manda el servidor pasa por el catálogo («Praça de EXP» → «Plaza de EXP»; sin nombre,
   «Plaza de EXP», «de Zeny» o «de MVP»); el del Maestro de la clase también (sin nombre, «el Maestro»).
6. La carta de la guía del Pistolero: «Esqueleto Arquero».
7. Lo que no cambia: lo que la app compara con lo que manda el servidor (las opciones del menú de la Guardiana, el NPC «Purificar
   Minério», los nombres de las trascendidas para reconocer al guía, la región «Covil»), las claves de las preferencias («armazem»,
   «pracas») y las del protocolo. «Só itens» y «Aventura completa» (el estilo de las misiones) quedan así: el juego en español no
   las traduce.

### Lo que queda

- El ataque: el juego dice ATQ y MATQ; la app todavía escribe ATK (pendiente desde la v1.251).
- Lo que dicen los NPC en sus diálogos se muestra como llega.

### Comprobar en vivo

- Registro: «Torre sin Fin: …», «Plaza de EXP: …», «Almacén: abierto (… lugares).», «Cocina: como …», «Asistencia: recogí el día …».
- Grupo › Combate: «Derrotas» y «Por hora»; sin el medidor del juego, «Monstruos por hora» y «Seg. por monstruo».
- Bot › Lo que hace la app: «Guardar en el almacén de la Kafra», «Comer y cocinar (la Cocina del juego)», «Usar las plazas de EXP y
  Zeny», «Subir la Torre sin Fin (gratis)», «Pase de Batalla en grupo».

### Comprobado

- `NombresDeLosSistemasV252Test` (3 pruebas): las plazas con su nombre del juego (y la que el juego deja en portugués, tal cual); lo
  que se recoge (la Asistencia con «Poción Naranja», el correo con «Cupón NATAL», los eventos con «Derrota 10 Lunatic» y los
  cofres del día y de la semana); «monstruos» en la Jornada y en el progreso del día.
- Las pruebas que citaban los nombres viejos, con los del juego: `TorreTest`, `SesionTest`, `RevisionV211Test`,
  `MisionesSinTrabasTest`, `CambioDeClaseTest`, `NpcDeServicioTest`, `ArmazemTest`, `RecogidasTest`, `MedidorTest` («9 derrotas
  (270/h)»), `ProgresoDiarioV235Test` y `ZonaV228Test`; lo que llega del servidor en las pruebas sigue en portugués.
- El núcleo: 198 archivos de prueba, 1.129 pruebas, todas bien. La app, en «Pruebas».

## El ataque como lo abrevia el juego: ATQ, MATQ y MDEF (v1.253, 16-dic-2026)

**Pedido** (16-dic): «Continúa buscando y corrigiendo errores o mejorando» (lo que quedaba de la v1.251).

### Lo que pasaba

1. La app escribía el ataque con la abreviatura del inglés: «ATK» en los bonos de las piezas, las runas, las maestrías («Maestría
   de Espada +40 ATK»), las actuaciones del Bardo, los efectos del equipo, la mochila y el Director de equipo; el ataque mágico salía
   de tres maneras: «ATK mágico», «MATK» y «ATQM» (en la pantalla nueva), y la defensa mágica como «DEF mágica» o «DEFM».
2. Las guías mezclaban «ATK», «MATK», «ATQ», «MATQ» y alguna «ATQM» (de la wiki en portugués).
3. El juego en español dice ATQ, MATQ y MDEF (su catálogo: «ATK +%d%%» → «ATQ +%d%%», «MATK +%d» → «MATQ +%d», «Bônus de ATQM» →
   «Bono de MATQ»; la ventana del personaje: ATQ, MATQ, DEF y MDEF).

### Qué cambia

1. **Al cargar las guías**, `NombresDelJuego.ATAQUE` pasa «ATK» a «ATQ» y «MATK» y «ATQM» a «MATQ», como los atributos de la v1.251
   (`NombresDelJuego.abreviaturas`; los códigos como «SM_ATK» y las palabras que solo empiezan igual quedan).
2. **Lo que escribe la app**: `EquipoDeBuild.nombreDeBono` («ATQ», «MATQ», «MATQ %», «MDEF»), las runas («ATQ +3 %», «MATQ +8 %»,
   «MDEF +2»), las maestrías («+40 ATQ», «ATQ/HIT»), los Tambores y el Anillo de los Nibelungos, los efectos del equipo, el álbum,
   el Director de equipo, la nota del arma del Eden, los roles, la mochila de la pantalla nueva («MATQ», «MDEF») y la clásica, y el
   diagnóstico del combate.
3. Lo que no cambia: las claves de los parámetros que manda el servidor («ATK», «ATK arma», «MATK mín», «MATK máx»), que la app
   no muestra.

### Lo que queda

- CRIT y ASPD en la mochila de la pantalla nueva (el juego dice «Crítico» y «Velocidad de ataque»).

### Comprobar en vivo

- La mochila de la pantalla nueva: un arma con «ATQ 160»; un accesorio con «MDEF +5».
- Una guía con cartas de ataque: «Carta Andre: +20 de ATQ» en la del Pistolero.
- Las runas de una pieza: «ATQ +3 %», «MATQ +8 %».

### Comprobado

- `AtaqueComoEnElJuegoV253Test` (3 pruebas): el corrector de las guías (y lo que deja como está); ninguna guía que se ve dice ATK,
  MATK ni ATQM; los bonos, las runas y el Rosario con «MDEF +5».
- `BardosV238Test`, `EquipoDelEdenV172Test`, `MontadoV240Test`, `NombresDelJuegoV242Test`, `RunasTest` y `FueraDeLaBuildV230Test`,
  con las abreviaturas del juego.
- El núcleo: 199 archivos de prueba, 1.132 pruebas, todas bien. La app, en «Pruebas».

## La pareja de Percepción Mental y el dúo en el bot (v1.254, 16-dic-2026)

**Pedido** (Angel): «La mejor build de bardo y bailarina full soporte cuáles serían y porque» y, a «¿Quieres que agregue a la app el par
Bardo y Bailarina con Percepción Mental, y que la app ponga los dúos en el bot?», «Si y sus trascendencias».

### Lo que pasaba

- La app no ponía los dúos en el bot: el diagnóstico de habilidades decía «dúo: ejecución coordinada pendiente» y las builds del
  Ensemble pedían ponerlos a mano.
- El dúo del grupo se contaba con el nivel menor de los dos artistas (`Actuaciones.duoDelGrupo`). En el motor del juego sale con el
  nivel de quien lo empieza (el Bardo, en el bot del juego) y a la pareja le basta saberlo a cualquier nivel: un Bardo con Percepción
  Mental 5 y una Bailarina con 1 daban +22 % de EXP en la app y +50 % en el juego.
- Ninguna build tocaba Percepción Mental (+22/29/36/43/50 % de EXP base y de clase de los monstruos que mueren en su área de 9×9, no los
  jefes): Full Bragi y Full SP no la aprendían.

### Qué cambia

**1. Dos builds nuevas** (`herramientas/builds-calculadas/salida/percepcion-mental.json` y su informe `.md`; no reemplazan a ninguna):
- «Bardo — Percepción Mental (Poema de Bragi 10 y Ataque Musical 1)» (`bardo-njord`): Full Bragi con Percepción Mental 5, Ritmo
  Acústico 3 (lo pide), Una más 1 y Asesino del Desierto 5, sin Tablatura Perfecta. El dúo, en el nivel de clase 23 (a 5 en el 27).
- «Bailarina — Percepción Mental (Servicio para Ti 10 y Flecha Honda 1)» (`odalisca-njord`): Full SP con Percepción Mental 1 y Ritmo
  Acústico 3, sin Nomeolvides y con Ballet en Foco 9. El dúo, en el nivel de clase 23.
- Ritmo Acústico pide Poema de Bragi 10 al Bardo y Beso de Diosa 10 a la Bailarina: van antes.
- Los atributos y el equipo, los de Full Bragi y Full SP.

**2. Su parte trascendida** (`herramientas/builds-trascendidas/salida/trascendidas.json`):
- Ministril: Asesino del Desierto 10, Tablatura Perfecta 10 y Ojo de Buitre 10 (Lluvia de Flechas 4 de relleno). Mata un 2–22 % más
  que el Bardo y tiene un 22–25 % más de HP.
- Gitana: Ballet en Foco 10 y Ojo de Buitre 10 (Nomeolvides 10 y Lluvia de Flechas 8 de relleno). Mata un 10–29 % más que la
  Bailarina y tiene un 23–25 % más de HP.

**3. El dúo en el bot del Bardo** (`Actuaciones.duoDelBot`, `DecisorDeRoles.asignar`, `ConfigDeRol.aplicar` y `apoyos`). Con un
Bardo o Ministril con instrumento y una Bailarina o Gitana con látigo del grupo que sepan el mismo dúo, lo toca el Bardo, como el perfil
«Percepción Mental» del bot del juego («Con un Bardo o Ministril en el grupo, él toca el dueto y tú le sirves de pareja»):
- va primero en su lista general y en cada lista propia por monstruo (el bot recorre la rotación en orden y salta lo que no puede usar);
- «Preferir la habilidad que da más daño» va apagado: el dúo no hiere y el bot no lo usaría nunca;
- en «solo golpe básico», pasa a «habilidades y golpe básico»;
- una regla vieja del bot «solo contra estos monstruos» del dúo se quita;
- si su servidor lo anuncia como apoyo, va en su apoyo, mantenido.

Cuándo:
- solo si su servidor dice que el bot lo usa (como ataque o como apoyo), sin costo y con su arma; no si lo apagaste en el bot;
- el primero que saben los dos: Percepción Mental, Tambor Ensordecedor o Ritmo Lento. Fraseo Armónico no: solo suma con armas de
  nivel 4. De dos Bardos, el que lo sabe a más nivel;
- a la Bailarina no se lo pone: va de pareja;
- el Bardo que era solo apoyo (el del Ensemble) también ataca: el dúo nace junto al monstruo en las posturas que atacan y en «solo
  apoyo» el bot no usa la lista de ataque. Si lo marcaste tú «solo apoyo», sin dúo;
- un acompañante en su prueba de clase va sin dúo.

El papel lo dice: «rol apoyo y ataque (canciones de apoyo y ataque a distancia; toca Percepción Mental 5 con Gita)».

**4. El dúo del grupo, con el nivel del Bardo** (`Actuaciones.duoDelGrupo`): la EXP y el ATQ del grupo en los cálculos.

**5. El diagnóstico de habilidades**: «dúo: lo pone la app con la pareja en el grupo (lo empieza el Bardo)» o «dúo: configurado (lo toca
con su pareja del grupo)».

**6. Las builds del Ensemble** (`bardo-ensemble`, `odalisca-ensemble`): sus textos dicen que la app pone Tambor Ensordecedor en el bot
del Bardo.

### Cuánto cambia

Cazando solos (motor de combate del juego), como Full Bragi y Full SP: al 62, un 3 % y un 5 % menos (836 contra 862 y 736 contra 775
abates por hora contra el Grand Orc: hasta el dúo, Lecciones 3 en vez de 6); al 85 y al 99, lo mismo (1.622 y 398 el Bardo; 1.706 y 378
la Bailarina).

En grupo, contra Full Bragi + Full SP, los aliados matan lo mismo (de −0,8 % a +0,1 %: Cazador de DEX 346 → 346 al 99, Caballero de
lanza 569 → 570, Cruzado 251 → 250, Hechicero 709 → 709, Pistolero 231 → 231) y todo el grupo gana un 49–50 % más de EXP por hora.

Para el arquero (Cazador de DEX, Disparo Doble 10), Percepción Mental no da daño: con el par mata lo mismo que con Full Bragi + Full SP
(+21–34 % sobre solo) y gana un 81–101 % más de EXP por hora. Con Tambor Ensordecedor 5 en su lugar mata un 43–76 % más que solo
(un 19–31 % más que con el par: más botín), pero gana un 14–26 % menos de EXP que con Percepción Mental.

### Lo que queda

- No está medido en el juego: el dúo en el bot sale del perfil del bot del juego, de la ayuda de su rotación y del motor.
- La pareja tiene que estar a 14 celdas o menos: la app no la acerca (el bot del grupo la lleva con el líder).
- Si el servidor no anuncia el dúo como ataque ni como apoyo, la app no lo pone.
- Elegir el dúo según lo que se busca (EXP o botín): hoy va el primero que saben los dos.

### Comprobar en vivo

- Con el Bardo (`bardo-njord`) y la Bailarina (`odalisca-njord`) en el grupo, en BOT del Bardo: «… toca Percepción Mental 5 con …» y
  Percepción Mental primera en «Habilidades que el Bot usa». A la Bailarina, el juego le dice que sirve de pareja.
- El estado de Percepción Mental en los del grupo y +50 % de EXP por abate.
- Sin la Bailarina en el grupo, Percepción Mental sale de la rotación del Bardo.

### Comprobado

- `PercepcionMentalV254Test` (11 pruebas):
  - las dos builds: el dúo a 5 y a 1, lo que cambia contra Full Bragi y Full SP, el dúo en el nivel de clase 23 y su parte
    trascendida (Ministril y Gitana, con sus 117 puntos);
  - el dúo del grupo con el nivel del Bardo (+50 % con la pareja a 1; +22 % al revés);
  - quién lo toca: con pareja, con instrumento y látigo, con lo que dice el servidor, «solo apoyo», dos Bardos, el Ensemble (Tambor
    Ensordecedor) y Fraseo Armónico;
  - el reparto de papeles (el Bardo del Ensemble pasa a apoyo y ataque);
  - la config: primero en la general y en las listas propias, el tope, «solo golpe básico», la regla vieja de monstruos, apagado, sin
    grupo, en el apoyo si el servidor lo anuncia así, y el diagnóstico.
- `BuildTest`, `BuildsClasesTest` y `BuildsTrascendidasV239Test`, con las dos builds nuevas (54 builds; 6 de Bardo y 6 de Bailarina).
- El núcleo: 200 archivos de prueba, 1.143 pruebas, todas bien. La app, en «Pruebas».

## El grupo va junto a la tienda en la salida arriesgada (v1.255, 16-dic-2026)

**Pedido** (Angel): «Continua buscando y corrigiendo errores o mejorando». Es lo que quedaba de la v1.248: «Cuando el tanque va a la
tienda (cada ~10 min, unos 2,5 min), los demás siguen cazando sin él: si alguien muere, la salida termina.»

### Lo que pasaba

- En la salida a un mini jefe («arriesgada» solo por las pociones, v1.248) el grupo aguanta porque el tanque se lleva los golpes y toma
  ~1.400 pociones por hora. Cuando le faltaban, iba solo a la tienda (cada ~10 min, unos 2,5 min) y los demás seguían cazando sin él en
  el mapa del mini jefe. En esa salida la primera muerte la termina y deja el mapa.
- Si iba el líder (tu principal), solo lo acompañaban los que también necesitaban la tienda.
- Cada uno volvía apenas terminaba lo suyo: el que tenía menos que vender llegaba antes al mapa.
- Durante la salida, un acompañante que no busca piezas (el tanque del ejemplo de la v1.248) podía irse a su Plaza de EXP (30–60 min).
  La salida se vuelve a elegir cada 15 min: hasta entonces, los demás seguían en el mapa del mini jefe sin él.

### Qué cambia

**1. Va todo el grupo del líder** (`ServicioCaza.tiendaConElGrupo`, `revisarTienda` y `acompananteATienda`). En una salida «arriesgada»
solo por las pociones, con el líder en su mapa, si cualquiera del grupo del líder necesita la tienda (pociones, SP, peso o monedas), no va
solo: tu principal sale a la tienda y lleva a la misma a todos los que cazan con ella. En el registro:
- «Equipo: Redingo necesita tienda (le quedan 12 pociones); en la salida arriesgada va todo el grupo a la tienda y vuelve junto (nadie se
  queda en Santuario de Odín (3) sin Redingo).»
- «Grupo: Redingo va también a la tienda (vuelven juntos).», uno por cada acompañante.

Lo mismo si la que necesita la tienda es tu principal o si tocas «Ir a la tienda».

**2. Vuelven juntos** (`MandadoDeTienda.esperarA` y `TiendaEnGrupo`, en el núcleo). Cada uno, al terminar de vender y comprar, espera
junto al NPC, con el bot apagado, a los que siguen comprando:
- «Tienda: espero a Redingo para volver juntos a cazar.»;
- cuando terminan todos, «Tienda: ya terminaron todos; vuelvo a cazar.»;
- como mucho 90 s: «Tienda: esperé 90 s a Redingo; vuelvo a cazar.».

**3. Nadie del grupo del líder se va a su plaza** (`PracaDuranteElPase.motivo`, `pracaPrincipal`). Mientras dura la salida arriesgada,
ni tu principal ni los acompañantes que cazan con ella entran a su Plaza de EXP (ni a la fila). Si les toca el turno, sueltan el lugar:
«[Redingo] Plaza de EXP: me tocó en la fila, pero en la salida arriesgada nadie del grupo del líder se va; suelto el lugar.». La salida
dura lo que su tope del día; la plaza se hace después.

**4. Quiénes no van.** Los que farmean solos en su zona («cada uno en su zona») van a la tienda por su cuenta, como antes. Los que cazan
aparte (por su nivel, su prueba de clase o su plaza), también. Fuera de las salidas arriesgadas («con pociones» o menos) nada cambia:
cada uno va solo cuando lo necesita.

**5. Detalles.**
- Los que fueron con el grupo cuentan ese viaje como propio: no piden otro en 10 min.
- Si uno del grupo del líder no pudo salir con los demás (tenía la config a medio guardar), se lo vuelve a mirar cada 5 s durante el
  primer minuto y sale apenas puede; los demás lo esperan para volver.
- Mientras tu principal está en la tienda, la salida sigue «en el mapa» hasta 4 min y medio (antes 3): un viaje con espera no les
  cambia la config a los demás dos veces.
- Si tu principal no puede ir (en pausa, ocupada, en otro mapa o con turno en la fila de una plaza), el acompañante va solo, como antes.
- En `PLAN_PROGRESION.md`, los nombres de tres interruptores como en la app: «Subir la Torre sin Fin (gratis)», «Guardar en el almacén
  de la Kafra» y «Recoger todos».
- CRIT y ASPD (lo que la v1.253 dejó pendiente): el juego en español también los abrevia así («Bono de CRIT», «CRIT +5 contra monstruos
  Bestia», «Poción de Refuerzo de ASPD»), como HIT, FLEE, DEF y MDEF. La mochila de la pantalla nueva ya los escribe como el juego: no
  hacía falta cambiarlos.

### Lo que queda

- Si la compra de uno falla (el NPC no abre la tienda, no encuentra el camino), ese vuelve solo apenas falla, como antes.
- Los otros mandados cortos de uno solo (el refino, la purificación, el almacén de la Kafra) no llevan al grupo: son raros durante una
  salida y duran como la tienda.
- La espera cuenta en lo que tarda el viaje a la tienda (`Autopiloto.registrarViaje`), que el autopiloto descuenta del tiempo de caza.
- Las Pociones Compactas, que pesan menos, siguen sin contarse para el tope de peso (v1.248).

### Comprobar en vivo

- En una salida «arriesgado solo por las pociones» (Farmear el equipo, contra un mini jefe), cuando al tanque le quedan pocas pociones:
  «Equipo: … en la salida arriesgada va todo el grupo a la tienda y vuelve junto…» y «Grupo: … va también a la tienda (vuelven
  juntos).» de cada acompañante.
- En la tienda: «Tienda: espero a … para volver juntos a cazar.» y después «Tienda: ya terminaron todos; vuelvo a cazar.»; llegan al
  mapa casi a la vez.
- Mientras el tanque está en la tienda, nadie del grupo del líder sigue cazando en el mapa del mini jefe.
- Si a alguien del grupo del líder le toca la fila de su Plaza de EXP durante la salida: «… en la salida arriesgada nadie del grupo del
  líder se va; suelto el lugar.».

### Comprobado

- `TiendaEnGrupoV255Test` (6 pruebas):
  - la compra que termina espera junto al NPC sin pedir la vuelta y vuelve cuando el otro terminó (el trato con el NPC se cierra una
    vez);
  - no espera más de 90 s;
  - sin nadie a quien esperar vuelve como siempre;
  - el viaje del grupo dice a quién esperar: a nadie a sí mismo, al primero que sigue comprando;
  - en la salida arriesgada nadie del grupo del líder va a su plaza (fuera de ella, sí);
  - van juntos solo en la salida arriesgada con el líder en el mapa, y los que farmean en su zona van por su cuenta; los textos del
    registro.
- `TiendaTest`, `PocionesCompactasTest`, `CompraDePocionesTest` y `DiagnosticoV173Test` (la plaza durante el pase), como antes.
- El núcleo: 201 archivos de prueba, 1.149 pruebas, todas bien. La app, en «Pruebas».

## Crear cuenta y personaje desde la pantalla de inicio (v1.256, 16-dic-2026)

*Numeración:* estas cuatro (v1.256 a v1.259) se hicieron en paralelo con las v1.252 a v1.255 de arriba, y sus commits en la rama de
trabajo dicen v1.252 a v1.255. Al juntarlas con main pasaron a v1.256 a v1.259. En el mismo cambio, sus textos tomaron los nombres
de la v1.252: «monstruos» en vez de «abates», almacén, Cocina, Plaza de EXP y Torre sin Fin. También los comienzos del registro que
Bot reconoce para «lo último que hizo».

**Pedido** (Angel): «…también quiero saber si hay la posibilidad de que la propia aplicación pueda crear una cuenta y personaje etc»; y
después: «Con todo Pero antes, la creación de cuenta y personajes quiero que vaya en la primer pantalla cuando se inicia sesión».

### Lo que pasaba

- Para empezar había que crear la cuenta en la página del juego y el personaje dentro del juego, en el navegador. La app solo entraba con
  un personaje que ya existiera.
- Una cuenta sin personajes se quedaba en «Eligiendo personaje»: a los 45 s decía que el servidor no contestaba y reintentaba para siempre.

### Qué cambia

**1. En la pantalla de inicio**, debajo de «Conectar», el apartado «¿Primera vez en el juego?» con dos entradas:
- **Crear cuenta:** abre dentro de la app la página oficial de registro del juego (`roclassicidle.com.br/#cadastro`, la misma que abre
  el juego), en `CrearCuentaActivity`. La cuenta se crea ahí, con el correo y la verificación de Cloudflare de la página; la app no llena
  ni lee nada. Arriba, «‹ Volver a RO Idle». Después, el usuario y la contraseña nuevos van en los campos de inicio.
- **Crear personaje:** en la cuenta escrita arriba, sin abrir el juego. Al abrirlo, la pantalla baja hasta la tarjeta.
  - El nombre, con las reglas del juego mientras lo escribes y sus textos oficiales en español:
    - de 4 a 23 caracteres y sin espacios;
    - 23 bytes como mucho (las letras con tilde ocupan dos);
    - solo letras, números y _ - . entre ellas;
    - si sirve, lo dice: «Sirve · ocupa 10 de 23».
  - El sexo (Masculino o Femenino), el estilo de cabello (1 a 29) y el color de cabello (1 a 9): los del juego para humanos. Se eligen
    con anterior y siguiente, como las flechas del juego. No hay vista previa.
  - «Crear personaje»: la app entra a la cuenta con su propia conexión, lo crea en el primer espacio libre y sale.
    - Mientras tanto: «Entrando a la cuenta» y «Creando personaje...», con «Cancelar».
    - Al terminar: «Nyx_Arcana ya está en la cuenta …, en el espacio 3» y «Entrar con Nyx_Arcana», que lo pone en «Personaje» y
      conecta.
    - Si no se pudo, el motivo del juego («No se creó: Este nombre ya está en uso.»).

**2. Cómo lo crea el núcleo**, igual que la pantalla «Crear personaje» del juego (`Online.js` del 16-dic):
- `Cuenta.crear` (`NuevoPersonaje`): la sesión entra a la cuenta y al servidor de personajes y espera la lista entera y el estado del PIN.
  Después manda `CH_MAKE_CHAR3` (0x0a39, 36 bytes): el nombre (24 bytes en UTF-8), el espacio, el color, el peinado, la raza humana y el
  sexo. Nunca elige personaje ni entra al mapa.
- El espacio: el primero libre de los que tiene la cuenta (`vagasDaConta` del juego, con la cabecera 0x082d; 15 si no lo dice).
- La respuesta:
  - `HC_ACCEPT_MAKECHAR` (0x0b6f) trae el personaje creado;
  - `HC_REFUSE_MAKECHAR` (0x006e) trae un código: en uso, espacios, espacio bloqueado, nombre largo, no permitido o «más tarde», cada uno
    con el texto del juego;
  - sin respuesta en 20 s vuelve a pedir la lista, como el juego. Si el personaje está, se creó; si no: «El servidor tardó en
    responder. Inténtalo de nuevo.».
- Antes de mandarlo revisa el nombre (uno que no sirve o que ya está en la cuenta no se manda) y que haya espacios libres.
- Si se corta la conexión, reintenta dos veces como mucho. Si al volver el personaje ya está en la lista (se perdió la respuesta), se creó.
- `Evento.Creacion` dice cómo terminó; después la sesión suelta la cuenta.

**3. Una cuenta sin personajes** ya no reintenta para siempre: se detiene con «La cuenta no tiene personajes todavía. Créalo en la
pantalla de inicio con «Crear personaje».».

**4. En la app:**
- `CreadorDePersonajes`: tiene su propio hilo y su propia conexión, con la dirección y la versión del juego leídas como al conectar. No
  toca el servicio de caza ni lo guardado. Lo que hace queda en el Registro como «Crear personaje: …».
- En `ControlUi`: `creacion`, `crearPersonaje`, `revisarNombre`, `olvidarCreacion` y `crearCuenta`.

### Lo que queda

- Solo humanos (Principiante): el juego también ofrece Doram, que la app todavía no sabe llevar.
- No hay vista previa del peinado ni del color: se ven en el juego.
- Crear un personaje entra a la cuenta: con la app conectada no se puede (pide desconectar).
- Las cuentas con PIN de personaje: como al conectar, la app todavía no sabe escribirlo.
- La cuenta se crea en la página del juego. La app no la crea sola: la página pide el correo y la verificación de Cloudflare.

### Comprobar en vivo

- Pantalla de inicio › Crear cuenta: abre la página del juego en el registro; «‹ Volver a RO Idle» vuelve.
- Crear personaje con una cuenta nueva: «Creando personaje...» y, en unos segundos, «… ya está en la cuenta, en el espacio 1».
  «Entrar con …» conecta con él.
- Un nombre que ya existe: «No se creó: Este nombre ya está en uso.».

### Comprobado

- `CrearPersonajeV256Test` (13 pruebas, núcleo):
  - el paquete `CH_MAKE_CHAR3` byte a byte (36 bytes, el nombre en UTF-8) y los tamaños de 0x0a39, 0x0b6f, 0x006d y 0x006e en la tabla;
  - las reglas del nombre con sus textos, y los espacios de la cuenta (cabecera, 15 si no lo dice, el primero libre);
  - una cuenta vacía lo crea en el espacio 1 y la sesión termina con «Personaje creado: Nyx_Arcana (espacio 1).»; una con dos lo crea
    en el tercero, con el peinado, el color y el sexo por defecto;
  - el rechazo «en uso»; un nombre que ya está o que no sirve no se manda; sin espacios libres, el aviso;
  - sin respuesta en 20 s vuelve a pedir la lista: si está, se creó; si no, «El servidor tardó en responder…»;
  - la contraseña mala termina sin reintentar; una cuenta vacía al conectar se detiene con «La cuenta no tiene personajes todavía…».
- `AppRealTest.crearPersonajeRevisaAntesDeEntrar` (nueva), con el controlador de verdad: los avisos del nombre y de la cuenta,
  «Crear cuenta» abre `CrearCuentaActivity`, la captura sin errores de pantalla y, con la app conectada, «Desconecta primero…».
- `CapturasTest`: 5 capturas nuevas de la pantalla de inicio (crear, nombre que no sirve, creando, creado y no creado).
- El núcleo: 158 archivos de prueba, 1.139 pruebas, todas bien. La app: 55 pruebas, todas bien (con el SDK de Android bajado en la
  sesión). Las dos, en «Pruebas».

## Mapas más clara: dónde cazan ahora, qué rinde cada mapa y fijarlo (v1.257, 16-dic-2026)

**Pedido** (Angel): «Ahora mejora también las pantallas de Mapas y Bot…»; con la maqueta de Mapas aprobada: «Con todo».

### Lo que pasaba

- Mapas era una lista: el nombre, un número y el riesgo. No decía dónde cazaban ahora (solo «● Están aquí» si el mapa salía en la
  lista), ni por qué (el autopiloto, una misión, el pase), ni si había uno mejor: eso estaba en Bot, en otra frase.
- Para saber qué tenía un mapa había que ir al juego: ni los niveles ni los monstruos. Al tocarlo solo aparecía «Ir a cazar aquí».
- «Ir a cazar aquí» los llevaba, pero el autopiloto los podía mover a los 30 min. Fijar un mapa solo se podía buscando un objeto.

### Qué cambia

**1. «Ahora»**, arriba de todo y en las cuatro partes:
- El mapa donde cazan y por qué están ahí, en el orden en que manda cada cosa: «POR UNA MISIÓN», «POR LA HISTORIA», «POR EL PASE»,
  «POR UNA CARTA», «FARMEANDO EQUIPO», «BUSCANDO UN OBJETO», «LO FIJASTE», «LO ELIGE EL LÍDER» y, si no, el modo del autopiloto («LO
  ELIGE EL AUTOPILOTO», «EL AUTOPILOTO TE PREGUNTA», «AUTOPILOTO APAGADO»). Con su riesgo.
- Lo que rinde: EXP por hora (la del grupo: lo medido desde los 10 min, si no lo calculado), zeny por hora y abates por hora (del medidor
  del juego). Dice si la EXP es medida o calculada.
- Su puesto en la lista que se ve: «Es el mejor de los 6 para EXP.», «Es el 4.º de 6 para materiales: Mina de Mjolnir rinde un 238 %
  más.» o «No está entre los 10 mejores…».
- Qué hará el autopiloto: «se queda aquí: sumando EXP y zeny, ningún otro rinde un 15 % más», «se cambia solo a … en ~18 min», «espera
  tu OK en Bot», «el piloto de misiones elige el mapa»… (el autopiloto decide por EXP y zeny juntos: por eso puede quedarse en un mapa
  que no es el primero de una lista).
- Con el mapa fijado, «Soltar el mapa».

**2. La lista:** EXP, Zeny, Materiales y Buscar (antes «Objeto» y «Mejora»). Arriba, para quién se calculó: «Para el grupo de 4 · los
mueve a todos» o «Para Arkan». Cada mapa, además del valor y el riesgo:
- los abates por hora y los niveles de sus monstruos («Nv 13–25»);
- sus monstruos, de los que más hay a los que menos (los que el bot ataca);
- «● Están aquí» o «Fijado».

**3. Al abrir un mapa** (tocarlo otra vez lo cierra):
- «Por hora»: solo, la EXP base, la de clase y el zeny neto (con de dónde sale: «58 k de botín − 16 k de pociones (~120 por hora)»);
  en grupo, la EXP de todos, los abates y el zeny del botín.
- En grupo, «EXP de cada uno», con su barra.
- En Materiales, los que caen por hora.
- «Los monstruos», con su nivel: en grupo, cuántos de cada uno mata el grupo por hora; solo, cómo es la pelea («3 golpes (4 s) · te
  quita 45 HP», y si aciertas menos del 90 %).
- El riesgo explicado: quién lo corre (en grupo, el tanque), si se recupera solo, cuántas pociones bebe y los jugadores del mapa.
- «Ir a cazar aquí» y «Fijar aquí»: con «Ir» el autopiloto los puede cambiar si encuentra uno mejor; con «Fijar» se quedan ahí hasta
  soltarlo (`Autopiloto.mapaFijado`, el mismo de buscar un objeto). En el mapa donde ya están, solo «Fijar aquí».

**4. Detrás:**
- `ControlUi.ahoraMapa`, `fijarMapa` y `soltarMapa`; `FilaMapa` con `niveles`, `monstruos`, `detalle` (`DetalleMapa`) y `fijado`.
- Soltar un mapa fijado para buscar un objeto devuelve los monstruos que se ignoraban ahí.
- Grupo › «Ahora» dice «Mapa fijado» si lo fijaste sin buscar un objeto; el autopiloto, «lo fijaste en Mapas».
- Mapas se redibuja con cada armado de la vista: lo que no está en ella (el mapa fijado, el modo, lo medido) se ve al momento.

### Lo que queda

- En grupo no hay EXP de clase por mapa: el cálculo del grupo da la EXP base de cada uno.
- El zeny del grupo es el del botín (las pociones del tanque no se restan).
- Fijar es de la principal y su grupo: las cuentas que cazan cada una por su lado van con «Ir a cazar aquí».

### Comprobar en vivo

- Mapas con el grupo cazando: «Ahora» con el mapa, «LO ELIGE EL AUTOPILOTO», la EXP del grupo y su puesto en la lista.
- Abrir un mapa: la EXP de cada uno, los monstruos con cuántos mata el grupo y el riesgo con el nombre del tanque.
- «Fijar aquí» en otro mapa: viajan, «Ahora» dice «LO FIJASTE» y, pasados 30 min, el autopiloto no los mueve; «Soltar el mapa» lo
  devuelve al autopiloto.

### Comprobado

- `AppRealTest.mapasAhoraFijarYSoltar` (nueva), con la app de verdad y una principal simulada en el Bosque de Payon:
  - «Ahora» con el mapa, «LO ELIGE EL AUTOPILOTO» y, con el modo «Me pregunta», «EL AUTOPILOTO TE PREGUNTA»; sin cálculo, «El
    autopiloto todavía no calcula…»;
  - «Fijar aquí» donde están: queda fijado sin viajar; «Ahora» dice «LO FIJASTE», el autopiloto «lo fijaste en Mapas» y Grupo «Mapa
    fijado»; buscando un objeto, «BUSCANDO UN OBJETO»;
  - «Soltar el mapa» lo suelta (y el objeto buscado) y lo dice según el modo; fijar otro mapa sin el servicio no queda fijado;
  - el puesto en la lista: el mejor, el 2.º con cuánto más rinde el primero, el único y fuera de la lista;
  - las capturas de Mapas con «Ahora» y con el mapa fijado (se redibuja al fijar), sin errores de pantalla.
- `CapturasTest`: 4 capturas nuevas de Mapas (la lista entera con el primero abierto, otro abierto, fijado y Materiales).
- La app: 60 pruebas, todas bien (con el SDK de Android bajado en la sesión). El núcleo no cambia: 1.139 pruebas, todas bien. Las dos,
  en «Pruebas».

## Bot más clara: lo que hace cada interruptor, lo que espera tu OK y el bot de cada uno (v1.258, 16-dic-2026)

**Pedido** (Angel): «Ahora mejora también las pantallas de Mapas y Bot…»; con las maquetas de Bot aprobadas: «Con todo».

### Lo que pasaba

- «Lo que hace la app» era una lista de 10 interruptores. Uno encendido no decía si estaba haciendo algo ni cuándo fue la última vez:
  había que leer el registro, y con 4 personajes sus 400 líneas se van en menos de una hora.
- Con «Me pregunta», lo que el autopiloto proponía estaba en otro lado (Límites › Lo que propone): en Bot solo había un enlace, y la
  notificación mandaba a buscarlo allí.
- Qué hace cada interruptor estaba al final, en «¿Qué hace cada uno?», lejos del interruptor.
- El bot del juego era el de uno solo, debajo de todo: para ver el de otro había que elegirlo arriba y bajar. Los modos de ataque no se
  llamaban como en el juego («Skills + básico») ni decían qué hacía cada uno. Las pociones que bebe, el radio y los monstruos ignorados
  estaban plegados en «Más ajustes del bot».
- Las opciones de «Comprar y refinar equipo» no cabían («Refino: el arma y lo defin…»).

### Qué cambia

**1. Dos partes:** «Lo que hace la app» y «Bot del juego», con un control arriba (la pestaña se llama «Automático»).

**2. Lo que hace la app:**
- La tarjeta del autopiloto (mapa, pociones y habilidades): el modo, qué hace y «Límites ›». Cazando, dice además dónde cazan y qué
  hará con el mapa: «Cazan en Bosque de Payon. El autopiloto se queda aquí…» o «Conviene Campo de Prontera: espera tu OK aquí abajo.».
- «ESPERA TU OK»: cada cosa que el autopiloto quiere hacer, con «Hazlo» y «Ahora no».
  - Con «Me pregunta», todo: mapa, pociones, roles y habilidades, compras y farmeos.
  - Con «Automático» o «Apagado», solo las compras y los farmeos de equipo: lo demás lo hace o no lo hace él.
  - «Ahora no» no la vuelve a proponer en 1 h. Sigue estando en Límites › Lo que propone.
- «● 7 de 9 encendidos» con «Encender todo» (o «● Todo automático» con «Apagar todo»): reemplaza la tarjeta «Todo automático».
- Los interruptores van en tres grupos: Equipo y mochila; Comida y contenido del juego; Farmeo. Cada uno trae:
  - su icono;
  - debajo del título, lo último que hizo, cuándo y quién: «Hace 12 min · Bruma: Como Ensalada de Fuerza…», «Encendido · todavía
    nada en esta sesión» o «Apagado»;
  - al tocar el título, qué hace (antes estaba en «¿Qué hace cada uno?», al final).
- Las opciones llevan su título arriba:
  - «Qué compra y farmea»: Solo la build · Lo que rinda más;
  - «Refino arriesgado (arriba del nivel seguro)»: El arma primero · Todo por igual;
  - «Cómo van» y «Tope por día».

**3. Bot del juego:**
- Los de la cuenta de un vistazo, dos por fila: cómo ataca, cuándo bebe (HP y SP), cuántas habilidades usa y «● Cambios sin guardar».
  Tocar uno lo elige (como su retrato).
- El elegido, por secciones:
  - «Cómo ataca»: los tres modos con el nombre del juego («Solo ataque básico», «Habilidades y ataque básico», «Solo habilidades») y
    qué hace cada uno.
  - «Pociones»: cuándo bebe de HP y de SP, cuál lleva y para cuánto le alcanza, y cuáles bebe (antes plegadas).
  - «Habilidades en rotación · N de 5»: numeradas, con ✕ para sacarlas y «Poner en rotación (N más que sabe)».
  - «Botín y monstruos»: «Recoger objetos del suelo», el radio de recogida y los monstruos ignorados en el mapa (como los llama el
    juego).
  - «Guardar en el juego», «Deshacer» y «Volver a la config de la primera conexión».

**4. Detrás:**
- `Registro.automatismoDe` sabe de qué interruptor es cada línea del registro y de quién. `Registro.ultimaDe(clave)` guarda la
  última de cada uno aparte de las 400 líneas.
- `Autopiloto.pospuestas` guarda los «Ahora no» (1 h). Nuevos: `ControlUi.hacerPropuesta` y `posponerPropuesta`, `BotAppVista.propuestas`
  y `estadoMapa`, `ParteAutomatica.ultimo` y `OpcionesDeParte.titulo`.
- La notificación de «Me pregunta» dice que la propuesta está en Bot («tócale «Hazlo» o «Ahora no»»), y Mapas dice «espera tu OK en Bot».
- Las capturas de ejemplo usan los nombres de habilidades del juego (Golpe Fulminante, Impacto Explosivo, Seguimiento…).

### Lo que queda

- «Lo último» es de esta sesión de la app: al reabrirla, cada interruptor empieza en «todavía nada».
- El farmeo de equipo no tiene la barra de «hoy» de la maqueta, porque el tiempo usado del día no se guarda aparte. Sale en el texto
  de «Ahora».

### Comprobar en vivo

- Bot con el grupo cazando: la tarjeta del autopiloto dice dónde cazan y qué hará, y cada interruptor encendido dice lo último que
  hizo.
- Con «Me pregunta», la propuesta sale en Bot: «Hazlo» la hace; «Ahora no» la esconde y no vuelve en 1 h.
- Bot del juego: tocar a otro en las tarjetas cambia lo de abajo; cambiar el modo de ataque, guardar y ver en el juego que quedó.

### Comprobado

- `AppRealTest.botLoUltimoYLoQuePropone` (nueva), con la app de verdad y una principal simulada en el Bosque de Payon:
  - de qué interruptor y de quién es cada línea (con el nombre delante, detrás del prefijo o de la principal), y las que no son de
    ninguno (el diagnóstico del pase, el botín del Codex, el autopiloto);
  - lo último de cada interruptor con quién lo hizo, aunque la línea ya se fue de las 400 del registro; «todavía nada» y «Apagado»;
  - con «Me pregunta», los roles y el mapa propuestos; con «Automático», ninguno de los dos;
  - «Ahora no» lo esconde 1 h y la tarjeta del modo lo dice; «Hazlo» sin el servicio dice «Conéctate primero.» y una que ya no está,
    que el autopiloto lo volvió a calcular;
  - sin cazar, la tarjeta del modo no dice dónde; y «Bot del juego» se ve sin errores de pantalla.
- `CapturasTest`: Bot › Lo que hace la app (arriba y entera) y Bot del juego con los 4.
- La app: 62 pruebas, todas bien (con el SDK de Android bajado en la sesión). El núcleo no cambia. Las dos, en «Pruebas».

## Crear cuenta con datos inventados: la app la deja lista y cazando (v1.259, 16-dic-2026)

**Pedido** (Angel): «Y como funciona la creación de cuentas? Si solo va a abrir la ventana y tendré que hacer todo yo de nada me
funciona»; y después: «Que también invente los demás datos, con un botón genere esos datos y los guarde».

### Lo que pasaba

- «Crear cuenta» (v1.256) solo abría la página oficial de registro. Por cada cuenta había que escribir allí nombre, teléfono, correo,
  usuario y contraseña; volver a la app, escribir el usuario y la contraseña, crear el personaje y conectar.
- La página pide «Confirma que eres humano» (Cloudflare Turnstile): el servidor del juego la exige para registrarse
  (`/turnstile/config`: `modoDoCadastro: "exigir"`). Eso lo hace la persona: la app no lo hace ni lo salta.

### Qué cambia

**1. Los datos, inventados con un botón y guardados:**
- «Crear cuenta» (Inicio) inventa nombre y apellido, teléfono, usuario, contraseña y el personaje (nombre de fantasía, sexo, peinado y
  color) y los guarda cifrados con las demás cuentas (`Credenciales`). «Generar otros datos» inventa otros. Cada dato se puede cambiar a
  mano y se guarda al momento.
  - El teléfono no es de nadie: `+1 (área) 555-01xx`, de los cien números de América del Norte reservados para la ficción.
  - El usuario, `nombre_ape1234`; la contraseña, 12 letras y cifras (sin las que se confunden) con al menos una minúscula, una
    mayúscula y una cifra.
- El correo no se inventa: va el tuyo («TU CORREO»), el mismo en todas las cuentas, y la app lo recuerda para las próximas.
  - El servidor del juego revisa que el correo exista y reciba mensajes. Sus textos: «Ese correo no existe. Usa tu correo real para
    crear la cuenta.» y «Ese correo no recibe mensajes. Revisa la dirección o usa otro correo.».
  - Uno inventado sería de otra persona (le llegarían los correos del juego y podría quedarse con la cuenta con «Olvidé mi
    contraseña») o el juego no lo aceptaría. Los de `example.com`, reservados para ejemplos, no reciben correo (su MX es nulo).
  - Con el tuyo, «Olvidé mi contraseña» te llega a ti.
- Lo revisa como la página del juego (`ot` y `fe` de su main.js, con sus textos en español) antes de mandarlo:
  - nombre de 2 a 60 caracteres;
  - correo (sin correo: «Escribe tu correo: el juego pide uno de verdad.»; uno de los reservados para ejemplos, con el texto del
    juego);
  - teléfono con + y código de país (8 a 15 cifras);
  - usuario de 4 a 23 (letras, números y _) y contraseña de 4 a 23;
  - el nombre del personaje, con las reglas del juego.
- Antes de crearla dice dónde va a quedar: «Va a ser tu cuenta principal…» o «Va a ser tu acompañante N…».

**2. La página del juego, ya escrita:**
- «Crear la cuenta en el juego» abre dentro de la app la página oficial de registro, en español, con todos los datos escritos y la
  ventana de registro abierta.
- Tú tocas «Registrarme» (y marcas «Confirma que eres humano» si aparece). La app no toca la verificación ni el botón.
- Arriba, la app dice qué falta:
  - «Ya escribí tus datos…»;
  - «Marca «Confirma que eres humano»…»;
  - «Enviando tus datos al juego…»;
  - «La página dice: «…» Corrígelo ahí mismo…». Ese rechazo queda guardado para verlo en la app.

**3. Lo demás lo hace la app:**
- Cuando el juego la acepta, la app la guarda como creada y vuelve sola. Lo sabe porque la página va al juego con el pase de entrada
  (`play…/#entrada=usuario.pase`) o muestra «Cuenta creada». Guarda lo que se mandó: si cambiaste algo en la página, queda eso.
- Crea el personaje en la cuenta nueva con su propia conexión (`CreadorDePersonajes`), sin tocar a los que cazan. Si el nombre estaba
  ocupado: «Probar con otro nombre» (inventa otro) o «Crear a X otra vez».
- La pone en uso:
  - sin cuenta principal, queda de principal y entra a cazar;
  - con una, de acompañante en la primera ranura libre, y se conecta con tu grupo (como «Agregar cuenta»);
  - con las 5 ranuras llenas, queda guardada sin usar.
- Si el teléfono cerró la app mientras estabas en la página, al volver sigue igual: la última, creada hace menos de 15 min y sin
  personaje, una sola vez.

**4. «Cuentas creadas con la app»** (debajo):
- Las que hizo la app, la más nueva primero, con su personaje, el día y dónde está ahora: «Tu principal», «Acompañante 2», «Sin
  usar», «Falta su personaje» o «Creando su personaje».
- Al tocar una: su contraseña, nombre, teléfono y correo, y dos botones:
  - «Copiar datos» (el portapapeles la marca como sensible);
  - «Usarla» (la pone arriba para conectar) o «Crear personaje».

**5. Detrás:**
- Núcleo: `CuentaNueva` y `CuentasNuevas` (inventar, revisar como la página y guardar; un borrador nuevo reemplaza al de antes).
- App:
  - `FlujoDeCuentaNueva`: el flujo y dónde queda cada cuenta.
  - `CrearCuentaActivity`: la página. Escribe los datos con sus eventos, mira cómo va cada 0,7 s y toma el pase.
  - `Credenciales.cuentasNuevas` y `correoPropio`.
  - La tarjeta de Inicio, `CrearCuenta.kt`.
- El registro anota cada paso, sin la contraseña.

### Lo que queda

- La página acepta los teléfonos `555-01xx`, pero el servidor podría rechazarlos. Si pasa, la app muestra lo que diga la página y se
  puede escribir otro.
- No se sabe si el juego acepta el mismo correo en varias cuentas: la página no dice nada de eso. Si dijera que ya está en uso, la
  app muestra su texto y va otro correo tuyo.
- La lista no tiene «Quitar».
- Si ya tienes cuenta principal, la nueva no la reemplaza: queda de acompañante.

### Comprobar en vivo

- «Crear cuenta», escribir tu correo una vez, «Crear la cuenta en el juego»: la página abre con todo escrito.
- Tocar «Registrarme» (y la casilla si sale): la app vuelve sola, crea el personaje y lo pone a cazar, de principal o de acompañante.
- Un usuario ya usado: la app dice lo que dijo la página. Cambiarlo allí o en la app y volver a intentar.
- «Copiar datos» y pegarlos: van usuario, contraseña, personaje, nombre, teléfono y correo.

### Comprobado

- `CuentaNuevaV259Test` (núcleo, 9 pruebas):
  - 400 cuentas inventadas pasan la revisión de la página, con el teléfono de ficción, el usuario, la contraseña y el personaje en su
    forma;
  - sin el correo del jugador, pide que lo escriba; los dominios reservados para ejemplos, con el texto del juego;
  - la misma semilla da lo mismo, y los nombres de personaje no llevan palabrotas ni términos del equipo;
  - la revisión dice lo mismo que la página, con sus textos;
  - se guarda y se lee igual (una entrada rota no tira las demás); un borrador nuevo reemplaza al de antes y las creadas quedan;
  - el personaje sale como lo crea el juego.
- `AppRealTest`, con la app de verdad y sin red (el personaje lo «crea» un simulador):
  - `crearCuentaConDatosInventados`:
    - inventa y guarda;
    - pide el correo: no recuerda uno de `example.com`; sí el tuyo, que queda en la siguiente;
    - revisa el teléfono como la página;
    - abre la página con esa cuenta y, al volver creada (con la contraseña cambiada en la página), crea el personaje; con el nombre
      ocupado, prueba con otro;
    - la primera queda de principal y conecta; la segunda, de acompañante 1 con el grupo encendido;
    - la lista con dónde está cada una, y «Copiar datos».
  - `laCuentaSigueSolaSiLaAppSeCerroEnLaPagina`: la de recién sigue sola una vez; si falla, no vuelve a probar sola; una de hace días
    no se toca.
  - `laPaginaDeRegistroGuardaLaCuentaCreada`: abre la página en español y lo del juego se queda en la página. Con el pase de entrada
    (como lo arma la página), guarda la cuenta como creada, con el usuario y la contraseña, y vuelve.
- La página de verdad (roclassicidle.com.br/es, con su código de hoy) en Chromium, con los scripts de la app (`JS_ESTADO` y
  `jsRellenar`, leídos de su código).
  - Sin mandar nada al juego: la API (la verificación y `/cadastrar`) y Cloudflare, simulados; analítica, imágenes y fuentes,
    cortadas. El clic en «Registrarme» lo dio la prueba, contra el `/cadastrar` simulado.
  - Escribe los seis datos y abre la ventana de registro, también si escribe antes de que terminen los scripts de la página. La
    página los toma y manda lo escrito.
  - Ve el envío, el rechazo del juego, el de la página (su texto en español, el mismo de la app), la casilla de Cloudflare
    (simulada) y «Cuenta creada».
  - Aceptada con pase, la página va a `play.roclassicidle.com.br/#entrada=usuario.pase`; el pase lleva letras, cifras, - y _.
- El correo:
  - `example.com`, `.net` y `.org` tienen MX nulo: no reciben correo.
  - Los textos del servidor sobre el correo salen del paquete en español de la página.
- `CapturasTest`: «Crear cuenta» con los datos, sin correo, rechazada por la página, creando el personaje, sin personaje y lista; y
  la lista de las creadas.
- Ya junto con main (v1.252 a v1.255): la app, 72 pruebas; el núcleo, 1171. Todas bien (con el SDK de Android bajado en la sesión).
  Las dos, en «Pruebas».

## La creación del personaje ya no se queda trabada; otra cuenta mientras tanto (v1.260, 16-dic-2026)

**Pedido** (Angel, con la captura de una cuenta recién creada en «Creando su personaje»): «Se queda ahí, no pasa nada y no me deja crear
otra cuenta».

### Lo que pasaba

- La cuenta quedaba creada en el juego, pero el personaje no: la app se quedaba en «Creando personaje...» sin mandar el pedido.
- Antes de pedirlo, la app espera dos cosas: la lista de personajes de la cuenta (para usar el primer espacio libre y no repetir un
  nombre) y saber que la cuenta no pide PIN. En una cuenta nueva, la lista no se daba por leída:
  - llega vacía, y la app contaba la espera desde el primer personaje, que no llega;
  - sus páginas pueden llegar con el número nuevo, 0x0b72 (`ACCEPT_ENTER_NEO_UNION_LIST2`, que el cliente del juego lee igual que la
    0x099d). La app no lo conocía y seguía esperando una página que ya había llegado;
  - si el juego no manda el estado del PIN, la app esperaba a que la lista estuviera leída, y eso no pasaba.
- Así nunca pedía el personaje. Lo cortaba el vigilante de la conexión a los 45 s (y volvía a entrar igual) o el límite de la app a los
  3 minutos. Mientras tanto la pantalla no decía nada más.
- Mientras se creaba ese personaje, la app no dejaba empezar otra cuenta: «Generar otros datos» decía «Espera: está creando el
  personaje.», y «Crear personaje» en otra cuenta, «Espera: está creando otro personaje.».

### Qué cambia

**1. Crea el personaje también en una cuenta vacía** (núcleo, `Sesion`):
- Las páginas con el número nuevo (0x0b72) cuentan como las de siempre, también al entrar a cazar.
- La lista se da por leída en tres casos: llegó entera, llegaron todas las páginas pedidas, o lleva 5 s sin novedades. Cuenta como
  novedad la entrada aceptada, la lista o una página, aunque vengan vacías.
- Sin el estado del PIN, sigue cuando la lista lleva 3 s quieta (antes contaba desde el primer personaje).
- Si el personaje ya está en la cuenta, lo usa: «X ya estaba en la cuenta Y, en el espacio N: no hizo falta crearlo.». Pasa si el juego
  lo creó la vez anterior y la respuesta no llegó, o si lo creaste en el juego. Antes decía «Este nombre ya está en uso.».

**2. Dice qué hace mientras lo crea** (evento `Creando`, en la pantalla debajo de «Creando a X»):
- «En la fila de entrada: lugar 3 de 12, unos 2 min»;
- «Leyendo los personajes de la cuenta»;
- «Pidiendo al juego que cree a X (espacio 1 de 9)»;
- «El juego no contestó en 20 s: miro si ya está en la lista»;
- «Reintento en 5 s (2.º intento de 3): el servidor no contestó en 45 s (paso: personajes)».

**3. Nunca se queda «creando»** (`CreadorDePersonajes`):
- El límite de 3 minutos cuenta solo fuera de la fila de entrada. En la fila dice su lugar y espera lo que haga falta.
- Al llegar al límite, corta y dice «El servidor tardó en responder. Inténtalo de nuevo.».

**4. Cancelar, y otra cuenta mientras tanto** (Inicio, «Crear cuenta»):
- Mientras crea, dos botones: «Cancelar» y «Crear otra cuenta».
  - «Cancelar» corta la creación. La cuenta queda en la lista con «Falta su personaje» y el aviso «Cancelaste la creación del
    personaje. Puedes crearlo cuando quieras, aquí o en la lista de abajo.».
  - «Crear otra cuenta» inventa datos nuevos sin cortar la creación de la anterior.
- Si otra cuenta queda creada mientras tanto (o pides su personaje), su personaje va después y empieza solo:
  - en la lista dice «Su personaje va después»;
  - empieza cuando termina el de ahora: creado, fallido o cancelado.
- Con el personaje sin crear («El personaje no se creó: …»), también «Crear otra cuenta».

### Lo que queda

- No se sabe qué mandó el servidor en la cuenta trabada: la app no guarda los paquetes. El arreglo cubre los tres casos que dejaban la
  lista sin leer. Si vuelve a tardar, la pantalla dice en qué paso va y, como mucho a los 3 minutos fuera de la fila, termina con el
  motivo.
- La cuenta que quedó sin personaje no se arregla sola: se abre en «Cuentas creadas con la app» y se toca «Crear personaje» (o «Crear
  a X otra vez»).

### Comprobar en vivo

- Crear una cuenta y tocar «Registrarme» en la página: la app vuelve y en segundos dice «Pidiendo al juego que cree a X…». Después,
  lista.
- Mientras crea, «Crear otra cuenta»: salen datos nuevos y en la lista la anterior dice «Creando su personaje».
- «Cancelar»: la cuenta queda con «Falta su personaje» y se puede crear después.
- La cuenta que se quedó trabada: «Crear personaje».

### Comprobado

- `CrearPersonajeV260Test` (núcleo, 9 pruebas, con el servidor falso):
  - una cuenta nueva sin personajes y sin estado del PIN, con la página 0x0b72 vacía: a los 2 s todavía no pide, a los 4 s pide el
    personaje en el espacio 1, y termina bien;
  - con PIN 0, pide enseguida; con solo la entrada aceptada y nada más, pide a los 5 s;
  - las páginas 0x0b72 cuentan (con un personaje, crea en el espacio 2); al entrar a cazar, elige el personaje de una página 0x0b72;
  - un personaje que ya está en la cuenta cuenta como creado («ya estaba») sin mandar el pedido;
  - los textos del pedido, de la revisión a los 20 s y de la fila;
  - al entrar a cazar en una cuenta vacía sin PIN, se detiene con «sin personajes» en menos de 4 s.
- `CrearPersonajeV256Test`: el caso del nombre que ya está en la cuenta pasa a contar como creado.
- `AppRealTest.mientrasCreaElPersonajeSePuedeCancelarYCrearOtraCuenta`, con la app de verdad:
  - mientras crea, inventa otra cuenta;
  - la segunda queda creada y su personaje va después;
  - al cancelar el primero, empieza el de la segunda, y lo que llegue después del primero ya no cuenta;
  - el de la segunda «ya estaba»: queda de principal.
- `CapturasTest`: 16i (creando, con el reintento y los dos botones) y 16j (sin personaje, con «Crear otra cuenta»).

## Copiar y pegar las cuentas, ordenadas (v1.261, 16-dic-2026)

**Pedido** (Angel): «También necesito poder copiar y pegar las credenciales de las cuentas o me los permita copiar en un formato que yo
pueda ir guardando para tener organizado todo».

### Lo que pasaba

- Solo las cuentas creadas con la app tenían «Copiar datos», una por una. El usuario y la contraseña de la principal y de las
  acompañantes no se veían en ningún lado.
- No había cómo copiar todas juntas, ni cómo pegar una guardada: había que escribir el usuario y la contraseña a mano.

### Qué cambia

**1. Cada dato con un toque:**
- En **Cuentas** (⚙), al tocar una cuenta se abren su usuario, su contraseña y su personaje.
- En **«Cuentas creadas con la app»**, al abrir una salen el usuario, la contraseña, el personaje, el nombre, el teléfono y el correo.
  «Copiar datos» ahora se llama «Copiar todo».
- Cada dato se copia al tocarlo y la app avisa qué copió («Copiada la contraseña de X.»). La contraseña va marcada como sensible: el
  teléfono no la muestra en la vista previa del portapapeles.

**2. Todas juntas, en orden** (Cuentas › «Guardar tus cuentas»):
- Arriba dice cuántas y cuáles: «6 cuentas: tu principal, 2 acompañantes y 2 sin usar».
- Entran, una por usuario y en este orden:
  - la principal;
  - las acompañantes, por su número;
  - las creadas con la app, de la más vieja a la más nueva. El borrador no entra: todavía no es una cuenta;
  - las de los perfiles guardados.
  De una creada que está en uso, la fila de arriba toma su personaje y los datos del registro.
- **«Como lista»**, para las notas: una línea con cuántas y el día, y un bloque numerado por cuenta con su uso, «Usuario:»,
  «Contraseña:» y «Personaje:». Si no se sabe el personaje, dice «(el primero de la cuenta)»; si todavía no lo tiene, «(todavía sin
  crear)». Las creadas con la app llevan también el correo, el nombre, el teléfono y «Creada con la app:».
- **«Como tabla»**, para una hoja de cálculo: una fila de títulos (Usuario, Contraseña, Personaje, Uso, Correo, Nombre, Teléfono, Creada)
  y una fila por cuenta, separadas por tabulador: al pegarla, cada dato va en su columna.
  - La fecha va como 2026-12-16 (la hoja la toma como fecha).
  - Lo que la hoja cambiaría va con un apóstrofo delante: la hoja lo deja tal cual y no lo muestra. Es lo que empieza con =, +, -, @
    o ', lo que parece número, hora, fecha, porcentaje o dinero, y TRUE/FALSE. Así una contraseña como «0042» no pierde los ceros y
    el teléfono «+1 …» no se toma como fórmula.
- «Copiar todas», junto al título «Cuentas creadas con la app», copia la lista.
- Las dos van marcadas como sensibles. La tarjeta lo recuerda: «Las dos llevan las contraseñas: guárdalas en un lugar privado.»

**3. Pegar** (sin escribir):
- **«Pegar»**, dentro de «Usuario del juego» en la pantalla de inicio, lee lo copiado:
  - con una cuenta, pone el usuario, la contraseña y el personaje en los campos;
  - con varias, pregunta «En lo copiado hay 3 cuentas: ¿cuál pongo?» y las muestra en una lista;
  - sin ninguna, explica qué copiar.
- Pegar un bloque entero en «Usuario del juego» (con la pulsación larga del teclado) también reparte cada dato en su campo.
- **«Agregar cuenta»** tiene «Pegar»:
  - pone las de lo copiado que todavía no están en la app, una por toque: «Pegada la 1 de 2 de lo copiado: X. Toca «Pegar» otra vez
    para la siguiente.»;
  - si no hay ninguna nueva, lo dice.
- Qué entiende (núcleo, `ListaDeCuentas.leer`):
  - la lista y la tabla de la app;
  - el bloque de «Copiar todo»;
  - filas copiadas de una hoja, con títulos (en cualquier orden) o sin ellos (usuario, contraseña, personaje);
  - notas escritas a mano con «Usuario:», «User:», «Cuenta:», «Contraseña:», «Clave:», «Password:», «Senha:», «Personaje:»…, también
    con viñetas, números o negrita;
  - «usuario:contraseña» por línea (también con |, ; o coma).
  Una frase cualquiera no se lee como cuenta. Si un usuario aparece dos veces, vale el primero.

**4. Detrás:**
- Núcleo: `ListaDeCuentas` (la lista, la tabla, `juntar` y `leer`).
- App:
  - `CuentasEnTexto`: junta las cuentas que conoce la app y usa el portapapeles;
  - `FlujoDeCuentaNueva.filasParaCopiar`: las creadas, con dónde está cada una;
  - en la pantalla, `DatoCopiable`, `GuardarCuentas` y `ElegirCopiada`;
  - dos iconos de Lucide nuevos: `clipboard-paste` y `sheet`.
- El Registro anota cuántas se copiaron, sin las contraseñas.

### Lo que queda

- No hay «Importar todas» (agregar de una vez varias acompañantes desde lo copiado): «Agregar cuenta» las pone de a una.
- Guardar las cuentas en un archivo no está. Se copian y se pegan donde quieras: notas, una hoja de cálculo o un documento.

### Comprobar en vivo

- Cuentas › tocar la principal › tocar la contraseña. Pegarla en otra app: es la misma.
- «Guardar tus cuentas» › «Como lista» y pegar en las notas; «Como tabla» y pegar en Google Sheets: cada dato en su columna, la
  contraseña «0042» con sus ceros y el teléfono como texto.
- Copiar un bloque de la lista, ir a la pantalla de inicio y tocar «Pegar»: los campos quedan escritos. Con la lista entera, pregunta
  cuál.
- «Agregar cuenta» › «Pegar» con la lista copiada: pone una que no esté en la app; otro toque, la siguiente.

### Comprobado

- `ListaDeCuentasV261Test` (núcleo, 12 pruebas):
  - la lista y la tabla, texto por texto;
  - lo que la hoja cambiaría (13 casos) va con apóstrofo; lo demás, no;
  - la lista y la tabla vuelven iguales (también con saltos de línea de Windows);
  - el bloque de «Copiar todo», filas de una hoja con y sin títulos, «usuario:contraseña» y notas a mano;
  - una frase cualquiera o una dirección no son cuentas;
  - `juntar` deja una por usuario y completa lo que falta;
  - un dato con saltos de línea no rompe la lista ni la tabla.
- `AppRealTest.copiarYPegarLasCuentas`, con la app de verdad:
  - copiar un dato (la contraseña, sensible; el usuario, no);
  - el resumen;
  - la lista y la tabla con la principal, dos acompañantes (una creada con la app), una creada sin personaje y la de un perfil, sin
    el borrador;
  - lo copiado, de vuelta;
  - lo guardado de cada uno;
  - «Agregar cuenta» › «Pegar» dos veces y «Agregar»: queda la segunda en el primer espacio libre. Sin cuentas nuevas, lo dice.
- `CapturasTest`:
  - 14b, Cuentas con la principal abierta y «Guardar tus cuentas»;
  - 16l, la creada abierta con cada dato para copiar y «Copiar todas»;
  - 16m, «Pegar» con tres cuentas para elegir.

## La pareja de daño: Tambor Ensordecedor (v1.262, 16-dic-2026)

**Pedido** (Angel): «Es la misma que da más daño al arquero?», de la pareja de Percepción Mental (v1.254), y después «Quiero que
sean independientes, me interesa mucho más la de daño que la de exp».

### Lo que pasaba

- La pareja de la v1.254 toca Percepción Mental: da EXP (×1,5 a todo el grupo), no daño. Con ella el Cazador de DEX mata lo mismo
  que con Full Bragi + Full SP.
- El dúo que da daño es Tambor Ensordecedor 5: ATQ de arma +150 y DEF +12 a los del grupo en su área, menos a quien lo empieza. Solo
  lo sabía la pareja del Ensemble (`bardo-ensemble` y `odalisca-ensemble`), sin Poema de Bragi ni Beso de Diosa 10 y con puntos en
  Fraseo Armónico (solo suma con armas de nivel 4), Canción de Cuna y Acorde Potente: con ella el Hechicero mata al 99 252 abates
  por hora, contra 709 con Full Bragi + Full SP.
- En la v1.254 quedó pendiente «Elegir el dúo según lo que se busca (EXP o botín)». Angel prefiere dos parejas aparte, cada una
  con su dúo, y le interesa más la de daño.

### Qué cambia

**1. Dos builds nuevas** (`herramientas/builds-calculadas/salida/tambor.json` y su informe `.md`; no reemplazan a ninguna):
- «Bardo — Tambor Ensordecedor (Poema de Bragi 10 y Ataque Musical 1)» (`bardo-tambor`): Full Bragi con Tambor Ensordecedor 5 y Una
  más 1 en vez de Tablatura Perfecta 4 y 2 puntos de Asesino del Desierto. Manzanas de Idun 10 (lo pide el dúo) justo después de
  Disonancia 3: el dúo, en el nivel de clase 20 (a 5 en el 24), y Poema de Bragi 10 en el 34.
- «Bailarina — Tambor Ensordecedor (Servicio para Ti 10 y Beso de Diosa 10)» (`odalisca-tambor`): Full SP con Tambor Ensordecedor 1
  en vez de un punto de Nomeolvides. Servicio para Ti 10 primero: lo pide el dúo y es la danza que más le sirve al arquero (lo que
  lo frena es el SP del Disparo Doble). El dúo, en el nivel de clase 20; Lecciones de Baile 10 en el 27 y Beso de Diosa 10 en el 37.
- El dúo sale con el nivel del Bardo: a la Bailarina le basta el 1, y ella también recibe el ATQ +150.
- Los atributos y el equipo, los de Full Bragi y Full SP.

**2. Su parte trascendida** (`herramientas/builds-trascendidas/salida/trascendidas.json`):
- Ministril: Asesino del Desierto 10, Tablatura Perfecta 10 y Ojo de Buitre 10 (Lluvia de Flechas 7 de relleno). Mata un 2–18 % más
  que el Bardo y tiene un 22–25 % más de HP.
- Gitana: Ojo de Buitre 10 (Nomeolvides 10, Lluvia de Flechas 10 y Tambor Ensordecedor 2 de relleno: sus danzas ya estaban
  completas). Mata un 10–28 % más que la Bailarina y tiene un 23–25 % más de HP.

**3. El bot, como en la v1.254**: la app pone en el bot del Bardo el primer dúo que saben los dos artistas del grupo. Esta pareja solo
sabe Tambor Ensordecedor y la de la v1.254 toca Percepción Mental: cada una toca el suyo. El Bardo de una pareja con la Bailarina de
la otra no tocan ninguno (no saben el mismo). El papel del Bardo dice «…; toca Tambor Ensordecedor 5 con» y el nombre de la
Bailarina, y el dúo va primero en su rotación. No cambia código de la app.

**4. El informe de Percepción Mental** (`percepcion-mental.md`): los Cazadores de halcón y de trampas, medidos con Mejorar
Concentración 10 como el de DEX (en la v1.254 iban sin ella).

### Cuánto cambia

Abates por hora en el mapa (2,4 s de búsqueda por abate; motor de combate del juego) del Cazador de DEX con Disparo Doble 10
(`cacador-dex`):

| nivel | objetivo | solo | Full Bragi + Full SP | pareja de EXP (EXP ×1,5) | Ensemble | pareja de daño |
|---|---|---|---|---|---|---|
| 55 | Senhora Orc | 762 | 841 | 798 | 912 | **948** |
| 70 | Grand Orc | 396 | 529 | 529 | 633 | **645** |
| 85 | Kavach Icarus | 587 | 708 | 708 | 840 | **840** |
| 99 | Zakudam | 258 | 346 | 346 | 452 | **454** |

- Con la pareja de daño, el arquero mata un 24–76 % más que solo y un 19–31 % más que con la de EXP (y saca ese tanto más de
  botín), pero gana un 12–21 % menos de EXP por hora.
- Del 70 al 99, sin Servicio para Ti mataría un 14–24 % menos y sin el Tambor un 16–24 % menos.
- Contra la pareja del Ensemble: el arquero, de +0 % a +4 %; el Hechicero, +41 % al 85 y casi el triple al 99 (709 contra 252: Poema
  de Bragi); los demás, de −1 % a +9 %.
- Cazando solos: el Bardo, como el de Percepción Mental (836, 1.622 y 398 abates por hora al 62, al 85 y al 99); la Bailarina, un 4 %
  más al 62 (766 contra 736: Lecciones de Baile 5 en vez de 3) y lo mismo al 85 y al 99 (1.706 y 378).

### Lo que queda

- No está medido en el juego: el dúo y sus números salen del motor del juego.
- La pareja tiene que estar a 14 celdas o menos: la app no la acerca (el bot del grupo la lleva con el líder).
- Con la pareja de daño el grupo no tiene Percepción Mental: para la EXP, la pareja de la v1.254.

### Comprobar en vivo

- Con el Bardo (`bardo-tambor`) y la Bailarina (`odalisca-tambor`) en el grupo, en BOT del Bardo: «… toca Tambor Ensordecedor 5 con
  …» y Tambor Ensordecedor primero en «Habilidades que el Bot usa». A la Bailarina, la app no le pone el dúo.
- El estado de Tambor Ensordecedor en los del grupo (no en el Bardo) y el ATQ +150 del arquero.
- Sin la Bailarina en el grupo, Tambor Ensordecedor sale de la rotación del Bardo.

### Comprobado

- `TamborEnsordecedorV262Test` (7 pruebas):
  - las dos builds: el dúo a 5 y a 1, lo que cambia contra Full Bragi y Full SP, el dúo en el nivel de clase 20 (a 5 en el 24) y su
    parte trascendida (Ministril y Gitana, con sus 117 puntos y sin Percepción Mental);
  - en grupo, los dos apoyan y atacan;
  - el dúo del grupo con el nivel del Bardo: ATQ de arma +150 y DEF +12 al Cazador y a la Bailarina, nada al Bardo; con el Bardo de
    Percepción Mental y la Bailarina de Tambor, ninguno;
  - quién lo toca: el Bardo (también de Ministril con la Gitana, y con la Bailarina del Ensemble); con las parejas cruzadas, nadie;
  - el reparto de papeles y la config: el Bardo toca Tambor Ensordecedor 5 y lo tiene primero en su lista general.
- `BuildTest`, `BuildsClasesTest` y `BuildsTrascendidasV239Test`, con las dos builds nuevas (56 builds; 7 de Bardo y 7 de Bailarina).
- El núcleo: 206 archivos de prueba, 1.199 pruebas, todas bien. La app, en «Pruebas».

## Sin las builds del Ensemble: la de Tambor Ensordecedor en su lugar (v1.263, 16-dic-2026)

**Pedido** (Angel): «Me revolviste todo, que builds son entonces para el duo?» y «Entonces porque hay otra builds que dicen duo?»; a
«¿Quito de la app las dos builds del Ensemble (Bardo y Bailarina) y paso a la de Tambor Ensordecedor a quien las siga?», «Si..».

### Lo que pasaba

- Había tres parejas de Bardo y Bailarina con dúo: la de daño (Tambor Ensordecedor, v1.262), la de EXP (Percepción Mental, v1.254) y
  la del Ensemble, la única con «dúos» en el nombre.
- La del Ensemble tocaba el mismo Tambor Ensordecedor 5 que la de daño, pero sin Poema de Bragi ni Beso de Diosa 10 y con puntos en
  Fraseo Armónico (solo suma con armas de nivel 4), Canción de Cuna y Acorde Potente. Al arquero le daba lo mismo o hasta un 4 %
  menos, y al 99 el Hechicero mataba 252 abates por hora contra 709 con la de daño. Ya no tenía ninguna ventaja y confundía.

### Qué cambia

**1. Se quitan `bardo-ensemble` y `odalisca-ensemble`**: del catálogo de la app (`BuildsClases`) y de las calculadas
(`bardo-bailarina.json` y `odalisca.json`). Quedan 54 builds: 6 de Bardo y 6 de Bailarina. En «Elegir build» ya no salen.

**2. Quien las seguía pasa a las de Tambor Ensordecedor** (`SeguirBuild.QUITADAS` e `idVigente`; `Preferencias.buildGuardada`):
- `bardo-ensemble` → «Bardo — Tambor Ensordecedor (Poema de Bragi 10 y Ataque Musical 1)»;
- `odalisca-ensemble` → «Bailarina — Tambor Ensordecedor (Servicio para Ti 10 y Beso de Diosa 10)»;
- elegida igual que antes: si la elegiste tú, sigue «Elegida por ti»; si la eligió la app, «Elegida por la app»;
- al entrar, el registro lo dice una vez: «Build: «Bardo — Ensemble (dúos)» ya no está en la app; … sigue «Bardo — Tambor
  Ensordecedor (…)», la que la reemplaza. Lo que ya aprendió no se reinicia.» Si eliges otra antes de entrar, no se anota;
- los primeros pasos son iguales (Manzanas de Idun 10 o Servicio para Ti 10 y el dúo). Lo que ya aprendió después (Fraseo Armónico,
  Canción de Cuna, Acorde Potente, Tablatura Perfecta) no se reinicia.

**3. El papel**: el Bardo y la Bailarina que venían del Ensemble apoyan y atacan, como la pareja de daño. Antes eran solo apoyo (el
Bardo ya atacaba con el dúo desde la v1.254); ahora la Bailarina también caza con la Flecha Honda.

**4. Los textos**: las builds de Tambor Ensordecedor dicen que reemplazan a las del Ensemble y ya no las ofrecen como pareja. Los
informes (`bardo-bailarina.md`, `odalisca.md`, `tambor.md`) y `GUIA_SACERDOTE_BARDO_ODALISCA.md` dicen que se quitaron.

### Lo que queda

- Quedan dos parejas con dúo, una de cada: la de daño (Tambor Ensordecedor) y la de EXP (Percepción Mental).
- La app no reinicia habilidades: si el Bardo o la Bailarina ya aprendieron lo del Ensemble, para seguir la de Tambor Ensordecedor
  desde el principio hay que reiniciarlas en el Hipnotizador (gratis hasta el 10/01/2027).

### Comprobar en vivo

- Un personaje que seguía el Ensemble: en Personaje › Build, «Bardo — Tambor Ensordecedor …» (o «Bailarina — …»); en el registro,
  al entrar, «Build: «… — Ensemble (dúos)» ya no está en la app; …».
- En «Elegir build» ya no salen las del Ensemble.

### Comprobado

- `EnsembleQuitadoV263Test` (núcleo, 4 pruebas): las del Ensemble ya no están (tampoco en el catálogo base) y su id pasa al de Tambor
  Ensordecedor; quedan cuatro builds con dúo (las dos parejas); ningún texto apunta a una build quitada y las de Tambor dicen que las
  reemplazan; el papel de quien venía del Ensemble.
- `BuildQuitadaV263Test` (app, 4 pruebas, con Robolectric): la del Ensemble que elegiste tú pasa a la de Tambor y sigue siendo tuya,
  con el aviso una vez; la que eligió la app sigue siendo de la app; la de versiones viejas (una para toda la app) también; las demás
  no cambian; si eliges otra antes de entrar, no se anota.
- `BuildsClasesTest`, `BuildTest`, `PercepcionMentalV254Test` y `TamborEnsordecedorV262Test`, sin las del Ensemble (54 builds; 6 de
  Bardo y 6 de Bailarina; el dúo después de su requisito, en las de Tambor Ensordecedor).
- El núcleo: 207 archivos de prueba, 1.203 pruebas, todas bien. La app, en «Pruebas».

## Las misiones de los acompañantes con todo el grupo y los objetos de EXP donde más EXP dan (v1.264, 17-dic-2026)

**Pedido** (Angel): «Necesito que te asegures que al hacer las misiones etc también se hagan las misiones de los compañeros, que se
ayuden entre si para que no las hagan solos. También si tienen ítems o artefactos que dan bonificación de exp etc que se usen en el
mapa que más les da exp».

### Lo que pasaba

- El piloto de misiones solo llevaba lo de la principal. De los acompañantes, solo sus cursos del Eden y sus pruebas de clase se
  cazaban con el grupo. Su Historia no avanzaba nunca: nadie aceptaba ni entregaba sus pasos ni abría sus escenas. Sus misiones había
  que hacerlas a mano, cada uno por su cuenta.
- La app no usaba los manuales de experiencia ni los demás objetos de EXP. Quedaban en la mochila hasta que los usaras tú, y usados en
  cualquier mapa el bono corría donde rendía menos.
- Faltaba el motor del contenido 276 (la 1.1.18 del juego, 16-dic).

### Qué cambia

**1. Cada acompañante con su piloto de misiones** (`MisionesDelGrupo`, `Acompanante.piloto`, `ServicioCaza.misionesAcompanante`):
- Hace lo mismo que la principal:
  - su Historia, mientras ella hace la suya;
  - de lo que elegiste para ella, lo que él también tiene para hacer (lo que puede aceptar o ya aceptó; no lo bloqueado);
  - no lo que la app pone sola en la cola de ella (sus cursos del Eden, su prueba de clase): cada uno tiene lo suyo.
- Lo que no es cazar lo hace él, una cosa a la vez:
  - aceptar y entregar, y los pasos de su Historia;
  - abrir y cerrar sus escenas (a la tercera se dan por vistas) y elegir en ellas la primera opción;
  - pasar sus misiones a «Aventura completa» si estaban en «Só itens»;
  - elegir el arma del premio del tipo de su build (si ninguna lo es, te avisa);
  - comprar lo que piden sus misiones, con su zeny (el mandado de tienda de siempre).
- Lo que hay que cazar lo caza el grupo:
  - entra en la cola del piloto de la principal como una misión suya («Historia: Limpe o campo (de Ana)»; en la cola,
    «grupo:ranura:historia» o «grupo:ranura:misión»), con el mapa que su piloto eligió para el de menor nivel del grupo;
  - el piloto de la principal lleva al grupo a ese mapa, y lo que matan en el mismo mapa cuenta para todos (wiki «Jogar em grupo»);
  - nadie caza lo suyo solo.
- En la cola, cada una va detrás de la misma de la principal: su Historia detrás de la de ella, la misma misión detrás de la de ella.
  Así lo que cazan juntos cuenta para los dos. Lo que solo tiene él va al final.
- La Historia va por turnos, un paso cada uno:
  - cuando la principal entrega un paso de su Historia (también si es una misión de la lista), la de ella pasa detrás de las de
    ellos y el grupo caza el paso de cada acompañante;
  - cuando él cambia de paso, el suyo vuelve detrás del de ella;
  - antes de esto, la de la principal, que siempre tiene un paso más, no les dejaba turno.
- Lo que ya aceptó sigue hasta entregarlo, aunque la principal termine antes la misma misión: el grupo la sigue cazando para él. Lo que
  no aceptó sale de su piloto cuando ella lo deja. Si ella llega al fin de las Crónicas, la Historia de él sigue.
- Con las mismas condiciones que su prueba de clase con el grupo:
  - el grupo de la app cazando, el piloto de la principal sin pausa y la principal presente y fuera de su Plaza;
  - y él con el grupo.
  Si falta algo, su piloto espera y lo suyo sale enseguida de la cola de la principal. «Detener» en el piloto vacía también el de cada
  acompañante.
- En la principal no piden vaga (como sus cursos del Eden): las acepta él.

**2. En la pantalla**:
- En Misiones de cada acompañante:
  - su Historia, como la de la principal;
  - lo que lleva su piloto, con «En su piloto de misiones» y lo que hace ahora («Acepta «…».», «Historia: abre la escena.»…);
  - lo que caza el grupo, como siempre: «La está haciendo el piloto» o «En la cola del piloto».
- En su tarjeta, «SU PILOTO DE MISIONES» con lo que hace. Arriba, «EL GRUPO CAZA LA HISTORIA DE …» o «EL GRUPO CAZA LA MISIÓN DE …»
  (antes solo el curso o la prueba). En «Ahora», el paso de su Historia como Historia.
- En su línea de estado, « · su Historia» o « · una misión suya».

**3. Los objetos de EXP donde más EXP dan** (`BonoDeExp`, `Sesion.ticBonoDeExp`):
- Cuáles:
  - el Manual de experiencia (+50 % de EXP de base, 6 h) y el de clase (+50 % de EXP de clase, 6 h);
  - la Bonificación de EXP (1 hora): el mismo bono de los dos manuales, que no se suma sino que lo alarga;
  - las comidas de Halloween (Pay de Calabaza, Pastel de Calabaza, Dulce de calabaza y Galleta de Murciélago): +20 % de EXP de base,
    30 min;
  - la Bonificación de Daño (1 hora): +5 % de daño a los monstruos, o sea más derrotas y más EXP;
  - los paquetes que traen los dos manuales (de entrenamiento, de subida de nivel y completo de farmeo): se abren solo cuando toca un
    manual y no hay ninguno suelto.
- Dónde:
  - adentro de la Plaza de EXP, primero la Bonificación de 1 hora (dura lo que la visita);
  - cazando en el mapa que más EXP da, primero el manual de 6 h;
  - en otro mapa no usa nada.
- Cuándo:
  - con el bot cazando, sin pausa, vivo, sin viajar y fuera de otros mandados;
  - uno cada vez, con 3 s entre uno y otro (como la Cocina y la Goma);
  - nunca uno de un efecto que ya tiene puesto;
  - la EXP de base no se pide en el nivel tope («EXP base siguiente» en 0), ni la de clase en el nivel de clase máximo (esperando el
    cambio de clase): ahí el bono no sumaría nada.
- Si a los 15 s de usarlo no aparece su bono, ese objeto se deja 30 min; la segunda vez seguida, 6 h (p. ej. una comida fuera de su
  evento).
- Los bonos que se suman con estos no frenan nada: el evento de EXP del servidor, el de votos, el de Twitch y el del Cofre de la ciudad.
  Lo de la tienda de votos no se usa.

**4. El mapa que más EXP da** (`Autopiloto`, `BonoDeExp.valorDelMapa`):
- El autopiloto elige el mapa por la EXP si alguien del grupo tiene un bono de EXP puesto que todavía suma, o un objeto de EXP para
  usar. Cuenta la principal y los acompañantes que cazan con el grupo.
  - Cuenta la EXP de todos, con la Jornada; el zeny solo desempata (1 %).
  - Sin eso, como siempre: el zeny más la décima parte de la EXP.
- La línea del mapa lo dice: «… · por la EXP (bonos de EXP de Ana, Luis)».
- Ahí cada uno usa sus objetos. Cuenta el mapa que el autopiloto eligió por la EXP en su última vuelta, de hace 10 min o menos, y no
  uno que solo está probando. Con el autopiloto apagado no hay mapa: solo la Plaza de EXP. El apoyo atrasado que caza aparte para
  subir los usa en su mapa para subir.
- Si el piloto de misiones, el pase o el farmeo de cartas eligen el mapa, el grupo caza donde ellos digan, y ahí no se usan (salvo que
  sea el mismo mapa).

**5. El motor del contenido 276** (la 1.1.18 del juego), con las tres herramientas de siempre:
- Los MVP de los mapas de caza tienen 1 millón de vida como mínimo, y los que ya pasaban, un 20 % más. Osiris pasa de 623.100 a
  1.000.000; Baphomet, de 1.002.000 a 1.202.400; Ifrit, de 11.550.000 a 13.860.000.
- El Heirozoist, nuevo, vive en Skellington (Niflheim) (`nif_fild01`).
- El Peixe Podre (624, nuevo en los datos; el juego todavía no le da nombre en español) cae del Megalodon y de la Wild Rose, y la Lupa
  (611), del Mimic y del Alarm. Con eso cambian el zeny de 15 mapas y «Dónde cae».
- Las balas de elemento (Bala de Fuego, Relámpago, de hielo, Venenosa y cegadora) ya no dependen del arma en el motor.
- La traducción del juego, al día; los casos de `CatalogoOficialV242Test`, armados de nuevo.

### Lo que queda

- Un acompañante hace lo que hace la principal (su Historia y lo que elegiste para ella que él también tiene). Una misión que tiene solo
  él todavía no se puede poner en su piloto desde la pantalla.
- Lo que pide hablar con un NPC, como en la principal: te avisa.
- Con el autopiloto apagado, los objetos de EXP solo se usan en la Plaza de EXP. La app no los compra.
- La Torre sin Fin vuelve a ir por semana desde la 1.1.18, con 2 entradas gratis. La app sigue lo que dice la ventana: si la da por día,
  sube cada día mientras quede una gratis; si la da por semana, sube una vez por semana y la segunda gratis queda para ti. Falta ver en
  vivo qué manda el servidor.
- Los MVP vuelven en hasta 4 h (Lord of the Dead y Memory of Thanatos, en 6 h): la app no caza MVP.

### Comprobar en vivo

- Con la Historia en el piloto de la principal, en los eventos:
  - «[Ana] Piloto de misiones: sigo mi Historia con el grupo, como la principal.»;
  - «Piloto: el grupo caza «Historia: … (de Ana)» cuando le toque.»;
  - al entregar ella un paso, «Historia: ahora el grupo caza el paso de la Historia de tus acompañantes; después sigue el tuyo.».
- En Misiones de Ana, su Historia con «En su piloto de misiones» o «La está haciendo el piloto».
- Con un Manual de experiencia en la mochila:
  - la línea del mapa termina en «… · por la EXP (bonos de EXP de …)»;
  - al llegar, «Manual de experiencia: lo uso en <mapa>, el que más EXP da (+50 % de EXP de base por 6 h; …)» y «Manual de
    experiencia: bono puesto (…)».
- En la Plaza de EXP, «Bonificación de EXP (1 hora): lo uso en la Plaza de EXP (…)».

### Comprobado

- `MisionesDelGrupoV264Test` (núcleo, 9 pruebas):
  - el paso de cazar de su Historia es una misión de la principal que caza el grupo; uno que es una misión de la lista también va como
    su Historia;
  - lo que pide juntar no lo compra la principal ni cuenta su mochila;
  - su piloto hace a la vez lo que no es cazar;
  - al terminar su paso, la misión del grupo sale enseguida de la cola de la principal;
  - su cola sigue a la de la principal: lo aceptado sigue, y su Historia sigue si ella terminó las Crónicas;
  - no piden vaga; cada una va detrás de la misma de la principal; la Historia, por turnos.
- `BonoDeExpV264Test` (núcleo, 13 pruebas):
  - solo donde más EXP da y sin el bono puesto;
  - en la plaza primero la de 1 hora, en el mapa el manual;
  - el de clase solo si la clase todavía sube; la comida y el de daño después de los manuales; el paquete, solo sin manual suelto;
  - espera su bono y no gasta otro si no lo ve; la segunda vez, 6 h; si no se pudo mandar, no cuenta;
  - con un bono de EXP el mapa se elige por la EXP; la EXP sirve mientras no está en el tope.
- `Motor276V264Test` (núcleo, 3 pruebas): la vida de los MVP, el Heirozoist en Niflheim y los drops nuevos. `BalanceV206Test`, con
  el contenido 276. `CatalogoOficialV242Test`, con los casos nuevos.
- El núcleo: 210 archivos de prueba, 1.228 pruebas, todas bien. La app, en «Pruebas».

## Todos los personajes de un vistazo: el diseño «Tablero» (v1.265, 17-dic-2026)

**Pedido** (Angel): «Necesito que a tu criterio me propongas 1 diseño completamente nuevo de la app que sea sencillo o sea lo ideal
para poder visualizar rápidamente todo y sin problemas de todos los personajes, analiza bien la app y lo que e pedido en otras
conversaciones para que identifíques los problemas que e tenido». Con el diseño a la vista: «Solo quiero que revises a detalle con lupa
por si se te escapa algo o si encuentras algo mejor, de lo contrario entonces aplica esto».

### Lo que pasaba

- Lo de cada personaje estaba repartido en cinco pestañas y una hoja:
  - Grupo, con una tarjeta por personaje y una sola misión de cada uno;
  - la ficha (Personaje), con sus partes en pestañas;
  - Bot, con el autopiloto, los interruptores, lo que espera tu OK y el bot del juego de los 4;
  - Registro, sin decir de quién era cada línea ni dejar ver las de uno solo;
  - las cuentas, los perfiles y «Más ajustes», en una hoja aparte (el engranaje).
- Para saber quién se quedó atrás había que entrar a cada ficha. Angel: «ya me sacan 20 niveles o más».
- Lo que pedía tu atención salía en sitios distintos: el aviso de uno en su ficha, lo que quiere el autopiloto en Bot y las misiones
  listas en Misiones.
- No se veía lo de hoy de cada uno: cuánto cazó, la EXP, los monstruos y las muertes.
- La mochila decía «guardar» sin decir por qué.
- En Mapas, el riesgo calculado y lo medido se mezclaban.
- Había textos de 10 y 11 sp, y botones y filas de menos de 40 dp. Todo lo importante iba en oro, y así nada resaltaba.

### Qué cambia

**1. Cuatro pestañas: Grupo · Mapas · Actividad · Ajustes.** La ficha de cada uno se abre desde Grupo, desde un aviso o desde Ajustes
(`Pestana`, `EstadoNav.verPersonaje`). En la barra de abajo, Grupo lleva el número de lo que pide tu atención.

**2. Grupo, la de inicio** (`PantallaGrupo`). Arriba, el nombre del grupo (el perfil en uso) y «Pausar». Debajo:
- **Necesita tu atención**: dos a la vista y «Ver N más». Cada cosa viene con su botón:
  - el aviso de uno («Comprar balas», «Elegir build», «Volver al automático», «Ver actividad»);
  - lo que el autopiloto quiere hacer, con «Hazlo» y «Ahora no»;
  - las misiones listas de todos, con «Entregar las N»;
  - quien va 10 niveles o más detrás del más alto del grupo (`NIVELES_ATRAS`). Si son varios, van en una sola fila, con el nivel de
    cada uno.

  Sin nada, «Todo en orden». Lo de los niveles, una vez mirado, no vuelve hasta que cambien.
- **El tablero**: una fila por personaje, con 5 lentes (`Lente`):
  - Estado: qué hace, HP y SP, EXP/h;
  - Misiones: todas las de cada uno con lo que llevan, y su pase;
  - Daño: monstruos por hora, muertes y daño o cura por segundo;
  - Niveles: cuánto lleva del nivel, cuándo sube, lo de hoy y cuántos niveles va atrás;
  - Equipo: el refino del arma, las mejoras, lo vacío y el peso.

  Tocar una fila abre la ficha.
- **Ahora**: lo que caza el grupo y para qué (la misión del piloto con sus objetivos), con la EXP/h del grupo, el daño por segundo y
  el botín de hoy.
- **Lo último**: las 3 últimas líneas, cada una con de quién es.

**3. La ficha** (`PantallaPersonaje`):
- Arriba van «‹ Grupo» y un selector con los demás personajes, cada uno con su punto de estado.
- La cabecera muestra el nombre, la clase, si es la principal o qué acompañante es, y la EXP/h.
- Debajo, la franja de qué hace. Después, el nivel y la clase con su barra. El nivel sale en ámbar si va atrás, con «N atrás · sube
  en …».
- HP y SP llevan su barra. Debajo, la poción y cuánto dura.
- **Haciendo ahora** muestra:
  - la misión del piloto con sus objetivos y el premio, o a quién ayuda en grupo;
  - si está parado, por qué;
  - el mapa con su riesgo, la munición que falta, el peso, el zeny y el botín de hoy;
  - lo de hoy en cuatro cifras: cazando, EXP, monstruos y muertes.
- **Las partes, plegables** (`Plegable`; Misiones y Equipo, abiertas de entrada): Misiones, Equipo (en cuadrícula), Pase de Batalla,
  Build, Habilidades, Mochila, Daño y Bot del juego.
  - Cada una dice en su línea lo principal, aunque esté cerrada.
  - En la mochila, lo que guarda dice por qué («Lo guarda: lo pide el refino de su arma»).
  - El bot del juego de cada uno se edita aquí (antes, Bot › Bot del juego).
  - Al abrir la ficha desde un aviso o desde Ajustes, se abre la parte que toca y la pantalla baja hasta ella.
- Abajo: «Jugar a mano» y «Copiar informe».

**4. Mapas** (`PantallaMapas`), con lo mismo de antes:
- «Ahora» lleva «Medido aquí»: las muertes de verdad donde cazan ahora. El riesgo de los demás mapas es calculado.
- La lista va en una sola tarjeta. Cada mapa se abre sin que se abra otro.
- Si no es para el grupo, hay un selector de personaje.

**5. Actividad, antes Registro** (`PantallaActividad`):
- **Hoy, desde las 00:00**: la EXP, los monstruos, el botín y las muertes de todos, y cuánto cazó cada uno.
- Dos filtros: de quién (solo con más de uno) y de qué tipo (avisos, misiones, niveles, botín y tienda, mapas y bot).
- Cada línea dice de quién es. Una con el nombre de uno («[Bruma] …», «Compra [Bruma]: …») va a ese personaje (`quienDeLinea`); una
  sin nombre, a la principal.
- «Copiar informe» lleva cómo está cada uno, el diagnóstico y el registro. Es el mismo botón que está en Ajustes y en la ficha.

**6. Ajustes** (`PantallaAjustes`), lo que antes estaba en Bot y en la hoja de Cuentas, en este orden:
- **Autopiloto**: el modo, dónde cazan y qué hará, y cuántos cambios esperan tu OK en Grupo.
- **Lo que hace solo**: los interruptores, cada uno con sus opciones, su ayuda y lo último que hizo.
- **Bot del juego**: los 4, cada uno con su modo, sus habilidades y su poción. Tocar a uno abre su ficha en el bot.
- **Cuentas** (y «Guardar tus cuentas») y **Perfiles de equipo**.
- **Cupón** y **Más ajustes** (los paneles de siempre).
- **App**: las actualizaciones y el informe para el chat. Al final, «Desconectar».

La hoja de cuentas de la pantalla de conectar sigue igual, hecha con las mismas piezas.

**7. El tema nuevo** (`Tema.kt`, `Hud.kt`):
- El fondo es azul noche (#0E1016) y el acento es lila (#A493FF). El oro queda solo para el zeny, el refino y los premios.
- La letra es Inter para los textos y Space Grotesk para las cifras (en lugar de Nunito y Fredoka). Las licencias OFL van en
  `assets/licencias`.
- Los textos son de 12 sp o más, y los botones y las filas tocables, de 40 a 44 dp o más.

**8. Lo que la app manda a la pantalla**:
- Lo de hoy de cada uno (`HoyVista`, del progreso del día).
- El motivo de lo que guarda la mochila (`Registro.motivoParaGuardar`; `sePuedeVender` sigue igual, encima de ella).
- De quién es cada línea del registro (`LineaVista.quien`).
- Los textos que nombraban las pestañas de antes ahora dicen «Ajustes › …», «arriba en Grupo» y «Ver actividad».

### Lo que queda

- La lente elegida y las partes abiertas de la ficha no se guardan al cerrar la app: vuelven a Estado, Misiones y Equipo.
- En Actividad, una línea sin nombre se cuenta de la principal, aunque hable de todo el grupo («Viajo a …» la escribe ella).
- El diseño de referencia es el lienzo «Tablero» (5 pantallas), que se hizo antes de aplicarlo.

### Comprobar en vivo

- Al abrir, Grupo con «Necesita tu atención» y el número en la barra de abajo. «Entregar las N» entrega las listas de todos.
- Las 5 lentes del tablero, sin que se corte ninguna; tocar a uno abre su ficha y «‹ Grupo» vuelve.
- En Ajustes › Bot del juego, tocar a uno abre su ficha con el bot abierto y la pantalla baja hasta él.
- En Actividad, elegir a uno cambia «Hoy» y deja solo sus líneas.
- En la mochila de la ficha, cada cosa guardada con su motivo.

### Comprobado

- `CapturasTest` (53 capturas con los datos de ejemplo):
  - Grupo con cada lente y con todo lo que pide tu atención;
  - la ficha entera y cada parte, el detalle del refino y el de la mejor opción;
  - Mapas, Ajustes entera y Actividad (de todos, de uno y solo avisos);
  - la pausa, las cuentas, conectar y crear cuenta.
- `AppRealTest` (con la app de verdad): cada lente, la ficha con todas sus partes abiertas, Mapas, Actividad, Ajustes, el bot del juego
  en la ficha y lo que espera tu OK en Grupo.
- La app: 6 archivos de prueba, 87 pruebas, todas bien. El núcleo: 210 archivos de prueba, 1.228 pruebas, todas bien.

## La EXP del grupo, la misma para todos (v1.266, 17-dic-2026)

**Pregunta** (Angel), con una captura de Grupo y el diagnóstico: «Porque no están ganando la misma exp?». En la captura, Kasiion
(Cazador 54) salía con 115 k EXP/h, Zorroion (Bailarina 54) con 379 k, y Fenion (Bardo 54) y Kaeveel (Acólito 51) con «sin EXP».

### Lo que pasaba

- **En el juego sí ganaban lo mismo.** El juego confirmaba «EXP en partes iguales», con 3 de 4 en el reparto y el bono de +40 %:
  Kasiion, Zorroion y Kaeveel, juntos en la Mazmorra de Moscovia (F3). Fenion estaba aparte, en la Plaza de EXP. En la ventana del grupo
  el juego lo dice así: «Todos no grupo recebem a mesma parte da XP», y la guía del grupo, «seja qual for o nível de cada um».
- **La cifra de la app no era lo que ganaban.** La captura era de 4 min después de conectar. Con menos de 10 min cazando, la EXP/h de cada
  uno no era lo ganado sino lo que calcula el motor para ese personaje *cazando solo*, con su propio daño: 115 k para Kasiion, 379 k para
  Zorroion. «EXP del grupo/h» sumaba esas dos cifras (494 k).
- **Dos «sin EXP» que sí ganaban.** Kaeveel solo apoya, y el cálculo de caza no dice cuánto gana quien no pega. Fenion estaba en la Plaza
  de EXP, que no tiene datos de caza.
- **El cálculo del grupo tampoco daba lo mismo a todos.** Es el que usa el autopiloto para elegir el mapa. Con la EXP repartida, le
  contaba a cada uno su propio nivel contra el de los monstruos (la tabla de la diferencia de nivel del servidor), así que el de menos
  nivel salía con otra cifra.
- **Mapas › Ahora sumaba también lo de otros mapas.** Su EXP/h era la de todos los que cazaban, estuvieran donde estuvieran: a los
  10 min, la EXP de Fenion en la Plaza se habría sumado a la de la Mazmorra.

### Qué cambia

**1. El cálculo del grupo** (`CazaEnGrupo.rendimiento`). Con la EXP repartida, todos reciben la misma parte:
- la EXP de cada monstruo es la de quien lo mata (la de cada atacante, por su parte del daño);
- se divide entre los que reparten y lleva el bono del grupo, también para el que solo apoya.

Sin repartir, sigue como antes: cada uno según su daño, y el que solo apoya no gana nada.

**2. El autopiloto guarda lo de cada uno** (`Autopiloto.grupoAqui`). Cada vez que elige el mapa guarda el cálculo del grupo en el mapa
donde cazan, con cualquier riesgo. `Autopiloto.expEnGrupo(nombre, mapa)` da la parte de uno si está en ese mapa y el cálculo tiene
menos de 15 min.

**3. La EXP/h de cada uno** (`Personaje.expHora`) sale, en este orden:
- lo ganado de verdad, con 10 min o más cazando;
- si no, cazando con el grupo, su parte;
- si no, lo calculado cazando solo.

La EXP de clase y «sube en …» siguen a esa misma cifra. La usan el tablero, la ficha, «EXP del grupo/h», «De un vistazo» y Mapas ›
Ahora. Mapas › Ahora suma solo a los que cazan en ese mapa (quien está en otro, como la Plaza de EXP o la tienda, no suma la suya), y
también la parte del que solo apoya.

**4. En la pantalla:**
- La EXP calculada lleva «≈» en el tablero, la ficha y «EXP del grupo/h», y «(calculada)» en «De un vistazo». El pie de la lente
  Estado explica la «≈».
- Quien todavía no tiene cifra pero caza hace menos de 10 min dice «midiendo», no «sin EXP». «Sin EXP» queda para quien de verdad
  no gana.

**5. El diagnóstico** («Copiar informe») suma una línea: «EXP del grupo calculada (mapa): cada uno …/h · repartida: la misma parte
para todos».

### Lo que queda

- El cálculo del grupo se rehace cuando el autopiloto vuelve a elegir el mapa (cada pocos minutos, o antes si algo cambia). Si uno se va un
  rato (a la Plaza o a la tienda), los demás siguen con la parte de antes hasta esa vuelta.
- Desde los 10 min, la cifra es lo ganado de verdad desde que conectó, con la tienda, los viajes y la Plaza. Entre los que cazan juntos
  puede variar un poco si uno entró más tarde, murió o se fue un rato.
- Con el autopiloto apagado y la progresión de equipo apagada, el autopiloto no calcula solo: hasta los 10 min queda lo calculado
  cazando solo, como antes.
- La etapa de EXP de cada nivel («Os estágios de EXP») no cambia la parte: el cálculo da lo mismo a todos, como dice el juego. Solo
  importaría con niveles en dos etapas distintas (por ejemplo 49 y 50); en este grupo, del 51 al 54, todos están en la misma.

### Comprobar en vivo

- Al conectar, los que cazan juntos con la EXP repartida muestran la misma cifra con «≈», también el que solo apoya. Quien está en la
  Plaza de EXP dice «midiendo».
- A los 10 min la cifra pierde la «≈» (es lo ganado) y queda parecida entre los que cazan juntos.
- En Mapas, la EXP/h de «Ahora» no cuenta a quien está en la Plaza de EXP.
- En «Copiar informe», la línea «EXP del grupo calculada».

### Comprobado

- `RepartoIgualV266Test` (núcleo):
  - con la tabla de nivel del servidor, el Sacerdote de 51 cazando solo gana más por monstruo que el Cazador de 54;
  - en el grupo, los tres reciben la misma parte;
  - sin repartir, el que solo apoya no gana.

  Con el cálculo de antes, la primera prueba falla.
- `CapturasTest` · `00g-grupo-exp-calculada`: tres cazando juntos con «≈165 k», otro personaje en la Plaza con «midiendo», y
  «≈495 k» en «EXP del grupo/h».
- `AppRealTest.ahoraSumaLaExpDeLosQueEstanEnElMapa`: la principal y un acompañante en el mapa, otro en la Plaza de EXP, una hora
  conectados. «Ahora» da 699 k, lo de los dos que están ahí; sin el cambio daba 5,69 M.
- La app: 6 archivos de prueba, 89 pruebas, todas bien. El núcleo: 211 archivos de prueba, 1.230 pruebas, todas bien.

## La seguridad de la app y de tus cuentas (v1.267, 17-dic-2026)

**Pedido** (Angel): «Ahora hay que trabajar al 100% en la seguridad y detección de la app».

Esta versión cuida la seguridad de la app y de las cuentas, y hace que la app detecte lo que las amenaza: que otro entre con una cuenta,
que su contraseña ya no sirva, que el juego la bloquee. No hace nada para que el juego no detecte la app: no se hace pasar por el
cliente oficial, no imita a una persona, no esconde las cuentas ni salta verificaciones. Ante el juego se presenta igual que antes.

### Lo que se encontró

Se revisaron el código, la compilación y los workflows:

1. **Contraseñas que se podían adivinar.** Las de las cuentas nuevas (v1.259) salían del mismo azar que el nombre del personaje, sembrado
   con la hora del teléfono (`Random(System.nanoTime())`, que no es criptográfico). Con el nombre, que cualquiera ve en el juego, y la hora
   aproximada se podía reconstruir la contraseña. Lo mismo pasaba con la contraseña del grupo privado que crea la app.
2. **El APK de Releases era una compilación de prueba** (`assembleDebug`, depurable). Con un cable y la depuración USB, quien tuviera el
   teléfono en la mano podía leer los datos de la app (`run-as`), engancharse al proceso o inspeccionar las páginas del juego dentro de
   la app.
3. **La dirección del puente no se revisaba.** Sale de la página del juego (`socketProxy` en Config.local.js) y por ahí viaja la
   contraseña (`CA_LOGIN`). Si la página trajera otra (`ws://` sin cifrar, u otro dominio), la contraseña iba allí.
4. **Al pasar a un teléfono nuevo, las cuentas quedaban sin cifrar.** Desde Android 12, `allowBackup="false"` no frena ese paso. Las
   cuentas cifradas llegaban sin su llave (el almacén de llaves no viaja), no se podían leer, y la app las guardaba sin cifrar desde
   ahí sin decirlo.
5. **Las contraseñas a la vista salían en capturas.** Pasaba con la cuenta abierta en Cuentas, «Crear cuenta», Conectar con el ojo
   abierto y la página de registro: salían en capturas, en grabaciones y en la vista de apps recientes.
6. **Nada decía qué podía hacer la llave de GitHub.** Una clásica con «repo» deja leer y cambiar todos los repositorios de la persona.
7. **El registro llevaba usuarios enteros.** Lo que va en «Copiar informe» incluía el usuario completo de algunas cuentas.
8. **Las páginas del juego dentro de la app podían leer archivos del teléfono** en Android 8 a 10 (`allowFileAccess` y
   `allowContentAccess` venían encendidos).
9. **El workflow de la copia del cliente** escribía la versión del juego en `GITHUB_OUTPUT` sin quitar los saltos de línea.
10. **Lo grave de una cuenta pasaba sin aviso.** Si el juego decía que otro entró con ella, que la contraseña ya no sirve o que la
    bloqueó, la app lo anotaba como un motivo de parada más.

### Qué cambia

**1. Contraseñas con azar criptográfico** (`AzarSeguro`, con `SecureRandom`): las de las cuentas nuevas y la del grupo privado. El nombre
de la persona y el del personaje siguen saliendo del generador de antes: con la misma semilla salen los mismos datos, salvo la contraseña.

**2. El puente, solo cifrado y del juego** (`PuenteDelJuego.valido`). Tiene que ser `wss://`, al puerto 443, en `roclassicidle.com.br` o
un subdominio, y sin usuario, consulta ni fragmento. Si la página trae otro, `ConfigDelJuego` lo descarta con un aviso y usa el conocido.
La sesión no manda `CA_LOGIN` a un puente que no lo sea: se detiene sin reintentar («No mando tu contraseña: …»).

**3. Alertas de las cuentas** (`Evento.AlertaDeCuenta`, `AlertasDeCuenta`). Lo que dice el juego de una cuenta:

| Lo que manda el juego | La alerta |
| --- | --- |
| expulsión `2` | «Alguien entró con X desde otro lugar» |
| rechazo `1` | «La contraseña de X ya no sirve» |
| rechazo `4` o `9` | «El juego bloqueó la cuenta de X» |
| rechazo `6` | «El juego suspendió la cuenta de X», con la fecha si el juego la manda (`Leer.fechaDeBloqueo`) |
| expulsión `15` | «Un administrador del juego desconectó a X» |

- Los rechazos y expulsiones pasajeros no son alertas: el servidor lleno, la versión vieja, la cuenta que seguía conectada.
- La sesión manda la alerta antes de detenerse.
- El servicio (la principal y cada acompañante) la guarda en Ajustes › Seguridad (las últimas 20, `Seguridad`) y la avisa en el teléfono,
  con lo que conviene hacer. Lo mismo de la misma cuenta se avisa como mucho cada 6 h.
- X es el personaje; si todavía no se sabe, el usuario tapado.
- Mientras juegas una cuenta a mano, que otro entre con ella no es una alerta: eres tú.

**4. Ajustes › Seguridad**, una sección nueva después de Cuentas:
- **Tus cuentas:** cifradas, o sin cifrar porque el almacén de llaves del teléfono falla.
- **La app:** compilación final o de prueba.
- **La llave de GitHub:** de qué tipo es, qué permisos tiene de más y cuándo vence. Los permisos y el vencimiento los dice GitHub en cada
  búsqueda de versiones (`X-OAuth-Scopes`, `github-authentication-token-expiration`). Lleva aviso si es clásica u OAuth, si tiene
  permisos de más o si no vence nunca.
- **Capturas de pantalla:** qué hace la app con una contraseña a la vista.
- **Lo que el juego dijo de tus cuentas**, con «Borrar la lista».

El informe («Copiar informe») suma la línea «Seguridad: …», sin contraseñas.

**5. Sin capturas con una contraseña a la vista** (`FLAG_SECURE`, `ProtegerDeCapturas`). Se aplica a la cuenta abierta en Cuentas, a «Crear
cuenta» (el borrador, y las creadas al abrirlas), a Conectar con el ojo abierto y a la página de registro del juego. Mientras tanto, el
teléfono no deja capturar ni grabar la pantalla, y en las apps recientes la app se ve en blanco.

**6. El APK final** (`assembleRelease`), que no se puede depurar:
- Lleva la misma firma, así que se instala encima de las versiones de antes.
- No se achica el código (`isMinifyEnabled = false`).
- «Pruebas» también lo arma, sin publicarlo.
- La revisión de lint de release queda apagada: con el núcleo como build incluido, AGP 8.5 falla («Could not find jar for project
  :nucleo»). La compilación de prueba nunca la tuvo.

**7. Las cuentas no pasan a otro teléfono** (`res/xml/reglas_de_copia.xml`): ni en la copia en la nube ni al pasar a un teléfono nuevo.
Quedan afuera `cuenta.xml`, `cuenta_simple.xml` y la sesión de las páginas del juego (`app_webview`). Los ajustes sí pasan.

**8. Los usuarios, tapados en el registro** (`Tapar.usuario`, por ejemplo «to•••13»): en «Crear cuenta», en la cuenta nueva y en la
acompañante que se conecta.

**9. Las páginas del juego dentro de la app** no pueden leer los archivos del teléfono (`allowFileAccess` y `allowContentAccess` en
`false`).

**10. El workflow de la copia del cliente** escribe una salida por línea: `salida()` junta los espacios.

### Lo que queda

- Nada de esto cambia cómo ve el juego a la app: lleva su nombre en el `User-Agent` y el `Origin` de la página, como antes.
- La llave de firma (`app/debug.keystore`, contraseña «android») sigue en el repositorio, que es privado. Cambiarla obligaría a
  desinstalar la app en cada teléfono, y se perderían las cuentas guardadas.
- Los workflows usan las acciones por etiqueta (`@v4`), no por commit.
- Si el juego muda el puente a otro dominio, la app no lo sigue: usa el conocido (`wss://ws.roclassicidle.com.br`, el que trae hoy
  Config.local.js) y lo dice en el diagnóstico («Config.local.js trae un puente que no es una conexión cifrada del juego…»). Habría que
  sumar ese dominio a `PuenteDelJuego`.
- Si un teléfono ya tiene las cuentas sin cifrar por una copia de antes, sigue igual, y Ajustes › Seguridad lo dice. Para volver a
  cifrarlas hay que borrar los datos de la app y volver a poner las cuentas. La app no lo hace sola: un fallo pasajero del almacén de
  llaves borraría las cuentas.
- La primera versión final se instala encima de la de prueba sin cambiar nada. Desde ahí, `adb` y `run-as` ya no leen los datos de la app.

### Comprobar en vivo

- En Ajustes › Seguridad tiene que decir «Tus cuentas: cifradas» y «La app: compilación final». La llave dice su tipo y, después de
  buscar versiones, cuándo vence.
- Con una cuenta abierta en Ajustes › Cuentas, la captura de pantalla sale en negro (o el teléfono dice que no se puede). Al cerrarla, se
  puede capturar.
- Al entrar con una cuenta de la app desde el navegador sin «Jugar a mano», llega «Alguien entró con … desde otro lugar» y queda en
  Seguridad.
- «Copiar informe» trae la línea «Seguridad: …».

### Comprobado

- `SeguridadV267Test` (núcleo, 10 pruebas):
  - la contraseña cambia aunque la semilla sea la misma, y se usa el azar que se le pasa;
  - 300 contraseñas válidas y distintas;
  - los puentes válidos y los que no;
  - Config.local.js con un puente ajeno, sin cifrar o de otro juego;
  - la sesión con un puente que no sirve no manda nada y se detiene;
  - los códigos que son alertas y sus textos;
  - la fecha de la suspensión;
  - el usuario tapado;
  - la llave de GitHub.
- `SesionTest`:
  - otro que entra con la cuenta: avisa antes de detenerse;
  - un administrador la desconecta: avisa y no reintenta;
  - el servidor lleno no es alerta; la contraseña que ya no sirve, sí;
  - la cuenta que seguía conectada no es alerta.
- `CuentaNuevaV259Test`: con la misma semilla salen los mismos datos, salvo la contraseña.
- `AppRealTest`:
  - `seguridadDeLasCuentas`: avisar como mucho cada 6 h, la lista guardada, Ajustes, el informe sin contraseñas, la llave de GitHub,
    `FLAG_SECURE` con la cuenta abierta y sin ella al cerrarla, «Borrar la lista» y el tope de 20;
  - `lasCuentasNoPasanAOtroTelefono`;
  - la página de registro, con `FLAG_SECURE` y sin acceso a archivos.
- `CapturasTest` · `11c-ajustes-seguridad`.
- El APK final, armado en esta sesión: sin `debuggable`, con las reglas de copia y la misma firma que el de prueba (SHA-256
  `0d00a246…`, esquema v2).

## El grupo con el nombre del líder (v1.268, 18-dic-2026)

**Pedido** (Angel): «Almenos al hacer el grupo, que el nombre no sea así de obvio».

El líder creaba el grupo como «RO Idle Nombre», y ese nombre lo ven todos en la lista de grupos del juego. Ahora el grupo se llama como el
personaje líder. Ante el juego la app se presenta igual que antes: cada conexión lleva `User-Agent: RoIdleApp/…` y el `Origin` de la
página, así que el juego puede seguir sabiendo que es la app. Este cambio no la esconde: solo deja de poner su nombre en el de tu grupo.

### Qué cambia

- `CoordinadorDeGrupo.nombreDelGrupo`: el nombre del personaje líder, cortado a 23 como lo corta el juego. Antes, «RO Idle Nombre».
- Los miembros siguen aceptando el grupo «RO Idle Nombre» (`nombreViejo`, también cortado a 23): el que ya está armado sigue sirviendo, y
  un teléfono que todavía no se actualizó funciona con uno que sí.
- El grupo que ya existe conserva su nombre: el cliente del juego no trae cómo cambiárselo (sus acciones de grupo son `criar`, `entrar`,
  `privacidade` y las de la lista y la fila). El próximo que cree la app sale con el nombre nuevo. Si el líder sale del grupo, la app lo
  vuelve a crear y los demás se pasan solos: un miembro en un grupo sin su líder sale, y entra con la invitación.

### Comprobado

- `GrupoV268Test` (núcleo, 2 pruebas): el líder crea el grupo con el nombre de su personaje; los miembros aceptan el grupo nuevo, el viejo
  (también el de un nombre largo, cortado) y no el de un desconocido.
- `RevisionV212Test`: el nombre largo ya no sale cortado; el viejo, cortado, se sigue aceptando.
- El núcleo: 213 archivos de prueba, 1.245 pruebas, todas bien.

## Cada uno por su cuenta (v1.269, 18-dic-2026)

**Pedido** (Angel): «Actualmente el bot se centra en un grupo, pero también quiero que jueguen independientemente, es decir poder tener 2 o 3
cuentas con el bot sin que estén en un grupo y ellos haciendo sus propias cosas, tener control de sus bots de cada uno independientes, sus
misiones etc, tener mejor control».

### Lo que pasaba

- **Todas juntas o solo la principal.** Con «Hacer grupo entre mis cuentas» apagado se conectaba solo la principal. Encendido, todos los
  acompañantes iban con ella en el grupo del juego: seguían al líder, iban juntos a la tienda y a las salidas del Pase de Batalla y de
  «Farmear el equipo», y el autopiloto elegía un mapa para todo el grupo.
- **Solo cazaba aparte el que el grupo dejaba fuera:** el apoyo atrasado (más de 15 niveles abajo) o aquel para quien el mapa del líder
  estaba cerrado. Nadie podía elegirlo.
- **Las misiones de cada acompañante dependían del grupo.** Su piloto (v1.264) las aceptaba y las entregaba, pero lo de cazar pasaba a la
  cola de la principal y lo cazaba todo el grupo, una misión tras otra.
- **Solo la principal y su grupo podían fijar un mapa.** Una cuenta que cazaba por su lado solo se podía mandar con «Ir a cazar aquí».

### Qué cambia

**1. Cómo juegan tus cuentas** (Ajustes, debajo del Autopiloto; `ModoDeJuego`, `CadaUno`):

| Modo | Qué hacen |
| --- | --- |
| Juntos en grupo | Lo de siempre. En la ficha de un acompañante se lo puede dejar «Por su cuenta» |
| Cada uno por su cuenta | Se conectan todas y cada una juega sola, sin grupo |
| Solo la principal | Lo de antes con el grupo apagado: los acompañantes quedan guardados y no se conectan |

- El modo se guarda con lo del grupo (`g_activo` y `g_independientes`, `Preferencias.Grupo.modo`). Lo guardado antes queda igual: el grupo
  encendido es «Juntos», apagado es «Solo la principal».
- «Por su cuenta» se guarda en la ranura de cada acompañante (`Credenciales.porSuCuenta`). Como «Solo apoyo», se olvida al cambiar la cuenta
  o el personaje.
- Los perfiles de equipo guardan el modo y quién va por su cuenta («cada» y «suya»). Los perfiles de antes cargan en «Juntos».
- Con el líder en el navegador, van juntos con él mientras tanto, y Ajustes lo dice.
- En el panel de antes (Más ajustes › Grupo y acompañantes), el interruptor del grupo pasa de «Juntos» a «Solo la principal» y al revés.
  Cada acompañante tiene ahí su «Por su cuenta».
- Al agregar una cuenta con «Solo la principal», el modo pasa a «Juntos» (antes se encendía el grupo). Con «Cada uno», el modo se queda.

**2. Fuera del grupo del juego** (`ConfigDeGrupo.independiente`). Su reloj revisa cada segundo si un acompañante juega por su cuenta
(`Acompanante.independiente`). El que juega por su cuenta:
- No sigue a nadie, no invita ni acepta invitaciones.
- Pide el estado del grupo cada minuto. Si está en uno con otro de tus personajes, sale: «Grupo: salgo del grupo (juego por mi cuenta y
  estoy en un grupo con …).». Lo hace como mucho una vez por minuto y no en medio de un mandado.
- No toca un grupo de otros jugadores.
- El líder no lo invita ni lo llama.
- El registro dice cuándo pasa a jugar por su cuenta y cuándo vuelve con el grupo.

Tampoco cuenta para lo del grupo:
- el nivel del menor, que decide los mapas que abren y la espera de la Plaza de EXP;
- el cálculo del mapa del grupo;
- la tienda con la principal;
- las salidas del Pase de Batalla y de «Farmear el equipo»;
- lo que el grupo caza para cada uno (cursos del Eden, prueba de clase, misiones).

En Mapas › Ahora, la EXP de la principal no suma la de quien juega por su cuenta en el mismo mapa.

**3. Su mapa** (`MapaPropio`; `cazarPorSuCuenta` en el servicio). Cómo lo elige:
- Como el autopiloto con la principal sola, pero con sus números, sus habilidades, sus pociones y lo que ignora.
- Entre los mapas de su nivel que le abren, sin los de riesgo ni aquellos donde murió dos veces en la última hora.
- Cuenta su Jornada y, si tiene un bono de EXP para aprovechar, elige por la EXP.
- Un mapa donde ya caza (o va) otro de tus personajes vale un 20 % menos por cada uno. Así se reparten cuando hay otro que convenga.
- No cambia de mapa por menos del 15 %.

Cuándo lo elige:
- Cada 10 min y al subir de nivel.
- Enseguida si está en una ciudad, en un mapa que no le abre o donde murió dos veces.
- El cálculo corre aparte, uno a la vez, no en el hilo de las sesiones.

Cuándo se cambia:
- Con el autopiloto en «Automático», se cambia sola, no antes de media hora en un mapa (salvo en esas urgencias).
- En «Me pregunta» o apagado, lo propone en su ficha con «Ir» (en «Me pregunta», con un aviso por mapa). Sola solo sale por una urgencia.
- «Fijar aquí» (en Mapas, con su chip) la deja en ese mapa hasta que lo sueltes. El mapa fijado se recuerda en memoria, como el de la
  principal: sigue fijado aunque se reconecte.
- Con «Ir a cazar aquí», va, y su elección de mapa no la mueve de ahí antes de media hora.

Mientras caza:
- Antes de cazar, repone sola en la tienda.
- Su config es la de quien caza solo: el que en el grupo solo apoya también ataca, y su bot se enciende igual.
- Usa sus objetos de EXP en el mapa que eligió por la EXP, no mientras caza para una misión.
- Si muere dos veces en una hora en el mismo mapa, ese mapa queda 6 h fuera y elige otro; al revivir ya va al siguiente de su última
  elección. En el mapa que le fijaste se queda, y el registro dice que lo sueltes para que elija otro.

**4. Sus misiones, con su piloto** (`misionesPorSuCuenta`):
- Funciona como el de la principal, una cosa a la vez: acepta, caza, entrega (con el arma de su build), compra lo que pide la misión y
  sigue su Historia (escenas, elecciones, «Aventura completa»).
- Caza él solo lo de sus misiones. Va al mapa de la misión con una config que caza e ignora a los demás monstruos del mapa. Al terminar
  vuelve a su mapa, y lo que ignoraba vuelve a como estaba.
- Si muere tres veces en una hora cazando para una misión, su piloto se pausa (con un aviso; se reanuda en su ficha) y ese mapa queda 6 h
  fuera.
- Su prueba de clase va primero, y la hace sola.
- Sus cursos del Eden entran solos a su piloto; con la prueba de clase pendiente, solo los que ya aceptó. Si vuelve con el grupo, salen
  de su piloto y los caza el grupo, como antes.
- Lo que el grupo cazaba para él sale de la cola de la principal.
- En la Plaza de EXP entra a la suya cuando la tiene libre: no espera al grupo y el grupo no lo espera.
- Su plan de equipo se arma con lo suyo. Para comprar o refinar le basta tener su bot encendido: va sola y vuelve.

**5. Su ficha:**
- **Cómo juega** (solo los acompañantes):
  - Con «Juntos», el interruptor «Por su cuenta».
  - Si juega por su cuenta: su mapa (dónde caza y por qué, o el que le conviene), «Ir a …», «Soltar …: que elija la app» y «Elegir su mapa
    en Mapas».
- **Misiones:**
  - Arriba, su piloto: qué hace, «Pausar» o «Reanudar», y «Hacer su Historia» si tiene un capítulo por hacer.
  - Cada misión con «Hacer con el piloto» o «Quitar del piloto». También en la principal.
  - «Para empezar · N», plegada: las misiones que puede empezar (sin aceptar, sin bloquear, que el juego deja aceptar o dejará más
    adelante). Cada una con «Hacer»: su piloto la acepta, la caza y la entrega.
  - Nada de esto se muestra mientras la juegas a mano o está detenida.
- **Haciendo ahora:** la misión que hace su piloto («Lo hace su piloto»), no la del grupo.
- **Su estado:** «Por su cuenta en …».

**6. Mapas,** con el chip de quien juega por su cuenta:
- sus números («Para …»);
- «Ahora»: por qué está ahí (por una misión, lo fijaste o lo elige la app) y qué hará con su mapa;
- «Fijar aquí» y «Soltar: que elija la app».

### Lo que queda

- El mapa fijado de cada uno vive en memoria, como el de la principal: al cerrar la app se pierde.
- Su elección de mapa sigue el modo del autopiloto (Automático, Me pregunta o Apagado). No hay un modo por personaje.
- Las salidas del Pase de Batalla y de «Farmear el equipo» son solo de la principal y su grupo.
- Con pocos mapas para su nivel, dos pueden terminar en el mismo: ese mapa vale menos para ellos, pero no se prohíbe.
- Con el líder en el navegador, «Cada uno por su cuenta» espera: van juntos con él.

### Comprobar en vivo

- Elegir «Cada uno» en Ajustes › Cómo juegan tus cuentas. En Actividad, cada acompañante dice «Juego por mi cuenta…» y «Grupo: salgo del
  grupo (juego por mi cuenta y estoy en un grupo con …).». En el juego, ninguno queda en el grupo.
- A los 1 o 2 min, la ficha de cada uno dice «Caza en …: ≈ … EXP y … z por hora…». Si hay dos o tres del mismo nivel, quedan en mapas
  distintos cuando los hay.
- En la ficha de un acompañante › Misiones › «Para empezar», tocar «Hacer» en una misión: su piloto la acepta, va a cazarla y la entrega.
  Mientras tanto, «Haciendo ahora» la muestra con «Lo hace su piloto».
- Con «Pausar» su piloto, vuelve a su mapa.
- En Mapas, con su chip: con «Fijar aquí» va y se queda; con «Soltar: que elija la app» vuelve a elegir.
- De vuelta en «Juntos»: el registro dice «Vuelvo con el grupo…» y el líder los invita.

### Comprobado

- `CadaUnoV269Test` (núcleo, 7 pruebas):
  - el modo con lo guardado, quién se conecta y quién juega por su cuenta;
  - sale del grupo cuando está con otros personajes tuyos, una vez por minuto y no en un mandado;
  - con un grupo de otros jugadores, o sin grupo, solo mira el estado cada minuto;
  - su sesión sale del grupo del juego y lo dice sin hablar del líder;
  - el mapa que más rinde para él, sin cambiar por menos del 15 %;
  - tus personajes se reparten los mapas, salvo que uno rinda mucho más;
  - el perfil guardado recuerda el modo y quién va por su cuenta; los perfiles de antes cargan en «Juntos».
- `PerfilesTest`, `InvitacionesDeGrupoTest` y las del grupo: lo de antes sigue igual.
- El núcleo entero, junto con la v1.268: 214 archivos de prueba, 1.252 pruebas, todas bien.
- La app (pantallas y Robolectric): con el workflow «Pruebas» de la rama.

## El foco en cada personaje (v1.270, 18-dic-2026)

**Pedido** (Angel): «Necesito que redisepes el ui/ux de la app para tener un mejor control y enfoque de cada personaje con todo lo nuevo,
quiero algo compacto Pero donde pueda visualizar la información bieb».

Y mientras se hacía: «Porque necesitarían mi atención para comprar balas? Si ya lo hacen solos?».

### Lo que pasaba

- **Para pasar de un personaje a otro** había que subir hasta los botones de arriba de la ficha o volver a Grupo.
- **Lo que se controla de cada uno estaba repartido:**
  - «Cómo juega» (v1.269), con sus botones debajo de «Haciendo ahora»;
  - «Pausar» su piloto, dentro de Misiones;
  - su mapa, en Mapas;
  - «Jugar a mano», al final de todo.
- **La ficha era larga.** Tenía la cabecera, «Haciendo ahora» aparte (con la misión, el mapa, el peso y lo de hoy) y ocho partes
  plegables, una debajo de otra. Misiones y Equipo venían abiertas, así que para ver la build había que bajar toda la ficha.
- **Avisos por lo que la app ya hace sola:**
  - «Se quedó sin balas · Comprar balas» salía apenas la munición llegaba a 0, aunque la app ya fuera a comprarla (la revisa cada 30 s y va
    sola a la tienda). Además lo pintaba detenido, en rojo.
  - «Le quedan pocas pociones · Ir a la tienda» salía justo cuando la app ya va sola a reponer: con menos de 8 pociones o de lo que gasta
    en 20 min (`Tienda.umbralDeViaje`).
  - Las dos contaban en «Necesita tu atención».

### Qué cambia

**1. La barra del grupo** (`BarraDelGrupo`). Con más de un personaje queda fija arriba en Grupo y en la ficha, como la ventana del grupo
del juego:
- «Todos» abre el tablero de Grupo y muestra cuántas cosas esperan tu atención.
- Cada personaje tiene su marco: el retrato con el color de su estado, su nombre y su HP debajo.
- Un punto si algo espera de él: rojo si está parado, ámbar si tiene un aviso, verde si tiene misiones para entregar.
- Con «Juntos en grupo», la marca violeta de «Por su cuenta» en el que no va con el grupo.
- Un toque abre su ficha en la parte que estabas mirando, para comparar lo mismo de uno y de otro (el equipo de Arkan y el de Bruma).
- Con 5 personajes o más, la barra se desliza y el elegido queda a la vista (al medio si se puede).

**2. La ficha, en una pantalla** (`PantallaPersonaje`). Lo de cada uno va arriba y se abre una parte a la vez.

- **La cabecera** junta la de antes con «Haciendo ahora»:
  - su clase, si es tu principal o qué acompañante, y su EXP por hora;
  - lo que hace, con el riesgo del mapa;
  - la misión que lleva: la de su piloto o la que caza el grupo («Ayuda a Arkan» o «Con el grupo»), con cuánto lleva, su barra y lo que
    falta (un toque abre Misiones);
  - el nivel y la clase con su barra (el nivel en ámbar si va 10 o más atrás), HP y SP;
  - sus pociones con cuánto le duran, su peso y su zeny.
- **Debajo, el aviso**, si hay uno que necesite algo de ti.
- **El control**, tres cuadros que se tocan:

  | Cuadro | Qué muestra | Un toque |
  | --- | --- | --- |
  | Juega | Con el grupo, Por su cuenta o (la principal sola) Sin grupo | Con «Juntos en grupo», deja al acompañante por su cuenta o lo devuelve al grupo. En la principal y con «Cada uno por su cuenta», lleva a Ajustes |
  | Piloto | Cuántas misiones lleva, En pausa (en ámbar) o Sin misiones | Lo pausa o lo reanuda. Sin misiones, abre Misiones para darle una con «Hacer» |
  | Lo juega | La app | Abre «Jugar a mano», con su pregunta de antes |

  - Sin conectar queda solo «Juega», a lo ancho.
  - A mano, ninguno: el aviso ya tiene «Volver al automático».
  - «Por su cuenta» y lo elegido van en violeta. El oro queda para el zeny, el refino y los premios.
- **Su mapa:** dónde caza y quién lo eligió (con el grupo, lo elige la app, lo fijaste); un toque abre Mapas con sus números. Por su cuenta
  dice por qué está ahí, con «Ir» al mapa que le conviene o «Soltar» el que le fijaste, al lado del texto.
- **Las partes**, en una cuadrícula de 3 × 3, cada una con su dato:

  | Parte | Su dato |
  | --- | --- |
  | Hoy | La EXP de hoy |
  | Misiones | Cuántas lleva o cuántas están listas para entregar |
  | Equipo | El refino del arma, las mejoras, las ranuras vacías o «sin munición» |
  | Pase | Su nivel del Pase de Batalla |
  | Build | Los puntos libres o hasta qué nivel va |
  | Habilidades | Cuántas usa |
  | Mochila | El peso |
  | Daño | El daño por segundo, o la cura |
  | Bot | El bot del juego: sus habilidades o «sin guardar» |

  - Un punto marca lo que espera algo:
    - verde, las misiones listas;
    - ámbar, una ranura vacía, los puntos libres, el peso de 70 % o más, el bot sin guardar o la munición que va a comprar;
    - violeta, una mejora del equipo;
    - oro, un premio del Pase;
    - rojo, las muertes en el combate o la munición que no puede comprar.
  - La parte elegida se abre debajo, en violeta. Sigue elegida al pasar a otro personaje.
  - «Hoy» es lo que antes estaba en «Haciendo ahora»: lo que hace, el mapa, la munición y los números de hoy.
- En Misiones, la línea de su piloto no se repite si la misión ya lo dice.
- La ficha de quien juega solo, sin otros personajes, tiene «‹ Grupo» arriba. Con más de uno, la barra del grupo.

**3. Grupo:**
- Debajo del nombre del grupo, cómo juegan: «cada uno por su cuenta» o cuántos van por su cuenta.
- Con «Cada uno por su cuenta», «Lo de todos» y «EXP de todos/h», en vez de «Lo del grupo» y «EXP del grupo/h».
- En el tablero de Misiones, «Piloto en pausa» al lado del que lo tiene pausado con misiones en cola.
- La segunda línea de cada fila del tablero llega a dos renglones: antes cortaba los nombres de los mapas.

**4. Los avisos, solo por lo que la app no puede hacer sola:**
- **La munición** (`EstadoMunicion.bloqueo`, `ServicioCaza.municionBloqueada`). Al revisar la munición, la app anota por qué no puede
  comprarla, o nada si puede:
  - ninguna tienda que conozca la vende;
  - la tienda no vende una que hiera a los monstruos del mapa;
  - le falta zeny o peso para comprar la que sirve.

  Sin munición y yendo a comprarla, queda en ámbar: «Sin balas: va a comprar», sin aviso, fuera de «Necesita tu atención» y con «sin
  munición» en ámbar en la ficha y en el tablero. Solo si no puede comprarla queda detenido, en rojo, con el aviso «Vesper se quedó sin
  balas: le falta zeny o peso para comprar Bala de plata.» y «Probar de nuevo», que vuelve a revisar ya.
- **Las pociones:** «Pocas pociones» ya no es un aviso, porque la app va sola a reponer en ese mismo punto. «Sin pociones» sigue.

**5. Las capturas** (`CapturasTest`, 64). Las de la ficha con cada parte abierta, y las nuevas:
- Bruma por su cuenta: con el mapa que le conviene, con el que le fijaste, y Lumen jugado a mano;
- «Cada uno por su cuenta»;
- seis personajes, con la barra deslizándose;
- Vesper yendo a comprar balas.

El workflow «Pruebas» las sube como artefacto (`capturas`, 7 días) para verlas sin compilar.

### Lo que queda

- Con 5 personajes o más no se ven todos a la vez: hay que deslizar la barra (el elegido queda a la vista).
- Si el viaje a la tienda de munición falla una y otra vez por algo que la app no reconoce, sigue diciendo «va a comprar». Actividad
  cuenta cada intento.
- El dato de cada parte es corto. Lo demás está al abrirla.

### Comprobar en vivo

- Con 2 a 4 personajes: la barra queda arriba al bajar la ficha. Con Equipo abierto, tocar a otro: se abre su ficha en Equipo.
- En la ficha de un acompañante con «Juntos en grupo», tocar «Juega»: pasa a «Por su cuenta» (violeta) y la barra lo marca. Volver a
  tocar: vuelve con el grupo.
- Tocar «Piloto» con misiones: «En pausa» en ámbar, y en Grupo › Misiones, «Piloto en pausa». Volver a tocar: sigue.
- Tocar «Lo juega»: sale la pregunta de «Jugar a mano»; «Cancelar» no cambia nada.
- Un Pistolero sin balas y con zeny: «Sin balas: va a comprar» en ámbar, sin aviso, y en Actividad la compra. Sin zeny para comprarlas:
  rojo, el aviso con el motivo y «Probar de nuevo».

### Comprobado

- La app (pantallas y Robolectric), 101 pruebas, todas bien:
  - `CapturasTest`, 64;
  - `AppRealTest`, 17 (recorre las nueve partes de la ficha);
  - `VentaTest`, 10;
  - `BuildQuitadaV263Test`, 4;
  - `MapaFijadoTest`, 3;
  - `PantallaConVisualesTest`, 3.
- Las capturas, mirando una por una:
  - Arkan, Bruma, Vesper y Lumen con cada parte;
  - Vesper sin poder comprar balas (rojo, con el motivo) y yendo a comprarlas (ámbar, sin aviso: «Necesita tu atención» baja de 4 a 3);
  - «Cada uno por su cuenta» y seis personajes.
- El núcleo no cambia en esta versión.

## Los agresivos que el bot ignora (v1.271, 18-dic-2026)

**Pedido** (Angel): «Debes hacer mucho más inteligente el bot.... Entiendo que ignore mounstros y se centre en el indicado o en lo que
depende de misión o drop, Pero a veces por ignorar a muchos otros se juntan y termina muriendo el personaje».

### Lo que pasaba

- Para cazar a uno solo, la app ponía en «ignorar» a todas las demás especies del mapa. Pasa con una misión, el Pase de Batalla, una carta,
  «Farmear el equipo», el «Ir a cazar» de una misión y «Cazar» un objeto.
- El bot del juego no ataca a una especie ignorada, aunque le pegue. Con una ignorada en el área tampoco usa la habilidad de área.
- Un agresivo ignorado ataca igual: nadie lo mata y no se va. Se van juntando y pegan todo el rato, en la pelea y entre una y otra, hasta
  que las pociones no alcanzan.
- La app lo contaba como uno que a veces se suma a una pelea y se va. El mapa salía más seguro de lo que era y se elegía igual.

### Qué cambia

**1. Al cazar a uno solo, el bot también mata a los agresivos que te harían daño y vences** (`Ignorados.proteger`). Se mira cada agresivo
de la lista que vive en ese mapa:

| Cómo es | Qué hace el bot |
| --- | --- |
| No hace daño aunque se junten 3: entre los 3 no te quitan más de lo que recuperas solo | Lo sigue ignorando |
| Hace daño y lo vences | Lo mata como a uno más (deja de ignorarlo). El objetivo sigue siendo el mismo |
| Hace daño y no lo vences | Lo sigue ignorando (pelear sería peor) y cuenta en el riesgo del mapa (punto 2) |

- «Lo vences» (`Ignorados.vencen`): tú o, en grupo, los que pegan juntos lo matan en menos de 10 min, y el que recibe los golpes (el tanque
  o, sin tanque, el que pega con más vida) no cae con su poción, como la toma el ayudante del juego. Cada uno pega con el golpe normal o
  con la habilidad más rápida que le alcanza el SP. Se pelea aunque tarde: ignorado, te pega igual y todo el rato.
- Quedan como estaban los pasivos, los que nunca atacan y los MVP (el bot no los ataca). Lo que ignoras tú en BOT no se toca.
- En grupo la lista es la del líder (los demás la copian) y se juzga con todo el grupo. Quien caza solo (su prueba de clase, o por su
  cuenta) se juzga con lo suyo.
- Dónde se aplica:
  - el piloto de misiones: el de la principal, el de cada acompañante por su cuenta y su prueba de clase;
  - el Pase de Batalla y las cartas;
  - «Farmear el equipo», en grupo y cada uno en su zona;
  - «Cazar» un objeto y el «Ir a cazar» de una misión.
- Lo juzgado vale 1 h para los mismos personajes (por nombre, nivel y clase), en el mismo mapa y con la misma lista. Así los buffs que
  van y vienen no cambian la config del bot a cada rato. Subir de nivel o cambiar de clase cuenta enseguida.
- El registro lo dice una vez, y otra solo si cambia: «Ignorados en Campo de Geffen (02): el bot también mata a Orc Warrior (es agresivo:
  te ataca aunque no lo busque, se te juntarían, y lo vences).». Con uno que no vences: «…; ojo con … (te ataca y no lo vences: sigue
  ignorado).». El diagnóstico lo repite: «Ignorados · Ana: …».

**2. Los que siguen ignorados cuentan en el riesgo** (`Ignorados.pila`, `Rendimiento.ignoradosEncima`):
- Se te juntan hasta 3, los que más te quitan, y nunca más de los que hay en el mapa. Son los 3 del sello de peligro del juego: «até 3
  deles batendo juntos».
- Te pegan en cada pelea y entre una y otra. Suben las pociones por hora y el riesgo. Si quitan más de lo que curan las pociones: «Te
  puede matar».
- Igual en el simulador de riesgo. En grupo, al tanque, también mientras se busca al siguiente.
- La nota del mapa: «Agresivos: el bot ignora a X, que te ataca igual y no se va: se te juntan (3 X) y te quitan ~N HP por segundo todo
  el rato (recuperas ~R solo); lo peor: una pelea con Y y ellos encima, ~M HP.».
- Con eso, el Pase de Batalla, las cartas y «Farmear el equipo» eligen otro mapa si lo hay.
- Defenderse lleva tiempo. En el Pase y en las cartas cuentan solo los del objetivo, su parte de lo que se mata (`PilotoDelPase.parteDe`).
  En «Farmear el equipo» ya se contaba así.
- Los agresivos que el bot sí mata siguen como antes: a veces se suman a una pelea.

**3. Donde se murió ignorando agresivos, se cuida de más** (`Ignorados.murio`). Durante 6 h, en ese mapa se cuentan 8 juntos en vez de
3: también se defiende de los que pegan poco. El registro: «[Ana] Murió en … ignorando monstruos agresivos: ahí el bot se defiende de más
durante 6 h (también de los que pegan poco).». Al cambiar la lista, la misión manda otra vez la config del bot.

**4. Al ignorar tú un agresivo en BOT**, avisa (`Ignorados.avisoAlIgnorar`): «Ojo: Orc Warrior es agresivo: ignorado, te ataca igual y no
se va; con 3 encima te quitan ~N HP por segundo (recuperas ~R solo).». Se ignora igual: lo decides tú.

### Lo que cambia en lo que ya elegía

- **El Santuario de Odín (3) por la Diadema de Fricca** (v1.248). Con el grupo de prueba de nivel 90:
  - Ignorando a los 32 Skeggiold, gastaría más de 3.000 Poción Blanca por hora y el tanque no aguantaría cada pelea.
  - El grupo los vence y se defiende (~940 por hora). Pero así la Diadema cae cada ~26 h, y no se va.
- **La Fábrica de Robots (2) por la Bufanda de halcón.** Entre 55 Aliot y Alicel, el grupo no aguanta ni ignorándolos ni matándolos.
  Antes se descartaba «solo» por las pociones.
- **Cazando para subir, sin ignorar a nadie,** nada cambia. Si ignoras tú algún agresivo en BOT, ahora cuenta en el riesgo de cada mapa
  donde vive.

### Lo que queda

- El juego no tiene «defenderse»: al agresivo que no ignora, el bot también lo busca.
- Cuántos se juntan es una estimación (hasta 3, como el sello del juego). No se mide.
- La cautela de después de una muerte vive en memoria: al cerrar la app se olvida.

### Comprobar en vivo

- Una misión de cazar en un mapa con agresivos, como el Campo de Geffen (02) con los Orc Warrior. En Actividad: «Ignorados en …: el bot
  también mata a …». En BOT del juego, esa especie ya no está entre las ignoradas mientras dura la misión. Al terminar, vuelve lo de antes.
- En Mapas, un mapa donde ignoras a un agresivo que pega: la nota «Agresivos: el bot ignora a …».
- En BOT, marcar ignorar a un agresivo que pega: sale «Ojo: … es agresivo…».

### Comprobado

- `IgnoradosV271Test` (núcleo, 11 pruebas):
  - el bot mata al agresivo que hace daño y vence, y en el mapa ya no se le junta ninguno;
  - el que no hace daño aunque se junten sigue ignorado;
  - el que no vence sigue ignorado: se juntan 3 y el mapa sale «Te puede matar», con su nota;
  - en grupo lo vencen entre los que pegan; el que solo apoya no pega;
  - la pila: hasta 3, de los que más pegan y no más de los que hay;
  - el simulador de riesgo cuenta la pila entre pelea y pelea;
  - donde ya murió ignorando agresivos se defiende también de los que pegan menos, 6 h;
  - lo juzgado se recuerda una hora, con el orden de la lista;
  - el piloto de misiones caza con la lista protegida;
  - el Pase cuenta solo los del objetivo;
  - el aviso al ignorar a mano.
- `MiniJefesV248Test`: lo de la v1.248 con los Skeggiold pasivos; con los de verdad, el grupo se defiende y ya no va por la Diadema; el
  descarte «solo por las pociones» contra comunes, en el Sótano de la Torre del Reloj (3).
- `CazaCanalRiesgoTest`: el simulador con un agresivo ignorado que desgasta sin matar (con el fuerte, 3 encima matan con peso o sin él).
- El núcleo entero: 215 archivos de prueba, 1.263 pruebas, todas bien.
- La app (pantallas y Robolectric): con el workflow «Pruebas» de la rama.

## El plan a largo plazo decide (v1.272, 18-dic-2026)

**Pedido** (Angel): «Es posible llevar el motor o su inteligencia al nivel de una inteligencia artificial?» y, de las tres mejoras
propuestas, «Haz la 1 y 3, quiero que sea lo más inteligente posible no solo en decisiones, si no en todo lo demas».
- La 1 es esta versión: que el plan a largo plazo decida.
- La 3 (que la app se adapte sola cuando cambia el juego) va en la v1.273.

### Lo que pasaba

- **El zeny valía siempre lo mismo.** Cada mapa valía su zeny por hora más la décima parte de su EXP: 1 zeny = 10 EXP. Valía igual a nivel
  10 y a nivel 90, con todo por comprar o sin nada en qué gastarlo. Ejemplo: un Espadachín de nivel 20 de la build del Cruzado, con 0 de
  zeny.
  - La Cueva de Payon (0) (28.111 EXP y 33.996 z por hora) le ganaba al Bosque de Payon (43.962 EXP y 27.255 z).
  - El Bosque de Payon (04), con 8.469 EXP por hora, quedaba cuarto.
- **La ruta al 99 solo se mostraba.** Sus compras eran las del asesor de equipo cada 10 niveles. Con la progresión de equipo, la app
  compra otra cosa: las piezas de la build por fase y el refino.
- **Las piezas de la build se compraban en un orden fijo:** primero la ranura vacía y la más barata, aunque otra subiera mucho más la
  EXP.
- **El Pase de Batalla** medía si una misión compensa con la misma tasa fija.

### Qué cambia

**1. Lo que vale el zeny, para cada personaje** (`PlanALargoPlazo`, nuevo en el núcleo).
- **Lo que falta pagar** (`inversiones`), con lo que sube la EXP por hora cada cosa. Se mide con el motor en el mejor mapa seguro de su
  nivel, como elige la ruta, así que también cuenta la armadura que deja cazar en un mapa mejor.
  - Las piezas de su build por comprar: las de la fase de ahora y las de las 3 que vienen, cada una frente a lo que tendría puesto
    para entonces.
  - El arma que elige el cálculo de armas (la de la build), si la vende un NPC.
  - Los refinos del arma que se pagan con zeny, en orden. El costo es lo que se espera gastar contando los intentos que fallan y lo que
    baja al fallar. Ningún NPC vende los materiales: solo cuentan los refinos con el material que tiene en la mochila (5 brutos por 1).
  - Sin equipo de build, lo mejor del asesor por ranura. Sin la progresión de equipo, solo lo que el asesor compra solo.
- **La ruta con las compras** (`simular`). Parte de la ruta al 99 sin compras: lo que tarda cada tramo y el zeny que deja. Por el
  camino compra cada cosa en cuanto llega a su nivel y le alcanza el zeny, con las reglas de la app:
  - una compra, hasta el 60 % del saldo, sin bajar de la reserva;
  - un intento de refino, hasta un cuarto del saldo.

  Primero va lo que más sube la EXP por zeny, y cada compra acelera lo que queda.
- **Lo que vale el zeny** (`precio`). Lo mismo con un poco más de zeny ahora (2 h del zeny del mejor mapa):
  - lo que esperaba zeny se compra antes (lo que espera nivel, no);
  - la diferencia son las horas de ruta que ahorra cada zeny;
  - en EXP, el precio es `EXP de ese mapa × horas por zeny ÷ (1 − parte)`.
  - La «parte» es lo que pesa el zeny en una hora de ese mapa (hasta el 75 %): su EXP ya trae su zeny, que la ruta cuenta.
  - Lo menos que vale 1 zeny es 0,01 EXP, para desempatar.
  - Cada vuelta del autopiloto se recalcula con el zeny de ese momento. La ruta y lo que falta pagar se rehacen al cambiar el nivel,
    los atributos, lo puesto, la clase, la build o las habilidades, o cada 30 min.

  Mismo Espadachín, con 0 de zeny:
  - Con 30 Emveretarcon en la mochila, 1 zeny ≈ 1,03 EXP. Esperan zeny el refino +6 → +7 (2.932 z, +8,9 % EXP/h), el Calzado (7.000 z,
    +8,8 %) y el +7 → +8 (12.594 z, +28,9 %). Con lo que compra y refina por el camino llega al 99 en ~1.713 h; sin comprar nada, en
    ~3.549 h.
  - Sin material, 1 zeny ≈ 0,36 EXP. Esperan zeny el Calzado, la Cota de malla (130.000 z, +16,2 %) y la Flamígera del Cruzado
    (120.000 z, +15,9 %).
  - Con 300.000 z ya le alcanza para todo cuando llega su nivel: el zeny casi no adelanta nada y manda la EXP.

**2. El mapa se elige con ese precio** (`BonoDeExp.valorDelMapa` con `expPorZeny`). Un mapa vale su EXP, la de la Jornada, el farmeo de
la build y su zeny a ese precio.
- Cazando solo, con el de la principal.
- En grupo, con el promedio de los que tienen plan (el que solo apoya no cuenta).
- Quien juega por su cuenta, con el suyo.
- Sin plan (nivel 99, el que solo apoya, sin ruta) o con un bono de EXP para aprovechar, como siempre.
- En el ejemplo, el primero pasa a ser el Bosque de Payon y la Cueva de Payon (0) queda tercera.
- La razón del cambio de mapa y «te quedas aquí» lo dicen: «· 1 zeny ≈ 0,36 EXP según tu plan (antes, 10)» o «· el zeny casi no
  adelanta tu ruta: manda la EXP».

**3. La ruta al 99, con lo que de verdad se compra.** Con la progresión de equipo:
- la ruta se calcula sin las compras del asesor;
- cada tramo dice qué se compra o refina ahí según el plan;
- arriba: «Al 99: ~1713 h (71,4 días de caza) con tu clase actual y lo que se compra y refina por el camino (sin comprar nada, ~3549 h…)»;
- debajo, «Plan: 1 zeny vale ≈ 1,03 EXP (hasta la v1.271, 10 siempre): esperan zeny … cada 10.000 z de más adelantan la ruta ≈ 9 min».
- En la ruta del grupo, «Solo, tu personaje principal» usa las horas con las compras.

**4. Las piezas, primero lo que más adelanta la ruta por zeny** (`DirectorDeEquipo.planDeLaBuild` con `ganancias`).
- Lo de la fase de ahora sigue antes que lo de la fase siguiente.
- Dentro de cada una, lo que más sube la EXP por zeny va antes que llenar una ranura vacía o lo más barato.
- Lo que sube menos del 0,2 % no cambia el orden.
- El plan del equipo lo dice: «Bufanda (10.000 z, +5,0 % EXP/h)».

**5. El diagnóstico:**
- «Plan: …», el de la principal con sus horas al 99;
- «Plan · acompañante: …», el de cada uno;
- en el detallado, «Plan · por el camino: …», qué compra y en qué nivel.

**6. El Pase de Batalla** mide si una misión compensa con lo que valió el zeny al elegir el mapa. El registro lo dice: «(EXP + zeny ×
0,36, lo que vale el zeny en tu plan)».

### Lo que queda

- El plan supone la clase de ahora, como la ruta. Cada pieza se mide en el mejor mapa seguro de hoy, no en el de su nivel.
- No cuenta:
  - lo que la armadura ahorra en pociones o en muertes sin abrir un mapa mejor;
  - las cartas, los consumibles ni lo que pasa de las 3 fases siguientes.
- Los refinos que esperan Oridecon o Elunium no los apura el zeny: no se venden.
- En grupo, el plan de cada uno es el de cazar solo (su ruta y sus mapas seguros); el promedio lo suaviza.
- Con mucho zeny, la app caza donde más EXP da y el zeny crece más despacio. Si después falta, el precio sube solo en la vuelta
  siguiente.

### Comprobar en vivo

- Mapas › «Ruta más rápida al 99»: las horas con lo que se compra por el camino, las compras por tramo y la línea «Plan».
- La razón del mapa con «1 zeny ≈ … EXP según tu plan». Un personaje sin zeny y con algo que lo espera prefiere mapas con más zeny que
  uno al que ya le alcanza.
- El diagnóstico con «Plan:» y «Plan · …» de cada acompañante.
- Con poco zeny y varias piezas por comprar, la que sube la EXP va primero, con su «+x % EXP/h».

### Comprobado

- El núcleo entero, junto con la v1.271 de `main`: 216 archivos de prueba, 1.273 pruebas, todas bien.
- La app, en «Pruebas»: compila, sus pruebas y las capturas bien, y el APK final se arma.
- `PlanALargoPlazoV272Test`, 9 pruebas:
  - sin nada por pagar, el zeny no vale y manda la EXP;
  - con una compra que espera zeny, su precio exacto y que gana el mapa de más zeny;
  - lo que espera nivel no cuenta, y la reserva no se toca;
  - el tope del 75 %;
  - los refinos en orden;
  - sin ruta, lo de siempre;
  - el promedio del grupo;
  - con los datos del juego: lo que falta pagar del Espadachín (las piezas, la Flamígera, los refinos con y sin material, sin
    progresión, el que apoya);
  - el orden de compra con poco zeny.

## La app se adapta sola cuando cambia el juego (v1.273, 18-dic-2026)

**Pedido** (Angel): «Haz la 1 y 3, quiero que sea lo más inteligente posible no solo en decisiones, si no en todo lo demas». La 3: que
cuando cambia el juego, una sesión de Claude prepare la adaptación de la app, corra las pruebas y deje un PR para aprobar. La 1 fue la
v1.272.

### Lo que pasaba

- La copia del cliente (rama `cliente-del-juego`) se actualiza sola cada 6 h, y un issue avisa si el motor cambió. Pero la app se ponía
  al día solo cuando alguien lo pedía en una sesión. Al hacerlo, había que sacar a mano qué cambió desde la última vez y qué toca de la
  app.
- Ejemplo de ahora: la app seguía con el motor 276 (la 1.1.18). El juego iba por el 278 (la 1.1.19, 17-dic): la Costurera, la nota de
  parche de la muerte en la Torre sin Fin y el issue «El motor del juego cambió…» abierto.

### Qué cambia

**1. `herramientas/adaptar.py`: lo mecánico de cada adaptación.** Compara la copia con la última adaptación
(`herramientas/adaptacion/estado.json`) y con lo que la app tiene de verdad. Dice:
- lo nuevo de `HISTORIAL.md` desde esa copia. No cuentan «sin cambios», las notas viejas corregidas, lo que no se pudo bajar ni los
  archivos extra que la app no usa (fichas de ítems, inglés…);
- las notas de parche nuevas, enteras (el HTML pasado a texto);
- el motor de la copia contra el de `juego.json` y si la traducción del juego es otra. La revisión de la wiki solo se dice: cambia
  casi a diario (también por los textos de las guías), y `--aplicar` muestra si cambió algún dato;
- los paquetes propios del juego (`RAGIDLE_*`) de `Paquetes.kt` contra los de la copia: uno con otro número o que ya no está rompe la
  conexión, y sale primero;
- de las acciones, los tipos de mensaje y los paquetes nuevos o quitados, en qué archivos de la app se usan;
- si cambió el código del motor (`wiki/motor.js`), las mecánicas que entraron y salieron. Son sus textos en prosa: la descripción de
  cada una y su archivo del juego, sin números de línea. La rama de la copia guarda un solo commit, así que los de la última adaptación
  quedan en `herramientas/adaptacion/motor-textos.json`.

Con `--bajar` baja la copia. Con `--aplicar` corre las tres herramientas de siempre y, si cambió la traducción, los casos del catálogo;
resume lo que cambió en `juego.json`, con los nombres. Con `--pruebas` corre el núcleo y lista las que fallan. Con `--informe` deja todo
en Markdown, para el PR. Con `--marcar` deja la copia como adaptada. Sale con 0 si no hay nada que adaptar, 3 si hay, 4 si fallan
pruebas y 1 si algo no se pudo.

**2. La sesión automática** (`CLAUDE.md`, «La sesión automática»).
- Una tarea programada de Claude despierta cada 6 h, a las :47 de 1, 7, 13 y 19 UTC (1 h y media después de la copia), la sesión
  «RO Idle · la app al día con el juego». Es una sesión de Claude Code con este repositorio, y siempre la misma. Una sesión nueva en
  cada corrida no servía: la que abre la tarea no trae el repositorio (probado el 18-dic: sin clon, y `gh` le responde 403).
- Corre la herramienta. Si no hay nada, termina sin tocar nada.
- Si hay algo:
  - en una rama `claude/adaptar-…` (o en la del PR que siga abierto), pasa los datos y corrige las pruebas que fijan números;
  - lee lo nuevo y adapta la app a las reglas que imita;
  - marca la copia, escribe su sección aquí, espera «Pruebas» y abre un PR a `main`.
- Un sistema nuevo que la app podría usar lo propone en el PR. Nunca hace push a `main` ni a `version-1` ni mergea: lo publica Angel al
  aprobarlo.

**3. La primera adaptación, hecha con la herramienta: el motor 278 y la 1.1.19.**
- `juego.json`:
  - el motor del contenido 278 (rev e20410f98f);
  - las cinco balas de elemento (de Fuego, Relámpago, de hielo, Venenosa y cegadora) vuelven a depender del arma en el motor, como
    antes del 276: su efecto no se suma.

  Monstruos, mapas, botín, habilidades, pesos y tiendas, sin cambios.
- La traducción del juego (`catalogo-es.json`): 165 textos y 26 modelos nuevos. La Costurera y sus Hilos de Seda, los disfraces de la
  Edición Navidad 2026, el Fragmento de Catalizador de Runa (20 y zeny por un Catalizador), las estrellas del Álbum, el aviso de la
  venta («incluye 3 consumibles que usa tu Bot») y el del efecto que todavía dura. Los casos de `CatalogoOficialV242Test`, armados de
  nuevo.
- La 1.1.19 no cambia nada que la app decida.
  - **Morir en la Torre sin Fin ya no cuesta EXP.** La app no decidía subir por eso: sube con las entradas gratis que da la ventana.
  - **Salir a mitad de la subida saca de la corrida.** La app solo sale al terminar o si el grupo se traba (30 min sin pasar el piso).
  - **La comida, las latas y las pociones de buff siguen después de morir, y el juego rechaza un objeto si su efecto ya está.** La
    comida la come el bot del juego. La app usa sus objetos de EXP solo si no ve su bono puesto, y si el juego no los usa, espera
    30 min (6 h la segunda vez): el rechazo no gasta nada.
  - **«Marcar todo» de la venta ya no marca lo que usa el Bot.** La app arma su propia lista de venta.

**4. Si el plan de un personaje no se puede calcular** (`Autopiloto.planDe`): ese personaje sigue con la tasa de antes (1 zeny =
10 EXP) y el registro lo dice una vez por error. En la v1.272 un error ahí cancelaba la vuelta entera del autopiloto (sin mapa
elegido).

### Lo que queda

- **La Costurera** (nueva en la 1.1.19, en Prontera): disfraces a cambio de Hilos de Seda (1 por día, al matar 500 monstruos de tu
  nivel y juntar 300 materiales; el bot cuenta), Retazos y zeny. Los Hilos se recogen hablando con ella. La app no la usa: el Álbum de
  Fantasias no da atributos (solo puntos de colección), así que queda como propuesta.
- **El Fragmento de Catalizador de Runa**: cae cazando, y 20 más zeny se cambian por un Catalizador de Runa. La app no lo cambia sola.
  Las runas las decide Angel (Fase 3 del plan).
- **El aviso «el efecto todavía dura N min»**: con él, la app podría esperar justo lo que falta en vez de 30 min o 6 h. Falta ver en
  vivo cómo lo manda el servidor (no está en el cliente).
- La sesión automática es una tarea programada de la cuenta, no del repositorio. Cada corrida le llega a la misma sesión: no hay que
  archivarla ni borrarla. Se cambia o se para desde la app de Claude o pidiéndolo en una sesión.

### Comprobar en vivo

- En Actividad o en el registro, la próxima vez que se use un objeto de EXP con el bono ya puesto, el texto del juego: «El efecto de …
  todavía dura … Úsalo de nuevo cuando termine.».
- En GitHub, cuando el juego saque la próxima nota de parche: un PR `v1.NNN: …` desde una rama `claude/adaptar-…`, con el informe y
  «Pruebas» en verde. Si no hubo cambios, ningún PR.

### Comprobado

- `python3 -I herramientas/adaptar.py` con la copia del 18-dic:
  - antes de adaptar: lo nuevo del 17-dic (la Costurera, sus acciones y tipos que la app no usa), la nota 1.1.19 entera, el motor 278 y
    el código del motor;
  - después de `--marcar`: «Nada que adaptar» (sale con 0).
- Con una copia falsa, los avisos de la herramienta:
  - un paquete con otro número y uno quitado (los dos usados por la app);
  - acciones quitadas que la app usa;
  - una nota nueva;
  - una mecánica del motor que entra y otra que sale.
- `AdaptacionV273Test` (núcleo, 3 pruebas):
  - la copia marcada es la de los datos de la app (motor y textos del motor);
  - las balas del 278;
  - lo nuevo que manda el servidor, como en el juego en español.
- `BalanceV206Test`, con el contenido 278.
- El núcleo entero: 217 archivos de prueba, 1.276 pruebas, todas bien. La app, en «Pruebas»: compila, sus pruebas y las capturas
  bien, y el APK final se arma.
- La primera corrida de la sesión automática (18-dic, 06:35 UTC): se puso al día con `main`, «Nada que adaptar» y terminó sin tocar
  nada; `gh` le responde.

## Lo del grupo, también por su cuenta (v1.274, 18-dic-2026)

**Pedido** (Angel): «También adapta toda la aplicación, hay muchas opciones para el grupo y ahora ya no solo es grupo si no también
individual, revisa todo».

### Lo que pasaba

Desde la v1.269, quien juega por su cuenta (todos con «Cada uno por su cuenta», o el acompañante marcado «Por su cuenta») elige su mapa,
hace sus misiones con su piloto, su prueba de clase y sus cursos del Eden, mejora su equipo y va solo a la tienda. Lo demás seguía siendo
solo del grupo:
- **El Pase de Batalla, «Farmear cartas del álbum» y «Farmear el equipo»** eran del piloto de la principal y tomaban solo a los que van
  con ella. Quien juega por su cuenta no hacía su pase, no buscaba las cartas que le faltan a su cuenta ni las piezas de su build. Con
  «Cada uno por su cuenta», solo la principal hacía lo suyo.
- En la ficha de quien juega por su cuenta, el pase decía «El grupo caza X para el pase»: lo que cazaba el grupo de la principal, sin él.
- Los textos de Ajustes hablaban solo del grupo: «Pase de Batalla en grupo», «de todos tus personajes conectados».
- **La Torre sin Fin** necesita a los 4 en un grupo. Con «Cada uno por su cuenta» no subía, y debajo del interruptor decía «todavía nada
  en esta sesión», como si fuera a subir.
- El panel «Grupo» de Más ajustes decía «● APAGADO» con «Cada uno por su cuenta», como si no se conectaran.
- **El mapa que fijas** (a la principal, o a quien juega por su cuenta) vivía en memoria: se perdía al cerrar la app.
- **El plan a largo plazo** de cada uno (v1.272) solo salía en el informe.

### Qué cambia

**1. Lo suyo, para quien juega por su cuenta** (`CazaPorSuCuenta`, nuevo en el núcleo). Con los mismos interruptores que el grupo y en
el mismo orden que la principal con su grupo: primero sus piezas, después sus cartas, después su pase. Él solo y con sus números: su
luchador, sus habilidades, sus pociones, su zeny y el peso que le queda.
- **Su equipo** («Farmear el equipo»): las piezas de su build que caen de monstruos (con «Lo que rinda más», también lo de fuera de la
  build que rinde claramente más). Usa `PlanDeFarmeo` con él solo, como un grupo de uno que ataca: el mapa de su nivel donde más le caen
  sin riesgo, al menos una cada 5 h.
  - Tiene su propio tope por día (el mismo de «Farmear el equipo», cada uno el suyo). Cuenta el tiempo en ese mapa.
  - Usa su Goma de Mascar solo buscando sus piezas en ese mapa: lo que cae es suyo.
- **Sus cartas** («Farmear cartas del álbum»): las comunes del Álbum que le faltan a su cuenta (ni registradas ni en su mochila). Busca la
  que más le cae por hora a él solo, en un mapa de su nivel sin riesgo. No cambia de carta salvo que otra le caiga al menos 1,5 veces
  más rápido.
- **Su pase** («Misiones del Pase de Batalla»): sus misiones de cazar que suman XP. Sigue con el mismo monstruo mientras le falte, en el
  mapa de su nivel donde más rápido lo mata sin riesgo, si le conviene.
  - Si cazarlo ahí vale menos del 40 % de su mejor mapa (la EXP y el zeny, a lo que vale el zeny en su plan), lo deja 1 h.
  - Sin un mapa donde lo cace solo sin riesgo, lo deja 6 h.
  - Con 20 min en ese mapa sin que avance su misión, lo deja 6 h.
- **Cómo lo caza:** como lo de su piloto de misiones. Va al mapa con la config de quien caza solo, ignorando a los demás monstruos (los
  agresivos que vence, no: v1.271). Al terminar vuelve a su mapa y a lo que ignoraba. Si pide el viaje 3 veces y no llega, deja ese
  mapa 6 h. Si muere 2 veces en una hora ahí, igual que en su mapa.
- **Qué va antes:** su prueba de clase, la misión de su piloto y la tienda. Mientras tanto lo suyo espera, sin gastar la Goma ni contar
  el tope. El mapa que le fijas también va antes: lo suyo espera hasta que lo sueltes. Lo suyo va antes que su mapa.
- **Cuándo se elige:** aparte, en el hilo de su elección de mapa. Cada 15 min, al subir de nivel, al terminar lo de antes, al cambiar un
  interruptor y con misiones nuevas en su pase. Cada segundo se mira si lo de ahora sigue: terminó la misión, le cayó la carta, se acabó
  el tope, apagaste el interruptor.
- **Lo dice:**
  - en su ficha, «AHORA · POR SU EQUIPO», «POR UNA CARTA» o «POR SU PASE», con qué busca y cada cuánto le cae;
  - en la lista, «Por su pase en …», «Por una carta en …» o «Por su equipo en …»;
  - con los interruptores encendidos y nada que cazar, por qué: «Cartas: ya no le falta ninguna carta común. Pase: no le quedan
    misiones de cazar que sumen XP.»;
  - en el registro, con su nombre y la etiqueta de cada interruptor («[Ana] Pase: caza Poring en … (por su cuenta)»). En Ajustes, lo
    último de cada interruptor dice quién.

**2. El pase en la ficha.** Quien juega por su cuenta: «Caza X para su pase», con lo suyo. La principal sin nadie en su grupo, también
«Caza X para su pase».

**3. El mapa fijado se recuerda al cerrar la app.**
- **La principal:** se guarda al fijarlo o soltarlo, con su nombre y el objeto que buscaba ahí. Al conectar con la misma principal sigue
  fijado y, si no está ahí, va. El registro lo dice: «Mapa: sigue fijado … (lo fijaste antes de cerrar la app)».
- **Quien juega por su cuenta:** se guarda en su ranura. Se olvida al cambiar la cuenta o el personaje de la ranura.

**4. El plan a largo plazo de cada uno, en su ficha** (Build › «Su plan al 99»; `PlanALargoPlazo.ficha`). Lo que vale su zeny en EXP, lo
que tarda al 99 y lo que espera zeny:
- con «Comprar y refinar equipo», las horas con lo que la app compra y refina por el camino;
- sin eso, las horas a su ritmo de ahora.

Sale para la principal, los del grupo y los que juegan por su cuenta.

**5. Los textos, para los dos modos.**
- «Pase de Batalla en grupo» pasa a «Misiones del Pase de Batalla».
- La ayuda del modo, del pase, de las cartas, de «Farmear el equipo» y de la Torre explican el grupo y a quien juega por su cuenta.
- «Cómo juegan tus cuentas» › «Cada uno por su cuenta» y el control «Por su cuenta» dicen que también hace su pase, sus cartas y su
  equipo, y que así la Torre no sube.
- Debajo de «Subir la Torre sin Fin», por qué no sube sin el grupo de 4: cada uno juega por su cuenta, solo se conecta la principal, o
  quién juega por su cuenta.
- El panel «Grupo» de Más ajustes dice el modo: «● JUNTOS EN GRUPO», «● CADA UNO POR SU CUENTA» o «● SOLO LA PRINCIPAL».

### Lo que queda

- **La Torre sin Fin con «Cada uno por su cuenta»:** necesita el grupo de 4. Se podría juntar a los 4 en un grupo solo para subir y
  después volver cada uno a lo suyo. Queda como propuesta.
- **El modo del autopiloto es uno para todos:** quien juega por su cuenta usa el mismo («Automático», «Me pregunta» o apagado). Un modo
  por personaje, como propuesta.
- Lo suyo (equipo, cartas, pase) no depende del modo, como el pase y las cartas de la principal: con «Me pregunta» también lo hace.
- El pase de la principal sigue mandando sobre su mapa fijado, como antes. El de quien juega por su cuenta, no: su mapa fijado manda.
- Quien juega por su cuenta no usa «Cada uno en su zona» (es del grupo): busca sus piezas siempre solo.

### Comprobar en vivo

- Con «Cada uno por su cuenta» y «Misiones del Pase de Batalla»: cada acompañante va a cazar lo de su pase («AHORA · POR SU PASE»), el
  registro dice «[…] Pase: caza … (por su cuenta)» y al terminar vuelve a su mapa.
- Con «Farmear cartas del álbum»: la carta que le falta a su cuenta. Con «Farmear el equipo»: sus piezas, la Goma de Mascar al llegar y
  el tope del día de cada uno.
- Fijar un mapa a la principal y a uno por su cuenta, cerrar la app y volver a abrirla: siguen fijados.
- Ajustes › Lo que hace solo: «Misiones del Pase de Batalla», la ayuda nueva, y debajo de la Torre por qué no sube.
- La ficha de cada uno: «Su plan al 99» en Build.

### Comprobado

- `CazaPorSuCuentaV274Test` (núcleo, 8 pruebas):
  - con todo apagado no caza nada;
  - sus piezas van primero (las Sandalias [1] del Caballero de nivel 70, una cada 19 min en Monte Mjolnir); sin tope, sus cartas; con
    las Sandalias en la mochila, por qué no;
  - la carta que más le cae, y que no cambia salvo 1,5 veces más rápido;
  - el pase: el que más compensa, el que no compensa (1 h), el que no tiene mapa seguro (6 h), el borde del 40 % y los mapas dejados;
  - sigue con el mismo monstruo mientras le falte;
  - el orden y el motivo de los tres juntos;
  - 20 min sin avance en su mapa;
  - el plan de cada uno en su ficha.
- `AppRealTest`: las líneas nuevas del registro caen en su interruptor.
- El núcleo entero: 218 archivos de prueba, 1.284 pruebas, todas bien.
- La app, en «Pruebas»: compila, sus pruebas y las capturas bien, y el APK final se arma.

## Las misiones que el piloto toma solo (v1.275, 18-dic-2026)

**Pedido** (Angel): «En las misiones automáticas, solo hace la historia, faltan las de la jornada, tablero entre otras...» y «Al terminar
haz merge». Es la decisión 6 del plan («Misiones que el piloto toma solo», pendiente desde la v1.214).

### Lo que pasaba

- El piloto de misiones solo hacía lo que tenía en su cola: lo que le ponías con «Hacer», una por una, y la Historia con «Hacer la
  Historia». Solos iban únicamente los cursos del Eden y la prueba de clase.
- Del Tablón (el Quadro del juego) la app solo recibía los contratos listos; nunca aceptaba uno nuevo. «Subir con el Tablón», en el
  juego, acepta solo el contrato siguiente que coincide con el mapa del Bot.
- La Jornada de Midgard no tiene «aceptar» ni «recibir»: el juego la paga al completarla («… completado: la Jornada pagó la
  recompensa.»). La app la «recibía» igual; el servidor lo rechazaba y la app volvía a pedirlo a los 30 min, 1 h… hasta cada 6 h. Con
  «Hacer» en una tarjeta de la Jornada, el piloto la quería aceptar y se quedaba esperando.
- Un contrato entregado vuelve en el juego como «Entregado», con «Aceptar de nuevo». El piloto lo aceptaba otra vez, sin fin: el que
  elegías con «Hacer» no salía nunca de su cola.

### Qué cambia

**1. El piloto toma solo lo que puede hacer** (`PlanDeMisiones`, cada 15 s, detrás de lo que elegiste tú):
- el paso del Prólogo, en su orden, y el de la Historia (comparten un cupo);
- los contratos del Tablón:
  - los que ya están en curso (los aceptaste en el juego o los tomó «Subir con el Tablón»);
  - en los cupos libres (3; 1 en los rangos de un contrato a la vez), los que puede hacer. Primero los que se entregan ya (el encargo, o
    con lo que piden en la mochila) y después los del mapa donde caza;
- una misión de habilidad de su clase a la vez, y las que ya tengas en curso.

«Puede hacer» quiere decir:
- cada objetivo se caza en un mapa que abre para su nivel (con el grupo, para el de menor nivel), o se cumple subiendo de nivel;
- lo que piden entregar ya lo tiene en la mochila o en el almacén, lo vende una tienda o cae en un mapa abierto.

Lo que pide hablar con alguien no lo toma, ni una misión sin objetivos (salvo el encargo del Tablón).

En el registro: «Misiones solas: el contrato «Cazar 30× Zangão» va al piloto de misiones.». De quien juega por su cuenta: «[Ana]
Misiones solas: … va a su piloto de misiones.».

Mientras el piloto caza una misión, él elige el mapa: el farmeo del equipo, las cartas y el pase esperan, como antes con lo que elegías
tú. Con la v1.274, también los de quien juega por su cuenta.

**2. Lo que eliges tú manda.**
- Nunca toma un contrato que abandonaste. El juego tampoco: «Subir con el Tablón no toma este contrato. Usa el botón Retomar…».
- Un contrato que ya entregaste no lo vuelve a tomar hasta la renovación de las 04:00 (hora de Brasilia), como el juego: «Ya entregaste
  este contrato. Puedes aceptarlo de nuevo ahora; Subir con el Tablón vuelve a aceptarlo solo desde la renovación de las 04:00…».
  - Con «Hacer», sí, como «Aceptar de nuevo».
  - Si lo repitiera, el farmeo del equipo, las cartas y el pase, que esperan al piloto, no tendrían turno.
  - Lo que entrega el piloto sale de su cola, también lo que elegiste tú: «Hacer» es aceptar, cazar y entregar una vez.
  - En la ficha, la nota «Ya lo entregaste: con «Hacer», el piloto lo acepta de nuevo; solo no lo repite hasta la renovación…».
- Lo que quitas de su cola («Quitar del piloto», «Detener») no lo vuelve a tomar. Vuelve con «Hacer», o apagando y encendiendo el
  interruptor.
- Si tus misiones están en el estilo «Só itens», no toma la Historia ni el Prólogo. Lo que ya había tomado solo sale de la cola, sin
  cambiar el estilo. Lo que pones tú con «Hacer la Historia» sí pasa a «Aventura completa», como antes (v1.215).
- Si el servidor rechaza algo que tomó solo por el estilo, no lo vuelve a tomar en 10 min. Así no entra y sale de la cola.
- Lo que tomó solo y ya no se puede aceptar sale de la cola: otro contrato llenó el cupo, o llegó un rechazo. En el registro:
  «Misiones solas: dejo «…» (ya no se puede aceptar).». Lo aceptado sigue hasta entregarlo.
- «Misiones terminadas» avisa solo de lo que elegiste tú.

**3. El interruptor «Hacer las misiones solas»** (Ajustes › Lo que hace solo). Viene encendido y va con «Todo automático».
- Apagado, lo que tomó solo sale de cada piloto: «Misiones solas: apagado; saco de la cola del piloto lo que había tomado solo (N).».
- Lo que elegiste tú, los cursos del Eden y la prueba de clase siguen.

**4. Los acompañantes.**
- **Con el grupo:** como antes, hacen lo mismo que la principal, de lo que ellos también tienen. Lo que la principal tomó sola también
  cuenta como tomado solo para ellos: con su Historia en «Só itens», no la siguen. Lo que les quitas de su piloto ya no vuelve a los
  5 s.
- **Por su cuenta:** su piloto toma lo suyo, con su nivel, su mochila y su mapa (el almacén no). Con su prueba de clase pendiente, no
  toma nada nuevo.
- **La principal en el grupo de otro líder** (él decide el mapa): solo toma el Prólogo y la Historia. Lo que tomó sola no la saca del
  grupo, como los cursos del Eden.

**5. La Jornada de Midgard, como en el juego.**
- No se acepta ni se recibe: avanza sola con cada monstruo que cazas en su mapa, y el juego la paga al completarla. La app ya no la
  recibe, así que no hay más pedidos rechazados.
- El piloto no la toma solo. Hay una por monstruo de cada mapa, y no dejaría turno al pase, a las cartas ni al autopiloto. El
  autopiloto ya elige el mapa sumando lo que paga la Jornada (v1.185).
- Con «Hacer» en una de la Jornada, el piloto va a cazarla a su mapa sin aceptarla. Solo cuenta ahí, así que no busca otro mapa donde
  viva el monstruo.
  - Si su mapa no abre para su nivel, espera.
  - Si está bloqueada, dice que «se abre cuando eliges una profesión».
  - Completa, sale de la cola sin entregarla.
- En la ficha:
  - en curso, la nota «Avanza sola: cuenta cada monstruo que caces en …»;
  - completa, «Completa: el juego la paga solo.», sin botón «Entregar»;
  - en «Para empezar» va al final, porque son muchas.

**6. El Quadro con su nombre del juego en español: «Tablón».** Antes era «Tablero» y «faixa». Cambian:
- la etiqueta de las misiones;
- el registro: «Tablón: recibo el contrato «…».»;
- los motivos de rechazo: «ya tienes el máximo de contratos del Tablón en curso» y «este rango del Tablón acepta un contrato a la vez».

**7. Los rangos de un contrato a la vez** (`simultaneidade: "uma"` del Tablón) tienen un cupo, aunque el Tablón diga 3. Si no, el piloto
ponía tres contratos en su cola y el servidor rechazaba dos.

### Lo que queda

- Los acompañantes que van con el grupo solo toman las misiones de habilidad que también tiene la principal.
- Las misiones de arma, las de Taekwon y los eventos no los toma solo. Las de arma no se aceptan desde la ventana, y los eventos los
  recoge la app.
- Con «Subir con el Tablón» encendido en el juego, el juego y la app aceptan contratos a la vez y comparten los cupos.
- Lo que quitaste se olvida al reiniciar la app. La cola del piloto también vive en memoria.

### Comprobar en vivo

- En Actividad:
  - «Misiones solas: la Historia: «…» va al piloto de misiones.»;
  - «Misiones solas: el contrato «Cazar …» va al piloto de misiones.» y después «Aceptando «Cazar …»».
- En el juego, el Tablón con los contratos que aceptó la app («Contratos en uso»).
- La Jornada: el registro ya no dice «Jornada de Midgard: recibo …» ni su rechazo, y el juego avisa «… completado: la Jornada pagó la
  recompensa.».
- En Ajustes › Lo que hace solo, «Hacer las misiones solas» con lo último que hizo.

### Comprobado

- `MisionesSolasV275Test` (núcleo, 11 pruebas):
  - el plan toma el Prólogo, la Historia, el contrato en curso, los de los cupos libres (el encargo y el del mapa primero) y una misión
    de habilidad;
  - no toma el contrato abandonado, el de un mapa cerrado ni el que ya no cabe;
  - el contrato entregado: no lo toma solo; el que entrega el piloto sale de la cola (el tuyo también, una vez); con «Hacer», lo acepta
    de nuevo;
  - con «Só itens» no toma la Historia ni el Prólogo; la que tomó solo sale sin pedir «Aventura completa», y la tuya sí lo pide;
  - un rechazo por el estilo no la hace entrar y salir de la cola;
  - lo que quitas no vuelve, lo que pides deja de ser de las tomadas solas, y «Detener» vacía la cola;
  - suelta lo que ya no se puede aceptar y sigue con lo aceptado;
  - una misión de habilidad a la vez, y las que ya están en curso;
  - el rango de un contrato a la vez;
  - qué puede hacer: con la mochila, el almacén, una tienda, un mapa abierto, subiendo de nivel; sin objetivos, solo el encargo;
  - la Jornada se caza en su mapa sin aceptarla, completa sale de la cola y ya no se recibe; bloqueada o con su mapa cerrado, espera.
- `TodasLasMisionesTest`: lo que se hace solo ya no recibe la Jornada; los textos del Tablón.
- El núcleo entero, con la v1.274 de `main` mezclada: 220 clases de prueba, 1.295 pruebas, todas bien.
- La app, en «Pruebas» (con la v1.274 mezclada): compila, sus pruebas (pantallas y Robolectric) y las capturas bien, y el APK final se
  arma. `AppRealTest`: el interruptor nuevo, de qué interruptor es cada línea del registro y la etiqueta «Tablón».

## Todas las misiones que puede hacer, solas (v1.276, 18-dic-2026)

**Pedido** (Angel), después de la v1.275: «Sigue sin hacerlas, debo seleccionar una por una...».

### Lo que pasaba

- La v1.275 tomaba solos el Prólogo, la Historia, los contratos nuevos del Tablón y una misión de habilidad. Lo demás seguía con «Hacer»,
  de a una:
  - la Jornada de Midgard: decenas de misiones, una por monstruo de cada mapa, cada tarjeta con su «Hacer» (arriba las empezadas, y en
    «Para empezar» las demás);
  - los contratos que ya entregaste: en el rango 26–40 el juego deja aceptarlos de nuevo enseguida, pero el piloto esperaba a la
    renovación de las 04:00;
  - las demás misiones de habilidad y las páginas del Álbum de Memorias aceptadas.
- La Jornada no podía entrar a la cola como lo demás: siempre hay Jornada que hacer, y el Pase de Batalla, las cartas y el farmeo del
  equipo, que esperan al piloto, no tendrían turno nunca.

### Qué cambia

**1. El piloto de misiones tiene dos niveles** (`PilotoDeMisiones.relleno`, `PlanDeMisiones`).
- Primero, lo de siempre:
  - lo que eliges con «Hacer», el Prólogo y la Historia;
  - los contratos del Tablón que nunca entregaste y los que están en curso;
  - los cursos del Eden y la prueba de clase.
- Ahora también va en ese primer nivel:
  - todas las misiones de habilidad que puede hacer (las que están en curso primero; el piloto las hace de a una, en orden);
  - las páginas del Álbum de Memorias que ya aceptó (la app las acepta cuando caen y las entrega; el piloto caza lo que piden).
- Después, «de relleno», cuando ya no le queda nada de lo anterior que cazar:
  - la Jornada de Midgard, un mapa a la vez: todas las de ese mapa juntas (el bot caza a la vez a todos los monstruos que faltan ahí);
  - sin Jornada que hacer, los contratos de cazar que ya entregaste y el juego deja aceptar de nuevo, hasta llenar las vagas. Solo si
    no queda un contrato nuevo por tomar: esos van primero.
- Lo de relleno cede: mientras el Pase de Batalla, las cartas del álbum o el farmeo del equipo cazan, espera. La tarjeta del piloto dice
  por qué: «2 misiones de la Jornada y 1 contrato del Tablón esperan: primero el Pase de Batalla.».
  - El primer nivel sigue mandando como antes: el pase, las cartas y el farmeo lo esperan.
  - El autopiloto espera a los dos: mientras el piloto caza algo, no cambia el mapa.
- Los contratos de entregar objetos ya entregados no se repiten solos: gastarían lo tuyo. Tampoco los encargos («Llevar el encargo»).

**2. La Jornada: qué mapa.**
- Sigue con el mapa que ya está haciendo. Si no, el mapa donde caza, si le falta algo ahí. Si no, el de más nivel de los que abren para
  su nivel y se cazan sin riesgo: más EXP cazando y un premio mayor (600, 3.000 o 9.000 de EXP de base según el nivel del mapa).
- «Sin riesgo» lo dice el motor de caza, con el grupo si va con ella, como el pase: «con pociones» como mucho.
- No toma:
  - las de los MVP (el bot no los ataca);
  - las de un mapa o un monstruo que el catálogo no tiene: esas siguen en «Para empezar» con «Hacer»;
  - las bloqueadas (antes de elegir profesión); si una se bloquea, sale de la cola.
- En su mapa caza a todos los monstruos de la Jornada que faltan ahí. Antes cazaba solo el de la misión que tocaba.
- En Actividad, una línea por mapa: «Misiones solas: la Jornada en Mjolnir 06 (2 misiones) va al piloto de misiones; la hace cuando no hay
  otra cosa que cazar (el pase, las cartas y el farmeo del equipo van antes).».

**3. Si un mapa de relleno no va, lo deja 6 h** y sigue con otro (`vetarRelleno`).
- 2 muertes en una hora haciendo lo de relleno, tuyas o del grupo: «Piloto: moriste 2 veces en una hora en … haciendo lo de relleno (la
  Jornada, un contrato repetido); dejo ese mapa 6 h y sigo en otro.».
  - Con lo demás, a la tercera muerte se pausa el piloto, como antes.
- 30 min en su mapa sin que avance nada (un monstruo que no aparece, uno que el bot no ataca): «Piloto: 30 min cazando en … sin que
  avance; dejo ese mapa 6 h y sigo con lo demás.».
- Un contrato repetido ya aceptado en ese mapa sigue en la cola, esperando: «… queda para más tarde (ahí no avanzaba o moriste).».

**4. Lo que eliges tú manda.**
- «Hacer» en algo de relleno lo pasa adelante, como lo demás que eliges.
- Lo que quitas de su cola no vuelve, y «Detener» vacía la cola, también lo de relleno (como en la v1.275).

**5. En la ficha, Misiones.**
- «Para empezar» muestra solo lo que necesita algo tuyo:
  - hablar con un NPC, un contrato abandonado, los de entregar objetos que ya entregaste;
  - lo que todavía no puede hacer, lo que quitaste, la Jornada de los MVP.
- Lo que el piloto hace solo ya no sale ahí con «Hacer».
- La Jornada empezada que no está en su cola ya no sale arriba, una tarjeta por misión. En su lugar, una línea debajo del piloto: «La
  Jornada de Midgard: faltan 12 misiones en 5 mapas. El piloto las hace solo, un mapa a la vez, cuando no hay otra cosa que cazar.».
- Notas nuevas:
  - la Jornada: «Avanza sola: cuenta cada monstruo que caces en …; el piloto la hace solo cuando le toque a ese mapa (con «Hacer», ya).»;
  - el contrato entregado: «Ya lo entregaste: el piloto lo repite solo cuando no le queda Jornada que hacer; con «Hacer», lo acepta de
    nuevo ya.».
- Con «Hacer las misiones solas» apagado, o con la principal en el grupo de otro líder, todo queda como en la v1.275.

**6. Los acompañantes.**
- **Por su cuenta:** su piloto hace lo mismo con lo suyo: su nivel, su mochila, su mapa, y el riesgo con el motor de caza para él.
  - Cede a su farmeo del equipo, sus cartas y su pase.
  - A 2 muertes en una hora haciendo lo de relleno, deja ese mapa 6 h; no se pausa.
- **Con el grupo:** siguen el primer nivel de la principal, como antes; su relleno no. El grupo va con ella a su mapa de la Jornada, y
  ahí avanza la de todos: en el juego, lo que mata el grupo en ese mapa cuenta para cada uno.

### Lo que queda (para Angel)

- Los acompañantes con el grupo avanzan su Jornada solo en los mapas de la Jornada de la principal.
- Si las cartas del álbum siempre tienen algo que cazar, lo de relleno espera siempre; la tarjeta del piloto dice por qué. Si prefieres que
  la Jornada vaya antes que las cartas, se cambia.
- Lo que quitaste y los mapas dejados 6 h se olvidan al reiniciar la app.

### Comprobar en vivo

- En Actividad:
  - «Misiones solas: la misión de habilidad «…» va al piloto de misiones.»;
  - «Misiones solas: la Jornada en … (N misiones) va al piloto de misiones; la hace cuando no hay otra cosa que cazar…»;
  - con todo lo demás hecho, el piloto en el mapa de la Jornada.
- En la ficha:
  - «Para empezar» corto, sin la Jornada ni los contratos que hace solo;
  - debajo del piloto, «La Jornada de Midgard: faltan …».
- Con el pase cazando: la tarjeta del piloto dice «… esperan: primero el Pase de Batalla.».

### Comprobado

- `MisionesSolasV276Test` (núcleo, 10 pruebas):
  - la Jornada de un mapa a la vez: donde caza; en la ciudad, el de más nivel que abre; con riesgo, otro; sin el MVP; sigue con el mapa
    que tiene; sin nivel, nada; lo que quitaste no vuelve; cuántas faltan;
  - caza en su mapa a todos los que faltan;
  - los dos niveles: lo de relleno va detrás, «Hacer» lo pasa adelante, espera de un NPC, `decidirCada` sin relleno;
  - cede al pase con su texto, y los estados del piloto (`ocupado`, `activo`, `soloEspera`, `enRelleno`);
  - la muerte deja el mapa 6 h y el contrato repetido aceptado espera con su texto;
  - 30 min sin avanzar deja el mapa y avisa;
  - los contratos repetidos: solo sin Jornada ni contrato nuevo, los de cazar, en las vagas libres; sueltos si el juego ya no los deja
    aceptar;
  - las páginas del Álbum aceptadas;
  - lo que hace solo no sale para empezar (y la Jornada de un mapa o un monstruo que el catálogo no tiene, sí);
  - la Jornada bloqueada sale de la cola y «Detener» la vacía.
- `MisionesSolasV275Test`, al día: todas las misiones de habilidad, el contrato entregado vuelve de relleno, la Jornada de relleno.
- El núcleo entero: 221 clases de prueba, 1.305 pruebas, todas bien.
- La demo de la ficha (capturas) con la línea de la Jornada debajo del piloto.
- La app, en «Pruebas»: compila, pasan sus pruebas (pantallas y Robolectric) y las capturas, y el APK final se arma.

## Las cartas, aparte de las misiones (v1.277, 18-dic-2026)

**Pedido** (Angel), a la pregunta de la v1.276 («Si prefieres que la Jornada vaya antes que las cartas, se cambia»): «Las cartas deben ser
aparte, no en misiones».

### Lo que pasaba

- La caza de la principal con su grupo iba en este orden:
  1. el farmeo del equipo, con su tope por día;
  2. las cartas del álbum;
  3. el Pase de Batalla;
  4. cuando nada de eso cazaba, lo de relleno del piloto de misiones (la Jornada de Midgard, los contratos que se repiten).
- Casi siempre falta alguna carta común del Álbum. Con «Farmear cartas del álbum» encendido, las cartas cazaban casi siempre:
  - el pase y la Jornada no tenían turno;
  - la tarjeta del piloto decía «… esperan: primero las cartas del álbum.».
- Los acompañantes por su cuenta, igual: su equipo, sus cartas y su pase, y lo de relleno de su piloto cedía a los tres.

### Qué cambia

**1. El orden nuevo** (`ServicioCaza.pasear`, `CazaPorSuCuenta.Tipo.antesQueElRelleno`):
1. lo que el piloto de misiones caza de su primer nivel: lo que eliges con «Hacer», el Prólogo y la Historia, los contratos nuevos, las
   misiones de habilidad, las páginas del Álbum. Lo demás lo espera, como antes;
2. el farmeo del equipo, con su tope por día;
3. el Pase de Batalla;
4. lo de relleno del piloto de misiones: la Jornada y los contratos que se repiten;
5. las cartas del álbum, aparte de las misiones: cuando ni el pase ni el piloto de misiones tienen nada que cazar;
6. el autopiloto.

**2. Las cartas esperan al piloto de misiones** (`cartasEsperanAlPiloto`).
- Mientras el piloto caza algo, también lo de relleno, las cartas no buscan.
  - En el panel del Pase de Batalla: «Ahora, cartas del álbum: Las misiones van antes: sigo cuando el piloto de misiones no tenga nada
    que cazar.».
- Si cazaban una carta cuando al piloto le toca lo de relleno, la dejan: el piloto se queda con el mapa y con lo que ignorabas.
  - En Actividad, una vez: «Cartas: dejo Carta … por ahora: las misiones van antes (el piloto de misiones caza la Jornada o un contrato
    que se repite); sigo cuando no tenga nada que cazar.».
  - Si no cazaban ninguna: «Cartas: espero: …».
- Lo de relleno ya no les cede el mapa. Al pase y al farmeo del equipo sí, como en la v1.276. La tarjeta del piloto ya no dice «primero
  las cartas del álbum».

**3. Al entrar, las cartas esperan al pase.**
- El estado del pase llega unos segundos después de entrar. Hasta entonces sale «Pidiendo las misiones del pase…».
- Las cartas lo esperan hasta 2 min: sin esa espera, el grupo iría al mapa de una carta y enseguida al del pase.

**4. «Ahora» y Mapas** (`ControladorUi.misionDelPiloto`).
- Con lo de relleno esperando (cazan el pase o el farmeo del equipo), dicen lo que se caza: «POR EL PASE», «FARMEANDO EQUIPO».
- Antes decían «POR UNA MISIÓN». Lo que espera lo dice la tarjeta del piloto en la ficha.

**5. Los acompañantes por su cuenta** (`CazaPorSuCuenta.elegir`, `ServicioCaza.cazarPorSuCuenta`).
- El mismo orden con lo suyo: su equipo, su pase, lo de relleno de su piloto y, al final, sus cartas.
- Lo de relleno de su piloto cede a su equipo y a su pase. Sus cartas lo esperan.
- Lo suyo se sigue revisando cada 15 min: si le aparece algo del pase, va antes que lo de relleno.
- Sin nada que cazar, el porqué va en ese orden: «Equipo: … Pase: … Cartas: …».

**6. Los textos.**
- «Lo que hace la app» con el orden nuevo: «Farmear cartas del álbum», «Hacer las misiones solas» y «Farmear el equipo».
- Al encender las cartas, en Actividad: «Cartas: farmeo con el grupo las comunes del Álbum que le faltan a alguno, aparte de las misiones:
  cuando ni el pase ni el piloto de misiones tienen nada que cazar.».
- La línea «Cartas: espero …» va con su interruptor en Actividad, como las demás de las cartas.

### Lo que queda (para Angel)

- Mientras al piloto le quede algo de relleno, las cartas esperan, y puede ser mucho tiempo:
  - la Jornada tiene decenas de misiones;
  - en el rango 26–40, los contratos de cazar se pueden aceptar de nuevo enseguida, así que casi siempre hay uno que repetir.
- Si prefieres que las cartas tengan su rato, se cambia. Por ejemplo: los contratos repetidos después de las cartas (la Jornada antes),
  o una hora de cartas cada tanto.

### Comprobar en vivo

- Con el pase y las cartas encendidos: primero el pase («POR EL PASE» en «Ahora»). Las cartas, cuando no queda misión del pase que cazar.
- Con Jornada que hacer:
  - en Actividad, «Cartas: dejo … por ahora: las misiones van antes…» o «Cartas: espero: …»;
  - el piloto en el mapa de la Jornada;
  - en el panel del pase, «Ahora, cartas del álbum: Las misiones van antes…».
- La tarjeta del piloto ya no dice «primero las cartas del álbum». Con el pase cazando:
  - dice «… esperan: primero el Pase de Batalla.»;
  - «Ahora» dice «POR EL PASE», no «POR UNA MISIÓN».
- Un acompañante por su cuenta: su pase antes que sus cartas, y sus cartas esperan a su Jornada.

### Comprobado

- `CartasAparteV277Test` (núcleo, 3 pruebas):
  - qué va antes que lo de relleno: el equipo y el pase sí, las cartas no;
  - por su cuenta: el pase antes que las cartas, las cartas con el pase completo, y el porqué en ese orden;
  - lo de relleno cede al pase y al farmeo del equipo y no a las cartas (`activo`).
- `CazaPorSuCuentaV274Test` y `MisionesSolasV276Test`, al día con el orden nuevo.
- El núcleo entero: 222 clases de prueba, 1.308 pruebas, todas bien.
- La app, en «Pruebas»: compila, pasan sus pruebas (pantallas y Robolectric) y las capturas, y el APK final se arma.

## Lo de cada uno, para todos (v1.278, 18-dic-2026)

**Pedido** (Angel): «Sigue teniendo demasiadas fallas el bot, si activo algunas opciones solo las está aplicando a la principal… Y ahora
también es individual, no solo en grupo, revisa todo el código a detalle».

Se revisó todo lo que hace la app sola, personaje por personaje, en cada caso:
- la principal en la app, a mano o en el navegador;
- los acompañantes con el grupo, por su cuenta, o cazando aparte (su nivel, el mapa cerrado, su prueba de clase).

### Lo que pasaba

- **Los interruptores Pase, Cartas y Farmear el equipo** pasaban solo por la principal. Con ella a mano o en el navegador, encenderlos no
  llegaba a nadie:
  - los acompañantes seguían pidiendo su pase cada 30 min (y no cada minuto);
  - quien juega por su cuenta no volvía a elegir lo suyo hasta su revisión de 15 min.
  «Recalcular ahora» tampoco hacía nada sin ella.
- **El equipo (comprar, el arma, el refino con el plan)** dependía entero de la principal:
  - sin ella cazando en la app, no se calculaba el plan de nadie: ninguno compraba ni se ponía nada;
  - con ella de viaje, muerta, en la tienda, con la config pendiente o probando un canal, esperaban todos, también los que juegan por su
    cuenta en otro mapa;
  - el que caza aparte del grupo (su nivel, el mapa cerrado, su prueba) no tenía plan, y nadie lo tenía mientras el grupo del juego no se
    formaba;
  - la ficha de cada uno decía «Por su cuenta: su equipo», pero no era así.
- **«En el grupo de otro líder»** frenaba el almacén, la forja y las compras de todos, no solo de la principal. Y sin la principal
  conectada en la app, cualquier líder escrito, aunque fuera ella misma, la dejaba así.
- **«Hacer las misiones solas»** (v1.275, v1.276): los acompañantes del grupo solo copiaban lo de la principal. Su Historia más atrás,
  sus contratos del Tablón, sus misiones de habilidad y sus páginas del Álbum no se hacían.
- **Las plazas:**
  - el «de a uno» durante el pase contaba también a los que juegan por su cuenta y a los que cazan aparte: uno en su plaza en otro mapa
    dejaba a la principal sin la suya;
  - el que va muy por encima de la principal renacida no entraba nunca a la de EXP («voy N niveles arriba») y, si estaba adentro, lo
    sacaban.
- **Lo demás de cada uno:**
  - el bot de un acompañante que quedó apagado se encendía aunque su config no estuviera guardada (la de adentro de la plaza, sin sus
    ignorados). A la principal no le pasaba;
  - con el mapa fijado, quien juega por su cuenta no usaba sus objetos de EXP;
  - en el grupo de otro líder, los del grupo usaban el «mapa por la EXP» de la última vuelta;
  - el viaje de la principal a la tienda arrastraba a los que cazan aparte;
  - con la principal en su plaza, los del grupo sin bolsa común seguían dejando el botín «para que lo recoja tu principal», que no
    estaba;
  - el piloto de misiones de cada acompañante (su cola, su pausa, lo que quitaste) se perdía al cambiar de modo, soltarlo a mano y
    volver, o detener y volver a conectar;
  - con la app arrancada sin la principal (a mano), no se leía el límite de refino que elegiste para cada pieza ni lo medido de cada uno,
    y el piloto de misiones de los acompañantes no sabía dónde cae más cada objeto: eso se ponía solo al arrancar la principal.
- **La pantalla:**
  - lo que pedías en la ficha de un acompañante que se acababa de desconectar le caía a la principal: su build, su límite, «a mano»;
  - los botones de la ficha de un acompañante (build, piloto, misión, tienda, munición, «Ir») decían que sí aunque no estuviera
    conectado;
  - «Ir a cazar aquí» y «Cazar este objeto» con un acompañante que sigue al líder decían «viaja a…» y al rato volvía con el grupo;
  - con quien juega por su cuenta, «Cazar este objeto» lo dejaba moverse enseguida a otro mapa;
  - el arma de premio de un acompañante mandaba a un panel que es solo de la principal.

### Qué cambia

**1. Los interruptores llegan a todos.** Pase, Cartas, Farmear el equipo y «Recalcular ahora» se aplican aunque la principal no esté en
la app:
- los acompañantes piden su pase enseguida (cada minuto mientras está encendido);
- quien juega por su cuenta vuelve a elegir lo suyo;
- todos rehacen su config.

Lo de la principal (terminar su pase o su salida) va solo con ella.

**2. El equipo de cada uno espera solo por lo suyo** (`EquipoDeCadaUno`):
- **Sin la principal cazando en la app** (a mano, el líder en el navegador, reconectando o detenida): cada 3 min se calcula el plan de
  equipo de cada acompañante que caza, como quien caza solo, y lo que vale su zeny. Cada uno sale solo a comprar y vuelve a su mapa. Lo
  de la principal (el mapa, su config, sus compras) no se toca.
- **Quien caza aparte** (por su cuenta, su nivel, el mapa cerrado, su prueba) sale aunque la principal o el grupo estén ocupados. Le basta
  estar libre, con su config confirmada y su bot encendido.
- **Los que van con la principal** esperan a que ella y el grupo estén libres y a estar en su mapa y canal, como antes. En «Progresión»:
  «Ana: espera a que tu principal esté libre (en un mandado, de viaje, muerta o con la config pendiente)».
- **Ponerse algo de la mochila** no espera a nadie (no se mueve).
- **Con la principal ocupada**, en «Automático» el mapa y la config esperan a la vuelta siguiente. El equipo de cada uno, no.
- **Plan para todos los que cazan aparte:** el que se separa del grupo y todos mientras el grupo del juego no se forma tienen su plan (antes
  ninguno). Si el cálculo de la principal no vale porque cambió su contexto, el plan de los acompañantes se queda en su ficha.

**3. En el grupo de otro líder, solo la principal espera.** El almacén y la forja de los acompañantes siguen («Forja: Redingo: estás en el
grupo de otro líder» solo de ella). Sin la principal conectada en la app, no se la cuenta en el grupo de otro (`LoDeCadaUno`).

**4. «Hacer las misiones solas», también con el grupo.** El piloto de cada acompañante del grupo toma lo suyo como el de la principal:
- su paso del Prólogo y de la Historia, sus contratos del Tablón, sus misiones de habilidad y sus páginas del Álbum;
- con el nivel del de menor nivel del grupo (el mapa tiene que abrirles a todos), su mochila y el mapa del grupo;
- lo de cazar lo caza el grupo con el piloto de la principal, como su Historia desde la v1.264;
- lo de relleno (v1.276: la Jornada, los contratos que se repiten) no: su Jornada avanza con lo que caza el grupo y, en su piloto, frenaría
  al pase de la principal como algo del grupo (lo mismo que no se le copia de ella).

En el registro: «[Ana] Misiones solas: el contrato «Cazar 30× Zangão» va a su piloto de misiones (lo caza el grupo).». Lo copiado de la
principal sale con ella. Lo que tomó él no.

**5. Las plazas.**
- Durante el pase, «de a uno» cuenta solo a los que cazan con el grupo. Uno por su cuenta, atrasado, con el mapa cerrado o en su prueba
  sola ni espera ni hace esperar.
- El que va muy por encima de la principal renacida (fuera de los niveles del grupo) entra a la de EXP sin esperar a nadie.

**6. Lo demás de cada uno.**
- El bot de un acompañante que quedó apagado se enciende solo con su config guardada, sin config pendiente y sin probar un canal, como el
  de la principal.
- Los objetos de EXP:
  - de quien juega por su cuenta, en el mapa que le fijaste si tiene un bono que aprovechar;
  - en el grupo de otro líder o sin la principal en la app, los del grupo no usan el «mapa por la EXP» de la última vuelta.
- El viaje de la principal a la tienda no arrastra a los que cazan aparte, salvo el que pides para todos.
- Con la principal en su plaza, los del grupo sin bolsa común recogen lo suyo.
- El piloto de misiones de cada acompañante sigue al reconectarse la misma cuenta y personaje en su ranura (su cola, su pausa, lo que
  quitaste), como el de la principal.
- El límite de refino de cada pieza, lo medido de cada personaje y dónde cae más cada objeto se cargan al arrancar el servicio, con o sin
  la principal.

**7. La pantalla.**
- Lo que pides para un personaje que ya no está («No lo encuentro.») no le cae a otro.
- Los botones de la ficha de un acompañante dicen «No está conectado.» si no está.
- «Ir a cazar aquí» y «Cazar este objeto» con un acompañante que sigue al líder: «Ana va con el grupo de Redingo: lo sigue a su mapa. Para
  mandarlo solo a otro mapa, ponlo «Por su cuenta» en su ficha.».
- Con quien juega por su cuenta, «Cazar este objeto» lo deja ahí media hora, como «Ir a cazar aquí».
- El arma de premio de un acompañante: «Elige el arma de premio en el juego: su piloto la elige solo si una es del tipo de su build.».
- El piloto de un acompañante del grupo con la principal fuera de la app dice por qué espera: «tu principal no se juega en la app y al
  grupo lo lleva el líder; para que haga lo suyo, ponlo «Por su cuenta»».

### Lo que queda (para Angel)

- **La principal y sus plazas con las misiones solas.** Desde la v1.276 lo de relleno (la Jornada, los contratos repetidos) ya no la
  frena, pero con «Hacer las misiones solas» el piloto de la principal casi siempre tiene algo más (la Historia, los contratos nuevos) y,
  mientras tanto, ella no entra a sus plazas: «el piloto de misiones decide el mapa». Los acompañantes sí entran. Propuesta: que vaya como
  con el pase (el tiempo de la plaza es del día; la misión sigue después). ¿La dejo ir?
- **Con el líder en el navegador**, los acompañantes del grupo siguen al líder: no hacen su pase, sus cartas, su farmeo ni sus misiones
  (ahora lo dicen). Propuesta: que, mientras la principal no esté en la app, cada uno haga lo suyo como «Por su cuenta» sin marcarlo.
- **El arma de premio de un acompañante**, desde su ficha (hoy, en el juego, si ninguna es del tipo de su build).
- **El plan de equipo sin la principal** trata a todos como si cazaran solos (reciben los golpes y matan solos): con el grupo del
  navegador, la app no sabe el papel de cada uno.
- **Más trabajo para el piloto de la principal:** lo que el piloto de cada acompañante toma solo lo caza el grupo, así que con varios
  acompañantes el piloto tiene más trabajo y el pase, las cartas y el farmeo esperan más.

### Comprobar en vivo

- **Con la principal a mano o en el navegador** y un acompañante cazando:
  - en Ajustes › Lo que hace solo › Comprar y refinar equipo, «Revisado: …» con sus motivos, o «Última acción: comprar para Ana — …»;
  - en Actividad, «Progresión [Ana]: …».
- **Encender el Pase con la principal a mano:** quien juega por su cuenta pasa a cazar su misión del pase.
- **En el grupo de otro líder:** los acompañantes van al almacén y a la forja; «Forja:» solo dice de la principal «estás en el grupo de
  otro líder».
- **Misiones de los del grupo:** en Actividad, «[Ana] Misiones solas: … va a su piloto de misiones (lo caza el grupo).».
- **Las plazas con el pase:** uno por su cuenta en su plaza ya no deja a la principal sin la suya.

### Comprobado

- `LoDeCadaUnoV278Test` (núcleo, 7 pruebas):
  - quien caza aparte compra con la principal de viaje, en otro grupo o fuera de la app, y espera solo por lo suyo;
  - el del grupo sin la principal en la app sale solo y con ella espera a que esté libre, a estar con ella y al grupo;
  - la principal en el grupo de otro líder se frena ella sola;
  - ponerse algo de la mochila no espera al grupo ni a su bot;
  - «en el grupo de otro líder» solo con la principal conocida y otro nombre;
  - «de a uno a la plaza» solo cuenta a los del grupo;
  - lo que el acompañante tomó solo no sale cuando la principal deja lo suyo.
- El núcleo entero, con la v1.277 de `main` mezclada (las cartas, aparte de las misiones): 223 clases de prueba, 1.315 pruebas, todas bien.
- La app, en «Pruebas» (con la v1.277 de `main` mezclada): compila, pasan sus pruebas (pantallas y Robolectric) y las capturas, y el APK
  final se arma.

## El Peco Peco: las builds de lanza lo aprenden y la app se sube sola (v1.279, 18-dic-2026)

**Pedido** (Angel): «He visto que algunos traen una montura, ¿puedes investigar si se puede implementar el conseguirla y usarla?».
Y después: «Sí, cambia la build del Caballero y mide la del Cruzado». Al Cruzado medido (sin Flagelo del Demonio, o dejarlo a pie) y a
entregarla: «Si».

### Lo que dice el juego

- La única montura es el **Peco Peco**: «no existe la montura universal (SC_ALL_RIDING): el único animal de montura es el Peco Peco»
  (texto del juego). La montan el Caballero, el Cruzado, el Lord Caballero y el Paladín.
- **Conseguirla:** no se alquila ni se compra. Viene con la habilidad **Montar Peco Peco** (Montaria, `KN_RIDING`, nivel máximo 1), que
  pide Aguante 1. El glosario de la wiki: «Ela vem com a habilidade de montaria da classe». Los NPC de alquiler («Alquiler de Peco
  Peco») siguen en Prontera, pero no hacen falta.
- **Usarla:** en la mochila del juego hay un botón «Montar / Desmontar» que sale solo con Montar Peco Peco aprendida (`estadoDoBotao`
  del cliente). «Montar» manda `CZ_RAGIDLE_MONTAR_PECO` (4003, solo el opcode, desde el 01-nov), gratis. «Desmontar» manda
  `CZ_REQ_CARTOFF`, el que ya usaba la app para renacer (v1.200).
- El servidor lo rechaza si no la aprendiste («Necesitas aprender la habilidad Montar Peco Peco…»), si ya vas montado, con una fantasía
  puesta («no se puede montar estando disfrazado») o cuando no deja («No puedes montar ahora»).
- **Lo que hace montado** (motor del juego, `pc_isriding`; ya lo contaba la app desde las v1.240 y v1.243):
  - +1.000 de peso máximo y camina más rápido, como con Aumentar AGI;
  - con lanza, la Maestría de Lanza da 5 por nivel en vez de 4, y al mediano le pega como al grande;
  - Blandir Lanza solo sale montado;
  - pero el golpe tarda un 50 % más. Cada nivel de Maestría de Caballería quita un 10 %: con el 5, igual que a pie.
- Para renacer hay que bajarse (eso ya lo hacía la app sola, v1.200).

### Medido con el motor del juego

Los monstruos por hora con la build de la app, a pie y montado (`simularSustentado`, con el monstruo pegando y Poción Blanca al 50 %).
Montado, con Montar Peco Peco y la Maestría de Caballería que se indica:

| Build y monstruo | Caballería 0 | Caballería 3 | Caballería 5 |
|---|---|---|---|
| Caballero de lanza (Perforar), 85, Archdam (grande) | −8 % | −6 % | +4 % |
| Caballero de lanza, 99, Zakudam (grande) | −5 % | −3 % | +3 % |
| Caballero de lanza, 99, Penomena (mediano) | −7 % | +6 % | +11 % |
| Caballero de lanza, 85, Choco (pequeño) | −17 % | −9 % | 0 % |
| Caballero de Golpe Expansivo (mandoble), 99, Zakudam | −27 % | −21 % | 0 % |
| Caballero de Golpe Expansivo, 99, Penomena | −34 % | −34 % | 0 % |

Con la Maestría de Caballería 5 nunca mata menos que a pie, y con lanza mata hasta un 14 % más (además del peso). Sin ella, casi siempre
mata menos. El Cruzado de lanza, con sus cuentas de puntos, está en el punto 6.

### Lo que pasaba

- La app sabía si ibas montado (el ícono «Riding») y lo contaba en el combate, y se bajaba sola para renacer. Pero nunca se subía.
- Ninguna build de la app aprende Montar Peco Peco. La de lanza del Caballero va «a pie» (v1.156: «la app no alquila el Peco Peco»): sin
  Aguante, no puede aprenderla. La del Cruzado tiene Aguante, pero sus 49 puntos de Cruzado ya están gastados.

### Qué cambia

**1. Se sube sola cuando conviene** (`Montura`, `Sesion.ticMontura`). Con el mismo pedido que el botón «Montar» de la mochila, si:
- sabe Montar Peco Peco;
- y montado no pega más lento (Maestría de Caballería 5), o su bot usa Blandir Lanza, que solo sale montado;
- y el bot está cazando con la conexión estable, fuera de mandados (praça, Torre, Maestro, tienda, refino…) y sin morir ni viajar.

En Actividad: «Peco Peco: me subo (con Maestría de Caballería 5 pega igual de rápido, carga 1.000 más y camina más rápido).» o «Peco
Peco: me subo (su bot usa Blandir Lanza, que solo sale montado; el golpe tarda un 30% más).». Si no sube (el juego no deja), lo pide
otra vez a los 10, 20 y 40 min, y luego cada hora: «Peco Peco: lo pido otra vez…». Si te bajas (en el juego), se vuelve a subir.

Sin la Maestría de Caballería 5 ni Blandir Lanza en su bot no se sube. Si ya vas montado (lo hiciste tú), no te baja.

En Ajustes › Lo que hace solo hay un interruptor nuevo, «Subirse al Peco Peco» (encendido de fábrica; «Todo automático» lo enciende y lo
apaga con los demás). Apagado, no se sube; si ya va montado, sigue montado. En Actividad, sus líneas salen con la etiqueta de esa parte,
como las de la Cocina.

**2. Para renacer no se sube.** Con el renacimiento disponible y la build que elegiste siguiendo por él, no se sube. Así no se pelea con
la bajada que pide el juego. Si la build termina en esa clase, se queda montado.

**3. El bit de la montura.** El estado del personaje (`ZC_STATE_CHANGE`, `effectState` con `RIDING`, el que mira el botón del juego)
también dice si va montado, como el ícono «Riding» (27). Así lo sabe aunque ese ícono no llegue.

**4. La build de lanza del Caballero lo aprende** (`cavaleiro-lanca`, ahora «Caballero — Lanza y Perforar con INT (en Peco Peco)»):
- Espadachín: Provocar 7 (antes 8) y Aguante 1, que pide Montar Peco Peco. La app no usa Aguante: es para los tanques.
- Caballero: Maestría de Lanza 1 → Perforar 10 → Maestría de Lanza 10 → **Montar Peco Peco 1 → Maestría de Caballería 5** → Lanza
  Bumerán 5 → Contraataque 5 → Puñalada de Lanza 10 → Blandir Lanza 3. Sale Mandoble Acelerado 10, que con lanza no sale.
- Llega a la Maestría de Caballería 5 en el nivel de clase 27 de Caballero; desde ahí la app la sube sola (punto 1).
- Medido con el motor (`simularSustentado`, monstruo pegando, Poción Blanca al 50 %, el equipo de la fase con sus cartas; Caballero job
  30 al 70, 45 al 85 y 50 al 99), abates por hora:

| nivel | monstruo (tamaño) | a pie | en el Peco Peco | |
|---|---|---|---|---|
| 70 | Grand Orc (grande) | 457 | 457 | +0 % |
| 70 | Kaho (mediano) | 312 | 352 | +13 % |
| 85 | Archdam (grande) | 437 | 454 | +4 % |
| 85 | Dimik (mediano) | 250 | 286 | +14 % |
| 85 | Choco (pequeño) | 459 | 461 | +1 % |
| 99 | Zakudam (grande) | 294 | 304 | +3 % |
| 99 | Archdam (grande) | 523 | 537 | +3 % |
| 99 | Penomena (mediano) | 560 | 624 | +12 % |

  A pie mata igual que la de antes (Mandoble Acelerado no salía con lanza). Además carga 1.000 más y camina más rápido. Los textos de la
  guía (resumen, por qué, cuidados y una nota en cada cálculo del 70, 85 y 99) lo cuentan; el informe, `builds-calculadas/salida/caballero.md`.

**5. El Lord Caballero también** (la parte de después del renacimiento de la misma build, «Lord Caballero — Lanza, Perforar y Aura de
Espada (en Peco Peco)»). Sin esto, al renacer volvía a ir a pie. Después de Aura de Espada 5: Provocar 5, Aguante 1, Montar Peco Peco 1 y
Maestría de Caballería 5 (Lord Caballero job 38, hacia el 62); al final Blandir Lanza 3 en vez de Mandoble Acelerado 10. Medido con
`builds-trascendidas` (`montado` en el arnés y la variante «a pie»): +3 % al 70, +3 % al 85 y +1 % al 99, sumando sus dos monstruos;
gana menos que el Caballero porque Aura de Espada ya le hace matar a cada monstruo con los mismos Perforar. Contra el Caballero (los dos
en el Peco Peco): +20 % al 55, +18 % al 70, +30 % al 85 y +23 % al 99 (antes, a pie los dos: +20–35 %). Los números del Lord a pie son
los mismos que tenía el repositorio.

**6. La build de lanza del Cruzado también** (`templario-lanca`, ahora «Cruzado — Lanza de dos manos en Peco Peco (Rapidez con Lanza y
Crux Divinum)»). Le faltaban 6 puntos de Cruzado para Montar Peco Peco 1 y Maestría de Caballería 5 (Aguante ya lo tenía, 4):
- Deja Flagelo del Demonio 5 y un nivel de Protección Divina (3 → 2). Fe 10 se queda. Es la opción A que se propuso (sin Flagelo del
  Demonio), mejor: allí Fe bajaba a 9 (−218 de HP al 99) y Protección Divina se quedaba en 3; medido, el nivel de Protección Divina no
  cambia los monstruos por hora y da casi las mismas pociones (+0,3 Pociones Blancas/min contra Massacre), así que no pierde HP.
- Orden del Cruzado desde Aceleración de Lanza 10: Fe 10, Medicar 1 (como antes), **Montar Peco Peco 1, Maestría de Caballería 5**
  (nivel de clase 48 de Cruzado) y Protección Divina 2. Hasta ahí caza a pie.
- Medido igual que el Caballero (Aceleración de Lanza 10 puesta; Cruzado job 45 al 85 y 50 al 99), contra los monstruos de sus cálculos,
  abates por hora contra la de antes con todo aprendido:

| nivel | monstruo (tamaño, raza) | antes, a pie | en el Peco Peco | |
|---|---|---|---|---|
| 85 | Massacre (mediano, no-muerto) | 85 | 85 | +0,5 % |
| 85 | Kavach Icarus (mediano) | 451 | 448 | −0,7 % |
| 85 | Duque Coruja (grande, demonio) | 155 | 145 | −6,5 % |
| 99 | Zakudam (grande) | 205 | 206 | +0,4 % |
| 99 | Hell Apocalypse (grande) | 83 | 85 | +1,6 % |
| 99 | Necromante (mediano, no-muerto) | 54 | 57 | +6,8 % |

  Sumando los seis, lo mismo (+0,3 %); contra el Archdam al 99, +6 %. Contra los demonios pierde lo del Flagelo. Al 85 de verdad (nivel
  de clase 45) la de antes aún no tenía Flagelo y la nueva aún va a pie: matan lo mismo y la nueva bebe 0,7 Pociones Blancas/min más
  contra Massacre (le falta Protección Divina). Lo que gana es el peso (+1.000) y caminar más rápido; HP, el mismo. Los textos de la guía
  (resumen, por qué, cuidados, las notas del 85 y el 99) lo cuentan; el informe, `builds-calculadas/salida/cruzado.md`. Si apagas
  «Subirse al Peco Peco», a pie mata un 4 % menos que antes contra el Necromante (sin Flagelo).

### Lo que queda (para Angel)
- **Quien ya es Caballero con los puntos gastados** (KnightSkuner, con Mandoble Acelerado 6) no tiene de dónde sacar los 7 puntos: la
  app no reinicia habilidades. Con el reset gratis hasta el 10/01/2027 (decisión 9 del plan), la app los vuelve a gastar con el orden
  nuevo. Un Caballero con puntos libres aprende Aguante 1 y sigue por Montar Peco Peco. Lo mismo un Cruzado de lanza que ya aprendió
  Flagelo del Demonio: sin el reset se queda a pie.
- **Cuándo bajarse.** Montado sin la Maestría de Caballería 5 (lo subiste tú) pega más lento; la app no te baja. Lo dice la nota del
  cálculo: «montado: golpe un 50% más lento (Maestría de Caballería Nv 0)».

### Comprobar en vivo

- Con un Caballero o Cruzado con Montar Peco Peco y Maestría de Caballería 5: en Actividad, «Peco Peco: me subo (…)», y en el juego el
  personaje sobre el Peco Peco. El peso máximo sube 1.000.
- Si sale «Peco Peco: lo pido otra vez…», el juego no lo dejó: mirar el mensaje del juego en el chat.
- Un Caballero de la build de lanza: en Espadachín aprende Provocar 7 y Aguante 1; en Caballero, después de Maestría de Lanza 10, Montar
  Peco Peco y Maestría de Caballería 5. En Builds, el nombre dice «(en Peco Peco)».
- Un Cruzado de la build de lanza: después de Aceleración de Lanza 10, Fe 10, Medicar 1, Montar Peco Peco y Maestría de Caballería 5;
  no aprende Flagelo del Demonio. En Builds, «Cruzado — Lanza de dos manos en Peco Peco…».

### Comprobado

- `MonturaV279Test` (núcleo, 12 pruebas):
  - cuándo conviene: sin Montar Peco Peco nunca; con Maestría de Caballería 5 sí; con menos, solo si el bot usa Blandir Lanza;
  - el pedido es el del botón del juego (4003, 2 bytes) y los reintentos van a 10, 20, 40 y 60 min;
  - la sesión se sube una vez tras el minuto de red estable, no lo vuelve a pedir montada y se sube otra vez si la bajan;
  - si no sube, lo pide a los 10, 20 y 40 min;
  - sin la Maestría de Caballería 5 no se sube, y con Blandir Lanza en el bot sí;
  - sin Montar Peco Peco, con el renacimiento cerca, con el interruptor apagado o con el bot apagado, no;
  - el bit de la montura del estado del personaje cuenta como el ícono «Riding» (solo el suyo);
  - la build de lanza del Caballero y su Lord Caballero aprenden Aguante 1, Montar Peco Peco 1 y Maestría de Caballería 5 (sin Mandoble
    Acelerado), con ellas la app se sube, y el orden: Montar Peco Peco y la Maestría de Caballería después de Maestría de Lanza 10 (el
    Lord, después de Aura de Espada 5); uno de antes con puntos libres aprende primero Aguante;
  - la build de lanza del Cruzado aprende Montar Peco Peco 1 y Maestría de Caballería 5, con Fe 10, Protección Divina 2 y sin Flagelo
    del Demonio; con ellas la app se sube; el orden desde Aceleración de Lanza 10 (Fe, Medicar, Montar, Caballería, Protección Divina), y
    uno de antes con Protección Divina 3 sigue por Montar Peco Peco.
- La app: la lista de interruptores lleva «montura» después de la Cocina (`AppRealTest`), y la línea «Peco Peco: me subo (…)» de
  Actividad es de ese interruptor (`Registro.automatismoDe`). En «Pruebas».
- El núcleo entero, con lo de `main` (v1.276 a v1.278) adentro: 224 archivos de prueba, 1.327 pruebas, todas bien.
- Las builds: `node validar.mjs salida/caballero.json`, 0 errores (los 3 avisos de siempre, el arma del nivel 1); `node validar.mjs
  salida/cruzado.json`, 0 errores y 0 avisos; `node validar.mjs salida/trascendidas.json` (la carpeta de `preparar.py` con la build del
  Caballero nueva), 0 errores y 0 avisos. En `juego.json` solo cambian `cavaleiro-lanca` (en `buildsCalculadas` y en
  `buildsTrascendidas`) y `templario-lanca` (en `buildsCalculadas`).
- Las medidas son con el motor de la copia de hoy (contenido 279, el de la adaptación abierta); `main` tiene el 278. Los números del Lord
  Caballero a pie salen iguales a los que tenía el repositorio.
- Es la v1.279: la v1.276, la v1.277 y la v1.278 ya están en `main` (las misiones solas, las cartas aparte y lo de cada uno para
  todos); la adaptación abierta (PR #16, la Torre sin Fin de la 1.2.0 y la Navidad de Lutie) también dice v1.276.

## La principal, a sus plazas con el piloto de misiones (v1.280, 18-dic-2026)

**Pedido** (Angel), a la propuesta de la v1.278: «Sí, deja que la principal vaya a sus plazas».

### Lo que pasaba

Con el piloto de misiones activo, la principal no entraba a sus plazas: «el piloto de misiones decide el mapa». Con «Hacer las misiones
solas», el piloto casi siempre tiene algo (la Historia, los contratos nuevos, las misiones de habilidad), así que su tiempo libre de cada
día en la Plaza de EXP y la de Zeny se perdía. Los acompañantes sí entraban. Desde la v1.276, lo de relleno (la Jornada, los contratos
repetidos) ya no la frenaba, pero lo demás sí.

### Qué cambia

- **La principal va a su plaza aunque el piloto de misiones tenga algo**, como los acompañantes. El tiempo de la plaza es del día y se
  pierde; la misión sigue al volver.
- Mientras está adentro, el piloto espera: no la saca ni la manda a otro mapa. Al terminar, vuelve al mapa donde cazaba (con la config de
  antes) y el piloto sigue.
- **Solo una prueba de cambio de clase va primero**, como con los acompañantes, sea la suya o la de uno del grupo que caza con ella. Si le
  toca el turno en la fila, lo suelta: «Plaza de EXP: me tocó en la fila, pero el piloto de misiones caza tu prueba de cambio de clase
  (va primero); suelto el lugar.».
- Lo demás sigue igual:
  - con el pase o las cartas, de a uno con los del grupo;
  - en una salida arriesgada no se va.
- En Ajustes › Lo que hace solo › «Usar las plazas de EXP y Zeny»: «Con el piloto de misiones cazando, va igual y la misión sigue al
  volver; solo una prueba de cambio de clase va primero.».

### Comprobar en vivo

- Con «Hacer las misiones solas» y tiempo libre hoy en su plaza, la principal entra a la fila y, con el turno, a la plaza. En Actividad, lo
  de siempre de la plaza; el piloto dice lo que hace al volver.

### Comprobado

- `PlazaConElPilotoV280Test` (núcleo, 4 pruebas):
  - con el piloto cazando una misión, o sin piloto, va;
  - su prueba de cambio de clase o la de uno del grupo va primero;
  - una prueba en la cola con el piloto en pausa no la frena.
- El núcleo entero: 225 clases de prueba, 1.331 pruebas, todas bien.
- La app, en «Pruebas»: compila, pasan sus pruebas (pantallas y Robolectric) y las capturas, y el APK final se arma.

## Lo que hace solo, elegido para cada uno (v1.281, 18-dic-2026)

**Pedido** (Angel): «Aunque la principal esté en la app, necesito poder seleccionar entre cada uno que haga automáticamente».

### Lo que pasaba

Cada interruptor de Ajustes › Lo que hace solo era para todos o para nadie. Con el pase encendido, lo pedían todos; con «Hacer las
misiones solas», todos tomaban las suyas; con las plazas, todos hacían fila. No había forma de dejar, por ejemplo, a la principal sin
plazas y a los acompañantes con ellas, o a un acompañante sin almacén.

### Qué cambia

- **En la ficha de cada uno, una parte nueva: «Hace solo».** Tiene cada interruptor de Ajustes › Lo que hace solo, con el suyo:
  - Comprar y refinar equipo, Farmear el equipo, Misiones del Pase de Batalla y Farmear cartas del álbum;
  - Hacer las misiones solas, Usar las plazas de EXP y Zeny y Guardar en el almacén de la Kafra;
  - Comer y cocinar, Subirse al Peco Peco, Registrar cartas del álbum y Gastar puntos del Codex.

  La Torre sin Fin no está: sube con los 4 o no sube.
- **El de Ajustes manda.** Apagado ahí, no lo hace nadie, y la ficha lo dice debajo («Apagado en Ajustes: no lo hace nadie»). Encendido
  ahí, cada uno lo hace salvo que se lo apagues en su ficha («Apagado solo aquí: los demás lo hacen»).
- Debajo de cada interruptor de Ajustes, a quiénes se lo apagaste: «… · Apagado en la ficha de Bruma».
- Se guarda por el nombre del personaje: vale para la principal y para cada acompañante, en el grupo o por su cuenta, y sigue al volver a
  abrir la app.
- Lo que hace cada uno apagado en su ficha:
  - **Comprar y refinar equipo**: no compra, no refina, no encaja cartas ni se pone nada de la mochila. La forja tampoco saca del almacén
    sus materiales.
  - **Farmear el equipo**: sus piezas no se buscan al elegir la salida; va con el grupo igual. Si nadie del grupo lo tiene, el grupo no
    sale («nadie del grupo farmea su equipo»). Por su cuenta, no sale a buscar las suyas.
  - **Misiones del Pase de Batalla**: no pide su pase seguido y sus misiones no cuentan al elegir qué cazar; va con el grupo igual. Si
    nadie del grupo lo tiene: «Nadie del grupo hace las misiones del pase (apagadas en su ficha).».
  - **Farmear cartas del álbum**: sus cartas no cuentan al elegir qué farmear; va con el grupo igual.
  - **Hacer las misiones solas**: su piloto no toma nada por su cuenta y lo que había tomado sale de su cola; lo que elegiste tú sigue. En
    el grupo, lo que la principal tomó sola no se le copia.
  - **Usar las plazas**: no hace fila. Si estaba en la fila, la deja («le apagaste las plazas en su ficha»); si ya está adentro, termina su
    tiempo.
  - **Guardar en el almacén**, **Comer y cocinar**, **Subirse al Peco Peco**, **Registrar cartas del álbum** y **Gastar puntos del
    Codex**: él no lo hace; los demás, sí.
- Se aplica en el momento: lo de su sesión (álbum, Codex, Peco Peco, pedir el pase) cada segundo; el pase, las cartas y el farmeo se
  vuelven a elegir; las misiones salen de su piloto; la Cocina se revisa. En Actividad: «Bruma: «Usar las plazas de EXP y Zeny» apagado
  en su ficha.».

### Comprobar en vivo

- En la ficha de la principal, «Hace solo» › apagar «Usar las plazas de EXP y Zeny». La principal deja la fila (o no entra); los
  acompañantes siguen yendo. En Ajustes, debajo de las plazas: «Apagado en la ficha de …».
- En la ficha de un acompañante del grupo, apagar «Misiones del Pase de Batalla»: deja de pedir su pase y el grupo caza lo que les falta
  a los demás.

### Comprobado

- `LoQueHaceCadaUnoV281Test` (núcleo, 7 pruebas):
  - lo hace con el de Ajustes y el suyo encendidos;
  - se guarda por nombre, sin mayúsculas ni espacios de más; sin nombre o con la Torre no cambia;
  - se guarda y se lee (lo roto, nada);
  - los interruptores son los de Ajustes menos la Torre, con sus nombres;
  - a quiénes se les apagó, para decirlo en Ajustes;
  - con el farmeo apagado en su ficha, sus piezas no cuentan (`PlanDeFarmeo.Integrante.buscaPiezas`).
- `AppRealTest.loQueHaceSoloSeEligePorPersonaje` (la app de verdad, Robolectric): la parte «Hace solo» en la ficha; apagar las plazas se
  guarda por su nombre, se ve en su ficha y en Ajustes; con el de Ajustes apagado lo dice; la Torre y una ficha que ya no está no cambian
  nada; encenderlo lo devuelve.
- Capturas: `12b-hace-solo` y `12c-hace-solo-apagado` (`CapturasTest`), `21-real-hace-solo` y `21-real-hace-solo-apagado`.
- El núcleo entero: 226 clases de prueba, 1.338 pruebas, todas bien.
- La app, en «Pruebas»: compila, pasan sus pruebas (pantallas y Robolectric) y las capturas, y el APK final se arma.

## Tu grupo: quién va en el grupo, quién por su cuenta y cómo se llama (v1.282, 18-dic-2026)

**Pedido** (Angel): «Necesito mejorar más la aplicación, actualmente solo es en grupo o solos, pero no puedo seleccionar quiénes pueden hacer
grupo y quiénes serían independientes, también quisiera poder seleccionar el nombre del grupo etc».

### Lo que había

- En Ajustes › Cómo juegan tus cuentas solo estaban «Juntos», «Cada uno» y «Solo principal»: todos en el grupo o todos solos.
- Dejar a uno «Por su cuenta» con «Juntos» ya se podía desde la v1.269, pero solo desde la ficha de cada acompañante (el mando «Juega»),
  de a uno y con el acompañante conectado. No se veía de un vistazo quién iba con quién.
- El grupo siempre se llamaba como el personaje del líder (v1.268). Las reglas (EXP en partes iguales, botín en bolsa común) solo estaban en
  «Más ajustes», la pantalla vieja.

### Lo que dice el juego

- La ventana «Criar grupo» tiene «Nome do grupo»: hasta 23 letras (`maxlength="23"`) y «Vazio usa o nome do seu personagem». La app ya lo
  creaba con la misma acción (`criar`, con `nome`).
- No hay forma de cambiarle el nombre a un grupo armado: entre las acciones del cliente no hay ninguna para eso (sí `trocar-nome-da-guilda`,
  que es del clan).
- El estado del grupo (`ZC_RAGIDLE_GRUPO`) trae `grupo.nome`: es el título de la ventana Grupo del juego.

### Qué cambia

**1. Ajustes › Tu grupo** (debajo de «Cómo juegan tus cuentas», con acompañantes guardados y sin «Solo principal»):
- **Nombre del grupo**: un campo de hasta 23 letras con «Guardar». Vacío, el grupo se llama como el líder (lo de antes). Debajo dice cómo se
  llama ahora el grupo armado.
- **Cada cuenta en una fila** (las guardadas, aunque no estén conectadas), con su clase y nivel y su lugar:
  - la principal, con la corona de «Líder» («elige el mapa»): siempre va en el grupo, porque es la que elige el mapa;
  - cada acompañante, con un interruptor: encendido va en el grupo y sigue al líder; apagado juega por su cuenta (su mapa, sus misiones, su
    tienda). Es el mismo «Por su cuenta» de su ficha: se cambia en los dos lados.
  - debajo, «3 en el grupo · 1 por su cuenta».
- **Con «Cada uno por su cuenta»**, poner a uno en el grupo pasa a «Juntos» con los demás marcados «Por su cuenta»: se arma un grupo de tu
  principal con él y el resto sigue solo. Así se elige un grupo con algunos sin ir uno por uno.
- **Las reglas** (con «Juntos»): «EXP en partes iguales» y «Botín en bolsa común», los mismos de «Más ajustes».
- El texto de «Juntos» y de «Cada uno» dice que esto está en «Tu grupo».
- Jugando juntos, el nombre elegido es el título de la pestaña Grupo (antes, el perfil en uso o «Tu grupo», que siguen si no hay nombre).
- Si el líder es otro personaje escrito en «Más ajustes» (no la principal), su fila dice «Líder» y la principal, «En el grupo».

**2. El grupo con el nombre que elegiste** (`NombreDelGrupo`, `ConfigDeGrupo.nombre`, `EstadoDeGrupo.nombre`):
- El líder lo crea con ese nombre (sin espacios de más y cortado a 23 letras, como el juego).
- Los tuyos aceptan la invitación de un grupo con ese nombre (además de la del líder, que la app reconoce siempre). Un grupo de otro jugador
  con otro nombre, no.
- **El grupo ya armado con otro nombre se rehace:** el juego no deja cambiarle el nombre, así que el líder sale («el grupo se llama «Arkan» y
  elegiste «Los de Payon»; el juego no deja cambiarle el nombre, así que lo vuelvo a crear»), lo crea enseguida con el nombre nuevo y los
  demás salen solos del viejo (ya lo hacían en un grupo sin su líder) y entran al nuevo. Como mucho dos veces por nombre y cada 5 minutos
  (si el juego lo guardara de otra manera, no queda saliendo y entrando); no en medio de un mandado ni en la Torre sin Fin (ahí el grupo
  está trabado: espera sin gastar un intento). Sin nombre
  elegido no rehace nada: el grupo con el nombre del líder, o el de antes de la v1.268, sigue sirviendo.
- Se guarda con el grupo (`g_nombre`) y en los perfiles de equipo (su grupo lleva el nombre; los perfiles de antes quedan sin nombre).

### Lo que queda (para Angel)

- **Elegir otro líder** desde Tu grupo no está. La principal es la que elige el mapa (el autopiloto); con un acompañante de líder, la
  principal pasa a ser «del grupo de otro» y nadie elegiría el mapa. Se puede seguir escribiendo en «Más ajustes» (para el líder en el
  navegador). Si lo quieres, habría que llevar el autopiloto al líder elegido.
- **Que la principal juegue por su cuenta** mientras algunos acompañantes van juntos (un grupo sin la principal): por lo mismo, no está.
- **Dos grupos a la vez** (por ejemplo dos y dos): el juego deja un grupo por personaje, pero la app arma uno solo (el de tu líder).

### Comprobar en vivo

- Ajustes › Tu grupo: escribir un nombre y «Guardar». Con el grupo armado, en Actividad «Grupo: salgo del grupo (el grupo se llama «…» y
  elegiste «…»…)» y después «Grupo: creo el grupo privado «…»»; en el juego, la ventana Grupo con ese nombre y los demás adentro en un
  minuto.
- Apagar a uno: sale del grupo y en su ficha dice «Por su cuenta». Con «Cada uno», encender a uno: «Ahora juegan juntos…» y «Juntos» arriba.

### Comprobado

- `TuGrupoV282Test` (núcleo, 10 pruebas): el nombre limpio y cortado como el juego; el estado del grupo trae su nombre; el líder lo crea
  con el elegido; los tuyos lo aceptan (y no otro nombre); el grupo con otro nombre se rehace dos veces como mucho y cada 5 min, y con otro
  nombre elegido vuelve a contar; no se rehace con el nombre ya puesto, sin nombre elegido, sin saber el nombre, en un mandado, en la Torre
  ni siendo miembro; el perfil guarda el nombre; las filas de Tu grupo en cada modo, el resumen y el interruptor de cada uno (con «Cada uno», pasa a
  «Juntos» con los demás por su cuenta).
- `GrupoV268Test`, `RevisionV212Test`, `CadaUnoV269Test`, `PerfilesTest` y las demás del grupo, igual. El núcleo entero (con la v1.280 y la v1.281 de
  `main` adentro): 227 archivos de prueba, 1.348 pruebas, todas bien.
- La app: `AppRealTest.tuGrupoEnAjustes` (la app de verdad: las filas aunque no estén conectadas, el nombre limpio y guardado, sacar a uno
  del grupo, armar uno desde «Cada uno», «Solo principal» no cambia nada, las reglas y el título de Grupo) y las capturas
  `11b-ajustes-enteros` (juntos, con el nombre y uno por su cuenta) y `11d-ajustes-tu-grupo-cada-uno`.
- «Pruebas» en la rama: núcleo, app, capturas y el APK, todo bien (el primer intento falló al compilar el núcleo por falta de memoria en
  la máquina de GitHub, en un archivo que no cambió; al repetirlo, pasó).
- Con la v1.280 y la v1.281 de `main` adentro, el núcleo ya no compilaba en GitHub («Not enough memory to run compilation», dos veces
  seguidas). Las pruebas del núcleo corren con `gradle -p nucleo`, que no lee el `gradle.properties` de la raíz: compilaba con la
  memoria mínima de Gradle. `nucleo/gradle.properties` le da la misma que a la app (2 GB, también al compilador de Kotlin).

## Las misiones de todos, por turnos en el grupo (v1.283, 18-dic-2026)

**Pedido** (Angel): «Necesito que cuando estén en grupo y tengan misiones se ayuden respectivamente, no solo ayuden al líder a hacer
las de él».

### Lo que pasaba

Desde la v1.264, el piloto de cada acompañante ya toma sus misiones, y lo que hay que cazar entra en el piloto de la principal como «… (de
Bruma)»: el grupo va a ese mapa y lo que matan cuenta para todos. Pero entraba **al final de la cola**, y el piloto hace la cola en
orden. La principal toma misiones sola (la Historia, el Prólogo, los contratos del Tablón, las de habilidad), así que casi siempre tenía
otra delante: el grupo le hacía las suyas y las de los demás esperaban. Solo la Historia iba por turnos (un paso cada uno, v1.264).

### Qué cambia

- **Por turnos, una misión de cada uno.** Cuando alguien entrega una misión (o un paso de su Historia), lo que le queda pasa detrás de lo
  de los demás. El grupo sigue con la del siguiente, después con la del otro y vuelve a la principal: la principal, Bruma, Lumen, la
  principal…
- Vale para la principal y para cada acompañante que va en el grupo, con lo que elegiste tú y con lo que toma solo su piloto.
- **Lo que tienen en común se hace junto, como antes**: la misión de un acompañante que la principal también tiene va pegada detrás de
  la de ella, y lo que caza el grupo en ese mapa cuenta para los dos.
- **No se mueve**:
  - la prueba de clase (la de la principal y la de cada acompañante) sigue primero: cambiar de clase es lo que más sube;
  - lo de relleno (la Jornada, los contratos que se repiten) sigue para cuando no hay otra cosa.
- Si nadie más tiene algo en la cola, no cambia nada.
- En Actividad: «Piloto: por turnos en el grupo, ahora le toca a «Encargo (de Bruma)».» y, al entregar un paso de la Historia de la
  principal: «Historia: entregué mi paso; por turnos en el grupo, ahora le toca a … y después sigue lo mío.».
- En Ajustes, la explicación de «Juntos en grupo» lo dice: «el grupo caza lo de las misiones de todos, por turnos: una de cada uno».

### Cómo

- `MisionesDelGrupo.dueno(id)`: de quién es cada cosa de la cola de la principal (la principal o la ranura de «grupo:ranura:…»).
- `MisionesDelGrupo.cederTurno(cola, dueño, mueve)`: lo de ese dueño que se mueve pasa, en su orden, detrás de lo último de los demás.
  Reemplaza a `turnoDeLaHistoria`, que solo movía la Historia de la principal.
- `PilotoDeMisiones.cederTurno(dueño, lista)`: con lo que no se mueve (relleno, pruebas de clase) y lo que toca ahora en palabras.
- El piloto de la principal cede el turno cuando la primera de la cola sale (entregada, o la del acompañante ya no viene porque terminó
  su paso). El servicio lo cede al entregar un paso de la Historia de la principal (la Historia no sale de la cola: tiene otro paso).

### Lo que queda para Angel

- El turno es por misión entregada: una misión larga (cazar 300) ocupa su turno entero. Se podría poner un tiempo por turno.
- Elegir primero el mapa donde avanzan varias misiones a la vez (de distintos) sería otra mejora.

### Comprobado

- `TurnosDelGrupoV283Test` (núcleo): de quién es cada una; una misión cada uno por turnos (la principal, Bruma, Lumen y la principal otra
  vez); sin nadie más o ya detrás, nada cambia; la prueba de clase y lo de relleno no se mueven; el piloto de la principal pasa a la de
  Bruma al entregar la suya (y avisa) y vuelve a la suya cuando la de Bruma queda hecha; al entregar un paso de la Historia, lo de la
  principal pasa detrás.
- `MisionesDelGrupoV264Test` (la Historia por turnos) con `cederTurno`: el mismo orden que antes.
- «Pruebas» en GitHub (núcleo y app, con las capturas): bien.

## El cambio de clase que no cambiaba (v1.284, 19-dic-2026)

**Pedido** (Angel): «Revisa también por qué ahora, con la actualización que se hizo de la app, dejó de funcionar la selección de
profesión». Es el cambio de clase solo: va con el Maestro, le habla y la clase no cambia («hablé con el Maestro pero la clase no
cambió»), a todos. Sin las líneas de Actividad («solo trata de buscar el posible problema»).

### Lo que se revisó

- El juego (la 1.2.0, la Navidad de Lutie): el protocolo del Maestro no cambió (el aviso «Você já pode evoluir», los botones
  «Tornar-se», el aspecto 0x01d7), sus textos tampoco (la traducción oficial de ahora contra la que trae la app desde la v1.273) y la
  enciclopedia de las clases es la misma desde la v1.267.
- La app: la visita al Maestro, el menú y la regla para elegir no cambiaron; lo nuevo de estos días (el piloto que toma solo sus misiones,
  las plazas de la principal, el Peco Peco, Tu grupo, «Hace solo») no entra en la visita.
- Sin lo que dijo el Maestro no se puede saber cuál fue. Quedaron tres huecos por donde la visita termina así, y se cierran los tres.

### Qué cambia

- **No va con puntos de habilidad sin gastar si el cambio los pide.** Las segundas clases y el renacimiento piden gastar todos los
  puntos de habilidad (y el juego también lo pide para la primera: «gaste os pontos de habilidade que sobraram»). La app los gasta sola,
  pero solo cuando no está en un mandado: si la prueba ya estaba entregada al llegar al nivel de clase, salía con el Maestro enseguida,
  con los puntos sin gastar; el Maestro no la cambiaba y la visita contaba como fallida (y esperaba 10 min, 30, 1 h…). Ahora espera a
  gastarlos: «Caballero: antes de ir con el Maestro gasto los 3 puntos de habilidad que sobran (el cambio de clase lo pide)».
  Vale cuando lo pide la enciclopedia del juego o cuando el Marco de Classe del servidor lo pone entre lo que falta (su código
  `pontos-de-habilidade`, como lo lee el cliente); en ese caso también los gasta en lo útil, aunque la build no los pida.
- **Contesta la ventana de confirmación del juego.** El juego tiene una ventana «¿Confirma?» aparte de los diálogos de los NPC
  (`ZC_RAGIDLE_CONFIRMAR`, 4049; se contesta con 4050) y la app no la contestaba nunca: si el Maestro pregunta así, su diálogo se cierra
  y la clase no cambia. Hablando con el Maestro, la app contesta que sí cuando la pregunta es la del cambio a la clase de la build
  (nombra esa clase o el cambio, ninguna otra, y no es para desistir o dejar algo; al renacer, volver al nivel 1 sí es lo que se busca),
  y que no a las demás. Fuera de la visita no contesta nada: lo anota en Actividad («El juego pregunta «…» (no es de nada que haga la
  app; no contesto).»).
- **Nota el cambio aunque no llegue el aspecto.** Hasta ahora solo el aspecto de la clase (0x01d7) decía que cambió. Ahora también:
  - el nivel de clase que vuelve a 1 hablando con el Maestro («Cambio de clase: mi nivel de clase volvió a 1 (era 40): el Maestro ya me
    cambió de clase.»);
  - el aspecto con el valor en un byte (0x00c3), que el cliente del juego también lee.
- **Lo que dijo el Maestro, en el aviso.** Si no cambia, el aviso del teléfono y su ficha («Cambio de clase») dicen lo último que dijo
  el Maestro y su menú, como en el juego en español: «Hablé con el Maestro pero la clase no cambió. El Maestro dijo: «…». Lo vuelvo a
  intentar más tarde.». Antes estaba solo en el diagnóstico. Y mientras espera el reintento: «No cambió de clase (…; el Maestro dijo:
  «…»); lo vuelvo a intentar en N min.» (antes «El Maestro no salió», aunque sí había salido).

### Cómo

- `PlanDeClase.decidir(…, puntosHabilidad)`: con puntos sin gastar y el cambio que los pide, `Esperar`. `PlanDeClase.pidePuntos(troca)`
  (el código o el texto de sus faltas) y `pideGastarPuntos(…, marco)`. `TrocaDeClase.faltasCodigo`, del Marco.
- `MandadoDeClase.pregunta` y `MandadoDeClase.confirma` (la ventana del juego), `hablando`, `loQueDijo` y `cambioPorNivel`.
- `Sesion`: `ZC_RAGIDLE_CONFIRMAR` (`recibirPregunta`), el nivel de clase (parámetro 55) que vuelve a 1 en la visita, `ZC_SPRITE_CHANGE`
  junto con `ZC_SPRITE_CHANGE2`, y `puntosDeHabilidad`. `Armar.czConfirmar`.
- `ServicioCaza`: el plan con los puntos sin gastar, el gasto también si lo pide el Marco, y lo que dijo el Maestro en el aviso.

### Lo que queda para Angel

- Si vuelve a fallar, el aviso ya trae lo que dijo el Maestro: con esa frase se sabe qué pide.

### Comprobado

- `CambioDeClaseV284Test` (núcleo): con puntos sin gastar no va con el Maestro del Caballero, y gastados sí; el Marco que pide gastar
  (por código o por texto) hace esperar y gastar también al Aprendiz, y sin que nadie lo pida los puntos no frenan el primer cambio; la
  pregunta del juego: sí a la del cambio a su clase, no a otra clase, a desistir o a un «Confirma?» suelto, sí al renacer; en la sesión,
  como llega del servidor: el nivel de clase que vuelve a 1 hablando con el Maestro es la clase nueva (sin el aspecto); el aspecto 0x00c3
  también; la ventana de confirmación se contesta en la visita (sí y no) y fuera de ella solo se anota; si no cambia, queda lo que dijo
  el Maestro.
- Las de antes del cambio de clase (`CambioDeClaseTest`, `RenacimientoTest`), sin cambios. Todo el núcleo: 229 archivos de prueba, 1.362
  pruebas, sin fallas.

## El grupo se arma aunque el juego no deje el nombre (v1.285, 19-dic-2026)

**Pedido** (Angel): «No se están haciendo los grupos, cambio el nombre y tampoco, entro manualmente y no se hacen los grupos».

### Lo que había

- El líder pedía crear el grupo cada 30 s con el mismo nombre (dos veces como la ventana de grupos del juego y después, para siempre, con el
  paquete clásico) y **no leía lo que contestaba el juego**: ni `ZC_ACK_MAKE_GROUP` (250, la respuesta al paquete clásico) ni el resultado
  de `criar` en `ZC_RAGIDLE_LFG_RESULTADO` (4072), que solo se copiaba a Actividad.
- En el juego los nombres de grupo no se repiten (el cliente tiene el mensaje «ya existe un grupo con ese nombre») y un grupo sigue hasta
  24 h aunque no quede nadie conectado (guía «Jogar em grupo»). Con un grupo viejo con el nombre del líder (el de antes de rehacerlo por el
  nombre, o uno con un acompañante que quedó desconectado adentro), con el nombre de Tu grupo ya usado por otro jugador o con un nombre que el
  juego no acepta (nota 1.1.9: los nombres ofensivos se rechazan también en el grupo), el líder repetía el mismo pedido para siempre y el
  grupo no se armaba nunca. Cambiar el nombre en Tu grupo con el grupo armado lo empeoraba: el líder salía para rehacerlo y, si el nombre
  nuevo tampoco se podía, se quedaba sin grupo.
- Con la principal jugada a mano en el navegador, los acompañantes rechazaban la invitación del grupo con el nombre de Tu grupo (solo valía
  para el líder en la app) y la de cualquier grupo que no saliera en la lista de grupos del juego, que no los trae todos («+N grupos fora da
  lista»). El aviso de la app prometía que aceptaban la de su grupo «aunque se llame como sea».
- Sin grupo no había dónde ver por qué: el diagnóstico solo decía quién faltaba en un grupo ya armado.

### Lo que dice el juego

- `ZC_ACK_MAKE_GROUP` (250, 3 bytes: resultado u8; `onPartyCreate` del cliente): 0 creado, 1 ya hay un grupo con ese nombre, 2 ya está en un
  grupo, 3 en ese mapa no se puede. La tabla de tamaños de la app ya lo traía: llegaba y no se leía.
- La ventana de grupos contesta a `criar` con `{acao: "criar", ok, motivo}`; el `motivo`, en portugués, es lo que muestra el juego.
- Sin nombre, la ventana no manda `nome` y el juego usa el del personaje («Vazio usa o nome do seu personagem»).

### Qué cambia

**1. El líder lee la respuesta del juego** (`RespuestaAlCrear`), por los dos caminos (la misma respuesta por los dos cuenta una vez), y la
dice en Actividad: «Grupo: el juego no dejó crear el grupo con «Los Pibes» (ya existe un grupo con ese nombre); lo creo con «Arkan»».

**2. Si es por el nombre, prueba otro enseguida** (`CoordinadorDeGrupo.nombresParaCrear`), en este orden:
- el que elegiste en Tu grupo (sin elegir, el del líder);
- el del líder;
- el primero con « 2» y con « 3» (cortado para que quepa en las 23 letras del juego).

El nombre que el juego no dejó no se vuelve a pedir en 30 min. Si no deja ninguno, vuelve a empezar a los 30 s y dice que puedes elegir otro
en Tu grupo. Dos pedidos con un nombre sin ninguna respuesta del juego también pasan al siguiente.

**3. Cada nombre, por los dos caminos:** el primer pedido como la ventana del juego (privado, con contraseña) y el segundo con el paquete
clásico. Antes, tras dos pedidos, el clásico para siempre.

**4. Por otra razón** (en ese mapa no se puede), sigue con el mismo nombre cada 30 s y lo dice.

**5. «Ya estoy en un grupo» sin que el estado lo muestre:** pide el estado; a la segunda, sale de ese grupo (cada 5 min como mucho y no en
un mandado) y crea el suyo.

**6. No rehace el grupo por el nombre elegido si el juego no lo dejó usar en la última media hora:** antes salía del grupo armado y se
quedaba sin ninguno.

**7. Con la principal en el navegador**, los acompañantes:
- aceptan la invitación del grupo con el nombre que elegiste en Tu grupo;
- la que no reconocen, ya con la lista de grupos del juego a la vista: la aceptan si el grupo de la principal no sale en la lista o sale sin
  nombre (si no era el suyo, salen enseguida, como ya hacían en un grupo sin su líder); la rechazan si sale con otro nombre.

**8. Dónde se ve:** en Ajustes › Tu grupo, debajo del nombre y en ámbar, por qué todavía no hay grupo («Todavía sin grupo: el líder lo pide
con «Los Pibes 2» (3 pedidos); probó antes con «Los Pibes», «Arkan»») o, con el grupo armado, quién falta y por qué. En el diagnóstico,
«Grupo · todavía sin grupo: …». Al soltar a la principal para jugarla a mano, lo que decía su sesión del grupo se borra.

**9.** Crear como la ventana del juego sin nombre ya no manda `nome` vacío: lo deja fuera, como el juego.

### Lo que queda (para Angel)

- Si Tu grupo sigue diciendo «Todavía sin grupo», pásame ese texto o el diagnóstico: ahí está lo que contestó el juego.
- El nombre con « 2» lo reconocen los tuyos porque los invita el líder desde la app. Con la principal en el navegador, pon en Tu grupo el
  mismo nombre que le pongas al grupo en el juego, o créalo sin nombre (se llama como tu principal).

### Comprobar en vivo

- Con «Juntos en grupo», sin grupo: en Actividad «Grupo: creo el grupo privado «…»» y enseguida «Grupo: el juego creó el grupo «…»» o, si
  no lo dejó, «Grupo: el juego no dejó crear el grupo con «…» (…); lo creo con «…»». En Ajustes › Tu grupo, mientras tanto, «Todavía sin
  grupo: …».
- Con la principal en el navegador: crear el grupo con el nombre de Tu grupo, invitarlos y que entren.

### Comprobado

- `GrupoSeArmaV285Test` (núcleo, 16 pruebas): la respuesta del paquete clásico con los números del cliente y en la tabla de tamaños; la de
  la ventana de grupos y por qué no lo creó (el nombre, ya en un grupo, otra razón); crear sin nombre no manda `nome`; los nombres en orden y
  sin pasarse de 23 letras; con el nombre en uso, el siguiente enseguida (y la respuesta repetida cuenta una vez); sin respuesta, cada nombre
  por los dos caminos y después el siguiente; por el mapa, el mismo nombre; sin ninguno que sirva, desde el primero a los 30 s; al armarse,
  de nuevo como el juego y con el primero que sirve; «ya en un grupo», salir a la segunda (no en un mandado); no rehacer con un nombre
  rechazado; qué dice sin grupo; con la principal en el navegador, el nombre elegido y la invitación que no se reconoce; y contra un servidor
  de grupos de mentira, el grupo se arma con el nombre del líder ocupado por un grupo viejo y con el nombre elegido ocupado por otro jugador.
- `TuGrupoV282Test`, `GrupoV268Test`, `GrupoTest`, `RevisionGrupoTest`, `InvitacionesDeGrupoTest`, `CadaUnoV269Test` y las demás del
  grupo, igual. El núcleo entero, con la v1.283 y la v1.284 de `main` adentro: 230 archivos de prueba, 1.378 pruebas, todas bien.
- «Pruebas» en la rama: núcleo, app (pantallas y Robolectric), capturas y el APK, todo bien.

## La Torre sin Fin de la 1.2.0 y la Navidad de Lutie (v1.286, 19-dic-2026)

Adaptación de la sesión automática a la copia del cliente del 18-dic-2026 a las 13:04 UTC (cliente 2.0.0-20261218120758, wiki
858f562d4e, motor contenido 279, código 0aaa8c1f24, nota de parche 1.2.0 «O Natal Perdido de Lutie»). Empezó como v1.276; `main` usó
ese número y los siguientes, y esta trae adentro hasta la v1.285. Con la copia del 18-dic a las 22:13 UTC (cliente 2.0.0-20261218151453),
sin cambios en el juego.

### Qué cambió en el juego

- **Torre sin Fin**: 20 min por piso (eran 12), la subida entera hasta 1 h 30 min (era 1 h) y la entrada (y la cola) cierra a las 07:30
  de Brasilia (antes, 08:00) hasta el Server Save de las 09:00. El cliente: `MCe=12e5` y «Sem entradas das 07:30 às 09:00».
- **El Natal Perdido de Lutie** (del 18-dic a las 18:00 de Brasilia al 03-ene): cazando (con Dormir no cuenta) y con el contrato del
  día se ganan Sinos de Lutie, que se cambian por 12 objetos de la Colección (hasta el 10-ene). En el protocolo, las acciones
  `ir-cacar` y `resgatar-tudo` (botones de la ventana del evento), `especial-cash` (la tienda con RO Cash) y los tipos `aba`, `bloco`,
  `data` y `natal-pacotes-anuncio`. Nada de lo que la app usa cambió de número ni se fue.
- **Susurros**: `/ex`, `/in`, `/exall` e `/inall` para ignorar a alguien.
- **Correcciones del motor**: la petrificación (al terminar antes de tiempo, el personaje vuelve a atacar enseguida) y Bomba Ácida (los dos frascos); el contenido 279
  trae los objetos de Navidad (Gorro, Bufanda, Cuernos de Reno…). En los datos de la app no cambió ningún número: solo la versión del
  motor y la traducción del juego (201 modelos nuevos, los textos del evento).

### Qué cambia en la app

- `Torre.DURACION_MAXIMA_MS` pasa a 1 h 30 min y `Torre.SERVER_SAVE`, si el servidor no manda la suya, a 10:30–12:00 UTC: la app no
  empieza la subida de 06:00 a 09:00 de Brasilia (antes, de 07:00 a 09:00), para no quedarse sin tiempo antes del cierre.
- El aviso dice «una subida dura hasta 1 h 30 min» (`Torre.horasYMinutos`), y la explicación de Ajustes (`LoQueHaceLaApp.EXPLICA_TORRE`)
  da las horas nuevas.
- `juego.json` con el motor 279; `catalogo-es.json` con la traducción del juego de esta copia; los casos de `CatalogoOficialV242Test`
  rehechos.

### La Navidad Perdida de Lutie (Angel: «Ok hazlo»)

El Contrato del día del evento no se acepta: avanza solo con la caza (con Dormir no cuenta). La app hace sola lo que el jugador tocaría
en la ventana del evento (`NatalDeLutie`, `CampanasDeLutie`):

- **Pide el estado** cada 30 min, desde los 150 s de conexión estable, por RAGIDLE_EVENTO (CZ 4096) con `{v: 1, evento: "natal-2026",
  acao: "estado"}`. Lo que llega con `evento: "natal-2026"` va a la Navidad; lo demás, a los otros eventos como antes.
- **Reclama todo lo listo**, como «Reclamar todo»: el Contrato del día, el de la semana, el extra (si estaba comprado) y los días
  pasados sin reclamar (`resgatar` con `alvo` y, para otro día, `dia`). No repite un premio en 2 min.
- **Canjea la Colección** mientras haya Campanas, hasta el 10-ene (medianoche de Brasilia, como el cliente): pide la Colección
  (`blocos: ["colecao"]`) cada 30 min o cuando cambia el saldo, y canjea (`trocar`) el objeto disponible más barato que alcanza, de a
  uno, esperando la respuesta (llega en `r` del estado siguiente) o 10 s. Lo canjeado llega por el correo, que la app ya retira.
- **Lo rechazado se deja**: el que ya es suyo o no se canjea, para siempre; el trabado, 6 h; sin Campanas, hasta otro saldo; lo demás
  (el correo lleno), 30 min.
- **Nunca paga**: ni el día perdido ni el contrato extra (`comprar-*`), ni la tienda con RO Cash (`especial-cash`), ni las copias
  (`retirar`). Tampoco la Tienda de Campanas (consumibles con límite por día): solo la Colección.
- En Actividad: «Navidad: reclamo …», «Navidad: canjeo … por N Campanas (tengo M).», «Navidad: … es tuyo; llega por el correo.» y, si
  el servidor no quiere, «Navidad: no pude …». Lo último también sale en el diagnóstico, con lo del correo y los eventos.

### Las herramientas: tres paquetes que no se veían

Con la v1.284 la app empezó a contestar la confirmación del Maestro de la clase con `CZ_RAGIDLE_CONFIRMAR` (4050), y
`adaptar.py --bajar` lo marcó como «ya no está» (rompe la conexión). No era cierto: el cliente lo tiene, con el mismo número y la
misma forma (id de 4 bytes y la respuesta). `protocolo()` de `cliente-del-juego.py` solo leía los CZ con `build=function(){…}`, y
tres vienen con nombre, `build=function build(){…}`: `CONFIRMAR` (4050), `PEDIR_GRUPO` (4045) y `GRUPO_ACAO` (4043). Ya venían así en
el cliente anterior.

- `cliente-del-juego.py` los lee también con nombre. La copia siguiente los anotará como «Paquetes del cliente (CZ) nuevos»: no lo son
  para el juego, solo para `protocolo.json`.
- `adaptar.py` completa los CZ de `protocolo.json` con los del `Online.js` de la copia, así la copia de ahora tampoco da la falsa
  alarma.

### Lo que queda para Angel

- Comprobar en vivo, desde las 18:00 de Brasilia del 18-dic: que el estado llega, que reclama y que el canje llega por el correo.
- Si prefieres otro orden para la Colección (por ejemplo, primero un objeto en particular), se cambia en `CampanasDeLutie.alColeccion`.

### Comprobado

- `TorreNatalV286Test` (núcleo): la duración, la ventana y desde qué hora no empieza.
- `NatalDeLutieV286Test` (núcleo, 6 pruebas): los pedidos como el cliente; lo listo, como `todosOsPremiosProntos` (sin días repetidos ni
  inválidos), y que los otros eventos siguen aparte; reclamar una vez; el canje del más barato que alcanza, de a uno; lo rechazado; el
  canje hecho; sin Campanas, con el evento cerrado o pasado el 10-ene, nada.
- El núcleo entero en la sesión, con la v1.285 de `main` adentro: 232 clases de prueba, 1.386 pruebas, todas bien.
- `TorreTest`: las horas y los textos nuevos, y la ventana `regras.serverSave` de 10:30 a 12:00 UTC.
- `BalanceV206Test` y `AdaptacionV273Test`: el motor 279.
- En «Pruebas» (corrida 50340042394, antes de mezclar la v1.280 de `main`): el núcleo, las pruebas de la app (pantallas y
  Robolectric), las capturas y el APK final, todo bien.

## La que solo apoya ya no sale del grupo por quien juega por su cuenta (v1.287, 19-dic-2026)

**Pedido** (Angel, con la captura de una Acólita «Apoyando al grupo · Atacando Orc Skeleton» y su diagnóstico): «¿Por qué si solo es de
apoyo aparece atacando?».

### Lo que había

- La Acólita (Nv 38, «solo apoyo») iba con la principal (Arquero, Nv 44, la líder) y con un Caballero de Nv 56 marcado «Por su cuenta». La
  app la sacó del grupo: «Quedó 18 niveles por debajo del más alto del grupo (Nv 56): fuera del reparto de EXP, y como apoyo no mata».
- Para la regla de los 15 niveles contaba a todos los acompañantes, también al que juega por su cuenta. Ese no está en el grupo del juego ni
  en su reparto: con el grupo de verdad, la Acólita iba 6 niveles abajo.
- Fuera del grupo, el apoyo caza sola para subir y tiene que matar (v1.177). Su config pasa a la de quien caza solo, sin «solo apoyo», y su
  rol, por su FUE, a «apoyo y ataque». Por eso atacaba.
- Mientras tanto su tarjeta seguía diciendo «Apoyando al grupo», su mapa «con el grupo» y su nivel «18 atrás» (contra el de 56). En el
  diagnóstico, el que juega por su cuenta salía como «caza aparte por el nivel (no la invito)».

### Qué cambia

**1. El reparto se mide con los que van con el grupo** (`ApoyoAtrasado.nivelesDelReparto`): la principal y los acompañantes que van con
ella. No cuentan el que juega por su cuenta, el que ya caza aparte ni el desconectado. La Acólita de 38, con la principal en 44, se queda en
el grupo y solo apoya. La que ya había salido así vuelve sola al segundo siguiente: «Ya estoy a 6 niveles del más alto del grupo: vuelvo
con el grupo.».

**2. Su tarjeta dice por qué caza aparte** (`ApoyoAtrasado.aparte`), en vez de «Apoyando al grupo». Cazando aparte ataca aunque en el grupo
solo apoye:

| Por qué | Lo que hace | Su mapa |
|---|---|---|
| Fuera del reparto por el nivel | «Sube aparte en …» | «sube aparte por el nivel» |
| Muy por encima de la principal renacida | «Caza a su nivel en …» | «a su nivel: la principal renació» |
| El mapa del grupo no le abre | «Caza aparte en …» | «el del grupo no le abre» |

**3. «N atrás», contra los que van con el grupo:** en la ficha, en el tablero «Niveles» y en el aviso de arriba, el que juega por su cuenta
ya no es «el más alto» de los demás. Él se mide contra todos. Sin grupo (todos por su cuenta, o todos menos uno), todos contra todos, como
antes.

**4. Diagnóstico y Tu grupo:** el que juega por su cuenta falta en el grupo con «juega por su cuenta (no la invito)». En Ajustes › Tu grupo
ya no sale en ámbar como algo que falta, ni el que juegas a mano: eso lo elegiste tú. En el diagnóstico siguen los dos.

### Lo que queda (para Angel)

- Si de verdad queda a más de 15 niveles del más alto de los que van con el grupo, sigue saliendo a subir aparte, y ahí ataca. Si se
  quedara, nadie del grupo recibiría la EXP repartida. Si prefieres que la que solo apoya nunca ataque, aunque no suba, dímelo.

### Comprobar en vivo

- La Acólita con «solo apoyo»: en Actividad, «Ya estoy a 6 niveles del más alto del grupo: vuelvo con el grupo.». Su tarjeta, «Apoyando al
  grupo». En el diagnóstico, su rol «solo apoyo» y «Grupo · falta» sin ella.

### Comprobado

- `ApoyoAparteV287Test` (núcleo, 4 pruebas):
  - el caso de la captura: con el de 56 por su cuenta, la de 38 se queda y la que ya había salido vuelve; con el de 56 contado, salía;
  - con el de 56 en el grupo sí sale; solo cuentan los que van con el grupo;
  - qué dice su tarjeta en cada caso;
  - en el diagnóstico, «juega por su cuenta», y Tu grupo deja fuera lo que elegiste.
- `InvitacionesDeGrupoTest` y las demás del grupo, igual. El núcleo entero, con la v1.286 de `main` adentro: 233 archivos de prueba,
  1.390 pruebas, todas bien.
- «Pruebas» en la rama, la corrida 50431094171 (antes de mezclar la v1.286) y la 50432123778 (con la v1.286 de `main` adentro): núcleo,
  app (pantallas y Robolectric), capturas y el APK, todo bien.

## La 1.2.1 y la página de la Navidad en la wiki (v1.288, 19-dic-2026)

Adaptación a la copia del cliente del 19-dic-2026 a las 02:52 UTC (cliente 2.0.0-20261219011734, wiki d13375ce9a, motor contenido
281, código 285b916034, nota de parche 1.2.1), bajada en la sesión con `herramientas/cliente-del-juego.py` antes de que la copiara el
workflow (Angel: «Al parecer hay una actualización»).

### Qué cambió en el juego

- **Catalizador de Runa** (1.2.1): la 25.ª lapidación seguida sin Legendaria da Legendaria; una Legendaria sigue Legendaria; la Poco
  común no baja y la Rara baja como mucho a Poco común; con el valor máximo, avisa y no cobra. Los Catalizadores usados vuelven por el
  correo (el zeny no). También: los nombres con letras especiales ya compran los Paquetes de Navidad, y una pieza libre con una carta
  presa vuelve a ser libre al sacar la carta.
- **Motor 281**: el estado Max Pain y las respuestas a ignorar en el chat (00d1 y 00d2). En los datos de la app no cambia ningún
  número: solo la versión del motor y 16 textos de la traducción.
- **La wiki explica la Navidad** («Natal 2026: O Natal Perdido de Lutie»), y confirma lo que hace la app desde la v1.286:
  - el Contrato del día (derrotar entre 2.000 y 3.000 monstruos según el nivel más alto de la cuenta y recuperar 30 materiales) se
    reclama en dos partes de 175 Campanas (la segunda, con 1 Galleta de Jengibre); completo y sin reclamar, sigue valiendo;
  - los materiales del Presente Maligno (hasta 120 por día; desde el 21-dic, la Fábrica de Presentes los hace regalos) son un contador
    del evento, no objetos de la mochila: la app no los puede vender ni guardar por error;
  - las Campanas y la Colección son de la cuenta. Con dos personajes de la misma cuenta, el segundo puede ver «Navidad: no pude
    reclamar…» de lo que ya reclamó el primero: no es un error;
  - de la Colección, el título, el marco y los trajes quedan en la cuenta; lo demás llega por el correo al que lo canjeó (los otros
    personajes pueden «Retirar» su copia: la app no lo hace).

### Qué cambia en la app

- `juego.json` con el motor 281, `catalogo-es.json` con la traducción de esta copia y los casos de `CatalogoOficialV242Test` rehechos.
- `BalanceV206Test` y `AdaptacionV273Test`: el motor 281.
- La app no lapida runas: la 1.2.1 no le cambia ninguna regla (lo devuelto llega por el correo, que ya retira).

### Lo que queda para Angel

- **Propuesta: la Galleta de Jengibre.** +20 % de EXP de base por 30 min, una a la vez, hasta el 10-ene; «o Bot não usa o Biscoito».
  La app podría comerla sola al cazar (1 por día de la Parte 2, y hasta 3 por día en la Tienda de Campanas a 15 Campanas). No lo hace
  todavía.
- La copia del workflow (rama `cliente-del-juego`) todavía no tiene esta versión; cuando la copie, la sesión automática verá «Nada que
  adaptar».

### Comprobado

- El núcleo entero en la sesión: 233 clases de prueba, 1.390 pruebas; fallaban solo las tres que fijan el motor, corregidas.

## El líder ya no se queda donde su apoyo no entra (v1.289, 19-dic-2026)

**Pedido** (Angel, con el diagnóstico): «Revisa el porque ahora no está curando al lider».

### Lo que pasó

- A las 20:50 la Acólita (Nv 39, el apoyo) quedó «A mano en el juego» y a las 20:54 la app la sacó del grupo por estar desconectada.
  Mientras no contaba, el nivel del grupo era el de la principal (Arquero, Nv 45, la líder). El plan de misiones tomó la Jornada del mapa
  de más nivel que abría para 45: el Bosque de Payon (10), que abre en el 40.
- La principal fue sola y murió ahí (20:56:19). A las 20:56:33 volvió la Acólita, con Nv 39. El Bosque de Payon (10) no le abre, así que
  cazó aparte en el Campo de Prontera (04), con la config de quien caza solo: ataca y se cura solo a ella.
- La principal revivió y volvió al Bosque de Payon (10). Con el piloto de misiones activo, tras morir siempre volvía a donde murió.
- El piloto seguía con ese mapa. Cada misión de la Jornada que no abre para el de menor nivel esperaba 2 min con su turno, y mientras el
  piloto tiene algo el autopiloto no cambia de mapa. El autopiloto ya proponía la Mazmorra de los Orcos (F2) («convendría …, pero el
  piloto…»), sin poder moverla.
- «Solo apoyo» está apagado para la Acólita en este diagnóstico (en el anterior estaba encendido). No es la causa: cazando aparte usa la
  config de quien caza solo con esa opción o sin ella, y con el grupo su papel ya es «solo apoyo» (Acólita con INT alta y Curar). Se
  guarda por ranura y se borra al cambiar la cuenta de la ranura o al cargar un perfil.

### Qué cambia

**1. La Jornada de un mapa que ya no abre para todos sale de la cola enseguida** (`PilotoDeMisiones`). Es lo que el piloto toma de
relleno: lo deja en cuanto el de menor nivel del grupo no entra a ese mapa, sin esperar 2 min por misión, y lo dice una vez en Actividad:
«Piloto: la Jornada en Bosque de Payon (10) abre en el nivel 40 y MordeSlime tiene 39: la dejo por ahora (2 misiones) y sigo en un mapa
que abra para todos.». A los 15 s el plan de misiones toma la Jornada de un mapa que abre para todos. La de ese mapa vuelve cuando abra
para todos.

**2. Lo demás que tomó solo espera sin frenar al grupo.** Una misión del Tablón, del Álbum o de habilidad cuyo monstruo solo vive en un
mapa que no abre para todos:

| Cómo está | Lo que hace el piloto |
|---|---|
| Aceptada | Espera sin el turno: «… abre en el nivel 40 y MordeSlime tiene 39; la sigo cuando abra para todos.». Le toca enseguida a lo siguiente y, si no hay más, el piloto no frena al autopiloto, al pase ni al equipo. |
| Sin aceptar | No la acepta («no la acepto hasta que abra para todos») y el plan la suelta: «Misiones solas: dejo «…» (con el nivel 39 ya no se puede hacer: su mapa no abre para todo el grupo).». Vuelve a tomarla cuando abra. |
| Su monstruo vive en otro mapa que abre | Se caza ahí, como antes (y no se suelta). |

La Historia que tomó solo, igual: espera sin el turno a que el mapa del paso abra para todos. Lo que eliges tú con «Hacer» va a su mapa,
como antes.

**3. Al revivir**, con el piloto de misiones, va al mapa donde caza el piloto ahora: si lo cambió mientras estaba muerta, directo ahí. Si
el piloto solo espera y el mapa donde murió no abre para alguien del grupo, va al mejor mapa del autopiloto que abre para todos (en
«Automático» y sin mapa fijado). Sin piloto, el autopiloto tampoco vuelve a un mapa que no abre para todo el grupo; antes, solo si ahí
era peligroso.

### Lo que queda (para Angel)

- Volver a encender «Solo apoyo» de la Acólita, si lo quieres, en Más ajustes › Grupo y acompañantes.
- Lo que eliges tú con «Hacer» sigue yendo a su mapa aunque no abra para todo el grupo, y el apoyo caza aparte mientras tanto. Si
  prefieres que también espere, dímelo.

### Comprobar en vivo

- Con la Acólita conectada y la principal en un mapa que no le abre: en Actividad, «Piloto: la Jornada en … abre en el nivel … y … tiene
  …: la dejo por ahora …». La principal pasa a un mapa que abre para las dos, la Acólita la sigue y solo apoya.

### Comprobado

- `MapaDelGrupoV289Test` (núcleo, 5 pruebas):
  - la Jornada tomada con 45 en el Bosque de Payon (10) sale de la cola con el apoyo en 39, sin esperar, y el piloto sigue con la de la
    Mazmorra de los Orcos (F2);
  - la Jornada que elegiste tú espera sin frenar a lo demás;
  - lo aceptado que tomó solo espera sin el turno y le toca a lo siguiente; si el monstruo vive en la Cueva de Payon (4), se caza ahí;
  - lo no aceptado no se acepta y el plan lo suelta (sin el nivel, como antes, no);
  - la Historia que tomó solo espera; la que pusiste tú va a su mapa.
- Las demás del piloto y del plan, igual (los textos de antes no cambian sin grupo). El núcleo entero: 234 archivos de prueba, 1.395
  pruebas, todas bien; con la v1.288 de `main` adentro (y la v1.290), 235 archivos y 1.399 pruebas, todas bien.
- «Pruebas» en la rama, la corrida 50437715307 (antes de mezclar la v1.288 de `main`, cuando esta versión se llamaba v1.288): núcleo,
  app (pantallas y Robolectric), capturas y el APK, todo bien.
- Con la v1.288 de `main` adentro, la corrida 50439407028 (la de la v1.290): también todo bien.

## El apoyo caza sola con el espacio de pelea aunque no tenga «Solo apoyo» (v1.290, 19-dic-2026)

**Pedido** (Angel): «Al terminar revisa en general que los soportes cambien de build o de página de atributos cuando cazen solos o cuando
entren a la plaza exp o zeny como ya se había arreglado antes, al parecer solo fue 1 builds...».

### Lo que pasaba

- Desde la v1.244, el apoyo de la línea del Acólito (Acólito, Sacerdote y sus transclases) caza sola con el espacio 2 de las builds de
  puntos, el de pelea (FUE, DES y AGI, con su propia build de puntos), y con el grupo vuelve al espacio 1, el de sus atributos de apoyo. A
  su Plaza de EXP o de Zeny entra con el espacio de pelea.
- La app decidía si era el apoyo con «Solo apoyo» o con su papel de ahora. Con el grupo, su papel es «solo apoyo». Pero cazando sola
  (aparte por el nivel, con el mapa del grupo cerrado o por su cuenta) y con la principal en su plaza, el papel se calcula con ella sola:
  «apoyo y ataque».
- Con ese papel y sin «Solo apoyo»:
  - no pasaba al espacio de pelea;
  - si ya estaba en él, al minuto volvía al de apoyo («ya no cazo con el espacio de pelea: vuelvo a mis atributos de siempre»);
  - entraba a su plaza con INT.
- Solo andaba con «Solo apoyo» encendido, o mientras le duraba la marca de «salió del grupo siendo el apoyo», que se perdía al reiniciar la
  app. Por eso parecía que servía para una sola: dependía de esa opción, no de la build.
- En el último diagnóstico, la Acólita (Nv 39, «Apoyo de lanzamiento rápido», «Solo apoyo» apagado) cazaba aparte en el Campo de Prontera
  (04) con «apoyo y ataque» e INT 49.

### Qué cambia

**Si es el apoyo lo dice también su build** (`VagaDePelea.esApoyo`). Es el apoyo si es de la línea del Acólito y su build no es de daño:
Esconjurar, Exorcista, Batalla con maza y Batalla crítica atacan también en grupo y no lo son. Es la misma regla con la que el reparto de
papeles le da «solo apoyo» en grupo (`DecisorDeRoles.soloApoyaEnGrupo`), y no cambia cuando caza sola. Sin build (todavía no llegó, o
«No seguir build»), lo dice su papel, como antes. «Solo apoyo» sigue valiendo.

| Cuándo | Antes (sin «Solo apoyo») | Ahora |
|---|---|---|
| Aparte por el nivel | Espacio 1, con INT | Espacio 2: «Builds de puntos: paso al espacio 2 (cazo sola para alcanzar al grupo: con FUE y DES mato mucho más que con INT)» |
| Con el mapa del grupo cerrado | Espacio 1 | Espacio 2: «… (cazo sola mientras el mapa del grupo no me abre: …)» |
| Por su cuenta | Espacio 1 | Espacio 2: «… (juego por mi cuenta: …)» |
| A su Plaza de EXP o de Zeny | Con sus atributos de apoyo y sus ataques | Con el espacio de pelea, a golpes («con el espacio de pelea de las builds de puntos: FUE, DES y AGI, a golpes») |
| Con el grupo | Espacio 1 | Espacio 1, igual |

Antes la línea decía «cazo sola para alcanzar al grupo» aunque cazara sola por otra cosa. Ahora dice por qué.

La principal de apoyo de la línea del Acólito entra a su plaza con el espacio de pelea por la misma regla.

**En el diagnóstico**, una línea con el espacio que usa cada uno, el que pide la app y por qué, junto a su build. Por ejemplo: «Builds de
puntos: espacio 2 en uso (cazo sola mientras el mapa del grupo no me abre: con FUE y DES mato mucho más que con INT)», o «espacio 1 en uso;
paso al 2 (…)». También dice cuándo la app no los cambia: con otro espacio en uso o con tus puntos guardados en el 2.

### Lo que queda (para Angel)

- La principal sola, sin grupo, sigue con sus atributos de siempre al cazar (como en la v1.244). Solo su plaza usa el espacio de pelea.
- El Bardo y la Odalisca de apoyo no tienen espacio de pelea (como en la v1.244).
- La build «Apoyo de lanzamiento rápido» dice «Magnus sola». El espacio de pelea es de maza, con INT 1: de Sacerdote, con Magnus Exorcismus
  aprendido, Magnus pegaría poco cazando sola. Hoy no pasa (la Acólita no tiene Magnus). Si prefieres que de Sacerdote cace sola con Magnus
  y sus atributos de siempre, dímelo.
- «Solo apoyo» ya no hace falta para el cambio de espacio. Sigue sirviendo para que nunca ataque en grupo.

### Comprobar en vivo

- Con la Acólita cazando aparte: en Actividad, «[MordeSlime] Builds de puntos: paso al espacio 2 (cazo sola …)». En el diagnóstico, en su
  parte, «Builds de puntos: espacio 2 en uso (…)». Al volver con el grupo, «paso al espacio 1 (con el grupo, con mis atributos de apoyo)».
- En su plaza: «Plaza de …: … voy sola (con el espacio de pelea de las builds de puntos: FUE, DES y AGI, a golpes)».

### Comprobado

- `EspacioDelApoyoV290Test` (núcleo, 3 pruebas):
  - la Acólita con «Apoyo de lanzamiento rápido» y sin «Solo apoyo» es «solo apoyo» con el grupo y «apoyo y ataque» sola. Antes, sola, no
    pedía espacio. Ahora pide el de pelea y, de vuelta con el grupo, el de apoyo. El Sacerdote y las transclases, igual;
  - las builds de daño, el Bardo, el Monje y sin build no cambian;
  - lo que dice según por qué caza sola.
- `SesionTest`, una prueba nueva:
  - sola con el papel «apoyo y ataque», pasa al espacio 2 y se queda ahí (antes volvía al 1 al minuto);
  - la línea del diagnóstico.
- `EspacioDePeleaV244Test` y las demás del espacio de pelea, igual. El núcleo entero, con la v1.288 de `main` adentro: 235 archivos de
  prueba, 1.399 pruebas, todas bien.
- «Pruebas» en la rama, la corrida 50439407028 (con la v1.288 de `main` y la v1.289 adentro): núcleo, app (pantallas y Robolectric),
  capturas y el APK, todo bien.

## Los Fragmentos de Catalizador, cambiados solos (v1.291, 19-dic-2026)

Angel: «Sí, haz que cambie los fragmentos sola».

### Cómo es en el juego

- Cazando caen **Fragmentos de Catalizador de Runa** («¡Encontraste un Fragmento de Catalizador de Runa! Junta 20 y cámbialos por un
  Catalizador de Runa (doble clic en el fragmento)»). Pesan 0 y no se venden. Cuánto caen lo decide el servidor: no está publicado.
- **20 Fragmentos = 1 Catalizador**, con doble clic en el fragmento. El juego no deja cambiarlos en medio de un intercambio con otro
  jugador ni con la mochila demasiado pesada (y no cobra nada).
- El **Catalizador** lapida una runa en la ventana de Runas: el atributo queda y se sortean de nuevo la rareza y el valor (1
  Catalizador y 2.000.000 de zeny, más 250.000 para quedarse con la anterior; sin RO Cash). Desde la 1.2.1, la 25.ª lapidación seguida
  sin Legendaria da Legendaria, la Legendaria sigue Legendaria, la Poco común no baja y la Rara baja como mucho a Poco común. Se puede
  intercambiar, vender en la tienda del jugador y en el Mercado, y guardar en el almacén.

### Qué hace la app

- `FragmentosDeCatalizador`: con 20 o más fragmentos en la mochila (entre todas las pilas), usa uno: el doble clic del juego es el uso de
  siempre (CZ_USE_ITEM 0x0439; el cliente no trata el fragmento aparte) y el cambio lo hace el servidor. Espera a ver en la mochila menos
  fragmentos o un Catalizador más; si en 15 s no cambia nada, no lo intenta en 30 min. Un cambio por vez: con 40, el segundo va después.
- Va en el tic de caza, con la conexión estable, fuera de mandados y viajes, y 3 s después de usar otra cosa (comparte la espera con
  la Cocina, la Goma y los objetos de EXP).
- En Actividad: «Fragmentos de Catalizador: cambié 20 por 1 Catalizador de Runa (tengo N; quedan M fragmentos).» o «… el juego no los
  cambió; lo intento otra vez en 30 min.».
- Ni los fragmentos ni el Catalizador van al almacén ni se venden (la app deja fuera todo lo de id 9.000.000 o más): se quedan en la
  mochila. **La app no lapida**: cada intento cuesta 2 millones y elegir la runa depende de la build.

### Comprobado

- `FragmentosDeCatalizadorV291Test` (núcleo, 4 pruebas): solo con 20 o más entre todas las pilas; usa uno, ve el cambio y sigue con
  los que alcanzan, uno por vez; si el juego no los cambia, espera 30 min; si el pedido no salió, no queda esperando.
- El núcleo entero en la sesión: 236 clases de prueba, 1.403 pruebas, todas bien.

## Cuentas iguales y varios grupos (v1.292, 19-dic-2026)

**Pedido** (Angel): «Lo siguiente que pediré será un cambio grande. 1.- No trates a la primer cuenta como cuenta principal. 2.- Se deberá
poder hacer más de un grupo, por si decido ir en 2 grupos diferentes y poder seleccionar a qué grupo pertenece cada uno. 3.- Necesito que
rediseñes la app y adaptes todos para que sea simple y todo este en orden sin que sea confunzo o este escondido todo. 4.- Revisa a detalle
que todos los cálculos se hagan correctamente, ya sea si se casa solo, si se caza en grupo o si se caza en varios grupos».

### Lo que pasaba

- La cuenta del lugar 1 era «la principal». Llevaba el grupo y el autopiloto. Las otras cinco eran «acompañantes».
- Había un solo grupo. Para que lo llevara otra cuenta, había que escribir su nombre como líder.
- Lo del grupo estaba repartido en tres partes de Ajustes, cada una por su lado:
  - «Cómo juegan tus cuentas»: Juntos, Cada uno o Solo principal;
  - «Tu grupo»: el nombre, quién va en el grupo y quién «Por su cuenta», y las reglas;
  - la lista «Cuentas».
- «Por su cuenta» también se marcaba en la ficha.
- Inicio, la notificación, Actividad y el informe decían «principal» y «acompañante».

### Qué cambia

**Todas las cuentas son iguales** (`TusGrupos`, núcleo). Se guardan hasta 6, de «Cuenta 1» a «Cuenta 6». Cada una juega de una de estas
formas:

| Dónde juega | Qué hace |
|---|---|
| En un grupo (1, 2 o 3) | El grupo se arma en el juego con 2 cuentas o más. Su líder lo crea, invita a las suyas, elige el mapa y lleva las misiones del grupo. Las demás la siguen. |
| Sola | Elige su mapa, hace sus misiones y va sola a la tienda (lo que antes era «Por su cuenta»). |
| Apagada | Queda guardada, pero no se conecta. |

- Cada grupo tiene su nombre en el juego. Vacío, usa el nombre de su líder, como «Criar grupo».
- El líder puede ser cualquiera de sus cuentas. Si no eliges ninguna, lo lleva la primera.
- Cada grupo tiene sus propias reglas: «EXP en partes iguales» y «Botín en bolsa común».
- Si un grupo tiene una sola cuenta, esa juega sola hasta que le agregues otra. Su fila dice «En Grupo 2, sola: agrega otra cuenta para
  armarlo».
- Con 6 cuentas caben hasta 3 grupos (3 de a 2).

**Quién lleva el autopiloto.** La app lleva una de las cuentas con el autopiloto completo: el mapa, las pociones y las habilidades de su
grupo, las misiones del grupo por turnos y la Torre. No se elige a mano:
- es la líder del primer grupo armado;
- sin grupos, es la primera cuenta que se conecta;
- cambia sola cuando cambias el líder o los grupos.

Al conectar, la app pone esa cuenta en el lugar 1, con su mapa fijado y su piloto de misiones. La que estaba ahí pasa al lugar que quedó
libre. Nadie cambia de grupo. Actividad lo anota: «Tus grupos: Bruma lleva Los de Payon con el autopiloto completo; Arkan pasa a la
cuenta 2 (sigue donde la pusiste).». Si cambias los grupos con la app conectada y la que lleva el autopiloto ya no es la misma, la app vuelve a
conectar todas: «Para eso vuelvo a conectar todas (unos segundos).».

**Los otros grupos.**
- Su líder elige el mapa con lo que rinde todo el grupo (`CazaEnGrupo`). El mapa tiene que abrirle a la de menos nivel y usa la regla de
  EXP de ese grupo. Lo vuelve a elegir cada 10 minutos y cuando sube de nivel cualquiera de las suyas.
- El modo del autopiloto vale también para ella, como para las que juegan solas desde la v1.269:
  - con «Automático», cambia de mapa sola cuando lleva media hora en el suyo;
  - con «Me pregunta», te avisa y espera «Ir» en su ficha;
  - si su mapa ya no le abre a la de menos nivel, se va enseguida.
- Las misiones de las suyas van en el piloto de su líder.
- Las suyas la siguen con las reglas de su grupo. Si su líder no está conectada, juegan solas.

**De lo de antes**, la primera vez que se abre:

| Antes | Ahora |
|---|---|
| «Juntos en grupo» | Todas al Grupo 1, menos las marcadas «Por su cuenta», que juegan solas. El líder escrito, si es una de tus cuentas, lleva el Grupo 1. El nombre y las reglas pasan al Grupo 1. |
| «Cada uno por su cuenta» | Todas solas. |
| «Solo la principal» | La Cuenta 1 sola y las demás apagadas. |
| La app recién instalada | Todas en el Grupo 1. |

- Los perfiles de antes se cargan igual: se arman con su grupo y sus «Por su cuenta».
- Los perfiles nuevos guardan también dónde juega cada cuenta y cómo es cada grupo.
- Cada personaje conserva su piloto de misiones aunque cambie de lugar (`PilotoDeMisiones.copiarDe`).

**La app, ordenada.**
- **Ajustes** empieza por «Cuentas y grupos», que reemplaza a «Cómo juegan tus cuentas», «Tu grupo» y «Cuentas»:
  - una tarjeta por grupo con:
    - su nombre y si está armado;
    - «Líder: Arkan · Bosque de Payon · 1,9 M EXP/h»;
    - sus cuentas, con una corona en la líder y un punto si está conectada;
    - su nombre en el juego y sus reglas;
    - lo que falta en el juego («Falta Vesper: …»);
  - después, las que juegan solas, las apagadas y «Agregar cuenta»;
  - al tocar una cuenta se abre:
    - «Dónde juega»: los grupos, Sola o Apagada;
    - «Que lleve el grupo» y «Solo apoyo»;
    - sus datos para copiar;
    - «Ver su ficha», «Cambiar datos» y «Quitar».
- **Grupo** (Inicio):
  - el tablero va por grupos, cada uno con su título («Grupo 2 · Cueva de Payon 1 · ≈1,6 M EXP/h»);
  - al final, las que juegan solas;
  - arriba, el nombre del grupo, «Tus grupos» o «Tus cuentas»;
  - con varios grupos, la barra pone en cada personaje el número de su grupo.
- **La ficha**:
  - arriba, «Pistolero · en Grupo 2», «líder de Grupo 1» o «sola»;
  - el cuadro «Juega» (o «Lleva», si es la líder) dice lo que hace («Grupo 2 · sigue a Lumen») y lleva a su cuenta en Ajustes;
  - el interruptor «Por su cuenta» ya no está ahí: ahora se elige «Sola» en Cuentas y grupos;
  - el estado dice «Lleva su grupo» o «Caza sola».
- **Conectar**:
  - la hoja de Cuentas muestra «Cuentas y grupos»;
  - si ya hay cuentas guardadas, el formulario para agregar otra aparece cerrado.
- **Cuenta nueva** (Crear cuenta y «Pegar»):
  - va al primer lugar libre y al primer grupo;
  - dice «Quedó en la app, en Grupo 1 con Arkan: entra al conectar.»;
  - su fila dice «En la app · Grupo 1».
- **«Copiar cuentas»**:
  - cada cuenta dice dónde juega: «Cuenta 1 · Grupo 1», «Cuenta 3 · sola» o «Cuenta 4 · apagada»;
  - el resumen dice, por ejemplo, «5 cuentas: 3 en la app y 2 sin usar».

**Sin «principal» ni «acompañante»** en lo que ve el jugador:

| Dónde | Cómo queda |
|---|---|
| La notificación | «4 cuentas en la app»; con el líder en el navegador, «2/4 cuentas conectadas · líder: Arkan» |
| Los avisos | «la cuenta 3 estaba detenida…», «Grupo: conecto también la cuenta 4 (…)», «Ahora lleva el grupo Bruma: olvido las muertes por mapa de la anterior…», «Se quitó la cuenta.» |
| El informe | «── Cuenta 1 · lleva el autopiloto ──», «Diagnóstico de la cuenta 1:», «── Config de la cuenta 1 ──» |
| El autopiloto y el farmeo | «la cuenta que lleva el grupo», «el equipo de las otras cuentas» |
| Las misiones en Inicio | «Misión de otra de tus cuentas» |
| El nombre de una cuenta sin personaje | «Tu cuenta» |

Por dentro, las claves y los nombres del código siguen como estaban.

### Los cálculos con varios grupos

Revisé cada cálculo cazando sola, en un grupo y en varios grupos. Estos daban mal con más de un grupo:

| Qué | Antes | Ahora |
|---|---|---|
| Los mapas de la líder de otro grupo (Mapas) | Como si cazara sola | Para su grupo: con la de menos nivel y su regla de EXP («Para el grupo de 2 · los mueve a todos») |
| Los mapas de una que sigue a la líder de otro grupo | Como si cazara sola | Los de su líder |
| AHORA de la líder de otro grupo | Solo su EXP | Su EXP más la de las suyas en ese mapa |
| La EXP por hora estimada (≈) de las de otro grupo | Como si cazaran solas | Su parte del grupo: la calcula su líder en ese mapa (vale 15 min) |
| «Botín en bolsa común» | La regla del primer grupo, para todas | La de su grupo. El botín lo recoge su líder. |
| Fijar, soltar, «Ir» y cazar un objeto | También a una que sigue a otra líder | Solo a la que elige su mapa (sola o líder). A la que sigue: «Bruma va con su grupo: el mapa lo elige quien lo lleva.» |
| Las misiones de una que sigue a la líder de otro grupo | Salían sin hacer | Salen en el piloto de su líder, que las lleva |
| El pase de una que sigue a la líder de otro grupo | «Caza X para su pase», como si cazara sola | Va con su grupo |
| «Hace las misiones sola» | También a las que siguen | Solo a la que elige su mapa |
| Los niveles atrás (Inicio y la ficha) | Contra todas las del grupo, también las de otro grupo | Contra las de su grupo; la que juega sola, contra todas |
| La Torre sin Fin | «Grupo de N» contando todas | Cuenta las del primer grupo armado: «Encendido · Los de Payon tiene 2: la Torre pide un grupo de exactamente 4» |
| La tarjeta del autopiloto en Ajustes | «Cazan en Bosque de Payon» aunque otro grupo cace en otro mapa | «Arkan y Bruma cazan en Bosque de Payon» |

Esto ya estaba bien y no cambia:
- la suma de cada grupo en su título de Inicio;
- «EXP de todos/h», que suma la parte de cada una;
- los cálculos del grupo del autopiloto, que dejan fuera a las de otros grupos y a las que juegan solas;
- quién juega sola y qué papel tiene cada una en el servicio.

### Lo que queda (para Angel)

- **Pase, cartas y equipo de los otros grupos.** Mientras una cuenta va con un grupo que no es el del autopiloto, su pase, sus cartas y su
  equipo esperan. Sí se cazan sus misiones y las del Eden, porque las lleva su líder. Propuesta: que la líder de cada grupo también las
  cace por turnos, como el primer grupo. Dime si lo quieres. (Hecho en la v1.294.)
- **La Torre sin Fin** es del grupo del autopiloto. (No era así: ver la v1.294.)
- **Para dejar un grupo en un mapa**, fíjaselo a su líder en Mapas.
- **Con el líder en el navegador**, todas van con él mientras tanto. Lo que elijas en Cuentas y grupos vale cuando conectes en la app.
- **Los monstruos por hora** en AHORA de la líder de otro grupo son los que mide su cuenta.

### Comprobar en vivo

- Ajustes › Cuentas y grupos: pasa una cuenta al Grupo 2 con otra. Su tarjeta dice «Líder: … · mapa · EXP/h». En Inicio sale su título
  con su mapa. En Actividad, su líder: «[Lumen] Llevo mi grupo a … (≈ … EXP y … z por hora entre las 2 del grupo).».
- Toca «Que lleve el grupo» en otra cuenta del primer grupo. Con la app conectada: «Para eso vuelvo a conectar todas (unos segundos).».
  Después, en Actividad: «Tus grupos: X lleva … con el autopiloto completo; Y pasa a la cuenta N (sigue donde la pusiste).».
- Con dos grupos y «Botín en bolsa común» apagado en uno: el botín de ese grupo lo recoge cada una. El del otro lo recoge su líder.
- La notificación, Actividad y el informe ya no dicen «principal» ni «acompañante».

### Comprobado

- `TusGruposV292Test` (núcleo, 17 pruebas):
  - el papel de cada cuenta, el líder (el elegido y la primera) y quién lleva el autopiloto;
  - el intercambio de lugares;
  - lo de antes («Juntos» con «Por su cuenta», «Cada uno», «Solo la principal», el líder escrito);
  - los textos y guardar y leer el reparto.
- `PerfilesTest`: los perfiles con su reparto y los de antes.
- `ListaDeCuentasV261Test`: con los textos nuevos («Cuenta 1 · Grupo 1»).
- El núcleo entero, con la v1.291 de `main` adentro: 237 archivos de prueba, 1.422 pruebas, todas bien.
- App (Robolectric):
  - `AppRealTest` 19/19, con la nueva `cuentasYGruposEnAjustes`: cada texto de Cuentas y grupos, el orden, el título, la cuenta nueva y
    «Copiar cuentas»;
  - `CapturasTest` 70/70, con tres capturas nuevas: `00j-grupo-dos-grupos`, `11e-ajustes-cuentas-y-grupos` y
    `01g-personaje-de-otro-grupo`.
- «Pruebas» en la rama, la corrida 50452673954 (con la v1.291 de `main` adentro): núcleo, app (pantallas y Robolectric), capturas y el
  APK, todo bien.

## La Galleta de jengibre, la Torre al día y el mineral primero (v1.293, 19-dic-2026)

**Pedido** (Angel, sobre el estudio del juego, `ESTUDIO_DEL_JUEGO.md` 1.1, 1.2 y 1.4): «Sí, haz la Galleta y la Torre; compra primero el
mineral».

### 1. La Galleta de jengibre

**En el juego** (la página de la Navidad en la wiki):
- Da +20 % de EXP de base por 30 min. Su estado es el 1935, «Galleta de jengibre».
- Se come una a la vez: la segunda se rechaza y no se gasta.
- Su tiempo corre aunque no estés cazando, y el bot del juego no la come («O Bot não usa o Biscoito»).
- Solo se come hasta el 10-ene. Queda atada al personaje.
- Llega 1 por día con la segunda parte del Contrato del día. La Tienda de Campanas vende 3 por día, a 15 Campanas.
- En la mochila, el juego en español la llama «Galleta bien horneada», igual que la galleta común (538). La app la reconoce por su
  número, el 12232.

**La app** (`BonoDeExp`):
- La Galleta es un objeto de EXP más. La come donde más EXP da: adentro de la Plaza de EXP o en el mapa que eligió el autopiloto.
- La come si no tiene su bono puesto, si la EXP de base todavía sube y hasta el 10-ene a la medianoche de Brasilia.
- Va después del manual de experiencia y de la comida de Halloween, y antes de la Bonificación de Daño.
- Con una en la mochila, o con su bono puesto, el autopiloto lleva al mapa que más EXP da, como con los manuales.
- En Actividad: «Galleta de jengibre: lo uso en Campos de Prontera, el que más EXP da (+20 % de EXP de base por 30 min; me quedan 2).» y
  «Galleta de jengibre: bono puesto (+20 % de EXP de base por 30 min).».

### 2. La Torre sin Fin: las dos reglas viejas

**En el juego:**
- Desde la 1.2.0 (18-dic), cada piso dura 20 min (eran 12) y la subida entera, 1 h 30 min. Si se acaba el tiempo del piso, el piso
  empieza de nuevo.
- Desde la 1.1.18 (16-dic), las entradas van por semana. Cada personaje tiene 2 gratis, 2 con el boleto y 1 por zeny, y vuelven el
  lunes a las 00:00 de Brasilia.
- El cliente decide si van por día o por semana con `regras.limite`: «semana» es por semana; sin él, por día
  (`definirOPeriodoDaTorre`).

**Lo que cambia en la app:**

| Qué | Antes | Ahora |
|---|---|---|
| Un piso que no sale | Salía a los 30 min en el mismo piso. Con los pisos de 12 min eran dos intentos y medio; con los de 20, salía a mitad del segundo | Sale a los 45 min: dos intentos enteros y 5 min de margen (`Torre.PISO_TRABADO_MS`). Que el piso empiece de nuevo no reinicia la cuenta |
| Sin los pisos del servidor | Salía tras 10 min sin derrotar ningún monstruo | Tras un piso entero, 20 min |
| Por día o por semana | Lo sacaba de `gratisPorDia` o `gratisPorSemana`, y no leía `limite` | Lee `regras.limite` como el cliente. Sin `limite`, lo de antes |
| Tras reiniciarse la app | Hasta ver la ventana contaba por día. Por semana, al día siguiente de subir podía subir otra vez | Al llegar la ventana vuelve a mirar si la semana ya está hecha. Si está hecha, no sube |

- Por semana, la app sube una vez y la segunda gratis queda para ti, como decía la v1.264. Los textos dicen «de esta semana» y «el
  lunes».
- En Actividad:
  - «Torre: llevo 45 min sin pasar el piso 7 (dos intentos de 20 min); salgo de la Torre.»;
  - si el líder ya está en Alberta y la ventana dice que la semana está hecha: «Torre: la subida de esta semana ya está hecha; la segunda
    gratis queda para ti. Vuelvo a cazar a …».
- Los comentarios del código quedan al día: 2 gratis por semana, amenaza de 15 a 100 millones de zeny por jugador, 20 min por piso,
  1 h 30 min por subida.

### 3. La Tienda de Campanas: el mineral primero (decisión 12)

**En el juego:**
- La ventana de la Navidad tiene la Colección, con 12 objetos sin atributos, y la Tienda de Campanas, con objetos de juego y un límite
  por cuenta:

| Objeto | Campanas | Límite |
|---|---|---|
| 100 Oridecon de la Cuenta | 150 | 5 en el evento |
| 100 Elunium de la Cuenta | 150 | 5 en el evento |
| Sello de Runa | 100 | 5 en el evento |
| Boleto de la Plaza de EXP | 250 | 3 en el evento |
| Boleto de la Plaza de MVP | 350 | 2 en el evento |
| Moneda de MVP | 675 | 2 en el evento |
| Galleta de jengibre | 15 | 3 por día |

- Todo se compra con el mismo pedido (`trocar` con la clave), llega por el correo y se paga hasta el 10-ene.
- El servidor manda la tienda en el mismo bloque que la Colección: `lojaDeSinos` y, para la Galleta, `loja`.
- Si `partes.loja.ligada` es false, no se compra nada, ni en la Colección: «A loja está em pausa. Seus Sinos estão guardados.».

**La app** (`CampanasDeLutie`) compra una cosa a la vez, en este orden:
1. **El mineral**, el Oridecon o el Elunium de la Cuenta. Lo reconoce por su número (9000124 y 9000125) o por el nombre. Compra el que
   más quede por comprar, así que van alternados.
   - Si no alcanzan las Campanas, las guarda para el mineral. Lo dice una vez por saldo.
2. **La Galleta**, si se va a comer: la EXP de base todavía sube, hay menos de 3 sin comer en la mochila y todavía se come. Compra
   hasta 3 por día.
3. **La Colección**: el objeto más barato, como antes.

- No compra los boletos, las Monedas de MVP ni el Sello de Runa: los boletos y las Monedas esperan las decisiones 14 y 15, y la app no
  resortea runas.
- Con la tienda en pausa, no compra nada y no pide la Colección.
- En Actividad:
  - «Navidad: compro 100 Oridecon de la Cuenta por 150 Campanas en la Tienda de Campanas (tengo 400; van 1 de 5).»;
  - «Navidad: compré 100 Oridecon de la Cuenta; llega por el correo.»;
  - «Navidad: guardo las Campanas para el mineral de la Tienda de Campanas (tengo 100; el próximo cuesta 150).»;
  - «Navidad: compro una Galleta de jengibre por 15 Campanas en la Tienda de Campanas (tengo 60; hoy van 1 de 3).».
- Cuando el juego dice que no:

| Por qué | Qué hace la app |
|---|---|
| Llegó al límite del evento | No lo pide más: «(ya compré todas las del evento)» |
| Ya compró las Galletas de hoy | Vuelve a medianoche de Brasilia: «(ya compré las de hoy)» |
| La tienda está en pausa | Lo vuelve a mirar en 6 h (antes, nunca) |
| Faltan Campanas | Lo vuelve a intentar cuando cambia el saldo |
| Otra cosa, como el correo lleno | Lo vuelve a intentar en 30 min. Un mineral rechazado por eso no frena las demás compras mientras espera |

- El mineral cuesta 1.500 Campanas por cuenta: unos 4 o 5 días de contratos completos (350 por día). Después siguen las Galletas y la
  Colección.

### Lo que queda (para Angel)

- **Las Galletas de la tienda esperan al mineral.** Mientras falte mineral, solo se come la del contrato, 1 por día. Es el orden que
  aprobaste («compra primero el mineral»). Si prefieres comprar las Galletas antes, dímelo: son 45 Campanas por día.
- **La Torre por semana.** La app sube una vez por semana y la segunda gratis queda para ti. Si quieres que use las dos, dímelo.
- **Sin comprobar.** Falta ver en vivo:
  - el número y el nombre que manda el servidor para el mineral. Si no fueran ni el 9000124 o el 9000125 ni dijeran «Oridecon» o
    «Elunium», la app no lo reconocería y seguiría como si no hubiera mineral: Galletas y Colección;
  - el `limite` de la Torre.

### Comprobar en vivo

- Con Campanas, en Actividad: «Navidad: compro 100 Oridecon de la Cuenta …» o «Navidad: guardo las Campanas para el mineral …». Al
  retirar el correo, el Oridecon de la Cuenta en la mochila.
- Con una Galleta en la mochila, cazando en el mapa de más EXP: «Galleta de jengibre: lo uso en …» y «… bono puesto …». En los estados
  del personaje, el ícono de la Galleta.
- Torre, en el diagnóstico: después de subir, «la subida de esta semana ya está hecha».

### Comprobado

- `GalletaDeJengibreV293Test` (núcleo, 6 pruebas):
  - el número, el estado, el nombre y el efecto de la Galleta;
  - se come donde más EXP da y sin su bono puesto;
  - va después del manual y antes de la Bonificación de Daño, y solo hasta el 10-ene;
  - con su bono puesto, el autopiloto quiere el mapa de más EXP;
  - la come y espera a ver su bono.
- `TorreV293Test` (núcleo, 6 pruebas):
  - los pisos de 20 min y la salida a los 45;
  - `regras.limite` como el cliente («semana» por semana, otro por día, sin él lo de antes);
  - otro piso vuelve a contar desde cero;
  - sin los pisos del servidor, sale tras un piso entero sin derrotar nada;
  - con la semana hecha, el líder no la inicia y lo dice.
- `TorreTest.porSemanaSubeUnaVezAunqueSeReinicieLaApp`: por semana, tras reiniciarse la app, no vuelve a subir al día siguiente.
- `NatalDeLutieV293Test` (núcleo, 9 pruebas):
  - lee la tienda y la Galleta como el cliente;
  - el mineral primero, el que más quede por comprar, y sin Campanas para él las guarda;
  - sin mineral, la Galleta que se come y después la Colección;
  - no compra los boletos, la Moneda ni el Sello;
  - lo que hace con cada rechazo: la Galleta de hoy agotada vuelve mañana, el mineral que llegó al límite no se pide más y el rechazado
    por otra cosa no traba lo demás;
  - con la tienda en pausa no compra nada.
- Siguen bien las de antes: `NatalDeLutieV286Test`, `TorreNatalV286Test`, `BonoDeExpV264Test` y `TorreTest`.
- El núcleo entero: 240 archivos de prueba, 1.444 pruebas, todas bien.
- «Pruebas» en la rama, la corrida 50456330798: núcleo, app (pantallas y Robolectric), capturas y el APK, todo bien.

## El pase, las cartas y el equipo de cada grupo (v1.294, 19-dic-2026)

**Pedido** (Angel, sobre lo que quedó de la v1.292): «¿A qué te refieres a que una cuenta va en un grupo que no es del autopiloto? Se
supone que la app es para que todo se automatice». Es la decisión 11 de `PLAN_PROGRESION.md`. En la rama salió primero como v1.293, pero
`main` ya había usado ese número para «La Galleta de jengibre, la Torre al día y el mineral primero».

### Lo que pasaba

En todos los grupos la app ya elegía el mapa del grupo y movía a todas. También repartía quién cura y quién ataca, hacía las misiones
(también las del Eden), compraba, vendía, guardaba en el almacén, refinaba, comía y subía de clase.

Lo que no hacía en los grupos 2 y 3 era cazar a propósito tres cosas: el monstruo del Pase de Batalla, las cartas del Álbum y las piezas
de la build. Mientras una cuenta iba con la líder de otro grupo, eso esperaba. La líder lo soltaba: «lleva su grupo: el mapa es el del
grupo».

### Qué cambia

**La líder de cada grupo lo caza para todas las de su grupo**, como el grupo del autopiloto (`CazaPorSuCuenta.elegirEnGrupo`). Va en
el mismo orden que una cuenta sola, antes que su mapa:

| Qué | Cómo se elige con su grupo |
|---|---|
| Las piezas | Las de la build de todas. Gana el mapa donde el grupo junto saca más piezas útiles por hora, con la regla «Botín en bolsa común» de su grupo (`PlanDeFarmeo`). |
| El pase | El monstruo que más de ellas necesitan (`PilotoDelPase.elegir`). Se deja si una hora cazándolo vale menos del 40 % de una en el mejor mapa del grupo, como el del autopiloto. |
| Las cartas | La que más cartas útiles le da por hora al grupo. De lo que cae, cuenta la parte de las que la necesitan (`PilotoDeCartas.rinde`). Se sigue con la misma mientras otra no rinda 1,5 veces más. |

- **Lo que rinde es el del grupo entero**, como cuando elige el mapa del grupo (`CazaEnGrupo`): los papeles, los buffs que se dan y la
  regla «EXP en partes iguales» de su grupo. Los mapas tienen que abrirle a la de menos nivel. Los agresivos que el grupo vence no se
  ignoran (`Ignorados.proteger`).
- **Quiénes cuentan:** la líder y las que la siguen. Las que cazan aparte por el nivel no cuentan: van por su lado hasta que vuelven.
  Una que tiene apagado un interruptor en su ficha caza con el grupo igual, pero lo suyo de eso no se busca.
- **Van juntas.** La líder viaja con la config de su papel en el grupo, ignorando todo menos lo que busca. Las que la siguen van con ella
  e ignoran lo mismo; su config se rehace enseguida, sin esperar el minuto de siempre. Al terminar, todas vuelven a lo de antes.
- **La Goma de Mascar.** Buscando las piezas, en el mapa de la salida, la usan las del grupo que pegan, como en el grupo del autopiloto.
  Fuera de ese mapa, o al cambiar de grupo, se apaga.
- **El tope del día** de «Farmear el equipo» es el de la líder.
- **Se vuelve a elegir** cada 15 min, cuando sube de nivel cualquiera de ellas y cuando cambian las de su grupo (entra, sale o se queda
  atrás una). En ese último caso: «[Lumen] Pase: dejo Poring: cambiaron las de su grupo: lo vuelvo a elegir para todas.». Si queda sola,
  lo elige para ella sola.
- **Se deja** como lo de una sola. El pase, cuando ya no le falta ese monstruo a ninguna. La carta, cuando ya la tienen todas las que la
  buscaban. El equipo, cuando se acaba el tope. También al apagar el interruptor, si murió dos veces en una hora en ese mapa, con 20 min
  ahí sin que avance el pase (contando lo que les falta a todas) o si no llegó al mapa en 3 viajes.
- **Lo de las misiones va antes**, como en una cuenta sola. El piloto de la líder lleva también las misiones de las que la siguen. Lo de
  relleno (la Jornada, los contratos que se repiten) cede al equipo y al pase; las cartas esperan a las misiones.
- Con el mapa fijado a la líder, lo del grupo espera: «Lo fijaste: se queda en … hasta que lo sueltes. Lo de su grupo (el pase, las
  cartas, el equipo) espera.».
- **Una cuenta que cambia de grupo o de líder** suelta lo que cazaba, que se vuelve a elegir con su grupo de ahora. Antes, la que pasaba a
  seguir a otra se quedaba con lo que había elegido para ella.

**Lo que se ve:**

| Dónde | Texto |
|---|---|
| Actividad, al elegir | «[Lumen] Pase: caza Poring en … · Lumen 3/10 · Vesper 15/20 (con su grupo).» |
| Actividad, las piezas | «[Lumen] Equipo: busca Sandalias [1] para Lumen (una cada 29 min) en Monte Mjolnir (01) (con su grupo).» |
| Actividad, las cartas | «[Lumen] Cartas: busca Carta … de … en … (una cada …) · la necesitan: Lumen, Vesper (con su grupo).» |
| Actividad, el viaje | «[Lumen] Pase: caza Poring en … (~240 por hora): voy para allá con mi grupo; después volvemos a nuestro mapa.» |
| Actividad, sin nada | «[Lumen] Lo de su grupo (equipo, cartas, pase): nada que cazar ahora. Pase: a ninguna de su grupo le quedan misiones de cazar que sumen XP. …» |
| La ficha de la líder y de las que la siguen, en ese mapa | «Por el pase del grupo en …», «Por el equipo del grupo en …» o «Por una carta en …» |
| Mapas › AHORA, de cualquiera de ellas | «AHORA · POR EL PASE DEL GRUPO», «AHORA · POR EL EQUIPO DEL GRUPO» o «AHORA · POR UNA CARTA» |
| El pase de la que la sigue | «El grupo caza Poring para el pase». En la v1.292 no salía nada. |

Lo de una cuenta sola no cambia: «Por su pase», «(por su cuenta)», «Caza Poring para su pase».

**La Torre sin Fin.** Ya la subía cualquier grupo de 4 que lleve una de tus cuentas: la empieza la líder del grupo del juego. En la v1.292
escribí que era solo del grupo del autopiloto, y no es así. Lo que estaba mal era el texto de Ajustes: solo miraba el primer grupo. Con un
Grupo 2 de 4 decía «Los de Payon tiene 2: la Torre pide un grupo de exactamente 4». Ahora mira todos los grupos. Si ninguno tiene 4, dice
cuántas tiene cada uno: «Los de Payon tiene 2 y Grupo 2 tiene 3: la Torre pide un grupo de exactamente 4». Con tres grupos: «Grupo 1 tiene 2,
Los de Payon tiene 2 y Grupo 3 tiene 2: …».

### Lo que queda (para Angel)

- **El tope de «Farmear el equipo»** de un grupo es el de su líder. El de las que la siguen no se gasta mientras van con ella.
- **Las que cazan aparte por el nivel** no cuentan para lo del grupo mientras están aparte. Lo suyo espera hasta que vuelven.

### Comprobar en vivo

- Con «Misiones del Pase de Batalla» encendido y un Grupo 2 de dos, a las que les falta el mismo monstruo. En Actividad, su líder: «[…]
  Pase: caza … · A x/y · B x/y (con su grupo).» y «… voy para allá con mi grupo …». Las dos van al mapa. En la ficha de cada una: «Por el
  pase del grupo en …». En el pase de la que la sigue: «El grupo caza … para el pase».
- Con «Farmear el equipo» y una pieza que le falte a la que sigue: «Equipo: busca … para <la que sigue> …». En ese mapa, las que pegan
  usan su Goma de Mascar si la tienen.
- Saca a la que sigue del Grupo 2 en Cuentas y grupos: «… cambiaron las de su grupo …» o, si la líder queda sola, «… ya no lleva a nadie:
  lo vuelvo a elegir para ella sola.».

### Comprobado

- `CazaPorSuCuentaV294Test` (núcleo, 6 pruebas):
  - el pase: el monstruo que más de ellas necesitan, a quién le falta cuánto, el mismo mapa que una sola y seguir con el mismo;
  - el pase sin mapa seguro, que no compensa o sin misiones, con los textos del grupo;
  - las cartas: la parte de las que la necesitan y «la necesitan: …»;
  - las piezas de todas, «para …» y el interruptor apagado en una ficha;
  - cuándo sigue lo del grupo (`sigueEnGrupo`);
  - el orden con los motivos de todas.
- `CazaPorSuCuentaV274Test`: lo de una cuenta sola, igual (8 pruebas).
- `AppRealTest.otroGrupoCazaElPaseDeTodas` (app, Robolectric): las fichas de la líder y de la que la sigue, su pase, «AHORA · POR EL PASE
  DEL GRUPO», la que se fue a otro mapa y lo de una sola como antes.
- `AppRealTest.laTorreMiraTodosLosGrupos` (app, Robolectric): con seis cuentas, un Grupo 2 de 4 sube la Torre aunque el Grupo 1 tenga 2;
  sin ninguno de 4, el aviso nombra a todos («Grupo 1 tiene 2, Los de Payon tiene 2 y Grupo 3 tiene 2»); todas solas.
- El núcleo entero, con la v1.293 de `main` adentro: 241 archivos de prueba, 1.450 pruebas, todas bien. La app: `AppRealTest` 21/21 y
  `CapturasTest` 70/70.
- «Pruebas» en la rama, la corrida 50457904660 (con la v1.293 de `main` adentro): núcleo, app (pantallas y Robolectric), capturas y el
  APK, todo bien.

## Las builds que van juntas (v1.295, 20-dic-2026)

**Pedido** (Angel): «Necesito que las builds de la app las organices para saber cuales son las mejores, las mejores en duo y las mejores
en grupo etc para saber cuál escoger con cual». Sobre la primera guía, que decía dónde cazaba cada grupo al final: «no quiero un duo para
una mazmorra, es en general en todo, que se complementen para todo». Y sí a llevarlo a la app, para que al armar un grupo diga qué build
va con cuál.

### Cómo se mide un grupo (`BuildsQueVanJuntas`, núcleo)

- **Cada build, como la deja seguirla la app**, a 14 niveles (15, 25, 35, 45, 52, 58, 64, 70, 76, 82, 87, 91, 94 y 97): los atributos de
  sus fases, sus habilidades en su orden con los puntos de su nivel de clase, el equipo de su fase con el refino de ese nivel (+4 a +9)
  y sus buffs al grupo. Primera clase hasta el 55; después, la segunda.
- **En todos los mapas de su nivel, no en el mejor.** Los que abren a ese nivel y tienen monstruos (sin contar jefes) de nivel medio entre
  15 menos y 10 más: de 8 a 50 mapas por nivel. En cada uno cazan juntas con el motor de grupo de la app (`CazaEnGrupo`): el reparto de
  EXP del juego (+25 % por cada una más que pega), los papeles y los buffs que se dan.
- **Cuenta la que menos saca.** De cada mapa, la EXP por hora de la que menos saca. Lo arriesgado vale la mitad y lo que las puede matar,
  cero. El promedio de todos los mapas de ese nivel.
- **Horas hasta el 99:** la EXP de cada tramo de niveles entre ese promedio. **Aguanta:** la parte de esos mapas en que cazan seguras o con
  pociones. Gana el grupo con menos tramos sin ningún mapa que aguante y, después, con menos horas.

Así gana el grupo que rinde en cualquier parte: una pega fuerte y la otra la mantiene viva o mata lo que a la primera le cuesta. No el que
brilla en una mazmorra. Una que solo apoya y no pega baja a todas: sin ella no hay +25 %.

**Lo que salió** con las 54 builds: todas solas, las 1.485 parejas, los 27.720 tríos y, de 4 a 6, los mejores tríos más una:

| Cuántas | Las que mejor van juntas | Horas al 99 | Más rápido que el Monje solo |
|---|---|---|---|
| 1 | Monje — Combo | 1.352 | — |
| 2 | Bardo (cualquiera que pegue) + Monje — Combo | 674 | ×2,0 |
| 3 | Bardo + Monje — Combo + Superprincipiante — Mago | 413 | ×3,3 |
| 4 | Bardo y Bailarina de Percepción Mental + Hechicero — Trueno de Jupitel + Sacerdote — Batalla con maza | 261 | ×5,2 |
| 5 | Bardo y Bailarina de Percepción Mental + Sacerdote — Exorcizar + Superprincipiante — Mago + Cruzado — Gran Cruz | 180 | ×7,5 |
| 6 | Las de 5 y una más que pegue | 163 | ×8,3 |

El dúo de Percepción Mental (+50 % de EXP a todo el grupo) solo suena con el Bardo y la Bailarina juntos: por eso aparece desde 4.

### En la app

- **Ajustes › Cuentas y grupos**, en la tarjeta de cada grupo de 2 o más: **«Builds que van juntas»**. Con la clase de cada cuenta del
  grupo, la build de cada una que mejor deja al grupo, desde el nivel de la que va más atrás hasta el 99. Por cuenta: «Arkan ·
  Espadachín», la build que le conviene (en color si cambia) y «Ahora: …» o «Ahora no sigue build»; si ya la sigue, ✓. Abajo, cuánto
  ganan: «Con estas suben un 38 % más rápido que con las de ahora y aguantan el 61 % de los mapas de su nivel (ahora, el 44 %).». Si ya
  siguen las mejores: «Ya siguen las que mejor van juntas: …». Si en algún tramo no aguantan ningún mapa, lo dice: «les falta quien
  aguante o cure».
- **«Usar estas builds»** («Usar esta build» si cambia una): cada cuenta que tiene que cambiar sigue la sugerida, como al elegirla a mano.
- **Elegir build** marca la sugerida con «La que mejor va con su grupo».
- **Cómo elige** (`BuildsQueVanJuntas.sugerir`): empieza por la build de ahora de cada una (sin ninguna, la que mejor rinde sola de su
  clase) y prueba, una a la vez, cada build de su clase con las de las demás fijas. Como el dúo no suena con una sola, el Bardo y la
  Bailarina que saben el mismo dúo se prueban de a dos. Da otra vuelta mientras algo mejore (hasta 3). Un grupo de 5 tarda unos 3 s; se
  calcula aparte, sin frenar Mapas, y mientras tanto dice «calculando…». Se vuelve a calcular si cambian sus clases, sus builds o el nivel
  de la que va más atrás.
- **Las cuentas sin conectar** no cuentan (no se sabe su clase): «Sin contar a Cuenta 3: conéctala para saber su clase.». Con menos de 2
  con clase: «Conecta las cuentas del grupo: …».

### Lo que queda (para Angel)

- **No cambia la build sola.** La sugiere y la cambia «Usar estas builds». Si quieres, la app la puede usar sola al armar un grupo, o
  avisar en Actividad cuando haya una mejor.
- **Es para la clase de ahora.** Una cuenta que todavía es Acólito puede ir a Monje o a Sacerdote: elige entre las builds de las dos y se
  queda con la que mejor va, sin preguntarte cuál prefieres.
- **El equipo es el de su fase**, con el refino típico de su nivel: no mira lo que tiene cada una en la mochila ni sus cartas.

### Comprobar en vivo

- Con dos cuentas conectadas en el Grupo 1, en Ajustes › Cuentas y grupos: «Builds que van juntas» dice «calculando…» unos segundos y
  después muestra la build de cada una. Toca «Usar estas builds» y mira en la ficha de cada una que sigue la sugerida.
- En la ficha › Build › Elegir build, la sugerida lleva «La que mejor va con su grupo».
- Saca una del grupo o cámbiale la build: se vuelve a calcular.

### Comprobado

- `BuildsQueVanJuntasV295Test` (núcleo, 4 pruebas):
  - los mapas de cada nivel: 5 o más, abiertos y con monstruos de su nivel;
  - el Monje con un Bardo que pega sube más rápido que solo y que con un Sacerdote que solo cura;
  - con Bardo, Bailarina, Sacerdote, Superprincipiante y Cruzado, el Bardo y la Bailarina salen con la Percepción Mental, y ninguna otra
    build de ninguna deja mejor al grupo;
  - el orden, la que no tiene build, la comparación con las de ahora y cortar a mitad.
- Las cifras del núcleo son las mismas del cálculo de la guía (Monje solo 1.351,67 h; Bardo y Monje 674,16 h; los cinco de arriba 180,39 h).
- `AppRealTest.buildsQueVanJuntasDelGrupo` (app, Robolectric, con el cálculo de verdad): la principal (Espadachín) y una Acólita en el
  Grupo 1 y una tercera sin conectar. Primero «calculando»; después una build de su clase para cada una, sin contar a la que falta, y
  Elegir build marca la sugerida. «Usar estas builds» la pone. Sola en su grupo, no sale.
- `CapturasTest`: «11f-ajustes-builds-que-van-juntas», «11g-…-calculando» y «17b-elegir-build-con-su-grupo».
- Todo en esta sesión, con un SDK de Android bajado aquí: el núcleo entero (242 archivos de prueba, 1.454 pruebas), la app (`AppRealTest`
  22/22, `CapturasTest` 73/73 y las demás, 115 en total) y el APK final, todo bien. «Pruebas» de GitHub no arrancó en la rama: GitHub
  no inicia los trabajos por un problema de pago de la cuenta («recent account payments have failed or your spending limit needs to be
  increased»). Mientras siga así, el merge a `main` tampoco compila ni publica el APK.

## La build que va con las de su grupo (v1.296, 20-dic-2026)

**Pedido** (Angel): «Puedes hacerlo más inteligente, es decir si seleccióno la builds de uno, en el otro personaje me aparezcan las mejores
para hacer su combinación?». Y, de la guía, separarlas en tiers: «SSS S A B C etc.».

### Elegir build, ordenada por su grupo

- **En la ficha › Build › Elegir build**, las builds de su clase salen de la que mejor va con las que siguen ahora las demás de su grupo a
  la que peor. Se miden como en la v1.295: en todos los mapas de su nivel, desde el nivel de la que va más atrás hasta el 99, contando la
  que menos saca (`BuildsQueVanJuntas.conLasDemas`). Arriba dice con quién: «Ordenadas por cómo van con Bruma (Mandoble · FUE y AGI) y
  Lumen (Sacerdote · Batalla con maza), en todos los mapas de su nivel.».
- **Cada una con su tier**, como en la guía: SSS (90 puntos o más), SS (75), S (60), A (45), B (30), C (15), D y F. Los puntos: 100 × las
  horas de la mejor entre las suyas. F: en algún tramo de niveles no les queda ningún mapa que aguanten y con la mejor sí. Al lado: «La que
  mejor va con su grupo», «Casi igual que la mejor» (menos de 2 % más lenta), «Suben un 64 % más lento» o «Aguantan menos: en algún tramo
  de niveles no les queda ningún mapa».
- **Así, eliges la de una y en la otra salen primero las que mejor combinan con esa.** Con un Bardo que pega (Ataque rápido), en la
  Acólita salen Monje — Combo (674 h al 99, SSS) y Sacerdote — Batalla con maza (743 h, SSS) arriba; Sacerdote — Apoyo de grupo, que solo
  cura, abajo (D). Con una Bailarina de Percepción Mental, un Superprincipiante y un Sacerdote, el primer Bardo es el que sabe la misma
  Percepción Mental (265 h, SSS); el de Ataque rápido, 375 h (S).
- **Las que no cuentan:** las de su grupo que no siguen build o no están conectadas, con «Sin contar a Vesper: no sigue build o no está
  conectada.». Si ninguna de las demás sigue build: «Cuando las demás de su grupo sigan una build, aquí salen ordenadas por cómo van con
  ellas.», y la lista como antes.
- Se calcula aparte (unos segundos con 6 o 7 builds de su clase); mientras tanto, «Calculando cómo va cada una con …» y la lista en el
  orden de siempre. Se vuelve a calcular si cambian las builds de las demás, su clase o el nivel de la que va más atrás.

### «Builds que van juntas» respeta las que eliges tú

- **Las que elegiste tú quedan.** En la tarjeta del grupo (Ajustes › Cuentas y grupos), una cuenta cuya build elegiste a mano en Elegir
  build no cambia: «La elegiste tú: queda así», y las demás se eligen alrededor de esa (`BuildsQueVanJuntas.Miembro.fija`). Las que la app
  eligió sola (al entrar, por su clase) sí se pueden cambiar. «Usar estas builds» solo cambia esas.
- **El tier del grupo** al lado del título: el de las sugeridas contra lo mejor que podrían ser cambiando todas.
- **Si cambiar una de las tuyas ayudaría**, lo dice (desde un 5 % más rápido, o si así aguantan un tramo de niveles más): «Cambiando
  también la de Bruma (a Espada y escudo · VIT), suben un 12 % más rápido. Elige otra en su ficha si quieres: «Elegir build» las ordena por
  cómo van con su grupo.» (`Sugerencia.sinFijar`).
- Las que pones con «Usar estas builds» quedan como elegidas por ti (es lo que hace Elegir build): si más adelante, con otros niveles,
  conviene otra, la tarjeta lo dice con «Cambiando también…».
- «La que mejor va con su grupo» en Elegir build ya no es la sugerida de la tarjeta: es la primera con las builds que siguen ahora las
  demás. Con las de la tarjeta puestas, es la misma.

### Lo que queda (para Angel)

- **Una cuenta que es Acólito** se ordena entre las builds de Monje y de Sacerdote juntas, porque las dos empiezan igual: la primera puede
  ser de cualquiera de los dos caminos.
- **No hay botón para soltar una elegida por ti** en la tarjeta: se cambia en su ficha. Si quieres, «Usar estas builds» puede ofrecer
  también cambiar las tuyas cuando «Cambiando también…» gane mucho.

### Comprobar en vivo

- Con dos cuentas conectadas en el Grupo 1: elige a mano la build de una. En la ficha de la otra › Build › Elegir build, unos segundos con
  «Calculando…» y después sus builds ordenadas, cada una con su tier; la primera, «La que mejor va con su grupo».
- En Ajustes › Cuentas y grupos, la que elegiste dice «La elegiste tú: queda así» y la otra trae la sugerida. «Usar estas builds» no
  toca la tuya.

### Comprobado

- `BuildsQueVanJuntasV296Test` (núcleo, 5 pruebas): los cortes de los tiers; con la Bailarina de Percepción Mental, el Superprincipiante y
  el Sacerdote, el primer Bardo sabe la Percepción Mental y la lista va en orden; con otra Bailarina, ya no; sin builds en las demás, nada;
  la Acólita con el Bardo de Ataque rápido (Monje — Combo primero, Apoyo de grupo en D); una fija queda y `sinFijar` la cambia y es más
  rápido, y la sugerida del Bardo es la primera de `conLasDemas`. `BuildsQueVanJuntasV295Test` sigue igual.
- `AppRealTest.buildsQueVanJuntasDelGrupo` (Robolectric, con el cálculo de verdad): sin builds en las demás, Elegir build dice a quién no
  cuenta; con la de la principal, la Acólita ordena todas las builds de su clase y la primera es SSS; al elegir a mano otra build para la
  principal, la tarjeta la deja fija y la primera de la Acólita es la sugerida de la tarjeta.
- `CapturasTest`: «11f-ajustes-builds-que-van-juntas» (con una fija, el tier y «Cambiando también…»), «17b-elegir-build-con-su-grupo» y
  «17c-elegir-build-con-su-grupo-calculando».
- Todo en esta sesión, con el SDK de Android bajado aquí: el núcleo entero (243 archivos de prueba, 1.459 pruebas), la app (`AppRealTest`
  22/22, `CapturasTest` 74/74 y las demás, 116 en total) y el APK final, todo bien. «Pruebas» de GitHub sigue sin arrancar por el pago
  de la cuenta (como en la v1.295).

## GitHub gratis otra vez (v1.297, 20-dic-2026)

**Pedido** (Angel): «Mmmm, pensé que era gratis». Y sí a dejar de gastar y a borrar lo guardado.

### Por qué se paró

El repositorio es privado: GitHub da gratis 2.000 minutos y 500 MB de almacenamiento al mes, y sin tarjeta, al acabarse uno, deja de
arrancar los trabajos («recent account payments have failed or your spending limit needs to be increased»). No cobra nada. Desde el 19 de
diciembre a las 21:31 UTC no corría nada: ni «Pruebas», ni «Compilar APK», ni la copia del cliente del juego.

- **Minutos de diciembre:** unos 1.670 (Pruebas 865, Compilar APK 669, la copia del cliente 11). A ese ritmo, unos 2.600 al mes.
- **Almacenamiento:** 1,36 GB de artefactos guardados 7 días: 73 copias del APK (775 MB), que ya estaban en Releases, y 40 paquetes de
  capturas (583 MB).

### Lo que cambió

- **Borrados los 118 artefactos** (1,36 GB).
- **«Compilar APK» ya no guarda el APK como artefacto:** está en Releases, que no cuenta en los 500 MB.
- **Las capturas de «Pruebas» se guardan un día** (antes, 7): unos 15 MB cada vez.
- **«Compilar APK» no repite las pruebas si «Pruebas» ya pasó con el mismo código:** busca, entre las últimas 30 corridas buenas de
  «Pruebas», un commit que esté dentro del de `main` y del que solo cambien archivos `.md` después (los que «Pruebas» no mira). Si lo
  encuentra, compila y publica sin probar otra vez (unos 7 minutos menos por entrega). Con un merge de squash no lo hay y prueba como antes.
- **«Pruebas» importa la metadata de habilidades de la wiki archivada** antes de probar, como «Compilar APK»: así prueba el mismo código
  que se publica (`conocimiento.json`, que usa `AsesorDeBuild`).
- **Una entrega a la vez en «Compilar APK»:** si llegan varias seguidas, la que espera se reemplaza por la última. La que está corriendo
  no se corta (podría quedar a medio publicar). «Pruebas» ya cancelaba la vieja de la misma rama.
- `CLAUDE.md` (Entrega) lo dice para las sesiones que vengan.

Con eso, unos 1.500 minutos al mes y casi nada de almacenamiento.

### Lo que queda (para Angel)

- **Puede seguir frenado hasta el 1 de enero:** el almacenamiento se cuenta por horas a lo largo del mes, y lo de diciembre ya se gastó.
  En Settings › Billing and plans › Usage se ve qué se acabó. Cuando vuelva a arrancar, la v1.295 a la v1.297 se publican con la primera
  corrida de «Compilar APK» en `main` (o relanzando la última desde Actions).
- **La copia del cliente del juego tampoco corre** hasta entonces: la sesión automática no se entera si el juego cambia.

### Comprobado

- La búsqueda de «Pruebas» con los commits de verdad: el de la v1.294 en `main` (a562686) encuentra el que pasó «Pruebas» (f4f3d7a, después
  solo cambia un `.md`) y no prueba otra vez; el de la v1.296 (c596204), que «Pruebas» no llegó a probar en GitHub, sí prueba.
- Las pruebas con la importación de la wiki puesta, como las corre ahora «Pruebas»: el núcleo (1.459) y la app (116), todo bien.
- Los dos flujos son YAML válido. En GitHub no se pudieron correr todavía (por lo mismo).

## Los tiers en la app (v1.298, 20-dic-2026)

**Pedido** (Angel): «Lleva los tiers a la pestaña de builds de la app». Los de la guía «Qué build escoger»: SSS, SS, S, A, B, C, D y F, sola,
en pareja y en grupo.

### Cómo se calculan (`TiersDeBuilds`, núcleo)

Los mismos de la guía, con la medida de la v1.295 (`BuildsQueVanJuntas.general`: cada build armada a 14 niveles, cazando en todos los
mapas de su nivel, del 10 al 99):

- **Sola:** las horas hasta el 99 cazando sola; 100 puntos = la más rápida (Monje — Combo, 1.352 h). Y por etapas: del 10 al 48, del 49
  al 79 y del 80 al 99.
- **En pareja:** la mejor pareja que la tiene, frente a la mejor pareja de todas.
- **En grupo:** cuánto más rápido suben los 100 mejores grupos de 2, 3 y 4 sin ninguna de su clase al sumarla (para grupos de 3, 4 y 5),
  con 100 = la que más suma. Las que los hacen más lentos, F.
- **Cortes:** SSS desde 90 puntos, SS 75, S 60, A 45, B 30, C 15, D lo demás; F, en algún tramo de niveles no le queda ningún mapa.

Hay que medir las 54 solas, las 1.485 parejas, los 27.720 tríos y los grupos de 4 y 5 que salen de los mejores (25.162 y 18.349): unos 7
minutos con 4 núcleos. Por eso la app los lleva hechos en `tiers-de-builds.json`:

- `gradle -p nucleo tiersDeBuilds` los calcula otra vez (`GenerarTiersDeBuilds`, en las pruebas del núcleo); con
  `--args=--si-cambiaron`, solo si ya no están al día (mira cada build sola con los datos de ahora: 2 segundos).
- `herramientas/adaptar.py --aplicar` lo corre así: cuando la sesión automática pasa datos nuevos del juego, los tiers se rehacen solos si
  cambió cómo caza alguna build.
- `TiersDeBuildsV298Test` falla si quedaron de otros datos y dice cómo rehacerlos (`CLAUDE.md` lo dice también).

### En la app

- **Ajustes › Más ajustes › Guía de builds:** arriba, «Sola · En pareja · En grupo». Las builds salen agrupadas de SSS a F por el tier de
  esa columna (de más puntos a menos), cada una con sus tres tiers («SOLA A · PAREJA SSS · GRUPO SS») y los puntos de la columna elegida.
  Las de tu camino, en blanco; las demás, en gris, como antes.
- **La ficha de una build en la guía**, lo primero: sus tiers y por qué. Sola, las horas hasta el 99 y la parte de los mapas de su nivel
  que aguanta, y el tier de cada etapa. En pareja, con quién va mejor y en cuántas horas. En grupo, cuánto más rápido suben los mejores
  grupos con ella, y su mejor grupo de 3, de 4 y de 5 con las horas de cada uno.
- **Elegir build** (ficha del personaje › Build › Cambiar): cada build con «Sola · En pareja · En grupo» y su tier (además del de «con su
  grupo» de la v1.296).
- **Ficha del personaje › Build:** los tres tiers de la que sigue y «Mejor pareja: Sacerdote — Batalla con maza».

### Lo que salió

| Columna | SSS | Lo que dice |
|---|---|---|
| Sola | Monje — Combo | Las que apoyan casi no suben solas (Bardos y Bailarinas, D). |
| En pareja | Monje — Combo, Bardo — AGI/DES, Bardo — Tambor Ensordecedor y otras 5 | Un Bardo que pega con el Monje. |
| En grupo | Bardo — Percepción Mental, Superprincipiante — Mago | Con su Bailarina, el +50 % de EXP a todo el grupo. |

Contra la guía: los mismos tiers en las tres columnas y en las tres etapas, las 54 builds. Tres builds tienen un punto de diferencia en el
grupo (redondeo), sin cambiar su tier.

### Lo que queda (para Angel)

- **Son de la build, no del personaje:** con el equipo de su fase y el refino típico de su nivel, como «Builds que van juntas». Lo que
  tiene cada una en la mochila no cuenta.
- **«En grupo» es en general:** para un grupo concreto, «Builds que van juntas» y el orden de «Elegir build» (v1.295 y v1.296).

### Comprobado

- `TiersDeBuildsV298Test` (núcleo, 5 pruebas): al día con los datos de ahora; todas las builds que la app arma; los puntos y los tiers
  como en la guía (la mejor de cada columna con 100 y SSS, sola = 100 × las horas de la más rápida, más puntos nunca peor tier); las horas
  guardadas de una pareja y de un grupo de 5 son las del cálculo; lo que dice la guía (las que apoyan, mejor en pareja y en grupo que
  solas; Monje — Combo SSS sola; Bardo — Percepción Mental SSS en grupo).
- `adaptar.py`: con los datos de ahora, «Los tiers de las builds siguen al día.» en 2 s.
- `AppRealTest.losTiersDeLasBuilds` (Robolectric, con los datos de verdad): Elegir build con los tiers de la tabla; la ficha con los de su
  build y su mejor pareja sin paréntesis; la guía con SSS primero, cada build una vez, la más rápida sola arriba y, en «En grupo», la que
  más suma; la ficha de una build con sus tiers, su pareja y su mejor grupo de 5. Capturas «23-real-guia-tiers», «…-grupo»,
  «…-detalle» y «23-real-ficha-build-tiers»; en `CapturasTest`, «06-build» y «17-elegir-build» con los tiers.
- Todo en esta sesión, con el SDK de Android bajado aquí: el núcleo entero (244 archivos de prueba, 1.464 pruebas), la app (`AppRealTest`
  23/23, `CapturasTest` 74/74 y las demás, 117 en total) y el APK final, todo bien. «Pruebas» de GitHub sigue sin arrancar hasta que se
  renueve lo gratis del mes (v1.297).

## Las pruebas del núcleo, rápidas otra vez (v1.299, 20-dic-2026)

**Por qué:** con la v1.298, «Pruebas del núcleo» tardó en GitHub 9 minutos (antes, de 2 y medio a 4) y en «Compilar APK» pasó de 19
minutos antes de cortarla (se volvió a lanzar y publicó la v287 sin repetir las pruebas, gracias a la v1.297). No eran los tiers: era una
prueba de la v1.260, `RondaV168Test` («el botín se puede leer mientras otro hilo lo llena»). Un hilo recogía 200.000 objetos distintos y
el otro leía el botín entero sin parar mientras tanto; cada lectura recorre todo lo recogido con el candado puesto, así que cuanto más
lee, más espera el que escribe. Aquí tardaba de 14 a 58 s según cómo se repartieran los hilos; en GitHub, con CPU más lentas, minutos.

### Lo que cambió

- La prueba recoge 20.000 objetos (antes, 200.000) y el que escribe empieza cuando el que lee ya está leyendo (así siempre se cruzan).

### Comprobado

- Sin el candado de `Botin` (quitado a mano un momento) la prueba sigue fallando, 3 de 3 veces: sigue sirviendo para lo que se escribió.
- La prueba sola, de 0,1 a 1,2 s (antes, de 14 a 58 s). El núcleo entero con 2 CPU, como en GitHub: 93 s, todo bien (antes, hasta 155 s).

## Los tiers, corregidos, y las mejores combinaciones (v1.300, 20-dic-2026)

**Pedido** (Angel): «¿Estás completamente seguro que esas serían las mejores builds y combinaciones?». La respuesta fue que no del todo:

- es una simulación;
- los arcos y las armas de fuego iban sin munición;
- cada build contaba en todos los mapas de su nivel, también en los que nadie elegiría para ella;
- el riesgo que calcula el motor pesa mucho y puede quedarse largo;
- el equipo es el de la guía con su refino.

Después: «Haz todas las correcciones y entrégame las mejores combinaciones».

### Lo que estaba mal y cómo quedó (`BuildsQueVanJuntas`, núcleo)

- **La munición.** Los arcos y las armas de fuego (Arco, Revólver, Rifle, Ametralladora, Escopeta y Lanzagranadas) cazaban con ATK de
  munición 0 y neutra. Ahora llevan la de la tienda de munición de la app (`Municion.tienda`, la de la plaza de Prontera; antes estaba en
  `Registro` de la app). En cada mapa se queda con la que mejor caza sola (`municionPara`), probando:
  - las 3 que más hieren en promedio, de las baratas (hasta 8 z);
  - la mejor neutra.

  No vale elegir solo por el promedio (`Municion.elegir`, lo que compra la app al cazar): en un mapa con monstruos inmunes a ese elemento
  da 0 monstruos por hora (en lhz_dun02, la de fuego). Los instrumentos y los látigos no la usan para el daño.
- **La mitad de los mapas.** De los mapas de su nivel (monstruos de 15 niveles menos a 10 más), cuentan la mitad donde mejor le va, por
  la EXP por hora que cuenta (la del que menos saca; lo arriesgado, la mitad; lo mortal, nada). Es como elegiría el jugador o el
  autopiloto. Antes contaban todos, también los que nadie elegiría para esa build. «Aguanta» es la parte de esos mapas donde caza segura
  o con pociones.
- **Otros supuestos** (`Supuestos`). La medida de la app (`BASE`) y tres variantes (`VARIANTES`):
  - «si el riesgo es un paso menor»: cada mapa, un paso más seguro;
  - «si lo arriesgado cuenta la cuarta parte»;
  - «con el equipo hasta +4».

  Se probaron y se dejaron:
  - el riesgo un paso mayor: casi todas quedan F y no distingue nada;
  - los 3/4 de los mapas: da casi lo mismo que la mitad.
- **Firme o «≈».** Un tier es firme si en las tres variantes queda a un tier o menos del de la app (SSS y SS, sí; SSS y S, no). Si no,
  lleva «≈» y de qué tier a qué tier va.

### Los tiers y las combinaciones (`TiersDeBuilds`, `tiers-de-builds.json`)

- **Los tiers con cada variante:**
  - sola y en pareja, todas otra vez;
  - en grupo, el aporte a los mejores grupos: los de 2, por el orden de la variante; los de 3 y 4, los de la medida de la app.
- **Las mejores combinaciones:** las 15 mejores parejas y los 10 mejores grupos de 3, 4 y 5. Cada una con sus puntos en cada variante,
  frente al mejor de ese tamaño en esa variante.
- **El JSON** lleva `variantes` (los nombres), los tiers de cada build en cada variante, `parejas` y `grupos`.
- **El cálculo:** `gradle -p nucleo tiersDeBuilds` tarda 615 s con 4 núcleos. Mide:
  - con la medida de la app: las 54 solas, las 1.485 parejas, los 27.720 tríos, 25.089 grupos de 4 y 18.836 de 5;
  - con cada variante: unos 14.000 grupos más.

### En la app

- **Guía de builds:** «Sola · En pareja · En grupo · Combos».
  - Un tier que depende de los supuestos lleva «≈», con la leyenda abajo.
  - **Combos:** las 10 mejores parejas y los 5 mejores grupos de 3, de 4 y de 5. Cada uno con su tier, sus puntos, sus horas hasta el 99 y
    «firme» o «≈ depende de los supuestos: de SSS a S». Llevan borde los que tienen la build que sigues.
- **La ficha de una build en la guía:**
  - el título dice «en la mitad de los mapas de su nivel donde mejor le va»;
  - nuevo, «Con otros supuestos»: sola, en pareja y en grupo, si es firme o depende, y su tier en cada variante.
- **Elegir build y la ficha del personaje:** «≈» en los tiers que dependen, con la leyenda.

### Lo que salió

| | Tiers (firmes) | Las mejores |
|---|---|---|
| Sola | SSS 1 · A 3 · B 5 · C 15 · D 17 · F 13 (39 de 54) | Monje — Combo, 709 h hasta el 99 |
| En pareja | SSS 9 · SS 7 · S 13 · A 12 · B 12 · C 1 (48 de 54) | Monje — Combo, los cuatro Bardos que pegan, Superprincipiante — Mago, Sacerdote — Batalla crítica y Batalla con maza, Cazador — Trampero ≈ |
| En grupo | SSS 1 · SS 6 · S 5 · A 3 · B 3 · C 3 · D 6 · F 27 (33 de 54) | Bardo — Percepción Mental ≈; SS: Bardo — AGI/DES, Tambor Ensordecedor y Apoyo con instrumento, Superprincipiante — Mago ≈, Cruzado — Gran Cruz ≈, Bailarina — Percepción Mental ≈ |

**Las mejores combinaciones:**

- **Pareja:** Bardo — Tambor Ensordecedor + Monje — Combo, 393 h, firme. Los cuatro Bardos que pegan con el Monje, de 393 a 398 h. Sin
  Monje: Sacerdote — Batalla crítica + Superprincipiante — Mago, 408 h, firme.
- **De a 3:** Bardo — Tambor Ensordecedor + Sacerdote — Batalla con maza + Hechicero — Trueno de Jupitel, 266 h. Los diez mejores son «≈»:
  - con el riesgo un paso menor gana el dúo Percepción Mental (Bardo y Bailarina) con Superprincipiante — Mago, 137 h;
  - con la medida de la app, ese trío tarda unas 277 h y aguanta el 23 % de sus mapas;
  - el más seguro es Sacerdote — Batalla crítica + Cruzado — Gran Cruz + Superprincipiante — Mago: de unas 271 a 319 h con todos
    los supuestos, aguanta el 83 %.
- **De a 4:** el dúo Percepción Mental + Sacerdote — Batalla con maza + Hechicero — Trueno de Jupitel, 164 h, firme.
- **De a 5:** el dúo Percepción Mental + Sacerdote — Batalla crítica + Cruzado — Gran Cruz + Superprincipiante — Mago, 124 h, aguanta el
  85 %, firme. Con cualquier otro Sacerdote, de 125 a 128 h.

**Frente a la v1.298:**

- Con su munición, el Cazador — Trampero pasa en pareja de S a SSS ≈ y en grupo de C a A. Los otros dos Cazadores suben (en pareja de A a
  S, en grupo de C a B).
- Bajan en grupo:
  - Monje — Combo, de A a B ≈;
  - Superprincipiante — Mago, de SSS a SS ≈;
  - Sacerdote — Batalla crítica, de SS a S ≈.
- Los Sacerdotes que casi no pegan quedan F en grupo: Apoyo de grupo ≈, Exorcista y Apoyo de lanzamiento rápido. En la mitad de los
  mapas que mejor van, su apoyo acelera menos de lo que la EXP se reparte. Aun así, cualquier Sacerdote entra en los mejores grupos de 5:
  el tier de grupo es lo que suma en promedio a los buenos grupos, no si cabe en el mejor.

### Lo que queda (para Angel)

- **El riesgo es lo que más mueve.** Con el riesgo un paso menor:
  - el Monje — Combo solo tarda unas 367 h en vez de 709 y caza seguro en el 89 % de sus mapas, en vez del 12 %;
  - el trío del dúo Percepción Mental con Superprincipiante — Mago, 137 h en vez de unas 277.

  Si en el juego tus personajes aguantan más de lo que dice el motor, valen más el Monje y el dúo Percepción Mental. Lo siguiente sería
  comparar el riesgo del motor con lo que pasa de verdad (muertes y pociones por hora de tus personajes).
- **La munición al cazar de verdad.** La app compra la que más hiere en promedio en el mapa (`Municion.elegir`). Donde algún monstruo es
  inmune a ese elemento, otra caza mucho mejor. Propuesta: elegirla como aquí, cazando con cada una de las mejores. No lo cambié: es lo
  que hace la app al cazar.

### Comprobado

- `TiersDeBuildsV300Test` (núcleo, 4 pruebas):
  - **La munición de cada mapa:**
    - sin arco ni arma de fuego, sin munición;
    - la tienda, la de Prontera;
    - en los Cazadores a 45 y 76, en cada mapa, una flecha barata de la tienda con ATK de munición, nunca peor que la que elige la app,
      y en algún mapa mucho mejor;
    - balas para el Justiciero.
  - **La mitad de los mapas:** no es más lenta que con 3/4 ni que con todos.
  - **Las variantes:** cada una mueve las horas hacia donde debe; los nombres y los tiers de cada variante son los del cálculo; firme y
    rango coherentes.
  - **Las mejores combinaciones:**
    - ordenadas y la primera con 100;
    - las horas de la primera, las del cálculo;
    - la mejor pareja, la de las builds;
    - el mejor grupo, el de las mejores de cada build;
    - leer y escribir el JSON da lo mismo.
- `TiersDeBuildsV298Test.loQueDiceLaGuia`: el Sacerdote — Apoyo de grupo, mejor en grupo si lo arriesgado cuenta menos.
- `AppRealTest.losTiersDeLasBuilds` (Robolectric, con los datos de verdad):
  - «≈» donde la tabla dice que depende;
  - en la ficha, «Con otros supuestos»;
  - en «Combos», las secciones, la mejor pareja, 25 filas y los «≈»;
  - captura «23-real-guia-combinaciones».
- **Todo en esta sesión,** con el SDK de Android bajado aquí:
  - el núcleo entero: 245 archivos de prueba, 1.468 pruebas, en 100 s;
  - la app: `AppRealTest` 23/23, `CapturasTest` 74/74 y las demás, 117 en total.

## Cuentas y grupos, más claro (v1.301, 20-dic-2026)

**Pedido** (Angel): «Es muy confunso ahora el entrar a una cuenta o seleccionar la cuenta y grupo, si quiero más grupos ni siquiera puedo
cambiarles el nombre del grupo, el principal quedó con el mismo nombre, todo es demasiado confuso». Y después: «No, el grupo 2 y 3 no puede
renombrarse....».

### Lo que pasaba

- El Grupo 2 y el Grupo 3 no estaban en la lista hasta mover una cuenta a ellos: no se podían crear ni ponerles nombre antes.
- El nombre iba al final de la tarjeta del grupo, debajo de todo, con un «Guardar» chico que salía solo al cambiarlo. «Listo» en el
  teclado no guardaba: el nombre se perdía al salir.
- La hoja de una cuenta mostraba «Grupo 1 · Grupo 2 · Grupo 3 · Sola · Apagada» como botones, sin decir quién iba en cada grupo. En la
  pantalla de conectar no se podía tocar nada.
- Con el nombre borrado (vacío: el de su líder), el grupo ya armado en el juego seguía con el nombre de antes. La app solo lo volvía a
  crear cuando elegías otro nombre.
- Si el juego rechazaba el nombre (otro grupo ya se llama así), el líder lo creaba con el suyo y la app no decía nada.

### Qué cambia

**Cada grupo se edita en su hoja.** Cada tarjeta tiene «Editar» (también se abre al tocar su cabecera). La hoja trae, de arriba abajo:

- **Nombre del grupo**, arriba, con las letras que lleva (hasta 23, como en el juego). Vacío: «Grupo 2» en la app y, en el juego, el
  nombre de su líder. Dice cómo se llama ahora en el juego y, si ya está armado, que su líder lo vuelve a crear con el nombre nuevo.
- **Sus cuentas**: todas las tuyas, para marcar, cada una con dónde está ahora («Ahora en Los de Payon · lo lleva», «Ahora juega sola»,
  «Ahora no se conecta»). Las que vienen de otro grupo salen de él; las que desmarcas juegan solas.
- **Quién lo lleva**, entre las marcadas.
- **Sus reglas**: «EXP en partes iguales» y «Botín en bolsa común».
- **Guardar** (o «Listo» en el teclado): todo de una vez, y la app se acomoda (o reconecta) una sola vez. Dice qué hizo, por ejemplo
  «Guardé Los Magos. En el juego se va a llamar «Los Magos» al conectar.».
- **Quitar grupo**, con «¿Quitar Los Magos? Vesper y Lumen juegan solas.».

**Crear grupo.** Mientras haya menos de 3, «Crear grupo» abre la misma hoja vacía. Se puede crear con nombre y sin cuentas: queda en la
lista hasta que lo quites (`TusGrupos.Grupo.creado`). Un grupo que se queda sin cuentas también sigue, con su nombre, «Sin cuentas
todavía» y «Elegir sus cuentas». Una cuenta nueva entra al primer grupo con cuentas (o al primero de la lista).

**La hoja de una cuenta.** Se abre al tocar una cuenta en Cuentas y grupos, y también desde su ficha («Grupo»), ahí mismo:

- **¿Dónde juega?**, una lista: cada grupo con quién va («Con Arkan (líder), Bruma»), «Grupo nuevo» (abre la hoja del grupo nuevo con
  ella marcada), «Sola» y «No se conecta».
- Si está en un grupo, «Que lo lleve» y «Editar el grupo».
- «Solo apoyo», sus datos para copiar, «Ver su ficha», «Cambiar datos» y «Quitar de la app», como antes.
- La hoja sigue a la cuenta aunque cambie de lugar al conectar (la que lleva el autopiloto pasa al lugar 1).

**La pantalla de conectar.** Cada fila de «Tus cuentas» se toca: la de un grupo abre su hoja; las solas y las apagadas, Cuentas y grupos.

**El nombre en el juego** (`CoordinadorDeGrupo`, núcleo):

- La tarjeta dice cómo se llama el grupo en el juego: «En el juego: «Los de Payon»».
- Con el nombre vacío, el grupo pasa a llamarse como su líder aunque ya estuviera armado con otro: su líder lo vuelve a crear, como con un
  nombre nuevo (`NombreDelGrupo.sirve`). Antes quedaba con el de antes.
- Si todavía no se llama como le pusiste, la tarjeta dice por qué (`nombrePendiente`, el mismo aviso de «por qué no hay grupo»):
  - «el juego no deja cambiarle el nombre a un grupo armado, así que su líder lo vuelve a crear (las demás entran solas)»;
  - «el juego no dejó crearlo con ese nombre (puede que ya haya otro grupo que se llama así); lo vuelve a probar en 29 min»;
  - «ya lo volvió a crear 2 veces y el juego lo deja con otro nombre; prueba con otro».
- Los grupos 2 y 3 (los que lleva otra cuenta) se crean en el juego con su nombre, como el 1 (ya lo hacían; ahora con su prueba).
- La nota al crear un grupo con otro nombre dice «Puedes ponerle otro en Cuentas y grupos.» (antes, «Ajustes › Tu grupo», que ya no está).

**Los perfiles.** Un grupo sin cuentas en la lista no cambia el equipo: el perfil sigue «En uso» (`Perfiles.igual`).

### Lo que queda (para Angel)

- El juego no deja cambiarle el nombre a un grupo armado. Para ponerle otro, su líder lo deja y lo vuelve a crear; las demás entran
  solas en unos segundos. Lo hace hasta 2 veces por nombre, con 5 minutos entre una y otra.
- Si el nombre ya lo usa otro grupo del juego, el líder lo crea con el suyo y prueba otra vez a la media hora; después de 2 veces, la
  tarjeta pide otro nombre.
- Un grupo sin cuentas o con una sola no se arma en el juego: queda en la lista con su nombre hasta que tenga 2.

### Comprobar en vivo

1. Ajustes › Cuentas y grupos › «Crear grupo»: ponerle nombre, marcar 2 cuentas y «Crear grupo». Al conectar, en el juego se llama así.
2. «Editar» en el Grupo 2: cambiarle el nombre y tocar «Listo» en el teclado. Dice «Guardé …»; con la app conectada, su líder lo vuelve a
   crear con el nombre nuevo.
3. Borrar el nombre del grupo que se quedó con el de antes y «Guardar»: en el juego pasa a llamarse como su líder.
4. Tocar «Grupo» en la ficha de un personaje: se abre la hoja de su cuenta; «Grupo nuevo» abre el grupo nuevo con ella marcada.

### Comprobado

- `CuentasYGruposV301Test` (núcleo, 11 pruebas): qué grupos están y cuál se crea; un grupo vaciado sigue hasta quitarlo; la edición de
  una vez; quitar un grupo; el JSON (y el de antes) y los perfiles; el nombre vacío lo vuelve a crear con el de su líder; los nombres que
  sirven; un nombre elegido sigue igual; `nombrePendiente` de punta a punta (lo vuelve a crear, el juego lo rechaza, a los 30 minutos, 2
  veces); un Grupo 2 que lleva otra cuenta se crea con su nombre. `PerfilesTest`: un lugar libre en un grupo no cambia el perfil.
- `AppRealTest` (Robolectric): `crearYRenombrarGrupos` (crea «Los de Geffen» con Vesper y Lumen; le cambia el nombre al Grupo 2 con
  «Listo» del teclado y al 1 con «Guardar»; crea uno sin cuentas, le cambia el nombre y lo quita; cambia una cuenta de grupo desde su
  hoja) y `guardarYQuitarGrupos` (lo que dice cada cosa).
- Capturas: «11e-ajustes-cuentas-y-grupos» (la lista), «11h-cuenta-abierta», «11i-editar-grupo», «11j-grupo-nuevo», «14b-cuentas-copiar»
  y «16-conectar».
- Todo en esta sesión, con el SDK de Android bajado aquí: el núcleo entero (246 archivos de prueba, 1.479 pruebas), la app (`AppRealTest`
  25/25, `CapturasTest` 77/77 y las demás, 122 en total) y el APK final, todo bien, ya sobre la v1.299 y la v1.300.

## La 1.2.2 y el motor 283 (v1.302, 20-dic-2026)

Adaptación de la sesión automática del 19-dic-2026. En su PR era la v1.295; `main` usó ese número y los siguientes, hasta la v1.301
(las builds y sus tiers, y Cuentas y grupos), así que pasa a la v1.302 con `main` adentro. Son dos copias del cliente del 19-dic-2026:

- la de las 05:29 UTC (cliente 2.0.0-20261219011734): la misma versión que la v1.288 ya adaptó con la copia bajada en la sesión a las
  02:52. Su historial anota como «Paquetes del cliente (CZ) nuevos» `RAGIDLE_CONFIRMAR` (4050), `RAGIDLE_GRUPO_ACAO` (4043) y
  `RAGIDLE_PEDIR_GRUPO` (4045): no son nuevos en el juego (desde la v1.286 `cliente-del-juego.py` también lee los CZ con nombre), y la
  app los usa con esos mismos números;
- la de las 12:35 UTC (cliente 2.0.0-20261219115506, wiki 8406224ead, motor 281 sin cambios, nota de parche 1.2.2);
- y la del 20-dic a las 12:40 UTC (cliente 2.0.0-20261220115505, wiki ea90a089b5, motor contenido 283, código b79f4389fa; sin nota de
  parche nueva).

### Qué cambió en el juego (1.2.2)

- **Catalizador de Runa, otra vez**: la Legendaria garantizada pasa a la **50.ª** lapidación seguida sin Legendaria (en la 1.2.1 era la
  25.ª; la cuenta sigue donde estaba). La Común, la Poco común y la Rara pueden **subir o bajar** en cada lapidación (la 1.2.1 había
  dicho que la Poco común no bajaba). La Legendaria no baja: solo cambia su valor. Quedarse con la runa anterior sigue costando 250.000
  zeny, y el Catalizador se gasta igual.
- **«Em breve, com farm também»**: el juego va a poner formas de conseguir el Catalizador jugando. Es decir: hoy los Fragmentos de
  Catalizador todavía no caen cazando. Lo de la v1.291 (cambiar cada 20 fragmentos por un Catalizador) queda listo para cuando caigan.
- La guía de la Navidad ya está en la wiki, y se corrigió en la wiki el aviso de la Furia de los monstruos.
- En el protocolo, `especial-upgrade-cash` y `especial-upgrade-gerar`: mejorar un paquete especial con RO Cash o con PIX. La app no
  paga nunca: no los usa.
- La traducción del juego: 20 textos y 11 modelos nuevos.

### Qué cambió en el juego (20-dic)

- **Motor 283**: unos 40 visuales nuevos (alas, sombreros, coronas, pelucas y orejas). En los datos de la app no cambia ningún número:
  solo la versión del motor; los tiers de las builds siguen al día.
- **La Guía de Sombreros** (RAGIDLE_GUIA_CHAPEUS, CZ 4140 / ZC 4141, y RAGIDLE_CHAPELEIROS, ZC 4154; la acción `ir-costureira`): para
  cada visual, cómo se consigue. Los tipos nuevos (`costureira` con `fios` y `retalhos`, `natal`, `evento`, `temporada`, `pacote`) son
  de esa guía, no de los mensajes de la Navidad: el protocolo de la Navidad que usa la app (`estado`, `resgatar`, `trocar`, `bloco`)
  sigue igual. Es solo informativa: la app no la usa.
- La traducción del juego: 178 textos y 4 modelos nuevos.

### Qué cambia en la app

- `juego.json` con el motor 283, `catalogo-es.json` con la traducción de la copia del 20-dic y los casos de `CatalogoOficialV242Test`
  rehechos.
- `BalanceV206Test` y `AdaptacionV273Test`: el motor 283.
- `herramientas/adaptacion/estado.json`, marcado con esta copia.

### Comprobado

- El núcleo entero en la sesión, con el motor 283: 246 clases de prueba, 1.479 pruebas; fallaban solo las tres que fijan el motor,
  corregidas.
- Con `main` adentro (20-dic, con la v1.301), aquí:
  - el núcleo entero: 246 clases de prueba, 1.479 pruebas (con las 11 de `CuentasYGruposV301Test`);
  - la app: 122 pruebas (las de las pantallas, `AppRealTest` y las 77 capturas).

  Todo bien. `adaptar.py --bajar`: «Nada que adaptar» (la copia de las 12:35 del 19-dic sigue siendo la última).

## Las habilidades como las usa el bot del juego (v1.303, 20-dic-2026)

**Pedido** (Angel): «Sí, ponlo al día tú, revisa que el bot y la aplicación detecten y usen todas las habilidades correctamente».

- Lo primero fue el PR #19 de la sesión automática: con `main` adentro es la v1.302 (la sección anterior), con «Pruebas» bien.
- Lo segundo es esta versión. Se comparó cómo usa cada habilidad el bot del juego con lo que la app le pone y con cómo la cuenta al medir
  las builds. Del juego se miró su menú del bot (cliente 2.0.0-20261219115506), su motor y sus notas de parche.

### Cómo las usa el bot del juego

- **Habilidades con costo** (pestaña Apoyo del bot). Son estas:
  - Berserk, Sacrificio del Mártir, Preservar, Sigilo y Canto de Batalla;
  - Campo Gravitatorio, Intimidación, Tarot del Destino y Despojo Total;
  - Kaizel, Eske, Calor Solar, Calor Lunar y Calor Estelar, y los espíritus del Espiritualista.

  Cada una sale solo con su opción encendida, aunque esté en la lista. De fábrica solo están encendidos los espíritus y Kaizel. Con la
  opción apagada, el menú no la ofrece para el apoyo. En la lista de ataques avisa «Activa la opción de esta habilidad en la pestaña
  Apoyo».
- **El arma.** El servidor dice de cada habilidad si sale con el arma que lleva puesta. Si no sale, el menú avisa «No sale con el arma
  equipada» (nota 1.1.10).
- **Los combos.** Un combo sale solo justo después del eslabón anterior, y solo si ese eslabón también está en la lista.
  - El primero del Monje, el Golpe Furioso Cuádruple, nace del Golpe Trifecta Furiosa, que sale del golpe normal: en «Solo habilidades»
    no sale.
  - El kit del Maestro encadena Golpe Furioso Cuádruple → Remate Furioso → Combo Demoledor (nota 1.0.12).
- **El Golpe Trifecta Furiosa es pasivo.** Sale en lugar del golpe normal en el 30 % de los golpes (Monje, 70 %; Maestro, 80 %; motor
  del juego). No hace crítico (nota 1.0.11) y no tarda más que el golpe normal.
- **La Acción Triple del Pistolero** sale del kit (nota 1.1.10): rinde menos que la Secuencia Frenética. Con esa aprendida, el menú avisa
  «Hace menos daño que la Secuencia Frenética y le quita el turno: usa solo la Secuencia Frenética».
- **El apoyo.** Cada tipo va con su gatillo:
  - curar al bajar el HP (60 %), los estados y los caídos;
  - desde la nota 1.1.3, el SP: la Exhalación del Alma como «Intercambio de SP», solo en grupo, al aliado bajo el 30 % con tu SP sobre
    el 80 %.

  Los buffs se mantienen, salvo estos:
  - **Los campos del Sabio** (Volcán, Diluvio, Vendaval y Área de Protección) gastan gemas y van «Contra MVP». En los tres de elemento,
    el menú también deja «Quieto luchando hace 5 s» y que salgan solo con el elemento correcto.
  - **El Ocultamiento** va «Solo entre objetivos», para llegar al siguiente sin que lo ataquen. La otra opción es «Siempre que falte».

### Lo que hacía mal la app y cómo queda

- **Las habilidades con costo** (`HabilidadesDeCosto`, nuevo). La app no miraba las opciones, y pasaba esto:
  - ponía Intimidación, Tarot del Destino, Despojo Total, Calor, Eske o Campo Gravitatorio en las listas de ataque, y no salían;
  - dejaba fuera de su apoyo Berserk, Sacrificio del Mártir y Sigilo aunque los encendieras.

  Ahora lee las opciones de la config (`transclasses`, como el juego: lo de fábrica y encima lo de la config):
  - con la opción apagada, no la pone ni de ataque (`HabilidadesPorMonstruo.permitida`) ni de apoyo (`ConfigDeRol.apoyos`);
  - con la opción encendida, la pone como la pondría el menú;
  - si la config tiene una con la opción apagada, la app avisa «activa la opción de esta habilidad en la pestaña Apoyo (Habilidades con
    costo)».

  Las opciones no las enciende la app: las de costo gastan HP, gemas o zeny, y las enciendes tú.
- **El arma** (`SkillDelBot.armaNoSirve`). La app comparaba el tipo de arma con la lista de la habilidad, y con el arma «Unknown» la daba
  por buena. Ahora también lee lo que calcula el servidor con el arma de verdad. Si no sale, la habilidad no va a las listas y el aviso
  dice «no sale con el arma equipada».
- **Los combos** (`ConfigDeRol.conCombos`). Antes la app ponía el Golpe Furioso Cuádruple del Monje y nunca lo que sigue. Ahora, detrás
  de cada eslabón que queda en una lista (la general y las de cada monstruo), pone el combo siguiente, si cabe en la lista (`siguienteCombo`).
  - Solo va un combo que cumple todo esto: aprendido, que el servidor lo admite en su bot, no apagado en el bot, con el arma que lleva,
    sin estado que pedir y con su opción de costo encendida, si tiene.
  - El orden es el del kit del Maestro: Remate Furioso, Combo Demoledor y, sin este, Puño Glaciar.
  - Nunca va el Puño Supremo de Asura, que gasta todo el SP.

  Así queda el kit del juego: Golpe Furioso Cuádruple → Remate Furioso → Combo Demoledor.

  Los avisos miran el combo en cada lista donde está, con la general si esa lista la hereda. Antes miraban solo la general.
- **La Acción Triple** (`ConfigDeRol.tripleNativo`). Con la Secuencia Frenética aprendida, la app ya no la pone en las listas. Si está en
  la config, avisa con el texto del menú del juego (`AvisosDelBot.rindeMenos`).
- **El apoyo como lo pone el menú del juego** (`ConfigDeRol.apoyos` y `gatilloDelJuego`):
  - el tipo `sp` (Exhalación del Alma): solo en grupo, al grupo, con el aliado bajo el 30 % y tu SP sobre el 80 %;
  - los campos del Sabio, «Contra MVP». Antes iban a «mantener» y gastaban gemas en cada vuelta;
  - el Ocultamiento, «Solo entre objetivos».

  Lo que elegiste en el menú del juego y la app no decide se queda (`conservarEleccion`):
  - el gatillo de los campos del Sabio y «solo con el elemento correcto»;
  - «Siempre que falte» en el Ocultamiento;
  - los % del intercambio de SP.

  El resumen del apoyo los dice así: «contra MVP», «solo entre objetivos», «intercambio de SP: el aliado bajo el 30 % y tu SP sobre el
  80 %».
- **Los nombres en los avisos.** «No va a salir» nombraba la habilidad, el combo y el estado como los manda el servidor, en portugués.
  Ahora van con el nombre del juego en español (`Recogidas.comoEnElJuego`).

### La medida de las builds

- **El Golpe Trifecta Furiosa** (`Luchador.tripleAtaque`, `Maestrias.aplicar`, `MotorDeCaza.pelea`). Antes se lanzaba como una habilidad
  más. Ahora es pasivo, como en el motor:
  - sale en lugar del golpe normal en el 30, 70 u 80 % de los golpes;
  - lleva su multiplicador del nivel aprendido, con el ajuste de Monje y Maestro;
  - no hace crítico;
  - no cuesta SP ni tiempo.

  Así el Monje gana más con la velocidad de ataque.
- **Lo que no es un golpe** no se lanza en la medida (`ReglasHabilidades.noSonGolpes`):
  - Revelación: la medida la usaba como golpe de magia contra todos, y en el juego solo hiere a los escondidos;
  - el Puño Supremo de Asura;
  - el Remate Furioso, el Puño Glaciar y el Combo Demoledor, que solo salen detrás del eslabón anterior.
- **El Asalto** pide esconderse, como el Colmillo Sombrío (`ReglasHabilidades.pidenEsconderse`). La medida lo usaba sin esconderse.
  Ahora la medida y las listas que la app pone en el bot lo tratan como al Colmillo Sombrío: no lo eligen solas.
- `tiers-de-builds.json`, rehecho con `gradle -p nucleo tiersDeBuilds` (609 s).

### Lo que salió

| | Tiers (firmes) antes | Ahora |
|---|---|---|
| Sola | SSS 1 · A 3 · B 5 · C 15 · D 17 · F 13 (39 de 54) | SSS 1 · A 3 · B 4 · C 15 · D 18 · F 13 (38 de 54) |
| En pareja | SSS 9 · SS 7 · S 13 · A 12 · B 12 · C 1 (48 de 54) | SSS 9 · SS 10 · S 10 · A 13 · B 11 · C 1 (48 de 54) |
| En grupo | SSS 1 · SS 6 · S 5 · A 3 · B 3 · C 3 · D 6 · F 27 (33 de 54) | SSS 3 · SS 6 · S 5 · A 2 · B 3 · C 2 · D 6 · F 27 (28 de 54) |

**Lo que cambió:**

- **Monje — Combo.** Sigue SSS sola: 694 h hasta el 99 (antes 709 h). Con el Golpe Trifecta Furiosa en cada golpe normal, le conviene
  más un Bardo que le dé velocidad de ataque:
  - el mejor Bardo con él es Bardo — AGI/DES, 410 h, que antes era Tambor Ensordecedor con 394 h;
  - Bardo — Tambor Ensordecedor y Bardo — Percepción Mental bajan en pareja de SSS a SS;
  - Bardo — Full Bragi baja de SS a S;
  - Bardo — Full Support defensivo baja de S a A.
- **Los Sacerdotes.** Sin Revelación, cazan mejor al empezar:
  - Exorcizar: en pareja de B a SS ≈ y en grupo de C a B;
  - Apoyo de grupo: en grupo de F a D;
  - Apoyo de lanzamiento rápido: de 978.198 h a 8.213 h, sigue F sola;
  - Exorcista: de 8.590 h a 7.754 h.
- **El Pícaro — Farmeo**, sin el Asalto: de 1.874 h a 1.759 h.
- **Suben a SSS:**
  - en grupo: Cruzado — Gran Cruz ≈ y Bardo — AGI/DES ≈, con Bardo — Percepción Mental ≈;
  - en pareja: Hechicero — Trueno de Jupitel y Superprincipiante — AGI/FUE ≈.
- **Suben en grupo:** Hechicero — Trueno de Jupitel (de S a SS ≈) y Sacerdote — Batalla crítica (de S a SS ≈).

**Las mejores combinaciones** (lo de la v1.300, rehecho):

- **Pareja:**
  - Sacerdote — Batalla crítica + Superprincipiante — Mago, 409 h, firme;
  - Bardo — AGI/DES + Monje — Combo, 410 h, firme;
  - Bardo — Apoyo con instrumento + Monje — Combo, 415 h, firme;
  - Sacerdote — Batalla con maza + Cazador — Trampero, 419 h ≈, y aguanta más (53 % de sus mapas, frente al 38 % de la primera).
- **De a 3:**
  - Bardo — AGI/DES + Monje — Combo + Superprincipiante — Mago, 262 h ≈;
  - con Bardo — Apoyo con instrumento, 263 h;
  - el mejor de antes, Bardo — Tambor Ensordecedor + Sacerdote — Batalla con maza + Hechicero — Trueno de Jupitel, sigue en 267 h y
    aguanta más: 69 % de sus mapas, frente al 46 % del primero.
- **De a 4 y de a 5:** como antes, firmes. De a 4, el dúo Percepción Mental + Sacerdote — Batalla con maza + Hechicero — Trueno de
  Jupitel, 164 h. De a 5, el dúo Percepción Mental + Sacerdote — Batalla crítica + Cruzado — Gran Cruz + Superprincipiante — Mago, 125 h.

### Lo que queda (para Angel)

- **Las opciones de costo, en tus personajes.** La app ya no pone las de costo con la opción apagada, porque así no salen. Ministril —
  Apoyo con instrumento y Gitana — Híbrida aprenden Tarot del Destino. Para que lo usen, enciende «Tarot» en el bot del juego (Apoyo ›
  Habilidades con costo), y lo mismo con cualquier otra que quieras que salga.
- **El Colmillo Sombrío y el Asalto.** El bot del juego se esconde para ellos. Desde la 1.1.18, para el Asalto elige el sitio donde el
  área pega a más monstruos. Su menú tiene «Colmillo Sombrío hasta el X % de SP» para el Asesino. La app no los elige sola: el Colmillo
  Sombrío desde que el Asesino pasó 185 s escondido dando Colmillos de nivel 2, y el Asalto desde esta versión. Propuesta: probarlos en
  vivo con el Pícaro y el Asesino, y que la app los ponga si rinden.
- **Lo que el menú del juego tiene y la app no usa:**
  - las condiciones por habilidad (cuántos enemigos, el HP del objetivo);
  - el apoyo al homúnculo;
  - la Embestida de Carreta Veloz, que pide el Potenciador de Carreta en el apoyo (ninguna build la usa).
- **Sin comprobar:** cómo encadena el bot del juego las patadas del Taekwon.
- **La medida y el Remate Furioso.** La medida cuenta el Golpe Furioso Cuádruple, pero no el Remate Furioso que la app ahora pone detrás.
  El Monje sería algo mejor de lo que dice.

### Comprobado

- `HabilidadesDelBotV303Test` (núcleo, 13 pruebas):
  - lo que se lee del servidor;
  - las opciones de costo, de fábrica y de la config; la de costo apagada no va de ataque;
  - el arma que no sirve;
  - los avisos: la opción, la Acción Triple con su nombre en español y los combos lista por lista;
  - la cadena del Monje y del Maestro, con el tope de la lista y lo apagado;
  - la Acción Triple con la Secuencia Frenética;
  - el apoyo de costo, los campos del Sabio, el intercambio de SP solo en grupo y lo que elegiste en el menú;
  - el Golpe Trifecta Furiosa pasivo contra Bafomé Jr.: el daño por golpe con la fórmula, más de 3 veces el daño y menos de la mitad
    del tiempo;
  - lo que no es golpe, fuera de la medida.
- **En esta sesión:**
  - el núcleo entero: 247 archivos de prueba, 1.492 pruebas, todas bien, con los tiers rehechos;
  - la app: 122 pruebas (`AppRealTest` 25, `CapturasTest` 77 y las demás), todas bien.
- **Con la v1.302 al día** (el motor 283, que la sesión automática agregó a su PR después): el núcleo entero otra vez, 1.492 pruebas,
  todas bien. En `juego.json` solo cambia la versión del motor, así que los tiers siguen al día; `tiers-de-builds.json` dice ahora
  motor 283.

## Lo que mostró el informe de Glast Heim (v1.304, 20-dic-2026)

**Pedido** (Angel, con el informe de sus cuatro personajes cazando en Glast Heim): «¿Está funcionando bien?», «Sí, corrígelos y súbelo a
main» y «Verifica que el monje esté usando sus armas y habilidades correctamente».

En general, sí: el teléfono tenía la última (la v290 de Releases es la v1.303), los cuatro cazaban y seguían su build. El informe mostró
cuatro cosas mal, que esta versión corrige.

### Lo que estaba mal y cómo queda

- **El golpe básico del Monje** (`AjusteMedido`). Draus salía con «Golpe básico ×0,64 (medido 284 contra 898)».
  - Desde la v1.303 el golpe calculado incluye la Golpe Trifecta Furiosa, que sale en lugar del golpe normal el 70 % de las veces.
  - Lo medido son solo los golpes normales: la Trifecta llega aparte, como habilidad #263.
  - El factor bajaba hacia 0,5 y la app creía que Draus pegaba menos de lo que pega.

  Ahora lo medido se compara con el golpe normal, sin la Trifecta. Con los números de Draus el factor queda cerca de 1 (≈1,03 a 1,05:
  las esferas espirituales suman +3 de ATQ cada una al golpe normal, y la app no las cuenta).
- **Las flechas por hora** (`Municion.tirosHora` y `Municion.porUso`; `EstrategiaDeHabilidades.peleaCon`, `Pelea.basicos` y
  `Pelea.usos`). El cálculo multiplicaba los monstruos por hora con la habilidad por los golpes normales que pide cada uno sin ella:
  - GrinSluner (Disparo Doble) salía con 6.325 flechas por hora y gasta unas 1.000. «Alcanza para 1 h 11 min» eran unas 7 h, y llevaba
    56.913 flechas, cerca del 20 % de su peso.
  - SandSliner (Ataque Musical con instrumento), 5.205 por hora contra unas 1.100.

  Ahora cuenta, en cada pelea, los golpes normales que de verdad hace y lo que gasta cada uso de la habilidad, por las peleas por hora:
  - con instrumento o látigo el golpe normal no gasta flecha;
  - cada uso gasta lo que dice el motor del juego: 1 flecha el Disparo Doble, la Lluvia de Flechas y el Ataque Musical; 5 balas la
    Secuencia Frenética y el Ataque Generalizado, 10 el Desperado; la Explosión Total, según el nivel;
  - las trampas gastan Trampa, no flechas.

  Lo medido sigue mandando si es más.
- **Los nombres de las habilidades de las cuentas acompañantes** (`Acompanante`). Guardaba las que manda su bot sin traducir, y el informe
  decía «Rajada de Flechas», «Armadilha Congelante» o «Escudo Mágico» (y lo mismo sus avisos, su daño medido y su pantalla). Ahora van
  con el nombre del juego en español, como las de la principal: Disparo Doble, Trampa Congelante, Barrera de Protección.
- **Las habilidades que gastan un objeto que no lleva** (`Registro.sinObjetoPara`, `PerfilDeCombate.sinObjeto`). GrinSluner tenía la Trampa
  Congelante en su lista de ataques sin ninguna Trampa: la app la ponía de respaldo de otro elemento, y el servidor no la deja salir.
  Ahora la app mira la mochila de cada uno:
  - lo que gasta una habilidad que no lleva no va ni de ataque (`HabilidadesPorMonstruo.permitida`) ni de apoyo (`ConfigDeRol.apoyos`):
    las trampas sin Trampa, la Barrera de Protección sin Gema Azul, el Pilar de Fuego desde el nivel 6 sin Gema Azul, Aspersio sin Agua
    Bendita;
  - Arrojar Shuriken y Arrojar Kunai, con un shuriken o un kunai cualquiera;
  - el registro dice por qué: «gasta Trampa y no lleva»;
  - al conseguir lo que falta, vuelve en la revisión siguiente de la config (cada 3 min);
  - con la mochila sin llegar todavía, no se sabe y no se quita nada.

### El Monje (Draus)

- **El arma.** Lleva la Maza del Edén II +5 (ATQ 163), la de las misiones del Edén. En gl_step los tres monstruos son medianos: la maza
  les pega al 100 % y el puño al 75 %. Con el motor, sin los buffs del grupo, en gl_step:

  | Arma | Monstruos por hora |
  |---|---|
  | Maza del Edén II +5 (la que lleva) | 437 |
  | Puño +0 | 439 |
  | Puño +5 | 446 |
  | Nudillera de Púas | 394 |

  Su build pide el Puño desde el nivel 46, pero vale 106.000 z y Draus tiene 10.032 z; ahí la maza rinde lo mismo. En el nivel 60 tiene
  la Maza del Edén III (ATQ 172) y el Puño de Acero del Edén I.
- **Las habilidades** siguen el orden de su build: Habilidad Básica 9, Protección Divina 10, Bendición 10, Aumentar AGI 10, Flagelo del
  Demonio 10, Curar 9, Puños de Hierro 5, Invocar Esfera Espiritual 5, Maestría en Esquivar 5 y Golpe Trifecta Furiosa 4. Los 77 puntos
  están puestos. Lo siguiente: la Trifecta a 10, Puños de Hierro a 10, Golpe Furioso Cuádruple 5 y Remate Furioso 5.
  - Puños de Hierro solo suma con puño, pero es requisito de las esferas y de Maestría en Esquivar: está bien puesto.
  - La Trifecta salió en el 72 % de sus golpes (el motor dice 70 %), con 1.194 de daño medio (el cálculo, unos 1.166).
  - Bendición y Aumentar AGI se renuevan (4 veces cada una en 17,5 min, duran 240 s), las esferas se mantienen y Curar está al 50 %.
  - Sin habilidades de ataque y «solo golpe básico»: con lo que sabe, es lo que más mata.
  - Flagelo del Demonio y Protección Divina sirven: el Fantasma de Viento y el Arquero Raydric son demonios.
- **Los atributos**: FUE 60, AGI 41, VIT 10, INT 1, DES 31, SUE 1, contra 61/42/10/1/31/1 de la fase. Guarda 2 puntos para el siguiente
  de FUE.

Lo único mal era la calibración del golpe básico, corregida arriba.

### Lo que queda (para Angel)

- **La Barrera de Protección de MordeSlime**, sin Gema Azul. Si la puso la app, ya no la pone. Si la pusiste tú en su bot, la app no la
  toca: compra Gemas Azules (600 z, Maestro de Materiales de la plaza de Prontera) o quítala.
- **Las trampas de GrinSluner.** Para que use la Trampa Congelante, cómprale Trampas (150 z, Pociones y Utilidades de Prontera o el Maestro
  de Materiales de la plaza). La app no las compra.
- **Las esferas espirituales** (+3 de ATQ cada una al golpe normal) no están en la medida de las builds: el Monje sería algo mejor de lo
  que dice. La calibración las recoge en vivo.

### Comprobado

- `ArreglosDelInformeV304Test` (núcleo, 7 pruebas):
  - el golpe básico del Monje con la Trifecta, comparado con el golpe normal (factor 1 midiendo lo mismo);
  - las flechas del Cazador con Disparo Doble: los golpes normales más los usos, menos que antes, y sin habilidad como siempre;
  - donde la habilidad no hiere (el Whisper, un fantasma, en gl_sew01), solo los golpes normales, y un número en todos los mapas;
  - el Bardo con instrumento: solo los Ataques Musicales;
  - lo que gasta cada uso;
  - la Trampa Congelante: con Trampa, en la lista general de respaldo (lo que se vio en GrinSluner); sin Trampa, fuera, con su porqué;
  - la Barrera de Protección sin Gema Azul, fuera del apoyo.
- `HabilidadesDelAcompananteV304Test` y `HabilidadesSinObjetoV304Test` (app, Robolectric): los nombres de las habilidades de un
  acompañante, y lo que le falta a cada habilidad según la mochila.
- **En esta sesión**, el núcleo entero: 248 archivos de prueba, 1.499 pruebas, todas bien. `TiersDeBuildsV298Test` también: la medida de
  las builds no cambia (lo nuevo de la pelea solo cuenta la munición), así que los tiers siguen al día.
- **En «Pruebas»**: el núcleo, la app (125 pruebas, todas bien), las capturas y el APK final. La primera vez falló la prueba del
  acompañante: corre en el hilo de la pantalla, donde la traducción del juego no espera a estar leída, y salía «Ráfaga de Flechas». En el
  teléfono lo que manda el servidor llega fuera de ese hilo y sí espera; la prueba ahora la lee antes.

## El bot del Monje, parado en Kunlun (v1.305, 20-dic-2026)

**Pedido** (Angel, con el informe de la v291 de Releases, que es la v1.304): «Revisa a fondo por qué el bot del monje se ha estado parando
solo».

### Lo que mostró el informe

- Draus: «Viajando · gonryun», «Conectado en el mapa · Bot apagado · mapa gonryun» y «11 min conectada · 0 monstruos».
- «Mapa: convendría Campo de Amatsu (01), pero el piloto de misiones decide el mapa mientras está activo».
- «Ignorados · Draus: Ruande, la cueva del norte (F2): el bot también mata a Kaho y Sea Otter»: lo que cazaba el piloto estaba en Ruande (F2).
- «Daño medido: … Golpe básico ×0,50 (medido 183 contra 820 calculado)».

### Por qué se paraba

1. El piloto de misiones mandaba a Draus (nivel 59) a Ruande, la cueva del norte (F2), que abre en el nivel 60 (ahí solo viven el Stalactic
   Golem, Kaho y Sea Otter). Era una misión que elegiste tú, la Historia que pusiste o una del grupo. Desde la v1.289, lo que eliges va al
   mapa de la misión aunque no abra para el de menor nivel del grupo, para que el líder entre; pero ahí no abría ni para quien viajaba.
2. El juego no deja viajar a un mapa que no abre para tu nivel (el cliente lo marca «Abre no Nv. 60»). La sesión esperaba 60 s, escribía
   «No llegué a beach_dun2 en 60 s» y dejaba la vuelta pendiente.
3. Cada 90 s el piloto volvía a pedir el viaje, sin fin.
4. Con el piloto «activo», el autopiloto no cambia de mapa, y en una ciudad el bot no se enciende. Draus se quedaba en Kunlun con el bot
   apagado.

### Lo que cambia

- **El piloto de misiones** (`PilotoDeMisiones.nivelPropio`), con el nivel de quien viaja: la principal en su piloto y cada acompañante en
  el suyo.
  - Lo que no abre para quien viaja espera sin el turno, aunque lo hayas elegido tú, sea la Historia que pusiste o sea del grupo:
    “«Misión»: Ruande, la cueva del norte (F2) abre en el nivel 60 y tengo 59; la sigo cuando llegue (antes el juego no deja viajar ahí).”
  - Le toca a lo siguiente de la cola. Si no hay nada más, el piloto deja de estar activo y el autopiloto elige el mapa.
  - Sigue en la cola: al llegar al nivel, va.
  - Con el grupo, lo que elegiste tú sigue yendo al mapa de la misión si el líder entra aunque otro no (como desde la v1.289).
- **Los viajes que no llegan** (`Sesion.mapasSinViaje`). Cubre lo que la app no sabe: una entrada que el juego no deja, un mapa que ya no
  existe.
  - Si el viaje al mismo mapa no llega en 60 s tres veces seguidas, ese mapa no se pide más por 30 min: «El viaje a X no llegó 3 veces
    seguidas: no lo pido más por 30 min (…)».
  - Mientras tanto, el piloto deja esperando lo de ese mapa, sin el turno: «el viaje a X no llegó las últimas veces; sigo con lo demás y lo
    vuelvo a probar en un rato». La vuelta pendiente tampoco lo reintenta.
  - Llegar a ese mapa borra la cuenta. Pasados los 30 min se prueba otra vez.
- **Parada en una ciudad** (`Autopiloto.paradaEnCiudad`).
  - Es la principal en una ciudad con el bot apagado, sin que lo apagaras tú, sin una vuelta pendiente y sin un mapa que fijaste.
  - Ahí el cambio de mapa del autopiloto va ya: no espera los 30 min entre cambios ni termina de explorar. Dice «Mapa: X — aquí no se caza
    (es una ciudad) · …».
  - Cuenta como ciudad lo que dice el juego del mapa del bot (`contexto.ehCidade`, lo mismo que usa el juego para no cazar), una de las
    ciudades del juego o un mapa que el catálogo del servidor no tiene para cazar.
- **Las ciudades** (`Praca.CIUDADES`): ahora las 55 de la wiki del juego.
  - Faltaban 18, entre ellas las 8 que abrió la nota 1.0.7 (Rachel, Veins, Umbala, Brasilis, Amatsu, Louyang, Ayothaya y Kunlun) y
    Moscovia.
  - Una llegada a Kunlun durante la visita a la Plaza de EXP contaba como haber entrado.
- **El golpe básico guardado** (`MedidorDeCombate.revisarBasico`).
  - El «×0,50 (medido 183 contra 820 calculado)» es de antes de la v1.304, y lo guardado no se rehacía.
  - Los 820 son el golpe con la Golpe Trifecta Furiosa adentro, lo que calculaba la v1.303 (con el motor, unos 800 en la Mazmorra de
    Gonryun).
  - El golpe normal de Draus da unos 150 a 200 según el mapa: los 183 medidos son eso.
  - Con ×0,50 la app creía que Draus pegaba la mitad y le convenía un campo más fácil (el Campo de Amatsu (01)).
  - Ahora lo guardado lleva su versión. El golpe básico guardado antes, en quien tiene la Trifecta, se suelta una vez y se vuelve a medir.
    Lo demás medido (el daño recibido, las habilidades) se queda.

### Lo que queda (para Angel)

- **Qué misión era.** En la Actividad de Draus, las líneas «No llegué a beach_dun2 en 60 s», «Misión …» o «Viajo a …» lo dicen. Si es una
  misión que elegiste tú para Ruande (F2), sigue en la lista y va sola cuando Draus llegue al nivel 60.
- **Por qué estaba en Kunlun** no se ve en el informe (0 muertes hoy). Puede ser el NPC de una misión, la salida de la Plaza de EXP o
  el renacimiento: desde la nota 1.0.7 puede caer en las ciudades nuevas. Si se repite, el autopiloto lo saca de ahí en la vuelta
  siguiente (cada 3 min).

### Comprobado

- `BotParadoEnLaCiudadV305Test` (núcleo, 12 pruebas):
  - lo que elegiste tú, a un mapa que no abre para quien viaja, espera sin el turno y sin frenar al autopiloto, y va al llegar al nivel;
    sin saber el nivel, como antes;
  - con el grupo, el líder de nivel 61 va aunque otro tenga 59;
  - el turno pasa a la misión que sí se puede (la Mazmorra de Gonryun (F2), que abre en el 59);
  - tampoco va lo que el grupo caza de un acompañante, ni la Historia que pusiste;
  - un mapa al que el viaje no llega espera, salvo estando ya ahí, y se pide otra vez al volver a probarse;
  - en la sesión: tres viajes que no llegan dejan de pedirse 30 min, con su línea, y llegar los borra;
  - las ciudades nuevas, y una llegada a Kunlun durante la visita a la plaza no cuenta como entrar;
  - el golpe básico de un Monje guardado antes se suelta una vez (el daño recibido se queda) y el de un Cazador no;
  - el golpe de Draus en la Mazmorra de Gonryun (F2): unos 800 con la Trifecta, unos 180 sin ella.
- `ParadaEnLaCiudadV305Test` (app, Robolectric, 4 pruebas):
  - en Kunlun con el bot apagado, el mapa va ya;
  - con el bot encendido, en un mapa de caza, pausado por ti o con un mapa que fijaste, no;
  - una ciudad que la app no conoce la dice el juego, pero solo la del mapa del bot.
- **En esta sesión**, el núcleo entero: 249 archivos de prueba, 1.511 pruebas, todas bien.
- **En «Pruebas»**: el núcleo, la app (con las 4 nuevas), las capturas y el APK final, todo bien a la primera.

## El grupo 2 se deshacía al jugar a mano a su líder (v1.306, 20-dic-2026)

**Pedido** (Angel): «Si entro a una cuenta manualmente del grupo 2, se disuelve el grupo».

### Por qué se deshacía

1. Al entrar con una cuenta desde el navegador (o con «Jugar a mano»), la app la suelta: queda a mano hasta «Volver al automático».
2. Si esa cuenta es la líder del grupo 2 (o del 3), las que la siguen se quedaban sin su líder en la app. Desde la v1.292, la que sigue a una
   líder que no está conectada en la app juega sola hasta que vuelva.
3. Jugando sola, su coordinador de grupo sale del grupo del juego si está con otra de tus cuentas (v1.269: «juego por mi cuenta y estoy en un
   grupo con …»). Con la líder adentro, salía cada una: el grupo se deshacía.
4. Además, su config era la de quien caza sola: el apoyo atacaba en vez de curar y dar sus buffs.

Con la cuenta que lleva el grupo 1 no pasaba: las de su grupo siguen al líder en el navegador. Tampoco al jugar a mano a una que sigue: la
líder la deja en el grupo (es tuya y está a mano).

### Lo que cambia

- **Las que siguen a una líder que juegas a mano** (`Acompanante.liderAMano`) la siguen como al líder en el navegador
  (`ConfigDeGrupo.conLiderAMano`, con `liderExterno`):
  - siguen en el grupo del juego: ya no salen por estar con otra de tus cuentas;
  - van a su mapa y su canal (con el teletransporte del grupo o viajando) y, mientras entras con su cuenta, la esperan en el grupo;
  - si la corona quedó en una de ellas, se la devuelven a la líder;
  - fuera del grupo, entran al suyo con la contraseña que dejó la líder, por la lista de grupos o con su invitación (la del grupo 1, no);
  - con el nombre y las reglas de ese grupo (las de Cuentas y grupos).
- **Sus papeles** se reparten entre las de ese grupo que lleva la app, como con el líder en el navegador: el apoyo sigue de apoyo (con el
  espacio de las builds de puntos de apoyo) y, sin tanque, Kyrie Eleison y Assumptio van a la líder.
- **No eligen mapa ni hacen sus misiones**: el mapa lo eliges tú con la líder. Su piloto espera («Su piloto espera: a su grupo lo lleva …,
  que juegas a mano; para que haga lo suyo, ponla a jugar sola.»). Van solas a la tienda y hacen lo del Eden y lo que se hace solo.
- **No limitan los mapas del grupo 1**, como las que siguen a otra de tus acompañantes.
- **Al soltar la cuenta o al volver al automático**, el cambio va en el momento (antes, en el segundo siguiente). Si el juego la saca porque
  entraste con ella desde otro lugar, también: desde que el juego lo dice, la app la cuenta a mano. Siguen a la líder por el nombre que dio
  el juego o, si ya no está en la app, el de cuando la soltaste; soltada sin estar conectada, el de su ranura (antes quedaba el de la última
  vez, aunque hubieras cambiado de personaje).
- **En pantalla**:
  - su ficha dice «Grupo 2 · sigue a …, que juegas a mano» (antes, «por ahora sola: … no está cazando»);
  - en la Actividad, «Voy en Grupo 2: sigo a …, que juegas a mano (sin salir del grupo del juego)»;
  - el aviso de «Jugar a mano» de una líder dice que las de su grupo la siguen sin salir del grupo del juego;
  - «Ir a cazar aquí» con una de ellas no la mueve: el mapa lo decide su líder.
- **Al volver la líder al automático**, la siguen en la app como antes (v1.292).

### Lo que queda (para Angel)

- Si llevas a la líder a una ciudad, las de su grupo van con ella y la esperan ahí, como con el líder en el navegador. Para que cacen
  mientras tanto, ponlas a jugar solas en Cuentas y grupos.
- Una líder que no está en la app por otra cosa (la contraseña, la cuenta bloqueada) sigue como antes: las suyas juegan solas hasta que
  vuelva.

### Comprobado

- `GrupoConLiderAManoV306Test` (núcleo, 5 pruebas):
  - la config de la que sigue a la líder a mano: su líder, su nombre de grupo, y las del grupo 1 aparte y en otro grupo;
  - en el grupo del juego con su líder no sale, ni crea otro, ni invita; con la config de antes salía («juego por mi cuenta…»);
  - va con su líder a su mapa y, con la líder desconectada un momento (mientras entras con ella), espera en el grupo;
  - si la corona quedó en ella, se la devuelve a la líder;
  - acepta la invitación de su grupo y no la del grupo 1.
- `AppRealTest.laQueSigueALaLiderAManoSigueEnSuGrupo` (app, Robolectric): su ficha dice «Grupo 2 · sigue a Alondra, que juegas a mano» y no
  elige su mapa; sin la líder en la app por otra cosa, «por ahora sola», como antes.
- **En esta sesión**, el núcleo entero: 250 archivos de prueba, 1.516 pruebas, todas bien.
- **En «Pruebas»**: el núcleo, la app (con la nueva), las capturas y el APK final, todo bien a la primera.

## La caza sin Android, primer paso: el módulo, la conexión y lo guardado (v1.307, 21-dic-2026)

**Pedido** (Angel): «Sí, sigue con la fase 11.1», la primera parte del servidor opcional (`PLAN_PROGRESION.md`, fase 11). Antes: «Sigo
queriendo la opción de poder usar un servidor opcionalmente y verlo en el celular» y «Hazlo con Google cloud».

### Lo que pasaba

- La caza solo compilaba dentro de la app de Android, y el servidor necesita la misma caza, no una copia.
- No se puede mudar de a un archivo: el servicio, el registro, el autopiloto y lo guardado se usan en círculo. El registro y el autopiloto
  le preguntan al servicio (`ServicioCaza.sesionDe`, `principalEnPraca`…), y lo guardado (`Preferencias`) lee y escribe el autopiloto.
- Lo guardado pedía el `Context` de Android en cada una de sus 99 funciones.

### Qué cambia

Nada de cómo juega ni de lo que muestra la app. Es el primer paso para que la caza corra también en el servidor (fase 11.2).

**1. El módulo `caza/`.** Kotlin puro, como `nucleo/`: se compila y se prueba solo (`gradle -p caza test`), y la app lo usa como al núcleo.
«Pruebas» y «Compilar APK» corren sus pruebas.

**2. La conexión con el juego, en la caza.** `RedOkHttp` (el WebSocket y los archivos del juego) ya no usaba Android: pasa tal cual.
`BuildConfigLite` también, con la plataforma aparte. En el celular, el juego sigue viendo «RoIdleApp/1.307 (Android)».

**3. Lo guardado, sin Android** (`Guardado` y `Almacenes`, en la caza):
- `Preferencias` guarda con `Almacenes` en vez del `Context`: 92 de sus 99 funciones. Sus métodos se llaman como los de Android y hacen
  lo mismo, así que lo que guarda no cambió.
- **En el celular** (`AlmacenesAndroid`): las mismas SharedPreferences, las mismas claves y la misma carpeta. Al actualizar no se pierde
  ni se mueve nada.
- **En el servidor** (`AlmacenesEnArchivos`): un archivo JSON por nombre, con el tipo de cada valor. Se escribe en un archivo aparte y
  después se pone en su lugar: un corte a mitad de camino deja el de antes. Un archivo que no se puede leer se aparta como `.roto`.
- La pantalla y el servicio siguen llamando con el `Context`: `PreferenciasConContext.kt` tiene las mismas 87 funciones públicas con el
  `Context` (las arma un script desde las de `Preferencias`).
- Siguen con el `Context` las 6 que leen tus cuentas o los interruptores de Ajustes: el reparto de tus grupos, el grupo y «lo que hace solo».
  Pasan cuando tus cuentas tengan su pieza.

### Lo que sigue (fase 11.1)

1. Tus cuentas (`Credenciales`, cifradas por Android) y el reloj, con sus piezas. El registro, el autopiloto y los acompañantes, sin Android.
2. El servicio partido en dos: la caza, sin Android, y lo de Android (la notificación, mantenerse despierto, arrancar y parar).
3. La mudanza de todo eso a `caza/`.

### Lo que queda para Angel

- Nada: la app se ve y juega igual. La versión nueva se instala sola, como siempre.

### Comprobado

- `AlmacenesEnArchivosTest` (caza, 7 pruebas):
  - lee lo que se escribió, con su tipo, y sin nada da el valor por omisión;
  - queda en el archivo: abierto otra vez, lo lee igual, y cada nombre tiene el suyo;
  - como en Android: `remove`, un put de null, `clear` (borra lo que ya estaba, no lo del mismo editor) y el último cambio de cada clave;
  - leer con otro tipo es un error, como en Android;
  - un archivo roto se aparta y se empieza de cero, y un nombre con barras no sale de su carpeta.
- `RedOkHttpTest` (caza, 4 pruebas), contra un puente del juego de mentira:
  - abre, manda, recibe y cierra, y todo llega en el hilo de la sesión;
  - el juego ve el Origin y el User-Agent de siempre;
  - una conexión que no abre avisa el cierre con −1;
  - lee los archivos del juego como texto o binario, y un error es un error;
  - con el hilo de la sesión apagado, lo que llega se descarta sin error.
- `LoGuardadoV307Test` (app, Robolectric, 4 pruebas):
  - lo que guarda la app queda en las SharedPreferences de antes, con la misma clave, y lo de antes se lee igual;
  - los archivos sueltos van en la carpeta de la app;
  - lo que sigue con el `Context` (el reparto de tus grupos) guarda igual;
  - el servidor guarda igual que el celular: la misma serie de cambios deja lo mismo en los dos.
- **En esta sesión**, con el SDK de Android bajado aquí por primera vez (`CLAUDE.md`, «Entrega»):
  - la app compila;
  - sus 134 pruebas pasan: las 130 de antes, sin tocarlas, y las 4 nuevas;
  - el APK final se arma;
  - la caza pasa sus 11 pruebas;
  - el núcleo entero: 250 archivos de prueba, 1.516 pruebas, todas bien.
- **En «Pruebas»**: el núcleo, la caza (su paso nuevo), la app (con las nuevas), las capturas y el APK final, todo bien a la primera.

## La caza sin Android, segundo paso: el reloj, la pantalla y tus cuentas (v1.308, 21-dic-2026)

**Pedido** (Angel): «Sí, sigue con la fase 11.1» (`PLAN_PROGRESION.md`, fase 11). Sigue a la v1.307.

### Lo que pasaba

- El registro, el autopiloto y los acompañantes todavía usaban Android en tres cosas:
  - el reloj (`SystemClock`);
  - el hilo principal, para avisarle a la pantalla y para no esperar ahí la traducción del juego;
  - la prioridad de fondo del hilo del autopiloto.
- Tus cuentas (`Credenciales`) se leían con el `Context`, cifradas por Android. De ellas dependían las 6 funciones de `Preferencias` que
  seguían con el `Context` (el reparto de tus grupos, el grupo y «lo que hace solo»), los interruptores de Ajustes y los personajes.

### Qué cambia

Nada de cómo juega ni de lo que muestra la app.

**1. El reloj, la pantalla y la prioridad de fondo** (`Plataforma`, en la caza):
- **En el celular** las pone la app al arrancar, con lo mismo de antes: `SystemClock.elapsedRealtime()`, el hilo principal de Android y la
  prioridad de fondo de Android. Lo hace `AppRoIdle`, la clase de la app (nueva en el manifiesto), antes que la pantalla y el servicio.
- **En el servidor**: el reloj de la JVM. No hay pantalla: lo que se le avisa corre en un hilo aparte, de a uno; ahí se podrá publicar el
  estado en Firebase (fase 11.3). El hilo del autopiloto queda con la prioridad de siempre.
- El servicio también mide con este reloj (sus 11 usos).

**2. Tus cuentas** (`Almacenes.secreto`):
- `Credenciales` guarda con `Almacenes`. Sus reglas son las mismas en el celular y en el servidor: los 6 lugares, cambiar de lugar dos
  cuentas con lo suyo, los perfiles de equipo y las cuentas hechas desde la app.
- **En el celular**, en las preferencias cifradas de siempre. Lo de Android pasó tal cual a `CuentasCifradas`: abrirlas una vez, guardar sin
  cifrar mientras el almacén de llaves falla y pasarlo a lo cifrado cuando vuelve a andar. Al actualizar no se mueve nada.
- **En el servidor**, en `secreto/cuentas.json`, aparte de lo demás. Las carpetas y los archivos de `AlmacenesEnArchivos` solo los lee el
  usuario que corre el programa, como lo privado de Android.

**3. Lo demás, sin Android**: las 99 funciones de `Preferencias`, los interruptores de Ajustes › Lo que hace solo (`LoQueHaceLaApp`), los
personajes (`Personajes.kt`) y las casillas de los mapas (`CasillasDelJuego`). Con eso, el registro, el autopiloto, los acompañantes y el
farmeo de equipo ya no usan nada de Android. Solo queda el servicio (`ServicioCaza`), que es lo siguiente.

**4. Las funciones con el `Context`**, para la pantalla, las escribe una herramienta nueva: `herramientas/con-context.py`. Quedan 95 en
`PreferenciasConContext.kt` y 36 en `CredencialesConContext.kt`. Al agregar una función que guarda, se vuelve a correr.

### Lo que sigue (fase 11.1)

1. El servicio partido en dos: la caza, sin Android, y lo de Android (la notificación, mantenerse despierto, arrancar y parar, la
   actualización de la app).
2. La mudanza de todo eso a `caza/`.

### Lo que queda para Angel

- Nada: la app se ve y juega igual. La versión nueva se instala sola, como siempre.

### Comprobado

- `PlataformaTest` (caza, 4 pruebas):
  - el reloj avanza y no vuelve atrás;
  - sin pantalla, lo avisado corre después, de a uno, en orden y en su hilo;
  - ahí se puede esperar lo lento.
- `AlmacenesEnArchivosTest` (caza, 2 pruebas nuevas): tus cuentas van aparte y quedan al volver a abrir; lo guardado solo lo lee su usuario.
- `PiezasV308Test` (app, Robolectric, 6 pruebas):
  - la app de Android le da a la caza el reloj de siempre y su hilo principal al arrancar;
  - lo que se le manda a la pantalla corre en el hilo principal cuando le toca;
  - el registro le avisa a la pantalla como antes: una vez, a los 400 ms;
  - tus cuentas por su pieza son las mismas que con el `Context`, en el mismo lugar de antes;
  - el servidor guarda tus cuentas con las mismas reglas: guardar, fijar un mapa, «solo apoyo» y cambiar de lugar dejan lo mismo que en el
    celular;
  - tus grupos en el servidor: el reparto, el grupo y los interruptores, con sus cuentas.
- **En esta sesión**:
  - la app compila;
  - sus 140 pruebas pasan: las 134 de antes, sin tocarlas, y las 6 nuevas;
  - el APK final se arma;
  - la caza pasa sus 17 pruebas.
- **En «Pruebas»**: el núcleo, la caza, la app (con las nuevas), las capturas y el APK final, todo bien a la primera.
