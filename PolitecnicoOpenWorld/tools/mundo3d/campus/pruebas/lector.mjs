// Lectura propia de la compuerta: GLB de Salones (con sus texturas) y paquete .p3d a triángulos sueltos en el MISMO marco.
// A propósito no usa nada del importador: si los dos compartieran código, un error común pasaría sin verse.
import fs from 'node:fs'; import os from 'node:os'; import path from 'node:path'; import crypto from 'node:crypto'; import { execFileSync } from 'node:child_process';
import { leerP3d, leerPng } from '../../p3d.mjs';

export const METROS_GRADO = 111320; // el mismo de Proyeccion3d.kt
export const CAPA = { SUELO: 0, MARCAS: 1, SOLIDO: 2, RECORTE: 3, LUZ: 4, DETALLE: 5, LEJOS: 6, FACHADA: 7 };

// ── Luz de Salones web a las 14:30 ───────────────────────────────────────────
// Constantes medidas del visor (estudio_mapa/estudio.md, tarea B): sol + hemisferio + entorno, curva ACES de three.js r160.
export const SOL = [-0.5250, 0.7176, 0.4576];
const L_SOL = [3.3019, 2.7727, 1.9773], L_CIELO = [1.6567, 1.5273, 1.3129], L_PISO = [0.1665, 0.2009, 0.1724], E_ARRIBA = [0.0273, 0.0704, 0.1656], E_LADO = [0.0854, 0.1243, 0.2060], EXPOSICION = 0.92 / 0.6;
const curva = (v) => (v * (v + 0.0245786) - 0.000090537) / (v * (0.983729 * v + 0.4329510) + 0.238081);
const aSrgb = (v) => { v = v < 0 ? 0 : v > 1 ? 1 : v; return 255 * (v <= 0.0031308 ? v * 12.92 : 1.055 * v ** (1 / 2.4) - 0.055); };
const TABLA = Float32Array.from({ length: 256 }, (_, i) => { const v = i / 255; return v <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4; });
/** Color en pantalla (sRGB 0..255) de un albedo lineal con normal (nx, ny, nz); [sol] = 1 al sol, 0 en sombra. */
export function luzSalones(r, g, b, nx, ny, nz, sol) {
  const nd = Math.max(0, nx * SOL[0] + ny * SOL[1] + nz * SOL[2]) * sol, t = 0.5 * ny + 0.5, up = Math.max(0, ny), a = [r, g, b], c = [0, 0, 0];
  for (let i = 0; i < 3; i++) c[i] = (a[i] * ((L_SOL[i] * nd + L_PISO[i] + (L_CIELO[i] - L_PISO[i]) * t) / Math.PI + E_ARRIBA[i] * up + E_LADO[i] * (1 - up)) + 0.006 * L_SOL[i] * nd) * EXPOSICION;
  const x = curva(0.59719 * c[0] + 0.35458 * c[1] + 0.04823 * c[2]), y = curva(0.07600 * c[0] + 0.90834 * c[1] + 0.01566 * c[2]), z = curva(0.02840 * c[0] + 0.13383 * c[1] + 0.83777 * c[2]);
  return [aSrgb(1.60475 * x - 0.53108 * y - 0.07367 * z), aSrgb(-0.10208 * x + 1.10813 * y - 0.00605 * z), aSrgb(-0.00327 * x - 0.07276 * y + 1.07602 * z)];
}
/** Luz del juego a las 14:30 (Ambiente3d): multiplica el color guardado en el paquete. */
export const LUZ_JUEGO = [1.10, 1.0311, 0.9222];

// ── Entradas ─────────────────────────────────────────────────────────────────
/** Blob de git en un commit, SOLO lectura (cat-file). */
export const deGit = (repo, commit, ruta) => execFileSync('git', ['-C', repo, 'cat-file', 'blob', `${commit}:${ruta}`], { maxBuffer: 1 << 29, stdio: ['ignore', 'pipe', 'pipe'] });
export const blobDe = (b) => crypto.createHash('sha1').update(`blob ${b.length}\0`).update(b).digest('hex');
/** PNG directo; webp o jpg pasan por Pillow a un temporal. */
export function leerImagen(ruta) {
  if (/\.png$/i.test(ruta)) return leerPng(ruta);
  const t = path.join(os.tmpdir(), `fidelidad_${process.pid}_${path.basename(ruta)}.png`);
  execFileSync('python', ['-I', '-c', 'import sys;from PIL import Image;Image.open(sys.argv[1]).convert("RGBA").save(sys.argv[2],compress_level=1)', path.resolve(ruta), t]);
  try { return leerPng(t); } finally { fs.rmSync(t, { force: true }); }
}

