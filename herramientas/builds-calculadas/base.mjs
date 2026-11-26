// Caja de herramientas para diseñar builds de RO Classic Idle con el motor de combate del propio juego.
// Uso (desde cualquier carpeta): import * as B from '/tmp/claude-0/-home-user/4b3ed1f0-12ea-53a4-8096-a1f2d07fa817/scratchpad/builds/base.mjs';
import * as motor from '../motor/motor.mjs';
import fs from 'fs';

const leer = p => JSON.parse(fs.readFileSync(new URL(p, import.meta.url), 'utf8'));

/** Datos del motor (tablas de jobs, ítems, habilidades, monstruos, refino…) y el motor ya cargado. */
export const D = leer('../cliente-nuevo/motor-dados.json');
motor.carregar(D);
export { motor };

/** Ítems del motor por id (aegisName, type, weaponType, slots, jobs, locations, equipLevelMin, attack, defense…). */
export const ITEM = new Map(D.tabelas.itens.map(x => [x[1].id, x[1]]));
/** Ítems de la wiki oficial por id (nome, slotChave, duasMaos, encaixes, nivelMin, classesChave, bonus, fontes{lojas,drops,missoes,caixas}, encaixaEmChaves en cartas). */
export const WIKI = new Map(leer('../cliente-nuevo/itens.json').itens.map(i => [i.id, i]));
/** Clases (id → {nome, grau, de, para, armas, nivelClasseMax, troca, arvore:[{skill, nome, nivelMax, preReq:[{skill,nivel}], deMissao}], builds}). */
export const CLASES = new Map(leer('../cliente-nuevo/classes.json').classes.map(c => [c.id, c]));
/** Habilidades de la wiki por código (NV_BASIC…): num (id numérico), nome, nivelMax, tipo, descricao… */
export const SKILLS = new Map(leer('../cliente-nuevo/skills.json').skills.map(s => [s.id, s]));
/** Código de habilidad → id numérico (el que usa la app) y al revés. */
export const SKILL_ID = new Map(D.tabelas.habilidades.map(h => [h.nome, h.id]));
export const SKILL_COD = new Map(D.tabelas.habilidades.map(h => [h.id, h.nome]));
/** Monstruos (wiki): id → {nome, nivel, hp, atributos, elemento, raca, tamanho, def, mdef, exp…}. */
export const MONS = new Map(leer('../cliente-nuevo/monstros.json').monstros.map(m => [m.id, m]));
/** Mapas (wiki): id → {rotulo, nivelQueAbre, monstros:[…]…}. */
export const MAPAS = new Map((leer('../cliente-nuevo/mapas.json').mapas).map(m => [m.mapa ?? m.id, m]));
/** Las 27 builds oficiales del juego (wiki): fases con skills, equipamento por ranura, cartas, rota, dicas. */
export const OFICIALES = leer('../cliente-nuevo/builds.json').builds;
/** Las builds que tiene la app hoy (ids que se conservan si reemplazas una del mismo estilo). */
export const DE_LA_APP = leer('./builds-de-la-app.json');

