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
  · monstruos: corrige nivel, HP, ATK, DEF, atributos, EXP, intervalo y botín (v1.238) de los que ya están y agrega los que
    faltan; «jefe» (posición 22) solo para los MVP y «mini jefe» (posición 25) para los mini jefes, como los marca el juego
    (v1.248: el ArchAngeling y la Valkyrie, mini jefes de la Guarida, entraron como jefes en la v1.238);
  · mapas: agrega los mapas de caza que faltan y rehace la población de todos (v1.238), con el HP y el zeny por cada 100
    monstruos; los de reaparición larga (la Guarida de los Jefes: 10 a 20 min) llevan su tiempo («rs») y los de la Guarida, «cv»;
  · dónde cae cada objeto (v1.238): los 10 mapas donde más cae, con el botín y la población de la wiki;
  · objetos: agrega los que la app no tenía (todos los de la wiki: el botín, las comidas de la Culinária, cartas, balas…) y
    pone al día el precio de venta al NPC de los que ya estaban (las cartas a 0, el equipo de monstruo a 15 como mínimo) y el de
    compra de lo que vende una tienda (v1.248: el de su tienda; el volcado traía el del clásico);
  · tiendas: lo que vende cada NPC y a qué precio (fontes.lojas de los objetos), y las tiendas que faltaban;
  · habilidades: rehace la tabla de ataques con el % y los golpes por nivel, el SP y el lanzamiento oficiales;
  · nombres (v1.240): si junto a CARPETA está la traducción del propio juego (i18n/es/catalogo.json.gz de la copia del cliente),
    los objetos, monstruos, mapas, habilidades, tiendas y clases (v1.242) quedan con el nombre que ve quien juega en español, y en
    nombresHabilidades el de cada habilidad (con él la app nombra las de las builds como el juego). El catálogo mismo queda en
    roidle/nucleo/catalogo-es.json (v1.242): con él el teléfono traduce lo que manda el servidor como el cliente.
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
from catalogo_oficial import cargar as catalogo_oficial_de  # noqa: E402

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


def catalogo_oficial():
    """La traducción del propio juego al español (v1.240): i18n/es/catalogo.json(.gz) de la copia del cliente, al lado de CARPETA
    (la carpeta wiki/), con la manera en que la usa el cliente (herramientas/catalogo_oficial.py), y dónde está. (None, None) si no
    está."""
    for base in (carpeta.parent / "i18n" / "es", carpeta / "i18n" / "es"):
        for n in ("catalogo.json.gz", "catalogo.json"):
            if (base / n).exists():
                try:
                    return catalogo_oficial_de(base / n), base / n
                except ValueError as e:
                    sys.exit(f"{base / n}: {e}")
    return None, None


OFICIAL, OFICIAL_RUTA = catalogo_oficial()
# El catálogo tal cual para el teléfono (v1.242): con él la app traduce lo que manda el servidor como el cliente
# (roidle/nucleo/catalogo-es.json, que lee CatalogoOficial.kt). Sin comprimir: el APK ya lo comprime y git guarda solo lo que cambia.
CATALOGO_APP = destino.parent / "catalogo-es.json"


def nombre_oficial(pt):
    """El nombre como lo ve quien juega en español (v1.240): traducido como lo traduce el juego con su catálogo; lo que el juego deja
    sin traducir, tal cual (Poring, Drops, Archdam), y aquí también. Sin el catálogo, el traductor de la app, como antes."""
    if OFICIAL is None:
        return traducir(pt)
    return OFICIAL.traducir(pt) or pt