// ── Nombres: solo dicen QUÉ se compara y con qué vara; nada desaparece por su nombre salvo gente y marca de agua ─────
const plano = (s) => s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
export const palabras = (s) => new Set(plano(s).split(/[^a-z]+/).filter(Boolean));
const alguna = (p, l) => l.some((x) => p.has(x));
const V = {
  marca: ['copyright'], gente: ['gente', 'persona', 'personas', 'vigilante', 'vigilantes'], auto: ['auto', 'autos', 'coche', 'coches'],
  texto: ['siglas', 'letra', 'letras', 'letrero', 'letreros', 'rotulo', 'rotulos', 'logo', 'logotipo', 'escudo'],
  planta: ['copa', 'copas', 'tronco', 'troncos', 'arbol', 'arboles', 'arbolado', 'follaje', 'palmera', 'palmeras', 'jacaranda', 'jacarandas', 'seto', 'setos', 'arbusto', 'arbustos', 'vegetacion', 'brotes'],
  reja: ['reja', 'rejas', 'barda', 'bardas', 'cerca', 'cercas', 'cierre', 'cierres', 'malla', 'alambrado', 'barrotes'],
};
export function claseDe(ruta) {
  const p = palabras(ruta.join('/')), h = palabras(ruta.at(-1));
  if (alguna(p, V.marca)) return 'marca'; if (alguna(p, V.gente)) return 'gente'; if (alguna(p, V.auto)) return 'auto'; if (alguna(h, V.texto)) return 'texto';
  if (alguna(p, V.planta)) return 'planta'; if (ruta.some((n) => /^Edificio_./.test(n))) return 'edificio'; if (alguna(p, V.reja)) return 'reja'; return 'otro';
}

// ── GLB ──────────────────────────────────────────────────────────────────────
const mul = (a, b) => { const o = new Array(16); for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) o[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3]; return o; };
const matriz = (n) => { if (n.matrix) return n.matrix; const t = n.translation ?? [0, 0, 0], [x, y, z, w] = n.rotation ?? [0, 0, 0, 1], s = n.scale ?? [1, 1, 1];
  return [(1 - 2 * (y * y + z * z)) * s[0], 2 * (x * y + z * w) * s[0], 2 * (x * z - y * w) * s[0], 0, 2 * (x * y - z * w) * s[1], (1 - 2 * (x * x + z * z)) * s[1], 2 * (y * z + x * w) * s[1], 0, 2 * (x * z + y * w) * s[2], 2 * (y * z - x * w) * s[2], (1 - 2 * (x * x + y * y)) * s[2], 0, t[0], t[1], t[2], 1]; };
