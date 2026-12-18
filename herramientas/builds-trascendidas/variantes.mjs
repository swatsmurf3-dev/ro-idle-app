// Todos los números que citan los textos, con el motor: build trascendida y base por nivel, y las variantes probadas.
// Escribe salida/numeros.json (lo lee disenar.mjs).
import fs from 'fs';
import { B } from './arnes.mjs';
import { FASES, BASE, CASOS, medirCaso } from './numeros.mjs';
import { ajustar } from './fases.mjs';
function variante(nombre, L, mod, fases = null) {
  const orig = CASOS[nombre].trans, origF = FASES[nombre];
  CASOS[nombre].trans = l => mod(orig(l)); if (fases) FASES[nombre] = fases;
  try { return medirCaso(nombre, L, 'trans'); } finally { CASOS[nombre].trans = orig; FASES[nombre] = origF; }
}
const solo = m => ({ total: m.total, atr: m.atr, jobNivel: m.jobNivel, por: m.por.map(x => ({ alvo: x.alvo, nombre: x.nombre, abatesHora: x.abatesHora, danoUso: x.danoUso, golesHp: x.golesHp, hp: x.hp, sp: x.sp, soloGolpe: !!x.soloGolpe })) });
const out = { base: {}, lorde: {}, paladino: {}, atirador: {}, menestrel: {}, gitana: {} };
const que = process.argv[2] ? process.argv[2].split(',') : ['lorde', 'paladino', 'atirador', 'menestrel', 'gitana'];
for (const n of que) {
  out.base[n] = {};
  for (const L of [55, 70, 85, 99]) { out.base[n][L] = { t: solo(medirCaso(n, L, 'trans')), b: solo(medirCaso(n, L, 'base')) }; console.error(n, L, 'listo'); }
}
if (que.includes('lorde')) for (const L of [70, 85, 99]) {
  out.lorde[L] = {
    espiral: solo(variante('lorde', L, c => ({ ...c, skill: 'LK_SPIRALPIERCE', nv: 5, skills: { ...c.skills, LK_SPIRALPIERCE: 5, LK_CONCENTRATION: 1, LK_PARRYING: 1 } }))),
    sinAura: solo(variante('lorde', L, c => ({ ...c, status: [] }))),
    // v1.279: la misma, a pie (sin Montar Peco Peco ni Maestría de Caballería).
    aPie: solo(variante('lorde', L, c => ({ ...c, montado: false, skills: Object.fromEntries(Object.entries(c.skills).filter(([k]) => !['KN_RIDING', 'KN_CAVALIERMASTERY', 'SM_ENDURE'].includes(k))) }))),
    dedicacion: solo(variante('lorde', L, c => ({ ...c, skills: { ...c.skills, LK_CONCENTRATION: 5 }, status: [...c.status, { status: 'Concentration', nivel: 5 }] }))),
  };
  if (L === 99) for (const [k, f] of [['STR', [86, 99, 99, 45, 30, 90, 35, 1]], ['DEX', [86, 99, 74, 45, 30, 90, 60, 1]], ['VIT', [86, 99, 74, 45, 60, 90, 35, 1]], ['INT', [86, 99, 74, 45, 30, 99, 45, 1]]])
    out.lorde[L]['mas' + k] = solo(variante('lorde', 99, c => c, [...FASES.lorde.slice(0, -1), f]));
}
if (que.includes('paladino')) for (const L of [70, 85, 99]) {
  const gcSk = c => ({ ...c.skills, AL_DEMONBANE: 5, CR_REFLECTSHIELD: 4, CR_GRANDCROSS: 10 }), gcSt = [{ status: 'Autoguard', nivel: 10 }, { status: 'Reflectshield', nivel: 4 }];
  out.paladino[L] = {
    sinReflector: solo(variante('paladino', L, c => ({ ...c, status: c.status.filter(s => s.status !== 'Reflectshield') }))),
    choque: solo(variante('paladino', L, c => ({ ...c, skill: 'PA_SHIELDCHAIN', nv: 5, skills: { ...c.skills, CR_SHIELDCHARGE: 5, CR_SHIELDBOOMERANG: 5, PA_SHIELDCHAIN: 5 } }))),
    gloria: solo(variante('paladino', L, c => ({ ...c, skill: 'PA_PRESSURE', nv: 5, skills: { ...c.skills, SM_ENDURE: 5, SM_PROVOKE: 5, CR_SHIELDCHARGE: 2, PA_PRESSURE: 5 } }))),
    magnum: solo(variante('paladino', L, c => ({ ...c, skill: 'CR_GRANDCROSS', nv: 10, skills: { ...c.skills, CR_GRANDCROSS: 10 } }))),
    ...(L >= 85 ? { r4crux: solo(variante('paladino', L, c => ({ ...c, skills: gcSk(c), status: gcSt }))), r4magnum: solo(variante('paladino', L, c => ({ ...c, skills: gcSk(c), status: gcSt, skill: 'CR_GRANDCROSS', nv: 10 }))) } : {}),
  };
}
if (que.includes('atirador')) for (const L of [70, 85, 99]) {
  const vr = nv => solo(variante('atirador', L, c => ({ ...c, skills: { ...c.skills, SN_SIGHT: nv }, status: [{ status: 'Concentrate', nivel: 10 }, ...(nv ? [{ status: 'Truesight', nivel: nv }] : [])] })));
  const sinVR = c => ({ ...c, status: [{ status: 'Concentrate', nivel: 10 }] });
  out.atirador[L] = {
    vr0: vr(0), vr4: vr(4), vr6: vr(6),
    viento: solo(variante('atirador', L, c => ({ ...c, skills: { ...c.skills, SN_WINDWALK: 10 }, status: [...c.status, { status: 'Windwalk', nivel: 10 }] }))),
    rafagaSinVR: solo(variante('atirador', L, sinVR)),
    tiroSinVR: solo(variante('atirador', L, c => ({ ...sinVR(c), skill: 'SN_SHARPSHOOTING', nv: 5, skills: { ...c.skills, SN_SHARPSHOOTING: 5 } }))),
    asaltoSinVR: solo(variante('atirador', L, c => ({ ...sinVR(c), skill: 'SN_FALCONASSAULT', nv: 5, skills: { ...c.skills, SN_FALCONASSAULT: 5 } }))),
  };
}
if (que.includes('menestrel')) {
  // Los 52 puntos: DEX hasta el final o AGI desde el principio (contra DEX hasta el 72 y AGI después), y el 99 con AGI 77 y DEX 99.
  const dexAgi = ajustar(BASE.menestrel, [['dex', 99], ['agi', 99]]), agiDex = ajustar(BASE.menestrel, [['agi', 99], ['dex', 99]]);
  const fin99 = [...FASES.menestrel.slice(0, -1), [87, 99, 1, 77, 30, 50, 99, 4]];
  for (const L of [55, 70, 85, 99]) out.menestrel[L] = { dexAgi: solo(variante('menestrel', L, c => c, dexAgi)), agiDex: solo(variante('menestrel', L, c => c, agiDex)) };
  out.menestrel[99].fin99 = solo(variante('menestrel', 99, c => c, fin99));
}
if (que.includes('gitana')) {
  // Los 52 puntos: DEX hasta el final, AGI desde el principio o DEX hasta el 72 como el Ministril (contra DEX hasta el 58 y AGI
  // después), y el 99 con LUK 7 y AGI 77 (sin el punto de LUK de más para Beso de Diosa).
  const dexAgi = ajustar(BASE.gitana, [['dex', 99], ['agi', 99]]), agiDex = ajustar(BASE.gitana, [['agi', 99], ['dex', 99]]);
  const comoMenestrel = ajustar(BASE.gitana, (i, a) => i < 5 ? [['dex', 99], ['agi', 99]] : [['agi', 99], ['dex', 99], ['luk', 99]]);
  const luk7 = [...FASES.gitana.slice(0, -1), [87, 99, 1, 77, 30, 50, 99, 7]];
  for (const L of [55, 70, 85, 99]) out.gitana[L] = { dexAgi: solo(variante('gitana', L, c => c, dexAgi)), agiDex: solo(variante('gitana', L, c => c, agiDex)), comoMenestrel: solo(variante('gitana', L, c => c, comoMenestrel)) };
  out.gitana[99].luk7 = solo(variante('gitana', 99, c => c, luk7));
}
const f = 'salida/numeros.json', prev = fs.existsSync(f) ? JSON.parse(fs.readFileSync(f, 'utf8')) : {};
for (const k of Object.keys(out)) prev[k] = { ...(prev[k] ?? {}), ...out[k] };
fs.writeFileSync(f, JSON.stringify(prev));
console.error('escrito', f);
