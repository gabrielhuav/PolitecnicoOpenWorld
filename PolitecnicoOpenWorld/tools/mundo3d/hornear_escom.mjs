// Hornea el campus de la ESCOM (el GLB del mapa propio de Salones IPN) a WORLD3D/escom.p3d.
//   node hornear_escom.mjs --fuente <carpeta campus-escom de Salones-IPN>
// El modelo ya viene unido por zona y material (Z23_concreto_c3c1b8): aquí se separa en piezas sueltas, se quita lo diminuto,
// se cambia lo redondo por cajas y lo repetido (árboles, reja, coches) por lo que ya sabe dibujar el juego.
// Marcos: MODELO (x = este, z = sur, metros) -> MUNDO por la georreferencia. El nivel de andar del modelo es 0.30 y aquí 0.12.
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { fileURLToPath } from 'node:url';
import { ponerPuertas } from './puertas.mjs';
import { CAPA, W, Malla, uvCelda, escribirMundo, leerPng, compactar } from './p3d.mjs';

const AQUI = path.dirname(fileURLToPath(import.meta.url)), args = process.argv.slice(2), FUENTE = args[args.indexOf('--fuente') + 1];
if (!args.includes('--fuente') || !FUENTE) throw new Error('Falta --fuente <carpeta campus-escom>');
const SALIDA = path.join(AQUI, '../../app/src/main/assets/WORLD3D/escom.p3d');
const NIVEL = 0.12, BAJA = 0.18, ZONA = 48, PASO = 0.5;
const geo = JSON.parse(fs.readFileSync(path.join(FUENTE, 'georreferencia.json'))), campus = JSON.parse(fs.readFileSync(path.join(FUENTE, 'campus_editado.json')));
const [LAT0, LON0] = geo.calibracion.origen, M_LAT = 111320, M_LON = 111320 * Math.cos(LAT0 * Math.PI / 180), E = geo.calibracion.encuadre;
const aMundo = (x, z) => {
  const u = (x - E.xMin) / (E.xMax - E.xMin), v = (z - E.zMin) / (E.zMax - E.zMin), A = geo.superiorIzquierda, B = geo.superiorDerecha, C = geo.inferiorIzquierda;
  return [(A[1] + u * (B[1] - A[1]) + v * (C[1] - A[1]) - LON0) * M_LON, -(A[0] + u * (B[0] - A[0]) + v * (C[0] - A[0]) - LAT0) * M_LAT];
};
const croquis = (p) => aMundo(p[0] - 895, p[1] - 390); // campus_editado.json usa este origen
const hash = (x, z) => { const s = Math.sin(x * 12.9898 + z * 78.233) * 43758.5453; return s - Math.floor(s); };