const PUNTOS = new Map(D.tabelas.jobs.pontosDeAtributo.porNivel.map(x => [x.nivel, x.pontos]));
/** Puntos de atributo totales que tiene un personaje de nivel base [n] (los 6 atributos empiezan en 1 sin costo). */
export const puntos = n => PUNTOS.get(n);
/** Costo de subir un atributo de 1 a [v] (pre-renovación: 2 por punto hasta 11, 3 hasta 21…). */
export const costo1 = v => { let c = 0; for (let x = 1; x < v; x++) c += Math.floor((x - 1) / 10) + 2; return c; };
const K = ['str', 'agi', 'vit', 'int', 'dex', 'luk'];
/** Costo total de unos atributos ({str, agi, vit, int, dex, luk} o [str, agi, vit, int, dex, luk]). */
export const costo = a => (Array.isArray(a) ? a : K.map(k => a[k])).reduce((s, v) => s + costo1(v), 0);
/** ¿Caben esos atributos en los puntos del nivel [n]? */
export const cabe = (a, n) => costo(a) <= puntos(n);
/** Cuántos puntos sobran (negativo = no caben). */
export const sobran = (a, n) => puntos(n) - costo(a);
/** Reparte los puntos del nivel [n] siguiendo [prioridad] = [[atributo, hasta], …] en orden; lo que sobra va a [resto]. */
export function porPrioridad(n, prioridad, resto = 'vit') {
  const a = { str: 1, agi: 1, vit: 1, int: 1, dex: 1, luk: 1 };
  let libres = puntos(n) - costo(a);
  const subir = (k, hasta) => { while (a[k] < hasta) { const c = Math.floor((a[k] - 1) / 10) + 2; if (c > libres) return false; libres -= c; a[k]++; } return true; };
  for (const [k, hasta] of prioridad) if (!subir(k, hasta)) break;
  if (resto) subir(resto, 99);
  return a;
}

/** Bono de atributos del job a ese nivel de clase (lo suma el motor solo; las metas de la build son atributos BASE). */
export function bonoDeJob(job, nivelJob) {
  const j = D.tabelas.jobs.jobs.find(x => x.nome === job);
  const b = { str: 0, agi: 0, vit: 0, int: 0, dex: 0, luk: 0 };
  for (const x of j?.bonusPorNivel ?? []) if (x.nivel <= nivelJob) for (const [k, v] of Object.entries(x.ganhos)) b[k.toLowerCase()] += v;
  return b;
}

/** El camino de clases hasta [clase] ('Knight' → ['Novice', 'Swordman', 'Knight']). */
export function camino(clase) {
  const out = [clase];
  let c = CLASES.get(clase);
  while (c && c.de && c.de.length) { const p = c.de[0]; out.unshift(p); c = CLASES.get(p); }
  return out;
}

/** El árbol de habilidades del camino: [{skill, id, nome, nivelMax, preReq, deMissao, clase}] (Novice + 1ª + 2ª). */
export function arbol(clase) {
  const out = [];
  for (const c of camino(clase)) for (const s of CLASES.get(c)?.arvore ?? []) out.push({ ...s, id: SKILL_ID.get(s.skill), clase: c });
  return out;
}

/** Puntos de habilidad por clase del camino (nivel de clase máximo − 1): Novice 9, 1ª 49 (Pistolero/Ninja 69, Superaprendiz 98)… */
export function puntosDeHabilidad(clase) { return camino(clase).map(c => [c, (CLASES.get(c)?.nivelClasseMax ?? 1) - 1]); }

const porAegis = new Map([...ITEM.values()].map(i => [i.aegisName, i]));
const aegis = x => (typeof x === 'number' ? ITEM.get(x) : porAegis.get(x))?.aegisName;

/**
 * Un personaje para el motor. [equipo]: [{id, refino, cartas:[ids]}] (ids de ítem del juego); [skills]: {CODIGO: nivel};
 * [municion]: id o aegisName (balas, flechas, kunais…). Los atributos son BASE (el motor suma el bono del job por [jobNivel]).
 */
export function personaje({ job, nivel, jobNivel, atr, equipo = [], municion = null, skills = {}, extra = {} }) {
  const eq = equipo.map(e => {
    const a = aegis(e.id);
    if (!a) throw new Error('ítem desconocido ' + e.id);
    return { aegisName: a, refine: e.refino ?? 0, cards: (e.cartas ?? []).map(c => aegis(c)).filter(Boolean) };
  });
  return { v: 1, kind: 'character', id: job + nivel, name: job + nivel, job, baseLevel: nivel, jobLevel: jobNivel,
    attributes: Array.isArray(atr) ? Object.fromEntries(K.map((k, i) => [k, atr[i]])) : atr,
    equipment: eq, ...(municion ? { ammo: { aegisName: aegis(municion), quantidade: 30000 } } : {}),
    skills: [{ name: 'NV_BASIC', level: 9 }, ...Object.entries(skills).filter(([n]) => n !== 'NV_BASIC').map(([name, level]) => ({ name, level }))],
    element: 'Neutral', elementLevel: 1, race: 'Demihuman', size: 'Medium', ...extra };
}

