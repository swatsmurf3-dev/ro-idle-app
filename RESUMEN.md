# Copia del cliente del juego

- Cliente **2.0.0-20261225115505** · wiki **39932b2c66** (contenido 289, generada 2026-12-25T03:04:04.126Z).
- Motor del juego (`wiki/motor-dados.json.gz` y `wiki/motor.js.gz`): contenido 289, rev e9d281c20a.
  `herramientas/datos-del-motor.py` pasa a la app su bono de clase, sus tablas de clase y los efectos de cada pieza y carta.
- Notas de parche del servidor (`novidades/notas.json`, las de la pestaña de novedades del juego): 40, la última 1.2.7 del 2026-12-25 (generadas 2026-12-25T07:37:45.521Z).
- Lo que el cliente baja aparte: `datos/` (las fichas de los ítems con peso, rareza, mejor chance de drop, tipo y trabas; qué
  clases usan cada ítem; las áreas de las habilidades), `i18n/` (la traducción oficial del juego al español y al inglés),
  `wiki/exemplos.json` (personajes de ejemplo del motor), `wiki/motor.json` (la revisión del código del motor) y
  `novidades/ultima.json`.
- Copiado el 2026-12-25 18:52 UTC por el workflow «Copia del cliente del juego» (cada 6 h mira si cambió).
- `HISTORIAL.md`: qué cambió entre copias (paquetes, acciones, tipos, atributos del Codex, guías, novedades y notas).
- `protocolo.json` y `wiki-resumen.json`: lo extraído de esta copia.
- Los `.gz` se leen con `zcat` (por ejemplo `zcat cliente/Online.js.gz | grep -o "acao:\`gastar\`.{0,200}"`).
- `cliente-anterior/Online.js.gz`: el de la versión anterior, para comparar funciones.

## Lo último

## 2026-12-25 18:52 UTC · cliente 2.0.0-20261225115505 · wiki 39932b2c66

- Acciones (acao) nuevas: arvore-entregar, arvore-resgatar, cartas-de-novo, cartas-fechar, da-familia, recompra-lista, recomprar
- Tipos de mensaje nuevos: resgatado, rmt
- Motor del juego: contenido 289, rev e9d281c20a (antes: contenido 288, rev da5165f80b). Para pasarlo a la app: `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json`.
- Código del motor (`wiki/motor.js`): rev e3cd16511e (antes: 42e298abc4).
- Nota de parche nueva: Atualização 25/12/2026 - 1.2.7. Bot de suporte que fica distante, reset do Codex, Cartas do Papai Noel, itens novos de Natal, recompra no NPC, filtro de runas no Armazém e na Mochila e mais opções para o Bot e para o grupo.
- Notas de parche corregidas: 1.2.6.
- Archivos extra que cambiaron: `datos/fichas-de-item.json` (las fichas de los ítems: peso, rareza, mejor chance de drop, tipo y trabas: 2.521 ítems); `datos/classes-dos-itens.json` (qué clases usan cada ítem: 951 ítems); `i18n/es/catalogo.json` (la traducción oficial del juego al español: 23.708 frases y 3.370 modelos); `i18n/en/catalogo.json` (la traducción oficial del juego al inglés: 20.520 frases y 3.022 modelos); `wiki/exemplos.json` (los personajes de ejemplo del motor: 4 personajes); `wiki/motor.json` (el manifiesto del motor, con la revisión de su código: código e3cd16511e, datos e9d281c20a); `novidades/ultima.json` (la última nota de parche: 1.2.7 del 2026-12-25).

## Archivos (tamaño sin comprimir, en bytes)

| Archivo | Bytes |
|---|---|
| `cliente/index.html` | 6.552 |
| `cliente/carregar-jogo.js` | 25.866 |
| `cliente/Config.js` | 2.530 |
| `cliente/api.js` | 18.376 |
| `cliente/Online.js.gz` | 15.395.136 |
| `cliente/pedacos/bibliotecas-b3d91a30464cc71e.js.gz` | 1.078.309 |
| `cliente/pedacos/conteudo-do-jogo-365c36940bab6a1a.js.gz` | 426.243 |
| `cliente/pedacos/rolldown-runtime-7b284f4ad2034fe4.js` | 1.051 |
| `cliente/pedacos/tabelas-ddea535c584ab13d.js.gz` | 2.143.442 |
| `wiki/manifesto.json` | 687 |
| `wiki/builds.json.gz` | 597.817 |
| `wiki/classes.json` | 151.257 |
| `wiki/comunidade.json` | 12.467 |
| `wiki/editorial.json.gz` | 650.422 |
| `wiki/indice.json.gz` | 429.317 |
| `wiki/itens.json.gz` | 3.031.458 |
| `wiki/mapas.json.gz` | 237.527 |
| `wiki/monstros.json.gz` | 1.213.043 |
| `wiki/montagens.json` | 162.838 |
| `wiki/patch-notes.json` | 30.949 |
| `wiki/skills.json.gz` | 1.314.816 |
| `wiki/tabelas.json` | 97.432 |
| `wiki/motor-dados.json.gz` | 8.020.911 |
| `wiki/motor.js.gz` | 1.335.629 |
| `novidades/notas.json` | 198.815 |
| `datos/fichas-de-item.json` | 56.219 |
| `datos/classes-dos-itens.json` | 12.979 |
| `datos/areas-de-skill.json` | 907 |
| `i18n/es/catalogo.json.gz` | 3.061.787 |
| `i18n/en/catalogo.json.gz` | 2.751.154 |
| `wiki/exemplos.json` | 10.671 |
| `wiki/motor.json` | 193 |
| `novidades/ultima.json` | 322 |