/** Ajuste afín (x, z) -> (lon, lat) por mínimos cuadrados con los nodos de rutas.json, que traen las dos coordenadas. */
function afinDeRutas(nodos) {
  const S = [[0, 0, 0], [0, 0, 0], [0, 0, 0]], R = [[0, 0], [0, 0], [0, 0]], lo = nodos[0].lon, la = nodos[0].lat;
  for (const n of nodos) { const v = [n.x, n.z, 1]; for (let i = 0; i < 3; i++) { for (let j = 0; j < 3; j++) S[i][j] += v[i] * v[j]; R[i][0] += v[i] * (n.lon - lo); R[i][1] += v[i] * (n.lat - la); } }
  const M = S.map((f, i) => [...f, ...R[i]]); for (let i = 0; i < 3; i++) { let p = i; for (let k = i; k < 3; k++) if (Math.abs(M[k][i]) > Math.abs(M[p][i])) p = k; [M[i], M[p]] = [M[p], M[i]]; for (let k = 0; k < 3; k++) if (k !== i) { const f = M[k][i] / M[i][i]; for (let c = i; c < 5; c++) M[k][c] -= f * M[i][c]; } }
  return (x, z) => [M[0][3] / M[0][0] * x + M[1][3] / M[1][1] * z + M[2][3] / M[2][2] + lo, M[0][4] / M[0][0] * x + M[1][4] / M[1][1] * z + M[2][4] / M[2][2] + la];
}
/** Modelo (x, z) -> metros del paquete. El origen es el lat0/lon0 del PAQUETE: un paquete mal colocado se nota solo. */
export function marco({ geo, rutas, encuadre }, lat0, lon0) {
  const E = encuadre ?? geo.calibracion?.encuadre, A = geo.superiorIzquierda, B = geo.superiorDerecha, C = geo.inferiorIzquierda, kx0 = METROS_GRADO * Math.cos(lat0 * Math.PI / 180), nod = (rutas?.nodos ?? []).filter((n) => n.lat != null && n.x != null), fr = nod.length > 5 ? afinDeRutas(nod) : null;
  const fe = E ? (x, z) => { const u = (x - E.xMin) / (E.xMax - E.xMin), v = (z - E.zMin) / (E.zMax - E.zMin); return [A[1] + u * (B[1] - A[1]) + v * (C[1] - A[1]), A[0] + u * (B[0] - A[0]) + v * (C[0] - A[0])]; } : null, g = fe ?? fr;
  if (!g) throw new Error('Sin encuadre en la georreferencia ni rutas con lat/lon: no hay marco y no se inventa uno');
  const f = (x, z) => { const [lo, la] = g(x, z); return [(lo - lon0) * kx0, -(la - lat0) * METROS_GRADO]; };
  let desvio = 0; if (fe && fr) for (const n of nod) { const [lo, la] = fe(n.x, n.z); desvio = Math.max(desvio, Math.hypot((lo - n.lon) * kx0, (la - n.lat) * METROS_GRADO)); }
  const o = f(0, 0), x = f(1, 0), z = f(0, 1), ax = [x[0] - o[0], x[1] - o[1]], az = [z[0] - o[0], z[1] - o[1]];
  return { f, o, ax, az, ky: Math.sqrt(Math.hypot(...ax) * Math.hypot(...az)), desvio, geo2: (lat, lon) => [(lon - lon0) * kx0, -(lat - lat0) * METROS_GRADO], deRutas: !fe };
}
/** Un PNG dentro del GLB puede traer relleno después de su último trozo. */
const recorta = (d) => { if (d.length < 8 || d.readUInt32BE(0) !== 0x89504E47) return d; let p = 8; while (p + 12 <= d.length) { const n = d.readUInt32BE(p), t = d.toString('latin1', p + 4, p + 8); p += 12 + n; if (t === 'IEND') break; } return d.subarray(0, p); };
/**
 * GLB completo como triángulos sueltos: T (9 por triángulo, metros), C (albedo lineal por vértice), UV, y por triángulo:
 * part (primitiva), doble, tex, alfa. `partes[i]` = { ruta, mat, clase }.
 */
