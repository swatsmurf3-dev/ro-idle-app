#!/usr/bin/env python3
"""La app se adapta sola cuando cambia el juego (v1.273; PLAN_PROGRESION.md, fase 10.2): lo mecánico de cada adaptación.

Uso:
    python3 -I herramientas/adaptar.py [--copia CARPETA] [--bajar] [--aplicar] [--pruebas] [--informe ARCHIVO] [--marcar]

Compara la copia del cliente del juego (la rama cliente-del-juego, en CARPETA; por defecto /tmp/cliente) con la copia con la que la
app se adaptó por última vez (herramientas/adaptacion/estado.json) y con lo que la app tiene de verdad, y dice qué hay que ver:
  · lo nuevo de HISTORIAL.md desde esa copia (paquetes, acciones, tipos de mensaje, sistemas, guías, conteos, motor, notas);
  · las notas de parche nuevas, enteras: de ahí salen las reglas que la app imita;
  · el motor de la copia contra el de juego.json y si la traducción del juego (i18n/es) es otra que la de la app (la revisión de
    la wiki, que cambia casi a diario, solo se dice: --aplicar muestra si cambió algún dato); si cambió el código del motor (wiki/motor.js), los textos que entraron y salieron (las descripciones de cada mecánica,
    contra las de herramientas/adaptacion/motor-textos.json);
  · los paquetes propios del juego (RAGIDLE_*) de Paquetes.kt contra los de la copia: uno que cambió de número o ya no está
    rompe la conexión;
  · de las acciones, los tipos de mensaje y los paquetes nuevos o que ya no están, cuáles usa la app.

  --bajar            baja la copia de la rama cliente-del-juego a CARPETA (la vacía antes).
  --aplicar          pasa los datos de la copia a la app con las herramientas de siempre (wiki-oficial.py, equipo-de-builds.py —las builds
                     oficiales, v1.385: si traen textos nuevos, dice cuáles pasar a mano a oficiales-es.json—, datos-del-motor.py,
                     pesos-del-motor.py; y casos-del-catalogo.py si cambió la traducción), resume lo que cambió en juego.json y, si
                     los datos nuevos cambian cómo caza alguna build, calcula otra vez los tiers de las builds (v1.298, unos minutos).
  --pruebas          corre las pruebas del núcleo y las de la caza (gradle -p nucleo test y gradle -p caza test; v1.310) y resume las
                     que fallan.
  --informe ARCHIVO  todo en Markdown: el cuerpo del PR de la sesión automática (CLAUDE.md, «La sesión automática»).
  --marcar           deja estado.json con esta copia y motor-textos.json con los textos de su motor: la app queda adaptada a ella
                     (van en el mismo commit que la adaptación).

Sale con 0 si no hay nada que adaptar, 3 si hay novedades, 4 si fallan pruebas y 1 si algo no se pudo hacer.
"""
import argparse
import datetime
import glob
import gzip
import html
import json
import pathlib
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET

RAIZ = pathlib.Path(__file__).resolve().parent.parent
RECURSOS = RAIZ / "nucleo/src/main/resources/roidle/nucleo"
JUEGO = RECURSOS / "juego.json"
CATALOGO = RECURSOS / "catalogo-es.json"
PAQUETES = RAIZ / "nucleo/src/main/kotlin/roidle/nucleo/Paquetes.kt"
ESTADO = RAIZ / "herramientas/adaptacion/estado.json"
TEXTOS_DEL_MOTOR = RAIZ / "herramientas/adaptacion/motor-textos.json"
ESPECIFICACION = RAIZ / "ESPECIFICACION.md"
# Donde está el código de la app: el núcleo, la caza (desde la v1.310, lo que se conecta y juega) y la pantalla.
CODIGO = [RAIZ / "nucleo/src/main/kotlin", RAIZ / "caza/src/main/kotlin", RAIZ / "app/src/main/java"]
RAMA_COPIA = "cliente-del-juego"
SIN_CAMBIOS = "- Sin cambios en lo que se compara"
# Lo que la app usa de los archivos que el cliente baja aparte (lo demás, si cambia, no pide adaptar nada).
EXTRAS_QUE_USA = ("i18n/es/catalogo.json", "wiki/motor.json", "novidades/ultima.json")
MAX_LISTA = 40
MAX_INFORME = 60_000

