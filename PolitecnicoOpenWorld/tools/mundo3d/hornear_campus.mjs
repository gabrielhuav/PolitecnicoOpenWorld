// Hornea un campus de la UAM (el GLB del mapa 3D propio) a WORLD3D/<id>.p3d, listo para que el juego lo transmita por zonas.
//   node hornear_campus.mjs uam_azc [--fuente <carpeta del campus>] [--detalle]
// Todo lo propio de cada campus va en campus/<id>.json: para otra unidad basta con escribir su configuración.
// Marcos: MODELO (unidades del GLB, x = poniente, z = norte) -> LOCAL (metros, mismos ejes, suelo en 0.12) -> MUNDO (este, sur).
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { ponerPuertas } from './puertas.mjs';
import { ATLAS, CELDA, CAPA, W, Malla, luzCara, SOL, uvCelda, color as hex, escribirMundo, leerP3d, leerPng, compactar } from './p3d.mjs';

const AQUI = path.dirname(fileURLToPath(import.meta.url));
const args = process.argv.slice(2);
const opcion = (n) => { const i = args.indexOf(n); return i < 0 ? null : args[i + 1]; };
const ID = args.find((a, i) => !a.startsWith('--') && args[i - 1] !== '--fuente') ?? 'uam_azc';
const CFG = JSON.parse(fs.readFileSync(path.join(AQUI, 'campus', `${ID}.json`), 'utf8'));
const FUENTE = opcion('--fuente');
if (!FUENTE) throw new Error('Falta --fuente <carpeta del campus con su GLB y georreferencia.json>');
const DETALLE = args.includes('--detalle');
const NIVEL = 0.12, ZONA = 64, ESC = 0.01;
const sinAcentos = (s) => s.normalize('NFD').replace(/[\u0300-\u036f]/g, '');

// ═════════════════════════ 1. Lectura del GLB ═════════════════════════
function leerGlb(ruta) {
  const b = fs.readFileSync(ruta), jl = b.readUInt32LE(12), j = JSON.parse(b.toString('utf8', 20, 20 + jl)), bin = b.subarray(28 + jl);
  const nComp = { SCALAR: 1, VEC2: 2, VEC3: 3, VEC4: 4 }, tam = { 5120: 1, 5121: 1, 5122: 2, 5123: 2, 5125: 4, 5126: 4 }, memo = new Map();
  const leer = (i) => {
    if (memo.has(i)) return memo.get(i);
    const a = j.accessors[i], v = j.bufferViews[a.bufferView], n = nComp[a.type], t = tam[a.componentType], ini = (v.byteOffset ?? 0) + (a.byteOffset ?? 0), paso = v.byteStride ?? t * n, o = new Float64Array(a.count * n);
    for (let k = 0; k < a.count; k++) for (let c = 0; c < n; c++) {
      const p = ini + k * paso + c * t; let x;
      if (a.componentType === 5126) x = bin.readFloatLE(p); else if (a.componentType === 5125) x = bin.readUInt32LE(p); else if (a.componentType === 5123) x = bin.readUInt16LE(p) / (a.normalized ? 65535 : 1);
      else if (a.componentType === 5121) x = bin.readUInt8(p) / (a.normalized ? 255 : 1); else if (a.componentType === 5122) x = bin.readInt16LE(p); else x = bin.readInt8(p);
      o[k * n + c] = x;
    }
    memo.set(i, o); return o;
  };
  return { j, leer, bin };
}
const mul = (a, b) => { const o = new Array(16); for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) o[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3]; return o; };
function matrizLocal(n) {
  if (n.matrix) return n.matrix;
  const t = n.translation ?? [0, 0, 0], [x, y, z, w] = n.rotation ?? [0, 0, 0, 1], s = n.scale ?? [1, 1, 1];
  return [(1 - 2 * (y * y + z * z)) * s[0], 2 * (x * y + z * w) * s[0], 2 * (x * z - y * w) * s[0], 0, 2 * (x * y - z * w) * s[1], (1 - 2 * (x * x + z * z)) * s[1], 2 * (y * z + x * w) * s[1], 0,
    2 * (x * z + y * w) * s[2], 2 * (y * z - x * w) * s[2], (1 - 2 * (x * x + y * y)) * s[2], 0, t[0], t[1], t[2], 1];
}
const aSrgb = (v) => Math.round(255 * (v <= 0.0031308 ? v * 12.92 : 1.055 * v ** (1 / 2.4) - 0.055));

// ═════════════════════════ 2. Marcos de coordenadas ═════════════════════════
const geo = JSON.parse(fs.readFileSync(path.join(FUENTE, CFG.georreferencia ?? 'georreferencia.json'), 'utf8'));
const M_LAT = 111320, M_LON = 111320 * Math.cos(CFG.lat0 * Math.PI / 180), PL = CFG.plano;
/** Modelo (x, z) -> mundo (este, sur) exacto según la georreferencia. */
function modeloAMundo(x, z) {
  const u = PL.k * (x + PL.dx) / geo.ancho, v = PL.k * (z + PL.dz) / geo.alto, A = geo.superiorIzquierda, B = geo.superiorDerecha, C = geo.inferiorIzquierda;
  const lat = A[0] + u * (B[0] - A[0]) + v * (C[0] - A[0]), lon = A[1] + u * (B[1] - A[1]) + v * (C[1] - A[1]);
  return [(lon - CFG.lon0) * M_LON, -(lat - CFG.lat0) * M_LAT];
}
const O0 = modeloAMundo(0, 0), OX = modeloAMundo(1, 0), OZ = modeloAMundo(0, 1);
// La georreferencia es una semejanza (giro + escala); se usa la versión sin sesgo para que las esquinas sigan siendo rectas.
const KX = Math.hypot(OX[0] - O0[0], OX[1] - O0[1]), KZ = Math.hypot(OZ[0] - O0[0], OZ[1] - O0[1]), K = (KX + KZ) / 2;
const COS = ((OX[0] - O0[0]) / KX + (OZ[1] - O0[1]) / KZ) / 2, SEN = ((OZ[0] - O0[0]) / KZ - (OX[1] - O0[1]) / KX) / 2, NR = Math.hypot(COS, SEN), CO = COS / NR, SE = SEN / NR;
const YAW = Math.atan2(SE, CO) * 180 / Math.PI;
const aLocalY = (y) => NIVEL + (y - CFG.suelo0) * K;
const alMundo = (p) => [CO * p[0] + SE * p[2] + O0[0], p[1], -SE * p[0] + CO * p[2] + O0[1]];
const alMundo2 = (x, z) => [CO * x + SE * z + O0[0], -SE * x + CO * z + O0[1]];
const aLocal2 = (X, Z) => { const a = X - O0[0], b = Z - O0[1]; return [CO * a - SE * b, SE * a + CO * b]; };
const girar = (n) => [CO * n[0] + SE * n[2], n[1], -SE * n[0] + CO * n[2]];
const SOL_L = [CO * SOL[0] - SE * SOL[2], SOL[1], SE * SOL[0] + CO * SOL[2]]; // sol visto en el marco local
/** Píxel del plano del campus (los números de campus_editado.json) -> local. */
const deCroquis = (px, py) => [(px - CFG.croquis.cx) * CFG.croquis.s * K, (py - CFG.croquis.cy) * CFG.croquis.s * K];
const aCroquis = (x, z) => [x / (CFG.croquis.s * K) + CFG.croquis.cx, z / (CFG.croquis.s * K) + CFG.croquis.cy];