export function leerGlb(b, M) {
  if (b.toString('latin1', 0, 4) !== 'glTF') throw new Error('No es un GLB');
  const nj = b.readUInt32LE(12), j = JSON.parse(b.toString('utf8', 20, 20 + nj)), bin = b.subarray(28 + nj); if (j.extensionsRequired?.length) throw new Error('GLB con extensiones obligatorias: ' + j.extensionsRequired);
  const NC = { SCALAR: 1, VEC2: 2, VEC3: 3, VEC4: 4 }, K = { 5120: Int8Array, 5121: Uint8Array, 5122: Int16Array, 5123: Uint16Array, 5125: Uint32Array, 5126: Float32Array }, memo = new Map();
  const dato = (i) => { if (memo.has(i)) return memo.get(i); const a = j.accessors[i], v = j.bufferViews[a.bufferView], n = NC[a.type], Q = K[a.componentType], t = Q.BYTES_PER_ELEMENT, ini = (v.byteOffset ?? 0) + (a.byteOffset ?? 0), paso = v.byteStride ?? t * n, u = Buffer.alloc(a.count * n * t); for (let k = 0; k < a.count; k++) bin.copy(u, k * n * t, ini + k * paso, ini + k * paso + n * t); let o = new Q(u.buffer.slice(u.byteOffset, u.byteOffset + u.length)); if (a.normalized) { const m = { 1: 255, 2: 65535 }[t]; o = Float32Array.from(o, (x) => x / m); } memo.set(i, o); return o; };
  const imagenes = new Map(), imagen = (t) => { const s = j.textures[t].source; if (imagenes.has(s)) return imagenes.get(s); const v = j.images[s], w = j.bufferViews[v.bufferView], d = bin.subarray(w.byteOffset ?? 0, (w.byteOffset ?? 0) + w.byteLength), f = path.join(os.tmpdir(), `fidelidad_${process.pid}_${s}.${(v.mimeType ?? 'image/png').split('/')[1]}`); fs.writeFileSync(f, recorta(d)); let im; try { try { im = leerImagen(f); } catch (e) { if (!/8 bits/.test(e.message)) throw e; const g = f + '.tif'; fs.renameSync(f, g); im = leerImagen(g); fs.rmSync(g, { force: true }); } } finally { fs.rmSync(f, { force: true }); } imagenes.set(s, im); return im; };
  const inst = []; const visita = (i, m, ruta) => { const n = j.nodes[i], W = mul(m, matriz(n)), r = [...ruta, n.name ?? '']; if (n.mesh != null) for (const p of j.meshes[n.mesh].primitives) if ((p.mode ?? 4) === 4) inst.push({ p, W, r }); for (const h of n.children ?? []) visita(h, W, r); };
  for (const r of j.scenes[j.scene ?? 0].nodes) visita(r, [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1], []);
  const nt = inst.reduce((s, { p }) => s + Math.floor((p.indices != null ? j.accessors[p.indices].count : j.accessors[p.attributes.POSITION].count) / 3), 0);
  const T = new Float64Array(nt * 9), C = new Float32Array(nt * 9), UV = new Float32Array(nt * 6), part = new Int32Array(nt), cull = new Uint8Array(nt), prueba = new Uint8Array(nt), partes = []; let t = 0;
  for (const { p, W, r } of inst) {
    const Q = dato(p.attributes.POSITION), I = p.indices != null ? dato(p.indices) : null, n = Math.floor((I ? I.length : Q.length / 3) / 3), m = j.materials?.[p.material] ?? {}, pb = m.pbrMetallicRoughness ?? {}, bc = pb.baseColorFactor ?? [1, 1, 1, 1], c0 = p.attributes.COLOR_0 != null ? dato(p.attributes.COLOR_0) : null, nc = c0 ? c0.length / (Q.length / 3) : 0, bt = pb.baseColorTexture, tt = bt?.extensions?.KHR_texture_transform, uv = bt ? dato(p.attributes['TEXCOORD_' + (tt?.texCoord ?? bt.texCoord ?? 0)]) : null;
    const espejo = W[0] * (W[5] * W[10] - W[6] * W[9]) - W[4] * (W[1] * W[10] - W[2] * W[9]) + W[8] * (W[1] * W[6] - W[2] * W[5]) < 0, id = partes.length, img = bt ? imagen(bt.index) : null, calada = img && m.alphaMode === 'BLEND' && tieneHuecos(img), gi = tt?.rotation ?? 0, cg = Math.cos(gi), sg = Math.sin(gi), es = tt?.scale ?? [1, 1], of = tt?.offset ?? [0, 0]; let uvMax = 0;
    for (let k = 0; k < n; k++, t++) { part[t] = id; cull[t] = m.doubleSided ? 0 : 1; prueba[t] = img && (m.alphaMode === 'MASK' || calada) ? 1 : 0;
      for (let q = 0; q < 3; q++) { const s = espejo && q ? 3 - q : q, v = I ? I[k * 3 + s] : k * 3 + s, x = Q[v * 3], y = Q[v * 3 + 1], z = Q[v * 3 + 2], X = W[0] * x + W[4] * y + W[8] * z + W[12], Y = W[1] * x + W[5] * y + W[9] * z + W[13], Z = W[2] * x + W[6] * y + W[10] * z + W[14], o = t * 9 + q * 3;
        T[o] = M.o[0] + M.ax[0] * X + M.az[0] * Z; T[o + 1] = Y * M.ky; T[o + 2] = M.o[1] + M.ax[1] * X + M.az[1] * Z; for (let c = 0; c < 3; c++) C[o + c] = bc[c] * (c0 ? c0[v * nc + c] : 1);
        if (uv) { const a = uv[v * 2] * es[0], e = uv[v * 2 + 1] * es[1], u = cg * a + sg * e + of[0], w = -sg * a + cg * e + of[1]; UV[t * 6 + q * 2] = u; UV[t * 6 + q * 2 + 1] = w; uvMax = Math.max(uvMax, Math.abs(u), Math.abs(w)); } } }
    partes.push({ ruta: r, mat: m.name ?? '', clase: claseDe(r), img, repite: uvMax > 1.01, alfa: m.alphaMode === 'BLEND' ? bc[3] : 1, corte: m.alphaCutoff ?? 0.5, brilla: (m.emissiveFactor ?? [0, 0, 0]).some((v) => v > 0.05), plano: !!m.extensions?.KHR_materials_unlit });
  }
  return { T, C, UV, part, cull, prueba, partes, nt, json: j };
}
/** Un letrero con fondo transparente se mira como recorte, no como vidrio. */
function tieneHuecos(im) { if (im.huecos === undefined) { let n = 0; for (let i = 3; i < im.d.length; i += 4) if (im.d[i] < 128) n++; im.huecos = n > im.d.length / 400; } return im.huecos; }
const envuelve = (v) => v - Math.floor(v);
/** Texel de una imagen; [rep] = repetida como en el GLB. Devuelve el índice en `d`. */
export const texel = (im, u, v, rep) => { if (rep) { u = envuelve(u); v = envuelve(v); } return (Math.max(0, Math.min(im.h - 1, Math.floor(v * im.h))) * im.w + Math.max(0, Math.min(im.w - 1, Math.floor(u * im.w)))) * 4; };
/** Albedo lineal del GLB en el triángulo t con baricéntricas (b1, b2). */
export function albedo(G, t, b1, b2) {
  const o = t * 9, b0 = 1 - b1 - b2, C = G.C, c = [b0 * C[o] + b1 * C[o + 3] + b2 * C[o + 6], b0 * C[o + 1] + b1 * C[o + 4] + b2 * C[o + 7], b0 * C[o + 2] + b1 * C[o + 5] + b2 * C[o + 8]], im = G.partes[G.part[t]].img;
  if (im) { const u = t * 6, s = texel(im, b0 * G.UV[u] + b1 * G.UV[u + 2] + b2 * G.UV[u + 4], b0 * G.UV[u + 1] + b1 * G.UV[u + 3] + b2 * G.UV[u + 5], true); for (let k = 0; k < 3; k++) c[k] *= TABLA[im.d[s + k]]; } return c;
}
export const opacoGlb = (G) => (t, b1, b2) => { const p = G.partes[G.part[t]], u = t * 6, b0 = 1 - b1 - b2; return p.img.d[texel(p.img, b0 * G.UV[u] + b1 * G.UV[u + 2] + b2 * G.UV[u + 4], b0 * G.UV[u + 1] + b1 * G.UV[u + 3] + b2 * G.UV[u + 5], true) + 3] >= p.corte * 255; };