/** Ataque básico contra el monstruo [alvo] (id). Devuelve lo útil: daño medio, golpes/s, dps, acierto, seg para matar, stats. */
export function basico(snapshot, alvo, status = []) {
  const r = motor.simularBasico({ snapshot, alvo, status });
  return { ok: r.ok, media: r.media, min: r.min, max: r.max, ataquesPorSegundo: r.ataquesPorSegundo, dps: r.dps, acerto: r.acertoMedido,
    critico: r.criticoMedido, segundosParaMatar: r.segundosParaMatar, stats: r.stats, avisos: r.avisos, golpe: r.golpe };
}
/** Una habilidad ([skill] código, [nivel]) contra [alvo]: daño por uso, usos/s, dps (gasta y regenera SP como el juego). */
export function habilidad(snapshot, alvo, skill, nivel, status = []) {
  const r = motor.simularSkill({ snapshot, alvo, status, skill, nivel });
  return { ok: r.ok, media: r.media, golpes: r.golpes, dps: r.dps, dpsDaHabilidade: r.dpsDaHabilidade, usosPorSegundo: r.usosPorSegundo,
    acerto: r.chanceDeAcerto, tempoPorUso: r.tempoPorUso, segundosParaMatar: r.segundosParaMatar, magica: r.magica, golpe: r.golpe, avisos: r.avisos, stats: r.stats };
}
/** Caza sostenida 60 s (SP, pociones del ayudante, abates por minuto) con [skill] o solo básico (skill null). */
export function sostenido(snapshot, alvo, skill = null, nivel = null, status = []) {
  const r = motor.simularSustentado({ snapshot, alvo, status, ...(skill ? { skill, nivel } : {}) });
  const x = r.comHabilidade ?? r.soBasico;
  return { ok: r.ok, dps: x?.dps, abatesPorMinuto: x?.abate?.abatesNoMinuto, segundosPorAbate: x?.abate?.segundosPorAbate,
    sp: x?.sp, ganhoPct: r.ganhoPct, valeLigar: r.valeLigar, soBasico: r.soBasico?.dps, avisos: r.avisos };
}
/** La ficha de un monstruo según el motor: nivel, HP, raza, elemento, tamaño, DEF, MDEF, HIT, FLEE, hitPara100 y fleePara95. */
export const ficha = alvo => motor.fichaDeMonstro(alvo);
/** HIT necesario para acertar 100 % y FLEE para esquivar el 95 % de sus golpes. */
export const hitPara100 = alvo => motor.fichaDeMonstro(alvo)?.hitPara100;
export const fleePara95 = alvo => motor.fichaDeMonstro(alvo)?.fleePara95;
/** Buffs de un sacerdote (para builds de grupo): Bendición, Agilidad, Gloria, Impositio, Magnificat. */
export const BUFFS_SACERDOTE = [{ status: 'Blessing', nivel: 10 }, { status: 'Increaseagi', nivel: 10 }, { status: 'Gloria', nivel: 5 }, { status: 'Impositio', nivel: 5 }, { status: 'Magnificat', nivel: 5 }];

