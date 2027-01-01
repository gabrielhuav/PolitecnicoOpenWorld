// Núcleo del importador de campus: lee Salones SIN escribir en sus repositorios, coloca el GLB en metros del mundo (x este, y arriba,
// z sur) y da las herramientas comunes: pistas por nombre, piezas sueltas, medidas, árbol de rayos y la luz de las 14:30.
// Aquí no hay reglas por campus: lo propio de cada uno (de dónde se lee) vive en campus.json.
import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

export const AQUI = path.dirname(fileURLToPath(import.meta.url));
export const SALIDA = path.join(AQUI, '..', 'salida', 'campus');
export const NIVEL = 0.12;                       // altura del piso del juego
const leerJson = (f) => JSON.parse(fs.readFileSync(f, 'utf8'));
export const CAMPUS = leerJson(path.join(AQUI, 'campus.json'));
export const PISTAS = leerJson(path.join(AQUI, 'pistas.json'));

// ── Fuente: solo `ls-remote`, `rev-parse` y `cat-file`; nunca fetch, checkout ni escritura ──────────────────────────────────────
const REPOS = path.resolve(AQUI, '../../../../../../../..');     // carpeta que contiene los tres repositorios
export function carpetaRepo(r) {
  const c = CAMPUS.repos[r]; if (!c) throw new Error(`Repositorio desconocido en campus.json: ${r}`);
  const base = process.env[`SALONES_${r.toUpperCase()}`]; if (base) return base;
  for (let d = AQUI; d !== path.dirname(d); d = path.dirname(d)) if (fs.existsSync(path.join(d, c.carpeta, '.git'))) return path.join(d, c.carpeta);
  throw new Error(`No encuentro el repositorio ${c.carpeta} (se puede indicar con SALONES_${r.toUpperCase()}); busqué desde ${REPOS}`);
}
const git = (dir, ...a) => execFileSync('git', ['--no-optional-locks', '-C', dir, ...a], { maxBuffer: 1 << 29, stdio: ['ignore', 'pipe', 'pipe'] });
/** Commit exacto que se importa. Una respuesta vacía o un commit que no está en el clon es un ERROR, nunca «sin cambios». */
export function resolverCommit(ficha, { ref = ficha.ref, commit = null, local = false } = {}) {
  const dir = carpetaRepo(ficha.repo);
  if (!commit) {
    if (local) commit = git(dir, 'rev-parse', `refs/remotes/origin/${ref}`).toString().trim();
    else { commit = git(dir, 'ls-remote', 'origin', `refs/heads/${ref}`).toString().trim().split(/\s+/)[0]; if (!/^[0-9a-f]{40}$/.test(commit)) throw new Error(`${ficha.repo}: el remoto no tiene la rama ${ref}`); }
  }
  try { commit = git(dir, 'rev-parse', '--verify', `${commit}^{commit}`).toString().trim(); } catch { throw new Error(`El commit ${commit} de ${ficha.repo}/${ref} no está en el clon local. Actualiza tú ese clon; el importador no hace fetch.`); }
  return { dir, ref, commit };
}
/** Lee un archivo de un commit y lo deja en la caché privada con el nombre de su blob. Devuelve { ruta, blob }. */
export function sacar(f, archivo) {
  let blob; try { blob = git(f.dir, 'rev-parse', '--verify', `${f.commit}:${archivo}`).toString().trim(); } catch { throw new Error(`Falta ${archivo} en el commit ${f.commit}`); }
  const ruta = path.join(SALIDA, 'fuente', blob), ok = () => { const b = fs.readFileSync(ruta); return crypto.createHash('sha1').update(`blob ${b.length}\0`).update(b).digest('hex') === blob; };
  if (!fs.existsSync(ruta) || !ok()) { fs.mkdirSync(path.dirname(ruta), { recursive: true }); fs.writeFileSync(ruta + '.' + process.pid, git(f.dir, 'cat-file', 'blob', blob)); fs.renameSync(ruta + '.' + process.pid, ruta); if (!ok()) throw new Error(`${archivo}: la copia no coincide con su blob`); }
  return { ruta, blob };
}
/** Encuadre del plano: el de la georreferencia; si no lo trae, el que declara el propio visor de Salones. Sin ninguno, se detiene. */
export function encuadreDe(ficha, f, geo) {
  let E = geo.calibracion?.encuadre, de = 'georreferencia';
  if (!E) {
    if (!ficha.encuadreEn) throw new Error('La georreferencia no trae encuadre y campus.json no dice en qué archivo de Salones está (encuadreEn)');
    const t = fs.readFileSync(sacar(f, ficha.encuadreEn).ruta, 'utf8'), v = new Set([...t.matchAll(/xMin\s*:\s*(-?[\d.]+)\s*,\s*xMax\s*:\s*(-?[\d.]+)\s*,\s*zMin\s*:\s*(-?[\d.]+)\s*,\s*zMax\s*:\s*(-?[\d.]+)\s*,\s*pxPorMetro/g)].map((m) => m.slice(1, 5).map(Number).join()));
    if (v.size !== 1) throw new Error(`${ficha.encuadreEn}: esperaba un solo encuadre del plano y hay ${v.size}`);
    const [xMin, xMax, zMin, zMax] = [...v][0].split(',').map(Number); E = { xMin, xMax, zMin, zMax }; de = ficha.encuadreEn;
  }
  if (geo.ancho && Math.abs((E.xMax - E.xMin) / (E.zMax - E.zMin) / (geo.ancho / geo.alto) - 1) > 0.01) throw new Error('El encuadre no tiene la proporción del plano: Salones cambió uno de los dos');
  return { E, de };
}

