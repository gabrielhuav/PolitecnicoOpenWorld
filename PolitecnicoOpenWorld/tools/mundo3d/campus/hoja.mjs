// Hoja de imagen propia de cada campus: celda blanca, vidrios, tramas translúcidas, detalle del arte de GPT, rejas de dos caras y letreros.
// Nada depende del atlas de la ciudad. Lo que no cabe DETIENE la importación (error SinSitio); nunca se dibuja en la posición 0,0.
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import crypto from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { AQUI, SALIDA, oetf, eotf, tono, SOLW } from './nucleo.mjs';
import { leerPng, escribirPng } from '../p3d.mjs';

export const TABLA = JSON.parse(fs.readFileSync(path.join(AQUI, 'texturas.json'), 'utf8'));
for (const r of TABLA.reglas) { if (!TABLA.celdas[r.celda]) throw new Error(`texturas.json: la regla usa la celda ${r.celda}, que no existe`); r.set = r.palabras ? new Set(r.palabras) : null; }
/** Media de la variante clara de una celda (id terminado en «+»). */
export const CLARA = 244;
export class SinSitio extends Error {}

/** Tono de un color lineal: verde, rojo, cafe, azul, oscuro o gris. */
export function tonoDe(al) {
  const [r, g, b] = al.map((v) => oetf(Math.min(1, v)) / 255), M = Math.max(r, g, b), m = Math.min(r, g, b), s = M ? (M - m) / M : 0, l = 0.299 * r + 0.587 * g + 0.114 * b;
  if (s < 0.13) return l < 0.42 ? 'oscuro' : 'gris'; let h = M === r ? (g - b) / (M - m) : M === g ? 2 + (b - r) / (M - m) : 4 + (r - g) / (M - m); h = ((h * 60) + 360) % 360;
  if (h >= 62 && h < 170) return 'verde'; if (h >= 170 && h < 270) return s > 0.25 ? 'azul' : l < 0.42 ? 'oscuro' : 'gris'; if (h < 24 || h >= 330) return s > 0.25 ? 'rojo' : 'gris'; return s > 0.28 ? 'cafe' : 'gris';
}
/** Celda que le toca a una superficie según la tabla; `nombre` ya viene cortado en palabras. */
export function reglaDe(uso, al, nombre) { const t = tonoDe(al); for (const r of TABLA.reglas) if (r.uso === uso && (!r.tono || r.tono === t) && (!r.set || [...nombre].some((w) => r.set.has(w)))) return r.celda; return null; }