NADA, NOVEDADES, FALLAN, ERROR = 0, 3, 4, 1


# ── Lectura ──────────────────────────────────────────────────────────────────────────────────────────────────────────────

def leer_json(ruta):
    """Un JSON suelto o comprimido: RUTA, o RUTA.gz si la suelta no está."""
    ruta = pathlib.Path(ruta)
    if not ruta.exists() and pathlib.Path(str(ruta) + ".gz").exists():
        ruta = pathlib.Path(str(ruta) + ".gz")
    datos = ruta.read_bytes()
    if ruta.suffix == ".gz":
        datos = gzip.decompress(datos)
    return json.loads(datos.decode("utf-8"))


def existe(ruta):
    """RUTA o RUTA.gz, la que esté (None si ninguna)."""
    ruta = pathlib.Path(ruta)
    for r in (ruta, pathlib.Path(str(ruta) + ".gz")):
        if r.exists():
            return r
    return None


def git(*args, binario=False):
    r = subprocess.run(["git", *args], cwd=RAIZ, capture_output=True, timeout=300)
    if r.returncode != 0:
        raise RuntimeError(f"git {' '.join(args)}: {r.stderr.decode('utf-8', 'replace').strip()}")
    return r.stdout if binario else r.stdout.decode("utf-8", "replace")


def bajar(copia):
    """La copia de la rama cliente-del-juego en CARPETA (como en CLAUDE.md)."""
    git("fetch", "-q", "origin", RAMA_COPIA)
    if copia.exists():
        shutil.rmtree(copia)
    copia.mkdir(parents=True)
    archivo = git("archive", "FETCH_HEAD", binario=True)
    r = subprocess.run(["tar", "-x", "-C", str(copia)], input=archivo, capture_output=True, timeout=300)
    if r.returncode != 0:
        raise RuntimeError("tar: " + r.stderr.decode("utf-8", "replace"))


def estado():
    return json.loads(ESTADO.read_text(encoding="utf-8")) if ESTADO.exists() else {}


def orden_de_version(v):
    """«1.1.19» → (1, 1, 19), para ordenar las notas de parche."""
    return tuple(int(x) if x.isdigit() else 0 for x in re.split(r"[.\-]", str(v or "0")))


# ── HISTORIAL.md ─────────────────────────────────────────────────────────────────────────────────────────────────────────

CABECERA = re.compile(r"^## (\d{4}-\d{2}-\d{2} \d{2}:\d{2}) UTC")


def secciones(copia):
    """Las secciones de HISTORIAL.md: fecha («2026-12-17 13:31»), título y sus puntos (los que siguen en otra línea, juntos)."""
    ruta = copia / "HISTORIAL.md"
    if not ruta.exists():
        return []
    out, actual = [], None
    for linea in ruta.read_text(encoding="utf-8").splitlines():
        m = CABECERA.match(linea)
        if m:
            actual = {"fecha": m.group(1), "titulo": linea[3:].strip(), "puntos": []}
            out.append(actual)
        elif actual is not None and linea.strip():
            if linea.startswith("- ") or not actual["puntos"]:
                actual["puntos"].append(linea.rstrip())
            else:
                actual["puntos"][-1] += " " + linea.strip()
    return out


def cuenta(punto):
    """¿Este punto del historial pide adaptar algo? No: «sin cambios», las notas viejas corregidas, lo que no se pudo bajar y los
    archivos extra que la app no usa (las fichas de los ítems, las clases de cada ítem, las áreas, los ejemplos, el inglés). La
    traducción al español, el motor y las notas sí (también se miran aparte)."""
    if punto.startswith(SIN_CAMBIOS) or punto.startswith(("- Notas de parche corregidas:", "- No pude bajar")):
        return False
    if punto.startswith(("- Archivos extra que cambiaron:", "- Archivos que ahora también se copian:")):
        return any(x in punto for x in EXTRAS_QUE_USA)
    return True


def nuevas(copia, desde):
    """Las secciones después de la copia [desde] («2026-12-18 05:39 UTC») con algo que adaptar ([cuenta])."""
    corte = (desde or "").replace(" UTC", "").strip()
    todas = secciones(copia)
    if not corte:
        todas = todas[:1]
    return [s for s in todas if s["fecha"] > corte and any(cuenta(p) for p in s["puntos"])]