def rotulo_oficial(pt):
    """Un rótulo de la wiki (el de una tienda): como lo traduce el juego; si el juego no lo traduce, el traductor de la app."""
    return (OFICIAL.traducir(pt) if OFICIAL is not None else None) or traducir(pt)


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
#: Cada clase trascendida y su clase base (como `Trascendidas.BASE` en la app).
TRASCENDIDAS = {"Novice_High": "Novice", "Swordman_High": "Swordman", "Mage_High": "Mage", "Archer_High": "Archer", "Acolyte_High": "Acolyte",
                "Merchant_High": "Merchant", "Thief_High": "Thief", "Lord_Knight": "Knight", "High_Priest": "Priest", "High_Wizard": "Wizard",
                "Whitesmith": "Blacksmith", "Sniper": "Hunter", "Assassin_Cross": "Assassin", "Paladin": "Crusader", "Champion": "Monk",
                "Professor": "Sage", "Stalker": "Rogue", "Creator": "Alchemist", "Clown": "Bard", "Gypsy": "Dancer"}


def quien_la_usa(chaves):
    """Las clases de un objeto de la wiki (`classesChave`: las normales y las trascendidas, cada una por su nombre) como las guarda la
    app (v1.346): los trabajos (la clase base de cada una, sin repetir, con los nombres del motor) y la marca de quiénes: [1] si son
    todas trascendidas (la Malla Mejorada: Archer_High, Sniper, Clown y Gypsy → Archer, Hunter y BardDancer, solo trascendidas), [2] si
    ninguna lo es y alguna tiene trascendida, y nada si son las dos. Antes iba la lista tal cual y, como la app trata a la trascendida
    como su clase base, no se la ponía a nadie. datos-del-motor.py lo deja después como diga el motor."""
    trabajos, trascendida, normal = [], False, False
    for c in chaves or []:
        base = TRASCENDIDAS.get(c)
        if base:
            trascendida = True
        elif c in TRASCENDIDAS.values():
            normal = True
        t = CLASE.get(base or c, base or c)
        if t not in trabajos:
            trabajos.append(t)
    return trabajos, ([1] if trascendida and not normal else [2] if normal and not trascendida else [])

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


def drops_de(m):
    """El botín de [m] como lo guarda la app: [[objeto, chance en diezmilésimas]], redondeada y al menos 1. La carta sin número
    (la «lendária» de los MVP) va con 1, la estimación de siempre; la de un común (0,5) también queda en 1, y la app la cuenta
    como 0,5. La wiki da la chance de donde vive el monstruo: la del que solo vive en la Guarida de los Jefes ya viene a la mitad
    (el equipo, a un tercio). Desde la 1.0.10 el equipo de los comunes cae a 2/3 (v1.238: antes quedaba el botín del volcado)."""
    out = []
    for d in m.get("drops") or []:
        c = d.get("chance")
        if c:
            out.append([d["item"], max(1, int(c + 0.5))])
        elif d.get("categoria") == "carta":
            out.append([d["item"], 1])
    return out


corregidos, nuevos = 0, 0
botin_cambiado, chances_cambiadas = 0, 0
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
        # Jefe es solo el MVP (el bot no lo ataca); el mini jefe se caza (en la Guarida, «só mini-chefes») y va marcado aparte (v1.248).
        v[22] = 1 if m["tipo"] == "mvp" else 0
        if len(v) < 26:
            v.append(0)
        v[25] = 1 if m["tipo"] == "mini" else 0
        if v != antes:
            corregidos += 1
        botin = drops_de(m)
        if botin != v[24]:
            viejo = dict((i, c) for i, c in v[24])
            nuevo = dict((i, c) for i, c in botin)
            chances_cambiadas += sum(1 for i in set(viejo) | set(nuevo) if viejo.get(i) != nuevo.get(i))
            botin_cambiado += 1
            v[24] = botin
    else:
        drops = drops_de(m)
        comportamiento = m.get("comportamento") or []
        monstruos[k] = [nombre_oficial(m["nome"]), m["nome"], *numeros, ELEM.get(m["elemento"], 0), m["elementoNivel"], TAM.get(m["tamanho"], 1),
                        RAZA.get(m["raca"], ""), m["exp"]["base"], m["exp"]["classe"], m["intervaloDeAtaque"] or 1500,
                        1 if m["agressivo"] else 0, 1 if m["tipo"] == "mvp" else 0,
                        1 if m["agressivo"] or "Ataca quando atacado" in comportamiento else 0, drops, 1 if m["tipo"] == "mini" else 0]
        nuevos += 1
