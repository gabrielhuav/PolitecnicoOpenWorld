// Modelos con la TERCERA textura (objetos.webp): árboles, plantas, puestos y lo que hay en banquetas y azoteas.
//   node kit_arte.mjs            -> WORLD3D/objetos.p3d
//   node kit_arte.mjs --previa   -> además, salida/arte_*.png con todos los modelos junto a una regla de 2 m
// Cada modelo usa SOLO celdas de `objetos` (celdas.json): el juego le pone una textura a todo el paquete. Base en y = 0, frente = +z.
// Las fuentes son vistas de frente: aquí se les da fondo, costados y espalda. Lo que choca de cada uno está en FORMAS (CalleViva.kt).
import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { CAPA, CELDA, Malla, W, compactar, cruz, dibujar, escribirKit, escribirPng, leerP3d, luzCara, norma, objetosDeP3d, resta } from './p3d.mjs';
import { luzMovil } from './kit_vehiculos.mjs';

const AQUI = path.dirname(fileURLToPath(import.meta.url)), MUNDO = path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D'), RUTA = path.join(MUNDO, 'objetos.p3d');
const luz = (n) => 0.5 * luzCara(n) + 0.5 * luzMovil(n);
const nueva = () => new Malla(0.004), cerrar = (P) => ({ malla: P });
const REC = { capa: CAPA.RECORTE }, LISO = 'piso_impermeabilizante_blanco';

/** Textura del juego sin pasar por PNG (Python con Pillow). */
export function leerWebp(ruta, entre = 1) {
  const py = 'import sys\nfrom PIL import Image\nim=Image.open(sys.argv[1]).convert("RGBA"); k=int(sys.argv[2])\nim=im if k==1 else im.reduce(k)\nsys.stdout.buffer.write(im.width.to_bytes(4,"little")+im.height.to_bytes(4,"little")+im.tobytes())';
  const b = execFileSync('python', ['-c', py, ruta, String(entre)], { maxBuffer: 1 << 28 });
  return { w: b.readUInt32LE(0), h: b.readUInt32LE(4), d: b.subarray(8) };
}
const ATLAS_OBJ = leerWebp(path.join(MUNDO, 'objetos.webp'));
/** Tramo opaco de la celda en la fila v que más cubre el centro ± ku: [centro, medio ancho]. Así un tronco o un tinaco no toma pixeles del hueco. */
function tramo(celda, v, ku) {
  const i = CELDA[celda], hoja = (i >> 4) % 8, x0 = ((hoja % 4) * 4 + (i & 3)) * 256, y = ((hoja >> 2) * 4 + ((i & 15) >> 2)) * 256 + Math.max(1, Math.min(254, Math.round(v * 256)));
  let a = 0, b = 0, d = -1, m = 0; const cubre = (p, q) => Math.min(q, 128 + ku * 256) - Math.max(p, 128 - ku * 256);
  for (let x = 0; x <= 256; x++) { const s = x < 256 && ATLAS_OBJ.d[(y * ATLAS_OBJ.w + x0 + x) * 4 + 3] > 127; if (s) { if (d < 0) d = x; } else if (d >= 0) { if (cubre(d, x) > m) { a = d; b = x; m = cubre(d, x); } d = -1; } }
  return b > a ? [(a + b) / 512, (b - a) / 512] : null;
}

/** Orillas arriba y abajo ([centro, medio ancho]) de un trapecio que cabe en la silueta entre v0 y v1: las raíces abren solo en la última fila. */
function silueta(celda, v0, v1, ku) {
  const F = [0, 0.25, 0.4, 0.55, 0.7, 0.85, 1].map((f) => [f, tramo(celda, v0 + (v1 - v0) * f, ku)]).filter(([, t]) => t && t[1] < ku * 2.4), k = ku * 0.94;
  if (!F.length) return [[0.5, k], [0.5, k]];
  // Tronco: una tira derecha que cabe en todas las filas (muchos se ladean); solo si no hay, el trapecio.
  if (ku < 0.5) { const l = Math.max(...F.map(([, [c, m]]) => c - m)), r = Math.min(...F.map(([, [c, m]]) => c + m)), m = Math.min(k, (r - l) / 2 * 0.94), c = (l + r) / 2; if (m > ku * 0.18) return [[c, m], [c, m]]; }
  const [c0, k0] = F[0][1], borde = (s) => { const a = c0 + s * Math.min(k0, k); return [a, s * Math.min(...F.filter(([f]) => f > 0).map(([f, [c, m]]) => s * (c + s * Math.min(m, k) - a * (1 - f)) / f), Infinity)]; };
  const [l0, l1] = borde(-1), [r0, r1] = borde(1), e = 0.95;
  return [[(l0 + r0) / 2, (r0 - l0) / 2 * e], Number.isFinite(l1 + r1) && r1 > l1 ? [(l1 + r1) / 2, (r1 - l1) / 2 * e] : [(l0 + r0) / 2, (r0 - l0) / 2 * e]];
}

/** Cuadro visto de frente (abajo-izq, abajo-der, arriba-der, arriba-izq) con la luz de su cara. */
const cuadro = (P, celda, uv, a, b, c, d, o = {}) => P.quad(a, b, c, d, { celda, uv, sombra: luz(norma(cruz(resta(b, a), resta(d, a)))), ...o });
const tria = (P, celda, uvs, a, b, c, o = {}) => P.tri(a, b, c, uvs, { celda, sombra: luz(norma(cruz(resta(b, a), resta(c, a)))), ...o });
/** Tarjeta vertical que mira a +z (s = 1) o a -z (s = -1), con la misma imagen por los dos lados. */
const cartel = (P, celda, [u0, v0, u1, v1], s, x, y, z, an, al, o = {}) => cuadro(P, celda, s > 0 ? [u0, v0, u1, v1] : [u1, v0, u0, v1], [x - s * an / 2, y, z], [x + s * an / 2, y, z], [x + s * an / 2, y + al, z], [x - s * an / 2, y + al, z], { ...REC, sombra: s > 0 ? 0.98 : 0.9, ...o });
/** Costado (s = 1 mira a +x): de z0 (atrás) a z1 (frente). */
const lado = (P, celda, uv, s, x, y0, y1, z0, z1, o = {}) => (s > 0 ? cuadro(P, celda, uv, [x, y0, z1], [x, y0, z0], [x, y1, z0], [x, y1, z1], o) : cuadro(P, celda, uv, [x, y0, z0], [x, y0, z1], [x, y1, z1], [x, y1, z0], o));
/** Tapa horizontal. */
const tapa = (P, celda, uv, x0, x1, y, z0, z1, o = {}) => cuadro(P, celda, uv, [x0, y, z1], [x1, y, z1], [x1, y, z0], [x0, y, z0], o);
/**
 * Tronco de cono: la foto es la vista de frente de algo redondo, así que cada arista toma la columna que le toca en esa vista
 * (el frente y la espalda usan la misma). El ancho sale del tramo opaco de cada fila; [ku] es el tope (en un tronco, para no tomar hojas).
 */
