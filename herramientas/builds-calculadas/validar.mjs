// Valida un archivo de builds (formato de LEEME.md). Uso: node validar.mjs salida/caballero.json
// Sale con código 1 si hay ERRORES (lo que el juego no permite o la app no puede seguir); los AVISOS son para revisar.
import * as B from './base.mjs';
import fs from 'fs';

const archivo = process.argv[2];
if (!archivo) { console.error('uso: node validar.mjs ARCHIVO.json'); process.exit(2); }
const doc = JSON.parse(fs.readFileSync(archivo, 'utf8'));
const errores = [], avisos = [];
const E = (b, m) => errores.push(`[${b}] ${m}`), A = (b, m) => avisos.push(`[${b}] ${m}`);
const RANURAS = ['arma', 'municao', 'topo', 'meio', 'baixo', 'armadura', 'escudo', 'capa', 'calcado', 'acessorio'];
const ids = new Set(B.DE_LA_APP.map(b => b.id));

for (const b of doc.builds ?? []) {
  const n = b.id ?? '?';
  for (const k of ['id', 'nombre', 'camino', 'resumen', 'fases', 'habilidades', 'equipo', 'cuidados', 'porque', 'calculos'])
    if (b[k] == null || (Array.isArray(b[k]) && b[k].length === 0 && k !== 'cuidados')) E(n, `falta «${k}»`);
  if (!/^[a-z0-9-]+$/.test(b.id ?? '')) E(n, 'el id va en minúsculas, números y guiones');
  if (b.id === 'justiceiro-rifle') E(n, 'justiceiro-rifle no se toca (ya está calculada y la usa un personaje)');
  if (b.reemplaza && !ids.has(b.id)) E(n, `«reemplaza» es true pero la app no tiene una build ${b.id}`);
  if (!b.reemplaza && ids.has(b.id)) E(n, `la app ya tiene ${b.id}: pon «reemplaza»: true o usa otro id`);
  // ── Camino ──
  const final = b.camino?.[b.camino.length - 1];
  const esperado = final ? B.camino(final) : [];
  if (!final || !B.CLASES.has(final)) E(n, `clase final desconocida: ${final}`);
  else if (JSON.stringify(esperado) !== JSON.stringify(b.camino)) E(n, `camino ${JSON.stringify(b.camino)}; el del juego es ${JSON.stringify(esperado)}`);
  // ── Atributos por fase ──
  const fases = b.fases ?? [];
  let antes = null, hastaPrev = 0;
  for (const f of fases) {
    if (!Array.isArray(f) || f.length !== 8) { E(n, `fase mal formada ${JSON.stringify(f)} (va [desde, hasta, STR, AGI, VIT, INT, DEX, LUK])`); continue; }
    const [d, h, ...a] = f;
    if (d !== hastaPrev + 1) E(n, `las fases tienen que seguir sin huecos: ${d} después de ${hastaPrev}`);
    if (h < d || h > 99) E(n, `fase ${d}–${h} inválida`);
    if (a.some(v => !Number.isInteger(v) || v < 1 || v > 99)) E(n, `fase ${d}–${h}: atributos entre 1 y 99`);
    const s = B.sobran(a, h);
    if (s < 0) E(n, `fase ${d}–${h}: no cabe (cuesta ${B.costo(a)} y al ${h} hay ${B.puntos(h)} puntos; faltan ${-s})`);
    else if (s > 25) A(n, `fase ${d}–${h}: sobran ${s} puntos al nivel ${h} (súbelos a algo útil)`);
    if (antes) a.forEach((v, i) => { if (v < antes[i]) E(n, `fase ${d}–${h}: ${['STR', 'AGI', 'VIT', 'INT', 'DEX', 'LUK'][i]} baja de ${antes[i]} a ${v} (los puntos gastados no se devuelven)`); });
    antes = a; hastaPrev = h;
  }
  if (hastaPrev !== 99) E(n, `las fases tienen que llegar al 99 (llegan a ${hastaPrev})`);
  if (fases.length < 4) A(n, `solo ${fases.length} fases de atributos (las calculadas usan 5–7)`);
  // ── Habilidades ──
  if (final && B.CLASES.has(final)) {
    const arbol = B.arbol(final);
    const enArbol = new Map(arbol.map(s => [s.skill, s]));
    const puntosPor = new Map(B.puntosDeHabilidad(final));
    const niveles = new Map();
    const orden = [...(b.etapas ?? []).map(([id, nv]) => ({ id, nv, etapa: true })), ...(b.habilidades ?? []).map(h => ({ id: h[0], nv: h[1], cod: h[3], nombre: h[2] }))];
    const vistos = new Set();
    for (const h of b.habilidades ?? []) {
      if (!Array.isArray(h) || h.length < 4) { E(n, `habilidad mal formada ${JSON.stringify(h)} (va [id, nivel, "Nombre", "CODIGO"])`); continue; }
      if (vistos.has(h[0])) E(n, `habilidad repetida en «habilidades»: ${h[3]} (para niveles parciales usa «etapas»)`);
      vistos.add(h[0]);
      if (B.SKILL_ID.get(h[3]) !== h[0]) E(n, `${h[3]}: su id es ${B.SKILL_ID.get(h[3])}, no ${h[0]}`);
    }
    for (const [id] of b.etapas ?? []) if (!vistos.has(id)) E(n, `etapa con la habilidad ${id} que no está en «habilidades»`);
    // Aprender en el orden de la app: etapas (niveles parciales) y después «habilidades» hasta su nivel.
    const gastadoPorClase = new Map();
    const primera = b.camino?.[1], segunda = b.camino?.[2];
    let gastadosNoNovice = 0, pasoASegunda = false;
    for (const x of orden) {
      const cod = B.SKILL_COD.get(x.id);
      const s = enArbol.get(cod);
      if (!s) { E(n, `${cod ?? x.id}: no está en el árbol de ${b.camino?.join(' › ')}`); continue; }
      if (s.deMissao) { A(n, `${cod}: es de misión (no gasta puntos y la app no hace esa misión sola): mejor quitarla`); continue; }
      if (x.nv > s.nivelMax) E(n, `${cod}: nivel ${x.nv} pasa del máximo ${s.nivelMax}`);
      const ya = niveles.get(cod) ?? 0;
      if (x.nv <= ya) continue;
      for (const p of s.preReq ?? []) if ((niveles.get(p.skill) ?? 0) < p.nivel)
        E(n, `${cod} ${x.nv}: antes pide ${p.skill} ${p.nivel} (tiene ${niveles.get(p.skill) ?? 0} en ese punto del orden)`);
      const pts = x.nv - ya;
      niveles.set(cod, x.nv);
      gastadoPorClase.set(s.clase, (gastadoPorClase.get(s.clase) ?? 0) + pts);
      if (s.clase !== 'Novice') {
        // Antes del cambio de clase solo hay habilidades de la 1ª: sus 49 (o los que tenga) van primero.
        if (segunda && s.clase === segunda && gastadosNoNovice < (puntosPor.get(primera) ?? 49)) {
          if (!pasoASegunda) E(n, `${cod} (de ${segunda}) aparece con solo ${gastadosNoNovice} puntos de ${primera} gastados: antes del cambio de clase se gastan los ${puntosPor.get(primera)} de ${primera} (el juego pide gastarlos todos)`);
          pasoASegunda = true;
        }
        gastadosNoNovice += pts;
      }
    }
    if ((niveles.get('NV_BASIC') ?? 0) < 9 && !(b.habilidades ?? []).some(h => h[3] === 'NV_BASIC')) A(n, 'incluye NV_BASIC 9 al principio (la app la sube sola, pero mejor explícita)');
    const totalPermitido = [...puntosPor.values()].reduce((a, c) => a + c, 0);
    const total = [...gastadoPorClase.values()].reduce((a, c) => a + c, 0);
    if (total > totalPermitido) E(n, `gasta ${total} puntos de habilidad y el camino da ${totalPermitido} (${[...puntosPor].map(([c, p]) => `${c} ${p}`).join(', ')})`);
    const primeraGastado = [...gastadoPorClase].filter(([c]) => c === primera).reduce((a, [, p]) => a + p, 0);
    if (segunda && primeraGastado < (puntosPor.get(primera) ?? 49)) A(n, `solo ${primeraGastado} puntos en habilidades de ${primera}: antes del cambio hay que gastar los ${puntosPor.get(primera)} (si no, sobran puntos sin usar al cambiar)`);
    if (total < totalPermitido - 2) A(n, `usa ${total} de ${totalPermitido} puntos de habilidad`);
  }
  // ── Equipo por fase y ranura ──
  let hastaEq = 0;
  for (const f of b.equipo ?? []) {
    const fn = `${n} · equipo ${f.nombre ?? '?'}`;
    if (f.desde !== hastaEq + 1) E(fn, `las fases de equipo siguen sin huecos: empieza en ${f.desde}, la anterior llegó a ${hastaEq}`);
    hastaEq = f.hasta;
    const clase = f.clase ?? final;
    const ranuras = new Map();
    let dosManos = false;
    for (const p of f.piezas ?? []) {
      const [r, id, alt = [], porque = ''] = p;
      if (!RANURAS.includes(r)) { E(fn, `ranura desconocida ${r}`); continue; }
      ranuras.set(r, (ranuras.get(r) ?? 0) + 1);
      if (!porque) A(fn, `${r} ${id}: sin «por qué»`);
      for (const x of [id, ...alt]) {
        const w = B.WIKI.get(x);
        if (!w) { E(fn, `${r}: el ítem ${x} no existe en el juego`); continue; }
        const slotOk = w.slotChave === r;
        if (!slotOk) E(fn, `${r}: ${w.nome} (${x}) va en «${w.slotChave}», no en «${r}»`);
        if (!(w.classesChave ?? []).includes(clase)) E(fn, `${r}: ${w.nome} (${x}) no lo puede usar ${clase}`);
        if ((w.nivelMin ?? 0) > f.hasta) E(fn, `${r}: ${w.nome} (${x}) pide nivel ${w.nivelMin} y la fase llega al ${f.hasta}`);
        else if ((w.nivelMin ?? 0) > f.desde && x === id) A(fn, `${r}: ${w.nome} se usa desde el nivel ${w.nivelMin} (la fase empieza en ${f.desde}; pon antes una alternativa)`);
        const ff = w.fontes ?? {};
        if (!(ff.lojas?.length || ff.drops?.length || ff.missoes?.length || ff.caixas?.length)) A(fn, `${r}: ${w.nome} (${x}) sin fuente conocida`);
        if (r === 'arma' && x === id && w.duasMaos) dosManos = true;
      }
    }
    for (const r of ['arma', 'topo', 'armadura', 'capa', 'calcado', 'acessorio']) if (!ranuras.has(r)) E(fn, `falta la ranura «${r}»`);
    if ((ranuras.get('acessorio') ?? 0) > 2) E(fn, 'más de 2 accesorios');
    if (dosManos && ranuras.has('escudo')) E(fn, 'arma de dos manos con escudo');
    for (const c of f.cartas ?? []) {
      const [r, id] = c;
      const w = B.WIKI.get(id);
      if (!w || w.tipo !== 'Carta') { E(fn, `carta ${id} no existe`); continue; }
      const enc = w.encaixaEmChaves ?? [];
      const ok = enc.includes(r) || (['topo', 'meio', 'baixo'].includes(r) && enc.includes('topo'));
      if (!ok) E(fn, `carta ${w.nome}: va en ${enc.join('/')}, no en ${r}`);
    }
    if (!(f.cartas ?? []).length) A(fn, 'sin cartas');
  }
  if (hastaEq !== 99) E(n, `el equipo tiene que llegar al 99 (llega a ${hastaEq})`);
  // ── Cálculos ──
  if ((b.calculos ?? []).length < 3) A(n, 'menos de 3 cálculos del motor (pon al menos 3 niveles: ~40, ~70 y 99)');
  for (const c of b.calculos ?? []) if (c.nivel == null || c.objetivo == null) A(n, `cálculo sin nivel u objetivo: ${JSON.stringify(c).slice(0, 80)}`);
}

console.log(`${archivo}: ${(doc.builds ?? []).length} builds · ${errores.length} errores · ${avisos.length} avisos`);
for (const e of errores) console.log('ERROR ' + e);
for (const a of avisos) console.log('aviso ' + a);
process.exit(errores.length ? 1 : 0);
