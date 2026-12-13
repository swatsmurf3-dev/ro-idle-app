#!/usr/bin/env python3
"""Corrige nucleo/src/main/resources/roidle/nucleo/juego.json con la wiki oficial del juego.

Uso:
    python3 herramientas/wiki-oficial.py CARPETA

CARPETA trae los JSON que sirve el propio juego en https://play.roclassicidle.com.br/ragidle/wiki/
(monstros.json, mapas.json, skills.json, itens.json; el manifiesto dice la revisión y la versión del contenido), sueltos o
comprimidos (.gz): sirve la carpeta wiki/ de la copia del cliente tal cual (python3 herramientas/wiki-oficial.py /tmp/cliente/wiki).

juego.json se arma con herramientas/armar-juego.py desde un volcado de la comunidad, que lee números de textos y se
equivoca en varios (el ATK con separador de miles «1.145 ~ 1.585» quedaba 1–585; los % «1.000%» quedaban en 1 %).
Los JSON oficiales traen los mismos datos ya en números. Este paso:
  · monstruos: corrige nivel, HP, ATK, DEF, atributos, EXP e intervalo de los que ya están y agrega los que faltan;
  · mapas: agrega los mapas de caza que faltan, con su población;
  · objetos: agrega los que la app no tenía (todos los de la wiki: el botín, las comidas de la Culinária, cartas, balas…) y
    pone al día el precio de venta al NPC de los que ya estaban (las cartas a 0, el equipo de monstruo a 15 como mínimo);
  · tiendas: lo que vende cada NPC y a qué precio (fontes.lojas de los objetos), y las tiendas que faltaban;
  · habilidades: rehace la tabla de ataques con el % y los golpes por nivel, el SP y el lanzamiento oficiales.
Si en CARPETA están además los archivos de la calculadora del juego (motor-dados.json y motor.js, el motor de combate
del propio servidor), toma de ahí lo que la wiki no publica: la espera tras usar cada habilidad, su recarga, y la tabla
de balance del juego (cuánto más o menos pega cada habilidad según la clase: Crux Divinum ×2 con Cruzado, Golpe
Fulminante ×1,75 con Caballero…).
No toca builds, traducción ni tablas de combate. Se puede correr las veces que haga falta.
"""
import gzip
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


def texto(nombre):
    """El archivo [nombre] de CARPETA, suelto o comprimido (.gz, como en la copia del cliente); None si no está."""
    if (carpeta / nombre).exists():
        return (carpeta / nombre).read_text(encoding="utf-8")
    if (carpeta / f"{nombre}.gz").exists():
        return gzip.decompress((carpeta / f"{nombre}.gz").read_bytes()).decode("utf-8")
    return None


def leer(nombre, clave):
    return json.loads(texto(nombre))[clave]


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
if texto("motor-dados.json") is not None:
    tabla_motor = {h["nome"]: h for h in json.loads(texto("motor-dados.json"))["tabelas"]["habilidades"]}


def del_motor(nombre, campo, i):
    """El valor de [campo] de la habilidad [nombre] en el nivel de índice [i] (None si el motor no la trae)."""
    c = (tabla_motor.get(nombre) or {}).get(campo)
    if not isinstance(c, dict):
        return None
    if c.get("uniforme"):
        return c.get("valorUnico")
    pn = c.get("porNivel") or []
    return pn[i] if i < len(pn) else (pn[-1] if pn else None)