function redondo(P, celda, { x = 0, z = 0, y0, y1, r0, r1, v0, v1, n = 7, ku = 0.5, x1 = x, z1 = z, ...o }) {
  const [[ca, ka], [cb, kb]] = silueta(celda, v0, v1, ku);
  const A = (i, r, y, px, pz) => { const t = ((i + 0.5) / n) * 2 * Math.PI; return [px + Math.sin(t) * r, y, pz + Math.cos(t) * r]; }, S = (i) => Math.sin(((i + 0.5) / n) * 2 * Math.PI), U = (i) => cb + kb * S(i), T = (i) => ca + ka * S(i);
  for (let i = 0; i < n; i++) {
    const a = A(i, r0, y0, x, z), b = A(i + 1, r0, y0, x, z), s = luz(norma(cruz(resta(b, a), resta(A(i, r1, y1, x1, z1), a)))), p = { celda, sombra: s, ...o };
    if (r1 < 0.01) { P.tri(a, b, [x1, y1, z1], [[U(i), v1], [U(i + 1), v1], [ca, v0]], p); continue; }
    const c = A(i + 1, r1, y1, x1, z1), d = A(i, r1, y1, x1, z1);
    P.tri(a, b, c, [[U(i), v1], [U(i + 1), v1], [T(i + 1), v0]], p); P.tri(a, c, d, [[U(i), v1], [T(i + 1), v0], [T(i), v0]], p);
  }
}
/** Disco que mira arriba con un óvalo de la celda ([cu, cv] centro, [ku, kv] radios). */
function disco(P, celda, x, y, z, r, n, [cu, cv, ku, kv], o = {}) {
  const t = (i) => ((i + 0.5) / n) * 2 * Math.PI, A = (i) => [x + Math.sin(t(i)) * r, y, z + Math.cos(t(i)) * r], T = (i) => [cu + Math.sin(t(i)) * ku, cv + Math.cos(t(i)) * kv];
  for (let i = 0; i < n; i++) P.tri(A(i), A(i + 1), [x, y, z], [T(i), T(i + 1), [cu, cv]], { celda, sombra: 1.04, ...o });
}

// ── Árboles y plantas ────────────────────────────────────────────────────────
/** Tarjetas cruzadas con su base fija: solo la punta se mece con el viento. */
function cruzadas(P, celda, an, y0, y1, v0, v1, n, giro = 15) {
  for (let i = 0; i < n; i++) P.con({ yaw: (180 / n) * i + giro }, () => {
    const u = i % 2 ? [1, 0] : [0, 1], o = { celda, ...REC }, a = [-an / 2, y0, 0], b = [an / 2, y0, 0], c = [an / 2, y1, 0], d = [-an / 2, y1, 0];
    viento(P, () => { P.tri(a, b, c, [[u[0], v1], [u[1], v1], [u[1], v0]], { ...o, sombra: 1, ao: [0.8, 0.8, 1.02] }); P.tri(a, c, d, [[u[0], v1], [u[1], v0], [u[0], v0]], { ...o, sombra: 1, ao: [0.8, 1.02, 1.02] }); }, y0 + (y1 - y0) * 0.5);
  });
}
/** Lo que se dibuje dentro de [fn] por encima de [alto] se mece; lo de abajo queda quieto. */
function viento(P, fn, alto) {
  const antes = P._vert; P._vert = function (p, w, ...r) { return antes.call(this, p, p[1] > alto ? W.VAIVEN : w, ...r); };
  try { fn(); } finally { P._vert = antes; }
}
/** Copa vista desde arriba: gajos con triángulos de pura hoja [izq, der, base, punta x, punta y] de la celda. */
function domo(P, celda, y, r, alto, hojas, n = 8, sombra = 1) {
  const A = (i) => { const t = (i / n) * 2 * Math.PI; return [Math.sin(t) * r, y, Math.cos(t) * r]; };
  for (let i = 0; i < n; i++) { const [a, b, v, u, w] = hojas[i % hojas.length]; P.tri(A(i), A(i + 1), [0, y + alto, 0], [[a, v], [b, v], [u, w]], { celda, ...REC, w: W.VAIVEN, sombra, ao: [0.84, 0.84, 1.06] }); }
}
/**
 * Árbol entero: copa en tarjetas, un domo que la llena desde arriba y un tronco redondo con su propia corteza.
 * al = altura; prop = ancho/alto de la foto recortada; horca = fila de la celda donde empiezan las ramas;
 * troncos = [fila, medio ancho] medidos en la celda, de la tierra a la horca; hojas = gajos del domo; copa = [base, radio, alto] del domo
 * en fracción de la altura; baja = la copa cuelga más abajo que la horca (las tarjetas llegan al suelo por dentro del tronco).
 */
function arbol(celda, { al, prop, horca, troncos, hojas, copa, baja = false, n = 5, cartas = 3 }) {
  const P = nueva(), an = al * prop, corte = baja ? 1 : Math.min(1, horca + 0.03), Y = (v) => al * (1 - v);
  cruzadas(P, celda, an, Y(corte), al, 0, corte, cartas);
  const r = troncos.map(([v, k]) => [v, k * an * 1.12]);
  for (let i = 0; i + 1 < r.length; i++) redondo(P, celda, { y0: i ? Y(r[i][0]) : 0, y1: Y(r[i + 1][0]), r0: r[i][1], r1: r[i + 1][1], v0: r[i + 1][0], v1: Math.min(0.985, r[i][0]), n, ku: Math.max(troncos[i][1], troncos[i + 1][1]) });
  if (copa) domo(P, celda, copa[0] * al, copa[1] * an * 0.88, copa[2] * al, hojas);
  return { ...cerrar(P), datos: { tronco: +r[Math.min(1, r.length - 1)][1].toFixed(2) } };
}
/** Mata baja: tarjetas cruzadas y, si tiene cuerpo, su domo. */
function mata(celda, al, prop, n = 2, hojas, copa) {
  const P = nueva(), an = al * prop; cruzadas(P, celda, an, 0, al, 0, 1, n, 20);
  if (hojas) domo(P, celda, copa[0] * al, copa[1] * an * 0.85, copa[2] * al, hojas, 6);
  return cerrar(P);
}

// ── Puestos y cajas ──────────────────────────────────────────────────────────
/**
 * Puesto de lámina o lona: toldo que sale, costados, techo y mostrador por los dos lados (atiende a la banqueta y su espalda da al
 * arroyo: ahí también se ve qué vende). vt = fila donde acaba el toldo; techo = trozo de la foto sin huecos.
 */