def catalogo_al_dia(copia):
    """¿catalogo-es.json es la traducción de la copia (i18n/es/catalogo.json.gz), como la deja wiki-oficial.py? None si no está."""
    ruta = existe(copia / "i18n/es/catalogo.json")
    if not ruta or not CATALOGO.exists():
        return None
    return json.dumps(leer_json(ruta), ensure_ascii=False, separators=(",", ":")) == CATALOGO.read_text(encoding="utf-8")


PROTOCOLO = re.compile(r"^- (Paquetes del servidor \(ZC\)|Paquetes del cliente \(CZ\)|Acciones \(acao\)|Tipos de mensaje) "
                       r"(nuevos|nuevas|que ya no están|con otro número): (.*)$")


def protocolo_de(secs):
    """De los puntos del historial: [(clase, cambio, nombre)] (clase: paquete, acción o tipo; cambio: nuevo, quitado u otro número)."""
    out = []
    for s in secs:
        for p in s["puntos"]:
            m = PROTOCOLO.match(p)
            if not m:
                continue
            clase = "paquete" if m.group(1).startswith("Paquetes") else ("acción" if m.group(1).startswith("Acciones") else "tipo")
            cambio = {"nuevos": "nuevo", "nuevas": "nuevo", "que ya no están": "quitado"}.get(m.group(2), "otro número")
            for item in m.group(3).split(", "):
                nombre = item.split(" ")[0].strip()
                if nombre and (clase, cambio, nombre) not in out:
                    out.append((clase, cambio, nombre))
    return out


# ── Lo que usa la app ────────────────────────────────────────────────────────────────────────────────────────────────────

_fuentes = None


def fuentes():
    global _fuentes
    if _fuentes is None:
        _fuentes = {}
        for raiz in CODIGO:
            for f in sorted(raiz.rglob("*.kt")):
                _fuentes[str(f.relative_to(RAIZ))] = f.read_text(encoding="utf-8")
    return _fuentes


def donde_usa(clase, nombre):
    """Los archivos de la app que nombran [nombre]: una acción o un tipo entre comillas («"fila"»), un paquete por su nombre."""
    # Un paquete, también con su lado delante (CZ_RAGIDLE_ALBUM): antes del nombre, nada que sea letra o número.
    patron = re.compile(r"(?<![A-Za-z0-9])" + re.escape(nombre) + r"\b") if clase == "paquete" else re.compile('"' + re.escape(nombre) + '"')
    return [f for f, t in fuentes().items() if patron.search(t)]


def paquetes_de_la_app():
    """Los paquetes propios del juego en Paquetes.kt: {("zc"|"cz", "RAGIDLE_…"): número}."""
    texto = PAQUETES.read_text(encoding="utf-8")
    return {(m.group(1).lower(), m.group(2)): int(m.group(3), 0)
            for m in re.finditer(r"const val (ZC|CZ)_(RAGIDLE_\w+)\s*=\s*(0x[0-9a-fA-F]+|\d+)", texto)}


def paquetes_cz_del_cliente(copia):
    """Los paquetes CZ propios del Online.js de la copia, como protocolo() de cliente-del-juego.py: {"RAGIDLE_…": número}."""
    ruta = copia / "cliente" / "Online.js.gz"
    if not ruta.exists():
        return {}
    js = gzip.decompress(ruta.read_bytes()).decode("utf-8", "replace")
    ns = r"[A-Za-z_$][\w$]*"
    return {m.group(1): int(m.group(2)) for m in
            re.finditer(ns + r"\.CZ\.(RAGIDLE_[A-Z0-9_]+)\.prototype\.build=function(?: [\w$]+)?\(\)\{.{0,400}?writeShort\((\d+)\)", js)}


def paquetes_rotos(copia):
    """Los paquetes de la app que en la copia tienen otro número o ya no están: [(lado, nombre, de la app, de la copia)]."""
    ruta = copia / "protocolo.json"
    if not ruta.exists():
        return []
    proto = leer_json(ruta)
    # Los CZ de un build con nombre (`function build(){`) no entraban en protocolo.json hasta la v1.286: se leen también del Online.js.
    proto["cz"] = {**paquetes_cz_del_cliente(copia), **(proto.get("cz") or {})}
    return [(lado, nombre, n, (proto.get(lado) or {}).get(nombre))
            for (lado, nombre), n in sorted(paquetes_de_la_app().items()) if (proto.get(lado) or {}).get(nombre) != n]


