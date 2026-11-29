# Notas para Claude · RO Idle

## La información nueva del juego

La copia del cliente del juego y de su wiki interna vive en la rama `cliente-del-juego`. La actualiza sola el workflow
«Copia del cliente del juego» (`.github/workflows/cliente-del-juego.yml`, cada 6 h si cambió la versión del cliente o de la
wiki; se puede correr a mano desde Actions). Antes de tocar el protocolo, el Codex, las misiones o los datos del juego:

```
git fetch origin cliente-del-juego && rm -rf /tmp/cliente && mkdir -p /tmp/cliente && git archive FETCH_HEAD | tar -x -C /tmp/cliente
```

- `HISTORIAL.md`: qué cambió entre copias (paquetes propios con su número, acciones `acao`, tipos de mensaje, atributos del
  Codex, conteos de la wiki, guías, novedades y notas de parche). Leerlo primero.
- `RESUMEN.md`, `protocolo.json`, `wiki-resumen.json`: lo de la copia de ahora.
- `cliente/Online.js.gz` (el juego) y `cliente-anterior/Online.js.gz` (la versión anterior): `zcat … | grep -o "…"`.
- `wiki/`: guías y sistemas (`editorial.json`), notas de parche, monstruos, ítems, mapas, habilidades, clases y tablas.
- `wiki/motor-dados.json.gz` y `wiki/motor.js.gz`: el motor de combate del juego (el mismo de su servidor). De ahí salen el bono
  de clase, las tablas de HP, SP y EXP de clase y lo que hace cada pieza y carta. Si `HISTORIAL.md` dice que cambió el motor:
  `python3 herramientas/datos-del-motor.py /tmp/cliente/wiki/motor-dados.json.gz "" /tmp/cliente/wiki/tabelas.json` (lo pasa a
  `juego.json`; la versión queda en su clave `motor`).

La herramienta que la arma: `herramientas/cliente-del-juego.py`. Desde una sesión también se puede bajar directo:
`python3 herramientas/cliente-del-juego.py <carpeta-vacía> <carpeta-nueva>`.

## El plan vigente

`PLAN_PROGRESION.md`: las fases de mejora (errores, runas, cartas, Jornada, peso, MVP) y las decisiones pendientes de Angel. Al
terminar un punto, marcarlo ahí con su versión.

## Entrega

- Cada versión: `ESPECIFICACION.md` con su sección, commit `v1.NNN: …`, push a `version-1` y a `main`. El merge a `main`
  compila el APK y lo publica en Releases (la versión es el número de la corrida). Lo que solo cambia `.md` o la copia del
  cliente no compila APK.