function puesto(celda, { an, al, fondo, vt, sale = 0.42, techo = [0.08, 0.05, 0.92, vt * 0.62] }) {
  const P = nueva(), z = fondo / 2, x = an / 2, h = al * vt, yt = al - h * 0.72, c = Math.min(0.46, fondo / an);
  for (const s of [1, -1]) cartel(P, celda, [0, vt * 0.72, 1, 1], s, 0, 0, s * z, an, yt);
  cuadro(P, celda, [0, 0, 1, vt], [-x, al - h, z + sale], [x, al - h, z + sale], [x, al, z - 0.12], [-x, al, z - 0.12], { ...REC, sombra: 1.02 });
  cuadro(P, celda, techo, [-x, al, z - 0.12], [x, al, z - 0.12], [x, al - 0.1, -z], [-x, al - 0.1, -z]);
  for (const s of [1, -1]) {
    const u = s > 0 ? [1 - c, 1] : [0, c];
    lado(P, celda, [u[1], 0.02, u[0], 1], s, s * x, 0, al, -z, z, { ...REC, sombra: 0.88 });
    const t = [[s > 0 ? 0.86 : 0.14, vt * 0.7], [s > 0 ? 0.97 : 0.03, vt * 0.7], [0.5, 0.03]], a = [s * x, al - h, z + sale], b = [s * x, al - h * 1.02, z - 0.12], d = [s * x, al, z - 0.12];
    tria(P, celda, t, ...(s > 0 ? [a, b, d] : [b, a, d]));
  }
  cuadro(P, celda, [1, 0, 0, vt], [x, yt - h * 0.3, -z - 0.03], [-x, yt - h * 0.3, -z - 0.03], [-x, al - 0.08, -z - 0.03], [x, al - 0.08, -z - 0.03], { ...REC, sombra: 0.92 });
  return cerrar(P);
}
/** Carrito de dos vistas iguales (frente y espalda), caja con costados y toldo a dos aguas. toldo = filas [de, a]; caja = filas [de, a]. */
function carrito(celda, { an, al, fondo, toldo, caja, uc = [0.1, 0.36], xc = 0.41 }) {
  const P = nueva(), z = fondo / 2, Y = (v) => al * (1 - v), x = an * xc, y0 = Y(caja[1]), y1 = Y(caja[0]);
  for (const s of [1, -1]) { cartel(P, celda, [0, 0, 1, 1], s, 0, 0, s * z, an, al); lado(P, celda, [uc[0], caja[0] + 0.02, uc[1], caja[1]], s, s * x, y0, y1, -z, z); }
  tapa(P, celda, [uc[0], caja[0] + 0.02, uc[1], caja[0] + 0.08], -x, x, y1, -z, z, { sombra: 0.8 });
  const [a, b] = toldo, X = an * 0.49, ya = Y(b), yb = Y(a) + 0.12, f = z + 0.16;
  for (const s of [1, -1]) {
    const q = s > 0 ? [0, a, 1, b] : [1, a, 0, b]; cuadro(P, celda, q, [-s * X, ya, s * f], [s * X, ya, s * f], [s * X, yb, 0], [-s * X, yb, 0], { ...REC, sombra: s > 0 ? 1.02 : 0.94 });
    tria(P, celda, [[0.05, b - 0.02], [0.13, b - 0.02], [0.09, a + 0.02]], [s * X, ya + 0.04, s * f], [s * X, ya + 0.04, -s * f], [s * X, yb, 0]);
  }
  return cerrar(P);
}
/** Mueble de caja: frente con su foto; costados, espalda y tapa con trozos de la misma foto o de lámina de un [color]. yt = altura de la tapa. */
function mueble(P, celda, { x = 0, y = 0, z = 0, an, al, fondo, costado, espalda = costado, techo = costado, yt = al, xc = an / 2, prende = false, color, rejas }) {
  const f = fondo / 2, k = color ? LISO : celda, o = { color, ...(rejas ? REC : {}) };
  cartel(P, celda, [0, 0, 1, 1], 1, x, y, z + f, an, al, prende ? { w: W.ENCENDIDO, sombra: 1 } : {});
  if (espalda === 'igual') cartel(P, celda, [0, 0, 1, 1], -1, x, y, z - f, an, al); else cuadro(P, k, espalda, [x + xc, y + 0.03, z - f], [x - xc, y + 0.03, z - f], [x - xc, y + yt, z - f], [x + xc, y + yt, z - f], { ...o, sombra: 0.86 });
  for (const s of [1, -1]) lado(P, k, costado, s, x + s * xc, y + 0.03, y + yt, z - f, z + f, { ...o, sombra: 0.88 });
  tapa(P, k, techo, x - xc, x + xc, y + yt, z - f, z + f, { ...o, sombra: 1.02 });
}
const caja = (celda, o) => { const P = nueva(); mueble(P, celda, o); return cerrar(P); };
/**
 * Mueble que no es un cajón parejo (botes con tapa, buzón): los costados siguen la silueta de la foto, así no queda rendija con el frente.
 * p = [fila, medio ancho] de abajo a arriba; caras = trozo de la foto para el costado de cada tramo; espalda = trozos para la espalda
 * (sin ella se repite el frente).
 */
function torneado(celda, { an, al, fondo, p, caras, techo, espalda }) {
  const P = nueva(), f = fondo / 2, Q = p.map(([v, k]) => [k * an, al * (1 - v)]);
  Q[0][1] = 0;
  cartel(P, celda, [0, 0, 1, 1], 1, 0, 0, f, an, al);
  if (!espalda) cartel(P, celda, [0, 0, 1, 1], -1, 0, 0, -f, an, al);
  for (let i = 0; i + 1 < Q.length; i++) {
    const [x0, y0] = Q[i], [x1, y1] = Q[i + 1];
    cuadro(P, celda, caras[i], [x0, y0, f], [x0, y0, -f], [x1, y1, -f], [x1, y1, f], { sombra: 0.88 }); cuadro(P, celda, caras[i], [-x0, y0, -f], [-x0, y0, f], [-x1, y1, f], [-x1, y1, -f], { sombra: 0.88 });
    if (espalda) cuadro(P, celda, espalda[i], [x0, y0, -f], [-x0, y0, -f], [-x1, y1, -f], [x1, y1, -f], { sombra: 0.86 });
  }
  const [x, y] = Q[Q.length - 1]; tapa(P, celda, techo, -x, x, y, -f, f, { sombra: 1.02 });
  return cerrar(P);
}
/** Poste o pata de cuatro caras con el material liso entintado. */
function pata(P, x, z, y0, y1, r, color, celda = LISO) {
  for (const s of [1, -1]) { cuadro(P, celda, [0.2, 0.2, 0.3, 0.8], [x - s * r, y0, z + s * r], [x + s * r, y0, z + s * r], [x + s * r, y1, z + s * r], [x - s * r, y1, z + s * r], { color }); lado(P, celda, [0.2, 0.2, 0.3, 0.8], s, x + s * r, y0, y1, z - r, z + r, { color }); }
}
/** Tinaco sobre su base de block. */
function tinaco(celda) {
  const P = nueva(), n = 6, b = 0.56, h = 0.6;
  for (let k = 0; k < 4; k++) P.con({ yaw: k * 90 }, () => cuadro(P, 'piso_block_enjarre_medias', [0, 0.02, 0.5, 0.27], [-b, 0, b], [b, 0, b], [b, h, b], [-b, h, b], { sombra: [0.98, 0.9, 0.78, 0.86][k] }));
  tapa(P, 'piso_block_enjarre_medias', [0, 0, 0.5, 0.5], -b, b, h, -b, b);
  redondo(P, celda, { y0: h, y1: h + 0.98, r0: 0.54, r1: 0.55, v0: 0.3, v1: 0.97, n }); redondo(P, celda, { y0: h + 0.98, y1: h + 1.28, r0: 0.55, r1: 0.2, v0: 0.12, v1: 0.28, n });
  redondo(P, celda, { y0: h + 1.28, y1: h + 1.36, r0: 0.21, r1: 0, v0: 0.02, v1: 0.08, n });
  return cerrar(P);
}
/** Maceta redonda con su planta. */
function maceta(P, x, z, k) {
  P.con({ x, z, k }, () => {
    redondo(P, 'planta_maceta_barro_geranio', { y0: 0, y1: 0.34, r0: 0.17, r1: 0.25, v0: 0.6, v1: 0.985, n: 5 }); disco(P, 'piso_tierra_hojas', 0, 0.33, 0, 0.24, 5, [0.5, 0.5, 0.1, 0.1], { sombra: 0.6 });
    P.con({ y: 0.3 }, () => { for (const g of [20, 110]) P.con({ yaw: g }, () => cartel(P, 'planta_maceta_barro_geranio', [0, 0, 1, 0.6], 1, 0, 0, 0, 0.72, 0.5)); });
  });
}