# ── Notas de parche ──────────────────────────────────────────────────────────────────────────────────────────────────────

def texto_de_html(fuente):
    t = re.sub(r"(?is)<(script|style).*?</\1>", "", fuente or "")
    t = re.sub(r"(?i)<h[1-6][^>]*>", "\n#### ", t)
    t = re.sub(r"(?i)</h[1-6]>", "\n", t)
    t = re.sub(r"(?i)<li[^>]*>", "\n- ", t)
    t = re.sub(r"(?i)<(br|/p|/ul|/ol|/blockquote)[^>]*>", "\n", t)
    t = re.sub(r"(?i)</?strong[^>]*>", "**", t)
    t = html.unescape(re.sub(r"<[^>]+>", "", t))
    lineas = [re.sub(r"[ \t]+", " ", x).strip() for x in t.splitlines()]
    return "\n".join(x for x in lineas if x and x != "**")


def notas_nuevas(copia, ultima):
    ruta = existe(copia / "novidades/notas.json")
    if not ruta:
        return []
    notas = leer_json(ruta).get("notas") or []
    corte = orden_de_version(ultima) if ultima else None
    nuevas_ = [n for n in notas if isinstance(n, dict) and (corte is None or orden_de_version(n.get("versao")) > corte)]
    if corte is None:
        nuevas_ = sorted(nuevas_, key=lambda n: orden_de_version(n.get("versao")))[-1:]
    return sorted(nuevas_, key=lambda n: orden_de_version(n.get("versao")))


def ultima_nota(copia):
    ruta = existe(copia / "novidades/notas.json")
    if not ruta:
        return None
    notas = [n for n in leer_json(ruta).get("notas") or [] if isinstance(n, dict)]
    return max((n.get("versao") for n in notas), key=orden_de_version, default=None)


# ── El motor ─────────────────────────────────────────────────────────────────────────────────────────────────────────────

def motor_de_la_app():
    m = json.loads(JUEGO.read_text(encoding="utf-8")).get("motor") or {}
    return m.get("contenido"), m.get("rev")


CODIGO_JS = re.compile(r"[;{}]|=>|\breturn\b|\bfunction\b|\blet\b|\bconst\b|&&|\|\|")


def textos_de_js(js):
    """Los textos en prosa del código del motor (20 caracteres o más, con espacios y sin código): las descripciones de cada mecánica
    y de dónde sale (su archivo del juego), sin los números de línea, que se corren con cualquier cambio."""
    todos = set()
    for patron in (r'"((?:[^"\\\n]|\\.){20,})"', r"`((?:[^`\\]|\\.){20,})`"):
        todos |= set(m.group(1) for m in re.finditer(patron, js))
    return sorted(set(re.sub(r":\d+(?:-\d+)?", ":…", x) for x in todos if x.count(" ") >= 3 and not CODIGO_JS.search(x)))


def motor_js(copia):
    ruta = existe(copia / "wiki/motor.js")
    if not ruta:
        return None
    datos = ruta.read_bytes()
    return (gzip.decompress(datos) if ruta.suffix == ".gz" else datos).decode("utf-8", "replace")


def cambios_del_codigo_del_motor(copia, antes):
    """Si el código del motor cambió desde la copia adaptada: (rev de antes, de ahora, textos que entraron, que salieron). Los de
    antes, de herramientas/adaptacion/motor-textos.json (los guarda --marcar); sin ellos, (antes, ahora, None, None)."""
    ahora = (leer_json(copia / "versao.json").get("motor") or {}).get("codigo")
    if not ahora or not antes or ahora == antes:
        return None
    js = motor_js(copia)
    guardados = json.loads(TEXTOS_DEL_MOTOR.read_text(encoding="utf-8")) if TEXTOS_DEL_MOTOR.exists() else {}
    if js is None or guardados.get("codigo") != antes:
        return antes, ahora, None, None
    a, b = set(guardados.get("textos") or []), set(textos_de_js(js))
    return antes, ahora, sorted(b - a), sorted(a - b)


# ── Aplicar los datos ────────────────────────────────────────────────────────────────────────────────────────────────────