// ── Paquete ──────────────────────────────────────────────────────────────────
export function leerPaquete(ruta, hoja) {
  const { json, bin } = leerP3d(ruta), nt = json.zonas.reduce((s, z) => s + z.capas.reduce((a, c) => a + c[1], 0), 0) / 3, T = new Float64Array(nt * 9), C = new Uint8Array(nt * 9), UV = new Float32Array(nt * 6), capa = new Uint8Array(nt), zona = new Int16Array(nt), cull = new Uint8Array(nt), prueba = new Uint8Array(nt), ini = new Int32Array(nt); let t = 0;
  json.zonas.forEach((z, zi) => z.capas.forEach(([a, n], c) => { const rec = c === CAPA.RECORTE || c === CAPA.MARCAS; for (let i = a; i < a + n; i += 3, t++) { capa[t] = c; zona[t] = zi; cull[t] = c === CAPA.RECORTE ? 0 : 1; prueba[t] = rec ? 1 : 0; ini[t] = z.i + i * 2; for (let q = 0; q < 3; q++) { const v = z.v + bin.readUInt16LE(z.i + (i + q) * 2) * 16, o = t * 9 + q * 3; T[o] = z.x + bin.readInt16LE(v) * z.escala; T[o + 1] = bin.readInt16LE(v + 2) * z.escala; T[o + 2] = z.z + bin.readInt16LE(v + 4) * z.escala; UV[t * 6 + q * 2] = bin.readUInt16LE(v + 8) / 65535; UV[t * 6 + q * 2 + 1] = bin.readUInt16LE(v + 10) / 65535; C[o] = bin[v + 12]; C[o + 1] = bin[v + 13]; C[o + 2] = bin[v + 14]; } } }));
  return { json, bin, T, C, UV, capa, zona, cull, prueba, ini, nt, hoja };
}
export const texelPaq = (P, t, b1, b2) => { const u = t * 6, b0 = 1 - b1 - b2; return texel(P.hoja, b0 * P.UV[u] + b1 * P.UV[u + 2] + b2 * P.UV[u + 4], b0 * P.UV[u + 1] + b1 * P.UV[u + 3] + b2 * P.UV[u + 5], false); };
export const opacoPaq = (P) => (t, b1, b2) => P.hoja.d[texelPaq(P, t, b1, b2) + 3] >= 128;
/** Color que enseña el juego a las 14:30: vértice x textura x luz. */
export function colorPaq(P, t, b1, b2) { const s = texelPaq(P, t, b1, b2), o = t * 9, b0 = 1 - b1 - b2, C = P.C, h = P.hoja.d; return [0, 1, 2].map((k) => Math.min(255, (b0 * C[o + k] + b1 * C[o + 3 + k] + b2 * C[o + 6 + k]) * h[s + k] / 255 * LUZ_JUEGO[k])); }

