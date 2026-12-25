#!/usr/bin/env python3
"""El equipo medido de cada build (v1.350): de lo que midió medir.mjs a juego.json (`equipoMedido`). Lo corre rehacer.sh.

Uso: python3 -I candidatos.py <carpeta con c_<nivel>_*.json> <salida>   los candidatos (un juego.json con ellos), para ElegirEquipo
     python3 -I candidatos.py [--sumar] --juntar <e0.json> <e1.json> …   lo que eligió ElegirEquipo, a juego.json (--sumar: sin quitar
                                                                           las builds que no se midieron esta vez)

Por ranura, delante lo que mide mejor que la primera de la guía (de tienda de Prontera o de monstruos comunes de un mapa abierto a ese
nivel; nunca del Edén ni de los MVP), y lo mejor que se vende si no está ya. Lo de la guía lo deja detrás la app (EquipoMedido).

Desde la v1.364 hay dos medidas: con lo de los monstruos comunes (c_<nivel>_*.json) y también con lo de los mini jefes y la Guarida de
los Jefes (j_<nivel>_*.json), donde caen los conjuntos de Goibne y de la Bendición de Odín. Delante va lo de la segunda (el equipo entero
que mejor mide, con las piezas de un conjunto que quedó completo primero en su ranura) y detrás lo de la primera que no esté ya: lo que se
pone mientras tanto. Las de un conjunto lo dicen: la medida es con todas puestas, y una sola no suma lo que suma el conjunto.
"""
import glob, json, math, os, re, sys

RAIZ = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
JUEGO = os.path.join(RAIZ, 'nucleo/src/main/resources/roidle/nucleo/juego.json')
CLAVE = {'arma': 'arma', 'escudo': 'escudo', 'topo': 'topo', 'meio': 'meio', 'baixo': 'baixo', 'armadura': 'armadura', 'capa': 'capa',
         'calcado': 'calcado', 'ac1': 'acessorio'}
SIRVE = ('cae', 'plaza')
MINIMO_ARMA = 0.025  # Cambiar el arma principal cuesta más: a la que se va a dejar no se le encajan cartas.
MINIMO = 0.01      # Lo que tiene que ganarle a la primera de la guía (1 % de la nota: daño y, con menos peso, aguante y SP).
CUANTAS = 3
ARMA_PIERDE = 2.0  # El arma es para pegar: una que pega más de un 2 % menos que la de la guía no pasa delante por lo que aguanta.
# Los Sacerdotes que curan: el conjunto del Rosario (o el Clip) con el Anillo espiritual da recuperación de SP +9 % y Magnus Exorcismus +30 %.
# Curar +50 % es solo el daño a los muertos vivientes, no lo que cura (v1.354; la v1.350 lo decía al revés): cura lo mismo que con dos anillos
# y un 2 % más por minuto, por el SP. El Anillo espiritual es de jefes, así que la medida no lo busca, pero la guía pedía dos.
CURAN = ('sacerdote-suporte', 'sacerdote-tu', 'sacerdote-fastcast', 'sacerdote-magnus')
ANILLO, ROSARIOS = 2677, [2608, 2607, 2626]
POR_EL_ANILLO = 'Hace conjunto con {}: recuperación de SP +9 %, Magnus Exorcismus +30 % y daño de Curar +50 % (a los muertos vivientes: lo que cura no cambia). Dos iguales no lo hacen.'

def facil(x):
    '''Lo que suma a la nota conseguirla antes, para decidir entre dos casi iguales: nada una de 0,02 %, más cuanto más cae, y la que se vende.'''
    if x['f'] == 'plaza':
        return 0.008
    if x['f'] == 'mini':   # Un mini jefe sale cada tanto y hay que aguantarlo: que caiga al 10 % no la hace fácil.
        return 0.0
    m = re.search(r'([\d.]+)%', x['t'])
    return 0.0035 * max(0.0, math.log10(float(m.group(1)) / 0.02)) if m else 0.0

def pct(x):
    return ('+' if x >= 0 else '−') + f'{abs(x):.0f} %'

