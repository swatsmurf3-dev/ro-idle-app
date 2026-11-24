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


CARTA_PCT = 0.01  # % por abate, estimado (la wiki no publica la tasa de las cartas)
drops, poblacion = {}, defaultdict(list)
for e in E:
    if e["type"] != "monsters":
        continue
    lista = []
    for fila in (tabla(e, "Drops") or {}).get("rows", []):
        if isinstance(fila[0], dict):
            txt = str(fila[1])
            es_carta = str(fila[2] if len(fila) > 2 else "").lower().startswith("carta") or str(fila[0].get("text", "")).startswith("Carta")
            if "lend" in txt.lower():
                # Las cartas salen como «drop lendário» sin porcentaje: se estima la tasa pre-renovación (0,01 %).
                lista.append((fila[0]["id"], CARTA_PCT if es_carta else None))
            else:
                lista.append((fila[0]["id"], numero(txt)))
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
                if p is CARTA_PCT:
                    r[2] = "estimado"
                else:
                    zeny += v * venta.get(it, 0)
    e = por_id.get(mp, {})
    mapas[mapa_juego(mp)] = {"n": traducir(e.get("title", mapa_juego(mp))), "hp": round(hp), "zn": round(zeny),
                            "ab": numero(hecho(e, "Nível que libera o mapa"))}
    for it, (por100, parte, leg) in por_item.items():
        fuentes[it].append([mapa_juego(mp), round(por100, 4), round(parte, 1), 2 if leg == "estimado" else (1 if leg and not por100 else 0)])

def tiendas(e):
    """Nombres de las tiendas/NPC que lo venden (relaciones shop- y npc- de la wiki)."""
    out = []
    for r in e.get("relations") or []:
        rid = r.get("id", "")
        if rid.startswith(("shop-", "npc-")) and rid in por_id:
            t = por_id[rid]
            out.append(traducir(t.get("title", "")) + (" · " + traducir(t.get("subtitle", "")) if t.get("subtitle") else ""))
    return sorted(set(out))[:6]


objetos = []
for e in E:
    if e["type"] != "items":
        continue
    lista = sorted(fuentes.get(e["id"], []), key=lambda r: (-r[1], -r[2]))[:10]
    c = e.get("catalog") or {}
    equipo = 0
    if c.get("type") in ("Weapon", "Armor"):
        nivel = c.get("weaponLevel") if c.get("type") == "Weapon" else (c.get("armorLevel") or 1)
        # [tipo, nivel de arma/armadura, refinable, ATK, DEF, tipo de arma, dónde va (máscara del juego),
        #  clases que lo usan, huecos para cartas, nivel mínimo, género]
        equipo = [c["type"], nivel or 1, 1 if c.get("refineable") else 0, c.get("attack") or 0, c.get("defense") or 0, c.get("weaponType") or "",
                  c.get("locationMask") or 0, c.get("jobs") or [], c.get("slots") or 0, c.get("equipLevelMin") or 0,
                  {"Male": "M", "Female": "F"}.get(c.get("gender"), "")]
    objetos.append([item_num(e["id"]), traducir(e["title"]), e["title"],
                    traducir(str((e.get("filters") or {}).get("tipo", ""))), lista, venta.get(e["id"], 0),
                    equipo, tiendas(e), c.get("buy") or 0, c.get("weight") or 0])

# Refino: la tabla del servidor (tools.refine) y sus reglas; los materiales por su nombre aegis.
reglas = dump["tools"]["refineRules"]
aegis = {(x.get("catalog") or {}).get("aegisName"): item_num(x["id"]) for x in E if x["type"] == "items" and (x.get("catalog") or {}).get("aegisName")}
tabla = {}
for g in dump["tools"]["refine"]:
    for ni in g.get("niveisItem", []):
        filas = []
        for r in ni.get("refinos", []):
            normal = next((ch for ch in r.get("chances", []) if ch.get("tipo") == "Normal"), None)
            if normal:
                filas.append([r["nivel"], normal["taxa"], normal["preco"], aegis.get(normal["material"], 0), normal.get("niveisPerdidosNaFalha", 0)])
        tabla[f'{g["grupo"]}:{ni["nivelItem"]}'] = filas