// ── Lectura: triángulos por nodo, ya en el mundo ────────────────────────────
const b = fs.readFileSync(path.join(FUENTE, 'ESCOM_IPN_sin_marca.glb')), jl = b.readUInt32LE(12), G = JSON.parse(b.toString('utf8', 20, 20 + jl)), bin = b.subarray(28 + jl);
const leer = (i) => {
  const a = G.accessors[i], v = G.bufferViews[a.bufferView], n = { SCALAR: 1, VEC2: 2, VEC3: 3, VEC4: 4 }[a.type], t = { 5121: 1, 5123: 2, 5125: 4, 5126: 4 }[a.componentType];
  const o = new Float64Array(a.count * n), ini = (v.byteOffset ?? 0) + (a.byteOffset ?? 0), paso = v.byteStride ?? n * t;
  for (let k = 0; k < a.count; k++) for (let c = 0; c < n; c++) { const p = ini + k * paso + c * t; o[k * n + c] = t === 4 ? (a.componentType === 5126 ? bin.readFloatLE(p) : bin.readUInt32LE(p)) : t === 2 ? bin.readUInt16LE(p) : bin[p]; }
  return o;
};
const mul = (a, c) => { const o = new Array(16).fill(0); for (let i = 0; i < 4; i++) for (let r = 0; r < 4; r++) for (let k = 0; k < 4; k++) o[i * 4 + r] += a[k * 4 + r] * c[i * 4 + k]; return o; };
const local = (n) => {
  if (n.matrix) return n.matrix;
  const t = n.translation ?? [0, 0, 0], [x, y, z, w] = n.rotation ?? [0, 0, 0, 1], s = n.scale ?? [1, 1, 1];
  return [(1 - 2 * (y * y + z * z)) * s[0], 2 * (x * y + z * w) * s[0], 2 * (x * z - y * w) * s[0], 0, 2 * (x * y - z * w) * s[1], (1 - 2 * (x * x + z * z)) * s[1], 2 * (y * z + x * w) * s[1], 0,
    2 * (x * z + y * w) * s[2], 2 * (y * z - x * w) * s[2], (1 - 2 * (x * x + y * y)) * s[2], 0, t[0], t[1], t[2], 1];
};
const srgb = (v) => Math.round(255 * (v <= 0.0031308 ? v * 12.92 : 1.055 * v ** (1 / 2.4) - 0.055));
/** [{ grupo, nombre, mat, color, t: [[a, b, c], …] }] */
const nodos = [];
const recorrer = (i, m, grupo, prof) => {
  const n = G.nodes[i], M = mul(m, local(n)), g = prof === 1 ? (n.name ?? '?') : grupo;
  if (n.mesh != null) for (const p of G.meshes[n.mesh].primitives) {
    const P = leer(p.attributes.POSITION), I = p.indices != null ? leer(p.indices) : Float64Array.from({ length: P.length / 3 }, (_, k) => k), mt = G.materials[p.material] ?? {}, c = mt.pbrMetallicRoughness?.baseColorFactor ?? [1, 1, 1];
    const q = []; for (let k = 0; k < P.length; k += 3) { const x = P[k], y = P[k + 1], z = P[k + 2], X = M[0] * x + M[4] * y + M[8] * z + M[12], Y = M[1] * x + M[5] * y + M[9] * z + M[13], Z = M[2] * x + M[6] * y + M[10] * z + M[14], w = aMundo(X, Z); q.push([w[0], Y - BAJA, w[1]]); }
    const t = []; for (let k = 0; k + 2 < I.length; k += 3) t.push([q[I[k]], q[I[k + 1]], q[I[k + 2]]]);
    const conImagen = !!mt.pbrMetallicRoughness?.baseColorTexture;
    nodos.push({ grupo: g, nombre: n.name ?? '', mat: (n.name?.match(/^Z\d+_([a-z]+)_/) ?? mt.name?.match(/^([a-z]+)_/) ?? [])[1] ?? '', color: c.slice(0, 3).map(srgb), conImagen, t });
  }
  for (const h of n.children ?? []) recorrer(h, M, g, prof + 1);
};
for (const r of G.scenes[0].nodes) recorrer(r, [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1], '', 0);

