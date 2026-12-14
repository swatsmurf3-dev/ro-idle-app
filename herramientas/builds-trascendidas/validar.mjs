// Valida la parte trascendida de las builds (formato de LEEME.md). Uso: node validar.mjs salida/trascendidas.json [carpeta de las builds base]
// Sale con código 1 si hay ERRORES (lo que el juego no permite o la app no puede seguir); los AVISOS son para revisar.
import * as B from '../builds/base.mjs';
import fs from 'fs';
import path from 'path';

const archivo = process.argv[2], carpetaBase = process.argv[3] ?? '/home/user/ro-idle-app/herramientas/builds-calculadas/salida';
if (!archivo) { console.error('uso: node validar.mjs ARCHIVO.json [CARPETA-DE-LAS-BASE]'); process.exit(2); }
const doc = JSON.parse(fs.readFileSync(archivo, 'utf8'));
const errores = [], avisos = [];
const E = (b, m) => errores.push(`[${b}] ${m}`), A = (b, m) => avisos.push(`[${b}] ${m}`);
const EXTRA = 52;                                  // puntos de atributo de más de la trascendencia (100 al nivel 1 en vez de 48)
const puntos = n => B.puntos(n) + EXTRA;
// La 2ª clase trascendida y la 2ª clase de la que sale (Trascendidas.BASE en el núcleo).
const BASE_DE = { Lord_Knight: 'Knight', Paladin: 'Crusader', High_Priest: 'Priest', Sniper: 'Hunter', High_Wizard: 'Wizard', Professor: 'Sage',
  Whitesmith: 'Blacksmith', Creator: 'Alchemist', Assassin_Cross: 'Assassin', Stalker: 'Rogue', Champion: 'Monk', Clown: 'Bard', Gypsy: 'Dancer' };
// Nunca en una build: el bot la mantendría puesta (Frenesi no deja beber pociones y le quita el HP).
const PROHIBIDAS = { LK_BERSERK: 'Frenesi no deja beber pociones y deja el HP al mínimo al terminar' };
// Nombres en español que la app muestra (los del juego vienen en portugués para las de 2ª trascendida).
const NOMBRES = { LK_AURABLADE: 'Aura de Espada', CR_SHIELDCHARGE: 'Golpe de Escudo', CR_SHIELDBOOMERANG: 'Escudo Bumerán', CR_REFLECTSHIELD: 'Escudo Reflectante',
  KN_SPEARBOOMERANG: 'Lanza Bumerán', SN_SIGHT: 'Visión Total', SN_SHARPSHOOTING: 'Tiro Certero', SN_FALCONASSAULT: 'Asalto del Halcón',
  CG_TAROTCARD: 'Tarot del Destino' };

// Los nombres del juego en español (juego.json › nombresHabilidades, de la traducción oficial): también valen (la Gitana, v1.245).
const JUEGO = path.resolve(carpetaBase, '../../../nucleo/src/main/resources/roidle/nucleo/juego.json');
const OFICIAL = new Map(fs.existsSync(JUEGO) ? Object.entries(JSON.parse(fs.readFileSync(JUEGO, 'utf8')).nombresHabilidades ?? {}).map(([id, n]) => [Number(id), n]) : []);

// Las builds base (las calculadas de la app): de ahí sale el equipo que hereda la trascendida.
const bases = new Map();
for (const f of fs.readdirSync(carpetaBase).filter(f => f.endsWith('.json'))) for (const b of JSON.parse(fs.readFileSync(path.join(carpetaBase, f), 'utf8')).builds ?? []) bases.set(b.id, b);
const deLaApp = new Map(B.DE_LA_APP.map(b => [b.id, b]));

