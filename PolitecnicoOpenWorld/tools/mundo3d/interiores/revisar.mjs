// Revisa un paquete ya horneado leyéndolo del archivo, como el juego.   node revisar.mjs [escom_4 …]   Sale con error si algo no cumple.
// Camina cada puerta, cada cuarto y cada escalera de ida y vuelta con los pasos del juego (12 cm corriendo, 6 cm caminando) y su regla de piso.
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { fileURLToPath } from 'node:url';
import { PAQUETES } from './malla_interior.mjs';
import { dentro } from './luces.mjs';

const P = 0.125, CORRE = 0.12, CAMINA = 0.063, LIMITE = { ALTA: 13000, MEDIA: 9000, BAJA: 5500 };
export function abrir(ruta) {
  const b = fs.readFileSync(ruta); if (b.toString('latin1', b.length - 8, b.length - 4) !== 'FIN1' || b.readUInt32LE(b.length - 4) !== zlib.crc32(b.subarray(0, -8))) throw new Error(`${ruta}: cierre malo`);
  const n = b.readUInt32LE(4), json = JSON.parse(b.subarray(8, 8 + n).toString('utf8')), bin = b.subarray(8 + n), I = json.interior, C = I.columnas, F = I.filas;
  const celda = (k, x, z) => { const i = Math.floor(x / P), j = Math.floor(z / P); return i < 0 || j < 0 || i >= C || j >= F ? 3 : bin[I.niveles[k].mapa + j * C + i]; };
  const alt = (L, x, z, si) => { for (const r of L ?? []) { const i = Math.floor((x - (r.x0 ?? 0)) / (r.paso ?? P)), j = Math.floor((z - (r.z0 ?? 0)) / (r.paso ?? P)); if (i < 0 || j < 0 || i >= r.columnas || j >= r.filas) continue; const v = bin[r.v + j * r.columnas + i]; if (v !== 255) return (r.y0 ?? 0) + r.k * v; } return si; };
  const t = { json, bin, I, C, F, bytes: b.length, bloquea: (k, x, z) => (celda(k, x, z) & 1) === 1, muro: (k, x, z) => (celda(k, x, z) & 2) === 2, suelo: (k, x, z) => alt(I.niveles[k].suelos, x, z, I.niveles[k].y), techo: (k, x, z) => alt(I.niveles[k].techos, x, z, I.niveles[k].techo),
    cruzar(k, ax, az, bx, bz) { for (const e of I.escaleras ?? []) { const c = e.cambio, lado = (x, z) => (c[2] - c[0]) * (z - c[1]) - (c[3] - c[1]) * (x - c[0]), s = lado(ax, az), q = lado(bx, bz); if ((s > 0) === (q > 0)) continue; const f = s / (s - q), lx = c[2] - c[0], lz = c[3] - c[1], u = ((ax + (bx - ax) * f - c[0]) * lx + (az + (bz - az) * f - c[1]) * lz) / (lx * lx + lz * lz); if (u < 0 || u > 1) continue; if (q > 0 && k === e.de) return e.a; if (q <= 0 && k === e.a) return e.de; } return k; } };
  return t;
}
/** Camino más corto de cuadro en cuadro, cambiando de piso como el juego. Devuelve el mapa de llegada desde (k, x, z). */
function inundar(t, k, x, z) {
  const N = t.C * t.F, de = new Int32Array(N * t.I.niveles.length).fill(-1), id = (q, i, j) => q * N + j * t.C + i, s = id(k, Math.floor(x / P), Math.floor(z / P)), cola = [s]; de[s] = s;
  for (let h = 0; h < cola.length; h++) { const a = cola[h], q = Math.floor(a / N), j = Math.floor((a % N) / t.C), i = a % t.C, ax = (i + 0.5) * P, az = (j + 0.5) * P; for (const [di, dj] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const bx = ax + di * P, bz = az + dj * P, r = t.cruzar(q, ax, az, bx, bz); if (t.bloquea(r, bx, bz)) continue; const b = id(r, i + di, j + dj); if (de[b] < 0) { de[b] = a; cola.push(b); } } }
  return { de, id, N };
}
/** Camina un camino con el paso [v], deslizando por eje como applyMovement. Devuelve dónde quedó y el brinco más grande de altura. */
function andar(t, puntos, k, v) {
  let [x, z] = puntos[0], y = t.suelo(k, x, z), brinco = 0, libre = 9;
  for (const [tx, tz] of puntos.slice(1)) for (let n = 0; n < 400; n++) { const dx = tx - x, dz = tz - z, l = Math.hypot(dx, dz); if (l < v) break; const nx = x + dx / l * v, nz = z + dz / l * v; let qx = x, qz = z; const a = t.cruzar(k, x, z, nx, z); if (!t.bloquea(a, nx, z)) { qx = nx; k = a; } const b = t.cruzar(k, qx, z, qx, nz); if (!t.bloquea(b, qx, nz)) { qz = nz; k = b; } if (qx === x && qz === z) return { x, z, k, brinco, atorado: true }; x = qx; z = qz; const h = t.suelo(k, x, z); brinco = Math.max(brinco, Math.abs(h - y)); y = h; libre = Math.min(libre, t.techo(k, x, z) - h); }
  return { x, z, k, brinco, libre };
}
export function revisar(id) {
  const t = abrir(path.join(PAQUETES, `${id}.p3d`)), I = t.I, mal = [], dicho = []; const nombre = (l) => `${I.niveles[l.nivel].corto} ${l.letrero ?? l.tipo}`;
  const e0 = I.puertas[0].llegada, k0 = I.puertas[0].nivel, ida = inundar(t, k0, e0.x, e0.z); let pasos = 0, peor = 0, bajo = 9;
  for (const p of [...I.puertas.map((q) => ({ ...q.llegada, nivel: q.nivel, n: `llegada ${q.id}` })), ...I.niveles.map((n, k) => ({ ...n.entrada, nivel: k, n: `entrada ${n.corto}` }))]) if (t.bloquea(p.nivel, p.x, p.z)) mal.push(`${p.n}: cae en un lugar bloqueado`);
  const vistos = new Set();
  for (const l of I.lugares) {
    const q = []; for (let i = 0; i < l.p.length; i += 2) q.push([l.p[i], l.p[i + 1]]);
    if (l.letrero) { const c = l.nivel + l.letrero; if (vistos.has(c)) mal.push(`letrero repetido: ${nombre(l)}`); vistos.add(c); } else mal.push(`sin letrero: ${nombre(l)}`);
    // Todo lo libre del cuarto se tiene que alcanzar; se camina hasta el cuadro más lejano de la entrada y de regreso.
    let libres = 0, solos = 0, fin = null; const X = q.map((v) => v[0]), Z = q.map((v) => v[1]);
    for (let j = Math.floor(Math.min(...Z) / P); j <= Math.max(...Z) / P; j++) for (let i = Math.floor(Math.min(...X) / P); i <= Math.max(...X) / P; i++) { const x = (i + 0.5) * P, z = (j + 0.5) * P; if (!dentro(q, x, z) || t.bloquea(l.nivel, x, z)) continue; libres++; if (ida.de[ida.id(l.nivel, i, j)] < 0) solos++; else if (l.tipo === 'escalera' ? !fin : !fin || Math.hypot(x - X[0], z - Z[0]) > 0) fin = [i, j]; bajo = Math.min(bajo, t.techo(l.nivel, x, z) - t.suelo(l.nivel, x, z)); }
    if (!fin) { if (l.tipo !== 'escalera') mal.push(`no se alcanza: ${nombre(l)}`); continue; } if (l.tipo !== 'escalera' && solos * P * P > 0.6) dicho.push(`${nombre(l)}: ${(solos * P * P).toFixed(1)} m² libres aislados entre muebles`);
    const r = []; let a = ida.id(l.nivel, fin[0], fin[1]); while (ida.de[a] !== a) { r.push(a); a = ida.de[a]; } r.push(a); const pts = r.map((b) => [(b % t.C + 0.5) * P, (Math.floor((b % ida.N) / t.C) + 0.5) * P]), niv = r.map((b) => Math.floor(b / ida.N));
    for (const v of [CORRE, CAMINA]) for (const [c, k] of [[[...pts].reverse(), niv.at(-1)], [pts, niv[0]]]) { const f = andar(t, c, k, v), m = c.at(-1); pasos++; peor = Math.max(peor, f.brinco); if (f.atorado || Math.hypot(f.x - m[0], f.z - m[1]) > 0.3 || f.k !== (c === pts ? niv.at(-1) : niv[0])) mal.push(`se atora camino ${c === pts ? 'de regreso de' : 'a'} ${nombre(l)} en (${f.x.toFixed(2)}, ${f.z.toFixed(2)}) piso ${f.k}`); }
  }
  // Escaleras: los dos pisos dicen lo mismo en la línea de cambio y se sube y se baja hasta el final.
  for (const e of I.escaleras ?? []) { const [ax, az, bx, bz] = e.cambio; for (let s = 0.2; s < 0.9; s += 0.1) { const x = ax + (bx - ax) * s, z = az + (bz - az) * s, a = t.suelo(e.de, x - 0.05, z), b = t.suelo(e.a, x + 0.05, z); if (Math.abs(a - b) > 0.03) mal.push(`${e.id}: ${a.toFixed(2)} contra ${b.toFixed(2)} en la línea de cambio`); } }
  // Ancho libre: a lo largo de cada tramo y vano, la línea de cuadros libres más corta.
  const paso = (k, x, z, dx, dz) => { let n = 0; for (const s of [1, -1]) for (let q = s > 0 ? 0 : P; q < 3; q += P) { if (t.bloquea(k, x + dx * q * s, z + dz * q * s)) break; n++; } return n * P; };
  for (const n of I.notas_vanos ?? []) void n; const vanos = t.json.interior.niveles.flatMap((n, k) => (n.techos ?? []).filter((r) => r.columnas * r.filas < 120).map((r) => ({ k, x: r.x0 + r.columnas * P / 2, z: r.z0 + r.filas * P / 2, eje: r.columnas > r.filas ? 'x' : 'z' }))); let angosto = 9;
  for (const v of vanos) { const a = v.eje === 'x' ? paso(v.k, v.x, v.z, 1, 0) : paso(v.k, v.x, v.z, 0, 1); angosto = Math.min(angosto, a); if (a < 0.5) mal.push(`vano de ${a.toFixed(2)} m en (${v.x.toFixed(1)}, ${v.z.toFixed(1)}) piso ${v.k}`); }
  for (const e of I.escaleras ?? []) for (let z = e.caja[1] + 0.3; z < e.caja[3]; z += 0.3) for (const [k, x] of [[e.de, (e.caja[0] + e.cambio[0]) / 2], [e.a, (e.caja[2] + e.cambio[0]) / 2]]) { const a = paso(k, x, z, 1, 0); angosto = Math.min(angosto, a); if (a < 0.5) mal.push(`${e.id}: tramo de ${a.toFixed(2)} m en z ${z.toFixed(1)} piso ${k}`); }
  if (peor > 0.3) mal.push(`brinco de ${peor.toFixed(2)} m al caminar`);
  if (bajo < 2) mal.push(`techo a ${bajo.toFixed(2)} m`);
  for (const p of I.puentes ?? []) if (!fs.existsSync(path.join(PAQUETES, `${p.hacia}.p3d`))) mal.push(`puente ${p.id} sin el paquete ${p.hacia}`);
  for (const g of I.gente ?? []) if (t.muro(g.nivel, g.x, g.z)) mal.push(`persona dentro de un muro en (${g.x}, ${g.z})`);
  // Triángulos que entran en el encuadre (80° a lo ancho, 12 rumbos) desde el centro de cada celda, con su regla de qué se ve desde ella.
  const kit = JSON.parse((() => { const b = fs.readFileSync(path.join(PAQUETES, 'muebles.p3d')); return b.subarray(8, 8 + b.readUInt32LE(4)).toString('utf8'); })()).modelos, porN = Object.fromEntries(kit.map((q) => [q.n, q.ni / 3])), tri = (m) => porN[m] ?? 0, tz = t.json.zonas.map((z) => z.ni / 3); let max = {};
  const celdaDe = (k, x, z) => I.celdas.findIndex((c) => c.nivel === k && c.p && dentro(Array.from({ length: c.p.length / 2 }, (_, i) => [c.p[i * 2], c.p[i * 2 + 1]]), x, z)), mc = I.muebles.map((m) => celdaDe(m.nivel, m.x, m.z));
  I.celdas.forEach((c, i) => { if (!c.p) return; const ve = new Set([i, ...c.ve]), X = c.p.filter((_, q) => q % 2 === 0), Z = c.p.filter((_, q) => q % 2), ox = (Math.min(...X) + Math.max(...X)) / 2, oz = (Math.min(...Z) + Math.max(...Z)) / 2;
    for (const [cal, d, fondo] of [['ALTA', 8, 'fondo'], ['MEDIA', 8, 'fondo'], ['BAJA', 4, 'lamina']]) for (let g = 0; g < 12; g++) { const r = g * Math.PI / 6, A = [[Math.sin(r + 0.7), -Math.cos(r + 0.7)], [Math.sin(r - 0.7), -Math.cos(r - 0.7)]];
      const cabe = (x0, z0, x1, z1) => { let q = [[x0, z0], [x1, z0], [x1, z1], [x0, z1]].map(([x, z]) => [x - ox, z - oz]); for (const [s, k] of [[1, 0], [-1, 1]]) { const f = (p) => s * (A[k][0] * p[1] - A[k][1] * p[0]), n = []; q.forEach((p, i) => { const w = q[(i + 1) % q.length], u = -f(p), v = -f(w); if (u >= 0) n.push(p); if ((u >= 0) !== (v >= 0)) n.push([p[0] + (w[0] - p[0]) * u / (u - v), p[1] + (w[1] - p[1]) * u / (u - v)]); }); q = n; if (!q.length) return false; } return true; };
      let s = 0; I.partes.forEach((p, q) => { if (!ve.has(p.celda) || ((p.tipo === 'fondo' || p.tipo === 'lamina') && p.tipo !== fondo)) return; const z = t.json.zonas[q]; if (cabe(z.min[0], z.min[2], z.max[0], z.max[2])) s += tz[q]; });
      I.muebles.forEach((m, q) => { if (!ve.has(mc[q]) || !cabe(m.x - 0.6, m.z - 0.6, m.x + 0.6, m.z + 0.6)) return; s += tri(Math.hypot(m.x - ox, m.z - oz) > d && porN[`${m.m}_lejos`] ? `${m.m}_lejos` : m.m); }); if (!(max[cal]?.[0] >= s)) max[cal] = [s, `${I.niveles[c.nivel].corto} ${c.n}`, g]; } });
  for (const [q, l] of Object.entries(LIMITE)) if (max[q][0] > l) mal.push(`${q}: ${max[q][0]} triángulos desde ${max[q][1]} (límite ${l})`);
  console.log(`${id}: ${(t.bytes / 1024).toFixed(0)} KB, ${I.lugares.length} lugares, ${pasos} caminatas, brinco máximo ${peor.toFixed(3)} m, paso más angosto ${angosto.toFixed(3)} m, techo más bajo ${bajo.toFixed(2)} m, triángulos ${Object.entries(max).map(([k, v]) => `${k} ${v[0]} (${v[1]})`).join(', ')}`);
  for (const d of dicho) console.log('  aviso:', d); for (const m of mal) console.log('  MAL:', m); return mal.length === 0;
}
if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) { const ids = process.argv.slice(2).length ? process.argv.slice(2) : fs.readdirSync(PAQUETES).filter((f) => /^(escom|uam_azc)_.*\.p3d$/.test(f)).map((f) => f.slice(0, -4)); if (!ids.map(revisar).every(Boolean)) process.exit(1); }