// ── Arte de GPT: Pillow abre los webp una vez y los deja en PNG dentro de salida/ ────────────────────────────────────────────────
const CELDAS = path.join(AQUI, '..', 'celdas_gpt');
function arte(nombre) {
  const f = path.join(CELDAS, nombre + '.webp'); if (!fs.existsSync(f)) throw new Error(`texturas.json pide ${nombre} y no está en celdas_gpt`);
  const h = crypto.createHash('sha1').update(fs.readFileSync(f)).digest('hex').slice(0, 12), png = path.join(SALIDA, 'arte', `${nombre}_${h}.png`);
  if (!fs.existsSync(png)) { fs.mkdirSync(path.dirname(png), { recursive: true }); execFileSync('python', ['-I', '-c', 'import sys;from PIL import Image;Image.open(sys.argv[1]).convert("RGBA").save(sys.argv[2])', f, png]); }
  return leerPng(png);
}
/** Reduce por área una parte de la imagen a w x h. Devuelve Float32Array rgb. */
function reducir(im, [x0, y0, x1, y1], w, h) {
  const o = new Float32Array(w * h * 3), X = x0 * im.w, Y = y0 * im.h, sx = (x1 - x0) * im.w / w, sy = (y1 - y0) * im.h / h, N = Math.max(1, Math.ceil(Math.max(sx, sy) * 2));
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const m = [0, 0, 0]; let s = 0; for (let j = 0; j < N; j++) for (let i = 0; i < N; i++) { const px = Math.min(im.w - 1, Math.floor(X + (x + (i + 0.5) / N) * sx)), py = Math.min(im.h - 1, Math.floor(Y + (y + (j + 0.5) / N) * sy)), q = (py * im.w + px) * 4, a = im.d[q + 3]; if (a < 128) continue; s++; for (let k = 0; k < 3; k++) m[k] += im.d[q + k]; } for (let k = 0; k < 3; k++) o[(y * w + x) * 3 + k] = s ? m[k] / s : NaN; }
  const med = [0, 0, 0]; let n = 0; for (let i = 0; i < w * h; i++) if (o[i * 3] === o[i * 3]) { n++; for (let k = 0; k < 3; k++) med[k] += o[i * 3 + k]; } for (let i = 0; i < o.length; i++) if (o[i] !== o[i]) o[i] = med[i % 3] / n; return o;
}
/** Detalle: la imagen como desviación alrededor de una media EXACTA por canal, para que color x celda promedie el color de Salones. */
export function detalle(src, w, h, { media, fuerza, croma }) {
  const n = w * h, m = [0, 0, 0]; for (let i = 0; i < n * 3; i++) m[i % 3] += src[i] / n; const lum = (a, i) => 0.299 * a[i] + 0.587 * a[i + 1] + 0.114 * a[i + 2], lm = lum(m, 0), r = new Float32Array(n * 3);
  // La iluminación despareja del cuadro se quita (paso alto muy suave): si no, al repetirse se ve la rejilla de celdas.
  for (let i = 0; i < n; i++) { const L = lum(src, i * 3) / lm - 1; for (let k = 0; k < 3; k++) r[i * 3 + k] = L + croma * ((src[i * 3 + k] / m[k] - 1) - L); }
  // Claros y manchas de más de un cuarto de celda: se restan con una media móvil que da la vuelta a la orilla.
  { const L = new Float32Array(n), q = Math.max(4, w >> 2); for (let i = 0; i < n; i++) L[i] = lum(src, i * 3) / lm - 1; let b = L; for (const [paso, tam, otro] of [[1, w, h], [w, h, w], [1, w, h], [w, h, w]]) { const o = new Float32Array(n); for (let j = 0; j < otro; j++) { const ini = paso === 1 ? j * w : j; let s = 0; for (let k = 0; k < q; k++) s += b[ini + (k % tam) * paso]; for (let k = 0; k < tam; k++) { o[ini + ((k + (q >> 1)) % tam) * paso] = s / q; s += b[ini + ((k + q) % tam) * paso] - b[ini + k * paso]; } } b = o; } for (let i = 0; i < n; i++) for (let k = 0; k < 3; k++) r[i * 3 + k] -= b[i] * 0.85; }
  const sube = 255 / media - 1, alto = [...r].sort((a, b) => a - b)[Math.floor(n * 3 * 0.985)] || 1e-6, k = Math.min(fuerza, sube / alto * 1.15), o = new Uint8Array(n * 4);
  const f = [1, 1, 1]; for (let v = 0; v < 6; v++) { const s = [0, 0, 0]; for (let i = 0; i < n; i++) for (let c = 0; c < 3; c++) s[c] += Math.max(0, Math.min(255, media * f[c] * (1 + k * r[i * 3 + c]))); for (let c = 0; c < 3; c++) f[c] *= media / (s[c] / n); }
  const s = [0, 0, 0]; for (let i = 0; i < n; i++) { for (let c = 0; c < 3; c++) s[c] += o[i * 4 + c] = Math.round(Math.max(0, Math.min(255, media * f[c] * (1 + k * r[i * 3 + c])))); o[i * 4 + 3] = 255; }
  return { d: o, media: s.map((v) => v / n), contraste: +k.toFixed(2) };
}
/** chica = la superficie es poca: la celda se guarda a la mitad (con 2, a 64 px) para dejar lugar a rejas y letreros. */
export function celdaArte(id, chica = false) {
  const clara = id.endsWith('+'), b0 = TABLA.celdas[clara ? id.slice(0, -1) : id], base = clara ? { ...b0, media: CLARA, px: Math.min(128, b0.px) } : b0, c = chica === 2 ? { ...base, px: 64 } : chica && base.px > 128 ? { ...base, px: base.px / 2 } : base, im = arte(c.celda), v = c.veces ?? 1, t = c.px / v, src = reducir(im, c.recorte ?? [0, 0, 1, 1], t, t), g = new Float32Array(c.px * c.px * 3);
  for (let y = 0; y < c.px; y++) for (let x = 0; x < c.px; x++) for (let k = 0; k < 3; k++) g[(y * c.px + x) * 3 + k] = src[((y % t) * t + (x % t)) * 3 + k];
  return { id, w: c.px, h: c.px, metros: c.metros, ...detalle(g, c.px, c.px, c) };
}
/** Color propio del arte (media sRGB 0..255 de la celda). */
const PROPIO = new Map(); function mediaArte(id) { if (!PROPIO.has(id)) { const c = TABLA.celdas[id], im = arte(c.celda), [x0, y0, x1, y1] = c.recorte ?? [0, 0, 1, 1], m = [0, 0, 0]; let s = 0; for (let y = Math.floor(y0 * im.h); y < y1 * im.h; y++) for (let x = Math.floor(x0 * im.w); x < x1 * im.w; x++) { const q = (y * im.w + x) * 4; if (im.d[q + 3] < 128) continue; s++; for (let k = 0; k < 3; k++) m[k] += im.d[q + k]; } PROPIO.set(id, m.map((v) => v / s)); } return PROPIO.get(id); }
/** Acerca el color de Salones al del arte tanto como diga `propio` en la tabla (0 = el de Salones, 1 = el del arte). */
export function tinte(id, c) { const b = id.endsWith('+') ? id.slice(0, -1) : id, t = TABLA.celdas[b]; if (!t?.propio || (t.soloPasto && !(c[0] > c[1] * 0.58 && c[2] < c[1] * 0.97))) return c; const m = mediaArte(b); return c.map((v, k) => v + (m[k] * (t.brillo ?? 1) - v) * t.propio); }
/** Foto de una planta con su hueco: el color de las hojas se corre hacia lo transparente para que de lejos no salga una orilla gris. */
export function celdaPlanta(nombre, chica = false, aclara = null) {
  const im = arte(nombre), px = chica ? 128 : 256, n = px * px, d = new Uint8Array(n * 4), N = Math.max(1, Math.round(im.w / px)); let lleno = new Uint8Array(n); const med = [0, 0, 0]; let s = 0;
  for (let y = 0; y < px; y++) for (let x = 0; x < px; x++) { const m = [0, 0, 0]; let a = 0; for (let j = 0; j < N; j++) for (let i = 0; i < N; i++) { const q = (Math.min(im.h - 1, Math.floor((y + (j + 0.5) / N) * im.h / px)) * im.w + Math.min(im.w - 1, Math.floor((x + (i + 0.5) / N) * im.w / px))) * 4, w = im.d[q + 3]; a += w; for (let k = 0; k < 3; k++) m[k] += im.d[q + k] * w; } const o = y * px + x; if (a > 40 * N * N) { lleno[o] = 1; s++; for (let k = 0; k < 3; k++) med[k] += d[o * 4 + k] = m[k] / a; } d[o * 4 + 3] = Math.min(255, a / N / N * 1.3); }
  for (let v = 0; v < 6; v++) { const otro = lleno.slice(); for (let y = 0; y < px; y++) for (let x = 0; x < px; x++) { const o = y * px + x; if (lleno[o]) continue; const m = [0, 0, 0]; let c = 0; for (const [i, j] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const X = x + i, Y = y + j, q = Y * px + X; if (X < 0 || Y < 0 || X >= px || Y >= px || !lleno[q]) continue; c++; for (let k = 0; k < 3; k++) m[k] += d[q * 4 + k]; } if (c) { otro[o] = 1; for (let k = 0; k < 3; k++) d[o * 4 + k] = m[k] / c; } } lleno = otro; }
  if (aclara) for (let y = Math.floor(aclara[0] * px); y < aclara[1] * px; y++) for (let x = 0; x < px; x++) { const o = (y * px + x) * 4; if (d[o] >= d[o + 1] * 0.98 && d[o] < 150) for (let k = 0; k < 3; k++) d[o + k] = Math.min(190, d[o + k] * aclara[2]); }     // corteza muy oscura
  for (let o = 0; o < n; o++) if (!lleno[o]) for (let k = 0; k < 3; k++) d[o * 4 + k] = med[k] / s; return { id: nombre, w: px, h: px, d, cuadro: true };
}
/** Imagen propia de Salones para una superficie grande: repite su cuadro de `per` metros dentro de una celda de unos 8 m. */
export function celdaPropia(id, im, perU, perV, chica = false) {
  const px = chica ? 128 : 256, nu = Math.max(1, Math.round(8 / perU)), nv = Math.max(1, Math.round(8 / perV)), g = new Float32Array(px * px * 3);
  for (let y = 0; y < px; y++) for (let x = 0; x < px; x++) { const m = [0, 0, 0]; let s = 0; for (let j = 0; j < 4; j++) for (let i = 0; i < 4; i++) { const u = ((x + (i + 0.5) / 4) / px * nu) % 1, v = ((y + (j + 0.5) / 4) / px * nv) % 1, q = (Math.floor(v * im.h) * im.w + Math.floor(u * im.w)) * 4; for (let k = 0; k < 3; k++) m[k] += im.d[q + k]; s++; } for (let k = 0; k < 3; k++) g[(y * px + x) * 3 + k] = m[k] / s; }
  return { id, w: px, h: px, metrosU: perU * nu, metrosV: perV * nv, metros: perU * nu, ...detalle(g, px, px, { media: 205, fuerza: 1, croma: 1 }) };
}
/** Trama de malla con hueco: cobertura = opacidad que tenía el material translúcido. */
export function celdaTrama(alfa) {
  const px = 128, L = [4, 8, 16, 32]; let mejor = null; for (const a of L) for (const b of L) for (const g of [1, 2]) { const c = 1 - (1 - g / a) * (1 - g / b), e = Math.abs(c - alfa) + (a === b ? 0 : 0.015) + (g > 1 ? 0.01 : 0); if (!mejor || e < mejor.e) mejor = { a, b, g, c, e }; }
  const d = new Uint8Array(px * px * 4); for (let y = 0; y < px; y++) for (let x = 0; x < px; x++) d.set([255, 255, 255, x % mejor.a < mejor.g || y % mejor.b < mejor.g ? 255 : 60], (y * px + x) * 4);
  return { id: `trama_${mejor.a}_${mejor.b}_${mejor.g}`, w: px, h: px, metros: 4, d, media: [255, 255, 255], cobertura: mejor.c };
}

