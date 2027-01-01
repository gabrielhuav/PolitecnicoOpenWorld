// Base compartida del mundo 3D estilo PS1: constructor de mallas, formato P3D1 y rasterizador de vista previa.
// La usan el horneado de campus, el kit de coches y objetos y los personajes. Sin dependencias (solo node).
// Ejes: x = este, y = arriba, z = SUR (el norte es -z). Metros. Triángulos antihorarios vistos de frente.
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { fileURLToPath } from 'node:url';

const AQUI = path.dirname(fileURLToPath(import.meta.url));
export const ATLAS = JSON.parse(fs.readFileSync(path.join(AQUI, 'celdas.json'), 'utf8'));
/** nombre de celda -> índice global (textura*128 + hoja*16 + celda), en el orden de `Celda` (AtlasPs1.kt). */
export const CELDA = {};
[ATLAS.hojas, ATLAS.fachadas, ATLAS.objetos].forEach((hojas, t) => hojas.forEach((h, s) => h.celdas.forEach((n, c) => { CELDA[n] = t * 128 + s * 16 + c; })));

/** Capas de dibujo de una malla: el orden en que las pinta el juego. */
export const CAPA = { SUELO: 0, MARCAS: 1, SOLIDO: 2, RECORTE: 3, LUZ: 4 };
export const N_CAPAS = 5;
/** Significado de `w` en mallas del MUNDO estático (en modelos con huesos es el número de hueso). */
export const W = { NORMAL: 0, VENTANA: 1, ENCENDIDO: 2, VAIVEN: 3 };

/** Rectángulo UV (0..1) de una celda, metido medio texel para que nunca sangre la vecina. */
export function uvCelda(nombre) {
  const i = typeof nombre === 'number' ? nombre : CELDA[nombre];
  if (i === undefined) throw new Error(`Celda desconocida: ${nombre}`);
  const hoja = (i >> 4) % 8, c = i & 15, t = ATLAS.celda;
  const px = (hoja % 4) * 4 * t + (c % 4) * t, py = (hoja >> 2) * 4 * t + (c >> 2) * t, e = 0.5;
  return { u0: (px + e) / ATLAS.ancho, v0: (py + e) / ATLAS.alto, u1: (px + t - e) / ATLAS.ancho, v1: (py + t - e) / ATLAS.alto };
}

// ── Vectores ─────────────────────────────────────────────────────────────────
export const resta = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
export const suma = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]];
export const escala = (a, k) => [a[0] * k, a[1] * k, a[2] * k];
export const cruz = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
export const punto = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
export const norma = (a) => { const l = Math.hypot(a[0], a[1], a[2]) || 1; return [a[0] / l, a[1] / l, a[2] / l]; };

/** Sol fijo del horneado: alto y desde el sur-poniente, como a media tarde en la CDMX. */
export const SOL = norma([-0.45, 0.78, 0.44]);
/** Luz de una cara según su normal. El juego usa la MISMA fórmula (LuzPs1.kt); el día y la noche solo la multiplican. */
export function luzCara(n) { return 0.56 + 0.44 * Math.max(0, punto(n, SOL)) + 0.05 * Math.max(0, n[1]); }

export function color(c) {
  if (!c) return [255, 255, 255];
  if (typeof c === 'string') { const n = parseInt(c.replace('#', ''), 16); return [(n >> 16) & 255, (n >> 8) & 255, n & 255]; }
  return c;
}

/** Malla por capas. `escala` = metros por unidad entera (0.01 = cm en el mundo; 0.002 en personajes y coches). */
export class Malla {
  constructor(escalaM = 0.01) {
    this.escala = escalaM;
    this.v = [];               // [x,y,z (metros), w, u, v (0..1), r,g,b,a (0..255)] x vértice
    this.capas = Array.from({ length: N_CAPAS }, () => []);
    this.pila = [];
    this.mapa = new Map();
  }
  get nv() { return this.v.length / 10; }
  get triangulos() { return this.capas.reduce((s, c) => s + c.length / 3, 0); }