// ── Lector GLB ──────────────────────────────────────────────────────────────────────────────────────────────────────────────────
export function abrirGlb(ruta) {
  const b = fs.readFileSync(ruta); if (b.toString('latin1', 0, 4) !== 'glTF' || b.readUInt32LE(4) !== 2) throw new Error('No es un GLB 2.0');
  const jl = b.readUInt32LE(12), j = JSON.parse(b.toString('utf8', 20, 20 + jl)), bin = b.subarray(28 + jl), memo = new Map();
  if (j.extensionsRequired?.length) throw new Error(`Extensiones obligatorias sin soporte: ${j.extensionsRequired}`);
  const NC = { SCALAR: 1, VEC2: 2, VEC3: 3, VEC4: 4 }, T = { 5120: Int8Array, 5121: Uint8Array, 5122: Int16Array, 5123: Uint16Array, 5125: Uint32Array, 5126: Float32Array };
  const leer = (i) => {
    if (memo.has(i)) return memo.get(i);
    const a = j.accessors[i], v = j.bufferViews[a.bufferView], n = NC[a.type], K = T[a.componentType], t = K.BYTES_PER_ELEMENT; if (!v || !n || a.sparse) throw new Error(`Accesor ${i} sin soporte`);
    const ini = bin.byteOffset + (v.byteOffset ?? 0) + (a.byteOffset ?? 0), paso = v.byteStride ?? t * n; let o;
    if (paso === t * n) o = new K(bin.buffer.slice(ini, ini + a.count * n * t));
    else { o = new K(a.count * n); for (let k = 0; k < a.count; k++) o.set(new K(bin.buffer.slice(ini + k * paso, ini + k * paso + n * t)), k * n); }
    if (a.normalized) { const m = { 5120: 127, 5121: 255, 5122: 32767, 5123: 65535 }[a.componentType]; o = Float32Array.from(o, (x) => Math.max(-1, x / m)); }
    memo.set(i, o); return o;
  };
  const imagen = (i) => { const m = j.images[i], v = j.bufferViews[m.bufferView]; if (!v) throw new Error(`Imagen ${i} fuera del GLB`); return { mime: m.mimeType, bytes: Buffer.from(bin.subarray(v.byteOffset ?? 0, (v.byteOffset ?? 0) + v.byteLength)) }; };
  return { j, leer, imagen };
}
const mul = (a, b) => { const o = new Array(16); for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) o[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3]; return o; };
const local = (n) => {
  if (n.matrix) return n.matrix; const t = n.translation ?? [0, 0, 0], [x, y, z, w] = n.rotation ?? [0, 0, 0, 1], s = n.scale ?? [1, 1, 1];
  return [(1 - 2 * (y * y + z * z)) * s[0], 2 * (x * y + z * w) * s[0], 2 * (x * z - y * w) * s[0], 0, 2 * (x * y - z * w) * s[1], (1 - 2 * (x * x + z * z)) * s[1], 2 * (y * z + x * w) * s[1], 0, 2 * (x * z + y * w) * s[2], 2 * (y * z - x * w) * s[2], (1 - 2 * (x * x + y * y)) * s[2], 0, t[0], t[1], t[2], 1];
};
/** Marco afín modelo (x, z) -> mundo, con las tres esquinas del plano. `lat0/lon0` es el origen del paquete. */
export function marco(geo, E) {
  const A = geo.superiorIzquierda, B = geo.superiorDerecha, C = geo.inferiorIzquierda; if (!A || !B || !C) throw new Error('Georreferencia sin las tres esquinas');
  const [la0, lo0] = geo.calibracion?.origen ?? [(B[0] + C[0]) / 2, (B[1] + C[1]) / 2], ML = 111320, MO = ML * Math.cos(la0 * Math.PI / 180);
  const f = (x, z) => { const u = (x - E.xMin) / (E.xMax - E.xMin), v = (z - E.zMin) / (E.zMax - E.zMin); return [(A[1] + u * (B[1] - A[1]) + v * (C[1] - A[1]) - lo0) * MO, -(A[0] + u * (B[0] - A[0]) + v * (C[0] - A[0]) - la0) * ML]; };
  const o = f(0, 0), x = f(1, 0), z = f(0, 1), ax = [x[0] - o[0], x[1] - o[1]], az = [z[0] - o[0], z[1] - o[1]], kx = Math.hypot(...ax), kz = Math.hypot(...az);
  if (!(kx > 0.8 && kx < 1.25 && kz > 0.8 && kz < 1.25)) throw new Error(`Escala imposible en la georreferencia: ${kx.toFixed(3)} x ${kz.toFixed(3)}`);
  if (geo.metrosPorUnidad && Math.abs(Math.sqrt(kx * kz) / geo.metrosPorUnidad - 1) > 0.02) throw new Error(`La escala del encuadre (${Math.sqrt(kx * kz).toFixed(3)}) no es la que declara la georreferencia (${geo.metrosPorUnidad})`);
  return { f, lat0: la0, lon0: lo0, o, ax, az, ky: Math.sqrt(kx * kz), kx, kz, giro: Math.atan2(ax[1], ax[0]) * 180 / Math.PI, aMundo: (la, lo) => [(lo - lo0) * MO, -(la - la0) * ML] };
}
/** Todas las primitivas de triángulos en metros del mundo, con color LINEAL por vértice (factor x COLOR_0, sin la imagen). */
export function piezasDe(g, M) {
  const { j, leer } = g, sale = []; let otras = 0;
  const visita = (i, m, ruta, grupos) => {
    const n = j.nodes[i], W = mul(m, local(n)), r = [...ruta, n.name ?? ''], gr = n.extras ? [...grupos, { nombre: n.name ?? '', extras: n.extras, i }] : [...grupos, { nombre: n.name ?? '', i }];
    if (n.mesh != null) for (const p of j.meshes[n.mesh].primitives) {
      if ((p.mode ?? 4) !== 4) { otras++; continue; }
      const Q = leer(p.attributes.POSITION), nv = Q.length / 3, I = p.indices != null ? leer(p.indices) : Uint32Array.from({ length: nv }, (_, k) => k), mt = j.materials?.[p.material] ?? {}, pb = mt.pbrMetallicRoughness ?? {}, bc = pb.baseColorFactor ?? [1, 1, 1, 1];
      const P = new Float64Array(nv * 3), C = new Float32Array(nv * 3), c0 = p.attributes.COLOR_0 != null ? leer(p.attributes.COLOR_0) : null, nc = c0 ? c0.length / nv : 0;
      for (let k = 0; k < nv; k++) {
        const x = Q[k * 3], y = Q[k * 3 + 1], z = Q[k * 3 + 2], X = W[0] * x + W[4] * y + W[8] * z + W[12], Y = W[1] * x + W[5] * y + W[9] * z + W[13], Z = W[2] * x + W[6] * y + W[10] * z + W[14];
        P[k * 3] = M.o[0] + M.ax[0] * X + M.az[0] * Z; P[k * 3 + 1] = Y * M.ky; P[k * 3 + 2] = M.o[1] + M.ax[1] * X + M.az[1] * Z;
        for (let q = 0; q < 3; q++) C[k * 3 + q] = bc[q] * (c0 ? c0[k * nc + q] : 1);
      }
      const det = W[0] * (W[5] * W[10] - W[6] * W[9]) - W[4] * (W[1] * W[10] - W[2] * W[9]) + W[8] * (W[1] * W[6] - W[2] * W[5]), bt = pb.baseColorTexture, tt = bt?.extensions?.KHR_texture_transform, coord = `TEXCOORD_${tt?.texCoord ?? bt?.texCoord ?? 0}`;
      let uv = null; if (bt) { if (p.attributes[coord] == null) throw new Error(`${r.join('/')}: material con imagen y sin ${coord}`); uv = Float32Array.from(leer(p.attributes[coord])); if (tt) { const [ox, oy] = tt.offset ?? [0, 0], [sx, sy] = tt.scale ?? [1, 1], a = tt.rotation ?? 0, c = Math.cos(a), s = Math.sin(a); for (let k = 0; k < uv.length; k += 2) { const u = uv[k] * sx, v = uv[k + 1] * sy; uv[k] = c * u + s * v + ox; uv[k + 1] = -s * u + c * v + oy; } } }
      const em = mt.emissiveFactor, espejo = det < 0;
      sale.push({ ruta: r, grupos: gr, nombre: n.name ?? '', mat: mt.name ?? '', emite: em ? Math.max(...em) * (mt.extensions?.KHR_materials_emissive_strength?.emissiveStrength ?? 1) : 0, img: bt ? j.textures[bt.index].source : null, doble: !!mt.doubleSided, alfa: mt.alphaMode === 'BLEND' ? bc[3] : 1, recorte: mt.alphaMode === 'MASK' || mt.alphaMode === 'BLEND', P, C, I, uv, espejo });
    }
    for (const h of n.children ?? []) visita(h, W, r, gr);
  };
  for (const r of j.scenes[j.scene ?? 0].nodes) visita(r, [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1], [], []);
  return { piezas: sale, otras };
}
export const esEdificio = (g) => /^Edificio_/.test(g.nombre) && !!g.extras?.id;
/** Edificio al que pertenece una pieza (grupo `Edificio_*` con id), o null. */
export const edificioDe = (p) => p.grupos.find(esEdificio) ?? null;