refino = {
    "tabla": tabla,
    "teto": reglas.get("teto", 10),
    "seguro": {f'{x["grupo"]}:{x["nivelItem"]}': x["ate"] for x in reglas.get("garantidos", [])},
    "regresion": {str(x["alvo"]): x["chance"] for x in reglas.get("regressao", [])},
    "dobles": [aegis.get(m, 0) for m in reglas.get("materiaisEmDobro", [])],
    "refinador": reglas.get("refinador"),
    # minerio bruto → refinado (5 por 1 con el NPC del juego)
    "brutos": {str(aegis.get("Oridecon", 984)): aegis.get("Oridecon_Stone", 756), str(aegis.get("Elunium", 985)): aegis.get("Elunium_Stone", 757)},
}

# Builds: el repo de la wiki las define en app/builds-all.js (con app/db.js). Se cargan en Node.
repo = pathlib.Path(sys.argv[1]).resolve().parent.parent
import subprocess  # noqa: E402
js = r"""
global.window = {};
require(process.argv[1] + '/app/db.js'); require(process.argv[1] + '/app/builds-all.js');
const cod = {}; for (const [id, s] of Object.entries(window.DB.skills)) cod[s.code] = { id: +id, n: s.n };
const out = window.BUILDS.map(b => ({
  id: b.id, nome: b.nome, caminho: b.caminho, resumo: b.resumo || '',
  fases: b.fases.map(f => { const m = String(f.nv).match(/(\d+)\D+(\d+)/); return [m ? +m[1] : 1, m ? +m[2] : 99, f.stats.str, f.stats.agi, f.stats.vit, f.stats.int, f.stats.dex, f.stats.luk]; }),
  skills: b.skills.filter(s => cod[s[0]]).map(s => [cod[s[0]].id, s[1], cod[s[0]].n, s[0]]),
  equip: (b.equip || []).map(e => [e.fase || '', (e.itens || []).filter(x => Number.isInteger(x)), e.porque || '']),
  cartas: (b.cartas || []).map(c => [c[0], c[1] || '', c[2] || '']),
  cuidados: b.cuidados || [], porque: b.porque || [], tags: b.tags || [],
}));
process.stdout.write(JSON.stringify(out));
"""
builds = json.loads(subprocess.run(["node", "-e", js, str(repo)], capture_output=True, text=True, check=True).stdout)
for b in builds:
    b["nome"] = traducir(b["nome"])
    b["resumo"] = traducir(b["resumo"])
    b["skills"] = [[sid, nv, traducir(n), cod] for sid, nv, n, cod in b["skills"]]
    b["equip"] = [[traducir(f), ids, traducir(pq)] for f, ids, pq in b["equip"]]
    b["cartas"] = [[cid, traducir(ranura), traducir(pq)] for cid, ranura, pq in b["cartas"]]
    b["cuidados"] = [traducir(x) for x in b["cuidados"]]
    b["porque"] = [traducir(x) for x in b["porque"]]

destino = pathlib.Path(__file__).resolve().parent.parent / "nucleo/src/main/resources/roidle/nucleo/juego.json"
# ── Combate: stats de cada monstruo, quién aparece en cada mapa y las tablas del servidor ─────────────
ELEM = ["Neutral", "Water", "Earth", "Fire", "Wind", "Poison", "Holy", "Dark", "Ghost", "Undead"]
TAM = ["Small", "Medium", "Large"]
monstruos = {}
for e in E:
    if e["type"] != "monsters":
        continue
    c = e.get("catalog") or {}
    mid = int(hecho(e, "ID") or e["id"].split("-")[-1])
    atk = re.findall(r"\d+", str(hecho(e, "ATK") or "0"))
    at = {r[0]: r[1] for r in next((t for t in e.get("tables") or [] if t.get("title") == "Atributos"), {}).get("rows", [])}
    modos = c.get("modes") or []
    drops_m = [[d["itemId"], d.get("chance") or 0] for d in c.get("drops") or [] if d.get("chance")]
    drops_m += [[d["itemId"], 1] for d in c.get("drops") or [] if not d.get("chance") and d.get("categoria") == "carta"]  # 1/10000 estimado
    monstruos[str(mid)] = [
        traducir(e["title"]), e["title"], c.get("level") or numero(hecho(e, "Nível")) or 1, c.get("hp") or numero(hecho(e, "HP")) or 1,
        int(atk[0]) if atk else 0, int(atk[-1]) if atk else 0,
        numero(hecho(e, "DEF")) or 0, numero(hecho(e, "MDEF")) or 0,
        at.get("STR", 1), at.get("AGI", 1), at.get("VIT", 1), at.get("INT", 1), at.get("DEX", 1), at.get("LUK", 1),
        ELEM.index(c["element"]) if c.get("element") in ELEM else 0, c.get("elementLevel") or 1,
        TAM.index(c["size"]) if c.get("size") in TAM else 1, c.get("race") or "",
        c.get("baseExp") or 0, c.get("jobExp") or 0, numero(hecho(e, "Intervalo de ataque (ms)")) or 1500,
        1 if "Aggressive" in modos else 0, 1 if c.get("boss") or "Mvp" in modos else 0,
        1 if "CanAttack" in modos else 0, drops_m,
    ]