def correr(argumentos, nombre):
    r = subprocess.run([sys.executable, "-I", *argumentos], cwd=RAIZ, capture_output=True, text=True, timeout=1800)
    salida = (r.stdout + r.stderr).strip()
    if r.returncode != 0:
        raise RuntimeError(f"{nombre} falló:\n{salida[-3000:]}")
    return salida


def tiers_de_builds():
    """Los tiers de las builds (v1.298, TiersDeBuilds): los calcula otra vez solo si ya no están al día (unos minutos; si no, segundos)."""
    r = subprocess.run(["gradle", "-p", "nucleo", "tiersDeBuilds", "--args=--si-cambiaron", "--console=plain", "-q"], cwd=RAIZ,
                       capture_output=True, text=True, timeout=3000)
    salida = "\n".join(l for l in (r.stdout + r.stderr).splitlines() if not l.startswith("Picked up")).strip()
    if r.returncode != 0:
        raise RuntimeError(f"los tiers de las builds fallaron:\n{salida[-3000:]}")
    return salida


def nombre_de(clave, k, v, juego):
    """Cómo se llama una entrada de juego.json, para el resumen."""
    try:
        if clave == "monstruos":
            return f"{v[1] or v[0]} ({k})"
        if clave == "monstruosMotor":
            m = juego.get("monstruos", {}).get(k)
            return f"{(m[1] or m[0]) if m else k} ({k})"
        if clave == "mapas":
            return f"{v.get('n', k)} ({k})"
        if clave == "habilidades":
            return f"{v[0]} ({k})"
        if clave == "objetos":
            return f"{v[1]} ({v[0]})"
        if isinstance(v, dict):
            return str(v.get("nombre") or v.get("nome") or v.get("id") or k)
    except (IndexError, TypeError, AttributeError):
        pass
    return str(k)


def indexar(clave, valor):
    """Una lista de juego.json como {clave: entrada} si se puede (por id), si no None."""
    if not isinstance(valor, list) or not valor:
        return None
    if all(isinstance(x, list) and x and isinstance(x[0], int) for x in valor):
        return {x[0]: x for x in valor}
    if all(isinstance(x, dict) and "id" in x for x in valor):
        return {x["id"]: x for x in valor}
    return None


def resumen_de_datos(antes, despues):
    """Lo que cambió en juego.json, por clave: [(clave, texto)]."""
    out = []
    for clave in sorted(set(antes) | set(despues)):
        a, b = antes.get(clave), despues.get(clave)
        if a == b:
            continue
        if clave not in antes or clave not in despues:
            out.append((clave, "nueva" if clave not in antes else "ya no está"))
            continue
        ia, ib = (a, b) if isinstance(a, dict) and isinstance(b, dict) else (indexar(clave, a), indexar(clave, b))
        if ia is None or ib is None:
            if isinstance(a, list) and isinstance(b, list):
                distintas = sum(1 for x, y in zip(a, b) if x != y) + abs(len(a) - len(b))
                out.append((clave, f"{distintas} de {max(len(a), len(b))} posiciones distintas"))
            else:
                out.append((clave, f"{json.dumps(a, ensure_ascii=False)[:120]} → {json.dumps(b, ensure_ascii=False)[:120]}"))
            continue
        nuevos = [nombre_de(clave, k, ib[k], despues) for k in ib if k not in ia]
        idos = [nombre_de(clave, k, ia[k], antes) for k in ia if k not in ib]
        otros = [nombre_de(clave, k, ib[k], despues) for k in ib if k in ia and ia[k] != ib[k]]
        partes = []
        for titulo, lista in (("nuevos", nuevos), ("ya no están", idos), ("cambian", otros)):
            if lista:
                partes.append(f"{len(lista)} {titulo}: " + ", ".join(lista[:15]) + (f" y {len(lista) - 15} más" if len(lista) > 15 else ""))
        out.append((clave, "; ".join(partes)))
    return out


def resumen_del_catalogo(antes, despues):
    a, b = antes.get("exatos") or {}, despues.get("exatos") or {}
    ma = set(json.dumps(x, ensure_ascii=False, sort_keys=True) for x in antes.get("modelos") or [])
    mb = set(json.dumps(x, ensure_ascii=False, sort_keys=True) for x in despues.get("modelos") or [])
    return (f"{sum(1 for k in b if k not in a)} textos nuevos, {sum(1 for k in a if k not in b)} que ya no están, "
            f"{sum(1 for k in b if k in a and a[k] != b[k])} con otra traducción; {len(mb - ma)} modelos nuevos y {len(ma - mb)} que ya no están")