def ocupada(r, m):
    '''La ranura que ya ocupa otra pieza: el escudo con un arma de dos manos, el casco de abajo con uno de medio y abajo.'''
    return (r == 'escudo' and m.get('escudo') == m.get('arma')) or (r in ('meio', 'baixo') and m.get(r) and m[r] == m.get('topo')) or (
        r == 'baixo' and m.get(r) and m[r] == m.get('meio'))

def lista(ids, nombre):
    n = [nombre[i] for i in ids]
    return n[0] if len(n) == 1 else ', '.join(n[:-1]) + ' y ' + n[-1]

def deLaGuia(b, r, nombre):
    '''La pieza de [r] en lo mejor de una medida, si es la primera de la guía: su id y lo que dice la app.'''
    if not b or r not in b['clasificacion'] or ocupada(r, b['mejor']):
        return None
    x = next((x for x in b['clasificacion'][r]['l'] if x['id'] == b['mejor'].get(r)), None)
    if not x or x['guia'] != 0:
        return None
    otras = next(([i for i in c['p'] if i != x['id']] for c in b.get('conjuntos', []) if x['id'] in c['p']), None)
    junto = f" Hace conjunto con {lista(otras, nombre)}: la medida es con todas puestas." if otras else ''
    return x['id'], f"Medido con el motor a nivel {b['nivel']}, con lo demás puesto: de las que se consiguen, la que mejor mide.{junto}"

def porque(b, guia, p, delConjunto, nombre):
    '''Lo que dice la app de la pieza: contra qué se midió y, si es de un conjunto que quedó completo, con cuáles.'''
    junto = f" Hace conjunto con {lista(delConjunto[p['id']], nombre)}: la medida es con todas puestas." if p['id'] in delConjunto else ''
    if not guia:
        return f"Medido con el motor a nivel {b['nivel']}, con lo demás puesto: la que más suma en una ranura que la guía dejaba vacía.{junto}"
    d = ((1 + p['d'] / 100) / (1 + guia['d'] / 100) - 1) * 100
    a = ((1 + p['a'] / 100) / (1 + guia['a'] / 100) - 1) * 100
    return f"Medido con el motor a nivel {b['nivel']}, con lo demás puesto: frente a {nombre[guia['id']]}, daño {pct(d)} y aguante {pct(a)}.{junto}"

def escribir(j, salida):
    with open(salida, 'w', encoding='utf-8') as s:
        s.write(json.dumps(j, ensure_ascii=False, separators=(',', ':')))
    print(f"Equipo medido: {len(j['equipoMedido'])} builds, {sum(len(v) for v in j['equipoMedido'].values())} ranuras.")

