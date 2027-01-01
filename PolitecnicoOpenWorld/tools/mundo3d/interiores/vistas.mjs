// Vistas de un interior con el rasterizador de p3d.mjs: cada piso en planta y las que se pidan a 1.6 m.   node vistas.mjs escom_4 [nombre …] [--noche]
// La luz se compone como en el juego: color * (lámparas + alfa * ventana). Salen en salida/interiores/1a/.
import fs from 'node:fs';
import path from 'node:path';
import { dibujar, leerPng, escribirPng } from '../p3d.mjs';
import { AQUI } from './lienzo.mjs';
import { kitMalla, MUEBLES } from './muebles.mjs';
import { luzDe } from './luces.mjs';
const SAL = path.join(AQUI, '../salida/interiores/1a'), args = process.argv.slice(2), noche = args.includes('--noche'), id = args[0], filtro = args.slice(1).filter((a) => !a.startsWith('--'));
const { construir, VISTAS } = await import(`./edificios/${id}.mjs`), atlas = leerPng(path.join(SAL, 'atlas_interiores.png')), ed = construir(); ed.cuartos.forEach((c, k) => { c.celda = k; });
const LAMP = [0.95, 0.95, 0.95], VENT = noche ? [0.05, 0.06, 0.1] : [0.62, 0.66, 0.72];
/** Copia de los vértices con la luz ya aplicada y las capas pasadas a las del rasterizador. */
function listo(malla, lleva = (p) => p, pinta = (c) => c) {
  const v = Float32Array.from(malla.v); for (let o = 0; o < v.length; o += 10) { const q = lleva([v[o], v[o + 1], v[o + 2]]); v[o] = q[0]; v[o + 1] = q[1]; v[o + 2] = q[2]; const enc = (v[o + 3] & 7) === 2; const c = pinta([v[o + 6], v[o + 7], v[o + 8]], q, v[o + 9]); for (let k = 0; k < 3; k++) v[o + 6 + k] = c[k] * (enc ? [1.35, 1.25, 1][k] : LAMP[k] + (c[3] ?? v[o + 9]) / 255 * VENT[k]); }
  return malla.capas.map((idx, capa) => ({ v, idx, capa: capa === 9 ? 3 : 2 })).filter((o) => o.idx.length);
}
const kits = {}; const kit = (m, lejos) => (kits[m + lejos] ??= kitMalla(m, lejos).malla);
function escena(nivel, ojo, celdas) {
  const obs = [], tris = { n: 0 }; const add = (L) => { for (const o of L) { obs.push(o); tris.n += o.idx.length / 3; } };
  for (const c of ed.cuartos) { if (celdas ? !celdas.has(c.celda) : c.nivel !== nivel) continue; c._m ??= ed.mallas(c); for (const l of c._m) add(listo(l.malla));
    const luz = luzDe(c, { lamparas: c.lamparas, ventanas: c.ventanas });
    for (const q of c.muebles) { const d = ojo ? Math.hypot(ojo[0] - q.x, ojo[2] - q.z) : 0, r = q.rumbo ?? 0, a = -Math.cos(r), s = Math.sin(r), [L, V] = luz([q.x, c.y + 0.8, q.z], [0, 1, 0]); add(listo(kit(q.m, d > 8), (p) => [q.x + p[0] * a + p[2] * s, c.y + p[1], q.z - p[0] * s + p[2] * a], (k) => [k[0] * L, k[1] * L, k[2] * L, V * 255])); } }
  for (const e of ed.extra) if (celdas ? celdas.has(e.cuarto.celda) : e.nivel === nivel) add(listo(e.l.malla));
  if (celdas) for (const f of ed.fondos) if (f.nivel === nivel) add(listo(f.fondo.malla)); return [obs, tris.n];
}
const medir = {};
for (const [n, q] of Object.entries(VISTAS(ed))) {
  if (filtro.length && !filtro.some((f) => n.includes(f))) continue; const planta = q.planta !== undefined, nivel = planta ? q.planta : q.nivel;
  const cerca = planta ? null : new Set(ed.cuartos.filter((c) => (c.nivel === nivel || (c.tipo === 'escalera' && (c.nivel < nivel || c.nivel === nivel + 1))) && (!q.solo || q.solo.some((s) => c.n.includes(s)))).map((c) => c.celda)), [obs, t] = escena(nivel, q.ojo, cerca);
  const im = dibujar({ objetos: obs, cam: q, atlas, w: planta ? 1500 : 960, h: planta ? 620 : 540, cielo: planta ? [40, 44, 50] : noche ? [20, 24, 38] : [190, 210, 226], niebla: [500, 900] }); const r = path.join(SAL, `${id}_${n}${noche ? '_noche' : ''}.png`); escribirPng(r, im.w, im.h, im.d); medir[n] = t;
}
console.log(JSON.stringify(medir));