// Medidas de los árboles: la foto recortada dice la proporción y el grueso del tronco (celdas_gpt/, tronco al centro).
const A = {
  aguacate: { al: 7.2, prop: 1.0, horca: 0.66, troncos: [[1, 0.036], [0.66, 0.028]], hojas: [[0.22, 0.62, 0.36, 0.42, 0.06], [0.58, 0.88, 0.42, 0.73, 0.12]], copa: [0.52, 0.42, 0.42] },
  ahuehuete: { al: 11, prop: 1.03, horca: 0.72, troncos: [[1, 0.15], [0.9, 0.11], [0.7, 0.07]], hojas: [[0.28, 0.68, 0.6, 0.48, 0.2], [0.52, 0.92, 0.42, 0.72, 0.12]], copa: [0.5, 0.42, 0.42], n: 7 },
  alamo: { al: 11, prop: 0.34, horca: 0.8, troncos: [[1, 0.07], [0.76, 0.055]], hojas: [[0.28, 0.68, 0.72, 0.48, 0.32], [0.46, 0.86, 0.6, 0.66, 0.2]], copa: [0.34, 0.44, 0.6] },
  casuarina: { al: 10.5, prop: 0.77, horca: 0.72, troncos: [[1, 0.032], [0.7, 0.024]], hojas: [[0.34, 0.64, 0.42, 0.49, 0.12], [0.34, 0.74, 0.36, 0.54, 0.06]], copa: [0.4, 0.36, 0.52], baja: true },
  cedro: { al: 9.5, prop: 1.03, horca: 0.74, troncos: [[1, 0.05], [0.72, 0.038]], hojas: [[0.34, 0.64, 0.66, 0.49, 0.26], [0.4, 0.8, 0.42, 0.6, 0.12]], copa: [0.36, 0.4, 0.58] },
  cipres: { al: 9, prop: 0.28, horca: 0.78, troncos: [[1, 0.1], [0.74, 0.065]], hojas: [[0.28, 0.68, 0.48, 0.48, 0.08], [0.34, 0.74, 0.48, 0.54, 0.08]], copa: [0.32, 0.42, 0.62] },
  colorin_flor: { al: 6.4, prop: 0.96, horca: 0.62, troncos: [[1, 0.048], [0.62, 0.035]], hojas: [[0.16, 0.56, 0.36, 0.36, 0.06], [0.52, 0.92, 0.36, 0.72, 0.06]], copa: [0.56, 0.4, 0.34] },
  eucalipto_alto: { al: 13, prop: 0.69, horca: 0.62, troncos: [[1, 0.042], [0.6, 0.033]], hojas: [[0.16, 0.56, 0.36, 0.36, 0.06], [0.4, 0.8, 0.36, 0.6, 0.06]], copa: [0.6, 0.38, 0.34] },
  ficus_alto: { al: 8.6, prop: 0.53, horca: 0.68, troncos: [[1, 0.06], [0.66, 0.038]], hojas: [[0.16, 0.56, 0.36, 0.36, 0.06], [0.34, 0.74, 0.36, 0.54, 0.06]], copa: [0.5, 0.42, 0.44] },
  ficus_podado: { celda: 'ficus_podado_redondo', al: 4.8, prop: 0.79, horca: 0.62, troncos: [[1, 0.05], [0.58, 0.032]], hojas: [[0.22, 0.62, 0.36, 0.42, 0.06], [0.52, 0.92, 0.36, 0.72, 0.06]], copa: [0.62, 0.47, 0.36] },
  fresno_joven: { al: 7, prop: 0.81, horca: 0.66, troncos: [[1, 0.034], [0.64, 0.022]], hojas: [[0.28, 0.68, 0.42, 0.48, 0.12], [0.64, 0.94, 0.36, 0.79, 0.06]], copa: [0.6, 0.36, 0.32], baja: true },
  hule: { celda: 'hule_grande', al: 9, prop: 1.03, horca: 0.74, troncos: [[1, 0.11], [0.88, 0.075], [0.72, 0.06]], hojas: [[0.28, 0.68, 0.48, 0.48, 0.08], [0.46, 0.86, 0.48, 0.66, 0.08]], copa: [0.46, 0.44, 0.46], n: 6 },
  jacaranda_flor: { al: 8.4, prop: 1.04, horca: 0.66, troncos: [[1, 0.052], [0.66, 0.042]], hojas: [[0.28, 0.68, 0.42, 0.48, 0.12], [0.34, 0.74, 0.48, 0.54, 0.08]], copa: [0.52, 0.42, 0.4] },
  jacaranda_verde: { celda: 'jacaranda_sin_flor', al: 8.2, prop: 1.04, horca: 0.62, troncos: [[1, 0.043], [0.64, 0.03]], hojas: [[0.1, 0.4, 0.36, 0.25, 0.06], [0.46, 0.86, 0.36, 0.66, 0.06]], copa: [0.52, 0.43, 0.4] },
  laurel: { celda: 'laurel_india', al: 8.8, prop: 1.04, horca: 0.68, troncos: [[1, 0.12], [0.88, 0.085], [0.68, 0.065]], hojas: [[0.16, 0.56, 0.48, 0.36, 0.08], [0.34, 0.74, 0.36, 0.54, 0.06]], copa: [0.5, 0.43, 0.42], n: 6 },
  liquidambar: { celda: 'liquidambar_otono', al: 8.6, prop: 0.82, horca: 0.78, troncos: [[1, 0.04], [0.74, 0.028]], hojas: [[0.16, 0.56, 0.6, 0.36, 0.2], [0.4, 0.8, 0.6, 0.6, 0.2]], copa: [0.34, 0.42, 0.6] },
  naranjo: { al: 4.4, prop: 0.96, horca: 0.7, troncos: [[1, 0.038], [0.68, 0.03]], hojas: [[0.28, 0.68, 0.54, 0.48, 0.14], [0.52, 0.92, 0.54, 0.72, 0.14]], copa: [0.44, 0.44, 0.48] },
  nispero: { al: 5.4, prop: 0.97, horca: 0.68, troncos: [[1, 0.036], [0.66, 0.028]], hojas: [[0.28, 0.68, 0.54, 0.48, 0.14], [0.34, 0.74, 0.48, 0.54, 0.08]], copa: [0.48, 0.43, 0.44] },
  yuca: { celda: 'palma_yuca', al: 5, prop: 0.89, horca: 0.66, troncos: [[1, 0.065], [0.64, 0.05]], hojas: [[0.28, 0.68, 0.36, 0.48, 0.06], [0.34, 0.74, 0.36, 0.54, 0.06]], copa: [0.6, 0.32, 0.36] },
  palma_canaria: { celda: 'palmera_canaria', al: 7.6, prop: 0.94, horca: 0.54, troncos: [[1, 0.07], [0.5, 0.05]], hojas: [[0.03, 0.34, 0.42, 0.5, 0.2], [0.66, 0.97, 0.42, 0.5, 0.2]], copa: [0.62, 0.42, 0.24] },
  washingtonia: { celda: 'palmera_washingtonia', al: 11, prop: 0.45, horca: 0.34, troncos: [[1, 0.062], [0.34, 0.042]], hojas: [[0.02, 0.3, 0.26, 0.5, 0.14], [0.7, 0.98, 0.26, 0.5, 0.14]], copa: [0.8, 0.42, 0.14] },
  pino: { al: 11, prop: 0.82, horca: 0.62, troncos: [[1, 0.05], [0.56, 0.038]], hojas: [[0.22, 0.62, 0.36, 0.42, 0.06], [0.58, 0.88, 0.36, 0.73, 0.06]], copa: [0.5, 0.4, 0.44] },
  pirul_grande: { al: 8, prop: 1.01, horca: 0.74, troncos: [[1, 0.044], [0.7, 0.032]], hojas: [[0.34, 0.64, 0.42, 0.49, 0.12], [0.52, 0.92, 0.36, 0.72, 0.06]], copa: [0.5, 0.42, 0.44], baja: true },
  platano: { al: 4.6, prop: 1.01, horca: 0.62, troncos: [[1, 0.044], [0.56, 0.04]], hojas: [[0.04, 0.36, 0.36, 0.5, 0.24], [0.64, 0.96, 0.36, 0.5, 0.24]], copa: [0.62, 0.42, 0.2] },
  sauce: { celda: 'sauce_lloron', al: 8.6, prop: 0.99, horca: 0.72, troncos: [[1, 0.06], [0.7, 0.038]], hojas: [[0.28, 0.68, 0.36, 0.48, 0.06], [0.52, 0.92, 0.42, 0.72, 0.12]], copa: [0.52, 0.42, 0.42], baja: true },
  tepozan: { al: 5.8, prop: 0.98, horca: 0.72, troncos: [[1, 0.03], [0.7, 0.026]], hojas: [[0.1, 0.5, 0.48, 0.3, 0.08], [0.4, 0.8, 0.42, 0.6, 0.12]], copa: [0.46, 0.43, 0.46] },
  trueno: { celda: 'trueno_podado', al: 4.4, prop: 0.93, horca: 0.58, troncos: [[1, 0.042], [0.56, 0.032]], hojas: [[0.22, 0.62, 0.48, 0.42, 0.08], [0.52, 0.92, 0.48, 0.72, 0.08]], copa: [0.6, 0.47, 0.36] },
};
const H2 = [[0.28, 0.68, 0.54, 0.48, 0.14], [0.34, 0.74, 0.48, 0.54, 0.08]];