  /** Ejecuta `fn` con un giro (yaw en grados, + = de sur hacia este), escala y desplazamiento aplicados. */
  con({ x = 0, y = 0, z = 0, yaw = 0, pitch = 0, roll = 0, k = 1 }, fn) {
    const ry = yaw * Math.PI / 180, rx = pitch * Math.PI / 180, rz = roll * Math.PI / 180;
    const cy = Math.cos(ry), sy = Math.sin(ry), cx = Math.cos(rx), sx = Math.sin(rx), cz = Math.cos(rz), sz = Math.sin(rz);
    this.pila.push((p) => {
      let [a, b, c] = [p[0] * k, p[1] * k, p[2] * k];
      [a, b] = [a * cz - b * sz, a * sz + b * cz];
      [b, c] = [b * cx - c * sx, b * sx + c * cx];
      [a, c] = [a * cy + c * sy, -a * sy + c * cy];
      return [a + x, b + y, c + z];
    });
    fn(this);
    this.pila.pop();
    return this;
  }
  _t(p) { for (let i = this.pila.length - 1; i >= 0; i--) p = this.pila[i](p); return p; }

  /** Vértice ya transformado; reutiliza los idénticos. */
  _vert(p, w, u, v, r, g, b, a) {
    const q = 1 / this.escala;
    const k = `${Math.round(p[0] * q)},${Math.round(p[1] * q)},${Math.round(p[2] * q)},${w},${Math.round(u * 65535)},${Math.round(v * 65535)},${r | 0},${g | 0},${b | 0},${a | 0}`;
    let i = this.mapa.get(k);
    if (i === undefined) { i = this.nv; this.mapa.set(k, i); this.v.push(p[0], p[1], p[2], w, u, v, r | 0, g | 0, b | 0, a | 0); }
    return i;
  }

  /**
   * Triángulo. `uvs` = tres pares en fracción de la celda (0..1, y hacia abajo).
   * o: { celda, color, capa, w, luz (0..1 luz de farol), sombra (fuerza el factor de luz), ao: [3 factores],
   *      crudo: true = las uvs van directas en 0..1 de la textura propia del modelo (personajes), sin celda del atlas }
   */
  tri(a, b, c, uvs, o = {}) {
    const A = this._t(a), B = this._t(b), C = this._t(c);
    const cr = cruz(resta(B, A), resta(C, A));
    if (Math.hypot(...cr) < 1e-9) return;
    const s = o.sombra ?? luzCara(norma(cr));
    const q = o.crudo ? { u0: 0, v0: 0, u1: 1, v1: 1 } : uvCelda(o.celda ?? 'liso'), col = color(o.color), capa = o.capa ?? CAPA.SOLIDO, w = o.w ?? 0;
    const al = Math.round((o.luz ?? 0) * 255), ao = o.ao ?? [1, 1, 1];
    const f = (x) => Math.max(0, Math.min(255, Math.round(x)));
    const id = [A, B, C].map((p, i) => this._vert(p, w, q.u0 + (q.u1 - q.u0) * uvs[i][0], q.v0 + (q.v1 - q.v0) * uvs[i][1],
      f(col[0] * s * ao[i]), f(col[1] * s * ao[i]), f(col[2] * s * ao[i]), al));
    this.capas[capa].push(...id);
    if (o.dobleCara) this.capas[capa].push(id[0], id[2], id[1]);
  }

  /** Cuadrilátero visto de frente: p0 abajo-izquierda, p1 abajo-derecha, p2 arriba-derecha, p3 arriba-izquierda. o.uv = [x0,y0,x1,y1]. */
  quad(p0, p1, p2, p3, o = {}) {
    const [x0, y0, x1, y1] = o.uv ?? [0, 0, 1, 1], ao = o.ao ?? [1, 1, 1, 1];
    this.tri(p0, p1, p2, [[x0, y1], [x1, y1], [x1, y0]], { ...o, ao: [ao[0], ao[1], ao[2]] });
    this.tri(p0, p2, p3, [[x0, y1], [x1, y0], [x0, y0]], { ...o, ao: [ao[0], ao[2], ao[3]] });
  }