cambios.append(f"monstruos: {corregidos} corregidos, {nuevos} nuevos ({len(monstruos)} en total)")
cambios.append(f"botín: {botin_cambiado} monstruos con otro botín ({chances_cambiadas} objetos con otra chance, nuevos o quitados)")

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
    trabajos, quienes = quien_la_usa(i.get("classesChave"))
    if i["slotChave"] == "arma":
        equipo = ["Weapon", i.get("nivelArma") or 1, 1 if i.get("refinavel") else 0, i.get("atk") or 0, 0, ARMA.get(i.get("subtipo"), ""),
                  34 if i.get("duasMaos") else 2, trabajos, i.get("encaixes") or 0, i.get("nivelMin") or 0,
                  {"Masculino": "M", "Feminino": "F"}.get(i.get("genero"), "")] + quienes
    elif i["slotChave"] in MASCARA:
        equipo = ["Armor", 1, 1 if i.get("refinavel") else 0, 0, i.get("def") or 0, "", MASCARA[i["slotChave"]],
                  trabajos, i.get("encaixes") or 0, i.get("nivelMin") or 0,
                  {"Masculino": "M", "Feminino": "F"}.get(i.get("genero"), "")] + quienes
    precio = i.get("preco") or {}
    # [id, nombre, nombre en portugués, tipo, dónde cae (lo rehace el Codex del servidor), venta al NPC, equipo, tiendas, compra, peso ×10]
    objetos.append([iid, nombre_oficial(i["nome"]), i["nome"], traducir(i.get("tipo") or ""), [], precio.get("venda") or 0, equipo, [],
                    precio.get("compra") or 0, round((i.get("peso") or 0) * 10)])
    agregados += 1
cambios.append(f"objetos: {agregados} nuevos ({len(objetos)} en total)")

# El precio de venta al NPC de los que ya estaban (v1.218), como lo da la wiki: el volcado traía el del clásico. Desde el juego 1.0.7
# el NPC no compra cartas (la wiki las da a 0) y desde la 1.0.10 el equipo que cae de monstruos se vende a 15 como mínimo; la app
# creía 10 y ofrecía al NPC cartas que no compra. La compra ([8]), abajo: la wiki solo la da para lo que vende una tienda.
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

# El precio de compra de lo que vende una tienda (v1.248): el más barato de las tiendas de la wiki (fontes.lojas). El volcado traía
# el del clásico (la Poción Blanca a 1.200 z, en el juego 200; la Azul a 5.000, en el juego 50; casi todo lo demás, la mitad), y la
# app calculaba con él lo que cuesta cazar con pociones (seis veces más con la Blanca), elegía la poción y lo mostraba en «Se compra
# en». Lo que no vende ninguna tienda queda como estaba.
compras = 0
for o in objetos:
    i = por_item.get(o[0])
    if i is None:
        continue
    lojas = [int(l["preco"]) for l in (i.get("fontes") or {}).get("lojas") or [] if l.get("preco")]
    if lojas and o[8] != min(lojas):
        o[8] = min(lojas)
        compras += 1
cambios.append(f"objetos: {compras} con el precio de compra de su tienda (la wiki)")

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

# ── Las cartas que van en el arma (v1.342) ─────────────────────────────────────────────────────
# Los ids de las cartas que encajan en un arma («encaixaEmChaves» de la wiki): con ellas la app compara con el motor cuál le conviene a cada
# personaje (CartasDeArma.kt).
de_arma = sorted(i["id"] for i in o_itens if "arma" in (i.get("encaixaEmChaves") or []))
if de_arma:
    juego["cartasDeArma"] = de_arma
    cambios.append(f"cartasDeArma: {len(de_arma)}")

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
        rotulo = rotulo_oficial(l["loja"])
        if l["cidade"] and l["cidade"] not in l["loja"]:
            rotulo += f" ({rotulo_oficial(l['cidade'])})"
        tiendas.append({"id": f"shop-{n}", "nombre": rotulo, "npc": l["loja"], "mapa": mapa, "x": x, "y": y,
                        "items": [[iid, p] for iid, p in l["items"].items()]})
        nuevas += 1
    cambios.append(f"tiendas: {al_dia} al día con la wiki, {nuevas} nuevas ({len(tiendas)} en total)")

