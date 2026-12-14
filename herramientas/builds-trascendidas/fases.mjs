// Fases trascendidas: cada fase cabe en los puntos de su último nivel con los +52 del renacimiento, nunca baja, y lo que sobra va
// a [relleno] (en orden) sin pasar a la fase siguiente.
import { B, sobranT } from './arnes.mjs';
const K = ['str', 'agi', 'vit', 'int', 'dex', 'luk'];
export function ajustar(fases, relleno) {
  const out = fases.map(f => [...f]);
  // Hacia atrás: ninguna fase pasa a la siguiente (los topes); hacia adelante: ninguna baja.
  for (let i = 1; i < out.length; i++) for (let k = 2; k < 8; k++) out[i][k] = Math.max(out[i][k], out[i - 1][k]);
  for (let i = 0; i < out.length; i++) {
    const f = out[i], h = f[1], a = f.slice(2), tope = i + 1 < out.length ? out[i + 1].slice(2) : Array(6).fill(99);
    let libres = sobranT(a, h);
    if (libres < 0) throw new Error(`fase ${f[0]}–${h} no cabe: faltan ${-libres}`);
    const reglas = typeof relleno === 'function' ? relleno(i, a) : relleno;
    for (const [k, hasta] of reglas) {
      const j = K.indexOf(k);
      while (a[j] < Math.min(hasta, tope[j], 99)) { const c = Math.floor((a[j] - 1) / 10) + 2; if (c > libres) break; libres -= c; a[j]++; }
    }
    out[i] = [f[0], h, ...a];
    if (i + 1 < out.length) for (let k = 2; k < 8; k++) out[i + 1][k] = Math.max(out[i + 1][k], out[i][k]);
  }
  return out;
}
export const sobrantes = fases => fases.map(f => sobranT(f.slice(2), f[1]));
