// Árboles y matas con el arte de GPT. De Salones se respeta el lugar, la altura, dónde empieza la copa y su ancho; la imagen es la del juego:
// copa en tarjetas cruzadas con hojas recortadas, un domo que la llena desde arriba y un tronco redondo con su propia corteza.
// La especie sale del nombre, del color y de la forma. No hay nombres de campus.
import { palabras, pca, oetf } from './nucleo.mjs';

/** horca = fila de la foto donde acaba el tronco; vb = última fila con hojas; k = medio ancho del tronco en la foto; hojas = triángulos de pura hoja para el domo [izq, der, base, punta x, punta y]. */
export const ESPECIES = {
  fresno: { celda: 'fresno', horca: 0.76, vb: 0.74, k: 0.05, filas: [[0.97, 0.86], [0.845, 0.785]], cal: true, aclara: [0.77, 0.85, 1.5], hojas: [[0.28, 0.68, 0.5, 0.48, 0.15], [0.4, 0.8, 0.58, 0.62, 0.25]] },
  jacaranda: { celda: 'jacaranda', horca: 0.78, vb: 0.78, k: 0.05, hojas: [[0.3, 0.68, 0.5, 0.48, 0.2], [0.42, 0.8, 0.56, 0.62, 0.3]] },
  palmera: { celda: 'palmera', horca: 0.36, vb: 0.58, k: 0.035, hojas: null, cartas: 4 },
  eucalipto: { celda: 'planta_eucalipto_alto', horca: 0.6, vb: 0.66, k: 0.042, tinte: [0.84, 1, 0.8], filas: [[0.96, 0.87], [0.87, 0.78], [0.78, 0.69], [0.69, 0.61]], hojas: [[0.16, 0.56, 0.36, 0.36, 0.06], [0.4, 0.8, 0.36, 0.6, 0.06]] },
  ficus: { celda: 'planta_ficus_alto', horca: 0.66, vb: 0.68, k: 0.06, filas: [[0.96, 0.87], [0.87, 0.78], [0.78, 0.68]], tinte: [0.84, 1, 0.78], hojas: [[0.16, 0.56, 0.36, 0.36, 0.06], [0.34, 0.74, 0.36, 0.54, 0.06]] },
  cipres: { celda: 'planta_cipres', horca: 0.76, vb: 0.76, k: 0.08, hojas: [[0.28, 0.68, 0.48, 0.48, 0.08], [0.34, 0.74, 0.48, 0.54, 0.08]], cartas: 2 },
  colorin: { celda: 'planta_colorin_flor', horca: 0.6, vb: 0.62, k: 0.045, hojas: null },
  laurel: { celda: 'planta_laurel_india', horca: 0.66, vb: 0.68, k: 0.07, tinte: [0.84, 1, 0.78], hojas: [[0.16, 0.56, 0.48, 0.36, 0.08], [0.34, 0.74, 0.36, 0.54, 0.06]] },
  arbusto: { celda: 'planta_arbusto_redondo', mata: true, hojas: [[0.3, 0.7, 0.6, 0.5, 0.2], [0.35, 0.75, 0.65, 0.55, 0.25]] },
  bugambilia: { celda: 'planta_bugambilia_magenta', mata: true, hojas: null },
  lavanda: { celda: 'planta_lavanda', mata: true, hojas: null },
};
const azar = (x, z, s = 0) => { const h = Math.sin(x * 12.9898 + z * 78.233 + s * 37.719) * 43758.5453; return h - Math.floor(h); };