// ═════════════════════════ 3. Vectores y polígonos convexos ═════════════════════════
const res = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]], sum = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]], esc = (a, k) => [a[0] * k, a[1] * k, a[2] * k];
const cru = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]], pun = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2], lon = (a) => Math.hypot(a[0], a[1], a[2]);
const uni = (a) => { const l = lon(a) || 1; return [a[0] / l, a[1] / l, a[2] / l]; };
const area = (p) => { let s = 0; for (let i = 0; i < p.length; i++) { const a = p[i], b = p[(i + 1) % p.length]; s += a[0] * b[1] - b[0] * a[1]; } return s / 2; };
/** Parte de p con n·x <= d. */
function corta(p, nx, nz, d) {
  const r = [], E = 1e-7;
  for (let i = 0; i < p.length; i++) {
    const a = p[i], b = p[(i + 1) % p.length], da = nx * a[0] + nz * a[1] - d, db = nx * b[0] + nz * b[1] - d;
    if (da <= E) r.push(a);
    if ((da < -E && db > E) || (da > E && db < -E)) { const t = da / (da - db); r.push([a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t]); }
  }
  return r.length >= 3 && Math.abs(area(r)) > 1e-5 ? r : null;
}
const positivo = (p) => (area(p) < 0 ? [...p].reverse() : p);
const aristas = (P) => P.map((a, i) => { const b = P[(i + 1) % P.length], nx = b[1] - a[1], nz = a[0] - b[0], l = Math.hypot(nx, nz) || 1; return [nx / l, nz / l, (nx * a[0] + nz * a[1]) / l]; });
/** Reparte r (convexo) entre lo que queda dentro y fuera de P (convexo, área positiva). */
function reparte(r, P) {
  const fuera = []; let q = r;
  for (const [nx, nz, d] of P.ar ?? (P.ar = aristas(P))) {
    const f = corta(q, -nx, -nz, -d); if (f) fuera.push(f);
    q = corta(q, nx, nz, d); if (!q) return { dentro: null, fuera: [r] };
  }
  return { dentro: q, fuera };
}
const cajaDe = (p) => { let a = Infinity, b = Infinity, c = -Infinity, d = -Infinity; for (const [x, z] of p) { a = Math.min(a, x); b = Math.min(b, z); c = Math.max(c, x); d = Math.max(d, z); } return [a, b, c, d]; };
const enPoli = (x, z, p) => { let v = false; for (let i = 0, j = p.length - 1; i < p.length; j = i++) { const a = p[i], b = p[j]; if ((a[1] > z) !== (b[1] > z) && x < (b[0] - a[0]) * (z - a[1]) / (b[1] - a[1]) + a[0]) v = !v; } return v; };
function envolvente(pts) {
  const p = [...pts].sort((a, b) => a[0] - b[0] || a[1] - b[1]), g = (o, a, b) => (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]), h = [];
  for (const q of p) { while (h.length > 1 && g(h[h.length - 2], h[h.length - 1], q) <= 1e-9) h.pop(); h.push(q); }
  const t = h.length + 1; for (const q of p.reverse()) { while (h.length >= t && g(h[h.length - 2], h[h.length - 1], q) <= 1e-9) h.pop(); h.push(q); }
  h.pop(); return h;
}
/** Orejas + fusión: polígono simple (área positiva) -> piezas convexas. */
function convexas(p) {
  p = p.filter((a, i) => { const b = p[(i + 1) % p.length]; return Math.hypot(a[0] - b[0], a[1] - b[1]) > 1e-4; });
  if (p.length < 3) return [];
  const g = (a, b, c) => (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
  // Todos los giros a la izquierda no bastan: un contorno que se toca a sí mismo da dos vueltas. Se mide contra cada lado completo.
  if (p.every((a, i) => g(a, p[(i + 1) % p.length], p[(i + 2) % p.length]) > -1e-6) && p.every((a, i) => { const b = p[(i + 1) % p.length], l = Math.hypot(b[0] - a[0], b[1] - a[1]); return p.every((q) => g(a, b, q) > -2e-3 * l); })) return [p];
  const v = p.map((_, i) => i), tri = []; let vueltas = 0;
  while (v.length > 3 && vueltas++ < 5000) {
    let hecho = false;
    for (let i = 0; i < v.length; i++) {
      const a = v[(i + v.length - 1) % v.length], b = v[i], c = v[(i + 1) % v.length];
      if (g(p[a], p[b], p[c]) <= 1e-9) { if (Math.abs(g(p[a], p[b], p[c])) <= 1e-9) { v.splice(i, 1); hecho = true; break; } continue; }
      if (v.some((k) => k !== a && k !== b && k !== c && g(p[a], p[b], p[k]) > -1e-9 && g(p[b], p[c], p[k]) > -1e-9 && g(p[c], p[a], p[k]) > -1e-9)) continue;
      tri.push([a, b, c]); v.splice(i, 1); hecho = true; break;
    }
    if (!hecho) break;
  }
  if (v.length === 3) tri.push([...v]);
  // Fusión golosa de vecinos mientras sigan convexos.
  for (let cambio = true; cambio;) {
    cambio = false;
    for (let i = 0; i < tri.length && !cambio; i++) for (let j = i + 1; j < tri.length && !cambio; j++) {
      const A = tri[i], B = tri[j];
      for (let x = 0; x < A.length && !cambio; x++) for (let y = 0; y < B.length; y++) if (A[x] === B[(y + 1) % B.length] && A[(x + 1) % A.length] === B[y]) {
        const n = []; for (let k = 1; k <= A.length; k++) n.push(A[(x + k) % A.length]); for (let k = 2; k < B.length; k++) n.push(B[(y + k) % B.length]);
        if (n.every((q, k) => g(p[q], p[n[(k + 1) % n.length]], p[n[(k + 2) % n.length]]) > -1e-6)) { tri[i] = n; tri.splice(j, 1); cambio = true; }
        break;
      }
    }
  }
  return tri.map((t) => t.map((i) => p[i]));
}
/** Simplifica un contorno cerrado (Douglas-Peucker). */
function simplificar(p, tol) {
  if (p.length < 5) return p;
  const rec = (a, b) => { let m = 0, k = -1; const [x0, z0] = p[a], [x1, z1] = p[b % p.length], l = Math.hypot(x1 - x0, z1 - z0) || 1e-9; for (let i = a + 1; i < b; i++) { const d = Math.abs((p[i][0] - x0) * (z1 - z0) - (p[i][1] - z0) * (x1 - x0)) / l; if (d > m) { m = d; k = i; } } return m > tol ? [...rec(a, k), ...rec(k, b)] : [p[a]]; };
  let lejos = 0, m = 0; p.forEach((q, i) => { const d = Math.hypot(q[0] - p[0][0], q[1] - p[0][1]); if (d > m) { m = d; lejos = i; } });
  return [...rec(0, lejos), ...rec(lejos, p.length)];
}

// ═════════════════════════ 4. Piezas del modelo ═════════════════════════
const { j: G, leer, bin: GBIN } = leerGlb(path.join(FUENTE, CFG.glb));
/** Color medio de cada imagen incrustada (las piezas con textura traen factor blanco). */
const mediaImagen = (G.images ?? []).map((im, i) => {
  const v = G.bufferViews[im.bufferView], d0 = GBIN.subarray(v.byteOffset ?? 0, (v.byteOffset ?? 0) + v.byteLength); if (d0.readUInt32BE(0) !== 0x89504e47) return null; const d = d0.subarray(0, d0.indexOf('IEND', 'latin1') + 8);
  const t = path.join(os.tmpdir(), `hornear_${process.pid}_${i}.png`); fs.writeFileSync(t, d);
  try { const q = leerPng(t), s = [0, 0, 0]; let k = 0; for (let o = 0; o < q.d.length; o += 4) { const a = q.d[o + 3]; k += a; for (let c = 0; c < 3; c++) s[c] += q.d[o + c] * a; } return k ? s.map((x) => x / k) : null; } catch { return null; } finally { fs.unlinkSync(t); }
});
const materiales = (G.materials ?? []).map((m) => { const p = m.pbrMetallicRoughness ?? {}, c = p.baseColorFactor ?? [1, 1, 1, 1], t = p.baseColorTexture?.index, med = t === undefined ? null : mediaImagen[G.textures[t].source]; return { c: c.slice(0, 3).map((v, i) => (med ? aSrgb(v) * med[i] / 255 : aSrgb(v))), a: c[3], tex: t }; });
const piezas = [];
(function recorrer() {
  const pila = G.scenes[G.scene ?? 0].nodes.map((i) => [i, [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1], [], -1]).reverse();
  while (pila.length) {
    const [i, m, ruta, padreId] = pila.pop(), n = G.nodes[i], w = mul(m, matrizLocal(n)), nombre = sinAcentos(n.name ?? ''), r = [...ruta, nombre];
    for (const h of [...(n.children ?? [])].reverse()) pila.push([h, w, r, i]);
    if (n.mesh === undefined) continue;
    for (const pr of G.meshes[n.mesh].primitives) {
      if ((pr.mode ?? 4) !== 4) continue;
      const P = leer(pr.attributes.POSITION), idx = pr.indices !== undefined ? leer(pr.indices) : null, mat = materiales[pr.material] ?? { c: [255, 255, 255], a: 1 };
      const L = new Float64Array(P.length), mn = [Infinity, Infinity, Infinity], mx = [-Infinity, -Infinity, -Infinity];
      for (let q = 0; q < P.length; q += 3) {
        const x = P[q], y = P[q + 1], z = P[q + 2];
        L[q] = (w[0] * x + w[4] * y + w[8] * z + w[12]) * K; L[q + 1] = aLocalY(w[1] * x + w[5] * y + w[9] * z + w[13]); L[q + 2] = (w[2] * x + w[6] * y + w[10] * z + w[14]) * K;
        for (let c = 0; c < 3; c++) { mn[c] = Math.min(mn[c], L[q + c]); mx[c] = Math.max(mx[c], L[q + c]); }
      }
      let c = mat.c;
      if (pr.attributes.COLOR_0 !== undefined) { // color por vértice: vale el promedio
        const C = leer(pr.attributes.COLOR_0), k = G.accessors[pr.attributes.COLOR_0].type === 'VEC4' ? 4 : 3, s = [0, 0, 0]; for (let q = 0; q < C.length; q += k) for (let t = 0; t < 3; t++) s[t] += C[q + t];
        c = s.map((v, t) => aSrgb(v / (C.length / k)) * mat.c[t] / 255);
      }
      const p = { nombre, ruta: r.join('/'), grupo: r[1] ?? r[0], padre: r[r.length - 2] ?? '', L, idx, nt: (idx ? idx.length : P.length / 3) / 3, mn, mx, c, a: mat.a, tex: mat.tex, nodo: i, padreId };
      if (p.nt === 12) p.caja = comoCaja(P, w);
      piezas.push(p);
    }
  }
})();
/** Si la malla es una caja: centro, ejes unitarios y medias medidas en el marco local. */
function comoCaja(P, m) {
  const a = [Infinity, Infinity, Infinity], b = [-Infinity, -Infinity, -Infinity];
  for (let q = 0; q < P.length; q++) { a[q % 3] = Math.min(a[q % 3], P[q]); b[q % 3] = Math.max(b[q % 3], P[q]); }
  for (let q = 0; q < P.length; q++) if (Math.abs(P[q] - a[q % 3]) > 1e-4 && Math.abs(P[q] - b[q % 3]) > 1e-4) return null;
  const ejes = [], h = []; const cc = [0, 1, 2].map((k) => (a[k] + b[k]) / 2);
  for (let k = 0; k < 3; k++) { const e = [m[k * 4], m[k * 4 + 1], m[k * 4 + 2]], l = lon(e); ejes.push(uni(e)); h.push(l * (b[k] - a[k]) / 2 * K); }
  if (Math.abs(pun(ejes[0], ejes[1])) + Math.abs(pun(ejes[0], ejes[2])) + Math.abs(pun(ejes[1], ejes[2])) > 0.01) return null;
  const c = [m[0] * cc[0] + m[4] * cc[1] + m[8] * cc[2] + m[12], m[1] * cc[0] + m[5] * cc[1] + m[9] * cc[2] + m[13], m[2] * cc[0] + m[6] * cc[1] + m[10] * cc[2] + m[14]];
  return { c: [c[0] * K, aLocalY(c[1]), c[2] * K], e: ejes, h };
}
/** Caja orientada que envuelve una malla: eje mayor por componentes principales y los otros dos por barrido. */
function cajaAjustada(p) {
  const n = p.L.length / 3, m = [0, 0, 0]; for (let i = 0; i < n * 3; i++) m[i % 3] += p.L[i] / n;
  const C = [0, 0, 0, 0, 0, 0]; for (let i = 0; i < n; i++) { const [x, y, z] = [p.L[i * 3] - m[0], p.L[i * 3 + 1] - m[1], p.L[i * 3 + 2] - m[2]]; C[0] += x * x; C[1] += x * y; C[2] += x * z; C[3] += y * y; C[4] += y * z; C[5] += z * z; }
  let v = uni([p.mx[0] - p.mn[0] + 0.01, p.mx[1] - p.mn[1] + 0.02, p.mx[2] - p.mn[2] + 0.03]);
  for (let k = 0; k < 40; k++) v = uni([C[0] * v[0] + C[1] * v[1] + C[2] * v[2], C[1] * v[0] + C[3] * v[1] + C[4] * v[2], C[2] * v[0] + C[4] * v[1] + C[5] * v[2]]);
  if (Math.abs(v[1]) > 0.995) v = [0, 1, 0]; if (Math.abs(v[1]) < 0.02) v = uni([v[0], 0, v[2]]);
  const a0 = uni(Math.abs(v[1]) > 0.9 ? res([1, 0, 0], esc(v, v[0])) : cru([0, 1, 0], v)), b0 = cru(v, a0); let mejor = null;
  for (let g = 0; g < (Math.abs(v[1]) > 0.9 ? 12 : 1); g++) {
    const t = g * Math.PI / 24, a = sum(esc(a0, Math.cos(t)), esc(b0, Math.sin(t))), b = cru(v, a), mn = [Infinity, Infinity, Infinity], mx = [-Infinity, -Infinity, -Infinity];
    for (let i = 0; i < n; i++) { const d = [p.L[i * 3], p.L[i * 3 + 1], p.L[i * 3 + 2]]; [v, a, b].forEach((e, k) => { const q = pun(d, e); mn[k] = Math.min(mn[k], q); mx[k] = Math.max(mx[k], q); }); }
    const vol = (mx[1] - mn[1]) * (mx[2] - mn[2]); if (!mejor || vol < mejor.vol) { const c = [0, 1, 2].map((k) => (mn[k] + mx[k]) / 2); mejor = { vol, c: sum(esc(v, c[0]), sum(esc(a, c[1]), esc(b, c[2]))), e: [v, a, b], h: [0, 1, 2].map((k) => (mx[k] - mn[k]) / 2) }; }
  }
  return mejor;
}
const trisDe = (p) => { const r = []; for (let i = 0; i < p.nt * 3; i += 3) r.push([0, 1, 2].map((k) => { const q = (p.idx ? p.idx[i + k] : i + k) * 3; return [p.L[q], p.L[q + 1], p.L[q + 2]]; })); return r; };
/** Contornos (vistos desde arriba, área positiva) de las caras que miran al cielo cerca de la cota más alta. */
function contornos(p, tol = 0.1) {
  const V = new Map(), pts = [], id = (q) => { const k = `${Math.round(q[0] * 200)},${Math.round(q[2] * 200)}`; if (!V.has(k)) { V.set(k, pts.length); pts.push([q[0], q[2]]); } return V.get(k); }, E = new Map();
  for (const [a, b, c] of trisDe(p)) {
    const n = uni(cru(res(b, a), res(c, a))); if (n[1] < 0.9 || Math.max(a[1], b[1], c[1]) < p.mx[1] - 0.06) continue;
    const t = [id(a), id(b), id(c)]; if (t[0] === t[1] || t[1] === t[2] || t[0] === t[2]) continue;
    for (let i = 0; i < 3; i++) { const x = t[i], y = t[(i + 1) % 3], inv = `${y},${x}`; if (E.has(inv)) E.delete(inv); else E.set(`${x},${y}`, [x, y]); }
  }
  const sig = new Map(); for (const [x, y] of E.values()) { if (!sig.has(x)) sig.set(x, []); sig.get(x).push(y); }
  const lazos = [];
  for (const ini of [...sig.keys()]) while (sig.get(ini)?.length) {
    const l = [ini]; let q = sig.get(ini).pop(), g = 0; while (q !== ini && g++ < 20000) { l.push(q); const s = sig.get(q); if (!s?.length) break; q = s.pop(); }
    if (l.length > 2) lazos.push(l.map((i) => pts[i]));
  }
  // Mirando al cielo el contorno exterior sale con área negativa en (x, z); los huecos salen al revés y se ignoran (lo de encima los tapa).
  return lazos.filter((l) => area(l) < -0.02).map((l) => simplificar([...l].reverse(), tol)).filter((l) => l.length > 2);
}

/** Superficie horizontal de una malla como piezas convexas: por contorno si conserva el área y, si no (huecos, lazos), por sus triángulos. */
function superficie(p, tol) {
  const ts = []; let A = 0; for (const [a, b, c] of trisDe(p)) { const n = uni(cru(res(b, a), res(c, a))); if (n[1] < 0.9 || Math.max(a[1], b[1], c[1]) < p.mx[1] - 0.06) continue; const t = positivo([a, b, c].map((q) => [q[0], q[2]])); const k = area(t); if (k < 1e-4) continue; A += k; ts.push(t); }
  const cs = contornos(p, tol).flatMap((l) => convexas(positivo(l))), B = cs.reduce((s, c) => s + Math.abs(area(c)), 0);
  if (Math.abs(A - B) < Math.max(0.5, A * 0.03)) return cs;
  return fusionar(ts);
}

// ═════════════════════════ 5. Reglas ═════════════════════════
// Cada regla: { r: regex del nombre, g: regex de la ruta, hacer: nada|suelo|caja|vidrio|marca|malla|muro|reja|escalon..., ...opciones }. Gana la primera que cumpla.
const REGLAS = [...(CFG.reglas ?? []), ...JSON.parse(fs.readFileSync(path.join(AQUI, 'campus', 'reglas_comunes.json'), 'utf8')).reglas].map((q) => ({ ...q, R: q.r ? new RegExp(q.r, 'i') : null, Gr: q.g ? new RegExp(q.g, 'i') : null }));
const usos = new Map();
for (const p of piezas) {
  const q = REGLAS.find((x) => (!x.R || x.R.test(p.nombre)) && (!x.Gr || x.Gr.test(p.ruta)) && (x.caja === undefined || x.caja === !!p.caja)); p.regla = q ?? { hacer: 'auto' };
}

// ═════════════════════════ 6. Atlas: tinte para llegar a un color ═════════════════════════
const RUTA_ATLAS = path.join(AQUI, 'salida', 'atlas.png');
const medias = {};
if (fs.existsSync(RUTA_ATLAS)) {
  const a = leerPng(RUTA_ATLAS), t = ATLAS.celda;
  for (const [n, i] of Object.entries(CELDA)) {
    const h = i >> 4, c = i & 15, x0 = (h % 4) * 4 * t + (c % 4) * t, y0 = (h >> 2) * 4 * t + (c >> 2) * t, s = [0, 0, 0]; let k = 0;
    for (let y = 0; y < t; y += 2) for (let x = 0; x < t; x += 2) { const o = ((y0 + y) * a.w + x0 + x) * 4; if (a.d[o + 3] < 100) continue; k++; for (let q = 0; q < 3; q++) s[q] += a.d[o + q]; }
    if (k > 40) medias[n] = s.map((v) => v / k);
  }
}
/** Tinte de vértice para que `celda` promedie el color pedido. fuerza 0 = textura tal cual, 1 = color exacto (hasta donde deja el atlas). */
function tinte(celda, c, fuerza) {
  const m = medias[celda] ?? [215, 210, 200], M = Math.max(...c); fuerza ??= M && (M - Math.min(...c)) / M > 0.45 ? 0.97 : 0.75; // los colores vivos no se lavan
  let t = c.map((v, i) => v / Math.max(24, m[i])); const mx = Math.max(...t); if (mx > 1) t = t.map((v) => v / mx);
  return t.map((v) => Math.round(255 * Math.min(1, v * fuerza + (1 - fuerza) * Math.min(1, mx))));
}

// ═════════════════════════ 7. Emisor por zonas ═════════════════════════
const zonas = new Map(), cuenta = new Map(); // cuenta: bytes por origen
const anota = (malla, nv, t) => { const c = cuenta.get(autor) ?? [0, 0]; c[0] += (malla.nv - nv) * 16 + t * 6; c[1] += t; cuenta.set(autor, c); if (DETALLE) for (let k = 0; k < 5; k++) { const l = (malla.autores ??= [[], [], [], [], []])[k]; while (l.length * 3 < malla.capas[k].length) l.push(autor); } };
let autor = '?';
function zonaDe(X, Z) { const i = Math.floor(X / ZONA), j = Math.floor(Z / ZONA), k = `${i},${j}`; if (!zonas.has(k)) zonas.set(k, { x: i * ZONA, z: j * ZONA, malla: new Malla(ESC) }); return zonas.get(k); }
const faroles = []; // [x, z, y de la lámpara] en local
const luzEn = (p) => { let m = 0; for (const f of faroles) { const dx = p[0] - f[0], dz = p[2] - f[1]; if (dx > 11 || dx < -11 || dz > 11 || dz < -11) continue; const d = Math.hypot(dx, dz, Math.max(0, p[1] - f[2])); if (d < 11) m = Math.max(m, (1 - d / 11) ** 1.5); } return m; };
/**
 * Polígono convexo plano en el marco local, antihorario visto de frente. uvs en fracción de celda.
 * o: { celda, color [r,g,b] ya como tinte, capa, w, sombra (fija el factor), ao(p) -> 0..1, doble }
 */
function emitir(pts, uvs, o) {
  if ((o.celda ?? 'liso') === 'liso') uvs = pts.map(() => [0.5, 0.5]); // color parejo: así las caras vecinas comparten vértices
  const n = uni(cru(res(pts[1], pts[0]), res(pts[2], pts[0]))), s = (o.sombra ?? luzCara(girar(n))), capa = o.capa ?? CAPA.SOLIDO, q = uvCelda(o.celda ?? 'liso'), w = o.w ?? 0, col = o.color ?? [255, 255, 255];
  let cx = 0, cz = 0; for (const p of pts) { cx += p[0] / pts.length; cz += p[2] / pts.length; }
  const [X, Z] = alMundo2(cx, cz), malla = zonaDe(X, Z).malla, nv0 = malla.nv;
  const id = pts.map((p, i) => {
    const f = s * (o.ao ? o.ao(p, i) : 1), c = (v) => Math.max(0, Math.min(255, Math.round(v * f)));
    return malla._vert(alMundo(p), w, q.u0 + (q.u1 - q.u0) * Math.min(1, Math.max(0, uvs[i][0])), q.v0 + (q.v1 - q.v0) * Math.min(1, Math.max(0, uvs[i][1])), c(col[0]), c(col[1]), c(col[2]), Math.round((o.luz ?? luzEn(p)) * 255));
  });
  let t = 0;
  for (let i = 1; i + 1 < id.length; i++) {
    if (id[0] === id[i] || id[i] === id[i + 1] || id[0] === id[i + 1]) continue;
    malla.capas[capa].push(id[0], id[i], id[i + 1]); t++; if (o.doble) { malla.capas[capa].push(id[0], id[i + 1], id[i]); t++; }
  }
  anota(malla, nv0, t);
}
const espejo = (i, f) => (i & 1 ? 1 - f : f);
/** Cortes de [a0..a1] en la retícula f + i*m: [desde, hasta, i]. Las rebanadas de menos de 9 cm se funden con la loseta vecina. */
function cortes(a0, a1, f, m) {
  const min = Math.min(0.09, (a1 - a0) * 0.3, m * 0.3), L = [a0]; for (let i = Math.floor((a0 - f) / m) + 1; f + i * m < a1 - min; i++) if (f + i * m > a0 + min) L.push(f + i * m); L.push(a1);
  return L.slice(1).map((b, k) => [L[k], b, Math.floor(((L[k] + b) / 2 - f) / m)]);
}
/** o.luces (semilla): de noche solo prenden algunas aulas, por grupos de tres módulos.
 * Rectángulo [a0..a1]x[b0..b1] del plano O + aU + bV partido en losetas. t: { m, mv, fase: [a,b], sub: [x0,y0,x1,y1], espU, espV } */
function losetas(O, U, V, r, t, o) {
  const [a0, b0, a1, b1] = r, m = t.m, mv = t.mv ?? m, [fa, fb] = t.fase ?? [a0, b0], [x0, y0, x1, y1] = t.sub ?? [0, 0, 1, 1], c01 = (v) => Math.min(1, Math.max(0, v));
  const enU = cortes(a0, a1, fa, m), enV = cortes(b0, b1, fb, mv);
  for (const [q0, q1, j] of enV) for (const [p0, p1, i] of enU) {
    if (p1 - p0 < 0.004 || q1 - q0 < 0.004) continue;
    const fu = (a) => { const f = c01((a - fa) / m - i); return x0 + (x1 - x0) * (t.espU === false ? f : espejo(i, f)); }, fv = (b) => { const f = c01((b - fb) / mv - j); return y1 - (y1 - y0) * (t.espV === false ? f : espejo(j, f)); };
    const P = (a, b) => sum(O, sum(esc(U, a), esc(V, b)));
    emitir([P(p0, q0), P(p1, q0), P(p1, q1), P(p0, q1)], [[fu(p0), fv(q0)], [fu(p1), fv(q0)], [fu(p1), fv(q1)], [fu(p0), fv(q1)]], o.luces === undefined ? o : { ...o, w: azar(Math.floor(i / 3) + o.luces * 7.31, j * 3.17 + o.luces) < 0.62 ? W.VENTANA : W.NORMAL });
  }
}

// ═════════════════════════ 8. Sólidos: caras visibles ═════════════════════════
const solidos = []; // cajas que tapan a otras
const rejilla = new Map(), LADO = 8;
function meter(b) { const [x0, z0, x1, z1] = b.caja2; for (let i = Math.floor(x0 / LADO); i <= Math.floor(x1 / LADO); i++) for (let j = Math.floor(z0 / LADO); j <= Math.floor(z1 / LADO); j++) { const k = i * 4096 + j; if (!rejilla.has(k)) rejilla.set(k, []); rejilla.get(k).push(b); } }
function cercanos(x0, z0, x1, z1) { const s = new Set(); for (let i = Math.floor(x0 / LADO); i <= Math.floor(x1 / LADO); i++) for (let j = Math.floor(z0 / LADO); j <= Math.floor(z1 / LADO); j++) for (const b of rejilla.get(i * 4096 + j) ?? []) s.add(b); return s; }
const dentroDe = (b, p, m = 0) => { const d = res(p, b.c); return Math.abs(pun(d, b.e[0])) <= b.h[0] + m && Math.abs(pun(d, b.e[1])) <= b.h[1] + m && Math.abs(pun(d, b.e[2])) <= b.h[2] + m; };
const esquinas = (b) => { const r = []; for (const i of [-1, 1]) for (const j of [-1, 1]) for (const k of [-1, 1]) r.push(sum(b.c, sum(esc(b.e[0], i * b.h[0]), sum(esc(b.e[1], j * b.h[1]), esc(b.e[2], k * b.h[2]))))); return r; };
function preparar(b) { const q = esquinas(b); b.caja2 = [Math.min(...q.map((p) => p[0])), Math.min(...q.map((p) => p[2])), Math.max(...q.map((p) => p[0])), Math.max(...q.map((p) => p[2]))]; b.y0 = Math.min(...q.map((p) => p[1])); b.y1 = Math.max(...q.map((p) => p[1])); return b; }
/** Las seis caras: { n, O, U, V, hu, hv, tipo: lado|arriba|abajo }. */
function carasDe(b) {
  const r = [];
  for (let k = 0; k < 3; k++) for (const s of [-1, 1]) {
    const n = esc(b.e[k], s), otros = [0, 1, 2].filter((i) => i !== k), O = sum(b.c, esc(n, b.h[k])); let U, V, hu, hv, tipo;
    if (Math.abs(n[1]) < 0.7) { // lado: V hacia arriba
      const v = Math.abs(b.e[otros[0]][1]) > Math.abs(b.e[otros[1]][1]) ? otros[0] : otros[1], u = otros.find((i) => i !== v);
      V = b.e[v][1] < 0 ? esc(b.e[v], -1) : b.e[v]; U = cru(V, n); hu = b.h[u]; hv = b.h[v]; tipo = 'lado';
    } else { const u = b.h[otros[0]] >= b.h[otros[1]] ? otros[0] : otros[1], v = otros.find((i) => i !== u); U = b.e[u]; V = cru(n, U); hu = b.h[u]; hv = b.h[v]; tipo = n[1] > 0 ? 'arriba' : 'abajo'; }
    r.push({ n, O, U, V, hu, hv, tipo, prof: b.h[k] * 2 });
  }
  return r;
}
/** Resta rectángulos tapados a un rectángulo y devuelve los que quedan (franjas horizontales lo más largas posible). */
function restarRects(r, tapas) {
  if (!tapas.length) return [r];
  const us = [...new Set([r[0], r[2], ...tapas.flatMap((t) => [t[0], t[2]])])].filter((v) => v >= r[0] - 1e-6 && v <= r[2] + 1e-6).sort((a, b) => a - b), vs = [...new Set([r[1], r[3], ...tapas.flatMap((t) => [t[1], t[3]])])].filter((v) => v >= r[1] - 1e-6 && v <= r[3] + 1e-6).sort((a, b) => a - b);
  const filas = [];
  for (let j = 0; j + 1 < vs.length; j++) {
    const v = (vs[j] + vs[j + 1]) / 2, f = []; if (vs[j + 1] - vs[j] < 0.01) continue;
    for (let i = 0; i + 1 < us.length; i++) { const u = (us[i] + us[i + 1]) / 2; if (us[i + 1] - us[i] < 0.01 || tapas.some((t) => u > t[0] && u < t[2] && v > t[1] && v < t[3])) continue; const u0 = f[f.length - 1]; if (u0 && Math.abs(u0[1] - us[i]) < 0.011) u0[1] = us[i + 1]; else f.push([us[i], us[i + 1]]); }
    filas.push({ v0: vs[j], v1: vs[j + 1], f });
  }
  const out = [];
  for (const q of filas) for (const [a, b] of q.f) { const p = out.find((o) => Math.abs(o[3] - q.v0) < 0.011 && Math.abs(o[0] - a) < 0.011 && Math.abs(o[2] - b) < 0.011); if (p) p[3] = q.v1; else out.push([a, q.v0, b, q.v1]); }
  return out;
}
/** Zonas visibles de una cara: quita lo que tapan cuerpos hondos pegados a ella y lo que queda bajo el suelo. */
function visibles(cara, b) {
  let r = [-cara.hu, -cara.hv, cara.hu, cara.hv];
  if (cara.tipo === 'lado' && cara.V[1] > 0.99) { const piso = (b.regla?.piso ?? NIVEL - 0.02); r[1] = Math.max(r[1], piso - cara.O[1]); if (r[3] - r[1] < 0.03) return []; }
  else if (cara.O[1] < NIVEL - 0.01 && cara.tipo !== 'arriba') return [];
  const q = [[-1, -1], [1, -1], [1, 1], [-1, 1]].map(([a, c]) => sum(cara.O, sum(esc(cara.U, a * cara.hu), esc(cara.V, c * cara.hv)))), x0 = Math.min(...q.map((p) => p[0])), x1 = Math.max(...q.map((p) => p[0])), z0 = Math.min(...q.map((p) => p[2])), z1 = Math.max(...q.map((p) => p[2]));
  const tapas = [], o2 = sum(cara.O, esc(cara.n, 0.03)), hondo = sum(cara.O, esc(cara.n, 0.3));
  for (const s of cercanos(x0 - 0.1, z0 - 0.1, x1 + 0.1, z1 + 0.1)) {
    if (s === b || s.fino || s.fuera) continue;
    // Sección de la caja s en el plano de la cara (en coordenadas u, v)
    const seccion = (o) => { let p = [[r[0], r[1]], [r[2], r[1]], [r[2], r[3]], [r[0], r[3]]]; for (let k = 0; k < 3 && p; k++) for (const g of [-1, 1]) { const n = esc(s.e[k], g), d = s.h[k] - pun(n, res(o, s.c)), nu = pun(n, cara.U), nv = pun(n, cara.V); if (Math.abs(nu) < 1e-6 && Math.abs(nv) < 1e-6) { if (d < 0) { p = null; break; } continue; } p = corta(p, nu, nv, d); if (!p) break; } return p; };
    const p = seccion(o2); if (!p) continue;
    const c = cajaDe(p); if ((c[2] - c[0]) * (c[3] - c[1]) - Math.abs(area(p)) > 0.02) continue; // girada respecto a la cara: no se resta
    if (!seccion(hondo) && !(c[2] - c[0] > (r[2] - r[0]) * 0.98 && c[3] - c[1] > (r[3] - r[1]) * 0.98)) continue;
    // Detrás de un estorbo chico sale más barato dibujar el muro completo que recortarlo.
    const ac = (c[2] - c[0]) * (c[3] - c[1]), af = (r[2] - r[0]) * (r[3] - r[1]); if (ac < 0.12 || ac < Math.min(5, af * 0.2)) continue;
    tapas.push(c);
  }
  // Cada trozo entra 2 cm bajo lo que lo tapa: así el redondeo a centímetros no abre una rendija en la junta.
  const bajo = (u, v) => tapas.some((t) => u > t[0] && u < t[2] && v > t[1] && v < t[3]), en = (a, b) => [0.02, 0.5, 0.98].map((f) => a + (b - a) * f);
  return restarRects(r, tapas).filter((t) => t[2] - t[0] > 0.05 && t[3] - t[1] > 0.05).map(([a, b, c, d]) => [a - (en(b, d).some((v) => bajo(a - 0.01, v)) ? 0.02 : 0), b - (en(a, c).some((u) => bajo(u, b - 0.01)) ? 0.02 : 0), c + (en(b, d).some((v) => bajo(c + 0.01, v)) ? 0.02 : 0), d + (en(a, c).some((u) => bajo(u, d + 0.01)) ? 0.02 : 0)]);
}
const centros = new Map(), centroDe = (g) => { if (!centros.has(g)) { const L = cuerpos.filter((b) => b.p?.grupo === g), q = cajaDe(L.flatMap((b) => [[b.caja2[0], b.caja2[1]], [b.caja2[2], b.caja2[3]]])); centros.set(g, [(q[0] + q[2]) / 2, 0, (q[1] + q[3]) / 2]); } return centros.get(g); };
const suciedad = (p) => (p[1] < 0.5 ? 0.8 : p[1] < 1.2 ? 0.92 : 1);
/** Caja angosta (postes, vigas, perfiles): vértices compartidos con sombreado suave, sin textura. */
function pintarBarra(b, q) {
  const e = b.e, h = b.h, col = q.tinteFijo ?? tinte('liso', q.color, 1), u = uvCelda('liso'), uv = [(u.u0 + u.u1) / 2, (u.v0 + u.v1) / 2], [X, Z] = alMundo2(b.c[0], b.c[2]), malla = zonaDe(X, Z).malla, nv0 = malla.nv;
  const largo = h.indexOf(Math.max(...h)), alto = b.y0 > 2.6, V = new Array(8), plana = q.plana ?? (Math.abs(e[largo][1]) < 0.7 && Math.max(...h.filter((_, k) => k !== largo)) > 0.15); // vigas y pretiles de 30 cm en adelante, aristas vivas: el sombreado suave las haría parecer tubos
  const vert = (i, nc) => {
    if (!nc && V[i] !== undefined) return V[i];
    const s = [i & 1 ? 1 : -1, i & 2 ? 1 : -1, i & 4 ? 1 : -1], p = sum(b.c, sum(esc(e[0], s[0] * h[0]), sum(esc(e[1], s[1] * h[1]), esc(e[2], s[2] * h[2]))));
    const n = nc ?? [0, 1, 2].reduce((v, k) => (k === largo ? v : sum(v, esc(e[k], s[k]))), [0, 0, 0]), f = luzCara(girar(uni(n))) * (p[1] < 0.6 ? 0.82 : 1), c = (v) => Math.min(255, Math.round(v * f));
    return (V[i] = malla._vert(alMundo(p), q.w ?? 0, uv[0], uv[1], c(col[0]), c(col[1]), c(col[2]), Math.round(luzEn(p) * 255)));
  };
  let t = 0; const dir = pun(cru(e[0], e[1]), e[2]) > 0;
  for (let k = 0; k < 3; k++) for (const g of [0, 1]) {
    const n = esc(e[k], g ? 1 : -1), i = (k + 1) % 3, j = (k + 2) % 3; if (h[i] * h[j] * 4 < 0.004) continue;
    if (n[1] < -0.7 && !alto) continue; if (n[1] > 0.7 && (alto && plana && !q.arriba || q.sinTapa)) continue; // la vista elevada del juego sí ve los lomos
    if (k === largo && !(q.puntas) && (Math.abs(n[1]) > 0.7 ? alto : h[i] * h[j] * 4 < 0.05)) continue;
    if (q.soloFuera && Math.abs(n[1]) < 0.7 && b.p && pun(n, res(b.c, centroDe(b.p.grupo))) < 0) continue; // cara interior de un pretil: no se ve desde el piso
    // Pegada a un muro, o viéndolo a menos de 70 cm: nadie se asoma ahí.
    const pegada = [0.06, 0.7].some((dd) => [-0.9, 0, 0.9].every((f) => { const o = sum(b.c, sum(esc(n, h[k] + dd), k === largo ? [0, 0, 0] : esc(e[largo], f * h[largo]))); return [...cercanos(o[0], o[2], o[0], o[2])].some((m) => m !== b && !m.fino && !m.fuera && Math.min(...m.h) > 0.3 && dentroDe(m, o)); })); if (pegada) continue;
    const v = (x, y) => vert((g ? 1 << k : 0) + (x ? 1 << i : 0) + (y ? 1 << j : 0), plana ? n : null), A = v(0, 0), B = v(1, 0), C = v(1, 1), D = v(0, 1), o = malla.capas[CAPA.SOLIDO];
    if (g === (dir ? 1 : 0)) o.push(A, B, C, A, C, D); else o.push(A, D, C, A, C, B); t += 2;
  }
  anota(malla, nv0, t);
}
/** Tope de cajón: prisma de dos caras inclinadas con la cresta compartida (6 vértices). */
function pintarCuna(b, q) {
  const k = [0, 1, 2].filter((i) => Math.abs(b.e[i][1]) < 0.7).sort((x, y) => b.h[y] - b.h[x]), U = b.e[k[0]], V = cru([0, 1, 0], U), hu = b.h[k[0]], hv = Math.max(0.1, b.h[k[1]]), y1 = Math.max(b.y1, NIVEL + 0.12), col = tinte('liso', q.color, 1), [X, Z] = alMundo2(b.c[0], b.c[2]), malla = zonaDe(X, Z).malla, nv0 = malla.nv, u = uvCelda('liso');
  const v = (a, c, y, f) => { const p = sum(b.c, sum(esc(U, a), esc(V, c))); p[1] = y; return malla._vert(alMundo(p), 0, (u.u0 + u.u1) / 2, (u.v0 + u.v1) / 2, ...col.map((x) => Math.min(255, Math.round(x * f))), Math.round(luzEn(p) * 255)); };
  const A = v(-hu, -hv, NIVEL, 0.7), B = v(hu, -hv, NIVEL, 0.7), C = v(-hu, 0, y1, 1), D = v(hu, 0, y1, 1), E = v(-hu, hv, NIVEL, 0.7), F = v(hu, hv, NIVEL, 0.7);
  // U x V mira hacia arriba: de -V a +V las dos caras van en el mismo sentido.
  malla.capas[CAPA.SOLIDO].push(A, B, D, A, D, C, C, D, F, C, F, E); anota(malla, nv0, 4);
}
const ventanas = []; // vanos que se dibujan como módulos completos de fachada
const pisoDe = (y) => Math.floor(((y - NIVEL) / K + CFG.suelo0) / CFG.piso + 0.02), cotaPiso = (n) => aLocalY(n * CFG.piso);
/** Rectángulos con ventanas de una pared: cada tira de vidrio ocupa su piso completo. */
function vanosDe(cara, b) {
  const r = [];
  for (const w of ventanas) {
    const d = res(w.c, cara.O), k = pun(d, cara.n); if (k < -0.3 || k > 0.6) continue;
    const mitad = (V) => Math.abs(pun(w.e[0], V)) * w.h[0] + Math.abs(pun(w.e[1], V)) * w.h[1] + Math.abs(pun(w.e[2], V)) * w.h[2]; if (mitad(cara.n) > 0.35) continue;
    const u = pun(d, cara.U), hu = mitad(cara.U), v = d[1]; if (hu < 0.4 || Math.min(cara.hu, u + hu) - Math.max(-cara.hu, u - hu) < 0.4 || Math.abs(v) > cara.hv + 0.3) continue;
    const n = pisoDe(w.c[1]), v0 = Math.max(-cara.hv, cotaPiso(n) - cara.O[1]), v1 = Math.min(cara.hv, cotaPiso(n + 1) - cara.O[1]); if (v1 - v0 < 1) continue; w.usada = true;
    let u0 = Math.max(-cara.hu, u - hu), u1 = Math.min(cara.hu, u + hu); if (u0 + cara.hu < 1.1) u0 = -cara.hu; if (cara.hu - u1 < 1.1) u1 = cara.hu; r.push([u0, v0, u1, v1, w.regla.celdaPiso]);
  }
  return r;
}
const cruce = (a, b) => { const r = [Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.min(a[2], b[2]), Math.min(a[3], b[3])]; return r[2] - r[0] > 0.02 && r[3] - r[1] > 0.02 ? r : null; };
/** Dibuja una caja con su material. */
function pintarCaja(b, q) {
  if (q.cuna) return pintarCuna(b, q);
  const dims = [...b.h].sort((a, c) => c - a).map((v) => v * 2);
  if (!q.w && !q.techo && !q.tapa && (q.celda ?? 'liso') === 'liso' && dims[1] < 0.75 && !q.sinBanda) return pintarBarra(b, q);
  for (const [ic, cara] of carasDe(b).entries()) {
    const an = cara.hu * 2, al = cara.hv * 2;
    if (q.caras && !q.caras.includes(cara.tipo)) continue;
    if (cara.tipo === 'lado' && (q.dir && cara.n[0] * q.dir[0] + cara.n[2] * q.dir[1] < 0.3 || q.soloFuera && b.p && pun(cara.n, res(b.c, centroDe(b.p.grupo))) < 0)) continue; // la otra cara nunca queda a la vista
    if (q.soloGrandes && Math.min(an, al) <= dims[2] + 0.02 && dims[2] < 0.35) continue; // vidrios y tableros: sin cantos
    if (Math.min(an, al) < (q.canto ?? 0.07) || an * al < (q.areaMin ?? 0.06)) continue;
    if (cara.tipo === 'abajo' && !(cara.O[1] > 2.05 && (Math.min(an, al) > 0.5 || q.abajo))) continue;
    if (cara.tipo === 'arriba' && cara.O[1] > 3 && Math.min(an, al) < 0.6 && !q.arriba) continue; // no se ve desde el piso
    if (q.fuera) cara.O = sum(cara.O, esc(cara.n, q.fuera));
    let rs = visibles(cara, b); if (!rs.length) continue;
    if (q.cuelga && cara.tipo === 'lado') rs = rs.map((r) => (r[1] < -cara.hv + 0.01 ? [r[0], r[1] - q.cuelga, r[2], r[3]] : r)); // tapa la rendija entre el alero y el muro
    const tapa = cara.tipo !== 'lado' && (q.techo ?? q.tapa), celda = tapa || q.celda, banda = Math.min(an, al) < 0.75;
    const m0 = tapa ? (q.metrosTapa ?? 10) : (q.metros ?? 4), base = { celda, w: q.w ?? 0, capa: q.capa, ao: cara.tipo === 'lado' ? suciedad : null, color: q.tinteFijo ?? tinte(celda, tapa && q.colorTapa ? hex(q.colorTapa) : q.color, tapa ? (q.fuerzaTapa ?? q.fuerza) : q.fuerza) };
    if (cara.tipo === 'lado' && q.fachada) {
      let vs = vanosDe(cara, b); const cubre = (vs.reduce((s, v) => s + (v[2] - v[0]) * (v[3] - v[1]), 0)) / (an * al);
      if (q.fachada === 'galeria' && cubre < 0.5 && an > 8) { const n0 = pisoDe(b.y0 + 0.5), n1 = pisoDe(b.y1 - 0.5); for (let n = n0; n <= n1; n++) if (!vs.some((v) => Math.abs(v[1] - Math.max(-cara.hv, cotaPiso(n) - cara.O[1])) < 0.5)) vs.push([-cara.hu, Math.max(-cara.hv, cotaPiso(n) - cara.O[1]), cara.hu, Math.min(cara.hv, cotaPiso(n + 1) - cara.O[1])]); }
      const pu = (b.puertas ?? []).filter((p) => p.i === ic).map((p) => { const v0 = NIVEL - 0.02 - cara.O[1]; return [p.u - 1.45, v0, p.u + 1.45, v0 + 2.95]; }); // puertas de planta baja en esta pared
      const listos = [];
      for (const v of vs) {
        const n = Math.max(1, Math.round((v[2] - v[0]) / (q.modulo ?? 4.6))), m = (v[2] - v[0]) / n, y0 = cotaPiso(pisoDe(cara.O[1] + (v[1] + v[3]) / 2)) - cara.O[1], cel = v[4] ?? q.celdaPiso ?? 'uam_ventana_corrida', o = { ...base, celda: cel, w: W.VENTANA, luces: Math.round(cara.O[0] * 1.7 + cara.O[2] * 2.3 + cara.n[0] * 5) + pisoDe(cara.O[1] + (v[1] + v[3]) / 2) * 1.37, color: tinte(cel, q.color, q.fuerzaPiso ?? 0.35) };
        for (const r of rs) { const c = cruce(r, v); if (!c || c[2] - c[0] < 0.05 || c[3] - c[1] < 0.05) continue; for (const t of restarRects(c, pu)) losetas(cara.O, cara.U, cara.V, t, { m, mv: CFG.piso * K, fase: [v[0], y0], espV: false }, o); }
        listos.push(v);
      }
      for (const v of pu) for (const r of rs) { const c = cruce(r, v); if (c) losetas(cara.O, cara.U, cara.V, c, { m: 2.9, mv: 2.95, fase: [v[0], v[1]], espV: false }, { ...base, celda: 'puerta_doble', color: tinte('puerta_doble', hex('#a5a093'), 0.2) }); }
      rs = rs.flatMap((r) => restarRects(r, [...listos, ...pu])).filter((r) => r[2] - r[0] > 0.05 && r[3] - r[1] > 0.05);
    }
    if (q.rayas && cara.tipo === 'lado' && an > 1) for (let i = 0; i < q.rayas.n; i++) for (const r of rs) { // lámina acanalada: rayas largas 2 cm por delante
      const v = -cara.hv + al * (i + 0.5) / q.rayas.n, c = cruce(r, [-cara.hu, v - q.rayas.alto / 2, cara.hu, v + q.rayas.alto / 2]); if (c) losetas(sum(cara.O, esc(cara.n, 0.02)), cara.U, cara.V, c, { m: 64, mv: 99, fase: [-cara.hu, c[1]], espV: false }, { ...base, ao: null, celda: 'liso', color: tinte('liso', hex(q.rayas.color), 1) });
    }
    for (const r of rs) {
      const angosto = Math.min(r[2] - r[0], r[3] - r[1]);
      if (cara.tipo === 'abajo' && !q.abajo && angosto < 0.4) { // orilla del alero: una tira lisa tapa la rendija contra el muro
        if (angosto > 0.02 && Math.max(r[2] - r[0], r[3] - r[1]) > 1.2) losetas(cara.O, cara.U, cara.V, r, { m: 64, mv: 99, fase: [-cara.hu, r[1]], espV: false }, { ...base, celda: 'liso', color: q.tinteFijo ?? tinte('liso', tapa && q.colorTapa ? hex(q.colorTapa) : q.color, 1) }); continue;
      }
      if (banda && !q.sinBanda) { // franja angosta: piezas largas con una tira de la textura
        const liso = q.celdaBanda ?? (celda === 'liso' ? 'liso' : celda), t = liso === 'liso' ? { m: 24, mv: 99, sub: [0.45, 0.45, 0.55, 0.55] } : { m: 9, mv: al, sub: [0, 0.4, 1, Math.min(1, 0.4 + al / 9 * 1.6)] };
        losetas(cara.O, cara.U, cara.V, r, { ...t, fase: [-cara.hu, r[1]] }, { ...base, celda: liso, color: q.tinteFijo ?? tinte(liso, q.color, q.fuerza) }); continue;
      }
      if (b.vidrio && celda === 'uam_cancel' && !q.sub && cara.tipo === 'lado' && (al > 3.4 || cara.O[1] - cara.hv > NIVEL + 1.4)) { // vidriera alta: hoja con puerta a pie de piso y encima hileras de vidrios
        const m = an / Math.max(1, Math.round(an / m0)), pie = cara.O[1] - cara.hv < NIVEL + 1.4 ? Math.min(al, 2.9) : 0, resto = al - pie, f = Math.max(1, Math.round(resto / 1.35)), fase = [-cara.hu, -cara.hv];
        const abajo = pie && cruce(r, [-cara.hu, -cara.hv, cara.hu, -cara.hv + pie]), arriba = resto > 0.1 && cruce(r, [-cara.hu, -cara.hv + pie, cara.hu, cara.hv]);
        if (abajo) losetas(cara.O, cara.U, cara.V, abajo, { m, mv: pie, fase, espV: false }, base);
        if (arriba) losetas(cara.O, cara.U, cara.V, arriba, { m, mv: resto / f, fase: [-cara.hu, -cara.hv + pie], sub: [0, 0.01, 1, 0.268], espV: false }, base); continue;
      }
      const m = q.entero === false ? m0 : an / Math.max(1, Math.round(an / m0)), mv = q.alto ?? m0;
      losetas(cara.O, cara.U, cara.V, r, { m, mv: cara.tipo === 'lado' ? (q.altoEntero ? al / Math.max(1, Math.round(al / mv)) : mv) : m0, fase: [-cara.hu, cara.tipo === 'lado' && !q.altoEntero ? (q.fachada ? cotaPiso(0) : NIVEL) - cara.O[1] : -cara.hv], sub: q.sub, espV: q.espV, espU: q.espU }, base);
    }
  }
}
/** ¿Hay algo (columna, viga, barandal, banda de color) delante de una puerta puesta en u sobre la cara c? */
function puertaTapada(b, c, u, fondo) {
  const o = sum(c.O, esc(c.U, u)), q = [[-1.4, 0], [1.4, 0], [-1.4, 3.6], [1.4, 3.6]].map(([a, d]) => sum(o, sum(esc(c.U, a), esc(c.n, d)))), xs = q.map((p) => p[0]), zs = q.map((p) => p[2]);
  return [...cercanos(Math.min(...xs), Math.min(...zs), Math.max(...xs), Math.max(...zs)), ...cuerpos.filter((k) => k.regla.sinTapar)].some((k) => {
    if (k === b || k.oculto || k.vidrio || k.usada || k.regla.franja || k.regla.pisable || k.y0 > NIVEL + 2.3 || k.y1 < NIVEL + 0.3) return false;
    const e = esquinas(k).map((p) => res(p, o)), eu = e.map((d) => pun(d, c.U)), en = e.map((d) => pun(d, c.n));
    return Math.max(...eu) > -1.35 && Math.min(...eu) < 1.35 && Math.max(...en) > 0.03 && Math.min(...en) < fondo;
  });
}
/** Pega cada puerta a la pared con fachada que le queda enfrente: los vanos reales del modelo y las entradas de rutas.json. Se corre hasta 3 m para librar columnas. */
function asignarPuertas() {
  const pts = []; for (const p of piezas) if (/_acceso_dintel_/.test(p.nombre) && p.mn[1] < NIVEL + 3) pts.push([(p.mn[0] + p.mx[0]) / 2, (p.mn[2] + p.mx[2]) / 2, 3]);
  for (const n of rutas.nodos) if (n.tipo === 'entrada') pts.push([...aLocal2((n.lon - CFG.lon0) * M_LON, -(n.lat - CFG.lat0) * M_LAT), 9]);
  for (const c of CFG.puertas ?? []) pts.push([...deCroquis(...c), 6]);
  const vidrieras = cuerpos.filter((b) => b.vidrio && b.y0 < NIVEL + 1 && b.y1 > NIVEL + 1.9);
  for (const [x, z, r] of pts) {
    let m = null;
    for (const b of cuerpos) if (b.regla.fachada && !b.oculto && b.y0 < NIVEL + 0.3) carasDe(b).forEach((c, i) => { if (c.tipo !== 'lado') return; const d = res([x, c.O[1], z], c.O), k = pun(d, c.n), u = pun(d, c.U); if (k < -1 || k > r || Math.abs(u) > c.hu - 1.6) return; if (!m || Math.abs(k) < m.k) m = { k: Math.abs(k), b, i, u, p: sum(c.O, esc(c.U, u)) }; });
    if (!m || vidrieras.some((v) => Math.hypot(...[0, 2].map((k) => m.p[k] - v.c[k])) < Math.max(v.h[0], v.h[2]) + 2)) continue; // ya hay cancel de acceso
    const cara = carasDe(m.b)[m.i], busca = (fondo) => [0, 0.4, -0.4, 0.8, -0.8, 1.2, -1.2, 1.6, -1.6, 2, -2, 2.5, -2.5, 3, -3].find((d) => Math.abs(m.u + d) < cara.hu - 1.6 && !puertaTapada(m.b, cara, m.u + d, fondo)), paso = busca(3.5) ?? busca(2.2);
    if (paso === undefined) continue; const u = m.u + paso, pu = sum(cara.O, esc(cara.U, u));
    if ((m.b.puertas ??= []).some((q) => q.i === m.i && Math.abs(q.u - u) < 3.4)) continue;
    m.b.puertas.push({ i: m.i, u }); puertasPuestas.push(pu);
    for (const k of [...cuerpos]) { // las repisas de la fachada se interrumpen en la puerta
      if (!k.regla.franja || k.y1 > NIVEL + 2.9) continue; const l = k.h.indexOf(Math.max(...k.h)), d = res(pu, k.c), a = pun(d, k.e[l]); if (Math.abs(a) > k.h[l] + 1.4 || Math.hypot(...[0, 2].map((i) => d[i] - k.e[l][i] * a)) > 0.6) continue;
      for (const [g, h] of [[-k.h[l], a - 1.45], [a + 1.45, k.h[l]]]) if (h - g > 0.3) cuerpos.push(preparar({ ...k, c: sum(k.c, esc(k.e[l], (g + h) / 2)), h: k.h.map((v, i) => (i === l ? (h - g) / 2 : v)) }));
      k.oculto = true;
    }
  }
}
const puertasPuestas = [];
/** Junta cajas iguales puestas en fila (vidrios de una cancelería, tubos de un colector...). */
function unirCajas(L, hueco) {
  L = L.map((b) => ({ ...b, h: [...b.h], c: [...b.c] }));
  for (let cambio = true; cambio;) {
    cambio = false;
    for (let i = 0; i < L.length; i++) for (let j = i + 1; j < L.length; j++) {
      const A = L[i], B = L[j], d = res(B.c, A.c); if (lon(d) > lon(A.h) + lon(B.h) + hueco) continue;
      const pr = [0, 1, 2].map((k) => pun(d, A.e[k])), hb = [0, 1, 2].map((k) => Math.abs(pun(B.e[0], A.e[k])) * B.h[0] + Math.abs(pun(B.e[1], A.e[k])) * B.h[1] + Math.abs(pun(B.e[2], A.e[k])) * B.h[2]);
      if (Math.max(...[0, 1, 2].map((k) => Math.abs(pun(A.e[0], B.e[k])))) < 0.999) continue;
      const malos = [0, 1, 2].filter((k) => Math.abs(pr[k]) > 0.06 || Math.abs(hb[k] - A.h[k]) > 0.06); if (malos.length !== 1) continue;
      const k = malos[0]; if (Math.abs(pr[k]) - A.h[k] - hb[k] > hueco) continue;
      const m0 = Math.min(-A.h[k], pr[k] - hb[k]), m1 = Math.max(A.h[k], pr[k] + hb[k]); A.c = sum(A.c, esc(A.e[k], (m0 + m1) / 2)); A.h[k] = (m1 - m0) / 2; preparar(A); L.splice(j, 1); j--; cambio = true;
    }
  }
  return L;
}

// ═════════════════════════ 9. Mallas curvas y esculturas: decimado por cuádricas ═════════════════════════
function decimar(tris, objetivo) {
  const V = [], mapa = new Map(), T = [];
  for (const t of tris) { const i = t.map((p) => { const k = p.map((v) => Math.round(v * 500)).join(); if (!mapa.has(k)) { mapa.set(k, V.length); V.push([...p]); } return mapa.get(k); }); if (i[0] !== i[1] && i[1] !== i[2] && i[0] !== i[2]) T.push(i); }
  const Q = V.map(() => new Float64Array(10)), viva = T.map(() => true), deV = V.map(() => new Set());
  const mete = (q, n, d, w) => { const [a, b, c] = n; [a * a, a * b, a * c, a * d, b * b, b * c, b * d, c * c, c * d, d * d].forEach((v, i) => { q[i] += v * w; }); };
  const bordes = new Map();
  T.forEach((t, i) => {
    const c = cru(res(V[t[1]], V[t[0]]), res(V[t[2]], V[t[0]])), l = lon(c); if (l < 1e-10) { viva[i] = false; return; } const n = esc(c, 1 / l), d = -pun(n, V[t[0]]);
    for (const v of t) { mete(Q[v], n, d, l); deV[v].add(i); }
    for (let k = 0; k < 3; k++) { const a = Math.min(t[k], t[(k + 1) % 3]), b = Math.max(t[k], t[(k + 1) % 3]), q = `${a},${b}`; if (!bordes.has(q)) bordes.set(q, { a, b, n, c: 0 }); bordes.get(q).c++; }
  });
  for (const { a, b, n, c } of bordes.values()) if (c === 1) { const e = res(V[b], V[a]), m = uni(cru(e, n)), d = -pun(m, V[a]), w = pun(e, e) * 6; mete(Q[a], m, d, w); mete(Q[b], m, d, w); }
  const err = (q, [x, y, z]) => q[0] * x * x + 2 * q[1] * x * y + 2 * q[2] * x * z + 2 * q[3] * x + q[4] * y * y + 2 * q[5] * y * z + 2 * q[6] * y + q[7] * z * z + 2 * q[8] * z + q[9];
  const ver = V.map(() => 0), monton = [];
  const sube = (n) => { monton.push(n); let i = monton.length - 1; while (i > 0) { const p = (i - 1) >> 1; if (monton[p].e <= monton[i].e) break; [monton[p], monton[i]] = [monton[i], monton[p]]; i = p; } };
  const saca = () => { const r = monton[0], u = monton.pop(); if (monton.length) { monton[0] = u; let i = 0; for (;;) { let m = i; for (const h of [2 * i + 1, 2 * i + 2]) if (h < monton.length && monton[h].e < monton[m].e) m = h; if (m === i) break; [monton[m], monton[i]] = [monton[i], monton[m]]; i = m; } } return r; };
  const propone = (a, b) => { const q = Q[a].map((v, i) => v + Q[b][i]); let mejor = null; for (const p of [V[a], V[b], esc(sum(V[a], V[b]), 0.5)]) { const e = err(q, p); if (!mejor || e < mejor.e) mejor = { e, p }; } sube({ e: mejor.e + 1e-9 * lon(res(V[a], V[b])), p: mejor.p, a, b, va: ver[a], vb: ver[b] }); };
  for (const { a, b } of bordes.values()) propone(a, b);
  let n = viva.filter(Boolean).length;
  while (n > objetivo && monton.length) {
    const h = saca(); if (ver[h.a] !== h.va || ver[h.b] !== h.vb) continue;
    // No voltear caras
    let mal = false;
    for (const v of [h.a, h.b]) for (const i of deV[v]) { const t = T[i]; if (!viva[i] || (t.includes(h.a) && t.includes(h.b))) continue; const p = t.map((k) => V[k]), q = t.map((k) => (k === v ? h.p : V[k])), n0 = cru(res(p[1], p[0]), res(p[2], p[0])), n1 = cru(res(q[1], q[0]), res(q[2], q[0])); if (pun(n0, n1) < 0.2 * lon(n0) * lon(n1)) { mal = true; break; } }
    if (mal) continue;
    V[h.a] = [...h.p]; Q[h.a] = Q[h.a].map((v, i) => v + Q[h.b][i]); ver[h.a]++; ver[h.b]++;
    for (const i of deV[h.b]) { if (!viva[i]) continue; if (T[i].includes(h.a)) { viva[i] = false; n--; } else { T[i] = T[i].map((k) => (k === h.b ? h.a : k)); deV[h.a].add(i); } }
    const vec = new Set(); for (const i of deV[h.a]) if (viva[i]) for (const k of T[i]) if (k !== h.a) vec.add(k); for (const k of vec) propone(h.a, k);
  }
  return T.filter((_, i) => viva[i]).map((t) => t.map((k) => V[k]));
}
/** Dibuja triángulos sueltos. suave = normales promediadas (superficies curvas); si no, facetas. UV planas por la cara dominante. */
function pintarTris(tris, q) {
  const N = new Map(), k = (p) => p.map((v) => Math.round(v * 100)).join();
  if (q.suave) for (const t of tris) { const n = cru(res(t[1], t[0]), res(t[2], t[0])); for (const p of t) { const c = N.get(k(p)) ?? [0, 0, 0]; N.set(k(p), sum(c, n)); } }
  const celda = q.celda ?? 'liso', m = q.metros ?? 4, col = tinte(celda, q.color, q.fuerza);
  for (const t of tris) {
    const c = cru(res(t[1], t[0]), res(t[2], t[0])), l = lon(c); if (l < 2e-4) continue; const n = esc(c, 1 / l); if (q.sinFondo && n[1] < -0.2 || q.centro && Math.abs(n[1]) < 0.7 && pun(n, res(t[0], q.centro)) < 0) continue; if (!q.bajo && n[1] < -0.85 && t.every((p) => p[1] < 1.2)) continue;
    const e = Math.abs(n[1]) > 0.7 ? [0, 2] : Math.abs(n[0]) > Math.abs(n[2]) ? [2, 1] : [0, 1], u0 = Math.floor(Math.min(...t.map((p) => p[e[0]])) / m), v0 = Math.floor(Math.min(...t.map((p) => p[e[1]])) / m);
    const uv = celda === 'liso' ? [[0.5, 0.5], [0.5, 0.5], [0.5, 0.5]] : t.map((p) => [Math.min(1, p[e[0]] / m - u0), 1 - Math.min(1, p[e[1]] / m - v0)]);
    const s0 = luzCara(girar(n)); emitir(t, uv, { celda, color: col, capa: q.capa, w: q.w, doble: q.doble, sombra: q.suave ? 1 : undefined, ao: q.suave ? (p) => { const a = uni(N.get(k(p))); return pun(a, n) > 0.45 ? luzCara(girar(a)) : s0; } : null });
  }
}

const rutas = fs.existsSync(path.join(FUENTE, 'rutas.json')) ? JSON.parse(fs.readFileSync(path.join(FUENTE, 'rutas.json'), 'utf8')) : { nodos: [], destinos: [] };

// ═════════════════════════ 10. Clasificación ═════════════════════════
const tono = ([r, g, b]) => { const mx = Math.max(r, g, b), mn = Math.min(r, g, b), d = mx - mn, s = mx ? d / mx : 0; let h = 0; if (d) h = mx === r ? ((g - b) / d) % 6 : mx === g ? (b - r) / d + 2 : (r - g) / d + 4; return { h: (h * 60 + 360) % 360, s, v: mx / 255 }; };
/** Material de una superficie de suelo por su color. */
function sueloAuto(c) {
  const { h, s, v } = tono(c);
  if (h > 60 && h < 170 && s > 0.14) return { celda: 'pasto', metros: 10 };
  if (h < 32 && s > 0.28) return { celda: 'uam_plaza', metros: 4 };
  if (h >= 32 && h <= 60 && s > 0.26 && v < 0.68) return { celda: 'tierra', metros: 8 };
  if (v < 0.42) return { celda: 'asfalto', metros: 10 };
  if (v < 0.6) return { celda: 'adoquin_gris', metros: 4 };
  return { celda: 'banqueta', metros: 5 };
}
/** La misma caja con otra cota de abajo o de arriba (null = la suya). Solo cajas derechas. */
function estirar(k, y0, y1) { const i = k.e.findIndex((e) => Math.abs(e[1]) > 0.999); if (i < 0) return k; const a = y0 ?? k.c[1] - k.h[i], b = y1 ?? k.c[1] + k.h[i]; return { ...k, c: [k.c[0], (a + b) / 2, k.c[2]], h: k.h.map((v, j) => (j === i ? (b - a) / 2 : v)) }; }
const esVidrio = (p) => /(vidrio|cristal|ventana|ventanal|acristal|cancel_|_cancel|vidriado)/i.test(p.nombre);
const pinturas = [], marcas = [], muros = [], cuerpos = [], curvas = [], pisables = [], arboles = [], lamparas = [], sembrados = [], fichas = [], omitidas = new Map();
for (const p of piezas) {
  const q = p.regla, dx = p.mx[0] - p.mn[0], dy = p.mx[1] - p.mn[1], dz = p.mx[2] - p.mn[2], d = [dx, dy, dz].sort((a, b) => b - a);
  let hacer = q.hacer;
  if (p.a < 0.3 && hacer === 'auto') hacer = 'nada';
  if (!p.caja && (q.comoCaja || (hacer === 'auto' || hacer === 'malla' && !q.tris) && p.nt <= 200 && d[0] > 0.8)) { // tubos y perfiles: bastan ocho vértices
    const k = cajaAjustada(p), e = [...k.h].sort((a, b) => b - a); if (q.comoCaja || e[1] < 0.3 && e[0] > e[1] * 3.2 && k.c[1] > NIVEL) { p.caja = k; if (!q.comoCaja) k.h = k.h.map((v) => (v === e[0] ? v : v * 0.86)); }
  }
  if (hacer === 'auto') {
    const bajo = p.mx[1] < NIVEL + 0.17 && dy < 0.45 || p.mx[1] < NIVEL + 0.02;
    if (bajo && dx * dz > 5 && Math.min(dx, dz) > 0.9) hacer = 'suelo';
    else if (bajo) hacer = 'nada';
    else if (p.caja) { const e = p.caja.h.map((v) => v * 2).sort((a, b) => b - a); hacer = e[1] < 0.13 || e[0] * e[1] < 0.25 ? 'nada' : esVidrio(p) ? 'vidrio' : 'caja'; }
    else hacer = d[0] < 0.6 || p.nt < 6 && d[1] < 0.3 ? 'nada' : 'malla';
  }
  p.hacer = hacer; const col = q.color ? hex(q.color) : p.c;
  if (hacer === 'nada') { const k = p.grupo + ' · ' + p.nombre.replace(/\d+/g, '#'); omitidas.set(k, (omitidas.get(k) ?? 0) + p.nt); continue; }
  if (hacer === 'suelo') { const a = { ...sueloAuto(col), ...q }; for (const c of p.caja ? [positivo(envolvente(esquinas(p.caja).map((e) => [e[0], e[2]])))] : superficie(p, q.tol ?? 0.12)) if (Math.abs(area(c)) > 0.05) pinturas.push({ p: c, y: p.mx[1] + (q.sube ?? 0), celda: a.celda, metros: a.metros ?? 4, color: tinte(a.celda, col, a.fuerza ?? 0.55), nombre: p.nombre, alza: q.alza }); }
  else if (hacer === 'marca') marcas.push({ p, q });
  else if (hacer === 'muro' || hacer === 'reja' || hacer === 'malla_ciclon') muros.push({ p, q });
  else if (hacer === 'arbol' || hacer === 'copas' || hacer === 'troncos') arboles.push({ p, q });
  else if (hacer === 'lampara') lamparas.push({ p, q });
  else if (hacer === 'tarjeta') fichas.push({ p, q });
  else if (hacer === 'plantar') sembrados.push({ x: (p.mn[0] + p.mx[0]) / 2, z: (p.mn[2] + p.mx[2]) / 2, y0: q.y0 ? p.mn[1] : undefined, alto: q.alto ?? p.mx[1] - NIVEL, ancho: q.ancho ?? Math.max(dx, dz), celda: q.celda });
  else if ((hacer === 'caja' || hacer === 'vidrio') && p.caja) {
    const k = q.cota ? estirar(p.caja, ...q.cota) : q.franja ? estirar(p.caja, p.mx[1] - q.franja[1], p.mx[1] - q.franja[0]) : p.caja, b = preparar({ ...k, h: k.h.map((v) => Math.max(v, (q.espesor ?? 0) / 2)), p, regla: q }); b.fino = Math.min(...b.h) < 0.12 || hacer === 'vidrio' || !!q.fino; b.vidrio = hacer === 'vidrio';
    cuerpos.push(b); solidos.push(b); if (!q.sinTapar) meter(b); if (q.pisable) pisables.push(b);
  } else curvas.push(p);
}

// --pieza <regex>: qué se hizo con las piezas que cumplan (para ajustar las reglas).
if (opcion('--pieza')) { const R = new RegExp(opcion('--pieza'), 'i'); for (const p of piezas.filter((q) => R.test(q.ruta))) console.log(p.grupo, '·', p.nombre, '->', p.hacer, p.caja ? 'caja' : 'malla', p.nt + 't', '#' + p.c.map((v) => Math.round(v).toString(16).padStart(2, '0')).join(''), 'a' + p.a, 'y', p.mn[1].toFixed(2), p.mx[1].toFixed(2), 'dim', [0, 1, 2].map((k) => (p.mx[k] - p.mn[k]).toFixed(2)).join('/'), 'croquis', [0, 2].map((k) => ((p.mn[k] + p.mx[k]) / 2 / K / CFG.croquis.s + (k ? CFG.croquis.cy : CFG.croquis.cx)).toFixed(0)).join(), 'regla', p.regla.r ?? '-'); }
// Lo que queda por completo dentro de un cuerpo macizo no se ve: fuera.
const macizos = solidos.filter((b) => !b.fino && Math.min(...b.h) > 0.6 && !b.regla.hueco);
for (const q of REGLAS.filter((x) => x.unir)) { // filas de piezas iguales -> una sola
  const mias = cuerpos.filter((b) => b.regla === q), n = unirCajas(mias, q.unir); if (n.length === mias.length) continue;
  for (const b of mias) { cuerpos.splice(cuerpos.indexOf(b), 1); b.fuera = true; } cuerpos.push(...n); if (!q.sinTapar) n.forEach(meter);
}
for (const b of cuerpos) if (b.regla.ventana) ventanas.push(b);
// Lo que queda a un palmo del piso porque su base era demasiado chica para dibujarse se prolonga hasta el piso.
{
  const cajas = [...cuerpos.map((b) => ({ b, k: b.caja2, y0: b.y0, y1: b.y1 })), ...curvas.map((p) => ({ b: p, k: [p.mn[0], p.mn[2], p.mx[0], p.mx[2]], y0: p.mn[1], y1: p.mx[1] }))];
  for (const { b, k, y0 } of cajas) {
    if (!b.regla || b.vidrio || !b.h || b.regla.pie || b.regla.cota || y0 < NIVEL + 0.04 || y0 > NIVEL + 0.45 || Math.min(k[2] - k[0], k[3] - k[1]) < 0.25) continue;
    if (cajas.some((o) => o.b !== b && o.k[0] < k[2] && o.k[2] > k[0] && o.k[1] < k[3] && o.k[3] > k[1] && o.y0 < y0 - 0.02 && o.y1 > y0 - 0.08)) continue;
    const n = estirar(b, NIVEL - 0.02, null); b.c = n.c; b.h = n.h; preparar(b);
  }
}
const oculto = (puntos, yo) => macizos.some((m) => m !== yo && puntos.every((q) => dentroDe(m, q, 0.02)));
for (const b of cuerpos) if (oculto(esquinas(b), b)) b.oculto = true;

// ═════════════════════════ 11. Suelo: partición sin traslapes ═════════════════════════
const pPredio = piezas.find((p) => p.nombre === CFG.predio);
const PREDIO = positivo(contornos(pPredio, 0)[0]);
const BLOQUE = 40; // múltiplo de todas las losetas de suelo (4, 5, 8 y 10 m): los bloques no agregan cortes
/** Une piezas convexas vecinas que comparten un lado entero y siguen siendo convexas. */
function fusionar(ps) {
  const ig = (a, b) => Math.abs(a[0] - b[0]) < 2e-3 && Math.abs(a[1] - b[1]) < 2e-3, g = (a, b, c) => (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
  const limpia = (p) => { // de uno en uno: quitar dos vecinos a la vez se llevaría la esquina
    p = [...p]; for (let i = 0; i < p.length && p.length > 2;) { const b = p[(i + 1) % p.length]; if (Math.hypot(p[i][0] - b[0], p[i][1] - b[1]) < 2e-3) p.splice(i, 1); else i++; }
    for (let i = 0; i < p.length && p.length > 2;) { const a = p[(i + p.length - 1) % p.length], q = p[i], b = p[(i + 1) % p.length]; if (Math.abs(g(a, q, b)) <= 2e-4 * (1 + Math.hypot(b[0] - a[0], b[1] - a[1]))) { p.splice(i, 1); i = Math.max(0, i - 1); } else i++; }
    return p;
  };
  ps = ps.map((p) => limpia(p)).filter((p) => p.length > 2);
  const cj = ps.map(cajaDe);
  for (let i = 0; i < ps.length; i++) {
    let cambio = false;
    for (let j = 0; j < ps.length && !cambio; j++) {
      if (i === j || cj[i][0] > cj[j][2] + 0.01 || cj[j][0] > cj[i][2] + 0.01 || cj[i][1] > cj[j][3] + 0.01 || cj[j][1] > cj[i][3] + 0.01) continue;
      const A = ps[i], B = ps[j];
      for (let x = 0; x < A.length && !cambio; x++) for (let y = 0; y < B.length; y++) if (ig(A[x], B[(y + 1) % B.length]) && ig(A[(x + 1) % A.length], B[y])) {
        let n = []; for (let k = 1; k <= A.length; k++) n.push(A[(x + k) % A.length]); for (let k = 2; k < B.length; k++) n.push(B[(y + k) % B.length]);
        if (n.every((q, k) => g(q, n[(k + 1) % n.length], n[(k + 2) % n.length]) > -1e-3)) { n = limpia(n); if (n.length > 2) { ps[i] = n; cj[i] = cajaDe(n); ps.splice(j, 1); cj.splice(j, 1); cambio = true; } }
        break;
      }
    }
    if (cambio) i = -1;
  }
  return ps;
}
// Luz del piso: hoyos bajo los edificios, pie de muro oscuro, sombra de sol proyectada (la misma dirección que hornea luzCara) y penumbra de los árboles.
const deCanto = (b) => b.e.findIndex((e) => Math.abs(e[1]) > 0.999), anchoMin = (b) => { const k = deCanto(b); return k < 0 ? 0 : Math.min(...[0, 1, 2].filter((i) => i !== k).map((i) => b.h[i])); };
const plantaDe = (b, m = 0) => { const k = deCanto(b), [i, j] = [0, 1, 2].filter((x) => x !== k), P = (u, v) => [b.c[0] + b.e[i][0] * u + b.e[j][0] * v, b.c[2] + b.e[i][2] * u + b.e[j][2] * v], a = b.h[i] + m, c = b.h[j] + m; return positivo([P(-a, -c), P(a, -c), P(a, c), P(-a, c)]); };
const SOMBRA = 0.64, sombrasSol = [], rejaS = new Map();
function prepararSombras() {
  const L = [], proy = ([x, y, z]) => { const t = Math.max(0, y - NIVEL) / SOL_L[1]; return [x - SOL_L[0] * t, z - SOL_L[2] * t]; };
  for (const b of cuerpos) { if (b.oculto || b.regla.sinSombra || b.vidrio || b.y1 < NIVEL + 1.8 || anchoMin(b) < 0.45 && Math.max(...b.h) * (b.y1 - b.y0) < 5) continue; L.push(positivo(envolvente(esquinas(b).map(proy)))); }
  for (const p of curvas) { if (p.regla.sinSombra || p.mx[1] < NIVEL + 2 || Math.max(p.mx[0] - p.mn[0], p.mx[2] - p.mn[2]) < 2.5) continue; const v = []; for (let i = 0; i < p.L.length; i += 3) v.push(proy([p.L[i], p.L[i + 1], p.L[i + 2]])); L.push(simplificar(positivo(envolvente(v)), 0.25)); }
  for (const S of L.filter((q) => area(q) > (CFG.sombraMinima ?? 14)).sort((a, b) => area(b) - area(a))) { if (sombrasSol.some((g) => S.every(([x, z]) => enPoli(x, z, g) || distPoli(x, z, g) < 0.9))) continue; S.caja = cajaDe(S); sombrasSol.push(S); }
}
const enSombra = (x, z) => sombrasSol.some((S) => x > S.caja[0] && x < S.caja[2] && z > S.caja[1] && z < S.caja[3] && enPoli(x, z, S));
/** Factor de luz ambiente de un punto del piso (0.62 pegado a un muro, 1 en campo abierto). */
function aoPiso(p) {
  let f = 1; const [x, , z] = p;
  for (const b of cercanos(x - 3.2, z - 3.2, x + 3.2, z + 3.2)) { if (b.fuera || b.oculto || b.y0 > NIVEL + 0.4 || b.y1 < NIVEL + 1.4 || Math.min(...b.h) < 0.12) continue; const d = res([x, b.c[1], z], b.c), e = Math.hypot(...[0, 1, 2].map((k) => Math.max(0, Math.abs(pun(d, b.e[k])) - b.h[k]))); if (e < 3.2) f = Math.min(f, 0.64 + 0.36 * Math.sqrt(e / 3.2)); }
  let copa = 0; for (const t of plantas) { const dx = t.x - x, dz = t.z - z; if (dx > 7 || dx < -7 || dz > 7 || dz < -7 || t.celda === 'nopal' || t.celda === 'maguey') continue; copa += Math.max(0, 1 - Math.hypot(dx, dz) / (t.ancho * 0.75)); }
  return f * (1 - 0.3 * Math.min(1, copa)) * (0.95 + 0.05 * azar(Math.round(x), Math.round(z)));
}
function hacerSuelo() {
  autor = 'suelo'; prepararSombras();
  for (const b of cuerpos) { if (b.oculto || b.regla.atravesable || b.vidrio || b.y0 > NIVEL + 0.15 || b.y1 < NIVEL + (b.regla.pisable || b.regla.huella ? 0.3 : 1.2) || anchoMin(b) < 1.4) continue; pinturas.push({ p: plantaDe(b, -0.2), y: 1e6, hueco: true }); }
  pinturas.forEach((q, i) => { q.i = i; q.caja = cajaDe(q.p); }); pinturas.sort((a, b) => b.y - a.y || b.i - a.i);
  const base = { celda: CFG.base?.celda ?? 'pasto', metros: CFG.base?.metros ?? 10, color: tinte(CFG.base?.celda ?? 'pasto', hex(CFG.base?.color ?? '#82a276'), 0.5) };
  // El piso llega 5 cm más allá del perímetro que respeta la ciudad (que va 40 cm por fuera de la barda): sin rendija en las puertas. Esa orilla es de concreto.
  const PISO = agrandar(PREDIO, 0.45), conv = convexas(PISO), convP = convexas(PREDIO), orilla = { celda: 'liso', metros: BLOQUE, color: hex('#a29c90') }, [bx0, bz0, bx1, bz1] = cajaDe(PISO);
  for (let i = Math.floor(bx0 / BLOQUE); i * BLOQUE < bx1; i++) for (let j = Math.floor(bz0 / BLOQUE); j * BLOQUE < bz1; j++) {
    const x0 = i * BLOQUE, z0 = j * BLOQUE, x1 = x0 + BLOQUE, z1 = z0 + BLOQUE, celda = [[x0, z0], [x1, z0], [x1, z1], [x0, z1]];
    let resto = conv.map((c) => reparte(celda, c).dentro).filter(Boolean); if (!resto.length) continue;
    const grupos = new Map(), mete = (q, p) => { const k = `${q.celda}|${q.metros}|${q.color}`; if (!grupos.has(k)) grupos.set(k, { q, ps: [] }); grupos.get(k).ps.push(p); };
    for (const q of pinturas) {
      if (q.caja[0] >= x1 || q.caja[2] <= x0 || q.caja[1] >= z1 || q.caja[3] <= z0) continue;
      const n = []; for (const r of resto) { const { dentro, fuera } = reparte(r, q.p); if (dentro && !q.hueco) mete(q, dentro); n.push(...fuera); }
      resto = n; if (!resto.length) break;
    }
    for (const c of convP) { const n = []; for (const r of resto) { const { dentro, fuera } = reparte(r, c); if (dentro) mete(base, dentro); n.push(...fuera); } resto = n; }
    for (const r of resto) mete(orilla, r);
    const cerca = sombrasSol.filter((S) => S.caja[0] < x1 && S.caja[2] > x0 && S.caja[1] < z1 && S.caja[3] > z0);
    for (const { q, ps } of grupos.values()) {
      if (DETALLE) autor = 'suelo · ' + (q.nombre ?? 'base').replace(/\d+/g, '#') + ' ' + q.celda; let sol = fusionar(ps); const som = [];
      for (const S of cerca) { const n = []; for (const r of sol) { const { dentro, fuera } = reparte(r, S); if (dentro) som.push(dentro); n.push(...fuera); } sol = n; }
      for (const p of som.length ? fusionar(sol) : sol) teselar(p, q, 1); for (const p of fusionar(som)) teselar(p, q, SOMBRA);
    }
  }
}
const PASO_LUZ = 5;
/** Corta una pieza de suelo en la rejilla de su textura (más fina cerca de un farol para que la luz se note) y la dibuja a nivel. */
function teselar(p, q, luzSol = 1) {
  const [a, b, c, d] = cajaDe(p), m = q.metros;
  for (let i = Math.floor(a / m + 1e-6); i * m < c - 1e-6; i++) for (let j = Math.floor(b / m + 1e-6); j * m < d - 1e-6; j++) {
    let r = corta(p, -1, 0, -i * m); r = r && corta(r, 1, 0, (i + 1) * m); r = r && corta(r, 0, -1, -j * m); r = r && corta(r, 0, 1, (j + 1) * m); if (!r || Math.abs(area(r)) < 0.012) continue;
    const fino = m > PASO_LUZ && faroles.some((f) => Math.hypot(Math.max(0, i * m - f[0], f[0] - (i + 1) * m), Math.max(0, j * m - f[1], f[1] - (j + 1) * m)) < 5.5) ? 2 : 1, h = m / fino;
    for (let u = 0; u < fino; u++) for (let v = 0; v < fino; v++) {
      let t = r; if (fino > 1) { const x = i * m + u * h, z = j * m + v * h; t = corta(t, -1, 0, -x); t = t && corta(t, 1, 0, x + h); t = t && corta(t, 0, -1, -z); t = t && corta(t, 0, 1, z + h); if (!t) continue; }
      const uv = t.map(([x, z]) => [espejo(i, x / m - i), espejo(j, z / m - j)]);
      // En (x, z) el área positiva mira hacia abajo: se invierte para que la cara mire al cielo.
      emitir(t.map(([x, z]) => [x, NIVEL + (q.alza ?? 0), z]).reverse(), uv.reverse(), { celda: q.celda, color: q.color, capa: CAPA.SUELO, ao: (v) => aoPiso(v) * luzSol });
    }
  }
}
/** Manto de respaldo 6 cm más abajo: tapa las rendijas entre losetas de distinto tamaño. */
function hacerManto() {
  autor = 'manto'; const col = tinte('liso', hex('#5d6146'), 1);
  const mundo = agrandar(PREDIO, 0.45).map(([x, z]) => alMundo2(x, z)), conv = convexas(positivo(mundo)), [a, b, c, d] = cajaDe(mundo);
  for (let i = Math.floor(a / ZONA); i * ZONA < c; i++) for (let j = Math.floor(b / ZONA); j * ZONA < d; j++) for (const p of conv) {
    let r = corta(p, -1, 0, -i * ZONA); r = r && corta(r, 1, 0, (i + 1) * ZONA); r = r && corta(r, 0, -1, -j * ZONA); r = r && corta(r, 0, 1, (j + 1) * ZONA); if (!r) continue;
    emitir(r.map(([x, z]) => { const [u, v] = aLocal2(x, z); return [u, NIVEL - 0.06, v]; }).reverse(), r.map(() => [0.5, 0.5]), { celda: 'liso', color: col, capa: CAPA.SUELO });
  }
}
/** Raya recta sobre el piso de a hacia b, en piezas de `metros` con una tira distinta de la textura cada una. */
function raya(a, b, ancho, y, q, c) {
  const largo = Math.hypot(b[0] - a[0], b[1] - a[1]); if (largo < 0.35) return; const U = [(b[0] - a[0]) / largo, 0, (b[1] - a[1]) / largo], V = cru([0, 1, 0], U), celda = q.celda ?? 'raya_blanca', n = Math.max(1, Math.round(largo / (q.metros ?? 9))), t = largo / n, col = q.tinteFijo ?? tinte(celda, c, q.fuerza ?? 0.6);
  for (let i = 0; i < n; i++) {
    const O = sum([a[0], y, a[1]], esc(U, i * t)), P = (u, v) => sum(O, sum(esc(U, u), esc(V, v * ancho / 2))), f = Math.min(1, ancho / t), f0 = (Math.abs(Math.round(a[0] * 7 + a[1] * 3)) % 16) / 16 * (1 - f), m = P(t / 2, 0), u0 = i & 1, u1 = 1 - u0;
    emitir([P(0, -1), P(t, -1), P(t, 1), P(0, 1)], [[u0, f0], [u1, f0], [u1, f0 + f], [u0, f0 + f]], { celda, color: col, capa: CAPA.MARCAS, ao: enSombra(m[0], m[2]) ? () => 0.7 : null });
  }
}
/** Rayas y calcas sobre el piso (capa MARCAS). Las cajas planas alineadas se unen en una sola raya. */
function hacerMarcas() {
  const filas = new Map();
  for (const { p, q } of marcas) {
    autor = 'marcas' + (DETALLE ? ' · ' + p.nombre.replace(/\d+/g, '#') : ''); const c = q.color ? hex(q.color) : p.c, y = (p.mn[1] > NIVEL + 0.3 ? p.mn[1] : NIVEL) + 0.012 + (q.alza ?? 0);
    if (!p.caja) { const celda = q.celda ?? 'raya_blanca'; for (const c0 of superficie(p, q.tol ?? 0.08)) { const k = cajaDe(c0), m = Math.max(k[2] - k[0], k[3] - k[1]); emitir(c0.map(([x, z]) => [x, y, z]).reverse(), c0.map(([x, z]) => [(x - k[0]) / m, (z - k[1]) / m]).reverse(), { celda, color: q.tinteFijo ?? tinte(celda, c, q.fuerza ?? 0.6), capa: CAPA.MARCAS }); } continue; }
    const b = p.caja, k = [0, 1, 2].filter((i) => Math.abs(b.e[i][1]) < 0.7).sort((x, z) => b.h[z] - b.h[x]); if (k.length < 2) continue;
    const U = b.e[k[0]], h = b.h[k[0]], g = Math.max(q.anchoMin ?? 0.1, b.h[k[1]] * 2), id = `${p.nombre.replace(/\d+/g, '#')}|${g.toFixed(2)}|${y.toFixed(2)}|${c.map(Math.round)}`;
    if (!filas.has(id)) filas.set(id, { q, c, y, g, autor, ts: [] }); filas.get(id).ts.push({ a: [b.c[0] - U[0] * h, b.c[2] - U[2] * h], b: [b.c[0] + U[0] * h, b.c[2] + U[2] * h], y0: 0, y1: 0, g });
  }
  for (const f of filas.values()) { autor = f.autor; for (const t of unirTramos(f.ts, 0.08, f.q.hueco ?? 0.25)) raya(t.a, t.b, f.g, f.y, f.q, f.c); }
}

// ═════════════════════════ 12. Bardas y rejas ═════════════════════════
/** Eje de una pieza alargada en planta: { a, b, y0, y1, g } (g = grueso). */
function tramo(p) {
  let mx = 0, mz = 0, sxx = 0, szz = 0, sxz = 0; const n = p.L.length / 3; for (let i = 0; i < p.L.length; i += 3) { mx += p.L[i] / n; mz += p.L[i + 2] / n; }
  for (let i = 0; i < p.L.length; i += 3) { const x = p.L[i] - mx, z = p.L[i + 2] - mz; sxx += x * x; szz += z * z; sxz += x * z; }
  const t = Math.atan2(2 * sxz, sxx - szz) / 2, d = [Math.cos(t), Math.sin(t)]; let a = Infinity, b = -Infinity, g0 = Infinity, g1 = -Infinity;
  for (let i = 0; i < p.L.length; i += 3) { const x = p.L[i] - mx, z = p.L[i + 2] - mz, u = x * d[0] + z * d[1], v = -x * d[1] + z * d[0]; a = Math.min(a, u); b = Math.max(b, u); g0 = Math.min(g0, v); g1 = Math.max(g1, v); }
  const c = (g0 + g1) / 2; mx -= d[1] * c; mz += d[0] * c;
  return { a: [mx + d[0] * a, mz + d[1] * a], b: [mx + d[0] * b, mz + d[1] * b], y0: p.mn[1], y1: p.mx[1], g: g1 - g0 };
}
/** Une tramos alineados y contiguos. */
function unirTramos(ts, tol = 0.35, hueco = 0.4) {
  ts = ts.map((t) => ({ ...t }));
  for (let cambio = true; cambio;) {
    cambio = false;
    for (let i = 0; i < ts.length; i++) for (let j = i + 1; j < ts.length; j++) {
      const A = ts[i], B = ts[j], l = Math.hypot(A.b[0] - A.a[0], A.b[1] - A.a[1]), lb = Math.hypot(B.b[0] - B.a[0], B.b[1] - B.a[1]); if (l < 0.05 || lb < 0.05) continue;
      const d = [(A.b[0] - A.a[0]) / l, (A.b[1] - A.a[1]) / l], e = [(B.b[0] - B.a[0]) / lb, (B.b[1] - B.a[1]) / lb]; if (Math.abs(d[0] * e[1] - d[1] * e[0]) > 0.03) continue;
      const u = (p) => (p[0] - A.a[0]) * d[0] + (p[1] - A.a[1]) * d[1], v = (p) => Math.abs(-(p[0] - A.a[0]) * d[1] + (p[1] - A.a[1]) * d[0]);
      if (v(B.a) > tol || v(B.b) > tol) continue; const u0 = Math.min(u(B.a), u(B.b)), u1 = Math.max(u(B.a), u(B.b)); if (u0 > l + hueco || u1 < -hueco) continue;
      const m0 = Math.min(0, u0), m1 = Math.max(l, u1), o = A.a; A.a = [o[0] + d[0] * m0, o[1] + d[1] * m0]; A.b = [o[0] + d[0] * m1, o[1] + d[1] * m1]; A.y0 = Math.min(A.y0, B.y0); A.y1 = Math.max(A.y1, B.y1); A.g = Math.max(A.g, B.g); ts.splice(j, 1); j--; cambio = true;
    }
  }
  return ts;
}
const segMuros = [];
function hacerBardas() {
  const clases = new Map();
  for (const { p, q } of muros) { const t = tramo(p); if (q.y) [t.y0, t.y1] = q.y; if (!q.atravesable) segMuros.push({ ...t }); if (q.invisible) continue; const k = `${q.id ?? q.celda}|${Math.round(t.y0 * 6)}|${Math.round(t.y1 * 6)}`; if (!clases.has(k)) clases.set(k, { q, c: p.c, ts: [] }); clases.get(k).ts.push(t); }
  for (const { q, c, ts } of clases.values()) {
    autor = 'barda ' + (q.id ?? q.celda);
    for (const t of unirTramos(ts, 0.2, q.hueco ?? 0.4)) {
      const l = Math.hypot(t.b[0] - t.a[0], t.b[1] - t.a[1]); if (l < 0.3) continue; const U = [(t.b[0] - t.a[0]) / l, 0, (t.b[1] - t.a[1]) / l], y0 = Math.max(t.y0, q.piso ?? NIVEL - 0.02);
      if (q.hacer === 'reja') { const n = Math.max(1, Math.round(l / (q.metros ?? 3.5))); losetas([t.a[0], y0, t.a[1]], U, [0, 1, 0], [0, 0, l, t.y1 - y0], { m: l / n, mv: t.y1 - y0, sub: q.sub, espV: false }, { celda: q.celda, color: tinte(q.celda, q.color ? hex(q.color) : c, q.fuerza ?? 0.5), capa: CAPA.RECORTE, sombra: 0.95 }); }
      else { const b = preparar({ c: [(t.a[0] + t.b[0]) / 2, (y0 + t.y1) / 2, (t.a[1] + t.b[1]) / 2], e: [U, [0, 1, 0], cru(U, [0, 1, 0])], h: [l / 2, (t.y1 - y0) / 2, Math.max(q.grueso ?? 0.14, t.g / 2)], regla: q, barda: true }); if (l > 0.5) { meter(b); } b.pinta = { ...q, color: q.color ? hex(q.color) : c }; paredes.push(b); }
    }
  }
}
const paredes = [];

// ═════════════════════════ 13. Árboles ═════════════════════════
const azar = (a, b = 0) => { const s = Math.sin(a * 127.1 + b * 311.7) * 43758.5453; return s - Math.floor(s); };
const plantas = []; // { x, z, y0, alto, ancho, celda, color, giro }
function sembrar() {
  const grupos = new Map(), troncos = [], copas = [];
  for (const { p, q } of arboles) {
    if (q.hacer === 'troncos') for (let i = 0; i < p.nt; i += 8) { let mn = [1e9, 1e9, 1e9], mx = [-1e9, -1e9, -1e9]; for (let k = i * 3; k < (i + 8) * 3; k++) { const v = (p.idx ? p.idx[k] : k) * 3; for (let c = 0; c < 3; c++) { mn[c] = Math.min(mn[c], p.L[v + c]); mx[c] = Math.max(mx[c], p.L[v + c]); } } troncos.push({ x: (mn[0] + mx[0]) / 2, z: (mn[2] + mx[2]) / 2, y0: mn[1], y1: mx[1] }); }
    else if (q.hacer === 'copas') for (let i = 0; i + 20 <= p.nt; i += 20) { let mn = [1e9, 1e9, 1e9], mx = [-1e9, -1e9, -1e9]; for (let k = i * 3; k < (i + 20) * 3; k++) { const v = (p.idx ? p.idx[k] : k) * 3; for (let c = 0; c < 3; c++) { mn[c] = Math.min(mn[c], p.L[v + c]); mx[c] = Math.max(mx[c], p.L[v + c]); } } copas.push({ mn, mx, c: p.c }); }
    else { const k = p.padreId; if (!grupos.has(k)) grupos.set(k, []); grupos.get(k).push(p); }
  }
  for (const ps of grupos.values()) {
    const mn = [0, 1, 2].map((c) => Math.min(...ps.map((p) => p.mn[c]))), mx = [0, 1, 2].map((c) => Math.max(...ps.map((p) => p.mx[c]))), t = ps.find((p) => /tronco|rama/i.test(p.nombre)) ?? ps[0], ruta = ps[0].ruta;
    const copa = ps.filter((p) => !/tronco|rama/i.test(p.nombre)), c = (copa[0] ?? ps[0]).c, x = (t.mn[0] + t.mx[0]) / 2, z = (t.mn[2] + t.mx[2]) / 2;
    const tipo = /palm/i.test(ruta) ? 'palmera' : /jacaranda/i.test(ruta) ? 'jacaranda' : /yuca/i.test(ruta) ? 'yuca' : null;
    plantas.push({ x: tipo ? (mn[0] + mx[0]) / 2 : x, z: tipo ? (mn[2] + mx[2]) / 2 : z, alto: mx[1] - NIVEL, ancho: Math.max(mx[0] - mn[0], mx[2] - mn[2]), c, tipo });
  }
  for (const k of copas) plantas.push({ x: (k.mn[0] + k.mx[0]) / 2, z: (k.mn[2] + k.mx[2]) / 2, alto: k.mx[1] - NIVEL, ancho: Math.max(k.mx[0] - k.mn[0], k.mx[2] - k.mn[2]), c: k.c, tipo: null, tronco: troncos.some((t) => Math.hypot(t.x - (k.mn[0] + k.mx[0]) / 2, t.z - (k.mn[2] + k.mx[2]) / 2) < 1.6) });
  const E = CFG.arboles ?? {}, dentro = plantas.filter((t) => enPoli(t.x, t.z, PREDIO) || distPoli(t.x, t.z, PREDIO) < 1);
  plantas.length = 0;
  for (const t of dentro) {
    const r = azar(t.x, t.z), r2 = azar(t.z, t.x), esb = t.alto / Math.max(1, t.ancho);
    if (macizos.some((m) => dentroDe(m, [t.x, m.c[1], t.z], 0.3))) continue; // tronco dentro de un edificio
    let celda = t.tipo;
    if (!celda) celda = t.alto < 3.2 ? 'arbusto' : (E.mezcla ?? [['eucalipto', 0.16], ['jacaranda', 0.2], ['pirul', 0.36], ['colorin', 0.42], ['fresno', 1]]).find(([n, p]) => (n !== 'eucalipto' || t.alto > 8) && r < p + (n === 'eucalipto' && esb > 1.6 ? 0.25 : 0))?.[0] ?? 'fresno';
    if (celda === 'yuca') celda = 'maguey';
    const [fa, fh] = E.factor?.[celda] ?? [1.15, 1.06], alto = t.alto * fh * (0.94 + 0.14 * r2), ancho = Math.min(alto * (E.aspecto?.[celda] ?? 1.05), Math.max(alto * 0.62, t.ancho * fa));
    const k = 0.86 + 0.14 * azar(t.x * 3.1, t.z), tono2 = [k * (0.94 + 0.06 * r), k, k * (0.93 + 0.07 * r2)].map((v) => Math.round(v * 255));
    plantas.push({ x: t.x, z: t.z, alto, ancho, celda, color: tono2, giro: r * Math.PI });
  }
  for (const t of sembrados) if (enPoli(t.x, t.z, PREDIO)) plantas.push({ ...t, giro: azar(t.x, t.z) * 3, color: [250, 250, 245], fijo: true });
  // Donde las copas se enciman basta con la mayor: menos relleno de pantalla.
  const orden = [...plantas].sort((a, b) => b.alto - a.alto), quedan = []; for (const t of orden) if (t.fijo || !quedan.some((g) => Math.hypot(g.x - t.x, g.z - t.z) < (E.minimo ?? 3) && !(t.celda === 'arbusto' && g.celda !== 'arbusto'))) quedan.push(t);
  plantas.length = 0; plantas.push(...quedan);
}
/** Dos tarjetas cruzadas (4 triángulos): la capa RECORTE se ve por las dos caras. Base más oscura. */
function tarjetas(t) {
  for (const g of [0, Math.PI / 2]) {
    const c = Math.cos((t.giro ?? 0) + g) * t.ancho / 2, s = Math.sin((t.giro ?? 0) + g) * t.ancho / 2, y0 = (t.y0 ?? NIVEL) - 0.05, y1 = y0 + t.alto;
    emitirEn(t.x, t.z, [[t.x - c, y0, t.z - s], [t.x + c, y0, t.z + s], [t.x + c, y1, t.z + s], [t.x - c, y1, t.z - s]], [[0, 1], [1, 1], [1, 0], [0, 0]], { celda: t.celda, color: t.color, capa: CAPA.RECORTE, w: t.w ?? W.VAIVEN, sombra: g ? 0.98 : 0.88, ao: (p) => (p[1] < y0 + 0.1 ? 0.72 : 1) });
  }
}
/** Matas de zacate donde la podadora no llega: al pie de árboles y de bardas, siempre sobre pasto. */
function hacerMatas() {
  const M = CFG.matas; if (!M) return; autor = 'matas'; const base = CFG.base?.celda ?? 'pasto', cand = [], puestas = [];
  const pasto = (x, z) => { if (!enPoli(x, z, PREDIO)) return false; for (const q of pinturas) if (x > q.caja[0] && x < q.caja[2] && z > q.caja[1] && z < q.caja[3] && enPoli(x, z, q.p)) return !q.hueco && q.celda === 'pasto'; return base === 'pasto'; };
  for (const t of plantas) if (t.alto > 3.2) { const a = azar(t.z, t.x * 1.7) * 6.283; cand.push([t.x + Math.cos(a) * 0.42, t.z + Math.sin(a) * 0.42]); }
  for (const t of segMuros) { const l = Math.hypot(t.b[0] - t.a[0], t.b[1] - t.a[1]), u = [(t.b[0] - t.a[0]) / l, (t.b[1] - t.a[1]) / l]; for (let d = 2 + 5 * azar(t.a[0], t.a[1]); d < l - 0.6; d += 4 + 6 * azar(d, t.a[0])) for (const lado of [0.42, -0.42]) cand.push([t.a[0] + u[0] * d - u[1] * lado, t.a[1] + u[1] * d + u[0] * lado]); }
  for (const [x, z] of cand.sort((a, b) => azar(a[0], a[1]) - azar(b[0], b[1]))) {
    if (puestas.length >= M.maximo) break; const r = azar(x * 2.3, z), ancho = 1.1 + 0.8 * r, m = ancho * 0.42;
    if (puestas.some((p) => Math.hypot(p.x - x, p.z - z) < 4) || ![[0, 0], [m, 0], [-m, 0], [0, m], [0, -m]].every(([a, b]) => pasto(x + a, z + b))) continue;
    const k = 0.85 + 0.15 * azar(z, x); puestas.push({ x, z, alto: 0.5 + 0.35 * azar(x, z * 1.3), ancho, giro: r * 3, celda: 'pasto_alto', color: hex(M.color).map((v) => Math.round(v * k)) });
  }
  for (const t of puestas) tarjetas(t); console.log(`matas de zacate: ${puestas.length} de ${cand.length} sitios`);
}
/** Cuadro vertical con una celda completa: bandera, carteles, mamparas. */
function hacerFichas() {
  for (const { p, q } of fichas) {
    autor = p.grupo; const t = tramo(p), l = Math.hypot(t.b[0] - t.a[0], t.b[1] - t.a[1]), U = [(t.b[0] - t.a[0]) / l, 0, (t.b[1] - t.a[1]) / l], y0 = q.y?.[0] ?? t.y0, y1 = q.y?.[1] ?? t.y1, n = q.tramos ?? 1, V = cru(U, [0, 1, 0]);
    for (let i = 0; i < n; i++) { const P = (k, y) => { const o = sum([t.a[0], y, t.a[1]], esc(U, l * k / n)); return sum(o, esc(V, (q.onda ?? 0) * Math.sin(k * 2.4))); }; emitir([P(i, y0), P(i + 1, y0), P(i + 1, y1), P(i, y1)], [[i / n, 1], [(i + 1) / n, 1], [(i + 1) / n, 0], [i / n, 0]], { celda: q.celda, color: [255, 255, 255], capa: q.capa ?? CAPA.RECORTE, w: q.w ?? 0, sombra: i & 1 ? 0.88 : 1 }); }
  }
}
const distPoli = (x, z, P) => { let m = Infinity; for (let i = 0; i < P.length; i++) { const a = P[i], b = P[(i + 1) % P.length], dx = b[0] - a[0], dz = b[1] - a[1], t = Math.max(0, Math.min(1, ((x - a[0]) * dx + (z - a[1]) * dz) / (dx * dx + dz * dz || 1))); m = Math.min(m, Math.hypot(x - a[0] - dx * t, z - a[1] - dz * t)); } return m; };
const emitirEn = (_x, _z, pts, uv, o) => emitir(pts, uv, o);

// ═════════════════════════ 14. Faroles ═════════════════════════
const listaFaroles = [];
function prepararFaroles() {
  const postes = lamparas.filter(({ q }) => q.poste).map(({ p }) => p), usados = new Set();
  for (const { p, q } of lamparas) {
    if (q.poste) continue; const x = (p.mn[0] + p.mx[0]) / 2, y = (p.mn[1] + p.mx[1]) / 2, z = (p.mn[2] + p.mx[2]) / 2;
    let po = null, d = 3.2; for (const k of postes) { const e = Math.hypot((k.mn[0] + k.mx[0]) / 2 - x, (k.mn[2] + k.mx[2]) / 2 - z); if (e < d) { d = e; po = k; } }
    const f = { x, y, z, px: po ? (po.mn[0] + po.mx[0]) / 2 : x, pz: po ? (po.mn[2] + po.mx[2]) / 2 : z, c: po ? po.c : hex('#464c4e'), globo: !!q.globo, sinPoste: !!q.sinPoste, tam: q.tam ?? 0.42 };
    if (listaFaroles.some((g) => Math.hypot(g.x - x, g.z - z) < 1.2)) continue; if (po) usados.add(po); listaFaroles.push(f); faroles.push([x, z, y]);
  }
}
/** Globo de luz: icosaedro de 12 vértices compartidos (pesa menos que una caja). */
function pintarGlobo(c, r, col) {
  const [X, Z] = alMundo2(c[0], c[2]), malla = zonaDe(X, Z).malla, nv0 = malla.nv, u = uvCelda('liso'), a = 1 / Math.sqrt(5), n = [[0, 1, 0]];
  for (const [y, f] of [[a, 0], [-a, 0.5]]) for (let i = 0; i < 5; i++) n.push([2 * a * Math.cos((i + f) * 0.4 * Math.PI), y, 2 * a * Math.sin((i + f) * 0.4 * Math.PI)]); n.push([0, -1, 0]);
  const V = n.map((d) => { const f = 0.8 + 0.2 * luzCara(girar(d)); return malla._vert(alMundo(sum(c, esc(d, r))), W.ENCENDIDO, (u.u0 + u.u1) / 2, (u.v0 + u.v1) / 2, ...col.map((v) => Math.min(255, Math.round(v * f))), 255); });
  for (let i = 0; i < 5; i++) for (const t of [[0, 1 + i, 1 + (i + 1) % 5], [1 + i, 1 + (i + 1) % 5, 6 + i], [1 + (i + 1) % 5, 6 + (i + 1) % 5, 6 + i], [11, 6 + i, 6 + (i + 1) % 5]]) {
    const [p, q, s] = t.map((k) => n[k]), fuera = pun(cru(res(q, p), res(s, p)), p) > 0; malla.capas[CAPA.SOLIDO].push(V[t[0]], V[t[fuera ? 1 : 2]], V[t[fuera ? 2 : 1]]);
  }
  anota(malla, nv0, 20);
}
const cajaPlana = (c, h, yaw = 0) => preparar({ c, e: [[Math.cos(yaw), 0, -Math.sin(yaw)], [0, 1, 0], [Math.sin(yaw), 0, Math.cos(yaw)]], h });
function hacerFaroles() {
  autor = 'faroles';
  for (const f of listaFaroles) {
    const yaw = Math.atan2(f.x - f.px, f.z - f.pz), brazo = Math.hypot(f.x - f.px, f.z - f.pz);
    if (!f.sinPoste) {
      pintarCaja(cajaPlana([f.px, NIVEL + f.y / 2 - 0.1, f.pz], [0.09, f.y / 2, 0.09]), { celda: 'liso', color: f.c, caras: ['lado'], sinTapa: true });
      pintarCaja(cajaPlana([f.px, NIVEL + 0.22, f.pz], [0.2, 0.22, 0.2]), { celda: 'liso', color: hex('#8a8a82'), caras: ['lado', 'arriba'], canto: 0.01, areaMin: 0 });
      if (brazo > 0.35) pintarCaja(cajaPlana([(f.x + f.px) / 2, f.y + 0.1, (f.z + f.pz) / 2], [0.05, 0.05, brazo / 2], yaw), { celda: 'liso', color: f.c, canto: 0.01, areaMin: 0, caras: ['lado', 'arriba'] });
    }
    const t = f.tam; if (f.globo) pintarGlobo([f.x, f.y, f.z], t * 0.66, [255, 246, 214]); else pintarBarra(cajaPlana([f.x, f.y, f.z], [t * 0.45, 0.1, t], yaw), { tinteFijo: [255, 246, 214], w: W.ENCENDIDO, plana: false, puntas: true });
    // Resplandor: dos cuadros cruzados de una cara (el juego suma esta capa sin descartar reversos) y un cono tenue hasta el piso.
    const r = 1.35, L = { celda: 'halo', capa: CAPA.LUZ, w: W.ENCENDIDO, sombra: 1, luz: 1 };
    for (const g of [0, Math.PI / 2]) { const c = Math.cos(yaw + g) * r, s = Math.sin(yaw + g) * r; emitir([[f.x - c, f.y - r, f.z - s], [f.x + c, f.y - r, f.z + s], [f.x + c, f.y + r, f.z + s], [f.x - c, f.y + r, f.z - s]], [[0, 1], [1, 1], [1, 0], [0, 0]], { ...L, color: [255, 236, 190] }); }
    const lados = 6, rb = Math.min(3, f.y * 0.36), C = (i, q, y) => [f.x + Math.sin(i / lados * 2 * Math.PI) * q, y, f.z + Math.cos(i / lados * 2 * Math.PI) * q];
    for (let i = 0; i < lados; i++) emitir([C(i, rb, NIVEL + 0.1), C(i + 1, rb, NIVEL + 0.1), C(i + 1, 0.2, f.y - 0.1), C(i, 0.2, f.y - 0.1)], [[0.5, 0.5], [0.5, 0.5], [0.5, 0.5], [0.5, 0.5]], { ...L, color: [255, 226, 170], ao: (p) => (p[1] < NIVEL + 0.2 ? 0 : 0.15) });
  }
}

// ═════════════════════════ 15. Cuerpos y curvas ═════════════════════════
/** Tinte de una vidriera: conserva el matiz del vidrio original pero deja vivos los marcos claros. */
const vidrioClaro = (c) => { const M = Math.max(...c, 1); return c.map((v) => Math.round(255 * (0.74 + 0.2 * v / M))); };
/** Pata central de mesas y asientos: en el modelo son tubos finos que no se dibujan. k = centro, e = ejes, h = medias medidas. */
function pintarPie(c, e, h, y1, q, col) {
  if (y1 < NIVEL + 0.1) return; const v = e.findIndex((a) => Math.abs(a[1]) > 0.999); if (v < 0) return;
  pintarCaja(preparar({ c: [c[0], (NIVEL - 0.02 + y1) / 2, c[2]], e, h: h.map((x, i) => (i === v ? (y1 - NIVEL + 0.02) / 2 : x * q.pie)) }), { celda: 'liso', color: q.colorPie ? hex(q.colorPie) : col.map((x) => x * 0.72), sinTapa: true });
}
function hacerCuerpos() {
  for (const b of paredes) { autor = 'barda ' + (b.regla.id ?? b.regla.celda); pintarCaja(b, b.pinta); }
  // Primero las paredes con fachada (se quedan con sus ventanas) y luego lo demás.
  for (const b of [...cuerpos].sort((x, y) => (y.regla.fachada ? 1 : 0) - (x.regla.fachada ? 1 : 0) || y.h[0] * y.h[1] * y.h[2] - x.h[0] * x.h[1] * x.h[2])) {
    if (b.oculto || b.usada) continue; const q = b.regla, p = b.p; autor = p.grupo + (DETALLE ? ' · ' + p.nombre.replace(/\d+/g, '#') : '');
    if (!enPoli(b.c[0], b.c[2], PREDIO) && distPoli(b.c[0], b.c[2], PREDIO) > 1.5) continue;
    const col = q.color ? hex(q.color) : p.c, d = [...b.h].sort((x, y) => y - x).map((v) => v * 2);
    if (b.vidrio) pintarCaja(b, { celda: 'uam_cancel', tinteFijo: vidrioClaro(col), metros: 4.4, w: W.VENTANA, soloGrandes: true, sinBanda: true, altoEntero: true, fuerza: 0.15, caras: ['lado'], espV: false, ...q, color: col });
    else { const v = tono(col); pintarCaja(b, { celda: d[1] < 0.75 ? 'liso' : v.s > 0.3 ? 'pintura' : v.v > 0.835 ? 'muro_blanco' : 'concreto', metros: 5, ...q, color: col }); if (q.pie) pintarPie(b.c, b.e, b.h, b.y0, q, col); }
  }
}
/** Pieza redonda o de planta regular (mesas, macetas, columnas): prisma limpio de q.prisma lados. q.tapa/q.borde: relleno hundido con su anillo. */
function pintarPrisma(p, q, col) {
  const v = []; for (let i = 0; i < p.L.length; i += 3) v.push([p.L[i], p.L[i + 2]]); let h = positivo(envolvente(v));
  const cx = (p.mn[0] + p.mx[0]) / 2, cz = (p.mn[2] + p.mx[2]) / 2, rs = h.map(([x, z]) => Math.hypot(x - cx, z - cz)), R = Math.max(...rs), redonda = h.length > 9 && Math.min(...rs) > R * 0.86;
  if (redonda) h = positivo(Array.from({ length: q.prisma }, (_, i) => { const a = (i + 0.5) / q.prisma * 2 * Math.PI; return [cx + R * Math.cos(a), cz + R * Math.sin(a)]; })); else for (let t = 0.02; h.length > q.prisma; t *= 1.4) h = simplificar(h, t);
  const y1 = p.mx[1], y0 = p.mn[1] < NIVEL + 0.45 && !q.pie ? NIVEL - 0.02 : p.mn[1], n = h.length, [X, Z] = alMundo2(cx, cz), malla = zonaDe(X, Z).malla, nv0 = malla.nv, u = uvCelda('liso'), c = tinte('liso', col, 1);
  const vert = ([x, z], y, N) => { const f = luzCara(girar(N)) * (y < 0.5 ? 0.82 : 1), P = [x, y, z]; return malla._vert(alMundo(P), 0, (u.u0 + u.u1) / 2, (u.v0 + u.v1) / 2, ...c.map((k) => Math.min(255, Math.round(k * f))), Math.round(luzEn(P) * 255)); };
  const fuera = h.map(([x, z]) => uni([x - cx, 0, z - cz])), o = malla.capas[CAPA.SOLIDO], dir = pun(cru(res([h[1][0], 0, h[1][1]], [h[0][0], 0, h[0][1]]), [0, 1, 0]), fuera[0]) > 0; let t = 0;
  for (let i = 0; i < n; i++) { const j = (i + 1) % n, a = vert(h[i], y0, fuera[i]), b = vert(h[j], y0, fuera[j]), d = vert(h[j], y1, fuera[j]), e = vert(h[i], y1, fuera[i]); if (dir) o.push(a, b, d, a, d, e); else o.push(a, d, b, a, e, d); t += 2; }
  let tapa = h; const g = q.borde ?? 0;
  if (g) { const k = 1 - g / R; tapa = h.map(([x, z]) => [cx + (x - cx) * k, cz + (z - cz) * k]); for (let i = 0; i < n; i++) { const j = (i + 1) % n, a = vert(h[i], y1, [0, 1, 0]), b = vert(h[j], y1, [0, 1, 0]), d = vert(tapa[j], y1, [0, 1, 0]), e = vert(tapa[i], y1, [0, 1, 0]); if (dir) o.push(a, b, d, a, d, e); else o.push(a, d, b, a, e, d); t += 2; } }
  anota(malla, nv0, t); if (q.sinTapa) return;
  const cel = q.tapa ?? 'liso', m = q.metrosTapa ?? 4, yt = y1 - (g ? 0.04 : 0); emitir(tapa.map(([x, z]) => [x, yt, z]).reverse(), tapa.map(([x, z]) => [0.5 + (x - cx) / m, 0.5 + (z - cz) / m]).reverse(), { celda: cel, color: tinte(cel, q.colorTapa ? hex(q.colorTapa) : col, q.fuerzaTapa ?? 0.6) });
}
// Trazos de cada letra en una rejilla de 4 de ancho y hasta 6 de alto: pares «xy», trazos separados por |.
const LETRAS = { A: '00 04 26 44 40|02 42', B: '00 06 36 45 44 33 03|33 42 41 30 00', C: '45 36 16 05 01 10 30 41', D: '00 06 26 44 42 20 00', E: '40 00 06 46|03 33', F: '00 06 46|03 33', G: '45 36 16 05 01 10 30 41 43 23', H: '00 06|40 46|03 43', I: '20 26', J: '46 41 30 10 01', K: '00 06|46 03 40', L: '06 00 40', M: '00 06 23 46 40', N: '00 06 40 46', O: '01 05 16 36 45 41 30 10 01', P: '00 06 36 45 44 33 03', Q: '01 05 16 36 45 41 30 10 01|22 40', R: '00 06 36 45 44 33 03|23 40', S: '45 36 16 05 04 13 33 42 41 30 10 01', T: '06 46|20 26', U: '06 01 10 30 41 46', V: '06 20 46', W: '06 10 23 30 46', X: '00 46|06 40', Y: '06 23 46|20 23', Z: '06 46 00 40',
  0: '01 05 16 36 45 41 30 10 01', 1: '05 26 20', 2: '05 16 36 45 44 00 40', 3: '06 46 24 34 43 41 30 10 01', 4: '30 36 02 42', 5: '46 06 04 34 43 41 30 10 01', 6: '45 36 16 05 01 10 30 41 42 33 03', 7: '06 46 10', 8: '13 04 05 16 36 45 44 33 13 02 01 10 30 41 42 33', 9: '01 10 30 41 45 36 16 05 04 13 43', e: '02 42 43 34 14 03 01 10 40', j: '36 31 20 00', o: '01 03 14 34 43 41 30 10 01', t: '16 11 20 30|04 34' };
/** Rótulo: letras de trazos planos (q.texto) sobre la cara de afuera de la pieza, legibles desde la calle. */
function pintarLetras(p, q) {
  const t = tramo(p), an = Math.hypot(t.b[0] - t.a[0], t.b[1] - t.a[1]), c = [(t.a[0] + t.b[0]) / 2, (t.y0 + t.y1) / 2, (t.a[1] + t.b[1]) / 2], col = tinte('liso', q.color ? hex(q.color) : p.c, 1); let n = uni([t.a[1] - t.b[1], 0, t.b[0] - t.a[0]]); if (pun(n, res(c, centroDe(p.grupo))) < 0) n = esc(n, -1);
  const R = cru(esc(n, -1), [0, 1, 0]), O = sum(c, esc(n, t.g / 2 + 0.03)), tz = [...q.texto].flatMap((l, i) => LETRAS[l].split('|').map((s) => s.split(' ').map((k) => [+k[0] + i * 5.4, +k[1]]))), v = tz.flat(), W = Math.max(...v.map((k) => k[0])), x0 = Math.min(...v.map((k) => k[0])), H = Math.max(...v.map((k) => k[1])), g = (q.grueso ?? 1.1) / 2, m = 1 - 2 * (q.margen ?? 0), s = Math.min(an * m / (W - x0 + 2 * g), (t.y1 - t.y0) * m / (H + 2 * g)), P = (x, y) => sum(O, sum(esc(R, (x - (W + x0) / 2) * s), [0, (y - H / 2) * s, 0]));
  for (const z of tz) for (let k = 0; k + 1 < z.length; k++) { const [a, b] = [z[k], z[k + 1]], l = Math.hypot(b[0] - a[0], b[1] - a[1]), d = [(b[0] - a[0]) / l * g, (b[1] - a[1]) / l * g], e = 0.8; emitir([P(a[0] - d[0] * e + d[1], a[1] - d[1] * e - d[0]), P(b[0] + d[0] * e + d[1], b[1] + d[1] * e - d[0]), P(b[0] + d[0] * e - d[1], b[1] + d[1] * e + d[0]), P(a[0] - d[0] * e - d[1], a[1] - d[1] * e + d[0])], [[0, 0], [1, 0], [1, 1], [0, 1]], { celda: 'liso', color: col }); }
}
function hacerCurvas() {
  for (const p of curvas) {
    const q = p.regla, x = (p.mn[0] + p.mx[0]) / 2, z = (p.mn[2] + p.mx[2]) / 2; autor = p.grupo + (DETALLE ? ' · ' + p.nombre.replace(/\d+/g, '#') : ''); if (!enPoli(x, z, PREDIO)) continue;
    const t = trisDe(p), d = Math.hypot(p.mx[0] - p.mn[0], p.mx[1] - p.mn[1], p.mx[2] - p.mn[2]), meta = q.tris ?? Math.max(12, Math.min(140, Math.round(d * 14)));
    if (oculto([p.mn, p.mx, [p.mn[0], p.mx[1], p.mx[2]], [p.mx[0], p.mn[1], p.mn[2]]], null)) continue;
    if (q.texto) pintarLetras(p, q); else if (q.prisma) pintarPrisma(p, q, q.color ? hex(q.color) : p.c); else pintarTris(t.length > meta ? decimar(t, meta) : t, { celda: 'liso', metros: 4, suave: p.nt > 24, ...q, centro: q.soloFuera && centroDe(p.grupo), color: q.color ? hex(q.color) : p.c });
    if (q.pie) pintarPie([x, 0, z], [[1, 0, 0], [0, 1, 0], [0, 0, 1]], [(p.mx[0] - p.mn[0]) / 2, 1, (p.mx[2] - p.mn[2]) / 2], p.mn[1], q, q.color ? hex(q.color) : p.c);
  }
}

// ═════════════════════════ 16. Armado ═════════════════════════
prepararFaroles();
hacerBardas();
sembrar();
asignarPuertas();
hacerCuerpos();
hacerCurvas();
hacerSuelo();
hacerMarcas();
autor = 'árboles'; for (const t of plantas) tarjetas(t);
hacerMatas();
hacerFichas();
hacerFaroles();
hacerManto();

// ═════════════════════════ 17. Datos para el juego ═════════════════════════
const r2 = (v) => Math.round(v * 100) / 100, r1 = (v) => Math.round(v * 10) / 10;
const aM = (x, z) => alMundo2(x, z).map(r2);
const plano = (ps) => ps.flatMap(([x, z]) => aM(x, z).map(r1));
const croquis = JSON.parse(fs.readFileSync(path.join(FUENTE, CFG.croquisJson ?? 'campus_editado.json'), 'utf8'));
// Colisiones: huella de todo lo que estorba a una persona de pie.
const estorba = (y0, y1) => y1 > NIVEL + 0.5 && y0 < NIVEL + 1.7;
let colis = [];
for (const b of cuerpos) { const q = b.regla; if (q.pisable || q.atravesable || b.oculto || !estorba(b.y0, b.y1)) continue; const h = envolvente(esquinas(b).map((e) => [e[0], e[2]])); if (Math.abs(area(h)) < 0.02) continue; colis.push({ p: positivo(h), h: b.y1, a: Math.abs(area(h)) }); }
for (const p of curvas) {
  const q = p.regla; if (q.atravesable || q.pisable || !estorba(p.mn[1], p.mx[1])) continue; const v = []; for (let i = 0; i < p.L.length; i += 3) if (p.L[i + 1] < NIVEL + 1.9) v.push([p.L[i], p.L[i + 2]]); if (v.length < 3) continue;
  let h = envolvente(v); if (h.length < 3) continue; for (let t = 0.05; h.length > 12; t *= 1.5) h = simplificar(h, t); if (Math.abs(area(h)) < 0.02) continue; colis.push({ p: positivo(h), h: p.mx[1], a: Math.abs(area(h)) });
}
colis = colis.filter((c) => enPoli(...cen(c.p), PREDIO)).sort((a, b) => b.a - a.a);
function cen(p) { const s = [0, 0]; for (const q of p) { s[0] += q[0] / p.length; s[1] += q[1] / p.length; } return s; }
{ const q = []; for (const c of colis) { if (c.a < 0.07 && c.h < NIVEL + 1.6) continue; if (q.some((g) => g.h >= c.h - 1.2 && c.p.every(([x, z]) => enPoli(x, z, g.p) || distPoli(x, z, g.p) < 0.12))) continue; q.push(c); } colis = q; }
const murosJ = unirTramos(segMuros.map((t) => ({ ...t })), 0.45, 0.7).filter((t) => Math.hypot(t.b[0] - t.a[0], t.b[1] - t.a[1]) > 0.4);

// Mapa de alturas transitables: superficies de cada celda y relleno desde el punto de aparición.
const PERI = agrandar(PREDIO, 0.4), periM = PERI.map(([x, z]) => alMundo2(x, z)), [gx0, gz0, gx1, gz1] = cajaDe(periM).map((v, i) => (i < 2 ? Math.floor(v) - 1 : Math.ceil(v) + 1)), PASO_H = CFG.pasoAlturas ?? 0.5, GW = (gx1 - gx0) / PASO_H, GH = (gz1 - gz0) / PASO_H;
function agrandar(P, d) { return P.map((b, i) => { const a = P[(i + P.length - 1) % P.length], c = P[(i + 1) % P.length], n1 = uni([b[1] - a[1], 0, a[0] - b[0]]), n2 = uni([c[1] - b[1], 0, b[0] - c[0]]), k = d / Math.max(0.35, 1 + n1[0] * n2[0] + n1[2] * n2[2]); return [b[0] + (n1[0] + n2[0]) * k, b[1] + (n1[2] + n2[2]) * k]; }); }
const tapas = []; // cara de arriba de cada pieza
for (const b of [...cuerpos, ...paredes]) {
  if (b.oculto || b.y0 > 9) continue; const cara = carasDe(b).find((c) => c.tipo === 'arriba'); if (!cara) continue; const q = b.caja2;
  tapas.push({ b, cara, pisable: !!b.regla.pisable, k: cajaDe([[q[0], q[1]], [q[2], q[1]], [q[2], q[3]], [q[0], q[3]]].map(([x, z]) => alMundo2(x, z))) });
}
/** Altura de la cara en ese punto (marco local) o null si queda fuera. */
function alturaTapa({ cara: c }, x, z) { const y = c.O[1] - (c.n[0] * (x - c.O[0]) + c.n[2] * (z - c.O[2])) / c.n[1], d = res([x, y, z], c.O); return Math.abs(pun(d, c.U)) > c.hu || Math.abs(pun(d, c.V)) > c.hv ? null : y; }
const pilas = new Map(); // celda -> [[y0, y1, pisable]]
for (const t of tapas) for (let i = Math.max(0, Math.floor((t.k[0] - gx0) / PASO_H)); i <= Math.min(GW - 1, (t.k[2] - gx0) / PASO_H); i++) for (let j = Math.max(0, Math.floor((t.k[1] - gz0) / PASO_H)); j <= Math.min(GH - 1, (t.k[3] - gz0) / PASO_H); j++) {
  const y = alturaTapa(t, ...aLocal2(gx0 + (i + 0.5) * PASO_H, gz0 + (j + 0.5) * PASO_H)); if (y === null) continue; const c = j * GW + i; if (!pilas.has(c)) pilas.set(c, []); pilas.get(c).push([Math.min(y - 0.05, y - t.cara.prof / t.cara.n[1]), y, t.pisable]);
}
const ap = CFG.aparicion, apL = ap.croquis ? deCroquis(...ap.croquis) : ap.local, apM = alMundo2(...apL), apV = ap.mira && alMundo2(...deCroquis(...ap.mira)), apYaw = apV ? Math.round(Math.atan2(apV[0] - apM[0], apV[1] - apM[1]) * 180 / Math.PI) : ap.yaw; // 0 = sur, 90 = este
const alturas = new Uint8Array(GW * GH), Y0 = -3.98, KY = 0.1, aByte = (y) => Math.max(0, Math.min(255, Math.round((y - Y0) / KY)));
const alcanzadas = new Map();
{
  const sup = (c) => { const s = pilas.get(c) ?? [], r = [NIVEL, ...s.filter((q) => q[2] && q[1] > NIVEL + 0.04).map((q) => q[1])]; return [...new Set(r.map((y) => Math.round(y * 1000) / 1000))].filter((y) => !s.some((q) => q[0] < y + 1.75 && q[1] > y + 0.3)).sort((a, b) => a - b); };
  const ini = Math.floor((apM[1] - gz0) / PASO_H) * GW + Math.floor((apM[0] - gx0) / PASO_H), cola = [[ini, sup(ini)[0] ?? NIVEL]], ya = new Set([ini + '|' + cola[0][1]]);
  while (cola.length) {
    const [c, y] = cola.pop(); if (!alcanzadas.has(c) || alcanzadas.get(c) > y) alcanzadas.set(c, y); const i = c % GW, j = (c / GW) | 0;
    for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const u = i + a, v = j + b; if (u < 0 || v < 0 || u >= GW || v >= GH) continue; const n = v * GW + u; for (const h of sup(n)) if (Math.abs(h - y) <= 0.45 && !ya.has(n + '|' + h)) { ya.add(n + '|' + h); cola.push([n, h]); } }
  }
  // Manchas de menos de 1.5 m² (una guarnición suelta) no valen: solo agrandarían la rejilla.
  const alta = (c) => (alcanzadas.get(c) ?? NIVEL) > NIVEL + 0.05, vista = new Set();
  for (const c0 of [...alcanzadas.keys()]) { if (vista.has(c0) || !alta(c0)) continue; const m = [c0]; vista.add(c0); for (let k = 0; k < m.length; k++) for (const d of [1, -1, GW, -GW]) { const e = m[k] + d; if (!vista.has(e) && alta(e)) { vista.add(e); m.push(e); } } if (m.length * PASO_H * PASO_H < 1.5) for (const c of m) alcanzadas.set(c, NIVEL); }
  for (let c = 0; c < alturas.length; c++) alturas[c] = aByte(alcanzadas.get(c) ?? NIVEL);
}
// Escalones y tarimas a los que no se llega (quedan bajo una losa o no tienen escalera) estorban como cualquier sólido.
for (const t of tapas) {
  const b = t.b; if (!t.pisable || b.y1 < NIVEL + 0.5 || b.y0 > NIVEL + 1.7) continue; let dentro = 0, llega = false;
  for (let i = Math.max(0, Math.floor((t.k[0] - gx0) / PASO_H)); i <= Math.min(GW - 1, (t.k[2] - gx0) / PASO_H); i++) for (let j = Math.max(0, Math.floor((t.k[1] - gz0) / PASO_H)); j <= Math.min(GH - 1, (t.k[3] - gz0) / PASO_H); j++) { const y = alturaTapa(t, ...aLocal2(gx0 + (i + 0.5) * PASO_H, gz0 + (j + 0.5) * PASO_H)), v = alcanzadas.get(j * GW + i) ?? -9; if (y !== null) dentro++; if (Math.abs(v - (y ?? b.y1)) < (y === null ? 0.45 : 0.3)) llega ||= y !== null || !dentro; }
  if (llega) continue; const h = envolvente(esquinas(b).map((e) => [e[0], e[2]])), a = Math.abs(area(h)); if (a > 0.07 && !colis.some((c) => c.p.length && h.every(([x, z]) => enPoli(x, z, c.p) || distPoli(x, z, c.p) < 0.12))) colis.push({ p: positivo(h), h: b.y1, a });
}
// Cantiles: el juego sube o baja al jugador sin límite de escalón, así que las orillas con caída de más de medio metro llevan muro invisible.
const cantiles = [], choca2 = (x, z, r) => colis.some((c) => (c.k ??= cajaDe(c.p)) && x > c.k[0] - r && x < c.k[2] + r && z > c.k[1] - r && z < c.k[3] + r && (enPoli(x, z, c.p) || distPoli(x, z, c.p) < r)) || murosJ.some((t) => distPoli(x, z, [t.a, t.b]) < r);
const celdaH = (x, z) => { const [X, Z] = alMundo2(x, z); return Math.floor((Z - gz0) / PASO_H) * GW + Math.floor((X - gx0) / PASO_H); };
for (const t of tapas) {
  if (!t.pisable) continue; const c = t.cara;
  for (const [E, D, he, hd] of [[c.U, c.V, c.hu, c.hv], [c.U, esc(c.V, -1), c.hu, c.hv], [c.V, c.U, c.hv, c.hu], [c.V, esc(c.U, -1), c.hv, c.hu]]) {
    const n = Math.max(1, Math.ceil(he * 2 / 0.25)), en = (s, o) => sum(sum(c.O, esc(E, s)), esc(D, hd + o)); let ini = null;
    for (let i = 0; i <= n; i++) {
      let cae = false; if (i < n) {
        const s = -he + (i + 0.5) * he * 2 / n, d = en(s, -Math.min(0.2, hd)), f = en(s, 0.12), y = d[1], va = [f, en(s, 0.4)].map((q) => alcanzadas.get(celdaH(q[0], q[2])) ?? -9);
        if (y > NIVEL + 0.5 && Math.abs((alcanzadas.get(celdaH(d[0], d[2])) ?? -9) - y) < 0.45) { let piso = NIVEL; const [X, Z] = alMundo2(f[0], f[2]); for (const q of tapas) if (q.pisable && q !== t && X > q.k[0] && X < q.k[2] && Z > q.k[1] && Z < q.k[3]) { const h = alturaTapa(q, f[0], f[2]); if (h !== null && h < y + 0.46 && va.some((v) => Math.abs(v - h) < 0.45)) piso = Math.max(piso, h); } cae = y - piso > 0.5 && !choca2(f[0], f[2], 0.1); }
      }
      if (cae && ini === null) ini = i; if (!cae && ini !== null) { const a = en(-he + ini * he * 2 / n, 0), b = en(-he + i * he * 2 / n, 0); cantiles.push({ a: [a[0], a[2]], b: [b[0], b[2]], y0: NIVEL, y1: Math.max(a[1], b[1]), g: 0 }); ini = null; }
    }
  }
}
const cantilesJ = unirTramos(cantiles, 0.2, 0.35).filter((t) => Math.hypot(t.b[0] - t.a[0], t.b[1] - t.a[1]) > 0.2);
// Al archivo solo va el rectángulo donde el piso cambia: fuera de la rejilla el juego usa el nivel general.
const REC = [GW, GH, 0, 0]; for (let c = 0; c < alturas.length; c++) if (alturas[c] !== aByte(NIVEL)) { const i = c % GW, j = (c / GW) | 0; REC[0] = Math.min(REC[0], i); REC[1] = Math.min(REC[1], j); REC[2] = Math.max(REC[2], i + 1); REC[3] = Math.max(REC[3], j + 1); }
if (REC[2] <= REC[0]) REC.splice(0, 4, 0, 0, 1, 1);
const RW = REC[2] - REC[0], RH = REC[3] - REC[1], alturasR = new Uint8Array(RW * RH); for (let j = 0; j < RH; j++) alturasR.set(alturas.subarray((REC[1] + j) * GW + REC[0], (REC[1] + j) * GW + REC[2]), j * RW);
const nodoRuta = new Map();
for (const n of rutas.nodos) nodoRuta.set(n.id, [(n.lon - CFG.lon0) * M_LON, -(n.lat - CFG.lat0) * M_LAT]);
const lugares = [];
for (const b of croquis.buildings ?? []) { const q = cajaDe(b.rects.flatMap((r) => [[r[0], r[1]], [r[2], r[3]]])), S = CFG.croquis.s, [x, z] = deCroquis((q[0] + q[2]) / 2 + (b.offsetX ?? 0) / S, (q[1] + q[3]) / 2 + (b.offsetZ ?? 0) / S), [X, Z] = aM(x, z); lugares.push({ n: CFG.nombres?.[b.id] ?? `Edificio ${b.id}`, x: X, z: Z, r: r1(Math.hypot(q[2] - q[0], q[3] - q[1]) * S * K / 2) }); }
for (const b of croquis.plazas ?? []) { const q = b.rect, [x, z] = deCroquis((q[0] + q[2]) / 2, (q[1] + q[3]) / 2), [X, Z] = aM(x, z); lugares.push({ n: b.name, x: X, z: Z, r: r1(Math.hypot(q[2] - q[0], q[3] - q[1]) * CFG.croquis.s * K / 2) }); }
for (const l of CFG.lugares ?? []) { const pz = l.pieza && piezas.find((p) => new RegExp(l.pieza, 'i').test(p.nombre)); const [x, z] = pz ? [(pz.mn[0] + pz.mx[0]) / 2, (pz.mn[2] + pz.mx[2]) / 2] : l.croquis ? deCroquis(...l.croquis) : [l.modelo[0] * K, l.modelo[1] * K], [X, Z] = aM(x, z); lugares.push({ n: l.n, x: X, z: Z, r: l.r }); }
const accesos = (CFG.accesos ?? []).map((a) => { const [x, z] = a.croquis ? deCroquis(...a.croquis) : [a.modelo[0] * K, a.modelo[1] * K], [X, Z] = aM(x, z); return { n: a.n, x: X, z: Z, ...(a.tipo ? { tipo: a.tipo } : {}) }; });
// Cajones: la raya de cabecera da el ancho; el coche mira hacia el tope.
const cajones = [];
{
  const topes = piezas.filter((p) => CFG.cajones && new RegExp(CFG.cajones.tope).test(p.nombre) && p.caja), cab = piezas.filter((p) => CFG.cajones && new RegExp(CFG.cajones.cabecera).test(p.nombre) && p.caja);
  for (const t of topes) {
    const c = cab.map((q) => [Math.hypot(q.caja.c[0] - t.caja.c[0], q.caja.c[2] - t.caja.c[2]), q]).sort((a, b) => a[0] - b[0])[0]; if (!c || c[0] > 4) continue;
    const d = uni([c[1].caja.c[0] - t.caja.c[0], 0, c[1].caja.c[2] - t.caja.c[2]]), L = CFG.cajones.largo * K, x = c[1].caja.c[0] - d[0] * L / 2, z = c[1].caja.c[2] - d[2] * L / 2, w = girar(d), [X, Z] = aM(x, z); // d apunta del tope a la cabecera (el frente del coche)
    cajones.push({ x: X, z: Z, yaw: Math.round(Math.atan2(w[0], w[2]) * 180 / Math.PI), k: azar(t.caja.c[0], t.caja.c[2]) });
  }
}
const elegidos = [...cajones].sort((a, b) => a.k - b.k).slice(0, CFG.cajones?.maximo ?? 72).map(({ x, z, yaw }) => ({ x, z, yaw }));
const extra = {
  nombre: CFG.nombre, id: ID, lat0: CFG.lat0, lon0: CFG.lon0, giro: r2(YAW), nivel: NIVEL, perimetro: PERI.flatMap(([x, z]) => aM(x, z)),
  colisiones: colis.map((c) => ({ h: r2(c.h), p: plano(c.p) })), muros: [...murosJ, ...cantilesJ].map((t) => [...aM(...t.a), ...aM(...t.b), r2(t.y1)]), arboles: plantas.filter((t) => !['arbusto', 'maguey', 'seto'].includes(t.celda)).map((t) => alMundo2(t.x, t.z).map(r1)),
  faroles: listaFaroles.map((f) => [...aM(f.x, f.z), r2(f.y)]), lugares, accesos, cajones: elegidos, aparicion: { x: r2(apM[0]), z: r2(apM[1]), yaw: apYaw },
  alturas: { x0: gx0 + REC[0] * PASO_H, z0: gz0 + REC[1] * PASO_H, paso: PASO_H, ancho: RW, alto: RH, v: 0, y0: Y0, k: KY },
};

// ═════════════════════════ 18. Archivo: el de p3d.mjs + la rejilla de alturas al final ═════════════════════════
const SALIDA = path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D', `${ID}.p3d`), TMP = SALIDA + '.tmp';
fs.mkdirSync(path.dirname(SALIDA), { recursive: true });
const listaZonas = [...zonas.values()].filter((z) => z.malla.triangulos > 0).sort((a, b) => a.z - b.z || a.x - b.x);
escribirMundo(TMP, listaZonas, extra);
{
  const { json, bin } = leerP3d(TMP); json.alturas.v = bin.length; let t = JSON.stringify(json); while ((Buffer.byteLength(t) + 8) % 4) t += ' ';
  const j = Buffer.from(t), n = Buffer.alloc(4); n.writeUInt32LE(j.length); const relleno = Buffer.alloc((4 - alturasR.length % 4) % 4);
  fs.writeFileSync(TMP, Buffer.concat([Buffer.from('P3D1', 'latin1'), n, j, bin, Buffer.from(alturasR), relleno])); compactar(TMP); ponerPuertas(TMP); fs.renameSync(TMP, SALIDA);
}

// ═════════════════════════ 19. Comprobaciones ═════════════════════════
{
  const { json, bin } = leerP3d(SALIDA), T = json.zonas.map((z) => z.ni / 3), total = T.reduce((a, b) => a + b, 0), V = json.zonas.reduce((a, z) => a + z.nv, 0), tam = fs.statSync(SALIDA).size;
  const capas = [0, 1, 2, 3, 4].map((c) => json.zonas.reduce((s, z) => s + z.capas[c][1] / 3, 0));
  console.log(`${path.basename(SALIDA)}: ${(tam / 1e6).toFixed(3)} MB (${tam} bytes), ${total} triángulos, ${V} vértices, ${json.zonas.length} zonas, máx por zona ${Math.max(...T)}, cabecera ${Buffer.byteLength(JSON.stringify(json))} bytes, alturas ${RW}x${RH}`);
  if (DETALLE) console.log('sombras de sol:', sombrasSol.length, 'área', Math.round(sombrasSol.reduce((s, p) => s + area(p), 0)));
  console.log(`puertas ${puertasPuestas.length}`); console.log('capas SUELO/MARCAS/SOLIDO/RECORTE/LUZ:', capas.join(' / '));
  console.log(`colisiones ${json.colisiones.length}, muros ${json.muros.length}, árboles ${json.arboles.length}, faroles ${json.faroles.length}, lugares ${json.lugares.length}, accesos ${json.accesos.length}, cajones ${json.cajones.length} de ${cajones.length}`);
  const fallos = []; if (total > 130000) fallos.push('más de 130000 triángulos'); if (Math.max(...T) > 9000) fallos.push('una zona pasa de 9000'); if (tam > 2.2e6) fallos.push('pesa más de 2.2 MB');
  for (const z of json.zonas) if (z.min[0] < z.x - 300 || z.max[0] > z.x + 300) fallos.push('zona desbordada');
  // Recorrido a pie: rejilla de 0.5 m y cuerpo de 0.45 m de radio.
  const P = 0.5, W2 = Math.ceil((gx1 - gx0) / P), H2 = Math.ceil((gz1 - gz0) / P), lleno = new Uint8Array(W2 * H2), R = 0.45;
  const poli = (p) => { const r = []; for (let i = 0; i < p.length; i += 2) r.push([p[i], p[i + 1]]); return r; };
  const tapa = (x0, z0, x1, z1, f) => { for (let i = Math.max(0, Math.floor((x0 - R - gx0) / P)); i <= Math.min(W2 - 1, (x1 + R - gx0) / P); i++) for (let j = Math.max(0, Math.floor((z0 - R - gz0) / P)); j <= Math.min(H2 - 1, (z1 + R - gz0) / P); j++) if (!lleno[j * W2 + i] && f(gx0 + (i + 0.5) * P, gz0 + (j + 0.5) * P)) lleno[j * W2 + i] = 1; };
  for (const c of json.colisiones) { const p = poli(c.p), k = cajaDe(p); tapa(...k, (x, z) => enPoli(x, z, p) || distPoli(x, z, p) < R); }
  const dSeg = (x, z, [a, b, c, d]) => { const dx = c - a, dz = d - b, t = Math.max(0, Math.min(1, ((x - a) * dx + (z - b) * dz) / (dx * dx + dz * dz || 1))); return Math.hypot(x - a - dx * t, z - b - dz * t); };
  for (const m of json.muros) tapa(Math.min(m[0], m[2]), Math.min(m[1], m[3]), Math.max(m[0], m[2]), Math.max(m[1], m[3]), (x, z) => dSeg(x, z, m) < R + 0.05);
  for (const [x, z] of json.arboles) tapa(x, z, x, z, (a, b) => Math.hypot(a - x, b - z) < R + 0.15);
  for (const [x, z] of json.faroles) tapa(x, z, x, z, (a, b) => Math.hypot(a - x, b - z) < R + 0.1);
  const al = json.alturas, alt = (x, z) => { const i = Math.floor((x - al.x0) / al.paso), j = Math.floor((z - al.z0) / al.paso); return i < 0 || j < 0 || i >= al.ancho || j >= al.alto ? NIVEL : bin[al.v + j * al.ancho + i] * al.k + al.y0; }, peri = poli(json.perimetro);
  const celda = (x, z) => Math.floor((z - gz0) / P) * W2 + Math.floor((x - gx0) / P), ini = celda(json.aparicion.x, json.aparicion.z), pasa = new Uint8Array(W2 * H2);
  if (lleno[ini]) fallos.push('la aparición cae dentro de algo'); const cola = [ini], brincos = []; pasa[ini] = 1; let n = 0;
  while (cola.length) { const c = cola.pop(); n++; const i = c % W2, j = (c / W2) | 0, y = alt(gx0 + (i + 0.5) * P, gz0 + (j + 0.5) * P); for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const u = i + a, v = j + b, k = v * W2 + u; if (u < 0 || v < 0 || u >= W2 || v >= H2 || pasa[k] || lleno[k]) continue; const x = gx0 + (u + 0.5) * P, z = gz0 + (v + 0.5) * P; if (!enPoli(x, z, peri)) continue; if (Math.abs(alt(x, z) - y) > 0.56) { brincos.push([x, z, Math.abs(alt(x, z) - y)]); continue; } pasa[k] = 1; cola.push(k); } }
  const llega = (x, z, r) => { let m = Infinity; for (let i = -Math.ceil(r / P); i <= r / P; i++) for (let j = -Math.ceil(r / P); j <= r / P; j++) { const u = x + i * P, v = z + j * P, d = Math.hypot(i, j) * P; if (d < m && d <= r && u > gx0 && v > gz0 && u < gx1 && v < gz1 && pasa[celda(u, v)]) m = d; } return m; };
  const informe = []; for (const a of json.accesos) informe.push([a.n, llega(a.x, a.z, 6)]); for (const d of rutas.destinos) if (d.nivel === undefined || !d.edificio) { const p = nodoRuta.get(d.nodo); if (p) informe.push([d.nombre, llega(p[0], p[1], 6)]); }
  const mal = informe.filter((q) => !(q[1] <= 6)); console.log(`a pie desde la aparición: ${(n * P * P).toFixed(0)} m² transitables; ${informe.length - mal.length} de ${informe.length} accesos y destinos alcanzados`); for (const m of mal) console.log('  NO se alcanza:', m[0]);
  for (const a of json.accesos) if (!(llega(a.x, a.z, 6) <= 6)) fallos.push('acceso sin paso: ' + a.n);
  const pisosAltos = [...alturas].filter((v) => v > 44).length * PASO_H * PASO_H; console.log(`pisos por encima del nivel: ${pisosAltos} m²; cantiles con muro: ${cantilesJ.length}; escalones de más de 0.55 m sin muro: ${brincos.length}`);
  for (const [x, z, h] of brincos.slice(0, DETALLE ? 200 : 12)) { const [lx, lz] = aLocal2(x, z); console.log('  brinco de', h.toFixed(2), 'en croquis', aCroquis(lx, lz).map(Math.round).join(',')); }
  if (brincos.length) fallos.push('hay orillas altas sin muro');
  console.log(fallos.length ? 'FALLOS: ' + [...new Set(fallos)].join('; ') : 'límites y accesos: bien');
  globalThis.INFORME = { pasa, W2, H2, P, gx0, gz0, lleno, json, bin, piezas, pinturas, cuerpos, curvas, zonas, aCroquis, alMundo }; // para revisiones sueltas
}
if (DETALLE) {
  const lista = [...cuenta].sort((a, b) => b[1][0] - a[1][0]), grupos = new Map(); for (const [k, v] of lista) { const g = k.split(' · ')[0], c = grupos.get(g) ?? [0, 0]; c[0] += v[0]; c[1] += v[1]; grupos.set(g, c); }
  const f = ([k, v]) => `${(v[0] / 1000).toFixed(1).padStart(7)} KB ${String(v[1]).padStart(6)} t  ${k}`;
  console.log('\nKB y triángulos por grupo:'); for (const g of [...grupos].sort((a, b) => b[1][0] - a[1][0]).slice(0, 80)) console.log(f(g));
  console.log('\nKB y triángulos por pieza:'); for (const g of lista.slice(0, 260)) console.log(f(g));
  console.log('\nlo más pesado que se omitió:'); for (const [k, v] of [...omitidas].sort((a, b) => b[1] - a[1]).slice(0, 60)) console.log(String(v).padStart(7), k);
}
