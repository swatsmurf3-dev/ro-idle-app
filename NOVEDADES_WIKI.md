# Novedades de la wiki del juego (2 al 13 de diciembre de 2026)

Este documento estudia todo lo nuevo de la wiki interna del juego, del 2 al 13 de diciembre: cómo funciona cada cosa y qué le toca a
la app. Las fuentes son la copia del 13-dic de la rama `cliente-del-juego` (cliente 2.0.0-20261212125550, wiki a7174a5621, motor
contenido 271, rev 6409383d6f):

- las páginas de la wiki (`wiki/editorial.json`: guías, sistemas, FAQ, glosario y novedades);
- el código del cliente (`cliente/Online.js`), para los paquetes y sus campos;
- el motor de combate (`wiki/motor.js`), para las fórmulas;
- el código de la app, para ver qué hace hoy.

El estudio no cambia nada de la app. Sirve para leer y decidir.

La [sección 12](#12-segunda-lectura-13-dic) es una segunda lectura del mismo día. El juego no publicó nada más nuevo, y los datos de la
app están al día. Encontró un problema en la herramienta de las builds y los perfiles listos del bot para el Bardo y la Odalisca.

La [sección 13](#13-las-notas-de-parche-del-servidor-21-nov-al-11-dic) lee las 25 notas de parche del servidor, del 21-nov al 11-dic.
De ahí salen las correcciones de la v1.218:
- el refinador ahora se llama «Refino», y por eso los personajes no lo encontraban;
- las cartas ya no se venden al NPC;
- la app ve la pieza rota.

El HIT y la FLEE con el nivel ×1,35 y la DEX 150 del lanzamiento ya los puso la v1.217 (el motor de la app revisado contra el del
juego).

La [sección 14](#14-farmar-por-conta-própria-6-dic) estudia «Farmar por conta própria», la opción del bot para que cada uno del grupo
cace su zona del mapa. Explica cómo funciona, qué se gana y qué se pierde, y qué haría falta en la app.

[FARMEO_DE_EQUIPO.md](FARMEO_DE_EQUIPO.md) sigue con el equipo: de dónde sale, qué busca cada uno de los cuatro según su build, dónde le
cae y cuánto tarda, y una propuesta para farmearlo con esa opción.

## En corto

| Fecha | Novedad | Qué es | La app |
|---|---|---|---|
| 11-dic | **Torre sem Fim** | 50 pisos en grupo de 4 de clases distintas. 1 entrada gratis por semana, premios la primera vez y un cofre semanal | Sí (v1.222): la subida gratis de cada semana |
| 2-dic | **Cofre da Cidade** | Se dona zeny a una meta común. Quien donó gana de +10 a +50 % de EXP de base por 2 h | No (Angel: no donar zeny) |
| 2-dic | **Família y Armazém da Família** | Hasta 4 cuentas comparten un armazém de 600 casillas. Solo el VIP guarda | No |
| 2-dic | Álbum de Cartas | Registrar una carta da un bono permanente a la cuenta | Sí (v1.190) |
| 3-dic | Culinária | Cocinar y comer platos | Sí (v1.209). La quest se hace a mano |
| 4-dic | Armazém en lote | Guardar y sacar muchas cosas de una vez | Sí (v1.207) |
| 6-dic | Medidor | Daño y curación del grupo | Sí (v1.208) |
| 6-dic | **Farmar por conta própria** | En el grupo, cada uno caza su zona del mapa y la EXP se sigue repartiendo (nota 1.1.6; la wiki no lo explica) | No. Para decidir (sección 14) |
| 7 y 9-dic | **Ressonância, Despensa y Ração Alquímica** | Bonos del homúnculo según la intimidad. Despensa sin peso de 1.000 unidades. Una comida con +10 % de daño | La Despensa sí (v1.221). Los bonos los aplica el servidor |
| 3-dic | Guía «Conjuração e DEX» | El lanzamiento se anula con **DEX 150** | Sí (v1.217). Antes usaba 130 y calculaba lanzamientos más cortos |
| 4-dic | Builds 28 → 33 | Bruxo de Conjuração Rápida, Super Aprendiz de Magia y otras | Sí (v1.219), con la herramienta corregida |
| 9 al 13-dic | Motor 265 → 271 | Balance de habilidades | Sí (v1.206, v1.210 y v1.213) |
| 2 al 11-dic | Guías y sistemas actualizados | Missões, Bot, MVPs, Poções, Cartas, VIP, Asa de Mosca, Runas… | Ver cada sección |

## Lo que pide un cambio o una decisión en la app

1. **La DEX que anula el lanzamiento es 150, no 130. Hecho en la v1.217.** La app creía que los magos lanzaban más rápido de lo que
   lanzan: un 30 % más rápido con DEX 99 y un 62 % con DEX 120 ([detalle](#la-dex-que-anula-el-lanzamiento-150-no-130)).
2. **Builds oficiales. Hecho en la v1.219.** La wiki tiene 7 que la app no guardó (Bruxo de Conjuração Rápida, Super Aprendiz de Magia, Ninja de
   Arremesso…). Una que la app usa, `Rogue/adaga-critico`, ya no existe. Arreglo: corregir primero
   `herramientas/equipo-de-builds.py`, que tal cual borraría el bono de 24 piezas del Éden y del Valhalla. Después, correrla y
   ajustar tres asociaciones ([detalle](#9-builds-nuevas-28--33) y
   [la herramienta](#antes-de-poner-al-día-las-builds-la-herramienta-borraría-24-bonos)).
3. **Torre sem Fim. Hecho en la v1.222.** Es la novedad grande. La wiki dice que se puede entrar con las 4 cuentas propias si son de 4
   clases distintas. La entrada gratis de cada semana da EXP, zeny, Selos de Runa, Elunium y Oridecon. La app sube sola una vez por
   semana con los 4, sin pagar nada, y reclama los premios ([detalle](#1-torre-sem-fim-11-dic)).
4. **Pociones Compactas. Hecho en la v1.220.** Hacen lo mismo y pesan mucho menos: la Roja pesa 1 en vez de 5. La app compraba
   siempre la más barata por HP, así que nunca elegía la Compacta. Ahora completa con Compactas cuando con las normales que caben
   volvería a la tienda en menos de 20 min de caza ([detalle](#poções-2-dic)).
5. **Despensa del homúnculo. Hecho en la v1.221.** Guarda hasta 1.000 comidas sin peso, y esas comidas no cuentan para las misiones.
   La línea del Alquimista guarda ahí cada 30 min la comida del homúnculo que sobra en la mochila y saca lo que piden las misiones
   ([detalle](#5-el-homúnculo-ressonância-despensa-ração-alquímica-e-intimidad-7-y-9-dic)).
6. **Sin cambio:**
   - El Cofre: Angel no quiere donar zeny.
   - La Família: guardar pide VIP.
   - Los Selos de Runa: la app no resortea, por pedido de Angel.
   - Las dos contradicciones de la wiki: la app lee esos valores del servidor ([detalle](#contradicciones-de-la-wiki)).
7. **Las notas de parche del servidor.** Lo que pedían cambiar ya está en la v1.217 y la v1.218. Quedan para decidir el reset de habilidades
   gratis hasta el 10/01/2027, la reparación sola de la pieza rota y «Farmar por conta própria»
   ([detalle](#13-las-notas-de-parche-del-servidor-21-nov-al-11-dic)).

---

## 1. Torre sem Fim (11-dic)

### Quién entra y cómo

- **Personajes de nivel 50 o más**, en un grupo de **exactamente 4**, todos en el mapa de **Alberta**. Se habla con el **Guardião da
  Torre**, que también está en el menú de viaje.
- La wiki lo dice así: «Podem ser as suas 4 contas, desde que sejam 4 classes diferentes».
- Solo el **líder** inicia la subida. Cada miembro tiene **30 s** para aceptar, y nadie paga hasta que aceptan todos.
- No se entra de **05:00 a 09:00** (hora de Brasilia), antes del Server Save.
- **Una clase por grupo.** Las clases de una misma línea cuentan como iguales:
  - la transclase repite (Caballero y Lord Knight);
  - el personaje montado y el baby repiten;
  - una 1ª clase sin 2ª es ella misma (dos Espadachines repiten).

  Son distintos:
  - las dos 2ª clases de una misma 1ª (Caballero y Cruzado);
  - Bardo y Odalisca;
  - Aprendiz y Super Aprendiz.

  La regla solo vale dentro de la Torre.
- **Hora pico.** Cada cuenta empieza 1 subida y hay un tope global de subidas a la vez, con otro tope fuera del pico. La ventana dice
  cuántos lugares quedan y hasta qué hora dura el pico.

### Entradas

- **1 entrada gratis por semana y por personaje.** Vuelve el lunes a las 00:00 (Brasilia). Siempre empieza en el piso 1.
- Hasta **2 entradas más por semana** con el **Ticket da Torre** (3 RO Cash en el RO Shop, ítem 9003013). Cada cuenta compra hasta 2
  por semana. No se vende ni se intercambia, pero pasa por el Armazém da Família.
- **Saltar pisos:** solo con ticket, y a un piso que los 4 ya alcanzaron esa semana. Cuesta **5.000.000 z** por jugador hasta el piso
  24 y **10.000.000 z** del 25 en adelante. Los pisos saltados no dan el Baú do Topo.

### Los pisos

- Del 1 al 25 son el primer mapa (`1@tower`) y del 26 al 50 el segundo (`2@tower`).
- Al morir el último monstruo, en **5 s** el grupo sube solo con el bot.
- Hay **12 min por piso** (si se acaban, el piso empieza de nuevo) y **4 h** para toda la subida.
- Cada 5 pisos hay **MVP**:

  | Piso | MVP | Piso | MVP |
  |---|---|---|---|
  | 5 | Besouro-Ladrão Dourado | 30 | Lady Branca |
  | 10 | Abelha-Rainha | 35 | General Tartaruga |
  | 15 | Maya y Freeoni | 40 | Samurai Encarnado |
  | 20 | Drake | 45 | Osíris |
  | 25 | Flor do Luar | 50 | Faraó y Amon-Ra |

- La wiki trae la lista completa de cada piso: de 30 a 60 monstruos conocidos (Poring y Metaling en el 1, Kraben en el 41, Grizzly en
  el 49…).
- Hay **7 especies que solo existen en la Torre**: Ovo de Besouro-Ladrão (nivel 4), Ovo de Dragão (43), Zangão Gigante (56), Vento da
  Colina (43), Poltergeist (51), Mão de Ferro (47) y Verme Ancião (67). Sus cartas caen al 0,005 %, como las demás.

### Nivel de Amenaza

El líder lo elige al entrar. La tasa se paga **una vez por jugador** y **no se devuelve** si no se llega al final.

| Nivel | HP y ATK de los monstruos | EXP y drop | Tasa por jugador |
|---|---|---|---|
| 0 | +0 % | +0 % | gratis |
| 1 | +25 % | +4 % | 50.000.000 z |
| 2 | +50 % | +8 % | 75.000.000 z |
| 3 | +100 % | +12 % | 100.000.000 z |
| 4 | +150 % | +16 % | 175.000.000 z |
| 5 | +250 % | +20 % | 250.000.000 z |

### Muerte y reglas adentro

- Quien cae se queda caído hasta que alguien vivo use Ressuscitar o una Folha de Yggdrasil. Al terminar el piso se levanta con HP y SP
  llenos. Si cae el grupo entero, los 4 vuelven al comienzo del piso.
- El grupo queda trabado: nadie entra ni sale.
- No funcionan el teletransporte, la Asa de Mosca (tampoco la Infinita) ni el Dormir.
- Si se cae la conexión, al volver el personaje aparece en el piso del grupo. Quien sale con el botón puede volver por el Guardião
  mientras siga la subida.
- Después del piso 50 hay **60 s** para salir.

### Premios

**La primera vez en cada hito**, una vez por personaje y para siempre. Se reclaman en la ventana de la Torre. Todo queda **atado al
personaje**, menos el zeny. Las dos cartas sorteadas nunca son iguales. Además, **cada piso nuevo da +1 % de la barra de EXP** de base y
de clase (no en el nivel máximo).

| Piso | Premio | Título (es de la cuenta) |
|---|---|---|
| 5 | 500.000 z | — |
| 10 | 1 Ticket da Torre | Recruta da Torre |
| 15 | 1 Selo de Runa | — |
| 20 | 2 Selos de Runa | Andarilho da Torre |
| 25 | 2 Selos de Runa | Escalador da Torre |
| 30 | 1 Selo de Runa y 2.000.000 z | Desafiante da Torre |
| 35 | 1 Goma de Mascar y 2.500.000 z | — |
| 40 | 1 Selo de Runa y 1 carta sorteada de los monstros comunes de la Torre | Conquistador da Torre |
| 45 | 2 Selos de Runa | — |
| 50 | 2 Selos de Runa y 1 carta sorteada | Mestre da Torre |

**Cada semana, el Baú do Topo**, por personaje:

- Lo dan los pisos 30, 40 y 50, y es igual en cualquier nivel de amenaza.
- Vuelve el lunes a las 00:00.
- El que no se reclama llega por el **correo** al cambiar la semana.

| Piso | Baú do Topo |
|---|---|
| 30 | 2 Elunium y 2 Oridecon |
| 40 | 3 Elunium y 3 Oridecon |
| 50 | 1 Selo de Runa, 5 Elunium y 5 Oridecon |

- **MVP de la Torre:** cada objeto que suelta va a uno de los 4, sorteado entre los que están. La carta del MVP también puede caer.
  El Velho Álbum de Cartas no cae. El nivel de amenaza suma su bono de drop. Cada abate cuenta en el Codex.
- **Si el servidor se cae** durante una subida, devuelve la entrada (la gratis, o el ticket por correo) y el zeny pagado.
- Ítems: Selo de Runa 9000159, Ticket da Torre 9003013, Goma de Mascar 9000123.

### El protocolo

**El viaje** va por `RAGIDLE_CACA_ACAO` (4058):

- primero `{acao: "torre", passo: "ir"}`;
- al cargar el mapa, `{acao: "torre", passo: "chegou"}`.

La Torre aparece en la pestaña «Instâncias» cuando el catálogo de caza trae `torre: {mapa}`.

**Lo que pide el cliente** (`RAGIDLE_TORRE`, CZ 4130). Todo lleva `v: 1`:

| Acción | Campos |
|---|---|
| `abrir` | — |
| `escolher` | `nivel`, `andarInicial` |
| `iniciar` | `nivel`, `andarInicial` (solo el líder) |
| `responder` | `aceita` (sí o no) |
| `entrar` | — (volver a la subida) |
| `sair` | — |
| `torre-resgatar` | `andar` |
| `torre-resgatar-todos` | — |
| `torre-resgatar-bau` | `andar` |

**Lo que contesta el servidor** (`RAGIDLE_TORRE`, ZC 4131), según el campo `tipo`:

- **`janela`**: la ventana.
  - `modo`: `desligada`, `admins` («Em teste: só administradores») o `todos`.
  - `membros`: cada uno con:
    - `personagemId`, `nome`, `classe`, `classeId`, `nivel` y `lider`;
    - `gratisDisponivel`, `ticketsNaMochila` y `ticketsUsadosNaSemana`;
    - `andarAlcancadoNaSemana`, `recorde {andar, nivel}` y `nivelMaximoPagavel`;
    - `motivos`.
  - Los datos de la entrada: `niveis` (`nivel`, `hpEAtaquePct`, `bonusExpEDropPct`, `taxaZeny`), `andaresDePartida` y `precoDoPulo`
    (`ateOAndar24`, `doAndar25EmDiante`).
  - El grupo: `motivosDoGrupo`, `corridaEmAndamento`, `andarDaCorrida`, `andaresDaVersao`, `escolhaDoLider` y `vagas`.
  - `regras`: `gratisPorSemana`, `ticketsPorSemana`, `nivelMinimo`, `grupoMaximo`, `salaVaziaFechaMin` y `serverSave {inicio, fim}`.
  - `umaClassePorGrupo` y `classesRepetidas`.
  - `trilha`: el progreso de los premios.
    - `recordeVida`;
    - `resgatados`: máscara de bits sobre los hitos 5 a 50;
    - `expNoMaximo` y `marcos`;
    - `bau`: `ganhos`, `resgatados` (máscara sobre los pisos 30, 40 y 50) e `itens`.
    - Los premios vienen por tipo: `zeny`, `ticket`, `selo`, `goma`…
- **`escolha`**: lo que falta (`faltas`).
- **`confirmacao`**: `nivel`, `andarInicial`, `pagaCom` (`gratis` o `ticket`), `zeny`, `prazoMs`, `aceitaram` y `membros`.
- **`corrida`**: la subida en curso.
  - `fase`: `andar`, `subindo`, `recomecando`, `vitoria` o `fim`.
  - El estado: `andar`, `nivelDeAmeaca`, `vivos`, `total`, `mvps` y `mvpsVivos`.
  - El tiempo: `restanteDoAndarMs` y `restanteDaTentativaMs`.
  - El estado de cada miembro: `vivo`, `caido` o `fora`.
  - `corrida-vivos` manda solo los vivos.
- **`aviso`**: `texto` y `bauDoAndar`. `torre-bau-ganho` avisa del cofre ganado.
- **`resumo`**: el final de la subida.
  - `motivo`: `vitoria`, `tempo`, `abandono` o `queda`.
  - `andarMaximo`, `duracaoMs`, `mvpsMortos`, `titulosGanhos` y `recordePessoal`.
  - `fechar` cierra la ventana.
- **`torre-resgate`**: `ok`, `entregues`, `faltaram`, `espacosQueFaltam` y `trilha`.
  - `motivo`: `mochila-cheia`, `nao-liberado`, `ja-resgatado` o `fechada`.
- **`tv-vagas`**: `livres`, `total`, `pico`, `inicioPico`, `fimPico`, `tetoForaDoPico`, `umaPorConta` y `contaSubiuNoPico`.
- **`tv-recusa`**: `motivos` (`cheia` o `conta`).

Los motivos por los que un miembro no puede entrar:

| Motivo | Qué significa |
|---|---|
| `fora-do-mapa` | No está en Alberta |
| `offline` | No está conectado |
| `nivel-baixo` | No llega al nivel 50 |
| `sem-entrada` | No tiene entrada gratis ni ticket |
| `limite-de-tickets` | Ya usó las 3 entradas de la semana |
| `sem-zeny` | Le falta zeny (con `falta`) |
| `em-outra-corrida` | Está en otra subida |
| `nao-alcancou-o-andar` | No llegó al piso de partida elegido |
| `classe-repetida` | Su clase ya está en el grupo |

Los motivos del grupo: `torre-desligada`, `sem-grupo`, `grupo-nao-tem-4`, `so-o-lider-inicia`, `janela-do-server-save`,
`corrida-em-andamento` y `confirmacao-em-andamento`.

El cliente también trae un buscador de grupo para la Torre: los mensajes `tg-*`, con lista, fila, «Entrar rápido», propuesta,
castigo y papeles tanque, healer y dps. Está **apagado**: lo enciende `globalThis.__ragidleTorreGrupos === true`, y nada lo pone.

### Qué haría falta en la app

**Hecho en la v1.222** (`Torre.kt`), salvo el panel del punto 1: lo que pasa sale en el registro. Detalle en `ESPECIFICACION.md`.

1. Leer `janela` y mostrar en el panel de cada personaje:
   - si tiene la entrada gratis;
   - los premios sin reclamar (`trilha`);
   - por qué no puede entrar (`motivos`).
2. Si la principal y sus 3 acompañantes son de 4 líneas distintas, tienen nivel 50 o más y les queda la entrada gratis, y fuera de las
   05:00–09:00:
   1. llevar a los 4 a Alberta;
   2. iniciar desde el líder con `nivel: 0` y `andarInicial: 1`;
   3. aceitar en los otros 3 con `responder` (`aceita: true`).
3. Durante la subida, dejar que suba el bot del juego. La app no tiene que viajar, vender, usar Asa ni Dormir. Solo vigila la
   `corrida` para saber quién cayó y cuánto falta.
4. Al terminar, reclamar con `torre-resgatar-todos` y con `torre-resgatar-bau` piso por piso. La mochila necesita lugar (motivo
   `mochila-cheia`). El cofre que no se reclame llega por correo, y el correo ya lo recoge la app (v1.211).
5. Nunca pagar: ni tickets (RO Cash) ni niveles de amenaza (de 50 a 250 millones de zeny por jugador).

---

## 2. Cofre da Cidade (2-dic)

- Cada cuenta dona zeny a una **meta común**. La donación mínima es de **100.000 z**.
- La ronda se logra con el zeny de la meta **y al menos 1.000 cuentas** donantes, en **72 h** desde la primera donación.
- **La meta:**
  - la primera es de **1.500 millones**;
  - sube un 25 % tras dos rondas seguidas logradas en menos de 24 h;
  - baja un 25 % tras una ronda devuelta;
  - nunca baja de 1.000 millones.
- Se logra **una ronda por día**, y el día cambia a las 19:00 (Brasilia). Con 1.000 donantes ya, solo se acepta lo que falta y el resto
  vuelve por correo.
- **El bono:** EXP de base (solo de base) durante **2 h**, para los personajes que donaron. Depende del puesto de la cuenta:

  | Puesto o total donado | Bono |
  |---|---|
  | 1º a 5º | +50 % |
  | 6º a 20º | +40 % |
  | Del 21º en adelante, 3.000.000 z o más | +35 % |
  | 1.500.000 z o más | +30 % |
  | 750.000 z o más | +25 % |
  | 400.000 z o más | +20 % |
  | 200.000 z o más | +15 % |
  | 100.000 z o más | +10 % |

  Se suma a los otros bonos de EXP con un tope total de +150 %. Si se pasa, solo se recorta la parte del Cofre.
- Si la ronda no se logra, se **devuelve todo por correo**.
- Hay ranking por cuenta (ronda y semana, top 10) y se puede donar como anónimo. Títulos:
  - «Doador do Cofre», permanente;
  - «Benfeitor da Semana», para el top 10 semanal, por 7 días y con aura. El 1º pone su nombre en la placa de Prontera.
- **Protocolo** `RAGIDLE_COFRE`. El cliente pide (CZ 4128, todo con `v: 1`):
  - `{acao: "estado"}`, `{acao: "selo"}` y `{acao: "anonimo", anonimo}`;
  - `{acao: "ranking", aba: "rodada" | "semana"}`;
  - `{acao: "doar", pedido: "cofre:<base36>.<azar>", valor, anonimo}`. El `pedido` es idempotente.
- El servidor contesta (ZC 4129) con `tipo` `selo`, `estado`, `ranking` o `placa`.
  - Fases: `indisponivel`, `desligado`, `sem-rodada`, `andamento` y `semana-cheia`.
  - `estado` trae:
    - `minha`: puesto, escalón actual, cuánto falta para el siguiente y si este personaje donó;
    - `rodada`: `meta`, `arrecadado`, `doadores` y `prazoEmMs`;
    - `ultima`: `batida` o `devolvida`;
    - `bonus`: `pct`, `ateMs` y `outrasPct`;
    - `regras` y el `resultado` de la donación.
- **La app:** nada. Angel no quiere donar zeny («Haz todos los arreglos excepto el de donar zeny»). El zeny devuelto llega por correo,
  y la app ya lo recoge.

## 3. Família y Armazém da Família (2-dic)

- **La familia:**
  - Junta hasta **4 cuentas**. Quien invita es el **Chefe** y la invitación dura 24 h.
  - Quien entra tiene acceso al armazém **60 min después**.
  - **Salir** cuesta 100 RO Cash y 7 días de espera. **Sacar** a un miembro le cuesta 100 RO Cash al Chefe.
- **El armazém:**
  - Tiene **600 casillas** y pilas de hasta **30.000**.
  - **Solo el VIP guarda** (se mira al guardar). Cualquier miembro saca, y lo sacado llega por correo.
  - Se abre en la Kafra de una ciudad («Usar o Armazém») o con `@fstorage` (el VIP, en cualquier lado).
  - Para abrirlo, el bot tiene que estar apagado y no puede haber tienda abierta, viaje en curso ni otro armazém abierto.
  - El equipo refinado, con cartas o con runas entra entero (1 casilla).
  - No entra: lo atado, lo trabado, lo puesto, los tickets de las praças, los tickets VIP ni lo del RO Shop con límite diario o
    mensual.
- **Protocolo** `RAGIDLE_FAMILIA`. El cliente pide (CZ 4120, con `v: 1`):
  - `estado` e `historico`;
  - `convidar` (`alvo`: el nombre del personaje);
  - `responder` (`conviteId`, `aceitar`) y `cancelar` (`conviteId`);
  - `sair` y `remover` (`contaId`).

  El servidor (ZC 4121) manda:
  - el retrato de la familia, el `resultado` de cada acción y el historial;
  - el anuncio (`disponivel`, `ligada`);
  - mientras el armazém está abierto, `{tipo: "armazem", evento: "aberto" | "dica" | "recusa"}`, con `podeGuardar`, `vip` y
    `bloqueados` (por qué cada casilla de la mochila no entra).

  Lo que se guarda y se saca usa los paquetes del armazém de siempre. Desde la ventana también se pueden **regalar** cosas del RO Shop a
  otro miembro con RO Cash.
- **La app:** nada. Sirve para pasar cosas entre las cuentas de Angel (incluso el Ticket da Torre), pero guardar pide VIP y unirse o
  salir cuesta RO Cash. **Decisión de Angel**, si alguna vez hace falta.

## 4. Álbum de Cartas (2-dic)

- Colección de la cuenta. Registrar una carta **la consume**, cada carta se registra una vez por cuenta y el bono es permanente. Los
  bonos se suman sin tope. Ejemplos:
  - Poring: Esquiva +1;
  - Fabre: HP +10;
  - Hidra: +1 % contra Humanoide;
  - Esq. Soldado: Crítico +1;
  - Esq. Operário: +2 % contra Medio.
- «Registrar todas» manda hasta 30 por pedido. Las cartas de MVP y de mini jefe vienen desmarcadas y piden otra confirmación.
- No se registra:
  - con el armazém, la tienda o un intercambio abiertos;
  - una carta que está en el armazém, trabada, atada o encajada.
- Hito: con 50 cartas, el título «Colecionador de Cartas». Los de 100, 150, 200 y 300 dicen «em breve».
- **La app:** ya lo usa (`RAGIDLE_ALBUM`). Registra desde la mochila y cuenta el álbum en los cálculos (v1.190). No vende las cartas que
  le faltan.

## 5. El homúnculo: Ressonância, Despensa, Ração Alquímica e intimidad (7 y 9-dic)

### Ressonância (7-dic)

Vale para el Alquimista y el Creador con el homúnculo **llamado y vivo**. Con intimidad **Cordial** (751 o más) el efecto es la mitad.
Con **Leal** (911 o más) es entero.

| Homúnculo | Cordial | Leal |
|---|---|---|
| Lif | Las pociones que tiras curan +5 % | +10 % |
| Amistr | Recibe el 5 % del daño de monstruos que te llega (solo con tu HP sobre el 50 %; nunca te deja bajo la mitad) | 10 % |
| Filir | +1,25 % de chance de drop (cartas incluidas) | +2,5 % |
| Vanilmirth | La Bênção Caótica nunca cura al enemigo | Además puede curar a alguien del grupo a 14 celdas o menos |

- **Lif, «Mãos Destiladas»** (desde Cordial): la Cura pelas Mãos cura a un miembro del grupo a 9 celdas o menos, con la mejor poción
  compacta que haya en la mochila:
  - la Branca Compacta (×6,64);
  - si no hay, la Amarela Compacta (×3,73);
  - si tampoco, la Vermelha Compacta.

  La poción siempre se gasta. El bot elige al más herido bajo el umbral de cura del homúnculo.
- En el cliente, el tipo de homúnculo es `(classId − 6001) % 4`: Lif, Amistr, Filir y Vanilmirth (ids 6001 a 6016). Vale con el
  dueño de clase 18 (Alquimista) o 4019 (Creador).

### Intimidad y comida (página del Bot, 9-dic)

- **La comida:**
  - Con el bot encendido, el homúnculo come lo suyo de la mochila: Ração para Bichinho la Lif, Zargônio el Amistr, Garleta el Filir y
    Scell el Vanilmirth.
  - La primera vez, el bot enciende la **alimentación automática** de la ventana del homúnculo. Desde ahí come solo en cualquier
    lado, también en la ciudad y con el bot apagado.
  - Sin comida y con mucha hambre, el bot lo manda a **descansar** para no perderlo. Al haber comida lo llama de vuelta.
- **La intimidad sube más rápido que en el juego original:**
  - Cada comida da **17 veces** la intimidad del original, y el hambre la baja **30 veces más despacio**.
  - La alimentación automática come con hambre 25: en unas **8 h** con el homúnculo afuera pasa de 100 a 911 (Leal).
  - **Durmiendo también come.** Al despertar recibe las comidas de las horas dormidas: primero de la Despensa, después de la mochila,
    sin tocar lo guardado para una misión. Solo vale en el Dormir; desconectado, no come.
  - **Evolucionar no borra la intimidad.** Con la Pedra do Sábio (12040) sigue donde estaba, y el que ya es Leal gana la 4ª habilidad
    al momento.
- **Afinidad:** Cordial (751 a 910) da +5 % y Leal (911 o más) +10 % al HP máximo, ATK, MATK y DEF del homúnculo.
- **Gastar el lazo:** el S.B.R.44 del Filir y la Bioexplosão del Vanilmirth llevan la intimidad al mínimo. En la pestaña
  «Homúnculo» del bot se elige cuándo:
  - **Nunca** (lo de fábrica);
  - **solo contra MVP y jefe**;
  - **solo con la intimidad sobre** un número.

### Ração Alquímica (9-dic, ítem 9002101)

- Sirve a los 4 homúnculos. El Alquimista o el Creador la hace con Preparar Poção: Ração para Bichinho, Garleta, Scell, Zargônio y una
  Vasilha de Mistura. El NPC paga 844 z.
- Cuenta como una comida y da al homúnculo **+10 % de daño** (ATK y MATK) por **30 min**. Comer otra reinicia el tiempo, no suma.
- La alimentación automática no la gasta, salvo con la casilla **«Ração»** de la ventana marcada. Así come la Ração cuando se acaba
  el bono y la comida de siempre mientras dura, y saca primero la Ração de la Despensa.

### Despensa (9-dic, `RAGIDLE_DESPENSA` 4156/4157)

- **Qué es:** una reserva en la ventana del homúnculo, solo para sus comidas (Ração para Bichinho, Zargônio, Garleta, Scell y Ração
  Alquímica).
  - **Sin peso**, hasta **1.000 unidades** en total.
  - Es del personaje: queda aunque el homúnculo se vaya.
  - **No cuenta para las misiones.**
- **Cómo se usa:**
  - La alimentación automática come **primero de la Despensa**.
  - El botón «Alimentar» come de la mochila y, si no hay, de la Despensa.
  - Si se pide guardar más de lo que cabe, va lo que entra.
- **El panel del lazo** muestra la intimidad (por ejemplo, 456/1000) y su franja, las horas de juego hasta Leal, para cuántas horas
  alcanza la comida y lo que falta para evolucionar (Leal y la Pedra do Sábio en la mochila).
- **Protocolo.** El cliente pide `{v: 1, acao: "abrir" | "fechar"}`, `{acao: "comer", itemId}` y
  `{acao: "depositar" | "retirar", itemId, quantidade}`. El servidor contesta con:
  - el homúnculo: `tem`, `intimidade` (0 a 1000), `faixa` y `horasAteLeal` (null si ya es Leal);
  - la evolución: `evoluido`, `leal` y `pedra`;
  - la comida: `comida` y `horasDeComida`;
  - la reserva: `naMochila`, `despensa` ([[itemId, cantidad]]), `total`, `teto` y `aceitas`;
  - el `resultado` de la acción.

  Las franjas son Odeia muito, Odeia, Estranho, Tímido, Neutro, Cordial y Leal.

### La app y el homúnculo

La app no alimenta al homúnculo: lo alimenta el servidor. Guarda su comida para no venderla: los ids 537, 910, 911 y 912 para la
línea del Alquimista (`Registro.kt`). La Ração Alquímica (9002101) tampoco se vende, porque los ids desde 9.000.000 nunca se venden.

**Desde la v1.221 usa la Despensa** (`Despensa.kt`), solo si el juego la anuncia en el estado de las habilidades
(`despensaDoHomunculo: 1`). Cada 30 min cazando:
- saca lo que piden las misiones aceptadas y está guardado;
- guarda la comida de su homúnculo que sobra en la mochila, dejando 10 y lo que piden las misiones;
- avisa si la comida alcanza para menos de 2 h.

No toca las otras comidas ni la Ração Alquímica, y no compra comida.

## 6. Culinária (3-dic)

La app ya come y cocina (v1.209): las 60 recetas, los kits, la tabla de chance y la práctica. La quest que la abre (Charles Orleans,
Madeleine Chu y Chulsoo) sigue siendo a mano: es la decisión 7 del PLAN.

---

## 7. Guías nuevas y actualizadas

### Conjuração e DEX (guía nueva, 3-dic)

**La fórmula del juego:** lanzamiento = base × (150 − DEX final) / 150 × 0,6 × las reducciones de los objetos.

- Va después el factor de clase: Sacerdote ×0,7, Sumo Sacerdote ×0,8 y Sabio ×0,9 (el Sabio también ×0,9 en la espera).
- La INT no lo reduce.
- El daño recibido **no interrumpe** el lanzamiento de un jugador.
- La espera después del lanzamiento (Nevasca, 5 s) no baja con DEX.

La tabla de la guía, para las Lanzas de nivel 10: 0,90 s con DEX 60, 0,51 s con DEX 99, 0,20 s con DEX 130 y 0 con DEX 150.

#### La DEX que anula el lanzamiento: 150, no 130

**Hecho en la v1.217** (el motor de la app revisado contra el del juego): `DEX_SIN_LANZAMIENTO = 150.0`. Lo que sigue es cómo estaba
antes.

**El motor 271** (`mS`) hace lo mismo que la guía:

- `I = s − DEX`, `lanzamiento × I / s`, con `s = 150` para jugadores y para monstruos;
- luego `trunc(× 0,6)`;
- luego la tabla de clase `{Sage: {conjuracao: 90, atraso: 90}, Priest: {conjuracao: 70}, High_Priest: {conjuracao: 80}}`.

**La app** (`Combate.kt:130`, `DEX_SIN_LANZAMIENTO = 130.0`, y `Habilidades.kt:287`) usa base × (1 − DEX/130) × 0,6 × factor de clase.
Los factores de clase coinciden. Solo cambia el 130.

| DEX | Factor del juego | Factor de la app | La app lo cree más corto en |
|---|---|---|---|
| 50 | 0,667 | 0,615 | 8 % |
| 74 | 0,507 | 0,431 | 15 % |
| 90 | 0,400 | 0,308 | 23 % |
| 99 | 0,340 | 0,238 | 30 % |
| 120 | 0,200 | 0,077 | 62 % |
| 130 | 0,133 | 0 | instantáneo en la app |

Con las Lanzas 10 de la guía, la app da 0,81 s con DEX 60, 0,36 s con DEX 99 y 0 con DEX 130.

- **Por qué está así.** En noviembre la app coincidía «al centésimo» con el motor de entonces (contenido 236–246). `MotorRealTest`
  espera 0,65 s para el Bruxo de DEX 74 con Lanzas de Fuego 10, y el motor de ahora da 0,76 s. El juego lo cambió entre medio, y es
  probable que haya sido con la guía nueva del 3-dic.
- **Qué afecta.** La app sobreestima el daño por segundo de los que lanzan: Bruxo, Sabio, Sacerdote y Super Aprendiz de magia. Cuanto
  más DEX, más se aparta. Se nota en el ritmo de cada habilidad (`EstrategiaDeHabilidades.ritmo`), en qué habilidad prefiere, en el
  mapa que recomienda y en la comparación de builds.
- **Arreglo:** `DEX_SIN_LANZAMIENTO = 150.0` y poner al día los números de las pruebas que dependen de él. En `MotorRealTest` el
  lanzamiento pasa de 0,65 a 0,76 s y su ciclo de 3,45 a unos 3,56 s; en el nivel 1, de 0,18 a 0,21 s.

### Poções (2-dic)

- **Las Compactas** recuperan lo mismo que la poción normal y pesan mucho menos. Las vende «Poções e Utilidades», en la plaza de
  Prontera (156, 195):

  | Poción | Precio | Peso | Peso de la normal |
  |---|---|---|---|
  | Vermelha Compacta (545) | 150 z | 1 | 5 |
  | Amarela Compacta (546) | 600 z | 2 | 8 |
  | Branca Compacta (547) | 1.650 z | 2 | 10 |

  - La app ya conoce sus curas (`Pociones.CURA`) y la tienda que las vende.
  - Para comprar elige la más barata por HP (`CompraDePociones.hp`), así que nunca toma una Compacta.
  - Mejora posible: preferirla cuando el peso aprieta. (El juego deja de regenerar al 70 % del peso, no al 50 %: FAQ y glosario.)
  - **Hecho en la v1.220:** solo cuando con las normales que caben volvería a la tienda en menos de 20 min de caza, hasta 30 min, y sin
    tocar la reserva del equipo y del refino. Cuestan de 6 a 10 veces más por HP: usarlas siempre no compensa el viaje que ahorran.
- **Pociones de velocidad de ataque**, de la más débil a la más fuerte:
  - Concentração;
  - Despertar (pide nivel 40);
  - Fúria Selvagem (pide nivel 85).

  Solo vale **la más fuerte**. Beber una más débil con una más fuerte activa se **rechaza y no gasta la botella**. La Bala de Guaraná y
  la Garrafa de Veneno no entran en esa regla.

### MVPs (11-dic)

- **Reaparición y aura:**
  - El MVP reaparece entre **73 y 180 min** después. Se anuncia su muerte, no su vuelta.
  - **El aura** corta a la mitad el daño cuando le pega uno solo. Un segundo atacante la rompe, y vuelve 10 s después de quedar uno
    solo. El homúnculo y el mercenario cuentan como su dueño.
  - El MVP está pensado para un grupo de 4.
- **Nuevo: «Exposto».** Cuando la Remoção Total del Desordeiro (Stalker) le pega a un MVP, a un jefe o a un monstruo de la Torre, todo
  el daño de los jugadores contra él sube **+10 % durante 6 s**.
  - No se acumula ni se renueva.
  - El mismo Desordeiro puede exponerlo otra vez 30 s después de que termine.
  - El bot del juego ya lo respeta (ver «Bot»).
- **El ranking de daño:**
  - el 1º lleva el botín y el premio del MVP;
  - el 2º y el 3º, los equipos con 10 % de chance y lo demás a la mitad;
  - del 4º al 10º, lo demás a la mitad.

  La carta del MVP, «Lendária», es solo para el 1º. Los bonos de drop valen (el Evento de Drop no, en la carta del MVP). La EXP del MVP va
  al que más daño hizo y sigue vivo. El botín va a la mochila o al correo.

### Praça de MVP (6-dic) y Sala de MVP

- **La Praça de MVP:**
  - Es una Morroc solo tuya con 5 MVPs fijos: Ifrit (99, Fuego 4), Valkyrie Randgris (99, Sagrado 4), Vesper (97, Sagrado 2),
    Detardeurus (90, Sombrío 3) y Tao Gunka (70, Neutro 3).
  - Cada uno en una esquina, marcados con una cruz roja en el minimapa.
  - Vuelven en **1 min**, sin aura y con su vida original. El drop es el de siempre, cartas incluidas.
  - Pide nivel 70. El NPC está en Prontera (150, 179) y en sus copias.
  - Morir ahí no quita EXP, pero se pierden los buffs. El tiempo corre solo adentro y vivo, y se renueva a medianoche.
  - Sin VIP, solo con ticket (1,50 RO Cash, 1 por día, 30 min).
- **La Moneda de MVP** cae 1 en 20.000 abates y abre la **Sala de MVP**: 30 min, calibrada para nivel 70 solo, unos 25 a 28 min.
- La app lee de la praça los minutos, los tickets y el motivo (`Plazas.kt`) y no gasta tickets.

### Caça automática (9-dic)

- **La caza:**
  - Pegan a la vez **3 monstruos como máximo**.
  - El bot no elige monstruos que no puede herir, salvo con «Atacar mesmo sem causar dano». La Brisa Leve, en automático, cambia el
    elemento por monstruo.
  - **Elite:** 1 en 100, con el triple de HP, EXP y drop.
  - Los mapas se abren por nivel (hasta 97), y el mapa muestra la EXP media por abate.
  - Sello de peligro: Seguro (7 golpes o más), Cuidado (4 a 6) y Arriscado (1 a 3).
- **La Asa de Mosca:** 4 s de espera sin VIP. La automática es solo para VIP.
- **Fuera del juego:**
  - En segundo plano, o sin conexión, sigue cazando **1 h** y después pasa a Dormir: 70 % de la EXP por hora, solo EXP, por 4 h (8 h
    con VIP).
  - 30 min quieto con el bot apagado en un mapa de caza lo manda a la ciudad.
- **Morir** quita el 1 % de la EXP del nivel siguiente (al Aprendiz, nada).

### Grupo (6-dic)

- **La EXP del grupo:**
  - Se reparte en partes iguales entre los del **mismo mapa y canal**.
  - Bono: +26, 40, 50, 60, 70, 76, 84, 90 y 100 % para grupos de 2 a 10. La app usa esa misma tabla (`Ruta.kt`, `CazaEnGrupo`) y prefiere
    lo que manda el servidor.
  - Regla de los 15 niveles.
  - +25 % por cada atacante extra que hizo el 5 % del daño o más.
- **El líder** puede llamar a los miembros aunque el canal esté lleno.
- **El Medidor:**
  - Mide el daño sin el exceso, el daño por segundo y la cura por habilidad (el Arremessar Poção incluido), solo en el mapa propio.
  - La sesión termina tras 5 min sin combate.
  - Tiene las pestañas «Última» y «Penúltima».
  - La app ya lo lee (v1.208).

### VIP y RO Shop (5-dic)

- **El VIP** cuesta 9 RO Cash por 30 días o 45 votos por 7 días.
- **Lo que da:**
  - +30 % de EXP, +20 % de drop de objetos y +10 % de drop de cartas;
  - la Asa de Mosca sin espera y automática en el bot;
  - el Dormir de 8 h;
  - las praças de EXP y Zeny de 60 min (30 sin VIP) y la de MVP de 60 min por día (sin VIP, solo con ticket);
  - el reset a mitad de precio;
  - el 3er espacio de build;
  - abrir tienda y dar en los intercambios.
- **Tickets de las praças:** EXP a 1 RO Cash (2 por día) y MVP a 1,50 (1 por día), +30 min que no vencen.
- **Asa de Mosca Infinita:** la del líder lleva al grupo del mismo mapa (ver «Asa de Mosca»).
- Los boosts del RO Shop solo corren fuera de la ciudad y conectado.

### Equipamentos (4-dic)

- **Conjuntos del Éden:**
  - I (12–25) trae sombrero, capa, botas y uniforme;
  - II (26–39), arma, botas y uniforme;
  - III (40+), arma según la clase, botas y uniforme;
  - IV (60+), arma, sombrero, capa, botas y armadura.

  Los I a III llegan **+5** y el IV **+0** (quien ya lo tenía +5 lo conserva). Ninguno trae runas.
- Hay armaduras de los kits de clase.
- Las runas: de 1 a 4 en el equipo que cae y en el de las cajas. El resorteo cuesta 2.000.000 z o 5 RO Cash, y conservar las de antes,
  250.000 más.

### Cartas (4-dic)

- **La chance de base:** la carta de un monstruo común cae al **0,005 %** (1 en 20.000), también en las guaridas de jefes.
- **Los bonos:**
  - VIP +10 %;
  - Bênção da Fortuna o Goma de Mascar +100 %;
  - Cartão de Drop +10 %;
  - Twitch +15 %.

  Todos juntos suman +135 % (1 en 8.511). El Evento de Drop va por encima (+100 %: 1 en 4.255). El Elite triplica (1 en 6.667).
- Los % del mismo tipo se suman y los de tipos distintos se multiplican.
- **Remover Cartas** (Prontera 162, 179, y Payon, Geffen, Morroc y Alberta): saca todas las cartas de un equipo puesto por 100.000 z.
  Falla el 50 % y solo se pierde el zeny.

### Como funciona o dano (4-dic)

**El golpe físico**, en sus **14 etapas**, en este orden:

1. Sorteo de la arma, entre la DEX y el ATK; con arco entra aquí la flecha. Se multiplica por el tamaño.
2. ATK de status. El refino sobre el nivel seguro suma aquí un extra al azar, y aquí multiplican los objetos de «daño crítico +X %».
3. % de la habilidad. Fuerza Violenta, Força Violentíssima y Frenesi suman puntos al %.
4. Suma fija de la habilidad (el Punho Supremo de Asura, por ejemplo).
5. Bonos de objeto a la habilidad. Si son de la misma habilidad, se suman.
6. Buffs de ATK en %, que se suman. La maldición quita el 25 %.
7. El lazo del Espiritualista: duplica solo las Lâminas Destruidoras y el Escudo Bumerangue.
8. La defensa: DEF en % y después VIT fija. El crítico se salta esta etapa.
9. El refino.
10. Las maestrías.
11. La Lâmina de Aura.
12. El elemento, junto con los campos del Sabio.
13. Las estrellas de la arma forjada, las esferas del Monje y el veneno.
14. Las cartas y los bonos contra el tipo de monstruo: el último multiplicador.

**Las habilidades de varios golpes** hacen la cuenta una vez y la reparten en los números de la pantalla.

**La magia** va así: sorteo del MATK, reparto en algunas de área, % de la magia, suma fija, bono de objeto, MDEF (en % y después INT +
VIT/2), elemento y bono por raza.

- Siempre acierta y no la cambia el tamaño.
- No lleva refino, maestría, crítico, buffs de ATK en % ni el lazo.

**Después de la cuenta:**

- el aura del MVP;
- el bono de daño de Twitch, en el mismo punto.

**Las trampas del Cazador:**

| Trampa | Daño | Elemento |
|---|---|---|
| Armadilha Atordoante | nivel × (DEX + 75) × (100 + INT) / 100 | Tierra |
| Instalar Mina | nivel × (DEX/2 + 50) × (100 + INT) / 100 | Viento |
| Armadilha Explosiva | nivel × (DEX/2 + 75) × (100 + INT) / 100 | Fuego |

Ignoran la defensa y la esquiva y respetan el elemento.

**Tablas de la guía:**

- Tamaño por tipo de arma.
- Elemento: 10 × 10 para el nivel 1 del defensor.
- Refino:
  - chance del +5 al +10: 48, 32, 32, 16, 16 y 8 %;
  - si falla, baja 1 nivel con estas chances: 35, 46, 57, 68, 79 y 90 %;
  - material y precio por tipo de pieza.
- HIT = nivel × 1,35 + DEX, y acierto = 80 % + HIT − FLEE (entre 5 y 100 %).
- Crítico = 1 % + 1 % por cada 3 de LUK, menos 1 % por cada 5 de LUK del monstruo. La katar lo duplica.
- El tope de ASPD del golpe básico es 195.

---

## 8. Sistemas actualizados

### Missões (10-dic)

- **Las pestañas:** Agora, História, Eden y Especial. **Vagas:** 1 de Historia, 3 contratos del Quadro y 1 curso del Éden. Clase,
  habilidades, Jornada, Taekwon, eventos y armas no ocupan vaga.
- **Cómo se cuenta:**
  - Solo cuenta lo cazado **después de aceptar**, y nada pausa la misión.
  - En grupo cuenta el abate de un compañero **en el mismo mapa**.
  - Los objetos se cuentan en la mochila.
- **La Historia:**
  - El **Prólogo** va del nivel 1 al 10, con 6 misiones del Aprendiz.
  - Las **Crónicas de Midgard** tienen 6 capítulos de 8 pasos. Abren en los niveles 11, 26, 41, 56, 71 y 86.
  - La **elección** del final no se deshace.
  - Las **páginas rasgadas** son una mini-misión por especie, solo en «Aventura completa».
- **El Quadro do Éden** va del nivel 11 al 99. Cada franja vuelve a su tiempo:
  - 11–25, uno a la vez, vuelve a las 04:00;
  - 26–40, 41–55 (uno a la vez), 56–70 y 71–85, al momento;
  - 86–90 y 91–99, en 3 h.

  «Upar com o Quadro» acepta solo el siguiente contrato **nunca hecho** cuyo monstruo esté en el mapa del bot.
- **Habilidades de quest (Especial):**
  - **Sabedoria Extrema** (Professor). La enseña la Arquivista Selene, en la Biblioteca de Juno. La quest «O Códice da Ressonância»
    pide 40 Ridewords y 15 Páginas Deterioradas de la Torre del Reloj. La espera después de Lanzas de Fuego, Lanzas de Hielo y
    Relámpago queda en **1,6 s como máximo**.
  - **Instinto do Aprendiz** (Super Aprendiz). Lo enseña el Querubim Lumi, en la sala del Tzerero de Al De Baran. La quest «O Sussurro
    do Anjo» pide 35 Alarmes y 15 Ponteiros del 3er piso de la Torre del Reloj.
    - Cada golpe básico tiene **15 % de chance** de soltar gratis una habilidad aprendida: sin SP, sin zeny y sin atrasar el golpe
      siguiente.
    - Se elige en el bot (pestaña Ataque) entre Golpe Fulminante, Mammonita, las tres Lanzas, Espíritos Anciões, Ataque Espiritual,
      Rajada Congelante y Envenenar.
    - En automático usa la mejor entre Golpe Fulminante y Mammonita.
  - En el cliente son `RAG_SABEDORIA_EXTREMA` y `RAG_INSTINTO_DO_APRENDIZ`. No gastan puntos. También está `RAG_TEMPERA`, la «Têmpera»,
    que sube con Aço Temperado (9002100) con el Mestre Brokk. La wiki todavía no la explica.
- **La app** hace estas misiones como las demás del tipo «Habilidades» (v1.214). No elige la habilidad del Instinto en la config del
  bot: queda en automático, que es lo de fábrica.
- **Al cambiar de clase**, la misión que ya no sirve se abandona sola y su progreso queda guardado.
- **«Só itens»** esconde la Historia. Las misiones del Aprendiz no avanzan y se pierde su equipo.

### Bot (9-dic)

- **Contra MVP** (Sabio y Professor). Todo viene apagado y nada sube el daño propio:
  - **Prisão de Teia**: no la gasta con su propio fuego.
  - **Bruma Ofuscante**: la planta a sus pies contra el MVP que ataca de lejos.
  - **Desconcentrar**: solo si su lanzamiento termina antes que el del MVP.
  - **Desencantar**: también le quita la Lex Aeterna del grupo.
  - **Mudança Elemental**: solo el Professor.
- **La Remoção Total** del Desordeiro contra MVP, jefe o monstruo de la Torre solo sale cuando el blanco puede quedar Exposto por él.
- **Los golpes de fábrica** de cada clase y arma, si no se arma la lista. Los de área salen con 2 o más monstruos peleando. Con la vida
  en el 70 % o más, también cuentan los que están juntos al blanco.
- **Los buffs** que mantiene el bot duran como mínimo **4 min en el nivel máximo**, y la parte proporcional en los otros: 48 s en el
  nivel 1 de 5 y 144 s en el 3 de 5.
- **El Desordeiro** puede poner el **Espreitar** y el **Preservar** en apoyo (opciones en «Habilidades com custo»).
- **«Proteger a Fé do Anjo»** (Super Aprendiz, encendido de fábrica): ver «Hipnotizador».
  - Mientras la Fé valga, el bot bebe poción con el 60 % de HP o menos y no tira de monstruos nuevos bajo el 60 % si tiene pociones.
  - En la config es `guardaDaFe`: sin la clave está encendido. La app copia la config del servidor entera, así que no lo apaga.
- **La recogida** viene encendida, con radio de 20 celdas. Tiene una lista de objetos ignorados.
- **El homúnculo:** ver la sección 5.
- **Los perfiles** guardan configs enteras. Lo que se hace a mano manda: la habilidad tocada sale primero y el bot vuelve solo.

### Hipnotizador (reset, 10-dic)

- **Precios** (el VIP paga la mitad):

  | Reset | Precio |
  |---|---|
  | Solo atributos | 1.000.000 z |
  | Solo habilidades | 1.000.000 z |
  | Los dos juntos | 750.000 z |
  | **Registro de muertes** (solo Super Aprendiz) | 1.000.000 z |

  Está en Prontera (166, 196) y junto a las Kafras de las otras ciudades.
- **Fé do Anjo (nuevo):** el Super Aprendiz con nivel de clase 70 o más gana **+1 a todos los atributos por punto**, de 0 a 10.
  - Cada muerte quita 2 puntos.
  - Cada **hora de caza sin morir** devuelve 1. En la ciudad la cuenta se pausa.
  - El Hipnotizador borra las muertes y la llena. El Espírito do Superaprendiz de un Espiritualista también, con 10 % por lanzamiento.
- **Lo que vuelve:** las habilidades ganadas gratis, por misión, se quedan. La tienda de votos y el RO Shop venden tickets de reset.
- **La app** no resetea. En `CambioDeClase.kt`, «resetar» está entre las palabras de peligro.

### Asa de Mosca (5-dic)

- Lleva a un punto al azar del mismo mapa. Solo se compra, en las dos tiendas «Poções e Utilidades» de Prontera.
- **Asa automática (VIP):**
  - sin monstruos durante 3 a 20 s (de fábrica, 10);
  - rodeado por 2 a 10 monstruos;
  - con vida baja (del 5 al 80 %);
  - al ver un MVP (apagado de fábrica);
  - con una reserva que el bot nunca gasta.
- **Asa de Mosca Infinita** (alquiler de 7, 14 o 30 días):
  - No se gasta.
  - La del **líder lleva a los vivos del mismo mapa y canal**, estén donde estén, y caen a 3 celdas o menos de él. No lleva al que
    está en otro mapa, muerto, con tienda abierta o **peleando con un MVP**.
  - Si alguien que iría está peleando, la automática por falta de monstruos **espera hasta 30 s**, con avisos en el chat. Las de fuga
    salen al momento.

### Runas (4-dic)

- **El Selo de Runa** protege una runa del resorteo (1 por runa; al menos una queda sin sello). Hay que tener los 250.000 z de
  conservar las antiguas. El sello solo se gasta si uno se queda con las nuevas.
- **Alquimista y Creador:** la arma de su clase saca runas físicas **y** de magia cuando cae de su abate, de su premio de MVP, de su
  robo o de su caja, o cuando la resortea. El ATK mágico por línea pasa de un 2 % a un 9 % de chance.
- Las cajas Velha Caixa Azul, Velha Caixa Roxa y Caixa de Presente también dan equipo con runas.
- **La app** cuenta las runas y no resortea (pedido de Angel, PLAN fase 2.1). La Torre da Selos de Runa: solo servirían si algún día
  se resortea.

### Mercado y troca (2-dic)

- **El Mercado Central** reemplazó al Leilão y es **solo VIP**.
  - Cobra el **5 %** al que vende.
  - Hasta **50 anuncios activos** y **100 por día** por cuenta.
  - Un anuncio se puede cancelar recién a los **5 min**, y el mismo objeto se vuelve a anunciar **1 h** después.
- Intercambiar y comprar en tiendas de jugadores pide VIP: el VIP da y el que no tiene VIP solo recibe.
- **La app** solo le vende al NPC.

---

## 9. Builds nuevas (28 → 33)

La wiki tiene 33 builds oficiales y 99 montajes (antes 28 y 84). `buildsOficiales` de `juego.json` guardó 27. Faltan estas 7:

| Build | Nombre | Rol | Final (STR/AGI/VIT/INT/DEX/LUK) |
|---|---|---|---|
| `Wizard/conjuracao` | Bruxo de Conjuração Rápida | Área con lanzamiento corto. Más DEX para que la Nevasca y el Trovão de Júpiter salgan antes, a cambio de vida | 1/1/36/99/90/1 |
| `Sniper/arco` | Atirador de Elite de Arco | Ráfaga de Flechas con el arco Assalto do Falcão y el halcón (la mediana de 109 jugadores de nivel 90–99) | 1/89/38/1/99/1 |
| `Assassin_Cross/duas-adagas` | Algoz de Duas Adagas | Una adaga en cada mano, sin crítico, con Encantar com Veneno Mortal. Empieza al renacer | 83/90/33/1/56/1 |
| `Rogue/ataque-duplo` | Arruaceiro de Adaga (Ataque Duplo) | Ataque normal con Ataque Duplo, sin SP; el Mãos Leves roba solo. «Fácil» y recomendada | 80/90/30/1/54/1 |
| `Supernovice/magia` | Super Aprendiz de Magia (Lanças) | Lanzas de Hielo y de Fuego con el Cajado del Hipnotizador y la Bênção. «Más de 11 veces» el daño de la de adaga | 1/1/36/99/90/1 |
| `Gunslinger/granadeiro` | Justiceiro Granadeiro (Mina) | Granadas en el suelo. Menos daño a un solo monstruo y caro | 1/85/45/1/99/1 |
| `Ninja/arremesso` | Ninja de Arremesso (Kunai) | Kunai de lejos (3 golpes) que cambia de elemento según el monstruo | 99/74/33/3/45/1 |

- **Una de la app ya no está:** `Rogue/adaga-critico`. La app le asocia `arruaceiro-farm` y `arruaceiro-arco` (`BuildsOficiales.kt`).
  Ahora el Arruaceiro tiene `Rogue/apunhalar` y `Rogue/ataque-duplo`.
- **Para ponerlas al día:**
  1. Corregir la herramienta:
     - que no toque el bono de los objetos que la wiki no lista;
     - que traduzca «Início» y «mesmas».

     Si no, borra el bono de 24 piezas del Éden y del Valhalla. Ver
     [la sección 12](#antes-de-poner-al-día-las-builds-la-herramienta-borraría-24-bonos).
  2. Correr `python3 herramientas/equipo-de-builds.py <carpeta con builds.json e itens.json>`. Hay que descomprimir los `.gz` de
     `/tmp/cliente/wiki`.
  3. Ajustar `ASOCIACION` y `PREFIJOS`:
     - `arruaceiro-*` → `Rogue/ataque-duplo`;
     - `superaprendiz-mago` → `Supernovice/magia` (hoy cae en la de adaga por el prefijo `superaprendiz`);
     - `ninja-arremesso` → `Ninja/arremesso` (hoy cae en la mágica por el prefijo `ninja-`).
  4. Revisar las pruebas que fijan equipo de esas builds.
- El Bruxo de Conjuração Rápida y el Super Aprendiz de Magia terminan con DEX 90. Con el arreglo de la DEX 150, la app va a calcular
  bien lo que les rinde esa DEX.

**Hecho en la v1.219:** la herramienta corregida, las 33 builds en `juego.json` y las tres asociaciones. Detalle en
`ESPECIFICACION.md`, sección v1.219.

## 10. El motor (265 → 271)

La app está al día: v1.206 con el motor 265, v1.210 con el 267 y v1.213 con el 271. Del 267 al 271 cambiaron 12 habilidades de los
arqueros, el Paladín y el Lord Knight: Ráfaga de Flechas, Lluvia de Flechas, Flecha Melódica, Tirachinas, Tiro Necesario, Volcán de
Flechas, Choque Rápido, Perforar, Perforar en Espiral y otras. La tabla está en ESPECIFICACION, «El motor del juego de ahora
(contenido 271)».

## 11. Lo demás que cambió en el cliente

- **Moderación de los canales del chat** (4-dic): acciones `canais-do-chat`, `canal-do-chat`, `moderar`, `desmoderar` y `motivos`, y
  tipos `banimento`, `info`, `motivos`, `nome` y `voltar`. Son para moderadores y no tocan a la app.
- **Objetos de la wiki:** de 1.738 a 1.819. Todos están en `juego.json`. Los nuevos que importan:
  - Ração Alquímica (9002101);
  - Aço Temperado (9002100);
  - Ticket da Torre (9003013);
  - Selo de Runa (9000159);
  - Goma de Mascar (9000123).
- **FAQ y glosario:** sin entradas nuevas de estos sistemas. El glosario suma «Conjuração»: el daño recibido no la interrumpe.

## 12. Segunda lectura (13-dic)

Se volvió a buscar si había algo más nuevo, se leyó lo que faltaba y se comparó la app con la wiki de ahora.

### Lo que no trae nada nuevo

- **El juego no publicó nada después de la copia.** `herramientas/cliente-del-juego.py` dice «Sin cambios»: cliente
  2.0.0-20261212125550 y wiki a7174a5621.
- **Notas de parche de la wiki:** son 6, todas de septiembre. La última es «Fix 0.1.1», del 24-sep. Las del servidor, que son las
  que ve el jugador, son 25 y llegan al 11-dic ([sección 13](#13-las-notas-de-parche-del-servidor-21-nov-al-11-dic)).
- **Las acciones del 1-dic** `aberta`, `cedo`, `fechada` y `sem-rastro` son estados del cliente para la pestaña de la live (Twitch
  o YouTube). No tocan a la app.
- **Los datos de la app están al día.** Las tres herramientas del motor, corridas con la copia de hoy, no cambian nada de
  `juego.json`: `wiki-oficial.py`, `datos-del-motor.py` y `pesos-del-motor.py`. Son 456 monstruos, 2.103 objetos, 232 mapas, 23
  tiendas, 60 recetas y el motor 271.

### Novidades: tres valores que cambiaron después

Hay 8 novidades, del 11-nov al 3-dic. La del 18-nov («Balanceamento final») trae tres valores que el juego cambió después. La app
tiene los de ahora o no los usa:

| Qué | La novidade del 18-nov | Ahora (wiki y motor) | La app |
|---|---|---|---|
| Carta de monstruo común | 0,01 % | 0,005 % | 0,005 % (`Album.TASA_CARTA_COMUN`, v1.185) |
| EXP según el nivel de base | 1× hasta el 10, 0,7× del 11 al 30, 0,6× del 31 al 49 y 0,5× del 50 al 99 | 300 % hasta el 10, 100 % del 11 al 30, 80 % del 31 al 49 y 40 % del 50 al 99 (tabla `estagiosDeExp` y `ESTAGIOS_DE_EXP_DO_DONO` del motor) | La de ahora (`TablasDeCombate.etapaExp`, v1.186) |
| Duración de los buffs del bot | 5 min como mínimo | 4 min en el nivel máximo y la parte proporcional en los otros | No la calcula: los buffs los pone el bot del juego |

### Antes de poner al día las builds: la herramienta borraría 24 bonos

**Hecho en la v1.219:** `equipo-de-builds.py` ya no toca el bono de lo que la wiki no lista, y `eden-del-motor.py` conserva los
efectos del motor (índice 11). Con el motor 271 corrido después, los cajados quedan con MATK +15 % (como dice el juego 1.0.8), el
Dicionário, las adagas y la shuriken sin MATK, y entra la Lança do Éden I. Lo de abajo es como estaba antes.

`herramientas/equipo-de-builds.py` reescribe el bono (índice 10) de **todos** los objetos con el de la wiki. La wiki no lista el
equipo del Éden ni el del Valhalla, que puso `eden-del-motor.py` con los datos del motor. Si se corre tal cual, borra el bono de
24 piezas, y la app deja de contar esos bonos al elegir equipo:

- **Calzado:** las 3 Botas Valhalla y las Botas IV do Grupo Éden.
- **Capas:** la Capa Valhalla y la Capa II do Grupo Éden.
- **Armaduras:** los 3 Uniformes Valhalla y la Armadura do Grupo Éden (HP +500, SP +50, MDEF +5 y +1 a FOR, INT y DES).
- **Armas:**
  - los Cajados Valhalla Iniciante e Intermediário, el Cajado III y el Dicionário I;
  - el Eden Group Foxtail I y los Foxtail Staff II y III;
  - las 2 Adagas Valhalla y la Adaga III;
  - los 2 Revólveres Valhalla y el Revólver III;
  - la Shuriken Huuma I.

Correr `eden-del-motor.py` después no lo arregla:
- devuelve el bono del calzado, las capas, las armaduras y los revólveres;
- pero los bastones, el libro, las dagas y la shuriken pierden su MATK;
- 19 piezas pierden los efectos del motor (índice 11);
- y entra un objeto que la app no tiene (Lança do Éden I).

**El arreglo** es que `equipo-de-builds.py` no toque el bono de los objetos que la wiki no lista. Se probó en una copia. Con eso, la
corrida solo cambia tres cosas:

- **Las builds oficiales:** pasan de 27 a 33. Entran las 7 nuevas y sale `Rogue/adaga-critico`.
- **El bono de 2 objetos** que no tenían. Son los mismos que da el motor:
  - Luvas de Orleans: DES +2 y MATK +3 %;
  - Carta Ovo de Besouro-Ladrão: HP +400.
- **Textos de 4 builds:** `Assassin/katar-critico`, `Assassin/laminas-destruidoras`, `Rogue/apunhalar` y `Hunter/falcao`.
  - Solo cambia el «por qué» de algunas piezas: «Ya lo tienes de la misión» pasa a «La misma del Início».
  - El traductor deja en portugués «Início» y «mesmas». Hay que sumarlas a `AJUSTES`: «Inicio» y «mismas».

### Lo nuevo del cliente (de la versión del 11-dic a la del 12-dic)

Son unos 40 textos nuevos, contando los tres idiomas. No se quitó ninguno: el único que falta es un nombre de variable que cambió.
Los nuevos son de dos cosas:

- **La Torre** (ya está en la sección 1):
  - la regla de las clases: cada clase entra una sola vez por grupo, y las de la misma línea cuentan como iguales;
  - el cofre de la cumbre de la semana: «Cofres de esta semana: 30, 40, 50» y «completos, vuelven el lunes»;
  - «La subida no empezó. No se cobró nada.»;
  - el modo libre del buscador de grupo: «Libre: cualquier clase, menos {lista}».
- **Perfiles listos del bot para el Bardo y la Odalisca.**
  - El bot del juego tiene «perfis prontos»: configs enteras que se ponen con un toque.
  - El verbo es `perfil-pronto`, con `nome` y `baseRevision`. `perfil-voltar` vuelve a la config de antes.
  - Ya los había para otras clases, el Super Aprendiz incluido. Esta versión suma 6:

  | Clase | Perfil | Qué hace |
  |---|---|---|
  | Bardo y Menestrel | Suporte de grupo (`cancoes-no-grupo`) | Poema de Bragi, Maçãs de Idun y Crepúsculo Sangrento para el grupo. Ataca con la Flecha Melódica (el Menestrel, también con el Vulcão de Flechas) |
  | Bardo y Menestrel | Instrumento (`dano-de-instrumento`) | Flecha Melódica de lejos, sin canciones |
  | Bardo y Menestrel | Arco (`dano-de-arco`) | Solo la Rajada de Flechas, sin canciones |
  | Bardo y Menestrel | Banquete de Njord (`banquete`) | Lo toca solo con una Odalisca o Cigana en el grupo y a su lado. Si no, la Flecha Melódica |
  | Odalisca y Cigana | Suporte de grupo (`dancas-no-grupo`) | Dança Cigana, Beijo da Sorte y Sibilo para el grupo. Ataca con el Estilingue. Baila la Dança do Ventre si un monstruo que pelea llega a 3 celdas |
  | Odalisca y Cigana | Chicote (`dano-de-chicote`) | Estilingue de lejos, sin danzas |

  La app no usa los perfiles listos: arma su propia lista de habilidades, también para STRILE, el Arquero que va para Bardo. Sirven
  para ver qué considera bueno el juego para cada clase. Coinciden con lo que la app ya sabe del bot (`Bot.kt`): una canción o una
  danza solo suena en las posturas de apoyo y con alguien del grupo cerca.

## 13. Las notas de parche del servidor (21-nov al 11-dic)

Las notas que el jugador ve en la pestaña «Novidades» del juego no son las de la wiki. Están en el servidor, en
`ragidle/novidades/notas.json`: son 25, de la 1.0.1 (21-nov) a la 1.1.12 (11-dic). Las de la wiki (`patch-notes.json`) se
quedaron en septiembre (sección 12).

Se leyeron las 25 y se comparó la app con cada una. Al 13-dic no hay ninguna después de la 1.1.12, ni cliente ni wiki nuevos. Desde
la v1.218, la copia del juego guarda estas notas (`novidades/notas.json`), y `HISTORIAL.md` dice «Nota de parche nueva: …» cuando
sale otra.

### Lo que corrigieron la v1.217 y la v1.218

| Nota | Qué cambió en el juego | Qué hacía la app | Ahora |
|---|---|---|---|
| 1.1.7 (07-dic) | Los NPC de servicio se llaman por lo que hacen. El refinador de la plaza de Prontera es «Refino» (antes «Hollgrehenn») y el purificador, «Purificar Minério» (antes «Dietrich») | Buscaba el nombre de antes. No lo veía y a los 45 s volvía a cazar sin refinar: **por eso los personajes no encontraban al NPC de refino** | v1.218: lo busca por el nombre de ahora o el de antes |
| 1.0.7 (26-nov) y 1.0.10 (28-nov) | El NPC no compra cartas. El equipo que cae de monstruos se vende a 15 z como mínimo | Ofrecía al NPC las cartas repetidas, que no las compraba. Tenía el precio de venta viejo en 715 objetos | v1.218: el precio de venta sale de la wiki. La carta repetida va al armazém |
| 1.0.6 (24-nov) | Los monstruos rompen arma, armadura, elmo y escudo. La pieza rota no se puede poner hasta repararla (NPC «Conserto» o el Consertar Arma del Ferreiro) | No leía la marca de rota y podía pedir ponérsela una y otra vez | v1.218: la lee, no la pide, avisa una vez y elige la siguiente pieza sana |
| 1.1.12 (11-dic) | El nivel cuenta ×1,35 en el HIT y la FLEE de los personajes (antes, ×1,5) | Sin el número del servidor, sumaba el nivel ×1 | v1.217: ×1,35, también en la subida de nivel que proyecta el asesor |

### Lo que ya estaba bien

- **Los precios de las tiendas** (1.1.2): la Poção Amarela a 100 z y la Branca a 200 z.
- **El refino +6 a +10** (1.0.10): 3.400 z la armadura.
- **El Oridecon y el Elunium «da Conta» en la forja** (1.1.6): la app ya los cuenta.
- **Sin castigo de EXP por monstruo de nivel más bajo** (1.0.8): la app usa la tabla de EXP por diferencia de nivel que manda el
  servidor en su catálogo (`taxas`), así que ya la tiene.
- **El peso máximo, 10 veces el clásico** (1.0.3): la app lo lee del servidor.
- **El tiempo gratis de las praças, por personaje** (1.0.2): la app lo lee de la Guardiã en cada personaje y nunca usa tickets.
- **La lista «Nunca vender ao NPC»** (1.1.10) **y la pieza con carta trabada para la venta** (1.1.2): el servidor deja esos objetos
  fuera de la lista de venta que manda la tienda, y la app solo vende lo que esa lista trae.
- **El reparto de EXP del grupo** (1.0.11): todos los del mismo mapa y dentro de la franja de nivel, aunque estén quietos. La app ya
  respeta la franja. La ventana del grupo lo precisa («Rateio igual»): cuenta quien está vivo, en el mismo mapa y en el mismo canal
  en el momento del abate. El que está en otro mapa sigue en el grupo, pero no divide.
- **La troca automática de flechas** (1.0.12): es VIP y viene apagada. La app no la prende, así que su cambio de munición no pausa
  nada.
- **El «update das runas» deshecho** (1.1.12): la app no resortea runas.
- **El personaje sin bot vuelve a su punto de guardado a los 30 min** (1.1.10): la app tiene el bot prendido.

### Nota por nota

| Nota | Fecha | Lo principal | Para la app |
|---|---|---|---|
| 1.0.1 | 21-nov | La Asa del líder lleva al grupo. Praças de muertos vivientes para el Acólito. Tickets de las praças por personaje (2 de EXP y 2 de Zeny por día) | Nada |
| 1.0.2 | 22-nov | Servidor nuevo contra el lag. Tiempo gratis de las praças por personaje, que vuelve a la medianoche de Brasília. Expansão de Carga de +6.000 | Nada |
| 1.0.3 | 22-nov | Carga 10 veces la del clásico. Las transclases vuelven a la Praça de EXP | Nada: el peso lo da el servidor |
| 1.0.4 | 23-nov | Botín del MVP por posición. Descarte en lote del Éden. Misiones que no pierden el objeto | Nada |
| 1.0.5 | 23-nov | MVPs con más habilidades del clásico. Filtros del Mercado. Misiones del Éden al nivel justo. El Bardo y la Odalisca cantan solo cuando hace falta | Nada |
| 1.0.6 | 24-nov | Mapas más llenos. Fila de la Praça de EXP a la vista. **El equipo se rompe y se repara**, como en el clásico | **v1.218** (la pieza rota) |
| 1.0.7 | 26-nov | 8 ciudades en la pestaña Ciudades. **Las cartas salen de la venta al NPC**. Bot con «Fugir de MVP» y «Guardar SP para os buffs» | **v1.218** (las cartas) |
| 1.0.8 | 27-nov | Têmpera del Ferreiro. 3 intentos en la Sala de MVP. VIP contado en horas. El Mago y el Gatuno vuelven al clásico. Sin castigo de EXP por monstruo más bajo. Los cajados del Éden dan MATK +15 % | **v1.219** (el MATK de los cajados) |
| 1.0.9 | 27-nov | Black Friday. Segunda página de habilidades. Lança do Éden I de dos manos (ATK 165). Las semanales del Pase cuentan cualquier monstruo | **v1.219** (la lanza) |
| 1.0.10 | 28-nov | Tasa del 5 % en la troca. Refino y re-roll de runas más caros. Conjunto IV del Éden +0. **Equipo de monstruo a 15 z en el NPC** (antes, 50) | **v1.218** (el precio de venta) |
| 1.0.11 | 29-nov | La troca vuelve sin tasa. Página 3 de habilidades para la cuenta. El bot vuelve a «Seguir o líder» al entrar en un grupo. EXP del grupo aunque estén quietos | Nada |
| 1.0.12 | 30-nov | Monge y Mestre más fuertes. Glast Heim 01 con monstruos en las cuatro casas. Prueba del Justiceiro nueva. La flecha puesta a mano pausa la troca automática | Nada: la troca es VIP y viene apagada |
| 1.1.0 | 01-dic | Cofre da Cidade. Monstruos repartidos por el mapa, como en el clásico. Chat nuevo. Armazém da Família | Cofre y Família: secciones 2 y 3 |
| 1.1.1 | 02-dic | Reglas nuevas del Cofre. Ajustes del Álbum de Cartas. Revivir en la Sala de MVP a 1.000.000 | Nada |
| 1.1.2 | 03-dic | Poção Amarela a 100 z y Branca a 200 z. La pieza con carta nace trabada para la venta. Removedor de Cartas para lo que no se lleva puesto | Nada: ya al día |
| 1.1.3 | 03-dic | Culinária. Armazém en lote. La tienda pasa de Comprar a Vender sin cerrar. El bot copia la caza del líder | Ya hecho (v1.207 y v1.209) |
| 1.1.4 | 04-dic | Navidad en Prontera. El canal 1 con menos monstruos | Nada |
| 1.1.5 | 05-dic | La Asa de Mosca ya no cae en un portal | Nada |
| 1.1.6 | 06-dic | **Farmar por conta própria** en el grupo. Medidor del grupo. La forja acepta el Oridecon «da Conta» | Para decidir |
| 1.1.7 | 07-dic | Wiki en el sitio y hoja de ruta. Arruaceiro y Desordeiro. **Los NPC de las ciudades con su nombre en un globo** | **v1.218** (el refinador y el purificador) |
| 1.1.8 | 08-dic | La wiki muestra los tiempos de cada habilidad | Nada |
| 1.1.9 | 09-dic | Homúnculo (sección 5). Filtro por runas en la venta y el Mercado | Nada |
| 1.1.10 | 10-dic | Ninja, Justiceiro, Algoz y Professor más fuertes. Lista «Nunca vender ao NPC». El personaje sin bot vuelve a su punto de guardado a los 30 min | Nada |
| 1.1.11 | 11-dic | La ventana de Status, más liviana | Nada |
| 1.1.12 | 11-dic | Paladino más fuerte. **HIT y FLEE ×1,35**. La línea del Arquero vuelve al 100 %. **Reset de habilidades gratis hasta el 10/01/2027**. Buffs del bot de 4 min en el nivel máximo. Se deshace el «update das runas» | **v1.217** (HIT y FLEE). El reset, para decidir |

### Para decidir

- **El reset de habilidades gratis hasta el 10/01/2027**, en el Hipnotizador, para los personajes que ya existían el 11-dic. Después
  vuelve a costar 1.000.000 z. Sirve para repartir otra vez los puntos de habilidad. Por ejemplo, KnightSkuner tiene Rapidez con Dos
  Manos Nv 6, y con lanza no la usa.
- **La reparación sola.** Hoy la app avisa de la pieza rota, pero no la lleva al NPC «Conserto».
- **«Farmar por conta própria».** Cada uno del grupo caza su zona del mapa, sin disputar monstruos, y la EXP se sigue repartiendo.
  Desde la v1.223 la app lo usa solo en «Farmear el equipo», con «Cada uno en su zona». Estudiado en la
  [sección 14](#14-farmar-por-conta-própria-6-dic).

## 14. «Farmar por conta própria» (6-dic)

Angel pidió entender cómo funciona antes de decidir. Las fuentes son dos:
- la nota de parche 1.1.6 (6-dic);
- el menú del bot del cliente, igual en el del 12-dic y en el del 13-dic (2.0.0-20261213115504).

La wiki no lo explica: ni la guía «Jogar em grupo» ni la página del Bot, tampoco en la wiki del 13-dic. El motor de combate no lo
tiene, porque el reparto de zonas lo hace el servidor.

Revisado otra vez el 14-dic, con la v1.227 publicada. Se sumaron tres fuentes y una cuenta nueva:
- la guía «Asa de Mosca» (5-dic) y la nota 1.0.1, sobre la Asa del líder;
- la ventana del grupo del cliente («Rateio igual»);
- la opción «Copiar caçada do líder» del cliente;
- la cuenta con personajes como los de Angel ([más abajo](#la-cuenta-con-tu-grupo-14-dic)).

### Cómo funciona

- **Dónde:** en el menú del Bot, pestaña **Postura**, apartado **No grupo**. Tiene dos opciones: **Seguir o líder** (la de fábrica) y
  **Farmar por conta própria**.
- **Qué hace**, según la nota: «Você caça uma área do mapa só sua, no canal do líder, sem disputar monstro com o grupo, e a EXP do
  grupo continua dividida.»
  - Cada uno elige para sí: es parte de la config de su bot.
  - Con «Seguir», el bot caza cerca del líder (su estado es «Seguindo o líder»). «Farmar» no tiene un estado propio.
- **Cuánto dura:**
  - Vale mientras sigas en ese grupo. Reconectar, cambiar de mapa o cambiar de canal no lo deshace.
  - Cada vez que uno entra a un grupo, su bot vuelve a «Seguir o líder» (notas 1.0.11 y 1.1.6).
- **En el protocolo:**
  - El servidor avisa que la opción existe con `capacidades.farmarPorConta: true` en el estado del bot. Si no viene, el cliente
    esconde el selector.
  - Se guarda como `modoNoGrupo: "seguir"` o `"farmar"` en la config del bot, con el verbo `aplicar`, como cualquier otro cambio del
    menú. Sin el campo, vale «seguir».
- **No confundir** con «Copiar caçada do líder» (`copiarCacaDoLider`, nota 1.1.3). Con esa, el bot ataca solo los monstruos de la
  lista del líder. La app tampoco la usa, porque arma la lista de cada uno.
  - Según el cliente, vale «enquanto o líder estiver neste mapa», y el que farmea está en el mapa del líder. Entonces, con esa opción
    encendida, el que farmea cazaría en su zona la lista del líder y no la suya. Ninguna nota dice que «Farmar» la apague.
  - Viene apagada de fábrica, y la app no la lee ni la cambia.

### Qué sigue igual y qué se pierde

Quien farmea sigue en el mismo mapa y en el canal del líder. Con las reglas de la guía «Jogar em grupo», queda así:

- **Sigue igual:**
  - la EXP se reparte en partes iguales, con el bono del grupo (+50 % con 4) y la regla de los 15 niveles;
  - los abates cuentan para las misiones y la Jornada de todos (mismo mapa, cualquier canal) y para el Codex (mismo canal);
  - también para el pase de cada uno, según su nivel (página del Passe de Batalha: «Em grupo, o abate conta para cada membro pelo
    nível dele»).
- **Se pierde:**
  - **El bono de quien ayuda en el abate.** Un monstruo al que le pegan varios da +25 % de EXP por cada atacante de más que hizo al
    menos el 5 % del daño. Con 4 pegándole al mismo, la EXP sale ×1,75. Solo, ×1.
    - En el grupo de Angel pegan 3, porque el Sacerdote solo apoya: ×1,5 juntos. Si uno farmea, el líder y el Cruzado quedan en ×1,25.
      Si farman dos, el líder pega solo con el Sacerdote: ×1.
  - **Las curas y los buffs.** La Bênção y el Aumentar Agilidade llegan a los que están a 14 celdas o menos. El que solo apoya (postura
    «Só suporte») no ataca y sigue al líder, así que no cura a los que farmean lejos.
  - **El tanque.** Quien farmea recibe todos los golpes de sus monstruos.
- **La Asa del líder sí se los lleva** (corregido el 14-dic). Antes decía aquí que solo llevaba a los que están a 3 celdas o menos,
  y no es así. La guía «Asa de Mosca» dice: «a sua Asa leva junto os membros vivos que estão no mesmo mapa e canal: cada um cai a até
  3 células de você». Las 3 celdas son dónde caen, no el alcance.
  - Los que farmean están en el mismo mapa y canal. Ninguna nota dice que «Farmar» los deje afuera, pero falta verlo en vivo.
  - La Asa automática del bot es de VIP. Con el gatillo «sem monstro» (de fábrica, 10 s), si alguien que iría está peleando o yendo
    a su monstruo, el líder **espera hasta 30 s**. Pasado ese tiempo, se lleva a todos igual y la pelea queda atrás (nota 1.1.6).
  - El que farmea casi siempre está peleando o yendo al siguiente. Entonces el líder esperaría casi cada vez, y el que farmea
    perdería la pelea y caería al lado del líder. No se sabe cómo vuelve a su zona.
  - La guía lo dice así (es del 5-dic, de antes de «Farmar»): «Quem prefere caçar sozinho no mesmo mapa sai do grupo, ou o líder
    desliga a Asa automática.»
  - La Asa a mano y la de fuga (vida baja, rodeado, ver un MVP) salen enseguida y se llevan a todos.
  - Se queda solo quien está peleando con un MVP, con la tienda abierta, muerto, en otro mapa o en otro canal.
  - La config del bot la guarda en `consumiveis.asa`: `ligada`, `semAlvoPorSegundos`, `cercadoPor`, `hpAbaixoDe`, `aoVerMvp`. De
    fábrica viene apagada. La app no la lee ni la cambia.

### Lo que contestó el asistente del juego (25-dic)

Angel le preguntó al asistente del Discord del juego (canal «pergunte-a-ia»; avisa que puede equivocarse). Con eso la app cambió en la v1.371:

- **El botín no depende de «Farmar por conta própria»**, sino de la regla Itens del grupo. Con **Bolsa comum** lo de cada baja va por turnos a un miembro, también cazando aparte, y
  el turno salta al que está muerto, en otro mapa o canal, o con la recogida apagada. Con **Quem pega, fica** es de quien más daño le hizo al monstruo.
- **El que farmea por su cuenta está en el canal del líder.**
- **Pase de Batalla:** la baja cuenta para todos los del grupo en el mismo mapa y canal, vivos, despiertos y que pelearon hace poco; no hace falta pegarle al mismo monstruo.
- **Misiones** (la wiki, «Jogar em grupo»): «o abate feito no mesmo mapa conta para as missões e a Jornada dos membros, em qualquer canal».

Así que «para piezas, cartas y misiones de matar puede servir» pasa a ser lo que hace la app: recoge solo quien busca la pieza o junta el objeto, y cada uno en su zona para las
piezas (con la Bolsa común, sin cambiar la regla) y, como opción, para el pase y las misiones.

### Lo que no se sabe

- **Cuál es la «recogida desactivada» del asistente.** El interruptor del bot (`coleta.ligada`) no es: el informe de Angel con la v1.372 (26-dic) midió que a los tres de la
  recogida apagada les llegaba como a quien recoge (GrinSluner, que recoge, 42 en 3 min; Draus, apagada, 46 en 4 min; MordeSlime, 29 en 2 min; SandSliner, 18 en 2 min). Desde la
  v1.373 la app prueba además los «Objetos ignorados» del Bot (`coleta.ignorar`), con la recogida apagada y encendida, y mide si lo de los demás le pasa a quien recoge o se pierde
  («Recogida · probado» en el informe). Falta ese informe.
- Qué pasa con el objeto si al que le toca no le cabe por el peso, si las cartas van por turno, y de quién vale el bono de botín con la Bolsa común.
- En el pase, cuánto es «peleó hace poco» y si cuenta el que solo da apoyo.
- **Qué tan grande es «tu zona» y cuántos monstruos tiene.** Lo decide el servidor, y ni el cliente, ni la wiki, ni el motor lo dicen.
  Es el número que decide si conviene (ver la cuenta).
- Si la opción del líder cuenta, o si el líder siempre caza normal.
- Si los que farmean vuelven con el líder cuando él llama al grupo o viaja, y si después regresan solos a su zona.
- Si la Asa del líder se los lleva de verdad (las reglas escritas dicen que sí) y cómo vuelven a su zona después.
- Si «Copiar caçada do líder» sigue valiendo para el que farmea.
- Qué pasa si sale un MVP en el mapa con el grupo repartido.

### La cuenta, con el modelo de la app

La app elige el mapa del grupo con `CazaEnGrupo.rendimiento` (`Ruta.kt`), que supone el grupo junto:
- matan cada monstruo con la suma del daño de los 4;
- el tiempo de buscar el siguiente es el del líder;
- cada abate tiene el ×1,75 de los atacantes.

El mismo modelo con cada uno cazando solo: cada pelea dura 4 veces más que con el grupo junto, pero hay 4 peleas a la vez, y la EXP
se reparte sin el ×1,75.

Comparé las dos maneras con 4 personajes que pegan parecido, en un mapa de 100 monstruos. «Pelea sola» es lo que tarda uno en matar un
monstruo sin ayuda. La zona puede ser de dos maneras:
- **Igual de llena:** cada uno encuentra monstruos tan rápido como en el mapa entero (2,4 s).
- **Un cuarto del mapa:** la zona tiene la cuarta parte de los monstruos (5,1 s para encontrar uno).

| Pelea sola | EXP por cabeza (zona igual de llena) | EXP por cabeza (un cuarto del mapa) | Abates del grupo (igual de llena) | Abates del grupo (un cuarto) |
|---|---|---|---|---|
| 1 s | +77 % | −1 % | +211 % | +74 % |
| 2 s | +50 % | −7 % | +162 % | +63 % |
| 4 s | +21 % | −15 % | +111 % | +49 % |
| 8 s | −4 % | −23 % | +68 % | +34 % |
| 15 s | −20 % | −30 % | +41 % | +22 % |

En mapas de 60 y de 150 monstruos sale parecido. Con la zona igual de llena, la EXP empata con peleas de 6 a 9 s.

Lo que dice la tabla:
- **EXP:** farmear conviene solo donde el grupo mata mucho más rápido de lo que encuentra (mapas fáciles para su nivel), y solo si tu
  zona no tiene muchos menos monstruos. Donde los monstruos aguantan, el ×1,75 de cazar juntos gana.
- **Abates:** farmear da más abates por hora en todos los casos de la tabla, porque el +25 % por atacante sube solo la EXP. Por eso
  sirve:
  - para las misiones de matar, el pase y la Jornada (los abates de cada uno cuentan para todos);
  - para las cartas (más abates, más tiradas);
  - para el zeny y el botín, aunque con más peso.
- **El límite:** cada uno tiene que matar y aguantar solo en ese mapa, sin curas.

Esto es el modelo de la app, no una medición. Supone que en «Seguir» los 4 le pegan al mismo monstruo. Y lo que más pesa, el tamaño de
la zona, no se sabe.

Esta tabla es con 4 que pegan parecido. Con el grupo de Angel la cuenta da otra cosa: ver la sección siguiente.

### La cuenta con tu grupo (14-dic)

El mismo modelo (`CazaEnGrupo` y `MotorDeCaza`), ahora con personajes como los de Angel y con el reparto del juego. Cada personaje
sale de su build, con el equipo de la build a +4 y sin cartas, así que son aproximados:
- **KnightSkuner:** Caballero 94 de lanza (`cavaleiro-lanca`), el líder.
- **Redingo:** Cruzado 94 tanque (`templario-crux`).
- **SarenixX:** Sacerdote 92 de apoyo (`sacerdote-suporte`). No pega. Da Bendición, Aumentar AGI, Kyrie, Magnificat, Gloria y
  Angelus, y cura.
- **Stravline:** Pistolero 92 de rifle (`justiceiro-rifle-crit`).

Cómo se cuenta:
- **Seguir:** los 4 juntos, con los buffs y las curas del Sacerdote.
- **Farmar:** el que farmea caza solo, sin buffs ni curas, con pociones. Los demás siguen al líder.
- **La EXP, como en el juego:** todo lo que se mata en el mapa va a un fondo. El fondo se divide entre los 4, con +50 %.
- **La zona**, de dos maneras, porque no se sabe su tamaño:
  - optimista: cada uno encuentra monstruos tan rápido como en el mapa entero;
  - pesimista: el mapa se parte en partes iguales, una para el líder y una para cada uno que farmea.
- **Lo que el modelo no tiene:** la Asa del líder (esperas de hasta 30 s y peleas perdidas). Le restaría más a «Farmar».

**1. En los mapas donde sube el grupo, farmear pierde siempre.** Son los 10 mejores mapas para los 4 juntos. Cada casilla va del
caso optimista al pesimista:

| Mapa | Juntos: EXP del grupo por hora | Farmea Stravline | Farmea Redingo | Farman los dos |
|---|---|---|---|---|
| Abadía Maldita (3) | 12,2 M | −18 a −24 % | −27 a −31 % | −39 a −43 % |
| Calabozo del Clan de Schwarzwald | 11,8 M | −16 a −28 % | −17 a −29 % | −30 a −43 % |
| Lago Abismo (F3) | 10,6 M | −16 a −25 % | −17 a −26 % | −29 a −40 % |
| Volcán de Thor (F3) | 7,3 M | −23 a −25 % | −25 a −26 % | −42 a −44 % |
| Meseta de Yelmos | 5,8 M | −18 a −21 % | −23 a −26 % | −37 a −40 % |
| Laboratorio Biológico (2) | 5,1 M | −5 a −13 % | −9 a −15 % | −13 a −21 % |
| Núcleo de Juperos | 4,4 M | −14 a −19 % | −18 a −23 % | −30 a −35 % |
| Nido de Nidhoggur (1) | 4,3 M | −7 a −23 % | −10 a −26 % | −15 a −35 % |
| Campo de Splendide 02 | 3,8 M | −13 a −22 % | −14 a −23 % | −24 a −33 % |
| Santuário de Rachel (3) | 3,7 M | −13 a −22 % | −20 a −27 % | −31 a −38 % |

- **Por qué pierde:** en esos mapas casi todo el tiempo es pelea. Separados, el daño del grupo es el mismo, pero se pierde:
  - el ×1,5 de los 3 que pegan juntos;
  - los buffs del Sacerdote.
- **Los abates casi no suben.** Van de −15 % a +30 %. En la mayoría quedan iguales o bajan. Suben de verdad solo en el Laboratorio
  Biológico (2) y, en el caso optimista, en el Nido de Nidhoggur (1).
- **Además, solos no aguantan.** Sin las curas del Sacerdote, Stravline y Redingo solos salen «te puede matar» en 8 de esos mapas y
  «arriesgado» en los otros 2.

**2. Donde aguantan solos, los mapas dan mucho menos.** Se probaron 199 mapas, los de nivel 60, 75 y 92. Stravline aguanta solo
(hasta «con pociones») en 102 y Redingo en 78.
- En el mismo mapa, ahí farmear a veces gana en el caso optimista: con Stravline en 81 de 102 mapas, y con Redingo en 72 de 74.
- Pero el mejor de esos mapas da un 79 % menos que el mejor mapa con los 4 juntos. El mejor es el Templo Antiguo de Ayothaya: 2,3 a
  2,5 M, contra 12,2 M de la Abadía Maldita (3).
- **Los abates sí suben ahí.** En los 6 mejores mapas de cada caso: con uno farmeando, de −4 a +38 %, y con los dos, de +21 a
  +106 %. Por ejemplo, en la Villa de los Orcs matan 1.307 por hora juntos, y de 1.863 a 2.687 farmeando.

**3. Para las piezas, lo que gana es cazar solo al monstruo que la suelta.** La cuenta de la v1.227, con las Guantes de Stravline en
las Pirámides (F3), dio una cada:
- 17,4 h, su parte en grupo con bolsa común;
- 22,6 h, en su zona con su lista de siempre (lo que hace hoy la app);
- 10,8 h, en su zona cazando solo Momias.

**4. La vista previa de «Cada uno en su zona» cuenta mal la EXP** (`PlanDeFarmeo.enSuZona`):
- Al que farmea le pone su EXP como si fuera solo suya, sin dividir y sin bono. A los demás los divide entre ellos, con +40 % si son
  3 o +26 % si son 2.
- En el juego todos son elegibles: todo se divide entre 4 con +50 %.
- Por eso la vista previa queda abajo: de 11 a 13 % con uno farmeando y de 22 a 24 % con dos. Se probó en las Pirámides (F3 y F4),
  la Esfinge (4), Ayothaya (F2), el Bosque de Umbala 04 y la Abadía Maldita (3).
- También reparte mal por cabeza. En las Pirámides (F3) muestra a Stravline con 133 k por hora y a los otros con 245 k, y en el
  juego son 247 k para cada uno.
- No cambia qué salida elige, porque eso va por piezas por hora. Solo cambia los números que muestra.
- El informe de después de cada salida mide lo ganado de verdad, así que ese está bien.

### Lo que ya hace la app (v1.223 a v1.228)

Lo que esta sección pedía el 6-dic, y en qué quedó:
1. ✓ v1.223: lee `capacidades.farmarPorConta` del estado del bot.
2. ✓ v1.223: pone `modoNoGrupo: "farmar"` en el bot de cada uno que farmea. Lo vuelve a poner si el juego lo pasa a «Seguir», hasta 3
   veces seguidas.
3. ✓ v1.223: decide por miembro y por mapa.
   - Nunca farmean el líder, el Sacerdote, ni el que se queda con el Sacerdote cuando él es el líder.
   - Solo farmea quien tiene piezas en ese mapa y aguanta solo ahí (hasta «con pociones»).
   - Donde nadie puede, salen en grupo.
4. ✓ v1.223: vuelve a «Seguir» cuando se acaba la salida o cuando el líder deja el mapa (con 3 min de gracia).
5. A medias, en la v1.226: el informe de cada salida compara la EXP del grupo con la de antes de salir. No hay una prueba de una hora
   en cada modo en el mismo mapa.

Además, mientras dura la salida en su zona, el botín pasa a «Quem pega, fica».

Desde la v1.228 (Angel: «Haz los tres arreglos»):
- la vista previa cuenta la EXP como el juego: un fondo con lo de todos y la misma parte para cada uno, con el bono de todos;
- en su zona, cada uno caza solo a los monstruos que sueltan sus piezas, nunca a un jefe (los Guantes, una cada 11,7 h en vez de 25,1 h
  con el grupo de la prueba);
- lee la Asa automática de la principal (y si la cuenta tiene VIP) y avisa si se llevaría a los que farmean;
- avisa si el que farmea tiene «Copiar caçada do líder» encendida (con ella, el filtro no serviría).

Las dos opciones del juego solo se avisan: la app no las cambia.

### Recomendación

Revisada el 14-dic con la cuenta de tu grupo:
- **Para subir de nivel, no.**
  - Con tu grupo, farmear pierde EXP en todos los mapas donde suben, de −5 a −44 %, y ahí los que farmean no aguantan solos.
  - Donde sí aguantan, el mejor mapa da un 79 % menos que el mejor mapa juntos.
  - Es lo mismo que pediste en la v1.162 («que siempre anden en grupo»). La app no lo usa para subir de nivel, y está bien así.
- **Para piezas, cartas y misiones de matar, sí puede servir.** Es en mapas fáciles donde cada uno aguanta solo, porque ahí da más
  abates. Es lo que hace «Farmear el equipo» con «Cada uno en su zona», apagado de fábrica.
- **Lo que más le sumaría:** que en su zona cace solo los monstruos de sus piezas (en las Pirámides (F3), 10,8 h por pieza contra
  22,6 h).
- **Lo que puede arruinar una salida sin que la app se entere:** la Asa automática del líder (VIP) y «Copiar caçada do líder».
- **Arreglos posibles** (Angel pidió los tres primeros, hechos en la v1.228):
  1. ✓ Que la vista previa cuente la EXP de «Cada uno en su zona» con el reparto del juego.
  2. ✓ Que la app lea la Asa del líder antes de salir en su zona y avise (no la cambia).
  3. ✓ Que en su zona cace solo los monstruos de sus piezas, como el grupo.
  4. No pedido: que la app apague «Copiar caçada do líder» al que farmea mientras dura la salida, y la devuelva al terminar. La v1.228
     solo avisa si está encendida.

## Contradicciones de la wiki

- **La guía del grupo** dice en el resumen que el bono va de +13 a +50 %, y su tabla dice de +26 a +100 % (de 2 a 10 miembros). La
  app usa la tabla y, mejor todavía, lo que manda el servidor (`elegiveis` y `premio`).
- **La Praça de MVP con VIP**: su página dice 30 min por día y la guía del VIP dice 60. La app lee los minutos del catálogo del
  servidor (`minutosVip`).

## Para decidir (Angel)

1. ~~**¿Arreglo la DEX de conjuración (130 → 150) y sus pruebas?**~~ Hecho en la v1.217.
2. ~~**¿Pongo al día las builds oficiales (33) y sus asociaciones?**~~ Hecho en la v1.219 (Angel: «4»), con el ATK mágico de los
   cajados del Éden y la Lança do Éden I del motor 271. Antes: recomendado. Toca el equipo que la app arma para el Arruaceiro, el
   Super Aprendiz de magia y el Ninja de arremesso. Antes hay que corregir la herramienta para que no borre el bono del equipo del
   Éden y del Valhalla (sección 12).
3. ~~**Torre sem Fim:** ¿que la app haga sola la subida gratis de cada semana con las 4 cuentas (nivel de amenaza 0, sin pagar nada)
   y reclame los premios?~~ Sí (Angel: «4»). Hecho en la v1.222. La app lee de la ventana el `modo`, los lugares y las clases
   repetidas, y no sube si algo no está bien.
4. ~~**Pociones Compactas** cuando el peso aprieta: ¿sí o no?~~ Sí (Angel: «4»). Hecho en la v1.220.
5. ~~**Despensa:** ¿guardar ahí la comida del homúnculo?~~ Sí (Angel: «4»). Hecho en la v1.221.
6. **Reset de habilidades gratis hasta el 10/01/2027:** ¿lo hace la app sola, una vez por personaje, según su build, o lo haces tú?
   Después cuesta 1.000.000 z (sección 13).
7. **La pieza rota:** ¿que la app la lleve sola al NPC «Conserto» y pague? Hoy avisa. Recomiendo esperar a ver en vivo la primera, para
   conocer el diálogo y el precio.
8. ~~**«Farmar por conta própria»:** ¿que cada personaje del grupo cace su zona del mapa?~~ Hecho en la v1.223, solo para «Farmear el
   equipo» («Cada uno en su zona» desde la v1.227). Revisado el 14-dic en la [sección 14](#14-farmar-por-conta-própria-6-dic):
   - **Para subir de nivel, no.** Con tu grupo, pierde de 5 a 44 % de EXP en los mapas donde suben, y ahí los que farmean no aguantan
     solos.
   - **Para piezas, cartas y misiones de matar, sí puede servir**, en mapas fáciles donde cada uno aguanta solo.
   - **Los arreglos:** los tres primeros, hechos en la v1.228 (Angel: «Haz los tres arreglos»):
     1. ✓ la vista previa cuenta bien la EXP de «Cada uno en su zona» (quedaba de 11 a 24 % abajo);
     2. ✓ la app lee la Asa automática del líder y avisa (no la cambia);
     3. ✓ en su zona cada uno caza solo los monstruos de sus piezas;
     4. no pedido: apagar «Copiar caçada do líder» al que farmea. La v1.228 solo avisa.