  /** Rectángulo que repite la celda cada `metros` (parte la malla en losetas; el atlas no puede repetir solo). */
  losetas(p0, p1, p3, o = {}) {
    const m = o.metros ?? 4, eu = resta(p1, p0), ev = resta(p3, p0), lu = Math.hypot(...eu), lv = Math.hypot(...ev);
    const du = escala(eu, 1 / lu), dv = escala(ev, 1 / lv), mv = o.metrosAlto ?? m;
    for (let j = 0; j * mv < lv - 1e-6; j++) for (let i = 0; i * m < lu - 1e-6; i++) {
      const a = i * m, b = Math.min(lu, a + m), c = j * mv, d = Math.min(lv, c + mv);
      const P = (x, y) => suma(p0, suma(escala(du, x), escala(dv, y)));
      this.quad(P(a, c), P(b, c), P(b, d), P(a, d), { ...o, uv: [0, 1 - (d - c) / mv, (b - a) / m, 1] });
    }
  }

  /**
   * Caja: (x, z) centro, y base. o.caras = { frente|atras|izq|der|arriba|abajo: {celda,color,uv,...} | null (no se dibuja) }.
   * frente = +z (sur), atras = -z, der = +x, izq = -x. `abajo` no se dibuja si no se pide. o.metros = repetir la celda.
   */
  caja(x, y, z, sx, sy, sz, o = {}) {
    const a = x - sx / 2, b = x + sx / 2, c = z - sz / 2, d = z + sz / 2, e = y, f = y + sy, C = o.caras ?? {};
    const cara = (n, p0, p1, p2, p3) => {
      if (C[n] === null) return;
      const k = { ...o, ...(C[n] ?? {}) }; delete k.caras;
      if (k.metros) this.losetas(p0, p1, p3, k); else this.quad(p0, p1, p2, p3, k);
    };
    cara('frente', [a, e, d], [b, e, d], [b, f, d], [a, f, d]);
    cara('atras', [b, e, c], [a, e, c], [a, f, c], [b, f, c]);
    cara('der', [b, e, d], [b, e, c], [b, f, c], [b, f, d]);
    cara('izq', [a, e, c], [a, e, d], [a, f, d], [a, f, c]);
    cara('arriba', [a, f, d], [b, f, d], [b, f, c], [a, f, c]);
    if (C.abajo) cara('abajo', [a, e, c], [b, e, c], [b, e, d], [a, e, d]);
  }

  /** Tronco de cono vertical. r1 = 0 hace un cono. o.tapa = opciones de la tapa superior (false = sin tapa). */
  cilindro(x, y, z, r0, r1, alto, lados = 8, o = {}) {
    const P = (i, r, h) => { const t = (i / lados) * 2 * Math.PI; return [x + Math.sin(t) * r, y + h, z + Math.cos(t) * r]; };
    for (let i = 0; i < lados; i++) {
      const uv = [i / lados, 0, (i + 1) / lados, 1];
      if (r1 > 1e-4) this.quad(P(i, r0, 0), P(i + 1, r0, 0), P(i + 1, r1, alto), P(i, r1, alto), { uv, ...o });
      else this.tri(P(i, r0, 0), P(i + 1, r0, 0), [x, y + alto, z], [[uv[0], 1], [uv[2], 1], [(uv[0] + uv[2]) / 2, 0]], o);
      if (r1 > 1e-4 && o.tapa !== false) {
        const uvT = (j) => { const t = (j / lados) * 2 * Math.PI; return [0.5 + Math.sin(t) * 0.5, 0.5 + Math.cos(t) * 0.5]; };
        this.tri(P(i, r1, alto), P(i + 1, r1, alto), [x, y + alto, z], [uvT(i), uvT(i + 1), [0.5, 0.5]], { ...o, ...(o.tapa ?? {}) });
      }
    }
  }

  /** Dos planos cruzados con una celda recortada (árboles, plantas). */
  cruzado(x, y, z, ancho, alto, celda, o = {}) {
    const r = ancho / 2;
    for (const [dx, dz] of [[r, 0], [0, r]]) this.quad([x - dx, y, z - dz], [x + dx, y, z + dz], [x + dx, y + alto, z + dz], [x - dx, y + alto, z - dz],
      { celda, capa: CAPA.RECORTE, dobleCara: true, sombra: 0.95, ...o });
  }

  limites() {
    const a = [Infinity, Infinity, Infinity], b = [-Infinity, -Infinity, -Infinity];
    for (let i = 0; i < this.v.length; i += 10) for (let k = 0; k < 3; k++) { a[k] = Math.min(a[k], this.v[i + k]); b[k] = Math.max(b[k], this.v[i + k]); }
    return this.nv ? [a, b] : [[0, 0, 0], [0, 0, 0]];
  }