class _LectorJS:
    """Lee las declaraciones «var a={…},b=a,c={X:a.X,...b}» del JS minificado del motor y resuelve sus referencias.

    Entiende objetos literales (claves sueltas o entre comillas), números, textos, «...otra» (copia las claves de otra
    tabla), «otra» y «otra.Clave». Los nombres cambian en cada versión del motor; solo importa cómo se arman."""

    def __init__(self, texto, i):
        self.t, self.i, self.vars, self.donde = texto, i, {}, {}

    def _blanco(self):
        while self.i < len(self.t) and self.t[self.i] in " \n\r\t":
            self.i += 1

    def _ver(self, c):
        self._blanco()
        return self.t.startswith(c, self.i)

    def _tomar(self, c):
        if not self._ver(c):
            raise ValueError(f"se esperaba {c!r} en {self.i}: {self.t[self.i:self.i + 40]!r}")
        self.i += len(c)

    def _nombre(self):
        self._blanco()
        m = re.compile(r"[A-Za-z_$][A-Za-z0-9_$]*").match(self.t, self.i)
        if not m:
            raise ValueError(f"se esperaba un nombre en {self.i}: {self.t[self.i:self.i + 40]!r}")
        self.i = m.end()
        return m.group()

    def valor(self):
        self._blanco()
        c = self.t[self.i]
        if c == "{":
            return self._objeto()
        if c in "\"'":
            fin = self.t.index(c, self.i + 1)
            v, self.i = self.t[self.i + 1:fin], fin + 1
            return v
        m = re.compile(r"-?\d+(\.\d+)?").match(self.t, self.i)
        if m:
            self.i = m.end()
            return float(m.group()) if m.group(1) else int(m.group())
        v = self.vars[self._nombre()]
        while self._ver("."):
            self._tomar(".")
            v = v[self._nombre()]
        return v

    def _objeto(self):
        self._tomar("{")
        o = {}
        while not self._ver("}"):
            if self._ver("..."):
                self._tomar("...")
                o.update(self.valor())
            else:
                self._blanco()
                if self.t[self.i] in "\"'":
                    clave = self.valor()
                else:
                    clave = self._nombre()
                self._tomar(":")
                o[clave] = self.valor()
            if not self._ver(","):
                break
            self._tomar(",")
        self._tomar("}")
        return o

    def declaraciones(self):
        """Lee «nombre=valor,nombre=valor…» hasta que algo no se entienda; deja cada valor en self.vars."""
        while True:
            antes = self.i
            try:
                nombre = self._nombre()
                self._tomar("=")
                self._blanco()
                self.donde[self.i] = nombre
                self.vars[nombre] = self.valor()
            except (ValueError, KeyError, IndexError, TypeError):
                self.i = antes
                return self.vars
            if not self._ver(","):
                return self.vars
            self._tomar(",")


def objeto_js(texto, patron):
    """La tabla (objeto literal de JS) escrita donde casa [patron], que empieza con «={», con sus referencias resueltas
    (el nombre de la variable cambia en cada versión del motor)."""
    m = re.search(patron, texto)
    inicio = texto.rfind("var ", 0, m.start()) if m else -1
    if inicio < 0:
        return {}
    lector = _LectorJS(texto, inicio + 4)
    tablas = lector.declaraciones()
    nombre = lector.donde.get(m.start() + 1)
    return tablas.get(nombre, {}) if nombre else {}


def pct_del_motor(n):
    """Como lo usa el motor (contenido 265): hasta 200, y solo de 25 a 200 en pasos de 5; otro número cuenta 100."""
    t = min(n, 200)
    return t if isinstance(t, int) and t % 5 == 0 and 25 <= t <= 200 else 100


# Balance del juego: % del daño final de cada habilidad, en general ("*") y para cada clase (la clase manda). Solo para las
# habilidades que la wiki no trae «verificadas» (con el factor de cada clase ya calculado: ver más abajo).
balance = {}
if texto("motor.js") is not None:
    js = texto("motor.js")
    for nombre, pct in objeto_js(js, r'=\{MG_SOULSTRIKE:\d').items():
        balance.setdefault(nombre, {})["*"] = pct_del_motor(pct)
    for nombre, clases in objeto_js(js, r'=\{MG_SOULSTRIKE:\{').items():
        balance.setdefault(nombre, {}).update({c: pct_del_motor(v) for c, v in clases.items()})
# Golpes que da de verdad (medido con el motor) donde la wiki dice otra cosa: Golpe de Boliche pega dos veces. La wiki
# «verificada» lo dice sola (vezesNoAlvo); esto queda para cuando no lo trae.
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

# ── Objetos que faltan ──────────────────────────────────────────────────────────────────────────
# Todos los de la wiki que la app no tiene (v1.206; antes, solo los que sueltan los monstruos): las comidas y los libros de la
# Culinária, cartas, balas… Sin el objeto, la app no sabe su nombre, su peso ni lo que paga el NPC, y nunca lo vende.
objetos = juego["objetos"]
tengo = {o[0] for o in objetos}
por_item = {i["id"]: i for i in o_itens}
necesarios = set(por_item) - tengo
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
                    precio.get("compra") or 0, round((i.get("peso") or 0) * 10)])
    agregados += 1
cambios.append(f"objetos: {agregados} nuevos ({len(objetos)} en total)")

# El precio de venta al NPC de los que ya estaban (v1.218), como lo da la wiki: el volcado traía el del clásico. Desde el juego 1.0.7
# el NPC no compra cartas (la wiki las da a 0) y desde la 1.0.10 el equipo que cae de monstruos se vende a 15 como mínimo; la app
# creía 10 y ofrecía al NPC cartas que no compra. La compra ([8]) no se toca: la wiki solo la da para lo que vende una tienda.
precios = 0
for o in objetos:
    i = por_item.get(o[0])
    if i is None:
        continue
    venta = (i.get("preco") or {}).get("venda") or 0
    if o[5] != venta:
        o[5] = venta
        precios += 1
