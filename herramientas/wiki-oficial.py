#!/usr/bin/env python3
"""Corrige nucleo/src/main/resources/roidle/nucleo/juego.json con la wiki oficial del juego.

Uso:
    python3 herramientas/wiki-oficial.py CARPETA

CARPETA trae los JSON que sirve el propio juego en https://play.roclassicidle.com.br/ragidle/wiki/
(monstros.json, mapas.json, skills.json, itens.json; el manifiesto dice la revisión y la versión del contenido).

juego.json se arma con herramientas/armar-juego.py desde un volcado de la comunidad, que lee números de textos y se
equivoca en varios (el ATK con separador de miles «1.145 ~ 1.585» quedaba 1–585; los % «1.000%» quedaban en 1 %).
Los JSON oficiales traen los mismos datos ya en números. Este paso:
  · monstruos: corrige nivel, HP, ATK, DEF, atributos, EXP e intervalo de los que ya están y agrega los que faltan;
  · mapas: agrega los mapas de caza que faltan, con su población;
  · objetos: agrega los que sueltan esos monstruos y la app no tenía (para valorar su botín y no vender equipo);
  · habilidades: rehace la tabla de ataques con el % y los golpes por nivel, el SP y el lanzamiento oficiales.
Si en CARPETA están además los archivos de la calculadora del juego (motor-dados.json y motor.js, el motor de combate
del propio servidor), toma de ahí lo que la wiki no publica: la espera tras usar cada habilidad, su recarga, y la tabla
de balance del juego (cuánto más o menos pega cada habilidad según la clase: Crux Divinum ×2 con Cruzado, Golpe
Fulminante ×1,75 con Caballero…).
No toca builds, tiendas, traducción ni tablas de combate. Se puede correr las veces que haga falta.
"""
import json
import pathlib
import re
import sys

sys.path.insert(0, str(pathlib.Path(__file__).parent))
from traductor import traducir  # noqa: E402

if len(sys.argv) != 2:
    sys.exit(__doc__)
carpeta = pathlib.Path(sys.argv[1])
destino = pathlib.Path(__file__).resolve().parent.parent / "nucleo/src/main/resources/roidle/nucleo/juego.json"
juego = json.loads(destino.read_text(encoding="utf-8"))


def leer(nombre, clave):
    return json.loads((carpeta / nombre).read_text(encoding="utf-8"))[clave]


o_monstruos = leer("monstros.json", "monstros")
o_mapas = leer("mapas.json", "mapas")
o_skills = leer("skills.json", "skills")
o_itens = leer("itens.json", "itens")

ELEM = {"Neutro": 0, "Água": 1, "Terra": 2, "Fogo": 3, "Vento": 4, "Veneno": 5, "Sagrado": 6, "Sombrio": 7, "Fantasma": 8, "Maldito": 9, "Morto-vivo": 9}
TAM = {"Pequeno": 0, "Médio": 1, "Grande": 2}
RAZA = {"Amorfo": "Formless", "Bruto": "Brute", "Humanoide": "Demihuman", "Demônio": "Demon", "Inseto": "Insect",
        "Morto-vivo": "Undead", "Planta": "Plant", "Peixe": "Fish", "Dragão": "Dragon", "Anjo": "Angel"}
ARMA = {"Espada 1M": "1hSword", "Espada 2M": "2hSword", "Adaga": "Dagger", "Katar": "Katar", "Machado 1M": "1hAxe", "Machado 2M": "2hAxe",
        "Lança 1M": "1hSpear", "Lança 2M": "2hSpear", "Cajado 2M": "2hStaff", "Cajado": "Staff", "Maça": "Mace", "Maça 2M": "2hMace", "Livro": "Book",
        "Arco": "Bow", "Soqueira": "Knuckle", "Instrumento": "Musical", "Chicote": "Whip", "Revólver": "Revolver", "Rifle": "Rifle",
        "Espingarda": "Shotgun", "Metralhadora": "Gatling", "Lança-granadas": "Grenade", "Shuriken Huuma": "Huuma"}
