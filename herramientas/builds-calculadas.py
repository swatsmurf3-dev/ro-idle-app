#!/usr/bin/env python3
"""Agrega a nucleo/src/main/resources/roidle/nucleo/juego.json las builds calculadas con el motor de combate del juego.

Uso:
    python3 herramientas/builds-calculadas.py CARPETA

CARPETA trae un JSON por grupo de clases (caballero.json, cruzado.json…), cada uno {"grupo", "builds": [...]}, ya validado
con validar.mjs (atributos que caben en los puntos de cada nivel y nunca bajan, habilidades del árbol de la clase en un
orden posible con sus prerrequisitos y puntos, equipo usable por la clase en cada fase y ranura, cartas en su ranura).
Cada build: id, nombre, camino, resumen, fases [[desde, hasta, STR, AGI, VIT, INT, DEX, LUK]], habilidades
[[id, nivel, nombre, código]], etapas [[id, nivel]], equipo [{nombre, desde, hasta, piezas [[ranura, objeto, [alternativas],
porqué]], cartas [[ranura, carta, porqué]]}], cuidados, porque y calculos (los números del motor).

Guarda juego.json › buildsCalculadas: las mismas builds, con los cálculos ya en palabras. La app reemplaza las de su mismo id
y agrega las nuevas junto a las de su clase. Se puede correr las veces que haga falta (reemplaza la lista entera).
"""
import json
import pathlib
import sys

if len(sys.argv) != 2:
    sys.exit(__doc__)
carpeta = pathlib.Path(sys.argv[1])
destino = pathlib.Path(__file__).resolve().parent.parent / "nucleo/src/main/resources/roidle/nucleo/juego.json"
juego = json.loads(destino.read_text(encoding="utf-8"))


def miles(x):
    if x is None:
        return None
    if isinstance(x, (int, float)):
        return f"{x:,.0f}".replace(",", ".") if abs(x) >= 100 else (f"{x:.1f}".rstrip("0").rstrip(".").replace(".", ","))
    return str(x)


def calculo_en_palabras(c):
    if isinstance(c, str):
        return c
    partes = [f"Nv {c.get('nivel')}", str(c.get("objetivo", ""))]
    for clave, rotulo in (("skill", None), ("arma", None)):
        if c.get(clave):
            partes.append(str(c[clave]))
    for clave, rotulo in (("danoPorUso", "por uso"), ("dano", "de daño"), ("dps", "de daño por segundo"),
                          ("abatesPorMinuto", "abates por minuto"), ("curaPorSegundo", "de cura por segundo")):
        if c.get(clave) is not None:
            partes.append(f"{miles(c[clave])} {rotulo}")
    if c.get("notas"):
        partes.append(str(c["notas"]))
    return " · ".join(p for p in partes if p)


builds, ids = [], set()
for archivo in sorted(carpeta.glob("*.json")):
    doc = json.loads(archivo.read_text(encoding="utf-8"))
    for b in doc.get("builds", []):
        if b["id"] in ids:
            sys.exit(f"{archivo.name}: id repetido entre grupos: {b['id']}")
        if b["id"] == "justiceiro-rifle":
            sys.exit(f"{archivo.name}: justiceiro-rifle no se reemplaza")
        ids.add(b["id"])
        builds.append({
            "id": b["id"], "nombre": b["nombre"], "camino": b["camino"], "resumen": b.get("resumen", ""),
            "fases": b["fases"], "habilidades": b["habilidades"], "etapas": b.get("etapas", []),
            "equipo": [{"nombre": f["nombre"], "desde": f["desde"], "hasta": f["hasta"], "piezas": f["piezas"], "cartas": f.get("cartas", [])}
                       for f in b["equipo"]],
            "cuidados": b.get("cuidados", []), "porque": b.get("porque", []),
            "calculos": [calculo_en_palabras(c) for c in b.get("calculos", [])],
        })

juego["buildsCalculadas"] = builds
destino.write_text(json.dumps(juego, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
print(f"Builds calculadas: {len(builds)} ({', '.join(sorted(ids))}).")