/** De dónde sale un ítem, en una línea: tienda (con mapa y precio), drop (monstruo, mapa, nivel que abre, chance) o misión. */
export function fuente(id) {
  const w = WIKI.get(id); if (!w) return 'desconocido';
  const f = w.fontes ?? {};
  const out = [];
  for (const l of f.lojas ?? []) out.push(`tienda ${l.loja} (${l.mapa}) ${l.preco} z`);
  for (const d of (f.drops ?? []).slice(0, 3)) {
    const m = (d.mapas ?? []).slice().sort((a, b) => a.nivelQueAbre - b.nivelQueAbre)[0];
    out.push(`cae de ${d.nome} (${d.chance / 100}%)` + (m ? ` en ${m.rotulo} [${m.mapa}, abre nv ${m.nivelQueAbre}]` : ''));
  }
  for (const m of f.missoes ?? []) out.push(`misión ${m.titulo}`);
  return out.join(' · ') || 'sin fuente conocida';
}
/** ¿Se compra en la plaza de Prontera? (la app solo camina hasta NPCs del mapa «prontera»). */
export const enProntera = id => (WIKI.get(id)?.fontes?.lojas ?? []).some(l => l.mapa === 'prontera');

/** Equipo que puede usar [clase] a [nivel] en [ranura] ('arma','topo','meio','baixo','armadura','escudo','capa','calcado','acessorio','municao'). */
export function equipoPara(clase, nivel, ranura) {
  return [...WIKI.values()].filter(i => i.slotChave === ranura && (i.classesChave ?? []).includes(clase) && (i.nivelMin ?? 0) <= nivel)
    .map(i => ({ id: i.id, nome: i.nome, subtipo: i.subtipo, atk: i.atk, def: i.def, matk: i.matk, nivelArma: i.nivelArma, encaixes: i.encaixes,
      nivelMin: i.nivelMin, duasMaos: i.duasMaos, bonus: i.bonus, prontera: enProntera(i.id), fuente: fuente(i.id) }));
}
/** Cartas que van en [ranura] ('arma','armadura','acessorio','escudo','capa','calcado','topo'). */
export function cartasPara(ranura) {
  return [...WIKI.values()].filter(i => i.tipo === 'Carta' && (i.encaixaEmChaves ?? []).includes(ranura))
    .map(i => ({ id: i.id, nome: i.nome, bonus: i.bonus, descricao: (i.descricao ?? [])[0], fuente: fuente(i.id) }));
}
/** Los monstruos de un mapa (wiki), con su nivel, HP, elemento, raza y tamaño. */
export function monstruosDe(mapa) {
  const m = MAPAS.get(mapa);
  return (m?.monstros ?? m?.spawn ?? []).map(x => { const id = x.mob ?? x.id ?? x[0]; const mo = MONS.get(id); return { id, nome: mo?.nome, nivel: mo?.nivel, hp: mo?.hp, elemento: mo?.elemento, raca: mo?.raca, tamanho: mo?.tamanho, cantidad: x.quantidade ?? x[1] }; });
}
export const r1 = x => x == null ? null : Math.round(x * 10) / 10;

// ── Nombres en español (los de la app) ─────────────────────────────────────────────────────────
const JUEGO_APP = JSON.parse(fs.readFileSync('/home/user/ro-idle-app/nucleo/src/main/resources/roidle/nucleo/juego.json', 'utf8'));
const NOMBRE_OBJ = new Map(JUEGO_APP.objetos.map(o => [o[0], o[1]]));
const NOMBRE_HAB = new Map();
for (const [, v] of Object.entries(JUEGO_APP.habilidades ?? {})) NOMBRE_HAB.set(v[1], v[0]);
for (const b of DE_LA_APP) for (const h of b.habilidades) if (h[3] && h[2] && !NOMBRE_HAB.has(h[3])) NOMBRE_HAB.set(h[3], h[2]);
/** Nombre del objeto como lo muestra la app (español); si no lo tiene, el de la wiki (portugués). */
export const nombreObjeto = id => NOMBRE_OBJ.get(id) ?? WIKI.get(id)?.nome ?? `objeto ${id}`;
/** Nombre de la habilidad en español (de la app); si no lo tiene, el de la wiki (portugués: tradúcelo tú). */
export const nombreHabilidad = cod => NOMBRE_HAB.get(cod) ?? SKILLS.get(cod)?.nome ?? cod;