// ── Rejas: cada tramo se fotografía por los DOS lados y se guarda sin repetir módulos ────────────────────────────────────────────
/** La imagen guarda cada color como se ve en la SOMBRA, subido por GANA; el vértice lo baja otra vez y suma el sol. */
export const GANA = 1.35 /* con más, el azul de una letra blanca se topa en 255 y sale beige */, SOMBRA = [-SOLW[0], 0, -SOLW[2]].map((v) => v / Math.hypot(SOLW[0], SOLW[2]));
const GRIS = [0.4, 0.4, 0.4], tope = (a) => a.map((v) => Math.max(0, Math.min(1, v)));
/** Cara en sombra: el color tal cual. Cara al sol: se guarda ya proporcionado al gris asoleado, o las letras blancas saldrían amarillas y quemadas. */
function lin(a, n) { const s = tono(GRIS, SOMBRA, 0); if (n[0] * SOLW[0] + n[2] * SOLW[2] <= 0.05) return tono(tope(a), SOMBRA, 0).map((v) => Math.min(255, v * GANA)); const g = tono(GRIS, n, 1); return tono(tope(a), n, 1).map((v, k) => Math.min(255, v / g[k] * s[k] * GANA)); }
/**
 * tramos = [{ x, z, ux, uz, s0, s1, y0, y1, m: [índices] }], cand[i] = { T, C, t }. La imagen lleva el color sin luz (la luz va en los vértices),
 * así una misma imagen sirve para todas las orientaciones. Lado 0 mira hacia (-uz, ux); lado 1 al contrario, con su imagen ya vista de frente.
 */