  /** Bytes de vértices (16 por vértice) e índices u16, relativos a (ox, 0, oz). */
  empacar(ox = 0, oz = 0) {
    if (this.nv > 65535) throw new Error(`Malla con ${this.nv} vértices: máximo 65535 por zona o modelo`);
    const vb = Buffer.alloc(this.nv * 16), q = 1 / this.escala;
    const corto = (x) => { const n = Math.round(x * q); if (n < -32768 || n > 32767) throw new Error(`Coordenada fuera de rango: ${x} m`); return n; };
    for (let i = 0; i < this.nv; i++) {
      const o = i * 10, b = i * 16, v = this.v;
      vb.writeInt16LE(corto(v[o] - ox), b); vb.writeInt16LE(corto(v[o + 1]), b + 2); vb.writeInt16LE(corto(v[o + 2] - oz), b + 4); vb.writeInt16LE(v[o + 3], b + 6);
      vb.writeUInt16LE(Math.round(v[o + 4] * 65535), b + 8); vb.writeUInt16LE(Math.round(v[o + 5] * 65535), b + 10);
      vb[b + 12] = v[o + 6]; vb[b + 13] = v[o + 7]; vb[b + 14] = v[o + 8]; vb[b + 15] = v[o + 9];
    }
    const todos = [], capas = [];
    for (const c of this.capas) { capas.push([todos.length, c.length]); for (const i of c) todos.push(i); }
    const ib = Buffer.alloc(todos.length * 2); todos.forEach((n, i) => ib.writeUInt16LE(n, i * 2));
    return { vb, ib, capas };
  }
}

// ── Archivo P3D1: 'P3D1' + u32 largo del JSON + JSON + bloque binario ────────
function escribir(ruta, json, trozos) {
  let j = Buffer.from(JSON.stringify(json), 'utf8');
  if (j.length % 4) j = Buffer.concat([j, Buffer.alloc(4 - (j.length % 4), 32)]);
  const cab = Buffer.alloc(8); cab.write('P3D1', 0, 'latin1'); cab.writeUInt32LE(j.length, 4);
  fs.mkdirSync(path.dirname(ruta), { recursive: true });
  fs.writeFileSync(ruta, Buffer.concat([cab, j, ...trozos]));
}
function agregar(trozos, malla, ox, oz) {
  const { vb, ib, capas } = malla.empacar(ox, oz);
  let base = trozos.reduce((s, t) => s + t.length, 0);
  const v = base; trozos.push(vb); base += vb.length;
  const i = base; trozos.push(ib); if (ib.length % 4) trozos.push(Buffer.alloc(4 - (ib.length % 4)));
  return { v, nv: malla.nv, i, ni: ib.length / 2, capas };
}
const redondo = (p) => p.map((x) => Math.round(x * 100) / 100);

/** Kit de modelos. modelos = { nombre: { malla, huesos?: [{p:[x,y,z], padre}], datos? } } */
export function escribirKit(ruta, modelos, extra = {}) {
  const trozos = [], lista = [];
  for (const [n, m] of Object.entries(modelos)) {
    const [min, max] = m.malla.limites();
    lista.push({ n, escala: m.malla.escala, ...agregar(trozos, m.malla, 0, 0), min: redondo(min), max: redondo(max), huesos: m.huesos ?? [], ...(m.datos ?? {}) });
  }
  escribir(ruta, { tipo: 'kit', ...extra, modelos: lista }, trozos);
}
/** Mundo por zonas. zonas = [{ x, z, malla }] con (x, z) = origen de la zona; los vértices de la malla van en metros del mundo. */
export function escribirMundo(ruta, zonas, extra = {}) {
  const trozos = [], lista = [];
  for (const q of zonas) {
    const [min, max] = q.malla.limites();
    lista.push({ x: q.x, z: q.z, escala: q.malla.escala, ...agregar(trozos, q.malla, q.x, q.z), min: redondo(min), max: redondo(max) });
  }
  escribir(ruta, { tipo: 'mundo', ...extra, zonas: lista }, trozos);
}
export function leerP3d(ruta) {
  const b = fs.readFileSync(ruta);
  const marca = b.toString('latin1', 0, 4), n = b.readUInt32LE(4);
  if (marca !== 'P3D1' && marca !== 'P3D2') throw new Error('No es P3D1');
  const json = JSON.parse(b.toString('utf8', 8, 8 + n)), bin = b.subarray(8 + n);
  if (marca === 'P3D2') for (const q of json.zonas ?? json.modelos) descifrar(bin, q);
  return { json, bin };
}

