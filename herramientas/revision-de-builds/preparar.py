# Deja en la carpeta de trabajo el motor del juego, sus datos y las fichas de la comunidad: python3 -I preparar.py <wiki de la copia> <carpeta>
import gzip, json, os, shutil, sys, time, urllib.request
wiki, w = sys.argv[1:3]
SITIO = 'https://play.roclassicidle.com.br/ragidle/wiki/'
# Las de herramientas/cliente-del-juego.py: sin ellas el sitio contesta 403.
CABECERAS = {'User-Agent': 'Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36'}

# El motor, con un agregado: su calculadora prueba una habilidad por vez, aunque su simulador acepta una lista. Se le deja sumar las de
# globalThis.__LISTA detrás de la primera (el combo del Monje). Sin esa lista, el motor calcula igual que el original.
motor = gzip.open(wiki + '/motor.js.gz', 'rt', encoding='utf8').read()
A = 'let a=e.skill;return{prioridade:a?[a]:[],niveis:a?new Map([[a,e.nivel??1]]):new Map,'
B = 'let a=e.skill,X=a?(globalThis.__LISTA||[]):[];return{prioridade:a?[a,...X.map(x=>x[0])]:[],niveis:a?new Map([[a,e.nivel??1],...X]):new Map,'
if motor.count(A) == 1: motor = motor.replace(A, B)
else: print('OJO: cambió el código del motor y no se le pudo agregar la lista de habilidades: todo vale menos las medidas con LISTAS (el combo).')
open(w + '/motor/motor.mjs', 'w', encoding='utf8').write(motor)

for f in 'builds classes itens mapas monstros motor-dados skills tabelas'.split():
    d = '%s/cliente-nuevo/%s.json' % (w, f)
    if os.path.exists('%s/%s.json.gz' % (wiki, f)): open(d, 'wb').write(gzip.open('%s/%s.json.gz' % (wiki, f)).read())
    else: shutil.copy('%s/%s.json' % (wiki, f), d)

# La copia trae solo el índice de «Builds da comunidade»; las fichas por clase, del sitio del juego. Lo ya bajado con esa revisión se queda.
os.makedirs(w + '/comunidad', exist_ok=True)
indice = json.load(open(wiki + '/comunidade.json', encoding='utf8')); bajadas = 0
for c in indice['classes']:
    d = '%s/comunidad/%s.json' % (w, os.path.basename(c['id']))
    if os.path.exists(d) and json.load(open(d, encoding='utf8')).get('rev') == c['revArquivo']: continue
    pedido = urllib.request.Request('%s%s?rev=%s' % (SITIO, c['arquivo'], c['revArquivo']), headers=CABECERAS)
    with urllib.request.urlopen(pedido, timeout=60) as r: texto = r.read()
    json.loads(texto); open(d, 'wb').write(texto); bajadas += 1; time.sleep(0.3)
print('comunidad: %d clases (medida el %s), %d bajadas ahora' % (len(indice['classes']), indice.get('medidoEm'), bajadas))