for mp, mobs in poblacion.items():
    k = mapa_juego(mp)
    if k in mapas:
        mapas[k]["sp"] = [[int(por_id[m].get("catalog", {}).get("id") or hecho(por_id[m], "ID") or m.split("-")[-1]), c] for m, c in mobs if c]
# ── Habilidades de ataque: números por nivel de la wiki (con los ajustes del servidor) ──────────────
def _por_nivel(campo, n):
    if not isinstance(campo, dict):
        return 0
    if campo.get("uniforme"):
        return campo.get("valorUnico") or 0
    l = campo.get("porNivel") or []
    return l[n - 1] if 0 < n <= len(l) else (l[-1] if l else 0)


def _pct_de(desc):
    """{nivel: (pct, extra_hits, hit_bonus)} desde «[Nv N]: 130% l 5%» y la cabecera «Nível l ATQ l Precisão»."""
    lineas = desc.splitlines()
    cab = next((l for l in lineas if l.strip().lower().startswith("nível") and " l " in l), None)
    cols = [c.strip().lower() for c in cab.split(" l ")] if cab else []
    i_atq = next((i for i, c in enumerate(cols) if "atq" in c), None)
    i_hit = next((i for i, c in enumerate(cols) if "precis" in c), None)
    out = {}
    for l in lineas:
        m = re.match(r"\s*\[Nv\.?\s*(\d+)\]:\s*(.*)", l)
        if not m:
            continue
        n = int(m.group(1)); vals = [v.strip() for v in m.group(2).split(" l ")]
        celda = vals[i_atq - 1] if i_atq and i_atq - 1 < len(vals) else None
        if celda is None and i_atq is None:
            continue
        pm = re.search(r"(\d+(?:[.,]\d+)?)\s*%", celda or "")
        if not pm:
            continue
        xm = re.search(r"x\s*(\d+)", celda)
        hit = 0
        if i_hit and i_hit - 1 < len(vals):
            hm = re.search(r"(\d+)\s*%", vals[i_hit - 1]); hit = int(hm.group(1)) if hm else 0
        # La wiki portuguesa usa punto como separador de miles: 1.000% = 1000%.
        bruto = pm.group(1)
        if re.fullmatch(r"\d{1,3}\.\d{3}", bruto):
            bruto = bruto.replace(".", "")
        out[n] = (float(bruto.replace(",", ".")), int(xm.group(1)) if xm else 0, hit)
    return out


habilidades = {}
for e in E:
    if e["type"] != "skills":
        continue
    c = e.get("catalog") or {}
    if c.get("tipoAlvo") not in ("Attack", "Ground", "Self") or c.get("tipo") not in ("Weapon", "Magic", "Misc"):
        continue
    desc = next((x.get("text", "") for x in e.get("sections") or [] if "Descri" in x.get("title", "")), "")
    pcts = _pct_de(desc)
    frase = re.search(r"(\d+)%\s+(?:de\s+dano|d[oa]\s+ATQM?)", desc)
    tabla_niv = (e.get("tables") or [{}])[0].get("rows", [])
    if not tabla_niv or (not pcts and not frase):
        continue
    elem = _por_nivel(c.get("elemento"), 1)
    niveles = []
    for fila in tabla_niv:
        n = int(fila[0])
        sp = numero(fila[1]) or 0
        golpes = int(numero(fila[3]) or 1)
        pct, xh, hit = pcts.get(n, (float(frase.group(1)), 0, 0) if frase else (0, 0, 0))
        if not pct:
            continue
        veces = xh or (golpes if golpes > 0 else 1)
        niveles.append([sp, round(pct / 100 * veces, 3), golpes, int(numero(fila[4]) or 0), int(numero(fila[5]) or 0), int(numero(fila[7]) or 0), int(numero(fila[6]) or 0), hit])
    if not niveles:
        continue
    if c.get("tipoAlvo") == "Self" and not re.search(r"ao redor|em volta|células", desc):
        continue  # buffs propios: no son ataque
    area = 1 if (_por_nivel(c.get("areaSplash"), 1) or 0) > 0 or c.get("tipoAlvo") in ("Ground", "Self") or "Splash" in (c.get("flagsDano") or []) else 0
    habilidades[str(c["id"])] = [traducir(e["title"]), c.get("nome", ""), "M" if c.get("tipo") == "Magic" else "F", area,
                                 ELEM.index(elem) if elem in ELEM else -1, niveles]