// ── Geometría de apoyo ──────────────────────────────────────────────────────
const limites = (t) => { const a = [1e9, 1e9, 1e9], c = [-1e9, -1e9, -1e9]; for (const f of t) for (const p of f) for (let k = 0; k < 3; k++) { a[k] = Math.min(a[k], p[k]); c[k] = Math.max(c[k], p[k]); } return [a, c]; };
const normal = ([a, p, c]) => { const u = [p[0] - a[0], p[1] - a[1], p[2] - a[2]], v = [c[0] - a[0], c[1] - a[1], c[2] - a[2]], n = [u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]], l = Math.hypot(...n) || 1; return [n[0] / l, n[1] / l, n[2] / l, l / 2]; };
/** Piezas sueltas: triángulos que comparten vértices (soldados a 1 cm). */
function piezas(t) {
  const id = new Map(), padre = [], raiz = (i) => { while (padre[i] !== i) i = padre[i] = padre[padre[i]]; return i; };
  const v = t.map((f) => f.map((p) => { const k = p.map((x) => Math.round(x * 100)).join(); if (!id.has(k)) { id.set(k, padre.length); padre.push(padre.length); } return id.get(k); }));
  for (const [a, p, c] of v) { padre[raiz(a)] = raiz(p); padre[raiz(p)] = raiz(c); }
  const g = new Map(); t.forEach((f, i) => { const r = raiz(v[i][0]); (g.get(r) ?? g.set(r, []).get(r)).push(f); });
  return [...g.values()];
}
/** Agrupa en planta lo que quede a menos de [d] metros (un coche o una copa vienen en varias piezas). */
function grupos(t, d) {
  const celdas = new Map(); for (const f of t) for (const p of f) { const k = `${Math.floor(p[0] / d)},${Math.floor(p[2] / d)}`; (celdas.get(k) ?? celdas.set(k, []).get(k)).push(p); }
  const visto = new Set(), r = [];
  for (const k of celdas.keys()) {
    if (visto.has(k)) continue; visto.add(k); const cola = [k], pts = [];
    while (cola.length) { const q = cola.pop(); pts.push(...celdas.get(q)); const [i, j] = q.split(',').map(Number); for (let x = -1; x < 2; x++) for (let z = -1; z < 2; z++) { const n = `${i + x},${j + z}`; if (celdas.has(n) && !visto.has(n)) { visto.add(n); cola.push(n); } } }
    r.push(pts);
  }
  return r;
}
const enPoli = (x, z, p) => { let s = false; for (let i = 0, j = p.length - 1; i < p.length; j = i++) if ((p[i][1] > z) !== (p[j][1] > z) && x < (p[j][0] - p[i][0]) * (z - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) s = !s; return s; };

// ── Salida por zonas ────────────────────────────────────────────────────────
const zonas = new Map();
const zona = (x, z) => { const i = Math.floor(x / ZONA), j = Math.floor(z / ZONA), k = `${i},${j}`; if (!zonas.has(k)) zonas.set(k, { x: i * ZONA, z: j * ZONA, malla: new Malla(0.01) }); return zonas.get(k).malla; };
const atlas = leerPng(path.join(AQUI, 'salida/atlas.png')), medias = {};
const media = (celda) => medias[celda] ??= (() => { const q = uvCelda(celda), s = [0, 0, 0]; let n = 0; for (let y = Math.ceil(q.v0 * atlas.h); y < q.v1 * atlas.h; y += 3) for (let x = Math.ceil(q.u0 * atlas.w); x < q.u1 * atlas.w; x += 3) { const o = (y * atlas.w + x) * 4; for (let k = 0; k < 3; k++) s[k] += atlas.d[o + k]; n++; } return s.map((v) => v / n); })();
/** Tinte para que la celda, en promedio, quede del color de la pieza. */
const tinte = (celda, c) => { const m = media(celda); return c.map((v, k) => Math.min(255, 255 * v / Math.max(40, m[k]))); };
const TEXTURA = { concreto: 'concreto', terracota: 'tabique', azotea: 'azotea_roja', piedra: 'piedra_volcanica', pintura: 'muro_blanco', piso: 'banqueta', pasto: 'pasto', adoquin: 'adoquin_rojo', asfalto: 'asfalto' };

function pintar(f, celda, color, o = {}, metros = 4) {
  const n = normal(f); if (n[3] < 1e-4) return;
  if (celda === 'liso') { // sin dibujo que repetir: un solo punto de la celda, y los vértices se comparten
    const c = color.map((v) => Math.round(v / 6) * 6); zona((f[0][0] + f[1][0] + f[2][0]) / 3, (f[0][2] + f[1][2] + f[2][2]) / 3).tri(f[0], f[1], f[2], [[0.5, 0.5], [0.5, 0.5], [0.5, 0.5]], { celda, color: c, luz: 0.12, ...o }); return;
  }
  // El atlas no repite solo: se corta la cara con una cuadrícula fija del mundo, así la textura sigue derecha entre caras vecinas.
  const k = Math.hypot(n[0], n[2]) || 1, s = Math.abs(n[1]) > 0.7 ? (p) => [p[0], p[2]] : (p) => [(p[0] * -n[2] + p[2] * n[0]) / k, -p[1]];
  const q = f.map((p) => [...p, ...s(p)]), r = (e, g) => g(...q.map((p) => p[e])), tc = tinte(celda, color);
  for (let i = Math.floor(r(3, Math.min) / metros + 1e-4); i * metros < r(3, Math.max) - 1e-3; i++) for (let j = Math.floor(r(4, Math.min) / metros + 1e-4); j * metros < r(4, Math.max) - 1e-3; j++) {
    let g = q;
    for (const [e, lim, sg] of [[3, i * metros, 1], [3, (i + 1) * metros, -1], [4, j * metros, 1], [4, (j + 1) * metros, -1]]) {
      const o2 = []; for (let m = 0; m < g.length; m++) { const A = g[m], B = g[(m + 1) % g.length], da = (A[e] - lim) * sg, db = (B[e] - lim) * sg; if (da >= -1e-6) o2.push(A); if ((da > 1e-6 && db < -1e-6) || (da < -1e-6 && db > 1e-6)) o2.push(A.map((v, h) => v + (B[h] - v) * da / (da - db))); }
      g = o2; if (g.length < 3) break;
    }
    if (g.length < 3) continue;
    const M = zona(g.reduce((h, p) => h + p[0], 0) / g.length, g.reduce((h, p) => h + p[2], 0) / g.length), uv = (p) => [p[3] / metros - i, p[4] / metros - j].map((v) => Math.max(0, Math.min(1, v)));
    for (let m = 1; m + 1 < g.length; m++) M.tri(g[0].slice(0, 3), g[m].slice(0, 3), g[m + 1].slice(0, 3), [uv(g[0]), uv(g[m]), uv(g[m + 1])], { celda, color: tc, luz: 0.12, ...o });
  }
}
/** Caja con el tamaño y el giro de la pieza: para lo redondo y lo muy detallado. */
function comoCaja(t, color, o) {
  const [a, c] = limites(t), p = [[a[0], c[2]], [c[0], c[2]], [c[0], a[2]], [a[0], a[2]]];
  for (let i = 0; i < 4; i++) { const u = p[i], v = p[(i + 1) % 4], A = [u[0], a[1], u[1]], B = [v[0], a[1], v[1]], C = [v[0], c[1], v[1]], D = [u[0], c[1], u[1]]; pintar([A, B, C], 'liso', color, o); pintar([A, C, D], 'liso', color, o); }
  const P = p.map(([x, z]) => [x, c[1], z]); pintar([P[0], P[1], P[2]], 'liso', color, o); pintar([P[0], P[2], P[3]], 'liso', color, o);
}

// ── Clasificación ───────────────────────────────────────────────────────────
const FUERA = /^(Trolebus|Vialidades|Barda_perimetral|Aparejo_adoquin|Base maqueta|Vegetaci|Acceso_)/, solidos = [], arboles = [], cajones = [];
const nada = (n) => FUERA.test(n.grupo) || /^(Gente_|Autos_|Copas_|Troncos_)/.test(n.nombre);
const arbol = (x, z, alto, ancho, celda) => {
  arboles.push([+x.toFixed(1), +z.toFixed(1)]);
  zona(x, z).cruzado(x, NIVEL - 0.05, z, ancho, alto, celda, { w: W.VAIVEN, luz: 0.3 });
};
const PERI = nodos.find((n) => n.grupo === 'Predio_aproximado').t;
// Contorno del predio: los lados que solo aparecen en un triángulo.
const perimetro = (() => {
  const k = (p) => `${p[0].toFixed(2)},${p[2].toFixed(2)}`, l = new Map(), pts = {};
  for (const f of PERI) for (let i = 0; i < 3; i++) { const a = f[i], c = f[(i + 1) % 3]; pts[k(a)] = a; l.set(`${k(a)}|${k(c)}`, [k(a), k(c)]); }
  const sig = new Map(); for (const [a, c] of l.values()) if (!l.has(`${c}|${a}`)) sig.set(a, c);
  const ini = [...sig.keys()][0], r = []; let q = ini; do { r.push([pts[q][0], pts[q][2]]); q = sig.get(q); } while (q && q !== ini && r.length < 200); return r;
})();
const dentro = (x, z) => enPoli(x, z, perimetro);
for (const pts of grupos(nodos.filter((n) => /^Troncos_/.test(n.nombre)).flatMap((n) => n.t), 0.6)) {
  const x = pts.reduce((s, p) => s + p[0], 0) / pts.length, z = pts.reduce((s, p) => s + p[2], 0) / pts.length; if (!dentro(x, z)) continue;
  const h = hash(x, z), alto = 6.5 + h * 3.5; arbol(x, z, alto, alto * 0.85, h < 0.12 ? 'jacaranda' : h < 0.3 ? 'pirul' : 'fresno');
}
for (const p of campus.explicitTrees) { const [x, z] = croquis(p); arbol(x, z, 7.5, 6.4, 'fresno'); }
for (const pts of grupos(nodos.filter((n) => /^Autos_/.test(n.nombre)).flatMap((n) => n.t), 0.35)) {
  const x = pts.reduce((s, p) => s + p[0], 0) / pts.length, z = pts.reduce((s, p) => s + p[2], 0) / pts.length; if (!dentro(x, z)) continue;
  let xx = 0, zz = 0, xz = 0; for (const p of pts) { xx += (p[0] - x) ** 2; zz += (p[2] - z) ** 2; xz += (p[0] - x) * (p[2] - z); }
  const t = Math.atan2(2 * xz, xx - zz) / 2, l = pts.map((p) => (p[0] - x) * Math.cos(t) + (p[2] - z) * Math.sin(t)), largo = Math.max(...l) - Math.min(...l);
  if (largo > 3 && largo < 6.5) cajones.push({ x: +x.toFixed(2), z: +z.toFixed(2), yaw: Math.round(Math.atan2(Math.cos(t), Math.sin(t)) * 180 / Math.PI) });
}
const conos = [], cuenta = {}, total = () => { let s = 0; for (const q of zonas.values()) s += q.malla.triangulos; return s; };
for (const n of nodos) {
  if (nada(n)) continue;
  const antes = total(), edificio = /^Edificio_/.test(n.grupo);
  for (const t of piezas(n.t)) {
    const [a, c] = limites(t), d = [c[0] - a[0], c[1] - a[1], c[2] - a[2]], mayor = Math.max(...d), x = (a[0] + c[0]) / 2, z = (a[2] + c[2]) / 2;
    if (!dentro(x, z) || (mayor < 0.35 && !/Totems|identidad/.test(n.grupo)) || mayor < 0.8 && !/Totems|identidad|Asta/.test(n.grupo)) continue;
    const plano = d[1] < 0.06 && a[1] < 0.35, medidas = [...d].sort((p, q) => q - p), grande = medidas[0] > 2.5 && medidas[1] > 1.2 && t.length < 200;
    if (medidas[1] < 0.12 && medidas[0] < (edificio ? 2.1 : 1.3)) continue; // tornillería y barrotes sueltos
    if (n.mat === 'follaje' || /^Setos_/.test(n.nombre)) {
      if (d[1] < 0.35) continue;
      if (d[1] > 2.2 && !/^Setos_/.test(n.nombre)) { if (!conos.some((q) => Math.hypot(q[0] - x, q[1] - z) < 1.6)) { conos.push([x, z]); zona(x, z).cruzado(x, Math.max(0, a[1] - 0.3), z, Math.min(5, Math.max(d[0], d[2], d[1] * 0.45) * 1.3), d[1] * 1.1, d[1] > 1.6 * Math.max(d[0], d[2]) ? 'eucalipto' : 'fresno', { w: W.VAIVEN, luz: 0.3 }); } }
      else if (/^Setos_/.test(n.nombre) || mayor > 2.6) { if (t.length > 14) comoCaja(t, [96, 128, 70], {}); else for (const f of t) if (normal(f)[1] > -0.5) pintar(f, 'seto', [96, 128, 70], {}, 2.5); }
      else if (hash(x, z) < 0.45) zona(x, z).cruzado(x, Math.max(0, a[1]), z, Math.max(d[0], d[2]) * 1.35, d[1] * 1.3, d[1] > 1.8 ? 'fresno' : 'arbusto', { w: W.VAIVEN, luz: 0.3 });
      continue;
    }
    if (!plano) for (const f of t) solidos.push(f);
    let mat = n.mat, color = n.conImagen && !n.color.some((v) => v < 250) ? [225, 225, 218] : n.color, o = {}, celda = 'liso';
    if (plano) {
      const verde = color[1] > color[0] + 8 && color[1] > color[2] + 8, area = t.reduce((s, f) => s + normal(f)[3], 0);
      o.capa = CAPA.SUELO;
      if (area > 3 && mayor > 2) celda = /EXPLANADA/.test(n.grupo) ? TEXTURA.adoquin : verde ? TEXTURA.pasto : /Estacionamiento/.test(n.grupo) ? TEXTURA.asfalto : TEXTURA.piso;
    } else if (mat === 'vidrio' || (edificio && color[2] > color[0] + 8 && Math.max(...color) < 110)) { if (hash(Math.round(x), Math.round(z) + a[1]) < 0.62) { o.w = W.VENTANA; celda = 'uam_cancel'; color = media(celda).map((v) => v * 0.8); } }
    else if (grande && TEXTURA[mat]) celda = TEXTURA[mat];
    else if (grande && !mat && edificio) celda = 'muro_blanco';
    if (/fff4cf/.test(n.nombre)) o.w = W.ENCENDIDO;
    if (t.length > 14 && !plano && mayor < 2.6) { comoCaja(t, color, o); continue; }
    const areas = t.map((f) => normal(f)[3]), tope3 = Math.max(...areas);
    for (const [i, f] of t.entries()) {
      if (!plano && areas[i] < 0.12 && areas[i] < tope3 * 0.12) continue; // cantos que no se alcanzan a ver
      const m = normal(f); if (m[1] < -0.8 && a[1] < 0.6) continue; 
      // Las caras largas y delgadas (cantos de losa, zoclos) van lisas: partirlas para repetir la textura no se nota y cuesta mucho.
      const l = Math.max(...[0, 1, 2].map((i) => Math.hypot(...f[i].map((v, k) => v - f[(i + 1) % 3][k])))), delgada = 2 * m[3] / l < (plano ? 1 : 1.5);
      pintar(f, delgada && o.w !== W.VENTANA ? 'liso' : celda, color, o, celda === TEXTURA.adoquin ? 4 : plano ? 9 : 6);
    }
  }
  const k = n.grupo.replace(/_?P?\d+$/, ''); cuenta[k] = (cuenta[k] ?? 0) + total() - antes;
  if (process.env.DETALLE && edificio) { const m = 'E ' + (n.mat || n.nombre) + (n.conImagen ? '*' : ''); cuenta[m] = (cuenta[m] ?? 0) + total() - antes; cuenta[m + '(orig)'] = (cuenta[m + '(orig)'] ?? 0) + n.t.length; }
}
// Un solo piso cubre todo el predio, debajo de lo demás.
for (const f of PERI) { const g = f.map((p) => [p[0], -0.1, p[2]]); pintar(normal(g)[1] > 0 ? g : [g[0], g[2], g[1]], 'pasto', [112, 128, 78], { capa: CAPA.SUELO }, 9); }

// Piso de los edificios (planta baja abierta): el polígono de cada uno, cortado en orejas.
for (const e of campus.buildings) for (const poligono of e.polygons) {
  let p = poligono.map(croquis); const area = p.reduce((s, a, i) => s + a[0] * p[(i + 1) % p.length][1] - p[(i + 1) % p.length][0] * a[1], 0); if (area < 0) p.reverse();
  const giro = (a, c, d) => (c[0] - a[0]) * (d[1] - a[1]) - (c[1] - a[1]) * (d[0] - a[0]);
  for (let v = 0; p.length > 2 && v < 400; v++) {
    const i = v % p.length, a = p[(i + p.length - 1) % p.length], c = p[i], d = p[(i + 1) % p.length];
    if (giro(a, c, d) <= 0 || p.some((q) => q !== a && q !== c && q !== d && giro(a, c, q) >= 0 && giro(c, d, q) >= 0 && giro(d, a, q) >= 0)) continue;
    pintar([a, d, c].map((q) => [q[0], NIVEL - 0.03, q[1]]), 'banqueta', [168, 162, 150], { capa: CAPA.SUELO }, 9); p = p.filter((q) => q !== c); v = -1;
  }
}

// ── Reja guinda con sus accesos ─────────────────────────────────────────────
const accesos = [], muros = [], porton = nodos.filter((n) => n.grupo === 'Puertas_y_vigilancia');
for (const g of campus.gates) { const [x, z] = croquis(g.point); accesos.push({ n: g.name, x: +x.toFixed(2), z: +z.toFixed(2), tipo: g.type === 'vehicle' ? 'vehiculo' : 'peaton' }); }
for (const pts of grupos(porton.flatMap((n) => n.t), 1.2)) {
  const x = pts.reduce((s, p) => s + p[0], 0) / pts.length, z = pts.reduce((s, p) => s + p[2], 0) / pts.length;
  if (!accesos.some((q) => Math.hypot(q.x - x, q.z - z) < 14)) accesos.push({ n: 'Acceso vehicular', x: +x.toFixed(2), z: +z.toFixed(2), tipo: 'vehiculo' });
}
for (let i = 0; i < perimetro.length; i++) {
  const p = perimetro[i], q = perimetro[(i + 1) % perimetro.length], l = Math.hypot(q[0] - p[0], q[1] - p[1]), n = Math.max(1, Math.round(l / 3)); let desde = null;
  const en = (k) => [p[0] + (q[0] - p[0]) * k / n, p[1] + (q[1] - p[1]) * k / n];
  for (let k = 0; k <= n; k++) {
    const a = en(k), c = en(Math.min(n, k + 1)), libre = k === n || accesos.some((g) => Math.hypot(g.x - (a[0] + c[0]) / 2, g.z - (a[1] + c[1]) / 2) < (g.tipo === 'vehiculo' ? 5 : 3.6));
    if (libre) { if (desde) muros.push([...desde, ...a, 2.7].map((v) => +v.toFixed(2))); desde = null; continue; }
    desde ??= a;
    const m = zona((a[0] + c[0]) / 2, (a[1] + c[1]) / 2);
    for (const [u, v] of [[a, c], [c, a]]) m.quad([u[0], -0.1, u[1]], [v[0], -0.1, v[1]], [v[0], 0.62, v[1]], [u[0], 0.62, u[1]], { celda: 'concreto', color: tinte('concreto', [176, 170, 158]), uv: [0, 0.8, 0.75, 1] });
    m.quad([a[0], 0.6, a[1]], [c[0], 0.6, c[1]], [c[0], 2.7, c[1]], [a[0], 2.7, a[1]], { celda: 'reja_roja', capa: CAPA.RECORTE, dobleCara: true, color: [190, 120, 140], luz: 0.3 });
  }
}

// ── Choques: lo que no se puede pisar, en una rejilla de medio metro ─────────
const X0 = Math.floor(Math.min(...perimetro.map((p) => p[0]))) - 1, Z0 = Math.floor(Math.min(...perimetro.map((p) => p[1]))) - 1;
const AN = Math.ceil((Math.max(...perimetro.map((p) => p[0])) - X0) / PASO) + 3, AL = Math.ceil((Math.max(...perimetro.map((p) => p[1])) - Z0) / PASO) + 3, tope = new Float32Array(AN * AL);
const celda = (x, z) => Math.floor((z - Z0) / PASO) * AN + Math.floor((x - X0) / PASO);
for (const f of solidos) {
  const y0 = Math.min(f[0][1], f[1][1], f[2][1]), y1 = Math.max(f[0][1], f[1][1], f[2][1]); if (y1 < 0.62 || y0 > 1.9) continue;
  // Losas y techos que se cruzan a la altura del cuerpo cuentan; lo que pasa por arriba, no.
  const l = Math.max(...[0, 1, 2].map((i) => Math.hypot(...f[i].map((v, k) => v - f[(i + 1) % 3][k])))), n = Math.min(400, Math.ceil(l / 0.22));
  for (let i = 0; i <= n; i++) for (let j = 0; j <= n - i; j++) {
    const u = i / n, v = j / n, w = 1 - u - v, y = f[0][1] * w + f[1][1] * u + f[2][1] * v; if (y < 0.6 || y > 1.9) continue;
    const k = celda(f[0][0] * w + f[1][0] * u + f[2][0] * v, f[0][2] * w + f[1][2] * u + f[2][2] * v); if (k >= 0 && k < tope.length) tope[k] = Math.max(tope[k], y1);
  }
}
const inicio = croquis([campus.gates[0].point[0] - 10, campus.gates[0].point[1] + 5]), alcanza = new Uint8Array(AN * AL), cola = [];
const libreEn = (k) => tope[k] === 0;
{ let k = celda(...inicio); for (let r = 0; r < 30 && !libreEn(k); r++) k++; cola.push(k); alcanza[k] = 1; }
while (cola.length) { const k = cola.pop(); for (const d of [1, -1, AN, -AN]) { const n = k + d, x = X0 + (n % AN) * PASO, z = Z0 + Math.floor(n / AN) * PASO; if (n < 0 || n >= tope.length || alcanza[n] || !libreEn(n) || !dentro(x, z)) continue; alcanza[n] = 1; cola.push(n); } }
const edificios = campus.buildings.map((e) => ({ e, p: e.polygons.map((q) => q.map(croquis)) }));
const alto = new Uint8Array(AN * AL); // 0 libre, 1 bajo (muebles, jardineras), 2 alto
for (let k = 0; k < tope.length; k++) {
  const x = X0 + (k % AN + 0.5) * PASO, z = Z0 + (Math.floor(k / AN) + 0.5) * PASO; if (!dentro(x, z)) continue;
  if (tope[k] > 0) alto[k] = tope[k] > 2 ? 2 : 1;
  else if (!alcanza[k] && edificios.some((q) => q.p.some((r) => enPoli(x, z, r)))) alto[k] = 2; // salón cerrado
}
const colisiones = [], hecho = new Uint8Array(AN * AL);
for (let k = 0; k < alto.length; k++) {
  if (!alto[k] || hecho[k]) continue; const t = alto[k]; let w = 1, h = 1; const x = k % AN;
  while (x + w < AN && alto[k + w] === t && !hecho[k + w]) w++;
  for (; k + h * AN < alto.length; h++) { let si = true; for (let i = 0; i < w; i++) if (alto[k + h * AN + i] !== t || hecho[k + h * AN + i]) { si = false; break; } if (!si) break; }
  for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) hecho[k + j * AN + i] = 1;
  const a = X0 + x * PASO, c = Z0 + Math.floor(k / AN) * PASO, r = (v) => +v.toFixed(2);
  if (t === 1 && w * h < 2) continue;
  colisiones.push({ h: t === 2 ? 9 : 1.1, p: [r(a), r(c), r(a + w * PASO), r(c), r(a + w * PASO), r(c + h * PASO), r(a), r(c + h * PASO)] });
}