// ── Rayos: árbol de cajas en arreglos planos ─────────────────────────────────
export class Rayos {
  /** [usar](t) filtra triángulos; [opaco](t, b1, b2) decide los texeles con hueco. */
  constructor(T, { cull, prueba, opaco, usar }) {
    this.T = T; this.cull = cull; this.prueba = prueba; this.opaco = opaco; const ix = []; for (let t = 0; t < T.length / 9; t++) if (!usar || usar(t)) ix.push(t); this.ix = Uint32Array.from(ix); const n = ix.length, c = this.c = new Float32Array(T.length / 3);
    for (const t of ix) for (let k = 0; k < 3; k++) c[t * 3 + k] = (T[t * 9 + k] + T[t * 9 + 3 + k] + T[t * 9 + 6 + k]) / 3;
    this.caja = new Float64Array(Math.max(1, n) * 12); this.hijo = new Int32Array(Math.max(1, n) * 4); this.nn = 0; if (n) this.hacer(0, n); this.c = null; this.t = 0; this.tri = -1; this.b1 = 0; this.b2 = 0; this.pila = new Int32Array(256);
  }
  hacer(a, b) {
    const id = this.nn++, T = this.T, ix = this.ix, c = this.c, m = [1e18, 1e18, 1e18, -1e18, -1e18, -1e18], q = [1e18, 1e18, 1e18, -1e18, -1e18, -1e18];
    for (let i = a; i < b; i++) { const t = ix[i] * 9; for (let k = 0; k < 3; k++) { for (let v = 0; v < 9; v += 3) { const x = T[t + v + k]; if (x < m[k]) m[k] = x; if (x > m[3 + k]) m[3 + k] = x; } const x = c[ix[i] * 3 + k]; if (x < q[k]) q[k] = x; if (x > q[3 + k]) q[3 + k] = x; } }
    this.caja.set(m, id * 6); let e = 0; for (let k = 1; k < 3; k++) if (q[3 + k] - q[k] > q[3 + e] - q[e]) e = k; if (b - a <= 4 || q[3 + e] - q[e] < 1e-7) { this.hijo[id * 2] = -a - 1; this.hijo[id * 2 + 1] = b; return id; }
    const mid = (q[e] + q[3 + e]) / 2; let i = a, j = b - 1; while (i <= j) { if (c[ix[i] * 3 + e] < mid) i++; else { const t = ix[i]; ix[i] = ix[j]; ix[j] = t; j--; } } if (i === a || i === b) i = (a + b) >> 1; const l = this.hacer(a, i), r = this.hacer(i, b); this.hijo[id * 2] = l; this.hijo[id * 2 + 1] = r; return id;
  }
  /** Primer choque antes de [lejos]; deja t, tri, b1, b2. [alguno] = basta con cualquiera. [ambas] = no descarta caras de espaldas. */
  lanza(ox, oy, oz, dx, dy, dz, lejos, alguno = false, ambas = false) {
    this.t = lejos; this.tri = -1; if (!this.nn) return false; const P = this.pila, B = this.caja, H = this.hijo, T = this.T, ix = this.ix, iX = 1 / (dx || 1e-12), iY = 1 / (dy || 1e-12), iZ = 1 / (dz || 1e-12); let s = 1; P[0] = 0;
    while (s) { const id = P[--s], o = id * 6; let a = (B[o] - ox) * iX, b = (B[o + 3] - ox) * iX, t0, t1; if (a < b) { t0 = a; t1 = b; } else { t0 = b; t1 = a; } a = (B[o + 1] - oy) * iY; b = (B[o + 4] - oy) * iY; if (a > b) { const c = a; a = b; b = c; } if (a > t0) t0 = a; if (b < t1) t1 = b; a = (B[o + 2] - oz) * iZ; b = (B[o + 5] - oz) * iZ; if (a > b) { const c = a; a = b; b = c; } if (a > t0) t0 = a; if (b < t1) t1 = b; if (t0 > t1 + 1e-9 || t1 < 0 || t0 > this.t) continue;
      const l = H[id * 2]; if (l >= 0) { P[s++] = l; P[s++] = H[id * 2 + 1]; continue; }
      for (let i = -l - 1; i < H[id * 2 + 1]; i++) { const q = ix[i], t = q * 9, ax = T[t + 3] - T[t], ay = T[t + 4] - T[t + 1], az = T[t + 5] - T[t + 2], bx = T[t + 6] - T[t], by = T[t + 7] - T[t + 1], bz = T[t + 8] - T[t + 2], px = dy * bz - dz * by, py = dz * bx - dx * bz, pz = dx * by - dy * bx, det = ax * px + ay * py + az * pz; if (Math.abs(det) < 1e-12 || (!ambas && this.cull[q] && det < 0)) continue; const iv = 1 / det, cx = ox - T[t], cy = oy - T[t + 1], cz = oz - T[t + 2], u = (cx * px + cy * py + cz * pz) * iv; if (u < -1e-6 || u > 1.000001) continue; const qx = cy * az - cz * ay, qy = cz * ax - cx * az, qz = cx * ay - cy * ax, v = (dx * qx + dy * qy + dz * qz) * iv; if (v < -1e-6 || u + v > 1.000001) continue; const d = (bx * qx + by * qy + bz * qz) * iv; if (d <= 1e-5 || d >= this.t) continue; if (this.prueba[q] && !this.opaco(q, u, v)) continue; this.t = d; this.tri = q; this.b1 = u; this.b2 = v; if (alguno) return true; } }
    return this.tri >= 0;
  }
}