combate = {
    "elem": [[[t[atq].get(dfn, 100) for dfn in ELEM] for atq in ELEM] for t in dump["tools"]["elemental"]],
    "tam": {k: [v.get(t, 100) for t in TAM] for k, v in dump["tools"]["size"].items()},
    "stages": [[x["ateONivel"], x["taxa"]] for x in dump["tools"].get("expStages", [])],
}

# Tiendas de NPC con mapa, posición y precios (para el mandado de comprar y vender).
tiendas_npc = []
for e in E:
    if e["type"] != "economy" or (e.get("filters") or {}).get("tipo") != "Loja":
        continue
    f = dict((a, b) for a, b in e.get("facts") or [])
    mapa = next((r["id"][4:] for r in e.get("relations") or [] if r["id"].startswith("map-")), None)
    pos = re.findall(r"\d+", str(f.get("Posição", "")))
    if not mapa or len(pos) < 2:
        continue
    items = [[item_num(r[0]["id"]), numero(r[1]) or 0] for t in e.get("tables") or [] for r in t.get("rows", []) if isinstance(r[0], dict)]
    tiendas_npc.append({"id": e["id"], "nombre": traducir(e["title"]), "npc": f.get("NPC", ""), "mapa": mapa, "x": int(pos[0]), "y": int(pos[1]), "items": items})

# Materiales de mejora de equipo: lo que piden juntar las misiones del Uniforme del Eden (set-*) y de
# sombreros (cap-*), más forja del herrero y refino. La app no los vende si el jugador lo pide.
mejora = set([998, 999, 1000, 1002, 1003, 994, 995, 996, 997, 1010, 1011, 984, 985, 756, 757, 1001])
for e in E:
    if e["type"] != "quests" or not re.match(r"mission-(set|cap)-", e["id"]):
        continue
    for t in e.get("tables") or []:
        if t.get("title") != "Objetivos":
            continue
        for r in t.get("rows", []):
            if r and isinstance(r[0], dict) and r[0].get("id", "").startswith("item-"):
                mejora.add(item_num(r[0]["id"]))
materiales_mejora = sorted(mejora)
# Lo que pide juntar cualquier misión de la wiki (pruebas de clase, habilidades, Eden…).
para_misiones = set()
for e in E:
    if e["type"] != "quests":
        continue
    for t in e.get("tables") or []:
        for r in t.get("rows", []):
            if r and isinstance(r[0], dict) and r[0].get("id", "").startswith("item-") and "Coleta" in [str(x) for x in r]:
                para_misiones.add(item_num(r[0]["id"]))

import traductor as _t  # noqa: E402
traduccion = {"frases": _t.FRASES, "palabras": {**_t.PALABRAS}, "glosario": _t.GLOSARIO, "finales": _t.FINALES}

# EXP para pasar de cada nivel base al siguiente (la de Aprendiz/clases normales; índice = nivel).
curvas = {c["classe"]: c for c in dump["tools"]["curves"]}
exp_base = curvas["Novice"]["baseExpParaNivel"]
puntos_nivel = curvas["Novice"]["pontosPorNivel"][:100]

destino.write_text(json.dumps({"fecha": dump.get("generatedAt", ""), "mapas": mapas, "objetos": objetos, "builds": builds, "refino": refino,
                               "monstruos": monstruos, "combate": combate, "traduccion": traduccion, "habilidades": habilidades, "tiendas": tiendas_npc, "materialesMejora": materiales_mejora, "paraMisiones": sorted(para_misiones),
                               "expBase": exp_base, "puntosPorNivel": puntos_nivel},
                              ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
print(f"{len(mapas)} mapas · {len(objetos)} objetos · {len(builds)} builds · {destino.stat().st_size // 1024} KB → {destino}")