// ── Pistas: palabras COMPLETAS del nombre, y siempre confirmadas con forma o tamaño por quien las usa ───────────────────────────
export const palabras = (s) => new Set(s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/([a-z])([A-Z])/g, '$1 $2').toLowerCase().split(/[^a-z]+/).filter(Boolean));
const JUEGOS = Object.fromEntries(Object.entries(PISTAS.palabras).map(([k, l]) => [k, new Set(l)]));
/** Pistas de una pieza: { marca, gente, auto, planta, farol, vidrio, malla... } según las palabras de su ruta y su material. */
export function pistasDe(p) {
  const propias = palabras(p.ruta.slice(1).join(' ') + ' ' + p.mat), s = {};
  for (const [k, w] of Object.entries(JUEGOS)) for (const x of propias) if (w.has(x)) { s[k] = true; break; }
  return { s, propias };
}

// ── Geometría ───────────────────────────────────────────────────────────────────────────────────────────────────────────────────
export const enPoli = (x, z, p) => { let v = false; for (let i = 0, j = p.length - 1; i < p.length; j = i++) if ((p[i][1] > z) !== (p[j][1] > z) && x < (p[j][0] - p[i][0]) * (z - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) v = !v; return v; };
export const aSegmento = (x, z, a, b, c, d) => { const dx = c - a, dz = d - b, t = Math.max(0, Math.min(1, ((x - a) * dx + (z - b) * dz) / (dx * dx + dz * dz || 1))); return Math.hypot(x - a - dx * t, z - b - dz * t); };
export const aBorde = (x, z, p) => { let m = Infinity; for (let i = 0, j = p.length - 1; i < p.length; j = i++) m = Math.min(m, aSegmento(x, z, p[j][0], p[j][1], p[i][0], p[i][1])); return m; };
export const areaPoli = (p) => { let s = 0; for (let i = 0, j = p.length - 1; i < p.length; j = i++) s += p[j][0] * p[i][1] - p[i][0] * p[j][1]; return s / 2; };
/** Normal unitaria y área del triángulo que empieza en o. */
export const normal = (T, o) => { const a = T[o + 3] - T[o], b = T[o + 4] - T[o + 1], c = T[o + 5] - T[o + 2], d = T[o + 6] - T[o], e = T[o + 7] - T[o + 1], f = T[o + 8] - T[o + 2], x = b * f - c * e, y = c * d - a * f, z = a * e - b * d, l = Math.hypot(x, y, z); return [x / (l || 1), y / (l || 1), z / (l || 1), l / 2]; };
export function simplificar(p, tol) {                // Douglas-Peucker sobre un anillo
  if (p.length < 5) return p; let a = 0, b = 0, m = -1; for (let i = 0; i < p.length; i++) { const d = Math.hypot(p[i][0] - p[0][0], p[i][1] - p[0][1]); if (d > m) { m = d; b = i; } }
  const dp = (l) => { if (l.length < 3) return l; let k = 0, m = tol; const f = l[0], g = l.at(-1); for (let i = 1; i < l.length - 1; i++) { const d = aSegmento(l[i][0], l[i][1], f[0], f[1], g[0], g[1]); if (d > m) { m = d; k = i; } } return k ? [...dp(l.slice(0, k + 1)).slice(0, -1), ...dp(l.slice(k))] : [f, g]; };
  return [...dp(p.slice(a, b + 1)).slice(0, -1), ...dp([...p.slice(b), p[0]]).slice(0, -1)];
}
/** Medidas por componentes principales en 3D: { d: largos de mayor a menor, e: ejes, m: centro }. */
export function pca(P) {
  const n = P.length / 3, m = [0, 0, 0], A = [[0, 0, 0], [0, 0, 0], [0, 0, 0]], V = [[1, 0, 0], [0, 1, 0], [0, 0, 1]]; for (let i = 0; i < P.length; i++) m[i % 3] += P[i] / n;
  for (let i = 0; i < n; i++) { const d = [P[i * 3] - m[0], P[i * 3 + 1] - m[1], P[i * 3 + 2] - m[2]]; for (let a = 0; a < 3; a++) for (let b = 0; b < 3; b++) A[a][b] += d[a] * d[b]; }
  for (let it = 0; it < 24; it++) {
    let p = 0, q = 1; if (Math.abs(A[0][2]) > Math.abs(A[p][q])) q = 2; if (Math.abs(A[1][2]) > Math.abs(A[p][q])) { p = 1; q = 2; } if (Math.abs(A[p][q]) < 1e-12) break;
    const t = Math.atan2(2 * A[p][q], A[p][p] - A[q][q]) / 2, c = Math.cos(t), s = Math.sin(t);
    for (let k = 0; k < 3; k++) { const a = A[k][p], b = A[k][q]; A[k][p] = c * a + s * b; A[k][q] = -s * a + c * b; }
    for (let k = 0; k < 3; k++) { const a = A[p][k], b = A[q][k]; A[p][k] = c * a + s * b; A[q][k] = -s * a + c * b; }
    for (let k = 0; k < 3; k++) { const a = V[k][p], b = V[k][q]; V[k][p] = c * a + s * b; V[k][q] = -s * a + c * b; }
  }
  const r = [0, 1, 2].map((j) => { const e = [V[0][j], V[1][j], V[2][j]]; let a = 1e9, b = -1e9; for (let i = 0; i < n; i++) { const d = P[i * 3] * e[0] + P[i * 3 + 1] * e[1] + P[i * 3 + 2] * e[2]; if (d < a) a = d; if (d > b) b = d; } return { e, l: b - a }; }).sort((a, b) => b.l - a.l);
  return { d: r.map((q) => q.l), e: r.map((q) => q.e), m };
}
/** Componentes conexas de una pieza (vértices soldados a 1 mm): listas de triángulos, y si cada una es un sólido cerrado. */
export function sueltas(p) {
  const nv = p.P.length / 3, id = new Int32Array(nv), h = new Map(), padre = []; let n = 0;
  for (let k = 0; k < nv; k++) {
    const x = p.P[k * 3], y = p.P[k * 3 + 1], z = p.P[k * 3 + 2], q = Math.round(x * 500) * 73856093 ^ Math.round(y * 500) * 19349663 ^ Math.round(z * 500) * 83492791; let l = h.get(q); if (!l) h.set(q, l = []);
    let e = -1; for (const o of l) if (Math.abs(p.P[o * 3] - x) < 1e-3 && Math.abs(p.P[o * 3 + 1] - y) < 1e-3 && Math.abs(p.P[o * 3 + 2] - z) < 1e-3) { e = id[o]; break; } if (e < 0) { e = n++; padre.push(e); l.push(k); } id[k] = e;
  }
  const raiz = (i) => { while (padre[i] !== i) i = padre[i] = padre[padre[i]]; return i; };
  for (let k = 0; k + 2 < p.I.length; k += 3) { const a = raiz(id[p.I[k]]); padre[raiz(id[p.I[k + 1]])] = a; padre[raiz(id[p.I[k + 2]])] = a; }
  const g = new Map(); for (let k = 0; k + 2 < p.I.length; k += 3) { const r = raiz(id[p.I[k]]); let l = g.get(r); if (!l) g.set(r, l = { ts: [], ar: null }); l.ts.push(k); }
  if (p.doble) for (const l of g.values()) { const m = new Map(); for (const t of l.ts) for (let q = 0; q < 3; q++) { const a = id[p.I[t + q]], b = id[p.I[t + (q + 1) % 3]]; m.set(a * 1e7 + b, (m.get(a * 1e7 + b) ?? 0) + 1); } l.cerrada = true; for (const [k, v] of m) { const a = Math.floor(k / 1e7), b = k - a * 1e7; if (m.get(b * 1e7 + a) !== v) { l.cerrada = false; break; } } }
  return [...g.values()];
}
/** Árbol de cajas para rayos. T = Float64Array de 9 números por triángulo. */
export class Bvh {
  constructor(T) { this.T = T; const n = T.length / 9; this.ix = new Uint32Array(n); this.c = new Float32Array(n * 3); for (let i = 0; i < n; i++) { this.ix[i] = i; for (let k = 0; k < 3; k++) this.c[i * 3 + k] = (T[i * 9 + k] + T[i * 9 + 3 + k] + T[i * 9 + 6 + k]) / 3; } this.nod = []; if (n) this.hacer(0, n); this.pila = new Int32Array(256); }
  hacer(a, b) {
    const T = this.T, m = [1e18, 1e18, 1e18, -1e18, -1e18, -1e18], q = [1e18, 1e18, 1e18, -1e18, -1e18, -1e18];
    for (let i = a; i < b; i++) { const t = this.ix[i] * 9; for (let v = 0; v < 3; v++) for (let k = 0; k < 3; k++) { const x = T[t + v * 3 + k]; if (x < m[k]) m[k] = x; if (x > m[3 + k]) m[3 + k] = x; } for (let k = 0; k < 3; k++) { const x = this.c[this.ix[i] * 3 + k]; if (x < q[k]) q[k] = x; if (x > q[3 + k]) q[3 + k] = x; } }
    const id = this.nod.length; this.nod.push({ m, a, b, l: -1, r: -1 }); if (b - a <= 6) return id;
    let e = 0; for (let k = 1; k < 3; k++) if (q[3 + k] - q[k] > q[3 + e] - q[e]) e = k; if (q[3 + e] - q[e] < 1e-6) return id;
    const mid = (q[e] + q[3 + e]) / 2; let i = a, j = b - 1; while (i <= j) { if (this.c[this.ix[i] * 3 + e] < mid) i++; else { const t = this.ix[i]; this.ix[i] = this.ix[j]; this.ix[j] = t; j--; } } if (i === a || i === b) i = (a + b) >> 1;
    const N = this.nod[id]; N.l = this.hacer(a, i); N.r = this.hacer(i, b); return id;
  }
  /** Primer choque antes de [lejos]: { cara: 1 de frente, -1 por la espalda, 0 nada; t: triángulo; s: distancia }. [basta] = cualquier choque sirve. */
  rayo(o, d, lejos, menos = -1, basta = false) {
    let best = lejos, cara = 0, tri = -1, sp = 0; if (!this.nod.length) return { cara, t: tri, s: best };
    const pila = this.pila, T = this.T, ix = 1 / (Math.abs(d[0]) < 1e-12 ? 1e-12 : d[0]), iy = 1 / (Math.abs(d[1]) < 1e-12 ? 1e-12 : d[1]), iz = 1 / (Math.abs(d[2]) < 1e-12 ? 1e-12 : d[2]); pila[sp++] = 0;
    while (sp) {
      const N = this.nod[pila[--sp]], m = N.m; let a = (m[0] - o[0]) * ix, b = (m[3] - o[0]) * ix; if (a > b) { const c = a; a = b; b = c; } let t0 = a > 0 ? a : 0, t1 = b < best ? b : best; if (t0 > t1) continue;
      a = (m[1] - o[1]) * iy; b = (m[4] - o[1]) * iy; if (a > b) { const c = a; a = b; b = c; } if (a > t0) t0 = a; if (b < t1) t1 = b; if (t0 > t1) continue; a = (m[2] - o[2]) * iz; b = (m[5] - o[2]) * iz; if (a > b) { const c = a; a = b; b = c; } if (a > t0) t0 = a; if (b < t1) t1 = b; if (t0 > t1) continue;
      if (N.l >= 0) { pila[sp++] = N.l; pila[sp++] = N.r; continue; }
      for (let i = N.a; i < N.b; i++) {
        const q = this.ix[i]; if (q === menos) continue; const t = q * 9, e1x = T[t + 3] - T[t], e1y = T[t + 4] - T[t + 1], e1z = T[t + 5] - T[t + 2], e2x = T[t + 6] - T[t], e2y = T[t + 7] - T[t + 1], e2z = T[t + 8] - T[t + 2];
        const px = d[1] * e2z - d[2] * e2y, py = d[2] * e2x - d[0] * e2z, pz = d[0] * e2y - d[1] * e2x, det = e1x * px + e1y * py + e1z * pz; if (Math.abs(det) < 1e-12) continue;
        const iv = 1 / det, tx = o[0] - T[t], ty = o[1] - T[t + 1], tz = o[2] - T[t + 2], u = (tx * px + ty * py + tz * pz) * iv; if (u < 0 || u > 1) continue; const qx = ty * e1z - tz * e1y, qy = tz * e1x - tx * e1z, qz = tx * e1y - ty * e1x, v = (d[0] * qx + d[1] * qy + d[2] * qz) * iv; if (v < 0 || u + v > 1) continue;
        const s = (e2x * qx + e2y * qy + e2z * qz) * iv; if (s > 1e-5 && s < best) { best = s; cara = det > 0 ? 1 : -1; tri = q; if (basta) return { cara, t: tri, s }; }
      }
    }
    return { cara, t: tri, s: best };
  }
  toca(o, d, lejos, menos = -1) { return this.rayo(o, d, lejos, menos, true).cara !== 0; }
}

// ── Luz del visor web de Salones a las 14:30 (medida contra three.js: 1.4/255 de error máximo). Color lineal -> sRGB 0..255 ──────
const S = [-0.5250, 0.7176, 0.4576], SOLL = [3.3019, 2.7727, 1.9773], CIE = [1.6567, 1.5273, 1.3129], SUE = [0.1665, 0.2009, 0.1724], EA = [0.0273, 0.0704, 0.1656], EP = [0.0854, 0.1243, 0.2060], EXPO = 0.92;
const MI = [[0.59719, 0.35458, 0.04823], [0.07600, 0.90834, 0.01566], [0.02840, 0.13383, 0.83777]], MO = [[1.60475, -0.53108, -0.07367], [-0.10208, 1.10813, -0.00605], [-0.00327, -0.07276, 1.07602]];
export const SOLW = S;
export const oetf = (v) => 255 * (v <= 0.0031308 ? v * 12.92 : 1.055 * v ** (1 / 2.4) - 0.055), eotf = (v) => { v /= 255; return v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4; };
const fit = (v) => (v * (v + 0.0245786) - 0.000090537) / (v * (0.983729 * v + 0.4329510) + 0.238081);
export function pinta(a, n, sombra = 1) {
  const nd = Math.max(0, n[0] * S[0] + n[1] * S[1] + n[2] * S[2]) * sombra, t = 0.5 * n[1] + 0.5, up = Math.max(0, n[1]), c = [0, 0, 0];
  for (let i = 0; i < 3; i++) { const E = EA[i] * up + EP[i] * (1 - up); c[i] = (a[i] * ((SOLL[i] * nd + SUE[i] + (CIE[i] - SUE[i]) * t) / Math.PI + E) + 0.006 * SOLL[i] * nd) * EXPO / 0.6; }
  const d = MI.map((r) => fit(r[0] * c[0] + r[1] * c[1] + r[2] * c[2]));
  return MO.map((r) => oetf(Math.max(0, Math.min(1, r[0] * d[0] + r[1] * d[1] + r[2] * d[2]))));
}
/** Luz del juego (Ambiente3d) a las 14:30: el color guardado se divide entre ella para que a esa hora se vea el de Salones. */
export const LUZ_JUEGO = [1.10, 1.07 - 0.07 * (2.5 / 4.5), 1.00 - 0.14 * (2.5 / 4.5)];
/**
 * Paquete «para el juego»: su sol se mueve, así que el color va SIN sol ni sombra pintados y cada vértice lleva su normal en `w`. Se guarda el
 * color que Salones enseña en un piso asoleado, entre la luz que el juego le da a ese mismo piso a las 14:30.
 */
let juego = false; const PISO_JUEGO = [1.23, 1.17, 1.10];
export const ponJuego = (v) => { juego = !!v; }, enJuego = () => juego;
export const tono = (al, n, s) => (juego ? pinta(al, [0, 1, 0], 1).map((v, k) => v / PISO_JUEGO[k]) : pinta(al, n, s).map((v, k) => v / LUZ_JUEGO[k]));
/** `w` de un vértice: marca en los 3 bits bajos y la normal en octaedro arriba. Es la misma cuenta que Normal3d.deMundo en Kotlin. */
export function wDe(marca, n) { if (!juego) return marca; const sg = (v) => (v < 0 ? -1 : 1), l = Math.abs(n[0]) + Math.abs(n[1]) + Math.abs(n[2]) || 1; let a = n[0] / l, b = n[2] / l; if (n[1] < 0) { const x = a; a = (1 - Math.abs(b)) * sg(x); b = (1 - Math.abs(x)) * sg(b); } return (marca & 7) | ((Math.round(a * 31) + 31 + (Math.round(b * 31) + 31) * 64) << 3); }
