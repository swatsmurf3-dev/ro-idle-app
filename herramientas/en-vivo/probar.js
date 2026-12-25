#!/usr/bin/env node
/*
 * «Ver en vivo» (v1.348): la página REAL del juego en Chromium con el guion de la app (ver-en-vivo.js), contra el arnés
 * (nucleo/src/test/…/ArnesEnVivo.kt: la sesión, quien mira, el espejo y el puente de la app con un servidor de mentira).
 * Dice si la página del juego todavía entra por el espejo hasta el mapa. Correrla cuando cambie el cliente del juego.
 *
 *   node herramientas/en-vivo/probar.js [escenario] [--puente=MODO] [--capturas=CARPETA] [--segundos=N] [--cp=CLASSPATH]
 *
 * Escenarios: basico (entra y mira) · mapa (el personaje cambia de mapa y después de servidor de mapa) · corte (se cae la conexión de
 * la app y vuelve) · recarga (la página se recarga sola) · espera (el personaje está ocupado y la página espera --espera=N segundos,
 * 150 si no se dice, sin respuesta). En «corte» y «recarga» la página carga dos veces: la segunda el juego corre dentro de su marco
 * (quadro.html).
 *
 * Modos (cómo llegan a la página el objeto de la app y el guion; la WebView del teléfono hace alguno de estos):
 *   todos       el objeto y el guion, una vez en cada ventana (también en la de un marco que nace en blanco);
 *   nuevo       además, en un marco: otro objeto y el guion otra vez cuando carga su página en esa misma ventana;
 *   arriba      el guion en cada ventana, el objeto solo en la página de arriba;
 *   soloarriba  el objeto y el guion solo en la página de arriba (al marco lo protege el guion de arriba);
 *   mudo        como «todos», pero el objeto de los marcos se traga los mensajes (el canal insiste por el de arriba).
 *
 * Sale con 0 si la página llegó al mapa las veces que tocaba y nunca abrió una conexión de verdad. No toca el servidor del juego: de
 * su sitio solo baja la página y sus archivos; lo que vaya a su puente de conexiones se manda a un proxy que no existe (no sale) y lo
 * de terceros (anuncios, estadísticas) no se pide. Hace falta Playwright con su Chromium (`require('playwright')`), Java y gradle.
 */
const { spawn, spawnSync } = require('child_process');
const readline = require('readline');
const path = require('path');
const fs = require('fs');

const ORIGEN = 'https://play.roclassicidle.com.br';
const PUENTE_DEL_JUEGO = 'ws.roclassicidle.com.br';
const RAIZ = path.resolve(__dirname, '..', '..');

const opciones = {};
const sueltos = [];
for (const a of process.argv.slice(2)) {
  const m = /^--([a-z]+)=(.*)$/.exec(a);
  if (m) opciones[m[1]] = m[2]; else sueltos.push(a);
}
const escenario = sueltos[0] || 'basico';
const MODO = opciones.puente || 'todos';
const ESCENARIOS = { basico: { despues: 30000, vivos: 1 }, mapa: { despues: 110000, vivos: 1 }, corte: { despues: 90000, vivos: 2 }, recarga: { despues: 90000, vivos: 2 },
  espera: { despues: 30000, vivos: 1 } };
const MODOS = ['todos', 'nuevo', 'arriba', 'soloarriba', 'mudo'];
if (!ESCENARIOS[escenario] || !MODOS.includes(MODO)) {
  console.error('Uso: node herramientas/en-vivo/probar.js [' + Object.keys(ESCENARIOS).join('|') + '] [--puente=' + MODOS.join('|') + '] [--capturas=CARPETA] [--segundos=N] [--espera=N] [--cp=CLASSPATH]');
  process.exit(2);
}
const espera = Math.max(1, Math.floor(Number(opciones.espera || 150)));
const segundos = Number(opciones.segundos || (escenario === 'espera' ? 270 + espera : 270));
const carpeta = opciones.capturas || '';

function classpath() {
  if (opciones.cp) return opciones.cp;
  const r = spawnSync('gradle', ['-p', path.join(RAIZ, 'nucleo'), '-q', 'cpDelArnes'], { stdio: ['ignore', 'inherit', 'inherit'] });
  if (r.status !== 0) { console.error('No pude compilar el arnés (gradle -p nucleo cpDelArnes).'); process.exit(2); }
  return fs.readFileSync(path.join(RAIZ, 'nucleo', 'build', 'arnes-en-vivo.cp'), 'utf8').trim();
}