cambios.append(f"objetos: {precios} con el precio de venta al NPC de la wiki")

# ── Las recetas de la Culinária (v1.209) ────────────────────────────────────────────────────────
# [comida, nivel del libro, [[ingrediente, cuántos], …]], de la wiki (fontes.forja con sistema «culinaria»: el libro va con 0, no
# se gasta). Con ellas el bot sabe qué puede cocinar con lo que lleva en la mochila.
recetas = []
for i in o_itens:
    for f in (i.get("fontes") or {}).get("forja") or []:
        if f.get("sistema") == "culinaria" and f.get("livro"):
            recetas.append([i["id"], f["livro"], [[m["item"], m["qtd"]] for m in f.get("materiais") or [] if m.get("qtd")]])
if recetas:
    juego["culinaria"] = sorted(recetas)
    cambios.append(f"culinaria: {len(recetas)} recetas")

# ── Las tiendas de NPC (v1.213) ─────────────────────────────────────────────────────────────────
# Lo que vende cada tienda según la wiki oficial (fontes.lojas de cada objeto: la tienda, su mapa, su casilla y el precio). La
# lista de armar-juego.py salía del volcado de la comunidad: le faltaban objetos (Garleta, Scell y Zargonio en la plaza de
# Prontera, las piedras de los elementos…), una tienda (Ingredientes, en Comodo) y algunos precios eran otros. Con la lista
# completa el piloto de misiones sabe dónde comprar lo que una misión pide entregar. Las que ya estaban guardan su id, su nombre
# y su NPC (el mandado busca al NPC por su casilla); a cada una le queda lo que la wiki dice que vende, con su precio.
lojas = {}
for i in o_itens:
    for l in (i.get("fontes") or {}).get("lojas") or []:
        if not l.get("mapa") or l.get("x") is None or l.get("y") is None or not l.get("preco"):
            continue
        t = lojas.setdefault((l["mapa"], int(l["x"]), int(l["y"])), {"loja": l.get("loja") or "", "cidade": l.get("cidade") or "", "items": {}})
        t["items"][i["id"]] = int(l["preco"])
if lojas:
    tiendas = juego.setdefault("tiendas", [])
    por_lugar = {(t["mapa"], t["x"], t["y"]): t for t in tiendas}
    usados = {t["id"] for t in tiendas}
    al_dia, nuevas = 0, 0
    for (mapa, x, y), l in sorted(lojas.items()):
        t = por_lugar.get((mapa, x, y))
        if t is not None:
            # En el orden que ya tenía; lo nuevo, al final.
            antes = [it[0] for it in t["items"]]
            items = [[iid, l["items"][iid]] for iid in antes if iid in l["items"]] + [[iid, p] for iid, p in l["items"].items() if iid not in antes]
            if items != t["items"]:
                t["items"] = items
                al_dia += 1
            continue
        n = 0
        while f"shop-{n}" in usados:
            n += 1
        usados.add(f"shop-{n}")
        nombre = traducir(l["loja"])
        if l["cidade"] and l["cidade"] not in l["loja"]:
            nombre += f" ({l['cidade']})"
        tiendas.append({"id": f"shop-{n}", "nombre": nombre, "npc": l["loja"], "mapa": mapa, "x": x, "y": y,
                        "items": [[iid, p] for iid, p in l["items"].items()]})
        nuevas += 1
    cambios.append(f"tiendas: {al_dia} al día con la wiki, {nuevas} nuevas ({len(tiendas)} en total)")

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


