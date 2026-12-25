#!/usr/bin/env python3
"""El equipo medido de cada build (v1.350): de lo que midió medir.mjs a juego.json (`equipoMedido`). Lo corre rehacer.sh.

Uso: python3 -I candidatos.py <carpeta con c_<nivel>_*.json> <salida>   los candidatos (un juego.json con ellos), para ElegirEquipo
     python3 -I candidatos.py [--sumar] --juntar <e0.json> <e1.json> …   lo que eligió ElegirEquipo, a juego.json (--sumar: sin quitar
                                                                           las builds que no se midieron esta vez)

Por ranura, delante lo que mide mejor que la primera de la guía (de tienda de Prontera o de monstruos comunes de un mapa abierto a ese
nivel; nunca del Edén ni de jefes), y lo mejor que se vende si no está ya. Lo de la guía lo deja detrás la app (EquipoMedido).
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
    m = re.search(r'([\d.]+)%', x['t'])
    return 0.0035 * max(0.0, math.log10(float(m.group(1)) / 0.02)) if m else 0.0

def pct(x):
    return ('+' if x >= 0 else '−') + f'{abs(x):.0f} %'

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
    medido = {}
    for f in sorted(glob.glob(os.path.join(carpeta, 'c_*.json'))):
        for b in json.load(open(f, encoding='utf-8')):
            if 'clasificacion' not in b:
                continue
            m = b['mejor']
            for r, c in b['clasificacion'].items():
                # La ranura que ya ocupa otra pieza: el escudo con un arma de dos manos, el casco de abajo con uno de medio y abajo.
                if (r == 'escudo' and m.get('escudo') == m.get('arma')) or (r in ('meio', 'baixo') and m.get(r) and m[r] == m.get('topo')) or (
                        r == 'baixo' and m.get(r) and m[r] == m.get('meio')):
                    continue
                l = c['l']
                guia = next((x for x in sorted(l, key=lambda x: x['guia']) if x['guia'] >= 0), None)
                base = guia['s'] if guia else c['sin']
                mejores = [x for x in l if x['f'] in SIRVE and x['s'] >= base + (MINIMO_ARMA if r == 'arma' else MINIMO) and x['guia'] != 0 and
                           not (r == 'arma' and guia and x['d'] < guia['d'] - ARMA_PIERDE)]
                mejores = sorted(mejores, key=lambda x: -(x['s'] + facil(x)))[:CUANTAS]
                if not mejores:
                    continue
                # Lo mejor que se vende, para comprarlo mientras cae lo otro, si le gana a lo que se vende de la guía.
                deTienda = [x for x in l if x['f'] == 'plaza']
                if deTienda and deTienda[0] not in mejores and deTienda[0]['guia'] < 0 and not any(x['f'] == 'plaza' for x in mejores):
                    mejores.append(deTienda[0])
                def porque(p):
                    if not guia:
                        return f"Medido con el motor a nivel {b['nivel']}, con lo demás puesto: la que más suma en una ranura que la guía dejaba vacía."
                    d = ((1 + p['d'] / 100) / (1 + guia['d'] / 100) - 1) * 100
                    a = ((1 + p['a'] / 100) / (1 + guia['a'] / 100) - 1) * 100
                    return f"Medido con el motor a nivel {b['nivel']}, con lo demás puesto: frente a {nombre[guia['id']]}, daño {pct(d)} y aguante {pct(a)}."
                # Con el porqué de cada una: la medida de la app (ElegirEquipo) puede poner otra delante.
                por = {str(x['id']): porque(x) for x in mejores}
                fila = [b['nivel'], CLAVE[r], [x['id'] for x in mejores], por[str(mejores[0]['id'])], por]
                medido.setdefault(b['id'], []).append(fila)
                if r == 'ac1':   # El otro accesorio: el que quedó con este en lo mejor (los dos de un conjunto), y detrás los mismos.
                    otro = next((x['id'] for x in l if x['id'] == m.get('ac2') and x['f'] in SIRVE), None)
                    ids = [otro] if otro else []
                    medido[b['id']].append([b['nivel'], CLAVE[r], ids + [i for i in fila[2] if i not in ids], por.get(str(otro), fila[3]), por])
    for b in [b for b in CURAN if b in medido]:
        filas = [f for f in medido.get(b, []) if f[1] != 'acessorio' or f[0] != 95]
        otros = list(dict.fromkeys(i for f in medido.get(b, []) if f[1] == 'acessorio' and f[0] == 95 for i in f[2] if i not in ROSARIOS))
        medido[b] = filas + [[95, 'acessorio', [ANILLO] + otros, POR_EL_ANILLO.format('el Rosario o el Clip')],
                             [95, 'acessorio', ROSARIOS, POR_EL_ANILLO.format('el Anillo espiritual')]]
    j['equipoMedido'] = {k: medido[k] for k in sorted(medido)}
    escribir(j, salida)

if __name__ == '__main__':
    main()