MASCARA = {"escudo": 32, "meio": 512, "topo": 256, "baixo": 1, "armadura": 16, "calcado": 64, "capa": 4, "acessorio": 136}
CLASE = {"Supernovice": "SuperNovice", "Bard": "BardDancer", "Dancer": "BardDancer", "Star_Gladiator": "StarGladiator", "Soul_Linker": "SoulLinker"}

cambios = []

# ── Lo que solo trae el motor de la calculadora (opcional) ──────────────────────────────────────
tabla_motor = {}
if (carpeta / "motor-dados.json").exists():
    tabla_motor = {h["nome"]: h for h in json.loads((carpeta / "motor-dados.json").read_text(encoding="utf-8"))["tabelas"]["habilidades"]}


def del_motor(nombre, campo, i):
    """El valor de [campo] de la habilidad [nombre] en el nivel de índice [i] (None si el motor no la trae)."""
    c = (tabla_motor.get(nombre) or {}).get(campo)
    if not isinstance(c, dict):
        return None
    if c.get("uniforme"):
        return c.get("valorUnico")
    pn = c.get("porNivel") or []
    return pn[i] if i < len(pn) else (pn[-1] if pn else None)


def objeto_js(texto, patron):
    """El objeto literal de JS que empieza donde casa [patron] (el nombre de la variable cambia en cada versión)."""
    m = re.search(patron, texto)
    if not m:
        return {}
    i = texto.index("{", m.start())
    nivel, j = 0, i
    while True:
        nivel += {"{": 1, "}": -1}.get(texto[j], 0)
        if nivel == 0:
            break
        j += 1
    return json.loads(re.sub(r'([{,])([A-Za-z_][A-Za-z0-9_]*):', r'\1"\2":', texto[i:j + 1]))


# Balance del juego: % del daño final de cada habilidad, en general ("*") y para cada clase (la clase manda).
balance = {}
if (carpeta / "motor.js").exists():
    js = (carpeta / "motor.js").read_text(encoding="utf-8")
    for nombre, pct in objeto_js(js, r'=\{MG_SOULSTRIKE:\d').items():
        balance.setdefault(nombre, {})["*"] = pct
    for nombre, clases in objeto_js(js, r'=\{MG_SOULSTRIKE:\{').items():
        balance.setdefault(nombre, {}).update(clases)
# Golpes que da de verdad (medido con el motor) donde la wiki dice otra cosa: Golpe de Boliche pega dos veces.
GOLPES_REALES = {"KN_BOWLINGBASH": 2}

# ── Monstruos ───────────────────────────────────────────────────────────────────────────────────
monstruos = juego["monstruos"]
corregidos, nuevos = 0, 0
for m in o_monstruos:
    k = str(m["id"])
    a = m["atributos"]
    numeros = [m["nivel"], m["hp"], m["atk"][0], m["atk"][1], m["def"], m["mdef"], a["for"], a["agi"], a["vit"], a["int"], a["des"], a["sor"]]
    if k in monstruos:
        v = monstruos[k]
        antes = list(v)
        v[2:14] = numeros
        v[15] = m["elementoNivel"]
        v[18], v[19] = m["exp"]["base"], m["exp"]["classe"]
        v[20] = m["intervaloDeAtaque"] or v[20]
        v[21] = 1 if m["agressivo"] else 0
        if v != antes:
            corregidos += 1
    else:
        drops = [[d["item"], max(1, round(d["chance"]))] for d in m.get("drops", []) if d.get("chance")]
        drops += [[d["item"], 1] for d in m.get("drops", []) if not d.get("chance") and d.get("categoria") == "carta"]
        comportamiento = m.get("comportamento") or []
        monstruos[k] = [traducir(m["nome"]), m["nome"], *numeros, ELEM.get(m["elemento"], 0), m["elementoNivel"], TAM.get(m["tamanho"], 1),
                        RAZA.get(m["raca"], ""), m["exp"]["base"], m["exp"]["classe"], m["intervaloDeAtaque"] or 1500,
                        1 if m["agressivo"] else 0, 0 if m["tipo"] == "comum" else 1,
                        1 if m["agressivo"] or "Ataca quando atacado" in comportamiento else 0, drops]
        nuevos += 1