// ── Vista en planta y vista con cámara ───────────────────────────────────────
/** Lo más alto de cada celda por debajo de [tope] (y, tri) y lo que sigue debajo (y2, tri2). tri = -1 donde no hay nada. */
export function planta({ T, prueba, opaco }, R, { usar, tope = 1e9 } = {}) {
  const { x0, z0, w, h, D } = R, y = new Float32Array(w * h).fill(-1e9), tri = new Int32Array(w * h).fill(-1), b1 = new Float32Array(w * h), b2 = new Float32Array(w * h), y2 = new Float32Array(w * h).fill(-1e9), tri2 = new Int32Array(w * h).fill(-1), c1 = new Float32Array(w * h), c2 = new Float32Array(w * h);
  for (let t = 0; t < T.length / 9; t++) { if (usar && !usar(t)) continue; const o = t * 9, ax = T[o], az = T[o + 2], bx = T[o + 3] - ax, bz = T[o + 5] - az, cx = T[o + 6] - ax, cz = T[o + 8] - az, d = bx * cz - cx * bz; if (Math.abs(d) < 1e-7) continue; const mx = Math.min(0, bx, cx) + ax, Mx = Math.max(0, bx, cx) + ax, mz = Math.min(0, bz, cz) + az, Mz = Math.max(0, bz, cz) + az, u0 = Math.max(0, Math.ceil((mx - x0) / D - .5)), u1 = Math.min(w - 1, Math.floor((Mx - x0) / D - .5)), v0 = Math.max(0, Math.ceil((mz - z0) / D - .5)), v1 = Math.min(h - 1, Math.floor((Mz - z0) / D - .5));
    for (let v = v0; v <= v1; v++) for (let u = u0; u <= u1; u++) { const px = x0 + (u + .5) * D - ax, pz = z0 + (v + .5) * D - az, s = (px * cz - cx * pz) / d, r = (bx * pz - px * bz) / d; if (s < 0 || r < 0 || s + r > 1) continue; const Y = T[o + 1] + (T[o + 4] - T[o + 1]) * s + (T[o + 7] - T[o + 1]) * r, i = v * w + u; if (Y > tope || Y <= y2[i] || (prueba[t] && !opaco(t, s, r))) continue; if (Y <= y[i]) { y2[i] = Y; tri2[i] = t; c1[i] = s; c2[i] = r; continue; } y2[i] = y[i]; tri2[i] = tri[i]; c1[i] = b1[i]; c2[i] = b2[i]; y[i] = Y; tri[i] = t; b1[i] = s; b2[i] = r; } }
  return { y, tri, b1, b2, y2, tri2, c1, c2 };
}
export const camara = (ojo, a, fov, w, h) => { const n = (p) => { const l = Math.hypot(...p) || 1; return p.map((v) => v / l); }, c = (p, q) => [p[1] * q[2] - p[2] * q[1], p[2] * q[0] - p[0] * q[2], p[0] * q[1] - p[1] * q[0]], F = n([a[0] - ojo[0], a[1] - ojo[1], a[2] - ojo[2]]), R = n(c(F, [0, 1, 0])); return { ojo, F, R, U: c(R, F), k: 1 / Math.tan(fov * Math.PI / 360) * h / 2, w, h }; };
/** Vista en perspectiva: profundidad, triángulo y baricéntricas corregidas por pixel. */
export function vista({ T, prueba, cull, opaco }, K, { usar, lejos = 1e9 } = {}) {
  const { w, h, ojo, F, R, U, k } = K, z = new Float32Array(w * h).fill(Infinity), tri = new Int32Array(w * h).fill(-1), B1 = new Float32Array(w * h), B2 = new Float32Array(w * h), cerca = 0.15, e = new Float64Array(9), tx = w / 2 / k, ty = h / 2 / k;
  for (let t = 0; t < T.length / 9; t++) {
    if (usar && !usar(t)) continue; const o = t * 9; let atras = 0, izq = 0, der = 0, arr = 0, aba = 0, lej = 0;
    for (let q = 0; q < 3; q++) { const x = T[o + q * 3] - ojo[0], y = T[o + q * 3 + 1] - ojo[1], c = T[o + q * 3 + 2] - ojo[2], X = x * R[0] + y * R[1] + c * R[2], Y = x * U[0] + y * U[1] + c * U[2], Z = x * F[0] + y * F[1] + c * F[2]; e[q * 3] = X; e[q * 3 + 1] = Y; e[q * 3 + 2] = Z; if (Z < cerca) atras++; if (X < -Z * tx) izq++; if (X > Z * tx) der++; if (Y < -Z * ty) aba++; if (Y > Z * ty) arr++; if (Z > lejos) lej++; }
    if (atras === 3 || izq === 3 || der === 3 || arr === 3 || aba === 3 || lej === 3) continue;
    let P = [[e[0], e[1], e[2], 0, 0], [e[3], e[4], e[5], 1, 0], [e[6], e[7], e[8], 0, 1]]; if (atras) { const s = []; for (let i = 0; i < 3; i++) { const a = P[i], b = P[(i + 1) % 3]; if (a[2] >= cerca) s.push(a); if ((a[2] >= cerca) !== (b[2] >= cerca)) { const f = (cerca - a[2]) / (b[2] - a[2]); s.push(a.map((v, i) => v + (b[i] - v) * f)); } } P = s; }
    const S = P.map((p) => [w / 2 + p[0] / p[2] * k, h / 2 - p[1] / p[2] * k, 1 / p[2], p[3] / p[2], p[4] / p[2]]);
    for (let i = 1; i + 1 < S.length; i++) { const a = S[0], b = S[i], c = S[i + 1], ar = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]); if (Math.abs(ar) < 1e-9 || (cull[t] && ar > 0)) continue; const x0 = Math.max(0, Math.ceil(Math.min(a[0], b[0], c[0]) - .5)), x1 = Math.min(w - 1, Math.floor(Math.max(a[0], b[0], c[0]) - .5)), y0 = Math.max(0, Math.ceil(Math.min(a[1], b[1], c[1]) - .5)), y1 = Math.min(h - 1, Math.floor(Math.max(a[1], b[1], c[1]) - .5));
      for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) { const l1 = ((x + .5 - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (y + .5 - a[1])) / ar, l2 = ((b[0] - a[0]) * (y + .5 - a[1]) - (x + .5 - a[0]) * (b[1] - a[1])) / ar; if (l1 < 0 || l2 < 0 || l1 + l2 > 1) continue; const l0 = 1 - l1 - l2, d = 1 / (l0 * a[2] + l1 * b[2] + l2 * c[2]), q = y * w + x; if (d >= z[q] || d > lejos) continue; const s = (l0 * a[3] + l1 * b[3] + l2 * c[3]) * d, r = (l0 * a[4] + l1 * b[4] + l2 * c[4]) * d; if (prueba[t] && !opaco(t, s, r)) continue; z[q] = d; tri[q] = t; B1[q] = s; B2[q] = r; } }
  }
  return { z, tri, b1: B1, b2: B2 };
}
export const normal = (T, t) => { const o = t * 9, a = T[o + 3] - T[o], b = T[o + 4] - T[o + 1], c = T[o + 5] - T[o + 2], d = T[o + 6] - T[o], e = T[o + 7] - T[o + 1], f = T[o + 8] - T[o + 2], n = [b * f - c * e, c * d - a * f, a * e - b * d], l = Math.hypot(...n); return [n[0] / (l || 1), n[1] / (l || 1), n[2] / (l || 1), l / 2]; };
export const enPoli = (x, z, p) => { let v = false; for (let i = 0, j = p.length - 1; i < p.length; j = i++) if ((p[i][1] > z) !== (p[j][1] > z) && x < (p[j][0] - p[i][0]) * (z - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) v = !v; return v; };
export const aSegmento = (x, z, x0, z0, x1, z1) => { const dx = x1 - x0, dz = z1 - z0, t = Math.max(0, Math.min(1, ((x - x0) * dx + (z - z0) * dz) / (dx * dx + dz * dz || 1))); return Math.hypot(x - x0 - dx * t, z - z0 - dz * t); };
export const aPoli = (x, z, p) => { let m = 1e9; for (let i = 0; i < p.length; i++) { const a = p[i], b = p[(i + 1) % p.length]; m = Math.min(m, aSegmento(x, z, a[0], a[1], b[0], b[1])); } return m; };