export const MODELOS = {
  ...Object.fromEntries(Object.entries(A).map(([n, d]) => [`arbol_${n}`, () => arbol(`planta_${d.celda ?? n}`, d)])),
  arbusto_redondo: () => mata('planta_arbusto_redondo', 1.35, 1.02, 3, H2, [0.42, 0.42, 0.5]),
  arrayan: () => mata('planta_arrayan_recortado', 1.3, 0.91, 3, [[0.22, 0.62, 0.54, 0.42, 0.14], [0.46, 0.86, 0.48, 0.66, 0.08]], [0.5, 0.46, 0.46]),
  bugambilia_blanca: () => mata('planta_bugambilia_blanca', 2.6, 1.06, 3, H2, [0.5, 0.4, 0.42]),
  bugambilia_magenta: () => mata('planta_bugambilia_magenta', 2.8, 1.01, 3, H2, [0.48, 0.42, 0.46]),
  bugambilia_naranja: () => mata('planta_bugambilia_naranja', 2.5, 1.03, 3, H2, [0.48, 0.42, 0.44]),
  rosal: () => mata('planta_rosal', 1.15, 0.97, 3), hortensia: () => mata('planta_hortensia', 1.15, 1.02, 3, [[0.28, 0.68, 0.54, 0.48, 0.14], [0.46, 0.86, 0.6, 0.66, 0.2]], [0.42, 0.42, 0.5]),
  lavanda: () => mata('planta_lavanda', 0.95, 0.97, 3), agapando: () => mata('planta_agapando', 1.0, 1.03, 3), maguey_grande: () => mata('planta_maguey_grande', 1.6, 1.03, 3),
  nopal_tunas: () => mata('planta_nopal_tunas', 1.9, 0.94, 2), organo: () => mata('planta_organo', 3.2, 0.46, 3), pasto_seco_alto: () => mata('planta_pasto_alto_seco', 1.0, 1.07, 2), maleza: () => mata('planta_maleza_banqueta', 0.75, 1.29, 2),
  tocon() { const P = nueva(); redondo(P, 'planta_tronco_cortado', { y0: 0, y1: 0.22, r0: 0.46, r1: 0.34, v0: 0.6, v1: 0.95, n: 7 }); redondo(P, 'planta_tronco_cortado', { y0: 0.22, y1: 0.6, r0: 0.34, r1: 0.3, v0: 0.18, v1: 0.6, n: 7 }); disco(P, 'planta_tronco_cortado', 0, 0.6, 0, 0.3, 7, [0.55, 0.1, 0.22, 0.06]); return cerrar(P); },
  maceton() {
    const P = nueva(), c = 'planta_maceton_concreto', a = 0.52, b = 0.37, h = 0.56, z = 0.7;
    for (let k = 0; k < 4; k++) P.con({ yaw: k * 90 }, () => { const s = [0.98, 0.9, 0.8, 0.88][k], m = k % 2 ? z : 1, q = k % 2 ? 1 : z, o = { celda: c, sombra: s }, A0 = [-b * m, 0, b * q], B0 = [b * m, 0, b * q], C0 = [a * m, h, a * q], D0 = [-a * m, h, a * q]; P.tri(A0, B0, C0, [[0.19, 0.97], [0.81, 0.97], [0.95, 0.44]], o); P.tri(A0, C0, D0, [[0.19, 0.97], [0.95, 0.44], [0.05, 0.44]], o); });
    tapa(P, 'piso_tierra_hojas', [0, 0, 0.25, 0.18], -a, a, h - 0.02, -a * z, a * z, { sombra: 0.6 });
    for (const g of [18, 78, 138]) P.con({ y: h - 0.05, yaw: g }, () => cartel(P, c, [0.06, 0, 0.94, 0.385], 1, 0, 0, 0, 0.98, 0.42, { sombra: 1 }));
    return cerrar(P);
  },
  macetas_geranio() { const P = nueva(); maceta(P, -0.58, 0.02, 1.1); maceta(P, 0.02, -0.04, 1.3); maceta(P, 0.62, 0.03, 1); return cerrar(P); },

  puesto_tacos_rojo: () => puesto('obj_puesto_tacos_lamina_roja', { an: 2.35, al: 2.45, fondo: 1.2, vt: 0.22 }),
  puesto_tacos_blanco: () => puesto('obj_puesto_tacos_lamina_blanca', { an: 2.35, al: 2.4, fondo: 1.2, vt: 0.22 }),
  puesto_tortas: () => puesto('obj_puesto_tortas', { an: 2.25, al: 2.4, fondo: 1.2, vt: 0.2, techo: [0.1, 0.1, 0.9, 0.17] }),
  puesto_jugos: () => puesto('obj_puesto_jugos', { an: 2.2, al: 2.35, fondo: 1.15, vt: 0.22 }),
  puesto_dulces: () => puesto('obj_puesto_dulces', { an: 2.2, al: 2.25, fondo: 1.15, vt: 0.23 }),
  puesto_flores: () => puesto('obj_puesto_flores', { an: 2.3, al: 2.25, fondo: 1.15, vt: 0.24, techo: [0.12, 0.06, 0.88, 0.15] }),
  puesto_frutas: () => puesto('obj_puesto_frutas', { an: 2.5, al: 2.15, fondo: 1.25, vt: 0.27 }),
  puesto_fundas: () => puesto('obj_puesto_fundas_celular', { an: 2.2, al: 2.25, fondo: 1.1, vt: 0.22 }),
  puesto_juguetes: () => puesto('obj_puesto_juguetes', { an: 2.3, al: 2.25, fondo: 1.15, vt: 0.19 }),
  puesto_mascaras: () => puesto('obj_puesto_lucha_libre_mascaras', { an: 2.4, al: 2.35, fondo: 1.1, vt: 0.18 }),
  puesto_ropa: () => puesto('obj_puesto_ropa', { an: 2.7, al: 2.15, fondo: 1.2, vt: 0.18, techo: [0.22, 0.09, 0.78, 0.15] }),
  puesto_periodicos_cerrado: () => caja('obj_puesto_periodicos_cerrado', { an: 2.1, al: 2.3, fondo: 1.1, costado: [0.06, 0.2, 0.44, 0.91], espalda: 'igual', techo: [0.06, 0.02, 0.94, 0.1], yt: 2.2, xc: 1.0 }),
  carrito_elotes: () => carrito('obj_carrito_elotes', { an: 1.75, al: 2.15, fondo: 0.86, toldo: [0, 0.23], caja: [0.55, 0.83] }),
  carrito_camotes: () => carrito('obj_carrito_camotes', { an: 1.8, al: 2.2, fondo: 0.8, toldo: [0.13, 0.25], caja: [0.55, 0.76], uc: [0.14, 0.36] }),
  carrito_paletas: () => carrito('obj_carrito_helados', { an: 1.4, al: 1.95, fondo: 0.8, toldo: [0, 0.17], caja: [0.34, 0.82], uc: [0.11, 0.3] }),
  carrito_hot_dogs: () => carrito('obj_carrito_hot_dogs', { an: 1.8, al: 2.15, fondo: 0.9, toldo: [0, 0.2], caja: [0.53, 0.86] }),

  bote_gris() { const P = nueva(), c = 'obj_bote_basura_gris'; redondo(P, c, { y0: 0, y1: 0.76, r0: 0.25, r1: 0.28, v0: 0.2, v1: 0.975, n: 8 }); redondo(P, c, { y0: 0.76, y1: 0.87, r0: 0.3, r1: 0, v0: 0.08, v1: 0.18, n: 8 }); cartel(P, c, [0.33, 0, 0.68, 0.08], 1, 0, 0.85, 0, 0.2, 0.07); return cerrar(P); },
  bote_naranja: () => torneado('obj_bote_basura_naranja', { an: 0.66, al: 1.1, fondo: 0.7, p: [[1, 0.36], [0.2, 0.46], [0.02, 0.4]], caras: [[0.16, 0.2, 0.36, 0.9], [0.3, 0.03, 0.7, 0.19]], techo: [0.3, 0.03, 0.7, 0.12] }),
  contenedor_verde() {
    const P = nueva(), c = 'obj_contenedor_verde', an = 1.55, al = 1.3, f = 0.5, x = 0.75, y = al * 0.73;
    cartel(P, c, [0, 0.27, 1, 1], 1, 0, 0, f, an, y); cuadro(P, c, [0.045, 0.015, 0.955, 0.25], [-x, y, f + 0.03], [x, y, f + 0.03], [x, al, -f], [-x, al, -f]);
    cuadro(P, c, [0.9, 0.32, 0.1, 0.86], [x, 0.16, -f], [-x, 0.16, -f], [-x, al, -f], [x, al, -f], { sombra: 0.86 });
    for (const s of [1, -1]) { const u = [[0.06, 0.88], [0.36, 0.88], [0.36, 0.3], [0.06, 0.44]], k = [[s * x, 0.16, f], [s * x, 0.16, -f], [s * x, al, -f], [s * x, y, f]], t = (i, j, m) => { const q = s > 0 ? [i, j, m] : [i, m, j]; tria(P, c, q.map((w) => u[w]), ...q.map((w) => k[w]), { sombra: 0.88 }); }; t(0, 1, 2); t(0, 2, 3); }
    return cerrar(P);
  },
  contenedor_reciclaje: () => torneado('obj_contenedor_reciclaje', { an: 0.95, al: 1.2, fondo: 0.72, p: [[1, 0.44], [0.3, 0.46], [0.13, 0.43], [0.02, 0.33]], caras: [[0.06, 0.36, 0.28, 0.96], [0.26, 0.25, 0.74, 0.3], [0.3, 0.02, 0.7, 0.09]], techo: [0.3, 0.02, 0.7, 0.09] }),
  bolsas_basura() { const P = nueva(), c = 'obj_bolsas_basura'; for (const g of [8, 68, 128]) P.con({ yaw: g }, () => cartel(P, c, [0, 0, 1, 1], 1, 0, 0, 0, 1.1, 0.82, { sombra: 1 })); domo(P, c, 0.1, 0.44, 0.5, [[0.1, 0.42, 0.92, 0.26, 0.6], [0.6, 0.92, 0.92, 0.75, 0.55]], 6); return cerrar(P); },
  telefono_verde() {
    const P = nueva(), c = 'obj_caseta_telefonica', y = 1.02; mueble(P, c, { y, an: 0.62, al: 0.72, fondo: 0.34, costado: [0.1, 0.1, 0.5, 0.9], color: [36, 128, 116] });
    pata(P, 0, -0.06, 0, y + 0.03, 0.05, [70, 88, 84]); return cerrar(P);
  },
  buzon: () => torneado('obj_buzon', { an: 0.56, al: 1.15, fondo: 0.46, p: [[1, 0.36], [0.83, 0.34], [0.8, 0.46], [0.22, 0.45], [0.03, 0.22]], caras: [[0.3, 0.87, 0.7, 0.97], [0.2, 0.76, 0.8, 0.8], [0.12, 0.42, 0.22, 0.8], [0.25, 0.1, 0.75, 0.13]], techo: [0.3, 0.03, 0.7, 0.1] }),
  parquimetro: () => torneado('obj_parquimetro', { an: 0.52, al: 1.45, fondo: 0.34, p: [[1, 0.41], [0.1, 0.41], [0.07, 0.46], [0.02, 0.28]], caras: [[0.12, 0.62, 0.3, 0.92], [0.12, 0.05, 0.88, 0.08], [0.2, 0.04, 0.8, 0.07]], espalda: [[0.12, 0.62, 0.88, 0.92], [0.12, 0.05, 0.88, 0.08], [0.2, 0.04, 0.8, 0.07]], techo: [0.3, 0.03, 0.7, 0.06] }),
  banca_herreria() {
    const P = nueva(), c = 'obj_banca_herreria', an = 1.65, x = 0.8, s = 0.43;
    cuadro(P, c, [0, 0, 1, 0.62], [-an / 2, s - 0.02, -0.2], [an / 2, s - 0.02, -0.2], [an / 2, 1.0, -0.32], [-an / 2, 1.0, -0.32], { ...REC, sombra: 0.98 });
    tapa(P, c, [0.04, 0.57, 0.96, 0.68], -x, x, s, -0.22, 0.24, { sombra: 1.05 });
    for (const z of [0.2, -0.24]) cartel(P, c, [0, 0.66, 1, 1], 1, 0, 0, z, an, s - 0.02);
    for (const l of [1, -1]) lado(P, c, l > 0 ? [0, 0.42, 0.17, 0.98] : [0.17, 0.42, 0, 0.98], l, l * x, 0, 0.66, -0.24, 0.24, REC);
    return cerrar(P);
  },
  trafitambo() { const P = nueva(), c = 'obj_trafitambo', n = 7; redondo(P, c, { y0: 0, y1: 0.09, r0: 0.31, r1: 0.28, v0: 0.92, v1: 0.97, n }); redondo(P, c, { y0: 0.09, y1: 0.9, r0: 0.25, r1: 0.19, v0: 0.16, v1: 0.86, n }); disco(P, c, 0, 0.9, 0, 0.19, n, [0.5, 0.2, 0.2, 0.03]); cartel(P, c, [0.3, 0, 0.7, 0.14], 1, 0, 0.9, 0, 0.28, 0.12); return cerrar(P); },
  barrera_obra() { const P = nueva(), c = 'obj_barrera_obra'; for (const s of [1, -1]) cuadro(P, c, s > 0 ? [0, 0, 1, 1] : [1, 0, 0, 1], [-s * 0.62, 0, s * 0.24], [s * 0.62, 0, s * 0.24], [s * 0.62, 1.02, s * 0.03], [-s * 0.62, 1.02, s * 0.03], { ...REC, sombra: s > 0 ? 1 : 0.92 }); return cerrar(P); },
  ladrillos: () => caja('obj_monton_ladrillos', { an: 1.0, al: 0.8, fondo: 0.55, costado: [0.02, 0.3, 0.55, 0.97], espalda: 'igual', techo: [0.1, 0.45, 0.9, 0.9], yt: 0.68, xc: 0.47 }),
  tambo_azul() { const P = nueva(), c = 'obj_tambo_azul_agua', n = 7; redondo(P, c, { y0: 0, y1: 0.8, r0: 0.28, r1: 0.29, v0: 0.17, v1: 0.96, n }); redondo(P, c, { y0: 0.8, y1: 0.9, r0: 0.29, r1: 0, v0: 0.02, v1: 0.12, n }); return cerrar(P); },
  tinaco_negro: () => tinaco('obj_tinaco_negro'), tinaco_gris: () => tinaco('obj_tinaco_gris'),
  tanque_estacionario() {
    // Cilindro acostado: la foto da el costado largo; las puntas se cierran con sus orillas.
    const P = nueva(), c = 'obj_tanque_estacionario', an = 1.95, r = 0.35, y = 0.52, n = 8, X = an * 0.39;
    const G = (i) => (i / n) * 2 * Math.PI, V = (i) => 0.56 - 0.28 * Math.cos(G(i)), Q = (i, x, k = 1) => [x, y + Math.cos(G(i)) * r * k, -Math.sin(G(i)) * r * k];
    for (let i = 0; i < n; i++) {
      const a = Q(i, -X), b = Q(i, X), d = Q(i + 1, X), e = Q(i + 1, -X), s = luz(norma(cruz(resta(b, a), resta(e, a)))), o = { celda: c, sombra: s };
      P.tri(a, b, d, [[0.12, V(i)], [0.88, V(i)], [0.88, V(i + 1)]], o); P.tri(a, d, e, [[0.12, V(i)], [0.88, V(i + 1)], [0.12, V(i + 1)]], o);
      for (const l of [1, -1]) { const p = Q(i, l * X), q = Q(i + 1, l * X), t = [l * an / 2, y, 0], u = 0.5 + l * 0.38, w = 0.5 + l * 0.47; tria(P, c, l > 0 ? [[u, V(i)], [w, 0.56], [u, V(i + 1)]] : [[u, V(i + 1)], [w, 0.56], [u, V(i)]], ...(l > 0 ? [p, t, q] : [q, t, p])); }
    }
    cartel(P, c, [0.24, 0, 0.78, 0.3], 1, 0, y + r - 0.04, 0, 1.05, 0.33); for (const z of [0.2, -0.2]) cartel(P, c, [0.1, 0.82, 0.9, 1], 1, 0, 0, z, an * 0.8, 0.24);
    return cerrar(P);
  },
  cilindros_gas() {
    const P = nueva(), c = 'obj_cilindro_gas';
    for (const [x, z, k] of [[-0.22, 0, 1], [0.2, 0.05, 0.86]]) P.con({ x, z, k }, () => {
      redondo(P, c, { y0: 0, y1: 0.62, r0: 0.18, r1: 0.18, v0: 0.32, v1: 0.93, n: 6 }); redondo(P, c, { y0: 0.62, y1: 0.7, r0: 0.18, r1: 0.1, v0: 0.22, v1: 0.31, n: 6 });
      for (const g of [15, 105]) P.con({ yaw: g }, () => cartel(P, c, [0.16, 0, 0.84, 0.22], 1, 0, 0.68, 0, 0.24, 0.16));
    });
    return cerrar(P);
  },
  maquina_refrescos: () => caja('obj_maquina_refrescos', { an: 0.95, al: 1.85, fondo: 0.72, costado: [0.1, 0.1, 0.6, 0.9], color: [18, 152, 162], prende: true }),
  refrigerador_refrescos: () => caja('obj_refrigerador_refrescos_genericos', { an: 0.8, al: 1.95, fondo: 0.66, costado: [0.1, 0.1, 0.6, 0.9], color: [196, 34, 38], prende: true }),
  llantas_apiladas() { const P = nueva(), c = 'obj_llantas_apiladas'; redondo(P, c, { y0: 0, y1: 0.8, r0: 0.32, r1: 0.32, v0: 0.01, v1: 0.99, n: 8 }); disco(P, c, 0, 0.8, 0, 0.32, 8, [0.5, 0.12, 0.3, 0.06], { sombra: 0.8 }); disco(P, c, 0, 0.81, 0, 0.17, 6, [0.5, 0.235, 0.1, 0.01], { sombra: 0.35 }); return cerrar(P); },
  cajas_refresco: () => caja('obj_cajas_refresco_apiladas', { an: 0.86, al: 1.05, fondo: 0.42, costado: [0.01, 0.1, 0.49, 0.99], espalda: 'igual', techo: [0.03, 0.14, 0.47, 0.24], yt: 0.95, xc: 0.42 }),
  garrafones() { const P = nueva(), c = 'obj_garrafones_apilados', x = 0.5, z = 0.17; for (const s of [1, -1]) { cartel(P, c, [0, 0, 1, 1], s, 0, 0, s * z, x * 2, 1.12); lado(P, c, [0, 0, 0.36, 1], s, s * (x - 0.02), 0, 1.12, -z, z, REC); } return cerrar(P); },
  huacales_vacios: () => caja('obj_huacales_vacios', { an: 0.54, al: 0.92, fondo: 0.38, costado: [0.02, 0.01, 0.98, 0.99], espalda: 'igual', techo: [0.05, 0.04, 0.95, 0.22], xc: 0.26, rejas: true }),
  costales: () => caja('obj_costales', { an: 0.95, al: 0.78, fondo: 0.44, costado: [0.05, 0.3, 0.45, 0.97], espalda: 'igual', techo: [0.12, 0.12, 0.6, 0.3], yt: 0.68, xc: 0.42 }),
  cajas_carton: () => caja('obj_cajas_carton', { an: 0.95, al: 0.85, fondo: 0.46, costado: [0.02, 0.35, 0.52, 0.98], espalda: 'igual', techo: [0.05, 0.68, 0.95, 0.95], yt: 0.76, xc: 0.45 }),
  bafles_grandes() {
    // Pared de sonidero: tres por tres bafles con su cajón negro atrás.
    const P = nueva(), c = 'obj_bocina_sonidera_grande', b = 1.08, f = 0.42, x = b * 1.5, h = b * 3, neg = [0.1, 0.1, 0.9, 0.9], o = { color: [44, 43, 45] };
    for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) cartel(P, c, [0, 0, 1, 1], 1, (i - 1) * b, j * b, f, b, b, { capa: CAPA.SOLIDO });
    cuadro(P, LISO, neg, [x, 0, -f], [-x, 0, -f], [-x, h, -f], [x, h, -f], o); for (const s of [1, -1]) lado(P, LISO, neg, s, s * x, 0, h, -f, f, o); tapa(P, LISO, neg, -x, x, h, -f, f, o);
    return cerrar(P);
  },
};