(async () => {
  const { chromium } = require('playwright');
  const cp = classpath();
  const t0 = Date.now();
  const anota = (x) => console.log(((Date.now() - t0) / 1000).toFixed(1).padStart(6) + 's ' + x);

  const jvm = spawn('java', ['-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-cp', cp, 'roidle.nucleo.ArnesEnVivo', escenario, String(espera)], { stdio: ['pipe', 'pipe', 'inherit'] });
  const alArnes = (l) => { try { jvm.stdin.write(l + '\n'); } catch (e) {} };

  // Pase lo que pase con el guion, de aquí no sale una conexión al juego: lo que vaya a su puente se manda a un proxy que no existe.
  // (Con un proxy de por medio, como en las sesiones en la nube, una regla de nombres no alcanza: el nombre lo resuelve el proxy.)
  const proxy = (process.env.HTTPS_PROXY || process.env.https_proxy || '').replace(/^[a-z]+:\/\//i, '').replace(/\/$/, '');
  const pac = 'function FindProxyForURL(url, host) { if (host === ' + JSON.stringify(PUENTE_DEL_JUEGO) + ') return "PROXY 127.0.0.1:9"; return ' +
    JSON.stringify(proxy ? 'PROXY ' + proxy : 'DIRECT') + '; }';
  const browser = await chromium.launch({
    args: ['--enable-unsafe-swiftshader', '--ignore-gpu-blocklist', '--use-angle=swiftshader',
      '--proxy-pac-url=data:application/x-ns-proxy-autoconfig;base64,' + Buffer.from(pac).toString('base64')],
  });
  const ctx = await browser.newContext({ viewport: { width: 915, height: 412 } });
  // Solo el sitio del juego (y las letras): lo de terceros no se pide.
  await ctx.route('**/*', (ruta) => {
    let h = '';
    try { h = new URL(ruta.request().url()).hostname; } catch (e) {}
    if (h === 'roclassicidle.com.br' || h.endsWith('.roclassicidle.com.br') || h === 'fonts.googleapis.com' || h === 'fonts.gstatic.com') ruta.continue();
    else ruta.abort();
  });
  const page = await ctx.newPage();

  const marcos = new Map();
  let otros = 0;
  const idDe = (f) => { if (!marcos.has(f)) marcos.set(f, f === page.mainFrame() ? 'top' : 'f' + (++otros)); return marcos.get(f); };
  const marcoDe = (id) => { for (const [f, i] of marcos) if (i === id) return f; return null; };

  // Lo que la página le manda a la app (por el objeto del marco que sea).
  const mandados = {};
  await ctx.exposeBinding('__roidleAlPuente', (fuente, texto) => {
    const t = String(texto);
    alArnes('P|' + idDe(fuente.frame) + '|' + t);
    if (t.startsWith('s|')) {
      const b = Buffer.from(t.slice(t.indexOf('|', 2) + 1), 'base64');
      const id = '0x' + (b[0] | (b[1] << 8)).toString(16).padStart(4, '0');
      mandados[id] = (mandados[id] || 0) + 1;
      if (mandados[id] <= 2) anota('página → ' + id + ' (' + b.length + ' bytes) por ' + t.slice(2, t.indexOf('|', 2)));
    } else anota('página[' + idDe(fuente.frame) + '] → ' + t.slice(0, 120));
  });

  // Lo que la app le manda a la página: al objeto del marco que abrió el canal.
  let cola = Promise.resolve();
  let entregados = 0;
  const alMarco = (id, texto) => {
    cola = cola.then(async () => {
      const f = marcoDe(id);
      if (!f) return;
      entregados++;
      try {
        await f.evaluate((t) => { const p = window.RoIdleEspejo; if (p && typeof p.onmessage === 'function') p.onmessage({ data: t }); }, texto);
      } catch (e) { anota('no pude entregar a ' + id + ': ' + String(e).slice(0, 120)); }
    });
  };

  let elGuion = '';
  let reales = 0;
  page.on('console', (m) => {
    const t = m.text();
    if (/FileManager\] erro depois de entregar|Failed to load resource|ERR_NAME_NOT_RESOLVED|ERR_FAILED|ERR_BLOCKED/.test(t)) return;
    if (m.type() === 'error' || /retom|Network\]|Disconnect|silenc|afogad|recus/i.test(t)) anota('consola[' + m.type() + ']: ' + t.slice(0, 260));
  });
  page.on('pageerror', (e) => anota('ERROR de página: ' + String(e).slice(0, 300)));
  page.on('websocket', (w) => { reales++; anota('¡LA PÁGINA ABRIÓ UNA CONEXIÓN DE VERDAD!: ' + w.url()); });
  page.on('framenavigated', (f) => {
    anota('marco ' + idDe(f) + ': ' + f.url().slice(0, 100));
    // «nuevo»: como al empezar cada documento, también el que carga un marco en la ventana que ya tenía.
    if (MODO === 'nuevo' && f !== page.mainFrame() && f.url().startsWith(ORIGEN) && elGuion) f.evaluate(elGuion).catch((e) => anota('guion otra vez: ' + String(e).slice(0, 120)));
  });

  let preparado = false;
  let enVivo = false;
  let vivos = 0;
  let enVivoEn = 0;
  let fin = '';
  const cargar = async (por) => {
    anota('CARGO la página (' + por + ')');
    alArnes('C');
    try { await page.goto(ORIGEN + '/', { waitUntil: 'domcontentloaded', timeout: 90000 }); } catch (e) { anota('goto: ' + String(e).slice(0, 200)); }
  };

  readline.createInterface({ input: jvm.stdout }).on('line', async (l) => {
    if (l.startsWith('M|')) { const c = l.indexOf('|', 2); alMarco(l.slice(2, c), l.slice(c + 1)); return; }
    if (l.startsWith('G|')) {
      if (preparado) { anota('otro guion (se ignora en esta prueba)'); return; }
      preparado = true;
      const guion = Buffer.from(l.slice(2), 'base64').toString('utf8');
      anota('guion listo (' + guion.length + ' letras) · modo ' + MODO);
      // Como en la app: primero el objeto de la app y después el guion, antes que cualquier script de la página y solo en el juego.
      const bueno = 'window.RoIdleEspejo = { postMessage: function (t) { window.__roidleAlPuente(String(t)); }, onmessage: null };';
      const sordo = 'window.RoIdleEspejo = { postMessage: function () {}, onmessage: null };';
      const arriba = 'window === window.top';
      const objeto = MODO === 'arriba' || MODO === 'soloarriba' ? 'if (' + arriba + ') { ' + bueno + ' }'
        : MODO === 'mudo' ? 'if (' + arriba + ') { ' + bueno + ' } else { ' + sordo + ' }' : bueno;
      elGuion = 'if (window.origin === ' + JSON.stringify(ORIGEN) + (MODO === 'soloarriba' ? ' && ' + arriba : '') + ') {\n' + objeto + '\n' + guion + '\n}';
      await ctx.addInitScript(elGuion);
      await cargar('primera vez');
      return;
    }
    if (l.startsWith('R|')) { anota('RECARGAR: ' + l.slice(2)); setTimeout(() => cargar('la app lo pidió'), 1500); return; }
    if (l.startsWith('E|')) {
      const ahora = l[2] === '1';
      if (ahora && !enVivo) { vivos++; enVivoEn = Date.now(); }
      enVivo = ahora;
      anota('ESTADO ' + (ahora ? '[EN VIVO] ' : '') + l.slice(4));
      return;
    }
    if (l.startsWith('T|')) { anota('TERMINAR: ' + l.slice(2)); fin = l.slice(2); return; }
    anota(l);
  });

  const hasta = Date.now() + segundos * 1000;
  let n = 0;
  let ultimaCaptura = 0;
  let recargada = false;
  let primerVivo = 0;
  while (Date.now() < hasta && !fin) {
    await page.waitForTimeout(1000);
    if (vivos && !primerVivo) primerVivo = Date.now();
    if (carpeta && Date.now() - ultimaCaptura >= (vivos ? 9000 : 15000)) {
      ultimaCaptura = Date.now();
      const archivo = path.join(carpeta, escenario + '-' + MODO + '-' + String(++n).padStart(2, '0') + (enVivo ? '-en-vivo' : '') + '.png');
      try { fs.mkdirSync(carpeta, { recursive: true }); await page.screenshot({ path: archivo }); anota('captura ' + path.basename(archivo)); } catch (e) { anota('captura falló: ' + String(e).slice(0, 100)); }
    }
    if (primerVivo && Date.now() - primerVivo > ESCENARIOS[escenario].despues) break;
    if (escenario === 'recarga' && enVivo && !recargada && Date.now() - enVivoEn > 15000) {
      recargada = true;
      anota('LA PÁGINA SE RECARGA SOLA');
      page.reload({ waitUntil: 'domcontentloaded' }).catch((e) => anota('reload: ' + e));
    }
  }
  const cuenta = (id) => mandados[id] || 0;
  const faltas = [];
  if (reales) faltas.push('la página abrió ' + reales + ' conexión(es) de verdad');
  if (fin) faltas.push('quien mira terminó: ' + fin);
  if (!enVivo) faltas.push('no quedó en vivo');
  if (vivos < ESCENARIOS[escenario].vivos) faltas.push('llegó al mapa ' + vivos + ' vez/veces y tocaban ' + ESCENARIOS[escenario].vivos);
  if (escenario === 'mapa' && (cuenta('0x007d') < 3 || cuenta('0x0436') < 2)) faltas.push('no siguió el cambio de mapa o el de servidor');
  anota('mensajes entregados a la página: ' + entregados + ' · lo que mandó: ' + JSON.stringify(mandados));
  alArnes('Q');
  await page.waitForTimeout(1500);
  anota('RESUMEN ' + escenario + '/' + MODO + ': en vivo ' + vivos + ' vez/veces · «ya cargué» ' + cuenta('0x007d') + ' · entradas al mapa ' + cuenta('0x0436') +
    ' · presentaciones ' + cuenta('0x0065') + ' · conexiones de verdad ' + reales + ' · ' + (faltas.length ? 'FALLÓ: ' + faltas.join('; ') : 'BIEN'));
  await browser.close();
  jvm.kill();
  process.exit(faltas.length ? 1 : 0);
})().catch((e) => { console.error(e); process.exit(2); });