cambios.append(f"monstruos: {corregidos} corregidos, {nuevos} nuevos ({len(monstruos)} en total)")

# ── Objetos que faltan (los que sueltan los monstruos) ──────────────────────────────────────────
objetos = juego["objetos"]
tengo = {o[0] for o in objetos}
por_item = {i["id"]: i for i in o_itens}
necesarios = {d["item"] for m in o_monstruos for d in m.get("drops", [])} - tengo
agregados = 0
for iid in sorted(necesarios):
    i = por_item.get(iid)
    if not i:
        continue
    equipo = 0
    if i["slotChave"] == "arma":
        equipo = ["Weapon", i.get("nivelArma") or 1, 1 if i.get("refinavel") else 0, i.get("atk") or 0, 0, ARMA.get(i.get("subtipo"), ""),
                  34 if i.get("duasMaos") else 2, [CLASE.get(c, c) for c in i.get("classesChave") or []], i.get("encaixes") or 0, i.get("nivelMin") or 0,
                  {"Masculino": "M", "Feminino": "F"}.get(i.get("genero"), "")]
    elif i["slotChave"] in MASCARA:
        equipo = ["Armor", 1, 1 if i.get("refinavel") else 0, 0, i.get("def") or 0, "", MASCARA[i["slotChave"]],
                  [CLASE.get(c, c) for c in i.get("classesChave") or []], i.get("encaixes") or 0, i.get("nivelMin") or 0,
                  {"Masculino": "M", "Feminino": "F"}.get(i.get("genero"), "")]
    precio = i.get("preco") or {}
    # [id, nombre, nombre en portugués, tipo, dónde cae (lo rehace el Codex del servidor), venta al NPC, equipo, tiendas, compra, peso ×10]
    objetos.append([iid, traducir(i["nome"]), i["nome"], traducir(i.get("tipo") or ""), [], precio.get("venda") or 0, equipo, [],
                    precio.get("compra") or 0, (i.get("peso") or 0) * 10])
    agregados += 1
cambios.append(f"objetos: {agregados} nuevos ({len(objetos)} en total)")

# ── Mapas de caza que faltan ────────────────────────────────────────────────────────────────────
mapas = juego["mapas"]
venta = {o[0]: o[5] for o in objetos}
mapas_nuevos = 0
for mp in o_mapas:
    if mp["tipo"] != "caca" or mp["id"] in mapas or not mp.get("monstros"):
        continue
    poblacion = [(x["mob"], x["quantidade"]) for x in mp["monstros"] if x.get("quantidade")]
    comunes = [(i, c) for i, c in poblacion if not monstruos[str(i)][22]]
    total = sum(c for _, c in poblacion) or 1
    tc = sum(c for _, c in comunes) or 1
    hp = sum(monstruos[str(i)][3] * c for i, c in comunes) / tc
    zeny = sum(100 * (c / total) * (ch / 10000) * venta.get(item, 0) for i, c in poblacion for item, ch in monstruos[str(i)][24] if ch > 1)
    sp = [[i, c] for i, c in poblacion]
    if mp.get("mvp") and isinstance(mp["mvp"], dict) and mp["mvp"].get("mob") and str(mp["mvp"]["mob"]) in monstruos:
        sp.append([mp["mvp"]["mob"], 1])
    mapas[mp["id"]] = {"n": traducir(mp["rotulo"]), "hp": round(hp), "zn": round(zeny), "ab": mp.get("nivelQueAbre"), "sp": sp}
    mapas_nuevos += 1
cambios.append(f"mapas: {mapas_nuevos} nuevos ({len(mapas)} en total)")

# ── Habilidades de ataque ───────────────────────────────────────────────────────────────────────
habilidades = juego["habilidades"]
rehechas, agregadas = 0, 0


def de_nivel(lista, i):
    return (lista[i] if i < len(lista) else lista[-1]) if lista else 0


