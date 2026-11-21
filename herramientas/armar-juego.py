#!/usr/bin/env python3
"""Arma nucleo/src/main/resources/roidle/nucleo/juego.json con lo que la app necesita de la wiki.

Uso:
    python3 herramientas/armar-juego.py ruta/a/ro-wiki-dump.json

El volcado sale de github.com/Luscaswolf/Ragnarokwiki (data/ro-wiki-dump.json). Guarda:
  · mapas: nombre en español, HP promedio de sus monstruos comunes y zeny por cada 100 monstruos
    (botín vendido al NPC), por id de mapa del juego (prt_fild08…).
  · objetos: id, nombre en español y portugués, tipo, precio de venta al NPC y los mapas donde más cae, con cuántas veces
    cae por cada 100 monstruos derrotados ahí (según cuántos hay de cada uno). Las cartas
    («drop lendário») no tienen probabilidad publicada: van con -1 y la parte del mapa que la lleva.
"""
import json
import pathlib
import re
import sys
from collections import defaultdict

sys.path.insert(0, str(pathlib.Path(__file__).parent))
from traductor import traducir  # noqa: E402

dump = json.loads(pathlib.Path(sys.argv[1]).read_text(encoding="utf-8"))["WIKI_DATA"]
E = dump["entities"]
por_id = {e["id"]: e for e in E}


def numero(s):
    if isinstance(s, (int, float)):
        return s
    m = re.search(r"-?\d[\d.]*(?:,\d+)?", str(s))
    if not m:
        return None
    t = m.group(0)
    if "," in t:
        t = t.replace(".", "").replace(",", ".")
    elif re.fullmatch(r"\d{1,3}(\.\d{3})+", t):
        t = t.replace(".", "")
    try:
        return float(t) if "." in t else int(t)
    except ValueError:
        return None


def hecho(e, nombre):
    for a, b in e.get("facts") or []:
        if a == nombre:
            return b
    return None


def tabla(e, titulo):
    return next((t for t in e.get("tables") or [] if t.get("title") == titulo), None)


drops, poblacion = {}, defaultdict(list)
for e in E:
    if e["type"] != "monsters":
        continue
    lista = []
    for fila in (tabla(e, "Drops") or {}).get("rows", []):
        if isinstance(fila[0], dict):
            txt = str(fila[1])
            lista.append((fila[0]["id"], None if "lend" in txt.lower() else numero(txt)))
    drops[e["id"]] = lista
    for fila in (tabla(e, "Onde aparece") or {}).get("rows", []):
        if isinstance(fila[0], dict):
            poblacion[fila[0]["id"]].append((e["id"], numero(fila[1]) or 0))

venta = {e["id"]: numero(hecho(e, "Venda ao NPC (Zeny)")) or 0 for e in E if e["type"] == "items"}
mapa_juego = lambda mid: mid[len("map-"):]  # noqa: E731
item_num = lambda iid: int(iid[len("item-"):])  # noqa: E731

mapas = {}
fuentes = defaultdict(list)  # item → [(mapa, por100, parte, legendario)]
for mp, mobs in poblacion.items():
    tot = sum(c for _, c in mobs) or 1
    comunes = [(m, c) for m, c in mobs if not (por_id[m].get("catalog") or {}).get("boss")]
    tc = sum(c for _, c in comunes) or 1
    hp = sum(((por_id[m].get("catalog") or {}).get("hp") or 0) * c for m, c in comunes) / tc
    zeny, por_item = 0.0, defaultdict(lambda: [0.0, 0.0, False])
    for m, c in mobs:
        for it, p in drops.get(m, []):
            r = por_item[it]
            r[1] += 100 * c / tot
            if p is None:
                r[2] = True
            else:
                v = 100 * (c / tot) * (p / 100)
                r[0] += v
                zeny += v * venta.get(it, 0)
    e = por_id.get(mp, {})
    mapas[mapa_juego(mp)] = {"n": traducir(e.get("title", mapa_juego(mp))), "hp": round(hp), "zn": round(zeny),
                            "ab": numero(hecho(e, "Nível que libera o mapa"))}
    for it, (por100, parte, leg) in por_item.items():
        fuentes[it].append([mapa_juego(mp), round(por100, 3), round(parte, 1), 1 if leg and not por100 else 0])

objetos = []
for e in E:
    if e["type"] != "items":
        continue
    lista = sorted(fuentes.get(e["id"], []), key=lambda r: (-r[1], -r[2]))[:10]
    objetos.append([item_num(e["id"]), traducir(e["title"]), e["title"],
                    traducir(str((e.get("filters") or {}).get("tipo", ""))), lista, venta.get(e["id"], 0)])

destino = pathlib.Path(__file__).resolve().parent.parent / "nucleo/src/main/resources/roidle/nucleo/juego.json"
destino.write_text(json.dumps({"fecha": dump.get("generatedAt", ""), "mapas": mapas, "objetos": objetos},
                              ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
print(f"{len(mapas)} mapas · {len(objetos)} objetos · {destino.stat().st_size // 1024} KB → {destino}")
