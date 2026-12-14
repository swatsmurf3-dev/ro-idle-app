import * as B from '../builds/base.mjs';
import fs from 'fs';
const T = JSON.parse(fs.readFileSync(new URL('../cliente-nuevo/tabelas.json', import.meta.url), 'utf8'));
const razon = new Map();
for (const tramo of T.rotaPorNivel) {
  let b = 0, j = 0;
  for (const mp of tramo.mapas) for (const x of B.monstruosDe(mp.mapa)) {
    const mo = B.MONS.get(x.id); if (!mo) continue;
    const c = x.cantidad ?? 1; b += (mo.exp?.base ?? 0) * c; j += (mo.exp?.classe ?? mo.exp?.job ?? 0) * c;
  }
  for (let n = tramo.de; n <= tramo.ate; n++) razon.set(n, b ? j / b : 0.6);
}
const jobs = new Map(B.D.tabelas.jobs.jobs.map(x => [x.nome, x]));
function simular(curva, clases) {
  // clases: [[nombre, nivelParaCambiar]] ; la última hasta su máximo
  let ci = 0, job = 1, expJob = 0; const out = [];
  for (let n = 1; n < 99; n++) {
    out.push([n, clases[ci][0], job]);
    let gan = curva[n] * (razon.get(n) ?? 0.6);
    while (gan > 0) {
      const [nom, cambio] = clases[ci];
      const tabla = jobs.get(nom).expClasse.valores;
      const max = jobs.get(nom).nivelClasseMaximo;
      if (cambio && job >= cambio && ci < clases.length - 1) { ci++; job = 1; expJob = 0; continue; }
      if (job >= max) break;
      const falta = tabla[job - 1] - expJob;
      if (gan >= falta) { gan -= falta; job++; expJob = 0; } else { expJob += gan; gan = 0; }
    }
  }
  out.push([99, clases[ci][0], job]);
  return out;
}
const norm = simular(T.curvaDeExp.normal, [['Novice', 10], ['Swordman', 40], ['Knight', null]]);
const tran = simular(T.curvaDeExp.transclasse, [['Novice_High', 10], ['Swordman_High', 40], ['Lord_Knight', null]]);
for (let i = 0; i < 99; i++) if ((i + 1) % 5 === 0 || i < 15 || norm[i][1] !== norm[i - 1]?.[1] || tran[i][1] !== tran[i - 1]?.[1])
  console.log(String(i + 1).padStart(2), 'normal', norm[i][1].padEnd(13), String(norm[i][2]).padStart(2), '| trans', tran[i][1].padEnd(13), String(tran[i][2]).padStart(2));