/** Arma todos los modelos: { nombre: { malla, datos? } }. Falla si alguno usa una celda de otra textura. */
export function armar() {
  if (CELDA[LISO] >> 7 !== 2) throw new Error('celdas.json: `objetos` no es la tercera textura');
  const m = {};
  for (const [n, f] of Object.entries(MODELOS)) { m[n] = f(); m[n].datos = { tipo: 'arte', ...(m[n].datos ?? {}) }; }
  return m;
}

/** Lo sólido no recorta: avisa si algún triángulo sólido toma pixeles transparentes de su celda (saldrían como manchas). */
function revisar(atlas, kit) {
  const malos = {};
  for (const p of kit.json.modelos) for (const o of objetosDeP3d(kit, p)) {
    if (o.capa === CAPA.RECORTE) continue;
    for (let i = 0; i < o.idx.length; i += 3) {
      const T = [0, 1, 2].map((k) => { const v = o.idx[i + k] * 10; return [o.v[v + 4], o.v[v + 5]]; });
      let n = 0, h = 0;
      for (let a = 0; a <= 12; a++) for (let b = 0; b <= 12 - a; b++) {
        const f = a / 12, g = b / 12, e = 1 - f - g, x = Math.floor((T[0][0] * f + T[1][0] * g + T[2][0] * e) * atlas.w), y = Math.floor((T[0][1] * f + T[1][1] * g + T[2][1] * e) * atlas.h);
        n++; if (atlas.d[(Math.min(atlas.h - 1, y) * atlas.w + Math.min(atlas.w - 1, x)) * 4 + 3] < 128) h++;
      }
      if (h / n > 0.04) malos[p.n] = Math.max(malos[p.n] ?? 0, h / n);
    }
  }
  const l = Object.entries(malos); console.log(l.length ? `SÓLIDOS CON HUECOS: ${l.map(([n, q]) => `${n} ${(q * 100).toFixed(0)} %`).join(', ')}` : 'sólidos sin huecos');
}

