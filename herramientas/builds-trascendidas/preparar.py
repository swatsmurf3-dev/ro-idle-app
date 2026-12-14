#!/usr/bin/env python3
"""Arma la carpeta de trabajo de las builds trascendidas desde la copia del cliente del juego.

Uso:
    python3 herramientas/builds-trascendidas/preparar.py COPIA-DEL-CLIENTE CARPETA-NUEVA

COPIA-DEL-CLIENTE: la rama cliente-del-juego extraída (ver CLAUDE.md), con wiki/motor.js.gz y los datos de la wiki.
CARPETA-NUEVA (no tiene que existir) queda así:
    builds/          base.mjs y validar.mjs de herramientas/builds-calculadas, y builds-de-la-app.json (de juego.json)
    motor/motor.mjs  el motor de combate del juego (wiki/motor.js.gz)
    cliente-nuevo/   los datos de la wiki descomprimidos (motor-dados, itens, classes, skills, monstros, mapas, builds, tabelas)
    trans/           los scripts de esta carpeta y su salida
Después: cd CARPETA-NUEVA/trans && node disenar.mjs && node validar.mjs salida/trascendidas.json (ver LEEME.md).
"""
import gzip
import json
import pathlib
import shutil
import sys

if len(sys.argv) != 3:
    sys.exit(__doc__)
cliente, destino = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
if destino.exists():
    sys.exit(f"{destino} ya existe: elige una carpeta nueva.")
aqui = pathlib.Path(__file__).resolve().parent
repo = aqui.parent.parent


def leer(nombre):
    """Un archivo de la wiki de la copia, comprimido o no."""
    for p in (cliente / "wiki" / (nombre + ".gz"), cliente / "wiki" / nombre):
        if p.exists():
            return gzip.decompress(p.read_bytes()) if p.suffix == ".gz" else p.read_bytes()
    sys.exit(f"Falta wiki/{nombre} en {cliente}.")


(destino / "builds").mkdir(parents=True)
(destino / "motor").mkdir()
(destino / "cliente-nuevo").mkdir()
for f in ("base.mjs", "validar.mjs"):
    shutil.copy(repo / "herramientas/builds-calculadas" / f, destino / "builds" / f)
(destino / "motor/motor.mjs").write_bytes(leer("motor.js"))
for f in ("motor-dados.json", "itens.json", "classes.json", "skills.json", "monstros.json", "mapas.json", "builds.json", "tabelas.json"):
    (destino / "cliente-nuevo" / f).write_bytes(leer(f))

# Las builds de la app (las de la wiki con las calculadas en su lugar): id, nombre, camino, habilidades, fases y etapas.
juego = json.loads((repo / "nucleo/src/main/resources/roidle/nucleo/juego.json").read_text(encoding="utf-8"))
claves = ("id", "nombre", "camino", "habilidades", "fases", "etapas")
calculadas = {b["id"]: {k: b.get(k, []) for k in claves} for b in juego.get("buildsCalculadas", [])}
app = [calculadas.pop(b["id"], None) or {"id": b["id"], "nombre": b.get("nome", ""), "camino": b["caminho"], "habilidades": b["skills"],
                                         "fases": b["fases"], "etapas": []} for b in juego["builds"]]
app += list(calculadas.values())
(destino / "builds/builds-de-la-app.json").write_text(json.dumps(app, ensure_ascii=False), encoding="utf-8")

shutil.copytree(aqui, destino / "trans", ignore=shutil.ignore_patterns("preparar.py", "__pycache__"))
print(f"Listo: {destino} ({len(app)} builds de la app). Ahora: cd {destino}/trans && node disenar.mjs && node validar.mjs salida/trascendidas.json")
