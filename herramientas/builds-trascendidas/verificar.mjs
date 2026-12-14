// Comprueba con el motor cada número que citan los textos de las builds trascendidas.
import { B } from './arnes.mjs';
import { FASES, CASOS, medirCaso } from './numeros.mjs';
function variante(nombre, L, mod, fases = null) {
  const orig = CASOS[nombre].trans, origF = FASES[nombre];
  CASOS[nombre].trans = l => mod(orig(l)); if (fases) FASES[nombre] = fases;
  try { return medirCaso(nombre, L, 'trans'); } finally { CASOS[nombre].trans = orig; FASES[nombre] = origF; }
}
const r = x => Math.round(x * 10) / 10, p = (a, b) => `${a >= b ? '+' : ''}${r((a / b - 1) * 100)}%`;
const linea = (t, m) => `${t}: total ${r(m.total)} [${m.por.map(x => `${x.nombre} ${x.abatesHora}${x.soloGolpe ? '(golpe)' : ''} uso ${x.danoUso} pot ${x.golesHp}`).join(' | ')}]`;
const que = process.argv[2] ?? 'todo';
if (que === 'todo' || que === 'lorde') {
  for (const L of [70, 85, 99]) {
    const t = medirCaso('lorde', L, 'trans');
    const sp = variante('lorde', L, c => ({ ...c, skill: 'LK_SPIRALPIERCE', nv: 5, skills: { ...c.skills, LK_SPIRALPIERCE: 5, LK_CONCENTRATION: 1, LK_PARRYING: 1 } }));
    const sinAura = variante('lorde', L, c => ({ ...c, status: [] }));
    const conc = variante('lorde', L, c => ({ ...c, skills: { ...c.skills, LK_CONCENTRATION: 5 }, status: [...c.status, { status: 'Concentration', nivel: 5 }] }));
    console.log(`Lorde ${L}`); console.log(' ', linea('Perforar', t)); console.log(' ', linea('Espiral', sp), p(sp.total, t.total));
    console.log(' ', linea('sin Aura', sinAura), 'Aura:', p(t.total, sinAura.total)); console.log(' ', linea('+Dedicación', conc), p(conc.total, t.total));
  }
  // Al 99: el reparto de los 52 puntos sobre la fase base 74/45/30/90/35/1.
  const K = ['str', 'agi', 'vit', 'int', 'dex', 'luk'];
  for (const [n, f] of [['AGI 54 (elegido)', [86, 99, 74, 54, 30, 90, 35, 1]], ['STR+', [86, 99, 99, 45, 30, 90, 35, 1]], ['DEX+', [86, 99, 74, 45, 30, 90, 60, 1]], ['VIT+', [86, 99, 74, 45, 60, 90, 35, 1]], ['INT+', [86, 99, 74, 45, 30, 99, 45, 1]]]) {
    const fases = [...FASES.lorde.slice(0, -1), f];
    const m = variante('lorde', 99, c => c, fases);
    console.log('  99', n.padEnd(16), m.atr.join('/'), r(m.total), 'pot', r(m.por.reduce((s, x) => s + (x.golesHp ?? 0), 0)));
  }
}
if (que === 'todo' || que === 'paladino') {
  for (const L of [70, 85, 99]) {
    const t = medirCaso('paladino', L, 'trans');
    const sinR = variante('paladino', L, c => ({ ...c, status: c.status.filter(s => s.status !== 'Reflectshield') }));
    const chain = variante('paladino', L, c => ({ ...c, skill: 'PA_SHIELDCHAIN', nv: 5, skills: { ...c.skills, CR_SHIELDCHARGE: 5, CR_SHIELDBOOMERANG: 5, PA_SHIELDCHAIN: 5 } }));
    const press = variante('paladino', L, c => ({ ...c, skill: 'PA_PRESSURE', nv: 5, skills: { ...c.skills, SM_ENDURE: 5, SM_PROVOKE: 5, CR_SHIELDCHARGE: 2, PA_PRESSURE: 5 } }));
    const gc = variante('paladino', L, c => ({ ...c, skill: 'CR_GRANDCROSS', nv: 10, skills: { ...c.skills, CR_GRANDCROSS: 10 } }));
    console.log(`Paladino ${L}`); console.log(' ', linea('Crux', t)); console.log(' ', linea('sin Reflector', sinR), 'Reflector:', t.por.map((x, i) => p(x.abatesHora, sinR.por[i].abatesHora)).join(' '));
    console.log(' ', linea('Choque Rápido', chain), chain.por.map((x, i) => p(x.abatesHora, t.por[i].abatesHora)).join(' '));
    console.log(' ', linea('Gloria Domini', press), p(press.total, t.total)); console.log(' ', linea('Crux Magnum', gc), p(gc.total, t.total));
  }
}
if (que === 'todo' || que === 'atirador') {
  for (const L of [70, 85, 99]) {
    const t = medirCaso('atirador', L, 'trans');
    const vr = nv => variante('atirador', L, c => ({ ...c, skills: { ...c.skills, SN_SIGHT: nv }, status: [{ status: 'Concentrate', nivel: 10 }, ...(nv ? [{ status: 'Truesight', nivel: nv }] : [])] }));
    const v10 = vr(10), v0 = vr(0), v2 = vr(2), v6 = vr(6);
    console.log(`Atirador ${L}`); console.log(' ', linea('VR4', t)); console.log(' ', linea('VR10', v10)); console.log(' ', linea('VR6', v6)); console.log(' ', linea('VR2', v2)); console.log(' ', linea('sin VR', v0), 'VR4:', p(t.total, v0.total));
    const ww = variante('atirador', L, c => ({ ...c, skills: { ...c.skills, SN_WINDWALK: 10 }, status: [...c.status, { status: 'Windwalk', nivel: 10 }] }));
    console.log(' ', linea('+Caminho do Vento', ww), p(ww.total, t.total));
    const sinVR = c => ({ ...c, status: [{ status: 'Concentrate', nivel: 10 }] });
    const ds = variante('atirador', L, sinVR);
    const ss = variante('atirador', L, c => ({ ...sinVR(c), skill: 'SN_SHARPSHOOTING', nv: 5, skills: { ...c.skills, SN_SHARPSHOOTING: 5 } }));
    const fa = variante('atirador', L, c => ({ ...sinVR(c), skill: 'SN_FALCONASSAULT', nv: 5, skills: { ...c.skills, SN_FALCONASSAULT: 5 } }));
    console.log(' ', linea('Ráfaga sin VR', ds)); console.log(' ', linea('Tiro Certero sin VR', ss)); console.log(' ', linea('Asalto sin VR', fa));
  }
}