/** Hojas de contacto: cada modelo de frente, de lado y desde arriba, junto a una regla de 2 m (franjas de 50 cm). */
function previa(atlas, kit) {
  const q = kit.json.modelos, S = 250, cols = 8, porHoja = 20;
  const regla = (alto) => { const m = new Malla(0.004); for (let i = 0; i < alto * 2; i++) m.caja(0, i * 0.5, 0, 0.06, 0.5, 0.06, { celda: LISO, color: i % 2 ? [230, 60, 40] : [255, 255, 255] }); return { v: m.v, idx: m.capas[CAPA.SOLIDO], capa: CAPA.SOLIDO }; };
  const suelo = () => { const m = new Malla(0.004); m.losetas([-16, 0, 16], [16, 0, 16], [-16, 0, -16], { celda: 'piso_banqueta_concreto_lavado', metros: 4, sombra: 1 }); return { v: m.v, idx: m.capas[CAPA.SOLIDO], capa: CAPA.SUELO }; };
  for (let h = 0; h * porHoja < q.length; h++) {
    const lote = q.slice(h * porHoja, (h + 1) * porHoja), filas = Math.ceil(lote.length * 2 / cols), im = new Uint8Array(cols * S * filas * S * 4).fill(255);
    lote.forEach((p, n) => [[28, 10], [200, 42]].forEach(([yaw, pit], k) => {
      const R = Math.max(p.max[1], p.max[0] - p.min[0], 1) * 0.62, a = yaw * Math.PI / 180, b = pit * Math.PI / 180, d = R / Math.tan(16 * Math.PI / 180) * 1.12, c = [0, p.max[1] / 2, 0], reg = regla(2);
      reg.v = reg.v.map((x, i) => (i % 10 === 0 ? x + p.max[0] + 0.25 : x));
      const r = dibujar({ objetos: [suelo(), reg, ...objetosDeP3d(kit, p)], cam: { ojo: [Math.sin(a) * Math.cos(b) * d, c[1] + Math.sin(b) * d, Math.cos(a) * Math.cos(b) * d], a: c, fov: 32 }, w: S, h: S, atlas });
      const i = n * 2 + k, x = (i % cols) * S, y = Math.floor(i / cols) * S; for (let j = 0; j < S; j++) im.set(r.d.subarray(j * S * 4, (j + 1) * S * 4), ((y + j) * cols * S + x) * 4);
    }));
    escribirPng(path.join(AQUI, 'salida', `arte_${h + 1}.png`), cols * S, filas * S, im); console.log(`  arte_${h + 1}.png: ${lote.map((p) => p.n).join(', ')}`);
  }
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const modelos = armar(), tmp = RUTA + '.tmp', T = Object.entries(modelos).map(([n, m]) => [n, m.malla.triangulos]), fuera = T.filter(([, t]) => t > 70);
  escribirKit(tmp, modelos); compactar(tmp); fs.renameSync(tmp, RUTA);
  console.log(`objetos.p3d ${(fs.statSync(RUTA).size / 1024).toFixed(1)} KB, ${T.length} modelos, ${T.reduce((s, t) => s + t[1], 0)} triángulos`);
  if (fuera.length) console.log('PASADOS DE PRESUPUESTO (70):', fuera.map((f) => f.join(' ')).join(', '));
  const kit = leerP3d(RUTA); revisar(ATLAS_OBJ, kit);
  if (process.argv.includes('--previa')) previa(ATLAS_OBJ, kit);
}