/** Pixeles por barrote: el entero, de la densidad pedida o hasta 3 más, en que el ancho del barrote cae mejor (uno delgado no se queda en un tercio). */
function enteros(a, PX) { const b = Math.max(3, Math.round(a.paso * PX)); if (a.alambre || !a.barra) return b; const w = a.barra / a.paso; let m = b, peor = 9; for (let p = b; p <= b + 3; p++) { const e = Math.abs(Math.max(1, Math.round(w * p)) / p - w) + 0.015 * (p - b); if (e < peor) { peor = e; m = p; } } return m; }
export function fotosRejas(tramos, cand, { PX: PX0 = 20, MOD = 4, SS = 4 } = {}) {
  const filas = new Map(), modulos = []; let bruto = 0, neto = 0;
  // Fondo de cada tramo (del frente a la espalda del barrote) y si es malla de alambre, que pide la mitad más de pixeles.
  for (const a of tramos) if (a.g0 === undefined) { const g = [], h = [], med = (l) => l.sort((p, q) => p - q)[l.length >> 1]; const sd = (x, z) => [(x - a.x) * a.ux + (z - a.z) * a.uz, (x - a.x) * -a.uz + (z - a.z) * a.ux], ce = a.m.map((i) => sd(cand[i].x, cand[i].z)).sort((p, q) => p[0] - q[0]), K = Math.max(1, Math.ceil((a.s1 - a.s0) / 2)), pa = (a.s1 - a.s0) / K;
    // Una barda larga no es una recta perfecta: el desvío se mide cada 2 m, o un tramo acabaría detrás de la pared que tiene junto.
    const nudo = Array.from({ length: K + 1 }, (_, k) => { const s = a.s0 + k * pa; let l = []; for (let e = 1.5; l.length < 5 && e < 400; e *= 2) l = ce.filter((q) => Math.abs(q[0] - s) < e).map((q) => q[1]); return med(l); }); a.desvio = (s) => { const u = Math.max(0, Math.min(K - 1e-6, (s - a.s0) / pa)), k = Math.floor(u); return nudo[k] + (nudo[k + 1] - nudo[k]) * (u - k); };
    // Paso entre barrotes: con un número entero de pixeles por barrote todos salen iguales, y la misma imagen sirve para toda la barda.
    { const b = a.m.filter((i) => cand[i].d[0] > 0.5 * (a.y1 - a.y0) && cand[i].y1 - cand[i].y0 > 0.5 * (a.y1 - a.y0)).map((i) => { let p = 1e9, q = -1e9; for (let k = 0; k < cand[i].T.length; k += 3) { const v = sd(cand[i].T[k], cand[i].T[k + 2])[0]; p = Math.min(p, v); q = Math.max(q, v); } return [p, q]; }).sort((p, q) => p[0] - q[0]).filter((p, i, l) => !i || p[0] - l[i - 1][0] > 0.02), d = b.slice(1).map((p, i) => p[0] - b[i][0]), m = med([...d]), v = d.filter((e) => Math.abs(e - m) < m * 0.08); a.paso = b.length > 7 && v.length > d.length * 0.6 && m < 0.6 ? v.reduce((p, q) => p + q, 0) / v.length : 0; a.borde = b.length ? b[b.length >> 1][0] : a.s0; a.barra = b.length ? med(b.map((p) => p[1] - p[0])) : 0; }
    let fino = 0, t = 0; for (const i of a.m) { const c = cand[i], l = c.d[0], des = a.desvio(sd(c.x, c.z)[0]); t += l; if (c.d[1] < 0.03) fino += l; let p = 9, q = -9; for (let k = 0; k < c.T.length; k += 3) { const o = sd(c.T[k], c.T[k + 2])[1] - des; p = Math.min(p, o); q = Math.max(q, o); } g.push(p); h.push(q); } a.g0 = med(g); a.g1 = med(h); a.alambre = fino > t * 0.6;
    // Una malla de rombos también se repite: con su paso entero cabe al doble de fina en el mismo sitio.
    if (a.alambre) { const b = []; for (const i of a.m) { const c = cand[i]; if (c.d[1] > 0.03 || Math.abs(c.e[0][1]) < 0.3) continue; const u = c.e[0][0] * a.ux + c.e[0][2] * a.uz; if (u * c.e[0][1] > 0) { const q = sd(c.x, c.z)[0] - (c.y0 + c.y1) / 2 * u / c.e[0][1]; b.push(q); } } b.sort((p, q) => p - q); const d = b.slice(1).map((v, i) => v - b[i]).filter((v) => v > 0.02), m = med([...d]), v = d.filter((e) => Math.abs(e - m) < m * 0.1); a.paso = b.length > 7 && v.length > d.length * 0.6 && m < 0.8 ? v.reduce((p, q) => p + q, 0) / v.length : 0; a.borde = b.length ? b[b.length >> 1] : a.s0; } // Letras: barrotes con partes muy claras y partes oscuras (el trazo va pintado cara por cara, en los vértices).
    let cl = 0, os = 0; for (const i of a.m) { const c = cand[i]; for (let q = 0; q < c.t; q++) { const v = Math.min(c.C[q * 9], c.C[q * 9 + 1], c.C[q * 9 + 2]); if (v > 0.35) cl++; else if (v < 0.15) os++; } } a.letras = !a.alambre && !a.piedra && cl > 20 && os > 20; }
  for (const a of [...tramos].sort((p, q) => (q.y1 - q.y0) - (p.y1 - p.y0))) for (const lado of [0, 1]) {
    const PX = a.piedra ? Math.round(PX0 * 0.75) : a.alambre ? Math.round(PX0 * (a.paso ? 2 : 1.5)) : PX0, sg = lado ? -1 : 1, pp = a.paso ? enteros(a, PX) : 0, PU = pp ? pp / a.paso : PX, f0 = pp ? a.borde - Math.ceil((a.borde - a.s0) * PU - 1e-6) / PU : a.s0, H = Math.max(4, Math.ceil((a.y1 - a.y0) * PX - 0.05)), W = Math.max(4, Math.ceil((a.s1 - f0) * PU)), f1 = f0 + W / PU, w = W * SS, h = H * SS, z = new Float32Array(w * h).fill(1e9), col = new Uint8Array(w * h * 3), n = [-a.uz * sg, 0, a.ux * sg], kx = PU * SS, ky = H * SS / (a.y1 - a.y0);
    for (const i of a.m) { const c = cand[i]; for (let t = 0; t < c.t; t++) {
      const o = t * 9, S = [0, 1, 2].map((q) => { const x = c.T[o + q * 3] - a.x, zz = c.T[o + q * 3 + 2] - a.z, s = x * a.ux + zz * a.uz; return [(lado ? f1 - s : s - f0) * kx, (a.y1 - c.T[o + q * 3 + 1]) * ky, -(x * n[0] + zz * n[2])]; }), ar = (S[1][0] - S[0][0]) * (S[2][1] - S[0][1]) - (S[2][0] - S[0][0]) * (S[1][1] - S[0][1]); if (Math.abs(ar) < 1e-6) continue;
      // Relieve leve: lo que no mira de frente va un poco más oscuro. El color es el de Salones.
      const e = [0, 1, 2].map((k) => c.T[o + 3 + k] - c.T[o + k]), f = [0, 1, 2].map((k) => c.T[o + 6 + k] - c.T[o + k]), nn = [e[1] * f[2] - e[2] * f[1], e[2] * f[0] - e[0] * f[2], e[0] * f[1] - e[1] * f[0]], l = Math.hypot(...nn) || 1, fr = Math.abs(nn[0] * n[0] + nn[2] * n[2]) / l, k = 0.82 + 0.18 * fr, rgb = lin([c.C[o] * k, c.C[o + 1] * k, c.C[o + 2] * k], n);
      const x0 = Math.max(0, Math.floor(Math.min(S[0][0], S[1][0], S[2][0]))), x1 = Math.min(w - 1, Math.ceil(Math.max(S[0][0], S[1][0], S[2][0]))), y0 = Math.max(0, Math.floor(Math.min(S[0][1], S[1][1], S[2][1]))), y1 = Math.min(h - 1, Math.ceil(Math.max(S[0][1], S[1][1], S[2][1])));
      for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) { const l1 = ((x + .5 - S[0][0]) * (S[2][1] - S[0][1]) - (S[2][0] - S[0][0]) * (y + .5 - S[0][1])) / ar, l2 = ((S[1][0] - S[0][0]) * (y + .5 - S[0][1]) - (x + .5 - S[0][0]) * (S[1][1] - S[0][1])) / ar; if (l1 < 0 || l2 < 0 || l1 + l2 > 1) continue; const d = S[0][2] * (1 - l1 - l2) + S[1][2] * l1 + S[2][2] * l2, q = y * w + x; if (d < z[q]) { z[q] = d; col[q * 3] = rgb[0]; col[q * 3 + 1] = rgb[1]; col[q * 3 + 2] = rgb[2]; } }
    } }
    const I = new Uint8Array(W * H * 4), A = new Float32Array(W * H), med = [0, 0, 0]; let cob = 0, sa = 0;
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { let s = 0; const m = [0, 0, 0]; for (let j = 0; j < SS; j++) for (let i = 0; i < SS; i++) { const k = (y * SS + j) * w + x * SS + i; if (z[k] < 1e8) { s++; for (let q = 0; q < 3; q++) m[q] += col[k * 3 + q]; } } const o = (y * W + x) * 4; if (s) for (let q = 0; q < 3; q++) { I[o + q] = m[q] / s; med[q] += m[q] / s * s; } sa += s; A[y * W + x] = s / SS / SS; }
    // El corte del juego es a la mitad: el alfa se sube lo justo para que lo que queda opaco cubra lo MISMO que la reja de bulto.
    // Un alambre de 1 cm mide menos que un pixel: con cobertura exacta quedaría en puntos, así que se engorda un poco para que la línea siga.
    // Con letras, la espalda usa los mismos huecos que el frente (en espejo): sus dos planos se ven uno a través del otro.
    if (a.letras && lado) { cob = 0; for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const i = y * W + x, v = a.hueco[y * W + W - 1 - x]; if (v >= 128) { cob++; if (!A[i]) for (let q = 0; q < 3; q++) I[i * 4 + q] = med[q] / (sa || 1); } I[i * 4 + 3] = v; } }
    else { // Se corta donde lo opaco cubre lo más parecido a la reja de bulto; un alambre, más delgado que un pixel, va un poco más grueso para que la línea siga
      const n = new Uint32Array(SS * SS + 2); for (const v of A) n[Math.round(v * SS * SS)]++; const de = a.alambre ? Math.min(sa / SS / SS * 1.6, sa / SS / SS + W * H * 0.08) : sa / SS / SS; let c = 0, t = 0.5, peor = 1e9; for (let u = SS * SS; u > 1; u--) { c += n[u]; const e = Math.abs(c - de) + (a.alambre ? 0 : W * H * 0.02 * Math.abs(u / SS / SS - 0.5)); if (e < peor) { peor = e; t = (u - 0.5) / SS / SS; } } for (let i = 0; i < W * H; i++) { const si = A[i] >= t; I[i * 4 + 3] = si ? Math.max(170, A[i] * 255) : Math.min(85, A[i] * 255); if (si) cob++; } }
    // Entre piedra y piedra se ve la mezcla: se cierra la junta (hasta 2 pixeles) con un tono más oscuro, y solo queda abierto lo que de verdad está abierto.
    if (a.piedra) { const op = Uint8Array.from({ length: W * H }, (_, i) => (I[i * 4 + 3] >= 128 ? 1 : 0)), busca = (i, x, paso, lim) => { for (let k = 1; k <= 3; k++) { if (k > lim) return -1; if (op[i + paso * k]) return i + paso * k; } return -1; }; for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const i = y * W + x; if (op[i]) continue; let p = busca(i, x, -1, x), q = busca(i, x, 1, W - 1 - x); if (p < 0 || q < 0 || q - p > 3) { p = busca(i, x, -W, y); q = busca(i, x, W, H - 1 - y); if (p < 0 || q < 0 || (q - p) / W > 3) continue; } for (let k = 0; k < 3; k++) I[i * 4 + k] = (I[p * 4 + k] + I[q * 4 + k]) * 0.38; I[i * 4 + 3] = 200; cob++; } }
    if (a.letras && !lado) a.hueco = Uint8Array.from({ length: W * H }, (_, i) => I[i * 4 + 3]);
    const cb = cob / W / H, hueco = cb >= 0.35 ? 96 : 0; for (let i = 0; i < W * H; i++) { if (I[i * 4 + 3] < 8) for (let q = 0; q < 3; q++) I[i * 4 + q] = med[q] / (sa || 1); if (I[i * 4 + 3] < hueco) I[i * 4 + 3] = hueco; } a.cob = cb; bruto += W * H; (a.tinta ??= [0, 0])[lado] = (med[0] + med[1] + med[2]) / (sa || 1);
    const PM = pp ? pp * Math.round((a.alambre ? 2 : MOD) * PU / pp) : MOD * PX; for (let x = 0; x < W; x += PM) {
      const an = Math.min(PM, W - x); if (an < 2) continue; const TOL = a.letras ? 5 : a.alambre ? 2.5 : a.piedra ? 5 : 9 /* una letra a medias no se cambia por barrotes lisos */, cla = `${H},${PX},${!!a.piedra},${a.letras && n[0] * SOLW[0] + n[2] * SOLW[2] > 0.05}`; let F = filas.get(cla), hit = null;
      const suma = (d, an_, i) => { let v = 0; for (let y = 0; y < H; y += 3) v += d[(y * an_ + i) * 4 + 3]; return v * 0.25; }, mia = Array.from({ length: an }, (_, k) => suma(I, W, x + k));     // suma de alfa por columna: descarta casi todo sin comparar pixeles
      if (F) { let peor = TOL; const pide = []; for (let x2 = 0; x2 + an <= F.w; x2++) { let e = 0; const top = TOL * an * H / 3; for (let k = 0; k < an && e <= top; k++) e += Math.abs(mia[k] - F.s[x2 + k]); if (e <= top) pide.push([e, x2]); } pide.sort((p, q) => p[0] - q[0]); if (pide.length > 300) pide.length = 300;
        for (const [e0, x2] of pide) { let e = 0; const top = peor * an * H / 3; if (e0 >= top || peor < TOL * 0.28) break; for (let y = 0; y < H && e <= top; y += 3) for (let k = 0; k < an; k++) { const p = (y * W + x + k) * 4, q = (y * F.cap + x2 + k) * 4; e += Math.abs(I[p + 3] - F.d[q + 3]) * 0.25 + (a.letras && I[p + 3] >= 128 !== F.d[q + 3] >= 128 ? 40 : 0) + (I[p + 3] > 90 && F.d[q + 3] > 90 ? (Math.abs(I[p] - F.d[q]) + Math.abs(I[p + 1] - F.d[q + 1]) + Math.abs(I[p + 2] - F.d[q + 2])) / (a.piedra ? 10 /* una piedra vale por otra; un hueco no */ : 3) : 0); } if (e < top) { peor = e / (an * H / 3); hit = x2; } } }
      if (hit == null) { if (!F) filas.set(cla, F = { H, w: 0, s: [], cap: 4096, d: new Uint8Array(4096 * H * 4) }); if (F.w + an > F.cap) { const cap = F.cap * 2, d = new Uint8Array(cap * H * 4); for (let y = 0; y < H; y++) d.set(F.d.subarray(y * F.cap * 4, (y * F.cap + F.w) * 4), y * cap * 4); F.cap = cap; F.d = d; } hit = F.w; for (let y = 0; y < H; y++) F.d.set(I.subarray((y * W + x) * 4, (y * W + x + an) * 4), (y * F.cap + F.w) * 4); F.s.push(...mia); F.w += an; neto += an * H; }
      if (a.letras && !lado) for (let y = 0; y < H; y++) for (let k = 0; k < an; k++) a.hueco[y * W + x + k] = F.d[(y * F.cap + hit + k) * 4 + 3];     // los huecos que de verdad quedaron guardados
      const e0 = x / PU, e1 = (x + an) / PU; modulos.push({ a, lado, s0: lado ? f1 - e1 : f0 + e0, s1: lado ? f1 - e0 : f0 + e1, F, x: hit, an, });
    }
  }
  // Cada fila se corta en tiras que caben en la hoja. Una tira empieza en el primer módulo sin sitio, así ninguno queda partido (dos tiras pueden repetir unos pixeles).
  const tiras = []; for (const F of filas.values()) { let us = modulos.filter((p) => p.F === F).sort((p, q) => p.x - q.x); while (us.length) { const ini = us[0].x, en = us.filter((p) => p.x + p.an <= ini + 382), fin = Math.max(...en.map((p) => p.x + p.an)), T = { F, ini, fin, w: fin - ini, h: F.H }; for (const p of en) p.tira = T; tiras.push(T); us = us.filter((p) => !p.tira); } }
  const mal = modulos.filter((p) => !p.tira); if (mal.length) throw new SinSitio(`${mal.length} módulos de reja sin tira`);
  return { modulos, tiras, bruto, neto, PX: PX0 };
}