# ── Mapas de caza: los que faltan y la población de todos (v1.238) ─────────────────────────────
# Antes solo se agregaban los que faltaban: los que ya estaban seguían con la población del volcado (la Fábrica de Einbroch 2 con 50
# Papel y no 100; la Guarida III sin el Líder Cobold ni el ArchAngeling, la IV sin la Valkyrie ni el Wounded Morocc). Ahora cada
# mapa de caza de la wiki queda con su población (el orden de antes; lo nuevo, al final), su HP promedio, su zeny por cada 100
# monstruos y el nivel que lo abre. El nombre y las casillas («pc», de datos-del-motor.py) no se tocan.
# Reaparición («rs», v1.238): los segundos que tarda en volver un monstruo de ese mapa, solo si es largo (2 min o más). En la
# Guarida de los Jefes vuelven de 10 a 20 min (15 en promedio; el cliente: «voltam de 10 a 20 minutos depois de caídos»), y el
# motor de caza no puede matar más de los que vuelven. En los demás, 40 a 60 s: nunca frenan la caza.
# Guarida («cv», v1.238): «soltam itens com metade da chance». La wiki ya da a la mitad lo de los que solo viven ahí; a los que
# también viven en otro mapa, la app les cuenta la mitad dentro de la Guarida (las cartas, igual).
mapas = juego["mapas"]
venta = {o[0]: o[5] for o in objetos}
REAPARICION_LARGA = 120
reaparicion = {}
for m in o_monstruos:
    for x in m.get("mapas") or []:
        if x.get("respawnSeg"):
            reaparicion[(x["mapa"], m["id"])] = (x["respawnSeg"] + (x.get("respawnAteSeg") or x["respawnSeg"])) / 2


def poblacion_de(mp):
    """[[monstruo, cuántos]] de [mp] según la wiki, sin su MVP."""
    return [[x["mob"], x["quantidade"]] for x in mp.get("monstros") or [] if x.get("quantidade") and str(x["mob"]) in monstruos]


def con_el_orden(viejo, nuevo):
    """[nuevo] en el orden de [viejo]; lo que no estaba, al final."""
    cuantos = {i: c for i, c in nuevo}
    out = [[i, cuantos[i]] for i, _ in viejo if i in cuantos]
    ya = {i for i, _ in out}
    return out + [[i, c] for i, c in nuevo if i not in ya]


mapas_nuevos, poblaciones = 0, 0
de_la_wiki = {}
for mp in o_mapas:
    if mp["tipo"] not in ("caca", "covil") or not mp.get("monstros"):
        continue
    poblacion = poblacion_de(mp)
    if not poblacion:
        continue
    de_la_wiki[mp["id"]] = (mp, poblacion)
    sp = [list(x) for x in poblacion]
    if mp.get("mvp") and isinstance(mp["mvp"], dict) and mp["mvp"].get("mob") and str(mp["mvp"]["mob"]) in monstruos:
        sp.append([mp["mvp"]["mob"], 1])
    if mp["id"] not in mapas:
        mapas[mp["id"]] = {"n": nombre_oficial(mp["rotulo"]), "sp": sp}
        mapas_nuevos += 1
    else:
        nuevo = con_el_orden(mapas[mp["id"]].get("sp") or [], sp)
        if nuevo != mapas[mp["id"]].get("sp"):
            mapas[mp["id"]]["sp"] = nuevo
            poblaciones += 1
    m = mapas[mp["id"]]
    m["ab"] = mp.get("nivelQueAbre")
    tiempos = [(reaparicion.get((mp["id"], i)), c) for i, c in poblacion]
    tiempos = [(t, c) for t, c in tiempos if t]
    rs = sum(t * c for t, c in tiempos) / (sum(c for _, c in tiempos) or 1) if tiempos else 0
    if rs >= REAPARICION_LARGA:
        m["rs"] = round(rs)
    else:
        m.pop("rs", None)
    if mp["tipo"] == "covil":
        m["cv"] = 1
    else:
        m.pop("cv", None)