// ── P3D2: el mismo archivo con cada malla guardada por DIFERENCIAS ──────────
// Mide lo mismo en disco, pero el APK (que va comprimido) pesa la mitad. Lo deshacen PaqueteP3d.kt y visor/ligero.js.
// Vértices: 6 columnas de u16 (x, y, z, w, u, v) en zigzag, primero los bytes bajos y luego los altos; después 4 de u8 (r, g, b, a).
// Índices: cuánto le falta al índice para llegar al mayor visto + 1, también en dos columnas de bytes.
function cifrar(bin, q) {
  const nv = q.nv, ni = q.ni, vb = Buffer.from(bin.subarray(q.v, q.v + nv * 16)), ib = Buffer.from(bin.subarray(q.i, q.i + ni * 2)); let o = q.v, tope = 0;
  for (let c = 0; c < 6; c++) { let a = 0; for (let i = 0; i < nv; i++) { const v = vb.readUInt16LE(i * 16 + c * 2), s = ((v - a) << 16) >> 16, z = ((s << 1) ^ (s >> 15)) & 65535; a = v; bin[o + i] = z & 255; bin[o + nv + i] = z >> 8; } o += nv * 2; }
  for (let c = 12; c < 16; c++) { let a = 0; for (let i = 0; i < nv; i++) { const v = vb[i * 16 + c]; bin[o + i] = (v - a) & 255; a = v; } o += nv; }
  for (let i = 0; i < ni; i++) { const v = ib.readUInt16LE(i * 2), d = (tope - v) & 65535; if (v >= tope) tope = v + 1; bin[q.i + i] = d & 255; bin[q.i + ni + i] = d >> 8; }
}
function descifrar(bin, q) {
  const nv = q.nv, ni = q.ni, vb = Buffer.from(bin.subarray(q.v, q.v + nv * 16)), ib = Buffer.from(bin.subarray(q.i, q.i + ni * 2)); let o = 0, tope = 0;
  for (let c = 0; c < 6; c++) { let a = 0; for (let i = 0; i < nv; i++) { const z = vb[o + i] | (vb[o + nv + i] << 8); a = (a + ((z >> 1) ^ -(z & 1))) & 65535; bin.writeUInt16LE(a, q.v + i * 16 + c * 2); } o += nv * 2; }
  for (let c = 12; c < 16; c++) { let a = 0; for (let i = 0; i < nv; i++) { a = (a + vb[o + i]) & 255; bin[q.v + i * 16 + c] = a; } o += nv; }
  for (let i = 0; i < ni; i++) { const v = (tope - (ib[i] | (ib[ni + i] << 8))) & 65535; if (v >= tope) tope = v + 1; bin.writeUInt16LE(v, q.i + i * 2); }
}
/**
 * De noche las ventanas alumbran el piso junto a los edificios: sube la luz de farol (alfa) de los vértices del suelo a menos de
 * [alcance] metros de una construcción grande. Usa el máximo, así que repetirlo no cambia nada.
 */