// ── Fichas ──────────────────────────────────────────────────────────────────
const centro = (p) => { const xs = p.map((q) => q[0]), zs = p.map((q) => q[1]), a = Math.min(...xs), c = Math.max(...xs), d = Math.min(...zs), f = Math.max(...zs); return { x: +((a + c) / 2).toFixed(2), z: +((d + f) / 2).toFixed(2), r: +Math.min(38, Math.hypot(c - a, f - d) / 2.4).toFixed(1) }; };
const lugares = edificios.map(({ e, p }) => ({ n: e.name, ...centro(p.flat()) }));
// Contornos reales para los mapas de Salones (iluminar el edificio elegido); el juego los ignora y usa los choques en cuadrícula.
const siluetas = edificios.flatMap(({ e, p }) => {
  const ys = nodos.filter((n) => n.nombre.startsWith(`${e.id}_cuerpo`)).map((n) => limites(n.t)[1][1]), h = ys.length ? Math.max(...ys) : 4;
  return p.map((q) => ({ n: e.name, h: +h.toFixed(1), p: q.flat().map((v) => +v.toFixed(2)) }));
});
for (const p of campus.plazas) lugares.push({ n: p.name, ...centro(p.polygon.map(croquis)) });
for (const p of campus.parkingPolygons) lugares.push({ n: p.name, ...centro(p.polygon.map(croquis)) });
const plaza = centro(campus.plazas[0].polygon.map(croquis)), faroles = [];
for (const n of nodos) if (/fff4cf/.test(n.nombre) && !nada(n)) for (const t of piezas(n.t)) { const [a, c] = limites(t), x = (a[0] + c[0]) / 2, z = (a[2] + c[2]) / 2; if (a[1] > 2 && a[1] < 7 && dentro(x, z) && !faroles.some((f) => Math.hypot(f[0] - x, f[1] - z) < 13)) faroles.push([+x.toFixed(2), +z.toFixed(2), +a[1].toFixed(2)]); }
console.log('por grupo:', Object.entries(cuenta).sort((a, c) => c[1] - a[1]).slice(0, process.env.DETALLE ? 60 : 26).map(([k, v]) => `${k} ${v}`).join(' | '), '| peor zona', Math.max(...[...zonas.values()].map((q) => q.malla.triangulos)));
const lista = [...zonas.values()].filter((q) => q.malla.triangulos > 0);
escribirMundo(SALIDA + '.tmp', lista, {
  nombre: 'ESCOM', id: 'escom', lat0: LAT0, lon0: LON0, giro: 0, nivel: NIVEL, perimetro: perimetro.flat().map((v) => +v.toFixed(2)),
  colisiones, edificios: siluetas, muros, arboles, faroles, lugares, accesos, cajones, aparicion: { x: plaza.x, z: plaza.z, yaw: 0 },
});
compactar(SALIDA + '.tmp'); ponerPuertas(SALIDA + '.tmp'); fs.renameSync(SALIDA + '.tmp', SALIDA);
const tam = fs.statSync(SALIDA).size, T = lista.map((q) => q.malla.triangulos);
console.log(`escom.p3d: ${tam} bytes, ${zlib.deflateRawSync(fs.readFileSync(SALIDA), { level: 9 }).length} comprimido; ${T.reduce((s, v) => s + v, 0)} triángulos, peor zona ${Math.max(...T)}; ${lista.length} zonas`);
console.log(`${colisiones.length} choques, ${muros.length} muros, ${arboles.length} árboles, ${faroles.length} faroles, ${cajones.length} cajones, ${accesos.length} accesos`, JSON.stringify(accesos));
// ¿Se llega caminando a los puntos de la campaña?
const PUNTOS = { puerta: [19.5049, -99.14674], bajarse: [19.505, -99.14596], busqueda: [19.5048, -99.1466], rumor: [19.50412, -99.147], brote: [19.50396, -99.14614], prankedy: [19.50422, -99.14652], reintento: [19.504603, -99.145985], multitud: [19.50512, -99.14625], persecucion: [19.50484, -99.14561], centro: [19.5042, -99.14674] };
for (const [n, [la, lo]] of Object.entries(PUNTOS)) {
  const x = (lo - LON0) * M_LON, z = -(la - LAT0) * M_LAT; let m = 1e9; for (let k = 0; k < alcanza.length; k++) if (alcanza[k]) m = Math.min(m, Math.hypot(X0 + (k % AN + 0.5) * PASO - x, Z0 + (Math.floor(k / AN) + 0.5) * PASO - z));
  console.log(`  ${n}: (${x.toFixed(1)}, ${z.toFixed(1)}) ${dentro(x, z) ? 'dentro' : 'FUERA'} del predio, a ${m.toFixed(1)} m de donde se puede andar`);
}