// ── Acomodo ─────────────────────────────────────────────────────────────────────────────────────────────────────────────────────
/** piezas = [{ w, h, d (rgba), cuadro? }]. Las celdas de detalle van alineadas a su tamaño (sus mipmaps no se mezclan); lo demás, en estantes con orilla. */
export function acomodar(piezas, { ancho = 1024, altos = [512, 1024, 2048] } = {}) {
  let ultimo = 0;
  for (const alto of altos) {
    const libre = []; let Y = 0, X = 0; const cuadros = piezas.filter((p) => p.cuadro).sort((a, b) => b.w - a.w); let bien = true;
    for (let y = 0; y < alto; y += 256) for (let x = 0; x < ancho; x += 256) libre.push([x, y, 256]);
    for (const p of cuadros) { let k = libre.findIndex((l) => l[2] === p.w); while (k < 0) { k = libre.findIndex((l) => l[2] > p.w); if (k < 0) { bien = false; break; } const [x, y, s] = libre.splice(k, 1)[0], m = s / 2; libre.unshift([x, y, m], [x + m, y, m], [x, y + m, m], [x + m, y + m, m]); k = libre.findIndex((l) => l[2] === p.w); } if (!bien) break; const [x, y] = libre.splice(k, 1)[0]; p.X = x; p.Y = y; }
    if (!bien) { ultimo = Infinity; continue; }
    // Franjas libres: renglones de 128 px que las celdas no ocupan, y todo lo de abajo.
    const usado = new Set(cuadros.flatMap((p) => { const r = []; for (let y = p.Y; y < p.Y + p.h; y += 128) for (let x = p.X; x < p.X + p.w; x += 128) r.push(`${x},${y}`); return r; })), huecos = [];
    let fondo = Math.max(0, ...cuadros.map((p) => p.Y + p.h)); for (let y = 0; y < fondo; y += 128) { let ini = -1; for (let x = 0; x <= ancho; x += 128) { const u = x === ancho || usado.has(`${x},${y}`); if (!u && ini < 0) ini = x; if (u && ini >= 0) { huecos.push({ x: ini, y, w: x - ini, h: 128 }); ini = -1; } } }
    huecos.push({ x: 0, y: fondo, w: ancho, h: alto - fondo }); const est = []; let falta = 0;
    for (const p of piezas.filter((q) => !q.cuadro).sort((a, b) => b.h - a.h || b.w - a.w)) { const w = p.w + 2, h = p.h + 2; let e = est.filter((q) => q.h >= h && q.h <= h * 1.35 + 4 && q.x1 - q.x >= w).sort((a, b) => a.h - b.h)[0]; if (!e) { const q = huecos.find((k) => k.w >= w && k.h >= h); if (!q) { falta += w * h; continue; } est.push(e = { x: q.x, x1: q.x + q.w, y: q.y, h }); q.y += h; q.h -= h; } p.X = e.x + 1; p.Y = e.y + 1; e.x += w; }
    if (falta) { ultimo = falta; continue; }
    const img = new Uint8Array(ancho * alto * 4); for (let i = 0; i < ancho * alto; i++) { img[i * 4] = img[i * 4 + 1] = img[i * 4 + 2] = 128; }
    for (const p of piezas) { const o = p.cuadro ? 0 : 1; for (let y = -o; y < p.h + o; y++) for (let x = -o; x < p.w + o; x++) { const s = (Math.max(0, Math.min(p.h - 1, y)) * p.w + Math.max(0, Math.min(p.w - 1, x))) * 4, q = ((p.Y + y) * ancho + p.X + x) * 4; for (let k = 0; k < 4; k++) img[q + k] = p.d[s + k]; } const e = p.cuadro ? 0.5 : 0; p.u0 = (p.X + e) / ancho; p.u1 = (p.X + p.w - e) / ancho; p.v0 = (p.Y + e) / alto; p.v1 = (p.Y + p.h - e) / alto; }
    return { ancho, alto, img, uso: piezas.reduce((s, p) => s + p.w * p.h, 0) / ancho / alto };
  }
  throw new SinSitio(`La hoja de ${ancho}x${altos.at(-1)} no alcanza${ultimo < Infinity ? `: faltan ${ultimo} px` : ' para las celdas de detalle'}`);
}
/** PNG sin pérdida (para revisar) y webp (lo que leería el juego, con el alfa exacto). */
export function guardarHoja(H, base) {
  const png = base + '.p3d.png', webp = base + '.webp'; escribirPng(png, H.ancho, H.alto, H.img);
  execFileSync('python', ['-I', '-c', 'import sys;from PIL import Image;Image.open(sys.argv[1]).save(sys.argv[2],quality=85,method=6,exact=True,alpha_quality=100)', png, webp]); return { png, webp, bytes: fs.statSync(webp).size };
}
/** Decodifica las imágenes del GLB con Pillow (cualquier PNG o JPEG) y las guarda en la caché por su contenido. */
export function imagenGlb({ bytes }) {
  const h = crypto.createHash('sha1').update(bytes).digest('hex').slice(0, 16), png = path.join(SALIDA, 'imagenes', h + '.png');
  if (!fs.existsSync(png)) { fs.mkdirSync(path.dirname(png), { recursive: true }); execFileSync('python', ['-I', '-c', 'import sys,io;from PIL import Image;Image.open(io.BytesIO(sys.stdin.buffer.read())).convert("RGBA").save(sys.argv[1])', png], { input: bytes }); } const im = leerPng(png);
  const m = [0, 0, 0]; let s = 0, al = 0; for (let i = 0; i < im.w * im.h; i++) { const a = im.d[i * 4 + 3] / 255; al += a; s += a; for (let k = 0; k < 3; k++) m[k] += eotf(im.d[i * 4 + k]) * a; } return { ...im, clave: h, media: m.map((v) => v / (s || 1)), cobertura: al / (im.w * im.h) };
}
/** Achica una imagen de letrero a w x h; conserva el hueco. Con `luz` = { col, n, s } guarda ya el color que Salones enseña con esa luz: una tinta roja o verde no se aclara igual que un gris. */
export function achicar(im, [u0, v0, u1, v1], w, h, luz = null) {
  const d = new Uint8Array(w * h * 4), N = Math.max(1, Math.min(8, Math.ceil(Math.max((u1 - u0) * im.w / w, (v1 - v0) * im.h / h) * 1.5)));
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const m = [0, 0, 0, 0]; for (let j = 0; j < N; j++) for (let i = 0; i < N; i++) { const u = u0 + (u1 - u0) * (x + (i + 0.5) / N) / w, v = v0 + (v1 - v0) * (y + (j + 0.5) / N) / h, q = (Math.max(0, Math.min(im.h - 1, Math.floor(v * im.h))) * im.w + Math.max(0, Math.min(im.w - 1, Math.floor(u * im.w)))) * 4, a = im.d[q + 3]; for (let k = 0; k < 3; k++) m[k] += im.d[q + k] * a; m[3] += a; } const o = (y * w + x) * 4; for (let k = 0; k < 3; k++) d[o + k] = m[3] ? m[k] / m[3] : 128; if (luz && m[3]) { const c = tono([0, 1, 2].map((k) => Math.min(1, eotf(d[o + k]) * luz.col[k])), luz.n, luz.s); for (let k = 0; k < 3; k++) d[o + k] = Math.max(0, Math.min(255, c[k])); } d[o + 3] = m[3] / N / N; } return d;
}