cambios.append(f"mapas: {mapas_nuevos} nuevos, {poblaciones} con otra población ({len(mapas)} en total; "
               f"{sum(1 for m in mapas.values() if m.get('rs'))} de reaparición larga)")

# Los monstruos que también viven fuera de la Guarida (a esos, dentro, se les cuenta la mitad de la chance).
fuera_de_la_guarida = {i for m in mapas.values() if not m.get("cv") for i, _ in m.get("sp") or []}


def factor_guarida(info, mob, chance):
    """La parte de [chance] que cae de [mob] en el mapa [info]: la mitad en la Guarida si también vive fuera (las cartas, con 1,
    no cambian; lo demás con 1 tampoco: no hay medio en diezmilésimas)."""
    return 0.5 if info.get("cv") and mob in fuera_de_la_guarida and chance > 1 else 1.0


# El HP promedio de los comunes y el zeny por cada 100 monstruos (el botín vendido al NPC), con el botín de ahora.
for k, (mp, poblacion) in de_la_wiki.items():
    m = mapas[k]
    comunes = [(i, c) for i, c in poblacion if not monstruos[str(i)][22]]
    total = sum(c for _, c in poblacion) or 1
    tc = sum(c for _, c in comunes) or 1
    m["hp"] = round(sum(monstruos[str(i)][3] * c for i, c in comunes) / tc)
    m["zn"] = round(sum(100 * (c / total) * (ch / 10000) * factor_guarida(m, i, ch) * venta.get(item, 0)
                        for i, c in poblacion for item, ch in monstruos[str(i)][24] if ch > 1))

# ── Dónde cae cada objeto (v1.238) ──────────────────────────────────────────────────────────────
# objetos[i][4]: [[mapa, cuántos caen por cada 100 monstruos del mapa, % del mapa que lo suelta, marca]], los 10 mapas donde más cae
# (como armar-juego.py, ahora con el botín y la población de la wiki; antes era el del volcado de noviembre). Marca: 2, carta de
# un monstruo con su chance (la app la cuenta a 0,5 en 10.000); 1, carta sin número («lendária», la de los MVP); 0, lo demás. El
# Codex del servidor lo rehace en el teléfono con su botín; esto queda para antes de que llegue.
cartas = {d["item"] for m in o_monstruos for d in m.get("drops") or [] if d.get("categoria") == "carta"}
sin_numero = {(m["id"], d["item"]) for m in o_monstruos for d in m.get("drops") or [] if d.get("chance") is None}
fuentes = {}
for k, m in mapas.items():
    sp = m.get("sp") or []
    tot = sum(c for _, c in sp) or 1
    en_el_mapa = {}
    for mob, c in sp:
        v = monstruos.get(str(mob))
        if not v:
            continue
        for item, ch in v[24]:
            r = en_el_mapa.setdefault(item, [0.0, 0.0, 0])
            r[1] += 100 * c / tot
            if (mob, item) in sin_numero:
                r[2] = max(r[2], 1)
                continue
            r[0] += 100 * (c / tot) * (ch / 10000) * factor_guarida(m, mob, ch)
            if item in cartas:
                r[2] = 2
    for item, (por100, parte, marca) in en_el_mapa.items():
        fuentes.setdefault(item, []).append([k, round(por100, 4), round(parte, 1), 2 if marca == 2 else (1 if marca == 1 and not por100 else 0)])
con_donde = 0
for o in objetos:
    nuevo = sorted(fuentes.get(o[0], []), key=lambda r: (-r[1], -r[2]))[:10]
    if nuevo != o[4]:
        o[4] = nuevo
        con_donde += 1