function resplandor(json, bin, fuerza = 0.42, alcance = 8) {
  const L = []; let n = 0;
  for (const c of json.colisiones ?? []) {
    const p = []; for (let i = 0; i < c.p.length; i += 2) p.push([c.p[i], c.p[i + 1]]);
    const area = Math.abs(p.reduce((s, a, i) => s + a[0] * p[(i + 1) % p.length][1] - p[(i + 1) % p.length][0] * a[1], 0)) / 2; if (c.h < 3.5 || area < 5) continue;
    p.forEach((a, i) => { const b = p[(i + 1) % p.length]; L.push([a, b, Math.min(a[0], b[0]) - alcance, Math.max(a[0], b[0]) + alcance, Math.min(a[1], b[1]) - alcance, Math.max(a[1], b[1]) + alcance]); });
  }
  for (const q of json.zonas) {
    const [ini, largo] = q.capas[0], hecho = new Set(), cerca = L.filter((l) => l[2] < q.max[0] && l[3] > q.min[0] && l[4] < q.max[2] && l[5] > q.min[2]);
    for (let i = ini; i < ini + largo; i++) {
      const v = bin.readUInt16LE(q.i + i * 2); if (hecho.has(v)) continue; hecho.add(v);
      const o = q.v + v * 16, x = q.x + bin.readInt16LE(o) * q.escala, z = q.z + bin.readInt16LE(o + 4) * q.escala; let d = alcance;
      for (const [a, b, x0, x1, z0, z1] of cerca) { if (x < x0 || x > x1 || z < z0 || z > z1) continue; const ux = b[0] - a[0], uz = b[1] - a[1], t = Math.max(0, Math.min(1, ((x - a[0]) * ux + (z - a[1]) * uz) / (ux * ux + uz * uz || 1))); d = Math.min(d, Math.hypot(x - a[0] - ux * t, z - a[1] - uz * t)); }
      const luz = Math.round(255 * fuerza * (1 - d / alcance)); if (luz > bin[o + 15]) { bin[o + 15] = luz; n++; }
    }
  }
  return n;
}
/** Pasa un P3D1 a P3D2 y comprueba que al leerlo salga idéntico. A los campus les pone el resplandor de las ventanas. Se puede repetir. */
export function compactar(ruta) {
  const b = fs.readFileSync(ruta), n = b.readUInt32LE(4), { json, bin } = leerP3d(ruta); bin.copy(b, 8 + n);
  if (json.zonas) console.log(`resplandor de ventanas en ${resplandor(json, b.subarray(8 + n))} vértices del suelo`);
  const nuevo = Buffer.from(b); nuevo.write('P3D2', 0, 'latin1');
  for (const q of json.zonas ?? json.modelos) cifrar(nuevo.subarray(8 + n), q);
  fs.writeFileSync(ruta + '.tmp', nuevo);
  if (!leerP3d(ruta + '.tmp').bin.equals(b.subarray(8 + n))) throw new Error(`${ruta}: no vuelve igual`);
  fs.renameSync(ruta + '.tmp', ruta);
}

// ── PNG mínimo ───────────────────────────────────────────────────────────────
export function leerPng(ruta) {
  const b = fs.readFileSync(ruta); let p = 8, w = 0, h = 0, tipo = 6; const id = []; let pal = null, trns = null;
  while (p < b.length) {
    const n = b.readUInt32BE(p), t = b.toString('latin1', p + 4, p + 8), d = b.subarray(p + 8, p + 8 + n);
    if (t === 'IHDR') { w = d.readUInt32BE(0); h = d.readUInt32BE(4); if (d[8] !== 8 || d[12]) throw new Error('PNG: solo 8 bits sin entrelazar'); tipo = d[9]; }
    if (t === 'PLTE') pal = d; if (t === 'tRNS') trns = d; if (t === 'IDAT') id.push(d);
    p += 12 + n;
  }
  const canales = { 0: 1, 2: 3, 3: 1, 4: 2, 6: 4 }[tipo], raw = zlib.inflateSync(Buffer.concat(id)), fila = w * canales, out = new Uint8Array(w * h * 4);
  let prev = new Uint8Array(fila);
  for (let y = 0; y < h; y++) {
    const f = raw[y * (fila + 1)], cur = new Uint8Array(raw.subarray(y * (fila + 1) + 1, (y + 1) * (fila + 1)));
    for (let x = 0; x < fila; x++) {
      const a = x >= canales ? cur[x - canales] : 0, u = prev[x], c = x >= canales ? prev[x - canales] : 0;
      let s = 0;
      if (f === 1) s = a; else if (f === 2) s = u; else if (f === 3) s = (a + u) >> 1;
      else if (f === 4) { const q = a + u - c, pa = Math.abs(q - a), pb = Math.abs(q - u), pc = Math.abs(q - c); s = pa <= pb && pa <= pc ? a : pb <= pc ? u : c; }
      cur[x] = (cur[x] + s) & 255;
    }
    for (let x = 0; x < w; x++) {
      const o = (y * w + x) * 4, i = x * canales;
      if (tipo === 6) { out[o] = cur[i]; out[o + 1] = cur[i + 1]; out[o + 2] = cur[i + 2]; out[o + 3] = cur[i + 3]; }
      else if (tipo === 2) { out[o] = cur[i]; out[o + 1] = cur[i + 1]; out[o + 2] = cur[i + 2]; out[o + 3] = 255; }
      else if (tipo === 3) { const k = cur[i]; out[o] = pal[k * 3]; out[o + 1] = pal[k * 3 + 1]; out[o + 2] = pal[k * 3 + 2]; out[o + 3] = trns && k < trns.length ? trns[k] : 255; }
      else { out[o] = out[o + 1] = out[o + 2] = cur[i]; out[o + 3] = tipo === 4 ? cur[i + 1] : 255; }
    }
    prev = cur;
  }
  return { w, h, d: out };
}
export function escribirPng(ruta, w, h, rgba) {
  const crcT = Array.from({ length: 256 }, (_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
  const crc = (b) => { let c = 0xFFFFFFFF; for (const x of b) c = crcT[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xFFFFFFFF) >>> 0; };
  const trozo = (t, d) => { const b = Buffer.alloc(12 + d.length); b.writeUInt32BE(d.length, 0); b.write(t, 4, 'latin1'); d.copy(b, 8); b.writeUInt32BE(crc(b.subarray(4, 8 + d.length)), 8 + d.length); return b; };
  const ih = Buffer.alloc(13); ih.writeUInt32BE(w, 0); ih.writeUInt32BE(h, 4); ih[8] = 8; ih[9] = 6;
  const raw = Buffer.alloc(h * (w * 4 + 1));
  for (let y = 0; y < h; y++) Buffer.from(rgba.buffer, rgba.byteOffset + y * w * 4, w * 4).copy(raw, y * (w * 4 + 1) + 1);
  fs.mkdirSync(path.dirname(path.resolve(ruta)), { recursive: true });
  fs.writeFileSync(ruta, Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), trozo('IHDR', ih), trozo('IDAT', zlib.deflateSync(raw)), trozo('IEND', Buffer.alloc(0))]));
}

