// Un solo uso de cada golpe contra un monstruo, variante por variante: para ver qué suma una pieza, una carta o una flecha sin el resto de la cacería
// (así se confirmó que el +50 % del «Arco de Arquero orco» entra en «Disparo Doble»).
// VARIANTES=… [BUILD=… JOBNIVEL=60] node un-golpe.mjs 0 1 <build> <id del monstruo> <SKILL:nivel,…>. La munición de cada variante, en «flecha».
import { B, NIVEL, BUILDS, leer, preparar, refino, SEM } from './comun.mjs';
const mob = +process.argv[5], golpes = process.argv[6].split(',').map(x => x.split(':')).map(([sk, nv]) => ({ sk, nv: +nv })), b = BUILDS[0], p = preparar(b);
console.log(`${b.id} contra ${B.MONS.get(mob).nome}`);
for (const v of [{ nombre: 'app' }, ...leer(process.env.VARIANTES)[b.id].equipos]) {
  const equipo = p.equipo.filter(e => !(v.quita ?? []).includes(e.id)).concat((v.pone ?? []).map(e => ({ id: e.id, refino: e.refino ?? refino(B.ITEM.get(e.id)), cartas: e.cartas ?? [] })));
  const snapshot = B.personaje({ job: p.job, nivel: NIVEL, jobNivel: p.jobNivel, atr: v.atr ?? p.d.atr, skills: { ...p.skills, ...Object.fromEntries(golpes.map(g => [g.sk, g.nv])) }, extra: p.extra, equipo, municion: v.flecha ?? p.amm[0] });
  const sale = ['golpe normal ' + Math.round(B.motor.simularBasico({ snapshot, alvo: mob, status: p.status, sementes: SEM, janelaMs: 60000 }).media)];
  for (const g of golpes) sale.push(`${g.sk} ${Math.round(B.motor.explicarCadeia({ snapshot, alvo: mob, status: p.status, skill: g.sk, nivel: g.nv }).resultado?.media ?? NaN)}`);
  console.log(`  ${v.nombre} (${v.flecha ?? p.amm[0] ? B.nombreObjeto(v.flecha ?? p.amm[0]) : 'sin munición'}): ${sale.join(' · ')}`);
}