/** Separa de las piezas lo que se dibuja con arte. Devuelve { arboles, usadas }; lo que no está en `usadas` (setos largos) sigue siendo geometría. */
export function arbolar(comps, piso) {
  const arboles = [], usadas = new Set(), base = (c) => { let x = 0, z = 0, n = 0; for (let i = 0; i < c.T.length; i += 3) if (c.T[i + 1] < c.y0 + (c.y1 - c.y0) * 0.35) { x += c.T[i]; z += c.T[i + 2]; n++; } return [x / (n || 1), z / (n || 1)]; };
  const dice = (c, w) => palabras(c.p.ruta.slice(1).join(' ')).has(w), copas = [], troncos = [];
  for (const c of comps) {
    if (c.k === 'tronco' && c.y0 < piso + 1.4 && c.y1 - c.y0 > 1.4) { const [x, z] = base(c), ya = troncos.find((t) => Math.hypot(t.x - x, t.z - z) < 0.6); if (ya) { ya.p.push(c); ya.y0 = Math.min(ya.y0, c.y0); ya.y1 = Math.max(ya.y1, c.y1); } else troncos.push({ x, z, y0: c.y0, y1: c.y1, g: Math.min(c.d[1], c.d[2] * 1.3), p: [c], c: [] }); }
    else if (c.k === 'copa') { const bajo = c.y1 < piso + 2.3; if (bajo && (c.d[0] > c.d[1] * 2.1 || c.t <= 12)) continue; if (c.d[0] > 7 && c.y1 - c.y0 < 2) continue; copas.push(c); }
    else if (c.k === 'hoja' && c.y0 > piso + 2 && c.r < 6) copas.push(c);     // pencas de palmera
  }
  const G = new Map(), K = (x, z) => `${Math.floor(x / 6)},${Math.floor(z / 6)}`; for (const t of troncos) (G.get(K(t.x, t.z)) ?? G.set(K(t.x, t.z), []).get(K(t.x, t.z))).push(t);
  const cerca = (x, z, lim) => { let m = null, d = lim; const i = Math.floor(x / 6), j = Math.floor(z / 6); for (let a = -1; a < 2; a++) for (let b = -1; b < 2; b++) for (const t of G.get(`${i + a},${j + b}`) ?? []) { const e = Math.hypot(t.x - x, t.z - z); if (e < d) { d = e; m = t; } } return m; };
  // Primero una copa para cada tronco (las parejas más juntas ganan): en un bosque cerrado ningún tronco se queda pelón. Las demás van al más cercano.
  const pares = []; for (const c of copas) if (c.y1 > piso + 2.3) { const i = Math.floor(c.x / 6), j = Math.floor(c.z / 6), lim = Math.max(2.2, Math.min(5.5, c.r * 0.95)); for (let q = -1; q < 2; q++) for (let b = -1; b < 2; b++) for (const t of G.get(`${i + q},${j + b}`) ?? []) { const d = Math.hypot(t.x - c.x, t.z - c.z); if (d < lim) pares.push([d, t, c]); } } pares.sort((p, q) => p[0] - q[0]); const dada = new Set(); for (const [, t, c] of pares) if (!t.c.length && !dada.has(c)) { t.c.push(c); dada.add(c); }
  const solas = []; for (const c of copas) { if (dada.has(c)) continue; const alta = c.y1 > piso + 2.3, t = alta ? cerca(c.x, c.z, Math.max(2.2, Math.min(5.5, c.r * 0.95))) : null; if (t) t.c.push(c); else if (c.k === 'copa') solas.push(c); }
  for (const c of comps) if (c.k === 'tronco' && c.y0 >= piso + 1.4) { const t = cerca(c.x, c.z, 4); if (t?.c.length) t.p.push(c); }     // ramas
  const medidas = (l) => { let y0 = 1e9, y1 = -1e9, a = [1e9, 1e9], b = [-1e9, -1e9]; for (const c of l) { y0 = Math.min(y0, c.y0); y1 = Math.max(y1, c.y1); for (let i = 0; i < c.T.length; i += 3) for (const [q, k] of [[0, 0], [1, 2]]) { a[q] = Math.min(a[q], c.T[i + k]); b[q] = Math.max(b[q], c.T[i + k]); } } const col = [0, 0, 0]; let s = 0; for (const c of l) { s += c.ar; for (let k = 0; k < 3; k++) col[k] += c.col[k] * c.ar; } return { y0, y1, w: (b[0] - a[0] + b[1] - a[1]) / 2, x: (a[0] + b[0]) / 2, z: (a[1] + b[1]) / 2, col: col.map((v) => oetf(Math.min(1, v / s))) }; };
  const lila = (c) => c[2] > c[1] * 1.08 && c[2] >= c[0] * 0.95, rojo = (c) => c[0] > c[1] * 1.35;
  const especie = (l, m, alto, h) => {
    if (l.some((c) => dice(c, 'palmera') || dice(c, 'palmeras') || dice(c, 'pencas')) || l.every((c) => c.k === 'hoja')) return 'palmera';
    if (l.some((c) => dice(c, 'jacaranda')) || l.filter((c) => lila(c.col.map((v) => oetf(v)))).length * 2 > l.length) return 'jacaranda';
    if (l.some((c) => dice(c, 'colorin')) || rojo(m.col)) return 'colorin'; if (alto / m.w > 2.3 || (m.y1 - m.y0) / m.w > 1.8) return 'cipres'; if (l.some((c) => dice(c, 'fresno'))) return 'fresno';
    const g = m.col[1], f = alto / m.w; if (f > 1.25) return h < 0.58 ? 'fresno' : g < 92 || h > 0.78 ? 'ficus' : 'eucalipto'; return h < 0.72 ? 'fresno' : 'ficus';
  };
  for (const t of troncos) { if (!t.c.length) continue; const m = medidas(t.c), h = azar(t.x, t.z), e = especie(t.c, m, m.y1 - t.y0, h); if (e === 'palmera') { m.y0 = Math.min(m.y0, m.y1 - m.w * 0.62); m.y1 += m.w * 0.12; } for (const c of [...t.p, ...t.c]) usadas.add(c); arboles.push({ e, x: t.x, z: t.z, cx: t.x + Math.max(-1.2, Math.min(1.2, m.x - t.x)), cz: t.z + Math.max(-1.2, Math.min(1.2, m.z - t.z)), y: t.y0, y0: Math.max(m.y0, t.y0 + 0.4), y1: m.y1, w: m.w, r: Math.max(0.09, Math.min(0.36, t.g / 2)), h, tronco: t.y0 < piso + 0.8 && t.y1 > piso + 0.9 }); }
  // Copas sin tronco: la más grande de cada montón junta a las que tiene encima o pegadas.
  solas.sort((a, b) => b.r - a.r); const S = new Map(), ks = (c) => `${Math.floor(c.x / 4)},${Math.floor(c.z / 4)}`, ya = new Set(); for (const c of solas) (S.get(ks(c)) ?? S.set(ks(c), []).get(ks(c))).push(c);
  for (const c of solas) { if (ya.has(c)) continue; const l = [c]; ya.add(c); const i = Math.floor(c.x / 4), j = Math.floor(c.z / 4); for (let a = -1; a < 2; a++) for (let b = -1; b < 2; b++) for (const e of S.get(`${i + a},${j + b}`) ?? []) if (!ya.has(e) && Math.hypot(e.x - c.x, e.z - c.z) < c.r * 0.6 && e.y0 < c.y1 + 1.5 && e.y1 > c.y0 - 1.5) { ya.add(e); l.push(e); }
    const m = medidas(l), h = azar(m.x, m.z), alto = m.y1 - m.y0, en = m.y0 < piso + 1.2 ? Math.min(m.y0, piso + 1.2) : piso; for (const q of l) usadas.add(q);
    if (m.y1 > piso + 3 && alto > 1.6) { const e = especie(l, m, m.y1 - en, h); arboles.push({ e, x: m.x, z: m.z, cx: m.x, cz: m.z, y: en, y0: m.y0 > en + 0.5 ? m.y0 : en + 0.25, y1: m.y1, w: m.w, r: Math.max(0.08, m.w * 0.03), h, tronco: false }); }
    else { const flor = l.some((q) => { const o = q.col.map((v) => oetf(v)); return o[0] > o[1] * 1.6; }); arboles.push({ e: flor ? 'bugambilia' : lila(m.col) ? 'lavanda' : 'arbusto', x: m.x, z: m.z, cx: m.x, cz: m.z, y: m.y0 - 0.05, y0: m.y0 - 0.05, y1: m.y1 + alto * 0.08, w: m.w * 1.12, r: 0, h, tronco: false }); } }
  return { arboles, usadas };
}