def aplicar(copia):
    """Pasa los datos de la copia con las herramientas de siempre. Devuelve (salidas, resumen de juego.json, del catálogo)."""
    motor = existe(copia / "wiki/motor-dados.json")
    tablas = existe(copia / "wiki/tabelas.json")
    if not motor:
        raise RuntimeError("la copia no trae wiki/motor-dados.json")
    juego_antes = json.loads(JUEGO.read_text(encoding="utf-8"))
    cat_antes = json.loads(CATALOGO.read_text(encoding="utf-8")) if CATALOGO.exists() else {}
    salidas = [
        ("wiki-oficial.py", correr(["herramientas/wiki-oficial.py", str(copia / "wiki")], "wiki-oficial.py")),
        # Después de los objetos nuevos (v1.385): las builds oficiales enteras y el bono de cada objeto, como los da la wiki.
        ("equipo-de-builds.py", correr(["herramientas/equipo-de-builds.py", str(copia / "wiki")], "equipo-de-builds.py")),
        ("datos-del-motor.py", correr(["herramientas/datos-del-motor.py", str(motor), "", str(tablas or "")], "datos-del-motor.py")),
        ("pesos-del-motor.py", correr(["herramientas/pesos-del-motor.py", str(motor)], "pesos-del-motor.py")),
    ]
    cat_despues = json.loads(CATALOGO.read_text(encoding="utf-8")) if CATALOGO.exists() else {}
    catalogo = None
    if cat_despues != cat_antes:
        salidas.append(("casos-del-catalogo.py", correr(["herramientas/casos-del-catalogo.py"], "casos-del-catalogo.py")))
        catalogo = resumen_del_catalogo(cat_antes, cat_despues)
    salidas.append(("tiers de las builds", tiers_de_builds()))
    return salidas, resumen_de_datos(juego_antes, json.loads(JUEGO.read_text(encoding="utf-8"))), catalogo


# ── Pruebas ──────────────────────────────────────────────────────────────────────────────────────────────────────────────

def pruebas():
    """Las pruebas del núcleo y, desde la v1.310, las de la caza (lo que se conecta y juega, que también se compila sin Android):
    (archivos, pruebas, [(prueba, mensaje)] de las que fallan, salida de gradle si alguna de las dos no dio resultados)."""
    archivos, total, fallas, sin_resultados = [], 0, [], None
    for modulo in ("nucleo", "caza"):
        resultados = RAIZ / modulo / "build/test-results/test"
        if resultados.exists():
            shutil.rmtree(resultados)
        r = subprocess.run(["gradle", "-p", modulo, "test", "--console=plain", "-q"], cwd=RAIZ, capture_output=True, text=True,
                           timeout=3000)
        estos = sorted(glob.glob(str(resultados / "*.xml")))
        antes = len(fallas)
        for a in estos:
            raiz = ET.parse(a).getroot()
            total += int(raiz.get("tests", 0))
            for caso in raiz.iter("testcase"):
                for f in list(caso.iter("failure")) + list(caso.iter("error")):
                    mensaje = (f.get("message") or f.text or "").strip().splitlines()
                    fallas.append((f"{caso.get('classname', '').rsplit('.', 1)[-1]}.{caso.get('name')}", (mensaje[0] if mensaje else "")[:300]))
        archivos += estos
        if not (estos and (r.returncode == 0 or len(fallas) > antes)) and sin_resultados is None:
            sin_resultados = f"({modulo}) " + (r.stdout + r.stderr)[-3000:]
    return len(archivos), total, fallas, sin_resultados


# ── Versión e informe ────────────────────────────────────────────────────────────────────────────────────────────────────

def version_siguiente():
    vistas = [int(m) for m in re.findall(r"^## .*\(v1\.(\d+)[,)]", ESPECIFICACION.read_text(encoding="utf-8"), re.M)]
    return f"v1.{max(vistas) + 1}" if vistas else None


