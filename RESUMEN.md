# Copia del cliente del juego

- Cliente **2.0.0-20270101143301** · wiki **bd5b5eb87c** (contenido 296, generada 2027-01-01T07:05:10.252Z).
- Motor del juego (`wiki/motor-dados.json.gz` y `wiki/motor.js.gz`): contenido 296, rev 0a1d51d9e2.
  `herramientas/datos-del-motor.py` pasa a la app su bono de clase, sus tablas de clase y los efectos de cada pieza y carta.
- Notas de parche del servidor (`novidades/notas.json`, las de la pestaña de novedades del juego): 48, la última 1.3.0 del 2027-01-01 (generadas 2027-01-01T10:30:37.740Z).
- Lo que el cliente baja aparte: `datos/` (las fichas de los ítems con peso, rareza, mejor chance de drop, tipo y trabas; qué
  clases usan cada ítem; las áreas de las habilidades), `i18n/` (la traducción oficial del juego al español y al inglés),
  `wiki/exemplos.json` (personajes de ejemplo del motor), `wiki/motor.json` (la revisión del código del motor) y
  `novidades/ultima.json`.
- Copiado el 2027-01-01 20:09 UTC por el workflow «Copia del cliente del juego» (cada 6 h mira si cambió).
- `HISTORIAL.md`: qué cambió entre copias (paquetes, acciones, tipos, atributos del Codex, guías, novedades y notas).
- `protocolo.json` y `wiki-resumen.json`: lo extraído de esta copia.
- Los `.gz` se leen con `zcat` (por ejemplo `zcat cliente/Online.js.gz | grep -o "acao:\`gastar\`.{0,200}"`).
- `cliente-anterior/Online.js.gz`: el de la versión anterior, para comparar funciones.

## Lo último

## 2027-01-01 20:09 UTC · cliente 2.0.0-20270101143301 · wiki bd5b5eb87c

- Acciones (acao) nuevas: para-vender
- Tipos de mensaje nuevos: especie, familias, para-vender, segunda
- Wiki, cuántos hay: monstros 457 → 458
- Motor del juego: contenido 296, rev 0a1d51d9e2 (antes: contenido 295, rev b01f16bf48). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev c8c0c12573 (antes: d1de0a3b77).
- Nota de parche nueva: Atualização 01/01/2027 - 1.3.0. Quests de Chapéus liberadas às 10h00, ajuste na Fúria do Mestre Taekwon, card do jogador em cima do nome clicado, compra no Mercado confirmada no chat e aviso no botão Mais do menu.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.576 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 978 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 24.992 frases y 3.656 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 21.822 frases y 3.309 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código c8c0c12573, datos 0a1d51d9e2); `novidades/ultima.json` (la última nota de parche: 1.3.0 del 2027-01-01).

## Archivos (tamaño sin comprimir, en bytes)

| Archivo | Bytes |
|---|---|
| `cliente/index.html` | 6.552 |
| `cliente/carregar-jogo.js` | 25.920 |
| `cliente/Config.js` | 2.530 |
| `cliente/api.js` | 18.376 |
| `cliente/Online.js.gz` | 17.688.216 |
| `cliente/pedacos/bibliotecas-b3d91a30464cc71e.js.gz` | 1.078.309 |
| `cliente/pedacos/conteudo-do-jogo-c864a9ee285a46de.js.gz` | 426.243 |
| `cliente/pedacos/rolldown-runtime-7b284f4ad2034fe4.js` | 1.051 |
| `cliente/pedacos/tabelas-16953433b61be713.js.gz` | 2.143.626 |
| `wiki/manifesto.json` | 687 |
| `wiki/builds.json.gz` | 598.453 |
| `wiki/classes.json` | 151.257 |
| `wiki/comunidade.json` | 12.467 |
| `wiki/editorial.json.gz` | 593.667 |
| `wiki/indice.json.gz` | 429.554 |
| `wiki/itens.json.gz` | 3.039.754 |
| `wiki/mapas.json.gz` | 237.622 |
| `wiki/monstros.json.gz` | 1.214.847 |
| `wiki/montagens.json` | 162.838 |
| `wiki/patch-notes.json` | 30.949 |
| `wiki/skills.json.gz` | 1.317.927 |
| `wiki/tabelas.json` | 99.653 |
| `wiki/motor-dados.json.gz` | 8.042.329 |
| `wiki/motor.js.gz` | 1.367.683 |
| `novidades/notas.json.gz` | 259.260 |
| `datos/fichas-de-item.json` | 57.493 |
| `datos/classes-dos-itens.json` | 13.243 |
| `datos/areas-de-skill.json` | 907 |
| `i18n/es/catalogo.json.gz` | 3.510.530 |
| `i18n/en/catalogo.json.gz` | 3.199.441 |
| `wiki/exemplos.json` | 10.671 |
| `wiki/motor.json` | 193 |
| `novidades/ultima.json` | 313 |