def _numero(x):
    """140.0 → 140; 157.25 queda 157.25 (el JSON más corto)."""
    x = round(x, 2)
    return int(x) if x == int(x) else x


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
    # La wiki «verificada» (desde el contenido ~254) trae el factor de cada clase ya calculado con el motor: el balance de la
    # clase, el ×0,85 que el juego aplica a casi todas y lo demás que dependa de la clase (Arqueiro ×0,85; Caçador ×1,7 en
    # Disparo Duplo…). Y la «razao» de cada nivel ya viene multiplicada por ese factor cuando es el mismo en todas sus clases
    # (Magnus 200 % = 100 % × 2 del Sacerdote); si cambia de una a otra, la «razao» es la base y aparte «razaoPorClasse».
    # La app guarda la base y el factor por clase (y los multiplica al calcular): si guardara la «razao» tal cual y
    # aplicara el balance encima, lo contaría dos veces.
    ver = d.get("verificada") or {}
    factores = {c["classe"]: c["fator"] for c in ver.get("classes") or [] if c.get("classe") and c.get("fator")}
    uniforme = len(set(factores.values())) == 1 and not any("razaoPorClasse" in n for n in por_nivel)
    divisor = next(iter(factores.values())) if uniforme else 1.0
    vezes = next((p.get("vezesNoAlvo") for p in ver.get("partes") or [] if p.get("vezesNoAlvo")), None)
    # Lo que la parte principal suma a la % de cada nivel según el blanco o tu nivel (aditivo, antes del factor de la clase).
    parte = {n["nivel"]: n for n in ((ver.get("partes") or [{}])[0].get("niveis") or [])}
    # Antes del formato verificado: «no fim, ×0,85 (ajuste deste jogo)», un ajuste final propio del juego que no va en la %.
    ajuste = re.search(r"no fim, ×([\d,]+) \(ajuste deste jogo\)", (s.get("formula") or "") + " " + (d.get("formulaTexto") or ""))
    ajuste = float(ajuste.group(1).replace(",", ".")) if ajuste and not factores else 1.0
    filas = []
    for i, n in enumerate(por_nivel):
        golpes = vezes or GOLPES_REALES.get(s["id"], n.get("golpes") or 1)
        en_pantalla = bool(n.get("golpesNaTela"))
        total = n["razao"] / divisor / 100 * (1 if en_pantalla or golpes <= 1 else golpes) * ajuste
        v = filas_viejas[i] if i < len(filas_viejas) else (filas_viejas[-1] if filas_viejas else None)
        # [SP, daño total (× tu golpe o × MATK), golpes (negativo = un solo daño partido en pantalla), lanzamiento ms,
        #  lanzamiento fijo ms, espera tras usarla ms, recarga ms, precisión extra]. Lo que la wiki oficial no publica
        #  (fijo, espera y precisión) se conserva de lo que ya había.
        def tiempo(campo, si_no):
            x = del_motor(s["id"], campo, i)
            return si_no if x is None else x
        pv = parte.get(n["nivel"]) or {}
        acierto = pv.get("acertoEmPorcento")
        fila = [de_nivel(pn["sp"], i), round(total, 3), -golpes if en_pantalla else golpes,
                tiempo("tempoConjuracao", de_nivel(pn["conjuracao"], i)), tiempo("tempoConjuracaoFixo", v[4] if v else 0),
                tiempo("atrasoDeAcao", v[5] if v else 0), tiempo("recarga", de_nivel(pn["recarga"], i)),
                acierto if acierto is not None else (v[7] if v else 0)]
        # [8]: lo que se suma a la % de cada golpe (en puntos de %) según el blanco o tu nivel: «impuro»/«puro» contra el
        # elemento Muerto viviente o la raza Demonio y contra los demás (Magnus +30/−50), «mv» contra el elemento Muerto
        # viviente (Alma Espiritual +5 por nivel), «base» por cada nivel de base (Esoterismo +1) y «tam» por tamaño
        # [pequeño, mediano, grande] (Estin +10 por nivel contra pequeños, −99 contra los demás).
        extra = {}
        if pv.get("maisContraImpuro") is not None or pv.get("maisContraPuro") is not None:
            extra["impuro"], extra["puro"] = pv.get("maisContraImpuro") or 0, pv.get("maisContraPuro") or 0
        if pv.get("maisContraMortoVivo"):
            extra["mv"] = pv["maisContraMortoVivo"]
        if pv.get("maisPorNivelDeBase"):
            extra["base"] = pv["maisPorNivelDeBase"]
        if isinstance(pv.get("maisPorTamanho"), dict):
            t = pv["maisPorTamanho"]
            extra["tam"] = [t.get("Small", 0), t.get("Medium", 0), t.get("Large", 0)]
        if extra:
            fila.append(extra)
        filas.append(fila)
    elemento = ELEM.get(d.get("elemento"), ELEM.get(s.get("elemento"), -1))
    area = 1 if d.get("area") or any(n.get("area") for n in por_nivel) else 0
    nueva = [viejo[0] if viejo else traducir(s["nome"]), s["id"], "M" if d["tipo"] == "magico" else "F", area, elemento, filas]
    # Golpes según el tamaño del monstruo (Perforar: pequeño 1, mediano 2, grande 3): el total de arriba es con el mediano.
    gpt = por_nivel[0].get("golpesPorTamanho")
    nueva.append([gpt.get("Pequeno", 1), gpt.get("Médio", 1), gpt.get("Grande", 1)] if gpt else 0)
    # El % del daño final para cada clase ({"Wizard": 140, "Hunter": 157.25}; "*" = las demás); vacío = 100 % para todos.
    # Con la wiki verificada, el factor de cada clase; si no, el balance del motor.
    nueva.append({c: _numero(f * 100) for c, f in sorted(factores.items())} if factores else balance.get(s["id"], {}))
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
