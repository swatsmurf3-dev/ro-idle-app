#!/usr/bin/env python3
"""Corrige en nucleo/src/main/resources/roidle/nucleo/juego.json el peso de cada objeto con el del motor del juego.

Uso:
    python3 herramientas/pesos-del-motor.py RUTA/motor-dados.json   (o .json.gz, el de la copia del cliente)

El catálogo de la wiki (de donde sale juego.json con armar-juego.py) trae pesos distintos al motor del juego en unos 50
objetos: las flechas y balas pesan 2 (el motor dice 1), las esferas y shurikens 5, los kunai 20, la Garleta y el Scell
10, y las pociones de la cuenta 50. Con esos pesos la app compraba la mitad de munición y creía vendible lo que no
liberaba peso. El motor (la calculadora del propio juego, motor-dados.json del cliente web) manda. Correr después de
armar-juego.py; se puede correr las veces que haga falta.
"""
import gzip
import json
import pathlib
import sys

if len(sys.argv) != 2:
    sys.exit(__doc__)
destino = pathlib.Path(__file__).resolve().parent.parent / "nucleo/src/main/resources/roidle/nucleo/juego.json"
juego = json.loads(destino.read_text(encoding="utf-8"))
ruta = pathlib.Path(sys.argv[1])
motor = json.loads(gzip.decompress(ruta.read_bytes()).decode("utf-8") if ruta.suffix == ".gz" else ruta.read_text(encoding="utf-8"))

pesos = {}


def recorrer(o):
    if isinstance(o, dict):
        if "aegisName" in o and isinstance(o.get("id"), int) and isinstance(o.get("weight"), int):
            pesos.setdefault(o["id"], o["weight"])
        for v in o.values():
            recorrer(v)
    elif isinstance(o, list):
        for v in o:
            recorrer(v)


recorrer(motor)
cambios = []
for obj in juego["objetos"]:
    # [id, nombre, nombrePt, tipo, dondeCae, ventaNpc, equipo, tiendas, precioCompra, peso, ...]
    p = pesos.get(obj[0])
    if p is not None and len(obj) > 9 and obj[9] != p:
        cambios.append(f"{obj[0]} {obj[1]}: {obj[9]} → {p}")
        obj[9] = p
destino.write_text(json.dumps(juego, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
print(f"{len(cambios)} pesos corregidos con el motor del juego.")
for c in cambios:
    print("  " + c)