def main():
    j = json.load(open(JUEGO, encoding='utf-8'))
    if '--juntar' in sys.argv:
        medido = j.get('equipoMedido', {}) if '--sumar' in sys.argv else {}
        for f in sys.argv[sys.argv.index('--juntar') + 1:]:
            medido.update(json.load(open(f, encoding='utf-8')))
        j['equipoMedido'] = {k: medido[k] for k in sorted(medido)}
        escribir(j, JUEGO)
        return
    carpeta, salida = sys.argv[1:3]
    nombre = {o[0]: o[1] for o in j['objetos']}
    def leer(patron):
        return {(b['id'], b['nivel']): b for f in sorted(glob.glob(os.path.join(carpeta, patron))) for b in json.load(open(f, encoding='utf-8'))
                if 'clasificacion' in b}

    def filas(b, sirve):
        '''Las filas de una medida, por ranura (el accesorio, dos): [nivel, ranura, ids, porqué de la primera, porqué de cada una].'''
        sale = {}
        if not b:
            return sale
        m = b['mejor']
        # De cada pieza de un conjunto que quedó completo en lo mejor, las otras: va delante en su ranura y el porqué lo dice.
        delConjunto = {i: [x for x in c['p'] if x != i] for c in b.get('conjuntos', []) for i in c['p']}
        for r, c in b['clasificacion'].items():
            if ocupada(r, m):
                continue
            l = c['l']
            guia = next((x for x in sorted(l, key=lambda x: x['guia']) if x['guia'] >= 0), None)
            base = guia['s'] if guia else c['sin']
            mejores = [x for x in l if x['f'] in sirve and x['s'] >= base + (MINIMO_ARMA if r == 'arma' else MINIMO) and x['guia'] != 0 and
                       not (r == 'arma' and guia and x['d'] < guia['d'] - ARMA_PIERDE)]
            mejores = sorted(mejores, key=lambda x: (x['id'] not in delConjunto, -(x['s'] + facil(x))))[:CUANTAS]
            if not mejores:
                continue
            # Lo mejor que se vende, para comprarlo mientras cae lo otro, si le gana a lo que se vende de la guía.
            deTienda = [x for x in l if x['f'] == 'plaza']
            if deTienda and deTienda[0] not in mejores and deTienda[0]['guia'] < 0 and not any(x['f'] == 'plaza' for x in mejores):
                mejores.append(deTienda[0])
            # Con el porqué de cada una: la medida de la app (ElegirEquipo) puede poner otra delante.
            por = {str(x['id']): porque(b, guia, x, delConjunto, nombre) for x in mejores}
            fila = [b['nivel'], CLAVE[r], [x['id'] for x in mejores], por[str(mejores[0]['id'])], por]
            sale[r] = [fila]
            if r == 'ac1':   # El otro accesorio: el que quedó con este en lo mejor (los dos de un conjunto), y detrás los mismos.
                otro = next((x['id'] for x in l if x['id'] == m.get('ac2') and x['f'] in sirve), None)
                ids = [otro] if otro else []
                sale[r].append([b['nivel'], CLAVE[r], ids + [i for i in fila[2] if i not in ids], por.get(str(otro), fila[3]), por])
        return sale

    # Dos medidas por build y nivel (v1.364): con lo de los monstruos comunes (c_) y también con lo de los mini jefes y la Guarida (j_). Delante
    # va lo de la segunda, que es el equipo entero que mejor mide (con sus conjuntos completos), y detrás lo de la primera que no esté ya: lo que
    # se pone mientras tanto.
    comunes, conMini = leer('c_*.json'), leer('j_*.json')
    medido = {}
    for clave in sorted(set(comunes) | set(conMini)):
        a, b = filas(conMini.get(clave), SIRVE + ('mini',)), filas(comunes.get(clave), SIRVE)
        for r in sorted(set(a) | set(b), key=list(CLAVE).index):
            fa, fb = a.get(r, []), b.get(r, [])
            # La primera de la guía sigue siendo la mejor con lo de los mini jefes (las Hombreras de Goibne del Asesino, con su conjunto): va
            # delante de lo de los comunes, que si no rompería el conjunto.
            suya = deLaGuia(conMini.get(clave), r, nombre) if not fa and fb and r != 'ac1' else None
            if suya:
                fb[0][2] = [suya[0]] + [i for i in fb[0][2] if i != suya[0]]
                fb[0][3] = suya[1]
                fb[0][4] = {**fb[0][4], str(suya[0]): suya[1]}
            for k in range(max(len(fa), len(fb))):
                if k >= len(fa):
                    fila = fb[k]
                elif k >= len(fb):
                    fila = fa[k]
                else:
                    fila = fa[k]
                    fila[2] = fila[2] + [i for i in fb[k][2] if i not in fila[2]]
                    fila[4] = {**fb[k][4], **fila[4]}
                medido.setdefault(clave[0], []).append(fila)
    for b in [b for b in CURAN if b in medido]:
        filas = [f for f in medido.get(b, []) if f[1] != 'acessorio' or f[0] != 95]
        otros = list(dict.fromkeys(i for f in medido.get(b, []) if f[1] == 'acessorio' and f[0] == 95 for i in f[2] if i not in ROSARIOS))
        medido[b] = filas + [[95, 'acessorio', [ANILLO] + otros, POR_EL_ANILLO.format('el Rosario o el Clip')],
                             [95, 'acessorio', ROSARIOS, POR_EL_ANILLO.format('el Anillo espiritual')]]
    j['equipoMedido'] = {k: medido[k] for k in sorted(medido)}
    escribir(j, salida)

if __name__ == '__main__':
    main()
