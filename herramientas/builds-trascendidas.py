#!/usr/bin/env python3
"""Agrega a nucleo/src/main/resources/roidle/nucleo/juego.json la parte trascendida de las builds (v1.239).

Uso:
    python3 herramientas/builds-trascendidas.py CARPETA

CARPETA trae uno o más JSON {"grupo", "builds": [...]} ya validados con builds-trascendidas/validar.mjs (0 errores). Cada build:
id (el de su build base), clase (la 2ª trascendida: Lord_Knight, Paladin…), camino, nombre, resumen, fases
[[desde, hasta, STR, AGI, VIT, INT, DEX, LUK]], habilidades [[id, nivel, nombre, código]], etapas [[id, nivel]], porque, cuidados y
calculos (en palabras). Ver builds-trascendidas/LEEME.md.

Guarda juego.json › buildsTrascendidas (reemplaza la lista entera). La app la engancha a la build base de su mismo id y la sigue
cuando el personaje ya renació; el equipo y las cartas son los de la base.
"""
import json
import pathlib
import sys

if len(sys.argv) != 2:
    sys.exit(__doc__)
carpeta = pathlib.Path(sys.argv[1])
destino = pathlib.Path(__file__).resolve().parent.parent / "nucleo/src/main/resources/roidle/nucleo/juego.json"
juego = json.loads(destino.read_text(encoding="utf-8"))
# Las builds que hay en la app (las de la wiki y las calculadas): cada parte trascendida necesita la suya.
base = {b["id"]: b.get("caminho") for b in juego.get("builds", [])}
base.update({b["id"]: b.get("camino") for b in juego.get("buildsCalculadas", [])})
TRASCENDIDA_DE = {"Lord_Knight": "Knight", "Paladin": "Crusader", "High_Priest": "Priest", "Sniper": "Hunter", "High_Wizard": "Wizard",
                  "Whitesmith": "Blacksmith", "Assassin_Cross": "Assassin", "Stalker": "Rogue", "Champion": "Monk", "Professor": "Sage",
                  "Creator": "Alchemist", "Clown": "Bard", "Gypsy": "Dancer"}

builds, ids = [], set()
for archivo in sorted(carpeta.glob("*.json")):
    doc = json.loads(archivo.read_text(encoding="utf-8"))
    if "builds" not in doc:
        continue
    for b in doc["builds"]:
        i = b["id"]
        if i in ids:
            sys.exit(f"{archivo.name}: id repetido: {i}")
        if i not in base:
            sys.exit(f"{archivo.name}: {i} no es una build de la app")
        if TRASCENDIDA_DE.get(b["clase"]) != (base[i] or [None])[-1]:
            sys.exit(f"{archivo.name}: {i} termina en {(base[i] or ['?'])[-1]} y su parte trascendida es de {b['clase']}")
        if any(not isinstance(c, str) for c in b.get("calculos", [])):
            sys.exit(f"{archivo.name}: {i}: los cálculos van en palabras")
        ids.add(i)
        builds.append({
            "id": i, "clase": b["clase"], "camino": b["camino"], "nombre": b["nombre"], "resumen": b.get("resumen", ""),
            "fases": b["fases"], "habilidades": b["habilidades"], "etapas": b.get("etapas", []),
            "cuidados": b.get("cuidados", []), "porque": b.get("porque", []), "calculos": b.get("calculos", []),
        })

juego["buildsTrascendidas"] = builds
destino.write_text(json.dumps(juego, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
print(f"Builds trascendidas: {len(builds)} ({', '.join(sorted(ids))}).")