/** Tira derecha del tronco que es opaca en todas las filas v0..v1 de la celda: [centro, medio ancho]. */
export function tira(S, v0, v1, k) { let l = 0, r = 1; for (let i = 0; i <= 8; i++) { const y = Math.min(S.h - 2, Math.round((v0 + (v1 - v0) * i / 8) * S.h)), op = (x) => S.d[(y * S.w + x) * 4 + 3] > 140; let m = S.w >> 1; for (let q = 0; q < S.w * 0.12 && !op(m); q++) m = (S.w >> 1) + (q & 1 ? -1 : 1) * (q >> 1); if (!op(m)) continue; let a = m, b = m; while (a > 0 && op(a - 1)) a--; while (b < S.w - 1 && op(b + 1)) b++; l = Math.max(l, a / S.w); r = Math.min(r, (b + 1) / S.w); } const c = (l + r) / 2, m = Math.min(k, (r - l) / 2 * 0.9); return m > 0.008 ? [c, m] : [0.5, k * 0.6]; }

/** Dibuja un árbol. pon(capa, [[x, y, z, u, v, luz] x 3], mece) recibe u y v de la celda en 0..1. */
export function dibujarArbol(a, S, pon) {
  const E = ESPECIES[a.e], luz = 0.9 + 0.1 * a.h, giro = a.h * Math.PI, R = a.w / 2 * 1.06, n = E.cartas ?? (E.mata ? 2 : 3), vb = E.vb ?? 1, Y = (v) => a.y1 - v / vb * (a.y1 - a.y0), yb = a.y0, medio = (yb + a.y1) / 2;
  for (let i = 0; i < n; i++) { const t = giro + Math.PI / n * i, c = Math.cos(t) * R, s = Math.sin(t) * R, [u0, u1] = i % 2 ? [1, 0] : [0, 1], A = [a.cx - c, yb, a.cz - s, u0, vb, 0.8 * luz], B = [a.cx + c, yb, a.cz + s, u1, vb, 0.8 * luz], C = [a.cx + c, a.y1, a.cz + s, u1, 0, luz], D = [a.cx - c, a.y1, a.cz - s, u0, 0, luz]; pon('hoja', [A, B, C], medio); pon('hoja', [A, C, D], medio); }
  if (E.hojas) { const m = E.mata ? 5 : a.w < 3 ? 5 : 7, al = a.y1 - a.y0, y = a.y0 + al * 0.42, r = R * 0.84, P = (i) => [a.cx + Math.sin(i / m * 2 * Math.PI + giro) * r, y, a.cz + Math.cos(i / m * 2 * Math.PI + giro) * r]; for (let i = 0; i < m; i++) { const [q, w, v, x, z] = E.hojas[i % E.hojas.length]; pon('hoja', [[...P(i), q, v, 0.82 * luz], [...P(i + 1), w, v, 0.82 * luz], [a.cx, a.y0 + al * 0.95, a.cz, x, z, luz]], -1e9); } }
  if (E.mata) return; const top = Math.max(a.y + 0.3, Y(E.horca) + 0.1), m = a.r > 0.2 ? 6 : 5, filas = E.filas ?? [[0.97, E.horca + 0.01]], T = (i, r, x, z, y, v, [c, k]) => { const t = i / m * 2 * Math.PI; return [x + Math.sin(t) * r, y, z + Math.cos(t) * r, c + Math.sin(t) * k, v, [Math.sin(t), 0, Math.cos(t)]]; }, mx = a.x + (a.cx - a.x) * 0.7, mz = a.z + (a.cz - a.z) * 0.7;
  // Con dos tramos, el de abajo es la parte encalada: mide 1.3 m aunque el árbol sea muy alto.
  const Y0 = a.y - 0.05, corte = Y0 + Math.min(1.35, (top - Y0) * 0.45), tr = E.cal ? [[Y0, corte, filas[0]], [corte, top, filas[1]]] : filas.map((f, i) => [Y0 + (top - Y0) * i / filas.length, Y0 + (top - Y0) * (i + 1) / filas.length, f]), L = (y) => (y - Y0) / (top - Y0);
  for (const [ya, yb_, [va, vb_]] of tr) { const ck = tira(S, vb_, va, E.k), ra = a.r * (1.12 - 0.37 * L(ya)), rb = a.r * (1.12 - 0.37 * L(yb_)), P = (i, r, y, v) => T(i, r, a.x + (mx - a.x) * L(y), a.z + (mz - a.z) * L(y), y, v, ck); for (let i = 0; i < m; i++) { const p = P(i, ra, ya, va), q = P(i + 1, ra, ya, va), s = P(i + 1, rb, yb_, vb_), w = P(i, rb, yb_, vb_); pon('tronco', [p, q, s]); pon('tronco', [p, s, w]); } }
}