def lista(xs, n=MAX_LISTA):
    xs = list(xs)
    return xs[:n] + ([f"… y {len(xs) - n} más"] if len(xs) > n else [])


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--copia", default="/tmp/cliente")
    ap.add_argument("--bajar", action="store_true")
    ap.add_argument("--aplicar", action="store_true")
    ap.add_argument("--pruebas", action="store_true")
    ap.add_argument("--informe")
    ap.add_argument("--marcar", action="store_true")
    args = ap.parse_args()
    copia = pathlib.Path(args.copia)
    salida = NADA
    md = []

    def decir(texto=""):
        print(texto)
        md.append(texto)

    try:
        if args.bajar:
            bajar(copia)
        if not (copia / "versao.json").exists():
            raise RuntimeError(f"no hay copia del cliente en {copia} (con --bajar se baja de la rama {RAMA_COPIA})")
        versao = leer_json(copia / "versao.json")
        est = estado()
        antes = est.get("copia") or {}
        motor = versao.get("motor") or {}

        decir("# La app y el juego de ahora")
        decir()
        decir(f"- Copia del cliente: {versao.get('cliente')} (copiada el {versao.get('copiadoEn')}), wiki {versao.get('wiki')}, "
              f"motor contenido {motor.get('contenido')} rev {motor.get('rev')} (código {motor.get('codigo')}).")
        if antes:
            decir(f"- La app se adaptó por última vez con la copia del {antes.get('copiadoEn')} (cliente {antes.get('cliente')}; "
                  f"motor {(antes.get('motor') or {}).get('contenido')}; última nota de parche leída: {est.get('ultimaNota')}).")
        else:
            decir("- No hay `herramientas/adaptacion/estado.json`: cuenta solo lo último del historial y la última nota de parche.")

        hay = []
        rotos = paquetes_rotos(copia)
        if rotos:
            hay.append("paquetes rotos")
            decir()
            decir("## Paquetes que cambiaron (rompen la conexión)")
            decir()
            for lado, nombre, app, ahora in rotos:
                decir(f"- `{lado.upper()}_{nombre}`: la app usa {app}; la copia, " + (f"{ahora}." if ahora else "ya no lo tiene."))

        app_motor = motor_de_la_app()
        if (motor.get("contenido"), motor.get("rev")) != app_motor:
            hay.append("motor")
        if antes and versao.get("wiki") != antes.get("wiki"):
            # Cambia casi a diario (también los textos de las guías): sola no pide adaptar; con --aplicar se ve si cambió algún dato.
            decir(f"- La wiki es otra (rev {antes.get('wiki')} → {versao.get('wiki')}): con `--aplicar` se ve si cambió algún dato.")
        if catalogo_al_dia(copia) is False:
            hay.append("traducción del juego")
        secs = nuevas(copia, antes.get("copiadoEn"))
        if secs:
            hay.append("historial")
            decir()
            decir("## Lo nuevo de la copia (HISTORIAL.md)")
            for s in secs:
                decir()
                decir(f"### {s['titulo']}")
                decir()
                for p in s["puntos"]:
                    decir(p)

        proto = protocolo_de(secs)
        if proto:
            decir()
            decir("## Lo nuevo del protocolo y si la app lo usa")
            decir()
            for clase, cambio, nombre in proto:
                usa = donde_usa(clase, nombre)
                if cambio == "nuevo":
                    nota = "la app lo usa en " + ", ".join(f"`{u}`" for u in usa[:3]) if usa else "la app todavía no lo usa"
                else:
                    nota = ("**la app lo usa** en " + ", ".join(f"`{u}`" for u in usa[:3]) + ": revisar") if usa else "la app no lo usaba"
                decir(f"- {clase} {cambio}: `{nombre}` · {nota}")

        notas = notas_nuevas(copia, est.get("ultimaNota"))
        if notas:
            hay.append("notas")
            decir()
            decir("## Notas de parche nuevas (enteras)")
            for n in notas:
                decir()
                decir(f"### {n.get('titulo') or n.get('versao')} ({n.get('data')})")
                decir()
                decir(texto_de_html(n.get("html")) or (n.get("resumo") or ""))

        codigo = cambios_del_codigo_del_motor(copia, (antes.get("motor") or {}).get("codigo"))
        if codigo:
            hay.append("código del motor")
            de, a, entran, salen = codigo
            decir()
            decir(f"## El código del motor cambió ({de} → {a})")
            decir()
            if entran is None:
                decir("No están los textos del motor de antes (`herramientas/adaptacion/motor-textos.json`, los guarda `--marcar`): "
                      "mirar a mano qué cambió en `wiki/motor.js` (está minificado; buscar las mecánicas que la app imita).")
            else:
                decir(f"Textos del motor que entraron ({len(entran)}) y salieron ({len(salen)}): las descripciones de cada mecánica, con su "
                      "archivo del juego. Con ellos se ve qué fórmulas tocar.")
                for t in lista(entran):
                    decir(f"- entra: `{t[:220]}`")
                for t in lista(salen):
                    decir(f"- sale: `{t[:220]}`")

        if args.aplicar:
            salidas, datos, catalogo = aplicar(copia)
            decir()
            decir("## Datos pasados a la app")
            decir()
            if datos:
                hay.append("datos")
                for clave, texto in datos:
                    decir(f"- `juego.json` · {clave}: {texto}")
            else:
                decir("- `juego.json`: sin cambios.")
            if catalogo:
                hay.append("catálogo")
                decir(f"- `catalogo-es.json` (la traducción del juego): {catalogo}; los casos de `CatalogoOficialV242Test`, armados de nuevo.")
            decir()
            decir("<details><summary>Lo que dijeron las herramientas</summary>")
            decir()
            for nombre, texto in salidas:
                decir(f"**{nombre}**")
                decir()
                decir("```")
                decir("\n".join(texto.splitlines()[-25:]))
                decir("```")
            decir()
            decir("</details>")
        else:
            pendientes = []
            if "motor" in hay:
                pendientes.append(f"el motor de la app es el contenido {app_motor[0]} (rev {app_motor[1]}); el de la copia, el "
                                  f"{motor.get('contenido')} (rev {motor.get('rev')})")
            if "traducción del juego" in hay:
                pendientes.append("la traducción del juego (i18n/es/catalogo.json) no es la de la app")
            if pendientes:
                decir()
                decir("- Datos por pasar (con `--aplicar`): " + "; ".join(pendientes) + ".")

        if args.pruebas:
            archivos, total, fallas, sin = pruebas()
            decir()
            decir("## Pruebas del núcleo y de la caza")
            decir()
            if sin is not None:
                salida = max(salida, ERROR)
                decir("No corrieron (no compila o gradle falló):")
                decir()
                decir("```")
                decir(sin)
                decir("```")
            elif fallas:
                salida = max(salida, FALLAN)
                decir(f"{archivos} archivos de prueba, {total} pruebas, **{len(fallas)} fallan** (las que fijan números del juego se "
                      "corrigen con los datos nuevos; las demás, mirar qué cambió):")
                decir()
                for nombre, mensaje in lista(fallas):
                    decir(f"- `{nombre}`: {mensaje}")
            else:
                decir(f"{archivos} archivos de prueba, {total} pruebas, todas bien.")

        siguiente = version_siguiente()
        decir()
        if hay:
            salida = max(salida, NOVEDADES)
            decir(f"**Hay que adaptar** ({', '.join(hay)}). Versión siguiente: {siguiente}.")
        else:
            decir(f"**Nada que adaptar**: la app ya está con lo que trae la copia del {versao.get('copiadoEn')}.")

        if args.marcar:
            ESTADO.parent.mkdir(parents=True, exist_ok=True)
            nuevo = {"copia": versao, "ultimaNota": ultima_nota(copia) or est.get("ultimaNota"),
                     "marcadoEn": datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d %H:%M UTC")}
            ESTADO.write_text(json.dumps(nuevo, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
            js = motor_js(copia)
            if js is not None:
                TEXTOS_DEL_MOTOR.write_text(json.dumps({"codigo": motor.get("codigo"), "textos": textos_de_js(js)}, ensure_ascii=False,
                                                       indent=0) + "\n", encoding="utf-8")
            print(f"→ {ESTADO.relative_to(RAIZ)}: la app queda adaptada a la copia del {versao.get('copiadoEn')}.")
    except Exception as e:  # noqa: BLE001 — se informa y sale con error
        decir()
        decir(f"**No se pudo**: {e}")
        salida = ERROR

    if args.informe:
        texto = "\n".join(md) + "\n"
        if len(texto) > MAX_INFORME:
            texto = texto[:MAX_INFORME] + "\n\n… (cortado: el informe entero sale en la terminal con `python3 -I herramientas/adaptar.py`)\n"
        pathlib.Path(args.informe).write_text(texto, encoding="utf-8")
    return salida


if __name__ == "__main__":
    sys.exit(main())