for s in o_skills:
    d = s.get("dano")
    if not d or d.get("tipo") not in ("fisico", "magico") or not s.get("doJogador"):
        continue
    por_nivel = sorted(d.get("porNivel") or [], key=lambda x: x["nivel"])
    if not por_nivel or any(n.get("razao") is None for n in por_nivel):
        continue
    k = str(s["num"])
    viejo = habilidades.get(k)
    filas_viejas = viejo[5] if viejo else []
    pn = s["porNivel"]
    # «no fim, ×0,85 (ajuste deste jogo)»: un ajuste final propio del juego que no va en la % de cada nivel.
    ajuste = re.search(r"no fim, ×([\d,]+) \(ajuste deste jogo\)", (s.get("formula") or "") + " " + (d.get("formulaTexto") or ""))
    ajuste = float(ajuste.group(1).replace(",", ".")) if ajuste else 1.0
    filas = []
    for i, n in enumerate(por_nivel):
        golpes = GOLPES_REALES.get(s["id"], n.get("golpes") or 1)
        en_pantalla = bool(n.get("golpesNaTela"))
        total = n["razao"] / 100 * (1 if en_pantalla or golpes <= 1 else golpes) * ajuste
        v = filas_viejas[i] if i < len(filas_viejas) else (filas_viejas[-1] if filas_viejas else None)
        # [SP, daño total (× tu golpe o × MATK), golpes (negativo = un solo daño partido en pantalla), lanzamiento ms,
        #  lanzamiento fijo ms, espera tras usarla ms, recarga ms, precisión extra]. Lo que la wiki oficial no publica
        #  (fijo, espera y precisión) se conserva de lo que ya había.
        def tiempo(campo, si_no):
            x = del_motor(s["id"], campo, i)
            return si_no if x is None else x
        filas.append([de_nivel(pn["sp"], i), round(total, 3), -golpes if en_pantalla else golpes,
                      tiempo("tempoConjuracao", de_nivel(pn["conjuracao"], i)), tiempo("tempoConjuracaoFixo", v[4] if v else 0),
                      tiempo("atrasoDeAcao", v[5] if v else 0), tiempo("recarga", de_nivel(pn["recarga"], i)), v[7] if v else 0])
    elemento = ELEM.get(d.get("elemento"), ELEM.get(s.get("elemento"), -1))
    area = 1 if d.get("area") or any(n.get("area") for n in por_nivel) else 0
    nueva = [viejo[0] if viejo else traducir(s["nome"]), s["id"], "M" if d["tipo"] == "magico" else "F", area, elemento, filas]
    # Golpes según el tamaño del monstruo (Perforar: pequeño 1, mediano 2, grande 3): el total de arriba es con el mediano.
    gpt = por_nivel[0].get("golpesPorTamanho")
    nueva.append([gpt.get("Pequeno", 1), gpt.get("Médio", 1), gpt.get("Grande", 1)] if gpt else 0)
    # Balance del juego por clase ({"*": 120, "Wizard": 125}); vacío = 100 % para todos.
    nueva.append(balance.get(s["id"], {}))
    if viejo is None:
        agregadas += 1
    elif viejo != nueva:
        rehechas += 1
    habilidades[k] = nueva
cambios.append(f"habilidades: {rehechas} corregidas, {agregadas} nuevas ({len(habilidades)} en total)"
               + (f" · tiempos del motor: {len(tabla_motor)}" if tabla_motor else " · sin motor-dados.json: la espera queda como estaba")
               + (f" · balance por clase: {len(balance)}" if balance else " · sin motor.js: sin balance por clase"))

# Las pasivas (funcionan siempre, no se configuran): para decirlo en pantalla en vez de «sin uso en el bot».
if tabla_motor:
    juego["pasivas"] = sorted(h["id"] for h in tabla_motor.values() if h.get("tipoAlvo") == "Passive")
    cambios.append(f"pasivas: {len(juego['pasivas'])}")

destino.write_text(json.dumps(juego, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
print("\n".join(cambios))
print(f"→ {destino} ({destino.stat().st_size // 1024} KB)")