for (const b of doc.builds ?? []) {
  const n = b.id ?? '?';
  for (const k of ['id', 'clase', 'nombre', 'camino', 'resumen', 'fases', 'habilidades', 'etapas', 'cuidados', 'porque', 'calculos'])
    if (b[k] == null || (Array.isArray(b[k]) && b[k].length === 0)) E(n, `falta «${k}»`);
  // ── La build base y el camino ──
  const base = bases.get(b.id) ?? deLaApp.get(b.id);
  if (!base) E(n, `la app no tiene una build ${b.id}: la trascendida es la continuación de una que existe`);
  const finalBase = base?.camino?.[base.camino.length - 1];
  if (BASE_DE[b.clase] == null) E(n, `${b.clase} no es una 2ª clase trascendida`);
  else if (finalBase && finalBase !== BASE_DE[b.clase]) E(n, `${b.clase} sale de ${BASE_DE[b.clase]} y la build base termina en ${finalBase}`);
  const datos = B.CLASES.get(b.clase), primera = datos?.de?.[0];
  const esperado = ['Novice_High', primera, b.clase];
  if (!datos || !primera || !(B.CLASES.get(primera)?.de ?? []).includes('Novice_High')) E(n, `no encuentro el camino trascendido de ${b.clase}`);
  else if (JSON.stringify(b.camino) !== JSON.stringify(esperado)) E(n, `camino ${JSON.stringify(b.camino)}; el del juego es ${JSON.stringify(esperado)}`);
  // ── Atributos por fase (con los 52 de más) ──
  const fases = b.fases ?? [];
  let antes = null, hastaPrev = 0;
  for (const f of fases) {
    if (!Array.isArray(f) || f.length !== 8) { E(n, `fase mal formada ${JSON.stringify(f)} (va [desde, hasta, STR, AGI, VIT, INT, DEX, LUK])`); continue; }
    const [d, h, ...a] = f;
    if (d !== hastaPrev + 1) E(n, `las fases tienen que seguir sin huecos: ${d} después de ${hastaPrev}`);
    if (h < d || h > 99) E(n, `fase ${d}–${h} inválida`);
    if (a.some(v => !Number.isInteger(v) || v < 1 || v > 99)) E(n, `fase ${d}–${h}: atributos entre 1 y 99`);
    const s = puntos(h) - B.costo(a);
    if (s < 0) E(n, `fase ${d}–${h}: no cabe (cuesta ${B.costo(a)} y al ${h} hay ${puntos(h)} puntos trascendido; faltan ${-s})`);
    else if (s > 10) A(n, `fase ${d}–${h}: sobran ${s} puntos al nivel ${h}`);
    if (antes) a.forEach((v, i) => { if (v < antes[i]) E(n, `fase ${d}–${h}: ${['STR', 'AGI', 'VIT', 'INT', 'DEX', 'LUK'][i]} baja de ${antes[i]} a ${v}`); });
    antes = a; hastaPrev = h;
  }
  if (hastaPrev !== 99) E(n, `las fases tienen que llegar al 99 (llegan a ${hastaPrev})`);
  // ── Habilidades: 9 de Aprendiz T, 39 de la 1ª T (cambia al job 40 con todo gastado) y 69 de la 2ª trascendida ──
  if (datos && primera) {
    const arbol = [...(B.CLASES.get('Novice')?.arvore ?? []).map(s => ({ ...s, clase: 'Novice_High' })),
      ...[primera, b.clase].flatMap(c => (B.CLASES.get(c)?.arvore ?? []).map(s => ({ ...s, clase: c })))];
    const enArbol = new Map(arbol.map(s => [s.skill, s]));
    const cambio = datos.troca?.nivelClasse ?? 40;
    const pts = { Novice_High: 9, [primera]: cambio - 1, [b.clase]: (datos.nivelClasseMax ?? 70) - 1 };
    const vistos = new Map();
    for (const h of b.habilidades ?? []) {
      if (!Array.isArray(h) || h.length < 4) { E(n, `habilidad mal formada ${JSON.stringify(h)} (va [id, nivel, "Nombre", "CODIGO"])`); continue; }
      if (vistos.has(h[0])) E(n, `habilidad repetida en «habilidades»: ${h[3]}`);
      vistos.set(h[0], h[1]);
      if (B.SKILL_ID.get(h[3]) !== h[0]) E(n, `${h[3]}: su id es ${B.SKILL_ID.get(h[3])}, no ${h[0]}`);
      const nom = NOMBRES[h[3]] ?? B.nombreHabilidad(h[3]);
      if (h[2] !== nom && h[2] !== OFICIAL.get(h[0])) A(n, `${h[3]}: nombre «${h[2]}» (la app la llama «${nom}»${OFICIAL.has(h[0]) ? ` y el juego «${OFICIAL.get(h[0])}»` : ''})`);
      if (PROHIBIDAS[h[3]]) E(n, `${h[3]} no va: ${PROHIBIDAS[h[3]]}`);
    }
    for (const [id, nv] of b.etapas ?? []) {
      if (!vistos.has(id)) E(n, `etapa con la habilidad ${id} que no está en «habilidades»`);
      else if (nv > vistos.get(id)) E(n, `etapa ${B.SKILL_COD.get(id)} ${nv} pasa del nivel final ${vistos.get(id)} de «habilidades»`);
    }
    const orden = [...(b.etapas ?? []).map(([id, nv]) => ({ id, nv })), ...(b.habilidades ?? []).map(h => ({ id: h[0], nv: h[1] }))];
    const niveles = new Map(), gastado = new Map();
    let deLaPrimera = 0, segundaAntes = false;
    for (const x of orden) {
      const cod = B.SKILL_COD.get(x.id), s = enArbol.get(cod);
      if (!s) { E(n, `${cod ?? x.id}: no está en el árbol de ${esperado.join(' › ')}`); continue; }
      if (s.deMissao) { E(n, `${cod}: es de misión (no gasta puntos y la app no hace esa misión sola)`); continue; }
      if (x.nv > s.nivelMax) E(n, `${cod}: nivel ${x.nv} pasa del máximo ${s.nivelMax}`);
      const ya = niveles.get(cod) ?? 0;
      if (x.nv <= ya) continue;
      for (const p of s.preReq ?? []) if ((niveles.get(p.skill) ?? 0) < p.nivel)
        E(n, `${cod} ${x.nv}: antes pide ${p.skill} ${p.nivel} (tiene ${niveles.get(p.skill) ?? 0} en ese punto del orden)`);
      const p = x.nv - ya;
      niveles.set(cod, x.nv); gastado.set(s.clase, (gastado.get(s.clase) ?? 0) + p);
      if (s.clase === b.clase && deLaPrimera < pts[primera] && !segundaAntes) {
        E(n, `${cod} (de ${b.clase}) aparece con solo ${deLaPrimera} puntos de ${primera} gastados: antes del cambio (job ${cambio}) se gastan los ${pts[primera]}`);
        segundaAntes = true;
      }
      if (s.clase !== 'Novice_High') deLaPrimera += p;
    }
    if ((niveles.get('NV_BASIC') ?? 0) < 9) E(n, 'falta NV_BASIC 9 (el Aprendiz T la pide para la 1ª clase)');
    const total = [...gastado.values()].reduce((a, c) => a + c, 0), permitido = Object.values(pts).reduce((a, c) => a + c, 0);
    if (total > permitido) E(n, `gasta ${total} puntos de habilidad y el camino da ${permitido} (${Object.entries(pts).map(([c, p]) => `${c} ${p}`).join(', ')})`);
    else if (total < permitido) A(n, `usa ${total} de ${permitido} puntos de habilidad (lo que sobre lo gasta la app en relleno)`);
  }
  // ── El equipo que hereda de la base: que lo pueda usar la trascendida ──
  for (const f of base?.equipo ?? []) for (const p of f.piezas ?? []) {
    const [r, id, alt = []] = p;
    for (const x of [id, ...alt]) {
      const w = B.WIKI.get(x);
      if (w && !(w.classesChave ?? []).includes(b.clase)) (x === id ? E : A)(n, `equipo ${f.nombre}: ${w.nome} (${x}, ${r}) no lo puede usar ${b.clase}`);
    }
  }
  if ((b.calculos ?? []).length < 4) A(n, 'menos de 4 cálculos del motor (55, 70, 85 y 99)');
}
console.log(`${archivo}: ${(doc.builds ?? []).length} builds · ${errores.length} errores · ${avisos.length} avisos`);
for (const e of errores) console.log('ERROR ' + e);
for (const a of avisos) console.log('AVISO ' + a);
process.exit(errores.length ? 1 : 0);
