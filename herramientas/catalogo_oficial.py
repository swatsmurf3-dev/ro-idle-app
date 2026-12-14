"""La traducción oficial del juego (v1.240): el catálogo que baja el cliente (i18n/es/catalogo.json.gz de la copia del cliente) y la
manera en que el cliente lo usa, para que la app nombre las cosas como las ve quien juega en español.

El catálogo trae «exatos» (portugués → español, texto por texto) y «modelos» (frases con huecos: «{0} (Sagrado, Nv {1})»). El cliente
(`traduzir` y `buscar` de Online.js) busca así, y aquí igual:
  1. el texto exacto (los espacios seguidos cuentan como uno);
  2. el primer modelo que calce (los de más letras fuera de los huecos primero; a igualdad, el más largo), con cada hueco traducido
     a su vez, salvo los «cru» (que van tal cual) y los números;
  3. por segmentos: partido por «·», «|», «:», paréntesis, corchetes, «/», «×» y los números, cada parte con letras tiene que estar
     en los exactos (o ser un nombre propio, que queda igual);
  4. por lista: partido por «, » o « + »/« - », con tres partes o más.
Hasta 4 niveles de huecos dentro de huecos. Si nada calza, el juego muestra el texto en portugués tal cual: [traducir] devuelve None.
"""
import gzip
import json
import pathlib
import re

LETRA = re.compile(r"[A-Za-zÀ-ÖØ-öø-ÿ]")
NOMBRE_PROPIO = re.compile(r"^[A-Z][A-Za-z'’.-]*(?: [A-Z][A-Za-z'’.-]*)*$")
PROFUNDIDAD = 4
BORDES = re.compile(r"^((?:\s|\^[0-9a-fA-F]{6})*)([\s\S]*?)((?:\s|\^[0-9a-fA-F]{6})*)$")
SEGMENTOS = re.compile(r"(\s*[·•|:()\[\]/×]\s*|\s*[-+]?\d[\d.,]*%?\s*)")
LISTA = re.compile(r"(,\s+|\s+[+-]\s+)")
NUMERO = re.compile(r"^[-+]?\d[\d.,]*%?$")


def normal(t):
    """Como el cliente (`normalizar`): los espacios seguidos cuentan como uno, sin los de los bordes."""
    return re.sub(r"\s+", " ", str(t)).strip()


class Modelo:
    def __init__(self, m, idioma):
        self.pt = normal(m["pt"])
        self.destino = m[idioma]
        self.cru = set(m.get("cru") or [])
        partes = re.split(r"\{(\d+)\}", self.pt)
        literales, grupos, rx = [], [], "^"
        for k, p in enumerate(partes):
            if k % 2 == 0:
                literales.append(p)
                rx += re.escape(p)
                continue
            n = int(p)
            antes = partes[k - 1]
            if antes == "" and k > 1:
                # Dos huecos juntos («{0}{1}»): el primero se lleva todo, el otro queda vacío.
                grupos[-1].append(n)
                continue
            grupos.append([n])
            despues = partes[k + 1] if k + 1 < len(partes) else ""
            rx += "(.*?)" if re.search(r"\S$", antes) or re.match(r"\S", despues) else "(.+?)"
        if not grupos:
            raise ValueError(f"modelo sin hueco: {self.pt}")
        self.letras = sum(1 for ch in "".join(literales) if LETRA.match(ch))
        if self.letras < 4:
            raise ValueError(f"modelo con {self.letras} letras fuera de los huecos: {self.pt}")
        self.grupos = grupos
        self.regex = re.compile(rx + "$")
        self.ancla = max(literales, key=len)


class Catalogo:
    def __init__(self, crudo, idioma="es"):
        if crudo.get("v") != 1 or not isinstance(crudo.get("exatos"), dict) or not isinstance(crudo.get("modelos"), list):
            raise ValueError(f"catálogo de traducción de otra versión ({crudo.get('v')}); se esperaba la 1")
        self.exatos = {normal(k): v for k, v in crudo["exatos"].items() if isinstance(v, str) and v}
        modelos = []
        for m in crudo["modelos"]:
            if isinstance(m, dict) and isinstance(m.get("pt"), str) and isinstance(m.get(idioma), str):
                try:
                    modelos.append(Modelo(m, idioma))
                except ValueError:
                    pass
        modelos.sort(key=lambda m: (-m.letras, -len(m.pt)))
        self.modelos = modelos

    def _hueco(self, texto, prof):
        b = BORDES.match(texto)
        medio = b.group(2)
        if not medio or NUMERO.match(medio) or prof > PROFUNDIDAD or not LETRA.search(medio):
            return texto
        t = self._buscar(normal(medio), prof)
        return texto if t is None else b.group(1) + t + b.group(3)

    def _rellenar(self, modelo, m, prof):
        valores = {}
        for i, grupo in enumerate(modelo.grupos):
            for j, n in enumerate(grupo):
                valores[n] = m.group(i + 1) if j == 0 else ""

        def hueco(x):
            n = int(x.group(1))
            v = valores.get(n)
            if v is None:
                return ""
            return v if n in modelo.cru else self._hueco(v, prof + 1)
        return re.sub(r"\{(\d+)\}", hueco, modelo.destino)

    def _por_segmentos(self, texto):
        partes = SEGMENTOS.split(texto)
        if len(partes) < 2:
            return None
        alguna, out = False, []
        for p in partes:
            if not p:
                continue
            s = p.strip()
            if not LETRA.search(s):
                out.append(p)
                continue
            t = self.exatos.get(normal(s))
            if t is None:
                if NOMBRE_PROPIO.match(s):
                    out.append(p)
                    continue
                return None
            alguna = True
            out.append(p.replace(s, t, 1))
        return "".join(out) if alguna else None

    def _por_lista(self, texto, prof):
        if prof > PROFUNDIDAD:
            return None
        partes = LISTA.split(texto)
        if len(partes) < 3 and not re.match(r"^\d[\d.,]*x\s+", texto):
            return None
        out = []
        for k, p in enumerate(partes):
            if k % 2 == 1:
                out.append(p)
                continue
            c = p.strip()
            if not c:
                return None
            pre = re.match(r"^(\d[\d.,]*x\s+)([\s\S]+)$", c)
            prefijo, resto = (pre.group(1), pre.group(2)) if pre else ("", c)
            if not LETRA.search(resto):
                out.append(p)
                continue
            t = self._buscar(normal(resto), prof + 1)
            if t is None:
                if NOMBRE_PROPIO.match(resto):
                    out.append(p)
                    continue
                return None
            out.append(prefijo + t)
        return "".join(out)

    def _buscar(self, texto, prof):
        t = self.exatos.get(texto)
        if t is not None:
            return t
        for modelo in self.modelos:
            if modelo.ancla and modelo.ancla not in texto:
                continue
            m = modelo.regex.match(texto)
            if m:
                return self._rellenar(modelo, m, prof)
        return self._por_segmentos(texto) or self._por_lista(texto, prof)

    def traducir(self, texto):
        """[texto] (en portugués) como lo muestra el juego en el idioma del catálogo; None si el juego lo deja tal cual."""
        if not isinstance(texto, str) or not texto.strip() or not LETRA.search(texto):
            return None
        return self._buscar(normal(texto), 0)


def cargar(ruta):
    """El catálogo de [ruta] (.json o .json.gz)."""
    p = pathlib.Path(ruta)
    crudo = p.read_bytes()
    return Catalogo(json.loads((gzip.decompress(crudo) if p.suffix == ".gz" else crudo).decode("utf-8")))