cambios.append(f"dónde cae: {con_donde} objetos al día ({sum(1 for o in objetos if o[4])} caen de algún monstruo)")

# ── Habilidades de ataque ───────────────────────────────────────────────────────────────────────
habilidades = juego["habilidades"]
rehechas, agregadas = 0, 0
MARCAS = {"flagsTempoConjuracao": {"IgnoreDex": 1, "IgnoreStatus": 2, "IgnoreItemBonus": 4}, "flagsDano": {"IgnoreDefense": 8}}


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
    nueva = [viejo[0] if viejo else nombre_oficial(s["nome"]), s["id"], "M" if d["tipo"] == "magico" else "F", area, elemento, filas]
    # Golpes según el tamaño del monstruo (Perforar: pequeño 1, mediano 2, grande 3): el total de arriba es con el mediano.
    gpt = por_nivel[0].get("golpesPorTamanho")
    nueva.append([gpt.get("Pequeno", 1), gpt.get("Médio", 1), gpt.get("Grande", 1)] if gpt else 0)
    # El % del daño final para cada clase ({"Wizard": 140, "Hunter": 157.25}; "*" = las demás); vacío = 100 % para todos.
    # Con la wiki verificada, el factor de cada clase; si no, el balance del motor.
    nueva.append({c: _numero(f * 100) for c, f in sorted(factores.items())} if factores else balance.get(s["id"], {}))
    # Lo que el juego marca en ella (v1.385), sumando: lo que no acorta su lanzamiento (1 la DES, 2 las canciones y los buffs, 4 el equipo:
    # Seguimiento, el tiro del rifle, tarda siempre lo mismo) y 8 si la DEF o la MDEF no le quita nada (Disparo Lacerante). Solo si hay algo.
    marcas = sum(v.get(x, 0) for campo, v in MARCAS.items() for x in (tabla_motor.get(s["id"]) or {}).get(campo) or [])
    if marcas:
        nueva.append(marcas)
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