// ── Vista previa por software (mismo aspecto que el juego: textura sin filtrar, luz por vértice, niebla) ──
/**
 * objetos = [{ v: Float64Array|number[] (10 por vértice, metros), idx: número[], capa, m?: (p,w)=>p, tinte?: (w)=>[r,g,b] }]
 * cam = { ojo:[x,y,z], a:[x,y,z], fov: grados verticales }
 */
export function dibujar({ objetos, cam, w = 640, h = 360, atlas, niebla = [250, 600], cielo = [168, 190, 214], sinCara = false }) {
  const buf = new Uint8Array(w * h * 4), zb = new Float32Array(w * h).fill(Infinity);
  for (let i = 0; i < w * h; i++) { buf[i * 4] = cielo[0]; buf[i * 4 + 1] = cielo[1]; buf[i * 4 + 2] = cielo[2]; buf[i * 4 + 3] = 255; }
  const F = norma(resta(cam.a, cam.ojo)), R = norma(cruz(F, [0, 1, 0])), U = cruz(R, F), k = 1 / Math.tan((cam.fov ?? 55) * Math.PI / 360), cerca = 0.05;
  const tex = atlas ?? { w: 1, h: 1, d: new Uint8Array([200, 200, 200, 255]) };
  for (const ob of [...objetos].sort((p, q) => (p.capa ?? 2) - (q.capa ?? 2))) {
    const n = ob.v.length / 10, T = new Array(n);
    for (let i = 0; i < n; i++) {
      const o = i * 10; let p = [ob.v[o], ob.v[o + 1], ob.v[o + 2]]; const ww = ob.v[o + 3];
      if (ob.m) p = ob.m(p, ww);
      const d = resta(p, cam.ojo), ti = ob.tinte ? ob.tinte(ww) : [1, 1, 1];
      T[i] = [punto(d, R), punto(d, U), punto(d, F), ob.v[o + 4], ob.v[o + 5], ob.v[o + 6] * ti[0], ob.v[o + 7] * ti[1], ob.v[o + 8] * ti[2]];
    }
    const sesgo = ob.capa === CAPA.MARCAS ? 0.999 : 1, recorte = ob.capa === CAPA.MARCAS || ob.capa === CAPA.RECORTE || ob.capa === CAPA.LUZ;
    for (let t = 0; t < ob.idx.length; t += 3) {
      let poli = [T[ob.idx[t]], T[ob.idx[t + 1]], T[ob.idx[t + 2]]];
      if (poli.every((q) => q[2] < cerca)) continue;
      if (poli.some((q) => q[2] < cerca)) {
        const s = [];
        for (let i = 0; i < 3; i++) { const a = poli[i], b = poli[(i + 1) % 3]; if (a[2] >= cerca) s.push(a); if ((a[2] >= cerca) !== (b[2] >= cerca)) { const f = (cerca - a[2]) / (b[2] - a[2]); s.push(a.map((x, j) => x + (b[j] - x) * f)); } }
        poli = s;
      }
      const S = poli.map((q) => [w / 2 + (q[0] / q[2]) * k * h / 2, h / 2 - (q[1] / q[2]) * k * h / 2, 1 / q[2], q]);
      for (let i = 1; i + 1 < S.length; i++) {
        const [a, b, c] = [S[0], S[i], S[i + 1]], area = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
        if (Math.abs(area) < 1e-9 || (area > 0 && !sinCara && ob.capa !== CAPA.RECORTE)) continue;
        const x0 = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))), x1 = Math.min(w - 1, Math.ceil(Math.max(a[0], b[0], c[0])));
        const y0 = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))), y1 = Math.min(h - 1, Math.ceil(Math.max(a[1], b[1], c[1])));
        for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
          const px = x + 0.5, py = y + 0.5;
          const l1 = ((px - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (py - a[1])) / area, l2 = ((b[0] - a[0]) * (py - a[1]) - (px - a[0]) * (b[1] - a[1])) / area, l0 = 1 - l1 - l2;
          if (l0 < 0 || l1 < 0 || l2 < 0) continue;
          const iz = l0 * a[2] + l1 * b[2] + l2 * c[2], z = 1 / iz, o = y * w + x;
          if (z * sesgo >= zb[o]) continue;
          const at = (j) => (l0 * a[3][j] * a[2] + l1 * b[3][j] * b[2] + l2 * c[3][j] * c[2]) * z;
          const tx = Math.min(tex.w - 1, Math.max(0, Math.floor(at(3) * tex.w))), ty = Math.min(tex.h - 1, Math.max(0, Math.floor(at(4) * tex.h))), q = (ty * tex.w + tx) * 4;
          if (recorte && tex.d[q + 3] < 100) continue;
          zb[o] = z;
          const f = Math.min(1, Math.max(0, (z - niebla[0]) / (niebla[1] - niebla[0])));
          for (let j = 0; j < 3; j++) buf[o * 4 + j] = Math.max(0, Math.min(255, (tex.d[q + j] * at(5 + j) / 255) * (1 - f) + cielo[j] * f));
        }
      }
    }
  }
  return { w, h, d: buf };
}
/** Malla -> objetos para dibujar(). */
export function objetosDe(malla, extra = {}) { return malla.capas.map((idx, capa) => ({ v: malla.v, idx, capa, ...extra })).filter((o) => o.idx.length); }
/** Zona o modelo leído de un P3D1 -> objetos para dibujar(), en metros del mundo. */
export function objetosDeP3d({ bin }, q, extra = {}) {
  const v = new Float64Array(q.nv * 10), e = q.escala ?? 0.01;
  for (let i = 0; i < q.nv; i++) {
    const b = q.v + i * 16, o = i * 10;
    v[o] = bin.readInt16LE(b) * e + (q.x ?? 0); v[o + 1] = bin.readInt16LE(b + 2) * e; v[o + 2] = bin.readInt16LE(b + 4) * e + (q.z ?? 0); v[o + 3] = bin.readInt16LE(b + 6);
    v[o + 4] = bin.readUInt16LE(b + 8) / 65535; v[o + 5] = bin.readUInt16LE(b + 10) / 65535; for (let k = 0; k < 4; k++) v[o + 6 + k] = bin[b + 12 + k];
  }
  return q.capas.map(([ini, n], capa) => ({ v, idx: Array.from({ length: n }, (_, j) => bin.readUInt16LE(q.i + (ini + j) * 2)), capa, ...extra })).filter((o) => o.idx.length);
}
