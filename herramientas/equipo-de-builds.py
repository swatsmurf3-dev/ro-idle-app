#!/usr/bin/env python3
"""Pone en nucleo/src/main/resources/roidle/nucleo/juego.json las builds oficiales del juego, enteras.

Uso:
    python3 -I herramientas/equipo-de-builds.py CARPETA

CARPETA trae los JSON de la wiki del juego, sueltos o comprimidos (`/tmp/cliente/wiki`, la copia del cliente): builds, itens y skills.
Las builds oficiales (una a tres por clase; las de Francotirador y Asesino Cruzado empiezan al renacer) dicen para quién son, sus puntos a
favor y en contra, los atributos cada diez niveles y, por fase (Inicio, Medio y Final, con sus niveles), qué habilidades se suben, en qué
orden y por qué, y qué va en cada ranura con sus cartas. La app las ofrece enteras en la Guía de builds (v1.385; Angel: «actualices las builds
oficiales ya que hay unas trascendidas también oficiales») y a las suyas les completa con el equipo de la oficial de su clase lo que les falte.

Guarda:
  · buildsOficiales: [{id, classe, nome, camino, resumen, dificultad, costo, recomendada, papel, aFavor, enContra, atributos (la explicación),
    marcos: [[nivel, FUE, AGI, VIT, INT, DES, SUE]], fases: [{nome, de, ate, clase, objetivo, habilidades: [[número, nivel, código, porqué,
    [nivel, nivel de clase] si se aprende con una misión]], parada: [paso, nivel] (hasta dónde alcanzan los puntos si cambia de clase en el nivel
    de clase 40, como hace la app: lo que sigue es para quien se queda hasta el 50), equipo: [[ranura, objeto, [alternativas], porqué]],
    cartas: [[ranura, carta, porqué]]}], orden: [[número, nivel]] (las habilidades como las sube la app), cambiaEn (solo las que dejan la primera
    clase en el nivel de clase 50: CAMBIA_EN_EL_50)}], con los textos en español: los traducidos a mano (herramientas/oficiales-es.json, {portugués: español}) y, si la wiki trae uno
    nuevo, el del traductor, avisando cuáles son para pasarlos a mano;
  · el bono de cada objeto que la wiki lista (índice 10 de cada objeto: {"des": 2}, {"sor": 2, "mdef": 5}…), tal cual lo da el
    juego. Los que la wiki no lista (el equipo del Éden y del Valhalla, que pone eden-del-motor.py con los datos del motor) quedan
    como están: antes se les borraba el bono (v1.219).
Se puede correr las veces que haga falta. No trae la ruta ni los consejos de cada fase: son para quien juega a mano, y de eso se encarga la app.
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


def leer(nombre):
    """El JSON de la wiki, suelto o comprimido (como lo guarda la copia del cliente)."""
    suelto = carpeta / f"{nombre}.json"
    return json.loads(suelto.read_text(encoding="utf-8") if suelto.exists() else gzip.decompress((carpeta / f"{nombre}.json.gz").read_bytes()).decode("utf-8"))


builds = leer("builds")["builds"]
itens = {x["id"]: x for x in leer("itens")["itens"]}
habilidades_wiki = {x["id"]: x for x in leer("skills")["skills"]}
numero = {k: x["num"] for k, x in habilidades_wiki.items()}
A_MANO = json.loads((pathlib.Path(__file__).parent / "oficiales-es.json").read_text(encoding="utf-8"))
objetos = juego["objetos"]
por_id = {o[0]: o for o in objetos}

RANURAS = {"arma", "municao", "topo", "meio", "baixo", "armadura", "escudo", "capa", "calcado", "acessorio"}

# Lo que el traductor general deja en portugués o con otro trato en estos textos cortos (de tú, como la app).
AJUSTES = [
    (r"\bencaixes\b", "ranuras"), (r"\bEncaixes\b", "Ranuras"), (r"\bencaixe\b", "ranura"), (r"\bEncaixe\b", "Ranura"),
    (r"\bcomezo\b", "comienzo"), (r"\bMucho acerto\b", "Mucha precisión"), (r"\bacerto\b", "precisión"),
    (r"\bótimo\b", "excelente"), (r"Un poco de defensa a más", "Un poco más de defensa"), (r" a más\b", " extra"),
    (r"\bmelhores\b", "mejores"), (r"\bmelhor\b", "mejor"), (r"\bdeixa\b", "deja"), (r"\bsofrem\b", "sufren"),
    (r"\ba efectos ruins\b", "efectos malos"), (r"\bruins\b", "malos"), (r"\bmás una\b", "otra"), (r"\bcoloque otra carta de STR nele\b", "ponle otra carta de STR"),
    (r"\bnele\b", "en él"), (r"\bhasta el fim\b", "hasta el final"), (r"\bfim\b", "final"), (r"\bmaioria\b", "mayoría"),
    (r"\bsaindo\b", "saliendo"), (r"\bSe achar un\b", "Si encuentras un"), (r"\brende\b", "rinde"), (r"\bbaixa\b", "baja"),
    (r"\bse caer\b", "si cae"), (r"\bSe caer\b", "Si cae"), (r"\bsi cae un\b", "si cae uno"), (r"\bse usar\b", "si usas"),
    (r"\bpara el Bot aguantar el día intero\b", "para que el Bot aguante el día entero"), (r"\baguenta\b", "aguanta"),
    (r"\baguentar\b", "aguantar"), (r"\bbatem\b", "pegan"), (r"\bbate más\b", "pega más"), (r"\bMantém\b", "Mantiene"),
    (r"\bcresce junto con usted\b", "crece contigo"), (r"\bcresce\b", "crece"), (r"\bintero\b", "entero"),
    (r"\bSandália\b", "Sandalia"), (r"\bDefende\b", "Defiende"), (r"\bde gracia\b", "gratis"), (r"\blevado\b", "recibido"),
    (r"\bRobos\b", "Robots"), (r"\bla Bosque\b", "el Bosque"), (r"\bel Meseta\b", "la Meseta"), (r"\bel Alcantarilla\b", "la Alcantarilla"),
    (r"\bla Pasaje\b", "el Pasaje"), (r"\bde la arma\b", "del arma"), (r"\bla arma\b", "el arma"), (r"\bla la distancia\b", "a distancia"),
    (r"\bque hace usted errar\b", "que te hace fallar"), (r"\bque usted lleva\b", "que recibes"), (r"\bcon usted\b", "contigo"),
    (r"\bpara usted\b", "para ti"), (r"\busted muere menos\b", "mueres menos"), (r"\bque usted tenga\b", "que tengas"),
    (r"\bdónde usted caza\b", "donde cazas"), (r"\bdónde usted va cazar\b", "donde vas a cazar"), (r"\bpuede causar en usted\b", "puede causarte"),
    (r"\bdónde\b", "donde"), (r"\bSigue sendo\b", "Sigue siendo"), (r"\bvalendo\b", "valiendo"),
    (r"\bCompre cuando sobrar zeny\b", "Cómpralo cuando te sobre zeny"), (r"\bun topo de INT\b", "un casco de arriba de INT"),
    (r"\bdobra\b", "duplica"), (r"\bda para usar escudo\b", "permite usar escudo"), (r"\bél cabe\b", "sí cabe"), (r"\btira un poco\b", "quita un poco"),
    (r"\bvira a su\b", "se vuelve tu"), (r"\bBien menos\b", "Mucho menos"), (r"\bCambie\b", "Cambia"), (r"\bcambie\b", "cambia"),
    (r"\bUse dos\b", "Usa dos"), (r"\bUse\b", "Usa"), (r"\buse\b", "usa"), (r"\bColoque\b", "Pon"), (r"\bContinue\b", "Sigue"),
    (r"\bConfira\b", "Revisa"), (r"\bél da INT\b", "da INT"), (r"\bél acepta\b", "acepta"), (r"\bes rara: si cae, excelente\b", "es rara: si cae, mejor"),
    (r"\bdonde usted va upar\b", "donde vas a subir de nivel"), (r"\bque usted caza\b", "que cazas"), (r"\bque usted gana\b", "que ganas"),
    (r"\bmientras usted chuta\b", "mientras pateas"), (r"\bsi no caer, siga sin ella\b", "si no cae, sigue sin ella"),
    (r"\bque usted compra\b", "que compras"), (r"\bque usted usa\b", "que usas"), (r"\bUsted ya tiene de la misión\b", "Ya lo tienes de la misión"),
    (r"\bfácil de achar\b", "fácil de conseguir"), (r"\btopo\b", "casco de arriba"), (r"\bSolo se cambiar\b", "Solo si cambias"),
    (r"\bManteña a\b", "Mantén el"), (r"\bManteña el\b", "Mantén el"), (r"\bManteña\b", "Mantén"), (r"\bEl ranura\b", "La ranura"),
    (r"\bel ranura\b", "la ranura"), (r"\bun ranura\b", "una ranura"), (r"\bMismo gafas\b", "Las mismas gafas"), (r"\bsofre\b", "sufre"),
    (r"\btrava sus skills\b", "bloquea tus habilidades"), (r"\bskills\b", "habilidades"), (r"\bque tenga\b", "que tengas"),
    # v1.219: los textos de la wiki de diciembre («La misma del Início», «las mesmas»).
    (r"\bInício\b", "Inicio"), (r"\bmesmas\b", "mismas"), (r"\bmesmos\b", "mismos"), (r"\bcomezando\b", "empezando"),
    (r"\bLanzamiento Rápida\b", "Lanzamiento Rápido"), (r"\bAsesino cruz\b", "Asesino Cruz"), (r"\bestá en su ruta\b", "está en tu ruta"),
    # v1.251: lo que quedaba a medio traducir; la clase y la carta con su nombre del juego (Asesino Cruzado, Ladrón T., Perseguidor,
    # Mantis). Los atributos, al final.
    (r"\bAsesino Cruz\b", "Asesino Cruzado"), (r"\bHasta el Asesino Cruzado usted usa escudo: el Ladrón T todavía\b",
                                                 "Hasta ser Asesino Cruzado usas escudo: el Ladrón T. todavía"),
    (r"\bPícaro y Acechador\b", "Pícaro y Perseguidor"), (r"\bLouva-a-Dios\b", "Mantis"), (r"\bque a del\b", "que la del"),
    (r"\bVende en tienda\b", "Se vende en tienda"), (r"\bpoña\b", "ponle"),
    (r"\bSi usted todavía tiene las Guantes de la primera vida, usa-las en el lugar\b", "Si todavía tienes los Guantes de la primera vida, úsalos en su lugar"),
    (r"\bSi usted todavía tiene el Broche de la primera vida, usa-el en el lugar\b", "Si todavía tienes el Broche de la primera vida, úsalo en su lugar"),
    (r"\blo que estava vestido en el renacimiento voltou para la mochila\b", "lo que tenías puesto al renacer volvió a la mochila"),
    (r"\bhasta usted tener coisa mejor\b", "hasta que tengas algo mejor"), (r"\bliga el Concentrar\b", "activa el Concentrar"),
    (r"\bel bonificación de él solo viene con las cinco\b", "su bonificación solo llega con las cinco"), (r"\brendem\b", "rinden"),
    (r"\bdaño la la\b", "daño a la"), (r"\b(daño|ataques|extra) la distancia\b", r"\1 a distancia"),
    (r"\bes la carta que más segura\b", "es la carta que más te sostiene"), (r"\bEl Yelmo segura bien\b", "El Yelmo aguanta bien"),
    (r"\bLa ranura segura la\b", "La ranura lleva la"), (r"\bun Diadema\b", "una Diadema"), (r"\bun Capucha con ranura, acepta carta\b", "una Capucha con ranura, lleva carta"),
    (r"\bel Capucha, todavía barata\b", "la Capucha y sigue barata"), (r"^Más defensa, todavía barata\b", "Más defensa y sigue barata"),
    (r"\bsolo vale se aparecer\b", "solo vale la pena si aparece"), (r"\bEl tercer ranura\b", "La tercera ranura"), (r"\bUn ranura\b", "Una ranura"),
    (r"^(Gafas[^.]*\.) Cómpralo\b", r"\1 Cómpralas"), (r"^Gafas simple\b", "Gafas simples"), (r"^Solo se continuar con\b", "Solo si sigues con"),
    (r"\bun de los jefes\b", "uno de los jefes"), (r"\bde la lanzamiento\b", "del lanzamiento"), (r"\bEn la banco\b", "En las pruebas"),
    (r"\brendeu\b", "rindió"), (r"\blanzamiento más corta\b", "lanzamiento más corto"), (r"\bacerta más\b", "aciertas más"),
    (r"\bgolpe que erra no solta Lanza\b", "el golpe que falla no suelta Lanza"), (r"\bprecisión es Lanza saliendo\b", "más precisión, más Lanzas"),
    (r"\bEl halcón solo ataca solo con arco\b", "El halcón solo ataca si llevas arco"),
    (r"\bmás probabilidades del halcón salir\b", "más probabilidades de que salga el halcón"), (r"\bDEX ayuda su precisión y el halcón\b", "DEX ayuda a tu precisión y al halcón"),
    (r"\bpara el halcón salir más\b", "para que el halcón salga más"), (r"\bque trava sus trampas\b", "que bloquea tus trampas"),
    (r"\bBrinco y Anillo Espiritual trocan por INT\b", "El Brinco y el Anillo Espiritual la cambian por INT"),
    (r"^Sigue el mejor hacha fácil de conseguir; refine hasta donde for seguro\b", "Sigue siendo la mejor hacha fácil de conseguir; refínala hasta donde sea seguro"),
    (r"^El mejor hacha\b", "La mejor hacha"), (r"^Sigue el (arco|mejor)\b", r"Sigue siendo el \1"), (r"^Sigue la escopeta\b", "Sigue siendo la escopeta"),
    (r"\by todavía mejora\b", "y además mejora"), (r"\bA Sohee nace\b", "La Sohee aparece"), (r"\bnace en\b", "aparece en"),
    (r"\bRefine el cuanto puder\b", "Refínala todo lo que puedas"), (r"\brefine para más daño\b", "refínala para más daño"), (r"^Refine y cambia\b", "Refínala y cambia"),
    (r"\baumenta el daño de ella\b", "aumenta su daño"), (r"^Bueno casco\b", "Buen casco"), (r"\bque chega gratis\b", "que llega gratis"),
    (r"^Solo mientras usar el Hacha de una mano; tire cuando pegar a Mazo\b", "Solo mientras uses el Hacha de una mano; quítalo cuando pases al Mazo"),
    (r"\bDefensa alta logo cedo\b", "Defensa alta desde el principio"), (r"^Misma defensa de la\b", "La misma defensa que la"),
    (r"\bfácil de manter\b", "fácil de mantener"), (r"^Vida máxima mayor\b", "Más vida máxima"),
    (r"\bpara el Bot aguantar el día entero\b", "para que el Bot aguante el día entero"), (r"\bINT para el SP durar la cacería intera\b", "INT para que el SP dure toda la cacería"),
    (r"\bSP voltando más rápido\b", "el SP vuelve más rápido"), (r"\bpara el medio del rosto\b", "para el centro de la cara"), (r"\bbater\b", "pegar"),
    (r"\bCae en los Goblins\b", "Cae de los Goblins"), (r"\bde el\b", "del"), (r"\bentra en el Fim\b", "entra en la fase Final"),
    (r"\blos alcantarillas\b", "las alcantarillas"), (r"^Solo el Cazador usa\.", "Solo lo usa el Cazador."), (r"\. Daga deja la otra mano libre\b", ". La daga deja la otra mano libre"),
    (r"\bA Inferno entra en el 65 \(vea el Fim\)", "El Inferno entra en el 65 (mira la fase Final)"),
    (r"^Más 50% de daño mágico\b", "50% más de daño mágico"), (r"\bpero mitad del SP máximo\b", "pero la mitad del SP máximo"),
    (r"\bSin ella a build pierde\b", "Sin ella, la build pierde"), (r"(\d+)% a menos de daño\b", r"\1% menos de daño"),
    (r"^Ligero las Kunai\b", "Lleva las Kunai"), (r"\bque sirve del nivel 1\b", "que sirve desde el nivel 1"),
    (r"\bCambia por el elemento que el monstruo sufre\b", "Cambia al elemento que más daña al monstruo"),
    (r"\bel trecho de la ruta dice cual\. Para poupar SP, usa a Shuriken: a común hasta el nivel 19 y a Nebuloso del 20 en diante\b",
     "el tramo de la ruta dice cuál. Para ahorrar SP, usa el Shuriken: el común hasta el nivel 19 y el Nebuloso del 20 en adelante"),
    (r"^Ventisca es de Agua, Onda de Calor de Fuego, Sopro del Viento de Viento, Tierra Negra de Tierra, Veneno Mortal de Veneno\. Vea la ruta\.",
     "La Kunai carámbano es de Agua; la de oleada ardiente, de Fuego; la de viento fuerte, de Viento; la de tierra negra, de Tierra, y la de "
     "veneno mortal, de Veneno. Mira la ruta."),
    # v1.251: los atributos como los abrevia el juego en español (su catálogo: FOR y STR → FUE, DEX → DES, SOR y LUK → SUE), los de la
    # pantalla de la build. Va última: las de arriba todavía dicen STR o DEX.
    (r"(?<!\w)(?:STR|FOR)(?!\w)", "FUE"), (r"(?<!\w)DEX(?!\w)", "DES"), (r"(?<!\w)(?:LUK|SOR)(?!\w)", "SUE"),
]


def ajustar(t):
    for a, b in AJUSTES:
        t = re.sub(a, b, t)
    return t


sin_traducir = []


def es(t):
    """El texto en español: el traducido a mano y, si es nuevo, el del traductor (y se avisa)."""
    t = re.sub(r"\s+", " ", t or "").strip()
    if not t:
        return ""
    if t in A_MANO:
        return A_MANO[t]
    if t not in sin_traducir:
        sin_traducir.append(t)
    return ajustar(traducir(t))


FASES = {"Início": "Inicio", "Meio": "Medio", "Fim": "Final"}
DIFICULTAD = {"Fácil": "Fácil", "Média": "Media", "Difícil": "Difícil"}
COSTO = {"Barato": "Barato", "Médio": "Medio", "Alto": "Alto"}
ATRIBUTOS = ("for", "agi", "vit", "int", "des", "sor")


def de_la_tabla(tabla, valor, que, build):
    if valor not in tabla:
        sys.exit(f"{que} desconocido en {build}: {valor}")
    return tabla[valor]


# Las que la wiki pide llevar hasta el nivel de clase 50 en la primera clase («Troque de classe no nível de classe 50 para ter todos os chutes. Não pode
# sobrar ponto de skill»), y la app les hace caso (v1.388). Con cada una, lo que no puede esperar al final en quien ya cambió en el 40: la Contrapatada entera
# y su postura, que es la que la suelta. Cambiando en el 40 el Maestro de Taekwon gastaba 5 puntos en una patada que nunca salía.
CAMBIA_EN_EL_50 = {"Star_Gladiator/chutes": {"TK_COUNTER", "TK_READYCOUNTER"}}


def orden_de_la_app(b):
    """[(código, nivel, clase)]: las habilidades en el orden en que las sube la app. Cambia de clase en cuanto puede (nivel de clase 40: 39
    puntos), así que de la primera clase llega hasta la parada que da la wiki y lo que sigue queda para el final, por si sobran puntos. Si algo de
    eso lo pide el árbol para una de la segunda clase (Ocultarse, para Caminar por Túneles del Pícaro), va justo antes de la que lo pide. Las de
    CAMBIA_EN_EL_50 aprenden todo lo de su primera clase antes de cambiar: el orden es el mismo, con lo que no puede esperar antes del cambio."""
    antes, despues = [], []
    no_espera = CAMBIA_EN_EL_50.get(b["id"], set())
    for f in b["fases"]:
        parada = f.get("paradaNaTroca")
        for i, s in enumerate(f.get("skills") or []):
            if not parada or i < parada["indice"] or s["skill"] in no_espera:
                antes.append((s["skill"], s["nivel"], f["classe"]))
            else:
                if i == parada["indice"]:
                    antes.append((s["skill"], parada["nivel"], f["classe"]))
                despues.append((s["skill"], s["nivel"], b["fases"][-1]["classe"]))
    orden, niveles = [], {}

    def sube(codigo, nivel, clase):
        if nivel <= niveles.get(codigo, 0):
            return
        for c in habilidades_wiki[codigo].get("classes") or []:
            if c["classe"] == clase:
                for p in c.get("preReq") or []:
                    sube(p["skill"], p["nivel"], clase)
        niveles[codigo] = nivel
        orden.append((codigo, nivel, clase))

    for paso in antes + despues:
        sube(*paso)
    return orden


# Los puntos de habilidad de cada clase hasta que cambia: 39 en las primeras; en la última, con el nivel de clase al máximo, 49 en las segundas y 69
# en las trascendidas y en las que no tienen segunda clase (Pistolero y Ninja); 98 en el Superprincipiante.
PUNTOS = {"Gunslinger": 69, "Ninja": 69, "Supernovice": 98}


def de_mas(b, orden):
    """Cuántos puntos pide la primera clase de más para llegar al cambio en el nivel de clase 40, o en el 50 las que esperan (0 si alcanza)."""
    mision = {s["skill"] for f in b["fases"] for s in f.get("skills") or [] if s.get("missao")}
    primera = b["fases"][0]["classe"]
    if primera in PUNTOS or primera == "Novice":
        return 0
    niveles, n = {}, 0
    for codigo, nivel, clase in orden:
        if clase == primera and codigo != "NV_BASIC" and codigo not in mision:
            n += nivel - niveles.get(codigo, 0)
        niveles[codigo] = nivel
    return max(0, n - (49 if b["id"] in CAMBIA_EN_EL_50 else 39))


def marcos(b):
    """Los atributos cada diez niveles, y los del final a 99 si la wiki los da aparte (el Herrero y el Alquimista paran en 90)."""
    filas = [[m["nivel"]] + [m[a] for a in ATRIBUTOS] for m in b["atributos"]["marcos"]]
    final = [b["atributos"]["final"][a] for a in ATRIBUTOS]
    return filas if filas[-1][0] >= 99 else filas + [[99] + final]


faltan = set()
oficiales = []
for b in builds:
    fases = []
    for f in b["fases"]:
        habilidades = []
        for s in f.get("skills") or []:
            if s["skill"] not in numero:
                sys.exit(f"Habilidad desconocida en {b['id']}: {s['skill']}")
            h = [numero[s["skill"]], s["nivel"], s["skill"], es(s.get("porque"))]
            if s.get("missao"):
                h.append([s["missao"].get("nivelBase") or 0, s["missao"].get("nivelClasse") or 0])
            habilidades.append(h)
        equipo = []
        for e in f.get("equipamento") or []:
            if e["slot"] not in RANURAS:
                sys.exit(f"Ranura desconocida en {b['id']}: {e['slot']}")
            ids = [e["item"]] + list(e.get("alternativas") or [])
            faltan.update(i for i in ids if i not in por_id)
            equipo.append([e["slot"], e["item"], list(e.get("alternativas") or []), es(e.get("porque"))])
        cartas = []
        for c in f.get("cartas") or []:
            faltan.update([c["item"]] if c["item"] not in por_id else [])
            cartas.append([c["slot"], c["item"], es(c.get("porque"))])
        de, ate = f["niveis"]
        fase = {"nome": FASES.get(f["nome"]) or es(f["nome"]), "de": de, "ate": ate, "clase": f["classe"], "objetivo": es(f.get("objetivo")),
                "habilidades": habilidades}
        if f.get("paradaNaTroca"):
            fase["parada"] = [f["paradaNaTroca"]["indice"], f["paradaNaTroca"]["nivel"]]
        fases.append(fase | {"equipo": equipo, "cartas": cartas})
    orden = orden_de_la_app(b)
    if de_mas(b, orden):
        print(f"Aviso: {b['id']} pide {de_mas(b, orden)} puntos de más en la primera clase para cambiar en el nivel de clase 40.")
    oficiales.append({
        "id": b["id"], "classe": b["classe"], "nome": es(b["nome"]), "camino": b["caminho"], "resumen": es(b.get("resumo")),
        "dificultad": de_la_tabla(DIFICULTAD, b["dificuldade"], "Dificultad", b["id"]), "costo": de_la_tabla(COSTO, b["custo"], "Costo", b["id"]),
        "recomendada": bool(b.get("recomendada")), "papel": [es(x) for x in b.get("papel") or []],
        "aFavor": [es(x) for x in b.get("pros") or []], "enContra": [es(x) for x in b.get("contras") or []],
        "atributos": es(b["atributos"].get("explicacao")), "marcos": marcos(b), "fases": fases,
        "orden": [[numero[c], n] for c, n, _ in orden]} | ({"cambiaEn": 50} if b["id"] in CAMBIA_EN_EL_50 else {}))

if faltan:
    print(f"Aviso: {len(faltan)} objetos de las builds no están en juego.json: {sorted(faltan)[:20]}")

# El bono de cada objeto (índice 10). Los objetos van como arreglos posicionales: se rellenan los índices que falten.
# Solo el de los objetos que la wiki lista: los demás (el Éden y el Valhalla, del motor) se dejan como están (v1.219).
con_bono = 0
for o in objetos:
    if o[0] not in itens:
        continue
    bono = (itens.get(o[0]) or {}).get("bonus") or {}
    bono = {k: int(v) for k, v in bono.items() if isinstance(v, (int, float)) and v != 0}
    while len(o) < 10:
        o.append(0 if len(o) in (5, 8, 9) else None)
    if len(o) == 10:
        o.append(bono or None)
    else:
        o[10] = bono or None
    if bono:
        con_bono += 1

juego["buildsOficiales"] = oficiales
destino.write_text(json.dumps(juego, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
piezas = sum(len(f["equipo"]) for b in oficiales for f in b["fases"])
pasos = sum(len(f["habilidades"]) for b in oficiales for f in b["fases"])
print(f"Builds oficiales: {len(oficiales)} ({pasos} pasos de habilidades, {piezas} piezas por fase y ranura). Objetos con bono: {con_bono}.")
if sin_traducir:
    print(f"Textos nuevos sin traducir a mano ({len(sin_traducir)}): van con el traductor. Pasarlos a herramientas/oficiales-es.json, con los nombres "
          "del juego en español, y volver a correr esto:")
    for t in sin_traducir:
        print(f"  · {t}")