# ── Los nombres oficiales en español (v1.240) ──────────────────────────────────────────────────────
# La traducción del propio juego (i18n/es/catalogo.json.gz de la copia del cliente): los nombres como los ve quien juega en español
# («Lunatic», «Manto de Morfeo», «Bellota», «Blandir Lanza»). Antes la app traducía con su traductor palabra por palabra y salían
# nombres que el juego no usa («Lunático», «Velo de Morpheu», «Avelana», «Queijo Gratinado con Tentáculos»). El nombre en
# portugués ([2] de los objetos, [1] de los monstruos) queda el de la wiki, el mismo que manda el servidor (con él la app traduce
# lo que dice el juego). Lo que no está en la wiki queda como estaba.
if OFICIAL is not None:
    otro = {"objetos": 0, "monstruos": 0, "mapas": 0, "habilidades": 0, "tiendas": 0}
    for o in objetos:
        i = por_item.get(o[0])
        pt = i["nome"] if i else o[2]
        nuevo = [nombre_oficial(pt), pt]
        if [o[1], o[2]] != nuevo:
            o[1], o[2] = nuevo
            otro["objetos"] += 1
    for m in o_monstruos:
        v = monstruos.get(str(m["id"]))
        if v is not None and [v[0], v[1]] != [nombre_oficial(m["nome"]), m["nome"]]:
            v[0], v[1] = nombre_oficial(m["nome"]), m["nome"]
            otro["monstruos"] += 1
    # Los mapas: la wiki los rotula con el número con cero («Arredores de Geffen (01)») y el motor del juego como en el catálogo
    # («Arredores de Geffen (1)» → «Campo de Geffen (1)»): el que esté traducido; si ninguno, el de la wiki tal cual.
    rotulo_del_motor = dict(re.findall(r'\{mapa:"([^"]+)",arquivoDeSpawn:"[^"]*",rotulo:"([^"]+)"', texto("motor.js") or ""))
    for mp in o_mapas:
        m = mapas.get(mp["id"])
        if m is None or not mp.get("rotulo"):
            continue
        n = OFICIAL.traducir(mp["rotulo"]) or OFICIAL.traducir(rotulo_del_motor.get(mp["id"], "")) or mp["rotulo"]
        if m.get("n") != n:
            m["n"] = n
            otro["mapas"] += 1
    for s_ in o_skills:
        h = habilidades.get(str(s_.get("num")))
        if h is not None and h[0] != nombre_oficial(s_["nome"]):
            h[0] = nombre_oficial(s_["nome"])
            otro["habilidades"] += 1
    # Y el de todas las habilidades, no solo las de ataque: con él las builds nombran cada habilidad como el juego («Disparo Doble»,
    # «Maestría de Lanza», «Habilidad Básica»). Las que el catálogo no traduce («Curar», «Kyrie Eleison», «Medicar») el juego en
    # español las muestra como vienen: van con ese nombre (v1.242; antes quedaban fuera), así la tabla tiene todas y las pruebas
    # pueden comparar con ella cada nombre que escribe la app.
    nombres_hab = {str(s_["num"]): OFICIAL.traducir(s_["nome"]) or s_["nome"] for s_ in sorted(o_skills, key=lambda x: x.get("num") or 0)
                   if s_.get("num") is not None and s_.get("nome")}
    nombres_hab_antes = juego.get("nombresHabilidades") or {}
    juego["nombresHabilidades"] = nombres_hab
    for (mapa, x, y), l in sorted(lojas.items()):
        t = por_lugar.get((mapa, x, y)) if lojas else None
        if t is None or not l["loja"]:
            continue
        rotulo = rotulo_oficial(l["loja"]) + (f" ({rotulo_oficial(l['cidade'])})" if l["cidade"] and l["cidade"] not in l["loja"] else "")
        if t["nombre"] != rotulo:
            t["nombre"] = rotulo
            otro["tiendas"] += 1
    # Las clases (v1.242): «nome» queda el de la wiki en portugués (el que manda el servidor: con él se reconocen el Mestre y el menú
    # del cambio de clase) y «n», el que ve quien juega en español («Odalisca» → «Bailarina», «Templário» → «Cruzado», «Lorde» →
    # «Lord Caballero»).
    otro["clases"] = 0
    for c in juego.get("clases") or []:
        n = OFICIAL.traducir(c.get("nome") or "") or c.get("nome") or c.get("id")
        if c.get("n") != n:
            c["n"] = n
            otro["clases"] += 1
    cambios.append(f"nombres oficiales (catálogo del juego: {len(OFICIAL.exatos)} textos y {len(OFICIAL.modelos)} modelos): " +
                   ", ".join(f"{n} {k}" for k, n in otro.items()) + " con otro nombre; " +
                   f"{len(nombres_hab)} habilidades con nombre para las builds " +
                   f"({sum(1 for k, v in nombres_hab.items() if nombres_hab_antes.get(k) != v)} distintos de los de antes)")
    crudo = OFICIAL_RUTA.read_bytes()
    crudo = json.loads((gzip.decompress(crudo) if OFICIAL_RUTA.suffix == ".gz" else crudo).decode("utf-8"))
    para_la_app = json.dumps(crudo, ensure_ascii=False, separators=(",", ":"))
    antes_app = CATALOGO_APP.read_text(encoding="utf-8") if CATALOGO_APP.exists() else None
    if antes_app != para_la_app:
        CATALOGO_APP.write_text(para_la_app, encoding="utf-8")
    cambios.append(f"traducción del juego para el teléfono ({CATALOGO_APP.name}): " +
                   ("igual que antes" if antes_app == para_la_app else "nueva" if antes_app is None else "al día con la copia"))
else:
    cambios.append("nombres: sin i18n/es/catalogo.json.gz junto a la carpeta, quedan como estaban")

destino.write_text(json.dumps(juego, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
print("\n".join(cambios))
print(f"→ {destino} ({destino.stat().st_size // 1024} KB)")
